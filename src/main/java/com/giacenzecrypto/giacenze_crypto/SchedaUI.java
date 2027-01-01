package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntConsumer;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JToggleButton;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;
import javax.swing.table.TableModel;

/**
 * I pezzi delle schede <b>elenco a sinistra e riga scelta a destra</b> (Classificazione Depositi/Prelievi, Plusvalenze, Valori e bollo, Giustificativi):
 * pastiglie, riquadri, pulsante principale, etichette che non interpretano l'HTML dei dati. Le schede a sezioni usano {@link SezioniUI}.
 */
final class SchedaUI {

    private SchedaUI() {
    }

    /** Un'etichetta tonda colorata. */
    static final class Pastiglia extends JLabel {
        private static final long serialVersionUID = 1L;
        private Color tinta = Color.GRAY;

        Pastiglia() {
            setBorder(BorderFactory.createEmptyBorder(2, 9, 2, 9));
            setOpaque(false);
            Testuale(this);
        }

        void Di(String testo, Color colore) {
            tinta = colore == null ? Color.GRAY : colore;
            Font f = UIManager.getFont("Label.font");
            setFont(f.deriveFont(Font.BOLD, Math.max(10f, f.getSize2D() - 1.5f)));
            setForeground(tinta);
            setText(testo);
            setToolTipText(null);
            setVisible(true);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(new Color(tinta.getRed(), tinta.getGreen(), tinta.getBlue(), com.formdev.flatlaf.FlatLaf.isLafDark() ? 52 : 34));
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** La cella con la pastiglia: larga quanto il testo, accorciata con i puntini se la colonna è più stretta. */
    static final class CellaPastiglia extends JPanel {
        private static final long serialVersionUID = 1L;
        final Pastiglia pastiglia = new Pastiglia();

        CellaPastiglia() {
            super(null);
            add(pastiglia);
        }

        @Override
        public void doLayout() {
            Dimension p = pastiglia.getPreferredSize();
            int altezza = Math.min(p.height, getHeight());
            pastiglia.setBounds(6, (getHeight() - altezza) / 2, Math.max(0, Math.min(p.width, getWidth() - 10)), altezza);
        }
    }

    /**
     * Una quantità con il nome della sua moneta sotto, più piccolo e di un altro colore: sulla stessa riga e dello stesso colore si
     * confondevano. Sono due {@link JLabel}, quindi i caratteri che Noto Sans non ha si vedono come nelle altre celle.
     */
    static final class CellaQuantita extends JPanel {
        private static final long serialVersionUID = 1L;
        /** Le due righe si avvicinano di due pixel: fra una lettera e l'altra resta comunque lo spazio del carattere. */
        private static final int LATO = 8;
        static final int FRA = -2;
        final JLabel numero = Testuale(new JLabel("", SwingConstants.RIGHT));
        final JLabel moneta = Testuale(new JLabel("", SwingConstants.RIGHT));
        private final boolean aSinistra;

        CellaQuantita() {
            this(false);
        }

        /** @param aSinistra per un testo con un'altra riga sotto, invece di una quantità con la sua moneta */
        CellaQuantita(boolean aSinistra) {
            super(null);
            this.aSinistra = aSinistra;
            if (aSinistra) numero.setHorizontalAlignment(SwingConstants.LEFT);
            add(numero);
            add(moneta);
        }

        static Font Piccolo(Font f) {
            return f.deriveFont(Font.PLAIN, Math.max(10f, f.getSize2D() - 1.5f));
        }

        /** L'altezza di una riga che mostra queste celle, secondo il carattere della tabella. */
        static int Altezza(JTable t) {
            return AltezzaTesti(t) + 7;
        }

        /** L'altezza delle sole due righe di testo. */
        static int AltezzaTesti(JComponent t) {
            return t.getFontMetrics(t.getFont()).getHeight() + FRA + t.getFontMetrics(Piccolo(t.getFont())).getHeight();
        }

        void Di(String quantita, String nome, Font f, Color coloreNumero, Color coloreNome) {
            numero.setText(quantita);
            numero.setFont(FontApplicazione.PerTesto(f, quantita));
            numero.setForeground(coloreNumero);
            moneta.setText(nome);
            moneta.setFont(FontApplicazione.PerTesto(Piccolo(f), nome));
            moneta.setForeground(coloreNome);
        }

        @Override
        public Dimension getPreferredSize() {
            Dimension a = numero.getPreferredSize(), b = moneta.getPreferredSize();
            return new Dimension(Math.max(a.width, b.width) + 2 * LATO, a.height + FRA + b.height);
        }

        @Override
        public void doLayout() {
            Dimension a = numero.getPreferredSize(), b = moneta.getPreferredSize();
            int spazio = Math.max(0, getWidth() - 2 * LATO), y = Math.max(0, (getHeight() - a.height - FRA - b.height) / 2), larga = Math.min(b.width, spazio);
            numero.setBounds(LATO, y, spazio, a.height);
            moneta.setBounds(aSinistra ? LATO : LATO + spazio - larga, y + a.height + FRA, larga, b.height);
        }
    }

    /**
     * Una cella con una barra a sinistra e, se serve, un pezzo di intestazione sopra: il testo dell'intestazione continua nelle celle accanto, ognuna ne disegna
     * la parte che cade nella sua colonna. Tiene insieme le righe di uno scambio con più monete senza aggiungerne una al modello.
     */
    static final class CellaConIntestazione extends JPanel {
        private static final long serialVersionUID = 1L;
        private static final int BARRA = 3;
        final JLabel testo = Testuale(new JLabel());
        private final JPanel fascia = new JPanel(null);
        private Component dentro;
        private Color barra;
        private int alta, daSinistra, larga;

        CellaConIntestazione() {
            super(null);
            fascia.add(testo);
        }

        /** L'altezza dell'intestazione, secondo il carattere della tabella. */
        static int Altezza(JTable t) {
            return t.getFontMetrics(t.getFont()).getHeight() + 11;
        }

        /** @param barra il colore della barra, {@code null} se questa cella non è la prima della riga */
        void Di(Component dentro, Color barra) {
            this.dentro = dentro;
            this.barra = barra;
            alta = 0;
            removeAll();
            add(dentro);
            setBackground(dentro.getBackground());
        }

        /**
         * @param daSinistra dove comincia il testo rispetto a questa cella, negativo se è cominciato in una colonna prima
         * @param larga quanto spazio ha in tutto, oltre il quale si accorcia con i puntini
         */
        void Intestazione(String t, boolean aDestra, Font f, Color colore, Color sfondo, int alta, int daSinistra, int larga) {
            this.alta = alta;
            this.daSinistra = daSinistra;
            this.larga = larga;
            testo.setText(t);
            testo.setFont(FontApplicazione.PerTesto(f, t));
            testo.setForeground(colore);
            testo.setHorizontalAlignment(aDestra ? SwingConstants.RIGHT : SwingConstants.LEFT);
            fascia.setBackground(sfondo);
            add(fascia);
        }

        /** Quanti pixel della cella sono intestazione, 0 se non ce l'ha. */
        int Alta() {
            return alta;
        }

        /** La cella di sempre, quella sotto l'intestazione. */
        Component Dentro() {
            return dentro;
        }

        @Override
        public String getToolTipText() {
            return dentro instanceof JComponent j ? j.getToolTipText() : null;
        }

        @Override
        public void doLayout() {
            fascia.setBounds(0, 0, getWidth(), alta);
            testo.setBounds(daSinistra, 0, larga, alta);
            if (dentro != null) dentro.setBounds(0, alta, getWidth(), Math.max(0, getHeight() - alta));
        }

        @Override
        public void paint(Graphics g) {
            super.paint(g);
            if (barra == null) return;
            g.setColor(barra);
            g.fillRect(0, 0, BARRA, getHeight());
        }
    }

    /** Un colore steso sopra lo sfondo delle tabelle, {@code quanto} da 0 a 1. */
    static Color Sfuma(Color a, double quanto) {
        Color b = UIManager.getColor("Table.background");
        return new Color((int) Math.round(a.getRed() * quanto + b.getRed() * (1 - quanto)), (int) Math.round(a.getGreen() * quanto + b.getGreen() * (1 - quanto)), (int) Math.round(a.getBlue() * quanto + b.getBlue() * (1 - quanto)));
    }

    /** Segue la larghezza dello scorrimento: quando compare la barra verticale le schede si stringono invece di finirci sotto. */
    static class Colonna extends JPanel implements Scrollable {
        private static final long serialVersionUID = 1L;

        Colonna() {
            super(new BorderLayout());
            setOpaque(false);
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibile, int orientamento, int direzione) {
            return 24;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibile, int orientamento, int direzione) {
            return Math.max(24, visibile.height - 24);
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    static Color Accento() {
        Color x = UIManager.getColor("Component.focusColor");
        return x != null ? x : MascheraUI.ColoreBordo();
    }

    static Color Misto(Color a, Color b, double pesoA) {
        return new Color((int) (a.getRed() * pesoA + b.getRed() * (1 - pesoA)), (int) (a.getGreen() * pesoA + b.getGreen() * (1 - pesoA)),
                (int) (a.getBlue() * pesoA + b.getBlue() * (1 - pesoA)));
    }

    static String Esa(Color x) {
        return String.format("#%02X%02X%02X", x.getRed(), x.getGreen(), x.getBlue());
    }

    /** Il pulsante principale della scheda, pieno e con l'icona bianca. */
    static void Primario(JButton b, String testo, String icona, String suggerimento) {
        Color fondo = com.formdev.flatlaf.FlatLaf.isLafDark() ? new Color(0x3D7DCA) : new Color(0x1F6FC4);
        b.setText(testo);
        b.setToolTipText(suggerimento);
        b.setFont(UIManager.getFont("Button.font").deriveFont(Font.BOLD));
        b.putClientProperty("FlatLaf.style", "background: " + Esa(fondo) + "; foreground: #FFFFFF; borderColor: " + Esa(fondo)
                + "; hoverBackground: " + Esa(Misto(fondo, Color.WHITE, 0.88)) + "; hoverBorderColor: " + Esa(fondo));
        IconaPrimario(b, icona);
        b.setPreferredSize(new Dimension(10, 38));
        b.setMinimumSize(new Dimension(10, 38));
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
    }

    /** L'icona bianca di un pulsante {@link #Primario}, che può cambiare con quello che il pulsante fa. */
    static void IconaPrimario(JButton b, String icona) {
        Icon bianca = Icone.Colorata(icona, Color.WHITE);
        if (bianca != null) b.setIcon(bianca);
    }

    /** Quanto è largo un pulsante perché il suo testo si legga per intero. */
    static int LargoTesto(javax.swing.AbstractButton b) {
        if (b.getText() == null) return 0;
        java.awt.Insets i = b.getInsets();
        return b.getFontMetrics(b.getFont()).stringWidth(b.getText()) + (b.getIcon() == null ? 0 : b.getIcon().getIconWidth() + b.getIconTextGap()) + i.left + i.right;
    }

    /** Le misure di un pulsante che non riempie la riga: {@code largo}, o di più se i caratteri scelti dall'utente lo chiedono. */
    static Dimension Largo(JButton b, int largo, int alto) {
        return new Dimension(Math.max(largo, LargoTesto(b) + 14), alto);
    }

    /** Un pulsante {@link #Primario} quando non è la prima cosa da fare, o uno che non lo è mai: normale e a tutta larghezza. */
    static void Secondario(JButton b, String testo, String icona, String suggerimento) {
        b.putClientProperty("FlatLaf.style", null);
        b.setFont(UIManager.getFont("Button.font"));
        b.setText(testo);
        b.setToolTipText(suggerimento);
        Icone.Imposta(b, icona);
        b.setPreferredSize(new Dimension(10, 34));
        b.setMinimumSize(new Dimension(10, 34));
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
    }

    static JButton Piatto(JButton b, String testo, String suggerimento) {
        b.setText(testo);
        b.setToolTipText(suggerimento);
        b.putClientProperty("JButton.buttonType", "toolBarButton");
        return b;
    }

    /** Il testo viene dai dati (nomi di token, note): mai interpretarlo come HTML. */
    static JLabel Testuale(JLabel l) {
        l.putClientProperty("html.disable", Boolean.TRUE);
        return l;
    }

    /** Il nome di una moneta in poco posto: di un NFT si accorcia il nome, mai il numero. */
    static final class NomeStretto extends JLabel {
        private static final long serialVersionUID = 1L;
        private transient NomiNFT.Nft nft;

        NomeStretto() {
            Testuale(this);
        }

        /** @param nft {@code null} se non è un NFT: il testo resta com'è */
        void Di(String testo, NomiNFT.Nft nft) {
            this.nft = nft;
            setText(testo);
            Stringi();
        }

        private void Stringi() {
            if (nft == null || getWidth() <= 0) return;
            String t = nft.CheCiSta("", getFontMetrics(getFont()), getWidth());
            if (!t.equals(getText())) setText(t);
        }

        @Override
        public Dimension getPreferredSize() {
            //sempre quella del testo lungo, o una volta accorciato non tornerebbe come prima
            Dimension d = super.getPreferredSize();
            return nft == null ? d : new Dimension(getFontMetrics(getFont()).stringWidth(nft.InRiga()) + 2, d.height);
        }

        @Override
        public void setBounds(int x, int y, int larga, int alta) {
            super.setBounds(x, y, larga, alta);
            Stringi();
        }
    }

    /** Un titolo che va a capo nella larghezza che ha, con le emoji e senza interpretare il testo: il nome di un token arriva da fuori. */
    static final class TitoloACapo extends JLabel {
        private static final long serialVersionUID = 1L;

        void Di(String testo, Font f, Color colore) {
            setFont(f);
            setForeground(colore);
            //un indirizzo o un sito non hanno spazi: uno di larghezza zero ogni tanto dice dove si può andare a capo
            String t = testo.replaceAll("(\\S{14})(?=\\S{6})", "$1\u200b");
            setText("<html>" + FontApplicazione.HtmlConEmoji(Principale_ReportHtml.Html(t)) + "</html>");
        }

        @Override
        public Dimension getPreferredSize() {
            if (!(getClientProperty(javax.swing.plaf.basic.BasicHTML.propertyKey) instanceof javax.swing.text.View v)) return super.getPreferredSize();
            //finché non ha una larghezza vale quella della scheda più stretta. Non ne chiede una sua: la decide la colonna
            v.setSize(getWidth() > 0 ? getWidth() : LARGHEZZA_STRETTA - 40, 0);
            return new Dimension(40, (int) Math.ceil(v.getPreferredSpan(javax.swing.text.View.Y_AXIS)));
        }

        @Override
        public void setBounds(int x, int y, int larghezza, int altezza) {
            boolean cambia = larghezza != getWidth();
            super.setBounds(x, y, larghezza, altezza);
            //con un'altra larghezza servono più o meno righe
            if (cambia) javax.swing.SwingUtilities.invokeLater(this::revalidate);
        }

        @Override
        public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
        }
    }

    /**
     * Di che moneta parla una scheda. Se è un NFT lo dice una pastiglia accanto alle altre, e al posto del titolo di una riga ci sono il nome della collezione, che va a
     * capo, e il contratto per intero.
     */
    static final class TestaMoneta {
        /** Il titolo e quello che ne prende il posto: va nella colonna della scheda. */
        final JPanel pannello;
        private final JLabel titolo;
        private final Pastiglia pastiglia = new Pastiglia();
        private final Component spazio = javax.swing.Box.createHorizontalStrut(8);
        private final TitoloACapo nome = new TitoloACapo(), contratto = new TitoloACapo();

        TestaMoneta(JPanel pastiglie, JLabel titolo) {
            this.titolo = titolo;
            pastiglie.add(spazio);
            pastiglie.add(pastiglia);
            pannello = MascheraUI.Colonna(0, titolo, nome, contratto);
            Mostra("", null, false, null);
        }

        /**
         * @param quanto la quantità, senza la moneta
         * @param n l'NFT, {@code null} per lasciare il titolo com'è
         * @param nft se il tipo della moneta è NFT: può esserlo anche senza un contratto, scritto a mano
         * @param colore {@code null} per quello dei testi
         */
        void Mostra(String quanto, NomiNFT.Nft n, boolean nft, Color colore) {
            pastiglia.Di("NFT", SezioniUI.Colore.BLU.Da());
            pastiglia.setVisible(nft);
            spazio.setVisible(nft);
            titolo.setVisible(n == null);
            nome.setVisible(n != null);
            contratto.setVisible(n != null);
            if (n == null) return;
            Font f = UIManager.getFont("Label.font");
            nome.Di((quanto + " " + n.Sopra() + (n.numero().isEmpty() ? "" : " " + n.NumeroCorto())).trim(), f.deriveFont(Font.BOLD, f.getSize2D() + (n.nome().length() > 60 ? 0f : 3f)),
                    colore == null ? UIManager.getColor("Label.foreground") : colore);
            nome.setToolTipText(Suggerimento((quanto + " " + n.Intero()).trim()));
            contratto.Di("Contratto " + n.dove(), MascheraUI.EtichettaPiccola(" ").getFont(), MascheraUI.ColoreSecondario());
            contratto.setToolTipText(n.dove());
        }
    }

    /** Il testo intero di una cella o di un dato, a capo se è lungo e mai interpretato come HTML. */
    static String Suggerimento(String testo) {
        if (testo == null || testo.isBlank()) return null;
        String t = testo.trim();
        if (t.length() <= 90 && !t.startsWith("<")) return t;
        return "<html><div style='width:350px'>" + Principale_ReportHtml.Html(t) + "</div></html>";
    }

    static JLabel Grande(String testo, float inPiu) {
        JLabel l = new JLabel(testo);
        l.setFont(l.getFont().deriveFont(Font.BOLD, UIManager.getFont("Label.font").getSize2D() + inPiu));
        return l;
    }

    static JPanel Bordo(int orizzontale, int verticale) {
        JPanel p = new JPanel(new BorderLayout(orizzontale, verticale));
        p.setOpaque(false);
        return p;
    }

    static JPanel Fila(int distanza, JComponent... componenti) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.RIGHT, distanza, 0));
        p.setOpaque(false);
        for (JComponent x : componenti) p.add(x);
        return p;
    }

