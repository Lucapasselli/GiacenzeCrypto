package com.giacenzecrypto.giacenze_crypto;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Le commissioni raccolte da una posizione di liquidità di Orca (Whirlpool) in una transazione, lette dalla blockchain.
 * <p>
 * Su Solana il ritiro del capitale ({@code decrease_liquidity}) e la raccolta delle commissioni ({@code collect_fees}) sono due
 * istruzioni della stessa transazione, ciascuna con i suoi trasferimenti di token: quello che arriva al wallet è la somma, e i
 * movimenti importati vedono solo quella. Qui si legge la parte delle commissioni dai trasferimenti interni di {@code collect_fees},
 * con le quantità esatte (non servono né la liquidità né il prezzo della pool).
 * <p>
 * Si usa in due modi, mai sulla stessa transazione: all'importazione la divisione si scrive nei movimenti
 * ({@link PosizioniLiquidita#ClassificaOrca}), per le transazioni già in archivio la sezione <i>Pool di liquidità</i> la legge solo
 * per mostrarla ({@link Principale_PoolLiquidita}). Senza la chiave Helius o senza rete la lettura dà {@code null}: niente divisione.
 */
final class CommissioniOrca {

    private CommissioniOrca() {
    }

    /** Programmi dei token di Solana (classico e Token-2022): i trasferimenti interni di {@code collect_fees} passano da lì. */
    private static final String PROGRAMMA_TOKEN = "TokenkegQfeZyiNwAJbNbGKPFXCWuBvf9Ss623VQ5DA",
            PROGRAMMA_TOKEN_2022 = "TokenzQdBNbLqP5VEhdkAS6EPFLC1PHnBqCXEpPxuEb";
    /** Il mint del SOL avvolto: le commissioni in SOL arrivano da lì e il wallet le vede come SOL nativo. */
    static final String MINT_WSOL = Trans_Solana.MINT_WSOL;

    /**
     * Quantità raccolta di un token per una posizione.
     *
     * @param nft il mint dell'NFT della posizione (il conto token dell'NFT, quarto conto di {@code collect_fees})
     * @param mint il mint del token raccolto
     * @param grezzo la quantità in unità minime
     * @param decimali i decimali del token
     */
    record Commissione(String nft, String mint, BigInteger grezzo, int decimali) {

        BigDecimal Qta() {
            return new BigDecimal(grezzo).movePointLeft(decimali);
        }

        /** Il simbolo con cui il wallet vede il token nei movimenti importati: il SOL avvolto è SOL. */
        boolean EOSol() {
            return MINT_WSOL.equals(mint);
        }
    }

    /**
     * Le commissioni raccolte nella transazione, per posizione e token.
     *
     * @param t la risposta di {@code getTransaction} in codifica json (con {@code maxSupportedTransactionVersion})
     * @return l'elenco (vuoto se la transazione non raccoglie commissioni o è fallita), {@code null} se non si legge con
     *         certezza: un'istruzione {@code collect_fees} non di primo livello, un conto senza mint, un trasferimento che non si
     *         riconosce. In quel caso non si divide niente.
     */
    static List<Commissione> Leggi(JsonObject t) {
        if (t == null || !t.has("transaction") || !t.has("meta") || t.get("meta").isJsonNull()) return null;
        JsonObject meta = t.getAsJsonObject("meta");
        if (meta.has("err") && !meta.get("err").isJsonNull()) return new ArrayList<>();
        JsonObject msg = t.getAsJsonObject("transaction").getAsJsonObject("message");
        List<String> chiavi = new ArrayList<>();
        for (JsonElement k : msg.getAsJsonArray("accountKeys")) chiavi.add(k.isJsonObject() ? k.getAsJsonObject().get("pubkey").getAsString() : k.getAsString());
        if (meta.has("loadedAddresses") && meta.get("loadedAddresses").isJsonObject()) {
            JsonObject la = meta.getAsJsonObject("loadedAddresses");
            for (String g : new String[]{"writable", "readonly"}) {
                if (la.has(g)) for (JsonElement k : la.getAsJsonArray(g)) chiavi.add(k.getAsString());
            }
        }
        //Mint e decimali dei conti token (prima dopo la transazione, poi prima: un conto chiuso c'è solo prima)
        Map<Integer, String[]> token = new HashMap<>();
        for (String g : new String[]{"postTokenBalances", "preTokenBalances"}) {
            if (!meta.has(g) || !meta.get(g).isJsonArray()) continue;
            for (JsonElement e : meta.getAsJsonArray(g)) {
                JsonObject o = e.getAsJsonObject();
                token.putIfAbsent(o.get("accountIndex").getAsInt(), new String[]{o.get("mint").getAsString(),
                    o.getAsJsonObject("uiTokenAmount").get("decimals").getAsString()});
            }
        }
        Map<Integer, List<JsonObject>> interne = new HashMap<>();
        if (meta.has("innerInstructions") && meta.get("innerInstructions").isJsonArray()) {
            for (JsonElement g : meta.getAsJsonArray("innerInstructions")) {
                JsonObject go = g.getAsJsonObject();
                List<JsonObject> l = new ArrayList<>();
                for (JsonElement i : go.getAsJsonArray("instructions")) l.add(i.getAsJsonObject());
                interne.put(go.get("index").getAsInt(), l);
            }
        }
        //Un collect_fees chiamato da un altro programma (non di primo livello) non si sa attribuire: niente divisione
        for (List<JsonObject> l : interne.values()) {
            for (JsonObject i : l) if (NomeWhirlpool(i, chiavi).startsWith("collect_fees")) return null;
        }
        JsonArray istruzioni = msg.getAsJsonArray("instructions");
        Map<String, Commissione> somme = new LinkedHashMap<>();
        for (int n = 0; n < istruzioni.size(); n++) {
            JsonObject in = istruzioni.get(n).getAsJsonObject();
            if (!NomeWhirlpool(in, chiavi).startsWith("collect_fees")) continue;
            JsonArray acc = in.getAsJsonArray("accounts");
            if (acc.size() < 4) return null;
            String[] conto = token.get(acc.get(3).getAsInt());
            if (conto == null) return null;
            String nft = conto[0];
            for (JsonObject x : interne.getOrDefault(n, List.of())) {
                String prog = chiavi.get(x.get("programIdIndex").getAsInt());
                if (!PROGRAMMA_TOKEN.equals(prog) && !PROGRAMMA_TOKEN_2022.equals(prog)) continue;
                byte[] d = ValorePosizioniLiquidita.Base58(x.get("data").getAsString());
                if (d == null || d.length < 9 || (d[0] != 3 && d[0] != 12)) continue;
                BigInteger q = BigInteger.ZERO;
                for (int b = 8; b >= 1; b--) q = q.shiftLeft(8).or(BigInteger.valueOf(d[b] & 0xff));
                String[] origine = token.get(x.getAsJsonArray("accounts").get(0).getAsInt());
                if (origine == null) return null;
                Commissione nuova = new Commissione(nft, origine[0], q, Integer.parseInt(origine[1]));
                somme.merge(nft + "|" + origine[0], nuova, (a, b) -> new Commissione(a.nft(), a.mint(), a.grezzo().add(b.grezzo()), a.decimali()));
            }
        }
        List<Commissione> r = new ArrayList<>();
        for (Commissione c : somme.values()) if (c.grezzo().signum() > 0) r.add(c);
        return r;
    }

    /** Il nome dell'istruzione Whirlpool, vuoto se non è del programma Whirlpool o non si riconosce. */
    private static String NomeWhirlpool(JsonObject i, List<String> chiavi) {
        int pi = i.get("programIdIndex").getAsInt();
        if (pi >= chiavi.size() || !ValorePosizioniLiquidita.PROGRAMMA_WHIRLPOOL.equals(chiavi.get(pi))) return "";
        byte[] d = ValorePosizioniLiquidita.Base58(i.get("data").getAsString());
        if (d == null || d.length < 8) return "";
        StringBuilder hx = new StringBuilder();
        for (int k = 0; k < 8; k++) hx.append(String.format("%02x", d[k]));
        for (String nome : new String[]{"collect_fees", "collect_fees_v2"}) {
            if (ValorePosizioniLiquidita.Discriminatore(nome).equals(hx.toString())) return nome;
        }
        return "altra";
    }

    // ------------------------------------------------------------------------------------------------------ rete e memoria

    /**
     * Le commissioni di una transazione dalla blockchain, con la memoria del programma (il risultato non cambia mai).
     *
     * @return l'elenco (vuoto se non ce ne sono), {@code null} se non si sono potute leggere (senza chiave, senza rete, transazione
     *         non trovata o non leggibile): non si memorizza, un'altra volta si riprova
     */
    static List<Commissione> DaFirma(String firma) {
        if (firma == null || firma.isBlank()) return null;
        String chiave = "POSLP|ORCAFEE|" + firma.trim();
        String c = ValorePosizioniLiquidita.Memoria.Leggi(chiave);
        if (c != null) {
            List<Commissione> m = Da(c);
            if (m != null) return m;
        }
        try {
            JsonObject t = ValorePosizioniLiquidita.Rete.TransazioneSolana(firma.trim());
            List<Commissione> l = Leggi(t);
            if (l == null) return null;
            ValorePosizioniLiquidita.Memoria.Scrivi(chiave, Testo(l));
            return l;
        } catch (Exception ex) {
            //Mai il messaggio intero: un errore del nodo Helius può contenere l'indirizzo con la chiave
            LoggerGC.ScriviErrore("Commissioni Orca: transazione non letta (" + ex.getClass().getSimpleName() + ")");
            return null;
        }
    }

    static String Testo(List<Commissione> l) {
        if (l.isEmpty()) return "-";
        StringBuilder sb = new StringBuilder();
        for (Commissione c : l) {
            if (sb.length() > 0) sb.append(';');
            sb.append(c.nft()).append('|').append(c.mint()).append('|').append(c.grezzo()).append('|').append(c.decimali());
        }
        return sb.toString();
    }

    static List<Commissione> Da(String testo) {
        List<Commissione> l = new ArrayList<>();
        if (testo == null) return null;
        if (testo.equals("-")) return l;
        try {
            for (String p : testo.split(";")) {
                String[] x = p.split("\\|");
                if (x.length != 4) return null;
                l.add(new Commissione(x[0], x[1], new BigInteger(x[2]), Integer.parseInt(x[3])));
            }
        } catch (NumberFormatException ex) {
            return null;
        }
        return l;
    }
}
