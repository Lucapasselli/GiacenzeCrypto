package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static com.giacenzecrypto.giacenze_crypto.DeduzioneCommissioni.FINO_2022;
import static com.giacenzecrypto.giacenze_crypto.DeduzioneCommissioni.MAI;
import static com.giacenzecrypto.giacenze_crypto.DeduzioneCommissioni.PAGATE_FINO_2022;
import static com.giacenzecrypto.giacenze_crypto.DeduzioneCommissioni.SCAMBI;
import static com.giacenzecrypto.giacenze_crypto.DeduzioneCommissioni.SEMPRE;
import static com.giacenzecrypto.giacenze_crypto.Principale.MappaCryptoWallet;
import static org.junit.jupiter.api.Assertions.*;

/** Deduzione delle commissioni dalla plusvalenza ({@link DeduzioneCommissioni}), su movimenti inventati. */
class DeduzioneCommissioniTest {

    /** Un wallet DeFi inventato: le sue commissioni sono gas. */
    private static final String DEFI = "0x00000000000000000000000000000000000000aa (ETH)";

    @TempDir
    static Path tempDir;
    private static int progressivo;

    @BeforeAll
    static void apre() {
        VarStatiche.setWorkingDirectory(tempDir + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
        VarCondivise.CompilaMappaChain();
    }

    @AfterAll
    static void chiude() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @BeforeEach
    void prepara() {
        MappaCryptoWallet.clear();
        Principale.Mappa_EMoney.clear();
        DatabaseH2.Mappa_Wallet_Gruppo.clear();
        for (String o : List.of("PlusXWallet", "Plusvalenze_NoPlusvalenzeCommissioni", "Plusvalenze_ScambiSempreRilevanti")) DatabaseH2.Pers_Opzioni_Scrivi(o, "NO");
        DatabaseH2.Pers_Opzioni_Scrivi("Plusvalenze_Pre2023ScambiRilevanti", "SI");
        trasferimenti(false);
        scegli(MAI);
        Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
        progressivo = 0;
    }

    @AfterEach
    void pulisce() {
        MappaCryptoWallet.clear();
        trasferimenti(false);
        scegli(MAI);
        Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
    }

    private static void trasferimenti(boolean si) {
        DatabaseH2.Pers_Opzioni_Scrivi(DeduzioneCommissioni.OPZIONE_TRASFERIMENTI, si ? "SI" : "NO");
    }

    /**
     * Sposta {@code qta} di {@code moneta} dal wallet Uno al wallet Due, dove ne arriva {@code meno} di meno: la differenza è la commissione, ricavata come fa la classificazione.
     * @return prelievo, deposito e commissione ({@code null} se arriva tutto)
     */
    private static String[][] sposta(String giorno, String moneta, String qta, String meno, String euro) {
        BigDecimal fee = new BigDecimal(meno), arriva = new BigDecimal(qta).subtract(fee);
        String[] p = riga(giorno + " 10:00", "PC", moneta, arriva.negate().toPlainString(), "", "", "1.00", "");
        String[] c = fee.signum() == 0 ? null : riga(giorno + " 10:00", "CM", moneta, fee.negate().toPlainString(), "", "", euro, "");
        String[] d = riga("Due", giorno + " 10:05", "DC", "", "", moneta, arriva.toPlainString(), "1.00", "");
        p[18] = "PTW - Trasferimento tra Wallet di proprietà (no plusvalenza)";
        d[18] = "DTW - Trasferimento tra Wallet di proprietà (no plusvalenza)";
        p[20] = d[0] + (c == null ? "" : "," + c[0]);
        d[20] = p[0] + (c == null ? "" : "," + c[0]);
        if (c != null) {
            c[20] = p[0] + "," + d[0];
            c[22] = "AU";
        }
        return new String[][] {p, d, c};
    }

    private static void gruppiSeparati(boolean si) {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Uno", "Wallet 01");
        DatabaseH2.Pers_GruppoWallet_Scrivi("Due", "Wallet 02");
        DatabaseH2.Pers_Opzioni_Scrivi("PlusXWallet", si ? "SI" : "NO");
    }

    private static void scegli(String s) {
        DatabaseH2.Pers_Opzioni_Scrivi(DeduzioneCommissioni.OPZIONE, s);
    }

    private static String tipo(String moneta) {
        return moneta.isEmpty() ? "" : moneta.equals("EUR") ? "FIAT" : "Crypto";
    }

    private static String[] riga(String wallet, String data, String cat, String esce, String qtaE, String entra, String qtaI, String euro, String chiave) {
        String[] m = new String[Importazioni.ColonneTabella];
        Arrays.fill(m, "");
        m[0] = data.replaceAll("[-: ]", "") + "00_" + String.format("%03d", ++progressivo) + "_1_1_" + cat;
        m[1] = data;
        m[3] = wallet;
        m[5] = cat.equals("CM") ? "COMMISSIONI" : cat;
        m[8] = esce;
        m[9] = tipo(esce);
        m[10] = qtaE;
        m[11] = entra;
        m[12] = tipo(entra);
        m[13] = qtaI;
        m[15] = euro;
        m[22] = "A";
        m[32] = "SI";
        m[CommissioniCollegate.CAMPO] = chiave;
        MappaCryptoWallet.put(m[0], m);
        return m;
    }

    private static String[] riga(String data, String cat, String esce, String qtaE, String entra, String qtaI, String euro, String chiave) {
        return riga("Uno", data, cat, esce, qtaE, entra, qtaI, euro, chiave);
    }

    private static void uguale(String atteso, String[] v) {
        assertEquals(0, new BigDecimal(atteso).compareTo(new BigDecimal(v[19])), v[0] + ": attesa " + atteso + ", calcolata " + v[19]);
    }

    private static void calcola(String scelta) {
        scegli(scelta);
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
    }

    /** I numeri dell'esempio dei titoli: 1.500 - 1.010 - 15 = 475, tutto nella vendita. */
    @Test
    void acquistoEVenditaInEuro() {
        String[] acquisto = riga("2021-02-01 10:00", "AC", "EUR", "-1000", "ETH", "1", "1000.00", "a");
        riga("2021-02-01 10:00", "CM", "EUR", "-10", "", "", "10.00", "a");
        String[] vendita = riga("2022-02-01 10:00", "VC", "ETH", "-1", "EUR", "1500", "1500.00", "v");
        String[] fee = riga("2022-02-01 10:00", "CM", "EUR", "-15", "", "", "15.00", "v");
        calcola(MAI);
        uguale("500", vendita);
        calcola(FINO_2022);
        uguale("475", vendita);
        uguale("0", acquisto);
        uguale("0", fee);
        //i costi scritti sulle righe restano quelli di sempre
        assertEquals("1000.00", acquisto[17]);
        assertEquals("1000.00", vendita[16]);
        assertEquals(0, new BigDecimal("1025").compareTo(new BigDecimal(DeduzioneCommissioni.CostoFiscale(vendita))));
        calcola(SEMPRE);
        uguale("475", vendita);
        calcola(MAI);
        uguale("500", vendita);
        assertEquals("1000.00", DeduzioneCommissioni.CostoFiscale(vendita));
    }

    /**
     * Uno scambio del 2021 fra A (costo 1.000) e B (vale 1.500) con 15 euro di commissione, poi B venduta a 2.000.
     * @return lo scambio, la commissione e la vendita
     */
    private static String[][] scambio(String wallet, String monetaFee, String anno) {
        riga(wallet, "2021-01-01 10:00", "AC", "EUR", "-1000", "AAA", "1", "1000.00", "");
        //la commissione esce da una moneta comprata allo stesso prezzo: da sola non dà plusvalenza
        riga(wallet, "2021-01-02 10:00", "AC", "EUR", "-15", "CCC", "1", "15.00", "");
        if (monetaFee.equals("AAA")) riga(wallet, "2020-01-01 10:00", "AC", "EUR", "-15", "AAA", "0.015", "15.00", "");
        String[] s = riga(wallet, "2021-02-01 10:00", "SC", "AAA", "-1", "BBB", monetaFee.equals("BBB") ? "1.01" : "1", monetaFee.equals("BBB") ? "1515.00" : "1500.00", "s");
        String[] f = riga(wallet, "2021-02-01 10:01", "CM", monetaFee, monetaFee.equals("AAA") ? "-0.015" : monetaFee.equals("BBB") ? "-0.01" : "-1", "", "", "15.00", "s");
        return new String[][] {s, f, riga(wallet, anno + "-02-01 10:00", "VC", "BBB", "-1", "EUR", "2000", "2000.00", "")};
    }

    @Test
    void scambioConLaCommissioneNellaMonetaRicevutaOInUnaTerza() {
        for (String moneta : List.of("BBB", "CCC")) {
            for (String anno : List.of("2022", "2024")) {
                prepara();
                String[][] r = scambio("Uno", moneta, anno);
                calcola(FINO_2022);
                uguale(moneta.equals("BBB") ? "500" : "485", r[0]);
                uguale("0", r[1]);
                uguale("500", r[2]);
            }
        }
    }

    @Test
    void scambioConLaCommissioneDellExchangeNellaMonetaCeduta() {
        String[][] r = scambio("Uno", "AAA", "2022");
        calcola(FINO_2022);
        uguale("500", r[0]);
        uguale("485", r[2]);

        //venduta dal 2023 la commissione non conta più, e il costo di B è quello di sempre
        prepara();
        r = scambio("Uno", "AAA", "2024");
        calcola(FINO_2022);
        uguale("500", r[0]);
        uguale("500", r[2]);
        calcola(PAGATE_FINO_2022);
        uguale("500", r[0]);
        uguale("485", r[2]);
        calcola(SEMPRE);
        uguale("485", r[2]);
    }

    /** Comprata nel 2022 e venduta nel 2023: nessuna fonte dice se la commissione dell'acquisto conta ancora, le due letture sono due scelte. */
    @Test
    void compratoFinoAl2022EVendutoDopo() {
        riga("2022-02-01 10:00", "AC", "EUR", "-1000", "AAA", "1", "1000.00", "a");
        riga("2022-02-01 10:00", "CM", "EUR", "-10", "", "", "10.00", "a");
        //uno scambio che non realizza porta la commissione con sé anche dal 2023, la sua no
        riga("2023-01-01 10:00", "SC", "AAA", "-1", "BBB", "2", "1200.00", "s");
        riga("2023-01-01 10:00", "CM", "EUR", "-7", "", "", "7.00", "s");
        String[] vendita = riga("2023-02-01 10:00", "VC", "BBB", "-2", "EUR", "1500", "1500.00", "v");
        riga("2023-02-01 10:00", "CM", "EUR", "-15", "", "", "15.00", "v");
        calcola(FINO_2022);
        uguale("500", vendita);
        assertNull(DeduzioneCommissioni.DescrizioneNellAnno("2023"));
        calcola(PAGATE_FINO_2022);
        uguale("490", vendita);
        assertEquals("quelle pagate fino al 2022, anche nelle vendite successive", DeduzioneCommissioni.DescrizioneNellAnno("2023"));
        calcola(SEMPRE);
        uguale("468", vendita);
        calcola(MAI);
        uguale("500", vendita);
    }

    @Test
    void ilGasVaSempreNellaVendita() {
        String[][] r = scambio(DEFI, "AAA", "2022");
        calcola(FINO_2022);
        uguale("485", r[0]);
        uguale("500", r[2]);
    }

    /** Senza scambi rilevanti le commissioni seguono il costo, anche quella dell'acquisto di prima, e si dividono con la quantità venduta. */
    @Test
    void scambioCheNonRealizzaEVenditaInParte() {
        DatabaseH2.Pers_Opzioni_Scrivi("Plusvalenze_Pre2023ScambiRilevanti", "NO");
        riga("2021-02-01 10:00", "AC", "EUR", "-1000", "AAA", "1", "1000.00", "a");
        riga("2021-02-01 10:00", "CM", "EUR", "-10", "", "", "10.00", "a");
        String[] s = riga("2021-03-01 10:00", "SC", "AAA", "-1", "BBB", "4", "1500.00", "s");
        riga("2021-03-01 10:00", "CM", "EUR", "-30", "", "", "30.00", "s");
        String[] v1 = riga("2022-02-01 10:00", "VC", "BBB", "-1", "EUR", "500", "500.00", ""), v2 = riga("2022-03-01 10:00", "VC", "BBB", "-3", "EUR", "1500", "1500.00", "");
        calcola(FINO_2022);
        uguale("0", s);
        assertEquals("1000.00", s[17], "il costo passa senza commissioni");
        uguale("240", v1);
        uguale("720", v2);
    }

    @Test
    void laCommissioneSiDivideFraLeOperazioniInBaseAlValore() {
        riga("2021-02-01 10:00", "AC", "EUR", "-100", "AAA", "4", "100.00", "");
        String[] a = riga("2022-02-01 10:00", "VC", "AAA", "-1", "EUR", "100", "100.00", "v"), b = riga("2022-02-01 10:00", "VC", "AAA", "-3", "EUR", "300", "300.00", "v");
        riga("2022-02-01 10:00", "CM", "EUR", "-8", "", "", "8.00", "v");
        calcola(FINO_2022);
        uguale("73", a);
        uguale("219", b);
    }

    @Test
    void quelloCheRestaFuori() {
        riga("2021-02-01 10:00", "AC", "EUR", "-100", "AAA", "10", "100.00", "");
        String[] vendita = riga("2022-02-01 10:00", "VC", "AAA", "-1", "EUR", "50", "50.00", "v");
        riga("2022-02-01 10:00", "CM", "AAA", "-0.1", "", "", "5.00", "");
        riga("2022-03-01 10:00", "PC", "AAA", "-1", "", "", "50.00", "p");
        String[] prelievo = riga("2022-03-01 10:00", "CM", "AAA", "-0.1", "", "", "5.00", "p");
        String[] derivato = riga("2022-02-01 10:00", "CM", "AAA", "-0.1", "", "", "5.00", "v");
        derivato[18] = "PDV - prova";
        calcola(FINO_2022);
        uguale("40", vendita);
        uguale("4", prelievo);
        DeduzioneCommissioni.Quadro q = DeduzioneCommissioni.Calcola(MappaCryptoWallet.values(), FINO_2022);
        assertTrue(q.quote().isEmpty());
        assertEquals(2, q.fuori(), "quella senza collegamento e quella del prelievo, non il derivato");
        assertFalse(DeduzioneCommissioni.ServeIlPrezzo(prelievo[0]));
    }

    /** Con i costi separati per gruppo la commissione dell'acquisto segue la moneta nel gruppo di arrivo. */
    @Test
    void ilTrasferimentoFraGruppiPortaLaCommissione() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Uno", "Wallet 01");
        DatabaseH2.Pers_GruppoWallet_Scrivi("Due", "Wallet 02");
        DatabaseH2.Pers_Opzioni_Scrivi("PlusXWallet", "SI");
        riga("2021-02-01 10:00", "AC", "EUR", "-1000", "AAA", "1", "1000.00", "a");
        riga("2021-02-01 10:00", "CM", "EUR", "-10", "", "", "10.00", "a");
        String[] p = riga("2021-03-01 10:00", "PC", "AAA", "-1", "", "", "1100.00", ""), d = riga("Due", "2021-03-01 10:01", "DC", "", "", "AAA", "1", "1100.00", "");
        p[18] = "PTW - Trasferimento";
        d[18] = "DTW - Trasferimento";
        p[20] = d[0];
        d[20] = p[0];
        String[] vendita = riga("Due", "2022-02-01 10:00", "VC", "AAA", "-1", "EUR", "1500", "1500.00", "");
        calcola(MAI);
        uguale("500", vendita);
        calcola(FINO_2022);
        assertEquals("1000.00", d[17]);
        uguale("490", vendita);
    }

