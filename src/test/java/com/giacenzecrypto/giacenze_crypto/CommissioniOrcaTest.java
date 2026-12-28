package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Le commissioni raccolte dalle posizioni Orca (decisione dell'utente del 13/12/2026): la lettura dalla transazione
 * ({@link CommissioniOrca}), la divisione all'importazione ({@link PosizioniLiquidita#ClassificaOrca}) e la lettura a video per le
 * posizioni già in archivio ({@link Principale_PoolLiquidita#CommissioniOrcaDaCatena}). Importi, date, indirizzi e rete inventati (la forma è quella delle transazioni vere).
 */
class CommissioniOrcaTest {

    private static final String WALLET = "WalletProva111111111111111111111111111111111";
    private static final String NFT_MINT = "MintNftProva1111111111111111111111111111111";
    private static final String NFT_NOME = "OWP (" + NFT_MINT + ")";
    private static final String MINT_USDC = "EPjFWdd5AufqSSqeM2qN1xzybapC8G4wEGGkZwyTDt1v";
    private static final String FIRMA = "FirmaProvaChiusura11111111111111111111111111111111111111111111111111111111";
    private static final String FIRMA_APERTURA = "FirmaProvaApertura11111111111111111111111111111111111111111111111111111111";

    private Map<String, JsonObject> Transazioni = new HashMap<>();
    private final Map<String, String> Cache = new HashMap<>();
    private ValorePosizioniLiquidita.Fonte ReteOriginale;
    private ValorePosizioniLiquidita.Cache CacheOriginale;
    private java.util.function.Supplier<Set<String>> AnniOriginali;

    @BeforeEach
    void prepara() {
        ReteOriginale = ValorePosizioniLiquidita.Rete;
        CacheOriginale = ValorePosizioniLiquidita.Memoria;
        AnniOriginali = AaveAutomatico.AnniConDefinitiva;
        AaveAutomatico.AnniConDefinitiva = Set::of;
        ValorePosizioniLiquidita.Memoria = new ValorePosizioniLiquidita.Cache() {
            @Override
            public String Leggi(String c) {
                return Cache.get(c);
            }

            @Override
            public void Scrivi(String c, String v) {
                Cache.put(c, v);
            }
        };
        ValorePosizioniLiquidita.Rete = new ValorePosizioniLiquidita.Fonte() {
            @Override
            public JsonObject TransazioneSolana(String firma) {
                return Transazioni.get(firma);
            }

            @Override
            public byte[] AccountSolana(String indirizzo) {
                return null;
            }

            @Override
            public int DecimaliSolana(String mint) {
                return 6;
            }

            @Override
            public String ChiamataEvm(String rete, String contratto, String dati, String blocco) {
                return null;
            }

            @Override
            public long BloccoPrima(String rete, long secondo) {
                return 0;
            }

            @Override
            public boolean ConStorico(String rete) {
                return false;
            }
        };
    }

    @AfterEach
    void ripristina() {
        ValorePosizioniLiquidita.Rete = ReteOriginale;
        ValorePosizioniLiquidita.Memoria = CacheOriginale;
        AaveAutomatico.AnniConDefinitiva = AnniOriginali;
    }

    // ------------------------------------------------------------------------------------------------------ transazione inventata

    private static byte[] Discriminatore(String nome) {
        String h = ValorePosizioniLiquidita.Discriminatore(nome);
        byte[] b = new byte[8];
        for (int i = 0; i < 8; i++) b[i] = (byte) Integer.parseInt(h.substring(2 * i, 2 * i + 2), 16);
        return b;
    }

    private static JsonArray Interi(int... n) {
        JsonArray a = new JsonArray();
        for (int i : n) a.add(i);
        return a;
    }

    private static JsonObject Istruzione(int programma, JsonArray conti, byte[] dati) {
        JsonObject o = new JsonObject();
        o.addProperty("programIdIndex", programma);
        o.add("accounts", conti);
        o.addProperty("data", ValorePosizioniLiquidita.Base58(dati));
        return o;
    }

    private static byte[] Trasferimento(long quantita) {
        byte[] d = new byte[9];
        d[0] = 3;
        for (int i = 0; i < 8; i++) d[1 + i] = (byte) (quantita >> (8 * i));
        return d;
    }

    private static JsonObject Saldo(int conto, String mint, int decimali) {
        JsonObject o = new JsonObject();
        o.addProperty("accountIndex", conto);
        o.addProperty("mint", mint);
        JsonObject u = new JsonObject();
        u.addProperty("decimals", decimali);
        o.add("uiTokenAmount", u);
        return o;
    }

    /**
     * Una chiusura: decrease_liquidity e collect_fees (con i suoi due trasferimenti interni, USDC e SOL avvolto), con la forma di una
     * transazione vera, ma con importi inventati. Conti: 0 wallet, 1 programma Whirlpool, 2 programma dei token, 3 conto token dell'NFT, 4 e 5 vault della
     * pool, 6 e 7 conti del wallet, 8 vault di un'altra pool.
     */
    private static JsonObject Chiusura(long commUsdc, long commSol, boolean collectInterno) {
        JsonObject t = new JsonObject(), tx = new JsonObject(), msg = new JsonObject(), meta = new JsonObject();
        JsonArray chiavi = new JsonArray();
        for (String k : new String[]{WALLET, ValorePosizioniLiquidita.PROGRAMMA_WHIRLPOOL, "TokenkegQfeZyiNwAJbNbGKPFXCWuBvf9Ss623VQ5DA",
            "ContoNft", "VaultA", "VaultB", "UtenteA", "UtenteB", "VaultAltro"}) chiavi.add(k);
        msg.add("accountKeys", chiavi);
        JsonArray istruzioni = new JsonArray();
        JsonObject dec = Istruzione(1, Interi(0, 0, 0, 3, 6, 7, 4, 5), Discriminatore("decrease_liquidity"));
        JsonObject col = Istruzione(1, Interi(0, 0, 0, 3, 6, 4, 7, 5, 2), Discriminatore("collect_fees"));
        istruzioni.add(dec);
        istruzioni.add(col);
        msg.add("instructions", istruzioni);
        JsonArray interne = new JsonArray();
        JsonObject g0 = new JsonObject(), g1 = new JsonObject();
        g0.addProperty("index", 0);
        JsonArray i0 = new JsonArray();
        i0.add(Istruzione(2, Interi(4, 6, 0), Trasferimento(100_000_000L)));
        i0.add(Istruzione(2, Interi(5, 7, 0), Trasferimento(700_000_000L)));
        g0.add("instructions", i0);
        g1.addProperty("index", 1);
        JsonArray i1 = new JsonArray();
        i1.add(Istruzione(2, Interi(4, 6, 0), Trasferimento(commUsdc)));
        i1.add(Istruzione(2, Interi(5, 7, 0), Trasferimento(commSol)));
        g1.add("instructions", i1);
        interne.add(g0);
        interne.add(g1);
        if (collectInterno) {
            //Un collect_fees chiamato da un altro programma: non di primo livello
            JsonObject g2 = new JsonObject();
            g2.addProperty("index", 0);
            JsonArray i2 = new JsonArray();
            i2.add(Istruzione(1, Interi(0, 0, 0, 3), Discriminatore("collect_fees")));
            g2.add("instructions", i2);
            interne.add(g2);
        }
        meta.add("innerInstructions", interne);
        JsonArray pre = new JsonArray(), post = new JsonArray();
        pre.add(Saldo(3, NFT_MINT, 0));
        post.add(Saldo(4, MINT_USDC, 6));
        post.add(Saldo(5, ValorePosizioniLiquidita.WSOL, 9));
        meta.add("preTokenBalances", pre);
        meta.add("postTokenBalances", post);
        meta.add("err", com.google.gson.JsonNull.INSTANCE);
        tx.add("message", msg);
        t.add("transaction", tx);
        t.add("meta", meta);
        t.addProperty("blockTime", 1712909720L);
        return t;
    }

    // ------------------------------------------------------------------------------------------------------ lettura

    @Test
    void leggeLeCommissioniPerPosizioneETokenConLeQuantitaEsatte() {
        List<CommissioniOrca.Commissione> l = CommissioniOrca.Leggi(Chiusura(12_500_000L, 80_000_000L, false));
        assertNotNull(l);
        assertEquals(2, l.size(), "una per token, il decrease_liquidity non conta");
        CommissioniOrca.Commissione usdc = l.stream().filter(c -> c.mint().equals(MINT_USDC)).findFirst().orElseThrow();
        CommissioniOrca.Commissione sol = l.stream().filter(CommissioniOrca.Commissione::EOSol).findFirst().orElseThrow();
        assertEquals(NFT_MINT, usdc.nft(), "l'NFT è il mint del quarto conto di collect_fees");
        assertEquals(0, new BigDecimal("12.5").compareTo(usdc.Qta()));
        assertEquals(0, new BigDecimal("0.08").compareTo(sol.Qta()));
    }

    @Test
    void nonSiLeggeConCertezzaNienteDivisione() {
        assertNull(CommissioniOrca.Leggi(Chiusura(1_000_000L, 1_000_000L, true)), "collect_fees non di primo livello");
        JsonObject senzaMint = Chiusura(1_000_000L, 1_000_000L, false);
        senzaMint.getAsJsonObject("meta").getAsJsonArray("preTokenBalances").remove(0);
        assertNull(CommissioniOrca.Leggi(senzaMint), "il conto token dell'NFT non ha il mint");
        assertNull(CommissioniOrca.Leggi(null));
    }

    @Test
    void senzaRaccoltaOTransazioneFallitaLElencoEVuoto() {
        JsonObject fallita = Chiusura(1_000_000L, 1_000_000L, false);
        JsonObject err = new JsonObject();
        err.addProperty("InstructionError", "x");
        fallita.getAsJsonObject("meta").add("err", err);
        assertEquals(0, CommissioniOrca.Leggi(fallita).size());
        JsonObject soloRitiro = Chiusura(1_000_000L, 1_000_000L, false);
        soloRitiro.getAsJsonObject("transaction").getAsJsonObject("message").getAsJsonArray("instructions").remove(1);
        assertEquals(0, CommissioniOrca.Leggi(soloRitiro).size());
    }

    @Test
    void laMemoriaEIlTestoSonoReversibiliEUnaLetturaFallitaNonSiMemorizza() {
        Transazioni.put(FIRMA, Chiusura(12_500_000L, 80_000_000L, false));
        List<CommissioniOrca.Commissione> a = CommissioniOrca.DaFirma(FIRMA);
        assertEquals(2, a.size());
        Transazioni.clear();
        assertEquals(CommissioniOrca.Testo(a), CommissioniOrca.Testo(CommissioniOrca.DaFirma(FIRMA)), "la seconda volta viene dalla memoria");
        assertNull(CommissioniOrca.DaFirma(FIRMA_APERTURA), "transazione che la rete non ha: non si memorizza");
        assertFalse(Cache.containsKey("POSLP|ORCAFEE|" + FIRMA_APERTURA));
        assertEquals("-", CommissioniOrca.Testo(List.of()));
        assertEquals(0, CommissioniOrca.Da("-").size());
        assertNull(CommissioniOrca.Da("guasto"));
    }

    @Test
    void ilFormatoEnhancedDiHeliusRiconosceUnaRaccoltaDiCommissioniAnchePerLeSoleIstruzioniInterne() {
        String disc = ValorePosizioniLiquidita.Base58(Discriminatore("collect_fees"));
        String altra = ValorePosizioniLiquidita.Base58(Discriminatore("decrease_liquidity"));
        org.json.JSONObject diretta = new org.json.JSONObject("{\"instructions\":[{\"programId\":\"" + ValorePosizioniLiquidita.PROGRAMMA_WHIRLPOOL
                + "\",\"data\":\"" + disc + "\"}]}");
        assertTrue(Trans_Solana.HaRaccoltaCommissioniOrca(diretta));
        org.json.JSONObject interna = new org.json.JSONObject("{\"instructions\":[{\"programId\":\"Altro\",\"data\":\"\",\"innerInstructions\":[{\"programId\":\""
                + ValorePosizioniLiquidita.PROGRAMMA_WHIRLPOOL + "\",\"data\":\"" + disc + "\"}]}]}");
        assertTrue(Trans_Solana.HaRaccoltaCommissioniOrca(interna));
        org.json.JSONObject soloRitiro = new org.json.JSONObject("{\"instructions\":[{\"programId\":\"" + ValorePosizioniLiquidita.PROGRAMMA_WHIRLPOOL
                + "\",\"data\":\"" + altra + "\"}]}");
        assertFalse(Trans_Solana.HaRaccoltaCommissioniOrca(soloRitiro), "il ritiro del capitale non basta");
        assertFalse(Trans_Solana.HaRaccoltaCommissioniOrca(new org.json.JSONObject("{}")));
    }

    // ------------------------------------------------------------------------------------------------------ righe inventate

    private static String[] Riga(String id, String cat, String dataOra) {
        String[] v = new String[48];
        Arrays.fill(v, "");
        v[0] = id.replace("CAT", cat);
        v[1] = dataOra;
        v[3] = WALLET + " (SOL)";
        v[4] = "Wallet";
        v[24] = FIRMA;
        v[32] = "SI";
        v[34] = "SOL";
        return v;
    }

    /** Le due gambe di una chiusura come le scrive l'importazione: l'NFT diviso 40/60 fra USDC (100 €) e SOL (150 €). */
    private static List<String[]> RigheChiusura() {
        String base = "20240412101520_BC.SOL." + WALLET + "." + FIRMA;
        String[] u = Riga(base + "_1_1_CAT", "SC", "2024-04-12 10:15");
        u[5] = "VENDITA NFT";
        u[8] = NFT_NOME; u[9] = "NFT"; u[10] = "-0.4"; u[25] = "Orca Whirlpool Position"; u[26] = NFT_MINT;
        u[11] = "USDC"; u[12] = "Crypto"; u[13] = "110"; u[27] = "USD Coin"; u[28] = MINT_USDC;
        u[15] = "100.00";
        String[] s = Riga(base + "_2_1_CAT", "SC", "2024-04-12 10:15");
        s[5] = "VENDITA NFT";
        s[8] = NFT_NOME; s[9] = "NFT"; s[10] = "-0.6"; s[25] = "Orca Whirlpool Position"; s[26] = NFT_MINT;
        s[11] = "SOL"; s[12] = "Crypto"; s[13] = "1.05"; s[27] = "SOL"; s[28] = "SOL";
        s[15] = "150.00";
        return new ArrayList<>(List.of(u, s));
    }

    private static Map<String, String[]> Mappa(List<String[]> righe) {
        Map<String, String[]> m = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (String[] v : righe) m.put(v[0], v);
        return m;
    }

    private static List<String> Ids(List<String[]> righe) {
        List<String> l = new ArrayList<>();
        for (String[] v : righe) l.add(v[0]);
        return l;
    }

    private static BigDecimal N(String s) {
        return new BigDecimal(s.trim());
    }

    // ------------------------------------------------------------------------------------------------------ divisione all'importazione

    @Test
    void laChiusuraSiDivideInCapitaleECommissioniChePareggiaoConLeRigheOriginali() {
        Transazioni.put(FIRMA, Chiusura(12_500_000L, 80_000_000L, false));
        List<String[]> righe = RigheChiusura();
        Map<String, String[]> mappa = Mappa(righe);
        assertEquals(1, PosizioniLiquidita.ClassificaOrca(Ids(righe), mappa, Set.of(FIRMA)));
        assertEquals(4, mappa.size(), "due righe di capitale e due di commissioni");
        BigDecimal qtaUsdc = BigDecimal.ZERO, qtaSol = BigDecimal.ZERO, valore = BigDecimal.ZERO, nft = BigDecimal.ZERO;
        int reward = 0;
        for (String[] v : mappa.values()) {
            valore = valore.add(N(v[15]));
            if (PosizioniLiquidita.CAMPO5_REWARD.equals(v[5])) {
                reward++;
                assertTrue(v[0].endsWith("_DC"), v[0]);
                assertEquals(PosizioniLiquidita.CAMPO18_REWARD, v[18]);
                assertEquals("", v[8], "una reward non ha la gamba dell'NFT");
                assertEquals("", v[10]);
                assertFalse(v[20].isEmpty(), "collegata alle righe di capitale");
            } else {
                assertEquals("VENDITA NFT", v[5], "il capitale resta com'era");
                nft = nft.add(N(v[10]).abs());
            }
            if (v[11].equals("USDC")) qtaUsdc = qtaUsdc.add(N(v[13]));
            if (v[11].equals("SOL")) qtaSol = qtaSol.add(N(v[13]));
        }
        assertEquals(2, reward);
        assertEquals(0, new BigDecimal("110").compareTo(qtaUsdc), "capitale più commissioni = l'importo di prima");
        assertEquals(0, new BigDecimal("1.05").compareTo(qtaSol));
        assertEquals(0, new BigDecimal("250.00").compareTo(valore.setScale(2, java.math.RoundingMode.HALF_UP)), "i valori si dividono in proporzione, il totale resta");
        assertEquals(0, BigDecimal.ONE.compareTo(nft.setScale(6, java.math.RoundingMode.HALF_UP)), "l'NFT resta intero, diviso fra le gambe di capitale");
        String[] capUsdc = mappa.values().stream().filter(v -> v[11].equals("USDC") && !PosizioniLiquidita.CAMPO5_REWARD.equals(v[5])).findFirst().orElseThrow();
        assertEquals(0, new BigDecimal("97.5").compareTo(N(capUsdc[13])), "110 meno 12,5");
        String[] rewUsdc = mappa.values().stream().filter(v -> v[11].equals("USDC") && PosizioniLiquidita.CAMPO5_REWARD.equals(v[5])).findFirst().orElseThrow();
        assertEquals(0, new BigDecimal("12.5").compareTo(N(rewUsdc[13])));
        assertTrue(rewUsdc[0].compareToIgnoreCase(capUsdc[0]) < 0 || rewUsdc[0].contains("0000"), "la reward ha il quarto campo dell'ID sotto quello del capitale");
        assertTrue(Derivati.Dati(mappa.values().stream().filter(v -> v[20].length() > 0 && Derivati.Dati(v).containsKey(PosizioniLiquidita.CHIAVE_ORIGINALI)).findFirst().orElseThrow())
                .containsKey(PosizioniLiquidita.CHIAVE_ORIGINALI), "gli originali sono codificati per l'annullamento");
    }

    @Test
    void laSezioneVedeLeRewardEOgniCosaTornaNelRisultato() throws Exception {
        Transazioni.put(FIRMA, Chiusura(12_500_000L, 80_000_000L, false));
        List<String[]> righe = RigheChiusura();
        Map<String, String[]> mappa = Mappa(righe);
        PosizioniLiquidita.ClassificaOrca(Ids(righe), mappa, Set.of(FIRMA));
        List<String[]> tutte = new ArrayList<>(Apertura());
        tutte.addAll(mappa.values());
        Principale_PoolLiquidita.Quadro q = Calcola(tutte);
        assertEquals(1, q.Posizioni().size());
        Principale_PoolLiquidita.Posizione p = q.Posizioni().get(0);
        assertEquals(0, new BigDecimal("22.79").compareTo(p.Commissioni.setScale(2, java.math.RoundingMode.HALF_UP)),
                "reward USDC 12,5 su 110 di 100 € = 11,36 e SOL 0,08 su 1,05 di 150 € = 11,43");
        assertEquals(0, new BigDecimal("227.21").compareTo(p.Ritirato.setScale(2, java.math.RoundingMode.HALF_UP)), "il capitale ritirato è il resto: 250 meno 22,79");
        assertEquals(1, p.TokenCommissioni.values().stream().filter(t -> t.Simbolo.equals("USDC")).count());
    }

    @Test
    void nonDivideNienteSeQualcosaNonTorna() {
        Transazioni.put(FIRMA, Chiusura(12_500_000L, 80_000_000L, false));
        //1) anno con una dichiarazione definitiva
        AaveAutomatico.AnniConDefinitiva = () -> Set.of("2024");
        List<String[]> r1 = RigheChiusura();
        assertEquals(0, PosizioniLiquidita.ClassificaOrca(Ids(r1), Mappa(r1), Set.of(FIRMA)));
        AaveAutomatico.AnniConDefinitiva = Set::of;
        //2) una riga già classificata
        List<String[]> r2 = RigheChiusura();
        r2.get(0)[18] = "PTW - Prelievo";
        assertEquals(0, PosizioniLiquidita.ClassificaOrca(Ids(r2), Mappa(r2), Set.of(FIRMA)));
        //3) una gamba che resterebbe a zero: la quantità del SOL è tutta di commissioni
        List<String[]> r3 = RigheChiusura();
        r3.get(1)[13] = "0.08";
        Map<String, String[]> m3 = Mappa(r3);
        assertEquals(0, PosizioniLiquidita.ClassificaOrca(Ids(r3), m3, Set.of(FIRMA)));
        assertEquals(2, m3.size(), "tutto o niente: nemmeno la gamba dell'USDC è stata toccata");
        assertEquals(0, new BigDecimal("110").compareTo(N(m3.values().stream().filter(v -> v[11].equals("USDC")).findFirst().orElseThrow()[13])));
        //4) commissioni più grandi di quanto ritirato
        List<String[]> r4 = RigheChiusura();
        r4.get(0)[13] = "5";
        assertEquals(0, PosizioniLiquidita.ClassificaOrca(Ids(r4), Mappa(r4), Set.of(FIRMA)));
        //5) la rete non risponde
        Transazioni.clear();
        Cache.clear();
        List<String[]> r5 = RigheChiusura();
        assertEquals(0, PosizioniLiquidita.ClassificaOrca(Ids(r5), Mappa(r5), Set.of(FIRMA)));
        //6) una firma senza raccolta di commissioni non si legge nemmeno
        Transazioni.put(FIRMA, Chiusura(12_500_000L, 80_000_000L, false));
        List<String[]> r6 = RigheChiusura();
        assertEquals(0, PosizioniLiquidita.ClassificaOrca(Ids(r6), Mappa(r6), Set.of("AltraFirma")));
    }

    @Test
    void unaRaccoltaSenzaRitiroTrasformaLaDCCheLaPorta() {
        Transazioni.put(FIRMA, raccoltaSola());
        String base = "20240601100000_BC.SOL." + WALLET + "." + FIRMA;
        String[] u = Riga(base + "_1_1_CAT", "DC", "2024-06-01 10:00");
        u[5] = "DEPOSITO CRYPTO";
        u[11] = "USDC"; u[12] = "Crypto"; u[13] = "12.5"; u[28] = MINT_USDC; u[15] = "12.13";
        String[] s = Riga(base + "_2_1_CAT", "DC", "2024-06-01 10:00");
        s[5] = "DEPOSITO CRYPTO";
        s[11] = "SOL"; s[12] = "Crypto"; s[13] = "0.08"; s[28] = "SOL"; s[15] = "13.97";
        List<String[]> righe = new ArrayList<>(List.of(u, s));
        Map<String, String[]> mappa = Mappa(righe);
        assertEquals(1, PosizioniLiquidita.ClassificaOrca(Ids(righe), mappa, Set.of(FIRMA)));
        assertEquals(2, mappa.size());
        for (String[] v : mappa.values()) {
            assertEquals(PosizioniLiquidita.CAMPO5_REWARD, v[5]);
            assertEquals(PosizioniLiquidita.CAMPO18_REWARD, v[18]);
            assertTrue(v[0].endsWith("_DC"));
        }
        //Una DC con una quantità diversa dalle commissioni non si trasforma
        u[13] = "20";
        Map<String, String[]> m2 = Mappa(new ArrayList<>(List.of(u.clone(), s.clone())));
        assertEquals(0, PosizioniLiquidita.ClassificaOrca(new ArrayList<>(m2.keySet()), m2, Set.of(FIRMA)));
    }

    /**
     * I giroconti del SOL dell'affitto ({@link CauzionePosizioni}) stanno nella stessa transazione delle righe della posizione:
     * se ci fossero già quando si dividono le commissioni, la divisione si fermerebbe (una riga in più che non è un'entrata dell'NFT).
     * Per questo l'importazione li scrive dopo, e questo ordine è fissato qui.
     */
    @Test
    void leRigheDellaCauzioneSiScrivonoDopoLaDivisioneDelleCommissioni() throws Exception {
        Transazioni.put(FIRMA, raccoltaSola());
        String base = "20240601100000_BC.SOL." + WALLET + "." + FIRMA;
        String[] u = Riga(base + "_1_1_CAT", "DC", "2024-06-01 10:00");
        u[5] = "DEPOSITO CRYPTO";
        u[11] = "USDC"; u[12] = "Crypto"; u[13] = "12.5"; u[28] = MINT_USDC; u[15] = "12.13";
        String[] s = Riga(base + "_2_1_CAT", "DC", "2024-06-01 10:00");
        s[5] = "DEPOSITO CRYPTO";
        s[11] = "SOL"; s[12] = "Crypto"; s[13] = "0.08"; s[28] = "SOL"; s[15] = "13.97";
        String[] tiUscita = Riga(base + "_900_1_CAT", "TI", "2024-06-01 10:00");
        tiUscita[4] = CauzionePosizioni.SOTTOWALLET;
        tiUscita[8] = "SOL"; tiUscita[9] = "Crypto"; tiUscita[10] = "-0.00443352"; tiUscita[15] = "0.70";
        String[] tiEntrata = Riga(base + "_900_2_CAT", "TI", "2024-06-01 10:00");
        tiEntrata[11] = "SOL"; tiEntrata[12] = "Crypto"; tiEntrata[13] = "0.00443352"; tiEntrata[15] = "0.70";
        List<String[]> conCauzione = new ArrayList<>(List.of(u.clone(), s.clone(), tiUscita, tiEntrata));
        assertEquals(0, PosizioniLiquidita.ClassificaOrca(Ids(conCauzione), Mappa(conCauzione), Set.of(FIRMA)),
                "con le righe della cauzione già nella transazione la divisione non scatta");
        List<String[]> senza = new ArrayList<>(List.of(u, s));
        assertEquals(1, PosizioniLiquidita.ClassificaOrca(Ids(senza), Mappa(senza), Set.of(FIRMA)));
        //L'ordine vero dell'importazione
        String sorgente = Files.readString(Path.of("src/main/java/com/giacenzecrypto/giacenze_crypto/ScritturaMovimentiDefi.java"));
        int divisione = sorgente.indexOf("PosizioniLiquidita.ClassificaOrca(");
        int cauzione = sorgente.indexOf("CauzionePosizioni.Scrivi(");
        assertTrue(divisione > 0 && cauzione > divisione, "la cauzione si scrive dopo la divisione delle commissioni");
    }

    private static JsonObject raccoltaSola() {
        JsonObject t = Chiusura(12_500_000L, 80_000_000L, false);
        t.getAsJsonObject("transaction").getAsJsonObject("message").getAsJsonArray("instructions").remove(0);
        //Dopo aver tolto il decrease_liquidity il collect_fees è la prima istruzione: i trasferimenti interni vanno sotto l'indice 0
        JsonArray interne = t.getAsJsonObject("meta").getAsJsonArray("innerInstructions");
        JsonObject g1 = interne.get(1).getAsJsonObject();
        interne.remove(0);
        g1.addProperty("index", 0);
        return t;
    }

    // ------------------------------------------------------------------------------------------------------ pregresso: a video

    private static List<String[]> Apertura() {
        String base = "20240301100000_BC.SOL." + WALLET + "." + FIRMA_APERTURA;
        String[] u = Riga(base + "_1_1_CAT", "SC", "2024-03-01 10:00");
        u[24] = FIRMA_APERTURA;
        u[5] = "ACQUISTO NFT";
        u[8] = "USDC"; u[9] = "Crypto"; u[10] = "-110"; u[28] = MINT_USDC; u[26] = MINT_USDC;
        u[11] = NFT_NOME; u[12] = "NFT"; u[13] = "0.4"; u[27] = "Orca Whirlpool Position"; u[28] = NFT_MINT;
        u[15] = "100.00";
        String[] s = Riga(base + "_2_1_CAT", "SC", "2024-03-01 10:00");
        s[24] = FIRMA_APERTURA;
        s[5] = "ACQUISTO NFT";
        s[8] = "SOL"; s[9] = "Crypto"; s[10] = "-1.05"; s[26] = "SOL";
        s[11] = NFT_NOME; s[12] = "NFT"; s[13] = "0.6"; s[27] = "Orca Whirlpool Position"; s[28] = NFT_MINT;
        s[15] = "150.00";
        return new ArrayList<>(List.of(u, s));
    }

    private static Principale_PoolLiquidita.Quadro Calcola(List<String[]> righe) throws Exception {
        return Principale_PoolLiquidita.Calcola(righe, v -> "Wallet 01",
                new TokenPool.Riconoscitore(Map.of(), TokenPool.Interpreta(Files.readString(Path.of("config/varie/TokenPool.json")), "TokenPool")));
    }

    @Test
    void perIlPregressoLeCommissioniSiSpostanoSoloAVideoERisultatoEConfrontoNonCambiano() throws Exception {
        Transazioni.put(FIRMA, Chiusura(12_500_000L, 80_000_000L, false));
        Transazioni.put(FIRMA_APERTURA, nessunaRaccolta());
        List<String[]> righe = new ArrayList<>(Apertura());
        righe.addAll(RigheChiusura());
        Principale_PoolLiquidita.Posizione prima = Calcola(righe).Posizioni().get(0);
        Principale_PoolLiquidita.Posizione dopo = Calcola(righe).Posizioni().get(0);
        assertFalse(dopo.FirmeSolana.isEmpty(), "le firme originali, maiuscole comprese");
        Principale_PoolLiquidita.CommissioniOrcaDaCatena(dopo, CommissioniOrca::DaFirma);
        assertEquals(0, prima.Commissioni.signum());
        assertTrue(dopo.CommissioniLette.signum() > 0);
        //Quel che sposta: valore ritirato → commissioni, al prezzo della transazione (USDC 100/110 €, SOL 150/1,05 €)
        BigDecimal attesoUsdc = new BigDecimal("100.00").multiply(new BigDecimal("12.5")).divide(new BigDecimal("110"), 6, java.math.RoundingMode.HALF_UP);
        BigDecimal attesoSol = new BigDecimal("150.00").multiply(new BigDecimal("0.08")).divide(new BigDecimal("1.05"), 6, java.math.RoundingMode.HALF_UP);
        assertEquals(0, attesoUsdc.add(attesoSol).setScale(2, java.math.RoundingMode.HALF_UP).compareTo(dopo.Commissioni.setScale(2, java.math.RoundingMode.HALF_UP)));
        assertEquals(0, prima.Ritirato.subtract(dopo.Ritirato).setScale(2, java.math.RoundingMode.HALF_UP).compareTo(dopo.Commissioni.setScale(2, java.math.RoundingMode.HALF_UP)));
        assertEquals(0, prima.Ritirato.add(prima.Commissioni).setScale(2, java.math.RoundingMode.HALF_UP)
                .compareTo(dopo.Ritirato.add(dopo.Commissioni).setScale(2, java.math.RoundingMode.HALF_UP)), "ritirato più commissioni non cambia");
        Principale_PoolLiquidita.Prezzatore stessi = (m, ist) -> m.Moneta.equals("USDC") ? new BigDecimal("0.83") : new BigDecimal("143");
        Principale_PoolLiquidita.Valuta(prima, stessi, System.currentTimeMillis());
        Principale_PoolLiquidita.Valuta(dopo, stessi, System.currentTimeMillis());
        assertEquals(0, prima.Risultato().setScale(2, java.math.RoundingMode.HALF_UP).compareTo(dopo.Risultato().setScale(2, java.math.RoundingMode.HALF_UP)), "Risultato invariato");
        assertEquals(0, prima.RispettoAlTenere().setScale(2, java.math.RoundingMode.HALF_UP).compareTo(dopo.RispettoAlTenere().setScale(2, java.math.RoundingMode.HALF_UP)), "Rispetto al tenere invariato");
        assertTrue(dopo.PoolControTenere().compareTo(prima.PoolControTenere()) < 0, "cambia solo Pool contro tenere fermi: le commissioni escono");
        //Una volta sola per posizione, anche se la si richiama
        BigDecimal lette = dopo.CommissioniLette;
        Principale_PoolLiquidita.CommissioniOrcaDaCatena(dopo, CommissioniOrca::DaFirma);
        assertEquals(0, lette.compareTo(dopo.CommissioniLette));
    }

    private static JsonObject nessunaRaccolta() {
        JsonObject t = Chiusura(1, 1, false);
        t.getAsJsonObject("transaction").getAsJsonObject("message").getAsJsonArray("instructions").remove(1);
        return t;
    }

    @Test
    void leTransazioniCheHannoGiaLeRewardNonSiLeggonoEUnaRetePersaDiceChiNonSiLegge() throws Exception {
        Transazioni.put(FIRMA, Chiusura(12_500_000L, 80_000_000L, false));
        Transazioni.put(FIRMA_APERTURA, nessunaRaccolta());
        //Importata col programma di adesso: le commissioni sono righe a parte, la blockchain non si legge
        List<String[]> righe = RigheChiusura();
        Map<String, String[]> mappa = Mappa(righe);
        PosizioniLiquidita.ClassificaOrca(Ids(righe), mappa, Set.of(FIRMA));
        List<String[]> tutte = new ArrayList<>(Apertura());
        tutte.addAll(mappa.values());
        Principale_PoolLiquidita.Posizione p = Calcola(tutte).Posizioni().get(0);
        BigDecimal comm = p.Commissioni;
        Transazioni.clear();
        Cache.clear();
        List<String> lette = new ArrayList<>();
        Principale_PoolLiquidita.CommissioniOrcaDaCatena(p, f -> {
            lette.add(f);
            return CommissioniOrca.DaFirma(f);
        });
        assertFalse(lette.contains(FIRMA), "la chiusura ha già le rewards");
        assertEquals(0, comm.compareTo(p.Commissioni), "mai le due cose sulla stessa transazione");
        //Senza rete: i numeri restano com'erano e il dettaglio lo dice
        List<String[]> vecchie = new ArrayList<>(Apertura());
        vecchie.addAll(RigheChiusura());
        Principale_PoolLiquidita.Posizione q = Calcola(vecchie).Posizioni().get(0);
        Principale_PoolLiquidita.CommissioniOrcaDaCatena(q, CommissioniOrca::DaFirma);
        assertEquals(0, q.Commissioni.signum());
        assertTrue(q.NotaCommissioniLette.contains("non si"), q.NotaCommissioniLette);
        assertTrue(Principale_PoolVista.NotaConto(q).contains("non si"), Principale_PoolVista.NotaConto(q));
    }

    @Test
    void unaTransazioneCheNonTornaConLeRigheRestaDentroIlRitirato() throws Exception {
        //Commissioni più grandi di quanto la posizione ha ritirato: non si spostano
        Transazioni.put(FIRMA, Chiusura(900_000_000L, 87_644_657L, false));
        Transazioni.put(FIRMA_APERTURA, nessunaRaccolta());
        List<String[]> righe = new ArrayList<>(Apertura());
        righe.addAll(RigheChiusura());
        Principale_PoolLiquidita.Posizione p = Calcola(righe).Posizioni().get(0);
        Principale_PoolLiquidita.CommissioniOrcaDaCatena(p, CommissioniOrca::DaFirma);
        assertTrue(p.NotaCommissioniLette.contains("non tornano"), p.NotaCommissioniLette);
        assertTrue(p.TokenCommissioni.values().stream().noneMatch(t -> t.Simbolo.equals("USDC")), "la commissione che non torna non si sposta");
        assertTrue(p.TokenCommissioni.values().stream().anyMatch(t -> t.Simbolo.equals("SOL")), "quella che torna sì");
    }
}
