package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale_CarteVista.*;
import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import com.giacenzecrypto.giacenze_crypto.Principale_Carte.Tipo;
import com.giacenzecrypto.giacenze_crypto.Principale_Carte.Totali;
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
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.IntPredicate;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

/**
 * La pagina <i>Tutte le carte</i>, scritta a mano (disposizione del 26/12/2026, prima versione del 28/11/2026): in alto un riquadro per carta che fa da filtro, sotto cinque viste
 * delle stesse righe, a destra quello che si è scelto e quanto si è speso. Non legge niente da sé: {@code Principale} le passa le righe già preparate da
 * {@link Principale_Carte} con {@link #Imposta}. I testi e i conti sono in {@link Principale_CarteVista}. È <b>informativa</b>: scrive solo le categorie.
 *
 * <p>Regole da non rompere:</p>
 * <ul>
 * <li>Movimento, gruppo ed esercente da classificare si ritrovano con la loro chiave, mai per indice di riga.</li>
 * <li>Le righe di un modello e la lista da cui nascono hanno lo stesso ordine: i disegni delle celle leggono da lì.</li>
 * <li>La ricerca nasconde righe, i totali a destra e nei riquadri no.</li>
 * </ul>
 */
final class GUI_Carte extends JPanel {

    private static final long serialVersionUID = 1L;

    /** Quello che la pagina chiede alla finestra principale. */
    interface Azioni {
        /** Rilegge le righe e le ripassa con {@link GUI_Carte#Imposta}. */
        void Rileggi();

        /** Apre il dettaglio completo di un movimento. */
        void ApriMovimento(String id);

        /** Apre la scelta del prezzo di un movimento. */
        void ScriviPrezzo(String id);

        /** @param fornitore la piattaforma già scelta, con il tipo di file ({@link GUI_CaricaFile#ProponiFornitore}), {@code null} per nessuna */
        void CaricaFile(String fornitore);

        void Portafogli();
    }

    enum Vista {
        MOVIMENTI("Movimenti"), ESERCENTE("Per esercente"), CATEGORIA("Per categoria"), MESE("Per mese"), DA_CLASSIFICARE("Da classificare");

        final String nome;

        Vista(String nome) {
            this.nome = nome;
        }
    }

    private static final String TUTTE = "Tutte";
    private static final int DATA = 0, NOME = 1, CARTA = 2, CATEGORIA = 3, IMPORTO = 4, CHIAVE = 5;
    private static final int G_NOME = 0, G_CATEGORIA = 1, G_CARTA = 2, G_SPESE = 3, G_RIMBORSI = 4, G_SPESO = 5, G_QUOTA = 6, G_RIPETE = 7, G_CHIAVE = 8;
    private static final int M_MESE = 0, M_SPESE = 1, M_IMPORTO = 2, M_RIMBORSI = 3, M_CONTANTI = 4, M_SPESO = 5, M_RICARICHE = 6, M_CHIAVE = 7;
    private static final int D_NOME = 0, D_CARTA = 1, D_QUANTI = 2, D_SPESO = 3, D_ULTIMA = 4, D_CHIAVE = 5;
    private static final int ALTEZZA_INTESTAZIONE = 30, CATEGORIE_A_VISTA = 6, ANNI_A_VISTA = 6;
    private static final String VUOTO = "vuoto", DATI = "dati", GUIDA = "guida", ELENCO = "elenco", CLASSIFICA = "classifica";

    private final transient Azioni azioni;

    private final transient Striscia avviso;
    private final CarteAnni carte = new CarteAnni(this, 134);
    private final JToggleButton[] pulsantiViste = java.util.Arrays.stream(Vista.values()).map(v -> new JToggleButton(v.nome, v == Vista.MOVIMENTI)).toArray(JToggleButton[]::new);
    private final JPanel anni = Bordo(0, 0);
    private final JTextField cerca = new JTextField(11);
    private JPanel barra;
    private final CardLayout carteCentro = new CardLayout(), carteSinistra = new CardLayout(), carteSotto = new CardLayout();
    private final JPanel centro = new JPanel(carteCentro), aSinistra = new JPanel(carteSinistra), sinistra = Bordo(0, 12), sotto = new JPanel(carteSotto);
    private final JLabel titoloVuoto = Grande(" ", 2f), nota = Testuale(MascheraUI.EtichettaPiccola(" ")), notaClassifica = Testuale(MascheraUI.EtichettaPiccola(" "));
    private final JTextArea testoVuoto = GUI_Dashboard.TestoACapo("");
    private final JButton tutto = SezioniUI.Bottone("Mostra tutto", "Annulla", null);

    private final DefaultTableModel modello = Modello(Set.of(IMPORTO), Set.of(), "Data", "Esercente o causale", "Carta", "Categoria", "Importo", "Chiave");
    private final DefaultTableModel modelloGruppi = ModelloGruppi(), modelloDentro = ModelloGruppi();
    private final DefaultTableModel modelloMesi = Modello(Set.of(M_IMPORTO, M_RIMBORSI, M_CONTANTI, M_SPESO, M_RICARICHE), Set.of(M_SPESE), "Mese", "Spese", "Importo", "Rimborsi", "Contanti", "Speso in tutto", "Ricariche", "Chiave");
    private final DefaultTableModel modelloDaDire = Modello(Set.of(D_SPESO), Set.of(D_QUANTI), "Esercente", "Carta", "Movimenti", "Speso", "Ultima volta", "Chiave");
    private final JTable movimenti = new JTable(modello), gruppi = new JTable(modelloGruppi), dentro = new JTable(modelloDentro), mesi = new JTable(modelloMesi), daDire = new JTable(modelloDaDire);
    //Un sorter solo per tutta la vita di ogni tabella: il filtro per colonna di Tabelle si aggancia al primo che trova
    private final transient TableRowSorter<DefaultTableModel> ordine = new TableRowSorter<>(modello), ordineGruppi = new TableRowSorter<>(modelloGruppi), ordineDentro = new TableRowSorter<>(modelloDentro),
            ordineMesi = new TableRowSorter<>(modelloMesi), ordineDaDire = new TableRowSorter<>(modelloDaDire);
    private final JScrollPane scorriMovimenti = new JScrollPane(movimenti), scorriGruppi = new JScrollPane(gruppi), scorriDentro = new JScrollPane(dentro), scorriMesi = new JScrollPane(mesi), scorriDaDire = new JScrollPane(daDire);
    private final JLabel titoloSotto = Testuale(Grande(" ", 1f));
    private final JToggleButton conEsercenti = new JToggleButton("Esercenti", true), conMovimenti = new JToggleButton("Movimenti");
    private final JPanel sopra = new JPanel(new Pila(0)), sceltaSotto = Selettore(new JToggleButton[] {conEsercenti, conMovimenti}, i -> {
        mostraGruppo = true;
        scelto = null;
        Riempi();
    });
    private JPanel testaSotto;
    private final JProgressBar quanto = new JProgressBar(0, 100);
    private Tabelle_PopupSelezioneMultipla popup;

    private final JPanel destra = new JPanel(new Pila(10)), dentroScelto = Bordo(0, 0), dentroManca = Bordo(0, 0), dentroConQuale = Bordo(0, 0), dentroRipetono = Bordo(0, 0), dentroQuanto = Bordo(0, 0), dentroDove = Bordo(0, 0),
            dentroCategorie = Bordo(0, 0);
    private final JPanel schedaManca = MascheraUI.Scheda("Che cosa manca", dentroManca, null), schedaConQuale = MascheraUI.Scheda("Con quale carta", dentroConQuale, null), schedaCategorie = MascheraUI.Scheda("Che spesa è", dentroCategorie, null);
    private final JLabel titoloQuanto = Titoletto(), titoloDove = Titoletto(), titoloRipetono = Titoletto();
    private final JPanel riquadroScelto = Riquadro(dentroScelto, 12), schedaQuanto = ConTitoletto(titoloQuanto, dentroQuanto), schedaDove = ConTitoletto(titoloDove, dentroDove), schedaRipetono = ConTitoletto(titoloRipetono, dentroRipetono);
    private JScrollPane colonnaDestra;

    private transient Archivio archivio = new Archivio(List.of(), Map.of(), Principale_CarteCategorie.Regole.VUOTE, Map.of());
    /** Le righe dei modelli, nello stesso ordine. */
    private transient List<Principale_Carte.Voce> righe = List.of();
    private transient List<Gruppo> righeGruppi = List.of(), righeDentro = List.of();
    private transient List<DaDire> righeDaDire = List.of();
    private transient Map<String, Ripetuta> ripetute = Map.of();
    private transient Fatta ultima;
    private Vista vista = Vista.MOVIMENTI;
    /** {@code null} per tutte. */
    private String carta;
    /** 0 per tutti gli anni, -1 finché non sono arrivate le righe. */
    private int anno = -1;
    private String scelto, gruppoScelto, daDireScelto;
    /** A destra c'è il gruppo e non un suo movimento. */
    private boolean mostraGruppo;
    private boolean riempimento, stretto;

    /** L'ultima categoria data, per poterla togliere. @param prima quella scelta prima, {@code null} se non c'era */
    private record Fatta(String chiave, String nome, String categoria, String prima) {
    }

