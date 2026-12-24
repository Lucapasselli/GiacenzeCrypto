package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.AbstractButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * La disposizione della scheda <i>Valori e bollo (W/RW)</i> ({@link Principale_RW_Maschera}): nessun componente si perde, il rigo e la riga
 * di dettaglio scelti passano dalle tabelle e restano dopo un calcolo, il disegno non cambia i valori. Dati inventati.
 */
class Principale_RW_MascheraTest {

    private Principale_RW_Maschera.Componenti c;
    private Principale_RW_Maschera m;
    private final List<List<String[]>> dettagli = new ArrayList<>();
    private int movimentiChiesti = 0;

    private static JTable tabella(int colonne) {
        Object[] nomi = new Object[colonne];
        for (int i = 0; i < colonne; i++) nomi[i] = "C" + i;
        return new JTable(new DefaultTableModel(new Object[0][0], nomi));
    }

    private static String[] riga(String moneta, String qta, String da, String a, String errore) {
        return new String[] {"2025", "03 ( Kraken )", moneta, qta, da, "1524.80", "03 ( Kraken )", moneta, qta, a, "1011.20", "174", "Fine Anno",
            "id-" + moneta + da, "Giacenza Fine Anno", errore, "", ""};
    }

    private static final String NON_CLASSIFICATO = "<html>Errore (Movimento di apertura non Classificato) <br></html>";

    @BeforeEach
    void costruisci() throws Exception {
        c = new Principale_RW_Maschera.Componenti();
        Map<String, Integer> colonne = Map.of("righi", 10, "dettaglio", 18, "movimenti", 7);
        for (Field f : Principale_RW_Maschera.Componenti.class.getDeclaredFields()) {
            f.setAccessible(true);
            f.set(c, f.getType() == JTable.class ? tabella(colonne.get(f.getName()))
                    : f.getType() == JComboBox.class ? new JComboBox<>(new String[] {"2023", "2024", "2025"}) : f.getType().getDeclaredConstructor().newInstance());
        }
        c.anno.setSelectedItem("2025");
        c.scrollRighi.setViewportView(c.righi);
        c.scrollDettaglio.setViewportView(c.dettaglio);
        m = Principale_RW_Maschera.Ricostruisci(c, new Principale_RW_Maschera.Azioni() {
            @Override
            public void RigoScelto() {
                m.InizioDettaglio();
                DefaultTableModel t = (DefaultTableModel) c.dettaglio.getModel();
                t.setRowCount(0);
                for (String[] r : dettagli.get(c.righi.getSelectedRow())) {
                    if (!c.soloErrori.isSelected() || Principale_RW_Vista.Correzione.Di(r[15]) != Principale_RW_Vista.Correzione.NESSUNA) t.addRow(r);
                }
                m.FineDettaglio();
            }

            @Override
            public void DettaglioScelto() {
                movimentiChiesti++;
                DefaultTableModel t = (DefaultTableModel) c.movimenti.getModel();
                t.setRowCount(0);
                t.addRow(new Object[] {"2025-07-11 14:02", "03 ( Kraken )", "DEPOSITO CRYPTO", "", "640 XRP (Crypto)", "1524.80", "id"});
            }

            @Override
            public List<String[]> DettaglioDelRigo(int rigaModello) {
                return dettagli.get(rigaModello);
            }

            @Override
            public void GiacenzeAData() {
            }
        });
        dettagli.add(List.<String[]>of(riga("BTC", "0.1", "2025-01-01 00:00", "2025-12-31 23:59", "<html></html>")));
        dettagli.add(List.of(riga("DOT", "180", "2025-01-01 00:00", "2025-03-04 12:00", "<html></html>"),
                riga("XRP", "640", "2025-07-11 14:02", "2025-12-31 23:59", NON_CLASSIFICATO)));
    }

    private void calcola() {
        m.InizioCalcolo();
        DefaultTableModel t = (DefaultTableModel) c.righi.getModel();
        t.setRowCount(0);
        ((DefaultTableModel) c.dettaglio.getModel()).setRowCount(0);
        t.addRow(new Object[] {"01 ( Binance )", "9557.00", "5514.00", "365.00", "", "0.00", "Wallet 01|CRYPTO|", "SI", "CRYPTO", ""});
        t.addRow(new Object[] {"03 ( Kraken )", "12782.74", "10661.53", "269.07", "ERRORI", "15.72", "Wallet 03|CRYPTO|", "NO", "CRYPTO", ""});
        m.FineCalcolo(true);
    }

