package com.giacenzecrypto.giacenze_crypto;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Riconoscimento dei token LP e delle quote di vault fungibili per la sezione «Pool di liquidità» di Analisi Crypto (decisione
 * D-PL3 dell'utente del 12/12/2026). <b>Solo informativo</b>: nessun calcolo fiscale lo legge.
 *
 * <p>Le regole stanno in {@code config/varie/TokenPool.json} (dati, non codice, aggiornati da GitHub come gli altri file di
 * {@code config/varie}): nome esteso che inizia, finisce o contiene una voce, simbolo che inizia o finisce con una voce. La scelta
 * a mano dell'utente (tabella {@code TOKEN_POOL} di {@code personale.mv.db}, per indirizzo e rete, o per simbolo se il token non ha
 * indirizzo) vince sempre sulle regole. Gli NFT delle posizioni (Orca, Uniswap V3) li riconosce
 * {@link PosizioniLiquidita#IsNFTPosizione}, non questa classe.</p>
 */
final class TokenPool {

    private TokenPool() {
    }

    /** Nome del file in {@code config/varie/}, senza estensione. */
    static final String NOME = "TokenPool";
    /** Valori della scelta a mano. */
    static final String SI = "SI", NO = "NO";

    /** Le regole del file, come scritte (il confronto ignora le maiuscole). */
    record Regole(List<String> nomeInizia, List<String> nomeFinisce, List<String> nomeContiene, List<String> simboloInizia,
            List<String> simboloFinisce, List<String> esclusi) {
    }

    /** Esito del riconoscimento: se è un token di pool e perché (testo per l'utente, vuoto se non lo è). */
    record Esito(boolean pool, String motivo, boolean aMano) {
    }

    private static volatile Regole regole;

    /** Le scelte a mano, chiave → {@link #SI}/{@link #NO}; sostituibile nei test. */
    static Supplier<Map<String, String>> Scelte = DatabaseH2::Pers_TokenPool_LeggiTutte;

    static Regole Regole() {
        Regole r = regole;
        if (r == null) {
            r = MappeCausali.CaricaConRipiego(NOME, MappeCausali.Cartella.VARIE, TokenPool::Interpreta);
            if (r == null) r = new Regole(List.of(), List.of(), List.of(), List.of(), List.of(), List.of());
            regole = r;
        }
        return r;
    }

    /** Rilegge il file: l'aggiornamento in background ne ha portato una copia nuova. */
    static void Ricarica() {
        regole = null;
    }

    /** @return le regole del contenuto, {@code null} se non è valido (allora vale la copia nel jar) */
    static Regole Interpreta(String contenuto, String nome) {
        if (contenuto == null || contenuto.isBlank()) return null;
        try {
            JsonObject o = JsonParser.parseString(contenuto).getAsJsonObject();
            return new Regole(Lista(o, "nomeInizia"), Lista(o, "nomeFinisce"), Lista(o, "nomeContiene"), Lista(o, "simboloInizia"),
                    Lista(o, "simboloFinisce"), Lista(o, "esclusi"));
        } catch (RuntimeException ex) {
            LoggerGC.ScriviErrore(ex);
            return null;
        }
    }

    private static List<String> Lista(JsonObject o, String chiave) {
        List<String> l = new ArrayList<>();
        JsonArray a = o.has(chiave) && o.get(chiave).isJsonArray() ? o.getAsJsonArray(chiave) : null;
        if (a == null) return l;
        for (JsonElement e : a) {
            if (e != null && e.isJsonPrimitive() && !e.getAsString().isEmpty()) l.add(e.getAsString());
        }
        return l;
    }

    /**
     * La chiave di un token, per la scelta a mano e per l'identità della posizione: {@code addr:indirizzo} (in minuscolo) se il token
     * ha indirizzo, anche solo fra parentesi nel simbolo ({@code TEST-LP (0x66…)}, come nei movimenti a mano, che non hanno né
     * indirizzo né rete), altrimenti {@code simbolo:SIMBOLO}. La rete non entra: le righe a mano spesso non la portano.
     */
    static String Chiave(String simbolo, String address, String rete) {
        String a = address == null ? "" : address.trim();
        if (a.isEmpty()) a = IndirizzoNelSimbolo(simbolo);
        if (!a.isEmpty()) return "addr:" + a.toLowerCase(Locale.ROOT);
        return "simbolo:" + (simbolo == null ? "" : simbolo.trim().toUpperCase(Locale.ROOT));
    }

    /** L'indirizzo fra parentesi in fondo al simbolo, vuoto se non c'è o non sembra un indirizzo (20 caratteri senza spazi). */
    static String IndirizzoNelSimbolo(String simbolo) {
        String s = simbolo == null ? "" : simbolo.trim();
        int i = s.lastIndexOf(" (");
        if (i < 0 || !s.endsWith(")")) return "";
        String x = s.substring(i + 2, s.length() - 1).trim();
        return x.length() >= 20 && !x.contains(" ") && !x.contains(":") ? x : "";
    }

    /**
     * Il simbolo senza l'indirizzo fra parentesi che il programma aggiunge ai token omonimi ({@code TEST-LP (0x66…)}). Le altre
     * parentesi restano: {@code GM (ETH-ETH)} è il nome di un mercato.
     */
    static String SimboloBase(String simbolo) {
        String s = simbolo == null ? "" : simbolo.trim();
        if (IndirizzoNelSimbolo(s).isEmpty()) return s;
        return s.substring(0, s.lastIndexOf(" (")).trim();
    }

    /** Come {@link #Riconosci(String, String, String, String, String, Map, Regole)} con le scelte e le regole di adesso. */
    static Esito Riconosci(String simbolo, String nome, String tipo, String address, String rete) {
        return Riconosci(simbolo, nome, tipo, address, rete, Scelte.get(), Regole());
    }

    /**
     * @param tipo la tipologia della gamba: solo {@code Crypto} può essere un token di pool (NFT, FIAT e token dei contratti no)
     * @return se il token è di pool, con il motivo
     */
    static Esito Riconosci(String simbolo, String nome, String tipo, String address, String rete, Map<String, String> scelte, Regole r) {
        if (simbolo == null || simbolo.isBlank()) return new Esito(false, "", false);
        if (tipo == null || !tipo.trim().equalsIgnoreCase("Crypto")) return new Esito(false, "", false);
        String Scelta = scelte == null ? null : scelte.get(Chiave(simbolo, address, rete));
        if (SI.equalsIgnoreCase(Scelta)) return new Esito(true, "Scelto a mano", true);
        if (NO.equalsIgnoreCase(Scelta)) return new Esito(false, "Escluso a mano", true);
        String n = nome == null ? "" : nome.trim().toLowerCase(Locale.ROOT);
        String s = SimboloBase(simbolo).toLowerCase(Locale.ROOT);
        for (String x : r.esclusi()) if (!n.isEmpty() && n.startsWith(Min(x))) return new Esito(false, "", false);
        if (!n.isEmpty()) {
            for (String x : r.nomeInizia()) if (n.startsWith(Min(x))) return new Esito(true, "Nome che inizia con «" + x.trim() + "»", false);
            for (String x : r.nomeFinisce()) if (n.endsWith(Min(x))) return new Esito(true, "Nome che finisce con «" + x.trim() + "»", false);
            for (String x : r.nomeContiene()) if (n.contains(Min(x))) return new Esito(true, "Nome che contiene «" + x.trim() + "»", false);
        }
        for (String x : r.simboloInizia()) if (s.startsWith(Min(x))) return new Esito(true, "Simbolo che inizia con «" + x.trim() + "»", false);
        for (String x : r.simboloFinisce()) if (s.endsWith(Min(x))) return new Esito(true, "Simbolo che finisce con «" + x.trim() + "»", false);
        return new Esito(false, "", false);
    }

    private static String Min(String s) {
        return s.toLowerCase(Locale.ROOT);
    }

    /** Un riconoscitore con le scelte e le regole lette una volta sola, con la cache dei token già visti. */
    static final class Riconoscitore {
        private final Map<String, String> scelte;
        private final Regole regole;
        private final Map<String, Esito> cache = new HashMap<>();

        Riconoscitore(Map<String, String> scelte, Regole regole) {
            this.scelte = scelte == null ? Map.of() : scelte;
            this.regole = regole;
        }

        /** Con le scelte e le regole di adesso. */
        static Riconoscitore Attuale() {
            return new Riconoscitore(Scelte.get(), Regole());
        }

        Esito Esito(String simbolo, String nome, String tipo, String address, String rete) {
            String k = simbolo + "\u0000" + nome + "\u0000" + tipo + "\u0000" + address + "\u0000" + rete;
            return cache.computeIfAbsent(k, x -> Riconosci(simbolo, nome, tipo, address, rete, scelte, regole));
        }
    }
}
