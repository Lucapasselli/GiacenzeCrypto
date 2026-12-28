package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * Il dialogo che chiede i dati dei crediti e dei riporti che il programma non può avere, dalla scheda Le mie dichiarazioni
 * ({@link Principale_RiportiGuida}), costruito a codice. Una domanda per riquadro: una scelta per le minusvalenze, un importo per la parte
 * dell'eccedenza chiesta a rimborso. Non blocca niente: «Continua senza salvare» lascia tutto com'era.
 */
public class GUI_RiportiGuida extends JDialog {

    private static final long serialVersionUID = 1L;
    static final String RIMANDA = "Lo decido dopo";
    static final String SI = "Sì, è indicata nella dichiarazione";
    static final String NO = "No, non è indicata";
    /** Nella correzione: la risposta di prima si cancella e la domanda si rifà. */
    static final String TOGLI = "Togli la risposta, lo decido dopo";
    /** La larghezza dei testi: la finestra si può allargare e i testi la seguono. */
    private static final int LARGHEZZA = 720;

    private final List<Principale_RiportiGuida.Domanda> domande;
    /** Si correggono risposte già date: i campi si aprono con quelle, e un campo vuoto le toglie. */
    private final boolean correzione;
    private final List<JComboBox<String>> Scelte = new ArrayList<>();
    private final List<JTextField> Importi = new ArrayList<>();
    private List<Principale_RiportiGuida.Risposta> risposte;