    private static void raccogli(Container x, List<Component> l) {
        for (Component k : x.getComponents()) {
            l.add(k);
            if (k instanceof Container altro) raccogli(altro, l);
        }
    }

    private List<String> testi() {
        List<Component> l = new ArrayList<>();
        raccogli(c.pannello, l);
        List<String> t = new ArrayList<>();
        for (Component x : l) {
            if (x instanceof JLabel e) t.add(e.getText());
            if (x instanceof AbstractButton b) t.add(b.getText());
            if (x instanceof JTextArea a) t.add(a.getText());
        }
        return t;
    }

    private AbstractButton bottone(String testo) {
        List<Component> l = new ArrayList<>();
        raccogli(c.pannello, l);
        for (Component x : l) if (x instanceof AbstractButton b && testo.equals(b.getText())) return b;
        throw new AssertionError("manca il pulsante " + testo);
    }

    @Test
    void ognuComponenteFinisceNellaMaschera() throws Exception {
        for (Field f : Principale_RW_Maschera.Componenti.class.getDeclaredFields()) {
            f.setAccessible(true);
            Object x = f.get(c);
            //la tendina e la casella restano i componenti veri: si vedono come pulsanti degli anni e come pillola
            if (x == c.pannello || x instanceof JCheckBox || x instanceof JComboBox) continue;
            assertTrue(SwingUtilities.isDescendingFrom((JComponent) x, c.pannello), f.getName() + " non è nella maschera");
        }
    }

    @Test
    void sorgente_ogniComponenteDellaSchedaEPassatoAllaMaschera() throws Exception {
        String src = Files.readString(Path.of("src/main/java/com/giacenzecrypto/giacenze_crypto/Principale.java"), StandardCharsets.UTF_8);
        int inizio = src.indexOf("private void RW_CostruisciMaschera()");
        assertTrue(inizio > 0);
        String metodo = src.substring(inizio, src.indexOf("Principale_RW_Maschera.Ricostruisci(", inizio));
        Matcher mm = Pattern.compile("private javax\\.swing\\.(?!ButtonGroup)\\w+(?:<String>)? (RW_\\w+);").matcher(src);
        List<String> mancanti = new ArrayList<>();
        int controllati = 0;
        while (mm.find()) {
            String n = mm.group(1);
            //RW_Opzioni_* e Documentazione1 stanno nelle Opzioni; il totale e l'avviso degli errori sono nei riquadri della maschera
            if (n.startsWith("RW_Opzioni_") || n.endsWith("Documentazione1") || n.equals("RW_Text_IC") || n.equals("RW_Label_SegnalaErrori")) continue;
            controllati++;
            if (!metodo.contains("= " + n + ";")) mancanti.add(n);
        }
        assertTrue(controllati >= 14, "componenti controllati: " + controllati);
        assertTrue(mancanti.isEmpty(), "componenti non passati alla maschera: " + mancanti);
    }

    @Test
    void lAnnoSiSceglieDaiPulsantiESegueLaTendina() {
        int[] cambi = {0};
        c.anno.addItemListener(e -> cambi[0]++);
        bottone("2024").doClick(0);
        assertEquals("2024", c.anno.getSelectedItem());
        assertEquals(2, cambi[0], "un cambio solo, con il gestore della tendina: esce il 2025 ed entra il 2024");
        c.anno.setSelectedItem("2023");
        assertTrue(bottone("2023").isSelected());
        assertTrue(testi().contains("Il quadro del 2023 non è ancora calcolato"));
        c.anno.addItem("2026");
        assertFalse(bottone("2026").isSelected(), "un anno appena finito si aggiunge da solo");
    }

    @Test
    void ilDettaglioSiFermaSullaPrimaRigaConUnErrore() {
        calcola();
        c.righi.setRowSelectionInterval(1, 1);
        assertEquals(1, c.dettaglio.getSelectedRow());
        assertEquals("Classifica il deposito", c.correggi.getText());
        assertTrue(c.correggi.isVisible());
        assertTrue(testi().containsAll(List.of("640 XRP", "Kraken, dall'11/07/2025 al 31/12/2025, 174 giorni", "Righi a posto 1 di 2")), testi().toString());
        c.dettaglio.setRowSelectionInterval(0, 0);
        assertFalse(c.correggi.isVisible(), "una riga a posto non propone correzioni");
        assertTrue(testi().contains("180 DOT"));
    }

