package com.giacenzecrypto.giacenze_crypto;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

/**
 * L'affitto dei conti token Solana del wallet stesso non deve entrare nella gamba SOL
 * ({@link Trans_Solana#VariazioneSolContiTokenPropri}). Transazioni costruite a mano nel formato "enhanced" di Helius,
 * ricalcate su casi reali (swap Raydium che apre il conto USDC, conto aperto vuoto, invio a un exchange che apre il
 * conto del destinatario, chiusura), con indirizzi inventati.
 */
class TransSolanaAffittoContiTest {

    private static final String TOKEN = "TokenkegQfeZyiNwAJbNbGKPFXCWuBvf9Ss623VQ5DA";
    private static final String ATA = "ATokenGPvbdGVxr1b2hvZbsiqW5xWH25efTNsLJA8knL";
    private static final String SYSTEM = "11111111111111111111111111111111";
    private static final String USDC = "EPjFWdd5AufqSSqeM2qN1xzybapC8G4wEGGkZwyTDt1v";

    private static final String WALLET = indirizzo(7);
    private static final String ALTRO = indirizzo(8);
    private static final String CONTO_USDC = indirizzo(9);
    private static final String CONTO_WSOL_TEMP = indirizzo(10);
    private static final String VAULT_POOL = indirizzo(11);
    private static final String CONTO_ALTRUI = indirizzo(12);

    /** SOL che entrano nella gamba SOL, come in parseTransactions: variazione del wallet + commissione + conti propri */
    private static BigDecimal gambaSol(JSONObject tx) {
        BigDecimal wallet = BigDecimal.ZERO;
        JSONArray ad = tx.getJSONArray("accountData");
        for (int i = 0; i < ad.length(); i++) {
            if (ad.getJSONObject(i).getString("account").equals(WALLET)) {
                wallet = ad.getJSONObject(i).getBigDecimal("nativeBalanceChange");
            }
        }
        BigDecimal fee = tx.getString("feePayer").equals(WALLET) ? tx.getBigDecimal("fee") : BigDecimal.ZERO;
        return wallet.add(fee).divide(new BigDecimal(1_000_000_000))
                .add(Trans_Solana.VariazioneSolContiTokenPropri(tx, WALLET)).stripTrailingZeros();
    }

    @Test
    void scambioSolUsdcCheApreIlContoUsdcCedeSoloITreSol() {
        JSONObject tx = tx(WALLET, 15000,
                conto(WALLET, -3002054280L),
                conto(CONTO_WSOL_TEMP, 0),                //wSOL temporaneo: aperto e chiuso nella stessa transazione
                conto(CONTO_USDC, 2039280L, saldoToken(CONTO_USDC, WALLET, USDC, "150000000", 6)),
                conto(VAULT_POOL, 3000000000L))
                .put("instructions", new JSONArray()
                        .put(istr(SYSTEM, "createAccount", WALLET, CONTO_WSOL_TEMP))
                        .put(istr(TOKEN, "2", CONTO_WSOL_TEMP, Trans_Solana.MINT_WSOL, WALLET, "SysvarRent111111111111111111111111111111111"))
                        .put(istr(TOKEN, "2", CONTO_USDC, USDC, WALLET, "SysvarRent111111111111111111111111111111111"))
                        .put(istr(TOKEN, "A", CONTO_WSOL_TEMP, WALLET, WALLET)));

        assertEquals(new BigDecimal("0.00203928"), Trans_Solana.VariazioneSolContiTokenPropri(tx, WALLET));
        assertEquals(new BigDecimal("-3"), gambaSol(tx));
    }

    @Test
    void contoApertoVuotoConIlProgrammaAtaNonProduceMovimenti() {
        JSONObject tx = tx(WALLET, 5000,
                conto(WALLET, -2044280L),
                conto(CONTO_USDC, 2039280L))
                .put("instructions", new JSONArray().put(
                        istr(ATA, "2", WALLET, CONTO_USDC, WALLET, USDC, SYSTEM, TOKEN)
                                .put("innerInstructions", new JSONArray()
                                        .put(istr(SYSTEM, "createAccount", WALLET, CONTO_USDC))
                                        .put(istr(TOKEN, base58(dati(18, WALLET)), CONTO_USDC, USDC)))));

        assertEquals(0, gambaSol(tx).signum());
    }

