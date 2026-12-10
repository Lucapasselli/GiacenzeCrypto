package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Il motore delle plusvalenze sulle posizioni di liquidità con l'NFT sempre 1 (decisione D-P5-bis dell'08/12/2026): l'aggiunta è un
 * lotto con le sue quote della posizione, il ritiro parziale toglie in LIFO la sua parte delle quote, la chiusura il resto. Esempio della decisione:
 * apertura 62 euro, aggiunta 30, ritiro della metà, chiusura: escono 46 e 46. Dati inventati.
 */
class PosizioniLiquiditaMotoreTest {

    @TempDir
    static Path tempDir;

    private static final String NFT = "#77 (ARB:0xpositionmanagerprova)";
    private static final String NOME_NFT = "Uniswap V3 Positions NFT-V1";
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

    private static void costo(String atteso, String[] v) {
        assertEquals(0, new BigDecimal(atteso).compareTo(new BigDecimal(v[16])), "costo di carico di " + v[0] + ": " + v[16]);
    }

    @Test
    void esempioDecisione_aperturaAggiuntaRitiroDellaMetaEChiusura() {
        //92 TOKA comprati a 1 euro: l'apertura e l'aggiunta li versano al loro costo, nessuna plusvalenza
        movimento("2026-01-01 09:00", "0x0", "AC", "ACQUISTO", "EUR", "EUR", "FIAT", "-92", "TOKA", "TOKA", "Crypto", "92", "92.00");
        versa("2026-01-02 10:00", "0x1", "TOKA", "-62", "1", "62.00");
        String[] agg = versa("2026-02-01 10:00", "0x2", "TOKA", "-30", "1", "30.00");
        String[] rit = ritira("2026-03-01 10:00", "0x3", "TOKA", "40", "-1", "40.00");
        quota(rit, "50");
        String[] chi = ritira("2026-04-01 10:00", "0x4", "TOKA", "50", "-1", "50.00");

        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();

        assertEquals("0", agg[13], "aggiunta: la quantità dell'NFT non cambia");
        assertEquals("-0", rit[10], "ritiro parziale: l'NFT resta intero");
        //Aggiunta senza eventi né valore prima: quote stimate dal valore versato, 30/62. Il ritiro toglie metà delle quote in LIFO:
        //tutta l'aggiunta (30) e 0,258 dell'apertura (16)
        costo("46", rit);
        Calcoli_PlusvalenzeNew.LifoXID lifo = Calcoli_PlusvalenzeNew.getIDLiFo(rit[0]);
        java.util.List<String[]> usciti = new java.util.ArrayList<>(lifo.StackUscito);
        assertEquals(2, usciti.size(), "lotti usciti, dal più recente");
        assertEquals("0.483870967741935483", usciti.get(0)[1], "le quote dell'aggiunta");
        assertEquals(0, new BigDecimal("30").compareTo(new BigDecimal(usciti.get(0)[2])));
        assertEquals("0.258064516129032258", usciti.get(1)[1], "il resto dall'apertura");
        assertEquals(0, new BigDecimal("16").compareTo(new BigDecimal(usciti.get(1)[2]).setScale(2, java.math.RoundingMode.HALF_UP)));
        assertEquals(0, new BigDecimal("-6").compareTo(new BigDecimal(rit[19])), "plusvalenza del ritiro: 40 - 46");
        costo("46", chi);
        assertEquals(0, new BigDecimal("4").compareTo(new BigDecimal(chi[19])), "plusvalenza della chiusura: 50 - 46");
        assertFalse(rit[38].contains("A") || chi[38].contains("A"), "nessuna parte del LiFo mancante");

        //Giacenze a data, fra il ritiro e la chiusura: 1 NFT con il costo che resta (46 dell'apertura), come la pila del motore
        assertEquals("46.00", Principale_GiacenzeaData.CalcolaCostiCaricoRimanenze(FunzioniDate.ConvertiDatainLong("2026-03-15"))
                .CostoDelleRimanenze("Tutti", Principale_GiacenzeaData.ChiaveRiga(NFT, "NFT", "", ""), "1"));
        //Prima del ritiro: tutto il costo, aggiunta compresa
        assertEquals("92.00", Principale_GiacenzeaData.CalcolaCostiCaricoRimanenze(FunzioniDate.ConvertiDatainLong("2026-02-15"))
                .CostoDelleRimanenze("Tutti", Principale_GiacenzeaData.ChiaveRiga(NFT, "NFT", "", ""), "1"));

        //Come si mostra la riga: la quantità resta 0, la cella dice la parte della posizione che esce o di quanto cresce (30/62)
        assertEquals("quota 50%", PosizioniLiquidita.TestoQuantita(rit, true));
        assertEquals("quota +48,39%", PosizioniLiquidita.TestoQuantita(agg, false));
        assertNull(PosizioniLiquidita.TestoQuantita(chi, true), "la chiusura mostra la sua quantità");
        assertTrue(PosizioniLiquidita.SpiegaGiro(rit).contains("esce il 50% della posizione (costo 46,00 euro, in LIFO)"), PosizioniLiquidita.SpiegaGiro(rit));
        assertTrue(PosizioniLiquidita.SpiegaGiro(agg).startsWith("Aggiunta"), PosizioniLiquidita.SpiegaGiro(agg));
        assertTrue(PosizioniLiquidita.SpiegaGiro(chi).startsWith("Chiusura"), PosizioniLiquidita.SpiegaGiro(chi));
        //Giro di un movimento: dal ritiro si vedono tutte le righe della posizione
        assertEquals(4, Principale_GiroMovimento.Calcola(rit[0]).voci.stream()
                .filter(x -> x.legame != Principale_GiroMovimento.Legame.OPERAZIONE && PosizioniLiquidita.SpiegaGiro(Principale.MappaCryptoWallet.get(x.id)) != null).count());
    }

