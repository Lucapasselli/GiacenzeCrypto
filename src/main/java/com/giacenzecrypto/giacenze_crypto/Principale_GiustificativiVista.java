package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.Principale_Giustificativi.Riga;
import com.giacenzecrypto.giacenze_crypto.Principale_Giustificativi.Stato;
import com.giacenzecrypto.giacenze_crypto.Principale_RT_Vista.StatoAnno;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;

/**
 * I testi e gli stati della scheda <i>Giustificativi acquisti</i> (24/12/2026), senza componenti. Le regole sono in
 * {@link Principale_Giustificativi} e {@link Principale_CoperturaRapporti}: qui si legge soltanto. Il disegno è in
 * {@link GUI_Giustificativi_Pannello} e {@link GUI_CoperturaRapporti}.
 */
final class Principale_GiustificativiVista {

    /** Oltre queste voci un elenco della scheda di destra si ferma e dice quante ne restano. */
    static final int MASSIMO_VOCI = 12;
    /** Quanti estratti si propongono: gli altri si trovano con <i>Collega un documento già archiviato</i>. */
    static final int MASSIMO_PROPOSTI = 4;
    private static final int MASSIMO_LACUNE = 6;

    private Principale_GiustificativiVista() {
    }

    static String Quanti(int n, String uno, String tanti) {
        return n + " " + (n == 1 ? uno : tanti);
    }

    // ------------------------------------------------------------------------------------------------ acquisti

    /** La pastiglia di un acquisto; il testo intero dello stato va nel suggerimento. */
    static StatoAnno Pastiglia(Stato s) {
        return switch (s) {
            case COPERTO -> new StatoAnno("Coperto", SezioniUI.Colore.VERDE, "");
            case FUORI_PERIODO -> new StatoAnno("Fuori periodo", SezioniUI.Colore.ARANCIO, "Ha un documento, ma la data dell'acquisto è fuori dal suo periodo");
            case NON_RICHIESTO -> new StatoAnno("Non richiesto", SezioniUI.Colore.GRIGIO, "Ha una nota al posto del giustificativo");
            case NON_COPERTO -> new StatoAnno("Non coperto", SezioniUI.Colore.ARANCIO, "Non ha né un giustificativo né una nota");
        };
    }

    /** La pastiglia di un anno. */
    static StatoAnno PastigliaAnno(Principale_Giustificativi.Totali t) {
        if (t.movimenti() == 0) return new StatoAnno("Nessun acquisto", SezioniUI.Colore.GRIGIO, "");
        int n = t.daGiustificare();
        return n == 0 ? new StatoAnno("A posto", SezioniUI.Colore.VERDE, "") : new StatoAnno(n + " da giustificare", SezioniUI.Colore.ARANCIO, "");
    }

    static List<Riga> DellAnno(Collection<Riga> righe, String anno) {
        return righe.stream().filter(r -> r.giorno().startsWith(anno)).toList();
    }

    /**
     * Gli anni della scheda, dal più vecchio: quelli con acquisti e, se ci sono conti, quelli toccati dai loro estratti e l'anno in corso.
     * Senza questi ultimi una lacuna in un anno senza acquisti non si vedrebbe.
     */
    static List<String> Anni(Collection<Riga> righe, Collection<DocumentiFonte.Documento> documenti, LocalDate oggi) {
        TreeSet<String> anni = new TreeSet<>(Principale_Giustificativi.Anni(righe));
        if (!Principale_CoperturaRapporti.Rapporti(documenti).isEmpty()) {
            for (int a : Principale_CoperturaRapporti.Anni(documenti, oggi, List.of())) anni.add(String.valueOf(a));
        }
        return new ArrayList<>(anni);
    }

    /** La riga sotto l'importo quando gli acquisti scelti sono più di uno: da quando a quando e come stanno. */
    static String TestoScelti(List<Riga> scelti) {
        String dal = scelti.stream().map(Riga::giorno).min(Comparator.naturalOrder()).orElse("");
        String al = scelti.stream().map(Riga::giorno).max(Comparator.naturalOrder()).orElse("");
        String quando = dal.equals(al) ? "Del " + Giorno(dal) : "Dal " + Giorno(dal) + " al " + Giorno(al);
        Principale_Giustificativi.Totali t = Principale_Giustificativi.Somma(scelti);
        List<String> parti = new ArrayList<>();
        if (t.nonCoperti() > 0) parti.add(Quanti(t.nonCoperti(), "non coperto", "non coperti"));
        if (t.fuoriPeriodo() > 0) parti.add(t.fuoriPeriodo() + " fuori periodo");
        if (t.coperti() > 0) parti.add(Quanti(t.coperti(), "coperto", "coperti"));
        if (t.nonRichiesti() > 0) parti.add(Quanti(t.nonRichiesti(), "non richiesto", "non richiesti"));
        if (parti.size() == 1) return quando + ", tutti " + parti.get(0).substring(parti.get(0).indexOf(' ') + 1);
        return quando + "\n" + String.join(", ", parti);
    }

