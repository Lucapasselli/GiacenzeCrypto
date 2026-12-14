package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.json.JSONArray;
import org.json.JSONObject;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Il SOL dell'affitto delle posizioni di liquidità nel sottowallet «Deposito cauzionale» (decisione dell'utente del 13/12/2026):
 * quanto si sposta conto per conto ({@link CauzionePosizioni#Applica}), il libro, le righe del giroconto e la loro
 * scrittura. Transazioni in formato Helius, indirizzi e importi inventati.
 */
class CauzionePosizioniTest {

    private static final String WALLET = "WalletProva111111111111111111111111111111111";
    private static final String ALTRO_WALLET = "AltroWalletProva1111111111111111111111111111";
    private static final String FIRMA_APERTURA = "FirmaAperturaProva1111111111111111111111111111111111111111111111111111111";
    private static final String FIRMA_CHIUSURA = "FirmaChiusuraProva1111111111111111111111111111111111111111111111111111111";
    private static final String SOTTO = CauzionePosizioni.SOTTOWALLET;
    private static final String CONTO_PROVA = "ContoPosizioneProva";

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

    private static final String WHIRLPOOL = Trans_Solana.PROGRAMMA_WHIRLPOOL;
    private static final String TOKEN2022 = "TokenzQdBNbLqP5VEhdkAS6EPFLC1PHnBqCXEpPxuEb";
    private static final String POOL = indirizzo(20);
    private static final String POSIZIONE = indirizzo(21);
    private static final String MINT_POSIZIONE = indirizzo(22);
    private static final String CONTO_NFT = indirizzo(23);
    private static final String TICK_ARRAY = indirizzo(24);

    // ------------------------------------------------------------------------------------------------------ dalla transazione

    @Test
    void laVariazioneDeiContiDellaPosizioneEQuelloCheSiSposta() {
        JSONObject apertura = apertura(WALLET);
        //Posizione 0,00239424 + mint 0,00294132 + tick array 0,00155904 = 0,0068946: il conto dell'NFT (0,00151384) è un conto token e resta
        //nella compensazione di sempre, non nella cauzione
        assertEquals(0, new BigDecimal("0.0068946").compareTo(Trans_Solana.VariazioneSolContiPosizione(apertura, WALLET)));
        assertEquals(0, new BigDecimal("0.00840844").compareTo(Trans_Solana.VariazioneSolContiTokenPropri(apertura, WALLET)));
        assertEquals(0, new BigDecimal("-0.0068946").compareTo(Trans_Solana.VariazioneSolContiPosizione(chiusura(WALLET), WALLET)));
    }

    @Test
    void senzaPosizioneOSeNonPagaIlWalletNonCEntraNiente() {
        JSONObject senza = tx(WALLET, 5000, conto(WALLET, -1005000L), conto(POSIZIONE, 1000000L)).put("instructions", new JSONArray());
        assertEquals(0, Trans_Solana.VariazioneSolContiPosizione(senza, WALLET).signum());
        JSONObject pagaAltri = apertura(ALTRO_WALLET);
        assertEquals(0, Trans_Solana.VariazioneSolContiPosizione(pagaAltri, WALLET).signum(), "chi paga è un altro: l'affitto non è uscito dal wallet");
    }

    // ------------------------------------------------------------------------------------------------------ quanto si sposta

    @Test
    void versandoSiSpostaTuttoRestituendoSoloQuelloCheCEraNelLibroDelConto() {
        BigDecimal affitto = new BigDecimal("0.0068946");
        Map<String, BigDecimal> libro = new java.util.HashMap<>();
        CauzionePosizioni.Esito apre = CauzionePosizioni.Applica(Map.of("A", affitto), libro);
        assertEquals(0, affitto.compareTo(apre.netto()), "versando: sempre tutto");
        assertEquals(0, affitto.compareTo(libro.get("A")));
        CauzionePosizioni.Esito chiude = CauzionePosizioni.Applica(Map.of("A", affitto.negate()), libro);
        assertEquals(0, affitto.negate().compareTo(chiude.netto()), "chiusura: tutto indietro");
        assertTrue(libro.isEmpty());
        //Il conto ha meno di quello che rende: torna solo quello
        libro.put("B", new BigDecimal("0.003"));
        assertEquals(0, new BigDecimal("-0.003").compareTo(CauzionePosizioni.Applica(Map.of("B", affitto.negate()), libro).netto()));
        //Conto non nel libro (posizione aperta da un'importazione precedente): niente da riportare, il rimborso resta nella gamba SOL
        CauzionePosizioni.Esito vecchia = CauzionePosizioni.Applica(Map.of("C", affitto.negate()), new java.util.HashMap<>());
        assertEquals(0, vecchia.netto().signum());
        assertTrue(vecchia.segnati().isEmpty());
        assertEquals(0, CauzionePosizioni.Applica(null, libro).netto().signum());
    }

    @Test
    void unaPosizioneVecchiaNonConsumaIlDepositoDiUnaNuova() {
        //Il caso che un solo saldo per wallet sbaglierebbe: B è nuova (deposito 0,0069), A è vecchia (niente nel libro)
        Map<String, BigDecimal> libro = new java.util.HashMap<>();
        CauzionePosizioni.Applica(Map.of("B", new BigDecimal("0.0069")), libro);
        CauzionePosizioni.Esito chiudeA = CauzionePosizioni.Applica(Map.of("A", new BigDecimal("-0.0069")), libro);
        assertEquals(0, chiudeA.netto().signum(), "A non ha niente nel libro: il suo rimborso non tocca B");
        assertEquals(0, new BigDecimal("0.0069").compareTo(libro.get("B")));
        assertEquals(0, new BigDecimal("-0.0069").compareTo(CauzionePosizioni.Applica(Map.of("B", new BigDecimal("-0.0069")), libro).netto()));
    }

    @Test
    void ilLibroSiRicostruisceDalCampoDatiDelWalletConto() {
        List<String[]> archivio = new ArrayList<>();
        archivio.add(rigaConLibro(WALLET, "A:0.0068946"));
        archivio.add(rigaConLibro(WALLET, "A:-0.002,B:0.005"));
        archivio.add(rigaConLibro(ALTRO_WALLET, "A:5"));
        archivio.add(rigaConLibro(WALLET, ""));
        Map<String, BigDecimal> libro = CauzionePosizioni.Libro(archivio, WALLET);
        assertEquals(0, new BigDecimal("0.0048946").compareTo(libro.get("A")));
        assertEquals(0, new BigDecimal("0.005").compareTo(libro.get("B")));
        assertEquals(0, new BigDecimal("5").compareTo(CauzionePosizioni.Libro(archivio, ALTRO_WALLET).get("A")));
        assertTrue(CauzionePosizioni.Libro(archivio, "waLLetprova").isEmpty(), "gli indirizzi Solana distinguono le maiuscole");
        assertTrue(CauzionePosizioni.Libro(archivio, null).isEmpty());
    }

    private static String[] rigaConLibro(String wallet, String conti) {
        String[] v = riga("x", wallet, SOTTO, "", "", "SOL", "1");
        if (!conti.isEmpty()) {
            Map<String, String> d = new java.util.LinkedHashMap<>();
            d.put(CauzionePosizioni.CHIAVE, conti);
            Derivati.ImpostaDati(v, d);
        }
        return v;
    }

    // ------------------------------------------------------------------------------------------------------ le righe

    @Test
    void versandoLUscitaVieneDalWalletELEntrataVaNelSottowallet() {
        TransazioneDefi t = transazione(FIRMA_APERTURA, "2024-01-05 15:42:36", new BigDecimal("0.0068946"));
        Map<String, String[]> mappa = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        List<String[]> righe = CauzionePosizioni.Righe(t, mappa);
        assertEquals(2, righe.size());
        String[] uscita = righe.get(0), entrata = righe.get(1);
        assertTrue(uscita[0].endsWith("_TI") && entrata[0].endsWith("_TI"), "giroconti");
        assertTrue(uscita[0].contains("_BC.SOL." + WALLET + "." + FIRMA_APERTURA + "_"), "stesso identificativo delle righe della transazione: " + uscita[0]);
        assertTrue(uscita[0].compareToIgnoreCase(entrata[0]) < 0, "prima l'uscita, poi l'entrata");
        assertEquals(WALLET + " (SOL)", uscita[3]);
        assertEquals("Wallet", uscita[4]);
        assertEquals(SOTTO, entrata[4]);
        assertEquals("SOL", uscita[8]);
        assertEquals(0, new BigDecimal("-0.0068946").compareTo(new BigDecimal(uscita[10])));
        assertEquals("", uscita[11]);
        assertEquals("SOL", entrata[11]);
        assertEquals(0, new BigDecimal("0.0068946").compareTo(new BigDecimal(entrata[13])));
        assertEquals(CauzionePosizioni.NOTA, uscita[21]);
        assertEquals(FIRMA_APERTURA, entrata[24]);
        assertEquals("12345", uscita[23], "il blocco: l'aggiornamento del wallet riparte dal più alto");
        assertEquals("SOL", entrata[34]);
    }

    @Test
    void restituendoSiInvertonoIVersi() {
        TransazioneDefi t = transazione(FIRMA_CHIUSURA, "2024-04-12 10:15:20", new BigDecimal("-0.0068946"));
        List<String[]> righe = CauzionePosizioni.Righe(t, new TreeMap<>());
        assertEquals(SOTTO, righe.get(0)[4], "esce dal sottowallet");
        assertEquals("Wallet", righe.get(1)[4], "e rientra nel wallet");
        assertEquals(0, new BigDecimal("0.0068946").compareTo(new BigDecimal(righe.get(1)[13])));
    }

    @Test
    void ilPrezzoDelSolLoPrendeDalloScambioDellaStessaTransazione() {
        TransazioneDefi t = transazione(FIRMA_CHIUSURA, "2024-04-12 10:15:20", new BigDecimal("-0.01"));
        Map<String, String[]> mappa = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        String[] scambio = riga("20240412101520_BC.SOL." + WALLET + "." + FIRMA_CHIUSURA + "_2_1_SC", WALLET, "Wallet", "", "", "SOL", "1");
        scambio[15] = "160.00";
        scambio[24] = FIRMA_CHIUSURA;
        mappa.put(scambio[0], scambio);
        String[] altraTransazione = riga("20240101000000_X_1_1_SC", WALLET, "Wallet", "", "", "SOL", "1");
        altraTransazione[15] = "999.00";
        altraTransazione[24] = FIRMA_APERTURA;
        mappa.put(altraTransazione[0], altraTransazione);
        List<String[]> righe = CauzionePosizioni.Righe(t, mappa);
        assertEquals("1.60", righe.get(0)[15], "0,01 SOL a 160 euro");
        assertEquals("1.60", righe.get(1)[15]);
    }

    // ------------------------------------------------------------------------------------------------------ la scrittura

    @Test
    void scrivendoLeRigheSonoCollegateIlSaldoSaleEScendeEILGiroSiChiude() {
        Map<String, String[]> mappa = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        List<String> ids = new ArrayList<>();
        Map<String, TransazioneDefi> apertura = Map.of("a", transazione(FIRMA_APERTURA, "2024-01-05 15:42:36", new BigDecimal("0.0068946")));
        assertEquals(2, CauzionePosizioni.Scrivi(apertura, ids, mappa, 0));
        assertEquals(2, ids.size());
        assertEquals(0, new BigDecimal("0.0068946").compareTo(CauzionePosizioni.Libro(mappa.values(), WALLET).get(CONTO_PROVA)));
        for (String[] r : mappa.values()) {
            assertFalse(r[20].isBlank());
            assertEquals(r[0], mappa.get(r[20])[20], "il collegamento è nei due versi");
        }
        Map<String, TransazioneDefi> chiusura = Map.of("c", transazione(FIRMA_CHIUSURA, "2024-04-12 10:15:20", new BigDecimal("-0.0068946")));
        assertEquals(2, CauzionePosizioni.Scrivi(chiusura, ids, mappa, 0));
        assertEquals(4, mappa.size());
        assertTrue(CauzionePosizioni.Libro(mappa.values(), WALLET).isEmpty(), "chiusa la posizione il sottowallet è a zero");
        //Una transazione senza niente da spostare non scrive
        assertEquals(0, CauzionePosizioni.Scrivi(Map.of("z", transazione(FIRMA_CHIUSURA, "2024-04-12 10:15:20", BigDecimal.ZERO)), ids, mappa, 0));
    }

    @Test
    void ilSecondoGiroNellaStessaSecondaTransazioneNonSovrascriveIlPrimo() {
        Map<String, String[]> mappa = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        List<String> ids = new ArrayList<>();
        Map<String, TransazioneDefi> due = new TreeMap<>();
        due.put("a", transazione(FIRMA_APERTURA, "2024-01-05 15:42:36", new BigDecimal("0.0068946")));
        due.put("b", transazione(FIRMA_APERTURA, "2024-01-05 15:42:36", new BigDecimal("0.0068946")));
        assertEquals(4, CauzionePosizioni.Scrivi(due, ids, mappa, 0));
        assertEquals(4, mappa.size(), "ID resi univoci");
    }

    // ------------------------------------------------------------------------------------------------------ l'importazione Solana

    /** Come {@code Trans_Solana.parseTransactions}, privata: apertura e chiusura di una posizione senza token, solo l'affitto dei tick array. */
    @SuppressWarnings("unchecked")
    private static Map<String, TransazioneDefi> importa(JSONObject... transazioni) throws Exception {
        JSONArray a = new JSONArray();
        for (JSONObject t : transazioni) a.put(t);
        java.lang.reflect.Method m = Trans_Solana.class.getDeclaredMethod("parseTransactions", JSONArray.class, String.class);
        m.setAccessible(true);
        return (Map<String, TransazioneDefi>) m.invoke(null, a, WALLET);
    }

    /** Aumento di liquidità senza token che fa crescere un tick array: il wallet versa {@code lamport} ai conti della posizione. */
    private static JSONObject versamentoTickArray(String firma, long secondo, long lamport) {
        return tx(WALLET, 5000, conto(WALLET, -lamport - 5000L), conto(TICK_ARRAY, lamport))
                .put("signature", firma).put("timestamp", secondo).put("slot", 1000 + secondo % 1000).put("description", "")
                .put("instructions", new JSONArray().put(istr(WHIRLPOOL, anchor("2e9cf3760dcdfbb2"), POOL, WALLET, WALLET, POSIZIONE,
                        CONTO_NFT, indirizzo(40), indirizzo(41), indirizzo(42), indirizzo(43), TICK_ARRAY, TICK_ARRAY)));
    }

    private static JSONObject restituzioneTickArray(String firma, long secondo, long lamport) {
        return tx(WALLET, 5000, conto(WALLET, lamport - 5000L), conto(TICK_ARRAY, -lamport))
                .put("signature", firma).put("timestamp", secondo).put("slot", 1000 + secondo % 1000).put("description", "")
                .put("instructions", new JSONArray().put(istr(WHIRLPOOL, anchor("a026d06f685b2c01"), POOL, WALLET, WALLET, POSIZIONE,
                        CONTO_NFT, indirizzo(40), indirizzo(41), indirizzo(42), indirizzo(43), TICK_ARRAY, TICK_ARRAY)));
    }

    /**
     * Il SOL che la transazione porta nello scambio (la gamba SOL, non la commissione di rete). Si legge dalle monete raccolte
     * dall'importatore: {@code RitornaRigheTabella} classifica e cerca i prezzi, e per una transazione senza token chiede una conferma.
     */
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

    @Test
    void aperturaECchiusuraNellaStessaImportazioneSpostanoLAffittoESiChiudonoAZero() throws Exception {
        Principale.MappaCryptoWallet.clear();
        Map<String, TransazioneDefi> m = importa(versamentoTickArray(FIRMA_APERTURA, 1704465756L, 1_559_040L),
                restituzioneTickArray(FIRMA_CHIUSURA, 1712909720L, 1_559_040L));
        TransazioneDefi ap = m.get(WALLET + "." + FIRMA_APERTURA), ch = m.get(WALLET + "." + FIRMA_CHIUSURA);
        assertEquals(0, new BigDecimal("0.00155904").compareTo(ap.Cauzione));
        assertEquals(0, new BigDecimal("-0.00155904").compareTo(ch.Cauzione), "la chiusura trova nel sottowallet quello che l'apertura ha versato");
        assertEquals(0, solNelloScambio(ap).signum(), "l'affitto non finisce nella gamba SOL");
        assertEquals(0, solNelloScambio(ch).signum());
    }

    @Test
    void unaChiusuraConLAperturaDiUnaVersioneVecchiaRestituisceLAffittoNellaGambaSolCome() throws Exception {
        //Regressione della prova del 13/12: apertura del 2024 con l'affitto già dentro lo scambio, chiusura importata adesso
        Principale.MappaCryptoWallet.clear();
        TransazioneDefi ch = importa(restituzioneTickArray(FIRMA_CHIUSURA, 1712909720L, 1_559_040L)).get(WALLET + "." + FIRMA_CHIUSURA);
        assertEquals(0, ch.Cauzione.signum(), "il sottowallet è vuoto: niente da riportare");
        assertEquals(0, new BigDecimal("0.00155904").compareTo(solNelloScambio(ch)), "come prima: il rimborso entra con lo scambio, e apertura e chiusura tornano coerenti");
    }

    @Test
    void conUnContoParzialeTornaSoloQuelloCheCEEIlRestoNellaGambaSol() throws Exception {
        Principale.MappaCryptoWallet.clear();
        String[] dep = riga("20240105154236_BC.SOL." + WALLET + ".x_900_2_TI", WALLET, SOTTO, "", "", "SOL", "0.001");
        Map<String, String> libroDati = new java.util.LinkedHashMap<>();
        libroDati.put(CauzionePosizioni.CHIAVE, TICK_ARRAY + ":0.001");
        Derivati.ImpostaDati(dep, libroDati);
        Principale.MappaCryptoWallet.put(dep[0], dep);
        try {
            TransazioneDefi ch = importa(restituzioneTickArray(FIRMA_CHIUSURA, 1712909720L, 1_559_040L)).get(WALLET + "." + FIRMA_CHIUSURA);
            assertEquals(0, new BigDecimal("-0.001").compareTo(ch.Cauzione));
            assertEquals(0, new BigDecimal("0.00055904").compareTo(solNelloScambio(ch)), "0,00155904 di rimborso meno 0,001 riportati");
        } finally {
            Principale.MappaCryptoWallet.clear();
        }
    }

    // ------------------------------------------------------------------------------------------------------ Raydium CLMM

    private static final String RAYDIUM = Trans_Solana.PROGRAMMA_RAYDIUM_CLMM;
    private static final String MINT_RAY = indirizzo(50);
    private static final String CONTO_NFT_RAY = indirizzo(51);
    private static final String POSIZIONE_RAY = indirizzo(52);

    /** Apertura con NFT Token-2022, importi della posizione vera del 4/12/2026: mint 3.088.640, conto NFT 1.513.840, posizione 2.077.720. */
    private static JSONObject aperturaRaydium(String firma, long secondo) {
        String[] c = new String[20];
        Arrays.fill(c, indirizzo(60));
        c[0] = WALLET;
        c[2] = MINT_RAY;
        c[3] = CONTO_NFT_RAY;
        c[8] = POSIZIONE_RAY;
        return tx(WALLET, 9000,
                conto(WALLET, -(3_088_640L + 1_513_840L + 2_077_720L + 9000L)),
                conto(MINT_RAY, 3_088_640L),
                conto(CONTO_NFT_RAY, 1_513_840L, saldoToken(CONTO_NFT_RAY, WALLET, MINT_RAY, "1", 0)),
                conto(POSIZIONE_RAY, 2_077_720L))
                .put("signature", firma).put("timestamp", secondo).put("slot", 1000 + secondo % 1000).put("description", "")
                .put("instructions", new JSONArray().put(istr(RAYDIUM, anchor("4dffae527d1dc92e"), c)));
    }

    /** Chiusura: tornano tutti e tre, uguali al lamport. */
    private static JSONObject chiusuraRaydium(String firma, long secondo) {
        String[] c = new String[7];
        Arrays.fill(c, indirizzo(60));
        c[0] = WALLET;
        c[1] = MINT_RAY;
        c[2] = CONTO_NFT_RAY;
        c[3] = POSIZIONE_RAY;
        return tx(WALLET, 9000,
                conto(WALLET, 3_088_640L + 1_513_840L + 2_077_720L - 9000L),
                conto(MINT_RAY, -3_088_640L),
                conto(CONTO_NFT_RAY, -1_513_840L, saldoToken(CONTO_NFT_RAY, WALLET, MINT_RAY, "-1", 0)),
                conto(POSIZIONE_RAY, -2_077_720L))
                .put("signature", firma).put("timestamp", secondo).put("slot", 1000 + secondo % 1000).put("description", "")
                .put("instructions", new JSONArray().put(istr(RAYDIUM, anchor("7b86510031446262"), c)));
    }

    /** Il nome del token dell'NFT non si cerca in rete: la cache dell'importatore lo dà come sconosciuto. */
    @SuppressWarnings("unchecked")
    private static void nftSenzaNome() throws Exception {
        java.lang.reflect.Field f = Trans_Solana.class.getDeclaredField("tokenNameCache");
        f.setAccessible(true);
        ((Map<String, String>) f.get(null)).put(MINT_RAY, "N/A");
    }

    @Test
    void raydiumClmmMintEPosizioneVannoNelDepositoELChiusuraLiRiporta() throws Exception {
        Principale.MappaCryptoWallet.clear();
        nftSenzaNome();
        JSONObject ap = aperturaRaydium(FIRMA_APERTURA, 1733300000L);
        Map<String, BigDecimal> cambi = Trans_Solana.VariazioniContiPosizione(ap, WALLET);
        assertEquals(2, cambi.size(), "mint e posizione, non il conto token dell'NFT");
        assertEquals(0, new BigDecimal("0.00308864").compareTo(cambi.get(MINT_RAY)));
        assertEquals(0, new BigDecimal("0.00207772").compareTo(cambi.get(POSIZIONE_RAY)));
        Map<String, TransazioneDefi> m = importa(ap, chiusuraRaydium(FIRMA_CHIUSURA, 1734100000L));
        TransazioneDefi a = m.get(WALLET + "." + FIRMA_APERTURA), c = m.get(WALLET + "." + FIRMA_CHIUSURA);
        assertEquals(0, new BigDecimal("0.00516636").compareTo(a.Cauzione));
        assertEquals(0, new BigDecimal("-0.00516636").compareTo(c.Cauzione), "la chiusura riporta quello che l'apertura ha versato");
        assertEquals(0, solNelloScambio(a).signum(), "nessuna gamba SOL: il conto token dell'NFT sta nella compensazione dei conti token, il resto nel deposito");
        assertEquals(0, solNelloScambio(c).signum());
    }

    @Test
    void raydiumClmmUnaPosizioneAperturaConUnaVersioneNonVerificataRestaComeEra() throws Exception {
        Principale.MappaCryptoWallet.clear();
        nftSenzaNome();
        //open_position_v2 non è nella tabella: all'apertura niente deposito, alla chiusura niente da riportare (il libro non ha i conti)
        JSONObject apV2 = aperturaRaydium(FIRMA_APERTURA, 1733300000L);
        apV2.getJSONArray("instructions").getJSONObject(0).put("data", anchor("4db84ad67056f1c7"));
        TransazioneDefi a = importa(apV2).get(WALLET + "." + FIRMA_APERTURA);
        assertEquals(0, a.Cauzione.signum());
        TransazioneDefi c = importa(chiusuraRaydium(FIRMA_CHIUSURA, 1734100000L)).get(WALLET + "." + FIRMA_CHIUSURA);
        assertEquals(0, c.Cauzione.signum(), "conti non nel libro: il rimborso resta nella gamba SOL come prima");
        assertEquals(0, new BigDecimal("0.00516636").compareTo(solNelloScambio(c)));
    }

    // ------------------------------------------------------------------------------------------------------ Meteora DLMM

    private static final String METEORA = Trans_Solana.PROGRAMMA_METEORA_DLMM;
    private static final String POSIZIONE_MET = indirizzo(70);

    /** Apertura di una posizione: il wallet versa 21.238.600 lamport al conto della posizione (verificato su una transazione vera). */
    private static JSONObject aperturaMeteora(String firma, long secondo, String disc, int posizionePosizione) {
        String[] c = new String[8];
        Arrays.fill(c, indirizzo(71));
        c[0] = WALLET;
        c[posizionePosizione] = POSIZIONE_MET;
        return tx(WALLET, 9000, conto(WALLET, -(21_238_600L + 9000L)), conto(POSIZIONE_MET, 21_238_600L))
                .put("signature", firma).put("timestamp", secondo).put("slot", 1000 + secondo % 1000).put("description", "")
                .put("instructions", new JSONArray().put(istr(METEORA, anchor(disc), c)));
    }

    private static JSONObject chiusuraMeteora(String firma, long secondo) {
        return tx(WALLET, 9000, conto(WALLET, 21_238_600L - 9000L), conto(POSIZIONE_MET, -21_238_600L))
                .put("signature", firma).put("timestamp", secondo).put("slot", 1000 + secondo % 1000).put("description", "")
                .put("instructions", new JSONArray().put(istr(METEORA, anchor("3b7cd4765b986e9d"), POSIZIONE_MET, WALLET, WALLET,
                        indirizzo(72), METEORA)));
    }

    @Test
    void meteoraDlmmLaPosizioneVaNelDepositoELaChiusuraLaRiporta() throws Exception {
        for (Object[] caso : new Object[][]{{"dbc0ea47bebf6650", 1}, {"2e527d92558de499", 2}}) {
            Principale.MappaCryptoWallet.clear();
            Map<String, TransazioneDefi> m = importa(aperturaMeteora(FIRMA_APERTURA, 1733300000L, (String) caso[0], (Integer) caso[1]),
                    chiusuraMeteora(FIRMA_CHIUSURA, 1734100000L));
            TransazioneDefi a = m.get(WALLET + "." + FIRMA_APERTURA), c = m.get(WALLET + "." + FIRMA_CHIUSURA);
            assertEquals(0, new BigDecimal("0.0212386").compareTo(a.Cauzione), (String) caso[0]);
            assertEquals(0, new BigDecimal("-0.0212386").compareTo(c.Cauzione), "la chiusura riporta quello che l'apertura ha versato");
            assertEquals(0, solNelloScambio(a).signum(), "l'affitto della posizione non è una gamba SOL");
            assertEquals(0, solNelloScambio(c).signum());
        }
    }

    @Test
    void meteoraDlmmUnaChiusuraDiUnaPosizioneAperturaPrimaRestaComeEra() throws Exception {
        Principale.MappaCryptoWallet.clear();
        TransazioneDefi c = importa(chiusuraMeteora(FIRMA_CHIUSURA, 1734100000L)).get(WALLET + "." + FIRMA_CHIUSURA);
        assertEquals(0, c.Cauzione.signum(), "posizione non nel libro");
        assertEquals(0, new BigDecimal("0.0212386").compareTo(solNelloScambio(c)), "il rimborso resta nella gamba SOL");
    }

    // ------------------------------------------------------------------------------------------------------ costruzione

    private static TransazioneDefi transazione(String firma, String dataOra, BigDecimal cauzione) {
        TransazioneDefi t = new TransazioneDefi();
        t.Wallet = WALLET;
        t.Rete = "SOL";
        t.DataOra = dataOra;
        t.HashTransazione = firma;
        t.Blocco = "12345";
        t.Cauzione = cauzione;
        if (cauzione.signum() != 0) t.CauzioneSegnati = Map.of(CONTO_PROVA, cauzione);
        return t;
    }

    private static String[] riga(String id, String wallet, String sotto, String monetaU, String qtaU, String monetaE, String qtaE) {
        String[] v = new String[48];
        Arrays.fill(v, "");
        v[0] = id;
        v[3] = wallet + " (SOL)";
        v[4] = sotto;
        v[8] = monetaU;
        v[10] = qtaU;
        v[11] = monetaE;
        v[13] = qtaE;
        return v;
    }

    private static JSONObject apertura(String chiPaga) {
        return tx(chiPaga, 9871,
                conto(WALLET, -8426524L),
                conto(MINT_POSIZIONE, 2941320L),
                conto(TICK_ARRAY, 1559040L),
                conto(CONTO_NFT, 1513840L, saldoToken(CONTO_NFT, WALLET, MINT_POSIZIONE, "1", 0)),
                conto(POSIZIONE, 2394240L))
                .put("instructions", new JSONArray()
                        .put(istr(WHIRLPOOL, anchor("d42f5f5c726683fa"), chiPaga, WALLET, POSIZIONE, MINT_POSIZIONE, CONTO_NFT, POOL, TOKEN2022))
                        .put(istr(WHIRLPOOL, anchor("effb097cd2c6352b"), POOL, TOKEN2022, TOKEN2022, indirizzo(29), WALLET, POSIZIONE, CONTO_NFT,
                                indirizzo(30), indirizzo(31), indirizzo(32), indirizzo(33), indirizzo(34), indirizzo(35), TICK_ARRAY, TICK_ARRAY)));
    }

    private static JSONObject chiusura(String chiPaga) {
        return tx(chiPaga, 9659,
                conto(WALLET, 21147212L),
                conto(TICK_ARRAY, -1559040L),
                conto(POSIZIONE, -2394240L),
                conto(CONTO_NFT, -1513840L, saldoToken(CONTO_NFT, WALLET, MINT_POSIZIONE, "-1", 0)),
                conto(MINT_POSIZIONE, -2941320L))
                .put("instructions", new JSONArray()
                        .put(istr(WHIRLPOOL, anchor("3a7fbc3e4f52c460"), POOL, TOKEN2022, TOKEN2022, indirizzo(29), WALLET, POSIZIONE, CONTO_NFT,
                                indirizzo(30), indirizzo(31), indirizzo(32), indirizzo(33), indirizzo(34), indirizzo(35), TICK_ARRAY, TICK_ARRAY))
                        .put(istr(WHIRLPOOL, anchor("01b6873b9b1963df"), chiPaga, WALLET, POSIZIONE, MINT_POSIZIONE, CONTO_NFT, TOKEN2022)));
    }

    private static String anchor(String discriminatore) {
        byte[] d = new byte[16];
        for (int i = 0; i < 8; i++) d[i] = (byte) Integer.parseInt(discriminatore.substring(2 * i, 2 * i + 2), 16);
        d[8] = 1;
        return base58(d);
    }

    private static JSONObject tx(String feePayer, long fee, JSONObject... conti) {
        JSONArray ad = new JSONArray();
        for (JSONObject c : conti) ad.put(c);
        return new JSONObject().put("feePayer", feePayer).put("fee", fee).put("accountData", ad);
    }

    private static JSONObject conto(String account, long lamport, JSONObject... saldi) {
        JSONArray tb = new JSONArray();
        for (JSONObject s : saldi) tb.put(s);
        return new JSONObject().put("account", account).put("nativeBalanceChange", lamport).put("tokenBalanceChanges", tb);
    }

    private static JSONObject saldoToken(String tokenAccount, String userAccount, String mint, String quantita, int decimali) {
        return new JSONObject().put("tokenAccount", tokenAccount).put("userAccount", userAccount).put("mint", mint)
                .put("rawTokenAmount", new JSONObject().put("tokenAmount", quantita).put("decimals", decimali));
    }

    private static JSONObject istr(String programma, String dati, String... account) {
        return new JSONObject().put("programId", programma).put("data", dati)
                .put("accounts", new JSONArray(Arrays.asList(account))).put("innerInstructions", new JSONArray());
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
        java.math.BigInteger v = new java.math.BigInteger(1, b);
        java.math.BigInteger base = java.math.BigInteger.valueOf(58);
        while (v.signum() > 0) {
            java.math.BigInteger[] qr = v.divideAndRemainder(base);
            s.append(alfabeto.charAt(qr[1].intValue()));
            v = qr[0];
        }
        for (int i = 0; i < b.length && b[i] == 0; i++) s.append('1');
        return s.reverse().toString();
    }
}
