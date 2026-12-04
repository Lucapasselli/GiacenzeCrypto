package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;

/**
 * Importazione di una transazione singola di un wallet già importato: wallet (fra quelli di Gestione Portafogli), hash,
 * pulsante Importa. Scritto a mano, senza {@code .form}. La logica è in {@link ImportaTransazioneSingola}.
 */
public class GUI_ImportaTransazione extends JDialog {

    /** Una voce dell'elenco dei wallet. */
    private record VoceWallet(String wallet, String rete) {
        @Override
        public String toString() {
            Reti.Rete r = Reti.Get(rete);
            return wallet + "  -  " + (r == null ? rete : r.etichetta());
        }
    }

    private final JComboBox<VoceWallet> Wallet = new JComboBox<>();
    private final JTextField Hash = new JTextField(50);
    private final JLabel Esito = new JLabel(" ");
    private int Scritti = 0;

    /**
     * Mostra il dialogo e aspetta che venga chiuso.
     *
     * @param wallet wallet da proporre (o {@code null})
     * @param rete rete del wallet da proporre (o {@code null})
     * @return i movimenti scritti, {@code 0} se nessuno
     */
    public static int Mostra(Window proprietario, String wallet, String rete) {
        GUI_ImportaTransazione d = new GUI_ImportaTransazione(proprietario, wallet, rete);
        d.setLocationRelativeTo(proprietario);
        d.setVisible(true);
        return d.Scritti;
    }

    private GUI_ImportaTransazione(Window proprietario, String walletProposto, String reteProposta) {
        super(proprietario, ModalityType.APPLICATION_MODAL);
        setTitle("Importa una transazione da blockchain");
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        List<VoceWallet> voci = new ArrayList<>();
        for (String riga : DatabaseH2.Pers_Wallets_LeggiTabella().values()) {
            String[] p = riga.split(";");
            if (p.length < 2 || !ImportaTransazioneSingola.ReteGestita(p[1])) continue;
            voci.add(new VoceWallet(p[0], p[1].toUpperCase()));
        }
        voci.sort((a, b) -> a.rete().equals(b.rete()) ? a.wallet().compareToIgnoreCase(b.wallet()) : a.rete().compareTo(b.rete()));
        for (VoceWallet v : voci) {
            Wallet.addItem(v);
            if (walletProposto != null && reteProposta != null && v.wallet().equalsIgnoreCase(walletProposto.trim())
                    && v.rete().equalsIgnoreCase(reteProposta.trim())) Wallet.setSelectedItem(v);
        }
        Hash.setToolTipText("Hash (o firma, per Solana) della transazione, come lo mostra l'explorer");

        JTextArea Spiegazione = new JTextArea("Scarica dalla blockchain una sola transazione di un wallet già importato, per "
                + "esempio una che lo scaricamento dei movimenti del wallet non ha portato o i cui movimenti sono stati cancellati.\n"
                + "Si importano solo transazioni non più recenti dell'ultima già importata per quel wallet: quelle successive "
                + "arrivano scaricando i nuovi movimenti del wallet in Gestione Portafogli.");
        Spiegazione.setEditable(false);
        Spiegazione.setLineWrap(true);
        Spiegazione.setWrapStyleWord(true);
        Spiegazione.setOpaque(false);
        Spiegazione.setColumns(60);
        Spiegazione.setFont(Esito.getFont());
        Spiegazione.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));

        JPanel Campi = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4, 4, 4, 4);
        g.anchor = GridBagConstraints.WEST;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.gridx = 0;
        g.gridy = 0;
        Campi.add(new JLabel("Wallet:"), g);
        g.gridx = 1;
        g.weightx = 1;
        Campi.add(Wallet, g);
        g.gridx = 0;
        g.gridy = 1;
        g.weightx = 0;
        Campi.add(new JLabel("Hash della transazione:"), g);
        g.gridx = 1;
        g.weightx = 1;
        Campi.add(Hash, g);
        g.gridx = 0;
        g.gridy = 2;
        g.gridwidth = 2;
        Campi.add(Esito, g);

        JButton Importa = new JButton("Importa");
        Importa.setIcon(Icone.Catena);
        Importa.addActionListener(e -> Importa());
        JButton Chiudi = new JButton("Chiudi");
        Chiudi.setIcon(Icone.Annulla);
        Chiudi.addActionListener(e -> dispose());
        JPanel Pulsanti = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        Pulsanti.add(Importa);
        Pulsanti.add(Chiudi);
        if (voci.isEmpty()) {
            Importa.setEnabled(false);
            Esito.setText("Nessun wallet in Gestione Portafogli su una rete che permette l'importazione.");
        }

        JPanel Contenuto = new JPanel(new BorderLayout());
        Contenuto.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        Contenuto.add(Spiegazione, BorderLayout.NORTH);
        Contenuto.add(Campi, BorderLayout.CENTER);
        Contenuto.add(Pulsanti, BorderLayout.SOUTH);
        setContentPane(Contenuto);
        getRootPane().setDefaultButton(Importa);
        pack();
        Icone.AdattaIconeAlTema(this);
    }

    private void Importa() {
        VoceWallet v = (VoceWallet) Wallet.getSelectedItem();
        if (v == null) return;
        String hash = Hash.getText();
        //I controlli senza rete subito, senza aprire la finestra di avanzamento
        ImportaTransazioneSingola.Controllo c = ImportaTransazioneSingola.Controlla(v.wallet(), v.rete(), hash,
                Principale.MappaCryptoWallet.values());
        if (c.errore() != null) {
            Messaggi.WarningMessage("Importa una transazione", c.errore(), this);
            return;
        }
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        final ImportaTransazioneSingola.Esito[] esito = new ImportaTransazioneSingola.Esito[1];
        Download progress = new Download();
        progress.setLocationRelativeTo(this);
        Throwable errore = progress.EseguiBloccante(
                () -> esito[0] = ImportaTransazioneSingola.Esegui(v.wallet(), v.rete(), hash, this, progress),
                "l'importazione della transazione", this);
        setCursor(Cursor.getDefaultCursor());
        if (errore != null || esito[0] == null) return;
        if (esito[0].riuscito()) {
            //Come dopo l'aggiornamento dei wallet (GUI_GestioneWallets.AggiornaWallets), a finestra di avanzamento chiusa
            Importazioni.ConvertiScambiLPinDepositiPrelievi();
            Scritti += esito[0].scritti();
            Messaggi.SuccessMessage("Importa una transazione", esito[0].messaggio()
                    + "<br>Ricordarsi di salvare per non perdere i movimenti importati."
                    + TokenTruffa.Resoconto(esito[0].marcati()), this);
            dispose();
        } else {
            Messaggi.WarningMessage("Importa una transazione", esito[0].messaggio(), this);
        }
    }
}
