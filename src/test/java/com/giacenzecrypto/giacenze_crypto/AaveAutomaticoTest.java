package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Classificazione automatica del giro AAVE v3 ({@link AaveAutomatico}): forme delle transazioni come le scrive l'importazione DeFi
 * (ricavate da uno storico vero, qui con dati inventati), solo v3, niente negli anni dichiarati, idempotenza, annullamento. In
 * fondo la quadratura sullo storico vero salvato in {@code nocommit/DatiTestChain/AAVE/}, saltata se manca.
 */
class AaveAutomaticoTest {

    @TempDir
    static Path tempDir;

    static final String W = "0xprova (ARB)";
    static final String DEBITO = "variableDebtArbUSDCn", NOME_DEBITO = "Aave Arbitrum Variable Debt USDCn";
    static final String ATOKEN = "aArbUSDCn", NOME_ATOKEN = "Aave Arbitrum USDCn";
    static final String AWETH = "aArbWETH", NOME_AWETH = "Aave Arbitrum WETH";
    private TreeMap<String, String[]> mappaOriginale;
    private java.util.function.Supplier<Set<String>> anniOriginali;
    private AaveAutomatico.Valutatore prezzoOriginale;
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
        anniOriginali = AaveAutomatico.AnniConDefinitiva;
        AaveAutomatico.AnniConDefinitiva = Set::of;
        prezzoOriginale = AaveAutomatico.Prezzo;
        //USDC a 0.90 euro, il resto senza prezzo (nessuna rete nei test)
        AaveAutomatico.Prezzo = (simbolo, indirizzo, rete, qta, istante) -> simbolo.equals("USDC") ? qta.multiply(new BigDecimal("0.90")) : null;
        n = 0;
    }

    @AfterEach
    void rimettiLaMappa() {
        Principale.MappaCryptoWallet = mappaOriginale;
        AaveAutomatico.AnniConDefinitiva = anniOriginali;
        AaveAutomatico.Prezzo = prezzoOriginale;
        Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
        Prestiti.Invalida();
    }

    /** Una riga come la scrive l'importazione DeFi. */
    private String[] riga(String data, String categoria, String metodo, String hash,
            String monetaU, String nomeU, String qtaU, String monetaE, String nomeE, String qtaE, String valore) {
        n++;
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = data.replaceAll("[^0-9]", "") + "00_" + W + "_" + String.format("%03d", n) + "_001_" + categoria;
        v[1] = data;
        v[3] = W;
        v[4] = "Wallet";
        v[5] = categoria.equals("DC") ? "DEPOSITO CRYPTO" : categoria.equals("PC") ? "PRELIEVO CRYPTO" : "SCAMBIO CRYPTO";
        v[7] = metodo;
        v[8] = monetaU;
        v[9] = monetaU.isEmpty() ? "" : "Crypto";
        v[10] = qtaU;
        v[11] = monetaE;
        v[12] = monetaE.isEmpty() ? "" : "Crypto";
        v[13] = qtaE;
        v[15] = valore;
        v[22] = "A";
        v[24] = hash;
        v[25] = nomeU;
        v[27] = nomeE;
        v[32] = "SI";
        v[34] = "ARB";
        Principale.MappaCryptoWallet.put(v[0], v);
        return v;
    }

    private String[] fondi(String data, String hash, String qta, String valore) {
        return riga(data, "DC", "borrow", hash, "", "", "", "USDC", "USD Coin", qta, valore);
    }

    private String[] conio(String data, String metodo, String hash, String qta) {
        return riga(data, "DC", metodo, hash, "", "", "", DEBITO, NOME_DEBITO, qta, "0.00");
    }

    private String[] burn(String data, String metodo, String hash, String qta) {
        return riga(data, "PC", metodo, hash, DEBITO, NOME_DEBITO, "-" + qta, "", "", "", "0.00");
    }

    private String[] pagamento(String data, String metodo, String hash, String moneta, String nome, String qta, String valore) {
        return riga(data, "PC", metodo, hash, moneta, nome, "-" + qta, "", "", "", valore);
    }

    private Principale_DepositiPrelievi.Esito esito() {
        return new Principale_DepositiPrelievi.Esito(Principale.MappaCryptoWallet);
    }

    private AaveAutomatico.Esito classificaTutto() {
        Principale_DepositiPrelievi.SistemaTokenDiDebitoAave(new ArrayList<>(Principale.MappaCryptoWallet.keySet()), Principale.MappaCryptoWallet);
        return AaveAutomatico.Classifica(new ArrayList<>(Principale.MappaCryptoWallet.keySet()), Principale.MappaCryptoWallet, esito());
    }

    /** La riga com'è ora nella mappa (la classificazione scrive copie). */
    private static String[] m(String[] v) {
        return Principale.MappaCryptoWallet.get(v[0]);
    }

    private static void uguale(String atteso, String trovato) {
        assertEquals(0, new BigDecimal(atteso).compareTo(new BigDecimal(trovato)), "atteso " + atteso + ", trovato " + trovato);
    }

    @Test
    void riconosceIToken() {
        assertTrue(AaveAutomatico.IsDebitoV3(DEBITO, NOME_DEBITO));
        assertTrue(AaveAutomatico.IsDebitoV3("variableDebtEthWETH", "Aave Ethereum Variable Debt WETH"));
        assertFalse(AaveAutomatico.IsDebitoV3("variableDebtUSDT", "Aave variable debt bearing USDT"), "v2");
        assertFalse(AaveAutomatico.IsDebitoV3("variableDebtmUSDT", "Aave Matic Market variable debt mUSDT"), "v2 su Polygon");
        assertTrue(AaveAutomatico.IsATokenV3(ATOKEN, NOME_ATOKEN));
        assertFalse(AaveAutomatico.IsATokenV3("aUSDC", "Aave interest bearing USDC"), "v2");
        assertFalse(AaveAutomatico.IsATokenV3(DEBITO, NOME_DEBITO));
        assertFalse(AaveAutomatico.IsATokenV3("ARB", "Arbitrum"));
    }

    @Test
    void borrowConInteressiCapitalizzatiERepayAlValoreDelPrestito() {
        String[] f = fondi("2025-01-10 10:00", "0xb1", "500", "460");
        String[] c = conio("2025-01-10 10:00", "borrow", "0xb1", "502.5");
        String[] p = pagamento("2025-03-10 10:00", "repay", "0xr1", "USDC", "USD Coin", "200", "190");
        String[] b = burn("2025-03-10 10:00", "repay", "0xr1", "198");

        AaveAutomatico.Esito e = classificaTutto();

        assertEquals(2, e.Transazioni);
        assertEquals(GUI_ClassificazioneMovimento.CAMPO18_PRESTITO, m(f)[18]);
        assertEquals(DEBITO, Derivati.Dati(m(f)).get(Prestiti.CHIAVE_PRESTITO_DEBITO));
        assertEquals("2.5", Derivati.Dati(m(c)).get(Prestiti.CHIAVE_DEBITO_INTERESSE));
        assertEquals("DCZ - MINT TOKEN DI DEBITO", m(c)[18]);
        assertEquals(GUI_ClassificazioneMovimento.CAMPO18_RESTITUZIONE_PRESTITO, m(p)[18]);
        assertEquals(DEBITO, Derivati.Dati(m(p)).get(Prestiti.CHIAVE_CHIUDE_DEBITO));
        assertEquals("198", Derivati.Dati(m(p)).get(Prestiti.CHIAVE_CHIUDE_QTA));
        assertEquals(c[0], m(f)[20]);
        assertEquals(f[0], m(c)[20]);
        assertEquals(p[0], m(b)[20]);

        //I primi 198 bruciati: 2.5 di interessi capitalizzati, poi 195.5 del prestito (valore 460 x 195.5/500 = 179.86).
        //Base = pagato (200 USDC, la moneta dei fondi): 4.5 al mercato, 190 x 4.5/200 = 4.275
        Prestiti.Esito ab = Prestiti.Costruisci(Principale.MappaCryptoWallet.values(), v -> "Wallet 01").Chiusure.get(p[0]);
        assertEquals(0, new BigDecimal("184.14").compareTo(ab.Corrispettivo(new BigDecimal("190"))));
    }

    @Test
    void laChiusuraPagaPrimaGliInteressiLettiDalBurn() {
        fondi("2025-01-10 10:00", "0xb1", "1000", "900");
        conio("2025-01-10 10:00", "borrow", "0xb1", "1000");
        String[] p = pagamento("2025-03-10 10:00", "repayWithATokens", "0xr1", ATOKEN, NOME_ATOKEN, "300", "285");
        String[] b = burn("2025-03-10 10:00", "repayWithATokens", "0xr1", "290");
        //come la scrive AaveInteressi all'importazione: balanceIncrease del Burn del token di debito
        Derivati.ImpostaDati(b, java.util.Map.of(AaveAutomatico.CHIAVE_INTERESSE_DEBITO, "10"));

        classificaTutto();

        java.util.Map<String, String> d = Derivati.Dati(m(p));
        assertEquals(Prestiti.IMPUTAZIONE_INTERESSI, d.get(Prestiti.CHIAVE_IMPUTAZIONE));
        assertEquals("10", d.get(Prestiti.CHIAVE_INTERESSE_CHIUSURA));
        //debito estinto 290 + 10: 10 di interessi al mercato (285 x 10/300 = 9.50), 290 del prestito (900 x 290/1000 = 261)
        Prestiti.Esito ab = Prestiti.Costruisci(Principale.MappaCryptoWallet.values(), v -> "Wallet 01").Chiusure.get(p[0]);
        assertEquals(0, new BigDecimal("300").compareTo(ab.Base));
        assertEquals(0, new BigDecimal("270.50").compareTo(ab.Corrispettivo(new BigDecimal("285"))));
    }

    @Test
    void repayConATokenELiquidazione() {
        fondi("2025-01-10 10:00", "0xb1", "1000", "900");
        conio("2025-01-10 10:00", "borrow", "0xb1", "1000");
        String[] pa = pagamento("2025-03-10 10:00", "repayWithATokens", "0xr1", ATOKEN, NOME_ATOKEN, "290", "260");
        burn("2025-03-10 10:00", "repayWithATokens", "0xr1", "300");
        String[] liq = pagamento("2025-04-10 10:00", "", "0xl1", AWETH, NOME_AWETH, "0.3", "800");
        burn("2025-04-10 10:00", "", "0xl1", "700");

        classificaTutto();

        assertEquals(GUI_ClassificazioneMovimento.CAMPO18_RESTITUZIONE_PRESTITO, m(pa)[18]);
        assertEquals(GUI_ClassificazioneMovimento.CAMPO18_LIQUIDAZIONE_PRESTITO, m(liq)[18]);
        Prestiti.Registro r = Prestiti.Costruisci(Principale.MappaCryptoWallet.values(), v -> "Wallet 01");
        //Con aToken la base è il bruciato: 300 del prestito, 900 x 300/1000
        assertEquals(0, new BigDecimal("270.00").compareTo(r.Chiusure.get(pa[0]).Corrispettivo(new BigDecimal("260"))));
        assertEquals(0, new BigDecimal("630.00").compareTo(r.Chiusure.get(liq[0]).Corrispettivo(new BigDecimal("800"))));
        assertEquals(0, BigDecimal.ZERO.compareTo(r.Aperto.get("Wallet 01|" + DEBITO)));
    }

    @Test
    void ilMotoreRealizzaAlValoreDelPrestito() {
        riga("2024-12-01 10:00", "AC", "", "0xa0", "EUR", "", "-200", "USDC", "USD Coin", "200", "200");
        fondi("2025-01-10 10:00", "0xb1", "500", "460");
        conio("2025-01-10 10:00", "borrow", "0xb1", "500");
        String[] p = pagamento("2025-03-10 10:00", "repay", "0xr1", "USDC", "USD Coin", "200", "190");
        burn("2025-03-10 10:00", "repay", "0xr1", "200");
        classificaTutto();

        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();

        //Corrispettivo 460 x 200/500 = 184. Gli USDC usciti hanno il costo del prestito (LIFO): 184
        uguale("184.00", Prestiti.CorrispettivoFiscale(m(p)));
    }

    @Test
    void v2AnniDichiaratiERigheGiaClassificateNonSiToccano() {
        String[] f2 = riga("2025-01-10 10:00", "DC", "borrow", "0xv2", "", "", "", "USDT", "Tether", "100", "90");
        riga("2025-01-10 10:00", "DC", "borrow", "0xv2", "", "", "", "variableDebtUSDT", "Aave variable debt bearing USDT", "100", "0");
        String[] fd = fondi("2023-05-10 10:00", "0xd1", "500", "460");
        conio("2023-05-10 10:00", "borrow", "0xd1", "500");
        String[] fm = fondi("2025-02-10 10:00", "0xm1", "500", "460");
        fm[18] = "DAI - Altro";
        conio("2025-02-10 10:00", "borrow", "0xm1", "500");
        //X Layer: l'importatore scrive già le reward degli interessi (carta OKX), una seconda le conterebbe due volte
        String[] xl = scambio("2025-03-10 10:00", "supply", "0xxl", "USDG", "Global Dollar", "100", "aXlrUSDG", "Aave XLayer USDG", "100.5", "90");
        xl[34] = Trans_XLayer.RETE;
        xl[Derivati.CAMPO_DATI] = AaveAutomatico.CHIAVE_INTERESSE_ATOKEN + "=0.5";
        AaveAutomatico.AnniConDefinitiva = () -> Set.of("2023");

        AaveAutomatico.Esito e = classificaTutto();
        assertEquals("100.5", xl[13], "X Layer resta com'è");
        assertEquals(0, AaveInteressi.Leggi(List.of(xl[0]), Principale.MappaCryptoWallet, 0, null));

        assertEquals("", f2[18], "AAVE v2 resta com'è");
        assertEquals("", fd[18], "anno con una definitiva");
        assertEquals(1, e.InAnniDichiarati);
        assertEquals("DAI - Altro", fm[18], "classificata a mano");
        assertEquals(0, e.Transazioni);
    }

    @Test
    void unaSecondaPassataNonCambiaNullaELAnnullamentoTornaIndietro() {
        String[] f = fondi("2025-01-10 10:00", "0xb1", "500", "460");
        String[] c = conio("2025-01-10 10:00", "borrow", "0xb1", "502.5");
        classificaTutto();
        Map<String, String> prima = new TreeMap<>();
        for (String[] v : Principale.MappaCryptoWallet.values()) prima.put(v[0], String.join(";", v));

        AaveAutomatico.Esito e = classificaTutto();
        assertEquals(0, e.Transazioni);
        for (String[] v : Principale.MappaCryptoWallet.values()) assertEquals(prima.get(v[0]), String.join(";", v));

        String[] fc = Principale.MappaCryptoWallet.get(f[0]);
        GUI_ClassificazioneMovimento.RiportaTransazioniASituazioneIniziale((fc[0] + "," + fc[20]).split(","), fc[0]);
        String[] f1 = Principale.MappaCryptoWallet.get(f[0]), c1 = Principale.MappaCryptoWallet.get(c[0]);
        assertEquals("", f1[18]);
        assertEquals("", f1[20]);
        assertEquals("", c1[20]);
        assertEquals("", Prestiti.DatiImpronta(f1));
        assertEquals("", Prestiti.DatiImpronta(c1));
        assertEquals("", f1[Derivati.CAMPO_DATI], "gli originali tornano senza dati");
        //E si riclassifica uguale
        classificaTutto();
        assertEquals(GUI_ClassificazioneMovimento.CAMPO18_PRESTITO, Principale.MappaCryptoWallet.get(f[0])[18]);
    }

    private String[] scambio(String data, String metodo, String hash, String monetaU, String nomeU, String qtaU,
            String monetaE, String nomeE, String qtaE, String valore) {
        return riga(data, "SC", metodo, hash, monetaU, nomeU, "-" + qtaU, monetaE, nomeE, qtaE, valore);
    }

    private static String serializza() {
        StringBuilder sb = new StringBuilder();
        for (String[] v : Principale.MappaCryptoWallet.values()) sb.append(String.join(";", v)).append('\n');
        return sb.toString();
    }

    /** Somma delle quantità per moneta: la classificazione sposta e divide righe ma non cambia nessun saldo. */
    private static Map<String, BigDecimal> saldi() {
        Map<String, BigDecimal> m = new TreeMap<>();
        for (String[] v : Principale.MappaCryptoWallet.values()) {
            if (!v[8].isEmpty() && !v[10].isEmpty()) m.merge(v[8], new BigDecimal(v[10]), BigDecimal::add);
            if (!v[11].isEmpty() && !v[13].isEmpty()) m.merge(v[11], new BigDecimal(v[13]), BigDecimal::add);
        }
        m.replaceAll((k, x) -> x.stripTrailingZeros());
        return m;
    }

    private static List<String[]> conCampo18(String campo18) {
        List<String[]> l = new ArrayList<>();
        for (String[] v : Principale.MappaCryptoWallet.values()) if (v[18].equals(campo18)) l.add(v);
        return l;
    }

    @Test
    void repayConInteressiMaggioriDelPagato() {
        fondi("2025-01-10 10:00", "0xb1", "1000", "900");
        conio("2025-01-10 10:00", "borrow", "0xb1", "1000");
        scambio("2025-06-10 10:00", "repayWithATokens", "0xr1", ATOKEN, NOME_ATOKEN, "98", DEBITO, NOME_DEBITO, "20", "88");
        Map<String, BigDecimal> prima = saldi();

        classificaTutto();

        assertEquals(prima, saldi());
        List<String[]> rest = conCampo18(GUI_ClassificazioneMovimento.CAMPO18_RESTITUZIONE_PRESTITO);
        assertEquals(1, rest.size());
        assertTrue(rest.get(0)[0].endsWith("_PC"));
        uguale("88", rest.get(0)[15]);
        assertEquals("0", Derivati.Dati(rest.get(0)).get(Prestiti.CHIAVE_CHIUDE_QTA));
        List<String[]> conii = conCampo18("DCZ - MINT TOKEN DI DEBITO");
        String[] interessi = conii.stream().filter(v -> v[1].startsWith("2025-06")).findFirst().orElseThrow();
        assertEquals("20", Derivati.Dati(interessi).get(Prestiti.CHIAVE_DEBITO_INTERESSE));
        Prestiti.Registro r = Prestiti.Costruisci(Principale.MappaCryptoWallet.values(), v -> "Wallet 01");
        assertTrue(Prestiti.SenzaPrestito(r).isEmpty(), "paga solo interessi: non è un errore");
        uguale("1020", r.Aperto.get("Wallet 01|" + DEBITO).toPlainString());
    }

    @Test
    void swapDebtAndataERitornoConResidui() {
        fondi("2025-01-10 10:00", "0xb1", "1000", "900");
        conio("2025-01-10 10:00", "borrow", "0xb1", "1000");
        scambio("2025-02-10 10:00", "swapDebt", "0xs1", DEBITO, NOME_DEBITO, "1000", "variableDebtArbWBTC",
                "Aave Arbitrum Variable Debt WBTC", "0.02", "0.00");
        //Ritorno fatto da un bot: l'importazione divide il burn di WBTC fra le tre entrate
        scambio("2025-03-10 10:00", "", "0xs2", "variableDebtArbWBTC", "Aave Arbitrum Variable Debt WBTC", "0.007",
                "WBTC", "Wrapped BTC", "0.000005", "0.30");
        scambio("2025-03-10 10:00", "", "0xs2", "variableDebtArbWBTC", "Aave Arbitrum Variable Debt WBTC", "0.007",
                "USDC", "USD Coin", "1", "0.90");
        scambio("2025-03-10 10:00", "", "0xs2", "variableDebtArbWBTC", "Aave Arbitrum Variable Debt WBTC", "0.006",
                DEBITO, NOME_DEBITO, "950", "0.00");
        String[] p = pagamento("2025-04-10 10:00", "repay", "0xr1", "USDC", "USD Coin", "950", "850");
        burn("2025-04-10 10:00", "repay", "0xr1", "950");
        Map<String, BigDecimal> prima = saldi();

        AaveAutomatico.Esito e = classificaTutto();

        assertEquals(4, e.Transazioni);
        assertEquals(prima, saldi());
        List<String[]> rinnovi = conCampo18(Prestiti.CAMPO18_RINNOVO);
        assertEquals(2, rinnovi.size());
        //Andata: 1000 USDC a 0.90 = 900. Ritorno: dal sottostante del debito nuovo, 950 USDC = 855
        assertEquals("900.00", Derivati.Dati(rinnovi.get(0)).get(Prestiti.CHIAVE_RINNOVO_VALORE));
        assertEquals("0.02", Derivati.Dati(rinnovi.get(1)).get(Prestiti.CHIAVE_CHIUDE_QTA));
        Prestiti.Registro r = Prestiti.Costruisci(Principale.MappaCryptoWallet.values(), v -> "Wallet 01");
        //Il prestito in USDC eredita i 900 del WBTC (che li aveva dal primo USDC) più i residui 0.30 + 0.90
        uguale("901.20", r.ValoriRinnovo.get(rinnovi.get(1)[0]).setScale(2, java.math.RoundingMode.HALF_UP).toPlainString());
        uguale("901.20", r.Chiusure.get(p[0]).Corrispettivo(new BigDecimal("850")).toPlainString());
        assertTrue(Prestiti.SenzaPrestito(r).isEmpty());
        assertEquals(0, BigDecimal.ZERO.compareTo(r.Aperto.get("Wallet 01|" + DEBITO)));
        for (String[] v : Principale.MappaCryptoWallet.values()) assertFalse(v[0].endsWith("_SC"), "nessuno scambio di token di debito");
    }

    @Test
    void rimborsoColCollateraleFattoDaUnBot() {
        fondi("2025-01-10 10:00", "0xb1", "1000", "900");
        conio("2025-01-10 10:00", "borrow", "0xb1", "1000");
        String[] sc = scambio("2025-05-10 10:00", "", "0xc1", "aArbWBTC", "Aave Arbitrum WBTC", "0.005", "WBTC", "Wrapped BTC",
                "0.00004", "2.00");
        burn("2025-05-10 10:00", "", "0xc1", "250");
        Map<String, BigDecimal> prima = saldi();

        classificaTutto();

        assertEquals(prima, saldi());
        String[] pag = conCampo18(GUI_ClassificazioneMovimento.CAMPO18_RESTITUZIONE_PRESTITO).get(0);
        assertEquals("-0.00496", pag[10]);
        //Senza prezzo dell'aToken: dal residuo, 2.00 x 0.00496/0.00004
        uguale("248.00", pag[15]);
        assertEquals("-0.00004", m(sc)[10]);
        assertEquals("250", Derivati.Dati(pag).get(Prestiti.CHIAVE_CHIUDE_QTA));
    }

    /** I fondi di un borrow classificati a mano (come prima della 1.0.67): il conio resta com'è. */
    private String[] fondiAMano(String data, String hash, String qta, String valore) {
        String[] f = fondi(data, hash, qta, valore);
        f[5] = "PRESTITO";
        f[18] = GUI_ClassificazioneMovimento.CAMPO18_PRESTITO;
        return f;
    }

    @Test
    void repayConATokenELiquidazioneAutomaticiChiudonoUnPrestitoClassificatoAMano() {
        String[] f = fondiAMano("2025-01-10 10:00", "0xb1", "1000", "900");
        conio("2025-01-10 10:00", "borrow", "0xb1", "1000");
        String[] pa = pagamento("2025-03-10 10:00", "repayWithATokens", "0xr1", ATOKEN, NOME_ATOKEN, "290", "260");
        burn("2025-03-10 10:00", "repayWithATokens", "0xr1", "300");
        String[] liq = pagamento("2025-04-10 10:00", "", "0xl1", AWETH, NOME_AWETH, "0.3", "800");
        burn("2025-04-10 10:00", "", "0xl1", "700");

        classificaTutto();

        assertEquals("", Derivati.Dati(m(f)).getOrDefault(Prestiti.CHIAVE_PRESTITO_DEBITO, ""), "i fondi restano classificati a mano");
        assertEquals(GUI_ClassificazioneMovimento.CAMPO18_RESTITUZIONE_PRESTITO, m(pa)[18]);
        assertEquals(GUI_ClassificazioneMovimento.CAMPO18_LIQUIDAZIONE_PRESTITO, m(liq)[18]);
        Prestiti.Registro r = Prestiti.Costruisci(Principale.MappaCryptoWallet.values(), v -> "Wallet 01");
        //Gli stessi numeri del prestito automatico: 900 x 300/1000 e 900 x 700/1000
        uguale("270.00", r.Chiusure.get(pa[0]).Corrispettivo(new BigDecimal("260")).toPlainString());
        uguale("630.00", r.Chiusure.get(liq[0]).Corrispettivo(new BigDecimal("800")).toPlainString());
        assertTrue(Prestiti.SenzaPrestito(r).isEmpty());
        uguale("0", r.Aperto.get("Wallet 01|USDC").toPlainString());
        assertNull(r.Aperto.get("Wallet 01|" + DEBITO), "il token di debito usa la pila della moneta");
    }

    @Test
    void swapDebtAutomaticoDaUnPrestitoClassificatoAMano() {
        fondiAMano("2025-01-10 10:00", "0xb1", "1000", "900");
        conio("2025-01-10 10:00", "borrow", "0xb1", "1000");
        scambio("2025-02-10 10:00", "swapDebt", "0xs1", DEBITO, NOME_DEBITO, "1000", "variableDebtArbWBTC",
                "Aave Arbitrum Variable Debt WBTC", "0.02", "0.00");

        AaveAutomatico.Esito e = classificaTutto();

        assertEquals(1, e.Transazioni, "il valore di mercato del debito chiuso viene dal sottostante del prestito a mano");
        String[] rin = conCampo18(Prestiti.CAMPO18_RINNOVO).get(0);
        assertEquals("900.00", Derivati.Dati(rin).get(Prestiti.CHIAVE_RINNOVO_VALORE));
        Prestiti.Registro r = Prestiti.Costruisci(Principale.MappaCryptoWallet.values(), v -> "Wallet 01");
        //Il prestito nuovo eredita i 900 del prestito a mano, che si chiude
        uguale("900", r.ValoriRinnovo.get(rin[0]).toPlainString());
        uguale("0", r.Aperto.get("Wallet 01|USDC").toPlainString());
        uguale("0.02", r.Aperto.get("Wallet 01|variableDebtArbWBTC").toPlainString());
    }

    @Test
    void interessiDegliATokenDaSupplyEWithdrawEDagliEventi() {
        String[] su = scambio("2025-01-10 10:00", "supply", "0xp1", "USDC", "USD Coin", "2000", ATOKEN, NOME_ATOKEN, "2000.1", "1800");
        String[] wi = scambio("2025-02-10 10:00", "withdraw", "0xw1", ATOKEN, NOME_ATOKEN, "1124.99", "USDC", "USD Coin", "1125", "1000");
        //Scambio di collaterale fatto da altri: l'interesse c'è solo negli eventi (letti all'importazione)
        String[] cs = scambio("2025-03-10 10:00", "", "0xx1", ATOKEN, NOME_ATOKEN, "480", AWETH, NOME_AWETH, "0.2", "420");
        cs[Derivati.CAMPO_DATI] = AaveAutomatico.CHIAVE_INTERESSE_ATOKEN + "=20";
        Map<String, BigDecimal> prima = saldi();

        AaveAutomatico.Esito e = classificaTutto();

        assertEquals(3, e.Transazioni);
        assertEquals(prima, saldi());
        assertEquals("2000", m(su)[13]);
        assertEquals("-1125", m(wi)[10]);
        assertEquals("-500", m(cs)[10]);
        List<String[]> rw = conCampo18(AaveAutomatico.CAMPO18_REWARD);
        assertEquals(3, rw.size());
        assertEquals("0.1", rw.get(0)[13]);
        uguale("0.09", rw.get(0)[15]);
        assertEquals("0.01", rw.get(1)[13]);
        assertEquals("20", rw.get(2)[13]);
        //Valore dallo scambio: 420 per 500 aToken
        uguale("16.80", rw.get(2)[15]);
        //La reward viene prima della riga dell'aToken
        assertTrue(String.CASE_INSENSITIVE_ORDER.compare(rw.get(1)[0], wi[0]) < 0);
        assertFalse(m(cs)[Derivati.CAMPO_DATI].contains(AaveAutomatico.CHIAVE_INTERESSE_ATOKEN));
    }

    @Test
    void lAnnullamentoRimetteLeRigheOriginali() {
        fondi("2025-01-10 10:00", "0xb1", "1000", "900");
        conio("2025-01-10 10:00", "borrow", "0xb1", "1000");
        String[] sc = scambio("2025-05-10 10:00", "", "0xc1", "aArbWBTC", "Aave Arbitrum WBTC", "0.005", "WBTC", "Wrapped BTC",
                "0.00004", "2.00");
        burn("2025-05-10 10:00", "", "0xc1", "250");
        Principale_DepositiPrelievi.SistemaTokenDiDebitoAave(new ArrayList<>(Principale.MappaCryptoWallet.keySet()), Principale.MappaCryptoWallet);
        String prima = serializza();
        AaveAutomatico.Classifica(new ArrayList<>(Principale.MappaCryptoWallet.keySet()), Principale.MappaCryptoWallet, esito());
        assertNotEquals(prima, serializza());

        for (String[] v : new ArrayList<>(Principale.MappaCryptoWallet.values())) {
            //Solo le righe ancora in mappa (dopo un ripristino le copie classificate non ci sono più)
            if (Principale.MappaCryptoWallet.get(v[0]) != v || v[20].isEmpty()) continue;
            GUI_ClassificazioneMovimento.RiportaTransazioniASituazioneIniziale((v[0] + "," + v[20]).split(","), v[0]);
        }
        String dopo = serializza();
        if (!prima.equals(dopo)) {
            String[] a = prima.split("\n"), b = dopo.split("\n");
            for (int i = 0; i < Math.max(a.length, b.length); i++) {
                String x = i < a.length ? a[i] : "-", y = i < b.length ? b[i] : "-";
                if (!x.equals(y)) System.out.println("DIFF prima " + x + "\nDIFF dopo  " + y);
            }
        }
        assertEquals(prima, dopo);
        assertNotNull(Principale.MappaCryptoWallet.get(sc[0]));
    }

    /** Righe di prova di più forme: borrow, rimborso col collaterale (divisione), supply con reward, swapDebt (fusione). */
    private void variForme() {
        fondi("2025-01-10 10:00", "0xb1", "1000", "900");
        conio("2025-01-10 10:00", "borrow", "0xb1", "1000");
        scambio("2025-05-10 10:00", "", "0xc1", "aArbWBTC", "Aave Arbitrum WBTC", "0.005", "WBTC", "Wrapped BTC", "0.00004", "2.00");
        burn("2025-05-10 10:00", "", "0xc1", "250");
        scambio("2025-06-10 10:00", "supply", "0xp1", "USDC", "USD Coin", "2000", ATOKEN, NOME_ATOKEN, "2000.1", "1800");
        scambio("2025-07-10 10:00", "swapDebt", "0xs1", DEBITO, NOME_DEBITO, "750", "variableDebtArbWBTC",
                "Aave Arbitrum Variable Debt WBTC", "0.02", "0.00");
    }

    @Test
    void cancellareTutteLeRigheDelleTransazioniLeToglieDavvero() {
        variForme();
        riga("2025-08-10 10:00", "DC", "", "0xaltro", "", "", "", "ETH", "Ether", "1", "3000");
        classificaTutto();
        List<String> id = new ArrayList<>();
        for (String[] v : Principale.MappaCryptoWallet.values()) if (!v[24].equals("0xaltro")) id.add(v[0]);

        int rimossi = Funzioni.RimuoviMovimenti(id);

        assertEquals(id.size(), rimossi);
        assertEquals(1, Principale.MappaCryptoWallet.size(), "resta solo il movimento non cancellato");
    }

    @Test
    void cancellareUnaRigaSolaAnnullaLaTransazioneSenzaCancellareGliOriginali() {
        String[] su = scambio("2025-06-10 10:00", "supply", "0xp1", "USDC", "USD Coin", "2000", ATOKEN, NOME_ATOKEN, "2000.1", "1800");
        classificaTutto();
        String[] rw = conCampo18(AaveAutomatico.CAMPO18_REWARD).get(0);
        assertTrue(AaveAutomatico.RigaNuova(rw, Principale.MappaCryptoWallet));
        assertFalse(AaveAutomatico.RigaNuova(m(su), Principale.MappaCryptoWallet));

        Funzioni.RimuoviMovimenti(List.of(rw[0]));

        assertEquals(1, Principale.MappaCryptoWallet.size());
        assertEquals("2000.1", m(su)[13], "lo scambio torna com'era all'importazione");
        assertEquals("", m(su)[20]);
    }

    @Test
    void decodificaGliEventiDiInteresseDellaRicevuta() {
        String utente = "0x00000000000000000000000000000000000000aa";
        String token = "0x00000000000000000000000000000000000000bb";
        String json = "{\"logs\":["
                + evento(token, AaveInteressi.TOPIC_MINT, "0x01", utente, 5000, 45000)
                + "," + evento(token, AaveInteressi.TOPIC_BURN, utente, "0x02", 9000, 1000)
                + "," + evento(token, AaveInteressi.TOPIC_MINT, "0x01", "0x03", 1, 777)
                + "," + evento("0x00000000000000000000000000000000000000cc", AaveInteressi.TOPIC_MINT, "0x01", utente, 1, 555)
                + "]}";
        com.google.gson.JsonObject ric = com.google.gson.JsonParser.parseString(json).getAsJsonObject();
        assertEquals(java.math.BigInteger.valueOf(46000), AaveInteressi.Interesse(ric, token, utente));

        AaveInteressi.Fonte originale = AaveInteressi.Nodi;
        try {
            AaveInteressi.Nodi = new AaveInteressi.Fonte() {
                public com.google.gson.JsonObject Ricevuta(String rete, String hash) { return ric; }
                public int Decimali(String rete, String indirizzo) { return 6; }
            };
            String[] v = scambio("2025-03-10 10:00", "", "0xx1", ATOKEN, NOME_ATOKEN, "480", AWETH, NOME_AWETH, "0.2", "420");
            v[3] = utente + " (ARB)";
            v[26] = token;
            assertEquals(1, AaveInteressi.Leggi(List.of(v[0]), Principale.MappaCryptoWallet, 0, null));
            assertEquals("0.046", Derivati.Dati(v).get(AaveAutomatico.CHIAVE_INTERESSE_ATOKEN));
            assertEquals(0, AaveInteressi.Leggi(List.of(v[0]), Principale.MappaCryptoWallet, 0, null), "già letto");
        } finally {
            AaveInteressi.Nodi = originale;
        }
    }

    private static String evento(String token, String topic0, String t1, String t2, long valore, long interesse) {
        String p1 = "0x" + "0".repeat(24) + t1.replace("0x", "").toLowerCase();
        p1 = "0x" + p1.substring(2).replaceAll("^0+", "");
        String a = "0x" + String.format("%64s", t1.replace("0x", "")).replace(' ', '0');
        String b = "0x" + String.format("%64s", t2.replace("0x", "")).replace(' ', '0');
        String data = "0x" + String.format("%064x", valore) + String.format("%064x", interesse) + String.format("%064x", 1);
        return "{\"address\":\"" + token + "\",\"topics\":[\"" + topic0 + "\",\"" + a + "\",\"" + b + "\"],\"data\":\"" + data + "\"}";
    }

    // ---------------------------------------------------------------- storico vero (cartella ignorata, saltato se manca)

    static final Path STORICO = Path.of("nocommit/DatiTestChain/AAVE/movimenti.db");
    /** Lo stesso storico con gli interessi degli aToken già letti dagli eventi sul nodo ({@link AaveInteressi}). */
    static final Path STORICO_EVENTI = Path.of("nocommit/DatiTestChain/AAVE/movimenti_eventi.db");

    @Test
    void storicoVero() throws Exception {
        quadraturaStorico(STORICO);
    }

    @Test
    void storicoVeroConGliInteressiDagliEventi() throws Exception {
        int reward = quadraturaStorico(STORICO_EVENTI);
        assertTrue(reward > 50, "una reward per ogni operazione con interessi");
    }

    private int quadraturaStorico(Path file) throws Exception {
        Assumptions.assumeTrue(Files.exists(file), "storico AAVE assente");
        for (String l : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            String[] v = Importazioni.DeserializzaRiga(l);
            Principale.MappaCryptoWallet.put(v[0], v);
        }
        Map<String, BigDecimal> prima = saldi();
        //LIFO mancante sugli aToken prima della classificazione: solo arrotondamenti di AAVE (1 unità minima)
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        int mancantiPrima = LifoMancanteATokens();
        AaveAutomatico.Esito e = classificaTutto();
        assertEquals(prima, saldi(), "nessun saldo cambia");

        Map<String, List<String[]>> tx = new TreeMap<>();
        for (String[] v : Principale.MappaCryptoWallet.values()) {
            String k = AaveAutomatico.ChiaveTransazione(v);
            if (k != null) tx.computeIfAbsent(k, c -> new ArrayList<>()).add(v);
        }
        int restano = 0;
        for (List<String[]> t : tx.values()) {
            boolean conDebito = false, aperta = false;
            for (String[] v : t) {
                if (AaveAutomatico.Debito(v, true) || AaveAutomatico.Debito(v, false)) conDebito = true;
                if ((v[0].endsWith("_DC") || v[0].endsWith("_PC")) && v[18].isBlank()) aperta = true;
                if ((AaveAutomatico.Debito(v, true) || AaveAutomatico.Debito(v, false)) && v[0].endsWith("_SC")) aperta = true;
            }
            if (conDebito && aperta) {
                restano++;
                System.out.println("Da classificare: " + t.get(0)[1] + " " + t.get(0)[7]);
            }
        }
        Prestiti.Registro r = Prestiti.Costruisci(Principale.MappaCryptoWallet.values(), v -> "Wallet 01");
        BigDecimal debito = BigDecimal.ZERO;
        for (Map.Entry<String, BigDecimal> x : saldi().entrySet()) if (x.getKey().startsWith("variableDebt")) debito = debito.add(x.getValue());
        BigDecimal pile = BigDecimal.ZERO;
        for (Map.Entry<String, BigDecimal> x : r.Aperto.entrySet()) if (x.getKey().contains("variableDebt")) pile = pile.add(x.getValue());
        System.out.println("AAVE storico vero: transazioni classificate " + e.Transazioni + ", debito dalle righe " + debito
                + ", pile del registro " + pile + ", reward " + conCampo18(AaveAutomatico.CAMPO18_REWARD).size()
                + ", senza prestito " + Prestiti.SenzaPrestito(r));
        assertEquals(0, restano, "transazioni col debito ancora da classificare");
        assertEquals(0, debito.compareTo(pile), "la pila del registro è il saldo del token di debito");
        assertTrue(Prestiti.SenzaPrestito(r).isEmpty());
        for (String[] v : Principale.MappaCryptoWallet.values()) {
            if (AaveAutomatico.Debito(v, false) && !v[15].isBlank()) uguale("0", v[15]);
        }
        //Il motore gira su tutto senza errori, e la classificazione non aggiunge LIFO mancante sugli aToken
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        assertTrue(LifoMancanteATokens() <= mancantiPrima, "LIFO mancante sugli aToken: prima " + mancantiPrima + ", dopo " + LifoMancanteATokens());
        return conCampo18(AaveAutomatico.CAMPO18_REWARD).size();
    }

    private static int LifoMancanteATokens() {
        int n = 0;
        for (String[] v : Principale.MappaCryptoWallet.values()) {
            if (AaveAutomatico.AToken(v, true) && v.length > 38 && v[38] != null && v[38].contains("A")) n++;
        }
        return n;
    }
}
