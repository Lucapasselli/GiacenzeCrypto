package com.giacenzecrypto.giacenze_crypto;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import org.dhatim.fastexcel.Workbook;
import org.dhatim.fastexcel.Worksheet;

/**
 * Giustificativi di spesa degli acquisti (16/12/2026): per ogni euro entrato dall'esterno, il documento che lo dimostra.
 *
 * <p>Che movimenti siano «acquisti» lo decide una regola sola, quella del <i>Capitale investito</i> della Dashboard
 * ({@link Principale_Dashboard#Contributo}): depositi FIAT e acquisti diretti con carta o contanti, senza giroconti fra propri
 * wallet. Il bonifico della banca corrisponde al <b>deposito</b> sull'exchange, non allo scambio euro contro cripto, che è pagato
 * con euro già depositati: il giustificativo si allega al deposito.
 *
 * <p>Il legame è quello dei documenti di supporto del campo {@code [41]} ({@link DocumentiFonte#AggiungiSupporto}): un documento
 * su N movimenti (un estratto conto annuale), più documenti su un movimento. Si collega alla <b>sola riga</b> scelta, mai al suo
 * gruppo {@code [20]} ({@code CollegaAlGruppo}): annullare una classificazione toglie dagli originali i supporti trovati sui
 * movimenti generati, e un documento messo a mano su un originale deve restare.
 *
 * <p>Informativo: il campo {@code [41]} è fuori da {@code Impronta()}, quindi niente ricalcolo né golden master. Le modifiche
 * restano in memoria fino a Salva, come tutte le altre sulla mappa dei movimenti.
 *
 * <p>Nello stile delle estrazioni recenti: metodi {@code static}, nessun campo Swing, nessun riferimento a {@link Principale}.
 */
public final class Principale_Giustificativi {

    private Principale_Giustificativi() {
    }

    /** Come sta un movimento rispetto ai documenti che lo giustificano. */
    public enum Stato {
        COPERTO("Coperto"),
        /** Ha un giustificativo, ma nessuno di quelli con un periodo indicato comprende la data del movimento. */
        FUORI_PERIODO("Coperto, ma fuori periodo"),
        /** Ha solo una nota «non richiede giustificativo». */
        NON_RICHIESTO("Non richiesto"),
        NON_COPERTO("Non coperto");

        public final String testo;

        Stato(String testo) {
            this.testo = testo;
        }

        /** @return {@code true} se resta qualcosa da fare: nessun documento, o solo documenti di un altro periodo */
        public boolean DaGiustificare() {
            return this == NON_COPERTO || this == FUORI_PERIODO;
        }
    }

    /** Un movimento da giustificare, con i documenti che ha adesso. */
    public record Riga(String[] v, String id, String giorno, String wallet, String tipo, BigDecimal importo,
            List<DocumentiFonte.Documento> giustificativi, List<DocumentiFonte.Documento> note, Stato stato) {

        /** I nomi dei documenti collegati, giustificativi prima delle note, per la colonna della tabella. */
        public String nomiDocumenti() {
            List<String> n = new ArrayList<>();
            for (DocumentiFonte.Documento d : giustificativi) n.add(Etichetta(d));
            for (DocumentiFonte.Documento d : note) n.add("Nota: " + Etichetta(d));
            return String.join(", ", n);
        }
    }

    /** Conteggi e importi di un gruppo di acquisti, divisi per stato: un fuori periodo non è fra i coperti (24/12/2026). */
    public record Totali(int movimenti, BigDecimal euro, int coperti, BigDecimal euroCoperti, int fuoriPeriodo, BigDecimal euroFuoriPeriodo,
            int nonRichiesti, BigDecimal euroNonRichiesti, int nonCoperti, BigDecimal euroNonCoperti) {

        /** @return quanti acquisti restano da giustificare ({@link Stato#DaGiustificare}) */
        public int daGiustificare() {
            return fuoriPeriodo + nonCoperti;
        }

        public BigDecimal euroDaGiustificare() {
            return euroFuoriPeriodo.add(euroNonCoperti);
        }
    }

