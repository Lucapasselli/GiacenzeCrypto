package com.giacenzecrypto.giacenze_crypto;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.SwingUtilities;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

/**
 * Le date dei testi (dialoghi, dettagli, maschere) si vedono in formato italiano, e quello che il programma salva, confronta o rilegge
 * resta com'era. La regola è una sola, {@link FunzioniDate#DataItaliana}, provata in {@link DateItalianeTabelleTest}.
 */
class DateItalianeTestiTest {

    /**
     * Chi calcola, importa o archivia non gira mai una data: opzioni e avvisi dei quadri si confrontano con le dichiarazioni già
     * archiviate e le note dei movimenti con le righe già importate, quindi una data girata lì risulterebbe un dato cambiato.
     */
    @Test
    void chiProduceIDatiNonGiraLeDate() throws Exception {
        for (String classe : List.of("Calcoli_PlusvalenzeNew", "Calcoli_RT", "Calcoli_RW", "Calcoli_RW_Derivati", "Calcoli_RW_Fiat",
                "Calcoli_RW_Giacenze", "Dichiarazioni", "DatabaseH2", "MovimentiCrypto", "Importazioni", "ImportazioneGenerica",
                "MiniPay_SpeseCarta", "EtherFi_SpeseCarta", "OKX_SpeseCarta", "Backup_Restore", "Principale_DichiarazioneAnno")) {
            Path p = Path.of("src/main/java/com/giacenzecrypto/giacenze_crypto", classe + ".java");
            assertFalse(new String(Files.readAllBytes(p), StandardCharsets.UTF_8).contains("DataItaliana("), classe);
        }
    }

    /** Il campo <i>Istante della fonte</i> mostra la data italiana e quello che si salva si legge da lì. */
    @Test
    void lIstanteDellaFonteTornaComEra() {
        for (String iso : List.of("2025-03-04 10:22:37", "2025-03-04 10:XX:XX", "")) {
            assertEquals(iso, GUI_ModificaMovimento.IstanteIso(FunzioniDate.DataItaliana(iso)));
        }
        assertEquals("04/03/2025 10:XX:XX", FunzioniDate.DataItaliana("2025-03-04 10:XX:XX"));
        assertEquals("2025-03-04 10:22:37", GUI_ModificaMovimento.IstanteIso("2025-03-04 10:22:37"));
        assertNull(GUI_ModificaMovimento.IstanteIso(null));
    }

    @Test
    void ilDettaglioDellePoolMostraLeDateItaliane() {
        GUI_PoolLiquidita_Pannello.PaginaDettaglio p = new GUI_PoolLiquidita_Pannello.PaginaDettaglio();
        p.Mostra(new Principale_PoolLiquidita.Dettaglio("Restituzione del 2025-03-04 10:22",
                List.of(Principale_PoolLiquidita.RigaDettaglio.Campo("Stato", "Chiusa il 2025-04-01", "aperta il 2025-01-02")), "Calcolo", List.of()));
        List<Component> tutti = Tutti(p, new ArrayList<>());
        assertTrue(tutti.stream().anyMatch(c -> c instanceof JLabel l && "Restituzione del 04/03/2025 10:22".equals(l.getText())));
        String html = tutti.stream().filter(c -> c instanceof JEditorPane).map(c -> ((JEditorPane) c).getText()).collect(Collectors.joining()).replaceAll("\\s+", " ");
        assertTrue(html.contains("Chiusa il 01/04/2025") && html.contains("aperta il 02/01/2025"), html);
    }

    /** Il dialogo mostra le date italiane, ma a chi lo apre torna la voce scelta com'era. */
    @Test
    void ilDialogoMostraLeDateItalianeERestituisceLaVoceComEra() throws Exception {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "Ambiente headless");
        String wayland = System.getenv("WAYLAND_DISPLAY");
        Assumptions.assumeTrue(wayland == null || wayland.isBlank() || Boolean.getBoolean("gui.desktop"), "Desktop Wayland");
        String temaPrima = Principale.tema;
        if (Principale.tema == null) Principale.tema = "chiaro";
        try {
            AtomicReference<AppDialog.DialogResult> esito = new AtomicReference<>();
            Thread t = new Thread(() -> {
                try {
                    SwingUtilities.invokeAndWait(() -> esito.set(AppDialog.builder((Window) null).windowTitle("Backup del 2026-12-23").bodyTitle("Titolo del 2026-12-22")
                            .showTitleInBody(true).theme().type(AppDialog.DialogType.INFO).message("Messaggio del 2026-12-21").details("Dettaglio<br>del 2026-12-20 10:00")
                            .comboField("Quale del 2026-12-19?", "primo del 2026-12-18", "secondo").checkBoxField("Anche il 2026-12-17", false)
                            .action(AppDialog.DialogAction.builder("ok", "Ok").role(AppDialog.ActionRole.PRIMARY).build()).showDialog()));
                } catch (Exception ex) {
                    ex.printStackTrace();
                }
            });
            t.start();
            JDialog d = null;
            for (int i = 0; i < 100 && d == null; i++) {
                Thread.sleep(100);
                for (Window w : Window.getWindows()) if (w instanceof JDialog x && x.isShowing() && x.getTitle().startsWith("Backup del ")) d = x;
            }
            assertNotNull(d, "il dialogo non si è aperto");
            final JDialog dialogo = d;
            StringBuilder visto = new StringBuilder(dialogo.getTitle());
            SwingUtilities.invokeAndWait(() -> {
                for (Component c : Tutti(dialogo.getContentPane(), new ArrayList<>())) {
                    if (c instanceof JLabel l) visto.append('\n').append(l.getText());
                    if (c instanceof JCheckBox b) visto.append('\n').append(b.getText());
                    if (c instanceof JComboBox<?> k) visto.append('\n').append(Voce(k));
                }
                for (Component c : Tutti(dialogo.getContentPane(), new ArrayList<>())) if (c instanceof JButton b && "Ok".equals(b.getText())) b.doClick();
            });
            t.join(10_000);
            for (int g = 17; g <= 23; g++) assertTrue(visto.toString().contains(g + "/12/2026"), "manca il " + g + ": " + visto);
            assertFalse(visto.toString().contains("2026-12-"), visto.toString());
            assertEquals("primo del 2026-12-18", esito.get().getInputValue());
        } finally {
            Principale.tema = temaPrima;
        }
    }

    @SuppressWarnings("unchecked")
    private static String Voce(JComboBox<?> k) {
        JComboBox<Object> c = (JComboBox<Object>) k;
        Component r = c.getRenderer().getListCellRendererComponent(new JList<>(), c.getSelectedItem(), -1, false, false);
        return r instanceof JLabel l ? l.getText() : "";
    }

    private static List<Component> Tutti(Container c, List<Component> r) {
        for (Component x : c.getComponents()) {
            r.add(x);
            if (x instanceof Container k) Tutti(k, r);
        }
        return r;
    }
}
