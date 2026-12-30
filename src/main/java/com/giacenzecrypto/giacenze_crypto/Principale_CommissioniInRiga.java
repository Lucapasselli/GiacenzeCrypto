package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Le commissioni nella riga del loro movimento, nella tabella di <i>Transazioni Crypto</i> (29/12/2026, richiesta dell'utente: più righe utili a video). È una
 * scelta di sola vista, spenta di norma ({@link #OPZIONE}): movimenti, calcoli e dichiarazioni non cambiano. Senza Swing.
 *
 * <p>Da non rompere:</p>
 * <ul>
 * <li><b>Di chi è una commissione</b> lo dicono le stesse regole di {@link DeduzioneCommissioni}: le operazioni del suo gruppo, se non ce ne sono le partenze di un
 * trasferimento, se no gli altri movimenti del gruppo. Su più righe si divide in base al valore, e le parti fanno sempre uno: i totali della tabella restano quelli
 * delle righe separate.</li>
 * <li><b>Una commissione da sistemare resta una riga</b> (senza prezzo, o senza il suo costo): dentro un altro movimento l'errore non si vedrebbe.</li>
 * <li>Se il suo movimento non si vede la commissione torna una riga: lo decide la tabella, che conosce i filtri ({@link Tabelle#PROP_RIGHE_NASCOSTE_DA}).</li>
 * <li>Le somme passano da {@link Quadro#Con}: chi somma i movimenti di una tabella con questa scelta accesa non somma le sole righe.</li>
 * </ul>
 */
final class Principale_CommissioniInRiga {

    /** In {@code personale.mv.db}, {@code SI} o {@code NO}. */
    static final String OPZIONE = "Transazioni_CommissioniInRiga";

    private Principale_CommissioniInRiga() {
    }

    static boolean Attiva() {
        return "SI".equalsIgnoreCase(DatabaseH2.Pers_Opzioni_Leggi(OPZIONE, "NO"));
    }

    static void Imposta(boolean si) {
        DatabaseH2.Pers_Opzioni_Scrivi(OPZIONE, si ? "SI" : "NO");
    }

    /** Una commissione e quanta ne tocca a una riga, fra zero (escluso) e uno. */
    record Parte(String[] commissione, BigDecimal quanta) {

        boolean Tutta() {
            return quanta.compareTo(BigDecimal.ONE) == 0;
        }

        /** Un campo numerico della commissione per la parte di questa riga, con il suo segno. Zero se non è un numero. */
        BigDecimal Di(int campo) {
            BigDecimal n = campo < commissione.length ? Principale_TransazioniVista.NumeroDi(commissione[campo]) : null;
            return n == null ? BigDecimal.ZERO : n.multiply(quanta).stripTrailingZeros();
        }

        BigDecimal Euro() {
            return Di(15).abs();
        }

        BigDecimal Quantita() {
            return Di(10).abs();
        }
    }

    /**
     * @param parti per ID di ogni movimento, le sue commissioni
     * @param movimenti per ID di ogni commissione, i movimenti che la portano
     */
    record Quadro(Map<String, List<Parte>> parti, Map<String, List<String>> movimenti) {

        static final Quadro VUOTO = new Quadro(Map.of(), Map.of());

        List<Parte> Di(String id) {
            return parti.getOrDefault(id, List.of());
        }

        /** I movimenti che portano questa commissione, vuoto se è una riga come le altre. */
        List<String> MovimentiDi(String commissione) {
            return movimenti.getOrDefault(commissione, List.of());
        }

        private BigDecimal Somma(String id, int campo) {
            BigDecimal t = BigDecimal.ZERO;
            for (Parte p : Di(id)) t = t.add(p.Di(campo));
            return t;
        }

        /** Il valore delle commissioni di una riga. */
        BigDecimal Euro(String id) {
            return Somma(id, 15).abs();
        }

        BigDecimal Plusvalenza(String id) {
            return Somma(id, 19);
        }

        /** Il reddito da derivati delle commissioni di una riga: quella di un derivato è un suo onere. */
        BigDecimal RedditoDerivati(String id) {
            return Somma(id, Derivati.CAMPO_RISULTATO);
        }

        /**
         * I movimenti di queste righe con dentro le loro commissioni, per fare le somme: una commissione che ha qui tutti i suoi movimenti c'è una volta com'è, di
         * una che ne ha solo qualcuno c'è una copia con la parte che gli tocca.
         */
        List<String[]> Con(Collection<String[]> righe) {
            List<String[]> l = new ArrayList<>(righe);
            if (parti.isEmpty()) return l;
            Map<String, String[]> fee = new LinkedHashMap<>();
            Map<String, BigDecimal> quanta = new HashMap<>();
            for (String[] v : righe) for (Parte p : Di(v[0])) {
                fee.put(p.commissione[0], p.commissione);
                quanta.merge(p.commissione[0], p.quanta, BigDecimal::add);
            }
            fee.forEach((id, v) -> {
                Parte p = new Parte(v, quanta.get(id));
                l.add(p.Tutta() ? v : Copia(p));
            });
            return l;
        }

        private static String[] Copia(Parte p) {
            String[] x = p.commissione.clone();
            for (int k : new int[] {10, 15, 16, 19, Derivati.CAMPO_RISULTATO})
                if (k < x.length && Principale_TransazioniVista.NumeroDi(x[k]) != null) x[k] = p.Di(k).toPlainString();
            return x;
        }

        /** Quante commissioni stanno dentro queste righe. */
        int Quante(Collection<String[]> righe) {
            Set<String> s = new HashSet<>();
            for (String[] v : righe) for (Parte p : Di(v[0])) s.add(p.commissione[0]);
            return s.size();
        }
    }

    /** @param movimenti tutto l'archivio, dopo il calcolo: che cosa manca a una commissione si legge dalla riga */
    static Quadro Calcola(Collection<String[]> movimenti) {
        Map<String, List<String[]>> commissioni = new LinkedHashMap<>(), gruppi = new HashMap<>();
        for (String[] v : movimenti) {
            if (v == null || v.length <= CommissioniCollegate.CAMPO) continue;
            String k = CommissioniCollegate.Chiave(v);
            if (!CommissioniCollegate.isCommissione(v)) {
                if (!k.isEmpty()) gruppi.computeIfAbsent(k, x -> new ArrayList<>()).add(v);
                continue;
            }
            if (k.isEmpty()) {
                List<String[]> suoi = DeduzioneCommissioni.RicavataDa(v);
                if (suoi.isEmpty()) continue;
                k = v[0];
                gruppi.put(k, suoi);
            }
            commissioni.computeIfAbsent(k, x -> new ArrayList<>()).add(v);
        }
        Map<String, List<Parte>> parti = new HashMap<>();
        Map<String, List<String>> portate = new HashMap<>();
        for (Map.Entry<String, List<String[]>> e : commissioni.entrySet()) {
            List<String[]> gruppo = gruppi.get(e.getKey());
            if (gruppo == null) continue;
            List<String[]> suoi = DiChi(gruppo);
            List<BigDecimal> quanto = Dividi(suoi);
            for (String[] c : e.getValue()) {
                if (!Principale_TransazioniVista.DaSistemare(c).isEmpty()) continue;
                List<String> id = new ArrayList<>();
                for (int i = 0; i < suoi.size(); i++) {
                    if (quanto.get(i).signum() == 0) continue;
                    id.add(suoi.get(i)[0]);
                    parti.computeIfAbsent(suoi.get(i)[0], x -> new ArrayList<>()).add(new Parte(c, quanto.get(i)));
                }
                portate.put(c[0], id);
            }
        }
        return new Quadro(parti, portate);
    }

    private static List<String[]> DiChi(List<String[]> gruppo) {
        List<String[]> operazioni = gruppo.stream().filter(DeduzioneCommissioni::Operazione).toList();
        if (!operazioni.isEmpty()) return operazioni;
        List<String[]> spostano = gruppo.stream().filter(DeduzioneCommissioni::Trasferimento).toList();
        return spostano.isEmpty() ? gruppo : DeduzioneCommissioni.Partenze(spostano);
    }

    /** Le parti di ogni movimento: l'ultimo che ne ha una prende quello che resta, così fanno uno anche con un terzo. */
    private static List<BigDecimal> Dividi(List<String[]> suoi) {
        BigDecimal totale = DeduzioneCommissioni.Valore(suoi), resto = BigDecimal.ONE;
        List<BigDecimal> l = new ArrayList<>();
        int ultimo = -1;
        for (String[] v : suoi) {
            BigDecimal q = DeduzioneCommissioni.Quanta(v, totale, suoi.size()).stripTrailingZeros();
            if (q.signum() != 0) ultimo = l.size();
            resto = resto.subtract(q);
            l.add(q);
        }
        if (ultimo >= 0 && resto.signum() != 0) l.set(ultimo, l.get(ultimo).add(resto));
        return l;
    }

    // ------------------------------------------------------------------------------------------------ la riga della tabella

    /**
     * Mette nella riga del modello quello che si legge a video: la colonna delle commissioni, e la plusvalenza e il reddito da derivati con dentro i loro. Così
     * ordinamento, somme, filtri ed esportazione vedono gli stessi numeri della tabella.
     *
     * @param z la riga del modello, già completa per il solo movimento
     */
    static void Completa(Object[] z, String[] v, Quadro q) {
        if (q.Di(v[0]).isEmpty()) return;
        z[LayoutColonneMovimenti.COLONNA_COMMISSIONI] = Numero(q.Euro(v[0])).toPlainString();
        BigDecimal plus = q.Plusvalenza(v[0]), derivati = q.RedditoDerivati(v[0]), suoi = Derivati.Risultato(v);
        if (plus.signum() == 0 && derivati.signum() == 0) return;
        BigDecimal sua = Principale_TransazioniVista.NumeroDi(v[19]), tutta = (sua == null ? BigDecimal.ZERO : sua).add(plus), tutti = (suoi == null ? BigDecimal.ZERO : suoi).add(derivati);
        z[19] = Numero(tutta);
        if (derivati.signum() != 0) z[44] = tutti.setScale(2, RoundingMode.HALF_UP).toPlainString();
        z[45] = tutta.add(tutti).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    /** Senza i decimali della divisione e mai in notazione scientifica, che la tabella non legge come numero. */
    private static BigDecimal Numero(BigDecimal n) {
        return new BigDecimal(n.setScale(8, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString());
    }

    // ------------------------------------------------------------------------------------------------ come si scrive

    /** Sotto gli euro della colonna: quantità e moneta, oppure quante sono se le monete sono diverse. */
    static String InBreve(List<Parte> l) {
        if (l.isEmpty()) return "";
        String moneta = l.get(0).commissione[8];
        if (l.stream().anyMatch(p -> !p.commissione[8].equals(moneta))) return l.size() + " commissioni";
        String nome = Principale_TransazioniVista.Moneta(moneta);
        return nome.equalsIgnoreCase("EUR") ? nome : Principale_PrestitiVista.QtaBreve(Quantita(l), nome);
    }

    private static BigDecimal Quantita(List<Parte> l) {
        return l.stream().map(Parte::Quantita).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Una per una, con le quantità intere, per il suggerimento. */
    static String PerEsteso(List<Parte> l) {
        return String.join("\n", l.stream().map(Principale_CommissioniInRiga::Titolo).toList());
    }

    /** {@code 0,00522 BNB, 3,97 €}. In euro la quantità è già il valore. */
    static String Titolo(Parte p) {
        String moneta = Principale_TransazioniVista.Moneta(p.commissione[8]), euro = Principale_TransazioniVista.Euro(p.Euro());
        if (moneta.equalsIgnoreCase("EUR")) return euro;
        //una parte può avere più decimali di quanti ne abbia mai avuti la moneta
        return (p.Tutta() ? Principale_PrestitiVista.Qta(p.Quantita(), moneta) : Principale_PrestitiVista.QtaBreve(p.Quantita(), moneta)) + ", " + euro;
    }

    /** Che cosa dire sotto una commissione nella scheda del suo movimento. */
    static String Nota(Parte p) {
        List<String> l = new ArrayList<>();
        if (!p.Tutta()) l.add("La parte di questa riga, in tutto " + Principale_PrestitiVista.Qta(new Parte(p.commissione, BigDecimal.ONE).Quantita(), Principale_TransazioniVista.Moneta(p.commissione[8])));
        else if (!DeduzioneCommissioni.RicavataDa(p.commissione).isEmpty()) l.add("Quello che è partito e non è arrivato");
        BigDecimal plus = p.Di(19), derivati = p.Di(Derivati.CAMPO_RISULTATO);
        if (derivati.signum() != 0) l.add("Reddito da derivati " + Principale_TransazioniVista.Euro(derivati));
        else l.add(plus.signum() == 0 ? "Nessuna plusvalenza" : (plus.signum() < 0 ? "Minusvalenza " : "Plusvalenza ") + Principale_TransazioniVista.Euro(plus));
        return String.join("\n", l);
    }
}
