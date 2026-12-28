package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import com.formdev.flatlaf.extras.FlatSVGIcon;
import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Fatto;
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
 * <p>Quattro regole da non rompere:</p>
 * <ul>
 * <li><b>Numeri italiani, nomi dei wallet, quantità con la moneta sotto e pastiglie sono solo disegno</b> ({@link Disegno}): modello, filtri,
 * ordinamento ed esportazione leggono i valori di prima.</li>
 * <li><b>I riquadri sono un filtro di riga</b> (chiave {@link #FILTRO_FAMIGLIA}): il riquadro acceso si legge da lì e non si ricorda altrove, così
 * <i>Azzera</i> e gli altri punti che svuotano i filtri non lo lasciano indietro. Contano i movimenti che passano tutti gli altri filtri.</li>
 * <li><b>La selezione si ritrova per ID</b> dopo ogni caricamento, mai per indice di riga.</li>
 * <li><b>Le altre azioni sono il menu del tasto destro</b>: una voce nuova va lì, non qui.</li>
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
    private static final Set<Integer> QUANTITA = Set.of(10, 13), EURO = Set.of(14, 15, 16, 17, 46), RISULTATO = Set.of(19, 44, 45);
    /** La quantità e la colonna della sua moneta. */
    static final Map<Integer, Integer> MONETA_DI = Map.of(10, 8, 13, 11);
    private static final String DATI = "dati", VUOTO = "vuoto";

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

    private Posizione dove = Posizione.DESTRA;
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
        return new DueEstremi(InFila(8, c.periodo, c.cerca, walletCombo, monetaCombo, filtri), Fila(4, colonne, posizione, allarga));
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
        dove = Posizione.BASSO.name().equals(DatabaseH2.Pers_Opzioni_Leggi(OPZIONE_POSIZIONE)) ? Posizione.BASSO : Posizione.DESTRA;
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
        //su una pagina stretta i filtri si accorciano, così la riga non va a capo e la tabella tiene la sua altezza
        boolean stretti = w < 1250;
        Largo(c.cerca, stretti ? 130 : 210);
        Largo(walletCombo, stretti ? 145 : 180);
        Largo(monetaCombo, stretti ? 125 : 150);
        if (!nascosta && Spazio() > 0) {
            int voluta = dove == Posizione.DESTRA ? larghezza > 0 ? larghezza : w < 1450 ? STRETTA : LARGA : altezza > 0 ? altezza : h < PAGINA_BASSA ? BASSA : ALTA;
            int minimo = dove == Posizione.DESTRA ? sinistra.getMinimumSize().width : sinistra.getMinimumSize().height;
            int punto = Math.max(minimo, Spazio() - voluta - DIVISORE);
            if (divisore.getDividerLocation() != punto) divisore.setDividerLocation(punto);
        }
        AdattaScorrimento();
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
     * @param mostrati quelli della tabella
     * @param righe il testo a sinistra dei totali
     * @param attivi i filtri attivi, tranne il riquadro
     */
    void Aggiorna(Collection<String[]> base, Collection<String[]> mostrati, String righe, List<Principale_FiltriMovimenti.RigaFiltro> attivi) {
        Map<Famiglia, Conteggio> conti = Principale_TransazioniVista.Conta(base);
        conti.forEach((f, k) -> carte.get(f).Mostra(k));
        Carta accesa = carte.get(FamigliaScelta());
        if (!accesa.isSelected()) accesa.setSelected(true);
        Importo(plusvalenza, Principale_TransazioniVista.Plusvalenza(mostrati));
        BigDecimal der = Principale_TransazioniVista.RedditoDerivati(mostrati);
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
        //anche una selezione fatta dal programma o persa con un filtro deve arrivare alla scheda, non solo il clic
        t.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) AggiornaScheda();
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
        MostraScelta();
    }

    /** Se le colonne scelte non stanno nemmeno alle larghezze minime la tabella scorre in orizzontale, invece di nascondere le ultime. */
    private void AdattaScorrimento() {
        int spazio = c.scrollElenco.getViewport().getWidth();
        if (spazio > 0) {
            boolean predefinite = LayoutColonneMovimenti.daTabella(c.elenco).ordine().equals(LayoutColonneMovimenti.ORDINE_DEFAULT);
            Comprimi(17, predefinite && spazio < 1080);
            Comprimi(44, predefinite && spazio < 990);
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

    private List<String> IdScelti() {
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
        if (giaRicordata) return;
        sceltiPrima.clear();
        sceltiPrima.addAll(IdScelti());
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
        selezione.setValueIsAdjusting(false);
    }

    /** Sceglie un movimento della tabella e lo porta a video. Falso se i filtri lo nascondono. */
    boolean Mostra(String id) {
        for (int r = 0; r < c.elenco.getRowCount(); r++) {
            if (!Id(r).equals(id)) continue;
            c.elenco.setRowSelectionInterval(r, r);
            MostraScelta();
            return true;
        }
        return false;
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
        private final CellaQuantita quantita = new CellaQuantita();

        Disegno(TableCellRenderer base) {
            this.base = base;
        }

        @Override
        public Component getTableCellRendererComponent(JTable t, Object valore, boolean scelta, boolean fuoco, int riga, int colonna) {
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
            if (QUANTITA.contains(m)) {
                String[] v = Principale.MappaCryptoWallet.get(String.valueOf(t.getModel().getValueAt(r, 0)));
                boolean conMoneta = !InVista(MONETA_DI.get(m));
                intero = v == null ? grezzo : Principale_TransazioniVista.Gamba(v, m == 10, true);
                due = v == null || !conMoneta ? null : Principale_TransazioniVista.InDuePezzi(v, m == 10);
                testo = v == null || grezzo.isBlank() ? grezzo : conMoneta ? "" : n == null ? testo : PosizioniLiquidita.TestoQuantita(v, m == 10) != null ? testo : Principale_RW_Vista.Quantita(n);
            } else if (destra) {
                testo = n == null ? grezzo : (n.signum() == 0 ? "-" : Principale_TransazioniVista.Euro(n)) + (testo.endsWith(" *") ? " *" : "");
                intero = testo;
            } else if (m == 8 || m == 11) testo = Principale_TransazioniVista.Moneta(grezzo);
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
            if (due != null) {
                quantita.Di(CheCiSta(l, due, t.getColumnModel().getColumn(colonna).getWidth() - 18), due.moneta(), t.getFont(), l.getForeground(), scelta ? l.getForeground() : UIManager.getColor("Label.foreground"));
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
        for (int r : c.elenco.getSelectedRows()) {
            String[] v = Principale.MappaCryptoWallet.get(Id(r));
            if (v != null) scelti.add(v);
        }
        c.modifica.setEnabled(scelti.size() == 1);
        c.elimina.setEnabled(!scelti.isEmpty());
        c.blockchain.setEnabled(scelti.size() == 1 && SullaBlockchain(scelti.get(0)));
        if (nascosta) return;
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

    private static JComponent Gamba(String nome, String testo, Color colore) {
        JPanel p = Bordo(8, 0);
        JLabel n = MascheraUI.EtichettaPiccola(nome), g = Testuale(Grande(" ", testo.length() > 26 ? 2f : 6f));
        n.setPreferredSize(new Dimension(40, n.getPreferredSize().height));
        g.setText(testo);
        g.setForeground(colore);
        g.setFont(FontApplicazione.PerTesto(g.getFont(), testo));
        g.setToolTipText(Suggerimento(testo));
        g.setMinimumSize(new Dimension(20, g.getPreferredSize().height));
        p.add(n, BorderLayout.WEST);
        p.add(g, BorderLayout.CENTER);
        return p;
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
        JPanel g = new JPanel(new GridLayout(1, 2, 8, 0));
        g.setOpaque(false);
        g.add(a);
        g.add(b);
        return g;
    }

    private List<JComponent> Uno(String[] v) {
        String manca = Principale_TransazioniVista.DaSistemare(v);
        List<JComponent> m = new ArrayList<>();
        m.add(Pastiglie(Principale_TransazioniVista.Tipo(v[5]), manca));
        String esce = Principale_TransazioniVista.Gamba(v, true, false), entra = Principale_TransazioniVista.Gamba(v, false, false);
        if (!esce.isEmpty()) m.add(Gamba("Esce", esce, Principale_GiacenzeaData_Maschera.Rosso()));
        if (!entra.isEmpty()) m.add(Gamba("Entra", entra, Principale_GiacenzeaData_Maschera.Verde()));
        m.add(Dove(v));
        m.add(Griglia(Principale_TransazioniVista.Dati(v)));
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
            l.add(campi);
        } else {
            JComponent operazione = Operazione(v), conto = Conto(Principale_TransazioniVista.Conto(v), v), provenienza = Provenienza(v);
            if (dove == Posizione.DESTRA) {
                if (operazione != null) l.add(operazione);
                l.add(conto);
                l.add(provenienza);
            } else {
                l.add(conto);
                //in basso conta l'altezza: le due schede brevi stanno una sopra l'altra
                JPanel due = new JPanel(new Pila(10));
                due.setOpaque(false);
                if (operazione != null) due.add(operazione);
                due.add(provenienza);
                l.add(due);
            }
        }
        if (dove == Posizione.BASSO) {
            p.add(0, selettore);
            l.add(Riquadro(MascheraUI.Colonna(8, p.toArray(JComponent[]::new)), 10));
        }
        return l;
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

    private JComponent Conto(Conto k, String[] v) {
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
        for (Fatto f : k.fatti()) l.add(FattoDi(f));
        if (k.lotti()) Lotti(l, v);
        return MascheraUI.Scheda(k.titolo(), MascheraUI.Colonna(8, l.toArray(JComponent[]::new)), null);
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
    private void Lotti(List<JComponent> l, String[] v) {
        List<Lotto> lotti = Principale_TransazioniVista.Lotti(v);
        if (lotti.isEmpty()) return;
        int massimo = dove == Posizione.DESTRA ? 5 : 2;
        List<String[]> righe = new ArrayList<>();
        for (Lotto x : lotti.subList(0, Math.min(massimo, lotti.size())))
            righe.add(new String[] {x.data().isEmpty() ? "non trovato" : Principale_PrestitiVista.Giorno(x.data()), x.quantita(), x.costo()});
        l.add(MascheraUI.EtichettaPiccola(lotti.size() == 1 ? "Il lotto usato" : "I lotti usati, dal più recente"));
        l.add(Tabellina(new String[] {"Arrivato il", "Quantità", "Costo"}, righe, null));
        int altri = lotti.size() - righe.size();
        JPanel sotto = Bordo(8, 0);
        sotto.add(MascheraUI.EtichettaPiccola(altri > 0 ? "e altri " + Principale_TransazioniVista.Numero(altri) : " "), BorderLayout.CENTER);
        sotto.add(SezioniUI.Leggero("Dettaglio LiFo", "Stack", "Apre la finestra con tutti i lotti, quelli usati e quelli rimasti", () -> azioni.LiFo(v[0])), BorderLayout.EAST);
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
                x.setPreferredSize(new Dimension(k == 0 ? 74 : 60, x.getPreferredSize().height + 4));
                x.setMinimumSize(new Dimension(40, x.getPreferredSize().height));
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
        List<String[]> altri = Principale_TransazioniVista.StessaOperazione(v, azioni.Operazioni());
        if (altri.isEmpty()) return null;
        List<JComponent> l = new ArrayList<>();
        int massimo = dove == Posizione.DESTRA ? MASSIMO_OPERAZIONE : 2;
        for (String[] x : altri.subList(0, Math.min(massimo, altri.size()))) {
            JButton b = SezioniUI.Bottone("", "FrecceContrapposte", null);
            b.putClientProperty("html.disable", Boolean.TRUE);
            b.setText(Principale_TransazioniVista.Titolo(x));
            b.setToolTipText(Suggerimento("Va a questo movimento: " + b.getText()));
            b.setHorizontalAlignment(SwingConstants.LEFT);
            b.setPreferredSize(new Dimension(10, 32));
            b.setMinimumSize(new Dimension(10, 32));
            String id = x[0];
            b.addActionListener(e -> SwingUtilities.invokeLater(() -> {
                if (!Mostra(id)) azioni.MostraMovimento(id);
            }));
            l.add(MascheraUI.Colonna(2, b, Dove(x)));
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
        BigDecimal plus = Principale_TransazioniVista.Plusvalenza(scelti), der = Principale_TransazioniVista.RedditoDerivati(scelti);
        List<Dato> dati = new ArrayList<>(List.of(new Dato("Valore", Principale_TransazioniVista.Euro(Principale_TransazioniVista.Valore(scelti)), 0), new Dato("Plusvalenza", Principale_TransazioniVista.Euro(plus), plus.signum())));
        if (der.signum() != 0) dati.add(new Dato("Redditi da derivati", Principale_TransazioniVista.Euro(der), der.signum()));
        List<JComponent> m = new ArrayList<>(List.of(Grande(quanti + " movimenti scelti", 6f), MascheraUI.EtichettaPiccola(giornoDal.equals(giornoAl) ? "Tutti del " + giornoDal : "Dal " + giornoDal + " al " + giornoAl), Griglia(dati)));
        Primario(altre, "Altre azioni", "FrecciaGiu", "Le stesse voci del tasto destro sulle righe scelte");
        Secondario(elimina, "Elimina i " + quanti + " movimenti", "Cestino", null);
        List<JComponent> p = new ArrayList<>(List.of(altre, elimina)), l = new ArrayList<>();
        if (dove == Posizione.DESTRA) m.addAll(p);
        l.add(Riquadro(MascheraUI.Colonna(8, m.toArray(JComponent[]::new)), 12));
        List<Somma> somme = Principale_TransazioniVista.PerMoneta(scelti);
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