    /** @return il testo con cui un documento si presenta all'utente: la descrizione se c'è, altrimenti il nome del file */
    public static String Etichetta(DocumentiFonte.Documento d) {
        return !Funzioni.noData(d.Descrizione) ? d.Descrizione : d.NomeOriginale;
    }

    //=====================================================================================================
    //=== SELEZIONE DELLE RIGHE
    //=====================================================================================================
    /**
     * @return {@code true} se il movimento è un acquisto da giustificare: la regola del Capitale investito della Dashboard,
     *         scritta una volta sola
     */
    public static boolean DaGiustificare(String[] v) {
        return v != null && v.length > 41 && v[0] != null && v[0].length() >= 8
                && Principale_Dashboard.Contributo(Principale_Dashboard.Voce.INVESTITO, v) != null;
    }

    /** @return la descrizione del tipo di movimento: deposito FIAT o acquisto diretto con carta o contanti */
    static String Tipo(String[] v) {
        String categoria = v[0].substring(v[0].lastIndexOf('_') + 1).trim().toUpperCase();
        return categoria.equals("DF") ? "Deposito FIAT" : "Acquisto diretto";
    }

    /** @return il giorno del movimento ({@code yyyy-MM-dd}), dal prefisso dell'ID che porta anche i secondi */
    static String Giorno(String[] v) {
        String d = v[0].substring(0, 8);
        return d.substring(0, 4) + "-" + d.substring(4, 6) + "-" + d.substring(6, 8);
    }

    /** I documenti del registro per id, senza quelli di cui è in coda la cancellazione. Una sola lettura per tutta la tabella. */
    private static Map<Integer, DocumentiFonte.Documento> Registro() {
        Map<Integer, DocumentiFonte.Documento> m = new HashMap<>();
        for (DocumentiFonte.Documento d : DocumentiFonte.Elenco()) m.put(d.Id, d);
        return m;
    }

    /** Tutti i movimenti da giustificare della mappa, dal più vecchio. */
    public static List<Riga> Righe() {
        return Righe(Principale.MappaCryptoWallet.values());
    }

    /** I movimenti da giustificare fra quelli dati, dal più vecchio. */
    public static List<Riga> Righe(Collection<String[]> Movimenti) {
        Map<Integer, DocumentiFonte.Documento> registro = Registro();
        List<Riga> righe = new ArrayList<>();
        for (String[] v : Movimenti) {
            if (!DaGiustificare(v)) continue;
            BigDecimal importo = Principale_Dashboard.Contributo(Principale_Dashboard.Voce.INVESTITO, v);
            List<DocumentiFonte.Documento> giust = new ArrayList<>();
            List<DocumentiFonte.Documento> note = new ArrayList<>();
            for (int id : DocumentiFonte.Supporti(v[41])) {
                DocumentiFonte.Documento d = registro.get(id);
                if (d == null) continue;
                if (d.EGiustificativo()) giust.add(d);
                else if (d.ENota()) note.add(d);
            }
            String giorno = Giorno(v);
            righe.add(new Riga(v, v[0], giorno, v.length > 3 && v[3] != null ? v[3].trim() : "", Tipo(v), importo,
                    List.copyOf(giust), List.copyOf(note), StatoDi(giorno, giust, note)));
        }
        righe.sort(Comparator.comparing(Riga::id));
        return righe;
    }

    /**
     * Lo stato di un movimento. Un giustificativo senza periodo indicato vale sempre: l'utente non ha detto cosa copre, e il
     * controllo non inventa un'incoerenza. Con più giustificativi basta che uno comprenda la data.
     */
    static Stato StatoDi(String Giorno, List<DocumentiFonte.Documento> Giustificativi, List<DocumentiFonte.Documento> Note) {
        if (!Giustificativi.isEmpty()) {
            for (DocumentiFonte.Documento d : Giustificativi) {
                if (d.CopreIlGiorno(Giorno)) return Stato.COPERTO;
            }
            return Stato.FUORI_PERIODO;
        }
        return Note.isEmpty() ? Stato.NON_COPERTO : Stato.NON_RICHIESTO;
    }

