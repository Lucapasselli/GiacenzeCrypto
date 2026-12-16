package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import org.junit.jupiter.api.Test;

/**
 * La disposizione della scheda <i>Giacenze a data</i> ({@link Principale_GiacenzeaData_Maschera}): le somme dei riquadri, il formato
 * italiano e, soprattutto, che nessun componente della scheda si perda nella ricostruzione (era la preoccupazione: tenere tutte le
 * funzioni). Dati inventati.
 */
class Principale_GiacenzeaData_MascheraTest {

    private static DefaultTableModel modello() {
        DefaultTableModel m = new DefaultTableModel(new Object[0][0], new String[13]);
        // nome, rete, address, tipo, qta, valore, costo, valore unitario, costo unitario, plus/minus, errori
        m.addRow(new Object[] {"BTC", "", "", "Crypto", "0.1099", 8159.53, 4706.10, 74245.01, 42821.656, 3453.43, "", "", ""});
        m.addRow(new Object[] {"EUR", "", "", "FIAT", "10785", 10785.0, 0.0, null, null, null, "", "", ""});
        m.addRow(new Object[] {"ZZDEMO", "", "", "Crypto", "1000", 0.0, 0.0, null, 0.0, null, "Token senza prezzo", "", ""});
        m.addRow(new Object[] {"USDC", "", "", "Crypto", "200", 169.45, 0.0, 0.84, 0.0, -20.5, "", "", ""});
        return m;
    }

    @Test
    void somme_costoPlusMinusETokenSenzaPrezzo() {
        Principale_GiacenzeaData_Maschera.Somme s = Principale_GiacenzeaData_Maschera.Somme(modello());
        assertEquals(4, s.righe());
        assertEquals(0, new BigDecimal("4706.10").compareTo(s.costo()), "costo " + s.costo());
        assertEquals(0, new BigDecimal("3432.93").compareTo(s.plus()), "plus " + s.plus() + ": 3453,43 meno 20,50, il valore assente vale zero");
        assertEquals(1, s.senzaPrezzo());
        assertEquals("ZZDEMO", s.primoSenzaPrezzo());
    }

    @Test
    void somme_leRigheDelContoDerivatiNonEntrano_comeNelTotaleCripto() {
        DefaultTableModel m = modello();
        m.addRow(new Object[] {"BTC" + ContoDerivati.SUFFISSO_CHIAVE, "", "", "Crypto", "1", 1000.0, 900.0, 1.0, 1.0, 100.0, "", "", ""});
        Principale_GiacenzeaData_Maschera.Somme s = Principale_GiacenzeaData_Maschera.Somme(m);
        assertEquals(4, s.righe(), "la riga del conto derivati non si conta");
        assertEquals(0, new BigDecimal("4706.10").compareTo(s.costo()));
    }

    @Test
    void somme_ilTotaleSiDividePerCriptoEFiat() {
        Principale_GiacenzeaData_Maschera.Somme s = Principale_GiacenzeaData_Maschera.Somme(modello());
        assertEquals(0, new BigDecimal("8328.98").compareTo(s.valoreCripto()), "cripto " + s.valoreCripto() + ": BTC, ZZDEMO a zero e USDC");
        assertEquals(0, new BigDecimal("10785").compareTo(s.valoreFiat()), "fiat " + s.valoreFiat());
        assertEquals(1, s.righeFiat());
        assertEquals("Cripto 8.328,98 € · FIAT 10.785,00 €", Principale_GiacenzeaData_Maschera.NotaTotale(s));
    }

    @Test
    void notaDelTotale_senzaFiatDiceQuanteRigheCiSono() {
        DefaultTableModel m = modello();
        m.removeRow(1);
        Principale_GiacenzeaData_Maschera.Somme s = Principale_GiacenzeaData_Maschera.Somme(m);
        assertEquals(0, s.righeFiat());
        assertEquals("3 token in elenco", Principale_GiacenzeaData_Maschera.NotaTotale(s));
        assertEquals(" ", Principale_GiacenzeaData_Maschera.NotaTotale(Principale_GiacenzeaData_Maschera.Somme(
                new DefaultTableModel(new Object[0][0], new String[13]))));
    }

