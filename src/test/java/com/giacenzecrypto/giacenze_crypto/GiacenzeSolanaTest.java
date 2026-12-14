package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * {@link GiacenzeSolana}: il saldo di oggi di un wallet Solana per la colonna di confronto. Le risposte di Helius sono
 * inventate, nessuna rete. Quello che non deve rompersi: la colonna scrive il saldo reale (provato su tre wallet veri dove il
 * SOL del programma era uguale a {@code getBalance} nonostante i conti token), l'affitto dei conti spiega una differenza ma non
 * la nasconde, un saldo non letto non diventa mai zero e Token-2022 non e' un token a zero.
 */
class GiacenzeSolanaTest {

    static final String WALLET = Trans_Solana.PROGRAMMA_WHIRLPOOL; //un indirizzo Solana valido qualunque
    static final String USDC = "EPjFWdd5AufqSSqeM2qN1xzybapC8G4wEGGkZwyTDt1v";
    static final String PYUSD = "2b1kV6DkPAnxd5ixfnxCpjxmKwqjjaYmCZfHsFu24GXo";
    static final String ALTRO = "7vfCXTUXx5WJV5JADk17DUJ4ksgau7utNKj4b963voxs";
    static final String CHIAVE_SOL = "SOL;Crypto;SOL;SOL";

    // ------------------------------------------------------------------------------------------------ costruzione

    static JsonObject conto(long lamport, String mint, String importo, int decimali) {
        JsonObject q = new JsonObject();
        q.addProperty("amount", importo);
        q.addProperty("decimals", decimali);
        q.addProperty("uiAmount", 0.123456789); //il double non si usa mai
        JsonObject info = new JsonObject();
        info.addProperty("mint", mint);
        info.add("tokenAmount", q);
        JsonObject parsed = new JsonObject();
        parsed.add("info", info);
        JsonObject data = new JsonObject();
        data.add("parsed", parsed);
        JsonObject account = new JsonObject();
        account.addProperty("lamports", lamport);
        account.add("data", data);
        JsonObject o = new JsonObject();
        o.addProperty("pubkey", "ContoQualunque");
        o.add("account", account);
        return o;
    }

    static JsonObject elenco(JsonObject... conti) {
        JsonArray a = new JsonArray();
        for (JsonObject c : conti) a.add(c);
        JsonObject o = new JsonObject();
        o.add("context", new JsonObject());
        o.add("value", a);
        return o;
    }

    static JsonObject balance(long lamport) {
        JsonObject o = new JsonObject();
        o.add("context", new JsonObject());
        o.addProperty("value", lamport);
        return o;
    }

    /**
     * 2,5 SOL; programma token: USDC su due conti, wSOL con 1 SOL, un conto vuoto; Token-2022: PYUSD.
     * Saldo reale = 2,5 + 1 (wSOL) = 3,5. Affitti: quattro conti da 2.039.280 (due USDC, il vuoto, il wSOL senza il suo
     * importo) e uno da 2.157.600 (Token-2022).
     */
    static GiacenzeSolana.Saldi saldiDiProva() {
        return GiacenzeSolana.Interpreta(balance(2_500_000_000L),
                elenco(conto(2_039_280L, USDC, "1500000", 6),
                        conto(2_039_280L, USDC, "250000", 6),
                        conto(1_002_039_280L, Trans_Solana.MINT_WSOL, "1000000000", 9),
                        conto(2_039_280L, ALTRO, "0", 9)),
                elenco(conto(2_157_600L, PYUSD, "3000000", 6)));
    }

    static GiacenzeBlockchain.Richiesta riga(String moneta, String tipo, String address) {
        return new GiacenzeBlockchain.Richiesta(moneta + ";" + tipo + ";" + address + ";SOL", moneta, tipo, address);
    }

    static final GiacenzeBlockchain.Richiesta SOL = riga("SOL", "Crypto", "SOL");

    static String testoSol(String qtaArchivio) {
        return GiacenzeSolana.Testi(List.of(SOL), saldiDiProva(), Map.of(CHIAVE_SOL, qtaArchivio)).get(CHIAVE_SOL);
    }

    // ------------------------------------------------------------------------------------------------ interpretazione

