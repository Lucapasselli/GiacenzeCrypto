package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.NavigableMap;
import java.util.function.Function;

/**
 * Testi e conteggi della scheda <i>Plusvalenze (T/RT)</i> ({@link Principale_RT_Maschera}), senza Swing. Non calcola niente: legge le righe
 * di {@link Calcoli_RT.AnalisiPlus} e gli ID dei movimenti con errori che il calcolo ha già raccolto.
 */
final class Principale_RT_Vista {

    /** Colonne della tabella degli anni. */
    static final int ANNO = 0, COSTI = 1, CORRISPETTIVI = 2, PLUSVALENZA = 3, LATENTE = 4, VALORE = 5, ERRORI = 6, DER_PLUSVALENZA = 7,
            DER_LATENTE = 8, DER_VALORE = 9;
    /** Colonne della tabella dei token. */
    static final int T_GRUPPO = 0, T_MONETA = 1, T_CORRISPETTIVI = 3, T_COSTI = 4, T_PLUSVALENZA = 5, T_LATENTE = 6, T_GIACENZA = 7,
            T_VALORE = 8, T_PMC = 9, T_ERRORI = 10;

    private Principale_RT_Vista() {
    }

    /**
     * Che cosa resta da sistemare in un anno. I movimenti degli anni prima contano, perché i costi di carico arrivano da lì e la riga
     * dell'anno ne porta l'errore.
     */
    record DaSistemare(int nonClassificati, int nonClassificatiPrima, int senzaPrezzo, int senzaPrezzoPrima, int tokenSenzaPrezzo, int tokenNegativi) {

        static final DaSistemare NIENTE = new DaSistemare(0, 0, 0, 0, 0, 0);

        int Totale() {
            return nonClassificati + nonClassificatiPrima + senzaPrezzo + senzaPrezzoPrima + tokenSenzaPrezzo + tokenNegativi;
        }

        String Pastiglia() {
            return Totale() + " da sistemare";
        }

        String Titolo(String anno) {
            return Totale() + (Totale() == 1 ? " cosa" : " cose") + " da sistemare nel " + anno;
        }

        /** Una riga per ogni tipo di errore, con l'effetto sui numeri dell'anno. */
        List<String> Righe(boolean inCorso) {
            List<String> l = new ArrayList<>();
            String quando = inCorso ? "adesso" : "al 31/12";
            Aggiungi(l, nonClassificati, nonClassificatiPrima, "movimento non classificato", "movimenti non classificati",
                    "costi e plusvalenze possono cambiare");
            Aggiungi(l, senzaPrezzo, senzaPrezzoPrima, "movimento senza prezzo", "movimenti senza prezzo", "per i costi e i corrispettivi vale zero");
            if (tokenSenzaPrezzo > 0) {
                l.add(tokenSenzaPrezzo + " token senza prezzo " + quando + ", nel valore e nella plusvalenza latente vale zero");
            }
            if (tokenNegativi > 0) l.add(tokenNegativi + " token con giacenza negativa " + quando + ", manca qualche movimento in entrata");
            return l;
        }

        private static void Aggiungi(List<String> l, int suoi, int prima, String uno, String tanti, String effetto) {
            if (suoi + prima == 0) return;
            l.add((suoi + prima) + " " + (suoi + prima == 1 ? uno : tanti)
                    + (suoi == 0 ? " degli anni prima" : prima > 0 ? " (" + prima + " degli anni prima)" : "") + ", " + effetto);
        }
    }

    /**
     * @param CodiceErrori    la colonna degli errori della riga dell'anno come la scrive il calcolo: contiene 1 se ci sono movimenti non
     *                        classificati, 2 se ce ne sono senza prezzo. Un anno senza movimenti non ha errori, anche dopo un anno che li ha
     * @param NonClassificati ID dei movimenti per anno ({@code AnalisiPlus.NonClassificatiXAnno})
     * @param SenzaPrezzo     ID dei movimenti per anno ({@code AnalisiPlus.SenzaPrezzoXAnno})
     * @param Token           le righe della tabella dei token dell'anno
     */
    static DaSistemare Conta(String anno, String CodiceErrori, NavigableMap<String, List<String>> NonClassificati, NavigableMap<String, List<String>> SenzaPrezzo,
            List<Object[]> Token) {
        int prezzo = 0, negativi = 0;
        for (Object[] r : Token) {
            if (TokenSenzaPrezzo(r[T_ERRORI])) prezzo++;
            if (TokenNegativo(r[T_ERRORI])) negativi++;
        }
        boolean nc = ConNonClassificati(CodiceErrori), sp = CodiceErrori.contains("2");
        return new DaSistemare(nc ? Quanti(NonClassificati, anno) : 0, nc ? QuantiPrima(NonClassificati, anno) : 0,
                sp ? Quanti(SenzaPrezzo, anno) : 0, sp ? QuantiPrima(SenzaPrezzo, anno) : 0, prezzo, negativi);
    }

    /** Se la riga dell'anno ha l'errore dei movimenti non classificati. */
    static boolean ConNonClassificati(String CodiceErrori) {
        return CodiceErrori.contains("1");
    }

    private static int Quanti(NavigableMap<String, List<String>> m, String anno) {
        return m.getOrDefault(anno, List.of()).size();
    }

    private static int QuantiPrima(NavigableMap<String, List<String>> m, String anno) {
        return m.headMap(anno, false).values().stream().mapToInt(List::size).sum();
    }

