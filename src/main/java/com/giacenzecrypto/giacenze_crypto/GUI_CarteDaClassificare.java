package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.math.BigDecimal;
import java.util.List;
import java.util.function.BiConsumer;
import javax.swing.BorderFactory;
import javax.swing.DefaultCellEditor;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableRowSorter;

/**
 * Gli esercenti delle spese con carta che nessuna regola riconosce, dal più costoso ({@link Principale_CarteCategorie#DaClassificare}), con
 * la categoria da scegliere nella colonna a destra. Dialogo a codice, senza {@code .form}. Ogni scelta si salva subito (chi la riceve è
 * {@link GUI_Carte#CambiaCategoria}): una riga classificata resta nell'elenco con la sua categoria fino alla prossima apertura.
 */
final class GUI_CarteDaClassificare extends JDialog {

    private static final int COLONNA_CATEGORIA = 3;

    static void Mostra(Window owner, List<Principale_CarteCategorie.DaClassificare> righe, List<String> categorie,
            BiConsumer<String, String> scelta) {
        new GUI_CarteDaClassificare(owner, righe, categorie, scelta).setVisible(true);
    }

    private GUI_CarteDaClassificare(Window owner, List<Principale_CarteCategorie.DaClassificare> righe, List<String> categorie,
            BiConsumer<String, String> scelta) {
        super(owner, "Spese con carta da classificare", ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JTextArea testo = new JTextArea(righe.isEmpty()
                ? "Tutte le spese delle carte e del periodo scelti hanno una categoria."
                : "Gli esercenti a cui nessuna regola dà una categoria, dal più costoso. Scegli la categoria nella colonna a destra, o "
                + "creane una nuova con il pulsante «Nuova categoria»: vale per tutti i movimenti dell'esercente, rimborsi compresi, e si salva subito. Le spese delle "
                + "carte che spendono cripto senza il nome dell'esercente si classificano una per una. Le categorie sono informative e "
                + "non entrano in nessun calcolo.");
        testo.setEditable(false);
        testo.setLineWrap(true);
        testo.setWrapStyleWord(true);
        testo.setOpaque(false);
        testo.setBorder(BorderFactory.createEmptyBorder(10, 10, 6, 10));

        JComboBox<String> scelte = new JComboBox<>(categorie.toArray(new String[0]));
        scelte.insertItemAt(Principale_CarteCategorie.DA_CLASSIFICARE, 0);
        scelte.setEditable(true);

        DefaultTableModel modello = new DefaultTableModel(new Object[0][0], new Object[]{"Esercente", "Movimenti", "Uscita (euro)", "Categoria"}) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return c == COLONNA_CATEGORIA;
            }

            @Override
            public Class<?> getColumnClass(int c) {
                return c == 1 ? Integer.class : c == 2 ? BigDecimal.class : Object.class;
            }

            @Override
            public void setValueAt(Object valore, int r, int c) {
                String prima = String.valueOf(getValueAt(r, c));
                super.setValueAt(valore, r, c);
                String nuova = valore == null ? "" : valore.toString().trim();
                if (c == COLONNA_CATEGORIA && !nuova.equals(prima.trim())) {
                    AggiungiAllElenco(scelte, nuova);
                    scelta.accept(righe.get(r).chiave(), nuova.isEmpty() ? null : nuova);
                }
            }
        };
        for (Principale_CarteCategorie.DaClassificare d : righe) {
            modello.addRow(new Object[]{d.esercente(), d.movimenti(), d.uscita(), Principale_CarteCategorie.DA_CLASSIFICARE});
        }
        JTable tabella = new JTable(modello);
        tabella.setRowSorter(new TableRowSorter<>(modello));
        tabella.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabella.setRowHeight(tabella.getRowHeight() + 4);
        tabella.getColumnModel().getColumn(COLONNA_CATEGORIA).setCellEditor(new DefaultCellEditor(scelte));
        int[] larghezze = {420, 90, 120, 280};
        for (int c = 0; c < larghezze.length; c++) tabella.getColumnModel().getColumn(c).setPreferredWidth(larghezze[c]);
        tabella.putClientProperty("ColonneSenzaSomma", java.util.Set.of(0, COLONNA_CATEGORIA));
        Tabelle.Tabelle_InizializzaHeader(tabella);
        Tabelle.ColoraTabellaSemplice(tabella);
        TableCellRenderer base = tabella.getDefaultRenderer(Object.class);
        TableCellRenderer celle = (tb, valore, sel, fuoco, riga, col) -> {
            boolean numero = valore instanceof BigDecimal || valore instanceof Integer;
            Object mostrato = valore instanceof BigDecimal b ? Funzioni.formattaBigDecimal(b, true) : valore;
            Component c = base.getTableCellRendererComponent(tb, mostrato, sel, fuoco, riga, col);
            if (c instanceof JLabel l) {
                l.setHorizontalAlignment(numero ? SwingConstants.RIGHT : SwingConstants.LEADING);
                if (!sel) {
                    boolean daFare = Principale_CarteCategorie.DA_CLASSIFICARE.equals(valore);
                    l.setForeground(daFare ? Tabelle.rosso : tb.getForeground());
                }
            }
            return c;
        };
        tabella.setDefaultRenderer(Object.class, celle);
        tabella.setDefaultRenderer(BigDecimal.class, celle);
        tabella.setDefaultRenderer(Integer.class, celle);
        Tabelle.Tabelle_getSommeColonne(tabella);

