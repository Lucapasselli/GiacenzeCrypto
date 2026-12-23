package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * Quello che la scheda <i>Riporti</i> mostra ({@link GUI_Riporti_Pannello}, 22/12/2026): le sezioni degli anni con il conto in colonna, le
 * minusvalenze con quanto ne è stato usato, gli stati e le righe di riassunto. <b>Nessuna regola fiscale</b>: proposte, righi e residui
 * sono quelli di {@link Principale_Riporti} e {@link Principale_RedditiFinanziari}, qui si raccolgono e si dicono in parole semplici.
 *
 * <p>Nello stile delle estrazioni recenti: metodi {@code static}, nessun campo Swing, nessun riferimento a {@link Principale}.
 */
public final class Principale_RiportiVista {

    private Principale_RiportiVista() {
    }

    /** I risultati scritti a mano per provare, al posto di quelli archiviati. {@code null} dove non c'è un risultato. */
    public record Prova(BigDecimal cripto, BigDecimal derivati) {
    }

    /** Come sta un anno. */
    public enum Stato {
        MANCA_DICHIARAZIONE("Manca la dichiarazione"),
        PERDITA_DA_AGGIUNGERE("Perdita da aggiungere"),
        USO_DA_REGISTRARE("Uso da registrare"),
        USO_DA_RIVEDERE("Uso da rivedere"),
        A_POSTO("A posto");

        public final String testo;

        Stato(String testo) {
            this.testo = testo;
        }
    }

    /**
     * La sezione di un anno.
     *
     * @param criptoArchiviato   il risultato delle cripto del T/RT archiviato, {@code null} se manca
     * @param derivatiArchiviati il risultato dei derivati del T/RT archiviato, {@code null} se manca
     * @param cripto             il risultato delle cripto che la sezione usa, archiviato o scritto a mano
     * @param derivati           il risultato dei derivati che la sezione usa, archiviato o scritto a mano
     * @param netto              il risultato che agisce nel gruppo cripto, {@code null} fino al 2022
     * @param nettoFin           il risultato del gruppo dei redditi finanziari, che fino al 2022 comprende le cripto
     * @param prova              {@code true} se un risultato è scritto a mano
     * @param registrati         gli utilizzi registrati per l'anno
     * @param daRegistrare       {@code true} se l'uso proposto non è registrato, o ne è registrato uno diverso
     * @param attesa             un anno prima con l'uso ancora da registrare, {@code null} se non c'è
     * @param perditaPrima       un anno prima con una perdita che questo anno potrebbe usare e che il registro non ha ancora, {@code null} se non c'è
     */
    public record Anno(int anno, BigDecimal criptoArchiviato, BigDecimal derivatiArchiviati, BigDecimal cripto, BigDecimal derivati, BigDecimal netto,
            BigDecimal nettoFin, boolean prova, Principale_Riporti.Proposta propostaCripto, Principale_Riporti.Proposta propostaFin,
            Principale_Riporti.Righi righi, Principale_RedditiFinanziari.Catena catena, List<Principale_Riporti.Utilizzo> registrati, Stato stato,
            boolean daRegistrare, Integer attesa, Integer perditaPrima) {

        /** @return lo stato per la pillola: un anno a posto che aspetta la perdita di un anno prima lo dice */
        public String TestoStato() {
            return AspettaPerdita() ? "In attesa del " + perditaPrima : stato.testo;
        }

        /** @return {@code true} se l'anno non ha niente da registrare, ma solo perché la perdita di un anno prima non è ancora nel registro */
        public boolean AspettaPerdita() {
            return stato == Stato.A_POSTO && perditaPrima != null;
        }

        /** @return gli utilizzi che le proposte dei due gruppi scriverebbero */
        public List<Principale_Riporti.Utilizzo> Proposti() {
            return Principale_Riporti.UtilizziDa(anno, propostaCripto, propostaFin);
        }

        /** @return gli utilizzi che contano nei righi dell'anno: quelli registrati se ci sono, altrimenti quelli proposti, per gruppo */
        public List<Principale_Riporti.Utilizzo> Uso(Principale_Riporti.Gruppo gruppo, List<Principale_Riporti.Minusvalenza> minus) {
            List<Principale_Riporti.Utilizzo> suoi = DelGruppo(registrati, gruppo, minus);
            return suoi.isEmpty() ? DelGruppo(Proposti(), gruppo, minus) : suoi;
        }

        /** @return l'imposta da versare dei due gruppi insieme, {@code null} se non si calcola nessuna delle due */
        public BigDecimal Imposta() {
            if (righi.rt90() == null && !catena.Calcolata()) return null;
            return (righi.rt90() == null ? BigDecimal.ZERO : righi.rt90()).add(catena.Calcolata() ? catena.rt74() : BigDecimal.ZERO);
        }
    }

