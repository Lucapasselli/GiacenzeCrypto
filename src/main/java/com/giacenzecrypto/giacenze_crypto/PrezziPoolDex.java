package com.giacenzecrypto.giacenze_crypto;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.math.RoundingMode;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Prezzo di un token con address letto direttamente dalle pool dei DEX, al blocco dell'istante (richiesta dell'utente del
 * 09/12/2026). Analisi e decisioni in {@code nocommit/Documentazione/Analisi_Prezzi_Pool_Dex.md}.
 *
 * <p>Quando si usa:
 * <ul>
 * <li>nella valorizzazione automatica solo con l'opzione {@link #OPZIONE} attiva, e solo dove {@link Prezzi#CambioAddressEUR} si
 *     arrenderebbe (DefiLlama e le altre fonti senza prezzo), mai prima di CoinGecko o degli exchange;</li>
 * <li>sempre dal pulsante "Riscarica tutti i prezzi dalle fonti" della maschera dei prezzi ({@code GUI_ModificaPrezzo});</li>
 * <li>{@link #Analizza} (le informazioni sulle pool di un token, {@code GUI_PoolDex}) non scrive mai nulla;</li>
 * <li>mai per un NFT, che non ha una pool: chi cerca il prezzo di una moneta passa da {@link #SenzaPoolSe}.</li>
 * </ul>
 *
 * <p>Il metodo: per ogni moneta di quotazione della rete ({@code config/varie/PoolDex.json}) si cercano le pool del token sulle factory
 * dei DEX, all'ultimo blocco (l'indirizzo di una pool non cambia mai). Lo stato di ogni pool si legge al blocco dell'istante. Prezzo:
 * rapporto delle riserve (V2, Solidly volatili) o {@code sqrtPriceX96} (V3, Slipstream, Algebra). Liquidità: <b>solo dal lato della
 * moneta di quotazione</b>, il doppio della sua riserva in euro (in V3 la riserva virtuale nell'intervallo attivo, non oltre il saldo
 * della pool), mai il lato del token al prezzo appena ricavato: una pool truffa con poche monete vere e un prezzo inventato resta sotto
 * soglia. Vale la pool con più liquidità fra quelle con almeno {@link #SOGLIA_LIQUIDITA_EURO} euro.
 *
 * <p>Nella cache dei prezzi le quotazioni stanno con exchange {@link #EXCHANGE}, e {@link Prezzi#DammiPrezzoDaDatabase} non le mette
 * mai in gara con le altre fonti: le legge solo se nessun'altra c'è, e solo con l'opzione attiva. Un prezzo scaricato dalla maschera
 * con l'opzione spenta resta quindi visibile nella maschera e non entra in nessun calcolo, salvo che l'utente lo applichi.
 *
 * <p>Una lettura fallita (nodo che non risponde, 429) è {@link EsitoScarico#ERRORE}: chi chiama non scrive il token fra i prezzi
 * irrecuperabili, che resterebbero tali fino a "Ricalcola prezzi".
 */
public class PrezziPoolDex {

    private PrezziPoolDex() {
    }

    static final String NOME = "PoolDex";

    /** Nome della fonte nella cache dei prezzi (colonna {@code exchange} di {@code PrezziNew}). */
    static final String EXCHANGE = "pooldex";

    /** Opzione personale, spenta salvo esplicito "SI". */
    static final String OPZIONE = "Prezzi_PoolDex";

    /** Liquidità minima della pool, in euro (decisione dell'utente del 09/12/2026). */
    static final BigDecimal SOGLIA_LIQUIDITA_EURO = new BigDecimal("10000");

    private static final String NESSUNA_POOL = "Nessuna pool del token sui DEX configurati per la rete.";
    private static final String NON_LEGGIBILE = "Il contratto non restituisce i decimali: non è un token leggibile.";

    static final String MULTICALL3 = GiacenzeBlockchain.MULTICALL3;

    /** Prima data per cui si cercano prezzi, come per DefiLlama. */
    private static final long ANNO_2017 = 1483225200000L;

    /**
     * Per quanto si ricorda che un token non ha una pool utile (decisione dell'utente del 31/12/2026). Vale solo per la data di oggi
     * ({@link PrezziIstantanei#ValutaOggi}), che è informativa: lì ogni giorno è un istante nuovo, e al primo calcolo di ogni giorno i token
     * senza prezzo si ricercavano tutti.
     */
    static final long MEMORIA_SENZA_POOL_MS = 7 * 24 * 60 * 60 * 1000L;

    /** Pausa prima di riprovare un token la cui lettura è fallita nella sessione. */
    private static final long PAUSA_DOPO_ERRORE_MS = 10 * 60 * 1000L;

    private static final MathContext MC = new MathContext(50, RoundingMode.HALF_EVEN);
    private static final BigDecimal DUE_96 = new BigDecimal(BigInteger.ONE.shiftLeft(96));

    static final String SEL_GET_PAIR = "e6a43905", SEL_GET_POOL_SOLIDLY = "79bc57d5", SEL_GET_POOL_V3 = "1698ee82",
            SEL_GET_POOL_SPACING = "28af8d0b", SEL_POOL_BY_PAIR = "d9a641e1", SEL_GET_RESERVES = "0902f1ac", SEL_SLOT0 = "3850c7bd",
            SEL_GLOBAL_STATE = "e76c01e4", SEL_LIQUIDITY = "1a686502", SEL_BALANCE_OF = "70a08231", SEL_DECIMALS = "313ce567";

    // ------------------------------------------------------------------------------------------------------ configurazione

    enum Tipo {
        V2, SOLIDLY, V3, SLIPSTREAM, ALGEBRA;

        static Tipo Da(String s) {
            if (s == null) return null;
            return switch (s.trim().toLowerCase(Locale.ROOT)) {
                case "v2" -> V2;
                case "solidly" -> SOLIDLY;
                case "v3" -> V3;
                case "slipstream" -> SLIPSTREAM;
                case "algebra" -> ALGEBRA;
                default -> null;
            };
        }

        boolean Concentrata() {
            return this == V3 || this == SLIPSTREAM || this == ALGEBRA;
        }
    }

    /** Un DEX della rete: per V3 i livelli di commissione, per Slipstream le spaziature dei tick, altrimenti vuoto. */
    record Dex(String nome, Tipo tipo, String factory, List<Integer> parametri) {
    }

    /** Una moneta contro cui si cercano le pool del token. */
    record Quotazione(String simbolo, String address) {
    }

    record ConfigRete(List<Quotazione> quotazioni, List<Dex> dex) {
    }

    private static volatile Map<String, ConfigRete> config;

    private static Map<String, ConfigRete> Config() {
        Map<String, ConfigRete> c = config;
        if (c == null) {
            c = MappeCausali.CaricaConRipiego(NOME, MappeCausali.Cartella.VARIE, PrezziPoolDex::Interpreta);
            if (c == null) c = Map.of();
            config = c;
        }
        return c;
    }

    /** Rilegge il file: l'aggiornamento in background ne ha portato una copia nuova. Con DEX nuovi un token può avere una pool. */
    static void Ricarica() {
        config = null;
        SCOPERTE.clear();
        DimenticaTutti();
    }

    /** La configurazione della rete, {@code null} se la rete non ha DEX configurati. */
    static ConfigRete Configurazione(String rete) {
        return rete == null ? null : Config().get(rete.trim().toUpperCase(Locale.ROOT));
    }

    /** @return {@code true} se per la rete si cercano prezzi dalle pool */
    static boolean ReteSupportata(String rete) {
        return Configurazione(rete) != null;
    }

    /** @return la configurazione per rete, {@code null} se il contenuto non è valido (allora vale la copia nel jar) */
    static Map<String, ConfigRete> Interpreta(String contenuto, String nome) {
        if (contenuto == null || contenuto.isBlank()) return null;
        try {
            JsonObject radice = JsonParser.parseString(contenuto).getAsJsonObject();
            JsonArray reti = radice.getAsJsonArray("reti");
            if (reti == null) return null;
            Map<String, ConfigRete> m = new LinkedHashMap<>();
            for (JsonElement e : reti) {
                JsonObject r = e.getAsJsonObject();
                String id = r.get("rete").getAsString().trim().toUpperCase(Locale.ROOT);
                List<Quotazione> q = new ArrayList<>();
                for (JsonElement x : r.getAsJsonArray("quotazione")) {
                    JsonObject o = x.getAsJsonObject();
                    String a = o.get("address").getAsString().trim();
                    if (!IndirizzoValido(a)) continue;
                    q.add(new Quotazione(o.get("simbolo").getAsString().trim(), a));
                }
                List<Dex> d = new ArrayList<>();
                for (JsonElement x : r.getAsJsonArray("dex")) {
                    JsonObject o = x.getAsJsonObject();
                    Tipo t = Tipo.Da(o.has("tipo") ? o.get("tipo").getAsString() : null);
                    String f = o.has("factory") ? o.get("factory").getAsString().trim() : "";
                    if (t == null || !IndirizzoValido(f)) continue;    //tipo sconosciuto (versione futura) o indirizzo sbagliato: si salta
                    List<Integer> p = new ArrayList<>();
                    String chiave = t == Tipo.V3 ? "fee" : t == Tipo.SLIPSTREAM ? "tickSpacing" : null;
                    if (chiave != null && o.has(chiave)) {
                        for (JsonElement v : o.getAsJsonArray(chiave)) p.add(v.getAsInt());
                    }
                    if (chiave != null && p.isEmpty()) continue;
                    d.add(new Dex(o.has("nome") ? o.get("nome").getAsString() : f, t, f, List.copyOf(p)));
                }
                if (!q.isEmpty() && !d.isEmpty()) m.put(id, new ConfigRete(List.copyOf(q), List.copyOf(d)));
            }
            return m.isEmpty() ? null : Collections.unmodifiableMap(m);
        } catch (RuntimeException ex) {
            LoggerGC.ScriviErrore("PoolDex: configurazione \"" + nome + "\" non valida: " + ex.getMessage());
            return null;
        }
    }

    static boolean IndirizzoValido(String a) {
        return a != null && a.matches("0x[0-9a-fA-F]{40}");
    }

    /** @return {@code true} se la fonte è attiva nella valorizzazione automatica */
    static boolean Attiva() {
        try {
            return "SI".equalsIgnoreCase(DatabaseH2.Pers_Opzioni_Leggi(OPZIONE, "NO"));
        } catch (RuntimeException ex) {
            return false;   //database non aperto (test, avvio)
        }
    }

    /**
     * L'opzione va nel manifest di una dichiarazione (W/RW, T/RT, ISEE) solo se è attiva e l'anno ha quotazioni delle pool nella cache
     * (dal 1° gennaio al 1° gennaio dopo compreso, l'istante dei valori di fine anno). Scritta sempre, accenderla farebbe risultare
     * diversa ogni definitiva archiviata prima, anche a valori identici: stessa regola di {@code FallimentiPiattaforme.InfluisconoSullAnno}.
     */
    static boolean InfluisceSullAnno(String Anno) {
        if (!Attiva() || DatabaseH2.connectionPrezzi == null || Anno == null) return false;
        int anno;
        try {
            anno = Integer.parseInt(Anno.trim());
        } catch (NumberFormatException ex) {
            return false;
        }
        long da = FunzioniDate.ConvertiDatainLong(anno + "-01-01");
        long a = FunzioniDate.ConvertiDatainLong((anno + 1) + "-01-02");
        String sql = "SELECT 1 FROM PrezziNew WHERE exchange = ? AND timestamp >= ? AND timestamp < ? LIMIT 1";
        try (PreparedStatement ps = DatabaseH2.connectionPrezzi.prepareStatement(sql)) {
            ps.setString(1, EXCHANGE);
            ps.setLong(2, da);
            ps.setLong(3, a);
            try (java.sql.ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException | RuntimeException ex) {
            LoggerGC.ScriviErrore(ex);
            return false;
        }
    }

    // ------------------------------------------------------------------------------------------------------ dipendenze

    /** L'accesso alla blockchain, sostituibile nei test. */
    interface Fonte {
        /** {@code eth_call} al blocco ({@code latest} o esadecimale), {@code dati} con {@code 0x}: la risposta, {@code null} se vuota o rifiutata */
        String Chiama(String rete, String contratto, String dati, String blocco) throws Exception;

        /** l'ultimo blocco con timestamp strettamente minore di {@code secondo} */
        long BloccoPrima(String rete, long secondo) throws Exception;

        /** vero se i nodi della rete hanno lo stato storico */
        boolean ConStorico(String rete);
    }

    /** Il prezzo unitario in euro di una moneta di quotazione a un istante, {@code null} se non c'è. */
    interface Prezzatore {
        BigDecimal PrezzoUnitario(Quotazione q, String rete, long istante);
    }

    /** Gli stessi nodi della valorizzazione delle posizioni di liquidità ({@link ValorePosizioniLiquidita}). */
    static volatile Fonte Rete = new Fonte() {
        @Override
        public String Chiama(String rete, String contratto, String dati, String blocco) throws Exception {
            return ValorePosizioniLiquidita.Rete.ChiamataEvm(rete, contratto, dati, blocco);
        }

        @Override
        public long BloccoPrima(String rete, long secondo) throws Exception {
            return ValorePosizioniLiquidita.Rete.BloccoPrima(rete, secondo);
        }

        @Override
        public boolean ConStorico(String rete) {
            return ValorePosizioniLiquidita.Rete.ConStorico(rete);
        }
    };

    static volatile Prezzatore PrezziQuotazione = PrezziPoolDex::PrezzoDalProgramma;

    /** La moneta di quotazione si prezza come ogni altra moneta: alias, cache, DefiLlama, CoinGecko, exchange. */
    private static BigDecimal PrezzoDalProgramma(Quotazione q, String rete, long istante) {
        Moneta m = new Moneta();
        m.Moneta = q.simbolo();
        m.MonetaAddress = q.address();
        m.Rete = rete;
        m.Tipo = "Crypto";
        m.Qta = "1";
        Prezzi.InfoPrezzo IP = Prezzi.DammiPrezzoInfoTransazione(m, null, istante, rete, "");
        if (IP == null) return null;
        if (IP.prezzoUnitario != null && IP.prezzoUnitario.signum() > 0) return IP.prezzoUnitario;
        if (IP.prezzoQta != null && IP.Qta != null && IP.Qta.signum() != 0) return IP.prezzoQta.divide(IP.Qta.abs(), MC);
        return null;
    }

    /**
     * Vero mentre questo thread sta analizzando un token: il prezzo di una moneta di quotazione passa dal programma, e se mancasse
     * tornerebbe qui. Durante l'analisi la fonte non si interroga.
     */
    private static final ThreadLocal<Boolean> IN_CORSO = ThreadLocal.withInitial(() -> false);

    /**
     * Esegue {@code lavoro}, e se {@code nft} è vero durante il lavoro la fonte non si interroga ({@link EsitoScarico#NON_ESEGUITO}, come con
     * l'opzione spenta). Un NFT non ha una pool: cercarla costava da mezzo secondo a quaranta secondi per contratto, a ogni data nuova.
     */
    static <T> T SenzaPoolSe(boolean nft, java.util.function.Supplier<T> lavoro) {
        if (!nft) return lavoro.get();
        boolean eraInCorso = IN_CORSO.get();
        IN_CORSO.set(true);
        try {
            return lavoro.get();
        } finally {
            IN_CORSO.set(eraInCorso);
        }
    }

    /** Pool trovate per rete|token all'ultimo blocco: l'indirizzo di una pool non cambia, una pool nuova si vede alla sessione dopo. */
    private static final Map<String, List<Candidata>> SCOPERTE = new ConcurrentHashMap<>();

    private static final Map<String, Integer> DECIMALI = new ConcurrentHashMap<>();

    /** Token la cui lettura è fallita nella sessione, con l'istante del fallimento. */
    private static final Map<String, Long> ERRORI = new ConcurrentHashMap<>();

    // ------------------------------------------------------------------------------------------------------ risultato

    /** Una pool trovata sulla factory, prima di leggerne lo stato. */
    record Candidata(Dex dex, int parametro, Quotazione quotazione, String pool) {
        String Descrizione() {
            return switch (dex.tipo()) {
                case V2 -> "V2";
                case SOLIDLY -> "volatile";
                case V3 -> "V3 " + new BigDecimal(parametro).movePointLeft(4).stripTrailingZeros().toPlainString().replace('.', ',') + "%";
                case SLIPSTREAM -> "concentrata, tick " + parametro;
                case ALGEBRA -> "concentrata";
            };
        }
    }

    /**
     * Una pool con il suo stato all'istante. I numeri sono {@code null} quando non si sono potuti ricavare, e {@code nota} dice
     * perché.
     *
     * @param prezzoInQuotazione quante monete di quotazione vale un token
     * @param liquiditaEuro      il doppio della riserva della moneta di quotazione, in euro
     */
    record Pool(String dex, String tipo, String indirizzo, String quotazione, BigDecimal prezzoInQuotazione, BigDecimal prezzoEuro,
            BigDecimal liquiditaEuro, String nota) {
        /** DEX e tipo, senza ripetere il tipo già nel nome ("PancakeSwap V2", non "PancakeSwap V2 V2"). */
        String Nome() {
            return dex.endsWith(tipo) ? dex : dex + " " + tipo;
        }

        boolean SopraSoglia() {
            return liquiditaEuro != null && prezzoEuro != null && prezzoEuro.signum() > 0
                    && liquiditaEuro.compareTo(SOGLIA_LIQUIDITA_EURO) >= 0;
        }
    }

    /**
     * L'esito dell'analisi di un token a un istante.
     *
     * @param blocco        il blocco letto, {@code null} se non ricavato
     * @param scelta        la pool che dà il prezzo, {@code null} se nessuna supera la soglia
     * @param erroreLettura vero se la rete non ha risposto: l'assenza di prezzo non è allora un'informazione
     */
    record Analisi(String rete, String address, long istante, Long blocco, List<Pool> pool, Pool scelta, String nota,
            boolean erroreLettura) {
    }

    // ------------------------------------------------------------------------------------------------------ analisi

    /**
     * Tutte le pool del token sui DEX configurati per la rete, con prezzo e liquidità all'istante. Non scrive nulla (salvo le cache
     * dei blocchi e dei decimali). Va chiamata fuori dal thread della grafica.
     */
    static Analisi Analizza(String address, String rete, long istante) {
        boolean eraInCorso = IN_CORSO.get();
        IN_CORSO.set(true);
        try {
            return AnalizzaInterno(address == null ? "" : address.trim(), rete == null ? "" : rete.trim().toUpperCase(Locale.ROOT), istante);
        } finally {
            IN_CORSO.set(eraInCorso);
        }
    }

    private static Analisi AnalizzaInterno(String address, String rete, long istante) {
        List<Pool> elenco = new ArrayList<>();
        ConfigRete cr = Configurazione(rete);
        if (cr == null) return new Analisi(rete, address, istante, null, elenco, null, "Per la rete " + rete + " non ci sono DEX configurati.", false);
        if (!IndirizzoValido(address)) return new Analisi(rete, address, istante, null, elenco, null, "Il token non ha un indirizzo di contratto valido.", false);
        long adesso = System.currentTimeMillis();
        if (istante > adesso) return new Analisi(rete, address, istante, null, elenco, null, "L'istante è nel futuro.", false);
        if (istante < ANNO_2017) return new Analisi(rete, address, istante, null, elenco, null, "L'istante è precedente al 2017.", false);
        for (Quotazione q : cr.quotazioni()) {
            if (q.address().equalsIgnoreCase(address)) {
                return new Analisi(rete, address, istante, null, elenco, null,
                        "Il token è una moneta di quotazione della rete: si prezza con le altre fonti.", false);
            }
        }
        boolean recente = adesso - istante < 3600_000L;
        if (!recente && !Rete.ConStorico(rete)) {
            return new Analisi(rete, address, istante, null, elenco, null,
                    "I nodi pubblici della rete non danno lo stato passato delle pool.\nIl prezzo si legge solo per un istante dell'ultima ora.", false);
        }
        Long blocco = null;
        try {
            long b = Rete.BloccoPrima(rete, istante / 1000);
            blocco = b;
            String esa = recente ? "latest" : "0x" + Long.toHexString(b);
            Integer decToken = Decimali(rete, address);
            if (decToken == null) {
                return new Analisi(rete, address, istante, blocco, elenco, null, NON_LEGGIBILE, false);
            }
            List<Candidata> candidate = Scopri(rete, address, cr);
            if (candidate.isEmpty()) {
                return new Analisi(rete, address, istante, blocco, elenco, null, NESSUNA_POOL, false);
            }
            List<String> stati = LeggiStati(rete, address, candidate, esa);
            Map<String, BigDecimal> prezziQ = new HashMap<>();
            for (int i = 0; i < candidate.size(); i++) {
                Candidata c = candidate.get(i);
                elenco.add(Calcola(rete, address, decToken, c, stati.get(i), istante, prezziQ));
            }
        } catch (Exception ex) {
            LoggerGC.ScriviErrore("PoolDex " + rete + " " + address + ": lettura non riuscita: " + ex.getMessage());
            return new Analisi(rete, address, istante, blocco, elenco, null,
                    "La lettura dalla blockchain non è riuscita (" + ex.getMessage() + ").\nRiprovare più tardi.", true);
        }
        Pool scelta = null;
        for (Pool p : elenco) {
            if (p.SopraSoglia() && (scelta == null || p.liquiditaEuro().compareTo(scelta.liquiditaEuro()) > 0)) scelta = p;
        }
        String nota = scelta != null ? "Prezzo dalla pool " + scelta.Nome() + " contro " + scelta.quotazione() + "."
                : "Nessuna pool ha almeno " + SOGLIA_LIQUIDITA_EURO.toPlainString() + " euro di liquidità: il token resta senza prezzo.";
        return new Analisi(rete, address, istante, blocco, List.copyOf(elenco), scelta, nota, false);
    }

    /** Le pool del token, cercate all'ultimo blocco con una sola chiamata a Multicall3 (o una per pool se non risponde). */
    static List<Candidata> Scopri(String rete, String token, ConfigRete cr) throws Exception {
        String chiave = rete + "|" + token.toLowerCase(Locale.ROOT);
        List<Candidata> giaTrovate = SCOPERTE.get(chiave);
        if (giaTrovate != null) return giaTrovate;
        List<Candidata> possibili = new ArrayList<>();
        List<String[]> chiamate = new ArrayList<>();
        for (Quotazione q : cr.quotazioni()) {
            String[] coppia = Ordina(token, q.address());
            String a = Parola(coppia[0]), b = Parola(coppia[1]);
            for (Dex d : cr.dex()) {
                switch (d.tipo()) {
                    case V2 -> {
                        possibili.add(new Candidata(d, 0, q, null));
                        chiamate.add(new String[]{d.factory(), SEL_GET_PAIR + a + b});
                    }
                    case SOLIDLY -> {
                        possibili.add(new Candidata(d, 0, q, null));
                        chiamate.add(new String[]{d.factory(), SEL_GET_POOL_SOLIDLY + a + b + Parola(BigInteger.ZERO)});
                    }
                    case ALGEBRA -> {
                        possibili.add(new Candidata(d, 0, q, null));
                        chiamate.add(new String[]{d.factory(), SEL_POOL_BY_PAIR + a + b});
                    }
                    case V3, SLIPSTREAM -> {
                        for (int p : d.parametri()) {
                            possibili.add(new Candidata(d, p, q, null));
                            chiamate.add(new String[]{d.factory(), (d.tipo() == Tipo.V3 ? SEL_GET_POOL_V3 : SEL_GET_POOL_SPACING) + a + b
                                    + Parola(BigInteger.valueOf(p))});
                        }
                    }
                }
            }
        }
        List<String> risposte = ChiamaTutte(rete, chiamate, "latest");
        List<Candidata> trovate = new ArrayList<>();
        for (int i = 0; i < possibili.size(); i++) {
            String r = risposte.get(i);
            if (r == null || r.length() < 64) continue;
            BigInteger v = new BigInteger(r.substring(0, 64), 16);
            if (v.signum() == 0) continue;
            Candidata c = possibili.get(i);
            trovate.add(new Candidata(c.dex(), c.parametro(), c.quotazione(), Indirizzo(v)));
        }
        List<Candidata> immutabile = List.copyOf(trovate);
        SCOPERTE.put(chiave, immutabile);
        return immutabile;
    }

    /**
     * Lo stato di ogni pool al blocco, come testo esadecimale delle risposte separate da {@code |} (vuoto se la pool non esisteva
     * ancora o non ha risposto).
     */
    private static List<String> LeggiStati(String rete, String token, List<Candidata> candidate, String blocco) throws Exception {
        List<String[]> chiamate = new ArrayList<>();
        List<Integer> quante = new ArrayList<>();
        for (Candidata c : candidate) {
            switch (c.dex().tipo()) {
                case V2, SOLIDLY -> {
                    chiamate.add(new String[]{c.pool(), SEL_GET_RESERVES});
                    quante.add(1);
                }
                case V3, SLIPSTREAM, ALGEBRA -> {
                    chiamate.add(new String[]{c.pool(), c.dex().tipo() == Tipo.ALGEBRA ? SEL_GLOBAL_STATE : SEL_SLOT0});
                    chiamate.add(new String[]{c.pool(), SEL_LIQUIDITY});
                    chiamate.add(new String[]{c.quotazione().address(), SEL_BALANCE_OF + Parola(c.pool())});
                    quante.add(3);
                }
            }
        }
        List<String> risposte = ChiamaTutte(rete, chiamate, blocco);
        List<String> stati = new ArrayList<>();
        int k = 0;
        for (int n : quante) {
            StringBuilder sb = new StringBuilder();
            for (int j = 0; j < n; j++) {
                if (j > 0) sb.append('|');
                String r = risposte.get(k++);
                sb.append(r == null ? "" : r);
            }
            stati.add(sb.toString());
        }
        return stati;
    }

    /** Prezzo e liquidità di una pool dal suo stato. */
    static Pool Calcola(String rete, String token, int decToken, Candidata c, String stato, long istante, Map<String, BigDecimal> prezziQ)
            throws Exception {
        String dex = c.dex().nome(), tipo = c.Descrizione(), simboloQ = c.quotazione().simbolo();
        String[] parti = stato.split("\\|", -1);
        if (parti[0].isEmpty()) return new Pool(dex, tipo, c.pool(), simboloQ, null, null, null, "la pool non esisteva ancora all'istante");
        Integer decQ = Decimali(rete, c.quotazione().address());
        if (decQ == null) return new Pool(dex, tipo, c.pool(), simboloQ, null, null, null, "decimali della moneta di quotazione non letti");
        boolean tokenPrimo = token.toLowerCase(Locale.ROOT).compareTo(c.quotazione().address().toLowerCase(Locale.ROOT)) < 0;
        BigDecimal prezzoInQ;
        BigDecimal qtaQ;
        if (!c.dex().tipo().Concentrata()) {
            if (parti[0].length() < 128) return new Pool(dex, tipo, c.pool(), simboloQ, null, null, null, "riserve non lette");
            BigInteger r0 = new BigInteger(parti[0].substring(0, 64), 16), r1 = new BigInteger(parti[0].substring(64, 128), 16);
            BigInteger rT = tokenPrimo ? r0 : r1, rQ = tokenPrimo ? r1 : r0;
            if (rT.signum() == 0 || rQ.signum() == 0) return new Pool(dex, tipo, c.pool(), simboloQ, null, null, BigDecimal.ZERO, "pool vuota");
            qtaQ = new BigDecimal(rQ).movePointLeft(decQ);
            prezzoInQ = qtaQ.divide(new BigDecimal(rT).movePointLeft(decToken), MC);
        } else {
            if (parti.length < 3 || parti[0].length() < 64 || parti[1].length() < 64) {
                return new Pool(dex, tipo, c.pool(), simboloQ, null, null, null, "stato della pool non letto");
            }
            BigInteger sqrtP = new BigInteger(parti[0].substring(0, 64), 16);
            BigInteger L = new BigInteger(parti[1].substring(0, 64), 16);
            if (sqrtP.signum() == 0) return new Pool(dex, tipo, c.pool(), simboloQ, null, null, null, "pool non inizializzata");
            BigDecimal radice = new BigDecimal(sqrtP).divide(DUE_96, MC);
            BigDecimal grezzo = radice.multiply(radice, MC);        //token1 per token0, in unità minime
            BigDecimal inQGrezzo = tokenPrimo ? grezzo : BigDecimal.ONE.divide(grezzo, MC);
            prezzoInQ = inQGrezzo.multiply(BigDecimal.TEN.pow(decToken - decQ, MC), MC);
            //riserva virtuale della moneta di quotazione nell'intervallo attivo: y = L·√P se è token1, x = L/√P se è token0
            BigDecimal virtuale = tokenPrimo ? new BigDecimal(L).multiply(radice, MC) : new BigDecimal(L).divide(radice, MC);
            BigDecimal saldo = parti[2].length() >= 64 ? new BigDecimal(new BigInteger(parti[2].substring(0, 64), 16)) : BigDecimal.ZERO;
            qtaQ = virtuale.min(saldo).movePointLeft(decQ);
        }
        if (prezzoInQ.signum() <= 0) return new Pool(dex, tipo, c.pool(), simboloQ, null, null, null, "prezzo nullo");
        String chiaveQ = c.quotazione().address().toLowerCase(Locale.ROOT);
        BigDecimal pQ;
        if (prezziQ.containsKey(chiaveQ)) pQ = prezziQ.get(chiaveQ);
        else {
            pQ = PrezziQuotazione.PrezzoUnitario(c.quotazione(), rete, istante);
            prezziQ.put(chiaveQ, pQ);
        }
        if (pQ == null || pQ.signum() <= 0) {
            return new Pool(dex, tipo, c.pool(), simboloQ, prezzoInQ.round(new MathContext(12)), null, null,
                    "manca il prezzo di " + simboloQ + " all'istante");
        }
        BigDecimal prezzoEuro = prezzoInQ.multiply(pQ, MC).round(new MathContext(12));
        BigDecimal liquidita = qtaQ.multiply(pQ, MC).multiply(BigDecimal.valueOf(2)).setScale(2, RoundingMode.HALF_UP);
        String nota = liquidita.compareTo(SOGLIA_LIQUIDITA_EURO) >= 0 ? "" : "liquidità sotto la soglia";
        return new Pool(dex, tipo, c.pool(), simboloQ, prezzoInQ.round(new MathContext(12)), prezzoEuro, liquidita, nota);
    }

    // ------------------------------------------------------------------------------------------------------ scrittura

    enum EsitoScarico {
        /** prezzo trovato e salvato in cache */
        SALVATO,
        /** letto tutto: nessuna pool sopra soglia */
        NESSUN_PREZZO,
        /** la rete non ha risposto: niente prezzo, ma nemmeno un'informazione */
        ERRORE,
        /** fonte non interrogata (opzione spenta, rete senza DEX, già chiesto nella sessione, analisi già in corso) */
        NON_ESEGUITO,
        /** fonte non interrogata perché pochi giorni fa il token non aveva una pool utile: niente prezzo, ma nemmeno un'informazione per l'istante */
        RICORDATO
    }

    /**
     * Cerca il prezzo e, se c'è, lo salva nella cache dei prezzi (exchange {@link #EXCHANGE}, all'istante chiesto: lo stato della pool
     * a quell'istante è quello dell'ultimo blocco prima). Il chiamante lo rilegge dalla cache.
     *
     * @param forza {@code true} dalla maschera dei prezzi: anche con l'opzione spenta e anche se già chiesto nella sessione
     */
    static EsitoScarico ScaricaIstante(long istante, String address, String rete, boolean forza) {
        return ScaricaIstante(istante, address, rete, forza, false);
    }

    /**
     * Come {@link #ScaricaIstante(long, String, String, boolean)}.
     *
     * @param ricorda {@code true} se, valutando la data di oggi, un token che pochi giorni fa non aveva una pool utile non si cerca
     *                ({@link EsitoScarico#RICORDATO})
     */
    static EsitoScarico ScaricaIstante(long istante, String address, String rete, boolean forza, boolean ricorda) {
        if (IN_CORSO.get()) return EsitoScarico.NON_ESEGUITO;
        if (!forza && !Attiva()) return EsitoScarico.NON_ESEGUITO;
        if (address == null || rete == null || !ReteSupportata(rete) || !IndirizzoValido(address.trim())) return EsitoScarico.NON_ESEGUITO;
        String chiaveSessione = ChiaveSessione(address, rete);
        if (!forza) {
            if (Prezzi.managerRichieste.isAlreadyRequested(chiaveSessione, istante, istante)) return EsitoScarico.NESSUN_PREZZO;
            Long errore = ERRORI.get(chiaveSessione + "|" + istante);
            if (errore != null && System.currentTimeMillis() - errore < PAUSA_DOPO_ERRORE_MS) return EsitoScarico.ERRORE;
            if (ricorda && PrezziIstantanei.ValutaOggi(istante)) {
                Long cercato = CercatoSenzaPool(address, rete, System.currentTimeMillis());
                if (cercato != null) {
                    if (RICORDATI.add(chiaveSessione)) {
                        System.out.println("[PoolDex] " + rete + " " + address + ": non cercato, il " + FunzioniDate.ConvertiDatadaLong(cercato)
                                + " non aveva una pool utile");
                    }
                    return EsitoScarico.RICORDATO;
                }
            }
        }
        Analisi a = Analizza(address, rete, istante);
        if (a.erroreLettura()) {
            ERRORI.put(chiaveSessione + "|" + istante, System.currentTimeMillis());
            System.out.println("[PoolDex] " + rete + " " + address + " " + FunzioniDate.ConvertiDatadaLongAlSecondo(istante) + ": lettura non riuscita");
            return EsitoScarico.ERRORE;
        }
        Prezzi.managerRichieste.addRange(chiaveSessione, istante, istante);
        if (a.scelta() == null) {
            System.out.println("[PoolDex] " + rete + " " + address + " " + FunzioniDate.ConvertiDatadaLongAlSecondo(istante) + ": " + SenzaPrezzo(a));
            if (PrezziIstantanei.ValutaOggi(istante) && SenzaPoolUtile(a)) Ricorda(address, rete, System.currentTimeMillis());
            return EsitoScarico.NESSUN_PREZZO;
        }
        Dimentica(address, rete);
        if (!Salva(istante, address, rete, a.scelta().prezzoEuro())) return EsitoScarico.ERRORE;
        System.out.println("[PoolDex] " + rete + " " + address + " " + FunzioniDate.ConvertiDatadaLongAlSecondo(istante) + ": "
                + a.scelta().prezzoEuro().toPlainString() + " EUR da " + a.scelta().Nome() + " contro "
                + a.scelta().quotazione() + ", liquidità " + a.scelta().liquiditaEuro().toPlainString() + " EUR");
        return EsitoScarico.SALVATO;
    }

    /** Perché un'analisi riuscita non dà un prezzo, per il registro: «nessuna pool» e «pool troppo piccole» sono due cose diverse. */
    static String SenzaPrezzo(Analisi a) {
        if (!a.pool().isEmpty()) {
            return "pool trovate: " + a.pool().size() + ", nessuna utilizzabile (servono almeno "
                    + String.format(Locale.ITALY, "%,d", SOGLIA_LIQUIDITA_EURO.longValue()) + " euro di liquidità in quel momento)";
        }
        return a.nota().equals(NESSUNA_POOL) ? "nessuna pool trovata" : a.nota().replace('\n', ' ');
    }

    // ------------------------------------------------------------------------------------------------------ token senza una pool utile

    /** Token già detti «non cercato» nella sessione: una riga di registro sola per ognuno. */
    private static final java.util.Set<String> RICORDATI = ConcurrentHashMap.newKeySet();

    /**
     * Se l'analisi dice davvero che il token non ha una pool utile, cioè se si può ricordare per giorni. Una pool nata dopo l'istante, o di
     * cui non si è letto qualcosa (lo stato, il prezzo della moneta di quotazione), domani può dare un prezzo: allora no.
     */
    static boolean SenzaPoolUtile(Analisi a) {
        if (a.erroreLettura() || a.scelta() != null || a.blocco() == null) return false;
        if (a.pool().isEmpty()) return NESSUNA_POOL.equals(a.nota()) || NON_LEGGIBILE.equals(a.nota());
        return a.pool().stream().allMatch(p -> p.liquiditaEuro() != null);
    }

    /** Quando si è visto che il token non ha una pool utile, {@code null} se mai o se è passato più di {@link #MEMORIA_SENZA_POOL_MS}. */
    static Long CercatoSenzaPool(String address, String rete, long adesso) {
        try (PreparedStatement ps = DatabaseH2.connectionPrezzi.prepareStatement(
                "SELECT cercato FROM PoolDexSenzaPool WHERE rete = ? AND address = ? AND cercato > ? AND cercato <= ?")) {
            ps.setString(1, rete.trim().toUpperCase(Locale.ROOT));
            ps.setString(2, address.trim().toLowerCase(Locale.ROOT));
            ps.setLong(3, adesso - MEMORIA_SENZA_POOL_MS);
            ps.setLong(4, adesso);
            try (java.sql.ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : null;
            }
        } catch (SQLException | RuntimeException ex) {
            LoggerGC.ScriviErrore(ex);
            return null;
        }
    }

    static void Ricorda(String address, String rete, long adesso) {
        try (PreparedStatement ps = DatabaseH2.connectionPrezzi.prepareStatement(
                "MERGE INTO PoolDexSenzaPool (rete, address, cercato) KEY (rete, address) VALUES (?, ?, ?)")) {
            ps.setString(1, rete.trim().toUpperCase(Locale.ROOT));
            ps.setString(2, address.trim().toLowerCase(Locale.ROOT));
            ps.setLong(3, adesso);
            ps.executeUpdate();
        } catch (SQLException | RuntimeException ex) {
            LoggerGC.ScriviErrore(ex);
        }
    }

    /** Il token si cerca di nuovo: ha dato un prezzo, o l'utente ha chiesto di riprovare. */
    static void Dimentica(String address, String rete) {
        if (address == null || rete == null || address.isBlank() || rete.isBlank()) return;
        try (PreparedStatement ps = DatabaseH2.connectionPrezzi.prepareStatement("DELETE FROM PoolDexSenzaPool WHERE rete = ? AND address = ?")) {
            ps.setString(1, rete.trim().toUpperCase(Locale.ROOT));
            ps.setString(2, address.trim().toLowerCase(Locale.ROOT));
            ps.executeUpdate();
        } catch (SQLException | RuntimeException ex) {
            LoggerGC.ScriviErrore(ex);
        }
    }

    private static void DimenticaTutti() {
        if (DatabaseH2.connectionPrezzi == null) return;
        try (java.sql.Statement s = DatabaseH2.connectionPrezzi.createStatement()) {
            s.executeUpdate("DELETE FROM PoolDexSenzaPool");
        } catch (SQLException | RuntimeException ex) {
            LoggerGC.ScriviErrore(ex);
        }
    }

    private static String ChiaveSessione(String address, String rete) {
        return "PDX_" + address.trim().toUpperCase(Locale.ROOT) + "_" + rete.trim().toUpperCase(Locale.ROOT);
    }

    private static boolean Salva(long istante, String address, String rete, BigDecimal prezzo) {
        String sql = "MERGE INTO PrezziNew (timestamp, exchange, symbol, prezzo, rete, address) "
                + "KEY (timestamp, exchange, symbol, rete, address) VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = DatabaseH2.connectionPrezzi.prepareStatement(sql)) {
            ps.setLong(1, istante);
            ps.setString(2, EXCHANGE);
            ps.setString(3, "");
            ps.setDouble(4, prezzo.doubleValue());
            ps.setString(5, rete);
            ps.setString(6, address);
            ps.executeUpdate();
            return true;
        } catch (SQLException | RuntimeException ex) {
            LoggerGC.ScriviErrore(ex);
            return false;
        }
    }

    // ------------------------------------------------------------------------------------------------------ chiamate

    /** I decimali di un token (letti all'ultimo blocco, in cache), {@code null} se il contratto non li restituisce. */
    private static Integer Decimali(String rete, String token) throws Exception {
        String chiave = rete + "|" + token.toLowerCase(Locale.ROOT);
        Integer d = DECIMALI.get(chiave);
        if (d != null) return d;
        String r = Rete.Chiama(rete, token, "0x" + SEL_DECIMALS, "latest");
        String h = Esadecimale(r);
        if (h == null || h.length() < 64) return null;
        BigInteger v = new BigInteger(h.substring(0, 64), 16);
        if (v.compareTo(BigInteger.valueOf(77)) > 0) return null;
        DECIMALI.put(chiave, v.intValue());
        return v.intValue();
    }

    /**
     * Esegue le chiamate (destinatario, dati senza {@code 0x}) al blocco: tutte insieme con Multicall3, una per una se Multicall3 al
     * blocco non esiste ancora (Ethereum prima del blocco 14.353.601). Risposta per chiamata senza {@code 0x}, {@code null} se fallita.
     */
    static List<String> ChiamaTutte(String rete, List<String[]> chiamate, String blocco) throws Exception {
        List<String> risposte = new ArrayList<>();
        if (chiamate.isEmpty()) return risposte;
        boolean multicall = true;
        for (int i = 0; i < chiamate.size() && multicall; i += GiacenzeBlockchain.CHIAMATE_PER_LOTTO) {
            List<String[]> lotto = chiamate.subList(i, Math.min(chiamate.size(), i + GiacenzeBlockchain.CHIAMATE_PER_LOTTO));
            String r = Rete.Chiama(rete, MULTICALL3, Trans_XLayer.Aggregate3(lotto), blocco);
            List<String> v = r == null ? null : DecodificaAggregate3(r);
            if (v == null || v.size() != lotto.size()) {
                multicall = false;
                break;
            }
            risposte.addAll(v);
        }
        if (multicall) return risposte;
        risposte.clear();
        for (String[] c : chiamate) risposte.add(Esadecimale(Rete.Chiama(rete, c[0], "0x" + c[1], blocco)));
        return risposte;
    }

    /**
     * I dati restituiti da ogni chiamata di {@code aggregate3}, interi (anche più parole), senza {@code 0x}; {@code null} per una
     * chiamata fallita o vuota. {@code null} per tutta la risposta se non è decodificabile.
     */
    static List<String> DecodificaAggregate3(String risultato) {
        try {
            String h = Esadecimale(risultato);
            if (h == null || h.length() < 128) return null;
            int base = Parola(h, 0) * 2;
            int n = Parola(h, base);
            int inizio = base + 64;
            List<String> valori = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                int el = inizio + Parola(h, inizio + i * 64) * 2;
                boolean riuscita = new BigInteger(h.substring(el, el + 64), 16).signum() != 0;
                int dati = el + Parola(h, el + 64) * 2;
                int lunghezza = Parola(h, dati);
                valori.add(riuscita && lunghezza > 0 ? h.substring(dati + 64, dati + 64 + lunghezza * 2) : null);
            }
            return valori;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private static int Parola(String h, int pos) {
        return new BigInteger(h.substring(pos, pos + 64), 16).intValueExact();
    }

    private static String Esadecimale(String r) {
        if (r == null) return null;
        String h = r.startsWith("0x") || r.startsWith("0X") ? r.substring(2) : r;
        return h.isEmpty() ? null : h;
    }

    /** Le due monete nell'ordine dei DEX (token0 = indirizzo minore). */
    static String[] Ordina(String a, String b) {
        String x = a.toLowerCase(Locale.ROOT), y = b.toLowerCase(Locale.ROOT);
        return x.compareTo(y) < 0 ? new String[]{x, y} : new String[]{y, x};
    }

    static String Parola(String indirizzo) {
        String h = indirizzo.toLowerCase(Locale.ROOT);
        if (h.startsWith("0x")) h = h.substring(2);
        return "0".repeat(64 - h.length()) + h;
    }

    static String Parola(BigInteger v) {
        String h = v.toString(16);
        return "0".repeat(64 - h.length()) + h;
    }

    private static String Indirizzo(BigInteger v) {
        String h = v.toString(16);
        return "0x" + "0".repeat(Math.max(0, 40 - h.length())) + h;
    }

    /** Svuota le cache di sessione (test). */
    static void Dimentica() {
        SCOPERTE.clear();
        DECIMALI.clear();
        ERRORI.clear();
    }

    /** Solo per i test: sostituisce la configurazione letta dal file ({@code null} la fa rileggere) e svuota le cache di sessione. */
    static void ConfigurazionePerTest(Map<String, ConfigRete> c) {
        config = c;
        Dimentica();
    }
}