    /** Il ricalcolo parziale si accorge di una commissione cambiata, scollegata o tolta, e dà gli stessi numeri di quello completo. */
    @Test
    void ricalcoloIncrementale() {
        riga("2021-02-01 10:00", "AC", "EUR", "-1000", "AAA", "1", "1000.00", "a");
        String[] fee = riga("2021-02-01 10:00", "CM", "EUR", "-10", "", "", "10.00", "a");
        String[] vendita = riga("2022-02-01 10:00", "VC", "AAA", "-1", "EUR", "1500", "1500.00", "");
        calcola(FINO_2022);
        uguale("490", vendita);
        fee[15] = "25.00";
        calcola(FINO_2022);
        uguale("475", vendita);
        fee[CommissioniCollegate.CAMPO] = "";
        calcola(FINO_2022);
        uguale("500", vendita);
        assertEquals(BigDecimal.ZERO, DeduzioneCommissioni.Dedotte(vendita));
        fee[CommissioniCollegate.CAMPO] = "a";
        calcola(FINO_2022);
        uguale("475", vendita);
        MappaCryptoWallet.remove(fee[0]);
        calcola(FINO_2022);
        uguale("500", vendita);
    }

    /** I costi e le quantità scritti sulle righe non dipendono dalla scelta: li leggono il W/RW, Giacenze a data e le pile del quadro RT. */
    @Test
    void costiDiCaricoUgualiConOgniScelta() {
        for (String moneta : List.of("AAA", "BBB", "CCC")) {
            prepara();
            scambio("Uno", moneta, "2022");
            Map<String, String> prima = costi(MAI);
            assertEquals(prima, costi(FINO_2022), moneta);
            assertEquals(prima, costi(PAGATE_FINO_2022), moneta);
            assertEquals(prima, costi(SEMPRE), moneta);
        }
    }