    /** I testi della colonna degli errori scritti da {@link Calcoli_RT.AnalisiPlus#RitornaTabellaAnno}. */
    static boolean TokenSenzaPrezzo(Object errori) {
        return errori != null && errori.toString().contains("senza prezzo");
    }

    static boolean TokenNegativo(Object errori) {
        return errori != null && errori.toString().contains("Giacenza Negativa");
    }

    /**
     * Gli ID dei movimenti di una lista per anno, fino all'anno compreso, che muovono la moneta: dal più recente, perché quelli dell'anno
     * che si sta guardando vengono prima.
     *
     * @param movimento da ID a movimento, {@code null} se non c'è più
     * @param gruppo    il gruppo wallet del movimento, {@code null} se il LiFo è uno solo per tutti i wallet
     */
    static List<String> DellaMoneta(NavigableMap<String, List<String>> perAnno, String anno, String moneta, String gruppoCercato,
            Function<String, String[]> movimento, Function<String[], String> gruppo) {
        List<String> l = new ArrayList<>();
        for (List<String> ids : perAnno.headMap(anno, true).descendingMap().values()) {
            for (int i = ids.size() - 1; i >= 0; i--) {
                String[] v = movimento.apply(ids.get(i));
                if (v == null || !(moneta.equals(v[8]) || moneta.equals(v[11]))) continue;
                if (gruppo != null && !gruppoCercato.equals(gruppo.apply(v))) continue;
                l.add(ids.get(i));
            }
        }
        return l;
    }

    /** Lo stato di un anno nella sua carta, e il testo in più quando c'è anche qualcosa da sistemare. */
    record StatoAnno(String testo, SezioniUI.Colore colore, String inPiu) {
    }

    static StatoAnno Stato(boolean inCorso, Principale_RT_Soglia.Stato soglia, DaSistemare s) {
        String inPiu = s.Totale() == 0 ? "" : s.Pastiglia();
        if (inCorso) return new StatoAnno("In corso", SezioniUI.Colore.BLU, inPiu);
        if (soglia == Principale_RT_Soglia.Stato.NON_VERIFICABILE) return new StatoAnno("Soglia incerta", SezioniUI.Colore.ARANCIO, inPiu);
        if (soglia == Principale_RT_Soglia.Stato.NON_SUPERATA) return new StatoAnno("Sotto soglia", SezioniUI.Colore.GRIGIO, inPiu);
        return s.Totale() == 0 ? new StatoAnno("A posto", SezioniUI.Colore.VERDE, "") : new StatoAnno(s.Pastiglia(), SezioniUI.Colore.ARANCIO, "");
    }

    /**
     * L'anno da mostrare dopo un calcolo: quello di prima se c'è ancora, altrimenti l'ultimo chiuso, che è quello da dichiarare. Con il solo
     * anno in corso resta quello.
     *
     * @param anni in ordine crescente
     */
    static String AnnoDaMostrare(List<String> anni, String prima, int annoInCorso) {
        if (anni.isEmpty()) return null;
        if (prima != null && anni.contains(prima)) return prima;
        for (int i = anni.size() - 1; i >= 0; i--) {
            if (Integer.parseInt(anni.get(i).trim()) < annoInCorso) return anni.get(i);
        }
        return anni.get(anni.size() - 1);
    }

    /** Il prezzo di una unità, {@code null} se non si può dire (giacenza zero o token senza prezzo). */
    static BigDecimal PrezzoUnitario(BigDecimal valore, BigDecimal quantita) {
        if (quantita.signum() == 0 || valore.signum() == 0) return null;
        return valore.divide(quantita, 10, java.math.RoundingMode.HALF_UP);
    }

    /** Il prezzo di una unità con abbastanza cifre da non diventare zero: due decimali da un euro in su, fino a otto sotto. */
    static String Prezzo(BigDecimal prezzo) {
        if (prezzo == null) return "-";
        if (prezzo.abs().compareTo(BigDecimal.ONE) >= 0 || prezzo.signum() == 0) return Principale_GiacenzeaData_Maschera.Euro(prezzo);
        String t = FormatoNumeri.Formatta(prezzo.setScale(8, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString(), FormatoNumeri.Tipo.QUANTITA);
        return t == null ? "-" : t + " €";
    }

    /** La nota breve di {@link Principale_RT_Soglia} divisa in titolo e righe sotto, ognuna su una riga sua e senza parentesi. */
    static String[] TestoSoglia(String notaBreve) {
        String[] righe = notaBreve.split("\n");
        StringBuilder sotto = new StringBuilder();
        for (int i = 1; i < righe.length; i++) {
            String r = righe[i].startsWith("(") && righe[i].endsWith(")") ? righe[i].substring(1, righe[i].length() - 1) : righe[i];
            //il pulsante citato dalla nota sta accanto al testo
            if (r.isBlank() || r.startsWith("pulsante ")) continue;
            if (!sotto.isEmpty()) sotto.append('\n');
            sotto.append(Character.toUpperCase(r.charAt(0))).append(r.substring(1));
        }
        return new String[] {righe[0], sotto.toString()};
    }

    static BigDecimal Numero(Object o) {
        try {
            return o == null || o.toString().isBlank() ? BigDecimal.ZERO : new BigDecimal(o.toString().trim());
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }
}
