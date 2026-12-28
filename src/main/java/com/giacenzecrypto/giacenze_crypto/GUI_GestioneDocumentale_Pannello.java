package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale_GestioneDocumentale.*;
import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import com.giacenzecrypto.giacenze_crypto.Principale_AnteprimaDocumento.Anteprima;
import com.giacenzecrypto.giacenze_crypto.Principale_RT_Vista.StatoAnno;
import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Fatto;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Window;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import javax.swing.BorderFactory;
import javax.swing.JButton;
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
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

/**
 * La scheda <i>Gestione Documentale</i> di Analisi Crypto, scritta a mano (disposizione del 25/12/2026): in alto i tipi di documento, a sinistra i
 * documenti e sotto il contenuto di quello scelto, a destra a che cosa serve e che cosa succede eliminandolo. L'ultimo riquadro mostra invece i
 * movimenti che non hanno un documento, wallet per wallet. Conteggi e testi sono in {@link Principale_GestioneDocumentale}, l'eliminazione e
 * l'esportazione in {@link Principale_DocumentiFonte}.
 *
 * <p>Regole da non rompere:</p>
 * <ul>
 * <li>I documenti scelti si ritrovano con il loro id, il wallet con la sua chiave, mai per riga.</li>
 * <li>Il contenuto si legge fuori dall'EDT e vale solo se il documento scelto è ancora quello.</li>
 * <li>Le celle del contenuto si vedono come sono nel file: mai HTML, e nemmeno le date in formato italiano delle altre tabelle.</li>
 * </ul>
 */
final class GUI_GestioneDocumentale_Pannello extends JPanel {

    private static final long serialVersionUID = 1L;

    /** Quello che la scheda chiede alla finestra principale. */
    interface Azioni {
        /**
         * Apre Transazioni Crypto su questi movimenti.
         *
         * @param documento un id, o {@link Principale_FiltriMovimenti#DOC_SENZA}
         * @param wallet {@code null} per tutti
         */
        void ApriMovimenti(String documento, String wallet, LocalDate dal, LocalDate al);

        /** @param exchange l'exchange da proporre, {@code null} per nessuno */
        void Raccorda(String exchange);

        void Versamenti();

        void Giustificativi();

        /** Con i documenti sono stati eliminati, o scollegati, dei movimenti: serve il ricalcolo. */
        void MovimentiCambiati();

        /** @param colonnaID la colonna del modello con l'ID del movimento, {@code -1} se la tabella non ne ha */
        void Menu(JTable tabella, MouseEvent evento, int colonnaID);
    }

    private static final int NOME = 0, VIA = 1, WALLET = 2, IMPORTATO = 3, DAL = 4, AL = 5, MOVIMENTI = 6, STATO = 7, ID = 8;
    private static final int W_NOME = 0, W_MOVIMENTI = 1, W_COLLEGATI = 2, W_DAL = 3, W_AL = 4, W_CHIAVE = 5;
    private static final int S_NOME = 0, S_CON = 1, S_SENZA = 2, S_ALTRI = 3, S_DAL = 4, S_AL = 5, S_STATO = 6, S_CHIAVE = 7;
    private static final int ALTEZZA_INTESTAZIONE = 30, RIGHE_SOTTO = 6;
    /** I filtri dei documenti. */
    static final int TUTTI = 0, CON_MOVIMENTI = 1, SOLO_COLLEGATI = 2, SENZA_MOVIMENTI = 3;
    /** Le carte che non sono una {@link Famiglia}. */
    static final String CARTA_TUTTI = "Tutti", CARTA_SENZA = "Senza documento";
    private static final String VUOTO = "vuoto", DATI = "dati", SENZA = "senza", TABELLA = "tabella", TESTO = "testo", AVVISO = "avviso", PER_WALLET = "wallet";

    private final transient Azioni azioni;

    private final CarteAnni carte = new CarteAnni(this, 134);
    private final JToggleButton[] filtri = {new JToggleButton("Tutti", true), new JToggleButton("Con movimenti"), new JToggleButton("Solo collegati"), new JToggleButton("Senza movimenti")};
    private final JTextField cerca = new JTextField(20);
    private final JPanel selettoreFiltri;
    private final JLabel spiegaSenza = Testuale(MascheraUI.EtichettaPiccola("I movimenti importati che non dicono da quale file arrivano. Quelli scritti a mano o generati dal programma un file non ce l'hanno."));
    private final JPanel barra = Bordo(0, 0);
    private final CardLayout carteSinistra = new CardLayout(), carteSotto = new CardLayout(), carteCentro = new CardLayout();
    private final JPanel sinistra = new JPanel(carteSinistra), sotto = new JPanel(carteSotto), centro = new JPanel(carteCentro);
    private final JLabel titoloVuoto = Grande(" ", 2f);
    private final JTextArea testoVuoto = GUI_Dashboard.TestoACapo("");

    private final DefaultTableModel modello = Modello(Set.of(MOVIMENTI, ID), "Documento", "Arriva da", "Exchange o wallet", "Importato il", "Dal", "Al", "Movimenti", "Stato", "ID");
    private final JTable elenco = new JTable(modello);
    //Un sorter solo per tutta la vita della tabella: il filtro per colonna di Tabelle si aggancia al primo che trova
    private final TableRowSorter<DefaultTableModel> ordine = new TableRowSorter<>(modello);
    private final JScrollPane scorriElenco = new JScrollPane(elenco);

    private final DefaultTableModel modelloWallet = Modello(Set.of(W_MOVIMENTI, W_COLLEGATI), "Exchange o wallet", "Movimenti", "Collegati", "Primo", "Ultimo", "Chiave");
    private final JTable perWallet = new JTable(modelloWallet);
    private final TableRowSorter<DefaultTableModel> ordineWallet = new TableRowSorter<>(modelloWallet);
    private final JScrollPane scorriWallet = new JScrollPane(perWallet);

    private final DefaultTableModel modelloSenza = Modello(Set.of(S_CON, S_SENZA, S_ALTRI), "Exchange o wallet", "Con documento", "Senza documento", "A mano o generati", "Dal", "Al", "Stato", "Chiave");
    private final JTable tabellaSenza = new JTable(modelloSenza);
    private final TableRowSorter<DefaultTableModel> ordineSenza = new TableRowSorter<>(modelloSenza);
    private final JScrollPane scorriSenza = new JScrollPane(tabellaSenza);
    private Tabelle_PopupSelezioneMultipla popup;

