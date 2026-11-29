package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.RowFilter;
import javax.swing.RowSorter;
import javax.swing.SortOrder;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableRowSorter;

/**
 * La scheda <i>Carte</i>: le spese di tutte le carte in un elenco solo, con i totali per carta, anno e mese.
 *
 * <p>Costruita a codice (niente {@code .form}) e aggiunta a {@code Principale.CDC} dopo {@code initComponents()}, come
 * {@link GUI_Dashboard}. Non legge niente da sé: {@code Principale} le passa le righe già preparate da
 * {@link Principale_Carte} con {@link #Imposta}, e lei filtra e somma quelle che ha. È <b>informativa</b>: il testo in testa
 * lo dice. I colori vengono da {@code UIManager} e da {@link Tabelle}, quindi seguono qualunque tema.</p>
 */
final class GUI_Carte extends JPanel {

    private static final String TUTTE = "Tutte le carte";
    private static final String TUTTI_GLI_ANNI = "Tutti gli anni";

    private static final String[] INTESTAZIONI_RIEPILOGO = {"Periodo", "Movimenti", "Spese", "Rimborsi", "Contanti", "Commissioni",
        "Uscita netta", "Ricariche", "Altro"};
    private static final String[] INTESTAZIONI_MOVIMENTI = {"Data", "Carta", "Tipo", "Descrizione", "Importo", "Dettaglio"};
    private static final int COLONNA_IMPORTO = 4;

    private final Runnable aggiorna;
    private final JComboBox<String> comboCarta = new JComboBox<>();
    private final JComboBox<String> comboAnno = new JComboBox<>();
    private final JTextField cerca = new JTextField(18);
    private final JLabel avviso = new JLabel(" ");
    private final JLabel nota = new JLabel(" ");
    private final JLabel totaleVisibile = new JLabel(" ");
    private final JPanel schede = new JPanel(new GridLayout(1, 0, 12, 0));
    private final DefaultTableModel modelloRiepilogo = new DefaultTableModel(INTESTAZIONI_RIEPILOGO, 0) {
        @Override
        public boolean isCellEditable(int riga, int colonna) {
            return false;
        }

        @Override
        public Class<?> getColumnClass(int colonna) {
            return colonna >= 2 ? BigDecimal.class : colonna == 1 ? Integer.class : Object.class;
        }
    };
    private final DefaultTableModel modelloMovimenti = new DefaultTableModel(INTESTAZIONI_MOVIMENTI, 0) {
        @Override
        public boolean isCellEditable(int riga, int colonna) {
            return false;
        }

        @Override
        public Class<?> getColumnClass(int colonna) {
            return colonna == COLONNA_IMPORTO ? BigDecimal.class : Object.class;
        }
    };
    private final JTable tabellaRiepilogo = new JTable(modelloRiepilogo);
    private final JTable tabellaMovimenti = new JTable(modelloMovimenti);

    private List<Principale_Carte.Voce> voci = new ArrayList<>();
    private boolean impostando;

    /** @param aggiorna eseguita dal pulsante <i>Aggiorna</i> (rilegge i movimenti e i file della carta Crypto.com) */
    GUI_Carte(Runnable aggiorna) {
        super(new BorderLayout(0, 8));
        this.aggiorna = aggiorna;
        Costruisci();
    }

