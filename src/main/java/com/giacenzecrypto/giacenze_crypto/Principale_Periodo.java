package com.giacenzecrypto.giacenze_crypto;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * Il periodo scelto per <i>Transazioni</i> e per le due pagine Crypto.com (25/12/2026): come si chiama, quale viene prima e quale dopo. Solo regole, il
 * comando è {@link GUI_Periodo}.
 *
 * @param dal primo giorno compreso
 * @param al ultimo giorno compreso
 */
record Principale_Periodo(LocalDate dal, LocalDate al) {

    /** Prima di questo anno non c'è nessuna cripto-attività. */
    static final int PRIMO_ANNO = 2009;

    private static final String[] MESI = {"gennaio", "febbraio", "marzo", "aprile", "maggio", "giugno", "luglio", "agosto", "settembre", "ottobre", "novembre", "dicembre"};

    static Principale_Periodo Anno(int anno) {
        return new Principale_Periodo(LocalDate.of(anno, 1, 1), LocalDate.of(anno, 12, 31));
    }

    static Principale_Periodo Mese(YearMonth mese) {
        return new Principale_Periodo(mese.atDay(1), mese.atEndOfMonth());
    }

    /** @return {@code null} se una delle due non è una data ISO */
    static Principale_Periodo Da(String dal, String al) {
        try {
            return new Principale_Periodo(LocalDate.parse(dal), LocalDate.parse(al));
        } catch (DateTimeParseException | NullPointerException e) {
            return null;
        }
    }

    static String NomeMese(int mese) {
        return MESI[mese - 1];
    }

    /** Uno o più anni interi. */
    boolean AnniInteri() {
        return dal.getDayOfYear() == 1 && al.equals(LocalDate.of(al.getYear(), 12, 31)) && !al.isBefore(dal);
    }

    boolean MeseIntero() {
        return Mese(YearMonth.from(dal)).equals(this);
    }

    /** {@code 2026}, {@code dicembre 2026}, {@code 2022 - 2026} oppure le due date. */
    String Nome() {
        if (AnniInteri()) return dal.getYear() == al.getYear() ? "" + dal.getYear() : dal.getYear() + " - " + al.getYear();
        if (MeseIntero()) return NomeMese(dal.getMonthValue()) + " " + dal.getYear();
        String a = FunzioniDate.DataItaliana(dal.toString());
        return dal.equals(al) ? a : a + " - " + FunzioniDate.DataItaliana(al.toString());
    }

    /**
     * Dove porta la freccia: da un mese a quello vicino, da qualunque altro periodo all'anno intero prima del suo inizio o dopo la sua fine.
     *
     * @param ultimo l'ultimo anno a cui si può andare
     * @return {@code null} se di là non c'è niente
     */
    Principale_Periodo Vicino(boolean dopo, int ultimo) {
        Principale_Periodo p = MeseIntero() ? Mese(YearMonth.from(dal).plusMonths(dopo ? 1 : -1)) : Anno(dopo ? al.getYear() + 1 : dal.getYear() - 1);
        int anno = p.dal.getYear();
        return anno < PRIMO_ANNO || anno > ultimo ? null : p;
    }

    /** Quante righe ci sono in ogni mese, dalle loro date in testo ({@code 2026-12-25 10:30}). Una data che non si legge non conta. */
    static Map<YearMonth, Integer> PerMese(Collection<String> date) {
        //prima si contano i testi: un archivio ha centomila date ma poche decine di mesi, e leggere una data costa
        Map<String, Integer> testi = new HashMap<>();
        for (String d : date) if (d != null && d.length() >= 7) testi.merge(d.substring(0, 7), 1, Integer::sum);
        Map<YearMonth, Integer> m = new TreeMap<>();
        testi.forEach((t, n) -> {
            try {
                m.merge(YearMonth.parse(t), n, Integer::sum);
            } catch (DateTimeParseException e) {
                //una riga senza data valida non sta in nessun mese
            }
        });
        return m;
    }

    /** Le righe di ogni anno, dal più recente. */
    static Map<Integer, Integer> PerAnno(Map<YearMonth, Integer> mesi) {
        Map<Integer, Integer> a = new TreeMap<>(java.util.Comparator.reverseOrder());
        mesi.forEach((m, n) -> a.merge(m.getYear(), n, Integer::sum));
        return a;
    }
}
