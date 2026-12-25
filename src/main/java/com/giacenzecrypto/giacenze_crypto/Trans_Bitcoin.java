/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.giacenzecrypto.giacenze_crypto;

import java.awt.Component;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.TimeUnit;
import okhttp3.*;
import org.json.*;

/**
 *
 * @author luca.passelli
 */
public class Trans_Bitcoin {

    //mempool.space: indirizzo in config/varie/IndirizziServizi.json
    private static final String UNISAT_API  = "https://open-api.unisat.io";
    private static final int    UNISAT_PAGE = 100;

    private static final OkHttpClient httpClient = new OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build();
    /** {@code false} se l'ultima lettura si è fermata, o se una risposta non è arrivata: le pagine mancanti si saltano senza un avviso. */
    static volatile boolean LetturaCompleta = false;
    private static volatile boolean erroreLettura = false;

    // Numero massimo di indirizzi consecutivi non usati prima di fermare la scansione (BIP44 gap limit)
    static final int GAP_LIMIT = 20;
    //Il log verboso è ora governato da VarCondivise.LogJsonDefi (checkbox in Opzioni -> Varie).

    enum ExtKeyType {
        XPUB,  // P2PKH - indirizzi legacy (1xxx)
        YPUB,  // P2SH-P2WPKH - indirizzi SegWit compatibili (3xxx)
        ZPUB   // P2WPKH - indirizzi native SegWit (bc1q...)
    }

    /**
     * Ritorna true se la stringa è una chiave pubblica estesa (xpub/ypub/zpub/tpub).
     */
    public static boolean isExtendedKey(String key) {
        if (key == null) return false;
        String k = key.trim().toLowerCase();
        return k.startsWith("xpub") || k.startsWith("ypub") || k.startsWith("zpub") || k.startsWith("tpub");
    }

    private static ExtKeyType detectKeyType(String extKey) {
        String lower = extKey.trim().toLowerCase();
        if (lower.startsWith("ypub")) return ExtKeyType.YPUB;
        if (lower.startsWith("zpub")) return ExtKeyType.ZPUB;
        return ExtKeyType.XPUB; // xpub o tpub
    }

    /**
     * Genera l'indirizzo Bitcoin dal chiave derivata, in base al tipo di chiave estesa.
     */
    private static String addressFromKey(IndirizziBitcoin.ChiaveEstesa key, ExtKeyType type) {
        switch (type) {
            case YPUB:
                // P2SH-P2WPKH (BIP49): P2WPKH output script wrapped in P2SH
                return key.Indirizzo(IndirizziBitcoin.Formato.P2SH_P2WPKH);
            case ZPUB:
                // P2WPKH native SegWit (BIP84)
                return key.Indirizzo(IndirizziBitcoin.Formato.P2WPKH);
            default:
                // P2PKH legacy (BIP44)
                return key.Indirizzo(IndirizziBitcoin.Formato.P2PKH);
        }
    }

    /**
     * Deriva tutti gli indirizzi Bitcoin usati da una chiave estesa xpub/ypub/zpub.
     * Usa il gap limit BIP44 (GAP_LIMIT indirizzi consecutivi non usati = stop).
     * Scansiona sia la catena esterna (m/0/n) che quella di cambio (m/1/n).
     */
    public static Set<String> deriveUsedAddresses(String extKey, Download progressb) throws Exception {
        ExtKeyType keyType = detectKeyType(extKey);
        //xpub, ypub e zpub hanno la stessa chiave e lo stesso chain code: il prefisso decide solo il
        //formato dell'indirizzo (una tpub di testnet viene rifiutata)
        IndirizziBitcoin.ChiaveEstesa masterKey = IndirizziBitcoin.ChiaveEstesa.Leggi(extKey);

        Set<String> usedAddresses = new LinkedHashSet<>();
        String keyPrefix = extKey.substring(0, Math.min(12, extKey.length()));

        System.out.println("[BTC] Inizio derivazione indirizzi da chiave " + keyPrefix + "... (tipo: " + keyType + ", gap limit: " + GAP_LIMIT + ")");

        for (int chain = 0; chain <= 1; chain++) {
            IndirizziBitcoin.ChiaveEstesa chainKey = masterKey.Figlia(chain);
            int consecutiveUnused = 0;
            String chainLabel = (chain == 0) ? "esterna" : "cambio";
            System.out.println("[BTC] Scansione catena " + chainLabel + " (m/" + chain + "/n)...");

            for (int idx = 0; consecutiveUnused < GAP_LIMIT; idx++) {
                if (progressb != null && progressb.FineThread()) break;

                IndirizziBitcoin.ChiaveEstesa childKey = chainKey.Figlia(idx);
                String address = addressFromKey(childKey, keyType);

                String chainLabelShort = (chain == 0) ? "ext" : "chg";
                if (progressb != null) {
                    progressb.SetLabel("[BTC] Scansione " + chainLabelShort + " #" + idx + ": " + abbreviate(address));
                }
                if (VarCondivise.LogJsonDefi) {
                    System.out.println("[BTC]   m/" + chain + "/" + idx + " -> " + address);
                }

                int txCount = getAddressTxCount(address);
                if (txCount > 0) {
                    usedAddresses.add(address);
                    consecutiveUnused = 0;
                    System.out.println("[BTC]   Trovato m/" + chain + "/" + idx + ": " + address + " (" + txCount + " tx)");
                } else {
                    consecutiveUnused++;
                    if (VarCondivise.LogJsonDefi) {
                        System.out.println("[BTC]   Vuoto  m/" + chain + "/" + idx + " (gap " + consecutiveUnused + "/" + GAP_LIMIT + ")");
                    }
                }
                Thread.sleep(120); // rispetta il rate limit di mempool.space
            }
            System.out.println("[BTC] Catena " + chainLabel + " completata — " + usedAddresses.size() + " indirizzi usati finora.");
        }
        System.out.println("[BTC] Derivazione completata: " + usedAddresses.size() + " indirizzi usati per " + keyPrefix + "...");
        return usedAddresses;
    }

