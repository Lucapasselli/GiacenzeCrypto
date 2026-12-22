package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link Principale_Ravvedimento}: sanzione ridotta e interessi del versamento tardivo, con importi inventati. Ogni percentuale è
 * quella della scheda ufficiale dell'Agenzia delle entrate sul ravvedimento e dei testi vigenti dell'art. 13 dei d.lgs. 471 e 472
 * del 1997 (dal 2027 artt. 38 e 14 del testo unico delle sanzioni).
 */
class Principale_RavvedimentoTest {

    private static final BigDecimal MILLE = new BigDecimal("1000");
    private static final LocalDate SCADENZA = LocalDate.of(2026, 6, 30);
    private static final LocalDate SCADENZA_VECCHIA = LocalDate.of(2024, 7, 1);

    private static Principale_Ravvedimento.Calcolo calcola(LocalDate scadenza, LocalDate pagamento) {
        return Principale_Ravvedimento.Calcola(MILLE, scadenza, pagamento);
    }

    private static void uguali(String atteso, BigDecimal trovato) {
        assertEquals(0, new BigDecimal(atteso).compareTo(trovato), "atteso " + atteso + " ma è " + trovato);
    }

    @Test
    void iCodiciSonoQuelliDellaTabellaUfficiale() {
        assertEquals("8945", Principale_Ravvedimento.CODICE_SANZIONE);
        assertEquals("1945", Principale_Ravvedimento.CODICE_INTERESSI);
    }

    // ---- violazioni dal 1° settembre 2024: sanzione 25%

    @Test
    void primoGiornoDiRitardoSprint() {
        var c = calcola(SCADENZA, SCADENZA.plusDays(1));
        assertEquals(1, c.giorni());
        uguali("0.83", c.sanzione());   // 1000 x 0,0833%
        uguali("0.04", c.interessi());  // 1000 x 1,6% x 1 / 36500
    }

    @Test
    void sprintAlQuattordicesimoGiorno() {
        var c = calcola(SCADENZA, SCADENZA.plusDays(14));
        uguali("11.67", c.sanzione());  // 1000 x 14 / 1200
        uguali("0.61", c.interessi());
        assertTrue(c.fascia().contains("fino a 14 giorni"));
    }

    @Test
    void daQuindiciATrentaGiorniUnDecimoDelDodiciEMezzo() {
        for (int g : new int[]{15, 30}) {
            var c = calcola(SCADENZA, SCADENZA.plusDays(g));
            uguali("12.50", c.sanzione());
        }
        uguali("1.32", calcola(SCADENZA, SCADENZA.plusDays(30)).interessi());
    }

    @Test
    void daTrentunoANovantaGiorniUnNonoDelDodiciEMezzo() {
        uguali("13.89", calcola(SCADENZA, SCADENZA.plusDays(31)).sanzione());
        var c = calcola(SCADENZA, SCADENZA.plusDays(90));
        uguali("13.89", c.sanzione());
        uguali("3.95", c.interessi());
    }

    @Test
    void daNovantunoGiorniAlTermineDellaDichiarazioneUnOttavoDelVentiCinque() {
        uguali("31.25", calcola(SCADENZA, SCADENZA.plusDays(91)).sanzione());
        var c = calcola(SCADENZA, SCADENZA.plusYears(1));
        uguali("31.25", c.sanzione());
        //184 giorni del 2026 all'1,6% e 181 del 2027 al 3,4%: 1000 x (294,4 + 615,4) / 36500
        uguali("24.93", c.interessi());
    }

    /**
     * Il confine fra un ottavo e un settimo è il termine della dichiarazione dell'anno della violazione, non un anno dalla scadenza
     * (art. 13, comma 1, lettere b e b-bis del d.lgs. 472/1997).
     */
    @Test
    void dopoIlTermineDellaDichiarazioneDellAnnoDellaViolazioneUnSettimo() {
        //violazione del 30/06/2026: la dichiarazione dei redditi 2026 scade il 31/10/2027, domenica, e il 1° novembre è festa
        assertEquals(LocalDate.of(2027, 11, 2), Principale_Ravvedimento.TermineDichiarazione(2026));
        uguali("31.25", calcola(SCADENZA, SCADENZA.plusYears(1).plusDays(1)).sanzione());
        uguali("31.25", calcola(SCADENZA, LocalDate.of(2027, 11, 2)).sanzione());
        uguali("35.71", calcola(SCADENZA, LocalDate.of(2027, 11, 3)).sanzione());
        //per l'acconto di novembre il termine arriva prima di un anno
        LocalDate novembre = LocalDate.of(2026, 11, 30);
        uguali("31.25", calcola(novembre, LocalDate.of(2027, 11, 2)).sanzione());
        var c = calcola(novembre, LocalDate.of(2027, 11, 3));
        assertTrue(c.giorni() < 365);
        uguali("35.71", c.sanzione());
    }

    @Test
    void ilTermineDellaDichiarazioneSlittaSeFestivo() {
        assertEquals(LocalDate.of(2025, 10, 31), Principale_Ravvedimento.TermineDichiarazione(2024), "venerdì");
        assertEquals(LocalDate.of(2026, 11, 2), Principale_Ravvedimento.TermineDichiarazione(2025), "sabato, poi domenica 1° novembre");
    }

    // ---- violazioni prima del 1° settembre 2024: sanzione 30%