    @Test
    void somme_elencoVuoto() {
        Principale_GiacenzeaData_Maschera.Somme s = Principale_GiacenzeaData_Maschera.Somme(new DefaultTableModel(new Object[0][0], new String[13]));
        assertEquals(0, s.righe());
        assertEquals(0, s.senzaPrezzo());
        assertEquals(0, BigDecimal.ZERO.compareTo(s.costo()));
    }

    @Test
    void euro_formatoItaliano_trattinoSeNonEUnNumero() {
        assertEquals("27.251,61 €", Principale_GiacenzeaData_Maschera.Euro("27251.61"));
        assertEquals("0,00 €", Principale_GiacenzeaData_Maschera.Euro("0"));
        assertEquals("-12,50 €", Principale_GiacenzeaData_Maschera.Euro(" -12.5 "));
        assertEquals("-", Principale_GiacenzeaData_Maschera.Euro("abc"));
        assertEquals("-", Principale_GiacenzeaData_Maschera.Euro(""));
    }

    private static JComponent nuovo(Class<?> tipo) throws Exception {
        if (tipo == JComboBox.class) return new JComboBox<String>();
        if (tipo == com.toedter.calendar.JDateChooser.class) return new com.toedter.calendar.JDateChooser();
        return (JComponent) tipo.getDeclaredConstructor().newInstance();
    }

    private static void raccogli(java.awt.Container c, List<String> testi) {
        for (java.awt.Component x : c.getComponents()) {
            if (x instanceof JLabel l) testi.add(l.getText());
            if (x instanceof java.awt.Container k) raccogli(k, testi);
        }
    }

    @Test
    void ricostruzione_ognuComponenteDellaSchedaFinisceNellaMaschera() throws Exception {
        Principale_GiacenzeaData_Maschera.Componenti c = new Principale_GiacenzeaData_Maschera.Componenti();
        List<Field> campi = new ArrayList<>();
        for (Field f : Principale_GiacenzeaData_Maschera.Componenti.class.getDeclaredFields()) {
            f.setAccessible(true);
            f.set(c, nuovo(f.getType()));
            campi.add(f);
        }
        assertTrue(campi.size() >= 36, "componenti elencati: " + campi.size());
        // gli oggetti veri della scheda stanno in un pannello della vecchia disposizione: la ricostruzione li sposta
        JPanel vecchio = c.pannello;
        for (Field f : campi) {
            if (f.get(c) != c.pannello) vecchio.add((JComponent) f.get(c));
        }
        Principale_GiacenzeaData_Maschera m = Principale_GiacenzeaData_Maschera.Ricostruisci(c);
        assertNotNull(m);
        // i due campi dei totali e le quattro caselle non si vedono: restano i componenti veri (il calcolo scrive nei campi, i gestori
        // stanno sulle caselle), la maschera ascolta i primi e mostra le seconde come pillole
        Set<String> sorgenti = Set.of("totaliField", "derivatiField", "mostraQtaZero", "nascondiScam", "microsaldi", "filtraQtaNegative");
        for (Field f : campi) {
            if (f.get(c) == c.pannello || sorgenti.contains(f.getName())) continue;
            // i controlli del dettaglio stanno nella riga delle schede (proprietà FlatLaf JTabbedPane.trailingComponent): senza il look and feel
            // FlatLaf non li aggiunge alla gerarchia, quindi si guarda anche li'
            JComponent trailing = (JComponent) c.tabbedDettaglio.getClientProperty("JTabbedPane.trailingComponent");
            boolean visto = SwingUtilities.isDescendingFrom((JComponent) f.get(c), c.pannello)
                    || trailing != null && SwingUtilities.isDescendingFrom((JComponent) f.get(c), trailing);
            assertTrue(visto, f.getName() + " non e' nella maschera");
        }
        c.totaliField.setText("27251.61");
        c.derivatiField.setText("-120.5");
        SwingUtilities.invokeAndWait(() -> { });
        List<String> testi = new ArrayList<>();
        raccogli(c.pannello, testi);
        assertTrue(testi.contains("27.251,61 €"), "il riquadro del totale cripto segue il campo: " + testi);
        assertTrue(testi.contains("-120,50 €"), "il riquadro dei derivati segue il campo: " + testi);
        assertEquals(4, m.pillole.size(), "una pillola per ogni casella");
        // i riquadri si aggiornano senza errori anche con l'elenco vuoto e con righe
        m.AggiornaRiepilogo(new DefaultTableModel(new Object[0][0], new String[13]));
        m.AggiornaRiepilogo(modello());
    }

