package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Giro dei prestiti: la liquidazione forzata di cripto messe a collaterale le riprende dal sotto-wallet del collaterale
 * ({@link GUI_ClassificazioneMovimento#ScaricaLiquidazioneDalCollaterale}) e la restituzione del prestito realizza al valore
 * del prestito ({@link Prestiti}, i casi completi in {@code PrestitiValoreTest}). Dati inventati.
 */
class PrestitiCollateraleTest {

    @TempDir
    static Path tempDir;

    private static final String WALLET = "Prestiti";
    private TreeMap<String, String[]> mappaOriginale;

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
    void mappaVuota() {
        mappaOriginale = Principale.MappaCryptoWallet;
        Principale.MappaCryptoWallet = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        Principale.Mappa_EMoney.clear();
        DatabaseH2.Pers_Opzioni_Scrivi("PL_CosiderareMovimentiNC", "SI");
        DatabaseH2.Pers_Opzioni_Scrivi("PlusXWallet", "NO");
    }

    @AfterEach
    void rimettiLaMappa() {
        Principale.MappaCryptoWallet = mappaOriginale;
    }

    private static String[] riga(String id, String data, String sottoWallet, String campo5, String campo18,
            String monetaU, String qtaU, String monetaE, String qtaE, String valore, String origine) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = id;
        v[1] = data;
        v[3] = WALLET;
        v[4] = sottoWallet;
        v[5] = campo5;
        v[8] = monetaU;
        v[9] = monetaU.isEmpty() ? "" : "Crypto";
        v[10] = qtaU;
        v[11] = monetaE;
        v[12] = monetaE.isEmpty() ? "" : "Crypto";
        v[13] = qtaE;
        v[15] = valore;
        v[18] = campo18;
        v[22] = origine;
        Principale.MappaCryptoWallet.put(id, v);
        return v;
    }

    /** Saldo di una moneta su wallet e sotto-wallet, con tutti i movimenti. */
    private static BigDecimal saldo(String sottoWallet, String moneta) {
        BigDecimal s = BigDecimal.ZERO;
        for (String[] v : Principale.MappaCryptoWallet.values()) {
            if (!WALLET.equals(v[3]) || !sottoWallet.equals(v[4])) continue;
            if (moneta.equals(v[8])) s = s.add(new BigDecimal(v[10]));
            if (moneta.equals(v[11])) s = s.add(new BigDecimal(v[13]));
        }
        return s;
    }

    /** Acquisto di 10 ETH, 4 messi a collaterale (prelievo e gamba speculare sul collaterale), liquidazione di 3. */
    private String[] scenarioLiquidazione() {
        riga("20240101100000_Prestiti_1_1_AC", "2024-01-01 10:00", "Principale", "ACQUISTO CRYPTO", "",
                "EUR", "-20000", "ETH", "10", "20000", "A")[9] = "FIAT";
        riga("20240201100000_Prestiti_2_1_PC", "2024-02-01 10:00", "Principale", "BLOCCO COLLATERALE",
                "PTW - Trasferimento a Collaterale", "ETH", "-4", "", "", "9000", "A")[20] = "20240201100000_Prestiti_2A_1_DC";
        riga("20240201100000_Prestiti_2A_1_DC", "2024-02-01 10:00", GUI_ClassificazioneMovimento.WALLET_COLLATERALE,
                "BLOCCO COLLATERALE", "DTW - Trasferimento Interno", "", "", "ETH", "4", "9000", "AU")[20] = "20240201100000_Prestiti_2_1_PC";
        String[] liq = riga("20240501100000_Prestiti_3_1_PC", "2024-05-01 10:00", "Principale", "LIQUIDAZIONE PRESTITO",
                GUI_ClassificazioneMovimento.CAMPO18_LIQUIDAZIONE_PRESTITO, "ETH", "-3", "", "", "4500", "A");
        return liq;
    }

    @Test
    void laLiquidazioneRiprendeLeCriptoDalCollateraleEISaldiTornano() {
        String[] liq = scenarioLiquidazione();
        assertEquals(0, new BigDecimal("3").compareTo(saldo("Principale", "ETH")), "prima: 10 - 4 - 3");

        BigDecimal q = GUI_ClassificazioneMovimento.ScaricaLiquidazioneDalCollaterale(liq[0]);

        assertEquals(0, new BigDecimal("3").compareTo(q));
        assertEquals(0, new BigDecimal("6").compareTo(saldo("Principale", "ETH")), "10 - 4 + 3 - 3");
        assertEquals(0, new BigDecimal("1").compareTo(saldo(GUI_ClassificazioneMovimento.WALLET_COLLATERALE, "ETH")), "4 - 3");
        String[] gambe = liq[20].split(",");
        assertEquals(2, gambe.length);
        String[] uscita = Principale.MappaCryptoWallet.get(gambe[0]);
        String[] entrata = Principale.MappaCryptoWallet.get(gambe[1]);
        assertEquals("PTW - Trasferimento Interno", uscita[18]);
        assertEquals(GUI_ClassificazioneMovimento.WALLET_COLLATERALE, uscita[4]);
        assertEquals("DTW - Trasferimento da Collaterale", entrata[18]);
        assertEquals("Principale", entrata[4]);
        assertEquals("AU", uscita[22]);
        assertEquals("4500.00", uscita[15], "valore in proporzione: 3 su 3");
        //Le due gambe stanno prima della liquidazione, l'uscita dal collaterale prima dell'entrata
        assertTrue(gambe[0].compareTo(gambe[1]) < 0 && gambe[1].compareTo(liq[0]) < 0);
        assertEquals(0, MovimentiCollegati.Controlla(Principale.MappaCryptoWallet.values()).Totale(), "collegamenti simmetrici");
        assertTrue(MovimentiCollegati.Controlla(Principale.MappaCryptoWallet.values()).SenzaCollegamento.isEmpty());
    }

    @Test
    void laPlusvalenzaDellaLiquidazioneNonCambia() {
        String[] liq = scenarioLiquidazione();
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        String prima = liq[19];

        GUI_ClassificazioneMovimento.ScaricaLiquidazioneDalCollaterale(liq[0]);
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();

        assertEquals("-1500.00", prima, "4500 - 3 x 2000");
        assertEquals(prima, liq[19]);
        assertEquals("S", liq[33]);
        for (String id : liq[20].split(",")) {
            assertEquals("0.00", Principale.MappaCryptoWallet.get(id)[19]);
        }
    }

    @Test
    void siRiprendeAlPiuQuantoEraBloccatoESenzaCollateraleNonSiFaNulla() {
        String[] liq = scenarioLiquidazione();
        liq[10] = "-6";
        assertEquals(0, new BigDecimal("4").compareTo(GUI_ClassificazioneMovimento.ScaricaLiquidazioneDalCollaterale(liq[0])));

        Principale.MappaCryptoWallet.clear();
        riga("20240101100000_Prestiti_1_1_DC", "2024-01-01 10:00", "Principale", "DEPOSITO CRYPTO", "", "", "", "LINK", "100", "1000", "A");
        String[] senza = riga("20240501100000_Prestiti_3_1_PC", "2024-05-01 10:00", "Principale", "LIQUIDAZIONE PRESTITO",
                GUI_ClassificazioneMovimento.CAMPO18_LIQUIDAZIONE_PRESTITO, "LINK", "-40", "", "", "300", "A");
        assertNull(GUI_ClassificazioneMovimento.ScaricaLiquidazioneDalCollaterale(senza[0]));
        assertEquals("", senza[20]);
        assertEquals(2, Principale.MappaCryptoWallet.size());
    }

    /**
     * Con terzi segmenti che cominciano con «0» ({@code 001}, {@code 0}) o con un punto il prefisso {@code 00}/{@code 01}
     * metteva l'entrata dopo la liquidazione ({@code 01001} &gt; {@code 001}): il wallet scendeva sotto zero fra le due.
     */
    @Test
    void leGambeStannoPrimaDellaLiquidazioneConQualunqueTerzoSegmento() {
        for (String terzo : new String[]{"3", "001", "0", "01", ".1", "C3", "1A"}) {
            Principale.MappaCryptoWallet.clear();
            riga("20240101100000_Prestiti_" + terzo + "_001_AC", "2024-01-01 10:00", "Principale", "ACQUISTO CRYPTO", "",
                    "EUR", "-4000", "ETH", "2", "4000", "A")[9] = "FIAT";
            String idBlocco = "20240201100000_Prestiti_" + terzo + "_001_PC";
            String idGamba = "20240201100000_Prestiti_" + terzo + "_002_DC";
            riga(idBlocco, "2024-02-01 10:00", "Principale", "BLOCCO COLLATERALE",
                    "PTW - Trasferimento a Collaterale", "ETH", "-2", "", "", "4000", "A")[20] = idGamba;
            riga(idGamba, "2024-02-01 10:00", GUI_ClassificazioneMovimento.WALLET_COLLATERALE,
                    "BLOCCO COLLATERALE", "DTW - Trasferimento Interno", "", "", "ETH", "2", "4000", "AU")[20] = idBlocco;
            String[] liq = riga("20240501100000_Prestiti_" + terzo + "_001_PC", "2024-05-01 10:00", "Principale",
                    "LIQUIDAZIONE PRESTITO", GUI_ClassificazioneMovimento.CAMPO18_LIQUIDAZIONE_PRESTITO, "ETH", "-2", "", "", "3000", "A");

            assertEquals(0, new BigDecimal("2").compareTo(GUI_ClassificazioneMovimento.ScaricaLiquidazioneDalCollaterale(liq[0])), terzo);
            String[] gambe = liq[20].split(",");
            var ordine = Principale.MappaCryptoWallet.comparator();
            assertTrue(ordine.compare(gambe[0], gambe[1]) < 0 && ordine.compare(gambe[1], liq[0]) < 0,
                    "terzo segmento " + terzo + ": " + gambe[0] + ", " + gambe[1] + ", " + liq[0]);
            //Il wallet non scende mai sotto zero, movimento dopo movimento
            BigDecimal s = BigDecimal.ZERO;
            for (String[] v : Principale.MappaCryptoWallet.values()) {
                if (!"Principale".equals(v[4])) continue;
                if ("ETH".equals(v[8])) s = s.add(new BigDecimal(v[10]));
                if ("ETH".equals(v[11])) s = s.add(new BigDecimal(v[13]));
                assertTrue(s.signum() >= 0, "terzo segmento " + terzo + ", wallet negativo dopo " + v[0] + ": " + s);
            }
            collateraleMaiNegativo();
        }
    }

    /** Il saldo del collaterale non scende mai sotto zero, movimento dopo movimento nell'ordine della mappa. */
    private static void collateraleMaiNegativo() {
        BigDecimal s = BigDecimal.ZERO;
        for (String[] v : Principale.MappaCryptoWallet.values()) {
            if (!WALLET.equals(v[3]) || !GUI_ClassificazioneMovimento.WALLET_COLLATERALE.equals(v[4])) continue;
            if ("ETH".equals(v[8])) s = s.add(new BigDecimal(v[10]));
            if ("ETH".equals(v[11])) s = s.add(new BigDecimal(v[13]));
            assertTrue(s.signum() >= 0, "collaterale negativo dopo " + v[0] + ": " + s);
        }
    }

    @Test
    void dueLiquidazioniClassificateDallaPiuRecenteNonPrendonoPiuDelBloccato() {
        String[] prima = scenarioLiquidazione();
        String[] seconda = riga("20240601100000_Prestiti_4_1_PC", "2024-06-01 10:00", "Principale", "LIQUIDAZIONE PRESTITO",
                GUI_ClassificazioneMovimento.CAMPO18_LIQUIDAZIONE_PRESTITO, "ETH", "-3", "", "", "4800", "A");

        //Bloccati 4: la seconda, classificata per prima, vede tutto il collaterale, la prima solo quanto la seconda lascia
        assertEquals(0, new BigDecimal("3").compareTo(GUI_ClassificazioneMovimento.ScaricaLiquidazioneDalCollaterale(seconda[0])));
        assertEquals(0, new BigDecimal("1").compareTo(GUI_ClassificazioneMovimento.ScaricaLiquidazioneDalCollaterale(prima[0])));
        collateraleMaiNegativo();
        assertEquals(0, BigDecimal.ZERO.compareTo(saldo(GUI_ClassificazioneMovimento.WALLET_COLLATERALE, "ETH")));
    }

    @Test
    void dueLiquidazioniInOrdineCronologicoSiDividonoIlBloccato() {
        String[] prima = scenarioLiquidazione();
        String[] seconda = riga("20240601100000_Prestiti_4_1_PC", "2024-06-01 10:00", "Principale", "LIQUIDAZIONE PRESTITO",
                GUI_ClassificazioneMovimento.CAMPO18_LIQUIDAZIONE_PRESTITO, "ETH", "-3", "", "", "4800", "A");

        assertEquals(0, new BigDecimal("3").compareTo(GUI_ClassificazioneMovimento.ScaricaLiquidazioneDalCollaterale(prima[0])));
        assertEquals(0, new BigDecimal("1").compareTo(GUI_ClassificazioneMovimento.ScaricaLiquidazioneDalCollaterale(seconda[0])));
        collateraleMaiNegativo();
    }

    @Test
    void gliIndiciScrittiAManoPuntanoAlleVociGiuste() {
        assertEquals(GUI_ClassificazioneMovimento.CB_DC_PRESTITO,
                GUI_ClassificazioneMovimento.CB_DC_SINGOLO[GUI_ClassificazioneMovimento.NTIPO_PRESTITO]);
        assertEquals(GUI_ClassificazioneMovimento.CB_PC_RESTITUZIONEPRESTITO,
                GUI_ClassificazioneMovimento.CB_PC_SINGOLO[GUI_ClassificazioneMovimento.NTIPO_RESTITUZIONE_PRESTITO]);
        assertEquals(GUI_ClassificazioneMovimento.CB_PC_LIQUIDAZIONEPRESTITO, GUI_ClassificazioneMovimento.CB_PC_SINGOLO[6]);
        assertEquals(GUI_ClassificazioneMovimento.CB_PC_SPESACARTA,
                GUI_ClassificazioneMovimento.CB_PC_SINGOLO[GUI_ClassificazioneMovimento.NTIPO_SPESA_CON_CARTA]);
        assertEquals(GUI_ClassificazioneMovimento.CB_DC_ANNULLOSPESA,
                GUI_ClassificazioneMovimento.CB_DC_SINGOLO[GUI_ClassificazioneMovimento.NTIPO_ANNULLO_SPESA_CARTA]);
    }

    @Test
    void lAnnullamentoTogliLeDueGambe() {
        String[] liq = scenarioLiquidazione();
        GUI_ClassificazioneMovimento.ScaricaLiquidazioneDalCollaterale(liq[0]);
        assertEquals(6, Principale.MappaCryptoWallet.size());

        Map<String, String[]> parti = new TreeMap<>();
        parti.put(liq[0], (liq[0] + "," + liq[20]).split(","));
        GUI_ClassificazioneMovimento.RiportaTransazioniASituazioneIniziale(parti);

        assertEquals(4, Principale.MappaCryptoWallet.size());
        assertEquals("", liq[18]);
        assertEquals("", liq[20]);
        assertEquals("PRELIEVO CRYPTO", liq[5]);
    }

    @Test
    void laRestituzioneDelPrestitoRealizzaAlValoreDelPrestito() {
        riga("20240101100000_Prestiti_1_1_DC", "2024-01-01 10:00", "Principale", "PRESTITO", GUI_ClassificazioneMovimento.CAMPO18_PRESTITO,
                "", "", "USDC", "500", "460", "A");
        String[] restituzione = riga("20240601100000_Prestiti_2_1_PC", "2024-06-01 10:00", "Principale",
                GUI_ClassificazioneMovimento.CAMPO5_RESTITUZIONE_PRESTITO, GUI_ClassificazioneMovimento.CAMPO18_RESTITUZIONE_PRESTITO,
                "USDC", "-500", "", "", "470", "A");

        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();

        assertEquals("460.00", restituzione[16]);
        assertEquals("0.00", restituzione[19], "corrispettivo 460 (valore del prestito, Prestiti) - costo 460, non 470 di mercato");
        assertEquals("S", restituzione[33]);
        assertEquals(Principale_Dashboard.Flusso.NESSUNO, Principale_Dashboard.Flusso(restituzione), "nessun euro esce");
    }
}
