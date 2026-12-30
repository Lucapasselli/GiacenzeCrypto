package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static com.giacenzecrypto.giacenze_crypto.Principale.MappaCryptoWallet;
import static org.junit.jupiter.api.Assertions.*;

/** Il costo unico negli scambi con più monete ({@link ScambiMultipli}), su movimenti inventati. */
class ScambiMultipliTest {

    private static final String COMMISSIONI = "Plusvalenze_NoPlusvalenzeCommissioni";

    @TempDir
    static Path tempDir;
    private static int checkpoint;

    @BeforeAll
    static void apre() {
        VarStatiche.setWorkingDirectory(tempDir + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
        VarCondivise.CompilaMappaChain();
        checkpoint = Calcoli_PlusvalenzeNew.MOVIMENTI_PER_CHECKPOINT;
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
        Principale.Mappa_EMoney.put("EURC", "2023-01-01");
        DatabaseH2.Mappa_Wallet_Gruppo.clear();
        for (String o : List.of(ScambiMultipli.OPZIONE, "PlusXWallet", COMMISSIONI, "Plusvalenze_ScambiSempreRilevanti", "Plusvalenze_Pre2023ScambiRilevanti", DeduzioneCommissioni.OPZIONE_TRASFERIMENTI))
            DatabaseH2.Pers_Opzioni_Scrivi(o, "NO");
        DatabaseH2.Pers_Opzioni_Scrivi(DeduzioneCommissioni.OPZIONE, DeduzioneCommissioni.MAI);
        Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
    }

    @AfterEach
    void pulisce() {
        prepara();
        Principale.Mappa_EMoney.clear();
        Calcoli_PlusvalenzeNew.ImpostaDettagliLifoCompleti(false);
        Calcoli_PlusvalenzeNew.MOVIMENTI_PER_CHECKPOINT = checkpoint;
    }

    /** @param posto il terzo e il quarto pezzo dell'ID, {@code 001_001} */
    private static String[] riga(String giorno, String posto, String cat, String esce, String qtaE, String entra, String qtaI, String euro) {
        String[] m = new String[Importazioni.ColonneTabella];
        Arrays.fill(m, "");
        m[0] = giorno.replace("-", "") + "100000_Uno_" + posto + "_" + cat;
        m[1] = giorno + " 10:00";
        m[3] = "Uno";
        m[4] = "Principale";
        m[5] = switch (cat) {
            case "CM" -> "COMMISSIONI";
            case "AC" -> "ACQUISTO CRYPTO";
            case "VC" -> "VENDITA CRYPTO";
            case "SC" -> "SCAMBIO CRYPTO";
            default -> "PRELIEVO CRYPTO";
        };
        m[8] = esce;
        m[9] = esce.isEmpty() ? "" : esce.equals("EUR") ? "FIAT" : "Crypto";
        m[10] = qtaE;
        m[11] = entra;
        m[12] = entra.isEmpty() ? "" : entra.equals("EUR") ? "FIAT" : "Crypto";
        m[13] = qtaI;
        m[15] = euro;
        m[22] = "A";
        m[32] = "SI";
        MappaCryptoWallet.put(m[0], m);
        return m;
    }

    private static String[] riga(String giorno, String cat, String esce, String qtaE, String entra, String qtaI, String euro) {
        return riga(giorno, "001_001", cat, esce, qtaE, entra, qtaI, euro);
    }

    private static void calcola(boolean unico) {
        DatabaseH2.Pers_Opzioni_Scrivi(ScambiMultipli.OPZIONE, unico ? "SI" : "NO");
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
    }

    private static void uguale(String atteso, String trovato, String che) {
        assertEquals(0, new BigDecimal(atteso).compareTo(new BigDecimal(trovato)), che + ": atteso " + atteso + ", trovato " + trovato);
    }

    private static void uguale(String atteso, BigDecimal b) {
        uguale(atteso, b.setScale(6, RoundingMode.HALF_UP).toPlainString(), "");
    }

    /** Costo che esce, costo che entra e plusvalenza. */
    private static void costi(String[] v, String esce, String entra, String plus) {
        uguale(esce, v[16], "esce " + v[0]);
        if (entra != null) uguale(entra, v[17], "entra " + v[0]);
        uguale(plus, v[19], "plusvalenza " + v[0]);
    }

    private static BigDecimal plusvalenze() {
        return MappaCryptoWallet.values().stream().filter(v -> "S".equals(v[33])).map(v -> new BigDecimal(v[19])).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    // ------------------------------------------------------------------------------------------------ gli esempi con cui si è deciso

    /** BTC da 500 e ETH da 300 danno 10 SOL: ognuno costa 80, qualunque riga venga prima. */
    @Test
    void piuMoneteInUna() {
        for (boolean primaBtc : new boolean[] {true, false}) {
            prepara();
            riga("2023-01-10", "AC", "EUR", "-500", "BTC", "0.02", "500.00");
            riga("2023-01-11", "AC", "EUR", "-300", "ETH", "0.2", "300.00");
            String[] b = riga("2024-05-10", primaBtc ? "001_001" : "002_001", "SC", "BTC", "-0.02", "SOL", "7.5", "1500.00"), e = riga("2024-05-10", primaBtc ? "002_001" : "001_001", "SC", "ETH", "-0.2", "SOL", "2.5", "500.00");
            String[] v1 = riga("2025-02-10", "VC", "SOL", "-2.5", "EUR", "500", "500.00"), v2 = riga("2025-06-10", "VC", "SOL", "-7.5", "EUR", "1500", "1500.00");
            calcola(false);
            costi(b, "500", "500", "0");
            costi(e, "300", "300", "0");
            costi(v1, primaBtc ? "300" : "166.67", null, primaBtc ? "200" : "333.33");
            uguale("1200", plusvalenze());
            calcola(true);
            costi(b, "500", "600", "0");
            costi(e, "300", "200", "0");
            costi(v1, "200", null, "300");
            costi(v2, "600", null, "900");
            uguale("1200", plusvalenze());
            calcola(false);
            costi(b, "500", "500", "0");
        }
    }

    /** Un errore a metà dello scambio, poi l'opzione spenta: la divisione rimasta in memoria non deve servire a nessuno. */
    @Test
    void unErroreAMetaNonLasciaCostiDivisi() {
        riga("2023-01-10", "AC", "EUR", "-100", "UNI", "1", "100.00");
        riga("2023-01-11", "AC", "EUR", "-300", "UNI", "1", "300.00");
        String[] a = riga("2024-05-10", "001_001", "SC", "UNI", "-1", "SOL", "1", "500.00"), b = riga("2024-05-10", "002_001", "SC", "UNI", "-1", "ETH", "1", "500.00");
        calcola(false);
        costi(a, "300", "300", "0");
        costi(b, "100", "100", "0");
        String campo = b[38];
        b[38] = null;
        assertThrows(RuntimeException.class, () -> calcola(true));
        b[38] = campo;
        calcola(false);
        costi(a, "300", "300", "0");
        costi(b, "100", "100", "0");
        calcola(true);
        costi(a, "200", "200", "0");
        costi(b, "200", "200", "0");
    }

    /** Due LP da 500 e da 1.500 danno ETH e DAI: a ognuno va metà del costo, non il lotto che capita. */
    @Test
    void unaMonetaInPiuDUna() {
        riga("2023-01-10", "AC", "EUR", "-500", "LP", "1", "500.00");
        riga("2023-03-10", "AC", "EUR", "-1500", "LP", "1", "1500.00");
        String[] dai = riga("2024-05-10", "001_001", "SC", "LP", "-1", "DAI", "2000", "2000.00"), eth = riga("2024-05-10", "002_001", "SC", "LP", "-1", "ETH", "1", "2000.00");
        String[] v1 = riga("2025-02-10", "VC", "DAI", "-2000", "EUR", "2000", "2000.00"), v2 = riga("2025-06-10", "VC", "ETH", "-1", "EUR", "2500", "2500.00");
        calcola(false);
        costi(dai, "1500", "1500", "0");
        costi(v1, "1500", null, "500");
        costi(v2, "500", null, "2000");
        calcola(true);
        costi(dai, "1000", "1000", "0");
        costi(eth, "1000", "1000", "0");
        costi(v1, "1000", null, "1000");
        costi(v2, "1000", null, "1500");
    }

    /** Una delle monete ricevute è un E-Money token: la sua riga realizza, l'altra no. */
    @Test
    void unaRigaRealizzaELAltraNo() {
        riga("2023-01-10", "AC", "EUR", "-500", "LP", "1", "500.00");
        riga("2023-03-10", "AC", "EUR", "-1500", "LP", "1", "1500.00");
        String[] eth = riga("2024-05-10", "001_001", "SC", "LP", "-1", "ETH", "1", "2000.00"), eurc = riga("2024-05-10", "002_001", "SC", "LP", "-1", "EURC", "2000", "2000.00");
        String[] vendita = riga("2025-06-10", "VC", "ETH", "-1", "EUR", "2500", "2500.00");
        calcola(false);
        costi(eurc, "500", "2000", "1500");
        costi(vendita, "1500", null, "1000");
        calcola(true);
        costi(eth, "1000", "1000", "0");
        costi(eurc, "1000", "2000", "1000");
        costi(vendita, "1000", null, "1500");
        assertEquals(0, Principale_QuadraturaCessioni.CalcolaAnno("2024").nonQuadrano);
        assertEquals(0, Principale_QuadraturaCessioni.CalcolaAnno("2025").nonQuadrano);
    }

    /** ETH costato 1.000 e 2.000 EURC danno due LP: i 3.000 euro si dividono, anche se una riga ha realizzato e l'altra no. */
    @Test
    void ancheConUnaMonetaCheRealizzaFraLeCedute() {
        riga("2023-01-10", "AC", "EUR", "-1000", "ETH", "1", "1000.00");
        riga("2023-03-10", "AC", "EUR", "-2000", "EURC", "2000", "2000.00");
        String[] a = riga("2024-05-10", "001_001", "SC", "ETH", "-1", "LP", "1", "2000.00"), b = riga("2024-05-10", "002_001", "SC", "EURC", "-2000", "LP", "1", "2000.00");
        String[] v1 = riga("2025-02-10", "VC", "LP", "-1", "EUR", "2200", "2200.00"), v2 = riga("2025-06-10", "VC", "LP", "-1", "EUR", "2200", "2200.00");
        calcola(true);
        costi(a, "1000", "1500", "0");
        costi(b, "2000", "1500", "0");
        costi(v1, "1500", null, "700");
        costi(v2, "1500", null, "700");
        assertEquals("Ha più monete, quindi è diviso in 2 righe.\nOgni unità ha lo stesso costo.", Principale_ScambiMultipliVista.Frase(a));
        assertTrue(Principale_TransazioniVista.Conto(b).fatti().stream().anyMatch(f -> f.titolo().equals("È uno scambio con più monete")));
    }

    private static List<String> testi(List<String[]> l) {
        return l.stream().map(r -> String.join(" ", r).replace('\u00a0', ' ')).toList();
    }

    private static List<String> conto(Principale_ScambiMultipliVista.Costo k) {
        List<String> l = new ArrayList<>();
        for (Principale_TransazioniVista.Riga r : k.conto()) l.add((r.nome() + " " + r.valore()).replace('\u00a0', ' '));
        l.add((k.questa().nome() + " " + k.questa().valore()).replace('\u00a0', ' '));
        return l;
    }

    /** Il costo di una riga viene anche dalle altre monete dello scambio: si dicono i lotti di tutte, il totale e come si divide. */
    @Test
    void daDoveVieneIlCosto() {
        riga("2023-01-10", "AC", "EUR", "-500", "UNI", "60", "500.00");
        riga("2023-02-10", "AC", "EUR", "-500", "UNI", "40", "500.00");
        riga("2023-03-10", "AC", "EUR", "-2000", "AAVE", "10", "2000.00");
        String[] a = riga("2024-05-10", "001_001", "SC", "UNI", "-100", "LP", "1", "2200.00"), b = riga("2024-05-10", "002_001", "SC", "AAVE", "-10", "LP", "1", "2200.00");
        String[] c = riga("2025-05-10", "001_001", "SC", "LP", "-0.5", "UNI", "50", "1100.00"), d = riga("2025-05-10", "002_001", "SC", "LP", "-0.5", "AAVE", "5", "1100.00"), sola = riga("2025-06-10", "VC", "LP", "-1", "EUR", "2500", "2500.00");
        calcola(true);
        Principale_ScambiMultipliVista.Costo k = Principale_ScambiMultipliVista.Costo(a, 6);
        assertEquals(List.of("10/02/2023 40 UNI 500,00 €", "10/01/2023 60 UNI 500,00 €", "10/03/2023 10 AAVE 2.000,00 €"), testi(k.escono()));
        assertEquals(List.of("2 LP 1.500,00 € 3.000,00 €"), testi(k.entrano()));
        assertEquals(List.of("Costo di tutto lo scambio 3.000,00 €", "In questa riga, 1 LP 1.500,00 €"), conto(k));
        //troppi lotti: una riga per moneta, o quelli della prima nasconderebbero le altre
        k = Principale_ScambiMultipliVista.Costo(b, 2);
        assertEquals(List.of("100 UNI 2 1.000,00 €", "10 AAVE 1 2.000,00 €"), testi(k.escono()));
        assertEquals("Lotti", k.testaEscono()[1]);
        //una moneta in più d'una: il lotto è uno, anche se ogni riga ne ha metà
        k = Principale_ScambiMultipliVista.Costo(d, 6);
        assertEquals(List.of("10/05/2024 1 LP 1.500,00 €"), testi(k.escono()));
        assertEquals(List.of("50 UNI 15,00 € 750,00 €", "5 AAVE 150,00 € 750,00 €"), testi(k.entrano()));
        assertEquals("Da dove viene il costo", Principale_TransazioniVista.Conto(c).titolo());
        assertNull(Principale_ScambiMultipliVista.Costo(sola, 6));
        assertEquals("", Principale_ScambiMultipliVista.Frase(sola));
        //spenta: lo scambio è lo stesso, ma ogni riga ha i suoi lotti e basta
        calcola(false);
        assertNull(Principale_ScambiMultipliVista.Costo(a, 6));
        var spenta = Principale_TransazioniVista.Conto(a);
        assertEquals("Perché non c'è plusvalenza", spenta.titolo());
        assertEquals("Ha più monete, quindi è diviso in 2 righe.\nOgnuna tiene il costo dei suoi lotti.\nIl costo di carico, 1.000,00 €, passa da UNI a LP.", spenta.fatti().get(0).testo().replace('\u00a0', ' '));
        assertTrue(spenta.lotti());
    }

    /** La parte che realizza entra al suo valore: la differenza è la sua plusvalenza, più le commissioni che le si sono tolte. */
    @Test
    void ilCostoConUnaParteCheRealizza() {
        riga("2023-01-10", "AC", "EUR", "-1000", "ETH", "1", "1000.00");
        riga("2023-01-11", "AC", "EUR", "-10", "BNB", "0.1", "10.00");
        riga("2023-03-10", "AC", "EUR", "-1900", "EURC", "2000", "1900.00");
        String[] a = riga("2024-05-10", "001_001", "SC", "ETH", "-1", "LP", "1", "2000.00"), b = riga("2024-05-10", "002_001", "SC", "EURC", "-2000", "LP", "1", "2000.00");
        calcola(true);
        for (String[] v : List.of(a, b))
            assertEquals(List.of("Costo di quello che esce 2.900,00 €", "Plusvalenza dello scambio 100,00 €", "Costo di quello che entra 3.000,00 €", "In questa riga, 1 LP 1.500,00 €"), conto(Principale_ScambiMultipliVista.Costo(v, 6)));
        String[] f = riga("2024-05-10", "003_001", "CM", "BNB", "-0.1", "", "", "10.00");
        CommissioniCollegate.Collega(b, f);
        DatabaseH2.Pers_Opzioni_Scrivi(DeduzioneCommissioni.OPZIONE, DeduzioneCommissioni.SEMPRE);
        calcola(true);
        assertEquals(List.of("Costo di quello che esce 2.900,00 €", "Plusvalenza dello scambio 90,00 €", "Commissioni dedotte 10,00 €", "Costo di quello che entra 3.000,00 €", "In questa riga, 1 LP 1.500,00 €"), conto(Principale_ScambiMultipliVista.Costo(a, 6)));
    }

    /** Una valuta non ha lotti: se esce porta quello che vale, se entra il costo di quella parte serve alla plusvalenza e non passa a niente. */
    @Test
    void ilCostoConUnaValuta() {
        riga("2023-01-10", "AC", "EUR", "-100", "ETH", "1", "100.00");
        String[] a = riga("2024-05-10", "001_001", "AC", "EUR", "-1000", "SOL", "5", "1000.00");
        riga("2024-05-10", "002_001", "SC", "ETH", "-1", "SOL", "5", "1000.00");
        calcola(true);
        Principale_ScambiMultipliVista.Costo k = Principale_ScambiMultipliVista.Costo(a, 6);
        assertEquals(List.of("valuta 1.000,00 € 1.000,00 €", "10/01/2023 1 ETH 100,00 €"), testi(k.escono()));
        assertEquals(List.of("Costo di tutto lo scambio 1.100,00 €", "In questa riga, 5 SOL 550,00 €"), conto(k));
        String[] v = riga("2025-05-10", "001_001", "VC", "SOL", "-5", "EUR", "900", "900.00");
        riga("2025-05-10", "002_001", "SC", "SOL", "-5", "BTC", "0.01", "900.00");
        calcola(true);
        k = Principale_ScambiMultipliVista.Costo(v, 6);
        assertEquals(List.of("900,00 € - 550,00 €", "0,01 BTC 55.000,00 € 550,00 €"), testi(k.entrano()));
        assertEquals("Costo di tutto lo scambio 1.100,00 €", conto(k).get(0));
    }

    /** Quello che scrive la tabella, anche con l'opzione spenta. */
    @Test
    void comeSiDiceInTabella() {
        String[] a = riga("2024-05-10", "001_001", "SC", "UNI", "-100", "LP", "1", "2200.00"), b = riga("2024-05-10", "002_001", "SC", "AAVE", "-10.123456789", "LP", "1", "2200.00"), altra = riga("2024-05-11", "SC", "UNI", "-1", "BTC", "0.01", "10.00");
        List<String[]> l = ScambiMultipli.Insieme(a);
        assertEquals(2, l.size());
        assertNull(ScambiMultipli.Insieme(altra));
        assertEquals(java.util.Set.of(a[0], b[0]), ScambiMultipli.DellArchivio().keySet());
        assertEquals("100 UNI + 10,1235 AAVE per 2 LP", Principale_ScambiMultipliVista.Titolo(l, true));
        assertEquals("100 UNI + 10,123456789 AAVE per 2 LP", Principale_ScambiMultipliVista.Titolo(l, false));
        assertEquals("parte 2 di 2", Principale_ScambiMultipliVista.Parte(l, a[0]), "in tabella le più recenti stanno sopra");
        assertEquals("di 2 LP", Principale_ScambiMultipliVista.InTutto(l, a, false, true));
        assertEquals("", Principale_ScambiMultipliVista.InTutto(l, a, true, true), "gli UNI stanno tutti su questa riga");
        assertEquals("4.400,00 €", Principale_ScambiMultipliVista.Totale(l, 15).testo().replace('\u00a0', ' '));
        assertEquals("", Principale_ScambiMultipliVista.Totale(l, 17).testo(), "non ancora calcolato");
        assertEquals("", Principale_ScambiMultipliVista.Totale(l, 13).testo());
        b[15] = "0.00";
        b[32] = "NO";
        assertEquals("n.d.", Principale_ScambiMultipliVista.Totale(l, 15).testo(), "con un prezzo che manca la somma non è un totale");
        //un token può chiamarsi come vuole
        a[11] = b[11] = "<b>LP";
        assertTrue(Principale_ScambiMultipliVista.Suggerimento(a).contains("&lt;b&gt;LP"));
    }

    /** Metà in euro e metà in cripto: l'acquisto e lo scambio fanno entrare la stessa moneta, e il costo è uno. */
    @Test
    void ancheConGliEuroFraLeMoneteCedute() {
        riga("2023-01-10", "AC", "EUR", "-100", "ETH", "1", "100.00");
        String[] a = riga("2024-05-10", "001_001", "AC", "EUR", "-1000", "SOL", "5", "1000.00"), b = riga("2024-05-10", "002_001", "SC", "ETH", "-1", "SOL", "5", "1000.00");
        calcola(true);
        uguale("550", a[17], "SOL");
        uguale("550", b[17], "SOL");
    }

    /** Manca una parte degli acquisti: manca in proporzione su ogni riga, e non solo sull'ultima. */
    @Test
    void seMancaUnaParteDegliAcquisti() {
        riga("2023-01-10", "AC", "EUR", "-500", "LP", "1", "500.00");
        String[] a = riga("2024-05-10", "001_001", "SC", "LP", "-1", "DAI", "2000", "2000.00"), b = riga("2024-05-10", "002_001", "SC", "LP", "-1", "ETH", "1", "2000.00");
        calcola(true);
        costi(a, "250", "250", "0");
        costi(b, "250", "250", "0");
        assertTrue(a[38].contains("A") && b[38].contains("A"));
        uguale("0.5", new BigDecimal(JTableConTooltipIcone.RecuperaQtaMancante(a[0])).abs());
        calcola(false);
        assertFalse(a[38].contains("A"));
        assertTrue(b[38].contains("A"));
    }

    // ------------------------------------------------------------------------------------------------ quali righe

    private static int trovati() {
        return ScambiMultipli.Trova(MappaCryptoWallet.values()).size();
    }

    @Test
    void qualiRigheSonoUnoScambioSolo() {
        //due ordini diversi nello stesso secondo: chi cerca un ID libero aumenta il quarto campo
        riga("2024-01-01", "001_001", "SC", "AAA", "-1", "XXX", "1", "10.00");
        riga("2024-01-01", "001_002", "SC", "BBB", "-1", "XXX", "1", "10.00");
        riga("2024-01-01", "001_003", "SC", "CCC", "-1", "XXX", "1", "10.00");
        assertEquals(0, trovati());
        //due scambi divisi, nello stesso secondo: ognuno per conto suo
        riga("2024-01-02", "001_001", "SC", "AAA", "-1", "XXX", "1", "10.00");
        riga("2024-01-02", "002_001", "SC", "BBB", "-1", "XXX", "1", "10.00");
        riga("2024-01-02", "001_002", "SC", "AAA", "-1", "XXX", "1", "10.00");
        riga("2024-01-02", "002_002", "SC", "BBB", "-1", "XXX", "1", "10.00");
        assertEquals(2, trovati());
        //la numerazione delle prime versioni
        riga("2024-01-03", "2_1", "SC", "AAA", "-1", "XXX", "1", "10.00");
        riga("2024-01-03", "2_2", "SC", "BBB", "-1", "XXX", "1", "10.00");
        assertEquals(3, trovati());
        //due per due: c'è ogni coppia, e senza una non è più uno scambio diviso dal programma
        riga("2024-01-04", "001_001", "SC", "AAA", "-1", "XXX", "1", "10.00");
        riga("2024-01-04", "002_001", "SC", "BBB", "-1", "XXX", "1", "10.00");
        riga("2024-01-04", "003_001", "SC", "AAA", "-1", "YYY", "1", "10.00");
        String[] ultima = riga("2024-01-04", "004_001", "SC", "BBB", "-1", "YYY", "1", "10.00");
        assertEquals(4, trovati());
        MappaCryptoWallet.remove(ultima[0]);
        assertEquals(3, trovati());
        //in euro ogni cripto ha già il suo costo
        riga("2024-01-05", "001_001", "VC", "AAA", "-1", "EUR", "10", "10.00");
        riga("2024-01-05", "002_001", "VC", "BBB", "-1", "EUR", "10", "10.00");
        riga("2024-01-06", "001_001", "AC", "EUR", "-10", "AAA", "1", "10.00");
        riga("2024-01-06", "002_001", "AC", "EUR", "-10", "BBB", "1", "10.00");
        assertEquals(3, trovati());
        //le righe di una procedura di fallimento e quelle generate dalla classificazione restano come sono
        for (int i = 1; i < 3; i++) riga("2024-01-07", "00" + i + "_001", "SC", i == 1 ? "AAA" : "BBB", "-1", "XXX", "1", "10.00")[GruppoOperazione.CAMPO] = "FALL-prova";
        for (int i = 1; i < 3; i++) riga("2024-01-08", "00" + i + "_001", "SC", i == 1 ? "AAA" : "BBB", "-1", "XXX", "1", "10.00")[22] = "AU";
        assertEquals(3, trovati());
        assertEquals("Nei tuoi movimenti ce ne sono 3.", ScambiMultipli.Quanti());
    }

    private static Moneta moneta(String nome, String qta, String euro) {
        Moneta m = new Moneta();
        m.InserisciValori(nome, qta, "", "Crypto");
        m.SetPrezzo(euro);
        return m;
    }

    /** Le righe scritte davvero dalle importazioni, su un wallet e su un exchange: se cambia la numerazione, qui si vede. */
    @Test
    void siRiconosconoLeRigheDelleImportazioni() {
        TransazioneDefi t = new TransazioneDefi();
        t.InserisciMoneteCEX(moneta("AAA", "-1", "30"), "Principale", "Convert", "1");
        t.InserisciMoneteCEX(moneta("BBB", "-2", "10"), "Principale", "Convert", "2");
        t.InserisciMoneteCEX(moneta("CCC", "4", "40"), "Principale", "Convert", "3");
        List<String[]> cex = Importazioni.RitornaScambi(t, "2024-05-10 10:00:00", "Prova", null);
        assertEquals(2, cex.size());
        assertEquals(1, ScambiMultipli.Trova(cex).size());
        assertEquals(List.of("3", "1"), cex.stream().map(v -> new BigDecimal(v[13]).stripTrailingZeros().toPlainString()).toList(), "divise in base al valore");

        String wallet = "0x1111111111111111111111111111111111111111", altro = "0x2222222222222222222222222222222222222222";
        t = new TransazioneDefi();
        t.Rete = "ETH";
        t.Wallet = wallet;
        t.HashTransazione = "0x" + "ab".repeat(32);
        t.TimeStamp = "1715328000";
        t.Blocco = "1";
        t.TipoTransazione = "burn";
        String[] indirizzi = {"0x" + "a1".repeat(20), "0x" + "a2".repeat(20), "0x" + "a3".repeat(20)};
        t.InserisciMonete("LP", "LP", indirizzi[0], altro, "-2", "Crypto");
        t.InserisciMonete("AAA", "AAA", indirizzi[1], altro, "1", "Crypto");
        t.InserisciMonete("BBB", "BBB", indirizzi[2], altro, "1", "Crypto");
        List<String[]> defi = t.RitornaRigheTabella();
        assertEquals(2, defi.stream().filter(v -> v[0].endsWith("_SC")).count());
        assertEquals(1, ScambiMultipli.Trova(defi).size());
    }

    /** L'opzione si scrive solo negli anni in cui conta, e da sola non fa risultare diversa una dichiarazione. */
    @Test
    void dichiarazioni() {
        riga("2023-01-10", "AC", "EUR", "-500", "BTC", "0.02", "500.00");
        assertEquals("Nei tuoi movimenti non ci sono scambi con più monete.", ScambiMultipli.Quanti());
        riga("2024-05-10", "001_001", "SC", "BTC", "-0.01", "SOL", "7.5", "1500.00");
        riga("2024-05-10", "002_001", "SC", "ETH", "-0.2", "SOL", "2.5", "500.00");
        String voce = Principale_RT_Opzioni.SCAMBI_MULTIPLI;
        assertFalse(Principale_RT_Opzioni.Archivio(2024).containsKey(voce));
        calcola(true);
        assertFalse(Principale_RT_Opzioni.Archivio(2023).containsKey(voce));
        assertTrue(Principale_RT_Opzioni.Archivio(2024).containsKey(voce) && Principale_RT_Opzioni.Archivio(2025).containsKey(voce), "vale anche per chi vende dopo");
        assertTrue(Principale_RT_Opzioni.Frasi(2025).get(0).contains("ogni unità ha lo stesso costo di carico"));
        assertTrue(Dichiarazioni.OPZIONI_SOLO_CON_I_VALORI.contains(voce));
        Dichiarazioni.Dichiarazione d = new Dichiarazioni.Dichiarazione();
        d.Fam = Dichiarazioni.Famiglia.RT;
        d.Anno = "2025";
        assertEquals(Principale_OpzioniVista.NON_SCRITTA, Principale_OpzioniVista.Archiviata(ScambiMultipli.OPZIONE, d));
        d.Opzioni.put(voce, Principale_RT_Opzioni.COSTO_UNICO);
        assertEquals("accesa", Principale_OpzioniVista.Archiviata(ScambiMultipli.OPZIONE, d));
    }

    // ------------------------------------------------------------------------------------------------ le commissioni

    /** Quello che portano le monete cedute, e la commissione dello scambio, si dividono fra tutte le unità ricevute. Prima, in mezzo o dopo le sue righe è lo stesso. */
    @Test
    void leCommissioni() {
        for (String senza : List.of("NO", "SI")) {
            for (int posto = 0; posto < 3; posto++) {
                prepara();
                DatabaseH2.Pers_Opzioni_Scrivi(COMMISSIONI, senza);
                DatabaseH2.Pers_Opzioni_Scrivi(DeduzioneCommissioni.OPZIONE, DeduzioneCommissioni.SEMPRE);
                String che = "senza plusvalenza " + senza + ", posto " + posto;
                String[] acquisto = riga("2023-01-10", "AC", "EUR", "-500", "BTC", "0.02", "500.00"), feeAcquisto = riga("2023-01-10", "CM", "EUR", "-10", "", "", "10.00");
                CommissioniCollegate.Collega(acquisto, feeAcquisto);
                riga("2023-01-11", "AC", "EUR", "-300", "ETH", "0.2", "300.00");
                riga("2023-01-12", "AC", "EUR", "-5", "GAS", "1", "5.00");
                String[] b = riga("2024-05-10", "001_001", "SC", "BTC", "-0.02", "SOL", "7.5", "1500.00"), e = riga("2024-05-10", "002_001", "SC", "ETH", "-0.2", "SOL", "2.5", "500.00");
                String[] fee = riga("2024-05-10", posto == 0 ? "000_001" : posto == 1 ? "001_002" : "003_001", "CM", "GAS", "-1", "", "", "5.00");
                fee[CommissioniCollegate.CAMPO] = b[CommissioniCollegate.CAMPO] = e[CommissioniCollegate.CAMPO] = "k";
                String[] v1 = riga("2025-02-10", "VC", "SOL", "-2.5", "EUR", "500", "500.00"), v2 = riga("2025-06-10", "VC", "SOL", "-7.5", "EUR", "1500", "1500.00");
                calcola(true);
                //di 15 euro di commissioni un quarto va ai primi 2,5 SOL venduti
                uguale("296.25", v1[19], che);
                uguale("888.75", v2[19], che);
                for (String[] v : List.of(v1, v2)) {
                    List<OrigineCommissioni.Voce> l = OrigineCommissioni.Di(List.<String[]>of(v));
                    assertEquals(2, l.size(), che);
                    assertEquals(0, DeduzioneCommissioni.Dedotte(v).compareTo(OrigineCommissioni.Totale(l)), che);
                }
                uguale("2.5", OrigineCommissioni.Di(List.<String[]>of(v1)).get(0).tolta());
                for (String[] c : List.of(feeAcquisto, fee)) {
                    OrigineCommissioni.Percorso p = OrigineCommissioni.DoveVa(c[0]);
                    assertEquals(0, p.pagata().compareTo(p.Totale(OrigineCommissioni.Esito.DEDOTTA).setScale(6, RoundingMode.HALF_UP)), che);
                }
                MappaCryptoWallet.remove(v2[0]);
                calcola(true);
                uguale("7.5", OrigineCommissioni.DoveVa(feeAcquisto[0]).Totale(OrigineCommissioni.Esito.ANCORA));
                uguale("3.75", OrigineCommissioni.DoveVa(fee[0]).Totale(OrigineCommissioni.Esito.ANCORA));
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ un archivio a caso

    private static final String[] MONETE = {"AAA", "BBB", "CCC", "DDD", "EURC"};

    /** Acquisti, vendite, scambi semplici e con più monete, con la commissione prima, in mezzo o dopo le righe dello scambio. */
    private static List<String[]> archivio(long seme, int quanti) {
        Random caso = new Random(seme);
        List<String[]> fee = new ArrayList<>();
        for (int i = 0; i < quanti; i++) {
            String giorno = java.time.LocalDate.of(2021, 1, 1).plusDays(i * 3L).toString(), k = "g" + i;
            List<String> m = new ArrayList<>(List.of(MONETE));
            java.util.Collections.shuffle(m, caso);
            List<String[]> op = new ArrayList<>();
            int che = i < 10 ? 0 : caso.nextInt(6);
            if (che == 0) op.add(riga(giorno, "AC", "EUR", "-100", MONETE[i % 5], "" + (10 + caso.nextInt(20)), euro(caso)));
            else if (che == 1) op.add(riga(giorno, "VC", m.get(0), "-" + qta(caso), "EUR", "50", euro(caso)));
            else if (che == 2) op.add(riga(giorno, "SC", m.get(0), "-" + qta(caso), m.get(1), qta(caso), euro(caso)));
            else {
                int cedute = che == 3 ? 2 : che == 4 ? 1 : 2, ricevute = che == 3 ? 1 : 2, n = 0;
                for (int e = 0; e < ricevute; e++) for (int u = 0; u < cedute; u++)
                    op.add(riga(giorno, String.format("%03d_001", ++n), "SC", m.get(u), "-" + qta(caso), m.get(2 + e), qta(caso), euro(caso)));
            }
            String moneta = caso.nextInt(3) == 0 ? "EUR" : m.get(0);
            String[] f = riga(giorno, List.of("000_001", "001_002", "009_001").get(caso.nextInt(3)), "CM", moneta, "-0.05", "", "", "1." + (10 + caso.nextInt(80)));
            f[CommissioniCollegate.CAMPO] = k;
            op.forEach(v -> v[CommissioniCollegate.CAMPO] = k);
            fee.add(f);
        }
        return fee;
    }

    private static String qta(Random caso) {
        return new BigDecimal(0.5 + caso.nextDouble() * 3).setScale(4, RoundingMode.HALF_UP).toPlainString();
    }

    private static String euro(Random caso) {
        return new BigDecimal(10 + caso.nextDouble() * 300).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static Map<String, String> foto() {
        Map<String, String> m = new TreeMap<>();
        MappaCryptoWallet.forEach((k, v) -> m.put(k, v[16] + "|" + v[17] + "|" + v[19] + "|" + v[33] + "|" + v[38]));
        return m;
    }

    /** Euro entrati nelle pile meno quelli usciti: il costo di quello che resta. */
    private static BigDecimal rimasto() {
        BigDecimal t = BigDecimal.ZERO;
        for (String[] v : MappaCryptoWallet.values()) {
            if (v[12].equals("Crypto")) t = t.add(new BigDecimal(v[17]));
            if (v[9].equals("Crypto")) t = t.subtract(new BigDecimal(v[16]));
        }
        return t;
    }

    /** Non si perde niente, ogni unità costa uguale, e i lotti di ogni cessione quadrano. */
    @Test
    void ilCostoSiDivideSenzaPerderne() {
        archivio(7, 400);
        calcola(false);
        BigDecimal prima = plusvalenze().subtract(rimasto());
        Map<String, String> senza = foto();
        calcola(true);
        assertNotEquals(senza, foto());
        assertEquals(0, prima.compareTo(plusvalenze().subtract(rimasto())), "quello che cambia nelle plusvalenze resta nel costo delle monete");
        int scambi = 0;
        for (List<String[]> l : ScambiMultipli.Trova(MappaCryptoWallet.values())) {
            scambi++;
            for (int[] c : new int[][] {{8, 10, 16}, {11, 13, 17}}) {
                Map<String, List<String[]>> m = new HashMap<>();
                for (String[] v : l) m.computeIfAbsent(v[c[0]], k -> new ArrayList<>()).add(v);
                for (List<String[]> x : m.values()) {
                    double q = x.stream().mapToDouble(v -> Math.abs(Double.parseDouble(v[c[1]]))).sum(), costo = x.stream().mapToDouble(v -> Double.parseDouble(v[c[2]])).sum();
                    for (String[] v : x) assertEquals(costo * Math.abs(Double.parseDouble(v[c[1]])) / q, Double.parseDouble(v[c[2]]), 0.0151, v[0]);
                }
            }
        }
        assertTrue(scambi > 150, "" + scambi);
        for (int a = 2021; a <= 2024; a++) assertEquals(0, Principale_QuadraturaCessioni.CalcolaAnno("" + a).nonQuadrano, "" + a);
        calcola(false);
        assertEquals(senza, foto(), "spegnendola torna tutto com'era");
    }

    /** Rifare i calcoli da dove è cambiato dà gli stessi numeri che rifarli tutti, anche ripartendo ogni pochi movimenti. */
    @Test
    void ricalcoloIncrementale() {
        for (String senza : List.of("NO", "SI")) for (int ogni : new int[] {1, 5, 5000}) {
            prepara();
            DatabaseH2.Pers_Opzioni_Scrivi(COMMISSIONI, senza);
            DatabaseH2.Pers_Opzioni_Scrivi(DeduzioneCommissioni.OPZIONE, DeduzioneCommissioni.SEMPRE);
            Calcoli_PlusvalenzeNew.MOVIMENTI_PER_CHECKPOINT = ogni;
            archivio(11, 200);
            calcola(true);
            calcola(true);
            Random caso = new Random(3);
            for (int giro = 0; giro < 24; giro++) {
                List<String> id = new ArrayList<>(MappaCryptoWallet.keySet());
                String[] v = MappaCryptoWallet.get(id.get(id.size() / 3 + caso.nextInt(id.size() * 2 / 3)));
                switch (giro % 4) {
                    case 0 -> v[15] = euro(caso);
                    case 1 -> { if (!v[10].isBlank()) v[10] = "-" + qta(caso); }
                    case 2 -> MappaCryptoWallet.remove(v[0]);
                    //una riga in più accanto a una che c'è già: può farla diventare uno scambio con più monete
                    default -> riga(v[1].substring(0, 10), "002_001", "SC", "AAA", "-0.3", v[11].isBlank() || v[11].equals("EUR") || v[11].equals("AAA") ? "BBB" : v[11], "0.7", euro(caso));
                }
                calcola(true);
                assertFalse(Calcoli_PlusvalenzeNew.UltimaPassata_Completa);
                Map<String, String> parziale = foto();
                Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
                calcola(true);
                assertEquals(foto(), parziale, senza + ", ogni " + ogni + ", giro " + giro);
            }
        }
    }

    /** Una riga in più fa diventare più monete uno scambio che era già passato: si riparte da lui, non dal punto più vicino alla riga nuova. */
    @Test
    void unaRigaInPiuDopoLaCommissione() {
        Calcoli_PlusvalenzeNew.MOVIMENTI_PER_CHECKPOINT = 1;
        riga("2023-01-10", "AC", "EUR", "-500", "BTC", "0.02", "500.00");
        riga("2023-01-11", "AC", "EUR", "-300", "ETH", "0.3", "300.00");
        String[] b = riga("2024-05-10", "001_001", "SC", "BTC", "-0.02", "SOL", "7.5", "1500.00");
        riga("2024-05-10", "001_002", "CM", "ETH", "-0.1", "", "", "200.00");
        calcola(true);
        calcola(true);
        uguale("500", b[17], "da solo");
        String[] e = riga("2024-05-10", "002_001", "SC", "ETH", "-0.2", "SOL", "2.5", "500.00");
        calcola(true);
        assertFalse(Calcoli_PlusvalenzeNew.UltimaPassata_Completa);
        costi(b, "500", "525", "0");
        costi(e, "200", "175", "0");
    }

    /** Di 10 LP se ne spostano 4 pagando 8 euro, poi se ne cedono 8 per due monete: gli 8 euro vanno metà e metà, come il costo. */
    @Test
    void laCommissioneDiUnTrasferimentoSiDivideFraLeMoneteRicevute() {
        DatabaseH2.Pers_Opzioni_Scrivi(DeduzioneCommissioni.OPZIONE, DeduzioneCommissioni.SEMPRE);
        DatabaseH2.Pers_Opzioni_Scrivi(DeduzioneCommissioni.OPZIONE_TRASFERIMENTI, "SI");
        riga("2023-01-10", "AC", "EUR", "-1000", "LP", "10", "1000.00");
        String[] p = riga("2023-02-10", "001_001", "PC", "LP", "-4", "", "", "1.00"), d = riga("2023-02-10", "002_001", "DC", "", "", "LP", "4", "1.00"), fee = riga("2023-02-10", "003_001", "CM", "EUR", "-8", "", "", "8.00");
        d[3] = "Due";
        p[18] = "PTW - Trasferimento";
        d[18] = "DTW - Trasferimento";
        p[20] = d[0];
        d[20] = p[0];
        p[CommissioniCollegate.CAMPO] = fee[CommissioniCollegate.CAMPO] = "t";
        riga("2024-05-10", "001_001", "SC", "LP", "-4", "DAI", "600", "600.00");
        riga("2024-05-10", "002_001", "SC", "LP", "-4", "ETH", "0.3", "600.00");
        String[] dai = riga("2025-02-10", "VC", "DAI", "-600", "EUR", "600", "600.00"), eth = riga("2025-03-10", "VC", "ETH", "-0.3", "EUR", "700", "700.00");
        calcola(true);
        uguale("196", dai[19], "DAI");
        uguale("296", eth[19], "ETH");
        for (String[] v : List.of(dai, eth)) uguale("4", OrigineCommissioni.Totale(OrigineCommissioni.Di(List.<String[]>of(v))));
        assertEquals(List.of("4.000000", "4.000000"), OrigineCommissioni.DoveVa(fee[0]).tappe().stream().map(t -> t.euro().setScale(6, RoundingMode.HALF_UP).toPlainString()).toList());
    }

    /** L'elenco delle commissioni di ogni vendita dà quello che il motore ha tolto, e le tappe di ogni commissione danno quello che è stata pagata. */
    @Test
    void iContiDelleCommissioniTornano() {
        for (String scelta : List.of(DeduzioneCommissioni.SEMPRE, DeduzioneCommissioni.SCAMBI)) for (String senza : List.of("NO", "SI")) {
            prepara();
            DatabaseH2.Pers_Opzioni_Scrivi(COMMISSIONI, senza);
            DatabaseH2.Pers_Opzioni_Scrivi(DeduzioneCommissioni.OPZIONE, scelta);
            List<String[]> fee = archivio(5, 300);
            calcola(true);
            int vendite = 0;
            for (String[] v : MappaCryptoWallet.values()) {
                BigDecimal d = DeduzioneCommissioni.Dedotte(v);
                if (d.signum() == 0) continue;
                vendite++;
                BigDecimal tolte = OrigineCommissioni.Di(List.<String[]>of(v)).stream().map(OrigineCommissioni.Voce::tolta).reduce(BigDecimal.ZERO, BigDecimal::add);
                assertEquals(d.doubleValue(), tolte.doubleValue(), 0.0051, senza + " " + v[0]);
            }
            assertTrue(vendite > (scelta.equals(DeduzioneCommissioni.SCAMBI) ? 30 : 60), scelta + " " + vendite);
            for (String[] f : fee) {
                OrigineCommissioni.Percorso p = OrigineCommissioni.DoveVa(f[0]);
                if (p == null && scelta.equals(DeduzioneCommissioni.SCAMBI)) continue;
                double somma = Arrays.stream(OrigineCommissioni.Esito.values()).mapToDouble(e -> p.Totale(e).doubleValue()).sum();
                assertEquals(p.pagata().doubleValue(), somma, 1e-6, senza + " " + f[0]);
            }
        }
    }

    /** La finestra del LiFo mostra le due pile: prima di ogni riga ci sono i lotti delle altre già con il costo comune, e dopo l'uscita la stessa pila per tutte. */
    @Test
    void iDettagliDelLiFo() {
        riga("2023-01-09", "AC", "EUR", "-70", "SOL", "1", "70.00");
        riga("2023-01-10", "AC", "EUR", "-500", "BTC", "0.03", "750.00");
        riga("2023-01-11", "AC", "EUR", "-300", "ETH", "0.2", "300.00");
        String[] b = riga("2024-05-10", "001_001", "SC", "BTC", "-0.02", "SOL", "7.5", "1500.00"), e = riga("2024-05-10", "002_001", "SC", "ETH", "-0.2", "SOL", "2.5", "500.00");
        Calcoli_PlusvalenzeNew.ImpostaDettagliLifoCompleti(true);
        calcola(true);
        Calcoli_PlusvalenzeNew.LifoXID x = Calcoli_PlusvalenzeNew.getIDLiFo(b[0]), y = Calcoli_PlusvalenzeNew.getIDLiFo(e[0]);
        assertEquals(List.of("70.00"), x.Get_CryptoStackEntratoPreMovimento().stream().map(l -> l[2]).toList());
        assertEquals(List.of("600.00", "70.00"), y.Get_CryptoStackEntratoPreMovimento().stream().map(l -> l[2]).toList());
        assertEquals("600.00", x.Get_CryptoStackEntrato().peek()[2]);
        assertEquals("200.00", y.Get_CryptoStackEntrato().peek()[2]);
        uguale("250", new BigDecimal(x.Get_CryptoStackUscitoRimanenze().peek()[2]));
    }
}
