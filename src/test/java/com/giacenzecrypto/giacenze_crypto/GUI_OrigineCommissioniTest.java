package com.giacenzecrypto.giacenze_crypto;

import java.awt.Component;
import java.awt.Container;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.swing.AbstractButton;
import javax.swing.JLabel;
import javax.swing.text.JTextComponent;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static com.giacenzecrypto.giacenze_crypto.GUI_OrigineCommissioni.Vista.ORIGINE;
import static com.giacenzecrypto.giacenze_crypto.GUI_OrigineCommissioni.Vista.PERCORSO;
import static com.giacenzecrypto.giacenze_crypto.Principale.MappaCryptoWallet;
import static org.junit.jupiter.api.Assertions.*;

/** La finestra {@link GUI_OrigineCommissioni}, costruita senza schermo su movimenti inventati. */
class GUI_OrigineCommissioniTest {

    @TempDir
    static Path tempDir;
    private static String[] acquisto, commissione, vendita, sola, inCripto;

    @BeforeAll
    static void apre() {
        VarStatiche.setWorkingDirectory(tempDir + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
        VarCondivise.CompilaMappaChain();
        MappaCryptoWallet.clear();
        acquisto = riga("1", "AC", "2021-01-10", "EUR", "-1000", "AAA", "4", "1000.00", "a");
        commissione = riga("2", "CM", "2021-01-10", "EUR", "-10", "", "", "10.00", "a");
        vendita = riga("3", "VC", "2022-03-10", "AAA", "-1", "EUR", "500", "500.00", "v");
        riga("4", "CM", "2022-03-10", "EUR", "-3", "", "", "3.00", "v");
        sola = riga("5", "CM", "2022-04-10", "EUR", "-1", "", "", "1.00", "");
        riga("6", "VC", "2022-05-10", "AAA", "-1", "EUR", "500", "500.00", "w");
        inCripto = riga("7", "CM", "2022-05-10", "AAA", "-0.5", "", "", "250.00", "w");
        DatabaseH2.Pers_Opzioni_Scrivi(DeduzioneCommissioni.OPZIONE, DeduzioneCommissioni.SEMPRE);
        Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
    }

    @AfterAll
    static void chiude() throws Exception {
        MappaCryptoWallet.clear();
        DatabaseH2.Pers_Opzioni_Scrivi(DeduzioneCommissioni.OPZIONE, DeduzioneCommissioni.MAI);
        Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    private static String[] riga(String n, String cat, String giorno, String esce, String qtaE, String entra, String qtaI, String euro, String chiave) {
        String[] m = new String[Importazioni.ColonneTabella];
        Arrays.fill(m, "");
        m[0] = giorno.replace("-", "") + "100000_" + n + "_1_1_" + cat;
        m[1] = giorno + " 10:00";
        m[3] = "Uno";
        m[5] = cat.equals("CM") ? "COMMISSIONI" : cat.equals("AC") ? "ACQUISTO CRYPTO" : "VENDITA CRYPTO";
        m[8] = esce;
        m[9] = esce.equals("EUR") ? "FIAT" : "Crypto";
        m[10] = qtaE;
        m[11] = entra;
        m[12] = entra.isEmpty() ? "" : entra.equals("EUR") ? "FIAT" : "Crypto";
        m[13] = qtaI;
        m[15] = euro;
        m[22] = "A";
        m[32] = "SI";
        m[CommissioniCollegate.CAMPO] = chiave;
        MappaCryptoWallet.put(m[0], m);
        return m;
    }

    private static String testo(Component c) {
        StringBuilder s = new StringBuilder();
        if (c instanceof JLabel l) s.append(l.getText()).append('\n');
        else if (c instanceof JTextComponent t) s.append(t.getText()).append('\n');
        else if (c instanceof AbstractButton b) s.append(b.getText()).append('\n');
        if (c instanceof Container k) for (Component x : k.getComponents()) s.append(testo(x));
        return s.toString();
    }

    @Test
    void unaVendita() {
        assertTrue(ORIGINE.Serve(vendita) && PERCORSO.Serve(commissione));
        assertFalse(PERCORSO.Serve(vendita) || ORIGINE.Serve(commissione));
        assertFalse(ORIGINE.Serve(acquisto) || PERCORSO.Serve(acquisto), "si dedurrà quando si vende");
        //pagata in cripto è anche una vendita di quella cripto, che porta con sé la commissione del suo acquisto
        assertTrue(ORIGINE.Serve(inCripto) && PERCORSO.Serve(inCripto));
        List<String> aperte = new ArrayList<>();
        GUI_OrigineCommissioni.Pannello p = new GUI_OrigineCommissioni.Pannello(ORIGINE, vendita, aperte::add, () -> { });
        String t = testo(p);
        for (String x : List.of("Tolte dalla plusvalenza", "5,50 €", "Pagate per questa operazione", "3,00 €", "Arrivate con la moneta", "2,50 €")) assertTrue(t.contains(x), x + " in\n" + t);
        assertEquals(2, p.tabella.getRowCount());
        assertEquals("Acquisto di AAA", p.tabella.getValueAt(1, 1));
        assertFalse(p.segui.isEnabled());
        p.tabella.setRowSelectionInterval(1, 1);
        p.segui.doClick(0);
        assertEquals(List.of(commissione[0]), aperte);
    }

    @Test
    void unaCommissione() {
        GUI_OrigineCommissioni.Pannello p = new GUI_OrigineCommissioni.Pannello(PERCORSO, commissione, x -> { }, () -> { });
        String t = testo(p);
        for (String x : List.of("Pagata per acquisto di AAA", "10,00 €", "Già dedotta", "6,25 €", "Ancora con la moneta", "3,75 €")) assertTrue(t.contains(x), x + " in\n" + t);
        assertEquals(4, p.tabella.getRowCount());
        assertEquals("Restano 1,5 AAA, dall'acquisto", p.tabella.getValueAt(3, 1));
        assertTrue(testo(new GUI_OrigineCommissioni.Pannello(PERCORSO, sola, x -> { }, () -> { })).contains("Non è collegata a nessuna operazione."));
    }

    /** Se le commissioni non generano plusvalenza si deduce il loro costo: le colonne e la nota lo dicono, e gli importi restano al centesimo. */
    @Test
    void alCosto() {
        DatabaseH2.Pers_Opzioni_Scrivi("Plusvalenze_NoPlusvalenzeCommissioni", "SI");
        try {
            Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
            GUI_OrigineCommissioni.Pannello p = new GUI_OrigineCommissioni.Pannello(ORIGINE, vendita, x -> { }, () -> { });
            assertEquals("Costo", p.tabella.getColumnName(4));
            for (int r = 0; r < p.tabella.getRowCount(); r++) assertTrue(((java.math.BigDecimal) p.tabella.getModel().getValueAt(r, 4)).scale() <= 2);
            assertTrue(testo(p).contains("si deduce quello che ti è costata la moneta usata per pagarle"));
            assertFalse(ORIGINE.Serve(inCripto), "non è più una vendita, e quello che portava è nel suo costo");
            assertTrue(testo(new GUI_OrigineCommissioni.Pannello(PERCORSO, commissione, x -> { }, () -> { })).contains("Costo, per acquisto di AAA"));
        } finally {
            DatabaseH2.Pers_Opzioni_Scrivi("Plusvalenze_NoPlusvalenzeCommissioni", "NO");
            Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        }
    }
}
