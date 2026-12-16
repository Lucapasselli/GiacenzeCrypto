package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GraphicsEnvironment;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.event.ItemEvent;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JToggleButton;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.UIManager;

/**
 * La disposizione a codice di {@link GUI_ClassificazioneMovimento}: il movimento, le tessere dei tipi, la scheda informativa della
 * scelta, i candidati da abbinare e le note. I componenti sono quelli creati da {@code initComponents()}, con i loro gestori: qui
 * si cambia solo dove stanno.
 *
 * <p>La combo del tipo ({@code ComboBox_TipoMovimento}) resta la fonte di verità e non si vede più. Una tessera per voce della
 * combo (stesso testo, stesso ordine, «Non classificato» in fondo): un clic sulla tessera sceglie la voce della combo, e il suo
 * gestore ({@code TransferSI}/{@code TransferNO}, tabella dei candidati) lavora come prima. Il modello della combo cambia con la
 * categoria (deposito, prelievo, euro, selezione multipla), per questo le tessere si fanno dal modello, dopo che il costruttore
 * della finestra l'ha messo.
 *
 * <p>Su uno schermo basso la scheda informativa parte chiusa e tutto il centro scorre: i pulsanti restano sempre in vista.
 */
final class ClassificazioneMaschera {

    /** I componenti di {@code initComponents()} che la maschera dispone. */
    record Componenti(JTable movimenti, JScrollPane scorriMovimenti, JComboBox<String> tipo, JTable candidati,
            JScrollPane scorriCandidati, JLabel etichettaNote, JScrollPane scorriNote, JTextArea note,
            JLabel etichettaPercentuale, JComboBox<String> percentuale, JLabel etichettaGiorni, JComboBox<String> giorni,
            JButton ok, JButton annulla) {
    }

    /** Colonne della griglia delle tessere: 11 voci (il massimo) stanno su 2 righe. */
    static final int COLONNE_TESSERE = 6;
    static final int ALTEZZA_TESSERA = 46;
    static final int LARGHEZZA_FINESTRA = 1240;
    /** Sotto questa altezza utile dello schermo la scheda informativa parte chiusa. */
    static final int SCHERMO_BASSO = 900;

    private final JDialog finestra;
    private final Componenti c;
    private final String categoria;
    private final int quanti;
    private final int larghezza;

    private final Map<String, JToggleButton> tessere = new LinkedHashMap<>();
    private final ButtonGroup gruppo = new ButtonGroup();
    private JPanel schedaCandidati;
    private JPanel corpoInfo;
    private JButton bottoneInfo;
    private boolean infoChiusa;
    private JLabel titoloInfo;
    private JTextArea testoCosa;
    private JTextArea testoEffetto;
    private JTextArea testoScelta;
    private JPanel campoScelta;
    private boolean sincronizzando;

    private ClassificazioneMaschera(JDialog finestra, Componenti c, String categoria, int quanti) {
        this.finestra = finestra;
        this.c = c;
        this.categoria = categoria == null ? "" : categoria;
        this.quanti = quanti;
        Rectangle utile = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        this.larghezza = Math.min(LARGHEZZA_FINESTRA, (int) (utile.width * 0.96));
        this.infoChiusa = utile.height < SCHERMO_BASSO;
    }

    /**
     * Rifà il contenuto della finestra. Da chiamare a fine costruttore, dopo che la combo ha il suo modello e la sua selezione.
     * @param categoria categoria del movimento ({@code DC}, {@code PC}, {@code DF}, {@code PF}), vuota con una selezione mista
     * @param quanti quanti movimenti sono selezionati
     */
    static ClassificazioneMaschera Costruisci(JDialog finestra, Componenti componenti, String categoria, int quanti) {
        ClassificazioneMaschera m = new ClassificazioneMaschera(finestra, componenti, categoria, quanti);
        m.Costruisci();
        return m;
    }

    // ------------------------------------------------------------------------------------------------------------ costruzione

    /** Il centro scorre in verticale e ha sempre la larghezza della finestra: niente barra orizzontale. */
    private static final class Centro extends JPanel implements Scrollable {
        /** Le schede, una sotto l'altra: stanno in alto e non si allargano in altezza se la finestra è più alta. */
        final JPanel pila = new JPanel();

