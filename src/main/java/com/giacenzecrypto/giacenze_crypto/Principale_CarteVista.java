package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.Principale_Carte.Tipo;
import com.giacenzecrypto.giacenze_crypto.Principale_Carte.Totali;
import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Fatto;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Che cosa racconta la pagina <i>Tutte le carte</i> ({@link GUI_Carte}) delle righe che prepara {@link Principale_Carte}: quanto si è speso, dove, con quale
 * carta e in quali mesi, che cosa si ripete ogni mese e che cosa manca. Senza Swing. <b>Informativa</b>, e senza regole di somma proprie: i totali sono
 * sempre {@link Principale_Carte#Somma}, le categorie {@link Principale_CarteCategorie#Categoria}.
 */
final class Principale_CarteVista {

    private Principale_CarteVista() {
    }

    /** I nomi dei gruppi che non sono esercenti. */
    static final String SENZA_ESERCENTE = "Esercente non indicato", CONTANTI = "Contanti e commissioni";

    /** Quante spese di fila, una al mese, servono per dire che una spesa si ripete. */
    private static final int MESI_DI_FILA = 4;
    /** Quanto può cambiare l'importo di una spesa che si ripete: un abbonamento che rincara resta lo stesso abbonamento. */
    private static final BigDecimal VARIAZIONE = new BigDecimal("1.15");

    private static final Pattern SPREAD = Pattern.compile("spread ([+-]?[0-9]+(?:[.,][0-9]+)?) EUR");

    /** Le carte il cui file aggiunge esercente e addebito ai movimenti già importati, con il file da caricare. */
    private static final Map<String, String> FILE_CON_ESERCENTI = new LinkedHashMap<>();

    static {
        FILE_CON_ESERCENTI.put("ether.fi", "il file delle spese dell'app ether.fi");
        FILE_CON_ESERCENTI.put("MiniPay", "il file delle spese dell'app MiniPay");
        FILE_CON_ESERCENTI.put("OKX", "l'estratto conto mensile in PDF");
    }

    // ------------------------------------------------------------------------------------------------ le righe

    /** Le righe di tutte le carte con la loro categoria, dalla più recente. */
    static final class Archivio {
        final List<Principale_Carte.Voce> voci;
        /** Righe dei file senza un importo in euro leggibile, per carta: non sono fra le {@link #voci}. */
        final Map<String, Integer> senzaEuro;
        final Principale_CarteCategorie.Regole regole;
        final Map<String, String> scelte;
        private final Map<Principale_Carte.Voce, String> categorie = new IdentityHashMap<>();

        Archivio(Collection<Principale_Carte.Voce> voci, Map<String, Integer> senzaEuro, Principale_CarteCategorie.Regole regole, Map<String, String> scelte) {
            List<Principale_Carte.Voce> l = new ArrayList<>(voci);
            l.sort(Comparator.comparing(Principale_Carte.Voce::data).reversed());
            this.voci = l;
            this.senzaEuro = senzaEuro;
            this.regole = regole;
            this.scelte = scelte;
        }

        /** Le stesse righe con altre scelte di categoria. */
        Archivio Con(Map<String, String> nuove) {
            return new Archivio(voci, senzaEuro, regole, nuove);
        }

        String Categoria(Principale_Carte.Voce v) {
            return categorie.computeIfAbsent(v, x -> Principale_CarteCategorie.Categoria(x, scelte, regole));
        }

        /** @param carta {@code null} per tutte. @param anno 0 per tutti */
        List<Principale_Carte.Voce> Di(String carta, int anno) {
            return Principale_Carte.Filtra(voci, carta, anno);
        }

        /** L'anno da cui aprire la pagina: l'ultimo con delle righe, 0 se non ce ne sono. */
        int UltimoAnno() {
            List<Integer> l = Principale_Carte.Anni(voci);
            return l.isEmpty() ? 0 : l.get(0);
        }
    }

    /** Una chiave per ritrovare la riga dopo una rilettura: non hanno tutte un ID. */
    static String Chiave(Principale_Carte.Voce v) {
        return v.idMovimento() != null ? v.idMovimento() : String.join("|", v.carta(), v.data(), v.descrizione(), v.importo().toPlainString());
    }

    /** Quello che conta come uscita: le ricariche e gli altri movimenti no. */
    static boolean Uscita(Principale_Carte.Voce v) {
        return v.tipo() != Tipo.RICARICA && v.tipo() != Tipo.ALTRO;
    }

    static List<Principale_Carte.Voce> Uscite(Collection<Principale_Carte.Voce> l) {
        return l.stream().filter(Principale_CarteVista::Uscita).toList();
    }

    static BigDecimal Speso(Collection<Principale_Carte.Voce> l) {
        return Principale_Carte.Somma(l).UscitaNetta();
    }

    /** L'esercente o la causale come si legge nell'elenco. */
    static String Nome(Principale_Carte.Voce v) {
        String e = Principale_CarteCategorie.Esercente(v);
        return switch (v.tipo()) {
            case SPESA -> e.isEmpty() ? SENZA_ESERCENTE : e;
            case RIMBORSO -> e.isEmpty() ? "Rimborso" : "Rimborso, " + e;
            case CONTANTI -> "Prelievo di contanti";
            case COMMISSIONE -> v.descrizione().toLowerCase(java.util.Locale.ROOT).startsWith("atm") ? "Commissione sul prelievo" : v.descrizione().startsWith("Commissione") ? v.descrizione() : "Commissione";
            case RICARICA -> "Ricarica";
            case ALTRO -> v.descrizione().isBlank() ? "Altro movimento" : v.descrizione();
        };
    }

    // ------------------------------------------------------------------------------------------------ i gruppi

    /**
     * Le righe di un esercente, di una categoria o di un mese.
     *
     * @param chiave con cui si ritrova: due scritture dello stesso esercente hanno la stessa
     * @param righe dalla più recente
     */
    record Gruppo(String chiave, String nome, String categoria, List<Principale_Carte.Voce> righe) {
        Totali Totali() {
            return Principale_Carte.Somma(righe);
        }

        BigDecimal Speso() {
            return Totali().UscitaNetta();
        }

        List<Principale_Carte.Voce> Spese() {
            return righe.stream().filter(v -> v.tipo() == Tipo.SPESA).toList();
        }

        List<String> Carte() {
            return righe.stream().map(Principale_Carte.Voce::carta).distinct().sorted(String.CASE_INSENSITIVE_ORDER).toList();
        }

        /** Le carte in poco spazio. */
        String CarteInBreve() {
            List<String> l = Carte();
            return l.size() <= 2 ? String.join(", ", l) : l.size() + " carte";
        }

        /** La spesa media, {@code null} senza spese. */
        BigDecimal Media() {
            List<Principale_Carte.Voce> s = Spese().stream().filter(v -> !v.senzaPrezzo()).toList();
            return s.isEmpty() ? null : Totali().spese().divide(BigDecimal.valueOf(s.size()), 2, RoundingMode.HALF_UP);
        }

        /** È un esercente vero, a cui si può dare una categoria. */
        boolean Esercente() {
            return righe.stream().anyMatch(Principale_CarteCategorie::Categorizzabile) && !chiave.equals(SENZA_ESERCENTE);
        }
    }

    private static String ChiaveEsercente(Principale_Carte.Voce v) {
        if (v.tipo() == Tipo.CONTANTI || v.tipo() == Tipo.COMMISSIONE) return CONTANTI;
        return Principale_CarteCategorie.Esercente(v).isEmpty() ? SENZA_ESERCENTE : Principale_CarteCategorie.Chiave(v);
    }

    private static List<Gruppo> Gruppi(Archivio a, Collection<Principale_Carte.Voce> l, Function<Principale_Carte.Voce, String> chiave, Function<Principale_Carte.Voce, String> nome) {
        Map<String, List<Principale_Carte.Voce>> m = new LinkedHashMap<>();
        for (Principale_Carte.Voce v : l) m.computeIfAbsent(chiave.apply(v), k -> new ArrayList<>()).add(v);
        List<Gruppo> r = new ArrayList<>();
        //il nome e la categoria sono quelli della riga più recente
        m.forEach((k, righe) -> r.add(new Gruppo(k, nome.apply(righe.get(0)), a.Categoria(righe.get(0)), righe)));
        r.sort(Comparator.comparing(Gruppo::Speso).reversed().thenComparing(Gruppo::nome, String.CASE_INSENSITIVE_ORDER));
        return r;
    }

    /** Gli esercenti, dal più costoso. Contanti e spese senza esercente fanno un gruppo ciascuno. */
    static List<Gruppo> PerEsercente(Archivio a, Collection<Principale_Carte.Voce> l) {
        return Gruppi(a, Uscite(l), Principale_CarteVista::ChiaveEsercente, v -> {
            String k = ChiaveEsercente(v);
            return k.equals(CONTANTI) || k.equals(SENZA_ESERCENTE) ? k : Principale_CarteCategorie.Esercente(v);
        });
    }

    /** Le categorie, dalla più costosa. */
    static List<Gruppo> PerCategoria(Archivio a, Collection<Principale_Carte.Voce> l) {
        return Gruppi(a, Uscite(l), a::Categoria, a::Categoria);
    }

    /** I mesi con almeno una riga, dal più recente. */
    static List<Gruppo> PerMese(Archivio a, Collection<Principale_Carte.Voce> l) {
        List<Gruppo> r = new ArrayList<>(Gruppi(a, l.stream().filter(v -> !v.Mese().isEmpty()).toList(), Principale_Carte.Voce::Mese, v -> NomeMese(v.Mese())));
        r.sort(Comparator.comparing(Gruppo::chiave).reversed());
        return r;
    }

    /** {@code 2026-08} come «Agosto 2026». */
    static String NomeMese(String mese) {
        String n = Principale_Periodo.NomeMese(Integer.parseInt(mese.substring(5, 7)));
        return n.substring(0, 1).toUpperCase(java.util.Locale.ITALY) + n.substring(1) + " " + mese.substring(0, 4);
    }

    /** La parte sul totale in percentuale, {@code null} se non ha senso (totale zero o negativo, o niente). */
    static Integer Quota(BigDecimal parte, BigDecimal totale) {
        return totale.signum() <= 0 || parte.signum() == 0 ? null : parte.multiply(new BigDecimal(100)).divide(totale, 0, RoundingMode.HALF_UP).intValue();
    }

    static String InPercento(Integer quota) {
        return quota == null ? "" : quota == 0 ? "<1%" : quota + "%";
    }

    // ------------------------------------------------------------------------------------------------ quanto

    /** Le uscite di ogni mese dell'anno, o di ogni anno se {@code anno} è 0. */
    static TreeMap<String, BigDecimal> Andamento(Archivio a, String carta, int anno) {
        TreeMap<String, BigDecimal> m = new TreeMap<>();
        if (anno == 0) {
            for (int x : Principale_Carte.Anni(a.voci)) m.put(String.valueOf(x), Speso(a.Di(carta, x)));
            return m;
        }
        for (int i = 1; i <= 12; i++) m.put(String.format("%04d-%02d", anno, i), BigDecimal.ZERO);
        PerMese(a, a.Di(carta, anno)).forEach(g -> m.put(g.chiave(), g.Speso()));
        return m;
    }

    /** Dopo quanti giorni dall'inizio dell'anno la prima riga fa pensare che manchino i dati: meno se l'archivio comincia lì, di più se prima qualcosa c'era. */
    private static final int GIORNI_SE_COMINCIA = 31, GIORNI_SE_RIPRENDE = 90;

    /**
     * L'anno contro quello prima, a parità di giorni se è l'anno in corso. Non si confronta con un anno di cui manca l'inizio: sembrerebbe di aver speso di
     * più solo perché prima non c'erano i dati.
     *
     * @return una frase, vuota se non c'è niente da dire
     */
    static String Confronto(Archivio a, String carta, int anno, LocalDate oggi) {
        if (anno == 0) return "";
        List<Principale_Carte.Voce> prima = a.Di(carta, anno - 1);
        if (prima.isEmpty()) return "";
        LocalDate prime = prima.get(prima.size() - 1).Giorno();
        boolean comincia = a.Di(carta, 0).stream().noneMatch(v -> v.Giorno() != null && v.Giorno().isBefore(prime));
        if (prime.getDayOfYear() > (comincia ? GIORNI_SE_COMINCIA : GIORNI_SE_RIPRENDE)) return "Nel " + (anno - 1) + " i movimenti cominciano il " + FunzioniDate.DataItaliana(prime.toString()) + ", quindi i due anni non si confrontano.";
        boolean inCorso = anno == oggi.getYear();
        String fino = oggi.toString().substring(5);
        if (inCorso) prima = prima.stream().filter(v -> v.data().substring(5, 10).compareTo(fino) <= 0).toList();
        BigDecimal ora = Speso(a.Di(carta, anno)), allora = Speso(prima);
        if (allora.signum() <= 0) return "";
        int k = ora.subtract(allora).multiply(new BigDecimal(100)).divide(allora, 0, RoundingMode.HALF_UP).intValue();
        String quando = inCorso ? "nello stesso periodo del " + (anno - 1) : "nel " + (anno - 1);
        return (k == 0 ? "Come " : Math.abs(k) + "% in " + (k > 0 ? "più" : "meno") + " che ") + quando + ", quando erano " + SezioniUI.ConSimbolo(allora) + ".";
    }

    // ------------------------------------------------------------------------------------------------ che cosa si ripete

    /**
     * Una spesa che torna ogni mese.
     *
     * @param importo quello dell'ultima volta
     * @param finita l'ultimo mese, {@code null} se alla fine del periodo andava ancora avanti
     */
    record Ripetuta(String chiave, String nome, BigDecimal importo, YearMonth finita) {
        /** In poco spazio, per l'elenco. */
        String InBreve() {
            return finita == null ? "Ogni mese" : String.format("Fino a %02d/%d", finita.getMonthValue(), finita.getYear());
        }
    }

    /**
     * Gli esercenti con una spesa al mese, per almeno quattro mesi di fila, sempre dello stesso importo o quasi. Prima quelle che vanno ancora avanti alla fine
     * del periodo, poi quelle che nel periodo sono finite: chi ha disdetto un abbonamento deve ritrovarlo nell'anno in cui lo pagava.
     *
     * @param anno 0 per tutti
     */
    static List<Ripetuta> Ripetute(Archivio a, String carta, int anno, LocalDate oggi) {
        List<Ripetuta> r = new ArrayList<>();
        LocalDate fine = Fine(anno, oggi);
        String limite = fine.toString();
        List<Principale_Carte.Voce> l = a.Di(carta, 0).stream().filter(v -> v.Giorno() != null && v.data().substring(0, 10).compareTo(limite) <= 0).toList();
        for (Gruppo g : PerEsercente(a, l)) {
            if (!g.Esercente()) continue;
            Ripetuta x = SeSiRipete(g, YearMonth.from(fine));
            if (x != null && (x.finita() == null || anno == 0 || x.finita().getYear() == anno)) r.add(x);
        }
        r.sort(Comparator.comparing((Ripetuta x) -> x.finita() != null).thenComparing(Comparator.comparing(Ripetuta::importo).reversed()));
        return r;
    }

    private static Ripetuta SeSiRipete(Gruppo g, YearMonth fine) {
        List<Principale_Carte.Voce> s = g.Spese();
        for (int i = 0; i + MESI_DI_FILA <= s.size(); i++) {
            if (!QuattroDiFila(s, i)) continue;
            //dopo un rincaro più forte gli ultimi mesi non sono più uguali agli altri, ma se è sempre una al mese non è finita
            int k = i;
            while (k > 0 && Mese(s, k - 1).equals(Mese(s, k).plusMonths(1))) k--;
            //l'ultima può ancora dover arrivare
            boolean continua = k == 0 && !Mese(s, 0).isBefore(fine.minusMonths(1));
            return new Ripetuta(g.chiave(), g.nome(), s.get(k).importo().abs(), continua ? null : Mese(s, k));
        }
        return null;
    }

    private static YearMonth Mese(List<Principale_Carte.Voce> s, int i) {
        return YearMonth.parse(s.get(i).Mese());
    }

    /** Da {@code i} in giù, cioè indietro nel tempo, una spesa al mese per quattro mesi, tutte dello stesso importo o quasi. */
    private static boolean QuattroDiFila(List<Principale_Carte.Voce> s, int i) {
        YearMonth ultimo = Mese(s, i);
        BigDecimal minimo = null, massimo = null;
        for (int k = i; k < i + MESI_DI_FILA; k++) {
            if (!Mese(s, k).equals(ultimo.minusMonths(k - i))) return false;
            BigDecimal b = s.get(k).importo().abs();
            minimo = minimo == null ? b : minimo.min(b);
            massimo = massimo == null ? b : massimo.max(b);
        }
        //un'altra spesa nel primo o nell'ultimo dei quattro mesi: non è una al mese
        if (i > 0 && Mese(s, i - 1).equals(ultimo)) return false;
        if (i + MESI_DI_FILA < s.size() && Mese(s, i + MESI_DI_FILA).equals(ultimo.minusMonths(MESI_DI_FILA - 1))) return false;
        return minimo.signum() > 0 && massimo.compareTo(minimo.multiply(VARIAZIONE)) <= 0;
    }

    /** L'ultimo giorno del periodo: oggi per l'anno in corso e per tutti gli anni. */
    static LocalDate Fine(int anno, LocalDate oggi) {
        return anno == 0 || anno >= oggi.getYear() ? oggi : LocalDate.of(anno, 12, 31);
    }

    // ------------------------------------------------------------------------------------------------ una spesa in cripto

    /**
     * I dati in più di una spesa che è un movimento: che cosa è uscito, la plusvalenza che ha generato e quanto è costato il cambio, se il file della carta lo
     * ha detto.
     *
     * @return nome, valore e spiegazione
     */
    static List<String[]> InCripto(Principale_Carte.Voce v, String[] m) {
        List<String[]> r = new ArrayList<>();
        if (m == null || m.length < 20) return r;
        boolean esce = m[8] != null && !m[8].isBlank();
        BigDecimal q = Funzioni.NumeroONull(esce ? m[10] : m[13]);
        String moneta = esce ? m[8] : m[11];
        if (q != null && q.signum() != 0) r.add(new String[] {esce ? "È uscito" : "È tornato", Principale_PrestitiVista.QtaBreve(q.abs(), TokenPool.SimboloBase(moneta)), null});
        BigDecimal p = Funzioni.NumeroONull(m[19]);
        if (esce && p != null && !v.senzaPrezzo()) r.add(new String[] {"Plusvalenza", SezioniUI.ConSimbolo(p), "Quella del movimento: una spesa in cripto è una vendita"});
        BigDecimal s = Spread(v);
        if (s != null) r.add(new String[] {"Costo del cambio", SezioniUI.ConSimbolo(s), "Quanto valeva la cripto uscita in più dell'addebito. Negativo se è andata meglio"});
        return r;
    }

    /**
     * {@link #InCripto(Principale_Carte.Voce, String[])} di una riga dell'elenco. Di una spesa in più parti la plusvalenza e il costo del cambio sono la somma: le
     * monete uscite possono essere diverse, e le dicono le parti.
     */
    static List<String[]> DatiInCripto(Principale_Carte.Voce v, Function<String, String[]> cerca) {
        if (v.parti().isEmpty()) return InCripto(v, v.idMovimento() == null ? null : cerca.apply(v.idMovimento()));
        List<String[]> r = new ArrayList<>();
        BigDecimal plusvalenza = BigDecimal.ZERO;
        for (Principale_Carte.Voce p : v.parti()) {
            String[] m = cerca.apply(p.idMovimento());
            BigDecimal x = m == null || m.length < 20 ? null : Funzioni.NumeroONull(m[19]);
            plusvalenza = x == null || plusvalenza == null ? null : plusvalenza.add(x);
        }
        if (plusvalenza != null) r.add(new String[] {"Plusvalenza", SezioniUI.ConSimbolo(plusvalenza), "Quella delle " + v.parti().size() + " parti: una spesa in cripto è una vendita"});
        BigDecimal s = Spread(v);
        if (s != null) r.add(new String[] {"Costo del cambio", SezioniUI.ConSimbolo(s), "Quanto valeva la cripto uscita in più dell'addebito. Negativo se è andata meglio"});
        return r;
    }

    /** Una parte di una spesa in poco spazio: l'ora, che cosa è uscito e quanto valeva. */
    static String Parte(Principale_Carte.Voce p, String[] m) {
        BigDecimal q = m == null || m.length < 20 ? null : Funzioni.NumeroONull(m[10]);
        return (p.data().length() >= 16 ? p.data().substring(11, 16) + ", " : "") + (q == null || q.signum() == 0 ? "" : Principale_PrestitiVista.QtaBreve(q.abs(), TokenPool.SimboloBase(m[8])) + ", ") + SezioniUI.ConSimbolo(p.importo().abs());
    }

    /** Lo spread scritto nelle note dall'abbinamento con il file della carta ({@link MiniPay_SpeseCarta#Segno}, con la virgola), {@code null} se non c'è. */
    static BigDecimal Spread(Principale_Carte.Voce v) {
        if (!v.parti().isEmpty()) return v.parti().stream().map(Principale_CarteVista::Spread).filter(java.util.Objects::nonNull).reduce(BigDecimal::add).orElse(null);
        Matcher x = SPREAD.matcher(v.dettaglio() == null ? "" : v.dettaglio());
        return x.find() ? new BigDecimal(x.group(1).replace("+", "").replace(',', '.')) : null;
    }

    // ------------------------------------------------------------------------------------------------ che cosa manca

    /**
     * @param fatti che cosa manca, in ordine di importanza
     * @param fornitore la carta di cui manca il file, {@code null} se non è una sola
     * @param daCaricare un file risolve almeno una parte
     * @param senzaPrezzo la prima riga senza prezzo, {@code null} se non ce ne sono
     */
    record Mancante(List<Fatto> fatti, String fornitore, boolean daCaricare, Principale_Carte.Voce senzaPrezzo) {
    }

    /** Che cosa proporre in <i>Carica un file</i> per il file di una carta: la piattaforma e il tipo ({@link GUI_CaricaFile#ProponiFornitore}), {@code null} se la carta non ne ha uno. */
    static String FileDaProporre(String carta) {
        return carta == null || !FILE_CON_ESERCENTI.containsKey(carta) ? null : carta + (carta.equals("OKX") ? " Estratto conto della carta" : " Spese della carta");
    }

    static Mancante CheCosaManca(Archivio a, String carta, int anno) {
        List<Fatto> f = new ArrayList<>();
        List<String> daCaricare = new ArrayList<>();
        List<Principale_Carte.Voce> l = a.Di(carta, anno);
        List<Principale_Carte.Voce> senza = l.stream().filter(Principale_Carte.Voce::senzaPrezzo).toList();
        if (!senza.isEmpty()) {
            f.add(new Fatto(senza.size() == 1 ? "Una spesa senza prezzo" : senza.size() + " spese senza prezzo",
                    senza.size() == 1 ? "Non è nei totali finché il suo valore non c'è." : "Non sono nei totali finché il loro valore non c'è."));
        }
        FILE_CON_ESERCENTI.forEach((c, quale) -> {
            long n = l.stream().filter(v -> v.carta().equals(c) && v.tipo() == Tipo.SPESA && Principale_CarteCategorie.Esercente(v).isEmpty()).count();
            if (n == 0) return;
            daCaricare.add(c);
            f.add(new Fatto(n == 1 ? "Una spesa " + c + " senza esercente" : n + " spese " + c + " senza esercente", "Lo aggiunge " + quale + ", con l'importo addebitato davvero."));
        });
        a.senzaEuro.forEach((c, n) -> {
            if (n > 0 && (carta == null || carta.equals(c))) f.add(new Fatto(n == 1 ? "Una riga " + c + " senza euro" : n + " righe " + c + " senza euro", n == 1 ? "Nel suo file non c'è un importo in euro, quindi non è contata." : "Nel loro file non c'è un importo in euro, quindi non sono contate."));
        });
        List<Principale_Carte.Voce> ricariche = l.stream().filter(v -> Principale_Carte.DETTAGLIO_RICARICA_NON_ABBINATA.equals(v.dettaglio())).toList();
        if (!ricariche.isEmpty()) {
            BigDecimal t = ricariche.stream().map(Principale_Carte.Voce::importo).reduce(BigDecimal.ZERO, BigDecimal::add);
            f.add(new Fatto(ricariche.size() == 1 ? "Una ricarica che nel Fiat Wallet non c'è" : ricariche.size() + " ricariche che nel Fiat Wallet non ci sono",
                    (ricariche.size() == 1 ? "È del " + FunzioniDate.DataItaliana(ricariche.get(0).data().substring(0, 10)) + ", di " : "In tutto ") + SezioniUI.ConSimbolo(t) + ".\nIl file del Fiat Wallet copre quei giorni, ma non ha un'uscita di quell'importo."));
        }
        return new Mancante(f, daCaricare.size() == 1 ? daCaricare.get(0) : null, !daCaricare.isEmpty(), senza.isEmpty() ? null : senza.get(0));
    }

    // ------------------------------------------------------------------------------------------------ da classificare

    /**
     * Un esercente ancora da classificare, o una spesa sola se l'esercente non si conosce.
     *
     * @param esempio la riga più recente
     */
    record DaDire(Principale_CarteCategorie.DaClassificare chi, Gruppo gruppo) {
        Principale_Carte.Voce esempio() {
            return gruppo.righe().get(0);
        }

        /** La scelta vale per una spesa sola: l'esercente non c'è. */
        boolean SoloQuesta() {
            return chi.chiave().startsWith(Principale_CarteCategorie.PREFISSO_MOVIMENTO);
        }

        String Nome() {
            return FunzioniDate.DataItaliana(chi.esercente());
        }
    }

    static List<DaDire> DaClassificare(Archivio a, Collection<Principale_Carte.Voce> l) {
        Map<String, List<Principale_Carte.Voce>> m = new LinkedHashMap<>();
        for (Principale_Carte.Voce v : l) if (Principale_CarteCategorie.Categorizzabile(v)) m.computeIfAbsent(Principale_CarteCategorie.Chiave(v), k -> new ArrayList<>()).add(v);
        List<DaDire> r = new ArrayList<>();
        for (Principale_CarteCategorie.DaClassificare x : Principale_CarteCategorie.DaClassificare(l, a.scelte, a.regole)) {
            r.add(new DaDire(x, new Gruppo(x.chiave(), x.esercente(), Principale_CarteCategorie.DA_CLASSIFICARE, m.getOrDefault(x.chiave(), List.of()))));
        }
        return r;
    }

    /** Quanta parte di spese e rimborsi ha una categoria: mai 100 se manca qualcosa, mai 0 se c'è qualcosa. */
    static int Classificato(Archivio a, Collection<Principale_Carte.Voce> l) {
        List<Principale_Carte.Voce> tutte = l.stream().filter(Principale_CarteCategorie::Categorizzabile).toList();
        List<Principale_Carte.Voce> no = tutte.stream().filter(v -> a.Categoria(v).equals(Principale_CarteCategorie.DA_CLASSIFICARE)).toList();
        if (no.isEmpty()) return 100;
        Integer q = Quota(Speso(no).max(BigDecimal.ZERO), Speso(tutte));
        if (q == null) q = 0;
        return Math.max(no.size() == tutte.size() ? 0 : 1, Math.min(99, 100 - q));
    }

    /** Le categorie fra cui scegliere: quelle del file e quelle che l'utente ha già scritto. */
    static List<String> Categorie(Archivio a) {
        java.util.LinkedHashSet<String> s = new java.util.LinkedHashSet<>(a.regole.Nomi());
        s.addAll(new java.util.TreeSet<>(a.scelte.values()));
        return Collections.unmodifiableList(new ArrayList<>(s));
    }

    // ------------------------------------------------------------------------------------------------ come si scrive

    /** L'importo con il segno, le entrate con il più. */
    static String ConSegno(BigDecimal b) {
        return (b.signum() > 0 ? "+" : "") + SezioniUI.ConSimbolo(b);
    }

    static String Quante(long n, String una, String tante) {
        return n == 1 ? "1 " + una : FormatoNumeri.Formatta(String.valueOf(n), FormatoNumeri.Tipo.QUANTITA) + " " + tante;
    }
}
