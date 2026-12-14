package com.giacenzecrypto.giacenze_crypto;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;

/**
 * Saldo di un wallet Solana <b>di oggi</b> letto da Helius, per la colonna di confronto di "Giacenze a data"
 * ({@link GiacenzeBlockchain} fa lo stesso sulle reti EVM). Solo oggi: Solana non ha un saldo a un blocco passato, l'unico
 * saldo assoluto del passato sta dentro una transazione.
 * <p>
 * <b>Il SOL confrontato e' {@code getBalance} piu' il wSOL, e l'affitto dei conti token e' una differenza da spiegare.</b>
 * Ogni conto token trattiene circa 0,00203928 SOL che non stanno in {@code getBalance}. Se il programma li conta nel SOL del
 * wallet dipende da come il conto e' nato, e nello stesso archivio ci sono tutti e due i casi (provato su tre wallet veri il
 * 13/12/2026, dove il SOL del programma era uguale a {@code getBalance} al lamport nonostante i conti):
 * <ul>
 * <li>conto aperto dal wallet in una transazione importata dopo la correzione M13 ({@link Trans_Solana#VariazioneSolContiTokenPropri},
 * 17/10/2026): l'affitto non esce dal SOL del programma, che e' piu' alto di {@code getBalance};</li>
 * <li>conto aperto da un altro (airdrop) o importazione di prima di M13: il programma e {@code getBalance} coincidono.</li>
 * </ul>
 * Per questo la colonna scrive sempre il saldo reale. Se il programma ha di piu' e la differenza si ottiene sommando l'affitto
 * di alcuni conti, il testo porta in coda {@link #SUFFISSO_AFFITTO}: {@link GiacenzeBlockchain#Coincide} non lo legge come
 * numero e la riga non si colora, come per {@link GiacenzeExchange#IN_EARN}, ma la differenza si vede e non si nasconde.
 * Qualsiasi altra differenza resta un numero e si colora.
 * <p>
 * Un saldo non letto e' "n.d.", mai zero: se una delle tre chiamate fallisce nessuna riga riceve un valore. Un mint senza
 * conti vale zero solo quando tutte e tre hanno risposto. I token senza indirizzo del mint nell'archivio restano vuoti, come
 * sulle reti EVM. Senza logica grafica, la lettura e' separata dall'interpretazione perche' i test forniscono le risposte
 * senza rete.
 */
final class GiacenzeSolana {

    private GiacenzeSolana() {
    }

    static final String RETE = "SOL";
    static final String PROGRAMMA_TOKEN = "TokenkegQfeZyiNwAJbNbGKPFXCWuBvf9Ss623VQ5DA";
    static final String PROGRAMMA_TOKEN_2022 = "TokenzQdBNbLqP5VEhdkAS6EPFLC1PHnBqCXEpPxuEb";
    /** Coda del testo quando la differenza si spiega con l'affitto di conti token: la riga non si colora. */
    static final String SUFFISSO_AFFITTO = " affitto conti token)";
    private static final String HELIUS_RPC = "https://mainnet.helius-rpc.com/";
    private static final String OPZIONE_APIKEY = "ApiKey_Helius";
    private static final BigDecimal LAMPORT_PER_SOL = new BigDecimal(1_000_000_000);
    /** Oltre questo numero di somme possibili la ricerca dell'affitto si ferma: la differenza resta non spiegata. */
    private static final int LIMITE_SOMME = 200_000;

    /** L'indirizzo di un mint: base58 di 32-44 caratteri (e' quello che l'importazione scrive come address del token). */
    private static final java.util.regex.Pattern MINT = java.util.regex.Pattern.compile("[1-9A-HJ-NP-Za-km-z]{32,44}");

    /**
     * I saldi di un wallet.
     *
     * @param sol il saldo del wallet ({@code getBalance}), in SOL
     * @param wsol il SOL incartato (wSOL) nei conti del wallet: e' SOL in ogni caso
     * @param affitti i lamport che ogni conto token trattiene oltre ai token (il wSOL senza il suo importo), uno per conto
     * @param token quantita' per mint, sommando i conti dello stesso mint e i due programmi token, wSOL escluso
     */
    record Saldi(BigDecimal sol, BigDecimal wsol, List<Long> affitti, Map<String, BigDecimal> token) {

