package com.giacenzecrypto.giacenze_crypto;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import javax.swing.BorderFactory;
import javax.swing.DefaultCellEditor;
import javax.swing.JCheckBox;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableRowSorter;

/**
 * Un elenco dentro una finestra: la prima colonna è una spunta, e una può essere un importo in euro da correggere, scritto a mano ({@link FormatoNumeri#Leggi}). Serve alle finestre dei
 * fallimenti ({@link GUI_NuovaProceduraFallimento}, {@link GUI_RegistraTrancheFallimento}).
 */
final class TabellaConSpunte extends JTable {

    private static final long serialVersionUID = 1L;
    static final int SPUNTA = 0;

    private final int euro;
    final DefaultTableModel modello;
    final TableRowSorter<DefaultTableModel> ordine;
    final JScrollPane scorri = new JScrollPane();

    /**
     * @param tipi come si disegna ogni colonna, la prima non conta
     * @param euro la colonna con l'importo da correggere ({@link BigDecimal}, {@code null} se manca), -1 se non c'è
     */
    TabellaConSpunte(String nome, String[] titoli, SchedaUI.Colonne[] tipi, int euro) {
        this.euro = euro;
        modello = new DefaultTableModel(titoli, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public Class<?> getColumnClass(int c) {
                return c == SPUNTA ? Boolean.class : c == euro ? BigDecimal.class : Object.class;
            }

            @Override
            public boolean isCellEditable(int r, int c) {
                return c == SPUNTA || c == euro;
            }
        };
        setModel(modello);
        setName(nome);
        ordine = new TableRowSorter<>(modello);
        setRowSorter(ordine);
        scorri.setViewportView(this);
        setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        //un clic basta a cambiare la spunta, e uscendo dalla cella il valore scritto resta
        putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        Set<Integer> tutte = new LinkedHashSet<>(IntStream.range(0, titoli.length).boxed().toList());
        putClientProperty("ColonneSenzaSomma", tutte);
        Tabelle.Tabelle_ApplicaHeaderBoldCentrato(this);
        Tabelle.ColoraTabellaSemplice(this);
        for (int i = 1; i < titoli.length; i++) SchedaUI.ColonnaDi(this, i).setCellRenderer(new SchedaUI.Cella(tipi[i]) {
            @Override
            String Testo(JTable t, Object valore, int r) {
                return valore instanceof BigDecimal b ? SezioniUI.ConSimbolo(b) : valore == null ? "manca" : super.Testo(t, valore, r);
            }
        });
        SchedaUI.ColonnaDi(this, SPUNTA).setCellRenderer(new Spunta());
        SchedaUI.ColonnaDi(this, SPUNTA).setMaxWidth(44);
        if (euro > 0) SchedaUI.ColonnaDi(this, euro).setCellEditor(new Importo());
    }

    /** Dopo che i caratteri della finestra sono cresciuti: altezza delle righe e intestazione. @param righe quante se ne vedono senza scorrere */
    void Misura(int righe, int[] minime, int[] larghe) {
        Font f = getFont();
        getTableHeader().setFont(f.deriveFont(Font.BOLD));
        int alta = getFontMetrics(f).getHeight() + 10;
        SchedaUI.PreparaElenco(this, alta);
        setRowHeight(alta);
        for (int i = 1; i < minime.length; i++) SchedaUI.Colonna(this, i, modello.getColumnName(i), minime[i], larghe[i], null);
        scorri.setPreferredSize(new Dimension(100, alta * (righe + 1) + 4));
        scorri.setMinimumSize(new Dimension(100, alta * 3));
    }

    boolean Spuntata(int riga) {
        return Boolean.TRUE.equals(modello.getValueAt(riga, SPUNTA));
    }

    List<Integer> Spuntate() {
        return IntStream.range(0, modello.getRowCount()).filter(this::Spuntata).boxed().toList();
    }

    BigDecimal Euro(int riga) {
        return (BigDecimal) modello.getValueAt(riga, euro);
    }

    /** Chiude una cella in modifica prendendo quello che c'è scritto. @return {@code false} se non è un importo */
    boolean Ferma() {
        return !isEditing() || getCellEditor().stopCellEditing();
    }

    /** La cella è rimasta aperta perché l'utente ha rinunciato a dire che numero è, non perché il testo non si capisce. */
    boolean InDubbio() {
        return isEditing() && getEditorComponent() instanceof JTextField c && FormatoNumeri.Dubbio(c.getText());
    }

    private static final class Spunta extends JCheckBox implements TableCellRenderer {
        private static final long serialVersionUID = 1L;

        Spunta() {
            setHorizontalAlignment(SwingConstants.CENTER);
            setOpaque(true);
        }

        @Override
        public Component getTableCellRendererComponent(JTable t, Object valore, boolean scelta, boolean fuoco, int riga, int colonna) {
            setSelected(Boolean.TRUE.equals(valore));
            setBackground(scelta ? t.getSelectionBackground() : SchedaUI.SfondoRiga(riga));
            return this;
        }
    }

    /** Non si esce da un numero che non si capisce: resta lì, con il bordo rosso. */
    private static final class Importo extends DefaultCellEditor {
        private static final long serialVersionUID = 1L;
        private BigDecimal letto;
        private boolean chiedo;

        Importo() {
            super(new JTextField());
            setClickCountToStart(1);
        }

        @Override
        public Component getTableCellEditorComponent(JTable t, Object valore, boolean scelta, int riga, int colonna) {
            JTextField c = (JTextField) getComponent();
            c.setText(valore instanceof BigDecimal b ? FormatoNumeri.PerCampo(b) : "");
            c.setFont(t.getFont());
            c.setHorizontalAlignment(SwingConstants.RIGHT);
            c.setBorder(BorderFactory.createLineBorder(Interruttore.Blu()));
            javax.swing.SwingUtilities.invokeLater(c::selectAll);
            return c;
        }

        @Override
        public boolean stopCellEditing() {
            //mentre la domanda è aperta la tabella può richiedere di chiudere la cella
            if (chiedo) return false;
            chiedo = true;
            try {
                if (NumeroDubbio.Chiarisci((JTextField) getComponent(), true, getComponent()) == NumeroDubbio.Esito.ANNULLATO) return false;
            } finally {
                chiedo = false;
            }
            String scritto = ((JTextField) getComponent()).getText();
            letto = Principale_FallimentiVista.Importo(scritto);
            if (letto == null && !scritto.isBlank()) {
                ((JTextField) getComponent()).setBorder(BorderFactory.createLineBorder(Principale_GiacenzeaData_Maschera.Rosso(), 2));
                return false;
            }
            fireEditingStopped();
            return true;
        }

        @Override
        public Object getCellEditorValue() {
            return letto;
        }
    }
}
