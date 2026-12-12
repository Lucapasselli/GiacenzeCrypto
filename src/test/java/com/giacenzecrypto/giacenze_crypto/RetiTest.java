package com.giacenzecrypto.giacenze_crypto;

import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

/**
 * {@code config/varie/Reti.json} ({@link Reti}) e {@code config/varie/IndirizziServizi.json} ({@link IndirizziServizi}).
 * Fissa quello che il file ha sostituito nel codice, cosi' una modifica del file che lo cambia per sbaglio si vede.
 */
public class RetiTest {

    /**
     * Aggiungere reti al file e' lo scopo: si controlla che quelle di prima ci siano ancora, nello stesso ordine. Blast non
     * c'e' piu' dal 10/12/2026: la rete ha chiuso il 26/10/2026 ({@code "chiusa"}), resta solo fra le reti riconosciute.
     */
    @Test
    public void laTendinaDiGestioneWalletContieneQuellaDiPrima() {
        List<String> prima = List.of("--- nessuna selezione ---", "Arbitrum (ARB)", "Avalanche (AVAX)", "Base (BASE)", "Berachain (BERA)",
                "Binance Smart Chain (BSC)", "Bitcoin (BTC)", "Cronos Chain (CRO)", "Ethereum (ETH)", "Gnosis Chain (GNOSIS)",
                "Solana (SOL)", "Polygon (POL)", "Monad (MONAD)", "Linea (LINEA)", "Unichain (UNICHAIN)",
                "World Chain (WORLD)", "Taiko (TAIKO)", "Abstract (ABSTRACT)", "Katana (KATANA)", "Sonic (SONIC)", "Mantle (MANTLE)",
                "Optimism (OP)", "HyperEVM (HYPEREVM)", "Ink (INK)", "Robinhood Chain (ROBINHOOD)", "X Layer (XLAYER)");
        List<String> ora = List.of(Reti.EtichetteComboWallet());
        int i = 0;
        for (String v : ora) if (i < prima.size() && v.equals(prima.get(i))) i++;
        assertEquals(prima.size(), i, "manca o e' fuori ordine: " + (i < prima.size() ? prima.get(i) : ""));
        assertEquals("--- nessuna selezione ---", ora.get(0));
        assertTrue(Reti.EtichetteImport().length >= 40);
        assertTrue(List.of(Reti.EtichetteImport()).containsAll(List.of("Cardano (ADA)", "Zcash (ZEC)", "Tron (TRX)")));
        assertFalse(ora.contains("Blast (BLAST)"));
    }

    /**
     * Una rete chiusa resta {@code defi} (prezzi per indirizzo da {@code Mappa_ChainExplorer}, nomi dei wallet in archivio,
     * logo dalla finestra di importazione) ma non si possono aggiungere wallet.
     */
    @Test
    public void unaReteChiusaRestaPerIPrezziMaNonSiAggiungonoWallet() {
        assertEquals("2026-10-26", Reti.Chiusa("blast"));
        assertTrue(Reti.isDefi("BLAST"));
        assertTrue(List.of(Reti.EtichetteImport()).contains("Blast (BLAST)"));
        assertTrue(Reti.Get("BLAST").nodiStorico().isEmpty());
        assertNull(Reti.Chiusa("ETH"));
        assertNull(Reti.Chiusa("SCONOSCIUTA"));
        assertTrue(Funzioni_WalletDeFi.isValidDefiWallet("0x1111111111111111111111111111111111111111 (BLAST)"));
        String testo = Importazioni.Testo_ReteChiusa("BLAST", "2026-10-26");
        assertTrue(testo.startsWith("La rete Blast è stata chiusa il 26/10/2026.\n"), testo);
        assertTrue(testo.contains("I movimenti già in archivio restano."), testo);
    }

