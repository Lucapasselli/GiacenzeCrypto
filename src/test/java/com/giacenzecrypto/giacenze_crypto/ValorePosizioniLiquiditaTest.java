package com.giacenzecrypto.giacenze_crypto;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Il valore di una posizione di liquidità a una data (decisione D-P12 dell'08/12/2026): Orca dalle istruzioni delle transazioni, EVM
 * dallo stato al blocco con le commissioni non raccolte, e il prezzo messo a mano che vince sempre. Tutti i dati sono inventati: rete,
 * prezzi e cache sono sostituiti.
 */
class ValorePosizioniLiquiditaTest {

    @TempDir
    static Path tempDir;

    private static final String MINT = "MintProvaPosizioneDrca1111111111111111111111";
    private static final String NFT_ORCA = "OWP (" + MINT + ")";
    private static final String POSIZIONE = "PosizioneProva11111111111111111111111111111";
    private static final String POOL = "PoodProva1111111111111111111111111111111111";
    private static final byte[] BYTE_USDP = new byte[32];
    private static String MINT_USDP;
    private static final String NPM = "0x1111111111111111111111111111111111111111";
    private static final String NFT_EVM = "#7 (ARB:" + NPM + ")";
    private static final String TOKEN0 = "0x" + "a".repeat(40), TOKEN1 = "0x" + "b".repeat(40), FACTORY = "0x" + "f".repeat(40),
            POOL_EVM = "0x" + "c".repeat(40);
    private static final BigInteger DUE_128 = BigInteger.ONE.shiftLeft(128);

    private final Map<String, JsonObject> Transazioni = new HashMap<>();
    private final Map<String, String> RisposteEvm = new HashMap<>();
    private final Map<String, String> Cache = new HashMap<>();
    private final Map<String, BigDecimal> PrezziFinti = new HashMap<>();
    private int progressivo = 0;

    private static ValorePosizioniLiquidita.Fonte ReteOriginale;
    private static ValorePosizioniLiquidita.Prezzatore PrezziOriginali;
    private static ValorePosizioniLiquidita.Cache CacheOriginale;

    @BeforeAll
    static void apre() {
        ReteOriginale = ValorePosizioniLiquidita.Rete;
        PrezziOriginali = ValorePosizioniLiquidita.PrezziToken;
        CacheOriginale = ValorePosizioniLiquidita.Memoria;
        VarStatiche.setWorkingDirectory(tempDir.toString() + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
        VarCondivise.CompilaMappaChain();
        VarCondivise.CompilaMappaRetiSupportate();
        Arrays.fill(BYTE_USDP, (byte) 7);
        MINT_USDP = ValorePosizioniLiquidita.Base58(BYTE_USDP);
    }

    @AfterAll
    static void chiude() throws Exception {
        ValorePosizioniLiquidita.Rete = ReteOriginale;
        ValorePosizioniLiquidita.PrezziToken = PrezziOriginali;
        ValorePosizioniLiquidita.Memoria = CacheOriginale;
        ValorePosizioniLiquidita.Dimentica();
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @BeforeEach
    void prepara() {
        Principale.MappaCryptoWallet.clear();
        ValorePosizioniLiquidita.Dimentica();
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
        ValorePosizioniLiquidita.PrezziToken = (m, ist) -> PrezziFinti.get(m.Moneta);
        ValorePosizioniLiquidita.Rete = new ValorePosizioniLiquidita.Fonte() {
            @Override
            public JsonObject TransazioneSolana(String firma) {
                return Transazioni.get(firma);
            }

            @Override
            public byte[] AccountSolana(String indirizzo) {
                if (!POOL.equals(indirizzo)) return null;
                byte[] d = new byte[653];
                System.arraycopy(ValorePosizioniLiquidita.Base58(ValorePosizioniLiquidita.WSOL), 0, d, 101, 32);
                System.arraycopy(BYTE_USDP, 0, d, 181, 32);
                return d;
            }

            @Override
            public int DecimaliSolana(String mint) {
                return ValorePosizioniLiquidita.WSOL.equals(mint) ? 9 : 6;
            }

            @Override
            public String ChiamataEvm(String rete, String contratto, String dati, String blocco) {
                return RisposteEvm.get(contratto.toLowerCase() + "|" + dati + "|" + blocco);
            }

            @Override
            public long BloccoPrima(String rete, long secondo) {
                return 100;
            }

            @Override
            public boolean ConStorico(String rete) {
                return true;
            }
        };
        PrezziFinti.put("SOL", new BigDecimal("150"));
        PrezziFinti.put("USDP", new BigDecimal("0.9"));
        PrezziFinti.put("TOKA", new BigDecimal("2"));
        PrezziFinti.put("TOKB", new BigDecimal("3"));
    }

    @AfterEach
    void ripristina() {
        Principale.MappaCryptoWallet.clear();
        ValorePosizioniLiquidita.Dimentica();
    }

    // ------------------------------------------------------------------------------------------------------ archivio inventato

    private String[] riga(String data, String hash, String monetaU, String nomeU, String tipoU, String qtaU, String addrU,
            String monetaE, String nomeE, String tipoE, String qtaE, String addrE) {
        String id = data.replace("-", "").replace(" ", "").replace(":", "") + "00_WalletProva_" + String.format("%03d", ++progressivo) + "_001_SC";
        String[] m = new String[Importazioni.ColonneTabella];
        Arrays.fill(m, "");
        m[0] = id;
        m[1] = data;
        m[3] = "WalletProva";
        m[4] = "Wallet";
        m[5] = "SCAMBIO";
        m[8] = monetaU; m[25] = nomeU; m[9] = tipoU; m[10] = qtaU; m[26] = addrU;
        m[11] = monetaE; m[27] = nomeE; m[12] = tipoE; m[13] = qtaE; m[28] = addrE;
        m[24] = hash;
        Principale.MappaCryptoWallet.put(id, m);
        return m;
    }

    private void archivioOrca() {
        riga("2026-01-10 10:00", "FirmaApertura", "USDP", "USDP", "Crypto", "-100", MINT_USDP, NFT_ORCA, "Orca Whirlpool Position", "NFT", "1", MINT);
        riga("2026-03-01 10:00", "FirmaRitiro", NFT_ORCA, "Orca Whirlpool Position", "NFT", "-0", MINT, "USDP", "USDP", "Crypto", "50", MINT_USDP);
    }

    private static String Dati(String istruzione, byte[] argomenti) {
        byte[] d8 = java.util.HexFormat.of().parseHex(ValorePosizioniLiquidita.Discriminatore(istruzione));
        byte[] r = new byte[8 + argomenti.length];
        System.arraycopy(d8, 0, r, 0, 8);
        System.arraycopy(argomenti, 0, r, 8, argomenti.length);
        return ValorePosizioniLiquidita.Base58(r);
    }

    private static byte[] Liquidita(long L) {
        return ByteBuffer.allocate(32).order(ByteOrder.LITTLE_ENDIAN).putLong(L).putLong(0).putLong(0).putLong(0).array();
    }

    private static JsonObject Istruzione(int programma, int[] conti, String dati) {
        JsonObject i = new JsonObject();
        i.addProperty("programIdIndex", programma);
        JsonArray a = new JsonArray();
        for (int c : conti) a.add(c);
        i.add("accounts", a);
        i.addProperty("data", dati);
        return i;
    }

    private static JsonObject Transazione(String data, List<String> chiavi, JsonObject... istruzioni) {
        JsonObject t = new JsonObject();
        t.addProperty("blockTime", FunzioniDate.ConvertiDatainLongMinuto(data) / 1000);
        JsonObject meta = new JsonObject();
        meta.add("err", com.google.gson.JsonNull.INSTANCE);
        meta.add("innerInstructions", new JsonArray());
        t.add("meta", meta);
        JsonObject msg = new JsonObject();
        JsonArray k = new JsonArray();
        chiavi.forEach(k::add);
        msg.add("accountKeys", k);
        JsonArray is = new JsonArray();
        for (JsonObject i : istruzioni) is.add(i);
        msg.add("instructions", is);
        JsonObject tx = new JsonObject();
        tx.add("message", msg);
        t.add("transaction", tx);
        return t;
    }

    private void transazioniOrca(String ritiro) {
        //chiavi: 0 programma, 1 proprietario, 2 posizione, 3 mint, 4 conto del token, 5 pool
        List<String> k = List.of(ValorePosizioniLiquidita.PROGRAMMA_WHIRLPOOL, "Proprietario1111111111111111111111111111111", POSIZIONE, MINT,
                "ContoToken111111111111111111111111111111111", POOL);
        byte[] apre = ByteBuffer.allocate(9).order(ByteOrder.LITTLE_ENDIAN).putInt(-25000).putInt(-10000).put((byte) 0).array();
        Transazioni.put("FirmaApertura", Transazione("2026-01-10 10:00", k,
                Istruzione(0, new int[]{1, 1, 2, 3, 4, 5}, Dati("open_position_with_token_extensions", apre)),
                Istruzione(0, new int[]{5, 0, 1, 2, 4}, Dati("increase_liquidity", Liquidita(2_000_000_000L)))));
        Transazioni.put("FirmaRitiro", Transazione("2026-03-01 10:00", k,
                Istruzione(0, new int[]{5, 0, 1, 2, 4}, Dati(ritiro, Liquidita(1_000_000_000L)))));
    }

    // ------------------------------------------------------------------------------------------------------ Orca

    @Test
    void orca_liquiditaEIntervalloDalleTransazioni_valoreAllaData() {
        archivioOrca();
        transazioniOrca("decrease_liquidity");
        Moneta nft = new Moneta();
        nft.Moneta = NFT_ORCA;
        nft.Tipo = "NFT";
        nft.Qta = "1";

        //Prima del ritiro: L intera. SOL 150 e USDP 0,9: 1,60162 SOL + 243,451 USDP = 459,349 euro
        Prezzi.InfoPrezzo ip = ValorePosizioniLiquidita.Valore(nft, FunzioniDate.ConvertiDatainLongMinuto("2026-02-01 00:00"));
        assertNotNull(ip);
        assertEquals(0, new BigDecimal("459.34896389").compareTo(ip.prezzoQta), ip.prezzoQta.toPlainString());
        assertTrue(ip.Fonte.contains("SOL") && ip.Fonte.contains("USDP") && ip.Fonte.contains("senza commissioni"), ip.Fonte);
        //Dopo il ritiro di metà della liquidità: metà del valore
        ip = ValorePosizioniLiquidita.Valore(nft, FunzioniDate.ConvertiDatainLongMinuto("2026-04-01 00:00"));
        assertEquals(0, new BigDecimal("229.67448195").compareTo(ip.prezzoQta), ip.prezzoQta.toPlainString());
        //Prima dell'apertura la posizione non c'era
        assertNull(ValorePosizioniLiquidita.Valore(nft, FunzioniDate.ConvertiDatainLongMinuto("2026-01-01 00:00")));
        //Le transazioni lette restano in cache: senza rete il valore si ricalcola uguale
        ValorePosizioniLiquidita.Dimentica();
        Transazioni.clear();
        assertNotNull(ValorePosizioniLiquidita.Valore(nft, FunzioniDate.ConvertiDatainLongMinuto("2026-02-01 00:00")));
    }

    @Test
    void orca_istruzioneCheNonSiSaLeggere_nessunValore() {
        archivioOrca();
        //Un'aggiunta per quantità di token non porta L negli argomenti: mai una L parziale
        transazioniOrca("increase_liquidity_by_token_amounts_v2");
        Moneta nft = new Moneta();
        nft.Moneta = NFT_ORCA;
        nft.Tipo = "NFT";
        nft.Qta = "1";
        assertNull(ValorePosizioniLiquidita.Valore(nft, FunzioniDate.ConvertiDatainLongMinuto("2026-04-01 00:00")));
    }

    @Test
    void orca_prezzoDiUnTokenMancante_nessunValoreMaiZero() {
        archivioOrca();
        transazioniOrca("decrease_liquidity");
        PrezziFinti.remove("USDP");
        Moneta nft = new Moneta();
        nft.Moneta = NFT_ORCA;
        nft.Tipo = "NFT";
        nft.Qta = "1";
        assertNull(ValorePosizioniLiquidita.Valore(nft, FunzioniDate.ConvertiDatainLongMinuto("2026-02-01 00:00")));
    }

    // ------------------------------------------------------------------------------------------------------ EVM

    private void risposta(String contratto, String dati, String blocco, BigInteger... parole) {
        StringBuilder s = new StringBuilder("0x");
        for (BigInteger p : parole) s.append(ValorePosizioniLiquidita.Parola(p));
        RisposteEvm.put(contratto.toLowerCase() + "|" + dati + "|" + blocco, s.toString());
    }

    private static BigInteger N(String esadecimaleOdecimale) {
        return esadecimaleOdecimale.startsWith("0x") ? new BigInteger(esadecimaleOdecimale.substring(2), 16) : new BigInteger(esadecimaleOdecimale);
    }

    @Test
    void evm_statoAlBlocco_quantitaPiuCommissioni() {
        riga("2026-01-10 10:00", "0xapertura", "TOKA", "TOKA", "Crypto", "-1", TOKEN0, NFT_EVM, "Uniswap V3 Positions NFT-V1", "NFT", "1", NPM);
        riga("2026-01-10 10:00", "0xapertura", "TOKB", "TOKB", "Crypto", "-1", TOKEN1, NFT_EVM, "Uniswap V3 Positions NFT-V1", "NFT", "1", NPM);
        statoEvm();
        Moneta nft = new Moneta();
        nft.Moneta = NFT_EVM;
        nft.Tipo = "NFT";
        nft.Qta = "1";
        Prezzi.InfoPrezzo ip = ValorePosizioniLiquidita.Valore(nft, FunzioniDate.ConvertiDatainLongMinuto("2026-02-01 00:00"));
        assertNotNull(ip);
        //0,029553 TOKA + 1,005 di commissioni a 2 euro, 0,029553 TOKB + 1,5 a 3 euro = 6,657765 euro
        assertEquals(0, new BigDecimal("6.65776505").compareTo(ip.prezzoQta), ip.prezzoQta.toPlainString());
        assertTrue(ip.Fonte.contains("TOKA") && ip.Fonte.contains("commissioni non raccolte comprese"), ip.Fonte);
    }

    /** Lo stato della posizione EVM {@code NFT_EVM} al blocco 100 (6,65776505 euro con i prezzi finti). */
    private void statoEvm() {
        String b = "0x64";
        BigInteger L = BigInteger.TEN.pow(18);
        risposta(NPM, ValorePosizioniLiquidita.SEL_POSITIONS + ValorePosizioniLiquidita.Parola(BigInteger.valueOf(7)), b,
                BigInteger.ZERO, BigInteger.ZERO, N(TOKEN0), N(TOKEN1), BigInteger.valueOf(3000), BigInteger.valueOf(-600), BigInteger.valueOf(600),
                L, BigInteger.ZERO, BigInteger.ONE.shiftLeft(256).subtract(BigInteger.ONE.shiftLeft(127)), new BigInteger("5000000000000000"),
                BigInteger.ZERO);
        risposta(NPM, ValorePosizioniLiquidita.SEL_FACTORY, b, N(FACTORY));
        risposta(FACTORY, ValorePosizioniLiquidita.SEL_GETPOOL + ValorePosizioniLiquidita.Parola(N(TOKEN0)) + ValorePosizioniLiquidita.Parola(N(TOKEN1))
                + ValorePosizioniLiquidita.Parola(BigInteger.valueOf(3000)), b, N(POOL_EVM));
        risposta(POOL_EVM, ValorePosizioniLiquidita.SEL_SLOT0, b, BigInteger.ONE.shiftLeft(96), BigInteger.ZERO, BigInteger.ZERO, BigInteger.ZERO,
                BigInteger.ZERO, BigInteger.ZERO, BigInteger.ONE);
        //Commissioni del token0: crescita dentro l'intervallo 3 - 1 - 1 = 1 (per 2^128), ultima 0, più 0,005 già dovute = 1,005
        risposta(POOL_EVM, ValorePosizioniLiquidita.SEL_FEE_GLOBAL0, b, DUE_128.multiply(BigInteger.valueOf(3)));
        //Token1: crescita dentro 1, ultima registrata 2^256 - 0,5 (il contatore è ripartito da zero): maturate 1,5
        risposta(POOL_EVM, ValorePosizioniLiquidita.SEL_FEE_GLOBAL1, b, DUE_128);
        risposta(POOL_EVM, ValorePosizioniLiquidita.SEL_TICKS + ValorePosizioniLiquidita.Parola(BigInteger.valueOf(-600)), b,
                BigInteger.ONE, BigInteger.ONE, DUE_128, BigInteger.ZERO, BigInteger.ZERO, BigInteger.ZERO, BigInteger.ZERO, BigInteger.ONE);
        risposta(POOL_EVM, ValorePosizioniLiquidita.SEL_TICKS + ValorePosizioniLiquidita.Parola(BigInteger.valueOf(600)), b,
                BigInteger.ONE, BigInteger.ONE, DUE_128, BigInteger.ZERO, BigInteger.ZERO, BigInteger.ZERO, BigInteger.ZERO, BigInteger.ONE);
        risposta(TOKEN0, ValorePosizioniLiquidita.SEL_DECIMALS, "latest", BigInteger.valueOf(18));
        risposta(TOKEN1, ValorePosizioniLiquidita.SEL_DECIMALS, "latest", BigInteger.valueOf(18));

    }

    // ------------------------------------------------------------------------------------------------------ valore prima di un'aggiunta

    private String[][] posizioneConAggiunta() {
        String[] a1 = riga("2026-01-10 10:00", "0xapertura", "TOKA", "TOKA", "Crypto", "-1", TOKEN0, NFT_EVM, "Uniswap V3 Positions NFT-V1", "NFT", "0.4", NPM);
        String[] a2 = riga("2026-01-10 10:00", "0xapertura", "TOKB", "TOKB", "Crypto", "-1", TOKEN1, NFT_EVM, "Uniswap V3 Positions NFT-V1", "NFT", "0.6", NPM);
        a1[15] = "2.00"; a1[17] = "1.50";
        a2[15] = "3.00"; a2[17] = "2.50";
        String[] g = riga("2026-02-01 10:00", "0xaggiunta", "TOKA", "TOKA", "Crypto", "-1.5", TOKEN0, NFT_EVM, "Uniswap V3 Positions NFT-V1", "NFT", "1", NPM);
        g[15] = "3.00";
        return new String[][]{a1, a2, g};
    }

    @Test
    void valorePrimaDellAggiunta_dallaValutazioneAutomatica() {
        String[][] r = posizioneConAggiunta();
        statoEvm();

        assertEquals(1, PosizioniLiquidita.CompletaValoriPrima(Principale.MappaCryptoWallet));

        java.util.Map<String, String> d = Derivati.Dati(r[2]);
        assertEquals("6.66", d.get(PosizioniLiquidita.CHIAVE_VALORE_PRIMA), "la posizione valutata al blocco prima dell'aggiunta");
        assertEquals(PosizioniLiquidita.FONTE_VALUTAZIONE, d.get(PosizioniLiquidita.CHIAVE_VALORE_PRIMA_FONTE));
        //Quote dell'aggiunta: 1 x 3 / 6,66
        assertEquals(0, new BigDecimal(d.get(PosizioniLiquidita.CHIAVE_QUOTE)).compareTo(new BigDecimal("0.45045045045045045")));
        assertEquals(0, PosizioniLiquidita.CompletaValoriPrima(Principale.MappaCryptoWallet), "un'aggiunta con il valore non si rifà");
    }

    @Test
    void valorePrimaDellAggiunta_senzaValutazioneIlCostoNeiLibri() {
        String[][] r = posizioneConAggiunta();
        //Nessuna risposta dai nodi: la valutazione non riesce

        assertEquals(1, PosizioniLiquidita.CompletaValoriPrima(Principale.MappaCryptoWallet));

        java.util.Map<String, String> d = Derivati.Dati(r[2]);
        assertEquals("4", d.get(PosizioniLiquidita.CHIAVE_VALORE_PRIMA), "costo nei libri: 1,50 + 2,50");
        assertEquals(PosizioniLiquidita.FONTE_COSTO, d.get(PosizioniLiquidita.CHIAVE_VALORE_PRIMA_FONTE));
        assertEquals("valore 4 costo", d.get(PosizioniLiquidita.CHIAVE_QUOTE_DA));
        assertEquals(0, new BigDecimal(d.get(PosizioniLiquidita.CHIAVE_QUOTE)).compareTo(new BigDecimal("0.75")), "1 x 3 / 4");
    }

    @Test
    void commissioni_sottoESopraLIntervallo() {
        BigInteger L = BigInteger.TEN.pow(18), G = DUE_128.multiply(BigInteger.TEN);
        //Prezzo sotto l'intervallo: la crescita "sotto" è globale - fuori
        BigInteger c = ValorePosizioniLiquidita.Commissioni(L, -1000, -600, 600, G, DUE_128.multiply(BigInteger.valueOf(4)),
                DUE_128, BigInteger.ZERO, BigInteger.ZERO);
        //sotto = 10 - 4 = 6, sopra = 1, dentro = 10 - 6 - 1 = 3
        assertEquals(L.multiply(BigInteger.valueOf(3)), c);
        //Prezzo sopra l'intervallo: la crescita "sopra" è globale - fuori
        c = ValorePosizioniLiquidita.Commissioni(L, 700, -600, 600, G, DUE_128, DUE_128.multiply(BigInteger.valueOf(2)), BigInteger.ZERO,
                BigInteger.ONE);
        //sotto = 1, sopra = 10 - 2 = 8, dentro = 1, più 1 unità già dovuta
        assertEquals(L.add(BigInteger.ONE), c);
    }

    // ------------------------------------------------------------------------------------------------------ precedenza

    @Test
    void ilPrezzoMessoAManoVince_senzaPrezzoValeIlCalcolato() {
        archivioOrca();
        transazioniOrca("decrease_liquidity");
        long t = FunzioniDate.ConvertiDatainLongMinuto("2026-02-01 00:00");
        Moneta nft = new Moneta();
        nft.Moneta = NFT_ORCA;
        nft.Tipo = "NFT";
        nft.Qta = "1";
        nft.MonetaAddress = MINT;
        nft.Rete = "SOL";

        Prezzi.InfoPrezzo calcolato = Funzioni.SenzaRete(() -> Prezzi.DammiPrezzoInfoTransazione(nft, null, t, "SOL", ""));
        assertNotNull(calcolato, "senza prezzo a mano vale il valore calcolato");
        assertEquals(0, new BigDecimal("459.34896389").compareTo(calcolato.prezzoQta));
        //In uno scambio (due gambe) il valore calcolato non entra mai
        Moneta altra = new Moneta();
        altra.Moneta = "XYZNONESISTE";
        altra.Tipo = "Crypto";
        altra.Qta = "1";
        assertNull(Funzioni.SenzaRete(() -> Prezzi.DammiPrezzoInfoTransazione(nft, altra, t, "SOL", "")));

        assertTrue(DatabaseH2.InserisciPrezzoPresonalizzato(t, "Personalizzato (TUTTI)", NFT_ORCA, "300", "SOL", MINT, "TUTTI", t));
        Prezzi.InfoPrezzo aMano = Funzioni.SenzaRete(() -> Prezzi.DammiPrezzoInfoTransazione(nft, null, t, "SOL", ""));
        assertNotNull(aMano);
        assertEquals(0, new BigDecimal("300").compareTo(aMano.prezzoQta), "il prezzo messo a mano vince sul calcolato");
    }

    // ------------------------------------------------------------------------------------------------------ prezzi dalle pool DEX

    private static final String USD = "0x" + "5".repeat(40), FACTORY_V2 = "0x" + "2".repeat(40), POOL_V2_A = "0x" + "6".repeat(40),
            POOL_V2_B = "0x" + "7".repeat(40);

    /**
     * L'NFT di una posizione non ha una pool e non si cerca ({@link PrezziPoolDex#SenzaPoolSe}), i token che contiene sì: con l'opzione
     * accesa una posizione fatta di token quotati solo nelle pool ha il suo valore.
     */
    @Test
    void prezziDallePool_iTokenDellaPosizioneSiCercano_lNftNo() {
        List<String> chiesti = new ArrayList<>();
        Prezzi.InfoPrezzo ip = valoreConLePool("SI", "2026-02-01 00:00", chiesti);
        assertNotNull(ip, "i due token hanno un prezzo solo nelle pool");
        //le quantità di evm_statoAlBlocco_quantitaPiuCommissioni, 1,034553 TOKA + 1,529553 TOKB, a 0,02 euro
        assertEquals(0, new BigDecimal("0.05128212").compareTo(ip.prezzoQta), ip.prezzoQta.toPlainString());
        assertTrue(chiesti.contains(POOL_V2_A) && chiesti.contains(POOL_V2_B), chiesti.toString());
        assertFalse(chiesti.contains(NPM), "un NFT non ha una pool");
    }

    @Test
    void prezziDallePool_opzioneSpenta_nessunValoreENienteCercato() {
        List<String> chiesti = new ArrayList<>();
        //un'altra data, o varrebbe il prezzo salvato dal test con l'opzione accesa
        assertNull(valoreConLePool("NO", "2026-03-01 00:00", chiesti), "valore non disponibile, mai zero");
        assertEquals(List.of(), chiesti);
    }

    /**
     * Il giro intero di {@link Prezzi#DammiPrezzoInfoTransazione} su {@code NFT_EVM}, con i prezzi dei token presi dal programma. Le pool
     * danno 0,02 euro a tutti e due (20.000 USD contro 1.000.000 di token), le altre fonti niente. La connessione risulta presente ma
     * niente va in rete: elenco di CoinGecko recente, DefiLlama già chiesto, blockchain finta.
     * @param chiesti riceve i contratti letti, e l'indirizzo dell'NFT se compare fra i dati di una chiamata
     */
    private Prezzi.InfoPrezzo valoreConLePool(String opzione, String data, List<String> chiesti) {
        riga("2026-01-10 10:00", "0xapertura", "TOKA", "TOKA", "Crypto", "-1", TOKEN0, NFT_EVM, "Uniswap V3 Positions NFT-V1", "NFT", "1", NPM);
        riga("2026-01-10 10:00", "0xapertura", "TOKB", "TOKB", "Crypto", "-1", TOKEN1, NFT_EVM, "Uniswap V3 Positions NFT-V1", "NFT", "1", NPM);
        statoEvm();
        long istante = FunzioniDate.ConvertiDatainLongMinuto(data);
        Map<String, String> risposte = new HashMap<>();
        risposte.put(USD + "|" + PrezziPoolDex.SEL_DECIMALS, PrezziPoolDex.Parola(BigInteger.valueOf(6)));
        for (String[] c : new String[][]{{TOKEN0, POOL_V2_A}, {TOKEN1, POOL_V2_B}}) {
            risposte.put(c[0] + "|" + PrezziPoolDex.SEL_DECIMALS, PrezziPoolDex.Parola(BigInteger.valueOf(18)));
            //l'indirizzo di USD viene prima di quello dei token: è il token0 della pool
            risposte.put(FACTORY_V2 + "|" + PrezziPoolDex.SEL_GET_PAIR + PrezziPoolDex.Parola(USD) + PrezziPoolDex.Parola(c[0]), PrezziPoolDex.Parola(c[1]));
            risposte.put(c[1] + "|" + PrezziPoolDex.SEL_GET_RESERVES, PrezziPoolDex.Parola(new BigInteger("20000000000"))
                    + PrezziPoolDex.Parola(BigInteger.TEN.pow(24)) + PrezziPoolDex.Parola(BigInteger.ZERO));
        }
        PrezziPoolDex.Fonte fonte = PrezziPoolDex.Rete;
        var quotazioni = PrezziPoolDex.PrezziQuotazione;
        boolean disabilitata = Funzioni.ReteDisabilitataPerTest, attiva = Funzioni.ConnInternetAttiva;
        long controllo = Funzioni.TimesTampUltimoControlloInternet;
        try {
            ValorePosizioniLiquidita.PrezziToken = PrezziOriginali;
            DatabaseH2.Pers_Opzioni_Scrivi(PrezziPoolDex.OPZIONE, opzione);
            DatabaseH2.Opzioni_Scrivi("Data_Lista_Coingecko", String.valueOf(System.currentTimeMillis()));
            DatabaseH2.Opzioni_Scrivi("Reti_Lista_Coingecko", String.join(",", new TreeSet<>(Principale.Mappa_ChainExplorer.keySet())));
            for (String a : List.of(NPM, TOKEN0, TOKEN1)) Prezzi.managerRichieste.addRange("DLI_" + a.toUpperCase() + "_ARB", istante, istante);
            PrezziPoolDex.ConfigurazionePerTest(Map.of("ARB", new PrezziPoolDex.ConfigRete(List.of(new PrezziPoolDex.Quotazione("USD", USD)),
                    List.of(new PrezziPoolDex.Dex("DexDue", PrezziPoolDex.Tipo.V2, FACTORY_V2, List.of())))));
            PrezziPoolDex.PrezziQuotazione = (q, rete, ist) -> BigDecimal.ONE;
            PrezziPoolDex.Rete = new PrezziPoolDex.Fonte() {
                @Override
                public String Chiama(String rete, String contratto, String dati, String blocco) {
                    String d = dati.startsWith("0x") ? dati.substring(2) : dati;
                    chiesti.add(contratto.toLowerCase());
                    if (d.contains(NPM.substring(2))) chiesti.add(NPM);
                    String r = risposte.get(contratto.toLowerCase() + "|" + d);
                    return r == null ? null : "0x" + r;
                }

                @Override
                public long BloccoPrima(String rete, long secondo) {
                    return 100;
                }

                @Override
                public boolean ConStorico(String rete) {
                    return true;
                }
            };
            Funzioni.ReteDisabilitataPerTest = false;
            Funzioni.ConnInternetAttiva = true;
            Funzioni.TimesTampUltimoControlloInternet = System.currentTimeMillis();
            Moneta nft = new Moneta();
            nft.Moneta = NFT_EVM;
            nft.Tipo = "NFT";
            nft.Qta = "1";
            nft.MonetaAddress = NPM;
            nft.Rete = "ARB";
            return Prezzi.DammiPrezzoInfoTransazione(nft, null, istante, "ARB", "");
        } finally {
            PrezziPoolDex.Rete = fonte;
            PrezziPoolDex.PrezziQuotazione = quotazioni;
            PrezziPoolDex.ConfigurazionePerTest(null);
            DatabaseH2.Pers_Opzioni_Scrivi(PrezziPoolDex.OPZIONE, "NO");
            Funzioni.ReteDisabilitataPerTest = disabilitata;
            Funzioni.ConnInternetAttiva = attiva;
            Funzioni.TimesTampUltimoControlloInternet = controllo;
        }
    }
}
