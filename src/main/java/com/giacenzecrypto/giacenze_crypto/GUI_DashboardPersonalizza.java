package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.AbstractTableModel;

/**
 * Dialogo (senza {@code .form}) di <i>Personalizza</i> della Dashboard: due elenchi, i riquadri e la tabella con i grafici, ognuno con la
 * casella per mostrarlo e i pulsanti per spostarlo. Non salva nulla: alla conferma {@link #Riquadri()} e {@link #Grafici()} danno la
 * scelta, all'annullamento {@code null}, e la Dashboard la salva e la applica.
 */
final class GUI_DashboardPersonalizza extends JDialog {

    private final Elenco<Principale_DashboardLayout.Riquadro> riquadri;
    private final Elenco<Principale_DashboardLayout.Grafico> grafici;
    private List<Principale_DashboardLayout.Voce<Principale_DashboardLayout.Riquadro>> sceltaRiquadri;
    private List<Principale_DashboardLayout.Voce<Principale_DashboardLayout.Grafico>> sceltaGrafici;

    GUI_DashboardPersonalizza(Window owner, List<Principale_DashboardLayout.Voce<Principale_DashboardLayout.Riquadro>> attualiRiquadri,
            List<Principale_DashboardLayout.Voce<Principale_DashboardLayout.Grafico>> attualiGrafici) {
        super(owner, "Personalizza la Dashboard", ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        riquadri = new Elenco<>(attualiRiquadri, q -> q.nome);
        grafici = new Elenco<>(attualiGrafici, g -> g.nome);

        JPanel testa = new JPanel(new BorderLayout());
        testa.add(GUI_Dashboard.TestoACapo("Spunta gli elementi da mostrare.\n"
                + "Per cambiare l'ordine seleziona una riga e usa Su e Giù.\n"
                + "La tabella e i grafici vanno a coppie su ogni riga, nell'ordine dell'elenco."), BorderLayout.CENTER);
        testa.setBorder(BorderFactory.createEmptyBorder(12, 12, 8, 12));

        JPanel elenchi = new JPanel(new GridLayout(1, 2, 16, 0));
        elenchi.add(Pannello("Riquadri dell'anno", riquadri));
        elenchi.add(Pannello("Tabella e grafici", grafici));
        elenchi.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));

