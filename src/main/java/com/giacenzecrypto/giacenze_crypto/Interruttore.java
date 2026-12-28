package com.giacenzecrypto.giacenze_crypto;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.BorderFactory;
import javax.swing.JToggleButton;

/**
 * Un interruttore: acceso a destra e blu, spento a sinistra e grigio. È un pulsante vero, quindi si usa anche con la barra spaziatrice, e il suo testo (che non
 * si disegna) è il nome dell'opzione: lo leggono il log e i lettori di schermo.
 */
final class Interruttore extends JToggleButton {

    private static final long serialVersionUID = 1L;
    private static final int LARGO = 34, ALTO = 18;

    Interruttore(String nome, boolean acceso) {
        super(nome, acceso);
        getAccessibleContext().setAccessibleName(nome);
        setBorder(BorderFactory.createEmptyBorder());
        setContentAreaFilled(false);
        setOpaque(false);
        setRolloverEnabled(false);
        setPreferredSize(new Dimension(LARGO + 4, ALTO + 4));
        setMinimumSize(getPreferredSize());
        setMaximumSize(getPreferredSize());
    }

    static Color Blu() {
        return com.formdev.flatlaf.FlatLaf.isLafDark() ? new Color(0x3D7DCA) : new Color(0x1F6FC4);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        Color scheda = MascheraUI.ColoreScheda(), fondo = isSelected() ? Blu() : SchedaUI.Misto(scheda, MascheraUI.ColoreSecondario(), 0.42);
        if (!isEnabled()) fondo = SchedaUI.Misto(scheda, fondo, 0.6);
        int x = (getWidth() - LARGO) / 2, y = (getHeight() - ALTO) / 2;
        if (isFocusOwner()) {
            Color c = SchedaUI.Accento();
            g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 120));
            g.fillRoundRect(x - 2, y - 2, LARGO + 4, ALTO + 4, ALTO + 4, ALTO + 4);
        }
        g.setColor(fondo);
        g.fillRoundRect(x, y, LARGO, ALTO, ALTO, ALTO);
        g.setColor(Color.WHITE);
        g.fillOval(isSelected() ? x + LARGO - ALTO + 2 : x + 2, y + 2, ALTO - 4, ALTO - 4);
        g.dispose();
    }
}
