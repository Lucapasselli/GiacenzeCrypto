package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

/**
 * Le descrizioni (campo 5) che hanno una forma sola: le commissioni al plurale, come le scrive la mappa delle tipologie, e le righe
 * scritte al singolare prima del 29/11/2026 che si migrano al caricamento. Dati inventati.
 */
class DescrizioniUniformiTest {

    private static String[] riga(String id, String campo5) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = id;
        v[1] = "2024-05-01 10:00";
        v[5] = campo5;
        return v;
    }

    @Test
    void laMappaDelleTipologieScriveSempreIlPlurale() {
        assertEquals(MovimentiCrypto.CAMPO5_COMMISSIONI, MovimentiCrypto.TipologieMovimento.get("COMMISSIONE")[1]);
        assertEquals(MovimentiCrypto.CAMPO5_COMMISSIONI, MovimentiCrypto.TipologieMovimento.get("COMMISSIONI")[1]);
    }

    @Test
    void ilSingolareDiventaPluraleUnaVoltaSola() {
        String[] v = riga("20240501100000_Wallet_1_1_CM", "COMMISSIONE");
        assertTrue(MovimentiCrypto.NormalizzaCampo5Commissione(v));
        assertEquals("COMMISSIONI", v[5]);
        assertFalse(MovimentiCrypto.NormalizzaCampo5Commissione(v));
        String[] altro = riga("20240501100000_Wallet_1_1_PC", "CASHOUT O SIMILARE");
        assertFalse(MovimentiCrypto.NormalizzaCampo5Commissione(altro));
        assertEquals("CASHOUT O SIMILARE", altro[5]);
    }

    @Test
    void chiCercaLeCommissioniRiconosceEntrambeLeForme() {
        assertTrue(MovimentiCrypto.IsCampo5Commissione("COMMISSIONI"));
        assertTrue(MovimentiCrypto.IsCampo5Commissione("COMMISSIONE"));
        assertTrue(MovimentiCrypto.IsCampo5Commissione(" commissioni "));
        assertFalse(MovimentiCrypto.IsCampo5Commissione("RIMBORSO COMMISSIONI"));
        assertFalse(MovimentiCrypto.IsCampo5Commissione(null));
    }

    @Test
    void loStoricoNonVedeLaMigrazioneComeUnaModifica() {
        String[] prima = riga("20240501100000_Wallet_1_1_CM", "COMMISSIONE");
        String[] adesso = riga("20240501100000_Wallet_1_1_CM", "COMMISSIONI");
        assertTrue(Principale_Opzioni_ModificheManuali.CampiCambiati(prima, adesso).isEmpty());
        assertEquals("COMMISSIONE", prima[5], "il confronto non tocca la riga dello storico");
        adesso[5] = "CASHOUT O SIMILARE";
        assertEquals(java.util.List.of(5), Principale_Opzioni_ModificheManuali.CampiCambiati(prima, adesso), "una modifica vera si vede");
    }
}