    private static Map<String, String> costi(String scelta) {
        calcola(scelta);
        Map<String, String> m = new TreeMap<>();
        MappaCryptoWallet.forEach((k, v) -> m.put(k, v[16] + "|" + v[17] + "|" + v[33] + "|" + v[38]));
        return m;
    }

    /** L'esempio della pagina: 1 ETH comprato a 1.000, spostato pagando 8 di gas, venduto a 1.500. Uguale con i wallet insieme e con i gruppi separati. */
    @Test
    void laCommissioneDiUnTrasferimento() {
        for (boolean separati : new boolean[] {false, true}) {
            prepara();
            gruppiSeparati(separati);
            riga("2021-01-01 10:00", "AC", "EUR", "-8", "GAS", "1", "8.00", "");
            String[] acquisto = riga("2021-02-01 10:00", "AC", "EUR", "-1000", "ETH", "1", "1000.00", "");
            String[][] t = sposta("2021-03-01", "ETH", "1", "0", "");
            t[0][CommissioniCollegate.CAMPO] = "t";
            String[] gas = riga("2021-03-01 10:00", "CM", "GAS", "-1", "", "", "8.00", "t"), vendita = riga("Due", "2022-02-01 10:00", "VC", "ETH", "-1", "EUR", "1500", "1500.00", "");
            calcola(SEMPRE);
            uguale("500", vendita);
            assertFalse(DeduzioneCommissioni.ServeIlPrezzo(gas[0]));
            assertNull(DeduzioneCommissioni.DescrizioneNellAnno("2022"), "senza la scelta sui trasferimenti non c'è niente da dedurre");
            Map<String, String> prima = costi(SEMPRE);
            trasferimenti(true);
            assertEquals(prima, costi(SEMPRE), "i costi di carico non cambiano");
            uguale("492", vendita);
            uguale("0", t[0]);
            uguale("0", t[1]);
            uguale("0", gas);
            assertTrue(DeduzioneCommissioni.ServeIlPrezzo(gas[0]));
            assertEquals("sempre, trasferimenti compresi", DeduzioneCommissioni.DescrizioneNellAnno("2022"));
            assertNull(DeduzioneCommissioni.DescrizioneNellAnno("2021"));
            assertEquals("1000.00", acquisto[17]);
            calcola(FINO_2022);
            uguale("492", vendita);
            calcola(MAI);
            uguale("500", vendita);
        }
    }

    /** Di 10 comprati insieme se ne sposta 1: la commissione è di quell'uno, il primo che si vende, e non di tutti e dieci. */
    @Test
    void seNeSpostiUnaParteValePerQuellaParte() {
        for (boolean separati : new boolean[] {false, true}) {
            prepara();
            gruppiSeparati(separati);
            trasferimenti(true);
            riga("2021-02-01 10:00", "AC", "EUR", "-1000", "AAA", "10", "1000.00", "");
            sposta("2021-03-01", "AAA", "1", "0", "")[0][CommissioniCollegate.CAMPO] = "t";
            riga("2021-03-01 10:00", "CM", "EUR", "-8", "", "", "8.00", "t");
            String[] prima = riga("Due", "2022-02-01 10:00", "VC", "AAA", "-1", "EUR", "150", "150.00", ""), dopo = riga("2022-03-01 10:00", "VC", "AAA", "-9", "EUR", "1350", "1350.00", "");
            calcola(SEMPRE);
            uguale("42", prima);
            uguale("450", dopo);
        }
    }

    /** La commissione trattenuta dal trasferimento esce dalla pila subito dopo: non si deduce da sé stessa. */
    @Test
    void quellaRicavataDallaClassificazione() {
        for (boolean separati : new boolean[] {false, true}) {
            prepara();
            gruppiSeparati(separati);
            riga("2021-02-01 10:00", "AC", "EUR", "-1000", "AAA", "10", "1000.00", "");
            String[][] t = sposta("2021-03-01", "AAA", "2", "0.1", "15.00");
            String[] vendita = riga("Due", "2022-02-01 10:00", "VC", "AAA", "-1.9", "EUR", "285", "285.00", ""), resto = riga("2022-03-01 10:00", "VC", "AAA", "-8", "EUR", "800", "800.00", "");
            calcola(SEMPRE);
            uguale("95", vendita);
            assertEquals(1, DeduzioneCommissioni.Calcola(MappaCryptoWallet.values(), SEMPRE).trasferimenti());
            trasferimenti(true);
            calcola(SEMPRE);
            uguale("80", vendita);
            uguale("5", t[2]);
            uguale("0", resto);
            assertEquals(0, DeduzioneCommissioni.Dedotte(t[2]).signum(), "non porta via niente di sé");
        }
    }

