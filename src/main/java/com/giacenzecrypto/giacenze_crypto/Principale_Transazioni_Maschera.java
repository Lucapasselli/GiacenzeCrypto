package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import com.formdev.flatlaf.extras.FlatSVGIcon;
import com.giacenzecrypto.giacenze_crypto.Principale_CommissioniInRiga.Parte;
import com.giacenzecrypto.giacenze_crypto.Principale_CommissioniInRiga.Quadro;
import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Fatto;
import com.giacenzecrypto.giacenze_crypto.Principale_ScambiMultipliVista.Costo;
import com.giacenzecrypto.giacenze_crypto.Principale_TransazioniVista.*;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.HierarchyEvent;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.JViewport;
import javax.swing.RowFilter;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.event.RowSorterEvent;
import javax.swing.event.RowSorterListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;

/**
 * La disposizione della scheda <i>Transazioni Crypto</i> (25/12/2026): in alto i riquadri per tipo di movimento e i filtri, poi la tabella e la
 * scheda del movimento scelto, che sta <b>a destra o in basso</b> secondo il monitor, o si nasconde per lasciare tutto alla tabella.
 *
 * <p>Come {@link Principale_DepositiPrelievi_Maschera}: la tabella, il campo di ricerca e i campi del movimento sono quelli di
 * {@code initComponents()}. I pulsanti del {@code .form} non si vedono più: quelli qui sotto li premono ({@code doClick}), così i gestori restano
 * uno solo e le copie della Dashboard non cambiano aspetto.</p>
 *
 * <p>Sei regole da non rompere:</p>
 * <ul>
 * <li><b>Numeri italiani, nomi dei wallet, quantità con la moneta sotto e pastiglie sono solo disegno</b> ({@link Disegno}): modello, filtri,
 * ordinamento ed esportazione leggono i valori di prima.</li>
 * <li><b>I riquadri sono un filtro di riga</b> (chiave {@link #FILTRO_FAMIGLIA}): il riquadro acceso si legge da lì e non si ricorda altrove, così
 * <i>Azzera</i> e gli altri punti che svuotano i filtri non lo lasciano indietro. Contano i movimenti che passano tutti gli altri filtri.</li>
 * <li><b>La selezione si ritrova per ID</b> dopo ogni caricamento, mai per indice di riga.</li>
 * <li><b>Le altre azioni sono il menu del tasto destro</b>: una voce nuova va lì, non qui.</li>
 * <li><b>L'intestazione di uno scambio con più monete non è una riga</b>: è la prima riga dello scambio, più alta ({@link #Intestazioni}). Somme, conteggi e
 * selezione vedono le righe di sempre, e chi legge la cella che la contiene usa {@link SchedaUI.CellaConIntestazione#Dentro}.</li>
 * <li><b>Con le commissioni nella riga</b> ({@link Principale_CommissioniInRiga}) il movimento della scheda può non essere quello della riga: si legge da
 * {@link #IdScelti}, mai dalla selezione della tabella.</li>
 * </ul>
 */
final class Principale_Transazioni_Maschera {

    /** Quello che viene da {@code initComponents()}. I pulsanti sono solo premuti. */
    static final class Componenti {
        JPanel pannello;
        JScrollPane scrollElenco;
        JTable elenco;
        JTextField cerca;
        JTable campi;
        JLabel righe;
        JButton importa;
        JButton portafogli;
        JButton exchangeApi;
        JButton nuovo;
        /** Il comando del periodo ({@link GUI_Periodo}). */
        JPanel periodo;
        JButton filtri;
        JButton azzera;
        JButton colonne;
        JButton salva;
        JButton annulla;
        JButton ricalcola;
        JButton modifica;
        JButton elimina;
        JButton blockchain;
    }

    /** Quello che la scheda chiede alla finestra principale. */
    interface Azioni {
        void Classifica(List<String> id);

        void ScriviPrezzo(String id);

        /** La scheda Verifica Saldi Negativi. */
        void SaldiNegativi();

        void LiFo(String id);

        /** Il menu dei movimenti sulla tabella, come con il tasto destro. */
        void Menu(MouseEvent evento);

        /** Riempie {@link Componenti#campi} con il movimento scelto. */
        void RiempiCampi();

        /** Mostra un movimento che i filtri nascondono: li toglie, allarga il periodo e lo sceglie. */
        void MostraMovimento(String id);

        void FiltraWallet(String voce);

        void FiltraMoneta(String moneta);

        List<String> VociWallet();

        List<String> VociMoneta();

        void MostraDaSalvare(Set<String> id);

        /** Il dialogo delle plusvalenze divise per aliquota. */
        void Aliquote();

        /** È cambiato un filtro di riga scelto qui. */
        void FiltriCambiati();

        /** L'operazione di ogni movimento, vedi {@link OperazioniCalcolate}. */
        Map<String, String> Operazioni();

        /** Le due scelte accanto ai filtri, che restano anche al prossimo avvio. */
        void NascondiScam(boolean si);

        void CommissioniInRiga(boolean si);
    }

    enum Posizione { DESTRA, BASSO }

    /** Chiavi dei filtri di questa scheda fra i filtri per colonna: nessuna colonna ha un indice negativo, quindi nessuna intestazione si accende. */
    static final int FILTRO_FAMIGLIA = -1, FILTRO_DA_SALVARE = -2;

    /** In {@code personale.mv.db}: dove sta la scheda, se è nascosta e quanto è grande nelle due posizioni. */
    static final String OPZIONE_POSIZIONE = "Transazioni_SchedaPosizione", OPZIONE_NASCOSTA = "Transazioni_SchedaNascosta", OPZIONE_LARGHEZZA = "Transazioni_SchedaLarghezza",
            OPZIONE_ALTEZZA = "Transazioni_SchedaAltezza";

    private static final int ALTEZZA_INTESTAZIONE = 46, DIVISORE = 14, LARGA = 402, STRETTA = 358, ALTA = 262, BASSA = 214;
    /** Sotto questa altezza della pagina i riquadri stanno su una riga sola: ci rientra una finestra a tutto schermo su un monitor da 768. */
    private static final int PAGINA_BASSA = 745;
    private static final int MASSIMO_OPERAZIONE = 5, MASSIMO_MONETE = 12;
    private static final Set<Integer> QUANTITA = Set.of(10, 13), EURO = Set.of(14, 15, 16, 17, 46, LayoutColonneMovimenti.COLONNA_COMMISSIONI), RISULTATO = Set.of(19, 44, 45);
    /** La quantità e la colonna della sua moneta. */
    static final Map<Integer, Integer> MONETA_DI = Map.of(10, 8, 13, 11);
    private static final String DATI = "dati", VUOTO = "vuoto";
    /** Il testo di un pulsante della tabella, che a video si vede solo se c'è posto. */
    private static final String TESTO = "testo";

    private final Componenti c;
    private final Azioni azioni;

    /** Il minimo segue l'altezza che serve ma non la larghezza: i pulsanti vanno a capo da soli. */
    private final JPanel alto = new JPanel(new Pila(10)) {
        private static final long serialVersionUID = 1L;

        @Override
        public Dimension getMinimumSize() {
            return new Dimension(300, getPreferredSize().height);
        }
    };
    private final JPanel gettoni = SezioniUI.FilaACapo(8), contenuto = Bordo(0, 0), sinistra = Bordo(0, 8);
    private final CardLayout carteCorpo = new CardLayout();
    private final JPanel corpo = new JPanel(carteCorpo);
    private final Map<Famiglia, Carta> carte = new EnumMap<>(Famiglia.class);
    private final JPanel filaCarte = new JPanel(new GridLayout(1, 0, 10, 0));
    private JComponent barra;
    private final JButton colonne = SezioniUI.Bottone("Colonne", "Tabella", "Scegli quali colonne mostrare nella tabella dei movimenti"),
            posizione = SezioniUI.Bottone("Scheda in basso", "SchedaSotto", null), allarga = SezioniUI.Bottone("Allarga la tabella", "FrecceContrapposte", null),
            filtri = SezioniUI.Bottone("Altri filtri", "Imbuto", null);
    private final JToggleButton scam = Scelta("Nascondi SCAM", "Toglie dalla tabella i movimenti dei token segnati come SCAM"),
            commissioniInRiga = Scelta("Commissioni nella riga", "Mette le commissioni nella riga del loro movimento, con una colonna in più, e toglie le loro righe");
    /** Le due parti della riga dei filtri, vedi {@link #AdattaBarra}. */
    private JPanel comandi, vista;
    private final JButton mostraDaSalvare = SezioniUI.Bottone("Mostrali", "Occhio", "Mostra nella tabella solo i movimenti nuovi e quelli modificati"), annulla = SezioniUI.Bottone("Annulla", "Annulla", "Torna ai movimenti dell'ultimo salvataggio"),
            salva = SezioniUI.Bottone("Salva", "Salva", null), ricalcola = SezioniUI.Bottone("Ricalcola", "Calcolatrice", null);
    private final Striscia daSalvare = new Striscia(SezioniUI.Colore.ARANCIO, mostraDaSalvare, annulla, salva), daRicalcolare = new Striscia(SezioniUI.Colore.ARANCIO, ricalcola);
    private final JComboBox<String> walletCombo = new JComboBox<>(), monetaCombo = new JComboBox<>();
    private final JLabel plusvalenza = Grande(" ", 2f), derivati = Grande(" ", 2f), nomeDerivati = MascheraUI.EtichettaPiccola("Redditi da derivati");

    private final JSplitPane divisore = new JSplitPane();
    private final JPanel schede = new JPanel(new Pila(10));
    private final JScrollPane dettagli;
    private final JToggleButton[] viste = {new JToggleButton("Riepilogo", true), new JToggleButton("Tutti i dati")};
    private final JPanel selettore = Selettore(viste, i -> AggiornaScheda());
    private final JButton classifica = SezioniUI.Bottone("Classifica", "Classifica", null), prezzo = SezioniUI.Bottone("Scrivi il prezzo", "Prezzo", null), modifica = SezioniUI.Bottone("Modifica", "Modifica", null),
            elimina = SezioniUI.Bottone("Elimina", "Cestino", null), altre = SezioniUI.Bottone("Altre azioni", "FrecciaGiu", null), saldi = SezioniUI.Bottone("Verifica i saldi negativi", "Cerca", null);

    /** Di norma in basso, così la tabella è larga quanto la finestra (scelta dell'utente, 29/12/2026). */
    private Posizione dove = Posizione.BASSO;
    private boolean nascosta;
    /** Quanto è grande la scheda, 0 finché l'utente non la ridimensiona. */
    private int larghezza, altezza;

    private Map<String, String> nomi = Map.of();
    private final List<String> sceltiPrima = new ArrayList<>();
    private Point posizionePrima = new Point();
    /** Dove stava a video la prima riga scelta, {@code null} se non si vedeva. */
    private Integer distanzaPrima;
    private boolean caricamento, riempimento;
    /** La tabella è stata svuotata con la scheda non a video: la scelta di prima aspetta che le righe tornino. */
    private boolean inSospeso;
    /** Le larghezze delle colonne che ora non ci stanno, vedi {@link #Comprimi}. */
    private final Map<Integer, int[]> compresse = new HashMap<>();
    /** Gli scambi con più monete dell'archivio, per ID di ogni loro riga ({@link ScambiMultipli#DellArchivio}): si rileggono a ogni caricamento. */
    private Map<String, List<String[]>> multipli = Map.of();
    /** Le righe degli scambi che si vedono per intero e una sotto l'altra, e fra queste la prima di ognuno, che porta l'intestazione. */
    private Set<String> intere = Set.of(), prime = Set.of();
    private boolean intestazioniInCoda;
    /** Le commissioni che stanno nella riga del loro movimento, vuoto se la scelta è spenta o la tabella non è costruita. */
    private Quadro commissioni = Quadro.VUOTO;
    /** La commissione di cui si legge la scheda, al posto del movimento della riga scelta. {@code null} se non ce n'è una. */
    private String aperta;
    /** Com'è disposto il costo di uno scambio nella scheda di adesso, {@code null} se la scheda non ne ha uno. */
    private Boolean costoAccanto;
    private final RowSorterListener ordine = e -> {
        if (e.getType() == RowSorterEvent.Type.SORTED) IntestazioniInCoda();
    };
    private MovimentiDaSalvare.Differenze differenze = new MovimentiDaSalvare.Differenze(Set.of(), Set.of(), 0);

