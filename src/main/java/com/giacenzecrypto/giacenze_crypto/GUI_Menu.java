package com.giacenzecrypto.giacenze_crypto;

import com.formdev.flatlaf.FlatLaf;
import com.giacenzecrypto.giacenze_crypto.Principale_Menu.Sezione;
import com.giacenzecrypto.giacenze_crypto.Principale_Menu.Voce;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Il menu a sinistra della finestra principale (25/12/2026), al posto delle linguette, del titolo e delle date in alto. Largo mostra le pagine della
 * sezione aperta, stretto le sole icone, con le pagine in un riquadro a fianco. In fondo quello che serve da qualunque pagina: la versione nuova, i
 * movimenti da salvare, gli errori e il profilo.
 *
 * <p>Non decide niente: le pagine le apre e le segue {@link Azioni}, i pulsanti di salvataggio e degli errori premono quelli di prima. Si ridisegna per
 * intero a ogni cambiamento ({@link #Ricostruisci}), quindi lo stato sta solo nei campi.</p>
 *
 * <p><b>Il nome di un profilo non va mai nel log</b>: i suoi pulsanti sono segnati con {@link LoggerGC#NonRegistrare}.</p>
 */
final class GUI_Menu extends JPanel {

    private static final long serialVersionUID = 1L;

    /** Quello che il menu chiede alla finestra principale. */
    interface Azioni {
        void Apri(Voce voce);

        /** La finestra con versione, fonti dei dati e licenze. */
        void Informazioni();

        void VaiA();

        void Errori();

        void Salva();

        void Annulla();

        void NuovaVersione();

        /** I profili fra cui scegliere e l'apertura di quello scelto. */
        void Profili(Component accanto);

        /** L'utente ha scelto il menu largo o stretto. */
        void Stretto(boolean si);
    }

    private static final int LARGO = 236, STRETTO = 58;
    private static final int RIENTRO = 32;
    /** I tasti di <i>Vai a</i>, come si scrivono su questo computer. */
    private static final String TASTI = (System.getProperty("os.name", "").startsWith("Mac") ? "Cmd" : "Ctrl") + "+K";
    /** Il corpo del carattere con cui sono misurate le righe. */
    private static final float CARATTERE = 13f;

    private final transient Azioni azioni;
    private Voce aperta = Voce.DASHBOARD;
    /** L'ultima pagina vista di ogni sezione: riaprendola si torna lì. */
    private final Map<Sezione, Voce> ultime = new EnumMap<>(Sezione.class);
    /** L'utente ha chiuso l'elenco della sezione aperta. */
    private boolean richiusa;
    private boolean stretto;
    private transient Principale_Errori.Contatori errori;
    /** Il testo sui movimenti da salvare, vuoto se non c'è niente da salvare. */
    private String daSalvare = "";
    private String versioneNuova = "";
    private String profilo = "";
    private JScrollPane elenco;
    private boolean pronto;

    GUI_Menu(Azioni azioni) {
        super(new BorderLayout());
        this.azioni = azioni;
        for (Sezione s : Sezione.values()) ultime.put(s, s.Voci().get(0));
        pronto = true;
        Ricostruisci();
    }

    // ------------------------------------------------------------------------------------------------ stato

    /** La pagina che si vede adesso. */
    void Aperta(Voce v) {
        ultime.put(v.sezione, v);
        if (v == aperta) return;
        if (v.sezione != aperta.sezione) richiusa = false;
        aperta = v;
        Ricostruisci();
    }

    /** La pagina scelta in una sezione che non è quella aperta. */
    void Ultima(Voce v) {
        ultime.put(v.sezione, v);
    }

    Voce Aperta() {
        return aperta;
    }

    void Errori(Principale_Errori.Contatori c) {
        if (c.equals(errori)) return;
        errori = c;
        Ricostruisci();
    }

    void DaSalvare(String testo) {
        if (testo.equals(daSalvare)) return;
        daSalvare = testo;
        Ricostruisci();
    }

    /** @param versione vuota se non ce n'è una nuova */
    void VersioneNuova(String versione) {
        if (versione.equals(versioneNuova)) return;
        versioneNuova = versione;
        Ricostruisci();
    }

    void Profilo(String nome) {
        if (nome.equals(profilo)) return;
        profilo = nome;
        Ricostruisci();
    }

    void Stretto(boolean si) {
        if (si == stretto) return;
        stretto = si;
        Ricostruisci();
    }

    boolean Stretto() {
        return stretto;
    }

    // ------------------------------------------------------------------------------------------------ colori

    /** Il blu dei pulsanti principali. */
    static Color Blu() {
        return FlatLaf.isLafDark() ? new Color(0x3D7DCA) : new Color(0x1F6FC4);
    }

    private static Color Tema(String chiave, Color altrimenti) {
        Color c = UIManager.getColor("Giacenze.menu" + chiave);
        return c != null ? c : altrimenti;
    }

    private static Color Sfondo() {
        return Tema("Sfondo", MascheraUI.ColoreScheda());
    }

    private static Color Testo() {
        return Tema("Testo", UIManager.getColor("Label.foreground"));
    }

    private static Color Secondario() {
        return Tema("Secondario", MascheraUI.ColoreSecondario());
    }

    private static Color Scelta() {
        return Tema("Scelta", SchedaUI.Misto(MascheraUI.ColoreScheda(), Blu(), FlatLaf.isLafDark() ? 0.68 : 0.86));
    }

    private static Color SceltaTesto() {
        return Tema("SceltaTesto", FlatLaf.isLafDark() ? new Color(0xCFE3FA) : new Color(0x174F8C));
    }

    private static Color Passaggio() {
        return Tema("Passaggio", SchedaUI.Misto(MascheraUI.ColoreScheda(), UIManager.getColor("Label.foreground"), 0.94));
    }

    private static Color Bordo() {
        return Tema("Bordo", MascheraUI.ColoreBordo());
    }

    private static Color Avviso() {
        return Tema("Avviso", SezioniUI.Colore.ARANCIO.Da());
    }

    private static Color Errore() {
        return Tema("Errore", Principale_GiacenzeaData_Maschera.Rosso());
    }

    private static Color Accento() {
        return Tema("Accento", SezioniUI.Colore.BLU.Da());
    }

    // ------------------------------------------------------------------------------------------------ pezzi

    private static void Tondo(Graphics g, Color k, int x, int y, int w, int h, int arco) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(k);
        g2.fillRoundRect(x, y, w, h, arco, arco);
        g2.dispose();
    }

    /** Una riga del menu: il fondo arrotondato dice qual è la pagina aperta, a destra il numero degli errori e la freccia di una sezione. */
    private static final class Riga extends JButton {

        private static final long serialVersionUID = 1L;
        private final boolean scelta;
        private int numero;
        private Color coloreNumero;
        private transient Icon freccia;
        /** Il puntino sulla sola icona del menu stretto. */
        private boolean punto;
        /** Il fuoco è arrivato con Tab: solo allora si vede. */
        private boolean daTastiera;

        Riga(String testo, Icon icona, Color colore, boolean scelta, boolean grassetto, int rientro, int alto) {
            super(testo, icona);
            this.scelta = scelta;
            int alta = Math.max(alto, getFontMetrics(UIManager.getFont("Label.font")).getHeight() + 8);
            //i nomi vengono anche dai dati (il profilo): mai interpretarli come HTML
            putClientProperty("html.disable", Boolean.TRUE);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setRolloverEnabled(true);
            //con il mouse il fuoco resta alla pagina, con Tab il menu si raggiunge
            setRequestFocusEnabled(false);
            setForeground(colore);
            setFont(UIManager.getFont("Label.font").deriveFont(grassetto ? Font.BOLD : Font.PLAIN));
            setHorizontalAlignment(testo.isEmpty() ? CENTER : LEFT);
            setIconTextGap(12);
            setMargin(new Insets(0, 0, 0, 0));
            setBorder(BorderFactory.createEmptyBorder(0, testo.isEmpty() ? 0 : 10 + rientro, 0, testo.isEmpty() ? 0 : 8));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setAlignmentX(testo.isEmpty() ? 0.5f : 0f);
            setPreferredSize(new Dimension(testo.isEmpty() ? 42 : getPreferredSize().width, alta));
            setMinimumSize(new Dimension(20, alta));
            setMaximumSize(new Dimension(testo.isEmpty() ? 42 : Integer.MAX_VALUE, alta));
            addFocusListener(new java.awt.event.FocusAdapter() {
                @Override
                public void focusGained(java.awt.event.FocusEvent e) {
                    daTastiera = e.getCause() == java.awt.event.FocusEvent.Cause.TRAVERSAL_FORWARD || e.getCause() == java.awt.event.FocusEvent.Cause.TRAVERSAL_BACKWARD;
                    repaint();
                }
            });
        }

        Riga Numero(int n, Color colore) {
            numero = n;
            coloreNumero = colore;
            if (n > 0) getAccessibleContext().setAccessibleName(getText() + ", " + n);
            return Margine();
        }

        Riga Freccia(Icon f) {
            freccia = f;
            return Margine();
        }

        /** Il testo si ferma prima del numero e della freccia. */
        private Riga Margine() {
            Insets i = getInsets();
            int d = 8 + (freccia == null ? 0 : freccia.getIconWidth() + 6) + (numero > 0 ? LargoNumero() + 6 : 0);
            if (!getText().isEmpty()) setBorder(BorderFactory.createEmptyBorder(0, i.left, 0, d));
            return this;
        }

        private Font FontNumero() {
            return getFont().deriveFont(Font.BOLD, getFont().getSize2D() - 1f);
        }

        private int LargoNumero() {
            return Math.max(20, getFontMetrics(FontNumero()).stringWidth("" + numero) + 14);
        }

        @Override
        protected void paintComponent(Graphics g) {
            if (scelta) Tondo(g, Scelta(), 0, 0, getWidth(), getHeight(), 16);
            else if (getModel().isRollover() || getModel().isPressed()) Tondo(g, Passaggio(), 0, 0, getWidth(), getHeight(), 16);
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Object testo = java.awt.Toolkit.getDefaultToolkit().getDesktopProperty("awt.font.desktophints");
            if (testo instanceof Map<?, ?> m) g2.addRenderingHints(m);
            else g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int x = getWidth() - 8;
            if (freccia != null) {
                x -= freccia.getIconWidth();
                freccia.paintIcon(this, g2, x, (getHeight() - freccia.getIconHeight()) / 2);
                x -= 6;
            }
            if (numero > 0 && !getText().isEmpty()) {
                int w = LargoNumero(), h = 19, y = (getHeight() - h) / 2;
                x -= w;
                Tondo(g2, new Color(coloreNumero.getRed(), coloreNumero.getGreen(), coloreNumero.getBlue(), 46), x, y, w, h, h);
                g2.setFont(FontNumero());
                g2.setColor(coloreNumero);
                FontMetrics f = g2.getFontMetrics();
                g2.drawString("" + numero, x + (w - f.stringWidth("" + numero)) / 2, y + (h - f.getHeight()) / 2 + f.getAscent());
            }
            if (punto) {
                g2.setColor(Avviso());
                g2.fillOval(getWidth() - 12, 5, 7, 7);
            }
            if (isFocusOwner() && daTastiera) {
                g2.setColor(Accento());
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
            }
            g2.dispose();
        }
    }

    private static JPanel Pila() {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setOpaque(false);
        return p;
    }

    private static JLabel Titoletto(String t, int rientro) {
        JLabel l = new JLabel(t);
        l.setForeground(Secondario());
        l.setFont(l.getFont().deriveFont(l.getFont().getSize2D() - 1f));
        l.setBorder(BorderFactory.createEmptyBorder(9, 10 + rientro, 3, 0));
        l.setAlignmentX(0f);
        return l;
    }

    /** Il marchio: da qui si aprono le informazioni con le fonti dei dati, che devono restare raggiungibili da ogni pagina. */
    private JButton Marchio(int lato) {
        Image i = new ImageIcon(VarStatiche.getPathRisorse() + "logo.png").getImage();
        //il file sta accanto al jar: se manca resta comunque un pulsante da premere
        Riga b = new Riga("", i.getWidth(null) > 0 ? Marchio(i, lato) : Icone.Svg("Info", 22, Testo()), Testo(), false, false, 0, lato + 6);
        b.setToolTipText("Informazioni sul programma, fonti dei dati e licenze");
        b.getAccessibleContext().setAccessibleName(b.getToolTipText());
        b.setName("menu.informazioni");
        b.addActionListener(e -> azioni.Informazioni());
        return b;
    }

    private static Image marchio;

    /** Il file è grande: ridotto una volta sola alla misura del monitor, anche con lo schermo ingrandito. */
    private static Icon Marchio(Image i, int lato) {
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                double scala = g2.getTransform().getScaleX();
                int vero = (int) Math.ceil(lato * Math.max(1, scala));
                if (marchio == null || marchio.getWidth(null) != vero) marchio = new ImageIcon(i.getScaledInstance(vero, vero, Image.SCALE_SMOOTH)).getImage();
                g2.drawImage(marchio, x, y, lato, lato, null);
                g2.dispose();
            }

            @Override
            public int getIconWidth() {
                return lato;
            }

            @Override
            public int getIconHeight() {
                return lato;
            }
        };
    }

    private Riga Comando(String nome, String testo, String icona, Color colore, boolean grassetto, int alta, String suggerimento, Runnable azione) {
        Riga r = new Riga(testo, Icone.Svg(icona, testo.isEmpty() ? 22 : 20, colore), colore, false, grassetto, 0, alta);
        r.setName("menu." + nome);
        r.setToolTipText(suggerimento);
        if (testo.isEmpty()) r.getAccessibleContext().setAccessibleName(suggerimento);
        r.addActionListener(e -> azione.run());
        return r;
    }

    // ------------------------------------------------------------------------------------------------ disegno

    @Override
    public void updateUI() {
        super.updateUI();
        //dopo che anche gli altri componenti hanno i colori nuovi
        if (pronto) SwingUtilities.invokeLater(this::Ricostruisci);
    }

    private void Ricostruisci() {
        Component fuoco = java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        String nome = fuoco != null && SwingUtilities.isDescendingFrom(fuoco, this) ? fuoco.getName() : null;
        java.awt.Point scorso = elenco == null ? new java.awt.Point() : elenco.getViewport().getViewPosition();
        removeAll();
        setBackground(Sfondo());
        setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, UIManager.getColor("Giacenze.menuSfondo") != null ? Sfondo() : Bordo()),
                BorderFactory.createEmptyBorder(8, stretto ? 7 : 10, 8, stretto ? 7 : 10)));
        //con un carattere più grande di quello di serie i nomi non ci starebbero
        int larga = stretto ? STRETTO : Math.round(LARGO * Math.max(1f, UIManager.getFont("Label.font").getSize2D() / CARATTERE));
        setPreferredSize(new Dimension(larga, 200));
        setMinimumSize(new Dimension(larga, 100));
        add(stretto ? TestaStretta() : Testa(), BorderLayout.NORTH);
        elenco = Scorrevole(stretto ? SezioniStrette() : Sezioni());
        add(elenco, BorderLayout.CENTER);
        add(stretto ? FondoStretto() : Fondo(), BorderLayout.SOUTH);
        revalidate();
        repaint();
        SwingUtilities.invokeLater(() -> {
            //l'elenco resta dov'era, e la pagina aperta si deve vedere anche se l'ha scelta un pulsante di un'altra pagina
            elenco.getViewport().setViewPosition(scorso);
            for (Component c : Tutti(elenco)) if (c instanceof Riga r && r.scelta) r.scrollRectToVisible(new java.awt.Rectangle(0, 0, r.getWidth(), r.getHeight()));
        });
        if (nome != null) for (Component c : Tutti(this)) if (nome.equals(c.getName())) c.requestFocusInWindow(java.awt.event.FocusEvent.Cause.TRAVERSAL_FORWARD);
    }

    private static List<Component> Tutti(java.awt.Container k) {
        List<Component> l = new java.util.ArrayList<>();
        for (Component c : k.getComponents()) {
            l.add(c);
            if (c instanceof java.awt.Container x) l.addAll(Tutti(x));
        }
        return l;
    }

    /** Su un monitor basso, con le Opzioni aperte, le voci non ci stanno tutte. */
    private static JScrollPane Scorrevole(JComponent c) {
        JPanel p = new SchedaUI.Colonna();
        p.add(c, BorderLayout.NORTH);
        JScrollPane s = new JScrollPane(p, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        s.setBorder(BorderFactory.createEmptyBorder(8, 0, 8, 0));
        s.setViewportBorder(null);
        s.setOpaque(false);
        s.getViewport().setOpaque(false);
        s.getVerticalScrollBar().setUnitIncrement(20);
        s.getVerticalScrollBar().setPreferredSize(new Dimension(8, 10));
        return s;
    }

    private JComponent Testa() {
        JPanel riga = new JPanel(new BorderLayout(4, 0));
        riga.setOpaque(false);
        riga.add(Marchio(30), BorderLayout.WEST);
        JLabel n = SchedaUI.Grande("Giacenze Crypto", 1.5f), v = new JLabel("Versione " + VarStatiche.Versione);
        n.setForeground(Testo());
        v.setForeground(Secondario());
        v.setFont(v.getFont().deriveFont(v.getFont().getSize2D() - 1.5f));
        JPanel scritte = Pila();
        scritte.add(n);
        scritte.add(v);
        riga.add(scritte, BorderLayout.CENTER);
        riga.add(Comando("stretto", "", "MenuLaterale", Secondario(), false, 34, "Riduci il menu alle sole icone", () -> azioni.Stretto(true)), BorderLayout.EAST);
        riga.setAlignmentX(0f);
        riga.setMaximumSize(new Dimension(Integer.MAX_VALUE, riga.getPreferredSize().height));
        JPanel p = Pila();
        p.add(riga);
        p.add(Box.createVerticalStrut(8));
        p.add(CampoVaiA());
        return p;
    }

    private JComponent CampoVaiA() {
        JButton b = new JButton("Vai a", Icone.Svg("Cerca", 16, Secondario()));
        b.setName("menu.vaia");
        b.setHorizontalAlignment(SwingConstants.LEFT);
        b.setIconTextGap(8);
        b.setRequestFocusEnabled(false);
        b.setToolTipText("Cerca una pagina o un'opzione");
        b.putClientProperty("FlatLaf.style", "arc: 8; background: " + SchedaUI.Esa(Passaggio()) + "; foreground: " + SchedaUI.Esa(Secondario()) + "; borderColor: " + SchedaUI.Esa(Bordo())
                + "; hoverBackground: " + SchedaUI.Esa(SchedaUI.Misto(Passaggio(), Testo(), 0.95)));
        b.setLayout(new BorderLayout());
        JLabel tasti = new JLabel(TASTI);
        tasti.setForeground(Secondario());
        tasti.setFont(tasti.getFont().deriveFont(tasti.getFont().getSize2D() - 1.5f));
        b.add(tasti, BorderLayout.EAST);
        b.setAlignmentX(0f);
        b.setPreferredSize(new Dimension(10, 32));
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        b.addActionListener(e -> azioni.VaiA());
        return b;
    }

    private JComponent TestaStretta() {
        JPanel p = Pila();
        p.add(Marchio(30));
        p.add(Box.createVerticalStrut(4));
        p.add(Comando("largo", "", "MenuLaterale", Secondario(), false, 36, "Allarga il menu", () -> azioni.Stretto(false)));
        p.add(Comando("vaia", "", "Cerca", Secondario(), false, 36, "Vai a una pagina o a un'opzione (" + TASTI + ")", azioni::VaiA));
        return p;
    }

    private JComponent Sezioni() {
        JPanel p = Pila();
        for (Sezione s : Sezione.values()) {
            boolean qui = s == aperta.sezione, foglia = s.UnaPagina(), estesa = qui && !foglia && !richiusa;
            Color k = qui && foglia ? SceltaTesto() : Testo();
            Riga r = new Riga(s.nome, Icone.Svg(s.icona, 20, k), k, qui && (foglia || !estesa), qui, 0, 36);
            if (foglia || !estesa) r.Numero(s.Errori(errori), Avviso());
            if (!foglia) r.Freccia(Icone.Svg(estesa ? "ChevronGiu" : "ChevronDestra", 16, Secondario()));
            r.setName("menu.sezione." + s.name());
            r.addActionListener(e -> {
                if (qui && !foglia) {
                    richiusa = !richiusa;
                    Ricostruisci();
                } else {
                    azioni.Apri(ultime.get(s));
                }
            });
            p.add(r);
            if (estesa) {
                Pagine(p, s, RIENTRO, null);
                p.add(Box.createVerticalStrut(6));
            }
            p.add(Box.createVerticalStrut(2));
        }
        return p;
    }

    private void Pagine(JPanel p, Sezione s, int rientro, Runnable prima) {
        s.Gruppi().forEach((gruppo, voci) -> {
            if (gruppo.isEmpty()) p.add(Box.createVerticalStrut(2));
            else p.add(Titoletto(gruppo, rientro));
            for (Voce v : voci) {
                boolean qui = v == aperta;
                Riga r = new Riga(v.nome, null, qui ? SceltaTesto() : Testo(), qui, qui, rientro, 28).Numero(v.Errori(errori), Avviso());
                r.setName("menu." + v.name());
                r.addActionListener(e -> {
                    if (prima != null) prima.run();
                    azioni.Apri(v);
                });
                p.add(r);
                p.add(Box.createVerticalStrut(1));
            }
        });
    }

    private JComponent SezioniStrette() {
        JPanel p = Pila();
        for (Sezione s : Sezione.values()) {
            boolean qui = s == aperta.sezione;
            int n = s.Errori(errori);
            Riga r = new Riga("", Icone.Svg(s.icona, 22, qui ? SceltaTesto() : Testo()), Testo(), qui, false, 0, 38);
            r.punto = n > 0;
            r.setName("menu.sezione." + s.name());
            r.setToolTipText(s.nome + (n > 0 ? ", errori da correggere " + n : ""));
            r.getAccessibleContext().setAccessibleName(r.getToolTipText());
            r.addActionListener(e -> {
                if (s.UnaPagina()) azioni.Apri(ultime.get(s));
                else Fianco(r, x -> {
                    JLabel t = SchedaUI.Grande(s.nome, 1.5f);
                    t.setForeground(Testo());
                    t.setBorder(BorderFactory.createEmptyBorder(2, 10, 2, 0));
                    t.setAlignmentX(0f);
                    x.add(t);
                    Pagine(x, s, 0, this::ChiudiFianco);
                });
            });
            p.add(r);
            p.add(Box.createVerticalStrut(4));
        }
        return p;
    }

    private transient JPopupMenu fianco;

    private void ChiudiFianco() {
        if (fianco != null) fianco.setVisible(false);
    }

    /** Il riquadro accanto a un'icona del menu stretto. */
    private void Fianco(Component accanto, java.util.function.Consumer<JPanel> riempi) {
        JPanel x = Pila();
        riempi.accept(x);
        x.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        x.setPreferredSize(new Dimension(226, x.getPreferredSize().height));
        fianco = new JPopupMenu();
        fianco.setLayout(new BorderLayout());
        fianco.setBackground(Sfondo());
        fianco.setBorder(BorderFactory.createLineBorder(Bordo()));
        fianco.add(x, BorderLayout.CENTER);
        fianco.show(accanto, accanto.getWidth() + 8, 0);
    }

    private JComponent Fondo() {
        JPanel p = Pila();
        if (!versioneNuova.isEmpty()) {
            p.add(Comando("versione", "Scarica la " + versioneNuova, "FrecciaSotto", Accento(), true, 34, "Apre la finestra degli aggiornamenti: novità della versione, download e installazione", azioni::NuovaVersione));
            p.add(Box.createVerticalStrut(4));
        }
        if (!daSalvare.isEmpty()) {
            p.add(RiquadroDaSalvare(null));
            p.add(Box.createVerticalStrut(6));
        }
        int n = errori == null ? 0 : errori.totale();
        if (n > 0) p.add(Comando("errori", "Errori da correggere", "Alert", Errore(), true, 36, "Senza correzione possono rendere sbagliato il calcolo delle plusvalenze", azioni::Errori).Numero(n, Errore()));
        p.add(Box.createVerticalStrut(4));
        p.add(new Linea());
        p.add(Box.createVerticalStrut(4));
        p.add(Persona(profilo));
        return p;
    }

    private Riga Persona(String testo) {
        Riga r = Comando("profilo", testo, "Persona", Testo(), false, 34, null, () -> { });
        r.setToolTipText(testo.isEmpty() ? "Profilo aperto" : "Cambia profilo o gestisci i profili");
        r.addActionListener(e -> azioni.Profili(r));
        LoggerGC.NonRegistrare(r);
        if (!testo.isEmpty()) r.Freccia(Icone.Svg("ChevronDestra", 16, Secondario()));
        return r;
    }

    private JComponent FondoStretto() {
        JPanel p = Pila();
        if (!versioneNuova.isEmpty()) p.add(Comando("versione", "", "FrecciaSotto", Accento(), false, 38, "Scarica la versione " + versioneNuova, azioni::NuovaVersione));
        if (!daSalvare.isEmpty()) {
            Riga[] s = new Riga[1];
            s[0] = Comando("salvataggio", "", "Salva", Avviso(), false, 38, daSalvare, () -> Fianco(s[0], x -> x.add(RiquadroDaSalvare(this::ChiudiFianco))));
            p.add(s[0]);
        }
        int n = errori == null ? 0 : errori.totale();
        if (n > 0) p.add(Comando("errori", "", "Alert", Errore(), false, 38, "Errori da correggere: " + n, azioni::Errori));
        p.add(Persona(""));
        return p;
    }

    /** Il riquadro con quanto c'è da salvare e i due pulsanti, che premono quelli di Transazioni. */
    private JComponent RiquadroDaSalvare(Runnable prima) {
        JPanel x = new JPanel(new BorderLayout(0, 7)) {
            private static final long serialVersionUID = 1L;

            @Override
            protected void paintComponent(Graphics g) {
                Tondo(g, SchedaUI.Misto(Sfondo(), Avviso(), 0.88), 0, 0, getWidth(), getHeight(), 16);
            }
        };
        x.setOpaque(false);
        x.setBorder(BorderFactory.createEmptyBorder(8, 10, 9, 10));
        JLabel t = SchedaUI.Grande(daSalvare, 0f);
        t.setForeground(Avviso());
        t.setToolTipText("Se chiudi il programma senza salvare vanno persi");
        x.add(t, BorderLayout.NORTH);
        JButton salva = new JButton("Salva"), annulla = new JButton("Annulla");
        SchedaUI.Primario(salva, "Salva", "Salva", "Scrive le modifiche nell'archivio");
        salva.setIcon(Icone.Svg("Salva", 17, Color.WHITE));
        annulla.setIcon(Icone.Svg("Annulla", 17, UIManager.getColor("Button.foreground")));
        annulla.setToolTipText("Torna ai movimenti dell'ultimo salvataggio");
        salva.setName("menu.salva");
        annulla.setName("menu.annulla");
        for (JButton b : List.of(salva, annulla)) {
            b.setMargin(new Insets(2, 4, 2, 4));
            b.setIconTextGap(6);
            b.setPreferredSize(new Dimension(10, 30));
            b.setRequestFocusEnabled(false);
        }
        salva.addActionListener(e -> {
            if (prima != null) prima.run();
            azioni.Salva();
        });
        annulla.addActionListener(e -> {
            if (prima != null) prima.run();
            azioni.Annulla();
        });
        JPanel due = new JPanel(new GridLayout(1, 2, 8, 0));
        due.setOpaque(false);
        due.add(salva);
        due.add(annulla);
        x.add(due, BorderLayout.CENTER);
        x.setAlignmentX(0f);
        x.setMaximumSize(new Dimension(Integer.MAX_VALUE, x.getPreferredSize().height));
        return x;
    }

    /** Una riga sottile. Non un {@code JSeparator}, che nel tema Blu ha il colore delle pagine chiare. */
    private static final class Linea extends JComponent {

        private static final long serialVersionUID = 1L;

        Linea() {
            setAlignmentX(0f);
            setPreferredSize(new Dimension(10, 1));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        }

        @Override
        protected void paintComponent(Graphics g) {
            g.setColor(Bordo());
            g.fillRect(0, 0, getWidth(), 1);
        }
    }
}