    @Test
    void regimePrecedenteDalPrimoSettembre2024() {
        uguali("5.00", calcola(SCADENZA_VECCHIA, SCADENZA_VECCHIA.plusDays(5)).sanzione());      // 0,1% al giorno
        uguali("15.00", calcola(SCADENZA_VECCHIA, SCADENZA_VECCHIA.plusDays(20)).sanzione());    // 1,5%
        uguali("16.67", calcola(SCADENZA_VECCHIA, SCADENZA_VECCHIA.plusDays(60)).sanzione());    // 1,67%
        uguali("37.50", calcola(SCADENZA_VECCHIA, SCADENZA_VECCHIA.plusDays(200)).sanzione());   // 3,75%
        //violazione del 2024: 1/8 fino al termine della dichiarazione del 2024, 1/7 fino a quello del 2025, poi 1/6
        uguali("37.50", calcola(SCADENZA_VECCHIA, LocalDate.of(2025, 10, 31)).sanzione());
        uguali("42.86", calcola(SCADENZA_VECCHIA, LocalDate.of(2025, 11, 1)).sanzione());        // 4,29%
        uguali("42.86", calcola(SCADENZA_VECCHIA, LocalDate.of(2026, 11, 2)).sanzione());
        uguali("50.00", calcola(SCADENZA_VECCHIA, LocalDate.of(2026, 11, 3)).sanzione());        // 5%
    }

    @Test
    void ilConfineDellaRiformaESullaDataDellaViolazione() {
        //scadenza al 31 agosto 2024: regime vecchio, 1 giorno = 0,1%
        uguali("1.00", calcola(LocalDate.of(2024, 8, 31), LocalDate.of(2024, 9, 1)).sanzione());
        //scadenza al 1° settembre 2024: regime nuovo, 1 giorno = 0,0833%
        uguali("0.83", calcola(LocalDate.of(2024, 9, 1), LocalDate.of(2024, 9, 2)).sanzione());
    }

    // ---- interessi

    @Test
    void gliInteressiUsanoIlTassoDiOgniAnno() {
        //un giorno nel 2026 (31/12) all'1,6% e cinque nel 2027 al 3,4%: 1000 x (1,6 + 17) / 36500
        var c = calcola(LocalDate.of(2026, 12, 30), LocalDate.of(2027, 1, 5));
        assertEquals(6, c.giorni());
        uguali("0.51", c.interessi());
    }

    @Test
    void gliInteressiDelPrimoGiornoDelNuovoAnno() {
        //scadenza 31/12/2026, pagamento 1/1/2027: l'unico giorno di ritardo è del 2027, al 3,4%
        uguali("0.09", calcola(LocalDate.of(2026, 12, 31), LocalDate.of(2027, 1, 1)).interessi()); // 1000 x 3,4 / 36500 = 0,0932
    }

    @Test
    void iTassiLegaliDellaTabellaDellAgenzia() {
        //un anno intero di 365 giorni a tasso: il tasso in percentuale dell'imposta
        uguali("20.00", Principale_Ravvedimento.Interessi(MILLE, LocalDate.of(2024, 12, 31), LocalDate.of(2025, 12, 31)));
        uguali("16.00", Principale_Ravvedimento.Interessi(MILLE, LocalDate.of(2025, 12, 31), LocalDate.of(2026, 12, 31)));
        uguali("34.00", Principale_Ravvedimento.Interessi(MILLE, LocalDate.of(2026, 12, 31), LocalDate.of(2027, 12, 31)));
    }

    @Test
    void ilTotaleSommaImpostaSanzioneEInteressi() {
        var c = calcola(SCADENZA, SCADENZA.plusDays(30));
        uguali("1013.82", c.totale()); // 1000 + 12,50 + 1,32
    }

    @Test
    void importoPiuGrande() {
        var c = Principale_Ravvedimento.Calcola(new BigDecimal("2345.67"), SCADENZA, SCADENZA.plusDays(20));
        //2345,67 / 80 = 29,32; 2345,67 x 1,6 x 20 / 36500 = 2,06
        uguali("29.32", c.sanzione());
        uguali("2.06", c.interessi());
    }

    // ---- errori

    @Test
    void versamentoNeiTerminiNonHaRavvedimento() {
        assertThrows(IllegalArgumentException.class, () -> calcola(SCADENZA, SCADENZA));
        assertThrows(IllegalArgumentException.class, () -> calcola(SCADENZA, SCADENZA.minusDays(1)));
    }

    @Test
    void unaViolazionePrimaDel2024NonSiCalcola() {
        assertThrows(IllegalArgumentException.class, () -> calcola(LocalDate.of(2023, 6, 30), LocalDate.of(2026, 1, 10)));
    }

    @Test
    void impostaNonPositivaONulla() {
        assertThrows(IllegalArgumentException.class, () -> Principale_Ravvedimento.Calcola(BigDecimal.ZERO, SCADENZA, SCADENZA.plusDays(3)));
        assertThrows(IllegalArgumentException.class, () -> Principale_Ravvedimento.Calcola(null, SCADENZA, SCADENZA.plusDays(3)));
    }

    @Test
    void unAnnoSenzaTassoLegaleNonSiInventa() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> calcola(LocalDate.of(2027, 12, 30), LocalDate.of(2028, 1, 10)));
        assertTrue(e.getMessage().contains("2028"), e.getMessage());
        assertEquals(2027, Principale_Ravvedimento.UltimoAnnoConTasso());
    }
}
