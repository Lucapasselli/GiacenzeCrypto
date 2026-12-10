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

    @Test
    void restituzioneInAltraMonetaConDebitoIndicatoChiudeIlPrestitoAlSuoValore() {
        acquisto("2024-01-01 10:00", "BTC", "0.1", "3000");
        String[] p = prestito("2024-02-01 10:00", "USDC", "5000", "4600");
        String[] rest = restituzione("2024-03-01 10:00", "BTC", "0.1", "5200");

        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        uguale("2200", rest, "senza debito indicato: valore di mercato 5.200 meno costo 3.000, come prima");
        assertEquals(java.util.List.of(rest[0]), Prestiti.SenzaPrestito());
        assertTrue(Prestiti.ChiedereDebitoRestituzione(rest[0]), "nessun prestito in BTC, uno aperto in USDC: si chiede il debito");

        Prestiti.ImpostaDebito(rest, "USDC", "5000");
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();

        uguale("1600", rest, "corrispettivo 4.600 (valore dei fondi USDC ricevuti), costo 3.000: il debito entra nell'impronta");
        assertTrue(Prestiti.SenzaPrestito().isEmpty());
        assertEquals(0, Prestiti.Registro().Residui.get(p[0]).signum(), "il prestito in USDC è chiuso");
        Prestiti.Esito e = Prestiti.Abbinamento(rest[0]);
        assertTrue(e.ConDebito);
        assertEquals("USDC", e.Moneta);
        assertTrue(Prestiti.Spiegazione(rest[0]).get(0).startsWith("Debito estinto: 5000 USDC (restituiti 0.1 BTC)"),
                Prestiti.Spiegazione(rest[0]).toString());
        assertTrue(Prestiti.ChiedereDebitoRestituzione(rest[0]), "con il debito già indicato si richiede (riclassificazione)");
    }

    @Test
    void restituzioneInAltraMonetaConInteressiLiValutaAlMercato() {
        acquisto("2024-01-01 10:00", "BTC", "0.1", "3000");
        prestito("2024-02-01 10:00", "USDC", "5000", "4600");
        String[] rest = restituzione("2024-03-01 10:00", "BTC", "0.1", "5250");
        Prestiti.ImpostaDebito(rest, "USDC", "5250");

        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();

        //5.000 USDC chiusi al valore del prestito (4.600), 250 USDC di interessi al mercato: 5.250 × 250 / 5.250 = 250
        uguale("1850", rest, "corrispettivo 4.850, costo 3.000");
        assertTrue(Prestiti.SenzaPrestito().isEmpty());
    }

    @Test
    void debitoNellaStessaMonetaNonConta() {
        acquisto("2024-01-01 09:00", "USDC", "100", "90");
        prestito("2024-01-01 10:00", "USDC", "500", "460");
        String[] rest = restituzione("2024-03-01 10:00", "USDC", "600", "570");
        Prestiti.ImpostaDebito(rest, "USDC", "500");

        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();

        assertNull(Prestiti.DebitoRestituzione(rest));
        Prestiti.Esito e = Prestiti.Abbinamento(rest[0]);
        assertFalse(e.ConDebito);
        assertEquals(0, new BigDecimal("600").compareTo(e.Base), "la restituzione chiude la quantità che esce, non il debito indicato");
        //Corrispettivo 460 + 100 × 570 / 600 = 555, costo LIFO 460 (prestito) + 90 (acquisto) = 550
        uguale("5", rest, "come senza debito indicato");
        assertFalse(Prestiti.ChiedereDebitoRestituzione(rest[0]), "con un prestito aperto nella moneta restituita non si chiede");
    }

    @Test
    void ilDebitoSceltoRestaAncheConUnPrestitoNellaMonetaRestituita() {
        acquisto("2024-01-01 09:00", "BTC", "0.1", "3000");
        String[] usdc = prestito("2024-02-01 10:00", "USDC", "5000", "4600");
        String[] rest = restituzione("2024-03-01 10:00", "BTC", "0.1", "5250");
        Prestiti.ImpostaDebito(rest, "USDC", "5250");
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        uguale("1850", rest, "chiude il debito USDC");

        //Classificato dopo: un prestito in BTC che viene prima della restituzione. Il debito scelto resta (D-P1), solo un avviso
        String[] btc = prestito("2024-01-15 10:00", "BTC", "0.1", "2800");
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();

        //corrispettivo invariato 4.850, costo LIFO ora i BTC del prestito (2.800)
        uguale("2050", rest, "il debito USDC resta, il costo è quello dei BTC ricevuti in prestito");
        assertEquals(0, Prestiti.Registro().Residui.get(usdc[0]).signum(), "il prestito in USDC è chiuso");
        assertEquals(0, Prestiti.Registro().Residui.get(btc[0]).compareTo(new java.math.BigDecimal("0.1")), "il prestito in BTC resta aperto");
        Prestiti.Esito e = Prestiti.Abbinamento(rest[0]);
        assertTrue(e.ConDebito);
        assertEquals("BTC", e.AvvisoMoneta);
        assertTrue(Prestiti.Registro().Incoerenze.stream().anyMatch(x -> x.Id().equals(rest[0]) && x.Avviso()));
        assertTrue(Prestiti.Spiegazione(rest[0]).stream().anyMatch(x -> x.startsWith("Avviso: prima di questa restituzione c'è un prestito aperto in BTC")),
                Prestiti.Spiegazione(rest[0]).toString());
    }

    @Test
    void situazioneEPropostaPerLaFinestraDiChiusura() {
        String[] a = prestito("2024-01-10 10:00", "USDC", "500", "450");
        String[] b = prestito("2024-02-10 10:00", "USDC", "300", "270");
        String[] r1 = restituzione("2024-02-20 10:00", "USDC", "10", "9");
        Prestiti.ImpostaChiusura(r1, null, null, new BigDecimal("25"), null);
        String[] r2 = restituzione("2024-03-10 10:00", "USDC", "600", "570");
        //più avanti una restituzione sceglie 100 del prestito B: per r2 B ha 200 disponibili
        String[] r3 = restituzione("2024-04-10 10:00", "USDC", "100", "95");
        Prestiti.ImpostaChiusura(r3, null, null, BigDecimal.ZERO, java.util.List.of(new Prestiti.Scelta(b[0], new BigDecimal("100"))));

        Prestiti.Situazione s = Prestiti.SituazionePrima(r2[0]);
        assertEquals(2, s.Prestiti().size());
        assertEquals(0, s.Prestiti().get(1).Disponibile().compareTo(new BigDecimal("200")), "100 riservati da aprile");
        assertEquals(0, s.InteressiDi("USDC").compareTo(new BigDecimal("15")), "25 dichiarati a febbraio, 10 pagati");
        //600 = 15 di interessi aperti + 585 di capitale: 500 di A e 85 di B
        Prestiti.Proposta p = Prestiti.Proponi(s, "USDC", new BigDecimal("600"));
        assertEquals(0, p.Interessi().compareTo(new BigDecimal("15")));
        assertEquals(0, p.Capitale().get(a[0]).compareTo(new BigDecimal("500")));
        assertEquals(0, p.Capitale().get(b[0]).compareTo(new BigDecimal("85")));
        //1.000 restituiti: la proposta resta ai 15 aperti, la parte oltre i 700 disponibili non diventa interessi (difetto B)
        Prestiti.Proposta oltre = Prestiti.Proponi(s, "USDC", new BigDecimal("1000"));
        assertEquals(0, oltre.Interessi().compareTo(new BigDecimal("15")));
    }

    @Test
    void anteprimaDellaFinestraComeIlRegistro() {
        prestito("2024-01-10 10:00", "USDC", "1000", "900");
        String[] r1 = restituzione("2024-03-10 10:00", "USDC", "400", "380");
        java.util.Map<String, String> d = new java.util.LinkedHashMap<>();
        d.put(Prestiti.CHIAVE_INTERESSI_MATURATI, "30");
        Prestiti.Esito e = Prestiti.Simula(r1[0], d);
        assertEquals(0, e.Corrispettivo(new BigDecimal("380")).compareTo(new BigDecimal("361.50")));
        assertTrue(Derivati.Dati(r1).isEmpty(), "l'anteprima non scrive sulla riga");
    }

    @Test
    void senzaPrestitiApertiNonSiChiedeIlDebito() {
        acquisto("2024-01-01 10:00", "BTC", "0.1", "3000");
        String[] rest = restituzione("2024-03-01 10:00", "BTC", "0.1", "5200");
        assertFalse(Prestiti.ChiedereDebitoRestituzione(rest[0]));
        String[] vend = vendita("2024-03-02 10:00", "BTC", "0.01", "520");
        assertFalse(Prestiti.ChiedereDebitoRestituzione(vend[0]), "solo le restituzioni");
    }

    // ------------------------------------------------------------------ difetti del controllo del 05/12/2026

    @Test
    void unaSceltaSuccessivaRicalcolaLeRestituzioniPrecedentiAncheInIncrementale() {
        int Prima = Calcoli_PlusvalenzeNew.MOVIMENTI_PER_CHECKPOINT;
        //Un checkpoint a ogni movimento: senza l'impronta del prestito la ripartenza sarebbe dalla riga della scelta (difetto A)
        Calcoli_PlusvalenzeNew.MOVIMENTI_PER_CHECKPOINT = 1;
        try {
            String[] a = prestito("2024-01-10 10:00", "USDC", "500", "400");
            prestito("2024-02-10 10:00", "USDC", "300", "300");
            String[] r1 = restituzione("2024-03-10 10:00", "USDC", "100", "95");
            String[] r2 = restituzione("2024-04-10 10:00", "USDC", "450", "430");
            Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
            //Una seconda passata assesta le opzioni lette alla prima: da qui le passate sono incrementali
            Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
            //r1 dal più vecchio: 100 di A, 80 €
            assertEquals(0, new BigDecimal("80").compareTo(new BigDecimal(Prestiti.CorrispettivoFiscale(r1))));
            BigDecimal PlusPrima = plus(r1);

            //aprile sceglie 450 di A: a marzo di A restano 50 (40 €), gli altri 50 vengono da B (50 €)
            Prestiti.ImpostaChiusura(r2, null, null, BigDecimal.ZERO, java.util.List.of(new Prestiti.Scelta(a[0], new BigDecimal("450"))));
            Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
            assertFalse(Calcoli_PlusvalenzeNew.UltimaPassata_Completa, "deve essere una passata incrementale");
            assertEquals(0, new BigDecimal("90").compareTo(new BigDecimal(Prestiti.CorrispettivoFiscale(r1))));
            assertEquals(0, PlusPrima.add(BigDecimal.TEN).compareTo(plus(r1)), "la plusvalenza di marzo segue il corrispettivo nuovo");
            String Incrementale = r1[19];

            Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
            Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
            assertEquals(0, new BigDecimal(Incrementale).compareTo(plus(r1)), "la passata completa dà lo stesso");

            //togliendo la scelta marzo torna come prima, sempre in incrementale
            Prestiti.ImpostaChiusura(r2, null, null, BigDecimal.ZERO, null);
            Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
            assertFalse(Calcoli_PlusvalenzeNew.UltimaPassata_Completa);
            assertEquals(0, PlusPrima.compareTo(plus(r1)));
        } finally {
            Calcoli_PlusvalenzeNew.MOVIMENTI_PER_CHECKPOINT = Prima;
        }
    }

    @Test
    void senzaPrestitiApertiLaPropostaNonFaDiventareTuttoInteressi() {
        String[] r = restituzione("2024-03-10 10:00", "USDC", "400", "380");
        Prestiti.Situazione s = Prestiti.SituazionePrima(r[0]);
        Prestiti.Proposta p = Prestiti.Proponi(s, "USDC", new BigDecimal("400"));
        assertEquals(0, p.Interessi().signum(), "nessun interesse aperto, nessun interesse proposto (difetto B)");
        assertTrue(p.Capitale().isEmpty());
        Prestiti.ImpostaChiusura(r, null, null, p.Interessi(), null);
        assertTrue(Prestiti.SenzaPrestito(Principale.MappaCryptoWallet.values()).contains(r[0]), "senza prestito resta fra gli Errori");

        //il prestito classificato dopo, con data precedente, chiude la restituzione
        prestito("2024-01-10 10:00", "USDC", "1000", "900");
        Prestiti.Esito e = Prestiti.Costruisci(Principale.MappaCryptoWallet.values(), Prestiti.Gruppo(false)).Chiusure.get(r[0]);
        assertEquals(0, e.Chiusa.compareTo(new BigDecimal("400")));
        assertEquals(0, e.Corrispettivo(new BigDecimal("380")).compareTo(new BigDecimal("360")));
    }

    @Test
    void interessiDichiaratiSenzaNessunPrestitoVannoFraGliErrori() {
        String[] r = restituzione("2024-03-10 10:00", "USDC", "30", "28.50");
        Prestiti.ImpostaChiusura(r, null, null, new BigDecimal("30"), null);
        assertTrue(Prestiti.SenzaPrestito(Principale.MappaCryptoWallet.values()).contains(r[0]),
                "interessi senza un prestito di cui essere interessi");
        //con un prestito aperto gli stessi interessi non sono un errore
        prestito("2024-01-10 10:00", "USDC", "1000", "900");
        assertFalse(Prestiti.SenzaPrestito(Principale.MappaCryptoWallet.values()).contains(r[0]));
    }

    @Test
    void laFinestraVedeIlDisponibileELAnteprimaComeIlCalcoloVero() {
        String[] a = prestito("2024-01-10 10:00", "USDC", "500", "500");
        String[] b = prestito("2024-02-10 10:00", "USDC", "300", "240");
        restituzione("2024-03-10 10:00", "USDC", "100", "100");
        String[] x = restituzione("2024-03-20 10:00", "USDC", "100", "100");
        String[] r2 = restituzione("2024-04-10 10:00", "USDC", "450", "450");
        Prestiti.ImpostaChiusura(r2, null, null, BigDecimal.ZERO, java.util.List.of(new Prestiti.Scelta(a[0], new BigDecimal("450"))));

        //marzo: di A restano 50 liberi (450 riservati ad aprile), quindi il FIFO prende 50 di A e 50 di B (difetto C)
        Prestiti.Situazione s = Prestiti.SituazionePrima(x[0]);
        assertEquals(0, s.Prestiti().get(0).Disponibile().signum(), "A tutto riservato ad aprile");
        assertEquals(0, s.Prestiti().get(1).Disponibile().compareTo(new BigDecimal("250")), "B: 300 meno i 50 presi a marzo");

        java.util.Map<String, String> d = new java.util.LinkedHashMap<>();
        d.put(Prestiti.CHIAVE_INTERESSI_MATURATI, "0");
        Prestiti.Esito Anteprima = Prestiti.Simula(x[0], d);
        Prestiti.ImpostaChiusura(x, null, null, BigDecimal.ZERO, null);
        Prestiti.Esito Vero = Prestiti.Costruisci(Principale.MappaCryptoWallet.values(), Prestiti.Gruppo(false)).Chiusure.get(x[0]);
        assertEquals(0, Anteprima.Corrispettivo(new BigDecimal("100")).compareTo(Vero.Corrispettivo(new BigDecimal("100"))));
        assertEquals(b[0], Anteprima.Quote.get(0).IdPrestito(), "chiude B, non A");
        assertEquals(0, Anteprima.Corrispettivo(new BigDecimal("100")).compareTo(new BigDecimal("80")), "100 di B a 0,80");
    }

    private static String testo(java.util.List<Principale_Prestiti.RigaDettaglio> D) {
        StringBuilder sb = new StringBuilder();
        for (Principale_Prestiti.RigaDettaglio x : D)
            sb.append(x.Etichetta()).append(x.Etichetta().isEmpty() ? "" : ": ").append(x.Valore()).append(x.Nota().isEmpty() ? "" : " | " + x.Nota()).append('\n');
        return sb.toString();
    }

    @Test
    void ilDettaglioDellaChiusuraMostraIlLifoCheScaricaEDaDoveNasceLaPlusvalenza() {
        //Due prestiti sulla stessa moneta a prezzi diversi: la restituzione chiude il vecchio (1.000 per unita'), ma il LiFo scarica il nuovo (1.050)
        String[] a = prestito("2024-01-01 10:00", "SMOL", "5", "5000");
        String[] b = prestito("2024-01-02 10:00", "SMOL", "2.5", "2625");
        String[] r1 = restituzione("2024-02-01 10:00", "SMOL", "1", "1100");
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        uguale("-50", r1, "corrispettivo 1.000 del prestito A, costo 1.050 del lotto B");

        Principale_Prestiti.Quadro q = Principale_Prestiti.Calcola();
        Principale_Prestiti.RigaChiusura c = q.Chiusure().stream().filter(x -> x.Id().equals(r1[0])).findFirst().orElseThrow();
        assertEquals(0, new BigDecimal("-50").compareTo(c.Plusvalenza()));
        assertEquals(0, new BigDecimal("1050").compareTo(c.CostoCarico()));

        String dx = testo(Principale_Prestiti.DettaglioChiusura(q, c, r1).Destra());
        assertTrue(dx.contains("Cosa scarica il LiFo"), dx);
        assertTrue(dx.contains("1. Lotto: 1 SMOL = 1050.00 € | fondi del prestito del 2024-01-02 10:00, non fra quelli che la riga chiude"), dx);
        assertTrue(dx.contains("Costo di carico: 1050.00 €"), dx);
        assertTrue(dx.contains("Plusvalenza: -50.00 € | corrispettivo meno costo di carico"), dx);
        assertTrue(dx.contains("Il LiFo scarica i lotti più recenti"), dx);

        //Con un prestito solo il lotto e' quello chiuso: costo e corrispettivo coincidono e la spiegazione non compare
        Principale.MappaCryptoWallet.remove(b[0]);
        Principale.MappaCryptoWallet.remove(r1[0]);
        String[] r2 = restituzione("2024-02-02 10:00", "SMOL", "1", "1100");
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        Principale_Prestiti.Quadro q2 = Principale_Prestiti.Calcola();
        Principale_Prestiti.RigaChiusura c2 = q2.Chiusure().stream().filter(x -> x.Id().equals(r2[0])).findFirst().orElseThrow();
        String dx2 = testo(Principale_Prestiti.DettaglioChiusura(q2, c2, r2).Destra());
        assertTrue(dx2.contains("uno di quelli che la riga chiude"), dx2);
        assertTrue(dx2.contains("Plusvalenza: 0.00 €"), dx2);
        assertFalse(dx2.contains("Il LiFo scarica i lotti più recenti"), dx2);
    }
}
