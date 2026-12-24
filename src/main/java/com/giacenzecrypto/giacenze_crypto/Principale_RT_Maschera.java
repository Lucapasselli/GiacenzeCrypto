package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale_RT_Vista.*;
import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.Year;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JToggleButton;
import javax.swing.Scrollable;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableModel;

/**
 * La disposizione della scheda <i>Plusvalenze (T/RT)</i> (24/12/2026): gli anni in alto, uno per carta, a sinistra il dettaglio dell'anno
 * scelto e a destra il token scelto con i suoi lotti e le correzioni.
 *
 * <p>Come {@link Principale_DepositiPrelievi_Maschera}: i componenti restano quelli di {@code initComponents()} con i loro gestori, qui
 * cambia solo dove stanno. Un componente nuovo della scheda va aggiunto a {@link Componenti} <b>e</b> in
 * {@code Principale.RT_CostruisciMaschera}, altrimenti non compare ({@code Principale_RT_MascheraTest}).</p>
 *
 * <p>Regole da non rompere:</p>
 * <ul>
 * <li><b>L'anno scelto è la riga scelta della tabella degli anni</b>, che sta nella vista «Tutti gli anni»: le carte la selezionano e la
 * seguono. Chi vuole mostrare un anno seleziona la riga, il dettaglio si riempie da solo ({@link Azioni#AnnoScelto}). Lo stesso vale per
 * il token ({@link Azioni#TokenScelto}).</li>
 * <li><b>Numeri italiani, trattini e pastiglie sono solo disegno</b>: i modelli restano com'erano, li leggono l'archivio delle
 * dichiarazioni, i PDF, l'Excel e i filtri per colonna.</li>
 * <li>Le cose da sistemare vengono dal calcolo ({@link Principale_RT_Vista#Conta}), qui non si decide che cosa è un errore.</li>
 * </ul>
 */
final class Principale_RT_Maschera {

    /** I componenti della scheda, creati da {@code initComponents()} (il pannello dei derivati dal costruttore di {@code Principale}). */
    static final class Componenti {
        JPanel pannello;
        JScrollPane scrollAnni;
        JTable anni;
        JScrollPane scrollToken;
        JTable token;
        JLabel lottiLabel;
        JScrollPane scrollLotti;
        JTable lotti;
        JScrollPane scrollGruppi;
        JTable gruppi;
        JScrollPane scrollTipologie;
        JTable tipologie;
        JScrollPane scrollTipologiaMovimenti;
        JTable tipologiaMovimenti;
        JPanel graficoTipologia;
        JPanel derivati;
        JButton calcola;
        JButton guida;
        JButton dichiarazione;
        JButton correggiErrori;
        JButton modificaPrezzo;
        JButton modificaGiacenza;
        JButton prezziSoglia;
        JButton dettaglioSoglia;
        JCheckBox escludiAnnoCorrente;
        JLabel avviso;
        JLabel definitiva;
    }

    /** Quello che la scheda chiede a {@code Principale}. */
    interface Azioni {

        /** Riempie il dettaglio dell'anno scelto. */
        void AnnoScelto();

        /** Riempie i lotti del token scelto. */
        void TokenScelto();

        /** I movimenti non classificati del token fino all'anno compreso, dal più recente. */
        List<String> DaClassificare(String anno, String gruppo, String moneta);

        /** Apre la finestra di classificazione, e se cambia qualcosa rifà il calcolo. */
        void Classifica(String id);

        /** Apre <i>Giacenze a Data</i> sul token scelto, a fine anno. */
        void GiacenzeAData();

        /** Il nome di un gruppo wallet come si legge, dal testo della tabella. */
        String NomeGruppo(String gruppo);
    }

    /** Dove sono i numeri di un anno e che cosa resta da sistemare, deciso dal calcolo. */
    record Esito(Map<String, DaSistemare> sistemare, Map<String, Principale_RT_Soglia.Risultato> soglie, String oraPrezziDiAdesso) {
    }

    /** Ci sta il titolo con la somma su due righe. */
    static final int ALTEZZA_INTESTAZIONE = 46;
    private static final int LARGHEZZA_CARTA = 178;
    /** Oltre questi lotti la scheda di destra si ferma: ci sono tutti nella tabella completa. */
    static final int MASSIMO_LOTTI = 12;
    private static final String VUOTO = "vuoto", DATI = "dati";
    private static final String[] VISTE = {"token", "gruppi", "tipologie", "derivati", "anni"};
    private static final DateTimeFormatter QUANDO = DateTimeFormatter.ofPattern("dd/MM/yyyy 'alle' HH:mm");

    private final Componenti c;
    private final Azioni azioni;

