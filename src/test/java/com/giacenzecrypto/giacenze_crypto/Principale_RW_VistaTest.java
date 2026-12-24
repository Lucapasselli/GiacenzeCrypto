package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale_RW_Vista.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import javax.swing.table.DefaultTableModel;
import org.junit.jupiter.api.Test;

/** Testi e conteggi della scheda <i>Valori e bollo (W/RW)</i> ({@link Principale_RW_Vista}). Dati inventati. */
class Principale_RW_VistaTest {

    /** I testi sono quelli che scrive {@code Calcoli_RW.SistemaErroriInListe}: se cambiano là, il pulsante smette di riconoscerli. */
    @Test
    void lErroreCheSiCorreggePerPrimo() {
        assertEquals(Correzione.GIACENZA_NEGATIVA, Correzione.Di("<html>Errore (Giacenza Negativa)<br>Errore (Movimento di chiusura non Classificato) <br></html>"));
        assertEquals(Correzione.APERTURA, Correzione.Di("<html>Errore (Movimento di apertura non Classificato) <br></html>"));
        assertEquals(Correzione.CHIUSURA, Correzione.Di("<html>Errore (Movimento di chiusura non Classificato) <br></html>"));
        assertEquals(Correzione.VALORE_INIZIALE, Correzione.Di("<html>Errore (Valore Iniziale non Valorizzato) <br>Errore (Valore Finale non Valorizzato) <br></html>"));
        assertEquals(Correzione.VALORE_FINALE, Correzione.Di("<html>Errore (Valore Finale non Valorizzato) <br>Bottone '<b>Scrivi il valore finale</b>' per correggere</html>"));
        assertEquals(Correzione.ALTRO, Correzione.Di("Errore : manca il cambio del 31/12"));
        assertEquals(Correzione.NESSUNA, Correzione.Di("<html></html>"));
        assertEquals(Correzione.NESSUNA, Correzione.Di("<html>Avviso (Token iniziale SCAM)<br></html>"));
        assertTrue(Scam("<html>Avviso (Token finale SCAM)<br></html>"));
        for (Correzione c : Correzione.values()) assertEquals(c != Correzione.ALTRO && c != Correzione.NESSUNA, c.Guidata(), c.name());
    }

    /** L'errore nomina il pulsante che lo corregge: rinominare il pulsante nella scheda lascerebbe un nome che non c'è più. */
    @Test
    void lErroreNominaIlPulsanteCheCE() throws Exception {
        String motore = java.nio.file.Files.readString(java.nio.file.Path.of("src/main/java/com/giacenzecrypto/giacenze_crypto/Calcoli_RW.java"));
        for (Correzione c : new Correzione[]{Correzione.VALORE_INIZIALE, Correzione.VALORE_FINALE}) {
            assertTrue(motore.contains("Bottone '<b>" + c.pulsante + "</b>' per correggere"), c.name());
        }
    }

    @Test
    void ilRigoSiChiamaColNomeDelWallet() {
        assertEquals("Kraken", NomeRigo("03 ( Kraken )"));
        assertEquals("Kraken, dal 01/07/2025 al 31/12/2025", NomeRigo("03 ( Kraken ) [2025-07-01 / 2025-12-31]"));
        assertEquals("Kraken, dal 01/07 al 31/12", NomeRigoBreve("03 ( Kraken ) [2025-07-01 / 2025-12-31]"));
        assertEquals("Conto (vecchio)", NomeRigo("07 ( Conto (vecchio) )"));
        assertEquals("OKX", NomeRigo("05 ( OKX ) - derivati (codice 9)"));
        assertEquals("09 ( null )", NomeRigo("09 ( null )"), "senza alias resta il numero");
        assertEquals("Kraken", NomeGruppo("03 ( Kraken ) [2025-07-01 / 2025-12-31]"));
        assertEquals("", NomeGruppo(""));
        assertEquals("Cripto-attività", CheCosa("CRYPTO"));
        assertEquals("Derivati", CheCosa(Principale.NATURA_DERIVATI));
        assertEquals("Liquidità", CheCosa("FIAT"));
    }

