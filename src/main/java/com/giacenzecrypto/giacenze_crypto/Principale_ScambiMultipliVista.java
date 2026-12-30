package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.Principale_TransazioniVista.Riga;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Come si racconta uno scambio con più monete ({@link ScambiMultipli}) nella tabella dei movimenti, nella scheda, nel dettaglio e nella finestra del LiFo
 * (29/12/2026). Senza Swing e <b>senza conti propri</b>: le righe sono quelle di {@link ScambiMultipli}, i costi quelli che il motore ha scritto e i suoi lotti.
 *
 * <p>Che uno scambio è uno solo si dice sempre, anche con l'opzione spenta: le righe le ha divise il programma comunque. Da dove viene il costo
 * ({@link #Costo}) si dice di tutto lo scambio solo con l'opzione accesa, altrimenti ogni riga ha i suoi lotti e basta.</p>
 */
final class Principale_ScambiMultipliVista {

    private Principale_ScambiMultipliVista() {
    }

    // ------------------------------------------------------------------------------------------------ la tabella

    /** Quanto esce, o entra, di ogni moneta in tutto lo scambio, senza segno e nell'ordine delle righe. */
    static Map<String, BigDecimal> Monete(List<String[]> scambio, boolean esce) {
        Map<String, BigDecimal> m = new LinkedHashMap<>();
        for (String[] v : scambio) m.merge(v[esce ? 8 : 11], Numero(v[esce ? 10 : 13]).abs(), BigDecimal::add);
        return m;
    }

    /** {@code 100 UNI + 10 AAVE per 2 UNI-AAVE-LP}. @param breve con le quantità accorciate, per una riga stretta */
    static String Titolo(List<String[]> scambio, boolean breve) {
        return Elenco(scambio, true, breve) + " per " + Elenco(scambio, false, breve);
    }

    private static String Elenco(List<String[]> scambio, boolean esce, boolean breve) {
        List<String> l = new ArrayList<>();
        Monete(scambio, esce).forEach((moneta, q) -> l.add(Quantita(q, moneta, breve)));
        return String.join(" + ", l);
    }

    /** L'NFT di una posizione resta a uno finché è aperta, quindi le sue righe hanno quantità zero: si dice solo il nome. */
    private static String Quantita(BigDecimal q, String moneta, boolean breve) {
        String nome = Principale_TransazioniVista.Moneta(moneta);
        return q.signum() == 0 ? nome : breve ? Principale_PrestitiVista.QtaBreve(q, nome) : Principale_PrestitiVista.Qta(q, nome);
    }

    /** {@code parte 1 di 2}. In tabella le righe più recenti stanno sopra, quindi la prima parte è l'ultima nell'ordine degli ID. */
    static String Parte(List<String[]> scambio, String id) {
        for (int i = 0; i < scambio.size(); i++) if (scambio.get(i)[0].equals(id)) return "parte " + (scambio.size() - i) + " di " + scambio.size();
        return "";
    }

    /** {@code di 2 UNI-AAVE-LP} quando la moneta sta su più righe e questa ne ha solo una parte, vuoto altrimenti. */
    static String InTutto(List<String[]> scambio, String[] v, boolean esce, boolean breve) {
        String moneta = v[esce ? 8 : 11];
        BigDecimal q = Monete(scambio, esce).get(moneta);
        if (q == null || q.signum() == 0 || PosizioniLiquidita.TestoQuantita(v, esce) != null || scambio.stream().filter(x -> x[esce ? 8 : 11].equals(moneta)).count() < 2) return "";
        return "di " + Quantita(q, moneta, breve);
    }

    /** Il suggerimento dell'intestazione: lo scambio con le quantità intere e in quante righe è diviso. */
    static String Suggerimento(String[] v) {
        List<String[]> l = v == null ? null : ScambiMultipli.Insieme(v);
        if (l == null) return null;
        String t = Titolo(l, false);
        return "<html><div" + (t.length() > 90 ? " style='width:350px'" : "") + ">" + Principale_ReportHtml.Html(t) + "<br>È uno scambio con più monete, diviso in " + l.size() + " righe.</div></html>";
    }

    /** Il totale di una colonna, {@code segno} per il colore. */
    record Totale(String testo, int segno) {
    }

    /** Le colonne in euro di cui l'intestazione dice il totale. Una somma con dentro un prezzo che manca non è un totale. */
    static Totale Totale(List<String[]> scambio, int colonna) {
        return Totale(scambio, colonna, Principale_CommissioniInRiga.Quadro.VUOTO);
    }

    /** @param commissioni quelle che stanno dentro le righe dello scambio: hanno la loro colonna, e contano nella plusvalenza come in ogni riga */
    static Totale Totale(List<String[]> scambio, int colonna, Principale_CommissioniInRiga.Quadro commissioni) {
        if (!ConTotale(colonna)) return new Totale("", 0);
        if (colonna == LayoutColonneMovimenti.COLONNA_COMMISSIONI) {
            if (scambio.stream().allMatch(v -> commissioni.Di(v[0]).isEmpty())) return new Totale("", 0);
            return new Totale(Principale_TransazioniVista.Euro(scambio.stream().map(v -> commissioni.Euro(v[0])).reduce(BigDecimal.ZERO, BigDecimal::add)), 0);
        }
        if (colonna == 15 && scambio.stream().anyMatch(Principale_Errori::SenzaPrezzo)) return new Totale("n.d.", 0);
        //uno scambio non ha redditi da derivati: la plusvalenza con i derivati è la stessa
        int campo = colonna == 45 ? 19 : colonna;
        if (scambio.stream().allMatch(v -> v[campo].isBlank())) return new Totale("", 0);
        BigDecimal t = Somma(scambio, campo);
        if (campo == 19) for (String[] v : scambio) t = t.add(commissioni.Plusvalenza(v[0]));
        return new Totale(t.signum() == 0 ? "-" : Principale_TransazioniVista.Euro(t), colonna == 19 || colonna == 45 ? t.signum() : 0);
    }

    static boolean ConTotale(int colonna) {
        return colonna >= 15 && colonna <= 17 || colonna == 19 || colonna == 45 || colonna == LayoutColonneMovimenti.COLONNA_COMMISSIONI;
    }

    // ------------------------------------------------------------------------------------------------ da dove viene il costo

    /** Che cosa dire di uno scambio con più monete, vuoto se il movimento è come gli altri. Una frase per riga. */
    static String Frase(String[] v) {
        List<String[]> l = ScambiMultipli.Insieme(v);
        if (l == null) return "";
        return "Ha più monete, quindi è diviso in " + l.size() + " righe.\n" + (ScambiMultipli.Righe(v[0]) != null ? "Ogni unità ha lo stesso costo." : "Ognuna tiene il costo dei suoi lotti.");
    }

    /**
     * Il costo di tutto lo scambio: che cosa esce, quanto fa e come si divide fra quello che entra.
     *
     * @param testaEscono i titoli della prima tabella, un lotto per riga oppure, se sono troppi, una moneta per riga
     * @param conto il totale, con la plusvalenza se una parte ha realizzato: quella parte entra al suo valore e non al costo di prima
     * @param questa quanto ne va alla riga scelta
     */
    record Costo(String nomeEscono, String[] testaEscono, List<String[]> escono, List<Riga> conto, String[] testaEntrano, List<String[]> entrano, Riga questa) {
    }

    /** @param massimo quanti lotti elencare uno per uno. @return {@code null} se il movimento non fa parte di uno scambio a costo unico */
    static Costo Costo(String[] v, int massimo) {
        List<String[]> l = ScambiMultipli.Righe(v[0]);
        if (l == null || l.stream().allMatch(x -> x[16].isBlank() && x[17].isBlank())) return null;
        List<String[]> perLotto = new ArrayList<>(), perMoneta = new ArrayList<>();
        BigDecimal esce = BigDecimal.ZERO, entra = BigDecimal.ZERO, plusvalenza = BigDecimal.ZERO, commissioni = BigDecimal.ZERO;
        for (Map.Entry<String, BigDecimal> m : Monete(l, true).entrySet()) {
            List<String[]> sue = l.stream().filter(x -> x[8].equals(m.getKey())).toList();
            boolean valuta = "FIAT".equalsIgnoreCase(sue.get(0)[9]);
            //una valuta non ha lotti: porta nello scambio quello che vale
            BigDecimal costo = Somma(sue, valuta ? 15 : 16);
            String quantita = Quantita(m.getValue(), m.getKey(), true);
            esce = esce.add(costo);
            Map<String, BigDecimal[]> lotti = valuta ? Map.of() : Lotti(sue);
            if (lotti.isEmpty()) perLotto.add(new String[] {valuta ? "valuta" : "-", quantita, Principale_TransazioniVista.Euro(costo)});
            lotti.forEach((id, x) -> {
                String[] origine = Principale.MappaCryptoWallet.get(id);
                perLotto.add(new String[] {origine == null ? "non trovato" : Principale_PrestitiVista.Giorno(origine[1]), Quantita(x[0], m.getKey(), true), Principale_TransazioniVista.Euro(x[1])});
            });
            perMoneta.add(new String[] {quantita, lotti.isEmpty() ? "-" : Principale_TransazioniVista.Numero(lotti.size()), Principale_TransazioniVista.Euro(costo)});
        }
        List<String[]> entrano = new ArrayList<>();
        for (Map.Entry<String, BigDecimal> m : Monete(l, false).entrySet()) {
            List<String[]> sue = l.stream().filter(x -> x[11].equals(m.getKey())).toList();
            //quello che diventa valuta è venduto: il suo costo serve alla plusvalenza e non passa a niente
            boolean valuta = "FIAT".equalsIgnoreCase(sue.get(0)[12]);
            BigDecimal costo = Somma(sue, valuta ? 16 : 17);
            entra = entra.add(costo);
            entrano.add(new String[] {Quantita(m.getValue(), m.getKey(), true), valuta ? "-" : Principale_TransazioniVista.Unitario(costo, m.getValue()), Principale_TransazioniVista.Euro(costo)});
            if (!valuta) for (String[] x : sue) {
                plusvalenza = plusvalenza.add(Numero(x[19]));
                commissioni = commissioni.add(DeduzioneCommissioni.Dedotte(x));
            }
        }
        List<Riga> conto = new ArrayList<>();
        BigDecimal differenza = entra.subtract(esce), tolleranza = new BigDecimal("0.01").multiply(BigDecimal.valueOf(l.size()));
        if (differenza.abs().compareTo(tolleranza) <= 0) conto.add(new Riga("Costo di tutto lo scambio", Principale_TransazioniVista.Euro(esce), 0, true));
        else {
            conto.add(new Riga("Costo di quello che esce", Principale_TransazioniVista.Euro(esce), 0, false));
            if (differenza.subtract(plusvalenza).subtract(commissioni).abs().compareTo(tolleranza) <= 0) {
                if (plusvalenza.signum() != 0) conto.add(new Riga(plusvalenza.signum() < 0 ? "Minusvalenza dello scambio" : "Plusvalenza dello scambio", Principale_TransazioniVista.Euro(plusvalenza), plusvalenza.signum(), false));
                if (commissioni.signum() != 0) conto.add(new Riga("Commissioni dedotte", Principale_TransazioniVista.Euro(commissioni), 0, false));
            } else conto.add(new Riga("Differenza con il valore", Principale_TransazioniVista.Euro(differenza), 0, false));
            conto.add(new Riga("Costo di quello che entra", Principale_TransazioniVista.Euro(entra), 0, true));
        }
        boolean uno = perLotto.size() <= Math.max(massimo, 1);
        return new Costo(uno ? "I lotti usati da tutto lo scambio" : "Quello che esce", uno ? new String[] {"Arrivato il", "Quantità", "Costo"} : new String[] {"Moneta", "Lotti", "Costo"}, uno ? perLotto : perMoneta, conto,
                new String[] {"Entrano", "Costo di 1", "Costo"}, entrano,
                new Riga("In questa riga, " + Principale_TransazioniVista.Gamba(v, false, false), Principale_TransazioniVista.Euro(Numero(v["FIAT".equalsIgnoreCase(v[12]) ? 16 : 17])), 0, true));
    }

    /** I lotti usciti con queste righe, quantità e costo per ID del movimento da cui vengono: lo stesso lotto è diviso fra tutte. */
    private static Map<String, BigDecimal[]> Lotti(List<String[]> righe) {
        Map<String, BigDecimal[]> m = new LinkedHashMap<>();
        for (String[] v : righe) {
            Calcoli_PlusvalenzeNew.LifoXID lifo = Calcoli_PlusvalenzeNew.getIDLiFo(v[0]);
            if (lifo != null) for (String[] x : lifo.Get_CryptoStackUscito())
                m.merge(x[3], new BigDecimal[] {Numero(x[1]).abs(), Numero(x[2]).abs()}, (a, b) -> new BigDecimal[] {a[0].add(b[0]), a[1].add(b[1])});
        }
        return m;
    }

    private static BigDecimal Somma(List<String[]> righe, int campo) {
        return righe.stream().map(v -> Numero(v[campo])).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static BigDecimal Numero(String s) {
        BigDecimal n = Principale_TransazioniVista.NumeroDi(s);
        return n == null ? BigDecimal.ZERO : n;
    }
}
