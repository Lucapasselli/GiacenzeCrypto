package com.giacenzecrypto.giacenze_crypto;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import javax.swing.JComponent;
import javax.swing.UIManager;

/**
 * Il saldo di ogni giorno di un conto in euro, in un periodo (26/12/2026), lo stesso da cui viene la giacenza media: una linea a gradini, perché fra un movimento e l'altro non cambia. Rossa sotto
 * zero. Dopo l'ultimo giorno che si conosce la linea si ferma. Il mouse dice il saldo del giorno, un clic lo sceglie. Solo disegno.
 */
final class AndamentoConto extends JComponent {

    private static final long serialVersionUID = 1L;
    private static final int SOPRA = 6;

    private final transient TreeMap<LocalDate, BigDecimal> saldi;
    private final transient BigDecimal prima;
    private final LocalDate dal, al, fino;
    private final long giorni;
    private double max, min;
    private final double passo;
    private int sinistra;

    /**
     * @param saldi il saldo dei giorni in cui cambia
     * @param prima il saldo prima del primo di quei giorni
     * @param oggi dopo questo giorno non si disegna niente
     * @param scelto riceve il giorno cliccato
     */
    AndamentoConto(TreeMap<LocalDate, BigDecimal> saldi, BigDecimal prima, LocalDate dal, LocalDate al, LocalDate oggi, Consumer<LocalDate> scelto) {
        this.saldi = saldi;
        this.prima = prima;
        this.dal = dal;
        this.al = al;
        fino = oggi.isBefore(al) ? oggi : al;
        giorni = Math.max(1, ChronoUnit.DAYS.between(dal, al) + 1);
        max = Saldo(dal).doubleValue();
        min = max;
        if (!fino.isBefore(dal)) {
            for (BigDecimal b : saldi.subMap(dal, true, fino, true).values()) {
                max = Math.max(max, b.doubleValue());
                min = Math.min(min, b.doubleValue());
            }
        }
        max = Math.max(0, max);
        min = Math.min(0, min);
        passo = Passo(max - min);
        //la linea più alta sta sotto una riga di riferimento, e la scala comincia sempre da zero
        max = Math.max(passo, Math.ceil(max / passo) * passo);
        setPreferredSize(new Dimension(100, 122));
        setToolTipText("");
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                LocalDate g = Giorno(e.getX());
                if (g != null) scelto.accept(g);
            }
        });
    }

    /** La distanza fra due righe di riferimento: 1, 2 o 5 seguito da zeri, in modo che le righe siano da due a cinque. */
    static double Passo(double ampiezza) {
        if (ampiezza <= 0) return 1;
        double p = Math.pow(10, Math.floor(Math.log10(ampiezza)));
        double quante = ampiezza / p;
        return quante <= 1.5 ? p / 2 : quante <= 4 ? p : quante <= 8 ? p * 2 : p * 5;
    }

    private BigDecimal Saldo(LocalDate g) {
        Map.Entry<LocalDate, BigDecimal> e = saldi.floorEntry(g);
        return e == null ? prima : e.getValue();
    }

    private double Larga() {
        return Math.max(1, getWidth() - sinistra - 2);
    }

    private double X(LocalDate g) {
        return sinistra + Larga() * ChronoUnit.DAYS.between(dal, g) / giorni;
    }

    /** Il giorno sotto il mouse, {@code null} fuori dal grafico o dopo l'ultimo che si conosce. */
    private LocalDate Giorno(int x) {
        if (x < sinistra) return null;
        LocalDate g = dal.plusDays((long) ((x - sinistra) / Larga() * giorni));
        return g.isAfter(fino) ? null : g;
    }

    @Override
    public String getToolTipText(MouseEvent e) {
        LocalDate g = Giorno(e.getX());
        return g == null ? null : FunzioniDate.DataItaliana(g.toString()) + ", " + SezioniUI.ConSimbolo(Saldo(g));
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(UIManager.getFont("Label.font").deriveFont(Math.max(10f, UIManager.getFont("Label.font").getSize2D() - 1.5f)));
        FontMetrics m = g.getFontMetrics();
        sinistra = Math.max(m.stringWidth(Etichetta(max)), m.stringWidth(Etichetta(Math.ceil(min / passo) * passo))) + 8;
        double alto = getHeight() - SOPRA - m.getHeight() - 8, scala = alto / (max - min);
        int zero = SOPRA + (int) Math.round(max * scala);
        for (double y = Math.ceil(min / passo) * passo; y <= max + passo / 100; y += passo) {
            int py = SOPRA + (int) Math.round((max - y) * scala);
            boolean aZero = Math.abs(y) < passo / 100;
            g.setColor(aZero ? MascheraUI.ColoreSecondario() : SchedaUI.Misto(MascheraUI.ColoreScheda(), MascheraUI.ColoreBordo(), 0.35));
            g.drawLine(sinistra, py, getWidth() - 2, py);
            g.setColor(MascheraUI.ColoreSecondario());
            String t = Etichetta(aZero ? 0 : y);
            g.drawString(t, sinistra - 6 - m.stringWidth(t), py + m.getAscent() / 2 - 1);
        }
        Tacche(g, m);
        if (!fino.isBefore(dal)) Linea(g, scala, zero);
        g.dispose();
    }

    private void Linea(Graphics2D g, double scala, int zero) {
        double fine = X(fino.plusDays(1)), y = SOPRA + (max - Saldo(dal).doubleValue()) * scala;
        Path2D linea = new Path2D.Double();
        linea.moveTo(sinistra, y);
        for (Map.Entry<LocalDate, BigDecimal> e : saldi.subMap(dal, false, fino, true).entrySet()) {
            double x = X(e.getKey());
            linea.lineTo(x, y);
            y = SOPRA + (max - e.getValue().doubleValue()) * scala;
            linea.lineTo(x, y);
        }
        linea.lineTo(fine, y);
        Path2D area = new Path2D.Double(linea);
        area.lineTo(fine, zero);
        area.lineTo(sinistra, zero);
        area.closePath();
        for (boolean sotto : new boolean[] {false, true}) {
            Shape prima1 = g.getClip();
            g.clipRect(0, sotto ? zero + 1 : 0, getWidth(), sotto ? getHeight() : zero + 1);
            Color k = (sotto ? SezioniUI.Colore.ROSSO : SezioniUI.Colore.BLU).Da();
            g.setColor(new Color(k.getRed(), k.getGreen(), k.getBlue(), sotto ? 60 : 30));
            g.fill(area);
            g.setColor(k);
            g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(linea);
            g.setClip(prima1);
        }
    }

    /** Giorni, mesi o anni sotto l'asse, secondo quanto è lungo il periodo. Un nome che non ci sta si salta. */
    private void Tacche(Graphics2D g, FontMetrics m) {
        g.setColor(MascheraUI.ColoreSecondario());
        double libero = 0;
        boolean anni = giorni > 800, mesi = !anni && giorni > 62;
        LocalDate d = anni ? dal.withDayOfYear(1) : mesi ? dal.withDayOfMonth(1) : dal;
        while (!d.isAfter(al)) {
            LocalDate dopo = anni ? d.plusYears(1) : mesi ? d.plusMonths(giorni > 200 ? 2 : 1) : d.plusDays(giorni > 20 ? 7 : giorni > 7 ? 2 : 1);
            if (!d.isBefore(dal)) {
                String t = anni ? "" + d.getYear() : mesi ? Principale_Periodo.NomeMese(d.getMonthValue()).substring(0, 3) + (d.getMonthValue() == 1 && giorni > 366 ? " " + d.getYear() % 100 : "")
                        : d.getDayOfMonth() + "/" + d.getMonthValue();
                double x = X(d);
                if (x >= libero && x + m.stringWidth(t) <= getWidth()) {
                    g.drawString(t, (float) x, getHeight() - 3);
                    libero = x + m.stringWidth(t) + 8;
                }
            }
            d = dopo;
        }
    }

    private static String Etichetta(double euro) {
        return FormatoNumeri.Formatta(BigDecimal.valueOf(euro).setScale(euro == Math.rint(euro) ? 0 : 2, java.math.RoundingMode.HALF_UP).toPlainString(), FormatoNumeri.Tipo.QUANTITA) + " €";
    }
}