    @Test
    void ilPeriodoSiLeggeInItaliano() {
        assertEquals("dall'11/07/2025 al 31/12/2025", Periodo("2025-07-11 14:02", "2025-12-31 23:59"));
        assertEquals("dal 01/01/2025 all'08/03/2025", Periodo("2025-01-01 00:00", "2025-03-08 10:00"));
    }

    private static DefaultTableModel righi(Object[]... r) {
        return new DefaultTableModel(r, new String[10]);
    }

    private static Object[] rigo(String iniziale, String finale, String errori, String imposta, String bollo, String natura) {
        return new Object[] {"01 ( X )", iniziale, finale, "365", errori, imposta, "Wallet 01|" + natura + "|", bollo, natura, ""};
    }

    @Test
    void iTotaliSonoQuelliDelleSoleCripto() {
        Totali t = Totali(righi(rigo("100.00", "200.00", "", "0.40", "NO", "CRYPTO"), rigo("50.00", "60.00", "ERRORI", "0.12", "SI", "CRYPTO"),
                rigo("1000.00", "900.00", "", "34.20", "NO", "FIAT"), rigo("10.00", "20.00", "ERRORI", "0.04", "NO", Principale.NATURA_DERIVATI)));
        assertEquals(new BigDecimal("150.00"), t.iniziale());
        assertEquals(new BigDecimal("260.00"), t.finale());
        assertEquals(new BigDecimal("0.40"), t.bollo(), "il bollo già pagato non si paga di nuovo");
        assertEquals(new BigDecimal("34.24"), t.ivafe());
        assertTrue(t.conIvafe());
        assertEquals(2, t.APosto());
        assertEquals("2 da sistemare, i valori e l'imposta possono cambiare", t.TestoStato());
        assertFalse(Totali(righi(rigo("1", "1", "", "0", "NO", "CRYPTO"))).conIvafe());
        assertEquals("Tutti i righi sono a posto", Totali(righi(rigo("1", "1", "", "0", "NO", "CRYPTO"))).TestoStato());
        assertEquals("", Totali(righi()).TestoStato());
    }

    @Test
    void lErroreDelRigoLoDecideIlCalcolo() {
        String[] buona = new String[18], rotta = new String[18];
        Arrays.fill(buona, "");
        Arrays.fill(rotta, "");
        rotta[D_ERRORE] = "Errore (Giacenza Negativa)";
        assertEquals(1, RigheConErrore(List.of(buona, rotta)));
        assertEquals("A posto", StatoRigo(false, 3));
        assertEquals("1 da sistemare", StatoRigo(true, 1));
        assertEquals("Da sistemare", StatoRigo(true, 0));
    }

    @Test
    void quantitaEGambe() {
        assertEquals("1.500", Quantita("1500.00"));
        assertEquals("0,00000025", Quantita("2.5E-7"));
        assertEquals("0", Quantita("0E-10"));
        assertEquals("", Quantita(null));
        assertEquals("LONG", Quantita("LONG"));
        assertEquals("-180 DOT", Gamba("-180 DOT (Crypto)"));
        assertEquals("760 EUR", Gamba("760 EUR (FIAT)"));
        assertEquals("", Gamba("  ()"));
        assertEquals("0,5 TOKEN (0x12)", Gamba("0.5 TOKEN (0x12)"));
        assertEquals("Vendita crypto", Tipo("VENDITA CRYPTO"));
        assertEquals("Deposito crypto (a costo zero)", Tipo("DEPOSITO CRYPTO (a costo zero)"));
        assertEquals("Giacenza Fine Anno", Tipo("Giacenza Fine Anno"));
        assertTrue(Modificabile("0.5"));
        assertFalse(Modificabile("") || Modificabile("0") || Modificabile("LONG"));
    }

    @Test
    void ilTestoDegliErroriSenzaHtml() {
        assertEquals("Errore (A)\nErrore (B)", TestoErrore("<html>Errore (A) <br><br>Errore (<b>B</b>)<br></html>"));
        assertEquals("", TestoErrore(null));
    }
}
