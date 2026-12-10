package com.giacenzecrypto.giacenze_crypto;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Il valore in euro di una posizione di liquidità (NFT Orca Whirlpool, Uniswap V3 e simili) a un istante, per le valutazioni a moneta
 * singola: Giacenze a data, quadro W/RW, valori di fine anno e soglia del quadro RT (decisione D-P12 dell'utente dell'08/12/2026,
 * {@code Analisi_Token_Posizione_Pool.md}). Entra da {@link Prezzi#DammiPrezzoInfoTransazione} solo quando nessuna fonte ha un prezzo,
 * quindi il prezzo messo a mano vince sempre, zero compreso.
 *
 * <p>Il metodo è quello di Uniswap V3, uguale per Orca: con liquidità {@code L}, estremi {@code tickLower/tickUpper} e prezzo del pool
 * {@code P} (token B per token A, in unità minime) la posizione contiene {@code A = L(1/√P − 1/√Pb)} e {@code B = L(√P − √Pa)}, con
 * {@code √P} tenuto dentro l'intervallo. Il valore è A per il prezzo di A più B per il prezzo di B, presi come per ogni altra moneta.
 * <ul>
 * <li><b>Orca</b>: L e intervallo si leggono dalle transazioni delle righe dell'NFT (istruzioni del programma Whirlpool, argomenti in
 *     chiaro), P è il rapporto dei prezzi di mercato dei due token. Le commissioni non raccolte restano fuori: Solana non dà lo stato
 *     passato di un account.</li>
 * <li><b>EVM</b>: dal nodo con lo stato storico al blocco della data ({@code positions}, {@code slot0}, crescita delle commissioni),
 *     commissioni non raccolte comprese. Senza nodo storico: L dai dati delle righe, intervallo da {@code positions} di oggi, P dal
 *     mercato, senza commissioni.</li>
 * </ul>
 * Qualunque dato mancante o istruzione non letta dà {@code null} (valore non disponibile), mai zero: zero solo per una posizione che
 * alla data è vuota. Logica senza Swing, rete e prezzi sostituibili nei test.
 */
final class ValorePosizioniLiquidita {

    private ValorePosizioniLiquidita() {
    }

    static final String PROGRAMMA_WHIRLPOOL = "whirLbMiicVdio4qvUfM5KAg6Ct8VwpYzGff3uctyCc";
    static final String WSOL = "So11111111111111111111111111111111111111112";
    private static final MathContext MC = new MathContext(60, RoundingMode.HALF_EVEN);
    private static final BigInteger DUE_128 = BigInteger.ONE.shiftLeft(128);
    private static final BigInteger DUE_256 = BigInteger.ONE.shiftLeft(256);
    private static final BigDecimal DUE_96 = new BigDecimal(BigInteger.ONE.shiftLeft(96));
    private static final BigDecimal BASE_TICK = new BigDecimal("1.0001");
    private static final String HELIUS_RPC = "https://mainnet.helius-rpc.com/";

    /** Selettori dei contratti EVM (keccak delle firme, verificati l'08/12/2026). */
    static final String SEL_POSITIONS = "0x99fbab88", SEL_FACTORY = "0xc45a0155", SEL_GETPOOL = "0x1698ee82",
            SEL_GETPOOL_SPACING = "0x28af8d0b", SEL_SLOT0 = "0x3850c7bd", SEL_FEE_GLOBAL0 = "0xf3058399",
            SEL_FEE_GLOBAL1 = "0x46141319", SEL_TICKS = "0xf30dba93", SEL_DECIMALS = "0x313ce567", SEL_SYMBOL = "0x95d89b41";

    // ------------------------------------------------------------------------------------------------------ dipendenze

    /** L'accesso alla rete, sostituibile nei test. */
    interface Fonte {
        /** {@code getTransaction} (codifica json), {@code null} se la transazione non esiste */
        JsonObject TransazioneSolana(String firma) throws Exception;

        /** i dati grezzi di un account Solana, {@code null} se non esiste */
        byte[] AccountSolana(String indirizzo) throws Exception;

        int DecimaliSolana(String mint) throws Exception;

        /** {@code eth_call} di sola lettura al blocco ({@code latest} o esadecimale): la risposta, {@code null} se il contratto rifiuta */
        String ChiamataEvm(String rete, String contratto, String dati, String blocco) throws Exception;

        /** l'ultimo blocco con timestamp strettamente minore di {@code secondo} */
        long BloccoPrima(String rete, long secondo) throws Exception;

        /** vero se i nodi della rete hanno lo stato storico */
        boolean ConStorico(String rete);
    }

    /** Il prezzo unitario in euro di un token a un istante, {@code null} se non c'è. */
    interface Prezzatore {
        BigDecimal PrezzoUnitario(Moneta m, long istante);
    }

    /** Cache chiave-valore dei dati che non cambiano più (transazioni, account dei pool, stato EVM a un blocco passato). */
    interface Cache {
        String Leggi(String chiave);

        void Scrivi(String chiave, String valore);
    }

    static volatile Fonte Rete = new FonteRete();
    static volatile Prezzatore PrezziToken = ValorePosizioniLiquidita::PrezzoDalProgramma;
    static volatile Cache Memoria = new CacheDatabase();

    // ------------------------------------------------------------------------------------------------------ ingresso

    /** Esito del calcolo: valore di una posizione intera e nota per l'utente. */
    record Esito(BigDecimal valore, String nota) {
    }

