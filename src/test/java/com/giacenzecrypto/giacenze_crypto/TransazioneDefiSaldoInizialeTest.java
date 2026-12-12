package com.giacenzecrypto.giacenze_crypto;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Il saldo iniziale dei nodi pubblici (decisione D6) diventa depositi da classificare con la nota e la chiave nel campo dati, e
 * resta fuori dalla classificazione automatica. Dati inventati, nessuna rete (prezzi spenti).
 */
class TransazioneDefiSaldoInizialeTest {

    private static final String W = "0x1111111111111111111111111111111111111111";
    private static final String TOKEN = "0xaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";
    private static final String ZERO = "0x0000000000000000000000000000000000000000";

    @TempDir
    static Path tempDir;

    @BeforeAll
    static void apreDatabaseTemporaneo() {
        VarStatiche.setWorkingDirectory(tempDir.toString() + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
    }

    @AfterAll
    static void chiudeDatabase() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @Test
    void ilSaldoInizialeEUnDepositoDaClassificareConLaSuaNota() {
        TransazioneDefi t = new TransazioneDefi();
        t.DataOra = "2022-08-31 15:00:00";
        t.Rete = "ARB";
        t.Wallet = W;
        t.Blocco = "22207817";
        t.HashTransazione = "0x" + "b".repeat(64);
        t.MonetaCommissioni = "ETH";
        t.SaldoIniziale = true;
        List<String[]> righe = Prezzi.SenzaValorizzare(() -> {
            t.InserisciMonete("ETH", "ETH", "ETH", ZERO, "1.5", "Crypto");
            t.InserisciMonete("TKN", "Token", TOKEN, ZERO, "20", "Crypto");
            return t.RitornaRigheTabella();
        });
        assertEquals(2, righe.size(), "un deposito per moneta, nessuna commissione");
        for (String[] r : righe) {
            assertTrue(r[0].endsWith("_DC"), r[0]);
            assertEquals("", r[18], "da classificare");
            assertTrue(r[21].contains("blocco 22207817") && r[21].startsWith("Saldo al primo movimento reperibile"), r[21]);
            assertTrue(Principale_DepositiPrelievi.SaldoIniziale(r));
            assertEquals("22207817", Derivati.Dati(r).get(Principale_DepositiPrelievi.CHIAVE_SALDO_INIZIALE));
        }
    }

    @Test
    void unDepositoNormaleNonEUnSaldoIniziale() {
        TransazioneDefi t = new TransazioneDefi();
        t.DataOra = "2022-08-31 15:00:00";
        t.Rete = "ARB";
        t.Wallet = W;
        t.Blocco = "22207900";
        t.HashTransazione = "0x" + "c".repeat(64);
        t.MonetaCommissioni = "ETH";
        List<String[]> righe = Prezzi.SenzaValorizzare(() -> {
            t.InserisciMonete("TKN", "Token", TOKEN, "0x2222222222222222222222222222222222222222", "20", "Crypto");
            return t.RitornaRigheTabella();
        });
        assertEquals(1, righe.size());
        assertFalse(Principale_DepositiPrelievi.SaldoIniziale(righe.get(0)));
        assertFalse(righe.get(0)[21].startsWith("Saldo al primo movimento reperibile"));
    }
}