    /** @return gli anni dei movimenti da giustificare, dal più recente */
    public static List<String> Anni(Collection<Riga> Righe) {
        TreeSet<String> anni = new TreeSet<>(Comparator.reverseOrder());
        for (Riga r : Righe) anni.add(r.giorno().substring(0, 4));
        return new ArrayList<>(anni);
    }

    /** @return conteggi e importi delle righe date */
    public static Totali Somma(Collection<Riga> Righe) {
        int[] quanti = new int[Stato.values().length];
        BigDecimal[] euro = new BigDecimal[quanti.length];
        java.util.Arrays.fill(euro, BigDecimal.ZERO);
        BigDecimal totale = BigDecimal.ZERO;
        for (Riga x : Righe) {
            int i = x.stato().ordinal();
            quanti[i]++;
            euro[i] = euro[i].add(x.importo());
            totale = totale.add(x.importo());
        }
        int c = Stato.COPERTO.ordinal(), f = Stato.FUORI_PERIODO.ordinal(), r = Stato.NON_RICHIESTO.ordinal(), n = Stato.NON_COPERTO.ordinal();
        return new Totali(Righe.size(), totale, quanti[c], euro[c], quanti[f], euro[f], quanti[r], euro[r], quanti[n], euro[n]);
    }

    //=====================================================================================================
    //=== COLLEGARE E SCOLLEGARE
    //=====================================================================================================
    /**
     * Collega un documento a queste righe, e solo a queste ({@link DocumentiFonte#AggiungiSupporto}). Ripassare lo stesso
     * documento non duplica niente.
     *
     * @return quante righe sono cambiate; se è più di zero la mappa va salvata
     */
    public static int Allega(Collection<Riga> Righe, int IdDocumento) {
        int n = 0;
        if (IdDocumento <= 0) return 0;
        for (Riga r : Righe) {
            if (DocumentiFonte.AggiungiSupporto(r.v(), IdDocumento)) n++;
        }
        return n;
    }

    /** Toglie un documento da queste righe, i movimenti e il documento restano. @return quante righe sono cambiate */
    public static int Scollega(Collection<Riga> Righe, int IdDocumento) {
        int n = 0;
        for (Riga r : Righe) {
            if (DocumentiFonte.TogliSupporti(r.v(), List.of(IdDocumento))) n++;
        }
        return n;
    }

    /** I documenti che si possono collegare a un acquisto: giustificativi e note già archiviati, dal più recente. */
    public static List<DocumentiFonte.Documento> DocumentiDisponibili() {
        List<DocumentiFonte.Documento> elenco = new ArrayList<>();
        for (DocumentiFonte.Documento d : DocumentiFonte.Elenco()) {
            if (d.EGiustificativo() || d.ENota()) elenco.add(d);
        }
        return elenco;
    }

    /**
     * I giustificativi già archiviati il cui periodo comprende il giorno di <b>tutte</b> le righe, dal periodo più corto (il più preciso).
     * Guarda solo le date: può proporre l'estratto di un conto che non c'entra, quindi è un elenco da cui l'utente sceglie e non collega
     * niente da solo. Un periodo mancante o a metà non dice che giorni copre, e resta fuori. Restano fuori anche i documenti che tutte le
     * righe hanno già.
     */
    public static List<DocumentiFonte.Documento> CheComprendono(Collection<Riga> Righe, Collection<DocumentiFonte.Documento> Documenti) {
        Map<DocumentiFonte.Documento, Long> durata = new LinkedHashMap<>();
        for (DocumentiFonte.Documento d : Documenti) {
            if (Righe.isEmpty() || !d.EGiustificativo()) continue;
            Principale_CoperturaRapporti.Intervallo p = Principale_CoperturaRapporti.Periodo(d);
            if (p == null || !Righe.stream().allMatch(r -> d.CopreIlGiorno(r.giorno()))) continue;
            if (Righe.stream().allMatch(r -> r.giustificativi().stream().anyMatch(x -> x.Id == d.Id))) continue;
            durata.put(d, p.giorni());
        }
        List<DocumentiFonte.Documento> elenco = new ArrayList<>(durata.keySet());
        elenco.sort(Comparator.comparing((DocumentiFonte.Documento d) -> durata.get(d)).thenComparing(d -> d.PeriodoDal).thenComparingInt(d -> d.Id));
        return elenco;
    }