    private static List<Principale_Riporti.Utilizzo> DelGruppo(List<Principale_Riporti.Utilizzo> usi, Principale_Riporti.Gruppo gruppo,
            List<Principale_Riporti.Minusvalenza> minus) {
        List<Principale_Riporti.Utilizzo> out = new ArrayList<>();
        for (Principale_Riporti.Utilizzo u : usi) {
            Principale_Riporti.Minusvalenza m = Di(u, minus);
            if (m != null && m.gruppo() == gruppo && u.importo().signum() > 0) out.add(u);
        }
        out.sort(Comparator.comparingInt(u -> Di(u, minus).origine()));
        return out;
    }

    /** @return la minusvalenza di un utilizzo, {@code null} se non è più nel registro */
    static Principale_Riporti.Minusvalenza Di(Principale_Riporti.Utilizzo u, List<Principale_Riporti.Minusvalenza> minus) {
        for (Principale_Riporti.Minusvalenza m : minus) if (m.id() == u.minusId()) return m;
        return null;
    }

    /**
     * Gli anni da mostrare, dal più recente: quelli con un T/RT archiviato, un uso registrato, un credito scritto o una prova, quelli
     * chiesti dall'utente e l'ultimo anno concluso, con quelli in mezzo.
     *
     * @param chiesti gli anni aperti a mano o da un'altra scheda, e quelli con una prova
     */
    public static List<Integer> Anni(Principale_MieDichiarazioni.Dati d, Collection<Integer> chiesti) {
        TreeSet<Integer> s = new TreeSet<>(chiesti);
        int ultimo = d.oggi().getYear() - 1;
        s.add(ultimo);
        for (int a = PrimoAnno(); a <= UltimoAnnoPossibile(d); a++) {
            int anno = a;
            if (Principale_Versamenti.Scegli(d.elenco(), Dichiarazioni.Famiglia.RT, anno) != null || d.utilizzi().stream().anyMatch(u -> u.anno() == anno)
                    || d.Valore(VersamentiF24.CHIAVE_RT45, anno) != null || d.Valore(VersamentiF24.CHIAVE_RT111_COL1, anno) != null) s.add(anno);
        }
        s.removeIf(a -> a < PrimoAnno() || a > UltimoAnnoPossibile(d));
        List<Integer> out = new ArrayList<>();
        for (int a = s.last(); a >= s.first(); a--) out.add(a);
        return out;
    }

    /** @return il primo anno in cui si può usare una minusvalenza che la scheda conosce */
    static int PrimoAnno() {
        return Principale_Riporti.ANNO_MINIMO + 1;
    }

    static int UltimoAnnoPossibile(Principale_MieDichiarazioni.Dati d) {
        return d.oggi().getYear() + 1;
    }

    /**
     * Legge le sezioni degli anni.
     *
     * @param prove i risultati scritti a mano, per anno
     * @return le sezioni nell'ordine di {@code anni}
     */
    public static List<Anno> Leggi(List<Integer> anni, Principale_MieDichiarazioni.Dati d, Map<Integer, Prova> prove) {
        List<Integer> crescenti = new ArrayList<>(anni);
        crescenti.sort(Comparator.naturalOrder());
        java.util.Map<Integer, Anno> letti = new java.util.HashMap<>();
        Integer attesa = null;
        for (int a : crescenti) {
            Anno x = Leggi(a, d, prove.get(a), attesa);
            letti.put(a, x);
            if (attesa == null && x.daRegistrare()) attesa = a;
        }
        return anni.stream().map(letti::get).toList();
    }

