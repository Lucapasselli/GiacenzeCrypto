package com.giacenzecrypto.giacenze_crypto;

import com.google.gson.JsonArray;
import com.google.gson.JsonPrimitive;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Il giro dei nodi pubblici ({@link GiroNodi}): un nodo che limita le richieste non fa aspettare se ce n'è un altro, e un revert vale come
 * risposta. Fino al 30/12/2026 ogni lettura su Arbitrum aspettava 36 secondi il primo nodo, che rispondeva sempre 429.
 */
class GiroNodiTest {

    private static final String A = "https://a.invalid", B = "https://b.invalid";

    /** Nodi finti: che cosa risponde ognuno, e il registro di chi è stato chiesto e con quanti tentativi. */
    private final Map<String, OKX_WalletCarta.Rpc> nodi = new HashMap<>();
    private final List<String> chiesti = new ArrayList<>();
    private final AtomicLong adesso = new AtomicLong(1_000_000L);
    private final GiroNodi giro = new GiroNodi((url, tentativi) -> (metodo, parametri) -> {
        chiesti.add((url.equals(A) ? "A" : "B") + tentativi);
        return nodi.get(url).chiama(metodo, parametri);
    }, adesso::get);

    private String Leggi(String... urls) throws Exception {
        chiesti.clear();
        return giro.Esegui(List.of(urls), n -> n.chiama("eth_call", new JsonArray()).getAsString());
    }

    private static OKX_WalletCarta.Rpc Risponde(String testo) {
        return (m, p) -> new JsonPrimitive(testo);
    }

    private static OKX_WalletCarta.Rpc Limita() {
        return (m, p) -> {
            throw new OKX_WalletCarta.LimiteRichieste("HTTP 429 limite");
        };
    }

    private static OKX_WalletCarta.Rpc Errore(String messaggio) {
        return (m, p) -> {
            throw new Exception(messaggio);
        };
    }

    @Test
    void unNodoCheLimitaSiLasciaDaParteSenzaAspettare() throws Exception {
        nodi.put(A, Limita());
        nodi.put(B, Risponde("0x1"));
        assertEquals("0x1", Leggi(A, B));
        assertEquals(List.of("A1", "B1"), chiesti, "un tentativo solo, senza attese");
        assertEquals("0x1", Leggi(A, B));
        assertEquals(List.of("B1"), chiesti, "la lettura dopo non lo chiede più");
    }

    @Test
    void finitaLaPausaIlNodoTornaAlSuoPosto() throws Exception {
        nodi.put(A, Limita());
        nodi.put(B, Risponde("0xb"));
        Leggi(A, B);
        nodi.put(A, Risponde("0xa"));
        adesso.addAndGet(GiroNodi.PAUSA_MS - 1);
        assertEquals("0xb", Leggi(A, B));
        adesso.addAndGet(1);
        assertEquals("0xa", Leggi(A, B));
        assertEquals(List.of("A1"), chiesti);
    }

    @Test
    void seGliAltriNonRispondonoSiAspettaIlNodoCheLimita() throws Exception {
        AtomicInteger volte = new AtomicInteger();
        nodi.put(A, (m, p) -> {
            if (volte.incrementAndGet() == 1) throw new OKX_WalletCarta.LimiteRichieste("HTTP 429");
            return new JsonPrimitive("0xa");
        });
        nodi.put(B, Errore("missing trie node"));
        assertEquals("0xa", Leggi(A, B));
        assertEquals(List.of("A1", "B1", "A" + OKX_WalletCarta.TENTATIVI_LIMITE), chiesti);
        assertEquals("0xa", Leggi(A, B));
        assertEquals(List.of("A1"), chiesti, "ha risposto, quindi torna al suo posto");
    }

    @Test
    void unaReteConUnNodoSoloAspettaComePrima() throws Exception {
        AtomicInteger volte = new AtomicInteger();
        nodi.put(A, (m, p) -> {
            if (volte.incrementAndGet() == 1) throw new OKX_WalletCarta.LimiteRichieste("HTTP 429");
            return new JsonPrimitive("0xa");
        });
        assertEquals("0xa", Leggi(A));
        assertEquals(List.of("A1", "A" + OKX_WalletCarta.TENTATIVI_LIMITE), chiesti);
    }

    @Test
    void unNodoCheLimitaAncheDopoLeAtteseNonSiRichiedeSubito() {
        nodi.put(A, Limita());
        assertThrows(OKX_WalletCarta.LimiteRichieste.class, () -> Leggi(A));
        //la lettura dopo fallisce subito: è un errore di lettura, non «nessun dato»
        assertThrows(IOException.class, () -> Leggi(A));
        assertEquals(List.of(), chiesti);
        adesso.addAndGet(GiroNodi.PAUSA_MS);
        nodi.put(A, Risponde("0xa"));
        assertDoesNotThrow(() -> assertEquals("0xa", Leggi(A)));
    }

    @Test
    void unRevertELaRispostaENonSiChiedeAdAltri() {
        nodi.put(A, Errore("{\"code\":3,\"message\":\"execution reverted\"}"));
        nodi.put(B, Risponde("0x1"));
        Exception ex = assertThrows(Exception.class, () -> Leggi(A, B));
        assertTrue(GiroNodi.Revert(ex));
        assertEquals(List.of("A1"), chiesti);
    }

    @Test
    void unAltroErrorePassaAlNodoSuccessivoSenzaLasciarloDaParte() throws Exception {
        nodi.put(A, Errore("missing trie node"));
        nodi.put(B, Risponde("0x1"));
        assertEquals("0x1", Leggi(A, B));
        assertEquals("0x1", Leggi(A, B));
        assertEquals(List.of("A1", "B1"), chiesti);
        assertFalse(GiroNodi.Revert(new IOException("connection reverted")), "un errore di rete non è la risposta del contratto");
    }

    @Test
    void unInterruzioneFermaIlGiro() {
        nodi.put(A, (m, p) -> {
            throw new InterruptedException();
        });
        nodi.put(B, Risponde("0x1"));
        assertThrows(InterruptedException.class, () -> Leggi(A, B));
        assertEquals(List.of("A1"), chiesti);
    }

    @Test
    void senzaNodiEUnErrore() {
        assertThrows(IOException.class, () -> Leggi());
    }

    /** Il nodo vero ({@link OKX_WalletCarta#RpcNodo(String, int)}) contro un server locale che risponde sempre 429. */
    @Test
    void rpcNodo_unTentativoNonAspetta() throws Exception {
        AtomicInteger richieste = new AtomicInteger();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", x -> {
            richieste.incrementAndGet();
            byte[] r = "{\"error\":{\"message\":\"Public access is temporarily limited\"}}".getBytes(StandardCharsets.UTF_8);
            x.sendResponseHeaders(429, r.length);
            x.getResponseBody().write(r);
            x.close();
        });
        server.start();
        try {
            String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/";
            long t = System.nanoTime();
            assertThrows(OKX_WalletCarta.LimiteRichieste.class, () -> OKX_WalletCarta.RpcNodo(url, 1).chiama("eth_call", new JsonArray()));
            assertTrue(System.nanoTime() - t < 950_000_000L, "non deve aspettare dopo l'ultimo tentativo");
            assertEquals(1, richieste.get());
            assertThrows(OKX_WalletCarta.LimiteRichieste.class, () -> OKX_WalletCarta.RpcNodo(url, 2).chiama("eth_call", new JsonArray()));
            assertEquals(3, richieste.get());
        } finally {
            server.stop(0);
        }
    }
}