    /** @return quanti acquisti usa ogni documento, giustificativo o nota, per id */
    public static Map<Integer, Integer> Usi(Collection<Riga> Righe) {
        Map<Integer, Integer> usi = new HashMap<>();
        for (Riga r : Righe) {
            for (DocumentiFonte.Documento d : r.giustificativi()) usi.merge(d.Id, 1, Integer::sum);
            for (DocumentiFonte.Documento d : r.note()) usi.merge(d.Id, 1, Integer::sum);
        }
        return usi;
    }

    /** @return {@code {primo, ultimo}} giorno delle righe ({@code yyyy-MM-dd}), il periodo da proporre per un documento nuovo */
    public static String[] PeriodoDelleRighe(Collection<Riga> Righe) {
        String dal = "", al = "";
        for (Riga r : Righe) {
            if (dal.isEmpty() || r.giorno().compareTo(dal) < 0) dal = r.giorno();
            if (al.isEmpty() || r.giorno().compareTo(al) > 0) al = r.giorno();
        }
        return new String[]{dal, al};
    }

    /**
     * Il periodo da proporre per un documento nuovo: se tutte le righe sono dello stesso anno, l'anno intero (un estratto conto
     * annuale copre da gennaio a dicembre anche se i bonifici sono solo da maggio), altrimenti dal primo all'ultimo giorno delle righe.
     *
     * @return {@code {primo, ultimo}} ({@code yyyy-MM-dd}), vuoti se non ci sono righe
     */
    public static String[] PeriodoProposto(Collection<Riga> Righe) {
        String[] p = PeriodoDelleRighe(Righe);
        if (!p[0].isEmpty() && p[0].substring(0, 4).equals(p[1].substring(0, 4))) {
            return new String[]{p[0].substring(0, 4) + "-01-01", p[0].substring(0, 4) + "-12-31"};
        }
        return p;
    }

    //=====================================================================================================
    //=== FASCICOLO PER IL CONTROLLO
    //=====================================================================================================
    /** Nome della sottocartella con i documenti scompattati, dentro il fascicolo. */
    public static final String CARTELLA_DOCUMENTI = "Documenti";