    static Anno Leggi(int anno, Principale_MieDichiarazioni.Dati d, Prova prova, Integer attesa) {
        BigDecimal criptoArchiviato = Principale_Riporti.NettoArchiviato(d.elenco(), anno);
        BigDecimal derivatiArchiviati = Principale_Riporti.DerivatiArchiviati(d.elenco(), anno);
        BigDecimal cripto = prova == null ? criptoArchiviato : prova.cripto();
        BigDecimal derivati = prova == null ? derivatiArchiviati : prova.derivati();
        //Il risultato cripto agisce nel gruppo cripto solo dal 2023: prima le cripto stavano nei redditi finanziari
        BigDecimal netto = Principale_Riporti.GruppoDelRisultatoCripto(anno) == Principale_Riporti.Gruppo.CRIPTO ? cripto : null;
        BigDecimal nettoFin = Principale_Riporti.NettoFinanziario(anno, cripto, derivati, null);
        Principale_Riporti.Proposta pc = Principale_Riporti.Proponi(Principale_Riporti.Gruppo.CRIPTO, anno, netto, d.minus(), d.utilizzi());
        Principale_Riporti.Proposta pf = Principale_Riporti.Proponi(Principale_Riporti.Gruppo.FINANZIARIO, anno, nettoFin, d.minus(), d.utilizzi());
        Principale_RedditiFinanziari.Catena catena = Principale_RedditiFinanziari.Calcola(anno, nettoFin,
                Principale_RedditiFinanziari.MinusUsate(anno, pf, d.minus(), d.utilizzi()),
                d.Valore(VersamentiF24.CHIAVE_RT111_COL1, anno), d.Valore(VersamentiF24.CHIAVE_RT111_COL2, anno));
        Principale_Riporti.Righi righi = Principale_Riporti.CalcolaRighiDelloAnno(anno, netto, criptoArchiviato,
                Principale_Riporti.CorrispettiviECostiArchiviati(d.elenco(), anno), d.minus(), d.utilizzi(), d.EccedenzaRt45(anno)).righi();
        List<Principale_Riporti.Utilizzo> registrati = d.utilizzi().stream().filter(u -> u.anno() == anno).toList();
        List<Principale_Riporti.Utilizzo> proposti = Principale_Riporti.UtilizziDa(anno, pc, pf);
        //senza un risultato la proposta è vuota: un uso già registrato resta e non si chiede di rivederlo
        boolean senzaRisultato = cripto == null && derivati == null;
        boolean daRegistrare = !senzaRisultato && !Uguali(registrati, proposti);
        Stato stato;
        if (senzaRisultato) stato = Stato.MANCA_DICHIARAZIONE;
        else if (Principale_Riporti.DaDichiarazioni(d.elenco(), d.minus()).stream().anyMatch(m -> m.origine() == anno && m.riportabile().signum() > 0)) {
            stato = Stato.PERDITA_DA_AGGIUNGERE;
        } else if (!daRegistrare) stato = Stato.A_POSTO;
        else stato = registrati.isEmpty() ? Stato.USO_DA_REGISTRARE : Stato.USO_DA_RIVEDERE;
        return new Anno(anno, criptoArchiviato, derivatiArchiviati, cripto, derivati, netto, nettoFin, prova != null, pc, pf, righi, catena, registrati, stato,
                daRegistrare, attesa, PerditaPrima(anno, pc, pf, d));
    }

    /** @return il primo anno la cui perdita, archiviata ma non ancora nel registro, si potrebbe usare contro quello che resta di questo */
    private static Integer PerditaPrima(int anno, Principale_Riporti.Proposta cripto, Principale_Riporti.Proposta fin, Principale_MieDichiarazioni.Dati d) {
        return Principale_Riporti.DaDichiarazioni(d.elenco(), d.minus()).stream()
                .filter(m -> m.riportabile().signum() > 0 && m.origine() < anno && anno <= Principale_Riporti.UltimoAnno(m.origine()))
                .filter(m -> (m.gruppo() == Principale_Riporti.Gruppo.CRIPTO ? cripto : fin).restante().signum() > 0)
                .map(Principale_Riporti.Minusvalenza::origine).min(Comparator.naturalOrder()).orElse(null);
    }

    /** @return {@code true} se le due liste usano le stesse minusvalenze per gli stessi importi, al centesimo come nel registro */
    private static boolean Uguali(List<Principale_Riporti.Utilizzo> a, List<Principale_Riporti.Utilizzo> b) {
        return PerMinus(a).equals(PerMinus(b));
    }

    private static Map<Integer, BigDecimal> PerMinus(List<Principale_Riporti.Utilizzo> usi) {
        Map<Integer, BigDecimal> out = new java.util.HashMap<>();
        for (Principale_Riporti.Utilizzo u : usi) out.merge(u.minusId(), u.importo(), BigDecimal::add);
        out.replaceAll((k, v) -> v.setScale(2, RoundingMode.HALF_UP));
        out.values().removeIf(v -> v.signum() == 0);
        return out;
    }