    /** I trasferimenti si seguono anche negli scambi, e con «Fino al 2022, anche se vendi dopo» restano con la moneta. */
    @Test
    void trasferimentoScambioEVendita() {
        trasferimenti(true);
        DatabaseH2.Pers_Opzioni_Scrivi("Plusvalenze_Pre2023ScambiRilevanti", "NO");
        riga("2021-02-01 10:00", "AC", "EUR", "-1000", "AAA", "1", "1000.00", "");
        sposta("2021-03-01", "AAA", "1", "0", "")[1][CommissioniCollegate.CAMPO] = "t";
        riga("Due", "2021-03-01 10:05", "CM", "EUR", "-8", "", "", "8.00", "t");
        riga("Due", "2022-02-01 10:00", "SC", "AAA", "-1", "BBB", "4", "1200.00", "");
        String[] una = riga("Due", "2022-05-01 10:00", "VC", "BBB", "-1", "EUR", "500", "500.00", ""), altre = riga("Due", "2024-05-01 10:00", "VC", "BBB", "-3", "EUR", "1500", "1500.00", "");
        calcola(FINO_2022);
        uguale("248", una);
        uguale("750", altre);
        calcola(PAGATE_FINO_2022);
        uguale("248", una);
        uguale("744", altre);
    }

    /** Archivio a caso con acquisti, vendite, scambi e trasferimenti: rifare i calcoli da dove è cambiato dà gli stessi numeri che rifarli tutti. */
    @Test
    void trasferimentiRicalcoloIncrementale() {
        trasferimentiRicalcoloIncrementale("NO", SEMPRE);
        trasferimentiRicalcoloIncrementale("NO", SCAMBI);
    }

    private static void senzaPlusvalenza(String si) {
        DatabaseH2.Pers_Opzioni_Scrivi("Plusvalenze_NoPlusvalenzeCommissioni", si);
    }

    /** Lo stesso quando si deduce il costo: la commissione può passare di nuovo senza la sua operazione, che sta prima del punto di ripartenza. */
    @Test
    void alCostoRicalcoloIncrementale() {
        int prima = Calcoli_PlusvalenzeNew.MOVIMENTI_PER_CHECKPOINT;
        try {
            //un punto di ripartenza ogni pochi movimenti: anche fra una operazione e la sua commissione
            for (int ogni : new int[] {1, 7, prima}) {
                Calcoli_PlusvalenzeNew.MOVIMENTI_PER_CHECKPOINT = ogni;
                trasferimentiRicalcoloIncrementale("SI", SEMPRE);
                trasferimentiRicalcoloIncrementale("SI", SCAMBI);
            }
        } finally {
            Calcoli_PlusvalenzeNew.MOVIMENTI_PER_CHECKPOINT = prima;
        }
    }

    private void trasferimentiRicalcoloIncrementale(String senzaPlusvalenza, String scelta) {
        java.util.Random caso = new java.util.Random(28);
        for (boolean separati : new boolean[] {false, true}) {
            prepara();
            senzaPlusvalenza(senzaPlusvalenza);
            gruppiSeparati(separati);
            trasferimenti(true);
            java.util.List<String[]> fee = new java.util.ArrayList<>();
            for (int i = 0; i < 260; i++) {
                String giorno = java.time.LocalDate.of(2021, 1, 1).plusDays(i * 5L).toString(), k = "k" + i, m = caso.nextBoolean() ? "AAA" : "BBB", w = caso.nextBoolean() ? "Uno" : "Due";
                switch (i < 10 ? 0 : caso.nextInt(4)) {
                    case 0 -> riga(w, giorno + " 10:00", "AC", "EUR", "-100", m, "5", "100.00", k);
                    case 1 -> riga(w, giorno + " 10:00", "VC", m, "-1.3", "EUR", "40", "40.00", k);
                    case 2 -> riga(w, giorno + " 10:00", "SC", m, "-0.7", m.equals("AAA") ? "BBB" : "AAA", "1.1", "30.00", k);
                    default -> sposta(giorno, m, "2.1", caso.nextBoolean() ? "0" : "0.01", "0.30")[0][CommissioniCollegate.CAMPO] = k;
                }
                fee.add(riga(giorno + " 10:00", "CM", caso.nextBoolean() ? "EUR" : m, "-0.02", "", "", "1." + (10 + caso.nextInt(80)), k));
            }
            calcola(scelta);
            for (int giro = 0; giro < 6; giro++) {
                String[] f = fee.get(caso.nextInt(fee.size()));
                f[15] = "2." + (10 + caso.nextInt(80));
                if (f[9].equals("Crypto") && giro % 3 == 2) f[10] = "-0.05";
                if (giro % 2 == 1) f[CommissioniCollegate.CAMPO] = "";
                calcola(scelta);
                assertFalse(Calcoli_PlusvalenzeNew.UltimaPassata_Completa);
                Map<String, String> parziale = plus();
                Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
                calcola(scelta);
                assertEquals(plus(), parziale, scelta + ", " + separati + ", giro " + giro);
            }
            Map<String, String> prima = costi(scelta);
            trasferimenti(false);
            assertEquals(prima, costi(scelta), "i costi di carico non dipendono dalla scelta");
        }
    }

    private static Map<String, String> plus() {
        Map<String, String> m = new TreeMap<>();
        MappaCryptoWallet.forEach((k, v) -> m.put(k, v[19]));
        return m;
    }

    @Test
    void iTotaliTornanoELaQuadraturaAnche() {
        String[][] r = scambio("Uno", "CCC", "2022");
        calcola(SEMPRE);
        Principale_PlusvalenzeAliquote.Riga t = Principale_PlusvalenzeAliquote.Totali(MappaCryptoWallet.values());
        assertEquals(0, t.vendite.subtract(t.costi).compareTo(t.plusvalenza));
        assertEquals(0, new BigDecimal("985").compareTo(t.plusvalenza));
        Principale_QuadraturaCessioni.Esito e = Principale_QuadraturaCessioni.CalcolaAnno("2021");
        assertEquals(0, e.nonQuadrano, () -> e.righe.stream().map(x -> x.dettaglio).toList().toString());
        assertEquals(2, e.quadrano);
        assertTrue(Principale_TransazioniVista.Conto(r[0]).righe().stream().anyMatch(x -> x.nome().equals("Commissioni dedotte")));
        assertEquals("sempre", DeduzioneCommissioni.DescrizioneNellAnno("2021"));
        assertNull(DeduzioneCommissioni.DescrizioneNellAnno("2022"), "nel 2022 non ha tolto niente");
        assertTrue(DeduzioneCommissioni.ServeIlPrezzo(r[1][0]));
    }

    // ------------------------------------------------------------------------------------------------ le commissioni che non generano plusvalenza

    /** Euro entrati meno euro usciti: quello che si guadagna davvero, se alla fine non resta niente. */
    private static BigDecimal incassato() {
        BigDecimal t = BigDecimal.ZERO;
        for (String[] v : MappaCryptoWallet.values()) {
            if (v[8].equals("EUR")) t = t.add(new BigDecimal(v[10]));
            if (v[11].equals("EUR")) t = t.add(new BigDecimal(v[13]));
        }
        return t;
    }

    /** La plusvalenza di ogni anno, sommando le righe. */
    private static Map<String, BigDecimal> perAnno() {
        Map<String, BigDecimal> m = new TreeMap<>();
        for (String[] v : MappaCryptoWallet.values()) if (new BigDecimal(v[19]).signum() != 0) m.merge(v[1].substring(0, 4), new BigDecimal(v[19]).stripTrailingZeros(), BigDecimal::add);
        m.replaceAll((a, b) -> new BigDecimal(b.stripTrailingZeros().toPlainString()));
        return m;
    }