    /**
     * Il prezzo dell'NFT di una posizione di liquidità all'istante, come lo restituirebbe una fonte di prezzi; {@code null} se
     * {@code nft} non è una posizione dell'archivio o se un dato manca.
     */
    static Prezzi.InfoPrezzo Valore(Moneta nft, long Istante) {
        if (nft == null || nft.Moneta == null || nft.Tipo == null || !nft.Tipo.trim().equalsIgnoreCase("NFT")) return null;
        String Nome = nft.Moneta.trim();
        Indice I = Indice();
        List<String[]> Righe = I.posizioni.get(Nome);
        if (Righe == null || Righe.isEmpty()) return null;
        //Il valore non si tiene in memoria: dipende dai prezzi dei token, che l'utente può cambiare. Si tengono in cache solo i dati letti
        //dalla blockchain, che non cambiano più
        Esito e;
        try {
            e = Orca(Nome, Righe) ? CalcolaOrca(Nome, Righe, Istante, I) : CalcolaEvm(Nome, Righe, Istante, I);
        } catch (Exception ex) {
            //Mai il messaggio intero: un errore del nodo Helius può contenere l'indirizzo con la chiave
            LoggerGC.ScriviErrore("Valore della posizione " + Nome + " non calcolato: " + ex.getClass().getSimpleName());
            e = null;
        }
        if (e == null) return null;
        BigDecimal Qta = BigDecimal.ONE;
        try {
            if (nft.Qta != null && !nft.Qta.isBlank()) Qta = new BigDecimal(nft.Qta.trim()).abs();
        } catch (NumberFormatException ignore) {
            //quantità non numerica: vale la posizione intera
        }
        Prezzi.InfoPrezzo IP = new Prezzi.InfoPrezzo();
        IP.Moneta = Nome;
        IP.Qta = Qta;
        IP.prezzoUnitario = e.valore();
        IP.prezzoQta = e.valore().multiply(Qta).abs();
        IP.timestamp = Istante;
        IP.Fonte = e.nota();
        return IP;
    }

    /**
     * Dimentica l'indice delle righe. Nel programma non serve: l'indice si rifà da solo quando cambia {@link Principale#VersioneMovimenti}
     * (a ogni {@code Funzioni_AggiornaTutto}); serve ai test, che cambiano le righe senza.
     */
    static synchronized void Dimentica() {
        IndiceCorrente = null;
    }

