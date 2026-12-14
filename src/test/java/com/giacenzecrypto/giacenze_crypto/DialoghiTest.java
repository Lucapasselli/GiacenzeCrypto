package com.giacenzecrypto.giacenze_crypto;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import javax.swing.JOptionPane;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * I dialoghi di {@link JOptionPane} mostrati con {@link AppDialog} ({@link Dialoghi}): stessi valori di ritorno, così i confronti dei
 * chiamanti restano veri, e nessuna chiamata nuova a {@code JOptionPane.show…} nel codice, perché la sua risposta non andrebbe nel log.
 */
class DialoghiTest {

    @Test
    void iPulsantiRestituisconoLeCostantiDiJOptionPane() {
        assertArrayEquals(new int[]{JOptionPane.YES_OPTION, JOptionPane.NO_OPTION}, Dialoghi.ValoriConferma(JOptionPane.YES_NO_OPTION));
        assertArrayEquals(new int[]{JOptionPane.YES_OPTION, JOptionPane.NO_OPTION, JOptionPane.CANCEL_OPTION},
                Dialoghi.ValoriConferma(JOptionPane.YES_NO_CANCEL_OPTION));
        assertArrayEquals(new int[]{JOptionPane.OK_OPTION, JOptionPane.CANCEL_OPTION}, Dialoghi.ValoriConferma(JOptionPane.OK_CANCEL_OPTION));
        assertArrayEquals(new int[]{JOptionPane.OK_OPTION}, Dialoghi.ValoriConferma(JOptionPane.DEFAULT_OPTION));
        for (int tipo : new int[]{JOptionPane.DEFAULT_OPTION, JOptionPane.YES_NO_OPTION, JOptionPane.YES_NO_CANCEL_OPTION, JOptionPane.OK_CANCEL_OPTION}) {
            assertEquals(Dialoghi.PulsantiConferma(tipo).length, Dialoghi.ValoriConferma(tipo).length);
        }
    }

    @Test
    void ilTestoSempliceSiProteggeLHtmlPerdeITagEsterni() {
        assertEquals("a &lt; b &amp; c", Dialoghi.Corpo("a < b & c"));
        assertEquals("<b>uno</b> due", Dialoghi.Corpo("<html><b>uno</b>\ndue</html>"));
        assertEquals(AppDialog.DialogType.ERROR, Dialoghi.Tipo(JOptionPane.ERROR_MESSAGE));
        assertEquals(AppDialog.DialogType.WARNING, Dialoghi.Tipo(JOptionPane.WARNING_MESSAGE));
        assertEquals(AppDialog.DialogType.INFO, Dialoghi.Tipo(JOptionPane.QUESTION_MESSAGE));
    }

    @Test
    void nessunaChiamataDirettaAJOptionPane() throws Exception {
        List<String> trovate = new ArrayList<>();
        try (Stream<Path> f = Files.walk(Path.of("src/main/java"))) {
            for (Path p : f.filter(x -> x.toString().endsWith(".java") && !x.getFileName().toString().equals("Dialoghi.java")).toList()) {
                int n = 0;
                for (String riga : Files.readAllLines(p)) {
                    n++;
                    String t = riga.trim();
                    if (t.startsWith("//") || t.startsWith("*") || t.startsWith("/*")) continue;
                    if (riga.contains("JOptionPane.show")) trovate.add(p.getFileName() + ":" + n);
                }
            }
        }
        assertTrue(trovate.isEmpty(), "usare Dialoghi.show… al posto di JOptionPane.show…: " + trovate);
    }
}
