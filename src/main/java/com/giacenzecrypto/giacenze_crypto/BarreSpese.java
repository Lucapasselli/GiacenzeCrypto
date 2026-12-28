package com.giacenzecrypto.giacenze_crypto;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import javax.swing.JComponent;

/**
 * Quanto si è speso in ogni mese di un anno, accanto allo stesso mese dell'anno prima, o in ogni anno (26/12/2026). La scala comincia sempre da zero. Il mouse
 * dice gli importi, un clic sceglie il mese o l'anno. Solo disegno: gli stessi numeri si leggono nella vista <i>Per mese</i>.
 */
final class BarreSpese extends JComponent {

    private static final long serialVersionUID = 1L;
    private static final int SOPRA = 6, SOTTO = 18;
    private static final String[] MESI = {"gen", "feb", "mar", "apr", "mag", "giu", "lug", "ago", "set", "ott", "nov", "dic"};

    private final transient List<Map.Entry<String, BigDecimal>> ora;
    private final transient List<BigDecimal> prima;
    private final String scelto;
    private final double max, passo;
    private int sinistra = 48;

    /**
     * @param ora gli importi per mese ({@code yyyy-MM}) o per anno ({@code yyyy}), in ordine
     * @param annoPrima gli importi dei mesi dell'anno prima, vuota se non c'è niente da confrontare
     * @param scelto il mese in evidenza, {@code null} per nessuno
     * @param clic riceve il mese o l'anno cliccato
     */
    BarreSpese(TreeMap<String, BigDecimal> ora, TreeMap<String, BigDecimal> annoPrima, String scelto, Consumer<String> clic) {
        this.ora = new ArrayList<>(ora.entrySet());
        prima = new ArrayList<>(annoPrima.values());
        this.scelto = scelto;
        double m = 0;
        for (Map.Entry<String, BigDecimal> e : this.ora) m = Math.max(m, e.getValue().doubleValue());
        for (BigDecimal b : prima) m = Math.max(m, b.doubleValue());
        passo = AndamentoConto.Passo(m);
        max = Math.max(passo, Math.ceil(m / passo) * passo);
        setPreferredSize(new Dimension(100, 128));
        setToolTipText("");
        setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                int i = Sotto(e.getX());
                if (i >= 0) clic.accept(BarreSpese.this.ora.get(i).getKey());
            }
        });
    }

    @Override
    public javax.accessibility.AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new AccessibleJComponent() {
                private static final long serialVersionUID = 1L;
            };
            accessibleContext.setAccessibleName("Quanto hai speso in ogni " + (PerMese() ? "mese" : "anno"));
        }
        return accessibleContext;
    }

    private boolean PerMese() {
        return !ora.isEmpty() && ora.get(0).getKey().length() > 4;
    }

    /** Quale barra sta a questa ascissa, -1 se nessuna. */
    int Sotto(int x) {
        if (x < sinistra || ora.isEmpty()) return -1;
        int i = (int) ((x - sinistra) / ((getWidth() - sinistra) / (double) ora.size()));
        return i < 0 || i >= ora.size() ? -1 : i;
    }

    @Override
    public String getToolTipText(MouseEvent e) {
        int i = Sotto(e.getX());
        if (i < 0) return null;
        String k = ora.get(i).getKey(), t = PerMese() ? Principale_CarteVista.NomeMese(k) : k;
        String s = t + ": " + SezioniUI.ConSimbolo(ora.get(i).getValue());
        if (i < prima.size()) s += "\n" + Principale_CarteVista.NomeMese((Integer.parseInt(k.substring(0, 4)) - 1) + k.substring(4)) + ": " + SezioniUI.ConSimbolo(prima.get(i));
        return SchedaUI.Suggerimento(s);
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
            int base = getHeight() - SOTTO, alto = base - SOPRA;
            sinistra = f.stringWidth(Scala(max)) + 8;
            for (double y = 0; y <= max + passo / 2; y += passo) {
                int py = base - (int) Math.round(alto * y / max);
                g.setColor(SchedaUI.Misto(MascheraUI.ColoreScheda(), MascheraUI.ColoreBordo(), 0.5));
                g.drawLine(sinistra, py, getWidth(), py);
                g.setColor(MascheraUI.ColoreSecondario());
                String t = Scala(y);
                g.drawString(t, sinistra - 6 - f.stringWidth(t), py + f.getAscent() / 2 - 1);
            }
            if (ora.isEmpty()) return;
            double largo = (getWidth() - sinistra) / (double) ora.size();
            Color piena = Interruttore.Blu(), spenta = SchedaUI.Misto(MascheraUI.ColoreScheda(), piena, 0.45), dietro = SchedaUI.Misto(MascheraUI.ColoreScheda(), MascheraUI.ColoreSecondario(), 0.65);
            int ogni = PerMese() && largo < f.stringWidth("mag") + 8 ? 2 : 1;
            for (int i = 0; i < ora.size(); i++) {
                int x = (int) Math.round(sinistra + i * largo), l = (int) Math.round(largo), meta = prima.isEmpty() ? 2 : l / 2;
                int barra = Math.max(3, Math.min(prima.isEmpty() ? 40 : 24, prima.isEmpty() ? l - 6 : l / 2 - 2));
                if (i < prima.size()) Barra(g, dietro, x + meta - barra - 1, barra, prima.get(i), base, alto);
                Barra(g, scelto == null || scelto.equals(ora.get(i).getKey()) ? piena : spenta, prima.isEmpty() ? x + (l - barra) / 2 : x + meta, barra, ora.get(i).getValue(), base, alto);
                g.setColor(MascheraUI.ColoreSecondario());
                String k = ora.get(i).getKey(), t = PerMese() ? MESI[Integer.parseInt(k.substring(5)) - 1] : k;
                if (i % ogni == 0) g.drawString(t, x + (l * ogni - f.stringWidth(t)) / 2 - (ogni > 1 ? l / 2 : 0), getHeight() - 3);
            }
        } finally {
            g.dispose();
        }
    }

    /** Un mese con più rimborsi che spese non ha una barra: l'importo lo dice il mouse. */
    private void Barra(Graphics2D g, Color c, int x, int larga, BigDecimal valore, int base, int alto) {
        int h = (int) Math.round(alto * Math.max(0, valore.doubleValue()) / max);
        if (h == 0 && valore.signum() > 0) h = 1;
        g.setColor(c);
        g.fillRect(x, base - h, larga, h);
    }

    private static String Scala(double v) {
        return FormatoNumeri.Formatta(BigDecimal.valueOf(Math.round(v)).toPlainString(), FormatoNumeri.Tipo.QUANTITA) + " €";
    }
}
