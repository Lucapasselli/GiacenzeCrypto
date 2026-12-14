package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Lo staking nativo di Solana ({@link StakingSolana}, decisioni dell'utente del 13/12/2026): per cassa, prima il capitale, per
 * conto di staking. Transazioni in formato Helius con la forma di quelle vere (createAccount, initialize, delegate, withdraw:
 * codici e ordine dei conti verificati su transazioni pubbliche il 13/12/2026), indirizzi e importi inventati.
 */
class StakingSolanaTest {

    private static final String WALLET = indirizzo(1);
    private static final String CONTO_A = indirizzo(2);
    private static final String CONTO_B = indirizzo(3);
    private static final String ALTRO = indirizzo(4);
    private static final String VALIDATORE = indirizzo(5);
    private static final String POOL_PROGRAMMA = indirizzo(6);
    private static final String SYSVAR = "SysvarC1ock11111111111111111111111111111111";
    private static final long FEE = 5000L;

    @TempDir
    static Path tempDir;

    /** {@code creaMovimento} cerca i prezzi personalizzati: serve il database personale. */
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

    // ------------------------------------------------------------------------------------------------------ riconoscimento

    @Test
    void laDelegaVersaIlCapitaleEIlLibroLoRicorda() {
        Map<String, BigDecimal> libro = new HashMap<>();
        List<StakingSolana.Operazione> ops = StakingSolana.Riconosci(delega(WALLET, CONTO_A, 10_002_282_880L), WALLET, libro);
        assertEquals(1, ops.size());
        assertEquals(CONTO_A, ops.get(0).conto());
        assertEquals(0, new BigDecimal("10.00228288").compareTo(ops.get(0).versato()), "comprende i 0,00228288 di affitto del conto");
        assertEquals(0, new BigDecimal("10.00228288").compareTo(libro.get(CONTO_A)));
        //Il wallet ha perso versato + commissione: tolto il versato non resta nessuna gamba SOL
        assertEquals(0, new BigDecimal("10.00228288").compareTo(StakingSolana.NettoSol(ops)));
    }

    @Test
    void ilConoDiStakingConLaFormaControllataEUnaDelegaAnch_essa() {
        Map<String, BigDecimal> libro = new HashMap<>();
        JSONObject t = tx(WALLET, FEE, conto(WALLET, -2_000_000_000L - FEE), conto(CONTO_A, 2_000_000_000L))
                .put("instructions", new JSONArray()
                        .put(istr(StakingSolana.PROGRAMMA_SISTEMA, sistema(0, 2_000_000_000L), WALLET, CONTO_A))
                        .put(istr(StakingSolana.PROGRAMMA_STAKE, codice(9), CONTO_A, SYSVAR, WALLET, WALLET))
                        .put(istr(StakingSolana.PROGRAMMA_STAKE, codice(2), CONTO_A, VALIDATORE, SYSVAR, SYSVAR, SYSVAR, WALLET)));
        assertEquals(1, StakingSolana.Riconosci(t, WALLET, libro).size());
    }

    @Test
    void ilPrelievoTotaleRestituisceIlCapitaleEIlDiPiuELaRicompensa() {
        Map<String, BigDecimal> libro = libro(CONTO_A, "10");
        List<StakingSolana.Operazione> ops = StakingSolana.Riconosci(preleva(WALLET, CONTO_A, 10_300_000_000L), WALLET, libro);
        assertEquals(1, ops.size());
        assertEquals(0, new BigDecimal("10").compareTo(ops.get(0).capitale()));
        assertEquals(0, new BigDecimal("0.3").compareTo(ops.get(0).reward()));
        assertEquals(0, BigDecimal.ZERO.compareTo(ops.get(0).versato()));
        assertEquals(0, new BigDecimal("-10.3").compareTo(StakingSolana.NettoSol(ops)), "tutto il prelevato esce dalla gamba SOL");
        assertTrue(libro.isEmpty(), "il conto è chiuso");
    }

    @Test
    void ilPrelievoParzialeContaPrimaComeCapitale() {
        Map<String, BigDecimal> libro = libro(CONTO_A, "10");
        List<StakingSolana.Operazione> ops = StakingSolana.Riconosci(preleva(WALLET, CONTO_A, 100_000_000L), WALLET, libro);
        assertEquals(0, new BigDecimal("0.1").compareTo(ops.get(0).capitale()), "decisione dell'utente: prima il capitale");
        assertEquals(0, ops.get(0).reward().signum());
        assertEquals(0, new BigDecimal("9.9").compareTo(libro.get(CONTO_A)));
    }

    @Test
    void ilCapitaleSiTienePerContoENonPerWallet() {
        Map<String, BigDecimal> libro = libro(CONTO_A, "10");
        libro.put(CONTO_B, new BigDecimal("20"));
        List<StakingSolana.Operazione> ops = StakingSolana.Riconosci(preleva(WALLET, CONTO_A, 10_500_000_000L), WALLET, libro);
        assertEquals(0, new BigDecimal("10").compareTo(ops.get(0).capitale()), "chiudere A non consuma il capitale di B");
        assertEquals(0, new BigDecimal("0.5").compareTo(ops.get(0).reward()));
        assertEquals(0, new BigDecimal("20").compareTo(libro.get(CONTO_B)));
    }

    @Test
    void unContoDelegatoPrimaDelleImportazioniDiAdessoRestaIlDepositoDiSempre() {
        Map<String, BigDecimal> libro = new HashMap<>();
        assertTrue(StakingSolana.Riconosci(preleva(WALLET, CONTO_A, 10_300_000_000L), WALLET, libro).isEmpty());
        libro.put(CONTO_B, new BigDecimal("5"));
        assertTrue(StakingSolana.Riconosci(preleva(WALLET, CONTO_A, 10_300_000_000L), WALLET, libro).isEmpty(), "il capitale è di un altro conto");
        assertEquals(1, libro.size());
    }

    @Test
    void ilPoolDiStakingLiquidoChiamaLoStakeDaDentroEResta() {
        //Come Jito o Marinade: il primo livello è il programma del pool, lo stake è negli interni
        JSONObject interna = istr(StakingSolana.PROGRAMMA_STAKE, codice(4, 10_300_000_000L), CONTO_A, WALLET, SYSVAR, SYSVAR, WALLET);
        JSONObject pool = istr(POOL_PROGRAMMA, "", WALLET, CONTO_A);
        pool.put("innerInstructions", new JSONArray().put(interna));
        JSONObject t = tx(WALLET, FEE, conto(WALLET, 10_300_000_000L - FEE), conto(CONTO_A, -10_300_000_000L))
                .put("instructions", new JSONArray().put(pool));
        assertTrue(StakingSolana.Riconosci(t, WALLET, libro(CONTO_A, "10")).isEmpty());
        assertFalse(StakingSolana.HaIstruzioniStake(t), "e non si legge nemmeno il libro");
        //Lo stesso con lo stake al primo livello ma un'altra istruzione di un altro programma accanto
        JSONObject misto = tx(WALLET, FEE, conto(WALLET, 10_300_000_000L - FEE), conto(CONTO_A, -10_300_000_000L))
                .put("instructions", new JSONArray().put(istr(POOL_PROGRAMMA, "", WALLET))
                        .put(istr(StakingSolana.PROGRAMMA_STAKE, codice(4, 10_300_000_000L), CONTO_A, WALLET, SYSVAR, SYSVAR, WALLET)));
        assertTrue(StakingSolana.Riconosci(misto, WALLET, libro(CONTO_A, "10")).isEmpty());
    }

    @Test
    void ilCambioDiAutoritaLaDivisioneEL_unioneRestanoCom_erano() {
        for (int c : new int[]{1, 3, 7, 8, 16, 17}) {
            JSONObject t = tx(WALLET, FEE, conto(WALLET, -FEE))
                    .put("instructions", new JSONArray().put(istr(StakingSolana.PROGRAMMA_STAKE, codice(c), CONTO_A, ALTRO, WALLET)));
            assertTrue(StakingSolana.Riconosci(t, WALLET, libro(CONTO_A, "10")).isEmpty(), "istruzione " + c);
        }
        //Disattivare e delegare non muovono SOL: nessuna riga
        for (int c : new int[]{2, 5}) {
            JSONObject t = tx(WALLET, FEE, conto(WALLET, -FEE))
                    .put("instructions", new JSONArray().put(istr(StakingSolana.PROGRAMMA_STAKE, codice(c), CONTO_A, VALIDATORE, WALLET)));
            assertTrue(StakingSolana.Riconosci(t, WALLET, libro(CONTO_A, "10")).isEmpty(), "istruzione " + c);
        }
    }

    @Test
    void unaTransazionePagataDaUnAltroOChePreleveVersoUnAltroNonSiTocca() {
        Map<String, BigDecimal> libro = libro(CONTO_A, "10");
        assertTrue(StakingSolana.Riconosci(preleva(ALTRO, CONTO_A, 10_300_000_000L), WALLET, libro).isEmpty(), "non la paga il wallet");
        //La destinazione e' un altro indirizzo
        JSONObject t = tx(WALLET, FEE, conto(WALLET, -FEE), conto(ALTRO, 10_300_000_000L), conto(CONTO_A, -10_300_000_000L))
                .put("instructions", new JSONArray().put(istr(StakingSolana.PROGRAMMA_STAKE, codice(4, 10_300_000_000L), CONTO_A, ALTRO, SYSVAR, SYSVAR, WALLET)));
        assertTrue(StakingSolana.Riconosci(t, WALLET, libro).isEmpty());
        assertEquals(0, new BigDecimal("10").compareTo(libro.get(CONTO_A)), "il libro non è cambiato");
    }

    @Test
    void unContoDiUnAltroNonEDelWallet() {
        JSONObject t = tx(WALLET, FEE, conto(WALLET, -2_000_000_000L - FEE), conto(CONTO_A, 2_000_000_000L))
                .put("instructions", new JSONArray()
                        .put(istr(StakingSolana.PROGRAMMA_SISTEMA, sistema(0, 2_000_000_000L), WALLET, CONTO_A))
                        .put(istr(StakingSolana.PROGRAMMA_STAKE, inizializza(ALTRO), CONTO_A, SYSVAR)));
        assertTrue(StakingSolana.Riconosci(t, WALLET, new HashMap<>()).isEmpty(), "il withdrawer è un altro");
    }

    @Test
    void seIContiNonTornanoNonSiScriveNienteEIlLibroResta() {
        Map<String, BigDecimal> libro = libro(CONTO_A, "10");
        //Il wallet riceve 1 SOL in meno di quello che il conto perde
        JSONObject t = tx(WALLET, FEE, conto(WALLET, 9_300_000_000L - FEE), conto(CONTO_A, -10_300_000_000L))
                .put("instructions", new JSONArray().put(istr(StakingSolana.PROGRAMMA_STAKE, codice(4, 10_300_000_000L), CONTO_A, WALLET, SYSVAR, SYSVAR, WALLET)));
        assertTrue(StakingSolana.Riconosci(t, WALLET, libro).isEmpty());
        assertEquals(0, new BigDecimal("10").compareTo(libro.get(CONTO_A)));
        //Un trasferimento di sistema accanto alla delega (qualcosa che il wallet manda ad altri) non torna e resta com'è
        JSONObject conTrasferimento = delega(WALLET, CONTO_B, 3_000_000_000L)
                .put("instructions", delega(WALLET, CONTO_B, 3_000_000_000L).getJSONArray("instructions")
                        .put(istr(StakingSolana.PROGRAMMA_SISTEMA, sistema(2, 1000L), WALLET, ALTRO)));
        assertTrue(StakingSolana.Riconosci(conTrasferimento, WALLET, new HashMap<>()).isEmpty());
    }

    @Test
    void ilPrelievoSenzaReward() {
        List<StakingSolana.Operazione> ops = StakingSolana.Riconosci(preleva(WALLET, CONTO_A, 10_000_000_000L), WALLET, libro(CONTO_A, "10"));
        assertEquals(0, ops.get(0).reward().signum());
    }

    // ------------------------------------------------------------------------------------------------------ libro e righe

    @Test
    void leRigheSonoIGiroconti_ELaRicompensaEIlLibroSiRicostruisceDaLoro() {
        Map<String, String[]> mappa = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        List<String> ids = new ArrayList<>();
        TransazioneDefi delega = transazione("FirmaDelegaProva", "2025-03-10 10:00:00",
                new StakingSolana.Operazione(CONTO_A, new BigDecimal("10.00228288"), BigDecimal.ZERO, BigDecimal.ZERO));
        assertEquals(2, StakingSolana.Scrivi(Map.of("d", delega), ids, mappa, 0));
        String[] uscita = mappa.values().stream().filter(v -> v[4].equals("Wallet")).findFirst().orElseThrow();
        String[] entrata = mappa.values().stream().filter(v -> v[4].equals(StakingSolana.SOTTOWALLET)).findFirst().orElseThrow();
        assertTrue(uscita[0].endsWith("_TI") && entrata[0].endsWith("_TI"));
        assertTrue(uscita[0].compareToIgnoreCase(entrata[0]) < 0, "prima l'uscita, poi l'entrata");
        assertEquals(entrata[0], uscita[20]);
        assertEquals(uscita[0], entrata[20]);
        assertEquals(CONTO_A, Derivati.Dati(entrata).get(StakingSolana.CHIAVE_CONTO));
        assertEquals(StakingSolana.NOTA_TI, uscita[21]);
        assertEquals(0, new BigDecimal("-10.00228288").compareTo(new BigDecimal(uscita[10])));
        assertEquals(0, new BigDecimal("10.00228288").compareTo(StakingSolana.Libro(mappa.values(), WALLET).get(CONTO_A)));

        //Il prelievo: capitale indietro e ricompensa
        TransazioneDefi preleva = transazione("FirmaPrelievoProva", "2025-09-10 10:00:00",
                new StakingSolana.Operazione(CONTO_A, BigDecimal.ZERO, new BigDecimal("10.00228288"), new BigDecimal("0.4")));
        assertEquals(3, StakingSolana.Scrivi(Map.of("p", preleva), ids, mappa, 0));
        String[] reward = mappa.values().stream().filter(v -> v[0].endsWith("_RW")).findFirst().orElseThrow();
        assertEquals("STAKING REWARD", reward[5]);
        assertEquals("Wallet", reward[4]);
        assertEquals("SOL", reward[11]);
        assertEquals(0, new BigDecimal("0.4").compareTo(new BigDecimal(reward[13])));
        assertEquals(CONTO_A, Derivati.Dati(reward).get(StakingSolana.CHIAVE_CONTO));
        assertTrue(StakingSolana.Libro(mappa.values(), WALLET).isEmpty(), "chiuso il conto il libro è vuoto");
        assertEquals(5, mappa.size());
    }

    @Test
    void ilLibroNonMescolaWalletEContiEGliAltriSottowallet() {
        List<String[]> archivio = new ArrayList<>();
        archivio.add(riga(WALLET, StakingSolana.SOTTOWALLET, "", "", "SOL", "5", CONTO_A));
        archivio.add(riga(WALLET, StakingSolana.SOTTOWALLET, "", "", "SOL", "7", CONTO_B));
        archivio.add(riga(WALLET, StakingSolana.SOTTOWALLET, "SOL", "-2", "", "", CONTO_A));
        archivio.add(riga(ALTRO, StakingSolana.SOTTOWALLET, "", "", "SOL", "100", CONTO_A));
        archivio.add(riga(WALLET, "Wallet", "", "", "SOL", "100", CONTO_A));
        archivio.add(riga(WALLET, StakingSolana.SOTTOWALLET, "", "", "SOL", "100", ""));
        Map<String, BigDecimal> libro = StakingSolana.Libro(archivio, WALLET);
        assertEquals(0, new BigDecimal("3").compareTo(libro.get(CONTO_A)));
        assertEquals(0, new BigDecimal("7").compareTo(libro.get(CONTO_B)));
        assertEquals(2, libro.size(), "senza il conto nel campo dati la riga non conta");
        assertTrue(StakingSolana.Libro(archivio, null).isEmpty());
        assertTrue(StakingSolana.Libro(archivio, "walletprova").isEmpty(), "le maiuscole contano");
    }

    // ------------------------------------------------------------------------------------------------------ l'importazione Solana

    /** Come {@code Trans_Solana.parseTransactions}, privata. */
    @SuppressWarnings("unchecked")
    private static Map<String, TransazioneDefi> importa(JSONObject... transazioni) throws Exception {
        JSONArray a = new JSONArray();
        for (JSONObject t : transazioni) a.put(t);
        java.lang.reflect.Method m = Trans_Solana.class.getDeclaredMethod("parseTransactions", JSONArray.class, String.class);
        m.setAccessible(true);
        return (Map<String, TransazioneDefi>) m.invoke(null, a, WALLET);
    }

    @Test
    void dallImportazioneLaDelegaNonDiventaUnaGambaSolEIlPrelievoUsaIlLibroDellaDelega() throws Exception {
        Principale.MappaCryptoWallet.clear();
        JSONObject d = delega(WALLET, CONTO_A, 10_002_282_880L).put("signature", "FirmaDelegaProva").put("timestamp", 1741600800L)
                .put("slot", 300).put("description", "");
        JSONObject p = preleva(WALLET, CONTO_A, 10_402_282_880L).put("signature", "FirmaPrelievoProva").put("timestamp", 1757498400L)
                .put("slot", 400).put("description", "");
        Map<String, TransazioneDefi> t = importa(d, p);
        TransazioneDefi td = t.get(WALLET + ".FirmaDelegaProva");
        TransazioneDefi tp = t.get(WALLET + ".FirmaPrelievoProva");
        assertNotNull(td);
        assertNotNull(tp);
        assertEquals(1, td.Staking.size());
        assertEquals(0, new BigDecimal("10.00228288").compareTo(td.Staking.get(0).versato()));
        assertEquals(1, tp.Staking.size(), "il libro ricorda la delega della transazione prima, nello stesso passaggio");
        assertEquals(0, new BigDecimal("10.00228288").compareTo(tp.Staking.get(0).capitale()));
        assertEquals(0, new BigDecimal("0.4").compareTo(tp.Staking.get(0).reward()));
        assertEquals(0, new BigDecimal("-0.000005").compareTo(new BigDecimal(td.QtaCommissioni)), "resta la commissione di rete");
        assertEquals(0, solNelloScambio(td).signum(), "nessuna gamba SOL: il SOL va nel sottowallet");
        assertEquals(0, solNelloScambio(tp).signum());
    }

    @Test
    void unPrelievoSenzaDelegaNelLibroRestaUnDepositoDiSol() throws Exception {
        Principale.MappaCryptoWallet.clear();
        JSONObject p = preleva(WALLET, CONTO_A, 10_402_282_880L).put("signature", "FirmaPrelievoProva").put("timestamp", 1757498400L)
                .put("slot", 400).put("description", "");
        TransazioneDefi tp = importa(p).get(WALLET + ".FirmaPrelievoProva");
        assertNotNull(tp);
        assertTrue(tp.Staking.isEmpty());
        assertEquals(0, new BigDecimal("10.402282880").compareTo(solNelloScambio(tp)), "come prima: un deposito di SOL");
    }

    @Test
    void unaTransazioneDiStakingSenzaGambeHaSoloLaCommissioneENonApreDialoghi() throws Exception {
        Principale.MappaCryptoWallet.clear();
        //Disattivazione: nessun movimento di SOL, non è una forma che si scrive, ma non deve essere «non contemplata»
        JSONObject disattiva = tx(WALLET, FEE, conto(WALLET, -FEE))
                .put("instructions", new JSONArray().put(istr(StakingSolana.PROGRAMMA_STAKE, codice(5), CONTO_A, SYSVAR, WALLET)))
                .put("signature", "FirmaDisattivaProva").put("timestamp", 1741600800L).put("slot", 300).put("description", "");
        JSONObject d = delega(WALLET, CONTO_B, 3_000_000_000L).put("signature", "FirmaDelegaDueProva").put("timestamp", 1741600900L)
                .put("slot", 301).put("description", "");
        Map<String, TransazioneDefi> t = importa(disattiva, d);
        for (String firma : new String[]{"FirmaDisattivaProva", "FirmaDelegaDueProva"}) {
            TransazioneDefi td = t.get(WALLET + "." + firma);
            assertNotNull(td, firma);
            assertEquals("Staking", td.TipoTransazione);
            List<String[]> righe = td.RitornaRigheTabella();
            assertEquals(1, righe.size(), "solo la commissione di rete: " + firma);
            assertTrue(righe.get(0)[0].endsWith("_CM"));
        }
    }

    @SuppressWarnings("unchecked")
    private static BigDecimal solNelloScambio(TransazioneDefi t) throws Exception {
        java.lang.reflect.Field f = TransazioneDefi.class.getDeclaredField("MappaToken");
        f.setAccessible(true);
        BigDecimal somma = BigDecimal.ZERO;
        for (TransazioneDefi.ValoriToken v : ((Map<String, TransazioneDefi.ValoriToken>) f.get(t)).values()) {
            if ("SOL".equals(v.Moneta)) somma = somma.add(new BigDecimal(v.Qta));
        }
        return somma;
    }

    // ------------------------------------------------------------------------------------------------------ costruzione

    private static Map<String, BigDecimal> libro(String conto, String capitale) {
        Map<String, BigDecimal> l = new HashMap<>();
        l.put(conto, new BigDecimal(capitale));
        return l;
    }

    /** createAccount + initialize + delegate, come fa un wallet: {@code lamport} è il versato, affitto compreso. */
    private static JSONObject delega(String wallet, String conto, long lamport) {
        return tx(wallet, FEE, conto(wallet, -lamport - FEE), conto(conto, lamport))
                .put("instructions", new JSONArray()
                        .put(istr(StakingSolana.PROGRAMMA_COMPUTE, ""))
                        .put(istr(StakingSolana.PROGRAMMA_SISTEMA, sistema(0, lamport), wallet, conto))
                        .put(istr(StakingSolana.PROGRAMMA_STAKE, inizializza(wallet), conto, SYSVAR))
                        .put(istr(StakingSolana.PROGRAMMA_STAKE, codice(2), conto, VALIDATORE, SYSVAR, SYSVAR, SYSVAR, wallet)));
    }

    /** Prelievo di {@code lamport} dal conto al wallet, con l'ordine dei conti della transazione vera: conto, destinazione, clock, storia, autorità. */
    private static JSONObject preleva(String chiPaga, String conto, long lamport) {
        return tx(chiPaga, FEE, conto(WALLET, lamport - (chiPaga.equals(WALLET) ? FEE : 0)), conto(conto, -lamport))
                .put("instructions", new JSONArray()
                        .put(istr(StakingSolana.PROGRAMMA_COMPUTE, ""))
                        .put(istr(StakingSolana.PROGRAMMA_STAKE, codice(4, lamport), conto, WALLET, SYSVAR, SYSVAR, WALLET)));
    }

    private static JSONObject tx(String feePayer, long fee, JSONObject... conti) {
        JSONArray ad = new JSONArray();
        for (JSONObject c : conti) ad.put(c);
        return new JSONObject().put("feePayer", feePayer).put("fee", fee).put("accountData", ad);
    }

    private static JSONObject conto(String account, long lamport) {
        return new JSONObject().put("account", account).put("nativeBalanceChange", lamport).put("tokenBalanceChanges", new JSONArray());
    }

    private static JSONObject istr(String programma, String dati, String... account) {
        return new JSONObject().put("programId", programma).put("data", dati)
                .put("accounts", new JSONArray(Arrays.asList(account))).put("innerInstructions", new JSONArray());
    }

    /** Dati di un'istruzione di staking: il codice u32 little endian. */
    private static String codice(int c) {
        return base58(new byte[]{(byte) c, 0, 0, 0});
    }

    /** Il prelievo: codice 4 e i lamport u64 little endian (12 byte, come nelle transazioni vere). */
    private static String codice(int c, long lamport) {
        byte[] b = new byte[12];
        b[0] = (byte) c;
        for (int i = 0; i < 8; i++) b[4 + i] = (byte) (lamport >>> (8 * i));
        return base58(b);
    }

    /** Initialize: 116 byte, codice 0, staker, withdrawer, blocco. */
    private static String inizializza(String withdrawer) {
        byte[] b = new byte[116];
        byte[] w = Trans_Solana.DecodificaBase58(withdrawer);
        System.arraycopy(w, 0, b, 4, 32);
        System.arraycopy(w, 0, b, 36, 32);
        return base58(b);
    }

    /** createAccount (codice 0, 52 byte) o trasferimento (codice 2) del programma di sistema. */
    private static String sistema(int c, long lamport) {
        byte[] b = new byte[c == 0 ? 52 : 12];
        b[0] = (byte) c;
        for (int i = 0; i < 8; i++) b[4 + i] = (byte) (lamport >>> (8 * i));
        return base58(b);
    }

    private static String indirizzo(int seme) {
        byte[] b = new byte[32];
        Arrays.fill(b, (byte) seme);
        b[0] = (byte) (0x80 | seme);
        return base58(b);
    }

    private static String base58(byte[] b) {
        String alfabeto = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz";
        StringBuilder s = new StringBuilder();
        BigInteger v = new BigInteger(1, b);
        BigInteger base = BigInteger.valueOf(58);
        while (v.signum() > 0) {
            BigInteger[] qr = v.divideAndRemainder(base);
            s.append(alfabeto.charAt(qr[1].intValue()));
            v = qr[0];
        }
        for (int i = 0; i < b.length && b[i] == 0; i++) s.append('1');
        return s.reverse().toString();
    }

    private static TransazioneDefi transazione(String firma, String dataOra, StakingSolana.Operazione... ops) {
        TransazioneDefi t = new TransazioneDefi();
        t.Wallet = WALLET;
        t.Rete = "SOL";
        t.HashTransazione = firma;
        t.DataOra = dataOra;
        t.Blocco = "12345";
        t.Staking = new ArrayList<>(Arrays.asList(ops));
        return t;
    }

    /** Una riga dell'archivio: {@code qtaU} uscita (moneta in {@code monetaU}) o {@code qtaE} entrata, con il conto nel campo dati. */
    private static String[] riga(String wallet, String sotto, String monetaU, String qtaU, String monetaE, String qtaE, String conto) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[3] = wallet + " (SOL)";
        v[4] = sotto;
        v[8] = monetaU;
        v[10] = monetaU.isEmpty() ? "" : qtaU;
        v[11] = monetaE;
        v[13] = monetaE.isEmpty() ? "" : qtaE;
        if (!conto.isEmpty()) {
            Map<String, String> d = new HashMap<>();
            d.put(StakingSolana.CHIAVE_CONTO, conto);
            Derivati.ImpostaDati(v, d);
        }
        return v;
    }
}