    private final DefaultTableModel modelloContenuto = Modello(Set.of());
    private final JTable contenuto = new JTable(modelloContenuto);
    private final JScrollPane scorriContenuto = new JScrollPane(contenuto);
    private final JTextArea testo = new JTextArea();
    private final JTextArea avviso = GUI_Dashboard.TestoACapo("");
    private final JToggleButton[] viste = {new JToggleButton("Contenuto", true), new JToggleButton("Per wallet")};
    private final JLabel sottotitolo = Testuale(MascheraUI.EtichettaPiccola(" "));

    private final JPanel dentroScelto = Bordo(0, 0);
    private final transient Riquadri serve = new Riquadri("A che cosa serve"), vuolDire = new Riquadri("Che cosa vuol dire"), seLo = new Riquadri("Se lo elimini"), seLi = new Riquadri("Se li elimini");
    private final JButton apri = SezioniUI.Bottone("Apri una copia", "Documento", null), vai = SezioniUI.Bottone("Vedi i movimenti", "Tabella", null),
            esporta = SezioniUI.Bottone("Esporta", "Salva", null), elimina = SezioniUI.Bottone("Elimina", "Cestino", null), raccorda = SezioniUI.Bottone("Raccorda un estratto", "Catena", null);
    private JScrollPane colonnaDestra;

    private transient Quadro quadro = new Quadro(List.of(), List.of());
    private transient Usi usi = new Usi(Map.of(), Map.of());
    /** Le righe dei due modelli, nello stesso ordine. */
    private transient List<Doc> righe = List.of();
    private transient List<Senza> righeSenza = List.of();
    private String carta = CARTA_TUTTI;
    private int filtro = TUTTI;
    private final Set<Integer> scelti = new LinkedHashSet<>();
    private String walletScelto;
    private boolean riempimento;
    /** Il documento di cui si sta mostrando, o leggendo, il contenuto; 0 per nessuno. */
    private int mostrato;
    private transient Anteprima anteprima;

