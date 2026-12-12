package com.giacenzecrypto.giacenze_crypto;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link NodoPubblicoDefi} su una catena finta: la bisezione deve trovare tutti e soli i blocchi in cui lo stato del
 * wallet cambia, e le righe che escono devono essere quelle che {@code DeFi_RitornaTransazioni} si aspetta da
 * Etherscan.
 */
class NodoPubblicoDefiTest {

    static final String W = "0x00000000000000000000000000000000000000aa";
    static final String X = "0x00000000000000000000000000000000000000bb";
    static final String ROUTER = "0x00000000000000000000000000000000000000cc";
    static final String USDC = "0x833589fcd6edb6e08f4c7c32d4f71b54bda02913";
    static final String WETH = "0x4200000000000000000000000000000000000006";
    static final String NUOVO = "0x00000000000000000000000000000000000000dd";
    static final String RIBASA = "0x00000000000000000000000000000000000000ee";
    static final String AIR = "0x00000000000000000000000000000000000000a1";
    static final String SIB = "0x00000000000000000000000000000000000000a2";
    static final BigInteger ETH = BigInteger.TEN.pow(18);

    static final NodoPubblicoDefi.Configurazione CONF = new NodoPubblicoDefi.Configurazione("BASE",
            List.of("x"), List.of("x"), List.of("x"), List.of(USDC, WETH), List.of(WETH));

    //=====================================================================================================
    //=== CATENA FINTA
    //=====================================================================================================

    /** Una transazione della catena finta, con i suoi effetti sul wallet. */
    static final class Tx {
        String hash, from, to;
        BigInteger value = BigInteger.ZERO, gas = BigInteger.valueOf(21000), prezzo = BigInteger.valueOf(1_000_000_000),
                l1 = BigInteger.ZERO, interno = BigInteger.ZERO;
        boolean ok = true;
        /** Copia di una transazione di sistema messa nel blocco da alcuni nodi di HyperEVM: gas a zero, saldo gia' contato */
        boolean copiaDiSistema = false;
        List<JsonObject> logs = new ArrayList<>();
    }

    static final class Catena implements NodoPubblicoDefi.Nodo {
        final long testa;
        final TreeMap<Long, List<Tx>> blocchi = new TreeMap<>();
        /** Saldi dei token del wallet per blocco: contratto -> (blocco da cui vale -> saldo). */
        final Map<String, TreeMap<Long, BigInteger>> saldi = new HashMap<>();
        /** Errore di {@code eth_getBlockReceipts} (la catena finta non ha le ricevute del blocco). */
        String erroreRicevute;
        /** Token il cui saldo cresce di 1 a ogni blocco a partire da un blocco, senza log. */
        final Map<String, Long> ribasanti = new HashMap<>();
        String codice = "0x";
        /** Primo blocco in cui esiste Multicall3 (su Ethereum il 14.353.601): prima la chiamata risponde 0x */
        long multicallDa = 0;
        /** Indirizzi che hanno codice (contratti); gli altri hanno {@link #codice} */
        final Set<String> contratti = new HashSet<>();
        boolean guasto = false;
        int chiamate = 0;
        /** Tratto massimo di blocchi che i "nodi" accettano per eth_getLogs, oltre risponde TroppoGrande */
        long maxTratto = Long.MAX_VALUE;
        /** Valore dello slot del beacon dei contratti in {@link #contratti} */
        String beacon = "0x" + "0".repeat(64);
        /** Blocchi in cui getEthBalance di Multicall3 risponde una volta col saldo sbagliato (un nodo sotto carico) */
        final Map<Long, BigInteger> multicallFalso = new HashMap<>();
        /** Blocchi in cui eth_getBalance risponde una volta col saldo sbagliato */
        final Map<Long, BigInteger> getBalanceFalso = new HashMap<>();
        /** Primo blocco di cui il "nodo" ha lo stato: prima risponde come drpc su Robinhood */
        long primoStato = 0;
        /** Transazioni di sistema per blocco (HyperEVM): fuori dalle transazioni del blocco e da eth_getLogs */
        final TreeMap<Long, List<JsonObject>> sistema = new TreeMap<>();
        /** Blocchi di Arbitrum: ognuno comincia con la transazione interna di ArbOS (tipo 0x6a) */
        boolean arbitrum = false;
        /** Se ogni blocco ha anche una transazione d'altri ({@code 0xaltra<blocco>}), che non deve entrare */
        boolean altra = true;

        /** Una transazione di sistema che porta moneta della rete ({@code valore}) o fa un transfer di token ({@code input}). */
        void sistema(long blocco, String hash, String da, String a, BigInteger valore, String input) {
            JsonObject t = new JsonObject();
            t.addProperty("hash", hash);
            t.addProperty("from", da);
            t.addProperty("to", a);
            t.addProperty("value", "0x" + valore.toString(16));
            t.addProperty("input", input);
            t.addProperty("gasPrice", "0x0");
            sistema.computeIfAbsent(blocco, k -> new ArrayList<>()).add(t);
        }

        Catena(long testa) {
            this.testa = testa;
        }

        Tx tx(long blocco, String hash, String from, String to) {
            Tx t = new Tx();
            t.hash = hash;
            t.from = from;
            t.to = to;
            blocchi.computeIfAbsent(blocco, k -> new ArrayList<>()).add(t);
            return t;
        }

        void saldo(String token, long blocco, BigInteger valore) {
            saldi.computeIfAbsent(token, k -> new TreeMap<>()).put(blocco, valore);
        }

        BigInteger nonce(long b) {
            long n = 0;
            for (Map.Entry<Long, List<Tx>> e : blocchi.headMap(b, true).entrySet())
                for (Tx t : e.getValue()) if (t.from.equals(W)) n++;
            return BigInteger.valueOf(n);
        }

        BigInteger eth(long b) {
            BigInteger s = ETH.multiply(BigInteger.TEN); //10 ETH iniziali, dal blocco 0
            for (Map.Entry<Long, List<Tx>> e : blocchi.headMap(b, true).entrySet()) {
                for (Tx t : e.getValue()) {
                    if (t.copiaDiSistema) continue;
                    if (t.from.equals(W)) {
                        s = s.subtract(t.gas.multiply(t.prezzo)).subtract(t.l1);
                        if (t.ok && !t.to.equals(W)) s = s.subtract(t.value);
                    } else if (t.to.equals(W) && t.ok) {
                        s = s.add(t.value);
                    }
                    if (t.ok) s = s.add(t.interno);
                }
            }
            for (Map.Entry<Long, List<JsonObject>> e : sistema.headMap(b, true).entrySet()) {
                for (JsonObject t : e.getValue()) {
                    if (t.get("to").getAsString().equals(W)) s = s.add(new BigInteger(t.get("value").getAsString().substring(2), 16));
                }
            }
            return s;
        }

        BigInteger token(String t, long b) {
            if (ribasanti.containsKey(t)) return b < ribasanti.get(t) ? BigInteger.ZERO : BigInteger.valueOf(b - ribasanti.get(t) + 1);
            TreeMap<Long, BigInteger> m = saldi.get(t);
            if (m == null) return BigInteger.ZERO;
            Map.Entry<Long, BigInteger> e = m.floorEntry(b);
            return e == null ? BigInteger.ZERO : e.getValue();
        }

        @Override
        public JsonElement chiama(NodoPubblicoDefi.Uso uso, String metodo, JsonArray p) throws Exception {
            chiamate++;
            if (guasto) throw new Exception("nodo giu'");
            if (primoStato > 0 && (metodo.equals("eth_getTransactionCount") || metodo.equals("eth_getBalance") || metodo.equals("eth_call"))
                    && p.get(1).getAsString().startsWith("0x") && Blocco(p.get(1)) < primoStato) {
                throw new Exception("{\"message\":\"Unknown state. First available state is " + primoStato + "\",\"code\":27}");
            }
            switch (metodo) {
                case "eth_getCode": return new JsonPrimitive(contratti.contains(p.get(0).getAsString()) ? "0x6001" : codice);
                case "eth_getStorageAt": return new JsonPrimitive(contratti.contains(p.get(0).getAsString()) ? beacon : "0x" + "0".repeat(64));
                case "eth_blockNumber": return new JsonPrimitive("0x" + Long.toHexString(testa + 3));
                case "eth_getTransactionCount": return Hex(nonce(Blocco(p.get(1))));
                case "eth_getBalance": {
                    BigInteger falso = getBalanceFalso.remove(Blocco(p.get(1)));
                    return Hex(falso != null ? falso : eth(Blocco(p.get(1))));
                }
                case "eth_call": return Call(p.get(0).getAsJsonObject(), p.get(1));
                case "eth_getBlockByNumber": return Blocco(Blocco(p.get(0)));
                case "eth_getLogs": return Logs(p.get(0).getAsJsonObject());
                case "eth_getTransactionReceipt": return Ricevuta(p.get(0).getAsString());
                case "eth_getBlockReceipts": {
                    //Come NodiPubblici: un metodo che il nodo non ha arriva a chi chiama come MetodoAssente, il resto com'e'
                    String m = erroreRicevute != null ? erroreRicevute : "metodo non previsto " + metodo;
                    if (NodoPubblicoDefi.NodiPubblici.MetodoNonDisponibile(m)) throw new NodoPubblicoDefi.NodiPubblici.MetodoAssente(m);
                    throw new Exception(m);
                }
                case "eth_getSystemTxsByBlockNumber": {
                    if (uso != NodoPubblicoDefi.Uso.SISTEMA) throw new Exception("transazioni di sistema chieste al nodo sbagliato");
                    JsonArray r = new JsonArray();
                    sistema.getOrDefault(Blocco(p.get(0)), List.of()).forEach(r::add);
                    return r;
                }
                default: throw new Exception("metodo non previsto " + metodo);
            }
        }

