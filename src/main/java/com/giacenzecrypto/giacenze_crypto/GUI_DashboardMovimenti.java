package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.math.BigDecimal;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableRowSorter;

/**
 * I movimenti che compongono una scheda della Dashboard ({@link Principale_Dashboard.Voce}), aperti con un clic sulla scheda. Dialogo a
 * codice, senza {@code .form}, come {@link GUI_GiroMovimento}: una riga per movimento con quanto pesa sulla scheda, il totale sotto (è il
 * numero della scheda, perché righe e totali vengono dalla stessa regola). Dalle righe si apre il menu dei movimenti in sola consultazione:
 * la Dashboard è informativa e l'elenco non si rilegge dopo una modifica.
 */
final class GUI_DashboardMovimenti extends JDialog {

    private static final int COL_IMPORTO = 1;

    /**
     * Mostra la finestra (modale) con le righe di una voce.
     *
     * @param periodo il periodo per il titolo, ad esempio {@code "anno 2024"}, {@code "totale storico"}, {@code "marzo 2024"}
     */
    static void Mostra(Window owner, Principale_Dashboard.Voce voce, String periodo, List<Principale_Dashboard.Contributo> righe) {
        new GUI_DashboardMovimenti(owner, voce, periodo, righe).setVisible(true);
    }

    private GUI_DashboardMovimenti(Window owner, Principale_Dashboard.Voce voce, String periodo, List<Principale_Dashboard.Contributo> righe) {
        super(owner, voce.titolo + " - " + periodo, ModalityType.APPLICATION_MODAL);
        //Con la X la finestra si distrugge (non si nasconde): serve a liberare la tabella in windowClosed
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JTextArea testo = GUI_Dashboard.TestoACapo(voce.spiegazione + "\nL'elenco è quello dell'ultimo aggiornamento della Dashboard.\n"
                + "Con il tasto destro su una riga si apre il menu dei movimenti, in sola consultazione.\nClic sull'intestazione per "
                + "ordinare, tasto destro sull'intestazione per filtrare una colonna: la somma delle righe visibili è sotto il titolo.");
        testo.setBorder(BorderFactory.createEmptyBorder(10, 10, 6, 10));

        //I derivati hanno due colonne in più, natura e contratto: l'ID resta sempre l'ultima colonna del modello
        boolean derivati = voce == Principale_Dashboard.Voce.DERIVATI;
        //La colonna dell'importo porta il nome della scheda: dice subito che cosa si sta sommando
        List<String> intestazioni = new java.util.ArrayList<>(List.of("Data e ora", voce.titolo + " (euro)", "Tipo movimento",
            "Uscita", "Entrata", "Valore (euro)", "Alias Gruppo Wallet", "Exchange", "Wallet", "Tipo trasferimento", "Note"));
        if (derivati) intestazioni.addAll(List.of("Natura", "Contratto"));
        intestazioni.add("ID");
        final int colonnaId = intestazioni.size() - 1;
        DefaultTableModel modello = new DefaultTableModel(new Object[0][0], intestazioni.toArray()) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }

