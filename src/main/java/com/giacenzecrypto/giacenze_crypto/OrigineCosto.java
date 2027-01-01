package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Da dove viene il costo di una vendita o di uno scambio (31/12/2026). <b>Informativo e di sola lettura</b>: usa i lotti che il motore registra a ogni passata
 * ({@code LifoXID}), non ricalcola niente e non cambia nessun numero.
 *
 * <p>Si va indietro da un lotto all'altro e ci si ferma <b>dove il costo nasce</b> ({@link Tipo}). Uno scambio che ha realizzato è una nascita: da lì conta il suo valore, e
 * il costo di prima è già stato usato. Quelli che non hanno realizzato sono i {@link Passaggio passaggi}. I lotti si risalgono come in {@link OrigineCommissioni#Di}, mai per
 * ricorsione né ad albero: una vendita può avere migliaia di origini dopo centinaia di passaggi.</p>
 */
final class OrigineCosto {

    private OrigineCosto() {
    }

    private static final MathContext MC = MathContext.DECIMAL64;

    enum Tipo {
        ACQUISTO("Acquisti"), SCAMBIO("Scambi con plusvalenza"), PREMIO("Premi"), DEPOSITO("Depositi"),
        /** Una quantità uscita senza un lotto: il LiFo la conta a costo zero. */
        MANCA("Acquisti che mancano");

        final String nome;

        Tipo(String nome) {
            this.nome = nome;
        }
    }

    /**
     * Un movimento in cui nasce una parte del costo.
     *
     * @param moneta   quella del suo lotto
     * @param quantita quanta ne è finita qui
     * @param iniziale il costo del suo lotto intero
     * @param euro     quanto ne è finito qui
     */
    record Origine(String[] movimento, Tipo tipo, String moneta, BigDecimal quantita, BigDecimal iniziale, BigDecimal euro) {
    }

    /** Un movimento che ha passato il costo da una moneta all'altra, o da un gruppo di wallet all'altro. Le quantità sono la parte finita qui, zero dove il movimento non ne ha. */
    record Passaggio(String[] movimento, BigDecimal ceduta, BigDecimal ricevuta, BigDecimal euro) {
    }

    /**
     * @param costo     quello scritto sul movimento. Il motore lo arrotonda al centesimo a ogni passaggio, quindi la somma delle origini può scostarsi di qualche centesimo
     * @param origini   dalla parte più grande
     * @param passaggi  dal più recente
     */
    record Risultato(BigDecimal costo, List<Origine> origini, List<Passaggio> passaggi) {
        BigDecimal Totale(Tipo t) {
            return origini.stream().filter(o -> o.tipo == t).map(Origine::euro).reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        BigDecimal Totale() {
            return origini.stream().map(Origine::euro).reduce(BigDecimal.ZERO, BigDecimal::add);
        }
    }

    /**
     * @return vero se il movimento ha usato dei lotti, e il loro costo è quello di una cripto e non di un derivato. Di un trasferimento fra gruppi di wallet li ha il
     * deposito: sul prelievo il motore fa solo una simulazione
     */
    static boolean Serve(String[] v) {
        return v != null && v.length > 33 && !v[18].contains("PTW") && Principale_TransazioniVista.Famiglia.Di(v) != Principale_TransazioniVista.Famiglia.DERIVATI && !OrigineCommissioni.Lifo(v[0]).Get_CryptoStackUscito().isEmpty();
    }

    static Risultato Di(String[] v) {
        List<Origine> origini = new ArrayList<>();
        List<Passaggio> passaggi = new ArrayList<>();
        //l'ordine è quello del motore: un lotto nasce sempre prima di chi lo usa, quindi prendendo sempre l'ultimo ogni lotto ha già tutta la sua parte
        TreeMap<String, BigDecimal> usati = new TreeMap<>(ScambiMultipli.ORDINE);
        Risali(v, BigDecimal.ONE, usati, origini);
        while (!usati.isEmpty()) {
            Map.Entry<String, BigDecimal> e = usati.pollLastEntry();
            String[] m = Principale.MappaCryptoWallet.get(e.getKey());
            if (m == null) continue;
            BigDecimal parte = e.getValue();
            if (Passa(m)) {
                passaggi.add(new Passaggio(m, Quantita(m[10], parte), Quantita(m[13], parte), CostoUscito(m[0]).multiply(parte, MC)));
                Risali(m, parte, usati, origini);
            } else {
                BigDecimal iniziale = CostoNato(m);
                origini.add(new Origine(m, TipoDi(m), m[11], Quantita(m[13], parte), iniziale, iniziale.multiply(parte, MC)));
            }
        }
        //a parità di costo prima la più recente
        origini.sort(Comparator.comparing(Origine::euro).reversed().thenComparing(o -> o.movimento[0], ScambiMultipli.ORDINE.reversed()));
        //il deposito di un trasferimento ha solo il costo che entra
        return new Risultato(Principale_OpzioniVista.Numero(v[16].isBlank() ? v[17] : v[16]).abs(), origini, passaggi);
    }

    private static void Risali(String[] v, BigDecimal parte, TreeMap<String, BigDecimal> usati, List<Origine> origini) {
        for (String[] l : OrigineCommissioni.Lifo(v[0]).Get_CryptoStackUscito()) {
            if (l[3].equals(v[0])) continue;
            if (l[3].isBlank()) origini.add(new Origine(v, Tipo.MANCA, l[0], Quantita(l[1], parte), BigDecimal.ZERO, BigDecimal.ZERO));
            else OrigineCommissioni.Usa(usati, l[3], parte.multiply(OrigineCommissioni.ParteDelLotto(l), MC));
        }
    }

    /** @return vero se la moneta entrata ha preso il costo di quella uscita: non ha realizzato, quindi il costo viene da prima */
    private static boolean Passa(String[] v) {
        Calcoli_PlusvalenzeNew.LifoXID l = OrigineCommissioni.Lifo(v[0]);
        return !"S".equals(v[33]) && !l.Get_CryptoStackUscito().isEmpty() && !l.Get_CryptoStackEntrato().isEmpty();
    }

    private static Tipo TipoDi(String[] v) {
        if (!v[8].isBlank()) return "FIAT".equalsIgnoreCase(v[9]) ? Tipo.ACQUISTO : Tipo.SCAMBIO;
        return Principale_TransazioniVista.Categoria(v).equals("RW") || v[18] != null && v[18].split("-")[0].trim().equals("DAI") ? Tipo.PREMIO : Tipo.DEPOSITO;
    }

    /**
     * Il costo nato con questo movimento. Le righe di uno scambio con più monete a costo unico che ricevono la stessa moneta se lo dividono, comprese quelle che non hanno
     * realizzato: sul lotto c'è quello già diviso, e quello nato con la riga è il suo valore.
     */
    private static BigDecimal CostoNato(String[] v) {
        if (ScambiMultipli.StessaEntrata(v).size() > 1) return Principale_OpzioniVista.Numero(v[15]).abs();
        String[] l = OrigineCommissioni.Lifo(v[0]).Get_CryptoStackEntrato().peek();
        return l == null ? BigDecimal.ZERO : Principale_OpzioniVista.Numero(l[2]).abs();
    }

    private static BigDecimal CostoUscito(String id) {
        return OrigineCommissioni.Lifo(id).Get_CryptoStackUscito().stream().map(l -> Principale_OpzioniVista.Numero(l[2]).abs()).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static BigDecimal Quantita(String q, BigDecimal parte) {
        return Principale_OpzioniVista.Numero(q).abs().multiply(parte, MC);
    }

    // ------------------------------------------------------------------------------------------------ l'elenco

    /** Fino a tante origini si elencano una per una, anche le piccole. */
    static final int UNA_PER_UNA = 12;
    /** Oltre, quelle sotto questa parte del costo si riuniscono, e l'elenco resta di poche decine di righe anche con migliaia di origini. */
    private static final BigDecimal SOGLIA = new BigDecimal("0.01");

    /**
     * Una riga dell'elenco: un'origine, o quelle piccole dello stesso tipo e anno.
     *
     * @param data      un anno, quando sono riunite
     * @param quantita  vuota se le monete riunite sono diverse
     * @param una       {@code null} se sono riunite
     */
    record Voce(String data, String testo, String wallet, String quantita, BigDecimal iniziale, BigDecimal euro, Origine una) {
    }

    static boolean Riunite(Risultato r) {
        return r.origini.size() > UNA_PER_UNA && Elenco(r, false).size() < r.origini.size();
    }

    /** Dalla parte più grande. @param tutte vero per averle una per una anche quando sono tante */
    static List<Voce> Elenco(Risultato r, boolean tutte) {
        List<Voce> l = new ArrayList<>();
        Map<String, List<Origine>> piccole = new LinkedHashMap<>();
        BigDecimal soglia = r.Totale().multiply(SOGLIA, MC);
        for (Origine o : r.origini) {
            if (tutte || r.origini.size() <= UNA_PER_UNA || o.euro.signum() > 0 && o.euro.compareTo(soglia) >= 0) l.add(Una(o));
            else piccole.computeIfAbsent(o.tipo + Anno(o), k -> new ArrayList<>()).add(o);
        }
        for (List<Origine> g : piccole.values()) l.add(g.size() == 1 ? Una(g.get(0)) : Insieme(g));
        l.sort(Comparator.comparing(Voce::euro).reversed());
        return l;
    }

    private static Voce Una(Origine o) {
        String[] v = o.movimento;
        return new Voce(v[1], o.tipo == Tipo.MANCA ? "Manca l'acquisto di " + Principale_TransazioniVista.Moneta(o.moneta) : OrigineCommissioni.Operazione(v), Principale_DettaglioVista.NomeWallet(v[3]),
                Qta(o.quantita, o.moneta), o.iniziale, o.euro, o);
    }

    private static Voce Insieme(List<Origine> g) {
        List<String> wallet = g.stream().map(o -> Principale_DettaglioVista.NomeWallet(o.movimento[3])).distinct().toList(), monete = g.stream().map(Origine::moneta).distinct().toList();
        return new Voce(Anno(g.get(0)), g.get(0).tipo.nome + ", " + Principale_TransazioniVista.Numero(g.size()) + " movimenti", wallet.size() == 1 ? wallet.get(0) : wallet.size() + " wallet",
                monete.size() == 1 ? Qta(g.stream().map(Origine::quantita).reduce(BigDecimal.ZERO, BigDecimal::add), monete.get(0)) : monete.size() + " monete",
                g.stream().map(Origine::iniziale).reduce(BigDecimal.ZERO, BigDecimal::add), g.stream().map(Origine::euro).reduce(BigDecimal.ZERO, BigDecimal::add), null);
    }

    private static String Anno(Origine o) {
        return o.movimento[1].substring(0, 4);
    }

    /** Vuota se è zero: il movimento non ha quella moneta. */
    static String Qta(BigDecimal q, String moneta) {
        return q.signum() == 0 ? "" : Principale_PrestitiVista.QtaBreve(q, Principale_TransazioniVista.Moneta(moneta));
    }

    /** Il nome dell'elenco dei passaggi: con il calcolo per gruppo di wallet ci sono anche i trasferimenti. */
    static String NomePassaggi(Risultato r) {
        return r.passaggi.stream().allMatch(p -> !p.movimento[8].isBlank() && !p.movimento[11].isBlank()) ? "Scambi attraversati" : "Passaggi";
    }
}