        /** Il SOL del wallet con il wSOL: la quantita' che la colonna scrive per la riga SOL. */
        BigDecimal SolReale() {
            return sol.add(wsol);
        }

        int conti() {
            return affitti.size();
        }
    }

    // ------------------------------------------------------------------------------------------------ quali righe

    /**
     * Il wallet di cui leggere il saldo, se la selezione di "Giacenze a data" lo permette: un singolo wallet Solana
     * ({@code "indirizzo (SOL)"}) col sotto-wallet {@link GiacenzeBlockchain#SOTTOWALLET_INDIRIZZO}, oppure "Tutti" quando
     * non ne ha altri (stessa regola delle reti EVM, {@link GiacenzeBlockchain#SottoWalletConfrontabile}).
     *
     * @return l'indirizzo, {@code null} se il confronto non si fa
     */
    static String IndirizzoDaLeggere(String Wallet, String SottoWallet, Collection<String> SottoWallets) {
        if (Wallet == null || !GiacenzeBlockchain.SottoWalletConfrontabile(SottoWallet, SottoWallets)) return null;
        String w = Wallet.trim();
        if (!Funzioni_WalletDeFi.isValidDefiWallet(w)) return null;
        String[] parti = w.split("\\(");
        if (parti.length != 2 || !RETE.equals(parti[1].replace(")", "").trim())) return null;
        return parti[0].trim();
    }

    /**
     * Come si legge una riga: SOL (address {@code SOL} o vuoto) e token con l'indirizzo del mint. Gli NFT, le righe non
     * Crypto e i token senza mint restano fuori, il wSOL pure (e' SOL e sta gia' nel SOL).
     */
    static GiacenzeBlockchain.TipoRiga Classifica(String Moneta, String Tipo, String Address) {
        if (!"Crypto".equalsIgnoreCase(Tipo)) return GiacenzeBlockchain.TipoRiga.ESCLUSA;
        String a = Address == null ? "" : Address.trim();
        if (Moneta != null && Moneta.trim().equalsIgnoreCase("SOL") && (a.isEmpty() || a.equalsIgnoreCase("SOL"))) {
            return GiacenzeBlockchain.TipoRiga.NATIVA;
        }
        if (MINT.matcher(a).matches() && !a.equals(Trans_Solana.MINT_WSOL)) return GiacenzeBlockchain.TipoRiga.TOKEN;
        return GiacenzeBlockchain.TipoRiga.ESCLUSA;
    }

    /**
     * Il testo di ogni riga da confrontare, per chiave. Le righe escluse non ci sono: restano vuote, non "n.d.".
     *
     * @param saldi {@code null} se la lettura non e' riuscita: tutte le righe diventano "n.d."
     * @param qtaArchivio la quantita' della riga nel programma, per chiave: serve a spiegare la differenza del SOL
     *        con l'affitto dei conti token
     */
    static Map<String, String> Testi(List<GiacenzeBlockchain.Richiesta> Righe, Saldi saldi, Map<String, String> qtaArchivio) {
        Map<String, String> testi = new LinkedHashMap<>();
        Map<String, BigDecimal> token = null;
        if (saldi != null) {
            //I mint sono base58 e quindi con maiuscole che contano, ma nessuno ne ha due che differiscono solo per quelle
            token = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            token.putAll(saldi.token());
        }
        for (GiacenzeBlockchain.Richiesta r : Righe) {
            GiacenzeBlockchain.TipoRiga tipo = Classifica(r.moneta(), r.tipo(), r.address());
            if (tipo == GiacenzeBlockchain.TipoRiga.ESCLUSA) continue;
            if (saldi == null) {
                testi.put(r.chiave(), GiacenzeBlockchain.NON_DISPONIBILE);
            } else if (tipo == GiacenzeBlockchain.TipoRiga.NATIVA) {
                testi.put(r.chiave(), TestoSol(saldi, qtaArchivio == null ? null : qtaArchivio.get(r.chiave())));
            } else {
                testi.put(r.chiave(), Testo(token.getOrDefault(r.address().trim(), BigDecimal.ZERO)));
            }
        }
        return testi;
    }

    private static String Testo(BigDecimal q) {
        return q.signum() == 0 ? "0" : q.stripTrailingZeros().toPlainString();
    }