    private Principale_Transazioni_Maschera(Componenti c, Azioni azioni) {
        this.c = c;
        this.azioni = azioni;
        JPanel colonna = new Colonna();
        schede.setOpaque(false);
        colonna.add(schede, BorderLayout.NORTH);
        dettagli = new JScrollPane(colonna, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
    }

    static Principale_Transazioni_Maschera Ricostruisci(Componenti c, Azioni azioni) {
        Principale_Transazioni_Maschera m = new Principale_Transazioni_Maschera(c, azioni);
        m.Costruisci();
        return m;
    }

    // ------------------------------------------------------------------------------------------------ filtri di riga

    /** I movimenti di un riquadro. */
    static final class FiltroFamiglia extends RowFilter<DefaultTableModel, Integer> {
        final Famiglia famiglia;

        FiltroFamiglia(Famiglia famiglia) {
            this.famiglia = famiglia;
        }

        @Override
        public boolean include(RowFilter.Entry<? extends DefaultTableModel, ? extends Integer> riga) {
            String[] v = Principale.MappaCryptoWallet.get(riga.getStringValue(0));
            return v != null && famiglia.Comprende(v);
        }
    }

    /** I movimenti nuovi o modificati, fermi a quando l'utente ha premuto <i>Mostrali</i>. */
    static final class FiltroDaSalvare extends RowFilter<DefaultTableModel, Integer> {
        final Set<String> id;

        FiltroDaSalvare(Set<String> id) {
            this.id = Set.copyOf(id);
        }

        @Override
        public boolean include(RowFilter.Entry<? extends DefaultTableModel, ? extends Integer> riga) {
            return id.contains(riga.getStringValue(0));
        }
    }

    // ------------------------------------------------------------------------------------------------ le commissioni nella riga

    /**
     * Da chiamare con le righe nel modello, prima di riapplicare i filtri: quali commissioni stanno dentro un'altra riga lo decidono i filtri, a ogni cambio.
     *
     * @param quadro di chi è ogni commissione, calcolato anche con la scelta spenta: serve a dire quante sono
     * @param accesa se stanno nella riga del loro movimento
     * @param quantiScam quanti movimenti di soli token SCAM ci sono, negativo per lasciare il numero di prima
     */
    void RighePronte(Quadro quadro, boolean accesa, int quantiScam) {
        var modello = c.elenco.getModel();
        Map<String, Integer> righe = new HashMap<>();
        for (int r = 0; r < modello.getRowCount(); r++) righe.put(String.valueOf(modello.getValueAt(r, 0)), r);
        Map<Integer, int[]> dentro = new HashMap<>();
        quadro.movimenti().forEach((id, suoi) -> {
            Integer riga = righe.get(id);
            int[] di = riga == null ? new int[0] : suoi.stream().filter(righe::containsKey).mapToInt(righe::get).toArray();
            if (di.length > 0) dentro.put(riga, di);
        });
        commissioni = accesa ? quadro : Quadro.VUOTO;
        commissioniInRiga.setSelected(accesa);
        c.elenco.putClientProperty(Tabelle.PROP_RIGHE_NASCOSTE_DA, accesa ? dentro : null);
        Conta(commissioniInRiga, "Commissioni nella riga", dentro.size());
        if (quantiScam >= 0) Conta(scam, "Nascondi SCAM", quantiScam);
        Misure();
    }

    private static void Conta(JToggleButton b, String testo, int quanti) {
        b.setText(quanti == 0 ? testo : testo + " (" + Principale_TransazioniVista.Numero(quanti) + ")");
    }

    Quadro Commissioni() {
        return commissioni;
    }

    /** L'ID della commissione di cui si legge la scheda, {@code null} se è quella del movimento della riga. */
    String CommissioneAperta() {
        return aperta;
    }

    /** La riga del modello di un movimento, -1 se non c'è. */
    int RigaDelModello(String id) {
        for (int r = 0; r < c.elenco.getModel().getRowCount(); r++) if (id.equals(String.valueOf(c.elenco.getModel().getValueAt(r, 0)))) return r;
        return -1;
    }

    /** Una scelta che resta accesa, accanto ai filtri. */
    private static JToggleButton Scelta(String testo, String suggerimento) {
        JToggleButton b = new JToggleButton(testo);
        Principale_GiacenzeaData_Maschera.StilePillola(b);
        b.setToolTipText(suggerimento);
        return b;
    }

    private Map<Integer, RowFilter<DefaultTableModel, Integer>> Filtri() {
        return Tabelle.tableFilters.computeIfAbsent(c.elenco, k -> new HashMap<>());
    }

    /** Il riquadro acceso. */
    Famiglia FamigliaScelta() {
        return Filtri().get(FILTRO_FAMIGLIA) instanceof FiltroFamiglia f ? f.famiglia : Famiglia.TUTTI;
    }

    void Scegli(Famiglia f) {
        if (f == Famiglia.TUTTI) Tabelle.Tabelle_RimuoviFiltroRiga(c.elenco, FILTRO_FAMIGLIA, c.cerca.getText());
        else Tabelle.Tabelle_ImpostaFiltroRiga(c.elenco, FILTRO_FAMIGLIA, new FiltroFamiglia(f), c.cerca.getText());
        azioni.FiltriCambiati();
    }

    /** Solo i movimenti da salvare, finché l'utente non toglie il filtro o non salva. */
    void FiltraDaSalvare(Set<String> id) {
        Tabelle.Tabelle_ImpostaFiltroRiga(c.elenco, FILTRO_DA_SALVARE, new FiltroDaSalvare(id), c.cerca.getText());
        azioni.FiltriCambiati();
        if (c.elenco.getSelectedRow() < 0 && c.elenco.getRowCount() > 0) c.elenco.setRowSelectionInterval(0, 0);
    }

    // ------------------------------------------------------------------------------------------------ costruzione

    private void Costruisci() {
        LeggiPreferenze();
        JPanel d = c.pannello;
        d.removeAll();
        d.setLayout(new BorderLayout(0, 10));
        d.setBorder(BorderFactory.createEmptyBorder(14, 18, 12, 18));
        alto.setOpaque(false);
        filaCarte.setOpaque(false);
        ButtonGroup gruppo = new ButtonGroup();
        for (Famiglia f : Famiglia.values()) {
            Carta k = new Carta(f);
            k.addActionListener(e -> Scegli(f));
            carte.put(f, k);
            gruppo.add(k);
            filaCarte.add(k);
        }
        carte.get(Famiglia.TUTTI).setSelected(true);
        barra = Barra();
        for (JComponent x : new JComponent[] {Testata(), daSalvare, daRicalcolare, filaCarte, barra, gettoni}) alto.add(x);
        gettoni.setVisible(false);
        //FlowLayout mette la sua distanza anche davanti al primo
        gettoni.setBorder(BorderFactory.createEmptyBorder(0, -8, 0, 0));
        d.add(alto, BorderLayout.NORTH);

        PreparaElenco();
        PreparaCampi();
        sinistra.add(c.scrollElenco, BorderLayout.CENTER);
        sinistra.add(Piede(), BorderLayout.SOUTH);
        PreparaDettagli();
        corpo.setOpaque(false);
        contenuto.setMinimumSize(new Dimension(300, 150));
        corpo.add(contenuto, DATI);
        corpo.add(PaginaVuota(), VUOTO);
        d.add(corpo, BorderLayout.CENTER);
        d.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                Misure();
            }
        });
        d.addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && d.isShowing()) AggiornaDaSalvare();
        });
        Azioni();
        Disponi();
        AggiornaScheda();
        //Il pannello si riempie dopo initComponents: le icone nere vanno adattate al tema qui (Icone è idempotente)
        Icone.AdattaIconeAlTema(d);
    }

    private JComponent Testata() {
        JPanel titoli = Bordo(0, 2);
        titoli.add(Grande("Transazioni crypto", 6f), BorderLayout.NORTH);
        JLabel sotto = MascheraUI.EtichettaPiccola("Tutti i movimenti del periodo scelto.");
        titoli.add(sotto, BorderLayout.CENTER);
        List<JComponent> l = new ArrayList<>();
        l.add(Copia(c.importa, "Carica un file", "Upload", "Importa i movimenti dal file di un exchange o di un'app"));
        l.add(Copia(c.portafogli, "Gestione portafogli", "Wallet", "I tuoi wallet sulla blockchain, da cui scaricare i movimenti"));
        //l'edizione dello Store non scarica dagli exchange e nasconde il suo pulsante
        if (c.exchangeApi.isVisible()) l.add(Copia(c.exchangeApi, "Exchange API", "Chiave", "Scarica i movimenti da un exchange con una chiave di sola lettura"));
        l.add(Copia(c.nuovo, "Nuovo movimento", "Nuovo", "Scrive un movimento a mano, partendo da quello scelto se ce n'è uno"));
        JButton guida = SezioniUI.Bottone("Guida", "Libro", null);
        guida.addActionListener(e -> DocumentiAiuto.Apri(DocumentiAiuto.TRANSAZIONI_CRYPTO));
        l.add(Piatto(guida, "Guida", "Apre il manuale di questa scheda"));
        return new DueEstremi(titoli, Fila(4, l.toArray(JComponent[]::new)));
    }

    /** Un pulsante piatto che preme quello del {@code .form}. */
    private static JButton Copia(JButton originale, String testo, String icona, String suggerimento) {
        JButton b = SezioniUI.Bottone(testo, icona, null);
        b.addActionListener(e -> originale.doClick(0));
        return Piatto(b, testo, suggerimento);
    }

    private JComponent Barra() {
        c.cerca.putClientProperty("JTextField.placeholderText", "Cerca");
        c.cerca.putClientProperty("JTextField.showClearButton", Boolean.TRUE);
        c.cerca.putClientProperty("JTextField.clearCallback", (Runnable) () -> {
            c.cerca.setText("");
            Tabelle.Tabelle_RimuoviFiltroRiga(c.elenco, Integer.MIN_VALUE, "");
            azioni.FiltriCambiati();
        });
        c.cerca.setToolTipText("Cerca in tutte le colonne, anche in quelle che non si vedono");
        c.cerca.setPreferredSize(new Dimension(210, 30));
        PreparaTendina(walletCombo, 180, "Tutti i wallet", "Mostra solo i movimenti di un wallet, o di un gruppo di wallet");
        PreparaTendina(monetaCombo, 150, "Tutti i token", "Mostra solo i movimenti di una moneta, in entrata o in uscita");
        walletCombo.addActionListener(e -> {
            if (!riempimento && walletCombo.getSelectedItem() != null) azioni.FiltraWallet(walletCombo.getSelectedItem().toString());
        });
        monetaCombo.addActionListener(e -> {
            if (!riempimento && monetaCombo.getSelectedItem() != null) azioni.FiltraMoneta(monetaCombo.getSelectedItem().toString());
        });
        //le monete dipendono dagli altri filtri: si leggono quando si apre l'elenco, non a ogni caricamento
        monetaCombo.addPopupMenuListener(new javax.swing.event.PopupMenuListener() {
            @Override
            public void popupMenuWillBecomeVisible(javax.swing.event.PopupMenuEvent e) {
                Riempi(monetaCombo, azioni.VociMoneta(), String.valueOf(monetaCombo.getSelectedItem()));
            }

            @Override
            public void popupMenuWillBecomeInvisible(javax.swing.event.PopupMenuEvent e) {
            }

            @Override
            public void popupMenuCanceled(javax.swing.event.PopupMenuEvent e) {
            }
        });
        Riempi(walletCombo, List.of(Principale_FiltriMovimenti.TUTTI), Principale_FiltriMovimenti.TUTTI);
        Riempi(monetaCombo, List.of(Principale_FiltriMovimenti.TUTTI), Principale_FiltriMovimenti.TUTTI);
        Piatto(filtri, "Altri filtri", null);
        Piatto(colonne, "Colonne", "Scegli quali colonne mostrare nella tabella dei movimenti");
        Piatto(posizione, "Scheda in basso", null);
        Piatto(allarga, "Allarga la tabella", null);
        comandi = InFila(8, c.periodo, c.cerca, walletCombo, monetaCombo, filtri, scam, commissioniInRiga);
        //il loro testo cambia: la larghezza non si fissa
        for (JComponent b : List.of(filtri, scam, commissioniInRiga)) b.setMaximumSize(null);
        colonne.putClientProperty(TESTO, "Colonne");
        filtri.putClientProperty(TESTO, "Altri filtri");
        vista = Fila(4, colonne, posizione, allarga);
        return new DueEstremi(comandi, vista);
    }

    private void PreparaTendina(JComboBox<String> k, int larga, String tutti, String suggerimento) {
        k.setPreferredSize(new Dimension(larga, 30));
        k.setToolTipText(suggerimento);
        k.setRenderer(new DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getListCellRendererComponent(JList<?> lista, Object valore, int indice, boolean scelto, boolean fuoco) {
                //un token può chiamarsi come vuole: mai interpretarlo come HTML
                putClientProperty("html.disable", Boolean.TRUE);
                String x = String.valueOf(valore);
                super.getListCellRendererComponent(lista, x, indice, scelto, fuoco);
                setText(x.equalsIgnoreCase(Principale_FiltriMovimenti.TUTTI) ? tutti : k == walletCombo ? NomeVoce(x) : Principale_TransazioniVista.Moneta(x));
                setFont(FontApplicazione.PerTesto(getFont(), getText()));
                return this;
            }
        });
    }

    /** Come si chiama una voce della tendina dei wallet: un wallet, oppure {@code Gruppo : Wallet 05 ( MetaMask )}. */
    String NomeVoce(String voce) {
        String gruppo = Principale_FiltriMovimenti.GruppoDaVoceWallet(voce);
        if (gruppo.isEmpty()) return Wallet(voce);
        int a = voce.lastIndexOf('('), b = voce.lastIndexOf(')');
        String alias = a > 0 && b > a ? voce.substring(a + 1, b).trim() : "";
        return "Gruppo " + (alias.isEmpty() ? gruppo : alias);
    }

    /** Il nome da mostrare di un wallet: l'exchange com'è, un indirizzo con il nome del gruppo e la rete. */
    String Wallet(String wallet) {
        String n = nomi.get(wallet);
        return n != null ? n : Principale_DepositiPrelievi_Vista.WalletCorto(wallet);
    }

    private void Riempi(JComboBox<String> k, List<String> voci, String scelta) {
        boolean prima = riempimento;
        riempimento = true;
        try {
            k.removeAllItems();
            for (String x : voci) k.addItem(x);
            if (!voci.contains(scelta)) k.addItem(scelta);
            k.setSelectedItem(scelta);
        } finally {
            riempimento = prima;
        }
    }

    /** Il primo componente parte dal bordo, a differenza di un {@code FlowLayout}. */
    private static JPanel InFila(int distanza, JComponent... componenti) {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.X_AXIS));
        for (int i = 0; i < componenti.length; i++) {
            if (i > 0) p.add(Box.createHorizontalStrut(distanza));
            componenti[i].setMaximumSize(componenti[i].getPreferredSize());
            p.add(componenti[i]);
        }
        return p;
    }

    private static void Largo(JComponent k, int larghezza) {
        if (k.getPreferredSize().width == larghezza) return;
        Dimension d = new Dimension(larghezza, k.getPreferredSize().height);
        k.setPreferredSize(d);
        k.setMaximumSize(d);
        k.revalidate();
    }

    private JComponent Piede() {
        JButton aliquote = SezioniUI.Leggero("Dividi per aliquota", "Euro", "Le plusvalenze di queste righe divise per aliquota, 26% e 33%", azioni::Aliquote);
        c.righe.setFont(MascheraUI.EtichettaPiccola(" ").getFont());
        c.righe.setForeground(MascheraUI.ColoreSecondario());
        c.righe.setBorder(null);
        nomeDerivati.setToolTipText("I redditi da derivati stanno a parte dalle plusvalenze delle cripto-attività");
        JPanel numeri = Fila(8, MascheraUI.EtichettaPiccola("Plusvalenza cripto"), plusvalenza, (JComponent) Box.createHorizontalStrut(8), nomeDerivati, derivati, (JComponent) Box.createHorizontalStrut(4), aliquote);
        return Riquadro(new DueEstremi(c.righe, numeri), 4);
    }

    private void Azioni() {
        filtri.addActionListener(e -> c.filtri.doClick(0));
        colonne.addActionListener(e -> c.colonne.doClick(0));
        scam.addActionListener(e -> azioni.NascondiScam(scam.isSelected()));
        commissioniInRiga.addActionListener(e -> azioni.CommissioniInRiga(commissioniInRiga.isSelected()));
        posizione.addActionListener(e -> Sposta(dove == Posizione.DESTRA ? Posizione.BASSO : Posizione.DESTRA));
        allarga.addActionListener(e -> Nascondi(!nascosta));
        salva.addActionListener(e -> c.salva.doClick(0));
        annulla.addActionListener(e -> c.annulla.doClick(0));
        ricalcola.addActionListener(e -> c.ricalcola.doClick(0));
        mostraDaSalvare.addActionListener(e -> azioni.MostraDaSalvare(differenze.DaVedere()));
        SchedaUI.Primario(salva, "Salva", "Salva", "Scrive i movimenti nell'archivio");
        salva.setPreferredSize(null);
        salva.setPreferredSize(new Dimension(salva.getPreferredSize().width + 12, 34));
        c.salva.addPropertyChangeListener("enabled", e -> AggiornaDaSalvare());
        classifica.addActionListener(e -> azioni.Classifica(IdScelti()));
        prezzo.addActionListener(e -> {
            List<String> l = IdScelti();
            if (!l.isEmpty()) azioni.ScriviPrezzo(l.get(0));
        });
        saldi.addActionListener(e -> azioni.SaldiNegativi());
        modifica.addActionListener(e -> c.modifica.doClick(0));
        elimina.addActionListener(e -> c.elimina.doClick(0));
        altre.addActionListener(e -> {
            int r = c.elenco.getSelectedRow();
            if (r < 0) return;
            Rectangle q = c.elenco.getCellRect(r, 0, true);
            //lo stesso evento del tasto destro sulla riga scelta: il menu si apre dove sta il puntatore, cioè sul pulsante
            azioni.Menu(new MouseEvent(c.elenco, MouseEvent.MOUSE_RELEASED, System.currentTimeMillis(), 0, q.x + 2, q.y + 2, 1, true, MouseEvent.BUTTON3));
        });
    }

    // ------------------------------------------------------------------------------------------------ dove sta la scheda

    private void LeggiPreferenze() {
        if (DatabaseH2.connectionPersonale == null) return;
        dove = Posizione.DESTRA.name().equals(DatabaseH2.Pers_Opzioni_Leggi(OPZIONE_POSIZIONE)) ? Posizione.DESTRA : Posizione.BASSO;
        nascosta = "SI".equals(DatabaseH2.Pers_Opzioni_Leggi(OPZIONE_NASCOSTA));
        larghezza = Misura(DatabaseH2.Pers_Opzioni_Leggi(OPZIONE_LARGHEZZA));
        altezza = Misura(DatabaseH2.Pers_Opzioni_Leggi(OPZIONE_ALTEZZA));
    }

    private static int Misura(String s) {
        try {
            int n = s == null ? 0 : Integer.parseInt(s.trim());
            return n < 100 || n > 5000 ? 0 : n;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static void Ricorda(String opzione, String valore) {
        if (DatabaseH2.connectionPersonale != null) DatabaseH2.Pers_Opzioni_Scrivi(opzione, valore);
    }

    /** Alla chiusura del programma: le due misure si scrivono solo se l'utente le ha cambiate. */
    void SalvaMisure() {
        if (larghezza > 0) Ricorda(OPZIONE_LARGHEZZA, String.valueOf(larghezza));
        if (altezza > 0) Ricorda(OPZIONE_ALTEZZA, String.valueOf(altezza));
    }

    void Sposta(Posizione nuova) {
        dove = nuova;
        Ricorda(OPZIONE_POSIZIONE, nuova.name());
        Disponi();
        AggiornaScheda();
        MostraScelta();
    }

    void Nascondi(boolean si) {
        nascosta = si;
        Ricorda(OPZIONE_NASCOSTA, si ? "SI" : "NO");
        Disponi();
        AggiornaScheda();
        MostraScelta();
    }

    private void PreparaDettagli() {
        dettagli.setBorder(BorderFactory.createEmptyBorder());
        dettagli.setOpaque(false);
        dettagli.getViewport().setOpaque(false);
        dettagli.getVerticalScrollBar().setUnitIncrement(24);
        dettagli.setMinimumSize(new Dimension(250, 120));
        sinistra.setMinimumSize(new Dimension(300, 140));
        divisore.setBorder(BorderFactory.createEmptyBorder());
        divisore.setOpaque(false);
        divisore.setContinuousLayout(true);
        divisore.setDividerSize(DIVISORE);
        //la pagina cambia misura prima del divisore: il punto si sa solo quando ce l'ha anche lui
        divisore.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                Misure();
            }
        });
        //solo quando lo sposta l'utente: JSplitPane cambia il punto anche da sé, a ogni disposizione
        if (divisore.getUI() instanceof javax.swing.plaf.basic.BasicSplitPaneUI ui) ui.getDivider().addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseReleased(MouseEvent e) {
                RicordaMisura();
            }
        });
    }

    /** Da qui in avanti vale la misura scelta dall'utente, una per posizione. */
    void RicordaMisura() {
        int resta = Spazio() - divisore.getDividerLocation() - DIVISORE;
        if (nascosta || resta < 100) return;
        if (dove == Posizione.DESTRA) larghezza = resta;
        else altezza = resta;
    }

    private int Spazio() {
        return dove == Posizione.DESTRA ? divisore.getWidth() : divisore.getHeight();
    }

    /** Rimette tabella e scheda come dicono {@link #dove} e {@link #nascosta}. */
    private void Disponi() {
        contenuto.removeAll();
        if (nascosta) {
            divisore.setLeftComponent(null);
            divisore.setRightComponent(null);
            contenuto.add(sinistra, BorderLayout.CENTER);
        } else {
            divisore.setOrientation(dove == Posizione.DESTRA ? JSplitPane.HORIZONTAL_SPLIT : JSplitPane.VERTICAL_SPLIT);
            divisore.setLeftComponent(sinistra);
            divisore.setRightComponent(dettagli);
            schede.setLayout(dove == Posizione.DESTRA ? new Pila(10) : new Affiancate(12));
            contenuto.add(divisore, BorderLayout.CENTER);
        }
        Pulsante(allarga, nascosta ? "Mostra la scheda" : "Allarga la tabella", nascosta ? "Dettagli" : "FrecceContrapposte",
                nascosta ? "Mostra di nuovo la scheda del movimento scelto" : "Nasconde la scheda del movimento e lascia tutto lo spazio alle colonne");
        Pulsante(posizione, dove == Posizione.DESTRA ? "Scheda in basso" : "Scheda a destra", dove == Posizione.DESTRA ? "SchedaSotto" : "SchedaDestra",
                dove == Posizione.DESTRA ? "Sposta la scheda del movimento sotto la tabella, che diventa larga quanto la finestra" : "Sposta la scheda del movimento a destra della tabella, che mostra più righe");
        posizione.setVisible(!nascosta);
        contenuto.revalidate();
        contenuto.repaint();
        Misure();
        //il divisore ha una misura solo dopo la disposizione
        SwingUtilities.invokeLater(this::Misure);
    }

    private static void Pulsante(JButton b, String testo, String icona, String suggerimento) {
        b.setText(testo);
        b.putClientProperty(TESTO, testo);
        Icone.Imposta(b, icona);
        b.setToolTipText(suggerimento);
        Icone.AdattaIconeAlTema(b);
    }

    /** Riquadri compatti su una pagina bassa, nomi corti su una stretta, e il divisore dove la scheda ha la sua misura. */
    private void Misure() {
        int w = c.pannello.getWidth(), h = c.pannello.getHeight();
        if (w <= 0 || h <= 0) return;
        boolean compatta = h < PAGINA_BASSA && dove == Posizione.BASSO && !nascosta, corta = w < (compatta ? 1500 : 1250);
        for (Carta k : carte.values()) k.Misura(compatta, corta);
        AdattaBarra(w - c.pannello.getInsets().left - c.pannello.getInsets().right);
        if (!nascosta && Spazio() > 0) {
            int voluta = dove == Posizione.DESTRA ? larghezza > 0 ? larghezza : w < 1450 ? STRETTA : LARGA : altezza > 0 ? altezza : h < PAGINA_BASSA ? BASSA : ALTA;
            int minimo = dove == Posizione.DESTRA ? sinistra.getMinimumSize().width : sinistra.getMinimumSize().height;
            int punto = Math.max(minimo, Spazio() - voluta - DIVISORE);
            if (divisore.getDividerLocation() != punto) divisore.setDividerLocation(punto);
        }
        AdattaScorrimento();
        if (costoAccanto != null && costoAccanto != CostoAccanto()) AggiornaScheda();
    }

    /**
     * La riga dei filtri non va a capo finché può, così la tabella tiene la sua altezza: prima i tre pulsanti della tabella restano con la sola icona (il
     * suggerimento dice che cosa fanno), poi si accorciano i filtri, poi resta con l'icona anche <i>Altri filtri</i>.
     */
    private void AdattaBarra(int spazio) {
        for (int passo = 0; passo < 4; passo++) {
            for (JButton b : List.of(colonne, posizione, allarga, filtri)) {
                String testo = String.valueOf(b.getClientProperty(TESTO));
                b.setText(passo < (b == filtri ? 3 : 1) ? testo : "");
                b.getAccessibleContext().setAccessibleName(testo);
            }
            Largo(c.cerca, passo == 3 ? 100 : passo == 2 ? 130 : 210);
            Largo(walletCombo, passo >= 2 ? 145 : 180);
            Largo(monetaCombo, passo >= 2 ? 125 : 150);
            //un BoxLayout si ricorda le misure finché il suo pannello non è di nuovo valido, e qui cambiano prima
            comandi.invalidate();
            if (DueEstremi.Insieme(comandi, vista) <= spazio) return;
        }
    }

    Posizione Dove() {
        return dove;
    }

    boolean Nascosta() {
        return nascosta;
    }

    /** Le schede una accanto all'altra, larghe uguali: quelle nascoste non occupano spazio. */
    private static final class Affiancate implements LayoutManager {
        private final int distanza;

        Affiancate(int distanza) {
            this.distanza = distanza;
        }

        private static List<Component> Visibili(Container k) {
            List<Component> l = new ArrayList<>();
            for (Component x : k.getComponents()) if (x.isVisible()) l.add(x);
            return l;
        }

        /** Quante colonne occupa: i campi del movimento ne hanno due. */
        private static int Peso(Component x) {
            return x instanceof JComponent j && j.getClientProperty("peso") instanceof Integer i ? i : 1;
        }

        @Override
        public void addLayoutComponent(String nome, Component x) {
        }

        @Override
        public void removeLayoutComponent(Component x) {
        }

        @Override
        public Dimension preferredLayoutSize(Container k) {
            int alta = 0;
            for (Component x : Visibili(k)) alta = Math.max(alta, x.getPreferredSize().height);
            return new Dimension(200, alta);
        }

        @Override
        public Dimension minimumLayoutSize(Container k) {
            return preferredLayoutSize(k);
        }

        @Override
        public void layoutContainer(Container k) {
            List<Component> l = Visibili(k);
            if (l.isEmpty()) return;
            int pesi = 0;
            for (Component x : l) pesi += Peso(x);
            int una = Math.max(60, (k.getWidth() - distanza * (pesi - 1)) / pesi), x = 0;
            for (Component y : l) {
                int larga = una * Peso(y) + distanza * (Peso(y) - 1);
                y.setBounds(x, 0, larga, y.getPreferredSize().height);
                x += larga + distanza;
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ riquadri

    /** Un riquadro in alto: nome, quanti movimenti e un numero in euro. Su una pagina bassa resta una riga sola. */
    private static final class Carta extends JToggleButton {
        private static final long serialVersionUID = 1L;
        private final Famiglia famiglia;
        private final JLabel nome = Grande(" ", 0f), numero = Grande("0", 5f), sotto = MascheraUI.EtichettaPiccola(" ");
        private Boolean compatta;

        Carta(Famiglia famiglia) {
            this.famiglia = famiglia;
            Color acceso = com.formdev.flatlaf.FlatLaf.isLafDark() ? new Color(0x3D7DCA) : new Color(0x1F6FC4);
            putClientProperty("JButton.buttonType", "square");
            putClientProperty("FlatLaf.style", "background: " + Esa(MascheraUI.ColoreScheda()) + "; borderColor: " + Esa(MascheraUI.ColoreBordo())
                    + "; selectedBackground: " + Esa(Misto(MascheraUI.ColoreScheda(), Accento(), 0.86)) + "; selectedBorderColor: " + Esa(acceso) + "; margin: 6,12,6,12");
            Misura(false, false);
        }

        void Misura(boolean compatta, boolean corta) {
            nome.setText(corta ? famiglia.corto : famiglia.nome);
            if (this.compatta != null && this.compatta == compatta) return;
            this.compatta = compatta;
            removeAll();
            setLayout(new BorderLayout(6, 1));
            Font f = UIManager.getFont("Label.font");
            numero.setFont(f.deriveFont(Font.BOLD, f.getSize2D() + (compatta ? 1f : 5f)));
            add(nome, compatta ? BorderLayout.CENTER : BorderLayout.NORTH);
            add(numero, compatta ? BorderLayout.EAST : BorderLayout.CENTER);
            if (!compatta) add(sotto, BorderLayout.SOUTH);
            revalidate();
            repaint();
        }

        void Mostra(Conteggio k) {
            numero.setText(Principale_TransazioniVista.Numero(k.quanti()));
            sotto.setText(k.Sotto(famiglia));
            setToolTipText(famiglia.nome + ", " + sotto.getText());
            getAccessibleContext().setAccessibleName(famiglia.nome + ", " + numero.getText() + ", " + sotto.getText());
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(110, getLayout().preferredLayoutSize(this).height);
        }

        @Override
        public Dimension getMinimumSize() {
            return new Dimension(60, getPreferredSize().height);
        }
    }

    /**
     * Conteggi, totali e filtri attivi, dopo ogni cambio di filtro.
     *
     * @param base i movimenti che passano tutti i filtri tranne il riquadro
     * @param mostrati quelli della tabella, senza le commissioni che stanno nella loro riga
     * @param righe il testo a sinistra dei totali
     * @param attivi i filtri attivi, tranne il riquadro
     */
    void Aggiorna(Collection<String[]> base, Collection<String[]> mostrati, String righe, List<Principale_FiltriMovimenti.RigaFiltro> attivi) {
        Map<Famiglia, Conteggio> conti = Principale_TransazioniVista.Conta(base, commissioni);
        List<String[]> sommati = commissioni.Con(mostrati);
        conti.forEach((f, k) -> carte.get(f).Mostra(k));
        Carta accesa = carte.get(FamigliaScelta());
        if (!accesa.isSelected()) accesa.setSelected(true);
        Importo(plusvalenza, Principale_TransazioniVista.Plusvalenza(sommati));
        BigDecimal der = Principale_TransazioniVista.RedditoDerivati(sommati);
        Importo(derivati, der);
        boolean conDerivati = der.signum() != 0 || conti.get(Famiglia.DERIVATI).quanti() > 0;
        derivati.setVisible(conDerivati);
        nomeDerivati.setVisible(conDerivati);
        c.righe.setText(righe);
        Gettoni(attivi);
        c.campi.repaint();
        carteCorpo.show(corpo, Principale.MappaCryptoWallet.isEmpty() ? VUOTO : DATI);
        filaCarte.setVisible(!Principale.MappaCryptoWallet.isEmpty());
        barra.setVisible(!Principale.MappaCryptoWallet.isEmpty());
        if (c.elenco.getSelectedRow() < 0) AggiornaScheda();
    }

    private static void Importo(JLabel l, BigDecimal b) {
        l.setText(Principale_TransazioniVista.Euro(b));
        l.setForeground(b.signum() < 0 ? Principale_GiacenzeaData_Maschera.Rosso() : b.signum() > 0 ? Principale_GiacenzeaData_Maschera.Verde() : UIManager.getColor("Label.foreground"));
    }

    /** I filtri attivi, ognuno con il suo modo di toglierlo. */
    private void Gettoni(List<Principale_FiltriMovimenti.RigaFiltro> attivi) {
        gettoni.removeAll();
        gettoni.setVisible(!attivi.isEmpty());
        filtri.setToolTipText(c.filtri.getToolTipText());
        if (!attivi.isEmpty()) {
            gettoni.add(MascheraUI.EtichettaPiccola("Filtri attivi"));
            for (Principale_FiltriMovimenti.RigaFiltro f : attivi) gettoni.add(Gettone(f));
            gettoni.add(SezioniUI.Leggero("Azzera tutti", "ImbutoX", "Toglie tutti i filtri, anche il riquadro scelto in alto", () -> c.azzera.doClick(0)));
        }
        gettoni.revalidate();
        gettoni.repaint();
    }

    private JButton Gettone(Principale_FiltriMovimenti.RigaFiltro f) {
        String valori = f.Nome().equals("Wallet") ? Wallet(f.Valori()) : f.Nome().equals("Gruppo di wallet") ? Gruppo(f.Valori()) : f.Valori(), intero = f.Nome() + (valori.isEmpty() ? "" : ": " + valori);
        JButton b = new JButton(intero.length() > 60 ? intero.substring(0, 58) + "…" : intero, new FlatSVGIcon("Images/Chiudi.svg", 12, 12));
        b.putClientProperty("html.disable", Boolean.TRUE);
        b.setHorizontalTextPosition(SwingConstants.LEFT);
        b.setIconTextGap(8);
        Color fondo = Misto(MascheraUI.ColoreScheda(), Accento(), 0.82);
        b.putClientProperty("FlatLaf.style", "arc: 999; background: " + Esa(fondo) + "; borderColor: " + Esa(Misto(MascheraUI.ColoreBordo(), Accento(), 0.4)) + "; margin: 2,10,2,10");
        b.setToolTipText(Suggerimento("Toglie il filtro " + intero));
        //dopo l'evento: togliere un filtro rifà questa fila mentre il clic è ancora in corso
        b.addActionListener(e -> SwingUtilities.invokeLater(f.Rimuovi()));
        return b;
    }

    /** Il nome che l'utente ha dato a un gruppo, letto dalle voci della tendina. */
    private String Gruppo(String gruppo) {
        for (String voce : azioni.VociWallet()) if (Principale_FiltriMovimenti.GruppoDaVoceWallet(voce).equals(gruppo)) return NomeVoce(voce).replaceFirst("^Gruppo ", "");
        return gruppo;
    }

    /** Le due tendine seguono i filtri, chiunque li cambi. */
    void ImpostaFiltri(Principale_FiltriMovimenti.FiltriMovimenti f) {
        Riempi(walletCombo, azioni.VociWallet(), f.Wallet());
        Riempi(monetaCombo, List.of(Principale_FiltriMovimenti.TUTTI), f.Token());
        scam.setSelected(f.NascondiTokenScam());
    }

    // ------------------------------------------------------------------------------------------------ da salvare e da ricalcolare

    /** L'avviso con quello che cambia salvando. Il confronto costa quanto leggere l'archivio, quindi si fa solo con la scheda a video. */
    void AggiornaDaSalvare() {
        boolean si = c.salva.isEnabled();
        if (!si) {
            differenze = new MovimentiDaSalvare.Differenze(Set.of(), Set.of(), 0);
            daSalvare.Mostra("", "");
            if (Filtri().containsKey(FILTRO_DA_SALVARE)) {
                Tabelle.Tabelle_RimuoviFiltroRiga(c.elenco, FILTRO_DA_SALVARE, c.cerca.getText());
                azioni.FiltriCambiati();
            }
            return;
        }
        if (!c.pannello.isShowing()) return;
        differenze = MovimentiDaSalvare.Confronta(Principale.MappaCryptoWallet.values());
        String t = differenze.Testo();
        daSalvare.Mostra("Ci sono modifiche da salvare", (t.isEmpty() ? "I movimenti sono gli stessi, cambiano i valori calcolati o altri dati del programma." : t + ".")
                + " Se chiudi il programma senza salvare vanno perse.");
        mostraDaSalvare.setVisible(!differenze.DaVedere().isEmpty());
        alto.revalidate();
    }

    /** Con il calcolo manuale: i numeri a video sono di prima delle ultime modifiche. */
    void DaRicalcolare(boolean si) {
        daRicalcolare.Mostra(si ? "Le plusvalenze sono da ricalcolare" : "", si ? "I movimenti sono cambiati dopo l'ultimo calcolo." : "");
        alto.revalidate();
    }

    // ------------------------------------------------------------------------------------------------ elenco

    private void PreparaElenco() {
        JTable t = c.elenco;
        SchedaUI.PreparaElenco(t, ALTEZZA_INTESTAZIONE);
        AdattaAltezza();
        t.putClientProperty(Tabelle.PROP_FILTRO_SU_ALTRA_COLONNA, MONETA_DI);
        t.putClientProperty(Tabelle.PROP_FILTRO_DOPO, FILTRO_FAMIGLIA);
        Tabelle.Tabelle_ImpostaEtichettaFiltro(t, 3, this::Wallet);
        Tabelle.Tabelle_ImpostaEtichettaFiltro(t, 5, Principale_TransazioniVista::Tipo);
        TableCellRenderer base = t.getDefaultRenderer(Object.class), testa = t.getTableHeader().getDefaultRenderer();
        Disegno d = new Disegno(base);
        t.setDefaultRenderer(Object.class, d);
        t.setDefaultRenderer(Double.class, d);
        t.getTableHeader().setDefaultRenderer((tab, valore, scelta, fuoco, riga, colonna) -> {
            Component x = testa.getTableCellRendererComponent(tab, valore, scelta, fuoco, riga, colonna);
            if (x instanceof JLabel l) Intestazione(l, tab.convertColumnIndexToModel(colonna));
            return x;
        });
        t.setTransferHandler(new Copia());
        t.addPropertyChangeListener("rowSorter", e -> SeguiOrdine());
        SeguiOrdine();
        //anche una selezione fatta dal programma o persa con un filtro deve arrivare alla scheda, non solo il clic
        t.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) return;
            aperta = null;
            AggiornaScheda();
        });
        c.scrollElenco.getViewport().addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                AdattaScorrimento();
            }
        });
    }

    private static boolean ADestra(int modello) {
        return QUANTITA.contains(modello) || EURO.contains(modello) || RISULTATO.contains(modello);
    }

    /** Il titolo sta dalla parte dei suoi valori, con la somma sotto. */
    private static void Intestazione(JLabel l, int modello) {
        String x = l.getText();
        boolean destra = ADestra(modello);
        if (x != null && x.regionMatches(true, 0, "<html>", 0, 6)) {
            x = x.substring(6, x.length() - (x.toLowerCase().endsWith("</html>") ? 7 : 0)).replace("Somma: ", "");
            if (destra && !QUANTITA.contains(modello)) x = x.replace("</small>", " €</small>");
            l.setText("<html><div style='text-align:" + (destra ? "right" : "left") + "'>" + x + "</div></html>");
        }
        l.setHorizontalAlignment(destra ? SwingConstants.RIGHT : SwingConstants.LEFT);
        l.setHorizontalTextPosition(SwingConstants.LEFT);
        l.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, MascheraUI.ColoreBordo()), BorderFactory.createEmptyBorder(2, 8, 2, 8)));
    }

    /** Dopo {@link LayoutColonneMovimenti#applica}, che ricrea le colonne: titoli brevi e larghezza. */
    void ColonneCambiate() {
        for (int i = 0; i < c.elenco.getColumnCount(); i++) {
            TableColumn k = c.elenco.getColumnModel().getColumn(i);
            String titolo = LayoutColonneMovimenti.TITOLI_MOVIMENTI.get(k.getModelIndex());
            if (titolo != null) k.setHeaderValue(titolo);
        }
        AdattaAltezza();
        AdattaScorrimento();
        Tabelle.Tabelle_getSommeColonne(c.elenco);
        c.elenco.getTableHeader().repaint();
        c.elenco.repaint();
    }

    /** Le righe sono alte solo se almeno una moneta sta sotto la sua quantità: con le monete nelle loro colonne bastano quelle basse. */
    private void AdattaAltezza() {
        boolean sotto = MONETA_DI.values().stream().anyMatch(m -> !InVista(m));
        int alta = sotto ? Math.max(SchedaUI.AltezzaRiga(c.elenco), CellaQuantita.Altezza(c.elenco)) : SchedaUI.AltezzaRiga(c.elenco);
        if (c.elenco.getRowHeight() == alta) return;
        c.elenco.setRowHeight(alta);
        Intestazioni();
        MostraScelta();
    }

    private boolean RigheAlte() {
        return c.elenco.getRowHeight() >= CellaQuantita.Altezza(c.elenco);
    }

    // ------------------------------------------------------------------------------------------------ gli scambi con più monete

    private void SeguiOrdine() {
        var o = c.elenco.getRowSorter();
        if (o == null) return;
        o.removeRowSorterListener(ordine);
        o.addRowSorterListener(ordine);
    }

    /** Un filtro o un altro ordine cambiano le righe vicine. La tabella riceve l'evento dopo di noi, quindi le sue righe si guardano quando ha finito. */
    private void IntestazioniInCoda() {
        if (caricamento || intestazioniInCoda || multipli.isEmpty()) return;
        intestazioniInCoda = true;
        SwingUtilities.invokeLater(() -> {
            intestazioniInCoda = false;
            Intestazioni();
        });
    }

    /**
     * L'intestazione sta sopra uno scambio solo se le sue righe si vedono tutte e una sotto l'altra: con un filtro che ne nasconde una, o un altro ordine, direbbe
     * qualcosa che lì sotto non c'è. Resta scritto su ogni riga che è una parte. Non è una riga in più: è la prima dello scambio che diventa più alta.
     */
    private void Intestazioni() {
        if (caricamento || multipli.isEmpty() && prime.isEmpty()) return;
        JTable t = c.elenco;
        int righe = t.getRowCount();
        Set<String> tutte = new HashSet<>(), prima = new HashSet<>();
        for (int r = 0; r < righe;) {
            List<String[]> l = multipli.get(Id(r));
            int fine = r + 1;
            while (l != null && fine < righe && multipli.get(Id(fine)) == l) fine++;
            if (l != null && fine - r == l.size()) {
                prima.add(Id(r));
                for (int k = r; k < fine; k++) tutte.add(Id(k));
            }
            r = fine;
        }
        intere = tutte;
        prime = prima;
        int bassa = t.getRowHeight(), alta = bassa + CellaConIntestazione.Altezza(t);
        for (int r = 0; r < righe; r++) {
            int h = prima.contains(Id(r)) ? alta : bassa;
            if (t.getRowHeight(r) != h) t.setRowHeight(r, h);
        }
        t.repaint();
    }

    /**
     * Prima di svuotare la tabella. Con righe di altezza diversa Swing sposta tutte le altezze a ogni riga aggiunta: 28.000 righe impiegavano più di un minuto. Con
     * l'altezza uguale per tutte non ne tiene nessuna.
     */
    private void TogliIntestazioni() {
        if (prime.isEmpty()) return;
        intere = prime = Set.of();
        c.elenco.setRowHeight(c.elenco.getRowHeight());
    }

    /** Dove sta il testo dell'intestazione: il tratto più largo di colonne vicine che non hanno un totale. @return la prima colonna e quella dopo l'ultima */
    private int[] TrattoDelTesto() {
        var k = c.elenco.getColumnModel();
        int[] meglio = {0, 0};
        int larga = -1;
        for (int i = 0; i < k.getColumnCount();) {
            int fine = i, w = 0;
            while (fine < k.getColumnCount() && !Principale_ScambiMultipliVista.ConTotale(k.getColumn(fine).getModelIndex())) w += k.getColumn(fine++).getWidth();
            if (w > larga && fine > i) {
                larga = w;
                meglio = new int[] {i, fine};
            }
            i = Math.max(fine, i + 1);
        }
        return meglio;
    }

    /** Se le colonne scelte non stanno nemmeno alle larghezze minime la tabella scorre in orizzontale, invece di nascondere le ultime. */
    private void AdattaScorrimento() {
        int spazio = c.scrollElenco.getViewport().getWidth();
        if (spazio > 0) {
            boolean predefinite = LayoutColonneMovimenti.daTabella(c.elenco).Predefinito();
            boolean inPiu = InVista(LayoutColonneMovimenti.COLONNA_COMMISSIONI);
            //con una colonna in più i caratteri grandi stringerebbero anche la data
            double scala = inPiu ? Math.max(1, c.elenco.getFont().getSize2D() / 12) : 1;
            Comprimi(17, predefinite && spazio < (1080 + (inPiu ? 106 : 0)) * scala);
            Comprimi(44, predefinite && spazio < (990 + (inPiu ? 106 : 0)) * scala);
        }
        SchedaUI.AdattaScorrimento(c.elenco, c.scrollElenco, ALTEZZA_INTESTAZIONE);
    }

    /**
     * Con le colonne predefinite, su una tabella stretta due lasciano il posto alle altre: il loro valore è nella scheda del movimento. Restano
     * nella tabella con larghezza zero, quindi il layout salvato non le perde. Chi ha scelto le sue colonne le vede sempre tutte.
     */
    private void Comprimi(int modello, boolean si) {
        int i = c.elenco.convertColumnIndexToView(modello);
        if (i < 0) return;
        TableColumn k = c.elenco.getColumnModel().getColumn(i);
        if (si == (k.getMaxWidth() == 0)) return;
        if (si) {
            compresse.put(modello, new int[] {k.getMinWidth(), k.getPreferredWidth()});
            SchedaUI.Nascondi(c.elenco, modello);
            return;
        }
        int[] prima = compresse.getOrDefault(modello, new int[] {60, 100});
        k.setMaxWidth(2000);
        k.setMinWidth(prima[0]);
        k.setPreferredWidth(prima[1]);
    }

    private boolean InVista(int modello) {
        return c.elenco.convertColumnIndexToView(modello) >= 0;
    }

    private String Id(int rigaVista) {
        return String.valueOf(c.elenco.getModel().getValueAt(c.elenco.convertRowIndexToModel(rigaVista), 0));
    }

    /** I movimenti della scheda: quelli delle righe scelte, oppure la commissione aperta. */
    List<String> IdScelti() {
        if (aperta != null) return List.of(aperta);
        List<String> l = new ArrayList<>();
        for (int r : c.elenco.getSelectedRows()) l.add(Id(r));
        return l;
    }

    /**
     * Da chiamare prima di togliere filtro e ordinamento e di svuotare la tabella: ricorda i movimenti scelti e dove stavano a video.
     *
     * @param costruisce falso quando la scheda non è a video e le righe si rifaranno al ritorno: la scelta aspetta fino ad allora
     */
    void InizioCaricamento(boolean costruisce) {
        caricamento = costruisce;
        boolean giaRicordata = inSospeso;
        inSospeso = !costruisce;
        List<String> scelti = IdScelti();
        aperta = null;
        commissioni = Quadro.VUOTO;
        c.elenco.putClientProperty(Tabelle.PROP_RIGHE_NASCOSTE_DA, null);
        if (giaRicordata) {
            TogliIntestazioni();
            return;
        }
        sceltiPrima.clear();
        sceltiPrima.addAll(scelti);
        JViewport v = c.scrollElenco.getViewport();
        posizionePrima = new Point(v.getViewPosition());
        int prima = c.elenco.getSelectedRow();
        distanzaPrima = null;
        if (prima >= 0) {
            int d = c.elenco.getCellRect(prima, 0, true).y - posizionePrima.y;
            if (d >= 0 && d < v.getExtentSize().height) distanzaPrima = d;
        }
        //al ritorno i filtri possono essere altri: si ritrova il movimento scelto, non il punto dello scorrimento
        if (!costruisce) {
            posizionePrima = new Point();
            if (prima >= 0 && distanzaPrima == null) distanzaPrima = v.getExtentSize().height / 3;
        }
        TogliIntestazioni();
    }

    /** Da chiamare sempre alla fine: se il caricamento si è interrotto con un errore, la scheda torna a seguire la tabella. */
    void CaricamentoFinito() {
        if (!caricamento) return;
        caricamento = false;
        AggiornaScheda();
    }

    /**
     * Da chiamare dopo aver riempito, filtrato e ordinato la tabella. I movimenti scelti prima restano scelti e allo stesso punto dello
     * schermo, anche quando una modifica della data ne ha cambiato l'ID.
     */
    void FineCaricamento(Map<String, String> nomiWallet) {
        nomi = nomiWallet;
        try {
            Seleziona(sceltiPrima);
        } finally {
            caricamento = false;
        }
        multipli = ScambiMultipli.DellArchivio();
        Intestazioni();
        AggiornaDaSalvare();
        AggiornaScheda();
        SwingUtilities.invokeLater(() -> {
            JViewport v = c.scrollElenco.getViewport();
            c.scrollElenco.validate();
            int r = c.elenco.getSelectedRow(), massimo = Math.max(0, c.elenco.getHeight() - v.getExtentSize().height);
            int y = r >= 0 && distanzaPrima != null ? c.elenco.getCellRect(r, 0, true).y - distanzaPrima : posizionePrima.y;
            v.setViewPosition(new Point(Math.min(posizionePrima.x, Math.max(0, c.elenco.getWidth() - v.getExtentSize().width)), Math.max(0, Math.min(y, massimo))));
        });
    }

    private void Seleziona(Collection<String> id) {
        if (id.isEmpty()) return;
        Set<String> cercati = new HashSet<>(id);
        MovimentiStorico.IdCambiati().forEach((nuovo, vecchio) -> {
            if (id.contains(vecchio)) cercati.add(nuovo);
        });
        var selezione = c.elenco.getSelectionModel();
        selezione.setValueIsAdjusting(true);
        for (int r = 0; r < c.elenco.getRowCount(); r++) if (cercati.contains(Id(r))) selezione.addSelectionInterval(r, r);
        String commissione = null;
        //una commissione che ora sta nella riga del suo movimento: si sceglie quello, e se era la sola resta aperta lei
        for (String x : cercati) {
            int riga = RigaDi(x);
            if (riga < 0) continue;
            selezione.addSelectionInterval(riga, riga);
            commissione = x;
        }
        selezione.setValueIsAdjusting(false);
        if (id.size() == 1 && c.elenco.getSelectedRowCount() == 1) aperta = commissione;
    }

    /** La riga a video che porta una commissione, -1 se non ce n'è una. */
    private int RigaDi(String commissione) {
        List<String> suoi = commissioni.MovimentiDi(commissione);
        if (!suoi.isEmpty()) for (int r = 0; r < c.elenco.getRowCount(); r++) if (suoi.contains(Id(r))) return r;
        return -1;
    }

    /** Sceglie un movimento della tabella e lo porta a video, una commissione anche se sta nella riga di un altro. Falso se i filtri lo nascondono. */
    boolean Mostra(String id) {
        for (int r = 0; r < c.elenco.getRowCount(); r++) if (Id(r).equals(id)) return Mostra(r, null);
        int riga = RigaDi(id);
        return riga >= 0 && Mostra(riga, id);
    }

    private boolean Mostra(int riga, String commissione) {
        c.elenco.setRowSelectionInterval(riga, riga);
        if (aperta != null || commissione != null) Apri(commissione);
        MostraScelta();
        return true;
    }

    /** Apre la scheda di una commissione della riga scelta, {@code null} per tornare a quella del movimento. */
    private void Apri(String commissione) {
        aperta = commissione;
        AggiornaScheda();
    }

    private void MostraScelta() {
        SwingUtilities.invokeLater(() -> {
            int r = c.elenco.getSelectedRow();
            if (r < 0) return;
            c.scrollElenco.validate();
            Rectangle q = c.elenco.getCellRect(r, 0, true), v = c.elenco.getVisibleRect();
            if (q.y >= v.y && q.y + q.height <= v.y + v.height) return;
            c.elenco.scrollRectToVisible(new Rectangle(v.x, Math.max(0, q.y - v.height / 3), 1, v.height));
        });
    }

    /** Solo resa a video: il valore della cella nel modello non cambia mai. */
    final class Disegno implements TableCellRenderer {
        private final TableCellRenderer base;
        private final CellaPastiglia cella = new CellaPastiglia();
        private final CellaQuantita quantita = new CellaQuantita(), tipo = new CellaQuantita(true), due = new CellaQuantita();
        private final CellaConIntestazione insieme = new CellaConIntestazione();

        Disegno(TableCellRenderer base) {
            this.base = base;
        }

        @Override
        public Component getTableCellRendererComponent(JTable t, Object valore, boolean scelta, boolean fuoco, int riga, int colonna) {
            Component x = Cella(t, valore, scelta, riga, colonna);
            if (multipli.isEmpty() && commissioni.parti().isEmpty()) return x;
            String id = Id(riga);
            x = ConCommissioni(t, x, scelta, id, t.convertColumnIndexToModel(colonna));
            List<String[]> l = multipli.get(id);
            String[] v = l == null ? null : Principale.MappaCryptoWallet.get(id);
            return v == null ? x : NelloScambio(t, x, l, v, scelta, riga, colonna);
        }

        /** La colonna delle commissioni, e nei risultati quanto viene da loro: sotto il numero, come la moneta sotto la quantità. */
        private Component ConCommissioni(JTable t, Component x, boolean scelta, String id, int m) {
            boolean loro = m == LayoutColonneMovimenti.COLONNA_COMMISSIONI;
            List<Parte> l = loro || RISULTATO.contains(m) ? commissioni.Di(id) : List.of();
            if (l.isEmpty() || !(x instanceof JLabel y) || y.getIcon() != null) return x;
            String sotto;
            if (loro) {
                sotto = Principale_CommissioniInRiga.InBreve(l);
                y.setToolTipText("<html>" + Principale_ReportHtml.Html(Principale_CommissioniInRiga.PerEsteso(l)).replace("\n", "<br>") + "</html>");
            } else {
                BigDecimal sue = (m == 44 ? BigDecimal.ZERO : commissioni.Plusvalenza(id)).add(m == 19 ? BigDecimal.ZERO : commissioni.RedditoDerivati(id));
                if (sue.signum() == 0) return x;
                sotto = "comm. " + Principale_TransazioniVista.Euro(sue);
                y.setToolTipText(l.size() == 1 ? "Con la commissione, " + Principale_TransazioniVista.Euro(sue) : "Con le commissioni, " + Principale_TransazioniVista.Euro(sue));
            }
            if (!RigheAlte()) return x;
            due.Di(y.getText(), sotto, t.getFont(), y.getForeground(), scelta ? y.getForeground() : loro ? UIManager.getColor("Label.foreground") : MascheraUI.ColoreSecondario());
            due.setBackground(y.getBackground());
            due.setToolTipText(y.getToolTipText());
            return due;
        }

        /** La cella di una riga che è una parte di uno scambio con più monete: dice quale, e se lo scambio si vede per intero sta sotto la sua intestazione. */
        private Component NelloScambio(JTable t, Component x, List<String[]> l, String[] v, boolean scelta, int riga, int colonna) {
            int m = t.convertColumnIndexToModel(colonna);
            Color accento = scelta ? t.getSelectionForeground() : SezioniUI.Colore.BLU.Da();
            if (m == 5 && x instanceof JLabel y) {
                String parte = Principale_ScambiMultipliVista.Parte(l, v[0]);
                if (y.getIcon() == null && RigheAlte()) {
                    tipo.Di(y.getText(), parte, t.getFont(), y.getForeground(), accento);
                    tipo.setBackground(y.getBackground());
                    tipo.setToolTipText(y.getToolTipText());
                    x = tipo;
                } else y.setText(y.getText() + ", " + parte);
            } else if (QUANTITA.contains(m) && x instanceof JComponent y) {
                String tutto = Principale_ScambiMultipliVista.InTutto(l, v, m == 10, true);
                if (!tutto.isEmpty()) {
                    if (x == quantita) {
                        quantita.moneta.setText(tutto);
                        quantita.moneta.setForeground(accento);
                    }
                    y.setToolTipText(Suggerimento(Principale_TransazioniVista.Gamba(v, m == 10, true) + ", " + Principale_ScambiMultipliVista.InTutto(l, v, m == 10, false) + " in tutto lo scambio"));
                }
            }
            if (!intere.contains(v[0])) return x;
            if (!scelta) x.setBackground(SchedaUI.Sfuma(accento, 0.055));
            //l'altezza della riga arriva un attimo dopo il nuovo ordine: senza spazio l'intestazione coprirebbe la cella
            boolean prima = prime.contains(v[0]) && t.getRowHeight(riga) > t.getRowHeight();
            if (!prima && colonna != 0) return x;
            insieme.Di(x, colonna == 0 ? accento : null);
            if (prima) Intestazione(t, l, m, colonna);
            return insieme;
        }

        private void Intestazione(JTable t, List<String[]> l, int m, int colonna) {
            var k = t.getColumnModel();
            int larga = k.getColumn(colonna).getWidth(), da = 0;
            Color testo = UIManager.getColor("Label.foreground"), sfondo = SchedaUI.Sfuma(SezioniUI.Colore.BLU.Da(), com.formdev.flatlaf.FlatLaf.isLafDark() ? 0.27 : 0.15);
            java.awt.Font f = t.getFont().deriveFont(java.awt.Font.BOLD);
            int alta = CellaConIntestazione.Altezza(t);
            if (Principale_ScambiMultipliVista.ConTotale(m)) {
                Principale_ScambiMultipliVista.Totale x = Principale_ScambiMultipliVista.Totale(l, m, commissioni);
                insieme.Intestazione(x.testo(), true, f, x.segno() < 0 ? Principale_GiacenzeaData_Maschera.Rosso() : x.segno() > 0 ? Principale_GiacenzeaData_Maschera.Verde() : testo, sfondo, alta, 0, larga - 8);
                return;
            }
            int[] tratto = TrattoDelTesto();
            boolean qui = colonna >= tratto[0] && colonna < tratto[1];
            int tutto = 0;
            for (int i = tratto[0]; i < tratto[1]; i++) {
                if (i < colonna) da += k.getColumn(i).getWidth();
                tutto += k.getColumn(i).getWidth();
            }
            insieme.Intestazione(qui ? Principale_ScambiMultipliVista.Titolo(l, true) : "", false, f, testo, sfondo, alta, 10 - da, tutto - 18);
        }

        private Component Cella(JTable t, Object valore, boolean scelta, int riga, int colonna) {
            int m = t.convertColumnIndexToModel(colonna), r = t.convertRowIndexToModel(riga);
            String grezzo = valore == null ? "" : valore.toString();
            if (m == LayoutColonneMovimenti.COLONNA_DA_SISTEMARE) {
                cella.pastiglia.Di(grezzo, scelta ? t.getSelectionForeground() : Principale_GiacenzeaData_Maschera.Arancio());
                cella.pastiglia.setVisible(!grezzo.isEmpty());
                cella.setBackground(scelta ? Tabelle.SfondoSelezione(riga) : SfondoRiga(riga));
                return cella;
            }
            Component comp = base.getTableCellRendererComponent(t, m == 5 ? Principale_TransazioniVista.Tipo(grezzo) : m == 3 ? Wallet(grezzo) : valore == null ? "" : valore, scelta, false, riga, colonna);
            if (!(comp instanceof JLabel l)) return comp;
            //il problema lo dice la sua colonna: l'icona resta a chi l'ha tolta
            if (l.getIcon() != null && InVista(LayoutColonneMovimenti.COLONNA_DA_SISTEMARE)) l.setIcon(null);
            boolean destra = ADestra(m);
            l.setHorizontalAlignment(destra ? SwingConstants.RIGHT : SwingConstants.LEFT);
            l.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
            l.setFont(t.getFont());
            BigDecimal n = destra ? Principale_TransazioniVista.NumeroDi(grezzo) : null;
            String testo = l.getText(), intero = grezzo;
            Quanto due = null;
            boolean nft = false;
            if (QUANTITA.contains(m)) {
                String[] v = Principale.MappaCryptoWallet.get(String.valueOf(t.getModel().getValueAt(r, 0)));
                nft = v != null && "NFT".equalsIgnoreCase(v[m == 10 ? 9 : 12]);
                boolean conMoneta = !InVista(MONETA_DI.get(m));
                intero = v == null ? grezzo : Principale_TransazioniVista.Gamba(v, m == 10, true);
                due = v == null || !conMoneta ? null : Principale_TransazioniVista.InDuePezzi(v, m == 10);
                testo = v == null || grezzo.isBlank() ? grezzo : conMoneta ? "" : n == null ? testo : PosizioniLiquidita.TestoQuantita(v, m == 10) != null ? testo : Principale_RW_Vista.Quantita(n);
            } else if (destra) {
                testo = n == null ? grezzo : (n.signum() == 0 ? "-" : Principale_TransazioniVista.Euro(n)) + (testo.endsWith(" *") ? " *" : "");
                intero = testo;
            } else if (m == 8 || m == 11) testo = Principale_TransazioniVista.NomeInTabella(Principale_TransazioniVista.Moneta(grezzo), !grezzo.isBlank() && "NFT".equalsIgnoreCase(String.valueOf(t.getModel().getValueAt(r, m + 1))));
            //un nome di token che comincia con <html> resta testo: lo spazio davanti basta a non farlo interpretare
            l.setText(testo.regionMatches(true, 0, "<html", 0, 5) ? " " + testo : testo);
            l.setFont(FontApplicazione.PerTesto(l.getFont(), l.getText()));
            l.setToolTipText(Suggerimento(QUANTITA.contains(m) ? intero : m == 1 ? "" : destra ? "" : grezzo));
            if (!scelta) {
                int segno = RISULTATO.contains(m) && n != null ? n.signum() : 0;
                l.setBackground(SfondoRiga(riga));
                l.setForeground((m == 8 || m == 10) && !grezzo.isBlank() || segno < 0 ? Principale_GiacenzeaData_Maschera.Rosso() : (m == 11 || m == 13) && !grezzo.isBlank() || segno > 0 ? Principale_GiacenzeaData_Maschera.Verde()
                        : testo.equals("-") ? MascheraUI.ColoreSecondario() : UIManager.getColor("Label.foreground"));
            }
            NomiNFT.Nft collezione = due == null ? null : NomiNFT.Di(String.valueOf(t.getModel().getValueAt(r, MONETA_DI.get(m))));
            if (collezione != null) {
                //il nome accanto alla quantità, sotto restano il numero e il contratto
                String sotto = collezione.Sotto("NFT ", t.getFontMetrics(CellaQuantita.Piccolo(t.getFont())), t.getColumnModel().getColumn(colonna).getWidth() - 18);
                quantita.Di(due.numero() + " " + collezione.Sopra(), sotto, t.getFont(), l.getForeground(), scelta ? l.getForeground() : MascheraUI.ColoreSecondario());
                quantita.setBackground(l.getBackground());
                quantita.setToolTipText(Suggerimento(due.numero() + " " + collezione.Intero()));
                return quantita;
            }
            if (due != null) {
                quantita.Di(CheCiSta(l, due, t.getColumnModel().getColumn(colonna).getWidth() - 18), Principale_TransazioniVista.NomeInTabella(due.moneta(), nft), t.getFont(), l.getForeground(),
                        scelta ? l.getForeground() : nft ? SezioniUI.Colore.BLU.Da() : UIManager.getColor("Label.foreground"));
                quantita.setBackground(l.getBackground());
                quantita.setToolTipText(l.getToolTipText());
                return quantita;
            }
            return l;
        }
    }

    /** La quantità intera se ci sta, altrimenti accorciata: il numero esatto sta nel suggerimento e nella scheda. */
    private static String CheCiSta(JLabel l, Quanto q, int spazio) {
        BigDecimal n = q.valore();
        var m = l.getFontMetrics(l.getFont());
        if (n == null || m.stringWidth(q.numero()) <= spazio) return q.numero();
        BigDecimal a = n.abs();
        String otto = Principale_PrestitiVista.Qta(a.compareTo(BigDecimal.ONE) < 0 ? n.round(new MathContext(6, RoundingMode.HALF_UP)) : n.setScale(Math.min(Math.max(0, n.scale()), 6), RoundingMode.HALF_UP), "");
        if (m.stringWidth(otto) <= spazio) return otto;
        String breve = Principale_PrestitiVista.QtaBreve(n, "");
        //sopra i mille i centesimi sono la parte che conta meno: senza, ci stanno anche le quantità enormi di certi token
        return m.stringWidth(breve) <= spazio || a.compareTo(new BigDecimal(1000)) < 0 ? breve : Principale_RW_Vista.Quantita(n.setScale(0, RoundingMode.HALF_UP));
    }

    /** Copiando una quantità la moneta la segue nella cella accanto, anche se a video sta nella stessa colonna. */
    private static final class Copia extends javax.swing.TransferHandler {
        private static final long serialVersionUID = 1L;

        @Override
        protected java.awt.datatransfer.Transferable createTransferable(JComponent x) {
            JTable t = (JTable) x;
            StringBuilder s = new StringBuilder();
            //si scelgono righe intere: le colonne sono quelle in vista, come fa Swing
            int[] colonne = t.getColumnSelectionAllowed() ? t.getSelectedColumns() : java.util.stream.IntStream.range(0, t.getColumnCount()).toArray();
            for (int r : t.getSelectedRows()) {
                if (s.length() > 0) s.append('\n');
                boolean primo = true;
                for (int k : colonne) {
                    int m = t.convertColumnIndexToModel(k);
                    s.append(primo ? "" : "\t").append(Testo(t, r, m));
                    if (MONETA_DI.containsKey(m) && t.convertColumnIndexToView(MONETA_DI.get(m)) < 0) s.append('\t').append(Testo(t, r, MONETA_DI.get(m)));
                    primo = false;
                }
            }
            return s.length() == 0 ? null : new java.awt.datatransfer.StringSelection(s.toString());
        }

        private static String Testo(JTable t, int riga, int modello) {
            Object v = t.getModel().getValueAt(t.convertRowIndexToModel(riga), modello);
            return v == null ? "" : FunzioniDate.DataItaliana(Principale_TransazioniVista.SenzaHtml(v.toString())).replace('\n', ' ').replace('\t', ' ');
        }

        @Override
        public int getSourceActions(JComponent x) {
            return COPY;
        }
    }

    // ------------------------------------------------------------------------------------------------ campi del movimento

    /** I campi di prima, con l'imbuto che filtra: ora vanno a capo, perché la scheda di destra è stretta. */
    private void PreparaCampi() {
        JTable t = c.campi;
        t.setShowGrid(false);
        t.setIntercellSpacing(new Dimension(0, 0));
        t.setBackground(MascheraUI.ColoreScheda());
        t.setAutoResizeMode(JTable.AUTO_RESIZE_LAST_COLUMN);
        TableColumn imbuto = t.getColumnModel().getColumn(0), nome = t.getColumnModel().getColumn(1), valore = t.getColumnModel().getColumn(2);
        for (TableColumn k : new TableColumn[] {imbuto, nome, valore}) {
            k.setMinWidth(20);
            k.setMaxWidth(Integer.MAX_VALUE);
        }
        imbuto.setMinWidth(26);
        imbuto.setMaxWidth(26);
        nome.setPreferredWidth(130);
        nome.setMaxWidth(190);
        //il fondo a righe alterne delle altre tabelle qui macchierebbe solo la colonna dell'imbuto
        TableCellRenderer icona = imbuto.getCellRenderer();
        if (icona != null) imbuto.setCellRenderer((tab, valoreCella, scelta, fuoco, riga, colonna) -> {
            Component x = icona.getTableCellRendererComponent(tab, valoreCella, scelta, fuoco, riga, colonna);
            if (!scelta) x.setBackground(MascheraUI.ColoreScheda());
            return x;
        });
        nome.setCellRenderer(new Campo(true));
        valore.setCellRenderer(new Campo(false));
        t.addComponentListener(new ComponentAdapter() {
            private int prima;

            @Override
            public void componentResized(ComponentEvent e) {
                if (t.getWidth() == prima) return;
                prima = t.getWidth();
                AltezzeCampi();
            }
        });
    }

    private void AltezzeCampi() {
        c.campi.setRowHeight(24);
        Tabelle.updateRowHeights(c.campi);
        c.campi.revalidate();
    }

    private static final class Campo extends JTextArea implements TableCellRenderer {
        private static final long serialVersionUID = 1L;
        private final boolean nome;

        Campo(boolean nome) {
            this.nome = nome;
            setLineWrap(true);
            setWrapStyleWord(true);
            setBorder(BorderFactory.createEmptyBorder(3, 4, 3, 4));
            setFont(nome ? MascheraUI.EtichettaPiccola(" ").getFont() : UIManager.getFont("Label.font"));
        }

        @Override
        public Component getTableCellRendererComponent(JTable t, Object valore, boolean scelta, boolean fuoco, int riga, int colonna) {
            String x = valore == null ? "" : valore.toString();
            setText(FunzioniDate.DataItaliana(x.regionMatches(true, 0, "<html", 0, 5) ? Principale_TransazioniVista.SenzaHtml(x) : x).trim());
            setFont(FontApplicazione.PerTesto(getFont(), getText()));
            setBackground(scelta ? t.getSelectionBackground() : MascheraUI.ColoreScheda());
            setForeground(scelta ? t.getSelectionForeground() : nome ? MascheraUI.ColoreSecondario() : UIManager.getColor("Label.foreground"));
            setSize(Math.max(20, t.getColumnModel().getColumn(colonna).getWidth()), 10);
            return this;
        }
    }

    // ------------------------------------------------------------------------------------------------ scheda del movimento

    /** Riempie la scheda con quello che è scelto nella tabella. Gira sul thread grafico. */
    void AggiornaScheda() {
        if (caricamento) return;
        List<String[]> scelti = new ArrayList<>();
        for (String id : IdScelti()) {
            String[] v = Principale.MappaCryptoWallet.get(id);
            if (v != null) scelti.add(v);
        }
        c.modifica.setEnabled(scelti.size() == 1);
        c.elimina.setEnabled(!scelti.isEmpty());
        c.blockchain.setEnabled(scelti.size() == 1 && SullaBlockchain(scelti.get(0)));
        if (nascosta) return;
        costoAccanto = null;
        List<JComponent> l = scelti.isEmpty() ? Nessuno() : scelti.size() == 1 ? Uno(scelti.get(0)) : Piu(scelti);
        schede.removeAll();
        for (JComponent x : l) schede.add(x);
        Icone.AdattaIconeAlTema(schede);
        schede.revalidate();
        schede.repaint();
        SwingUtilities.invokeLater(() -> dettagli.getViewport().setViewPosition(new Point()));
        //un testo che va a capo conosce la sua altezza solo dopo aver ricevuto la larghezza
        SwingUtilities.invokeLater(schede::revalidate);
    }

    private static boolean SullaBlockchain(String[] v) {
        return v[24] != null && !v[24].isBlank() && Funzioni.TrovaReteDaIMovimento(v) != null;
    }

    private List<JComponent> Nessuno() {
        boolean righe = c.elenco.getRowCount() > 0, archivio = !Principale.MappaCryptoWallet.isEmpty();
        JLabel titolo = Grande(righe ? "Nessun movimento scelto" : "Nessun movimento da mostrare", 3f);
        JTextArea testo = GUI_Dashboard.TestoACapo(righe ? "Scegli una riga per vedere da dove viene, quanto vale e come nasce la sua plusvalenza.\nCon Ctrl o Maiusc ne scegli più di una insieme."
                : archivio ? "Con questo periodo e questi filtri non c'è nessun movimento.\nIl periodo si cambia nella riga dei filtri." : "");
        testo.setForeground(MascheraUI.ColoreSecondario());
        return List.of(Riquadro(MascheraUI.Colonna(8, titolo, testo), 12));
    }

    private static JPanel Pastiglie(String tipo, String manca) {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.X_AXIS));
        Pastiglia a = new Pastiglia();
        a.Di(tipo, SezioniUI.Colore.BLU.Da());
        p.add(a);
        if (!manca.isEmpty()) {
            Pastiglia b = new Pastiglia();
            b.Di(manca, SezioniUI.Colore.ARANCIO.Da());
            p.add(Box.createHorizontalStrut(6));
            p.add(b);
        }
        return p;
    }

    /** @param tipo che cos'è la moneta: quelle che il calcolo tratta in modo diverso da una cripto si vedono di più */
    private static JComponent Gamba(String nome, String[] v, boolean esce, String tipo, Color colore) {
        NomiNFT.Nft nft = NomiNFT.Di(v[esce ? 8 : 11]);
        String testo = nft == null ? Principale_TransazioniVista.Gamba(v, esce, false) : Principale_TransazioniVista.Gamba(v, esce, false, nft.Sopra());
        Principale_TransazioniVista.Quanto q = nft != null ? null : Principale_TransazioniVista.InDuePezzi(v, esce);
        JPanel p = Bordo(8, 0);
        JLabel n = MascheraUI.EtichettaPiccola(nome), g = Testuale(new Quantita(testo, q == null || q.valore() == null ? testo : Principale_PrestitiVista.QtaBreve(q.valore().abs(), q.moneta())));
        g.setFont(Grande("", testo.length() > 26 ? 2f : 6f).getFont());
        n.setPreferredSize(new Dimension(40, n.getPreferredSize().height));
        g.setForeground(colore);
        g.setFont(FontApplicazione.PerTesto(g.getFont(), testo));
        g.setToolTipText(Suggerimento(nft == null ? testo : Principale_TransazioniVista.Gamba(v, esce, false, nft.Intero())));
        g.setMinimumSize(new Dimension(20, g.getPreferredSize().height));
        p.add(n, BorderLayout.WEST);
        //la quantità viene prima: se non ci stanno insieme il tipo va sotto
        p.add(tipo.isEmpty() ? g : new DueEstremi(g, tipo.equals("Cripto") || tipo.equals("Valuta") ? MascheraUI.EtichettaPiccola(tipo) : SezioniUI.Pillola(tipo, SezioniUI.Colore.BLU)), BorderLayout.CENTER);
        if (nft != null) {
            JLabel sotto = Testuale(MascheraUI.EtichettaPiccola(" "));
            sotto.setText(nft.Sotto());
            sotto.setToolTipText(g.getToolTipText());
            sotto.setBorder(BorderFactory.createEmptyBorder(0, 48, 0, 0));
            p.add(sotto, BorderLayout.SOUTH);
        }
        return p;
    }

    /** La quantità per intero se ci sta, altrimenti più corta: su una blockchain ha fino a diciotto decimali, e tagliata in fondo nasconderebbe la moneta. */
    private static final class Quantita extends JLabel {
        private static final long serialVersionUID = 1L;
        private final String intera, breve;

        Quantita(String intera, String breve) {
            super(intera);
            this.intera = intera;
            this.breve = breve;
        }

        @Override
        public Dimension getPreferredSize() {
            //sempre quella intera, o una volta accorciata non tornerebbe più lunga
            return intera == null ? super.getPreferredSize() : new Dimension(getFontMetrics(getFont()).stringWidth(intera) + 2, super.getPreferredSize().height);
        }

        @Override
        public void setBounds(int x, int y, int larghezza, int altezza) {
            super.setBounds(x, y, larghezza, altezza);
            String t = getPreferredSize().width <= larghezza ? intera : breve;
            if (larghezza > 0 && !t.equals(getText())) setText(t);
        }
    }

    private static JComponent DatoDi(String nome, String valore, int segno) {
        JPanel x = Bordo(0, 1);
        JLabel n = Testuale(MascheraUI.EtichettaPiccola(" ")), v = Testuale(new JLabel(valore));
        n.setText(nome);
        n.setToolTipText(Suggerimento(nome));
        v.setToolTipText(Suggerimento(valore));
        n.setPreferredSize(new Dimension(10, n.getPreferredSize().height));
        v.setPreferredSize(new Dimension(10, v.getPreferredSize().height));
        if (segno != 0) v.setForeground(segno < 0 ? Principale_GiacenzeaData_Maschera.Rosso() : Principale_GiacenzeaData_Maschera.Verde());
        x.add(n, BorderLayout.NORTH);
        x.add(v, BorderLayout.CENTER);
        return x;
    }

    private static JPanel Griglia(List<Dato> dati) {
        JPanel g = new JPanel(new GridLayout(0, 2, 14, 7));
        g.setOpaque(false);
        for (Dato d : dati) g.add(DatoDi(d.nome(), d.valore(), d.segno()));
        return g;
    }

    private static JPanel InDue(JButton a, JButton b) {
        return new Coppia(a, b);
    }

    /** Due pulsanti larghi uguali, uno sotto l'altro quando il testo si taglierebbe: con la scheda in basso su una finestra stretta la colonna è di duecento pixel. */
    private static final class Coppia extends JPanel {
        private static final long serialVersionUID = 1L;
        private static final int SPAZIO = 8;
        private final JButton uno, due;

        Coppia(JButton uno, JButton due) {
            super(null);
            setOpaque(false);
            this.uno = uno;
            this.due = due;
            add(uno);
            add(due);
        }

        private boolean Impilati(int larghezza) {
            return larghezza > 0 && Math.max(Largo(uno), Largo(due)) > (larghezza - SPAZIO) / 2;
        }

        /** Quanto serve al testo: la larghezza preferita di questi pulsanti è scritta a mano, piccola, perché si adattino. */
        private static int Largo(JButton b) {
            return b.getUI().getPreferredSize(b).width;
        }

        @Override
        public Dimension getPreferredSize() {
            Dimension a = uno.getPreferredSize(), b = due.getPreferredSize();
            if (Impilati(getWidth())) return new Dimension(Math.max(a.width, b.width), a.height + SPAZIO + b.height);
            return new Dimension(a.width + SPAZIO + b.width, Math.max(a.height, b.height));
        }

        @Override
        public Dimension getMinimumSize() {
            return new Dimension(60, getPreferredSize().height);
        }

        @Override
        public void setBounds(int x, int y, int larghezza, int altezza) {
            boolean cambiata = larghezza != getWidth();
            super.setBounds(x, y, larghezza, altezza);
            //come DueEstremi: l'altezza che serve si sa solo adesso
            if (cambiata && getPreferredSize().height != altezza) SwingUtilities.invokeLater(this::revalidate);
        }

        @Override
        public void doLayout() {
            int w = getWidth(), h = getHeight(), meta = (w - SPAZIO) / 2, alto = uno.getPreferredSize().height;
            if (Impilati(w)) {
                uno.setBounds(0, 0, w, alto);
                due.setBounds(0, alto + SPAZIO, w, due.getPreferredSize().height);
            } else {
                uno.setBounds(0, 0, meta, h);
                due.setBounds(w - meta, 0, meta, h);
            }
        }
    }

    private List<JComponent> Uno(String[] v) {
        String manca = Principale_TransazioniVista.DaSistemare(v);
        List<JComponent> m = new ArrayList<>();
        m.add(Pastiglie(Principale_TransazioniVista.Tipo(v[5]), manca));
        String esce = Principale_TransazioniVista.Gamba(v, true, false), entra = Principale_TransazioniVista.Gamba(v, false, false);
        if (!esce.isEmpty()) m.add(Gamba("Esce", v, true, Principale_TransazioniVista.TipoMoneta(v, true), Principale_GiacenzeaData_Maschera.Rosso()));
        if (!entra.isEmpty()) m.add(Gamba("Entra", v, false, Principale_TransazioniVista.TipoMoneta(v, false), Principale_GiacenzeaData_Maschera.Verde()));
        m.add(Dove(v));
        List<Parte> parti = aperta != null ? List.of() : commissioni.Di(v[0]);
        m.add(Griglia(Principale_TransazioniVista.Dati(v, parti)));
        List<JComponent> p = PulsantiDi(manca);
        boolean tutti = viste[1].isSelected();
        List<JComponent> l = new ArrayList<>();
        if (dove == Posizione.DESTRA) {
            m.addAll(p);
            l.add(Riquadro(MascheraUI.Colonna(8, m.toArray(JComponent[]::new)), 12));
            l.add(selettore);
        } else {
            l.add(Riquadro(MascheraUI.Colonna(7, m.toArray(JComponent[]::new)), 10));
        }
        if (tutti) {
            JPanel campi = MascheraUI.Scheda("I campi del movimento", Bordo(0, 6), null);
            JPanel dentro = (JPanel) campi.getComponent(1);
            dentro.add(MascheraUI.EtichettaPiccola("L'imbuto mostra solo i movimenti con lo stesso valore."), BorderLayout.NORTH);
            dentro.add(c.campi, BorderLayout.CENTER);
            campi.putClientProperty("peso", 2);
            azioni.RiempiCampi();
            AltezzeCampi();
            if (dove == Posizione.DESTRA) l.addAll(DelleCommissioni(v, parti));
            l.add(campi);
        } else {
            JComponent conto = Conto(Principale_TransazioniVista.Conto(v, parti), v, parti), provenienza = Provenienza(v);
            List<JComponent> operazione = DelleCommissioni(v, parti);
            JComponent stessa = aperta != null ? null : Operazione(v);
            if (stessa != null) operazione.add(stessa);
            if (dove == Posizione.DESTRA) {
                l.addAll(operazione);
                l.add(conto);
                l.add(provenienza);
            } else {
                l.add(conto);
                //in basso conta l'altezza: le due schede brevi stanno una sopra l'altra
                JPanel due = new JPanel(new Pila(10));
                due.setOpaque(false);
                operazione.forEach(due::add);
                due.add(provenienza);
                l.add(due);
            }
        }
        if (dove == Posizione.BASSO) {
            p.add(0, selettore);
            JComponent pulsanti = Riquadro(MascheraUI.Colonna(8, p.toArray(JComponent[]::new)), 10);
            List<JComponent> sue = tutti ? DelleCommissioni(v, parti) : List.of();
            if (!sue.isEmpty()) {
                JPanel due = new JPanel(new Pila(10));
                due.setOpaque(false);
                due.add(pulsanti);
                sue.forEach(due::add);
                pulsanti = due;
            }
            l.add(pulsanti);
        }
        return l;
    }

    /** Le commissioni che stanno nella riga, ognuna apre la sua scheda. Nella scheda di una commissione, i movimenti a cui appartiene. */
    private List<JComponent> DelleCommissioni(String[] v, List<Parte> parti) {
        List<JComponent> l = new ArrayList<>();
        if (aperta != null) {
            List<String> suoi = commissioni.MovimentiDi(aperta);
            for (String id : suoi.subList(0, Math.min(dove == Posizione.DESTRA ? MASSIMO_OPERAZIONE : 2, suoi.size()))) {
                String[] x = Principale.MappaCryptoWallet.get(id);
                if (x == null) continue;
                String testo = Principale_TransazioniVista.Titolo(x);
                l.add(MascheraUI.Colonna(2, Voce(testo, "FrecceContrapposte", "Torna a questo movimento: " + testo, () -> {
                    if (!Mostra(id)) azioni.MostraMovimento(id);
                }), Dove(x)));
            }
            return Elenco(suoi.size() == 1 ? "È la commissione di questo movimento" : "È la commissione di questi movimenti", l);
        }
        for (Parte p : parti) {
            String testo = Principale_CommissioniInRiga.Titolo(p);
            JTextArea nota = GUI_Dashboard.TestoACapo(Principale_CommissioniInRiga.Nota(p));
            nota.setFont(MascheraUI.EtichettaPiccola(" ").getFont());
            nota.setForeground(MascheraUI.ColoreSecondario());
            l.add(MascheraUI.Colonna(2, Voce(testo, "Prezzo", "Apre la scheda di questa commissione, per modificarla o eliminarla", () -> Apri(p.commissione()[0])), nota));
        }
        return Elenco(parti.size() == 1 ? "La commissione" : "Le commissioni", l);
    }

    private static List<JComponent> Elenco(String titolo, List<JComponent> voci) {
        return voci.isEmpty() ? new ArrayList<>() : new ArrayList<>(List.of(MascheraUI.Scheda(titolo, MascheraUI.Colonna(8, voci.toArray(JComponent[]::new)), null)));
    }

    /** Un pulsante largo quanto la scheda che porta a un altro movimento. */
    private static JButton Voce(String testo, String icona, String suggerimento, Runnable azione) {
        JButton b = SezioniUI.Bottone("", icona, null);
        b.putClientProperty("html.disable", Boolean.TRUE);
        b.setText(testo);
        b.setToolTipText(Suggerimento(suggerimento));
        b.setHorizontalAlignment(SwingConstants.LEFT);
        b.setPreferredSize(new Dimension(10, 32));
        b.setMinimumSize(new Dimension(10, 32));
        //dopo l'evento: la scheda si rifà mentre il clic è ancora in corso
        b.addActionListener(e -> SwingUtilities.invokeLater(azione));
        return b;
    }

    private JComponent Dove(String[] v) {
        String testo = Wallet(v[3]) + ", " + FunzioniDate.DataItaliana(FunzioniDate.DataOraAlSecondo(v));
        JLabel l = Testuale(MascheraUI.EtichettaPiccola(" "));
        l.setText(testo);
        l.setToolTipText(Suggerimento(v[3] + (v[4] == null || v[4].isBlank() ? "" : ", " + v[4])));
        l.setMinimumSize(new Dimension(20, l.getPreferredSize().height));
        return l;
    }

    /** Prima quello che serve a questo movimento: classificarlo, dargli un prezzo o correggerlo. */
    private List<JComponent> PulsantiDi(String manca) {
        List<JComponent> l = new ArrayList<>();
        String cestino = "Elimina il movimento";
        Secondario(elimina, "Elimina", "Cestino", cestino);
        Secondario(altre, "Altre azioni", "FrecciaGiu", "Le stesse voci del tasto destro sulla riga");
        JButton primo = manca.equals(Principale_TransazioniVista.CLASSIFICARE) ? classifica : manca.equals(Principale_TransazioniVista.SENZA_PREZZO) ? prezzo : modifica;
        if (primo == classifica) Primario(classifica, "Classifica", "Classifica", "Dice da dove arriva o dove va");
        else if (primo == prezzo) Primario(prezzo, "Scrivi il prezzo", "Prezzo", "Cerca il prezzo o ne scrive uno a mano");
        else Primario(modifica, "Modifica", "Modifica", "Apre la maschera del movimento");
        l.add(primo);
        if (primo != modifica) {
            Secondario(modifica, "Modifica", "Modifica", "Apre la maschera del movimento");
            l.add(InDue(modifica, elimina));
            l.add(altre);
        } else l.add(InDue(elimina, altre));
        if (manca.equals(Principale_TransazioniVista.MANCA_COSTO)) {
            Secondario(saldi, "Verifica i saldi negativi", "Cerca", "La scheda che dice quale moneta un wallet ha speso senza averla ricevuta");
            l.add(saldi);
        }
        return l;
    }

    private JComponent Conto(Conto k, String[] v, List<Parte> parti) {
        List<JComponent> l = new ArrayList<>();
        for (Riga r : k.righe()) {
            JPanel x = Bordo(8, 0);
            JLabel n = r.totale() ? Grande(r.nome(), 0f) : new JLabel(r.nome()), q = r.totale() ? Grande(r.valore(), 1f) : new JLabel(r.valore());
            if (r.segno() != 0) q.setForeground(r.segno() < 0 ? Principale_GiacenzeaData_Maschera.Rosso() : Principale_GiacenzeaData_Maschera.Verde());
            n.setMinimumSize(new Dimension(20, n.getPreferredSize().height));
            x.add(n, BorderLayout.CENTER);
            x.add(q, BorderLayout.EAST);
            l.add(x);
        }
        for (GUI_OrigineCommissioni.Vista vista : GUI_OrigineCommissioni.Vista.values()) {
            if (!vista.Serve(v)) continue;
            JPanel x = Bordo(8, 0);
            x.add(SezioniUI.Leggero(vista.pulsante, "Cerca", vista.suggerimento, () -> GUI_OrigineCommissioni.Apri(vista, v[0], SwingUtilities.getWindowAncestor(x))), BorderLayout.EAST);
            l.add(x);
        }
        for (Fatto f : k.fatti()) l.add(FattoDi(f));
        Costo costo = Principale_ScambiMultipliVista.Costo(v, dove == Posizione.DESTRA ? 6 : 4);
        boolean accanto = CostoAccanto();
        costoAccanto = costo == null ? null : accanto;
        if (costo != null) {
            l.addAll(CostoDi(costo, accanto));
            JButton origine = BottoneOrigine(v);
            JPanel sotto = origine == null ? Bordo(8, 0) : new DueEstremi(origine, BottoneLiFo(v));
            if (origine == null) sotto.add(BottoneLiFo(v), BorderLayout.EAST);
            l.add(sotto);
        } else if (k.lotti()) Lotti(l, v, dove == Posizione.BASSO && !parti.isEmpty());
        JComponent scheda = MascheraUI.Scheda(k.titolo(), MascheraUI.Colonna(8, l.toArray(JComponent[]::new)), null);
        if (costo != null && accanto) scheda.putClientProperty("peso", 2);
        return scheda;
    }

    /** In basso conta l'altezza: con abbastanza spazio che cosa esce e che cosa entra stanno una accanto all'altra. */
    private boolean CostoAccanto() {
        return dove == Posizione.BASSO && c.pannello.getWidth() >= 1200;
    }

    /** Il costo di uno scambio con più monete: quello che esce, quanto fa, come si divide fra quello che entra e quanto ne va alla riga scelta. */
    static List<JComponent> CostoDi(Costo k, boolean accanto) {
        List<JComponent> esce = new ArrayList<>(List.of(MascheraUI.EtichettaPiccola(k.nomeEscono()), Tabellina(k.testaEscono(), k.escono(), null))),
                entra = new ArrayList<>(List.of(MascheraUI.EtichettaPiccola("Come si divide"), Tabellina(k.testaEntrano(), k.entrano(), null)));
        for (int i = 0; i < k.conto().size(); i++) esce.add(RigaDelConto(k.conto().get(i), i == 0));
        entra.add(RigaDelConto(k.questa(), true));
        if (!accanto) {
            esce.addAll(entra);
            return esce;
        }
        JPanel due = new JPanel(new GridLayout(1, 2, 24, 0));
        due.setOpaque(false);
        for (List<JComponent> l : List.of(esce, entra)) {
            JPanel p = Bordo(0, 0);
            p.add(MascheraUI.Colonna(8, l.toArray(JComponent[]::new)), BorderLayout.NORTH);
            due.add(p);
        }
        return List.of(due);
    }

    private static JComponent RigaDelConto(Riga r, boolean linea) {
        JPanel x = Bordo(8, 0);
        JLabel n = Testuale(r.totale() ? Grande(" ", 0f) : new JLabel(" ")), q = r.totale() ? Grande(r.valore(), 1f) : new JLabel(r.valore());
        n.setText(r.nome());
        n.setFont(FontApplicazione.PerTesto(n.getFont(), r.nome()));
        n.setToolTipText(Suggerimento(r.nome()));
        n.setMinimumSize(new Dimension(20, n.getPreferredSize().height));
        n.setPreferredSize(new Dimension(20, n.getPreferredSize().height));
        if (r.segno() != 0) q.setForeground(r.segno() < 0 ? Principale_GiacenzeaData_Maschera.Rosso() : Principale_GiacenzeaData_Maschera.Verde());
        if (linea) x.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, MascheraUI.ColoreBordo()), BorderFactory.createEmptyBorder(5, 0, 0, 0)));
        x.add(n, BorderLayout.CENTER);
        x.add(q, BorderLayout.EAST);
        return x;
    }

    /** @return {@code null} se questo movimento non ha usato lotti */
    private static JButton BottoneOrigine(String[] v) {
        if (!OrigineCosto.Serve(v)) return null;
        JButton[] b = new JButton[1];
        b[0] = SezioniUI.Leggero(GUI_OrigineCosto.PULSANTE, "Cerca", GUI_OrigineCosto.SUGGERIMENTO, () -> GUI_OrigineCosto.Apri(v[0], SwingUtilities.getWindowAncestor(b[0])));
        return b[0];
    }

    private JButton BottoneLiFo(String[] v) {
        return SezioniUI.Leggero("Dettaglio LiFo", "Stack", "Apre la finestra con tutti i lotti, quelli usati e quelli rimasti", () -> azioni.LiFo(v[0]));
    }

    static JComponent FattoDi(Fatto f) {
        JTextArea titolo = GUI_Dashboard.TestoACapo(f.titolo());
        titolo.setFont(FontApplicazione.PerTesto(Grande("", 0f).getFont(), f.titolo()));
        if (f.testo().isEmpty()) return titolo;
        JTextArea testo = GUI_Dashboard.TestoACapo(f.testo());
        testo.setFont(FontApplicazione.PerTesto(testo.getFont(), f.testo()));
        return MascheraUI.Colonna(1, titolo, testo);
    }

    /** I lotti usati, pochi: l'elenco intero è nella finestra del LiFo. */
    private void Lotti(List<JComponent> l, String[] v, boolean pochi) {
        List<Lotto> lotti = Principale_TransazioniVista.Lotti(v);
        if (lotti.isEmpty()) return;
        JButton origine = BottoneOrigine(v);
        int massimo = dove == Posizione.DESTRA ? 5 : pochi ? 1 : 2;
        List<String[]> righe = new ArrayList<>();
        for (Lotto x : lotti.subList(0, Math.min(massimo, lotti.size())))
            righe.add(new String[] {x.data().isEmpty() ? "non trovato" : Principale_PrestitiVista.Giorno(x.data()), x.quantita(), x.costo()});
        if (pochi) {
            //in basso conta l'altezza, e il conto con le commissioni ha due righe in più
            JPanel sopra = Bordo(8, 0);
            sopra.add(MascheraUI.EtichettaPiccola(lotti.size() == 1 ? "Il lotto usato" : "Il più recente dei " + Principale_TransazioniVista.Numero(lotti.size()) + " lotti usati"), BorderLayout.CENTER);
            sopra.add(BottoneLiFo(v), BorderLayout.EAST);
            l.add(sopra);
            l.add(Tabellina(new String[] {"Arrivato il", "Quantità", "Costo"}, righe, null));
            if (origine != null) {
                JPanel sotto = Bordo(8, 0);
                sotto.add(origine, BorderLayout.EAST);
                l.add(sotto);
            }
            return;
        }
        JLabel nome = MascheraUI.EtichettaPiccola(lotti.size() == 1 ? "Il lotto usato" : "Lotti, dal più recente");
        //accanto a «Dettaglio LiFo» non resterebbe posto per dire quanti altri lotti ci sono. Il titolo è corto perché in basso ci stia una riga sola
        l.add(origine == null ? nome : new DueEstremi(nome, origine));
        l.add(Tabellina(new String[] {"Arrivato il", "Quantità", "Costo"}, righe, null));
        int altri = lotti.size() - righe.size();
        JPanel sotto = Bordo(8, 0);
        sotto.add(MascheraUI.EtichettaPiccola(altri > 0 ? "e altri " + Principale_TransazioniVista.Numero(altri) : " "), BorderLayout.CENTER);
        sotto.add(BottoneLiFo(v), BorderLayout.EAST);
        l.add(sotto);
    }

    /** Poche righe di sola lettura: la prima colonna a sinistra, le altre a destra. {@code colori} per colonna, anche {@code null}. */
    static JPanel Tabellina(String[] titoli, List<String[]> righe, Color[] colori) {
        JPanel g = new JPanel(new GridBagLayout());
        g.setOpaque(false);
        GridBagConstraints b = new GridBagConstraints();
        b.fill = GridBagConstraints.HORIZONTAL;
        for (int r = -1; r < righe.size(); r++) {
            for (int k = 0; k < titoli.length; k++) {
                JLabel x = Testuale(r < 0 ? MascheraUI.EtichettaPiccola(titoli[k]) : new JLabel(" "));
                if (r >= 0) x.setText(righe.get(r)[k]);
                x.setHorizontalAlignment(k == 0 ? SwingConstants.LEFT : SwingConstants.RIGHT);
                x.setToolTipText(Suggerimento(x.getText()));
                if (r >= 0 && colori != null && colori[k] != null) x.setForeground(colori[k]);
                //nella prima colonna c'è quasi sempre un giorno: su una scheda stretta si accorciano le altre
                int larga = k == 0 ? Math.max(74, x.getFontMetrics(x.getFont()).stringWidth("00/00/0000") + 4) : 60;
                x.setPreferredSize(new Dimension(larga, x.getPreferredSize().height + 4));
                x.setMinimumSize(new Dimension(k == 0 ? larga : 40, x.getPreferredSize().height));
                b.gridx = k;
                b.gridy = r + 1;
                b.weightx = k == 0 ? 0.6 : 1;
                b.insets = new Insets(0, k == 0 ? 0 : 6, 0, 0);
                g.add(x, b);
            }
        }
        return g;
    }

    private JComponent Operazione(String[] v) {
        List<String[]> altri = new ArrayList<>(Principale_TransazioniVista.StessaOperazione(v, azioni.Operazioni()));
        //le commissioni di questa riga hanno la loro scheda, qui accanto
        Set<String> dentro = new HashSet<>();
        for (Parte p : commissioni.Di(v[0])) dentro.add(p.commissione()[0]);
        altri.removeIf(x -> dentro.contains(x[0]));
        if (altri.isEmpty()) return null;
        List<JComponent> l = new ArrayList<>();
        int massimo = dove == Posizione.DESTRA ? MASSIMO_OPERAZIONE : 2;
        for (String[] x : altri.subList(0, Math.min(massimo, altri.size()))) {
            String id = x[0], testo = Principale_TransazioniVista.Titolo(x);
            l.add(MascheraUI.Colonna(2, Voce(testo, "FrecceContrapposte", "Va a questo movimento: " + testo, () -> {
                if (!Mostra(id)) azioni.MostraMovimento(id);
            }), Dove(x)));
        }
        int resto = altri.size() - l.size();
        if (resto > 0) l.add(MascheraUI.EtichettaPiccola("e altri " + Principale_TransazioniVista.Numero(resto) + " movimenti"));
        return MascheraUI.Scheda("Stessa operazione", MascheraUI.Colonna(8, l.toArray(JComponent[]::new)), null);
    }

    private JComponent Provenienza(String[] v) {
        List<JComponent> l = new ArrayList<>();
        for (Fatto f : Principale_TransazioniVista.Provenienza(v, id -> DatabaseH2.connectionPersonale == null ? null : DocumentiFonte.Leggi(id))) l.add(FattoDi(f));
        if (SullaBlockchain(v)) l.add(Fila(0, SezioniUI.Leggero("Vedi sulla blockchain", "Catena", "Apre la transazione nel sito che mostra la blockchain", () -> c.blockchain.doClick(0))));
        return MascheraUI.Scheda("Da dove viene", MascheraUI.Colonna(8, l.toArray(JComponent[]::new)), null);
    }

    private List<JComponent> Piu(List<String[]> scelti) {
        String dal = scelti.get(0)[1], al = dal;
        for (String[] v : scelti) {
            if (v[1].compareTo(dal) < 0) dal = v[1];
            if (v[1].compareTo(al) > 0) al = v[1];
        }
        String quanti = Principale_TransazioniVista.Numero(scelti.size()), giornoDal = Principale_PrestitiVista.Giorno(dal), giornoAl = Principale_PrestitiVista.Giorno(al);
        List<String[]> sommati = commissioni.Con(scelti);
        BigDecimal plus = Principale_TransazioniVista.Plusvalenza(sommati), der = Principale_TransazioniVista.RedditoDerivati(sommati), costano = scelti.stream().map(v -> commissioni.Euro(v[0])).reduce(BigDecimal.ZERO, BigDecimal::add);
        List<Dato> dati = new ArrayList<>(List.of(new Dato("Valore", Principale_TransazioniVista.Euro(Principale_TransazioniVista.Valore(scelti)), 0), new Dato("Plusvalenza", Principale_TransazioniVista.Euro(plus), plus.signum())));
        if (der.signum() != 0) dati.add(new Dato("Redditi da derivati", Principale_TransazioniVista.Euro(der), der.signum()));
        if (costano.signum() != 0) dati.add(new Dato("Commissioni", Principale_TransazioniVista.Euro(costano), 0));
        List<JComponent> m = new ArrayList<>(List.of(Grande(quanti + " movimenti scelti", 6f), MascheraUI.EtichettaPiccola(giornoDal.equals(giornoAl) ? "Tutti del " + giornoDal : "Dal " + giornoDal + " al " + giornoAl), Griglia(dati)));
        Primario(altre, "Altre azioni", "FrecciaGiu", "Le stesse voci del tasto destro sulle righe scelte");
        Secondario(elimina, "Elimina i " + quanti + " movimenti", "Cestino", null);
        List<JComponent> p = new ArrayList<>(List.of(altre, elimina)), l = new ArrayList<>();
        if (dove == Posizione.DESTRA) m.addAll(p);
        l.add(Riquadro(MascheraUI.Colonna(8, m.toArray(JComponent[]::new)), 12));
        List<Somma> somme = Principale_TransazioniVista.PerMoneta(sommati);
        List<String[]> righe = new ArrayList<>();
        for (Somma s : somme.subList(0, Math.min(MASSIMO_MONETE, somme.size())))
            righe.add(new String[] {Principale_TransazioniVista.Moneta(s.moneta()), s.esce().signum() == 0 ? "" : Principale_RW_Vista.Quantita(s.esce()), s.entra().signum() == 0 ? "" : Principale_RW_Vista.Quantita(s.entra())});
        List<JComponent> t = new ArrayList<>(List.of(Tabellina(new String[] {"Moneta", "Esce", "Entra"}, righe, new Color[] {null, Principale_GiacenzeaData_Maschera.Rosso(), Principale_GiacenzeaData_Maschera.Verde()})));
        int resto = somme.size() - righe.size();
        if (resto > 0) t.add(MascheraUI.EtichettaPiccola("e altre " + resto + " monete"));
        JPanel monete = MascheraUI.Scheda("Quanto esce e quanto entra", MascheraUI.Colonna(6, t.toArray(JComponent[]::new)), null);
        l.add(monete);
        if (dove == Posizione.BASSO) l.add(Riquadro(MascheraUI.Colonna(8, p.toArray(JComponent[]::new)), 12));
        return l;
    }

    // ------------------------------------------------------------------------------------------------ archivio vuoto

    private JComponent PaginaVuota() {
        JPanel g = new JPanel(new GridLayout(1, 0, 14, 0));
        g.setOpaque(false);
        g.add(Strada("Hai un file dell'exchange", "Scarica il CSV dal sito dell'exchange e caricalo qui.\nLa guida dice quale file serve per ognuno.", c.importa, "Carica un file", "Upload", true));
        if (c.exchangeApi.isVisible()) g.add(Strada("Vuoi collegare l'exchange", "Con una chiave di sola lettura il programma scarica i movimenti da solo.\nFunziona con Binance, OKX e Bitget.", c.exchangeApi, "Exchange API", "Chiave", false));
        g.add(Strada("Hai un wallet tuo", "Basta l'indirizzo pubblico.\nIl programma legge i movimenti dalla blockchain.", c.portafogli, "Gestione portafogli", "Wallet", false));
        g.add(Strada("Vuoi scriverne uno a mano", "Serve per quello che nessun file riporta, per esempio un acquisto da un privato.", c.nuovo, "Nuovo movimento", "Nuovo", false));
        JPanel p = Bordo(0, 12), su = Bordo(0, 0);
        p.add(MascheraUI.Colonna(3, Grande("Non c'è ancora nessun movimento", 4f), GUI_Dashboard.TestoACapo("Scegli da dove cominciare. Per ogni exchange basta una strada, il file oppure la chiave.")), BorderLayout.NORTH);
        p.add(g, BorderLayout.CENTER);
        su.add(p, BorderLayout.NORTH);
        return su;
    }

    private static JComponent Strada(String titolo, String testo, JButton originale, String nome, String icona, boolean prima) {
        JButton b = SezioniUI.Bottone(nome, icona, null);
        if (prima) Primario(b, nome, icona, null);
        else Secondario(b, nome, icona, null);
        b.addActionListener(e -> originale.doClick(0));
        JPanel p = Bordo(0, 12);
        JTextArea t = GUI_Dashboard.TestoACapo(titolo);
        t.setFont(Grande("", 3f).getFont());
        p.add(t, BorderLayout.NORTH);
        p.add(GUI_Dashboard.TestoACapo(testo), BorderLayout.CENTER);
        p.add(b, BorderLayout.SOUTH);
        return Riquadro(p, 14);
    }

    // ------------------------------------------------------------------------------------------------ per i test e le prove

    JToggleButton CartaDi(Famiglia f) {
        return carte.get(f);
    }

    JPanel Schede() {
        return schede;
    }

    JToggleButton SceltaScam() {
        return scam;
    }

    JToggleButton SceltaCommissioni() {
        return commissioniInRiga;
    }

    JPanel Gettoni() {
        return gettoni;
    }

    Striscia StrisciaDaSalvare() {
        return daSalvare;
    }

    JToggleButton Vista(int i) {
        return viste[i];
    }

    JButton PulsantePosizione() {
        return posizione;
    }

    JButton PulsanteAllarga() {
        return allarga;
    }

    JSplitPane Divisore() {
        return divisore;
    }
}