    @Test
    void dettaglioLifo_riapertoDopoLaChiusura_mostraAncoraLaPilaCheResta() {
        movimento("2026-01-01 09:00", "0x0", "AC", "ACQUISTO", "EUR", "EUR", "FIAT", "-92", "TOKA", "TOKA", "Crypto", "92", "92.00");
        versa("2026-01-02 10:00", "0x1", "TOKA", "-62", "1", "62.00");
        versa("2026-02-01 10:00", "0x2", "TOKA", "-30", "1", "30.00");
        String[] rit = ritira("2026-03-01 10:00", "0x3", "TOKA", "20", "-1", "20.00");
        String[] rit2 = ritira("2026-03-01 10:00", "0x3", "TOKB", "5", "-1", "5.00");
        quota(rit, "25");
        try {
            //Come GUI_LiFoTransazione: si apre (dettagli e ricalcolo), si chiude (dettagli liberati), si riapre su un altro movimento
            Calcoli_PlusvalenzeNew.AggiornaPlusvalenzeConDettagliLifo();
            assertEquals(2, Calcoli_PlusvalenzeNew.getIDLiFo(rit[0]).Get_CryptoStackUscitoRimanenze().size());
            Calcoli_PlusvalenzeNew.ImpostaDettagliLifoCompleti(false);
            assertTrue(Calcoli_PlusvalenzeNew.getIDLiFo(rit[0]).Get_CryptoStackUscitoRimanenze().isEmpty(), "chiudendo si liberano");
            Calcoli_PlusvalenzeNew.AggiornaPlusvalenzeConDettagliLifo();
            //Dopo il ritiro parziale restano l'aggiunta (in parte) e l'apertura
            assertEquals(2, Calcoli_PlusvalenzeNew.getIDLiFo(rit[0]).Get_CryptoStackUscitoRimanenze().size(), "riaprendo si rifanno");
            assertEquals(2, Calcoli_PlusvalenzeNew.getIDLiFo(rit2[0]).Get_CryptoStackUscitoRimanenze().size());
        } finally {
            Calcoli_PlusvalenzeNew.ImpostaDettagliLifoCompleti(false);
        }
    }