        JButton ripristina = new JButton("Ripristina predefinito");
        Icone.Imposta(ripristina, "Ripristina");
        ripristina.setToolTipText("Tutti gli elementi visibili, nell'ordine iniziale (si salva con Applica)");
        ripristina.addActionListener(e -> {
            riquadri.Imposta(Principale_DashboardLayout.Predefinito(Principale_DashboardLayout.Riquadro.class));
            grafici.Imposta(Principale_DashboardLayout.Predefinito(Principale_DashboardLayout.Grafico.class));
        });
        JButton annulla = new JButton("Annulla");
        Icone.Imposta(annulla, "Annulla");
        annulla.addActionListener(e -> dispose());
        JButton applica = new JButton("Applica");
        Icone.Imposta(applica, "Salva");
        applica.addActionListener(e -> {
            sceltaRiquadri = riquadri.Voci();
            sceltaGrafici = grafici.Voci();
            dispose();
        });
        JPanel sinistra = new JPanel(new FlowLayout(FlowLayout.LEFT));
        sinistra.add(ripristina);
        JPanel destra = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        destra.add(annulla);
        destra.add(applica);
        JPanel sud = new JPanel(new BorderLayout());
        sud.add(sinistra, BorderLayout.WEST);
        sud.add(destra, BorderLayout.EAST);
        sud.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JPanel contenuto = new JPanel(new BorderLayout());
        contenuto.add(testa, BorderLayout.NORTH);
        contenuto.add(elenchi, BorderLayout.CENTER);
        contenuto.add(sud, BorderLayout.SOUTH);
        setContentPane(contenuto);
        getRootPane().setDefaultButton(applica);
        setMinimumSize(new Dimension(640, 420));
        pack();
        setSize(Math.max(getWidth(), 820), Math.min(Math.max(getHeight(), 560), 700));
        setLocationRelativeTo(owner);
    }

    /** I riquadri scelti, {@code null} se il dialogo è stato annullato. */
    List<Principale_DashboardLayout.Voce<Principale_DashboardLayout.Riquadro>> Riquadri() {
        return sceltaRiquadri;
    }

    /** La tabella e i grafici scelti, {@code null} se il dialogo è stato annullato. */
    List<Principale_DashboardLayout.Voce<Principale_DashboardLayout.Grafico>> Grafici() {
        return sceltaGrafici;
    }

    private static JPanel Pannello(String titolo, Elenco<?> elenco) {
        JLabel t = new JLabel(titolo);
        t.setFont(t.getFont().deriveFont(java.awt.Font.BOLD));
        JButton su = new JButton("Su");
        Icone.Imposta(su, "FrecciaSu");
        su.setToolTipText("Sposta prima l'elemento selezionato");
        su.addActionListener(e -> elenco.Sposta(-1));
        JButton giu = new JButton("Giù");
        Icone.Imposta(giu, "FrecciaGiu");
        giu.setToolTipText("Sposta dopo l'elemento selezionato");
        giu.addActionListener(e -> elenco.Sposta(1));
        JPanel pulsanti = new JPanel();
        pulsanti.setLayout(new BoxLayout(pulsanti, BoxLayout.Y_AXIS));
        Dimension misura = new Dimension(Math.max(su.getPreferredSize().width, giu.getPreferredSize().width) + 16, su.getPreferredSize().height);
        for (JButton b : new JButton[] {su, giu}) {
            b.setMaximumSize(misura);
            b.setPreferredSize(misura);
            pulsanti.add(b);
            pulsanti.add(Box.createVerticalStrut(6));
        }
        JPanel p = new JPanel(new BorderLayout(8, 6));
        p.add(t, BorderLayout.NORTH);
        p.add(new JScrollPane(elenco.tabella), BorderLayout.CENTER);
        p.add(pulsanti, BorderLayout.EAST);
        return p;
    }

    /** Un elenco con la casella «Mostra» e il nome, che si riordina con Su e Giù. */
    private static final class Elenco<E extends Enum<E>> extends AbstractTableModel {
        private final List<Principale_DashboardLayout.Voce<E>> voci = new ArrayList<>();
        private final java.util.function.Function<E, String> nome;
        final JTable tabella;

        Elenco(List<Principale_DashboardLayout.Voce<E>> iniziali, java.util.function.Function<E, String> nome) {
            this.nome = nome;
            voci.addAll(iniziali);
            tabella = new JTable(this);
            tabella.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            tabella.getTableHeader().setReorderingAllowed(false);
            tabella.getColumnModel().getColumn(0).setMaxWidth(70);
            tabella.getColumnModel().getColumn(0).setPreferredWidth(60);
            tabella.setRowHeight(Math.max(tabella.getRowHeight(), 24));
            tabella.setPreferredScrollableViewportSize(new Dimension(300, 24 * 10));
        }

        void Imposta(List<Principale_DashboardLayout.Voce<E>> nuove) {
            voci.clear();
            voci.addAll(nuove);
            fireTableDataChanged();
        }

        List<Principale_DashboardLayout.Voce<E>> Voci() {
            if (tabella.isEditing()) tabella.getCellEditor().stopCellEditing();
            return List.copyOf(voci);
        }

        void Sposta(int verso) {
            int i = tabella.getSelectedRow();
            int j = i + verso;
            if (i < 0 || j < 0 || j >= voci.size()) return;
            java.util.Collections.swap(voci, i, j);
            fireTableDataChanged();
            tabella.setRowSelectionInterval(j, j);
            tabella.scrollRectToVisible(tabella.getCellRect(j, 0, true));
        }

        @Override
        public int getRowCount() {
            return voci.size();
        }

        @Override
        public int getColumnCount() {
            return 2;
        }

        @Override
        public String getColumnName(int c) {
            return c == 0 ? "Mostra" : "Elemento";
        }

        @Override
        public Class<?> getColumnClass(int c) {
            return c == 0 ? Boolean.class : String.class;
        }

        @Override
        public boolean isCellEditable(int r, int c) {
            return c == 0;
        }

        @Override
        public Object getValueAt(int r, int c) {
            Principale_DashboardLayout.Voce<E> v = voci.get(r);
            return c == 0 ? v.visibile() : nome.apply(v.elemento());
        }

        @Override
        public void setValueAt(Object valore, int r, int c) {
            if (c != 0) return;
            Principale_DashboardLayout.Voce<E> v = voci.get(r);
            voci.set(r, new Principale_DashboardLayout.Voce<>(v.elemento(), Boolean.TRUE.equals(valore)));
            fireTableRowsUpdated(r, r);
        }
    }
}