        static String HashBlocco(long b) {
            return "0x" + String.format("%064x", b + 0xb10cL);
        }

        static long Blocco(JsonElement e) {
            return Long.decode(e.getAsString());
        }

        static JsonPrimitive Hex(BigInteger v) {
            return new JsonPrimitive("0x" + v.toString(16));
        }

        JsonElement Call(JsonObject c, JsonElement blocco) {
            String to = c.get("to").getAsString().toLowerCase();
            String data = c.get("data").getAsString().substring(2);
            if (to.equals(Trans_XLayer.MULTICALL3)) {
                long b = Blocco(blocco);
                if (b < multicallDa) return new JsonPrimitive("0x");
                List<BigInteger> ris = new ArrayList<>();
                int n = new BigInteger(data.substring(8 + 64, 8 + 128), 16).intValueExact();
                int contenuto = 8 + 128;
                for (int i = 0; i < n; i++) {
                    int el = contenuto + new BigInteger(data.substring(contenuto + i * 64, contenuto + i * 64 + 64), 16).intValueExact() * 2;
                    String target = "0x" + data.substring(el + 24, el + 64);
                    String sel = data.substring(el + 256, el + 264);
                    if (sel.equals(Trans_XLayer.SEL_GET_ETH_BALANCE)) {
                        BigInteger falso = multicallFalso.remove(b);
                        ris.add(falso != null ? falso : eth(b));
                    }
                    else ris.add(token(target, b));
                }
                return new JsonPrimitive(Aggregate3Risultato(ris));
            }
            String sel = data.substring(0, 8);
            if (sel.equals(Trans_XLayer.SEL_BALANCE_OF)) return Hex(token(to, Blocco(blocco)));
            if (sel.equals(Trans_XLayer.SEL_DECIMALS)) return new JsonPrimitive("0x" + Trans_XLayer.Parola(to.equals(USDC) ? "6" : "c"));
            String nome = to.equals(USDC) ? "USDC" : to.equals(WETH) ? "WETH" : "Claim on: esempio.com";
            return new JsonPrimitive(StringaAbi(nome));
        }

        JsonObject Blocco(long b) {
            JsonObject o = new JsonObject();
            o.addProperty("hash", HashBlocco(b));
            o.addProperty("timestamp", "0x" + Long.toHexString(1_700_000_000L + b * 2));
            JsonArray txs = new JsonArray();
            if (arbitrum) {
                JsonObject arbos = new JsonObject();
                arbos.addProperty("hash", "0xarbos" + b);
                arbos.addProperty("type", NodoPubblicoDefi.Scansione.TIPO_INTERNA_ARBOS);
                arbos.addProperty("from", NodoPubblicoDefi.Scansione.MITTENTE_ARBOS);
                arbos.addProperty("to", NodoPubblicoDefi.Scansione.MITTENTE_ARBOS);
                arbos.addProperty("value", "0x0");
                txs.add(arbos);
            }
            for (Tx t : blocchi.getOrDefault(b, List.of())) {
                JsonObject j = new JsonObject();
                j.addProperty("hash", t.hash);
                j.addProperty("from", t.from);
                j.addProperty("to", t.to);
                j.addProperty("value", "0x" + t.value.toString(16));
                j.addProperty("gasPrice", "0x" + (t.copiaDiSistema ? "0" : t.prezzo.toString(16)));
                txs.add(j);
            }
            //una transazione d'altri nello stesso blocco, che non deve entrare
            if (altra) {
                JsonObject altra = new JsonObject();
                altra.addProperty("hash", "0xaltra" + b);
                altra.addProperty("from", X);
                altra.addProperty("to", ROUTER);
                altra.addProperty("value", "0x5");
                txs.add(altra);
            }
            o.add("transactions", txs);
            return o;
        }

        JsonArray Logs(JsonObject f) throws Exception {
            long da = Blocco(f.get("fromBlock")), a = Blocco(f.get("toBlock"));
            if (a - da + 1 > maxTratto) throw new NodoPubblicoDefi.TroppoGrande("block range too large");
            JsonArray tutti = new JsonArray();
            for (long b = da; b <= a; b++) {
                if (!blocchi.containsKey(b)) continue;
                for (JsonElement e : LogsDelBlocco(b, f)) {
                    //i nodi veri mettono blocco e indice in ogni log
                    JsonObject l = e.getAsJsonObject().deepCopy();
                    l.addProperty("blockNumber", "0x" + Long.toHexString(b));
                    tutti.add(l);
                }
            }
            return tutti;
        }

        JsonArray LogsDelBlocco(long b, JsonObject f) {
            JsonArray topics = f.getAsJsonArray("topics");
            Set<String> eventi = new HashSet<>();
            topics.get(0).getAsJsonArray().forEach(e -> eventi.add(e.getAsString()));
            int pos = topics.size() - 1;
            String parola = topics.get(pos).getAsString();
            Set<String> indirizzi = null;
            if (f.has("address")) {
                indirizzi = new HashSet<>();
                for (JsonElement e : f.getAsJsonArray("address")) indirizzi.add(e.getAsString());
            }
            JsonArray r = new JsonArray();
            for (Tx t : blocchi.getOrDefault(b, List.of())) {
                if (!t.ok) continue;
                for (JsonObject l : t.logs) {
                    JsonArray tp = l.getAsJsonArray("topics");
                    if (!eventi.contains(tp.get(0).getAsString()) || tp.size() <= pos) continue;
                    if (!tp.get(pos).getAsString().equals(parola)) continue;
                    if (indirizzi != null && !indirizzi.contains(l.get("address").getAsString())) continue;
                    r.add(l);
                }
            }
            return r;
        }

        JsonObject Ricevuta(String hash) {
            for (List<Tx> l : blocchi.values()) for (Tx t : l) {
                if (!t.hash.equals(hash)) continue;
                JsonObject o = new JsonObject();
                o.addProperty("status", t.ok ? "0x1" : "0x0");
                o.addProperty("gasUsed", "0x" + t.gas.toString(16));
                o.addProperty("effectiveGasPrice", "0x" + t.prezzo.toString(16));
                o.addProperty("l1Fee", "0x" + t.l1.toString(16));
                o.add("contractAddress", com.google.gson.JsonNull.INSTANCE);
                return o;
            }
            return null;
        }
    }

    static int indiceLog = 0;

    static JsonObject Log(String contratto, String evento, String a1, String a2, BigInteger valore, String txHash) {
        JsonObject l = new JsonObject();
        l.addProperty("address", contratto);
        JsonArray tp = new JsonArray();
        tp.add(evento);
        tp.add("0x" + Trans_XLayer.Parola(a1));
        if (a2 != null) tp.add("0x" + Trans_XLayer.Parola(a2));
        l.add("topics", tp);
        l.addProperty("data", "0x" + Trans_XLayer.Parola(valore.toString(16)));
        l.addProperty("transactionHash", txHash);
        l.addProperty("logIndex", "0x" + Integer.toHexString(indiceLog++));
        return l;
    }

    static String Aggregate3Risultato(List<BigInteger> valori) {
        StringBuilder sb = new StringBuilder("0x").append(Trans_XLayer.Parola("20")).append(Trans_XLayer.Parola(Integer.toHexString(valori.size())));
        int n = valori.size();
        for (int i = 0; i < n; i++) sb.append(Trans_XLayer.Parola(Integer.toHexString(n * 32 + i * 128)));
        for (BigInteger v : valori) {
            sb.append(Trans_XLayer.Parola("1")).append(Trans_XLayer.Parola("40")).append(Trans_XLayer.Parola("20")).append(Trans_XLayer.Parola(v.toString(16)));
        }
        return sb.toString();
    }

    static String StringaAbi(String s) {
        byte[] b = s.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        StringBuilder h = new StringBuilder();
        for (byte x : b) h.append(String.format("%02x", x));
        String dati = h + "0".repeat((64 - h.length() % 64) % 64);
        return "0x" + Trans_XLayer.Parola("20") + Trans_XLayer.Parola(Integer.toHexString(b.length)) + dati;
    }

    /**
     * Scansione dal blocco 2: la catena finta ha 10 ETH e i saldi dei token gia' dal blocco 0, che da li' darebbero l'avviso
     * dell'allocazione alla genesi ({@link #unSaldoGiaPresenteAllaGenesiDaUnAvviso}).
     */
    static NodoPubblicoDefi.Esito Scansiona(Catena c, Set<String> token) {
        return new NodoPubblicoDefi.Scansione(CONF, c, W, null, null, 0).Esegui(2, token);
    }

