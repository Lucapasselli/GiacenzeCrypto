package com.giacenzecrypto.giacenze_crypto;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Le chiavi dei servizi che leggono le blockchain e i prezzi, e la loro prova (27/12/2026, B73). Prima una chiave sbagliata e la rete che manca davano lo stesso messaggio, e nessuna delle due si
 * salvava: qui i casi sono distinti ({@link Stato}), e una chiave si salva sempre.
 *
 * <p><b>Una chiave non va mai in un messaggio, nel log o in un'eccezione.</b> Gli indirizzi stanno nel codice e non in un file di configurazione, che si aggiorna da solo: ricevono la chiave
 * dell'utente.</p>
 */
final class VerificaChiaviReti {

    enum Stato { VALIDA, RIFIUTATA, NON_PROVATA }

    /** Un servizio con la sua chiave. */
    enum Servizio {
        ETHERSCAN("ApiKey_Etherscan", "Etherscan", "https://etherscan.io/apidashboard", "Movimenti dei wallet su Ethereum e molte altre reti", false),
        HELIUS("ApiKey_Helius", "Helius", "https://dashboard.helius.dev/dashboard", "Movimenti e saldi dei wallet Solana", false),
        CRONOS("ApiKey_Cronos", "Cronos Explorer", "https://explorer.cronos.org/login", "Movimenti dei wallet Cronos", false),
        NODEREAL(NodeRealDefi.OPZIONE_APIKEY, "NodeReal", "https://dashboard.nodereal.io/", "Movimenti e saldi dei wallet Binance Smart Chain", false),
        BLOCKSCOUT("ApiKey_Blockscout", "Blockscout", "https://dev.blockscout.com/", "Più richieste al minuto su Optimism, Gnosis, Ink e altre", false),
        COINGECKO("ApiKey_Coingecko", "CoinGecko", "https://www.coingecko.com/it/developers/dashboard", "Più richieste al minuto per i prezzi dei token", false),
        UNISAT("ApiKey_UniSat", "UniSat", "https://developer.unisat.io/dashboard/bitcoin/mainnet", "BRC-20 e Runes dei wallet Bitcoin", false),
        MORALIS("ApiKey_Moralis", "Moralis", "https://admin.moralis.com/login", "Un'alternativa per Binance Smart Chain, Base e Avalanche", true);

        /** Il nome nella tabella delle opzioni: tutti cominciano con {@link ProfiliUtente#PREFISSO_CHIAVI}. */
        final String opzione;
        final String nome, sito, serve;
        final boolean pagamento;

        Servizio(String opzione, String nome, String sito, String serve, boolean pagamento) {
            this.opzione = opzione;
            this.nome = nome;
            this.sito = sito;
            this.serve = serve;
            this.pagamento = pagamento;
        }

        String Chiave() {
            return DatabaseH2.connection == null ? "" : Funzioni.TrasformaNullinBlanc(DatabaseH2.Opzioni_Leggi(opzione)).trim();
        }

        /** @return {@code null} se l'opzione non è di un servizio */
        static Servizio Di(String opzione) {
            for (Servizio s : values()) if (s.opzione.equals(opzione)) return s;
            return null;
        }
    }

    /** @param messaggio che cosa non va, vuoto per una chiave valida */
    record Esito(Stato stato, String messaggio) {
    }

    record Risposta(int codice, String corpo) {
    }

    /** Una richiesta, sostituibile nei test. {@code corpo} nullo vuol dire GET. */
    interface Rete {
        Risposta Chiedi(String url, Map<String, String> intestazioni, String corpo) throws IOException;
    }

    private static final OkHttpClient CLIENTE = new OkHttpClient.Builder().connectTimeout(12, TimeUnit.SECONDS).readTimeout(15, TimeUnit.SECONDS).build();

    static final Rete RETE = (url, intestazioni, corpo) -> {
        if (Funzioni.ReteDisabilitataPerTest) throw new IOException("rete disabilitata per i test");
        Request.Builder r = new Request.Builder().url(url);
        intestazioni.forEach(r::header);
        if (corpo != null) r.post(RequestBody.create(corpo, MediaType.get("application/json")));
        try (Response x = CLIENTE.newCall(r.build()).execute()) {
            return new Risposta(x.code(), x.body() == null ? "" : x.body().string());
        }
    };

    private VerificaChiaviReti() {
    }

    // ------------------------------------------------------------------------------------------------ la prova

    /** Da chiamare fuori dall'EDT. */
    static Esito Prova(Servizio s, String chiave) {
        return Prova(s, chiave, RETE);
    }