    GUI_GestioneDocumentale_Pannello(Azioni azioni) {
        this.azioni = azioni;
        selettoreFiltri = Selettore(filtri, i -> {
            filtro = i;
            Aggiorna();
        });
        PreparaTabelle();
        setLayout(new BorderLayout(0, 10));
        setBorder(BorderFactory.createEmptyBorder(14, 18, 12, 18));
        JPanel alto = Bordo(0, 10);
        alto.add(Testata(), BorderLayout.NORTH);
        alto.add(carte, BorderLayout.CENTER);
        alto.add(barra, BorderLayout.SOUTH);
        PreparaCerca();
        add(alto, BorderLayout.NORTH);
        add(Centro(), BorderLayout.CENTER);
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                Larghezze();
                AltezzaElenco();
            }
        });
        sinistra.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                AltezzaElenco();
            }
        });
        apri.addActionListener(e -> Apri());
        vai.addActionListener(e -> Vai());
        esporta.addActionListener(e -> Principale_DocumentiFonte.EsportaDocumenti(Ids(), Finestra()));
        elimina.addActionListener(e -> Elimina());
        raccorda.addActionListener(e -> Raccorda(WalletScelto()));
        //Nasce alla prima apertura della scheda: le icone nere vanno adattate al tema qui
        Icone.AdattaIconeAlTema(this);
        Ricarica();
    }

    // ------------------------------------------------------------------------------------------------ costruzione

    private static DefaultTableModel Modello(Set<Integer> numeri, String... colonne) {
        return new DefaultTableModel(colonne, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }

            @Override
            public Class<?> getColumnClass(int c) {
                return numeri.contains(c) ? Integer.class : Object.class;
            }
        };
    }

    private JPanel Testata() {
        JPanel titoli = Bordo(0, 2);
        titoli.add(Grande("Gestione documentale", 6f), BorderLayout.NORTH);
        String spiega = "I file da cui arrivano i movimenti e quelli che li spiegano. Il programma ne conserva una copia.";
        JLabel piccola = Testuale(MascheraUI.EtichettaPiccola(spiega));
        //su una finestra stretta si accorcia, invece di spingere i pulsanti fuori
        piccola.setMinimumSize(new Dimension(150, piccola.getPreferredSize().height));
        piccola.setToolTipText(spiega);
        titoli.add(piccola, BorderLayout.CENTER);
        JButton estratto = SezioniUI.Bottone("Raccorda un estratto", "Catena", null), guida = SezioniUI.Bottone("Guida", "Libro", null);
        estratto.addActionListener(e -> Raccorda(null));
        guida.addActionListener(e -> DocumentiAiuto.Apri(DocumentiAiuto.GESTIONE_DOCUMENTALE));
        JPanel t = Bordo(12, 0);
        t.add(titoli, BorderLayout.CENTER);
        t.add(Fila(6, Piatto(estratto, "Raccorda un estratto", "Collega un CSV ai movimenti che l'archivio ha già, senza importarlo di nuovo"),
                Piatto(guida, "Guida", "Apre il manuale di questa scheda")), BorderLayout.EAST);
        return t;
    }

    private void PreparaCerca() {
        String[] aiuti = {"Tutti i documenti di questo tipo", "Quelli da cui nasce almeno un movimento", "Non ne nascono movimenti, ma sono collegati a dei movimenti che spiegano",
            "Nessun movimento dell'archivio li cita"};
        for (int i = 0; i < filtri.length; i++) filtri[i].setToolTipText(aiuti[i]);
        cerca.putClientProperty("JTextField.showClearButton", true);
        cerca.setPreferredSize(new Dimension(cerca.getPreferredSize().width, 30));
        cerca.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                Filtra();
            }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                Filtra();
            }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                Filtra();
            }
        });
        spiegaSenza.setMinimumSize(new Dimension(150, spiegaSenza.getPreferredSize().height));
        spiegaSenza.setToolTipText(spiegaSenza.getText());
    }

    private JPanel Centro() {
        JPanel vuoto = new JPanel(new GridBagLayout());
        vuoto.setOpaque(false);
        testoVuoto.setForeground(MascheraUI.ColoreSecondario());
        JPanel testi = MascheraUI.Colonna(6, titoloVuoto, testoVuoto);
        testi.setPreferredSize(new Dimension(520, 90));
        vuoto.add(testi);
        //un testo che va a capo, prima di avere una larghezza, chiede un'altezza enorme: senza questo la pagina scorrerebbe
        vuoto.setMinimumSize(new Dimension(200, 90));

        testo.setEditable(false);
        testo.setLineWrap(true);
        testo.setWrapStyleWord(true);
        testo.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        JPanel incima = Bordo(0, 0);
        incima.add(Riquadro(avviso, 12), BorderLayout.NORTH);
        incima.setMinimumSize(new Dimension(200, 60));
        incima.setPreferredSize(new Dimension(200, 60));
        sotto.setOpaque(false);
        sotto.add(scorriContenuto, TABELLA);
        sotto.add(new JScrollPane(testo), TESTO);
        sotto.add(incima, AVVISO);
        sotto.add(scorriWallet, PER_WALLET);
        JPanel titolo = Bordo(10, 0);
        titolo.add(Selettore(viste, i -> Vista()), BorderLayout.WEST);
        sottotitolo.setMinimumSize(new Dimension(20, 16));
        titolo.add(sottotitolo, BorderLayout.CENTER);
        JPanel giu = Bordo(0, 6);
        giu.add(titolo, BorderLayout.NORTH);
        giu.add(sotto, BorderLayout.CENTER);
        giu.setMinimumSize(new Dimension(200, 110));
        JPanel documenti = Bordo(0, 12);
        documenti.add(scorriElenco, BorderLayout.NORTH);
        documenti.add(giu, BorderLayout.CENTER);
        sinistra.setOpaque(false);
        sinistra.add(documenti, DATI);
        sinistra.add(scorriSenza, SENZA);

        colonnaDestra = ColonnaDestra(this, Riquadro(dentroScelto, 12), serve.scheda, vuolDire.scheda, seLo.scheda, seLi.scheda);
        JPanel pieno = Bordo(14, 0);
        pieno.add(sinistra, BorderLayout.CENTER);
        pieno.add(colonnaDestra, BorderLayout.EAST);
        centro.setOpaque(false);
        centro.add(vuoto, VUOTO);
        centro.add(pieno, DATI);
        return centro;
    }

    private void Prepara(JTable t, String nome, TableRowSorter<DefaultTableModel> sorter, JScrollPane scorri, int selezione, String... aiuti) {
        t.setName(nome);
        t.setRowSorter(sorter);
        t.setSelectionMode(selezione);
        Set<Integer> tutte = new LinkedHashSet<>();
        for (int i = 0; i < t.getModel().getColumnCount(); i++) tutte.add(i);
        t.putClientProperty("ColonneSenzaSomma", tutte);
        Tabelle.Tabelle_InizializzaHeader(t);
        Tabelle.ColoraTabellaSemplice(t);
        PreparaElenco(t, ALTEZZA_INTESTAZIONE);
        for (int i : tutte) {
            ColonnaDi(t, i).setCellRenderer(t.getModel().getColumnClass(i) != Integer.class ? new Cella(Colonne.TESTO) : new Cella(Colonne.QUANTITA) {
                @Override
                String Testo(JTable tab, Object valore, int r) {
                    return (Integer) valore == 0 ? "" : Numero((Integer) valore);
                }
            });
        }
        SegueLarghezza(t, scorri, ALTEZZA_INTESTAZIONE);
        Tabelle.TooltipHeaderColonne(t, aiuti);
        t.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseReleased(MouseEvent e) {
                azioni.Menu(t, e, -1);
            }
        });
    }

    private void PreparaTabelle() {
        Prepara(elenco, "GestioneDocumentale_Elenco", ordine, scorriElenco, ListSelectionModel.MULTIPLE_INTERVAL_SELECTION, "Il file, o lo scarico. Con un doppio clic se ne apre una copia",
                "Un file caricato, uno scarico da API o dalla blockchain, un giustificativo", "Dove si trovano i suoi movimenti, o il conto di un estratto", "Quando è entrato nel programma",
                "Il primo movimento, o l'inizio del periodo scritto sul giustificativo", "L'ultimo movimento, o la fine del periodo", "I movimenti che ne nascono, o quelli collegati se non ne nascono", "A che cosa serve oggi", null);
        ColonnaDi(elenco, NOME).setCellRenderer(new Cella(Colonne.TESTO) {
            @Override
            String Suggerimento(JTable t, Object valore, int r, String t2) {
                return SchedaUI.Suggerimento(righe.get(r).registro.NomeOriginale);
            }
        });
        ColonnaDi(elenco, STATO).setCellRenderer(new ColonnaPastiglie() {
            @Override
            StatoAnno Stato(JTable t, int r) {
                return Principale_GestioneDocumentale.Stato(righe.get(r));
            }

            @Override
            String Suggerimento(JTable t, int r) {
                return Principale_GestioneDocumentale.Stato(righe.get(r)).inPiu();
            }
        });
        Nascondi(elenco, ID);
        elenco.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || riempimento) return;
            List<Integer> ora = new ArrayList<>();
            for (Doc d : Scelti()) ora.add(d.Id());
            if (ora.size() == scelti.size() && scelti.containsAll(ora)) return;
            scelti.clear();
            scelti.addAll(ora);
            MostraDestra();
        });
        elenco.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e) && elenco.getSelectedRowCount() == 1) Apri();
            }
        });

        Prepara(perWallet, "GestioneDocumentale_Wallet", ordineWallet, scorriWallet, ListSelectionModel.SINGLE_SELECTION, "L'exchange o il wallet. Con un doppio clic se ne vedono i movimenti",
                "I movimenti nati da questo documento", "I movimenti collegati a questo documento, nati altrove", "Il primo dei suoi movimenti", "L'ultimo dei suoi movimenti", null);
        Nascondi(perWallet, W_CHIAVE);
        perWallet.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int r = perWallet.getSelectedRow();
                List<Doc> l = Scelti();
                if (e.getClickCount() != 2 || !SwingUtilities.isLeftMouseButton(e) || r < 0 || l.size() != 1) return;
                PerWallet w = l.get(0).wallet.get((String) modelloWallet.getValueAt(perWallet.convertRowIndexToModel(r), W_CHIAVE));
                if (w != null) ApriMovimenti(String.valueOf(l.get(0).Id()), w.chiave, w.dal, w.al);
            }
        });

        Prepara(tabellaSenza, "GestioneDocumentale_Senza", ordineSenza, scorriSenza, ListSelectionModel.SINGLE_SELECTION, "L'exchange, o il gruppo wallet e la rete di un indirizzo", "I movimenti di cui è conservato il documento",
                "I movimenti importati di cui non si sa il file", "Un documento da cui arrivano non c'è", "Il primo movimento senza documento", "L'ultimo movimento senza documento", "Quanti dei movimenti importati hanno il documento", null);
        ColonnaDi(tabellaSenza, S_NOME).setCellRenderer(new Cella(Colonne.TESTO) {
            @Override
            String Suggerimento(JTable t, Object valore, int r, String t2) {
                return SchedaUI.Suggerimento(righeSenza.get(r).chiave);
            }
        });
        ColonnaDi(tabellaSenza, S_STATO).setCellRenderer(new ColonnaPastiglie() {
            @Override
            StatoAnno Stato(JTable t, int r) {
                return Principale_GestioneDocumentale.Stato(righeSenza.get(r));
            }

            @Override
            String Suggerimento(JTable t, int r) {
                return Principale_GestioneDocumentale.Stato(righeSenza.get(r)).inPiu();
            }
        });
        Nascondi(tabellaSenza, S_CHIAVE);
        tabellaSenza.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || riempimento) return;
            Senza w = WalletScelto();
            if (w == null || w.chiave.equals(walletScelto)) return;
            walletScelto = w.chiave;
            MostraDestra();
        });

        contenuto.setName("GestioneDocumentale_Contenuto");
        contenuto.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        Tabelle.Tabelle_ApplicaHeaderBoldCentrato(contenuto);
        contenuto.setDefaultRenderer(Object.class, new CellaGrezza());
        PreparaElenco(contenuto, ALTEZZA_INTESTAZIONE);
        contenuto.getTableHeader().setPreferredSize(null);
        contenuto.getTableHeader().setReorderingAllowed(false);
        contenuto.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseReleased(MouseEvent e) {
                azioni.Menu(contenuto, e, -1);
            }
        });
        scorriContenuto.getViewport().addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                LarghezzeContenuto();
            }
        });
        Larghezze();
    }

    /** La colonna del contenuto con dei numeri, da allineare a destra: solo quella degli scarichi, un CSV resta com'è. */
    private static final String A_DESTRA = "GestioneDocumentale.aDestra";

    /** Il testo com'è nel file: niente HTML e niente date riscritte. */
    private static final class CellaGrezza extends Tabelle.CellaConRipiegoFont {
        private static final long serialVersionUID = 1L;

        CellaGrezza() {
            putClientProperty("html.disable", Boolean.TRUE);
        }

        @Override
        protected void setValue(Object valore) {
            String s = valore == null ? "" : valore.toString();
            setText(s);
            java.awt.Font f = getFont(), r = FontApplicazione.PerTesto(f, s);
            if (r != f) setFont(r);
        }

        @Override
        public Component getTableCellRendererComponent(JTable t, Object valore, boolean scelta, boolean fuoco, int riga, int colonna) {
            super.getTableCellRendererComponent(t, valore, scelta, false, riga, colonna);
            setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
            setHorizontalAlignment(Integer.valueOf(colonna).equals(t.getClientProperty(A_DESTRA)) ? RIGHT : LEFT);
            if (!scelta) {
                setBackground(SfondoRiga(riga));
                setForeground(UIManager.getColor("Label.foreground"));
            }
            return this;
        }
    }

    /** Su una finestra stretta spariscono prima le colonne che si leggono anche a destra. */
    private void Larghezze() {
        int w = getWidth();
        boolean minima = w > 0 && w < 900, stretta = w > 0 && w < 1200;
        Colonna(elenco, NOME, "Documento", minima ? 140 : w > 0 && w < 1040 ? 190 : stretta ? 210 : 220, 300, null);
        Colonna(elenco, VIA, "Arriva da", 100, 105, null);
        Colonna(elenco, WALLET, "Exchange o wallet", 110, 160, null);
        Colonna(elenco, IMPORTATO, "Importato il", 90, 96, null);
        Colonna(elenco, DAL, "Dal", 86, 92, null);
        Colonna(elenco, AL, "Al", 86, 92, null);
        Colonna(elenco, MOVIMENTI, "Movimenti", 80, 84, null);
        Colonna(elenco, STATO, "Stato", minima ? 148 : 164, 170, null);
        if (w > 0 && w < 1350) Nascondi(elenco, VIA);
        if (stretta) Nascondi(elenco, DAL, AL);
        if (w > 0 && w < 1040) Nascondi(elenco, WALLET);
        if (minima) Nascondi(elenco, IMPORTATO);
        AdattaScorrimento(elenco, scorriElenco, ALTEZZA_INTESTAZIONE);
        Colonna(perWallet, W_NOME, "Exchange o wallet", 120, 260, null);
        Colonna(perWallet, W_MOVIMENTI, "Movimenti", 80, 100, null);
        Colonna(perWallet, W_COLLEGATI, "Collegati", 78, 100, null);
        Colonna(perWallet, W_DAL, "Primo", 86, 105, null);
        Colonna(perWallet, W_AL, "Ultimo", 86, 105, null);
        AdattaScorrimento(perWallet, scorriWallet, ALTEZZA_INTESTAZIONE);
        Colonna(tabellaSenza, S_NOME, "Exchange o wallet", minima ? 112 : 120, 210, null);
        Colonna(tabellaSenza, S_CON, "Con documento", 104, 115, null);
        Colonna(tabellaSenza, S_SENZA, "Senza documento", 116, 125, null);
        Colonna(tabellaSenza, S_ALTRI, "A mano o generati", 122, 132, null);
        Colonna(tabellaSenza, S_DAL, "Dal", 86, 96, null);
        Colonna(tabellaSenza, S_AL, "Al", 86, 96, null);
        Colonna(tabellaSenza, S_STATO, "Stato", minima ? 148 : 160, 170, null);
        if (stretta) Nascondi(tabellaSenza, S_DAL, S_AL);
        if (w > 0 && w < 1040) Nascondi(tabellaSenza, S_ALTRI);
        if (minima) Nascondi(tabellaSenza, S_CON);
        AdattaScorrimento(tabellaSenza, scorriSenza, ALTEZZA_INTESTAZIONE);
    }

    // ------------------------------------------------------------------------------------------------ riempimento

    /** Rilegge il registro, i movimenti e chi usa i documenti, tenendo quello che era scelto. */
    void Ricarica() {
        usi = Usi.Leggi();
        quadro = Calcola();
        Aggiorna();
    }

    /** Il riquadro dei movimenti senza documento è quello scelto. */
    private boolean VistaSenza() {
        return CARTA_SENZA.equals(carta);
    }

    private List<Doc> DellaCarta(String c) {
        return quadro.documenti().stream().filter(d -> c.equals(CARTA_TUTTI) || d.famiglia.nome.equals(c)).toList();
    }

    private static boolean Passa(Doc d, int filtro) {
        return switch (filtro) {
            case CON_MOVIMENTI -> d.movimenti > 0;
            case SOLO_COLLEGATI -> d.movimenti == 0 && d.collegati > 0;
            case SENZA_MOVIMENTI -> d.SenzaMovimenti();
            default -> true;
        };
    }

    private static void Etichetta(JToggleButton b, String nome, long n) {
        b.setText(nome + " (" + Numero(n) + ")");
        b.setPreferredSize(null);
        b.setPreferredSize(new Dimension(b.getPreferredSize().width, 30));
    }

    private void Aggiorna() {
        List<String> nomi = new ArrayList<>(List.of(CARTA_TUTTI));
        for (Famiglia f : Famiglia.values()) nomi.add(f.nome);
        nomi.add(CARTA_SENZA);
        boolean pieno = !quadro.documenti().isEmpty() || !quadro.wallet().isEmpty();
        carte.setVisible(pieno);
        barra.setVisible(pieno);
        carte.Riempi(nomi, this::Carta, c -> {
            carta = c;
            Aggiorna();
        });
        carte.Accendi(carta);
        List<Doc> suoi = DellaCarta(carta);
        String[] etichette = {"Tutti", "Con movimenti", "Solo collegati", "Senza movimenti"};
        for (int i = 0; i < filtri.length; i++) {
            int k = i;
            Etichetta(filtri[i], etichette[i], suoi.stream().filter(d -> Passa(d, k)).count());
        }
        Barra();
        righe = suoi.stream().filter(d -> Passa(d, filtro)).toList();
        righeSenza = quadro.wallet();
        boolean niente = VistaSenza() ? righeSenza.isEmpty() : righe.isEmpty();
        if (niente) Vuoto(pieno);
        carteCentro.show(centro, niente ? VUOTO : DATI);
        carteSinistra.show(sinistra, VistaSenza() ? SENZA : DATI);
        Riempi();
        Icone.AdattaIconeAlTema(this);
        revalidate();
        repaint();
    }

    /** I filtri dei documenti, o che cosa vuol dire l'ultimo riquadro. Si rifà solo quando si passa dall'uno all'altro. */
    private void Barra() {
        String segnaposto = VistaSenza() ? "Cerca un exchange o un wallet" : "Cerca un documento o un wallet";
        if (segnaposto.equals(cerca.getClientProperty("JTextField.placeholderText"))) return;
        cerca.putClientProperty("JTextField.placeholderText", segnaposto);
        cerca.setToolTipText(VistaSenza() ? "Mostra solo gli exchange e i wallet che contengono il testo" : "Mostra solo i documenti che contengono il testo, nel nome o nel wallet");
        barra.removeAll();
        if (VistaSenza()) {
            JPanel p = Bordo(10, 0);
            p.add(spiegaSenza, BorderLayout.CENTER);
            p.add(Fila(0, cerca), BorderLayout.EAST);
            barra.add(p, BorderLayout.CENTER);
        } else {
            barra.add(new DueEstremi(selettoreFiltri, Fila(0, cerca)), BorderLayout.CENTER);
        }
    }

    private CartaAnno Carta(String nome) {
        if (nome.equals(CARTA_SENZA)) {
            long wallet = quadro.wallet().stream().filter(w -> w.senza > 0).count();
            return new CartaAnno(nome, Numero(quadro.MovimentiSenzaDocumento()), MascheraUI.EtichettaPiccola("movimenti su " + wallet + " wallet"));
        }
        List<Doc> l = DellaCarta(nome);
        int movimenti = l.stream().mapToInt(d -> d.movimenti).sum(), collegati = l.stream().mapToInt(d -> d.collegati).sum();
        return new CartaAnno(nome, Numero(l.size()), MascheraUI.EtichettaPiccola(nome.equals(Famiglia.GIUSTIFICATIVI.nome) ? "e quietanze, " + Numero(collegati) + (collegati == 1 ? " collegato" : " collegati") : Movimenti(movimenti)));
    }

    private void Vuoto(boolean pieno) {
        if (!pieno) {
            titoloVuoto.setText("Nessun documento");
            testoVuoto.setText("I file che importi e gli scarichi dagli exchange e dalla blockchain si conservano da soli, e compaiono qui.");
        } else {
            titoloVuoto.setText("Nessun documento in questo elenco");
            testoVuoto.setText(filtro == TUTTI ? "Gli altri riquadri mostrano gli altri tipi." : "Con Tutti si vedono gli altri.");
        }
    }

    private void Riempi() {
        riempimento = true;
        try {
            GUI_CoperturaRapporti.Riempi(ordine, modello, () -> {
                for (Doc d : righe) {
                    modello.addRow(new Object[] {d.nome, d.arriva, d.Wallet(), d.Importato().toString(), d.Dal(), d.Al(), d.movimenti > 0 ? d.movimenti : d.collegati, Principale_GestioneDocumentale.Stato(d).testo(), d.Id()});
                }
            });
            GUI_CoperturaRapporti.Riempi(ordineSenza, modelloSenza, () -> {
                for (Senza w : righeSenza) modelloSenza.addRow(new Object[] {w.nome, w.conDocumento, w.senza, w.altri, w.dal, w.al, Principale_GestioneDocumentale.Stato(w).testo(), w.chiave});
            });
            if (popup == null && Finestra() != null) popup = new Tabelle_PopupSelezioneMultipla(Finestra());
            Filtri();
            Riseleziona();
        } finally {
            riempimento = false;
        }
        AltezzaElenco();
        AdattaScorrimento(elenco, scorriElenco, ALTEZZA_INTESTAZIONE);
        AdattaScorrimento(tabellaSenza, scorriSenza, ALTEZZA_INTESTAZIONE);
        MostraDestra();
    }

    private void Filtri() {
        GUI_CoperturaRapporti.Filtra(elenco, VistaSenza() ? null : cerca, popup);
        GUI_CoperturaRapporti.Filtra(tabellaSenza, VistaSenza() ? cerca : null, popup);
    }

    private void Filtra() {
        riempimento = true;
        try {
            Filtri();
            Riseleziona();
        } finally {
            riempimento = false;
        }
        MostraDestra();
    }

    /** I documenti e il wallet di prima se si vedono ancora, altrimenti il primo dell'elenco. */
    private void Riseleziona() {
        elenco.clearSelection();
        for (int i = 0; i < elenco.getRowCount(); i++) {
            if (scelti.contains((Integer) modello.getValueAt(elenco.convertRowIndexToModel(i), ID))) elenco.addRowSelectionInterval(i, i);
        }
        if (elenco.getSelectedRow() < 0 && elenco.getRowCount() > 0) elenco.setRowSelectionInterval(0, 0);
        if (elenco.getSelectedRow() >= 0) elenco.scrollRectToVisible(elenco.getCellRect(elenco.getSelectedRow(), 0, true));
        if (elenco.getRowCount() > 0) {
            scelti.clear();
            for (Doc d : Scelti()) scelti.add(d.Id());
        }
        tabellaSenza.clearSelection();
        for (int i = 0; i < tabellaSenza.getRowCount(); i++) {
            if (modelloSenza.getValueAt(tabellaSenza.convertRowIndexToModel(i), S_CHIAVE).equals(walletScelto)) tabellaSenza.setRowSelectionInterval(i, i);
        }
        if (tabellaSenza.getSelectedRow() < 0 && tabellaSenza.getRowCount() > 0) tabellaSenza.setRowSelectionInterval(0, 0);
        if (WalletScelto() != null) walletScelto = WalletScelto().chiave;
    }

    /** L'elenco è alto quanto le sue righe, ma lascia sempre posto al contenuto: lo spazio non dipende dal documento scelto, o l'elenco salterebbe a ogni clic. */
    private void AltezzaElenco() {
        int alta = elenco.getRowHeight();
        int spazio = sinistra.getHeight() - 12 - 38 - ALTEZZA_INTESTAZIONE - RIGHE_SOTTO * alta;
        int ciStanno = sinistra.getHeight() <= 0 ? 8 : Math.max(4, (spazio - ALTEZZA_INTESTAZIONE - 3) / alta);
        int alte = ALTEZZA_INTESTAZIONE + Math.max(1, Math.min(ciStanno, modello.getRowCount())) * alta + 3;
        if (scorriElenco.isPreferredSizeSet() && scorriElenco.getPreferredSize().height == alte) return;
        scorriElenco.setPreferredSize(new Dimension(100, alte));
        scorriElenco.setMinimumSize(new Dimension(100, ALTEZZA_INTESTAZIONE + 2 * alta));
        SwingUtilities.invokeLater(this::revalidate);
    }

    /** I documenti scelti, nell'ordine in cui si vedono. */
    private List<Doc> Scelti() {
        List<Doc> l = new ArrayList<>();
        for (int r : elenco.getSelectedRows()) l.add(righe.get(elenco.convertRowIndexToModel(r)));
        return l;
    }

    private List<Integer> Ids() {
        return Scelti().stream().map(Doc::Id).toList();
    }

    private Senza WalletScelto() {
        int r = tabellaSenza.getSelectedRow();
        return r < 0 ? null : righeSenza.get(tabellaSenza.convertRowIndexToModel(r));
    }

    // ------------------------------------------------------------------------------------------------ a destra

    private void MostraDestra() {
        if (VistaSenza()) MostraWallet();
        else MostraScelti();
    }

    private void Destra(List<? extends JComponent> cheCosE, List<Fatto> aCheServe, List<Fatto> cheVuolDire, List<Fatto> seUno, List<Fatto> sePiu) {
        Metti(dentroScelto, 8, cheCosE);
        serve.Mostra(aCheServe);
        vuolDire.Mostra(cheVuolDire);
        seLo.Mostra(seUno);
        seLi.Mostra(sePiu);
        revalidate();
        repaint();
        if (colonnaDestra != null) SwingUtilities.invokeLater(() -> colonnaDestra.getVerticalScrollBar().setValue(0));
    }

    private static void Dato(JPanel dove, String nome, String valore) {
        JLabel v = Testuale(new JLabel(" "));
        v.setText(valore.isEmpty() ? "-" : valore);
        dove.add(MascheraUI.Campo(nome, v));
    }

    private static JPanel Dati() {
        JPanel dati = new JPanel(new GridLayout(0, 2, 14, 6));
        dati.setOpaque(false);
        return dati;
    }

    private static String Italiana(String iso) {
        return FunzioniDate.DataItaliana(iso);
    }

    private void MostraScelti() {
        List<Doc> l = Scelti();
        Doc d = l.size() == 1 ? l.get(0) : null;
        GUI_CoperturaRapporti.Riempi(ordineWallet, modelloWallet, () -> {
            if (d != null) for (PerWallet w : d.wallet.values()) modelloWallet.addRow(new Object[] {w.nome, w.movimenti, w.collegati, w.dal, w.al, w.chiave});
        });
        AdattaScorrimento(perWallet, scorriWallet, ALTEZZA_INTESTAZIONE);
        int quanti = d == null ? 0 : d.wallet.size();
        Etichetta(viste[1], "Per wallet", quanti);
        viste[1].setEnabled(quanti > 0);
        viste[1].setToolTipText(quanti > 0 ? "Quanti movimenti ha su ogni exchange o wallet" : "Questo documento non ha movimenti");
        if (quanti == 0) viste[0].setSelected(true);
        LeggiContenuto(d);
        Vista();
        if (l.isEmpty()) {
            Destra(List.of(new JLabel("Con i filtri scelti non resta nessun documento.")), List.of(), List.of(), List.of(), List.of());
        } else if (d != null) {
            Destra(CheCosE(d), Fatti(d), List.of(), Effetti(l, usi), List.of());
        } else {
            boolean insieme = l.stream().allMatch(x -> x.movimenti == 0);
            Destra(CheCosaSono(l), List.of(), List.of(), List.of(), insieme ? Effetti(l, usi)
                    : List.of(new Fatto("Insieme non si possono eliminare", "Da qualcuno di questi documenti nascono dei movimenti.\nUn documento si elimina con i suoi movimenti scegliendolo da solo.")));
        }
    }

    private List<JComponent> CheCosE(Doc d) {
        JTextArea nome = GUI_Dashboard.TestoACapo(d.nome);
        nome.setFont(Grande("", d.nome.length() > 24 ? 3f : 7f).getFont());
        List<JComponent> l = new ArrayList<>(List.of(Pillola(Principale_GestioneDocumentale.Stato(d)), nome));
        if (!d.nome.equals(d.registro.NomeOriginale)) {
            JLabel file = Testuale(MascheraUI.EtichettaPiccola(" "));
            file.setText(d.registro.NomeOriginale);
            file.setToolTipText(SchedaUI.Suggerimento(d.registro.NomeOriginale));
            l.add(file);
        }
        JPanel dati = Dati();
        Dato(dati, "Importato il", Principale_SituazioneImport.Data(d.Importato()));
        Dato(dati, "Dimensione", d.copia ? Principale_DocumentiFonte.DimensioneLeggibile(DocumentiFonte.DimensioneOriginale(d.Id())) : "");
        boolean movimenti = !d.SenzaMovimenti() && !d.ConPeriodo();
        Dato(dati, movimenti ? "Primo movimento" : "Dal", Italiana(d.Dal()));
        Dato(dati, movimenti ? "Ultimo movimento" : "Al", Italiana(d.Al()));
        Dato(dati, "Movimenti", Numero(d.movimenti));
        Dato(dati, "Solo collegati", Numero(d.collegati));
        l.add(dati);
        Primario(apri, "Apri una copia", "Documento", "Apre una copia del documento con il programma del computer. L'originale non cambia");
        apri.setEnabled(d.copia);
        l.add(apri);
        if (!d.SenzaMovimenti()) Secondario(vai, "Vedi i movimenti", "Tabella", "Apre Transazioni con i soli movimenti di questo documento. Azzera tutti riporta com'era");
        else if (!d.versamenti.isEmpty()) Secondario(vai, "Vai a Versamenti", "Tabella", "Apre la scheda Versamenti di Dichiarazioni");
        else if (d.registro.EGiustificativo()) Secondario(vai, "Vai a Giustificativi acquisti", "Tabella", "Apre la scheda Giustificativi acquisti di Dichiarazioni");
        if (!d.SenzaMovimenti() || !d.versamenti.isEmpty() || d.registro.EGiustificativo()) l.add(vai);
        l.add(EsportaElimina("Esporta", "Elimina", d.copia, true));
        return l;
    }

    private List<JComponent> CheCosaSono(List<Doc> l) {
        boolean movimenti = l.stream().anyMatch(d -> d.movimenti > 0), copia = l.stream().allMatch(d -> d.copia);
        LocalDate[] importati = Importati(l);
        JPanel dati = Dati();
        Dato(dati, "Importati dal", Principale_SituazioneImport.Data(importati[0]));
        Dato(dati, "Al", Principale_SituazioneImport.Data(importati[1]));
        Dato(dati, "Movimenti", Numero(l.stream().mapToInt(d -> d.movimenti).sum()));
        Dato(dati, "Solo collegati", Numero(l.stream().mapToInt(d -> d.collegati).sum()));
        return List.of(Titolo(l.size() + " documenti scelti"), dati, EsportaElimina("Esporta i " + l.size(), "Elimina i " + l.size(), copia, !movimenti));
    }

    private JPanel EsportaElimina(String uno, String due, boolean conCopia, boolean siElimina) {
        Secondario(esporta, uno, "Salva", conCopia ? "Scrive una copia in una cartella a scelta" : "Di qualche documento la copia non c'è più");
        esporta.setEnabled(conCopia);
        Secondario(elimina, due, "Cestino", siElimina ? "Chiede conferma. L'effetto è scritto qui sotto" : "Un documento con i suoi movimenti si elimina scegliendolo da solo");
        elimina.setEnabled(siElimina);
        JPanel p = new JPanel(new GridLayout(1, 2, 8, 0));
        p.setOpaque(false);
        p.add(esporta);
        p.add(elimina);
        return p;
    }

    private void MostraWallet() {
        Senza w = WalletScelto();
        if (w == null) {
            Destra(List.of(new JLabel("Con i filtri scelti non resta nessun wallet.")), List.of(), List.of(), List.of(), List.of());
            return;
        }
        List<JComponent> l = new ArrayList<>(List.of(Pillola(Principale_GestioneDocumentale.Stato(w)), Titolo(w.nome)));
        JPanel dati = Dati();
        Dato(dati, "Senza documento", Numero(w.senza));
        Dato(dati, "Con documento", Numero(w.conDocumento));
        Dato(dati, "Dal", Italiana(w.dal));
        Dato(dati, "Al", Italiana(w.al));
        l.add(dati);
        if (w.Raccordabile()) {
            Primario(raccorda, "Raccorda un estratto", "Catena", "Collega un CSV di " + w.nome + " ai movimenti che ci sono già");
            l.add(raccorda);
        }
        if (w.senza > 0) {
            Secondario(vai, "Vedi i movimenti", "Tabella", "Apre Transazioni con i movimenti senza documento di questo wallet, compresi quelli scritti a mano o generati nello stesso periodo");
            l.add(vai);
        }
        Destra(l, List.of(), Principale_GestioneDocumentale.Fatti(w), List.of(), List.of());
    }

    // ------------------------------------------------------------------------------------------------ contenuto

    private void Vista() {
        if (viste[1].isSelected()) {
            carteSotto.show(sotto, PER_WALLET);
            sottotitolo.setText(" ");
            return;
        }
        Anteprima a = anteprima;
        String motivo = null, spiega = " ";
        if (mostrato == 0) motivo = Scelti().isEmpty() ? "Nessun documento scelto." : "Il contenuto si vede scegliendo un documento solo.";
        else if (a != null) {
            switch (a.tipo()) {
                case NESSUNA -> motivo = "L'anteprima non c'è per questo tipo di file.\nSi apre con il programma del computer, da «Apri una copia».";
                case ILLEGGIBILE -> motivo = "Il contenuto non si può leggere.\nLa copia conservata manca o è rovinata.";
                case TESTO -> {
                    if (a.testo().isEmpty()) motivo = "Il file è vuoto.";
                    else if (a.continua()) spiega = "Le prime " + Principale_AnteprimaDocumento.RIGHE + " righe del file";
                }
                case RICHIESTE -> {
                    if (a.righe().isEmpty()) motivo = "Lo scarico non contiene nessuna risposta.";
                    else spiega = a.continua() ? "Le prime " + a.righe().size() + " richieste dello scarico" : a.righe().size() == 1 ? "Una richiesta" : "Le " + a.righe().size() + " richieste dello scarico";
                }
                case TABELLA -> spiega = (a.continua() ? "Le prime " + a.righe().size() + " righe" : a.righe().size() == 1 ? "Una riga" : "Tutte le " + a.righe().size() + " righe")
                        + (a.prima() == 0 ? "" : a.prima() == 1 ? ", dopo una di intestazione" : ", dopo " + a.prima() + " di intestazione");
            }
        }
        sottotitolo.setText(spiega);
        if (motivo != null) {
            avviso.setText(motivo);
            carteSotto.show(sotto, AVVISO);
        } else if (a != null) {
            carteSotto.show(sotto, a.tipo() == Principale_AnteprimaDocumento.Tipo.TESTO ? TESTO : TABELLA);
        }
    }

    /** Legge il contenuto fuori dall'EDT: uno scarico può avere risposte di molti megabyte. */
    private void LeggiContenuto(Doc d) {
        int id = d == null ? 0 : d.Id();
        if (id == mostrato && (id == 0 || anteprima != null)) return;
        mostrato = id;
        anteprima = null;
        if (d == null) return;
        Principale_AnteprimaDocumento.Tipo tipo = Principale_AnteprimaDocumento.TipoDi(d.registro);
        //il registro si legge qui: la connessione al database è dell'EDT
        File copia = DocumentiFonte.FileConservato(id);
        //quello di prima resta a video finché non serve dire che si sta leggendo, o ogni clic farebbe lampeggiare la scheda
        Timer lento = new Timer(250, e -> {
            if (mostrato != id || anteprima != null || viste[1].isSelected()) return;
            avviso.setText("Lettura del contenuto.");
            sottotitolo.setText(" ");
            carteSotto.show(sotto, AVVISO);
        });
        lento.setRepeats(false);
        lento.start();
        new SwingWorker<Anteprima, Void>() {
            @Override
            protected Anteprima doInBackground() {
                return Principale_AnteprimaDocumento.Leggi(copia, tipo);
            }

            @Override
            protected void done() {
                lento.stop();
                if (mostrato != id) return;
                try {
                    anteprima = get();
                } catch (InterruptedException | ExecutionException ex) {
                    LoggerGC.ScriviErrore(ex);
                    anteprima = Anteprima.Vuota(Principale_AnteprimaDocumento.Tipo.ILLEGGIBILE);
                }
                Contenuto(anteprima);
                Vista();
            }
        }.execute();
    }

    private void Contenuto(Anteprima a) {
        testo.setText(a.testo());
        testo.setCaretPosition(0);
        contenuto.putClientProperty(A_DESTRA, a.tipo() == Principale_AnteprimaDocumento.Tipo.RICHIESTE ? a.colonne().length - 1 : null);
        modelloContenuto.setDataVector(a.righe().toArray(Object[][]::new), a.colonne());
        LarghezzeContenuto();
        scorriContenuto.getViewport().setViewPosition(new java.awt.Point(0, 0));
    }

    /** Ogni colonna quanto il suo contenuto. Se avanza spazio se lo dividono, altrimenti la tabella scorre di lato. */
    private void LarghezzeContenuto() {
        if (contenuto.getColumnCount() == 0) return;
        int somma = 0;
        for (int c = 0; c < contenuto.getColumnCount(); c++) {
            int w = contenuto.getTableHeader().getDefaultRenderer().getTableCellRendererComponent(contenuto, contenuto.getColumnName(c), false, false, 0, c).getPreferredSize().width + 16;
            for (int r = 0; r < Math.min(60, contenuto.getRowCount()); r++) w = Math.max(w, contenuto.prepareRenderer(contenuto.getCellRenderer(r, c), r, c).getPreferredSize().width + 4);
            w = Math.max(50, Math.min(320, w));
            contenuto.getColumnModel().getColumn(c).setPreferredWidth(w);
            somma += w;
        }
        contenuto.setAutoResizeMode(somma < scorriContenuto.getViewport().getWidth() ? JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS : JTable.AUTO_RESIZE_OFF);
    }

    // ------------------------------------------------------------------------------------------------ azioni

    private void Apri() {
        List<Doc> l = Scelti();
        if (l.size() == 1) Principale_DocumentiFonte.ApriDocumento(l.get(0).Id(), Finestra());
    }

    private void Vai() {
        if (VistaSenza()) {
            Senza w = WalletScelto();
            if (w != null) ApriMovimenti(Principale_FiltriMovimenti.DOC_SENZA, w.chiave, w.dal, w.al);
            return;
        }
        List<Doc> l = Scelti();
        if (l.size() != 1) return;
        Doc d = l.get(0);
        if (!d.SenzaMovimenti()) ApriMovimenti(String.valueOf(d.Id()), null, d.primo, d.ultimo);
        else if (!d.versamenti.isEmpty()) azioni.Versamenti();
        else azioni.Giustificativi();
    }

    private void ApriMovimenti(String documento, String wallet, String dal, String al) {
        if (!dal.isEmpty()) azioni.ApriMovimenti(documento, wallet, LocalDate.parse(dal), LocalDate.parse(al));
    }

    private void Raccorda(Senza w) {
        azioni.Raccorda(w == null ? null : w.chiave);
        Ricarica();
    }

    private void Elimina() {
        Principale_DocumentiFonte.EsitoEliminazione esito = Principale_DocumentiFonte.EliminaDocumenti(Ids(), Finestra());
        if (!esito.Modificato()) return;
        //Il ricalcolo va fatto PRIMA del messaggio, non dopo : il WINDOW_GAINED_FOCUS lasciato dalla conferma che si è appena chiusa verrebbe
        //smaltito dentro il ciclo di eventi modale del messaggio, che resterebbe grigio per tutta la durata del calcolo (come in
        //Principale.Funzione_EliminaMovimenti)
        if (esito.MovimentiCambiati()) azioni.MovimentiCambiati();
        Ricarica();
        if (!esito.MovimentiCambiati()) return;
        String titolo = esito.Movimenti() > 0
                ? Movimenti(esito.Movimenti()) + (esito.Movimenti() == 1 ? " eliminato" : " eliminati") + " insieme al documento"
                : Movimenti(esito.Collegamenti()) + (esito.Collegamenti() == 1 ? " ha perso" : " hanno perso") + " il collegamento al documento";
        Messaggi.SuccessMessage("Documento eliminato", titolo, "Con Salva, in Transazioni, l'eliminazione diventa definitiva.<br>Fino ad allora Annulla riporta tutto com'era, documento compreso.", Finestra());
    }

    private Window Finestra() {
        return SwingUtilities.getWindowAncestor(this);
    }

    // ------------------------------------------------------------------------------------------------ prova

    /** Per i test e le prove: la tabella dei documenti. */
    JTable Elenco() {
        return elenco;
    }

    /** Per i test e le prove: i wallet con i movimenti senza documento. */
    JTable TabellaSenza() {
        return tabellaSenza;
    }

    /** Per i test e le prove: i wallet del documento scelto. */
    JTable TabellaWallet() {
        return perWallet;
    }

    /** Per i test e le prove: il contenuto del documento scelto. */
    JTable Contenuto() {
        return contenuto;
    }

    /** Per i test e le prove: l'anteprima del documento scelto, {@code null} mentre si legge. */
    Anteprima LAnteprima() {
        return anteprima;
    }

    /** Per i test e le prove: le carte in alto, da sinistra. */
    List<JToggleButton> Carte() {
        return carte.Carte();
    }

    /** Per i test e le prove: preme un filtro. */
    void ScegliFiltro(int quale) {
        filtri[quale].doClick(0);
    }

    /** Per i test e le prove: scrive nel campo di ricerca. */
    void Cerca(String cosa) {
        cerca.setText(cosa);
    }

    /** Per i test e le prove: seleziona dei documenti dal loro id. */
    void ScegliDocumenti(Integer... id) {
        Set<Integer> voluti = Set.of(id);
        elenco.getSelectionModel().setValueIsAdjusting(true);
        elenco.clearSelection();
        for (int i = 0; i < elenco.getRowCount(); i++) {
            if (voluti.contains((Integer) modello.getValueAt(elenco.convertRowIndexToModel(i), ID))) elenco.addRowSelectionInterval(i, i);
        }
        elenco.getSelectionModel().setValueIsAdjusting(false);
    }

    /** Per i test e le prove: il quadro dell'ultima lettura. */
    Quadro IlQuadro() {
        return quadro;
    }
}