    @Test
    void quadroRT_scaricaLeQuoteComeIlMotore() {
        //La riga del ritiro porta 0,75 quote: il quadro RT le legge al posto della quantità -0 (PosizioniLiquidita.QtaPila)
        String[] rit = ritira("2026-03-01 10:00", "0x3", "TOKA", "40", "-0", "40.00");
        Map<String, String> d = Derivati.Dati(rit);
        d.put(PosizioniLiquidita.CHIAVE_QUOTE, "0.75");
        Derivati.ImpostaDati(rit, d);
        assertEquals("0.75", PosizioniLiquidita.QtaPila(rit, NFT, true, rit[10]));
        assertEquals("40", PosizioniLiquidita.QtaPila(rit, "TOKA", false, rit[13]), "la controparte usa la sua quantità");

        Calcoli_RT.PlusXMoneta p = new Calcoli_RT.PlusXMoneta();
        java.util.ArrayDeque<String[]> pila = new java.util.ArrayDeque<>();
        pila.push(new String[]{NFT, "1", "62", "2026-01-02 10:00", "apertura"});
        pila.push(new String[]{NFT, "0.5", "30", "2026-02-01 10:00", "aggiunta"});
        p.Put_CryptoStack(pila);
        Map<String, Calcoli_RT.PlusXMoneta> m = new java.util.HashMap<>(Map.of(NFT, p));

        assertEquals("45.50", Calcoli_RT.StackLIFO_TogliQta(m, NFT, PosizioniLiquidita.QtaPila(rit, NFT, true, rit[10]), true));
        assertEquals(1, pila.size(), "in LIFO l'aggiunta esce tutta, dell'apertura restano 0,75 quote");
        assertEquals(0, new BigDecimal("46.5").compareTo(new BigDecimal(pila.peek()[2])));
    }

    @Test
    void ritiroParzialeSuDueGambe_leQuoteSiDividonoPerValore() {
        movimento("2026-01-01 09:00", "0x0", "AC", "ACQUISTO", "EUR", "EUR", "FIAT", "-92", "TOKA", "TOKA", "Crypto", "92", "92.00");
        versa("2026-01-02 10:00", "0x1", "TOKA", "-62", "1", "62.00");
        versa("2026-02-01 10:00", "0x2", "TOKA", "-30", "1", "30.00");
        String[] r1 = ritira("2026-03-01 10:00", "0x3", "TOKA", "30", "-1", "30.00");
        String[] r2 = ritira("2026-03-01 10:00", "0x3", "TOKB", "10", "-1", "10.00");
        quota(r1, "50");

        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();

        //Escono metà delle quote (1 + 30/62), 3/4 sulla gamba da 30 euro e 1/4 su quella da 10, in LIFO nell'ordine delle righe:
        //la prima prende l'aggiunta (30) e 4,5 dell'apertura, la seconda 11,5 dell'apertura
        costo("34.5", r1);
        costo("11.5", r2);
        //Ogni gamba mostra la sua parte della posizione, non il 50% di tutta la transazione
        assertEquals("quota 37,5%", PosizioniLiquidita.TestoQuantita(r1, true));
        assertEquals("quota 12,5%", PosizioniLiquidita.TestoQuantita(r2, true));
        String tt = PosizioniLiquidita.SpiegazioneQuantita(r2, true);
        assertTrue(tt.contains("porta fuori il 12,5%") && tt.contains("esce il 50%"), tt);
        assertTrue(PosizioniLiquidita.SpiegaGiro(r2).contains("esce il 12,5% della posizione (costo 11,50 euro, in LIFO), con le altre righe della transazione il 50%"),
                PosizioniLiquidita.SpiegaGiro(r2));
    }

    @Test
    void quadroRT_fineAnnoDopoUnAggiunta_leggeTuttaLaPilaInQuote() throws Exception {
        //Posizione aperta (62) con un'aggiunta (30) ancora aperta al 31/12: la pila ha 1,48 quote, la giacenza dell'NFT è 1
        movimento("2025-01-01 09:00", "0x0", "AC", "ACQUISTO", "EUR", "EUR", "FIAT", "-92", "TOKA", "TOKA", "Crypto", "92", "92.00");
        versa("2025-01-02 10:00", "0x1", "TOKA", "-62", "1", "62.00");
        versa("2025-02-01 10:00", "0x2", "TOKA", "-30", "1", "30.00");
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        Download[] finestra = new Download[1];
        javax.swing.SwingUtilities.invokeAndWait(() -> finestra[0] = new Download());
        Calcoli_RT.AnalisiPlus a;
        try {
            a = Calcoli_RT.CalcoliPlusvalenzeXAnno(finestra[0]);
        } finally {
            javax.swing.SwingUtilities.invokeAndWait(() -> finestra[0].dispose());
        }
        assertNotNull(a);
        Calcoli_RT.PlusXMoneta riga = a.MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta.get("2025").values().iterator().next().get(NFT);
        assertNotNull(riga);
        assertEquals(0, BigDecimal.ONE.compareTo(new BigDecimal(riga.Mon.Qta)), "giacenza: 1 NFT");
        assertEquals(0, new BigDecimal("92").compareTo(new BigDecimal(riga.PMC)), "il costo delle rimanenze è tutta la pila: 62 + 30");
    }

