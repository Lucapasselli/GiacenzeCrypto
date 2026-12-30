package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Gli scambi con più monete cedute o ricevute insieme, e l'opzione che dà loro un costo unico (29/12/2026, decisione dell'utente).
 *
 * <p>La riga di un movimento ha una moneta che esce e una che entra, quindi l'importazione divide uno scambio con più monete in tante coppie, con le quantità in
 * proporzione al valore. Senza l'opzione ogni coppia porta il costo dei suoi lotti: il totale è giusto, ma le unità ricevute hanno costi diversi e quale esce per prima
 * dipende dall'ordine delle righe, cioè dal nome della moneta o dall'indirizzo del contratto. Con l'opzione <b>ogni unità di una moneta ha lo stesso costo, sia quando esce
 * sia quando entra</b>. Le righe restano quelle, cambiano solo i costi scritti dal motore ({@code Calcoli_PlusvalenzeNew.ElaboraScambioMultiplo}).</p>
 *
 * <p>Quali righe sono uno scambio solo: quelle che ha diviso il programma, dove le quantità sono una stima. Due scambi veri nello stesso secondo non si toccano. Si
 * riconoscono dall'ID, {@code data_wallet_n_m_categoria}: stesso inizio, e la numerazione che dà chi divide ({@code 1_1, 2_1}, nelle prime versioni {@code 2_1, 2_2}). Due
 * ordini diversi con lo stesso inizio si distinguono perché chi cerca un ID libero aumenta solo il quarto campo ({@code 1_1, 1_2}).</p>
 *
 * <p>Da non rompere:</p>
 * <ul>
 * <li>Il motore elabora le righe di uno scambio tutte insieme, quando arriva alla prima. Chi segue l'ordine del motore usa {@link #Ordine} e {@link #NellOrdine}, mai l'ID.</li>
 * <li>Un punto di ripartenza non può stare fra la prima e l'ultima riga di uno scambio.</li>
 * <li>Chi legge i costi dalle righe ({@code [16]} e {@code [17]}: quadro RT, <i>Giacenze a data</i>) segue da solo. Su una riga di uno scambio che non realizza i due
 * possono essere diversi, è la somma dello scambio che torna.</li>
 * </ul>
 */
final class ScambiMultipli {

    private ScambiMultipli() {
    }

    static final String OPZIONE = "Plusvalenze_CostoUnicoScambiMultipli";

    /** Gli scambi dell'ultima passata, per ID di ogni loro riga. Vuota senza l'opzione. */
    private static volatile Map<String, List<String[]>> scambi = Map.of();

    static boolean Attiva() {
        return "SI".equalsIgnoreCase(DatabaseH2.Pers_Opzioni_Leggi(OPZIONE, "NO"));
    }

    /** Prepara gli scambi per la passata del motore. Si chiama insieme alle impronte, che li contengono. */
    static void Prepara(Collection<String[]> movimenti) {
        Map<String, List<String[]>> m = new HashMap<>();
        if (Attiva()) for (List<String[]> l : Trova(movimenti)) for (String[] v : l) m.put(v[0], l);
        scambi = m;
    }

    /** @return le righe dello scambio di cui fa parte questa, nell'ordine in cui si elaborano, {@code null} se è un movimento come gli altri */
    static List<String[]> Righe(String id) {
        return scambi.get(id);
    }

    /** Tutti gli scambi dell'archivio, per ID di ogni loro riga, anche con l'opzione spenta. Serve a mostrarli: per i costi c'è {@link #Righe}. */
    static Map<String, List<String[]>> DellArchivio() {
        Map<String, List<String[]>> m = new HashMap<>();
        for (List<String[]> l : Trova(Principale.MappaCryptoWallet.values())) for (String[] v : l) m.put(v[0], l);
        return m;
    }

    /** Lo stesso per una riga sola, guardando solo quelle con lo stesso inizio dell'ID. @return {@code null} se è un movimento come gli altri */
    static List<String[]> Insieme(String[] v) {
        String[] id = v[0].split("_");
        if (id.length != 5) return null;
        String inizio = id[0] + "_" + id[1] + "_";
        for (List<String[]> l : Trova(Principale.MappaCryptoWallet.subMap(inizio, inizio + '\uffff').values())) for (String[] x : l) if (x[0].equals(v[0])) return l;
        return null;
    }

