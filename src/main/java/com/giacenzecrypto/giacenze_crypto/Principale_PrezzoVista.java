package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * La finestra del prezzo ({@link GUI_ModificaPrezzo}) senza la finestra: che cosa si sta prezzando, i prezzi trovati attorno a quel momento, l'importo scritto a
 * mano e che cosa cambierebbe nelle plusvalenze. Niente Swing. La scelta la scrive chi apre la finestra, con i due valori di {@link Scelta}.
 *
 * <p>{@link Domanda#Leggi} e {@link Domanda#CercaOvunque} vanno in rete: mai sull'EDT.
 */
final class Principale_PrezzoVista {

    private Principale_PrezzoVista() {
    }

    /** Di che cosa è il prezzo: di un movimento dell'archivio, di quello che si sta scrivendo nella sua maschera, o di una moneta a una data. */
    enum Uso {
        MOVIMENTO, MASCHERA, MONETA
    }

    /** Quanto è preciso l'istante di una quotazione. */
    enum Grana {
        /** Non è una quotazione: gli euro del movimento. */
        EURO,
        MINUTO,
        /** Il vecchio archivio dei prezzi sa solo l'ora. */
        ORA,
        /** Il cambio di Banca d'Italia è uno al giorno. */
        GIORNO
    }

    /** Oltre questi minuti la quotazione si segnala: è il limite del programma per i prezzi che trova da solo ({@link Prezzi#PRECISIONE_PREZZO_MS}). */
    static final long LONTANO = 5;
    /** Come il programma segna un valore scritto a mano nel campo 40. */
    static final String A_MANO = "|||Personalizzato";
    private static final String PERSONALIZZATO = "Personalizzato";

    /** Una delle due monete. {@code simbolo} è il nome nell'archivio, {@code quotato} quello con cui la si cerca (WBNB vale BNB). */
    record Gamba(String simbolo, String quotato, String address, String rete, String tipo, BigDecimal qta, boolean esce) {

        boolean Fiat() {
            return "FIAT".equalsIgnoreCase(tipo);
        }

        boolean Nft() {
            return "NFT".equalsIgnoreCase(tipo);
        }

        String Nome() {
            return Principale_TransazioniVista.Moneta(simbolo);
        }

        boolean ConIndirizzo() {
            return Funzioni_WalletDeFi.isValidAddress(address, rete);
        }
    }

    /**
     * Un prezzo trovato.
     *
     * @param riferimento la moneta come va nel campo 40, con il nome accanto se la fonte lo sa
     * @param valore il valore in euro di tutta la quantità, mai negativo
     */
    record Prezzo(Gamba gamba, String riferimento, String fonte, long istante, Grana grana, long distanza, BigDecimal unitario, BigDecimal valore) {

        long Minuti() {
            return Math.abs(distanza) / 60000;
        }

        boolean Lontano() {
            return grana == Grana.ORA || grana == Grana.MINUTO && Math.abs(distanza) > LONTANO * 60000;
        }

        String Quando() {
            return switch (grana) {
                case EURO -> "-";
                case ORA -> "Nella stessa ora";
                case GIORNO -> "Cambio del giorno";
                case MINUTO -> Minuti() == 0 ? "Stesso minuto" : (Minuti() == 1 ? "1 minuto " : Minuti() + " minuti ") + (distanza < 0 ? "prima" : "dopo");
            };
        }

        /** {@code BTC a 74.630,05 €, OKX, stesso minuto}. */
        String Racconto() {
            if (grana == Grana.EURO) return "Sono gli euro del movimento";
            return NomeFonte(fonte) + ", " + Quando().toLowerCase(Locale.ITALY) + ", 1 " + NomiNFT.Uno(gamba.simbolo()) + " a " + Euro(unitario);
        }

        Scelta Scegli() {
            return new Scelta(valore.toPlainString(), riferimento + "|" + (istante == 0 ? "" : istante) + "|" + unitario.toPlainString() + "|" + fonte);
        }

        private int Ordine() {
            return grana == Grana.EURO ? 0 : grana == Grana.MINUTO ? 1 : 2;
        }
    }

    /** Quello che resta scritto: il valore in euro con due decimali e il campo 40. */
    record Scelta(String valore, String riferimento) {
    }

    /** Un importo scritto a mano. {@code errore} non è vuoto se non si legge, {@code unitario} c'è solo se si è scritto il prezzo di una moneta. */
    record Scritto(BigDecimal valore, Gamba gamba, BigDecimal unitario, String errore) {

        boolean Buono() {
            return errore.isEmpty();
        }
    }

    // ------------------------------------------------------------------------------------------------ la domanda

    static final class Domanda {
        final Uso uso;
        /** L'ID del movimento, {@code null} se non è un movimento dell'archivio. */
        final String id;
        final long istante;
        final List<Gamba> gambe = new ArrayList<>();
        /** Il valore di adesso, zero se manca. */
        final BigDecimal adesso;
        /** Da dove viene il valore di adesso: {@code Fonte} può essere vuota. */
        final Prezzi.InfoPrezzo inUso;
        /** Per una moneta a una data: dove vale il prezzo scelto, già in frasi. */
        final String dove;
        List<Prezzo> prezzi = List.of();
        /** Quanti euro valeva un dollaro quel giorno, {@code null} se il cambio non c'è. */
        BigDecimal dollaro;

        private Domanda(Uso uso, String id, long istante, BigDecimal adesso, Prezzi.InfoPrezzo inUso, String dove) {
            this.uso = uso;
            this.id = id;
            this.istante = istante;
            this.adesso = adesso;
            this.inUso = inUso;
            this.dove = dove;
        }

        boolean Manca() {
            if (uso == Uso.MOVIMENTO) {
                String[] v = Principale.MappaCryptoWallet.get(id);
                return v != null && adesso.signum() == 0 && !"SI".equalsIgnoreCase(v[32]);
            }
            return adesso.signum() == 0 && (inUso.Fonte == null || inUso.Fonte.isBlank());
        }

        /** Le monete di cui ha senso scrivere il prezzo di una sola. */
        List<Gamba> DaPrezzare() {
            return gambe.stream().filter(g -> !g.Fiat() && g.qta().signum() != 0).toList();
        }

        /** I token con un indirizzo di contratto, per cercarne le pool: {simbolo, address, rete}. */
        List<String[]> ConIndirizzo() {
            return gambe.stream().filter(Gamba::ConIndirizzo).map(g -> new String[] {g.simbolo(), g.address(), g.rete()}).toList();
        }

        boolean InUso(Prezzo p) {
            if (inUso.Fonte == null || inUso.Fonte.isBlank() && p.grana() != Grana.EURO || inUso.Moneta == null) return false;
            return SenzaGruppo(inUso.Fonte).equalsIgnoreCase(p.fonte()) && Prezzi.InfoPrezzo.SeparaNome(inUso.Moneta)[0].equalsIgnoreCase(Prezzi.InfoPrezzo.SeparaNome(p.riferimento())[0])
                    && (inUso.timestamp == 0 || inUso.timestamp == p.istante()) && adesso.compareTo(p.valore()) == 0;
        }

        /** Legge i prezzi salvati attorno a quel momento, e scarica quelli che mancano. Va in rete. */
        Domanda Leggi() {
            LinkedHashSet<Prezzo> l = new LinkedHashSet<>();
            for (Gamba g : gambe) {
                PrezziPoolDex.SenzaPoolSe(g.Nft(), () -> Prezzi.CambioXXXEUR(g.quotato(), g.qta().toPlainString(), istante, g.address(), g.rete(), "", false));
                if (g.Fiat()) {
                    Valuta(g, l);
                    continue;
                }
                DaIndirizzo(g, l);
                DaExchange(g, l);
                DaArchivioVecchio(g, l);
            }
            List<Prezzo> ordinati = new ArrayList<>(l);
            ordinati.sort(Comparator.comparingInt(Prezzo::Ordine).thenComparingLong(Prezzo::Minuti).thenComparing(p -> gambe.indexOf(p.gamba())).thenComparing(p -> NomeFonte(p.fonte())));
            prezzi = ordinati;
            String cambio = Prezzi.CambioUSDEUR("1", FunzioniDate.ConvertiDatadaLong(istante));
            dollaro = Numero(cambio);
            return this;
        }

        /** Il valore è sempre positivo: con la quantità che esce, negativa, un acquisto pagato in dollari prendeva un valore sotto zero (bug B39). */
        private Prezzo Nuovo(Gamba g, String riferimento, String fonte, long quando, Grana grana, BigDecimal unitario) {
            return new Prezzo(g, riferimento, SenzaGruppo(fonte), quando, grana, grana == Grana.MINUTO ? quando - istante : 0, unitario, unitario.multiply(g.qta()).abs().setScale(2, RoundingMode.HALF_UP));
        }

        private void Valuta(Gamba g, LinkedHashSet<Prezzo> l) {
            if (g.simbolo().equalsIgnoreCase("EUR")) {
                l.add(Nuovo(g, g.simbolo(), "", istante, Grana.EURO, BigDecimal.ONE));
            } else if (g.simbolo().equalsIgnoreCase("USD")) {
                BigDecimal c = Numero(Prezzi.CambioUSDEUR("1", FunzioniDate.ConvertiDatadaLong(istante)));
                if (c != null) l.add(Nuovo(g, g.simbolo(), "bancaditalia", istante, Grana.GIORNO, c.abs().stripTrailingZeros()));
            }
        }

        private void DaIndirizzo(Gamba g, LinkedHashSet<Prezzo> l) {
            if (!g.ConIndirizzo()) return;
            List<Prezzi.InfoPrezzo> trovati = Prezzi.DammiListaPrezziDaDatabase("", istante, g.rete(), g.address(), 60, g.qta());
            if (trovati.isEmpty()) {
                Prezzi.RecuperaTassidiCambiodaAddress_Coingecko(FunzioniDate.ConvertiDatadaLong(istante), g.address(), g.rete(), g.quotato());
                trovati = Prezzi.DammiListaPrezziDaDatabase("", istante, g.rete(), g.address(), 60, g.qta());
            }
            for (Prezzi.InfoPrezzo p : trovati) l.add(Nuovo(g, g.simbolo(), p.Fonte, p.timestamp, Grana.MINUTO, p.prezzoUnitario));
        }

        /** Per nome solo le monete senza indirizzo, e quelle con un indirizzo che CoinGecko conosce: un token qualunque può avere il nome di un altro. */
        private void DaExchange(Gamba g, LinkedHashSet<Prezzo> l) {
            if (g.ConIndirizzo() && DatabaseH2.GestitiCoingecko_Leggi(g.address() + "_" + g.rete()) == null) return;
            List<Prezzi.InfoPrezzo> trovati = Prezzi.DammiListaPrezziDaDatabase(g.quotato(), istante, "", "", 60, g.qta());
            if (trovati.isEmpty()) {
                Prezzi.RecuperaPrezziDaCCXT(g.quotato(), istante);
                trovati = Prezzi.DammiListaPrezziDaDatabase(g.quotato(), istante, "", "", 60, g.qta());
            }
            //con il nome, se la fonte lo conosce (omonimi di CoinMarketCap): è la moneta che finisce nel campo 40
            for (Prezzi.InfoPrezzo p : trovati) l.add(Nuovo(g, Prezzi.InfoPrezzo.ConNome(g.quotato(), p.NomeMoneta), p.Fonte, p.timestamp, Grana.MINUTO, p.prezzoUnitario));
        }

        private void DaArchivioVecchio(Gamba g, LinkedHashSet<Prezzo> l) {
            String ora = FunzioniDate.ConvertiDatadaLongallOra(istante);
            long quando = FunzioniDate.ConvertiDatainLongMinuto(ora + ":00");
            BigDecimal p = Numero(DatabaseH2.XXXEUR_Leggi(ora + " " + g.quotato()));
            if (p != null) l.add(Nuovo(g, g.quotato(), DatabaseH2.XXXEUR_LeggiPers(ora + " " + g.quotato()) != null ? VECCHIO_MANO : VECCHIO_DB, quando, Grana.ORA, p));
            if (!g.ConIndirizzo()) return;
            String chiave = ora + "_" + g.address() + "_" + g.rete();
            p = Numero(DatabaseH2.PrezzoAddressChain_Leggi(chiave));
            if (p != null) l.add(Nuovo(g, g.simbolo(), DatabaseH2.PrezzoAddressChainPers_Leggi(chiave) != null ? VECCHIO_MANO : VECCHIO_COINGECKO, quando, Grana.ORA, p));
        }

        /** Scarica i prezzi da tutte le fonti, anche dalle pool dei DEX e gli omonimi di CoinMarketCap: poi serve {@link #Leggi}. Va in rete. */
        void CercaOvunque() {
            List<Gamba> cripto = gambe.stream().filter(g -> !g.Fiat()).toList();
            //gli exchange si interrogano per tutte le monete in un colpo solo, le altre fonti una moneta per volta
            List<String> simboli = new ArrayList<>();
            for (Gamba g : cripto) simboli.add(DaCercare(g));
            Prezzi.RecuperaPrezziDaCCXTTutti(simboli, istante);
            for (Gamba g : cripto) {
                String nome = DaCercare(g);
                if (g.ConIndirizzo()) {
                    Prezzi.RecuperaTassidiCambiodaAddress_Coingecko(FunzioniDate.ConvertiDatadaLong(istante), g.address(), g.rete(), nome);
                    PrezziDefiLlama.ScaricaIstante(istante, g.address(), g.rete());
                    //le pool dei DEX da qui si chiedono sempre, anche con l'opzione spenta (scelta dell'utente del 09/12/2026): il prezzo si vede in tabella
                    //ma nessun calcolo lo usa finché l'utente non lo sceglie. Un NFT non ha una pool
                    PrezziPoolDex.SenzaPoolSe(g.Nft(), () -> PrezziPoolDex.ScaricaIstante(istante, g.address(), g.rete(), true));
                }
                ServizioPrezziClient.tentaRecupero(nome, istante);
                Prezzi.RecuperaPrezziDaCoinMarketCap(nome, istante, true);
            }
        }

        private String DaCercare(Gamba g) {
            String alias = AliasPrezziToken.Alias(g.address(), g.rete(), istante);
            return alias != null ? alias : g.simbolo();
        }

        // -------------------------------------------------------------------------------------------- l'importo scritto

        /**
         * @param gamba la moneta di cui si è scritto il prezzo di una, {@code null} se l'importo è di tutto
         * @return {@code null} se il campo è vuoto
         */
        Scritto Leggi(String testo, Gamba gamba, boolean inDollari) {
            if (testo == null || testo.isBlank()) return null;
            BigDecimal b = FormatoNumeri.LeggiPrezzo(testo);
            if (b == null) return new Scritto(null, gamba, null, gamba == null ? "Non è un importo. Scrivilo per esempio così: 1234,56" : "Non è un prezzo. Scrivilo per esempio così: 0,0123");
            if (inDollari) {
                if (dollaro == null) return new Scritto(null, gamba, null, "Il cambio di quel giorno non c'è. Scrivi l'importo in euro.");
                b = b.multiply(dollaro);
            }
            if (gamba == null) return new Scritto(b.setScale(2, RoundingMode.HALF_UP), null, null, "");
            return new Scritto(b.multiply(gamba.qta()).abs().setScale(2, RoundingMode.HALF_UP), gamba, b.stripTrailingZeros(), "");
        }

        /**
         * Per un movimento resta scritto solo il valore. Per una moneta a una data serve il prezzo di una: se è quello che si è scritto va tenuto com'è, perché
         * ricavarlo dal valore arrotondato al centesimo lo cambierebbe.
         */
        Scelta Scegli(Scritto s) {
            boolean preciso = uso == Uso.MONETA && s.unitario() != null;
            return new Scelta(s.valore().toPlainString(), preciso ? s.gamba().simbolo() + "|" + istante + "|" + s.unitario().toPlainString() + "|" + PERSONALIZZATO : A_MANO);
        }

        /** {@code 1.715,00 € in tutto, cioè 2.858,33 € per 1 ETH}. */
        String Racconta(Scritto s) {
            if (s == null) return "";
            if (!s.Buono()) return s.errore();
            List<Gamba> l = DaPrezzare();
            Gamba g = s.gamba() != null ? s.gamba() : l.isEmpty() ? null : l.get(0);
            if (s.valore().signum() == 0 && s.unitario() == null) return "Vale zero.";
            if (g == null) return Principale_TransazioniVista.Euro(s.valore()) + " in tutto.";
            BigDecimal una = s.unitario() != null ? s.unitario() : s.valore().divide(g.qta().abs(), 20, RoundingMode.HALF_UP);
            return Principale_TransazioniVista.Euro(s.valore()) + " in tutto, cioè " + Euro(una) + " per 1 " + NomiNFT.Uno(g.simbolo()) + ".";
        }
    }

    private static final String VECCHIO_DB = "DB Interno (Old)", VECCHIO_MANO = "Personalizzato (Old)", VECCHIO_COINGECKO = "coingecko (Old)";

    /** La domanda su un movimento dell'archivio, senza i prezzi trovati. {@code null} se non c'è più. */
    static Domanda DiMovimento(String id) {
        String[] v = id == null ? null : Principale.MappaCryptoWallet.get(id);
        if (v == null) return null;
        BigDecimal valore = Numero(v[15]);
        Domanda d = new Domanda(Uso.MOVIMENTO, id, Istante(v), valore == null ? BigDecimal.ZERO : valore, new Prezzi.InfoPrezzo(v[40] == null ? "" : v[40]), null);
        String rete = Funzioni.TrovaReteDaIMovimento(v);
        Aggiungi(d, v[8], v[9], v[10], v[26], rete, true);
        Aggiungi(d, v[11], v[12], v[13], v[28], rete, false);
        return d;
    }

    /** La domanda su una o due monete a un certo istante, senza i prezzi trovati. Non cambia le monete ricevute. */
    static Domanda DiMonete(Uso uso, Moneta esce, Moneta entra, Prezzi.InfoPrezzo adesso, long istante, String rete, String dove) {
        //i prezzi della finestra hanno il secondo, non i millesimi
        long t = FunzioniDate.ConvertiDatainLongSecondo(FunzioniDate.ConvertiDatadaLongAlSecondo(istante));
        Domanda d = new Domanda(uso, null, t, adesso.prezzoQta == null ? BigDecimal.ZERO : adesso.prezzoQta, adesso, dove);
        for (Moneta m : new Moneta[] {esce, entra})
            if (m != null) Aggiungi(d, m.Moneta, m.Tipo, m.Qta, m.MonetaAddress, rete, m == esce);
        return d;
    }

    /** La rete e l'indirizzo vanno insieme: senza una rete conosciuta anche l'indirizzo non conta. */
    private static void Aggiungi(Domanda d, String simbolo, String tipo, String qta, String address, String rete, boolean esce) {
        if (simbolo == null || simbolo.isBlank()) return;
        boolean conosciuta = rete != null && Principale.MappaRetiSupportate.get(rete) != null;
        String r = conosciuta ? rete : "", a = conosciuta && address != null ? address : "";
        String quotato = Principale.Mappa_AddressRete_Nome.get(a + "_" + r);
        BigDecimal q = Numero(qta);
        d.gambe.add(new Gamba(simbolo, quotato != null ? quotato : simbolo, a, r, tipo == null ? "" : tipo, q == null ? BigDecimal.ZERO : q, esce));
    }

    /** Dove vale il prezzo di una moneta a una data: sta fra i prezzi scritti a mano, che il programma guarda per primi. */
    static String DoveVale(String moneta) {
        return "Per " + Principale_TransazioniVista.Moneta(moneta) + " a quell'ora, ovunque serva il suo prezzo: giacenze a data, valori del W/RW e rimanenze del T/RT.\nI movimenti che hanno già un prezzo non cambiano.";
    }

    /** L'istante di un movimento: i secondi stanno nell'ID, e se lì non si leggono vale il minuto. */
    static long Istante(String[] v) {
        String t = FunzioniDate.DataOraAlSecondo(v);
        return FunzioniDate.ConvertiDatainLongSecondo(t.length() == 16 ? t + ":00" : t);
    }

    private static BigDecimal Numero(String s) {
        return Principale_TransazioniVista.NumeroDi(s);
    }

    static String Euro(BigDecimal unitario) {
        return unitario.signum() == 0 ? "0,00 €" : Principale_TransazioniVista.Unitario(unitario, BigDecimal.ONE);
    }

    /** Un prezzo a mano porta fra parentesi il gruppo per cui vale: a chi sceglie non serve. */
    private static String SenzaGruppo(String fonte) {
        return fonte == null ? "" : fonte.contains("TUTTI") ? fonte.split("\\(")[0].trim() : fonte;
    }

    private static final Map<String, String> NOMI = Map.ofEntries(Map.entry("binance", "Binance"), Map.entry("cryptocom", "Crypto.com"), Map.entry("bybit", "Bybit"), Map.entry("okx", "OKX"),
            Map.entry("coinbase", "Coinbase"), Map.entry("bitstamp", "Bitstamp"), Map.entry("kucoin", "KuCoin"), Map.entry("bitget", "Bitget"), Map.entry("kraken", "Kraken"), Map.entry("coingecko", "CoinGecko"),
            Map.entry("defillama", "DefiLlama"), Map.entry("bancaditalia", "Banca d'Italia"), Map.entry("pooldex", "Pool dei DEX"), Map.entry("personalizzato", "Scritto a mano"),
            Map.entry(VECCHIO_DB.toLowerCase(Locale.ROOT), "Archivio vecchio"), Map.entry(VECCHIO_MANO.toLowerCase(Locale.ROOT), "Scritto a mano"), Map.entry(VECCHIO_COINGECKO, "CoinGecko"));

    /** Il nome di una fonte come si legge a video. Nel campo 40 resta quello di sempre. */
    static String NomeFonte(String fonte) {
        if (fonte == null || fonte.isBlank()) return "";
        return NOMI.getOrDefault(SenzaGruppo(fonte).toLowerCase(Locale.ROOT), fonte);
    }

    // ------------------------------------------------------------------------------------------------ che cosa cambia

    /** Un altro movimento che cambia risultato. */
    record Altro(String id, BigDecimal prima, BigDecimal dopo) {
    }

    /** Il risultato del movimento, la plusvalenza e i redditi da derivati degli anni e gli altri movimenti che cambiano, dal più vecchio. */
    record Effetto(BigDecimal prima, BigDecimal dopo, boolean derivato, List<TreeMap<String, BigDecimal>> plus, List<TreeMap<String, BigDecimal>> derivati, List<Altro> altri) {

        List<String> Anni() {
            TreeSet<String> s = new TreeSet<>(Principale_OpzioniVista.AnniCambiati(plus));
            s.addAll(Principale_OpzioniVista.AnniCambiati(derivati));
            return List.copyOf(s);
        }

        boolean Niente() {
            return prima.compareTo(dopo) == 0 && altri.isEmpty();
        }
    }

    private static BigDecimal[] Risultati(String[] v) {
        BigDecimal p = Numero(v[19]), d = Derivati.Risultato(v);
        return new BigDecimal[] {p == null ? BigDecimal.ZERO : p, d == null ? BigDecimal.ZERO : d};
    }

    private static TreeMap<String, BigDecimal> Somma(int quale) {
        TreeMap<String, BigDecimal> m = new TreeMap<>(Comparator.reverseOrder());
        for (String[] v : Principale.MappaCryptoWallet.values()) if (v[1] != null && v[1].length() >= 4) m.merge(v[1].substring(0, 4), Risultati(v)[quale], BigDecimal::add);
        return m;
    }

    /** Quanto è durata l'ultima prova, in millisecondi: dice se la prossima può partire da sola. */
    static volatile long durata = -1;

    /** Oltre questo tempo la prova non parte da sola: durante il calcolo la finestra è ferma. */
    static final long DA_SOLA = 700;

    static long DurataPrevista() {
        if (durata >= 0) return durata;
        //la prima volta: la passata dell'avvio è più lenta delle altre, quindi conta anche quanti sono i movimenti (0,4 secondi con 31.000, misurato il 27/12/2026)
        return Math.min(Calcoli_PlusvalenzeNew.DurataUltimaCompleta * 2, Principale.MappaCryptoWallet.size() / 60);
    }

    /** Le plusvalenze con altri valori in qualche campo del movimento. Li calcola il motore e rimette tutto com'era: <b>solo sull'EDT</b>. */
    static Effetto Prova(String id, Map<Integer, String> campi) {
        long inizio = System.nanoTime();
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        Map<String, BigDecimal[]> prima = new TreeMap<>();
        for (String[] v : Principale.MappaCryptoWallet.values()) prima.put(v[0], Risultati(v));
        TreeMap<String, BigDecimal> plus = Somma(0), derivati = Somma(1);
        Effetto e = Calcoli_PlusvalenzeNew.ProvaMovimento(id, campi, () -> {
            String[] v = Principale.MappaCryptoWallet.get(id);
            boolean derivato = Derivati.Risultato(v) != null;
            List<Altro> altri = new ArrayList<>();
            for (String[] x : Principale.MappaCryptoWallet.values()) {
                BigDecimal[] era = prima.get(x[0]), ora = Risultati(x);
                if (era == null || x[0].equals(id)) continue;
                int k = era[0].compareTo(ora[0]) != 0 ? 0 : 1;
                if (era[k].compareTo(ora[k]) != 0) altri.add(new Altro(x[0], era[k], ora[k]));
            }
            int k = derivato ? 1 : 0;
            return new Effetto(prima.get(id)[k], Risultati(v)[k], derivato, List.of(plus, Somma(0)), List.of(derivati, Somma(1)), altri);
        });
        durata = (System.nanoTime() - inizio) / 1000000;
        return e;
    }

    /** I campi che cambiano con una scelta, per {@link #Prova}. */
    static Map<Integer, String> Campi(Scelta s) {
        return Map.of(15, s.valore(), 32, "SI", 40, s.riferimento());
    }
}
