package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * I righi crypto del W/RW di un anno calcolati nei quattro modi ({@code RW_Rilevanza} A, B, C, D), per metterli uno accanto all'altro nella pagina
 * <i>Calcolo W/RW</i>. <b>Informativo</b>: usa il motore del quadro così com'è, non cambia l'opzione salvata ({@link DatabaseH2#ConOpzioni}) e alla fine
 * rimette le mappe del quadro, che la scheda <i>Valori e bollo</i> sta mostrando. Liquidità e derivati non dipendono dal modo e restano fuori.
 */
final class Principale_ConfrontoRw {

    static final String OPZIONE = "RW_Rilevanza";
    static final List<String> MODI = List.of("A", "B", "C", "D");

    private Principale_ConfrontoRw() {
    }

    /**
     * Un modo di calcolo con i suoi totali, sommati come nella scheda <i>Valori e bollo</i>.
     *
     * @param bollo  l'imposta dei righi dove non la paga l'intermediario
     * @param errori quanti righi hanno movimenti da correggere: i loro valori non sono completi
     * @param impronta gruppo, periodo e valori di ogni rigo: se è uguale il quadro è lo stesso
     */
    record Modo(String lettera, int righi, BigDecimal iniziale, BigDecimal finale, BigDecimal bollo, int errori, String impronta) {
        Modo(String lettera, int righi, BigDecimal iniziale, BigDecimal finale, BigDecimal bollo, int errori) {
            this(lettera, righi, iniziale, finale, bollo, errori, "");
        }
    }

    /**
     * Da chiamare fuori dall'EDT, con la finestra di avanzamento: può scaricare i prezzi di inizio e fine anno.
     *
     * @return i quattro modi, {@code null} se l'utente ha interrotto
     */
    static List<Modo> Calcola(String anno, Download progress) {
        return Custodendo(() -> {
            List<Modo> modi = new ArrayList<>();
            for (String m : MODI) {
                if (progress != null) progress.SetLabel("Modo " + m + ", righi del " + anno);
                Modo x = DatabaseH2.ConOpzioni(Map.of(OPZIONE, m), () -> DiUnModo(m, anno, progress));
                if (x == null) return null;
                modi.add(x);
            }
            return modi;
        });
    }

    /**
     * I righi crypto dell'anno con il modo scelto dall'utente. Serve a vedere che cosa cambierebbe spostando un wallet ({@link Principale_GruppiVista}): usa
     * solo i prezzi già in archivio, quindi si può chiamare dall'EDT. {@code errori} dice quando un totale non è completo.
     */
    static Modo Adesso(String anno) {
        String m = Principale_OpzioniVista.Valore(Principale_OpzioniVista.MODO_RW);
        return Custodendo(() -> Funzioni.SenzaRete(() -> DatabaseH2.ConOpzioni(Map.of(OPZIONE, m), () -> DiUnModo(m, anno, null))));
    }

    /** Rimette le mappe del quadro, che la scheda <i>Valori e bollo</i> sta mostrando. */
    private static <T> T Custodendo(java.util.function.Supplier<T> lavoro) {
        Map<String, List<String[]>> liste = new TreeMap<>(Principale.Mappa_RW_ListeXGruppoWallet), fiat = new TreeMap<>(Principale.Mappa_RW_ListeXGruppoWallet_Fiat);
        Map<String, List<Moneta>> inizio = new TreeMap<>(Principale.Mappa_RW_GiacenzeInizioPeriodo), fine = new TreeMap<>(Principale.Mappa_RW_GiacenzeFinePeriodo);
        Map<String, Prezzi.InfoPrezzo> prezzi = new TreeMap<>(VarCondivise.RW_MappaInfoPrezzo);
        String annoPrima = Calcoli_RW.AnnoR, giorniPrima = Calcoli_RW.GiorniAnno;
        try {
            return lavoro.get();
        } finally {
            Rimetti(Principale.Mappa_RW_ListeXGruppoWallet, liste);
            Rimetti(Principale.Mappa_RW_ListeXGruppoWallet_Fiat, fiat);
            Rimetti(Principale.Mappa_RW_GiacenzeInizioPeriodo, inizio);
            Rimetti(Principale.Mappa_RW_GiacenzeFinePeriodo, fine);
            Rimetti(VarCondivise.RW_MappaInfoPrezzo, prezzi);
            Calcoli_RW.AnnoR = annoPrima;
            Calcoli_RW.GiorniAnno = giorniPrima;
        }
    }

    private static <T> void Rimetti(Map<String, T> mappa, Map<String, T> com_era) {
        mappa.clear();
        mappa.putAll(com_era);
    }

    /** Gli stessi passi di {@code Principale.RW_EseguiCalcolo} per i righi crypto. */
    private static Modo DiUnModo(String modo, String anno, Download progress) {
        Map<String, List<String[]>> giacenze = Funzioni.RW_GiacenzeInizioFineAnno(anno);
        if (!Calcoli_RW.AggiornaRWFR(anno, progress)) return null;
        Map<String, String[]> righi = Principale_QuadroRW.RighiCrypto(Principale.Mappa_RW_ListeXGruppoWallet, giacenze,
                g -> Calcoli_RW_PeriodiCrypto.trattiCrypto(g, anno), DatabaseH2::Pers_GruppoAlias_Leggi,
                "SI".equalsIgnoreCase(DatabaseH2.Pers_Opzioni_Leggi("RW_InizioSuWOriginale", "NO")), modo.equals("A"),
                "SI".equalsIgnoreCase(DatabaseH2.Pers_Opzioni_Leggi("RW_MostraGiacenzeSePagaBollo", "SI")));
        BigDecimal iniziale = BigDecimal.ZERO, finale = BigDecimal.ZERO, bollo = BigDecimal.ZERO;
        int errori = 0;
        StringBuilder impronta = new StringBuilder();
        for (Map.Entry<String, String[]> e : righi.entrySet()) {
            String[] r = e.getValue();
            impronta.append(e.getKey()).append('|').append(r[1]).append('|').append(r[2]).append('|').append(r[5]).append('|').append(r[7]).append('\n');
            iniziale = iniziale.add(Numero(r[1]));
            finale = finale.add(Numero(r[2]));
            if (!"SI".equals(r[7])) bollo = bollo.add(Numero(r[5]));
            if (r[4] != null && r[4].toUpperCase().contains("ERROR")) errori++;
        }
        return new Modo(modo, righi.size(), iniziale, finale, bollo, errori, impronta.toString());
    }

    private static BigDecimal Numero(String s) {
        return s != null && Funzioni.isNumeric(s, false) ? new BigDecimal(s) : BigDecimal.ZERO;
    }
}