        JButton nuova = new JButton("Nuova categoria");
        Icone.Imposta(nuova, "Nuovo");
        nuova.setToolTipText("<html>Crea una categoria che non è nell'elenco.<br>Se una riga è selezionata, la categoria le viene assegnata subito.</html>");
        nuova.addActionListener(e -> {
            if (tabella.isEditing()) tabella.getCellEditor().stopCellEditing();
            String nome = Dialoghi.showInputDialog(this, "Nome della nuova categoria", "Nuova categoria",
                    javax.swing.JOptionPane.PLAIN_MESSAGE);
            if (nome == null || nome.isBlank()) return;
            nome = nome.trim();
            if (Principale_CarteCategorie.DA_CLASSIFICARE.equalsIgnoreCase(nome)) return;
            AggiungiAllElenco(scelte, nome);
            int vista = tabella.getSelectedRow();
            if (vista >= 0) {
                //Dal model: con l'ordine cambiato la riga della vista non è quella del model. setValueAt salva la scelta
                modello.setValueAt(nome, tabella.convertRowIndexToModel(vista), COLONNA_CATEGORIA);
            }
        });

        JButton chiudi = new JButton("Chiudi");
        Icone.Imposta(chiudi, "Annulla");
        chiudi.addActionListener(e -> {
            if (tabella.isEditing()) tabella.getCellEditor().stopCellEditing();
            dispose();
        });
        JPanel sotto = new JPanel(new BorderLayout());
        JLabel conta = new JLabel(righe.size() + (righe.size() == 1 ? " voce da classificare" : " voci da classificare"));
        conta.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
        sotto.add(conta, BorderLayout.WEST);
        JPanel pulsanti = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        pulsanti.add(nuova);
        pulsanti.add(chiudi);
        sotto.add(pulsanti, BorderLayout.EAST);

        JScrollPane scorri = new JScrollPane(tabella);
        scorri.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10), scorri.getBorder()));
        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(testo, BorderLayout.NORTH);
        getContentPane().add(scorri, BorderLayout.CENTER);
        getContentPane().add(sotto, BorderLayout.SOUTH);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosed(java.awt.event.WindowEvent e) {
                Tabelle.Tabelle_Rilascia(tabella);
            }
        });
        getRootPane().registerKeyboardAction(e -> dispose(), javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0),
                javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
        setPreferredSize(new Dimension(1000, 560));
        pack();
        setLocationRelativeTo(owner);
    }

    /** Mette la categoria nell'elenco a tendina se non c'è già (senza badare alle maiuscole), così le successive righe la trovano. */
    private static void AggiungiAllElenco(JComboBox<String> elenco, String nome) {
        if (nome == null || nome.isBlank()) return;
        for (int i = 0; i < elenco.getItemCount(); i++) {
            if (nome.equalsIgnoreCase(elenco.getItemAt(i))) return;
        }
        elenco.addItem(nome);
    }
}
