package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Dimension;
import java.awt.Rectangle;
import org.junit.jupiter.api.Test;

/** La misura con cui si apre l'elenco di una scheda della Dashboard: quella salvata solo se sta nello schermo. */
class GUI_DashboardMovimentiTest {

    private static final Rectangle SCHERMO = new Rectangle(0, 0, 1920, 1040);

    @Test
    void misuraSalvataCheStaNelloSchermo() {
        assertEquals(new Dimension(1500, 800), GUI_DashboardMovimenti.Dimensione(new Dimension(1500, 800), SCHERMO));
    }

    @Test
    void misuraSalvataPiuGrandeDelloSchermoTornaAllaPredefinita() {
        assertEquals(GUI_DashboardMovimenti.PREDEFINITA, GUI_DashboardMovimenti.Dimensione(new Dimension(2500, 800), SCHERMO));
        assertEquals(GUI_DashboardMovimenti.PREDEFINITA, GUI_DashboardMovimenti.Dimensione(new Dimension(1500, 1100), SCHERMO));
    }

    @Test
    void senzaMisuraSalvataLaPredefinita() {
        assertEquals(GUI_DashboardMovimenti.PREDEFINITA, GUI_DashboardMovimenti.Dimensione(null, SCHERMO));
    }

    @Test
    void laPredefinitaSiRiduceSuUnoSchermoPiccolo() {
        assertEquals(new Dimension(1024, 560), GUI_DashboardMovimenti.Dimensione(null, new Rectangle(0, 0, 1024, 728)));
        assertEquals(new Dimension(1024, 500), GUI_DashboardMovimenti.Dimensione(new Dimension(1300, 700), new Rectangle(0, 0, 1024, 500)));
    }
}
