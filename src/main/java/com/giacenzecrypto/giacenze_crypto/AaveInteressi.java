package com.giacenzecrypto.giacenze_crypto;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Interessi maturati sugli aToken AAVE v3, letti dagli eventi {@code Mint} e {@code Burn} dell'aToken nella ricevuta della
 * transazione (campo {@code balanceIncrease}), per la reward degli interessi ({@link AaveAutomatico}, decisione D-A4 dell'utente
 * del 03/12/2026).
 * <p>
 * Serve dove la quantità della riga non lo mostra: negli scambi di collaterale, nei rimborsi con aToken e nelle liquidazioni il
 * trasferimento è già al netto dell'interesse. Il risultato si scrive sulla riga dell'aToken
 * ({@link AaveAutomatico#CHIAVE_INTERESSE_ATOKEN}, anche 0), così non si legge una seconda volta. Senza risposta dai nodi la riga
 * resta senza dato e vale solo la differenza di quantità di supply e withdraw.
 * <p>
 * Eventi (AAVE v3, verificati su una storia vera il 04/12/2026): {@code Mint(caller, onBehalfOf indicizzato in topic2, value,
 * balanceIncrease, index)} e {@code Burn(from indicizzato in topic1, target, value, balanceIncrease, index)}. Un trasferimento fra
 * utenti emette un {@code Mint} per gli interessi del mittente e del destinatario.
 */
final class AaveInteressi {

    private AaveInteressi() {
    }

    static final String TOPIC_MINT = "0x458f5fa412d0f69b08dd84872b0215675cc67bc1d5b6fd93300a1c3878b86196";
    static final String TOPIC_BURN = "0x4cf25bc1d991c17529c25213d3cc0cda295eeaad5f13f361969b12ea48015f90";

    /** I dati letti sul nodo, separati perché i test li forniscono senza rete. */
    interface Fonte {
        /** {@code eth_getTransactionReceipt}, {@code null} se nessun nodo risponde */
        JsonObject Ricevuta(String rete, String hash) throws Exception;

        /** {@code decimals()} del token */
        int Decimali(String rete, String indirizzo) throws Exception;
    }

    /** I nodi pubblici della rete ({@code nodiStorico} di {@code Reti.json}), uno dopo l'altro finché uno risponde. */
    static Fonte Nodi = new Fonte() {
        private final Map<String, Integer> decimali = new HashMap<>();

        private JsonElement Chiama(String rete, String metodo, JsonArray parametri) throws Exception {
            Reti.Rete r = Reti.Get(rete);
            if (r == null || r.nodiStorico() == null || r.nodiStorico().isEmpty()) return null;
            Exception ultimo = null;
            for (String url : r.nodiStorico()) {
                try {
                    JsonElement e = OKX_WalletCarta.RpcNodo(url).chiama(metodo, parametri);
                    if (e != null && !e.isJsonNull()) return e;
                } catch (Exception ex) {
                    ultimo = ex;
                }
            }
            if (ultimo != null) throw ultimo;
            return null;
        }

        @Override
        public JsonObject Ricevuta(String rete, String hash) throws Exception {
            JsonArray p = new JsonArray();
            p.add(hash);
            JsonElement e = Chiama(rete, "eth_getTransactionReceipt", p);
            return e != null && e.isJsonObject() ? e.getAsJsonObject() : null;
        }

        @Override
        public int Decimali(String rete, String indirizzo) throws Exception {
            String k = rete + "|" + indirizzo;
            Integer d = decimali.get(k);
            if (d != null) return d;
            JsonObject call = new JsonObject();
            call.addProperty("to", indirizzo);
            call.addProperty("data", "0x313ce567");
            JsonArray p = new JsonArray();
            p.add(call);
            p.add("latest");
            JsonElement e = Chiama(rete, "eth_call", p);
            if (e == null || !e.isJsonPrimitive()) throw new Exception("decimals() senza risposta per " + indirizzo);
            String h = e.getAsString();
            int v = new BigInteger(h.length() > 2 ? h.substring(2) : "0", 16).intValue();
            if (v < 0 || v > 36) throw new Exception("decimals() non valido per " + indirizzo + ": " + h);
            decimali.put(k, v);
            return v;
        }
    };

    /** Una gamba da leggere: la riga, se in uscita, il token, la chiave dove scrivere l'interesse. */
    private record Gamba(String[] riga, boolean uscita, String indirizzo, String chiave) {
    }

    /**
     * Legge gli interessi degli aToken delle transazioni dei movimenti indicati che non li hanno ancora.
     *
     * @param id i movimenti appena importati
     * @param mappa la mappa dei movimenti
     * @param idDocumento la sessione dei documenti di origine a cui aggiungere le ricevute (0 = nessuna)
     * @param progress la finestra di avanzamento dell'importazione (messaggio e Interrompi), {@code null} se non c'è
     * @return righe su cui si è scritto il dato
     */
    static int Leggi(Collection<String> id, Map<String, String[]> mappa, int idDocumento, Download progress) {
        Map<String, List<Gamba>> PerTransazione = new LinkedHashMap<>();
        for (String x : id) {
            String[] v = mappa.get(x);
            if (v == null || v.length <= Derivati.CAMPO_DATI || v[24] == null || v[24].isBlank() || v[34] == null || v[34].isBlank()) continue;
            if (AaveAutomatico.ReteEsclusa(v)) continue;
            Map<String, String> Dati = Derivati.Dati(v);
            for (boolean uscita : new boolean[]{true, false}) {
                //aToken: interessi del collaterale. Burn del token di debito: interessi maturati sul debito fino alla chiusura,
                //che il rimborso salda per primi (Prestiti.CHIAVE_INTERESSE_CHIUSURA, decisione D-P5 del 05/12/2026)
                String chiave = AaveAutomatico.AToken(v, uscita) ? AaveAutomatico.CHIAVE_INTERESSE_ATOKEN
                        : uscita && AaveAutomatico.Debito(v, true) ? AaveAutomatico.CHIAVE_INTERESSE_DEBITO : null;
                if (chiave == null || Dati.containsKey(chiave)) continue;
                String ind = uscita ? v[26] : v[28];
                if (ind == null || !ind.trim().startsWith("0x")) continue;
                PerTransazione.computeIfAbsent(v[34].trim() + "|" + v[24].trim(), k -> new ArrayList<>())
                        .add(new Gamba(v, uscita, ind.trim().toLowerCase(Locale.ROOT), chiave));
            }
        }
        int scritte = 0, n = 0;
        for (Map.Entry<String, List<Gamba>> e : PerTransazione.entrySet()) {
            //Interrompi: le righe non lette restano senza dato (interessi solo da supply e withdraw), come senza rete
            if (progress != null && progress.FineThread()) break;
            n++;
            if (progress != null) progress.SetMessaggioAvanzamento("AAVE, interessi: transazione " + n + " di " + PerTransazione.size());
            String rete = e.getKey().substring(0, e.getKey().indexOf('|'));
            String hash = e.getKey().substring(e.getKey().indexOf('|') + 1);
            try {
                JsonObject ric = Nodi.Ricevuta(rete, hash);
                if (ric == null) continue;
                if (idDocumento > 0) DocumentiFonte.AggiungiAllaSessione(idDocumento, "AAVE", "eth_getTransactionReceipt " + hash, ric.toString());
                Map<String, BigDecimal> Fatti = new HashMap<>();
                for (Gamba g : e.getValue()) {
                    String utente = g.riga()[3].split("\\(")[0].trim().toLowerCase(Locale.ROOT);
                    //Un token compare una volta per transazione: se due righe hanno lo stesso aToken, l'interesse va sulla prima
                    String chiave = utente + "|" + g.indirizzo();
                    BigDecimal Interesse;
                    if (Fatti.containsKey(chiave)) {
                        Interesse = BigDecimal.ZERO;
                    } else {
                        BigInteger Wei = Interesse(ric, g.indirizzo(), utente);
                        Interesse = Wei.signum() == 0 ? BigDecimal.ZERO
                                : new BigDecimal(Wei).movePointLeft(Nodi.Decimali(rete, g.indirizzo()));
                        Fatti.put(chiave, Interesse);
                    }
                    Map<String, String> d = Derivati.Dati(g.riga());
                    d.put(g.chiave(), Interesse.signum() == 0 ? "0" : Interesse.stripTrailingZeros().toPlainString());
                    Derivati.ImpostaDati(g.riga(), d);
                    scritte++;
                }
            } catch (Exception ex) {
                LoggerGC.ScriviErrore("AAVE: interessi non letti per la transazione " + hash + " (" + ex.getMessage() + ")");
            }
        }
        return scritte;
    }

    /** Somma dei {@code balanceIncrease} degli eventi Mint e Burn del token per l'utente, in unità minime. */
    static BigInteger Interesse(JsonObject ricevuta, String token, String utente) {
        BigInteger somma = BigInteger.ZERO;
        JsonElement logs = ricevuta.get("logs");
        if (logs == null || !logs.isJsonArray()) return somma;
        String u = utente.toLowerCase(Locale.ROOT).replace("0x", "");
        for (JsonElement el : logs.getAsJsonArray()) {
            JsonObject lg = el.getAsJsonObject();
            if (!lg.has("address") || !token.equalsIgnoreCase(lg.get("address").getAsString())) continue;
            JsonArray t = lg.getAsJsonArray("topics");
            if (t == null || t.size() < 3) continue;
            String t0 = t.get(0).getAsString();
            String chi;
            if (TOPIC_MINT.equalsIgnoreCase(t0)) chi = t.get(2).getAsString();
            else if (TOPIC_BURN.equalsIgnoreCase(t0)) chi = t.get(1).getAsString();
            else continue;
            if (!chi.toLowerCase(Locale.ROOT).endsWith(u)) continue;
            String data = lg.get("data").getAsString().replace("0x", "");
            if (data.length() < 128) continue;
            somma = somma.add(new BigInteger(data.substring(64, 128), 16));
        }
        return somma;
    }
}
