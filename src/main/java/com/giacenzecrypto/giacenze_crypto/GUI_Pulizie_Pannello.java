package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.PulizieUI.*;
import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import com.giacenzecrypto.giacenze_crypto.ContoCryptoCom.Quale;
import com.giacenzecrypto.giacenze_crypto.Principale_GruppiVista.Wallet;
import com.giacenzecrypto.giacenze_crypto.Principale_PulizieVista.Compattabile;
import com.giacenzecrypto.giacenze_crypto.Principale_PulizieVista.DaSistemare;
import com.giacenzecrypto.giacenze_crypto.Principale_PulizieVista.Effetto;
import com.giacenzecrypto.giacenze_crypto.Principale_PulizieVista.Genere;
import com.giacenzecrypto.giacenze_crypto.Principale_PulizieVista.Mancante;
import com.giacenzecrypto.giacenze_crypto.Principale_PulizieVista.Periodo;
import com.giacenzecrypto.giacenze_crypto.Principale_PulizieVista.Peso;
import com.giacenzecrypto.giacenze_crypto.Principale_PulizieVista.Riga;
import com.giacenzecrypto.giacenze_crypto.Principale_RT_Vista.StatoAnno;
import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Fatto;
import com.giacenzecrypto.giacenze_crypto.SezioniUI.Colore;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JToggleButton;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

/**
 * La pagina <i>Pulizie</i> di Opzioni, scritta a mano (27/12/2026): che cosa c'è nell'archivio e che cosa si può togliere, con quello che cambia prima di farlo. Quattro riquadri in alto fanno da
 * viste. Testi e regole sono in {@link Principale_PulizieVista}.
 *
 * <p>Regole da non rompere:</p>
 * <ul>
 * <li>I movimenti si tolgono solo in memoria: li rende definitivi il Salva di Transazioni. Le righe dei conti Crypto.com si scrivono subito ({@link PuliziaCryptoCom}).</li>
 * <li>Se il backup chiesto non riesce non si elimina niente.</li>
 * <li>Le righe scelte si ritrovano con il loro nome, mai per indice. Un wallet non si sceglie mai da solo: accanto c'è il pulsante che lo elimina.</li>
 * </ul>
 */
final class GUI_Pulizie_Pannello extends JPanel implements Principale_Menu.ConOpzioni {

    private static final long serialVersionUID = 1L;

    /** Quello che la pagina chiede alla finestra principale. */
    interface Azioni {
        /** Dei movimenti non ci sono più: si rifanno i calcoli e le tabelle. */
        void MovimentiCambiati();

        /** Una modifica che non tocca i calcoli: basta accendere il Salva. */
        void DaSalvare();

        void Salva();

        void Annulla();

        /** Chiede un elenco CSV, mostra i movimenti che corrispondono ed elimina quelli confermati. */
        void EliminaDaElenco();

        ContoCryptoCom Conto(Quale quale);

        /** Il file di un conto Crypto.com è cambiato. @param giacenza anche la giacenza iniziale, che va riscritta */
        void ContoCambiato(boolean giacenza);

        /** Transazioni con i soli movimenti di un wallet, {@code null} per tutti, in un periodo. */
        void VediMovimenti(String wallet, LocalDate dal, LocalDate al);

        void Apri(Principale_Menu.Voce pagina);

        /** Il menu del tasto destro delle tabelle. */
        void Menu(JTable tabella, MouseEvent e);
    }

    enum Vista { MOVIMENTI, CRYPTO_COM, DA_SISTEMARE, SPAZIO }

    private static final int W_NOME = 0, W_MOVIMENTI = 1, W_NEL = 2, W_PRIMO = 3, W_ULTIMO = 4, W_CHIAVE = 5;
    private static final int C_NOME = 0, C_RIGHE = 1, C_NEL = 2, C_PRIMA = 3, C_ULTIMA = 4, C_CHIAVE = 5;
    private static final int S_NOME = 0, S_QUANTI = 1, S_STATO = 2, S_EFFETTO = 3, S_CHIAVE = 4;
    /** La riga dei tipi di movimento scelti dall'utente, fra i conti Crypto.com. */
    private static final String TIPI = "TIPI";

    private final transient Azioni azioni;
    private final JButton annulla = SezioniUI.Bottone("Annulla", "Annulla", "Toglie tutte le modifiche non salvate ai movimenti"), salva = SezioniUI.Bottone("Salva", "Salva", "Rende definitivo quello che hai tolto");
    private final transient Striscia striscia = new Striscia(Colore.BLU, annulla, salva);
    private final CarteAnni carte = new CarteAnni(this, 150);
    private final CardLayout carteCentro = new CardLayout();
    private final JPanel centro = new JPanel(carteCentro), destra = new JPanel(new Pila(10)), elencoSpazio = new JPanel(new Pila(10));
    private final SceltaPeriodo sceltaMovimenti = new SceltaPeriodo(p -> {
        periodo = p;
        RiempiWallet();
    }), sceltaConti = new SceltaPeriodo(p -> {
        periodoConti = p;
        RiempiConti();
    });
    private final JLabel titoloDettaglio = Testuale(Grande(" ", 1f));
    private final CardLayout carteDettaglio = new CardLayout();
    private final JPanel dettaglio = new JPanel(carteDettaglio);
    private JScrollPane colonnaDestra;

    private final DefaultTableModel modelloWallet = Modello(new Class<?>[] {Object.class, Integer.class, Integer.class, Object.class, Object.class, Object.class},
            "Wallet", "Movimenti", "Nel periodo", "Primo", "Ultimo", "Chiave");
    private final DefaultTableModel modelloConti = Modello(new Class<?>[] {Object.class, Integer.class, Integer.class, Object.class, Object.class, Object.class}, "Che cosa", "Righe", "Nel periodo", "Prima", "Ultima", "Chiave");
    private final DefaultTableModel modelloSistemare = Modello(new Class<?>[] {Object.class, Integer.class, Object.class, Object.class, Object.class}, "Che cosa", "Quanti", "", "Effetto", "Chiave");
    private final DefaultTableModel modelloBonus = Modello(new Class<?>[] {Object.class, Object.class, Object.class, Object.class, Object.class, Object.class}, "Data", "Moneta", "Quantità", "Valore", "Si toglie", "Resta");
    private final DefaultTableModel modelloFee = Modello(new Class<?>[] {Object.class, Object.class, Object.class, Object.class, Object.class}, "Data", "Wallet", "Moneta", "Quantità", "Valore");
    private final DefaultTableModel modelloPrezzi = Modello(new Class<?>[] {Object.class, Object.class, Integer.class, Object.class, Object.class, Integer.class}, "Moneta", "Rete", "Volte", "Dal", "Al", "Chiave");
    private final JTable tabellaWallet = new JTable(modelloWallet), tabellaConti = new JTable(modelloConti), tabellaSistemare = new JTable(modelloSistemare), tabellaBonus = new JTable(modelloBonus),
            tabellaFee = new JTable(modelloFee), tabellaPrezzi = new JTable(modelloPrezzi);
    //Un sorter solo per tutta la vita di ogni tabella
    private final transient Map<JTable, TableRowSorter<DefaultTableModel>> ordini = new HashMap<>();
    private final Map<JTable, JScrollPane> scorri = new HashMap<>();

    private final JPanel dentroScelto = Bordo(0, 0), dentroEffetto = Bordo(0, 0);
    private final JPanel schedaScelto = Riquadro(dentroScelto, 12), schedaEffetto = MascheraUI.Scheda("Che cosa cambia", dentroEffetto, null);
    private final OpzioniUI.Scheda schedaPerche = new OpzioniUI.Scheda("Perché ci sono"), schedaCopie = new OpzioniUI.Scheda("Copie dei movimenti"), schedaSpazio = new OpzioniUI.Scheda(null), schedaElenco = new OpzioniUI.Scheda("Da un elenco");
    private final JCheckBox primaBackup = Casella("Fai prima un backup", true), primaSalva = Casella("", true);

