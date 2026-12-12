package com.giacenzecrypto.giacenze_crypto;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.sun.net.httpserver.HttpServer;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link NodoPubblicoDefi.NodiPubblici}: i lotti rifiutati per dimensione si dividono sullo stesso nodo (misure del
 * 10/12/2026: drpc rifiuta oltre 3 chiamate con HTTP 400 "Batch of more than 3", i gateway Tenderly rispondono 429 da 8),
 * un tratto di log troppo lungo resta {@code TroppoGrande}, i nodi mancanti falliscono subito e la chiave di NodeReal non
 * esce nei messaggi. Server su loopback: nessuna rete.
 */
class NodiPubbliciLottiTest {

    private static HttpServer server;
    private static String base;
    /** Dimensione di ogni richiesta ricevuta (1 per una chiamata singola), per nodo finto. */
    private static final List<String> richieste = Collections.synchronizedList(new ArrayList<>());
    private static volatile int capricci = 0;
    private static volatile int verifiche403 = 0;

    @BeforeAll
    static void avvia() throws Exception {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/drpc", s -> Rispondi(s, "drpc", 3, 400,
                "[{\"id\":0,\"jsonrpc\":\"2.0\",\"error\":{\"message\":\"Batch of more than 3 requests are not allowed on free tier\",\"code\":29}}]"));
        server.createContext("/tenderly", s -> Rispondi(s, "tenderly", 7, 429,
                "{\"id\":0,\"jsonrpc\":\"2.0\",\"error\":{\"code\":-32005,\"message\":\"rate limit exceeded\"}}"));
        server.createContext("/senzametodo", s -> {
            richieste.add("senzametodo:1");
            s.getRequestBody().readAllBytes();
            byte[] b = "{\"jsonrpc\":\"2.0\",\"id\":0,\"error\":{\"code\":-32601,\"message\":\"the method eth_getBlockReceipts does not exist/is not available\"}}"
                    .getBytes(StandardCharsets.UTF_8);
            s.sendResponseHeaders(200, b.length);
            try (OutputStream o = s.getResponseBody()) {
                o.write(b);
            }
        });
        server.createContext("/verifica403", s -> {
            //403 con una pagina HTML alla prima richiesta (verifica Cloudflare, nodies sotto carico), poi risponde
            if (verifiche403++ == 0) {
                richieste.add("verifica403:1");
                s.getRequestBody().readAllBytes();
                byte[] b = "<html><body><h1>403 Forbidden</h1>Request forbidden by administrative rules.</body></html>".getBytes(StandardCharsets.UTF_8);
                s.sendResponseHeaders(403, b.length);
                try (OutputStream o = s.getResponseBody()) {
                    o.write(b);
                }
            } else {
                Rispondi(s, "verifica403", 100, 200, "");
            }
        });
        server.createContext("/sempre429", s -> {
            richieste.add("sempre429:1");
            s.getRequestBody().readAllBytes();
            byte[] b = "{\"id\":0,\"jsonrpc\":\"2.0\",\"error\":{\"code\":-32005,\"message\":\"rate limit exceeded\"}}".getBytes(StandardCharsets.UTF_8);
            s.sendResponseHeaders(429, b.length);
            try (OutputStream o = s.getResponseBody()) {
                o.write(b);
            }
        });
        server.createContext("/capriccio", s -> {
            //429 alla prima richiesta, poi accetta tutto: un limite di frequenza vero, non di dimensione
            if (capricci++ == 0) {
                JsonElement in = JsonParser.parseString(new String(s.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                richieste.add("capriccio:" + (in.isJsonArray() ? in.getAsJsonArray().size() : 1));
                byte[] b = "{\"error\":{\"code\":-32005,\"message\":\"rate limit exceeded\"}}".getBytes(StandardCharsets.UTF_8);
                s.sendResponseHeaders(429, b.length);
                try (OutputStream o = s.getResponseBody()) {
                    o.write(b);
                }
            } else {
                Rispondi(s, "capriccio", 100, 200, "");
            }
        });
        server.createContext("/intervallo", s -> {
            richieste.add("intervallo:1");
            byte[] b = "{\"jsonrpc\":\"2.0\",\"id\":1,\"error\":{\"code\":-32000,\"message\":\"block range too large\"}}"
                    .getBytes(StandardCharsets.UTF_8);
            s.sendResponseHeaders(400, b.length);
            try (OutputStream o = s.getResponseBody()) {
                o.write(b);
            }
        });
        server.start();
        base = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterAll
    static void ferma() {
        server.stop(0);
    }

    @BeforeEach
    void azzera() {
        richieste.clear();
    }

    /** Un nodo che accetta lotti fino a {@code massimo} chiamate; oltre risponde {@code codice} con {@code corpoRifiuto}. */
    private static void Rispondi(com.sun.net.httpserver.HttpExchange s, String nome, int massimo, int codice, String corpoRifiuto)
            throws java.io.IOException {
        JsonElement in = JsonParser.parseString(new String(s.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
        int n = in.isJsonArray() ? in.getAsJsonArray().size() : 1;
        richieste.add(nome + ":" + n);
        String risposta;
        int stato = 200;
        if (n > massimo) {
            risposta = corpoRifiuto;
            stato = codice;
        } else if (in.isJsonArray()) {
            JsonArray out = new JsonArray();
            for (JsonElement e : in.getAsJsonArray()) out.add(Risultato(e.getAsJsonObject()));
            risposta = out.toString();
        } else {
            risposta = Risultato(in.getAsJsonObject()).toString();
        }
        byte[] b = risposta.getBytes(StandardCharsets.UTF_8);
        s.sendResponseHeaders(stato, b.length);
        try (OutputStream o = s.getResponseBody()) {
            o.write(b);
        }
    }

    /** Il risultato ripete il primo parametro: cosi' si vede se l'ordine delle risposte e' quello delle chiamate. */
    private static JsonObject Risultato(JsonObject richiesta) {
        JsonObject r = new JsonObject();
        r.addProperty("jsonrpc", "2.0");
        r.add("id", richiesta.get("id"));
        r.addProperty("result", richiesta.getAsJsonArray("params").get(0).getAsString());
        return r;
    }

    private static NodoPubblicoDefi.NodiPubblici Nodi(String percorso, List<String> tracce) {
        List<String> u = List.of(base + percorso);
        return new NodoPubblicoDefi.NodiPubblici(new NodoPubblicoDefi.Configurazione("FINTA", u, u, tracce, List.of(), List.of()));
    }

    /** Piu' nodi di stato, nell'ordine dato. */
    private static NodoPubblicoDefi.NodiPubblici NodiStato(String... percorsi) {
        List<String> u = new ArrayList<>();
        for (String p : percorsi) u.add(base + p);
        return new NodoPubblicoDefi.NodiPubblici(new NodoPubblicoDefi.Configurazione("FINTA", u, u, List.of(), List.of(), List.of()));
    }

    /**
     * Un metodo e' assente solo se lo dicono tutti i nodi dello stesso giro. Su ARB e OP due nodi di stato su tre non hanno le
     * ricevute del blocco: se il terzo limita (429), decidere dall'ultimo errore faceva saltare le ricevute, e la moneta interna
     * del blocco andava persa per sempre (la prossima importazione riparte dopo).
     */
    @Test
    void unMetodoEAssenteSoloSeLoDiconoTuttiINodi() throws Exception {
        long pausa = NodoPubblicoDefi.NodiPubblici.PausaGiroMs;
        NodoPubblicoDefi.NodiPubblici.PausaGiroMs = 0;
        try {
            JsonArray p = new JsonArray();
            p.add("0x10");
            Exception e = assertThrows(Exception.class,
                    () -> NodiStato("/sempre429", "/senzametodo").chiama(NodoPubblicoDefi.Uso.STATO, "eth_getBlockReceipts", p));
            assertFalse(e instanceof NodoPubblicoDefi.NodiPubblici.MetodoAssente, "un nodo che limita non dice niente sul metodo: " + e);
            assertEquals(NodoPubblicoDefi.NodiPubblici.GIRI * 2, richieste.size(), "si riprova per tutti i giri: " + richieste);
            richieste.clear();
            assertThrows(NodoPubblicoDefi.NodiPubblici.MetodoAssente.class,
                    () -> NodiStato("/senzametodo", "/senzametodo").chiama(NodoPubblicoDefi.Uso.STATO, "eth_getBlockReceipts", p));
            assertEquals(2, richieste.size(), "tutti i nodi senza il metodo: un giro solo, nessuna attesa: " + richieste);
            //Un 403 nudo (pagina HTML) non dice che il metodo manca: si riprova al giro dopo, e il nodo risponde
            richieste.clear();
            verifiche403 = 0;
            JsonElement r = NodiStato("/verifica403").chiama(NodoPubblicoDefi.Uso.STATO, "eth_getBlockReceipts", p);
            assertEquals("0x10", r.getAsString());
            assertEquals(List.of("verifica403:1", "verifica403:1"), richieste);
        } finally {
            NodoPubblicoDefi.NodiPubblici.PausaGiroMs = pausa;
        }
    }

    /**
     * Un 429 del primo nodo manda alla riserva solo per un po': poi si riprova il primo. Su Polygon drpc, la riserva, rispondeva
     * una volta ogni 5 secondi, e dopo un solo 429 di Tenderly la scansione restava su drpc fino alla fine (11/12/2026).
     */
    @Test
    void dopoUnPoSullaRiservaSiTornaAlPrimoNodo() throws Exception {
        long ritorno = NodoPubblicoDefi.NodiPubblici.RitornoAlPrimoMs;
        try {
            capricci = 0;
            NodoPubblicoDefi.NodiPubblici n = NodiStato("/capriccio", "/tenderly");
            JsonArray p = new JsonArray();
            p.add("v0");
            n.chiama(NodoPubblicoDefi.Uso.STATO, "eth_blockNumber", p);
            assertEquals(List.of("capriccio:1", "tenderly:1"), richieste, "il primo limita: la riserva");
            n.chiama(NodoPubblicoDefi.Uso.STATO, "eth_blockNumber", p);
            assertEquals("tenderly:1", richieste.get(2), "subito dopo si resta sulla riserva");
            NodoPubblicoDefi.NodiPubblici.RitornoAlPrimoMs = 0;
            n.chiama(NodoPubblicoDefi.Uso.STATO, "eth_blockNumber", p);
            assertEquals("capriccio:1", richieste.get(3), "passato il tempo si riprova il primo");
            n.chiama(NodoPubblicoDefi.Uso.STATO, "eth_blockNumber", p);
            assertEquals("capriccio:1", richieste.get(4), "e se risponde resta lui");
        } finally {
            NodoPubblicoDefi.NodiPubblici.RitornoAlPrimoMs = ritorno;
        }
    }

    private static List<String> Metodi(int n, String metodo) {
        return Collections.nCopies(n, metodo);
    }

    private static List<JsonArray> Parametri(int n) {
        List<JsonArray> l = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            JsonArray p = new JsonArray();
            p.add(new JsonPrimitive("v" + i));
            l.add(p);
        }
        return l;
    }

    private static void InOrdine(List<JsonElement> r, int n) {
        assertEquals(n, r.size());
        for (int i = 0; i < n; i++) assertEquals("v" + i, r.get(i).getAsString(), "risposta fuori ordine alla posizione " + i);
    }

    @Test
    void unLottoRifiutatoDaDrpcSiDivideSulloStessoNodoESiRicorda() throws Exception {
        NodoPubblicoDefi.NodiPubblici n = Nodi("/drpc", List.of());
        InOrdine(n.insieme(NodoPubblicoDefi.Uso.STATO, Metodi(7, "eth_getBalance"), Parametri(7)), 7);
        assertEquals(List.of("drpc:7", "drpc:3", "drpc:3", "drpc:1"), richieste);
        richieste.clear();
        //Il limite imparato vale per le richieste seguenti: niente tentativo da 7 che si sa gia' rifiutato
        InOrdine(n.insieme(NodoPubblicoDefi.Uso.STATO, Metodi(7, "eth_getBalance"), Parametri(7)), 7);
        assertEquals(List.of("drpc:3", "drpc:3", "drpc:1"), richieste);
    }

    @Test
    void ilQuattroCentoVentinoveDiTenderlySuUnLottoGrandeSiDivide() throws Exception {
        NodoPubblicoDefi.NodiPubblici n = Nodi("/tenderly", List.of());
        InOrdine(n.insieme(NodoPubblicoDefi.Uso.STATO, Metodi(12, "eth_getBalance"), Parametri(12)), 12);
        assertEquals(List.of("tenderly:12", "tenderly:6", "tenderly:6"), richieste);
    }

    /** Il batch da 5 dei log di un blocco rifiutato da drpc non e' un tratto troppo lungo: prima si divideva e falliva. */
    @Test
    void iLogDiUnBloccoRifiutatiPerIlLottoNonDiventanoUnTrattoTroppoLungo() throws Exception {
        NodoPubblicoDefi.NodiPubblici n = Nodi("/drpc", List.of());
        InOrdine(n.insieme(NodoPubblicoDefi.Uso.LOG, Metodi(5, "eth_getLogs"), Parametri(5)), 5);
    }

    /** Un tratto di log che il nodo rifiuta anche da solo resta {@code TroppoGrande}: chi chiama divide i blocchi. */
    @Test
    void unTrattoDiLogTroppoLungoRestaTroppoGrande() {
        NodoPubblicoDefi.NodiPubblici n = Nodi("/intervallo", List.of());
        assertThrows(NodoPubblicoDefi.TroppoGrande.class, () -> n.chiama(NodoPubblicoDefi.Uso.LOG, "eth_getLogs", Parametri(1).get(0)));
        assertEquals(List.of("intervallo:1"), richieste);
    }

    @Test
    void senzaNodiPerLeTracceSiFallisceSubito() {
        NodoPubblicoDefi.NodiPubblici n = Nodi("/drpc", List.of());
        long t0 = System.currentTimeMillis();
        Exception e = assertThrows(Exception.class,
                () -> n.chiama(NodoPubblicoDefi.Uso.TRACCE, "debug_traceBlockByNumber", Parametri(1).get(0)));
        assertTrue(System.currentTimeMillis() - t0 < 1000, "con nodiTracce vuoto non si fanno i giri di attesa");
        assertTrue(e.getMessage().contains("nessun nodo pubblico configurato"), e.getMessage());
        assertTrue(richieste.isEmpty());
    }

    /**
     * Un 429 su una lettura normale (2 chiamate) e' un limite di frequenza: si riprova intera, senza dividerla e senza
     * ricordare un lotto piu' piccolo, che raddoppierebbe le richieste a un nodo che sta gia' limitando.
     */
    @Test
    void unQuattroCentoVentinoveSuUnLottoPiccoloNonInsegnaNiente() throws Exception {
        capricci = 0;
        NodoPubblicoDefi.NodiPubblici n = Nodi("/capriccio", List.of());
        InOrdine(n.insieme(NodoPubblicoDefi.Uso.STATO, Metodi(2, "eth_getBalance"), Parametri(2)), 2);
        assertEquals(List.of("capriccio:2", "capriccio:2"), richieste);
        richieste.clear();
        InOrdine(n.insieme(NodoPubblicoDefi.Uso.STATO, Metodi(2, "eth_getBalance"), Parametri(2)), 2);
        assertEquals(List.of("capriccio:2"), richieste);
    }

    @Test
    void erroriDiReteERevertNonSiDividono() {
        Exception rete = new java.net.SocketTimeoutException("timeout");
        Exception reteCon429 = new java.io.IOException("HTTP 429 dentro un errore di rete");
        Exception revert = new NodoPubblicoDefi.NodiPubblici.ErroreDefinitivo("execution reverted");
        for (Exception e : List.of(rete, reteCon429, revert)) {
            assertFalse(NodoPubblicoDefi.NodiPubblici.DaDividere(e, 30, true), e.getMessage());
        }
        assertTrue(NodoPubblicoDefi.NodiPubblici.RifiutoEsplicito(new Exception("HTTP 413 {\"code\":-32014}")));
        assertTrue(NodoPubblicoDefi.NodiPubblici.RifiutoEsplicito(new Exception("{\"code\":-32600,\"message\":\"request exceeded maximum batch size\"}")));
        Exception mantle = new Exception("{\"code\":-32016,\"message\":\"rate limit exceeded\"}");
        assertFalse(NodoPubblicoDefi.NodiPubblici.RifiutoEsplicito(mantle));
        assertTrue(NodoPubblicoDefi.NodiPubblici.RifiutoAmbiguo(mantle));
        //Ambiguo: si divide solo un lotto grande e solo senza un altro nodo da provare
        assertFalse(NodoPubblicoDefi.NodiPubblici.DaDividere(mantle, 30, false));
        assertFalse(NodoPubblicoDefi.NodiPubblici.DaDividere(mantle, 6, true));
        assertTrue(NodoPubblicoDefi.NodiPubblici.DaDividere(mantle, 7, true));
        assertTrue(NodoPubblicoDefi.NodiPubblici.MetodoNonDisponibile("{\"code\":-32601,\"message\":\"rpc method is not whitelisted\"}"));
        assertTrue(NodoPubblicoDefi.NodiPubblici.MetodoNonDisponibile("HTTP 401 Only core evm requests are allowed."));
        assertFalse(NodoPubblicoDefi.NodiPubblici.MetodoNonDisponibile("HTTP 502 Bad Gateway"));
    }

    /** La chiave di NodeReal sta nel percorso dell'indirizzo: non deve uscire nei log, negli avvisi, nelle eccezioni. */
    @Test
    void laChiaveDiNodeRealNonEsceNeiMessaggi() {
        String chiave = "chiaveSegretaDiProva123";
        String url = NodeRealDefi.Endpoint("BSC", chiave);
        String msg = NodoPubblicoDefi.NodiPubblici.SenzaChiave("Nodo " + url + ": troppi tentativi");
        assertFalse(msg.contains(chiave), msg);
        assertTrue(msg.contains("nodereal.io/v1/***"), msg);
        assertEquals("", NodoPubblicoDefi.NodiPubblici.SenzaChiave(null));
    }

    /** BSC: NodeReal con la chiave in coda ai nodi storici (dopo Blast, finche' risponde), mai per le altre reti. */
    @Test
    void ilNodoConChiaveVaInCodaSoloSuBsc() {
        String conChiave = NodeRealDefi.Endpoint("BSC", "chiaveDiProva");
        List<String> bsc = GiacenzeBlockchain.Nodi("BSC", conChiave);
        assertEquals(conChiave, bsc.get(bsc.size() - 1));
        assertEquals(Reti.Get("BSC").nodiStorico(), bsc.subList(0, bsc.size() - 1));
        assertEquals(Reti.Get("BSC").nodiStorico(), GiacenzeBlockchain.Nodi("BSC", null));
        assertNull(GiacenzeBlockchain.NodoConChiave("ARB"));
        assertFalse(Reti.Get("BSC").nodiStorico().contains(conChiave), "la chiave non entra mai in Reti.json");
    }
}