            @Override
            public Class<?> getColumnClass(int c) {
                return c == COL_IMPORTO || c == 5 ? BigDecimal.class : Object.class;
            }
        };
        //Alias del gruppo come nella colonna "Alias Gruppo Wallet" di Transazioni Crypto: la tabella degli alias si legge una volta sola
        java.util.Map<String, String[]> aliasGruppi = DatabaseH2.Pers_GruppoAlias_LeggiTabella();
        for (Principale_Dashboard.Contributo c : righe) {
            String[] v = c.v();
            String gruppo = Funzioni.noData(v[3]) ? "" : DatabaseH2.Pers_GruppoWallet_Leggi(v[3], true);
            List<Object> riga = new java.util.ArrayList<>(java.util.Arrays.asList(FunzioniDate.DataOraAlSecondo(v), c.importo(), v[5],
                Gamba(v[10], v[8]), Gamba(v[13], v[11]), Funzioni.isNumeric(v[15], false) ? new BigDecimal(v[15]) : null,
                Principale_GiacenzeaData.AliasGruppoWallet(gruppo, aliasGruppi), v[3], v[4], v[18], v[21]));
            if (derivati) riga.addAll(List.of(Derivati.Natura(v), Principale_RT_Derivati.Contratto(v)));
            riga.add(v[0]);
            modello.addRow(riga.toArray());
        }
        JTable tabella = new JTable(modello);
        tabella.setRowSorter(new TableRowSorter<>(modello));
        tabella.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabella.getColumnModel().removeColumn(tabella.getColumnModel().getColumn(colonnaId));
        int[] larghezze = {130, 170, 200, 150, 150, 100, 130, 100, 110, 220, 260, 220, 200};
        for (int c = 0; c < Math.min(larghezze.length, tabella.getColumnCount()); c++) tabella.getColumnModel().getColumn(c).setPreferredWidth(larghezze[c]);
        tabella.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        //Somme solo sugli importi in euro: le gambe sono testi con la moneta, le note possono contenere numeri
        java.util.Set<Integer> senzaSomma = new java.util.HashSet<>();
        for (int c = 0; c < intestazioni.size(); c++) if (c != COL_IMPORTO && c != 5) senzaSomma.add(c);
        tabella.putClientProperty("ColonneSenzaSomma", senzaSomma);
        Tabelle.Tabelle_InizializzaHeader(tabella);
        Tabelle.ColoraTabellaSemplice(tabella);
        //I numeri per intero e a destra (l'importo colorato se e' un risultato), il testo a sinistra
        boolean colora = voce == Principale_Dashboard.Voce.NETTO || voce == Principale_Dashboard.Voce.PLUSVALENZE
                || voce == Principale_Dashboard.Voce.MINUSVALENZE || derivati;
        TableCellRenderer base = tabella.getDefaultRenderer(Object.class);
        tabella.setDefaultRenderer(BigDecimal.class, (tb, valore, sel, fuoco, riga, col) -> {
            Object numero = valore instanceof BigDecimal b ? b.stripTrailingZeros().toPlainString().replace('.', ',') : valore;
            Component c = base.getTableCellRendererComponent(tb, numero, sel, fuoco, riga, col);
            if (c instanceof JLabel l) {
                l.setHorizontalAlignment(SwingConstants.RIGHT);
                if (!sel) {
                    Color colore = tb.getForeground();
                    if (colora && tb.convertColumnIndexToModel(col) == COL_IMPORTO && valore instanceof BigDecimal b && b.signum() != 0) {
                        colore = b.signum() > 0 ? Tabelle.verdeScuro : Tabelle.rosso;
                    }
                    l.setForeground(colore);
                }
            }
            return c;
        });
        tabella.setDefaultRenderer(Object.class, (tb, valore, sel, fuoco, riga, col) -> {
            Component c = base.getTableCellRendererComponent(tb, valore, sel, fuoco, riga, col);
            if (c instanceof JLabel l) {
                l.setHorizontalAlignment(SwingConstants.LEADING);
                //Il componente e' lo stesso dell'importo: senza questo il suo verde o rosso resterebbe sulle colonne di testo
                if (!sel) l.setForeground(tb.getForeground());
            }
            return c;
        });
        tabella.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseReleased(java.awt.event.MouseEvent evt) {
                Principale.ApriMenuMovimenti(tabella, evt, colonnaId, Funzioni.ProfiloMenuMovimenti.CONSULTAZIONE, null);
            }
        });

        String totaleScheda = Principale_Dashboard.Euro(Principale_Dashboard.Totale(voce, righe));
        JLabel totale = new JLabel();
        totale.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
        Runnable scriviTotale = () -> totale.setText(tabella.getRowCount() == righe.size()
                ? righe.size() + (righe.size() == 1 ? " riga" : " righe") + ", totale " + totaleScheda
                : "Visibili " + tabella.getRowCount() + " di " + righe.size() + " righe, totale di tutte " + totaleScheda);
        tabella.getRowSorter().addRowSorterListener(e -> scriviTotale.run());
        scriviTotale.run();

        //Ricerca libera e filtri per colonna come nelle altre tabelle del programma
        Tabelle_PopupSelezioneMultipla popup = new Tabelle_PopupSelezioneMultipla(this);
        JTextField cerca = new JTextField(24);
        cerca.setToolTipText("Mostra solo le righe che contengono il testo in una qualsiasi colonna");
        Tabelle.Tabelle_FiltroColonne(tabella, cerca, popup);
        cerca.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                Tabelle.Tabelle_FiltroColonne(tabella, cerca, popup);
            }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                Tabelle.Tabelle_FiltroColonne(tabella, cerca, popup);
            }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                Tabelle.Tabelle_FiltroColonne(tabella, cerca, popup);
            }
        });
        JPanel ricerca = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        ricerca.add(new JLabel("Cerca"));
        ricerca.add(cerca);
        JPanel sopra = new JPanel(new BorderLayout(0, 4));
        sopra.add(testo, BorderLayout.NORTH);
        sopra.add(ricerca, BorderLayout.SOUTH);
        sopra.setBorder(BorderFactory.createEmptyBorder(0, 0, 6, 0));
        //Filtri e somme vivono in mappe statiche di Tabelle: alla chiusura la tabella si dimentica
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosed(java.awt.event.WindowEvent e) {
                popup.hide();
                Tabelle.Tabelle_Rilascia(tabella);
                SalvaDimensione(getSize());
            }
        });
        JButton chiudi = new JButton("Chiudi");
        Icone.Imposta(chiudi, "Annulla");
        chiudi.addActionListener(e -> dispose());
        JPanel sotto = new JPanel(new BorderLayout());
        sotto.add(totale, BorderLayout.WEST);
        JPanel pulsanti = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        pulsanti.add(chiudi);
        sotto.add(pulsanti, BorderLayout.EAST);

        JScrollPane scorri = new JScrollPane(tabella);
        scorri.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10), scorri.getBorder()));
        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(sopra, BorderLayout.NORTH);
        getContentPane().add(scorri, BorderLayout.CENTER);
        getContentPane().add(sotto, BorderLayout.SOUTH);
        //Esc chiude. Niente pulsante predefinito: Invio nel campo Cerca chiuderebbe il dialogo
        getRootPane().registerKeyboardAction(e -> dispose(), javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0),
                javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
        pack();
        setSize(Dimensione(LeggiDimensione(), AreaUtile(owner)));
        setLocationRelativeTo(owner);
    }

    /** La misura di partenza, ridotta allo schermo se lo schermo è più piccolo. */
    static final Dimension PREDEFINITA = new Dimension(1200, 560);
    private static final String OPZIONE_LARGHEZZA = "DashboardElenco_Larghezza";
    private static final String OPZIONE_ALTEZZA = "DashboardElenco_Altezza";

    /**
     * La misura con cui aprire la finestra: quella salvata l'ultima volta se sta nello schermo, altrimenti la predefinita (ridotta a
     * sua volta allo schermo). Una misura salvata su un monitor più grande, o su un'altra macchina, non deve aprire una finestra con
     * i bordi fuori dallo schermo.
     */
    static Dimension Dimensione(Dimension salvata, java.awt.Rectangle area) {
        if (salvata != null && salvata.width <= area.width && salvata.height <= area.height) return salvata;
        return new Dimension(Math.min(PREDEFINITA.width, area.width), Math.min(PREDEFINITA.height, area.height));
    }

    /** Lo spazio dello schermo su cui sta la finestra principale, senza barra delle applicazioni (anche con più monitor). */
    private static java.awt.Rectangle AreaUtile(Window owner) {
        java.awt.GraphicsConfiguration gc = owner != null ? owner.getGraphicsConfiguration()
                : java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration();
        java.awt.Rectangle r = gc.getBounds();
        java.awt.Insets bordi = java.awt.Toolkit.getDefaultToolkit().getScreenInsets(gc);
        return new java.awt.Rectangle(r.x + bordi.left, r.y + bordi.top, r.width - bordi.left - bordi.right,
                r.height - bordi.top - bordi.bottom);
    }

    private static Dimension LeggiDimensione() {
        try {
            String l = DatabaseH2.Opzioni_Leggi(OPZIONE_LARGHEZZA);
            String a = DatabaseH2.Opzioni_Leggi(OPZIONE_ALTEZZA);
            if (l == null || a == null) return null;
            int larghezza = Integer.parseInt(l.trim());
            int altezza = Integer.parseInt(a.trim());
            return larghezza >= 300 && altezza >= 200 ? new Dimension(larghezza, altezza) : null;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private static void SalvaDimensione(Dimension d) {
        try {
            DatabaseH2.Opzioni_Scrivi(OPZIONE_LARGHEZZA, Integer.toString(d.width));
            DatabaseH2.Opzioni_Scrivi(OPZIONE_ALTEZZA, Integer.toString(d.height));
        } catch (RuntimeException ex) {
            LoggerGC.ScriviErrore(ex);
        }
    }

    /** Quantità con la moneta, vuoto se la gamba non c'è. */
    private static String Gamba(String qta, String moneta) {
        if (qta == null || qta.isBlank() || moneta == null || moneta.isBlank()) return "";
        String q = Funzioni.isNumeric(qta, false) ? new BigDecimal(qta).stripTrailingZeros().toPlainString().replace('.', ',') : qta;
        return q + " " + moneta;
    }
}