    /** La riga di riassunto di un anno, in parole semplici. */
    public static String Riassunto(Anno a, List<Principale_Riporti.Minusvalenza> minus) {
        if (a.cripto() == null && a.derivati() == null) {
            return "Per questo anno non c'è un T/RT: si prepara dalla scheda Le mie dichiarazioni, oppure il risultato si può scrivere a mano.";
        }
        StringBuilder sb = new StringBuilder(a.prova() ? "Prova con un risultato scritto a mano. " : "");
        boolean perdita = false;
        BigDecimal uso = Totale(a.Uso(Principale_Riporti.Gruppo.CRIPTO, minus)).add(Totale(a.Uso(Principale_Riporti.Gruppo.FINANZIARIO, minus)));
        if (a.netto() != null && a.netto().signum() < 0) {
            perdita = true;
            sb.append(FrasePerdita(Principale_Riporti.Gruppo.CRIPTO, a.anno(), a.netto())).append(' ');
        }
        if (a.nettoFin() != null && a.nettoFin().signum() < 0) {
            perdita = true;
            sb.append(FrasePerdita(Principale_Riporti.Gruppo.FINANZIARIO, a.anno(), a.nettoFin())).append(' ');
        }
        if (uso.signum() > 0) {
            BigDecimal meno = Risparmio(a);
            sb.append(meno.signum() > 0 ? "Le minusvalenze degli anni prima abbassano l'imposta di " + Principale_MieDichiarazioni.Due(meno) + " €."
                    : "Si usano " + Principale_MieDichiarazioni.Due(uso) + " € di minusvalenze degli anni prima.");
        } else if (!perdita) {
            sb.append("Nessuna minusvalenza degli anni prima da usare.");
        }
        if (a.attesa() != null && a.daRegistrare()) sb.append(" Prima va registrato l'uso del ").append(a.attesa()).append('.');
        if (a.perditaPrima() != null) sb.append(" La perdita del ").append(a.perditaPrima()).append(" è ancora da aggiungere fra le minusvalenze.");
        return sb.toString().trim();
    }

    private static String FrasePerdita(Principale_Riporti.Gruppo gruppo, int anno, BigDecimal netto) {
        BigDecimal riportabile = Principale_Riporti.Riportabile(gruppo, anno, netto);
        String chi = gruppo == Principale_Riporti.Gruppo.CRIPTO ? "Cripto in perdita: " : "Redditi finanziari in perdita: ";
        if (riportabile.signum() == 0) return chi + "sotto i 2.000 € non si riporta niente.";
        return chi + Principale_MieDichiarazioni.Due(riportabile) + " € si riportano fino al " + Principale_Riporti.UltimoAnno(anno)
                + (gruppo == Principale_Riporti.Gruppo.CRIPTO && Principale_Riporti.AnnoConSoglia(anno) ? ", cioè la parte oltre i 2.000 €." : ".");
    }

    /** @return di quanto le minusvalenze degli anni prima abbassano l'imposta dei due gruppi, prima dei crediti; zero dove non si calcola */
    static BigDecimal Risparmio(Anno a) {
        BigDecimal s = BigDecimal.ZERO;
        if (a.righi().rt89() != null) {
            s = s.add(a.righi().rt57().multiply(Principale_Riporti.ALIQUOTA).setScale(0, RoundingMode.HALF_UP).subtract(a.righi().rt89()));
        }
        if (a.catena().Calcolata()) {
            s = s.add(a.catena().rt52().multiply(Principale_RedditiFinanziari.ALIQUOTA).setScale(0, RoundingMode.HALF_UP).subtract(a.catena().rt73()));
        }
        return s;
    }

    static BigDecimal Totale(List<Principale_Riporti.Utilizzo> usi) {
        return Principale_RiportiGuida.Totale(usi);
    }

    // ------------------------------------------------------------------------------------------------ minusvalenze
    /** Come sta una minusvalenza, per la pillola della sua riga. */
    public enum StatoMinus {
        NON_INDICATA, NIENTE, SCADUTA, SI_USA, ULTIMO_ANNO, USATA, DISPONIBILE
    }

    /**
     * La riga di una minusvalenza.
     *
     * @param usato    quanto se n'è usato negli anni registrati
     * @param proposto quanto se ne propone di usare nell'anno da registrare
     * @param resta    quanto resta dopo tutti e due
     * @param annoUso  l'anno di {@code proposto}, {@code null} se non c'è un uso da registrare
     */
    public record RigaMinus(Principale_Riporti.Minusvalenza minus, BigDecimal usato, BigDecimal proposto, BigDecimal resta, Integer annoUso, StatoMinus stato, String testo) {

