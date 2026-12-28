package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.Principale_RT_Vista.StatoAnno;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.TreeMap;
import java.util.function.Function;

/**
 * La scheda <i>Situazione Import Crypto</i> senza Swing: per ogni exchange e wallet quanti movimenti ha mese per mese, da dove arrivano, che cosa
 * resta dentro e fin dove si legge. <b>Informativa</b>: non sa se manca davvero qualcosa, riporta quello che dicono date, saldi e scarichi, e
 * non cambia nessun movimento.
 */
final class Principale_SituazioneImport {

    private Principale_SituazioneImport() {
    }

    /** Un wallet con un movimento negli ultimi giorni, o letto negli ultimi giorni, nell'anno in corso è aggiornato. */
    static final int GIORNI_AGGIORNATO = 45;
    /** Da quanti giorni un periodo senza movimenti si segnala. */
    static final int GIORNI_SILENZIO = 90;
    /** Sotto questo numero di movimenti un periodo vuoto è normale. */
    static final int MOVIMENTI_PER_SILENZIO = 60;

    private static final ZoneId ROMA = ZoneId.of("Europe/Rome");

    // ------------------------------------------------------------------------------------------------ calcolo

    /** Da dove arriva un movimento. */
    enum Via {
        CSV("CSV"), API("API"), CATENA("Blockchain"), A_MANO("A mano"), PROGRAMMA("Generati dal programma"), IGNOTA("Non registrato");

        final String nome;

        Via(String nome) {
            this.nome = nome;
        }
    }

    /** Un documento di origine, per la parte che riguarda un wallet: {@code dal} e {@code al} sono dei suoi movimenti ({@code aaaa-mm-gg}). */
    static final class Documento {
        final int id;
        final String nome;
        final Via via;
        final long importato;
        String dal = "", al = "";
        int movimenti;

        Documento(int id, String nome, Via via, long importato) {
            this.id = id;
            this.nome = nome;
            this.via = via;
            this.importato = importato;
        }

        LocalDate Importato() {
            return Instant.ofEpochMilli(importato).atZone(ROMA).toLocalDate();
        }
    }

    /** Una moneta che resta nel wallet; {@code valore} al prezzo dell'ultimo movimento che ne ha uno, {@code null} se nessuno ce l'ha. */
    record Resto(String moneta, BigDecimal qta, BigDecimal valore) {
    }

    /** Un exchange o un wallet, come sta nel campo {@code [3]}. */
    static final class Wallet {
        final String chiave, gruppo;
        /** La rete di un wallet on-chain, vuota per un exchange. */
        final String rete;
        String nome = "";
        final Map<YearMonth, Integer> mesi = new TreeMap<>();
        final Map<Via, Integer> vie = new LinkedHashMap<>();
        final Map<Integer, Documento> documenti = new TreeMap<>(Comparator.reverseOrder());
        /** Quello che resta e vale qualcosa, prima quello che vale di più, poi le monete senza un valore. */
        final List<Resto> resti = new ArrayList<>();
        /** Restano solo quantità sotto la soglia dei microsaldi. */
        boolean soloArrotondamenti;
        LocalDate primo, ultimo;
        /** Data e ora dell'ultimo movimento, {@code yyyyMMddHHmmss}. */
        String istante = "";
        /** Il documento dell'ultimo movimento, {@code null} se non ne ha uno. */
        Documento ultimoDocumento;
        /** I due estremi del periodo più lungo senza movimenti, {@code null} se non ce n'è uno che valga la pena di dire. */
        LocalDate[] silenzio;
        int movimenti;

        Wallet(String chiave, String gruppo) {
            this.chiave = chiave;
            this.gruppo = gruppo;
            this.rete = Rete(chiave);
        }

        boolean Catena() {
            return !rete.isEmpty();
        }

        int Nel(int anno) {
            int n = 0;
            for (int m = 1; m <= 12; m++) n += Nel(YearMonth.of(anno, m));
            return n;
        }

        int Nel(YearMonth mese) {
            return mesi.getOrDefault(mese, 0);
        }