    static Esito Prova(Servizio s, String chiave, Rete rete) {
        //una chiave è una parola sola: spazi o a capo in mezzo sono di una copia sbagliata, e in un'intestazione darebbero un errore del programma
        if (chiave.isBlank() || !chiave.matches("[\\x21-\\x7E]+")) return new Esito(Stato.RIFIUTATA, "La chiave ha spazi o caratteri che non ci vanno: copiala di nuovo.");
        String k = java.net.URLEncoder.encode(chiave, StandardCharsets.UTF_8);
        try {
            Risposta r = switch (s) {
                case ETHERSCAN -> rete.Chiedi("https://api.etherscan.io/v2/api?chainid=1&module=proxy&action=eth_blockNumber&apikey=" + k, Map.of(), null);
                case CRONOS -> rete.Chiedi("https://explorer-api.cronos.org/mainnet/api/v2?module=proxy&action=eth_blockNumber&apikey=" + k, Map.of(), null);
                case BLOCKSCOUT -> rete.Chiedi("https://api.blockscout.com/v2/api?chain_id=10&module=block&action=eth_block_number&apikey=" + k, Map.of(), null);
                case HELIUS -> rete.Chiedi("https://mainnet.helius-rpc.com/?api-key=" + k, Map.of(), "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"getBalance\",\"params\":[\"11111111111111111111111111111111\"]}");
                case NODEREAL -> rete.Chiedi("https://bsc-mainnet.nodereal.io/v1/" + k, Map.of(), "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"eth_blockNumber\",\"params\":[]}");
                case COINGECKO -> rete.Chiedi("https://api.coingecko.com/api/v3/ping", Map.of("accept", "application/json", "x-cg-demo-api-key", chiave), null);
                case UNISAT -> rete.Chiedi("https://open-api.unisat.io/v1/indexer/blockchain/info", Map.of("Authorization", "Bearer " + chiave), null);
                case MORALIS -> rete.Chiedi("https://deep-index.moralis.io/api/v2.2/latestBlockNumber/eth", Map.of("X-API-Key", chiave), null);
            };
            return Leggi(s, r);
        } catch (IOException e) {
            return new Esito(Stato.NON_PROVATA, s.nome + " non risponde: controlla la connessione e riprova.");
        }
    }

    /** Che cosa vuol dire una risposta. Solo un rifiuto detto chiaramente è un rifiuto: un limite di richieste o una pagina web non dicono niente della chiave. */
    private static Esito Leggi(Servizio s, Risposta r) {
        String c = r.corpo() == null ? "" : r.corpo().trim(), m = c.toLowerCase(Locale.ROOT);
        //prima il rifiuto: quello di Etherscan contiene anche le parole «rate limited», che parlano d'altro
        boolean rifiuto = m.contains("invalid api key") || m.contains("api key missing") || m.contains("api_key_invalid");
        if (r.codice() == 429 || r.codice() >= 500 || !rifiuto && m.contains("rate limit")) return new Esito(Stato.NON_PROVATA, s.nome + " è occupato o ha troppe richieste: riprova fra poco.");
        if (c.startsWith("<")) return new Esito(Stato.NON_PROVATA, s.nome + " ha risposto con una pagina web al posto dei dati: riprova fra poco.");
        if (r.codice() == 401 || r.codice() == 403) {
            if (s == Servizio.MORALIS && (m.contains("paused") || m.contains("plan") || m.contains("upgrade"))) return new Esito(Stato.RIFIUTATA, "Moralis vuole un abbonamento a pagamento attivo.");
            return new Esito(Stato.RIFIUTATA, s.nome + " non riconosce la chiave: controlla di averla copiata per intero.");
        }
        if (r.codice() == 402) return new Esito(Stato.RIFIUTATA, s.nome + " vuole un piano a pagamento.");
        if (r.codice() == 200 && Buona(s, c)) return new Esito(Stato.VALIDA, "");
        if (rifiuto) {
            return new Esito(Stato.RIFIUTATA, s.nome + " non riconosce la chiave: controlla di averla copiata per intero.");
        }
        return new Esito(Stato.NON_PROVATA, s.nome + " ha dato una risposta che non si capisce: riprova fra poco.");
    }

    private static boolean Buona(Servizio s, String corpo) {
        //Moralis risponde con il numero e basta
        if (s == Servizio.MORALIS) return true;
        try {
            JSONObject j = new JSONObject(corpo);
            return switch (s) {
                case COINGECKO -> j.has("gecko_says");
                case UNISAT -> j.optInt("code", -1) == 0;
                default -> j.has("result") && !j.has("error") && !"0".equals(j.optString("status")) && !j.isNull("result");
            };
        } catch (JSONException e) {
            return false;
        }
    }

    // ------------------------------------------------------------------------------------------------ l'ultima prova

    /** Non comincia come le chiavi: quelle si copiano nei profili nuovi con il loro prefisso. */
    private static final String OPZIONE = "ProvaChiave_";
    private static final DateTimeFormatter QUANDO = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** @param quando vuoto se la chiave che c'è adesso non è mai stata provata */
    record Provata(Stato stato, String quando) {
    }

    /** Una prova senza risposta non cancella quella di prima: la chiave è la stessa. */
    static void Ricorda(Servizio s, String chiave, Esito e) {
        if (e.stato() == Stato.NON_PROVATA) return;
        DatabaseH2.Opzioni_Scrivi(OPZIONE + s.name(), String.join("|", e.stato().name(), LocalDateTime.now().format(QUANDO), Impronta(chiave)));
    }

    static Provata Ultima(Servizio s) {
        String[] p = Funzioni.TrasformaNullinBlanc(DatabaseH2.connection == null ? "" : DatabaseH2.Opzioni_Leggi(OPZIONE + s.name())).split("\\|");
        if (p.length != 3 || !p[2].equals(Impronta(s.Chiave()))) return new Provata(Stato.NON_PROVATA, "");
        return new Provata("VALIDA".equals(p[0]) ? Stato.VALIDA : Stato.RIFIUTATA, p[1]);
    }

    /** Serve a sapere se la chiave è ancora quella: non permette di risalire alla chiave. */
    private static String Impronta(String chiave) {
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(chiave.getBytes(StandardCharsets.UTF_8))).substring(0, 16);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** I servizi con una chiave salvata. */
    static List<Servizio> ConChiave() {
        return java.util.Arrays.stream(Servizio.values()).filter(s -> !s.Chiave().isEmpty()).toList();
    }
}
