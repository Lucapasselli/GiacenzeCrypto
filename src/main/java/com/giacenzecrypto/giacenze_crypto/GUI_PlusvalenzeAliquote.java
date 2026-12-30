package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Window;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.RowSorter;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableRowSorter;

/**
 * Le plusvalenze della tabella dei movimenti divise per aliquota (26% e 33%), con vendite, costi di carico e imposta
 * di ogni aliquota. Si apre cliccando il riquadro della plusvalenza nella maschera dei movimenti e riguarda le righe
 * mostrate in quel momento: periodo, filtri di caricamento e filtri di riga. Il dialogo dice <b>quali</b> sono, in un
 * riquadro in testa, perché le somme valgono solo per quelle righe. Solo lettura, a codice, senza {@code .form}.
 * Il calcolo è in {@link Principale_PlusvalenzeAliquote}.
 *
 * <p>Il disegno segue quello della scheda <i>Carte</i> ({@link GUI_Carte}) e dei dialoghi della Dashboard
 * ({@link GUI_DashboardMovimenti}): quattro schede con i totali, la tabella per aliquota in alto (<b>il totale non è una
 * riga: lo dà l'intestazione</b>, come nelle altre tabelle) e sotto i movimenti dell'aliquota scelta, con ricerca, filtri per
 * colonna, somme nell'intestazione e il menu dei movimenti in sola consultazione. Senza una riga scelta in alto (clic con
 * Ctrl per toglierla) la tabella sotto mostra i movimenti di tutte le aliquote.</p>
 */
public class GUI_PlusvalenzeAliquote extends JDialog {

    /**
     * Mostra la finestra (modale).
     *
     * @param periodo il periodo scelto in alto, già in testo (vuoto se non c'è)
     * @param filtriCaricamento i criteri attivi della finestra "Filtri" (wallet, moneta, documento...), uno per voce
     * @param filtriRiga il campo di ricerca e i filtri per colonna attivi, uno per voce
     */
    public static void Mostra(Window owner, Principale_PlusvalenzeAliquote.Risultato risultato, String periodo,
            java.util.List<String> filtriCaricamento, java.util.List<String> filtriRiga) {
        new GUI_PlusvalenzeAliquote(owner, risultato, periodo, filtriCaricamento, filtriRiga).setVisible(true);
    }

    /** Il testo del riquadro "righe considerate": periodo e filtri attivi, oppure "nessuno" dove non ce ne sono. */
    static String TestoRigheConsiderate(String periodo, java.util.List<String> filtriCaricamento,
            java.util.List<String> filtriRiga) {
        StringBuilder h = new StringBuilder("<html>");
        h.append("Periodo: ").append(periodo == null || periodo.isBlank() ? "non impostato" : Principale_FiltriMovimenti.EscapeHtml(periodo)).append("<br>");
        h.append("Filtri della finestra Filtri: ").append(elenco(filtriCaricamento)).append("<br>");
        h.append("Ricerca e filtri di colonna: ").append(elenco(filtriRiga));
        return h.append("</html>").toString();
    }

    private static String elenco(java.util.List<String> voci) {
        if (voci == null || voci.isEmpty()) return "nessuno";
        StringBuilder s = new StringBuilder();
        for (String v : voci) {
            if (s.length() > 0) s.append("; ");
            s.append(Principale_FiltriMovimenti.EscapeHtml(v));
        }
        return s.toString();
    }

    // ------------------------------------------------------------------------------------------------ tabelle

    private static final String[] COLONNE_ALIQUOTE = {"Aliquota", "Movimenti", "Vendite (euro)", "Costi di carico (euro)",
        "Plusvalenza (euro)", "Guadagni (euro)", "Perdite (euro)", "Imposta (euro)"};

    private static final String[] COLONNE_MOVIMENTI = {"Data e Ora", "Exchange / Wallet", "Tipologia", "Moneta Uscita", "Qta Uscita",
        "Moneta Entrata", "Qta Entrata", "Corrispettivo", "Costo di Carico", "Plusvalenza", "Aliquota", "Motivo dell'aliquota", "ID"};