    private static String abbreviate(String s) {
        if (s == null || s.length() <= 20) return s;
        return s.substring(0, 10) + "…" + s.substring(s.length() - 6);
    }

    /**
     * Altezza del blocco della transazione {@code txid}, {@code -1} se mempool.space non la conosce o non è ancora
     * confermata: l'importazione di una transazione singola ({@link ImportaTransazioneSingola}) riparte da lì.
     */
    static long BloccoDiTransazione(String txid) throws IOException {
        if (Funzioni.ReteDisabilitataPerTest) throw new IOException("rete disabilitata nei test");
        Request request = new Request.Builder().url(IndirizziServizi.Url(IndirizziServizi.MEMPOOL) + "/tx/" + txid).get().build();
        try (Response response = httpClient.newCall(request).execute()) {
            String corpo = response.body() == null ? "" : response.body().string();
            if (response.code() == 404 || response.code() == 400) return -1;
            if (!response.isSuccessful()) throw new IOException("HTTP " + response.code() + " da mempool.space");
            JSONObject stato = new JSONObject(corpo).optJSONObject("status");
            return stato != null && stato.optBoolean("confirmed") ? stato.optLong("block_height", -1) : -1;
        }
    }

    /**
     * Interroga l'API mempool.space per ottenere il numero di transazioni di un indirizzo.
     */
    private static int getAddressTxCount(String address) {
        String url = IndirizziServizi.Url(IndirizziServizi.MEMPOOL) + "/address/" + address;
        Request request = new Request.Builder().url(url).get().build();
        try (Response response = httpClient.newCall(request).execute()) {
            if (response.body() != null) {
                String json = response.body().string();
                if (VarCondivise.LogJsonDefi) {
                    System.out.println(json);
                }
                if (json != null && json.startsWith("{")) {
                    JSONObject obj = new JSONObject(json);
                    JSONObject stats = obj.optJSONObject("chain_stats");
                    if (stats != null) return stats.optInt("tx_count", 0);
                }
            }
            erroreLettura = true;
        } catch (Exception e) {
            erroreLettura = true;
            System.err.println("[BTC] Errore stats " + address + ": " + e.getMessage());
        }
        return 0;
    }

    /**
     * Scarica le transazioni confermate di un singolo indirizzo da mempool.space,
     * partendo dal blocco fromBlock in avanti (le transazioni vengono restituite
     * dalla più recente alla più vecchia, ci si ferma quando si trovano transazioni
     * precedenti a fromBlock).
     */
    private static List<JSONObject> fetchAddressTxs(String address, int fromBlock) throws IOException, InterruptedException {
        List<JSONObject> collected = new ArrayList<>();
        String lastTxId = null;
        boolean hasMore = true;

        while (hasMore) {
            String url = IndirizziServizi.Url(IndirizziServizi.MEMPOOL) + "/address/" + address + "/txs/chain";
            if (lastTxId != null) url += "/" + lastTxId;

            Request request = new Request.Builder().url(url).get().build();
            JSONArray page = null;
            try (Response response = httpClient.newCall(request).execute()) {
                if (response.body() != null) {
                    String json = response.body().string();
                    if (VarCondivise.LogJsonDefi) {
                        System.out.println(json);
                    }
                    //Come per gli explorer EVM, la risposta entra nel documento di origine dello scarico
                    DocumentiFonte.AggiungiRispostaWeb(Importazioni.DocumentoFonteCorrente, url, json);
                    if (Funzioni.isValidJSONArray(json)) {
                        page = new JSONArray(json);
                    }
                }
            }

            if (page == null) erroreLettura = true;
            if (page == null || page.length() == 0) break;

            boolean reachedOld = false;
            for (int i = 0; i < page.length(); i++) {
                JSONObject tx = page.getJSONObject(i);
                JSONObject status = tx.optJSONObject("status");
                if (status == null || !status.optBoolean("confirmed", false)) continue;
                int blockHeight = status.optInt("block_height", 0);
                if (blockHeight < fromBlock) {
                    reachedOld = true;
                    break;
                }
                collected.add(tx);
            }

            if (reachedOld || page.length() < 25) {
                hasMore = false;
            } else {
                lastTxId = page.getJSONObject(page.length() - 1).optString("txid", null);
                if (lastTxId == null || lastTxId.isEmpty()) hasMore = false;
            }
            Thread.sleep(150);
        }
        return collected;
    }

    /**
     * Converte satoshi in BTC come BigDecimal.
     */
    private static BigDecimal satsToDecimal(long sats) {
        return BigDecimal.valueOf(sats).scaleByPowerOfTen(-8).stripTrailingZeros();
    }

    /**
     * Cosa una transazione significa per un certo insieme di indirizzi: quanti satoshi escono dai nostri
     * input, quanti rientrano sui nostri output, la commissione e la prima controparte esterna.
     * <p>E' separata dalla costruzione del movimento perche' serve anche a confrontare la stessa
     * transazione letta con due insiemi diversi (vedi {@link WalletBtcMultiIndirizzo}): due analisi
     * uguali producono lo stesso movimento, quindi la transazione non va toccata.
     */
    record Analisi(boolean Coinbase, long InviatiSats, long RicevutiSats, long FeeSats, String Controparte) {
        /**
         * Nessuna uscita netta verso l'esterno: per il wallet la transazione e' solo la commissione di un
         * trasferimento fra indirizzi propri. {@link #parseTransaction} la restituisce senza monete e
         * lo scarico la scarta.
         */
        boolean SoloCommissione() {
            return !Coinbase && InviatiSats > 0 && InviatiSats - RicevutiSats - FeeSats <= 0;
        }
    }

