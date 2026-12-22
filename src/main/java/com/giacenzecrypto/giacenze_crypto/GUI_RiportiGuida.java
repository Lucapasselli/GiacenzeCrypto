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
 * Il dialogo con cui si archivia un T/RT e si chiedono i dati dei riporti che il programma non può avere
 * ({@link Principale_RiportiGuida}), costruito a codice. Una domanda per riquadro: una scelta per le minusvalenze, un importo per la parte
 * dell'eccedenza chiesta a rimborso. Non blocca niente: «Continua senza salvare» lascia tutto com'era.
 */
public class GUI_RiportiGuida extends JDialog {

    private static final long serialVersionUID = 1L;
    static final String RIMANDA = "Lo decido dopo";
    static final String SI = "Sì, è indicata nella dichiarazione";
    static final String NO = "No, non è indicata";

    private final List<Principale_RiportiGuida.Domanda> domande;
    private final List<JComboBox<String>> Scelte = new ArrayList<>();
    private final List<JTextField> Importi = new ArrayList<>();
    private List<Principale_RiportiGuida.Risposta> risposte;

    /**
     * @param titolo il titolo della finestra
     * @param introduzione quello che dice il dialogo prima delle domande
     * @param azioneSalva il testo del pulsante che scrive le risposte
     */
    public GUI_RiportiGuida(Window owner, String titolo, String introduzione, List<Principale_RiportiGuida.Domanda> domande, String azioneSalva) {
        super(owner, titolo, ModalityType.APPLICATION_MODAL);
        this.domande = domande;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel corpo = new JPanel(new GridBagLayout());
        corpo.setBorder(BorderFactory.createEmptyBorder(10, 12, 6, 12));
        int riga = 0;
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(2, 0, 8, 0);
        g.gridy = riga++;
        corpo.add(Testo(introduzione), g);
        for (int i = 0; i < domande.size(); i++) {
            g.gridy = riga++;
            corpo.add(Riquadro(i, domande.get(i)), g);
        }

        JButton Salva = new JButton(azioneSalva);
        Icone.Imposta(Salva, "Salva");
        Salva.setToolTipText("Scrive le risposte date qui nei riporti, quelle rimandate non si scrivono");
        JButton Continua = new JButton("Continua senza salvare");
        Icone.Imposta(Continua, "Annulla");
        Continua.setToolTipText("Non scrive niente: le stesse domande si ripropongono alla prossima archiviazione");
        JPanel azioni = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 6));
        azioni.add(Continua);
        azioni.add(Salva);
        getContentPane().setLayout(new BorderLayout());
        JScrollPane scorri = new JScrollPane(corpo);
        scorri.setBorder(null);
        getContentPane().add(scorri, BorderLayout.CENTER);
        getContentPane().add(azioni, BorderLayout.SOUTH);

        Continua.addActionListener(e -> dispose());
        Salva.addActionListener(e -> Conferma());
        getRootPane().setDefaultButton(Salva);
        Icone.AdattaIconeAlTema(this);
        pack();
        Dimension d = getPreferredSize();
        setSize(Math.max(d.width, 640), Math.min(d.height + 8, 640));
        setLocationRelativeTo(owner);
    }

    private static JTextArea Testo(String testo) {
        JTextArea t = new JTextArea(testo);
        t.setEditable(false);
        t.setFocusable(false);
        t.setLineWrap(true);
        t.setWrapStyleWord(true);
        t.setOpaque(false);
        t.setBorder(null);
        t.setColumns(60);
        return t;
    }

    private JPanel Riquadro(int indice, Principale_RiportiGuida.Domanda d) {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createTitledBorder(d.titolo()),
                BorderFactory.createEmptyBorder(2, 6, 6, 6)));
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0;
        g.gridy = 0;
        g.gridwidth = 2;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(2, 0, 6, 0);
        p.add(Testo(d.testo()), g);
        g.gridy = 1;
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
            importo.setToolTipText(SpiegazioniRighi.Html("Importo in euro, zero se non c'è.\nVuoto se lo decidi dopo.\n" + spiegazione));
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
                    + "\nZero se non hai chiesto niente, vuoto se lo decidi dopo.\n" + spiegazione));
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
            g.gridy = 2;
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
                        risultato.setText(d.tipo().rigoRiporto + " " + d.anno() + ": non si scrive");
                    } else if (r == null) {
                        risultato.setText("L'importo non è valido");
                    } else {
                        String errore = Principale_RiportiGuida.ControllaRimborso(d.tipo(), d.credito(), r);
                        risultato.setText(errore != null ? errore : d.tipo().rigoRiporto + " " + d.anno() + ": " + Principale_RiportiGuida.Rt45Da(d.credito(), r).toPlainString() + " euro");
                    }
                }
            };
            importo.getDocument().addDocumentListener(l);
            l.changedUpdate(null);
        } else {
            Importi.add(null);
            JComboBox<String> scelta = new JComboBox<>(new String[]{RIMANDA, SI, NO});
            Scelte.add(scelta);
            p.add(new JLabel("Risposta:"), g);
            g.gridx = 1;
            g.weightx = 1;
            g.fill = GridBagConstraints.HORIZONTAL;
            p.add(scelta, g);
        }
        return p;
    }

    /** @return l'importo scritto in formato italiano, {@code null} se non è un numero o è negativo */
    static BigDecimal Leggi(String testo) {
        return FormatoNumeri.LeggiNonNegativo(testo);
    }

    private void Conferma() {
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
                            "Scrivi un importo uguale o maggiore di zero, per esempio 1.234,56, oppure lascia il campo vuoto se lo decidi dopo.", this);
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
                String errore = r == null ? "L'importo chiesto a rimborso non è valido. Scrivilo per esempio così: 1.234,56." : Principale_RiportiGuida.ControllaRimborso(d.tipo(), d.credito(), r);
                if (errore != null) {
                    Messaggi.WarningMessage("Riporti", errore, this);
                    return;
                }
                out.add(new Principale_RiportiGuida.Risposta(d, null, r));
            } else {
                Object s = Scelte.get(i).getSelectedItem();
                Boolean indicata = SI.equals(s) ? Boolean.TRUE : NO.equals(s) ? Boolean.FALSE : null;
                out.add(new Principale_RiportiGuida.Risposta(d, indicata, null));
            }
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
        GUI_RiportiGuida d = new GUI_RiportiGuida(owner, titolo, introduzione, domande, azioneSalva);
        d.setVisible(true);
        return d.Risposte();
    }
}