    /**
     * Scrive il fascicolo di un anno: {@code Elenco acquisti <anno>.xlsx} e, in {@value #CARTELLA_DOCUMENTI}, i documenti
     * collegati ai movimenti dell'anno scompattati col nome originale. È quello che si consegna in un controllo. L'Excel ha un
     * foglio per i movimenti (uno per riga, con i documenti che lo giustificano) e uno per i documenti.
     *
     * @param Anno l'anno, {@code yyyy}
     * @param Righe tutte le righe: ne entrano solo quelle dell'anno
     * @param Cartella la cartella del fascicolo, creata se manca
     * @return quanti documenti sono stati scritti
     * @throws IOException se un file non si scrive
     */
    public static int EsportaFascicolo(String Anno, Collection<Riga> Righe, File Cartella) throws IOException {
        List<Riga> dellAnno = new ArrayList<>();
        for (Riga r : Righe) {
            if (r.giorno().startsWith(Anno)) dellAnno.add(r);
        }
        if (!Cartella.isDirectory() && !Cartella.mkdirs()) throw new IOException("impossibile creare la cartella " + Cartella);
        File cartellaDocumenti = new File(Cartella, CARTELLA_DOCUMENTI);

        //Prima i documenti, per conoscere il nome con cui ognuno è stato scritto: l'Excel lo riporta
        Map<Integer, DocumentiFonte.Documento> documenti = new LinkedHashMap<>();
        Map<Integer, Integer> movimentiPerDocumento = new HashMap<>();
        for (Riga r : dellAnno) {
            for (DocumentiFonte.Documento d : r.giustificativi()) {
                documenti.putIfAbsent(d.Id, d);
                movimentiPerDocumento.merge(d.Id, 1, Integer::sum);
            }
            for (DocumentiFonte.Documento d : r.note()) {
                documenti.putIfAbsent(d.Id, d);
                movimentiPerDocumento.merge(d.Id, 1, Integer::sum);
            }
        }
        Map<Integer, String> nomiScritti = new HashMap<>();
        for (DocumentiFonte.Documento d : documenti.values()) {
            File f = DocumentiFonte.EsportaDecompressoSenzaDuplicati(d.Id, cartellaDocumenti);
            nomiScritti.put(d.Id, f == null ? "" : CARTELLA_DOCUMENTI + "/" + f.getName());
        }

        File excel = new File(Cartella, "Elenco acquisti " + Anno + ".xlsx");
        try (FileOutputStream fos = new FileOutputStream(excel)) {
            Workbook wb = new Workbook(fos, "GiacenzeCrypto", "1.0");
            Worksheet ws = wb.newWorksheet("Acquisti " + Anno);
            String[] intestazioni = {"Data", "Wallet", "Tipo", "Importo €", "Stato", "Documenti", "File"};
            for (int c = 0; c < intestazioni.length; c++) ws.value(0, c, intestazioni[c]);
            int riga = 1;
            for (Riga r : dellAnno) {
                DataExcel.Scrivi(ws, riga, 0, r.giorno());
                ws.value(riga, 1, r.wallet());
                ws.value(riga, 2, r.tipo());
                ws.value(riga, 3, r.importo().doubleValue());
                ws.value(riga, 4, r.stato().testo);
                ws.value(riga, 5, r.nomiDocumenti());
                List<String> file = new ArrayList<>();
                for (DocumentiFonte.Documento d : r.giustificativi()) {
                    if (!Funzioni.noData(nomiScritti.get(d.Id))) file.add(nomiScritti.get(d.Id));
                }
                ws.value(riga, 6, String.join(", ", file));
                riga++;
            }
            Worksheet wd = wb.newWorksheet("Documenti");
            String[] intestazioniDoc = {"Id", "Tipo", "Descrizione", "Nome originale", "Dal", "Al", "Movimenti dell'anno", "File"};
            for (int c = 0; c < intestazioniDoc.length; c++) wd.value(0, c, intestazioniDoc[c]);
            int rigaDoc = 1;
            for (DocumentiFonte.Documento d : documenti.values()) {
                wd.value(rigaDoc, 0, d.Id);
                wd.value(rigaDoc, 1, d.ENota() ? "Nota" : "Giustificativo");
                wd.value(rigaDoc, 2, d.Descrizione);
                wd.value(rigaDoc, 3, d.NomeOriginale);
                DataExcel.Scrivi(wd, rigaDoc, 4, d.PeriodoDal);
                DataExcel.Scrivi(wd, rigaDoc, 5, d.PeriodoAl);
                wd.value(rigaDoc, 6, movimentiPerDocumento.getOrDefault(d.Id, 0));
                wd.value(rigaDoc, 7, nomiScritti.getOrDefault(d.Id, ""));
                rigaDoc++;
            }
            wb.finish();
        }
        int scritti = 0;
        for (String n : nomiScritti.values()) {
            if (!n.isEmpty()) scritti++;
        }
        return scritti;
    }
}
