package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Un conto ether.fi Cash ({@link Trans_EtherFi}) non si confronta con la blockchain nella colonna di "Giacenze a data": i fondi stanno nel
 * collaterale del protocollo e non all'indirizzo, quindi il saldo del nodo (zero) contro quello dell'archivio sarebbe una differenza falsa
 * (per esempio 500 EURC dell'archivio contro zero sul nodo). Un wallet normale si confronta come sempre. Indirizzi inventati.
 */
class GiacenzeBlockchainEtherFiTest {

    private static final String CONTO_CASH = "0x1111111111111111111111111111111111111111";
    private static final String ALTRO = "0x2222222222222222222222222222222222222222";

    @TempDir
    static Path tempDir;

    @BeforeAll
    static void apreDatabaseTemporaneo() {
        VarStatiche.setWorkingDirectory(tempDir.toString() + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase(), "Impossibile creare il database H2 temporaneo per i test");
        DatabaseH2.Pers_Opzioni_Scrivi(Trans_EtherFi.OPZIONE_SAFE, CONTO_CASH);
        Principale.Mappa_ChainExplorer.put("OP", new String[]{"", "", "ETH", "optimism", "optimism"});
    }

    @AfterAll
    static void chiudeDatabase() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @Test
    void unContoEtherFiCashNonSiConfronta() {
        assertNull(GiacenzeBlockchain.WalletDaLeggere(CONTO_CASH + " (OP)", "Wallet", List.of("Wallet")));
        assertNull(GiacenzeBlockchain.WalletDaLeggere(CONTO_CASH.toUpperCase().replace("0X", "0x") + " (OP)", "Tutti", List.of("Wallet")));
    }

    @Test
    void unWalletNormaleSiConfrontaCome_Sempre() {
        String[] r = GiacenzeBlockchain.WalletDaLeggere(ALTRO + " (OP)", "Wallet", List.of("Wallet"));
        assertNotNull(r);
        assertArrayEquals(new String[]{ALTRO, "OP"}, r);
    }
}
