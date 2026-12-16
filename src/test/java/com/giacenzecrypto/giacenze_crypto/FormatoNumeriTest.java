package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
}
