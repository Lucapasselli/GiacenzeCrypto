package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;

/**
 * Le pool dei DEX di uno o due token a un istante ({@link PrezziPoolDex#Analizza}), dal pulsante <i>Pool e liquidità</i> della maschera
 * dei prezzi. Dialogo a codice, senza {@code .form}, di sola consultazione: non scrive nessun prezzo, nemmeno con la fonte attiva.
 */
public class GUI_PoolDex extends JDialog {

    private static final int COL_POOL = 8, COL_RETE = 9;

    /**
     * Legge le pool dei token (fuori dal thread della grafica, con la finestra di attesa) e mostra il risultato.
     *
     * @param token {simbolo, address, rete} dei token con indirizzo di contratto
     */
    public static void Mostra(Window owner, List<String[]> token, long istante) {
        if (token == null || token.isEmpty()) {
            Dialoghi.showMessageDialog(owner, "Nessun token della maschera ha un indirizzo di contratto.\n"
                    + "Le pool dei DEX si cercano solo per i token con indirizzo.", "Pool e liquidità", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        List<Object[]> esiti = new CopyOnWriteArrayList<>();
        Download dow = new Download();
        dow.NascondiInterrompi();
        dow.MostraProgressAttesa("Pool e liquidità", "Lettura delle pool in corso");
        dow.SetLabel("Lettura delle pool dalla blockchain...");
        dow.setLocationRelativeTo(owner);
        dow.EseguiBloccante(() -> {
            for (String[] t : token) esiti.add(new Object[]{t[0], PrezziPoolDex.Analizza(t[1], t[2], istante)});
        }, "la lettura delle pool", owner);
        if (esiti.isEmpty()) return;
        new GUI_PoolDex(owner, esiti, istante).setVisible(true);
    }

    private GUI_PoolDex(Window owner, List<Object[]> esiti, long istante) {
        super(owner, "Pool e liquidità", ModalityType.APPLICATION_MODAL);

        StringBuilder t = new StringBuilder();
        t.append("Pool dei DEX all'istante ").append(FunzioniDate.ConvertiDatadaLongAlSecondo(istante)).append(".\n");
        for (Object[] e : esiti) {
            PrezziPoolDex.Analisi a = (PrezziPoolDex.Analisi) e[1];
            t.append(e[0]).append(" (").append(a.rete()).append(" ").append(a.address()).append(")");
            if (a.blocco() != null) t.append(", blocco ").append(a.blocco());
            t.append(":\n").append(a.nota()).append("\n");
        }
        t.append("La liquidità è il doppio della riserva della moneta di quotazione, in euro.\n");
        t.append("Il prezzo vale solo da una pool con almeno ").append(Euro(PrezziPoolDex.SOGLIA_LIQUIDITA_EURO))
                .append(" euro di liquidità, e fra queste da quella che ne ha di più.\n");
        t.append(PrezziPoolDex.Attiva()
                ? "La fonte è attiva: un token che le altre fonti non quotano prende questo prezzo."
                : "La fonte è spenta nelle opzioni: il prezzo entra nei calcoli solo se lo si applica dalla maschera dei prezzi.");
        t.append("\nQuesta finestra non salva nessun prezzo.\nDoppio clic su una riga per aprire la pool nel browser.");
        JTextArea testo = new JTextArea(FunzioniDate.DataItaliana(t.toString()));
        testo.setEditable(false);
        testo.setLineWrap(true);
        testo.setWrapStyleWord(true);
        testo.setOpaque(false);
        testo.setBorder(BorderFactory.createEmptyBorder(10, 10, 6, 10));

        DefaultTableModel modello = new DefaultTableModel(new Object[0][0], new Object[]{"Token", "DEX", "Tipo", "Coppia",
            "Prezzo in moneta di quotazione", "Prezzo (euro)", "Liquidità (euro)", "Esito", "Pool", "Rete"}) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }

            @Override
            public Class<?> getColumnClass(int c) {
                return c == 4 || c == 5 || c == 6 ? BigDecimal.class : Object.class;
            }
        };
        for (Object[] e : esiti) {
            PrezziPoolDex.Analisi a = (PrezziPoolDex.Analisi) e[1];
            for (PrezziPoolDex.Pool p : a.pool()) {
                String esito = p == a.scelta() ? "prezzo scelto" : p.SopraSoglia() ? "sopra la soglia" : p.nota();
                modello.addRow(new Object[]{e[0], p.dex(), p.tipo(), e[0] + "/" + p.quotazione(), p.prezzoInQuotazione(), p.prezzoEuro(),
                    p.liquiditaEuro(), esito, p.indirizzo(), a.rete()});
            }
        }
        JTable tabella = new JTable(modello);
        tabella.setAutoCreateRowSorter(true);
        tabella.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabella.getColumnModel().removeColumn(tabella.getColumnModel().getColumn(COL_RETE));
        int[] larghezze = {100, 150, 130, 140, 210, 120, 130, 220, 330};
        for (int c = 0; c < larghezze.length; c++) tabella.getColumnModel().getColumn(c).setPreferredWidth(larghezze[c]);
        tabella.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        Tabelle.Tabelle_ApplicaHeaderBoldCentrato(tabella);
        Tabelle.ColoraTabellaSemplice(tabella);
        TableCellRenderer base = tabella.getDefaultRenderer(Object.class);
        tabella.setDefaultRenderer(BigDecimal.class, (tb, valore, sel, fuoco, riga, col) -> {
            Object numero = valore;
            if (valore instanceof BigDecimal b) {
                numero = tb.convertColumnIndexToModel(col) == 6 ? Euro(b) : b.stripTrailingZeros().toPlainString().replace('.', ',');
            }
            Component c = base.getTableCellRendererComponent(tb, numero, sel, fuoco, riga, col);
            if (c instanceof JLabel l) l.setHorizontalAlignment(SwingConstants.RIGHT);
            return c;
        });
        tabella.setDefaultRenderer(Object.class, (tb, valore, sel, fuoco, riga, col) -> {
            Component c = base.getTableCellRendererComponent(tb, valore, sel, fuoco, riga, col);
            if (c instanceof JLabel l) l.setHorizontalAlignment(SwingConstants.LEADING);
            return c;
        });
        tabella.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                if (evt.getClickCount() == 2) ApriPool(tabella);
            }
        });

        JButton apri = new JButton("Apri la pool nel browser");
        Icone.Imposta(apri, "ApriLink");
        apri.addActionListener(e -> ApriPool(tabella));
        JButton chiudi = new JButton("Chiudi");
        Icone.Imposta(chiudi, "Annulla");
        chiudi.addActionListener(e -> dispose());
        JPanel pulsanti = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        pulsanti.add(apri);
        pulsanti.add(chiudi);

        JScrollPane scorri = new JScrollPane(tabella);
        scorri.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10), scorri.getBorder()));
        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(testo, BorderLayout.NORTH);
        getContentPane().add(scorri, BorderLayout.CENTER);
        getContentPane().add(pulsanti, BorderLayout.SOUTH);
        setPreferredSize(new Dimension(1250, 520));
        pack();
        setLocationRelativeTo(owner);
    }

    /** Apre la pagina dell'indirizzo della pool selezionata nell'explorer della rete. */
    private static void ApriPool(JTable tabella) {
        int r = tabella.getSelectedRow();
        if (r < 0) return;
        int m = tabella.convertRowIndexToModel(r);
        String pool = (String) tabella.getModel().getValueAt(m, COL_POOL);
        Reti.Rete rete = Reti.Get((String) tabella.getModel().getValueAt(m, COL_RETE));
        String url = rete == null ? null : Reti.Url(rete.urlWallet(), "", pool, "");
        if (url != null) Funzioni.ApriWeb(url);
    }

    private static String Euro(BigDecimal b) {
        NumberFormat f = NumberFormat.getNumberInstance(Locale.ITALY);
        f.setMinimumFractionDigits(2);
        f.setMaximumFractionDigits(2);
        return f.format(b.setScale(2, RoundingMode.HALF_UP));
    }
}