    @Test
    void dopoUnCalcoloRestanoIlRigoELaRiga() {
        calcola();
        c.righi.setRowSelectionInterval(1, 1);
        c.dettaglio.setRowSelectionInterval(0, 0);
        movimentiChiesti = 0;
        //una riga in più in testa: la scelta segue la riga, non la posizione
        dettagli.set(1, List.of(riga("ADA", "5", "2025-01-01 00:00", "2025-12-31 23:59", "<html></html>"), dettagli.get(1).get(0), dettagli.get(1).get(1)));
        m.InizioCalcolo();
        ((DefaultTableModel) c.dettaglio.getModel()).setRowCount(0);
        assertEquals(0, movimentiChiesti, "le selezioni perse durante il calcolo non riempiono niente");
        m.FineCalcolo(true);
        c.righi.clearSelection();
        c.righi.setRowSelectionInterval(1, 1);
        assertEquals("DOT", c.dettaglio.getModel().getValueAt(c.dettaglio.getSelectedRow(), 2));
    }

    @Test
    void soloDaSistemareInUnRigoAPosto() {
        calcola();
        c.soloErrori.setSelected(true);
        c.righi.setRowSelectionInterval(0, 0);
        assertEquals(0, c.dettaglio.getRowCount());
        assertTrue(testi().contains("In questo rigo non c'è niente da sistemare."));
        assertEquals(0, c.movimenti.getRowCount(), "i movimenti della riga di prima non restano");
    }

    @Test
    void disegnoItalianoAVideo_modelloInvariato() {
        calcola();
        assertEquals("Binance", cella(c.righi, 0, 0));
        assertEquals("già pagato", cella(c.righi, 0, 5));
        assertEquals("15,72 €", cella(c.righi, 1, 5));
        assertEquals("365", cella(c.righi, 0, 3));
        assertEquals("01 ( Binance )", c.righi.getModel().getValueAt(0, 0));
        assertEquals("365.00", c.righi.getModel().getValueAt(0, 3));
        assertEquals(10, c.righi.getColumnCount(), "nessuna colonna tolta: l'esportazione le conta");
        assertEquals(18, c.dettaglio.getColumnCount());
        c.righi.setRowSelectionInterval(1, 1);
        assertEquals("11/07/2025", cella(c.dettaglio, 1, 4));
        assertEquals("1.524,80 €", cella(c.dettaglio, 1, 5));
    }

    @Test
    void walletEMonetaFinaliSiVedonoSoloSeCambiano() {
        calcola();
        c.righi.setRowSelectionInterval(1, 1);
        assertEquals(0, larghezza(6));
        assertEquals(0, larghezza(7));
        String[] scambio = riga("LINK", "30", "2025-01-01 00:00", "2025-12-31 23:59", "<html></html>");
        scambio[6] = "05 ( MetaMask )";
        scambio[7] = "ETH";
        scambio[8] = "0.16";
        dettagli.set(1, List.<String[]>of(scambio));
        calcola();
        c.righi.setRowSelectionInterval(1, 1);
        assertTrue(larghezza(1) > 0 && larghezza(6) > 0 && larghezza(7) > 0);
        assertTrue(testi().containsAll(List.of("0,16 ETH", "Da Kraken a MetaMask, dal 01/01/2025 al 31/12/2025, 174 giorni")), testi().toString());
    }

    private int larghezza(int modello) {
        return c.dettaglio.getColumnModel().getColumn(c.dettaglio.convertColumnIndexToView(modello)).getMaxWidth();
    }

    @Test
    void unAnnoSvuotatoNonLasciaINumeriDiPrima() {
        calcola();
        m.InizioCalcolo();
        ((DefaultTableModel) c.righi.getModel()).setRowCount(0);
        m.Svuotato();
        assertTrue(testi().contains("Il quadro del 2025 non è ancora calcolato"));
        assertFalse(testi().contains("Bollo del 2025"));
    }

    private static String cella(JTable t, int riga, int modello) {
        int v = t.convertColumnIndexToView(modello);
        return ((JLabel) t.prepareRenderer(t.getCellRenderer(riga, v), riga, v)).getText();
    }
}
