package com.giacenzecrypto.giacenze_crypto;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.MathContext;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.function.Supplier;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/**
 * I prezzi di <b>adesso</b> (spot), per le valutazioni che non sono fiscali: il valore di fine anno dell'anno in corso nella Dashboard,
 * il valore attuale delle posizioni di liquidità, il valore di fine anno dell'anno in corso nell'RT.
 *
 * <p><b>Non sono mai prezzi fiscali e non si scrivono da nessuna parte</b>: né nella cache dei prezzi ({@code PrezziNew},
 * {@code PrezziKO}, {@code PrezziOraCCXT}), né nei prezzi personali, né in un movimento, né in una dichiarazione. Vivono in memoria per
 * {@link #DURATA_MS} (dieci minuti), così una piccola modifica ai movimenti non li scarica di nuovo. Il modello è
 * {@link PrezziGiornalieri}: prezzi che non toccano la cache.
 *
 * <p><b>Non è un secondo prezzatore.</b> Le regole di precedenza (FIAT, E-Money in euro, USD, prezzo personalizzato, alias, credito dei
 * fallimenti, contratti derivati, NFT) restano quelle di {@link Prezzi}. Questa classe aggiunge due controlli là dentro
 * ({@code CambioXXXEUR} e {@code CambioAddressEUR}, dopo i prezzi personalizzati e prima della cache) che scattano solo dentro
 * {@link #Con} e solo se l'istante chiesto è il <b>marcatore</b> dell'ambito (le 00:00 di oggi): ogni altro istante, e ogni chiamata fuori
 * dall'ambito, va avanti come prima. Se lo spot non ha il prezzo, si prosegue sulla strada normale (la cache): è il «ripiego».
 *
 * <p>Fonti: {@code ticker/24hr?type=MINI} di Binance per le monete senza address e {@code /prices/current} di DefiLlama per i token con
 * address e rete. Di Binance non si usa {@code ticker/price}: contiene migliaia di coppie sospese o ritirate con un prezzo vecchio
 * (misurato il 12/12/2026: 2.378 su 3.771). Si tengono solo le coppie con scambi nell'ultima ora ({@link #FRESCHEZZA_BINANCE_MS}).
 * Un token con address si prezza <b>solo</b> per {@code rete:address}, mai per simbolo (omonimi e truffe).
 *
 * <p>Un'istantanea ({@link Istantanea}) è una copia congelata: ogni calcolo ne tiene una sola e il suo risultato non cambia se nel frattempo
 * un altro thread ne scarica una nuova. Analisi e decisioni: {@code nocommit/Documentazione/Analisi_Prezzi_Istantanei.md}.
 */
final class PrezziIstantanei {

    private PrezziIstantanei() {
    }

    /** Per quanto tempo un'istantanea si riusa prima di scaricarne una nuova. */
    static final long DURATA_MS = 10 * 60 * 1000L;

    /** Una coppia di Binance conta solo se ha scambiato entro questo tempo (le coppie sospese hanno un prezzo vecchio di settimane). */
    static final long FRESCHEZZA_BINANCE_MS = 60 * 60 * 1000L;

    /** Un prezzo di DefiLlama più vecchio di così non è «di adesso»: la moneta ripiega sulla cache. */
    static final long ETA_MASSIMA_DEFILLAMA_MS = 6 * 60 * 60 * 1000L;

    /** Dopo un fallimento dello scaricamento non si riprova per questo tempo (offline ogni apertura costerebbe i timeout). */
    static final long PAUSA_DOPO_FALLIMENTO_MS = 60 * 1000L;

    /** Come inizia la {@code Fonte} di un prezzo che viene da qui. */
    static final String FONTE = "istantaneo";

    /** Lunghezza massima dell'URL di una chiamata a DefiLlama (stessa di {@link PrezziDefiLlama#LUNGHEZZA_MAX_URL}). */
    static final int LUNGHEZZA_MAX_URL = PrezziDefiLlama.LUNGHEZZA_MAX_URL;

    /** Una quotazione di DefiLlama, prima di accettarla. */
    record Quota(BigDecimal prezzoUsd, Double affidabilita, long timestamp) {
    }

    /** Le fonti, sostituibili nei test. Il codice di produzione è {@link FontiRete}. */
    interface Fonti {