    /**
     * Analizza una transazione mempool.space rispetto agli indirizzi del wallet.
     * @return {@code null} se la transazione non coinvolge nessuno degli indirizzi
     */
    static Analisi analizza(JSONObject tx, Set<String> ourAddresses) {
        boolean isCoinbase = false;
        long sentSats = 0;     // satoshi in uscita da nostri indirizzi (input)
        long receivedSats = 0; // satoshi in entrata su nostri indirizzi (output)
        String counterparty = "";

        JSONArray vin = tx.optJSONArray("vin");
        if (vin != null) {
            for (int i = 0; i < vin.length(); i++) {
                JSONObject inp = vin.getJSONObject(i);
                if (inp.optBoolean("is_coinbase", false)) {
                    isCoinbase = true;
                    continue;
                }
                JSONObject prevout = inp.optJSONObject("prevout");
                if (prevout != null) {
                    String addr = prevout.optString("scriptpubkey_address", "");
                    if (ourAddresses.contains(addr)) {
                        sentSats += prevout.optLong("value", 0);
                    }
                }
            }
        }

        JSONArray vout = tx.optJSONArray("vout");
        if (vout != null) {
            for (int i = 0; i < vout.length(); i++) {
                JSONObject out = vout.getJSONObject(i);
                String addr = out.optString("scriptpubkey_address", "");
                if (ourAddresses.contains(addr)) {
                    receivedSats += out.optLong("value", 0);
                } else if (counterparty.isEmpty() && !addr.isEmpty()) {
                    // Prima controparte esterna trovata negli output
                    counterparty = addr;
                }
            }
        }

        // Se non trovato negli output, cerca la controparte negli input
        if (counterparty.isEmpty() && vin != null) {
            for (int i = 0; i < vin.length(); i++) {
                JSONObject inp = vin.getJSONObject(i);
                if (inp.optBoolean("is_coinbase", false)) continue;
                JSONObject prevout = inp.optJSONObject("prevout");
                if (prevout != null) {
                    String addr = prevout.optString("scriptpubkey_address", "");
                    if (!addr.isEmpty() && !ourAddresses.contains(addr)) {
                        counterparty = addr;
                        break;
                    }
                }
            }
        }

        // Scarta le transazioni che non coinvolgono i nostri indirizzi
        if (receivedSats == 0 && sentSats == 0 && !isCoinbase) return null;

        return new Analisi(isCoinbase, sentSats, receivedSats, tx.optLong("fee", 0), counterparty);
    }

    /**
     * Converte una singola transazione Bitcoin (JSON da mempool.space) in TransazioneDefi.
     * ourAddresses: tutti gli indirizzi appartenenti al wallet (derivati o singolo indirizzo).
     * walletEntry: chiave xpub, indirizzo singolo o nome del wallet multi-indirizzo (senza il suffisso "(BTC)").
     */
    static TransazioneDefi parseTransaction(JSONObject tx, String walletEntry, Set<String> ourAddresses) {
        Analisi a = analizza(tx, ourAddresses);
        if (a == null) return null;

        String txid = tx.optString("txid", "N/A");
        JSONObject status = tx.optJSONObject("status");
        long blockTime = (status != null) ? status.optLong("block_time", 0) : 0;
        int blockHeight = (status != null) ? status.optInt("block_height", 0) : 0;
        boolean isCoinbase = a.Coinbase();
        long sentSats = a.InviatiSats();
        long receivedSats = a.RicevutiSats();
        long feeSats = a.FeeSats();
        String counterparty = a.Controparte();

        TransazioneDefi trans = new TransazioneDefi();
        trans.Rete = "BTC";
        trans.Wallet = walletEntry;
        trans.HashTransazione = txid;
        trans.Blocco = String.valueOf(blockHeight);
        trans.DataOra = FunzioniDate.ConvertiDatadaLongAlSecondo(blockTime * 1000);
        trans.TimeStamp = String.valueOf(blockTime);
        trans.MonetaCommissioni = "BTC";
        trans.TransazioneOK = true;
        trans.TipoTransazione = isCoinbase ? "Coinbase" : "Transfer";

        if (isCoinbase) {
            // Ricompensa di mining: deposito BTC
            BigDecimal btcAmount = satsToDecimal(receivedSats);
            trans.InserisciMonete("BTC", "BTC", "BTC", counterparty, btcAmount.toPlainString(), "Crypto");

        } else if (sentSats > 0) {
            // Abbiamo speso degli input
            // Valore netto inviato all'esterno = speso - cambio ricevuto - commissione
            long actualSent = sentSats - receivedSats - feeSats;
            BigDecimal btcFee = satsToDecimal(feeSats);

            if (actualSent > 0) {
                // Pagamento a indirizzo esterno + commissione separata
                BigDecimal btcSent = satsToDecimal(actualSent);
                trans.InserisciMonete("BTC", "BTC", "BTC", counterparty, "-" + btcSent.toPlainString(), "Crypto");
                trans.QtaCommissioni = "-" + btcFee.toPlainString();
            } else {
                // Auto-consolidazione (solo fee, nessuna uscita netta all'esterno)
                trans.QtaCommissioni = "-" + btcFee.toPlainString();
            }
        } else {
            // Ricezione pura (sentSats == 0): deposito
            BigDecimal btcAmount = satsToDecimal(receivedSats);
            trans.InserisciMonete("BTC", "BTC", "BTC", counterparty, btcAmount.toPlainString(), "Crypto");
        }

        if (VarCondivise.LogJsonDefi) {
            System.out.println("[BTC] " + txid.substring(0, 12) + "... block=" + blockHeight
                    + " sent=" + sentSats + " received=" + receivedSats + " fee=" + feeSats);
        }

        return trans;
    }