    private final JLabel sottotitolo = MascheraUI.EtichettaPiccola(" ");
    private final Carte carte = new Carte();
    private final JScrollPane scrollCarte = new JScrollPane(carte, JScrollPane.VERTICAL_SCROLLBAR_NEVER, JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
    private final JPanel conto = Bordo(10, 0);
    private JPanel riquadroConto;
    private final Striscia soglia, errori;
    private final CardLayout carteCentro = new CardLayout(), carteViste = new CardLayout();
    private final JPanel centro = new JPanel(carteCentro), viste = new JPanel(carteViste);
    private final JLabel testoVuoto = Grande(" ", 2f);
    private final JTextArea spiegaVuoto = GUI_Dashboard.TestoACapo("");
    private final JToggleButton[] scelte = {new JToggleButton("Per token", true), new JToggleButton("Per gruppo wallet"),
        new JToggleButton("Per tipologia"), new JToggleButton("Derivati"), new JToggleButton("Tutti gli anni")};
    private final JToggleButton soloDaSistemare = new JToggleButton("Solo da sistemare");
    private final JPanel lottiCompleti = Bordo(0, 6);
    private JScrollPane destra;

    private final Pastiglia pastiglia = new Pastiglia(), pastigliaPrezzo = new Pastiglia();
    private final JPanel pastiglie = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
    private final JLabel titolo = Testuale(Grande(" ", 9f)), sotto = Testuale(new JLabel(" "));
    private final JTextArea aiuto = GUI_Dashboard.TestoACapo("");
    private final Map<String, JLabel> dati = new HashMap<>();
    private final JPanel griglia = new JPanel(new GridLayout(0, 2, 14, 6));
    private final Striscia problema = new Striscia(SezioniUI.Colore.ARANCIO);
    private final JButton correggi = new JButton(), giacenze = new JButton(), tuttiILotti = new JButton();
    private Runnable correzione = () -> { };
    private final JTable lottiBrevi;
    private final VoceLotto disegnoLotti = new VoceLotto();
    private final JLabel notaLotti = new JLabel(" ");
    private JPanel schedaLotti, schedaAzioni;

    private Esito esito = new Esito(Map.of(), Map.of(), null);
    private boolean calcolato = false, caricamento = false, daMostrare = false;
    private LocalDateTime calcolatoIl;
    /** L'anno e il token guardati per ultimi: dopo un calcolo si riprende da lì. */
    private String ultimoAnno, ultimoToken;

    private Principale_RT_Maschera(Componenti c, Azioni azioni) {
        this.c = c;
        this.azioni = azioni;
        soglia = new Striscia(SezioniUI.Colore.BLU, c.dettaglioSoglia, c.prezziSoglia);
        errori = new Striscia(SezioniUI.Colore.ARANCIO, c.correggiErrori);
        Object[] colonne = new Object[c.lotti.getModel().getColumnCount()];
        for (int i = 0; i < colonne.length; i++) colonne[i] = c.lotti.getModel().getColumnName(i);
        lottiBrevi = new JTable(new DefaultTableModel(new Object[0][0], colonne) {
            @Override
            public boolean isCellEditable(int r, int k) {
                return false;
            }
        });
    }

    static Principale_RT_Maschera Ricostruisci(Componenti c, Azioni azioni) {
        Principale_RT_Maschera m = new Principale_RT_Maschera(c, azioni);
        m.Costruisci();
        return m;
    }

    /** L'elenco breve dei lotti, con le stesse colonne della tabella completa: serve per agganciargli il menu dei movimenti. */
    JTable LottiBrevi() {
        return lottiBrevi;
    }

    // ------------------------------------------------------------------------------------------------ costruzione

    private void Costruisci() {
        Pulisci(c.calcola, c.guida, c.dichiarazione, c.correggiErrori, c.modificaPrezzo, c.modificaGiacenza, c.prezziSoglia, c.dettaglioSoglia);
        c.correggiErrori.setText("Correggi gli errori");
        c.correggiErrori.setToolTipText("Apre l'elenco degli errori dell'archivio, di tutti gli anni");
        c.dettaglioSoglia.setText("Giorno per giorno");
        ComeStriscia(c.avviso, SezioniUI.Colore.ARANCIO);
        c.avviso.setText("I movimenti o le opzioni sono cambiati. Premi Calcola per aggiornare i numeri.");
        ComeStriscia(c.definitiva, SezioniUI.Colore.ROSSO);

        JPanel d = c.pannello;
        d.removeAll();
        d.setLayout(new BorderLayout(0, 10));
        d.setBorder(BorderFactory.createEmptyBorder(14, 18, 12, 18));
        JPanel alto = Bordo(0, 2);
        alto.add(Testata(), BorderLayout.NORTH);
        alto.add(Sopra(), BorderLayout.CENTER);
        d.add(alto, BorderLayout.NORTH);
        d.add(Centro(), BorderLayout.CENTER);

        c.anni.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !caricamento) MostraAnnoScelto();
        });
        c.token.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !caricamento) MostraTokenScelto();
        });
        //il primo riempimento dopo un calcolo fatto da un'altra scheda aspetta che questa si veda
        d.addHierarchyListener(e -> {
            if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0 && d.isShowing() && daMostrare) Riprendi();
        });
        AggiornaStato();
    }

    private JPanel Testata() {
        JPanel titoli = Bordo(0, 2);
        titoli.add(Grande("Plusvalenze (T/RT)", 6f), BorderLayout.NORTH);
        titoli.add(sottotitolo, BorderLayout.CENTER);
        Primario(c.calcola, "Calcola", "Calcolatrice", "Calcola le plusvalenze di tutti gli anni");
        c.calcola.setPreferredSize(null);
        c.calcola.setPreferredSize(new Dimension(c.calcola.getPreferredSize().width + 10, 32));
        JPanel t = Bordo(12, 0);
        t.add(titoli, BorderLayout.CENTER);
        t.add(Fila(6, Piatto(c.dichiarazione, "Vai alla dichiarazione", c.dichiarazione.getToolTipText()),
                Piatto(c.guida, "Guida", "Apre il manuale del calcolo delle plusvalenze"), AnnoInCorso(), c.calcola), BorderLayout.EAST);
        return t;
    }

    /** La casella dice «Non calcolare l'anno corrente», la pillola il contrario: accesa vuol dire che l'anno in corso c'è. */
    private JToggleButton AnnoInCorso() {
        JToggleButton b = new JToggleButton("Anche l'anno in corso", !c.escludiAnnoCorrente.isSelected());
        Principale_GiacenzeaData_Maschera.StilePillola(b);
        b.setToolTipText("Calcola anche l'anno in corso, ai prezzi di adesso di tutte le monete in giacenza: è la parte più lenta del calcolo");
        b.setPreferredSize(new Dimension(b.getPreferredSize().width, 30));
        b.addActionListener(e -> {
            c.escludiAnnoCorrente.doClick(0);
            b.setSelected(!c.escludiAnnoCorrente.isSelected());
        });
        c.escludiAnnoCorrente.addItemListener(e -> b.setSelected(!c.escludiAnnoCorrente.isSelected()));
        return b;
    }

    /** Le carte degli anni, il conto dell'anno scelto e gli avvisi: quelli spenti non occupano spazio. */
    private JPanel Sopra() {
        scrollCarte.setBorder(BorderFactory.createEmptyBorder());
        scrollCarte.setOpaque(false);
        scrollCarte.getViewport().setOpaque(false);
        scrollCarte.getHorizontalScrollBar().setUnitIncrement(LARGHEZZA_CARTA);
        scrollCarte.setMinimumSize(new Dimension(120, 60));
        scrollCarte.getViewport().addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                AdattaCarte();
            }
        });
        riquadroConto = Riquadro(conto, 8);
        JPanel s = new JPanel(new GridBagLayout());
        s.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(10, 0, 0, 0);
        for (JComponent x : new JComponent[] {c.avviso, scrollCarte, riquadroConto, c.definitiva, soglia, errori}) s.add(x, g);
        return s;
    }

    private JPanel Centro() {
        JPanel vuoto = new JPanel(new GridBagLayout());
        vuoto.setOpaque(false);
        spiegaVuoto.setForeground(MascheraUI.ColoreSecondario());
        JPanel testi = MascheraUI.Colonna(6, testoVuoto, spiegaVuoto);
        testi.setPreferredSize(new Dimension(520, 90));
        vuoto.add(testi);
        //un testo che va a capo, prima di avere una larghezza, chiede un'altezza enorme: senza questo la pagina scorrerebbe
        vuoto.setMinimumSize(new Dimension(200, 90));

        viste.setOpaque(false);
        viste.add(VistaToken(), VISTE[0]);
        viste.add(c.scrollGruppi, VISTE[1]);
        viste.add(VistaTipologie(), VISTE[2]);
        viste.add(c.derivati, VISTE[3]);
        viste.add(c.scrollAnni, VISTE[4]);

        Principale_GiacenzeaData_Maschera.StilePillola(soloDaSistemare);
        soloDaSistemare.setPreferredSize(new Dimension(soloDaSistemare.getPreferredSize().width, 30));
        soloDaSistemare.setToolTipText("Mostra solo i token senza prezzo, con giacenza negativa o con movimenti non classificati");
        soloDaSistemare.addActionListener(e -> FiltraDaSistemare());
        JPanel barra = Bordo(10, 0);
        barra.add(Selettore(scelte, this::Vista), BorderLayout.WEST);
        barra.add(soloDaSistemare, BorderLayout.EAST);
        JPanel sinistra = Bordo(0, 6);
        sinistra.add(barra, BorderLayout.NORTH);
        sinistra.add(viste, BorderLayout.CENTER);

        destra = Destra();
        JPanel pieno = Bordo(14, 0);
        pieno.add(sinistra, BorderLayout.CENTER);
        pieno.add(destra, BorderLayout.EAST);
        centro.setOpaque(false);
        centro.add(vuoto, VUOTO);
        centro.add(pieno, DATI);

        PreparaTabelle();
        return centro;
    }

    private JPanel VistaToken() {
        c.lottiLabel.setText("Tutti i lotti in giacenza, dal più recente");
        c.lottiLabel.setFont(UIManager.getFont("Label.font").deriveFont(java.awt.Font.BOLD));
        lottiCompleti.add(c.lottiLabel, BorderLayout.NORTH);
        lottiCompleti.add(c.scrollLotti, BorderLayout.CENTER);
        lottiCompleti.setPreferredSize(new Dimension(100, 210));
        lottiCompleti.setVisible(false);
        JPanel v = Bordo(0, 10);
        v.add(c.scrollToken, BorderLayout.CENTER);
        v.add(lottiCompleti, BorderLayout.SOUTH);
        return v;
    }

    private JComponent VistaTipologie() {
        c.graficoTipologia.setPreferredSize(new Dimension(430, 100));
        JPanel giu = Bordo(10, 0);
        giu.add(c.scrollTipologiaMovimenti, BorderLayout.CENTER);
        giu.add(c.graficoTipologia, BorderLayout.EAST);
        JSplitPane s = new JSplitPane(JSplitPane.VERTICAL_SPLIT, c.scrollTipologie, giu);
        s.setBorder(null);
        s.setResizeWeight(0.45);
        s.setDividerSize(10);
        for (JComponent x : new JComponent[] {c.scrollTipologie, giu}) x.setMinimumSize(new Dimension(100, 90));
        return s;
    }

    /** Colonne, titoli e disegno. I modelli non cambiano. */
    private void PreparaTabelle() {
        JTable t = c.token;
        SchedaUI.PreparaElenco(t, ALTEZZA_INTESTAZIONE);
        //Il prezzo medio non si somma, le quantità solo se le righe visibili sono della stessa moneta
        t.putClientProperty("ColonneSenzaSomma", Set.of(T_PMC));
        t.putClientProperty("QtaPerToken", Map.of(T_GIACENZA, T_MONETA));
        Cella gruppo = new Cella(Colonne.TESTO) {
            @Override
            String Testo(JTable tabella, Object v, int r) {
                return v == null ? "" : azioni.NomeGruppo(v.toString());
            }
        };
        Colonna(t, T_GRUPPO, "Gruppo wallet", 80, 110, gruppo);
        Colonna(t, T_MONETA, "Moneta", 70, 85, new Cella(Colonne.TESTO));
        Colonna(t, T_CORRISPETTIVI, "Corrispettivi", 84, 100, new Cella(Colonne.EURO));
        Colonna(t, T_COSTI, "Costi", 80, 95, new Cella(Colonne.EURO));
        Colonna(t, T_PLUSVALENZA, "Plusvalenza", 86, 100, new Cella(Colonne.RISULTATO));
        Colonna(t, T_LATENTE, "Latente", 80, 100, new Cella(Colonne.RISULTATO));
        Colonna(t, T_GIACENZA, "Giacenza", 74, 90, new Cella(Colonne.QUANTITA));
        Colonna(t, T_VALORE, "Valore 31/12", 88, 105, new Cella(Colonne.EURO));
        Colonna(t, T_ERRORI, "Da sistemare", 112, 124, new ColonnaPastiglie() {
            @Override
            StatoAnno Stato(JTable tabella, int r) {
                return StatoToken(r);
            }
        });
        Nascondi(t, 2, T_PMC);
        SegueLarghezza(t, c.scrollToken, ALTEZZA_INTESTAZIONE);

        t = c.gruppi;
        SchedaUI.PreparaElenco(t, ALTEZZA_INTESTAZIONE);
        Colonna(t, 0, "Gruppo wallet", 100, 160, gruppo);
        String[] titoli = {null, "Corrispettivi", "Costi", "Plusvalenza", "Latente", "Valore 31/12"};
        for (int i = 1; i < titoli.length; i++) Colonna(t, i, titoli[i], 84, 110, new Cella(i == 3 || i == 4 ? Colonne.RISULTATO : Colonne.EURO));
        Colonna(t, 6, "Da sistemare", 120, 220, new CellaHtml());

        t = c.anni;
        SchedaUI.PreparaElenco(t, ALTEZZA_INTESTAZIONE);
        String[] anni = {null, "Costi", "Corrispettivi", "Plusvalenza", "Latente", "Valore 31/12", null, "Plusvalenza derivati", "Latente derivati", "Valore derivati"};
        Colonna(t, ANNO, "Anno", 60, 70, new Cella(Colonne.TESTO));
        for (int i = 1; i < anni.length; i++) {
            if (anni[i] != null) Colonna(t, i, anni[i], 84, 110, new Cella(i == 3 || i == 4 || i == 7 || i == 8 ? Colonne.RISULTATO : Colonne.EURO));
        }
        Colonna(t, ERRORI, "Note", 150, 240, new CellaHtml());

        t = c.lotti;
        SchedaUI.PreparaElenco(t, ALTEZZA_INTESTAZIONE);
        t.putClientProperty("ColonneSenzaSomma", Set.of(7, 8));
        Colonne[] tipi = {Colonne.TESTO, Colonne.TESTO, null, Colonne.QUANTITA, Colonne.EURO, Colonne.EURO, Colonne.RISULTATO, Colonne.QUANTITA, Colonne.RISULTATO};
        String[] nomi = {"Acquisto", "Moneta", null, "Quantità", "Costo", "Valore 31/12", "Latente", "Quantità progressiva", "Latente progressiva"};
        for (int i = 0; i < tipi.length; i++) if (tipi[i] != null) Colonna(t, i, nomi[i], 74, i == 0 ? 120 : 100, new Cella(tipi[i]));
        Colonna(t, 2, "Gruppo wallet", 74, 100, gruppo);

        t = c.tipologie;
        SchedaUI.PreparaElenco(t, 30);
        Colonna(t, 0, "Tipologia", 130, 210, new Cella(Colonne.TESTO));
        for (int i = 1; i < t.getModel().getColumnCount(); i++) Colonna(t, i, t.getModel().getColumnName(i), 62, 90, new Cella(Colonne.RISULTATO));

        t = c.tipologiaMovimenti;
        SchedaUI.PreparaElenco(t, ALTEZZA_INTESTAZIONE);
        t.putClientProperty("QtaPerToken", Map.of(5, 4, 7, 6));
        int[] larghe = {118, 110, 80, 90, 65, 75, 65, 75, 95, 95, 95};
        for (int i = 0; i < larghe.length; i++) {
            Colonna(t, i, t.getModel().getColumnName(i), 56, larghe[i], new Cella(i == 5 || i == 7 ? Colonne.QUANTITA : i == 10 ? Colonne.RISULTATO
                    : i > 7 ? Colonne.EURO : Colonne.TESTO));
        }
        SegueLarghezza(t, c.scrollTipologiaMovimenti, ALTEZZA_INTESTAZIONE);
    }

    /** Le note di un anno o di un gruppo, che nel modello sono HTML su più righe. */
    private static final class CellaHtml extends Cella {
        CellaHtml() {
            super(Colonne.TESTO);
        }

        @Override
        String Testo(JTable t, Object valore, int rigaModello) {
            return valore == null ? "" : valore.toString();
        }

        @Override
        String Suggerimento(JTable t, Object valore, int rigaModello, String testo) {
            return testo.replaceAll("<[^>]*>", "").isBlank() ? null : testo;
        }
    }

    private JScrollPane Destra() {
        pastiglie.setOpaque(false);
        pastiglie.add(pastiglia);
        pastiglie.add(javax.swing.Box.createHorizontalStrut(8));
        pastiglie.add(pastigliaPrezzo);
        aiuto.setForeground(MascheraUI.ColoreSecondario());
        griglia.setOpaque(false);
        for (String nome : new String[] {"Corrispettivi", "Costi", "Plusvalenza", "Latente", "Prezzo medio di carico", "Prezzo di fine anno"}) {
            JLabel v = new JLabel("-");
            dati.put(nome, v);
            griglia.add(MascheraUI.Campo(nome, v));
        }
        Icone.Imposta(correggi, "Classifica");
        Primario(correggi, "Correggi", "Classifica", null);
        correggi.addActionListener(e -> correzione.run());
        JPanel uno = Riquadro(MascheraUI.Colonna(8, pastiglie, titolo, sotto, aiuto, griglia, problema, correggi, c.modificaPrezzo), 12);

        ComeElencoBreve(lottiBrevi, disegnoLotti);
        notaLotti.setForeground(MascheraUI.ColoreSecondario());
        Icone.Imposta(tuttiILotti, "Tabella");
        tuttiILotti.putClientProperty("JButton.buttonType", "toolBarButton");
        tuttiILotti.addActionListener(e -> {
            lottiCompleti.setVisible(!lottiCompleti.isVisible());
            TestoTuttiILotti();
            c.pannello.revalidate();
        });
        TestoTuttiILotti();
        JPanel piede = Bordo(8, 0);
        piede.add(notaLotti, BorderLayout.CENTER);
        piede.add(tuttiILotti, BorderLayout.EAST);
        JPanel lotti = Bordo(0, 6);
        lotti.add(lottiBrevi, BorderLayout.CENTER);
        lotti.add(piede, BorderLayout.SOUTH);
        schedaLotti = MascheraUI.Scheda("Lotti in giacenza, dal più recente", lotti, null);

        Icone.Imposta(giacenze, "Cerca");
        giacenze.addActionListener(e -> azioni.GiacenzeAData());
        JPanel altre = SezioniUI.Affiancati(2, 8, Azione(c.modificaGiacenza, "Modifica giacenza", "Porta a Giacenze a Data, sul primo movimento con la giacenza negativa"),
                Azione(giacenze, "Giacenze a data", "Apre Giacenze a Data sul token, a fine anno"));
        schedaAzioni = MascheraUI.Scheda("Altre azioni", altre, null);
        return ColonnaDestra(c.pannello, uno, schedaLotti, schedaAzioni);
    }

    private void TestoTuttiILotti() {
        tuttiILotti.setText(lottiCompleti.isVisible() ? "Chiudi la tabella" : "Tabella completa");
        tuttiILotti.setToolTipText("La tabella con tutti i lotti, la quantità e la plusvalenza latente progressive");
    }

    // ------------------------------------------------------------------------------------------------ calcolo

    /** Da chiamare prima di svuotare le tabelle: finché il calcolo non è finito le selezioni che si perdono non contano. */
    void InizioCalcolo() {
        caricamento = true;
    }

    /**
     * Da chiamare a calcolo finito, anche annullato o fallito ({@code nuovo} nullo). L'anno e il token guardati prima restano scelti, così
     * dopo una correzione si riprende dal punto in cui si stava lavorando.
     */
    void FineCalcolo(Esito nuovo) {
        caricamento = false;
        calcolato = nuovo != null;
        esito = nuovo == null ? new Esito(Map.of(), Map.of(), null) : nuovo;
        calcolatoIl = calcolato ? LocalDateTime.now() : null;
        AggiornaStato();
        if (c.pannello.isShowing()) Riprendi();
        else daMostrare = true;
    }

    private void Riprendi() {
        daMostrare = false;
        String anno = AnnoDaMostrare(Anni(), ultimoAnno, Year.now().getValue());
        if (anno == null) return;
        int riga = RigaAnno(anno);
        if (c.anni.getSelectedRow() == riga) MostraAnnoScelto();
        else c.anni.setRowSelectionInterval(riga, riga);
    }

    private List<String> Anni() {
        List<String> l = new ArrayList<>();
        for (int i = 0; i < c.anni.getRowCount(); i++) l.add(c.anni.getModel().getValueAt(c.anni.convertRowIndexToModel(i), ANNO).toString().trim());
        return l;
    }

    private int RigaAnno(String anno) {
        return Anni().indexOf(anno);
    }

    /** Il titolo piccolo, le carte e il messaggio quando non c'è niente da mostrare. */
    private void AggiornaStato() {
        List<String> anni = Anni();
        boolean pieno = calcolato && !anni.isEmpty();
        sottotitolo.setText(calcolato ? "Calcolato il " + QUANDO.format(calcolatoIl) + ". Qui si guardano i numeri e si correggono gli errori."
                : "Qui si guardano i numeri e si correggono gli errori. La dichiarazione si prepara in Le mie dichiarazioni.");
        testoVuoto.setText(calcolato ? "Nessun anno da mostrare" : "Le plusvalenze non sono ancora calcolate");
        spiegaVuoto.setText(calcolato ? "Nell'archivio non ci sono movimenti da cui calcolare le plusvalenze."
                : "Premi Calcola per vedere le plusvalenze di ogni anno, i token da cui vengono e gli errori da sistemare.");
        scrollCarte.setVisible(pieno);
        riquadroConto.setVisible(pieno);
        if (!pieno) {
            soglia.setVisible(false);
            errori.setVisible(false);
        }
        carte.Riempi(anni);
        AdattaCarte();
        carteCentro.show(centro, pieno ? DATI : VUOTO);
        c.pannello.revalidate();
        c.pannello.repaint();
    }

    // ------------------------------------------------------------------------------------------------ anno

    private String AnnoScelto() {
        int r = c.anni.getSelectedRow();
        return r < 0 ? null : c.anni.getModel().getValueAt(c.anni.convertRowIndexToModel(r), ANNO).toString().trim();
    }

    private void MostraAnnoScelto() {
        String anno = AnnoScelto();
        if (anno == null) return;
        ultimoAnno = anno;
        caricamento = true;
        try {
            azioni.AnnoScelto();
        } finally {
            caricamento = false;
        }
        carte.Accendi(anno);
        boolean inCorso = InCorso(anno);
        TableModel m = c.anni.getModel();
        int r = c.anni.convertRowIndexToModel(c.anni.getSelectedRow());
        AggiornaConto(anno, m, r);

        DaSistemare s = esito.sistemare().getOrDefault(anno, DaSistemare.NIENTE);
        errori.Mostra(s.Totale() == 0 ? "" : s.Titolo(anno), String.join("\n", s.Righe(inCorso)));
        Principale_RT_Soglia.Risultato x = esito.soglie().get(anno);
        String[] testo = x == null || x.stato == Principale_RT_Soglia.Stato.NON_APPLICABILE ? new String[] {"", ""} : TestoSoglia(x.notaBreve);
        soglia.Mostra(testo[0], testo[1]);

        String fine = inCorso ? "Valore adesso" : "Valore 31/12";
        ColonnaDi(c.token, T_VALORE).setHeaderValue(fine);
        ColonnaDi(c.gruppi, 5).setHeaderValue(fine);
        ColonnaDi(c.lotti, 5).setHeaderValue(fine);
        boolean perGruppo = false;
        for (int i = 0; i < c.token.getModel().getRowCount() && !perGruppo; i++) {
            perGruppo = !"Globale".equals(String.valueOf(c.token.getModel().getValueAt(i, T_GRUPPO)));
        }
        if (perGruppo) Colonna(c.token, T_GRUPPO, "Gruppo wallet", 80, 110, null);
        else Nascondi(c.token, T_GRUPPO);
        AdattaScorrimento(c.token, c.scrollToken, ALTEZZA_INTESTAZIONE);
        FiltraDaSistemare();
        RiprendiToken();
        c.pannello.revalidate();
        c.pannello.repaint();
    }

    private static boolean InCorso(String anno) {
        return anno.equals(String.valueOf(Year.now().getValue()));
    }

    /** Corrispettivi meno costi uguale plusvalenza, e a destra quello che non è realizzato. */
    private void AggiornaConto(String anno, TableModel m, int r) {
        conto.removeAll();
        BigDecimal plus = Numero(m.getValueAt(r, PLUSVALENZA));
        conto.add(SezioniUI.Fila(FlowLayout.LEFT, 14, Grande(anno, 3f), Importo("Corrispettivi", Numero(m.getValueAt(r, CORRISPETTIVI)), false),
                MascheraUI.EtichettaPiccola("meno"), Importo("Costi", Numero(m.getValueAt(r, COSTI)), false), MascheraUI.EtichettaPiccola("uguale"),
                Importo(plus.signum() < 0 ? "Minusvalenza" : "Plusvalenza", plus, true)), BorderLayout.WEST);
        JPanel dx = SezioniUI.Fila(FlowLayout.RIGHT, 22, Importo("Latente", Numero(m.getValueAt(r, LATENTE)), false),
                Importo(InCorso(anno) ? "Valore adesso" : "Valore al 31/12", Numero(m.getValueAt(r, VALORE)), false));
        BigDecimal[] derivati = {Numero(m.getValueAt(r, DER_PLUSVALENZA)), Numero(m.getValueAt(r, DER_LATENTE)), Numero(m.getValueAt(r, DER_VALORE))};
        String[] nomi = {"Derivati", "Latente derivati", "Valore conto derivati"};
        for (int i = 0; i < nomi.length; i++) if (derivati[i].signum() != 0) dx.add(Importo(nomi[i], derivati[i], i == 0));
        dx.setToolTipText("I redditi da derivati stanno a parte, non si sommano alla plusvalenza");
        conto.add(dx, BorderLayout.EAST);
        if (InCorso(anno) && esito.oraPrezziDiAdesso() != null) {
            riquadroConto.setToolTipText("Plusvalenza latente e valore ai prezzi di adesso (" + esito.oraPrezziDiAdesso() + ")");
        } else riquadroConto.setToolTipText(null);
    }

    private static JPanel Importo(String nome, BigDecimal importo, boolean colorato) {
        JPanel x = Bordo(0, 0);
        x.add(MascheraUI.EtichettaPiccola(nome), BorderLayout.NORTH);
        JLabel v = Grande(Principale_GiacenzeaData_Maschera.Euro(importo), 1f);
        if (colorato && importo.signum() != 0) v.setForeground(Segno(importo));
        x.add(v, BorderLayout.CENTER);
        return x;
    }

    private static Color Segno(BigDecimal b) {
        return b.signum() < 0 ? Principale_GiacenzeaData_Maschera.Rosso() : Principale_GiacenzeaData_Maschera.Verde();
    }

    /** 0 token, 1 gruppi, 2 tipologie, 3 derivati, 4 tutti gli anni: la scheda del token c'è solo nella prima. */
    private void Vista(int quale) {
        carteViste.show(viste, VISTE[quale]);
        destra.setVisible(quale == 0);
        soloDaSistemare.setVisible(quale == 0);
        c.pannello.revalidate();
        c.pannello.repaint();
    }

    // ------------------------------------------------------------------------------------------------ token

    /** Lo stato di un token nella tabella: quello che si corregge per primo. */
    private StatoAnno StatoToken(int rigaModello) {
        TableModel m = c.token.getModel();
        Object e = m.getValueAt(rigaModello, T_ERRORI);
        if (TokenNegativo(e)) return new StatoAnno("Giacenza negativa", SezioniUI.Colore.ROSSO, "");
        if (!NonClassificati(rigaModello).isEmpty()) return new StatoAnno("Non classificato", SezioniUI.Colore.ARANCIO, "");
        if (TokenSenzaPrezzo(e)) return new StatoAnno("Senza prezzo", SezioniUI.Colore.ARANCIO, "");
        return null;
    }

    /** I non classificati di ogni token, cercati una volta per anno: il disegno della tabella li chiede a ogni ridisegno. */
    private final Map<String, List<String>> nonClassificati = new HashMap<>();

    private List<String> NonClassificati(int rigaModello) {
        String anno = AnnoScelto();
        if (anno == null) return List.of();
        String gruppo = String.valueOf(c.token.getModel().getValueAt(rigaModello, T_GRUPPO)), moneta = String.valueOf(c.token.getModel().getValueAt(rigaModello, T_MONETA));
        return nonClassificati.computeIfAbsent(gruppo + "|" + moneta, k -> azioni.DaClassificare(anno, gruppo, moneta));
    }

    /** Il filtro è di riga: le righe nascoste restano nel modello. */
    @SuppressWarnings("unchecked")
    private void FiltraDaSistemare() {
        nonClassificati.clear();
        Map<Integer, javax.swing.RowFilter<DefaultTableModel, Integer>> filtri = Tabelle.tableFilters.computeIfAbsent(c.token, k -> new HashMap<>());
        if (soloDaSistemare.isSelected()) {
            filtri.put(-1, new javax.swing.RowFilter<>() {
                @Override
                public boolean include(javax.swing.RowFilter.Entry<? extends DefaultTableModel, ? extends Integer> riga) {
                    return StatoToken(riga.getIdentifier()) != null;
                }
            });
        } else filtri.remove(-1);
        if (c.token.getRowSorter() instanceof javax.swing.table.TableRowSorter<?> s) {
            Tabelle.Tabelle_applyCombinedFilter(c.token, (javax.swing.table.TableRowSorter<DefaultTableModel>) s, "");
        }
    }

    private String ChiaveToken(int rigaModello) {
        return c.token.getModel().getValueAt(rigaModello, T_GRUPPO) + "|" + c.token.getModel().getValueAt(rigaModello, T_MONETA);
    }

    /** Il token guardato prima se c'è ancora, altrimenti il primo da sistemare. */
    private void RiprendiToken() {
        int scelta = -1;
        for (int i = 0; i < c.token.getRowCount(); i++) {
            int m = c.token.convertRowIndexToModel(i);
            if (ChiaveToken(m).equals(ultimoToken)) {
                scelta = i;
                break;
            }
            if (scelta < 0 && StatoToken(m) != null) scelta = i;
        }
        if (scelta < 0) {
            c.token.clearSelection();
            MostraTokenScelto();
            return;
        }
        if (c.token.getSelectedRow() == scelta) MostraTokenScelto();
        else c.token.setRowSelectionInterval(scelta, scelta);
        c.token.scrollRectToVisible(c.token.getCellRect(scelta, 0, true));
    }

    private void MostraTokenScelto() {
        int vista = c.token.getSelectedRow();
        azioni.TokenScelto();
        boolean uno = vista >= 0 && AnnoScelto() != null;
        for (JComponent x : new JComponent[] {pastiglie, sotto, griglia, schedaLotti, schedaAzioni}) x.setVisible(uno);
        aiuto.setVisible(!uno);
        c.modificaPrezzo.setVisible(uno);
        if (!uno) {
            titolo.setText("Nessun token selezionato");
            Carattere(3f);
            aiuto.setText("Seleziona un token per vedere da dove vengono i suoi numeri, i lotti che restano e correggere gli errori.");
            problema.setVisible(false);
            correggi.setVisible(false);
        } else {
            int riga = c.token.convertRowIndexToModel(vista);
            ultimoToken = ChiaveToken(riga);
            MostraToken(riga);
        }
        c.pannello.revalidate();
        c.pannello.repaint();
    }

    private void Carattere(float inPiu) {
        titolo.setFont(UIManager.getFont("Label.font").deriveFont(java.awt.Font.BOLD, UIManager.getFont("Label.font").getSize2D() + inPiu));
    }

    private void MostraToken(int riga) {
        TableModel m = c.token.getModel();
        String anno = AnnoScelto();
        boolean inCorso = InCorso(anno);
        String moneta = m.getValueAt(riga, T_MONETA).toString(), gruppo = String.valueOf(m.getValueAt(riga, T_GRUPPO));
        BigDecimal quantita = Numero(m.getValueAt(riga, T_GIACENZA)), valore = Numero(m.getValueAt(riga, T_VALORE));
        boolean negativo = TokenNegativo(m.getValueAt(riga, T_ERRORI)), senzaPrezzo = TokenSenzaPrezzo(m.getValueAt(riga, T_ERRORI));
        List<String> daClassificare = NonClassificati(riga);

        StatoAnno s = StatoToken(riga);
        if (s == null) pastiglia.Di("A posto", Principale_GiacenzeaData_Maschera.Verde());
        else pastiglia.Di(s.testo(), s.colore().Da());
        pastigliaPrezzo.Di("Senza prezzo", SezioniUI.Colore.ARANCIO.Da());
        pastigliaPrezzo.setVisible(senzaPrezzo && s != null && !s.testo().equals("Senza prezzo"));
        String t = Principale_RW_Vista.Quantita(m.getValueAt(riga, T_GIACENZA)) + " " + moneta;
        titolo.setText(t);
        titolo.setToolTipText(t.length() > 26 ? Suggerimento(t) : null);
        Carattere(t.length() > 34 ? 0f : t.length() > 22 ? 4f : 9f);
        String quando = inCorso ? "ai prezzi di adesso" : "al 31/12/" + anno;
        sotto.setText(Principale_GiacenzeaData_Maschera.Euro(valore) + " " + quando + ("Globale".equals(gruppo) ? "" : ", " + azioni.NomeGruppo(gruppo)));
        Dato("Corrispettivi", Principale_GiacenzeaData_Maschera.Euro(Numero(m.getValueAt(riga, T_CORRISPETTIVI))), null);
        Dato("Costi", Principale_GiacenzeaData_Maschera.Euro(Numero(m.getValueAt(riga, T_COSTI))), null);
        Dato("Plusvalenza", Principale_GiacenzeaData_Maschera.Euro(Numero(m.getValueAt(riga, T_PLUSVALENZA))), Numero(m.getValueAt(riga, T_PLUSVALENZA)));
        Dato("Latente", Principale_GiacenzeaData_Maschera.Euro(Numero(m.getValueAt(riga, T_LATENTE))), Numero(m.getValueAt(riga, T_LATENTE)));
        Dato("Prezzo medio di carico", quantita.signum() == 0 ? "-" : Prezzo(Numero(m.getValueAt(riga, T_PMC))), null);
        Dato("Prezzo di fine anno", Prezzo(PrezzoUnitario(valore, quantita)), null);

        List<String> righe = new ArrayList<>();
        if (negativo) righe.add("Ne sono usciti più di quanti ne risultano entrati: manca qualche movimento in entrata.");
        if (!daClassificare.isEmpty()) {
            String[] v = Principale.MappaCryptoWallet.get(daClassificare.get(0));
            boolean deposito = v != null && v[0].endsWith("DC");
            righe.add((daClassificare.size() == 1 ? (deposito ? "Il deposito" : "Il prelievo") + (v == null ? "" : " del " + Principale_RW_Vista.Giorno(v[1])) + " non è classificato."
                    : daClassificare.size() + " movimenti non sono classificati.") + "\nCosti e plusvalenze possono cambiare.");
        }
        if (senzaPrezzo) righe.add("Nessuna fonte ha un prezzo.\nNel valore e nella plusvalenza latente conta zero.");
        problema.Mostra(righe.isEmpty() ? "" : s == null ? "Da sistemare" : s.testo(), String.join("\n", righe));

        boolean guida = negativo || !daClassificare.isEmpty();
        correggi.setVisible(guida);
        if (negativo) Correzione("Correggi la giacenza", "Numeri", () -> c.modificaGiacenza.doClick(0));
        else if (guida) {
            Correzione(daClassificare.size() == 1 ? "Classifica il movimento" : "Classifica il più recente", "Classifica", () -> azioni.Classifica(daClassificare.get(0)));
        }
        String prezzo = (senzaPrezzo ? "Scrivi" : "Modifica") + " il prezzo al 31/12";
        if (guida) Secondario(c.modificaPrezzo, prezzo);
        else Primario(c.modificaPrezzo, prezzo, "Prezzo", null);
        c.modificaPrezzo.setVisible(!inCorso);
        MostraLotti(quantita);
    }

    private void Correzione(String testo, String icona, Runnable azione) {
        correggi.setText(testo);
        IconaPrimario(correggi, icona);
        correzione = azione;
    }

    /** Il pulsante del prezzo quando non è la prima cosa da fare. */
    private static void Secondario(JButton b, String testo) {
        b.putClientProperty("FlatLaf.style", null);
        b.setFont(UIManager.getFont("Button.font"));
        b.setText(testo);
        Icone.Imposta(b, "Prezzo");
        b.setPreferredSize(new Dimension(10, 34));
    }

    private void Dato(String nome, String testo, BigDecimal segno) {
        JLabel l = dati.get(nome);
        l.setText(testo);
        l.setForeground(segno == null || segno.signum() == 0 ? UIManager.getColor("Label.foreground") : Segno(segno));
    }

    private void MostraLotti(BigDecimal quantita) {
        DefaultTableModel da = (DefaultTableModel) c.lotti.getModel(), a = (DefaultTableModel) lottiBrevi.getModel();
        Tabelle.Funzioni_PulisciTabella(a);
        int quanti = da.getRowCount();
        for (int r = 0; r < Math.min(quanti, MASSIMO_LOTTI); r++) {
            Object[] v = new Object[da.getColumnCount()];
            for (int k = 0; k < v.length; k++) v[k] = da.getValueAt(r, k);
            a.addRow(v);
        }
        if (a.getRowCount() > 0) {
            disegnoLotti.Riempi(a, 0);
            lottiBrevi.setRowHeight(disegnoLotti.Altezza());
        }
        lottiBrevi.setVisible(quanti > 0);
        tuttiILotti.setVisible(quanti > 0);
        notaLotti.setText(quanti == 0 ? (quantita.signum() == 0 ? "Non ne resta nessuno" : "Nessun lotto") : quanti == 1 ? "Un lotto"
                : quanti > MASSIMO_LOTTI ? "I primi " + MASSIMO_LOTTI + " di " + quanti : quanti + " lotti");
        if (quanti == 0 && lottiCompleti.isVisible()) {
            lottiCompleti.setVisible(false);
            TestoTuttiILotti();
        }
    }

    /** Un lotto: quantità e plusvalenza latente, sotto quando è entrato e quanto è costato. */
    private static final class VoceLotto extends Voce {
        private static final long serialVersionUID = 1L;

        @Override
        void Riempi(TableModel m, int r) {
            cosa.setText(Principale_RW_Vista.Quantita(m.getValueAt(r, 3)) + " " + m.getValueAt(r, 1));
            BigDecimal latente = Numero(m.getValueAt(r, 6));
            quanto.setText((latente.signum() > 0 ? "+" : "") + Principale_GiacenzeaData_Maschera.Euro(latente));
            if (latente.signum() != 0) quanto.setForeground(Segno(latente));
            String giorno = Principale_RW_Vista.Giorno(String.valueOf(m.getValueAt(r, 0)));
            dettaglio.setText("Entrati " + (giorno.startsWith("08") || giorno.startsWith("11") ? "l'" : "il ") + giorno + ", costo "
                    + Principale_GiacenzeaData_Maschera.Euro(Numero(m.getValueAt(r, 4))));
        }
    }

    // ------------------------------------------------------------------------------------------------ carte degli anni

    /** Con troppi anni per la finestra le carte scorrono di lato, e la barra non le deve coprire. */
    private void AdattaCarte() {
        int alte = carte.getPreferredSize().height;
        boolean scorre = scrollCarte.getViewport().getWidth() > 0 && carte.getPreferredSize().width > scrollCarte.getViewport().getWidth();
        int serve = alte + (scorre ? scrollCarte.getHorizontalScrollBar().getPreferredSize().height + 4 : 0);
        if (scrollCarte.getPreferredSize().height != serve || !scrollCarte.isPreferredSizeSet()) {
            scrollCarte.setPreferredSize(new Dimension(100, serve));
            scrollCarte.setMinimumSize(new Dimension(120, serve));
            SwingUtilities.invokeLater(c.pannello::revalidate);
        }
    }

    /** Le carte, dalla più recente. Larghe uguali: si dividono lo spazio, e sotto il minimo scorrono. */
    private final class Carte extends JPanel implements Scrollable {
        private static final long serialVersionUID = 1L;
        private final Map<String, Carta> perAnno = new HashMap<>();

        Carte() {
            super(new GridLayout(1, 0, 10, 0));
            setOpaque(false);
        }

        void Riempi(List<String> anni) {
            removeAll();
            perAnno.clear();
            ButtonGroup gruppo = new ButtonGroup();
            for (int i = anni.size() - 1; i >= 0; i--) {
                String anno = anni.get(i);
                Carta k = new Carta(anno, c.anni.convertRowIndexToModel(i));
                k.addActionListener(e -> {
                    int riga = RigaAnno(anno);
                    if (riga >= 0) c.anni.setRowSelectionInterval(riga, riga);
                });
                gruppo.add(k);
                perAnno.put(anno, k);
                add(k);
            }
            //con pochi anni le carte non diventano larghe mezzo schermo
            for (int i = anni.size(); i < 4; i++) add(Bordo(0, 0));
        }

        void Accendi(String anno) {
            Carta k = perAnno.get(anno);
            if (k == null) return;
            k.setSelected(true);
            SwingUtilities.invokeLater(() -> k.scrollRectToVisible(new Rectangle(0, 0, k.getWidth(), k.getHeight())));
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibile, int orientamento, int direzione) {
            return LARGHEZZA_CARTA;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibile, int orientamento, int direzione) {
            return Math.max(LARGHEZZA_CARTA, visibile.width - LARGHEZZA_CARTA);
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return getParent() != null && getParent().getWidth() >= getPreferredSize().width;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return true;
        }
    }

    /** La carta di un anno: il risultato in grande, lo stato, e sotto la plusvalenza latente. È un pulsante: si sceglie anche da tastiera. */
    private final class Carta extends JToggleButton {
        private static final long serialVersionUID = 1L;

        Carta(String anno, int rigaModello) {
            TableModel m = c.anni.getModel();
            BigDecimal plus = Numero(m.getValueAt(rigaModello, PLUSVALENZA));
            Principale_RT_Soglia.Risultato x = esito.soglie().get(anno);
            StatoAnno s = Stato(InCorso(anno), x == null ? null : x.stato, esito.sistemare().getOrDefault(anno, DaSistemare.NIENTE));
            setLayout(new BorderLayout(0, 3));
            JPanel su = Bordo(6, 0);
            su.add(Grande(anno, 1f), BorderLayout.WEST);
            Pastiglia p = new Pastiglia();
            p.Di(s.testo(), s.colore().Da());
            su.add(p, BorderLayout.EAST);
            add(su, BorderLayout.NORTH);
            JLabel v = Grande(Principale_GiacenzeaData_Maschera.Euro(plus), 4f);
            if (plus.signum() != 0) v.setForeground(Segno(plus));
            add(v, BorderLayout.CENTER);
            JLabel giu = MascheraUI.EtichettaPiccola(s.inPiu().isEmpty() ? "latente " + Principale_GiacenzeaData_Maschera.Euro(Numero(m.getValueAt(rigaModello, LATENTE))) : s.inPiu());
            if (!s.inPiu().isEmpty()) giu.setForeground(SezioniUI.Colore.ARANCIO.Da());
            add(giu, BorderLayout.SOUTH);
            Color acceso = com.formdev.flatlaf.FlatLaf.isLafDark() ? new Color(0x3D7DCA) : new Color(0x1F6FC4);
            putClientProperty("JButton.buttonType", "square");
            putClientProperty("FlatLaf.style", "background: " + Esa(MascheraUI.ColoreScheda()) + "; borderColor: " + Esa(MascheraUI.ColoreBordo())
                    + "; selectedBackground: " + Esa(Misto(MascheraUI.ColoreScheda(), Accento(), 0.86)) + "; selectedBorderColor: " + Esa(acceso) + "; margin: 6,12,6,12");
            getAccessibleContext().setAccessibleName(anno + ", " + s.testo() + ", " + v.getText());
        }

        @Override
        public Dimension getPreferredSize() {
            Dimension d = getLayout().preferredLayoutSize(this);
            return new Dimension(Math.max(LARGHEZZA_CARTA, d.width), d.height);
        }

        @Override
        public Dimension getMinimumSize() {
            return getPreferredSize();
        }
    }

    /** Per i test e le prove: la vista scelta come se si premesse il suo pulsante. */
    void ScegliVista(int quale) {
        scelte[quale].doClick(0);
    }

    /** Per i test e le prove: le carte degli anni, dalla più recente. */
    List<JToggleButton> CarteAnni() {
        List<JToggleButton> l = new ArrayList<>();
        for (Component k : carte.getComponents()) if (k instanceof JToggleButton b) l.add(b);
        return l;
    }
}
