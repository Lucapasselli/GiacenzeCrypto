package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Il periodo di Transazioni e delle pagine Crypto.com ({@link Principale_Periodo}) e la data di partenza di Giacenze a data. */
class Principale_PeriodoTest {

    private static Principale_Periodo P(String dal, String al) {
        return Principale_Periodo.Da(dal, al);
    }

    @Test
    void ilNomeDiceIlPeriodo() {
        assertEquals("2026", Principale_Periodo.Anno(2026).Nome());
        assertEquals("2022 - 2026", P("2022-01-01", "2026-12-31").Nome());
        assertEquals("febbraio 2024", P("2024-02-01", "2024-02-29").Nome(), "bisestile");
        assertEquals("01/02/2024 - 28/02/2024", P("2024-02-01", "2024-02-28").Nome(), "un giorno in meno non è il mese");
        assertEquals("15/03/2026 - 20/06/2026", P("2026-03-15", "2026-06-20").Nome());
        assertEquals("05/05/2025", P("2025-05-05", "2025-05-05").Nome());
        assertNull(P("", "2026-12-31"));
        assertNull(P(null, null));
    }

    @Test
    void leFrecceVannoAlPeriodoVicino() {
        assertEquals("2025", Principale_Periodo.Anno(2026).Vicino(false, 2026).Nome());
        assertNull(Principale_Periodo.Anno(2026).Vicino(true, 2026), "dopo l'ultimo anno non si va");
        assertEquals("dicembre 2025", P("2026-01-01", "2026-01-31").Vicino(false, 2026).Nome());
        assertEquals("marzo 2024", P("2024-02-01", "2024-02-29").Vicino(true, 2026).Nome());
        assertNull(P("2026-12-01", "2026-12-31").Vicino(true, 2026));
        assertEquals("2025", P("2026-03-15", "2026-06-20").Vicino(false, 2026).Nome(), "da due date, l'anno prima dell'inizio");
        assertEquals("2021", P("2022-01-01", "2026-12-31").Vicino(false, 2026).Nome());
        assertEquals("2027", P("2022-01-01", "2026-12-31").Vicino(true, 2027).Nome());
        assertNull(Principale_Periodo.Anno(Principale_Periodo.PRIMO_ANNO).Vicino(false, 2026));
    }

    @Test
    void siContanoLeRigheDiOgniMeseEAnno() {
        Map<YearMonth, Integer> m = Principale_Periodo.PerMese(Arrays.asList("2025-12-31 23:59", "2026-01-01 00:00", "2026-01-15", "senza data", "2026", null, "2026-13-01"));
        assertEquals(Map.of(YearMonth.of(2025, 12), 1, YearMonth.of(2026, 1), 2), m);
        assertEquals(List.of(2026, 2025), List.copyOf(Principale_Periodo.PerAnno(m).keySet()), "dal più recente");
        assertEquals(2, Principale_Periodo.PerAnno(m).get(2026));
        assertTrue(Principale_Periodo.PerMese(List.of()).isEmpty());
    }

    @Test
    void annoEMeseInteri() {
        assertTrue(Principale_Periodo.Anno(2024).AnniInteri());
        assertFalse(P("2024-01-01", "2024-12-30").AnniInteri());
        assertFalse(P("2024-01-02", "2024-12-31").AnniInteri());
        assertTrue(Principale_Periodo.Mese(YearMonth.of(2024, 2)).MeseIntero());
        assertFalse(Principale_Periodo.Anno(2024).MeseIntero());
    }

    /** Il periodo di Transazioni può finire il 31 dicembre dell'anno in corso, le giacenze mai dopo oggi. */
    @Test
    void leGiacenzeNonPartonoDalFuturo() {
        LocalDate oggi = LocalDate.of(2026, 5, 10);
        assertEquals("2025-12-31", Principale_GiacenzeaData.DataPossibile("2025-12-31", oggi));
        assertEquals("2026-05-10", Principale_GiacenzeaData.DataPossibile("2026-05-10", oggi));
        assertEquals("2026-05-10", Principale_GiacenzeaData.DataPossibile("2026-12-31", oggi));
        assertEquals("2026-05-10", Principale_GiacenzeaData.DataPossibile("", oggi));
        assertEquals("2026-05-10", Principale_GiacenzeaData.DataPossibile(null, oggi));
    }
}