    /**
     * @param titolo il titolo della finestra
     * @param introduzione quello che dice il dialogo prima delle domande
     * @param azioneSalva il testo del pulsante che scrive le risposte
     * @param correzione {@code true} se le domande hanno già una risposta e si sta correggendo
     */
    public GUI_RiportiGuida(Window owner, String titolo, String introduzione, List<Principale_RiportiGuida.Domanda> domande, String azioneSalva,
            boolean correzione) {
        super(owner, titolo, ModalityType.APPLICATION_MODAL);
        this.domande = domande;
        this.correzione = correzione;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel corpo = new Corpo();
        corpo.setBorder(BorderFactory.createEmptyBorder(14, 16, 8, 16));
        int riga = 0;
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(2, 0, 10, 0);
        g.gridy = riga++;
        corpo.add(Testo(introduzione), g);
        for (int i = 0; i < domande.size(); i++) {
            g.gridy = riga++;
            corpo.add(Riquadro(i, domande.get(i)), g);
        }
        //lo spazio in più di una finestra allungata sta sotto, non fra le domande
        g.gridy = riga;
        g.weighty = 1;
        corpo.add(javax.swing.Box.createGlue(), g);

        JButton Salva = new JButton(azioneSalva);
        Icone.Imposta(Salva, "Salva");
        Salva.setToolTipText(correzione ? "Scrive le risposte come sono qui, quelle lasciate vuote si tolgono"
                : "Scrive le risposte date qui nei riporti, quelle rimandate non si scrivono");
        JButton Continua = new JButton(correzione ? "Annulla" : "Continua senza salvare");
        Icone.Imposta(Continua, "Annulla");
        Continua.setToolTipText(correzione ? "Lascia le risposte com'erano" : "Non scrive niente: le stesse domande restano nella scheda Le mie dichiarazioni");
        JPanel azioni = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 6));
        azioni.add(Continua);
        azioni.add(Salva);
        getContentPane().setLayout(new BorderLayout());
        JScrollPane scorri = new JScrollPane(corpo);
        scorri.setBorder(null);
        scorri.getVerticalScrollBar().setUnitIncrement(16);
        getContentPane().add(scorri, BorderLayout.CENTER);
        getContentPane().add(azioni, BorderLayout.SOUTH);

        Continua.addActionListener(e -> dispose());
        Salva.addActionListener(e -> Conferma());
        getRootPane().setDefaultButton(Salva);
        Icone.AdattaIconeAlTema(this);
        MascheraUI.CaratteriDaDialogo(getContentPane());
        //un testo che va a capo sa quanto è alto solo dopo che ha una larghezza
        for (JTextArea t : Testi) t.setSize(new Dimension(LARGHEZZA, Short.MAX_VALUE));
        pack();
        Dimension d = getPreferredSize();
        java.awt.Rectangle schermo = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setSize(Math.min(LARGHEZZA + 80, schermo.width - 40), Math.min(d.height + 8, Math.min(800, schermo.height - 80)));
        setLocationRelativeTo(owner);
    }

    private final List<JTextArea> Testi = new ArrayList<>();

    /** Un testo che va a capo: ogni frase su una riga sua, come nelle altre finestre. */
    private JTextArea Testo(String testo) {
        JTextArea t = GUI_Dashboard.TestoACapo(testo.replaceAll("([.?]) (?=[A-ZÈÀ])", "$1\n"));
        Testi.add(t);
        return t;
    }

    /** Le domande dentro lo scorrimento: larghe quanto la finestra, così i testi vanno a capo invece di uscire a destra. */
    private static final class Corpo extends JPanel implements javax.swing.Scrollable {

        private static final long serialVersionUID = 1L;

        Corpo() {
            super(new GridBagLayout());
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(java.awt.Rectangle r, int orientamento, int direzione) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(java.awt.Rectangle r, int orientamento, int direzione) {
            return Math.max(16, r.height - 32);
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return getParent() != null && getParent().getHeight() > getPreferredSize().height;
        }
    }

    private JPanel Riquadro(int indice, Principale_RiportiGuida.Domanda d) {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(MascheraUI.ColoreBordo()),
                BorderFactory.createEmptyBorder(8, 12, 10, 12)));
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0;
        g.gridy = 0;
        g.gridwidth = 2;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(0, 0, 4, 0);
        p.add(SezioniUI.Grassetto(d.titolo(), 0f), g);
        g.gridy = 1;
        g.insets = new Insets(2, 0, 8, 0);
        p.add(Testo(d.testo()), g);
        g.gridy = 2;
        g.gridwidth = 1;
        g.weightx = 0;
        g.fill = GridBagConstraints.NONE;
        g.anchor = GridBagConstraints.WEST;
        g.insets = new Insets(2, 0, 2, 8);
        if (d.tipo().Importo()) {
            //Un importo da scrivere così com'è: il campo si apre con la proposta del programma, se c'è, e vuoto vuol dire «lo decido dopo»
            Scelte.add(null);
            JTextField importo = new JTextField(9);
            if (d.rimborsoNoto() != null) importo.setText(FormatoNumeri.PerCampo(d.rimborsoNoto()));
            String spiegazione = SpiegazioniRighi.Testo(d.tipo().rigo, d.anno());
            importo.setToolTipText(SpiegazioniRighi.Html("Importo in euro, zero se non c'è.\n" + Vuoto() + ".\n" + spiegazione));
            Importi.add(importo);
            JPanel etichetta = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 4, 0));
            etichetta.add(new JLabel(SpiegazioniRighi.Nome(d.tipo().rigo, d.anno()) + ", in euro:"));
            etichetta.add(InfoRigo.Icona(SpiegazioniRighi.Nome(d.tipo().rigo, d.anno()), spiegazione));
            p.add(etichetta, g);
            g.gridx = 1;
            g.weightx = 1;
            g.fill = GridBagConstraints.HORIZONTAL;
            p.add(importo, g);
        } else if (d.tipo().Rimborso()) {
            Scelte.add(null);
            JTextField importo = new JTextField(9);
            SpiegazioniRighi.Voce rigo = d.tipo() == Principale_RiportiGuida.Tipo.RIMBORSO_BOLLO ? SpiegazioniRighi.Voce.RX27_COL4 : SpiegazioniRighi.Voce.RX21_COL4;
            //l'anno della domanda è quello che riceve il riporto: il quadro RX è della dichiarazione dell'anno prima
            String spiegazione = SpiegazioniRighi.Testo(rigo, d.anno() - 1);
            importo.setToolTipText(SpiegazioniRighi.Html("Quanto hai chiesto a rimborso nel rigo " + d.tipo().rigoRimborso + " colonna 4, in euro."
                    + "\nZero se non hai chiesto niente.\n" + Vuoto() + ".\n" + spiegazione));
            if (d.rimborsoNoto() != null) importo.setText(FormatoNumeri.PerCampo(d.rimborsoNoto()));
            Importi.add(importo);
            JPanel etichetta = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 4, 0));
            etichetta.add(new JLabel("Chiesto a rimborso in " + d.tipo().rigoRimborso + " colonna 4, in euro:"));
            etichetta.add(InfoRigo.Icona(d.tipo().rigoRimborso + " colonna 4", spiegazione));
            p.add(etichetta, g);
            g.gridx = 1;
            g.weightx = 1;
            g.fill = GridBagConstraints.HORIZONTAL;
            p.add(importo, g);
            JLabel risultato = new JLabel(" ");
            risultato.setFont(risultato.getFont().deriveFont(Font.BOLD));
            g.gridx = 0;
            g.gridy = 3;
            g.gridwidth = 2;
            p.add(risultato, g);
            DocumentListener l = new DocumentListener() {
                @Override
                public void insertUpdate(DocumentEvent e) {
                    Aggiorna();
                }

                @Override
                public void removeUpdate(DocumentEvent e) {
                    Aggiorna();
                }

                @Override
                public void changedUpdate(DocumentEvent e) {
                    Aggiorna();
                }

                private void Aggiorna() {
                    BigDecimal r = Leggi(importo.getText());
                    if (importo.getText().isBlank()) {
                        risultato.setText(d.tipo().rigoRiporto + " " + d.anno() + (correzione ? ": la risposta si toglie" : ": non si scrive"));
                    } else if (r == null) {
                        risultato.setText("L'importo non è valido");
                    } else {
                        String errore = Principale_RiportiGuida.ControllaRimborso(d.tipo(), d.credito(), r);
                        risultato.setText(errore != null ? errore : d.tipo().rigoRiporto + " " + d.anno() + ": " + Principale_RiportiGuida.Due(Principale_RiportiGuida.Rt45Da(d.credito(), r)) + " euro");
                    }
                }
            };
            importo.getDocument().addDocumentListener(l);
            l.changedUpdate(null);
        } else {
            Importi.add(null);
            boolean acconti = d.tipo() == Principale_RiportiGuida.Tipo.ACCONTI_BOLLO;
            JComboBox<String> scelta = new JComboBox<>(acconti ? (correzione ? new String[]{SceltaAcconti(d), TOGLI} : new String[]{RIMANDA, SceltaAcconti(d)})
                    : correzione ? new String[]{SI, NO, TOGLI} : new String[]{RIMANDA, SI, NO});
            if (correzione && !acconti) {
                Boolean nota = Principale_RiportiGuida.RispostaNota(d.minus());
                scelta.setSelectedItem(nota == null ? TOGLI : nota ? SI : NO);
            }
            Scelte.add(scelta);
            p.add(new JLabel("Risposta:"), g);
            g.gridx = 1;
            g.weightx = 1;
            g.fill = GridBagConstraints.HORIZONTAL;
            p.add(scelta, g);
        }
        return p;
    }

    /** La risposta che chiude la domanda sugli acconti del bollo: dipende da quanti ne sono già scritti in Versamenti. */
    static String SceltaAcconti(Principale_RiportiGuida.Domanda d) {
        return d.credito() != null && d.credito().signum() > 0 ? "Non ne ho versati altri" : "Non li ho versati";
    }

    /** Che cosa vuol dire un campo lasciato vuoto. */
    private String Vuoto() {
        return correzione ? "Vuoto toglie la risposta" : "Vuoto se lo decidi dopo";
    }

    /** @return l'importo scritto in formato italiano, {@code null} se non è un numero o è negativo */
    static BigDecimal Leggi(String testo) {
        return FormatoNumeri.LeggiNonNegativo(testo);
    }

    private void Conferma() {
        for (JTextField c : Importi) if (c != null && NumeroDubbio.Chiarisci(c, true, this) == NumeroDubbio.Esito.ANNULLATO) return;
        List<Principale_RiportiGuida.Risposta> out = new ArrayList<>();
        for (int i = 0; i < domande.size(); i++) {
            Principale_RiportiGuida.Domanda d = domande.get(i);
            if (d.tipo().Importo()) {
                String testo = Importi.get(i).getText();
                if (testo.isBlank()) {
                    out.add(new Principale_RiportiGuida.Risposta(d, null, null));
                    continue;
                }
                BigDecimal r = Leggi(testo);
                if (r == null) {
                    Messaggi.WarningMessage("Riporti", "L'importo di " + SpiegazioniRighi.Nome(d.tipo().rigo, d.anno()) + " non è valido.",
                            "Scrivi un importo uguale o maggiore di zero, per esempio 1234,56.\n" + Vuoto() + ".", this);
                    return;
                }
                out.add(new Principale_RiportiGuida.Risposta(d, null, r));
            } else if (d.tipo().Rimborso()) {
                String testo = Importi.get(i).getText();
                if (testo.isBlank()) {
                    out.add(new Principale_RiportiGuida.Risposta(d, null, null));
                    continue;
                }
                BigDecimal r = Leggi(testo);
                String errore = r == null ? "L'importo chiesto a rimborso non è valido. Scrivilo per esempio così: 1234,56." : Principale_RiportiGuida.ControllaRimborso(d.tipo(), d.credito(), r);
                if (errore != null) {
                    Messaggi.WarningMessage("Riporti", errore, this);
                    return;
                }
                out.add(new Principale_RiportiGuida.Risposta(d, null, r));
            } else {
                Object s = Scelte.get(i).getSelectedItem();
                Boolean indicata = SI.equals(s) || (d.tipo() == Principale_RiportiGuida.Tipo.ACCONTI_BOLLO && SceltaAcconti(d).equals(s)) ? Boolean.TRUE : NO.equals(s) ? Boolean.FALSE : null;
                out.add(new Principale_RiportiGuida.Risposta(d, indicata, null));
            }
        }
        String errore = Principale_RiportiGuida.ControllaInsieme(out);
        if (errore != null) {
            Messaggi.WarningMessage("Riporti", errore, this);
            return;
        }
        risposte = out;
        dispose();
    }

    /** @return le risposte date, {@code null} se si è scelto di continuare senza salvare */
    public List<Principale_RiportiGuida.Risposta> Risposte() {
        return risposte;
    }

    /**
     * Mostra le domande e aspetta la risposta.
     *
     * @return le risposte da scrivere, {@code null} se non c'è niente da scrivere
     */
    public static List<Principale_RiportiGuida.Risposta> Chiedi(Window owner, String titolo, String introduzione,
            List<Principale_RiportiGuida.Domanda> domande, String azioneSalva) {
        GUI_RiportiGuida d = new GUI_RiportiGuida(owner, titolo, introduzione, domande, azioneSalva, false);
        d.setVisible(true);
        return d.Risposte();
    }

    /**
     * Mostra le risposte già date perché si possano correggere: vanno scritte con {@link Principale_RiportiGuida#Correggi}, dove una
     * risposta vuota toglie quella di prima.
     *
     * @return le risposte come sono adesso, {@code null} se si è annullato
     */
    public static List<Principale_RiportiGuida.Risposta> Modifica(Window owner, String titolo, String introduzione,
            List<Principale_RiportiGuida.Domanda> domande, String azioneSalva) {
        GUI_RiportiGuida d = new GUI_RiportiGuida(owner, titolo, introduzione, domande, azioneSalva, true);
        d.setVisible(true);
        return d.Risposte();
    }
}