        /** @return {@code true} se quello che resta si può ancora usare */
        public boolean Utilizzabile() {
            return stato != StatoMinus.NON_INDICATA && stato != StatoMinus.NIENTE && stato != StatoMinus.SCADUTA;
        }
    }

    /**
     * Le righe delle minusvalenze, dalla più recente. L'uso proposto è quello del primo anno che lo ha ancora da registrare: gli anni dopo
     * partono da lì, e sommarli conterebbe due volte la stessa minusvalenza.
     *
     * @param anni le sezioni degli anni mostrati
     */
    public static List<RigaMinus> Minusvalenze(Principale_MieDichiarazioni.Dati d, List<Anno> anni) {
        Anno daRegistrare = anni.stream().filter(Anno::daRegistrare).min(Comparator.comparingInt(Anno::anno)).orElse(null);
        int ultimoConcluso = d.oggi().getYear() - 1;
        List<RigaMinus> out = new ArrayList<>();
        for (Principale_Riporti.Minusvalenza m : d.minus()) {
            Integer annoUso = daRegistrare == null ? null : daRegistrare.anno();
            //un uso già registrato e da rivedere si conta con la proposta, che lo sostituirebbe
            BigDecimal usato = Principale_Riporti.Utilizzato(m, d.utilizzi(), annoUso == null ? -1 : annoUso);
            BigDecimal proposto = annoUso == null ? BigDecimal.ZERO : daRegistrare.Proposti().stream().filter(u -> u.minusId() == m.id())
                    .map(Principale_Riporti.Utilizzo::importo).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal resta = m.riportabile().subtract(usato).subtract(proposto).max(BigDecimal.ZERO);
            int fino = Principale_Riporti.UltimoAnno(m.origine());
            StatoMinus stato;
            String testo;
            if (!m.indicata()) {
                stato = StatoMinus.NON_INDICATA;
                testo = "Non indicata";
            } else if (m.riportabile().signum() <= 0) {
                stato = StatoMinus.NIENTE;
                testo = "Niente da riportare";
            } else if (resta.signum() == 0) {
                stato = proposto.signum() > 0 ? StatoMinus.SI_USA : StatoMinus.USATA;
                testo = proposto.signum() > 0 ? "Si usa nel " + annoUso : "Usata tutta";
            } else if (fino < ultimoConcluso) {
                stato = StatoMinus.SCADUTA;
                testo = "Scaduta nel " + fino;
            } else if (fino <= d.oggi().getYear()) {
                stato = StatoMinus.ULTIMO_ANNO;
                testo = "Ultimo anno: " + fino;
            } else if (proposto.signum() > 0) {
                stato = StatoMinus.SI_USA;
                testo = "Si usa nel " + annoUso;
            } else {
                stato = StatoMinus.DISPONIBILE;
                testo = "Da usare";
            }
            out.add(new RigaMinus(m, usato, proposto, resta, annoUso, stato, testo));
        }
        out.sort(Comparator.comparingInt((RigaMinus r) -> r.minus().origine()).reversed().thenComparing(r -> r.minus().gruppo()));
        return out;
    }

    /** @return quanto resta da usare in un gruppo, senza le minusvalenze scadute o non indicate */
    public static BigDecimal Resta(List<RigaMinus> righe, Principale_Riporti.Gruppo gruppo) {
        return righe.stream().filter(r -> r.minus().gruppo() == gruppo && r.Utilizzabile()).map(RigaMinus::resta).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** La riga di riassunto delle minusvalenze. */
    public static String Riassunto(List<RigaMinus> righe) {
        if (righe.isEmpty()) return "Nessuna minusvalenza scritta.";
        StringBuilder sb = new StringBuilder(righe.size() == 1 ? "Una minusvalenza." : righe.size() + " minusvalenze.");
        for (RigaMinus r : righe) {
            if (r.stato() == StatoMinus.ULTIMO_ANNO) sb.append(" Quella del ").append(r.minus().origine()).append(" si può usare solo fino al ")
                    .append(Principale_Riporti.UltimoAnno(r.minus().origine())).append('.');
        }
        long non = righe.stream().filter(r -> r.stato() == StatoMinus.NON_INDICATA).count();
        if (non == 1) sb.append(" Una non è segnata come indicata nella dichiarazione e non si usa.");
        else if (non > 1) sb.append(' ').append(non).append(" non sono segnate come indicate nella dichiarazione e non si usano.");
        return sb.toString();
    }
}
