package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Da dove vengono le commissioni dedotte in una vendita e dove va a finire ogni commissione (28/12/2026). <b>Informativo e di sola lettura</b>: usa i lotti che il
 * motore registra a ogni passata ({@code LifoXID}) e le quote di {@link DeduzioneCommissioni}, non ricalcola niente e non cambia nessun numero.
 *
 * <p>Una vendita può pescare da centinaia di operazioni attraverso decine di scambi, quindi non si disegna mai un albero e non si va per ricorsione:</p>
 * <ul>
 * <li>{@link #Di}: dalle vendite indietro. Ogni lotto entra una volta sola, con la parte che ne è stata usata, dal più recente al più vecchio;</li>
 * <li>{@link #DoveVa}: da una commissione in avanti, un movimento alla volta.</li>
 * </ul>
 *
 * <p>La commissione di un trasferimento nello stesso gruppo sta su un tratto di un lotto entrato prima ({@code Calcoli_PlusvalenzeNew.CommissioniLegate}): ne porta via una
 * parte solo chi pesca da quel tratto, quindi serve sapere da che punto del lotto ha pescato ogni uscita ({@link Uscite}). Lo stesso quando si deduce il costo: la commissione
 * arriva dopo la sua operazione, e si lega a quello che resta del lotto in quel momento.</p>
 *
 * <p>Le righe di uno scambio con più monete a costo unico ({@link ScambiMultipli}) si seguono insieme: chi cede la stessa moneta pesca dallo stesso tratto dei lotti, ognuno
 * per la sua parte, e chi riceve la stessa moneta mette in comune quello che porta. Per questo si va nell'ordine del motore, mai in quello degli ID.</p>
 *
 * <p>Quando si deduce il costo, quello che portava la moneta usata per pagare una commissione fa parte del suo costo. Non si ripete nell'elenco di una vendita, e seguendo la
 * prima commissione si arriva alla seconda ({@link Esito#PASSATA}).</p>
 */
final class OrigineCommissioni {

    private OrigineCommissioni() {
    }

    private static final MathContext MC = MathContext.DECIMAL64;

    /**
     * Una commissione in un elenco di deduzioni.
     *
     * @param operazioni gli ID delle operazioni per cui è stata pagata
     * @param tolta la parte tolta dalle vendite guardate
     */
    record Voce(String[] commissione, Set<String> operazioni, BigDecimal pagata, BigDecimal tolta) {
    }

    enum Esito {
        DEDOTTA("Dedotta", SezioniUI.Colore.VERDE), ANCORA("Con la moneta", SezioniUI.Colore.BLU), PERSA("Non si deduce più", SezioniUI.Colore.GRIGIO),
        PASSATA("In un'altra commissione", SezioniUI.Colore.BLU);

        final String nome;
        final SezioniUI.Colore colore;

        Esito(String nome, SezioniUI.Colore colore) {
            this.nome = nome;
            this.colore = colore;
        }
    }

    /** @param movimento la vendita, l'uscita o l'arrivo del lotto che la porta ancora, @param quantita quanta moneta resta del lotto, {@code null} per le uscite */
    record Tappa(String[] movimento, Esito esito, BigDecimal euro, BigDecimal quantita) {
    }

    /** Dove è finita una commissione: le tappe sommano sempre a {@code pagata}. */
    record Percorso(String[] commissione, Set<String> operazioni, BigDecimal pagata, List<Tappa> tappe) {
        BigDecimal Totale(Esito e) {
            return tappe.stream().filter(t -> t.esito == e).map(Tappa::euro).reduce(BigDecimal.ZERO, BigDecimal::add);
        }
    }

    /** Una parte di commissione su un tratto di un lotto, misurato dalla cima del lotto com'era entrato. */
    private record Tratto(DeduzioneCommissioni.Parte parte, BigDecimal da, BigDecimal a, BigDecimal euro) {
        /** @return gli euro del pezzo che sta fra {@code dal} e {@code al} */
        BigDecimal Fra(BigDecimal dal, BigDecimal al) {
            BigDecimal q = Quantita(dal, al);
            return q.signum() <= 0 ? BigDecimal.ZERO : euro.multiply(q, MC).divide(a.subtract(da), MC);
        }

        BigDecimal Quantita(BigDecimal dal, BigDecimal al) {
            return a.min(al).subtract(da.max(dal));
        }
    }

    /** I tratti su cui sono legate queste parti di commissione, per lotto. */
    private static Map<String, List<Tratto>> Tratti(Collection<DeduzioneCommissioni.Parte> parti) {
        Map<String, List<Tratto>> m = new HashMap<>();
        for (DeduzioneCommissioni.Parte p : parti)
            for (Calcoli_PlusvalenzeNew.Legata l : Calcoli_PlusvalenzeNew.CommissioniLegate(p))
                if (!l.lotto().isEmpty()) m.computeIfAbsent(l.lotto(), k -> new ArrayList<>()).add(new Tratto(p, l.da(), l.a(), Euro(p).multiply(l.parte(), MC)));
        return m;
    }

    private static BigDecimal Euro(DeduzioneCommissioni.Parte p) {
        return DeduzioneCommissioni.Euro(p);
    }

    /** @return vero se questa parte sta su tratti di lotti, e non su tutto il lotto entrato con la sua operazione */
    private static boolean SuTratti(DeduzioneCommissioni.Parte p) {
        return !Calcoli_PlusvalenzeNew.CommissioniLegate(p).isEmpty();
    }

    /** Il tratto di un lotto da cui pesca un'uscita, e quanta parte ne prende: meno di tutto solo per le righe di uno scambio con più monete. */
    private record Pezzo(BigDecimal da, BigDecimal a, BigDecimal parte) {
        BigDecimal Di(Tratto t) {
            BigDecimal euro = t.Fra(da, a);
            return parte.compareTo(BigDecimal.ONE) == 0 ? euro : euro.multiply(parte, MC);
        }
    }

    /** Da che punto del suo lotto ha pescato ogni uscita: il LiFo consuma un lotto dalla cima, quindi basta contare. Una passata sola su tutto l'archivio. */
    private static final class Uscite {
        private final Map<String, Pezzo[]> pezzi = new HashMap<>();
        private final Map<String, BigDecimal> usato = new HashMap<>();

        /** @param lotti quelli che interessano: degli altri non si tiene niente */
        Uscite(Set<String> lotti) {
            if (lotti.isEmpty()) return;
            for (String[] v : ScambiMultipli.NellOrdine(Principale.MappaCryptoWallet.values())) {
                if (pezzi.containsKey(v[0])) continue;
                List<String[]> insieme = ScambiMultipli.StessaUscita(v);
                Map<String, BigDecimal> tutto = new HashMap<>();
                for (String[] x : insieme) for (String[] l : Lifo(x[0]).Get_CryptoStackUscito()) if (lotti.contains(l[3])) tutto.merge(l[3], Principale_OpzioniVista.Numero(l[1]).abs(), BigDecimal::add);
                if (tutto.isEmpty()) continue;
                for (String[] x : insieme) {
                    Collection<String[]> escono = Lifo(x[0]).Get_CryptoStackUscito();
                    Pezzo[] p = new Pezzo[escono.size()];
                    int i = 0;
                    for (String[] l : escono) {
                        BigDecimal t = tutto.get(l[3]), da = Usato(l[3]);
                        if (t != null) p[i] = new Pezzo(da, da.add(t), insieme.size() == 1 || t.signum() == 0 ? BigDecimal.ONE : Principale_OpzioniVista.Numero(l[1]).abs().divide(t, MC));
                        i++;
                    }
                    pezzi.put(x[0], p);
                }
                tutto.forEach((lotto, q) -> usato.merge(lotto, q, BigDecimal::add));
            }
        }

        BigDecimal Usato(String lotto) {
            return usato.getOrDefault(lotto, BigDecimal.ZERO);
        }

        /** @return da dove pesca l'uscita numero {@code i} del movimento, {@code null} se quel lotto non interessa */
        Pezzo Di(String id, int i) {
            Pezzo[] x = pezzi.get(id);
            return x == null ? null : x[i];
        }
    }

    /**
     * Passa a un lotto usato per una parte ({@link OrigineCosto} risale i lotti allo stesso modo). Quello di uno scambio con più monete ha in comune con gli altri della stessa moneta quello che portano, quindi la parte si divide
     * fra tutti.
     */
    static void Usa(TreeMap<String, BigDecimal> usati, String lotto, BigDecimal parte) {
        Quote(lotto).forEach((id, quota) -> usati.merge(id, parte.multiply(quota, MC), BigDecimal::add));
    }

    /** Quanto conta un lotto in quello che portano insieme: uno per il lotto di un movimento come gli altri, altrimenti la sua parte della quantità per ogni riga dello scambio. */
    private static Map<String, BigDecimal> Quote(String lotto) {
        String[] v = Principale.MappaCryptoWallet.get(lotto);
        List<String[]> insieme = v == null ? List.of() : ScambiMultipli.StessaEntrata(v);
        if (insieme.size() < 2) return Map.of(lotto, BigDecimal.ONE);
        BigDecimal quota = ParteComune(lotto, insieme);
        Map<String, BigDecimal> m = new HashMap<>();
        for (String[] x : insieme) m.put(x[0], quota);
        return m;
    }

    /** Quanta della moneta entrata con questi lotti è in questo, fra zero e uno. */
    private static BigDecimal ParteComune(String lotto, List<String[]> insieme) {
        BigDecimal tutta = insieme.stream().map(x -> Entrata(x[0])).reduce(BigDecimal.ZERO, BigDecimal::add);
        return tutta.signum() == 0 ? BigDecimal.ZERO : Entrata(lotto).divide(tutta, MC);
    }

    // ------------------------------------------------------------------------------------------------ dalle vendite indietro

    /**
     * Le commissioni dedotte in queste vendite, dalla parte più grande. Ogni parte è esatta, mai più di quanto è stato pagato: il motore toglie da ogni vendita la
     * loro somma arrotondata al centesimo, quindi su tante vendite le due somme si scostano di qualche centesimo ({@link #Tolte}).
     */
    static List<Voce> Di(Collection<String[]> vendite) {
        Map<String, List<DeduzioneCommissioni.Parte>> parti = PerOperazione();
        //l'ordine è quello del motore: un lotto nasce sempre prima di chi lo usa, quindi prendendo sempre l'ultimo ogni lotto ha già tutta la sua parte
        TreeMap<String, BigDecimal> usati = new TreeMap<>(ScambiMultipli.ORDINE);
        Map<DeduzioneCommissioni.Parte, BigDecimal> tolte = new HashMap<>();
        Map<String, List<Tratto>> tratti = Tratti(DeduzioneCommissioni.Parti());
        Uscite uscite = new Uscite(tratti.keySet());
        for (String[] v : vendite) {
            if (DeduzioneCommissioni.Dedotte(v).signum() == 0) continue;
            for (DeduzioneCommissioni.Parte p : parti.getOrDefault(v[0], List.of())) if (!p.SegueIlLotto(v)) tolte.merge(p, Euro(p), BigDecimal::add);
            Risali(v[0], BigDecimal.ONE, usati, tratti, uscite, tolte);
        }
        while (!usati.isEmpty()) {
            Map.Entry<String, BigDecimal> e = usati.pollLastEntry();
            String[] v = Principale.MappaCryptoWallet.get(e.getKey());
            if (v == null) continue;
            for (DeduzioneCommissioni.Parte p : parti.getOrDefault(v[0], List.of()))
                if (p.SegueIlLotto(v) && !SuTratti(p)) tolte.merge(p, Euro(p).multiply(e.getValue(), MC), BigDecimal::add);
            //chi ha realizzato ha dedotto subito quello che i suoi lotti portavano, gli altri lo hanno passato avanti
            if (!"S".equals(v[33])) Risali(v[0], e.getValue(), usati, tratti, uscite, tolte);
        }
        Map<String, BigDecimal> perCommissione = new HashMap<>();
        tolte.forEach((p, euro) -> perCommissione.merge(p.commissione(), euro, BigDecimal::add));
        List<Voce> l = new ArrayList<>();
        Map<String, Set<String>> operazioni = Operazioni();
        perCommissione.forEach((id, euro) -> {
            String[] c = Principale.MappaCryptoWallet.get(id);
            if (c != null) l.add(new Voce(c, operazioni.get(id), DeduzioneCommissioni.Pagata(c), euro));
        });
        l.sort(Comparator.comparing(Voce::tolta).reversed().thenComparing(x -> x.commissione[0]));
        return l;
    }

    static List<Voce> DellAnno(String anno) {
        return DeduzioneCommissioni.Attiva() ? Di(MovimentiDell(anno)) : List.of();
    }

    private static List<String[]> MovimentiDell(String anno) {
        return Principale.MappaCryptoWallet.values().stream().filter(v -> v[1] != null && v[1].startsWith(anno)).toList();
    }

    /** Quanto il motore ha tolto dalle plusvalenze di un anno: è la cifra compresa nei costi del quadro T/RT. */
    static BigDecimal Tolte(String anno) {
        return MovimentiDell(anno).stream().map(DeduzioneCommissioni::Dedotte).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Passa ai lotti da cui ha pescato questo movimento. Quello che stava su un tratto è già attribuito: non dipende dal resto del lotto. */
    private static void Risali(String id, BigDecimal peso, TreeMap<String, BigDecimal> usati, Map<String, List<Tratto>> tratti, Uscite uscite, Map<DeduzioneCommissioni.Parte, BigDecimal> tolte) {
        int i = -1;
        for (String[] l : Lifo(id).Get_CryptoStackUscito()) {
            i++;
            if (l[3].isBlank() || l[3].equals(id)) continue;
            Usa(usati, l[3], peso.multiply(ParteDelLotto(l), MC));
            Pezzo pezzo = uscite.Di(id, i);
            if (pezzo == null) continue;
            for (Tratto t : tratti.get(l[3])) {
                BigDecimal euro = pezzo.Di(t);
                if (euro.signum() != 0) tolte.merge(t.parte, euro.multiply(peso, MC), BigDecimal::add);
            }
        }
    }

    /** Quanta parte del lotto com'era entrato c'è in questa uscita, fra zero e uno. */
    static BigDecimal ParteDelLotto(String[] uscita) {
        BigDecimal entrata = Entrata(uscita[3]);
        return entrata.signum() == 0 ? BigDecimal.ONE : Principale_OpzioniVista.Numero(uscita[1]).abs().divide(entrata, MC);
    }

    static BigDecimal Entrata(String id) {
        String[] l = Lifo(id).Get_CryptoStackEntrato().peek();
        return l == null ? BigDecimal.ZERO : Principale_OpzioniVista.Numero(l[1]).abs();
    }

    static Calcoli_PlusvalenzeNew.LifoXID Lifo(String id) {
        Calcoli_PlusvalenzeNew.LifoXID l = Calcoli_PlusvalenzeNew.getIDLiFo(id);
        return l == null ? new Calcoli_PlusvalenzeNew.LifoXID() : l;
    }

    private static Map<String, List<DeduzioneCommissioni.Parte>> PerOperazione() {
        Map<String, List<DeduzioneCommissioni.Parte>> m = new HashMap<>();
        for (DeduzioneCommissioni.Parte p : DeduzioneCommissioni.Parti()) m.computeIfAbsent(p.operazione(), k -> new ArrayList<>()).add(p);
        return m;
    }

    private static Map<String, Set<String>> Operazioni() {
        Map<String, Set<String>> m = new HashMap<>();
        for (DeduzioneCommissioni.Parte p : DeduzioneCommissioni.Parti()) m.computeIfAbsent(p.commissione(), k -> new LinkedHashSet<>()).add(p.operazione());
        return m;
    }

    // ------------------------------------------------------------------------------------------------ da una commissione in avanti

    /** @return dove è finita questa commissione, {@code null} se non entra nella deduzione ({@link #PercheNo}) */
    static Percorso DoveVa(String id) {
        String[] c = Principale.MappaCryptoWallet.get(id);
        Map<String, List<DeduzioneCommissioni.Parte>> sue = new HashMap<>();
        Set<String> operazioni = new LinkedHashSet<>();
        String prima = null;
        for (DeduzioneCommissioni.Parte p : DeduzioneCommissioni.Parti()) {
            if (!p.commissione().equals(id)) continue;
            sue.computeIfAbsent(p.operazione(), k -> new ArrayList<>()).add(p);
            operazioni.add(p.operazione());
            if (prima == null || ScambiMultipli.Ordine(p.operazione(), prima) < 0) prima = p.operazione();
        }
        if (c == null || prima == null) return null;
        List<DeduzioneCommissioni.Parte> fuori = DeduzioneCommissioni.PartiFuori(id);
        for (DeduzioneCommissioni.Parte p : fuori) operazioni.add(p.operazione());
        String scelta = DeduzioneCommissioni.Scelta();
        Map<String, List<Tratto>> tratti = Tratti(sue.values().stream().flatMap(List::stream).toList());
        Uscite uscite = new Uscite(tratti.keySet());
        List<Tappa> tappe = new ArrayList<>();
        Map<String, BigDecimal> porta = new TreeMap<>(String.CASE_INSENSITIVE_ORDER), restano = new HashMap<>(), comune = new HashMap<>();
        for (String[] v : ScambiMultipli.NellOrdine(Principale.MappaCryptoWallet.tailMap(ScambiMultipli.Primo(prima), true).values())) {
            BigDecimal arriva = BigDecimal.ZERO;
            int i = -1;
            for (String[] l : Lifo(v[0]).Get_CryptoStackUscito()) {
                i++;
                Pezzo pezzo = uscite.Di(v[0], i);
                if (pezzo != null) for (Tratto t : tratti.get(l[3])) arriva = arriva.add(pezzo.Di(t));
                BigDecimal ha = l[3].equals(v[0]) ? null : porta.get(l[3]);
                if (ha == null) continue;
                BigDecimal parte = ParteDelLotto(l);
                arriva = arriva.add(ha.multiply(parte, MC));
                restano.merge(l[3], parte, BigDecimal::subtract);
            }
            BigDecimal subito = BigDecimal.ZERO, conIlLotto = BigDecimal.ZERO;
            for (DeduzioneCommissioni.Parte p : sue.getOrDefault(v[0], List.of())) {
                if (SuTratti(p)) {
                    //il lotto della sua operazione è finito prima che passasse la commissione
                    if (Calcoli_PlusvalenzeNew.CommissioniLegate(p).get(0).lotto().isEmpty()) tappe.add(new Tappa(v, Esito.PERSA, Euro(p), null));
                } else if (p.SegueIlLotto(v)) conIlLotto = conIlLotto.add(Euro(p));
                else subito = subito.add(Euro(p));
            }
            if (arriva.signum() != 0) {
                if (DeduzioneCommissioni.PrendeIlCosto(v)) tappe.add(new Tappa(v, Esito.PASSATA, arriva, null));
                else if (!DeduzioneCommissioni.ValgonoQuelleDeiLotti(scelta, v[1])) tappe.add(new Tappa(v, Esito.PERSA, arriva, null));
                else if ("S".equals(v[33])) subito = subito.add(arriva);
                else conIlLotto = conIlLotto.add(arriva);
            }
            if (subito.signum() != 0) tappe.add(new Tappa(v, Esito.DEDOTTA, subito, null));
            List<String[]> insieme = ScambiMultipli.StessaEntrata(v);
            if (insieme.size() > 1) {
                //le righe che fanno entrare la stessa moneta mettono in comune quello che portano, e all'ultima si divide
                if (conIlLotto.signum() != 0) comune.merge(insieme.get(0)[0], conIlLotto, BigDecimal::add);
                BigDecimal tutto = insieme.get(insieme.size() - 1) == v ? comune.remove(insieme.get(0)[0]) : null;
                if (tutto != null) for (String[] x : insieme) {
                    porta.put(x[0], tutto.multiply(ParteComune(x[0], insieme), MC));
                    restano.put(x[0], BigDecimal.ONE);
                }
                continue;
            }
            if (conIlLotto.signum() == 0) continue;
            if (Lifo(v[0]).Get_CryptoStackEntrato().isEmpty()) tappe.add(new Tappa(v, Esito.PERSA, conIlLotto, null));
            else {
                porta.put(v[0], conIlLotto);
                restano.put(v[0], BigDecimal.ONE);
            }
        }
        //pagata insieme per operazioni diverse, e una di queste con questa scelta non conta
        for (DeduzioneCommissioni.Parte p : fuori) if (Euro(p).signum() != 0) tappe.add(new Tappa(Principale.MappaCryptoWallet.get(p.operazione()), Esito.PERSA, Euro(p), null));
        //quello che nessuno ha ancora usato: con «fino al 2022» una vendita di adesso non lo dedurrebbe
        Esito fine = DeduzioneCommissioni.ValgonoQuelleDeiLotti(scelta, "9999") ? Esito.ANCORA : Esito.PERSA;
        porta.forEach((lotto, ha) -> {
            BigDecimal resta = restano.get(lotto);
            //sotto un miliardesimo è lo scarto delle divisioni, non un resto
            if (resta.compareTo(new BigDecimal("1E-9")) > 0) tappe.add(new Tappa(Principale.MappaCryptoWallet.get(lotto), fine, ha.multiply(resta, MC), Entrata(lotto).multiply(resta, MC)));
        });
        tratti.forEach((lotto, l) -> {
            BigDecimal euro = BigDecimal.ZERO, quantita = BigDecimal.ZERO, da = uscite.Usato(lotto), a = Entrata(lotto);
            for (Tratto t : l) {
                BigDecimal q = t.Quantita(da, a);
                if (q.signum() <= 0) continue;
                euro = euro.add(t.Fra(da, a));
                quantita = quantita.add(q);
            }
            if (euro.signum() != 0) tappe.add(new Tappa(Principale.MappaCryptoWallet.get(lotto), fine, euro, quantita));
        });
        return new Percorso(c, operazioni, DeduzioneCommissioni.Pagata(c), tappe);
    }

    /** Perché una commissione non si deduce, una frase per riga. */
    static String PercheNo(String[] c) {
        if (!DeduzioneCommissioni.Attiva()) return "In Opzioni di calcolo la deduzione delle commissioni è su «Mai».";
        if (!DeduzioneCommissioni.Vale(DeduzioneCommissioni.Scelta(), c[1])) return "È stata pagata dopo il 2022, e si deducono solo quelle fino al 2022.";
        if (DeduzioneCommissioni.DeiDerivati(c)) return "È una commissione dei derivati, già contata nel loro reddito.";
        if (DeduzioneCommissioni.DiUnOperazioneEsclusa(c[0])) return "È stata pagata per un acquisto, una vendita o uno scambio che genera plusvalenza.\nHai scelto di dedurre solo quelle degli altri scambi.";
        if (DeduzioneCommissioni.Usata(c[0])) return "Il suo valore in euro è zero.";
        if (!DeduzioneCommissioni.ConTrasferimenti() && DeduzioneCommissioni.Calcola(Principale.MappaCryptoWallet.values(), DeduzioneCommissioni.Scelta(), true).usate().contains(c[0]))
            return "È la commissione di un trasferimento.\nIn Opzioni di calcolo si può scegliere di dedurre anche quelle.";
        if (CommissioniCollegate.Chiave(c).isEmpty()) return "Non è collegata a nessuna operazione.\nSi collega da Pulizie, o in Transazioni con il tasto destro.";
        return "È collegata a un movimento che non è un acquisto, una vendita, uno scambio o un trasferimento, per esempio a un prelievo.";
    }

    // ------------------------------------------------------------------------------------------------ testi

    /** {@code Scambio di USDT con BTC}, o {@code 3 operazioni}. */
    static String Operazione(Collection<String> ids) {
        String[] v = ids != null && ids.size() == 1 ? Principale.MappaCryptoWallet.get(ids.iterator().next()) : null;
        return v != null ? Operazione(v) : ids == null || ids.isEmpty() ? "" : ids.size() + " operazioni";
    }

    static String Operazione(String[] v) {
        boolean esce = !v[8].isBlank(), entra = !v[11].isBlank(), dallaValuta = "FIAT".equalsIgnoreCase(v[9]), inValuta = "FIAT".equalsIgnoreCase(v[12]);
        String e = Principale_TransazioniVista.Moneta(v[8]), i = Principale_TransazioniVista.Moneta(v[11]);
        if (DeduzioneCommissioni.Trasferimento(v)) return "Trasferimento di " + (esce ? e : i);
        if (esce && entra) return dallaValuta ? "Acquisto di " + i : inValuta ? "Vendita di " + e : "Scambio di " + e + " con " + i;
        return Principale_TransazioniVista.Tipo(v[5]) + (esce ? ", " + e : entra ? ", " + i : "");
    }

    /** Che cosa è successo in una tappa. */
    static String Testo(Tappa t) {
        String[] v = t.movimento;
        if (t.quantita == null) return Principale_TransazioniVista.Titolo(v);
        //la moneta è già detta: resta da dire da dove è arrivata
        String da = v[8].isBlank() ? "arrivati con " + Principale_TransazioniVista.Tipo(v[5]).toLowerCase() : "FIAT".equalsIgnoreCase(v[9]) ? "dall'acquisto" : "dallo scambio con " + Principale_TransazioniVista.Moneta(v[8]);
        return "Restano " + Principale_PrestitiVista.Qta(t.quantita.round(new MathContext(8, RoundingMode.HALF_UP)), Principale_TransazioniVista.Moneta(v[11])) + ", " + da;
    }

    static String Perche(Tappa t) {
        if (t.esito == Esito.PASSATA) return "Nel costo di questa";
        if (t.esito != Esito.PERSA) return "";
        if (t.quantita != null) return "Vendendo dal 2023 non si deduce";
        if (DeduzioneCommissioni.Esclusa(t.movimento)) return "FIAT".equalsIgnoreCase(t.movimento[9]) ? "È un acquisto" : "FIAT".equalsIgnoreCase(t.movimento[12]) ? "È una vendita" : "Scambio con plusvalenza";
        if (!DeduzioneCommissioni.ValgonoQuelleDeiLotti(DeduzioneCommissioni.Scelta(), t.movimento[1])) return "Esce dopo il 2022";
        if (DeduzioneCommissioni.Trasferimento(t.movimento) && !Calcoli_PlusvalenzeNew.MoneteGiaUscite(t.movimento[0])) return "Mancano gli acquisti";
        return !DeduzioneCommissioni.Trasferimento(t.movimento) && (t.movimento[11].isBlank() || "FIAT".equalsIgnoreCase(t.movimento[12])) ? "Esce senza plusvalenza" : "La moneta era già uscita";
    }

    // ------------------------------------------------------------------------------------------------ foglio dell'Excel T/RT

    static String[] Colonne() {
        return new String[] {"Data e Ora", "Pagata per", "Wallet", "Moneta", "Quantità", DeduzioneCommissioni.AlCosto() ? "Costo in euro" : "Pagata in euro", "Dedotta nell'anno", "ID"};
    }

    static Object[] RigaExcel(Voce x) {
        String[] c = x.commissione;
        return new Object[] {c[1], Operazione(x.operazioni), c[3], Principale_TransazioniVista.Moneta(c[8]), Principale_OpzioniVista.Numero(c[10]).abs(),
            //il costo può avere tutti i decimali di una divisione
            x.pagata.scale() > 6 ? x.pagata.setScale(6, RoundingMode.HALF_UP).stripTrailingZeros() : x.pagata, x.tolta.setScale(6, RoundingMode.HALF_UP).stripTrailingZeros(), c[0]};
    }

    /** L'ultima riga del foglio: senza, la colonna non darebbe la cifra del quadro. */
    static Object[] RigaArrotondamento(Collection<Voce> voci, BigDecimal tolte) {
        BigDecimal esatte = voci.stream().map(Voce::tolta).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new Object[] {"", "Arrotondamento al centesimo di ogni plusvalenza", "", "", "", "", tolte.subtract(esatte).setScale(6, RoundingMode.HALF_UP).stripTrailingZeros(), ""};
    }

    static BigDecimal Totale(Collection<Voce> voci) {
        return voci.stream().map(Voce::tolta).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
    }
}
