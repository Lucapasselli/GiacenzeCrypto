package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.TreeMap;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Restituzione e liquidazione di un prestito al valore del prestito ({@link Prestiti}, piano del 03/12/2026): il corrispettivo
 * delle cripto che escono è il valore dei fondi ricevuti col prestito, la parte oltre il prestito resta al valore di mercato.
 * I quattro casi della discussione, la liquidazione, prestiti parziali e multipli, il ricalcolo incrementale. Dati inventati.
 */
class PrestitiValoreTest {

    @TempDir
    static Path tempDir;

    private static final String WALLET = "Prestiti";
    private TreeMap<String, String[]> mappaOriginale;
    private int n;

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
        Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
        n = 0;
    }

    @AfterEach
    void rimettiLaMappa() {
        Principale.MappaCryptoWallet = mappaOriginale;
        Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
        Prestiti.Invalida();
    }

    private String[] riga(String data, String categoria, String campo18,
            String monetaU, String qtaU, String monetaE, String qtaE, String valore) {
        n++;
        String id = data.replaceAll("[^0-9]", "") + "00_" + WALLET + "_" + n + "_1_" + categoria;
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = id;
        v[1] = data;
        v[3] = WALLET;
        v[4] = "Principale";
        v[8] = monetaU;
        v[9] = monetaU.isEmpty() ? "" : monetaU.equals("EUR") ? "FIAT" : "Crypto";
        v[10] = qtaU;
        v[11] = monetaE;
        v[12] = monetaE.isEmpty() ? "" : monetaE.equals("EUR") ? "FIAT" : "Crypto";
        v[13] = qtaE;
        v[15] = valore;
        v[18] = campo18;
        v[22] = "A";
        Principale.MappaCryptoWallet.put(id, v);
        return v;
    }

    private String[] prestito(String data, String moneta, String qta, String valore) {
        return riga(data, "DC", GUI_ClassificazioneMovimento.CAMPO18_PRESTITO, "", "", moneta, qta, valore);
    }

    private String[] restituzione(String data, String moneta, String qta, String valore) {
        return riga(data, "PC", GUI_ClassificazioneMovimento.CAMPO18_RESTITUZIONE_PRESTITO, moneta, "-" + qta, "", "", valore);
    }

    private String[] vendita(String data, String moneta, String qta, String euro) {
        return riga(data, "VC", "", moneta, "-" + qta, "EUR", euro, euro);
    }

    private String[] acquisto(String data, String moneta, String qta, String euro) {
        return riga(data, "AC", "", "EUR", "-" + euro, moneta, qta, euro);
    }

    private static BigDecimal plus(String[] v) {
        return new BigDecimal(v[19]);
    }

    private static void uguale(String atteso, String[] v, String messaggio) {
        assertEquals(0, new BigDecimal(atteso).compareTo(plus(v)), messaggio + " (plusvalenza " + v[19] + ")");
    }

    @Test
    void caso1_BtcACostoZeroNonSfuggeConUnPrestito() {
        riga("2024-01-01 10:00", "DC", "DCZ - Costo di carico zero", "", "", "BTC", "1", "30000");
        prestito("2024-02-01 10:00", "BTC", "1", "50000");
        String[] vend = vendita("2024-02-02 10:00", "BTC", "1", "50000");
        String[] rest = restituzione("2024-03-01 10:00", "BTC", "1", "60000");

        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();

        uguale("0", vend, "la vendita scarica il BTC del prestito, costo 50.000");
        uguale("50000", rest, "la restituzione scarica il BTC a costo 0 con corrispettivo 50.000, non il mercato (60.000)");
        assertEquals("60000", rest[15], "il valore di mercato resta nella riga");
        assertEquals(0, new BigDecimal("50000").compareTo(new BigDecimal(Prestiti.CorrispettivoFiscale(rest))));
        assertTrue(Prestiti.CorrispettivoDiverso(rest));
    }

    @Test
    void caso2_PrestitoTenutoERestituitoNonDaPlusvalenzaFantasma() {
        prestito("2024-01-01 10:00", "ETH", "1", "2000");
        String[] rest = restituzione("2024-06-01 10:00", "ETH", "1", "3000");

        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();

        uguale("0", rest, "2.000 - 2.000");
        assertEquals("S", rest[33]);
    }

    @Test
    void caso3_VenditaAlloScopertoInGuadagno() {
        prestito("2024-01-01 10:00", "ETH", "1", "2000");
        String[] vend = vendita("2024-01-02 10:00", "ETH", "1", "2000");
        acquisto("2024-03-01 10:00", "ETH", "1", "1000");
        String[] rest = restituzione("2024-03-02 10:00", "ETH", "1", "1000");

        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();

        uguale("0", vend, "2.000 - 2.000");
        uguale("1000", rest, "corrispettivo 2.000, costo 1.000");
    }

    @Test
    void caso4_VenditaAlloScopertoInPerdita() {
        prestito("2024-01-01 10:00", "ETH", "1", "2000");
        vendita("2024-01-02 10:00", "ETH", "1", "2000");
        acquisto("2024-03-01 10:00", "ETH", "1", "3000");
        String[] rest = restituzione("2024-03-02 10:00", "ETH", "1", "3000");

        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();

        uguale("-1000", rest, "corrispettivo 2.000, costo 3.000");
    }

    @Test
    void liquidazioneConDebitoIndicatoChiudeIlPrestitoAlSuoValore() {
        acquisto("2024-01-01 10:00", "USDC", "3000", "3000");
        prestito("2024-01-02 10:00", "ETH", "1", "2000");
        String[] liq = riga("2024-05-01 10:00", "PC", GUI_ClassificazioneMovimento.CAMPO18_LIQUIDAZIONE_PRESTITO,
                "USDC", "-3000", "", "", "3000");
        Prestiti.ImpostaDebito(liq, "ETH", "1");
        String[] vend = vendita("2024-06-01 10:00", "ETH", "1", "3000");

        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();

        uguale("-1000", liq, "corrispettivo 2.000 (debito estinto al valore del prestito), costo 3.000");
        uguale("1000", vend, "l'ETH preso in prestito costa 2.000");
        assertTrue(Prestiti.SenzaPrestito().isEmpty());
    }

    @Test
    void liquidazioneSenzaDebitoIndicatoRestaComePrima() {
        acquisto("2024-01-01 10:00", "USDC", "3000", "3000");
        prestito("2024-01-02 10:00", "ETH", "1", "2000");
        String[] liq = riga("2024-05-01 10:00", "PC", GUI_ClassificazioneMovimento.CAMPO18_LIQUIDAZIONE_PRESTITO,
                "USDC", "-3000", "", "", "3100");

        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();

        uguale("100", liq, "valore di mercato 3.100 meno costo 3.000, come prima del 03/12");
        assertFalse(Prestiti.CorrispettivoDiverso(liq));
        assertEquals(java.util.List.of(liq[0]), Prestiti.SenzaPrestito());
        assertTrue(Prestiti.Abbinamento(liq[0]).SenzaDebito);
    }

    @Test
    void dueRestituzioniChiudonoDuePrestitiDalPiuVecchioEGliInteressiVannoAlMercato() {
        acquisto("2024-01-01 09:00", "USDC", "10", "9");
        String[] a = prestito("2024-01-01 10:00", "USDC", "500", "460");
        String[] b = prestito("2024-02-01 10:00", "USDC", "500", "480");
        String[] r1 = restituzione("2024-03-01 10:00", "USDC", "600", "570");
        String[] r2 = restituzione("2024-04-01 10:00", "USDC", "405", "380");

        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();

        Prestiti.Esito e1 = Prestiti.Abbinamento(r1[0]);
        assertEquals(2, e1.Quote.size());
        assertEquals(a[0], e1.Quote.get(0).IdPrestito());
        assertEquals(0, new BigDecimal("500").compareTo(e1.Quote.get(0).Qta()));
        assertEquals(0, new BigDecimal("100").compareTo(e1.Quote.get(1).Qta()));
        assertEquals(0, new BigDecimal("556.00").compareTo(new BigDecimal(Prestiti.CorrispettivoFiscale(r1))), "460 + 480 x 100 / 500");

        Prestiti.Esito e2 = Prestiti.Abbinamento(r2[0]);
        assertEquals(1, e2.Quote.size());
        assertEquals(b[0], e2.Quote.get(0).IdPrestito());
        assertEquals(0, new BigDecimal("5").compareTo(e2.Eccedenza()), "interessi: 405 - 400 rimasti");
        //480 x 400 / 500 = 384, più 380 x 5 / 405 = 4,69
        assertEquals(0, new BigDecimal("388.69").compareTo(new BigDecimal(Prestiti.CorrispettivoFiscale(r2))));
        assertEquals(0, Prestiti.Registro().Residui.get(a[0]).signum());
        assertEquals(0, Prestiti.Registro().Residui.get(b[0]).signum());
        //Le colonne dell'RT tornano: corrispettivo - costo = plusvalenza
        for (String[] r : new String[][]{r1, r2}) {
            assertEquals(0, new BigDecimal(Prestiti.CorrispettivoFiscale(r)).subtract(new BigDecimal(r[16])).compareTo(plus(r)));
        }
    }

    @Test
    void restituzioneSenzaPrestitoApertoOInAltraMonetaRestaAlValoreDiMercato() {
        acquisto("2024-01-01 09:00", "USDT", "500", "460");
        prestito("2024-01-01 10:00", "USDC", "500", "460");
        String[] rest = restituzione("2024-03-01 10:00", "USDT", "500", "470");

        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();

        uguale("10", rest, "470 - 460: nessun prestito in USDT");
        assertEquals(java.util.List.of(rest[0]), Prestiti.SenzaPrestito());
        assertFalse(Prestiti.CorrispettivoDiverso(rest));
    }

    @Test
    void ilPrestitoDopoLaRestituzioneNonLaChiude() {
        acquisto("2024-01-01 09:00", "ETH", "1", "2000");
        String[] rest = restituzione("2024-02-01 10:00", "ETH", "1", "2500");
        prestito("2024-03-01 10:00", "ETH", "1", "3000");

        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();

        uguale("500", rest, "valore di mercato");
    }

    @Test
    void cambiareIlValoreDelPrestitoAggiornaLaRestituzioneAncheInIncrementale() {
        riga("2024-01-01 10:00", "DC", "DCZ - Costo di carico zero", "", "", "BTC", "1", "30000");
        String[] p = prestito("2024-02-01 10:00", "BTC", "1", "50000");
        String[] vend = vendita("2024-02-02 10:00", "BTC", "1", "50000");
        String[] rest = restituzione("2024-03-01 10:00", "BTC", "1", "60000");
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        uguale("50000", rest, "prima");

        p[15] = "40000";
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        assertFalse(Calcoli_PlusvalenzeNew.UltimaPassata_Completa, "deve essere una passata incrementale");
        uguale("10000", vend, "50.000 - 40.000");
        uguale("40000", rest, "corrispettivo nuovo 40.000");

        Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        uguale("40000", rest, "la passata completa dà lo stesso");
    }

    @Test
    void cambiareIlDebitoEstintoRicalcolaLaLiquidazione() {
        acquisto("2024-01-01 10:00", "USDC", "3000", "3000");
        prestito("2024-01-02 10:00", "ETH", "1", "2000");
        String[] liq = riga("2024-05-01 10:00", "PC", GUI_ClassificazioneMovimento.CAMPO18_LIQUIDAZIONE_PRESTITO,
                "USDC", "-3000", "", "", "3000");
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        uguale("0", liq, "senza debito: mercato");

        Prestiti.ImpostaDebito(liq, "ETH", "0.5");
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        //Debito di 0,5 ETH tutto dentro il prestito: corrispettivo 2.000 x 0,5 / 1 = 1.000, nessuna parte al mercato
        uguale("-2000", liq, "corrispettivo 1.000 (metà prestito), costo 3.000");
    }

    @Test
    void annullandoLaClassificazioneIlDebitoEstintoSeNeVa() {
        acquisto("2024-01-01 10:00", "USDC", "3000", "3000");
        prestito("2024-01-02 10:00", "ETH", "1", "2000");
        String[] liq = riga("2024-05-01 10:00", "PC", GUI_ClassificazioneMovimento.CAMPO18_LIQUIDAZIONE_PRESTITO,
                "USDC", "-3000", "", "", "3000");
        liq[Derivati.CAMPO_DATI] = "nftUscita=7";
        Prestiti.ImpostaDebito(liq, "ETH", "1");
        assertEquals("debitoMoneta=ETH|debitoQta=1|", Prestiti.DatiImpronta(liq));

        GUI_ClassificazioneMovimento.RiportaTransazioniASituazioneIniziale(new String[]{liq[0]}, liq[0]);

        assertEquals("", liq[18]);
        assertEquals("", Prestiti.DatiImpronta(liq), "l'annullamento è esatto");
        assertEquals("nftUscita=7", liq[Derivati.CAMPO_DATI], "le altre chiavi del campo dati restano");

        //Riclassificata come liquidazione senza debito: torna al valore di mercato
        liq[18] = GUI_ClassificazioneMovimento.CAMPO18_LIQUIDAZIONE_PRESTITO;
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        uguale("0", liq, "3.000 - 3.000");
    }

    @Test
    void ilDebitoSiScriveComeQuantitaEMoneta() {
        assertArrayEquals(new String[]{"USDC", "500"}, Prestiti.LeggiDebito("500 USDC"));
        assertArrayEquals(new String[]{"USDC", "500.5"}, Prestiti.LeggiDebito(" USDC  500,50 "));
        assertArrayEquals(new String[]{"1INCH", "3"}, Prestiti.LeggiDebito("3 1INCH"));
        assertNull(Prestiti.LeggiDebito("500"));
        assertNull(Prestiti.LeggiDebito("-5 USDC"));
        assertNull(Prestiti.LeggiDebito("tanti USDC"));
    }

    @Test
    void laPropostaDelDebitoVieneDalBurnAaveNellaStessaTransazione() {
        acquisto("2024-01-01 09:00", "WETH", "2", "4000");
        prestito("2024-01-01 10:00", "USDT", "1000", "920");
        prestito("2024-01-02 10:00", "USDC", "300", "280");
        String[] liq = riga("2024-05-01 10:00", "PC", GUI_ClassificazioneMovimento.CAMPO18_LIQUIDAZIONE_PRESTITO, "WETH", "-0.4", "", "", "1050");
        liq[24] = "0xtransazione";
        String[] burn = riga("2024-05-01 10:00", "PC", "PWN - BURN TOKEN DI DEBITO", "variableDebtArbUSDT", "-950.25", "", "", "0.00");
        burn[24] = "0xtransazione";
        burn[25] = "Aave Arbitrum Variable Debt USDT";

        assertArrayEquals(new String[]{"USDT", "950.25"}, Prestiti.PropostaDebito(liq[0]));
        assertEquals(2, Prestiti.ApertiPrima(liq[0]).size());

        burn[24] = "0xaltra";
        assertArrayEquals(new String[]{"", ""}, Prestiti.PropostaDebito(liq[0]), "due monete aperte e nessun burn: nessuna proposta");
    }

    @Test
    void senzaBurnLaPropostaEIlResiduoDellUnicaMonetaAperta() {
        acquisto("2024-01-01 09:00", "WETH", "2", "4000");
        prestito("2024-01-01 10:00", "USDC", "1000", "920");
        restituzione("2024-02-01 10:00", "USDC", "400", "370");
        String[] liq = riga("2024-05-01 10:00", "PC", GUI_ClassificazioneMovimento.CAMPO18_LIQUIDAZIONE_PRESTITO, "WETH", "-0.4", "", "", "1050");

        assertArrayEquals(new String[]{"USDC", "600"}, Prestiti.PropostaDebito(liq[0]));
    }

    @Test
    void laSpiegazioneDiceDaDoveVieneIlCorrispettivo() {
        acquisto("2024-01-01 09:00", "USDC", "10", "9");
        prestito("2024-01-01 10:00", "USDC", "500", "460");
        String[] rest = restituzione("2024-03-01 10:00", "USDC", "505", "470");
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();

        java.util.List<String> s = Prestiti.Spiegazione(rest[0]);
        assertEquals("Quantità restituita: 505 USDC", s.get(0));
        assertEquals("Prestito del 2024-01-01 10:00: 500 USDC chiusi, valore al prestito 460.00 €", s.get(1));
        assertEquals("Oltre i prestiti aperti (interessi): 5 USDC, al valore di mercato 4.65 €", s.get(2));
        assertEquals("Corrispettivo fiscale: 464.65 € (valore di mercato del movimento 470.00 €)", s.get(3));
        assertEquals("464.65", Prestiti.ColonnaCorrispettivo(rest));
        for (String r : s) assertFalse(r.contains(";"), "niente punto e virgola nei testi");
        assertTrue(Principale_GiroMovimento.Spiega(rest, Principale.MappaCryptoWallet).startsWith("Restituzione di un prestito: Quantità restituita"));
    }

    @Test
    void lAvvisoNegliErroriContaLeRigheSenzaPrestito() {
        prestito("2024-01-01 10:00", "USDC", "500", "460");
        restituzione("2024-02-01 10:00", "USDC", "500", "465");
        restituzione("2024-03-01 10:00", "USDT", "10", "9");
        assertEquals(1, Prestiti.SenzaPrestito(new java.util.ArrayList<>(Principale.MappaCryptoWallet.values())).size());

        Principale_Errori.Contatori c = new Principale_Errori.Contatori(0, 0, 0, 0, 0, 0, false, 1);
        assertEquals(1, c.totale());
        assertEquals(Principale_Errori.ID_PRESTITI_SENZA_ABBINAMENTO, Principale_Errori.Voci(c).get(0).id());
        assertFalse(Principale_Errori.Voci(c).get(0).descrizione().contains(";"));
    }

    @Test
    void ilCorrispettivoFiscaleDelleAltreRigheEIlValore() {
        acquisto("2024-01-01 10:00", "ETH", "1", "2000");
        String[] vend = vendita("2024-02-01 10:00", "ETH", "1", "2500");
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        assertSame(vend[15], Prestiti.CorrispettivoFiscale(vend), "per le righe ordinarie si legge v[15] così com'è");
    }
}
