package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JButton;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * I campi aggiuntivi di {@link AppDialog.Builder#extraInputField} e l'area di testo accanto al campo principale (i dialoghi di
 * creazione di un profilo, con i dati facoltativi del contribuente). Serve uno schermo: saltato se headless o su Wayland, come
 * {@link DownloadEseguiBloccanteTest} (display virtuale: {@code nocommit/StrumentiTest/avvia-display-virtuale.sh}).
 */
class AppDialogCampiExtraTest {

    private static String temaPrima;

    @BeforeAll
    static void serveLoSchermo() {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "Ambiente headless");
        String wayland = System.getenv("WAYLAND_DISPLAY");
        Assumptions.assumeTrue(wayland == null || wayland.isBlank() || Boolean.getBoolean("gui.desktop"), "Desktop Wayland");
        temaPrima = Principale.tema;
        if (Principale.tema == null) {
            Principale.tema = "chiaro";
        }
    }

    @AfterAll
    static void ripristinaIlTema() {
        Principale.tema = temaPrima;
    }

    private static void raccogli(Container c, List<Component> fuori) {
        for (Component f : c.getComponents()) {
            fuori.add(f);
            if (f instanceof Container figlio) {
                raccogli(figlio, fuori);
            }
        }
    }

    @Test
    void iCampiExtraEdAreaSiLeggonoAllaChiusura() throws Exception {
        AtomicReference<AppDialog.DialogResult> esito = new AtomicReference<>();
        Thread t = new Thread(() -> esito.set(AppDialog.builder(null)
                .windowTitle("Prova")
                .bodyTitle("Prova")
                .showTitleInBody(true)
                .theme()
                .message("Campi extra")
                .inputField("Nome del profilo", "")
                .inputColumns(30)
                .extraInputField("Nome", "Anna")
                .extraInputField("Cognome", "")
                .extraInputField("Codice fiscale", "")
                .textAreaField("Note", "")
                .textAreaSize(3, 30)
                .checkBoxField("Una casella", true)
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("crea", "Crea").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog()));
        t.start();
        AppDialog d = null;
        for (int i = 0; i < 100 && d == null; i++) {
            Thread.sleep(100);
            for (Window w : Window.getWindows()) {
                if (w instanceof AppDialog a && a.isShowing()) {
                    d = a;
                }
            }
        }
        assertNotNull(d, "il dialogo non si è aperto");
        final AppDialog dialogo = d;
        SwingUtilities.invokeAndWait(() -> {
            List<Component> tutti = new ArrayList<>();
            raccogli(dialogo, tutti);
            List<JTextField> campi = tutti.stream().filter(JTextField.class::isInstance).map(JTextField.class::cast).toList();
            assertEquals(4, campi.size(), "nome del profilo e tre campi extra");
            assertEquals("Anna", campi.get(1).getText(), "il valore iniziale del primo extra");
            campi.get(0).setText("Profilo");
            campi.get(2).setText("Bianchi");
            campi.get(3).setText("ABC123");
            tutti.stream().filter(JTextArea.class::isInstance).map(JTextArea.class::cast).filter(a -> a.isEditable()).findFirst()
                    .orElseThrow().setText("una nota");
            //Il dialogo non esce dallo schermo
            assertTrue(dialogo.getHeight() <= GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds().height,
                    "altezza " + dialogo.getHeight());
            tutti.stream().filter(JButton.class::isInstance).map(JButton.class::cast).filter(b -> "Crea".equals(b.getText()))
                    .findFirst().orElseThrow().doClick();
        });
        t.join(10000);
        AppDialog.DialogResult r = esito.get();
        assertNotNull(r);
        assertTrue(r.isAction("crea"));
        assertEquals("Profilo", r.getInputValue());
        assertEquals("Anna", r.getExtraInputValue(0));
        assertEquals("Bianchi", r.getExtraInputValue(1));
        assertEquals("ABC123", r.getExtraInputValue(2));
        assertEquals("", r.getExtraInputValue(3), "un indice che non esiste dà vuoto");
        assertEquals("una nota", r.getTextAreaValue());
        assertTrue(r.isChecked(0));
    }
}