    /** Per l'impronta del ricalcolo incrementale: una riga in più o in meno cambia i costi di tutte le altre. */
    static String DatiImpronta(String id) {
        List<String[]> l = scambi.get(id);
        if (l == null) return "";
        StringBuilder b = new StringBuilder();
        for (String[] v : l) b.append(v[0]).append('|');
        return b.toString();
    }

    // ------------------------------------------------------------------------------------------------ quali righe

    /** Gli scambi con più monete fra questi movimenti, senza guardare l'opzione. Le righe sono nell'ordine in cui arrivano. */
    static List<List<String[]>> Trova(Collection<String[]> movimenti) {
        Map<String, List<String[]>> vicine = new TreeMap<>();
        for (String[] v : movimenti) {
            String[] id = Segmenti(v);
            if (id != null) vicine.computeIfAbsent(id[0] + "_" + id[1] + "|" + v[3] + "|" + v[4], k -> new ArrayList<>()).add(v);
        }
        List<List<String[]>> trovati = new ArrayList<>();
        for (List<String[]> l : vicine.values()) {
            if (l.size() < 2) continue;
            Map<Integer, List<String[]>> perQuarto = new TreeMap<>(), perTerzo = new TreeMap<>();
            for (String[] v : l) perQuarto.computeIfAbsent(Numero(v, 3), k -> new ArrayList<>()).add(v);
            for (List<String[]> x : perQuarto.values()) {
                if (x.size() > 1) Aggiungi(trovati, x);
                else perTerzo.computeIfAbsent(Numero(x.get(0), 2), k -> new ArrayList<>()).add(x.get(0));
            }
            //la numerazione delle prime versioni: il terzo campo dice quante righe sono, il quarto quale
            perTerzo.forEach((quante, x) -> {
                if (x.size() > 1 && x.size() <= quante && x.stream().allMatch(v -> Numero(v, 3) <= quante)) Aggiungi(trovati, x);
            });
        }
        return trovati;
    }

    /**
     * Chi divide scrive una riga per ogni coppia fra le monete cedute e quelle ricevute: se ne manca una, o si ripete, non è uno scambio solo. Serve anche una cripto che
     * stia su più righe, o non c'è nessun costo in comune: due cripto vendute insieme in euro, o comprate insieme con euro, hanno già ognuna il suo.
     */
    private static void Aggiungi(List<List<String[]>> trovati, List<String[]> l) {
        Set<String> escono = new HashSet<>(), entrano = new HashSet<>(), coppie = new HashSet<>();
        boolean comune = false;
        for (String[] v : l) {
            escono.add(v[8]);
            entrano.add(v[11]);
            coppie.add(v[8] + "\n" + v[11]);
            comune |= !"FIAT".equalsIgnoreCase(v[9]) && l.stream().filter(x -> x[8].equals(v[8])).count() > 1 || !"FIAT".equalsIgnoreCase(v[12]) && l.stream().filter(x -> x[11].equals(v[11])).count() > 1;
        }
        if (comune && coppie.size() == l.size() && l.size() == escono.size() * entrano.size() && java.util.Collections.disjoint(escono, entrano)) trovati.add(List.copyOf(l));
    }

    /** I cinque pezzi dell'ID, {@code null} se la riga non può far parte di uno scambio con più monete. */
    private static String[] Segmenti(String[] v) {
        if (v == null || v.length <= GruppoOperazione.CAMPO || v[8].isBlank() || v[11].isBlank() || v[9].isBlank() || v[12].isBlank() || "AU".equalsIgnoreCase(v[22])) return null;
        String[] id = v[0].split("_");
        if (id.length != 5 || !Funzioni.isNumeric(id[2], false) || !Funzioni.isNumeric(id[3], false)) return null;
        if (!id[4].equals("SC") && !id[4].equals("AC") && !id[4].equals("VC")) return null;
        if (!Funzioni.isNumeric(v[10], false) || !Funzioni.isNumeric(v[13], false)) return null;
        //una procedura di fallimento ha i suoi costi, moneta per moneta, e i derivati la loro pila
        return GruppoOperazione.Chiave(v).startsWith(FallimentiPiattaforme.PREFISSO_CHIAVE) || DeduzioneCommissioni.DeiDerivati(v) ? null : id;
    }