    private static final int M_QTA_USCITA = 4;
    private static final int M_QTA_ENTRATA = 6;
    private static final int M_CORRISPETTIVO = 7;
    private static final int M_COSTO = 8;
    private static final int M_PLUSVALENZA = 9;
    private static final int M_ID = COLONNE_MOVIMENTI.length - 1;

    private final Principale_PlusvalenzeAliquote.Risultato risultato;
    private final DefaultTableModel modelloAliquote = new DefaultTableModel(COLONNE_ALIQUOTE, 0) {
        @Override
        public boolean isCellEditable(int riga, int colonna) {
            return false;
        }

        @Override
        public Class<?> getColumnClass(int colonna) {
            return colonna == 0 ? Object.class : colonna == 1 ? Integer.class : BigDecimal.class;
        }
    };
    private final DefaultTableModel modelloMovimenti = new DefaultTableModel(COLONNE_MOVIMENTI, 0) {
        @Override
        public boolean isCellEditable(int riga, int colonna) {
            return false;
        }

        @Override
        public Class<?> getColumnClass(int colonna) {
            return colonna == M_QTA_USCITA || colonna == M_QTA_ENTRATA || colonna == M_CORRISPETTIVO || colonna == M_COSTO
                    || colonna == M_PLUSVALENZA ? BigDecimal.class : Object.class;
        }
    };
    private final JTable tabellaAliquote = new JTable(modelloAliquote);
    private final JTable tabellaMovimenti = new JTable(modelloMovimenti);
    //Un sorter per tabella, per tutta la vita della tabella: il filtro per colonna di Tabelle si aggancia al primo che trova
    private final TableRowSorter<DefaultTableModel> ordineAliquote = new TableRowSorter<>(modelloAliquote);
    private final TableRowSorter<DefaultTableModel> ordineMovimenti = new TableRowSorter<>(modelloMovimenti);
    private final Tabelle_PopupSelezioneMultipla popup;
    private final JTextField cerca = new JTextField(18);
    private final JLabel titoloMovimenti = new JLabel(" ");
    private final JLabel totaleVisibile = new JLabel(" ");
    /** L'aliquota di ogni riga del modello della tabella in alto, nello stesso ordine. */
    private final List<Integer> aliquoteDelleRighe = new ArrayList<>();