    private static Map<String, BigDecimal> anni(String... annoEEuro) {
        Map<String, BigDecimal> m = new TreeMap<>();
        for (int i = 0; i < annoEEuro.length; i += 2) m.put(annoEEuro[i], new BigDecimal(annoEEuro[i + 1]));
        return m;
    }

    /** Gli esempi con cui si è decisa la regola: monete comprate nel 2023, usate nel 2024 e vendute nel 2025, commissione che vale 20 euro. */
    private static final String IERI = "2024-05-10 10:00", POCO_DOPO = "2024-05-10 10:01", OGGI = "2025-05-10 10:00";

    private void esempio(int quale) {
        prepara();
        Principale.Mappa_EMoney.put("EURC", "2023-01-01");
        boolean conBnb = quale == 1 || quale == 4 || quale == 8 || quale == 10;
        if (quale != 8) riga("2023-01-10 10:00", "AC", "EUR", "-1000", "ETH", "1", "1000.00", "");
        if (conBnb) riga("2023-01-11 10:00", "AC", "EUR", quale == 10 ? "-30" : "-10", "BNB", "0.1", quale == 10 ? "30.00" : "10.00", "");
        switch (quale) {
            case 1, 10 -> riga(IERI, "SC", "ETH", "-1", "BTC", "0.05", "2000.00", "k");
            case 2 -> riga(IERI, "SC", "ETH", "-0.99", "BTC", "0.0495", "1980.00", "k");
            case 3 -> riga(IERI, "SC", "ETH", "-1", "BTC", "0.05", "2000.00", "k");
            case 4, 6 -> riga(IERI, "SC", "ETH", "-1", "EURC", "2000", "2000.00", "k");
            case 5 -> riga(IERI, "SC", "ETH", "-0.99", "EURC", "1980", "1980.00", "k");
            case 7 -> riga(IERI, "VC", "ETH", "-0.99", "EUR", "1980", "1980.00", "k");
            case 8 -> riga(IERI, "AC", "EUR", "-2000", "ETH", "1", "2000.00", "k");
            default -> {
                trasferimenti(true);
                sposta("2024-05-10", "ETH", "1", "0.01", "20.00");
            }
        }
        if (conBnb) riga(POCO_DOPO, "CM", "BNB", "-0.1", "", "", "20.00", "k");
        else if (quale == 3) riga(POCO_DOPO, "CM", "BTC", "-0.0005", "", "", "20.00", "k");
        else if (quale == 6) riga(POCO_DOPO, "CM", "EURC", "-20", "", "", "20.00", "k");
        else if (quale != 9) riga(POCO_DOPO, "CM", "ETH", "-0.01", "", "", "20.00", "k");
        switch (quale) {
            case 1, 10 -> riga(OGGI, "VC", "BTC", "-0.05", "EUR", "2500", "2500.00", "");
            case 2, 3 -> riga(OGGI, "VC", "BTC", "-0.0495", "EUR", "2475", "2475.00", "");
            case 4 -> riga(OGGI, "VC", "EURC", "-2000", "EUR", "2000", "2000.00", "");
            case 5, 6 -> riga(OGGI, "VC", "EURC", "-1980", "EUR", "1980", "1980.00", "");
            case 8 -> riga(OGGI, "VC", "ETH", "-1", "EUR", "2500", "2500.00", "");
            case 9 -> riga("Due", OGGI, "VC", "ETH", "-0.99", "EUR", "2475", "2475.00", "");
            default -> { }
        }
    }

    /** Se pagare non è una vendita si deduce il costo della moneta usata, non il suo valore: il totale è sempre quello che si è incassato davvero. */
    @Test
    void gliEsempiAlCosto() {
        List<Map<String, BigDecimal>> attesi = List.of(anni("2025", "1490"), anni("2025", "1475"), anni("2025", "1475"), anni("2024", "990"), anni("2024", "990", "2025", "-10"),
                anni("2024", "980"), anni("2024", "980"), anni("2025", "490"), anni("2025", "1475"), anni("2025", "1470"));
        for (int i = 1; i <= attesi.size(); i++) {
            esempio(i);
            senzaPlusvalenza("SI");
            Map<String, String> prima = costi(MAI);
            assertEquals(prima, costi(SEMPRE), "esempio " + i + ": i costi di carico non cambiano");
            assertEquals(attesi.get(i - 1), perAnno(), "esempio " + i);
            BigDecimal totale = perAnno().values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
            assertEquals(0, incassato().compareTo(totale), "esempio " + i);
            //con la commissione che conta come una vendita il totale è lo stesso, cambia solo in che anno
            senzaPlusvalenza("NO");
            calcola(SEMPRE);
            assertEquals(0, totale.compareTo(perAnno().values().stream().reduce(BigDecimal.ZERO, BigDecimal::add)), "esempio " + i + ", come vendita");
        }
    }

    /** Il costo di carico delle commissioni non conta mai più di quello che toglie: se la deduzione si perde, la plusvalenza è quella di chi non deduce. */
    @Test
    void alCostoChiPerdeLaDeduzioneNonPagaDiPiu() {
        senzaPlusvalenza("SI");
        riga("2021-01-01 10:00", "AC", "EUR", "-30", "BNB", "0.1", "30.00", "");
        riga("2021-06-01 10:00", "AC", "EUR", "-1000", "ETH", "1", "1000.00", "k");
        riga("2021-06-01 10:01", "CM", "BNB", "-0.1", "", "", "60.00", "k");
        String[] vendita = riga("2024-06-01 10:00", "VC", "ETH", "-1", "EUR", "1500", "1500.00", "");
        calcola(FINO_2022);
        assertEquals(anni("2024", "500"), perAnno());
        calcola(PAGATE_FINO_2022);
        assertEquals(anni("2024", "470"), perAnno());
        MappaCryptoWallet.remove(vendita[0]);
        riga("2024-06-01 10:00", "PC", "ETH", "-1", "", "", "1500.00", "")[18] = "PWN - Donazione";
        calcola(SEMPRE);
        assertEquals(anni(), perAnno());
    }

    /** La commissione può essere scritta prima della sua operazione, o pagata con una moneta comprata con un'altra commissione: conta tutto quello che è costata. */
    @Test
    void alCostoCommissionePrimaECommissioneDiUnaCommissione() {
        for (boolean prima : new boolean[] {true, false}) {
            prepara();
            senzaPlusvalenza("SI");
            riga("2023-01-01 10:00", "AC", "EUR", "-1000", "ETH", "1", "1000.00", "");
            riga("2023-01-02 10:00", "AC", "EUR", "-30", "BNB", "0.1", "30.00", "b");
            riga("2023-01-02 10:01", "CM", "EUR", "-2", "", "", "2.00", "b");
            String[] s = riga("2024-01-01 10:0" + (prima ? 2 : 0), "SC", "ETH", "-1", "BTC", "0.05", "1500.00", "k"), fee = riga("2024-01-01 10:01", "CM", "BNB", "-0.1", "", "", "60.00", "k");
            String[] meta = riga("2025-01-01 10:00", "VC", "BTC", "-0.025", "EUR", "1000", "1000.00", ""), resto = riga("2025-02-01 10:00", "VC", "BTC", "-0.025", "EUR", "1000", "1000.00", "");
            calcola(SEMPRE);
            uguale("0", s);
            uguale("484", meta);
            uguale("484", resto);
            assertEquals(0, new BigDecimal("968").compareTo(incassato()));
            assertFalse(DeduzioneCommissioni.ServeIlPrezzo(fee[0]));
            assertTrue(DeduzioneCommissioni.Usata(fee[0]));
        }
    }

