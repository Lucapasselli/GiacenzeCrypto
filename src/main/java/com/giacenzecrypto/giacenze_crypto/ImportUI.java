package com.giacenzecrypto.giacenze_crypto;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import javax.swing.AbstractAction;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.UIManager;

/**
 * I pezzi delle tre finestre da cui entrano i movimenti ({@link GUI_CaricaFile}, {@link GUI_ResocontoImport}, {@link GUI_ExchangeAPI}, 26/12/2026). Come
 * {@link SchedaUI} i colori vengono dal tema e nessun metodo tiene stato.
 *
 * <p><b>I testi crescono fino al corpo dei dialoghi</b> ({@link MascheraUI#CaratteriDaDialogo}) una volta sola: un pezzo rifatto a finestra aperta passa da
 * {@link #Pronto} prima di essere aggiunto, mai dopo, o crescerebbe di nuovo.</p>
 */
final class ImportUI {

    /** La finestra intera sta anche in uno schermo da 1366 per 768. */
    static final int LARGA = 1180, ALTA = 728;

    private static final String ALTO = "ImportUI.alto", POSIZIONE = "ImportUI.posizione", RIMETTI = "ImportUI.rimetti";

    private ImportUI() {
    }

    static Icon Logo(String nome, int lato) {
        return LoghiImport.Dammi(LoghiImport.Slug(nome), nome, lato);
    }

    // ------------------------------------------------------------------------------------------------ pulsanti

    /** Largo quanto il suo testo, che si misura in {@link #Pronto} dopo che i caratteri sono cresciuti. */
    static JButton Pulsante(String testo, String icona, boolean primario, int alto, Runnable azione) {
        JButton b = OpzioniUI.Pulsante(testo, icona, primario, azione);
        b.putClientProperty(ALTO, alto);
        return b;
    }

    /** Un pulsante della testata, senza bordo. */
    static JButton DiTestata(String testo, String icona, String suggerimento, Runnable azione) {
        JButton b = SezioniUI.Bottone(testo, icona, suggerimento);
        b.putClientProperty("JButton.buttonType", "toolBarButton");
        b.addActionListener(e -> azione.run());
        return b;
    }

    /** Cambia il testo di un pulsante già a video tenendolo largo quanto serve. */
    static void Testo(AbstractButton b, String testo) {
        b.setText(testo);
        Misura(b);
        b.revalidate();
    }

    private static void Misura(AbstractButton b) {
        if (!(b.getClientProperty(ALTO) instanceof Integer alto)) return;
        b.setPreferredSize(null);
        b.setMinimumSize(null);
        Dimension d = new Dimension(b.getPreferredSize().width + 12, alto);
        b.setPreferredSize(d);
        b.setMinimumSize(d);
        b.setMaximumSize(d);
    }

    /** Porta un pezzo appena costruito ai caratteri dei dialoghi, misura i pulsanti e adatta le icone al tema. */
    static <T extends JComponent> T Pronto(T radice) {
        MascheraUI.CaratteriDaDialogo(radice);
        MisuraTutti(radice);
        Icone.AdattaIconeAlTema(radice);
        return radice;
    }

    /** Rimisura le voci di un selettore ({@link SchedaUI#Selettore}) dopo che i caratteri sono cresciuti, o il testo resta tagliato. */
    static void MisuraVoci(int alto, javax.swing.JToggleButton... voci) {
        for (javax.swing.JToggleButton b : voci) {
            b.setPreferredSize(null);
            b.setPreferredSize(new Dimension(b.getPreferredSize().width + 4, alto));
        }
    }

    private static void MisuraTutti(Container k) {
        if (k instanceof AbstractButton b) Misura(b);
        for (Component c : k.getComponents()) if (c instanceof Container x) MisuraTutti(x);
    }

    // ------------------------------------------------------------------------------------------------ righe ed elenchi

