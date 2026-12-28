package com.giacenzecrypto.giacenze_crypto;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Prova una chiave API sull'exchange e chiede che cosa permette di fare (26/12/2026, B29). Prima una chiave OKX risultava «valida» senza essere stata provata, e una Binance
 * «non valida» quando mancava la rete: qui i tre casi sono distinti ({@link Stato}).
 *
 * <p><b>Le credenziali non vanno mai in un messaggio, nel log o in un'eccezione</b>: gli errori riportano solo il codice e il testo dell'exchange. Gli indirizzi firmati stanno
 * nel codice e non in un file di configurazione, che si aggiorna da solo.</p>
 *
 * <p>Va chiamata fuori dall'EDT.</p>
 */
final class VerificaChiaviApi {

    enum Stato { VALIDA, RIFIUTATA, NON_PROVATA }

    /**
     * @param prelievi  la chiave può spostare fondi fuori dal conto
     * @param operazioni la chiave può comprare, vendere o spostare fondi fra i conti
     * @param messaggio che cosa ha risposto l'exchange, vuoto per una chiave valida
     */
    record Esito(Stato stato, boolean prelievi, boolean operazioni, String messaggio) {
        boolean SolaLettura() {
            return stato == Stato.VALIDA && !prelievi && !operazioni;
        }
    }

    /** La risposta di un exchange. */
    record Risposta(int codice, String corpo) {
    }

    /** Una GET, sostituibile nei test. */
    interface Rete {
        Risposta Get(String url, Map<String, String> intestazioni) throws IOException;
    }

    private static final OkHttpClient CLIENTE = new OkHttpClient.Builder().connectTimeout(12, TimeUnit.SECONDS).readTimeout(12, TimeUnit.SECONDS).build();

    private static final Rete RETE = (url, intestazioni) -> {
        if (Funzioni.ReteDisabilitataPerTest) throw new IOException("rete disabilitata per i test");
        Request.Builder r = new Request.Builder().url(url).get();
        intestazioni.forEach(r::header);
        try (Response x = CLIENTE.newCall(r.build()).execute()) {
            return new Risposta(x.code(), x.body() == null ? "" : x.body().string());
        }
    };

    private VerificaChiaviApi() {
    }

    static Esito Prova(String exchange, String chiave, String segreto, String passphrase) {
        return Prova(exchange, chiave, segreto, passphrase, RETE);
    }

    static Esito Prova(String exchange, String chiave, String segreto, String passphrase, Rete rete) {
        try {
            return switch (exchange.trim().toLowerCase(java.util.Locale.ROOT)) {
                case "binance" -> Binance(chiave, segreto, rete);
                case "okx" -> Okx(chiave, segreto, passphrase, rete);
                case "bitget" -> Bitget(chiave, segreto, passphrase);
                default -> new Esito(Stato.NON_PROVATA, false, false, "Il programma non sa provare le chiavi di " + exchange + ".");
            };
        } catch (IOException e) {
            return NonProvata(exchange);
        } catch (JSONException e) {
            return new Esito(Stato.NON_PROVATA, false, false, exchange + " ha dato una risposta che non si legge. Riprova fra poco.");
        }
    }

    private static Esito NonProvata(String exchange) {
        return new Esito(Stato.NON_PROVATA, false, false, exchange + " non risponde: controlla la connessione e riprova.");
    }

    private static Esito Rifiutata(String messaggio) {
        return new Esito(Stato.RIFIUTATA, false, false, messaggio);
    }

