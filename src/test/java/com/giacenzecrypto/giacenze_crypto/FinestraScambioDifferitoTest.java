package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Finestra dei candidati nella classificazione "scambio crypto differito": i giorni scelti valgono da entrambe le parti
 * (dal 2026-11-29: il deposito può precedere il prelievo, OTC visto da chi incassa prima di spedire), con almeno 24 ore
 * dalla parte inversa.
 */
class FinestraScambioDifferitoTest {

    private static final long GIORNO = 86400000L;
    private static final long ORA = 1_700_000_000_000L;

    @Test
    void conUnPrelievoAttualeSiCercanoDepositiNeiGiorniSceltiDaEntrambeLeParti() {
        long[] f = GUI_ClassificazioneMovimento.FinestraScambioDifferito(true, ORA, 15 * GIORNO);
        assertArrayEquals(new long[]{ORA - 15 * GIORNO, ORA + 15 * GIORNO}, f);
    }

    @Test
    void conUnDepositoAttualeSiCercanoPrelieviNeiGiorniSceltiDaEntrambeLeParti() {
        long[] f = GUI_ClassificazioneMovimento.FinestraScambioDifferito(false, ORA, 15 * GIORNO);
        assertArrayEquals(new long[]{ORA - 15 * GIORNO, ORA + 15 * GIORNO}, f);
    }

    @Test
    void dallaParteInversaAlmeno24Ore() {
        //Con un'escursione sotto il giorno restano le 24 ore di tolleranza di prima per gli orari sfalsati
        long[] f = GUI_ClassificazioneMovimento.FinestraScambioDifferito(true, ORA, GIORNO / 2);
        assertArrayEquals(new long[]{ORA - GIORNO, ORA + GIORNO / 2}, f);
        long[] g = GUI_ClassificazioneMovimento.FinestraScambioDifferito(false, ORA, GIORNO / 2);
        assertArrayEquals(new long[]{ORA - GIORNO / 2, ORA + GIORNO}, g);
    }

    @Test
    void ilLimiteDeiGiorniNonSiEstendeDi24Ore() {
        long[] f = GUI_ClassificazioneMovimento.FinestraScambioDifferito(true, ORA, GIORNO);
        assertEquals(ORA + GIORNO, f[1]);
        assertTrue(ORA + GIORNO + 60_000L > f[1], "un deposito a 1 giorno e 1 minuto è fuori da un limite di 1 giorno");
    }

    @Test
    void ilCandidatoConIlDepositoPrimaSiRiconosceDaEntrambiILati() {
        String prelievo = "20250102120000_WalletA_001_001_PC";
        String depositoPrima = "20241228120000_WalletA_001_002_DC";
        String depositoDopo = "20250105120000_WalletA_001_003_DC";
        assertTrue(GUI_ClassificazioneMovimento.CandidatoConDepositoPrima(prelievo, depositoPrima));
        assertFalse(GUI_ClassificazioneMovimento.CandidatoConDepositoPrima(prelievo, depositoDopo));
        assertTrue(GUI_ClassificazioneMovimento.CandidatoConDepositoPrima(depositoPrima, prelievo));
        assertFalse(GUI_ClassificazioneMovimento.CandidatoConDepositoPrima(depositoDopo, prelievo));
        //La nota nella tabella dei candidati: dal prelievo il deposito viene "prima", dal deposito il prelievo viene "dopo"
        assertEquals(" (prima)", GUI_ClassificazioneMovimento.NotaOrdineInverso(prelievo, depositoPrima));
        assertEquals(" (dopo)", GUI_ClassificazioneMovimento.NotaOrdineInverso(depositoPrima, prelievo));
        assertEquals("", GUI_ClassificazioneMovimento.NotaOrdineInverso(prelievo, depositoDopo));
        assertEquals("", GUI_ClassificazioneMovimento.NotaOrdineInverso(depositoDopo, prelievo));
    }
}
