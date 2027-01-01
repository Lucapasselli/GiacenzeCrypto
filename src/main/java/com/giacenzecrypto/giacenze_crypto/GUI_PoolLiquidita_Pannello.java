package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale_PoolVista.*;
import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import com.giacenzecrypto.giacenze_crypto.Principale_PoolLiquidita.Operazione;
import com.giacenzecrypto.giacenze_crypto.Principale_PoolLiquidita.Posizione;
import com.giacenzecrypto.giacenze_crypto.Principale_PoolLiquidita.Prezzatore;
import com.giacenzecrypto.giacenze_crypto.Principale_PoolLiquidita.Tipo;
import com.giacenzecrypto.giacenze_crypto.Principale_PoolLiquidita.TokenVisto;
import com.giacenzecrypto.giacenze_crypto.Principale_RT_Vista.StatoAnno;
import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Fatto;
import com.giacenzecrypto.giacenze_crypto.SchedaUI.Cella;
import com.giacenzecrypto.giacenze_crypto.SchedaUI.Colonne;
import com.giacenzecrypto.giacenze_crypto.SezioniUI.Colore;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.HierarchyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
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
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

/**
 * La scheda <i>Pool di liquidità</i> di Analisi Crypto, scritta a mano (disposizione del 26/12/2026, prima versione del 12/12/2026): in alto posizioni aperte
 * e chiuse, le cose da controllare e i token riconosciuti, a sinistra l'elenco e sotto la storia della posizione scelta, a destra com'è andata. I calcoli sono
 * in {@link Principale_PoolLiquidita}, i testi in {@link Principale_PoolVista}. <b>Informativa</b>: scrive solo la scelta sui token di pool. Si rilegge ogni
 * volta che diventa visibile.
 *
 * <p>Regole da non rompere:</p>
 * <ul>
 * <li>La riga scelta si ritrova con la sua chiave, mai per numero.</li>
 * <li>Le righe di un modello e la lista da cui nascono hanno lo stesso ordine: i disegni delle celle leggono la posizione da lì.</li>
 * <li>I prezzi si leggono fuori dall'EDT, e un valore che manca è {@code n.d.}, mai zero.</li>
 * </ul>
 */
public final class GUI_PoolLiquidita_Pannello extends JPanel {

    private static final long serialVersionUID = 1L;

    /** Quello che la scheda chiede alla finestra principale. */
    interface Azioni {
        /**
         * Apre Transazioni su questi movimenti.
         *
         * @param wallet {@code null} per tutti
         * @param sottoWallet {@code null} per tutti
         * @param moneta {@code null} per tutte
         */
        void ApriMovimenti(String wallet, String sottoWallet, String moneta, LocalDate dal, LocalDate al);

        /** Apre il dettaglio di un movimento. */
        void Dettaglio(String id);

        /** Apre la classificazione del movimento. */
        void Classifica(String id);

        /** Apre la scelta del prezzo del movimento. */
        void ScriviPrezzo(String id);

        /** La finestra dei wallet, da cui arrivano le posizioni sulla blockchain. */
        void Portafogli();
    }

    /** I riquadri in alto, che fanno da filtro. */
    static final String APERTE = "Posizioni aperte", CHIUSE = "Posizioni chiuse", CONTROLLARE = "Da controllare", TOKEN = "Token riconosciuti";
    private static final List<String> CARTE = List.of(APERTE, CHIUSE, CONTROLLARE, TOKEN);

    private static final int POOL = 0, DOVE = 1, DAL = 2, AL = 3, VERSATO = 4, RIPRESO = 5, OGGI = 6, RISULTATO = 7, PERCENTO = 8, CONTRO = 9, PLUS = 10, CHIAVE = 11, ID = 12;
    private static final int S_DATA = 0, S_POOL = 1, S_COSA = 2, S_DATO = 3, S_RICEVUTO = 4, S_VALORE = 5, S_PLUS = 6, S_ID = 7;
    private static final int C_DATA = 0, C_CHE = 1, C_POOL = 2, C_EFFETTO = 3, C_CHIAVE = 4, C_ID = 5;
    private static final int M_DATA = 0, M_TIPO = 1, M_WALLET = 2, M_DATO = 3, M_RICEVUTO = 4, M_VALORE = 5, M_ID = 6;
    private static final int T_TOKEN = 0, T_NOME = 1, T_RETE = 2, T_POOL = 3, T_CHI = 4, T_POSIZIONI = 5, T_MOVIMENTI = 6, T_CHIAVE = 7;
    private static final int A_TOKEN = 0, A_NOME = 1, A_RETE = 2, A_MOVIMENTI = 3, A_CHIAVE = 4;
    private static final int ALTEZZA_CON_SOMME = 46, ALTEZZA_INTESTAZIONE = 30, RIGHE_SOTTO = 5, ANNI_A_VISTA = 5;
    private static final String VUOTO = "vuoto", DATI = "dati", GUIDA = "guida";
    /** Il filtro degli anni più vecchi di quelli con un pulsante: {@code <2022}. */
    private static final String PRIMA_DEL = "<";

    /** I prezzi della strada normale, sostituibili nei test. */
    static Prezzatore FontePrezzi = Principale_PoolLiquidita.PREZZI;
    /** I prezzi di adesso delle posizioni aperte, sostituibili nei test. */
    static Function<List<Moneta>, PrezziIstantanei.Istantanea> FonteAdesso = PrezziIstantanei::Ottieni;

    private final transient Azioni azioni;

    private final CarteAnni carte = new CarteAnni(this, 150);
    private final JPanel anni = Bordo(0, 0), barra = Bordo(10, 0);
    private final JComboBox<Voce> doveCombo = new JComboBox<>(), tipoCombo = new JComboBox<>();
    private final JTextField cerca = new JTextField(13);
    private final JButton segna = SezioniUI.Bottone("Segna un altro token", "Nuovo", null);
    private final JLabel spiega = Testuale(MascheraUI.EtichettaPiccola(" "));
    private final CardLayout carteCentro = new CardLayout(), carteSinistra = new CardLayout();
    private final JPanel centro = new JPanel(carteCentro), sinistra = new JPanel(carteSinistra);
    private final JLabel titoloVuoto = Grande(" ", 2f);
    private final JTextArea testoVuoto = GUI_Dashboard.TestoACapo("");

    private final DefaultTableModel modello = Modello(Set.of(VERSATO, RIPRESO, OGGI, RISULTATO, PERCENTO, CONTRO, PLUS), Set.of(), "Pool", "Dove", "Dal", "Al", "Versato", "Ripreso", "Vale oggi", "Risultato", "Sul versato",
            "Contro il tenere", "Plusvalenza", "Chiave", "ID");
    private final JTable elenco = new JTable(modello);
    //Un sorter solo per tutta la vita di ogni tabella: il filtro per colonna di Tabelle si aggancia al primo che trova
    private final TableRowSorter<DefaultTableModel> ordine = new TableRowSorter<>(modello);
    private final JScrollPane scorriElenco = new JScrollPane(elenco);

    private final DefaultTableModel modelloStoria = Modello(Set.of(S_VALORE, S_PLUS), Set.of(), "Data", "Pool", "Che cosa succede", "Hai dato", "Hai ricevuto", "Valore", "Plusvalenza", "ID");
    private final JTable storia = new JTable(modelloStoria);
    private final TableRowSorter<DefaultTableModel> ordineStoria = new TableRowSorter<>(modelloStoria);
    private final JScrollPane scorriStoria = new JScrollPane(storia);

    private final DefaultTableModel modelloControlli = Modello(Set.of(), Set.of(), "Data", "Che cosa", "Pool", "Effetto", "Chiave", "ID");
    private final JTable controlli = new JTable(modelloControlli);
    private final TableRowSorter<DefaultTableModel> ordineControlli = new TableRowSorter<>(modelloControlli);
    private final JScrollPane scorriControlli = new JScrollPane(controlli);
    private final DefaultTableModel modelloMovimento = Modello(Set.of(M_VALORE), Set.of(), "Data", "Movimento", "Exchange o wallet", "Hai dato", "Hai ricevuto", "Valore", "ID");
    private final JTable movimento = new JTable(modelloMovimento);
    private final JScrollPane scorriMovimento = new JScrollPane(movimento);

    private final DefaultTableModel modelloToken = Modello(Set.of(), Set.of(T_POSIZIONI, T_MOVIMENTI), "Token", "Nome", "Rete", "Per il programma", "Chi lo dice", "Posizioni", "Movimenti", "Chiave");
    private final JTable token = new JTable(modelloToken);
    private final TableRowSorter<DefaultTableModel> ordineToken = new TableRowSorter<>(modelloToken);
    private final JScrollPane scorriToken = new JScrollPane(token);
    private final DefaultTableModel modelloAltri = Modello(Set.of(), Set.of(A_MOVIMENTI), "Token", "Nome", "Rete", "Movimenti", "Chiave");
    private final JTable altri = new JTable(modelloAltri);
    private final TableRowSorter<DefaultTableModel> ordineAltri = new TableRowSorter<>(modelloAltri);
    private final JScrollPane scorriAltri = new JScrollPane(altri);
    private Tabelle_PopupSelezioneMultipla popup;

    private final JLabel titoloStoria = Grande(" ", 1f), sottoStoria = Testuale(MascheraUI.EtichettaPiccola(" "));
    private final JToggleButton diQuesta = new JToggleButton("Questa posizione", true), diTutte = new JToggleButton("Tutte in elenco");
    private final CardLayout carteToken = new CardLayout();
    private final JPanel sottoToken = new JPanel(carteToken);

