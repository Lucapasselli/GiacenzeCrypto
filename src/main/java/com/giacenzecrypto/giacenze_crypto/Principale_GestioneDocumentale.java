package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.Principale_RT_Vista.StatoAnno;
import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Fatto;
import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Via;
import com.giacenzecrypto.giacenze_crypto.Principale_Versamenti.Versamento;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * La scheda <i>Gestione Documentale</i> senza Swing: per ogni documento conservato quanti movimenti ne nascono o vi sono collegati, a che cosa
 * serve oltre ai movimenti e che cosa succede eliminandolo, e per ogni wallet quanti movimenti importati non hanno un documento.
 *
 * <p>Chi, oltre ai movimenti, usa un documento sta in {@link Usi}: un uso nuovo va aggiunto lì, in {@link #Fatti} e in {@link #Perdite}, o la
 * scheda e le conferme di eliminazione direbbero che non lo usa nessuno.</p>
 */
final class Principale_GestioneDocumentale {

    private Principale_GestioneDocumentale() {
    }

    private static final ZoneId ROMA = ZoneId.of("Europe/Rome");

    // ------------------------------------------------------------------------------------------------ dati

    /** I riquadri in alto. */
    enum Famiglia {
        FILE("File caricati"), EXCHANGE("Exchange"), CATENA("Blockchain"), GIUSTIFICATIVI("Giustificativi");

        final String nome;

        Famiglia(String nome) {
            this.nome = nome;
        }
    }

    /** I movimenti di un documento su un wallet; {@code dal} e {@code al} sono {@code aaaa-mm-gg}. */
    static final class PerWallet {
        final String chiave;
        String nome = "", dal = "", al = "";
        int movimenti, collegati;

        PerWallet(String chiave) {
            this.chiave = chiave;
        }
    }

    /** Un documento conservato. */
    static final class Doc {
        final DocumentiFonte.Documento registro;
        final Famiglia famiglia;
        final String arriva;
        /** Il nome da mostrare: quello del file per i file caricati, una data per gli scarichi. */
        String nome;
        final Map<String, PerWallet> wallet = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        /** Movimenti di oggi: quelli che ne nascono e quelli che vi sono solo collegati. */
        int movimenti, collegati;
        String primo = "", ultimo = "";
        List<Versamento> versamenti = List.of();
        int scarti;
        /** {@code false} se la copia del file non c'è più. */
        boolean copia = true;

        Doc(DocumentiFonte.Documento registro) {
            this.registro = registro;
            this.famiglia = FamigliaDi(registro);
            this.arriva = ArrivaDa(registro);
            this.nome = Nome(registro);
        }

        int Id() {
            return registro.Id;
        }

        LocalDate Importato() {
            return Quando(registro).toLocalDate();
        }

        boolean SenzaMovimenti() {
            return movimenti + collegati == 0;
        }

        /** Il periodo scritto dall'utente su un giustificativo, altrimenti quello dei movimenti. */
        String Dal() {
            return ConPeriodo() ? registro.PeriodoDal : primo;
        }

        String Al() {
            return ConPeriodo() ? registro.PeriodoAl : ultimo;
        }

        boolean ConPeriodo() {
            return !Funzioni.noData(registro.PeriodoDal) || !Funzioni.noData(registro.PeriodoAl);
        }

        /** {@code MetaMask, 3 reti}, {@code OKX}; per un estratto senza movimenti il conto che l'utente ha indicato. */
        String Wallet() {
            if (wallet.isEmpty()) return DocumentiFonte.NormalizzaRapporto(registro.Rapporto);
            if (wallet.size() == 1) return wallet.values().iterator().next().nome;
            TreeSet<String> nomi = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
            int reti = 0;
            for (PerWallet w : wallet.values()) {
                String rete = Principale_SituazioneImport.Rete(w.chiave);
                if (!rete.isEmpty()) reti++;
                int fine = rete.isEmpty() ? -1 : w.nome.indexOf(", " + rete);
                nomi.add(fine < 0 ? w.nome : w.nome.substring(0, fine));
            }
            return String.join(", ", nomi) + (reti > 1 ? ", " + reti + " reti" : "");
        }
    }

    /** I movimenti di un wallet visti dai documenti; {@code dal} e {@code al} sono quelli senza documento. */
    static final class Senza {
        final String chiave;
        String nome = "", dal = "", al = "";
        int conDocumento, senza, altri;

        Senza(String chiave) {
            this.chiave = chiave;
        }

        boolean Catena() {
            return !Principale_SituazioneImport.Rete(chiave).isEmpty();
        }

        /** Il raccordo legge i CSV con le configurazioni di importazione: non i wallet on-chain né i file Crypto.com. */
        boolean Raccordabile() {
            return senza > 0 && !Catena() && !chiave.toLowerCase(Locale.ROOT).startsWith("crypto.com");
        }
    }

    record Quadro(List<Doc> documenti, List<Senza> wallet) {

        int MovimentiSenzaDocumento() {
            return wallet.stream().mapToInt(w -> w.senza).sum();
        }
    }

    /** Chi usa i documenti oltre ai movimenti: le quietanze dei versamenti F24 e le righe scartate dalle importazioni. */
    record Usi(Map<Integer, List<Versamento>> quietanze, Map<Integer, Integer> scarti) {

        static Usi Leggi() {
            Map<Integer, List<Versamento>> q = new HashMap<>();
            if (DatabaseH2.connectionPersonale == null) return new Usi(q, Map.of());
            for (Versamento v : VersamentiF24.Leggi()) if (v.documento() > 0) q.computeIfAbsent(v.documento(), k -> new ArrayList<>()).add(v);
            return new Usi(q, ScartiImport.InAttesa());
        }

        List<Versamento> Versamenti(int id) {
            return quietanze.getOrDefault(id, List.of());
        }

        int Scarti(int id) {
            return scarti.getOrDefault(id, 0);
        }
    }

    // ------------------------------------------------------------------------------------------------ calcolo

    /** Una passata sola sui movimenti. Dal documento importato per ultimo. */
    static Quadro Calcola(Collection<String[]> movimenti, List<DocumentiFonte.Documento> registro, Usi usi, Predicate<DocumentiFonte.Documento> conservato,
            Function<String, String> gruppoDi, Function<String, String> aliasDi) {
        Map<Integer, Doc> per = new HashMap<>();
        List<Doc> docs = new ArrayList<>();
        for (DocumentiFonte.Documento d : registro) {
            Doc x = new Doc(d);
            x.versamenti = usi.Versamenti(d.Id);
            x.scarti = usi.Scarti(d.Id);
            x.copia = conservato.test(d);
            docs.add(x);
            per.put(d.Id, x);
        }
        Map<String, Senza> wallet = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (String[] v : movimenti) {
            if (v == null || v.length <= 41 || Funzioni.noData(v[3])) continue;
            String chiave = v[3].trim(), giorno = Giorno(v);
            Doc origine = per.get(DocumentiFonte.IdDaCampo41(v[41]));
            boolean ha = origine != null;
            if (origine != null) Conta(origine, chiave, giorno, true);
            for (int s : DocumentiFonte.Supporti(v[41])) {
                Doc d = per.get(s);
                if (d == null) continue;
                ha = true;
                Conta(d, chiave, giorno, false);
            }
            Senza w = wallet.computeIfAbsent(chiave, Senza::new);
            if (ha) {
                w.conDocumento++;
                continue;
            }
            Via via = Principale_SituazioneImport.ViaDi(v, null, w.Catena());
            if (via == Via.A_MANO || via == Via.PROGRAMMA) {
                w.altri++;
                continue;
            }
            w.senza++;
            if (w.dal.isEmpty() || giorno.compareTo(w.dal) < 0) w.dal = giorno;
            if (giorno.compareTo(w.al) > 0) w.al = giorno;
        }
        Map<String, String> nomi = Principale_SituazioneImport.NomiDi(wallet.keySet(), gruppoDi, aliasDi);
        for (Senza w : wallet.values()) w.nome = nomi.get(w.chiave);
        for (Doc d : docs) for (PerWallet w : d.wallet.values()) w.nome = nomi.get(w.chiave);
        StessoGiorno(docs);
        docs.sort(Comparator.comparingLong((Doc d) -> d.registro.DataImport).thenComparingInt(Doc::Id).reversed());
        List<Senza> l = new ArrayList<>(wallet.values());
        l.sort(Comparator.comparingInt((Senza w) -> w.senza).reversed().thenComparing(w -> w.nome, String.CASE_INSENSITIVE_ORDER));
        return new Quadro(docs, l);
    }

    /** Il quadro dell'archivio aperto. */
    static Quadro Calcola() {
        return Calcola(Principale.MappaCryptoWallet.values(), DocumentiFonte.Elenco(), Usi.Leggi(), DocumentiFonte::Conservato,
                w -> DatabaseH2.Pers_GruppoWallet_Leggi(w, true), Calcoli_ISEE::aliasDi);
    }

    private static void Conta(Doc d, String chiave, String giorno, boolean origine) {
        PerWallet w = d.wallet.computeIfAbsent(chiave, PerWallet::new);
        if (origine) {
            d.movimenti++;
            w.movimenti++;
        } else {
            d.collegati++;
            w.collegati++;
        }
        if (giorno.isEmpty()) return;
        if (d.primo.isEmpty() || giorno.compareTo(d.primo) < 0) d.primo = giorno;
        if (giorno.compareTo(d.ultimo) > 0) d.ultimo = giorno;
        if (w.dal.isEmpty() || giorno.compareTo(w.dal) < 0) w.dal = giorno;
        if (giorno.compareTo(w.al) > 0) w.al = giorno;
    }

    private static String Giorno(String[] v) {
        return v[1] != null && v[1].length() >= 10 ? v[1].substring(0, 10) : "";
    }

    /** Due scarichi dello stesso giorno si distinguono dall'ora. */
    private static void StessoGiorno(List<Doc> docs) {
        Map<String, Integer> quanti = new HashMap<>();
        for (Doc d : docs) quanti.merge(d.nome, 1, Integer::sum);
        for (Doc d : docs) {
            if (Scarico(d.registro) && quanti.get(d.nome) > 1) d.nome += ", " + Quando(d.registro).format(DateTimeFormatter.ofPattern("HH:mm"));
        }
    }

    // ------------------------------------------------------------------------------------------------ che cos'è un documento

    private static LocalDateTime Quando(DocumentiFonte.Documento d) {
        return Instant.ofEpochMilli(d.DataImport).atZone(ROMA).toLocalDateTime();
    }

    private static boolean Scarico(DocumentiFonte.Documento d) {
        return DocumentiFonte.TIPO_NDJSON.equalsIgnoreCase(d.Tipo);
    }

    private static boolean Quietanza(DocumentiFonte.Documento d) {
        return VersamentiF24.TIPO_QUIETANZA.equalsIgnoreCase(d.Tipo);
    }

    private static boolean DiOKX(DocumentiFonte.Documento d) {
        return Scarico(d) && ScartiImport.ORIGINE_OKX.equalsIgnoreCase(d.Origine.trim());
    }

    private static boolean DiNexo(DocumentiFonte.Documento d) {
        return d.Origine.startsWith(NexoCreditLine.PREFISSO_CONFIG);
    }

    /** Un estratto conto che copre un periodo di un conto, vedi {@link Principale_CoperturaRapporti}. */
    private static boolean DiUnConto(DocumentiFonte.Documento d) {
        return Principale_CoperturaRapporti.Partecipa(d) && Principale_CoperturaRapporti.Periodo(d) != null;
    }

    static Famiglia FamigliaDi(DocumentiFonte.Documento d) {
        if (Scarico(d)) return Principale_SituazioneImport.ViaDi(d) == Via.CATENA ? Famiglia.CATENA : Famiglia.EXCHANGE;
        return d.EGiustificativo() || d.ENota() || Quietanza(d) ? Famiglia.GIUSTIFICATIVI : Famiglia.FILE;
    }

    static String ArrivaDa(DocumentiFonte.Documento d) {
        if (Scarico(d)) return Principale_SituazioneImport.ViaDi(d).nome;
        return d.EGiustificativo() ? "Giustificativo" : d.ENota() ? "Nota" : Quietanza(d) ? "Quietanza" : d.Tipo.toUpperCase(Locale.ROOT);
    }

    /** Il nome da mostrare: «Scarico OKX del 23/12/2026» al posto di quello del file. */
    static String Nome(DocumentiFonte.Documento d) {
        if (Scarico(d)) return (FamigliaDi(d) == Famiglia.CATENA ? "Blockchain" : "Scarico " + Maiuscola(d.Origine.trim())) + " del " + Principale_SituazioneImport.Data(Quando(d).toLocalDate());
        return Funzioni.noData(d.Descrizione) ? d.NomeOriginale : d.Descrizione.trim();
    }

    private static String Maiuscola(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    static StatoAnno Stato(Doc d) {
        if (!d.copia) return new StatoAnno("Copia mancante", SezioniUI.Colore.ROSSO, "Il file conservato non c'è più nella cartella dei documenti");
        if (d.movimenti > 0) return new StatoAnno("Ha movimenti", SezioniUI.Colore.VERDE, "Ne nascono " + Movimenti(d.movimenti));
        if (d.collegati > 0) return new StatoAnno("Collegato", SezioniUI.Colore.BLU, "È collegato a " + Movimenti(d.collegati));
        if (!d.versamenti.isEmpty()) return new StatoAnno("Versamento F24", SezioniUI.Colore.BLU, "È la quietanza di un versamento");
        if (d.scarti > 0) return new StatoAnno("Righe da recuperare", SezioniUI.Colore.ARANCIO, "Contiene righe che all'importazione non sono state riconosciute");
        if (DiUnConto(d.registro)) return new StatoAnno("Estratto conto", SezioniUI.Colore.BLU, "Copre un periodo di un conto");
        if (DiOKX(d.registro) || DiNexo(d.registro)) return new StatoAnno("Usato dal programma", SezioniUI.Colore.BLU, "Non ha movimenti, ma il programma lo legge ancora");
        return new StatoAnno("Senza movimenti", SezioniUI.Colore.GRIGIO, "Nessun movimento dell'archivio viene da qui");
    }

    // ------------------------------------------------------------------------------------------------ a che cosa serve

    static List<Fatto> Fatti(Doc d) {
        DocumentiFonte.Documento r = d.registro;
        List<Fatto> l = new ArrayList<>();
        if (!d.copia) l.add(new Fatto("La copia del file non c'è più", "Restano i dati della scheda, ma il documento non si può aprire né esportare."));
        if (d.movimenti > 0) l.add(new Fatto((d.movimenti == 1 ? "Ne nasce " : "Ne nascono ") + Movimenti(d.movimenti), ComeEArrivato(d)));
        if (d.collegati > 0) l.add(Collegamento(d));
        if (!d.versamenti.isEmpty()) l.add(new Fatto(d.versamenti.size() == 1 ? "È la quietanza di un versamento F24" : "È la quietanza di " + d.versamenti.size() + " versamenti F24", Versamenti(d.versamenti)));
        if (DiUnConto(r)) l.add(new Fatto("È un estratto del conto «" + DocumentiFonte.NormalizzaRapporto(r.Rapporto) + "»", Periodo(r) + "\nSi vede in Giustificativi acquisti, Conti ed estratti."));
        if (d.scarti > 0) l.add(new Fatto(d.scarti == 1 ? "Contiene una riga non riconosciuta" : "Contiene " + Numero(d.scarti) + " righe non riconosciute",
                "Il programma le recupera quando impara a riconoscerle, e può farlo solo da qui."));
        if (DiOKX(r)) l.add(new Fatto("Serve anche ai saldi di OKX", "Giacenze a data li ricava dagli scarichi conservati."));
        if (DiNexo(r)) l.add(new Fatto("Serve anche alle spese Nexo", "La scheda Carte e la Credit Line le leggono dai file Nexo conservati."));
        if (d.SenzaMovimenti() && r.Movimenti > 0) l.add(new Fatto("Aveva dato " + Movimenti(r.Movimenti), "Oggi in archivio non ce n'è nessuno.\nSuccede quando un'importazione viene annullata o rifatta."));
        if (l.isEmpty()) l.add(new Fatto("Nessun movimento viene da qui", "Il file è conservato ma il programma non lo usa."));
        return l;
    }

    private static String ComeEArrivato(Doc d) {
        String o = d.registro.Origine.trim();
        return switch (d.famiglia) {
            case CATENA -> d.wallet.size() == 1 ? "Letti dalla blockchain per un wallet." : "Letti dalla blockchain per " + d.wallet.size() + " wallet.";
            case EXCHANGE -> "Scaricati da " + Maiuscola(o) + " con la chiave API.";
            default -> o.isEmpty() ? "" : o.toLowerCase(Locale.ROOT).endsWith(".json") ? "File caricato con la configurazione " + o.substring(0, o.length() - 5) + "." : "File caricato come " + o + ".";
        };
    }

    private static Fatto Collegamento(Doc d) {
        if (d.movimenti > 0) return new Fatto(d.collegati == 1 ? "È collegato a un altro movimento" : "È collegato ad altri " + Movimenti(d.collegati), "Non nascono da qui.");
        String a = d.registro.EGiustificativo() ? "È il giustificativo di " : d.registro.ENota() ? "È la nota di " : "È collegato a ";
        return new Fatto(a + (d.collegati == 1 ? "un movimento" : Movimenti(d.collegati)), d.collegati == 1 ? "Il movimento arriva da un'altra parte, questo lo spiega o lo conferma." : "I movimenti arrivano da un'altra parte, questo li spiega o li conferma.");
    }

    /** {@code Codice 1727 per il 2025, del 30/06/2026.}, uno per riga, al massimo tre. */
    private static String Versamenti(List<Versamento> l) {
        List<String> r = new ArrayList<>();
        for (Versamento v : l.subList(0, Math.min(3, l.size()))) r.add("Codice " + v.codice() + " per il " + v.annoRiferimento() + ", del " + Principale_SituazioneImport.Data(v.data()) + ".");
        if (l.size() > 3) r.add(l.size() == 4 ? "E un altro." : "E altri " + (l.size() - 3) + ".");
        return String.join("\n", r);
    }

    private static String Periodo(DocumentiFonte.Documento d) {
        Principale_CoperturaRapporti.Intervallo i = Principale_CoperturaRapporti.Periodo(d);
        return "Dal " + Principale_SituazioneImport.Data(i.dal()) + " al " + Principale_SituazioneImport.Data(i.al()) + ".";
    }

    // ------------------------------------------------------------------------------------------------ se lo elimini

    /** Fino a {@code Salva} l'eliminazione che tocca dei movimenti si annulla. */
    static final String FINO_A_SALVA = "Fino a Salva, in Transazioni Crypto, il pulsante Annulla riporta tutto com'era.";

    /** Che cosa succede eliminando questi documenti insieme. Con più documenti nessuno deve avere movimenti suoi. */
    static List<Fatto> Effetti(List<Doc> scelti, Usi usi) {
        List<Fatto> l = new ArrayList<>();
        int movimenti = scelti.stream().mapToInt(d -> d.movimenti).sum(), collegati = scelti.stream().mapToInt(d -> d.collegati).sum();
        if (movimenti > 0) l.add(new Fatto(movimenti == 1 ? "Sparisce anche il suo movimento" : "Spariscono anche i suoi " + Movimenti(movimenti), "Insieme a quelli che il programma ha generato da loro."));
        if (collegati > 0) l.add(new Fatto(collegati == 1 ? "Il movimento collegato resta" : "I " + Movimenti(collegati) + " collegati restano", collegati == 1 ? "Perde solo il collegamento." : "Perdono solo il collegamento."));
        l.addAll(Perdite(scelti.stream().map(d -> d.registro).toList(), usi));
        if (movimenti + collegati > 0) l.add(new Fatto("Si può tornare indietro", FINO_A_SALVA));
        else l.add(new Fatto("Nessun movimento cambia", scelti.size() == 1 ? "Il file si cancella subito e il programma non può più recuperarlo." : "I file si cancellano subito e il programma non può più recuperarli."));
        return l;
    }

    /** Che cosa si perde oltre ai movimenti. Lo dicono la scheda e le conferme di {@link Principale_DocumentiFonte#EliminaDocumenti}. */
    static List<Fatto> Perdite(List<DocumentiFonte.Documento> documenti, Usi usi) {
        List<Fatto> l = new ArrayList<>();
        List<Versamento> versamenti = new ArrayList<>();
        int scarti = 0, okx = 0, nexo = 0;
        for (DocumentiFonte.Documento d : documenti) {
            versamenti.addAll(usi.Versamenti(d.Id));
            scarti += usi.Scarti(d.Id);
            if (DiOKX(d)) okx++;
            if (DiNexo(d)) nexo++;
        }
        if (!versamenti.isEmpty()) l.add(new Fatto(versamenti.size() == 1 ? "Il versamento F24 resta senza quietanza" : versamenti.size() + " versamenti F24 restano senza quietanza", Versamenti(versamenti) + "\nGli importi e le date non cambiano."));
        if (scarti > 0) l.add(new Fatto(scarti == 1 ? "La riga non riconosciuta va persa" : "Le " + Numero(scarti) + " righe non riconosciute vanno perse", "Il programma può recuperarle solo da qui."));
        for (DocumentiFonte.Documento d : documenti) {
            if (DiUnConto(d)) l.add(new Fatto("Il conto «" + DocumentiFonte.NormalizzaRapporto(d.Rapporto) + "» perde un estratto", Periodo(d)));
        }
        if (okx > 0) l.add(new Fatto(okx == 1 ? "I saldi di OKX perdono questo scarico" : "I saldi di OKX perdono questi scarichi", "Vale per la Qta OKX di Giacenze a data."));
        if (nexo > 0) l.add(new Fatto(nexo == 1 ? "Le spese Nexo perdono questo file" : "Le spese Nexo perdono questi file", "La scheda Carte e la Credit Line le leggono dai file conservati."));
        return l;
    }

    /** Le stesse perdite per una conferma in HTML, vuoto se non ce ne sono. */
    static String PerditeHtml(List<DocumentiFonte.Documento> documenti, Usi usi) {
        StringBuilder s = new StringBuilder();
        for (Fatto f : Perdite(documenti, usi)) {
            s.append("<br><br><b>").append(Principale_FiltriMovimenti.EscapeHtml(f.titolo())).append("</b><br>")
                    .append(Principale_FiltriMovimenti.EscapeHtml(f.testo()).replace("\n", "<br>"));
        }
        return s.toString();
    }

    // ------------------------------------------------------------------------------------------------ movimenti senza documento

    static StatoAnno Stato(Senza w) {
        if (w.senza == 0) {
            return w.conDocumento == 0 ? new StatoAnno("A mano", SezioniUI.Colore.GRIGIO, "I movimenti scritti a mano o generati dal programma non hanno un documento")
                    : new StatoAnno("Tutti con documento", SezioniUI.Colore.VERDE, "Di ogni movimento importato è conservato il documento");
        }
        return new StatoAnno(w.conDocumento == 0 ? "Nessun documento" : "Una parte", SezioniUI.Colore.ARANCIO, Movimenti(w.senza) + " senza documento");
    }

    static List<Fatto> Fatti(Senza w) {
        List<Fatto> l = new ArrayList<>();
        if (w.senza == 0) {
            l.add(w.conDocumento == 0 ? new Fatto("I movimenti sono scritti a mano o generati", "Un file da cui arrivano non c'è.") : new Fatto("Non manca nessun documento", "Di ogni movimento importato è conservato il file o lo scarico."));
            return l;
        }
        l.add(new Fatto("I movimenti ci sono tutti", "Non si sa solo da quale file arrivano.\nDi solito sono stati importati quando il programma non conservava ancora i documenti."));
        if (w.Raccordabile()) l.add(new Fatto("Se hai ancora l'estratto CSV", "Con il raccordo lo colleghi a questi movimenti.\nNon cambia nessun valore e non crea doppioni."));
        else if (w.Catena()) l.add(new Fatto("Il raccordo qui non serve", "Vale per i CSV degli exchange.\nUn movimento on-chain si controlla con il suo hash nell'explorer."));
        else l.add(new Fatto("Il raccordo qui non si può usare", "Legge i CSV con le configurazioni di importazione, e i file Crypto.com non ne hanno una."));
        return l;
    }

    // ------------------------------------------------------------------------------------------------ testi

    static String Numero(long n) {
        return String.format(Locale.ITALY, "%,d", n);
    }

    static String Movimenti(long n) {
        return n == 1 ? "1 movimento" : Numero(n) + " movimenti";
    }

    /** Lo stesso elenco di documenti, dal primo all'ultimo giorno di importazione. */
    static LocalDate[] Importati(List<Doc> l) {
        LocalDate[] r = {l.get(0).Importato(), l.get(0).Importato()};
        for (Doc d : l) {
            if (d.Importato().isBefore(r[0])) r[0] = d.Importato();
            if (d.Importato().isAfter(r[1])) r[1] = d.Importato();
        }
        return r;
    }

    /** Per id, nell'ordine dato: chi tiene una selezione la ritrova così dopo una rilettura. */
    static Map<Integer, Doc> PerId(List<Doc> l) {
        Map<Integer, Doc> m = new LinkedHashMap<>();
        for (Doc d : l) m.put(d.Id(), d);
        return m;
    }
}
