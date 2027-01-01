package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale_PrestitiVista.*;
import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import com.giacenzecrypto.giacenze_crypto.Principale_Prestiti.Origine;
import com.giacenzecrypto.giacenze_crypto.Principale_RT_Vista.StatoAnno;
import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Fatto;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Window;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.HierarchyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ExecutionException;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.Predicate;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JToggleButton;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

/**
 * La scheda <i>Prestiti</i> di Analisi Crypto, scritta a mano (disposizione del 25/12/2026, prima versione del 05/12/2026, decisione D-P6): in alto
 * prestiti aperti e chiusi, restituzioni e liquidazioni, quelle da correggere e il collaterale bloccato, a sinistra l'elenco e sotto la spiegazione
 * della riga scelta, a destra i suoi numeri. I calcoli sono in {@link Principale_Prestiti}, i testi in {@link Principale_PrestitiVista}. Si rilegge
 * ogni volta che diventa visibile. Le correzioni passano dalla finestra della classificazione ({@link GUI_ChiusuraPrestito}).
 *
 * <p>Regole da non rompere:</p>
 * <ul>
 * <li>Prestiti e chiusure scelti si ritrovano con l'ID del movimento, la garanzia con la sua chiave, mai per riga.</li>
 * <li>Le righe di un modello e la lista da cui nascono hanno lo stesso ordine: i disegni delle celle leggono la moneta da lì.</li>
 * <li>I prezzi di adesso si leggono fuori dall'EDT e sono solo informativi.</li>
 * </ul>
 */
public final class GUI_Prestiti_Pannello extends JPanel {

    private static final long serialVersionUID = 1L;

    /** Quello che la scheda chiede alla finestra principale. */
    interface Azioni {
        /** Apre il dettaglio di un movimento. */
        void Dettaglio(String id);

        /**
         * Apre Transazioni Crypto su questi movimenti.
         *
         * @param wallet {@code null} per tutti
         * @param sottoWallet {@code null} per tutti
         * @param moneta {@code null} per tutte
         */
        void ApriMovimenti(String wallet, String sottoWallet, String moneta, LocalDate dal, LocalDate al);

        /** La scheda Classificazione Depositi/Prelievi. */
        void Classificazione();

        /** Una chiusura è stata corretta: serve il ricalcolo. */
        void MovimentiCambiati();
    }

    /** I riquadri in alto, che fanno da filtro. */
    static final String APERTI = "Prestiti aperti", CHIUSI = "Prestiti chiusi", CHIUSURE = "Restituzioni e liquidazioni", CORREGGERE = "Da correggere", GARANZIE = "Collaterale bloccato";
    private static final List<String> CARTE = List.of(APERTI, CHIUSI, CHIUSURE, CORREGGERE, GARANZIE);

    private static final int DATA = 0, NOME = 1, FONDI = 2, VALORE = 3, APERTO = 4, VALORE_APERTO = 5, OGGI = 6, CHIUSO_IL = 7, QUANTE = 8, STATO = 9, ID = 10;
    private static final int C_DATA = 0, C_NOME = 1, C_TIPO = 2, C_ESCE = 3, C_CAPITALE = 4, C_CORRISPETTIVO = 5, C_COSTO = 6, C_PLUS = 7, C_STATO = 8, C_ID = 9;
    private static final int G_NOME = 0, G_MESSO = 1, G_TORNATO = 2, G_LIQUIDATO = 3, G_RESTA = 4, G_STATO = 5, G_CHIAVE = 6;
    private static final int S_DATA = 0, S_COSA = 1, S_ESCE = 2, S_CAPITALE = 3, S_VALORE = 4, S_RESTA = 5, S_ID = 6;
    private static final int P_COSA = 0, P_QTA = 1, P_EURO = 2, P_ID = 3;
    private static final int M_DATA = 0, M_COSA = 1, M_QTA = 2, M_RESTA = 3, M_ID = 4;
    private static final int ALTEZZA_INTESTAZIONE = 30, RIGHE_SOTTO = 6, ANNI_A_VISTA = 4;
    private static final String VUOTO = "vuoto", DATI = "dati", GUIDA = "guida";
    /** Il filtro degli anni più vecchi di quelli con un pulsante: {@code <2022}. */
    private static final String PRIMA_DEL = "<";

    /** Da dove si leggono i prezzi di adesso, sostituibile nei test. */
    static Function<Map<String, Moneta>, PrezziOggi> FontePrezzi = Principale_PrestitiVista::LeggiPrezzi;

    private final transient Azioni azioni;

    private final CarteAnni carte = new CarteAnni(this, 134);
    private final JPanel barra = Bordo(0, 0), anni = Bordo(0, 0);
    private final JLabel spiega = Testuale(MascheraUI.EtichettaPiccola(" "));
    private final JComboBox<Voce> doveCombo = new JComboBox<>();
    private final CardLayout carteCentro = new CardLayout(), carteSinistra = new CardLayout();
    private final JPanel centro = new JPanel(carteCentro), sinistra = new JPanel(carteSinistra);
    private final JLabel titoloVuoto = Grande(" ", 2f);
    private final JTextArea testoVuoto = GUI_Dashboard.TestoACapo("");

    private final DefaultTableModel modello = Modello(Set.of(FONDI, VALORE, APERTO, VALORE_APERTO, OGGI), Set.of(QUANTE), "Ricevuto il", "Exchange o wallet", "Fondi ricevuti", "Valevano", "Capitale aperto", "Al prestito valeva",
            "Vale oggi", "Chiuso il", "Chiusure", "Stato", "ID");
    private final JTable elenco = new JTable(modello);
    //Un sorter solo per tutta la vita di ogni tabella: il filtro per colonna di Tabelle si aggancia al primo che trova
    private final TableRowSorter<DefaultTableModel> ordine = new TableRowSorter<>(modello);
    private final JScrollPane scorriElenco = new JScrollPane(elenco);

    private final DefaultTableModel modelloChiusure = Modello(Set.of(C_ESCE, C_CAPITALE, C_CORRISPETTIVO, C_COSTO, C_PLUS), Set.of(), "Data", "Exchange o wallet", "Tipo", "Esce", "Capitale chiuso", "Corrispettivo", "Costo di carico",
            "Plusvalenza", "Stato", "ID");
    private final JTable chiusure = new JTable(modelloChiusure);
    private final TableRowSorter<DefaultTableModel> ordineChiusure = new TableRowSorter<>(modelloChiusure);
    private final JScrollPane scorriChiusure = new JScrollPane(chiusure);

    private final DefaultTableModel modelloGaranzie = Modello(Set.of(G_MESSO, G_TORNATO, G_LIQUIDATO, G_RESTA), Set.of(), "Exchange o wallet", "Messo a garanzia", "Tornato", "Liquidato", "Ancora bloccato", "Stato", "Chiave");
    private final JTable garanzie = new JTable(modelloGaranzie);
    private final TableRowSorter<DefaultTableModel> ordineGaranzie = new TableRowSorter<>(modelloGaranzie);
    private final JScrollPane scorriGaranzie = new JScrollPane(garanzie);

    private final DefaultTableModel modelloStoria = Modello(Set.of(S_ESCE, S_CAPITALE, S_VALORE, S_RESTA), Set.of(), "Data", "Che cosa succede", "Esce", "Capitale chiuso", "Al prestito valeva", "Resta aperto", "ID");
    private final JTable storia = new JTable(modelloStoria);
    private final JScrollPane scorriStoria = new JScrollPane(storia);
    private final DefaultTableModel modelloParti = Modello(Set.of(P_QTA, P_EURO), Set.of(), "Che cosa paga", "Quantità", "Euro", "ID");
    private final JTable parti = new JTable(modelloParti);
    private final JScrollPane scorriParti = new JScrollPane(parti);
    private final DefaultTableModel modelloLotti = Modello(Set.of(P_QTA, P_EURO), Set.of(), "Da dove arriva", "Quantità", "Costo", "ID");
    private final JTable lotti = new JTable(modelloLotti);
    private final JScrollPane scorriLotti = new JScrollPane(lotti);
    private final DefaultTableModel modelloPassi = Modello(Set.of(M_QTA, M_RESTA), Set.of(), "Data", "Che cosa succede", "Quantità", "Resta bloccato", "ID");
    private final JTable passi = new JTable(modelloPassi);
    private final JScrollPane scorriPassi = new JScrollPane(passi);
    private final JLabel totaleParti = Grande(" ", 1f), totaleLotti = Grande(" ", 1f);
    private Tabelle_PopupSelezioneMultipla popup;

