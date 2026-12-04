package com.giacenzecrypto.giacenze_crypto;

import java.time.LocalDate;

/**
 * Dati di un rapporto ISEE scritti dall'utente (identificativo, codice operatore, apertura, chiusura), aperto dal
 * tab ISEE ({@link Principale_ISEE#ModificaDati}). I campi partono dai dati salvati: quello che il calcolo ricava
 * (nome del gruppo, operatore del periodo FIAT, primo movimento) sta solo nelle note sotto i campi, così confermare
 * senza toccare nulla non lo trasforma in un dato scritto a mano.
 */
public class GUI_ModificaRapportoISEE extends javax.swing.JDialog {

    private static final long serialVersionUID = 1L;

    public boolean confermato = false;
    public Calcoli_ISEE.DatiUtente risultato;

    /**
     * @param salvati           i dati già scritti, {@code null} se non ce ne sono
     * @param nomeGruppo        il nome usato quando l'identificativo è vuoto
     * @param operatorePeriodo  il codice operatore ricavato dal periodo FIAT
     */
    public GUI_ModificaRapportoISEE(java.awt.Window owner, String titolo, Calcoli_ISEE.DatiUtente salvati,
            String nomeGruppo, String operatorePeriodo) {
        super(owner, ModalityType.APPLICATION_MODAL);
        try {
            setIconImage(new javax.swing.ImageIcon(VarStatiche.getPathRisorse() + "logo.png").getImage());
        } catch (RuntimeException ignore) {
        }
        initComponents();
        Icone.AdattaIconeAlTema(this);
        setTitle(titolo);

        RwDialoghi.configura(Data_Apertura);
        RwDialoghi.configura(Data_Chiusura);
        Nota_Ident.setText("Compare dopo il nome del gruppo (" + nomeGruppo + " - ...). Vuoto = solo il nome, con un avviso");
        Nota_Operatore.setText("Vuoto = quello del periodo FIAT: " + operatorePeriodo);
        if (salvati != null) {
            Campo_Ident.setText(salvati.identificativo);
            Campo_Operatore.setText(salvati.operatore);
            RwDialoghi.impostaData(Data_Apertura, salvati.apertura == null ? "" : salvati.apertura.toString());
            RwDialoghi.impostaData(Data_Chiusura, salvati.chiusura == null ? "" : salvati.chiusura.toString());
        } else {
            RwDialoghi.impostaData(Data_Apertura, "");
            RwDialoghi.impostaData(Data_Chiusura, "");
        }
        getRootPane().setDefaultButton(Bottone_Ok);
        pack();
        setLocationRelativeTo(owner);
    }

    /** Carta: il saldo al 31/12 dell'anno scritto a mano, {@code null} = quello ricavato dalle righe della carta. */
    public java.math.BigDecimal valoreAnno;
    /** Il campo del saldo a mano: c'è solo per una carta prepagata ({@link #PerCarta}). */
    private javax.swing.JTextField Campo_ValoreAnno;

    /**
     * Adatta il dialogo a una carta prepagata: i testi non parlano più di gruppo e periodo FIAT, e si aggiunge il saldo
     * al 31/12 dell'anno, che vale solo per quell'anno (gli altri campi valgono per tutti).
     *
     * @param salvato   il saldo già scritto per l'anno, {@code null} se non c'è
     * @param calcolato il saldo ricostruito dalle righe della carta
     */
    public void PerCarta(int anno, java.math.BigDecimal salvato, java.math.BigDecimal calcolato) {
        Label_Intro.setText("<html>Identificativo, operatore e date valgono per tutti gli anni. Il saldo al 31/12 vale solo per il "
                + anno + ".</html>");
        Label_Ident.setText("Identificativo (numero della carta) :");
        Nota_Ident.setText("Compare dopo il nome della carta. Vuoto = solo il nome, con un avviso");
        Nota_Operatore.setText("Codice dell'emittente della carta. Vuoto = END, con un avviso");
        Nota_Apertura.setText("Vuota = dalla prima riga della carta");
        Nota_Chiusura.setText("Vuota = carta ancora attiva");
        java.awt.GridBagConstraints g = new java.awt.GridBagConstraints();
        g.gridx = 0;
        g.gridy = 9;
        g.anchor = java.awt.GridBagConstraints.LINE_START;
        g.insets = new java.awt.Insets(0, 0, 2, 10);
        Pannello_Campi.add(new javax.swing.JLabel("Saldo al 31/12/" + anno + " (EUR) :"), g);
        Campo_ValoreAnno = new javax.swing.JTextField(28);
        if (salvato != null) {
            Campo_ValoreAnno.setText(salvato.toPlainString().replace('.', ','));
        }
        g = new java.awt.GridBagConstraints();
        g.gridx = 1;
        g.gridy = 9;
        g.fill = java.awt.GridBagConstraints.HORIZONTAL;
        g.weightx = 1.0;
        g.insets = new java.awt.Insets(0, 0, 2, 0);
        Pannello_Campi.add(Campo_ValoreAnno, g);
        g = new java.awt.GridBagConstraints();
        g.gridx = 1;
        g.gridy = 10;
        g.anchor = java.awt.GridBagConstraints.LINE_START;
        g.insets = new java.awt.Insets(0, 0, 10, 0);
        String ricostruito = calcolato == null ? "" : calcolato.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString().replace('.', ',');
        Pannello_Campi.add(new javax.swing.JLabel("Vuoto = il saldo dalle righe della carta: " + ricostruito), g);
        pack();
        setLocationRelativeTo(getOwner());
    }

