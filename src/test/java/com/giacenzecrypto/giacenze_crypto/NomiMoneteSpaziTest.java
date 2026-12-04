package com.giacenzecrypto.giacenze_crypto;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Il nome della moneta è la chiave della pila LIFO: un NFT senza simbolo importato come {@code " (0x…)"} e la stessa moneta
 * scritta a mano come {@code "(0x…)"} (la modifica manuale toglie gli spazi) finivano su due pile, con LiFo mancante sulle uscite
 * e giacenze negative. {@link MovimentiCrypto#NormalizzaNomiMonete} toglie gli spazi ai bordi al caricamento, all'inserimento e
 * prima di ogni ricalcolo. Dati inventati.
 */
class NomiMoneteSpaziTest {

    private static final String NFT = "(0x1111111111111111111111111111111111111111)";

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
    void setUp() {
        Principale.MappaCryptoWallet.clear();
        Principale.Mappa_EMoney.clear();
        DatabaseH2.Pers_Opzioni_Scrivi("PL_CosiderareMovimentiNC", "SI");
        DatabaseH2.Pers_Opzioni_Scrivi("PlusXWallet", "NO");
        DatabaseH2.Pers_Opzioni_Scrivi("Plusvalenze_NoPlusvalenzeCommissioni", "NO");
        DatabaseH2.Pers_Opzioni_Scrivi("Plusvalenze_Pre2023EarnCostoZero", "NO");
        DatabaseH2.Pers_Opzioni_Scrivi("Plusvalenze_Pre2023ScambiRilevanti", "NO");
        DatabaseH2.Pers_Opzioni_Scrivi("Plusvalenze_ScambiSempreRilevanti", "NO");
        DatabaseH2.Pers_Opzioni_Scrivi("CashBackComeFIAT", "NO");
    }

    private static String[] riga(String moneta8, String moneta11) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[8] = moneta8;
        v[11] = moneta11;
        return v;
    }

    private static String[] movimento(String data, String tipoID, String monetaU, String tipoU, String qtaU,
            String monetaE, String tipoE, String qtaE, String valore) {
        String id = data.replace(":", ".") + "_TEST_" + String.format("%03d", ++progressivo) + "_001_" + tipoID;
        String[] m = new String[Importazioni.ColonneTabella];
        Arrays.fill(m, "");
        m[0] = id;
        m[1] = data;
        m[3] = "TestWallet";
        m[8] = monetaU;
        m[9] = tipoU;
        m[10] = qtaU;
        m[11] = monetaE;
        m[12] = tipoE;
        m[13] = qtaE;
        m[15] = valore;
        m[22] = "M";
        Principale.MappaCryptoWallet.put(id, m);
        return m;
    }

    @Test
    void normalizza_togliGliSpaziAiBordiDeiDueNomi() {
        String[] v = riga(" " + NFT, "BTC ");
        assertTrue(MovimentiCrypto.NormalizzaNomiMonete(v));
        assertEquals(NFT, v[8]);
        assertEquals("BTC", v[11]);
    }

    @Test
    void normalizza_nomeGiaPulitoOVuoto_nonCambiaNulla() {
        String[] v = riga(NFT, "");
        assertFalse(MovimentiCrypto.NormalizzaNomiMonete(v));
        assertEquals(NFT, v[8]);
        assertEquals("", v[11]);
    }

    @Test
    void normalizza_spaziInterniRestano() {
        String[] v = riga("PEPE (0xabc) **", "");
        assertFalse(MovimentiCrypto.NormalizzaNomiMonete(v));
        assertEquals("PEPE (0xabc) **", v[8]);
    }

    @Test
    void normalizza_rigaNullaOCorta_nonFallisce() {
        assertFalse(MovimentiCrypto.NormalizzaNomiMonete((String[]) null));
        assertFalse(MovimentiCrypto.NormalizzaNomiMonete(new String[5]));
        String[] conNull = riga(null, null);
        assertFalse(MovimentiCrypto.NormalizzaNomiMonete(conNull));
    }

    @Test
    void normalizzaTutti_contaIMovimentiCambiati() {
        List<String[]> righe = List.of(riga(" A", "B"), riga("A", "B"), riga("A ", " B"));
        assertEquals(2, MovimentiCrypto.NormalizzaNomiMonete(righe));
    }

    @Test
    void nomeMonetaAttuale_nonToccaLaRiga() {
        String[] v = riga(" " + NFT, "");
        assertEquals(NFT, MovimentiCrypto.NomeMonetaAttuale(v, 8));
        assertEquals(" " + NFT, v[8]);
        assertEquals("", MovimentiCrypto.NomeMonetaAttuale(null, 8));
    }

    /** Il caso segnalato: entrata scritta a mano senza spazio, uscita importata con lo spazio. Una pila sola, nessun LiFo mancante. */
    @Test
    void motore_entrataSenzaSpazioUscitaConSpazio_stessaPila() {
        String[] acq = movimento("2024-01-01 10:00", "AC", "EUR", "FIAT", "-100", NFT, "NFT", "2", "100");
        String[] ven = movimento("2024-06-01 10:00", "VC", " " + NFT, "NFT", "-1", "EUR", "FIAT", "80", "80");

        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();

        assertEquals(NFT, ven[8], "il ricalcolo toglie lo spazio prima di elaborare");
        assertEquals("", ven[38], "nessuna anomalia LIFO: entrata e uscita sono la stessa moneta");
        assertEquals("50.00", ven[16], "costo di carico di 1 dei 2 NFT comprati a 100");
        assertEquals("100", acq[17]);
    }

    @Test
    void chiaveDeduplica_ignoraGliSpaziAiBordiDelNome() {
        String[] archivio = riga(NFT, "EUR");
        archivio[0] = "20240601100000_Wallet_1_1_VC";
        archivio[3] = "Wallet";
        archivio[10] = "-1";
        archivio[13] = "80";
        String[] dalFile = archivio.clone();
        dalFile[8] = " " + NFT;
        assertEquals(Importazioni.F_buildKeyMovimento(archivio), Importazioni.F_buildKeyMovimento(dalFile));
    }

    @Test
    void exportModificheManuali_laMigrazioneDelNomeNonEUnaModifica() {
        String[] iniziale = riga(" " + NFT, "EUR");
        String[] finale = riga(NFT, "EUR");
        assertFalse(Principale_Opzioni_ModificheManuali.CampiCambiati(iniziale, finale).contains(8));
        finale[8] = "ALTRO";
        assertTrue(Principale_Opzioni_ModificheManuali.CampiCambiati(iniziale, finale).contains(8));
    }

    @Test
    void rinomina_salvataEConSpazio_siLeggeSenza() {
        DatabaseH2.RinominaToken_Scrivi("0x2222_ARB", " (0x2222)", " (0x2222) ** ");
        String[] nomi = DatabaseH2.RinominaToken_Leggi("0x2222_ARB");
        assertEquals("(0x2222)", nomi[0]);
        assertEquals("(0x2222) **", nomi[1]);
        assertEquals("(0x2222) **", DatabaseH2.RinominaToken_LeggiTabella().get("0x2222_ARB"));
    }
}