    @Test
    void ilSolRealeEIlSaldoPiuIlWsolEL_affittoDeiContiSiTieneAParte() {
        GiacenzeSolana.Saldi s = saldiDiProva();
        assertEquals(0, new BigDecimal("2.5").compareTo(s.sol()));
        assertEquals(0, new BigDecimal("1").compareTo(s.wsol()));
        assertEquals(0, new BigDecimal("3.5").compareTo(s.SolReale()));
        assertEquals(5, s.conti());
        //Il wSOL porta nei lamport anche il suo importo: dell'affitto resta solo quanto trattiene in piu'
        assertEquals(List.of(2_039_280L, 2_039_280L, 2_039_280L, 2_039_280L, 2_157_600L), s.affitti().stream().sorted().toList());
    }

    @Test
    void ITokenSiSommanoPerMintEIlWsolNonEUnToken() {
        Map<String, BigDecimal> t = saldiDiProva().token();
        assertEquals(0, new BigDecimal("1.75").compareTo(t.get(USDC)), "due conti dello stesso mint");
        assertEquals(0, new BigDecimal("3").compareTo(t.get(PYUSD)), "Token-2022 letto come l'altro programma");
        assertEquals(0, BigDecimal.ZERO.compareTo(t.get(ALTRO)), "conto vuoto: zero");
        assertFalse(t.containsKey(Trans_Solana.MINT_WSOL), "il wSOL e' SOL, non un token");
    }

    @Test
    void laQuantitaUsaAmountEDecimaliNonUiAmount() {
        GiacenzeSolana.Saldi s = GiacenzeSolana.Interpreta(balance(0),
                elenco(conto(2_039_280L, USDC, "123456789", 9)), elenco());
        assertEquals(0, new BigDecimal("0.123456789").compareTo(s.token().get(USDC)));
    }

    @Test
    void unaRispostaSenzaLaFormaAttesaNonDaUnSaldo() {
        JsonObject errore = new JsonObject();
        errore.addProperty("value", "non e' un elenco");
        assertThrows(IllegalArgumentException.class, () -> GiacenzeSolana.Interpreta(null, elenco(), elenco()));
        assertThrows(IllegalArgumentException.class, () -> GiacenzeSolana.Interpreta(new JsonObject(), elenco(), elenco()));
        assertThrows(IllegalArgumentException.class, () -> GiacenzeSolana.Interpreta(balance(1), errore, elenco()));
        assertThrows(IllegalArgumentException.class, () -> GiacenzeSolana.Interpreta(balance(1), elenco(), null));
    }

    // ------------------------------------------------------------------------------------------------ la riga SOL

    @Test
    void senzaDifferenzaSiScriveIlSaldoRealeEComeOgniRigaSiColora() {
        String t = testoSol("3.5");
        assertEquals("3.5", t);
        assertEquals(Boolean.TRUE, GiacenzeBlockchain.Coincide("3.5", t));
        //Un archivio che ha meno del reale (o piu', ma non per l'affitto) resta un numero e si colora
        assertEquals(Boolean.FALSE, GiacenzeBlockchain.Coincide("3.4", testoSol("3.4")));
    }

    @Test
    void laDifferenzaDiAffittoSiVedeMaNonSiColora() {
        //Due conti da 0,00203928 aperti dal wallet con l'importazione che ne tiene l'affitto nel SOL (M13)
        String t = testoSol("3.50407856");
        assertTrue(t.startsWith("3.5 (+0.00407856"), t);
        assertTrue(t.contains("affitto conti token"), t);
        assertNull(GiacenzeBlockchain.Coincide("3.50407856", t), "con il testo in coda la riga non si colora");
        //Un conto per tipo di affitto: 0,00203928 + 0,0021576
        assertTrue(testoSol("3.50419688").contains("affitto conti token"));
        //Tutti i conti: quattro da 2.039.280 e uno da 2.157.600
        assertTrue(testoSol("3.51031472").contains("affitto conti token"));
    }

    @Test
    void unaDifferenzaCheNonSiOttieneDagliAffittiRestaUnNumero() {
        assertEquals("3.5", testoSol("3.501"), "non e' una somma di affitti");
        assertEquals("3.5", testoSol("3.51031473"), "un lamport in piu' del totale degli affitti");
        //Cinque conti da 0,00203928 non ci sono: ce ne sono quattro
        assertEquals("3.5", testoSol("3.5101964"));
        //Differenza negativa: il programma ha meno del reale, l'affitto non c'entra
        assertEquals("3.5", testoSol("3.49796072"));
        //Quantita' non numerica o ignota: solo il saldo
        assertEquals("3.5", testoSol("n.d."));
        assertEquals("3.5", GiacenzeSolana.Testi(List.of(SOL), saldiDiProva(), null).get(CHIAVE_SOL));
    }