    @Test
    void pillole_seguonoLeCaselle_eLeCaselleSeguonoLePillole() throws Exception {
        Principale_GiacenzeaData_Maschera.Componenti c = new Principale_GiacenzeaData_Maschera.Componenti();
        for (Field f : Principale_GiacenzeaData_Maschera.Componenti.class.getDeclaredFields()) {
            f.setAccessible(true);
            f.set(c, nuovo(f.getType()));
        }
        for (Field f : Principale_GiacenzeaData_Maschera.Componenti.class.getDeclaredFields()) {
            if (f.get(c) != c.pannello) c.pannello.add((JComponent) f.get(c));
        }
        c.mostraQtaZero.setText("Mostra Giacenze a Zero");
        int[] azioni = {0};
        c.mostraQtaZero.addActionListener(e -> azioni[0]++);
        Principale_GiacenzeaData_Maschera m = Principale_GiacenzeaData_Maschera.Ricostruisci(c);
        javax.swing.JToggleButton pillola = m.pillole.get(0);
        assertEquals("Mostra Giacenze a Zero", pillola.getText());
        assertFalse(c.mostraQtaZero.isSelected());
        pillola.doClick(0);
        assertTrue(c.mostraQtaZero.isSelected(), "il clic sulla pillola preme la casella");
        assertTrue(pillola.isSelected());
        assertEquals(1, azioni[0], "partono i gestori della casella, una volta");
        c.mostraQtaZero.setSelected(false);
        assertFalse(pillola.isSelected(), "un cambio fatto dal programma si vede sulla pillola");
        c.mostraQtaZero.setEnabled(false);
        assertFalse(pillola.isEnabled());
        c.mostraQtaZero.setText("Altro testo");
        assertEquals("Altro testo", pillola.getText());
    }

    @Test
    void sorgente_ogniComponenteGiacenzeADataDiPrincipaleENelMetodoCheCostruisceLaMaschera() throws Exception {
        String src = Files.readString(Path.of("src/main/java/com/giacenzecrypto/giacenze_crypto/Principale.java"), StandardCharsets.UTF_8);
        int inizio = src.indexOf("private void GiacenzeaData_CostruisciMaschera()");
        assertTrue(inizio > 0, "metodo GiacenzeaData_CostruisciMaschera non trovato");
        String metodo = src.substring(inizio, src.indexOf("GiacenzeaData_Maschera = Principale_GiacenzeaData_Maschera.Ricostruisci(c);", inizio));
        // componenti che la scheda non mostra direttamente: stanno dentro un altro (il pannello del grafico e la scroll del dettaglio dentro le schede)
        Set<String> dentroAltri = Set.of("GiacenzeaData_ScrollPaneDettaglioMovimenti");
        Pattern dich = Pattern.compile("private (?:javax\\.swing\\.(?:JButton|JCheckBox|JComboBox<String>|JLabel|JTextField|JScrollPane|JTabbedPane)"
                + "|com\\.toedter\\.calendar\\.JDateChooser) ([Gg]iacenzea?[Dd]ata_\\w+);");
        Matcher mm = dich.matcher(src);
        List<String> mancanti = new ArrayList<>();
        int controllati = 0;
        while (mm.find()) {
            String nome = mm.group(1);
            if (dentroAltri.contains(nome)) continue;
            controllati++;
            if (!metodo.contains("= " + nome + ";")) mancanti.add(nome);
        }
        assertTrue(controllati >= 36, "componenti controllati: " + controllati);
        assertTrue(mancanti.isEmpty(), "componenti della scheda non passati alla maschera: " + mancanti);
        assertFalse(metodo.isBlank());
    }
}