    @Test
    void contoApertoConInitializeAccount3VieneRiconosciutoDaiDati() {
        JSONObject tx = tx(WALLET, 5000,
                conto(WALLET, -2044280L),
                conto(CONTO_USDC, 2039280L))
                .put("instructions", new JSONArray()
                        .put(istr(TOKEN, base58(dati(18, WALLET)), CONTO_USDC, USDC)));

        assertTrue(Trans_Solana.ContiTokenDelWallet(tx, WALLET).contains(CONTO_USDC));
        assertEquals(0, gambaSol(tx).signum());
    }

    @Test
    void affittoPagatoPerIlContoDelDestinatarioRestaUnCosto() {
        JSONObject tx = tx(WALLET, 5000,
                conto(WALLET, -2044280L, saldoToken(CONTO_USDC, WALLET, USDC, "-10000000", 6)),
                conto(CONTO_ALTRUI, 2039280L, saldoToken(CONTO_ALTRUI, ALTRO, USDC, "10000000", 6)))
                .put("instructions", new JSONArray()
                        .put(istr(ATA, "2", WALLET, CONTO_ALTRUI, ALTRO, USDC, SYSTEM, TOKEN)));

        assertFalse(Trans_Solana.ContiTokenDelWallet(tx, WALLET).contains(CONTO_ALTRUI));
        assertEquals(new BigDecimal("-0.00203928"), gambaSol(tx));
    }

    @Test
    void chiusuraDelProprioContoNonEUnIncassoDiSol() {
        JSONObject tx = tx(WALLET, 5000,
                conto(WALLET, 2039280L - 5000),
                conto(CONTO_USDC, -2039280L))
                .put("instructions", new JSONArray()
                        .put(istr(TOKEN, "A", CONTO_USDC, WALLET, WALLET)));

        assertEquals(0, gambaSol(tx).signum());
    }

    @Test
    void contoApertoDaAltriNonDiventaSolRicevuto() {
        //Chi manda il token apre il conto del wallet e paga lui: il wallet non firma e non ha ceduto nulla
        JSONObject tx = tx(ALTRO, 5000,
                conto(ALTRO, -2044280L, saldoToken(CONTO_ALTRUI, ALTRO, USDC, "-1000000", 6)),
                conto(CONTO_USDC, 2039280L, saldoToken(CONTO_USDC, WALLET, USDC, "1000000", 6)))
                .put("instructions", new JSONArray()
                        .put(istr(ATA, "2", ALTRO, CONTO_USDC, WALLET, USDC, SYSTEM, TOKEN)));

        assertEquals(BigDecimal.ZERO, Trans_Solana.VariazioneSolContiTokenPropri(tx, WALLET));
    }

    // ---------------------------------------------------------------- posizioni Orca (Whirlpool)
    //Apertura e chiusura nella forma di quelle di Orca (pool token/USDC e token/SOL): commissioni, mance e importi inventati, indirizzi
    //inventati. Gli affitti sono i minimi standard di Solana per la dimensione dei conti, uguali per tutti

    private static final String WHIRLPOOL = Trans_Solana.PROGRAMMA_WHIRLPOOL;
    private static final String TOKEN2022 = "TokenzQdBNbLqP5VEhdkAS6EPFLC1PHnBqCXEpPxuEb";
    private static final String POOL = indirizzo(20);
    private static final String POSIZIONE = indirizzo(21);
    private static final String MINT_POSIZIONE = indirizzo(22);
    private static final String CONTO_NFT = indirizzo(23);
    private static final String TICK_ARRAY = indirizzo(24);
    private static final String VAULT_SOL = indirizzo(25);
    private static final String MANCIA = indirizzo(26);
    private static final String METADATI = indirizzo(27);
    private static final String CONTO_TOKEN = indirizzo(28);

    /** Dati di un'istruzione Anchor: discriminatore (esadecimale) seguito da qualche byte di argomenti. */
    private static String anchor(String discriminatore) {
        byte[] d = new byte[16];
        for (int i = 0; i < 8; i++) d[i] = (byte) Integer.parseInt(discriminatore.substring(2 * i, 2 * i + 2), 16);
        d[8] = 1;
        return base58(d);
    }