    /**
     * Un importo scritto dall'utente, con la virgola o il punto per i decimali e il punto per le migliaia
     * ({@code 1.234,56}, {@code 1234.56}). {@code null} se vuoto.
     *
     * @throws NumberFormatException se non è un numero
     */
    static java.math.BigDecimal LeggiImporto(String testo) {
        String t = testo == null ? "" : testo.trim().replace(" ", "");
        if (t.isEmpty()) {
            return null;
        }
        if (t.contains(",")) {
            t = t.replace(".", "").replace(',', '.');
        }
        return new java.math.BigDecimal(t);
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {
        java.awt.GridBagConstraints gridBagConstraints;

        Pannello_Campi = new javax.swing.JPanel();
        Label_Intro = new javax.swing.JLabel();
        Label_Ident = new javax.swing.JLabel();
        Campo_Ident = new javax.swing.JTextField();
        Nota_Ident = new javax.swing.JLabel();
        Label_Operatore = new javax.swing.JLabel();
        Campo_Operatore = new javax.swing.JTextField();
        Nota_Operatore = new javax.swing.JLabel();
        Label_Apertura = new javax.swing.JLabel();
        Data_Apertura = new com.toedter.calendar.JDateChooser();
        Nota_Apertura = new javax.swing.JLabel();
        Label_Chiusura = new javax.swing.JLabel();
        Data_Chiusura = new com.toedter.calendar.JDateChooser();
        Nota_Chiusura = new javax.swing.JLabel();
        Pannello_Pulsanti = new javax.swing.JPanel();
        Bottone_Ok = new javax.swing.JButton();
        Bottone_Annulla = new javax.swing.JButton();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setTitle("Dati del rapporto ISEE");
        setModalityType(java.awt.Dialog.ModalityType.APPLICATION_MODAL);

        Pannello_Campi.setBorder(javax.swing.BorderFactory.createEmptyBorder(12, 12, 8, 12));
        Pannello_Campi.setLayout(new java.awt.GridBagLayout());

        Label_Intro.setText("<html>Dati validi per tutti gli anni. Un campo vuoto si ricava dai movimenti e dal periodo FIAT del gruppo.</html>");
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.gridwidth = 2;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.LINE_START;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 12, 0);
        Pannello_Campi.add(Label_Intro, gridBagConstraints);

        Label_Ident.setText("Identificativo (IBAN o numero di conto) :");
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 1;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.LINE_START;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 2, 10);
        Pannello_Campi.add(Label_Ident, gridBagConstraints);