        Centro() {
            super(new BorderLayout());
            pila.setLayout(new BoxLayout(pila, BoxLayout.Y_AXIS));
            pila.setOpaque(false);
            add(pila, BorderLayout.NORTH);
            setBorder(BorderFactory.createEmptyBorder(14, 18, 10, 18));
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 24;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
            return Math.max(40, visibleRect.height - 40);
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

    /** Un pannello che non scende sotto un'altezza: la scheda informativa tiene quella del testo più lungo e non salta. */
    private static final class AltezzaMinima extends JPanel {
        private int minima;

        AltezzaMinima(java.awt.LayoutManager l) {
            super(l);
            setOpaque(false);
        }

        void Imposta(int altezza) {
            minima = altezza;
        }

        @Override
        public Dimension getPreferredSize() {
            Dimension d = super.getPreferredSize();
            return new Dimension(d.width, Math.max(d.height, minima));
        }
    }

    private void Costruisci() {
        Centro centro = new Centro();

        // 1 - il movimento
        c.scorriMovimenti().setBorder(BorderFactory.createLineBorder(MascheraUI.ColoreBordo()));
        int righe = Math.max(1, Math.min(5, c.movimenti().getRowCount()));
        c.scorriMovimenti().setPreferredSize(new Dimension(10, c.movimenti().getTableHeader().getPreferredSize().height
                + righe * c.movimenti().getRowHeight() + 4));
        centro.pila.add(Alto(MascheraUI.Scheda(quanti > 1 ? "Movimenti selezionati" : "Movimento", c.scorriMovimenti(), null)));
        centro.pila.add(Box.createVerticalStrut(10));

        // 2 - le tessere
        centro.pila.add(Alto(MascheraUI.Scheda(ClassificazioneVoci.TitoloTessere(categoria, quanti), CostruisciTessere(), null)));
        centro.pila.add(Box.createVerticalStrut(10));

        // 3 - la scheda informativa
        centro.pila.add(Alto(CostruisciInformazioni()));
        centro.pila.add(Box.createVerticalStrut(10));

        // 4 - i candidati da abbinare, con i due filtri nell'intestazione
        c.scorriCandidati().setBorder(BorderFactory.createLineBorder(MascheraUI.ColoreBordo()));
        c.scorriCandidati().setPreferredSize(new Dimension(10, 180));
        schedaCandidati = MascheraUI.Scheda("Movimento da abbinare", c.scorriCandidati(), CostruisciFiltri());
        centro.pila.add(Alto(schedaCandidati));
        centro.pila.add(Box.createVerticalStrut(10));

        // 5 - le note
        c.scorriNote().setPreferredSize(new Dimension(10, 54));
        c.etichettaNote().setText("Note");
        PiccolaEtichetta(c.etichettaNote());
        JPanel note = new JPanel(new BorderLayout(0, 3));
        note.setOpaque(false);
        note.add(c.etichettaNote(), BorderLayout.NORTH);
        note.add(c.scorriNote(), BorderLayout.CENTER);
        centro.pila.add(Alto(note));

        JScrollPane scorri = new JScrollPane(centro);
        scorri.setBorder(null);
        scorri.getVerticalScrollBar().setUnitIncrement(24);

        // i pulsanti restano sempre in vista, fuori dallo scorrimento
        JPanel pulsanti = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        pulsanti.setBorder(BorderFactory.createEmptyBorder(8, 18, 12, 18));
        pulsanti.add(c.annulla());
        pulsanti.add(c.ok());
        c.ok().putClientProperty("JButton.buttonType", "default");

        finestra.getContentPane().removeAll();
        finestra.getContentPane().setLayout(new BorderLayout());
        finestra.getContentPane().add(scorri, BorderLayout.CENTER);
        finestra.getContentPane().add(pulsanti, BorderLayout.SOUTH);

        // la combo non si vede più ma comanda: le tessere la seguono e la guidano
        c.tipo().addItemListener(e -> {
            if (e.getStateChange() == ItemEvent.SELECTED) Sincronizza();
        });
        ReservaAltezzaInformazioni();
        Sincronizza();
        MostraAbbinamento(c.candidati().isEnabled());

        Icone.AdattaIconeAlTema(finestra.getContentPane());
        finestra.setMinimumSize(new Dimension(720, 420));
        Adatta();
    }

    private static JComponent Alto(JComponent x) {
        x.setAlignmentX(JComponent.LEFT_ALIGNMENT);
        x.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
        return x;
    }

    private static void PiccolaEtichetta(JLabel l) {
        JLabel modello = MascheraUI.EtichettaPiccola("");
        l.setFont(modello.getFont());
        l.setForeground(MascheraUI.ColoreSecondario());
    }

    private JPanel CostruisciTessere() {
        List<String> voci = new ArrayList<>();
        String nessuna = null;
        for (int i = 0; i < c.tipo().getItemCount(); i++) {
            String v = c.tipo().getItemAt(i);
            if (ClassificazioneVoci.IsNessuna(v)) nessuna = v;
            else voci.add(v);
        }
        if (nessuna != null) voci.add(nessuna);

        int colonne = COLONNE_TESSERE;
        int celle = ((voci.size() + colonne - 1) / colonne) * colonne;
        JPanel griglia = new JPanel(new GridLayout(0, colonne, 8, 8));
        griglia.setOpaque(false);
        for (String cb : voci) {
            JToggleButton t = Tessera(cb);
            tessere.put(cb, t);
            gruppo.add(t);
            griglia.add(t);
        }
        for (int i = voci.size(); i < celle; i++) {
            JPanel vuoto = new JPanel();
            vuoto.setOpaque(false);
            griglia.add(vuoto);
        }
        return griglia;
    }

    /** Una tessera: il pulsante a scelta del tema, con sopra un velo e un contorno dell'accento quando è quella scelta. */
    private static final class TesseraBottone extends JToggleButton {
        TesseraBottone(String testo) {
            super(testo);
        }

        @Override
        protected void paintComponent(java.awt.Graphics g) {
            super.paintComponent(g);
            Color accento = UIManager.getColor("Component.focusColor");
            if (!isSelected() || accento == null) return;
            java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
            try {
                g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                int arco = getHeight();
                g2.setComposite(java.awt.AlphaComposite.SrcOver.derive(0.20f));
                g2.setColor(accento);
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arco, arco);
                g2.setComposite(java.awt.AlphaComposite.SrcOver);
                g2.setStroke(new java.awt.BasicStroke(2f));
                g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, arco, arco);
            } finally {
                g2.dispose();
            }
        }
    }