    @Test
    void aperturaPosizioneOrca_affittoDiPosizioneMintETickArrayNonEntraNelloScambio() {
        JSONObject tx = tx(WALLET, 9871,
                conto(WALLET, -8426524L, saldoToken(CONTO_USDC, WALLET, USDC, "-418250", 6)),
                conto(MINT_POSIZIONE, 2941320L),
                conto(MANCIA, 8213L),
                conto(TICK_ARRAY, 1559040L),
                conto(CONTO_NFT, 1513840L, saldoToken(CONTO_NFT, WALLET, MINT_POSIZIONE, "1", 0)),
                conto(POSIZIONE, 2394240L))
                .put("instructions", new JSONArray()
                        //open_position_with_token_extensions: [funder, owner, posizione, mint, conto NFT, pool, ...]
                        .put(istr(WHIRLPOOL, anchor("d42f5f5c726683fa"), WALLET, WALLET, POSIZIONE, MINT_POSIZIONE, CONTO_NFT, POOL,
                                TOKEN2022, SYSTEM, ATA, MANCIA))
                        //increase_liquidity_by_token_amounts_v2: tick array alle posizioni 13 e 14
                        .put(istr(WHIRLPOOL, anchor("effb097cd2c6352b"), POOL, TOKEN2022, TOKEN, indirizzo(29), WALLET, POSIZIONE,
                                CONTO_NFT, indirizzo(30), USDC, CONTO_TOKEN, CONTO_USDC, indirizzo(31), indirizzo(32), TICK_ARRAY, TICK_ARRAY)));

        assertEquals(java.util.Set.of(POSIZIONE, MINT_POSIZIONE, TICK_ARRAY), Trans_Solana.ContiPosizioniLiquidita(tx, WALLET));
        //Resta solo il SOL andato davvero ad altri (prima la gamba SOL era -0,006902813)
        assertEquals(new BigDecimal("-0.000008213"), gambaSol(tx));
    }

    @Test
    void chiusuraPosizioneOrca_restaSoloIlSolUscitoDallaPool() {
        JSONObject tx = tx(WALLET, 9659,
                conto(WALLET, 21147212L),
                conto(TICK_ARRAY, -1559040L),
                conto(POSIZIONE, -2394240L),
                conto(VAULT_SOL, -12750418L, saldoToken(VAULT_SOL, POOL, Trans_Solana.MINT_WSOL, "-12750418", 9)),
                conto(CONTO_NFT, -1513840L, saldoToken(CONTO_NFT, WALLET, MINT_POSIZIONE, "-1", 0)),
                conto(MANCIA, 1987L),
                conto(MINT_POSIZIONE, -2941320L))
                .put("instructions", new JSONArray()
                        //decrease_liquidity_v2
                        .put(istr(WHIRLPOOL, anchor("3a7fbc3e4f52c460"), POOL, TOKEN, TOKEN, indirizzo(29), WALLET, POSIZIONE, CONTO_NFT,
                                Trans_Solana.MINT_WSOL, indirizzo(30), CONTO_TOKEN, indirizzo(33), VAULT_SOL, indirizzo(31), TICK_ARRAY, TICK_ARRAY))
                        //close_position_with_token_extensions: [autorità, destinatario, posizione, mint, conto NFT, programma]
                        .put(istr(WHIRLPOOL, anchor("01b6873b9b1963df"), WALLET, WALLET, POSIZIONE, MINT_POSIZIONE, CONTO_NFT, TOKEN2022)));

        //Prima la gamba SOL era 0,019643031: comprendeva i 0,0068946 SOL di affitto restituiti
        assertEquals(new BigDecimal("0.012748431"), gambaSol(tx));
    }

    @Test
    void aperturaConMetadati_ilContoDeiMetadatiRestaUnCosto() {
        //open_position_with_metadata: [funder, owner, posizione, mint, metadati, conto NFT, pool, ...]: Orca non chiude i metadati
        JSONObject tx = tx(WALLET, 5000,
                conto(WALLET, -2394240L - 1461600L - 5616720L - 2039280L - 5000L),
                conto(POSIZIONE, 2394240L),
                conto(MINT_POSIZIONE, 1461600L),
                conto(METADATI, 5616720L),
                conto(CONTO_NFT, 2039280L, saldoToken(CONTO_NFT, WALLET, MINT_POSIZIONE, "1", 0)))
                .put("instructions", new JSONArray()
                        .put(istr(WHIRLPOOL, anchor("f21d86303a6e0e3c"), WALLET, WALLET, POSIZIONE, MINT_POSIZIONE, METADATI, CONTO_NFT, POOL)));

        assertFalse(Trans_Solana.ContiPosizioniLiquidita(tx, WALLET).contains(METADATI));
        //Il mint classico non lo chiude nessuno (0,0014616 SOL): resta nella gamba SOL, come i metadati (0,00561672)
        assertFalse(Trans_Solana.ContiPosizioniLiquidita(tx, WALLET).contains(MINT_POSIZIONE));
        assertEquals(new BigDecimal("-0.00707832"), gambaSol(tx));
    }