    /** Il gas di una transazione con due scambi si divide in base al valore, e ognuno dei due lotti ricevuti porta la sua parte del costo. */
    @Test
    void alCostoUnaCommissioneSuPiuOperazioni() {
        senzaPlusvalenza("SI");
        riga("2023-01-01 10:00", "AC", "EUR", "-1000", "AAA", "4", "1000.00", "");
        riga("2023-01-02 10:00", "AC", "EUR", "-8", "GAS", "1", "8.00", "");
        riga(IERI, "SC", "AAA", "-1", "BBB", "1", "300.00", "k");
        riga(IERI, "SC", "AAA", "-3", "CCC", "1", "900.00", "k");
        riga(POCO_DOPO, "CM", "GAS", "-1", "", "", "40.00", "k");
        String[] b = riga(OGGI, "VC", "BBB", "-1", "EUR", "400", "400.00", ""), c = riga(OGGI, "VC", "CCC", "-1", "EUR", "1000", "1000.00", "");
        calcola(SEMPRE);
        uguale("148", b);
        uguale("244", c);
    }

    /** Il lotto comprato è già uscito quando passa la commissione: non c'è più niente a cui legarla, e la finestra lo dice. */
    @Test
    void alCostoIlLottoGiaFinito() {
        senzaPlusvalenza("SI");
        riga("2023-01-01 10:00", "AC", "EUR", "-30", "BNB", "0.1", "30.00", "");
        String[] acquisto = riga(IERI, "AC", "EUR", "-1000", "ETH", "1", "1000.00", "k"), vendita = riga(IERI, "VC", "ETH", "-1", "EUR", "1500", "1500.00", "");
        String[] fee = riga(POCO_DOPO, "CM", "BNB", "-0.1", "", "", "60.00", "k");
        calcola(SEMPRE);
        uguale("500", vendita);
        OrigineCommissioni.Percorso p = OrigineCommissioni.DoveVa(fee[0]);
        assertEquals(1, p.tappe().size());
        assertEquals(acquisto[0], p.tappe().get(0).movimento()[0]);
        assertEquals("La moneta era già uscita", OrigineCommissioni.Perche(p.tappe().get(0)));
        assertEquals(0, new BigDecimal("30").compareTo(p.Totale(OrigineCommissioni.Esito.PERSA)));
        assertTrue(OrigineCommissioni.Di(List.<String[]>of(vendita)).isEmpty());
    }

    /** Cambia solo la commissione, e il ricalcolo riparte da lei: quello che aveva dato alla sua operazione, già passata, si toglie prima di dare il nuovo. */
    @Test
    void alCostoLaCommissioneCambiaDaSola() {
        int prima = Calcoli_PlusvalenzeNew.MOVIMENTI_PER_CHECKPOINT;
        Calcoli_PlusvalenzeNew.MOVIMENTI_PER_CHECKPOINT = 1;
        try {
            for (boolean subito : new boolean[] {true, false}) {
                prepara();
                senzaPlusvalenza("SI");
                riga("2023-01-01 10:00", "AC", "EUR", "-30", "BNB", "0.1", "30.00", "");
                riga("2023-01-02 10:00", "AC", "EUR", "-1000", "ETH", "1", "1000.00", "");
                String[] op = subito ? riga(IERI, "VC", "ETH", "-1", "EUR", "1500", "1500.00", "k") : riga(IERI, "SC", "ETH", "-1", "BTC", "0.05", "1500.00", "k");
                String[] fee = riga(POCO_DOPO, "CM", "BNB", "-0.1", "", "", "60.00", "k"), vendita = subito ? op : riga(OGGI, "VC", "BTC", "-0.05", "EUR", "1500", "1500.00", "");
                calcola(SEMPRE);
                uguale("470", vendita);
                //la prima passata riempie la tabella dei gruppi, quindi la seconda è ancora completa
                calcola(SEMPRE);
                fee[10] = "-0.05";
                calcola(SEMPRE);
                assertTrue(Calcoli_PlusvalenzeNew.UltimaPassata_Elaborati <= 2, "l'operazione non si rielabora");
                uguale("485", vendita);
                OrigineCommissioni.Percorso p = OrigineCommissioni.DoveVa(fee[0]);
                assertEquals(1, p.tappe().size());
                assertEquals(0, new BigDecimal("15").compareTo(p.Totale(OrigineCommissioni.Esito.DEDOTTA)));
                //pagata con una moneta che non risulta comprata: non è costata niente
                fee[8] = "ZZZ";
                calcola(SEMPRE);
                uguale("500", vendita);
                assertEquals(0, DeduzioneCommissioni.Dedotte(vendita).signum());
                assertTrue(OrigineCommissioni.DoveVa(fee[0]).tappe().isEmpty());
            }
        } finally {
            Calcoli_PlusvalenzeNew.MOVIMENTI_PER_CHECKPOINT = prima;
        }
    }

    /** Il deposito può essere scritto prima del prelievo. Con i gruppi separati le monete sono già di là, e la commissione le segue con qualunque scelta. */
    @Test
    void ilDepositoPrimaDelPrelievo() {
        for (String senza : List.of("NO", "SI")) {
            for (boolean altre : new boolean[] {false, true}) {
                prepara();
                gruppiSeparati(true);
                trasferimenti(true);
                senzaPlusvalenza(senza);
                riga("2023-01-01 10:00", "AC", "EUR", "-10", "GAS", "1", "10.00", "");
                riga("2023-01-02 10:00", "AC", "EUR", "-1000", "ETH", "1", "1000.00", "");
                String[] d = riga("Due", "2024-01-01 09:58", "DC", "", "", "ETH", "1", "1.00", ""), p = riga("2024-01-01 10:00", "PC", "ETH", "-1", "", "", "1.00", "t");
                p[18] = "PTW - Trasferimento";
                d[18] = "DTW - Trasferimento";
                p[20] = d[0];
                d[20] = p[0];
                //altre monete rimaste nel gruppo di partenza: la commissione non è loro
                String[] rimaste = altre ? riga("2024-01-01 09:59", "AC", "EUR", "-1500", "ETH", "1", "1500.00", "") : null;
                String[] fee = riga("2024-01-01 10:01", "CM", "GAS", "-1", "", "", "10.00", "t"), vendita = riga("Due", "2025-01-01 10:00", "VC", "ETH", "-1", "EUR", "2000", "2000.00", "");
                calcola(SEMPRE);
                uguale("990", vendita);
                assertEquals(0, new BigDecimal("10").compareTo(OrigineCommissioni.DoveVa(fee[0]).Totale(OrigineCommissioni.Esito.DEDOTTA)), senza + ", " + altre);
                if (rimaste != null) {
                    String[] v = riga("2025-02-01 10:00", "VC", "ETH", "-1", "EUR", "1600", "1600.00", "");
                    calcola(SEMPRE);
                    uguale("100", v);
                }
            }
        }
    }