        Campo_Ident.setColumns(28);
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 1;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 2, 0);
        Pannello_Campi.add(Campo_Ident, gridBagConstraints);

        Nota_Ident.setText("Vuoto = il nome del gruppo, con un avviso");
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 2;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.LINE_START;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 10, 0);
        Pannello_Campi.add(Nota_Ident, gridBagConstraints);

        Label_Operatore.setText("Codice operatore :");
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 3;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.LINE_START;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 2, 10);
        Pannello_Campi.add(Label_Operatore, gridBagConstraints);

        Campo_Operatore.setColumns(28);
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 3;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 2, 0);
        Pannello_Campi.add(Campo_Operatore, gridBagConstraints);

        Nota_Operatore.setText("Vuoto = quello del periodo FIAT");
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 4;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.LINE_START;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 10, 0);
        Pannello_Campi.add(Nota_Operatore, gridBagConstraints);

        Label_Apertura.setText("Data di apertura :");
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 5;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.LINE_START;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 2, 10);
        Pannello_Campi.add(Label_Apertura, gridBagConstraints);
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 5;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 2, 0);
        Pannello_Campi.add(Data_Apertura, gridBagConstraints);

        Nota_Apertura.setText("Vuota = dal primo movimento del gruppo, o dal cambio di operatore");
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 6;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.LINE_START;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 10, 0);
        Pannello_Campi.add(Nota_Apertura, gridBagConstraints);

        Label_Chiusura.setText("Data di chiusura :");
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 7;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.LINE_START;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 2, 10);
        Pannello_Campi.add(Label_Chiusura, gridBagConstraints);
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 7;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 2, 0);
        Pannello_Campi.add(Data_Chiusura, gridBagConstraints);

        Nota_Chiusura.setText("Vuota = rapporto aperto, o fino al cambio di operatore");
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 8;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.LINE_START;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 6, 0);
        Pannello_Campi.add(Nota_Chiusura, gridBagConstraints);

        getContentPane().add(Pannello_Campi, java.awt.BorderLayout.CENTER);

        Pannello_Pulsanti.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 10, 10, 10));
        Pannello_Pulsanti.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT));

        Bottone_Ok.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/24_Salva.png"))); // NOI18N
        Bottone_Ok.setText("OK");
        Bottone_Ok.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_OkActionPerformed(evt);
            }
        });
        Pannello_Pulsanti.add(Bottone_Ok);

        Bottone_Annulla.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/24_Annulla.png"))); // NOI18N
        Bottone_Annulla.setText("Annulla");
        Bottone_Annulla.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_AnnullaActionPerformed(evt);
            }
        });
        Pannello_Pulsanti.add(Bottone_Annulla);

        getContentPane().add(Pannello_Pulsanti, java.awt.BorderLayout.SOUTH);

        pack();
    }// </editor-fold>//GEN-END:initComponents

    private void Bottone_OkActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_OkActionPerformed
        Calcoli_ISEE.DatiUtente d = new Calcoli_ISEE.DatiUtente();
        d.identificativo = Campo_Ident.getText().trim();
        d.operatore = Campo_Operatore.getText().trim().toUpperCase();
        String apertura = RwDialoghi.leggiData(Data_Apertura);
        String chiusura = RwDialoghi.leggiData(Data_Chiusura);
        d.apertura = apertura.isEmpty() ? null : LocalDate.parse(apertura);
        d.chiusura = chiusura.isEmpty() ? null : LocalDate.parse(chiusura);
        if (d.apertura != null && d.chiusura != null && d.chiusura.isBefore(d.apertura)) {
            Messaggi.WarningMessage("Date non valide", "La data di chiusura è precedente alla data di apertura.", this);
            return;
        }
        if (Campo_ValoreAnno != null) {
            try {
                valoreAnno = LeggiImporto(Campo_ValoreAnno.getText());
            } catch (NumberFormatException e) {
                valoreAnno = null;
            }
            if (valoreAnno == null && !Campo_ValoreAnno.getText().isBlank() || valoreAnno != null && valoreAnno.signum() < 0) {
                Messaggi.WarningMessage("Saldo non valido", "Il saldo al 31/12 deve essere un importo in euro non negativo.", this);
                return;
            }
        }
        risultato = d;
        confermato = true;
        dispose();
    }//GEN-LAST:event_Bottone_OkActionPerformed

    private void Bottone_AnnullaActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_AnnullaActionPerformed
        dispose();
    }//GEN-LAST:event_Bottone_AnnullaActionPerformed

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton Bottone_Annulla;
    private javax.swing.JButton Bottone_Ok;
    private javax.swing.JTextField Campo_Ident;
    private javax.swing.JTextField Campo_Operatore;
    private com.toedter.calendar.JDateChooser Data_Apertura;
    private com.toedter.calendar.JDateChooser Data_Chiusura;
    private javax.swing.JLabel Label_Apertura;
    private javax.swing.JLabel Label_Chiusura;
    private javax.swing.JLabel Label_Ident;
    private javax.swing.JLabel Label_Intro;
    private javax.swing.JLabel Label_Operatore;
    private javax.swing.JLabel Nota_Apertura;
    private javax.swing.JLabel Nota_Chiusura;
    private javax.swing.JLabel Nota_Ident;
    private javax.swing.JLabel Nota_Operatore;
    private javax.swing.JPanel Pannello_Campi;
    private javax.swing.JPanel Pannello_Pulsanti;
    // End of variables declaration//GEN-END:variables
}
