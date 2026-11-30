package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

/** La data con cui il pulsante della Dashboard apre i costi netti. */
class GUI_DashboardTest {

    private static final LocalDate OGGI = LocalDate.of(2026, 11, 30);

    @Test
    void annoChiusoAl31Dicembre() {
        assertEquals(LocalDate.of(2024, 12, 31), GUI_Dashboard.DataCostiNetti(2024, OGGI));
        assertEquals(LocalDate.of(2025, 12, 31), GUI_Dashboard.DataCostiNetti(2025, OGGI));
    }

    @Test
    void annoInCorsoATotaleStoricoAOggi() {
        assertEquals(OGGI, GUI_Dashboard.DataCostiNetti(2026, OGGI));
        assertEquals(OGGI, GUI_Dashboard.DataCostiNetti(2027, OGGI));
        assertEquals(OGGI, GUI_Dashboard.DataCostiNetti(0, OGGI));
    }
}
