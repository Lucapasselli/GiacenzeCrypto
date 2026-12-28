package com.giacenzecrypto.giacenze_crypto;

import java.awt.Window;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;

/**
 * I giorni con giacenza rimasti senza prezzo nella media giornaliera del tab "ISEE", in tratti di giorni consecutivi
 * per moneta, con il dettaglio dei giorni del tratto selezionato. Da qui si scrivono prezzi personalizzati: zero o un
 * prezzo per tutti i giorni dei tratti selezionati, oppure un prezzo per i giorni selezionati. La logica è in
 * {@link Principale_ISEE_Media}. Chi apre la finestra, se {@link #modificato}, ricalcola.
 */
public class GUI_PrezziMancantiISEE extends javax.swing.JDialog {

    private static final long serialVersionUID = 1L;

    private static final DateTimeFormatter GG_MM_AAAA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** {@code true} se almeno un prezzo è stato scritto. */
    public boolean modificato = false;

    private final List<Principale_ISEE_Media.Tratto> tratti;
    /** Tutti i tratti sono il solo 31/12 ({@link #AFineAnno}). */
    private boolean unGiorno;
    /** I tratti già sistemati in questa finestra: restano in tabella, segnati, finché non si ricalcola. */
    private final java.util.Set<Principale_ISEE_Media.Tratto> sistemati = new java.util.HashSet<>();

    /** I giorni senza prezzo della giacenza media. */
    public GUI_PrezziMancantiISEE(Window owner, Calcoli_ISEE.Risultato ris) {
        this(owner, ris.prezziMancanti, "Prezzi mancanti della media giornaliera del " + ris.anno);
    }

    /**
     * Le monete senza prezzo al 31/12 di un rapporto ({@link Principale_ISEE_Media#SenzaPrezzoAFineAnno}): un giorno solo, quindi niente
     * tabella dei giorni.
     */
    static GUI_PrezziMancantiISEE AFineAnno(Window owner, List<Calcoli_ISEE.PrezzoMancante> monete, int anno) {
        GUI_PrezziMancantiISEE d = new GUI_PrezziMancantiISEE(owner, monete, "Prezzi mancanti al 31/12/" + anno);
        d.Label_Info.setText("<html>Monete senza un prezzo al 31/12/" + anno + ".<br>Il prezzo scritto qui è un prezzo personalizzato alle 00:00 del 01/01/" + (anno + 1)
                + ", e lo usano anche il quadro W/RW e Giacenze a data.</html>");
        d.Label_Tratti.setText(monete.size() + " monete, con Ctrl o Maiusc se ne selezionano più di una");
        d.Bottone_PrezzoTratti.setText("Scrivi il prezzo");
        d.Bottone_PrezzoTratti.setToolTipText("Scrive il prezzo unitario in euro delle monete selezionate");
        d.Bottone_Zero.setToolTipText("Scrive il prezzo 0 per le monete selezionate");
        d.Tabella_Tratti.setToolTipText(null);
        d.unGiorno = true;
        d.Tabella_Tratti.setRowSelectionInterval(0, 0);
        for (javax.swing.JComponent c : new javax.swing.JComponent[] {d.Label_Giorni, d.ScrollPane_Giorni, d.Bottone_PrezzoGiorni}) c.setVisible(false);
        SchedaUI.Nascondi(d.Tabella_Tratti, 3, 4, 5);
        return d;
    }

    private GUI_PrezziMancantiISEE(Window owner, List<Calcoli_ISEE.PrezzoMancante> mancanti, String titolo) {
        super(owner, ModalityType.APPLICATION_MODAL);
        initComponents();
        Icone.AdattaIconeAlTema(this);
        setIconImage(new javax.swing.ImageIcon(VarStatiche.getPathRisorse() + "logo.png").getImage());
        setTitle(titolo);

        Tabelle.Tabelle_ApplicaHeaderBoldCentrato(Tabella_Tratti);
        Tabelle.Tabelle_ApplicaHeaderBoldCentrato(Tabella_Giorni);
        Tabelle.ColoraTabellaSemplice(Tabella_Tratti);
        Tabelle.ColoraTabellaSemplice(Tabella_Giorni);
        Tabella_Tratti.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        Tabella_Giorni.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);