    private void Costruisci() {
        setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));

        JLabel titolo = new JLabel("Carte");
        titolo.setFont(titolo.getFont().deriveFont(Font.BOLD, titolo.getFont().getSize2D() * 1.7f));
        JLabel spiegazione = new JLabel("<html><body style='width:880px'>Le spese di tutte le carte in un elenco solo. "
                + "È un quadro informativo: non entra nei calcoli delle plusvalenze né nelle dichiarazioni. "
                + "La carta Crypto.com è una prepagata in euro e si legge dal suo file CSV: le sue spese non compaiono nel "
                + "«Cashout e spese» della Dashboard, perché quegli euro erano già usciti dal registro delle cripto. "
                + "Le altre carte spendono cripto e si leggono dai movimenti classificati come spesa con carta.</body></html>");
        avviso.setForeground(Tabelle.rosso);
        nota.setForeground(UIManager.getColor("Label.disabledForeground"));

        comboCarta.addActionListener(e -> {
            if (!impostando) Ricalcola();
        });
        comboAnno.addActionListener(e -> {
            if (!impostando) Ricalcola();
        });
        cerca.setToolTipText("Cerca nella descrizione, nel tipo e nel dettaglio");
        cerca.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                ApplicaRicerca();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                ApplicaRicerca();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                ApplicaRicerca();
            }
        });
        JButton bottoneAggiorna = new JButton("Aggiorna");
        bottoneAggiorna.addActionListener(e -> aggiorna.run());

        JPanel filtri = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 0));
        filtri.add(new JLabel("Carta"));
        filtri.add(comboCarta);
        filtri.add(new JLabel("Anno"));
        filtri.add(comboAnno);
        filtri.add(new JLabel("Cerca"));
        filtri.add(cerca);
        filtri.add(bottoneAggiorna);

        JPanel testo = new JPanel(new BorderLayout(0, 4));
        testo.add(titolo, BorderLayout.NORTH);
        testo.add(spiegazione, BorderLayout.CENTER);
        JPanel sotto = new JPanel(new BorderLayout(0, 4));
        sotto.add(avviso, BorderLayout.NORTH);
        sotto.add(nota, BorderLayout.CENTER);
        sotto.add(filtri, BorderLayout.SOUTH);
        testo.add(sotto, BorderLayout.SOUTH);
        add(testo, BorderLayout.NORTH);

        Tabelle.Tabelle_ApplicaHeaderBoldCentrato(tabellaRiepilogo);
        Tabelle.Tabelle_ApplicaHeaderBoldCentrato(tabellaMovimenti);
        tabellaMovimenti.getColumnModel().getColumn(0).setPreferredWidth(130);
        tabellaMovimenti.getColumnModel().getColumn(1).setPreferredWidth(90);
        tabellaMovimenti.getColumnModel().getColumn(2).setPreferredWidth(130);
        tabellaMovimenti.getColumnModel().getColumn(3).setPreferredWidth(280);
        tabellaMovimenti.getColumnModel().getColumn(4).setPreferredWidth(90);
        tabellaMovimenti.getColumnModel().getColumn(5).setPreferredWidth(420);
        ColoraTabelle();

        JPanel alto = new JPanel(new BorderLayout(0, 8));
        alto.add(schede, BorderLayout.NORTH);
        alto.add(new JScrollPane(tabellaRiepilogo), BorderLayout.CENTER);

        JPanel basso = new JPanel(new BorderLayout(0, 4));
        basso.add(new JScrollPane(tabellaMovimenti), BorderLayout.CENTER);
        totaleVisibile.setBorder(BorderFactory.createEmptyBorder(2, 4, 0, 4));
        basso.add(totaleVisibile, BorderLayout.SOUTH);

        JSplitPane divisore = new JSplitPane(JSplitPane.VERTICAL_SPLIT, alto, basso);
        divisore.setResizeWeight(0.35);
        divisore.setContinuousLayout(true);
        add(divisore, BorderLayout.CENTER);
    }

    /** Righe alternate come le altre tabelle, e gli importi con due decimali allineati a destra. */
    private void ColoraTabelle() {
        for (JTable t : new JTable[]{tabellaRiepilogo, tabellaMovimenti}) {
            Tabelle.ColoraTabellaSemplice(t);
            //Un solo componente disegna tutte le colonne: l'allineamento va reimpostato a ogni cella
            TableCellRenderer base = t.getDefaultRenderer(Object.class);
            TableCellRenderer celle = (tab, valore, sel, fuoco, riga, col) -> {
                boolean importo = valore instanceof BigDecimal;
                Object mostrato = importo ? Funzioni.formattaBigDecimal((BigDecimal) valore, true) : valore;
                Component c = base.getTableCellRendererComponent(tab, mostrato, sel, fuoco, riga, col);
                if (c instanceof JLabel l) {
                    l.setHorizontalAlignment(importo || valore instanceof Integer ? SwingConstants.RIGHT : SwingConstants.LEADING);
                }
                return c;
            };
            t.setDefaultRenderer(Object.class, celle);
            t.setDefaultRenderer(BigDecimal.class, celle);
            t.setDefaultRenderer(Integer.class, celle);
        }
    }

    /**
     * Mostra le righe e ricostruisce i filtri tenendo, se ci sono ancora, la carta e l'anno già scelti.
     *
     * @param nuove le righe di tutte le carte
     * @param testoAvviso un avviso da mostrare in rosso, {@code null} se non c'è
     * @param testoNota una nota in grigio (per esempio le righe del CSV senza importo in euro), {@code null} se non c'è
     */
    void Imposta(List<Principale_Carte.Voce> nuove, String testoAvviso, String testoNota) {
        voci = new ArrayList<>(nuove);
        String cartaScelta = CartaScelta();
        int annoScelto = AnnoScelto();
        impostando = true;
        try {
            comboCarta.removeAllItems();
            comboCarta.addItem(TUTTE);
            for (String c : Principale_Carte.Carte(voci)) comboCarta.addItem(c);
            if (cartaScelta != null) comboCarta.setSelectedItem(cartaScelta);
            comboAnno.removeAllItems();
            comboAnno.addItem(TUTTI_GLI_ANNI);
            for (Integer a : Principale_Carte.Anni(voci)) comboAnno.addItem(Integer.toString(a));
            if (annoScelto != 0) comboAnno.setSelectedItem(Integer.toString(annoScelto));
        } finally {
            impostando = false;
        }
        avviso.setText(testoAvviso == null ? " " : testoAvviso);
        nota.setText(testoNota == null ? " " : testoNota);
        Ricalcola();
    }

    /** @return la carta scelta, {@code null} per tutte */
    String CartaScelta() {
        Object o = comboCarta.getSelectedItem();
        return o == null || TUTTE.equals(o) ? null : o.toString();
    }

    /** @return l'anno scelto, 0 per tutti */
    int AnnoScelto() {
        Object o = comboAnno.getSelectedItem();
        if (o == null || TUTTI_GLI_ANNI.equals(o)) return 0;
        try {
            return Integer.parseInt(o.toString());
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private void Ricalcola() {
        List<Principale_Carte.Voce> scelte = Principale_Carte.Filtra(voci, CartaScelta(), AnnoScelto());
        Principale_Carte.Totali totali = Principale_Carte.Somma(scelte);

        schede.removeAll();
        schede.add(Scheda("Uscita netta", Principale_Dashboard.Euro(totali.UscitaNetta()),
                "dopo aver tolto i rimborsi"));
        schede.add(Scheda("Spese", Principale_Dashboard.Euro(totali.spese()), totali.numeroSpese() + " movimenti"));
        schede.add(Scheda("Rimborsi", Principale_Dashboard.Euro(totali.rimborsi()), "al netto di quelli annullati"));
        schede.add(Scheda("Contanti e commissioni", Principale_Dashboard.Euro(totali.contanti().add(totali.commissioni())),
                "bancomat e relative commissioni"));
        schede.add(Scheda("Ricariche", Principale_Dashboard.Euro(totali.ricariche()), "solo carte prepagate in euro"));
        schede.revalidate();
        schede.repaint();

        Tabelle.Funzioni_PulisciTabella(modelloRiepilogo);
        boolean perMese = AnnoScelto() != 0;
        for (Map.Entry<String, Principale_Carte.Totali> e : Principale_Carte.Raggruppa(scelte, perMese).entrySet()) {
            modelloRiepilogo.addRow(RigaRiepilogo(e.getKey(), e.getValue()));
        }
        modelloRiepilogo.addRow(RigaRiepilogo("Totale", totali));

        //Senza ordinamento durante il riempimento: con il sorter attivo ogni riga aggiunta rifarebbe l'ordine di tutte
        tabellaMovimenti.setRowSorter(null);
        Tabelle.Funzioni_PulisciTabella(modelloMovimenti);
        for (Principale_Carte.Voce v : scelte) {
            modelloMovimenti.addRow(new Object[]{v.data(), v.carta(), v.tipo().Etichetta(), v.descrizione(), v.importo(), v.dettaglio()});
        }
        TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(modelloMovimenti);
        sorter.setSortKeys(List.of(new RowSorter.SortKey(0, SortOrder.DESCENDING)));
        sorter.addRowSorterListener(e -> AggiornaTotaleVisibile());
        tabellaMovimenti.setRowSorter(sorter);
        ApplicaRicerca();
    }

    private static Object[] RigaRiepilogo(String periodo, Principale_Carte.Totali t) {
        return new Object[]{periodo, t.numeroVoci(), t.spese(), t.rimborsi(), t.contanti(), t.commissioni(), t.UscitaNetta(),
            t.ricariche(), t.altro()};
    }

    private JPanel Scheda(String titolo, String valore, String sottotitolo) {
        JPanel p = new JPanel(new BorderLayout(0, 2));
        Color bordo = UIManager.getColor("Component.borderColor");
        if (bordo == null) bordo = UIManager.getColor("Separator.foreground");
        p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(bordo == null ? Color.GRAY : bordo),
                BorderFactory.createEmptyBorder(8, 10, 8, 10)));
        JLabel t = new JLabel(titolo);
        t.setForeground(UIManager.getColor("Label.disabledForeground"));
        JLabel v = new JLabel(valore);
        v.setFont(v.getFont().deriveFont(Font.BOLD, v.getFont().getSize2D() * 1.5f));
        JLabel s = new JLabel(sottotitolo);
        s.setForeground(UIManager.getColor("Label.disabledForeground"));
        p.add(t, BorderLayout.NORTH);
        p.add(v, BorderLayout.CENTER);
        p.add(s, BorderLayout.SOUTH);
        return p;
    }

    @SuppressWarnings("unchecked")
    private void ApplicaRicerca() {
        if (!(tabellaMovimenti.getRowSorter() instanceof TableRowSorter)) return;
        TableRowSorter<DefaultTableModel> sorter = (TableRowSorter<DefaultTableModel>) tabellaMovimenti.getRowSorter();
        String testo = cerca.getText() == null ? "" : cerca.getText().trim();
        sorter.setRowFilter(testo.isEmpty() ? null : RowFilter.regexFilter("(?i)" + Pattern.quote(testo), 2, 3, 5));
        AggiornaTotaleVisibile();
    }

    /** La somma con il segno delle righe che si vedono: con una ricerca («Amazon») dice quanto si è speso lì. */
    private void AggiornaTotaleVisibile() {
        BigDecimal somma = BigDecimal.ZERO;
        int n = tabellaMovimenti.getRowCount();
        for (int i = 0; i < n; i++) {
            Object o = tabellaMovimenti.getValueAt(i, COLONNA_IMPORTO);
            if (o instanceof BigDecimal b) somma = somma.add(b);
        }
        totaleVisibile.setText("Righe visibili: " + n + ", somma con il segno " + Principale_Dashboard.EuroConSegno(somma)
                + " (le uscite sono negative, ricariche e rimborsi positivi)");
    }
}