    /**
     * Punto di ingresso principale: scarica e analizza tutte le transazioni Bitcoin
     * per un wallet (indirizzo singolo o chiave estesa xpub/ypub/zpub).
     *
     * @param walletEntry indirizzo singolo oppure chiave estesa (xpub/ypub/zpub)
     * @param fromBlock   blocco da cui partire (incluso); passare 1 per la prima importazione
     * @param ccc         componente Swing per dialoghi
     * @param progressb   finestra di avanzamento
     * @return mappa txKey -> TransazioneDefi
     */
    public static Map<String, TransazioneDefi> fetchAndParseTransactions(
            String walletEntry, int fromBlock, Component ccc, Download progressb) throws InterruptedException {

        LetturaCompleta = false;
        erroreLettura = false;
        Map<String, TransazioneDefi> result = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

        try {
            System.out.println("[BTC] === Importazione wallet: " + walletEntry + " (dal blocco " + fromBlock + ") ===");

            Set<String> addresses = IndirizziDaScansionare(walletEntry, "[BTC]", progressb);

            if (addresses.isEmpty()) {
                System.out.println("[BTC] Nessun indirizzo trovato per " + walletEntry);
                return result;
            }

            System.out.println("[BTC] Totale indirizzi da scansionare: " + addresses.size());

            // Scarica tutte le transazioni (deduplicate per txid)
            Map<String, JSONObject> txById = new LinkedHashMap<>();
            int addrDone = 0;
            for (String addr : addresses) {
                if (progressb.FineThread()) return result;
                addrDone++;
                progressb.SetLabel("[BTC] Scaricamento " + addrDone + "/" + addresses.size()
                        + ": " + abbreviate(addr));
                System.out.println("[BTC] Scaricamento tx indirizzo " + addrDone + "/" + addresses.size() + ": " + addr);

                List<JSONObject> addrTxs = fetchAddressTxs(addr, fromBlock);
                System.out.println("[BTC]   -> " + addrTxs.size() + " transazioni trovate");
                for (JSONObject tx : addrTxs) {
                    String txid = tx.optString("txid");
                    txById.putIfAbsent(txid, tx);
                }
                Thread.sleep(120);
            }

            // Ordina le transazioni per altezza di blocco crescente
            List<JSONObject> sorted = new ArrayList<>(txById.values());
            sorted.sort(Comparator.comparingInt(tx -> {
                JSONObject s = ((JSONObject) tx).optJSONObject("status");
                return (s != null) ? s.optInt("block_height", 0) : 0;
            }));

            System.out.println("[BTC] " + sorted.size() + " transazioni uniche da elaborare (deduplicate)");
            progressb.SetLabel("[BTC] Elaborazione " + sorted.size() + " transazioni...");
            progressb.SetMassimo(sorted.size());
            int done = 0;
            int movimentiValidi = 0;

            for (JSONObject tx : sorted) {
                if (progressb.FineThread()) return result;
                TransazioneDefi trans = parseTransaction(tx, walletEntry, addresses);
                if (trans != null && !trans.isEmpty()) {
                    result.put(walletEntry + "." + trans.HashTransazione, trans);
                    movimentiValidi++;
                    if (VarCondivise.LogJsonDefi) {
                        System.out.println("[BTC]   + " + trans.DataOra + " " + trans.TipoTransazione);
                    }
                }
                progressb.SetAvanzamento(++done);
            }

            LetturaCompleta = !erroreLettura;
            System.out.println("[BTC] === Completato: " + movimentiValidi + " movimenti importati su " + sorted.size() + " transazioni ===");

        } catch (InterruptedException ex) {
            throw ex;
        } catch (Exception e) {
            System.err.println("[BTC] Errore importazione: " + e.getMessage());
            LoggerGC.ScriviErrore(e);
        }

        return result;
    }

    // =========================================================================
    //  UNISAT API — BRC-20 e Runes
    // =========================================================================

