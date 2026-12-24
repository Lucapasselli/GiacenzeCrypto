package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.dhatim.fastexcel.Worksheet;

/**
 * Le date nei file Excel: una cella che è tutta una data diventa una <b>data vera</b> col formato italiano, così in Excel si ordina, si
 * filtra per periodo e si usa nei calcoli. Come testo italiano si ordinerebbe per giorno del mese.
 *
 * <p>Unico punto in cui una data si scrive in un Excel: chi compone un foglio passa di qui per ogni cella di testo.
 */
final class DataExcel {

    private DataExcel() {
    }

    /** {@code 2026-12-23}, {@code 2026-12-23 14:02[:31]} oppure la stessa data in forma italiana, e nient'altro. */
    private static final Pattern DATA = Pattern.compile(
            "(?:(\\d{4})-(\\d{2})-(\\d{2})|(\\d{2})/(\\d{2})/(\\d{4}))(?:[ T](\\d{2}):(\\d{2})(?::(\\d{2}))?)?");

    /** Il giorno zero delle date di Excel. Vale dal marzo 1900: prima Excel conta un 29 febbraio che non c'è stato. */
    private static final LocalDate GIORNO_ZERO = LocalDate.of(1899, 12, 30);
    private static final LocalDate PRIMO_GIORNO = LocalDate.of(1900, 3, 1);
    private static final BigDecimal SECONDI_DEL_GIORNO = new BigDecimal(86400);

    /**
     * Scrive un testo in una cella: come data se è tutto una data, altrimenti come testo, con le date dentro una frase in formato
     * italiano ({@link FunzioniDate#DataItaliana}).
     *
     * @param testo il testo, {@code null} vale vuoto
     */
    static void Scrivi(Worksheet ws, int riga, int colonna, String testo) {
        String s = testo == null ? "" : testo;
        Matcher m = s.length() < 10 || s.length() > 19 ? null : DATA.matcher(s);
        if (m != null && m.matches()) {
            try {
                boolean iso = m.group(1) != null, ora = m.group(7) != null, secondi = m.group(9) != null;
                LocalDate giorno = iso ? LocalDate.of(N(m, 1), N(m, 2), N(m, 3)) : LocalDate.of(N(m, 6), N(m, 5), N(m, 4));
                LocalDateTime istante = ora ? giorno.atTime(N(m, 7), N(m, 8), secondi ? N(m, 9) : 0) : giorno.atStartOfDay();
                if (!giorno.isBefore(PRIMO_GIORNO)) {
                    ws.value(riga, colonna, Numero(istante, ora));
                    ws.style(riga, colonna).format(!ora ? "dd/mm/yyyy" : secondi ? "dd/mm/yyyy hh:mm:ss" : "dd/mm/yyyy hh:mm").set();
                    return;
                }
            } catch (DateTimeException e) {
                //Una data che non esiste (i secondi 99 delle vecchie rettifiche): resta il testo com'è scritto
            }
        }
        ws.value(riga, colonna, FunzioniDate.DataItaliana(s));
    }

    /**
     * Il numero con cui Excel tiene la data. I decimali fissi servono alla <b>larghezza della colonna</b>: la libreria la calcola dalle cifre
     * del numero, non da come si vede, e con {@code 46379.0} la colonna sarebbe troppo stretta (Excel mostrerebbe {@code ########}).
     */
    private static BigDecimal Numero(LocalDateTime istante, boolean ora) {
        BigDecimal giorni = new BigDecimal(ChronoUnit.DAYS.between(GIORNO_ZERO, istante.toLocalDate()));
        return giorni.add(new BigDecimal(istante.toLocalTime().toSecondOfDay()).divide(SECONDI_DEL_GIORNO, 12, RoundingMode.HALF_UP))
                .setScale(ora ? 12 : 5, RoundingMode.HALF_UP);
    }

    private static int N(Matcher m, int gruppo) {
        return Integer.parseInt(m.group(gruppo));
    }
}
