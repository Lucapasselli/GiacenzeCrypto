package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.giacenzecrypto.giacenze_crypto.VerificaChiaviReti.Servizio;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Il confronto della moneta di rete col saldo sulla blockchain ({@link RettificaMonetaRete}, B75). Dati e chiavi inventati, senza rete. */
class RettificaMonetaReteTest {

    static final String W = "0x1111111111111111111111111111111111111111", K = "chiave-inventata";
    @TempDir
    static Path tempDir;

    @BeforeAll
    static void apre() {
        VarStatiche.setWorkingDirectory(tempDir + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
        VarCondivise.CompilaMappaChain();
        VarCondivise.CompilaMappaRetiSupportate();
    }

    @AfterAll
    static void chiude() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @BeforeEach
    void vuota() {
        for (Servizio s : Servizio.values()) DatabaseH2.Opzioni_Scrivi(s.opzione, "");
        DatabaseH2.ProviderDefi_CancellaTutti();
        DatabaseH2.Opzioni_Scrivi(Importazioni.OPZIONE_PROVIDER_SCELTI, "");
    }

    private static String url(String rete, String chiave) {
        return Importazioni.DeFi_UrlSaldoL1(Importazioni.DeFi_ProviderBlockscoutUrl(rete), W, chiave);
    }

    @Test
    void conLaChiaveBlockscoutIParametriSiAggiungono() {
        DatabaseH2.Opzioni_Scrivi(Servizio.BLOCKSCOUT.opzione, K);
        assertEquals("https://api.blockscout.com/v2/api?chain_id=10&module=account&action=balance&address=" + W + "&apikey=" + K, url("OP", K));
        for (String r : List.of("OP", "GNOSIS", "INK", "ROBINHOOD")) assertEquals(1, url(r, K).chars().filter(c -> c == '?').count(), r);
    }

    @Test
    void senzaChiaveEConEtherscanRestaComePrima() {
        assertEquals("https://optimism.blockscout.com/api?module=account&action=balance&address=" + W, url("OP", ""));
        assertEquals("https://optimism.blockscout.com/api?module=account&action=balance&address=" + W, url("OP", null));
        String etherscan = Principale.Mappa_ChainExplorer.get("ETH")[0];
        assertTrue(etherscan.contains("?chainid=1"), etherscan);
        assertEquals(etherscan + "&module=account&action=balance&address=" + W + "&apikey=" + K, Importazioni.DeFi_UrlSaldoL1(etherscan, W, K));
    }

    @Test
    void laDomandaDiceSoloLeRetiCheSiControllanoDavvero() {
        DatabaseH2.Opzioni_Scrivi(Servizio.ETHERSCAN.opzione, K);
        DatabaseH2.Opzioni_Scrivi(Servizio.BLOCKSCOUT.opzione, K);
        List<String[]> tutti = List.of(new String[] {W, "SOL"}, new String[] {W, "OP"}, new String[] {W, "BASE"}, new String[] {"0x2222", "OP"}, new String[] {W, "ETH"}, new String[] {W, "BSC"}, new String[] {W, "BTC"});
        List<String[]> si = RettificaMonetaRete.DaControllare(tutti);
        assertEquals(List.of("OP", "OP", "ETH"), si.stream().map(w -> w[1]).toList());
        String d = RettificaMonetaRete.Domanda(si);
        assertTrue(d.contains("Reti da controllare: " + Principale_RetiVista.NomeRete("ETH") + ", " + Principale_RetiVista.NomeRete("OP") + "."), d);
        assertFalse(d.contains(Principale_RetiVista.NomeRete("BASE") + ",") || d.contains("Solana"), d);
        assertTrue(RettificaMonetaRete.DaControllare(List.of(new String[] {W, "SOL"}, new String[] {W, "BASE"})).isEmpty());
    }

    @Test
    void lEtherLettoDaiNodiPubbliciNonSiControlla() {
        assertFalse(Importazioni.DeFi_GiacenzeL1_SiControlla("ETH"), "senza chiave Etherscan legge dai nodi, saldo gia' esatto");
        DatabaseH2.Opzioni_Scrivi(Servizio.ETHERSCAN.opzione, K);
        assertTrue(Importazioni.DeFi_GiacenzeL1_SiControlla("ETH"));
    }

    /** Un Blockscout finto con l'indirizzo che ha già i suoi parametri, come la PRO API. */
    private static String conServer(String risposta, java.util.function.Supplier<String> prova, List<String> richieste) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v2/api", h -> {
            richieste.add(h.getRequestURI().getRawQuery());
            byte[] b = risposta.getBytes(StandardCharsets.UTF_8);
            h.sendResponseHeaders(200, b.length);
            h.getResponseBody().write(b);
            h.close();
        });
        server.start();
        try {
            Importazioni.DeFi_ScegliProvider("OP", "BLOCKSCOUT", "http://127.0.0.1:" + server.getAddress().getPort() + "/v2/api?chain_id=10");
            return prova.get();
        } finally {
            server.stop(0);
        }
    }

    @Test
    void ilSaldoSiLeggeDaUnIndirizzoCheHaGiaIParametri() throws Exception {
        List<String> richieste = new ArrayList<>();
        assertEquals("0.5", conServer("{\"message\":\"OK\",\"result\":\"500000000000000000\",\"status\":\"1\"}", () -> Importazioni.DeFi_GiacenzeL1_Rimanze(W, "OP"), richieste));
        assertEquals(List.of("chain_id=10&module=account&action=balance&address=" + W), richieste);
    }

    @Test
    void unRifiutoSenzaRisultatoNonFermaLImportazione() throws Exception {
        for (String r : List.of("{\"message\":\"NOTOK\",\"result\":null,\"status\":\"0\"}", "{\"message\":\"NOTOK\"}", "{\"result\":\"Invalid API Key\"}", "non un json"))
            assertNull(conServer(r, () -> Importazioni.DeFi_GiacenzeL1_Rimanze(W, "OP"), new ArrayList<>()), r);
    }

    @Test
    void unSaldoNonLettoSiDiceSenzaIndirizzi() {
        assertEquals("", RettificaMonetaRete.Avviso(List.of()));
        String a = RettificaMonetaRete.Avviso(List.of(new String[] {W, "OP"}, new String[] {"0x2222", "OP"}, new String[] {W, "GNOSIS"}));
        assertTrue(a.contains("<br>" + Principale_RetiVista.NomeRete("OP") + ", 2 wallet"), a);
        assertTrue(a.contains("<br>" + Principale_RetiVista.NomeRete("GNOSIS") + ", 1 wallet"), a);
        assertFalse(a.contains("0x"), a);
        assertFalse((a + RettificaMonetaRete.Domanda(List.<String[]>of(new String[] {W, "OP"}))).contains(";"));
    }
}
