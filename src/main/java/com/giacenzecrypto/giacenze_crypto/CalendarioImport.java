package com.giacenzecrypto.giacenze_crypto;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.function.BiConsumer;
import javax.accessibility.AccessibleContext;
import javax.swing.JComponent;
import javax.swing.UIManager;

/**
 * Tutti gli anni di un wallet mese per mese (25/12/2026, scheda <i>Situazione Import Crypto</i>): una riga per anno, il numero dei movimenti in
 * ogni casella e una tinta sola, più piena con più movimenti. Un clic su un mese, o sull'anno, dice quale periodo aprire. {@link Nastro} è lo
 * stesso disegno in una cella dell'elenco, senza i numeri. Solo disegno: i conteggi sono di {@link Principale_SituazioneImport}.
 */
final class CalendarioImport extends JComponent {

    private static final long serialVersionUID = 1L;

    static final int RIGA = 27, TESTA = 22;
    private static final int SINISTRA = 52, DESTRA = 78;
    private static final String[] MESI = {"gen", "feb", "mar", "apr", "mag", "giu", "lug", "ago", "set", "ott", "nov", "dic"};
    /** Da quanti movimenti cambia la tinta. */
    private static final int[] SOGLIE = {1, 10, 50};

    private final transient BiConsumer<LocalDate, LocalDate> apri;
    private transient Principale_SituazioneImport.Wallet wallet;
    private transient YearMonth oggi = YearMonth.now();
    private int daAnno, aAnno, scelto;