    /** Una data di chiusura sbagliata fa scartare il file (vale la copia nel jar), come ogni altro valore non valido. */
    @Test
    public void laDataDiChiusuraDeveEssereVera() {
        String base = "{\"reti\":[{\"id\":\"ABC\",\"nome\":\"Abc\",\"defi\":true,\"urlTransazione\":\"https://x.example/tx/{hash}\","
                + "\"chiusa\":\"%s\"}]}";
        assertEquals("2026-10-26", Reti.Interpreta(String.format(base, "2026-10-26"), "prova").perId().get("ABC").chiusa());
        assertEquals("", Reti.Interpreta(base.replace(",\"chiusa\":\"%s\"", ""), "prova").perId().get("ABC").chiusa());
        assertNull(Reti.Interpreta(String.format(base, "26/10/2026"), "prova"));
        assertNull(Reti.Interpreta(String.format(base, "2026-02-30"), "prova"));
        assertNull(Reti.Interpreta(String.format(base, "si"), "prova"));
    }

    @Test
    public void lePagineDelBrowserSonoQuelleDiPrima() {
        assertEquals("https://bscscan.com/token/0xT?a=0xW", Funzioni_WalletDeFi.UrlMovimentiWallet("0xW", "0xT", "bsc"));
        assertEquals("https://explorer.inkonchain.com/address/0xW?tab=token_transfers&token=0xT",
                Funzioni_WalletDeFi.UrlMovimentiWallet("0xW", "0xT", "INK"));
        assertEquals("https://mempool.space/address/bc1q", Funzioni_WalletDeFi.UrlMovimentiWallet("bc1q", "", "BTC"));
        assertEquals("https://solscan.io/account/S#portfolio", Funzioni_WalletDeFi.UrlSituazioneWallet("S", "SOL"));
        assertEquals("https://robinhoodchain.blockscout.com/address/0xW?tab=tokens", Funzioni_WalletDeFi.UrlSituazioneWallet("0xW", "ROBINHOOD"));
        //AVAX non ha mai avuto queste due pagine: il pulsante non apre nulla, come prima
        assertNull(Funzioni_WalletDeFi.UrlMovimentiWallet("0xW", "0xT", "AVAX"));
        assertNull(Funzioni_WalletDeFi.UrlSituazioneWallet("0xW", "AVAX"));
        assertNull(Funzioni_WalletDeFi.UrlSituazioneWallet("0xW", "ADA"));
    }

    @Test
    public void lApiDegliExplorerNonSiScriveNelFile() {
        //A quelle API va la ApiKey: l'indirizzo lo costruisce il codice dal chain id, o e' nel codice
        assertEquals("https://api.etherscan.io/v2/api?chainid=42161", Reti.Get("ARB").api());
        assertEquals("https://explorer-api.cronos.org/mainnet/api/v2", Reti.Get("CRO").api());
        assertEquals("", Reti.Get("INK").api());
        String json = "{\"reti\":[{\"id\":\"ABC\",\"nome\":\"Abc\",\"defi\":true,\"api\":\"https://altrove.example\","
                + "\"urlTransazione\":\"https://x.example/tx/{hash}\"}]}";
        assertEquals("", Reti.Interpreta(json, "prova").perId().get("ABC").api());
    }

    @Test
    public void unFileNonValidoNonSiUsa() {
        assertNull(Reti.Interpreta("{\"reti\":[{\"id\":\"ABC\",\"nome\":\"Abc\",\"defi\":true,\"urlTransazione\":\"http://x/{hash}\"}]}", "prova"));
        assertNull(Reti.Interpreta("{\"reti\":[{\"id\":\"ABC\",\"nome\":\"Abc\",\"nodiStorico\":[\"http://nodo\"]}]}", "prova"));
        assertNull(Reti.Interpreta("{\"reti\":[{\"id\":\"ABC\",\"nome\":\"Abc\"},{\"id\":\"ABC\",\"nome\":\"Abc\"}]}", "prova"));
        assertNull(Reti.Interpreta("{\"reti\":[{\"id\":\"XLAYER\",\"nome\":\"X\",\"tokenNodo\":[{\"indirizzo\":\"0x12\",\"simbolo\":\"U\",\"decimali\":6}]}]}", "prova"));
        assertNull(Reti.Interpreta("{\"reti\":[]}", "prova"));
    }

    @Test
    public void iTokenDellaCartaOkxVengonoDalFile() {
        Map<String, Trans_XLayer.Token> m = Trans_XLayer.Monete();
        assertEquals("USDG", m.values().iterator().next().simbolo());
        Trans_XLayer.Token a = m.get("0x228765a3c18065c923f23a0ccb6c7cefb3ea2223");
        assertNotNull(a);
        assertTrue(a.aToken());
        assertEquals(6, a.decimali());
    }