        tratti = Principale_ISEE_Media.Tratti(mancanti);
        DefaultTableModel m = (DefaultTableModel) Tabella_Tratti.getModel();
        for (Principale_ISEE_Media.Tratto t : tratti) {
            m.addRow(rigaTratto(t));
        }
        //Scritto a mano: il GUI Builder non modella gli eventi del modello di selezione di una JTable
        Tabella_Tratti.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                mostraGiorni();
                aggiornaPulsanti();
            }
        });
        Tabella_Giorni.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                aggiornaPulsanti();
            }
        });
        Label_Tratti.setText("Tratti di giorni consecutivi senza prezzo, per moneta: " + tratti.size()
                + (tratti.size() == 1 ? " tratto, " : " tratti, ") + mancanti.size() + " giorni-moneta");
        aggiornaPulsanti();
        setSize(1100, 640);
        setLocationRelativeTo(owner);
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

        Pannello_Tabelle = new javax.swing.JPanel();
        Label_Info = new javax.swing.JLabel();
        Label_Tratti = new javax.swing.JLabel();
        ScrollPane_Tratti = new javax.swing.JScrollPane();
        Tabella_Tratti = new javax.swing.JTable();
        Label_Giorni = new javax.swing.JLabel();
        ScrollPane_Giorni = new javax.swing.JScrollPane();
        Tabella_Giorni = new javax.swing.JTable();
        Pannello_Pulsanti = new javax.swing.JPanel();
        Bottone_Zero = new javax.swing.JButton();
        Bottone_PrezzoTratti = new javax.swing.JButton();
        Bottone_PrezzoGiorni = new javax.swing.JButton();
        Bottone_Chiudi = new javax.swing.JButton();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setTitle("Prezzi mancanti della media giornaliera");
        setModalityType(java.awt.Dialog.ModalityType.APPLICATION_MODAL);

        Pannello_Tabelle.setBorder(javax.swing.BorderFactory.createEmptyBorder(12, 12, 6, 12));
        Pannello_Tabelle.setLayout(new java.awt.GridBagLayout());

        Label_Info.setText("<html>Giorni con giacenza rimasti senza prezzo nella media giornaliera. Il prezzo scritto qui è un prezzo personalizzato alle 00:00 del giorno dopo: lo usano tutte le valutazioni a quell'istante, anche il quadro W/RW quando il giorno è il 31/12.</html>");
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.LINE_START;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 8, 0);
        Pannello_Tabelle.add(Label_Info, gridBagConstraints);

        Label_Tratti.setText("Tratti di giorni consecutivi senza prezzo, per moneta");
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 1;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.LINE_START;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 4, 0);
        Pannello_Tabelle.add(Label_Tratti, gridBagConstraints);

        Tabella_Tratti.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Moneta", "Rete", "Address", "Dal", "Al", "Giorni", "Quantità", "Gruppi"
            }
        ) {
            Class[] types = new Class [] {
                java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class, java.lang.String.class
            };
            boolean[] canEdit = new boolean [] {
                false, false, false, false, false, false, false, false
            };

            public Class getColumnClass(int columnIndex) {
                return types [columnIndex];
            }

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        Tabella_Tratti.setToolTipText("Selezione multipla: Vale zero e Prezzo per i tratti agiscono su tutti i tratti selezionati");
        ScrollPane_Tratti.setViewportView(Tabella_Tratti);

        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 2;
        gridBagConstraints.fill = java.awt.GridBagConstraints.BOTH;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.weighty = 2.0;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 8, 0);
        Pannello_Tabelle.add(ScrollPane_Tratti, gridBagConstraints);

        Label_Giorni.setText("Giorni del tratto selezionato");
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 3;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.LINE_START;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 4, 0);
        Pannello_Tabelle.add(Label_Giorni, gridBagConstraints);

        Tabella_Giorni.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Giorno", "Quantità", "Gruppi"
            }
        ) {
            Class[] types = new Class [] {
                java.lang.String.class, java.lang.String.class, java.lang.String.class
            };
            boolean[] canEdit = new boolean [] {
                false, false, false
            };

            public Class getColumnClass(int columnIndex) {
                return types [columnIndex];
            }

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        Tabella_Giorni.setToolTipText("Selezione multipla: Prezzo per i giorni agisce sui giorni selezionati");
        ScrollPane_Giorni.setViewportView(Tabella_Giorni);

        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 4;
        gridBagConstraints.fill = java.awt.GridBagConstraints.BOTH;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.weighty = 1.0;
        Pannello_Tabelle.add(ScrollPane_Giorni, gridBagConstraints);

        getContentPane().add(Pannello_Tabelle, java.awt.BorderLayout.CENTER);

        Pannello_Pulsanti.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 10, 10, 10));
        Pannello_Pulsanti.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT));

        Bottone_Zero.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/24_PrezzoZero.png"))); // NOI18N
        Bottone_Zero.setText("Vale zero");
        Bottone_Zero.setToolTipText("Scrive il prezzo 0 per ogni giorno dei tratti selezionati");
        Bottone_Zero.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_ZeroActionPerformed(evt);
            }
        });
        Pannello_Pulsanti.add(Bottone_Zero);

        Bottone_PrezzoTratti.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/24_Prezzo.png"))); // NOI18N
        Bottone_PrezzoTratti.setText("Prezzo per i tratti");
        Bottone_PrezzoTratti.setToolTipText("Scrive lo stesso prezzo unitario in euro per ogni giorno dei tratti selezionati");
        Bottone_PrezzoTratti.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_PrezzoTrattiActionPerformed(evt);
            }
        });
        Pannello_Pulsanti.add(Bottone_PrezzoTratti);

        Bottone_PrezzoGiorni.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/24_Prezzo.png"))); // NOI18N
        Bottone_PrezzoGiorni.setText("Prezzo per i giorni");
        Bottone_PrezzoGiorni.setToolTipText("Scrive il prezzo unitario in euro dei giorni selezionati nella tabella in basso");
        Bottone_PrezzoGiorni.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_PrezzoGiorniActionPerformed(evt);
            }
        });
        Pannello_Pulsanti.add(Bottone_PrezzoGiorni);

        Bottone_Chiudi.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/24_Annulla.png"))); // NOI18N
        Bottone_Chiudi.setText("Chiudi");
        Bottone_Chiudi.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_ChiudiActionPerformed(evt);
            }
        });
        Pannello_Pulsanti.add(Bottone_Chiudi);

        getContentPane().add(Pannello_Pulsanti, java.awt.BorderLayout.SOUTH);

        pack();
    }// </editor-fold>//GEN-END:initComponents

    private void Bottone_ZeroActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_ZeroActionPerformed
        List<Principale_ISEE_Media.Tratto> sel = trattiSelezionati();
        if (!sel.isEmpty()) {
            scrivi(sel, giorniDi(sel), BigDecimal.ZERO);
        }
    }//GEN-LAST:event_Bottone_ZeroActionPerformed

    private void Bottone_PrezzoTrattiActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_PrezzoTrattiActionPerformed
        List<Principale_ISEE_Media.Tratto> sel = trattiSelezionati();
        if (sel.isEmpty()) {
            return;
        }
        List<Calcoli_ISEE.PrezzoMancante> giorni = giorniDi(sel);
        BigDecimal prezzo = unGiorno ? ChiediPrezzo(this, "Prezzo al " + giorni.get(0).giorno.format(GG_MM_AAAA) + (sel.size() == 1 ? " di " + sel.get(0).moneta.Moneta : ", lo stesso per " + sel.size() + " monete") + ".")
                : chiediPrezzo(giorni.size() + " giorni di " + sel.size() + (sel.size() == 1 ? " tratto" : " tratti"));
        if (prezzo != null) {
            scrivi(sel, giorni, prezzo);
        }
    }//GEN-LAST:event_Bottone_PrezzoTrattiActionPerformed

    private void Bottone_PrezzoGiorniActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_PrezzoGiorniActionPerformed
        Principale_ISEE_Media.Tratto t = trattoUnico();
        if (t == null || Tabella_Giorni.getSelectedRowCount() == 0) {
            return;
        }
        List<Calcoli_ISEE.PrezzoMancante> giorni = new ArrayList<>();
        for (int v : Tabella_Giorni.getSelectedRows()) {
            giorni.add(t.giorni.get(Tabella_Giorni.convertRowIndexToModel(v)));
        }
        BigDecimal prezzo = chiediPrezzo(giorni.size() == 1 ? "il " + giorni.get(0).giorno.format(GG_MM_AAAA)
                : giorni.size() + " giorni");
        if (prezzo != null) {
            scrivi(List.of(), giorni, prezzo);
        }
    }//GEN-LAST:event_Bottone_PrezzoGiorniActionPerformed

    private void Bottone_ChiudiActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_ChiudiActionPerformed
        dispose();
    }//GEN-LAST:event_Bottone_ChiudiActionPerformed

    private BigDecimal chiediPrezzo(String cosa) {
        Moneta m = trattiSelezionati().isEmpty() ? null : trattiSelezionati().get(0).moneta;
        return ChiediPrezzo(this, "Prezzo di fine giornata per " + cosa + (m == null ? "" : " di " + m.Moneta) + ".");
    }

    /** Il prezzo unitario in euro chiesto all'utente, {@code null} se annulla. Ripete la domanda se il testo non è un prezzo. */
    static BigDecimal ChiediPrezzo(Window owner, String messaggio) {
        String testo = "";
        while (true) {
            testo = AppDialog.showTextInputDialog(owner, "Prezzo personalizzato", "Prezzo unitario in euro", messaggio,
                    "Prezzo unitario (EUR)", testo);
            if (testo == null) {
                return null;
            }
            String chiaro = NumeroDubbio.Chiarisci(testo, false, owner);
            if (chiaro == null) {
                continue;
            }
            testo = chiaro;
            BigDecimal p = Principale_ISEE_Media.LeggiPrezzo(testo);
            if (p != null) {
                return p;
            }
            Messaggi.WarningMessage("Prezzo non valido", "Scrivi un numero non negativo, per esempio 0,05.", owner);
        }
    }

    /** Scrive i prezzi in background con la finestra di avanzamento (i giorni possono essere migliaia). */
    private void scrivi(List<Principale_ISEE_Media.Tratto> trattiInteri, List<Calcoli_ISEE.PrezzoMancante> giorni, BigDecimal prezzo) {
        Download progress = new Download();
        progress.setLocationRelativeTo(this);
        progress.Titolo("ISEE: scrittura dei prezzi");
        progress.SetLabel("Scrittura di " + giorni.size() + " prezzi personalizzati...");
        boolean[] ok = new boolean[1];
        Thread t = new Thread(() -> {
            try {
                ok[0] = Principale_ISEE_Media.ScriviPrezzi(giorni, prezzo, progress);
            } finally {
                SwingUtilities.invokeLater(progress::ChiudiFineLavoro);
            }
        }, "ISEE-prezzi");
        t.start();
        progress.setVisible(true);
        if (!ok[0]) {
            Messaggi.WarningMessage("Prezzi non salvati", "La scrittura nel database non è riuscita, nessun prezzo è stato salvato: "
                    + "i dettagli sono nel log.", this);
            return;
        }
        modificato = true;
        sistemati.addAll(trattiInteri);
        DefaultTableModel m = (DefaultTableModel) Tabella_Tratti.getModel();
        for (int i = 0; i < tratti.size(); i++) {
            m.setValueAt(rigaTratto(tratti.get(i))[0], i, 0);
        }
        Label_Giorni.setText("Giorni del tratto selezionato (prezzi scritti: " + giorni.size() + ", la media si ricalcola alla chiusura)");
    }

    private Object[] rigaTratto(Principale_ISEE_Media.Tratto t) {
        Moneta m = t.moneta;
        BigDecimal min = t.qtaMin();
        BigDecimal max = t.qtaMax();
        String qta = min.compareTo(max) == 0 ? qta(min) : qta(min) + " - " + qta(max);
        return new Object[] {
            m.Moneta + (sistemati.contains(t) ? " (prezzo scritto)" : ""),
            m.Rete == null ? "" : m.Rete,
            m.MonetaAddress == null ? "" : m.MonetaAddress,
            t.dal().format(GG_MM_AAAA),
            t.al().format(GG_MM_AAAA),
            String.valueOf(t.giorni.size()),
            qta,
            String.join(", ", alias(t.gruppi()))
        };
    }

    private void mostraGiorni() {
        DefaultTableModel m = (DefaultTableModel) Tabella_Giorni.getModel();
        m.setRowCount(0);
        Principale_ISEE_Media.Tratto t = trattoUnico();
        if (t == null) {
            return;
        }
        for (Calcoli_ISEE.PrezzoMancante g : t.giorni) {
            m.addRow(new Object[] {g.giorno.format(GG_MM_AAAA), qta(g.qta), String.join(", ", alias(g.gruppi))});
        }
    }

    private void aggiornaPulsanti() {
        boolean tratto = Tabella_Tratti.getSelectedRowCount() > 0;
        Bottone_Zero.setEnabled(tratto);
        Bottone_PrezzoTratti.setEnabled(tratto);
        Bottone_PrezzoGiorni.setEnabled(trattoUnico() != null && Tabella_Giorni.getSelectedRowCount() > 0);
    }

    private List<Principale_ISEE_Media.Tratto> trattiSelezionati() {
        List<Principale_ISEE_Media.Tratto> out = new ArrayList<>();
        for (int v : Tabella_Tratti.getSelectedRows()) {
            out.add(tratti.get(Tabella_Tratti.convertRowIndexToModel(v)));
        }
        return out;
    }

    /** Il tratto selezionato quando ce n'è uno solo (i giorni si mostrano solo allora). */
    private Principale_ISEE_Media.Tratto trattoUnico() {
        List<Principale_ISEE_Media.Tratto> sel = trattiSelezionati();
        return sel.size() == 1 ? sel.get(0) : null;
    }

    private static List<Calcoli_ISEE.PrezzoMancante> giorniDi(List<Principale_ISEE_Media.Tratto> sel) {
        List<Calcoli_ISEE.PrezzoMancante> out = new ArrayList<>();
        for (Principale_ISEE_Media.Tratto t : sel) {
            out.addAll(t.giorni);
        }
        return out;
    }

    private static List<String> alias(java.util.Collection<String> gruppi) {
        List<String> out = new ArrayList<>();
        for (String g : gruppi) {
            out.add(Calcoli_ISEE.aliasDi(g));
        }
        return out;
    }

    private static String qta(BigDecimal q) {
        return q.stripTrailingZeros().toPlainString();
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton Bottone_Chiudi;
    private javax.swing.JButton Bottone_PrezzoGiorni;
    private javax.swing.JButton Bottone_PrezzoTratti;
    private javax.swing.JButton Bottone_Zero;
    private javax.swing.JLabel Label_Giorni;
    private javax.swing.JLabel Label_Info;
    private javax.swing.JLabel Label_Tratti;
    private javax.swing.JPanel Pannello_Pulsanti;
    private javax.swing.JPanel Pannello_Tabelle;
    private javax.swing.JScrollPane ScrollPane_Giorni;
    private javax.swing.JScrollPane ScrollPane_Tratti;
    private javax.swing.JTable Tabella_Giorni;
    private javax.swing.JTable Tabella_Tratti;
    // End of variables declaration//GEN-END:variables
}
