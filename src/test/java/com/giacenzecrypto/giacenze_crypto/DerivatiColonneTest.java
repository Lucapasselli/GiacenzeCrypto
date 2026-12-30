package com.giacenzecrypto.giacenze_crypto;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Le colonne "Derivato" e "PnL Derivati in Euro" della tabella dei movimenti e il totale che accompagna l'etichetta delle righe. */
class DerivatiColonneTest {

    private static String[] riga(String tipo, String risultato) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[Derivati.CAMPO] = tipo;
        v[Derivati.CAMPO_RISULTATO] = risultato;
        return v;
    }

    @Test
    void lColonnaDerivatoELMarcatoreEQuellaDelRisultatoELEuroConDueDecimali() {
        assertEquals("FUNDING", Derivati.ColonnaDerivato(riga("FUNDING", "")));
        assertEquals("", Derivati.ColonnaDerivato(riga("", "")));
        assertEquals("-0.06", Derivati.ColonnaRisultato(riga("CONTRATTO", "-0.0625")));
        assertEquals("4500.00", Derivati.ColonnaRisultato(riga("CONTRATTO", "4500")));
        assertEquals("", Derivati.ColonnaRisultato(riga("PNL", "")));
        assertEquals("", Derivati.ColonnaRisultato(riga("", "non un numero")));
    }

    private static String[] rigaNatura(String tipo, String uscita, String entrata, String campo18, String wallet) {
        String[] v = riga(tipo, "");
        v[4] = wallet;
        v[8] = uscita;
        v[11] = entrata;
        v[18] = campo18;
        return v;
    }

    @Test
    void laNaturaDiceCosaEUnMovimentoDiDerivatiAlDiLaDelSuffissoDellID() {
        assertEquals("Derivati: PnL incassato", Derivati.Natura(rigaNatura("PNL", "", "USDT", "DDV - ACCREDITO DA DERIVATI", "Derivati")));
        assertEquals("Derivati: PnL pagato", Derivati.Natura(rigaNatura("PNL", "USDT", "", "PDV - ADDEBITO PER DERIVATI", "Derivati")));
        assertEquals("Derivati: funding incassato", Derivati.Natura(rigaNatura("FUNDING", "", "USDT", "DDV - ACCREDITO DA DERIVATI", "Derivati")));
        assertEquals("Derivati: funding pagato", Derivati.Natura(rigaNatura("FUNDING", "USDT", "", "PDV - ADDEBITO PER DERIVATI", "Derivati")));
        assertEquals("Derivati: commissione", Derivati.Natura(rigaNatura("COMMISSIONE", "USDT", "", "PDV - ADDEBITO PER DERIVATI", "Derivati")));
        assertEquals("Derivati: PnL da classificare", Derivati.Natura(rigaNatura("PNL", "", "USDT", "", "Derivati")));
        assertEquals("Derivati: apertura contratto", Derivati.Natura(rigaNatura("CONTRATTO", "", "DERIV.X.LONG", "DCZ - APERTURA CONTRATTO DERIVATO", "Derivati")));
        assertEquals("Derivati: chiusura contratto", Derivati.Natura(rigaNatura("CONTRATTO", "DERIV.X.LONG", "", "PWN - CHIUSURA CONTRATTO DERIVATO", "Derivati")));
        assertEquals("Dual Investment", Derivati.Natura(rigaNatura("DUAL", "", "BTC", "", "Principale")));
        assertEquals("", Derivati.Natura(rigaNatura("", "", "BTC", "", "Principale")));
    }

    @Test
    void ilMargineVersatoERientratoSiLeggeDallaGamba() {
        assertEquals("Derivati: margine versato", Derivati.Natura(rigaNatura("MARGINE", "USDT", "", "", "Principale")));
        assertEquals("Derivati: margine versato", Derivati.Natura(rigaNatura("MARGINE", "", "USDT", "", "Derivati")));
        assertEquals("Derivati: margine rientrato", Derivati.Natura(rigaNatura("MARGINE", "USDT", "", "", "Derivati")));
        assertEquals("Derivati: margine rientrato", Derivati.Natura(rigaNatura("MARGINE", "", "USDT", "", "Principale")));
    }

    @Test
    void ilTotaleSommaSoloIRisultatiPresentiEDiceQuantiSono() {
        List<String[]> righe = List.of(riga("CONTRATTO", "4500.00"), riga("PNL", "0.00"), riga("COMMISSIONE", "-1.90"),
                riga("MARGINE", ""), riga("", ""));
        Object[] t = Derivati.TotaleRisultato(righe);
        assertEquals(0, new java.math.BigDecimal("4498.10").compareTo((java.math.BigDecimal) t[0]));
        assertEquals(3, t[1]);
    }

    @Test
    void senzaNessunRisultatoLaSommaENulla() {
        assertNull(Derivati.TotaleRisultato(List.of(riga("MARGINE", ""), riga("", "")))[0]);
        assertNull(Derivati.TotaleRisultato(null)[0]);
    }

    @Test
    void ilLayoutDellaTabellaConosceLeDueColonneNuove() {
        //45 = PnL Crypto e Derivati, 46 = Corrispettivo fiscale dei prestiti (Prestiti, 03/12/2026), 47 = Da sistemare (25/12/2026), 48 = Commissioni (29/12/2026)
        assertEquals(47, LayoutColonneMovimenti.COLONNA_DA_SISTEMARE);
        assertEquals(48, LayoutColonneMovimenti.COLONNA_MASSIMA);
        assertEquals(LayoutColonneMovimenti.COLONNA_MASSIMA, LayoutColonneMovimenti.COLONNA_COMMISSIONI);
        //il dettaglio di Giacenze a data ripete le colonne dei movimenti tranne le commissioni, che là hanno la loro riga
        assertEquals(LayoutColonneMovimenti.COLONNA_DA_SISTEMARE + 1 + Principale_GiacenzeaData.DETTAGLIO_INIZIO_MOVIMENTI, Principale_GiacenzeaData.DETTAGLIO_COLONNE);
    }

    private static String[] rigaPnL(String plusvalenza, String risultato) {
        String[] v = riga("CONTRATTO", risultato);
        v[19] = plusvalenza;
        return v;
    }

    @Test
    void laColonnaIbridaSommaIlPnLCryptoEQuelloDeiDerivatiEUnCampoVuotoValeZero() {
        assertEquals("125.50", Derivati.ColonnaPnLTotale(rigaPnL("100.25", "25.25")));
        assertEquals("-75.00", Derivati.ColonnaPnLTotale(rigaPnL("25", "-100")));
        assertEquals("100.00", Derivati.ColonnaPnLTotale(rigaPnL("100", "")));
        assertEquals("-40.00", Derivati.ColonnaPnLTotale(rigaPnL("", "-40")));
        assertEquals("", Derivati.ColonnaPnLTotale(rigaPnL("", "")));
        assertEquals("0.00", Derivati.ColonnaPnLTotale(rigaPnL("0", "")));
    }

    @Test
    void laColonnaIbridaNonScriveNelMovimento() {
        String[] v = rigaPnL("10", "5");
        Derivati.ColonnaPnLTotale(v);
        assertEquals("10", v[19]);
        assertEquals("5", v[Derivati.CAMPO_RISULTATO]);
    }

    @Test
    void ilPnLDeiDerivatiEInVistaDiDefaultEUnLayoutSalvatoLoRiceveUnaVolta() {
        assertTrue(LayoutColonneMovimenti.predefinito().ordine().contains(44));
        assertFalse(LayoutColonneMovimenti.predefinito().ordine().contains(45));
        LayoutColonneMovimenti vecchio = new LayoutColonneMovimenti(List.of(1, 3, 19, 15), java.util.Map.of());
        assertEquals(List.of(1, 3, 19, 44, 15), vecchio.conColonna(44, 19).ordine());
        //Gia' presente: non si sposta
        assertEquals(List.of(44, 1, 19), new LayoutColonneMovimenti(List.of(44, 1, 19), java.util.Map.of()).conColonna(44, 19).ordine());
        //Senza la colonna di riferimento in vista va in coda
        assertEquals(List.of(1, 3, 44), new LayoutColonneMovimenti(List.of(1, 3), java.util.Map.of()).conColonna(44, 19).ordine());
    }
}