    private final JPanel dentroScelto = Bordo(0, 0), dentroEuro = Bordo(0, 0), schedaEuro = MascheraUI.Scheda("Il capitale aperto, in euro", dentroEuro, null);
    private final transient Riquadri manca = new Riquadri("Che cosa manca"), controlla = new Riquadri("Da controllare"), effetto = new Riquadri("Che effetto ha adesso"), differenza = new Riquadri("Da dove viene la differenza"),
            quando = new Riquadri("Quando si chiude"), chiuso = new Riquadri("Come si è chiuso"), quali = new Riquadri("Quali prestiti chiude"), garanzia = new Riquadri("Che cosa si vede");
    private final JButton dettaglio = SezioniUI.Bottone("Dettaglio", "Dettagli", null), vedi = SezioniUI.Bottone("Vedi i movimenti", "Occhio", null), correggi = SezioniUI.Bottone("Correggi la chiusura", "Modifica", null),
            classifica = SezioniUI.Bottone("Classifica un movimento", "Classifica", null), calcolo = SezioniUI.Bottone("Vedi il calcolo", "Calcolatrice", null);
    private JScrollPane colonnaDestra;

    private transient Vista vista = new Vista(List.of(), List.of(), List.of(), false, g -> g);
    /** Le righe dei modelli, nello stesso ordine. */
    private transient List<Prestito> righe = List.of();
    private transient List<Chiusura> righeChiusure = List.of();
    private transient List<Garanzia> righeGaranzie = List.of();
    private transient List<Passo> righeStoria = List.of();
    private transient List<Parte> righeParti = List.of();
    private transient List<Lotto> righeLotti = List.of();
    private transient PrezziOggi prezzi;
    private transient SwingWorker<PrezziOggi, Void> lettura;
    private String carta = APERTI, anno = "", dove = "";
    /** Finché l'utente non sceglie un riquadro si apre il primo che ha qualcosa. */
    private boolean cartaScelta;
    private String prestitoScelto, chiusuraScelta, garanziaScelta;
    private boolean riempimento;
    /** La finestra è stretta: i cinque riquadri ci stanno solo con i nomi corti. */
    private boolean stretto;

    /** Un exchange o wallet nel menu a tendina. */
    private record Voce(String chiave, String nome) {
        @Override
        public String toString() {
            return nome;
        }
    }