    @Test
    void ilMintClassicoDiUnaPosizioneNonSiRimborsa_apertura_e_chiusura() {
        //open_position / close_position (mint classico, come le posizioni del 2024): all'apertura 0,00239424 posizione + 0,0014616 mint
        //+ 0,00203928 conto dell'NFT; alla chiusura tornano solo posizione e conto dell'NFT (rimborso 0,00443352, misurato su una chiusura vera)
        JSONObject apertura = tx(WALLET, 9871,
                conto(WALLET, -(2394240L + 1461600L + 2039280L) - 9871L),
                conto(POSIZIONE, 2394240L),
                conto(MINT_POSIZIONE, 1461600L),
                conto(CONTO_NFT, 2039280L, saldoToken(CONTO_NFT, WALLET, MINT_POSIZIONE, "1", 0)))
                .put("instructions", new JSONArray()
                        .put(istr(WHIRLPOOL, anchor("87802f4d0f98f031"), WALLET, WALLET, POSIZIONE, MINT_POSIZIONE, CONTO_NFT, POOL)));
        assertEquals(java.util.Set.of(POSIZIONE), Trans_Solana.ContiPosizioniLiquidita(apertura, WALLET));
        assertEquals(new BigDecimal("-0.0014616"), gambaSol(apertura), "il mint è speso davvero: resta nello scambio");
        JSONObject chiusura = tx(WALLET, 9659,
                conto(WALLET, 2394240L + 2039280L - 9659L),
                conto(POSIZIONE, -2394240L),
                conto(CONTO_NFT, -2039280L, saldoToken(CONTO_NFT, WALLET, MINT_POSIZIONE, "-1", 0)))
                .put("instructions", new JSONArray()
                        .put(istr(WHIRLPOOL, anchor("7b86510031446262"), WALLET, WALLET, POSIZIONE, MINT_POSIZIONE, CONTO_NFT, TOKEN)));
        assertEquals(java.util.Set.of(POSIZIONE), Trans_Solana.ContiPosizioniLiquidita(chiusura, WALLET));
        assertEquals(0, gambaSol(chiusura).signum(), "il rimborso è tutto affitto che resta del wallet");
    }

    @Test
    void restoMinuscoloDiUnaPosizioneVaNellaCommissione() {
        //Apertura su pool senza SOL: tolto l'affitto restano 8.213 lamport usciti, un costo della transazione
        JSONObject posizione = tx(WALLET, 9871, conto(WALLET, -9871L - 8213L))
                .put("instructions", new JSONArray()
                        .put(istr(WHIRLPOOL, anchor("d42f5f5c726683fa"), WALLET, WALLET, POSIZIONE, MINT_POSIZIONE, CONTO_NFT, POOL)));
        assertTrue(Trans_Solana.ResiduoDaCommissione(new BigDecimal("-0.000008213"), posizione, WALLET));
        //Non un SOL versato davvero nella pool, non un'entrata, non fuori da una posizione, non se paga un altro
        assertFalse(Trans_Solana.ResiduoDaCommissione(new BigDecimal("-0.00672315"), posizione, WALLET));
        assertFalse(Trans_Solana.ResiduoDaCommissione(new BigDecimal("0.000001987"), posizione, WALLET));
        JSONObject senzaPosizione = tx(WALLET, 5000, conto(WALLET, -13213L)).put("instructions", new JSONArray());
        assertFalse(Trans_Solana.ResiduoDaCommissione(new BigDecimal("-0.000008213"), senzaPosizione, WALLET));
        JSONObject pagaAltri = tx(ALTRO, 5000, conto(WALLET, -8213L))
                .put("instructions", new JSONArray()
                        .put(istr(WHIRLPOOL, anchor("d42f5f5c726683fa"), ALTRO, WALLET, POSIZIONE, MINT_POSIZIONE, CONTO_NFT, POOL)));
        assertFalse(Trans_Solana.ResiduoDaCommissione(new BigDecimal("-0.000008213"), pagaAltri, WALLET));
    }

