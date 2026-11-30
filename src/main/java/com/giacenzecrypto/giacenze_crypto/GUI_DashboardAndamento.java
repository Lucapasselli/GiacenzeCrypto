package com.giacenzecrypto.giacenze_crypto;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.IntFunction;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * L'andamento mese per mese della Dashboard: a sinistra il capitale (investito, cashout e capitale a rischio cumulati dal primo mese del
 * registro, con l'anno scelto evidenziato), a destra la plusvalenza netta cripto di ogni mese dell'anno scelto (barre) e la sua somma
 * dall'inizio dell'anno (linea). Nel totale storico il secondo grafico copre tutti i mesi del registro.
 *
 * <p>I dati vengono da {@link Principale_Dashboard#Mesi}, con la stessa regola di riga delle schede: il punto di dicembre del capitale è
 * la scheda <i>Capitale a rischio</i> dell'anno, la linea della plusvalenza a dicembre è la scheda <i>Plusvalenza netta cripto</i>. Un
 * clic su un mese apre i movimenti di quel mese ({@link GUI_DashboardMovimenti}). Dipinto a mano, come il grafico a barre della Dashboard:
 * un solo asse in euro, colori da {@code UIManager} e da {@link Tabelle}, nessun confronto sul nome del tema.</p>
 */
final class GUI_DashboardAndamento {

    private static final DateTimeFormatter MESE_ANNO = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ITALIAN);
    private static final String[] INIZIALI = {"G", "F", "M", "A", "M", "G", "L", "A", "S", "O", "N", "D"};

    private final Grafico capitale = new Grafico();
    private final Grafico plusvalenza = new Grafico();
    private final javax.swing.JTextArea titoloPlusvalenza = GUI_Dashboard.TestoACapo(" ");
    private Principale_Dashboard.Riepilogo riepilogo;

    private final JPanel riquadroCapitale;
    private final JPanel riquadroPlusvalenza;

    /**
     * I due grafici sono due riquadri a sé ({@link #RiquadroCapitale}, {@link #RiquadroPlusvalenza}): la Dashboard li dispone secondo la
     * scelta dell'utente ({@link Principale_DashboardLayout}). Questo oggetto non va a video, tiene solo i dati e li aggiorna.
     */
    GUI_DashboardAndamento() {
        riquadroCapitale = Riquadro(GUI_Dashboard.TestoACapo(
                "Capitale nel tempo: investito, cashout e capitale a rischio dal primo mese del registro"), capitale);
        riquadroPlusvalenza = Riquadro(titoloPlusvalenza, plusvalenza);
    }

    JPanel RiquadroCapitale() {
        return riquadroCapitale;
    }

    JPanel RiquadroPlusvalenza() {
        return riquadroPlusvalenza;
    }

    private static JPanel Riquadro(javax.swing.JComponent titolo, Grafico grafico) {
        JPanel p = new JPanel(new BorderLayout(0, 4));
        p.add(titolo, BorderLayout.NORTH);
        p.add(grafico, BorderLayout.CENTER);
        p.setPreferredSize(new Dimension(450, 280));
        return p;
    }

    /** Ridisegna i due grafici per il riepilogo e l'anno scelto (0 = totale storico). */
    void Imposta(Principale_Dashboard.Riepilogo nuovo, int anno) {
        riepilogo = nuovo;
        List<Principale_Dashboard.Mese> mesi = nuovo.mesi();

        //Capitale: sempre tutto il registro, l'anno scelto evidenziato
        List<Principale_Dashboard.PuntoCapitale> punti = Principale_Dashboard.CapitaleNelTempo(mesi);
        List<YearMonth> asseCapitale = punti.stream().map(Principale_Dashboard.PuntoCapitale::mese).toList();
        boolean scuro = Scuro();
        List<Serie> lineeCapitale = List.of(
                new Serie("Investito", scuro ? new Color(0x338ced) : new Color(0x257de0), Valori(punti, p -> p.investito()), 2f),
                new Serie("Cashout", scuro ? new Color(0xe76624) : new Color(0xf47230), Valori(punti, p -> p.cashout()), 2f),
                new Serie("A rischio", null, Valori(punti, p -> p.aRischio()), 3f));
        capitale.Imposta(asseCapitale, lineeCapitale, null, anno, i -> {
            Principale_Dashboard.PuntoCapitale p = punti.get(i);
            Principale_Dashboard.Mese m = mesi.get(i);
            return "<html><b>" + Nome(p.mese()) + "</b><br>Investito dal primo mese " + Principale_Dashboard.Euro(p.investito())
                    + "<br>Cashout dal primo mese " + Principale_Dashboard.Euro(p.cashout())
                    + "<br>Capitale a rischio " + Principale_Dashboard.Euro(p.aRischio())
                    + "<br>Nel mese: entrati " + Principale_Dashboard.Euro(m.investito()) + ", usciti " + Principale_Dashboard.Euro(m.cashout())
                    + "<br><i>Clic per i movimenti del mese</i></html>";
        }, mese -> ApriMese(Principale_Dashboard.Voce.CAPITALE_NETTO, mese));

        //Plusvalenza: i mesi dell'anno scelto (o tutto il registro), barre del mese e linea della somma dall'inizio del periodo
        List<Principale_Dashboard.Mese> periodo = Principale_Dashboard.MesiDellAnno(mesi, anno);
        titoloPlusvalenza.setText("Plusvalenza netta cripto mese per mese " + (anno == 0 ? "in tutto il registro" : "nel " + anno)
                + ": barre del mese, linea della somma " + (anno == 0 ? "dal primo mese" : "da gennaio"));
        double[] delMese = new double[periodo.size()];
        double[] somma = new double[periodo.size()];
        BigDecimal[] sommaEsatta = new BigDecimal[periodo.size()];
        BigDecimal s = BigDecimal.ZERO;
        for (int i = 0; i < periodo.size(); i++) {
            s = s.add(periodo.get(i).netto());
            sommaEsatta[i] = s;
            delMese[i] = periodo.get(i).netto().doubleValue();
            somma[i] = s.doubleValue();
        }
        plusvalenza.Imposta(periodo.stream().map(Principale_Dashboard.Mese::mese).toList(),
                List.of(new Serie(anno == 0 ? "Somma dal primo mese" : "Somma da gennaio", null, somma, 2f)), delMese, 0, i ->
                "<html><b>" + Nome(periodo.get(i).mese()) + "</b><br>Plusvalenza netta del mese "
                        + Principale_Dashboard.EuroConSegno(periodo.get(i).netto())
                        + "<br>" + (anno == 0 ? "Dal primo mese " : "Da gennaio ") + Principale_Dashboard.EuroConSegno(sommaEsatta[i])
                        + "<br><i>Clic per i movimenti del mese</i></html>",
                mese -> ApriMese(Principale_Dashboard.Voce.NETTO, mese));
    }

    private void ApriMese(Principale_Dashboard.Voce voce, YearMonth mese) {
        if (riepilogo == null) return;
        List<Principale_Dashboard.Contributo> righe = riepilogo.Righe(voce, mese);
        if (righe.isEmpty()) return;
        //Un grafico nascosto non è in nessuna finestra: il proprietario è quella dell'altro
        java.awt.Window finestra = SwingUtilities.getWindowAncestor(capitale);
        if (finestra == null) finestra = SwingUtilities.getWindowAncestor(plusvalenza);
        GUI_DashboardMovimenti.Mostra(finestra, voce, Nome(mese), righe);
    }

    private static String Nome(YearMonth mese) {
        return mese.format(MESE_ANNO);
    }

    private static double[] Valori(List<Principale_Dashboard.PuntoCapitale> punti,
            java.util.function.Function<Principale_Dashboard.PuntoCapitale, BigDecimal> campo) {
        double[] d = new double[punti.size()];
        for (int i = 0; i < d.length; i++) d[i] = campo.apply(punti.get(i)).doubleValue();
        return d;
    }

    /** Tema scuro riconosciuto dal colore dello sfondo, non dal nome: vale per qualunque tema. */
    private static boolean Scuro() {
        Color c = UIManager.getColor("TextField.background");
        if (c == null) return false;
        return (0.299 * c.getRed() + 0.587 * c.getGreen() + 0.114 * c.getBlue()) < 128;
    }

    /** 1.234 diventa 1,2k, 1.234.567 diventa 1,2M: le etichette dell'asse devono stare in poco spazio. */
    static String Compatto(double v) {
        double a = Math.abs(v);
        String segno = v < 0 ? "-" : "";
        if (a >= 1_000_000) return segno + String.format(Locale.ITALY, "%.1fM", a / 1_000_000);
        if (a >= 1_000) return segno + String.format(Locale.ITALY, "%.1fk", a / 1_000);
        return segno + String.format(Locale.ITALY, "%.0f", a);
    }

    /** Una linea: nome per la legenda, colore ({@code null} = colore del testo), un valore per mese, spessore. */
    private record Serie(String nome, Color colore, double[] valori, float spessore) {
    }

    /**
     * Un grafico a mesi: linee e, se ci sono, barre (verdi sopra lo zero, rosse sotto), un solo asse. Al passaggio del mouse un mirino
     * verticale sul mese con il suggerimento, al clic il mese va a chi lo chiede.
     */
    private static final class Grafico extends JPanel {
        private static final int MARGINE_SX = 52;
        private static final int MARGINE_DX = 10;
        private List<YearMonth> mesi = List.of();
        private List<Serie> linee = List.of();
        private double[] barre;
        private int annoEvidenziato;
        private IntFunction<String> suggerimento = i -> null;
        private Consumer<YearMonth> clic = m -> {};
        private int sotto = -1;

        Grafico() {
            setOpaque(true);
            setMinimumSize(new Dimension(260, 180));
            setToolTipText("");
            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    int i = Indice(e.getX());
                    if (i != sotto) {
                        sotto = i;
                        setCursor(java.awt.Cursor.getPredefinedCursor(i >= 0 ? java.awt.Cursor.HAND_CURSOR : java.awt.Cursor.DEFAULT_CURSOR));
                        repaint();
                    }
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    sotto = -1;
                    repaint();
                }

                @Override
                public void mouseClicked(MouseEvent e) {
                    int i = Indice(e.getX());
                    if (i >= 0 && SwingUtilities.isLeftMouseButton(e)) clic.accept(mesi.get(i));
                }
            };
            addMouseListener(mouse);
            addMouseMotionListener(mouse);
        }

        void Imposta(List<YearMonth> nuoviMesi, List<Serie> nuoveLinee, double[] nuoveBarre, int anno, IntFunction<String> testo,
                Consumer<YearMonth> azione) {
            mesi = nuoviMesi;
            linee = nuoveLinee;
            barre = nuoveBarre;
            annoEvidenziato = anno;
            suggerimento = testo;
            clic = azione;
            sotto = -1;
            repaint();
        }

        private double Fetta() {
            return (getWidth() - MARGINE_SX - MARGINE_DX) / (double) Math.max(1, mesi.size());
        }

        private int Indice(int x) {
            if (mesi.isEmpty()) return -1;
            int i = (int) Math.floor((x - MARGINE_SX) / Fetta());
            return i >= 0 && i < mesi.size() ? i : -1;
        }

        @Override
        public String getToolTipText(MouseEvent e) {
            int i = Indice(e.getX());
            return i < 0 ? null : suggerimento.apply(i);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Color fondo = UIManager.getColor("TextField.background");
            setBackground(fondo == null ? Color.WHITE : fondo);
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                Color testo = UIManager.getColor("Label.foreground");
                Color tenue = UIManager.getColor("Label.disabledForeground");
                Color griglia = UIManager.getColor("Component.borderColor");
                if (testo == null) testo = Color.BLACK;
                if (tenue == null) tenue = Color.GRAY;
                if (griglia == null) griglia = Color.LIGHT_GRAY;
                g2.setFont(UIManager.getFont("Label.font"));
                FontMetrics fm = g2.getFontMetrics();
                int w = getWidth();
                int h = getHeight();
                int margineSu = fm.getHeight() + 10;
                int margineGiu = fm.getHeight() + 8;
                int plotW = w - MARGINE_SX - MARGINE_DX;
                int plotH = h - margineSu - margineGiu;
                if (mesi.isEmpty() || plotW < 40 || plotH < 40) {
                    g2.setColor(testo);
                    String m = "Nessun movimento";
                    g2.drawString(m, (w - fm.stringWidth(m)) / 2, h / 2);
                    return;
                }
                Legenda(g2, fm, testo);
                // Scala: tutte le serie e le barre, lo zero sempre compreso
                double max = 0;
                double min = 0;
                for (Serie s : linee) {
                    for (double v : s.valori()) {
                        max = Math.max(max, v);
                        min = Math.min(min, v);
                    }
                }
                if (barre != null) {
                    for (double v : barre) {
                        max = Math.max(max, v);
                        min = Math.min(min, v);
                    }
                }
                if (max == min) max = min + 1;
                final double alto = max;
                final double intervallo = max - min;
                java.util.function.DoubleToIntFunction y = v -> margineSu + (int) Math.round((alto - v) / intervallo * plotH);
                double fetta = Fetta();
                // Anno evidenziato
                if (annoEvidenziato != 0) {
                    int primo = -1;
                    int ultimo = -1;
                    for (int i = 0; i < mesi.size(); i++) {
                        if (mesi.get(i).getYear() == annoEvidenziato) {
                            if (primo < 0) primo = i;
                            ultimo = i;
                        }
                    }
                    if (primo >= 0) {
                        Color sel = UIManager.getColor("Table.selectionBackground");
                        g2.setColor(sel == null ? griglia : new Color(sel.getRed(), sel.getGreen(), sel.getBlue(), 40));
                        g2.fillRect((int) Math.round(MARGINE_SX + fetta * primo), margineSu,
                                (int) Math.round(fetta * (ultimo - primo + 1)), plotH);
                    }
                }
                // Griglia: zero, massimo e minimo
                int zero = y.applyAsInt(0);
                g2.setColor(griglia);
                g2.drawLine(MARGINE_SX, margineSu, MARGINE_SX + plotW, margineSu);
                g2.drawLine(MARGINE_SX, margineSu + plotH, MARGINE_SX + plotW, margineSu + plotH);
                g2.setColor(tenue);
                g2.drawLine(MARGINE_SX, zero, MARGINE_SX + plotW, zero);
                g2.setColor(testo);
                Etichetta(g2, fm, max, margineSu);
                if (zero > margineSu + fm.getHeight() && zero < margineSu + plotH - fm.getHeight()) Etichetta(g2, fm, 0, zero);
                Etichetta(g2, fm, min, margineSu + plotH);
                // Barre del mese, con uno spazio fra l'una e l'altra
                if (barre != null) {
                    int larghezza = (int) Math.max(1, Math.min(fetta - 2, 22));
                    for (int i = 0; i < barre.length; i++) {
                        if (barre[i] == 0) continue;
                        int centro = MARGINE_SX + (int) Math.round(fetta * (i + 0.5));
                        int yv = y.applyAsInt(barre[i]);
                        g2.setColor(barre[i] > 0 ? Tabelle.verdeScuro : Tabelle.rosso);
                        g2.fillRect(centro - larghezza / 2, Math.min(yv, zero), larghezza, Math.max(1, Math.abs(zero - yv)));
                    }
                }
                // Linee
                for (Serie s : linee) {
                    Path2D.Double percorso = new Path2D.Double();
                    for (int i = 0; i < s.valori().length; i++) {
                        double x = MARGINE_SX + fetta * (i + 0.5);
                        double yv = y.applyAsInt(s.valori()[i]);
                        if (i == 0) percorso.moveTo(x, yv);
                        else percorso.lineTo(x, yv);
                    }
                    g2.setColor(s.colore() == null ? testo : s.colore());
                    g2.setStroke(new BasicStroke(s.spessore(), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g2.draw(percorso);
                }
                g2.setStroke(new BasicStroke(1f));
                // Mirino sul mese sotto il mouse, con un punto su ogni linea
                if (sotto >= 0 && sotto < mesi.size()) {
                    int x = MARGINE_SX + (int) Math.round(fetta * (sotto + 0.5));
                    g2.setColor(tenue);
                    g2.drawLine(x, margineSu, x, margineSu + plotH);
                    for (Serie s : linee) {
                        int yv = y.applyAsInt(s.valori()[sotto]);
                        g2.setColor(fondo == null ? Color.WHITE : fondo);
                        g2.fillOval(x - 6, yv - 6, 12, 12);
                        g2.setColor(s.colore() == null ? testo : s.colore());
                        g2.fillOval(x - 4, yv - 4, 8, 8);
                    }
                }
                AsseMesi(g2, fm, testo, griglia, fetta, margineSu + plotH);
            } finally {
                g2.dispose();
            }
        }

        /** La legenda in alto a destra: un tratto del colore della linea e il nome, nel colore del testo. */
        private void Legenda(Graphics2D g2, FontMetrics fm, Color testo) {
            List<Serie> voci = new ArrayList<>(linee);
            int x = getWidth() - MARGINE_DX;
            int yTesto = fm.getAscent() + 2;
            for (int i = voci.size() - 1; i >= 0; i--) {
                Serie s = voci.get(i);
                x -= fm.stringWidth(s.nome());
                g2.setColor(testo);
                g2.drawString(s.nome(), x, yTesto);
                x -= 22;
                g2.setColor(s.colore() == null ? testo : s.colore());
                g2.setStroke(new BasicStroke(s.spessore(), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                int yLinea = yTesto - fm.getAscent() / 2 + 1;
                g2.drawLine(x, yLinea, x + 16, yLinea);
                x -= 14;
            }
            if (barre != null) {
                String nome = "Mese";
                x -= fm.stringWidth(nome);
                g2.setColor(testo);
                g2.drawString(nome, x, yTesto);
                int lato = fm.getAscent() - 3;
                x -= lato + 4;
                g2.setColor(Tabelle.rosso);
                g2.fillRect(x, yTesto - lato, lato, lato);
                x -= lato + 2;
                g2.setColor(Tabelle.verdeScuro);
                g2.fillRect(x, yTesto - lato, lato, lato);
            }
            g2.setStroke(new BasicStroke(1f));
        }

        /** Sotto l'asse: le iniziali dei mesi se c'è un anno solo, altrimenti l'anno a ogni gennaio (e al primo mese). */
        private void AsseMesi(Graphics2D g2, FontMetrics fm, Color testo, Color griglia, double fetta, int base) {
            int yTesto = base + fm.getAscent() + 4;
            boolean unAnno = mesi.get(0).getYear() == mesi.get(mesi.size() - 1).getYear();
            for (int i = 0; i < mesi.size(); i++) {
                YearMonth m = mesi.get(i);
                int centro = MARGINE_SX + (int) Math.round(fetta * (i + 0.5));
                String etichetta = null;
                if (unAnno && fetta >= fm.stringWidth("M") + 2) {
                    etichetta = INIZIALI[m.getMonthValue() - 1];
                } else if (!unAnno && (m.getMonthValue() == 1 || i == 0)) {
                    etichetta = Integer.toString(m.getYear());
                    int x = (int) Math.round(MARGINE_SX + fetta * i);
                    g2.setColor(griglia);
                    g2.drawLine(x, base, x, base + 3);
                    g2.setColor(testo);
                    //L'anno parte dal suo gennaio e si legge verso destra: non si sovrappone al successivo
                    if (fetta * (12 - (m.getMonthValue() - 1)) >= fm.stringWidth(etichetta) + 2) {
                        g2.drawString(etichetta, x + 2, yTesto);
                    }
                    continue;
                }
                if (etichetta != null) {
                    g2.setColor(testo);
                    g2.drawString(etichetta, centro - fm.stringWidth(etichetta) / 2, yTesto);
                }
            }
        }

        private static void Etichetta(Graphics2D g2, FontMetrics fm, double valore, int y) {
            String s = Compatto(valore);
            g2.drawString(s, MARGINE_SX - 6 - fm.stringWidth(s), y + fm.getAscent() / 2 - 1);
        }
    }
}