    /** @param apri riceve il primo e l'ultimo giorno del periodo scelto */
    CalendarioImport(BiConsumer<LocalDate, LocalDate> apri) {
        this.apri = apri;
        setToolTipText("");
        MouseAdapter m = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                setCursor(Cursor.getPredefinedCursor(Periodo(e.getPoint()) == null ? Cursor.DEFAULT_CURSOR : Cursor.HAND_CURSOR));
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                LocalDate[] p = Periodo(e.getPoint());
                if (p != null && javax.swing.SwingUtilities.isLeftMouseButton(e)) CalendarioImport.this.apri.accept(p[0], p[1]);
            }
        };
        addMouseListener(m);
        addMouseMotionListener(m);
    }

    void Mostra(Principale_SituazioneImport.Wallet w, int annoScelto, LocalDate giorno) {
        wallet = w;
        scelto = annoScelto;
        oggi = YearMonth.from(giorno);
        if (w != null) {
            aAnno = Math.max(annoScelto, w.ultimo.getYear());
            daAnno = Math.min(annoScelto, w.primo.getYear());
        }
        setPreferredSize(new Dimension(300, Alto(Anni())));
        revalidate();
        repaint();
    }

    @Override
    public AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) accessibleContext = new Accessibile();
        accessibleContext.setAccessibleName(wallet == null ? "Mese per mese" : "Movimenti mese per mese di " + wallet.nome);
        return accessibleContext;
    }

    private final class Accessibile extends AccessibleJComponent {
        private static final long serialVersionUID = 1L;
    }

    int Anni() {
        return wallet == null ? 0 : aAnno - daAnno + 1;
    }

    static int Alto(int anni) {
        return TESTA + RIGA * anni;
    }

    // ------------------------------------------------------------------------------------------------ colori

    static Color Tinta(int n) {
        return SchedaUI.Misto(SezioniUI.Colore.BLU.Da(), MascheraUI.ColoreScheda(), n >= SOGLIE[2] ? 0.92 : n >= SOGLIE[1] ? 0.55 : 0.24);
    }

    private static Color Sopra(Color c) {
        return 0.299 * c.getRed() + 0.587 * c.getGreen() + 0.114 * c.getBlue() > 140 ? new Color(0x1B1F24) : Color.WHITE;
    }

    private static void Liscio(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }

    // ------------------------------------------------------------------------------------------------ geometria

    private int XMese(int mese) {
        return SINISTRA + (getWidth() - SINISTRA - DESTRA) * mese / 12;
    }

    private Rectangle Casella(int riga, int mese) {
        return new Rectangle(XMese(mese) + 1, TESTA + riga * RIGA, XMese(mese + 1) - XMese(mese) - 3, RIGA - 3);
    }

    private int RigaA(Point p) {
        int r = p.y < TESTA ? -1 : (p.y - TESTA) / RIGA;
        return r >= Anni() ? -1 : r;
    }

    /** Il mese della casella sotto il puntatore, 0 per il nome o il totale dell'anno, -1 fuori. */
    private int MeseA(Point p) {
        if (p.x < SINISTRA || p.x >= getWidth() - DESTRA) return 0;
        for (int m = 0; m < 12; m++) if (p.x < XMese(m + 1)) return m + 1;
        return -1;
    }

    /** Il periodo su cui si può fare clic in quel punto, {@code null} se non ha movimenti. */
    LocalDate[] Periodo(Point p) {
        int riga = wallet == null ? -1 : RigaA(p), mese = riga < 0 ? -1 : MeseA(p);
        if (mese < 0) return null;
        int anno = aAnno - riga;
        if (mese == 0) return wallet.Nel(anno) == 0 ? null : new LocalDate[] {LocalDate.of(anno, 1, 1), LocalDate.of(anno, 12, 31)};
        YearMonth m = YearMonth.of(anno, mese);
        return wallet.Nel(m) == 0 ? null : new LocalDate[] {m.atDay(1), m.atEndOfMonth()};
    }

    /** Per le prove: il centro della casella di un mese, o del totale dell'anno con {@code mese} 0. */
    Point Centro(int anno, int mese) {
        int riga = aAnno - anno;
        if (mese == 0) return new Point(getWidth() - DESTRA / 2, TESTA + riga * RIGA + RIGA / 2);
        Rectangle r = Casella(riga, mese - 1);
        return new Point(r.x + r.width / 2, r.y + r.height / 2);
    }

    @Override
    public String getToolTipText(MouseEvent e) {
        int riga = wallet == null ? -1 : RigaA(e.getPoint()), mese = riga < 0 ? -1 : MeseA(e.getPoint());
        if (mese < 0) return null;
        int anno = aAnno - riga, n = mese == 0 ? wallet.Nel(anno) : wallet.Nel(YearMonth.of(anno, mese));
        String quando = mese == 0 ? "Nel " + anno : Principale_SituazioneImport.Mese(LocalDate.of(anno, mese, 1)) + " " + anno;
        quando = Character.toUpperCase(quando.charAt(0)) + quando.substring(1);
        if (mese > 0 && YearMonth.of(anno, mese).isAfter(oggi)) return null;
        return n == 0 ? quando + ": nessun movimento" : quando + ": " + Principale_SituazioneImport.Numero(n) + (n == 1 ? " movimento, un clic lo apre" : " movimenti, un clic li apre");
    }

    // ------------------------------------------------------------------------------------------------ disegno

    @Override
    protected void paintComponent(Graphics g0) {
        if (wallet == null) return;
        Graphics2D g = (Graphics2D) g0.create();
        Liscio(g);
        Font base = UIManager.getFont("Label.font"), piccolo = base.deriveFont(base.getSize2D() - 1.5f), forte = base.deriveFont(Font.BOLD);
        Color testo = UIManager.getColor("Label.foreground"), secondo = MascheraUI.ColoreSecondario();
        FontMetrics p = g.getFontMetrics(piccolo);
        g.setFont(piccolo);
        g.setColor(secondo);
        for (int i = 0; i < 12; i++) g.drawString(MESI[i], XMese(i) + (XMese(i + 1) - XMese(i) - p.stringWidth(MESI[i])) / 2, 15);
        g.drawString("Totale", getWidth() - p.stringWidth("Totale") - 4, 15);
        for (int riga = 0; riga < Anni(); riga++) {
            int anno = aAnno - riga, y = TESTA + riga * RIGA;
            g.setFont(anno == scelto ? forte : base);
            g.setColor(testo);
            FontMetrics f = g.getFontMetrics();
            int linea = y + (RIGA - 3 + f.getAscent() - f.getDescent()) / 2;
            g.drawString(String.valueOf(anno), 4, linea);
            String t = Principale_SituazioneImport.Numero(wallet.Nel(anno));
            g.drawString(t, getWidth() - f.stringWidth(t) - 4, linea);
            g.setFont(piccolo);
            for (int i = 0; i < 12; i++) {
                YearMonth m = YearMonth.of(anno, i + 1);
                if (m.isAfter(oggi)) continue;
                Rectangle r = Casella(riga, i);
                int n = wallet.Nel(m);
                if (n == 0) {
                    g.setColor(MascheraUI.ColoreBordo());
                    g.drawRoundRect(r.x, r.y, r.width - 1, r.height - 1, 6, 6);
                    continue;
                }
                Color c = Tinta(n);
                g.setColor(c);
                g.fillRoundRect(r.x, r.y, r.width, r.height, 6, 6);
                String s = Principale_SituazioneImport.Numero(n);
                //in una casella stretta un numero lungo si legge nel suggerimento
                if (p.stringWidth(s) > r.width - 2) continue;
                g.setColor(Sopra(c));
                g.drawString(s, r.x + (r.width - p.stringWidth(s)) / 2, r.y + (r.height + p.getAscent() - p.getDescent()) / 2);
            }
        }
        g.dispose();
    }

    // ------------------------------------------------------------------------------------------------ nastro e legenda

    /** I dodici mesi di un anno in una cella: pieni dove ci sono movimenti, vuoti dove non ce ne sono, niente nei mesi ancora da venire. */
    static final class Nastro extends JComponent {
        private static final long serialVersionUID = 1L;
        private static final int ALTO = 12;
        private transient Principale_SituazioneImport.Wallet wallet;
        private transient YearMonth oggi;
        private int anno;
        private Color suSelezione;

        /** @param suSelezione il colore del testo di una riga selezionata, {@code null} per i colori normali */
        void Di(Principale_SituazioneImport.Wallet w, int annoMostrato, LocalDate giorno, Color sfondo, Color testoSelezione) {
            wallet = w;
            anno = annoMostrato;
            oggi = YearMonth.from(giorno);
            suSelezione = testoSelezione;
            setBackground(sfondo);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Liscio(g);
            g.setColor(getBackground());
            g.fillRect(0, 0, getWidth(), getHeight());
            int largo = getWidth() - 16, y = (getHeight() - ALTO) / 2;
            for (int i = 0; wallet != null && i < 12; i++) {
                YearMonth m = YearMonth.of(anno, i + 1);
                if (m.isAfter(oggi)) break;
                int x = 8 + largo * i / 12, l = largo * (i + 1) / 12 - largo * i / 12 - 2, n = wallet.Nel(m);
                if (n > 0) {
                    g.setColor(suSelezione == null ? Tinta(n) : new Color(suSelezione.getRed(), suSelezione.getGreen(), suSelezione.getBlue(), n >= SOGLIE[2] ? 235 : n >= SOGLIE[1] ? 165 : 95));
                    g.fillRoundRect(x, y, l, ALTO, 4, 4);
                } else {
                    g.setColor(suSelezione == null ? MascheraUI.ColoreBordo() : new Color(suSelezione.getRed(), suSelezione.getGreen(), suSelezione.getBlue(), 80));
                    g.drawRoundRect(x, y, l - 1, ALTO - 1, 4, 4);
                }
            }
            g.dispose();
        }
    }

    /** Che cosa vogliono dire le tinte. */
    static final class Legenda extends JComponent {
        private static final long serialVersionUID = 1L;
        private static final int[] VALORI = {0, 1, 10, 50};
        private static final String[] TESTI = {"nessuno", "1-9", "10-49", "50 o più"};

        Legenda() {
            setToolTipText("Quanti movimenti ha un mese");
        }

        @Override
        public AccessibleContext getAccessibleContext() {
            if (accessibleContext == null) {
                accessibleContext = new Accessibile();
                accessibleContext.setAccessibleName("Movimenti in un mese: nessuno, da 1 a 9, da 10 a 49, 50 o più");
            }
            return accessibleContext;
        }

        private final class Accessibile extends AccessibleJComponent {
            private static final long serialVersionUID = 1L;
        }

        private Font Carattere() {
            Font f = UIManager.getFont("Label.font");
            return f.deriveFont(f.getSize2D() - 1.5f);
        }

        @Override
        public Dimension getPreferredSize() {
            FontMetrics m = getFontMetrics(Carattere());
            int w = 0;
            for (String t : TESTI) w += 19 + m.stringWidth(t) + 12;
            return new Dimension(w, Math.max(18, m.getHeight()));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Liscio(g);
            g.setFont(Carattere());
            FontMetrics m = g.getFontMetrics();
            int x = 0, y = (getHeight() - 12) / 2;
            for (int i = 0; i < VALORI.length; i++) {
                g.setColor(i == 0 ? MascheraUI.ColoreBordo() : Tinta(VALORI[i]));
                if (i == 0) g.drawRoundRect(x, y, 13, 11, 4, 4);
                else g.fillRoundRect(x, y, 14, 12, 4, 4);
                g.setColor(MascheraUI.ColoreSecondario());
                g.drawString(TESTI[i], x + 19, (getHeight() + m.getAscent() - m.getDescent()) / 2);
                x += 19 + m.stringWidth(TESTI[i]) + 12;
            }
            g.dispose();
        }
    }
}
