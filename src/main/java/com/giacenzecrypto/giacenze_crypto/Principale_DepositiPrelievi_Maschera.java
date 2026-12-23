package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.ButtonGroup;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JToggleButton;
import javax.swing.JViewport;
import javax.swing.RowFilter;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;
import javax.swing.table.TableColumnModel;
import javax.swing.table.TableRowSorter;

/**
 * La disposizione della scheda <i>Classificazione Depositi/Prelievi</i> (22/12/2026): a sinistra l'elenco, a destra il movimento scelto
 * con i suoi dati, la controparte probabile o i movimenti collegati, e le azioni.
 *
 * <p>Come {@link Principale_GiacenzeaData_Maschera}: i componenti restano quelli di {@code initComponents()} con i loro gestori, qui
 * cambia solo dove stanno. Un componente nuovo della scheda va aggiunto a {@link Componenti} <b>e</b> in
 * {@code Principale.DepositiPrelievi_CostruisciMaschera}, altrimenti non compare ({@code Principale_DepositiPrelievi_MascheraTest}).</p>
 *
 * <p>Tre regole da non rompere:</p>
 * <ul>
 * <li><b>Date, numeri e classificazioni in italiano sono solo disegno</b> ({@link Disegno}): il modello dell'elenco resta com'era, perché
 * l'assegnazione automatica, la ricerca SCAM e i filtri per colonna leggono da lì.</li>
 * <li><b>Il selettore Tutti / Depositi / Prelievi è un filtro di riga</b> (chiave {@link #FILTRO_VERSO} in {@code Tabelle.tableFilters}):
 * toglie le righe dalla vista e non dal modello, quindi l'assegnazione automatica vede sempre tutt'e due i versi.</li>
 * <li><b>La controparte probabile è un'indicazione</b>: non si seleziona e non classifica niente.</li>
 * </ul>
 */
final class Principale_DepositiPrelievi_Maschera {

    /** I componenti della scheda, creati da {@code initComponents()}. Il vecchio scorrimento dei movimenti correlati non serve più. */
    static final class Componenti {
        JPanel pannello;
        JScrollPane scrollElenco;
        JTable elenco;
        JLabel correlatiLabel;
        JTable correlati;
        JLabel walletLabel;
        JComboBox<String> walletCombo;
        JLabel tokenLabel;
        JComboBox<String> tokenCombo;
        JCheckBox classificati;
        JCheckBox fiat;
        JButton assegnazioneAutomatica;
        JButton classifica;
        JButton creaOpposto;
        JButton dettaglioDefi;
        JButton scam;
        JButton duplica;
        JButton scamAuto;
        JButton colonne;
        JButton guida;
    }

    /** Colonne del modello dell'elenco. */
    private static final int COL_ID = 0, COL_DATA = 1, COL_WALLET = 2, COL_TIPO = 3, COL_MONETA = 4, COL_QTA = 5, COL_CLASSE = 6, COL_VALORE = 7,
            COL_GRUPPO = 10;

    /** La chiave del filtro del verso fra i filtri per colonna: nessuna colonna ha questo indice, quindi nessuna intestazione si accende. */
    static final int FILTRO_VERSO = -1;

    /** Ci sta il titolo con la somma su due righe, come succede sotto Valore quando la finestra è stretta. */
    static final int ALTEZZA_INTESTAZIONE = 52;
    private static final int LARGHEZZA_SCHEDA = 402;
    /** Oltre queste righe l'elenco della scheda di destra si ferma e dice quante ne mancano. */
    static final int MASSIMO_VOCI = 30;

    private final Componenti c;
    private final JToggleButton[] versi = {new JToggleButton("Tutti", true), new JToggleButton("Depositi"), new JToggleButton("Prelievi")};
    private final JLabel fatti = Grande(" ", 0f), resto = new JLabel(" ");
    private final JProgressBar avanzamento = new JProgressBar();

    private final Pastiglia pastigliaVerso = new Pastiglia(), pastigliaStato = new Pastiglia();
    private final JPanel pastiglie = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
    private final Component spazioPastiglie = Box.createHorizontalStrut(8);
    private final JLabel importo = Grande(" ", 10f), valore = new JLabel(" ");
    private final Map<String, JLabel> dati = new HashMap<>();
    private final JPanel griglia = new JPanel(new GridLayout(3, 2, 14, 6));
    private final JTextArea aiuto = GUI_Dashboard.TestoACapo("");
    private final JLabel notaVoci = new JLabel(" ");
    private JPanel schedaVoci;
    private final VoceCorrelata disegnoVoci = new VoceCorrelata();

    /** ID del movimento → ID delle controparti probabili, {@code null} finché il primo calcolo non è finito. */
    private Map<String, List<String>> controparti;
    private Principale_DepositiPrelievi_Vista.Conteggi conteggi = new Principale_DepositiPrelievi_Vista.Conteggi();
    private boolean caricamento = false;
    private final Set<String> sceltiPrima = new HashSet<>();
    private Point posizionePrima = new Point();

    private Principale_DepositiPrelievi_Maschera(Componenti c) {
        this.c = c;
    }

    static Principale_DepositiPrelievi_Maschera Ricostruisci(Componenti c) {
        Principale_DepositiPrelievi_Maschera m = new Principale_DepositiPrelievi_Maschera(c);
        m.Costruisci();
        return m;
    }

    // ------------------------------------------------------------------------------------------------ costruzione

