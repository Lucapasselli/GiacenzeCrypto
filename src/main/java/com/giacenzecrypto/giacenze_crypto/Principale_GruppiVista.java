package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale_GruppiWalletRW.*;

import com.giacenzecrypto.giacenze_crypto.Dichiarazioni.Dichiarazione;
import com.giacenzecrypto.giacenze_crypto.Dichiarazioni.Famiglia;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Che cosa racconta e che cosa fa la pagina <i>Gruppi wallet</i> ({@link GUI_Gruppi_Pannello}): i gruppi con i loro wallet, dove metterne uno, che cosa cambierebbe,
 * come si divide un periodo e come si torna indietro. Senza Swing. Le regole dei periodi (date dedotte, sovrapposizioni, righi dell'anno) restano in
 * {@link Principale_GruppiWalletRW} e {@link Calcoli_RW_PeriodiCrypto}: qui si leggono e basta.
 */
final class Principale_GruppiVista {

    private Principale_GruppiVista() {
    }

    static final String DA_CLASSIFICARE = "Da classificare";

    // ------------------------------------------------------------------------------------------------ i gruppi

    /**
     * Un wallet, cioè un nome di exchange o un indirizzo con la sua rete.
     *
     * @param primo il giorno del primo movimento, vuoto se non ne ha
     */
    record Wallet(String nome, int movimenti, String primo, String ultimo) {
        private boolean Indirizzo() {
            return nome.endsWith(")") && nome.indexOf(' ') > 20;
        }

        /** Un indirizzo si riconosce dall'inizio e dalla fine, il resto è nel suggerimento. */
        String Corto() {
            if (!Indirizzo()) return nome;
            int fine = nome.indexOf(' ');
            return nome.substring(0, 6) + "..." + nome.substring(fine - 4, fine);
        }

        /** La rete di un indirizzo, vuota per un exchange. */
        String Rete() {
            return Indirizzo() ? nome.substring(nome.lastIndexOf('(') + 1, nome.length() - 1) : "";
        }

        /** Come si nomina in una frase. */
        String Nome() {
            return Corto() + (Rete().isEmpty() ? "" : " su " + Rete());
        }
    }

    enum Bollo {
        TUO("Lo paghi tu"), PAGATO("Già pagato"), CAMBIA("Cambia nell'anno");

        final String testo;

        Bollo(String testo) {
            this.testo = testo;
        }
    }

    /**
     * @param id {@code Wallet 101}
     * @param bollo il segno del gruppo, che vale dove non c'è un periodo
     * @param noto è il gruppo preconfigurato di un exchange
     */
    record Gruppo(String id, String nome, boolean bollo, boolean noto, List<Wallet> wallet, List<String[]> periodi) {
        boolean DaClassificare() {
            return id.equals(GRUPPO_NON_CLASSIFICATI);
        }

        int Movimenti() {
            return wallet.stream().mapToInt(Wallet::movimenti).sum();
        }

        /** I tratti in cui si divide l'anno: ognuno è un rigo, se in quel tratto il gruppo ha avuto qualcosa. */
        List<String[]> Tratti(int anno) {
            return Calcoli_RW_PeriodiCrypto.trattiCrypto(String.valueOf(anno), periodi, bollo);
        }

        Bollo DiChiE(int anno) {
            TreeSet<String> s = new TreeSet<>();
            for (String[] t : Tratti(anno)) s.add(t[Calcoli_RW_PeriodiCrypto.TC_BOLLO]);
            return s.size() > 1 ? Bollo.CAMBIA : s.contains(BOLLO_SI) ? Bollo.PAGATO : Bollo.TUO;
        }

        /** I periodi di un tipo con le loro date effettive, dal primo. */
        List<Finestra> Finestre(String tipo) {
            return finestreEffettive(periodi, tipo);
        }

        /** Il periodo di liquidità di quel giorno, {@code null} se non c'è. */
        String[] Societa(LocalDate giorno) {
            for (Finestra f : Finestre(TIPO_FIAT)) if (f.copre(giorno)) return f.riga;
            return null;
        }

        String StatoEstero(LocalDate giorno) {
            String[] p = Societa(giorno);
            return p == null ? "" : Paese(p[COL_STATO_ESTERO]);
        }

        /** Il giorno del primo movimento, {@code null} se non ne ha. */
        LocalDate Nasce() {
            return wallet.stream().map(Wallet::primo).filter(s -> !s.isEmpty()).min(Comparator.naturalOrder()).map(LocalDate::parse).orElse(null);
        }

        /** Lo stesso gruppo con altri periodi, per far vedere che cosa cambierebbe. */
        Gruppo Con(List<String[]> nuovi) {
            return new Gruppo(id, nome, bollo, noto, wallet, nuovi);
        }
    }

    /** {@code 040} come «Irlanda», vuoto senza codice. L'elenco ufficiale è tutto in maiuscolo. */
    static String Paese(String codice) {
        if (codice == null || codice.isBlank()) return "";
        if (StatiEsteri.isItalia(codice)) return "Italia";
        String nome = StatiEsteri.nome(codice).trim();
        if (nome.isEmpty()) return codice.trim();
        StringBuilder s = new StringBuilder();
        for (String p : nome.toLowerCase(Locale.ITALY).split("\\s+")) {
            if (!s.isEmpty()) s.append(' ');
            s.append(!s.isEmpty() && List.of("di", "del", "della", "e", "ed").contains(p) || p.isEmpty() ? p : Character.toUpperCase(p.charAt(0)) + p.substring(1));
        }
        return s.toString();
    }

    /**
     * L'anno di cui si parla: fino a giugno quello appena chiuso, che si sta per dichiarare, poi quello in corso.
     */
    static int Anno(LocalDate oggi) {
        return oggi.getMonthValue() <= 6 ? oggi.getYear() - 1 : oggi.getYear();
    }

    /**
     * I gruppi che hanno almeno un wallet con dei movimenti: per primo quello da classificare, poi dal più usato.
     */
    static List<Gruppo> Leggi(Collection<String[]> movimenti) {
        Map<String, Object[]> conti = new TreeMap<>();
        for (String[] v : movimenti) {
            if (v == null || v.length < 4 || v[3] == null || v[3].isBlank()) continue;
            String giorno = v[1] == null || v[1].length() < 10 ? "" : v[1].substring(0, 10);
            Object[] c = conti.computeIfAbsent(v[3], k -> new Object[] {0, giorno, giorno});
            c[0] = (int) c[0] + 1;
            if (giorno.isEmpty()) continue;
            if (giorno.compareTo((String) c[1]) < 0 || ((String) c[1]).isEmpty()) c[1] = giorno;
            if (giorno.compareTo((String) c[2]) > 0) c[2] = giorno;
        }
        Map<String, List<Wallet>> perGruppo = new HashMap<>();
        conti.forEach((w, c) -> perGruppo.computeIfAbsent(DatabaseH2.Pers_GruppoWallet_Leggi(w, true), k -> new ArrayList<>()).add(new Wallet(w, (int) c[0], (String) c[1], (String) c[2])));
        List<Gruppo> l = new ArrayList<>();
        Map<String, String[]> alias = DatabaseH2.Pers_GruppoAlias_LeggiTabella();
        perGruppo.forEach((id, w) -> {
            w.sort(Comparator.comparing(Wallet::movimenti).reversed().thenComparing(Wallet::nome, String.CASE_INSENSITIVE_ORDER));
            String[] a = alias.get(id);
            l.add(new Gruppo(id, id.equals(GRUPPO_NON_CLASSIFICATI) ? DA_CLASSIFICARE : NomeDi(id, a), a != null && "S".equalsIgnoreCase(a[2]), gruppoEPredefinito(id), w, caricaPeriodi(id)));
        });
        l.sort(Comparator.comparing((Gruppo g) -> !g.DaClassificare()).thenComparing(Comparator.comparing(Gruppo::Movimenti).reversed()).thenComparing(Gruppo::id, ORDINE_GRUPPO));
        return l;
    }

    private static String NomeDi(String id, String[] alias) {
        return alias == null || alias[1] == null || alias[1].isBlank() ? id : alias[1].trim();
    }

    // ------------------------------------------------------------------------------------------------ dove va un wallet

    /**
     * Dove si può mettere un wallet.
     *
     * @param id il gruppo, {@code null} per uno nuovo a cui dare un nome
     */
    record Destinazione(String id, String nome, String perche) {
    }

    /** Il gruppo che il programma propone per un wallet da classificare, {@code null} se non lo sa. */
    static Destinazione Proposta(Wallet w, List<Gruppo> gruppi) {
        String exchange = exchangeIdDaSorgente(w.nome());
        if (!exchange.isEmpty()) {
            String id = gruppoPreconfigurato(exchange);
            if (!id.isEmpty()) return new Destinazione(id, NomeDi(id, DatabaseH2.Pers_GruppoAlias_Leggi(id)), "È un exchange conosciuto");
        }
        if (w.Rete().isEmpty()) return null;
        String indirizzo = w.nome().substring(0, w.nome().indexOf(' ') + 1);
        for (Gruppo g : gruppi) {
            if (!g.DaClassificare() && g.wallet().stream().anyMatch(x -> x.nome().regionMatches(true, 0, indirizzo, 0, indirizzo.length()))) {
                return new Destinazione(g.id(), g.nome(), "Lì c'è già lo stesso indirizzo su un'altra rete");
            }
        }
        return null;
    }

    /**
     * Tutti i gruppi in cui si può spostare: quelli che si usano, quelli vuoti a cui è stato dato un nome, gli exchange conosciuti. L'ultimo è un gruppo nuovo.
     *
     * @param adesso il gruppo dove il wallet sta già, che non è una destinazione
     */
    static List<Destinazione> Destinazioni(List<Gruppo> gruppi, String adesso) {
        List<Destinazione> l = new ArrayList<>(), exchange = new ArrayList<>();
        List<Gruppo> usati = gruppi.stream().filter(g -> !g.DaClassificare() && !g.id().equals(adesso)).sorted(Comparator.comparing(Gruppo::nome, String.CASE_INSENSITIVE_ORDER)).toList();
        for (Gruppo g : usati) l.add(new Destinazione(g.id(), g.nome(), "Lo usi già"));
        for (String[] a : Vuoti(gruppi)) {
            if (a[0].equals(adesso) || Libero(a)) continue;
            if (gruppoEPredefinito(a[0])) exchange.add(new Destinazione(a[0], a[1], "Exchange conosciuto"));
            else l.add(new Destinazione(a[0], a[1], "È ancora vuoto"));
        }
        exchange.sort(Comparator.comparing(Destinazione::nome, String.CASE_INSENSITIVE_ORDER));
        l.addAll(exchange);
        if (!GRUPPO_NON_CLASSIFICATI.equals(adesso)) l.add(new Destinazione(GRUPPO_NON_CLASSIFICATI, DA_CLASSIFICARE, "Lo decidi dopo"));
        if (PrimoLibero(gruppi) != null) l.add(new Destinazione(null, "Un gruppo nuovo", "Gli dai tu il nome"));
        return l;
    }

    /** I gruppi in cui adesso non c'è nessun wallet: numero, nome, bollo, origine. */
    private static List<String[]> Vuoti(List<Gruppo> gruppi) {
        List<String[]> l = new ArrayList<>();
        for (String[] a : DatabaseH2.Pers_GruppoAlias_LeggiTabella().values()) {
            if (!a[0].equals(GRUPPO_NON_CLASSIFICATI) && gruppi.stream().noneMatch(g -> g.id().equals(a[0]))) l.add(a);
        }
        l.sort(Comparator.comparing(a -> a[0], ORDINE_GRUPPO));
        return l;
    }

    /** Un gruppo mai usato si chiama ancora come il suo numero. */
    private static boolean Libero(String[] a) {
        return a[1] == null || a[1].isBlank() || a[1].trim().equalsIgnoreCase(a[0]);
    }

    /** Il primo gruppo mai usato, {@code null} se sono finiti. */
    static String PrimoLibero(List<Gruppo> gruppi) {
        return Vuoti(gruppi).stream().filter(a -> Libero(a) && !gruppoEPredefinito(a[0])).map(a -> a[0]).findFirst().orElse(null);
    }

    /**
     * Che cosa non va in un nome, vuoto se va bene. Due gruppi con lo stesso nome non si distinguerebbero nel quadro stampato.
     *
     * @param id il gruppo che prende il nome
     */
    static String NonVa(String nome, String id) {
        String n = PulisciNome(nome);
        if (n.isEmpty()) return "Scrivi un nome.";
        for (String[] a : DatabaseH2.Pers_GruppoAlias_LeggiTabella().values()) {
            if (!a[0].equals(id) && n.equalsIgnoreCase(a[1] == null ? "" : a[1].trim())) return "C'è già un gruppo che si chiama " + n + ".";
        }
        return "";
    }

    static String PulisciNome(String nome) {
        return nome == null ? "" : Funzioni.NormalizzaNomeStringente(nome.replaceAll("[()]", " ")).replaceAll("\\s+", " ").trim();
    }

    // ------------------------------------------------------------------------------------------------ fare, e tornare indietro

    /** Com'erano i wallet e i gruppi prima di una modifica. */
    static final class Foto {
        private final Map<String, String> wallet = new LinkedHashMap<>();
        private final Map<String, String[]> nomi = new LinkedHashMap<>();
        private final Map<String, List<String[]>> periodi = new LinkedHashMap<>();

        Foto(Collection<String> nomiWallet, Collection<String> gruppi) {
            for (String w : nomiWallet) wallet.put(w, DatabaseH2.Pers_GruppoWallet_Leggi(w, true));
            for (String g : gruppi) {
                nomi.put(g, DatabaseH2.Pers_GruppoAlias_Leggi(g));
                periodi.put(g, caricaPeriodi(g));
            }
        }

        void Rimetti() {
            wallet.forEach(DatabaseH2::Pers_GruppoWallet_Scrivi);
            nomi.forEach((g, a) -> DatabaseH2.Pers_GruppoAlias_Scrivi(g, a[1], "S".equals(a[2]), a[3]));
            periodi.forEach(Principale_GruppiWalletRW::salvaPeriodi);
        }

        /** Riguardava i wallet, quindi le plusvalenze possono cambiare, e non solo il W/RW. */
        boolean HaSpostato() {
            return !wallet.isEmpty();
        }
    }

    /**
     * Mette dei wallet in un gruppo.
     *
     * @param nomeNuovo il nome da dare al gruppo, {@code null} per lasciargli il suo
     */
    static Foto Sposta(Collection<String> wallet, String gruppo, String nomeNuovo) {
        Foto f = new Foto(wallet, nomeNuovo == null ? List.of() : List.of(gruppo));
        if (nomeNuovo != null) Rinomina(gruppo, PulisciNome(nomeNuovo));
        for (String w : wallet) DatabaseH2.Pers_GruppoWallet_Scrivi(w, gruppo);
        return f;
    }

    /** Il bollo di tutto il gruppo: anche dei suoi periodi cripto, che altrimenti direbbero il contrario. */
    static Foto CambiaBollo(Gruppo g, boolean pagato) {
        Foto f = new Foto(List.of(), List.of(g.id()));
        allineaBolloGruppo(g.id(), pagato);
        propagaBolloAiPeriodi(g.id(), pagato);
        return f;
    }

    /**
     * Salva i periodi. Se quelli cripto hanno tutti lo stesso bollo lo prende anche il gruppo, che vale nei buchi fra un periodo e l'altro.
     *
     * @throws IllegalArgumentException con il motivo, se i periodi non stanno insieme: non scrive niente
     */
    static Foto SalvaPeriodi(Gruppo g, List<String[]> righe) {
        Foto f = new Foto(List.of(), List.of(g.id()));
        List<String> errori = salvaPeriodi(g.id(), righe);
        if (!errori.isEmpty()) throw new IllegalArgumentException(String.join("\n", errori));
        String s = statoBolloPeriodi(g.id());
        if (s.equals(BOLLO_STATO_TUTTI_SI)) allineaBolloGruppo(g.id(), true);
        else if (s.equals(BOLLO_STATO_TUTTI_NO)) allineaBolloGruppo(g.id(), false);
        return f;
    }

    /** I periodi che il programma propone per questo gruppo, vuoto se non ne ha. */
    static List<String[]> DelProgramma(Gruppo g) {
        List<String[]> l = g.noto() ? ripristinaTuttiAlDefault(g.id()) : null;
        return l == null ? List.of() : l;
    }

    /** I periodi del gruppo sono diversi da quelli del programma: cambiati, aggiunti o eliminati. */
    static boolean DiversiDalProgramma(Gruppo g) {
        List<String[]> suoi = DelProgramma(g);
        return !suoi.isEmpty() && (suoi.size() != g.periodi().size() || g.periodi().stream().anyMatch(r -> !ORIGINE_SISTEMA.equals(r[COL_ORIGINE])));
    }

    // ------------------------------------------------------------------------------------------------ dividere un periodo

    enum Cambio { BOLLO, SOCIETA, CHIUSO }

    /**
     * I periodi dopo un cambiamento.
     *
     * @param dal il primo giorno della novità. Per un conto chiuso, il primo giorno senza conto
     * @param riapre solo per un conto chiuso: il giorno in cui ha riaperto, {@code null} se non ha riaperto
     * @param nuovo solo per bollo e società: riceve il periodo che comincia quel giorno, da riempire
     */
    static List<String[]> Dividi(Gruppo g, Cambio cambio, LocalDate dal, LocalDate riapre, java.util.function.Consumer<String[]> nuovo) {
        List<String[]> l = new ArrayList<>();
        for (String[] r : g.periodi()) l.add(r.clone());
        if (cambio == Cambio.CHIUSO) {
            for (String tipo : List.of(TIPO_CRYPTO, TIPO_FIAT)) {
                //senza periodi di liquidità non c'è niente da chiudere: i dati della società nessuno li ha scritti
                if (tipo.equals(TIPO_FIAT) && g.Finestre(TIPO_FIAT).isEmpty()) continue;
                String[] dopo = Taglia(l, g, tipo, dal);
                if (dopo == null) continue;
                if (riapre == null) l.remove(dopo);
                else dopo[COL_DATA_INIZIO] = riapre.toString();
            }
            return l;
        }
        String tipo = cambio == Cambio.BOLLO ? TIPO_CRYPTO : TIPO_FIAT;
        String[] dopo = Taglia(l, g, tipo, dal);
        if (dopo == null) dopo = Aggiungi(l, tipo, dal, PrimaDelProssimo(g, tipo, dal), BOLLO_SI.equals(bolloDefault(g)));
        dopo[COL_ORIGINE] = ORIGINE_UTENTE;
        nuovo.accept(dopo);
        return l;
    }

    private static String bolloDefault(Gruppo g) {
        return g.bollo() ? BOLLO_SI : BOLLO_NO;
    }

    /**
     * Fa cominciare un periodo quel giorno, dividendo quello che c'era.
     *
     * @return il periodo che comincia quel giorno, {@code null} se lì non ce n'era nessuno
     */
    private static String[] Taglia(List<String[]> l, Gruppo g, String tipo, LocalDate dal) {
        List<Finestra> f = finestreEffettive(l, tipo);
        if (f.isEmpty()) {
            if (tipo.equals(TIPO_FIAT)) return null;
            //nessun periodo vuol dire uno solo, da sempre
            String[] unico = Aggiungi(l, tipo, null, null, g.bollo());
            f = List.of(new Finestra(unico, null, null, false));
        }
        for (Finestra x : f) {
            if (!x.copre(dal)) continue;
            if (dal.equals(x.inizio)) {
                x.riga[COL_DATA_INIZIO] = dal.toString();
                return x.riga;
            }
            String[] dopo = x.riga.clone();
            dopo[COL_PROGRESSIVO] = String.valueOf(prossimoProgressivo(l, tipo));
            dopo[COL_DATA_INIZIO] = dal.toString();
            dopo[COL_ORIGINE] = ORIGINE_UTENTE;
            dopo[COL_CHIAVE_DEFAULT] = "";
            //la data dedotta si scrive: con un periodo in più potrebbe dedursene un'altra
            if (x.inizioDedotto) x.riga[COL_DATA_INIZIO] = x.inizio.toString();
            x.riga[COL_DATA_FINE] = dal.minusDays(1).toString();
            x.riga[COL_ORIGINE] = ORIGINE_UTENTE;
            l.add(dopo);
            return dopo;
        }
        return null;
    }

    private static String[] Aggiungi(List<String[]> l, String tipo, LocalDate dal, LocalDate al, boolean bollo) {
        String[] r = new String[COLONNE_PERIODO];
        Arrays.fill(r, "");
        r[COL_TIPO] = tipo;
        r[COL_PROGRESSIVO] = String.valueOf(prossimoProgressivo(l, tipo));
        r[COL_DATA_INIZIO] = dal == null ? "" : dal.toString();
        r[COL_DATA_FINE] = al == null ? "" : al.toString();
        r[COL_MOD_INIZIALE] = MOD_SOLO_RESIDUO;
        r[COL_MOD_FINALE] = MOD_SOLO_RESIDUO;
        r[COL_BOLLO] = tipo.equals(TIPO_CRYPTO) ? bollo ? BOLLO_SI : BOLLO_NO : "";
        r[COL_ORIGINE] = ORIGINE_UTENTE;
        l.add(r);
        return r;
    }

    /** Un periodo in più, ancora senza date. */
    static String[] Nuovo(Gruppo g, String tipo) {
        return Aggiungi(new ArrayList<>(g.periodi()), tipo, null, null, g.bollo());
    }

    private static LocalDate PrimaDelProssimo(Gruppo g, String tipo, LocalDate dal) {
        return g.Finestre(tipo).stream().map(f -> f.inizio).filter(d -> d != null && d.isAfter(dal)).min(Comparator.naturalOrder()).map(d -> d.minusDays(1)).orElse(null);
    }

    /**
     * Che cosa cambia nei righi cripto, anno per anno: una riga per ogni anno diverso.
     *
     * @param da il primo anno da guardare
     */
    static List<String> CheCosaCambia(Gruppo prima, Gruppo dopo, int da, int a) {
        List<String> l = new ArrayList<>();
        for (int anno = da; anno <= a; anno++) {
            List<String[]> p = prima.Tratti(anno), d = dopo.Tratti(anno);
            List<String> che = new ArrayList<>();
            if (p.size() != d.size()) che.add((d.size() == 1 ? "un rigo solo" : d.size() + " righi") + " invece di " + (p.size() == 1 ? "uno" : String.valueOf(p.size())));
            else if (Diversi(p, d, Calcoli_RW_PeriodiCrypto.TC_DATA_INIZIO) || Diversi(p, d, Calcoli_RW_PeriodiCrypto.TC_DATA_FINE)) che.add("cambiano le date dei righi");
            if (prima.DiChiE(anno) != dopo.DiChiE(anno)) che.add("bollo: " + dopo.DiChiE(anno).testo.toLowerCase());
            else if (p.size() == d.size() && Diversi(p, d, Calcoli_RW_PeriodiCrypto.TC_BOLLO)) che.add("cambia quale rigo paga il bollo");
            if (che.isEmpty() && (Diversi(p, d, Calcoli_RW_PeriodiCrypto.TC_MOD_INIZIALE) || Diversi(p, d, Calcoli_RW_PeriodiCrypto.TC_MOD_FINALE))) che.add("cambia il valore nel primo o nell'ultimo giorno");
            if (!che.isEmpty()) l.add(anno + ": " + String.join(", ", che) + ".");
        }
        return l;
    }

    /** I tratti hanno qualcosa di diverso in questa colonna. Sono tanti quanti, tranne che per il calcolo ai confini: lì ne mancherebbe uno e si dice già. */
    private static boolean Diversi(List<String[]> a, List<String[]> b, int colonna) {
        for (int i = 0; i < Math.min(a.size(), b.size()); i++) {
            String x = a.get(i)[colonna], y = b.get(i)[colonna];
            boolean modo = colonna == Calcoli_RW_PeriodiCrypto.TC_MOD_INIZIALE || colonna == Calcoli_RW_PeriodiCrypto.TC_MOD_FINALE;
            //vuoto e «solo residuo» sono la stessa scelta
            if (!(modo && soloResiduo(x) && soloResiduo(y)) && !x.equals(y)) return true;
        }
        return false;
    }

    /** {@code Fino al 30/06/2026}, {@code Dal 01/07/2026}, con le date effettive. */
    static String Quando(Finestra f) {
        if (f.inizio == null && f.fine == null) return "Sempre";
        if (f.inizio == null) return "Fino al " + Giorno(f.fine);
        return "Dal " + Giorno(f.inizio) + (f.fine == null ? "" : " al " + Giorno(f.fine));
    }

    static String Giorno(LocalDate d) {
        return FunzioniDate.DataItaliana(d.toString());
    }

    /** Che cosa impedisce di salvare questi periodi, vuoto se si può. */
    static String NonSiPuo(List<String[]> periodi) {
        for (String tipo : List.of(TIPO_CRYPTO, TIPO_FIAT)) {
            String che = tipo.equals(TIPO_CRYPTO) ? "cripto" : "di liquidità";
            List<Finestra> f = finestreEffettive(periodi, tipo);
            for (Finestra x : f) if (x.inizio != null && x.fine != null && x.fine.isBefore(x.inizio)) return "Il periodo finisce il " + Giorno(x.fine) + ", prima di cominciare il " + Giorno(x.inizio) + ".";
            for (int i = 0; i < f.size(); i++) for (int k = i + 1; k < f.size(); k++) {
                if (finestreSovrapposte(f.get(i), f.get(k))) return "Due periodi " + che + " hanno gli stessi giorni: " + Minuscola(Quando(f.get(i))) + ", e " + Minuscola(Quando(f.get(k))) + ".";
            }
            if (f.stream().filter(x -> x.inizio == null && x.fine == null).count() > 1) return "C'è già un periodo " + che + " senza date.\nScrivi almeno quando comincia.";
        }
        return String.join("\n", validaPeriodi(periodi));
    }

    static String Minuscola(String s) {
        return s.isEmpty() ? s : Character.toLowerCase(s.charAt(0)) + s.substring(1);
    }

    /** I giorni che nessun periodo copre, e gli altri avvisi dei periodi, con le date come si leggono. */
    static List<String> Avvisi(List<String[]> periodi) {
        List<String> l = new ArrayList<>();
        for (String tipo : List.of(TIPO_CRYPTO, TIPO_FIAT)) {
            List<Finestra> f = finestreEffettive(periodi, tipo);
            String che = tipo.equals(TIPO_CRYPTO) ? "Cripto" : "Liquidità";
            if (f.stream().filter(x -> x.inizio == null && x.fine == null).count() > 1) l.add(che + ": più di un periodo è senza date, e conta solo il primo.");
            if (f.stream().anyMatch(x -> x.inizio == null && x.fine == null)) continue;
            for (int i = 1; i < f.size(); i++) {
                LocalDate fine = f.get(i - 1).fine, inizio = f.get(i).inizio;
                if (fine != null && inizio != null && fine.plusDays(1).isBefore(inizio)) l.add(che + ": nessun periodo dal " + Giorno(fine.plusDays(1)) + " al " + Giorno(inizio.minusDays(1)) + ".");
            }
        }
        return l;
    }

    // ------------------------------------------------------------------------------------------------ che cosa cambia spostando un wallet

    /** Un anno del W/RW prima e dopo. */
    record AnnoRw(String anno, Principale_ConfrontoRw.Modo prima, Principale_ConfrontoRw.Modo dopo) {
        boolean Diverso() {
            return !prima.impronta().equals(dopo.impronta());
        }

        /** Il bollo si può confrontare solo se nessun rigo ha errori. */
        boolean BolloCerto() {
            return prima.errori() == 0 && dopo.errori() == 0;
        }
    }

    /**
     * @param plusPrima plusvalenza cripto di ogni anno, {@code null} se i costi non sono separati per gruppo: lì spostare un wallet non la cambia
     */
    record Effetto(TreeMap<String, BigDecimal> plusPrima, TreeMap<String, BigDecimal> plusDopo, List<AnnoRw> rw) {
    }

    static boolean CostiPerGruppo() {
        return "SI".equalsIgnoreCase(DatabaseH2.Pers_Opzioni_Leggi("PlusXWallet"));
    }

    /** Gli anni il cui quadro è già stato presentato, dal più vecchio: il W/RW per i righi e il bollo, il T/RT per le plusvalenze. */
    static List<String> Presentati(Collection<Dichiarazione> archivio, Famiglia quadro) {
        return archivio.stream().filter(d -> d.Definitiva && d.Fam == quadro).map(d -> d.Anno).distinct().sorted().toList();
    }

    /** Al massimo tre anni: quelli presentati, i più recenti, e quello di cui si parla se si è chiuso. */
    static List<String> AnniDaProvare(List<String> presentati, LocalDate oggi) {
        TreeSet<String> s = new TreeSet<>(presentati);
        s.add(String.valueOf(oggi.getYear() - 1));
        List<String> l = new ArrayList<>(s);
        return l.subList(Math.max(0, l.size() - 3), l.size());
    }

    /** Quanto ci vuole più o meno, in millisecondi: un anno di W/RW costa come una passata delle plusvalenze o due (misurato il 26/12/2026). */
    static long Durata(int anni) {
        return Calcoli_PlusvalenzeNew.DurataUltimaCompleta * ((CostiPerGruppo() ? 2 : 0) + 3L * anni);
    }

    /**
     * Che cosa cambierebbe con questi wallet in un altro gruppo. Non scrive niente e usa solo i prezzi già in archivio. <b>Va chiamato dall'EDT</b>, come
     * {@link Calcoli_PlusvalenzeNew#Prova}.
     */
    static Effetto Prova(Map<String, String> spostati, List<String> anni) {
        TreeMap<String, BigDecimal> dopo = null, prima = null;
        if (CostiPerGruppo()) {
            dopo = Calcoli_PlusvalenzeNew.Prova(Map.of(), null, spostati, () -> Principale_OpzioniVista.PerAnno(Principale.MappaCryptoWallet.values()));
            prima = Principale_OpzioniVista.PerAnno(Principale.MappaCryptoWallet.values());
        }
        List<AnnoRw> l = new ArrayList<>();
        for (String a : anni) l.add(new AnnoRw(a, Principale_ConfrontoRw.Adesso(a), DatabaseH2.ConGruppi(spostati, () -> Principale_ConfrontoRw.Adesso(a))));
        return new Effetto(prima, dopo, l);
    }

    /** Gli anni presentati che uno spostamento può toccare: con i costi in comune le plusvalenze non cambiano, e il T/RT non c'entra. */
    static List<String> Toccabili(List<String> presentati, List<String> presentatiRt) {
        TreeSet<String> s = new TreeSet<>(presentati);
        if (CostiPerGruppo()) s.addAll(presentatiRt);
        return List.copyOf(s);
    }

    /** Che cosa può cambiare in quegli anni, prima di aver fatto i conti. */
    static String PossonoCambiare() {
        return CostiPerGruppo() ? "i righi e le plusvalenze di quegli anni possono cambiare" : "i righi di quegli anni possono cambiare";
    }

    /** {@code il 2024 e il 2025}. */
    static String Elenco(List<String> anni) {
        List<String> l = anni.stream().map(a -> "il " + a).toList();
        return l.size() < 2 ? String.join("", l) : String.join(", ", l.subList(0, l.size() - 1)) + " e " + l.get(l.size() - 1);
    }

    static String Quanti(int n) {
        return n == 1 ? "1 wallet" : Principale_SituazioneImport.Numero(n) + " wallet";
    }

    static String Righi(int n) {
        return n == 1 ? "1 rigo" : n + " righi";
    }
}