    /**
     * Il testo della riga SOL: il saldo reale, con in coda l'affitto quando e' lui a spiegare perche' il programma ha di piu'.
     *
     * @param qtaArchivio la quantita' del programma, {@code null} se ignota
     */
    static String TestoSol(Saldi saldi, String qtaArchivio) {
        BigDecimal reale = saldi.SolReale();
        String testo = Testo(reale);
        if (qtaArchivio == null) return testo;
        BigDecimal archivio;
        try {
            archivio = new BigDecimal(qtaArchivio.trim());
        } catch (NumberFormatException ex) {
            return testo;
        }
        BigDecimal differenza = archivio.subtract(reale);
        if (differenza.signum() > 0 && AffittoSpiega(differenza, saldi.affitti())) {
            return testo + " (+" + Testo(differenza) + SUFFISSO_AFFITTO;
        }
        return testo;
    }

    /**
     * Vero se {@code differenza} (SOL) si ottiene sommando l'affitto di alcuni dei conti, ognuno al piu' una volta. Si
     * raggruppano i conti per valore (quasi tutti trattengono lo stesso importo), quindi la ricerca e' corta anche con
     * centinaia di conti.
     */
    static boolean AffittoSpiega(BigDecimal differenza, List<Long> affitti) {
        long cerco;
        try {
            cerco = differenza.multiply(LAMPORT_PER_SOL).toBigIntegerExact().longValueExact();
        } catch (ArithmeticException ex) {
            return false; //non e' un numero intero di lamport
        }
        if (cerco <= 0 || affitti.isEmpty()) return false;
        Map<Long, Integer> gruppi = new TreeMap<>();
        for (long a : affitti) {
            if (a > 0) gruppi.merge(a, 1, Integer::sum);
        }
        Set<Long> possibili = new HashSet<>();
        possibili.add(0L);
        for (Map.Entry<Long, Integer> g : gruppi.entrySet()) {
            Set<Long> nuovi = new HashSet<>(possibili);
            for (long somma : possibili) {
                for (int k = 1; k <= g.getValue(); k++) {
                    long s = somma + k * g.getKey();
                    if (s > cerco) break;
                    nuovi.add(s);
                }
            }
            if (nuovi.size() > LIMITE_SOMME) return false;
            possibili = nuovi;
        }
        return possibili.contains(cerco);
    }

    // ------------------------------------------------------------------------------------------------ interpretazione

    /**
     * Interpreta le tre risposte di Helius. Logica pura.
     *
     * @param balance risultato di {@code getBalance}
     * @param contiToken risultato di {@code getTokenAccountsByOwner} per il programma token (jsonParsed)
     * @param contiToken2022 lo stesso per Token-2022 (PYUSD, le posizioni Orca {@code _with_token_extensions}): senza, quei
     *        token sembrerebbero a zero
     * @throws IllegalArgumentException se una risposta non ha la forma attesa: mai un saldo inventato
     */
    static Saldi Interpreta(JsonElement balance, JsonElement contiToken, JsonElement contiToken2022) {
        if (balance == null || !balance.isJsonObject() || !balance.getAsJsonObject().has("value")
                || !balance.getAsJsonObject().get("value").isJsonPrimitive()) {
            throw new IllegalArgumentException("getBalance senza valore");
        }
        BigDecimal sol = new BigDecimal(balance.getAsJsonObject().get("value").getAsString()).divide(LAMPORT_PER_SOL);
        BigDecimal wsol = BigDecimal.ZERO;
        List<Long> affitti = new ArrayList<>();
        Map<String, BigDecimal> token = new HashMap<>();
        for (JsonElement risposta : new JsonElement[]{contiToken, contiToken2022}) {
            if (risposta == null || !risposta.isJsonObject() || !risposta.getAsJsonObject().has("value")
                    || !risposta.getAsJsonObject().get("value").isJsonArray()) {
                throw new IllegalArgumentException("getTokenAccountsByOwner senza elenco");
            }
            for (JsonElement el : risposta.getAsJsonObject().getAsJsonArray("value")) {
                JsonObject conto = el.getAsJsonObject().getAsJsonObject("account");
                long lamport = conto.get("lamports").getAsLong();
                JsonObject info = conto.getAsJsonObject("data").getAsJsonObject("parsed").getAsJsonObject("info");
                String mint = info.get("mint").getAsString();
                JsonObject q = info.getAsJsonObject("tokenAmount");
                //amount e decimals, mai uiAmount: e' un double
                BigDecimal importo = new BigDecimal(q.get("amount").getAsString()).movePointLeft(q.get("decimals").getAsInt());
                if (mint.equals(Trans_Solana.MINT_WSOL)) {
                    //Il wSOL e' SOL: il suo importo si somma al saldo, dei lamport del conto resta da spiegare solo l'affitto
                    wsol = wsol.add(importo);
                    affitti.add(lamport - importo.multiply(LAMPORT_PER_SOL).longValue());
                } else {
                    affitti.add(lamport);
                    token.merge(mint, importo, BigDecimal::add);
                }
            }
        }
        return new Saldi(sol, wsol, affitti, token);
    }