    /** Quando passa la commissione le monete spostate sono già state vendute: è persa, e non va a quelle rimaste nel gruppo di partenza. */
    @Test
    void ilDepositoPrimaDelPrelievoELeMoneteGiaVendute() {
        for (String senza : List.of("NO", "SI")) {
            prepara();
            gruppiSeparati(true);
            trasferimenti(true);
            senzaPlusvalenza(senza);
            riga("2023-01-01 10:00", "AC", "EUR", "-8", "GAS", "1", "8.00", "");
            riga("2023-01-02 10:00", "AC", "EUR", "-2000", "ETH", "2", "2000.00", "");
            String[] d = riga("Due", "2024-01-01 09:50", "DC", "", "", "ETH", "1", "1.00", ""), subito = riga("Due", "2024-01-01 09:55", "VC", "ETH", "-1", "EUR", "1500", "1500.00", "");
            String[] p = riga("2024-01-01 10:00", "PC", "ETH", "-1", "", "", "1.00", "t"), fee = riga("2024-01-01 10:01", "CM", "GAS", "-1", "", "", "8.00", "t");
            p[18] = "PTW - Trasferimento";
            d[18] = "DTW - Trasferimento";
            p[20] = d[0];
            d[20] = p[0];
            String[] rimaste = riga("2025-01-01 10:00", "VC", "ETH", "-1", "EUR", "2000", "2000.00", "");
            calcola(SEMPRE);
            uguale("500", subito);
            uguale("1000", rimaste);
            assertTrue(OrigineCommissioni.Di(List.<String[]>of(subito, rimaste)).isEmpty(), senza);
            OrigineCommissioni.Percorso dove = OrigineCommissioni.DoveVa(fee[0]);
            assertEquals(1, dove.tappe().size(), senza);
            assertEquals(0, new BigDecimal("8").compareTo(dove.Totale(OrigineCommissioni.Esito.PERSA)), senza);
            assertEquals("La moneta era già uscita", OrigineCommissioni.Perche(dove.tappe().get(0)), senza);
        }
    }

    /** Il deposito è il primo movimento di tutti: nel gruppo di partenza non c'era niente da spostare, quindi mancano gli acquisti e non è una moneta già uscita. */
    @Test
    void ilDepositoPrimaDiOgniAcquisto() {
        gruppiSeparati(true);
        trasferimenti(true);
        String[] d = riga("Due", "2024-01-01 09:50", "DC", "", "", "ETH", "1", "1.00", ""), p = riga("2024-01-01 10:00", "PC", "ETH", "-1", "", "", "1.00", "t");
        String[] fee = riga("2024-01-01 10:01", "CM", "EUR", "-8", "", "", "8.00", "t");
        p[18] = "PTW - Trasferimento";
        d[18] = "DTW - Trasferimento";
        p[20] = d[0];
        d[20] = p[0];
        String[] dopo = riga("2024-06-01 10:00", "AC", "EUR", "-1000", "ETH", "1", "1000.00", ""), vendita = riga("2025-01-01 10:00", "VC", "ETH", "-1", "EUR", "1500", "1500.00", "");
        calcola(SEMPRE);
        assertEquals("1000.00", dopo[17]);
        uguale("500", vendita);
        OrigineCommissioni.Percorso dove = OrigineCommissioni.DoveVa(fee[0]);
        assertEquals(0, new BigDecimal("8").compareTo(dove.Totale(OrigineCommissioni.Esito.PERSA)));
        assertEquals(List.of("Mancano gli acquisti"), dove.tappe().stream().map(OrigineCommissioni::Perche).toList());
    }

    // ------------------------------------------------------------------------------------------------ solo gli scambi senza plusvalenza

    /** Gli stessi dieci esempi: contano solo i tre scambi senza plusvalenza (1, 2, 3), quello in perdita (10) e il trasferimento (9). Gli altri danno i numeri di chi non deduce. */
    @Test
    void gliEsempiConSoloGliScambiSenzaPlusvalenza() {
        List<Map<String, BigDecimal>> attesi = List.of(anni("2025", "1490"), anni("2025", "1475"), anni("2025", "1475"), anni("2024", "1000"), anni("2024", "990"),
                anni("2024", "1000"), anni("2024", "990"), anni("2025", "500"), anni("2025", "1475"), anni("2025", "1470"));
        for (int i = 1; i <= attesi.size(); i++) {
            esempio(i);
            senzaPlusvalenza("SI");
            Map<String, String> prima = costi(MAI);
            Map<String, BigDecimal> mai = perAnno();
            assertEquals(prima, costi(SCAMBI), "esempio " + i + ": i costi di carico non cambiano");
            assertEquals(attesi.get(i - 1), perAnno(), "esempio " + i);
            boolean conta = List.of(1, 2, 3, 9, 10).contains(i);
            assertEquals(conta, !mai.equals(perAnno()), "esempio " + i);
            String fee = MappaCryptoWallet.values().stream().filter(CommissioniCollegate::isCommissione).findFirst().orElseThrow()[0];
            assertEquals(conta, DeduzioneCommissioni.Usata(fee), "esempio " + i);
            assertEquals(conta, OrigineCommissioni.DoveVa(fee) != null, "esempio " + i);
            assertEquals(!conta, OrigineCommissioni.PercheNo(MappaCryptoWallet.get(fee)).startsWith("È stata pagata per un acquisto, una vendita o uno scambio"), "esempio " + i);
        }
    }

    /**
     * Acquisto con 10 euro di commissione, scambio senza plusvalenza con 15, scambio con un E-Money token con 5: dal ricavo del terzo si tolgono solo i 15 del secondo. Vale in ogni
     * anno, tranne che fino al 2022 gli scambi possono generare tutti plusvalenza: allora non conta nemmeno il secondo.
     */
    @Test
    void laCatenaFinoAlloScambioCheGeneraPlusvalenza() {
        for (String anno : List.of("2021", "2024"))
            for (String rilevanti : List.of("NO", "SI"))
                for (String senza : List.of("NO", "SI")) {
                    prepara();
                    Principale.Mappa_EMoney.put("EURC", "2020-01-01");
                    DatabaseH2.Pers_Opzioni_Scrivi("Plusvalenze_Pre2023ScambiRilevanti", rilevanti);
                    senzaPlusvalenza(senza);
                    riga(anno + "-01-10 10:00", "AC", "EUR", "-1000", "ETH", "1", "1000.00", "a");
                    String[] f1 = riga(anno + "-01-10 10:01", "CM", "EUR", "-10", "", "", "10.00", "a");
                    String[] s = riga(anno + "-02-10 10:00", "SC", "ETH", "-1", "BTC", "0.05", "1200.00", "b"), f2 = riga(anno + "-02-10 10:01", "CM", "EUR", "-15", "", "", "15.00", "b");
                    String[] e = riga(anno + "-03-10 10:00", "SC", "BTC", "-0.05", "EURC", "1500", "1500.00", "c"), f3 = riga(anno + "-03-10 10:01", "CM", "EUR", "-5", "", "", "5.00", "c");
                    boolean realizza = anno.equals("2021") && rilevanti.equals("SI");
                    String che = anno + ", " + rilevanti + ", " + senza;
                    calcola(SEMPRE);
                    assertEquals(0, new BigDecimal("470").compareTo(perAnno().get(anno)), che);
                    calcola(SCAMBI);
                    assertEquals(realizza ? "S" : "N", s[33], che);
                    uguale(realizza ? "200" : "0", s);
                    uguale(realizza ? "300" : "485", e);
                    assertFalse(DeduzioneCommissioni.ServeIlPrezzo(f1[0]), che);
                    assertEquals(!realizza, DeduzioneCommissioni.ServeIlPrezzo(f2[0]), che);
                    assertFalse(DeduzioneCommissioni.ServeIlPrezzo(f3[0]), che);
                    assertEquals(realizza ? null : "quelle degli scambi senza plusvalenza", DeduzioneCommissioni.DescrizioneNellAnno(anno), che);
                    List<OrigineCommissioni.Voce> l = OrigineCommissioni.Di(List.<String[]>of(e));
                    assertEquals(realizza ? List.of() : List.of(f2[0]), l.stream().map(x -> x.commissione()[0]).toList(), che);
                    DeduzioneCommissioni.Quadro q = DeduzioneCommissioni.Calcola(MappaCryptoWallet.values(), SCAMBI);
                    assertEquals(realizza ? "Nei tuoi movimenti nessuna commissione è di uno scambio senza plusvalenza.\n3 non si deducono: sono di acquisti, vendite o scambi con plusvalenza."
                            : "Nei tuoi movimenti se ne deduce 1.\n2 non si deducono: sono di acquisti, vendite o scambi con plusvalenza.", Principale_OpzioniVista.CommissioniDedotte(q), che);
                }
    }