        /** L'anno del primo movimento dopo {@code anno}, 0 se non ce ne sono. */
        int AnnoDopo(int anno) {
            for (YearMonth m : mesi.keySet()) if (m.getYear() > anno) return m.getYear();
            return 0;
        }

        boolean Vuoto() {
            return resti.isEmpty();
        }

        /** La strada più usata, senza contare le righe scritte dal programma. */
        Via Principale() {
            return vie.entrySet().stream().filter(e -> e.getKey() != Via.PROGRAMMA).max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(Via.IGNOTA);
        }

        /** {@code CSV e API}: le strade note, {@code Non registrato} se non se ne conosce nessuna. */
        String ArrivaDa() {
            StringJoiner s = new StringJoiner(" e ");
            for (Via v : new Via[] {Via.CSV, Via.API, Via.CATENA}) if (vie.containsKey(v)) s.add(v.nome);
            //qualche riga scritta a mano su un exchange non è una seconda strada
            if (s.length() == 0) s.add(vie.getOrDefault(Via.A_MANO, 0) > 0 && Principale() == Via.A_MANO ? Via.A_MANO.nome : Via.IGNOTA.nome);
            return s.toString();
        }
    }

    /** {@code ARB} per {@code 0x… (ARB)}, vuoto se quello fra parentesi non è una rete. */
    static String Rete(String wallet) {
        int a = wallet.lastIndexOf(" (");
        if (a <= 0 || !wallet.endsWith(")")) return "";
        String r = wallet.substring(a + 2, wallet.length() - 1);
        return Reti.Get(r) == null ? "" : r;
    }

    /** L'indirizzo senza la rete, accorciato se è lungo. */
    static String Indirizzo(Wallet w) {
        return Principale_DepositiPrelievi_Vista.WalletCorto(w.chiave.substring(0, w.chiave.length() - w.rete.length() - 3)) + " su " + w.rete;
    }