    private static boolean Orca(String Nome, List<String[]> Righe) {
        if (Nome.startsWith("OWP")) return true;
        for (String[] v : Righe) {
            String n = (Nome.equals(v[8].trim()) ? v[25] : v[27]);
            n = n == null ? "" : n.trim().toLowerCase(Locale.ROOT);
            if (n.startsWith("owp") || n.contains("orca")) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------------------------------------------ indice delle righe

    /** Righe delle posizioni per nome dell'NFT, e simbolo e tipo di ogni token per indirizzo, ricavati dai movimenti. */
    record Indice(Map<String, List<String[]>> posizioni, Map<String, String[]> token) {
    }

    private static Indice IndiceCorrente;
    private static Object IndiceDi;
    private static int IndiceDimensione = -1;
    private static long IndiceVersione = -1;

    static synchronized Indice Indice() {
        Map<String, String[]> m = Principale.MappaCryptoWallet;
        if (IndiceCorrente != null && IndiceDi == m && IndiceDimensione == m.size() && IndiceVersione == Principale.VersioneMovimenti) {
            return IndiceCorrente;
        }
        Map<String, List<String[]>> Pos = new HashMap<>();
        Map<String, String[]> Tok = new HashMap<>();
        for (String[] v : m.values()) {
            if (v == null || v.length < 29) continue;
            boolean U = PosizioniLiquidita.Gamba(v, true), E = PosizioniLiquidita.Gamba(v, false);
            if (U) Pos.computeIfAbsent(v[8].trim(), k -> new ArrayList<>()).add(v);
            if (E && !(U && v[8].trim().equals(v[11].trim()))) Pos.computeIfAbsent(v[11].trim(), k -> new ArrayList<>()).add(v);
            if (!U && v[26] != null && !v[26].isBlank() && !"NFT".equalsIgnoreCase(v[9].trim())) {
                Tok.putIfAbsent(v[26].trim().toLowerCase(Locale.ROOT), new String[]{v[8].trim(), v[9].trim()});
            }
            if (!E && v[28] != null && !v[28].isBlank() && !"NFT".equalsIgnoreCase(v[12].trim())) {
                Tok.putIfAbsent(v[28].trim().toLowerCase(Locale.ROOT), new String[]{v[11].trim(), v[12].trim()});
            }
        }
        IndiceCorrente = new Indice(Pos, Tok);
        IndiceDi = m;
        IndiceDimensione = m.size();
        IndiceVersione = Principale.VersioneMovimenti;
        return IndiceCorrente;
    }

    /** Il token per indirizzo e rete, col simbolo dell'archivio se c'è (i prezzi a mano e gli alias lo trovano). */
    private static Moneta Token(String Indirizzo, String Rete, String SimboloDiRiserva, Indice I) {
        Moneta m = new Moneta();
        m.Qta = "1";
        m.Rete = Rete;
        m.Tipo = "Crypto";
        if (Rete.equals("SOL") && WSOL.equals(Indirizzo)) {
            m.Moneta = "SOL";
            m.MonetaAddress = "SOL";
            return m;
        }
        String[] t = I.token().get(Indirizzo.toLowerCase(Locale.ROOT));
        m.MonetaAddress = Indirizzo;
        m.Moneta = t != null ? t[0] : SimboloDiRiserva;
        if (t != null && !t[1].isBlank()) m.Tipo = t[1];
        return m;
    }

    private static BigDecimal PrezzoDalProgramma(Moneta m, long Istante) {
        Prezzi.InfoPrezzo IP = Prezzi.DammiPrezzoInfoTransazione(m, null, Istante, m.Rete, "");
        if (IP == null) return null;
        if (IP.prezzoUnitario != null && IP.prezzoUnitario.signum() > 0) return IP.prezzoUnitario;
        if (IP.prezzoQta != null && IP.Qta != null && IP.Qta.signum() != 0) return IP.prezzoQta.divide(IP.Qta.abs(), MC);
        return null;
    }

    // ------------------------------------------------------------------------------------------------------ matematica

    /** {@code √(1.0001^tick)}. */
    static BigDecimal RadiceTick(int Tick) {
        BigDecimal p = Tick >= 0 ? BASE_TICK.pow(Tick, MC) : BigDecimal.ONE.divide(BASE_TICK.pow(-Tick, MC), MC);
        return p.sqrt(MC);
    }

    /**
     * Le quantità di token A e B (unità minime) di una posizione con liquidità {@code L} fra i due tick, a prezzo {@code √P} (unità
     * minime di B per unità minima di A).
     */
    static BigDecimal[] Quantita(BigInteger L, int TickBasso, int TickAlto, BigDecimal RadiceP) {
        BigDecimal Lb = new BigDecimal(L);
        BigDecimal sa = RadiceTick(TickBasso), sb = RadiceTick(TickAlto);
        BigDecimal sp = RadiceP.max(sa).min(sb);
        BigDecimal A = Lb.multiply(BigDecimal.ONE.divide(sp, MC).subtract(BigDecimal.ONE.divide(sb, MC)), MC);
        BigDecimal B = Lb.multiply(sp.subtract(sa), MC);
        return new BigDecimal[]{A.max(BigDecimal.ZERO), B.max(BigDecimal.ZERO)};
    }

    /**
     * Commissioni maturate e non raccolte di una posizione Uniswap V3 (unità minime di un token): quelle già assegnate
     * ({@code tokensOwed}) più {@code L · (crescita dentro l'intervallo − ultima registrata) / 2^128}, con l'aritmetica modulo 2^256 dei
     * contratti.
     */
    static BigInteger Commissioni(BigInteger L, int TickCorrente, int TickBasso, int TickAlto, BigInteger CrescitaGlobale,
            BigInteger FuoriBasso, BigInteger FuoriAlto, BigInteger UltimaDentro, BigInteger GiaDovute) {
        BigInteger Sotto = TickCorrente >= TickBasso ? FuoriBasso : CrescitaGlobale.subtract(FuoriBasso).mod(DUE_256);
        BigInteger Sopra = TickCorrente < TickAlto ? FuoriAlto : CrescitaGlobale.subtract(FuoriAlto).mod(DUE_256);
        BigInteger Dentro = CrescitaGlobale.subtract(Sotto).subtract(Sopra).mod(DUE_256);
        BigInteger Nuove = L.multiply(Dentro.subtract(UltimaDentro).mod(DUE_256)).divide(DUE_128);
        return GiaDovute.add(Nuove);
    }

    private static String Testo(BigDecimal q) {
        java.text.DecimalFormat f = new java.text.DecimalFormat("#,##0.######", java.text.DecimalFormatSymbols.getInstance(Locale.ITALY));
        return f.format(q.round(new MathContext(6, RoundingMode.HALF_UP)));
    }

    // ------------------------------------------------------------------------------------------------------ Orca

    /** Gli effetti di una transazione su una posizione Orca. */
    record EventiOrca(long Tempo, String Posizione, String Pool, Integer TickBasso, Integer TickAlto, BigInteger DeltaL) {
        String Testo() {
            return Tempo + "|" + N(Posizione) + "|" + N(Pool) + "|" + N(TickBasso) + "|" + N(TickAlto) + "|" + DeltaL;
        }

        static EventiOrca Da(String s) {
            String[] p = s.split("\\|", -1);
            if (p.length != 6) return null;
            try {
                return new EventiOrca(Long.parseLong(p[0]), V(p[1]), V(p[2]), p[3].isEmpty() ? null : Integer.valueOf(p[3]),
                        p[4].isEmpty() ? null : Integer.valueOf(p[4]), new BigInteger(p[5]));
            } catch (NumberFormatException ex) {
                return null;
            }
        }

        private static String N(Object o) {
            return o == null ? "" : o.toString();
        }

        private static String V(String s) {
            return s.isEmpty() ? null : s;
        }
    }

    private static final Map<String, String> DISCRIMINATORI = new HashMap<>();
    /** Istruzioni che non cambiano la liquidità della posizione. */
    private static final Set<String> SENZA_EFFETTO = Set.of("collect_fees", "collect_fees_v2", "collect_reward", "collect_reward_v2",
            "update_fees_and_rewards", "close_position", "close_position_with_token_extensions", "swap", "swap_v2", "two_hop_swap",
            "two_hop_swap_v2", "lock_position", "transfer_locked_position");

    static {
        for (String n : new String[]{"open_position", "open_position_with_metadata", "open_position_with_token_extensions",
            "increase_liquidity", "increase_liquidity_v2", "decrease_liquidity", "decrease_liquidity_v2",
            "increase_liquidity_by_token_amounts_v2", "collect_fees", "collect_fees_v2", "collect_reward", "collect_reward_v2",
            "update_fees_and_rewards", "close_position", "close_position_with_token_extensions", "swap", "swap_v2", "two_hop_swap",
            "two_hop_swap_v2", "lock_position", "transfer_locked_position"}) {
            DISCRIMINATORI.put(Discriminatore(n), n);
        }
    }

    static String Discriminatore(String Nome) {
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(("global:" + Nome).getBytes(StandardCharsets.UTF_8));
            StringBuilder s = new StringBuilder();
            for (int i = 0; i < 8; i++) s.append(String.format("%02x", h[i]));
            return s.toString();
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static Esito CalcolaOrca(String Nome, List<String[]> Righe, long Istante, Indice I) throws Exception {
        String Mint = MintOrca(Nome, Righe);
        if (Mint == null) return null;
        LinkedHashSet<String> Firme = new LinkedHashSet<>();
        for (String[] v : Righe) {
            if (v[24] == null || v[24].isBlank()) continue;
            //Una riga di sicuro dopo l'istante non serve: la data della riga è al minuto
            if (FunzioniDate.ConvertiDatainLongMinuto(v[1]) >= Istante + 60_000L) continue;
            Firme.add(v[24].trim());
        }
        String Posizione = null, Pool = null;
        Integer Basso = null, Alto = null;
        BigInteger L = BigInteger.ZERO;
        for (String Firma : Firme) {
            EventiOrca e = EventiOrca(Firma, Mint, Posizione);
            if (e == null) return null;
            if (e.Tempo() * 1000L >= Istante) continue;
            if (e.Posizione() != null && Posizione == null) {
                Posizione = e.Posizione();
                Pool = e.Pool();
                Basso = e.TickBasso();
                Alto = e.TickAlto();
            }
            if (Posizione == null) return null;     //la prima transazione non apre la posizione: non si sa nulla
            if (e.Pool() != null && !e.Pool().equals(Pool)) return null;
            L = L.add(e.DeltaL());
        }
        if (Posizione == null || Basso == null || Alto == null) return null;
        if (L.signum() <= 0) return new Esito(BigDecimal.ZERO, "posizione vuota alla data");
        String[] P = PoolOrca(Pool);
        if (P == null) return null;
        int DecA = Integer.parseInt(P[2]), DecB = Integer.parseInt(P[3]);
        Moneta A = Token(P[0], "SOL", P[0], I), B = Token(P[1], "SOL", P[1], I);
        BigDecimal PrezzoA = PrezziToken.PrezzoUnitario(A, Istante), PrezzoB = PrezziToken.PrezzoUnitario(B, Istante);
        if (PrezzoA == null || PrezzoB == null || PrezzoA.signum() <= 0 || PrezzoB.signum() <= 0) return null;
        //Prezzo del pool dal mercato: B per A in unità minime
        BigDecimal Grezzo = PrezzoA.divide(PrezzoB, MC).multiply(BigDecimal.TEN.pow(DecB - DecA, MC), MC);
        BigDecimal[] Q = Quantita(L, Basso, Alto, Grezzo.sqrt(MC));
        BigDecimal QA = Q[0].movePointLeft(DecA), QB = Q[1].movePointLeft(DecB);
        BigDecimal Valore = QA.multiply(PrezzoA, MC).add(QB.multiply(PrezzoB, MC)).setScale(8, RoundingMode.HALF_UP);
        return new Esito(Valore, "posizione: " + Testo(QA) + " " + A.Moneta + " + " + Testo(QB) + " " + B.Moneta
                + ", senza commissioni non raccolte");
    }

    private static String MintOrca(String Nome, List<String[]> Righe) {
        for (String[] v : Righe) {
            String a = Nome.equals(v[8].trim()) ? v[26] : v[28];
            if (a != null && a.trim().matches("[1-9A-HJ-NP-Za-km-z]{32,44}")) return a.trim();
        }
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\(([1-9A-HJ-NP-Za-km-z]{32,44})\\)").matcher(Nome);
        return m.find() ? m.group(1) : null;
    }

    /**
     * Gli effetti della transazione {@code Firma} sulla posizione dell'NFT {@code Mint}: apertura (posizione, pool, tick) e variazione
     * della liquidità. {@code null} se la transazione non si legge o se tocca la posizione con un'istruzione che non si sa leggere.
     *
     * @param Posizione l'account della posizione, se già noto dall'apertura
     */
    static EventiOrca EventiOrca(String Firma, String Mint, String Posizione) throws Exception {
        String Chiave = "POSLP|ORCA|" + Firma + "|" + Mint + "|" + (Posizione == null ? "" : Posizione);
        String c = Memoria.Leggi(Chiave);
        if (c != null) {
            EventiOrca e = EventiOrca.Da(c);
            if (e != null) return e;
        }
        JsonObject t = Rete.TransazioneSolana(Firma);
        if (t == null) return null;
        EventiOrca e = LeggiEventiOrca(t, Mint, Posizione);
        if (e != null) Memoria.Scrivi(Chiave, e.Testo());
        return e;
    }

    /** Lettura di una transazione Solana in codifica json (separata per i test). */
    static EventiOrca LeggiEventiOrca(JsonObject t, String Mint, String Posizione) {
        long Tempo = t.has("blockTime") && !t.get("blockTime").isJsonNull() ? t.get("blockTime").getAsLong() : -1;
        if (Tempo < 0) return null;
        JsonObject Meta = t.getAsJsonObject("meta");
        JsonObject Msg = t.getAsJsonObject("transaction").getAsJsonObject("message");
        //Una transazione fallita non ha effetti
        if (Meta != null && Meta.has("err") && !Meta.get("err").isJsonNull()) {
            return new EventiOrca(Tempo, null, null, null, null, BigInteger.ZERO);
        }
        List<String> Chiavi = new ArrayList<>();
        for (JsonElement k : Msg.getAsJsonArray("accountKeys")) Chiavi.add(k.isJsonObject() ? k.getAsJsonObject().get("pubkey").getAsString() : k.getAsString());
        if (Meta != null && Meta.has("loadedAddresses") && Meta.get("loadedAddresses").isJsonObject()) {
            JsonObject la = Meta.getAsJsonObject("loadedAddresses");
            for (String g : new String[]{"writable", "readonly"}) {
                if (la.has(g)) for (JsonElement k : la.getAsJsonArray(g)) Chiavi.add(k.getAsString());
            }
        }
        List<JsonObject> Istruzioni = new ArrayList<>();
        for (JsonElement i : Msg.getAsJsonArray("instructions")) Istruzioni.add(i.getAsJsonObject());
        if (Meta != null && Meta.has("innerInstructions") && Meta.get("innerInstructions").isJsonArray()) {
            for (JsonElement g : Meta.getAsJsonArray("innerInstructions")) {
                for (JsonElement i : g.getAsJsonObject().getAsJsonArray("instructions")) Istruzioni.add(i.getAsJsonObject());
            }
        }
        String Pos = Posizione, Pool = null;
        Integer Basso = null, Alto = null;
        BigInteger Delta = BigInteger.ZERO;
        boolean Apre = false;
        for (JsonObject i : Istruzioni) {
            int pi = i.get("programIdIndex").getAsInt();
            if (pi >= Chiavi.size() || !PROGRAMMA_WHIRLPOOL.equals(Chiavi.get(pi))) continue;
            List<String> Acc = new ArrayList<>();
            for (JsonElement a : i.getAsJsonArray("accounts")) {
                int x = a.getAsInt();
                Acc.add(x < Chiavi.size() ? Chiavi.get(x) : "");
            }
            byte[] d = Base58(i.get("data").getAsString());
            if (d == null || d.length < 8) return null;
            StringBuilder hx = new StringBuilder();
            for (int k = 0; k < 8; k++) hx.append(String.format("%02x", d[k]));
            String Nome = DISCRIMINATORI.get(hx.toString());
            if (Nome != null && Nome.startsWith("open_position")) {
                if (Acc.size() < (Nome.equals("open_position_with_metadata") ? 7 : 6) || !Mint.equals(Acc.get(3))) continue;
                int Off = Nome.equals("open_position") ? 1 : Nome.equals("open_position_with_metadata") ? 2 : 0;
                if (d.length < 8 + Off + 8) return null;
                Basso = Int32(d, 8 + Off);
                Alto = Int32(d, 12 + Off);
                Pos = Acc.get(2);
                Pool = Acc.get(Nome.equals("open_position_with_metadata") ? 6 : 5);
                Apre = true;
                continue;
            }
            if (Pos == null || !Acc.contains(Pos)) continue;
            if (Nome == null || Nome.equals("increase_liquidity_by_token_amounts_v2")) return null;
            if (Nome.startsWith("increase_liquidity") || Nome.startsWith("decrease_liquidity")) {
                int IndicePos = Nome.endsWith("_v2") ? 5 : 3;
                if (Acc.size() <= IndicePos || !Pos.equals(Acc.get(IndicePos)) || d.length < 24) return null;
                if (Pool != null && !Pool.equals(Acc.get(0))) return null;
                if (Pool == null) Pool = Acc.get(0);
                BigInteger L = U128(d, 8);
                Delta = Nome.startsWith("increase") ? Delta.add(L) : Delta.subtract(L);
                continue;
            }
            if (!SENZA_EFFETTO.contains(Nome)) return null;
        }
        return new EventiOrca(Tempo, Apre ? Pos : null, Pool, Basso, Alto, Delta);
    }

    /** Mint e decimali dei due token di un whirlpool: {@code {mintA, mintB, decA, decB}}. */
    private static String[] PoolOrca(String Pool) throws Exception {
        String Chiave = "POSLP|ORCAPOOL|" + Pool;
        String c = Memoria.Leggi(Chiave);
        if (c != null && c.split("\\|").length == 4) return c.split("\\|");
        byte[] d = Rete.AccountSolana(Pool);
        if (d == null || d.length < 213) return null;
        String MintA = Base58(java.util.Arrays.copyOfRange(d, 101, 133)), MintB = Base58(java.util.Arrays.copyOfRange(d, 181, 213));
        int DecA = Rete.DecimaliSolana(MintA), DecB = Rete.DecimaliSolana(MintB);
        String[] r = {MintA, MintB, Integer.toString(DecA), Integer.toString(DecB)};
        Memoria.Scrivi(Chiave, String.join("|", r));
        return r;
    }

    private static int Int32(byte[] d, int o) {
        return (d[o] & 0xff) | (d[o + 1] & 0xff) << 8 | (d[o + 2] & 0xff) << 16 | (d[o + 3] & 0xff) << 24;
    }

    private static BigInteger U128(byte[] d, int o) {
        byte[] be = new byte[17];
        for (int k = 0; k < 16; k++) be[16 - k] = d[o + k];
        return new BigInteger(be);
    }

    private static final String ALFABETO = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz";

    static byte[] Base58(String s) {
        BigInteger n = BigInteger.ZERO;
        for (char ch : s.toCharArray()) {
            int i = ALFABETO.indexOf(ch);
            if (i < 0) return null;
            n = n.multiply(BigInteger.valueOf(58)).add(BigInteger.valueOf(i));
        }
        byte[] b = n.toByteArray();
        if (b.length > 1 && b[0] == 0) b = java.util.Arrays.copyOfRange(b, 1, b.length);
        if (n.signum() == 0) b = new byte[0];
        int Zeri = 0;
        while (Zeri < s.length() && s.charAt(Zeri) == '1') Zeri++;
        byte[] r = new byte[Zeri + b.length];
        System.arraycopy(b, 0, r, Zeri, b.length);
        return r;
    }

    static String Base58(byte[] b) {
        BigInteger n = new BigInteger(1, b);
        StringBuilder s = new StringBuilder();
        while (n.signum() > 0) {
            BigInteger[] qr = n.divideAndRemainder(BigInteger.valueOf(58));
            s.insert(0, ALFABETO.charAt(qr[1].intValue()));
            n = qr[0];
        }
        for (byte x : b) {
            if (x != 0) break;
            s.insert(0, '1');
        }
        return s.toString();
    }

    // ------------------------------------------------------------------------------------------------------ EVM

    /** Lo stato di una posizione EVM a un blocco. */
    record StatoEvm(String Token0, String Token1, int Dec0, int Dec1, int TickBasso, int TickAlto, BigInteger L, BigInteger RadicePX96,
            BigInteger Comm0, BigInteger Comm1) {
        String Testo() {
            return String.join("|", Token0, Token1, "" + Dec0, "" + Dec1, "" + TickBasso, "" + TickAlto, L.toString(), RadicePX96.toString(),
                    Comm0.toString(), Comm1.toString());
        }

        static StatoEvm Da(String s) {
            String[] p = s.split("\\|", -1);
            if (p.length != 10) return null;
            try {
                return new StatoEvm(p[0], p[1], Integer.parseInt(p[2]), Integer.parseInt(p[3]), Integer.parseInt(p[4]),
                        Integer.parseInt(p[5]), new BigInteger(p[6]), new BigInteger(p[7]), new BigInteger(p[8]), new BigInteger(p[9]));
            } catch (NumberFormatException ex) {
                return null;
            }
        }
    }

    private static Esito CalcolaEvm(String Nome, List<String[]> Righe, long Istante, Indice I) throws Exception {
        IdentitaNFT.Identita Id = IdentitaNFT.Leggi(Nome);
        if (Id == null || Id.tokenId() == null || Id.rete() == null || Id.address() == null) return null;
        String Rete_ = Id.rete(), Npm = Id.address();
        BigInteger TokenId = new BigInteger(Id.tokenId());
        StatoEvm S = null;
        if (Rete.ConStorico(Rete_)) {
            try {
                long Blocco = Rete.BloccoPrima(Rete_, Istante / 1000L);
                S = StatoEvm(Rete_, Npm, TokenId, "0x" + Long.toHexString(Blocco), Istante < System.currentTimeMillis() - 3_600_000L);
            } catch (Exception ex) {
                LoggerGC.ScriviErrore("Stato storico della posizione " + Nome + " non letto: " + ex.getClass().getSimpleName());
                S = null;
            }
        }
        if (S != null) {
            if (S.L().signum() == 0 && S.Comm0().signum() == 0 && S.Comm1().signum() == 0) {
                return new Esito(BigDecimal.ZERO, "posizione vuota alla data");
            }
            BigDecimal[] Q = Quantita(S.L(), S.TickBasso(), S.TickAlto(), new BigDecimal(S.RadicePX96()).divide(DUE_96, MC));
            BigDecimal Q0 = Q[0].add(new BigDecimal(S.Comm0())).movePointLeft(S.Dec0());
            BigDecimal Q1 = Q[1].add(new BigDecimal(S.Comm1())).movePointLeft(S.Dec1());
            Moneta T0 = Token(S.Token0(), Rete_, Simbolo(Rete_, S.Token0()), I), T1 = Token(S.Token1(), Rete_, Simbolo(Rete_, S.Token1()), I);
            BigDecimal Valore = BigDecimal.ZERO;
            if (Q0.signum() > 0) {
                BigDecimal p = PrezziToken.PrezzoUnitario(T0, Istante);
                if (p == null) return null;
                Valore = Valore.add(Q0.multiply(p, MC));
            }
            if (Q1.signum() > 0) {
                BigDecimal p = PrezziToken.PrezzoUnitario(T1, Istante);
                if (p == null) return null;
                Valore = Valore.add(Q1.multiply(p, MC));
            }
            return new Esito(Valore.setScale(8, RoundingMode.HALF_UP), "posizione: " + Testo(Q0) + " " + T0.Moneta + " + " + Testo(Q1) + " "
                    + T1.Moneta + ", commissioni non raccolte comprese");
        }
        return CalcolaEvmSenzaStorico(Nome, Righe, Istante, I, Rete_, Npm, TokenId);
    }

    /** Ripiego senza nodo storico: L dalle righe, intervallo e token da {@code positions} di oggi, prezzo del pool dal mercato. */
    private static Esito CalcolaEvmSenzaStorico(String Nome, List<String[]> Righe, long Istante, Indice I, String Rete_, String Npm,
            BigInteger TokenId) throws Exception {
        BigInteger L = null;
        for (String[] v : Righe) {
            if (FunzioniDate.ConvertiDatainLongMinuto(v[1]) >= Istante) break;
            Map<String, String> d = Derivati.Dati(v);
            String lp = d.get(PosizioniLiquidita.CHIAVE_L_PRIMA), dl = d.get(PosizioniLiquidita.CHIAVE_DELTA_L);
            if (lp == null || dl == null) continue;
            try {
                BigInteger Prima = new BigInteger(lp.trim()), Delta = new BigInteger(dl.trim()).abs();
                boolean Entra = PosizioniLiquidita.Gamba(v, false) && Nome.equals(v[11].trim());
                L = Entra ? Prima.add(Delta) : Prima.subtract(Delta).max(BigInteger.ZERO);
            } catch (NumberFormatException ex) {
                return null;
            }
        }
        if (L == null) return null;
        if (L.signum() == 0) return new Esito(BigDecimal.ZERO, "posizione vuota alla data");
        List<BigInteger> P = Parole(Rete.ChiamataEvm(Rete_, Npm, SEL_POSITIONS + Parola(TokenId), "latest"));
        if (P == null || P.size() < 12) return null;
        String T0 = Indirizzo(P.get(2)), T1 = Indirizzo(P.get(3));
        int Basso = Int24(P.get(5)), Alto = Int24(P.get(6));
        int Dec0 = Decimali(Rete_, T0), Dec1 = Decimali(Rete_, T1);
        Moneta M0 = Token(T0, Rete_, Simbolo(Rete_, T0), I), M1 = Token(T1, Rete_, Simbolo(Rete_, T1), I);
        BigDecimal P0 = PrezziToken.PrezzoUnitario(M0, Istante), P1 = PrezziToken.PrezzoUnitario(M1, Istante);
        if (P0 == null || P1 == null || P0.signum() <= 0 || P1.signum() <= 0) return null;
        BigDecimal Grezzo = P0.divide(P1, MC).multiply(BigDecimal.TEN.pow(Dec1 - Dec0, MC), MC);
        BigDecimal[] Q = Quantita(L, Basso, Alto, Grezzo.sqrt(MC));
        BigDecimal Q0 = Q[0].movePointLeft(Dec0), Q1 = Q[1].movePointLeft(Dec1);
        BigDecimal Valore = Q0.multiply(P0, MC).add(Q1.multiply(P1, MC)).setScale(8, RoundingMode.HALF_UP);
        return new Esito(Valore, "posizione: " + Testo(Q0) + " " + M0.Moneta + " + " + Testo(Q1) + " " + M1.Moneta
                + ", senza commissioni non raccolte (nodo con lo storico non disponibile)");
    }

    /** Stato della posizione al blocco: {@code positions}, pool, {@code slot0}, crescita delle commissioni e decimali. */
    static StatoEvm StatoEvm(String Rete_, String Npm, BigInteger TokenId, String Blocco, boolean Definitivo) throws Exception {
        String Chiave = "POSLP|EVM|" + Rete_ + "|" + Npm.toLowerCase(Locale.ROOT) + "|" + TokenId + "|" + Blocco;
        if (Definitivo) {
            String c = Memoria.Leggi(Chiave);
            if (c != null) {
                StatoEvm s = StatoEvm.Da(c);
                if (s != null) return s;
            }
        }
        List<BigInteger> P = Parole(Rete.ChiamataEvm(Rete_, Npm, SEL_POSITIONS + Parola(TokenId), Blocco));
        if (P == null || P.size() < 12) return null;
        String T0 = Indirizzo(P.get(2)), T1 = Indirizzo(P.get(3));
        BigInteger Fee = P.get(4);
        int Basso = Int24(P.get(5)), Alto = Int24(P.get(6));
        BigInteger L = P.get(7), Ultima0 = P.get(8), Ultima1 = P.get(9), Dovute0 = P.get(10), Dovute1 = P.get(11);
        List<BigInteger> F = Parole(Rete.ChiamataEvm(Rete_, Npm, SEL_FACTORY, Blocco));
        if (F == null || F.isEmpty()) return null;
        String Factory = Indirizzo(F.get(0));
        boolean ConSpaziatura = false;
        String Pool = PoolEvm(Rete_, Factory, SEL_GETPOOL, T0, T1, Fee, Blocco);
        if (Pool == null) {
            //Slipstream (Aerodrome, Velodrome): nel campo della commissione c'è la spaziatura dei tick, e getPool la vuole int24
            Pool = PoolEvm(Rete_, Factory, SEL_GETPOOL_SPACING, T0, T1, Fee, Blocco);
            ConSpaziatura = true;
        }
        if (Pool == null) return null;
        List<BigInteger> S0 = Parole(Rete.ChiamataEvm(Rete_, Pool, SEL_SLOT0, Blocco));
        List<BigInteger> G0 = Parole(Rete.ChiamataEvm(Rete_, Pool, SEL_FEE_GLOBAL0, Blocco));
        List<BigInteger> G1 = Parole(Rete.ChiamataEvm(Rete_, Pool, SEL_FEE_GLOBAL1, Blocco));
        List<BigInteger> TB = Parole(Rete.ChiamataEvm(Rete_, Pool, SEL_TICKS + Parola(BigInteger.valueOf(Basso)), Blocco));
        List<BigInteger> TA = Parole(Rete.ChiamataEvm(Rete_, Pool, SEL_TICKS + Parola(BigInteger.valueOf(Alto)), Blocco));
        int Off = ConSpaziatura ? 3 : 2;
        if (S0 == null || S0.size() < 2 || G0 == null || G0.isEmpty() || G1 == null || G1.isEmpty() || TB == null || TB.size() < Off + 2
                || TA == null || TA.size() < Off + 2) return null;
        int TickCorrente = Int24(S0.get(1));
        BigInteger C0 = Commissioni(L, TickCorrente, Basso, Alto, G0.get(0), TB.get(Off), TA.get(Off), Ultima0, Dovute0);
        BigInteger C1 = Commissioni(L, TickCorrente, Basso, Alto, G1.get(0), TB.get(Off + 1), TA.get(Off + 1), Ultima1, Dovute1);
        StatoEvm s = new StatoEvm(T0, T1, Decimali(Rete_, T0), Decimali(Rete_, T1), Basso, Alto, L, S0.get(0), C0, C1);
        if (Definitivo) Memoria.Scrivi(Chiave, s.Testo());
        return s;
    }

    private static String PoolEvm(String Rete_, String Factory, String Selettore, String T0, String T1, BigInteger Fee, String Blocco)
            throws Exception {
        List<BigInteger> r = Parole(Rete.ChiamataEvm(Rete_, Factory, Selettore + Parola(new BigInteger(T0.substring(2), 16))
                + Parola(new BigInteger(T1.substring(2), 16)) + Parola(Fee), Blocco));
        if (r == null || r.isEmpty() || r.get(0).signum() == 0) return null;
        return Indirizzo(r.get(0));
    }

    private static int Decimali(String Rete_, String Token) throws Exception {
        String Chiave = "POSLP|DEC|" + Rete_ + "|" + Token.toLowerCase(Locale.ROOT);
        String c = Memoria.Leggi(Chiave);
        if (c != null) {
            try {
                return Integer.parseInt(c);
            } catch (NumberFormatException ignore) {
                //si rilegge
            }
        }
        List<BigInteger> r = Parole(Rete.ChiamataEvm(Rete_, Token, SEL_DECIMALS, "latest"));
        if (r == null || r.isEmpty()) throw new IllegalStateException("decimali non letti");
        int d = r.get(0).intValue();
        Memoria.Scrivi(Chiave, Integer.toString(d));
        return d;
    }

    /** Simbolo del token letto dal contratto, per un token che l'archivio non ha; l'indirizzo se il contratto non risponde. */
    private static String Simbolo(String Rete_, String Token) {
        if (Indice().token().containsKey(Token.toLowerCase(Locale.ROOT))) return Token;    //non serve: vale il simbolo dell'archivio
        String Chiave = "POSLP|SIMBOLO|" + Rete_ + "|" + Token.toLowerCase(Locale.ROOT);
        String c = Memoria.Leggi(Chiave);
        if (c != null) return c;
        try {
            String r = Rete.ChiamataEvm(Rete_, Token, SEL_SYMBOL, "latest");
            if (r != null && r.length() >= 2 + 192) {
                int Lung = new BigInteger(r.substring(2 + 64, 2 + 128), 16).intValue();
                if (Lung > 0 && Lung <= 64 && r.length() >= 2 + 128 + Lung * 2) {
                    byte[] b = new BigInteger("01" + r.substring(2 + 128, 2 + 128 + Lung * 2), 16).toByteArray();
                    String Simbolo = new String(b, 1, Lung, StandardCharsets.UTF_8).trim();
                    if (!Simbolo.isEmpty()) Memoria.Scrivi(Chiave, Simbolo);
                    return Simbolo.isEmpty() ? Token : Simbolo;
                }
            }
        } catch (Exception ignore) {
            //resta l'indirizzo
        }
        return Token;
    }

    static List<BigInteger> Parole(String Esadecimale) {
        if (Esadecimale == null) return null;
        String h = Esadecimale.startsWith("0x") ? Esadecimale.substring(2) : Esadecimale;
        if (h.isEmpty() || h.length() % 64 != 0) return null;
        List<BigInteger> r = new ArrayList<>();
        for (int i = 0; i < h.length(); i += 64) r.add(new BigInteger(h.substring(i, i + 64), 16));
        return r;
    }

    /** Una parola ABI di 32 byte, in complemento a due per i negativi. */
    static String Parola(BigInteger x) {
        BigInteger v = x.signum() < 0 ? x.add(DUE_256) : x;
        String h = v.toString(16);
        return "0".repeat(64 - h.length()) + h;
    }

    static int Int24(BigInteger Parola) {
        int v = Parola.intValue() & 0xFFFFFF;
        return (v & 0x800000) != 0 ? v - 0x1000000 : v;
    }

    private static String Indirizzo(BigInteger Parola) {
        String h = Parola.toString(16);
        return "0x" + "0".repeat(Math.max(0, 40 - h.length())) + h;
    }

    // ------------------------------------------------------------------------------------------------------ rete e cache vere

    private static final class FonteRete implements Fonte {

        private static void ControllaRete() throws java.io.IOException {
            if (!Funzioni.CeConnessioneInternet()) throw new java.io.IOException("nessuna connessione");
        }

        private static OKX_WalletCarta.Rpc Solana() throws java.io.IOException {
            ControllaRete();
            String Chiave = DatabaseH2.Opzioni_Leggi("ApiKey_Helius");
            if (Chiave == null || Chiave.isBlank()) throw new java.io.IOException("manca la ApiKey Helius");
            return OKX_WalletCarta.RpcNodo(HELIUS_RPC + "?api-key=" + Chiave);
        }

        @Override
        public JsonObject TransazioneSolana(String Firma) throws Exception {
            JsonArray p = new JsonArray();
            p.add(Firma);
            JsonObject o = new JsonObject();
            o.addProperty("encoding", "json");
            o.addProperty("maxSupportedTransactionVersion", 0);
            o.addProperty("commitment", "finalized");
            p.add(o);
            JsonElement r = Solana().chiama("getTransaction", p);
            return r != null && r.isJsonObject() ? r.getAsJsonObject() : null;
        }

        @Override
        public byte[] AccountSolana(String Indirizzo) throws Exception {
            JsonArray p = new JsonArray();
            p.add(Indirizzo);
            JsonObject o = new JsonObject();
            o.addProperty("encoding", "base64");
            p.add(o);
            JsonElement r = Solana().chiama("getAccountInfo", p);
            if (r == null || !r.isJsonObject() || r.getAsJsonObject().get("value").isJsonNull()) return null;
            String b = r.getAsJsonObject().getAsJsonObject("value").getAsJsonArray("data").get(0).getAsString();
            return java.util.Base64.getDecoder().decode(b);
        }

        @Override
        public int DecimaliSolana(String Mint) throws Exception {
            JsonArray p = new JsonArray();
            p.add(Mint);
            JsonElement r = Solana().chiama("getTokenSupply", p);
            return r.getAsJsonObject().getAsJsonObject("value").get("decimals").getAsInt();
        }

        @Override
        public String ChiamataEvm(String Rete_, String Contratto, String Dati, String Blocco) throws Exception {
            ControllaRete();
            List<String> Nodi = GiacenzeBlockchain.Nodi(Rete_);
            if (Nodi.isEmpty()) throw new java.io.IOException("nessun nodo per " + Rete_);
            JsonObject c = new JsonObject();
            c.addProperty("to", Contratto);
            c.addProperty("data", Dati);
            JsonArray p = new JsonArray();
            p.add(c);
            p.add(Blocco);
            Exception Ultimo = null;
            for (String Url : Nodi) {
                try {
                    JsonElement r = OKX_WalletCarta.RpcNodo(Url).chiama("eth_call", p);
                    if (r == null || r.isJsonNull()) return null;
                    String s = r.getAsString();
                    return s.equals("0x") ? null : s;
                } catch (Exception ex) {
                    Ultimo = ex;
                }
            }
            if (Ultimo != null && String.valueOf(Ultimo.getMessage()).toLowerCase(Locale.ROOT).contains("revert")) return null;
            throw Ultimo != null ? Ultimo : new java.io.IOException("nessuna risposta");
        }

        @Override
        public long BloccoPrima(String Rete_, long Secondo) throws Exception {
            ControllaRete();
            Exception Ultimo = null;
            for (String Url : GiacenzeBlockchain.Nodi(Rete_)) {
                try {
                    return GiacenzeBlockchain.UltimoBloccoPrima(Rete_, Secondo, OKX_WalletCarta.RpcNodo(Url));
                } catch (Exception ex) {
                    Ultimo = ex;
                }
            }
            throw Ultimo != null ? Ultimo : new java.io.IOException("nessun nodo per " + Rete_);
        }

        @Override
        public boolean ConStorico(String Rete_) {
            return !GiacenzeBlockchain.SenzaStorico(Rete_) && !GiacenzeBlockchain.Nodi(Rete_).isEmpty();
        }
    }

    private static final class CacheDatabase implements Cache {
        @Override
        public String Leggi(String Chiave) {
            if (DatabaseH2.connectionPersonale == null) return null;
            try {
                return DatabaseH2.GiacenzeWalletMonetaBlockchain_Leggi(Chiave);
            } catch (RuntimeException ex) {
                return null;
            }
        }

        @Override
        public void Scrivi(String Chiave, String Valore) {
            //La tabella ha colonne da 255 caratteri: un dato più lungo non si tiene in cache, si rilegge
            if (DatabaseH2.connectionPersonale == null || Chiave.length() > 255 || Valore.length() > 255) return;
            try {
                DatabaseH2.GiacenzeWalletMonetaBlockchain_Scrivi(Chiave, Valore);
            } catch (RuntimeException ex) {
                LoggerGC.ScriviErrore(ex);
            }
        }
    }
}