    /** L'esempio del manuale: acquisto, scambio senza plusvalenza e vendita, ognuno con la sua commissione in euro. */
    @Test
    void lEsempioDelManuale() {
        riga("2023-01-10 10:00", "AC", "EUR", "-1000", "ETH", "1", "1000.00", "a");
        riga("2023-01-10 10:01", "CM", "EUR", "-10", "", "", "10.00", "a");
        riga(IERI, "SC", "ETH", "-1", "BTC", "0.05", "2000.00", "s");
        riga(POCO_DOPO, "CM", "EUR", "-15", "", "", "15.00", "s");
        riga(OGGI, "VC", "BTC", "-0.05", "EUR", "2500", "2500.00", "v");
        riga("2025-05-10 10:01", "CM", "EUR", "-25", "", "", "25.00", "v");
        calcola(MAI);
        assertEquals(anni("2025", "1500"), perAnno());
        calcola(SCAMBI);
        assertEquals(anni("2025", "1485"), perAnno());
        calcola(SEMPRE);
        assertEquals(anni("2025", "1450"), perAnno());
    }

    /** Il gas di una transazione con uno scambio senza plusvalenza e uno con: si divide in base al valore, e conta solo la parte del primo. */
    @Test
    void unaCommissioneInParteFuori() {
        for (String senza : List.of("NO", "SI")) {
            prepara();
            Principale.Mappa_EMoney.put("EURC", "2020-01-01");
            senzaPlusvalenza(senza);
            riga("2023-01-01 10:00", "AC", "EUR", "-1000", "AAA", "4", "1000.00", "");
            riga("2023-01-02 10:00", "AC", "EUR", "-8", "GAS", "1", "8.00", "");
            riga(IERI, "SC", "AAA", "-1", "BBB", "1", "300.00", "k");
            String[] e = riga(IERI, "SC", "AAA", "-3", "EURC", "900", "900.00", "k"), fee = riga(POCO_DOPO, "CM", "GAS", "-1", "", "", "8.00", "k");
            String[] b = riga(OGGI, "VC", "BBB", "-1", "EUR", "400", "400.00", "");
            calcola(SCAMBI);
            uguale("150", e);
            uguale("148", b);
            assertTrue(DeduzioneCommissioni.Usata(fee[0]));
            OrigineCommissioni.Percorso p = OrigineCommissioni.DoveVa(fee[0]);
            assertEquals(2, p.operazioni().size());
            assertEquals(0, new BigDecimal("2").compareTo(p.Totale(OrigineCommissioni.Esito.DEDOTTA)), senza);
            assertEquals(0, new BigDecimal("6").compareTo(p.Totale(OrigineCommissioni.Esito.PERSA)), senza);
            assertEquals("Scambio con plusvalenza", OrigineCommissioni.Perche(p.tappe().stream().filter(t -> t.esito() == OrigineCommissioni.Esito.PERSA).findFirst().orElseThrow()));
        }
    }

    /** La controprova per un'altra strada: gli stessi numeri si hanno con «sempre» scollegando a mano le commissioni di acquisti, vendite e scambi con plusvalenza. */
    @Test
    void comeSempreSenzaLeAltreCommissioni() {
        String[] monete = {"AAA", "BBB", "EURC"};
        for (String senza : List.of("NO", "SI"))
            for (boolean separati : new boolean[] {false, true}) {
                prepara();
                Principale.Mappa_EMoney.put("EURC", "2020-01-01");
                senzaPlusvalenza(senza);
                gruppiSeparati(separati);
                trasferimenti(true);
                java.util.Random caso = new java.util.Random(29);
                for (int i = 0; i < 400; i++) {
                    String giorno = java.time.LocalDate.of(2021, 1, 1).plusDays(i * 4L).toString(), k = "k" + i, w = caso.nextBoolean() ? "Uno" : "Due", euro = 20 + caso.nextInt(80) + ".00";
                    int m = caso.nextInt(3), n = (m + 1 + caso.nextInt(2)) % 3;
                    switch (i < 12 ? 0 : caso.nextInt(5)) {
                        case 0 -> riga(w, giorno + " 10:00", "AC", "EUR", "-" + euro, monete[m], "5", euro, k);
                        case 1 -> riga(w, giorno + " 10:00", "VC", monete[m], "-1.3", "EUR", euro, euro, k);
                        case 2 -> sposta(giorno, monete[m], "2.1", "0", "0")[0][CommissioniCollegate.CAMPO] = k;
                        default -> riga(w, giorno + " 10:00", "SC", monete[m], "-0.7", monete[n], "1.1", euro, k);
                    }
                    riga(w, giorno + " 10:01", "CM", caso.nextInt(3) == 0 ? "EUR" : monete[caso.nextInt(3)], "-0.02", "", "", "1." + (10 + caso.nextInt(80)), k);
                }
                calcola(SCAMBI);
                Map<String, String> soloScambi = plus();
                java.util.Set<String> contano = new java.util.HashSet<>();
                for (String[] v : MappaCryptoWallet.values()) if (v[0].endsWith("_PC") || v[0].endsWith("_SC") && !v[33].equals("S")) contano.add(v[CommissioniCollegate.CAMPO]);
                int scollegate = 0;
                for (String[] v : MappaCryptoWallet.values()) if (CommissioniCollegate.isCommissione(v) && !contano.contains(v[CommissioniCollegate.CAMPO])) {
                    v[CommissioniCollegate.CAMPO] = "";
                    scollegate++;
                }
                assertTrue(scollegate > 100 && scollegate < 350, "" + scollegate);
                calcola(SEMPRE);
                assertEquals(plus(), soloScambi, senza + ", " + separati);
                assertTrue(MappaCryptoWallet.values().stream().filter(v -> DeduzioneCommissioni.Dedotte(v).signum() != 0).count() > 50);
            }
    }

    /** La frase del PDF dice sempre di quali commissioni si parla. */
    @Test
    void laFraseDelPdf() {
        assertEquals("Le commissioni di acquisti, vendite e scambi sono dedotte dalla plusvalenza (sempre)", DeduzioneCommissioni.FraseNellaStampa("sempre"));
        assertEquals("Le commissioni di acquisti, vendite e scambi e quelle dei trasferimenti sono dedotte dalla plusvalenza (solo fino al 2022)", DeduzioneCommissioni.FraseNellaStampa("solo fino al 2022, trasferimenti compresi"));
        assertEquals("Le commissioni degli scambi che non generano plusvalenza sono dedotte dalla plusvalenza di quando esce la moneta ricevuta",
                DeduzioneCommissioni.FraseNellaStampa("quelle degli scambi senza plusvalenza"));
        assertEquals("Le commissioni degli scambi che non generano plusvalenza e quelle dei trasferimenti sono dedotte dalla plusvalenza di quando esce la moneta ricevuta o spostata",
                DeduzioneCommissioni.FraseNellaStampa("quelle degli scambi senza plusvalenza, trasferimenti compresi"));
    }
}
