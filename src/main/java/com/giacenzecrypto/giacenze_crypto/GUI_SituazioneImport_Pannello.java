package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.*;
import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import com.giacenzecrypto.giacenze_crypto.Principale_RT_Vista.StatoAnno;
import java.awt.BorderLayout;
import java.awt.CardLayout;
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
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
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
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

/**
 * La scheda <i>Situazione Import Crypto</i> di Analisi Crypto, scritta a mano (disposizione del 25/12/2026): in alto gli anni, a sinistra gli
 * exchange e i wallet con l'anno mese per mese e sotto tutti gli anni o i documenti di quello scelto, a destra fin dove arriva e con che cosa si
 * aggiorna. Calcolo e testi sono in {@link Principale_SituazioneImport}.
 *
 * <p>Regole da non rompere:</p>
 * <ul>
 * <li>L'elenco arriva già calcolato da {@code Principale} dopo ogni aggiornamento dei movimenti ({@link #Mostra}): qui si rileggono solo gli
 * scarichi e i wallet segnati ({@link #Rileggi}), che cambiano anche senza movimenti nuovi.</li>
 * <li>Il wallet scelto si ritrova con la sua chiave, mai per riga.</li>
 * <li>Le finestre di importazione sono quelle di sempre: la scheda le apre già posizionate, non importa niente da sola.</li>
 * </ul>
 */
final class GUI_SituazioneImport_Pannello extends JPanel {

    private static final long serialVersionUID = 1L;

    /** Quello che la scheda chiede alla finestra principale. */
    interface Azioni {
        /** @param exchange l'exchange da proporre, {@code null} per nessuno */
        void CaricaCsv(String exchange);

        void ExchangeApi(String exchange);

        /** @param wallet {@code 0x… (ARB)}, {@code null} per nessuno */
        void Portafogli(String wallet);

        void NuovoMovimento(String wallet);

        /** Apre Transazioni Crypto sui movimenti di un wallet fra due giorni compresi. */
        void ApriMovimenti(String wallet, LocalDate dal, LocalDate al);

        void GestioneDocumentale();

        /** @param colonnaID la colonna del modello con l'ID del movimento, {@code -1} se la tabella non ne ha */
        void Menu(JTable tabella, MouseEvent evento, int colonnaID);
    }

    private static final int NOME = 0, VIA = 1, MESI = 2, NEL = 3, PRIMO = 4, ULTIMO = 5, STATO = 6, CHIAVE = 7;
    private static final int D_NOME = 0, D_TIPO = 1, D_IMPORTATO = 2, D_DAL = 3, D_AL = 4, D_MOVIMENTI = 5, D_ID = 6;
    private static final int ALTEZZA_INTESTAZIONE = 30;
    /** I filtri dello stato: tutti, poi uno per {@link Gruppo}. */
    static final int TUTTI = 0, FERMI = 1, AGGIORNATI = 2, CHIUSI = 3;
    private static final String VUOTO = "vuoto", DATI = "dati", CALENDARIO = "calendario", DOCUMENTI = "documenti";
    private static final int ANNI_A_VISTA = 6;

    private final transient Azioni azioni;
    private final boolean conApi = !VarStatiche.EdizioneStore();

    private final CarteAnni carte = new CarteAnni(this);
    private final JToggleButton[] stati = {new JToggleButton("Tutti", true), new JToggleButton("Si fermano"), new JToggleButton("Aggiornati"), new JToggleButton("Chiusi")};
    private final JTextField cerca = new JTextField(16);
    private JPanel barra;
    private final CardLayout carteCentro = new CardLayout(), carteSotto = new CardLayout();
    private final JPanel centro = new JPanel(carteCentro), sotto = new JPanel(carteSotto);
    private final JLabel titoloVuoto = Grande(" ", 2f);
    private final JTextArea testoVuoto = GUI_Dashboard.TestoACapo("");

    private final DefaultTableModel modello = new DefaultTableModel(new String[] {"Exchange o wallet", "Arriva da", "Mese per mese", "Movimenti", "Primo", "Ultimo", "Stato", "Chiave"}, 0) {
        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }

