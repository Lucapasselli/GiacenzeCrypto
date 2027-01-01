package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.AbstractButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * La disposizione della scheda <i>Classificazione Depositi/Prelievi</i> ({@link Principale_DepositiPrelievi_Maschera}): nessun componente
 * si perde, il selettore del verso non toglie righe dal modello, la selezione resta sul movimento e non sulla riga, il disegno non
 * cambia i valori. Dati inventati.
 */
class Principale_DepositiPrelievi_MascheraTest {

    private Principale_DepositiPrelievi_Maschera.Componenti c;
    private Principale_DepositiPrelievi_Maschera m;
    private String[] uscita, entrata, reward;

    private static JComponent nuovo(Class<?> tipo) throws Exception {
        if (tipo == JComboBox.class) return new JComboBox<String>();
        return (JComponent) tipo.getDeclaredConstructor().newInstance();
    }

    private static String[] movimento(String quando, String wallet, String categoria, String moneta, String qta, String euro) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = quando.replaceAll("[^0-9]", "") + "00_" + wallet + "_1_1_" + categoria;
        v[1] = quando;
        v[3] = wallet;
        v[4] = "Principale";
        v[5] = categoria.startsWith("P") ? "PRELIEVO CRYPTO" : "DEPOSITO CRYPTO";
        boolean prelievo = categoria.startsWith("P");
        v[prelievo ? 8 : 11] = moneta;
        v[prelievo ? 9 : 12] = "Crypto";
        v[prelievo ? 10 : 13] = qta;
        v[15] = euro;
        Principale.MappaCryptoWallet.put(v[0], v);
        return v;
    }

    @BeforeEach
    void costruisci() throws Exception {
        Principale.MappaCryptoWallet.clear();
        c = new Principale_DepositiPrelievi_Maschera.Componenti();
        for (Field f : Principale_DepositiPrelievi_Maschera.Componenti.class.getDeclaredFields()) {
            f.setAccessible(true);
            f.set(c, nuovo(f.getType()));
        }
        c.elenco.setModel(new DefaultTableModel(new Object[0][0], new String[12]));
        c.correlati.setModel(new DefaultTableModel(new Object[0][0], new String[40]));
        c.scrollElenco.setViewportView(c.elenco);
        m = Principale_DepositiPrelievi_Maschera.Ricostruisci(c);
        uscita = movimento("2025-03-12 14:02", "Binance", "PC", "BTC", "-0.25", "19855.00");
        entrata = movimento("2025-03-12 14:09", "Ledger", "DC", "BTC", "0.2499", "19847.06");
        reward = movimento("2025-05-01 10:00", "Kraken", "DC", "<html>DOT", "3", "0.00");
    }

    @AfterEach
    void pulisci() {
        Tabelle.Tabelle_Rilascia(c.elenco);
        Principale.MappaCryptoWallet.clear();
    }

    private void carica(String[]... movimenti) {
        m.InizioCaricamento();
        DefaultTableModel modello = (DefaultTableModel) c.elenco.getModel();
        modello.setRowCount(0);
        Principale_DepositiPrelievi_Vista.Conteggi conteggi = new Principale_DepositiPrelievi_Vista.Conteggi();
        for (String[] v : movimenti) {
            conteggi.Aggiungi(v);
            boolean p = v[0].endsWith("PC");
            modello.addRow(new Object[] {v[0], v[1] + ":00", v[3], v[5], v[p ? 8 : 11], v[p ? 10 : 13], v[18], v[15], v[7], v[30], "Gruppo", v[21]});
        }
        if (c.elenco.getRowSorter() == null) c.elenco.setRowSorter(new javax.swing.table.TableRowSorter<>(modello));
        m.FineCaricamento(conteggi);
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
        }
        return t;
    }

    private AbstractButton bottone(String inizio) {
        List<Component> l = new ArrayList<>();
        raccogli(c.pannello, l);
        for (Component x : l) if (x instanceof AbstractButton b && b.getText() != null && b.getText().startsWith(inizio)) return b;
        throw new AssertionError("manca il pulsante " + inizio);
    }

    private JLabel etichetta(String testo) {
        List<Component> l = new ArrayList<>();
        raccogli(c.pannello, l);
        for (Component x : l) if (x instanceof JLabel e && e.isVisible() && e.getText() != null && testo.equals(e.getText().replace("\u200b", ""))) return e;
        return null;
    }

    @Test
    void unNftDiceCheLoEConIlNomeEIlContratto() {
        String contratto = "0x07c4de918b3fa65210e7794c3bd8f12a60ce95b4", moneta = "#88 (ARB:" + contratto + ")";
        String[] nft = movimento("2025-06-02 09:00", "Ledger", "DC", moneta, "1", "0.00");
        nft[12] = "NFT";
        nft[27] = "Orti Digitali";
        //nel programma lo mette Tabelle.ColoraRigheTabellaCrypto
        c.elenco.setDefaultRenderer(Object.class, new Tabelle.CellaConRipiegoFont());
        carica(uscita, nft);
        int bassa = c.elenco.getRowHeight();
        assertEquals(bassa, c.elenco.getRowHeight(0));
        assertTrue(c.elenco.getRowHeight(1) > bassa, "due righe di testo: il nome, e sotto numero e contratto");
        JLabel cella = (JLabel) c.elenco.prepareRenderer(c.elenco.getCellRenderer(1, 4), 1, 4);
        assertEquals("Orti Digitali #88 (ARB:0x07c4…95b4)", cella.getText());
        assertEquals(moneta, c.elenco.getValueAt(1, 4), "il modello non cambia");

        c.elenco.setRowSelectionInterval(1, 1);
        assertNotNull(etichetta("NFT"), "" + testi());
        assertNotNull(etichetta("<html>1 Orti Digitali #88</html>"), "" + testi());
        assertNotNull(etichetta("<html>Contratto ARB:" + contratto + "</html>"), "" + testi());

        c.elenco.setRowSelectionInterval(0, 0);
        assertNull(etichetta("NFT"));
        assertNull(etichetta("<html>Contratto ARB:" + contratto + "</html>"));
        assertNotNull(etichetta("-0,25 BTC"), "" + testi());
        c.elenco.setRowSelectionInterval(0, 1);
        assertNull(etichetta("NFT"), "più movimenti insieme");
    }

    @Test
    void ognuComponenteFinisceNellaMaschera() throws Exception {
        for (Field f : Principale_DepositiPrelievi_Maschera.Componenti.class.getDeclaredFields()) {
            f.setAccessible(true);
            Object x = f.get(c);
            //le due caselle restano i componenti veri con i loro gestori e si vedono come pillole
            if (x == c.pannello || x instanceof JCheckBox) continue;
            assertTrue(SwingUtilities.isDescendingFrom((JComponent) x, c.pannello), f.getName() + " non è nella maschera");
        }
        int[] azioni = {0};
        c.fiat.addActionListener(e -> azioni[0]++);
        bottone("Anche i FIAT").doClick(0);
        assertTrue(c.fiat.isSelected());
        assertEquals(1, azioni[0], "la pillola fa partire il gestore della casella, una volta");
    }

    @Test
    void sorgente_ogniComponenteDellaSchedaEPassatoAllaMaschera() throws Exception {
        String src = Files.readString(Path.of("src/main/java/com/giacenzecrypto/giacenze_crypto/Principale.java"), StandardCharsets.UTF_8);
        int inizio = src.indexOf("private void DepositiPrelievi_CostruisciMaschera()");
        assertTrue(inizio > 0);
        String metodo = src.substring(inizio, src.indexOf("Principale_DepositiPrelievi_Maschera.Ricostruisci(c);", inizio));
        Matcher mm = Pattern.compile("private javax\\.swing\\.\\w+(?:<String>)? (DepositiPrelievi_\\w+);").matcher(src);
        List<String> mancanti = new ArrayList<>();
        int controllati = 0;
        while (mm.find()) {
            controllati++;
            if (!metodo.contains("= " + mm.group(1) + ";")) mancanti.add(mm.group(1));
        }
        assertTrue(controllati >= 17, "componenti controllati: " + controllati);
        assertTrue(mancanti.isEmpty(), "componenti non passati alla maschera: " + mancanti);
    }

    @Test
    void selettoreDelVerso_nascondeLeRigheSenzaToglierleDalModello() {
        carica(uscita, entrata, reward);
        assertEquals("Tutti 3", bottone("Tutti").getText());
        assertEquals("Depositi 2", bottone("Depositi").getText());
        m.FiltraVerso(2);
        assertEquals(1, c.elenco.getRowCount());
        assertEquals(3, c.elenco.getModel().getRowCount(), "l'assegnazione automatica legge il modello, che resta intero");
        m.FiltraVerso(1);
        assertEquals(2, c.elenco.getRowCount());
        m.FiltraVerso(0);
        assertEquals(3, c.elenco.getRowCount());
    }

    @Test
    void ricarica_laSelezioneSegueIlMovimentoENonLaRiga() {
        carica(uscita, entrata, reward);
        c.elenco.setRowSelectionInterval(1, 1);
        carica(entrata, reward);
        assertEquals(0, c.elenco.getSelectedRow(), "lo stesso movimento, che ora è la prima riga");
        assertTrue(testi().contains("0,2499 BTC"));
        carica(reward);
        assertEquals(-1, c.elenco.getSelectedRow(), "un movimento uscito dall'elenco non ne sceglie un altro");
        assertTrue(testi().contains("Nessun movimento selezionato"));
        assertFalse(c.classifica.isEnabled());
        assertFalse(c.duplica.isEnabled());
    }

    @Test
    void schedaDiUnMovimento_controparteSoloFincheEDaClassificare() {
        carica(uscita, entrata);
        c.elenco.setRowSelectionInterval(0, 0);
        assertTrue(testi().contains("Ricerca in corso"));
        m.ImpostaControparti(Map.of(uscita[0], List.of(entrata[0])));
        assertEquals("POSSIBILE CONTROPARTE", c.correlatiLabel.getText());
        assertEquals(1, c.correlati.getRowCount());
        assertEquals(entrata[0], c.correlati.getModel().getValueAt(0, 0), "l'ID alla colonna 0: lo legge il menu dei movimenti");
        entrata[18] = "DAI - REWARD";
        m.AggiornaScheda();
        assertEquals(0, c.correlati.getRowCount(), "una controparte classificata dopo la ricerca non si mostra più");
        assertTrue(testi().contains("Nessun movimento opposto simile entro 24 ore"));
    }

    @Test
    void schedaDiUnMovimentoClassificato_mostraICollegati() {
        uscita[18] = "PTW - TRASFERIMENTO TRA WALLET";
        uscita[20] = entrata[0];
        carica(uscita, entrata);
        c.elenco.setRowSelectionInterval(0, 0);
        assertEquals("Cambia classificazione", c.classifica.getText());
        assertEquals("MOVIMENTI COLLEGATI", c.correlatiLabel.getText());
        assertEquals(1, c.correlati.getRowCount());
    }

    @Test
    void piuMovimenti_totaliEAzioni() {
        carica(uscita, entrata, reward);
        c.elenco.selectAll();
        assertEquals("Classifica 3 movimenti", c.classifica.getText());
        assertTrue(testi().containsAll(List.of("1 prelievo", "2 depositi", "3 movimenti selezionati", "39.702,06 € in totale")), testi().toString());
        assertTrue(c.classifica.isEnabled() && c.scam.isEnabled());
        assertFalse(c.duplica.isEnabled() || c.creaOpposto.isEnabled() || c.dettaglioDefi.isEnabled());
    }

    @Test
    void elencoBreve_siFermaEDiceQuantiNeMancano() {
        List<String[]> tanti = new ArrayList<>();
        for (int i = 0; i < Principale_DepositiPrelievi_Maschera.MASSIMO_VOCI + 2; i++) {
            tanti.add(movimento("2025-06-01 10:" + String.format("%02d", i), "Kraken", "DC", "DOT", "1", "5"));
        }
        carica(tanti.toArray(String[][]::new));
        c.elenco.selectAll();
        assertEquals(Principale_DepositiPrelievi_Maschera.MASSIMO_VOCI, c.correlati.getRowCount());
        assertTrue(testi().contains("E altri 2 movimenti"));
    }

    @Test
    void disegno_italianoAVideo_modelloInvariato_eMaiAvvoltoDueVolte() {
        carica(uscita, entrata, reward);
        Object disegno = c.elenco.getDefaultRenderer(Object.class);
        assertInstanceOf(Principale_DepositiPrelievi_Maschera.Disegno.class, disegno);
        m.ApplicaDisegno();
        assertSame(disegno, c.elenco.getDefaultRenderer(Object.class));
        assertEquals("12/03/2025 14:02:00", testoCella(0, 1));
        assertEquals("Prelievo", testoCella(0, 3));
        assertEquals("-0,25", testoCella(0, 5));
        assertEquals("19.855,00 €", testoCella(0, 7));
        assertEquals("senza prezzo", testoCella(2, 7));
        assertEquals("-0.25", c.elenco.getModel().getValueAt(0, 5));
        assertEquals("2025-03-12 14:02:00", c.elenco.getModel().getValueAt(0, 1));
    }

    private String testoCella(int riga, int colonna) {
        return ((JLabel) c.elenco.prepareRenderer(c.elenco.getCellRenderer(riga, colonna), riga, colonna)).getText();
    }

    /** Il nome di un token arriva dalla blockchain: con {@code html.disable} un nome che comincia con {@code <html>} resta testo. */
    @Test
    void nomiDeiToken_maiInterpretatiComeHtml() {
        carica(reward);
        c.elenco.setRowSelectionInterval(0, 0);
        List<Component> l = new ArrayList<>();
        raccogli(c.pannello, l);
        int trovati = 0;
        for (Component x : l) {
            if (x instanceof JLabel e && e.getText() != null && e.getText().contains("<html>DOT")) {
                trovati++;
                assertEquals(Boolean.TRUE, e.getClientProperty("html.disable"), e.getText());
            }
        }
        assertTrue(trovati > 0, "l'importo del movimento contiene il nome del token");
    }
}
