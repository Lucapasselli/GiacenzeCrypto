package com.giacenzecrypto.giacenze_crypto;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.time.LocalDate;
import javax.swing.JComponent;
import javax.swing.UIManager;

/**
 * L'anno di un conto in dodici mesi (24/12/2026): pieno nei giorni che hanno un estratto, tratteggiato in quelli che non ce l'hanno, vuoto nei
 * giorni dell'anno in corso che devono ancora venire. Solo disegno: i giorni li calcola {@link Principale_CoperturaRapporti}.
 */
final class NastroCopertura extends JComponent {

    private static final long serialVersionUID = 1L;
    private static final String MESI = "GFMAMGLASOND";
    private static final int ALTO = 12;

    private Principale_CoperturaRapporti.Riga riga;
    private Color testo, pieno, buco, separatore;

    NastroCopertura() {
        setPreferredSize(new Dimension(200, 28));
    }

    /**
     * @param suSelezione {@code null} per i colori normali, altrimenti il colore del testo di una riga selezionata: il verde e l'arancio sul
     *                    blu della selezione non si distinguerebbero
     */
    void Di(Principale_CoperturaRapporti.Riga r, Color suSelezione) {
        riga = r;
        Color arancio = SezioniUI.Colore.ARANCIO.Da();
        testo = suSelezione != null ? suSelezione : MascheraUI.ColoreSecondario();
        pieno = suSelezione != null ? suSelezione : SchedaUI.Misto(MascheraUI.ColoreScheda(), SezioniUI.Colore.VERDE.Da(), 0.30);
        buco = suSelezione != null ? suSelezione : arancio;
        separatore = suSelezione != null ? new Color(0, 0, 0, 60) : MascheraUI.ColoreScheda();
    }

    private static Color Velato(Color c, int alfa) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), alfa);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        if (riga == null) return;
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        LocalDate capodanno = LocalDate.of(riga.anno(), 1, 1);
        int w = getWidth() - 1, giorni = capodanno.lengthOfYear();
        Font f = UIManager.getFont("Label.font");
        g.setFont(f.deriveFont(Math.max(9f, f.getSize2D() - 3.5f)));
        FontMetrics m = g.getFontMetrics();
        int alto = Math.min(ALTO, getHeight() / 2), y = getHeight() - alto - 1;

        Shape prima = g.getClip();
        for (Principale_CoperturaRapporti.Intervallo l : riga.lacune()) {
            int x = X(l.dal(), w, giorni), fine = X(l.al().plusDays(1), w, giorni);
            g.setColor(Velato(buco, 34));
            g.fillRect(x, y, fine - x, alto);
            g.clipRect(x, y, fine - x, alto);
            g.setColor(Velato(buco, 150));
            for (int i = x - alto; i < fine; i += 6) g.drawLine(i, y + alto, i + alto, y);
            g.setClip(prima);
        }
        g.setColor(pieno);
        for (Principale_CoperturaRapporti.Intervallo c : riga.coperti()) {
            int x = X(c.dal(), w, giorni);
            //un estratto di un giorno solo si deve comunque vedere
            g.fillRect(x, y, Math.max(2, X(c.al().plusDays(1), w, giorni) - x), alto);
        }
        for (int i = 0; i < 12; i++) {
            int x = X(capodanno.plusMonths(i), w, giorni), fine = X(capodanno.plusMonths(i + 1), w, giorni);
            String mese = MESI.substring(i, i + 1);
            g.setColor(testo);
            g.drawString(mese, x + (fine - x - m.stringWidth(mese)) / 2, y - 3);
            if (i > 0) {
                g.setColor(separatore);
                g.drawLine(x, y, x, y + alto - 1);
            }
        }
        g.dispose();
    }

    /** La posizione di un giorno, anche del 1° gennaio dell'anno dopo (la fine del nastro). */
    private int X(LocalDate giorno, int larghezza, int giorniAnno) {
        long n = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.of(riga.anno(), 1, 1), giorno);
        return (int) Math.round((double) larghezza * n / giorniAnno);
    }
}