    @Test
    void ritiroDiTuttoERiapertura_lostessoNftRientraConIlNuovoCosto() {
        movimento("2026-01-01 09:00", "0x0", "AC", "ACQUISTO", "EUR", "EUR", "FIAT", "-100", "TOKA", "TOKA", "Crypto", "100", "100.00");
        versa("2026-01-02 10:00", "0x1", "TOKA", "-62", "1", "62.00");
        String[] tutto = ritira("2026-03-01 10:00", "0x3", "TOKA", "70", "-1", "70.00");
        quota(tutto, "100");
        String[] riapre = versa("2026-04-01 10:00", "0x4", "TOKA", "-38", "1", "38.00");
        String[] chi = ritira("2026-05-01 10:00", "0x5", "TOKA", "40", "-1", "40.00");

        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();

        assertEquals(0, BigDecimal.ONE.negate().compareTo(new BigDecimal(tutto[10])), "il ritiro di tutto fa uscire l'NFT");
        costo("62", tutto);
        assertEquals("1", riapre[13], "riapertura: rientra l'NFT intero");
        costo("38", chi);
    }

    @Test
    void quadroRW_unaSolaRigaDellNftDaUnoEnessunaRigaAQuantitaZero() throws Exception {
        Funzioni.ReteDisabilitataPerTest = true;
        try {
            for (String[] o : new String[][] {{"RW_Rilevanza", "C"}, {"RW_ChiudiRWsuTrasferimento", "NO"},
                    {"RW_StakingZero", "NO"}, {"RW_LiFoComplessivo", "NO"}, {"RW_LiFoSubMovimenti", "NO"}, {"RW_FiatInRW", "NO"}}) {
                DatabaseH2.Pers_Opzioni_Scrivi(o[0], o[1]);
            }
            movimento("2025-01-01 09:00", "0x0", "AC", "ACQUISTO", "EUR", "EUR", "FIAT", "-92", "TOKA", "TOKA", "Crypto", "92", "92.00");
            versa("2025-01-10 10:00", "0x1", "TOKA", "-62", "1", "62.00");
            versa("2025-06-01 10:00", "0x2", "TOKA", "-30", "1", "30.00");
            String[] rit = ritira("2025-09-01 10:00", "0x3", "TOKA", "40", "-1", "40.00");
            quota(rit, "50");
            Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
            Calcoli_RW.AggiornaRWFR("2025");

            java.util.List<String[]> RigheNft = new java.util.ArrayList<>();
            boolean TokenVersatiChiusi = false;
            for (java.util.List<String[]> L : Principale.Mappa_RW_ListeXGruppoWallet.values()) {
                for (String[] x : L) {
                    if (NFT.equals(x[7])) RigheNft.add(x);
                    if ("TOKA".equals(x[7]) && x[9].startsWith("2025-06-01")) TokenVersatiChiusi = true;
                }
            }
            //L'aggiunta non apre un lotto a quantità zero (avrebbe valore finale sempre zero, segnalato come mancante) e il ritiro
            //parziale non chiude nulla: una riga sola, 1 NFT dall'apertura alla fine dell'anno
            assertEquals(1, RigheNft.size(), RigheNft.stream().map(x -> String.join("|", x)).toList().toString());
            assertEquals("1", RigheNft.get(0)[3]);
            assertTrue(RigheNft.get(0)[4].startsWith("2025-01-10"));
            assertTrue(TokenVersatiChiusi, "i token versati con l'aggiunta chiudono la loro riga alla data dell'aggiunta");
        } finally {
            Funzioni.ReteDisabilitataPerTest = false;
        }
    }
}
