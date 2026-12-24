package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.AbstractButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * La disposizione della scheda <i>Plusvalenze (T/RT)</i> ({@link Principale_RT_Maschera}): nessun componente si perde, l'anno e il token
 * scelti passano dalle tabelle e restano dopo un calcolo, il disegno non cambia i valori. Dati inventati.
 */
class Principale_RT_MascheraTest {

    private Principale_RT_Maschera.Componenti c;
    private Principale_RT_Maschera m;
    private final List<String> chiamate = new ArrayList<>();
    private List<String> daClassificare = List.of();

    private static JTable tabella(int colonne) {
        Object[] nomi = new Object[colonne];
        for (int i = 0; i < colonne; i++) nomi[i] = "C" + i;
        return new JTable(new DefaultTableModel(new Object[0][0], nomi));
    }

    @BeforeEach
    void costruisci() throws Exception {
        c = new Principale_RT_Maschera.Componenti();
        Map<String, Integer> colonne = Map.of("anni", 10, "token", 13, "lotti", 10, "gruppi", 7, "tipologie", 14, "tipologiaMovimenti", 12);
        for (Field f : Principale_RT_Maschera.Componenti.class.getDeclaredFields()) {
            f.setAccessible(true);
            f.set(c, f.getType() == JTable.class ? tabella(colonne.get(f.getName())) : f.getType().getDeclaredConstructor().newInstance());
        }
        c.scrollAnni.setViewportView(c.anni);
        c.scrollToken.setViewportView(c.token);
        c.scrollLotti.setViewportView(c.lotti);
        c.scrollGruppi.setViewportView(c.gruppi);
        c.scrollTipologie.setViewportView(c.tipologie);
        c.scrollTipologiaMovimenti.setViewportView(c.tipologiaMovimenti);
        c.token.setAutoCreateRowSorter(true);
        m = Principale_RT_Maschera.Ricostruisci(c, new Principale_RT_Maschera.Azioni() {
            @Override
            public void AnnoScelto() {
                chiamate.add("anno " + anno());
                DefaultTableModel t = (DefaultTableModel) c.token.getModel();
                t.setRowCount(0);
                t.addRow(token("BTC", "7260.0", "1138.67", "6121.33", "6622.0", "0.15", "11190.00", ""));
                t.addRow(token("ZZDEMO", "0.0", "0.0", "0.0", "0.0", "10000", "0", "Token senza prezzo"));
                if (anno().equals("2025")) t.addRow(token("XRP", "0.0", "0.0", "0.0", "1011.2", "640", "1011.20", ""));
            }

            @Override
            public void TokenScelto() {
                DefaultTableModel l = (DefaultTableModel) c.lotti.getModel();
                l.setRowCount(0);
                if (c.token.getSelectedRow() < 0) return;
                chiamate.add("token " + c.token.getValueAt(c.token.getSelectedRow(), 1));
                for (int i = 0; i < 15; i++) l.addRow(new Object[] {"2025-07-11 14:02", "BTC", "Globale", "0.01", "10.00", "12.00", "2.00", "0.01", "2.00", "id" + i});
            }

            @Override
            public List<String> DaClassificare(String anno, String gruppo, String moneta) {
                return moneta.equals("XRP") ? daClassificare : List.of();
            }

            @Override
            public void Classifica(String id) {
                chiamate.add("classifica " + id);
            }

            @Override
            public void GiacenzeAData() {
                chiamate.add("giacenze");
            }

            @Override
            public String NomeGruppo(String gruppo) {
                return "[" + gruppo + "]";
            }
        });
    }

    @AfterEach
    void pulisci() {
        Tabelle.Tabelle_Rilascia(c.token);
    }

    private static Object[] token(String moneta, String corr, String costi, String plus, String latente, String qta, String valore, String errori) {
        return new Object[] {"Globale", moneta, "Crypto", corr, costi, plus, latente, qta, valore, "0.5", "<html>" + errori + "</html>", "", ""};
    }

    private String anno() {
        return c.anni.getValueAt(c.anni.getSelectedRow(), 0).toString();
    }