    /**
     * Le reti aggiunte dopo BASE ed ETH stanno in {@code nodoPubblicoV2}: le versioni installate leggono solo
     * {@code nodoPubblico} e senza i lotti spezzati fallirebbero la prima lettura di una rete senza Multicall3 alla genesi.
     * Questa versione legge tutte e due, con la precedenza alla nuova, e uno sbagliato scarta il file come l'altro.
     */
    @Test
    public void ilNodoPubblicoNuovoLoLeggonoSoloLeVersioniConILottiSpezzati() throws Exception {
        String nodo = "{\"nodiStato\":[\"https://%s.example\"],\"nodiLog\":[],\"nodiTracce\":[],\"tokenNoti\":[],"
                + "\"tokenAvvolti\":[\"0x4200000000000000000000000000000000000006\"]}";
        String base = "{\"reti\":[{\"id\":\"ABC\",\"nome\":\"Abc\",\"defi\":true,\"urlTransazione\":\"https://x.example/tx/{hash}\"%s}]}";
        Reti.Dati solo = Reti.Interpreta(String.format(base, ",\"nodoPubblicoV2\":" + String.format(nodo, "nuovo")), "prova");
        assertEquals(List.of("https://nuovo.example"), solo.perId().get("ABC").nodoPubblico().nodiStato());
        Reti.Dati entrambi = Reti.Interpreta(String.format(base, ",\"nodoPubblico\":" + String.format(nodo, "vecchio")
                + ",\"nodoPubblicoV2\":" + String.format(nodo, "nuovo")), "prova");
        assertEquals(List.of("https://nuovo.example"), entrambi.perId().get("ABC").nodoPubblico().nodiStato());
        assertNull(Reti.Interpreta(String.format(base, ",\"nodoPubblicoV2\":" + String.format(nodo, "nuovo").replace("https", "http")), "prova"));
        assertNull(Reti.Interpreta(String.format(base, ",\"nodoPubblicoV2\":{\"nodiStato\":[]}"), "prova"));
        //Chiavi facoltative: senza, nessun nodo di sistema e partenza dalla genesi
        assertEquals(List.of(), solo.perId().get("ABC").nodoPubblico().nodiSistema());
        assertEquals(0, solo.perId().get("ABC").nodoPubblico().bloccoIniziale());
        String conExtra = String.format(nodo, "nuovo").replace("}", ",\"nodiSistema\":[\"https://sistema.example\"],\"bloccoIniziale\":7}");
        Reti.Dati extra = Reti.Interpreta(String.format(base, ",\"nodoPubblicoV2\":" + conExtra), "prova");
        assertEquals(List.of("https://sistema.example"), extra.perId().get("ABC").nodoPubblico().nodiSistema());
        assertEquals(7, extra.perId().get("ABC").nodoPubblico().bloccoIniziale());
        assertNull(Reti.Interpreta(String.format(base, ",\"nodoPubblicoV2\":" + conExtra.replace(":7}", ":-1}")), "prova"),
                "un blocco iniziale negativo rifiuta il file");
        assertNull(Reti.Interpreta(String.format(base, ",\"nodoPubblicoV2\":" + conExtra.replace("https://sistema", "http://sistema")), "prova"));
        assertEquals(List.of(), solo.perId().get("ABC").nodoPubblico().contrattiIgnorati());
        String conIgnorati = String.format(nodo, "nuovo").replace("}", ",\"contrattiIgnorati\":[\"0x6B9E773128F453F5C2C60935EE2DE2CBC5390A24\"]}");
        assertEquals(List.of("0x6b9e773128f453f5c2c60935ee2de2cbc5390a24"),
                Reti.Interpreta(String.format(base, ",\"nodoPubblicoV2\":" + conIgnorati), "prova").perId().get("ABC").nodoPubblico().contrattiIgnorati());
        assertNull(Reti.Interpreta(String.format(base, ",\"nodoPubblicoV2\":" + conIgnorati.replace("0x6B9E", "0xZZ9E")), "prova"));
        //Simboli degli explorer per i contratti col simbolo di un altro token (USDC.e del ponte): indirizzo in minuscolo
        assertEquals(java.util.Map.of(), solo.perId().get("ABC").nodoPubblico().simboli());
        String conSimboli = String.format(nodo, "nuovo").replace("}", ",\"simboli\":{\"0xFF970A61A04B1CA14834A43F5DE4533EBDDB5CC8\":\"USDC.e\"}}");
        assertEquals(java.util.Map.of("0xff970a61a04b1ca14834a43f5de4533ebddb5cc8", "USDC.e"),
                Reti.Interpreta(String.format(base, ",\"nodoPubblicoV2\":" + conSimboli), "prova").perId().get("ABC").nodoPubblico().simboli());
        assertNull(Reti.Interpreta(String.format(base, ",\"nodoPubblicoV2\":" + conSimboli.replace("\"USDC.e\"", "\" \"")), "prova"),
                "un simbolo vuoto rifiuta il file");
        assertNull(Reti.Interpreta(String.format(base, ",\"nodoPubblicoV2\":" + conSimboli.replace("\"USDC.e\"", "7")), "prova"));
        //zkStack: solo vero o falso
        assertFalse(solo.perId().get("ABC").nodoPubblico().zkStack());
        String conZk = String.format(nodo, "nuovo").replace("}", ",\"zkStack\":true}");
        assertTrue(Reti.Interpreta(String.format(base, ",\"nodoPubblicoV2\":" + conZk), "prova").perId().get("ABC").nodoPubblico().zkStack());
        assertNull(Reti.Interpreta(String.format(base, ",\"nodoPubblicoV2\":" + conZk.replace("true", "\"si\"")), "prova"));
        //BASE ed ETH restano nella chiave vecchia: le versioni installate le importano da li'. Sono anche le sole reti dove un
        //wallet letto oggi da un explorer puo' avere in archivio movimenti dei nodi (storia incompleta per TokenTruffa)
        assertEquals(java.util.Set.of("BASE", "ETH"), NodoPubblicoDefi.RETI_DAI_NODI_PRIMA_DELLA_1067);
        org.json.JSONArray reti = new org.json.JSONObject(java.nio.file.Files.readString(java.nio.file.Path.of("config/varie/Reti.json"),
                java.nio.charset.StandardCharsets.UTF_8)).getJSONArray("reti");
        for (int i = 0; i < reti.length(); i++) {
            org.json.JSONObject r = reti.getJSONObject(i);
            if (r.getString("id").equals("BASE") || r.getString("id").equals("ETH")) {
                assertTrue(r.has("nodoPubblico") && !r.has(Reti.CHIAVE_NODO_PUBBLICO_V2), r.getString("id"));
            } else {
                assertFalse(r.has("nodoPubblico"), r.getString("id") + " deve usare " + Reti.CHIAVE_NODO_PUBBLICO_V2);
            }
        }
    }

