package com.giacenzecrypto.giacenze_crypto;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * FASE 8 della classificazione automatica: i token di debito AAVE vanno a valore zero, il mint come {@code DCZ} e il burn come
 * {@code PWN} ({@link Principale_DepositiPrelievi#SistemaTokenDiDebitoAave}). Nomi dei token come li scrivono i contratti,
 * indirizzi e quantità inventati.
 */
class TokenDebitoAaveTest {

    private static String[] riga(String id, String monetaU, String nomeU, String monetaE, String nomeE, String valore) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = id;
        v[5] = id.endsWith("_DC") ? "DEPOSITO CRYPTO" : "PRELIEVO CRYPTO";
        v[8] = monetaU;
        v[25] = nomeU;
        v[11] = monetaE;
        v[27] = nomeE;
        v[15] = valore;
        return v;
    }

    @Test
    void riconosceITokenDiDebitoDiAaveV3V2EATassoStabile() {
        assertTrue(Principale_DepositiPrelievi.IsTokenDebitoAave("variableDebtArbUSDT", "Aave Arbitrum Variable Debt USDT"));
        assertTrue(Principale_DepositiPrelievi.IsTokenDebitoAave("variableDebtUSDT", "Aave variable debt bearing USDT"), "AAVE v2");
        assertTrue(Principale_DepositiPrelievi.IsTokenDebitoAave("variableDebtmUSDT", "Aave Matic Market variable debt mUSDT"), "v2 Polygon");
        assertTrue(Principale_DepositiPrelievi.IsTokenDebitoAave("stableDebtArbUSDT", "Aave Arbitrum Stable Debt USDT"));
        assertTrue(Principale_DepositiPrelievi.IsTokenDebitoAave("stableDebtUSDT", "Aave stable debt bearing USDT"));
    }

    @Test
    void nonRiconosceGliATokenNeINomiImitati() {
        assertFalse(Principale_DepositiPrelievi.IsTokenDebitoAave("aArbUSDT", "Aave Arbitrum USDT"), "un aToken è collaterale, non debito");
        assertFalse(Principale_DepositiPrelievi.IsTokenDebitoAave("variableDebtXYZ", "Free XYZ airdrop"), "simbolo giusto, nome di altro");
        assertFalse(Principale_DepositiPrelievi.IsTokenDebitoAave("USDT", "Aave Arbitrum Variable Debt USDT"), "nome giusto, simbolo di altro");
        assertFalse(Principale_DepositiPrelievi.IsTokenDebitoAave(null, null));
    }

    @Test
    void mintEBurnVannoAValoreZeroEGliAltriMovimentiRestanoComeSono() {
        Map<String, String[]> mappa = new TreeMap<>();
        String[] mint = riga("20240101100000_W_1_1_DC", "", "", "variableDebtUSDT", "Aave variable debt bearing USDT", "12.50");
        String[] burn = riga("20240301100000_W_2_1_PC", "stableDebtArbUSDT", "Aave Arbitrum Stable Debt USDT", "", "", "7.00");
        String[] fondi = riga("20240101100000_W_3_1_DC", "", "", "USDT", "Tether USD", "500");
        String[] giaClassificato = riga("20240401100000_W_4_1_PC", "variableDebtArbUSDT", "Aave Arbitrum Variable Debt USDT", "", "", "3");
        giaClassificato[18] = "PCO - Cashout, acquisti con crypto etc.. (plusvalenza)";
        for (String[] r : List.of(mint, burn, fondi, giaClassificato)) mappa.put(r[0], r);

        int n = Principale_DepositiPrelievi.SistemaTokenDiDebitoAave(mappa.keySet(), mappa);

        assertEquals(2, n);
        assertEquals("DCZ - MINT TOKEN DI DEBITO", mint[18]);
        assertEquals("MINT TOKEN DI DEBITO", mint[5]);
        assertEquals("0.00", mint[15]);
        assertEquals("SI", mint[32]);
        assertEquals("PWN - BURN TOKEN DI DEBITO", burn[18]);
        assertEquals("0.00", burn[15]);
        assertEquals("", fondi[18], "i fondi ricevuti restano da classificare a mano");
        assertEquals("PCO - Cashout, acquisti con crypto etc.. (plusvalenza)", giaClassificato[18], "una scelta dell'utente non si tocca");
        assertEquals("3", giaClassificato[15]);
    }

    @Test
    void unIdNonPiuInMappaVieneSaltato() {
        Map<String, String[]> mappa = new TreeMap<>();
        assertEquals(0, Principale_DepositiPrelievi.SistemaTokenDiDebitoAave(List.of("20240101100000_W_9_1_DC"), mappa));
    }
}
