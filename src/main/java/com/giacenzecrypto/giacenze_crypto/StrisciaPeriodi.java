package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale_GruppiWalletRW.*;

import com.giacenzecrypto.giacenze_crypto.Principale_GruppiVista.Gruppo;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.JComponent;

/**
 * I periodi di un gruppo disegnati sugli anni (27/12/2026): sopra le cripto, con chi paga il bollo, sotto la liquidità con il suo Stato. Solo disegno: gli stessi
 * periodi sono scritti sotto, e il mouse li nomina.
 */
final class StrisciaPeriodi extends JComponent {

    private static final long serialVersionUID = 1L;
    private static final int ALTA = 22, RIGA = 30, SOPRA = 4, ANNI = 6;

    /** Una barra già a posto. */
    private record Barra(int da, int a, int y, String testo, Finestra periodo) {
    }

    private final transient Gruppo gruppo;
    private final transient LocalDate segno, oggi;
    private final int primoAnno;
    private transient List<Barra> barre = List.of();

    /**
     * @param segno un giorno da mettere in evidenza, {@code null} per nessuno
     * @param clic riceve la riga del periodo cliccato, {@code null} se non si clicca
     */
    StrisciaPeriodi(Gruppo gruppo, LocalDate segno, LocalDate oggi, Consumer<String[]> clic) {
        this.gruppo = gruppo;
        this.segno = segno;
        this.oggi = oggi;
        LocalDate nasce = gruppo.Nasce();
        primoAnno = Math.max(oggi.getYear() - ANNI + 1, Math.min(nasce == null ? oggi.getYear() : nasce.getYear(), oggi.getYear() - 1));
        setPreferredSize(new Dimension(100, SOPRA + 2 * RIGA + 20));
        setToolTipText("");
        if (clic == null) return;
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                Barra b = Sotto(e);
                if (b != null && b.periodo != null) clic.accept(b.periodo.riga);
            }
        });
    }

    @Override
    public javax.accessibility.AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new AccessibleJComponent() {
                private static final long serialVersionUID = 1L;
            };
            accessibleContext.setAccessibleName("I periodi di " + gruppo.nome() + " dal " + primoAnno + " al " + oggi.getYear());
        }
        return accessibleContext;
    }

    private Barra Sotto(MouseEvent e) {
        for (Barra b : barre) if (e.getX() >= b.da && e.getX() <= b.a && e.getY() >= b.y && e.getY() <= b.y + ALTA) return b;
        return null;
    }

    @Override
    public String getToolTipText(MouseEvent e) {
        Barra b = Sotto(e);
        return b == null ? null : SchedaUI.Suggerimento((b.periodo == null ? "" : Principale_GruppiVista.Quando(b.periodo) + "\n") + b.testo);
    }

    private int X(LocalDate d, int sinistra, int largo) {
        long inizio = LocalDate.of(primoAnno, 1, 1).toEpochDay(), fine = LocalDate.of(oggi.getYear() + 1, 1, 1).toEpochDay();
        double t = (d.toEpochDay() - inizio) / (double) (fine - inizio);
        return sinistra + (int) Math.round(largo * Math.max(0, Math.min(1, t)));
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Object h = java.awt.Toolkit.getDefaultToolkit().getDesktopProperty("awt.font.desktophints");
            if (h instanceof Map<?, ?> m) g.addRenderingHints(m);
            g.setFont(MascheraUI.EtichettaPiccola("0").getFont());
            FontMetrics f = g.getFontMetrics();
            int sinistra = f.stringWidth("Liquidità") + 10, largo = getWidth() - sinistra - 1, sotto = SOPRA + 2 * RIGA;
            for (int a = primoAnno; a <= oggi.getYear(); a++) {
                int x = X(LocalDate.of(a, 1, 1), sinistra, largo), fine = X(LocalDate.of(a + 1, 1, 1), sinistra, largo);
                g.setColor(SchedaUI.Misto(MascheraUI.ColoreScheda(), MascheraUI.ColoreBordo(), 0.4));
                g.drawLine(x, 0, x, sotto);
                g.setColor(MascheraUI.ColoreSecondario());
                g.drawString(String.valueOf(a), x + (fine - x - f.stringWidth(String.valueOf(a))) / 2, sotto + 15);
            }
            barre = Barre(sinistra, largo);
            for (Barra b : barre) Disegna(g, f, b);
            g.setColor(MascheraUI.ColoreSecondario());
            g.drawString("Cripto", 0, SOPRA + 16);
            g.drawString("Liquidità", 0, SOPRA + RIGA + 16);
            if (segno != null) {
                int x = X(segno, sinistra, largo);
                g.setColor(Principale_GiacenzeaData_Maschera.Arancio());
                g.setStroke(new BasicStroke(2f));
                g.drawLine(x, 0, x, sotto);
            }
        } finally {
            g.dispose();
        }
    }

    private List<Barra> Barre(int sinistra, int largo) {
        List<Barra> l = new ArrayList<>();
        LocalDate nasce = gruppo.Nasce() == null ? LocalDate.of(primoAnno, 1, 1) : gruppo.Nasce(), fineAnno = LocalDate.of(oggi.getYear(), 12, 31);
        for (String tipo : List.of(TIPO_CRYPTO, TIPO_FIAT)) {
            boolean cripto = tipo.equals(TIPO_CRYPTO);
            int y = SOPRA + (cripto ? 0 : RIGA);
            List<Finestra> f = gruppo.Finestre(tipo);
            if (f.isEmpty()) l.add(new Barra(X(nasce, sinistra, largo), sinistra + largo, y, cripto ? gruppo.bollo() ? "Bollo già pagato" : "Un periodo solo" : "Nessun dato", null));
            for (Finestra p : f) {
                LocalDate da = p.inizio == null ? nasce : p.inizio, a = p.fine == null ? fineAnno : p.fine;
                String stato = Principale_GruppiVista.Paese(p.riga[COL_STATO_ESTERO]);
                l.add(new Barra(X(da, sinistra, largo), Math.max(X(da, sinistra, largo) + 2, X(a.plusDays(1), sinistra, largo) - 1), y,
                        cripto ? Pagato(p) ? "Bollo già pagato" : "Bollo tuo" : stato.isEmpty() ? "Senza Stato estero" : stato, p));
            }
        }
        return l;
    }

    private static boolean Pagato(Finestra p) {
        return BOLLO_SI.equals(p.riga[COL_BOLLO]);
    }

    private void Disegna(Graphics2D g, FontMetrics f, Barra b) {
        boolean cripto = b.y == SOPRA, vuota = !cripto && b.periodo == null, pagato = cripto && (b.periodo == null ? gruppo.bollo() : Pagato(b.periodo));
        Color verde = new Color(0x2E7D32), blu = Interruttore.Blu();
        if (vuota) {
            g.setColor(SchedaUI.Misto(MascheraUI.ColoreScheda(), MascheraUI.ColoreBordo(), 0.6));
            g.drawRoundRect(b.da, b.y, b.a - b.da, ALTA, 6, 6);
            g.setColor(MascheraUI.ColoreSecondario());
        } else {
            g.setColor(cripto ? pagato ? verde : blu : SchedaUI.Misto(blu, new Color(0x808080), 0.4));
            g.fillRoundRect(b.da, b.y, b.a - b.da, ALTA, 6, 6);
            g.setColor(Color.WHITE);
        }
        if (f.stringWidth(b.testo) + 12 < b.a - b.da) g.drawString(b.testo, b.da + 7, b.y + 15);
    }
}
