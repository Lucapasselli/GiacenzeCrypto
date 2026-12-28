package com.giacenzecrypto.giacenze_crypto;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Che cosa dice la pagina <i>E-Money Token (EMT)</i>: i token in tabella con quanto contano nei movimenti, e le stablecoin dei movimenti che in tabella non ci sono.
 * Niente Swing e nessuna regola propria: quale token è riconosciuto lo dice la stessa regola del motore ({@code Funzioni.DataDecorrenzaEmoney}).
 */
final class Principale_EmoneyVista {

    /** La data di un token scritto a mano, finché l'utente non la cambia: vale per tutti i movimenti. */
    static final String DA_SEMPRE = "2000-01-01";

    private Principale_EmoneyVista() {
    }

    enum Famiglia {
        MICA("Elenco MiCA"), DUBBIA("MiCA dubbia"), ALTRA("Altra stablecoin"), UTENTE("Scritto da te");

        final String nome;

        Famiglia(String nome) {
            this.nome = nome;
        }
    }

    /** I token che il programma conosce, letti una volta per ogni aggiornamento della pagina. */
    record Elenchi(EmoneyToken.Elenco mica, List<String> dubbie, List<String> altre) {

        static Elenchi Carica() {
            EmoneyToken.Elenco e = EmoneyToken.Carica();
            return new Elenchi(e != null ? e : new EmoneyToken.Elenco(List.of(), "2023-01-01"), List.of(ListeSimboli.StablecoinDubbie()), List.of(ListeSimboli.StablecoinAltre()));
        }

        Famiglia Di(String token) {
            if (Contiene(mica.simboli(), token)) return Famiglia.MICA;
            return Contiene(dubbie, token) ? Famiglia.DUBBIA : Contiene(altre, token) ? Famiglia.ALTRA : Famiglia.UTENTE;
        }

        private static boolean Contiene(List<String> l, String token) {
            return l.stream().anyMatch(token::equalsIgnoreCase);
        }

        /** @param livello 0 l'elenco MiCA, 1 anche le dubbie, 2 anche le altre */
        List<String> FinoA(int livello) {
            List<String> l = new ArrayList<>(mica.simboli());
            if (livello >= 1) l.addAll(dubbie);
            if (livello >= 2) l.addAll(altre);
            return l;
        }
    }

    /**
     * Un token.
     *
     * @param dal       da quando è E-Money, vuoto se non è in tabella
     * @param esatte    vale solo con le maiuscole scritte così
     * @param movimenti i movimenti che lo contengono
     * @param scambi    gli scambi con una cripto dal giorno in cui è E-Money: sono quelli che generano plusvalenza per questo
     */
    record Token(String nome, String dal, boolean esatte, Famiglia famiglia, int movimenti, int scambi) {

        boolean InTabella() {
            return !dal.isEmpty();
        }
    }

    /** Il token della tabella che riconosce {@code simbolo}, {@code null} se nessuno: prima la scrittura identica, poi senza badare alle maiuscole. */
    static String Riconosciuto(String simbolo, Map<String, String> tabella, Map<String, String> esatte) {
        if (tabella.containsKey(simbolo)) return simbolo;
        for (String t : tabella.keySet()) if (t.equalsIgnoreCase(simbolo) && !"SI".equalsIgnoreCase(esatte.get(t))) return t;
        return null;
    }

    /**
     * @param tabella token → data
     * @param esatte  token → {@code SI} se contano le maiuscole
     * @return prima i token in tabella, dal più usato, poi le stablecoin dei movimenti che non ci sono. Queste si contano dalla decorrenza dell'elenco
     */
    static List<Token> Token(Collection<String[]> movimenti, Map<String, String> tabella, Map<String, String> esatte, Elenchi elenchi) {
        Map<String, int[]> dentro = new LinkedHashMap<>(), fuori = new TreeMap<>();
        for (String t : tabella.keySet()) dentro.put(t, new int[2]);
        Map<String, String> noto = new LinkedHashMap<>(), nomeStandard = new LinkedHashMap<>();
        for (String s : elenchi.FinoA(2)) nomeStandard.put(s.toLowerCase(), s);
        for (String[] v : movimenti) {
            if (v == null || v.length <= 12) continue;
            String giorno = v[1] == null || v[1].length() < 10 ? "" : v[1].substring(0, 10);
            String prima = null;
            for (int[] g : new int[][] {{8, 9, 11, 12}, {11, 12, 8, 9}}) {
                String s = v[g[0]] == null ? "" : v[g[0]].trim();
                if (s.isEmpty() || "FIAT".equalsIgnoreCase(v[g[1]])) continue;
                String t = noto.computeIfAbsent(s, k -> {
                    String x = Riconosciuto(k, tabella, esatte);
                    if (x != null) return x;
                    return nomeStandard.containsKey(k.toLowerCase()) && !Funzioni.isSCAM(k) ? "?" + nomeStandard.get(k.toLowerCase()) : "";
                });
                if (t.isEmpty()) continue;
                boolean manca = t.startsWith("?");
                int[] n = manca ? fuori.computeIfAbsent(t.substring(1), k -> new int[2]) : dentro.get(t);
                if (!t.equals(prima)) n[0]++;
                prima = t;
                String altra = v[g[2]] == null ? "" : v[g[2]].trim(), dal = manca ? elenchi.mica.decorrenza() : tabella.get(t);
                if (!altra.isEmpty() && giorno.compareTo(dal) >= 0 && "Crypto".equalsIgnoreCase(Funzioni.RitornaTipoCrypto(altra, giorno, v[g[3]] == null ? "" : v[g[3]]))) n[1]++;
            }
        }
        List<Token> l = new ArrayList<>();
        dentro.forEach((t, n) -> l.add(new Token(t, tabella.get(t), "SI".equalsIgnoreCase(esatte.get(t)), elenchi.Di(t), n[0], n[1])));
        Comparator<Token> usati = Comparator.comparingInt((Token t) -> -t.movimenti()).thenComparing(Token::nome, String.CASE_INSENSITIVE_ORDER);
        l.sort(usati);
        List<Token> f = new ArrayList<>();
        fuori.forEach((t, n) -> f.add(new Token(t, "", false, elenchi.Di(t), n[0], n[1])));
        f.sort(usati);
        l.addAll(f);
        return l;
    }

