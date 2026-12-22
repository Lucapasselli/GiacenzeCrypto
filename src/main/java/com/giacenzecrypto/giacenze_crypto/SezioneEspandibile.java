package com.giacenzecrypto.giacenze_crypto;

import com.formdev.flatlaf.extras.FlatSVGIcon;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * Una sezione con un'intestazione sempre visibile e un contenuto che si apre e si chiude con un clic sull'intestazione, o con Invio e
 * la barra spaziatrice quando l'intestazione ha il fuoco (21/12/2026). Nello stile delle schede di {@link MascheraUI}: fondo e bordo dal
 * tema, freccia a sinistra. I pulsanti messi nell'intestazione funzionano senza aprire o chiudere la sezione.
 */
final class SezioneEspandibile extends JPanel {

    private static final long serialVersionUID = 1L;

    private final JPanel Intestazione = new JPanel(new BorderLayout(10, 0));
    private final JLabel Freccia = new JLabel();
    private final JComponent Corpo;
    private final Consumer<Boolean> AlCambio;
    private final JComponent Destra;
    private boolean Aperta;

    /**
     * @param sinistra il contenuto dell'intestazione dopo la freccia: titolo e riassunto
     * @param destra   quello che sta a destra dell'intestazione (numeri principali, un pulsante), {@code null} se niente
     * @param corpo    il contenuto che si apre
     * @param aperta   se la sezione nasce aperta
     * @param alCambio chiamato con il nuovo stato a ogni apertura o chiusura, {@code null} se non serve
     */
    SezioneEspandibile(JComponent sinistra, JComponent destra, JComponent corpo, boolean aperta, Consumer<Boolean> alCambio) {
        super(new BorderLayout());
        this.Corpo = corpo;
        this.AlCambio = alCambio;
        setBackground(MascheraUI.ColoreScheda());
        setBorder(BorderFactory.createLineBorder(MascheraUI.ColoreBordo()));
        setAlignmentX(LEFT_ALIGNMENT);

        Intestazione.setOpaque(false);
        Intestazione.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 12));
        Intestazione.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        Intestazione.setFocusable(true);
        Intestazione.setToolTipText("Clic per aprire o chiudere");
        JPanel sx = new JPanel(new BorderLayout(8, 0));
        sx.setOpaque(false);
        Freccia.setVerticalAlignment(JLabel.TOP);
        sx.add(Freccia, BorderLayout.WEST);
        sinistra.setOpaque(false);
        sx.add(sinistra, BorderLayout.CENTER);
        Intestazione.add(sx, BorderLayout.CENTER);
        if (destra != null) {
            destra.setOpaque(false);
            Intestazione.add(destra, BorderLayout.EAST);
        }
        this.Destra = destra;
        add(Intestazione, BorderLayout.NORTH);

        corpo.setOpaque(false);
        JPanel contenitore = new JPanel(new BorderLayout());
        contenitore.setOpaque(false);
        contenitore.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, MascheraUI.ColoreBordo()),
                BorderFactory.createEmptyBorder(8, 34, 10, 12)));
        contenitore.add(corpo, BorderLayout.CENTER);
        add(contenitore, BorderLayout.CENTER);

        MouseAdapter clic = new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                Intestazione.requestFocusInWindow();
                ImpostaAperta(!Aperta);
            }
        };
        Intestazione.addMouseListener(clic);
        //anche il titolo e i numeri dell'intestazione aprono la sezione: le etichette non prendono i clic dei pulsanti
        AggiungiClic(sx, clic);
        if (Destra != null) AggiungiClic(Destra, clic);
        Intestazione.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_SPACE || e.getKeyCode() == KeyEvent.VK_ENTER) ImpostaAperta(!Aperta);
            }
        });
        Aperta = !aperta;
        ImpostaAperta(aperta, false);
    }

    private static void AggiungiClic(java.awt.Container c, MouseAdapter clic) {
        for (java.awt.Component x : c.getComponents()) {
            if (x instanceof javax.swing.AbstractButton || x instanceof javax.swing.text.JTextComponent) continue;
            if (x instanceof JLabel && "Spiegazione".equals(((JLabel) x).getAccessibleContext().getAccessibleName())) continue;
            x.addMouseListener(clic);
            if (x instanceof java.awt.Container cc) AggiungiClic(cc, clic);
        }
    }

    boolean Aperta() {
        return Aperta;
    }

    void ImpostaAperta(boolean aperta) {
        ImpostaAperta(aperta, true);
    }

    private void ImpostaAperta(boolean aperta, boolean avvisa) {
        if (aperta == Aperta) return;
        Aperta = aperta;
        Freccia.setIcon(new FlatSVGIcon(aperta ? "Images/ChevronGiu.svg" : "Images/ChevronDestra.svg", 18, 18));
        Corpo.getParent().setVisible(aperta);
        Intestazione.getAccessibleContext().setAccessibleDescription(aperta ? "aperta" : "chiusa");
        revalidate();
        repaint();
        if (avvisa && AlCambio != null) AlCambio.accept(aperta);
    }

    @Override
    public Dimension getMaximumSize() {
        //nel BoxLayout verticale la sezione prende tutta la larghezza e solo l'altezza che le serve
        return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
    }
}