    /** Chiama {@code lavoro} a ogni carattere scritto o tolto. */
    static void AlCambiare(javax.swing.text.JTextComponent campo, Runnable lavoro) {
        campo.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                lavoro.run();
            }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                lavoro.run();
            }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
            }
        });
    }

    static JPanel AlCentro(JComponent c) {
        JPanel p = new JPanel(new GridBagLayout());
        p.setOpaque(false);
        p.add(c);
        return p;
    }

    static JPanel Fila(int distanza, JComponent... componenti) {
        return SezioniUI.Fila(FlowLayout.LEFT, distanza, componenti);
    }

    private static Color Divisore() {
        return SchedaUI.Misto(MascheraUI.ColoreScheda(), MascheraUI.ColoreBordo(), 0.45);
    }

    /** Una riga di un elenco: quella scelta ha il fondo appena colorato e una barra a sinistra. Con {@code scegli} si sceglie anche da tastiera. */
    static JPanel Riga(JComponent dentro, boolean scelta, boolean ultima, int sopra, Runnable scegli, String nome) {
        JPanel r = new JPanel(new BorderLayout()) {
            private static final long serialVersionUID = 1L;

            @Override
            protected void paintChildren(Graphics g) {
                super.paintChildren(g);
                if (!isFocusOwner()) return;
                g.setColor(SchedaUI.Accento());
                g.drawRect(1, 1, getWidth() - 3, getHeight() - 4);
            }
        };
        r.setBackground(scelta ? SchedaUI.Misto(MascheraUI.ColoreScheda(), SchedaUI.Accento(), 0.84) : MascheraUI.ColoreScheda());
        r.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, scelta ? 3 : 0, ultima ? 0 : 1, 0, scelta ? Interruttore.Blu() : Divisore()),
                BorderFactory.createEmptyBorder(sopra, scelta ? 9 : 12, sopra, 12)));
        r.add(dentro, BorderLayout.CENTER);
        if (scegli != null) {
            r.setFocusable(true);
            r.getAccessibleContext().setAccessibleName(nome);
            MouseAdapter clic = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    scegli.run();
                }
            };
            r.addMouseListener(clic);
            for (int tasto : new int[] {KeyEvent.VK_SPACE, KeyEvent.VK_ENTER}) {
                r.getInputMap().put(KeyStroke.getKeyStroke(tasto, 0), "scegli");
            }
            r.getActionMap().put("scegli", new AbstractAction() {
                private static final long serialVersionUID = 1L;

                @Override
                public void actionPerformed(java.awt.event.ActionEvent e) {
                    scegli.run();
                }
            });
            r.addFocusListener(new java.awt.event.FocusAdapter() {
                @Override
                public void focusGained(java.awt.event.FocusEvent e) {
                    r.scrollRectToVisible(new Rectangle(0, 0, r.getWidth(), r.getHeight()));
                    r.repaint();
                }

                @Override
                public void focusLost(java.awt.event.FocusEvent e) {
                    r.repaint();
                }
            });
        }
        return r;
    }

    /** Un titolo in grassetto e una riga piccola sotto. I testi vengono anche dai file dell'utente: mai interpretati come HTML. */
    static JPanel DueRighe(String titolo, String sotto) {
        JPanel t = SchedaUI.Bordo(0, 0);
        t.add(SchedaUI.Testuale(SchedaUI.Grande(titolo, 0f)), sotto == null || sotto.isEmpty() ? BorderLayout.CENTER : BorderLayout.NORTH);
        if (sotto != null && !sotto.isEmpty()) t.add(SchedaUI.Testuale(MascheraUI.EtichettaPiccola(sotto)), BorderLayout.CENTER);
        return t;
    }

    static JPanel Contorno(JComponent dentro) {
        JPanel x = SchedaUI.Bordo(0, 0);
        x.setBorder(BorderFactory.createLineBorder(MascheraUI.ColoreBordo()));
        x.add(dentro, BorderLayout.CENTER);
        return x;
    }

    /** Righe una sotto l'altra dentro un bordo. */
    static JPanel Elenco(List<? extends JComponent> righe) {
        JPanel b = new JPanel(new SchedaUI.Pila(0));
        b.setBackground(MascheraUI.ColoreScheda());
        for (JComponent r : righe) b.add(r);
        return Contorno(b);
    }

    /** Scorre in verticale e segue la larghezza. */
    static JScrollPane Scorri(JComponent dentro) {
        JPanel c = new SchedaUI.Colonna();
        c.add(dentro, BorderLayout.NORTH);
        JScrollPane s = new JScrollPane(c, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        s.setBorder(null);
        s.setOpaque(false);
        s.getViewport().setOpaque(false);
        s.getVerticalScrollBar().setUnitIncrement(24);
        return s;
    }

    /** Un elenco che scorre con il fondo delle schede, anche sotto l'ultima riga. */
    static JPanel Colonna(JComponent elenco, int larga) {
        JScrollPane s = Scorri(elenco);
        s.getViewport().setOpaque(true);
        s.getViewport().setBackground(MascheraUI.ColoreScheda());
        JPanel p = Contorno(s);
        if (larga > 0) p.setPreferredSize(new Dimension(larga, 100));
        return p;
    }

    static JPanel Pila(int distanza, JComponent... dentro) {
        JPanel p = new JPanel(new SchedaUI.Pila(distanza));
        p.setOpaque(false);
        for (JComponent c : dentro) p.add(c);
        return p;
    }

    static JPanel TitoloGruppo(String titolo, String accanto) {
        JPanel f = Fila(0, SchedaUI.Grande(titolo, 1f));
        if (accanto != null) {
            JLabel a = MascheraUI.EtichettaPiccola(accanto);
            a.setBorder(BorderFactory.createEmptyBorder(3, 10, 0, 0));
            f.add(a);
        }
        f.setBorder(BorderFactory.createEmptyBorder(2, 2, 4, 2));
        return f;
    }

    /** Nomi a sinistra e numeri a destra, sotto i loro titoli: i nomi prendono tutto lo spazio che i numeri lasciano. */
    static JPanel Conteggi(String nomi, String numeri, java.util.Map<String, Long> righe) {
        JPanel p = Pila(5);
        java.util.function.BiConsumer<JLabel, JLabel> riga = (a, b) -> {
            JPanel r = SchedaUI.Bordo(10, 0);
            r.add(a, BorderLayout.CENTER);
            r.add(b, BorderLayout.EAST);
            p.add(r);
        };
        riga.accept(MascheraUI.EtichettaPiccola(nomi), MascheraUI.EtichettaPiccola(numeri));
        righe.forEach((k, n) -> riga.accept(new JLabel(k), new JLabel(Principale_CaricaFile.Numero(n))));
        return p;
    }

    /**
     * Da chiamare prima di rifare un pezzo della finestra: ricorda chi ha il fuoco, e il risultato lo rimette al pezzo nuovo con lo stesso nome. Senza, il fuoco
     * finirebbe sul primo pulsante della testata, e un Invio di troppo farebbe partire quello.
     *
     * @param altrimenti chi lo prende quando quel pezzo non c'è più, può dare {@code null}
     */
    static Runnable RicordaFuoco(Container radice, java.util.function.Supplier<Component> altrimenti) {
        Component f = java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        if (f == null || !javax.swing.SwingUtilities.isDescendingFrom(f, radice)) return () -> { };
        String nome = f.getAccessibleContext() == null ? null : f.getAccessibleContext().getAccessibleName();
        Class<?> tipo = f.getClass();
        return () -> javax.swing.SwingUtilities.invokeLater(() -> {
            if (f.isShowing() && f.isEnabled()) return;
            Component c = Trova(radice, tipo, nome);
            if (c == null) c = altrimenti.get();
            if (c != null) c.requestFocusInWindow();
        });
    }

    private static Component Trova(Container k, Class<?> tipo, String nome) {
        for (Component c : k.getComponents()) {
            if (nome != null && c.getClass() == tipo && c.isShowing() && c.isEnabled() && c.getAccessibleContext() != null && nome.equals(c.getAccessibleContext().getAccessibleName())) return c;
            if (c instanceof Container x) {
                Component t = Trova(x, tipo, nome);
                if (t != null) return t;
            }
        }
        return null;
    }

    /** Il logo e il nome di una piattaforma in testa alla sua scheda. */
    static JPanel Intestazione(String nome, String sotto, JComponent aDestra) {
        JPanel t = SchedaUI.Bordo(12, 0), n = SchedaUI.Bordo(0, 1);
        n.add(SchedaUI.Testuale(SchedaUI.Grande(nome, 4f)), BorderLayout.NORTH);
        n.add(SchedaUI.Testuale(MascheraUI.EtichettaPiccola(sotto)), BorderLayout.CENTER);
        t.add(new JLabel(Logo(nome, 40)), BorderLayout.WEST);
        t.add(n, BorderLayout.CENTER);
        if (aDestra != null) t.add(AlCentro(aDestra), BorderLayout.EAST);
        return t;
    }

    // ------------------------------------------------------------------------------------------------ la finestra

    static JPanel Testata(String titolo, JLabel sotto, JComponent... pulsanti) {
        JPanel t = SchedaUI.Bordo(12, 0), n = SchedaUI.Bordo(0, 2);
        n.add(SchedaUI.Grande(titolo, 6f), BorderLayout.NORTH);
        n.add(sotto, BorderLayout.CENTER);
        t.add(n, BorderLayout.CENTER);
        if (pulsanti.length > 0) t.add(SchedaUI.Fila(6, pulsanti), BorderLayout.EAST);
        return t;
    }

    /** Una nota a sinistra e i pulsanti a destra, l'ultimo è quello che va avanti. */
    static JPanel Piede(JTextArea nota, JComponent... pulsanti) {
        JPanel p = SchedaUI.Bordo(12, 0), n = new JPanel(new GridBagLayout());
        n.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        if (nota != null) n.add(nota, g);
        p.add(n, BorderLayout.CENTER);
        p.add(SchedaUI.Fila(8, pulsanti), BorderLayout.EAST);
        return p;
    }

    static JPanel Finestra(JComponent alto, JComponent centro, JComponent basso) {
        JPanel p = new JPanel(new BorderLayout(0, 12));
        p.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));
        if (alto != null) p.add(alto, BorderLayout.NORTH);
        if (centro != null) p.add(centro, BorderLayout.CENTER);
        if (basso != null) p.add(basso, BorderLayout.SOUTH);
        return p;
    }

    /** La zona dove si trascinano i file, con il bordo tratteggiato: si accende mentre ci si passa sopra. */
    static final class Zona extends JPanel {
        private static final long serialVersionUID = 1L;
        private boolean accesa = false;

        Zona(JComponent dentro) {
            super(new BorderLayout());
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(13, 18, 13, 18));
            add(dentro, BorderLayout.CENTER);
        }

        void Accendi(boolean si) {
            if (accesa == si) return;
            accesa = si;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(SchedaUI.Misto(MascheraUI.ColoreScheda(), Interruttore.Blu(), accesa ? 0.82 : 0.955));
            g.fillRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 14, 14);
            g.setColor(SchedaUI.Misto(MascheraUI.ColoreBordo(), Interruttore.Blu(), accesa ? 0 : 0.35));
            g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f, new float[] {7f, 6f}, 0f));
            g.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 14, 14);
            g.dispose();
        }
    }

    /**
     * Prepara la finestra: icona, misure che stanno nello schermo, Esc per chiuderla.
     *
     * @param alto 0 per l'altezza del contenuto
     */
    static void Prepara(JDialog d, JComponent contenuto, int largo, int alto, Component centro, Runnable chiudi) {
        d.setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE);
        d.setIconImage(new ImageIcon(VarStatiche.getPathRisorse() + "logo.png").getImage());
        d.setContentPane(contenuto);
        d.getRootPane().registerKeyboardAction(e -> {
            //con un menu aperto Esc chiude quello, non la finestra
            var menu = javax.swing.MenuSelectionManager.defaultManager();
            if (menu.getSelectedPath().length > 0) menu.clearSelectedPath();
            else chiudi.run();
        }, KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        d.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                chiudi.run();
            }
        });
        d.pack();
        Rectangle schermo = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        float piuGrande = Math.max(1f, UIManager.getFont("Label.font").getSize2D() / MascheraUI.CORPO_DIALOGO);
        int w = Math.min(Math.round(largo * piuGrande), schermo.width - 20);
        if (alto == 0) {
            //l'altezza di un testo che va a capo dipende dalla larghezza: si dispone due volte
            for (int i = 0; i < 2; i++) {
                d.setSize(w, Math.max(200, d.getPreferredSize().height));
                d.validate();
                Invalida(contenuto);
            }
        }
        int h = Math.min(alto == 0 ? d.getPreferredSize().height : Math.round(alto * piuGrande), schermo.height - 20);
        d.setSize(w, h);
        d.setMinimumSize(new Dimension(Math.min(w, 760), Math.min(h, 420)));
        Window f = centro instanceof Window x ? x : centro == null ? null : javax.swing.SwingUtilities.getWindowAncestor(centro);
        d.setLocationRelativeTo(f != null && f.isShowing() ? f : null);
        //Su X11 la prima finestra con la cornice crede di stare in (0,0) anche se è altrove, e i suoi menu si aprirebbero lontano: ripetere la posizione la corregge
        java.awt.Point voluta = d.getLocation();
        d.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowOpened(java.awt.event.WindowEvent e) {
                javax.swing.Timer t = new javax.swing.Timer(150, x -> {
                    if (d.isShowing() && d.getX() == 0 && d.getY() == 0 && (voluta.x != 0 || voluta.y != 0)) d.setLocation(voluta);
                });
                t.setRepeats(false);
                t.start();
            }
        });
    }

    /**
     * Prepara una finestra alta quanto il contenuto, che può cambiare altezza da aperta ({@link #Riadatta}). La misura vera si sa solo a video, quindi si
     * rifà una volta all'apertura.
     */
    static void PreparaSuMisura(JDialog d, JComponent contenuto, int largo, Component centro) {
        Prepara(d, contenuto, largo, 0, centro, d::dispose);
        d.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowOpened(java.awt.event.WindowEvent e) {
                Riadatta(d);
                //lo spessore dei bordi il gestore delle finestre lo dice anche dopo l'apertura: se è cambiato, l'altezza si rifà
                for (int dopo : new int[] {250, 700}) {
                    javax.swing.Timer t = new javax.swing.Timer(dopo, x -> Riadatta(d));
                    t.setRepeats(false);
                    t.start();
                }
            }
        });
    }

    /** Pezzi uno sotto l'altro. Quelli che non si vedono non lasciano un vuoto, come farebbero con {@link MascheraUI#Colonna}. */
    static JPanel InColonna(int distanza, JComponent... pezzi) {
        JPanel p = new JPanel(new SchedaUI.Pila(distanza));
        p.setOpaque(false);
        for (JComponent c : pezzi) p.add(c);
        return p;
    }

    /** Rifà l'altezza di una finestra preparata con l'altezza del contenuto, quando il contenuto è cambiato. La larghezza resta. */
    static void Riadatta(JDialog d) {
        if (!d.isShowing()) return;
        RicordaPosizione(d);
        boolean cambiata = false;
        for (int i = 0; i < 2; i++) {
            Invalida(d.getContentPane());
            d.validate();
            int h = Math.min(d.getPreferredSize().height, GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds().height - 20);
            if (h == d.getHeight()) continue;
            d.setSize(d.getWidth(), h);
            cambiata = true;
        }
        d.validate();
        d.repaint();
        if (cambiata) RimettiPosizione(d);
    }

    /**
     * Da chiamare prima di cambiare la misura di una finestra aperta, con {@link #RimettiPosizione} dopo. Su X11 dopo un cambio di altezza Java crede che la finestra sia in (0,0), e le tendine si
     * aprirebbero lontano: ripetere la posizione vera la corregge. Con due cambi di fila la seconda lettura è già quella sbagliata, e vale l'ultima buona.
     */
    static void RicordaPosizione(JDialog d) {
        java.awt.Point qui = d.getLocation();
        if (qui.x == 0 && qui.y == 0 && d.getRootPane().getClientProperty(POSIZIONE) instanceof java.awt.Point buona) qui = buona;
        d.getRootPane().putClientProperty(POSIZIONE, qui);
    }

    static void RimettiPosizione(JDialog d) {
        JComponent r = d.getRootPane();
        javax.swing.Timer t = (javax.swing.Timer) r.getClientProperty(RIMETTI);
        if (t == null) {
            t = new javax.swing.Timer(120, e -> {
                if (!d.isShowing() || !(r.getClientProperty(POSIZIONE) instanceof java.awt.Point p)) return;
                //non è mai stata letta una posizione vera: spostarla lì farebbe saltare la finestra nell'angolo
                if (p.x == 0 && p.y == 0) return;
                //una finestra cresciuta non esce dallo schermo in basso
                Rectangle schermo = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
                java.awt.Point dove = new java.awt.Point(p.x, Math.max(schermo.y, Math.min(p.y, schermo.y + schermo.height - d.getHeight())));
                r.putClientProperty(POSIZIONE, dove);
                d.setLocation(dove);
            });
            t.setRepeats(false);
            r.putClientProperty(RIMETTI, t);
        }
        t.restart();
    }

    private static void Invalida(Container k) {
        k.invalidate();
        for (Component c : k.getComponents()) if (c instanceof Container x) Invalida(x);
    }
}