    @Test
    void laRicercaDegliAffittiResistePerCentinaiaDiConti() {
        List<Long> affitti = new ArrayList<>();
        for (int i = 0; i < 400; i++) affitti.add(2_039_280L);
        for (int i = 0; i < 30; i++) affitti.add(2_157_600L);
        assertTrue(GiacenzeSolana.AffittoSpiega(new BigDecimal("0.00203928").multiply(new BigDecimal(399)), affitti));
        assertTrue(GiacenzeSolana.AffittoSpiega(new BigDecimal("0.00203928").multiply(new BigDecimal(2))
                .add(new BigDecimal("0.0021576").multiply(new BigDecimal(30))), affitti));
        assertFalse(GiacenzeSolana.AffittoSpiega(new BigDecimal("0.00203928").multiply(new BigDecimal(401)), affitti));
        assertFalse(GiacenzeSolana.AffittoSpiega(new BigDecimal("0.0000000001"), affitti), "meno di un lamport");
        assertFalse(GiacenzeSolana.AffittoSpiega(BigDecimal.ZERO, affitti));
        assertFalse(GiacenzeSolana.AffittoSpiega(new BigDecimal("0.002"), List.of()));
    }

    // ------------------------------------------------------------------------------------------------ righe

    @Test
    void classificaSolTokenENft() {
        assertEquals(GiacenzeBlockchain.TipoRiga.NATIVA, GiacenzeSolana.Classifica("SOL", "Crypto", "SOL"));
        assertEquals(GiacenzeBlockchain.TipoRiga.NATIVA, GiacenzeSolana.Classifica("SOL", "Crypto", ""));
        assertEquals(GiacenzeBlockchain.TipoRiga.TOKEN, GiacenzeSolana.Classifica("USDC", "Crypto", USDC));
        assertEquals(GiacenzeBlockchain.TipoRiga.ESCLUSA, GiacenzeSolana.Classifica("USDC", "NFT", USDC), "gli NFT restano fuori");
        assertEquals(GiacenzeBlockchain.TipoRiga.ESCLUSA, GiacenzeSolana.Classifica("EUR", "FIAT", "EUR"));
        assertEquals(GiacenzeBlockchain.TipoRiga.ESCLUSA, GiacenzeSolana.Classifica("BAT", "Crypto", ""),
                "un token senza mint nell'archivio non si legge, come sulle reti EVM");
        assertEquals(GiacenzeBlockchain.TipoRiga.ESCLUSA, GiacenzeSolana.Classifica("wSOL", "Crypto", Trans_Solana.MINT_WSOL));
    }

    @Test
    void ITestiNonInventanoUnZeroEFannoStareFuoriLeRigheEscluse() {
        String mai = "9xQeWvG816bUx9EPjHmaT23yvVM2ZWbrrpZb9PusVFin";
        List<GiacenzeBlockchain.Richiesta> righe = List.of(SOL, riga("USDC", "Crypto", USDC), riga("MAI", "Crypto", mai),
                riga("PIXEL", "NFT", ALTRO), riga("EUR", "FIAT", "EUR"), riga("BAT", "Crypto", ""));
        Map<String, String> t = GiacenzeSolana.Testi(righe, saldiDiProva(), Map.of());
        assertEquals(3, t.size(), "NFT, FIAT e token senza mint non hanno testo");
        assertEquals(0, new BigDecimal("3.5").compareTo(new BigDecimal(t.get(CHIAVE_SOL))));
        assertEquals(0, new BigDecimal("1.75").compareTo(new BigDecimal(t.get("USDC;Crypto;" + USDC + ";SOL"))));
        assertEquals("0", t.get("MAI;Crypto;" + mai + ";SOL"), "nessun conto per quel mint: zero vero");

        //Lettura non riuscita: n.d. per le righe che si leggono, mai zero
        Map<String, String> nd = GiacenzeSolana.Testi(righe, null, Map.of());
        assertEquals(3, nd.size());
        for (String v : nd.values()) assertEquals(GiacenzeBlockchain.NON_DISPONIBILE, v);
    }

