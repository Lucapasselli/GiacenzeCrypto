package com.giacenzecrypto.giacenze_crypto;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * L'elenco dei token a saldo variabile ({@code config/varie/TokenRebasing.json}): il saldo di un wallet cambia da solo, senza un
 * trasferimento (stETH cresce a ogni rebase, AMPL anche cala). {@link RebasingAutomatico} li riconosce da qui. Nell'elenco non vanno i
 * token che non cambiano saldo (wstETH: sale il prezzo, non la quantità) né gli aToken di AAVE ({@link AaveAutomatico}).
 */
final class TokenRebasing {

    private TokenRebasing() {}

    static final String NOME = "TokenRebasing";

    /** Un token dell'elenco: rete ({@code ETH}), indirizzo del contratto e simbolo, solo per i messaggi. */
    record Token(String rete, String indirizzo, String simbolo) {}

    private static volatile List<Token> elenco;

    /** L'elenco di adesso; sostituibile nei test. */
    static Supplier<List<Token>> Fonte = TokenRebasing::Elenco;

    static List<Token> Elenco() {
        List<Token> l = elenco;
        if (l == null) {
            l = MappeCausali.CaricaConRipiego(NOME, MappeCausali.Cartella.VARIE, TokenRebasing::Interpreta);
            if (l == null) l = List.of();
            elenco = l;
        }
        return l;
    }

    /** Rilegge il file: l'aggiornamento in background ne ha portato una copia nuova. */
    static void Ricarica() {
        elenco = null;
    }

    /** @return l'elenco del contenuto, {@code null} se non è valido (allora vale la copia nel jar) */
    static List<Token> Interpreta(String contenuto, String nome) {
        if (contenuto == null || contenuto.isBlank()) return null;
        try {
            JsonObject o = JsonParser.parseString(contenuto).getAsJsonObject();
            List<Token> l = new ArrayList<>();
            JsonArray a = o.has("token") && o.get("token").isJsonArray() ? o.getAsJsonArray("token") : null;
            if (a == null) return null;
            for (JsonElement e : a) {
                if (!e.isJsonObject()) continue;
                JsonObject t = e.getAsJsonObject();
                String rete = Testo(t, "rete"), indirizzo = Testo(t, "indirizzo");
                if (rete.isEmpty() || !indirizzo.matches("0x[0-9a-fA-F]{40}")) continue;
                l.add(new Token(rete.toUpperCase(Locale.ROOT), indirizzo.toLowerCase(Locale.ROOT), Testo(t, "simbolo")));
            }
            return l;
        } catch (RuntimeException ex) {
            LoggerGC.ScriviErrore(ex);
            return null;
        }
    }

    private static String Testo(JsonObject o, String k) {
        return o.has(k) && o.get(k).isJsonPrimitive() ? o.get(k).getAsString().trim() : "";
    }

    /** @return il token se rete e indirizzo sono nell'elenco, {@code null} altrimenti (le maiuscole dell'indirizzo non contano) */
    static Token Cerca(String rete, String indirizzo) {
        if (rete == null || indirizzo == null) return null;
        for (Token t : Fonte.get()) {
            if (t.rete().equalsIgnoreCase(rete.trim()) && t.indirizzo().equalsIgnoreCase(indirizzo.trim())) return t;
        }
        return null;
    }
}