    static JPanel Riquadro(JComponent contenuto, int margine) {
        JPanel s = new JPanel(new BorderLayout());
        s.setBackground(MascheraUI.ColoreScheda());
        s.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(MascheraUI.ColoreBordo()),
                BorderFactory.createEmptyBorder(margine, margine + 2, margine, margine + 2)));
        s.add(contenuto, BorderLayout.CENTER);
        return s;
    }

    // ------------------------------------------------------------------------------------------------ strisce e colonne

    /**
     * Un avviso colorato a tutta larghezza: titolo, righe sotto e pulsanti a destra. Senza titolo non occupa spazio, purché il
     * contenitore sia un {@code GridBagLayout} o un {@code BoxLayout}, che saltano i componenti nascosti.
     */
    static final class Striscia extends JPanel {
        private static final long serialVersionUID = 1L;
        private final JLabel titolo = Testuale(Grande(" ", 0f));
        private final JTextArea sotto = GUI_Dashboard.TestoACapo("");

        Striscia(SezioniUI.Colore colore, JComponent... aDestra) {
            super(new BorderLayout(12, 0));
            Colora(this, colore);
            titolo.setForeground(colore.Da());
            sotto.setFont(sotto.getFont().deriveFont(Math.max(10f, sotto.getFont().getSize2D() - 1f)));
            JPanel testi = Bordo(0, 1);
            testi.add(titolo, BorderLayout.NORTH);
            testi.add(sotto, BorderLayout.CENTER);
            add(testi, BorderLayout.CENTER);
            if (aDestra.length > 0) {
                JPanel centrati = new JPanel(new GridBagLayout());
                centrati.setOpaque(false);
                centrati.add(Fila(8, aDestra));
                add(centrati, BorderLayout.EAST);
            }
            setVisible(false);
        }

        /** @param testoTitolo vuoto per nascondere la striscia */
        void Mostra(String testoTitolo, String righe) {
            titolo.setText(testoTitolo);
            sotto.setText(righe);
            sotto.setVisible(!righe.isBlank());
            setVisible(!testoTitolo.isBlank());
        }

        String Testo() {
            return titolo.getText() + "\n" + sotto.getText();
        }
    }

    /** Fondo appena colorato e bordo dello stesso colore. */
    static void Colora(JComponent c, SezioniUI.Colore colore) {
        c.setOpaque(true);
        c.setBackground(Misto(MascheraUI.ColoreScheda(), colore.Da(), 0.90));
        c.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Misto(MascheraUI.ColoreBordo(), colore.Da(), 0.5)),
                BorderFactory.createEmptyBorder(7, 12, 7, 10)));
    }

    /** Un'etichetta del {@code .form} che si accende e si spegne da sola diventa una striscia: spenta non occupa spazio. */
    static void ComeStriscia(JLabel l, SezioniUI.Colore colore) {
        Colora(l, colore);
        l.setForeground(colore.Da());
        l.setFont(UIManager.getFont("Label.font").deriveFont(Font.BOLD));
        l.setMinimumSize(new Dimension(120, l.getPreferredSize().height));
    }

    /** Pulsanti attaccati, uno solo acceso. {@code scelto} riceve la posizione a ogni clic. */
    static JPanel Selettore(JToggleButton[] voci, IntConsumer scelto) {
        JPanel s = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        s.setOpaque(false);
        ButtonGroup gruppo = new ButtonGroup();
        for (int i = 0; i < voci.length; i++) {
            final int posto = i;
            JToggleButton b = voci[i];
            b.putClientProperty("JButton.buttonType", "square");
            b.putClientProperty("JButton.segmentPosition", voci.length == 1 ? "only" : i == 0 ? "first" : i == voci.length - 1 ? "last" : "middle");
            b.putClientProperty("FlatLaf.style", "selectedBackground: " + Esa(Misto(MascheraUI.ColoreScheda(), Accento(), 0.74)));
            b.setPreferredSize(new Dimension(b.getPreferredSize().width, 30));
            b.addActionListener(e -> scelto.accept(posto));
            gruppo.add(b);
            s.add(b);
        }
        return s;
    }

    /**
     * Componenti uno sotto l'altro, tutti a larghezza piena. A differenza di {@link MascheraUI#Colonna} quelli nascosti non lasciano il loro
     * spazio, che fra due schede si vedrebbe come un buco.
     */
    static final class Pila implements java.awt.LayoutManager {
        private final int spazio;

        Pila(int spazio) {
            this.spazio = spazio;
        }

        @Override
        public void addLayoutComponent(String nome, Component c) {
        }

        @Override
        public void removeLayoutComponent(Component c) {
        }

        @Override
        public Dimension preferredLayoutSize(java.awt.Container k) {
            int larga = 0, alta = 0;
            for (Component c : k.getComponents()) {
                if (!c.isVisible()) continue;
                Dimension p = c.getPreferredSize();
                larga = Math.max(larga, p.width);
                alta += (alta > 0 ? spazio : 0) + p.height;
            }
            return new Dimension(larga, alta);
        }

        @Override
        public Dimension minimumLayoutSize(java.awt.Container k) {
            return preferredLayoutSize(k);
        }

        @Override
        public void layoutContainer(java.awt.Container k) {
            int y = 0;
            for (Component c : k.getComponents()) {
                if (!c.isVisible()) continue;
                int alto = c.getPreferredSize().height;
                c.setBounds(0, y, k.getWidth(), alto);
                y += alto + spazio;
            }
        }
    }

    /** Una colonna di schede a destra dell'elenco, che scorre in verticale se la finestra è bassa. */
    static JScrollPane ColonnaDestra(JPanel pannello, JComponent... schede) {
        JPanel colonna = new Colonna();
        JPanel pila = new JPanel(new Pila(10));
        pila.setOpaque(false);
        for (JComponent x : schede) pila.add(x);
        colonna.add(pila, BorderLayout.NORTH);
        JScrollPane s = new JScrollPane(colonna, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        s.setBorder(BorderFactory.createEmptyBorder());
        s.setOpaque(false);
        s.getViewport().setOpaque(false);
        s.getVerticalScrollBar().setUnitIncrement(24);
        LarghezzaDestra(s, LarghezzaScheda(LARGHEZZA_SCHEDA, 0.06));
        //su un portatile piccolo l'elenco ha bisogno di spazio più della scheda
        pannello.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                int serve = pannello.getWidth() < 1450 ? LarghezzaScheda(LARGHEZZA_STRETTA, 0.03) : LarghezzaScheda(LARGHEZZA_SCHEDA, 0.06);
                if (s.getPreferredSize().width != serve) {
                    LarghezzaDestra(s, serve);
                    SwingUtilities.invokeLater(pannello::revalidate);
                }
            }
        });
        return s;
    }

    private static final int LARGHEZZA_SCHEDA = 402, LARGHEZZA_STRETTA = 358;

    /** Con i caratteri più grandi del normale la scheda si allarga un po', o i pulsanti non ci stanno più. */
    private static int LarghezzaScheda(int normale, double perPunto) {
        Font f = UIManager.getFont("defaultFont");
        int oltre = f == null ? 0 : Math.max(0, f.getSize() - Principale_AspettoVista.NORMALI);
        return (int) Math.round(normale * (1 + perPunto * oltre));
    }

    private static void LarghezzaDestra(JScrollPane s, int larghezza) {
        s.setPreferredSize(new Dimension(larghezza, 100));
        s.setMinimumSize(new Dimension(larghezza, 100));
    }

    /** Un pulsante della scheda <i>Altre azioni</i>. */
    static JButton Azione(JButton b, String testo, String suggerimento) {
        b.setText(testo);
        b.setToolTipText(suggerimento);
        b.setHorizontalAlignment(SwingConstants.LEFT);
        b.setPreferredSize(null);
        b.setPreferredSize(new Dimension(b.getPreferredSize().width, 34));
        return b;
    }

    /** Un pulsante del {@code .form} torna alle misure e al carattere del tema. */
    static void Pulisci(JButton... pulsanti) {
        for (JButton b : pulsanti) {
            b.setPreferredSize(null);
            b.setMinimumSize(null);
            b.setMaximumSize(null);
            b.setBackground(UIManager.getColor("Button.background"));
            b.setFont(UIManager.getFont("Button.font"));
        }
    }

    // ------------------------------------------------------------------------------------------------ carte degli anni

    /**
     * Le carte degli anni in cima a una scheda, dalla più recente. Larghe uguali: si dividono lo spazio, e quando sono troppe per la finestra
     * scorrono di lato, senza che la barra le copra.
     */
    static final class CarteAnni extends JScrollPane {
        private static final long serialVersionUID = 1L;
        private static final int LARGHEZZA = 178;
        private final int larghezza;
        private final JPanel pannello;
        private final Fila fila = new Fila();
        private final Map<String, CartaAnno> perAnno = new HashMap<>();
        private ButtonGroup gruppo = new ButtonGroup();

        /** @param pannello la scheda, da ridisporre quando compare o sparisce la barra */
        CarteAnni(JPanel pannello) {
            this(pannello, LARGHEZZA);
        }

        /** @param larghezza quanto è larga almeno una carta */
        CarteAnni(JPanel pannello, int larghezza) {
            super(VERTICAL_SCROLLBAR_NEVER, HORIZONTAL_SCROLLBAR_AS_NEEDED);
            this.pannello = pannello;
            this.larghezza = larghezza;
            setViewportView(fila);
            setBorder(BorderFactory.createEmptyBorder());
            setOpaque(false);
            getViewport().setOpaque(false);
            getHorizontalScrollBar().setUnitIncrement(LARGHEZZA);
            setMinimumSize(new Dimension(120, 60));
            getViewport().addComponentListener(new ComponentAdapter() {
                @Override
                public void componentResized(ComponentEvent e) {
                    Adatta();
                }
            });
        }

        /**
         * @param dalPiuRecente gli anni da mostrare
         * @param carta come si disegna un anno
         * @param scelto che cosa fare quando se ne sceglie uno
         */
        void Riempi(List<String> dalPiuRecente, Function<String, CartaAnno> carta, Consumer<String> scelto) {
            fila.removeAll();
            perAnno.clear();
            gruppo = new ButtonGroup();
            for (String anno : dalPiuRecente) {
                CartaAnno k = carta.apply(anno);
                k.minima = larghezza;
                k.addActionListener(e -> scelto.accept(anno));
                gruppo.add(k);
                perAnno.put(anno, k);
                fila.add(k);
            }
            //con pochi anni le carte non diventano larghe mezzo schermo
            for (int i = dalPiuRecente.size(); i < 4; i++) fila.add(Bordo(0, 0));
            Adatta();
        }

        /** @param anno {@code null} per spegnerle tutte */
        void Accendi(String anno) {
            CartaAnno k = perAnno.get(anno);
            if (k == null) {
                gruppo.clearSelection();
                return;
            }
            k.setSelected(true);
            SwingUtilities.invokeLater(() -> k.scrollRectToVisible(new Rectangle(0, 0, k.getWidth(), k.getHeight())));
        }

        private void Adatta() {
            int alte = fila.getPreferredSize().height;
            boolean scorre = getViewport().getWidth() > 0 && fila.getPreferredSize().width > getViewport().getWidth();
            int serve = alte + (scorre ? getHorizontalScrollBar().getPreferredSize().height + 4 : 0);
            if (getPreferredSize().height != serve || !isPreferredSizeSet()) {
                setPreferredSize(new Dimension(100, serve));
                setMinimumSize(new Dimension(120, serve));
                SwingUtilities.invokeLater(pannello::revalidate);
            }
        }

        /** Per i test e le prove: le carte, dalla più recente. */
        List<JToggleButton> Carte() {
            List<JToggleButton> l = new ArrayList<>();
            for (Component k : fila.getComponents()) if (k instanceof JToggleButton b) l.add(b);
            return l;
        }

        private static final class Fila extends JPanel implements Scrollable {
            private static final long serialVersionUID = 1L;

            Fila() {
                super(new GridLayout(1, 0, 10, 0));
                setOpaque(false);
            }

            @Override
            public Dimension getPreferredScrollableViewportSize() {
                return getPreferredSize();
            }

            @Override
            public int getScrollableUnitIncrement(Rectangle visibile, int orientamento, int direzione) {
                return LARGHEZZA;
            }

            @Override
            public int getScrollableBlockIncrement(Rectangle visibile, int orientamento, int direzione) {
                return Math.max(LARGHEZZA, visibile.width - LARGHEZZA);
            }

            @Override
            public boolean getScrollableTracksViewportWidth() {
                return getParent() != null && getParent().getWidth() >= getPreferredSize().width;
            }

            @Override
            public boolean getScrollableTracksViewportHeight() {
                return true;
            }
        }
    }

    /** La carta di un anno: in alto lo stato, in grande l'importo, sotto il resto. È un pulsante: si sceglie anche da tastiera. */
    static final class CartaAnno extends JToggleButton {
        private static final long serialVersionUID = 1L;
        private int minima = CarteAnni.LARGHEZZA;

        /** Una carta che non è un anno, senza stato in alto. */
        CartaAnno(String titolo, String importo, JComponent sotto) {
            this(titolo, null, null, importo, null, sotto);
        }

        /**
         * @param stato {@code null} se non c'è niente da dire
         * @param coloreImporto {@code null} per il colore normale del testo
         */
        CartaAnno(String anno, String stato, SezioniUI.Colore coloreStato, String importo, Color coloreImporto, JComponent sotto) {
            setLayout(new BorderLayout(0, 3));
            JPanel su = Bordo(6, 0);
            su.add(Grande(anno, 1f), BorderLayout.WEST);
            if (stato != null) {
                Pastiglia p = new Pastiglia();
                p.Di(stato, coloreStato.Da());
                su.add(p, BorderLayout.EAST);
            }
            add(su, BorderLayout.NORTH);
            JLabel v = Grande(importo, 4f);
            if (coloreImporto != null) v.setForeground(coloreImporto);
            add(v, BorderLayout.CENTER);
            add(sotto, BorderLayout.SOUTH);
            Color acceso = com.formdev.flatlaf.FlatLaf.isLafDark() ? new Color(0x3D7DCA) : new Color(0x1F6FC4);
            putClientProperty("JButton.buttonType", "square");
            putClientProperty("FlatLaf.style", "background: " + Esa(MascheraUI.ColoreScheda()) + "; borderColor: " + Esa(MascheraUI.ColoreBordo())
                    + "; selectedBackground: " + Esa(Misto(MascheraUI.ColoreScheda(), Accento(), 0.86)) + "; selectedBorderColor: " + Esa(acceso) + "; margin: 6,12,6,12");
            getAccessibleContext().setAccessibleName(anno + (stato == null ? "" : ", " + stato) + ", " + importo);
        }

        @Override
        public Dimension getPreferredSize() {
            Dimension d = getLayout().preferredLayoutSize(this);
            return new Dimension(Math.max(minima, d.width), d.height);
        }

        @Override
        public Dimension getMinimumSize() {
            return getPreferredSize();
        }
    }

    /** Un numero del conto di un anno: il nome piccolo sopra, il valore sotto. */
    static JPanel Valore(String nome, String valore, Color colore) {
        JPanel x = Bordo(0, 0);
        x.add(MascheraUI.EtichettaPiccola(nome), BorderLayout.NORTH);
        JLabel v = Grande(valore, 1f);
        if (colore != null) v.setForeground(colore);
        x.add(v, BorderLayout.CENTER);
        return x;
    }

    /**
     * Due gruppi ai lati di una riga. Quando non ci stanno insieme il secondo va sotto e la riga cresce: con un {@code BorderLayout} il
     * secondo coprirebbe il primo.
     */
    static final class DueEstremi extends JPanel {
        private static final long serialVersionUID = 1L;
        private static final int SPAZIO = 10, SOTTO = 6;
        private final JComponent uno, due;

        DueEstremi(JComponent uno, JComponent due) {
            super(null);
            setOpaque(false);
            this.uno = uno;
            this.due = due;
            add(uno);
            add(due);
        }

        private boolean Impilati(int larghezza) {
            return due.isVisible() && larghezza > 0 && Insieme(uno, due) > larghezza;
        }

        /** Quanto serve perché due componenti stiano sulla stessa riga. */
        static int Insieme(JComponent uno, JComponent due) {
            return uno.getPreferredSize().width + SPAZIO + due.getPreferredSize().width;
        }

        @Override
        public Dimension getPreferredSize() {
            Dimension a = uno.getPreferredSize(), b = due.isVisible() ? due.getPreferredSize() : new Dimension(0, 0);
            if (Impilati(getWidth())) return new Dimension(Math.max(a.width, b.width), a.height + SOTTO + b.height);
            return new Dimension(a.width + SPAZIO + b.width, Math.max(a.height, b.height));
        }

        @Override
        public Dimension getMinimumSize() {
            int larga = Math.max(uno.getPreferredSize().width, due.isVisible() ? due.getPreferredSize().width : 0);
            return new Dimension(larga, getPreferredSize().height);
        }

        @Override
        public void setBounds(int x, int y, int larghezza, int altezza) {
            boolean cambiata = larghezza != getWidth();
            super.setBounds(x, y, larghezza, altezza);
            //come SezioniUI.FilaACapo: l'altezza che serve si sa solo adesso, e durante la disposizione Swing non la guarderebbe
            if (cambiata && getPreferredSize().height != altezza) SwingUtilities.invokeLater(this::revalidate);
        }

        @Override
        public void doLayout() {
            Dimension a = uno.getPreferredSize(), b = due.getPreferredSize();
            int w = getWidth(), h = getHeight();
            if (Impilati(w)) {
                uno.setBounds(0, 0, Math.min(a.width, w), a.height);
                //un FlowLayout lascia la sua distanza anche davanti al primo: senza toglierla la seconda riga parte più a destra
                int prima = due.getLayout() instanceof FlowLayout f ? f.getHgap() : 0;
                due.setBounds(-prima, a.height + SOTTO, Math.min(b.width, w + prima), b.height);
            } else {
                uno.setBounds(0, (h - a.height) / 2, Math.min(a.width, w), a.height);
                due.setBounds(w - b.width, (h - b.height) / 2, b.width, b.height);
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ dentro le schede di destra

    /** Rimette le righe di una tabella. */
    static void Metti(JTable t, List<Object[]> righe) {
        DefaultTableModel m = (DefaultTableModel) t.getModel();
        Tabelle.Funzioni_PulisciTabella(m);
        for (Object[] r : righe) m.addRow(r);
    }

    /** Rimette il contenuto di una scheda, un componente sotto l'altro. */
    static void Metti(JPanel dove, int distanza, List<? extends JComponent> che) {
        dove.removeAll();
        dove.add(MascheraUI.Colonna(distanza, che.toArray(JComponent[]::new)), BorderLayout.CENTER);
        Icone.AdattaIconeAlTema(dove);
    }

    /** Una scheda di destra con dei fatti, che senza fatti non si vede. */
    static final class Riquadri {
        private final JPanel dentro = Bordo(0, 0);
        final JPanel scheda;

        Riquadri(String titolo) {
            scheda = MascheraUI.Scheda(titolo, dentro, null);
        }

        void Mostra(List<Principale_SituazioneImport.Fatto> fatti) {
            List<JComponent> l = new ArrayList<>();
            for (Principale_SituazioneImport.Fatto f : fatti) {
                JTextArea titolo = GUI_Dashboard.TestoACapo(f.titolo());
                titolo.setFont(Grande("", 0f).getFont());
                l.add(f.testo().isEmpty() ? titolo : MascheraUI.Colonna(1, titolo, GUI_Dashboard.TestoACapo(f.testo())));
            }
            Metti(dentro, 9, l);
            scheda.setVisible(!l.isEmpty());
        }
    }

    /** La pastiglia dello stato in cima alla scheda. */
    static JPanel Pillola(Principale_RT_Vista.StatoAnno s) {
        Pastiglia p = new Pastiglia();
        p.Di(s.testo(), s.colore().Da());
        return SezioniUI.Fila(FlowLayout.LEFT, 0, p);
    }

    /** Un avviso già pieno, vedi {@link Striscia}. */
    static Striscia Avviso(SezioniUI.Colore colore, String titolo, String testo) {
        Striscia s = new Striscia(colore);
        s.Mostra(titolo, testo);
        return s;
    }

    /** Il nome della riga scelta, più piccolo se è lungo. */
    static JLabel Titolo(String testo) {
        JLabel l = Testuale(Grande(" ", testo.length() > 24 ? 3f : 9f));
        l.setText(testo);
        return l;
    }

    /** Un file con i suoi pulsanti. {@code stato} {@code null} vale integro. */
    static JPanel RigaFile(String nome, String tipo, Dichiarazioni.StatoFile stato, JButton... azioni) {
        JLabel n = Testuale(new JLabel(" ")), sotto = Testuale(MascheraUI.EtichettaPiccola(" "));
        n.setText(nome);
        n.setToolTipText(Suggerimento(nome));
        boolean integro = stato == null || stato == Dichiarazioni.StatoFile.INTEGRO;
        sotto.setText(integro ? tipo : stato == Dichiarazioni.StatoFile.MANCANTE ? "Non c'è più" : "Cambiato dopo la generazione");
        if (!integro) sotto.setForeground(SezioniUI.Colore.ARANCIO.Da());
        JPanel testi = Bordo(0, 1);
        testi.add(n, BorderLayout.NORTH);
        testi.add(sotto, BorderLayout.CENTER);
        JPanel destra = new JPanel(new GridBagLayout());
        destra.setOpaque(false);
        destra.add(SezioniUI.Fila(FlowLayout.RIGHT, 0, azioni));
        JPanel r = Bordo(8, 0);
        r.add(testi, BorderLayout.CENTER);
        r.add(destra, BorderLayout.EAST);
        return r;
    }

    // ------------------------------------------------------------------------------------------------ tabelle

    /** Il fondo di una riga non scelta, a righe alterne come nelle altre tabelle del programma. */
    static Color SfondoRiga(int riga) {
        if (com.formdev.flatlaf.FlatLaf.isLafDark()) return riga % 2 == 0 ? Tabelle.grigio : Tabelle.grigioScuro;
        return riga % 2 == 0 ? Tabelle.grigioChiaro : Tabelle.bianco;
    }

    /** Come si disegna una colonna. */
    enum Colonne {
        TESTO, QUANTITA, EURO,
        /** Importo verde o rosso secondo il segno. */
        RISULTATO
    }

    /**
     * Il disegno di una colonna: numeri italiani a destra, zero come trattino. <b>Solo resa a video</b>, il valore del modello non cambia
     * mai: chi calcola, filtra, ordina ed esporta legge da lì. Il componente del renderer predefinito è uno solo per tutta la tabella e
     * qui se ne cambiano allineamento e colore: in una tabella che la usa, la usano tutte le colonne che si vedono. Sta sulla colonna e chiede ogni volta il renderer predefinito della
     * tabella, perché {@code Tabelle.Colora…} lo sostituisce a ogni riempimento.
     */
    static class Cella implements TableCellRenderer {
        private final Colonne tipo;

        Cella(Colonne tipo) {
            this.tipo = tipo;
        }

        /** Il testo da mostrare, per chi ne vuole uno diverso dal valore. */
        String Testo(JTable t, Object valore, int rigaModello) {
            String grezzo = valore == null ? "" : valore.toString();
            //un nome di token che comincia con <html> resta testo: lo spazio davanti basta a non farlo interpretare
            if (tipo == Colonne.TESTO) return grezzo.regionMatches(true, 0, "<html", 0, 5) ? " " + grezzo : grezzo;
            if (tipo == Colonne.QUANTITA) return Principale_RW_Vista.Quantita(grezzo);
            String f = FormatoNumeri.Formatta(grezzo, FormatoNumeri.Tipo.EURO);
            if (f == null) return grezzo;
            return Principale_RT_Vista.Numero(grezzo).signum() == 0 ? "-" : f + " €";
        }

        String Suggerimento(JTable t, Object valore, int rigaModello, String testo) {
            return SchedaUI.Suggerimento(NomiNFT.Esteso(testo));
        }

        @Override
        public Component getTableCellRendererComponent(JTable t, Object valore, boolean scelta, boolean fuoco, int riga, int colonna) {
            int rigaModello = t.convertRowIndexToModel(riga);
            String testo = Testo(t, valore, rigaModello);
            Component c = t.getDefaultRenderer(Object.class).getTableCellRendererComponent(t, testo, scelta, false, riga, colonna);
            if (!(c instanceof JLabel l)) return c;
            l.setHorizontalAlignment(tipo == Colonne.TESTO ? SwingConstants.LEFT : SwingConstants.RIGHT);
            l.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
            l.setToolTipText(Suggerimento(t, valore, rigaModello, testo));
            if (scelta) {
                l.setForeground(t.getSelectionForeground());
                return l;
            }
            l.setBackground(SfondoRiga(riga));
            int segno = tipo == Colonne.RISULTATO ? Principale_RT_Vista.Numero(valore).signum() : 0;
            l.setForeground(segno > 0 ? Principale_GiacenzeaData_Maschera.Verde() : segno < 0 ? Principale_GiacenzeaData_Maschera.Rosso()
                    : tipo != Colonne.TESTO && testo.equals("-") ? MascheraUI.ColoreSecondario() : UIManager.getColor("Label.foreground"));
            return l;
        }
    }

    /** Una colonna di pastiglie: {@link #Pastiglia} decide testo e colore, senza testo la cella resta vuota. */
    abstract static class ColonnaPastiglie implements TableCellRenderer {
        private final CellaPastiglia cella = new CellaPastiglia();

        abstract Principale_RT_Vista.StatoAnno Stato(JTable t, int rigaModello);

        String Suggerimento(JTable t, int rigaModello) {
            return null;
        }

        @Override
        public Component getTableCellRendererComponent(JTable t, Object valore, boolean scelta, boolean fuoco, int riga, int colonna) {
            int rigaModello = t.convertRowIndexToModel(riga);
            Principale_RT_Vista.StatoAnno s = Stato(t, rigaModello);
            boolean vuota = s == null || s.testo().isEmpty();
            cella.pastiglia.Di(vuota ? "" : s.testo(), scelta ? t.getSelectionForeground() : vuota ? Color.GRAY : s.colore().Da());
            cella.pastiglia.setVisible(!vuota);
            cella.setBackground(scelta ? Tabelle.SfondoSelezione(riga) : SfondoRiga(riga));
            cella.setToolTipText(vuota ? null : SchedaUI.Suggerimento(Suggerimento(t, rigaModello)));
            return cella;
        }
    }

    /** Righe alte quanto serve al carattere scelto, senza linee verticali. */
    static int AltezzaRiga(JTable t) {
        return Math.max(26, t.getFontMetrics(t.getFont()).getHeight() + 8);
    }

    static void PreparaElenco(JTable t, int altezzaIntestazione) {
        t.setRowHeight(AltezzaRiga(t));
        t.setShowVerticalLines(false);
        t.setIntercellSpacing(new Dimension(0, 1));
        t.getTableHeader().setPreferredSize(new Dimension(t.getColumnModel().getTotalColumnWidth(), altezzaIntestazione));
    }

    /** La colonna del modello, dovunque sia a video. */
    static TableColumn ColonnaDi(JTable t, int modello) {
        return t.getColumnModel().getColumn(t.convertColumnIndexToView(modello));
    }

    /**
     * Titolo, larghezza e disegno di una colonna. Le colonne nascoste restano nella vista con larghezza zero, mai tolte: l'esportazione in
     * Excel conta le colonne della vista e legge quelle del modello.
     */
    static void Colonna(JTable t, int modello, String titolo, int minima, int preferita, TableCellRenderer disegno) {
        TableColumn c = ColonnaDi(t, modello);
        //prima il massimo: con quello del .form un minimo più grande verrebbe tagliato
        c.setMaxWidth(Integer.MAX_VALUE);
        c.setMinWidth(minima);
        c.setPreferredWidth(preferita);
        c.setHeaderValue(titolo);
        if (disegno != null) c.setCellRenderer(disegno);
    }

    /** Una colonna che si vede solo se almeno una riga ha qualcosa. */
    static void SoloSePiena(JTable t, int colonna, String titolo, int minima, int larga) {
        for (int r = 0; r < t.getRowCount(); r++) {
            if (!String.valueOf(t.getModel().getValueAt(r, colonna)).isBlank()) {
                Colonna(t, colonna, titolo, minima, larga, null);
                return;
            }
        }
        Nascondi(t, colonna);
    }

    static void Nascondi(JTable t, int... modello) {
        for (int m : modello) {
            TableColumn c = ColonnaDi(t, m);
            c.setMinWidth(0);
            c.setPreferredWidth(0);
            c.setMaxWidth(0);
        }
    }

    /** Client property {@code Integer}: sotto questa larghezza la somma nell'intestazione va a capo, e serve una riga in più. */
    static final String SOMMA_A_CAPO_SOTTO = "SchedaUI.sommaACapoSotto";

    /**
     * Una tabella le cui colonne non stanno nemmeno alle larghezze minime scorre in orizzontale, invece di nascondere le ultime.
     */
    static void AdattaScorrimento(JTable t, JScrollPane scorri, int altezzaIntestazione) {
        int minimo = 0, comodo = 0;
        for (int i = 0; i < t.getColumnCount(); i++) {
            minimo += t.getColumnModel().getColumn(i).getMinWidth();
            comodo += t.getColumnModel().getColumn(i).getPreferredWidth();
        }
        int spazio = scorri.getViewport().getWidth();
        if (spazio <= 0) return;
        boolean scorre = minimo > spazio;
        int modo = scorre ? JTable.AUTO_RESIZE_OFF : JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS;
        if (t.getAutoResizeMode() != modo) t.setAutoResizeMode(modo);
        //con le colonne strette la somma sotto il titolo va a capo: serve una riga in più
        int stretta = t.getClientProperty("QtaPerToken") != null ? 860 : t.getClientProperty(SOMMA_A_CAPO_SOTTO) instanceof Integer i ? i : 0;
        int alta = altezzaIntestazione + (spazio < stretta ? 14 : 0);
        t.getTableHeader().setPreferredSize(new Dimension(scorre ? comodo : spazio, alta));
        t.getTableHeader().revalidate();
    }

    static void SegueLarghezza(JTable t, JScrollPane scorri, int altezzaIntestazione) {
        scorri.getViewport().addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                AdattaScorrimento(t, scorri, altezzaIntestazione);
            }
        });
    }

    /**
     * Una tabella ridotta a un elenco breve di voci su più righe, disegnate da {@code disegno} nella prima colonna. Le altre restano con
     * larghezza zero: il menu, la copia e l'esportazione della tabella continuano a vederle.
     */
    static void ComeElencoBreve(JTable t, TableCellRenderer disegno) {
        for (int i = 1; i < t.getColumnCount(); i++) Nascondi(t, t.convertColumnIndexToModel(i));
        Colonna(t, t.convertColumnIndexToModel(0), t.getColumnName(0), 100, 200, disegno);
        t.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        t.setShowGrid(false);
        t.setIntercellSpacing(new Dimension(0, 0));
        t.setBackground(MascheraUI.ColoreScheda());
    }

    /** Una voce dell'elenco breve: in alto che cosa e quanto vale, sotto i dettagli in piccolo. */
    abstract static class Voce extends JPanel implements TableCellRenderer {
        private static final long serialVersionUID = 1L;
        final JLabel cosa = Testuale(Grande(" ", 0f)), quanto = new JLabel(" "), dettaglio = Testuale(MascheraUI.EtichettaPiccola(" "));

        Voce() {
            super(new BorderLayout(8, 0));
            setBorder(BorderFactory.createEmptyBorder(3, 2, 4, 2));
            add(cosa, BorderLayout.CENTER);
            add(quanto, BorderLayout.EAST);
            add(dettaglio, BorderLayout.SOUTH);
        }

        /** Scrive le tre etichette per la riga; i colori di una riga non scelta li può cambiare. */
        abstract void Riempi(TableModel m, int rigaModello);

        int Altezza() {
            return getPreferredSize().height;
        }

        @Override
        public Component getTableCellRendererComponent(JTable t, Object valore, boolean scelta, boolean fuoco, int riga, int colonna) {
            setBackground(scelta ? t.getSelectionBackground() : MascheraUI.ColoreScheda());
            Color testo = scelta ? t.getSelectionForeground() : UIManager.getColor("Label.foreground");
            cosa.setForeground(testo);
            quanto.setForeground(testo);
            dettaglio.setForeground(scelta ? testo : MascheraUI.ColoreSecondario());
            Color prima = quanto.getForeground();
            Riempi(t.getModel(), t.convertRowIndexToModel(riga));
            if (scelta) quanto.setForeground(prima);
            setToolTipText(SchedaUI.Suggerimento(dettaglio.getText()));
            return this;
        }
    }
}