    /** I token di un livello che la tabella non riconosce ancora: quelli che ci sono già tengono la loro data. */
    static Map<String, String> DaAggiungere(int livello, Elenchi elenchi, Map<String, String> tabella, Map<String, String> esatte) {
        Map<String, String> m = new LinkedHashMap<>();
        for (String s : elenchi.FinoA(livello)) if (Riconosciuto(s, tabella, esatte) == null) m.put(s, elenchi.mica.decorrenza());
        return m;
    }

    /** Che token è, senza dire come trattarlo. */
    static String CheCosE(Token t, Elenchi elenchi) {
        return switch (t.famiglia()) {
            case MICA -> "È nell'elenco dei token MiCA del programma, " + (elenchi.mica.denominatoInEuro(t.nome()) ? "in euro." : "non in euro.");
            case DUBBIA -> "È una stablecoin di cui è dubbio che sia moneta elettronica.";
            case ALTRA -> "È una stablecoin che non è nell'elenco MiCA.";
            case UTENTE -> "L'hai scritto tu, non è negli elenchi del programma.";
        };
    }

    /** {@code E-Money dal 01/07/2024}, o da sempre. */
    static String Da(String dal) {
        return dal.compareTo("2009-01-03") < 0 ? "da sempre" : "dal " + FunzioniDate.DataItaliana(dal);
    }

    /** Come era un token in una dichiarazione archiviata: la voce del manifest elenca {@code USDC dal 2024-07-01, EURC dal ...}. */
    static String Archiviato(String token, Dichiarazioni.Dichiarazione d) {
        String s = d.Opzioni.get("Token E-Money");
        if (s == null || d.Fam != Dichiarazioni.Famiglia.RT && d.Fam != Dichiarazioni.Famiglia.RW) return null;
        for (String x : s.split(", ")) {
            int i = x.lastIndexOf(" dal ");
            if (i > 0 && x.substring(0, i).equalsIgnoreCase(token)) return "E-Money " + Da(x.substring(i + 5));
        }
        return "non era in tabella";
    }

    /** Che cosa è cambiato fra due tabelle, per la striscia in alto. Ogni valore è {@code data|SI o NO}. */
    static String CheCosaHaiFatto(Map<String, String> prima, Map<String, String> dopo) {
        List<String> nuovi = dopo.keySet().stream().filter(t -> !prima.containsKey(t)).toList(), tolti = prima.keySet().stream().filter(t -> !dopo.containsKey(t)).toList();
        if (nuovi.size() == 1 && tolti.isEmpty()) return "Hai aggiunto " + nuovi.get(0) + ", E-Money " + Da(Data(dopo.get(nuovi.get(0))));
        if (!nuovi.isEmpty()) return "Hai aggiunto " + nuovi.size() + " token";
        if (tolti.size() == 1) return "Hai tolto " + tolti.get(0) + " dalla tabella";
        if (!tolti.isEmpty()) return "Hai tolto " + tolti.size() + " token dalla tabella";
        for (String t : dopo.keySet()) {
            if (dopo.get(t).equals(prima.get(t))) continue;
            if (!Data(dopo.get(t)).equals(Data(prima.get(t)))) return t + " adesso è E-Money " + Da(Data(dopo.get(t)));
            return t + (dopo.get(t).endsWith("|SI") ? " adesso vale solo scritto così" : " adesso vale anche con altre maiuscole");
        }
        return "";
    }

    static String Data(String valore) {
        return valore.substring(0, valore.indexOf('|'));
    }
}