    // ------------------------------------------------------------------------------------------------ rete

    /** Vero se c'e' una ApiKey Helius: senza non si legge Solana e la colonna non compare. */
    static boolean Configurato() {
        return ChiaveHelius() != null;
    }

    private static String ChiaveHelius() {
        try {
            String k = DatabaseH2.Opzioni_Leggi(OPZIONE_APIKEY);
            return k == null || k.isBlank() ? null : k.trim();
        } catch (RuntimeException ex) {
            return null; //database non leggibile (strumenti di prova)
        }
    }

    /**
     * Le tre chiamate. Il saldo del wallet e i conti token si leggono in momenti diversi: una transazione nel mezzo da' una
     * differenza che sparisce rileggendo, quindi non e' un errore del programma.
     */
    static Saldi Leggi(String Indirizzo, OKX_WalletCarta.Rpc rpc) throws Exception {
        JsonArray p1 = new JsonArray();
        p1.add(Indirizzo);
        JsonElement balance = rpc.chiama("getBalance", p1);
        JsonElement t1 = rpc.chiama("getTokenAccountsByOwner", ParametriConti(Indirizzo, PROGRAMMA_TOKEN));
        JsonElement t2 = rpc.chiama("getTokenAccountsByOwner", ParametriConti(Indirizzo, PROGRAMMA_TOKEN_2022));
        return Interpreta(balance, t1, t2);
    }

    private static JsonArray ParametriConti(String Indirizzo, String Programma) {
        JsonArray p = new JsonArray();
        p.add(Indirizzo);
        JsonObject filtro = new JsonObject();
        filtro.addProperty("programId", Programma);
        p.add(filtro);
        JsonObject codifica = new JsonObject();
        codifica.addProperty("encoding", "jsonParsed");
        p.add(codifica);
        return p;
    }

    /** Validita' della lettura: la tabella si ricalcola spesso, Helius non va chiamato ogni volta. */
    static final long DURATA_LETTURA_MS = TimeUnit.MINUTES.toMillis(5);
    private static final Map<String, Object[]> CACHE = new HashMap<>(); //indirizzo -> {istante, Saldi}

    /**
     * Legge i saldi di oggi con la chiave Helius dell'utente, tenendo la lettura per {@link #DURATA_LETTURA_MS}. Pensata per
     * un thread di background.
     *
     * @param Avvisi dove aggiungere cosa e' andato storto (mai la chiave)
     * @return {@code null} se la lettura non e' riuscita
     */
    static synchronized Saldi Leggi(String Indirizzo, List<String> Avvisi) {
        Object[] c = CACHE.get(Indirizzo);
        if (c != null && System.currentTimeMillis() - (Long) c[0] < DURATA_LETTURA_MS) return (Saldi) c[1];
        String chiave = ChiaveHelius();
        if (chiave == null) {
            Avvisi.add("manca la ApiKey Helius");
            return null;
        }
        if (!Funzioni.CeConnessioneInternet()) {
            Avvisi.add("nessuna connessione");
            return null;
        }
        try {
            Saldi s = Leggi(Indirizzo, OKX_WalletCarta.RpcNodo(HELIUS_RPC + "?api-key=" + chiave));
            CACHE.put(Indirizzo, new Object[]{System.currentTimeMillis(), s});
            Avvisi.add("SOL " + s.sol().toPlainString() + " + wSOL " + s.wsol().toPlainString() + ", " + s.conti()
                    + " conti token, " + s.token().size() + " mint con saldo o conto");
            return s;
        } catch (Exception ex) {
            Avvisi.add("lettura non riuscita: " + String.valueOf(ex.getMessage()).replace(chiave, "***"));
            return null;
        }
    }
}
