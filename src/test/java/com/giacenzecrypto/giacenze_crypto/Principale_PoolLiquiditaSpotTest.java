package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Le posizioni aperte della sezione Pool di liquidità a prezzi di adesso ({@link Principale_PoolLiquidita#ValutaAdesso}): <b>tutto o niente per
 * posizione</b>. Se ogni moneta ha un prezzo di adesso (o personalizzato) la posizione intera è di adesso, se anche una sola non ce l'ha tutta
 * la posizione è sul prezzo salvato e il dettaglio lo dice, mai due insiemi di prezzi nella stessa posizione. Le chiuse non cambiano.
 */
class Principale_PoolLiquiditaSpotTest {

    @TempDir
    static Path tempDir;

    private static final String LP_ADDR = "0x3333333333333333333333333333333333333333";
    private static final long MARCATORE = FunzioniDate.ConvertiDatainLongMinuto("2026-12-12 00:00");
    private static final long ADESSO = FunzioniDate.ConvertiDatainLongMinuto("2026-12-12 15:30");

    @BeforeAll
    static void apre() {
        VarStatiche.setWorkingDirectory(tempDir.toString() + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
        VarCondivise.CompilaMappaChain();
        VarCondivise.CompilaMappaRetiSupportate();
    }

    @AfterAll
    static void chiude() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    private static PrezziIstantanei.Istantanea istantanea(boolean conLp) {
        Map<String, BigDecimal> indirizzi = conLp ? Map.of(PrezziIstantanei.ChiaveIndirizzo(LP_ADDR, "ARB"), new BigDecimal("20")) : Map.of();
        return new PrezziIstantanei.Istantanea(ADESSO, Map.of("CRO", new BigDecimal("2")), indirizzi);
    }

    /** Una posizione LP aperta: 4 quote del token LP, versati 50 CRO, ritirati 10 CRO. */
    private static Principale_PoolLiquidita.Posizione posizione(boolean aperta) {
        Principale_PoolLiquidita.Posizione p = new Principale_PoolLiquidita.Posizione(Principale_PoolLiquidita.Tipo.LP, "TEST-LP|" + LP_ADDR, 1,
                "TEST-LP", "Test LPs", LP_ADDR, "ARB");
        p.Aperta = aperta;
        p.Quantita = new BigDecimal("4");
        Principale_PoolLiquidita.Token cro = new Principale_PoolLiquidita.Token("CRO", "Crypto", "", "");
        cro.Qta = new BigDecimal("50");
        p.TokenVersati.put(cro.Chiave(), cro);
        Principale_PoolLiquidita.Token croR = new Principale_PoolLiquidita.Token("CRO", "Crypto", "", "");
        croR.Qta = new BigDecimal("10");
        p.TokenRitirati.put(croR.Chiave(), croR);
        return p;
    }

    /** Il prezzo salvato: 1,5 euro per CRO e 18 per quota LP. */
    private static final Principale_PoolLiquidita.Prezzatore SALVATO = (m, ist) -> m.Moneta.equals("CRO")
            ? new BigDecimal("1.5").multiply(new BigDecimal(m.Qta)) : new BigDecimal("18").multiply(new BigDecimal(m.Qta));

    @Test
    void conUnPrezzoDiAdessoPerOgniMonetaLaPosizioneEDiAdesso() {
        Principale_PoolLiquidita.Posizione p = posizione(true);
        Principale_PoolLiquidita.ValutaAdesso(p, SALVATO, istantanea(true), MARCATORE, ADESSO);
        assertTrue(p.Valutata);
        assertEquals(0, new BigDecimal("80").compareTo(p.ValoreAttuale), "4 quote a 20 di adesso");
        assertEquals(0, new BigDecimal("100").compareTo(p.ValoreTenuti), "50 CRO a 2 di adesso");
        assertEquals(0, new BigDecimal("20").compareTo(p.ValoreRitiratiFine), "10 CRO a 2");
        assertTrue(p.PrezziUsati.startsWith("Prezzi di adesso, alle "), p.PrezziUsati);
        assertTrue(p.NotaValutazione.isEmpty());
    }

    @Test
    void seUnaMonetaNonHaLoSpotTuttaLaPosizioneRipiegaSulPrezzoSalvato() {
        Principale_PoolLiquidita.Posizione p = posizione(true);
        Principale_PoolLiquidita.ValutaAdesso(p, SALVATO, istantanea(false), MARCATORE, ADESSO);
        assertEquals(0, new BigDecimal("72").compareTo(p.ValoreAttuale), "4 quote a 18 salvato");
        assertEquals(0, new BigDecimal("75").compareTo(p.ValoreTenuti),
                "anche i CRO, che lo spot avrebbe a 2, restano a 1,5: nella stessa posizione non si mescolano due insiemi di prezzi");
        assertEquals(0, new BigDecimal("15").compareTo(p.ValoreRitiratiFine));
        assertTrue(p.PrezziUsati.startsWith("Senza un prezzo di adesso per TEST-LP"), p.PrezziUsati);
        assertTrue(p.PrezziUsati.contains("l'ultimo prezzo salvato"), p.PrezziUsati);
        assertTrue(p.NotaValutazione.isEmpty(), "con il prezzo salvato non manca niente");
    }

    @Test
    void conUnaPosizioneChiusaNonSiUsaLoSpot() {
        Principale_PoolLiquidita.Posizione p = posizione(false);
        p.Chiusura = "2026-06-01 10:00";
        Principale_PoolLiquidita.ValutaAdesso(p, SALVATO, istantanea(true), MARCATORE, ADESSO);
        assertEquals(0, new BigDecimal("75").compareTo(p.ValoreTenuti), "una chiusa e' valutata come prima");
        assertTrue(p.PrezziUsati.isEmpty());
    }

    @Test
    void senzaIstantaneaEComePrima() {
        Principale_PoolLiquidita.Posizione p = posizione(true);
        Principale_PoolLiquidita.ValutaAdesso(p, SALVATO, null, MARCATORE, ADESSO);
        assertEquals(0, new BigDecimal("72").compareTo(p.ValoreAttuale));
        assertTrue(p.PrezziUsati.isEmpty(), "senza rete niente cambia, nemmeno una dicitura");
    }

    @Test
    void leMoneteDaScaricareSonoQuelleDelleSoleAperte() {
        Principale_PoolLiquidita.Posizione aperta = posizione(true);
        Principale_PoolLiquidita.Posizione chiusa = posizione(false);
        assertEquals(2, Principale_PoolLiquidita.MoneteDelleAperte(List.of(aperta, chiusa)).size(), "CRO e il token LP, una volta sola");
        assertTrue(Principale_PoolLiquidita.MoneteDelleAperte(List.of(chiusa)).isEmpty());
    }
}
