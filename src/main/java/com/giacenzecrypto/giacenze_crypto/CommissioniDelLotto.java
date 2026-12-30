package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Le commissioni da dedurre che un lotto della pila LiFo porta con sé ({@link DeduzioneCommissioni}), scritte nel quinto elemento del lotto. Una parte è di tutto il
 * lotto e si divide come la quantità. Quella di un trasferimento può essere solo di un tratto: se di un lotto da 10 se ne sposta 1, la commissione è di quell'uno.
 *
 * <p>I tratti si misurano dalla cima del lotto, da dove il LiFo lo consuma. <b>Il lotto non si divide mai</b>: quantità, costi e numero dei lotti restano quelli di sempre.</p>
 *
 * <p>Forma: {@code euro}, oppure {@code euro|da:a:euro|da:a:euro}.</p>
 */
final class CommissioniDelLotto {

    private CommissioniDelLotto() {
    }

    /** @param restano quello che il resto del lotto porta ancora, {@code null} se niente */
    record Divise(BigDecimal uscite, String restano) {
    }

    private record Tratto(BigDecimal da, BigDecimal a, BigDecimal euro) {
        String Scrivi() {
            return "|" + CommissioniDelLotto.Scrivi(da) + ":" + CommissioniDelLotto.Scrivi(a) + ":" + CommissioniDelLotto.Scrivi(euro);
        }
    }

    static BigDecimal Tutte(String porta) {
        BigDecimal somma = DiTutto(porta);
        for (Tratto t : Tratti(porta)) somma = somma.add(t.euro);
        return somma;
    }

    /** Dalla cima di un lotto di {@code qta} ne esce {@code esce}, meno di tutto. */
    static Divise Dividi(String porta, BigDecimal qta, BigDecimal esce) {
        BigDecimal tutto = DiTutto(porta), resta = Parte(tutto, qta.subtract(esce), qta), uscite = tutto.subtract(resta);
        List<Tratto> tratti = new ArrayList<>();
        for (Tratto t : Tratti(porta)) {
            if (t.da.compareTo(esce) >= 0) tratti.add(new Tratto(t.da.subtract(esce), t.a.subtract(esce), t.euro));
            else if (t.a.compareTo(esce) <= 0) uscite = uscite.add(t.euro);
            else {
                BigDecimal r = Parte(t.euro, t.a.subtract(esce), t.a.subtract(t.da));
                uscite = uscite.add(t.euro.subtract(r));
                tratti.add(new Tratto(BigDecimal.ZERO, t.a.subtract(esce), r));
            }
        }
        return new Divise(uscite, resta.signum() == 0 && tratti.isEmpty() ? null : Scrivi(resta, tratti));
    }

    /** @param porta quello che il lotto porta già, {@code null} se niente, @return con in più {@code euro} sul tratto da {@code da} ad {@code a} */
    static String Lega(String porta, BigDecimal qta, BigDecimal da, BigDecimal a, BigDecimal euro) {
        BigDecimal tutto = DiTutto(porta);
        List<Tratto> tratti = Tratti(porta);
        if (da.signum() == 0 && a.compareTo(qta) == 0) return Scrivi(tutto.add(euro), tratti);
        //chi sposta più volte la stessa quantità non allunga l'elenco
        for (int i = 0; i < tratti.size(); i++) {
            Tratto t = tratti.get(i);
            if (t.da.compareTo(da) == 0 && t.a.compareTo(a) == 0) {
                tratti.set(i, new Tratto(da, a, t.euro.add(euro)));
                return Scrivi(tutto, tratti);
            }
        }
        tratti.add(new Tratto(da, a, euro));
        return Scrivi(tutto, tratti);
    }

    private static BigDecimal Parte(BigDecimal euro, BigDecimal quanto, BigDecimal su) {
        return euro.signum() == 0 ? euro : euro.multiply(quanto).divide(su, VarStatiche.DecimaliCalcoli, RoundingMode.HALF_UP);
    }

    private static BigDecimal DiTutto(String porta) {
        if (porta == null) return BigDecimal.ZERO;
        int i = porta.indexOf('|');
        return new BigDecimal(i < 0 ? porta : porta.substring(0, i));
    }

    private static List<Tratto> Tratti(String porta) {
        List<Tratto> l = new ArrayList<>();
        if (porta == null || porta.indexOf('|') < 0) return l;
        String[] p = porta.split("\\|");
        for (int i = 1; i < p.length; i++) {
            String[] t = p[i].split(":");
            l.add(new Tratto(new BigDecimal(t[0]), new BigDecimal(t[1]), new BigDecimal(t[2])));
        }
        return l;
    }

    private static String Scrivi(BigDecimal tutto, List<Tratto> tratti) {
        StringBuilder s = new StringBuilder(Scrivi(tutto));
        for (Tratto t : tratti) s.append(t.Scrivi());
        return s.toString();
    }

    private static String Scrivi(BigDecimal b) {
        return b.signum() == 0 ? "0" : b.stripTrailingZeros().toPlainString();
    }
}