    private void Costruisci() {
        for (JButton b : new JButton[] {c.assegnazioneAutomatica, c.classifica, c.creaOpposto, c.dettaglioDefi, c.scam, c.duplica, c.scamAuto,
            c.colonne, c.guida}) {
            b.setPreferredSize(null);
            b.setMinimumSize(null);
            b.setMaximumSize(null);
            b.setBackground(null);
            b.setFont(UIManager.getFont("Button.font"));
        }

        JPanel d = c.pannello;
        d.removeAll();
        d.setLayout(new BorderLayout(0, 12));
        d.setBorder(BorderFactory.createEmptyBorder(14, 18, 12, 18));

        JPanel sotto = Bordo(0, 10);
        sotto.add(Riquadro(Filtri(), 12), BorderLayout.NORTH);
        sotto.add(Avanzamento(), BorderLayout.CENTER);
        JPanel alto = Bordo(0, 12);
        alto.add(Testata(), BorderLayout.NORTH);
        alto.add(sotto, BorderLayout.CENTER);
        d.add(alto, BorderLayout.NORTH);

        PreparaElenco();
        JPanel centro = Bordo(14, 0);
        centro.add(c.scrollElenco, BorderLayout.CENTER);
        centro.add(Destra(), BorderLayout.EAST);
        d.add(centro, BorderLayout.CENTER);

        AggiornaConteggi(conteggi);
        AggiornaScheda();
    }

    private JPanel Testata() {
        JPanel titoli = Bordo(0, 2);
        titoli.add(Grande("Classificazione depositi e prelievi", 6f), BorderLayout.NORTH);
        titoli.add(MascheraUI.EtichettaPiccola("Per ogni deposito e prelievo si indica da dove arriva o dove va."), BorderLayout.CENTER);
        JPanel t = Bordo(12, 0);
        t.add(titoli, BorderLayout.CENTER);
        t.add(Fila(4, Piatto(c.scamAuto, "Cerca SCAM", "Verifica i token dei movimenti in elenco e propone quelli sospetti"),
                Piatto(c.colonne, "Colonne", "Scegli quali colonne mostrare nell'elenco e in quale ordine"),
                Piatto(c.guida, "Guida", "Apre il manuale della classificazione")), BorderLayout.EAST);
        return t;
    }

    private JPanel Filtri() {
        JPanel f = new JPanel(new GridBagLayout());
        f.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.anchor = GridBagConstraints.SOUTHWEST;
        g.insets = new Insets(0, 0, 0, 12);
        f.add(CampoFiltro(c.walletLabel, "Wallet", c.walletCombo, 190), g);
        f.add(CampoFiltro(c.tokenLabel, "Token", c.tokenCombo, 110), g);
        f.add(Selettore(), g);
        c.classificati.setText("Anche i già classificati");
        c.classificati.setToolTipText("Mostra in elenco anche i depositi e i prelievi che hanno già una classificazione");
        c.fiat.setText("Anche i FIAT");
        c.fiat.setToolTipText("Mostra anche i depositi e i prelievi in euro e nelle altre valute, da classificare solo per collegare un giroconto");
        g.insets = new Insets(0, 0, 0, 8);
        for (JCheckBox casella : new JCheckBox[] {c.classificati, c.fiat}) {
            JToggleButton p = Principale_GiacenzeaData_Maschera.Pillola(casella);
            p.setPreferredSize(new Dimension(p.getPreferredSize().width, 30));
            f.add(p, g);
        }
        g.weightx = 1;
        f.add(Box.createHorizontalGlue(), g);
        g.weightx = 0;
        g.insets = new Insets(0, 0, 0, 0);
        c.assegnazioneAutomatica.setText("Assegnazione automatica");
        c.assegnazioneAutomatica.setToolTipText("Cerca da solo i trasferimenti fra i tuoi wallet e gli altri movimenti che si riconoscono con certezza");
        c.assegnazioneAutomatica.setPreferredSize(new Dimension(c.assegnazioneAutomatica.getPreferredSize().width, 32));
        f.add(c.assegnazioneAutomatica, g);
        return f;
    }

    private static JPanel CampoFiltro(JLabel etichetta, String testo, JComponent campo, int larghezza) {
        JLabel modello = MascheraUI.EtichettaPiccola(testo);
        etichetta.setText(testo);
        etichetta.setFont(modello.getFont());
        etichetta.setForeground(modello.getForeground());
        etichetta.setLabelFor(campo);
        int altezza = Math.max(28, campo.getPreferredSize().height);
        campo.setPreferredSize(new Dimension(larghezza, altezza));
        campo.setMinimumSize(new Dimension(100, altezza));
        JPanel f = Bordo(0, 3);
        f.add(etichetta, BorderLayout.NORTH);
        f.add(campo, BorderLayout.CENTER);
        return f;
    }

    /** Tutti / Depositi / Prelievi, con quante righe ha ognuno. */
    private JPanel Selettore() {
        JPanel s = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        s.setOpaque(false);
        ButtonGroup gruppo = new ButtonGroup();
        for (int i = 0; i < versi.length; i++) {
            final int scelta = i;
            JToggleButton b = versi[i];
            b.putClientProperty("JButton.buttonType", "square");
            b.putClientProperty("JButton.segmentPosition", i == 0 ? "first" : i == versi.length - 1 ? "last" : "middle");
            b.putClientProperty("FlatLaf.style", "selectedBackground: " + Esa(Misto(MascheraUI.ColoreScheda(), Accento(), 0.74)));
            b.addActionListener(e -> FiltraVerso(scelta));
            gruppo.add(b);
            s.add(b);
        }
        return s;
    }