        /** Le coppie di Binance (simbolo senza separatore, per esempio {@code BTCEUR}) con il loro ultimo prezzo. */
        Map<String, BigDecimal> Binance() throws IOException;

        /** Le quotazioni di DefiLlama per le chiavi {@code rete:address} in minuscolo (quelle che non risponde non compaiono). */
        Map<String, Quota> DefiLlama(Collection<String> chiavi) throws IOException;
    }

    static volatile Fonti fonti = new FontiRete();
    static volatile java.util.function.LongSupplier orologio = System::currentTimeMillis;
    /** Il token (address, rete) è nell'elenco CoinGecko? Sostituibile nei test (la strada vera legge il database). */
    static volatile Predicate<String[]> inElencoCoinGecko = t -> PrezziDefiLlama.InElencoCoinGecko(t[0], t[1]);

    // ------------------------------------------------------------------------------------------------------ istantanea

    /**
     * Una copia congelata dei prezzi di adesso, in euro per unità.
     */
    static final class Istantanea {

        /** Quando i prezzi sono stati scaricati (millisecondi). */
        final long istante;
        private final Map<String, BigDecimal> simboli;
        private final Map<String, BigDecimal> indirizzi;

        Istantanea(long istante, Map<String, BigDecimal> simboli, Map<String, BigDecimal> indirizzi) {
            this.istante = istante;
            this.simboli = Map.copyOf(simboli);
            this.indirizzi = Map.copyOf(indirizzi);
        }

        /** Il prezzo in euro di una moneta senza address (il simbolo di prezzo, maiuscolo), {@code null} se non c'è. */
        BigDecimal Simbolo(String simbolo) {
            return simbolo == null ? null : simboli.get(simbolo.trim().toUpperCase());
        }

        /** Il prezzo in euro di un token con address e rete, {@code null} se non c'è. */
        BigDecimal Indirizzo(String address, String rete) {
            String k = ChiaveIndirizzo(address, rete);
            return k == null ? null : indirizzi.get(k);
        }

        /**
         * L'istantanea ha un prezzo per questa moneta? Serve solo a non pre-scaricare ciò che non servirà: la regola vera è il percorso dei
         * prezzi ({@code Prezzi}), che può comunque preferire un prezzo personalizzato.
         *
         * @param marcatore l'istante a cui si valuta (per gli alias, che hanno una data)
         */
        boolean CopreMoneta(Moneta m, long marcatore) {
            if (m == null || m.Moneta == null) return false;
            String tipo = m.Tipo == null ? "" : m.Tipo.trim();
            if (tipo.equalsIgnoreCase("FIAT") || tipo.equalsIgnoreCase("NFT") || tipo.equalsIgnoreCase(Derivati.TIPOLOGIA)) return false;
            String[] t = TokenConIndirizzo(m, marcatore);
            if (t != null) return Indirizzo(t[0], t[1]) != null;
            String simbolo = m.Moneta;
            String address = m.MonetaAddress == null ? "" : m.MonetaAddress.trim();
            String rete = m.Rete == null ? "" : m.Rete.trim();
            if (!address.isEmpty() && !rete.isEmpty()) {
                String alias = AliasPrezziToken.Alias(address, rete, marcatore);
                if (alias != null) simbolo = alias;
            }
            return Simbolo(AliasPrezziToken.StessoPrezzo(simbolo, marcatore)) != null;
        }

        /** L'ora dell'istantanea, {@code HH:mm} (fuso del programma). */
        String Ora() {
            return OraDi(istante);
        }

        int NumeroSimboli() {
            return simboli.size();
        }

        int NumeroIndirizzi() {
            return indirizzi.size();
        }
    }

