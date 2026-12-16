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
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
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
    private static final String[] INTESTAZIONI_MOVIMENTI = {"Data", "Carta", "Tipo", "Descrizione", "Importo", "Dettaglio", "Categoria"};
    private static final int COLONNA_IMPORTO = 4;
    private static final int COLONNA_CATEGORIA = 6;
    private static final String PER_PERIODO = "Periodo";
    private static final String PER_CATEGORIA = "Categoria";

    private final Runnable aggiorna;
    /** Apre il dettaglio completo di un movimento del registro (con le note di ether.fi e MiniPay): lo fornisce {@code Principale} e lo chiama il pulsante del dialogo di dettaglio. */
    private final java.util.function.Consumer<String> apriMovimento;
    private final JComboBox<String> comboCarta = new JComboBox<>();
    private final JComboBox<String> comboAnno = new JComboBox<>();
    private final JComboBox<String> comboRaggruppa = new JComboBox<>(new String[]{PER_PERIODO, PER_CATEGORIA});
    private final JButton bottoneDaClassificare = new JButton("Da classificare");
    private final JButton bottoneAzzeraFiltri = new JButton("Azzera filtri");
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
    //Un sorter per tabella, per tutta la vita della tabella: il filtro per colonna di Tabelle si aggancia al primo che trova
    private final TableRowSorter<DefaultTableModel> ordineRiepilogo = new TableRowSorter<>(modelloRiepilogo);
    private final TableRowSorter<DefaultTableModel> ordineMovimenti = new TableRowSorter<>(modelloMovimenti);
    private Tabelle_PopupSelezioneMultipla popup;

    private List<Principale_Carte.Voce> voci = new ArrayList<>();
    /** Le righe della tabella dei movimenti, nell'ordine del modello: il menu delle categorie legge la riga da qui. */
    private final List<Principale_Carte.Voce> righeMovimenti = new ArrayList<>();
    private Principale_CarteCategorie.Regole regole = Principale_CarteCategorie.Regole.VUOTE;
    private Map<String, String> scelteCategorie = new java.util.HashMap<>();
    private boolean impostando;
    /** Vero mentre la tabella in alto si riempie: svuotarla toglie la selezione, e non è una scelta dell'utente. */
    private boolean riempiendoRiepilogo;
    /** Il periodo o la categoria scelti nella tabella in alto (il testo della prima colonna), {@code null} se nessuno: i movimenti sotto si limitano a quelli. */
    private String gruppoSelezionato;
    /** I movimenti di carta e anno scelti, prima del filtro sul gruppo: da qui si riempie la tabella sotto quando cambia la selezione in alto. */
    private List<Principale_Carte.Voce> scelteCorrenti = new ArrayList<>();

    /**
     * @param aggiorna eseguita dal pulsante <i>Aggiorna</i> (rilegge i movimenti e le righe della carta Crypto.com e del Fiat Wallet già caricate in memoria, non i file)
     * @param apriMovimento eseguita dal doppio clic su una riga che è un movimento del registro, con il suo ID
     */
    GUI_Carte(Runnable aggiorna, java.util.function.Consumer<String> apriMovimento) {
        super(new BorderLayout(0, 8));
        this.aggiorna = aggiorna;
        this.apriMovimento = apriMovimento;
        Costruisci();
    }

    private void Costruisci() {
        setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));

        JLabel titolo = new JLabel("Carte");
        titolo.setFont(titolo.getFont().deriveFont(Font.BOLD, titolo.getFont().getSize2D() * 1.7f));
        javax.swing.JTextArea spiegazione = GUI_Dashboard.TestoACapo("Le spese di tutte le carte in un elenco solo.\n"
                + "È un quadro informativo: non entra nei calcoli delle plusvalenze né nelle dichiarazioni.\n"
                + "La carta Crypto.com è una prepagata in euro e si legge dal suo file CSV: le sue spese non compaiono nel "
                + "«Cashout e spese» della Dashboard, perché quegli euro erano già usciti dal registro delle cripto.\n"
                + "Le altre carte spendono cripto e si leggono dai movimenti classificati come spesa con carta.");
        avviso.setForeground(Tabelle.rosso);
        nota.setForeground(UIManager.getColor("Label.disabledForeground"));

        comboCarta.addActionListener(e -> {
            if (!impostando) Ricalcola();
        });
        comboAnno.addActionListener(e -> {
            if (!impostando) Ricalcola();
        });
        cerca.setToolTipText("Mostra solo i movimenti che contengono il testo in una qualsiasi colonna");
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
        Icone.Imposta(bottoneAggiorna, "Aggiorna");
        bottoneAggiorna.addActionListener(e -> aggiorna.run());
        comboRaggruppa.setToolTipText("Totali della tabella in alto per periodo (anno, o mese con un anno scelto) o per categoria di spesa");
        comboRaggruppa.addActionListener(e -> {
            if (!impostando) Ricalcola();
        });
        Icone.Imposta(bottoneDaClassificare, "Classifica");
        bottoneDaClassificare.setToolTipText("<html>Gli esercenti a cui nessuna regola dà una categoria, dal più costoso.<br>"
                + "La categoria si sceglie anche col tasto destro su un movimento, e con il doppio clic se ne vede il dettaglio.</html>");
        bottoneDaClassificare.addActionListener(e -> ApriDaClassificare());
        Icone.Imposta(bottoneAzzeraFiltri, "ImbutoX");
        bottoneAzzeraFiltri.setToolTipText("<html>Toglie tutti i filtri: carta, anno, ricerca, filtri sulle colonne<br>e la riga scelta nella tabella in alto.</html>");
        bottoneAzzeraFiltri.addActionListener(e -> AzzeraFiltri());

        JPanel filtri = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 0));
        filtri.add(new JLabel("Carta"));
        filtri.add(comboCarta);
        filtri.add(new JLabel("Anno"));
        filtri.add(comboAnno);
        filtri.add(new JLabel("Raggruppa per"));
        filtri.add(comboRaggruppa);
        filtri.add(new JLabel("Cerca"));
        filtri.add(cerca);
        filtri.add(bottoneAzzeraFiltri);
        filtri.add(bottoneDaClassificare);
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

        //Intestazioni come le altre tabelle: somma delle righe visibili sotto il titolo, icona del filtro, tasto destro per filtrare.
        //Niente somma per il periodo (un anno sembrerebbe un numero) e per i testi dei movimenti
        tabellaRiepilogo.putClientProperty("ColonneSenzaSomma", java.util.Set.of(0));
        tabellaMovimenti.putClientProperty("ColonneSenzaSomma", java.util.Set.of(0, 1, 2, 3, 5, COLONNA_CATEGORIA));
        tabellaRiepilogo.setRowSorter(ordineRiepilogo);
        tabellaRiepilogo.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        tabellaRiepilogo.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !impostando && !riempiendoRiepilogo) CambiaGruppoSelezionato();
        });
        ordineMovimenti.setSortKeys(List.of(new RowSorter.SortKey(0, SortOrder.DESCENDING)));
        ordineMovimenti.addRowSorterListener(e -> AggiornaTotaleVisibile());
        tabellaMovimenti.setRowSorter(ordineMovimenti);
        Tabelle.Tabelle_InizializzaHeader(tabellaRiepilogo);
        Tabelle.Tabelle_InizializzaHeader(tabellaMovimenti);
        tabellaMovimenti.getColumnModel().getColumn(0).setPreferredWidth(130);
        tabellaMovimenti.getColumnModel().getColumn(1).setPreferredWidth(90);
        tabellaMovimenti.getColumnModel().getColumn(2).setPreferredWidth(130);
        tabellaMovimenti.getColumnModel().getColumn(3).setPreferredWidth(280);
        tabellaMovimenti.getColumnModel().getColumn(4).setPreferredWidth(90);
        tabellaMovimenti.getColumnModel().getColumn(5).setPreferredWidth(420);
        tabellaMovimenti.getColumnModel().getColumn(COLONNA_CATEGORIA).setPreferredWidth(220);
        ColoraTabelle();
        tabellaMovimenti.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2 && javax.swing.SwingUtilities.isLeftMouseButton(e)) ApriDettaglio(e);
            }

            @Override
            public void mousePressed(java.awt.event.MouseEvent e) {
                if (e.isPopupTrigger()) MenuCategoria(e);
            }

            @Override
            public void mouseReleased(java.awt.event.MouseEvent e) {
                if (e.isPopupTrigger()) MenuCategoria(e);
            }
        });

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
        //Regole e scelte si rileggono a ogni apertura: un file di regole nuovo ha effetto da solo
        regole = Principale_CarteCategorie.Carica();
        scelteCategorie = Principale_CarteCategorie.LeggiScelte();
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

        //Il totale non è più una riga: lo dà l'intestazione, e segue i filtri
        boolean perCategoria = PER_CATEGORIA.equals(comboRaggruppa.getSelectedItem());
        tabellaRiepilogo.getColumnModel().getColumn(0).setHeaderValue(perCategoria ? "Categoria" : "Periodo");
        tabellaRiepilogo.getTableHeader().repaint();
        riempiendoRiepilogo = true;
        Riempi(ordineRiepilogo, modelloRiepilogo, () -> {
            boolean perMese = AnnoScelto() != 0;
            Map<String, Principale_Carte.Totali> gruppi = perCategoria ? Principale_CarteCategorie.Raggruppa(scelte, this::Categoria)
                    : Principale_Carte.Raggruppa(scelte, perMese);
            for (Map.Entry<String, Principale_Carte.Totali> e : gruppi.entrySet()) {
                modelloRiepilogo.addRow(RigaRiepilogo(e.getKey(), e.getValue()));
            }
        });
        List<Principale_CarteCategorie.DaClassificare> daClassificare = Principale_CarteCategorie.DaClassificare(scelte, scelteCategorie, regole);
        bottoneDaClassificare.setText(daClassificare.isEmpty() ? "Da classificare" : "Da classificare (" + daClassificare.size() + ")");
        PreparaFiltri();
        Tabelle.Tabelle_FiltroColonne(tabellaRiepilogo, null, popup);
        riempiendoRiepilogo = false;
        scelteCorrenti = scelte;
        RipristinaSelezioneGruppo();
        RiempiMovimenti();
    }

    /** Il periodo (anno, o mese con un anno scelto) o la categoria in cui sta una riga, nel testo con cui la tabella in alto la chiama. */
    private String GruppoDi(Principale_Carte.Voce v) {
        if (PER_CATEGORIA.equals(comboRaggruppa.getSelectedItem())) return Categoria(v);
        String chiave = AnnoScelto() != 0 ? v.Mese() : (v.Anno() == 0 ? "" : Integer.toString(v.Anno()));
        return chiave.isEmpty() ? "senza data" : chiave;
    }

    /** Dopo un ricalcolo rimette la riga scelta in alto, se c'è ancora (e se il filtro per colonna non la nasconde), altrimenti la scelta cade. */
    private void RipristinaSelezioneGruppo() {
        impostando = true;
        try {
            tabellaRiepilogo.clearSelection();
            if (gruppoSelezionato == null) return;
            for (int r = 0; r < tabellaRiepilogo.getRowCount(); r++) {
                Object o = modelloRiepilogo.getValueAt(tabellaRiepilogo.convertRowIndexToModel(r), 0);
                if (o != null && gruppoSelezionato.equalsIgnoreCase(o.toString())) {
                    tabellaRiepilogo.setRowSelectionInterval(r, r);
                    return;
                }
            }
            gruppoSelezionato = null;
        } finally {
            impostando = false;
        }
    }

    /** Una riga scelta (o tolta) nella tabella in alto: i movimenti sotto passano a quelli del suo periodo o della sua categoria. */
    private void CambiaGruppoSelezionato() {
        int vista = tabellaRiepilogo.getSelectedRow();
        gruppoSelezionato = vista < 0 ? null
                : String.valueOf(modelloRiepilogo.getValueAt(tabellaRiepilogo.convertRowIndexToModel(vista), 0));
        RiempiMovimenti();
    }

    /** Riempie la tabella dei movimenti con quelli di carta e anno scelti, limitati al gruppo scelto in alto se c'è. */
    private void RiempiMovimenti() {
        righeMovimenti.clear();
        Riempi(ordineMovimenti, modelloMovimenti, () -> {
            for (Principale_Carte.Voce v : scelteCorrenti) {
                if (gruppoSelezionato != null && !gruppoSelezionato.equalsIgnoreCase(GruppoDi(v))) continue;
                righeMovimenti.add(v);
                modelloMovimenti.addRow(new Object[]{v.data(), v.carta(), v.tipo().Etichetta(), v.descrizione(), v.importo(), v.dettaglio(),
                    Categoria(v)});
            }
        });
        ApplicaRicerca();
    }

    /** Toglie tutti i filtri: carta e anno, ricerca, filtri per colonna di tutte e due le tabelle e la riga scelta in alto. */
    private void AzzeraFiltri() {
        impostando = true;
        try {
            comboCarta.setSelectedIndex(0);
            comboAnno.setSelectedIndex(0);
        } finally {
            impostando = false;
        }
        gruppoSelezionato = null;
        cerca.setText("");
        for (JTable t : new JTable[]{tabellaRiepilogo, tabellaMovimenti}) {
            Map<Integer, javax.swing.RowFilter<DefaultTableModel, Integer>> f = Tabelle.tableFilters.get(t);
            if (f != null) f.clear();
        }
        Ricalcola();
        tabellaRiepilogo.getTableHeader().repaint();
        tabellaMovimenti.getTableHeader().repaint();
    }

    /**
     * Riempie un modello senza ordinamento e senza filtro (con il sorter attivo ogni riga aggiunta rifarebbe l'ordine di tutte),
     * poi rimette l'ordine scelto. Il filtro lo riapplica {@code Tabelle_FiltroColonne}.
     */
    private static void Riempi(TableRowSorter<DefaultTableModel> sorter, DefaultTableModel modello, Runnable righe) {
        List<? extends RowSorter.SortKey> ordine = new ArrayList<>(sorter.getSortKeys());
        sorter.setRowFilter(null);
        sorter.setSortKeys(null);
        Tabelle.Funzioni_PulisciTabella(modello);
        righe.run();
        sorter.setSortKeys(ordine);
    }

    /** Il popup dei filtri per colonna vuole una finestra: si crea alla prima compilazione, quando la scheda è già in una finestra. */
    private void PreparaFiltri() {
        if (popup == null) popup = new Tabelle_PopupSelezioneMultipla(javax.swing.SwingUtilities.getWindowAncestor(this));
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

    private String Categoria(Principale_Carte.Voce v) {
        return Principale_CarteCategorie.Categoria(v, scelteCategorie, regole);
    }

    /**
     * Il menu del tasto destro su un movimento: le categorie del file, una scritta a mano, o il ritorno a quella automatica. La scelta vale
     * per l'esercente (tutti i suoi movimenti, rimborsi compresi) o, se l'esercente non si conosce, per il solo movimento.
     */
    private void MenuCategoria(java.awt.event.MouseEvent e) {
        int vista = tabellaMovimenti.rowAtPoint(e.getPoint());
        if (vista < 0) return;
        tabellaMovimenti.setRowSelectionInterval(vista, vista);
        int modello = tabellaMovimenti.convertRowIndexToModel(vista);
        if (modello < 0 || modello >= righeMovimenti.size()) return;
        Principale_Carte.Voce v = righeMovimenti.get(modello);
        javax.swing.JPopupMenu menu = new javax.swing.JPopupMenu();
        if (!Principale_CarteCategorie.Categorizzabile(v)) {
            javax.swing.JMenuItem no = new javax.swing.JMenuItem("Solo spese e rimborsi hanno una categoria");
            no.setEnabled(false);
            menu.add(no);
            menu.show(e.getComponent(), e.getX(), e.getY());
            return;
        }
        String chiave = Principale_CarteCategorie.Chiave(v);
        String esercente = Principale_CarteCategorie.Esercente(v);
        javax.swing.JMenuItem titolo = new javax.swing.JMenuItem(esercente.isEmpty() ? "Categoria di questo movimento (esercente sconosciuto)"
                : "Categoria per tutti i movimenti di «" + esercente + "»");
        titolo.setEnabled(false);
        menu.add(titolo);
        menu.addSeparator();
        String attuale = Categoria(v);
        java.util.LinkedHashSet<String> nomi = new java.util.LinkedHashSet<>(regole.Nomi());
        nomi.addAll(new java.util.TreeSet<>(scelteCategorie.values()));
        for (String nome : nomi) {
            javax.swing.JMenuItem voce = new javax.swing.JCheckBoxMenuItem(nome, nome.equals(attuale));
            voce.addActionListener(a -> CambiaCategoria(chiave, nome));
            menu.add(voce);
        }
        menu.addSeparator();
        javax.swing.JMenuItem altra = new javax.swing.JMenuItem("Altra categoria...");
        altra.addActionListener(a -> {
            String nome = Dialoghi.showInputDialog(this, "Nome della categoria", "Altra categoria",
                    javax.swing.JOptionPane.PLAIN_MESSAGE);
            if (nome != null && !nome.isBlank()) CambiaCategoria(chiave, nome.trim());
        });
        menu.add(altra);
        javax.swing.JMenuItem automatica = new javax.swing.JMenuItem("Torna alla categoria automatica");
        automatica.setEnabled(Principale_CarteCategorie.SceltaDallUtente(v, scelteCategorie));
        automatica.addActionListener(a -> CambiaCategoria(chiave, null));
        menu.add(automatica);
        Icone.AdattaIconeAlTema(menu);
        menu.show(e.getComponent(), e.getX(), e.getY());
    }

    /**
     * Doppio clic su un movimento: si apre sempre {@link GUI_CarteDettaglio}, con quello che l'elenco sa della riga. Se è una riga del
     * registro aggiunge i dati del movimento e il pulsante per aprirne il dettaglio completo (documenti di origine, prezzi, modifica).
     */
    private void ApriDettaglio(java.awt.event.MouseEvent e) {
        int vista = tabellaMovimenti.rowAtPoint(e.getPoint());
        if (vista < 0) return;
        int modello = tabellaMovimenti.convertRowIndexToModel(vista);
        if (modello < 0 || modello >= righeMovimenti.size()) return;
        Principale_Carte.Voce v = righeMovimenti.get(modello);
        java.awt.Window finestra = javax.swing.SwingUtilities.getWindowAncestor(this);
        String id = v.idMovimento();
        String[] movimento = id == null || id.isBlank() ? null : Principale.MappaCryptoWallet.get(id);
        if (movimento != null) {
            List<String[]> extra = Principale_Carte.DettagliMovimento(movimento, Principale.MappaCryptoWallet::get);
            GUI_CarteDettaglio.Mostra(finestra, v, Categoria(v), extra, () -> apriMovimento.accept(id));
        } else {
            GUI_CarteDettaglio.Mostra(finestra, v, Categoria(v));
        }
    }

    /** Salva subito la scelta e ricompone la scheda: filtri, ordine e raggruppamento restano. */
    void CambiaCategoria(String chiave, String categoria) {
        if (chiave == null || chiave.isBlank()) return;
        if (Principale_CarteCategorie.DA_CLASSIFICARE.equalsIgnoreCase(categoria == null ? "" : categoria.trim())) categoria = null;
        Principale_CarteCategorie.SalvaScelta(chiave, categoria);
        scelteCategorie = Principale_CarteCategorie.LeggiScelte();
        Ricalcola();
    }

    private void ApriDaClassificare() {
        List<Principale_Carte.Voce> scelte = Principale_Carte.Filtra(voci, CartaScelta(), AnnoScelto());
        GUI_CarteDaClassificare.Mostra(javax.swing.SwingUtilities.getWindowAncestor(this),
                Principale_CarteCategorie.DaClassificare(scelte, scelteCategorie, regole), regole.Nomi(), this::CambiaCategoria);
    }

    /** Ricerca libera in AND con i filtri per colonna, come nelle altre tabelle del programma. */
    private void ApplicaRicerca() {
        PreparaFiltri();
        Tabelle.Tabelle_FiltroColonne(tabellaMovimenti, cerca, popup);
        AggiornaTotaleVisibile();
    }

    /** La somma con il segno delle righe che si vedono: con una ricerca («Amazon») dice quanto si è speso lì. */
    private void AggiornaTotaleVisibile() {
        BigDecimal somma = BigDecimal.ZERO;
        int n = tabellaMovimenti.getRowCount();
        for (int i = 0; i < n; i++) {
            //Dal model: con una colonna trascinata altrove l'indice 4 della vista non sarebbe più l'importo
            Object o = modelloMovimenti.getValueAt(tabellaMovimenti.convertRowIndexToModel(i), COLONNA_IMPORTO);
            if (o instanceof BigDecimal b) somma = somma.add(b);
        }
        totaleVisibile.setText((gruppoSelezionato == null ? "" : "Solo «" + gruppoSelezionato + "» (scelto nella tabella in alto). ")
                + "Righe visibili: " + n + ", somma con il segno " + Principale_Dashboard.EuroConSegno(somma)
                + " (le uscite sono negative, ricariche e rimborsi positivi)");
    }
}