    @Test
    public void ilNodoPubblicoDiBaseVieneDalFile() {
        NodoPubblicoDefi.Configurazione c = NodoPubblicoDefi.ConfigurazioneRete("base");
        assertNotNull(c);
        assertEquals("https://mainnet.base.org", c.nodiStato().get(0));
        assertEquals(List.of("0x4200000000000000000000000000000000000006"), c.tokenAvvolti());
        assertTrue(c.tokenNoti().contains("0x833589fcd6edb6e08f4c7c32d4f71b54bda02913")); //USDC
        assertFalse(NodoPubblicoDefi.ReteSupportata("WORLD"));
        //Mantle: il contratto MNT 0xdead...0000 riporta in balanceOf il saldo nativo, scoperto come token lo raddoppierebbe
        assertTrue(NodoPubblicoDefi.ConfigurazioneRete("MANTLE").contrattiIgnorati().contains("0xdeaddeaddeaddeaddeaddeaddeaddeaddead0000"));
        //Abstract e' ZK Stack: conti con codice ammessi, il contratto dell'ETH non e' un token
        assertTrue(NodoPubblicoDefi.ConfigurazioneRete("ABSTRACT").zkStack());
        assertTrue(NodoPubblicoDefi.ConfigurazioneRete("ABSTRACT").contrattiIgnorati().contains(NodoPubblicoDefi.Scansione.ETH_ZK));
        assertFalse(NodoPubblicoDefi.ConfigurazioneRete("BASE").zkStack());
        assertTrue(NodoPubblicoDefi.ReteSupportata("POL"));
        assertEquals("USDC.e", NodoPubblicoDefi.ConfigurazioneRete("POL").simboli().get("0x2791bca1f2de4661ed88a30c99a7a9449aa84174"));
        //Arbitrum: i nodi gratuiti hanno lo stato solo da Nitro (verificato l'11/12/2026 col nonce subito dopo la genesi di Nitro)
        assertTrue(NodoPubblicoDefi.ReteSupportata("ARB"));
        assertEquals(22_207_817L, NodoPubblicoDefi.ConfigurazioneRete("ARB").bloccoIniziale());
        //OP: da Bedrock (prima la rete aveva un altro formato e lo stato solo sul nodo ufficiale)
        assertEquals(105_235_063L, NodoPubblicoDefi.ConfigurazioneRete("OP").bloccoIniziale());
        //L'USDC del ponte ha sulla catena il simbolo di quello nativo: i nodi lo chiamano come gli explorer
        assertEquals("USDC.e", NodoPubblicoDefi.ConfigurazioneRete("ARB").simboli().get("0xff970a61a04b1ca14834a43f5de4533ebddb5cc8"));
        assertEquals("USDC.e", NodoPubblicoDefi.ConfigurazioneRete("OP").simboli().get("0x7f5c764cbc14f9669b88837ca1490cca17c31607"));
        //Monad ha lo stato storico sui nodi pubblici (verificato il 10/12/2026 a 30M, 50M e 77,8M confrontando il nonce)
        assertFalse(GiacenzeBlockchain.SenzaStorico("monad"));
        assertTrue(Reti.Get("MONAD").nodiStorico().contains("https://rpc.monad.xyz"));
    }

