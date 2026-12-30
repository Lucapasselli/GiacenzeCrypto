package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import org.junit.jupiter.api.Test;

/** I numeri delle tabelle di <i>Giacenze a data</i> in formato italiano ({@link FormatoNumeri}). Dati inventati. */
class FormatoNumeriTest {

    @Test
    void importi_puntoPerLeMigliaia_virgolaPerIDecimali_almenoDueDecimali() {
        assertEquals("8.159,53", FormatoNumeri.Formatta("8159.53", FormatoNumeri.Tipo.EURO));
        assertEquals("4.706,10", FormatoNumeri.Formatta("4706.1", FormatoNumeri.Tipo.EURO));
        assertEquals("0,00", FormatoNumeri.Formatta("0", FormatoNumeri.Tipo.EURO));
        assertEquals("0,00", FormatoNumeri.Formatta("0.0", FormatoNumeri.Tipo.EURO));
        assertEquals("100,00", FormatoNumeri.Formatta("100", FormatoNumeri.Tipo.EURO));
        assertEquals("-20,50", FormatoNumeri.Formatta("-20.5", FormatoNumeri.Tipo.EURO));
        assertEquals("42.821,656", FormatoNumeri.Formatta("42821.656", FormatoNumeri.Tipo.EURO), "i decimali in più si tengono");
        assertEquals("0,84725396", FormatoNumeri.Formatta("0.84725396", FormatoNumeri.Tipo.EURO));
        assertEquals("0,12345679", FormatoNumeri.Formatta("0.123456789", FormatoNumeri.Tipo.EURO), "al massimo otto decimali");
        assertEquals("19.500.000,00", FormatoNumeri.Formatta("1.95E7", FormatoNumeri.Tipo.EURO), "mai notazione scientifica");
        assertEquals("1.234.567,89", FormatoNumeri.Formatta(" 1234567.89 ", FormatoNumeri.Tipo.EURO));
        assertEquals("999,00", FormatoNumeri.Formatta("999", FormatoNumeri.Tipo.EURO), "sotto le migliaia niente punto");
    }

    @Test
    void quantita_siTengonoTutteLeCifre_senzaForzareIDecimali() {
        assertEquals("0,1099", FormatoNumeri.Formatta("0.1099", FormatoNumeri.Tipo.QUANTITA));
        assertEquals("11.085", FormatoNumeri.Formatta("11085", FormatoNumeri.Tipo.QUANTITA));
        assertEquals("-0,06", FormatoNumeri.Formatta("-0.06", FormatoNumeri.Tipo.QUANTITA));
        assertEquals("0,0000000025", FormatoNumeri.Formatta("2.5E-9", FormatoNumeri.Tipo.QUANTITA), "mai notazione scientifica");
        assertEquals("1.000.000", FormatoNumeri.Formatta("1000000", FormatoNumeri.Tipo.QUANTITA));
        assertEquals("0,123456789012345678", FormatoNumeri.Formatta("0.123456789012345678", FormatoNumeri.Tipo.QUANTITA),
                "i diciotto decimali di un token non si arrotondano");
    }

    private static void letto(String atteso, String testo) {
        java.math.BigDecimal v = FormatoNumeri.Leggi(testo);
        assertTrue(v != null && new java.math.BigDecimal(atteso).compareTo(v) == 0, testo + " letto come " + v);
    }

    @Test
    void ilPuntoELaVirgolaSeparanoIDecimali() {
        letto("1234.56", "1.234,56");
        letto("1234.56", "1234,56");
        letto("1234.56", "1234.56");
        letto("1234", "1234");
        letto("1.23", "1.234");
        letto("1.23", "1,234");
        letto("1.24", "1.2351");
        letto("1234.57", "1234.567");
        letto("0.5", "0.500");
        letto("0.5", ",5");
        letto("12", "12,");
        letto("1234.56", "1,234.56");
        letto("1234567", "1.234.567");
        letto("1234567.8", "1.234.567,8");
        letto("0.5", "0,5");
        letto("0.5", "0.5");
        letto("12", " 12 € ");
        letto("1234.56", "1 234,56");
        letto("0", "0");
        letto("-1234.5", "-1.234,50");
        for (String t : new String[] {null, "", "  ", "abc", "12.34.56", "1.23,45", "1,2,3", "1,234,567", "1e3", "--5", "-", "."}) {
            assertNull(FormatoNumeri.Leggi(t), String.valueOf(t));
        }
        assertNull(FormatoNumeri.LeggiNonNegativo("-1"));
        assertEquals(0, FormatoNumeri.LeggiNonNegativo("0").signum(), "lo zero è una risposta");
    }

    /** Solo un punto con tre cifre dopo si può leggere in due modi: lì si chiede, altrove no. */
    @Test
    void ilDubbioEUnoSolo() {
        for (String t : new String[] {"1.234", " 12.500 € ", "999.000", "-1.234", "$ 1.710"}) assertTrue(FormatoNumeri.Dubbio(t), t);
        for (String t : new String[] {null, "", "1,234", "1234", "1.23", "1.2345", "0.500", "012.500", "1234.567", "1.234,56", "1.234.567", "abc"}) assertFalse(FormatoNumeri.Dubbio(t), String.valueOf(t));
        assertEquals("1,234", FormatoNumeri.ConDecimali("1.234", false));
        assertEquals("1,23", FormatoNumeri.ConDecimali("1.234 €", true));
        assertEquals("-1,50", FormatoNumeri.ConDecimali("-1.500", true));
        assertEquals("1234", FormatoNumeri.SenzaPunto("1.234 €"));
        assertEquals("-1234", FormatoNumeri.SenzaPunto("-1.234"));
    }

