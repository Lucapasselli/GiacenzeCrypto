package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.util.Random;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Le commissioni che un lotto porta con sé ({@link CommissioniDelLotto}). */
class CommissioniDelLottoTest {

    private static BigDecimal n(String s) {
        return new BigDecimal(s);
    }

    private static void uguale(String atteso, BigDecimal b) {
        assertEquals(0, n(atteso).compareTo(b), "atteso " + atteso + ", trovato " + b);
    }

    @Test
    void quellaDiTuttoIlLottoSiDivideComeLaQuantita() {
        CommissioniDelLotto.Divise d = CommissioniDelLotto.Dividi("10", n("4"), n("1"));
        uguale("2.5", d.uscite());
        assertEquals("7.5", d.restano(), "la forma di prima dei tratti");
        assertEquals("15", CommissioniDelLotto.Lega("10", n("4"), n("0"), n("4"), n("5")));
    }

    /** Di un lotto da 10 se ne sposta 1 pagando 8: li porta via il primo che esce, non il decimo di tutto. */
    @Test
    void quellaDiUnTrattoEsceConIlTratto() {
        String porta = CommissioniDelLotto.Lega(null, n("10"), n("0"), n("1"), n("8"));
        uguale("8", CommissioniDelLotto.Tutte(porta));
        CommissioniDelLotto.Divise mezzo = CommissioniDelLotto.Dividi(porta, n("10"), n("0.5"));
        uguale("4", mezzo.uscite());
        CommissioniDelLotto.Divise altro = CommissioniDelLotto.Dividi(mezzo.restano(), n("9.5"), n("2"));
        uguale("4", altro.uscite());
        assertNull(altro.restano());
        //un tratto più in basso aspetta il suo turno
        porta = CommissioniDelLotto.Lega("10", n("10"), n("2"), n("4"), n("6"));
        uguale("2", CommissioniDelLotto.Dividi(porta, n("10"), n("2")).uscite());
        uguale("6", CommissioniDelLotto.Dividi(porta, n("10"), n("3")).uscite());
        //spostare due volte la stessa quantità non allunga l'elenco
        String due = CommissioniDelLotto.Lega(porta, n("10"), n("2"), n("4"), n("1"));
        assertEquals("10|2:4:7", due);
    }

    @Test
    void nienteSiPerde() {
        Random caso = new Random(20261228);
        for (int giro = 0; giro < 300; giro++) {
            BigDecimal qta = n("10"), legate = BigDecimal.ZERO, uscite = BigDecimal.ZERO;
            String porta = null;
            while (true) {
                double a = qta.doubleValue() * caso.nextDouble(), b = qta.doubleValue() * caso.nextDouble();
                BigDecimal da = BigDecimal.valueOf(Math.min(a, b)), al = BigDecimal.valueOf(Math.max(a, b)), euro = BigDecimal.valueOf(1 + caso.nextInt(900), 2);
                if (al.compareTo(da) > 0) {
                    porta = CommissioniDelLotto.Lega(porta, qta, da, al, euro);
                    legate = legate.add(euro);
                }
                BigDecimal esce = BigDecimal.valueOf(0.1 + caso.nextDouble());
                if (esce.compareTo(qta) >= 0) {
                    uscite = uscite.add(CommissioniDelLotto.Tutte(porta));
                    break;
                }
                if (porta != null) {
                    CommissioniDelLotto.Divise d = CommissioniDelLotto.Dividi(porta, qta, esce);
                    assertTrue(d.uscite().signum() >= 0);
                    uscite = uscite.add(d.uscite());
                    porta = d.restano();
                }
                qta = qta.subtract(esce);
            }
            assertEquals(0, legate.compareTo(uscite), "giro " + giro);
        }
    }
}