    GUI_Carte(Azioni azioni) {
        this.azioni = azioni;
        JButton riprova = SezioniUI.Bottone("Rileggi", "Aggiorna", "Rilegge i movimenti");
        riprova.addActionListener(e -> azioni.Rileggi());
        avviso = new Striscia(Colore.ARANCIO, riprova);
        PreparaTabelle();
        setLayout(new BorderLayout(0, 10));
        setBorder(BorderFactory.createEmptyBorder(14, 18, 12, 18));
        JPanel alto = new JPanel(new Pila(10));
        alto.setOpaque(false);
        for (JComponent x : new JComponent[] {Testata(), avviso, carte, Barra()}) alto.add(x);
        add(alto, BorderLayout.NORTH);
        add(Centro(), BorderLayout.CENTER);
        ComponentAdapter misure = new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                if (e.getComponent() == GUI_Carte.this) {
                    boolean ora = getWidth() > 0 && getWidth() < 1330;
                    if (ora != stretto) {
                        //gli anni diventano un menu
                        stretto = ora;
                        SwingUtilities.invokeLater(GUI_Carte.this::Aggiorna);
                    }
                    Larghezze();
                }
                AltezzaElenco();
            }
        };
        addComponentListener(misure);
        sinistra.addComponentListener(misure);
        //Il pannello nasce dopo initComponents: le icone nere vanno adattate al tema qui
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

    private static DefaultTableModel ModelloGruppi() {
        return Modello(Set.of(G_RIMBORSI, G_SPESO), Set.of(G_SPESE, G_QUOTA), "Nome", "Categoria", "Carta", "Spese", "Rimborsi", "Speso", "Sul totale", "Si ripete", "Chiave");
    }

    private static JLabel Titoletto() {
        JLabel l = Testuale(MascheraUI.EtichettaPiccola(" "));
        l.setFont(l.getFont().deriveFont(java.awt.Font.BOLD));
        return l;
    }

    private static JPanel ConTitoletto(JLabel titolo, JPanel corpo) {
        JPanel p = Bordo(0, 8);
        p.add(titolo, BorderLayout.NORTH);
        p.add(corpo, BorderLayout.CENTER);
        return Riquadro(p, 10);
    }

    private JPanel Testata() {
        JPanel titoli = Bordo(0, 2);
        titoli.add(Grande("Tutte le carte", 6f), BorderLayout.NORTH);
        String testo = "Quanto spendi, dove e con quale carta. Non entra nelle plusvalenze né nelle dichiarazioni.";
        JLabel piccola = Testuale(MascheraUI.EtichettaPiccola(testo));
        //su una finestra stretta si accorcia, invece di spingere i pulsanti fuori
        piccola.setMinimumSize(new Dimension(150, piccola.getPreferredSize().height));
        piccola.setToolTipText(testo);
        titoli.add(piccola, BorderLayout.CENTER);
        JButton carica = SezioniUI.Bottone("Carica un file", "Upload", null), guida = SezioniUI.Bottone("Guida", "Libro", null);
        carica.addActionListener(e -> azioni.CaricaFile(null));
        guida.addActionListener(e -> DocumentiAiuto.Apri(DocumentiAiuto.TUTTE_LE_CARTE, vista == Vista.DA_CLASSIFICARE ? "classificare" : null));
        JPanel t = Bordo(12, 0);
        t.add(titoli, BorderLayout.CENTER);
        t.add(Fila(6, Piatto(carica, "Carica un file", "Le righe di una carta, o il file che aggiunge gli esercenti ai movimenti già importati"), Piatto(guida, "Guida", "Apre il manuale di questa pagina")), BorderLayout.EAST);
        return t;
    }

    private JPanel Barra() {
        cerca.putClientProperty("JTextField.placeholderText", "Cerca");
        cerca.putClientProperty("JTextField.showClearButton", true);
        cerca.setToolTipText("Esercente, carta o categoria");
        cerca.setPreferredSize(new Dimension(cerca.getPreferredSize().width, 30));
        cerca.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                Cerca();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                Cerca();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                Cerca();
            }
        });
        barra = new DueEstremi(Selettore(pulsantiViste, i -> Vai(Vista.values()[i], null)), SezioniUI.Fila(FlowLayout.RIGHT, 0, anni, Box.createHorizontalStrut(10), cerca));
        return barra;
    }

    private JPanel Centro() {
        JPanel vuoto = new JPanel(new GridBagLayout());
        vuoto.setOpaque(false);
        testoVuoto.setForeground(MascheraUI.ColoreSecondario());
        tutto.addActionListener(e -> {
            carta = null;
            anno = archivio.UltimoAnno();
            Vai(Vista.MOVIMENTI, null);
        });
        JPanel testi = MascheraUI.Colonna(8, titoloVuoto, testoVuoto, SezioniUI.Fila(FlowLayout.LEFT, 0, tutto));
        testi.setPreferredSize(new Dimension(520, 120));
        vuoto.add(testi);
        //un testo che va a capo, prima di avere una larghezza, chiede un'altezza enorme: senza questo la pagina scorrerebbe
        vuoto.setMinimumSize(new Dimension(200, 120));

        testaSotto = new DueEstremi(SezioniUI.Fila(FlowLayout.LEFT, 0, titoloSotto), sceltaSotto);
        sotto.setOpaque(false);
        sotto.add(scorriMovimenti, DATI);
        sotto.add(scorriDentro, ELENCO);
        JPanel giu = Bordo(0, 6);
        giu.add(testaSotto, BorderLayout.NORTH);
        giu.add(sotto, BorderLayout.CENTER);
        giu.add(nota, BorderLayout.SOUTH);
        giu.setMinimumSize(new Dimension(200, 130));
        sopra.setOpaque(false);
        sopra.add(scorriGruppi);
        sopra.add(scorriMesi);
        sinistra.add(sopra, BorderLayout.NORTH);
        sinistra.add(giu, BorderLayout.CENTER);

        quanto.setPreferredSize(new Dimension(10, 8));
        JPanel barraQuanto = new JPanel(new GridBagLayout());
        barraQuanto.setOpaque(false);
        java.awt.GridBagConstraints g = new java.awt.GridBagConstraints();
        g.weightx = 1;
        g.fill = java.awt.GridBagConstraints.HORIZONTAL;
        barraQuanto.add(quanto, g);
        JPanel sopraDire = Bordo(12, 0), daClassificare = Bordo(0, 8);
        sopraDire.add(barraQuanto, BorderLayout.CENTER);
        sopraDire.add(notaClassifica, BorderLayout.EAST);
        daClassificare.add(sopraDire, BorderLayout.NORTH);
        daClassificare.add(scorriDaDire, BorderLayout.CENTER);
        aSinistra.setOpaque(false);
        aSinistra.add(sinistra, ELENCO);
        aSinistra.add(daClassificare, CLASSIFICA);

        destra.setOpaque(false);
        colonnaDestra = ColonnaDestra(this, destra);
        JPanel pieno = Bordo(14, 0);
        pieno.add(aSinistra, BorderLayout.CENTER);
        pieno.add(colonnaDestra, BorderLayout.EAST);
        centro.setOpaque(false);
        centro.add(vuoto, VUOTO);
        centro.add(pieno, DATI);
        centro.add(SenzaCarte(), GUIDA);
        return centro;
    }

    /** Chi non ha nessuna carta trova da dove arrivano le righe. */
    private JPanel SenzaCarte() {
        JButton carica = SezioniUI.Bottone("Carica un file", "Upload", null), vai = SezioniUI.Bottone("Gestione portafogli", "Wallet", "Apre la finestra da cui si scaricano i movimenti di un wallet");
        Primario(carica, "Carica un file", "Upload", null);
        carica.setPreferredSize(Largo(carica, 190, 38));
        carica.addActionListener(e -> azioni.CaricaFile(null));
        vai.setPreferredSize(new Dimension(vai.getPreferredSize().width, 38));
        vai.addActionListener(e -> azioni.Portafogli());
        String[][] casi = {{"Crypto.com", "Il file della carta, che si esporta dall'app."}, {"ether.fi, MiniPay e OKX", "I movimenti del wallet della carta. Il suo file aggiunge gli esercenti."}, {"Nexo e Binance", "Il file delle transazioni."}};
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
        p.add(Riquadro(MascheraUI.Colonna(12, Grande("Nessuna spesa con una carta", 6f), new JLabel("Le spese compaiono qui quando carichi i dati di una carta."), tre,
                SezioniUI.Fila(FlowLayout.LEFT, 0, carica, Box.createHorizontalStrut(10), vai)), 22), BorderLayout.NORTH);
        p.setMinimumSize(new Dimension(200, 110));
        return p;
    }

    // ------------------------------------------------------------------------------------------------ tabelle

    /** Un importo: con {@code segno} le entrate hanno il più e sono in verde, le uscite restano nel colore del testo. Con mille spese il rosso non direbbe niente. */
    private static class Importo extends Cella {
        private final boolean segno;

        Importo(boolean segno) {
            super(Colonne.EURO);
            this.segno = segno;
        }

        @Override
        String Testo(JTable t, Object valore, int r) {
            return !(valore instanceof BigDecimal b) ? "" : b.signum() == 0 ? "-" : segno ? ConSegno(b) : SezioniUI.ConSimbolo(b);
        }

        @Override
        public Component getTableCellRendererComponent(JTable t, Object valore, boolean scelta, boolean fuoco, int riga, int colonna) {
            Component c = super.getTableCellRendererComponent(t, valore, scelta, fuoco, riga, colonna);
            if (!scelta && segno && valore instanceof BigDecimal b && b.signum() > 0) c.setForeground(Principale_GiacenzeaData_Maschera.Verde());
            return c;
        }
    }

    private static final class Numero extends Cella {
        private final String dopo;

        Numero(String dopo) {
            super(Colonne.QUANTITA);
            this.dopo = dopo;
        }

        @Override
        String Testo(JTable t, Object valore, int r) {
            return !(valore instanceof Integer n) ? "" : !dopo.isEmpty() ? InPercento(n) : n == 0 ? "-" : FormatoNumeri.Formatta(valore.toString(), FormatoNumeri.Tipo.QUANTITA);
        }
    }

    /** Un testo in arancio dove manca qualcosa, in grigio dove non si sa. */
    private static Cella InRisalto(IntPredicate manca, IntPredicate ignoto) {
        return new Cella(Colonne.TESTO) {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object valore, boolean scelta, boolean fuoco, int riga, int colonna) {
                Component c = super.getTableCellRendererComponent(t, valore, scelta, fuoco, riga, colonna);
                int r = t.convertRowIndexToModel(riga);
                if (!scelta && manca.test(r)) c.setForeground(Principale_GiacenzeaData_Maschera.Arancio());
                else if (!scelta && ignoto.test(r)) c.setForeground(MascheraUI.ColoreSecondario());
                return c;
            }
        };
    }

    private static Cella Giorni(boolean conOra) {
        return new Cella(Colonne.TESTO) {
            @Override
            String Testo(JTable t, Object valore, int r) {
                String s = String.valueOf(valore);
                return FunzioniDate.DataItaliana(s.substring(0, Math.min(conOra ? 16 : 10, s.length())));
            }

            @Override
            String Suggerimento(JTable t, Object valore, int r, String testo) {
                return FunzioniDate.DataItaliana(String.valueOf(valore));
            }
        };
    }

    private void Prepara(JTable t, String nome, TableRowSorter<DefaultTableModel> sorter, JScrollPane scorri, int chiave, int[] ricerca, String... aiuti) {
        t.setName(nome);
        t.setRowSorter(sorter);
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        Set<Integer> tutte = new LinkedHashSet<>();
        for (int i = 0; i < t.getModel().getColumnCount(); i++) tutte.add(i);
        //i totali stanno nei riquadri e a destra
        t.putClientProperty("ColonneSenzaSomma", tutte);
        t.putClientProperty(Tabelle.PROP_COLONNE_RICERCA, ricerca);
        Tabelle.Tabelle_InizializzaHeader(t);
        Tabelle.ColoraTabellaSemplice(t);
        PreparaElenco(t, ALTEZZA_INTESTAZIONE);
        for (int i : tutte) ColonnaDi(t, i).setCellRenderer(new Cella(Colonne.TESTO));
        SegueLarghezza(t, scorri, ALTEZZA_INTESTAZIONE);
        Tabelle.TooltipHeaderColonne(t, aiuti);
        Nascondi(t, chiave);
    }

    private void PreparaTabelle() {
        Prepara(movimenti, "Carte_Movimenti", ordine, scorriMovimenti, CHIAVE, new int[] {DATA, NOME, CARTA, CATEGORIA}, "Quella della carta Crypto.com è l'ora di Greenwich, come nel suo file", "Dove hai speso, o che cosa è successo sulla carta. Con un doppio clic si vedono tutti i dati", null,
                "Si cambia dalla scheda a destra, o con il tasto destro", "Con il segno visto dalla carta: le uscite sono negative", null);
        ColonnaDi(movimenti, DATA).setCellRenderer(Giorni(true));
        ColonnaDi(movimenti, NOME).setCellRenderer(InRisalto(r -> false, r -> righe.get(r).tipo() == Tipo.SPESA && Principale_CarteCategorie.Esercente(righe.get(r)).isEmpty()));
        ColonnaDi(movimenti, CATEGORIA).setCellRenderer(InRisalto(r -> archivio.Categoria(righe.get(r)).equals(Principale_CarteCategorie.DA_CLASSIFICARE), r -> !Principale_CarteCategorie.Categorizzabile(righe.get(r))));
        ColonnaDi(movimenti, IMPORTO).setCellRenderer(new Importo(true) {
            @Override
            String Testo(JTable t, Object valore, int r) {
                return righe.get(r).senzaPrezzo() ? "senza prezzo" : super.Testo(t, valore, r);
            }

            @Override
            public Component getTableCellRendererComponent(JTable t, Object valore, boolean scelta, boolean fuoco, int riga, int colonna) {
                Component c = super.getTableCellRendererComponent(t, valore, scelta, fuoco, riga, colonna);
                if (!scelta && righe.get(t.convertRowIndexToModel(riga)).senzaPrezzo()) c.setForeground(Principale_GiacenzeaData_Maschera.Arancio());
                return c;
            }
        });
        for (JTable t : new JTable[] {gruppi, dentro}) {
            boolean su = t == gruppi;
            Prepara(t, su ? "Carte_Gruppi" : "Carte_EsercentiDellaCategoria", su ? ordineGruppi : ordineDentro, su ? scorriGruppi : scorriDentro, G_CHIAVE, new int[] {G_NOME, G_CATEGORIA, G_CARTA}, null, "La categoria dell'ultima spesa", null, "Quante spese, senza i rimborsi", null,
                    "Spese, contanti e commissioni, meno i rimborsi", su ? "Sul totale speso nel periodo" : "Sulla spesa della categoria", "Una spesa al mese per almeno quattro mesi di fila, sempre dello stesso importo o quasi", null);
            ColonnaDi(t, G_CATEGORIA).setCellRenderer(InRisalto(r -> Principale_CarteCategorie.DA_CLASSIFICARE.equals(t.getModel().getValueAt(r, G_CATEGORIA)), r -> false));
            ColonnaDi(t, G_SPESE).setCellRenderer(new Numero(""));
            ColonnaDi(t, G_RIMBORSI).setCellRenderer(new Importo(false));
            ColonnaDi(t, G_SPESO).setCellRenderer(new Importo(false));
            ColonnaDi(t, G_QUOTA).setCellRenderer(new Numero("%"));
            ColonnaDi(t, G_RIPETE).setCellRenderer(new ColonnaPastiglie() {
                @Override
                StatoAnno Stato(JTable x, int r) {
                    String s = String.valueOf(x.getModel().getValueAt(r, G_RIPETE));
                    return s.isEmpty() ? null : new StatoAnno(s, s.startsWith("Fino") ? Colore.GRIGIO : Colore.BLU, "");
                }
            });
        }
        ColonnaDi(gruppi, G_NOME).setCellRenderer(InRisalto(r -> righeGruppi.get(r).chiave().equals(Principale_CarteCategorie.DA_CLASSIFICARE), r -> righeGruppi.get(r).chiave().equals(SENZA_ESERCENTE)));
        Prepara(mesi, "Carte_Mesi", ordineMesi, scorriMesi, M_CHIAVE, new int[] {M_MESE}, null, "Quante spese", "Quanto è uscito per spese", null, "Prelievi e commissioni", "Spese, contanti e commissioni, meno i rimborsi", "Solo le carte prepagate in euro", null);
        ColonnaDi(mesi, M_MESE).setCellRenderer(new Cella(Colonne.TESTO));
        ColonnaDi(mesi, M_SPESE).setCellRenderer(new Numero(""));
        for (int c : new int[] {M_IMPORTO, M_RIMBORSI, M_CONTANTI, M_SPESO, M_RICARICHE}) ColonnaDi(mesi, c).setCellRenderer(new Importo(false));
        //il nome del mese non è in ordine alfabetico
        ordineMesi.setComparator(M_MESE, java.util.Comparator.comparing((Object o) -> {
            String s = String.valueOf(o);
            for (int i = 1; i <= 12; i++) if (s.toLowerCase(java.util.Locale.ITALY).startsWith(Principale_Periodo.NomeMese(i))) return s.substring(s.length() - 4) + String.format("%02d", i);
            return s;
        }));
        Prepara(daDire, "Carte_DaClassificare", ordineDaDire, scorriDaDire, D_CHIAVE, new int[] {D_NOME, D_CARTA}, "L'esercente, o la spesa se l'esercente non si conosce", null, "Rimborsi compresi", "Al netto dei rimborsi", null, null);
        ColonnaDi(daDire, D_QUANTI).setCellRenderer(new Numero(""));
        ColonnaDi(daDire, D_SPESO).setCellRenderer(new Importo(false));
        ColonnaDi(daDire, D_ULTIMA).setCellRenderer(Giorni(false));
        Larghezze();

        movimenti.getSelectionModel().addListSelectionListener(e -> {
            Principale_Carte.Voce v = VoceScelta();
            if (e.getValueIsAdjusting() || riempimento || v == null || Chiave(v).equals(scelto) && !mostraGruppo) return;
            scelto = Chiave(v);
            mostraGruppo = false;
            MostraScelto();
        });
        for (JTable t : new JTable[] {gruppi, mesi}) {
            t.getSelectionModel().addListSelectionListener(e -> {
                String g = GruppoInTabella();
                if (e.getValueIsAdjusting() || riempimento || g == null || g.equals(gruppoScelto)) return;
                gruppoScelto = g;
                mostraGruppo = true;
                scelto = null;
                RiempiSotto();
                SchedeDelPeriodo();
                MostraScelto();
            });
            //un clic sul gruppo già scelto torna da un suo movimento al gruppo
            t.addMouseListener(new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    if (mostraGruppo || t.rowAtPoint(e.getPoint()) < 0 || t.rowAtPoint(e.getPoint()) != t.getSelectedRow()) return;
                    mostraGruppo = true;
                    movimenti.clearSelection();
                    MostraScelto();
                }
            });
        }
        daDire.getSelectionModel().addListSelectionListener(e -> {
            DaDire d = DaDireScelto();
            if (e.getValueIsAdjusting() || riempimento || d == null || d.chi().chiave().equals(daDireScelto)) return;
            daDireScelto = d.chi().chiave();
            MostraScelto();
        });
        movimenti.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e) && VoceScelta() != null) TuttiIDati(VoceScelta());
            }

            @Override
            public void mousePressed(MouseEvent e) {
                if (e.isPopupTrigger()) MenuSuRiga(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (e.isPopupTrigger()) MenuSuRiga(e);
            }
        });
        dentro.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int r = dentro.getSelectedRow();
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e) && r >= 0) Vai(Vista.ESERCENTE, String.valueOf(modelloDentro.getValueAt(dentro.convertRowIndexToModel(r), G_CHIAVE)));
            }
        });
        dentro.setToolTipText("Con un doppio clic si vedono i movimenti dell'esercente");
        ordine.addRowSorterListener(e -> {
            if (!riempimento) Nota();
        });
    }

    /** Su una finestra stretta spariscono prima le colonne che si leggono anche a destra. */
    private void Larghezze() {
        int w = getWidth();
        boolean stretta = w > 0 && w < 1240, media = w > 0 && w < 1100, minima = w > 0 && w < 900;
        Colonna(movimenti, DATA, "Data", media ? 84 : 118, media ? 90 : 130, Giorni(!media));
        Colonna(movimenti, NOME, "Esercente o causale", 130, 270, null);
        Colonna(movimenti, CARTA, "Carta", 78, 100, null);
        Colonna(movimenti, CATEGORIA, "Categoria", 130, 240, null);
        Colonna(movimenti, IMPORTO, "Importo", 92, 110, null);
        if (minima) Nascondi(movimenti, CATEGORIA);
        AdattaScorrimento(movimenti, scorriMovimenti, ALTEZZA_INTESTAZIONE);
        for (JTable t : new JTable[] {gruppi, dentro}) {
            boolean categorie = t == gruppi && vista == Vista.CATEGORIA;
            Colonna(t, G_NOME, categorie ? "Categoria" : "Esercente", 130, 230, null);
            Colonna(t, G_CATEGORIA, "Categoria", 120, 200, null);
            Colonna(t, G_CARTA, "Carta", 86, 140, null);
            Colonna(t, G_SPESE, "Spese", 54, 62, null);
            Colonna(t, G_RIMBORSI, "Rimborsi", 80, 92, null);
            Colonna(t, G_SPESO, "Speso", 88, 105, null);
            Colonna(t, G_QUOTA, categorie || t == gruppi ? "Sul totale" : "Sulla categoria", t == gruppi ? 72 : 104, t == gruppi ? 80 : 108, null);
            Colonna(t, G_RIPETE, "Si ripete", 108, 112, null);
            if (categorie || t == dentro) Nascondi(t, G_CATEGORIA);
            if (categorie) Nascondi(t, G_RIPETE);
            if (stretta) Nascondi(t, G_CARTA);
            if (media && !categorie) Nascondi(t, G_RIMBORSI, G_RIPETE);
            if (minima) Nascondi(t, G_CATEGORIA, G_SPESE);
        }
        AdattaScorrimento(gruppi, scorriGruppi, ALTEZZA_INTESTAZIONE);
        AdattaScorrimento(dentro, scorriDentro, ALTEZZA_INTESTAZIONE);
        Colonna(mesi, M_MESE, "Mese", 112, 160, null);
        Colonna(mesi, M_SPESE, "Spese", 54, 64, null);
        Colonna(mesi, M_IMPORTO, "Importo", 88, 110, null);
        Colonna(mesi, M_RIMBORSI, "Rimborsi", 80, 100, null);
        Colonna(mesi, M_CONTANTI, "Contanti", 80, 100, null);
        Colonna(mesi, M_SPESO, "Speso in tutto", 98, 118, null);
        Colonna(mesi, M_RICARICHE, "Ricariche", 84, 105, null);
        if (stretta) Nascondi(mesi, M_CONTANTI);
        if (media) Nascondi(mesi, M_IMPORTO);
        if (minima) Nascondi(mesi, M_RICARICHE);
        AdattaScorrimento(mesi, scorriMesi, ALTEZZA_INTESTAZIONE);
        Colonna(daDire, D_NOME, "Esercente", 180, 360, null);
        Colonna(daDire, D_CARTA, "Carta", 80, 130, null);
        Colonna(daDire, D_QUANTI, "Movimenti", 76, 84, null);
        Colonna(daDire, D_SPESO, "Speso", 88, 105, null);
        Colonna(daDire, D_ULTIMA, "Ultima volta", 88, 100, null);
        if (media) Nascondi(daDire, D_ULTIMA);
        if (minima) Nascondi(daDire, D_CARTA);
        AdattaScorrimento(daDire, scorriDaDire, ALTEZZA_INTESTAZIONE);
    }

    // ------------------------------------------------------------------------------------------------ riempimento

    /**
     * Mostra le righe, tenendo carta, anno, vista e scelta se ci sono ancora.
     *
     * @param testoAvviso un avviso in testa alla pagina, {@code null} se non c'è
     */
    void Imposta(Archivio nuovo, String testoAvviso) {
        archivio = nuovo;
        if (carta != null && !Principale_Carte.Carte(archivio.voci).contains(carta)) carta = null;
        if (anno < 0 || anno > 0 && !Principale_Carte.Anni(archivio.voci).contains(anno)) anno = archivio.UltimoAnno();
        avviso.Mostra(testoAvviso == null ? "" : testoAvviso, "");
        Aggiorna();
    }

    /** Cambia vista, e se serve sceglie subito un gruppo. */
    private void Vai(Vista v, String gruppo) {
        vista = v;
        pulsantiViste[v.ordinal()].setSelected(true);
        gruppoScelto = gruppo;
        mostraGruppo = v != Vista.MOVIMENTI;
        if (gruppo != null) {
            riempimento = true;
            try {
                cerca.setText("");
            } finally {
                riempimento = false;
            }
        }
        Aggiorna();
    }

    private List<Principale_Carte.Voce> Qui() {
        return archivio.Di(carta, anno);
    }

    private void Aggiorna() {
        if (anno < 0) return;
        boolean pieno = !archivio.voci.isEmpty();
        carte.setVisible(pieno);
        barra.setVisible(pieno);
        List<Principale_Carte.Voce> qui = Qui();
        if (pieno) {
            Riquadri();
            Anni();
            righeDaDire = DaClassificare(archivio, qui);
            JToggleButton b = pulsantiViste[Vista.DA_CLASSIFICARE.ordinal()];
            b.setText(righeDaDire.isEmpty() ? "Da classificare" : "Da classificare (" + righeDaDire.size() + ")");
            b.setPreferredSize(null);
            b.setPreferredSize(new Dimension(b.getPreferredSize().width, 30));
        }
        boolean niente = qui.isEmpty() || vista == Vista.DA_CLASSIFICARE && righeDaDire.isEmpty() || (vista == Vista.ESERCENTE || vista == Vista.CATEGORIA) && Uscite(qui).isEmpty();
        if (niente && pieno) Vuoto(qui);
        carteCentro.show(centro, !pieno ? GUIDA : niente ? VUOTO : DATI);
        carteSinistra.show(aSinistra, vista == Vista.DA_CLASSIFICARE ? CLASSIFICA : ELENCO);
        if (pieno) Riempi();
        Icone.AdattaIconeAlTema(this);
        revalidate();
        repaint();
    }

    private void Vuoto(List<Principale_Carte.Voce> qui) {
        boolean fatto = vista == Vista.DA_CLASSIFICARE && !qui.isEmpty();
        String dove = (carta == null ? "" : " con " + carta) + (anno == 0 ? "" : " nel " + anno);
        titoloVuoto.setText(fatto ? "Tutto classificato" : "Niente" + dove);
        testoVuoto.setText(fatto ? "Ogni spesa" + dove + " ha una categoria." : "Gli altri anni e le altre carte hanno dei movimenti.");
        tutto.setVisible(!fatto || ultima != null);
        tutto.setText(fatto ? "Vedi i movimenti" : "Mostra tutto");
    }

    /** Un riquadro per carta, con quanto è uscito nel periodo. */
    private void Riquadri() {
        List<String> l = new ArrayList<>(List.of(TUTTE));
        l.addAll(Principale_Carte.Carte(archivio.voci));
        carte.Riempi(l, c -> {
            List<Principale_Carte.Voce> sue = archivio.Di(c.equals(TUTTE) ? null : c, anno);
            Totali t = Principale_Carte.Somma(sue);
            String sotto = sue.isEmpty() ? anno == 0 ? "niente" : "niente nel " + anno : Quante(t.numeroSpese(), "spesa", "spese");
            JLabel piccola = Testuale(MascheraUI.EtichettaPiccola(sotto));
            piccola.setPreferredSize(new Dimension(Math.min(100, piccola.getPreferredSize().width), piccola.getPreferredSize().height));
            CartaAnno k = new CartaAnno(c, sue.isEmpty() ? "-" : SezioniUI.ConSimbolo(t.UscitaNetta()), piccola);
            k.setToolTipText(SchedaUI.Suggerimento(c.equals(TUTTE) ? "Tutte le carte insieme" : "Mostra solo " + c));
            return k;
        }, c -> {
            carta = c.equals(TUTTE) ? null : c;
            gruppoScelto = null;
            mostraGruppo = vista != Vista.MOVIMENTI;
            Aggiorna();
        });
        carte.Accendi(carta == null ? TUTTE : carta);
    }

    /** Gli anni con delle righe: pulsanti finché ci stanno, poi un menu. */
    private void Anni() {
        List<Integer> valori = new ArrayList<>(List.of(0));
        valori.addAll(Principale_Carte.Anni(archivio.voci));
        anni.removeAll();
        if (stretto || valori.size() > ANNI_A_VISTA + 1) {
            JComboBox<String> menu = new JComboBox<>(valori.stream().map(a -> a == 0 ? "Sempre" : String.valueOf(a)).toArray(String[]::new));
            menu.setSelectedIndex(Math.max(0, valori.indexOf(anno)));
            menu.setPreferredSize(new Dimension(98, 30));
            menu.setToolTipText("L'anno da guardare");
            menu.addActionListener(e -> Anno(valori.get(menu.getSelectedIndex())));
            anni.add(menu, BorderLayout.CENTER);
            return;
        }
        JToggleButton[] b = valori.stream().map(a -> new JToggleButton(a == 0 ? "Sempre" : String.valueOf(a), a == anno)).toArray(JToggleButton[]::new);
        b[0].setToolTipText("Tutti gli anni insieme");
        anni.add(Selettore(b, i -> Anno(valori.get(i))), BorderLayout.CENTER);
    }

    private void Anno(int nuovo) {
        if (nuovo == anno) return;
        anno = nuovo;
        //un mese di un altro anno non c'è più, un esercente o una categoria sì
        if (vista == Vista.MESE) gruppoScelto = null;
        Aggiorna();
    }

    private void Riempi() {
        List<Principale_Carte.Voce> qui = Qui();
        righeGruppi = vista == Vista.ESERCENTE ? PerEsercente(archivio, qui) : vista == Vista.CATEGORIA ? PerCategoria(archivio, qui) : vista == Vista.MESE ? PerMese(archivio, qui) : List.of();
        BigDecimal tutto = Speso(qui);
        ripetute = new LinkedHashMap<>();
        for (Ripetuta x : Ripetute(archivio, carta, anno, LocalDate.now())) ripetute.put(x.chiave(), x);
        scorriGruppi.setVisible(vista == Vista.ESERCENTE || vista == Vista.CATEGORIA);
        scorriMesi.setVisible(vista == Vista.MESE);
        sopra.setVisible(vista != Vista.MOVIMENTI);
        testaSotto.setVisible(vista != Vista.MOVIMENTI);
        sceltaSotto.setVisible(vista == Vista.CATEGORIA);
        riempimento = true;
        try {
            GUI_CoperturaRapporti.Riempi(ordineGruppi, modelloGruppi, () -> {
                if (vista != Vista.MESE) for (Gruppo g : righeGruppi) modelloGruppi.addRow(RigaGruppo(g, tutto));
            });
            GUI_CoperturaRapporti.Riempi(ordineMesi, modelloMesi, () -> {
                if (vista != Vista.MESE) return;
                for (Gruppo g : righeGruppi) {
                    Totali t = g.Totali();
                    modelloMesi.addRow(new Object[] {g.nome(), t.numeroSpese(), t.spese(), t.rimborsi(), t.contanti().add(t.commissioni()), t.UscitaNetta(), t.ricariche(), g.chiave()});
                }
            });
            GUI_CoperturaRapporti.Riempi(ordineDaDire, modelloDaDire, () -> {
                if (vista == Vista.DA_CLASSIFICARE) for (DaDire d : righeDaDire) modelloDaDire.addRow(new Object[] {d.Nome(), d.gruppo().CarteInBreve(), d.chi().movimenti(), d.chi().uscita(), d.esempio().data(), d.chi().chiave()});
            });
            Popup();
            GUI_CoperturaRapporti.Filtra(gruppi, cerca, popup);
            GUI_CoperturaRapporti.Filtra(mesi, null, popup);
            GUI_CoperturaRapporti.Filtra(daDire, cerca, popup);
            ScegliGruppo();
            Riseleziona(daDire, D_CHIAVE, daDireScelto, true);
            daDireScelto = DaDireScelto() == null ? null : DaDireScelto().chi().chiave();
        } finally {
            riempimento = false;
        }
        if (vista == Vista.DA_CLASSIFICARE) {
            int fatto = Classificato(archivio, qui);
            quanto.setValue(fatto);
            notaClassifica.setText("Classificato il " + fatto + "% di quanto hai speso" + (anno == 0 ? "" : " nel " + anno));
        }
        RiempiSotto();
        Larghezze();
        AltezzaElenco();
        //dopo la scelta del gruppo: con un mese scelto «Dove vanno» è di quel mese
        SchedeDelPeriodo();
        MostraScelto();
    }

    private Object[] RigaGruppo(Gruppo g, BigDecimal tutto) {
        Totali t = g.Totali();
        return new Object[] {g.nome(), g.Esercente() ? g.categoria() : "", g.CarteInBreve(), t.numeroSpese(), t.rimborsi(), t.UscitaNetta(), Quota(t.UscitaNetta(), tutto), ripetute.containsKey(g.chiave()) ? ripetute.get(g.chiave()).InBreve() : "", g.chiave()};
    }

    private void ScegliGruppo() {
        JTable t = TabellaGruppi();
        if (t == null) return;
        boolean cera = Riseleziona(t, t == mesi ? M_CHIAVE : G_CHIAVE, gruppoScelto, true);
        if (!cera) mostraGruppo = true;
        gruppoScelto = GruppoInTabella();
    }

    /** I movimenti del gruppo scelto (o tutti), e per una categoria i suoi esercenti. */
    private void RiempiSotto() {
        Gruppo g = GruppoScelto();
        boolean esercenti = vista == Vista.CATEGORIA && conEsercenti.isSelected();
        righeDentro = esercenti && g != null ? PerEsercente(archivio, g.righe()) : List.of();
        righe = vista == Vista.MOVIMENTI ? Qui() : g == null || esercenti ? List.of() : g.righe();
        riempimento = true;
        try {
            GUI_CoperturaRapporti.Riempi(ordineDentro, modelloDentro, () -> {
                for (Gruppo x : righeDentro) modelloDentro.addRow(RigaGruppo(x, g.Speso()));
            });
            GUI_CoperturaRapporti.Riempi(ordine, modello, () -> {
                for (Principale_Carte.Voce v : righe) modello.addRow(new Object[] {v.data(), Nome(v), v.carta(), archivio.Categoria(v), v.importo(), Chiave(v)});
            });
            Popup();
            GUI_CoperturaRapporti.Filtra(dentro, null, popup);
            GUI_CoperturaRapporti.Filtra(movimenti, vista == Vista.MOVIMENTI ? cerca : null, popup);
            RisceltaMovimento();
        } finally {
            riempimento = false;
        }
        carteSotto.show(sotto, esercenti ? ELENCO : DATI);
        titoloSotto.setText(g == null ? " " : g.nome());
        AdattaScorrimento(movimenti, scorriMovimenti, ALTEZZA_INTESTAZIONE);
        AdattaScorrimento(dentro, scorriDentro, ALTEZZA_INTESTAZIONE);
        Nota();
    }

    /** Il movimento di prima se si vede ancora. Altrimenti il primo, tranne sotto un gruppo: lì a destra c'è il gruppo. */
    private void RisceltaMovimento() {
        movimenti.clearSelection();
        Riseleziona(movimenti, CHIAVE, scelto, vista == Vista.MOVIMENTI);
        scelto = VoceScelta() == null ? null : Chiave(VoceScelta());
        if (scelto == null && vista != Vista.MOVIMENTI) mostraGruppo = true;
    }

    /** @return {@code true} se la riga di prima c'è ancora */
    private static boolean Riseleziona(JTable t, int colonna, String chiave, boolean primaSeManca) {
        if (t.getRowCount() == 0) return false;
        int riga = -1;
        for (int i = 0; i < t.getRowCount() && riga < 0; i++) if (t.getModel().getValueAt(t.convertRowIndexToModel(i), colonna).equals(chiave)) riga = i;
        boolean trovata = riga >= 0;
        if (!trovata && primaSeManca) riga = 0;
        if (riga >= 0) {
            t.setRowSelectionInterval(riga, riga);
            t.scrollRectToVisible(t.getCellRect(Math.min(t.getRowCount() - 1, riga + 3), 0, true));
            t.scrollRectToVisible(t.getCellRect(riga, 0, true));
        } else {
            t.scrollRectToVisible(t.getCellRect(0, 0, true));
        }
        return trovata;
    }

    private void Popup() {
        //Il popup dei filtri vuole una finestra: si crea quando la pagina è già in una
        if (popup == null && Finestra() != null) popup = new Tabelle_PopupSelezioneMultipla(Finestra());
    }

    private void Cerca() {
        if (riempimento || archivio.voci.isEmpty()) return;
        if (vista == Vista.MOVIMENTI) {
            riempimento = true;
            try {
                GUI_CoperturaRapporti.Filtra(movimenti, cerca, popup);
                RisceltaMovimento();
            } finally {
                riempimento = false;
            }
            Nota();
            MostraScelto();
        } else {
            Riempi();
        }
    }

    /** Quante righe si vedono e quanto fanno: con una ricerca dice quanto si è speso lì. */
    private void Nota() {
        if (vista == Vista.CATEGORIA && conEsercenti.isSelected()) {
            nota.setText(Quante(dentro.getRowCount(), "esercente", "esercenti") + ", dal più costoso");
            return;
        }
        int n = movimenti.getRowCount();
        List<Principale_Carte.Voce> a = new ArrayList<>();
        for (int i = 0; i < n; i++) a.add(righe.get(movimenti.convertRowIndexToModel(i)));
        long senza = a.stream().filter(Principale_Carte.Voce::senzaPrezzo).count();
        boolean tutti = vista == Vista.MOVIMENTI && n == righe.size();
        //le ricariche sono fra le righe ma non sono una spesa: sommarle insieme darebbe un numero che non vuol dire niente
        nota.setText(Quante(n, "movimento", "movimenti") + (tutti ? ", dal più recente" : Uscite(a).isEmpty() ? "" : ", speso " + SezioniUI.ConSimbolo(Speso(a))) + (senza == 0 ? "" : ". Senza prezzo, e fuori dai totali: " + senza));
    }

    /** I gruppi prendono poco più di metà dello spazio: sotto devono restare i movimenti di quello scelto. */
    private void AltezzaElenco() {
        JTable t = TabellaGruppi();
        if (t == null) return;
        JScrollPane s = t == mesi ? scorriMesi : scorriGruppi;
        int alta = t.getRowHeight(), spazio = sinistra.getHeight() <= 0 ? 400 : sinistra.getHeight();
        int ciStanno = Math.max(3, (spazio * 55 / 100 - ALTEZZA_INTESTAZIONE) / alta);
        int alte = ALTEZZA_INTESTAZIONE + Math.max(1, Math.min(ciStanno, t.getModel().getRowCount())) * alta + 3;
        if (s.isPreferredSizeSet() && s.getPreferredSize().height == alte) return;
        s.setPreferredSize(new Dimension(100, alte));
        s.setMinimumSize(new Dimension(100, ALTEZZA_INTESTAZIONE + 2 * alta));
        SwingUtilities.invokeLater(this::revalidate);
    }

    private JTable TabellaGruppi() {
        return vista == Vista.MOVIMENTI || vista == Vista.DA_CLASSIFICARE ? null : vista == Vista.MESE ? mesi : gruppi;
    }

    private String GruppoInTabella() {
        JTable t = TabellaGruppi();
        return t == null || t.getSelectedRow() < 0 ? null : String.valueOf(t.getModel().getValueAt(t.convertRowIndexToModel(t.getSelectedRow()), t == mesi ? M_CHIAVE : G_CHIAVE));
    }

    private Gruppo GruppoScelto() {
        return righeGruppi.stream().filter(g -> g.chiave().equals(gruppoScelto)).findFirst().orElse(null);
    }

    private static <T> T Scelta(JTable t, List<T> l) {
        int r = t.getSelectedRow();
        return r < 0 || t.convertRowIndexToModel(r) >= l.size() ? null : l.get(t.convertRowIndexToModel(r));
    }

    private Principale_Carte.Voce VoceScelta() {
        return Scelta(movimenti, righe);
    }

    private DaDire DaDireScelto() {
        return vista != Vista.DA_CLASSIFICARE ? null : Scelta(daDire, righeDaDire);
    }

    // ------------------------------------------------------------------------------------------------ a destra

    private static JComponent Dato(String nome, String valore, String spiega, Color colore) {
        JPanel x = Bordo(0, 1);
        x.add(MascheraUI.EtichettaPiccola(nome), BorderLayout.NORTH);
        JLabel v = Testuale(new JLabel(" "));
        v.setText(valore);
        v.setToolTipText(SchedaUI.Suggerimento(spiega == null ? valore : valore + "\n" + spiega));
        v.setMinimumSize(new Dimension(40, v.getPreferredSize().height));
        if (colore != null) v.setForeground(colore);
        x.add(v, BorderLayout.CENTER);
        return x;
    }

    private static JPanel Griglia(List<JComponent> cc) {
        JPanel g = new JPanel(new GridLayout(0, 2, 14, 8));
        g.setOpaque(false);
        for (JComponent x : cc) g.add(x);
        return g;
    }

    private static JLabel Riga(String testo) {
        JLabel l = Testuale(MascheraUI.EtichettaPiccola(" "));
        l.setText(testo);
        l.setToolTipText(SchedaUI.Suggerimento(testo));
        return l;
    }

    private static JTextArea InGrigio(String testo) {
        JTextArea t = GUI_Dashboard.TestoACapo(testo);
        t.setForeground(MascheraUI.ColoreSecondario());
        return t;
    }

    private static JButton Pulsante(String testo, String icona, boolean primario, String aiuto, Runnable azione) {
        JButton b = SezioniUI.Bottone(testo, icona, aiuto);
        if (primario) Primario(b, testo, icona, aiuto);
        else Secondario(b, testo, icona, aiuto);
        b.addActionListener(e -> azione.run());
        return b;
    }

    /** Due colonne, nome e importo, con l'ultima riga in evidenza sotto una linea. */
    private static JPanel InColonna(Map<String, String> voci, boolean totale) {
        JPanel x = new JPanel(new Pila(4));
        x.setOpaque(false);
        int i = 0;
        for (Map.Entry<String, String> e : voci.entrySet()) {
            boolean fine = totale && ++i == voci.size();
            JLabel n = Testuale(fine ? Grande(" ", 0f) : new JLabel(" ")), v = fine ? Grande(e.getValue(), 0f) : new JLabel(e.getValue());
            n.setText(e.getKey());
            JPanel r = Bordo(8, 0);
            r.add(n, BorderLayout.CENTER);
            r.add(v, BorderLayout.EAST);
            if (fine && voci.size() > 1) r.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, MascheraUI.ColoreBordo()), BorderFactory.createEmptyBorder(6, 0, 0, 0)));
            x.add(r);
        }
        return x;
    }

    /** Il grafico e il conto del periodo, e dove sono andati i soldi. Non seguono la ricerca. */
    private void SchedeDelPeriodo() {
        List<Principale_Carte.Voce> qui = Qui();
        LocalDate oggi = LocalDate.now();
        String periodo = anno == 0 ? "da sempre" : String.valueOf(anno), mese = vista == Vista.MESE ? gruppoScelto : null;
        titoloQuanto.setText(("Quanto hai speso" + (carta == null ? "" : " con " + carta) + ", " + periodo).toUpperCase());
        Totali t = Principale_Carte.Somma(qui);
        TreeMap<String, BigDecimal> prima = anno == 0 || archivio.Di(carta, anno - 1).isEmpty() ? new TreeMap<>() : Andamento(archivio, carta, anno - 1);
        List<JComponent> l = new ArrayList<>(List.of(new BarreSpese(Andamento(archivio, carta, anno), prima, mese, k -> {
            if (k.length() == 4) {
                anno = Integer.parseInt(k);
                Aggiorna();
            } else {
                Vai(Vista.MESE, k);
            }
        })));
        if (!prima.isEmpty()) l.add(Riga("Ogni mese: a sinistra il " + (anno - 1) + ", a destra il " + anno));
        Map<String, String> conto = new LinkedHashMap<>();
        conto.put("Spese", SezioniUI.ConSimbolo(t.spese()));
        if (t.contanti().add(t.commissioni()).signum() != 0) conto.put(CONTANTI, SezioniUI.ConSimbolo(t.contanti().add(t.commissioni())));
        if (t.rimborsi().signum() != 0) conto.put("Rimborsi", SezioniUI.ConSimbolo(t.rimborsi().negate()));
        conto.put("Speso in tutto", SezioniUI.ConSimbolo(t.UscitaNetta()));
        l.add(InColonna(conto, true));
        String confronto = Confronto(archivio, carta, anno, oggi);
        if (!confronto.isEmpty()) l.add(InGrigio(confronto));
        Metti(dentroQuanto, 9, l);

        List<Principale_Carte.Voce> dove = mese == null || GruppoScelto() == null ? qui : GruppoScelto().righe();
        titoloDove.setText(("Dove vanno" + (mese == null || GruppoScelto() == null ? "" : ", " + GruppoScelto().nome())).toUpperCase());
        List<Gruppo> c = PerCategoria(archivio, dove).stream().filter(g -> g.Speso().signum() > 0).toList();
        BigDecimal tutto = Speso(dove);
        l = new ArrayList<>();
        for (Gruppo g : c.subList(0, Math.min(CATEGORIE_A_VISTA, c.size()))) l.add(Barra(g, tutto, c.get(0).Speso()));
        if (c.size() > CATEGORIE_A_VISTA) l.add(Riga(c.size() == CATEGORIE_A_VISTA + 1 ? "E un'altra categoria" : "E altre " + (c.size() - CATEGORIE_A_VISTA) + " categorie"));
        Metti(dentroDove, 8, l);

        Mancante m = CheCosaManca(archivio, carta, anno);
        l = new ArrayList<>();
        for (Fatto f : m.fatti()) {
            JTextArea titolo = GUI_Dashboard.TestoACapo(f.titolo());
            titolo.setFont(Grande("", 0f).getFont());
            l.add(MascheraUI.Colonna(1, titolo, GUI_Dashboard.TestoACapo(f.testo())));
        }
        if (m.senzaPrezzo() != null) l.add(Pulsante("Vedi la spesa senza prezzo", "Prezzo", false, null, () -> Mostra(m.senzaPrezzo())));
        if (m.daCaricare()) l.add(Pulsante("Carica un file", "Upload", false, m.fornitore() == null ? null : "Apre la finestra con il file di " + m.fornitore() + " già scelto", () -> azioni.CaricaFile(FileDaProporre(m.fornitore()))));
        Metti(dentroManca, 9, l);

        Map<String, String> voci = new LinkedHashMap<>(), finite = new LinkedHashMap<>();
        BigDecimal somma = BigDecimal.ZERO;
        for (Ripetuta x : ripetute.values()) {
            if (x.finita() != null) {
                finite.put(x.nome() + ", " + SezioniUI.ConSimbolo(x.importo()), "fino a " + NomeMese(x.finita().toString()).toLowerCase());
                continue;
            }
            voci.put(x.nome(), SezioniUI.ConSimbolo(x.importo()));
            somma = somma.add(x.importo());
        }
        boolean passato = anno != 0 && anno < oggi.getYear();
        titoloRipetono.setText((voci.isEmpty() ? "Si ripetevano ogni mese" : passato ? "Si ripetevano ogni mese a fine " + anno : "Si ripetono ogni mese").toUpperCase());
        l = new ArrayList<>();
        if (!voci.isEmpty()) {
            voci.put("Al mese", SezioniUI.ConSimbolo(somma));
            l.add(InColonna(voci, true));
            if (!finite.isEmpty()) l.add(MascheraUI.EtichettaPiccola("Finite"));
        }
        if (!finite.isEmpty()) l.add(InColonna(finite, false));
        l.add(InGrigio("Una spesa al mese per almeno quattro mesi di fila, sempre dello stesso importo o quasi."));
        Metti(dentroRipetono, 8, l);
    }

    /** Una categoria con la sua parte. Un clic la apre nella vista per categoria. */
    private JComponent Barra(Gruppo g, BigDecimal tutto, BigDecimal massimo) {
        boolean manca = g.chiave().equals(Principale_CarteCategorie.DA_CLASSIFICARE);
        JLabel n = Testuale(new JLabel(" "));
        n.setText(g.nome());
        if (manca) n.setForeground(Principale_GiacenzeaData_Maschera.Arancio());
        JPanel testi = Bordo(8, 0), x = Bordo(0, 3);
        Integer q = Quota(g.Speso(), tutto);
        testi.add(n, BorderLayout.CENTER);
        testi.add(SezioniUI.Fila(FlowLayout.RIGHT, 0, MascheraUI.EtichettaPiccola(InPercento(q)), Box.createHorizontalStrut(10), new JLabel(SezioniUI.ConSimbolo(g.Speso()))), BorderLayout.EAST);
        Color colore = manca ? Misto(MascheraUI.ColoreScheda(), Principale_GiacenzeaData_Maschera.Arancio(), 0.35) : Interruttore.Blu();
        double parte = massimo.signum() <= 0 ? 0 : g.Speso().doubleValue() / massimo.doubleValue();
        JComponent barretta = new JComponent() {
            private static final long serialVersionUID = 1L;

            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D gr = (Graphics2D) g0.create();
                gr.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                gr.setColor(Misto(MascheraUI.ColoreScheda(), MascheraUI.ColoreBordo(), 0.55));
                gr.fillRoundRect(0, 0, getWidth(), 8, 6, 6);
                gr.setColor(colore);
                gr.fillRoundRect(0, 0, (int) Math.max(4, Math.round(getWidth() * parte)), 8, 6, 6);
                gr.dispose();
            }
        };
        barretta.setPreferredSize(new Dimension(10, 8));
        x.add(testi, BorderLayout.NORTH);
        x.add(barretta, BorderLayout.CENTER);
        x.setToolTipText("Apre questa categoria");
        x.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        x.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (manca) Vai(Vista.DA_CLASSIFICARE, null);
                else Vai(Vista.CATEGORIA, g.chiave());
            }
        });
        return x;
    }

    private void MostraScelto() {
        Gruppo g = GruppoScelto();
        Principale_Carte.Voce v = VoceScelta();
        DaDire d = DaDireScelto();
        List<JComponent> scheda = vista == Vista.DA_CLASSIFICARE ? DaDire(d) : mostraGruppo && g != null ? DelGruppo(g) : v != null ? DellaVoce(v) : List.of(MascheraUI.EtichettaPiccola("Niente con questa ricerca."));
        Metti(dentroScelto, 8, scheda);
        boolean manca = dentroManca.getComponentCount() > 0 && !CheCosaManca(archivio, carta, anno).fatti().isEmpty();
        List<JComponent> l = new ArrayList<>(List.of(riquadroScelto));
        if (vista == Vista.DA_CLASSIFICARE) {
            if (d != null) {
                Categorie(d);
                l.add(schedaCategorie);
            }
        } else {
            //la carta scelta dice subito che cosa le manca, con tutte insieme viene dopo i numeri
            if (carta != null && manca && vista == Vista.MOVIMENTI) l.add(schedaManca);
            if (vista == Vista.ESERCENTE && g != null && g.Carte().size() > 1) {
                Map<String, String> voci = new LinkedHashMap<>();
                for (String c : g.Carte()) {
                    Totali t = Principale_Carte.Somma(Principale_Carte.Filtra(g.righe(), c, 0));
                    voci.put(c + ", " + Quante(t.numeroSpese(), "spesa", "spese"), SezioniUI.ConSimbolo(t.UscitaNetta()));
                }
                voci.put("In tutto", SezioniUI.ConSimbolo(g.Speso()));
                Metti(dentroConQuale, 8, List.of(InColonna(voci, true)));
                l.add(schedaConQuale);
            }
            if (vista == Vista.ESERCENTE && !ripetute.isEmpty()) l.add(schedaRipetono);
            l.add(schedaQuanto);
            if (vista != Vista.ESERCENTE) l.add(schedaDove);
            if (carta == null && manca && vista == Vista.MOVIMENTI) l.add(schedaManca);
        }
        destra.removeAll();
        for (JComponent x : l) destra.add(x);
        Icone.AdattaIconeAlTema(destra);
        colonnaDestra.revalidate();
        colonnaDestra.repaint();
        SwingUtilities.invokeLater(() -> colonnaDestra.getVerticalScrollBar().setValue(0));
    }

    private Gruppo EsercenteDi(Principale_Carte.Voce v) {
        if (Principale_CarteCategorie.Esercente(v).isEmpty()) return null;
        String k = Principale_CarteCategorie.Chiave(v);
        return PerEsercente(archivio, Qui()).stream().filter(g -> g.chiave().equals(k)).findFirst().orElse(null);
    }

    private List<JComponent> DellaVoce(Principale_Carte.Voce v) {
        String[] m = v.idMovimento() == null ? null : Principale.MappaCryptoWallet.get(v.idMovimento());
        Gruppo g = Principale_CarteCategorie.Categorizzabile(v) ? EsercenteDi(v) : null;
        String categoria = archivio.Categoria(v);
        JLabel importo = Grande(v.senzaPrezzo() ? "Senza prezzo" : ConSegno(v.importo()), 8f), nome = Testuale(new JLabel(" "));
        if (v.importo().signum() > 0) importo.setForeground(Principale_GiacenzeaData_Maschera.Verde());
        nome.setText(Nome(v));
        nome.setToolTipText(SchedaUI.Suggerimento(v.descrizione()));
        List<JComponent> l = new ArrayList<>(List.of(Pillola(new StatoAnno(v.tipo().Etichetta(), v.senzaPrezzo() ? Colore.ARANCIO : v.importo().signum() > 0 ? Colore.VERDE : Colore.GRIGIO, "")), importo, nome,
                Riga("Il " + FunzioniDate.DataItaliana(v.data().substring(0, Math.min(10, v.data().length()))) + (v.data().length() >= 16 ? " alle " + v.data().substring(11, 16) : "") + (v.carta().startsWith("Altra") ? ", " + v.carta().substring(0, 1).toLowerCase() + v.carta().substring(1) : ", carta " + v.carta()))));
        List<JComponent> dati = new ArrayList<>();
        if (Principale_CarteCategorie.Categorizzabile(v)) dati.add(Dato("Categoria", categoria, Principale_CarteCategorie.SceltaDallUtente(v, archivio.scelte) ? "Scelta da te" : null, categoria.equals(Principale_CarteCategorie.DA_CLASSIFICARE) ? Principale_GiacenzeaData_Maschera.Arancio() : null));
        if (g != null) dati.add(Dato(anno == 0 ? "Qui, in tutto" : "Qui nel " + anno, SezioniUI.ConSimbolo(g.Speso()), null, null));
        for (String[] x : DatiInCripto(v, Principale.MappaCryptoWallet::get)) dati.add(Dato(x[0], x[1], x[2], null));
        if (!dati.isEmpty()) l.add(Griglia(dati));
        if (v.senzaPrezzo() && m != null) {
            l.add(InGrigio("Non è nei totali finché il suo valore non c'è.\nScrivere il prezzo cambia il movimento, e può cambiare anche le plusvalenze."));
            l.add(Pulsante("Scrivi il prezzo che manca", "Prezzo", true, "Apre la scelta del prezzo del movimento", () -> azioni.ScriviPrezzo(v.idMovimento())));
        }
        if (!v.parti().isEmpty()) {
            List<JComponent> parti = new ArrayList<>(List.of(Riga("Uscita dal wallet in " + v.parti().size() + " volte")));
            for (Principale_Carte.Voce x : v.parti()) parti.add(Pulsante(Parte(x, Principale.MappaCryptoWallet.get(x.idMovimento())), "Dettagli", false, "Apre il dettaglio completo di questo movimento", () -> azioni.ApriMovimento(x.idMovimento())));
            l.add(MascheraUI.Colonna(5, parti.toArray(JComponent[]::new)));
        }
        if (Principale_CarteCategorie.Categorizzabile(v)) l.add(CambiaCategoria(v, !v.senzaPrezzo()));
        List<JComponent> sotto = new ArrayList<>();
        boolean tutti = g != null && g.righe().size() > 1;
        //ogni parte ha già il suo pulsante
        if (m != null && v.parti().isEmpty()) sotto.add(Pulsante(stretto || tutti ? "Movimento" : "Apri il movimento", "Dettagli", false, "Apre il dettaglio completo del movimento", () -> azioni.ApriMovimento(v.idMovimento())));
        else if (m == null && !v.dettaglio().isBlank()) sotto.add(Pulsante("Tutti i dati", "Dettagli", false, "Tutto quello che il file dice di questa riga", () -> TuttiIDati(v)));
        if (tutti) sotto.add(Pulsante("Tutti i " + g.righe().size(), "Occhio", false, "Apre questo esercente con i suoi " + g.righe().size() + " movimenti", () -> Vai(Vista.ESERCENTE, g.chiave())));
        if (!sotto.isEmpty()) {
            JPanel due = new JPanel(new GridLayout(1, 0, 8, 0));
            due.setOpaque(false);
            for (JComponent x : sotto) due.add(x);
            l.add(due);
        }
        return l;
    }

    private JButton CambiaCategoria(Principale_Carte.Voce v, boolean primario) {
        JButton b = Pulsante("Cambia categoria", "Modifica", primario, Principale_CarteCategorie.Esercente(v).isEmpty() ? "Vale solo per questa spesa: l'esercente non si conosce" : "Vale per tutti i movimenti di questo esercente", () -> { });
        b.addActionListener(e -> MenuCategorie(v, archivio.scelte, archivio.regole, this, this::CambiaCategoria).show(b, 0, b.getHeight()));
        return b;
    }

    private List<JComponent> DelGruppo(Gruppo g) {
        Totali t = g.Totali();
        List<Principale_Carte.Voce> qui = Qui();
        List<JComponent> l = new ArrayList<>(), dati = new ArrayList<>();
        JLabel titolo = Titolo(g.nome());
        titolo.setToolTipText(SchedaUI.Suggerimento(g.nome()));
        if (vista == Vista.ESERCENTE) {
            Ripetuta x = ripetute.get(g.chiave());
            l.add(Pillola(new StatoAnno(x == null ? "Esercente" : x.finita() == null ? "Ogni mese" : "Ogni mese, f" + x.InBreve().substring(1), x != null && x.finita() == null ? Colore.BLU : Colore.GRIGIO, "")));
            l.add(titolo);
            l.add(Riga(g.righe().size() == 1 ? "Il " + Giorno(g.righe().get(0)) : "Dal " + Giorno(g.righe().get(g.righe().size() - 1)) + " al " + Giorno(g.righe().get(0))));
            dati.add(Dato(anno == 0 ? "Speso in tutto" : "Speso nel " + anno, SezioniUI.ConSimbolo(t.UscitaNetta()), null, null));
            if (g.Media() != null) dati.add(Dato("In media", SezioniUI.ConSimbolo(g.Media()), "Per ogni spesa, senza contare i rimborsi", null));
            if (g.Esercente()) dati.add(Dato("Categoria", g.categoria(), null, g.categoria().equals(Principale_CarteCategorie.DA_CLASSIFICARE) ? Principale_GiacenzeaData_Maschera.Arancio() : null));
            dati.add(Dato("Carte", String.join(", ", g.Carte()), null, null));
            l.add(Griglia(dati));
            if (g.Esercente()) l.add(CambiaCategoria(g.righe().stream().filter(Principale_CarteCategorie::Categorizzabile).findFirst().orElseThrow(), true));
            else if (g.chiave().equals(SENZA_ESERCENTE)) l.add(InGrigio("Sono le spese di cui i movimenti non dicono dove sono state fatte."));
            return l;
        }
        boolean mese = vista == Vista.MESE;
        l.add(Pillola(new StatoAnno(mese ? "Mese" : "Categoria", Colore.GRIGIO, "")));
        l.add(titolo);
        l.add(Grande(SezioniUI.ConSimbolo(t.UscitaNetta()), 6f));
        if (mese) {
            dati.add(Dato("Spese", String.valueOf(t.numeroSpese()), null, null));
            g.Spese().stream().map(v -> v.importo().abs()).max(java.util.Comparator.naturalOrder()).ifPresent(b -> dati.add(Dato("La più alta", SezioniUI.ConSimbolo(b), null, null)));
            List<Gruppo> c = PerCategoria(archivio, g.righe());
            if (!c.isEmpty()) dati.add(Dato("Di più per", c.get(0).nome(), null, null));
            String prima = (Integer.parseInt(g.chiave().substring(0, 4)) - 1) + g.chiave().substring(4);
            BigDecimal b = Speso(archivio.Di(carta, 0).stream().filter(v -> v.Mese().equals(prima)).toList());
            if (b.signum() != 0) dati.add(Dato(NomeMese(prima), SezioniUI.ConSimbolo(b), null, null));
            l.add(Griglia(dati));
            return l;
        }
        Integer q = Quota(t.UscitaNetta(), Speso(qui));
        if (q != null) dati.add(Dato("Sul totale", InPercento(q), null, null));
        dati.add(Dato("Esercenti", String.valueOf(PerEsercente(archivio, g.righe()).stream().filter(Gruppo::Esercente).count()), null, null));
        if (anno != 0) {
            BigDecimal b = Speso(archivio.Di(carta, anno - 1).stream().filter(v -> archivio.Categoria(v).equalsIgnoreCase(g.chiave())).toList());
            if (b.signum() != 0) dati.add(Dato("Nel " + (anno - 1), SezioniUI.ConSimbolo(b), "In tutto l'anno", null));
        }
        l.add(Griglia(dati));
        if (g.chiave().equals(Principale_CarteCategorie.DA_CLASSIFICARE)) l.add(Pulsante("Classifica", "Classifica", true, "Apre gli esercenti da classificare, dal più costoso", () -> Vai(Vista.DA_CLASSIFICARE, null)));
        return l;
    }

    private static String Giorno(Principale_Carte.Voce v) {
        return FunzioniDate.DataItaliana(v.data().substring(0, Math.min(10, v.data().length())));
    }

    private List<JComponent> DaDire(DaDire d) {
        List<JComponent> l = new ArrayList<>();
        if (d != null) {
            JLabel titolo = Titolo(d.Nome());
            titolo.setToolTipText(SchedaUI.Suggerimento(d.Nome()));
            l.addAll(List.of(Pillola(new StatoAnno("Da classificare", Colore.ARANCIO, "")), titolo, Riga(Quante(d.chi().movimenti(), "movimento", "movimenti") + " per " + SezioniUI.ConSimbolo(d.chi().uscita()) + ", " + String.join(", ", d.gruppo().Carte()))));
        } else {
            l.add(MascheraUI.EtichettaPiccola("Niente con questa ricerca."));
        }
        if (ultima != null) {
            JButton annulla = SezioniUI.Leggero("Annulla", "Annulla", "Toglie l'ultima categoria data", this::AnnullaUltima);
            JLabel fatto = Riga(ultima.nome() + ": " + ultima.categoria());
            JPanel r = Bordo(8, 0);
            r.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, MascheraUI.ColoreBordo()), BorderFactory.createEmptyBorder(6, 0, 0, 0)));
            r.add(fatto, BorderLayout.CENTER);
            r.add(annulla, BorderLayout.EAST);
            l.add(r);
        }
        return l;
    }

    /** Le categorie da scegliere con un clic, o con Tab e Invio. */
    private void Categorie(DaDire d) {
        Runnable fuoco = ImportUI.RicordaFuoco(this, () -> null);
        List<String> nomi = Principale_CarteVista.Categorie(archivio);
        List<JComponent> voci = new ArrayList<>();
        for (int i = 0; i < nomi.size(); i++) {
            String n = nomi.get(i);
            voci.add(ImportUI.Riga(Etichetta(n), false, i == nomi.size() - 1, 6, () -> SwingUtilities.invokeLater(() -> Classifica(n)), n));
        }
        JPanel due = new JPanel(new GridLayout(1, 2, 8, 0));
        due.setOpaque(false);
        due.add(Pulsante("Altra categoria", "Nuovo", false, "Scrivi il nome di una categoria tua", () -> {
            String nome = Dialoghi.showInputDialog(this, "Nome della categoria", "Altra categoria", javax.swing.JOptionPane.PLAIN_MESSAGE);
            if (nome != null && !nome.isBlank()) Classifica(nome.trim());
        }));
        due.add(Pulsante("Salta", "FrecciaGiu", false, "Passa al prossimo senza classificare questo", this::Salta));
        Metti(dentroCategorie, 9, List.of(InGrigio(d.SoloQuesta() ? "L'esercente non si conosce, quindi la categoria vale solo per questa spesa.\nCon un clic si passa alla prossima."
                : "Con un clic vale per tutti i movimenti di questo esercente, anche futuri, e si passa al prossimo."), ImportUI.Elenco(voci), due));
        fuoco.run();
    }

    private static JLabel Etichetta(String testo) {
        JLabel l = Testuale(new JLabel(" "));
        l.setText(testo);
        return l;
    }

    // ------------------------------------------------------------------------------------------------ azioni

    /** Porta a vista un movimento, togliendo la ricerca che lo nasconderebbe. */
    private void Mostra(Principale_Carte.Voce v) {
        riempimento = true;
        try {
            cerca.setText("");
        } finally {
            riempimento = false;
        }
        scelto = Chiave(v);
        Vai(Vista.MOVIMENTI, null);
    }

    private void Salta() {
        int r = daDire.getSelectedRow();
        if (r < 0 || daDire.getRowCount() < 2) return;
        int dopo = (r + 1) % daDire.getRowCount();
        daDire.setRowSelectionInterval(dopo, dopo);
        daDire.scrollRectToVisible(daDire.getCellRect(dopo, 0, true));
    }

    /** Dà la categoria a quello scelto e passa a quello che nell'elenco viene dopo. */
    private void Classifica(String categoria) {
        DaDire d = DaDireScelto();
        if (d == null || categoria.equalsIgnoreCase(Principale_CarteCategorie.DA_CLASSIFICARE)) return;
        int r = daDire.getSelectedRow(), dopo = r + 1 < daDire.getRowCount() ? r + 1 : r - 1;
        daDireScelto = dopo < 0 ? null : String.valueOf(modelloDaDire.getValueAt(daDire.convertRowIndexToModel(dopo), D_CHIAVE));
        ultima = new Fatta(d.chi().chiave(), d.Nome(), categoria, archivio.scelte.get(d.chi().chiave()));
        CambiaCategoria(d.chi().chiave(), categoria);
    }

    private void AnnullaUltima() {
        Fatta f = ultima;
        ultima = null;
        if (f == null) return;
        daDireScelto = f.chiave();
        CambiaCategoria(f.chiave(), f.prima());
    }

    /** Salva subito la scelta e ricompone la pagina: filtri, ordine e vista restano. */
    void CambiaCategoria(String chiave, String categoria) {
        if (chiave == null || chiave.isBlank()) return;
        if (Principale_CarteCategorie.DA_CLASSIFICARE.equalsIgnoreCase(categoria == null ? "" : categoria.trim())) categoria = null;
        Principale_CarteCategorie.SalvaScelta(chiave, categoria);
        archivio = archivio.Con(Principale_CarteCategorie.LeggiScelte());
        Aggiorna();
    }

    private void MenuSuRiga(MouseEvent e) {
        int r = movimenti.rowAtPoint(e.getPoint());
        if (r < 0) return;
        movimenti.setRowSelectionInterval(r, r);
        MenuCategorie(righe.get(movimenti.convertRowIndexToModel(r)), archivio.scelte, archivio.regole, this, this::CambiaCategoria).show(e.getComponent(), e.getX(), e.getY());
    }

    /**
     * Le categorie fra cui scegliere per una riga, lo stesso menu di <i>Carta Crypto.com</i>: quelle del file, una scritta a mano, o il ritorno a quella automatica. La scelta vale per
     * l'esercente (tutti i suoi movimenti, rimborsi compresi) o, se l'esercente non si conosce, per il solo movimento.
     *
     * @param cambia riceve la chiave della scelta e il nome della categoria, {@code null} per tornare a quella automatica
     */
    static javax.swing.JPopupMenu MenuCategorie(Principale_Carte.Voce v, Map<String, String> scelte, Principale_CarteCategorie.Regole regole, java.awt.Component pagina,
            java.util.function.BiConsumer<String, String> cambia) {
        javax.swing.JPopupMenu menu = new javax.swing.JPopupMenu();
        if (!Principale_CarteCategorie.Categorizzabile(v)) {
            javax.swing.JMenuItem no = new javax.swing.JMenuItem("Solo spese e rimborsi hanno una categoria");
            no.setEnabled(false);
            menu.add(no);
            return menu;
        }
        String chiave = Principale_CarteCategorie.Chiave(v);
        String esercente = Principale_CarteCategorie.Esercente(v);
        javax.swing.JMenuItem titolo = new javax.swing.JMenuItem(esercente.isEmpty() ? "Categoria di questo movimento (esercente sconosciuto)"
                : "Categoria per tutti i movimenti di «" + esercente + "»");
        titolo.setEnabled(false);
        menu.add(titolo);
        menu.addSeparator();
        String attuale = Principale_CarteCategorie.Categoria(v, scelte, regole);
        LinkedHashSet<String> nomi = new LinkedHashSet<>(regole.Nomi());
        nomi.addAll(new java.util.TreeSet<>(scelte.values()));
        for (String nome : nomi) {
            javax.swing.JMenuItem voce = new javax.swing.JCheckBoxMenuItem(nome, nome.equals(attuale));
            voce.addActionListener(a -> cambia.accept(chiave, nome));
            menu.add(voce);
        }
        menu.addSeparator();
        javax.swing.JMenuItem altra = new javax.swing.JMenuItem("Altra categoria");
        altra.addActionListener(a -> {
            String nome = Dialoghi.showInputDialog(pagina, "Nome della categoria", "Altra categoria",
                    javax.swing.JOptionPane.PLAIN_MESSAGE);
            if (nome != null && !nome.isBlank()) cambia.accept(chiave, nome.trim());
        });
        menu.add(altra);
        javax.swing.JMenuItem automatica = new javax.swing.JMenuItem("Torna alla categoria automatica");
        automatica.setEnabled(Principale_CarteCategorie.SceltaDallUtente(v, scelte));
        automatica.addActionListener(a -> cambia.accept(chiave, null));
        menu.add(automatica);
        Icone.AdattaIconeAlTema(menu);
        return menu;
    }

    /** {@link GUI_CarteDettaglio} con quello che l'elenco sa della riga, e se è un movimento i suoi dati e il pulsante per aprirlo. */
    private void TuttiIDati(Principale_Carte.Voce v) {
        String[] m = v.idMovimento() == null || v.idMovimento().isBlank() ? null : Principale.MappaCryptoWallet.get(v.idMovimento());
        if (m == null) GUI_CarteDettaglio.Mostra(Finestra(), v, archivio.Categoria(v));
        else GUI_CarteDettaglio.Mostra(Finestra(), v, archivio.Categoria(v), Principale_Carte.DettagliVoce(v, Principale.MappaCryptoWallet::get), v.parti().isEmpty() ? () -> azioni.ApriMovimento(v.idMovimento()) : null);
    }

    private Window Finestra() {
        return SwingUtilities.getWindowAncestor(this);
    }

    // ------------------------------------------------------------------------------------------------ prova

    /** Per i test e le prove: i riquadri in alto, da sinistra. */
    List<JToggleButton> Riquadri_() {
        return carte.Carte();
    }

    /** Per i test e le prove: movimenti, gruppi, esercenti della categoria, mesi, da classificare. */
    List<JTable> Tabelle_() {
        return List.of(movimenti, gruppi, dentro, mesi, daDire);
    }

    JTextField Ricerca() {
        return cerca;
    }

    Archivio LArchivio() {
        return archivio;
    }

    /** Per i test e le prove: carta (vuota per tutte), anno e vista. */
    String Stato() {
        return (carta == null ? "" : carta) + "|" + anno + "|" + vista;
    }
}