    /** Un campo riempito dal programma e confermato senza toccarlo deve dare lo stesso importo, e senza domande. */
    @Test
    void ilTestoDeiCampiSiRileggeIdentico() {
        for (String t : new String[] {"0", "0.5", "12", "12.30", "1234", "1234.56", "1000000", "-500", "-1234.5"}) {
            java.math.BigDecimal v = new java.math.BigDecimal(t);
            assertEquals(0, v.compareTo(FormatoNumeri.Leggi(FormatoNumeri.PerCampo(v))), t);
            assertFalse(FormatoNumeri.Dubbio(FormatoNumeri.PerCampo(v)), t);
        }
        assertEquals("1234,57", FormatoNumeri.PerCampo(new java.math.BigDecimal("1234.567")));
        assertEquals("1234", FormatoNumeri.PerCampo(new java.math.BigDecimal("1234.00")));
        assertEquals("", FormatoNumeri.PerCampo(null));
    }

    @Test
    void cheNonEUnNumero_resta_com_e() {
        for (String t : new String[] {null, "", "  ", "n.d.", "Token senza prezzo", "<html>1</html>", "1,5"}) {
            assertNull(FormatoNumeri.Formatta(t, FormatoNumeri.Tipo.EURO), String.valueOf(t));
        }
    }

    @Test
    void renderer_formattaLeColonneNumerichePerIndiceDiModel_eLasciaLeAltre() {
        DefaultTableModel m = new DefaultTableModel(new Object[0][0], new String[13]);
        m.addRow(new Object[] {"BTC", "", "", "Crypto", "0.1099", 8159.53, 4706.1, 74245.01, 0.0, 3453.43, "", "", "n.d."});
        JTable t = new JTable(m);
        DefaultTableCellRenderer r = FormatoNumeri.Avvolgi(new DefaultTableCellRenderer(), FormatoNumeri.TOKEN);
        JLabel qta = (JLabel) r.getTableCellRendererComponent(t, m.getValueAt(0, 4), false, false, 0, 4);
        assertEquals("0,1099", qta.getText());
        assertEquals(SwingConstants.RIGHT, qta.getHorizontalAlignment());
        JLabel valore = (JLabel) r.getTableCellRendererComponent(t, m.getValueAt(0, 5), false, false, 0, 5);
        assertEquals("8.159,53", valore.getText());
        JLabel costo = (JLabel) r.getTableCellRendererComponent(t, m.getValueAt(0, 6), false, false, 0, 6);
        assertEquals("4.706,10", costo.getText());
        JLabel nome = (JLabel) r.getTableCellRendererComponent(t, m.getValueAt(0, 0), false, false, 0, 0);
        assertEquals("BTC", nome.getText());
        assertEquals(SwingConstants.LEFT, nome.getHorizontalAlignment(), "l'allineamento a destra non passa alle altre colonne");
        JLabel blockchain = (JLabel) r.getTableCellRendererComponent(t, m.getValueAt(0, 12), false, false, 0, 12);
        assertEquals("n.d.", blockchain.getText(), "un testo che non è un numero resta com'è");
        assertTrue(r instanceof DefaultTableCellRenderer);
        // il model non cambia: somme, ordinamento e filtri leggono i valori di sempre
        assertEquals(4706.1, m.getValueAt(0, 6));
    }

    /** I lotti del dettaglio LiFo: quantità, costo e costo unitario in formato italiano, il model resta com'è perché le somme e l'ordine lo leggono. */
    @Test
    void iLottiDelLiFo() {
        String tema = Principale.tema;
        Principale.tema = "Chiaro";
        try {
            javax.swing.table.DefaultTableModel m = new javax.swing.table.DefaultTableModel(new Object[] {"n", "ID", "Data", "Movimento", "Moneta", "Qta", "Costo", "Escono", "Unitario"}, 0);
            m.addRow(new Object[] {0, "x", "2026-06-09 12:10", "Scambio crypto", "DOT", "1270.039020567890123456", "1336.64", true, "4.950518519"});
            javax.swing.JTable t = new javax.swing.JTable(m);
            t.setName("Uscita");
            t.setRowSorter(new javax.swing.table.TableRowSorter<>(m));
            Tabelle.ColoraTabellaLiFoTransazione(t);
            String[] attesi = {null, null, null, "Scambio crypto", "DOT", "1.270,039020567890123456", "1.336,64", null, "4,95051852"};
            for (int k = 0; k < attesi.length; k++) {
                if (attesi[k] == null) continue;
                javax.swing.JLabel l = (javax.swing.JLabel) t.prepareRenderer(t.getCellRenderer(0, k), 0, k);
                assertEquals(attesi[k], l.getText());
                assertEquals(k > 4 ? javax.swing.SwingConstants.RIGHT : javax.swing.SwingConstants.LEFT, k > 4 ? l.getHorizontalAlignment() : javax.swing.SwingConstants.LEFT);
            }
            assertEquals("1336.64", m.getValueAt(0, 6));
        } finally {
            Principale.tema = tema;
        }
    }
}
