package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Quello che la finestra {@link GUI_ScambiPool} dice degli scambi delle pool interne ({@link PoolInterne}): i dati di ogni scambio e i
 * testi, senza Swing. Nessuna regola propria: gli scambi li calcola {@link PoolInterne}, la rilevanza la decide
 * {@link Funzioni#MovimentoRilevante}, gli anni presentati {@link PoolInterne#AnniConDefinitiva}.
 */
final class Principale_ScambiPool {

    private Principale_ScambiPool() {
    }

    /**
     * Uno scambio come si legge a video.
     *
     * @param ritiro    data e ora del ritiro, al secondo
     * @param pool      la coppia, con gli spazi attorno alla barra
     * @param valore    in euro, zero se il ritiro non ha prezzo
     * @param rilevante se registrandolo si calcola la plusvalenza
     * @param presentato se l'anno ha una dichiarazione presentata
     */
    record Riga(PoolInterne.Scambio scambio, String ritiro, String anno, String pool, String exchange, String conto, String ceduta, BigDecimal ceduti,
            String ricevuta, BigDecimal ricevuti, BigDecimal valore, boolean rilevante, boolean presentato) {

        /** La parte dei versamenti chiusa da questo ritiro: la differenza con il ritirato è lo scambio. */
        BigDecimal versatiCeduta() {
            return scambio.ritirataData.add(ceduti);
        }

        BigDecimal versatiRicevuta() {
            return scambio.ritirataRicevuta.subtract(ricevuti);
        }
    }

    /** Gli scambi in ordine di data, con quello che serve a decidere. */
    static List<Riga> Leggi(Collection<PoolInterne.Scambio> scambi) {
        Set<String> presentati = scambi.isEmpty() ? Set.of() : PoolInterne.AnniConDefinitiva.get();
        List<Riga> l = new ArrayList<>();
        for (PoolInterne.Scambio s : scambi) {
            String[] v = s.riga;
            String anno = v[1].substring(0, 4);
            l.add(new Riga(s, FunzioniDate.DataItaliana(PoolInterne.Data(s)), anno, PoolInterne.Pool(s).replace("/", " / "), v[3].trim(), v[4].trim(),
                    v[8], Numero(v[10]), v[11], Numero(v[13]), Numero(v[15]), Funzioni.MovimentoRilevante(v), presentati.contains(anno)));
        }
        l.sort(Comparator.comparing((Riga r) -> r.scambio.riga[0].split("_")[0]).thenComparing(Riga::pool));
        return l;
    }

    private static BigDecimal Numero(String q) {
        return Principale_RT_Vista.Numero(q).abs();
    }

    // ------------------------------------------------------------------------------------------------ testi

    static String Titolo(int quanti) {
        return quanti == 0 ? "Nessuno scambio da proporre" : quanti == 1 ? "Uno scambio da confermare" : quanti + " scambi da confermare";
    }

    /**
     * @param dallaScheda se la finestra si apre da Verifica saldi negativi, dove le spunte partono spente
     * @param aMano       i ritiri che non si ricostruiscono, elencati sotto
     */
    static String Spiegazione(int quanti, boolean dallaScheda, int aMano) {
        String pool = "Fra il versamento e il ritiro la pool scambia una parte delle due monete, ma il file dell'exchange non lo riporta.\n";
        if (quanti == 0) return pool + (aMano == 1 ? "Per il ritiro qui sotto" : "Per i ritiri qui sotto") + " il programma non riesce a ricavarlo dalle quantità.";
        return pool + (quanti == 1 ? "Il programma lo ha ricavato" : "Il programma li ha ricavati, uno per ogni ritiro,")
                + " confrontando quello che hai versato con quello che hai ritirato."
                + (!dallaScheda ? "" : quanti == 1 ? "\nSpuntalo per registrarlo." : "\nSpunta quelli da registrare.");
    }

    /** L'avviso degli anni con una dichiarazione presentata, titolo e testo, {@code null} se non ce ne sono. */
    static String[] Avviso(List<Riga> righe) {
        Set<String> anni = new TreeSet<>();
        int n = 0;
        for (Riga r : righe) {
            if (!r.presentato()) continue;
            anni.add(r.anno());
            n++;
        }
        if (n == 0) return null;
        boolean unAnno = anni.size() == 1;
        String chi = righe.size() == 1 ? "Lo scambio è" : n == righe.size() ? "Gli scambi sono" : n == 1 ? "Uno scambio è" : n + " scambi sono";
        return new String[] {chi + (unAnno ? " in un anno" : " in anni") + " con la dichiarazione presentata: " + String.join(", ", anni),
            (n == 1 ? "Registrandolo" : "Registrandoli") + " cambiano le plusvalenze e le giacenze di " + (unAnno ? "quell'anno" : "quegli anni")
                + ", e il confronto con la dichiarazione segnalerà la differenza."};
    }

    static String Rilevanza(Riga r) {
        return r.rilevante() ? "Rilevante" : "Non rilevante";
    }

    /** Che cosa succede registrandolo: è uno scambio come gli altri, il costo passa solo se non è rilevante. */
    static String Effetto(Riga r) {
        return r.rilevante() ? "Si calcola la plusvalenza o la minusvalenza.\n" + r.ricevuta() + " prende un nuovo costo di carico."
                : "Nessuna plusvalenza.\nIl costo di carico passa da " + r.ceduta() + " a " + r.ricevuta() + ".";
    }

    static String PulsanteRegistra(int spuntati, int quanti) {
        return quanti == 1 ? "Registralo" : spuntati == 0 ? "Registra gli scambi" : spuntati == 1 ? "Registra uno scambio" : "Registra " + spuntati + " scambi";
    }

    /**
     * Che cosa succede premendo il pulsante che registra.
     *
     * @param sottoZero le monete che restano negative nella pool registrando gli scambi spuntati, vedi {@link #SottoZero}
     */
    static String SottoRegistra(List<Riga> righe, int spuntati, boolean dallaScheda, Collection<String> sottoZero) {
        if (spuntati == 0) return righe.size() == 1 ? "Prima spunta lo scambio." : "Prima spunta gli scambi da registrare.";
        Set<String> conti = new TreeSet<>();
        for (Riga r : righe) conti.add(r.conto());
        int senza = righe.size() - spuntati;
        return (spuntati == 1 ? "Diventa un movimento" : "Diventano movimenti") + (conti.size() == 1 ? " del conto " + conti.iterator().next() : " delle pool") + ".\n"
                + (senza > 0 && !dallaScheda ? senza == 1 ? "Quello senza spunta resta per la prossima volta." : "Quelli senza spunta restano per la prossima volta."
                : sottoZero.isEmpty() ? "Nella pool nessuna moneta resta sotto zero." : "Nella pool resta sotto zero " + Elenco(sottoZero) + ".");
    }

    /** Al massimo tre nomi: la spiegazione sotto il pulsante ha uno spazio fisso. */
    private static String Elenco(Collection<String> monete) {
        List<String> l = new ArrayList<>(monete);
        return l.size() <= 3 ? String.join(", ", l) : String.join(", ", l.subList(0, 3)) + " e altre " + (l.size() - 3);
    }

    static String SottoPiuTardi(List<Riga> righe) {
        Set<String> exchange = new TreeSet<>();
        for (Riga r : righe) exchange.add(r.exchange());
        return "Non si registra niente.\nLa domanda torna alla prossima importazione" + (exchange.size() == 1 ? " di " + exchange.iterator().next() : "") + ".";
    }

    static final String SOTTO_NON_REGISTRARE = "Non si registra niente e non lo chiede più.\nSi può riprendere da Verifica Saldi Negativi.";
    static final String SOTTO_CHIUDI = "Non si registra niente.";

    static String NotaAMano(int quanti) {
        return (quanti == 1 ? "Per questo ritiro il programma non propone niente.\nSi può sistemare" : "Per questi ritiri il programma non propone niente.\nSi possono sistemare")
                + " a mano, per esempio con un movimento di scambio sul conto della pool.";
    }

    /** Quando non c'è niente da proporre il token resta sotto zero: il testo dice perché e con che cosa si prosegue. */
    static String TestoNiente(String token) {
        return "Il programma non trova ritiri delle pool senza scambio, quindi non ha scambi da proporre.\n"
                + token + " va sotto zero per un altro motivo, per esempio un versamento nella pool che non è stato importato.\n"
                + "Se manca un movimento si può importare o aggiungere da Transazioni Crypto, altrimenti c'è Correggi la giacenza.";
    }

    // ------------------------------------------------------------------------------------------------ saldi

    /** I saldi di adesso dei conti di questi scambi, da leggere una volta sola: scorrono tutto l'archivio. */
    static Map<String, Map<String, BigDecimal>> Saldi(List<Riga> righe) {
        Map<String, Map<String, BigDecimal>> m = new HashMap<>();
        for (Riga r : righe) m.computeIfAbsent(Conto(r), k -> PoolInterne.SaldiSottoWallet(r.exchange(), r.conto()));
        return m;
    }

    private static String Conto(Riga r) {
        return (r.exchange() + "\u0000" + r.conto()).toLowerCase(java.util.Locale.ROOT);
    }

    /**
     * Le monete di queste pool che restano negative registrando gli scambi {@code spuntati}: può succedere con uno lasciato fuori, o con un
     * ritiro della stessa moneta che non si ricostruisce.
     */
    static Set<String> SottoZero(List<Riga> righe, Collection<Riga> spuntati, Map<String, Map<String, BigDecimal>> saldi) {
        Map<String, Map<String, BigDecimal>> dopo = new HashMap<>();
        saldi.forEach((k, v) -> dopo.put(k, new HashMap<>(v)));
        for (Riga r : spuntati) {
            Map<String, BigDecimal> s = dopo.get(Conto(r));
            s.merge(r.ceduta(), r.ceduti().negate(), BigDecimal::add);
            s.merge(r.ricevuta(), r.ricevuti(), BigDecimal::add);
        }
        Set<String> negative = new TreeSet<>();
        for (Riga r : righe) {
            for (String moneta : new String[] {r.ceduta(), r.ricevuta()}) {
                if (dopo.get(Conto(r)).getOrDefault(moneta, BigDecimal.ZERO).signum() < 0) negative.add(moneta);
            }
        }
        return negative;
    }
}