    GUI_Prestiti_Pannello(Azioni azioni) {
        this.azioni = azioni;
        PreparaTabelle();
        setLayout(new BorderLayout(0, 10));
        setBorder(BorderFactory.createEmptyBorder(14, 18, 12, 18));
        JPanel alto = Bordo(0, 10);
        alto.add(Testata(), BorderLayout.NORTH);
        alto.add(carte, BorderLayout.CENTER);
        spiega.setMinimumSize(new Dimension(20, spiega.getPreferredSize().height));
        barra.add(anni, BorderLayout.WEST);
        barra.add(spiega, BorderLayout.CENTER);
        doveCombo.setPreferredSize(new Dimension(230, 30));
        doveCombo.setToolTipText("Mostra solo quello di un exchange o wallet");
        barra.add(Fila(0, doveCombo), BorderLayout.EAST);
        alto.add(barra, BorderLayout.SOUTH);
        add(alto, BorderLayout.NORTH);
        add(Centro(), BorderLayout.CENTER);
        ComponentAdapter misure = new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                if (e.getComponent() == GUI_Prestiti_Pannello.this) {
                    boolean ora = getWidth() > 0 && getWidth() < 1090;
                    if (ora != stretto) {
                        //i nomi dei riquadri e degli anni cambiano con lo spazio
                        stretto = ora;
                        SwingUtilities.invokeLater(GUI_Prestiti_Pannello.this::Aggiorna);
                    }
                    Larghezze();
                }
                AltezzaElenco();
            }
        };
        addComponentListener(misure);
        sinistra.addComponentListener(misure);
        doveCombo.addActionListener(e -> {
            if (riempimento || !(doveCombo.getSelectedItem() instanceof Voce v)) return;
            dove = v.chiave();
            Aggiorna();
        });
        dettaglio.addActionListener(e -> {
            String id = MovimentoScelto();
            if (id != null) azioni.Dettaglio(id);
        });
        vedi.addActionListener(e -> Vedi());
        correggi.addActionListener(e -> Correggi());
        classifica.addActionListener(e -> azioni.Classificazione());
        calcolo.addActionListener(e -> {
            Passo p = PassoScelto();
            if (p != null && p.chiusura() != null) MostraChiusura(p.id());
        });
        //i movimenti si caricano dopo il costruttore, e cambiano dalle altre schede
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) Ricarica();
        });
        //Il pannello nasce dopo initComponents: le icone nere vanno adattate al tema qui (Icone è idempotente)
        Icone.AdattaIconeAlTema(this);
    }

    // ------------------------------------------------------------------------------------------------ costruzione

    private static DefaultTableModel Modello(Set<Integer> importi, Set<Integer> interi, String... colonne) {
        return new DefaultTableModel(colonne, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }

            @Override
            public Class<?> getColumnClass(int c) {
                return importi.contains(c) ? BigDecimal.class : interi.contains(c) ? Integer.class : Object.class;
            }
        };
    }

    private JPanel Testata() {
        JPanel titoli = Bordo(0, 2);
        titoli.add(Grande("Prestiti", 6f), BorderLayout.NORTH);
        String testo = "I prestiti in cripto ricavati dai movimenti, con le restituzioni e le liquidazioni che li chiudono.";
        JLabel piccola = Testuale(MascheraUI.EtichettaPiccola(testo));
        //su una finestra stretta si accorcia, invece di spingere i pulsanti fuori
        piccola.setMinimumSize(new Dimension(150, piccola.getPreferredSize().height));
        piccola.setToolTipText(testo);
        titoli.add(piccola, BorderLayout.CENTER);
        JButton classificazione = SezioniUI.Bottone("Classifica un movimento", "Classifica", null), guida = SezioniUI.Bottone("Guida", "Libro", null);
        classificazione.addActionListener(e -> azioni.Classificazione());
        guida.addActionListener(e -> DocumentiAiuto.Apri(DocumentiAiuto.PRESTITI, "sezione-prestiti"));
        JPanel t = Bordo(12, 0);
        t.add(titoli, BorderLayout.CENTER);
        t.add(Fila(6, Piatto(classificazione, "Classifica un movimento", "Apre Depositi e prelievi, dove un deposito diventa un prestito e un prelievo una restituzione"),
                Piatto(guida, "Guida", "Apre il manuale dei prestiti alla sezione di questa scheda")), BorderLayout.EAST);
        return t;
    }

    private static JPanel ConTitolo(JComponent titolo, JComponent corpo) {
        JPanel p = Bordo(0, 6);
        p.add(titolo, BorderLayout.NORTH);
        p.add(corpo, BorderLayout.CENTER);
        return p;
    }

    /** Il titolo di una tabella con il suo totale a destra. Il titolo si accorcia, il totale no. */
    private static JPanel TitoloETotale(String titolo, JLabel totale) {
        JLabel t = Grande(titolo, 1f);
        t.setMinimumSize(new Dimension(20, t.getPreferredSize().height));
        t.setToolTipText(titolo);
        JPanel p = Bordo(8, 0);
        p.add(t, BorderLayout.CENTER);
        p.add(totale, BorderLayout.EAST);
        return p;
    }

    private static JPanel Pagina(JScrollPane sopra, JPanel sotto) {
        sotto.setMinimumSize(new Dimension(200, 110));
        JPanel p = Bordo(0, 12);
        p.add(sopra, BorderLayout.NORTH);
        p.add(sotto, BorderLayout.CENTER);
        return p;
    }

    private JPanel Centro() {
        JPanel vuoto = new JPanel(new GridBagLayout());
        vuoto.setOpaque(false);
        testoVuoto.setForeground(MascheraUI.ColoreSecondario());
        JPanel testi = MascheraUI.Colonna(6, titoloVuoto, testoVuoto);
        testi.setPreferredSize(new Dimension(520, 110));
        vuoto.add(testi);
        //un testo che va a capo, prima di avere una larghezza, chiede un'altezza enorme: senza questo la pagina scorrerebbe
        vuoto.setMinimumSize(new Dimension(200, 110));

        JPanel titoloStoria = Bordo(10, 0);
        titoloStoria.add(Grande("Storia del prestito", 1f), BorderLayout.WEST);
        JLabel sotto = MascheraUI.EtichettaPiccola("Che cosa lo ha chiuso, e quanto restava aperto dopo ogni volta");
        sotto.setMinimumSize(new Dimension(20, sotto.getPreferredSize().height));
        titoloStoria.add(sotto, BorderLayout.CENTER);
        titoloStoria.add(Piatto(calcolo, "Vedi il calcolo", "Apre la restituzione o la liquidazione scelta nella storia, con il conto del suo corrispettivo"), BorderLayout.EAST);
        JPanel conto = new JPanel(new GridLayout(1, 2, 14, 0));
        conto.setOpaque(false);
        conto.add(ConTitolo(TitoloETotale("Come si arriva al corrispettivo", totaleParti), scorriParti));
        conto.add(ConTitolo(TitoloETotale("Che cosa scarica il LiFo", totaleLotti), scorriLotti));
        sinistra.setOpaque(false);
        sinistra.add(Pagina(scorriElenco, ConTitolo(titoloStoria, scorriStoria)), APERTI);
        sinistra.add(Pagina(scorriChiusure, conto), CHIUSURE);
        sinistra.add(Pagina(scorriGaranzie, ConTitolo(Grande("Movimenti della garanzia", 1f), scorriPassi)), GARANZIE);

        colonnaDestra = ColonnaDestra(this, Riquadro(dentroScelto, 12), schedaEuro, manca.scheda, controlla.scheda, effetto.scheda, differenza.scheda, quando.scheda, chiuso.scheda, quali.scheda, garanzia.scheda);
        JPanel pieno = Bordo(14, 0);
        pieno.add(sinistra, BorderLayout.CENTER);
        pieno.add(colonnaDestra, BorderLayout.EAST);
        centro.setOpaque(false);
        centro.add(vuoto, VUOTO);
        centro.add(pieno, DATI);
        centro.add(SenzaPrestiti(), GUIDA);
        return centro;
    }

    /** Chi non ha prestiti trova come si fa a farli comparire. */
    private JPanel SenzaPrestiti() {
        JButton vai = SezioniUI.Bottone("Vai alla classificazione", "Classifica", null);
        Primario(vai, "Vai alla classificazione", "Classifica", "Apre Depositi e prelievi");
        vai.setPreferredSize(Largo(vai, 230, 38));
        vai.addActionListener(e -> azioni.Classificazione());
        String[][] casi = {{"Con AAVE versione 3", "Il programma lo riconosce da solo quando importi il wallet."}, {"Con un exchange", "Si classifica il deposito dei fondi, poi le restituzioni."},
            {"Con una garanzia", "Il prelievo si classifica come Collaterale, e resta fra le tue giacenze."}};
        JPanel tre = new JPanel(new GridLayout(1, 0, 18, 0));
        tre.setOpaque(false);
        for (String[] c : casi) {
            JTextArea t = GUI_Dashboard.TestoACapo(c[1]);
            t.setRows(3);
            JPanel uno = Bordo(0, 1);
            uno.add(Grande(c[0], 0f), BorderLayout.NORTH);
            uno.add(t, BorderLayout.CENTER);
            tre.add(uno);
        }
        JPanel p = Bordo(0, 0);
        p.add(Riquadro(MascheraUI.Colonna(12, Grande("Nei tuoi movimenti non ci sono prestiti", 6f), new JLabel("Un prestito compare qui quando il deposito dei fondi è classificato come Prestito ricevuto."), tre,
                SezioniUI.Fila(FlowLayout.LEFT, 0, vai)), 22), BorderLayout.NORTH);
        p.setMinimumSize(new Dimension(200, 110));
        return p;
    }

    // ------------------------------------------------------------------------------------------------ tabelle

    private static Cella Quantita(IntFunction<String> moneta) {
        return new Cella(Colonne.QUANTITA) {
            @Override
            String Testo(JTable t, Object valore, int r) {
                return QtaBreve((BigDecimal) valore, moneta.apply(r));
            }

            @Override
            String Suggerimento(JTable t, Object valore, int r, String testo) {
                return SchedaUI.Suggerimento(Qta((BigDecimal) valore, moneta.apply(r)));
            }
        };
    }

    /** Il giorno in tabella, l'ora nel suggerimento. */
    private static Cella Giorni() {
        return new Cella(Colonne.TESTO) {
            @Override
            String Testo(JTable t, Object valore, int r) {
                return Giorno(String.valueOf(valore));
            }

            @Override
            String Suggerimento(JTable t, Object valore, int r, String testo) {
                return FunzioniDate.DataItaliana(String.valueOf(valore));
            }
        };
    }

    private static ColonnaPastiglie Stati(IntFunction<StatoAnno> stato) {
        return new ColonnaPastiglie() {
            @Override
            StatoAnno Stato(JTable t, int r) {
                return stato.apply(r);
            }

            @Override
            String Suggerimento(JTable t, int r) {
                return stato.apply(r).inPiu();
            }
        };
    }

    /** @param sorter {@code null} per una tabella che non si riordina: l'ordine delle sue righe è la spiegazione */
    private void Prepara(JTable t, String nome, TableRowSorter<DefaultTableModel> sorter, JScrollPane scorri, int colonnaId, String... aiuti) {
        t.setName(nome);
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        Set<Integer> tutte = new LinkedHashSet<>();
        for (int i = 0; i < t.getModel().getColumnCount(); i++) tutte.add(i);
        t.putClientProperty("ColonneSenzaSomma", tutte);
        if (sorter != null) {
            t.setRowSorter(sorter);
            Tabelle.Tabelle_InizializzaHeader(t);
        } else {
            Tabelle.Tabelle_ApplicaHeaderBoldCentrato(t);
        }
        Tabelle.ColoraTabellaSemplice(t);
        PreparaElenco(t, ALTEZZA_INTESTAZIONE);
        for (int i : tutte) ColonnaDi(t, i).setCellRenderer(new Cella(Colonne.TESTO));
        SegueLarghezza(t, scorri, ALTEZZA_INTESTAZIONE);
        Tabelle.TooltipHeaderColonne(t, aiuti);
        Nascondi(t, colonnaId);
        if (t == garanzie) return;
        t.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseReleased(MouseEvent evt) {
                Principale.ApriMenuMovimenti(t, evt, colonnaId, Funzioni.ProfiloMenuMovimenti.COMPLETO, GUI_Prestiti_Pannello.this::Ricarica);
            }
        });
    }

    private void PreparaTabelle() {
        String gruppo = "L'exchange, o il gruppo wallet e la rete di un indirizzo";
        Prepara(elenco, "Prestiti_Elenco", ordine, scorriElenco, ID, "Il giorno in cui sono arrivati i fondi. Con un doppio clic si apre il movimento", gruppo, "La quantità ricevuta in prestito", "Il valore dei fondi quando sono arrivati",
                "Il capitale non ancora restituito né liquidato", "Quanto valeva all'arrivo il capitale ancora aperto: è il corrispettivo di chi lo chiude", "Il capitale ancora aperto al prezzo di adesso. Non entra in nessun calcolo",
                "Il giorno dell'ultima chiusura", "Quante restituzioni, liquidazioni o rinnovi lo hanno chiuso", "Quanta parte è chiusa", null);
        ColonnaDi(elenco, DATA).setCellRenderer(Giorni());
        for (int c : new int[] {FONDI, APERTO}) ColonnaDi(elenco, c).setCellRenderer(Quantita(r -> righe.get(r).riga.Moneta()));
        for (int c : new int[] {VALORE, VALORE_APERTO}) ColonnaDi(elenco, c).setCellRenderer(new Cella(Colonne.EURO));
        ColonnaDi(elenco, OGGI).setCellRenderer(new Cella(Colonne.EURO) {
            @Override
            String Testo(JTable t, Object valore, int r) {
                return valore != null ? super.Testo(t, valore, r) : !righe.get(r).riga.Aperto() ? "" : prezzi == null ? " " : "n.d.";
            }

            @Override
            String Suggerimento(JTable t, Object valore, int r, String testo) {
                return prezzi == null || valore == null ? null : prezzi.ora() == null ? testo : "Prezzi di adesso, alle " + prezzi.ora();
            }
        });
        ColonnaDi(elenco, CHIUSO_IL).setCellRenderer(Giorni());
        ColonnaDi(elenco, QUANTE).setCellRenderer(new Cella(Colonne.QUANTITA));
        ColonnaDi(elenco, STATO).setCellRenderer(Stati(r -> Principale_PrestitiVista.Stato(righe.get(r))));

        Prepara(chiusure, "Prestiti_Chiusure", ordineChiusure, scorriChiusure, C_ID, "Il giorno del movimento. Con un doppio clic si apre", gruppo, "Restituzione, liquidazione o rinnovo", "Quello che esce con il movimento",
                "Il capitale dei prestiti chiuso, nella moneta del prestito", "Quello che usa il calcolo delle plusvalenze: il valore al prestito più la parte al mercato", "Il costo dei lotti che il LiFo ha scaricato, non per forza quelli del prestito chiuso",
                "Corrispettivo meno costo di carico", "Se trova il suo prestito, e se lo chiude", null);
        ColonnaDi(chiusure, C_DATA).setCellRenderer(Giorni());
        ColonnaDi(chiusure, C_ESCE).setCellRenderer(Quantita(r -> righeChiusure.get(r).riga.MonetaEsce()));
        ColonnaDi(chiusure, C_CAPITALE).setCellRenderer(Quantita(r -> righeChiusure.get(r).riga.Moneta()));
        ColonnaDi(chiusure, C_CORRISPETTIVO).setCellRenderer(new Cella(Colonne.EURO) {
            @Override
            String Testo(JTable t, Object valore, int r) {
                return valore == null ? "nessuno" : super.Testo(t, valore, r);
            }
        });
        ColonnaDi(chiusure, C_COSTO).setCellRenderer(new Cella(Colonne.EURO));
        ColonnaDi(chiusure, C_PLUS).setCellRenderer(new Cella(Colonne.RISULTATO));
        ColonnaDi(chiusure, C_STATO).setCellRenderer(Stati(r -> Principale_PrestitiVista.Stato(righeChiusure.get(r))));

        Prepara(garanzie, "Prestiti_Garanzie", ordineGaranzie, scorriGaranzie, G_CHIAVE, gruppo, "Tutto quello che è stato messo a garanzia", "Quello che è tornato nel wallet", "Quello che hanno preso le liquidazioni", "Quello che resta a garanzia",
                "Se sullo stesso wallet ci sono prestiti aperti", null);
        for (int c : new int[] {G_MESSO, G_TORNATO, G_LIQUIDATO, G_RESTA}) {
            ColonnaDi(garanzie, c).setCellRenderer(new Cella(Colonne.QUANTITA) {
                @Override
                String Testo(JTable t, Object valore, int r) {
                    return ((BigDecimal) valore).signum() == 0 ? "-" : QtaBreve((BigDecimal) valore, NomiNFT.Breve(righeGaranzie.get(r).moneta));
                }

                @Override
                String Suggerimento(JTable t, Object valore, int r, String testo) {
                    return Qta((BigDecimal) valore, NomiNFT.Intero(righeGaranzie.get(r).moneta));
                }
            });
        }
        ColonnaDi(garanzie, G_STATO).setCellRenderer(Stati(r -> Principale_PrestitiVista.Stato(righeGaranzie.get(r))));

        Prepara(storia, "Prestiti_Storia", null, scorriStoria, S_ID, "Il giorno del movimento", "I fondi che arrivano, poi ogni restituzione, liquidazione o rinnovo", "Quello che esce con il movimento", "La parte di questo prestito che chiude",
                "Quanto valeva quella parte quando sono arrivati i fondi", "Il capitale ancora aperto dopo il movimento", null);
        ColonnaDi(storia, S_DATA).setCellRenderer(Giorni());
        ColonnaDi(storia, S_ESCE).setCellRenderer(Quantita(r -> righeStoria.get(r).chiusura() == null ? "" : righeStoria.get(r).chiusura().riga.MonetaEsce()));
        for (int c : new int[] {S_CAPITALE, S_RESTA}) ColonnaDi(storia, c).setCellRenderer(Quantita(r -> PrestitoScelto() == null ? "" : PrestitoScelto().riga.Moneta()));
        ColonnaDi(storia, S_VALORE).setCellRenderer(new Cella(Colonne.EURO));
        storia.getSelectionModel().addListSelectionListener(e -> {
            Passo p = PassoScelto();
            calcolo.setEnabled(p != null && p.chiusura() != null);
        });

        Prepara(parti, "Prestiti_Parti", null, scorriParti, P_ID, "Interessi, capitale di ogni prestito e quello che va oltre", "Nella moneta del prestito", "Il capitale vale quanto valevano i fondi, il resto vale il mercato", null);
        ColonnaDi(parti, P_QTA).setCellRenderer(Quantita(r -> righeParti.get(r).moneta()));
        ColonnaDi(parti, P_EURO).setCellRenderer(new Cella(Colonne.EURO));
        Prepara(lotti, "Prestiti_Lotti", null, scorriLotti, P_ID, "Il movimento con cui è entrato il lotto, dal più recente", "Quanto ne è uscito", "Il costo di carico di quella parte", null);
        ColonnaDi(lotti, P_QTA).setCellRenderer(Quantita(r -> righeLotti.get(r).moneta()));
        ColonnaDi(lotti, P_EURO).setCellRenderer(new Cella(Colonne.EURO));

        Prepara(passi, "Prestiti_Passi", null, scorriPassi, M_ID, "Il giorno del movimento", "Messa a garanzia, sblocco o liquidazione", "Quello che entra o esce dalla garanzia", "Quello che resta a garanzia dopo il movimento", null);
        ColonnaDi(passi, M_DATA).setCellRenderer(Giorni());
        for (int c : new int[] {M_QTA, M_RESTA}) ColonnaDi(passi, c).setCellRenderer(Quantita(r -> GaranziaScelta() == null ? "" : GaranziaScelta().moneta));

        elenco.getSelectionModel().addListSelectionListener(e -> {
            Prestito p = PrestitoScelto();
            if (e.getValueIsAdjusting() || riempimento || p == null || p.riga.Id().equals(prestitoScelto)) return;
            prestitoScelto = p.riga.Id();
            MostraScelto();
        });
        chiusure.getSelectionModel().addListSelectionListener(e -> {
            Chiusura c = ChiusuraScelta();
            if (e.getValueIsAdjusting() || riempimento || c == null || c.riga.Id().equals(chiusuraScelta)) return;
            chiusuraScelta = c.riga.Id();
            MostraScelto();
        });
        garanzie.getSelectionModel().addListSelectionListener(e -> {
            Garanzia g = GaranziaScelta();
            if (e.getValueIsAdjusting() || riempimento || g == null || g.Chiave().equals(garanziaScelta)) return;
            garanziaScelta = g.Chiave();
            MostraScelto();
        });
        Larghezze();
    }

    /** Su una finestra stretta spariscono prima le colonne che si leggono anche a destra. */
    private void Larghezze() {
        int w = getWidth();
        boolean minima = w > 0 && w < 900, media = w > 0 && w < 1040, stretta = w > 0 && w < 1200, aperti = !carta.equals(CHIUSI);
        Colonna(elenco, DATA, "Ricevuto il", minima ? 82 : 86, 95, null);
        Colonna(elenco, NOME, "Exchange o wallet", minima ? 80 : 108, 165, null);
        Colonna(elenco, FONDI, "Fondi ricevuti", minima ? 94 : 106, 130, null);
        Colonna(elenco, VALORE, "Valevano", 92, 108, null);
        Colonna(elenco, APERTO, "Capitale aperto", minima ? 92 : 108, 130, null);
        Colonna(elenco, VALORE_APERTO, "Al prestito valeva", 120, 128, null);
        Colonna(elenco, OGGI, "Vale oggi", 90, 108, null);
        Colonna(elenco, CHIUSO_IL, "Chiuso il", 84, 100, null);
        Colonna(elenco, QUANTE, "Chiusure", 74, 84, null);
        Colonna(elenco, STATO, "Stato", minima ? 122 : aperti ? 146 : 98, aperti ? 165 : 130, null);
        if (aperti) Nascondi(elenco, CHIUSO_IL, QUANTE);
        else Nascondi(elenco, APERTO, VALORE_APERTO, OGGI);
        if (stretta) Nascondi(elenco, VALORE_APERTO);
        if (stretta && aperti || media) Nascondi(elenco, VALORE);
        if (media) Nascondi(elenco, aperti ? FONDI : QUANTE);
        if (minima) Nascondi(elenco, aperti ? OGGI : NOME);
        AdattaScorrimento(elenco, scorriElenco, ALTEZZA_INTESTAZIONE);

        Colonna(chiusure, C_DATA, "Data", minima ? 82 : 86, 95, null);
        Colonna(chiusure, C_NOME, "Exchange o wallet", 107, 145, null);
        Colonna(chiusure, C_TIPO, "Tipo", 92, 108, null);
        Colonna(chiusure, C_ESCE, "Esce", minima ? 82 : 91, 125, null);
        Colonna(chiusure, C_CAPITALE, "Capitale chiuso", 108, 122, null);
        Colonna(chiusure, C_CORRISPETTIVO, "Corrispettivo", 98, 116, null);
        Colonna(chiusure, C_COSTO, "Costo di carico", 106, 118, null);
        Colonna(chiusure, C_PLUS, "Plusvalenza", minima ? 82 : 90, 108, null);
        Colonna(chiusure, C_STATO, "Stato", minima ? 120 : 138, 160, null);
        if (w > 0 && w < 1350) Nascondi(chiusure, C_TIPO);
        if (stretta) Nascondi(chiusure, C_CAPITALE);
        if (w > 0 && w < 1155) Nascondi(chiusure, C_COSTO);
        if (media) Nascondi(chiusure, C_CORRISPETTIVO);
        if (minima) Nascondi(chiusure, C_NOME);
        AdattaScorrimento(chiusure, scorriChiusure, ALTEZZA_INTESTAZIONE);

        Colonna(garanzie, G_NOME, "Exchange o wallet", minima ? 82 : 110, 170, null);
        Colonna(garanzie, G_MESSO, "Messo a garanzia", 118, 140, null);
        Colonna(garanzie, G_TORNATO, "Tornato", 90, 125, null);
        Colonna(garanzie, G_LIQUIDATO, "Liquidato", 90, 125, null);
        Colonna(garanzie, G_RESTA, "Ancora bloccato", 112, 135, null);
        Colonna(garanzie, G_STATO, "Stato", minima ? 160 : 176, 185, null);
        if (media) Nascondi(garanzie, G_TORNATO, G_LIQUIDATO);
        if (minima) Nascondi(garanzie, G_MESSO);
        AdattaScorrimento(garanzie, scorriGaranzie, ALTEZZA_INTESTAZIONE);

        Colonna(storia, S_DATA, "Data", minima ? 82 : 86, 95, null);
        Colonna(storia, S_COSA, "Che cosa succede", minima ? 100 : media ? 118 : 138, 190, null);
        Colonna(storia, S_ESCE, "Esce", 90, 125, null);
        Colonna(storia, S_CAPITALE, "Capitale chiuso", minima ? 92 : 108, 128, null);
        Colonna(storia, S_VALORE, "Al prestito valeva", 120, 130, null);
        Colonna(storia, S_RESTA, "Resta aperto", minima ? 92 : 98, 128, null);
        if (media) Nascondi(storia, S_ESCE);
        if (minima) Nascondi(storia, S_VALORE);
        AdattaScorrimento(storia, scorriStoria, ALTEZZA_INTESTAZIONE);

        for (JTable t : new JTable[] {parti, lotti}) {
            Colonna(t, P_COSA, t == parti ? "Che cosa paga" : "Da dove arriva", minima ? 90 : 150, 240, null);
            Colonna(t, P_QTA, "Quantità", 84, 110, null);
            Colonna(t, P_EURO, t == parti ? "Euro" : "Costo", 80, 105, null);
            if (media) Nascondi(t, P_QTA);
        }
        AdattaScorrimento(parti, scorriParti, ALTEZZA_INTESTAZIONE);
        AdattaScorrimento(lotti, scorriLotti, ALTEZZA_INTESTAZIONE);

        Colonna(passi, M_DATA, "Data", 86, 110, null);
        Colonna(passi, M_COSA, "Che cosa succede", 110, 250, null);
        Colonna(passi, M_QTA, "Quantità", 88, 150, null);
        Colonna(passi, M_RESTA, "Resta bloccato", minima ? 92 : 108, 150, null);
        AdattaScorrimento(passi, scorriPassi, ALTEZZA_INTESTAZIONE);
    }

    // ------------------------------------------------------------------------------------------------ riempimento

    /** Ricava di nuovo prestiti e chiusure dalle righe di adesso, tenendo quello che era scelto. */
    void Ricarica() {
        vista = Calcola();
        if (!cartaScelta) carta = CARTE.stream().filter(c -> !c.equals(CORREGGERE) && Quanti(c) > 0).findFirst().orElse(APERTI);
        Aggiorna();
        LeggiPrezzi();
    }

    /** Mostra le chiusure da correggere (la voce degli Errori porta qui). */
    void MostraProblemi() {
        cartaScelta = true;
        carta = CORREGGERE;
        dove = "";
        Ricarica();
    }

    /** Mostra il conto di una restituzione o liquidazione. */
    void MostraChiusura(String id) {
        chiusuraScelta = id;
        cartaScelta = true;
        carta = CHIUSURE;
        anno = "";
        dove = "";
        Aggiorna();
    }

    private int Quanti(String c) {
        return switch (c) {
            case APERTI -> vista.Prestiti(true).size();
            case CHIUSI -> vista.Prestiti(false).size();
            case CHIUSURE -> vista.chiusure().size();
            case CORREGGERE -> vista.Problemi().size();
            default -> vista.garanzie().size();
        };
    }

    /** La pagina di sinistra della carta scelta. */
    private String PaginaDi() {
        return switch (carta) {
            case APERTI, CHIUSI -> APERTI;
            case GARANZIE -> GARANZIE;
            default -> CHIUSURE;
        };
    }

    private void Aggiorna() {
        boolean pieno = !vista.Vuota();
        carte.setVisible(pieno);
        barra.setVisible(pieno);
        carte.Riempi(CARTE, this::Carta, c -> {
            carta = c;
            cartaScelta = true;
            Aggiorna();
        });
        carte.Accendi(carta);
        Dove();
        List<Chiusura> diQui = Filtra(carta.equals(CORREGGERE) ? vista.Problemi() : vista.chiusure(), c -> Qui(c.riga.Piattaforma()));
        Anni(diQui);
        righe = PaginaDi().equals(APERTI) ? Filtra(vista.Prestiti(carta.equals(APERTI)), p -> Qui(p.riga.Piattaforma())) : List.of();
        righeChiusure = !PaginaDi().equals(CHIUSURE) ? List.of() : carta.equals(CORREGGERE) ? diQui : Filtra(diQui, c -> DellAnno(c.Anno()));
        righeGaranzie = carta.equals(GARANZIE) ? Filtra(vista.garanzie(), g -> Qui(g.wallet)) : List.of();
        Spiega();
        boolean niente = righe.isEmpty() && righeChiusure.isEmpty() && righeGaranzie.isEmpty();
        if (niente && pieno) Vuoto();
        carteCentro.show(centro, !pieno ? GUIDA : niente ? VUOTO : DATI);
        carteSinistra.show(sinistra, PaginaDi());
        Riempi();
        Icone.AdattaIconeAlTema(this);
        revalidate();
        repaint();
    }

    private static <T> List<T> Filtra(List<T> l, Predicate<T> quali) {
        return l.stream().filter(quali).toList();
    }

    private boolean Qui(String wallet) {
        return dove.isEmpty() || dove.equalsIgnoreCase(wallet);
    }

    private boolean DellAnno(String a) {
        return anno.isEmpty() || (anno.startsWith(PRIMA_DEL) ? a.compareTo(anno.substring(1)) < 0 : anno.equals(a));
    }

    private static String Elenco(List<String> voci) {
        return voci.size() <= 3 ? String.join(", ", voci) : String.join(", ", voci.subList(0, 3)) + " e altri " + (voci.size() - 3);
    }

    private CartaAnno Carta(String nome) {
        String sotto;
        int quanti = Quanti(nome);
        switch (nome) {
            case APERTI -> {
                Map<String, BigDecimal> capitale = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
                for (Prestito p : vista.Prestiti(true)) capitale.merge(p.riga.Moneta(), p.riga.Residuo(), BigDecimal::add);
                sotto = capitale.isEmpty() ? "niente da restituire" : Elenco(capitale.entrySet().stream().map(e -> QtaBreve(e.getValue(), e.getKey())).toList());
            }
            case CHIUSI -> {
                String ultimo = vista.Prestiti(false).stream().filter(p -> p.Ultima() != null).map(p -> p.Ultima().riga.Data()).max(String::compareTo).orElse("");
                sotto = ultimo.isEmpty() ? "nessuno" : "l'ultimo il " + Giorno(ultimo);
            }
            case CHIUSURE -> sotto = "plusvalenza " + Euro(Plusvalenza(vista.chiusure()));
            case CORREGGERE -> {
                long avvisi = vista.Problemi().stream().filter(c -> !c.DaCorreggere()).count();
                sotto = quanti == 0 ? "trovano tutte il loro prestito" : avvisi == quanti ? "solo da controllare" : avvisi > 0 ? "di cui " + avvisi + " da controllare" : "restituzioni e liquidazioni";
            }
            default -> {
                List<String> l = vista.garanzie().stream().filter(g -> g.Resta().signum() != 0).map(g -> QtaBreve(g.Resta(), g.moneta)).toList();
                quanti = l.size();
                sotto = l.isEmpty() ? "niente a garanzia" : Elenco(l);
            }
        }
        JLabel piccola = Testuale(MascheraUI.EtichettaPiccola(sotto));
        //una carta con un testo lungo allargherebbe tutte le altre: si accorcia, e per intero sta nel suggerimento della carta
        piccola.setPreferredSize(new Dimension(Math.min(stretto ? 100 : 120, piccola.getPreferredSize().width), piccola.getPreferredSize().height));
        CartaAnno c = new CartaAnno(!stretto ? nome : nome.equals(CHIUSURE) ? "Restituzioni" : nome.equals(GARANZIE) ? "Collaterale" : nome, String.valueOf(quanti), piccola);
        c.setToolTipText(SchedaUI.Suggerimento(nome + ": " + quanti + ", " + sotto));
        return c;
    }

    /** Il menu degli exchange e wallet, quelli che hanno qualcosa in almeno un riquadro. */
    private void Dove() {
        Map<String, String> nomi = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (Prestito p : vista.prestiti()) nomi.put(p.nome, p.riga.Piattaforma());
        for (Chiusura c : vista.chiusure()) nomi.put(c.nome, c.riga.Piattaforma());
        for (Garanzia g : vista.garanzie()) nomi.put(g.nome, g.wallet);
        riempimento = true;
        try {
            doveCombo.removeAllItems();
            doveCombo.addItem(new Voce("", "Tutti gli exchange e wallet"));
            boolean trovato = dove.isEmpty();
            for (Map.Entry<String, String> e : nomi.entrySet()) {
                Voce v = new Voce(e.getValue(), e.getKey());
                doveCombo.addItem(v);
                if (!dove.isEmpty() && dove.equalsIgnoreCase(v.chiave())) {
                    doveCombo.setSelectedItem(v);
                    trovato = true;
                }
            }
            if (!trovato) dove = "";
        } finally {
            riempimento = false;
        }
    }

    /** I pulsanti degli anni, solo per le restituzioni: gli ultimi quattro, poi uno per tutti quelli prima. */
    private void Anni(List<Chiusura> diQui) {
        anni.removeAll();
        if (!carta.equals(CHIUSURE)) return;
        List<String> tutti = vista.Anni(), valori = new ArrayList<>(List.of("")), nomi = new ArrayList<>(List.of("Tutti gli anni"));
        for (String a : tutti.subList(0, Math.min(ANNI_A_VISTA, tutti.size()))) {
            valori.add(a);
            nomi.add(a);
        }
        if (tutti.size() > ANNI_A_VISTA) {
            valori.add(PRIMA_DEL + tutti.get(ANNI_A_VISTA - 1));
            nomi.add("Prima del " + tutti.get(ANNI_A_VISTA - 1));
        }
        if (!valori.contains(anno)) anno = "";
        JToggleButton[] b = new JToggleButton[valori.size()];
        String prima = anno;
        for (int i = 0; i < b.length; i++) {
            anno = valori.get(i);
            long n = diQui.stream().filter(c -> DellAnno(c.Anno())).count();
            b[i] = new JToggleButton(stretto ? i == 0 ? "Tutti" : nomi.get(i) : nomi.get(i) + " (" + n + ")", valori.get(i).equals(prima));
            b[i].setToolTipText(n == 1 ? "Un movimento" : n + " movimenti");
        }
        anno = prima;
        anni.add(Selettore(b, i -> {
            anno = valori.get(i);
            Aggiorna();
        }), BorderLayout.CENTER);
        anni.add(javax.swing.Box.createHorizontalStrut(10), BorderLayout.EAST);
    }

    private void Spiega() {
        String t = switch (carta) {
            case APERTI -> "Dal più recente. La parte aperta vale quanto valevano i fondi quando sono arrivati.";
            case CHIUSI -> "Dal più recente. Tutto il capitale è stato restituito, liquidato o rinnovato.";
            case CORREGGERE -> "Restituzioni e liquidazioni che non trovano il loro prestito, o con una scelta da rivedere.";
            case GARANZIE -> "Le cripto date a garanzia. Quelle di AAVE restano nel wallet come aToken e non sono qui.";
            default -> PerAnno();
        };
        spiega.setText(t);
        spiega.setToolTipText(SchedaUI.Suggerimento(t));
    }

    private String PerAnno() {
        if (!anno.isEmpty()) return "Plusvalenza " + (anno.startsWith(PRIMA_DEL) ? "prima del " + anno.substring(1) : anno) + ": " + Euro(Plusvalenza(righeChiusure));
        List<String> l = new ArrayList<>();
        for (String a : vista.Anni()) {
            List<Chiusura> sue = Filtra(righeChiusure, c -> c.Anno().equals(a));
            if (!sue.isEmpty()) l.add(a + ": " + Euro(Plusvalenza(sue)));
        }
        return l.isEmpty() ? " " : "Plusvalenza " + String.join(", ", l);
    }

    private void Vuoto() {
        String[] t = switch (carta) {
            case APERTI -> new String[] {"Nessun prestito aperto", "Tutto il capitale ricevuto è stato restituito o liquidato."};
            case CHIUSI -> new String[] {"Nessun prestito chiuso", "Un prestito passa qui quando non resta più capitale da restituire."};
            case CORREGGERE -> new String[] {"Niente da correggere", "Ogni restituzione e ogni liquidazione trova il suo prestito."};
            case GARANZIE -> new String[] {"Nessuna garanzia", "Compare qui la cripto il cui prelievo è classificato come Collaterale.\nQuella data a garanzia su AAVE resta nel wallet come aToken."};
            default -> new String[] {"Nessuna restituzione o liquidazione", "Compaiono qui i prelievi classificati come Restituzione o Liquidazione, e i rimborsi di AAVE."};
        };
        titoloVuoto.setText(dove.isEmpty() ? t[0] : t[0] + " su questo wallet");
        testoVuoto.setText(dove.isEmpty() ? t[1] : "Con Tutti gli exchange e wallet si vedono gli altri.");
    }

    private void Riempi() {
        riempimento = true;
        try {
            GUI_CoperturaRapporti.Riempi(ordine, modello, () -> {
                for (Prestito p : righe) {
                    Chiusura u = p.Ultima();
                    modello.addRow(new Object[] {p.riga.Data(), p.nome, p.riga.Qta(), p.riga.Valore(), p.riga.Residuo(), p.ValoreAperto(), ValeOggi(p, prezzi, Principale.MappaCryptoWallet), u == null ? "" : u.riga.Data(), p.Chiusure().size(),
                        Principale_PrestitiVista.Stato(p).testo(), p.riga.Id()});
                }
            });
            GUI_CoperturaRapporti.Riempi(ordineChiusure, modelloChiusure, () -> {
                for (Chiusura c : righeChiusure) {
                    modelloChiusure.addRow(new Object[] {c.riga.Data(), c.nome, c.riga.Tipo(), c.riga.QtaEsce(), c.riga.Capitale().signum() == 0 ? null : c.riga.Capitale(), c.riga.Corrispettivo(), c.riga.CostoFiscale(), c.riga.Plusvalenza(),
                        Principale_PrestitiVista.Stato(c).testo(), c.riga.Id()});
                }
            });
            GUI_CoperturaRapporti.Riempi(ordineGaranzie, modelloGaranzie, () -> {
                for (Garanzia g : righeGaranzie) modelloGaranzie.addRow(new Object[] {g.nome, g.messo, g.tornato, g.liquidato, g.Resta(), Principale_PrestitiVista.Stato(g).testo(), g.Chiave()});
            });
            //Il popup dei filtri vuole una finestra: si crea quando la scheda è già in una
            if (popup == null && Finestra() != null) popup = new Tabelle_PopupSelezioneMultipla(Finestra());
            for (JTable t : new JTable[] {elenco, chiusure, garanzie}) GUI_CoperturaRapporti.Filtra(t, null, popup);
            prestitoScelto = Riseleziona(elenco, ID, prestitoScelto);
            chiusuraScelta = Riseleziona(chiusure, C_ID, chiusuraScelta);
            garanziaScelta = Riseleziona(garanzie, G_CHIAVE, garanziaScelta);
        } finally {
            riempimento = false;
        }
        Larghezze();
        AltezzaElenco();
        MostraScelto();
    }

    /** La riga di prima se si vede ancora, altrimenti la prima. Un elenco vuoto non fa dimenticare quella scelta. */
    private static String Riseleziona(JTable t, int colonna, String scelta) {
        if (t.getRowCount() == 0) return scelta;
        int riga = 0;
        for (int i = 0; i < t.getRowCount(); i++) if (t.getModel().getValueAt(t.convertRowIndexToModel(i), colonna).equals(scelta)) riga = i;
        t.setRowSelectionInterval(riga, riga);
        t.scrollRectToVisible(t.getCellRect(riga, 0, true));
        return String.valueOf(t.getModel().getValueAt(t.convertRowIndexToModel(riga), colonna));
    }

    /** L'elenco è alto quanto le sue righe, ma lascia sempre posto alla spiegazione: lo spazio non dipende dalla riga scelta, o l'elenco salterebbe a ogni clic. */
    private void AltezzaElenco() {
        JScrollPane s = PaginaDi().equals(APERTI) ? scorriElenco : PaginaDi().equals(GARANZIE) ? scorriGaranzie : scorriChiusure;
        JTable t = (JTable) s.getViewport().getView();
        int alta = t.getRowHeight();
        int spazio = sinistra.getHeight() - 12 - 38 - ALTEZZA_INTESTAZIONE - RIGHE_SOTTO * alta;
        int ciStanno = sinistra.getHeight() <= 0 ? 8 : Math.max(4, (spazio - ALTEZZA_INTESTAZIONE - 3) / alta);
        int alte = ALTEZZA_INTESTAZIONE + Math.max(1, Math.min(ciStanno, t.getModel().getRowCount())) * alta + 3;
        if (s.isPreferredSizeSet() && s.getPreferredSize().height == alte) return;
        s.setPreferredSize(new Dimension(100, alte));
        s.setMinimumSize(new Dimension(100, ALTEZZA_INTESTAZIONE + 2 * alta));
        SwingUtilities.invokeLater(this::revalidate);
    }

    private static <T> T Scelta(JTable t, List<T> l) {
        int r = t.getSelectedRow();
        return r < 0 || t.convertRowIndexToModel(r) >= l.size() ? null : l.get(t.convertRowIndexToModel(r));
    }

    private Prestito PrestitoScelto() {
        return Scelta(elenco, righe);
    }

    private Chiusura ChiusuraScelta() {
        return Scelta(chiusure, righeChiusure);
    }

    private Garanzia GaranziaScelta() {
        return Scelta(garanzie, righeGaranzie);
    }

    private Passo PassoScelto() {
        return Scelta(storia, righeStoria);
    }

    /** Legge i prezzi di adesso delle monete ancora da restituire, fuori dall'EDT: quelli di prima restano a video finché non arrivano. */
    private void LeggiPrezzi() {
        Map<String, Moneta> monete = MoneteAperte(vista, Principale.MappaCryptoWallet);
        if (lettura != null) lettura.cancel(false);
        if (monete.isEmpty()) return;
        lettura = new SwingWorker<>() {
            @Override
            protected PrezziOggi doInBackground() {
                return FontePrezzi.apply(monete);
            }

            @Override
            protected void done() {
                if (isCancelled() || lettura != this) return;
                try {
                    prezzi = get();
                } catch (InterruptedException | ExecutionException ex) {
                    LoggerGC.ScriviErrore(ex);
                    prezzi = new PrezziOggi(Map.of(), null);
                }
                for (int i = 0; i < righe.size() && i < modello.getRowCount(); i++) modello.setValueAt(ValeOggi(righe.get(i), prezzi, Principale.MappaCryptoWallet), i, OGGI);
                if (carta.equals(APERTI)) InEuro(PrestitoScelto());
            }
        };
        lettura.execute();
    }

    // ------------------------------------------------------------------------------------------------ la riga scelta

    private static void Dato(JPanel dove, String nome, String valore, java.awt.Color colore) {
        JLabel v = Testuale(new JLabel(" "));
        v.setText(valore.isEmpty() ? "-" : valore);
        if (colore != null) v.setForeground(colore);
        dove.add(MascheraUI.Campo(nome, v));
    }

    private static JPanel Dati() {
        JPanel dati = new JPanel(new GridLayout(0, 2, 14, 6));
        dati.setOpaque(false);
        return dati;
    }

    private static JLabel Piccola(String testo) {
        JLabel l = Testuale(MascheraUI.EtichettaPiccola(" "));
        l.setText(testo);
        l.setToolTipText(SchedaUI.Suggerimento(testo));
        return l;
    }

    private void MostraScelto() {
        for (Riquadri r : new Riquadri[] {manca, controlla, effetto, differenza, quando, chiuso, quali, garanzia}) r.Mostra(List.of());
        schedaEuro.setVisible(false);
        switch (PaginaDi()) {
            case APERTI -> Mostra(PrestitoScelto());
            case GARANZIE -> Mostra(GaranziaScelta());
            default -> Mostra(ChiusuraScelta());
        }
        revalidate();
        repaint();
        if (colonnaDestra != null) SwingUtilities.invokeLater(() -> colonnaDestra.getVerticalScrollBar().setValue(0));
    }

    private void Niente(String testo) {
        Metti(dentroScelto, 8, List.of(new JLabel(testo)));
    }

    private void Mostra(Prestito p) {
        righeStoria = p == null ? List.of() : p.storia;
        List<Object[]> l = new ArrayList<>();
        for (Passo x : righeStoria) {
            Chiusura c = x.chiusura();
            l.add(new Object[] {x.data(), x.cosa(), c == null ? null : c.riga.QtaEsce(), c == null ? null : x.capitale(), x.valore(), x.resta(), x.id()});
        }
        Metti(storia, l);
        calcolo.setEnabled(false);
        AdattaScorrimento(storia, scorriStoria, ALTEZZA_INTESTAZIONE);
        if (p == null) {
            Niente("Con i filtri scelti non resta nessun prestito.");
            return;
        }
        JProgressBar parte = new JProgressBar(0, 100);
        parte.setValue(p.Percento());
        parte.setPreferredSize(new Dimension(10, 8));
        parte.setToolTipText("Chiuso il " + p.Percento() + "% del capitale");
        JPanel dati = Dati();
        String moneta = p.riga.Moneta();
        Dato(dati, "Capitale aperto", p.riga.Aperto() ? Qta(p.riga.Residuo(), moneta) : "nessuno", null);
        Dato(dati, "Già chiuso", Qta(p.riga.Qta().subtract(p.riga.Residuo()), moneta), null);
        Dato(dati, p.riga.Origine() == Origine.RINNOVO ? "Valore ereditato" : "Valevano all'arrivo", Euro(p.riga.Valore()), null);
        Dato(dati, "Classificato", p.Automatico() ? "Dal programma" : "A mano", null);
        Primario(dettaglio, "Dettaglio del movimento", "Dettagli", "Apre il movimento con cui è nato il prestito");
        Secondario(vedi, "Vedi i movimenti", "Occhio", "Apre Transazioni con i movimenti dal giorno del prestito " + (p.riga.Aperto() ? "a oggi" : "a quello in cui si è chiuso") + ". Azzera tutti riporta com'era");
        Metti(dentroScelto, 8, List.of(Pillola(Principale_PrestitiVista.Stato(p)), Titolo(Qta(p.riga.Qta(), moneta)),
                Piccola(p.nome + (p.riga.Origine() == Origine.RINNOVO ? ", nato da un rinnovo il " : ", ricevuti il ") + Giorno(p.riga.Data())), parte, dati, dettaglio, vedi));
        if (p.riga.Aperto()) {
            InEuro(p);
            quando.Mostra(Quando(vista, p));
        } else {
            chiuso.Mostra(ComeSiEChiuso(vista, p));
        }
    }

    private void InEuro(Prestito p) {
        schedaEuro.setVisible(p != null && p.riga.Aperto());
        if (p == null || !p.riga.Aperto()) return;
        BigDecimal oggi = ValeOggi(p, prezzi, Principale.MappaCryptoWallet);
        JPanel due = Dati();
        due.add(Valore("Al prestito valeva", Euro(p.ValoreAperto()), null));
        due.add(Valore("Vale oggi", oggi != null ? Euro(oggi) : prezzi == null ? "in lettura" : "n.d.", null));
        List<JComponent> l = new ArrayList<>(List.of(due, GUI_Dashboard.TestoACapo("Chiudendolo tutto, il corrispettivo è " + Euro(p.ValoreAperto()) + " più gli interessi.\nIl prezzo del giorno conta solo per gli interessi.")));
        if (oggi == null && prezzi != null) l.add(Piccola("Non c'è un prezzo di adesso per " + p.riga.Moneta() + "."));
        else if (oggi != null && prezzi.ora() != null) l.add(Piccola("Prezzi di adesso, alle " + prezzi.ora() + "."));
        Metti(dentroEuro, 9, l);
    }

    private void Mostra(Chiusura c) {
        righeParti = c == null ? List.of() : Parti(vista, c);
        righeLotti = c == null ? List.of() : Lotti(c, Principale.MappaCryptoWallet);
        List<Object[]> l = new ArrayList<>();
        for (Parte x : righeParti) l.add(new Object[] {x.cosa(), x.quantita(), x.euro() == null ? null : x.euro().setScale(2, java.math.RoundingMode.HALF_UP), x.prestito() == null ? c.riga.Id() : x.prestito().riga.Id()});
        Metti(parti, l);
        l.clear();
        for (Lotto x : righeLotti) l.add(new Object[] {x.daDove(), x.quantita(), x.costo(), x.id().isEmpty() ? c.riga.Id() : x.id()});
        Metti(lotti, l);
        totaleParti.setText(c == null || c.riga.Corrispettivo() == null ? " " : Euro(c.riga.Corrispettivo()));
        totaleLotti.setText(c == null || c.riga.CostoCarico() == null ? " " : Euro(c.riga.CostoCarico()));
        AdattaScorrimento(parti, scorriParti, ALTEZZA_INTESTAZIONE);
        AdattaScorrimento(lotti, scorriLotti, ALTEZZA_INTESTAZIONE);
        if (c == null) {
            Niente("Con i filtri scelti non resta nessun movimento.");
            return;
        }
        BigDecimal plus = c.riga.Plusvalenza();
        JPanel dati = Dati();
        Dato(dati, "Corrispettivo", c.riga.Corrispettivo() == null ? "nessuno" : Euro(c.riga.Corrispettivo()), null);
        Dato(dati, "Valore di mercato", Euro(c.riga.Mercato()), null);
        Dato(dati, "Costo di carico", Euro(c.riga.CostoCarico()), null);
        if (c.riga.Dedotte().signum() != 0) Dato(dati, "Commissioni dedotte", Euro(c.riga.Dedotte()), null);
        Dato(dati, "Plusvalenza", Euro(plus), plus == null || plus.signum() == 0 ? null : plus.signum() > 0 ? Principale_GiacenzeaData_Maschera.Verde() : Principale_GiacenzeaData_Maschera.Rosso());
        String testo = c.riga.Esito().SenzaDebito ? "Indica il debito estinto" : "Correggi la chiusura";
        if (c.correggibile) Primario(correggi, testo, "Modifica", "Riapre la finestra con il debito estinto, gli interessi e i prestiti da chiudere");
        else Secondario(correggi, testo, "Modifica", "L'ha riconosciuta il programma: si cambia annullando la classificazione della transazione, con il tasto destro sulla riga");
        correggi.setEnabled(c.correggibile);
        Secondario(dettaglio, "Dettaglio", "Dettagli", "Apre il movimento");
        Secondario(vedi, "Movimenti", "Occhio", "Apre Transazioni con i movimenti di quel giorno su " + c.nome + ". Azzera tutti riporta com'era");
        JPanel due = new JPanel(new GridLayout(1, 2, 8, 0));
        due.setOpaque(false);
        due.add(dettaglio);
        due.add(vedi);
        Metti(dentroScelto, 8, List.of(Pillola(Principale_PrestitiVista.Stato(c)), Titolo(Qta(c.riga.QtaEsce(), c.riga.MonetaEsce())), Piccola(c.riga.Tipo() + (c.Rinnovo() ? " su " : " da ") + c.nome + ", " + Giorno(c.riga.Data())), dati, correggi, due));
        (c.DaCorreggere() ? manca : controlla).Mostra(CheCosaManca(c));
        effetto.Mostra(CheEffettoHa(c));
        differenza.Mostra(Differenza(vista, c, righeLotti));
        quali.Mostra(QualiPrestiti(c));
    }

    private void Mostra(Garanzia g) {
        List<Object[]> l = new ArrayList<>();
        if (g != null) for (PassoGaranzia x : g.passi) l.add(new Object[] {x.data(), x.cosa(), x.quantita(), x.resta(), x.id()});
        Metti(passi, l);
        AdattaScorrimento(passi, scorriPassi, ALTEZZA_INTESTAZIONE);
        if (g == null) {
            Niente("Con i filtri scelti non resta nessuna garanzia.");
            return;
        }
        Primario(vedi, "Vedi i movimenti", "Occhio", "Apre Transazioni con i soli movimenti di questa garanzia. Azzera tutti riporta com'era");
        Secondario(classifica, "Classifica un movimento", "Classifica", "Apre Depositi e prelievi, dove il deposito della garanzia che torna diventa uno sblocco");
        JPanel stato = Pillola(Principale_PrestitiVista.Stato(g));
        NomiNFT.Nft nft = NomiNFT.Di(g.moneta);
        SchedaUI.TestaMoneta testa = new SchedaUI.TestaMoneta(stato, Titolo(Qta(g.Resta(), g.moneta)));
        testa.Mostra(Qta(g.Resta(), "").trim(), nft, nft != null, null);
        Metti(dentroScelto, 8, List.of(stato, testa.pannello, Piccola("ancora a garanzia su " + g.nome), vedi, classifica));
        garanzia.Mostra(Fatti(g));
    }

    // ------------------------------------------------------------------------------------------------ azioni

    private String MovimentoScelto() {
        if (PaginaDi().equals(APERTI)) return PrestitoScelto() == null ? null : PrestitoScelto().riga.Id();
        return ChiusuraScelta() == null ? null : ChiusuraScelta().riga.Id();
    }

    private static LocalDate Del(String data) {
        return LocalDate.parse(data.substring(0, 10));
    }

    private void Vedi() {
        switch (PaginaDi()) {
            case APERTI -> {
                Prestito p = PrestitoScelto();
                if (p == null) return;
                //un prestito lo possono chiudere anche i movimenti di un altro wallet
                boolean suoi = p.Chiusure().stream().allMatch(c -> c.riga.Piattaforma().equalsIgnoreCase(p.riga.Piattaforma()));
                LocalDate fine = p.riga.Aperto() ? LocalDate.now() : Del(p.Ultima().riga.Data());
                azioni.ApriMovimenti(suoi ? p.riga.Piattaforma() : null, null, null, Del(p.riga.Data()), fine);
            }
            case GARANZIE -> {
                Garanzia g = GaranziaScelta();
                if (g != null) azioni.ApriMovimenti(g.wallet, GUI_ClassificazioneMovimento.WALLET_COLLATERALE, g.moneta, Del(g.passi.get(0).data()), Del(g.passi.get(g.passi.size() - 1).data()));
            }
            default -> {
                Chiusura c = ChiusuraScelta();
                if (c != null) azioni.ApriMovimenti(c.riga.Piattaforma(), null, null, Del(c.riga.Data()), Del(c.riga.Data()));
            }
        }
    }

    private void Correggi() {
        Chiusura c = ChiusuraScelta();
        if (c == null || !c.correggibile) return;
        if (!GUI_ClassificazioneMovimento.ChiediChiusure(List.of(c.riga.Id()), Finestra())) return;
        azioni.MovimentiCambiati();
        Ricarica();
    }

    private Window Finestra() {
        return SwingUtilities.getWindowAncestor(this);
    }

    // ------------------------------------------------------------------------------------------------ prova

    /** Per i test e le prove: le carte in alto, da sinistra. */
    List<JToggleButton> Carte() {
        return carte.Carte();
    }

    /** Per i test e le prove: l'elenco che si vede. */
    JTable Elenco() {
        return PaginaDi().equals(APERTI) ? elenco : PaginaDi().equals(GARANZIE) ? garanzie : chiusure;
    }

    /** Per i test e le prove: tutte le tabelle della scheda. */
    List<JTable> TutteLeTabelle() {
        return List.of(elenco, chiusure, garanzie, storia, parti, lotti, passi);
    }

    /** Per i test e le prove: la vista dell'ultima lettura. */
    Vista LaVista() {
        return vista;
    }

    /** Per i test e le prove: i prezzi di adesso, {@code null} finché non sono arrivati. */
    PrezziOggi IPrezzi() {
        return prezzi;
    }

    /** Per i test e le prove: il menu degli exchange e wallet. */
    JComboBox<?> MenuDove() {
        return doveCombo;
    }
}
