package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.math.BigDecimal;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;

/**
 * Scelta a mano della posizione di liquidità per un ritiro o un'aggiunta (06/12/2026, {@code Analisi_Token_Posizione_Pool.md}): la
 * posizione fra quelle aperte del wallet e, per il ritiro, la quota ritirata in percentuale. Per l'aggiunta il valore della posizione
 * subito prima, che decide le sue quote della posizione (09/12/2026): lo propone la valutazione automatica, in sottofondo, o il costo nei
 * libri se non riesce ({@link PosizioniLiquidita#ValorePrimaProposto}). La classificazione la fa
 * {@link PosizioniLiquidita#ClassificaAMano}. Costruita a codice.
 */
public class GUI_PosizioneLiquidita extends JDialog {

    /**
     * La scelta: posizione e, per il ritiro, la quota 0-100, per l'aggiunta il valore della posizione prima ({@code null} se non c'è) e
     * da dove viene ({@code Fonte}).
     */
    record Scelta(PosizioniLiquidita.PosizioneAperta Posizione, BigDecimal Valore, String Fonte) {
    }

    private final List<PosizioniLiquidita.PosizioneAperta> Posizioni;
    private final boolean Ritiro;
    private final JComboBox<String> Combo = new JComboBox<>();
    private final JTextField Campo = new JTextField(12);
    private final JLabel Errore = new JLabel(" ");
    private final JLabel Nota = new JLabel(" ");
    private final String[] Riga;
    private Scelta Risultato;
    /** Il valore proposto per l'aggiunta e da dove viene: se l'utente lo cambia, la fonte diventa «a mano». */
    private String TestoProposto;
    private String FonteProposta;
    /** Numero della proposta in corso: una valutazione arrivata dopo un cambio di posizione si scarta. */
    private int Proposta;

    /**
     * Mostra la finestra. @return la scelta, {@code null} se l'utente annulla o il wallet non ha posizioni aperte (in quel caso lo
     * dice con un messaggio)
     */
    static Scelta Chiedi(String ID, Window Owner) {
        String[] v = Principale.MappaCryptoWallet.get(ID);
        if (v == null) return null;
        boolean Ritiro = ID.split("_")[ID.split("_").length - 1].equalsIgnoreCase("DC");
        //Un versamento può riaprire una posizione svuotata (lo stesso NFT si riusa sulla stessa pool e nello stesso intervallo)
        List<PosizioniLiquidita.PosizioneAperta> Aperte = Ritiro ? PosizioniLiquidita.Aperte(v, Principale.MappaCryptoWallet)
                : PosizioniLiquidita.PerVersamento(v, Principale.MappaCryptoWallet);
        if (Aperte.isEmpty()) {
            Messaggi.WarningMessage("Nessuna posizione aperta",
                    "Il wallet non ha posizioni di liquidità " + (Ritiro ? "aperte" : "aperte o svuotate") + " prima di questo movimento.<br>"
                    + "Le posizioni si riconoscono dall'NFT ricevuto all'apertura (Orca, Uniswap versione 3 e simili).", Owner);
            return null;
        }
        GUI_PosizioneLiquidita g = new GUI_PosizioneLiquidita(Aperte, Ritiro, v, Owner);
        g.setVisible(true);
        return g.Risultato;
    }

    private GUI_PosizioneLiquidita(List<PosizioniLiquidita.PosizioneAperta> Posizioni, boolean Ritiro, String[] Riga, Window Owner) {
        super(Owner, Ritiro ? "Ritiro da posizione di liquidità" : "Versamento in posizione di liquidità", ModalityType.APPLICATION_MODAL);
        this.Posizioni = Posizioni;
        this.Ritiro = Ritiro;
        this.Riga = Riga;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel Contenuto = new JPanel(new BorderLayout(0, 10));
        Contenuto.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        String Testo = Ritiro
                ? "Scegli la posizione da cui arrivano i token.\n"
                + "La quota è la parte della liquidità che ritiri: 100% se ritiri tutto.\n"
                + "Sotto il 100% l'NFT resta in giacenza ed esce solo quella parte della posizione, con il costo in LIFO.\n"
                + "Le commissioni raccolte nella stessa transazione restano nel capitale.\n"
                + "Si classificano insieme tutti i depositi della stessa transazione."
                : "Scegli la posizione a cui aggiungi i token.\n"
                + "L'NFT resta 1 e il valore dei token versati si somma al suo costo.\n"
                + "Il valore della posizione subito prima decide quale parte della posizione porta il versamento.\n"
                + "Nei ritiri e alla chiusura il costo esce in LIFO su queste parti.\n"
                + "Si classificano insieme tutti i prelievi della stessa transazione.";
        Contenuto.add(GUI_Dashboard.TestoACapo(Testo), BorderLayout.NORTH);

        JPanel Campi = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 4, 4, 4);
        c.anchor = GridBagConstraints.WEST;
        c.gridx = 0;
        c.gridy = 0;
        Campi.add(new JLabel("Posizione"), c);
        c.gridx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        for (PosizioniLiquidita.PosizioneAperta p : Posizioni) {
            Combo.addItem(p.nft() + " - aperta il " + FunzioniDate.DataItaliana(p.apertura()) + (p.stessaPool() ? " (stessa pool)" : "")
                    + (p.quantita().signum() == 0 ? " (svuotata, si riapre)" : ""));
        }
        Campi.add(Combo, c);
        c.gridx = 0;
        c.gridy = 1;
        c.fill = GridBagConstraints.NONE;
        c.weightx = 0;
        Campi.add(new JLabel(Ritiro ? "Quota ritirata (%)" : "Valore della posizione prima (EUR)"), c);
        c.gridx = 1;
        Campi.add(Campo, c);
        if (!Ritiro) {
            c.gridy = 2;
            Campi.add(Nota, c);
        }
        c.gridy = 3;
        Campi.add(Errore, c);
        Contenuto.add(Campi, BorderLayout.CENTER);
        Combo.addActionListener(e -> Proponi());
        Proponi();

