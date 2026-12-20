package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** {@link Principale_RedditiFinanziari}: la catena RT52, RT71-RT74 e il credito RT111, con numeri inventati calcolati a mano. */
class Principale_RedditiFinanziariTest {

    private static BigDecimal d(String s) {
        return new BigDecimal(s);
    }

    private static void uguali(String atteso, BigDecimal v) {
        assertNotNull(v);
        assertEquals(0, d(atteso).compareTo(v), "atteso " + atteso + " ma " + v);
    }

    @Test
    void laCatenaDiBaseConLeMinusvalenze() {
        //risultato 5.000, minusvalenze usate 800: RT72 4.200, RT73 26% = 1.092, nessuna eccedenza, RT74 1.092
        var c = Principale_RedditiFinanziari.Calcola(2025, d("5000"), d("800"), null, null);
        assertTrue(c.Calcolata());
        uguali("5000", c.rt52());
        uguali("800", c.rt71());
        uguali("4200", c.rt72());
        uguali("1092", c.rt73());
        uguali("0", c.rt15());
        uguali("1092", c.rt74());
        uguali("0", c.creditoRt111());
        assertTrue(c.nota().contains("RT52 5000") && c.nota().contains("RT74 1092"), c.nota());
    }

    @Test
    void leccedenzaDellAnnoPrimaRiduceLImposta() {
        //RT111 colonna 1 300, compensati 50: restano 250, RT73 1.092 - 250 = 842
        var c = Principale_RedditiFinanziari.Calcola(2025, d("5000"), d("800"), d("300"), d("50"));
        uguali("250", c.rt15());
        uguali("842", c.rt74());
        uguali("0", c.creditoRt111());
    }

    @Test
    void leccedenzaMaggioreDellImpostaDiventaCredito() {
        //RT72 100, RT73 26, eccedenza 100: RT15 26, RT74 0, credito 74
        var c = Principale_RedditiFinanziari.Calcola(2024, d("100"), null, d("100"), null);
        uguali("26", c.rt73());
        uguali("26", c.rt15());
        uguali("0", c.rt74());
        uguali("74", c.creditoRt111());
        assertTrue(c.nota().contains("credito in RT111 col. 3 74"), c.nota());
    }

    @Test
    void leMinusvalenzeNonSuperanoIlRisultato() {
        var c = Principale_RedditiFinanziari.Calcola(2025, d("300"), d("500"), null, null);
        uguali("300", c.rt71());
        uguali("0", c.rt72());
        uguali("0", c.rt74());
    }

    @Test
    void unaPerditaNonDaImposta() {
        var c = Principale_RedditiFinanziari.Calcola(2025, d("-700"), d("100"), d("40"), null);
        uguali("0", c.rt52());
        uguali("0", c.rt71());
        uguali("0", c.rt73());
        uguali("0", c.rt74());
        uguali("40", c.creditoRt111());
        assertTrue(c.nota().contains("perdita") && c.nota().contains("registro delle minusvalenze"), c.nota());
    }

    @Test
    void leCifreSiArrotondanoAllEuro() {
        //1.000,60 -> RT52 1.001, RT73 = 260,26 -> 260
        var c = Principale_RedditiFinanziari.Calcola(2025, d("1000.60"), null, null, null);
        uguali("1001", c.rt52());
        uguali("260", c.rt73());
        //e con minusvalenze decimali: 1.001 meno 200,50 arrotondato a 201 = 800
        uguali("800", Principale_RedditiFinanziari.Calcola(2025, d("1000.60"), d("200.50"), null, null).rt72());
    }

    @Test
    void soloIlDuemilaventiquattroEIlDuemilaventicinque() {
        assertTrue(Principale_RedditiFinanziari.AnnoCalcolabile(2024) && Principale_RedditiFinanziari.AnnoCalcolabile(2025));
        for (int anno : new int[]{2022, 2023, 2026}) {
            var c = Principale_RedditiFinanziari.Calcola(anno, d("5000"), null, null, null);
            assertFalse(c.Calcolata(), String.valueOf(anno));
            assertNull(c.rt74());
            assertTrue(c.nota().contains("2024") && c.nota().contains("2025"), c.nota());
        }
        assertFalse(Principale_RedditiFinanziari.Calcola(2025, null, null, null, null).Calcolata());
    }

    @Test
    void ilUsoRegistratoDelGruppoFinanziarioVinceSullaProposta() {
        var fin = new Principale_Riporti.Minusvalenza(1, Principale_Riporti.Gruppo.FINANZIARIO, 2022, d("800"), d("800"), true, "x", "");
        var cr = new Principale_Riporti.Minusvalenza(2, Principale_Riporti.Gruppo.CRIPTO, 2023, d("3000"), d("1000"), true, "x", "");
        var proposta = Principale_Riporti.Proponi(Principale_Riporti.Gruppo.FINANZIARIO, 2025, d("5000"), List.of(fin, cr), List.of());
        uguali("800", proposta.totale());
        //senza uso registrato: la proposta
        uguali("800", Principale_RedditiFinanziari.MinusUsate(2025, proposta, List.of(fin, cr), List.of()));
        //con 300 registrati sul finanziario: 300. L'uso del cripto non conta
        var usi = List.of(new Principale_Riporti.Utilizzo(1, 1, 2025, d("300"), ""), new Principale_Riporti.Utilizzo(2, 2, 2025, d("999"), ""));
        uguali("300", Principale_RedditiFinanziari.MinusUsate(2025, proposta, List.of(fin, cr), usi));
        //un uso di un altro anno non conta
        uguali("800", Principale_RedditiFinanziari.MinusUsate(2025, proposta, List.of(fin, cr), List.of(new Principale_Riporti.Utilizzo(3, 1, 2024, d("300"), ""))));
        uguali("0", Principale_RedditiFinanziari.MinusUsate(2025, null, List.of(), List.of()));
    }
}
