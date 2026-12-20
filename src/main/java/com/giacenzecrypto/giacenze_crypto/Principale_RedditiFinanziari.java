package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * L'imposta sostitutiva sui redditi diversi di natura finanziaria (sezione II-B del quadro RT, righi RT52, RT71, RT72, RT73, RT15 e RT74,
 * più il credito nel rigo RT111), con i derivati che il programma classifica fra i redditi della sezione II-A. È una proposta
 * informativa: non compila il modulo e non cambia nessun valore archiviato.
 *
 * <p>Le formule sono quelle delle istruzioni Redditi PF 2025 e 2026, fascicolo 2:
 * <ul>
 * <li>RT52 colonna 2 = differenza fra corrispettivi e costi dei righi RT11 e RT12, se positiva;</li>
 * <li>RT71 colonna 3 = minusvalenze portate in compensazione (qui quelle del gruppo finanziario, rigo RT13 compreso);</li>
 * <li>RT72 = RT52 colonna 2 − RT71 colonna 3 − RT14 colonna 2;</li>
 * <li>RT73 = 26% di RT72;</li>
 * <li>RT15 = eccedenza d'imposta della dichiarazione precedente, fino a concorrenza di RT73 (RT111 colonna 1 meno quanto compensato
 * con il modello F24 in colonna 2);</li>
 * <li>RT74 = RT73 − RT15, l'imposta da versare con il codice tributo 1100;</li>
 * <li>RT111 colonna 3 = colonna 1 − colonna 2 − RT5 − RT15, il credito residuo da riportare in RX20.</li>
 * </ul>
 * Valgono per l'anno d'imposta 2024 e 2025, che hanno la stessa numerazione dei righi. Non si considerano RT5 (sezione I-B), RT14 (le
 * eccedenze di minusvalenze certificate dagli intermediari) e la rideterminazione del valore: contano zero e la nota lo dice. La quota
 * del 76,92% di RT13 non si applica (le fonti non concordano e le minusvalenze di questo programma sono del 2022 in poi, tassate al 26%).
 */
public final class Principale_RedditiFinanziari {

    private Principale_RedditiFinanziari() {
    }

    /** I due anni con la stessa numerazione dei righi e le regole verificate. */
    public static final int PRIMO_ANNO = 2024, ULTIMO_ANNO = 2025;

    /** L'aliquota dell'imposta sostitutiva sulle plusvalenze della sezione II-B. */
    static final BigDecimal ALIQUOTA = new BigDecimal("0.26");

    /** @return {@code true} se per quell'anno d'imposta la catena si calcola */
    public static boolean AnnoCalcolabile(int anno) {
        return anno >= PRIMO_ANNO && anno <= ULTIMO_ANNO;
    }

    /** I righi, in euro interi. */
    public record Catena(int anno, BigDecimal rt52, BigDecimal rt71, BigDecimal rt72, BigDecimal rt73, BigDecimal rt15, BigDecimal rt74,
            BigDecimal creditoRt111, String nota) {

        /** @return {@code true} se la catena è stata calcolata */
        public boolean Calcolata() {
            return rt74 != null;
        }
    }

    /**
     * Calcola i righi di un anno.
     *
     * @param nettoFinanziario derivati e altri redditi diversi di natura finanziaria dell'anno, negativo se è una perdita
     * @param minusUsate le minusvalenze del gruppo finanziario che si usano nell'anno
     * @param rt111Colonna1 l'eccedenza d'imposta riportata dalla dichiarazione precedente (RX20 colonna 5 dell'anno prima), {@code null} se non c'è
     * @param rt111Colonna2 la parte compensata con il modello F24, {@code null} se non c'è
     */
    public static Catena Calcola(int anno, BigDecimal nettoFinanziario, BigDecimal minusUsate, BigDecimal rt111Colonna1, BigDecimal rt111Colonna2) {
        if (!AnnoCalcolabile(anno)) {
            return new Catena(anno, null, null, null, null, null, null, null,
                    "I righi RT52-RT74 si calcolano per il " + PRIMO_ANNO + " e il " + ULTIMO_ANNO + ": per gli altri anni la numerazione e le regole sono diverse.");
        }
        if (nettoFinanziario == null) {
            return new Catena(anno, null, null, null, null, null, null, null,
                    "Senza il risultato dei redditi finanziari dell'anno non si calcolano i righi.");
        }
        BigDecimal rt52 = nettoFinanziario.max(BigDecimal.ZERO).setScale(0, RoundingMode.HALF_UP);
        BigDecimal usate = (minusUsate == null ? BigDecimal.ZERO : minusUsate).setScale(0, RoundingMode.HALF_UP).min(rt52);
        BigDecimal rt72 = rt52.subtract(usate);
        BigDecimal rt73 = rt72.multiply(ALIQUOTA).setScale(0, RoundingMode.HALF_UP);
        BigDecimal eccedenza = (rt111Colonna1 == null ? BigDecimal.ZERO : rt111Colonna1)
                .subtract(rt111Colonna2 == null ? BigDecimal.ZERO : rt111Colonna2).max(BigDecimal.ZERO);
        BigDecimal rt15 = eccedenza.min(rt73);
        BigDecimal rt74 = rt73.subtract(rt15);
        BigDecimal credito = eccedenza.subtract(rt15).max(BigDecimal.ZERO);
        String nota = "RT52 " + rt52.toPlainString() + ", RT71 col. 3 " + usate.toPlainString() + ", RT72 " + rt72.toPlainString()
                + ", RT73 " + rt73.toPlainString() + " (26%), RT15 " + rt15.toPlainString() + ", RT74 " + rt74.toPlainString()
                + (credito.signum() > 0 ? ", credito in RT111 col. 3 " + credito.toPlainString() : "") + "."
                + " Non conta RT5, RT14 e la rideterminazione del valore (zero)."
                + (nettoFinanziario.signum() < 0 ? " Il risultato è una perdita: va riportata nel registro delle minusvalenze." : "");
        return new Catena(anno, rt52, usate, rt72, rt73, rt15, rt74, credito, nota);
    }

    /**
     * Le minusvalenze del gruppo finanziario che si usano in un anno: quelle già registrate per quell'anno se ce ne sono, altrimenti
     * quelle che la scheda propone. Stessa regola dei righi del gruppo cripto.
     */
    public static BigDecimal MinusUsate(int anno, Principale_Riporti.Proposta proposta, List<Principale_Riporti.Minusvalenza> minus,
            List<Principale_Riporti.Utilizzo> utilizzi) {
        BigDecimal registrato = BigDecimal.ZERO;
        boolean cePerAnno = false;
        for (Principale_Riporti.Utilizzo u : utilizzi) {
            if (u.anno() != anno) continue;
            for (Principale_Riporti.Minusvalenza m : minus) {
                if (m.id() == u.minusId() && m.gruppo() == Principale_Riporti.Gruppo.FINANZIARIO) {
                    registrato = registrato.add(u.importo());
                    cePerAnno = true;
                }
            }
        }
        if (cePerAnno) return registrato;
        return proposta == null ? BigDecimal.ZERO : proposta.totale();
    }
}
