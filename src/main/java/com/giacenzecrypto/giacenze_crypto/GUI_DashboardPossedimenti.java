package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.math.BigDecimal;
import javax.swing.BorderFactory;
import javax.swing.JButton;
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
 * L'elenco completo dei possedimenti a fine periodo, aperto con un clic sul grafico a torta della Dashboard
 * ({@link GUI_DashboardTorta}): una riga per moneta con quantità, valore e quota, anche per le monete che nella torta sono finite in
 * <i>Altri</i>. È la vista a tabella del grafico e somma allo stesso totale (le righe sono le posizioni della torta). Dialogo a codice,
 * senza {@code .form}, sola lettura.
 */
final class GUI_DashboardPossedimenti extends JDialog {

    private static final int COL_QUANTITA = 1;

    /**
     * Mostra la finestra (modale).
     *
     * @param data la data di fine periodo già scritta ({@code dd/MM/yyyy}), per il titolo
     * @param daSelezionare la moneta da evidenziare (quella su cui si è fatto clic), {@code null} per nessuna
     */
    static void Mostra(Window owner, String data, Principale_Dashboard.Composizione composizione, String daSelezionare) {
        new GUI_DashboardPossedimenti(owner, data, composizione, daSelezionare).setVisible(true);
    }

    private GUI_DashboardPossedimenti(Window owner, String data, Principale_Dashboard.Composizione composizione, String daSelezionare) {
        super(owner, "Possedimenti cripto al " + data, ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        String testoSenzaPrezzo = composizione.senzaPrezzo().isEmpty() ? ""
                : "\nPrezzo non trovato per " + composizione.senzaPrezzo().size() + (composizione.senzaPrezzo().size() == 1 ? " moneta: " : " monete: ")
                + String.join(", ", composizione.senzaPrezzo()) + ".\nIl loro valore non è nel totale e non è nella torta.";
        JTextArea testo = GUI_Dashboard.TestoACapo("Ciò che si possiede alla data, a prezzi di mercato o personalizzati, con tutti i wallet insieme.\n"
                + "È la stessa somma del riquadro Valore a fine anno.\nClic sull'intestazione per ordinare." + testoSenzaPrezzo);
        testo.setBorder(BorderFactory.createEmptyBorder(10, 10, 6, 10));

        BigDecimal totale = composizione.Totale();
        DefaultTableModel modello = new DefaultTableModel(new Object[] {"Moneta", "Quantità", "Valore (euro)", "Quota (%)"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }

            @Override
            public Class<?> getColumnClass(int c) {
                return c == 0 ? String.class : BigDecimal.class;
            }
        };
        for (Principale_Dashboard.Posizione p : composizione.posizioni()) {
            modello.addRow(new Object[] {p.moneta(), p.quantita(), p.valore(), Principale_Dashboard.Quota(p.valore(), totale)});
        }
        JTable tabella = new JTable(modello);
        tabella.setRowSorter(new TableRowSorter<>(modello));
        tabella.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabella.setRowHeight(tabella.getRowHeight() + 4);
        tabella.setFillsViewportHeight(true);
        tabella.getTableHeader().setReorderingAllowed(false);
        Tabelle.Tabelle_ApplicaHeaderBoldCentrato(tabella);
        Tabelle.ColoraTabellaSemplice(tabella);
        TableCellRenderer base = tabella.getDefaultRenderer(Object.class);
        tabella.setDefaultRenderer(BigDecimal.class, (tb, valore, sel, fuoco, riga, col) -> {
            String scritto = "";
            if (valore instanceof BigDecimal b) {
                int m = tb.convertColumnIndexToModel(col);
                //Valore e quota in due decimali, la quantità con tutte le sue cifre
                scritto = m == COL_QUANTITA ? Principale_Dashboard.Quantita(b) : Funzioni.formattaBigDecimal(b, true);
            }
            Component c = base.getTableCellRendererComponent(tb, scritto, sel, fuoco, riga, col);
            if (c instanceof JLabel l) l.setHorizontalAlignment(SwingConstants.RIGHT);
            return c;
        });
        tabella.setDefaultRenderer(String.class, (tb, valore, sel, fuoco, riga, col) -> {
            Component c = base.getTableCellRendererComponent(tb, valore, sel, fuoco, riga, col);
            if (c instanceof JLabel l) l.setHorizontalAlignment(SwingConstants.LEADING);
            return c;
        });
        int[] larghezze = {200, 200, 150, 100};
        for (int c = 0; c < larghezze.length; c++) tabella.getColumnModel().getColumn(c).setPreferredWidth(larghezze[c]);
        if (daSelezionare != null) {
            for (int i = 0; i < modello.getRowCount(); i++) {
                if (daSelezionare.equals(modello.getValueAt(i, 0))) {
                    int vista = tabella.convertRowIndexToView(i);
                    tabella.setRowSelectionInterval(vista, vista);
                    tabella.scrollRectToVisible(tabella.getCellRect(vista, 0, true));
                    break;
                }
            }
        }

        JLabel somma = new JLabel(composizione.posizioni().size() + (composizione.posizioni().size() == 1 ? " moneta" : " monete")
                + ", totale " + Principale_Dashboard.Euro(totale));
        somma.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
        JButton chiudi = new JButton("Chiudi");
        Icone.Imposta(chiudi, "Annulla");
        chiudi.addActionListener(e -> dispose());
        JPanel pulsanti = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        pulsanti.add(chiudi);
        JPanel sotto = new JPanel(new BorderLayout());
        sotto.add(somma, BorderLayout.WEST);
        sotto.add(pulsanti, BorderLayout.EAST);

        JScrollPane scorri = new JScrollPane(tabella);
        scorri.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10), scorri.getBorder()));
        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(testo, BorderLayout.NORTH);
        getContentPane().add(scorri, BorderLayout.CENTER);
        getContentPane().add(sotto, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(chiudi);
        getRootPane().registerKeyboardAction(e -> dispose(), javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0),
                javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
        pack();
        setSize(new Dimension(Math.max(getWidth(), 700), Math.min(Math.max(getHeight(), 420), 640)));
        setLocationRelativeTo(owner);
    }
}
