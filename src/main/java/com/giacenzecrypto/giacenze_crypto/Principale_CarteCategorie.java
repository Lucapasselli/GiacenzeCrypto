package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Le categorie delle spese con carta della scheda <i>Carte</i> ({@link GUI_Carte}). <b>Informative</b>: non entrano nelle righe dei
 * movimenti, in nessun calcolo, in {@code Epoca()} o nelle dichiarazioni.
 *
 * <p>Una categoria si dà solo a spese e rimborsi (il rimborso eredita quella dell'esercente della spesa, così il totale di una categoria
 * è al netto). Ricariche, contanti, commissioni e altri movimenti restano col loro tipo. Precedenza, in {@link #Categoria}:</p>
 * <ol>
 * <li>la scelta dell'utente sull'esercente (o sul singolo movimento, se l'esercente non si conosce), in {@code personale.mv.db};</li>
 * <li>il codice MCC scritto nelle note dall'abbinamento del CSV della carta MiniPay;</li>
 * <li>le parole chiave del file {@code config/varie/CategorieSpese.json} sul nome dell'esercente, parola intera o inizio di parola;</li>
 * <li>{@link #DA_CLASSIFICARE}.</li>
 * </ol>
 *
 * <p><b>L'esercente</b>: per la carta Crypto.com è la descrizione del CSV, senza {@code Refund:}/{@code Refund reversal:} e senza il
 * prefisso {@code Crv*}. Per le carte che spendono cripto la descrizione è la causale generica («Pagamento con carta MiniPay»): l'esercente
 * c'è solo nelle note scritte dall'abbinamento del file della carta ({@link MiniPay_SpeseCarta#MARCATORE}, {@link EtherFi_SpeseCarta#MARCATORE}, {@link OKX_SpeseCarta#MARCATORE}).
 * Senza, la categoria si sceglie movimento per movimento (chiave {@code movimento:<ID>}). La chiave di un esercente è prudente
 * ({@link #ChiaveEsercente}): toglie solo maiuscole, punteggiatura e le parole con cifre (numeri d'ordine), mai fusioni approssimate.</p>
 */
final class Principale_CarteCategorie {

    private Principale_CarteCategorie() {}

    /** Nome del file in {@code config/varie/}, senza estensione. */
    static final String NOME = "CategorieSpese";
    /** La categoria di una spesa che nessuna regola riconosce e che l'utente non ha ancora scelto. */
    static final String DA_CLASSIFICARE = "Da classificare";
    /** Prefisso della chiave di un movimento senza esercente. */
    static final String PREFISSO_MOVIMENTO = "movimento:";

    private static final Pattern MCC = Pattern.compile("\\bMCC (\\d{4})\\b");
    private static final Pattern RIMBORSO = Pattern.compile("^(?i)refund(\\s+reversal)?\\s*:\\s*");
    private static final Pattern CRV = Pattern.compile("^(?i)crv\\s*\\*\\s*");

    /** Una categoria del file: nome, codici MCC e parole chiave già pronte per il confronto (vedi {@link #Normalizza}). */
    record Categoria(String nome, Set<String> mcc, List<String> parole, List<String> prefissi) {}

    /** Le categorie del file, nell'ordine del file (vale la prima che corrisponde). */
    record Regole(List<Categoria> categorie) {
        static final Regole VUOTE = new Regole(List.of());

        /** @return i nomi delle categorie, nell'ordine del file */
        List<String> Nomi() {
            List<String> n = new ArrayList<>();
            for (Categoria c : categorie) n.add(c.nome());
            return n;
        }
    }

    /** @return le regole (disco, poi copia nel jar), vuote se il file non c'è o non si legge: tutto resta da classificare */
    static Regole Carica() {
        Regole r = MappeCausali.CaricaConRipiego(NOME, MappeCausali.Cartella.VARIE, Principale_CarteCategorie::Interpreta);
        return r == null ? Regole.VUOTE : r;
    }

    /** @return le regole, oppure {@code null} se il contenuto non è valido */
    static Regole Interpreta(String contenuto, String nome) {
        if (contenuto == null || contenuto.isBlank()) return null;
        try {
            JSONArray voci = new JSONObject(contenuto).getJSONArray("categorie");
            List<Categoria> categorie = new ArrayList<>();
            for (int i = 0; i < voci.length(); i++) {
                JSONObject v = voci.getJSONObject(i);
                String n = v.optString("nome", "").trim();
                if (n.isEmpty() || n.equalsIgnoreCase(DA_CLASSIFICARE)) continue;
                Set<String> mcc = new LinkedHashSet<>();
                JSONArray m = v.optJSONArray("mcc");
                if (m != null) for (int j = 0; j < m.length(); j++) mcc.add(m.optString(j, "").trim());
                List<String> parole = new ArrayList<>();
                List<String> prefissi = new ArrayList<>();
                JSONArray p = v.optJSONArray("parole");
                if (p != null) {
                    for (int j = 0; j < p.length(); j++) {
                        String s = p.optString(j, "").trim();
                        boolean prefisso = s.endsWith("*");
                        String k = Normalizza(prefisso ? s.substring(0, s.length() - 1) : s).trim();
                        if (k.isEmpty()) continue;
                        (prefisso ? prefissi : parole).add(k);
                    }
                }
                categorie.add(new Categoria(n, Collections.unmodifiableSet(mcc), List.copyOf(parole), List.copyOf(prefissi)));
            }
            return new Regole(List.copyOf(categorie));
        } catch (Exception e) {
            LoggerGC.ScriviErrore("CategorieSpese: " + nome + ".json non interpretabile : " + e);
            return null;
        }
    }

    // ===================================================================================================================
    // Esercente
    // ===================================================================================================================

    /** @return {@code true} se la riga riceve una categoria di spesa (spese e rimborsi), le altre restano col loro tipo */
    static boolean Categorizzabile(Principale_Carte.Voce v) {
        return v != null && (v.tipo() == Principale_Carte.Tipo.SPESA || v.tipo() == Principale_Carte.Tipo.RIMBORSO);
    }

    /**
     * Il nome dell'esercente come si mostra, vuoto se la riga non lo dice (spesa di una carta cripto senza abbinamento del CSV della carta).
     */
    static String Esercente(Principale_Carte.Voce v) {
        if (v == null) return "";
        if (v.idMovimento() == null) {
            String d = v.descrizione() == null ? "" : v.descrizione().trim();
            d = RIMBORSO.matcher(d).replaceFirst("");
            d = CRV.matcher(d).replaceFirst("");
            return d.replaceAll("\\s+", " ").trim();
        }
        return EsercenteDaNote(v.dettaglio());
    }

    /**
     * L'esercente dalle note di un movimento abbinato al file della carta: dopo {@code "Carta MiniPay: "} (o {@code "Carta MiniPay (2/3): "}),
     * {@code "Carta ether.fi: "} e {@code "Carta OKX: "} (o {@code "Carta OKX 1/2: "}), fino alla prima virgola. Vuoto se le note non lo hanno.
     */
    static String EsercenteDaNote(String note) {
        if (note == null || note.isBlank()) return "";
        for (String marcatore : List.of(MiniPay_SpeseCarta.MARCATORE, EtherFi_SpeseCarta.MARCATORE, OKX_SpeseCarta.MARCATORE)) {
            int i = note.indexOf(marcatore);
            while (i >= 0) {
                int dp = note.indexOf(": ", i + marcatore.length());
                //Fra il marcatore e i due punti ci può stare solo il contatore ("(2/3)" di MiniPay, "2/3" di OKX): altrimenti non è una riga di pagamento
                if (dp > 0 && note.substring(i + marcatore.length(), dp).trim().matches("\\(?[0-9/]*\\)?")) {
                    String resto = note.substring(dp + 2);
                    int fine = resto.length();
                    for (String sep : List.of(", ", " | ", "<br>")) {
                        int k = resto.indexOf(sep);
                        if (k >= 0 && k < fine) fine = k;
                    }
                    String e = resto.substring(0, fine).trim();
                    //La riga del valore salvato e dello spread ha lo stesso marcatore ma non è un esercente
                    if (!e.isEmpty() && !e.toLowerCase(Locale.ROOT).startsWith("valore salvato")) return e;
                }
                i = note.indexOf(marcatore, i + marcatore.length());
            }
        }
        return "";
    }

    /** @return il codice MCC scritto nelle note, vuoto se non c'è */
    static String Mcc(Principale_Carte.Voce v) {
        if (v == null || v.dettaglio() == null) return "";
        Matcher m = MCC.matcher(v.dettaglio());
        return m.find() ? m.group(1) : "";
    }

    /** Minuscole, punteggiatura come spazio (la {@code &} resta), spazi singoli, uno spazio ai due lati: il testo su cui si cercano le parole. */
    static String Normalizza(String s) {
        if (s == null) return " ";
        String t = s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}&]+", " ").trim();
        return " " + t + " ";
    }

    /**
     * La chiave di un esercente per la scelta dell'utente: il nome normalizzato senza le parole che contengono cifre ({@code Negozio Web*Xy12345}
     * e {@code Negozio Web*Zw99} sono lo stesso esercente). Vuota se non resta niente.
     */
    static String ChiaveEsercente(String esercente) {
        StringBuilder sb = new StringBuilder();
        for (String parola : Normalizza(esercente).trim().split(" ")) {
            if (parola.isEmpty() || parola.matches(".*\\d.*")) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(parola);
        }
        return sb.toString();
    }

    /** La chiave della scelta dell'utente per una riga: l'esercente, o il movimento se l'esercente non si conosce. Vuota se non c'è nessuna delle due. */
    static String Chiave(Principale_Carte.Voce v) {
        String e = Esercente(v);
        String k = ChiaveEsercente(e);
        if (!k.isEmpty()) return k;
        //Un esercente fatto solo di parole con cifre ("7-Eleven 1234"): la chiave è il nome intero, senza togliere niente
        if (!e.isBlank()) return Normalizza(e).trim();
        return v != null && v.idMovimento() != null ? PREFISSO_MOVIMENTO + v.idMovimento() : "";
    }

    // ===================================================================================================================
    // Categoria
    // ===================================================================================================================

    /** @return la categoria che le regole danno a un esercente (MCC prima, poi parole chiave), {@code null} se nessuna corrisponde */
    static String DaRegole(String esercente, String mcc, Regole regole) {
        if (regole == null) return null;
        if (mcc != null && !mcc.isEmpty()) {
            for (Categoria c : regole.categorie()) if (c.mcc().contains(mcc)) return c.nome();
        }
        String testo = Normalizza(esercente);
        if (testo.isBlank()) return null;
        for (Categoria c : regole.categorie()) {
            for (String p : c.parole()) if (testo.contains(" " + p + " ")) return c.nome();
            for (String p : c.prefissi()) if (testo.contains(" " + p)) return c.nome();
        }
        return null;
    }

    /**
     * La categoria di una riga. Per le righe che non sono spese o rimborsi è il loro tipo ({@code Ricarica}, {@code Prelievo di contanti}...).
     *
     * @param scelte chiave ({@link #Chiave}) → categoria scelta dall'utente
     */
    static String Categoria(Principale_Carte.Voce v, Map<String, String> scelte, Regole regole) {
        if (!Categorizzabile(v)) return v == null ? "" : v.tipo().Etichetta();
        String chiave = Chiave(v);
        String scelta = scelte == null || chiave.isEmpty() ? null : scelte.get(chiave);
        if (scelta != null && !scelta.isBlank()) return scelta.trim();
        String r = DaRegole(Esercente(v), Mcc(v), regole);
        return r == null ? DA_CLASSIFICARE : r;
    }

    /** @return {@code true} se la categoria della riga viene da una scelta dell'utente */
    static boolean SceltaDallUtente(Principale_Carte.Voce v, Map<String, String> scelte) {
        if (!Categorizzabile(v) || scelte == null) return false;
        String chiave = Chiave(v);
        return !chiave.isEmpty() && scelte.containsKey(chiave);
    }

    /** I totali per categoria, con le stesse regole di somma dei periodi ({@link Principale_Carte#Somma}), in ordine di nome. */
    static TreeMap<String, Principale_Carte.Totali> Raggruppa(Collection<Principale_Carte.Voce> voci, Function<Principale_Carte.Voce, String> categoria) {
        Map<String, List<Principale_Carte.Voce>> gruppi = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (Principale_Carte.Voce v : voci) gruppi.computeIfAbsent(categoria.apply(v), k -> new ArrayList<>()).add(v);
        TreeMap<String, Principale_Carte.Totali> r = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (Map.Entry<String, List<Principale_Carte.Voce>> e : gruppi.entrySet()) r.put(e.getKey(), Principale_Carte.Somma(e.getValue()));
        return r;
    }

    /**
     * Un esercente (o un movimento senza esercente) ancora da classificare.
     *
     * @param chiave la chiave della scelta
     * @param esercente il nome come si mostra (per un movimento senza esercente: la descrizione e la data)
     * @param movimenti quante righe
     * @param uscita quanto è uscito, al netto dei rimborsi (positivo)
     */
    record DaClassificare(String chiave, String esercente, int movimenti, BigDecimal uscita) {}

    /** Gli esercenti da classificare, dal più costoso: la lista da cui conviene partire. */
    static List<DaClassificare> DaClassificare(Collection<Principale_Carte.Voce> voci, Map<String, String> scelte, Regole regole) {
        Map<String, String> nomi = new LinkedHashMap<>();
        Map<String, Integer> conta = new HashMap<>();
        Map<String, BigDecimal> uscita = new HashMap<>();
        for (Principale_Carte.Voce v : voci) {
            if (!DA_CLASSIFICARE.equals(Categoria(v, scelte, regole))) continue;
            String k = Chiave(v);
            if (k.isEmpty()) continue;
            String nome = Esercente(v);
            if (nome.isEmpty()) nome = v.descrizione() + " del " + (v.data().length() >= 10 ? v.data().substring(0, 10) : v.data());
            nomi.putIfAbsent(k, nome);
            conta.merge(k, 1, Integer::sum);
            uscita.merge(k, v.importo().negate(), BigDecimal::add);
        }
        List<DaClassificare> r = new ArrayList<>();
        for (Map.Entry<String, String> e : nomi.entrySet()) {
            r.add(new DaClassificare(e.getKey(), e.getValue(), conta.get(e.getKey()), uscita.get(e.getKey())));
        }
        r.sort(Comparator.comparing(DaClassificare::uscita).reversed().thenComparing(DaClassificare::esercente));
        return r;
    }

    // ===================================================================================================================
    // Scelte dell'utente (personale.mv.db)
    // ===================================================================================================================

    /** @return le scelte salvate, chiave → categoria (vuota se il database non risponde) */
    static Map<String, String> LeggiScelte() {
        return DatabaseH2.Pers_CarteCategorie_LeggiTutte();
    }

    /** Salva subito la scelta di una chiave; una categoria vuota la toglie (torna quella delle regole). */
    static void SalvaScelta(String chiave, String categoria) {
        if (chiave == null || chiave.isBlank()) return;
        if (categoria == null || categoria.isBlank()) DatabaseH2.Pers_CarteCategorie_Cancella(chiave);
        else DatabaseH2.Pers_CarteCategorie_Scrivi(chiave, categoria.trim());
    }
}