    // ------------------------------------------------------------------------------------------------ documenti

    static String Giorno(String iso) {
        return FunzioniDate.DataItaliana(iso);
    }

    /** Il periodo di un documento come si legge, anche a metà. */
    static String Periodo(DocumentiFonte.Documento d) {
        boolean dal = !Funzioni.noData(d.PeriodoDal), al = !Funzioni.noData(d.PeriodoAl);
        if (dal && al) return "dal " + Giorno(d.PeriodoDal) + " al " + Giorno(d.PeriodoAl);
        return dal ? "dal " + Giorno(d.PeriodoDal) : al ? "fino al " + Giorno(d.PeriodoAl) : "senza periodo";
    }

    /** Di quale conto è un documento e che giorni copre. Una nota non ha né l'uno né gli altri. */
    static String ContoEPeriodo(DocumentiFonte.Documento d) {
        if (d.ENota()) return "Nota";
        String conto = DocumentiFonte.NormalizzaRapporto(d.Rapporto);
        return (conto.isEmpty() ? "Senza conto" : conto) + ", " + Periodo(d);
    }

    static String TestoUsi(int acquisti) {
        return acquisti == 0 ? "Non è ancora collegato a nessun acquisto" : "Collegato a " + Quanti(acquisti, "acquisto", "acquisti");
    }

    /** L'avviso di un acquisto fuori periodo, con i periodi dei documenti che ha. */
    static String TestoFuoriPeriodo(Riga r) {
        if (r.giustificativi().size() == 1) return "Il documento collegato vale " + Periodo(r.giustificativi().get(0)) + ".";
        return "Nessuno dei " + r.giustificativi().size() + " documenti collegati comprende il " + Giorno(r.giorno()) + ".";
    }

    // ------------------------------------------------------------------------------------------------ conti

    static StatoAnno Conto(Principale_CoperturaRapporti.Riga r) {
        return switch (r.stato()) {
            case COPERTO -> new StatoAnno("Coperto", SezioniUI.Colore.VERDE, "");
            case CON_LACUNE -> new StatoAnno("Con lacune", SezioniUI.Colore.ARANCIO, "");
            case NESSUN_ESTRATTO -> new StatoAnno("Nessun estratto", SezioniUI.Colore.ARANCIO, "");
            case SENZA_PERIODO -> new StatoAnno("Senza periodo", SezioniUI.Colore.ARANCIO, "");
        };
    }

    private static String Tratto(Principale_CoperturaRapporti.Intervallo i) {
        return i.dal().equals(i.al()) ? "il " + Giorno(i.dal().toString()) : "dal " + Giorno(i.dal().toString()) + " al " + Giorno(i.al().toString());
    }

    /** @return titolo e righe dell'avviso su un conto, vuoti se ogni giorno ha un estratto e ogni estratto ha un periodo */
    static String[] TestoLacune(Principale_CoperturaRapporti.Riga r) {
        List<String> righe = new ArrayList<>();
        String titolo = "";
        List<Principale_CoperturaRapporti.Intervallo> l = r.lacune();
        if (l.size() == 1) {
            titolo = "Manca " + Tratto(l.get(0));
            righe.add(Quanti((int) l.get(0).giorni(), "giorno", "giorni") + " senza un estratto.");
        } else if (l.size() > 1) {
            titolo = "Mancano " + l.size() + " periodi, " + r.giorniScoperti() + " giorni";
            for (Principale_CoperturaRapporti.Intervallo i : l.subList(0, Math.min(MASSIMO_LACUNE, l.size()))) {
                String t = Tratto(i);
                righe.add(Character.toUpperCase(t.charAt(0)) + t.substring(1) + ", " + Quanti((int) i.giorni(), "giorno", "giorni"));
            }
            if (l.size() > MASSIMO_LACUNE) righe.add("E altri " + (l.size() - MASSIMO_LACUNE) + ".");
        }
        if (r.senzaPeriodo() > 0) {
            String t = Quanti(r.senzaPeriodo(), "estratto non ha", "estratti non hanno") + " un periodo";
            if (titolo.isEmpty()) titolo = t;
            else righe.add(t + ".");
            righe.add("Senza il primo e l'ultimo giorno non " + (r.senzaPeriodo() == 1 ? "copre" : "coprono") + " niente.");
        }
        return new String[] {titolo, String.join("\n", righe)};
    }

    static String GiorniCoperti(Principale_CoperturaRapporti.Riga r, LocalDate oggi) {
        return r.giorniCoperti() + " giorni coperti su " + r.giorniAttesi() + " nel " + r.anno() + (r.anno() == oggi.getYear() ? ", fino a oggi" : "");
    }
}