    private static byte[] Hmac(String segreto, String testo) {
        try {
            Mac m = Mac.getInstance("HmacSHA256");
            m.init(new SecretKeySpec(segreto.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return m.doFinal(testo.getBytes(StandardCharsets.UTF_8));
        } catch (java.security.GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    // ------------------------------------------------------------------------------------------------ Binance

    private static final String BINANCE = "https://api.binance.com";
    /** I permessi che non fanno muovere niente. */
    private static final List<String> BINANCE_LETTURA = List.of("ipRestrict", "enableReading", "enableFixReadOnly");

    private static Esito Binance(String chiave, String segreto, Rete rete) throws IOException {
        //l'orologio del computer può essere avanti o indietro, e una firma con l'ora sbagliata viene rifiutata
        Risposta ora = rete.Get(BINANCE + "/api/v3/time", Map.of());
        if (ora.codice() != 200) return NonProvata("Binance");
        String q = "timestamp=" + new JSONObject(ora.corpo()).getLong("serverTime") + "&recvWindow=10000";
        String firma = java.util.HexFormat.of().formatHex(Hmac(segreto, q));
        Risposta r = rete.Get(BINANCE + "/sapi/v1/account/apiRestrictions?" + q + "&signature=" + URLEncoder.encode(firma, StandardCharsets.UTF_8), Map.of("X-MBX-APIKEY", chiave));
        if (r.codice() >= 500 || r.codice() == 429 || r.codice() == 418) return NonProvata("Binance");
        JSONObject j = new JSONObject(r.corpo());
        if (r.codice() != 200) {
            return Rifiutata(switch (j.optInt("code")) {
                case -2008, -2014 -> "Binance non riconosce la API key: controlla di averla copiata per intero.";
                case -2015 -> "Binance rifiuta la chiave: è sbagliata, non ha il permesso di lettura, o accetta solo altri indirizzi IP.";
                case -1022 -> "L'API secret non è quello di questa chiave.";
                default -> "Binance rifiuta la chiave (codice " + j.optInt("code") + ").";
            });
        }
        if (!j.optBoolean("enableReading", true)) return Rifiutata("La chiave non ha il permesso di lettura.");
        boolean altro = false;
        for (String k : j.keySet()) if (j.opt(k) instanceof Boolean b && b && !BINANCE_LETTURA.contains(k) && !k.equals("enableWithdrawals")) altro = true;
        return new Esito(Stato.VALIDA, j.optBoolean("enableWithdrawals"), altro, "");
    }

    // ------------------------------------------------------------------------------------------------ OKX

    /** Una chiave esiste su un dominio solo, quello del paese in cui ci si è registrati: gli stessi di {@code Scripts/OKX_Bills.js}. */
    static final List<String> OKX_DOMINI = List.of("my.okx.com", "eea.okx.com", "www.okx.com", "app.okx.com");
    /** I soli errori che dicono «la chiave non è su questo dominio». */
    private static final List<String> OKX_ALTROVE = List.of("50119", "50111");

    private static Esito Okx(String chiave, String segreto, String passphrase, Rete rete) throws IOException {
        List<String> domini = new ArrayList<>();
        String noto = DatabaseH2.Pers_Opzioni_Leggi(CcxtInterop.OPZIONE_HOSTNAME_OKX);
        if (!Funzioni.noData(noto)) domini.add(noto.trim());
        for (String d : OKX_DOMINI) if (!domini.contains(d)) domini.add(d);
        boolean risposto = false;
        for (String dominio : domini) {
            String percorso = "/api/v5/account/config", ts = Instant.now().truncatedTo(ChronoUnit.MILLIS).toString();
            Map<String, String> h = new LinkedHashMap<>();
            h.put("OK-ACCESS-KEY", chiave);
            h.put("OK-ACCESS-SIGN", Base64.getEncoder().encodeToString(Hmac(segreto, ts + "GET" + percorso)));
            h.put("OK-ACCESS-TIMESTAMP", ts);
            h.put("OK-ACCESS-PASSPHRASE", passphrase);
            JSONObject j;
            try {
                Risposta r = rete.Get("https://" + dominio + percorso, h);
                if (r.codice() >= 500 || r.codice() == 429) continue;
                j = new JSONObject(r.corpo());
            } catch (IOException | JSONException e) {
                //un dominio che non risponde non dice niente della chiave
                continue;
            }
            risposto = true;
            String codice = j.optString("code");
            if (OKX_ALTROVE.contains(codice)) continue;
            if (!"0".equals(codice)) {
                return Rifiutata(switch (codice) {
                    case "50105" -> "La passphrase è sbagliata: è quella scelta creando la chiave, non la password dell'account.";
                    case "50113" -> "L'API secret non è quello di questa chiave.";
                    case "50110" -> "La chiave accetta solo altri indirizzi IP, non quello di questo computer.";
                    default -> "OKX rifiuta la chiave (codice " + codice + ").";
                });
            }
            //il dominio giusto serve anche allo scaricamento
            DatabaseH2.Pers_Opzioni_Scrivi(CcxtInterop.OPZIONE_HOSTNAME_OKX, dominio);
            String permessi = j.optJSONArray("data") == null || j.getJSONArray("data").isEmpty() ? "" : j.getJSONArray("data").getJSONObject(0).optString("perm");
            List<String> p = List.of(permessi.toLowerCase(java.util.Locale.ROOT).split("\\s*,\\s*"));
            return new Esito(Stato.VALIDA, p.contains("withdraw"), p.stream().anyMatch(x -> !x.isBlank() && !x.equals("read_only") && !x.equals("withdraw")), "");
        }
        return risposto ? Rifiutata("OKX non riconosce la API key: controlla di averla copiata per intero.") : NonProvata("OKX");
    }

    // ------------------------------------------------------------------------------------------------ Bitget

    private static Esito Bitget(String chiave, String segreto, String passphrase) throws IOException {
        try {
            return DaPermessiBitget(Bitget_API.LeggiAccount(chiave, segreto, passphrase));
        } catch (Bitget_API.ErroreAPI e) {
            return Rifiutata("Bitget rifiuta la chiave: " + e.getMessage() + ".");
        }
    }

    /** I permessi di Bitget finiscono in «r» se leggono e in «w» se scrivono. Quale di questi sia il prelievo non è documentato, quindi non si dice. */
    static Esito DaPermessiBitget(Bitget_API.Account a) {
        if (!a.HaPermessoTax()) return Rifiutata("La chiave non ha il permesso Tax in lettura, l'unico con cui si leggono i movimenti.");
        return new Esito(Stato.VALIDA, false, a.Permessi().stream().anyMatch(p -> p.endsWith("w")), "");
    }

    // ------------------------------------------------------------------------------------------------ l'ultima prova, da mostrare

    private static final String OPZIONE = "ExchangeApi_Prova_";

    /** L'ultima prova riuscita di una chiave. */
    record Provata(String giorno, boolean prelievi, boolean operazioni) {
        boolean SolaLettura() {
            return !prelievi && !operazioni;
        }
    }

    static void Ricorda(String exchange, String chiave, Esito e) {
        if (e.stato() != Stato.VALIDA) return;
        DatabaseH2.Pers_Opzioni_Scrivi(OPZIONE + exchange, String.join("|", java.time.LocalDate.now().toString(), Impronta(chiave), e.prelievi() ? "SI" : "NO", e.operazioni() ? "SI" : "NO"));
    }

    /** @return {@code null} se questa chiave non è mai stata provata */
    static Provata Ultima(String exchange, String chiave) {
        String v = DatabaseH2.Pers_Opzioni_Leggi(OPZIONE + exchange);
        String[] p = v == null ? new String[0] : v.split("\\|");
        return p.length == 4 && p[1].equals(Impronta(chiave)) ? new Provata(p[0], "SI".equals(p[2]), "SI".equals(p[3])) : null;
    }

    static void Dimentica(String exchange) {
        DatabaseH2.Pers_Opzioni_Scrivi(OPZIONE + exchange, "");
    }

    /** Serve a sapere se la chiave è ancora quella: non permette di risalire alla chiave. */
    private static String Impronta(String chiave) {
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(chiave.getBytes(StandardCharsets.UTF_8))).substring(0, 16);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