    static List<JSONObject> Righe(JSONArray a, String hash) {
        List<JSONObject> r = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) if (a.getJSONObject(i).getString("hash").equals(hash)) r.add(a.getJSONObject(i));
        return r;
    }

    //=====================================================================================================
    //=== TEST
    //=====================================================================================================

    @Test
    void trovaTuttiIBlocchiCambiatiERicercaITokenScoperti() {
        Catena c = new Catena(100_000);
        //1) invio di 1 ETH, con la quota L1 della commissione
        Tx invio = c.tx(1_000, "0xinvio", W, X);
        invio.value = ETH;
        invio.l1 = BigInteger.valueOf(777);
        //2) USDC ricevuti senza fare nulla (token seguito)
        Tx usdc = c.tx(20_000, "0xusdc", X, ROUTER);
        usdc.logs.add(Log(USDC, NodoPubblicoDefi.TOPIC_TRANSFER, X, W, BigInteger.valueOf(5_000_000), "0xusdc"));
        c.saldo(USDC, 20_000, BigInteger.valueOf(5_000_000));
        //3) scambio USDC -> NUOVO (token non seguito: lo si scopre dai log)
        Tx scambio = c.tx(50_000, "0xscambio", W, ROUTER);
        scambio.logs.add(Log(USDC, NodoPubblicoDefi.TOPIC_TRANSFER, W, ROUTER, BigInteger.valueOf(5_000_000), "0xscambio"));
        scambio.logs.add(Log(NUOVO, NodoPubblicoDefi.TOPIC_TRANSFER, ROUTER, W, BigInteger.valueOf(42), "0xscambio"));
        c.saldo(USDC, 50_000, BigInteger.ZERO);
        c.saldo(NUOVO, 50_000, BigInteger.valueOf(42));
        //4) NUOVO ricevuto prima dello scambio, senza fare nulla: lo trova solo la seconda ricerca
        Tx airdrop = c.tx(30_000, "0xairdrop", X, NUOVO);
        airdrop.logs.add(Log(NUOVO, NodoPubblicoDefi.TOPIC_TRANSFER, X, W, BigInteger.valueOf(8), "0xairdrop"));
        c.saldo(NUOVO, 30_000, BigInteger.valueOf(8));
        c.saldo(NUOVO, 50_000, BigInteger.valueOf(50));
        scambio.logs.set(1, Log(NUOVO, NodoPubblicoDefi.TOPIC_TRANSFER, ROUTER, W, BigInteger.valueOf(42), "0xscambio"));

        NodoPubblicoDefi.Esito e = Scansiona(c, new LinkedHashSet<>(CONF.tokenNoti()));

        assertTrue(e.completo(), String.join("\n", e.avvisi()));
        assertEquals(4, e.blocchi());
        List<JSONObject> tx = Righe(e.txlist(), "0xinvio");
        assertEquals(1, tx.size());
        assertEquals(ETH.toString(), tx.get(0).getString("value"));
        assertEquals("0", tx.get(0).getString("isError"));
        assertEquals(BigInteger.valueOf(21000L * 1_000_000_000L + 777).toString(), tx.get(0).getString("commissioneWei"),
                "la commissione comprende la quota L1");
        assertEquals("1700002000", tx.get(0).getString("timeStamp"));
        assertTrue(Righe(e.txlist(), "0xaltra1000").isEmpty(), "le transazioni d'altri nel blocco non entrano");
        assertEquals(1, Righe(e.tokentx(), "0xusdc").size());
        assertEquals(2, Righe(e.tokentx(), "0xscambio").size());
        List<JSONObject> air = Righe(e.tokentx(), "0xairdrop");
        assertEquals(1, air.size(), "il token scoperto nello scambio va cercato anche prima");
        assertEquals("Claim on: esempio.com", air.get(0).getString("tokenSymbol"), "il nome resta com'e', SCAM compresi");
        assertEquals("12", air.get(0).getString("tokenDecimal"));
        assertEquals(0, e.txlistinternal().length());
    }

    /**
     * Un token entrato da terzi (nessuna transazione del wallet) e poi uscito dal wallet: ai due estremi della storia il saldo e'
     * zero, e la ricerca da capo del token, scoperto nell'uscita, non vedeva l'entrata (xyETH su Linea, misurato l'11/12/2026).
     * Ora il tratto si taglia ai blocchi dove il token e' gia' comparso nei log.
     */
    @Test
    void unTokenEntratoDaTerziEPoiUscitoSiTrovaTutto() {
        Catena c = new Catena(100_000);
        Tx entrata = c.tx(30_000, "0xentrata", X, ROUTER);
        entrata.logs.add(Log(NUOVO, NodoPubblicoDefi.TOPIC_TRANSFER, ROUTER, W, BigInteger.valueOf(42), "0xentrata"));
        c.saldo(NUOVO, 30_000, BigInteger.valueOf(42));
        Tx uscita = c.tx(60_000, "0xuscita", W, NUOVO);
        uscita.logs.add(Log(NUOVO, NodoPubblicoDefi.TOPIC_TRANSFER, W, X, BigInteger.valueOf(42), "0xuscita"));
        c.saldo(NUOVO, 60_000, BigInteger.ZERO);

        NodoPubblicoDefi.Esito e = Scansiona(c, new LinkedHashSet<>(CONF.tokenNoti()));

        assertTrue(e.completo(), String.join("\n", e.avvisi()));
        assertEquals(1, Righe(e.tokentx(), "0xuscita").size());
        assertEquals(1, Righe(e.tokentx(), "0xentrata").size(), "l'entrata da terzi prima dell'uscita va trovata");
        assertEquals(2, e.blocchi());
    }

    @Test
    void primaDiMulticall3SiLeggeLoStatoDirettamente() {
        Catena c = new Catena(100_000);
        c.multicallDa = 60_000;
        //ETH in entrata da un conto qualsiasi: non cambia il nonce, lo vede solo il saldo della moneta
        Tx entrata = c.tx(10_000, "0xentrata", X, W);
        entrata.value = ETH.divide(BigInteger.TEN);
        //USDC ricevuti prima di Multicall3: se lo stato fosse letto come zero non si vedrebbero
        Tx usdc = c.tx(20_000, "0xusdc", X, ROUTER);
        usdc.logs.add(Log(USDC, NodoPubblicoDefi.TOPIC_TRANSFER, X, W, BigInteger.valueOf(7_000_000), "0xusdc"));
        c.saldo(USDC, 20_000, BigInteger.valueOf(7_000_000));
        //un invio dopo Multicall3
        Tx invio = c.tx(70_000, "0xinvio", W, X);
        invio.value = ETH;

        NodoPubblicoDefi.Esito e = Scansiona(c, new LinkedHashSet<>(CONF.tokenNoti()));

        assertTrue(e.completo(), String.join("\n", e.avvisi()));
        assertEquals(3, e.blocchi());
        List<JSONObject> in = Righe(e.txlist(), "0xentrata");
        assertEquals(1, in.size(), "l'ETH ricevuto prima di Multicall3 non si deve perdere");
        assertEquals(ETH.divide(BigInteger.TEN).toString(), in.get(0).getString("value"));
        assertEquals(1, Righe(e.tokentx(), "0xusdc").size(), "il token ricevuto prima di Multicall3 non si deve perdere");
        assertEquals(1, Righe(e.txlist(), "0xinvio").size());
        assertTrue(e.avvisi().isEmpty(), "nessun ETH senza transazione: " + e.avvisi());
    }

    @Test
    void unWalletContrattoNotoSiLeggeDaiLogDividendoITrattiRifiutati() {
        Catena c = new Catena(100_000);
        c.contratti.add(W);
        c.beacon = "0x" + "0".repeat(24) + "afa15d150d19d2e126fe7f239d5210d25e5cc499";
        c.maxTratto = 10_000;
        //USDC in entrata e in uscita: il wallet non firma nulla, le manda un relayer
        Tx entrata = c.tx(3_000, "0xentrata", X, USDC);
        entrata.logs.add(Log(USDC, NodoPubblicoDefi.TOPIC_TRANSFER, X, W, BigInteger.valueOf(9_000_000), "0xentrata"));
        Tx uscita = c.tx(90_000, "0xuscita", X, USDC);
        uscita.logs.add(Log(USDC, NodoPubblicoDefi.TOPIC_TRANSFER, W, X, BigInteger.valueOf(4_000_000), "0xuscita"));

        NodoPubblicoDefi.Esito e = Scansiona(c, new LinkedHashSet<>(CONF.tokenNoti()));

        assertTrue(e.completo(), String.join("\n", e.avvisi()));
        assertEquals(2, e.tokentx().length());
        assertEquals(1, Righe(e.tokentx(), "0xentrata").size());
        assertEquals(W, Righe(e.tokentx(), "0xentrata").get(0).getString("to"));
        assertEquals(W, Righe(e.tokentx(), "0xuscita").get(0).getString("from"));
        assertEquals("6", Righe(e.tokentx(), "0xentrata").get(0).getString("tokenDecimal"));
        assertEquals(0, e.txlist().length(), "le operazioni le manda un relayer: nessuna transazione del wallet");
        assertTrue(e.letture() > 4, "i tratti rifiutati si dividono: " + e.letture());
        assertTrue(e.avvisi().stream().anyMatch(a -> a.contains("nativi")), "la moneta della rete non si legge dai log: " + e.avvisi());
    }

    @Test
    void unWalletConCodiceNonNotoVieneComunqueRifiutato() {
        Catena c = new Catena(100_000);
        c.contratti.add(W);
        NodoPubblicoDefi.Esito e = Scansiona(c, new LinkedHashSet<>(CONF.tokenNoti()));
        assertFalse(e.completo());
        assertEquals(0, e.tokentx().length());
    }

    /**
     * Un saldo gia' presente al blocco 0 (allocazione alla genesi: un wallet di Berachain con 89,33 BERA, misurato l'11/12/2026)
     * non ha una transazione e non diventa un movimento. Prima la prima importazione lo lasciava fuori in silenzio, ora lo dice
     * un avviso. Se si parte da un blocco successivo (importazioni seguenti) l'avviso non c'e'.
     */
    @Test
    void unSaldoGiaPresenteAllaGenesiDaUnAvviso() {
        Catena c = new Catena(10_000);
        c.tx(4_000, "0xinvio", W, X).value = ETH;
        NodoPubblicoDefi.Esito e = new NodoPubblicoDefi.Scansione(CONF, c, W, null, null, 0).Esegui(1, new LinkedHashSet<>(CONF.tokenNoti()));
        assertTrue(e.completo(), String.join("\n", e.avvisi()));
        assertEquals(1, e.avvisi().stream().filter(a -> a.startsWith("Al blocco 0 (genesi della rete) il wallet aveva gia' 10 ETH")).count(),
                String.join("\n", e.avvisi()));
        assertEquals(1, Righe(e.txlist(), "0xinvio").size(), "il resto si importa come sempre");
        NodoPubblicoDefi.Esito dopo = Scansiona(c, new LinkedHashSet<>(CONF.tokenNoti()));
        assertTrue(dopo.avvisi().stream().noneMatch(a -> a.contains("genesi")), String.join("\n", dopo.avvisi()));
    }

    @Test
    void lEthInternoDiUnaSolaTransazioneSiRicavaDalSaldo() {
        Catena c = new Catena(10_000);
        Tx t = c.tx(4_000, "0xsvolgi", W, WETH);
        t.interno = ETH.divide(BigInteger.TWO);
        t.logs.add(Log(WETH, NodoPubblicoDefi.TOPIC_PRELIEVO_AVVOLTO, W, null, ETH.divide(BigInteger.TWO), "0xsvolgi"));
        c.saldo(WETH, 0, ETH);
        c.saldo(WETH, 4_000, ETH.divide(BigInteger.TWO));

        NodoPubblicoDefi.Esito e = Scansiona(c, new LinkedHashSet<>(CONF.tokenNoti()));

        assertTrue(e.completo(), String.join("\n", e.avvisi()));
        List<JSONObject> interne = Righe(e.txlistinternal(), "0xsvolgi");
        assertEquals(1, interne.size());
        assertEquals(ETH.divide(BigInteger.TWO).toString(), interne.get(0).getString("value"));
        assertEquals(W, interne.get(0).getString("to"));
        assertEquals(WETH, interne.get(0).getString("from"));
        List<JSONObject> weth = Righe(e.tokentx(), "0xsvolgi");
        assertEquals(1, weth.size(), "Withdrawal del token avvolto come trasferimento in uscita");
        assertEquals(W, weth.get(0).getString("from"));
        assertTrue(e.avvisi().isEmpty(), "WETH non e' un token a saldo variabile: " + e.avvisi());
    }

    /**
     * Moneta della rete entrata senza transazione ne' log del wallet (cashback di un contratto): servono le ricevute del
     * blocco o la traccia. Se nessun nodo le da' (la catena finta non ha nessuno dei due metodi, come Alchemy pubblico su
     * World per le ricevute) il wallet non fallisce: un avviso, e niente riga inventata.
     */
    @Test
    void senzaRicevuteDelBloccoIlWalletNonFallisce() {
        Catena c = new Catena(10_000);
        c.erroreRicevute = "{\"code\":-32601,\"message\":\"the method eth_getBlockReceipts does not exist/is not available\"}";
        Tx t = c.tx(6_000, "0xcashback", X, ROUTER);
        t.interno = ETH.divide(BigInteger.TEN);

        NodoPubblicoDefi.Esito e = Scansiona(c, new LinkedHashSet<>(CONF.tokenNoti()));

        assertTrue(e.completo(), String.join("\n", e.avvisi()));
        assertTrue(e.avvisi().stream().anyMatch(a -> a.startsWith("Blocco 6000") && a.contains("senza una transazione")),
                e.avvisi().toString());
        assertEquals(0, e.txlistinternal().length());
    }

    /**
     * Il simbolo della configurazione prende il posto di quello del contratto: sulla catena l'USDC del ponte di Arbitrum si chiama
     * "USDC" come quello nativo, gli explorer lo chiamano "USDC.e". Senza, i due token avrebbero la stessa pila LIFO.
     */
    @Test
    void ilSimboloDellaConfigurazioneSostituisceQuelloDelContratto() {
        Catena c = new Catena(100_000);
        Tx usdc = c.tx(20_000, "0xusdc", X, ROUTER);
        usdc.logs.add(Log(USDC, NodoPubblicoDefi.TOPIC_TRANSFER, X, W, BigInteger.valueOf(5_000_000), "0xusdc"));
        c.saldo(USDC, 20_000, BigInteger.valueOf(5_000_000));
        NodoPubblicoDefi.Configurazione conf = new NodoPubblicoDefi.Configurazione("BASE", List.of("x"), List.of("x"), List.of("x"),
                List.of(USDC, WETH), List.of(WETH), List.of(), 0, List.of(), Map.of(USDC, "USDC.e"));

        NodoPubblicoDefi.Esito e = new NodoPubblicoDefi.Scansione(conf, c, W, null, null, 0).Esegui(2, new LinkedHashSet<>(conf.tokenNoti()));

        assertTrue(e.completo(), String.join("\n", e.avvisi()));
        List<JSONObject> righe = Righe(e.tokentx(), "0xusdc");
        assertEquals(1, righe.size());
        assertEquals("USDC.e", righe.get(0).getString("tokenSymbol"));
        assertEquals("6", righe.get(0).getString("tokenDecimal"), "i decimali restano quelli del contratto");
        //Senza la voce resta il simbolo del contratto
        assertEquals("USDC", Righe(Scansiona(c, new LinkedHashSet<>(CONF.tokenNoti())).tokentx(), "0xusdc").get(0).getString("tokenSymbol"));
    }

    /**
     * Arbitrum, senza tracce gratuite: ETH ricevuto da uno scambio eseguito da un altro mittente (nessun log nomina il wallet).
     * Il blocco ha una sola transazione oltre a quella interna di ArbOS, quindi la differenza e' sua.
     */
    @Test
    void suArbitrumLaMonetaSenzaTracciaVaAllUnicaTransazioneDelBlocco() {
        Catena c = new Catena(10_000);
        c.arbitrum = true;
        c.altra = false;
        c.erroreRicevute = "{\"code\":-32601,\"message\":\"the method eth_getBlockReceipts does not exist/is not available\"}";
        Tx t = c.tx(6_000, "0xscambio", X, ROUTER);
        t.interno = ETH.divide(BigInteger.TEN);

        NodoPubblicoDefi.Esito e = Scansiona(c, new LinkedHashSet<>(CONF.tokenNoti()));

        assertTrue(e.completo(), String.join("\n", e.avvisi()));
        List<JSONObject> interne = Righe(e.txlistinternal(), "0xscambio");
        assertEquals(1, interne.size(), e.avvisi().toString());
        assertEquals(ETH.divide(BigInteger.TEN).toString(), interne.get(0).getString("value"));
        assertEquals(W, interne.get(0).getString("to"));
        assertEquals(ROUTER, interne.get(0).getString("from"));
        assertTrue(e.avvisi().stream().noneMatch(a -> a.contains("senza una transazione") || a.contains("traccia")), e.avvisi().toString());
    }

    /** Con due transazioni nel blocco di Arbitrum non si sceglie: resta l'avviso, senza riga. */
    @Test
    void suArbitrumConPiuTransazioniNelBloccoNonSiSceglie() {
        Catena c = new Catena(10_000);
        c.arbitrum = true;
        c.erroreRicevute = "{\"code\":-32601,\"message\":\"the method eth_getBlockReceipts does not exist/is not available\"}";
        Tx t = c.tx(6_000, "0xscambio", X, ROUTER);
        t.interno = ETH.divide(BigInteger.TEN);

        NodoPubblicoDefi.Esito e = Scansiona(c, new LinkedHashSet<>(CONF.tokenNoti()));

        assertTrue(e.completo(), String.join("\n", e.avvisi()));
        assertEquals(0, e.txlistinternal().length());
        assertTrue(e.avvisi().stream().anyMatch(a -> a.startsWith("Blocco 6000") && a.contains("senza una transazione")), e.avvisi().toString());
        assertTrue(e.avvisi().stream().anyMatch(a -> a.startsWith("Blocco 6000") && a.contains("traccia del blocco non disponibile")),
                e.avvisi().toString());
    }

    /**
     * Fuori da Arbitrum la regola non vale anche con una transazione sola: la moneta si muove anche fuori dalle transazioni
     * del blocco (ponte xDAI su Gnosis, state-sync su Polygon, prelievi dei validatori su Ethereum).
     */
    @Test
    void fuoriDaArbitrumUnaTransazioneSolaNonBasta() {
        Catena c = new Catena(10_000);
        c.altra = false;
        c.erroreRicevute = "{\"code\":-32601,\"message\":\"the method eth_getBlockReceipts does not exist/is not available\"}";
        Tx t = c.tx(6_000, "0xscambio", X, ROUTER);
        t.interno = ETH.divide(BigInteger.TEN);

        NodoPubblicoDefi.Esito e = Scansiona(c, new LinkedHashSet<>(CONF.tokenNoti()));

        assertTrue(e.completo(), String.join("\n", e.avvisi()));
        assertEquals(0, e.txlistinternal().length());
        assertTrue(e.avvisi().stream().anyMatch(a -> a.startsWith("Blocco 6000") && a.contains("senza una transazione")), e.avvisi().toString());
    }

    /**
     * Un errore passeggero sulle ricevute del blocco fa fallire il wallet come prima: la prossima importazione ripartirebbe
     * dopo il blocco, e la moneta interna mai letta andrebbe persa per sempre.
     */
    @Test
    void unErrorePasseggeroSulleRicevuteDelBloccoNonVieneSaltato() {
        Catena c = new Catena(10_000);
        c.erroreRicevute = "HTTP 502 Bad Gateway";
        Tx t = c.tx(6_000, "0xcashback", X, ROUTER);
        t.interno = ETH.divide(BigInteger.TEN);

        NodoPubblicoDefi.Esito e = Scansiona(c, new LinkedHashSet<>(CONF.tokenNoti()));

        assertFalse(e.completo());
    }

    @Test
    void unTokenASaldoVariabileEsceDalloStatoSenzaScendereAOgniBlocco() {
        Catena c = new Catena(200_000);
        c.ribasanti.put(RIBASA, 150_000L);
        Tx t = c.tx(100_000, "0xinvio", W, X);
        t.value = BigInteger.ONE;
        Set<String> token = new LinkedHashSet<>(CONF.tokenNoti());
        token.add(RIBASA);

        NodoPubblicoDefi.Esito e = Scansiona(c, token);

        assertTrue(e.completo());
        assertEquals(2, e.blocchi(), "il blocco dell'invio e il primo cambio del token, non i 50.000 seguenti");
        assertTrue(e.avvisi().stream().anyMatch(a -> a.contains(RIBASA)), e.avvisi().toString());
        assertEquals(1, e.txlist().length());
    }

    @Test
    void unaTransazioneFallitaPagaSoloLaCommissione() {
        Catena c = new Catena(10_000);
        Tx t = c.tx(5_000, "0xfallita", W, ROUTER);
        t.value = ETH;
        t.ok = false;

        NodoPubblicoDefi.Esito e = Scansiona(c, new LinkedHashSet<>(CONF.tokenNoti()));

        assertTrue(e.completo(), String.join("\n", e.avvisi()));
        JSONObject r = Righe(e.txlist(), "0xfallita").get(0);
        assertEquals("1", r.getString("isError"));
        assertEquals(0, e.txlistinternal().length(), "la commissione spiega tutto il cambio di saldo");
        assertTrue(e.avvisi().isEmpty(), e.avvisi().toString());
    }

    @Test
    void unWalletConCodiceVieneRifiutato() {
        Catena c = new Catena(10_000);
        c.codice = "0xef0100" + "11".repeat(20);
        NodoPubblicoDefi.Esito e = Scansiona(c, new LinkedHashSet<>(CONF.tokenNoti()));
        assertFalse(e.completo());
        assertTrue(e.avvisi().get(0).contains("codice"));
    }

    @Test
    void unGuastoDeiNodiNonRestituisceUnaParte() {
        Catena c = new Catena(10_000);
        c.guasto = true;
        NodoPubblicoDefi.Esito e = Scansiona(c, new LinkedHashSet<>(CONF.tokenNoti()));
        assertFalse(e.completo());
    }

    @Test
    void laCommissioneComprendeQuotaL1EQuotaOperatore() {
        JsonObject r = new JsonObject();
        r.addProperty("gasUsed", "0x5208");               //21000
        r.addProperty("effectiveGasPrice", "0x3b9aca00");  //1 gwei
        r.addProperty("l1Fee", "0x64");                   //100
        assertEquals(BigInteger.valueOf(21_000_000_000_100L), NodoPubblicoDefi.Scansione.Commissione(r));
        r.addProperty("operatorFeeScalar", "0xf4240");     //1e6: un wei per gas
        r.addProperty("operatorFeeConstant", "0x7");
        assertEquals(BigInteger.valueOf(21_000_000_000_100L + 21_000 + 7), NodoPubblicoDefi.Scansione.Commissione(r));
    }

    /** ZK Stack: la commissione e' quello che il mittente manda al bootloader meno il rimborso; con un paymaster e' zero. */
    @Test
    void suZkStackLaCommissioneEQuellaMandataAlBootloader() {
        String boot = NodoPubblicoDefi.Scansione.BOOTLOADER_ZK, eth = NodoPubblicoDefi.Scansione.ETH_ZK;
        JsonObject r = new JsonObject();
        r.addProperty("gasUsed", "0x5208");
        r.addProperty("effectiveGasPrice", "0x3b9aca00");
        JsonArray logs = new JsonArray();
        logs.add(Log(eth, NodoPubblicoDefi.TOPIC_TRANSFER, W, boot, BigInteger.valueOf(100), "0xa"));
        logs.add(Log(eth, NodoPubblicoDefi.TOPIC_TRANSFER, boot, W, BigInteger.valueOf(30), "0xa"));
        logs.add(Log(eth, NodoPubblicoDefi.TOPIC_TRANSFER, W, X, BigInteger.valueOf(999), "0xa"));
        r.add("logs", logs);
        assertEquals(BigInteger.valueOf(70), NodoPubblicoDefi.Scansione.CommissioneZk(r, W));
        JsonObject pagaAltri = r.deepCopy();
        JsonArray soloPaymaster = new JsonArray();
        soloPaymaster.add(Log(eth, NodoPubblicoDefi.TOPIC_TRANSFER, X, boot, BigInteger.valueOf(100), "0xa"));
        pagaAltri.add("logs", soloPaymaster);
        assertEquals(BigInteger.ZERO, NodoPubblicoDefi.Scansione.CommissioneZk(pagaAltri, W), "paga il paymaster");
    }

    /**
     * ZK Stack (Abstract): un wallet con codice (Abstract Global Wallet) si legge, e l'ETH mandato da un contratto in una
     * transazione d'altri si ricava dal Transfer del contratto dell'ETH, senza tracce. Lo stesso Transfer non diventa un token.
     */
    @Test
    void suZkStackUnContoConCodiceSiLeggeEdLEthInternoVieneDaiTransfer() {
        Catena c = new Catena(10_000);
        c.codice = "0x6001";
        c.erroreRicevute = "{\"code\":-32601,\"message\":\"the method eth_getBlockReceipts does not exist/is not available\"}";
        Tx t = c.tx(6_000, "0xscambio", X, ROUTER);
        t.interno = ETH.divide(BigInteger.TEN);
        t.logs.add(Log(NodoPubblicoDefi.Scansione.ETH_ZK, NodoPubblicoDefi.TOPIC_TRANSFER, ROUTER, W, ETH.divide(BigInteger.TEN), "0xscambio"));
        NodoPubblicoDefi.Configurazione zk = new NodoPubblicoDefi.Configurazione("ABSTRACT", List.of("x"), List.of("x"), List.of(),
                List.of(USDC, WETH), List.of(WETH), List.of(), 0, List.of(NodoPubblicoDefi.Scansione.ETH_ZK), Map.of(), true);

        NodoPubblicoDefi.Esito e = new NodoPubblicoDefi.Scansione(zk, c, W, null, null, 0).Esegui(2, new LinkedHashSet<>(zk.tokenNoti()));

        assertTrue(e.completo(), String.join("\n", e.avvisi()));
        List<JSONObject> interne = Righe(e.txlistinternal(), "0xscambio");
        assertEquals(1, interne.size(), e.avvisi().toString());
        assertEquals(ETH.divide(BigInteger.TEN).toString(), interne.get(0).getString("value"));
        assertEquals(ROUTER, interne.get(0).getString("from"));
        assertTrue(Righe(e.tokentx(), "0xscambio").isEmpty(), "il contratto dell'ETH non e' un token");
        assertTrue(e.avvisi().isEmpty(), e.avvisi().toString());
        //Senza zkStack lo stesso wallet con codice si rifiuta
        NodoPubblicoDefi.Esito no = Scansiona(c, new LinkedHashSet<>(CONF.tokenNoti()));
        assertFalse(no.completo());
        assertTrue(no.avvisi().stream().anyMatch(a -> a.contains("ha del codice")), no.avvisi().toString());
    }

    /**
     * Le epoche di Mantle (misurate sul saldo del mittente l'11/12/2026): Mantle v2 ({@code tokenRatio}, senza quota operatore)
     * scrive la {@code l1Fee} ma la fa pagare dentro il gas. Con Jovian ({@code daFootprintGasScalar}) la quota operatore e'
     * gasUsed x scalare x 100, non piu' / 1e6.
     */
    @Test
    void laCommissioneSegueLeEpocheDiMantleEJovian() {
        JsonObject v2 = new JsonObject();
        v2.addProperty("gasUsed", "0x5208");               //21000
        v2.addProperty("effectiveGasPrice", "0x3b9aca00");  //1 gwei
        v2.addProperty("l1Fee", "0x64");
        v2.addProperty("tokenRatio", "0xa86");
        assertEquals(BigInteger.valueOf(21_000_000_000_000L), NodoPubblicoDefi.Scansione.Commissione(v2), "Mantle v2: solo il gas");
        JsonObject jovian = v2.deepCopy();
        jovian.addProperty("operatorFeeScalar", "0x5f5e100"); //1e8
        jovian.addProperty("operatorFeeConstant", "0x0");
        jovian.addProperty("daFootprintGasScalar", "0x190");
        assertEquals(BigInteger.valueOf(21_000_000_000_000L + 100 + 21_000L * 100_000_000L * 100), NodoPubblicoDefi.Scansione.Commissione(jovian),
                "Jovian: gas, quota L1 e operatore x 100");
        JsonObject isthmus = jovian.deepCopy();
        isthmus.remove("daFootprintGasScalar");
        assertEquals(BigInteger.valueOf(21_000_000_000_000L + 100 + 21_000L * 100), NodoPubblicoDefi.Scansione.Commissione(isthmus),
                "Isthmus: operatore / 1e6");
    }

    @Test
    void leStringheAbiRestanoComeSono() {
        assertEquals("Claim on: esempio.com", NodoPubblicoDefi.Stringa(StringaAbi("Claim on: esempio.com")));
        assertEquals("MKR", NodoPubblicoDefi.Stringa("0x4d4b520000000000000000000000000000000000000000000000000000000000"),
                "bytes32 fino al primo zero");
        assertEquals("", NodoPubblicoDefi.Stringa("0x"));
    }

    @Test
    void ilLottoErc1155DaUnaCoppiaPerId() {
        //ids [1, 2], values [10, 20]
        String dati = "0x" + Trans_XLayer.Parola("40") + Trans_XLayer.Parola("a0")
                + Trans_XLayer.Parola("2") + Trans_XLayer.Parola("1") + Trans_XLayer.Parola("2")
                + Trans_XLayer.Parola("2") + Trans_XLayer.Parola("a") + Trans_XLayer.Parola("14");
        List<BigInteger[]> l = NodoPubblicoDefi.Lotto1155(dati);
        assertEquals(2, l.size());
        assertEquals(BigInteger.TWO, l.get(1)[0]);
        assertEquals(BigInteger.valueOf(20), l.get(1)[1]);
    }

    @Test
    void laRicercaDiUnTokenIndicatoScartaQuelloCheLArchivioHaEDopoLUltimoBloccoProsegueNormale() {
        Catena c = new Catena(100_000);
        //1) airdrop di AIR insieme a SIB (che si scopre nei log), e nello stesso blocco USDC gia' importati
        Tx air = c.tx(30_000, "0xair", X, AIR);
        air.logs.add(Log(AIR, NodoPubblicoDefi.TOPIC_TRANSFER, X, W, BigInteger.valueOf(100), "0xair"));
        air.logs.add(Log(SIB, NodoPubblicoDefi.TOPIC_TRANSFER, X, W, BigInteger.valueOf(7), "0xair"));
        c.saldo(AIR, 30_000, BigInteger.valueOf(100));
        c.saldo(SIB, 30_000, BigInteger.valueOf(7));
        Tx usdc = c.tx(30_000, "0xusdc", X, ROUTER);
        usdc.logs.add(Log(USDC, NodoPubblicoDefi.TOPIC_TRANSFER, X, W, BigInteger.valueOf(5), "0xusdc"));
        c.saldo(USDC, 30_000, BigInteger.valueOf(5));
        //2) un altro arrivo di AIR, in una transazione che l'archivio ha gia'
        Tx gia = c.tx(35_000, "0xgia", X, AIR);
        gia.logs.add(Log(AIR, NodoPubblicoDefi.TOPIC_TRANSFER, X, W, BigInteger.ONE, "0xgia"));
        c.saldo(AIR, 35_000, BigInteger.valueOf(101));
        //3) dopo l'ultimo blocco importato (40.000): lo legge la seconda parte, lo scaricamento normale
        Tx dopo = c.tx(60_000, "0xdopo", X, AIR);
        dopo.logs.add(Log(AIR, NodoPubblicoDefi.TOPIC_TRANSFER, X, W, BigInteger.TWO, "0xdopo"));
        c.saldo(AIR, 60_000, BigInteger.valueOf(103));

        NodoPubblicoDefi.Esito e = NodoPubblicoDefi.CercaToken(CONF, c, W, List.of(AIR), 40_000, null, null, 0,
                Set.of(), Set.of(), Set.of("0xgia"));

        assertTrue(e.completo(), String.join("\n", e.avvisi()));
        assertEquals(3, e.blocchi(), "i due arrivi di AIR fino al 40.000 (SIB sta in un blocco gia' letto) e quello dopo");
        List<JSONObject> righe = Righe(e.tokentx(), "0xair");
        assertEquals(2, righe.size(), "AIR e il token arrivato con lui");
        assertTrue(righe.stream().anyMatch(r -> r.getString("contractAddress").equals(SIB)));
        assertTrue(Righe(e.tokentx(), "0xusdc").isEmpty(), "un token gia' seguito ha gia' i suoi movimenti");
        assertTrue(Righe(e.tokentx(), "0xgia").isEmpty(), "una transazione gia' nell'archivio non si ripete");
        assertEquals(1, Righe(e.tokentx(), "0xdopo").size(), "dopo l'ultimo blocco importato una volta sola");
        assertEquals(0, e.txlist().length());
        assertEquals(0, e.txlistinternal().length());
        assertTrue(e.avvisi().isEmpty(), e.avvisi().toString());
    }

    @Test
    void iTokenIndicatiSiControllanoPrimaDellaRicerca() throws Exception {
        String NOTO = "0x00000000000000000000000000000000000000a3";
        Catena c = new Catena(10_000);
        c.contratti.add(AIR);
        c.contratti.add(NOTO);
        c.saldo(AIR, 5_000, BigInteger.valueOf(3_000_000_000_000L));

        List<NodoPubblicoDefi.InfoToken> r = NodoPubblicoDefi.LeggiToken(CONF, c, W, List.of(AIR, W, USDC, NOTO, X), Set.of(NOTO));

        assertEquals(5, r.size());
        assertNull(r.get(0).scarto());
        assertEquals("Claim on: esempio.com", r.get(0).simbolo());
        assertEquals("12", r.get(0).decimali());
        assertEquals(BigInteger.valueOf(3_000_000_000_000L), r.get(0).saldo());
        assertTrue(r.get(1).scarto().contains("wallet"));
        assertTrue(r.get(2).scarto().contains("gia' seguito"), "token dell'elenco della rete");
        assertTrue(r.get(3).scarto().contains("gia' seguito"), "token dell'archivio, SCAM compresi");
        assertTrue(r.get(4).scarto().contains("non e' un contratto"));
        //Un contratto di sistema che riporta la moneta della rete (ZK Stack 0x...800a, Mantle 0xdead...0000) non si aggiunge
        NodoPubblicoDefi.Configurazione zk = new NodoPubblicoDefi.Configurazione("ABSTRACT", List.of("x"), List.of("x"), List.of(),
                List.of(USDC), List.of(), List.of(), 0, List.of(NodoPubblicoDefi.Scansione.ETH_ZK), Map.of(), true);
        List<NodoPubblicoDefi.InfoToken> s = NodoPubblicoDefi.LeggiToken(zk, c, W, List.of(NodoPubblicoDefi.Scansione.ETH_ZK), Set.of());
        assertTrue(s.get(0).scarto().contains("contratto di sistema"), s.get(0).scarto());
    }

    @Test
    void gliIndirizziSiLeggonoDalTesto() {
        String a = "0x" + "Ab".repeat(20);
        String testo = "  " + a + "  \nriga senza indirizzo\n\nanche " + a.toLowerCase() + " ripetuto\n0x" + "1".repeat(41);
        assertEquals(List.of(a.toLowerCase()), NodoPubblicoDefi.IndirizziDaTesto(testo));
        assertEquals(List.of("riga senza indirizzo", "0x" + "1".repeat(41)), NodoPubblicoDefi.RigheSenzaIndirizzo(testo));
    }

    @Test
    void unTokenArrivatoDopoLUltimoBloccoAUnWalletFermoSiTrova() {
        Catena c = new Catena(100_000);
        Tx air = c.tx(60_000, "0xair60", X, AIR);
        air.logs.add(Log(AIR, NodoPubblicoDefi.TOPIC_TRANSFER, X, W, BigInteger.valueOf(100), "0xair60"));
        c.saldo(AIR, 60_000, BigInteger.valueOf(100));
        Tx invio = c.tx(70_000, "0xinvio70", W, X);
        invio.value = BigInteger.ONE;
        Set<String> noti = new LinkedHashSet<>(CONF.tokenNoti());

        //il buco: ne' la sola ricerca fino all'ultimo blocco ne' lo scaricamento normale vedono l'airdrop
        assertEquals(0, new NodoPubblicoDefi.Scansione(CONF, c, W, null, null, 0).EseguiToken(40_000, List.of(AIR), noti).tokentx().length());
        assertEquals(0, new NodoPubblicoDefi.Scansione(CONF, c, W, null, null, 0).Esegui(40_001, noti).tokentx().length());

        NodoPubblicoDefi.Esito e = NodoPubblicoDefi.CercaToken(CONF, c, W, List.of(AIR), 40_000, null, null, 0,
                Set.of(), Set.of(), Set.of());

        assertTrue(e.completo(), String.join("\n", e.avvisi()));
        assertEquals(1, Righe(e.tokentx(), "0xair60").size());
        assertEquals(1, Righe(e.txlist(), "0xinvio70").size(), "la seconda parte legge anche nonce e moneta della rete");
    }

    @Test
    void unWalletMaiScaricatoFaSoloLoScaricamentoNormaleSeguendoIlToken() {
        Catena c = new Catena(100_000);
        Tx air = c.tx(30_000, "0xair30", X, AIR);
        air.logs.add(Log(AIR, NodoPubblicoDefi.TOPIC_TRANSFER, X, W, BigInteger.valueOf(100), "0xair30"));
        c.saldo(AIR, 30_000, BigInteger.valueOf(100));

        NodoPubblicoDefi.Esito e = NodoPubblicoDefi.CercaToken(CONF, c, W, List.of(AIR), 0, null, null, 0,
                Set.of(), Set.of(), Set.of());

        assertTrue(e.completo(), String.join("\n", e.avvisi()));
        assertEquals(1, Righe(e.tokentx(), "0xair30").size());
    }

    @Test
    void seUnaParteNonECompletaNonEsceNulla() {
        Catena c = new Catena(100_000);
        Tx air = c.tx(30_000, "0xair30", X, AIR);
        air.logs.add(Log(AIR, NodoPubblicoDefi.TOPIC_TRANSFER, X, W, BigInteger.valueOf(100), "0xair30"));
        c.saldo(AIR, 30_000, BigInteger.valueOf(100));
        c.codice = "0xef0100" + "11".repeat(20); //la seconda parte rifiuta il wallet con codice

        NodoPubblicoDefi.Esito e = NodoPubblicoDefi.CercaToken(CONF, c, W, List.of(AIR), 40_000, null, null, 0,
                Set.of(), Set.of(), Set.of());

        assertFalse(e.completo());
    }

    /**
     * HyperEVM: HYPE e token arrivati da HyperCore sono transazioni di sistema, fuori dalle transazioni del blocco e da
     * eth_getLogs. Senza leggerle il HYPE restava un residuo senza transazione e il token sembrava ribasarsi.
     */
    @Test
    void hyperEvmLeTransazioniDiSistemaPortanoHypeEToken() {
        String sistemaHype = "0x2222222222222222222222222222222222222222";
        String sistemaToken = "0x2000000000000000000000000000000000000000";
        Catena c = new Catena(10_000);
        //HYPE da HyperCore, nessuna transazione del wallet nel blocco
        c.sistema(1_000, "0xsishype", sistemaHype, W, ETH, "0x");
        //USDC da HyperCore: transfer(W, 7 USDC) chiamato dall'indirizzo di sistema sul contratto del token
        String transfer = "0xa9059cbb" + Trans_XLayer.Parola(W) + Trans_XLayer.Parola(Long.toHexString(7_000_000));
        c.sistema(2_000, "0xsisusdc", sistemaToken, USDC, BigInteger.ZERO, transfer);
        c.saldo(USDC, 2_000, BigInteger.valueOf(7_000_000));
        //nello stesso blocco una transazione di sistema per un altro wallet, che non deve entrare
        c.sistema(2_000, "0xsisaltro", sistemaToken, USDC, BigInteger.ZERO,
                "0xa9059cbb" + Trans_XLayer.Parola(X) + Trans_XLayer.Parola(Long.toHexString(3_000_000)));
        //USDC da HyperCore come succede davvero: il sistema chiama transfer(W, 4 USDC) su un contratto intermedio, che gira
        //al wallet l'USDC vero (il saldo del contratto intermedio nel wallet non cambia)
        String intermedio = "0x6b9e000000000000000000000000000000000000";
        c.sistema(2_500, "0xsisintermedio", sistemaToken, intermedio, BigInteger.ZERO,
                "0xa9059cbb" + Trans_XLayer.Parola(W) + Trans_XLayer.Parola(Long.toHexString(4_000_000)));
        c.saldo(USDC, 2_500, BigInteger.valueOf(11_000_000));
        //un trasferimento di sistema di un token che il saldo non conferma: avviso, nessuna riga
        c.sistema(2_700, "0xsisnulla", sistemaToken, intermedio, BigInteger.ZERO,
                "0xa9059cbb" + Trans_XLayer.Parola(W) + Trans_XLayer.Parola(Long.toHexString(9)));
        c.sistema(2_700, "0xsishype2", sistemaHype, W, BigInteger.ONE, "0x");
        //il wallet rimanda mezzo HYPE a HyperCore con una transazione normale
        Tx ritorno = c.tx(3_000, "0xritorno", W, sistemaHype);
        ritorno.value = ETH.divide(BigInteger.TWO);
        //alcuni nodi mettono le transazioni di sistema anche nel blocco, gas a zero e un altro hash, con i loro log
        Tx copiaHype = c.tx(1_000, "0xcopiahype", sistemaHype, W);
        copiaHype.value = ETH;
        copiaHype.copiaDiSistema = true;
        Tx copiaUsdc = c.tx(2_000, "0xcopiausdc", sistemaToken, USDC);
        copiaUsdc.copiaDiSistema = true;
        copiaUsdc.logs.add(Log(USDC, NodoPubblicoDefi.TOPIC_TRANSFER, sistemaToken, W, BigInteger.valueOf(7_000_000), "0xcopiausdc"));

        //il wallet manda USDC a HyperCore: il contratto intermedio emette anche un suo Transfer, che non e' un token
        Tx versoCore = c.tx(3_500, "0xversocore", W, intermedio);
        versoCore.logs.add(Log(USDC, NodoPubblicoDefi.TOPIC_TRANSFER, W, intermedio, BigInteger.valueOf(1_000_000), "0xversocore"));
        versoCore.logs.add(Log(intermedio, NodoPubblicoDefi.TOPIC_TRANSFER, W, sistemaToken, BigInteger.valueOf(1_000_000_000_000L), "0xversocore"));
        c.saldo(USDC, 3_500, BigInteger.valueOf(10_000_000));
        NodoPubblicoDefi.Configurazione hyper = new NodoPubblicoDefi.Configurazione("HYPEREVM", List.of("x"), List.of("x"),
                List.of(), List.of(USDC), List.of(), List.of("y"), 0, List.of(intermedio));
        NodoPubblicoDefi.Esito e = new NodoPubblicoDefi.Scansione(hyper, c, W, null, null, 0).Esegui(2, Set.of(USDC));
        assertTrue(e.completo(), e.avvisi().toString());
        assertEquals(1, e.avvisi().size(), "solo l'avviso del token non individuato: " + e.avvisi());
        assertTrue(e.avvisi().get(0).contains("0xsisnulla"), e.avvisi().toString());
        List<JSONObject> intermedioRighe = Righe(e.tokentx(), "0xsisintermedio");
        assertEquals(1, intermedioRighe.size());
        assertEquals(USDC, intermedioRighe.get(0).getString("contractAddress"), "il token e' l'USDC che arriva, non il contratto chiamato");
        assertEquals(intermedio, intermedioRighe.get(0).getString("from"));
        assertEquals("4000000", intermedioRighe.get(0).getString("value"));
        assertTrue(Righe(e.tokentx(), "0xsisnulla").isEmpty());
        List<JSONObject> righeVersoCore = Righe(e.tokentx(), "0xversocore");
        assertEquals(1, righeVersoCore.size(), "solo l'USDC: il Transfer del contratto intermedio si ignora");
        assertEquals(USDC, righeVersoCore.get(0).getString("contractAddress"));
        List<JSONObject> hype = Righe(e.txlist(), "0xsishype");
        assertEquals(1, hype.size());
        assertEquals(sistemaHype, hype.get(0).getString("from"));
        assertEquals(W, hype.get(0).getString("to"));
        assertEquals(ETH.toString(), hype.get(0).getString("value"));
        assertEquals("0", hype.get(0).getString("commissioneWei"));
        List<JSONObject> usdc = Righe(e.tokentx(), "0xsisusdc");
        assertEquals(1, usdc.size());
        assertEquals("7000000", usdc.get(0).getString("value"));
        assertEquals(W, usdc.get(0).getString("to"));
        assertEquals(USDC, usdc.get(0).getString("contractAddress"));
        assertTrue(Righe(e.tokentx(), "0xsisaltro").isEmpty(), "un trasferimento di sistema per un altro wallet");
        assertEquals(1, Righe(e.txlist(), "0xritorno").size());
        assertTrue(Righe(e.txlistinternal(), "0xsishype").isEmpty(), "il HYPE di sistema non e' moneta interna");
        assertTrue(Righe(e.txlist(), "0xcopiahype").isEmpty() && Righe(e.tokentx(), "0xcopiausdc").isEmpty(),
                "la copia nel blocco, con l'hash del nodo, non entra: vale l'elenco ufficiale");
    }

    /** Sulle altre reti le transazioni di sistema non si chiedono: nessun nodo le da'. */
    @Test
    void senzaNodiDiSistemaNonSiChiedono() {
        Catena c = new Catena(10_000);
        c.sistema(1_000, "0xsishype", "0x2222222222222222222222222222222222222222", W, ETH, "0x");
        c.erroreRicevute = "the method eth_getBlockReceipts does not exist/is not available";
        NodoPubblicoDefi.Esito e = Scansiona(c, Set.of(USDC));
        assertTrue(e.completo(), e.avvisi().toString());
        assertTrue(Righe(e.txlist(), "0xsishype").isEmpty());
        assertTrue(e.avvisi().stream().anyMatch(a -> a.contains("senza una transazione individuata")),
                "senza leggerle il HYPE resta un residuo, con l'avviso: " + e.avvisi());
    }

    /**
     * Robinhood: drpc non ha lo stato del blocco 0 ("First available state is 1"). Col blocco iniziale della rete la prima
     * importazione parte da li', e un saldo gia' presente a quel blocco da' l'avviso come alla genesi.
     */
    @Test
    void unaReteSenzaLoStatoDelBloccoZeroParteDalBloccoIniziale() {
        Catena c = new Catena(10_000);
        c.primoStato = 1;
        c.tx(4_000, "0xinvio", W, X).value = ETH;
        NodoPubblicoDefi.Esito senza = new NodoPubblicoDefi.Scansione(CONF, c, W, null, null, 0).Esegui(1, Set.of(USDC));
        assertFalse(senza.completo(), "dal blocco 0 il nodo non risponde");
        NodoPubblicoDefi.Configurazione daUno = new NodoPubblicoDefi.Configurazione("BASE", List.of("x"), List.of("x"), List.of("x"),
                List.of(USDC), List.of(WETH), List.of(), 1);
        NodoPubblicoDefi.Esito e = new NodoPubblicoDefi.Scansione(daUno, c, W, null, null, 0).Esegui(1, Set.of(USDC));
        assertTrue(e.completo(), String.join("\n", e.avvisi()));
        assertEquals(1, Righe(e.txlist(), "0xinvio").size());
        assertTrue(e.avvisi().stream().anyMatch(a -> a.startsWith("Al blocco 1 (il primo che i nodi pubblici leggono)")), e.avvisi().toString());
    }

    /**
     * D6: alla prima importazione i saldi al primo blocco letto diventano il saldo iniziale, depositi da classificare con l'hash
     * del blocco, compresi i token scoperti dopo nei log. Senza (wallet gia' in archivio) resta l'avviso.
     */
    @Test
    void allaPrimaImportazioneISaldiDelPrimoBloccoSonoIlSaldoIniziale() {
        Catena c = new Catena(10_000);
        c.saldo(USDC, 0, BigInteger.valueOf(3_000_000));
        //NUOVO c'era gia' al blocco 0 e il wallet lo sposta piu' avanti: si scopre dai log e ha anche lui il saldo iniziale
        c.saldo(NUOVO, 0, BigInteger.valueOf(50));
        Tx uscita = c.tx(4_000, "0xuscita", W, ROUTER);
        uscita.logs.add(Log(NUOVO, NodoPubblicoDefi.TOPIC_TRANSFER, W, ROUTER, BigInteger.valueOf(50), "0xuscita"));
        c.saldo(NUOVO, 4_000, BigInteger.ZERO);
        NodoPubblicoDefi.Esito e = new NodoPubblicoDefi.Scansione(CONF, c, W, null, null, 0).ConSaldoIniziale(true)
                .Esegui(1, new LinkedHashSet<>(CONF.tokenNoti()));
        assertTrue(e.completo(), String.join("\n", e.avvisi()));
        String hash = Catena.HashBlocco(0);
        List<JSONObject> moneta = Righe(e.txlist(), hash);
        assertEquals(1, moneta.size());
        assertEquals(ETH.multiply(BigInteger.TEN).toString(), moneta.get(0).getString("value"));
        assertEquals(W, moneta.get(0).getString("to"));
        assertEquals("1", moneta.get(0).getString(NodoPubblicoDefi.CAMPO_SALDO_INIZIALE));
        assertEquals("0", moneta.get(0).getString("commissioneWei"));
        List<JSONObject> token = Righe(e.tokentx(), hash);
        assertEquals(java.util.Set.of(USDC, NUOVO), new java.util.HashSet<>(token.stream().map(r -> r.getString("contractAddress")).toList()));
        for (JSONObject r : token) assertEquals("1", r.getString(NodoPubblicoDefi.CAMPO_SALDO_INIZIALE));
        assertEquals(1, Righe(e.tokentx(), "0xuscita").size(), "il movimento dopo si legge come sempre");
        assertTrue(e.avvisi().stream().anyMatch(a -> a.contains("importati come saldo iniziale, da classificare")), e.avvisi().toString());
        assertFalse(e.avvisi().stream().anyMatch(a -> a.contains("non importati")), e.avvisi().toString());
    }

    /** Un archivio che finisce prima del primo blocco letto dai nodi: il tratto in mezzo non si legge e lo dice un avviso. */
    @Test
    void ilTrattoPrimaDelBloccoInizialeNonSparisceInSilenzio() {
        Catena c = new Catena(10_000);
        c.tx(4_000, "0xinvio", W, X).value = ETH;
        NodoPubblicoDefi.Configurazione daCento = new NodoPubblicoDefi.Configurazione("BASE", List.of("x"), List.of("x"), List.of("x"),
                List.of(USDC), List.of(WETH), List.of(), 100);
        NodoPubblicoDefi.Esito e = new NodoPubblicoDefi.Scansione(daCento, c, W, null, null, 0).Esegui(50, Set.of(USDC));
        assertTrue(e.completo(), String.join("\n", e.avvisi()));
        assertTrue(e.avvisi().stream().anyMatch(a -> a.startsWith("I movimenti dal blocco 50 al blocco 100")), e.avvisi().toString());
        assertEquals(1, Righe(e.txlist(), "0xinvio").size());
    }

    /**
     * Un nodo sotto carico risponde a una lettura storica con un saldo sbagliato (HyperEVM): il saldo compare e sparisce in due
     * blocchi di fila. La rilettura con eth_getBalance lo smentisce: nessun avviso di moneta senza transazione.
     */
    @Test
    void unSaldoSbagliatoDelNodoSiSmentisceRileggendo() {
        Catena c = new Catena(10_000);
        c.tx(4_000, "0xinvio", W, X).value = ETH;
        c.multicallFalso.put(6_000L, ETH.multiply(BigInteger.valueOf(42)));
        NodoPubblicoDefi.Esito e = Scansiona(c, Set.of(USDC));
        assertTrue(e.completo(), String.join("\n", e.avvisi()));
        assertTrue(e.avvisi().isEmpty(), e.avvisi().toString());
        assertEquals(1, e.txlist().length());
        assertEquals(0, e.txlistinternal().length());
    }

    /**
     * Il contrario: e' la rilettura con eth_getBalance a sbagliare, su un blocco con moneta interna vera. Decide una terza lettura
     * dallo stato, che concorda con la prima: la moneta interna resta.
     */
    @Test
    void unaRiletturaSbagliataNonCancellaLaMonetaInterna() {
        Catena c = new Catena(10_000);
        Tx svolge = c.tx(4_000, "0xsvolge", W, WETH);
        svolge.interno = ETH.divide(BigInteger.TWO);
        //eth_getBalance al blocco 4000 risponde col saldo di prima: la rilettura direbbe "nessun cambio"
        c.getBalanceFalso.put(4_000L, c.eth(3_999));
        NodoPubblicoDefi.Esito e = Scansiona(c, Set.of(USDC));
        assertTrue(e.completo(), String.join("\n", e.avvisi()));
        List<JSONObject> interne = Righe(e.txlistinternal(), "0xsvolge");
        assertEquals(1, interne.size(), e.avvisi().toString());
        assertEquals(ETH.divide(BigInteger.TWO).toString(), interne.get(0).getString("value"));
    }

    /** Tre letture diverse: il wallet non si importa, con l'avviso. */
    @Test
    void treLettureDiverseFermanoIlWallet() {
        Catena c = new Catena(10_000);
        Tx svolge = c.tx(4_000, "0xsvolge", W, WETH);
        svolge.interno = ETH.divide(BigInteger.TWO);
        c.getBalanceFalso.put(4_000L, c.eth(3_999));
        c.multicallFalso.put(4_000L, ETH.multiply(BigInteger.valueOf(99)));
        NodoPubblicoDefi.Esito e = Scansiona(c, Set.of(USDC));
        assertFalse(e.completo(), "meglio niente che una riga sbagliata");
        assertTrue(e.avvisi().stream().anyMatch(a -> a.contains("saldo diverso a ogni lettura")), e.avvisi().toString());
    }
}