    private static int Numero(String[] v, int segmento) {
        return new BigDecimal(v[0].split("_")[segmento].trim()).intValue();
    }

    // ------------------------------------------------------------------------------------------------ l'ordine del motore

    /** Il posto di un movimento nell'ordine in cui il motore li elabora: le righe di uno scambio con più monete passano tutte insieme alla prima. */
    static final Comparator<String> ORDINE = ScambiMultipli::Ordine;

    static int Ordine(String a, String b) {
        int c = String.CASE_INSENSITIVE_ORDER.compare(Primo(a), Primo(b));
        return c != 0 ? c : String.CASE_INSENSITIVE_ORDER.compare(a, b);
    }

    /** @return l'ID con cui comincia lo scambio di questa riga, lo stesso ID se è un movimento come gli altri */
    static String Primo(String id) {
        List<String[]> l = scambi.get(id);
        return l == null ? id : l.get(0)[0];
    }

    /** Gli stessi movimenti, già in ordine di ID, nell'ordine in cui il motore li elabora. */
    static Collection<String[]> NellOrdine(Collection<String[]> movimenti) {
        if (scambi.isEmpty()) return movimenti;
        List<String[]> l = new ArrayList<>(movimenti.size());
        for (String[] v : movimenti) {
            List<String[]> s = scambi.get(v[0]);
            if (s == null) l.add(v);
            else if (s.get(0) == v) l.addAll(s);
        }
        return l;
    }

    // ------------------------------------------------------------------------------------------------ le righe con la stessa moneta

    /** Le righe dello scambio che fanno entrare la stessa moneta: i loro lotti hanno lo stesso costo per unità. Una sola riga se non è uno scambio con più monete. */
    static List<String[]> StessaEntrata(String[] v) {
        return Stessa(v, 11);
    }

    static List<String[]> StessaUscita(String[] v) {
        return Stessa(v, 8);
    }

    private static List<String[]> Stessa(String[] v, int moneta) {
        List<String[]> l = scambi.get(v[0]);
        return l == null ? java.util.Collections.singletonList(v) : l.stream().filter(x -> x[moneta].equals(v[moneta])).toList();
    }

    /** Divide un importo in proporzione ai pesi, con i decimali chiesti: l'ultima parte prende quello che resta, così la somma è esatta. */
    static List<BigDecimal> Dividi(BigDecimal importo, List<BigDecimal> pesi, int decimali) {
        BigDecimal tutti = pesi.stream().reduce(BigDecimal.ZERO, BigDecimal::add), dato = BigDecimal.ZERO;
        List<BigDecimal> l = new ArrayList<>();
        for (int i = 0; i < pesi.size(); i++) {
            BigDecimal x = i == pesi.size() - 1 ? importo.subtract(dato) : tutti.signum() == 0 ? BigDecimal.ZERO : importo.multiply(pesi.get(i)).divide(tutti, decimali, RoundingMode.HALF_UP);
            l.add(x);
            dato = dato.add(x);
        }
        return l;
    }

    // ------------------------------------------------------------------------------------------------ dichiarazioni e testi

    /** @return vero se l'opzione è accesa e fino a quell'anno c'è uno scambio con più monete: il costo cambiato si vede anche nelle vendite degli anni dopo */
    static boolean InfluisceFinoAllAnno(int anno) {
        if (!Attiva()) return false;
        String dopo = "" + (anno + 1);
        return !Trova(Principale.MappaCryptoWallet.values().stream().filter(v -> v != null && v[1] != null && v[1].compareTo(dopo) < 0).toList()).isEmpty();
    }

    /** Quanti sono fra i movimenti dell'archivio, per la pagina delle opzioni. */
    static String Quanti() {
        int n = Trova(Principale.MappaCryptoWallet.values()).size();
        return n == 0 ? "Nei tuoi movimenti non ci sono scambi con più monete." : n == 1 ? "Nei tuoi movimenti ce n'è 1." : "Nei tuoi movimenti ce ne sono " + Principale_SituazioneImport.Numero(n) + ".";
    }
}