    private final JPanel dentroScelto = Bordo(0, 0), dentroConto = Bordo(0, 0), dentroConfronto = Bordo(0, 0), dentroAltre = Bordo(0, 0), dentroFisco = Bordo(0, 0);
    private final JPanel schedaConto = MascheraUI.Scheda("Com'è andata", dentroConto, null), schedaConfronto = MascheraUI.Scheda("Se avessi tenuto ferme le monete", dentroConfronto, null),
            schedaAltre = MascheraUI.Scheda("Le altre volte in questa pool", dentroAltre, null), schedaFisco = MascheraUI.Scheda("Per il fisco", dentroFisco, null);
    private final transient Riquadri torna = new Riquadri("Che cosa non torna"), segnando = new Riquadri("Se lo segni di una pool"), togliendo = new Riquadri("Se dici che non è di una pool");
    private final JButton vedi = SezioniUI.Bottone("Vedi i movimenti", "Occhio", null), browser = SezioniUI.Bottone("Apri nel browser", "ApriLink", null), sistema = SezioniUI.Bottone("Classifica il movimento", "Classifica", null),
            allaPosizione = SezioniUI.Bottone("Vai alla posizione", "Tabella", null);
    private JScrollPane colonnaDestra;

    private transient Vista vista = new Vista(new Principale_PoolLiquidita.Quadro(List.of(), List.of(), List.of(), List.of()), List.of(), Map.of(), Set.of());
    /** Le righe dei modelli, nello stesso ordine. */
    private transient List<Posizione> righe = List.of();
    private transient List<Operazione> righeStoria = List.of();
    private transient List<Controllo> righeControlli = List.of();
    private transient List<TokenVisto> righeToken = List.of();
    private transient List<AltroToken> righeAltri = List.of();
    private transient Map<String, Prova> prove = new HashMap<>();
    private transient SwingWorker<Void, Posizione> valutazione;
    private String carta = APERTE, anno = "", dove = "", tipo = "";
    /** Finché l'utente non sceglie un riquadro si apre il primo che ha qualcosa. */
    private boolean cartaScelta;
    private String posizioneScelta, controlloScelto, tokenScelto;
    /** Sotto i token riconosciuti c'è l'elenco di tutti gli altri, fra cui sceglierne uno. */
    private boolean scegliAltro;
    private boolean riempimento, stretto;

    /** Una voce di un menu a tendina. */
    private record Voce(String chiave, String nome) {
        @Override
        public String toString() {
            return nome;
        }
    }

