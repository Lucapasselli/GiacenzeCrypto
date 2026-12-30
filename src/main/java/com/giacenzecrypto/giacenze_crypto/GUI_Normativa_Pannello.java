package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.PulizieUI.*;
import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import com.giacenzecrypto.giacenze_crypto.Principale_NormativaVista.Argomento;
import com.giacenzecrypto.giacenze_crypto.Principale_NormativaVista.Atto;
import com.giacenzecrypto.giacenze_crypto.Principale_NormativaVista.Cambio;
import com.giacenzecrypto.giacenze_crypto.Principale_NormativaVista.Confronto;
import com.giacenzecrypto.giacenze_crypto.Principale_NormativaVista.Famiglia;
import com.giacenzecrypto.giacenze_crypto.Principale_NormativaVista.Novita;
import com.giacenzecrypto.giacenze_crypto.Principale_NormativaVista.Parola;
import com.giacenzecrypto.giacenze_crypto.Principale_NormativaVista.Pezzo;
import com.giacenzecrypto.giacenze_crypto.Principale_NormativaVista.Ricerca;
import com.giacenzecrypto.giacenze_crypto.Principale_NormativaVista.Testo;
import com.giacenzecrypto.giacenze_crypto.Principale_RT_Vista.StatoAnno;
import com.giacenzecrypto.giacenze_crypto.SezioniUI.Colore;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JTextPane;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultCaret;
import javax.swing.text.DefaultStyledDocument;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;

/**
 * La pagina <i>Normative</i> di Dichiarazioni, scritta a mano (27/12/2026): i riquadri filtrano per tipo di atto, sotto c'è l'elenco degli atti e il testo da leggere, a destra la scheda di
 * quello scelto. Atti, ricerca e confronti sono in {@link Principale_NormativaVista}, file e aggiornamento in {@link Principale_Normativa}.
 *
 * <p>Regole da non rompere:</p>
 * <ul>
 * <li>Il testo di un atto si mostra com'è, sempre come testo semplice: mai HTML, mai una parola cambiata o spiegata.</li>
 * <li>File e database si leggono fuori dall'EDT, e quello che arriva in ritardo per un atto non più scelto si butta ({@link #giro}).</li>
 * <li>Nel database un testo si tiene con l'impronta del file: chi cambia il modo di leggere i file cambia {@code Principale_Normativa.FORMATO}.</li>
 * </ul>
 */
public class GUI_Normativa_Pannello extends JPanel {

    private static final long serialVersionUID = 1L;

    static final int T_NOME = 0, T_TEMA = 1, T_DATA = 2, T_QUANTI = 3, T_NOVITA = 4, T_CHIAVE = 5;
    /** La riga di {@code NORMATIVA_TESTO} con gli atti già visti: è una cache come il resto della tabella, senza niente risulta nuovo. */
    private static final String VISTE = "#viste";
    private static final String PIENA = "piena", VUOTA = "vuota", LEGGI = "leggi", CONFRONTA = "confronta";

    /** Un passaggio trovato: in quale testo, in quale pezzo e quale di quel pezzo. */
    private record Posto(Testo testo, int pezzo, int quale) {
    }

    /** Dove comincia un quadro nelle istruzioni. */
    private record Quadro(String nome, Testo testo, int pezzo, int posto) {
    }

    private final CardLayout pagine = new CardLayout(), modi = new CardLayout();
    private final JPanel centro = new JPanel(pagine), lettura = new JPanel(modi), destra = new JPanel(new Pila(10));
    private final JButton soloQuesti = SezioniUI.Bottone("Mostra solo questi", "Imbuto", null), letti = SezioniUI.Bottone("Segna come letti", "Conferma", null);
    private final transient Striscia striscia = new Striscia(Colore.BLU, soloQuesti, letti);
    private final CarteAnni carte = new CarteAnni(this, 150);
    private final JTextField cerca = new JTextField(20);
    private final JToggleButton[] argomenti = java.util.Arrays.stream(Argomento.values()).map(a -> new JToggleButton(a.nome)).toArray(JToggleButton[]::new);
    private final JLabel quanti = Testuale(MascheraUI.EtichettaPiccola(" ")), titolo = Testuale(Grande(" ", 1f)), quale = new JLabel(" "), cambiati = Testuale(MascheraUI.EtichettaPiccola(" "));

    private final DefaultTableModel modello = Modello(new Class<?>[] {Object.class, Object.class, Object.class, Integer.class, Object.class, Object.class}, "Atto", "Di che cosa parla", "Data",
            "Testi", "Novità", "Chiave");
    private final JTable tabella = new JTable(modello);
    private final transient TableRowSorter<DefaultTableModel> ordine = new TableRowSorter<>(modello);
    private final JScrollPane scorri = new JScrollPane(tabella);

    private final JComboBox<String> dove = new JComboBox<>(), prima = new JComboBox<>();
    private final JButton indietro = SezioniUI.Bottone("Precedente", "FrecciaSu", "La pagina o l'articolo prima"), avanti = SezioniUI.Bottone("Successivo", "FrecciaGiu", "La pagina o l'articolo dopo"),
            passaggioPrima = SezioniUI.Bottone("", "FrecciaSu", "Il passaggio prima (Maiusc+Invio nel campo di ricerca)"), passaggioDopo = SezioniUI.Bottone("", "FrecciaGiu", "Il passaggio dopo (Invio nel campo di ricerca)");
    private final JToggleButton leggi = new JToggleButton("Leggi"), comeEra = new JToggleButton("Com'era e com'è");
    private final JPanel sceltaModo = Selettore(new JToggleButton[] {leggi, comeEra}, i -> Confronta(i == 1));
    private final JPanel trovati = SezioniUI.Fila(FlowLayout.RIGHT, 4, quale, Piatto(passaggioPrima, "", passaggioPrima.getToolTipText()), Piatto(passaggioDopo, "", passaggioDopo.getToolTipText()));
    private final JTextPane foglio = Foglio("Il testo dell'atto"), foglioEra = Foglio("Com'era"), foglioE = Foglio("Com'è adesso");
    private final JPanel dentroScelto = Bordo(0, 0), dentroCitazione = Bordo(0, 0), dentroQuadri = Bordo(0, 0), dentroAnni = Bordo(0, 0), dentroTesti = Bordo(0, 0), dentroSapere = Bordo(0, 0);
    private final JPanel schedaScelto = Riquadro(dentroScelto, 12), schedaCitazione = MascheraUI.Scheda("Citazione", dentroCitazione, null),
            schedaQuadri = MascheraUI.Scheda("Vai al quadro", dentroQuadri, null), schedaAnni = MascheraUI.Scheda("Dichiarazione dell'anno", dentroAnni, null),
            schedaTesti = MascheraUI.Scheda("I testi di questo atto", dentroTesti, null), schedaSapere = MascheraUI.Scheda("Da sapere", dentroSapere, null);
    private final javax.swing.JTextArea citazione = GUI_Dashboard.TestoACapo("");
    private final JButton copia = OpzioniUI.Pulsante("Copia citazione", "Copia", false, this::CopiaCitazione);
    private JScrollPane colonnaDestra;