    private transient List<Riga> righe = List.of();
    private transient DaSistemare sistemare = new DaSistemare(List.of(), new Principale_CommissioniCollegate.Esito(), List.of(), List.of());
    private transient List<Peso> pesi;
    private transient List<String> presentati = List.of();
    private transient Periodo periodo = Periodo.TUTTO, periodoConti = Periodo.TUTTO;
    private Vista vista = Vista.MOVIMENTI;
    private transient Set<String> walletScelti = Set.of();
    private String contoScelto = Quale.CARTA.name(), genereScelto = Genere.BONUS.name();
    private boolean riempimento, eliminato;
    private transient SwingWorker<List<Peso>, Void> conta;

    /** Le prove già fatte, buone finché un ricalcolo non cambia i movimenti. */
    private final transient Map<String, Effetto> prove = new HashMap<>();
    private long passata = -1;
    /** Muovendosi con le frecce non si prova ogni riga. */
    private final Timer aspetta = new Timer(180, e -> MostraEffetto(false));

    GUI_Pulizie_Pannello(Azioni azioni) {
        this.azioni = azioni;
        aspetta.setRepeats(false);
        PreparaTabelle();
        setLayout(new BorderLayout(0, 10));
        setBorder(BorderFactory.createEmptyBorder(14, 18, 12, 18));
        schedaElenco.Mostra(9, List.of(OpzioniUI.Spento("Un file CSV con gli ID dei movimenti, o con i valori di qualche campo.\nPrima di eliminarli vedi quali sono."),
                OpzioniUI.Pulsante("Elimina da un elenco CSV", "Cestino", false, this::EliminaDaElenco)));
        annulla.addActionListener(e -> {
            azioni.Annulla();
            ChiudiStriscia();
            Rileggi();
        });
        salva.addActionListener(e -> {
            azioni.Salva();
            ChiudiStriscia();
            Rileggi();
        });
        JPanel alto = new JPanel(new Pila(10));
        alto.setOpaque(false);
        for (JComponent x : new JComponent[] {Testata(), striscia, carte}) alto.add(x);
        add(alto, BorderLayout.NORTH);
        add(Centro(), BorderLayout.CENTER);
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                Larghezze();
            }
        });
        Icone.AdattaIconeAlTema(this);
    }

    // ------------------------------------------------------------------------------------------------ costruzione

    private JPanel Testata() {
        JLabel piccola = Testuale(MascheraUI.EtichettaPiccola("Che cosa c'è nell'archivio, e che cosa puoi togliere. Prima di togliere vedi che cosa cambia."));
        piccola.setMinimumSize(new Dimension(150, piccola.getPreferredSize().height));
        JPanel titoli = Bordo(0, 2);
        titoli.add(Grande("Pulizie", 6f), BorderLayout.NORTH);
        titoli.add(piccola, BorderLayout.CENTER);
        JButton backup = SezioniUI.Bottone("Vai ai backup", "Salva", null), guida = SezioniUI.Bottone("Guida", "Libro", null);
        backup.addActionListener(e -> azioni.Apri(Principale_Menu.Voce.BACKUP));
        guida.addActionListener(e -> DocumentiAiuto.Apri(DocumentiAiuto.PULIZIE_BACKUP, switch (vista) {
            case MOVIMENTI -> "togliere-movimenti";
            case CRYPTO_COM -> "righe-crypto-com";
            case DA_SISTEMARE -> "da-sistemare";
            case SPAZIO -> "spazio-su-disco";
        }));
        JPanel t = Bordo(12, 0);
        t.add(titoli, BorderLayout.CENTER);
        t.add(Fila(8, Piatto(backup, "Vai ai backup", "Apre Backup e ripristino"), Piatto(guida, "Guida", "Apre il manuale di questa pagina")), BorderLayout.EAST);
        return t;
    }

    private JPanel Centro() {
        JPanel movimenti = Bordo(0, 10), conti = Bordo(0, 10), sotto = Bordo(0, 6), sistema = Bordo(0, 12);
        movimenti.add(sceltaMovimenti, BorderLayout.NORTH);
        movimenti.add(scorri.get(tabellaWallet), BorderLayout.CENTER);
        movimenti.add(new DueEstremi(SezioniUI.Fila(FlowLayout.LEFT, 0, MascheraUI.EtichettaPiccola("Con Ctrl o Maiusc ne scegli più di uno.")),
                SezioniUI.Leggero("Scegli tutti i wallet", "Scegli", null, tabellaWallet::selectAll)), BorderLayout.SOUTH);
        conti.add(sceltaConti, BorderLayout.NORTH);
        conti.add(scorri.get(tabellaConti), BorderLayout.CENTER);
        dettaglio.setOpaque(false);
        dettaglio.add(scorri.get(tabellaBonus), Genere.BONUS.name());
        dettaglio.add(scorri.get(tabellaFee), Genere.COMMISSIONI.name());
        dettaglio.add(scorri.get(tabellaPrezzi), Genere.PREZZI.name());
        sotto.add(titoloDettaglio, BorderLayout.NORTH);
        sotto.add(dettaglio, BorderLayout.CENTER);
        JScrollPane tre = scorri.get(tabellaSistemare);
        tre.setPreferredSize(new Dimension(100, INTESTAZIONE + 3 * tabellaSistemare.getRowHeight() + 3));
        sistema.add(tre, BorderLayout.NORTH);
        sistema.add(sotto, BorderLayout.CENTER);
        elencoSpazio.setOpaque(false);
        centro.setOpaque(false);
        centro.add(movimenti, Vista.MOVIMENTI.name());
        centro.add(conti, Vista.CRYPTO_COM.name());
        centro.add(sistema, Vista.DA_SISTEMARE.name());
        centro.add(ImportUI.Scorri(elencoSpazio), Vista.SPAZIO.name());
        destra.setOpaque(false);
        colonnaDestra = ColonnaDestra(this, destra);
        JPanel pieno = Bordo(14, 0);
        pieno.add(centro, BorderLayout.CENTER);
        pieno.add(colonnaDestra, BorderLayout.EAST);
        return pieno;
    }

    private void Tabella(JTable t, DefaultTableModel m, String nome, int[] nascoste, String... aiuti) {
        TableRowSorter<DefaultTableModel> o = new TableRowSorter<>(m);
        JScrollPane s = new JScrollPane(t);
        ordini.put(t, o);
        scorri.put(t, s);
        Prepara(t, "Pulizie_" + nome, o, s, nascoste, aiuti);
        t.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                //il menu parla della riga sotto il mouse
                int r = t.rowAtPoint(e.getPoint());
                if (SwingUtilities.isRightMouseButton(e) && r >= 0 && !t.isRowSelected(r)) t.setRowSelectionInterval(r, r);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                azioni.Menu(t, e);
            }
        });
    }

    private void PreparaTabelle() {
        tabellaWallet.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        tabellaConti.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabellaSistemare.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabellaPrezzi.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        Tabella(tabellaWallet, modelloWallet, "Wallet", new int[] {W_CHIAVE}, "L'exchange, o l'indirizzo accorciato con la sua rete", "Quanti in tutto", "Quanti nel periodo scelto qui sopra", null, null, null);
        ColonnaDi(tabellaWallet, W_NOME).setCellRenderer(new Cella(Colonne.TESTO) {
            @Override
            String Suggerimento(JTable t, Object valore, int r, String testo) {
                return String.valueOf(t.getModel().getValueAt(r, W_CHIAVE));
            }
        });
        Tabella(tabellaConti, modelloConti, "Conti", new int[] {C_CHIAVE}, null, "Quante in tutto", "Quante nel periodo scelto qui sopra", null, null, null);
        Tabella(tabellaSistemare, modelloSistemare, "DaSistemare", new int[] {S_CHIAVE}, (String) null, null, null, null, null);
        ColonnaDi(tabellaSistemare, S_STATO).setCellRenderer(new ColonnaPastiglie() {
            @Override
            StatoAnno Stato(JTable t, int r) {
                Genere g = Genere.valueOf(String.valueOf(t.getModel().getValueAt(r, S_CHIAVE)));
                return sistemare.Quanti(g) == 0 ? new StatoAnno("A posto", Colore.VERDE, "") : new StatoAnno(g.Stato(), g.colore, "");
            }
        });
        Tabella(tabellaBonus, modelloBonus, "Bonus", new int[0], (String) null, null, null, null, null, null);
        Tabella(tabellaFee, modelloFee, "Commissioni", new int[0], (String) null, null, null, null, null);
        Tabella(tabellaPrezzi, modelloPrezzi, "Prezzi", new int[] {5}, null, null, "Per quante date e ore il prezzo non si è trovato", null, null, null);
        for (int[] c : new int[][] {{0, 2}, {0, 3}, {1, 3}, {1, 4}}) ColonnaDi(c[0] == 0 ? tabellaBonus : tabellaFee, c[1]).setCellRenderer(new Cella(c[0] == 0 && c[1] == 2 || c[0] == 1 && c[1] == 3 ? Colonne.QUANTITA : Colonne.EURO));
        Larghezze();

        tabellaWallet.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || riempimento) return;
            walletScelti = Scelte(tabellaWallet, W_CHIAVE);
            Destra();
        });
        tabellaConti.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || riempimento || tabellaConti.getSelectedRow() < 0) return;
            contoScelto = Scelte(tabellaConti, C_CHIAVE).iterator().next();
            Destra();
        });
        tabellaSistemare.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || riempimento || tabellaSistemare.getSelectedRow() < 0) return;
            genereScelto = Scelte(tabellaSistemare, S_CHIAVE).iterator().next();
            RiempiDettaglio();
            Destra();
        });
        tabellaPrezzi.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !riempimento) Destra();
        });
    }

    private void Larghezze() {
        Colonna(tabellaWallet, W_NOME, "Wallet", 150, 320, null);
        Colonna(tabellaWallet, W_MOVIMENTI, "Movimenti", 78, 100, null);
        Colonna(tabellaWallet, W_NEL, periodo.Colonna(), 78, 100, null);
        Colonna(tabellaWallet, W_PRIMO, "Primo", 84, 110, null);
        Colonna(tabellaWallet, W_ULTIMO, "Ultimo", 84, 110, null);
        if (periodo.Tutto()) Nascondi(tabellaWallet, W_NEL);
        Colonna(tabellaConti, C_NOME, "Che cosa", 170, 280, null);
        Colonna(tabellaConti, C_RIGHE, "Righe", 70, 100, null);
        Colonna(tabellaConti, C_NEL, periodoConti.Colonna(), 78, 100, null);
        Colonna(tabellaConti, C_PRIMA, "Prima", 84, 110, null);
        Colonna(tabellaConti, C_ULTIMA, "Ultima", 84, 110, null);
        if (periodoConti.Tutto()) Nascondi(tabellaConti, C_NEL);
        Colonna(tabellaSistemare, S_NOME, "Che cosa", 190, 270, null);
        Colonna(tabellaSistemare, S_QUANTI, "Quanti", 60, 70, null);
        Colonna(tabellaSistemare, S_STATO, "", 126, 140, null);
        Colonna(tabellaSistemare, S_EFFETTO, "Effetto", 150, 260, null);
        Colonna(tabellaBonus, 0, "Data", 118, 130, null);
        Colonna(tabellaFee, 0, "Data", 118, 130, null);
        Colonna(tabellaPrezzi, 0, "Moneta", 120, 260, null);
        scorri.forEach((t, s) -> {
            AdattaScorrimento(t, s, INTESTAZIONE);
            //un titolo cambiato da solo non si ridisegna
            t.getTableHeader().repaint();
        });
    }

    /** Gli anni come pulsanti e due date. Due date vuote vogliono dire tutto, una sola vuota nessun limite da quella parte. */
    private static final class SceltaPeriodo extends JPanel {
        private static final long serialVersionUID = 1L;
        private final transient Consumer<Periodo> scelto;
        final SelettoreData dal = new SelettoreData(), al = new SelettoreData();
        private final JPanel anni = Bordo(0, 0);
        private transient List<Integer> elenco;
        private JToggleButton[] voci = new JToggleButton[0];
        private boolean scrivo;

        SceltaPeriodo(Consumer<Periodo> scelto) {
            super(new BorderLayout());
            setOpaque(false);
            this.scelto = scelto;
            for (SelettoreData s : List.of(dal, al)) {
                s.setPreferredSize(new Dimension(128, 30));
                s.addPropertyChangeListener("date", e -> {
                    if (!scrivo) Digitato();
                });
            }
            add(new DueEstremi(anni, SezioniUI.Fila(FlowLayout.RIGHT, 6, MascheraUI.EtichettaPiccola("Dal"), dal, MascheraUI.EtichettaPiccola("al"), al)), BorderLayout.CENTER);
        }

        private static LocalDate Giorno(SelettoreData s) {
            return s.getDate() == null ? null : s.getDate().toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
        }

        private void Digitato() {
            Periodo p = new Periodo(Giorno(dal), Giorno(al));
            Accendi(p);
            scelto.accept(p);
        }

        /** @param nuovi con almeno una riga, dal più vecchio */
        void Anni(List<Integer> nuovi, Periodo p) {
            if (!nuovi.equals(elenco)) {
                elenco = nuovi;
                voci = new JToggleButton[nuovi.size() + 1];
                voci[0] = new JToggleButton("Tutto");
                for (int i = 0; i < nuovi.size(); i++) voci[i + 1] = new JToggleButton(String.valueOf(nuovi.get(i)));
                anni.removeAll();
                anni.add(Selettore(voci, i -> Scrivi(i == 0 ? Periodo.TUTTO : Periodo.Anno(elenco.get(i - 1)))), BorderLayout.CENTER);
                revalidate();
            }
            Accendi(p);
        }

        void Scrivi(Periodo p) {
            scrivo = true;
            try {
                dal.setDate(p.dal() == null ? null : java.sql.Date.valueOf(p.dal()));
                al.setDate(p.al() == null ? null : java.sql.Date.valueOf(p.al()));
            } finally {
                scrivo = false;
            }
            Accendi(p);
            scelto.accept(p);
        }

        private void Accendi(Periodo p) {
            int quale = p.Tutto() ? 0 : elenco == null ? -1 : elenco.indexOf(p.DiAnno()) + 1;
            if (voci.length == 0) return;
            if (quale > 0 || p.Tutto()) voci[quale].setSelected(true);
            else ((javax.swing.DefaultButtonModel) voci[0].getModel()).getGroup().clearSelection();
        }
    }

    // ------------------------------------------------------------------------------------------------ riempimento

    /** Rilegge tutto. Da chiamare quando la pagina si apre. */
    void Aggiorna() {
        java.util.Collection<Dichiarazioni.Dichiarazione> archivio = OpzioniUI.Archivio();
        Set<String> anni = new LinkedHashSet<>(Principale_GruppiVista.Presentati(archivio, Dichiarazioni.Famiglia.RW));
        anni.addAll(Principale_GruppiVista.Presentati(archivio, Dichiarazioni.Famiglia.RT));
        presentati = anni.stream().sorted().toList();
        SalvatoAltrove();
        Rileggi();
        ContaSpazio();
    }

    /** Salvando o annullando da un'altra parte la striscia non dice più niente di vero. */
    void SalvatoAltrove() {
        if (eliminato && MovimentiDaSalvare.Confronta(Principale.MappaCryptoWallet.values()).Nessuna()) ChiudiStriscia();
    }

    private void Rileggi() {
        java.util.Collection<String[]> m = Principale.MappaCryptoWallet.values();
        sceltaMovimenti.Anni(Principale_PulizieVista.Anni(m.stream().map(v -> v[1]).toList()), periodo);
        List<String> date = new ArrayList<>();
        for (Quale q : Quale.values()) for (ContoCryptoCom.Riga r : azioni.Conto(q).Righe()) date.add(r.istante());
        sceltaConti.Anni(Principale_PulizieVista.Anni(date), periodoConti);
        sistemare = Principale_PulizieVista.DaSistemare();
        riempimento = true;
        try {
            RiempiWallet();
            RiempiConti();
            RiempiSistemare();
        } finally {
            riempimento = false;
        }
        RiempiDettaglio();
        Riquadri();
        MostraSpazio();
        Vai(vista);
    }

    private void Riempi(JTable t, Runnable righe) {
        boolean era = riempimento;
        riempimento = true;
        try {
            GUI_CoperturaRapporti.Riempi(ordini.get(t), (DefaultTableModel) t.getModel(), righe);
        } finally {
            riempimento = era;
        }
    }

    private static String Data(String iso) {
        return FunzioniDate.DataItaliana(Giorno(iso));
    }

    /** Nel modello le date restano così, o si ordinerebbero per giorno del mese: a video le gira la cella. */
    private static String Giorno(String iso) {
        return iso == null || iso.length() < 10 ? "" : iso.substring(0, 10);
    }

    private void RiempiWallet() {
        righe = Principale_PulizieVista.Wallet(Principale.MappaCryptoWallet.values(), periodo);
        Riempi(tabellaWallet, () -> {
            for (Riga r : righe) {
                Wallet w = r.wallet();
                modelloWallet.addRow(new Object[] {Nome(w), w.movimenti(), r.nel(), Giorno(w.primo()), Giorno(w.ultimo()), w.nome()});
            }
        });
        boolean era = riempimento;
        riempimento = true;
        Riseleziona(tabellaWallet, W_CHIAVE, walletScelti, false);
        riempimento = era;
        walletScelti = Scelte(tabellaWallet, W_CHIAVE);
        Larghezze();
        if (!riempimento) Destra();
    }

    private void RiempiConti() {
        Riempi(tabellaConti, () -> {
            for (Quale q : Quale.values()) {
                List<ContoCryptoCom.Riga> l = azioni.Conto(q).Righe();
                modelloConti.addRow(new Object[] {q.nome, l.size(), (int) l.stream().filter(r -> periodoConti.Contiene(r.istante())).count(), l.isEmpty() ? "" : Giorno(l.get(0).istante()),
                    l.isEmpty() ? "" : Giorno(l.get(l.size() - 1).istante()), q.name()});
            }
            modelloConti.addRow(new Object[] {"Tipi di movimento scelti da te", PuliziaCryptoCom.TipiScelti().size(), null, "", "", TIPI});
        });
        boolean era = riempimento;
        riempimento = true;
        Riseleziona(tabellaConti, C_CHIAVE, List.of(contoScelto), true);
        riempimento = era;
        Larghezze();
        if (!riempimento) Destra();
    }

    private void RiempiSistemare() {
        Riempi(tabellaSistemare, () -> {
            for (Genere g : Genere.values()) modelloSistemare.addRow(new Object[] {g.nome, sistemare.Quanti(g), g.Stato(), sistemare.Effetto(g), g.name()});
        });
        Riseleziona(tabellaSistemare, S_CHIAVE, List.of(genereScelto), true);
    }

    private void RiempiDettaglio() {
        Genere g = Genere.valueOf(genereScelto);
        Riempi(tabellaBonus, () -> {
            for (String[] v : sistemare.bonus()) modelloBonus.addRow(new Object[] {v[1], v[11], v[13], v[15], "Conto Earn", "Conto Spot"});
        });
        Riempi(tabellaFee, () -> {
            for (String[] v : sistemare.collegabili()) modelloFee.addRow(new Object[] {v[1], Nome(new Wallet(CopieMovimenti.Wallet(v), 0, "", "")), v[8], v[10], v[15]});
        });
        Riempi(tabellaPrezzi, () -> {
            int i = 0;
            for (Mancante m : sistemare.prezzi()) modelloPrezzi.addRow(new Object[] {m.moneta(), m.rete(), m.volte(), m.primo(), m.ultimo(), i++});
        });
        int n = sistemare.Quanti(g);
        titoloDettaglio.setText(n == 0 ? "Non c'è niente da sistemare" : switch (g) {
            case BONUS -> n == 1 ? "La riga da togliere" : "Le " + Principale_PulizieVista.Numero(n) + " righe da togliere";
            case COMMISSIONI -> n == 1 ? "La commissione da collegare" : "Le " + Principale_PulizieVista.Numero(n) + " commissioni da collegare";
            case PREZZI -> "I prezzi non trovati, moneta per moneta";
        });
        carteDettaglio.show(dettaglio, g.name());
        Larghezze();
    }

    private void Riquadri() {
        Map<String, String[]> m = new LinkedHashMap<>();
        int n = Principale.MappaCryptoWallet.size(), conti = azioni.Conto(Quale.CARTA).Righe().size() + azioni.Conto(Quale.FIAT).Righe().size();
        m.put(Vista.MOVIMENTI.name(), new String[] {"Movimenti", Principale_PulizieVista.Numero(n), "in " + Principale_GruppiVista.Quanti(righe.size())});
        m.put(Vista.CRYPTO_COM.name(), new String[] {"Crypto.com", Principale_PulizieVista.Numero(conti), "righe della carta e del Fiat Wallet"});
        List<String> che = new ArrayList<>();
        int b = sistemare.Quanti(Genere.BONUS), c = sistemare.Quanti(Genere.COMMISSIONI), p = sistemare.Quanti(Genere.PREZZI);
        if (b > 0) che.add(b + " bonus");
        if (c > 0) che.add(Principale_PulizieVista.Numero(c) + " commissioni");
        if (p > 0) che.add(Principale_PulizieVista.Numero(p) + " prezzi");
        m.put(Vista.DA_SISTEMARE.name(), new String[] {"Da sistemare", String.valueOf(sistemare.Voci()), che.isEmpty() ? "è tutto a posto" : String.join(", ", che)});
        Compattabile database = Compattabile.Leggi();
        m.put(Vista.SPAZIO.name(), new String[] {"Spazio su disco", pesi == null ? "..." : Backup_Restore.DimensioneLeggibile(pesi.stream().mapToLong(Peso::pesa).sum()),
            database.Conviene() ? Backup_Restore.DimensioneLeggibile(database.SiLibera()) + " si possono liberare" : "i database sono già compatti"});
        carte.Riempi(new ArrayList<>(m.keySet()), k -> new CartaAnno(m.get(k)[0], m.get(k)[1], Testuale(MascheraUI.EtichettaPiccola(m.get(k)[2]))), k -> Vai(Vista.valueOf(k)));
        carte.Accendi(vista.name());
        Icone.AdattaIconeAlTema(this);
    }

    void Vai(Vista v) {
        vista = v;
        carte.Accendi(v.name());
        carteCentro.show(centro, v.name());
        Destra();
    }

    // ------------------------------------------------------------------------------------------------ a destra

    private void Destra() {
        aspetta.stop();
        List<JComponent> l = new ArrayList<>();
        switch (vista) {
            case MOVIMENTI -> {
                DeiMovimenti(l);
                l.add(schedaElenco.scheda);
            }
            case CRYPTO_COM -> DelConto(l);
            case DA_SISTEMARE -> DaSistemare(l);
            case SPAZIO -> DelloSpazio(l);
        }
        destra.removeAll();
        for (JComponent x : l) destra.add(x);
        Icone.AdattaIconeAlTema(destra);
        colonnaDestra.revalidate();
        colonnaDestra.repaint();
        SwingUtilities.invokeLater(() -> colonnaDestra.getVerticalScrollBar().setValue(0));
    }

    private static JPanel Stato(String testo, Colore colore) {
        return Pillola(new StatoAnno(testo, colore, ""));
    }

    private static List<JComponent> Componenti(List<Fatto> fatti) {
        List<JComponent> l = new ArrayList<>();
        for (Fatto f : fatti) l.add(f.testo().isEmpty() ? OpzioniUI.Titolone(f.titolo(), 0f) : EffettoSpostamento.Fatto(f.titolo(), f.testo()));
        return l;
    }

    private List<Wallet> Scelti() {
        return righe.stream().filter(r -> walletScelti.contains(r.wallet().nome())).map(Riga::wallet).toList();
    }

    private void DeiMovimenti(List<JComponent> l) {
        List<Wallet> scelti = Scelti();
        l.add(schedaScelto);
        if (scelti.isEmpty()) {
            Metti(dentroScelto, 8, righe.isEmpty() ? List.of(OpzioniUI.Spento("Nell'archivio non ci sono movimenti."))
                    : List.of(Titolo("Scegli un wallet"), OpzioniUI.Spento("Qui vedi che cosa cambia togliendo i suoi movimenti, prima di farlo.")));
            return;
        }
        List<String> ids = Principale_PulizieVista.DaTogliere(Principale.MappaCryptoWallet.values(), walletScelti, periodo);
        int n = ids.size();
        List<JComponent> k = new ArrayList<>(List.of(Stato("Fino al Salva si annulla", Colore.VERDE), Titolo(Principale_PulizieVista.Nomi(scelti, righe.size()) + ", " + periodo.Testo())));
        if (n == 0) {
            k.add(OpzioniUI.Spento(periodo.Vuoto() ? "La seconda data viene prima della prima." : "In questo periodo non c'è nessun movimento."));
            Metti(dentroScelto, 9, k);
            return;
        }
        String primo = ids.stream().map(i -> Principale.MappaCryptoWallet.get(i)[1]).min(String::compareTo).orElse(""), ultimo = ids.stream().map(i -> Principale.MappaCryptoWallet.get(i)[1]).max(String::compareTo).orElse("");
        k.add(Piccola("Dal " + Data(primo) + " al " + Data(ultimo)));
        k.add(Pericolo("Elimina " + Principale_OpzioniVista.Movimenti(n), this::Elimina));
        JButton vedi = OpzioniUI.Pulsante("Vedi i movimenti", "Occhio", false, () -> azioni.VediMovimenti(scelti.size() == 1 ? scelti.get(0).nome() : null, LocalDate.parse(primo.substring(0, 10)), LocalDate.parse(ultimo.substring(0, 10))));
        //i filtri di Transazioni conoscono un wallet, o tutti
        vedi.setEnabled(scelti.size() == 1 || scelti.size() == righe.size());
        k.add(vedi);
        k.add(primaBackup);
        MovimentiDaSalvare.Differenze d = MovimentiDaSalvare.Confronta(Principale.MappaCryptoWallet.values());
        if (!d.Nessuna()) {
            primaSalva.setText("Salva prima quello che non è salvato");
            primaSalva.setToolTipText(d.Testo());
            k.add(primaSalva);
            k.add(OpzioniUI.Spento(d.Quante() == 1 ? "C'è già un movimento da salvare. Se lo salvi prima, Annulla toglie solo la pulizia." : "Ci sono già " + Principale_PulizieVista.Numero(d.Quante())
                    + " movimenti da salvare. Se li salvi prima, Annulla toglie solo la pulizia."));
        }
        Metti(dentroScelto, 9, k);
        l.add(schedaEffetto);
        MostraEffetto(true);
    }

    /** I movimenti scelti in un file: l'anteprima e la conferma sono nella finestra che si apre. */
    private void EliminaDaElenco() {
        int prima = Principale.MappaCryptoWallet.size();
        azioni.EliminaDaElenco();
        int via = prima - Principale.MappaCryptoWallet.size();
        if (via <= 0) return;
        Dillo(via == 1 ? "Eliminato 1 movimento" : "Eliminati " + Principale_OpzioniVista.Movimenti(via), "Fino al Salva puoi annullare.", true);
        Rileggi();
    }

    private String Chiave() {
        return String.join("|", walletScelti) + "|" + periodo;
    }

    /** @param aspetta se la prova non è ancora stata fatta parte fra un attimo, non subito */
    private void MostraEffetto(boolean aspetta) {
        if (passata != Calcoli_PlusvalenzeNew.Passate()) prove.clear();
        passata = Calcoli_PlusvalenzeNew.Passate();
        Effetto e = prove.get(Chiave());
        if (e != null) {
            List<JComponent> l = new ArrayList<>();
            List<String> anni = Principale_OpzioniVista.AnniCambiati(List.of(e.prima(), e.dopo()));
            if (!anni.isEmpty()) {
                List<String[]> r = new ArrayList<>();
                r.add(new String[] {"", "Adesso", "Dopo"});
                for (String a : anni) r.add(new String[] {"Plusvalenza " + a, SezioniUI.ConSimbolo(e.prima().get(a)), SezioniUI.ConSimbolo(e.dopo().getOrDefault(a, BigDecimal.ZERO))});
                l.add(OpzioniUI.Tabellina(r, -1));
            }
            l.addAll(Componenti(Principale_PulizieVista.Fatti(e, presentati)));
            Metti(dentroEffetto, 9, l);
            return;
        }
        if (Principale_PulizieVista.Durata() > Principale_PulizieVista.DA_SOLA) {
            long s = Math.max(1, Math.round(Principale_PulizieVista.Durata() / 1000.0));
            Metti(dentroEffetto, 9, List.of(OpzioniUI.Spento("Ci vuole circa " + (s == 1 ? "un secondo" : s + " secondi") + ", e intanto la finestra resta ferma."),
                    OpzioniUI.Pulsante("Calcola che cosa cambia", "Calcolatrice", false, this::Prova)));
            return;
        }
        if (aspetta) {
            Metti(dentroEffetto, 9, List.of(OpzioniUI.Spento("Un attimo, faccio la prova.")));
            this.aspetta.restart();
            return;
        }
        Prova();
    }

    private void Prova() {
        if (vista != Vista.MOVIMENTI || walletScelti.isEmpty()) return;
        String chiave = Chiave();
        Cursor prima = getCursor();
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            Effetto e = Principale_PulizieVista.Prova(Principale_PulizieVista.DaTogliere(Principale.MappaCryptoWallet.values(), walletScelti, periodo));
            //la prova può aver rifatto dei calcoli rimasti indietro
            if (passata != Calcoli_PlusvalenzeNew.Passate()) prove.clear();
            passata = Calcoli_PlusvalenzeNew.Passate();
            prove.put(chiave, e);
        } catch (RuntimeException ex) {
            LoggerGC.ScriviErrore(ex);
            Metti(dentroEffetto, 9, List.of(OpzioniUI.Spento("La prova non è riuscita. Il dettaglio è nel log.")));
            return;
        } finally {
            setCursor(prima);
        }
        MostraEffetto(false);
        colonnaDestra.revalidate();
        colonnaDestra.repaint();
    }

    private void DelConto(List<JComponent> l) {
        l.add(schedaScelto);
        if (contoScelto.equals(TIPI)) {
            List<String> tipi = PuliziaCryptoCom.TipiScelti();
            List<JComponent> k = new ArrayList<>(List.of(Stato("Si scrive subito", Colore.ARANCIO), Titolo("Tipi scelti da te")));
            if (tipi.isEmpty()) {
                k.add(OpzioniUI.Spento("Non ne hai scelto nessuno.\nCompaiono qui quando dici tu se un movimento del Fiat Wallet, di un tipo che il programma non conosce, entra o esce."));
            } else {
                k.add(OpzioniUI.Spento(String.join(", ", tipi)));
                k.add(Pericolo(tipi.size() == 1 ? "Togli questa scelta" : "Togli le " + tipi.size() + " scelte", () -> TogliTipi(tipi.size())));
            }
            Metti(dentroScelto, 9, k);
            if (tipi.isEmpty()) return;
            Metti(dentroEffetto, 9, Componenti(List.of(new Fatto("Quei movimenti escono dal saldo", "Tornano fra quelli non riconosciuti del Fiat Wallet, finché non scegli di nuovo.\nCambiano anche il W/RW e l'ISEE."))));
            l.add(schedaEffetto);
            return;
        }
        Quale q = Quale.valueOf(contoScelto);
        ContoCryptoCom conto = azioni.Conto(q);
        int tutte = conto.Righe().size(), n = (int) conto.Righe().stream().filter(r -> periodoConti.Contiene(r.istante())).count();
        List<JComponent> k = new ArrayList<>(List.of(Stato("Si scrive subito", Colore.ARANCIO), Titolo((q == Quale.CARTA ? "Carta" : "Fiat Wallet") + " Crypto.com, " + periodoConti.Testo())));
        if (n > 0) {
            k.add(Piccola(n == tutte ? Principale_PulizieVista.Righe(n) + ", tutte" : Principale_PulizieVista.Righe(n) + " su " + Principale_PulizieVista.Numero(tutte)));
            k.add(Pericolo("Elimina " + Principale_PulizieVista.Righe(n), () -> EliminaRighe(conto, n)));
        } else {
            k.add(OpzioniUI.Spento(tutte == 0 ? "Non ci sono righe." : periodoConti.Vuoto() ? "La seconda data viene prima della prima." : "In questo periodo non ci sono righe."));
        }
        PuliziaCryptoCom.Tolte via = PuliziaCryptoCom.Tolte(q);
        if (via != null) k.add(OpzioniUI.Pulsante(via.righe() == 1 ? "Rimetti la riga tolta il " + Data(via.quando()) : "Rimetti le " + Principale_PulizieVista.Righe(via.righe()) + " tolte il " + Data(via.quando()), "Ripristina", false,
                () -> RimettiRighe(conto)));
        k.add(OpzioniUI.Pulsante(q == Quale.CARTA ? "Vai alla carta" : "Vai al Fiat Wallet", "Occhio", false, () -> azioni.Apri(q == Quale.CARTA ? Principale_Menu.Voce.CARTA_CRYPTOCOM : Principale_Menu.Voce.FIAT_WALLET_CRYPTOCOM)));
        Metti(dentroScelto, 9, k);
        if (n == 0) return;
        Metti(dentroEffetto, 9, Componenti(Principale_PulizieVista.Fatti(conto, periodoConti)));
        l.add(schedaEffetto);
    }

    private void DaSistemare(List<JComponent> l) {
        Genere g = Genere.valueOf(genereScelto);
        int n = sistemare.Quanti(g);
        List<JComponent> k = new ArrayList<>();
        l.add(schedaScelto);
        switch (g) {
            case BONUS -> {
                k.add(Stato(n == 0 ? "A posto" : "Fino al Salva si annulla", Colore.VERDE));
                k.add(Titolo("Bonus Binance doppi"));
                if (n > 0) {
                    k.add(Piccola(Principale_PulizieVista.Righe(n) + ", " + SezioniUI.ConSimbolo(RicompenseEarnDoppie.Valore(sistemare.bonus()))));
                    k.add(OpzioniUI.Pulsante(n == 1 ? "Togli il doppione" : "Togli i " + Principale_PulizieVista.Numero(n) + " doppioni", "Conferma", true, this::TogliBonus));
                } else {
                    k.add(OpzioniUI.Spento("Nell'archivio non ce ne sono."));
                }
                JCheckBox avvisa = Casella("Avvisami all'avvio se ce ne sono", !"SI".equals(DatabaseH2.Pers_Opzioni_Leggi(RicompenseEarnDoppie.OPZIONE_NON_MOSTRARE)));
                avvisa.addActionListener(e -> DatabaseH2.Pers_Opzioni_Scrivi(RicompenseEarnDoppie.OPZIONE_NON_MOSTRARE, avvisa.isSelected() ? "NO" : "SI"));
                k.add(avvisa);
                schedaPerche.Mostra(9, List.of(GUI_Dashboard.TestoACapo("Nei file del 2026 Binance scrive ogni bonus di Simple Earn due volte: sul conto Earn e sul conto Spot.\nSi toglie solo la riga del conto Earn che ha la sua gemella."),
                        EffettoSpostamento.Fatto("Dopo può comparire un saldo negativo", "Alcune ricompense Binance non sono in nessun file: si vedono nell'app, in Earn, Flexible, Rewards.\nI doppioni coprivano una parte di quel buco.")));
            }
            case COMMISSIONI -> {
                k.add(Stato(n == 0 ? "A posto" : "Fino al Salva si annulla", Colore.VERDE));
                k.add(Titolo("Commissioni da collegare"));
                if (n > 0) k.add(OpzioniUI.Pulsante(n == 1 ? "Collega la commissione" : "Collega le " + Principale_PulizieVista.Numero(n) + " commissioni", "Catena", true, this::CollegaCommissioni));
                else k.add(OpzioniUI.Spento("Il programma non ne trova altre da collegare."));
                Principale_CommissioniCollegate.Esito e = sistemare.commissioni();
                List<JComponent> p = new ArrayList<>(List.of(GUI_Dashboard.TestoACapo("Le commissioni importate con le prime versioni non sanno a quale movimento appartengono.\nIl collegamento si vede nel dettaglio del movimento, e nessun calcolo cambia.")));
                if (e.GiaCollegate > 0) p.add(OpzioniUI.Spento(Principale_PulizieVista.Numero(e.GiaCollegate) + " sono già collegate."));
                if (e.Ambigue > 0) p.add(EffettoSpostamento.Fatto(e.Ambigue == 1 ? "1 si collega solo a mano" : Principale_PulizieVista.Numero(e.Ambigue) + " si collegano solo a mano",
                        "Nello stesso secondo ci sono più movimenti.\nSi fa in Transazioni, con il tasto destro."));
                if (e.SenzaMovimento > 0) p.add(EffettoSpostamento.Fatto(e.SenzaMovimento == 1 ? "1 resta da sola" : Principale_PulizieVista.Numero(e.SenzaMovimento) + " restano da sole",
                        "Non c'è un movimento a cui collegarle, per esempio il costo di un'operazione non riuscita."));
                schedaPerche.Mostra(9, p);
            }
            case PREZZI -> {
                k.add(Stato(n == 0 ? "A posto" : "Si può riprovare", n == 0 ? Colore.VERDE : Colore.BLU));
                k.add(Titolo("Prezzi non trovati"));
                if (n == 0) {
                    k.add(OpzioniUI.Spento("Non ce n'è nessuno segnato."));
                } else {
                    Set<String> scelte = Scelte(tabellaPrezzi, 5);
                    k.add(Piccola((n == 1 ? "1 prezzo" : Principale_PulizieVista.Numero(n) + " prezzi") + " di " + (sistemare.prezzi().size() == 1 ? "1 moneta" : Principale_PulizieVista.Numero(sistemare.prezzi().size()) + " monete")));
                    k.add(OpzioniUI.Pulsante("Riprova a cercarli tutti", "Aggiorna", true, () -> RiprovaPrezzi(sistemare.prezzi())));
                    if (!scelte.isEmpty() && scelte.size() < sistemare.prezzi().size()) k.add(OpzioniUI.Pulsante(scelte.size() == 1 ? "Riprova solo quella scelta" : "Riprova solo le " + scelte.size() + " scelte", "Aggiorna", false,
                            () -> RiprovaPrezzi(scelte.stream().map(i -> sistemare.prezzi().get(Integer.parseInt(i))).toList())));
                }
                List<JComponent> p = new ArrayList<>(List.of(GUI_Dashboard.TestoACapo("Quando un prezzo non si trova da nessuna parte il programma lo segna, e non lo chiede più.\nSe riprovi, lo richiede la prossima volta che serve: i calcoli possono durare di più.")));
                if (ProfiliUtente.Leggi(VarStatiche.getCartellaComune()).Elenco().size() > 1) p.add(EffettoSpostamento.Fatto("Vale per tutti i profili", "I prezzi sono in comune."));
                schedaPerche.Mostra(9, p);
            }
        }
        Metti(dentroScelto, 9, k);
        l.add(schedaPerche.scheda);
    }

    // ------------------------------------------------------------------------------------------------ spazio

    private void ContaSpazio() {
        if (conta != null && !conta.isDone()) return;
        conta = new SwingWorker<>() {
            @Override
            protected List<Peso> doInBackground() {
                return Principale_PulizieVista.Spazio();
            }

            @Override
            protected void done() {
                try {
                    pesi = get();
                } catch (InterruptedException | ExecutionException e) {
                    LoggerGC.ScriviErrore(e);
                    return;
                }
                Riquadri();
                MostraSpazio();
                if (vista == Vista.SPAZIO) Destra();
            }
        };
        conta.execute();
    }

    private void MostraSpazio() {
        elencoSpazio.removeAll();
        if (pesi == null) elencoSpazio.add(OpzioniUI.Spento("Sto contando i file."));
        else if (pesi.isEmpty()) elencoSpazio.add(OpzioniUI.Spento("Non c'è ancora niente."));
        else for (Peso p : pesi) {
            JPanel r = Bordo(0, 4);
            r.add(new DueEstremi(SezioniUI.Fila(FlowLayout.LEFT, 0, Grande(p.nome(), 0f)), SezioniUI.Fila(FlowLayout.RIGHT, 0, Grande(Backup_Restore.DimensioneLeggibile(p.pesa()), 0f))), BorderLayout.NORTH);
            r.add(new Barra(p.pesa() / (double) Math.max(1, pesi.get(0).pesa()), Interruttore.Blu()), BorderLayout.CENTER);
            r.add(Piccola(p.che()), BorderLayout.SOUTH);
            elencoSpazio.add(Riquadro(r, 10));
        }
        elencoSpazio.revalidate();
        elencoSpazio.repaint();
    }

    private void DelloSpazio(List<JComponent> l) {
        Compattabile c = Compattabile.Leggi();
        List<JComponent> k = new ArrayList<>(List.of(Stato("Non cancella dati", Colore.VERDE), Titolo("Compatta i database")));
        k.add(Piccola(c.Conviene() ? "Si liberano circa " + Backup_Restore.DimensioneLeggibile(c.SiLibera()) : "Sono già compatti"));
        k.add(OpzioniUI.Tabellina(List.of(new String[] {"", "Adesso", "Dopo, circa"}, Database("Prezzi", c.prezzi()), Database("Archivio", c.principale())), -1));
        k.add(OpzioniUI.Pulsante("Compatta", "FrecceContrapposte", c.Conviene(), this::Compatta));
        k.add(OpzioniUI.Spento("Dura al massimo qualche decina di secondi.\nIl programma lo fa anche da solo alla chiusura, quando conviene."));
        schedaSpazio.Mostra(9, k);
        l.add(schedaSpazio.scheda);
        List<CopieMovimenti.Copia> copie = CopieMovimenti.Elenco().stream().filter(x -> !x.ultimoSalva()).toList();
        List<JComponent> q = new ArrayList<>();
        if (!copie.isEmpty()) {
            q.add(GUI_Dashboard.TestoACapo("Il programma ne fa una quando una versione nuova sistema l'archivio.\n" + (copie.size() == 1 ? "Ce n'è una" : "Sono " + copie.size()) + ", per "
                    + Backup_Restore.DimensioneLeggibile(copie.stream().mapToLong(CopieMovimenti.Copia::pesa).sum()) + "."));
            if (copie.size() > 3) q.add(OpzioniUI.Pulsante("Tieni solo le ultime 3", "Cestino", false, () -> TogliCopie(copie.subList(3, copie.size()))));
            q.add(OpzioniUI.Pulsante("Vedile fra i backup", "Occhio", false, () -> azioni.Apri(Principale_Menu.Voce.BACKUP)));
        }
        schedaCopie.Mostra(9, q);
        if (!q.isEmpty()) l.add(schedaCopie.scheda);
    }

    private static String[] Database(String nome, DatabaseH2.StatoCompattazione s) {
        return new String[] {nome, s.DimensioneFile < 0 ? "n.d." : Backup_Restore.DimensioneLeggibile(s.DimensioneFile), s.DimensioneUtile() < 0 ? "n.d." : Backup_Restore.DimensioneLeggibile(s.DimensioneUtile())};
    }

    // ------------------------------------------------------------------------------------------------ azioni

    private Window Finestra() {
        return SwingUtilities.getWindowAncestor(this);
    }

    private void Dillo(String titolo, String testo, boolean siAnnulla) {
        eliminato = siAnnulla;
        //salvare prima serve a tenere da parte le altre modifiche: quello che si è appena tolto qui deve potersi ancora annullare
        primaSalva.setSelected(!siAnnulla);
        annulla.setVisible(siAnnulla);
        salva.setVisible(siAnnulla);
        striscia.Mostra(titolo, testo);
    }

    private void ChiudiStriscia() {
        eliminato = false;
        primaSalva.setSelected(true);
        striscia.Mostra("", "");
    }

    private boolean Conferma(String titolo, String testo, String si) {
        AppDialog.DialogResult r = AppDialog.builder(Finestra()).windowTitle("Pulizie").bodyTitle(titolo).showTitleInBody(true).theme().type(AppDialog.DialogType.WARNING).message("").details(testo)
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("elimina", si).role(AppDialog.ActionRole.DANGER).build()).showDialog();
        return r != null && r.isAction("elimina");
    }

    /**
     * Quello che si fa prima di togliere dei movimenti: salvare quello che c'era già da salvare e il backup, se l'utente li ha lasciati accesi.
     *
     * @return {@code false} se qualcosa non è riuscito: non si tocca niente
     */
    private boolean PrimaDiTogliere(String nota) {
        boolean daSalvare = !MovimentiDaSalvare.Confronta(Principale.MappaCryptoWallet.values()).Nessuna();
        if (daSalvare && primaSalva.isSelected()) {
            azioni.Salva();
            if (!MovimentiDaSalvare.Confronta(Principale.MappaCryptoWallet.values()).Nessuna()) {
                Messaggi.WarningMessage("Pulizie", "Non ho tolto niente", "I movimenti non salvati non si sono potuti salvare.<br>Il dettaglio è nel log.", Finestra());
                return false;
            }
        }
        if (!primaBackup.isSelected()) return true;
        File f = Principale_Backup.BackupDelProgramma(Finestra(), nota, false);
        if (f == null) Messaggi.WarningMessage("Pulizie", "Non ho tolto niente", "Il backup non è riuscito, quindi i movimenti sono ancora tutti al loro posto.", Finestra());
        return f != null;
    }

    private void Elimina() {
        List<Wallet> scelti = Scelti();
        List<String> ids = Principale_PulizieVista.DaTogliere(Principale.MappaCryptoWallet.values(), walletScelti, periodo);
        if (ids.isEmpty()) return;
        String nomi = scelti.size() == righe.size() && scelti.size() > 1 ? "tutti i wallet" : Principale_PulizieVista.Nomi(scelti, righe.size());
        String di = Principale_OpzioniVista.Movimenti(ids.size()) + " di " + nomi + (periodo.Tutto() ? "" : ", " + periodo.Testo());
        List<String> anni = presentati.stream().filter(a -> ids.stream().anyMatch(i -> Principale.MappaCryptoWallet.get(i)[1].compareTo(a + "-13") < 0)).toList();
        if (!Conferma("Eliminare " + di + "?", (anni.isEmpty() ? "" : "Hai già presentato " + Principale_GruppiVista.Elenco(anni) + ".<br>I quadri rifatti dopo possono essere diversi.<br><br>")
                + "Fino al Salva puoi annullare.<br>Dopo, per riaverli, serve un backup o importarli di nuovo.", "Elimina")) return;
        TreeMap<String, BigDecimal> era = Principale_OpzioniVista.PerAnno(Principale.MappaCryptoWallet.values());
        if (!PrimaDiTogliere("Prima di eliminare " + di)) {
            Rileggi();
            return;
        }
        Togli(ids, "Eliminati " + di + ".", ids.size() == 1 ? "Eliminato 1 movimento di " + nomi + "." : null, era);
    }

    private void Togli(List<String> ids, String testo, String uno, TreeMap<String, BigDecimal> era) {
        boolean altro = !MovimentiDaSalvare.Confronta(Principale.MappaCryptoWallet.values()).Nessuna();
        Funzioni.RimuoviMovimenti(ids);
        azioni.MovimentiCambiati();
        boolean manuale = "SI".equalsIgnoreCase(DatabaseH2.Pers_Opzioni_Leggi("PlusManuali"));
        String numeri = manuale ? "Le plusvalenze cambiano quando premi «Ricalcola Plusvalenze» in Transazioni." : Principale_OpzioniVista.Differenza(era, Principale_OpzioniVista.PerAnno(Principale.MappaCryptoWallet.values()));
        Dillo(uno == null ? testo : uno, numeri + (altro ? "\nAnnulla toglie anche le altre modifiche non salvate." : "\nFino al Salva puoi annullare."), true);
        Rileggi();
    }

    private void TogliBonus() {
        List<String> ids = sistemare.bonus().stream().map(v -> v[0]).toList();
        Togli(ids, "Tolti " + Principale_PulizieVista.Numero(ids.size()) + " bonus Binance doppi.", ids.size() == 1 ? "Tolto un bonus Binance doppio." : null, Principale_OpzioniVista.PerAnno(Principale.MappaCryptoWallet.values()));
    }

    private void CollegaCommissioni() {
        Principale_CommissioniCollegate.Esito e = Principale_CommissioniCollegate.AbbinaArchivio();
        LoggerGC.logInfo("Commissioni collegate: " + e.Collegate + " collegate, " + e.GiaCollegate + " già collegate, " + e.Ambigue + " ambigue, " + e.SenzaMovimento + " senza movimento");
        Map<String, BigDecimal> era = Principale_OpzioniVista.PerAnno(Principale.MappaCryptoWallet.values());
        boolean dedotte = DeduzioneCommissioni.Attiva();
        if (dedotte) azioni.MovimentiCambiati();
        azioni.DaSalvare();
        String numeri = !dedotte ? "I calcoli non cambiano." : "SI".equalsIgnoreCase(DatabaseH2.Pers_Opzioni_Leggi("PlusManuali")) ? "Le plusvalenze cambiano quando premi «Ricalcola Plusvalenze» in Transazioni."
                : Principale_OpzioniVista.Differenza(era, Principale_OpzioniVista.PerAnno(Principale.MappaCryptoWallet.values()));
        Dillo(e.Collegate == 1 ? "Collegata una commissione." : "Collegate " + Principale_PulizieVista.Numero(e.Collegate) + " commissioni.", numeri + "\nDiventa definitivo con il Salva.", true);
        Rileggi();
    }

    private void RiprovaPrezzi(List<Mancante> quali) {
        int n = Principale_PulizieVista.Riprova(quali);
        Dillo(n == 1 ? "Il programma richiederà un prezzo." : "Il programma richiederà " + Principale_PulizieVista.Numero(n) + " prezzi.", "Succede la prossima volta che un calcolo ne ha bisogno.", false);
        Rileggi();
    }

    private void EliminaRighe(ContoCryptoCom conto, int n) {
        String di = conto.quale == Quale.CARTA ? "della carta" : "del Fiat Wallet";
        if (!Conferma("Eliminare " + Principale_PulizieVista.Righe(n) + " " + di + " Crypto.com?", "Periodo: " + periodoConti.Testo() + ".<br><br>Il file cambia subito, senza il Salva.<br>Le righe tolte si possono rimettere da questa pagina, finché non ne togli altre.",
                "Elimina")) return;
        try {
            int tolte = PuliziaCryptoCom.Togli(conto, periodoConti.dal() == null ? LocalDate.of(1900, 1, 1) : periodoConti.dal(), periodoConti.al() == null ? LocalDate.of(9999, 12, 31) : periodoConti.al());
            azioni.ContoCambiato(false);
            Dillo(tolte == 1 ? "Tolta 1 riga " + di + " Crypto.com." : "Tolte " + Principale_PulizieVista.Righe(tolte) + " " + di + " Crypto.com.", "Si possono rimettere da questa pagina, finché non ne togli altre.", false);
        } catch (IOException e) {
            NonScritto(e);
        }
        Rileggi();
    }

    private void RimettiRighe(ContoCryptoCom conto) {
        try {
            int n = PuliziaCryptoCom.Rimetti(conto);
            azioni.ContoCambiato(true);
            Dillo(n == 1 ? "Rimessa 1 riga." : "Rimesse " + Principale_PulizieVista.Righe(n) + ".", "", false);
        } catch (IOException e) {
            NonScritto(e);
        }
        Rileggi();
    }

    private void TogliTipi(int n) {
        if (!Conferma(n == 1 ? "Togliere questa scelta?" : "Togliere le " + n + " scelte?", "I movimenti di " + (n == 1 ? "quel tipo tornano" : "quei tipi tornano") + " fuori dal saldo del Fiat Wallet.", "Togli")) return;
        try {
            PuliziaCryptoCom.TogliTipiScelti();
            azioni.ContoCambiato(false);
            Dillo(n == 1 ? "Tolta 1 scelta." : "Tolte " + n + " scelte.", "Quei movimenti sono fra quelli non riconosciuti del Fiat Wallet.", false);
        } catch (IOException e) {
            NonScritto(e);
        }
        Rileggi();
    }

    private void NonScritto(IOException e) {
        LoggerGC.ScriviErrore(e);
        Messaggi.WarningMessage("Pulizie", "Non è cambiato niente", "Il file non si è potuto scrivere: può mancare lo spazio, o il permesso.<br>Il dettaglio è nel log.", Finestra());
    }

    private void Compatta() {
        long liberati = Principale_Opzioni_Pulizie.CompattaDatabase(Finestra());
        if (liberati >= 0) Dillo("Database compattati.", liberati < 1 << 20 ? "Erano già in ordine." : "Liberati " + Backup_Restore.DimensioneLeggibile(liberati) + ". Nessun dato è stato cancellato.", false);
        pesi = null;
        Rileggi();
        ContaSpazio();
    }

    private void TogliCopie(List<CopieMovimenti.Copia> quali) {
        long pesano = quali.stream().mapToLong(CopieMovimenti.Copia::pesa).sum();
        if (!Conferma("Eliminare " + (quali.size() == 1 ? "una copia" : quali.size() + " copie") + " dei movimenti?", "Si liberano " + Backup_Restore.DimensioneLeggibile(pesano) + ".<br>Non si possono riavere.", "Elimina")) return;
        int tolte = 0;
        for (CopieMovimenti.Copia c : quali) if (CopieMovimenti.Elimina(c)) tolte++;
        Dillo(tolte == quali.size() ? "Eliminate le copie più vecchie." : "Eliminate " + tolte + " copie su " + quali.size() + ".", tolte == quali.size() ? "" : "Le altre non si sono potute eliminare.", false);
        ContaSpazio();
        Destra();
    }

    // ------------------------------------------------------------------------------------------------ Vai a, prove

    @Override
    public List<Principale_Menu.Opzione> Opzioni(Principale_Menu.Voce pagina) {
        Vista[] dove = {Vista.MOVIMENTI, Vista.CRYPTO_COM, Vista.DA_SISTEMARE, Vista.DA_SISTEMARE, Vista.DA_SISTEMARE, Vista.SPAZIO, Vista.MOVIMENTI};
        Genere[] quale = {null, null, Genere.BONUS, Genere.COMMISSIONI, Genere.PREZZI, null, null};
        List<Principale_Menu.Opzione> l = new ArrayList<>();
        int i = 0;
        for (Map.Entry<String, String> v : Principale_PulizieVista.Voci().entrySet()) {
            int posto = i++;
            l.add(new Principale_Menu.Opzione(pagina, v.getKey(), v.getValue(), (Runnable) () -> {
                if (quale[posto] != null) {
                    genereScelto = quale[posto].name();
                    Riseleziona(tabellaSistemare, S_CHIAVE, List.of(genereScelto), true);
                }
                Vai(dove[posto]);
            }));
        }
        return l;
    }

    /** Per i test e le prove: i riquadri in alto, da sinistra. */
    List<JToggleButton> Riquadri_() {
        return carte.Carte();
    }

    /** Per i test e le prove: wallet, conti, da sistemare, bonus, commissioni, prezzi. */
    List<JTable> Tabelle_() {
        return List.of(tabellaWallet, tabellaConti, tabellaSistemare, tabellaBonus, tabellaFee, tabellaPrezzi);
    }

    /** Per i test e le prove: sceglie un periodo come farebbe l'utente. */
    void Periodo_(Periodo p) {
        (vista == Vista.CRYPTO_COM ? sceltaConti : sceltaMovimenti).Scrivi(p);
    }

    /** Per i test e le prove: l'effetto della scelta di adesso, {@code null} se non è ancora stato calcolato. */
    Effetto Effetto_() {
        return prove.get(Chiave());
    }

    JCheckBox PrimaBackup_() {
        return primaBackup;
    }

    /** Per i test e le prove: vista e che cosa dice la striscia. */
    String Stato_() {
        return vista + "|" + (striscia.isVisible() ? striscia.Testo() : "");
    }
}