    GUI_PoolLiquidita_Pannello(Azioni azioni) {
        this.azioni = azioni;
        PreparaTabelle();
        setLayout(new BorderLayout(0, 10));
        setBorder(BorderFactory.createEmptyBorder(14, 18, 12, 18));
        for (String[] x : new String[][] {{"", "Tutti i tipi"}, {Tipo.NFT.name(), "Posizioni NFT"}, {Tipo.LP.name(), "Token LP e vault"}, {Tipo.INTERNA.name(), "Pool interne"}}) tipoCombo.addItem(new Voce(x[0], x[1]));
        JPanel alto = Bordo(0, 10);
        alto.add(Testata(), BorderLayout.NORTH);
        alto.add(carte, BorderLayout.CENTER);
        alto.add(Barra(), BorderLayout.SOUTH);
        add(alto, BorderLayout.NORTH);
        add(Centro(), BorderLayout.CENTER);
        ComponentAdapter misure = new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                if (e.getComponent() == GUI_PoolLiquidita_Pannello.this) {
                    boolean ora = getWidth() > 0 && getWidth() < 1090;
                    if (ora != stretto) {
                        stretto = ora;
                        SwingUtilities.invokeLater(GUI_PoolLiquidita_Pannello.this::Aggiorna);
                    }
                    Larghezze();
                }
                AltezzaElenco();
            }
        };
        addComponentListener(misure);
        sinistra.addComponentListener(misure);
        Collega();
        //i movimenti si caricano dopo il costruttore, e cambiano dalle altre schede
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) Ricarica();
        });
        //Il pannello nasce dopo initComponents: le icone nere vanno adattate al tema qui (Icone è idempotente)
        Icone.AdattaIconeAlTema(this);
    }

    private void Collega() {
        doveCombo.addActionListener(e -> {
            if (riempimento || !(doveCombo.getSelectedItem() instanceof Voce v)) return;
            dove = v.chiave();
            Aggiorna();
        });
        tipoCombo.addActionListener(e -> {
            if (riempimento || !(tipoCombo.getSelectedItem() instanceof Voce v)) return;
            tipo = v.chiave();
            Aggiorna();
        });
        cerca.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                Aggiorna();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                Aggiorna();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                Aggiorna();
            }
        });
        segna.addActionListener(e -> {
            scegliAltro = !scegliAltro;
            Aggiorna();
            if (scegliAltro) cerca.requestFocusInWindow();
        });
        vedi.addActionListener(e -> Vedi());
        browser.addActionListener(e -> {
            String url = Pagina();
            if (url != null) Funzioni.ApriWeb(url);
        });
        sistema.addActionListener(e -> Sistema());
        allaPosizione.addActionListener(e -> {
            Controllo c = ControlloScelto();
            if (c != null && c.problema().Posizione() != null) MostraPosizione(c.problema().Posizione());
        });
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
        titoli.add(Grande("Pool di liquidità", 6f), BorderLayout.NORTH);
        String testo = "Come sono andate le tue posizioni, ricavate dai movimenti. Non cambia nessun calcolo.";
        JLabel piccola = Testuale(MascheraUI.EtichettaPiccola(testo));
        //su una finestra stretta si accorcia, invece di spingere i pulsanti fuori
        piccola.setMinimumSize(new Dimension(150, piccola.getPreferredSize().height));
        piccola.setToolTipText(testo);
        titoli.add(piccola, BorderLayout.CENTER);
        JButton guida = SezioniUI.Bottone("Guida", "Libro", null);
        guida.addActionListener(e -> DocumentiAiuto.Apri(DocumentiAiuto.CLASSIFICAZIONI_MOVIMENTI, "sezione-pool-liquidita"));
        JPanel t = Bordo(12, 0);
        t.add(titoli, BorderLayout.CENTER);
        t.add(Fila(6, Piatto(guida, "Guida", "Apre il manuale alla sezione di questa scheda")), BorderLayout.EAST);
        return t;
    }

    private JPanel Barra() {
        doveCombo.setPreferredSize(new Dimension(190, 30));
        doveCombo.setToolTipText("Mostra solo quello di un exchange o wallet");
        tipoCombo.setPreferredSize(new Dimension(150, 30));
        tipoCombo.setToolTipText("Posizioni con un NFT (Uniswap V3, Orca), token LP e quote di vault, pool interne di un exchange");
        cerca.putClientProperty("JTextField.placeholderText", "Cerca");
        cerca.putClientProperty("JTextField.showClearButton", true);
        cerca.setToolTipText("Pool, token, wallet o rete");
        cerca.setPreferredSize(new Dimension(cerca.getPreferredSize().width, 30));
        segna.setPreferredSize(new Dimension(segna.getPreferredSize().width, 30));
        spiega.setMinimumSize(new Dimension(20, spiega.getPreferredSize().height));
        JPanel filtri = Fila(8, anni, segna, doveCombo, tipoCombo);
        //la fila lascia la sua distanza anche davanti al primo: senza toglierla non sarebbe allineata ai riquadri
        filtri.setBorder(BorderFactory.createEmptyBorder(0, -8, 0, 0));
        barra.add(filtri, BorderLayout.WEST);
        barra.add(spiega, BorderLayout.CENTER);
        barra.add(Fila(0, cerca), BorderLayout.EAST);
        return barra;
    }

    private static JPanel ConTitolo(JComponent titolo, JComponent corpo) {
        JPanel p = Bordo(0, 6);
        p.add(titolo, BorderLayout.NORTH);
        p.add(corpo, BorderLayout.CENTER);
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

        JPanel testa = Bordo(10, 0);
        testa.add(titoloStoria, BorderLayout.WEST);
        sottoStoria.setMinimumSize(new Dimension(20, sottoStoria.getPreferredSize().height));
        testa.add(sottoStoria, BorderLayout.CENTER);
        diQuesta.setToolTipText("La storia della posizione scelta nell'elenco");
        diTutte.setToolTipText("Le operazioni di tutte le posizioni dell'elenco, in ordine di data");
        testa.add(Selettore(new JToggleButton[] {diQuesta, diTutte}, i -> Storia()), BorderLayout.EAST);

        JTextArea nota = GUI_Dashboard.TestoACapo("Le posizioni di Uniswap V3 e Orca e le pool interne degli exchange non sono in questo elenco: il programma le riconosce da solo."
                + "\nI token di AAVE sono un deposito, non una pool.");
        nota.setForeground(MascheraUI.ColoreSecondario());
        JPanel soloNota = Bordo(0, 0);
        soloNota.add(nota, BorderLayout.NORTH);
        sottoToken.setOpaque(false);
        sottoToken.add(soloNota, VUOTO);
        sottoToken.add(ConTitolo(SezioniUI.Fila(FlowLayout.LEFT, 0, Grande("Gli altri token dei tuoi movimenti", 1f)), scorriAltri), DATI);

        sinistra.setOpaque(false);
        sinistra.add(Pagina(scorriElenco, ConTitolo(testa, scorriStoria)), APERTE);
        sinistra.add(Pagina(scorriControlli, ConTitolo(SezioniUI.Fila(FlowLayout.LEFT, 0, Grande("Il movimento", 1f)), scorriMovimento)), CONTROLLARE);
        sinistra.add(Pagina(scorriToken, sottoToken), TOKEN);

        colonnaDestra = ColonnaDestra(this, Riquadro(dentroScelto, 12), torna.scheda, schedaConto, schedaConfronto, schedaAltre, schedaFisco, segnando.scheda, togliendo.scheda);
        JPanel pieno = Bordo(14, 0);
        pieno.add(sinistra, BorderLayout.CENTER);
        pieno.add(colonnaDestra, BorderLayout.EAST);
        centro.setOpaque(false);
        centro.add(vuoto, VUOTO);
        centro.add(pieno, DATI);
        centro.add(SenzaPosizioni(), GUIDA);
        return centro;
    }

    /** Chi non ha posizioni trova da dove arrivano. */
    private JPanel SenzaPosizioni() {
        JButton vai = SezioniUI.Bottone("Gestione portafogli", "Wallet", null), uno = SezioniUI.Bottone("Segna un token", "Nuovo", null);
        Primario(vai, "Gestione portafogli", "Wallet", "Apre la finestra da cui si scaricano i movimenti di un wallet");
        vai.setPreferredSize(Largo(vai, 210, 38));
        vai.addActionListener(e -> azioni.Portafogli());
        uno.setPreferredSize(Largo(uno, 170, 38));
        uno.setToolTipText("Mostra i token dei tuoi movimenti, per dire quale è di una pool o di un vault");
        uno.addActionListener(e -> {
            carta = TOKEN;
            cartaScelta = true;
            scegliAltro = true;
            Aggiorna();
        });
        String[][] casi = {{"Uniswap V3 e Orca", "Arrivano con i movimenti del wallet sulla blockchain."}, {"Token LP e quote di vault", "Il programma li riconosce dal nome. Se ne manca uno puoi segnarlo tu."},
            {"Pool interne di un exchange", "Come il Liquid Swap di Binance, dal file delle transazioni."}};
        JPanel tre = new JPanel(new GridLayout(1, 0, 18, 0));
        tre.setOpaque(false);
        for (String[] c : casi) {
            JTextArea t = GUI_Dashboard.TestoACapo(c[1]);
            t.setRows(3);
            JPanel x = Bordo(0, 1);
            x.add(Grande(c[0], 0f), BorderLayout.NORTH);
            x.add(t, BorderLayout.CENTER);
            tre.add(x);
        }
        JPanel p = Bordo(0, 0);
        p.add(Riquadro(MascheraUI.Colonna(12, Grande("Nei tuoi movimenti non ci sono posizioni", 6f), new JLabel("Una posizione compare qui da sola quando importi i suoi movimenti."), tre,
                SezioniUI.Fila(FlowLayout.LEFT, 0, vai, javax.swing.Box.createHorizontalStrut(10), uno)), 22), BorderLayout.NORTH);
        p.setMinimumSize(new Dimension(200, 110));
        return p;
    }

    // ------------------------------------------------------------------------------------------------ tabelle

    /** Un importo che può mancare: n.d. in grigio quando si sa che non c'è, vuoto finché si aspettano i prezzi. */
    private final class Importo extends Cella {
        private final boolean segno;
        private final boolean prezzi;

        /** @param prezzi il valore arriva dopo, con la valutazione */
        Importo(boolean segno, boolean prezzi) {
            super(segno ? Colonne.RISULTATO : Colonne.EURO);
            this.segno = segno;
            this.prezzi = prezzi;
        }

        @Override
        String Testo(JTable t, Object valore, int r) {
            if (!(valore instanceof BigDecimal b)) return prezzi && r < righe.size() && !righe.get(r).Valutata && !righe.get(r).ValoriMancanti ? " " : "n.d.";
            return b.setScale(2, java.math.RoundingMode.HALF_UP).signum() == 0 ? "-" : segno ? ConSegno(b) : Euro(b);
        }

        @Override
        public Component getTableCellRendererComponent(JTable t, Object valore, boolean scelta, boolean fuoco, int riga, int colonna) {
            Component c = super.getTableCellRendererComponent(t, valore, scelta, fuoco, riga, colonna);
            if (!scelta && c instanceof JLabel l && l.getText().equals("n.d.")) l.setForeground(MascheraUI.ColoreSecondario());
            return c;
        }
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

    private static Cella ConSuggerimento(IntFunction<String> che) {
        return new Cella(Colonne.TESTO) {
            @Override
            String Suggerimento(JTable t, Object valore, int r, String testo) {
                return SchedaUI.Suggerimento(che.apply(r));
            }
        };
    }

    /**
     * @param conSomme le colonne con la somma nell'intestazione
     * @param colonnaId la colonna con l'ID del movimento, -1 se le righe non sono movimenti
     */
    private void Prepara(JTable t, String nome, TableRowSorter<DefaultTableModel> sorter, JScrollPane scorri, Set<Integer> conSomme, int colonnaId, int[] nascoste, String... aiuti) {
        t.setName(nome);
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        Set<Integer> senza = new LinkedHashSet<>();
        for (int i = 0; i < t.getModel().getColumnCount(); i++) if (!conSomme.contains(i)) senza.add(i);
        t.putClientProperty("ColonneSenzaSomma", senza);
        if (sorter != null) {
            t.setRowSorter(sorter);
            Tabelle.Tabelle_InizializzaHeader(t);
        } else {
            Tabelle.Tabelle_ApplicaHeaderBoldCentrato(t);
        }
        Tabelle.ColoraTabellaSemplice(t);
        int alta = conSomme.isEmpty() ? ALTEZZA_INTESTAZIONE : ALTEZZA_CON_SOMME;
        PreparaElenco(t, alta);
        for (int i = 0; i < t.getModel().getColumnCount(); i++) ColonnaDi(t, i).setCellRenderer(new Cella(Colonne.TESTO));
        SegueLarghezza(t, scorri, alta);
        Tabelle.TooltipHeaderColonne(t, aiuti);
        Nascondi(t, nascoste);
        if (colonnaId < 0) return;
        t.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseReleased(MouseEvent evt) {
                Principale.ApriMenuMovimenti(t, evt, colonnaId, Funzioni.ProfiloMenuMovimenti.COMPLETO, GUI_PoolLiquidita_Pannello.this::Ricarica);
            }
        });
    }

    private void PreparaTabelle() {
        elenco.putClientProperty(SOMMA_A_CAPO_SOTTO, 900);
        Prepara(elenco, "Pool_Elenco", ordine, scorriElenco, Set.of(VERSATO, RIPRESO, OGGI, RISULTATO, CONTRO, PLUS), ID, new int[] {CHIAVE, ID}, "Le monete versate e, fra parentesi, il token della pool",
                "L'exchange, o il gruppo wallet e la rete di un indirizzo", "Il giorno del primo versamento", "Il giorno in cui il token della pool è tornato a zero", "Quanto valevano le monete quando le hai versate",
                "Le monete ritirate e le commissioni raccolte, al valore di quando sono arrivate", "Quanto vale la posizione ai prezzi di oggi. Non entra in nessun calcolo",
                "Ripreso più quello che vale oggi, meno versato e costi di rete", "Il risultato in percentuale del versato", "Quanto la pool ha reso in più o in meno delle stesse monete tenute ferme, commissioni e costi di rete compresi",
                "Le plusvalenze scritte dal calcolo sui movimenti della posizione. Non si sommano al risultato", null, null);
        ColonnaDi(elenco, POOL).setCellRenderer(ConSuggerimento(r -> righe.get(r).Nome + "\n" + Famiglia(righe.get(r))));
        ColonnaDi(elenco, DOVE).setCellRenderer(ConSuggerimento(r -> vista.DoveTutti(righe.get(r))));
        for (int c : new int[] {DAL, AL}) ColonnaDi(elenco, c).setCellRenderer(Giorni());
        for (int c : new int[] {VERSATO, RIPRESO}) ColonnaDi(elenco, c).setCellRenderer(new Importo(false, false));
        ColonnaDi(elenco, OGGI).setCellRenderer(new Importo(false, true));
        for (int c : new int[] {RISULTATO, CONTRO}) ColonnaDi(elenco, c).setCellRenderer(new Importo(true, true));
        ColonnaDi(elenco, PLUS).setCellRenderer(new Importo(true, false));
        ColonnaDi(elenco, PERCENTO).setCellRenderer(new Cella(Colonne.RISULTATO) {
            @Override
            String Testo(JTable t, Object valore, int r) {
                return valore == null ? "" : Percento(righe.get(r));
            }
        });

        Prepara(storia, "Pool_Storia", ordineStoria, scorriStoria, Set.of(), S_ID, new int[] {S_ID}, "Il giorno del movimento. Con un doppio clic si apre", "La posizione", "I movimenti della stessa transazione sono una riga sola", "Quello che esce dal wallet",
                "Quello che entra nel wallet", "Il valore in euro di quel momento", "La plusvalenza scritta dal calcolo", null);
        ColonnaDi(storia, S_DATA).setCellRenderer(new Cella(Colonne.TESTO) {
            @Override
            String Testo(JTable t, Object valore, int r) {
                return FunzioniDate.DataItaliana(String.valueOf(valore));
            }
        });
        ColonnaDi(storia, S_COSA).setCellRenderer(ConSuggerimento(r -> {
            Operazione o = righeStoria.get(r);
            String dove = vista.nomi().getOrDefault(o.Wallet, o.Wallet);
            return dove + (o.Ids.size() > 1 ? "\n" + o.Ids.size() + " movimenti" : "") + (o.Note.isEmpty() ? "" : "\n" + o.Note);
        }));
        ColonnaDi(storia, S_VALORE).setCellRenderer(new Cella(Colonne.EURO) {
            @Override
            String Testo(JTable t, Object valore, int r) {
                return righeStoria.get(r).SenzaPrezzo ? "senza prezzo" : super.Testo(t, valore, r);
            }
        });
        ColonnaDi(storia, S_PLUS).setCellRenderer(new Cella(Colonne.RISULTATO) {
            @Override
            String Testo(JTable t, Object valore, int r) {
                return ((BigDecimal) valore).signum() == 0 ? "-" : ConSegno((BigDecimal) valore);
            }
        });

        Prepara(controlli, "Pool_Controlli", ordineControlli, scorriControlli, Set.of(), C_ID, new int[] {C_CHIAVE, C_ID}, "Il giorno del movimento. Con un doppio clic si apre", "Che cosa non torna", "La posizione, o il token se non si sa",
                "Che cosa comporta per i numeri di questa scheda", null, null);
        ColonnaDi(controlli, C_DATA).setCellRenderer(Giorni());
        Prepara(movimento, "Pool_Movimento", null, scorriMovimento, Set.of(), M_ID, new int[] {M_ID}, "Quando è avvenuto. Con un doppio clic si apre", "Il tipo del movimento", "L'exchange, o il gruppo wallet e la rete di un indirizzo",
                "Quello che esce dal wallet", "Quello che entra nel wallet", "Il valore in euro di quel momento", null);
        ColonnaDi(movimento, M_DATA).setCellRenderer(new Cella(Colonne.TESTO) {
            @Override
            String Testo(JTable t, Object valore, int r) {
                return FunzioniDate.DataItaliana(String.valueOf(valore));
            }
        });
        ColonnaDi(movimento, M_VALORE).setCellRenderer(new Cella(Colonne.EURO));

        Prepara(token, "Pool_Token", ordineToken, scorriToken, Set.of(), -1, new int[] {T_CHIAVE}, "Il simbolo del token", "Il nome esteso", "La rete", "Se la scheda lo tratta come token di una pool", "La regola che lo riconosce, o la tua scelta",
                "Quante posizioni nascono da questo token", "Quante volte compare nei movimenti", null);
        ColonnaDi(token, T_POOL).setCellRenderer(new ColonnaPastiglie() {
            @Override
            StatoAnno Stato(JTable t, int r) {
                return StatoToken(righeToken.get(r).Pool());
            }
        });
        for (int c : new int[] {T_POSIZIONI, T_MOVIMENTI}) ColonnaDi(token, c).setCellRenderer(new Cella(Colonne.QUANTITA));
        Prepara(altri, "Pool_AltriToken", ordineAltri, scorriAltri, Set.of(), -1, new int[] {A_CHIAVE}, "Il simbolo del token", "Il nome esteso", "La rete", "Quante volte compare nei movimenti", null);
        ColonnaDi(altri, A_MOVIMENTI).setCellRenderer(new Cella(Colonne.QUANTITA));

        elenco.getSelectionModel().addListSelectionListener(e -> {
            Posizione p = PosizioneScelta();
            if (e.getValueIsAdjusting() || riempimento || p == null || p.Chiave().equals(posizioneScelta)) return;
            posizioneScelta = p.Chiave();
            if (diQuesta.isSelected()) Storia();
            MostraScelto();
        });
        controlli.getSelectionModel().addListSelectionListener(e -> {
            Controllo c = ControlloScelto();
            if (e.getValueIsAdjusting() || riempimento || c == null || c.Chiave().equals(controlloScelto)) return;
            controlloScelto = c.Chiave();
            MostraScelto();
        });
        //le due tabelle dei token hanno una scelta sola
        token.getSelectionModel().addListSelectionListener(e -> SceltoToken(e.getValueIsAdjusting(), token, altri, T_CHIAVE));
        altri.getSelectionModel().addListSelectionListener(e -> SceltoToken(e.getValueIsAdjusting(), altri, token, A_CHIAVE));
        Larghezze();
    }

    private void SceltoToken(boolean inCorso, JTable questa, JTable laltra, int colonna) {
        int r = questa.getSelectedRow();
        if (inCorso || riempimento || r < 0) return;
        riempimento = true;
        try {
            laltra.clearSelection();
        } finally {
            riempimento = false;
        }
        String k = String.valueOf(questa.getModel().getValueAt(questa.convertRowIndexToModel(r), colonna));
        if (k.equals(tokenScelto)) return;
        tokenScelto = k;
        MostraScelto();
    }

    private static StatoAnno StatoToken(boolean pool) {
        return pool ? new StatoAnno("Di una pool", Colore.VERDE, "") : new StatoAnno("Non lo è", Colore.GRIGIO, "");
    }

    /** Su una finestra stretta spariscono prima le colonne che si leggono anche a destra. */
    private void Larghezze() {
        int w = getWidth();
        boolean minima = w > 0 && w < 900, media = w > 0 && w < 1040, piccola = w > 0 && w < 1200, stretta = w > 0 && w < 1320, aperte = carta.equals(APERTE), tutte = diTutte.isSelected();
        Colonna(elenco, POOL, "Pool", minima ? 90 : 130, 230, null);
        Colonna(elenco, DOVE, "Dove", 108, 130, null);
        Colonna(elenco, DAL, aperte ? "Aperta il" : "Dal", 86, 92, null);
        Colonna(elenco, AL, stretta ? "Chiusa il" : "Al", 86, 92, null);
        for (int c : new int[] {VERSATO, RIPRESO, OGGI, RISULTATO, PLUS}) {
            Colonna(elenco, c, c == VERSATO ? "Versato" : c == RIPRESO ? aperte ? "Già ripreso" : "Ripreso" : c == OGGI ? "Vale oggi" : c == RISULTATO ? "Risultato" : "Plusvalenza", 88, 105, null);
        }
        Colonna(elenco, PERCENTO, "Sul versato", 84, 90, null);
        Colonna(elenco, CONTRO, "Contro il tenere", 112, 122, null);
        if (aperte) Nascondi(elenco, AL, PLUS);
        else Nascondi(elenco, OGGI, PERCENTO);
        if (stretta) Nascondi(elenco, aperte ? PERCENTO : DAL);
        if (piccola) Nascondi(elenco, RIPRESO);
        if (media) Nascondi(elenco, DOVE, aperte ? DAL : PLUS);
        if (minima) Nascondi(elenco, VERSATO);
        AdattaScorrimento(elenco, scorriElenco, ALTEZZA_CON_SOMME);

        Colonna(storia, S_DATA, "Data", minima ? 88 : 120, 132, null);
        Colonna(storia, S_POOL, "Pool", 90, 160, null);
        Colonna(storia, S_COSA, "Che cosa succede", media ? 124 : 150, 175, null);
        Colonna(storia, S_DATO, "Hai dato", 94, 250, null);
        Colonna(storia, S_RICEVUTO, "Hai ricevuto", 94, 250, null);
        Colonna(storia, S_VALORE, "Valore", 88, 108, null);
        Colonna(storia, S_PLUS, "Plusvalenza", 88, 108, null);
        if (!tutte) Nascondi(storia, S_POOL);
        if (media || piccola && tutte) Nascondi(storia, S_PLUS);
        if (media && tutte || minima) Nascondi(storia, S_VALORE);
        AdattaScorrimento(storia, scorriStoria, ALTEZZA_INTESTAZIONE);

        Colonna(controlli, C_DATA, "Data", 86, 95, null);
        Colonna(controlli, C_CHE, "Che cosa", minima ? 130 : 180, 210, null);
        Colonna(controlli, C_POOL, "Pool", 100, 210, null);
        Colonna(controlli, C_EFFETTO, "Effetto", 120, 360, null);
        if (minima) Nascondi(controlli, C_POOL);
        AdattaScorrimento(controlli, scorriControlli, ALTEZZA_INTESTAZIONE);

        Colonna(movimento, M_DATA, "Data", minima ? 88 : 124, 132, null);
        Colonna(movimento, M_TIPO, "Movimento", 110, 190, null);
        Colonna(movimento, M_WALLET, "Exchange o wallet", 100, 150, null);
        Colonna(movimento, M_DATO, "Hai dato", 90, 190, null);
        Colonna(movimento, M_RICEVUTO, "Hai ricevuto", 90, 190, null);
        Colonna(movimento, M_VALORE, "Valore", 80, 105, null);
        if (media) Nascondi(movimento, M_WALLET);
        AdattaScorrimento(movimento, scorriMovimento, ALTEZZA_INTESTAZIONE);

        Colonna(token, T_TOKEN, "Token", 110, 160, null);
        Colonna(token, T_NOME, "Nome", 100, 200, null);
        Colonna(token, T_RETE, "Rete", 70, 110, null);
        Colonna(token, T_POOL, "Per il programma", 116, 125, null);
        Colonna(token, T_CHI, "Chi lo dice", 100, 230, null);
        Colonna(token, T_POSIZIONI, "Posizioni", 74, 80, null);
        Colonna(token, T_MOVIMENTI, "Movimenti", 80, 88, null);
        if (stretta) Nascondi(token, T_MOVIMENTI);
        if (media) Nascondi(token, T_NOME);
        if (minima) Nascondi(token, T_CHI);
        AdattaScorrimento(token, scorriToken, ALTEZZA_INTESTAZIONE);
        Colonna(altri, A_TOKEN, "Token", 110, 200, null);
        Colonna(altri, A_NOME, "Nome", 100, 280, null);
        Colonna(altri, A_RETE, "Rete", 70, 130, null);
        Colonna(altri, A_MOVIMENTI, "Movimenti", 80, 90, null);
        AdattaScorrimento(altri, scorriAltri, ALTEZZA_INTESTAZIONE);
    }

    // ------------------------------------------------------------------------------------------------ riempimento

    /** Ricava di nuovo le posizioni dalle righe di adesso, tenendo quello che era scelto, e fa ripartire la lettura dei prezzi. */
    final void Ricarica() {
        if (valutazione != null) valutazione.cancel(false);
        vista = Calcola();
        prove.clear();
        if (!cartaScelta) carta = CARTE.stream().filter(c -> !c.equals(CONTROLLARE) && Quanti(c) > 0).findFirst().orElse(APERTE);
        Aggiorna();
        Valuta();
    }

    private int Quanti(String c) {
        return switch (c) {
            case APERTE -> vista.Posizioni(true).size();
            case CHIUSE -> vista.Posizioni(false).size();
            case CONTROLLARE -> vista.controlli().size();
            default -> (int) vista.quadro().Token().stream().filter(TokenVisto::Pool).count();
        };
    }

    /** La pagina di sinistra della carta scelta. */
    private String PaginaDi() {
        return carta.equals(CHIUSE) ? APERTE : carta;
    }

    private void Aggiorna() {
        if (riempimento) return;
        boolean token = carta.equals(TOKEN), pieno = !vista.Vuota() || token;
        carte.setVisible(pieno);
        barra.setVisible(pieno);
        carte.Riempi(CARTE, this::Carta, c -> {
            carta = c;
            cartaScelta = true;
            Aggiorna();
        });
        carte.Accendi(carta);
        Dove();
        doveCombo.setVisible(!token);
        tipoCombo.setVisible(!token && !carta.equals(CONTROLLARE));
        segna.setVisible(token);
        segna.setText(scegliAltro ? "Nascondi gli altri token" : "Segna un altro token");
        //i due testi hanno larghezze diverse
        segna.setPreferredSize(null);
        segna.setPreferredSize(new Dimension(segna.getPreferredSize().width, 30));
        List<Posizione> diQui = PaginaDi().equals(APERTE) ? Filtra(vista.Posizioni(carta.equals(APERTE)), p -> Qui(p.Wallet) && DiTipo(p) && Trova(vista, p, cerca.getText())) : List.of();
        Anni(diQui);
        righe = Filtra(diQui, p -> p.Aperta || DellAnno(AnnoChiusura(p)));
        righeControlli = !carta.equals(CONTROLLARE) ? List.of() : Filtra(vista.controlli(), c -> Qui(List.of(WalletDi(c))) && Contiene(c.che() + " " + c.problema().Pool() + " " + c.effetto()));
        righeToken = !token ? List.of() : Filtra(vista.quadro().Token(), t -> Contiene(t.Simbolo() + " " + t.NomeEsteso() + " " + Rete(t.Rete())));
        righeAltri = !token || !scegliAltro ? List.of() : Filtra(AltriToken(Principale.MappaCryptoWallet.values(), vista.quadro()), t -> Contiene(t.simbolo() + " " + t.nome() + " " + Rete(t.rete())));
        String s = switch (carta) {
            case APERTE -> "Dalla più recente, ai prezzi di oggi.";
            case CHIUSE -> "";
            case CONTROLLARE -> "Quello che impedisce di dire com'è andata una posizione.";
            default -> scegliAltro ? "Scegli quello che è di una pool o di un vault." : "Token LP e quote di vault trovati nei movimenti.";
        };
        spiega.setText(s.isEmpty() ? " " : s);
        spiega.setToolTipText(s.isEmpty() ? null : s);
        boolean niente = righe.isEmpty() && righeControlli.isEmpty() && !token;
        if (niente && pieno) Vuoto();
        carteCentro.show(centro, !pieno ? GUIDA : niente ? VUOTO : DATI);
        carteSinistra.show(sinistra, PaginaDi());
        carteToken.show(sottoToken, scegliAltro ? DATI : VUOTO);
        Riempi();
        Icone.AdattaIconeAlTema(this);
        revalidate();
        repaint();
    }

    private static <T> List<T> Filtra(List<T> l, Predicate<T> quali) {
        return l.stream().filter(quali).toList();
    }

    private boolean Contiene(String testo) {
        String t = testo.toLowerCase(java.util.Locale.ROOT);
        for (String x : cerca.getText().trim().toLowerCase(java.util.Locale.ROOT).split("\\s+")) if (!t.contains(x)) return false;
        return true;
    }

    private boolean Qui(java.util.Collection<String> wallet) {
        return dove.isEmpty() || wallet.stream().anyMatch(dove::equalsIgnoreCase);
    }

    private boolean DiTipo(Posizione p) {
        return tipo.isEmpty() || p.Tipo.name().equals(tipo);
    }

    private boolean DellAnno(String a) {
        return anno.isEmpty() || (anno.startsWith(PRIMA_DEL) ? a.compareTo(anno.substring(1)) < 0 : anno.equals(a));
    }

    private static String WalletDi(Controllo c) {
        String[] v = Principale.MappaCryptoWallet.get(c.problema().Id());
        return v == null ? "" : Principale_PoolLiquidita.T(v[3]);
    }

    private static String Rete(String id) {
        Reti.Rete r = id == null || id.isEmpty() ? null : Reti.Get(id);
        return r == null ? id == null ? "" : id : r.nome();
    }

    private CartaAnno Carta(String nome) {
        String sotto;
        List<Posizione> l = nome.equals(APERTE) || nome.equals(CHIUSE) ? vista.Posizioni(nome.equals(APERTE)) : List.of();
        switch (nome) {
            case APERTE -> {
                long attese = l.stream().filter(p -> !p.Valutata).count(), senza = l.stream().filter(p -> p.Valutata && p.ValoreAttuale == null).count();
                sotto = l.isEmpty() ? "nessuna" : attese > 0 ? "lettura dei prezzi" : senza == l.size() ? "senza prezzo di oggi" : "valgono " + Euro(Somma(l, p -> p.ValoreAttuale)) + (senza == 0 ? "" : ", " + senza + " senza prezzo");
            }
            case CHIUSE -> {
                long senza = l.stream().filter(p -> p.Risultato() == null).count();
                sotto = l.isEmpty() ? "nessuna" : senza == l.size() ? "senza risultato" : "risultato " + ConSegno(Somma(l, Posizione::Risultato)) + (senza == 0 ? "" : ", " + senza + " senza risultato");
            }
            case CONTROLLARE -> {
                long sapere = vista.controlli().stream().filter(c -> c.problema().Avviso()).count();
                sotto = vista.controlli().isEmpty() ? "torna tutto" : sapere == vista.controlli().size() ? "solo da sapere" : sapere == 0 ? "da sistemare" : "di cui " + sapere + " solo da sapere";
            }
            default -> {
                long tue = vista.quadro().Token().stream().filter(TokenVisto::AMano).count();
                sotto = tue == 0 ? "di pool e di vault" : tue == 1 ? "una scelta tua" : tue + " scelte tue";
            }
        }
        int quanti = Quanti(nome);
        JLabel piccola = Testuale(MascheraUI.EtichettaPiccola(sotto));
        //una carta con un testo lungo allargherebbe tutte le altre: si accorcia, e per intero sta nel suggerimento della carta
        piccola.setPreferredSize(new Dimension(Math.min(stretto ? 120 : 170, piccola.getPreferredSize().width), piccola.getPreferredSize().height));
        CartaAnno c = new CartaAnno(nome, String.valueOf(quanti), piccola);
        c.setToolTipText(SchedaUI.Suggerimento(nome + ": " + quanti + ", " + sotto));
        return c;
    }

    /** Il menu degli exchange e wallet, quelli che hanno una posizione o qualcosa da controllare. */
    private void Dove() {
        Map<String, String> nomi = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (Map.Entry<String, String> e : vista.nomi().entrySet()) if (!e.getKey().isEmpty()) nomi.put(e.getValue(), e.getKey());
        riempimento = true;
        try {
            doveCombo.removeAllItems();
            doveCombo.addItem(new Voce("", "Tutti i wallet"));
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

    /** I pulsanti degli anni di chiusura: gli ultimi cinque, poi uno per tutti quelli prima. */
    private void Anni(List<Posizione> diQui) {
        anni.removeAll();
        anni.setVisible(carta.equals(CHIUSE));
        if (!carta.equals(CHIUSE)) return;
        int quanti = stretto ? 3 : ANNI_A_VISTA;
        List<String> tutti = vista.Anni(), valori = new ArrayList<>(List.of("")), nomi = new ArrayList<>(List.of("Tutte"));
        //un anno solo in più ha il suo pulsante, invece di uno che dice "prima del"
        if (tutti.size() == quanti + 1) quanti++;
        for (String a : tutti.subList(0, Math.min(quanti, tutti.size()))) {
            valori.add(a);
            nomi.add(a);
        }
        if (tutti.size() > quanti) {
            valori.add(PRIMA_DEL + tutti.get(quanti - 1));
            nomi.add("Prima");
        }
        if (!valori.contains(anno)) anno = "";
        JToggleButton[] b = new JToggleButton[valori.size()];
        String prima = anno;
        for (int i = 0; i < b.length; i++) {
            anno = valori.get(i);
            long n = diQui.stream().filter(p -> DellAnno(AnnoChiusura(p))).count();
            b[i] = new JToggleButton(getWidth() > 0 && getWidth() < 1300 ? nomi.get(i) : nomi.get(i) + " (" + n + ")", valori.get(i).equals(prima));
            b[i].setToolTipText((anno.isEmpty() ? "Tutte le chiuse" : anno.startsWith(PRIMA_DEL) ? "Chiuse prima del " + anno.substring(1) : "Chiuse nel " + anno) + ": " + n);
        }
        anno = prima;
        anni.add(Selettore(b, i -> {
            anno = valori.get(i);
            Aggiorna();
        }), BorderLayout.CENTER);
    }

    private void Vuoto() {
        String[] t = switch (carta) {
            case APERTE -> new String[] {"Nessuna posizione aperta", "Una posizione resta aperta finché il token della pool non torna a zero."};
            case CHIUSE -> new String[] {"Nessuna posizione chiusa", "Una posizione passa qui quando il token della pool torna a zero."};
            default -> new String[] {"Torna tutto", "Ogni movimento delle pool ha la sua posizione e il suo valore."};
        };
        boolean filtrato = !dove.isEmpty() || !tipo.isEmpty() && !carta.equals(CONTROLLARE) || !cerca.getText().isBlank();
        titoloVuoto.setText(filtrato ? "Niente con questi filtri" : t[0]);
        testoVuoto.setText(filtrato ? "Togliendo la ricerca, il wallet o il tipo si vedono le altre." : t[1]);
    }

    private void Riempi() {
        riempimento = true;
        try {
            GUI_CoperturaRapporti.Riempi(ordine, modello, () -> {
                for (Posizione p : righe) modello.addRow(Riga(p));
            });
            GUI_CoperturaRapporti.Riempi(ordineControlli, modelloControlli, () -> {
                for (Controllo c : righeControlli) {
                    modelloControlli.addRow(new Object[] {c.problema().Data(), c.che(), c.problema().Posizione() == null ? NomeToken(c.problema().Pool()) : c.problema().Posizione().Nome, c.effetto(), c.Chiave(), c.problema().Id()});
                }
            });
            GUI_CoperturaRapporti.Riempi(ordineToken, modelloToken, () -> {
                for (TokenVisto t : righeToken) {
                    modelloToken.addRow(new Object[] {TokenPool.SimboloBase(t.Simbolo()), t.NomeEsteso(), Rete(t.Rete()), StatoToken(t.Pool()).testo(), ChiLoDice(t), PosizioniDi(vista.quadro(), t.Chiave()), t.Righe(), t.Chiave()});
                }
            });
            GUI_CoperturaRapporti.Riempi(ordineAltri, modelloAltri, () -> {
                for (AltroToken t : righeAltri) modelloAltri.addRow(new Object[] {TokenPool.SimboloBase(t.simbolo()), t.nome(), Rete(t.rete()), t.movimenti(), t.chiave()});
            });
            //Il popup dei filtri vuole una finestra: si crea quando la scheda è già in una
            if (popup == null && Finestra() != null) popup = new Tabelle_PopupSelezioneMultipla(Finestra());
            for (JTable t : new JTable[] {elenco, controlli, token, altri}) GUI_CoperturaRapporti.Filtra(t, null, popup);
            posizioneScelta = Riseleziona(elenco, CHIAVE, posizioneScelta, true);
            controlloScelto = Riseleziona(controlli, C_CHIAVE, controlloScelto, true);
            if (carta.equals(TOKEN)) {
                boolean fraGliAltri = righeAltri.stream().anyMatch(t -> t.chiave().equals(tokenScelto));
                if (fraGliAltri) Riseleziona(altri, A_CHIAVE, tokenScelto, false);
                else tokenScelto = Riseleziona(token, T_CHIAVE, tokenScelto, true);
            }
        } finally {
            riempimento = false;
        }
        Storia();
        Larghezze();
        AltezzaElenco();
        MostraScelto();
    }

    /** Gli importi al centesimo, come si leggono: la somma nell'intestazione è quella dei numeri che si vedono, la stessa dei riquadri. */
    private Object[] Riga(Posizione p) {
        return new Object[] {p.Nome.length() > 60 ? NomeBreve(p) : p.Nome, vista.Dove(p), p.Apertura, p.Chiusura, Centesimi(p.Versato), Centesimi(Ripreso(p)), p.Aperta ? Centesimi(p.ValoreAttuale) : null, Centesimi(p.Risultato()), PercentoDi(p),
            Centesimi(p.RispettoAlTenere()), Centesimi(p.Plusvalenze), p.Chiave(), p.PrimoId};
    }

    /**
     * La riga di prima se si vede ancora, altrimenti la prima se {@code primaSeManca}. Un elenco vuoto non fa dimenticare quella scelta.
     */
    private static String Riseleziona(JTable t, int colonna, String scelta, boolean primaSeManca) {
        if (t.getRowCount() == 0) return scelta;
        int riga = primaSeManca ? 0 : -1;
        for (int i = 0; i < t.getRowCount(); i++) if (t.getModel().getValueAt(t.convertRowIndexToModel(i), colonna).equals(scelta)) riga = i;
        if (riga < 0) return scelta;
        t.setRowSelectionInterval(riga, riga);
        t.scrollRectToVisible(t.getCellRect(riga, 0, true));
        return String.valueOf(t.getModel().getValueAt(t.convertRowIndexToModel(riga), colonna));
    }

    /** Le operazioni della posizione scelta, o quelle di tutto l'elenco dalla più recente. */
    private void Storia() {
        Posizione p = PosizioneScelta();
        boolean tutte = diTutte.isSelected();
        List<Operazione> l = new ArrayList<>();
        if (tutte) {
            for (Posizione x : righe) l.addAll(x.Operazioni);
            l.sort(java.util.Comparator.comparing((Operazione o) -> o.Id, String.CASE_INSENSITIVE_ORDER).reversed());
        } else if (p != null) {
            l.addAll(p.Operazioni);
        }
        righeStoria = l;
        GUI_CoperturaRapporti.Riempi(ordineStoria, modelloStoria, () -> {
            for (Operazione o : righeStoria) modelloStoria.addRow(new Object[] {o.Data, o.Posizione.Nome, Cosa(o), Dato(o), Ricevuto(o), o.Valore, o.Plusvalenza, o.Id});
        });
        if (popup != null) GUI_CoperturaRapporti.Filtra(storia, null, popup);
        titoloStoria.setText(tutte ? "Tutte le operazioni" : p == null ? "La storia" : "La storia di " + NomeBreve(p));
        sottoStoria.setText(tutte ? righeStoria.size() + ", dalla più recente" : p == null ? " " : (p.Aperta ? "aperta da " : "aperta per ") + Durata(p, LocalDate.now()));
        Larghezze();
    }

    /** L'elenco è alto quanto le sue righe, ma lascia sempre posto alla storia: lo spazio non dipende dalla riga scelta, o l'elenco salterebbe a ogni clic. */
    private void AltezzaElenco() {
        boolean somme = PaginaDi().equals(APERTE);
        JScrollPane s = somme ? scorriElenco : carta.equals(CONTROLLARE) ? scorriControlli : scorriToken;
        JTable t = (JTable) s.getViewport().getView();
        int alta = t.getRowHeight(), testa = somme ? Math.max(ALTEZZA_CON_SOMME, t.getTableHeader().getPreferredSize().height) : ALTEZZA_INTESTAZIONE;
        int spazio = sinistra.getHeight() - 12 - 38 - ALTEZZA_INTESTAZIONE - RIGHE_SOTTO * alta;
        int ciStanno = sinistra.getHeight() <= 0 ? 8 : Math.max(4, (spazio - testa - 3) / alta);
        int alte = testa + Math.max(1, Math.min(ciStanno, t.getModel().getRowCount())) * alta + 3;
        if (s.isPreferredSizeSet() && s.getPreferredSize().height == alte) return;
        s.setPreferredSize(new Dimension(100, alte));
        s.setMinimumSize(new Dimension(100, testa + 2 * alta));
        SwingUtilities.invokeLater(this::revalidate);
    }

    private static <T> T Scelta(JTable t, List<T> l) {
        int r = t.getSelectedRow();
        return r < 0 || t.convertRowIndexToModel(r) >= l.size() ? null : l.get(t.convertRowIndexToModel(r));
    }

    private Posizione PosizioneScelta() {
        return Scelta(elenco, righe);
    }

    private Controllo ControlloScelto() {
        return Scelta(controlli, righeControlli);
    }

    // ------------------------------------------------------------------------------------------------ i prezzi

    /**
     * La valutazione in sottofondo: prima le posizioni aperte (prezzi di adesso, in memoria e mai nella cache), poi le chiuse (prezzi alla chiusura, che di
     * solito sono già nelle righe).
     */
    private void Valuta() {
        List<Posizione> da = new ArrayList<>(vista.Posizioni(true));
        da.addAll(vista.Posizioni(false));
        if (da.isEmpty()) return;
        Vista diAdesso = vista;
        long adesso = System.currentTimeMillis(), marcatore = PrezziIstantanei.MezzanotteDiOggi();
        List<Moneta> monete = Principale_PoolLiquidita.MoneteDelleAperte(da);
        SwingWorker<Void, Posizione> w = new SwingWorker<>() {
            @Override
            protected Void doInBackground() {
                PrezziIstantanei.Istantanea i = monete.isEmpty() ? null : FonteAdesso.apply(monete);
                for (Posizione p : da) {
                    if (isCancelled()) return null;
                    try {
                        //Orca: le commissioni dentro il ritirato delle posizioni già in archivio (lette dalla blockchain, solo a video)
                        Principale_PoolLiquidita.CommissioniOrcaDaCatena(p, CommissioniOrca::DaFirma);
                        Principale_PoolLiquidita.ValutaAdesso(p, FontePrezzi, i, marcatore, adesso);
                    } catch (RuntimeException ex) {
                        LoggerGC.ScriviErrore(ex);
                        p.Valutata = true;
                    }
                    publish(p);
                }
                return null;
            }

            @Override
            protected void process(List<Posizione> l) {
                if (diAdesso != vista || isCancelled()) return;
                for (Posizione p : l) AggiornaRiga(p);
                carte.Riempi(CARTE, GUI_PoolLiquidita_Pannello.this::Carta, c -> {
                    carta = c;
                    cartaScelta = true;
                    Aggiorna();
                });
                carte.Accendi(carta);
                if (l.contains(PosizioneScelta()) && PaginaDi().equals(APERTE)) MostraScelto();
            }

            @Override
            protected void done() {
                if (isCancelled() || diAdesso != vista) return;
                try {
                    get();
                } catch (InterruptedException | ExecutionException ex) {
                    LoggerGC.ScriviErrore(ex);
                }
                //le somme nelle intestazioni si calcolano una volta sola, quando i valori ci sono tutti
                Tabelle.Tabelle_getSommeColonne(elenco);
            }
        };
        valutazione = w;
        w.execute();
    }

    private void AggiornaRiga(Posizione p) {
        int r = righe.indexOf(p);
        if (r < 0 || r >= modello.getRowCount()) return;
        Object[] nuova = Riga(p);
        for (int c : new int[] {RIPRESO, OGGI, RISULTATO, PERCENTO, CONTRO}) modello.setValueAt(nuova[c], r, c);
    }

    // ------------------------------------------------------------------------------------------------ la riga scelta

    private static JLabel Piccola(String testo) {
        JLabel l = Testuale(MascheraUI.EtichettaPiccola(" "));
        l.setText(testo);
        l.setToolTipText(SchedaUI.Suggerimento(testo));
        return l;
    }

    private static Color Segno(BigDecimal b) {
        int s = b == null ? 0 : b.setScale(2, java.math.RoundingMode.HALF_UP).signum();
        return s == 0 ? null : s > 0 ? Principale_GiacenzeaData_Maschera.Verde() : Principale_GiacenzeaData_Maschera.Rosso();
    }

    /** Un conto da leggere dall'alto in basso, con l'ultima riga in evidenza sotto una linea. */
    private static JPanel InColonna(List<String[]> voci, List<Color> colori) {
        JPanel x = new JPanel(new Pila(4));
        x.setOpaque(false);
        for (int i = 0; i < voci.size(); i++) {
            boolean ultima = i == voci.size() - 1;
            JLabel n = Testuale(ultima ? Grande(" ", 0f) : new JLabel(" ")), v = ultima ? Grande(voci.get(i)[1], 0f) : new JLabel(voci.get(i)[1]);
            n.setText(voci.get(i)[0]);
            if (colori.get(i) != null) v.setForeground(colori.get(i));
            JPanel r = Bordo(8, 0);
            r.add(n, BorderLayout.CENTER);
            r.add(v, BorderLayout.EAST);
            if (ultima && i > 0) r.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, MascheraUI.ColoreBordo()), BorderFactory.createEmptyBorder(6, 0, 0, 0)));
            x.add(r);
        }
        return x;
    }

    /** Una barra lunga quanto la sua parte. Il valore è scritto sopra: la barra serve solo al colpo d'occhio. */
    private static final class Barra extends JComponent {
        private static final long serialVersionUID = 1L;
        private final double parte;
        private final Color colore;

        Barra(double parte, Color colore) {
            this.parte = Math.max(0, Math.min(1, parte));
            this.colore = colore;
            setPreferredSize(new Dimension(10, 12));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(Misto(MascheraUI.ColoreScheda(), MascheraUI.ColoreBordo(), 0.5));
            g.fillRoundRect(0, 1, getWidth(), 10, 6, 6);
            g.setColor(colore);
            g.fillRoundRect(0, 1, (int) Math.round(getWidth() * parte), 10, 6, 6);
            g.dispose();
        }
    }

    private static JPanel ConBarra(String nome, BigDecimal valore, double massimo, Color colore) {
        JPanel testi = Bordo(8, 0), x = Bordo(0, 3);
        testi.add(new JLabel(nome), BorderLayout.CENTER);
        testi.add(new JLabel(Euro(valore)), BorderLayout.EAST);
        x.add(testi, BorderLayout.NORTH);
        x.add(new Barra(massimo <= 0 ? 0 : valore.doubleValue() / massimo, colore), BorderLayout.CENTER);
        return x;
    }

    private void MostraScelto() {
        for (Riquadri r : new Riquadri[] {torna, segnando, togliendo}) r.Mostra(List.of());
        for (JPanel s : new JPanel[] {schedaConto, schedaConfronto, schedaAltre, schedaFisco}) s.setVisible(false);
        switch (PaginaDi()) {
            case APERTE -> Mostra(PosizioneScelta());
            case CONTROLLARE -> Mostra(ControlloScelto());
            default -> MostraToken();
        }
        revalidate();
        repaint();
        if (colonnaDestra != null) SwingUtilities.invokeLater(() -> colonnaDestra.getVerticalScrollBar().setValue(0));
    }

    private void Niente(String testo) {
        Metti(dentroScelto, 8, List.of(new JLabel(testo)));
    }

    private void Mostra(Posizione p) {
        if (p == null) {
            Niente("Con i filtri scelti non resta nessuna posizione.");
            return;
        }
        LocalDate oggi = LocalDate.now();
        BigDecimal r = p.Risultato();
        JLabel numero = Grande(r == null ? "n.d." : ConSegno(r), 8f);
        Color colore = Segno(r);
        if (colore != null) numero.setForeground(colore);
        String accanto = r != null ? Percento(p) + (Percento(p).isEmpty() ? "" : " in ") + Durata(p, oggi) : p.Aperta && !p.Valutata ? "lettura dei prezzi" : "risultato non calcolabile";
        JPanel stato = Pillola(Principale_PoolVista.Stato(vista, p));
        SchedaUI.TestaMoneta testa = new SchedaUI.TestaMoneta(stato, Titolo(NomeBreve(p)));
        testa.Mostra("", null, p.Tipo == Principale_PoolLiquidita.Tipo.NFT, null);
        List<JComponent> l = new ArrayList<>(List.of(stato, testa.pannello, Piccola(Famiglia(p) + ", " + vista.DoveTutti(p)),
                SezioniUI.Fila(FlowLayout.LEFT, 0, numero, javax.swing.Box.createHorizontalStrut(10), MascheraUI.EtichettaPiccola(accanto))));
        List<Controllo> suoi = Di(vista, p);
        Controllo primo = suoi.stream().filter(c -> c.azione() != Azione.GUARDA).findFirst().orElse(null);
        String testoVedi = "Vedi i movimenti", aiuto = "Apre Transazioni con i movimenti della posizione. Azzera tutti riporta com'era";
        if (primo != null) {
            PreparaSistema(primo, true);
            l.add(sistema);
            Secondario(vedi, testoVedi, "Occhio", aiuto);
        } else {
            Primario(vedi, testoVedi, "Occhio", aiuto);
        }
        l.add(vedi);
        if (Pagina() != null) {
            Secondario(browser, "Apri nel browser", "ApriLink", "Apre la pagina di questo token e del tuo wallet sull'explorer della rete");
            l.add(browser);
        }
        Metti(dentroScelto, 8, l);
        List<Fatto> fatti = new ArrayList<>();
        for (Controllo c : suoi) fatti.addAll(c.fatti());
        torna.Mostra(fatti);
        MostraConto(p);
        MostraConfronto(p);
        MostraAltre(p, oggi);
        MostraFisco(p);
    }

    private void MostraConto(Posizione p) {
        List<String[]> voci = new ArrayList<>();
        List<Color> colori = new ArrayList<>();
        List<Principale_PoolVista.Voce> conto = Conto(p);
        for (Principale_PoolVista.Voce v : conto) {
            voci.add(new String[] {v.nome(), v.importo() == null ? p.Aperta && !p.Valutata && !p.ValoriMancanti ? "in lettura" : "n.d." : ConSegno(v.importo())});
            colori.add(v == conto.get(conto.size() - 1) ? Segno(v.importo()) : null);
        }
        List<JComponent> l = new ArrayList<>(List.of(InColonna(voci, colori)));
        if (!NotaConto(p).isEmpty()) l.add(GUI_Dashboard.TestoACapo(NotaConto(p)));
        if (!Prezzi(p).isEmpty()) {
            JTextArea t = GUI_Dashboard.TestoACapo(Prezzi(p));
            t.setForeground(MascheraUI.ColoreSecondario());
            l.add(t);
        }
        Metti(dentroConto, 9, l);
        schedaConto.setVisible(true);
    }

    private void MostraConfronto(Posizione p) {
        schedaConfronto.setVisible(true);
        Confronto c = Confronto(p);
        if (c == null) {
            Metti(dentroConfronto, 9, List.of(GUI_Dashboard.TestoACapo(SenzaConfronto(vista, p))));
            return;
        }
        double massimo = c.pool().max(c.ferme()).doubleValue() * 1.02;
        Color blu = com.formdev.flatlaf.FlatLaf.isLafDark() ? new Color(0x3D7DCA) : new Color(0x1F6FC4);
        JTextArea esito = GUI_Dashboard.TestoACapo(c.Esito());
        esito.setFont(Grande("", 0f).getFont());
        if (Segno(c.differenza()) != null) esito.setForeground(Segno(c.differenza()));
        JTextArea quando = GUI_Dashboard.TestoACapo(QuandoConfronto(p));
        quando.setForeground(MascheraUI.ColoreSecondario());
        Metti(dentroConfronto, 9, List.of(ConBarra("Con la pool", c.pool(), massimo, blu), ConBarra("Tenendo ferme le monete versate", c.ferme(), massimo, Misto(MascheraUI.ColoreScheda(), MascheraUI.ColoreSecondario(), 0.35)), esito, quando));
    }

    private void MostraAltre(Posizione p, LocalDate oggi) {
        List<Posizione> l = vista.StessaPool(p);
        schedaAltre.setVisible(!l.isEmpty());
        if (l.isEmpty()) return;
        List<String[]> voci = new ArrayList<>();
        List<Color> colori = new ArrayList<>();
        for (Posizione x : l) {
            voci.add(new String[] {Giorno(x.Apertura) + ", " + Durata(x, oggi) + (x == p ? " (questa)" : ""), x.Risultato() == null ? "n.d." : ConSegno(x.Risultato())});
            colori.add(Segno(x.Risultato()));
        }
        BigDecimal t = Somma(l, Posizione::Risultato);
        long senza = l.stream().filter(x -> x.Risultato() == null).count();
        voci.add(new String[] {l.size() + " volte" + (senza == 0 ? " in tutto" : ", " + senza + " senza risultato"), senza == l.size() ? "n.d." : ConSegno(t)});
        colori.add(senza == l.size() ? null : Segno(t));
        Metti(dentroAltre, 9, List.of(InColonna(voci, colori)));
    }

    private void MostraFisco(Posizione p) {
        schedaFisco.setVisible(true);
        List<JComponent> l = new ArrayList<>();
        TreeMap<String, BigDecimal> anni = Plusvalenze(p);
        if (!anni.isEmpty()) {
            List<String[]> voci = new ArrayList<>();
            List<Color> colori = new ArrayList<>();
            if (anni.size() > 1) {
                anni.forEach((a, b) -> {
                    voci.add(new String[] {"Nel " + a, ConSegno(b)});
                    colori.add(null);
                });
            }
            voci.add(new String[] {anni.size() == 1 ? "Plusvalenza del " + anni.firstKey() : "Plusvalenza", ConSegno(p.Plusvalenze)});
            colori.add(Segno(p.Plusvalenze));
            l.add(InColonna(voci, colori));
        }
        l.add(GUI_Dashboard.TestoACapo(SpiegaPlusvalenza(vista, p)));
        Metti(dentroFisco, 9, l);
    }

    private void Mostra(Controllo c) {
        List<Object[]> l = new ArrayList<>();
        String[] v = c == null ? null : Principale.MappaCryptoWallet.get(c.problema().Id());
        if (v != null) l.add(new Object[] {v[1], v[5], vista.nomi().getOrDefault(Principale_PoolLiquidita.T(v[3]), v[3]), Gamba(v, 8), Gamba(v, 11), Principale_PoolLiquidita.Num(v[15]) == null ? null : Principale_PoolLiquidita.Num(v[15]).abs(), v[0]});
        Metti(movimento, l);
        AdattaScorrimento(movimento, scorriMovimento, ALTEZZA_INTESTAZIONE);
        if (c == null) {
            Niente("Con i filtri scelti non resta niente da controllare.");
            return;
        }
        Posizione p = c.problema().Posizione();
        List<JComponent> x = new ArrayList<>(List.of(Pillola(new StatoAnno(c.problema().Avviso() ? "Solo da sapere" : "Da sistemare", c.problema().Avviso() ? Colore.GRIGIO : Colore.ARANCIO, "")), Titolo(c.che()),
                Piccola((p == null ? NomeToken(c.problema().Pool()) : p.Nome) + ", " + Giorno(c.problema().Data()))));
        PreparaSistema(c, true);
        x.add(sistema);
        if (p != null) {
            Secondario(allaPosizione, "Vai alla posizione", "Tabella", "Mostra la posizione con la sua storia");
            x.add(allaPosizione);
        }
        Metti(dentroScelto, 8, x);
        torna.Mostra(c.fatti());
    }

    private static String Gamba(String[] v, int c) {
        BigDecimal q = Principale_PoolLiquidita.Num(v[c + 2]);
        return v[c].isBlank() || q == null ? "" : Principale_PrestitiVista.QtaBreve(q.abs(), NomeToken(v[c]));
    }

    /** Il pulsante che porta dove si sistema il problema. */
    private void PreparaSistema(Controllo c, boolean primario) {
        String testo = switch (c.azione()) {
            case CLASSIFICA -> "Classifica il movimento";
            case SCRIVI_PREZZO -> "Scrivi il prezzo che manca";
            default -> "Vedi il movimento";
        }, icona = c.azione() == Azione.CLASSIFICA ? "Classifica" : c.azione() == Azione.SCRIVI_PREZZO ? "Prezzo" : "Dettagli";
        String aiuto = switch (c.azione()) {
            case CLASSIFICA -> "Apre la classificazione di questo movimento";
            case SCRIVI_PREZZO -> "Apre la scelta del prezzo del movimento. Il prezzo resta nel movimento e può cambiare le plusvalenze";
            default -> "Apre il dettaglio del movimento";
        };
        if (primario) Primario(sistema, testo, icona, aiuto);
        else Secondario(sistema, testo, icona, aiuto);
    }

    private void MostraToken() {
        TokenVisto t = righeToken.stream().filter(x -> x.Chiave().equals(tokenScelto)).findFirst().orElse(null);
        AltroToken a = t != null ? null : righeAltri.stream().filter(x -> x.chiave().equals(tokenScelto)).findFirst().orElse(null);
        if (t == null && a == null) {
            Niente(righeToken.isEmpty() && righeAltri.isEmpty() ? "Nessun token." : "Scegli un token.");
            return;
        }
        String simbolo = t != null ? t.Simbolo() : a.simbolo(), nome = t != null ? t.NomeEsteso() : a.nome(), rete = Rete(t != null ? t.Rete() : a.rete()), chiave = tokenScelto;
        boolean pool = t != null && t.Pool(), mano = t != null && t.AMano();
        JToggleButton[] b = {new JToggleButton("Decide il programma", !mano), new JToggleButton("È di una pool", mano && pool), new JToggleButton("Non lo è", mano && !pool)};
        b[0].setToolTipText("Valgono le regole che riconoscono i token dal nome");
        b[1].setToolTipText("La tua scelta vince sulle regole");
        b[2].setToolTipText("La tua scelta vince sulle regole");
        JPanel scelte = Selettore(b, i -> Scegli(chiave, i == 0 ? null : i == 1 ? TokenPool.SI : TokenPool.NO, simbolo));
        String sotto = nome.isEmpty() ? rete : rete.isEmpty() ? nome : nome + ", " + rete;
        List<JComponent> l = new ArrayList<>(List.of(Pillola(t == null ? new StatoAnno("Non riconosciuto", Colore.GRIGIO, "") : StatoToken(pool)), Titolo(TokenPool.SimboloBase(simbolo)), Piccola(sotto.isEmpty() ? " " : sotto), scelte));
        if (Pagina() != null) {
            Secondario(browser, "Apri nel browser", "ApriLink", "Apre la pagina di questo token e del tuo wallet sull'explorer della rete");
            l.add(browser);
        }
        Metti(dentroScelto, 9, l);
        //l'effetto si calcola con lo stesso quadro del programma, senza scrivere niente: circa un decimo di secondo, una volta per token
        (pool ? togliendo : segnando).Mostra(Fatti(prove.computeIfAbsent(chiave, k -> Prova(vista.quadro(), k, pool ? TokenPool.NO : TokenPool.SI))));
    }

    // ------------------------------------------------------------------------------------------------ azioni

    private static LocalDate Del(String data) {
        return LocalDate.parse(data.substring(0, 10));
    }

    private void Vedi() {
        Posizione p = PosizioneScelta();
        if (p == null) return;
        String moneta = TokenDeiMovimenti(p), wallet = p.Wallet.size() == 1 ? p.Wallet.iterator().next() : null;
        String[] v = p.Tipo == Tipo.INTERNA ? Principale.MappaCryptoWallet.get(p.PrimoId) : null;
        String sotto = v == null ? null : v[4];
        azioni.ApriMovimenti(wallet, sotto, moneta, Del(p.Apertura), p.Aperta ? LocalDate.now() : Del(p.Chiusura));
    }

    private void Sistema() {
        Controllo c = PaginaDi().equals(CONTROLLARE) ? ControlloScelto() : PosizioneScelta() == null ? null : Di(vista, PosizioneScelta()).stream().filter(x -> x.azione() != Azione.GUARDA).findFirst().orElse(null);
        if (c == null) return;
        switch (c.azione()) {
            case CLASSIFICA -> azioni.Classifica(c.problema().Id());
            case SCRIVI_PREZZO -> azioni.ScriviPrezzo(c.problema().Id());
            default -> azioni.Dettaglio(c.problema().Id());
        }
    }

    private void Scegli(String chiave, String scelta, String simbolo) {
        if (scelta == null) DatabaseH2.Pers_TokenPool_Cancella(chiave);
        else DatabaseH2.Pers_TokenPool_Scrivi(chiave, scelta, simbolo);
        Ricarica();
    }

    /** Mostra una posizione, togliendo i filtri che la nasconderebbero. */
    void MostraPosizione(Posizione p) {
        carta = p.Aperta ? APERTE : CHIUSE;
        cartaScelta = true;
        posizioneScelta = p.Chiave();
        anno = dove = tipo = "";
        riempimento = true;
        try {
            tipoCombo.setSelectedIndex(0);
            cerca.setText("");
        } finally {
            riempimento = false;
        }
        Aggiorna();
    }

    /** La pagina dell'explorer con il token e il wallet della riga scelta, {@code null} se non si sa quale aprire. */
    private String Pagina() {
        String indirizzo, rete, wallet;
        if (PaginaDi().equals(APERTE)) {
            Posizione p = PosizioneScelta();
            if (p == null) return null;
            indirizzo = p.Address.isEmpty() ? TokenPool.IndirizzoNelSimbolo(p.Token) : p.Address;
            rete = p.Rete;
            wallet = p.Wallet.stream().filter(w -> w.endsWith("(" + p.Rete + ")")).findFirst().orElse("");
        } else if (carta.equals(TOKEN)) {
            TokenVisto t = righeToken.stream().filter(x -> x.Chiave().equals(tokenScelto)).findFirst().orElse(null);
            AltroToken a = t != null ? null : righeAltri.stream().filter(x -> x.chiave().equals(tokenScelto)).findFirst().orElse(null);
            if (t == null && a == null) return null;
            indirizzo = t != null ? t.Address() : a.indirizzo();
            rete = t != null ? t.Rete() : a.rete();
            String fine = "(" + rete + ")", cercato = indirizzo;
            wallet = "";
            for (String[] v : Principale.MappaCryptoWallet.values()) {
                if (v.length > 28 && v[3] != null && v[3].endsWith(fine) && (cercato.equalsIgnoreCase(v[26]) || cercato.equalsIgnoreCase(v[28]))) wallet = v[3];
            }
        } else {
            return null;
        }
        if (indirizzo.isEmpty() || rete.isEmpty() || wallet.isEmpty()) return null;
        return Funzioni_WalletDeFi.UrlMovimentiWallet(wallet.substring(0, wallet.lastIndexOf('(')).trim(), indirizzo, rete);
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
        return PaginaDi().equals(APERTE) ? elenco : carta.equals(CONTROLLARE) ? controlli : token;
    }

    /** Per i test e le prove: tutte le tabelle della scheda. */
    List<JTable> TutteLeTabelle() {
        return List.of(elenco, storia, controlli, movimento, token, altri);
    }

    /** Per i test e le prove: la vista dell'ultima lettura. */
    Vista LaVista() {
        return vista;
    }

    /** Per i test e le prove: la valutazione in corso o finita, {@code null} se non è mai partita. */
    SwingWorker<Void, Posizione> LaValutazione() {
        return valutazione;
    }

    /** Per i test e le prove: la ricerca e i due menu. */
    JTextField Ricerca() {
        return cerca;
    }

    JComboBox<?> MenuDove() {
        return doveCombo;
    }

    JComboBox<?> MenuTipo() {
        return tipoCombo;
    }
}
