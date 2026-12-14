package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.Arrays;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * I giroconti del SOL dell'affitto di una posizione Orca ({@link CauzionePosizioni}) fra il wallet e il suo sottowallet non
 * hanno effetti fiscali: nessuna plusvalenza e il costo di carico del SOL resta quello di prima, con le plusvalenze per
 * wallet spente e accese. Righe inventate.
 */
class CauzionePosizioniMotoreTest {

    @TempDir
    static Path tempDir;

    private static int progressivo = 0;

    @BeforeAll
    static void apreDatabaseTemporaneo() {
        VarStatiche.setWorkingDirectory(tempDir.toString() + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase(), "Impossibile creare il database H2 temporaneo per i test");
    }

    @AfterAll
    static void chiudeDatabase() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @BeforeEach
    void prepara() {
        Principale.MappaCryptoWallet.clear();
        Principale.Mappa_EMoney.clear();
        DatabaseH2.Pers_Opzioni_Scrivi("PL_CosiderareMovimentiNC", "SI");
        DatabaseH2.Pers_Opzioni_Scrivi("Plusvalenze_NoPlusvalenzeCommissioni", "NO");
        DatabaseH2.Pers_Opzioni_Scrivi("Plusvalenze_Pre2023EarnCostoZero", "NO");
        DatabaseH2.Pers_Opzioni_Scrivi("Plusvalenze_Pre2023ScambiRilevanti", "NO");
        DatabaseH2.Pers_Opzioni_Scrivi("Plusvalenze_ScambiSempreRilevanti", "NO");
        DatabaseH2.Pers_Opzioni_Scrivi("CashBackComeFIAT", "NO");
    }

    private static String[] riga(String data, String tipoID, String sotto, String monetaU, String qtaU, String monetaE, String qtaE, String valore) {
        String id = data.replace(":", ".") + "_TestWallet_" + String.format("%03d", ++progressivo) + "_001_" + tipoID;
        String[] m = new String[Importazioni.ColonneTabella];
        Arrays.fill(m, "");
        m[0] = id;
        m[1] = data;
        m[3] = "TestWallet (SOL)";
        m[4] = sotto;
        m[5] = tipoID.equals("TI") ? "TRASFERIMENTO INTERNO" : tipoID.equals("AC") ? "ACQUISTO" : "VENDITA";
        m[8] = monetaU;
        m[9] = monetaU.isEmpty() ? "" : monetaU.equals("EUR") ? "FIAT" : "Crypto";
        m[10] = qtaU;
        m[11] = monetaE;
        m[12] = monetaE.isEmpty() ? "" : monetaE.equals("EUR") ? "FIAT" : "Crypto";
        m[13] = qtaE;
        m[15] = valore;
        m[22] = "M";
        Principale.MappaCryptoWallet.put(id, m);
        return m;
    }

    private void giroELaVendita(String plusPerWallet) {
        DatabaseH2.Pers_Opzioni_Scrivi("PlusXWallet", plusPerWallet);
        riga("2024-01-01 10:00", "AC", "Wallet", "EUR", "100", "SOL", "1", "100");
        //Apertura di una posizione: 0,01 SOL escono dal wallet ed entrano nel sottowallet, ai conti della posizione
        String[] u1 = riga("2024-01-05 15:42", "TI", "Wallet", "SOL", "-0.01", "", "", "1.50");
        String[] e1 = riga("2024-01-05 15:42", "TI", CauzionePosizioni.SOTTOWALLET, "", "", "SOL", "0.01", "1.50");
        u1[20] = e1[0];
        e1[20] = u1[0];
        //Chiusura: tornano
        String[] u2 = riga("2024-04-12 10:15", "TI", CauzionePosizioni.SOTTOWALLET, "SOL", "-0.01", "", "", "1.60");
        String[] e2 = riga("2024-04-12 10:15", "TI", "Wallet", "", "", "SOL", "0.01", "1.60");
        u2[20] = e2[0];
        e2[20] = u2[0];
        riga("2024-06-01 10:00", "VC", "Wallet", "SOL", "-1", "EUR", "150", "150");
    }

    @Test
    void ilGiroNonCreaPlusvalenzeNeCambiaIlCostoConLePlusvalenzePerWalletSpente() {
        giroELaVendita("NO");
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        verifica();
    }

    @Test
    void ilGiroNonCreaPlusvalenzeNeCambiaIlCostoConLePlusvalenzePerWalletAccese() {
        giroELaVendita("SI");
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        verifica();
    }

    private void verifica() {
        String[] vendita = Principale.MappaCryptoWallet.values().stream().filter(v -> v[0].endsWith("_VC")).findFirst().orElseThrow();
        assertEquals("100.00", vendita[16], "il costo di carico del SOL è quello dell'acquisto, il giro non l'ha toccato");
        assertEquals("50.00", vendita[19], "150 meno 100");
        assertEquals("", vendita[38], "nessun lotto mancante: il SOL che esce era tutto in giacenza");
        for (String[] v : Principale.MappaCryptoWallet.values()) {
            if (!v[0].endsWith("_TI")) continue;
            assertEquals("0.00", v[19], "un giroconto non realizza nulla");
            assertEquals("N", v[33]);
            assertEquals("", v[38], "né un lotto mancante");
        }
    }
}
