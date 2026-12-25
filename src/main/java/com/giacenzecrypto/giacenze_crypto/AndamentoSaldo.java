package com.giacenzecrypto.giacenze_crypto;

import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.function.IntConsumer;
import javax.swing.JComponent;
import javax.swing.UIManager;

/**
 * Il saldo di un conto dopo ogni movimento, una colonna per movimento attorno a quello che porta sotto zero (24/12/2026). Una scala sola sopra e
 * sotto lo zero, il rosso solo per i saldi negativi e la quantità scritta. Una colonna troppo bassa per vedersi resta alta tre punti. Il mouse
 * dice di che movimento si tratta, un clic lo seleziona nella tabella. Solo disegno.
 */
final class AndamentoSaldo extends JComponent {

    private static final long serialVersionUID = 1L;
    private static final int PRIMA = 8, DOPO = 6, LARGA_MAX = 24, PASSO_MAX = 34, SOPRA = 4;

    private final Principale_SaldiNegativi.Serie serie;
    private final int da, quanti;

    /** @param scelto riceve la posizione del movimento cliccato fra quelli della serie */
    AndamentoSaldo(Principale_SaldiNegativi.Serie s, IntConsumer scelto) {
        serie = s;
        da = Math.max(0, s.primo - PRIMA);
        quanti = Math.min(s.passi.size(), s.primo + 1 + DOPO) - da;
        setPreferredSize(new Dimension(100, 104));
        setToolTipText("");
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int i = Colonna(e.getX());
                if (i >= 0) scelto.accept(da + i);
            }
        });
    }

    private double Passo() {
        return Math.min(PASSO_MAX, getWidth() / (double) quanti);
    }

    /** La colonna sotto il mouse, larga quanto tutto il suo spazio, {@code -1} se non ce n'è una. */
    private int Colonna(int x) {
        int i = (int) (x / Passo());
        return x < 0 || i >= quanti ? -1 : i;
    }

    @Override
    public String getToolTipText(MouseEvent e) {
        int i = Colonna(e.getX());
        if (i < 0) return null;
        Principale_SaldiNegativi.Passo p = serie.passi.get(da + i);
        return Principale_SaldiNegativi.Momento(p.ora()) + ", " + Principale_SaldiNegativi.Tipo(p.tipo()) + " " + Principale_SaldiNegativi.Quantita(p.qta())
                + ", saldo " + Principale_SaldiNegativi.Quantita(p.saldo());
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(UIManager.getFont("Label.font").deriveFont(Math.max(10f, UIManager.getFont("Label.font").getSize2D() - 1.5f)));
        FontMetrics m = g.getFontMetrics();
        int w = getWidth(), h = getHeight() - SOPRA - 2 * m.getHeight() - 6;
        double max = 0, min = 0;
        for (int i = 0; i < quanti; i++) {
            double q = serie.passi.get(da + i).saldo().doubleValue();
            max = Math.max(max, q);
            min = Math.min(min, q);
        }
        double tutto = max - min == 0 ? 1 : max - min, passo = Passo();
        int zero = Math.min(SOPRA + h - 4, SOPRA + (int) Math.round(h * max / tutto)), larga = (int) Math.max(2, Math.min(LARGA_MAX, passo - Math.min(4, passo / 3))), px = 0;
        for (int i = 0; i < quanti; i++) {
            Principale_SaldiNegativi.Passo p = serie.passi.get(da + i);
            boolean sotto = p.saldo().signum() < 0;
            int x = (int) (i * passo) + 1, alta = p.saldo().signum() == 0 ? 0 : Math.max(3, (int) Math.round(h * Math.abs(p.saldo().doubleValue()) / tutto));
            if (da + i == serie.primo) px = x;
            if (alta == 0) continue;
            //arrotondata solo dalla parte del valore, piatta sullo zero
            Shape prima = g.getClip();
            g.clipRect(0, sotto ? zero : 0, w, sotto ? getHeight() - zero : zero);
            g.setColor(sotto ? SezioniUI.Colore.ROSSO.Da() : SchedaUI.Misto(SezioniUI.Colore.BLU.Da(), MascheraUI.ColoreScheda(), 0.75));
            g.fill(new RoundRectangle2D.Double(x, sotto ? zero - 4 : zero - alta, larga, alta + 4, 6, 6));
            g.setClip(prima);
        }
        g.setColor(MascheraUI.ColoreSecondario());
        g.drawLine(0, zero, w, zero);
        if (quanti * passo + 8 + m.stringWidth("zero") < w) g.drawString("zero", w - m.stringWidth("zero"), zero - 4);
        String uno = Principale_SaldiNegativi.Quantita(serie.Sotto().saldo()) + " " + serie.moneta, due = "il " + Principale_SaldiNegativi.Giorno(serie.Sotto().ora());
        int tx = Math.max(0, Math.min(px, w - Math.max(m.stringWidth(uno), m.stringWidth(due)))), ty = SOPRA + h + m.getAscent() + 4;
        g.setColor(UIManager.getColor("Label.foreground"));
        g.drawString(uno, tx, ty);
        g.setColor(MascheraUI.ColoreSecondario());
        g.drawString(due, tx, ty + m.getHeight());
        g.dispose();
    }
}
