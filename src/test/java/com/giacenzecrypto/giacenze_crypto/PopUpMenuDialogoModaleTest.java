package com.giacenzecrypto.giacenze_crypto;

import java.awt.Component;
import java.awt.Dialog;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Robot;
import java.awt.event.InputEvent;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JRootPane;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Il menu dei movimenti aperto da un dialogo modale (l'elenco di una scheda della Dashboard, 30/11/2026): con FlatLaf, un
 * {@link JPopupMenu} mostrato con il dialogo stesso come invocante si chiudeva al clic del mouse su una voce senza eseguirla,
 * mentre da tastiera funzionava. {@link Funzioni#PopUp_Invocante} lo aggancia al pannello radice: qui si clicca davvero con
 * un {@link Robot} e si controlla che la voce giri.
 *
 * <p>Serve uno schermo, con le stesse regole di {@link DownloadEseguiBloccanteTest}: saltato se headless o sul desktop Wayland,
 * si lancia sul display virtuale ({@code nocommit/StrumentiTest/avvia-display-virtuale.sh}, poi
 * {@code env -u WAYLAND_DISPLAY -u XDG_SESSION_TYPE DISPLAY=:99 ./mvnw test -Dtest=PopUpMenuDialogoModaleTest}), oppure sul
 * desktop con {@code -Dgui.desktop=true}.
 */
class PopUpMenuDialogoModaleTest {

    private static LookAndFeel lafPrima;

    @BeforeAll
    static void serveLoSchermo() throws Exception {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "Ambiente headless: prova del menu saltata");
        String wayland = System.getenv("WAYLAND_DISPLAY");
        Assumptions.assumeTrue(wayland == null || wayland.isBlank() || Boolean.getBoolean("gui.desktop"),
                "Desktop Wayland: prova del menu saltata, va lanciata sul display virtuale (vedi Javadoc)");
        lafPrima = UIManager.getLookAndFeel();
        SwingUtilities.invokeAndWait(com.formdev.flatlaf.FlatLightLaf::setup);
    }

    @AfterAll
    static void ripristinaIlTema() throws Exception {
        if (lafPrima != null) SwingUtilities.invokeAndWait(() -> {
            try {
                UIManager.setLookAndFeel(lafPrima);
            } catch (Exception e) {
                //Il tema serve solo a questa prova
            }
        });
    }

    @Test
    void invocanteDiUnaFinestraEIlSuoPannelloRadice() throws Exception {
        JDialog d = new JDialog((JFrame) null, "prova");
        try {
            assertInstanceOf(JRootPane.class, Funzioni.PopUp_Invocante(d));
            assertSame(d.getRootPane(), Funzioni.PopUp_Invocante(d));
            JMenuItem voce = new JMenuItem("voce");
            assertSame(voce, Funzioni.PopUp_Invocante(voce), "un componente che non e' una finestra resta quello");
        } finally {
            d.dispose();
        }
    }

    @Test
    void voceCliccataColMouseDaUnDialogoModaleVieneEseguita() throws Exception {
        AtomicBoolean eseguita = new AtomicBoolean();
        JPopupMenu pop = new JPopupMenu();
        for (int i = 0; i < 8; i++) {
            JMenuItem m = new JMenuItem("Voce " + i);
            m.addActionListener(e -> eseguita.set(true));
            pop.add(m);
        }
        JFrame[] f = new JFrame[1];
        JDialog[] d = new JDialog[1];
        try {
            SwingUtilities.invokeAndWait(() -> {
                f[0] = new JFrame("Principale");
                f[0].setBounds(50, 50, 900, 700);
                f[0].setVisible(true);
            });
            Thread.sleep(500);
            //Come nell'applicazione: il menu e' quello della finestra principale, gia' aperto li' almeno una volta
            SwingUtilities.invokeAndWait(() -> pop.show(f[0].getRootPane(), 100, 100));
            Thread.sleep(300);
            SwingUtilities.invokeAndWait(() -> pop.setVisible(false));
            SwingUtilities.invokeLater(() -> {
                d[0] = new JDialog(f[0], "Elenco della Dashboard", Dialog.ModalityType.APPLICATION_MODAL);
                d[0].setBounds(150, 150, 700, 450);
                d[0].setVisible(true);
            });
            long limite = System.currentTimeMillis() + 10_000;
            while ((d[0] == null || !d[0].isShowing()) && System.currentTimeMillis() < limite) Thread.sleep(100);
            assertTrue(d[0] != null && d[0].isShowing(), "il dialogo modale non si e' aperto");
            Thread.sleep(500);

            SwingUtilities.invokeAndWait(() -> pop.show(Funzioni.PopUp_Invocante(d[0]), 20, 20));
            Thread.sleep(500);
            Point[] punto = new Point[1];
            SwingUtilities.invokeAndWait(() -> {
                Component voce = pop.getComponent(3);
                Point s = voce.getLocationOnScreen();
                punto[0] = new Point(s.x + 20, s.y + ((JComponent) voce).getHeight() / 2);
            });
            Robot r = new Robot();
            r.mouseMove(punto[0].x, punto[0].y);
            Thread.sleep(300);
            r.mousePress(InputEvent.BUTTON1_DOWN_MASK);
            r.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
            limite = System.currentTimeMillis() + 5_000;
            while (!eseguita.get() && System.currentTimeMillis() < limite) Thread.sleep(100);
            assertTrue(eseguita.get(), "il clic del mouse sulla voce del menu non l'ha eseguita");
        } finally {
            SwingUtilities.invokeAndWait(() -> {
                pop.setVisible(false);
                if (d[0] != null) d[0].dispose();
                if (f[0] != null) f[0].dispose();
            });
        }
    }
}