    private GUI_PlusvalenzeAliquote(Window owner, Principale_PlusvalenzeAliquote.Risultato r, String periodo,
            java.util.List<String> filtriCaricamento, java.util.List<String> filtriRiga) {
        super(owner, "Plusvalenze per aliquota", ModalityType.APPLICATION_MODAL);
        this.risultato = r;
        //Con la X la finestra si distrugge (non si nasconde): serve a liberare le tabelle in windowClosed
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        popup = new Tabelle_PopupSelezioneMultipla(this);

        // ---- testata: titolo, spiegazione, righe considerate, schede con i totali
        JLabel titolo = new JLabel("Plusvalenze per aliquota");
        titolo.setFont(titolo.getFont().deriveFont(Font.BOLD, titolo.getFont().getSize2D() * 1.7f));
        JTextArea spiegazione = GUI_Dashboard.TestoACapo("Le plusvalenze delle righe che la tabella dei movimenti mostra adesso, divise per aliquota dell'imposta sostitutiva.\n"
                + "Fino al 31/12/2025 tutto al 26%.\n"
                + "Dal 01/01/2026 al 33%, tranne quelle che nascono da un token di moneta elettronica in euro, che restano al 26%.\n"
                + "Scegli una riga della tabella in alto per vedere sotto i movimenti di quell'aliquota, con Ctrl la togli e li vedi tutti.");
        boolean filtrato = (filtriCaricamento != null && !filtriCaricamento.isEmpty())
                || (filtriRiga != null && !filtriRiga.isEmpty());
        JLabel righeConsiderate = new JLabel(TestoRigheConsiderate(periodo, filtriCaricamento, filtriRiga));
        JPanel schedaRighe = MascheraUI.Scheda("Righe considerate", righeConsiderate, null);
        //Con dei filtri attivi le somme valgono solo per una parte dei movimenti: il bordo ambra lo dice a colpo d'occhio
        if (filtrato) {
            schedaRighe.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Tabelle.ambra, 2),
                    BorderFactory.createEmptyBorder(9, 11, 11, 11)));
        }
        JPanel testata = new JPanel(new BorderLayout(14, 0));
        testata.add(spiegazione, BorderLayout.CENTER);
        testata.add(schedaRighe, BorderLayout.EAST);

        JPanel schede = new JPanel(new GridLayout(1, 0, 12, 0));
        schede.add(Scheda("Plusvalenza netta", Principale_Dashboard.Euro(r.totale.plusvalenza),
                r.totale.movimenti + (r.totale.movimenti == 1 ? " movimento" : " movimenti")));
        schede.add(Scheda("Guadagni", Principale_Dashboard.Euro(r.totale.positivi), "somma dei movimenti in guadagno"));
        schede.add(Scheda("Perdite", Principale_Dashboard.Euro(r.totale.negativi), "somma dei movimenti in perdita"));
        schede.add(Scheda("Imposta indicativa", Principale_Dashboard.Euro(r.impostaTotale()), "26% e 33%, vedi le note"));

        JPanel centroAlto = new JPanel(new BorderLayout(0, 10));
        centroAlto.add(testata, BorderLayout.NORTH);
        centroAlto.add(schede, BorderLayout.CENTER);
        if (r.senzaValori > 0) {
            JLabel avviso = new JLabel(r.senzaValori + (r.senzaValori == 1 ? " movimento ha" : " movimenti hanno")
                    + " la plusvalenza calcolata ma corrispettivo o plusvalenza non sono numeri: le somme li contano per quello che c'è, quindi possono essere più basse del vero.");
            avviso.setForeground(Tabelle.rosso);
            centroAlto.add(avviso, BorderLayout.SOUTH);
        }
        JPanel alto = new JPanel(new BorderLayout(0, 10));
        alto.add(titolo, BorderLayout.NORTH);
        alto.add(centroAlto, BorderLayout.CENTER);

        // ---- tabella per aliquota (in alto) e movimenti (sotto)
        PreparaTabellaAliquote();
        PreparaTabellaMovimenti();

        JLabel etichettaAliquote = new JLabel("Per aliquota");
        etichettaAliquote.setFont(etichettaAliquote.getFont().deriveFont(Font.BOLD));
        JPanel sezioneAliquote = new JPanel(new BorderLayout(0, 4));
        sezioneAliquote.add(etichettaAliquote, BorderLayout.NORTH);
        JScrollPane scorriAliquote = new JScrollPane(tabellaAliquote);
        //Intestazione con la riga della somma, poi le righe: l'altezza dell'intestazione cresce da sola a somma calcolata
        scorriAliquote.setPreferredSize(new Dimension(900, 56 + tabellaAliquote.getRowCount() * tabellaAliquote.getRowHeight()));
        sezioneAliquote.add(scorriAliquote, BorderLayout.CENTER);

        titoloMovimenti.setFont(titoloMovimenti.getFont().deriveFont(Font.BOLD));
        cerca.setToolTipText("Mostra solo i movimenti che contengono il testo in una qualsiasi colonna");
        cerca.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                Tabelle.Tabelle_FiltroColonne(tabellaMovimenti, cerca, popup);
            }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                Tabelle.Tabelle_FiltroColonne(tabellaMovimenti, cerca, popup);
            }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                Tabelle.Tabelle_FiltroColonne(tabellaMovimenti, cerca, popup);
            }
        });
        JButton azzera = new JButton("Azzera filtri");
        Icone.Imposta(azzera, "ImbutoX");
        azzera.setToolTipText("Toglie la ricerca e i filtri sulle colonne dei movimenti");
        azzera.addActionListener(e -> AzzeraFiltri());
        JPanel strumenti = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        strumenti.add(new JLabel("Cerca"));
        strumenti.add(cerca);
        strumenti.add(azzera);
        JPanel testaMovimenti = new JPanel(new BorderLayout());
        testaMovimenti.add(titoloMovimenti, BorderLayout.WEST);
        testaMovimenti.add(strumenti, BorderLayout.EAST);
        JPanel sezioneMovimenti = new JPanel(new BorderLayout(0, 4));
        sezioneMovimenti.add(testaMovimenti, BorderLayout.NORTH);
        sezioneMovimenti.add(new JScrollPane(tabellaMovimenti), BorderLayout.CENTER);
        totaleVisibile.setBorder(BorderFactory.createEmptyBorder(2, 4, 0, 4));
        sezioneMovimenti.add(totaleVisibile, BorderLayout.SOUTH);

        JSplitPane divisore = new JSplitPane(JSplitPane.VERTICAL_SPLIT, sezioneAliquote, sezioneMovimenti);
        divisore.setBorder(null);
        divisore.setResizeWeight(0.0);
        divisore.setContinuousLayout(true);

        // ---- note (nascoste finché non servono) e chiusura
        JTextArea testoNote = GUI_Dashboard.TestoACapo(TestoNote(r));
        JButton mostraNote = new JButton("Mostra");
        Icone.Imposta(mostraNote, "Info");
        JPanel schedaNote = MascheraUI.Scheda("Note", testoNote, mostraNote);
        testoNote.setVisible(false);
        mostraNote.addActionListener(e -> {
            boolean visibile = !testoNote.isVisible();
            testoNote.setVisible(visibile);
            mostraNote.setText(visibile ? "Nascondi" : "Mostra");
            schedaNote.revalidate();
            revalidate();
        });
        JButton chiudi = new JButton("Chiudi");
        Icone.Imposta(chiudi, "Annulla");
        chiudi.addActionListener(e -> dispose());
        JPanel pulsanti = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        pulsanti.add(chiudi);
        JPanel sud = new JPanel(new BorderLayout(0, 8));
        sud.add(schedaNote, BorderLayout.CENTER);
        sud.add(pulsanti, BorderLayout.SOUTH);

        JPanel contenuto = new JPanel(new BorderLayout(0, 12));
        contenuto.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));
        contenuto.add(alto, BorderLayout.NORTH);
        contenuto.add(divisore, BorderLayout.CENTER);
        contenuto.add(sud, BorderLayout.SOUTH);
        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(contenuto, BorderLayout.CENTER);

        //Filtri e somme vivono in mappe statiche di Tabelle: alla chiusura le tabelle si dimenticano
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosed(java.awt.event.WindowEvent e) {
                popup.hide();
                Tabelle.Tabelle_Rilascia(tabellaMovimenti);
                Tabelle.Tabelle_Rilascia(tabellaAliquote);
            }
        });
        //Esc chiude. Niente pulsante predefinito: Invio nel campo Cerca chiuderebbe il dialogo
        getRootPane().registerKeyboardAction(e -> dispose(), javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0),
                javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);

        pack();
        //Il dialogo non esce dallo schermo: i movimenti stanno in una tabella a scorrimento
        java.awt.Rectangle schermo = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setSize(Math.min(1280, schermo.width - 40), Math.min(880, schermo.height - 40));
        setMinimumSize(new Dimension(760, 520));
        setResizable(true);
        setLocationRelativeTo(owner);
        divisore.setDividerLocation(scorriAliquote.getPreferredSize().height + 28);

        // Apre sulla prima aliquota che ha movimenti (altrimenti sulla prima riga)
        int iniziale = 0;
        for (int i = 0; i < Principale_PlusvalenzeAliquote.ALIQUOTE.length; i++) {
            if (!r.voci(Principale_PlusvalenzeAliquote.ALIQUOTE[i]).isEmpty()) {
                iniziale = i;
                break;
            }
        }
        tabellaAliquote.setRowSelectionInterval(iniziale, iniziale);
    }

    /** Una scheda con un totale: titolo piccolo, numero grande, una riga di spiegazione sotto. */
    private static JPanel Scheda(String titolo, String valore, String sottotitolo) {
        JLabel v = new JLabel(valore);
        v.setFont(v.getFont().deriveFont(Font.BOLD, v.getFont().getSize2D() * 1.6f));
        JPanel corpo = new JPanel(new BorderLayout(0, 2));
        corpo.setOpaque(false);
        corpo.add(v, BorderLayout.CENTER);
        corpo.add(MascheraUI.EtichettaPiccola(sottotitolo), BorderLayout.SOUTH);
        return MascheraUI.Scheda(titolo, corpo, null);
    }

    // ------------------------------------------------------------------------------------------------ tabella per aliquota

    private void PreparaTabellaAliquote() {
        for (int aliquota : Principale_PlusvalenzeAliquote.ALIQUOTE) {
            Principale_PlusvalenzeAliquote.Riga riga = risultato.perAliquota.get(aliquota);
            if (riga == null) riga = new Principale_PlusvalenzeAliquote.Riga();
            aliquoteDelleRighe.add(aliquota);
            modelloAliquote.addRow(new Object[] {aliquota + "%", riga.movimenti, riga.vendite, riga.costi, riga.plusvalenza,
                riga.positivi, riga.negativi, Principale_PlusvalenzeAliquote.Imposta(riga.plusvalenza, aliquota)});
        }
        //Il totale non è una riga: lo dà l'intestazione, come nelle altre tabelle. Niente somma per l'aliquota (un numero sembrerebbe una somma)
        tabellaAliquote.putClientProperty("ColonneSenzaSomma", Set.of(0));
        tabellaAliquote.setRowSorter(ordineAliquote);
        tabellaAliquote.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabellaAliquote.setToolTipText("Scegli un'aliquota per vedere sotto i suoi movimenti, con Ctrl li vedi tutti");
        Tabelle.Tabelle_InizializzaHeader(tabellaAliquote);
        Tabelle.ColoraTabellaSemplice(tabellaAliquote);
        Renderer(tabellaAliquote, Set.of(), Set.of(4, 5, 6));
        tabellaAliquote.getColumnModel().getColumn(0).setPreferredWidth(90);
        tabellaAliquote.getColumnModel().getColumn(1).setPreferredWidth(90);
        for (int c = 2; c < COLONNE_ALIQUOTE.length; c++) tabellaAliquote.getColumnModel().getColumn(c).setPreferredWidth(150);
        Tabelle.Tabelle_FiltroColonne(tabellaAliquote, null, popup);
        tabellaAliquote.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) return;
            int vista = tabellaAliquote.getSelectedRow();
            int aliquota = vista < 0 ? 0 : aliquoteDelleRighe.get(tabellaAliquote.convertRowIndexToModel(vista));
            RiempiMovimenti(aliquota);
        });
    }

    // ------------------------------------------------------------------------------------------------ tabella dei movimenti

    private void PreparaTabellaMovimenti() {
        //Niente somma per testi, quantità (monete diverse) e aliquota: restano le tre colonne in euro
        tabellaMovimenti.putClientProperty("ColonneSenzaSomma", Set.of(0, 1, 2, 3, M_QTA_USCITA, 5, M_QTA_ENTRATA, 10, 11, M_ID));
        tabellaMovimenti.setRowSorter(ordineMovimenti);
        ordineMovimenti.addRowSorterListener(e -> AggiornaTotaleVisibile());
        tabellaMovimenti.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        //Larghezze fisse, come negli altri dialoghi: le colonne con numeri e somme stanno nei primi 1115 pixel, scorre solo il motivo
        tabellaMovimenti.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        //L'ID serve al menu dei movimenti, non si vede: la colonna del modello resta, quella della vista si toglie
        tabellaMovimenti.getColumnModel().removeColumn(tabellaMovimenti.getColumnModel().getColumn(M_ID));
        Tabelle.Tabelle_InizializzaHeader(tabellaMovimenti);
        Tabelle.ColoraTabellaSemplice(tabellaMovimenti);
        Renderer(tabellaMovimenti, Set.of(M_QTA_USCITA, M_QTA_ENTRATA), Set.of(M_PLUSVALENZA));
        int[] larghezze = {125, 130, 105, 65, 90, 65, 100, 125, 125, 125, 60, 260};
        for (int c = 0; c < larghezze.length; c++) tabellaMovimenti.getColumnModel().getColumn(c).setPreferredWidth(larghezze[c]);
        tabellaMovimenti.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseReleased(java.awt.event.MouseEvent evt) {
                Principale.ApriMenuMovimenti(tabellaMovimenti, evt, M_ID, Funzioni.ProfiloMenuMovimenti.CONSULTAZIONE, null);
            }
        });
        Tabelle.Tabelle_FiltroColonne(tabellaMovimenti, cerca, popup);
    }

    /**
     * Mostra i movimenti di un'aliquota (o di tutte con {@code 0}). Il modello si riempie senza ordinamento e senza filtro (con il
     * sorter attivo ogni riga aggiunta rifarebbe l'ordine di tutte), poi si rimette l'ordine scelto e {@code Tabelle_FiltroColonne}
     * riapplica i filtri e ricalcola le somme dell'intestazione.
     */
    private void RiempiMovimenti(int aliquota) {
        List<? extends RowSorter.SortKey> ordine = new ArrayList<>(ordineMovimenti.getSortKeys());
        ordineMovimenti.setRowFilter(null);
        ordineMovimenti.setSortKeys(null);
        Tabelle.Funzioni_PulisciTabella(modelloMovimenti);
        List<Principale_PlusvalenzeAliquote.Voce> voci = risultato.voci(aliquota);
        for (Principale_PlusvalenzeAliquote.Voce voce : voci) {
            String[] v = voce.movimento();
            boolean calcolata = "S".equals(v[33]);
            modelloMovimenti.addRow(new Object[] {
                FunzioniDate.DataOraAlSecondo(v), (v[3] + " " + v[4]).trim(), v[5],
                v[8], Numero(v[10]), v[11], Numero(v[13]),
                calcolata ? Numero(Prestiti.CorrispettivoFiscale(v)) : null, calcolata ? Numero(DeduzioneCommissioni.CostoFiscale(v)) : null, Numero(v[19]),
                voce.categoria().aliquota + "%", voce.categoria().etichetta, v[0]});
        }
        ordineMovimenti.setSortKeys(ordine);
        titoloMovimenti.setText((aliquota > 0 ? "Movimenti al " + aliquota + "%" : "Movimenti di tutte le aliquote") + ": " + voci.size());
        Tabelle.Tabelle_FiltroColonne(tabellaMovimenti, cerca, popup);
        AggiornaTotaleVisibile();
    }

    private static BigDecimal Numero(String s) {
        return s != null && Funzioni.isNumeric(s, false) ? new BigDecimal(s) : null;
    }

    /** Toglie la ricerca e i filtri per colonna dei movimenti. */
    private void AzzeraFiltri() {
        cerca.setText("");
        Map<Integer, javax.swing.RowFilter<DefaultTableModel, Integer>> f = Tabelle.tableFilters.get(tabellaMovimenti);
        if (f != null) f.clear();
        Tabelle.Tabelle_FiltroColonne(tabellaMovimenti, cerca, popup);
        tabellaMovimenti.getTableHeader().repaint();
        AggiornaTotaleVisibile();
    }

    /** Quanti movimenti si vedono e la loro plusvalenza: segue ricerca, filtri per colonna e aliquota scelta. */
    private void AggiornaTotaleVisibile() {
        BigDecimal somma = BigDecimal.ZERO;
        int visibili = tabellaMovimenti.getRowCount();
        for (int i = 0; i < visibili; i++) {
            //Dal model: con una colonna trascinata altrove l'indice della vista non sarebbe più la plusvalenza
            Object o = modelloMovimenti.getValueAt(tabellaMovimenti.convertRowIndexToModel(i), M_PLUSVALENZA);
            if (o instanceof BigDecimal b) somma = somma.add(b);
        }
        int totale = modelloMovimenti.getRowCount();
        totaleVisibile.setText(visibili == totale
                ? totale + (totale == 1 ? " movimento" : " movimenti") + ", plusvalenza " + Principale_Dashboard.EuroConSegno(somma)
                : "Visibili " + visibili + " di " + totale + " movimenti, plusvalenza dei visibili " + Principale_Dashboard.EuroConSegno(somma));
    }

    /**
     * Righe alternate come le altre tabelle, importi con due decimali e quantità come sono (virgola italiana, senza zeri in coda),
     * tutti allineati a destra. Un solo componente disegna tutte le colonne: l'allineamento e il colore vanno reimpostati a ogni cella.
     *
     * @param quantita colonne del <b>modello</b> che sono quantità e non importi
     * @param colorate colonne del <b>modello</b> il cui segno si vede dal colore (verde guadagno, rosso perdita)
     */
    private static void Renderer(JTable t, Set<Integer> quantita, Set<Integer> colorate) {
        TableCellRenderer base = t.getDefaultRenderer(Object.class);
        TableCellRenderer celle = (tab, valore, sel, fuoco, riga, col) -> {
            int colonnaModello = tab.convertColumnIndexToModel(col);
            Object mostrato = valore;
            if (valore instanceof BigDecimal b) {
                mostrato = quantita.contains(colonnaModello) ? b.stripTrailingZeros().toPlainString().replace('.', ',')
                        : Funzioni.formattaBigDecimal(b, true);
            }
            Component c = base.getTableCellRendererComponent(tab, mostrato, sel, fuoco, riga, col);
            if (c instanceof JLabel l) {
                l.setHorizontalAlignment(valore instanceof BigDecimal || valore instanceof Integer ? SwingConstants.RIGHT : SwingConstants.LEADING);
                if (!sel) {
                    Color colore = tab.getForeground();
                    if (colorate.contains(colonnaModello) && valore instanceof BigDecimal b && b.signum() != 0) {
                        colore = b.signum() > 0 ? Tabelle.verdeScuro : Tabelle.rosso;
                    }
                    l.setForeground(colore);
                }
            }
            return c;
        };
        t.setDefaultRenderer(Object.class, celle);
        t.setDefaultRenderer(BigDecimal.class, celle);
        t.setDefaultRenderer(Integer.class, celle);
    }

    // ------------------------------------------------------------------------------------------------ note

    /** Le note in fondo: i token in euro, quelli E-Money che non lo sono e che cosa è l'imposta mostrata. Ogni frase va a capo. */
    static String TestoNote(Principale_PlusvalenzeAliquote.Risultato r) {
        StringBuilder sb = new StringBuilder();
        if (!r.elencoDisponibile) {
            sb.append("L'elenco dei token di moneta elettronica (EmoneyToken.json) non è disponibile: nessun token è risultato in euro.");
        } else {
            sb.append("Al 26%: ").append(r.tokenEuro.isEmpty() ? "nessuno." : elencoToken(r.tokenEuro)).append('\n');
            sb.append("Token di moneta elettronica ma non in euro (33%): ")
                    .append(r.tokenEmtNonEuro.isEmpty() ? "nessuno." : elencoToken(r.tokenEmtNonEuro)).append('\n');
            sb.append("Un token conta come in euro solo se è E-Money nelle opzioni alla data del movimento e l'elenco dei token lo dichiara denominato in euro.\n");
            sb.append("Il nome del token non basta.");
        }
        sb.append("\n\nL'imposta mostrata è un'indicazione: plusvalenza di ogni aliquota per l'aliquota stessa, con tutti gli anni insieme, e zero dove la somma è negativa.\n");
        sb.append("Non tiene conto di compensazioni fra le due aliquote o con minusvalenze di altri anni.\n");
        sb.append("Non tiene conto nemmeno delle regole del quadro RT dei singoli anni, per esempio la soglia dei 51.645,69 euro per gli anni fino al 2022.");
        return sb.toString();
    }

    private static String elencoToken(Map<String, Integer> token) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Integer> e : token.entrySet()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(e.getKey()).append(" (").append(e.getValue()).append(e.getValue() == 1 ? " movimento)" : " movimenti)");
        }
        return sb.append('.').toString();
    }
}
