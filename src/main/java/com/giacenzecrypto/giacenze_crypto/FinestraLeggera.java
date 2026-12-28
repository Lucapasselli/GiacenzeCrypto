package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.EventQueue;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.UIManager;

/**
 * Un riquadro che si apre sopra la finestra e si chiude con Esc o premendo altrove: la scelta del periodo e <i>Vai a</i>. Non è un
 * {@code JPopupMenu} perché dentro ci sono campi di testo e il calendario, che è a sua volta un popup e chiuderebbe quello che lo contiene.
 */
class FinestraLeggera extends JDialog {

    private static final long serialVersionUID = 1L;
    /** Quando si è chiusa l'ultima volta: il clic sul pulsante che l'ha aperta la chiude, e non deve riaprirla subito. */
    private static long chiusa;

    FinestraLeggera(Window di, String nome, JComponent contenuto) {
        super(di, nome, ModalityType.MODELESS);
        setUndecorated(true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(MascheraUI.ColoreScheda());
        p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(SchedaUI.Misto(MascheraUI.ColoreBordo(), UIManager.getColor("Label.foreground"), 0.75)),
                BorderFactory.createEmptyBorder(14, 16, 14, 16)));
        p.add(contenuto, BorderLayout.CENTER);
        setContentPane(p);
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "chiudi");
        getRootPane().getActionMap().put("chiudi", new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                dispose();
            }
        });
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                chiusa = System.currentTimeMillis();
            }
        });
        addWindowFocusListener(new WindowAdapter() {
            @Override
            public void windowLostFocus(WindowEvent e) {
                //il calendario può essere una finestra a sé, figlia di questa
                for (Window w = e.getOppositeWindow(); w != null; w = w.getOwner()) if (w == FinestraLeggera.this) return;
                dispose();
            }
        });
    }

    /** Vero se il clic di adesso è quello che ne ha appena chiusa una. Un tasto (Esc e subito Ctrl+K) la riapre invece sempre. */
    static boolean AppenaChiusa() {
        return EventQueue.getCurrentEvent() instanceof MouseEvent && System.currentTimeMillis() - chiusa < 250;
    }

    /** Apre il riquadro in quel punto dello schermo, spostato quanto serve perché ci stia per intero. */
    void Apri(Point dove) {
        pack();
        Dimension d = getSize();
        Rectangle s = getOwner() == null ? new Rectangle(0, 0, Integer.MAX_VALUE, Integer.MAX_VALUE) : getOwner().getGraphicsConfiguration().getBounds();
        setLocation(Math.max(s.x, Math.min(dove.x, s.x + s.width - d.width)), Math.max(s.y, Math.min(dove.y, s.y + s.height - d.height)));
        setVisible(true);
    }
}