        @Override
        public Class<?> getColumnClass(int c) {
            return c == MESI || c == NEL ? Integer.class : Object.class;
        }
    };
    private final JTable elenco = new JTable(modello);
    //Un sorter solo per tutta la vita della tabella: il filtro per colonna di Tabelle si aggancia al primo che trova
    private final TableRowSorter<DefaultTableModel> ordine = new TableRowSorter<>(modello);
    private final JScrollPane scorriElenco = new JScrollPane(elenco);

    private final DefaultTableModel modelloDocumenti = new DefaultTableModel(new String[] {"Documento", "Tipo", "Importato il", "Dal", "Al", "Movimenti", "ID"}, 0) {
        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }

        @Override
        public Class<?> getColumnClass(int c) {
            return c == D_MOVIMENTI || c == D_ID ? Integer.class : Object.class;
        }
    };
    private final JTable documenti = new JTable(modelloDocumenti);
    private final TableRowSorter<DefaultTableModel> ordineDocumenti = new TableRowSorter<>(modelloDocumenti);
    private final JScrollPane scorriDocumenti = new JScrollPane(documenti);
    private Tabelle_PopupSelezioneMultipla popup;

    private final JLabel titoloSotto = Testuale(Grande(" ", 1f));
    private final JToggleButton[] viste = {new JToggleButton("Mese per mese", true), new JToggleButton("Documenti")};
    private final CalendarioImport calendario;
    private final CalendarioImport.Legenda legenda = new CalendarioImport.Legenda();
    private final JButton documentale;

    private final JPanel dentroScelto = Bordo(0, 0), dentroFatti = Bordo(0, 0), dentroVie = Bordo(0, 0);
    private final JPanel schedaFatti = MascheraUI.Scheda("Che cosa dicono i movimenti", dentroFatti, null), schedaVie = MascheraUI.Scheda("Da dove arrivano", dentroVie, null);
    private final JButton aggiorna = SezioniUI.Bottone("Carica i suoi file", "Upload", null), vedi = SezioniUI.Bottone("Vedi i movimenti", "Tabella", null);
    private final JCheckBox nonAspetto = new JCheckBox("Non aspetto altri movimenti");
    private JScrollPane colonnaDestra;
    private JPanel selettoreViste;

    /** {@code null} finché i movimenti non sono stati letti la prima volta. */
    private transient List<Wallet> tutti;
    /** Le righe del modello, nello stesso ordine. */
    private transient List<Wallet> righe = List.of();
    private transient Contorno contorno = new Contorno(Map.of(), Set.of(), LocalDate.now());
    private transient Set<String> conChiave = Set.of();
    /** 0 finché l'utente non ne sceglie uno: vale l'ultimo anno chiuso. */
    private int annoScelto;
    private int stato = TUTTI;
    private String scelto;
    private boolean riempimento;

    GUI_SituazioneImport_Pannello(Azioni azioni) {
        this.azioni = azioni;
        calendario = new CalendarioImport((dal, al) -> {
            if (Scelto() != null) azioni.ApriMovimenti(Scelto().chiave, dal, al);
        });
        documentale = SezioniUI.Leggero("Gestione documentale", "Documento", "Apre la scheda con tutti i documenti di origine", azioni::GestioneDocumentale);
        PreparaTabelle();
        setLayout(new BorderLayout(0, 10));
        setBorder(BorderFactory.createEmptyBorder(14, 18, 12, 18));
        JPanel alto = Bordo(0, 10);
        alto.add(Testata(), BorderLayout.NORTH);
        alto.add(carte, BorderLayout.CENTER);
        alto.add(Barra(), BorderLayout.SOUTH);
        add(alto, BorderLayout.NORTH);
        add(Centro(), BorderLayout.CENTER);
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                ColonneElenco();
                ColonneDocumenti();
                AltezzaElenco();
            }
        });
        centro.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                AltezzaElenco();
            }
        });
        aggiorna.addActionListener(e -> Aggiornalo());
        vedi.addActionListener(e -> {
            if (Scelto() != null) azioni.ApriMovimenti(Scelto().chiave, Scelto().primo, Scelto().ultimo);
        });
        nonAspetto.setOpaque(false);
        nonAspetto.setToolTipText("Il wallet passa fra i chiusi e non risulta più fermo. I movimenti e i calcoli non cambiano");
        nonAspetto.addActionListener(e -> {
            if (Scelto() == null) return;
            ScarichiWallet.ImpostaNonAspettato(Scelto().chiave, nonAspetto.isSelected());
            Rileggi();
        });
        //Nasce dopo initComponents: le icone nere vanno adattate al tema qui
        Icone.AdattaIconeAlTema(this);
        Aggiorna();
    }

    // ------------------------------------------------------------------------------------------------ costruzione

    private JPanel Testata() {
        JPanel titoli = Bordo(0, 2);
        titoli.add(Grande("Situazione import", 6f), BorderLayout.NORTH);
        String spiega = "Fino a che giorno arrivano i movimenti di ogni exchange e wallet. Prima quelli che si fermano con qualcosa ancora dentro.";
        JLabel piccola = Testuale(MascheraUI.EtichettaPiccola(spiega));
        //su una finestra stretta si accorcia, invece di spingere i pulsanti fuori
        piccola.setMinimumSize(new Dimension(150, piccola.getPreferredSize().height));
        piccola.setToolTipText(spiega);
        titoli.add(piccola, BorderLayout.CENTER);
        JButton csv = SezioniUI.Bottone("Carica un file", "Upload", null), api = SezioniUI.Bottone("Exchange API", "Chiave", null), portafogli = SezioniUI.Bottone("Gestione Portafogli", "Wallet", null),
                guida = SezioniUI.Bottone("Guida", "Libro", null);
        csv.addActionListener(e -> azioni.CaricaCsv(null));
        api.addActionListener(e -> azioni.ExchangeApi(null));
        api.setVisible(conApi);
        portafogli.addActionListener(e -> azioni.Portafogli(null));
        guida.addActionListener(e -> DocumentiAiuto.Apri(DocumentiAiuto.SITUAZIONE_IMPORT));
        JPanel t = Bordo(12, 0);
        t.add(titoli, BorderLayout.CENTER);
        t.add(Fila(6, Piatto(csv, "Carica un file", "Importa un file scaricato da un exchange"), Piatto(api, "Exchange API", "Scarica i movimenti dagli exchange con una chiave API"),
                Piatto(portafogli, "Gestione Portafogli", "Scarica i movimenti dei wallet dalla blockchain"), Piatto(guida, "Guida", "Apre il manuale di questa scheda")), BorderLayout.EAST);
        return t;
    }

    private JPanel Barra() {
        String[] aiuti = {"Tutti gli exchange e i wallet nati entro l'anno", "Dopo l'ultimo movimento non si sa niente, e dentro c'era ancora qualcosa",
            "Hanno movimenti anche dopo, o sono stati letti fino in fondo dopo", "Rimasti vuoti, o segnati con «Non aspetto altri movimenti»"};
        for (int i = 0; i < stati.length; i++) stati[i].setToolTipText(aiuti[i]);
        cerca.putClientProperty("JTextField.placeholderText", "Cerca un wallet");
        cerca.putClientProperty("JTextField.showClearButton", true);
        cerca.setToolTipText("Mostra solo i wallet che contengono il testo, anche nell'indirizzo");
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
        barra = new DueEstremi(Selettore(stati, i -> {
            stato = i;
            Aggiorna();
        }), Fila(0, cerca));
        return barra;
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

        JPanel incima = Bordo(0, 0);
        incima.add(calendario, BorderLayout.NORTH);
        JScrollPane scorriCalendario = new JScrollPane(new Largo(incima), JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scorriCalendario.setBorder(BorderFactory.createEmptyBorder());
        scorriCalendario.setOpaque(false);
        scorriCalendario.getViewport().setOpaque(false);
        scorriCalendario.getVerticalScrollBar().setUnitIncrement(CalendarioImport.RIGA);
        sotto.setOpaque(false);
        sotto.add(scorriCalendario, CALENDARIO);
        sotto.add(scorriDocumenti, DOCUMENTI);
        selettoreViste = Selettore(viste, i -> Vista());
        JPanel titolo = SezioniUI.Fila(FlowLayout.LEFT, 10, titoloSotto, selettoreViste);
        sotto.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                LarghezzaTitolo();
            }
        });
        titolo.setBorder(BorderFactory.createEmptyBorder(0, -10, 0, 0));
        JPanel giu = Bordo(0, 6);
        giu.add(new DueEstremi(titolo, Fila(0, legenda, documentale)), BorderLayout.NORTH);
        giu.add(sotto, BorderLayout.CENTER);
        giu.setMinimumSize(new Dimension(200, 110));

        JPanel sinistra = Bordo(0, 12);
        sinistra.add(scorriElenco, BorderLayout.NORTH);
        sinistra.add(giu, BorderLayout.CENTER);
        colonnaDestra = ColonnaDestra(this, Riquadro(dentroScelto, 12), schedaFatti, schedaVie);
        JPanel pieno = Bordo(14, 0);
        pieno.add(sinistra, BorderLayout.CENTER);
        pieno.add(colonnaDestra, BorderLayout.EAST);
        centro.setOpaque(false);
        centro.add(vuoto, VUOTO);
        centro.add(pieno, DATI);
        return centro;
    }

    /** Dentro uno scroll prende la larghezza della finestra, così il calendario non scorre mai di lato. */
    private static final class Largo extends SchedaUI.Colonna {
        private static final long serialVersionUID = 1L;

        Largo(JComponent dentro) {
            add(dentro, BorderLayout.CENTER);
        }
    }

    private void PreparaTabelle() {
        elenco.setName("SituazioneImport_Elenco");
        elenco.setRowSorter(ordine);
        elenco.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        elenco.putClientProperty("ColonneSenzaSomma", Set.of(NOME, VIA, MESI, NEL, PRIMO, ULTIMO, STATO, CHIAVE));
        Tabelle.Tabelle_InizializzaHeader(elenco);
        Tabelle.ColoraTabellaSemplice(elenco);
        PreparaElenco(elenco, ALTEZZA_INTESTAZIONE);
        ColonnaDi(elenco, NOME).setCellRenderer(new Cella(Colonne.TESTO) {
            @Override
            String Suggerimento(JTable t, Object valore, int r, String testo) {
                return SchedaUI.Suggerimento(righe.get(r).chiave);
            }
        });
        for (int i : new int[] {VIA, PRIMO, ULTIMO}) ColonnaDi(elenco, i).setCellRenderer(new Cella(Colonne.TESTO));
        ColonnaDi(elenco, NEL).setCellRenderer(new Cella(Colonne.QUANTITA) {
            @Override
            String Testo(JTable t, Object valore, int r) {
                return (Integer) valore == 0 ? "" : Numero((Integer) valore);
            }
        });
        CalendarioImport.Nastro nastro = new CalendarioImport.Nastro();
        ColonnaDi(elenco, MESI).setCellRenderer((t, valore, scelta, fuoco, r, k) -> {
            nastro.Di(righe.get(t.convertRowIndexToModel(r)), Anno(), contorno.oggi(), scelta ? Tabelle.SfondoSelezione(r) : SfondoRiga(r), scelta ? t.getSelectionForeground() : null);
            return nastro;
        });
        ColonnaDi(elenco, STATO).setCellRenderer(new ColonnaPastiglie() {
            @Override
            StatoAnno Stato(JTable t, int r) {
                return Principale_SituazioneImport.Stato(righe.get(r), Anno(), contorno);
            }

            @Override
            String Suggerimento(JTable t, int r) {
                return Principale_SituazioneImport.Stato(righe.get(r), Anno(), contorno).inPiu();
            }
        });
        Nascondi(elenco, CHIAVE);
        ColonneElenco();
        SegueLarghezza(elenco, scorriElenco, ALTEZZA_INTESTAZIONE);
        Tabelle.TooltipHeaderColonne(elenco, "L'exchange, o il gruppo wallet e la rete di un indirizzo", "Da dove sono arrivati i movimenti", "I mesi dell'anno: più pieno con più movimenti",
                "I movimenti dell'anno", "La data del primo movimento", "La data dell'ultimo movimento", "Fin dove si legge, visto dall'anno scelto", null);
        elenco.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || riempimento) return;
            Wallet w = Scelto();
            if (w == null || w.chiave.equals(scelto)) return;
            scelto = w.chiave;
            MostraScelto();
        });
        elenco.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseReleased(MouseEvent e) {
                azioni.Menu(elenco, e, -1);
            }
        });

        documenti.setName("SituazioneImport_Documenti");
        documenti.setRowSorter(ordineDocumenti);
        documenti.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        documenti.putClientProperty("ColonneSenzaSomma", Set.of(D_NOME, D_TIPO, D_IMPORTATO, D_DAL, D_AL, D_MOVIMENTI, D_ID));
        Tabelle.Tabelle_InizializzaHeader(documenti);
        Tabelle.ColoraTabellaSemplice(documenti);
        PreparaElenco(documenti, ALTEZZA_INTESTAZIONE);
        for (int i : new int[] {D_NOME, D_TIPO, D_IMPORTATO, D_DAL, D_AL}) ColonnaDi(documenti, i).setCellRenderer(new Cella(Colonne.TESTO));
        ColonnaDi(documenti, D_MOVIMENTI).setCellRenderer(new Cella(Colonne.QUANTITA) {
            @Override
            String Testo(JTable t, Object valore, int r) {
                return Numero((Integer) valore);
            }
        });
        Nascondi(documenti, D_ID);
        ColonneDocumenti();
        SegueLarghezza(documenti, scorriDocumenti, ALTEZZA_INTESTAZIONE);
        Tabelle.TooltipHeaderColonne(documenti, "Il file, o lo scarico. Con un doppio clic si apre", "Un file CSV, uno scarico da API o dalla blockchain", "Quando è stato importato",
                "Il primo movimento di questo wallet nel documento", "L'ultimo movimento di questo wallet nel documento", "I movimenti di questo wallet nati dal documento", null);
        documenti.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int r = documenti.getSelectedRow();
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e) && r >= 0) {
                    Principale_DocumentiFonte.ApriDocumento((Integer) modelloDocumenti.getValueAt(documenti.convertRowIndexToModel(r), D_ID), Finestra());
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                azioni.Menu(documenti, e, -1);
            }
        });
    }

    /** Su una finestra stretta spariscono prima le colonne che si leggono anche a destra. */
    private void ColonneElenco() {
        int w = getWidth();
        boolean minima = w > 0 && w < 980, stretta = w > 0 && w < 1040;
        Colonna(elenco, NOME, "Exchange o wallet", minima ? 104 : stretta ? 112 : 126, 190, null);
        Colonna(elenco, VIA, "Arriva da", 104, 110, null);
        Colonna(elenco, MESI, (minima ? "" : "Il ") + Anno() + " mese per mese", minima ? 112 : stretta ? 124 : 150, 250, null);
        Colonna(elenco, NEL, "Nel " + Anno(), 68, 75, null);
        Colonna(elenco, PRIMO, "Primo", 86, 95, null);
        Colonna(elenco, ULTIMO, "Ultimo", 86, 95, null);
        Colonna(elenco, STATO, "Stato", minima ? 140 : stretta ? 150 : 160, 170, null);
        if (w > 0 && w < 1200) Nascondi(elenco, PRIMO);
        if (w > 0 && w < 1000) Nascondi(elenco, VIA);
        if (minima) Nascondi(elenco, ULTIMO, NEL);
        AdattaScorrimento(elenco, scorriElenco, ALTEZZA_INTESTAZIONE);
    }

    private void ColonneDocumenti() {
        int w = getWidth();
        Colonna(documenti, D_NOME, "Documento", 110, 280, null);
        Colonna(documenti, D_TIPO, "Tipo", 80, 95, null);
        Colonna(documenti, D_IMPORTATO, "Importato il", 88, 105, null);
        Colonna(documenti, D_DAL, "Dal", 86, 95, null);
        Colonna(documenti, D_AL, "Al", 86, 95, null);
        Colonna(documenti, D_MOVIMENTI, "Movimenti", 78, 90, null);
        if (w > 0 && w < 1000) Nascondi(documenti, D_TIPO);
        if (w > 0 && w < 900) Nascondi(documenti, D_IMPORTATO, D_MOVIMENTI);
        AdattaScorrimento(documenti, scorriDocumenti, ALTEZZA_INTESTAZIONE);
    }

    // ------------------------------------------------------------------------------------------------ riempimento

    /** Mostra i wallet appena calcolati, tenendo l'anno e il wallet scelti se ci sono ancora. */
    void Mostra(List<Wallet> nuovi) {
        tutti = nuovi;
        Rileggi();
    }

    /** Rilegge gli scarichi, i wallet segnati e le chiavi API: cambiano anche senza movimenti nuovi. */
    void Rileggi() {
        contorno = new Contorno(ScarichiWallet.Leggi(), ScarichiWallet.NonAspettati(), LocalDate.now());
        Set<String> chiavi = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        if (conApi && DatabaseH2.connectionPersonale != null) chiavi.addAll(DatabaseH2.Pers_ExchangeApi_LeggiTabella().keySet());
        conChiave = chiavi;
        Aggiorna();
    }

    private int PrimoAnno() {
        return tutti == null ? contorno.oggi().getYear() : tutti.stream().mapToInt(w -> w.primo.getYear()).min().orElse(contorno.oggi().getYear());
    }

    /** L'anno scelto, o l'ultimo chiuso se l'archivio ci arriva. */
    private int Anno() {
        int oggi = contorno.oggi().getYear(), primo = Math.min(PrimoAnno(), oggi);
        return annoScelto > 0 ? Math.min(oggi, Math.max(primo, annoScelto)) : Math.max(primo, oggi - 1);
    }

    private void ScegliAnno(int anno) {
        annoScelto = anno;
        Aggiorna();
    }

    private static void Etichetta(JToggleButton b, String testo, long n) {
        b.setText(testo + " (" + n + ")");
        b.setPreferredSize(null);
        b.setPreferredSize(new Dimension(b.getPreferredSize().width, 30));
    }

    private void Aggiorna() {
        int anno = Anno();
        List<Wallet> suoi = tutti == null ? List.of() : Dell(anno, tutti);
        Etichetta(stati[TUTTI], "Tutti", suoi.size());
        String[] nomi = {"Si fermano", "Aggiornati", "Chiusi"};
        for (Gruppo g : Gruppo.values()) Etichetta(stati[g.ordinal() + 1], nomi[g.ordinal()], Quanti(suoi, anno, contorno, g));
        boolean pieno = tutti != null && !tutti.isEmpty();
        carte.setVisible(pieno);
        barra.setVisible(pieno);
        if (pieno) {
            List<String> anni = new ArrayList<>();
            for (int a = contorno.oggi().getYear(); a >= PrimoAnno(); a--) anni.add(String.valueOf(a));
            carte.Riempi(anni, this::Carta, a -> ScegliAnno(Integer.parseInt(a)));
            carte.Accendi(String.valueOf(anno));
        }
        righe = InOrdine(suoi.stream().filter(w -> stato == TUTTI || GruppoDi(w, anno, contorno).ordinal() == stato - 1).toList(), anno, contorno);
        if (righe.isEmpty()) {
            Vuoto();
            carteCentro.show(centro, VUOTO);
        } else {
            carteCentro.show(centro, DATI);
        }
        ColonneElenco();
        Riempi();
        Icone.AdattaIconeAlTema(this);
        revalidate();
        repaint();
    }

    private CartaAnno Carta(String a) {
        int anno = Integer.parseInt(a);
        long movimenti = tutti.stream().mapToLong(w -> w.Nel(anno)).sum(), usati = tutti.stream().filter(w -> w.Nel(anno) > 0).count();
        StatoAnno s = StatoCarta(tutti, anno, contorno);
        return new CartaAnno(a, s.testo(), s.colore(), Numero(movimenti), null, MascheraUI.EtichettaPiccola("movimenti su " + usati + " wallet"));
    }

    private void Vuoto() {
        if (tutti == null) {
            titoloVuoto.setText("Lettura dei movimenti");
            testoVuoto.setText("L'elenco si vede appena il programma ha finito di leggere i movimenti.");
        } else if (tutti.isEmpty()) {
            titoloVuoto.setText("Nessun movimento");
            testoVuoto.setText("L'archivio è vuoto.\nI movimenti si importano con i pulsanti in alto.");
        } else {
            titoloVuoto.setText(stato == FERMI ? "Nessun wallet si ferma" : stato == CHIUSI ? "Nessun wallet è chiuso" : "Nessun wallet aggiornato");
            testoVuoto.setText("Con Tutti si vedono gli altri.");
        }
    }

    private void Riempi() {
        riempimento = true;
        try {
            int anno = Anno();
            GUI_CoperturaRapporti.Riempi(ordine, modello, () -> {
                for (Wallet w : righe) {
                    modello.addRow(new Object[] {w.nome, w.ArrivaDa(), w.Nel(anno), w.Nel(anno), w.primo.toString(), w.ultimo.toString(),
                        Principale_SituazioneImport.Stato(w, anno, contorno).testo(), w.chiave});
                }
            });
            if (popup == null && Finestra() != null) popup = new Tabelle_PopupSelezioneMultipla(Finestra());
            GUI_CoperturaRapporti.Filtra(elenco, cerca, popup);
            Riseleziona();
        } finally {
            riempimento = false;
        }
        AltezzaElenco();
        AdattaScorrimento(elenco, scorriElenco, ALTEZZA_INTESTAZIONE);
        MostraScelto();
    }

    private void Filtra() {
        riempimento = true;
        try {
            GUI_CoperturaRapporti.Filtra(elenco, cerca, popup);
            Riseleziona();
        } finally {
            riempimento = false;
        }
        MostraScelto();
    }

    /** Il wallet di prima se si vede ancora, altrimenti il primo dell'elenco. */
    private void Riseleziona() {
        elenco.clearSelection();
        for (int i = 0; i < elenco.getRowCount(); i++) {
            if (modello.getValueAt(elenco.convertRowIndexToModel(i), CHIAVE).equals(scelto)) elenco.setRowSelectionInterval(i, i);
        }
        if (elenco.getSelectedRow() < 0 && elenco.getRowCount() > 0) elenco.setRowSelectionInterval(0, 0);
        if (elenco.getSelectedRow() >= 0) elenco.scrollRectToVisible(elenco.getCellRect(elenco.getSelectedRow(), 0, true));
        if (Scelto() != null) scelto = Scelto().chiave;
    }

    /** L'elenco è alto quanto le sue righe, ma lascia sempre posto al calendario: lo spazio non dipende dal wallet scelto, o l'elenco salterebbe a ogni clic. */
    private void AltezzaElenco() {
        int alta = elenco.getRowHeight(), anni = Math.min(ANNI_A_VISTA, contorno.oggi().getYear() - PrimoAnno() + 1);
        int spazio = centro.getHeight() - 12 - 38 - CalendarioImport.Alto(anni);
        int ciStanno = centro.getHeight() <= 0 ? 8 : Math.max(4, (spazio - ALTEZZA_INTESTAZIONE - 3) / alta);
        int alte = ALTEZZA_INTESTAZIONE + Math.max(1, Math.min(ciStanno, modello.getRowCount())) * alta + 3;
        if (scorriElenco.isPreferredSizeSet() && scorriElenco.getPreferredSize().height == alte) return;
        scorriElenco.setPreferredSize(new Dimension(100, alte));
        scorriElenco.setMinimumSize(new Dimension(100, ALTEZZA_INTESTAZIONE + 2 * alta));
        SwingUtilities.invokeLater(this::revalidate);
    }

    private Wallet Scelto() {
        int r = elenco.getSelectedRow();
        return r < 0 ? null : righe.get(elenco.convertRowIndexToModel(r));
    }

    // ------------------------------------------------------------------------------------------------ wallet scelto

    /** Il nome lungo di un wallet si accorcia, invece di tagliare i pulsanti che ha accanto. */
    private void LarghezzaTitolo() {
        titoloSotto.setPreferredSize(null);
        Dimension d = titoloSotto.getPreferredSize();
        int spazio = sotto.getWidth() - selettoreViste.getPreferredSize().width - 14;
        if (sotto.getWidth() > 0 && d.width > spazio) titoloSotto.setPreferredSize(new Dimension(Math.max(60, spazio), d.height));
        titoloSotto.revalidate();
    }

    private void Vista() {
        boolean docs = viste[1].isSelected();
        carteSotto.show(sotto, docs ? DOCUMENTI : CALENDARIO);
        legenda.setVisible(!docs);
        documentale.setVisible(docs);
    }

    private void MostraScelto() {
        Wallet w = Scelto();
        titoloSotto.setText(w == null ? " " : w.nome);
        titoloSotto.setToolTipText(w == null ? null : SchedaUI.Suggerimento(w.nome));
        calendario.Mostra(w, Anno(), contorno.oggi());
        int nDocumenti = w == null ? 0 : w.documenti.size();
        Etichetta(viste[1], "Documenti", nDocumenti);
        viste[1].setEnabled(nDocumenti > 0);
        viste[1].setToolTipText(nDocumenti > 0 ? "I file e gli scarichi da cui sono arrivati i movimenti" : "I documenti di origine di questo wallet non sono registrati");
        if (nDocumenti == 0) viste[0].setSelected(true);
        LarghezzaTitolo();
        GUI_CoperturaRapporti.Riempi(ordineDocumenti, modelloDocumenti, () -> {
            if (w != null) for (Documento d : w.documenti.values()) modelloDocumenti.addRow(new Object[] {d.nome, d.via.nome, d.Importato().toString(), d.dal, d.al, d.movimenti, d.id});
        });
        AdattaScorrimento(documenti, scorriDocumenti, ALTEZZA_INTESTAZIONE);
        Vista();
        Metti(dentroScelto, 8, w == null ? List.of(new JLabel("Con i filtri scelti non resta nessun wallet.")) : CheCosE(w));
        schedaFatti.setVisible(w != null);
        schedaVie.setVisible(w != null && w.vie.size() > 1);
        if (w != null) {
            List<JComponent> l = new ArrayList<>();
            for (Fatto x : Fatti(w, Anno(), contorno)) l.add(MascheraUI.Colonna(1, Grassetto(x.titolo()), GUI_Dashboard.TestoACapo(x.testo())));
            schedaFatti.setVisible(!l.isEmpty());
            Metti(dentroFatti, 9, l);
            Metti(dentroVie, 8, Vie(w));
        }
        revalidate();
        repaint();
        if (colonnaDestra != null) SwingUtilities.invokeLater(() -> colonnaDestra.getVerticalScrollBar().setValue(0));
    }

    private static JLabel Grassetto(String testo) {
        JLabel l = Testuale(Grande(" ", 0f));
        l.setText(testo);
        l.setToolTipText(SchedaUI.Suggerimento(testo));
        return l;
    }

    private List<JComponent> CheCosE(Wallet w) {
        int anno = Anno();
        StatoAnno s = Principale_SituazioneImport.Stato(w, anno, contorno);
        Gruppo g = GruppoDi(w, anno, contorno);
        List<JComponent> l = new ArrayList<>(List.of(Pillola(s), Titolo(w.nome), GUI_Dashboard.TestoACapo(w.Catena() ? Indirizzo(w) : w.Principale() == Via.A_MANO ? "Scritto a mano" : "Exchange")));
        if (g == Gruppo.FERMO) l.add(Avviso(SezioniUI.Colore.ARANCIO, "Nessun movimento dopo il " + Data(w.ultimo), "Quel giorno c'erano ancora " + Resti(w) + "."));
        JPanel dati = new JPanel(new GridLayout(0, 2, 14, 6));
        dati.setOpaque(false);
        Dato(dati, "Primo movimento", Data(w.primo));
        Dato(dati, "Ultimo movimento", Data(w.ultimo));
        Dato(dati, "Movimenti nel " + anno, Numero(w.Nel(anno)));
        Dato(dati, "In tutto", Numero(w.movimenti));
        l.add(dati);
        Azione a = ComeSiAggiorna(w, conChiave);
        Primario(aggiorna, a.testo, a.icona, a.aiuto);
        l.add(aggiorna);
        Secondario(vedi, "Vedi i movimenti", "Tabella", "Apre Transazioni con tutti i movimenti di questo wallet. Azzera tutti riporta com'era");
        l.add(vedi);
        nonAspetto.setSelected(contorno.NonAspettato(w));
        if (g == Gruppo.FERMO || contorno.NonAspettato(w)) l.add(nonAspetto);
        return l;
    }

    private static void Dato(JPanel dove, String nome, String valore) {
        JLabel v = Testuale(new JLabel(" "));
        v.setText(valore);
        dove.add(MascheraUI.Campo(nome, v));
    }

    /** Quanti movimenti per ogni strada d'ingresso: nome, numero e una barra. */
    private static List<JComponent> Vie(Wallet w) {
        List<JComponent> l = new ArrayList<>();
        int massimo = Collections.max(w.vie.values());
        w.vie.entrySet().stream().sorted(Map.Entry.<Via, Integer>comparingByValue().reversed()).forEach(e -> {
            JPanel su = Bordo(8, 0), riga = Bordo(0, 2);
            su.add(new JLabel(e.getKey().nome), BorderLayout.CENTER);
            su.add(Grande(Numero(e.getValue()), 0f), BorderLayout.EAST);
            riga.add(su, BorderLayout.NORTH);
            JComponent barra = new JComponent() {
                private static final long serialVersionUID = 1L;

                @Override
                protected void paintComponent(Graphics g0) {
                    Graphics2D g = (Graphics2D) g0.create();
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g.setColor(Misto(SezioniUI.Colore.BLU.Da(), MascheraUI.ColoreScheda(), 0.75));
                    g.fillRoundRect(0, 0, Math.max(4, (int) ((long) getWidth() * e.getValue() / massimo)), 6, 4, 4);
                    g.dispose();
                }
            };
            barra.setPreferredSize(new Dimension(10, 7));
            riga.add(barra, BorderLayout.CENTER);
            l.add(riga);
        });
        return l;
    }

    private void Aggiornalo() {
        Wallet w = Scelto();
        if (w == null) return;
        switch (ComeSiAggiorna(w, conChiave)) {
            case API -> azioni.ExchangeApi(w.chiave);
            case CATENA -> azioni.Portafogli(w.chiave);
            case A_MANO -> azioni.NuovoMovimento(w.chiave);
            case CSV -> azioni.CaricaCsv(w.chiave);
        }
    }

    private Window Finestra() {
        return SwingUtilities.getWindowAncestor(this);
    }

    // ------------------------------------------------------------------------------------------------ prova

    /** Per i test e le prove: la tabella dei wallet. */
    JTable Elenco() {
        return elenco;
    }

    /** Per i test e le prove: la tabella dei documenti del wallet scelto. */
    JTable Documenti() {
        return documenti;
    }

    /** Per i test e le prove: gli anni del wallet scelto. */
    CalendarioImport Calendario() {
        return calendario;
    }

    /** Per i test e le prove: le carte degli anni, dalla più recente. */
    List<JToggleButton> Carte() {
        return carte.Carte();
    }

    /** Per i test e le prove: preme un filtro dello stato. */
    void ScegliStato(int quale) {
        stati[quale].doClick(0);
    }

    /** Per i test e le prove: mostra i documenti o il calendario. */
    void MostraDocumenti(boolean si) {
        viste[si ? 1 : 0].doClick(0);
    }

    /** Per i test e le prove: scrive nel campo di ricerca. */
    void Cerca(String testo) {
        cerca.setText(testo);
    }

    /** Per i test e le prove: seleziona un wallet dalla sua chiave. */
    void ScegliWallet(String chiave) {
        for (int i = 0; i < elenco.getRowCount(); i++) {
            if (modello.getValueAt(elenco.convertRowIndexToModel(i), CHIAVE).equals(chiave)) elenco.setRowSelectionInterval(i, i);
        }
    }

    /** Per i test e le prove: i wallet dell'archivio, {@code null} prima della lettura. */
    List<Wallet> Tutti() {
        return tutti;
    }
}