    private JPanel Avanzamento() {
        avanzamento.setPreferredSize(new Dimension(260, 8));
        JPanel r = new JPanel(new FlowLayout(FlowLayout.LEFT, 14, 0));
        r.setOpaque(false);
        r.setBorder(BorderFactory.createEmptyBorder(0, -14, 0, 0));
        String spiegazione = "Depositi e prelievi cripto del wallet e del token scelti nei filtri, senza i FIAT";
        for (JComponent x : new JComponent[] {fatti, avanzamento, resto}) {
            x.setToolTipText(spiegazione);
            r.add(x);
        }
        return r;
    }

    private void PreparaElenco() {
        JTable t = c.elenco;
        t.setRowHeight(Math.max(26, t.getFontMetrics(t.getFont()).getHeight() + 8));
        t.setShowVerticalLines(false);
        t.setIntercellSpacing(new Dimension(0, 1));
        //La somma delle quantità ha senso solo se le righe visibili hanno la stessa moneta
        t.putClientProperty("QtaPerToken", Map.of(COL_QTA, COL_MONETA));
        t.getTableHeader().setPreferredSize(new Dimension(t.getColumnModel().getTotalColumnWidth(), ALTEZZA_INTESTAZIONE));
        //Anche una selezione fatta dal programma o persa con un filtro deve arrivare alla scheda di destra, non solo il clic
        t.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) AggiornaScheda();
        });
        c.scrollElenco.getViewport().addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                AdattaScorrimento();
            }
        });
    }

    /**
     * Con le colonne del predefinito l'elenco sta nella larghezza che c'è. Se l'utente ne aggiunge fino a non farle più stare ai minimi,
     * l'elenco scorre in orizzontale invece di nascondere le ultime.
     */
    void AdattaScorrimento() {
        TableColumnModel m = c.elenco.getColumnModel();
        int minimo = 0, comodo = 0;
        for (int i = 0; i < m.getColumnCount(); i++) {
            minimo += m.getColumn(i).getMinWidth();
            comodo += m.getColumn(i).getPreferredWidth();
        }
        int spazio = c.scrollElenco.getViewport().getWidth();
        if (spazio <= 0) return;
        boolean scorre = minimo > spazio;
        int modo = scorre ? JTable.AUTO_RESIZE_OFF : JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS;
        if (c.elenco.getAutoResizeMode() != modo) c.elenco.setAutoResizeMode(modo);
        Dimension testa = c.elenco.getTableHeader().getPreferredSize();
        c.elenco.getTableHeader().setPreferredSize(new Dimension(scorre ? comodo : spazio, Math.max(ALTEZZA_INTESTAZIONE, testa.height)));
        c.elenco.getTableHeader().revalidate();
    }

    /** La colonna di destra: il movimento, gli altri movimenti e le azioni. Si costruisce una volta, {@link #AggiornaScheda} la riempie. */
    private JScrollPane Destra() {
        pastiglie.setOpaque(false);
        pastiglie.add(pastigliaVerso);
        pastiglie.add(spazioPastiglie);
        pastiglie.add(pastigliaStato);
        griglia.setOpaque(false);
        for (String nome : new String[] {"Data e ora", "Exchange / Wallet", "Gruppo wallet", "Dettaglio DeFi/CSV", "Controparte", "Note"}) {
            JLabel v = Testuale(new JLabel("-"));
            v.setPreferredSize(new Dimension(10, v.getPreferredSize().height));
            dati.put(nome, v);
            griglia.add(MascheraUI.Campo(nome, v));
        }
        Testuale(importo);
        aiuto.setForeground(MascheraUI.ColoreSecondario());
        Primario(c.classifica);
        JPanel movimento = Riquadro(MascheraUI.Colonna(8, pastiglie, importo, valore, aiuto, griglia, c.classifica), 12);

        JTable t = c.correlati;
        t.setAutoCreateColumnsFromModel(false);
        TableColumnModel m = t.getColumnModel();
        while (m.getColumnCount() > 0) m.removeColumn(m.getColumn(0));
        TableColumn unica = new TableColumn(COL_ID);
        unica.setCellRenderer(disegnoVoci);
        m.addColumn(unica);
        t.setShowGrid(false);
        t.setIntercellSpacing(new Dimension(0, 0));
        t.setBackground(MascheraUI.ColoreScheda());
        t.setToolTipText("");
        c.correlatiLabel.setFont(c.correlatiLabel.getFont().deriveFont(Font.BOLD, Math.max(10f, UIManager.getFont("Label.font").getSize2D() - 1.5f)));
        c.correlatiLabel.setForeground(MascheraUI.ColoreSecondario());
        notaVoci.setForeground(MascheraUI.ColoreSecondario());
        JPanel voci = Bordo(0, 6);
        voci.add(c.correlatiLabel, BorderLayout.NORTH);
        voci.add(t, BorderLayout.CENTER);
        voci.add(notaVoci, BorderLayout.SOUTH);
        schedaVoci = Riquadro(voci, 10);

        JPanel azioni = new JPanel(new GridLayout(2, 2, 8, 8));
        azioni.setOpaque(false);
        Azione(azioni, c.creaOpposto, "Crea mov. opposto", "Crea il movimento opposto su un altro wallet");
        Azione(azioni, c.dettaglioDefi, "Dettaglio DeFi", "Apre la transazione sull'explorer della blockchain");
        Azione(azioni, c.scam, "Identifica come SCAM", "Marca come SCAM i token dei movimenti selezionati");
        Azione(azioni, c.duplica, "Duplica", "Crea una copia del movimento selezionato");
        Icone.Imposta(c.duplica, "Copia");

        JPanel colonna = new Colonna();
        colonna.add(MascheraUI.Colonna(10, movimento, schedaVoci, MascheraUI.Scheda("Altre azioni", azioni, null)), BorderLayout.NORTH);
        JScrollPane s = new JScrollPane(colonna, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        s.setBorder(BorderFactory.createEmptyBorder());
        s.setOpaque(false);
        s.getViewport().setOpaque(false);
        s.getVerticalScrollBar().setUnitIncrement(24);
        s.setPreferredSize(new Dimension(LARGHEZZA_SCHEDA, 100));
        s.setMinimumSize(new Dimension(LARGHEZZA_SCHEDA, 100));
        return s;
    }

    private static void Azione(JPanel dove, JButton b, String testo, String suggerimento) {
        b.setText(testo);
        b.setToolTipText(suggerimento);
        b.setHorizontalAlignment(SwingConstants.LEFT);
        b.setPreferredSize(new Dimension(10, 34));
        dove.add(b);
    }

    // ------------------------------------------------------------------------------------------------ dati

    /** Da chiamare prima di svuotare l'elenco: ricorda le righe scelte e il punto dello scorrimento. */
    void InizioCaricamento() {
        caricamento = true;
        sceltiPrima.clear();
        for (int r : c.elenco.getSelectedRows()) sceltiPrima.add(Id(r));
        posizionePrima = new Point(c.scrollElenco.getViewport().getViewPosition());
    }

    /**
     * Da chiamare dopo aver riempito l'elenco. Le righe scelte prima, se ci sono ancora, restano scelte e l'elenco resta dov'era: dopo
     * una classificazione si riprende dal punto in cui si stava lavorando. Una riga che non c'è più non ne sceglie un'altra al suo posto.
     */
    void FineCaricamento(Principale_DepositiPrelievi_Vista.Conteggi nuovi) {
        try {
            ApplicaDisegno();
            if (!sceltiPrima.isEmpty()) {
                var selezione = c.elenco.getSelectionModel();
                selezione.setValueIsAdjusting(true);
                for (int r = 0; r < c.elenco.getRowCount(); r++) {
                    if (sceltiPrima.contains(Id(r))) selezione.addSelectionInterval(r, r);
                }
                selezione.setValueIsAdjusting(false);
            }
            AggiornaConteggi(nuovi);
        } finally {
            caricamento = false;
        }
        AggiornaScheda();
        SwingUtilities.invokeLater(() -> {
            JViewport v = c.scrollElenco.getViewport();
            c.scrollElenco.validate();
            int massimo = Math.max(0, c.elenco.getHeight() - v.getExtentSize().height);
            v.setViewPosition(new Point(posizionePrima.x, Math.min(posizionePrima.y, massimo)));
        });
    }

    /** Il risultato della ricerca in background: ID del movimento → ID delle controparti probabili. */
    void ImpostaControparti(Map<String, List<String>> trovate) {
        controparti = trovate;
        c.elenco.repaint();
        AggiornaScheda();
    }

    private void AggiornaConteggi(Principale_DepositiPrelievi_Vista.Conteggi nuovi) {
        conteggi = nuovi;
        fatti.setText(nuovi.testoFatti());
        resto.setText(nuovi.testoResto());
        resto.setForeground(nuovi.daClassificare == 0 ? Principale_GiacenzeaData_Maschera.Verde() : Principale_GiacenzeaData_Maschera.Arancio());
        avanzamento.setVisible(nuovi.totale() > 0);
        avanzamento.setMaximum(Math.max(1, nuovi.totale()));
        avanzamento.setValue(nuovi.classificati);
        int prelievi = 0, tutti = c.elenco.getModel().getRowCount();
        for (int r = 0; r < tutti; r++) {
            if (Principale_DepositiPrelievi_Vista.Prelievo(c.elenco.getModel().getValueAt(r, COL_ID).toString())) prelievi++;
        }
        versi[0].setText("Tutti " + tutti);
        versi[1].setText("Depositi " + (tutti - prelievi));
        versi[2].setText("Prelievi " + prelievi);
        for (JToggleButton b : versi) {
            b.setPreferredSize(null);
            b.setPreferredSize(new Dimension(b.getPreferredSize().width, 30));
        }
        c.pannello.revalidate();
    }

    /** Mostra solo un verso: 0 tutti, 1 depositi, 2 prelievi. Le righe nascoste restano nel modello. */
    @SuppressWarnings("unchecked")
    void FiltraVerso(int scelta) {
        Map<Integer, RowFilter<DefaultTableModel, Integer>> filtri = Tabelle.tableFilters.computeIfAbsent(c.elenco, k -> new HashMap<>());
        if (scelta == 0) {
            filtri.remove(FILTRO_VERSO);
        } else {
            boolean prelievi = scelta == 2;
            filtri.put(FILTRO_VERSO, new RowFilter<>() {
                @Override
                public boolean include(RowFilter.Entry<? extends DefaultTableModel, ? extends Integer> riga) {
                    return Principale_DepositiPrelievi_Vista.Prelievo(riga.getStringValue(COL_ID)) == prelievi;
                }
            });
        }
        //senza ordinatore l'elenco non è ancora stato riempito: il filtro si applica al primo caricamento
        if (c.elenco.getRowSorter() instanceof TableRowSorter<?> s) {
            Tabelle.Tabelle_applyCombinedFilter(c.elenco, (TableRowSorter<DefaultTableModel>) s, "");
        }
    }

    private String Id(int rigaVista) {
        return c.elenco.getModel().getValueAt(c.elenco.convertRowIndexToModel(rigaVista), COL_ID).toString();
    }

    private static boolean DaClassificare(String[] v) {
        return v[18] == null || v[18].isBlank();
    }

    /** Le controparti probabili ancora valide: una classificata dopo la ricerca non lo è più. */
    private List<String[]> ContropartiDi(String id) {
        List<String[]> l = new ArrayList<>();
        List<String> trovate = controparti == null ? null : controparti.get(id);
        if (trovate == null) return l;
        for (String x : trovate) {
            String[] v = Principale.MappaCryptoWallet.get(x);
            if (v != null && DaClassificare(v)) l.add(v);
        }
        return l;
    }

    // ------------------------------------------------------------------------------------------------ scheda di destra

    /** Riempie la scheda di destra con le righe scelte. Gira sul thread grafico. */
    void AggiornaScheda() {
        if (caricamento) return;
        List<String[]> scelti = new ArrayList<>();
        int prima = -1;
        for (int r : c.elenco.getSelectedRows()) {
            String[] v = Principale.MappaCryptoWallet.get(Id(r));
            if (v == null) continue;
            if (scelti.isEmpty()) prima = r;
            scelti.add(v);
        }
        boolean uno = scelti.size() == 1;
        boolean cripto = scelti.stream().anyMatch(v -> Funzioni.isDepositoPrelievoClassificabile(null, v, false));
        c.classifica.setEnabled(!scelti.isEmpty() && scelti.stream().allMatch(v -> Funzioni.isDepositoPrelievoClassificabile(null, v, true)));
        c.scam.setEnabled(cripto);
        c.dettaglioDefi.setEnabled(uno && cripto);
        c.creaOpposto.setEnabled(uno);
        c.duplica.setEnabled(uno);
        pastiglie.setVisible(!scelti.isEmpty());
        valore.setVisible(!scelti.isEmpty());
        aiuto.setVisible(scelti.isEmpty());
        griglia.setVisible(uno);
        schedaVoci.setVisible(!scelti.isEmpty());
        if (scelti.isEmpty()) MostraVuota();
        else if (uno) MostraUno(scelti.get(0), c.elenco.convertRowIndexToModel(prima));
        else MostraPiu(scelti);
        c.pannello.revalidate();
        c.pannello.repaint();
    }

    private void MostraVuota() {
        boolean righe = c.elenco.getRowCount() > 0;
        Importo(righe ? "Nessun movimento selezionato" : "Nessun movimento in elenco", 3f, UIManager.getColor("Label.foreground"));
        aiuto.setText(righe ? "Seleziona una riga dell'elenco per vederne i dati e classificarla.\nCon Ctrl o Maiusc ne selezioni più di una insieme."
                : conteggi.totale() > 0 && conteggi.daClassificare == 0
                        ? "I depositi e i prelievi di questi filtri sono tutti classificati.\nPer rivederli attiva Anche i già classificati."
                        : "Con questi filtri non c'è nessun deposito o prelievo da mostrare.");
        c.classifica.setText("Classifica movimento");
        MostraVoci("", List.of(), null, "");
    }

    private void MostraUno(String[] v, int rigaModello) {
        boolean prelievo = Principale_DepositiPrelievi_Vista.Prelievo(v[0]), daFare = DaClassificare(v);
        boolean fiat = GUI_ClassificazioneMovimento.isFiat(v[0]);
        pastigliaVerso.Di(Principale_DepositiPrelievi_Vista.Tipo(v[0], v[5]), Verso(prelievo));
        pastigliaStato.Di(TestoStato(v[18], fiat), !daFare ? Principale_GiacenzeaData_Maschera.Verde()
                : fiat ? MascheraUI.ColoreSecondario() : Principale_GiacenzeaData_Maschera.Arancio());
        pastigliaStato.setToolTipText(Suggerimento(v[18]));
        spazioPastiglie.setVisible(true);
        String quantita = Principale_DepositiPrelievi_Vista.Quantita(v);
        Importo(quantita, quantita.length() > 30 ? 0f : quantita.length() > 20 ? 4f : 10f, Verso(prelievo));
        String euro = Principale_DepositiPrelievi_Vista.Valore(v[15], v[32]);
        valore.setText(euro.equals(Principale_DepositiPrelievi_Vista.SENZA_PREZZO) ? "Senza prezzo" : euro + " alla data del movimento");
        Dato("Data e ora", Principale_DepositiPrelievi_Vista.DataItaliana(FunzioniDate.DataOraAlSecondo(v)), "");
        Dato("Exchange / Wallet", Principale_DepositiPrelievi_Vista.WalletCorto(v[3]), v[3]);
        Dato("Gruppo wallet", String.valueOf(c.elenco.getModel().getValueAt(rigaModello, COL_GRUPPO)), null);
        Dato("Dettaglio DeFi/CSV", v[7], null);
        Dato("Controparte", Principale_DepositiPrelievi_Vista.WalletCorto(v[30]), v[30]);
        Dato("Note", v[21], null);
        c.classifica.setText(daFare ? "Classifica movimento" : "Cambia classificazione");

        List<String[]> collegati = Principale_DepositiPrelievi_Vista.Collegati(v, Principale.MappaCryptoWallet);
        if (!daFare || !collegati.isEmpty()) {
            MostraVoci("Movimenti collegati", collegati, v, "Nessun movimento collegato");
        } else {
            List<String[]> trovate = ContropartiDi(v[0]);
            MostraVoci(trovate.size() > 1 ? "Possibili controparti" : "Possibile controparte", trovate, v,
                    controparti == null ? "Ricerca in corso" : "Nessun movimento opposto simile entro 24 ore");
        }
    }

    private void MostraPiu(List<String[]> scelti) {
        var t = Principale_DepositiPrelievi_Vista.Totali(scelti);
        pastigliaVerso.Di(Principale_DepositiPrelievi_Vista.Conta(t.prelievi(), "prelievo", "prelievi"), Verso(true));
        pastigliaVerso.setVisible(t.prelievi() > 0);
        pastigliaStato.Di(Principale_DepositiPrelievi_Vista.Conta(t.depositi(), "deposito", "depositi"), Verso(false));
        pastigliaStato.setVisible(t.depositi() > 0);
        spazioPastiglie.setVisible(t.prelievi() > 0 && t.depositi() > 0);
        Importo(t.quanti() + " movimenti selezionati", 6f, UIManager.getColor("Label.foreground"));
        valore.setText(Principale_GiacenzeaData_Maschera.Euro(t.valore()) + " in totale");
        c.classifica.setText("Classifica " + t.quanti() + " movimenti");
        MostraVoci("Selezione", scelti, null, "");
    }

    private void Importo(String testo, float inPiu, Color colore) {
        Font f = UIManager.getFont("Label.font");
        importo.setFont(f.deriveFont(Font.BOLD, f.getSize2D() + inPiu));
        importo.setText(testo);
        importo.setToolTipText(testo.length() > 30 ? Suggerimento(testo) : null);
        importo.setForeground(colore);
    }

    /** @param intero il testo del suggerimento, {@code null} per ripetere il valore */
    private void Dato(String nome, String testo, String intero) {
        JLabel l = dati.get(nome);
        l.setText(testo == null || testo.isBlank() ? "-" : testo.replaceAll("\\s+", " "));
        l.setToolTipText(Suggerimento(intero == null ? testo : intero));
    }

    /**
     * L'elenco breve sotto il movimento.
     * @param riferimento il movimento scelto, da cui si misurano tempo e valore, {@code null} nella selezione di più righe
     */
    private void MostraVoci(String titolo, List<String[]> voci, String[] riferimento, String nessuna) {
        DefaultTableModel m = (DefaultTableModel) c.correlati.getModel();
        Tabelle.Funzioni_PulisciTabella(m);
        c.correlatiLabel.setText(titolo.toUpperCase());
        disegnoVoci.riferimento = riferimento;
        for (String[] v : voci.subList(0, Math.min(MASSIMO_VOCI, voci.size()))) m.addRow(v.clone());
        if (m.getRowCount() > 0) c.correlati.setRowHeight(disegnoVoci.Altezza(c.correlati));
        c.correlati.setVisible(m.getRowCount() > 0);
        int altri = voci.size() - m.getRowCount();
        notaVoci.setText(voci.isEmpty() ? nessuna : altri == 1 ? "E un altro movimento" : "E altri " + altri + " movimenti");
        notaVoci.setVisible(voci.isEmpty() || altri > 0);
    }

    // ------------------------------------------------------------------------------------------------ disegno dell'elenco

    /** Mette il disegno italiano sopra il renderer dell'elenco. Va richiamato dopo {@code Tabelle.ColoraRigheTabellaCrypto}, che lo rimette. */
    void ApplicaDisegno() {
        TableCellRenderer base = c.elenco.getDefaultRenderer(Object.class);
        if (!(base instanceof Disegno)) c.elenco.setDefaultRenderer(Object.class, new Disegno(base));
    }

    private static String TestoStato(String campo18, boolean fiat) {
        if (campo18 != null && !campo18.isBlank()) return Principale_DepositiPrelievi_Vista.Classificazione(campo18);
        return fiat ? "Non classificato" : "Da classificare";
    }

    /** Solo resa a video: il valore della cella nel modello non cambia mai. */
    final class Disegno extends DefaultTableCellRenderer {
        private static final long serialVersionUID = 1L;
        private final transient TableCellRenderer base;
        private final CellaPastiglia cella = new CellaPastiglia();

        Disegno(TableCellRenderer base) {
            this.base = base;
        }

        @Override
        public Component getTableCellRendererComponent(JTable t, Object valoreCella, boolean scelta, boolean fuoco, int riga, int colonna) {
            int m = t.convertColumnIndexToModel(colonna);
            int rigaModello = t.convertRowIndexToModel(riga);
            String id = String.valueOf(t.getModel().getValueAt(rigaModello, COL_ID));
            String grezzo = valoreCella == null ? "" : valoreCella.toString();
            String testo = grezzo;
            boolean senzaPrezzo = false;
            switch (m) {
                case COL_DATA -> testo = Principale_DepositiPrelievi_Vista.DataItaliana(grezzo);
                case COL_WALLET -> testo = Principale_DepositiPrelievi_Vista.WalletCorto(grezzo);
                case COL_TIPO -> testo = Principale_DepositiPrelievi_Vista.Tipo(id, grezzo);
                case COL_QTA -> {
                    String f = FormatoNumeri.Formatta(grezzo, FormatoNumeri.Tipo.QUANTITA);
                    if (f != null) testo = f;
                }
                case COL_VALORE -> {
                    //il movimento si cerca solo per uno zero, per distinguere un prezzo assente da uno confermato a zero
                    String[] v = Principale_DepositiPrelievi_Vista.Numero(grezzo).signum() == 0 ? Principale.MappaCryptoWallet.get(id) : null;
                    testo = Principale_DepositiPrelievi_Vista.Valore(grezzo, v == null ? null : v[32]);
                    senzaPrezzo = testo.equals(Principale_DepositiPrelievi_Vista.SENZA_PREZZO);
                }
                default -> {
                }
            }
            Component comp = base.getTableCellRendererComponent(t, testo, scelta, false, riga, colonna);
            if (m == COL_CLASSE) {
                boolean fiat = GUI_ClassificazioneMovimento.isFiat(id), fatto = !grezzo.isBlank();
                boolean probabile = !fatto && !ContropartiDi(id).isEmpty();
                Color colore = fatto ? Principale_GiacenzeaData_Maschera.Verde() : probabile ? Azzurro()
                        : fiat ? MascheraUI.ColoreSecondario() : Principale_GiacenzeaData_Maschera.Arancio();
                cella.pastiglia.Di(probabile ? "Controparte probabile" : TestoStato(grezzo, fiat), scelta ? t.getSelectionForeground() : colore);
                cella.setBackground(comp.getBackground());
                cella.setToolTipText(fatto ? Suggerimento(grezzo) : probabile ? "C'è un movimento opposto simile entro 24 ore, resta da classificare" : null);
                return cella;
            }
            if (comp instanceof JLabel l) {
                l.setHorizontalAlignment(m == COL_QTA || m == COL_VALORE ? SwingConstants.RIGHT : SwingConstants.LEFT);
                l.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
                l.setToolTipText(Suggerimento(m == COL_WALLET || m == COL_TIPO ? grezzo : testo));
                if (!scelta) {
                    if (m == COL_TIPO || m == COL_MONETA || m == COL_QTA) l.setForeground(Verso(Principale_DepositiPrelievi_Vista.Prelievo(id)));
                    else if (senzaPrezzo) l.setForeground(MascheraUI.ColoreSecondario());
                }
            }
            return comp;
        }
    }

    /** Una riga dell'elenco breve: quantità e valore, sotto wallet e data, sotto ancora quanto dista dal movimento scelto. */
    private static final class VoceCorrelata extends JPanel implements TableCellRenderer {
        private static final long serialVersionUID = 1L;
        private final JLabel quantita = Testuale(Grande(" ", 0f)), euro = new JLabel(" "), dove = Testuale(new JLabel(" ")),
                confronto = MascheraUI.EtichettaPiccola(" ");
        private transient String[] riferimento;

        VoceCorrelata() {
            super(new BorderLayout(8, 1));
            setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
            JPanel sotto = Bordo(0, 1);
            sotto.add(dove, BorderLayout.NORTH);
            sotto.add(confronto, BorderLayout.SOUTH);
            add(quantita, BorderLayout.CENTER);
            add(euro, BorderLayout.EAST);
            add(sotto, BorderLayout.SOUTH);
        }

        int Altezza(JTable t) {
            getTableCellRendererComponent(t, t.getModel().getValueAt(0, COL_ID), false, false, 0, 0);
            return getPreferredSize().height;
        }

        @Override
        public Component getTableCellRendererComponent(JTable t, Object id, boolean scelta, boolean fuoco, int riga, int colonna) {
            String[] v = id == null ? null : Principale.MappaCryptoWallet.get(id.toString());
            setBackground(scelta ? t.getSelectionBackground() : MascheraUI.ColoreScheda());
            Color testo = scelta ? t.getSelectionForeground() : UIManager.getColor("Label.foreground");
            quantita.setText(v == null ? "Movimento non più in archivio" : Principale_DepositiPrelievi_Vista.Quantita(v));
            quantita.setForeground(scelta || v == null ? testo : Verso(Principale_DepositiPrelievi_Vista.Prelievo(v[0])));
            euro.setText(v == null ? "" : Principale_DepositiPrelievi_Vista.Valore(v[15], v[32]));
            euro.setForeground(testo);
            dove.setText(v == null ? " " : Principale_DepositiPrelievi_Vista.WalletCorto(v[3]) + ", " + Principale_DepositiPrelievi_Vista.DataItaliana(v[1]));
            dove.setForeground(testo);
            confronto.setVisible(v != null && riferimento != null);
            if (confronto.isVisible()) {
                String scarto = Principale_DepositiPrelievi_Vista.Scarto(riferimento, v);
                confronto.setText(Principale_DepositiPrelievi_Vista.Distanza(riferimento, v) + (scarto.isEmpty() ? "" : ", " + scarto));
                confronto.setForeground(scelta ? testo : MascheraUI.ColoreSecondario());
            }
            setToolTipText(v == null ? null : Suggerimento(v[3]));
            return this;
        }
    }

    // ------------------------------------------------------------------------------------------------ mattoni

    /** Un'etichetta tonda colorata. */
    private static final class Pastiglia extends JLabel {
        private static final long serialVersionUID = 1L;
        private Color tinta = Color.GRAY;

        Pastiglia() {
            setBorder(BorderFactory.createEmptyBorder(2, 9, 2, 9));
            setOpaque(false);
            Testuale(this);
        }

        void Di(String testo, Color colore) {
            tinta = colore == null ? Color.GRAY : colore;
            Font f = UIManager.getFont("Label.font");
            setFont(f.deriveFont(Font.BOLD, Math.max(10f, f.getSize2D() - 1.5f)));
            setForeground(tinta);
            setText(testo);
            setToolTipText(null);
            setVisible(true);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(new Color(tinta.getRed(), tinta.getGreen(), tinta.getBlue(), com.formdev.flatlaf.FlatLaf.isLafDark() ? 52 : 34));
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** La cella con la pastiglia: larga quanto il testo, accorciata con i puntini se la colonna è più stretta. */
    private static final class CellaPastiglia extends JPanel {
        private static final long serialVersionUID = 1L;
        final Pastiglia pastiglia = new Pastiglia();

        CellaPastiglia() {
            super(null);
            add(pastiglia);
        }

        @Override
        public void doLayout() {
            Dimension p = pastiglia.getPreferredSize();
            int altezza = Math.min(p.height, getHeight());
            pastiglia.setBounds(6, (getHeight() - altezza) / 2, Math.max(0, Math.min(p.width, getWidth() - 10)), altezza);
        }
    }

    /** Segue la larghezza dello scorrimento: quando compare la barra verticale le schede si stringono invece di finirci sotto. */
    private static final class Colonna extends JPanel implements Scrollable {
        private static final long serialVersionUID = 1L;

        Colonna() {
            super(new BorderLayout());
            setOpaque(false);
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibile, int orientamento, int direzione) {
            return 24;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibile, int orientamento, int direzione) {
            return Math.max(24, visibile.height - 24);
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    private static Color Verso(boolean prelievo) {
        return prelievo ? Principale_GiacenzeaData_Maschera.Rosso() : Principale_GiacenzeaData_Maschera.Verde();
    }

    private static Color Azzurro() {
        return SezioniUI.Colore.BLU.Da();
    }

    private static Color Accento() {
        Color x = UIManager.getColor("Component.focusColor");
        return x != null ? x : MascheraUI.ColoreBordo();
    }

    private static Color Misto(Color a, Color b, double pesoA) {
        return new Color((int) (a.getRed() * pesoA + b.getRed() * (1 - pesoA)), (int) (a.getGreen() * pesoA + b.getGreen() * (1 - pesoA)),
                (int) (a.getBlue() * pesoA + b.getBlue() * (1 - pesoA)));
    }

    private static String Esa(Color x) {
        return String.format("#%02X%02X%02X", x.getRed(), x.getGreen(), x.getBlue());
    }

    /** Il pulsante principale della scheda, pieno e con l'icona bianca. */
    private static void Primario(JButton b) {
        Color fondo = com.formdev.flatlaf.FlatLaf.isLafDark() ? new Color(0x3D7DCA) : new Color(0x1F6FC4);
        b.setText("Classifica movimento");
        b.setToolTipText("Apre la finestra di classificazione sui movimenti selezionati");
        b.setFont(UIManager.getFont("Button.font").deriveFont(Font.BOLD));
        b.putClientProperty("FlatLaf.style", "background: " + Esa(fondo) + "; foreground: #FFFFFF; borderColor: " + Esa(fondo)
                + "; hoverBackground: " + Esa(Misto(fondo, Color.WHITE, 0.88)) + "; hoverBorderColor: " + Esa(fondo));
        Icon icona = Icone.Colorata("Classifica", Color.WHITE);
        if (icona != null) b.setIcon(icona);
        b.setPreferredSize(new Dimension(10, 38));
        b.setMinimumSize(new Dimension(10, 38));
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
    }

    private static JButton Piatto(JButton b, String testo, String suggerimento) {
        b.setText(testo);
        b.setToolTipText(suggerimento);
        b.putClientProperty("JButton.buttonType", "toolBarButton");
        return b;
    }

    /** Il testo viene dai dati (nomi di token, note): mai interpretarlo come HTML. */
    private static JLabel Testuale(JLabel l) {
        l.putClientProperty("html.disable", Boolean.TRUE);
        return l;
    }

    /** Il testo intero di una cella o di un dato, a capo se è lungo e mai interpretato come HTML. */
    private static String Suggerimento(String testo) {
        if (testo == null || testo.isBlank()) return null;
        String t = testo.trim();
        if (t.length() <= 90 && !t.startsWith("<")) return t;
        return "<html><div style='width:350px'>" + Principale_ReportHtml.Html(t) + "</div></html>";
    }

    private static JLabel Grande(String testo, float inPiu) {
        JLabel l = new JLabel(testo);
        l.setFont(l.getFont().deriveFont(Font.BOLD, UIManager.getFont("Label.font").getSize2D() + inPiu));
        return l;
    }

    private static JPanel Bordo(int orizzontale, int verticale) {
        JPanel p = new JPanel(new BorderLayout(orizzontale, verticale));
        p.setOpaque(false);
        return p;
    }

    private static JPanel Fila(int distanza, JComponent... componenti) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.RIGHT, distanza, 0));
        p.setOpaque(false);
        for (JComponent x : componenti) p.add(x);
        return p;
    }

    private static JPanel Riquadro(JComponent contenuto, int margine) {
        JPanel s = new JPanel(new BorderLayout());
        s.setBackground(MascheraUI.ColoreScheda());
        s.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(MascheraUI.ColoreBordo()),
                BorderFactory.createEmptyBorder(margine, margine + 2, margine, margine + 2)));
        s.add(contenuto, BorderLayout.CENTER);
        return s;
    }
}
