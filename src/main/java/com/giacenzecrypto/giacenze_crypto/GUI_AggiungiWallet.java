package com.giacenzecrypto.giacenze_crypto;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.icons.FlatSearchIcon;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * Il dialogo <i>Aggiungi wallet</i> di {@link GUI_GestioneWallets}: prima la rete, scelta da una griglia di loghi con
 * ricerca, poi il campo adatto a quella rete, controllato mentre si scrive ({@link GestioneWallets#Verifica}).
 * <p>Non scrive nulla: restituisce cosa aggiungere e l'inserimento resta in {@code GUI_GestioneWallets.InserisciWallet},
 * che rifà i controlli. Le reti vengono da {@link Reti#EtichetteComboWallet()} (cioè da {@code Reti.json}), più le due
 * voci che servono a chi non sa su che rete sta il suo conto: <i>ether.fi Cash (OP)</i> dopo Optimism e
 * <i>MiniPay (CELO)</i> dopo Celo.
 */
final class GUI_AggiungiWallet extends JDialog {

    private static final long serialVersionUID = 1L;

    /**
     * Cosa aggiungere.
     *
     * @param wallet indirizzo, chiave estesa o nome (wallet BTC multi-indirizzo)
     * @param etichetta la voce scelta ({@code "Arbitrum (ARB)"}, {@code "ether.fi Cash (OP)"})
     * @param codiceRete il codice della rete ({@code "ARB"}, {@code "OP"})
     * @param scaricaSubito scaricare i movimenti del wallet appena aggiunto
     */
    record Risultato(String wallet, String etichetta, String codiceRete, boolean scaricaSubito) {

        boolean etherFi() {
            return Trans_EtherFi.ETICHETTA_WALLET.equals(etichetta);
        }
    }

    private final Map<String, String> walletPresenti;
    private final Map<String, String> indirizziBtc;

    private final JTextField cerca = new JTextField();
    private final JPanel griglia = new JPanel(new GridLayout(0, 4, 6, 6));
    private final ButtonGroup gruppoReti = new ButtonGroup();
    private final List<JToggleButton> pulsantiRete = new ArrayList<>();
    private final JLabel titoloPasso2 = new JLabel();
    private final JPanel segmenti = new JPanel(new GridLayout(1, 3, 2, 0));
    private static final String CARTA_SEGMENTI = "segmenti";
    private static final String CARTA_VUOTA = "vuota";
    private final JPanel schedeSegmenti = new JPanel(new CardLayout());
    private final JToggleButton segIndirizzo = new JToggleButton("Un indirizzo");
    private final JToggleButton segChiave = new JToggleButton("Una chiave estesa (xpub, zpub)");
    private final JToggleButton segNome = new JToggleButton("Un wallet con più indirizzi");
    private final JLabel etichettaCampo = new JLabel();
    private final JTextField campo = new JTextField();
    private final JLabel esito = new JLabel(" ");
    private final JTextArea aiuto = GUI_Dashboard.TestoACapo("");
    private final JCheckBox scarica = new JCheckBox("Scarica subito i movimenti del nuovo wallet", true);
    private final JButton aggiungi = new JButton("Aggiungi");

    private String etichettaScelta;
    private GestioneWallets.TipoBtc tipoScelto = GestioneWallets.TipoBtc.INDIRIZZO;
    /** Il segmento lo sta cambiando il controllo del testo, non l'utente: niente ricontrollo a cascata. */
    private boolean sincronizzando;
    private Risultato risultato;

    private GUI_AggiungiWallet(Window owner, Map<String, String> walletPresenti, Map<String, String> indirizziBtc) {
        super(owner, "Aggiungi wallet", ModalityType.APPLICATION_MODAL);
        this.walletPresenti = walletPresenti;
        this.indirizziBtc = indirizziBtc;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        Costruisci();
        Icone.AdattaIconeAlTema(getContentPane());
        //La finestra prende l'altezza del contenuto (tutte le reti più il passo 2), senza spazio vuoto in fondo
        pack();
        setSize(Math.max(680, getWidth()), getHeight());
        setMinimumSize(new Dimension(560, 480));
        setLocationRelativeTo(owner);
    }

    /**
     * Apre il dialogo e aspetta la scelta.
     *
     * @return cosa aggiungere, {@code null} se l'utente ha annullato
     */
    static Risultato Mostra(Window owner, Map<String, String> walletPresenti, Map<String, String> indirizziBtc) {
        GUI_AggiungiWallet d = new GUI_AggiungiWallet(owner, walletPresenti, indirizziBtc);
        d.setVisible(true);
        return d.risultato;
    }

    /**
     * Le voci della griglia: le reti di {@link Reti#EtichetteComboWallet()} senza la voce vuota, con ether.fi Cash dopo
     * Optimism e MiniPay dopo Celo (in fondo se la rete non c'è).
     */
    static List<String> VociReti() {
        List<String> voci = new ArrayList<>();
        for (String e : Reti.EtichetteComboWallet()) {
            if (!e.equals(Reti.VOCE_VUOTA_WALLET)) voci.add(e);
        }
        InserisciDopo(voci, Trans_EtherFi.RETE, Trans_EtherFi.ETICHETTA_WALLET);
        InserisciDopo(voci, Trans_MiniPay.RETE, Trans_MiniPay.ETICHETTA_WALLET);
        return voci;
    }

    private static void InserisciDopo(List<String> voci, String codice, String voce) {
        Reti.Rete r = Reti.Get(codice);
        int i = r == null ? -1 : voci.indexOf(r.etichetta());
        voci.add(i < 0 ? voci.size() : i + 1, voce);
    }

    private void Costruisci() {
        //Due parti: la griglia delle reti prende tutto lo spazio che avanza (e cresce con la finestra), il passo 2 sotto
        //ha un'altezza fissa, la stessa per ogni rete, così la griglia non salta quando si sceglie Bitcoin o compare un aiuto
        JPanel corpo = new JPanel(new BorderLayout(0, 14));
        corpo.setBorder(BorderFactory.createEmptyBorder(14, 16, 10, 16));

        JPanel testaPasso1 = new JPanel();
        testaPasso1.setLayout(new BoxLayout(testaPasso1, BoxLayout.Y_AXIS));
        testaPasso1.add(Riga(Passo("1. Rete")));
        testaPasso1.add(Box.createVerticalStrut(6));
        cerca.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Cerca una rete");
        cerca.putClientProperty(FlatClientProperties.TEXT_FIELD_LEADING_ICON, new FlatSearchIcon());
        cerca.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, true);
        cerca.getDocument().addDocumentListener(AlCambio(this::FiltraReti));
        testaPasso1.add(Riga(cerca));
        testaPasso1.add(Box.createVerticalStrut(6));

        for (String voce : VociReti()) {
            JToggleButton b = PulsanteRete(voce);
            gruppoReti.add(b);
            pulsantiRete.add(b);
            griglia.add(b);
        }
        JPanel contenitoreGriglia = new LargoQuantoLaVista();
        contenitoreGriglia.add(griglia, BorderLayout.NORTH);
        JScrollPane scorrimento = new JScrollPane(contenitoreGriglia,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scorrimento.setBorder(BorderFactory.createEmptyBorder());
        scorrimento.getVerticalScrollBar().setUnitIncrement(16);
        //Alta quanto serve per mostrare tutte le reti, fino a dieci righe: oltre si scorre
        int altezzaRiga = griglia.getComponentCount() == 0 ? 34 : griglia.getComponent(0).getPreferredSize().height + 6;
        scorrimento.setPreferredSize(new Dimension(600, Math.min(griglia.getPreferredSize().height + 2, altezzaRiga * 10)));
        scorrimento.setMinimumSize(new Dimension(200, 90));

        JPanel passo1 = new JPanel(new BorderLayout());
        passo1.add(testaPasso1, BorderLayout.NORTH);
        passo1.add(scorrimento, BorderLayout.CENTER);
        corpo.add(passo1, BorderLayout.CENTER);

        JPanel passo2 = new JPanel();
        passo2.setLayout(new BoxLayout(passo2, BoxLayout.Y_AXIS));
        titoloPasso2.setFont(titoloPasso2.getFont().deriveFont(Font.BOLD));
        titoloPasso2.setForeground(UIManager.getColor("Component.accentColor") != null
                ? UIManager.getColor("Component.accentColor") : titoloPasso2.getForeground());
        passo2.add(Riga(titoloPasso2));
        passo2.add(Box.createVerticalStrut(6));

        ButtonGroup gruppoSeg = new ButtonGroup();
        for (JToggleButton s : List.of(segIndirizzo, segChiave, segNome)) {
            gruppoSeg.add(s);
            segmenti.add(s);
            s.addActionListener(e -> {
                if (sincronizzando) return;
                tipoScelto = s == segNome ? GestioneWallets.TipoBtc.NOME
                        : s == segChiave ? GestioneWallets.TipoBtc.CHIAVE_ESTESA : GestioneWallets.TipoBtc.INDIRIZZO;
                AggiornaCampo();
                campo.requestFocusInWindow();
            });
        }
        segIndirizzo.setSelected(true);
        //Fuori da Bitcoin al posto dei segmenti c'è uno spazio vuoto alto uguale (CardLayout misura la carta più grande)
        schedeSegmenti.add(segmenti, CARTA_SEGMENTI);
        schedeSegmenti.add(new JPanel(), CARTA_VUOTA);
        passo2.add(Riga(schedeSegmenti));
        passo2.add(Box.createVerticalStrut(10));

        etichettaCampo.setFont(etichettaCampo.getFont().deriveFont(Font.BOLD));
        etichettaCampo.setLabelFor(campo);
        passo2.add(Riga(etichettaCampo));
        passo2.add(Box.createVerticalStrut(4));
        campo.setFont(new Font("Noto Sans", Font.PLAIN, 14));
        campo.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, true);
        campo.getDocument().addDocumentListener(AlCambio(this::Controlla));
        passo2.add(Riga(campo));
        passo2.add(Box.createVerticalStrut(6));
        passo2.add(Riga(esito));
        passo2.add(Box.createVerticalStrut(4));
        aiuto.setForeground(UIManager.getColor("Label.disabledForeground") != null
                ? UIManager.getColor("Label.disabledForeground").darker() : aiuto.getForeground());
        //Sempre due righe, anche vuote: i testi d'aiuto ne occupano al più due
        aiuto.setRows(2);
        aiuto.setAlignmentX(Component.LEFT_ALIGNMENT);
        passo2.add(aiuto);
        corpo.add(passo2, BorderLayout.SOUTH);

        JPanel basso = new JPanel(new BorderLayout());
        basso.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UIManager.getColor("Separator.foreground")),
                BorderFactory.createEmptyBorder(10, 16, 12, 16)));
        basso.add(scarica, BorderLayout.WEST);
        JPanel pulsanti = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        JButton annulla = new JButton("Annulla");
        Icone.Imposta(annulla, "Annulla");
        annulla.addActionListener(e -> dispose());
        Icone.Imposta(aggiungi, "Nuovo");
        aggiungi.addActionListener(e -> Conferma());
        pulsanti.add(annulla);
        pulsanti.add(aggiungi);
        basso.add(pulsanti, BorderLayout.EAST);

        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(corpo, BorderLayout.CENTER);
        getContentPane().add(basso, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(aggiungi);
        getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        AggiornaCampo();
    }

    /** La griglia prende la larghezza della vista: le quattro colonne si stringono invece di uscire a destra. */
    private static final class LargoQuantoLaVista extends JPanel implements Scrollable {

        private static final long serialVersionUID = 1L;

        LargoQuantoLaVista() {
            super(new BorderLayout());
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle vista, int orientamento, int verso) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle vista, int orientamento, int verso) {
            return Math.max(16, vista.height - 16);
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

    private static JLabel Passo(String testo) {
        JLabel l = new JLabel(testo);
        l.setFont(l.getFont().deriveFont(Font.BOLD));
        Color accento = UIManager.getColor("Component.accentColor");
        if (accento != null) l.setForeground(accento);
        return l;
    }

    /** Un componente a tutta larghezza nella colonna, che non si allunga in altezza. */
    private static JComponent Riga(JComponent c) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        c.setMaximumSize(new Dimension(Integer.MAX_VALUE, c.getPreferredSize().height));
        return c;
    }

    private JToggleButton PulsanteRete(String voce) {
        Reti.Rete r = Reti.Get(GestioneWallets.CodiceRete(voce));
        //Le reti mostrano il nome, le due voci speciali il nome con la rete tra parentesi: è lì che si capisce dove stanno
        boolean speciale = voce.equals(Trans_EtherFi.ETICHETTA_WALLET) || voce.equals(Trans_MiniPay.ETICHETTA_WALLET);
        String testo = speciale || r == null ? voce : r.nome();
        int lato = Math.round(getFontMetrics(UIManager.getFont("Button.font")).getHeight() * 1.3f);
        JToggleButton b = new JToggleButton(testo, LoghiImport.Dammi(LoghiImport.Slug(voce), voce, lato));
        b.setHorizontalAlignment(SwingConstants.LEFT);
        b.setIconTextGap(8);
        b.setToolTipText(voce);
        b.putClientProperty("voce", voce);
        b.addActionListener(e -> {
            etichettaScelta = voce;
            AggiornaCampo();
            campo.requestFocusInWindow();
        });
        return b;
    }

    private void FiltraReti() {
        String t = cerca.getText().trim().toLowerCase(Locale.ROOT);
        griglia.removeAll();
        for (JToggleButton b : pulsantiRete) {
            String voce = (String) b.getClientProperty("voce");
            //Anche il nome della rete sotto la voce: "opti" trova Optimism e ether.fi Cash (OP)
            Reti.Rete r = Reti.Get(GestioneWallets.CodiceRete(voce));
            String testo = (voce + " " + (r == null ? "" : r.nome())).toLowerCase(Locale.ROOT);
            if (t.isEmpty() || testo.contains(t) || b.isSelected()) griglia.add(b);
        }
        griglia.revalidate();
        griglia.repaint();
    }

    private boolean isBitcoin() {
        return etichettaScelta != null
                && GestioneWallets.CodiceRete(etichettaScelta).equalsIgnoreCase(WalletBtcMultiIndirizzo.RETE);
    }

    /** Titolo del passo 2, segmenti, etichetta e suggerimento del campo secondo la rete e il tipo scelti. */
    private void AggiornaCampo() {
        boolean btc = isBitcoin();
        ((CardLayout) schedeSegmenti.getLayout()).show(schedeSegmenti, btc ? CARTA_SEGMENTI : CARTA_VUOTA);
        String etichetta;
        String segnaposto;
        String testoAiuto = "";
        if (etichettaScelta == null) {
            titoloPasso2.setText("2. Indirizzo");
            etichetta = "Indirizzo";
            segnaposto = "Prima scegli una rete";
        } else if (btc) {
            titoloPasso2.setText("2. Cosa aggiungi su Bitcoin");
            switch (tipoScelto) {
                case NOME -> {
                    etichetta = "Nome del wallet";
                    segnaposto = "Per esempio Risparmi BTC";
                    testoAiuto = "Un wallet fatto di più indirizzi: si sceglie un nome e, dopo l'inserimento, si indicano gli indirizzi che lo compongono.";
                }
                case CHIAVE_ESTESA -> {
                    etichetta = "Chiave estesa";
                    segnaposto = "xpub, ypub o zpub";
                    testoAiuto = "Si leggono tutti gli indirizzi che derivano dalla chiave. Si usa la chiave pubblica, mai quella privata.";
                }
                default -> {
                    etichetta = "Indirizzo";
                    segnaposto = "Incolla l'indirizzo Bitcoin";
                }
            }
        } else if (etichettaScelta.equals(Trans_EtherFi.ETICHETTA_WALLET)) {
            titoloPasso2.setText("2. Indirizzo del conto");
            etichetta = "Indirizzo del conto ether.fi Cash";
            segnaposto = "Incolla l'indirizzo del conto";
            testoAiuto = "L'indirizzo su cui si ricevono le ricariche. Il wallet si salva su Optimism, dopo aver verificato che sia un conto ether.fi Cash.";
        } else if (etichettaScelta.equals(Trans_MiniPay.ETICHETTA_WALLET)) {
            titoloPasso2.setText("2. Indirizzo");
            etichetta = "Indirizzo del wallet MiniPay";
            segnaposto = "Incolla l'indirizzo";
            testoAiuto = "Il wallet si salva su Celo. La carta collegata la trova l'importazione.";
        } else {
            titoloPasso2.setText("2. Indirizzo");
            etichetta = "Indirizzo su " + Reti.Get(GestioneWallets.CodiceRete(etichettaScelta)).nome();
            segnaposto = "Incolla l'indirizzo";
        }
        etichettaCampo.setText(etichetta);
        campo.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, segnaposto);
        campo.setEnabled(etichettaScelta != null);
        aiuto.setText(testoAiuto);
        Controlla();
        revalidate();
        repaint();
    }

    private GestioneWallets.Esito Verifica() {
        String codice = etichettaScelta == null ? "" : GestioneWallets.CodiceRete(etichettaScelta);
        return GestioneWallets.Verifica(campo.getText(), codice,
                Trans_EtherFi.ETICHETTA_WALLET.equals(etichettaScelta), walletPresenti, indirizziBtc);
    }

    /** Controlla il campo e, su Bitcoin, porta il segmento su quello che è stato riconosciuto. */
    private void Controlla() {
        GestioneWallets.Esito e = Verifica();
        if (e.tipoBtc() != null && e.tipoBtc() != tipoScelto && isBitcoin()) {
            tipoScelto = e.tipoBtc();
            sincronizzando = true;
            try {
                (tipoScelto == GestioneWallets.TipoBtc.NOME ? segNome
                        : tipoScelto == GestioneWallets.TipoBtc.CHIAVE_ESTESA ? segChiave : segIndirizzo).setSelected(true);
            } finally {
                sincronizzando = false;
            }
            AggiornaCampo();
            return;
        }
        boolean scuro = Principale.tema != null && Principale.tema.equalsIgnoreCase("Scuro");
        if (e.messaggio().isEmpty() || etichettaScelta == null) {
            esito.setText(" ");
        } else {
            esito.setText(e.messaggio());
            esito.setForeground(e.valido()
                    ? (scuro ? new Color(0x7BD88F) : new Color(0x1E6B3A))
                    : (scuro ? new Color(0xFF8A80) : new Color(0xB42318)));
        }
        aggiungi.setEnabled(e.valido());
    }

    private void Conferma() {
        GestioneWallets.Esito e = Verifica();
        if (!e.valido()) return;
        risultato = new Risultato(campo.getText().trim(), etichettaScelta, GestioneWallets.CodiceRete(etichettaScelta),
                scarica.isSelected());
        dispose();
    }

    private static DocumentListener AlCambio(Runnable r) {
        return new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                r.run();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                r.run();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                r.run();
            }
        };
    }
}