    private transient List<Atto> atti = List.of();
    private transient Map<String, Atto> perChiave = Map.of();
    private transient Map<String, String> viste = Map.of();
    private transient Map<String, Novita> novita = new LinkedHashMap<>();
    /** Con «Mostra solo questi» restano anche quelli appena aperti, o sparirebbero mentre si leggono. */
    private transient Set<String> soloNovita = Set.of();
    private Famiglia famiglia;
    private Argomento argomento = Argomento.TUTTO;
    private transient Ricerca ricerca = Ricerca.NIENTE;

    private transient Atto atto;
    private transient Testo testo;
    private transient List<Pezzo> pezzi = List.of();
    private int pezzo, posto;
    private boolean riempimento, confronto;
    private transient List<Posto> posti = List.of();
    private int passaggio;
    private transient List<Testo> versioniPrima = List.of();

    /** Per ogni file in cui si cerca, i suoi pezzi già pronti per la ricerca. Pochi milioni di lettere, senza le posizioni. */
    private final transient Map<String, List<String>> piatti = new ConcurrentHashMap<>();
    private final transient Map<String, List<Quadro>> quadri = new ConcurrentHashMap<>();
    /** I testi aperti da poco, per non rileggerli a ogni clic. */
    private final transient Map<String, List<Pezzo>> aperti = new LinkedHashMap<>(16, 0.75f, true) {
        private static final long serialVersionUID = 1L;

        @Override
        protected boolean removeEldestEntry(Map.Entry<String, List<Pezzo>> e) {
            return size() > 20;
        }
    };
    /** Aumenta a ogni scelta: un testo che arriva per una scelta vecchia si butta. */
    private int giro;
    /** Il testo scelto non è ancora arrivato: intanto i risultati nuovi di una ricerca non lo devono scavalcare. */
    private boolean inArrivo;
    private volatile int archivio;
    private int indicizzati;
    private final transient ExecutorService lettore = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Normativa-Lettura");
        t.setDaemon(true);
        return t;
    });
    /** Nei test la lettura è immediata. */
    private final boolean subito;
    private final Timer aspetta = new Timer(220, e -> CercaAdesso());

    public GUI_Normativa_Pannello() {
        this(false);
    }

    GUI_Normativa_Pannello(boolean subito) {
        this.subito = subito;
        aspetta.setRepeats(false);
        PreparaTabella();
        PreparaComandi();
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createEmptyBorder(14, 18, 12, 18));
        JPanel pagina = Bordo(0, 10), alto = new JPanel(new Pila(10));
        alto.setOpaque(false);
        for (JComponent x : new JComponent[] {striscia, carte}) alto.add(x);
        pagina.add(alto, BorderLayout.NORTH);
        pagina.add(Centro(), BorderLayout.CENTER);
        centro.setOpaque(false);
        centro.add(pagina, PIENA);
        centro.add(Vuota(), VUOTA);
        JPanel tutto = Bordo(0, 10);
        tutto.add(Testata(), BorderLayout.NORTH);
        tutto.add(centro, BorderLayout.CENTER);
        add(tutto, BorderLayout.CENTER);
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                Larghezze();
                AltezzaElenco();
            }
        });
        Icone.AdattaIconeAlTema(this);
        Ricarica();
    }

    // ------------------------------------------------------------------------------------------------ costruzione

    private JPanel Testata() {
        JLabel piccola = Testuale(MascheraUI.EtichettaPiccola("Leggi, circolari e istruzioni ufficiali. Il programma le mostra come sono, senza interpretarle."));
        piccola.setMinimumSize(new Dimension(150, piccola.getPreferredSize().height));
        JPanel titoli = Bordo(0, 2);
        titoli.add(Grande("Normative", 6f), BorderLayout.NORTH);
        titoli.add(piccola, BorderLayout.CENTER);
        JButton aggiorna = SezioniUI.Bottone("Aggiorna da GitHub", "Aggiorna", null), guida = SezioniUI.Bottone("Guida", "Libro", null);
        aggiorna.addActionListener(e -> Aggiorna());
        guida.addActionListener(e -> DocumentiAiuto.Apri(DocumentiAiuto.NORMATIVE, confronto ? "com-era" : ricerca.Vuota() ? "leggere" : "cercare"));
        JPanel t = Bordo(12, 0);
        t.add(titoli, BorderLayout.CENTER);
        t.add(Fila(8, Piatto(aggiorna, "Aggiorna da GitHub", "Scarica dal deposito pubblico del programma i documenti nuovi o cambiati"), Piatto(guida, "Guida", "Apre il manuale di questa pagina")),
                BorderLayout.EAST);
        return t;
    }

    private JPanel Vuota() {
        JPanel k = Riquadro(MascheraUI.Colonna(10, Grande("L'archivio non è ancora su questo computer", 2f), OpzioniUI.Spento("Sono leggi, circolari e istruzioni ufficiali, circa 100 MB, dal deposito pubblico del "
                + "programma su GitHub.\nDopo si leggono e si cercano anche senza internet."), OpzioniUI.Pulsante("Scarica l'archivio", "Aggiorna", true, this::Aggiorna)), 16);
        //alto quanto serve al testo, che va a capo secondo i caratteri scelti
        JPanel stretto = new JPanel(new Pila(0)) {
            private static final long serialVersionUID = 1L;

            @Override
            public Dimension getPreferredSize() {
                return new Dimension(480, super.getPreferredSize().height);
            }
        };
        stretto.setOpaque(false);
        stretto.add(k);
        JPanel p = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 80));
        p.setOpaque(false);
        p.add(stretto);
        return p;
    }

    private JPanel Centro() {
        cerca.putClientProperty("JTextField.placeholderText", "Una parola, una frase o un atto, per esempio circolare 30/E");
        cerca.putClientProperty("JTextField.showClearButton", true);
        cerca.setPreferredSize(new Dimension(250, 32));
        cerca.setMinimumSize(new Dimension(150, 32));
        cerca.getAccessibleContext().setAccessibleName("Cerca nei testi e nei nomi degli atti");
        JPanel riga = Bordo(12, 0), su = Bordo(0, 8), sotto = Bordo(0, 8), sinistra = Bordo(0, 10);
        riga.add(cerca, BorderLayout.CENTER);
        argomenti[0].setSelected(true);
        riga.add(Selettore(argomenti, i -> {
            argomento = Argomento.values()[i];
            Riempi(true);
        }), BorderLayout.EAST);
        su.add(riga, BorderLayout.NORTH);
        su.add(scorri, BorderLayout.CENTER);
        su.add(quanti, BorderLayout.SOUTH);

        dove.setName("Normativa_Dove");
        dove.setPreferredSize(new Dimension(300, 32));
        dove.getAccessibleContext().setAccessibleName("Articolo o pagina");
        JPanel vai = SezioniUI.Fila(FlowLayout.LEFT, 8, titolo, dove, Piatto(indietro, "", indietro.getToolTipText()), Piatto(avanti, "", avanti.getToolTipText()));
        sotto.add(new DueEstremi(vai, SezioniUI.Fila(FlowLayout.RIGHT, 10, trovati, sceltaModo)), BorderLayout.NORTH);
        lettura.setOpaque(false);
        lettura.add(Scorri(foglio), LEGGI);
        JPanel due = new JPanel(new GridLayout(1, 0, 10, 0)), era = Bordo(0, 6), adesso = Bordo(0, 6);
        due.setOpaque(false);
        prima.setPreferredSize(new Dimension(130, 32));
        prima.getAccessibleContext().setAccessibleName("Quale versione di prima");
        JLabel oggi = Grande("Com'è adesso", 0f);
        oggi.setPreferredSize(new Dimension(oggi.getPreferredSize().width, 32));
        era.add(SezioniUI.Fila(FlowLayout.LEFT, 8, Grande("Com'era", 0f), prima), BorderLayout.NORTH);
        era.add(Scorri(foglioEra), BorderLayout.CENTER);
        adesso.add(new DueEstremi(SezioniUI.Fila(FlowLayout.LEFT, 0, oggi), SezioniUI.Fila(FlowLayout.RIGHT, 0, cambiati)), BorderLayout.NORTH);
        adesso.add(Scorri(foglioE), BorderLayout.CENTER);
        due.add(era);
        due.add(adesso);
        lettura.add(due, CONFRONTA);
        sotto.add(lettura, BorderLayout.CENTER);
        sinistra.add(su, BorderLayout.NORTH);
        sinistra.add(sotto, BorderLayout.CENTER);

        dentroCitazione.add(citazione, BorderLayout.CENTER);
        destra.setOpaque(false);
        for (JComponent x : new JComponent[] {schedaScelto, schedaCitazione, schedaQuadri, schedaAnni, schedaTesti, schedaSapere}) destra.add(x);
        colonnaDestra = ColonnaDestra(this, destra);
        JPanel pieno = Bordo(14, 0);
        pieno.add(sinistra, BorderLayout.CENTER);
        pieno.add(colonnaDestra, BorderLayout.EAST);
        return pieno;
    }

    private void PreparaTabella() {
        tabella.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        Prepara(tabella, "Normativa_Atti", ordine, scorri, new int[] {T_NOVITA, T_CHIAVE}, null, null, "Quella dell'atto, non quella della copia",
                "Quante copie ci sono, a date diverse. Con una ricerca, quanti passaggi ci sono nel testo attuale", "Che cosa è arrivato con l'ultimo aggiornamento", null);
        ColonnaDi(tabella, T_NOVITA).setCellRenderer(new ColonnaPastiglie() {
            @Override
            StatoAnno Stato(JTable t, int r) {
                String s = String.valueOf(t.getModel().getValueAt(r, T_NOVITA));
                return new StatoAnno(s, Colore.BLU, "");
            }
        });
        tabella.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || riempimento) return;
            Atto a = Scelto();
            if (a == null) return;
            Visto(a);
            Apri(a);
        });
    }

    private void PreparaComandi() {
        ImportUI.AlCambiare(cerca, aspetta::restart);
        cerca.addActionListener(e -> {
            //Invio subito dopo aver scritto cerca, e dopo salta al passaggio seguente
            if (aspetta.isRunning()) CercaAdesso();
            else VaiAlPassaggio(1);
        });
        cerca.getInputMap().put(KeyStroke.getKeyStroke("shift ENTER"), "prima");
        cerca.getActionMap().put("prima", new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(ActionEvent e) {
                VaiAlPassaggio(-1);
            }
        });
        dove.addActionListener(e -> {
            if (!riempimento && dove.getSelectedIndex() >= 0) VaiAlPezzo(dove.getSelectedIndex());
        });
        indietro.addActionListener(e -> VaiAlPezzo(pezzo - 1));
        avanti.addActionListener(e -> VaiAlPezzo(pezzo + 1));
        passaggioPrima.addActionListener(e -> VaiAlPassaggio(-1));
        passaggioDopo.addActionListener(e -> VaiAlPassaggio(1));
        prima.addActionListener(e -> {
            if (!riempimento && prima.getSelectedIndex() >= 0) MostraConfronto(versioniPrima.get(prima.getSelectedIndex()));
        });
        leggi.setSelected(true);
        foglio.addCaretListener(e -> {
            if (riempimento || atto == null) return;
            posto = e.getDot();
            Citazione();
        });
        soloQuesti.addActionListener(e -> {
            soloNovita = soloNovita.isEmpty() ? Set.copyOf(novita.keySet()) : Set.of();
            Novita();
            Riempi(true);
        });
        letti.addActionListener(e -> {
            novita.clear();
            soloNovita = Set.of();
            ScriviViste();
            Novita();
            Riempi(false);
        });
    }

    private static JTextPane Foglio(String nome) {
        JTextPane t = new JTextPane();
        t.setEditable(false);
        t.setBackground(MascheraUI.ColoreScheda());
        t.setBorder(BorderFactory.createEmptyBorder(10, 18, 14, 18));
        t.getAccessibleContext().setAccessibleName(nome);
        //mettendo un testo nuovo il cursore in fondo farebbe scorrere la pagina
        DefaultCaret c = new DefaultCaret();
        c.setUpdatePolicy(DefaultCaret.NEVER_UPDATE);
        t.setCaret(c);
        return t;
    }

    private static JScrollPane Scorri(JTextPane t) {
        JScrollPane s = new JScrollPane(t);
        s.setBorder(BorderFactory.createLineBorder(MascheraUI.ColoreBordo()));
        s.getVerticalScrollBar().setUnitIncrement(18);
        s.setPreferredSize(new Dimension(200, 160));
        return s;
    }

    private void Larghezze() {
        boolean ric = !ricerca.Vuota(), stretta = getWidth() > 0 && getWidth() < 1100;
        Colonna(tabella, T_NOME, "Atto", 150, stretta ? 170 : 210, null);
        Colonna(tabella, T_TEMA, "Di che cosa parla", 160, 560, null);
        Colonna(tabella, T_DATA, "Data", 84, 96, null);
        Colonna(tabella, T_QUANTI, ric ? "Passaggi" : "Testi", ric ? 80 : 60, 80, null);
        for (int c : new int[] {T_DATA, T_QUANTI}) ColonnaDi(tabella, c).setMaxWidth(110);
        if (novita.isEmpty()) Nascondi(tabella, T_NOVITA);
        else {
            Colonna(tabella, T_NOVITA, "Novità", 96, 104, null);
            ColonnaDi(tabella, T_NOVITA).setMaxWidth(120);
        }
        AdattaScorrimento(tabella, scorri, INTESTAZIONE);
        //sotto una certa larghezza gli argomenti non ci stanno accanto al campo di ricerca
        for (int i = 4; i < argomenti.length; i++) argomenti[i].setVisible(getWidth() == 0 || getWidth() > (i == argomenti.length - 1 ? 0 : 1100));
        dove.setPreferredSize(new Dimension(stretta ? 200 : 300, 32));
    }

    /** L'elenco si prende lo spazio che gli serve, lasciandone più della metà al testo. */
    private void AltezzaElenco() {
        int alto = getHeight() < 1 ? 800 : getHeight(), righe = Math.max(3, Math.min(tabella.getRowCount(), (alto - 340) * 4 / 10 / Math.max(1, tabella.getRowHeight())));
        Dimension d = new Dimension(100, INTESTAZIONE + righe * tabella.getRowHeight() + 3);
        if (d.equals(scorri.getPreferredSize())) return;
        scorri.setPreferredSize(d);
        scorri.revalidate();
    }

    // ------------------------------------------------------------------------------------------------ archivio

    /** Rilegge il catalogo dal disco e prepara la ricerca. */
    void Ricarica() {
        archivio++;
        giro++;
        atti = Principale_NormativaVista.Atti(Principale_Normativa.LeggiCatalogo());
        Map<String, Atto> m = new HashMap<>();
        for (Atto a : atti) m.put(a.chiave(), a);
        perChiave = m;
        piatti.clear();
        quadri.clear();
        aperti.clear();
        indicizzati = 0;
        pagine.show(centro, atti.isEmpty() ? VUOTA : PIENA);
        if (atti.isEmpty()) return;
        Map<String, String> adesso = Principale_NormativaVista.Impronte(atti);
        viste = Principale_NormativaVista.LeggiViste(DatabaseH2.NormativaTesto_Leggi(VISTE));
        novita = new LinkedHashMap<>(Principale_NormativaVista.Novita(viste, adesso));
        soloNovita = Set.of();
        if (viste.isEmpty()) ScriviViste();
        String c = atto == null ? null : atto.chiave();
        atto = c == null ? null : perChiave.get(c);
        testo = null;
        Novita();
        Indicizza();
        Riempi(true);
    }

    private void Aggiorna() {
        boolean cera = !atti.isEmpty();
        Funzioni.RisultatoNormativa r = Principale_Normativa.Aggiorna(Finestra());
        if (r == null || !r.riuscito()) return;
        Ricarica();
        if (novita.isEmpty() && cera && r.falliti().isEmpty() && !r.interrotto()) striscia.Mostra("L'archivio era già aggiornato.", "");
        soloQuesti.setVisible(!novita.isEmpty());
        letti.setVisible(!novita.isEmpty());
    }

    private void Novita() {
        boolean ci = !novita.isEmpty() || !soloNovita.isEmpty();
        soloQuesti.setVisible(ci);
        letti.setVisible(!novita.isEmpty());
        soloQuesti.setText(soloNovita.isEmpty() ? "Mostra solo questi" : "Mostra tutti");
        String q = Principale_NormativaVista.Quante(novita.values());
        if (ci) striscia.Mostra(novita.isEmpty() ? "Li hai aperti tutti." : "Dall'ultimo aggiornamento: " + q + ".", novita.isEmpty() ? "" : "Restano segnati finché non li apri.");
        else striscia.Mostra("", "");
    }

    private void Visto(Atto a) {
        if (novita.remove(a.chiave()) == null) return;
        ScriviViste();
        Novita();
        for (int i = 0; i < modello.getRowCount(); i++) if (a.chiave().equals(modello.getValueAt(i, T_CHIAVE))) modello.setValueAt("", i, T_NOVITA);
        if (novita.isEmpty() && soloNovita.isEmpty()) Larghezze();
    }

    /** Quelli ancora da aprire restano con l'impronta di prima, o senza se sono nuovi. */
    private void ScriviViste() {
        Map<String, String> m = new LinkedHashMap<>(Principale_NormativaVista.Impronte(atti));
        novita.keySet().forEach(k -> {
            if (viste.containsKey(k)) m.put(k, viste.get(k));
            else m.remove(k);
        });
        viste = m;
        DatabaseH2.NormativaTesto_Scrivi(VISTE, VISTE, Principale_NormativaVista.Viste(m));
    }

    /** Legge tutti i testi, una volta sola: dopo vengono dal database. Si comincia da quelli in cui si cerca. */
    private void Indicizza() {
        int questo = archivio;
        List<Atto> l = atti;
        Runnable lavoro = () -> {
            for (Atto a : l) {
                List<Quadro> q = new ArrayList<>();
                for (Testo t : a.Cercabili()) {
                    if (questo != archivio) return;
                    List<Pezzo> p = Principale_Normativa.Pezzi(t.d());
                    piatti.put(t.d().percorso(), p.stream().map(x -> Principale_NormativaVista.Piatto(x.Testo())).toList());
                    for (String n : Principale_NormativaVista.Quadri(a)) {
                        int[] d = Principale_NormativaVista.Quadro(p, n);
                        if (d != null && q.stream().noneMatch(x -> x.nome().equals(n))) q.add(new Quadro(n, t, d[0], d[1]));
                    }
                }
                q.sort(Comparator.comparing(x -> Principale_NormativaVista.Quadri(a).indexOf(x.nome())));
                if (!q.isEmpty()) quadri.put(a.chiave(), q);
                SullaPagina(() -> Indicizzato(questo, a));
            }
            for (Atto a : l) for (Testo t : a.testi()) {
                if (questo != archivio) return;
                if (!piatti.containsKey(t.d().percorso())) Principale_Normativa.PreparaTesto(t.d());
            }
        };
        if (subito) {
            lavoro.run();
            return;
        }
        Thread t = new Thread(lavoro, "Normativa-Indicizzazione");
        t.setDaemon(true);
        t.start();
    }

    private void SullaPagina(Runnable r) {
        if (subito) r.run();
        else SwingUtilities.invokeLater(r);
    }

    private void Indicizzato(int questo, Atto a) {
        if (questo != archivio) return;
        indicizzati++;
        if (atto != null && atto.famiglia() == Famiglia.ISTRUZIONI && a.quando().equals(atto.quando())) Quadri();
        if (ricerca.Vuota()) QuantiSono();
        //cercando, i risultati arrivano man mano: rifare tutto a ogni atto sarebbe un lampeggio
        else if (indicizzati % 12 == 0 || indicizzati == atti.size()) Riempi(false);
    }

    // ------------------------------------------------------------------------------------------------ elenco

    private void CercaAdesso() {
        aspetta.stop();
        Ricerca r = Principale_NormativaVista.Cerca(cerca.getText());
        if (r.scritto().equals(ricerca.scritto())) return;
        ricerca = r;
        Riempi(true);
    }

    private int Passaggi(Atto a, Ricerca r) {
        return a.Cercabili().stream().flatMap(t -> piatti.getOrDefault(t.d().percorso(), List.of()).stream()).mapToInt(p -> Principale_NormativaVista.Quanti(p, r)).sum();
    }

    /** @param riapri se la ricerca o i filtri sono cambiati: il testo va rimesso sul primo passaggio */
    private void Riempi(boolean riapri) {
        List<Atto> base = atti.stream().filter(a -> argomento.Passa(a) && (soloNovita.isEmpty() || soloNovita.contains(a.chiave()))).toList();
        Map<Atto, Integer> n = new HashMap<>();
        if (!ricerca.Vuota()) {
            ricerca = Principale_NormativaVista.Cerca(ricerca.scritto());
            for (Atto a : base) n.put(a, Passaggi(a, ricerca));
            if (n.values().stream().allMatch(x -> x == 0) && base.stream().noneMatch(a -> Principale_NormativaVista.PerNome(a, ricerca)) && ricerca.Parole().PerParole()) {
                ricerca = ricerca.Parole();
                for (Atto a : base) n.put(a, Passaggi(a, ricerca));
            }
            Ricerca r = ricerca;
            base = base.stream().filter(a -> n.get(a) > 0 || Principale_NormativaVista.PerNome(a, r))
                    .sorted(Comparator.comparing((Atto a) -> !Principale_NormativaVista.PerNome(a, r)).thenComparing(a -> -n.get(a))).toList();
        }
        Riquadri(base, n);
        List<Atto> righe = base.stream().filter(a -> famiglia == null || a.famiglia() == famiglia).toList();
        java.awt.Point dovEra = scorri.getViewport().getViewPosition();
        riempimento = true;
        try {
            GUI_CoperturaRapporti.Riempi(ordine, modello, () -> {
                for (Atto a : righe) modello.addRow(new Object[] {a.nome(), a.tema(), a.data() == null ? a.quando() : a.data().toString(), ricerca.Vuota() ? a.testi().size() : n.get(a),
                    !novita.containsKey(a.chiave()) ? "" : novita.get(a.chiave()) == Novita.NUOVO ? "Nuovo" : "Cambiato", a.chiave()});
            });
            Riseleziona(tabella, T_CHIAVE, atto == null ? Set.of() : Set.of(atto.chiave()), true);
            //i risultati che arrivano mentre si legge non spostano l'elenco
            if (!riapri) scorri.getViewport().setViewPosition(dovEra);
        } finally {
            riempimento = false;
        }
        QuantiSono();
        Larghezze();
        AltezzaElenco();
        Atto a = Scelto();
        if (a == null) Nessuno();
        else if (riapri || a != atto || testo == null && !inArrivo) Apri(a);
        else if (!ricerca.Vuota() && !inArrivo) Carica(a.Cercabili(), () -> {
            //i testi letti nel frattempo aggiungono passaggi, senza spostare chi legge
            Posti();
            Trovati();
        });
    }

    private void Riquadri(List<Atto> l, Map<Atto, Integer> n) {
        boolean ric = !ricerca.Vuota();
        LocalDate ultimo = atti.stream().flatMap(a -> a.testi().stream()).map(t -> t.d().scaricatoIl()).filter(Objects::nonNull).max(Comparator.naturalOrder()).orElse(null);
        List<String> k = new ArrayList<>(List.of("TUTTI"));
        for (Famiglia f : Famiglia.values()) if (atti.stream().anyMatch(a -> a.famiglia() == f)) k.add(f.name());
        carte.Riempi(k, x -> {
            Famiglia f = x.equals("TUTTI") ? null : Famiglia.valueOf(x);
            List<Atto> suoi = l.stream().filter(a -> f == null || a.famiglia() == f).toList();
            int p = suoi.stream().mapToInt(a -> n.getOrDefault(a, 0)).sum();
            String sotto = ric ? Passaggi(p) : f == null ? ultimo == null ? "" : "aggiornati al " + FunzioniDate.DataItaliana(ultimo.toString()) : f.sotto;
            return new CartaAnno(f == null ? "Tutti" : f.nome, f == null ? Atti(suoi.size()) : String.valueOf(suoi.size()), Testuale(MascheraUI.EtichettaPiccola(sotto)));
        }, x -> {
            famiglia = x.equals("TUTTI") ? null : Famiglia.valueOf(x);
            Riempi(true);
        });
        carte.Accendi(famiglia == null ? "TUTTI" : famiglia.name());
        Icone.AdattaIconeAlTema(carte);
    }

    private static String Atti(int n) {
        return n == 1 ? "1 atto" : n + " atti";
    }

    private static String Passaggi(int n) {
        return n == 1 ? "1 passaggio" : Principale_PulizieVista.Numero(n) + " passaggi";
    }

    private void QuantiSono() {
        String s = tabella.getRowCount() == 0 ? ricerca.Vuota() ? "Nessun atto con questi filtri." : ricerca.NelTesto() ? "Nessun risultato." : "Per cercare nei testi servono almeno tre lettere." : ricerca.PerParole()
                ? "La frase intera non c'è. Questi testi hanno tutte le parole, nella stessa pagina o nello stesso articolo." : ricerca.Vuota() ? Atti(tabella.getRowCount()) + "." : ricerca.NelTesto() ? "Si cerca nel testo attuale di ogni atto." : "Per cercare nei testi servono almeno tre lettere.";
        if (indicizzati < atti.size()) s += " Leggo i testi per la ricerca, " + indicizzati + " di " + atti.size() + ".";
        quanti.setText(s);
    }

    private Atto Scelto() {
        int r = tabella.getSelectedRow();
        return r < 0 ? null : perChiave.get(String.valueOf(modello.getValueAt(tabella.convertRowIndexToModel(r), T_CHIAVE)));
    }

    // ------------------------------------------------------------------------------------------------ leggere

    /** Legge questi testi, o li prende fra quelli aperti da poco, e poi continua sull'EDT. */
    private void Carica(Collection<Testo> l, Runnable poi) {
        int questo = ++giro;
        inArrivo = false;
        //get e non containsKey: quelli che servono adesso diventano i più recenti, o arrivando gli altri si butterebbero proprio loro
        List<Testo> mancano = l.stream().filter(t -> aperti.get(t.d().percorso()) == null).toList();
        if (mancano.isEmpty()) {
            poi.run();
            return;
        }
        inArrivo = true;
        Runnable lavoro = () -> {
            Map<String, List<Pezzo>> m = new LinkedHashMap<>();
            for (Testo t : mancano) m.put(t.d().percorso(), Principale_Normativa.Pezzi(t.d()));
            SullaPagina(() -> {
                aperti.putAll(m);
                if (questo != giro) return;
                inArrivo = false;
                poi.run();
            });
        };
        if (subito) lavoro.run();
        else lettore.execute(lavoro);
    }

    private List<Pezzo> Di(Testo t) {
        return aperti.getOrDefault(t.d().percorso(), List.of());
    }

    private void Apri(Atto a) {
        atto = a;
        confronto = false;
        leggi.setSelected(true);
        boolean cercato = ricerca.NelTesto() && Passaggi(a, ricerca) > 0;
        List<String> suoi = Principale_NormativaVista.Quadri(a);
        Carica(cercato || !suoi.isEmpty() ? a.Cercabili() : List.of(a.Primo()), () -> {
            Quadro q = suoi.stream().flatMap(n -> Dove(a, n).stream()).findFirst().orElse(null);
            Posti();
            if (cercato && !posti.isEmpty()) {
                passaggio = 0;
                Mostra(posti.get(0).testo(), posti.get(0).pezzo(), -1);
            } else if (q != null) Mostra(q.testo(), q.pezzo(), q.posto());
            else {
                int[] d = Principale_NormativaVista.Inizio(a, Di(a.Primo()));
                Mostra(a.Primo(), d[0], d[1]);
            }
        });
    }

    /** Dove comincia questo quadro, nei testi già aperti: l'indice potrebbe non averli ancora letti. */
    private List<Quadro> Dove(Atto a, String quadro) {
        for (Testo t : a.Cercabili()) {
            int[] d = Principale_NormativaVista.Quadro(Di(t), quadro);
            if (d != null) return List.of(new Quadro(quadro, t, d[0], d[1]));
        }
        return List.of();
    }

    /** I passaggi trovati nell'atto scelto. Leggendo una versione che non è quella in cui si cerca, i suoi. */
    private void Posti() {
        List<Posto> l = new ArrayList<>();
        if (atto != null && ricerca.NelTesto()) {
            List<Testo> dove = testo == null || atto.Cercabili().contains(testo) || !atto.testi().contains(testo) ? atto.Cercabili() : List.of(testo);
            for (Testo t : dove) {
                List<Pezzo> p = Di(t);
                for (int i = 0; i < p.size(); i++) for (int j = 0, n = Principale_NormativaVista.Passaggi(p.get(i).Testo(), ricerca).size(); j < n; j++) l.add(new Posto(t, i, j));
            }
        }
        posti = l;
        passaggio = Math.max(0, Math.min(passaggio, l.size() - 1));
    }

    private void VaiAlPassaggio(int passo) {
        if (posti.isEmpty()) return;
        passaggio = Math.floorMod(passaggio + passo, posti.size());
        confronto = false;
        leggi.setSelected(true);
        Mostra(posti.get(passaggio).testo(), posti.get(passaggio).pezzo(), -1);
    }

    private void VaiAlPezzo(int i) {
        if (i < 0 || i >= pezzi.size()) return;
        //scegliendo a mano una pagina il passaggio diventa il primo da lì in poi
        for (int k = 0; k < posti.size(); k++) if (posti.get(k).testo() == testo && posti.get(k).pezzo() >= i) {
            passaggio = k;
            break;
        }
        if (confronto) {
            pezzo = i;
            Mostra(testo, i, 0);
            Confronta(true);
        } else Mostra(testo, i, 0);
    }

    private void ApriTesto(Testo t) {
        Pezzo era = pezzo < pezzi.size() ? pezzi.get(pezzo) : null;
        confronto = false;
        leggi.setSelected(true);
        Carica(List.of(t), () -> {
            testo = t;
            Posti();
            //la stessa cosa in un'altra versione, se c'è
            List<Pezzo> p = Di(t);
            for (int i = 0; era != null && !era.articolo().isEmpty() && i < p.size(); i++) if (p.get(i).articolo().equals(era.articolo())) {
                int[] d = Principale_NormativaVista.Inizio(atto, List.of(p.get(i)));
                Mostra(t, i, d[1]);
                return;
            }
            int[] d = Principale_NormativaVista.Inizio(atto, p);
            Mostra(t, d[0], d[1]);
        });
    }

    /** @param dove a che punto del pezzo andare, {@code -1} per il passaggio trovato */
    private void Mostra(Testo t, int i, int dove) {
        testo = t;
        pezzi = Di(t);
        pezzo = Math.max(0, Math.min(i, pezzi.size() - 1));
        riempimento = true;
        try {
            if (this.dove.getItemCount() != pezzi.size() || !Objects.equals(this.dove.getClientProperty("di"), t.d().percorso())) {
                this.dove.putClientProperty("di", t.d().percorso());
                this.dove.setModel(new javax.swing.DefaultComboBoxModel<>(pezzi.stream().map(Pezzo::nome).toArray(String[]::new)));
            }
            this.dove.setSelectedIndex(pezzi.isEmpty() ? -1 : pezzo);
            posto = Scrivi(dove);
        } finally {
            riempimento = false;
        }
        this.dove.setVisible(pezzi.size() > 1);
        indietro.setVisible(pezzi.size() > 1);
        avanti.setVisible(pezzi.size() > 1);
        indietro.setEnabled(pezzo > 0);
        avanti.setEnabled(pezzo < pezzi.size() - 1);
        titolo.setText(atto.nome() + (atto.testi().size() > 1 && atto.famiglia() != Famiglia.LEGGI ? ", " + t.versione().toLowerCase(java.util.Locale.ITALIAN) : ""));
        versioniPrima = pezzi.isEmpty() || pezzi.get(pezzo).articolo().isEmpty() ? List.of() : atto.Prima(t);
        sceltaModo.setVisible(!versioniPrima.isEmpty());
        modi.show(lettura, LEGGI);
        Trovati();
        Destra();
    }

    private void Trovati() {
        trovati.setVisible(!posti.isEmpty());
        if (!posti.isEmpty()) quale.setText("Passaggio " + (passaggio + 1) + " di " + Principale_PulizieVista.Numero(posti.size()));
    }

    private void Nessuno() {
        giro++;
        atto = null;
        testo = null;
        pezzi = List.of();
        posti = List.of();
        riempimento = true;
        dove.setModel(new javax.swing.DefaultComboBoxModel<>());
        dove.putClientProperty("di", null);
        foglio.setDocument(new DefaultStyledDocument());
        riempimento = false;
        for (JComponent x : new JComponent[] {dove, indietro, avanti, trovati, sceltaModo, schedaCitazione, schedaQuadri, schedaAnni, schedaTesti, schedaSapere}) x.setVisible(false);
        titolo.setText(" ");
        modi.show(lettura, LEGGI);
        Metti(dentroScelto, 9, List.of(Titolo("Nessun atto"), OpzioniUI.Spento(ricerca.Vuota() ? "Con questi filtri non c'è niente." : "Prova con una parola sola, o togli i filtri.")));
        destra.revalidate();
        destra.repaint();
    }

    // ------------------------------------------------------------------------------------------------ il foglio

    private static boolean Scuro() {
        return com.formdev.flatlaf.FlatLaf.isLafDark();
    }

    private static SimpleAttributeSet Stile(boolean grasso, Color sfondo, Color lettere, boolean barrato) {
        SimpleAttributeSet s = new SimpleAttributeSet();
        if (grasso) StyleConstants.setBold(s, true);
        if (sfondo != null) StyleConstants.setBackground(s, sfondo);
        if (lettere != null) StyleConstants.setForeground(s, lettere);
        if (barrato) StyleConstants.setStrikeThrough(s, true);
        return s;
    }

    private static void Aggiungi(DefaultStyledDocument d, String s, AttributeSet a) {
        try {
            d.insertString(d.getLength(), s, a);
        } catch (BadLocationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void Distanze(DefaultStyledDocument d) {
        SimpleAttributeSet p = new SimpleAttributeSet();
        StyleConstants.setSpaceBelow(p, 8);
        StyleConstants.setLineSpacing(p, 0.14f);
        d.setParagraphAttributes(0, d.getLength() + 1, p, false);
    }

    private static final java.util.regex.Pattern IN_TESTA = java.util.regex.Pattern.compile("^(\\(\\()?(\\d+(-[a-z]+)*\\.|[a-z]+(-[a-z]+)*\\))(?=\\s)"),
            TITOLO = java.util.regex.Pattern.compile("^(SEZIONE |QUADRO |MODALITÀ |\\d+(\\.\\d+)*\\.? \\p{Lu}).*[^.;:,]$");

    /** Riempie il foglio con il pezzo scelto. @return il punto da cui si legge */
    private int Scrivi(int dove) {
        DefaultStyledDocument d = new DefaultStyledDocument();
        if (pezzi.isEmpty()) {
            Aggiungi(d, testo != null && testo.nota().equals(Principale_NormativaVista.SCANSIONE) ? "È una scansione: si legge aprendo il file.\nLo stesso testo, da leggere e cercare qui, è nell'altra versione."
                    : "Il testo non è su questo computer, o non si riesce a leggere.\nSi scarica con «Aggiorna da GitHub».", Stile(false, null, MascheraUI.ColoreSecondario(), false));
            Distanze(d);
            foglio.setDocument(d);
            return 0;
        }
        String s = pezzi.get(pezzo).Testo();
        Aggiungi(d, s, null);
        int i = 0;
        for (String r : pezzi.get(pezzo).paragrafi()) {
            java.util.regex.Matcher m = IN_TESTA.matcher(r);
            if (r.length() < 130 && TITOLO.matcher(r).matches()) d.setCharacterAttributes(i, r.length(), Stile(true, null, null, false), false);
            else if (m.find()) d.setCharacterAttributes(i, m.end(), Stile(true, null, null, false), false);
            i += r.length() + 1;
        }
        List<int[]> l = Principale_NormativaVista.Passaggi(s, ricerca);
        Posto p = posti.isEmpty() ? null : posti.get(passaggio);
        int scelto = p != null && p.testo() == testo && p.pezzo() == pezzo ? p.quale() : -1;
        AttributeSet tenue = Stile(false, Scuro() ? new Color(0x4D4220) : new Color(0xFFF1B8), Scuro() ? Color.WHITE : Color.BLACK, false),
                forte = Stile(false, Scuro() ? new Color(0x8A6A12) : new Color(0xFFD24D), Scuro() ? Color.WHITE : Color.BLACK, false);
        if (!l.isEmpty()) for (int[] x : Principale_NormativaVista.Altri(s, ricerca)) d.setCharacterAttributes(x[0], x[1] - x[0], tenue, false);
        for (int k = 0; k < l.size(); k++) d.setCharacterAttributes(l.get(k)[0], l.get(k)[1] - l.get(k)[0], k == scelto ? forte : tenue, false);
        Distanze(d);
        foglio.setDocument(d);
        int vai = dove >= 0 ? dove : scelto >= 0 ? l.get(scelto)[0] : 0;
        ScorriA(foglio, vai, dove < 0 ? 110 : 10);
        return vai;
    }

    /** Porta un punto del testo in vista. Le righe hanno un posto solo dopo che il foglio si è disposto. */
    private static void ScorriA(JTextPane t, int punto, int sopra) {
        SwingUtilities.invokeLater(() -> {
            if (t.getWidth() <= 0 || punto > t.getDocument().getLength()) return;
            try {
                java.awt.geom.Rectangle2D r = t.modelToView2D(punto);
                if (r != null) t.scrollRectToVisible(new Rectangle(0, punto == 0 ? 0 : Math.max(0, (int) r.getY() - sopra), 1, Math.max(1, t.getVisibleRect().height)));
            } catch (BadLocationException e) {
                LoggerGC.ScriviErrore(e);
            }
        });
    }

    // ------------------------------------------------------------------------------------------------ com'era e com'è

    void Confronta(boolean si) {
        confronto = si;
        (si ? comeEra : leggi).setSelected(true);
        if (!si) {
            modi.show(lettura, LEGGI);
            return;
        }
        List<Testo> l = versioniPrima;
        String articolo = pezzi.get(pezzo).articolo();
        Carica(l, () -> {
            //si parte dall'ultima versione diversa: le più recenti spesso sono uguali
            Testo diversa = l.stream().filter(t -> !Principale_NormativaVista.Confronta(Di(t), pezzi, articolo).cambi().isEmpty()).findFirst().orElse(l.get(0));
            riempimento = true;
            prima.setModel(new javax.swing.DefaultComboBoxModel<>(l.stream().map(t -> t.versione().replace("Al ", "il ")).toArray(String[]::new)));
            prima.setSelectedIndex(l.indexOf(diversa));
            riempimento = false;
            MostraConfronto(diversa);
        });
    }

    private void MostraConfronto(Testo era) {
        Confronto c = Principale_NormativaVista.Confronta(Di(era), pezzi, pezzi.get(pezzo).articolo());
        cambiati.setText(c.Riassunto());
        DefaultStyledDocument a = new DefaultStyledDocument(), b = new DefaultStyledDocument();
        Color grigio = MascheraUI.ColoreSecondario();
        AttributeSet via = Stile(false, Scuro() ? new Color(0x5A2A28) : new Color(0xF9D3D0), null, true), nuovo = Stile(false, Scuro() ? new Color(0x234A2C) : new Color(0xCDEBD1), null, false),
                spento = Stile(false, null, grigio, false);
        if (c.cambi().isEmpty()) {
            Aggiungi(a, "Quest'articolo è uguale nelle due versioni.", spento);
            Aggiungi(b, "Quest'articolo è uguale nelle due versioni.", spento);
        }
        for (Cambio x : c.cambi()) {
            Aggiungi(a, x.Era(25), via, spento, "Non c'era.");
            Aggiungi(b, x.E(25), nuovo, spento, "Non c'è più.");
        }
        Distanze(a);
        Distanze(b);
        foglioEra.setDocument(a);
        foglioE.setDocument(b);
        ScorriA(foglioEra, 0, 0);
        ScorriA(foglioE, 0, 0);
        modi.show(lettura, CONFRONTA);
    }

    private static void Aggiungi(DefaultStyledDocument d, List<Parola> l, AttributeSet cambiata, AttributeSet spento, String senza) {
        if (l.isEmpty()) Aggiungi(d, senza, spento);
        for (Parola p : l) Aggiungi(d, p.testo() + " ", p.che() != 0 ? cambiata : p == Principale_NormativaVista.SALTO ? spento : null);
        Aggiungi(d, "\n", null);
    }

    // ------------------------------------------------------------------------------------------------ a destra

    private void Destra() {
        Atto a = atto;
        Testo t = testo;
        List<JComponent> l = new ArrayList<>(List.of(SezioniUI.Fila(FlowLayout.LEFT, 4, SezioniUI.Pillola(a.famiglia().uno, Colore.GRIGIO),
                a.stato().isEmpty() ? SezioniUI.Pillola(a.quando(), Colore.GRIGIO) : SezioniUI.Pillola(a.stato(), Colore.ARANCIO)), Titolo(a.nome()), GUI_Dashboard.TestoACapo(a.tema())));
        l.add(OpzioniUI.Pulsante("Apri il file", "Documento", true, () -> Principale_Normativa.ApriCopia(testo.d(), Finestra())));
        JButton sito = OpzioniUI.Pulsante("Sito ufficiale", "ApriLink", false, () -> Principale_Normativa.ApriFonteUfficiale(Ufficiale(), Finestra()));
        sito.setEnabled(Principale_Normativa.UrlApribile(Ufficiale()));
        sito.setToolTipText("Apre nel browser la pagina da cui il testo è stato scaricato");
        copia.setText("Copia citazione");
        l.add(Affianco(sito, copia));
        Metti(dentroScelto, 9, l);
        Citazione();
        schedaCitazione.setVisible(true);
        Quadri();
        Testi();
        List<JComponent> s = new ArrayList<>();
        boolean parentesi = a.famiglia() == Famiglia.LEGGI && !pezzi.isEmpty() && pezzi.get(pezzo).Testo().contains("((");
        for (String[] x : Principale_NormativaVista.DaSapere(a, t, parentesi)) s.add(EffettoSpostamento.Fatto(x[0], x[1]));
        Metti(dentroSapere, 9, s);
        schedaSapere.setVisible(!s.isEmpty());
        destra.revalidate();
        destra.repaint();
    }

    /** Un estratto non ha un indirizzo suo: vale quello del testo intero dello stesso giorno. */
    private DocumentoNormativa Ufficiale() {
        if (testo.d().ufficiale()) return testo.d();
        List<Testo> u = atto.testi().stream().filter(x -> x.d().ufficiale()).toList();
        return u.stream().filter(x -> x.versione().equals(testo.versione())).findFirst().orElse(u.isEmpty() ? testo : u.get(u.size() - 1)).d();
    }

    private void Citazione() {
        if (testo == null || pezzi.isEmpty()) citazione.setText(atto.citazione());
        else citazione.setText(Principale_NormativaVista.Citazione(atto, testo, pezzi.get(pezzo), posto));
        if (!copia.getText().equals("Copia citazione")) copia.setText("Copia citazione");
    }

    private void CopiaCitazione() {
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(citazione.getText()), null);
        copia.setText("Copiata");
    }

    private void Quadri() {
        boolean si = atto != null && atto.famiglia() == Famiglia.ISTRUZIONI;
        List<JComponent> l = new ArrayList<>();
        if (si) {
            ButtonGroup g = new ButtonGroup();
            for (Atto a : atti) if (a.famiglia() == Famiglia.ISTRUZIONI && a.quando().equals(atto.quando()) && quadri.containsKey(a.chiave())) {
                List<JComponent> b = new ArrayList<>();
                for (Quadro q : quadri.get(a.chiave())) {
                    JToggleButton x = new JToggleButton("Quadro " + q.nome() + ", pag. " + (q.pezzo() + 1), a == atto && testo == q.testo() && pezzo == q.pezzo());
                    x.addActionListener(e -> ApriQuadro(a, q));
                    g.add(x);
                    b.add(x);
                }
                l.add(MascheraUI.EtichettaPiccola(a.nome()));
                l.add(SezioniUI.FilaACapo(6, b.toArray(JComponent[]::new)));
            }
            List<String> anni = atti.stream().filter(a -> a.famiglia() == Famiglia.ISTRUZIONI).map(Atto::quando).distinct().sorted().toList();
            JToggleButton[] v = anni.stream().map(x -> new JToggleButton(x, x.equals(atto.quando()))).toArray(JToggleButton[]::new);
            dentroAnni.removeAll();
            dentroAnni.add(Selettore(v, i -> CambiaAnno(anni.get(i))), BorderLayout.CENTER);
        }
        if (si) Metti(dentroQuadri, 7, l);
        schedaQuadri.setVisible(!l.isEmpty());
        schedaAnni.setVisible(si);
        destra.revalidate();
    }

    private void ApriQuadro(Atto a, Quadro q) {
        Scegli(a);
        Carica(List.of(q.testo()), () -> {
            atto = a;
            Mostra(q.testo(), q.pezzo(), q.posto());
        });
    }

    private void CambiaAnno(String anno) {
        String modello = atto.nome().replaceAll(" \\d{4}$", "");
        atti.stream().filter(a -> a.famiglia() == Famiglia.ISTRUZIONI && a.nome().equals(modello + " " + anno)).findFirst().ifPresent(a -> {
            Scegli(a);
            Apri(a);
        });
    }

    /** Accende la sua riga, se con i filtri di adesso c'è. */
    private void Scegli(Atto a) {
        riempimento = true;
        Riseleziona(tabella, T_CHIAVE, Set.of(a.chiave()), false);
        riempimento = false;
        Visto(a);
    }

    private void Testi() {
        List<JComponent> l = new ArrayList<>();
        List<Testo> parti = atto.Versioni(true), interi = atto.Versioni(false), tempo = atto.testi().stream().filter(Testo::nelTempo).toList();
        if (atto.testi().size() > 1) {
            List<List<Testo>> gruppi = new ArrayList<>();
            List<JToggleButton> v = new ArrayList<>();
            String[] nomi = {"Parte sulle cripto", "Testo intero", "Nel tempo"};
            List<List<Testo>> tutti = List.of(parti, interi, tempo);
            for (int i = 0; i < 3; i++) if (!tutti.get(i).isEmpty()) {
                gruppi.add(tutti.get(i));
                v.add(new JToggleButton(nomi[i], tutti.get(i).contains(testo)));
            }
            if (gruppi.size() > 1) l.add(Selettore(v.toArray(JToggleButton[]::new), i -> ApriTesto(gruppi.get(i).stream().filter(x -> x.versione().equals(testo.versione())).findFirst().orElse(gruppi.get(i).get(0)))));
            for (Testo t : gruppi.stream().filter(g -> g.contains(testo)).findFirst().orElse(List.of())) l.add(new Voce(t, t == testo));
        }
        Metti(dentroTesti, 6, l);
        schedaTesti.setVisible(!l.isEmpty());
    }

    /** Una versione da scegliere: il nome, e sotto che cos'ha di diverso. Quella aperta ha una riga a sinistra. */
    private final class Voce extends JToggleButton {
        private static final long serialVersionUID = 1L;

        Voce(Testo t, boolean aperta) {
            setLayout(new BorderLayout(0, 1));
            setSelected(aperta);
            add(Testuale(aperta ? Grande(t.versione(), 0f) : new JLabel(t.versione())), BorderLayout.NORTH);
            if (!t.nota().isEmpty()) add(Testuale(MascheraUI.EtichettaPiccola(t.nota())), BorderLayout.CENTER);
            putClientProperty("JButton.buttonType", "toolBarButton");
            putClientProperty("FlatLaf.style", "toolbar.selectedBackground: null");
            setBorder(BorderFactory.createEmptyBorder(2, 11, 2, 4));
            getAccessibleContext().setAccessibleName(t.versione() + (t.nota().isEmpty() ? "" : ", " + t.nota()));
            addActionListener(e -> {
                setSelected(true);
                if (!aperta) ApriTesto(t);
            });
        }

        @Override
        public Dimension getPreferredSize() {
            return getLayout().preferredLayoutSize(this);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (!isSelected()) return;
            g.setColor(Accento());
            g.fillRect(0, 1, 3, getHeight() - 2);
        }
    }

    private Window Finestra() {
        return SwingUtilities.getWindowAncestor(this);
    }

    // ------------------------------------------------------------------------------------------------ prove e test

    JTable Tabella() {
        return tabella;
    }

    JTextPane FoglioAperto() {
        return foglio;
    }

    JTextPane[] FogliDelConfronto() {
        return new JTextPane[] {foglioEra, foglioE};
    }

    String CitazioneMostrata() {
        return citazione.getText();
    }

    String Avviso() {
        return striscia.isVisible() ? striscia.Testo() : "";
    }

    String Conteggio() {
        return quanti.getText();
    }

    String PassaggioMostrato() {
        return trovati.isVisible() ? quale.getText() : "";
    }

    void VaiAllArticolo(String articolo) {
        for (int i = 0; i < pezzi.size(); i++) if (pezzi.get(i).articolo().equals(articolo)) {
            VaiAlPezzo(i);
            return;
        }
    }

    int Versioni() {
        return atto.testi().size();
    }

    void ApriVersione(int i) {
        ApriTesto(atto.testi().get(i));
    }

    boolean Pronta() {
        return !atti.isEmpty() && indicizzati == atti.size();
    }

    void Cerca(String s) {
        cerca.setText(s);
        CercaAdesso();
    }

    /** @return {@code false} se quell'atto non è in elenco */
    boolean ScegliAtto(String nome) {
        for (int i = 0; i < tabella.getRowCount(); i++) if (nome.equals(tabella.getValueAt(i, tabella.convertColumnIndexToView(T_NOME)))) {
            tabella.setRowSelectionInterval(i, i);
            return true;
        }
        return false;
    }
}