        JPanel Pulsanti = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton Annulla = new JButton("Annulla");
        Icone.Imposta(Annulla, "Annulla");
        Annulla.addActionListener(e -> dispose());
        JButton Conferma = new JButton("Conferma");
        Icone.Imposta(Conferma, "Conferma");
        Conferma.addActionListener(e -> Conferma());
        Pulsanti.add(Annulla);
        Pulsanti.add(Conferma);
        Contenuto.add(Pulsanti, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(Conferma);

        setContentPane(Contenuto);
        Icone.AdattaIconeAlTema(this);
        pack();
        setLocationRelativeTo(Owner);
    }

    /**
     * Quota proposta per il ritiro: 100%. Per l'aggiunta il valore della posizione prima, calcolato in sottofondo (la valutazione può
     * usare la rete); una posizione svuotata si riapre e non lo chiede.
     */
    private void Proponi() {
        Errore.setText(" ");
        if (Ritiro) {
            Campo.setText("100");
            return;
        }
        int i = Combo.getSelectedIndex();
        int Numero = ++Proposta;
        TestoProposto = null;
        FonteProposta = null;
        Campo.setText("");
        if (i < 0 || Posizioni.get(i).quantita().signum() == 0) {
            Campo.setEnabled(false);
            Nota.setText("La posizione si riapre: il valore prima non serve.");
            return;
        }
        Campo.setEnabled(true);
        Nota.setText("Valutazione della posizione in corso.");
        String nft = Posizioni.get(i).nft();
        new javax.swing.SwingWorker<PosizioniLiquidita.ValorePrima, Void>() {
            @Override
            protected PosizioniLiquidita.ValorePrima doInBackground() {
                return PosizioniLiquidita.ValorePrimaProposto(nft, Riga, Principale.MappaCryptoWallet);
            }

            @Override
            protected void done() {
                if (Numero != Proposta || !isDisplayable()) return;
                PosizioniLiquidita.ValorePrima vp;
                try {
                    vp = get();
                } catch (Exception ex) {
                    LoggerGC.ScriviErrore(ex);
                    vp = null;
                }
                if (vp == null) {
                    Nota.setText("<html>Nessuna proposta.<br>Senza valore le parti si stimano dal valore versato nella posizione.</html>");
                    return;
                }
                //Solo se l'utente non ha già scritto un valore suo
                if (!Campo.getText().isBlank()) return;
                TestoProposto = vp.valore().setScale(2, java.math.RoundingMode.HALF_UP).toPlainString().replace('.', ',');
                FonteProposta = vp.fonte();
                Campo.setText(TestoProposto);
                Nota.setText(PosizioniLiquidita.FONTE_VALUTAZIONE.equals(vp.fonte()) ? "Proposto dalla valutazione automatica della posizione."
                        : "<html>Proposto dal costo della posizione nei libri.<br>La valutazione automatica non è riuscita.</html>");
                pack();
            }
        }.execute();
    }

    private void Conferma() {
        int i = Combo.getSelectedIndex();
        if (i < 0) return;
        if (!Ritiro) {
            if (Campo.isEnabled() && NumeroDubbio.Chiarisci(Campo, true, this) == NumeroDubbio.Esito.ANNULLATO) return;
            String t = Campo.getText();
            BigDecimal Valore = t.isBlank() || !Campo.isEnabled() ? null : Numero(t);
            if (Valore == null && Campo.isEnabled() && !t.isBlank() || (Valore != null && Valore.signum() <= 0)) {
                Errore.setText("Scrivi un valore maggiore di zero, o lascia vuoto.");
                return;
            }
            String Fonte = Valore != null && t.trim().equals(TestoProposto) ? FonteProposta : PosizioniLiquidita.FONTE_MANO;
            Risultato = new Scelta(Posizioni.get(i), Valore, Fonte);
            dispose();
            return;
        }
        BigDecimal Valore = Numero(Campo.getText());
        if (Valore == null || Valore.signum() <= 0 || Valore.compareTo(new BigDecimal(100)) > 0) {
            Errore.setText("Scrivi una quota fra 0 e 100.");
            return;
        }
        Risultato = new Scelta(Posizioni.get(i), Valore, null);
        dispose();
    }

    /** Un numero scritto all'italiana ({@code 1.234,56}) o con il punto decimale ({@code 1234.56}), {@code null} se non lo è. */
    static BigDecimal Numero(String testo) {
        if (testo == null || testo.isBlank()) return null;
        String t = testo.trim().replace(" ", "");
        if (t.contains(",")) t = t.replace(".", "").replace(",", ".");
        try {
            return new BigDecimal(t);
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