    /** {@code HH:mm} di un istante, nel fuso del programma. */
    static String OraDi(long istante) {
        return LocalTime.ofInstant(Instant.ofEpochMilli(istante), ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"));
    }

    /** La chiave di un token con address nell'istantanea, {@code null} se manca l'address o la rete. */
    static String ChiaveIndirizzo(String address, String rete) {
        if (address == null || address.isBlank() || rete == null || rete.isBlank()) return null;
        return rete.trim().toLowerCase() + "|" + address.trim().toLowerCase();
    }

    // ------------------------------------------------------------------------------------------------------ scaricamento

    private static final Object BLOCCO = new Object();
    private static Banco banco;
    private static long ultimoFallimento = Long.MIN_VALUE / 2;

    /** L'istantanea in costruzione: i prezzi crescono se un calcolo chiede token con address che non c'erano. */
    private static final class Banco {
        final long istante;
        final Map<String, BigDecimal> simboli;
        final BigDecimal euroPerDollaro;
        final Map<String, BigDecimal> indirizzi = new HashMap<>();
        /** Le chiavi già chieste a DefiLlama, risposte o no: un mancato si ricorda in memoria, mai in {@code PrezziKO}. */
        final Set<String> chiesti = new HashSet<>();

        Banco(long istante, Map<String, BigDecimal> simboli, BigDecimal euroPerDollaro) {
            this.istante = istante;
            this.simboli = simboli;
            this.euroPerDollaro = euroPerDollaro;
        }

        Istantanea Congela() {
            return new Istantanea(istante, simboli, indirizzi);
        }
    }

    /** Un'istantanea già scaricata e ancora valida, senza scaricare niente. {@code null} se non c'è. */
    static Istantanea Corrente() {
        synchronized (BLOCCO) {
            if (banco == null || orologio.getAsLong() - banco.istante > DURATA_MS) return null;
            return banco.Congela();
        }
    }

    /** Dimentica l'istantanea (e il fallimento): la prossima richiesta scarica di nuovo. */
    static void Invalida() {
        synchronized (BLOCCO) {
            banco = null;
            ultimoFallimento = Long.MIN_VALUE / 2;
        }
    }

    /** {@code true} se un'istantanea scaricata a {@code istante} non è più «di adesso» per la regola dei dieci minuti. */
    static boolean Scaduta(long istante) {
        return orologio.getAsLong() - istante > DURATA_MS;
    }

    /**
     * L'istantanea per calcolare il valore di queste monete: quella dei dieci minuti scorsi se c'è (aggiungendo solo i token con address che
     * non c'erano), altrimenti ne scarica una. Un solo scaricamento alla volta fra Dashboard, Pool e RT. Va chiamata <b>fuori</b> da
     * {@link Funzioni#SenzaRete}.
     *
     * @param monete le monete che si valuteranno (le FIAT, gli NFT e i token di un contratto derivato non servono)
     * @return l'istantanea congelata, {@code null} se non si è potuta avere (niente rete, fonti che non rispondono)
     */
    static Istantanea Ottieni(Collection<Moneta> monete) {
        synchronized (BLOCCO) {
            long adesso = orologio.getAsLong();
            if (banco != null && adesso - banco.istante > DURATA_MS) banco = null;
            if (banco == null) {
                if (adesso - ultimoFallimento < PAUSA_DOPO_FALLIMENTO_MS) return null;
                Map<String, BigDecimal> coppie;
                try {
                    coppie = fonti.Binance();
                } catch (IOException | RuntimeException ex) {
                    System.out.println("Prezzi istantanei: Binance non risponde: " + ex);
                    ultimoFallimento = adesso;
                    return null;
                }
                if (coppie == null || coppie.isEmpty()) {
                    ultimoFallimento = adesso;
                    return null;
                }
                Mercato m = ConvertiBinance(coppie);
                if (m.simboli().isEmpty()) {
                    ultimoFallimento = adesso;
                    return null;
                }
                banco = new Banco(adesso, m.simboli(), m.euroPerDollaro());
            }
            if (monete != null) AggiungiIndirizzi(banco, monete);
            return banco.Congela();
        }
    }

    /** Chiede a DefiLlama i token con address che il banco non ha ancora chiesto. */
    private static void AggiungiIndirizzi(Banco b, Collection<Moneta> monete) {
        //chiave DefiLlama in minuscolo -> {address, rete, simbolo}
        Map<String, String[]> daChiedere = new LinkedHashMap<>();
        for (Moneta m : monete) {
            String[] t = TokenConIndirizzo(m, b.istante);
            if (t == null) continue;
            String ck = ChiaveIndirizzo(t[0], t[1]);
            if (b.chiesti.contains(ck)) continue;
            String nomeRete = PrezziDefiLlama.NomeRete(t[1]);
            if (nomeRete == null) continue;
            daChiedere.putIfAbsent((nomeRete + ":" + t[0]).toLowerCase(), t);
        }
        if (daChiedere.isEmpty()) return;
        for (List<String> blocco : Blocchi(daChiedere.keySet())) {
            Map<String, Quota> risposta;
            try {
                risposta = fonti.DefiLlama(blocco);
            } catch (IOException | RuntimeException ex) {
                //Non si segna nulla: un errore del server non deve impedire di riprovare alla prossima richiesta
                System.out.println("Prezzi istantanei: DefiLlama non risponde: " + ex);
                continue;
            }
            Map<String, String[]> richiesti = new LinkedHashMap<>();
            for (String k : blocco) richiesti.put(k, daChiedere.get(k));
            b.indirizzi.putAll(AccettaDefiLlama(risposta, richiesti, b.euroPerDollaro, b.istante, inElencoCoinGecko));
            for (String[] t : richiesti.values()) b.chiesti.add(ChiaveIndirizzo(t[0], t[1]));
        }
    }

    /**
     * Un token che si prezza per address: non FIAT, non NFT, non contratto derivato, con address valido e rete nota a DefiLlama, senza
     * alias (quelli si prezzano per simbolo).
     *
     * @return {address, rete, simbolo}, {@code null} se la moneta si prezza in un altro modo
     */
    static String[] TokenConIndirizzo(Moneta m, long istante) {
        if (m == null || m.Moneta == null || m.Moneta.isBlank()) return null;
        String tipo = m.Tipo == null ? "" : m.Tipo.trim();
        if (tipo.equalsIgnoreCase("FIAT") || tipo.equalsIgnoreCase("NFT") || tipo.equalsIgnoreCase(Derivati.TIPOLOGIA)) return null;
        String address = m.MonetaAddress == null ? "" : m.MonetaAddress.trim();
        String rete = m.Rete == null ? "" : m.Rete.trim();
        if (address.isEmpty() || rete.isEmpty() || !Funzioni_WalletDeFi.isValidAddress(address, rete)) return null;
        if (AliasPrezziToken.Alias(address, rete, istante) != null) return null;
        return new String[] {address, rete, m.Moneta};
    }

    /** Divide le chiavi in chiamate che stanno nell'URL. */
    static List<List<String>> Blocchi(Collection<String> chiavi) {
        int fisso = 80;
        List<List<String>> blocchi = new ArrayList<>();
        List<String> corrente = new ArrayList<>();
        int lunghezza = fisso;
        for (String k : chiavi) {
            int costo = k.length() + 1;
            if (lunghezza + costo > LUNGHEZZA_MAX_URL && !corrente.isEmpty()) {
                blocchi.add(corrente);
                corrente = new ArrayList<>();
                lunghezza = fisso;
            }
            corrente.add(k);
            lunghezza += costo;
        }
        if (!corrente.isEmpty()) blocchi.add(corrente);
        return blocchi;
    }

    /**
     * Le quotazioni di DefiLlama da tenere, in euro, per chiave dell'istantanea. Stessa regola delle quotazioni storiche
     * ({@link PrezziDefiLlama#Ammesso}: affidabilità sopra 0,9, o token nell'elenco CoinGecko), la stessa guardia di
     * {@link Prezzi#CambioAddressEUR} (un token SCAM fuori dall'elenco non ha prezzo) e in più un limite all'età del prezzo.
     */
    static Map<String, BigDecimal> AccettaDefiLlama(Map<String, Quota> risposta, Map<String, String[]> richiesti, BigDecimal euroPerDollaro,
            long adesso, Predicate<String[]> inElenco) {
        Map<String, BigDecimal> ok = new HashMap<>();
        if (risposta == null || euroPerDollaro == null) return ok;
        for (Map.Entry<String, String[]> e : richiesti.entrySet()) {
            Quota q = risposta.get(e.getKey());
            if (q == null || q.prezzoUsd() == null || q.prezzoUsd().signum() <= 0) continue;
            if (adesso - q.timestamp() > ETA_MASSIMA_DEFILLAMA_MS) continue;
            String[] t = e.getValue();
            Double aff = q.affidabilita();
            Boolean elenco = null;
            if (aff == null || aff <= PrezziDefiLlama.SOGLIA_AFFIDABILITA || Funzioni.isSCAM(t[2])) elenco = inElenco.test(t);
            if (!PrezziDefiLlama.Ammesso(aff, elenco != null && elenco, t[1])) continue;
            if (elenco != null && !elenco && Funzioni.isSCAM(t[2])) continue;
            ok.put(ChiaveIndirizzo(t[0], t[1]), q.prezzoUsd().multiply(euroPerDollaro, MathContext.DECIMAL64));
        }
        return ok;
    }

    // ------------------------------------------------------------------------------------------------------ Binance

    /** I prezzi di Binance in euro per simbolo, e quanti euro vale un dollaro (per i token di DefiLlama, in dollari). */
    record Mercato(Map<String, BigDecimal> simboli, BigDecimal euroPerDollaro) {
    }

    /**
     * Dalle coppie di Binance al prezzo in euro di ogni moneta: la coppia in euro se c'è, altrimenti quella in USDT per quanti euro vale un
     * USDT ({@code 1 / EURUSDT}). USDT stesso vale quanto quel rapporto.
     */
    static Mercato ConvertiBinance(Map<String, BigDecimal> coppie) {
        BigDecimal usdtPerEuro = coppie.get("EURUSDT");
        BigDecimal euroPerDollaro = usdtPerEuro != null && usdtPerEuro.signum() > 0
                ? BigDecimal.ONE.divide(usdtPerEuro, MathContext.DECIMAL64) : null;
        Map<String, BigDecimal> perEuro = new HashMap<>();
        Map<String, BigDecimal> perUsdt = new HashMap<>();
        for (Map.Entry<String, BigDecimal> c : coppie.entrySet()) {
            String s = c.getKey().toUpperCase();
            BigDecimal p = c.getValue();
            if (p == null || p.signum() <= 0) continue;
            if (s.length() > 3 && s.endsWith("EUR")) {
                perEuro.put(s.substring(0, s.length() - 3), p);
            } else if (s.length() > 4 && s.endsWith("USDT")) {
                String base = s.substring(0, s.length() - 4);
                //EURUSDT e' il cambio, non la moneta "EUR"
                if (!base.equals("EUR")) perUsdt.put(base, p);
            }
        }
        Map<String, BigDecimal> risultato = new HashMap<>(perEuro);
        if (euroPerDollaro != null) {
            for (Map.Entry<String, BigDecimal> e : perUsdt.entrySet()) {
                risultato.putIfAbsent(e.getKey(), e.getValue().multiply(euroPerDollaro, MathContext.DECIMAL64));
            }
            risultato.putIfAbsent("USDT", euroPerDollaro);
        }
        return new Mercato(risultato, euroPerDollaro);
    }

    /**
     * Le coppie di Binance da {@code ticker/24hr?type=MINI}: solo quelle con scambi nelle ultime 24 ore e l'ultimo scambio entro
     * {@link #FRESCHEZZA_BINANCE_MS}. Le coppie sospese o ritirate restano nell'elenco con un prezzo vecchio: qui si scartano.
     */
    static Map<String, BigDecimal> InterpretaBinance(String json, long adesso) {
        Map<String, BigDecimal> coppie = new HashMap<>();
        JsonArray a = JsonParser.parseString(json).getAsJsonArray();
        for (JsonElement el : a) {
            if (!el.isJsonObject()) continue;
            JsonObject o = el.getAsJsonObject();
            if (!o.has("symbol") || !o.has("lastPrice") || !o.has("closeTime") || !o.has("count")) continue;
            if (o.get("count").getAsLong() <= 0) continue;
            if (adesso - o.get("closeTime").getAsLong() > FRESCHEZZA_BINANCE_MS) continue;
            BigDecimal p = new BigDecimal(o.get("lastPrice").getAsString());
            if (p.signum() > 0) coppie.put(o.get("symbol").getAsString(), p);
        }
        return coppie;
    }

    /** Le quotazioni di DefiLlama da {@code /prices/current}, per chiave in minuscolo. */
    static Map<String, Quota> InterpretaDefiLlama(String json) {
        Map<String, Quota> r = new HashMap<>();
        JsonObject coins = JsonParser.parseString(json).getAsJsonObject().getAsJsonObject("coins");
        if (coins == null) return r;
        for (Map.Entry<String, JsonElement> e : coins.entrySet()) {
            if (!e.getValue().isJsonObject()) continue;
            JsonObject o = e.getValue().getAsJsonObject();
            if (!o.has("price") || o.get("price").isJsonNull() || !o.has("timestamp") || o.get("timestamp").isJsonNull()) continue;
            Double aff = o.has("confidence") && !o.get("confidence").isJsonNull() ? o.get("confidence").getAsDouble() : null;
            r.put(e.getKey().toLowerCase(), new Quota(BigDecimal.valueOf(o.get("price").getAsDouble()), aff, o.get("timestamp").getAsLong() * 1000));
        }
        return r;
    }

    /** Le fonti vere: due indirizzi di {@code config/varie/IndirizziServizi.json} (Binance pubblico, DefiLlama), senza chiave. */
    static final class FontiRete implements Fonti {

        private static final OkHttpClient HTTP = new OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .callTimeout(30, TimeUnit.SECONDS)
                .build();

        private static String Scarica(String url) throws IOException {
            //Offline, nei test e dentro "senza rete" non si esce: e' lo stesso interruttore di tutti i prezzi
            if (Funzioni.ReteDisabilitataPerTest || Funzioni.SenzaReteSuQuestoThread()) throw new IOException("rete non disponibile");
            try (Response r = HTTP.newCall(new Request.Builder().url(url).build()).execute()) {
                if (!r.isSuccessful() || r.body() == null) throw new IOException("risposta " + r.code());
                return r.body().string();
            }
        }

        @Override
        public Map<String, BigDecimal> Binance() throws IOException {
            String base = IndirizziServizi.Url(IndirizziServizi.BINANCE_PUBBLICO);
            if (base.isEmpty()) throw new IOException("indirizzo di Binance mancante");
            return InterpretaBinance(Scarica(base + "/api/v3/ticker/24hr?type=MINI"), System.currentTimeMillis());
        }

        @Override
        public Map<String, Quota> DefiLlama(Collection<String> chiavi) throws IOException {
            String base = IndirizziServizi.Url(IndirizziServizi.DEFILLAMA);
            if (base.isEmpty()) throw new IOException("indirizzo di DefiLlama mancante");
            return InterpretaDefiLlama(Scarica(base + "/prices/current/" + String.join(",", chiavi)));
        }
    }

    // ------------------------------------------------------------------------------------------------------ ambito

    private record Ambito(Istantanea istantanea, long marcatore) {
    }

    private static final ThreadLocal<Ambito> AMBITO = new ThreadLocal<>();

    /**
     * Esegue {@code lavoro} con i prezzi di adesso attivi su questo thread: un prezzo chiesto all'istante {@code marcatore} (le 00:00 di
     * oggi) si cerca prima nell'istantanea, dopo i prezzi personalizzati e prima della cache. Con {@code istantanea} nulla il lavoro
     * gira com'era.
     */
    static <T> T Con(Istantanea istantanea, long marcatore, Supplier<T> lavoro) {
        if (istantanea == null) return lavoro.get();
        Ambito prima = AMBITO.get();
        AMBITO.set(new Ambito(istantanea, marcatore));
        try {
            return lavoro.get();
        } finally {
            if (prima == null) AMBITO.remove();
            else AMBITO.set(prima);
        }
    }

    /** Esegue {@code lavoro} senza i prezzi di adesso (un NFT li ignora: lo valuta {@code ValorePosizioniLiquidita}). */
    static <T> T Sospeso(Supplier<T> lavoro) {
        Ambito prima = AMBITO.get();
        if (prima == null) return lavoro.get();
        AMBITO.remove();
        try {
            return lavoro.get();
        } finally {
            AMBITO.set(prima);
        }
    }

    /**
     * {@code true} se su questo thread si sta valutando la data di oggi e {@code data} è il suo istante. L'istante da solo non basta: il 1°
     * gennaio la mezzanotte di oggi è anche quella del valore al 31/12, che è fiscale.
     */
    static boolean ValutaOggi(long data) {
        Ambito a = AMBITO.get();
        return a != null && a.marcatore() == data;
    }

    /** {@code true} se su questo thread i prezzi di adesso sono attivi. */
    static boolean Attivo() {
        return AMBITO.get() != null;
    }

    /**
     * {@code true} se il parametro {@code fonte} di una ricerca di prezzo è un exchange scelto dall'utente. In Giacenze a data e nei Costi netti lo
     * stesso parametro porta il <b>gruppo</b> dei prezzi personalizzati ({@code TUTTI}, {@link Funzioni#getGruppoWalletXPrezzi}), che non sceglie
     * da dove prendere il prezzo: trattarlo come una scelta spegneva lo spot proprio in quelle due schermate.
     */
    static boolean ExchangeScelto(String fonte) {
        if (fonte == null || fonte.isBlank()) return false;
        return !fonte.trim().equalsIgnoreCase(Funzioni.getGruppoWalletXPrezzi(""));
    }

    /**
     * Il controllo di {@code CambioXXXEUR}: il prezzo di adesso di una moneta senza address, se l'ambito è aperto e {@code data} è il
     * marcatore. Con un exchange preferito ({@code fonte} non vuota) niente: l'utente ha scelto da dove.
     *
     * @return il prezzo, {@code null} se non si applica (si prosegue sulla strada normale)
     */
    static Prezzi.InfoPrezzo PrezzoSimbolo(String simbolo, String qta, long data, String fonte) {
        Ambito a = AMBITO.get();
        if (a == null || data != a.marcatore() || ExchangeScelto(fonte)) return null;
        return Risposta(a.istantanea().Simbolo(simbolo), a.istantanea(), simbolo, qta, "binance");
    }

    /** Il controllo di {@code CambioAddressEUR}: il prezzo di adesso di un token con address e rete. */
    static Prezzi.InfoPrezzo PrezzoIndirizzo(String simbolo, String qta, long data, String address, String rete, String fonte) {
        Ambito a = AMBITO.get();
        if (a == null || data != a.marcatore() || ExchangeScelto(fonte)) return null;
        return Risposta(a.istantanea().Indirizzo(address, rete), a.istantanea(), simbolo, qta, "defillama");
    }

    private static Prezzi.InfoPrezzo Risposta(BigDecimal prezzo, Istantanea i, String simbolo, String qta, String origine) {
        if (prezzo == null || prezzo.signum() <= 0 || qta == null || qta.isBlank() || !Funzioni.isNumeric(qta, false)) return null;
        BigDecimal q = new BigDecimal(qta);
        return new Prezzi.InfoPrezzo(prezzo, FONTE + " (" + origine + ")", i.istante, prezzo.multiply(q.abs()), q, simbolo);
    }

    /**
     * L'istante a cui si valutano i prezzi quando la data scelta è oggi: la mezzanotte di oggi, che non cambia durante la giornata, e il
     * prezzo di adesso scatta qui ({@link #Con}). Un prezzo messo a mano per ieri è a questo istante e quindi vale anche oggi. Con la data di
     * oggi non se ne scrivono ({@link Principale_GiacenzeaData#PrezzoAManoConsentito}): domani l'istante sarebbe un altro.
     */
    static long MezzanotteDiOggi() {
        return FunzioniDate.ConvertiDatainLongMinuto(java.time.LocalDate.now() + " 00:00");
    }

    /** {@code true} se una {@code Fonte} è un prezzo di adesso. */
    static boolean EIstantaneo(String fonte) {
        return fonte != null && fonte.startsWith(FONTE);
    }

    /**
     * {@code true} se la {@code Fonte} è quella di un prezzo che vale «adesso» o che non dipende dal momento: il prezzo di adesso, il prezzo
     * personalizzato, l'euro, l'E-Money in euro e il cambio del dollaro di Banca d'Italia. Una quotazione di mercato già salvata no.
     */
    static boolean FonteDiAdesso(String fonte) {
        if (fonte == null) return false;
        if (EIstantaneo(fonte) || fonte.isEmpty()) return true;
        String s = fonte.toLowerCase();
        return s.contains("personalizzat") || s.equals("euro") || s.equals("bancaditalia");
    }

    /**
     * {@code true} se la {@code Fonte} di un prezzo è una quotazione <b>di mercato</b> già salvata (un exchange, DefiLlama, CoinGecko,
     * CoinMarketCap, il servizio prezzi, le pool dei DEX, il vecchio archivio): quella che lo spot sostituisce quando c'è. Non lo sono il
     * prezzo personalizzato, l'euro, l'E-Money in euro, il cambio di Banca d'Italia e i valori dei fallimenti o dei contratti, e
     * nemmeno il prezzo di adesso.
     */
    static boolean FonteDiMercato(String fonte) {
        if (fonte == null || fonte.isBlank() || EIstantaneo(fonte)) return false;
        String s = fonte.toLowerCase();
        if (s.contains("personalizzat")) return false;
        return Prezzi.fonteEDaExchangeCCXT(fonte) || s.contains("defillama") || s.contains("coingecko") || s.contains("coinmarketcap")
                || s.contains("giacenzecrypto") || s.equals("gc") || s.contains("pooldex") || s.contains("db interno");
    }
}