    private static LocalDate Giorno(String data) {
        try {
            return data == null || data.length() < 10 ? null : LocalDate.parse(data.substring(0, 10));
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    static Via ViaDi(String[] v, Documento d, boolean catena) {
        //prima di tutto: una riga generata porta il documento del movimento da cui deriva, che può essere di un altro wallet
        if ("AU".equalsIgnoreCase(v[22])) return Via.PROGRAMMA;
        if (d != null) return d.via;
        if ("M".equalsIgnoreCase(v[22])) return Via.A_MANO;
        //prima dei documenti di origine il numero del blocco lo scriveva solo lo scarico dalla blockchain
        return catena && !Funzioni.noData(v[23]) ? Via.CATENA : Via.IGNOTA;
    }

    static Via ViaDi(DocumentiFonte.Documento d) {
        if (!DocumentiFonte.TIPO_NDJSON.equalsIgnoreCase(d.Tipo)) return Via.CSV;
        return "DeFi".equalsIgnoreCase(d.Origine) ? Via.CATENA : Via.API;
    }

    /**
     * Una passata sola sui movimenti. Come le altre tabelle secondarie legge solo campi che il motore delle plusvalenze non scrive, quindi si
     * può chiamare fuori dall'EDT su una copia della collezione.
     *
     * @param movimenti tutti i movimenti, in ordine di ID
     * @param registro i documenti di origine
     * @param gruppoDi il gruppo wallet di un wallet
     * @param aliasDi il nome che l'utente ha dato a un gruppo wallet
     */
    static List<Wallet> Calcola(Collection<String[]> movimenti, List<DocumentiFonte.Documento> registro, Function<String, String> gruppoDi, Function<String, String> aliasDi,
            Principale_GiacenzeaData_Microsaldi.Soglie soglie) {
        Map<Integer, DocumentiFonte.Documento> documenti = new HashMap<>();
        for (DocumentiFonte.Documento d : registro) documenti.put(d.Id, d);
        Map<String, Wallet> mappa = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        Map<Wallet, Map<String, BigDecimal>> saldi = new HashMap<>(), prezzi = new HashMap<>();
        for (String[] v : movimenti) {
            LocalDate g = Giorno(v[1]);
            if (g == null || v[3].isBlank()) continue;
            Wallet w = mappa.computeIfAbsent(v[3].trim(), k -> new Wallet(k, gruppoDi.apply(k)));
            Documento d = null;
            DocumentiFonte.Documento r = documenti.get(DocumentiFonte.IdDaCampo41(v[41]));
            if (r != null) {
                d = w.documenti.computeIfAbsent(r.Id, k -> new Documento(r.Id, r.NomeOriginale, ViaDi(r), r.DataImport));
                String giorno = g.toString();
                if (d.dal.isEmpty() || giorno.compareTo(d.dal) < 0) d.dal = giorno;
                if (giorno.compareTo(d.al) > 0) d.al = giorno;
                d.movimenti++;
            }
            if (w.primo == null || g.isBefore(w.primo)) w.primo = g;
            if (w.ultimo != null && (w.silenzio == null ? GIORNI_SILENZIO : ChronoUnit.DAYS.between(w.silenzio[0], w.silenzio[1])) < ChronoUnit.DAYS.between(w.ultimo, g)) {
                w.silenzio = new LocalDate[] {w.ultimo, g};
            }
            if (w.ultimo == null || g.isAfter(w.ultimo)) w.ultimo = g;
            String quando = ScarichiWallet.Istante(v);
            if (quando.compareTo(w.istante) >= 0) {
                w.istante = quando;
                w.ultimoDocumento = d;
            }
            w.movimenti++;
            w.mesi.merge(YearMonth.from(g), 1, Integer::sum);
            w.vie.merge(ViaDi(v, d, w.Catena()), 1, Integer::sum);
            BigDecimal valore = Funzioni.NumeroONull(v[15]);
            for (int c = 8; c <= 11; c += 3) {
                BigDecimal q = v[c].isEmpty() ? null : Funzioni.NumeroONull(v[c + 2].trim());
                if (q == null || q.signum() == 0) continue;
                saldi.computeIfAbsent(w, k -> new HashMap<>()).merge(v[c], q, BigDecimal::add);
                if (valore != null && valore.signum() != 0) prezzi.computeIfAbsent(w, k -> new HashMap<>()).put(v[c], valore.abs().divide(q.abs(), MathContext.DECIMAL64));
            }
        }
        List<Wallet> l = new ArrayList<>(mappa.values());
        for (Wallet w : l) {
            Resti(w, saldi.getOrDefault(w, Map.of()), prezzi.getOrDefault(w, Map.of()), soglie);
            if (w.movimenti < MOVIMENTI_PER_SILENZIO) w.silenzio = null;
        }
        Nomi(l, aliasDi);
        return l;
    }

    /** Un saldo negativo non è qualcosa che resta: lo racconta <i>Verifica Saldi Negativi</i>. I token SCAM non contano. */
    private static void Resti(Wallet w, Map<String, BigDecimal> saldi, Map<String, BigDecimal> prezzi, Principale_GiacenzeaData_Microsaldi.Soglie soglie) {
        for (Map.Entry<String, BigDecimal> e : saldi.entrySet()) {
            if (e.getValue().signum() <= 0 || Funzioni.isSCAM(e.getKey())) continue;
            BigDecimal p = prezzi.get(e.getKey()), valore = p == null ? null : p.multiply(e.getValue()).setScale(2, RoundingMode.HALF_UP);
            if (soglie.IsMicro(e.getValue().toPlainString(), valore) || valore == null && e.getValue().compareTo(Principale_SaldiNegativi.QTA_INFINITESIMA) < 0) w.soloArrotondamenti = true;
            else w.resti.add(new Resto(e.getKey(), e.getValue(), valore));
        }
        if (!w.resti.isEmpty()) w.soloArrotondamenti = false;
        w.resti.sort(Comparator.comparing(Resto::valore, Comparator.nullsLast(Comparator.reverseOrder())).thenComparing(Resto::moneta));
    }

    /** I nomi da mostrare di questi wallet, vedi {@link #Nomi}: gli stessi nella Gestione Documentale. */
    static Map<String, String> NomiDi(Collection<String> chiavi, Function<String, String> gruppoDi, Function<String, String> aliasDi) {
        List<Wallet> l = new ArrayList<>();
        for (String k : chiavi) l.add(new Wallet(k, gruppoDi.apply(k)));
        Nomi(l, aliasDi);
        Map<String, String> m = new HashMap<>();
        for (Wallet w : l) m.put(w.chiave, w.nome);
        return m;
    }

    /** L'exchange com'è, per un wallet on-chain il nome del gruppo e la rete. Due indirizzi con lo stesso nome si distinguono dall'indirizzo. */
    private static void Nomi(List<Wallet> l, Function<String, String> aliasDi) {
        Map<String, Integer> quanti = new HashMap<>();
        for (Wallet w : l) {
            w.nome = w.Catena() && w.gruppo != null ? aliasDi.apply(w.gruppo) + ", " + w.rete : Principale_DepositiPrelievi_Vista.WalletCorto(w.chiave);
            quanti.merge(w.nome.toLowerCase(Locale.ROOT), 1, Integer::sum);
        }
        for (Wallet w : l) {
            if (w.Catena() && quanti.get(w.nome.toLowerCase(Locale.ROOT)) > 1) w.nome += ", " + Principale_DepositiPrelievi_Vista.WalletCorto(w.chiave.substring(0, w.chiave.length() - w.rete.length() - 3));
        }
    }

    // ------------------------------------------------------------------------------------------------ stato di un anno

    /** In quale gruppo di filtri sta un wallet per un anno. */
    enum Gruppo {
        /** Dopo l'ultimo movimento non si sa niente, e dentro c'era ancora qualcosa. */
        FERMO,
        /** Ci sono movimenti anche dopo l'anno, o uno scarico completo successivo. */
        AGGIORNATO,
        /** È rimasto vuoto, o l'utente non aspetta altri movimenti. */
        CHIUSO
    }

    /** Quello che non sta nei movimenti: gli scarichi completi e i wallet che l'utente ha segnato. */
    record Contorno(Map<String, ScarichiWallet.Lettura> letture, Set<String> nonAspettati, LocalDate oggi) {

        /** Il giorno dell'ultimo scarico completo, {@code null} se non c'è o se da allora sono stati cancellati dei movimenti. */
        LocalDate Letto(Wallet w) {
            ScarichiWallet.Lettura l = letture.get(w.chiave);
            return l == null || !l.Vale(w.istante) ? null : l.Giorno();
        }

        boolean NonAspettato(Wallet w) {
            return nonAspettati.contains(w.chiave);
        }
    }

    /** Un wallet nato dopo l'anno non ha niente da dire su quell'anno. */
    static List<Wallet> Dell(int anno, List<Wallet> tutti) {
        return tutti.stream().filter(w -> w.primo.getYear() <= anno).toList();
    }

    static Gruppo GruppoDi(Wallet w, int anno, Contorno c) {
        boolean inCorso = anno >= c.oggi().getYear();
        if (!inCorso && w.ultimo.getYear() > anno) return Gruppo.AGGIORNATO;
        if (w.Vuoto() || c.NonAspettato(w)) return Gruppo.CHIUSO;
        LocalDate letto = c.Letto(w);
        if (inCorso) return Recente(w.ultimo, c) || letto != null && Recente(letto, c) ? Gruppo.AGGIORNATO : Gruppo.FERMO;
        return letto != null && letto.getYear() > anno ? Gruppo.AGGIORNATO : Gruppo.FERMO;
    }

    private static boolean Recente(LocalDate g, Contorno c) {
        return ChronoUnit.DAYS.between(g, c.oggi()) <= GIORNI_AGGIORNATO;
    }

    static StatoAnno Stato(Wallet w, int anno, Contorno c) {
        boolean inCorso = anno >= c.oggi().getYear();
        LocalDate letto = c.Letto(w);
        return switch (GruppoDi(w, anno, c)) {
            case CHIUSO -> w.Vuoto() ? new StatoAnno("Svuotato", SezioniUI.Colore.GRIGIO, w.soloArrotondamenti ? "Restano solo arrotondamenti" : "Non resta nessuna moneta")
                    : new StatoAnno("Chiuso", SezioniUI.Colore.GRIGIO, "Hai segnato che non aspetti altri movimenti");
            case AGGIORNATO -> !inCorso && w.ultimo.getYear() > anno
                    ? new StatoAnno("Prosegue nel " + w.AnnoDopo(anno), SezioniUI.Colore.VERDE, "Ci sono movimenti anche dopo il " + anno)
                    : inCorso && Recente(w.ultimo, c) ? new StatoAnno("Arriva " + A(Mese(w.ultimo)), SezioniUI.Colore.VERDE, "L'ultimo movimento è del " + Data(w.ultimo))
                    : new StatoAnno("Letto il " + Data(letto), SezioniUI.Colore.VERDE, "Lo scarico di quel giorno è arrivato in fondo");
            case FERMO -> inCorso ? new StatoAnno("Fermo da " + Durata(w.ultimo, c.oggi()), SezioniUI.Colore.ARANCIO, "L'ultimo movimento è del " + Data(w.ultimo))
                    : new StatoAnno("Si ferma " + A(Mese(w.ultimo)) + (w.ultimo.getYear() == anno ? "" : " " + w.ultimo.getYear()), SezioniUI.Colore.ARANCIO,
                            "Nessun movimento dopo il " + Data(w.ultimo));
        };
    }

    /** Prima quelli che si fermano, poi gli aggiornati, poi i chiusi; in ogni gruppo dal più recente. */
    static List<Wallet> InOrdine(List<Wallet> l, int anno, Contorno c) {
        return l.stream().sorted(Comparator.comparing((Wallet w) -> GruppoDi(w, anno, c)).thenComparing(Comparator.comparing((Wallet w) -> w.istante).reversed()).thenComparing(w -> w.chiave)).toList();
    }

    static long Quanti(List<Wallet> l, int anno, Contorno c, Gruppo g) {
        return l.stream().filter(w -> GruppoDi(w, anno, c) == g).count();
    }

    /** La carta di un anno: lo stato in alto. */
    static StatoAnno StatoCarta(List<Wallet> tutti, int anno, Contorno c) {
        if (anno >= c.oggi().getYear()) return new StatoAnno("In corso", SezioniUI.Colore.GRIGIO, "");
        long n = Quanti(Dell(anno, tutti), anno, c, Gruppo.FERMO);
        return n == 0 ? new StatoAnno("Nessuno si ferma", SezioniUI.Colore.VERDE, "") : new StatoAnno(n == 1 ? "1 si ferma" : n + " si fermano", SezioniUI.Colore.ARANCIO, "");
    }

    // ------------------------------------------------------------------------------------------------ che cosa dicono i movimenti

    record Fatto(String titolo, String testo) {
    }

    /** Solo fatti: mai che manca qualcosa. */
    static List<Fatto> Fatti(Wallet w, int anno, Contorno c) {
        List<Fatto> l = new ArrayList<>();
        LocalDate letto = c.Letto(w);
        int dopo = 0;
        for (Map.Entry<YearMonth, Integer> m : w.mesi.entrySet()) if (m.getKey().getYear() > anno) dopo += m.getValue();
        if (dopo > 0) l.add(new Fatto("Prosegue dopo il " + anno, Numero(dopo) + (dopo == 1 ? " movimento" : " movimenti") + " dal 01/01/" + (anno + 1) + ", l'ultimo il " + Data(w.ultimo) + "."));
        else if (w.Vuoto()) l.add(new Fatto("Dopo il " + Data(w.ultimo) + " è vuoto", w.soloArrotondamenti ? "Restano solo arrotondamenti." : "Non resta nessuna moneta."));
        if (letto != null) l.add(new Fatto("Letto il " + Data(letto), "Lo scarico di quel giorno non ha trovato movimenti dopo il " + Data(w.ultimo) + "."));
        else if (dopo == 0 && w.ultimoDocumento != null && w.ultimoDocumento.via == Via.CSV) {
            l.add(new Fatto("L'ultimo movimento viene da un file", w.ultimoDocumento.nome + ", importato il " + Data(w.ultimoDocumento.Importato()) + "."));
        }
        if (w.silenzio != null) l.add(new Fatto("C'è un periodo di " + Durata(w.silenzio[0], w.silenzio[1]) + " senza movimenti", "Fra il " + Data(w.silenzio[0]) + " e il " + Data(w.silenzio[1])
                + ".\nPrima e dopo ce ne sono."));
        if (w.documenti.isEmpty()) {
            if (w.Principale() == Via.A_MANO) l.add(new Fatto("I movimenti sono scritti a mano", "Non c'è un file da cui aggiornarli."));
            else l.add(new Fatto("I documenti di origine non sono registrati", "I movimenti sono stati importati quando il programma non li conservava ancora."));
        }
        return l;
    }

    private static final int MONETE_MOSTRATE = 3;

    /** {@code 0,88 ETH, 31,25 SOL e altre 2 monete}. */
    static String Resti(Wallet w) {
        StringJoiner s = new StringJoiner(", ");
        for (Resto r : w.resti.subList(0, Math.min(MONETE_MOSTRATE, w.resti.size()))) {
            BigDecimal q = r.qta();
            //quattro cifre dopo la virgola bastano, se la quantità non sparisce
            if (q.compareTo(new BigDecimal("0.001")) >= 0) q = q.setScale(Math.min(4, Math.max(0, q.scale())), RoundingMode.HALF_UP);
            s.add(Principale_SaldiNegativi.Quantita(q.stripTrailingZeros()) + " " + r.moneta());
        }
        int altre = w.resti.size() - MONETE_MOSTRATE;
        return s + (altre <= 0 ? "" : altre == 1 ? " e un'altra moneta" : " e altre " + altre + " monete");
    }

    // ------------------------------------------------------------------------------------------------ con che cosa si aggiorna

    enum Azione {
        API("Scarica i nuovi movimenti", "Aggiorna", "Apre Exchange API, con questo exchange già scelto"),
        CATENA("Scarica dalla blockchain", "Aggiorna", "Apre Gestione Portafogli, con questo wallet già scelto"),
        A_MANO("Aggiungi un movimento", "Nuovo", "Apre un movimento nuovo su questo wallet"),
        CSV("Carica i suoi file", "Upload", "Apre Carica un file, con questo exchange già scelto se il programma ha il suo formato");

        final String testo, icona, aiuto;

        Azione(String testo, String icona, String aiuto) {
            this.testo = testo;
            this.icona = icona;
            this.aiuto = aiuto;
        }
    }

    /** @param conChiave gli exchange con una chiave API */
    static Azione ComeSiAggiorna(Wallet w, Set<String> conChiave) {
        return w.Catena() ? Azione.CATENA : conChiave.contains(w.chiave) ? Azione.API : w.Principale() == Via.A_MANO ? Azione.A_MANO : Azione.CSV;
    }

    // ------------------------------------------------------------------------------------------------ testi

    static String Data(LocalDate g) {
        return g.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    }

    static String Mese(LocalDate g) {
        return g.getMonth().getDisplayName(TextStyle.FULL, Locale.ITALY);
    }

    /** {@code ad agosto}, {@code a luglio}. */
    private static String A(String mese) {
        return (mese.startsWith("a") ? "ad " : "a ") + mese;
    }

    static String Durata(LocalDate a, LocalDate b) {
        long mesi = ChronoUnit.MONTHS.between(a, b);
        return mesi < 1 ? ChronoUnit.DAYS.between(a, b) + " giorni" : mesi == 1 ? "un mese" : mesi < 24 ? mesi + " mesi" : mesi / 12 + " anni";
    }

    static String Numero(long n) {
        return String.format(Locale.ITALY, "%,d", n);
    }
}