    @Test
    public void ilNodoPubblicoDiEthereumVieneDalFile() {
        NodoPubblicoDefi.Configurazione c = NodoPubblicoDefi.ConfigurazioneRete("eth");
        assertNotNull(c);
        assertTrue(NodoPubblicoDefi.ReteSupportata("ETH"));
        assertEquals(List.of("0xc02aaa39b223fe8d0a0e5c4f27ead9083c756cc2"), c.tokenAvvolti());
        assertTrue(c.tokenNoti().contains("0xa0b86991c6218b36c1d19d4a2e9eb0ce3606eb48")); //USDC
        assertTrue(c.tokenNoti().contains("0x2260fac5e5542a773aa44fbcfedf7c193bc2c599")); //WBTC
        assertEquals(c.tokenNoti().size(), new java.util.HashSet<>(c.tokenNoti()).size(), "token doppi");
        //Le tracce di un blocco intero (cashback, rimborsi mandati da un contratto) le da' solo un nodo: deve esserci
        assertFalse(c.nodiTracce().isEmpty());
    }

    @Test
    public void gliIndirizziDeiServiziSonoSoloHttpsSenzaParametri() {
        assertEquals("https://coins.llama.fi", IndirizziServizi.Url(IndirizziServizi.DEFILLAMA));
        assertEquals("https://mempool.space/api", IndirizziServizi.Url(IndirizziServizi.MEMPOOL));
        assertEquals("https://www.okx.com", IndirizziServizi.Url(IndirizziServizi.OKX_PUBBLICO));
        for (String k : List.of(IndirizziServizi.BANCA_ITALIA, IndirizziServizi.COINBASE, IndirizziServizi.COINMARKETCAP_DATI,
                IndirizziServizi.GOPLUS, IndirizziServizi.BINANCE_PUBBLICO, IndirizziServizi.CRONOS_EXPLORER)) {
            assertTrue(IndirizziServizi.Url(k).startsWith("https://"), k);
        }
        assertNull(IndirizziServizi.Interpreta("{\"indirizzi\":{\"defillama\":\"http://coins.llama.fi\"}}", "prova"));
        assertNull(IndirizziServizi.Interpreta("{\"indirizzi\":{\"defillama\":\"https://coins.llama.fi/\"}}", "prova"));
        assertNull(IndirizziServizi.Interpreta("{\"indirizzi\":{\"defillama\":\"https://coins.llama.fi?k=1\"}}", "prova"));
        assertNull(IndirizziServizi.Interpreta("{\"indirizzi\":{\"defillama\":\"https://u:p@coins.llama.fi\"}}", "prova"));
    }
}