    @Test
    void solVersatoDavveroInUnaPoolConSolRestaNelloScambioAnchePiccolissimo() {
        //Aumento di liquidità su una pool con SOL: 50.000 lamport passano come WSOL dal wallet al vault della pool
        JSONObject versamento = tx(WALLET, 10000, conto(WALLET, -10000L - 50000L))
                .put("instructions", new JSONArray()
                        .put(istr(WHIRLPOOL, anchor("2e9cf3760dcdfbb2"), POOL, WALLET, WALLET, POSIZIONE, CONTO_NFT, CONTO_TOKEN,
                                CONTO_WSOL_TEMP, VAULT_SOL, VAULT_POOL, TICK_ARRAY, TICK_ARRAY)))
                .put("tokenTransfers", new JSONArray().put(new JSONObject()
                        .put("fromUserAccount", WALLET).put("toUserAccount", POOL).put("mint", Trans_Solana.MINT_WSOL)
                        .put("tokenAmount", new BigDecimal("0.00005"))));
        assertTrue(Trans_Solana.WsolDalWallet(versamento, WALLET));
        assertFalse(Trans_Solana.ResiduoDaCommissione(new BigDecimal("-0.00005"), versamento, WALLET));
        //Il WSOL che arriva al wallet (ritiro) o un altro token versato non contano: il resto torna una mancia
        JSONObject altroToken = new JSONObject(versamento.toString()).put("tokenTransfers", new JSONArray().put(new JSONObject()
                .put("fromUserAccount", WALLET).put("toUserAccount", POOL).put("mint", USDC).put("tokenAmount", new BigDecimal("0.5"))));
        assertFalse(Trans_Solana.WsolDalWallet(altroToken, WALLET));
        assertTrue(Trans_Solana.ResiduoDaCommissione(new BigDecimal("-0.000001024"), altroToken, WALLET));
        JSONObject wsolAlWallet = new JSONObject(versamento.toString()).put("tokenTransfers", new JSONArray().put(new JSONObject()
                .put("fromUserAccount", POOL).put("toUserAccount", WALLET).put("mint", Trans_Solana.MINT_WSOL)
                .put("tokenAmount", new BigDecimal("0.0001"))));
        assertFalse(Trans_Solana.WsolDalWallet(wsolAlWallet, WALLET));
    }

    @Test
    void istruzioniWhirlpoolSconosciuteEAltriProgrammiNonToccanoNulla() {
        JSONObject tx = tx(WALLET, 5000, conto(WALLET, -1005000L), conto(POSIZIONE, 1000000L))
                .put("instructions", new JSONArray()
                        //swap di Whirlpool: nessun conto di posizione
                        .put(istr(WHIRLPOOL, anchor("f8c69e91e17587c8"), POOL, POSIZIONE, MINT_POSIZIONE))
                        //stesso discriminatore dell'apertura ma su un altro programma
                        .put(istr(SYSTEM, anchor("d42f5f5c726683fa"), WALLET, WALLET, POSIZIONE, MINT_POSIZIONE)));

        assertTrue(Trans_Solana.ContiPosizioniLiquidita(tx, WALLET).isEmpty());
        assertEquals(new BigDecimal("-0.001"), gambaSol(tx));
    }

    @Test
    void decodificaBase58ConservaGliZeriIniziali() {
        assertArrayEquals(new byte[32], Trans_Solana.DecodificaBase58(SYSTEM));
        assertArrayEquals(new byte[]{9}, Trans_Solana.DecodificaBase58("A"));
        assertNull(Trans_Solana.DecodificaBase58("0OIl"));
    }

    // ---------------------------------------------------------------- costruzione delle transazioni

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

    private static byte[] dati(int istruzione, String proprietario) {
        byte[] p = Trans_Solana.DecodificaBase58(proprietario);
        byte[] d = new byte[1 + p.length];
        d[0] = (byte) istruzione;
        System.arraycopy(p, 0, d, 1, p.length);
        return d;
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
}