    /** Un calcolo: la tabella degli anni si svuota e si riempie, come fa {@code Principale.RT_EseguiCalcolo}. */
    private void calcola(String... anni) {
        m.InizioCalcolo();
        DefaultTableModel t = (DefaultTableModel) c.anni.getModel();
        t.setRowCount(0);
        Map<String, Principale_RT_Vista.DaSistemare> s = new HashMap<>();
        for (String a : anni) {
            t.addRow(new Object[] {a, "100", "350", "250", "-20", "900", "", "0", "0", "0"});
            s.put(a, new Principale_RT_Vista.DaSistemare(a.equals("2025") ? 1 : 0, 0, 0, 0, 1, 0));
        }
        m.FineCalcolo(new Principale_RT_Maschera.Esito(s, Map.of(), null));
        //la maschera non è in una finestra: il primo riempimento parte dalla scelta della riga
        if (c.anni.getSelectedRow() < 0 && anni.length > 0) c.anni.setRowSelectionInterval(0, 0);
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
            if (x instanceof javax.swing.JTextArea a) t.add(a.getText());
        }
        return t;
    }

    private AbstractButton bottone(String inizio) {
        List<Component> l = new ArrayList<>();
        raccogli(c.pannello, l);
        for (Component x : l) if (x instanceof AbstractButton b && b.getText() != null && b.getText().startsWith(inizio)) return b;
        throw new AssertionError("manca il pulsante " + inizio);
    }

    private void scegli(String moneta) {
        for (int i = 0; i < c.token.getRowCount(); i++) if (moneta.equals(c.token.getValueAt(i, 1))) c.token.setRowSelectionInterval(i, i);
    }

    @Test
    void ognuComponenteFinisceNellaMaschera() throws Exception {
        for (Field f : Principale_RT_Maschera.Componenti.class.getDeclaredFields()) {
            f.setAccessible(true);
            Object x = f.get(c);
            //la casella resta il componente vero col suo gestore e si vede come pillola
            if (x == c.pannello || x instanceof JCheckBox) continue;
            assertTrue(SwingUtilities.isDescendingFrom((JComponent) x, c.pannello), f.getName() + " non è nella maschera");
        }
        AbstractButton pillola = bottone("Anche l'anno in corso");
        assertTrue(pillola.isSelected(), "la casella dice il contrario: spenta vuol dire che l'anno in corso c'è");
        pillola.doClick(0);
        assertTrue(c.escludiAnnoCorrente.isSelected());
        assertFalse(pillola.isSelected());
        c.escludiAnnoCorrente.setSelected(false);
        assertTrue(pillola.isSelected(), "segue la casella anche quando la cambia il programma");
    }

    @Test
    void sorgente_ogniComponenteDellaSchedaEPassatoAllaMaschera() throws Exception {
        String src = Files.readString(Path.of("src/main/java/com/giacenzecrypto/giacenze_crypto/Principale.java"), StandardCharsets.UTF_8);
        int inizio = src.indexOf("private void RT_CostruisciMaschera()");
        assertTrue(inizio > 0);
        String metodo = src.substring(inizio, src.indexOf("Principale_RT_Maschera.Ricostruisci(", inizio));
        Matcher mm = Pattern.compile("private javax\\.swing\\.\\w+(?:<String>)? (RT_\\w+);").matcher(src);
        List<String> mancanti = new ArrayList<>();
        int controllati = 0;
        while (mm.find()) {
            String n = mm.group(1);
            //i pannelli delle vecchie schede non si usano più, RT_Bottone_Documentazione1 sta nelle Opzioni
            if (n.equals("RT_PannelloToken") || n.equals("RT_PannelloGruppi") || n.equals("RT_PannelloTipologie") || n.endsWith("Documentazione1")) continue;
            controllati++;
            if (!metodo.contains("= " + n + ";")) mancanti.add(n);
        }
        assertTrue(controllati >= 17, "componenti controllati: " + controllati);
        assertTrue(mancanti.isEmpty(), "componenti non passati alla maschera: " + mancanti);
    }

    @Test
    void laCartaScegliLaRigaELaRigaAccendeLaCarta() {
        calcola("2023", "2024", "2025");
        assertEquals(3, m.CarteAnni().size());
        m.CarteAnni().get(0).doClick(0);
        assertEquals("2025", anno(), "le carte vanno dalla più recente");
        assertEquals("anno 2025", chiamate.stream().filter(x -> x.startsWith("anno")).reduce((a, b) -> b).orElseThrow());
        c.anni.setRowSelectionInterval(0, 0);
        assertTrue(m.CarteAnni().get(2).isSelected());
        assertTrue(testi().contains("1 cosa da sistemare nel 2023"));
    }

    @Test
    void dopoUnCalcoloRestanoLAnnoEIlToken() {
        calcola("2023", "2024", "2025");
        c.anni.setRowSelectionInterval(1, 1);
        scegli("BTC");
        chiamate.clear();
        m.InizioCalcolo();
        ((DefaultTableModel) c.anni.getModel()).setRowCount(0);
        ((DefaultTableModel) c.token.getModel()).setRowCount(0);
        assertEquals(List.of(), chiamate, "le selezioni perse durante il calcolo non riempiono niente");
        for (String a : new String[] {"2022", "2023", "2024", "2025"}) ((DefaultTableModel) c.anni.getModel()).addRow(new Object[] {a, "0", "0", "0", "0", "0", "", "0", "0", "0"});
        m.FineCalcolo(new Principale_RT_Maschera.Esito(Map.of(), Map.of(), null));
        assertEquals("2024", Principale_RT_Vista.AnnoDaMostrare(List.of("2022", "2023", "2024", "2025"), "2024", 2026));
        c.anni.setRowSelectionInterval(2, 2);
        assertEquals("BTC", c.token.getValueAt(c.token.getSelectedRow(), 1), "il token si ritrova per nome");
    }

    @Test
    void senzaTokenDiPrimaSiParteDalPrimoDaSistemare() {
        calcola("2025");
        assertEquals("ZZDEMO", c.token.getValueAt(c.token.getSelectedRow(), 1));
        assertEquals("Scrivi il prezzo al 31/12", c.modificaPrezzo.getText());
        scegli("BTC");
        assertEquals("Modifica il prezzo al 31/12", c.modificaPrezzo.getText());
        assertTrue(testi().containsAll(List.of("0,15 BTC", "11.190,00 € al 31/12/2025", "A posto", "74.600,00 €")), testi().toString());
    }

    @Test
    void unTokenConUnMovimentoNonClassificatoPortaAllaClassificazione() {
        daClassificare = List.of("20250711140200_K_1_1_DC", "20240101000000_K_1_1_DC");
        calcola("2025");
        scegli("XRP");
        AbstractButton b = bottone("Classifica il più recente");
        assertTrue(b.isVisible());
        b.doClick(0);
        assertEquals("classifica 20250711140200_K_1_1_DC", chiamate.get(chiamate.size() - 1));
        scegli("BTC");
        assertFalse(b.isVisible());
    }

    @Test
    void soloDaSistemare_nascondeLeRigheSenzaToglierleDalModello() {
        daClassificare = List.of("20250711140200_K_1_1_DC");
        calcola("2025");
        bottone("Solo da sistemare").doClick(0);
        assertEquals(2, c.token.getRowCount(), "senza prezzo e non classificato");
        assertEquals(3, c.token.getModel().getRowCount());
        bottone("Solo da sistemare").doClick(0);
        assertEquals(3, c.token.getRowCount());
    }

    @Test
    void lElencoBreveSiFermaELaTabellaCompletaLiHaTutti() {
        calcola("2025");
        scegli("BTC");
        assertEquals(Principale_RT_Maschera.MASSIMO_LOTTI, m.LottiBrevi().getRowCount());
        assertEquals("id0", m.LottiBrevi().getModel().getValueAt(0, 9), "l'ID alla colonna 9: lo legge il menu dei movimenti");
        assertEquals(15, c.lotti.getRowCount());
        assertTrue(testi().contains("I primi " + Principale_RT_Maschera.MASSIMO_LOTTI + " di 15"));
        assertEquals(10, m.LottiBrevi().getColumnCount(), "le colonne nascoste restano: le conta l'esportazione");
    }

    @Test
    void disegnoItalianoAVideo_modelloInvariato() {
        calcola("2025");
        assertEquals("7.260,00 €", cella(c.token, 0, 3));
        assertEquals("0,15", cella(c.token, 0, 7));
        assertEquals("-", cella(c.token, 1, 3));
        assertEquals("7260.0", c.token.getModel().getValueAt(0, 3));
        assertEquals("350,00 €", cella(c.anni, 0, 2));
        assertEquals("350", c.anni.getModel().getValueAt(0, 2));
        assertEquals(13, c.token.getColumnCount(), "nessuna colonna tolta dalla vista");
    }

    @Test
    void senzaCalcoloNonRestaNiente() {
        calcola("2025");
        m.InizioCalcolo();
        ((DefaultTableModel) c.anni.getModel()).setRowCount(0);
        m.FineCalcolo(null);
        assertEquals(0, m.CarteAnni().size());
        assertTrue(testi().contains("Le plusvalenze non sono ancora calcolate"));
    }

    private static String cella(JTable t, int riga, int colonna) {
        return ((JLabel) t.prepareRenderer(t.getCellRenderer(riga, colonna), riga, colonna)).getText();
    }

    /** Il nome di un token arriva dalla blockchain: con {@code <html>} davanti resta testo, nella tabella e nella scheda. */
    @Test
    void nomiDeiToken_maiInterpretatiComeHtml() {
        calcola("2025");
        ((DefaultTableModel) c.token.getModel()).addRow(token("<html><b>X", "0", "0", "0", "0", "1", "1", ""));
        int riga = c.token.getRowCount() - 1;
        for (int i = 0; i <= riga; i++) if ("<html><b>X".equals(c.token.getValueAt(i, 1))) riga = i;
        JLabel l = (JLabel) c.token.prepareRenderer(c.token.getCellRenderer(riga, 1), riga, 1);
        assertNull(l.getClientProperty(javax.swing.plaf.basic.BasicHTML.propertyKey));
        c.token.setRowSelectionInterval(riga, riga);
        List<Component> tutti = new ArrayList<>();
        raccogli(c.pannello, tutti);
        JLabel titolo = (JLabel) tutti.stream().filter(x -> x instanceof JLabel e && e.getText() != null && e.getText().equals("1 <html><b>X")).findFirst().orElse(null);
        assertNotNull(titolo);
        assertEquals(Boolean.TRUE, titolo.getClientProperty("html.disable"));
    }
}