    private JToggleButton Tessera(String cb) {
        ClassificazioneVoci.Voce v = ClassificazioneVoci.Di(cb, categoria);
        String titolo = v != null ? v.titolo() : cb;
        String sotto = v != null ? v.sottotitolo() : "";
        JToggleButton t = new TesseraBottone("<html><b>" + Html(titolo) + "</b><br><span style='font-size:90%'>" + Html(sotto) + "</span></html>");
        if (v != null) Icone.Imposta(t, v.icona());
        t.setHorizontalAlignment(SwingConstants.LEFT);
        t.setIconTextGap(8);
        t.setMargin(new Insets(2, 8, 2, 6));
        t.setPreferredSize(new Dimension(180, ALTEZZA_TESSERA));
        t.putClientProperty("JButton.buttonType", "roundRect");
        t.setToolTipText(titolo + (sotto.isEmpty() ? "" : ": " + sotto));
        t.addActionListener(e -> {
            if (!sincronizzando && !cb.equals(c.tipo().getSelectedItem())) c.tipo().setSelectedItem(cb);
        });
        return t;
    }

    private static String Html(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static Color Mescola(Color a, Color b, double t) {
        return new Color((int) (a.getRed() * (1 - t) + b.getRed() * t), (int) (a.getGreen() * (1 - t) + b.getGreen() * t),
                (int) (a.getBlue() * (1 - t) + b.getBlue() * t));
    }

    private JPanel CostruisciInformazioni() {
        titoloInfo = new JLabel(" ");
        titoloInfo.setFont(titoloInfo.getFont().deriveFont(java.awt.Font.BOLD, titoloInfo.getFont().getSize2D() + 1f));
        testoCosa = GUI_Dashboard.TestoACapo("");
        testoEffetto = GUI_Dashboard.TestoACapo("");
        testoScelta = GUI_Dashboard.TestoACapo("");
        campoScelta = MascheraUI.Campo("Cosa serve per confermare", testoScelta);
        AltezzaMinima corpo = new AltezzaMinima(new BorderLayout());
        corpo.add(MascheraUI.Colonna(8, titoloInfo, MascheraUI.Campo("Che cosa fa", testoCosa),
                MascheraUI.Campo("Effetto sul calcolo", testoEffetto), campoScelta), BorderLayout.NORTH);
        corpoInfo = corpo;

        bottoneInfo = new JButton();
        bottoneInfo.putClientProperty("JButton.buttonType", "toolBarButton");
        bottoneInfo.setFocusable(false);
        bottoneInfo.addActionListener(e -> {
            infoChiusa = !infoChiusa;
            AggiornaBottoneInfo();
            corpoInfo.setVisible(!infoChiusa);
            Adatta();
        });
        corpoInfo.setVisible(!infoChiusa);
        AggiornaBottoneInfo();

        JPanel scheda = MascheraUI.Scheda("Informazioni sulla scelta", corpoInfo, bottoneInfo);
        //BorderLayout somma la distanza sotto l'intestazione anche a corpo nascosto: la si porta nel corpo, così chiusa non resta una striscia vuota
        ((BorderLayout) scheda.getLayout()).setVgap(0);
        corpoInfo.setBorder(javax.swing.BorderFactory.createEmptyBorder(8, 0, 0, 0));
        Color accento = UIManager.getColor("Component.focusColor");
        if (accento != null) scheda.setBackground(Mescola(MascheraUI.ColoreScheda(), accento, 0.07));
        return scheda;
    }

    private void AggiornaBottoneInfo() {
        bottoneInfo.setText(infoChiusa ? "Mostra" : "Nascondi");
        Icone.Imposta(bottoneInfo, infoChiusa ? "FrecciaGiu" : "FrecciaSu");
    }

    /**
     * Misura il testo più lungo fra le voci presenti e tiene quell'altezza per la scheda: cambiando tessera la finestra non
     * salta. La larghezza del testo è quella iniziale della finestra, meno i bordi e la barra di scorrimento.
     */
    private void ReservaAltezzaInformazioni() {
        int w = larghezza - 36 - 26 - 24;
        int massima = 0;
        for (String cb : tessere.keySet()) {
            ClassificazioneVoci.Voce v = ClassificazioneVoci.Di(cb, categoria);
            if (v == null) continue;
            ImpostaTesti(v);
            for (JTextArea t : new JTextArea[] {testoCosa, testoEffetto, testoScelta}) t.setSize(w, 10);
            int h = titoloInfo.getPreferredSize().height + 8
                    + (testoCosa.getPreferredSize().height + 18) + 8
                    + (testoEffetto.getPreferredSize().height + 18) + 8
                    + (v.scelta().isEmpty() ? 0 : testoScelta.getPreferredSize().height + 18 + 8);
            massima = Math.max(massima, h);
        }
        ((AltezzaMinima) corpoInfo).Imposta(massima + 8);
    }

    private void ImpostaTesti(ClassificazioneVoci.Voce v) {
        titoloInfo.setText(v.titolo());
        testoCosa.setText(v.cosa() + (quanti > 1 ? "\nVale per tutti i " + quanti + " movimenti selezionati." : ""));
        testoEffetto.setText(v.effetto());
        testoScelta.setText(v.scelta());
        campoScelta.setVisible(!v.scelta().isEmpty());
    }

    private JPanel CostruisciFiltri() {
        for (JLabel l : new JLabel[] {c.etichettaPercentuale(), c.etichettaGiorni()}) PiccolaEtichetta(l);
        c.etichettaPercentuale().setText("Differenza massima di quantità (%)");
        c.etichettaGiorni().setText("Finestra di ricerca (giorni)");
        JPanel p = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        p.setOpaque(false);
        p.add(c.etichettaPercentuale());
        p.add(c.percentuale());
        p.add(c.etichettaGiorni());
        p.add(c.giorni());
        return p;
    }

    // ------------------------------------------------------------------------------------------------------------ comportamento

    /** Mette le tessere, la scheda informativa e i filtri d'accordo con la voce scelta nella combo. */
    private void Sincronizza() {
        String scelta = c.tipo().getSelectedItem() == null ? "" : c.tipo().getSelectedItem().toString();
        sincronizzando = true;
        try {
            JToggleButton t = tessere.get(scelta);
            if (t != null) t.setSelected(true);
            else gruppo.clearSelection();
        } finally {
            sincronizzando = false;
        }
        ClassificazioneVoci.Voce v = ClassificazioneVoci.Di(scelta, categoria);
        if (v != null) ImpostaTesti(v);
        // ogni filtro compare solo dove conta: la differenza di quantità per i trasferimenti, i giorni per gli scambi
        // differiti e per l'annullo di una spesa
        boolean trasferimento = scelta.contains("TRASFERIMENTO TRA WALLET");
        boolean giorni = scelta.contains("SCAMBIO CRYPTO DIFFERITO") || scelta.equals(GUI_ClassificazioneMovimento.CB_DC_ANNULLOSPESA);
        c.etichettaPercentuale().setVisible(trasferimento);
        c.percentuale().setVisible(trasferimento);
        c.etichettaGiorni().setVisible(giorni);
        c.giorni().setVisible(giorni);
        finestra.revalidate();
        finestra.repaint();
    }

    /**
     * Mostra o nasconde la scheda dei candidati: serve solo alle voci che abbinano un altro movimento. Chiamata da
     * {@code TransferSI}/{@code TransferNO}, che continuano ad accendere e spegnere la tabella.
     */
    void MostraAbbinamento(boolean si) {
        if (schedaCandidati == null || schedaCandidati.isVisible() == si) return;
        schedaCandidati.setVisible(si);
        Adatta();
    }

    /** Dimensiona la finestra sul contenuto, al massimo il 92% dello schermo: oltre, il centro scorre. */
    private void Adatta() {
        Rectangle utile = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        Dimension corrente = finestra.isDisplayable() && finestra.isVisible() ? finestra.getSize() : null;
        finestra.pack();
        int h = Math.min(finestra.getHeight(), (int) (utile.height * 0.92));
        int w = corrente != null ? corrente.width : larghezza;
        finestra.setSize(w, h);
        finestra.revalidate();
    }
}
