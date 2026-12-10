package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Opzione degli NFT delle posizioni di liquidità come cripto negli scambi ({@link PosizioniLiquidita#OPZIONE_COME_CRIPTO}, decisione
 * del 09/12/2026): contro una cripto lo scambio è neutro e il costo passa, contro un E-Money token o FIAT realizza, e valgono le
 * opzioni sugli scambi di sempre. Motore, {@code Funzioni.MovimentoRilevante} e {@code Calcoli_RW.ScambioRilevante} devono dire
 * la stessa cosa, anche per una posizione EVM riconosciuta solo dal nome esteso. Dati inventati.
 */
class PosizioniLiquiditaComeCriptoTest {

    @TempDir
    static Path tempDir;

    private static final String NFT = "#77 (ARB:0xpositionmanagerprova)";
    private static final String NOME_NFT = "Uniswap V3 Positions NFT-V1";
    private static final String ORCA = "OWP 3xKq...9fZt";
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
        Principale.Mappa_EMoney.put("USDX", "2020-01-01");
        DatabaseH2.Pers_Opzioni_Scrivi("PL_CosiderareMovimentiNC", "SI");
        DatabaseH2.Pers_Opzioni_Scrivi("PlusXWallet", "NO");
        DatabaseH2.Pers_Opzioni_Scrivi("Plusvalenze_NoPlusvalenzeCommissioni", "NO");
        DatabaseH2.Pers_Opzioni_Scrivi("Plusvalenze_Pre2023EarnCostoZero", "NO");
        DatabaseH2.Pers_Opzioni_Scrivi("Plusvalenze_Pre2023ScambiRilevanti", "NO");
        DatabaseH2.Pers_Opzioni_Scrivi("Plusvalenze_ScambiSempreRilevanti", "NO");
        DatabaseH2.Pers_Opzioni_Scrivi(PosizioniLiquidita.OPZIONE_COME_CRIPTO, "NO");
    }

    @AfterEach
    void ripristina() {
        DatabaseH2.Pers_Opzioni_Scrivi(PosizioniLiquidita.OPZIONE_COME_CRIPTO, "NO");
        Principale.Mappa_EMoney.clear();
    }

    private static String[] movimento(String data, String hash, String tipoID, String descrizione, String monetaU, String nomeU,
            String tipoU, String qtaU, String monetaE, String nomeE, String tipoE, String qtaE, String valore) {
        String id = data.replace("-", "").replace(" ", "").replace(":", "") + "00_TestWallet_" + String.format("%03d", ++progressivo) + "_001_" + tipoID;
        String[] m = new String[Importazioni.ColonneTabella];
        Arrays.fill(m, "");
        m[0] = id;
        m[1] = data;
        m[3] = "TestWallet";
        m[4] = "Wallet";
        m[5] = descrizione;
        m[8] = monetaU; m[25] = nomeU; m[9] = tipoU; m[10] = qtaU;
        m[11] = monetaE; m[27] = nomeE; m[12] = tipoE; m[13] = qtaE;
        m[15] = valore;
        m[22] = "M";
        m[24] = hash;
        Principale.MappaCryptoWallet.put(id, m);
        return m;
    }

    private static String[] compra(String data, String moneta, String qta, String valore) {
        return movimento(data, "0xa" + progressivo, "AC", "ACQUISTO", "EUR", "EUR", "FIAT", "-" + valore, moneta, moneta, "Crypto", qta, valore);
    }

    private static String[] versa(String data, String hash, String moneta, String qta, String qtaNft, String valore) {
        return movimento(data, hash, "SC", "VERSAMENTO IN POSIZIONE DI LIQUIDITA'", moneta, moneta, "Crypto", qta, NFT, NOME_NFT, "NFT", qtaNft, valore);
    }

    private static String[] ritira(String data, String hash, String moneta, String qta, String qtaNft, String valore) {
        return movimento(data, hash, "SC", "RITIRO DA POSIZIONE DI LIQUIDITA'", NFT, NOME_NFT, "NFT", qtaNft, moneta, moneta, "Crypto", qta, valore);
    }

    private static void quota(String[] v, String percentuale) {
        Map<String, String> d = Derivati.Dati(v);
        d.put(PosizioniLiquidita.CHIAVE_QUOTA, percentuale);
        Derivati.ImpostaDati(v, d);
    }

    private static void uguale(String atteso, String valore, String cosa) {
        assertEquals(0, new BigDecimal(atteso).compareTo(new BigDecimal(valore)), cosa + ": " + valore);
    }

    /** Le righe del test come appena importate: l'importazione le mette nell'ordine delle gambe (il motore non lo fa più). */
    private static void importate() {
        PosizioniLiquidita.OrdinaGambe(Principale.MappaCryptoWallet, new java.util.ArrayList<>(Principale.MappaCryptoWallet.keySet()));
    }

    private static void comeCripto(boolean attiva) {
        DatabaseH2.Pers_Opzioni_Scrivi(PosizioniLiquidita.OPZIONE_COME_CRIPTO, attiva ? "SI" : "NO");
    }

    @Test
    void conOpzione_aggiuntaEChiusura_lifoSulleQuoteDellaPosizione() {
        //L'esempio della decisione del 09/12/2026: apertura, aggiunta con la posizione che vale 600, chiusura
        comeCripto(true);
        compra("2026-01-01 09:00", "TOKA", "0.1", "200.00");
        compra("2026-01-01 09:02", "USDX", "400", "400.00");
        String[] a1 = versa("2026-01-02 10:00", "0x1", "TOKA", "-0.1", "0.5", "300.00");
        String[] a2 = versa("2026-01-02 10:00", "0x1", "USDX", "-300", "0.5", "300.00");
        compra("2026-01-15 09:00", "TOKA", "0.03", "80.00");
        String[] g1 = versa("2026-02-01 10:00", "0x2", "TOKA", "-0.03", "1", "100.00");
        String[] g2 = versa("2026-02-01 10:00", "0x2", "USDX", "-100", "1", "100.00");
        Map<String, String> d = Derivati.Dati(g1);
        d.put(PosizioniLiquidita.CHIAVE_VALORE_PRIMA, "600");
        d.put(PosizioniLiquidita.CHIAVE_VALORE_PRIMA_FONTE, PosizioniLiquidita.FONTE_VALUTAZIONE);
        Derivati.ImpostaDati(g1, d);
        String[] c1 = ritira("2026-03-01 10:00", "0x3", "TOKA", "0.15", "-0.5625", "450.00");
        String[] c2 = ritira("2026-03-01 10:00", "0x3", "USDX", "350", "-0.4375", "350.00");

        importate();
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();

        //Quote: apertura 1 (0,5 + 0,5), aggiunta 1 x 200/600 = 0,3333, divisa per valore
        BigDecimal Aggiunta = new BigDecimal(Derivati.Dati(g1).get(PosizioniLiquidita.CHIAVE_QUOTE))
                .add(new BigDecimal(Derivati.Dati(g2).get(PosizioniLiquidita.CHIAVE_QUOTE)));
        uguale("0.333333333333333333", Aggiunta.toPlainString(), "quote dell'aggiunta");
        assertEquals("valore 600 valutazione", Derivati.Dati(g1).get(PosizioniLiquidita.CHIAVE_QUOTE_DA));
        //La cella dice di quanto la riga fa crescere la posizione, il tooltip anche quanto cresce con tutta la transazione
        assertEquals("quota +16,67%", PosizioniLiquidita.TestoQuantita(g1, false));
        assertEquals("quota +16,67%", PosizioniLiquidita.TestoQuantita(g2, false));
        String tt = PosizioniLiquidita.SpiegazioneQuantita(g2, false);
        assertTrue(tt.contains("crescere la posizione del 16,67%") && tt.contains("cresce del 33,33%")
                && tt.contains("posizione che valeva 600,00 EUR prima (valutazione automatica)"), tt);
        uguale("200", a1[17], "apertura TOKA: neutra, porta il suo costo");
        uguale("300", a2[17], "apertura USDX: realizza, entra al valore");
        uguale("80", g1[17], "aggiunta TOKA: neutra");
        uguale("100", g2[17], "aggiunta USDX: entra al valore");

        //Chiusura: esce prima USDX con 350/800 delle 1,3333 quote = 0,5833. In LIFO: aggiunta USDX (100), aggiunta TOKA (80),
        //0,25 dell'apertura USDX (150) = 330. Plusvalenza 350 - 330 = 20
        assertEquals("S", c2[33]);
        uguale("330", new BigDecimal(c2[16]).setScale(2, java.math.RoundingMode.HALF_UP).toPlainString(), "costo della gamba USDX");
        uguale("20", new BigDecimal(c2[19]).setScale(2, java.math.RoundingMode.HALF_UP).toPlainString(), "plusvalenza della gamba USDX");
        //Poi TOKA, neutra: 0,25 dell'apertura USDX (150) e l'apertura TOKA (200)
        assertEquals("N", c1[33]);
        uguale("350", new BigDecimal(c1[16]).setScale(2, java.math.RoundingMode.HALF_UP).toPlainString(), "costo della gamba TOKA");
        assertFalse(c1[38].contains("A") || c2[38].contains("A"), "la pila si svuota esattamente");
    }

    @Test
    void conOpzione_ritiroDellaMetaDopoLApertura_lifoSulleQuote() {
        comeCripto(true);
        compra("2026-01-01 09:00", "TOKA", "0.1", "200.00");
        compra("2026-01-01 09:01", "USDX", "300", "300.00");
        versa("2026-01-02 10:00", "0x1", "TOKA", "-0.1", "0.5", "300.00");
        versa("2026-01-02 10:00", "0x1", "USDX", "-300", "0.5", "300.00");
        String[] r1 = ritira("2026-02-01 10:00", "0x2", "TOKA", "0.05", "-1", "150.00");
        String[] r2 = ritira("2026-02-01 10:00", "0x2", "USDX", "150", "-1", "150.00");
        quota(r1, "50");

        importate();
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();

        //Escono 0,5 quote, 0,25 per riga (valori uguali). Esce prima USDX: 0,25 del lotto USDX (0,5 quote a 300) = 150, plusvalenza 0
        String[] usdx = "USDX".equals(r1[11]) ? r1 : r2, toka = usdx == r1 ? r2 : r1;
        assertTrue(usdx[0].compareTo(toka[0]) < 0, "la riga USDX esce per prima");
        uguale("0.25", Derivati.Dati(usdx).get(PosizioniLiquidita.CHIAVE_QUOTE), "quote della riga USDX");
        uguale("150", usdx[16], "costo della riga USDX");
        uguale("0", usdx[19], "plusvalenza della riga USDX");
        //Poi TOKA, neutra: le altre 0,25 quote del lotto USDX, 150. In tutto escono 300 (prima del 09/12/2026: 250, USDX +25)
        uguale("150", toka[16], "costo della riga TOKA");
        assertEquals("N", toka[33]);
    }

    @Test
    void ritiroDopoUnAggiuntaInTerzi_nessunResto_eLaPilaRestaVisibile() {
        comeCripto(true);
        compra("2025-01-01 09:00", "TOKA", "0.1", "200.00");
        compra("2025-01-01 09:05", "USDX", "400", "400.00");
        versa("2025-01-10 10:00", "0x1", "TOKA", "-0.1", "0.5", "300.00");
        versa("2025-01-10 10:00", "0x1", "USDX", "-300", "0.5", "300.00");
        compra("2025-01-20 09:00", "TOKA", "0.03", "80.00");
        String[] g1 = versa("2025-06-01 10:00", "0x2", "TOKA", "-0.03", "1", "100.00");
        Map<String, String> d = Derivati.Dati(g1);
        d.put(PosizioniLiquidita.CHIAVE_VALORE_PRIMA, "600");
        Derivati.ImpostaDati(g1, d);
        versa("2025-06-01 10:00", "0x2", "USDX", "-100", "1", "100.00");
        String[] r1 = ritira("2025-08-01 10:00", "0x3", "TOKA", "0.02", "-1", "100.00");
        String[] r2 = ritira("2025-08-01 10:00", "0x3", "USDX", "100", "-1", "100.00");
        quota(r1, "25");
        importate();
        try {
            //Come il dettaglio LIFO: dettagli, chiusura della finestra, riapertura
            Calcoli_PlusvalenzeNew.AggiornaPlusvalenzeConDettagliLifo();
            Calcoli_PlusvalenzeNew.ImpostaDettagliLifoCompleti(false);
            Calcoli_PlusvalenzeNew.AggiornaPlusvalenzeConDettagliLifo();
            String[] usdx = "USDX".equals(r1[11]) ? r1 : r2;
            //Le quote del ritiro USDX (un sesto, diviso a 18 decimali) si agganciano al lotto USDX dell'aggiunta: nessun resto in pila
            java.util.List<String> resta = new java.util.ArrayList<>();
            for (String[] l : Calcoli_PlusvalenzeNew.getIDLiFo(usdx[0]).Get_CryptoStackUscitoRimanenze()) resta.add(l[1] + "/" + l[2]);
            assertEquals(3, resta.size(), "restano l'aggiunta TOKA e le due aperture, senza lotti di 10^-18: " + resta);
            uguale("100", usdx[16], "la riga USDX scarica il lotto USDX dell'aggiunta");
        } finally {
            Calcoli_PlusvalenzeNew.ImpostaDettagliLifoCompleti(false);
        }
    }

    @Test
    void senzaOpzione_loScambioConLaCriptoRealizzaComePrima() {
        compra("2026-01-01 09:00", "TOKA", "100", "60.00");
        String[] apre = versa("2026-01-02 10:00", "0x1", "TOKA", "-100", "1", "70.00");

        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();

        assertEquals("S", apre[33]);
        uguale("10", apre[19], "plusvalenza dell'apertura");
        uguale("70", apre[17], "l'NFT entra al valore");
    }

    @Test
    void conOpzione_esempioDelManuale_controCriptoNeutroControEMoneyRealizza() {
        comeCripto(true);
        compra("2026-01-01 09:00", "TOKA", "0.1", "200.00");
        compra("2026-01-01 09:01", "USDX", "300", "300.00");
        //Apertura: la gamba E-Money scritta per prima, la regola la mette per ultima (carica il lotto più recente)
        String[] g2 = versa("2026-01-02 10:00", "0x1", "USDX", "-300", "0.5", "300.00");
        String[] g1 = versa("2026-01-02 10:00", "0x1", "TOKA", "-0.1", "0.5", "300.00");
        //Chiusura: la gamba cripto scritta per prima, la regola fa uscire per prima quella E-Money
        String[] c1 = ritira("2026-03-01 10:00", "0x2", "TOKA", "0.12", "-0.6", "360.00");
        String[] c2 = ritira("2026-03-01 10:00", "0x2", "USDX", "240", "-0.4", "240.00");
        String IdApertura1 = g2[0], IdChiusura1 = c1[0];

        importate();
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();

        assertEquals(IdApertura1, g1[0], "in entrata la gamba cripto prende il primo ID");
        assertEquals(IdChiusura1, c2[0], "in uscita la gamba E-Money prende il primo ID");
        assertSame(c2, Principale.MappaCryptoWallet.get(IdChiusura1));

        assertEquals("N", g1[33], "cripto verso NFT di posizione: neutro");
        uguale("0", g1[19], "nessuna plusvalenza sulla gamba cripto");
        uguale("200", g1[17], "il costo della cripto passa all'NFT");
        assertEquals("S", g2[33], "E-Money verso NFT di posizione: rilevante");
        uguale("0", g2[19], "300 meno 300");
        uguale("300", g2[17], "l'NFT della gamba E-Money entra al valore");

        //Esce prima l'E-Money: 0,4 NFT dal lotto più recente (0,5 a 300 euro) = 240, plusvalenza 240 - 240 = 0
        assertEquals("S", c2[33], "NFT di posizione verso E-Money: rilevante");
        uguale("240", c2[16], "costo della gamba E-Money");
        uguale("0", c2[19], "plusvalenza della gamba E-Money");
        //Poi la cripto: 0,1 del lotto da 300 (60) e 0,5 del lotto da 200, neutra
        assertEquals("N", c1[33], "NFT di posizione verso cripto: neutro");
        uguale("260", c1[16], "costo della gamba cripto");
        uguale("260", c1[17], "i token ricevuti portano il costo della loro parte di posizione");

        //Le due copie della regola dicono lo stesso
        assertFalse(Funzioni.MovimentoRilevante(g1));
        assertTrue(Funzioni.MovimentoRilevante(g2));
        assertFalse(Funzioni.MovimentoRilevante(c1));
        assertTrue(Funzioni.MovimentoRilevante(c2));
        assertFalse(Calcoli_RW.ScambioRilevante(Moneta.RitornaMoneteDaMov(c1), c1[1], "C", c1[18], c1));
        assertTrue(Calcoli_RW.ScambioRilevante(Moneta.RitornaMoneteDaMov(c2), c2[1], "C", c2[18], c2));
    }

    @Test
    void ordineGambe_senzaEMoneyDecidonoLeStablecoin_senzaStablecoinNulla() {
        //USDT non segnato E-Money: è una stablecoin dell'elenco, esce per prima
        String[] a = ritira("2026-03-01 10:00", "0x7", "TOKA", "1", "-0.5", "10.00");
        String[] b = ritira("2026-03-01 10:00", "0x7", "USDT", "10", "-0.5", "10.00");
        String Primo = a[0];
        //Due cripto qualunque: l'ordine resta quello dell'importazione
        String[] c = ritira("2026-03-02 10:00", "0x8", "TOKA", "1", "-0.5", "10.00");
        String[] d = ritira("2026-03-02 10:00", "0x8", "TOKB", "1", "-0.5", "10.00");
        String PrimoC = c[0];
        d[20] = c[0];
        c[20] = d[0];
        //Un collegato di b (per esempio una riga generata) deve seguire il nuovo ID
        String[] coll = movimento("2026-03-05 10:00", "0x9", "DC", "DEPOSITO", "", "", "", "", "USDT", "USDT", "Crypto", "1", "1.00");
        coll[20] = b[0];
        b[20] = coll[0];

        //Come all'importazione: tutte le righe sono appena nate
        assertEquals(2, PosizioniLiquidita.OrdinaGambe(Principale.MappaCryptoWallet, Principale.MappaCryptoWallet.keySet()));

        assertEquals(Primo, b[0]);
        assertSame(b, Principale.MappaCryptoWallet.get(Primo));
        assertSame(a, Principale.MappaCryptoWallet.get(a[0]));
        assertEquals(b[0], coll[20], "il [20] del collegato segue l'ID nuovo");
        assertEquals(PrimoC, c[0], "senza E-Money né stablecoin non si sposta nulla");
        assertEquals(0, PosizioniLiquidita.OrdinaGambe(Principale.MappaCryptoWallet, Principale.MappaCryptoWallet.keySet()), "già in ordine");
    }

    @Test
    void ordineGambe_valeAncheSenzaOpzione() {
        compra("2026-01-01 09:00", "TOKA", "0.1", "200.00");
        compra("2026-01-01 09:01", "USDX", "300", "300.00");
        versa("2026-01-02 10:00", "0x1", "USDX", "-300", "0.5", "300.00");
        versa("2026-01-02 10:00", "0x1", "TOKA", "-0.1", "0.5", "300.00");
        String[] c1 = ritira("2026-03-01 10:00", "0x2", "TOKA", "0.12", "-0.6", "360.00");
        String[] c2 = ritira("2026-03-01 10:00", "0x2", "USDX", "240", "-0.4", "240.00");
        //Righe appena importate: l'importazione le riordina
        assertEquals(4, PosizioniLiquidita.OrdinaGambe(Principale.MappaCryptoWallet, Principale.MappaCryptoWallet.keySet()));

        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();

        //Senza opzione l'NFT entra tutto al valore (600): la gamba E-Money esce per prima con il lotto da 300
        uguale("240", c2[16], "costo della gamba E-Money");
        uguale("0", c2[19], "plusvalenza della gamba E-Money");
        uguale("360", c1[16], "costo della gamba cripto");
        uguale("0", c1[19], "plusvalenza della gamba cripto");
    }

    @Test
    void ordineGambe_ilMotoreNonRiordinaLeRigheGiaInArchivio() {
        //Decisione dell'utente del 10/12/2026: il riordino si fa solo quando le righe nascono, il pregresso resta identico
        versa("2026-01-02 10:00", "0x1", "USDX", "-300", "0.5", "300.00");
        versa("2026-01-02 10:00", "0x1", "TOKA", "-0.1", "0.5", "300.00");
        String[] c1 = ritira("2026-03-01 10:00", "0x2", "TOKA", "0.12", "-0.6", "360.00");
        String[] c2 = ritira("2026-03-01 10:00", "0x2", "USDX", "240", "-0.4", "240.00");
        java.util.Map<String, String> Prima = new java.util.TreeMap<>();
        for (String[] v : Principale.MappaCryptoWallet.values()) Prima.put(v[0], v[8] + "|" + v[11]);
        String IdC1 = c1[0], IdC2 = c2[0];

        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();

        java.util.Map<String, String> Dopo = new java.util.TreeMap<>();
        for (String[] v : Principale.MappaCryptoWallet.values()) Dopo.put(v[0], v[8] + "|" + v[11]);
        assertEquals(Prima, Dopo, "ogni riga resta sul suo ID");
        assertSame(c1, Principale.MappaCryptoWallet.get(IdC1));
        assertSame(c2, Principale.MappaCryptoWallet.get(IdC2));
    }

    @Test
    void conOpzione_versoFiatRealizza() {
        comeCripto(true);
        compra("2026-01-01 09:00", "TOKA", "100", "60.00");
        versa("2026-01-02 10:00", "0x1", "TOKA", "-100", "1", "70.00");
        String[] vende = movimento("2026-02-01 10:00", "0x2", "VC", "VENDITA", NFT, NOME_NFT, "NFT", "-1", "EUR", "EUR", "FIAT", "75", "75.00");

        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();

        assertEquals("S", vende[33]);
        uguale("15", vende[19], "75 meno il costo passato dalla cripto (60)");
    }

    @Test
    void conOpzione_valgonoLeOpzioniSugliScambi() {
        comeCripto(true);
        DatabaseH2.Pers_Opzioni_Scrivi("Plusvalenze_ScambiSempreRilevanti", "SI");
        compra("2026-01-01 09:00", "TOKA", "100", "60.00");
        String[] apre = versa("2026-01-02 10:00", "0x1", "TOKA", "-100", "1", "70.00");
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        assertEquals("S", apre[33], "con gli scambi sempre rilevanti realizza");
        assertTrue(Funzioni.MovimentoRilevante(apre));

        DatabaseH2.Pers_Opzioni_Scrivi("Plusvalenze_ScambiSempreRilevanti", "NO");
        DatabaseH2.Pers_Opzioni_Scrivi("Plusvalenze_Pre2023ScambiRilevanti", "SI");
        Principale.MappaCryptoWallet.clear();
        compra("2022-01-01 09:00", "TOKA", "100", "60.00");
        String[] apre2022 = versa("2022-01-02 10:00", "0x3", "TOKA", "-100", "1", "70.00");
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        assertEquals("S", apre2022[33], "prima del 2023, con gli scambi pre 2023 rilevanti, realizza");
        assertTrue(Funzioni.MovimentoRilevante(apre2022));
    }

    @Test
    void conOpzione_posizioneOrcaEPosizioneEvmRiconosciuteAncheNelleCopie() {
        comeCripto(true);
        String[] orca = movimento("2026-01-02 10:00", "0x1", "SC", "SCAMBIO", "SOL", "SOL", "Crypto", "-2", ORCA, "", "NFT", "1", "300.00");
        String[] evm = movimento("2026-01-02 10:01", "0x2", "SC", "SCAMBIO", "WETH", "WETH", "Crypto", "-0.1", NFT, NOME_NFT, "NFT", "1", "300.00");
        String[] arte = movimento("2026-01-02 10:02", "0x3", "SC", "SCAMBIO", "WETH", "WETH", "Crypto", "-0.1", "#5 (ARB:0xcollezione)", "Collezione", "NFT", "1", "300.00");
        for (String[] v : List.of(orca, evm)) {
            assertFalse(Funzioni.MovimentoRilevante(v), v[11]);
            assertFalse(Calcoli_RW.ScambioRilevante(Moneta.RitornaMoneteDaMov(v), v[1], "C", v[18], v), v[11]);
        }
        assertTrue(Funzioni.MovimentoRilevante(arte), "un NFT che non è una posizione resta un NFT");
        assertTrue(Calcoli_RW.ScambioRilevante(Moneta.RitornaMoneteDaMov(arte), arte[1], "C", arte[18], arte));

        comeCripto(false);
        assertTrue(Funzioni.MovimentoRilevante(evm), "senza opzione resta rilevante");
        assertTrue(Calcoli_RW.ScambioRilevante(Moneta.RitornaMoneteDaMov(evm), evm[1], "C", evm[18], evm));
    }

    @Test
    void influisceFinoAllAnno_soloConOpzioneEScambiSuPosizioni() {
        compra("2024-01-01 09:00", "TOKA", "100", "60.00");
        versa("2024-01-02 10:00", "0x1", "TOKA", "-100", "1", "70.00");
        assertFalse(PosizioniLiquidita.InfluisceFinoAllAnno("2025"), "opzione spenta");
        comeCripto(true);
        assertFalse(PosizioniLiquidita.InfluisceFinoAllAnno("2023"), "prima del primo scambio");
        assertTrue(PosizioniLiquidita.InfluisceFinoAllAnno("2024"));
        assertTrue(PosizioniLiquidita.InfluisceFinoAllAnno("2026"), "il costo passato cambia anche gli anni dopo");
    }

    @Test
    void quadroRW_metodoC_aggiuntaERitiroParzialeChiudonoEApronoLaChiusuraSpostaIlLotto() throws Exception {
        Funzioni.ReteDisabilitataPerTest = true;
        try {
            comeCripto(true);
            for (String[] o : new String[][] {{"RW_Rilevanza", "C"}, {"RW_ChiudiRWsuTrasferimento", "NO"},
                    {"RW_StakingZero", "NO"}, {"RW_LiFoComplessivo", "NO"}, {"RW_LiFoSubMovimenti", "NO"}, {"RW_FiatInRW", "NO"}}) {
                DatabaseH2.Pers_Opzioni_Scrivi(o[0], o[1]);
            }
            compra("2025-01-01 09:00", "TOKA", "92", "92.00");
            String[] apre = versa("2025-01-10 10:00", "0x1", "TOKA", "-62", "1", "62.00");
            versa("2025-06-01 10:00", "0x2", "TOKA", "-30", "1", "30.00");
            String[] rit = ritira("2025-09-01 10:00", "0x3", "TOKB", "40", "-1", "40.00");
            quota(rit, "50");
            String[] chiude = ritira("2025-11-01 10:00", "0x4", "TOKC", "50", "-1", "50.00");
            Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
            Calcoli_RW.AggiornaRWFR("2025");

            List<String[]> Righe = new ArrayList<>();
            for (List<String[]> L : Principale.Mappa_RW_ListeXGruppoWallet.values()) Righe.addAll(L);
            String elenco = Righe.stream().map(x -> String.join("|", x)).toList().toString();
            boolean TokenVersatiChiusi = false, TokbAperto = false, TokcDallApertura = false;
            for (String[] x : Righe) {
                assertFalse(x[7].equals(NFT) && new BigDecimal(x[3]).signum() == 0, "nessuna riga dell'NFT a quantità zero " + elenco);
                assertFalse(new BigDecimal(x[3]).signum() < 0, "nessuna giacenza negativa " + elenco);
                if ("TOKA".equals(x[7]) && x[9].startsWith("2025-06-01")) TokenVersatiChiusi = true;
                if ("TOKB".equals(x[7]) && x[4].startsWith("2025-09-01")) TokbAperto = true;
                //Apertura e chiusura non rilevanti: il lotto dei TOKA comprati passa all'NFT e poi ai token ricevuti, il periodo
                //continua dall'acquisto e la riga elenca l'apertura e la chiusura fra i movimenti coinvolti
                if ("TOKC".equals(x[7]) && x[4].startsWith("2025-01-01") && x.length > 16 && x[16].contains(apre[0]) && x[16].contains(chiude[0])) TokcDallApertura = true;
            }
            assertTrue(TokenVersatiChiusi, "l'aggiunta chiude il periodo dei token versati " + elenco);
            assertTrue(TokbAperto, "il ritiro parziale apre il periodo dei token ricevuti " + elenco);
            assertTrue(TokcDallApertura, "la chiusura sposta il lotto dell'NFT sui token ricevuti " + elenco);
        } finally {
            Funzioni.ReteDisabilitataPerTest = false;
        }
    }
}