    @Test
    void ilMintSiTrovaAnchePerMaiuscole() {
        //La tabella passa l'indirizzo com'e' nell'archivio, ma un solo token trovato con altre maiuscole non deve diventare zero
        Map<String, String> t = GiacenzeSolana.Testi(List.of(riga("USDC", "Crypto", USDC.toLowerCase())), saldiDiProva(), Map.of());
        assertEquals(1, t.size());
        assertEquals(0, new BigDecimal("1.75").compareTo(new BigDecimal(t.values().iterator().next())));
    }

    // ------------------------------------------------------------------------------------------------ wallet

    @Test
    void ilWalletSiLeggeSoloSeIlSottoWalletEQuelloDellIndirizzo() {
        String w = WALLET + " (SOL)";
        assertEquals(WALLET, GiacenzeSolana.IndirizzoDaLeggere(w, "Wallet", List.of("Wallet")));
        assertEquals(WALLET, GiacenzeSolana.IndirizzoDaLeggere(w, "Tutti", List.of("Wallet")));
        assertEquals(WALLET, GiacenzeSolana.IndirizzoDaLeggere(w, "Tutti", null));
        //Con la cauzione Orca o la Piattaforma il "Tutti" comprende monete che non sono all'indirizzo
        assertNull(GiacenzeSolana.IndirizzoDaLeggere(w, "Tutti", List.of("Wallet", CauzionePosizioni.SOTTOWALLET)));
        assertNull(GiacenzeSolana.IndirizzoDaLeggere(w, CauzionePosizioni.SOTTOWALLET, List.of("Wallet", CauzionePosizioni.SOTTOWALLET)));
        assertNull(GiacenzeSolana.IndirizzoDaLeggere(w, "Piattaforma/DeFi", List.of("Wallet", "Piattaforma/DeFi")));
        assertNull(GiacenzeSolana.IndirizzoDaLeggere("Tutti", "Wallet", List.of("Wallet")));
        assertNull(GiacenzeSolana.IndirizzoDaLeggere(null, "Wallet", List.of("Wallet")));
        assertNull(GiacenzeSolana.IndirizzoDaLeggere("0x1111111111111111111111111111111111111111 (ETH)", "Wallet", List.of("Wallet")),
                "un wallet EVM non e' di Solana");
    }

    // ------------------------------------------------------------------------------------------------ chiamate

    @Test
    void leggeConTreChiamateELeParteDalProgrammaGiusto() throws Exception {
        List<String> metodi = new ArrayList<>();
        List<String> programmi = new ArrayList<>();
        GiacenzeSolana.Saldi s = GiacenzeSolana.Leggi(WALLET, (metodo, p) -> {
            metodi.add(metodo);
            assertEquals(WALLET, p.get(0).getAsString());
            if (metodo.equals("getBalance")) return balance(1_000_000_000L);
            programmi.add(p.get(1).getAsJsonObject().get("programId").getAsString());
            assertEquals("jsonParsed", p.get(2).getAsJsonObject().get("encoding").getAsString());
            return programmi.size() == 1 ? elenco(conto(2_039_280L, USDC, "5000000", 6)) : elenco();
        });
        assertEquals(List.of("getBalance", "getTokenAccountsByOwner", "getTokenAccountsByOwner"), metodi);
        assertEquals(List.of(GiacenzeSolana.PROGRAMMA_TOKEN, GiacenzeSolana.PROGRAMMA_TOKEN_2022), programmi);
        assertEquals(0, new BigDecimal("5").compareTo(s.token().get(USDC)));
        assertEquals(0, new BigDecimal("1").compareTo(s.SolReale()));
        assertEquals(List.of(2_039_280L), s.affitti());
    }

    @Test
    void seUnaChiamataFallisceNonEsisteUnSaldoParziale() {
        //Token-2022 non risponde: i soli token del programma classico sembrerebbero tutti i token
        assertThrows(Exception.class, () -> GiacenzeSolana.Leggi(WALLET, (metodo, p) -> {
            if (metodo.equals("getBalance")) return balance(1);
            if (p.get(1).getAsJsonObject().get("programId").getAsString().equals(GiacenzeSolana.PROGRAMMA_TOKEN_2022)) {
                throw new java.io.IOException("HTTP 429");
            }
            return elenco();
        }));
        //Una risposta vuota di rete (null) e' un errore, non un wallet vuoto
        assertThrows(IllegalArgumentException.class, () -> GiacenzeSolana.Leggi(WALLET, (metodo, p) -> (JsonElement) null));
        assertThrows(IllegalArgumentException.class, () -> GiacenzeSolana.Leggi(WALLET, (metodo, p) -> new JsonPrimitive("x")));
    }
}