    /**
     * Valida l'API key di UniSat con una chiamata di prova.
     */
    public static boolean isApiKeyValida(String apiKey) {
        if (apiKey == null || apiKey.isBlank()) return false;
        try {
            Request req = new Request.Builder()
                    .url(UNISAT_API + "/v1/indexer/blockchain/info")
                    .addHeader("Authorization", "Bearer " + apiKey)
                    .build();
            try (Response r = httpClient.newCall(req).execute()) {
                if (!r.isSuccessful()) return false;
                String body = r.body() != null ? r.body().string() : "";
                return new JSONObject(body).optInt("code", -1) == 0;
            }
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Ottiene i ticker BRC-20 per cui un indirizzo ha avuto attività (saldo attuale).
     */
    private static List<String> getBRC20Tickers(String address, String apiKey)
            throws IOException, InterruptedException {
        List<String> tickers = new ArrayList<>();
        int cursor = 0;
        while (true) {
            String url = UNISAT_API + "/v1/indexer/address/" + address
                    + "/brc20/summary?cursor=" + cursor + "&size=100";
            Request req = new Request.Builder()
                    .url(url).addHeader("Authorization", "Bearer " + apiKey).build();
            try (Response r = httpClient.newCall(req).execute()) {
                if (!r.isSuccessful()) { erroreLettura = true; break; }
                String body = r.body() != null ? r.body().string() : "";
                if (VarCondivise.LogJsonDefi) {
                    System.out.println(body);
                }
                if (!body.startsWith("{")) { erroreLettura = true; break; }
                JSONObject json = new JSONObject(body);
                if (json.optInt("code", -1) != 0) { erroreLettura = true; break; }
                JSONObject data = json.optJSONObject("data");
                if (data == null) break;
                JSONArray detail = data.optJSONArray("detail");
                if (detail == null || detail.length() == 0) break;
                for (int i = 0; i < detail.length(); i++) {
                    String t = detail.getJSONObject(i).optString("ticker", "");
                    if (!t.isBlank()) tickers.add(t);
                }
                cursor += detail.length();
                if (cursor >= data.optInt("total", 0)) break;
            }
            Thread.sleep(200);
        }
        return tickers;
    }

    /**
     * Scarica la cronologia BRC-20 per un ticker su un indirizzo.
     * Tipi UniSat: 1=inscribe-mint, 2=inscribe-transfer (preparazione, skip),
     *              3=transfer (invio), 5=transfer-from (ricezione).
     */
    private static Map<String, TransazioneDefi> fetchBRC20HistoryForTicker(
            String address, String ticker, String apiKey, int fromBlock, String walletEntry)
            throws IOException, InterruptedException {

        Map<String, TransazioneDefi> result = new LinkedHashMap<>();
        int cursor = 0;
        boolean done = false;
        String encodedTicker;
        try { encodedTicker = java.net.URLEncoder.encode(ticker, "UTF-8"); }
        catch (Exception e) { encodedTicker = ticker; }

        while (!done) {
            String url = UNISAT_API + "/v1/indexer/address/" + address
                    + "/brc20/" + encodedTicker + "/history?cursor=" + cursor + "&size=" + UNISAT_PAGE;
            Request req = new Request.Builder()
                    .url(url).addHeader("Authorization", "Bearer " + apiKey).build();
            try (Response r = httpClient.newCall(req).execute()) {
                if (!r.isSuccessful()) { erroreLettura = true; break; }
                String body = r.body() != null ? r.body().string() : "";
                if (VarCondivise.LogJsonDefi) {
                    System.out.println(body);
                }
                if (!body.startsWith("{")) { erroreLettura = true; break; }
                JSONObject json = new JSONObject(body);
                if (json.optInt("code", -1) != 0) { erroreLettura = true; break; }
                JSONObject data = json.optJSONObject("data");
                if (data == null) break;
                JSONArray detail = data.optJSONArray("detail");
                if (detail == null || detail.length() == 0) break;

                for (int i = 0; i < detail.length(); i++) {
                    JSONObject item = detail.getJSONObject(i);
                    int blockHeight = item.optInt("height", item.optInt("blockHeight", 0));
                    if (blockHeight > 0 && blockHeight < fromBlock) { done = true; break; }
                    if (!item.optBoolean("valid", true)) continue;

                    int type = item.optInt("type", -1);
                    if (type == 2 || type == 0 || type == -1) continue; // skip deploy e preparazione

                    String txid = item.optString("txid", "");
                    if (txid.isBlank()) continue;
                    String amountStr = item.optString("amount", "0");
                    if (amountStr.isBlank() || amountStr.equals("0")) continue;

                    long timestamp = item.optLong("timestamp", item.optLong("time", 0));
                    String from = item.optString("from", "");
                    String to   = item.optString("to", "");

                    boolean isMint    = (type == 1);
                    boolean isReceive = isMint || (type == 5) || address.equalsIgnoreCase(to);
                    boolean isSend    = (type == 3) || (!isReceive && address.equalsIgnoreCase(from));
                    if (!isReceive && !isSend) continue;

                    String counterparty = isReceive ? from : to;
                    String qty = isSend ? "-" + amountStr : amountStr;
                    String tickerUp = ticker.toUpperCase();

                    TransazioneDefi trans = new TransazioneDefi();
                    trans.Wallet          = walletEntry;
                    trans.HashTransazione = txid;
                    trans.Rete            = "BTC";
                    trans.TransazioneOK   = true;
                    trans.TipoTransazione = isMint ? "Mint" : "Transfer";
                    trans.Blocco          = String.valueOf(blockHeight);
                    trans.DataOra         = timestamp > 0
                            ? FunzioniDate.ConvertiDatadaLongAlSecondo(timestamp * 1000L) : "";
                    trans.TimeStamp       = String.valueOf(timestamp);
                    trans.InserisciMonete(tickerUp, tickerUp, ticker.toLowerCase(), counterparty, qty, "Crypto");

                    result.put(walletEntry + "." + txid + "_brc20_" + ticker.toLowerCase(), trans);
                }

                cursor += detail.length();
                if (cursor >= data.optInt("total", 0) || detail.length() == 0) done = true;
            }
            Thread.sleep(200);
        }
        return result;
    }

    /**
     * Ottiene la lista dei Rune ID con saldo corrente per un indirizzo.
     */
    private static List<JSONObject> getRunesBalances(String address, String apiKey)
            throws IOException, InterruptedException {
        List<JSONObject> runes = new ArrayList<>();
        int cursor = 0;
        while (true) {
            String url = UNISAT_API + "/v1/indexer/address/" + address
                    + "/runes/balance-list?cursor=" + cursor + "&size=100";
            Request req = new Request.Builder()
                    .url(url).addHeader("Authorization", "Bearer " + apiKey).build();
            try (Response r = httpClient.newCall(req).execute()) {
                if (!r.isSuccessful()) { erroreLettura = true; break; }
                String body = r.body() != null ? r.body().string() : "";
                if (VarCondivise.LogJsonDefi) {
                    System.out.println(body);
                }
                if (!body.startsWith("{")) { erroreLettura = true; break; }
                JSONObject json = new JSONObject(body);
                if (json.optInt("code", -1) != 0) { erroreLettura = true; break; }
                JSONObject data = json.optJSONObject("data");
                if (data == null) break;
                JSONArray detail = data.optJSONArray("detail");
                if (detail == null || detail.length() == 0) break;
                for (int i = 0; i < detail.length(); i++) runes.add(detail.getJSONObject(i));
                cursor += detail.length();
                if (cursor >= data.optInt("total", 0)) break;
            }
            Thread.sleep(200);
        }
        return runes;
    }

    /**
     * Scarica la cronologia di uno specifico Rune su un indirizzo.
     * Tipi UniSat: "mint"=entrata da mint, "send"=uscita, "receive"=entrata, "etch"=skip.
     */
    private static Map<String, TransazioneDefi> fetchRunesHistoryForRune(
            String address, String runeid, String runeName, int divisibility,
            String apiKey, int fromBlock, String walletEntry)
            throws IOException, InterruptedException {

        Map<String, TransazioneDefi> result = new LinkedHashMap<>();
        int cursor = 0;
        boolean done = false;
        String encodedRuneid;
        try { encodedRuneid = java.net.URLEncoder.encode(runeid, "UTF-8"); }
        catch (Exception e) { encodedRuneid = runeid.replace(":", "%3A"); }

        // Simbolo senza spazi/bullet per il campo Moneta
        String runeSymbol = runeName.replace("•", "").replace(" ", "");

        while (!done) {
            String url = UNISAT_API + "/v1/indexer/address/" + address
                    + "/runes/" + encodedRuneid + "/history?cursor=" + cursor + "&size=" + UNISAT_PAGE;
            Request req = new Request.Builder()
                    .url(url).addHeader("Authorization", "Bearer " + apiKey).build();
            try (Response r = httpClient.newCall(req).execute()) {
                if (!r.isSuccessful()) { erroreLettura = true; break; }
                String body = r.body() != null ? r.body().string() : "";
                if (VarCondivise.LogJsonDefi) {
                    System.out.println(body);
                }
                if (!body.startsWith("{")) { erroreLettura = true; break; }
                JSONObject json = new JSONObject(body);
                if (json.optInt("code", -1) != 0) { erroreLettura = true; break; }
                JSONObject data = json.optJSONObject("data");
                if (data == null) break;
                JSONArray detail = data.optJSONArray("detail");
                if (detail == null || detail.length() == 0) break;

                for (int i = 0; i < detail.length(); i++) {
                    JSONObject item = detail.getJSONObject(i);
                    int blockHeight = item.optInt("height", item.optInt("blockHeight", 0));
                    if (blockHeight > 0 && blockHeight < fromBlock) { done = true; break; }

                    String txid = item.optString("txid", "");
                    if (txid.isBlank()) continue;
                    String type = item.optString("type", "").toLowerCase();
                    if (type.equals("etch") || type.isBlank()) continue;

                    String amountStr = item.optString("amount", "0");
                    if (amountStr.isBlank() || amountStr.equals("0")) continue;

                    BigDecimal amount;
                    try {
                        amount = new BigDecimal(amountStr);
                        if (divisibility > 0)
                            amount = amount.scaleByPowerOfTen(-divisibility).stripTrailingZeros();
                    } catch (Exception e) { continue; }

                    long timestamp = item.optLong("timestamp", item.optLong("time", 0));
                    String from = item.optString("from", "");
                    String to   = item.optString("to", "");

                    boolean isMint    = type.equals("mint");
                    boolean isReceive = isMint || type.equals("receive") || address.equalsIgnoreCase(to);
                    boolean isSend    = type.equals("send") || (!isReceive && address.equalsIgnoreCase(from));
                    if (!isReceive && !isSend) continue;

                    String counterparty = isReceive ? from : to;
                    String qty = isSend ? "-" + amount.toPlainString() : amount.toPlainString();

                    TransazioneDefi trans = new TransazioneDefi();
                    trans.Wallet          = walletEntry;
                    trans.HashTransazione = txid;
                    trans.Rete            = "BTC";
                    trans.TransazioneOK   = true;
                    trans.TipoTransazione = isMint ? "Mint" : "Transfer";
                    trans.Blocco          = String.valueOf(blockHeight);
                    trans.DataOra         = timestamp > 0
                            ? FunzioniDate.ConvertiDatadaLongAlSecondo(timestamp * 1000L) : "";
                    trans.TimeStamp       = String.valueOf(timestamp);
                    trans.InserisciMonete(runeSymbol, runeName, runeid, counterparty, qty, "Crypto");

                    String safeRuneid = runeid.replace(":", "_");
                    result.put(walletEntry + "." + txid + "_rune_" + safeRuneid, trans);
                }

                cursor += detail.length();
                if (cursor >= data.optInt("total", 0) || detail.length() == 0) done = true;
            }
            Thread.sleep(200);
        }
        return result;
    }

    /**
     * Punto di ingresso con UniSat: BTC da mempool.space (gratuito) + BRC-20 e Runes da UniSat.
     */
    public static Map<String, TransazioneDefi> fetchAndParseTransactionsWithUniSat(
            String walletEntry, int fromBlock, String uniSatApiKey,
            Component ccc, Download progressb) throws InterruptedException {

        LetturaCompleta = false;
        erroreLettura = false;
        Map<String, TransazioneDefi> result = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

        try {
            System.out.println("[BTC+UniSat] === Importazione wallet: " + walletEntry + " (dal blocco " + fromBlock + ") ===");

            Set<String> addresses = IndirizziDaScansionare(walletEntry, "[BTC+UniSat]", progressb);
            if (addresses.isEmpty()) {
                System.out.println("[BTC+UniSat] Nessun indirizzo trovato per " + walletEntry);
                return result;
            }
            System.out.println("[BTC+UniSat] Totale indirizzi da scansionare: " + addresses.size());

            // 1 – Transazioni BTC standard via mempool.space (nessun costo API UniSat)
            System.out.println("[BTC+UniSat] --- FASE 1: transazioni BTC via mempool.space ---");
            progressb.SetLabel("[BTC+UniSat] Scaricamento transazioni BTC da mempool.space...");
            Map<String, JSONObject> txById = new LinkedHashMap<>();
            int addrDone = 0;
            for (String addr : addresses) {
                if (progressb.FineThread()) return result;
                addrDone++;
                progressb.SetLabel("[BTC+UniSat] BTC " + addrDone + "/" + addresses.size()
                        + ": " + abbreviate(addr));
                System.out.println("[BTC+UniSat] Scaricamento BTC " + addrDone + "/" + addresses.size() + ": " + addr);
                List<JSONObject> addrTxs = fetchAddressTxs(addr, fromBlock);
                System.out.println("[BTC+UniSat]   -> " + addrTxs.size() + " transazioni trovate");
                for (JSONObject tx : addrTxs) {
                    txById.putIfAbsent(tx.optString("txid"), tx);
                }
                Thread.sleep(120);
            }
            List<JSONObject> sorted = new ArrayList<>(txById.values());
            sorted.sort(Comparator.comparingInt(tx -> {
                JSONObject s = ((JSONObject) tx).optJSONObject("status");
                return s != null ? s.optInt("block_height", 0) : 0;
            }));
            System.out.println("[BTC+UniSat] " + sorted.size() + " transazioni BTC uniche da elaborare (deduplicate)");
            int btcMovimentiValidi = 0;
            for (JSONObject tx : sorted) {
                if (progressb.FineThread()) return result;
                TransazioneDefi trans = parseTransaction(tx, walletEntry, addresses);
                if (trans != null && !trans.isEmpty()) {
                    result.put(walletEntry + "." + trans.HashTransazione, trans);
                    btcMovimentiValidi++;
                }
            }
            System.out.println("[BTC+UniSat] FASE 1 completata: " + btcMovimentiValidi + " movimenti BTC importati");

            // 2 – BRC-20 e Runes via UniSat per ogni indirizzo derivato
            System.out.println("[BTC+UniSat] --- FASE 2: BRC-20 e Runes via UniSat ---");
            int addrIdx = 0;
            for (String addr : addresses) {
                if (progressb.FineThread()) return result;
                addrIdx++;

                // BRC-20
                progressb.SetLabel("[UniSat] BRC-20 " + addrIdx + "/" + addresses.size()
                        + ": " + abbreviate(addr));
                System.out.println("[UniSat] BRC-20 — ricerca ticker per indirizzo " + addrIdx + "/" + addresses.size() + ": " + addr);
                List<String> tickers = getBRC20Tickers(addr, uniSatApiKey);
                if (tickers.isEmpty()) {
                    System.out.println("[UniSat]   -> Nessun ticker BRC-20 trovato");
                } else {
                    System.out.println("[UniSat]   -> " + tickers.size() + " ticker trovati: " + String.join(", ", tickers));
                    for (String ticker : tickers) {
                        if (progressb.FineThread()) return result;
                        progressb.SetLabel("[UniSat] BRC-20 " + ticker + " su " + abbreviate(addr));
                        System.out.println("[UniSat]   Scaricamento cronologia BRC-20 " + ticker + "...");
                        Map<String, TransazioneDefi> brc20Txs = fetchBRC20HistoryForTicker(addr, ticker, uniSatApiKey, fromBlock, walletEntry);
                        System.out.println("[UniSat]   -> " + brc20Txs.size() + " movimenti BRC-20 " + ticker);
                        result.putAll(brc20Txs);
                        Thread.sleep(200);
                    }
                }

                // Runes
                progressb.SetLabel("[UniSat] Runes " + addrIdx + "/" + addresses.size()
                        + ": " + abbreviate(addr));
                System.out.println("[UniSat] Runes — ricerca per indirizzo " + addrIdx + "/" + addresses.size() + ": " + addr);
                List<JSONObject> runesList = getRunesBalances(addr, uniSatApiKey);
                if (runesList.isEmpty()) {
                    System.out.println("[UniSat]   -> Nessuna Rune trovata");
                } else {
                    System.out.println("[UniSat]   -> " + runesList.size() + " Rune trovate");
                    for (JSONObject runeInfo : runesList) {
                        if (progressb.FineThread()) return result;
                        String runeid   = runeInfo.optString("runeid", "");
                        String runeName = runeInfo.optString("rune", runeInfo.optString("spacedRune", runeid));
                        int    divisi   = runeInfo.optInt("divisibility", 0);
                        if (runeid.isBlank()) continue;
                        progressb.SetLabel("[UniSat] Rune " + runeName + " su " + abbreviate(addr));
                        System.out.println("[UniSat]   Scaricamento cronologia Rune " + runeName + " (" + runeid + ")...");
                        Map<String, TransazioneDefi> runeTxs = fetchRunesHistoryForRune(
                                addr, runeid, runeName, divisi, uniSatApiKey, fromBlock, walletEntry);
                        System.out.println("[UniSat]   -> " + runeTxs.size() + " movimenti Rune " + runeName);
                        result.putAll(runeTxs);
                        Thread.sleep(200);
                    }
                }
            }

            LetturaCompleta = !erroreLettura;
            System.out.println("[BTC+UniSat] === Completato: " + result.size() + " movimenti totali per " + walletEntry + " ===");

        } catch (InterruptedException ex) {
            throw ex;
        } catch (Exception e) {
            System.err.println("[BTC+UniSat] Errore: " + e.getMessage());
            LoggerGC.ScriviErrore(e);
        }
        return result;
    }

    // =========================================================================

    /**
     * Valida un indirizzo Bitcoin singolo o una chiave pubblica estesa (xpub/ypub/zpub/tpub).
     */
    public static boolean isValidBitcoinAddress(String address) {
        if (address == null || address.isBlank()) return false;
        // P2PKH (1...) o P2SH (3...)
        if (address.matches("^[13][1-9A-HJ-NP-Za-km-z]{25,34}$")) return true;
        // Bech32 native SegWit (bc1q...) o Taproot (bc1p...)
        if (address.toLowerCase().matches("^bc1[ac-hj-np-z02-9]{6,87}$")) return true;
        // Chiavi pubbliche estese
        if (address.matches("^[xyzt]pub[1-9A-HJ-NP-Za-km-z]{100,115}$")) return true;
        return false;
    }

    // =========================================================================
    //  WALLET MULTI-INDIRIZZO
    // =========================================================================

    /**
     * Gli indirizzi da scansionare per una voce della lista wallet BTC, che puo' essere di tre tipi:
     * una chiave estesa (indirizzi derivati), un indirizzo singolo, oppure il nome di un wallet
     * multi-indirizzo, i cui indirizzi stanno in {@code WALLET_BTC_INDIRIZZI}.
     * <p>Il nome non puo' essere scambiato per uno degli altri due tipi: {@link #isNomeWalletValido}
     * lo impedisce quando il wallet viene creato.
     */
    static Set<String> IndirizziDaScansionare(String walletEntry, String prefissoLog, Download progressb) throws Exception {
        if (isExtendedKey(walletEntry)) {
            progressb.SetLabel(prefissoLog + " Derivazione indirizzi da chiave estesa...");
            return deriveUsedAddresses(walletEntry, progressb);
        }
        if (!isValidBitcoinAddress(walletEntry)) {
            Set<String> indirizzi = DatabaseH2.Pers_WalletBtcIndirizzi_Leggi(walletEntry);
            System.out.println(prefissoLog + " Wallet multi-indirizzo " + walletEntry + ": " + indirizzi.size() + " indirizzi");
            return indirizzi;
        }
        Set<String> addresses = new LinkedHashSet<>();
        addresses.add(walletEntry);
        System.out.println(prefissoLog + " Indirizzo singolo: " + walletEntry);
        return addresses;
    }

    /**
     * Il nome di un wallet multi-indirizzo finisce nel campo wallet dei movimenti come
     * {@code "Nome (BTC)"} e nella lista wallet separato da {@code ;}, e al momento dello scarico
     * decide da solo che tipo di voce e': per questo non puo' essere un indirizzo, non puo' cominciare
     * come una chiave estesa (basta il prefisso, vedi {@link #isExtendedKey}) e non puo' contenere
     * parentesi o punto e virgola.
     * @return {@code null} se il nome va bene, altrimenti il motivo per cui non va
     */
    public static String isNomeWalletValido(String nome) {
        if (nome == null || nome.isBlank()) return "Il nome del wallet e' vuoto";
        if (isValidBitcoinAddress(nome.trim())) return "Il nome non puo' essere un indirizzo Bitcoin";
        if (isExtendedKey(nome)) return "Il nome non puo' cominciare con xpub, ypub, zpub o tpub";
        if (nome.contains("(") || nome.contains(")") || nome.contains(";"))
            return "Il nome non puo' contenere parentesi o punto e virgola";
        return null;
    }

    /**
     * Cronologia completa (solo transazioni confermate) di un indirizzo, dal primo blocco.
     */
    static List<JSONObject> CronologiaIndirizzo(String address) throws IOException, InterruptedException {
        return fetchAddressTxs(address, 0);
    }

    /**
     * Movimenti BRC-20 e Runes di un singolo indirizzo fino al blocco {@code bloccoMassimo} compreso,
     * attribuiti al wallet {@code walletEntry}. Serve quando un indirizzo entra in un wallet gia'
     * importato: lo scarico incrementale riparte dall'ultimo blocco e sotto quel blocco non tornerebbe
     * mai.
     */
    static Map<String, TransazioneDefi> TokenIndirizzoFinoAlBlocco(String address, String walletEntry,
            int bloccoMassimo, String apiKey, Download progressb) throws IOException, InterruptedException {
        Map<String, TransazioneDefi> tutti = new LinkedHashMap<>();
        for (String ticker : getBRC20Tickers(address, apiKey)) {
            if (progressb != null && progressb.FineThread()) return tutti;
            tutti.putAll(fetchBRC20HistoryForTicker(address, ticker, apiKey, 0, walletEntry));
            Thread.sleep(200);
        }
        for (JSONObject runeInfo : getRunesBalances(address, apiKey)) {
            if (progressb != null && progressb.FineThread()) return tutti;
            String runeid = runeInfo.optString("runeid", "");
            if (runeid.isBlank()) continue;
            String runeName = runeInfo.optString("rune", runeInfo.optString("spacedRune", runeid));
            tutti.putAll(fetchRunesHistoryForRune(address, runeid, runeName,
                    runeInfo.optInt("divisibility", 0), apiKey, 0, walletEntry));
            Thread.sleep(200);
        }
        tutti.values().removeIf(t -> {
            try {
                int b = Integer.parseInt(t.Blocco);
                return b <= 0 || b > bloccoMassimo;
            } catch (NumberFormatException e) {
                return true;
            }
        });
        return tutti;
    }
}
