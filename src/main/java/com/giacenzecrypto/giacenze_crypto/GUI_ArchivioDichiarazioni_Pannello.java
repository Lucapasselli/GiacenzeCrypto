package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale_ArchivioVista.*;
import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import com.giacenzecrypto.giacenze_crypto.Dichiarazioni.Dichiarazione;
import com.giacenzecrypto.giacenze_crypto.Dichiarazioni.Famiglia;
import com.giacenzecrypto.giacenze_crypto.Dichiarazioni.StatoFile;
import com.giacenzecrypto.giacenze_crypto.Principale_RT_Vista.StatoAnno;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Window;
import java.io.File;
import java.math.BigDecimal;
import java.time.Year;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JToggleButton;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

/**
 * La scheda <i>Archivio dichiarazioni</i> di Dichiarazioni, scritta a mano (disposizione del 24/12/2026): gli anni in alto, a sinistra le
 * dichiarazioni dell'anno e sotto i valori di quella scelta, a destra i suoi file, la nota, gli allegati e le azioni. Scelte due dello stesso
 * quadro, sotto c'è il confronto. I testi e le righe sono in {@link Principale_ArchivioVista}, le azioni in {@link Principale_Dichiarazioni},
 * l'archivio in {@link Dichiarazioni}.
 *
 * <p>Regole da non rompere:</p>
 * <ul>
 * <li>Il segno di presentata si mette e si toglie <b>solo con il pulsante</b>, mai con un clic sulla tabella.</li>
 * <li>La continuità si calcola <b>solo quando si apre la sua vista</b> ({@link Principale_ArchivioVista#Continuita}).</li>
 * <li>Le dichiarazioni scelte si ritrovano dal nome della cartella dopo ogni rilettura, mai per indice di riga.</li>
 * <li>Importi, date e pastiglie sono solo disegno, i modelli tengono i valori del manifest.</li>
 * </ul>
 */
public class GUI_ArchivioDichiarazioni_Pannello extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final int NOME = 0, STATO = 1, DATA = 2, BREVE = 3, FILE = 4, NOTA = 5, ID = 6;
    private static final int ALTEZZA_INTESTAZIONE = 30;
    private static final int[] STRETTE_DSU = {110, 58, 44, 80, 78, 98, 98, 112, 80, 80, 70}, COMODE_DSU = {190, 64, 50, 150, 90, 110, 110, 125, 88, 88, 110};
    /** Le viste sotto l'elenco. */
    static final int VISTA_RIGHI = 0, VISTA_TOTALI = 1, VISTA_OPZIONI = 2, VISTA_DOCUMENTI = 3, VISTA_CONTINUITA = 4;
    private static final String VUOTO = "vuoto", DATI = "dati", RT = "rt", RW = "rw", DSU = "dsu", TOTALI = "totali", OPZIONI = "opzioni", DOCUMENTI = "documenti",
            CONTINUITA = "continuita", CONFRONTO = "confronto", NIENTE = "niente";

    private final Consumer<String> vaiAllaDichiarazione;

    private final CarteAnni carte = new CarteAnni(this);
    private final CardLayout carteCentro = new CardLayout(), carteDettaglio = new CardLayout();
    private final JPanel centro = new JPanel(carteCentro), dettaglio = new JPanel(carteDettaglio);
    private final JToggleButton[] periodo = {new JToggleButton("Anno", true), new JToggleButton("Tutti gli anni")};
    private final JToggleButton soloPresentate = new JToggleButton("Solo presentate");
    private final JToggleButton[] viste = {new JToggleButton("Righi", true), new JToggleButton("Totali"), new JToggleButton("Opzioni"), new JToggleButton("Documenti"), new JToggleButton("Continuità")};
    private JPanel selettoreViste;
    private JScrollPane colonnaDestra;
    private final JLabel titoloDettaglio = Testuale(Grande(" ", 1f)), notaDettaglio = Testuale(MascheraUI.EtichettaPiccola(" "));

    private final DefaultTableModel modello = Modello("Dichiarazione", "Stato", "Data", "In breve", "File", "Nota e allegati", "Id");
    private final JTable elenco = new JTable(modello);
    //Un sorter solo per tutta la vita della tabella: il filtro per colonna di Tabelle si aggancia al primo che trova
    private final TableRowSorter<DefaultTableModel> ordine = new TableRowSorter<>(modello);
    private final JScrollPane scorriElenco = new JScrollPane(elenco);
    private Tabelle_PopupSelezioneMultipla popup;

    private final JTable righiRT = Tabella("Da dove viene", "Plusvalenza");
    private final JTable righiRW = Tabella("Rigo", "Che cosa", "Periodo", "Valore iniziale", "Valore finale", "Giorni", "Bollo", "Stato estero", "Errori");
    private final JTable righiDSU = Tabella("Rapporto", "Sezione", "Tipo", "Identificativo", "Operatore", "Valore al 31/12", "Giacenza media", "Media informativa", "Dal", "Al", "Da sapere");
    private final JTable totali = Tabella("Voce", "Valore"), opzioni = Tabella("Opzione", "Scelta");
    private final JTable documenti = Tabella("Documento", "Cartella", "Stato", "Percorso");
    private final JTable continuita = Tabella("Rigo", "Finale", "Iniziale", "Differenza", "Esito");
    private final JTable confronto = Tabella("Che cosa cambia", "Prima", "Dopo");
    private final JTextArea testoDocumenti = GUI_Dashboard.TestoACapo("");
    private final JPanel avvisoContinuita = Bordo(0, 0);
    private final JScrollPane scorriContinuita = new JScrollPane(continuita);
    private final JTextArea testoNiente = GUI_Dashboard.TestoACapo("");

    private final JPanel dentroScelta = Bordo(0, 0), dentroFile = Bordo(0, 0), dentroNota = Bordo(0, 0), dentroAzioni = Bordo(0, 0);
    private final JPanel schedaFile = MascheraUI.Scheda("File della dichiarazione", dentroFile, null), schedaNota = MascheraUI.Scheda("Nota e allegati", dentroNota, null),
            schedaAzioni = MascheraUI.Scheda("Altre azioni", dentroAzioni, null);

    private List<Dichiarazione> tutte = new ArrayList<>();
    /** Le dichiarazioni del modello, nello stesso ordine. */
    private List<Dichiarazione> righe = new ArrayList<>();
    private final Map<String, Map<String, StatoFile>> integrita = new HashMap<>();
    private String anno;
    private boolean diTutti;
    private int vista = VISTA_RIGHI;
    private final Set<String> scelte = new LinkedHashSet<>();
    private boolean riempimento;

    /** @param vaiAllaDichiarazione porta a <i>Le mie dichiarazioni</i>, sull'anno dato */
    public GUI_ArchivioDichiarazioni_Pannello(Consumer<String> vaiAllaDichiarazione) {
        this.vaiAllaDichiarazione = vaiAllaDichiarazione;
        PreparaTabelle();
        setLayout(new BorderLayout(0, 10));
        setBorder(BorderFactory.createEmptyBorder(14, 18, 12, 18));
        JPanel alto = Bordo(0, 12);
        alto.add(Testata(), BorderLayout.NORTH);
        alto.add(carte, BorderLayout.CENTER);
        add(alto, BorderLayout.NORTH);
        add(Centro(), BorderLayout.CENTER);
        addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                AltezzaElenco();
            }
        });
        //Nasce al primo componentShown della scheda, dopo la visita alle icone
        Icone.AdattaIconeAlTema(this);
        Ricarica();
    }

    // ------------------------------------------------------------------------------------------------ costruzione

    private static DefaultTableModel Modello(String... colonne) {
        return new DefaultTableModel(colonne, 0) {
            @Override
            public boolean isCellEditable(int riga, int colonna) {
                return false;
            }
        };
    }

    private static JTable Tabella(String... colonne) {
        JTable t = new JTable(Modello(colonne));
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        Tabelle.Tabelle_ApplicaHeaderBoldCentrato(t);
        Tabelle.ColoraTabellaSemplice(t);
        PreparaElenco(t, ALTEZZA_INTESTAZIONE);
        return t;
    }

    private JPanel Testata() {
        JPanel titoli = Bordo(0, 2);
        titoli.add(Grande("Archivio dichiarazioni", 6f), BorderLayout.NORTH);
        titoli.add(MascheraUI.EtichettaPiccola("Quello che hai presentato e quello che stai preparando, con i file, la ricevuta e le note."), BorderLayout.CENTER);
        JButton mie = SezioniUI.Bottone("Le mie dichiarazioni", "Documento", null), aggiorna = SezioniUI.Bottone("Aggiorna", "Aggiorna", null), guida = SezioniUI.Bottone("Guida", "Libro", null);
        mie.addActionListener(e -> {
            if (anno != null) vaiAllaDichiarazione.accept(anno);
        });
        aggiorna.addActionListener(e -> Ricarica());
        guida.addActionListener(e -> DocumentiAiuto.Apri(DocumentiAiuto.OPZIONI_CALCOLO_RW, "archivio-delle-dichiarazioni"));
        JPanel t = Bordo(12, 0);
        t.add(titoli, BorderLayout.CENTER);
        t.add(Fila(6, Piatto(mie, "Le mie dichiarazioni", "Porta alla scheda in cui si prepara la dichiarazione, sull'anno scelto"),
                Piatto(aggiorna, "Aggiorna", "Rilegge l'archivio delle dichiarazioni"), Piatto(guida, "Guida", "Apre il manuale dell'archivio")), BorderLayout.EAST);
        return t;
    }

    private JPanel Centro() {
        JPanel vuoto = new JPanel(new GridBagLayout());
        vuoto.setOpaque(false);
        JTextArea spiega = GUI_Dashboard.TestoACapo("Ogni dichiarazione che prepari in Le mie dichiarazioni resta qui, con i suoi file.");
        spiega.setForeground(MascheraUI.ColoreSecondario());
        JPanel testi = MascheraUI.Colonna(6, Grande("L'archivio è vuoto", 2f), spiega);
        testi.setPreferredSize(new Dimension(520, 90));
        vuoto.add(testi);
        //un testo che va a capo, prima di avere una larghezza, chiede un'altezza enorme: senza questo la pagina scorrerebbe
        vuoto.setMinimumSize(new Dimension(200, 90));

        Principale_GiacenzeaData_Maschera.StilePillola(soloPresentate);
        soloPresentate.setPreferredSize(new Dimension(soloPresentate.getPreferredSize().width, 30));
        soloPresentate.setToolTipText("Nasconde le bozze e quelle in preparazione");
        soloPresentate.addActionListener(e -> ApplicaFiltri());
        JPanel su = Bordo(0, 6);
        su.add(new DueEstremi(Selettore(periodo, i -> {
            diTutti = i == 1;
            Riempi();
        }), Fila(6, soloPresentate)), BorderLayout.NORTH);
        su.add(scorriElenco, BorderLayout.CENTER);

        String[] aiuti = {"I righi del quadro con i loro valori", "I totali e i dati della dichiarazione", "Le opzioni con cui è stata calcolata",
            "Le copie dei documenti da cui nascono i movimenti", "Confronta i valori iniziali con quelli finali presentati l'anno prima"};
        for (int i = 0; i < viste.length; i++) viste[i].setToolTipText(aiuti[i]);
        selettoreViste = Selettore(viste, i -> {
            vista = i;
            MostraDettaglio();
        });
        JPanel titolo = SezioniUI.Fila(FlowLayout.LEFT, 8, titoloDettaglio, notaDettaglio);
        titolo.setBorder(BorderFactory.createEmptyBorder(0, -8, 0, 0));
        JPanel giu = Bordo(0, 6);
        giu.add(new DueEstremi(titolo, selettoreViste), BorderLayout.NORTH);
        giu.add(Dettaglio(), BorderLayout.CENTER);

        JPanel sinistra = Bordo(0, 12);
        sinistra.add(su, BorderLayout.NORTH);
        sinistra.add(giu, BorderLayout.CENTER);
        colonnaDestra = ColonnaDestra(this, Riquadro(dentroScelta, 12), schedaFile, schedaNota, schedaAzioni);
        JPanel pieno = Bordo(14, 0);
        pieno.add(sinistra, BorderLayout.CENTER);
        pieno.add(colonnaDestra, BorderLayout.EAST);
        centro.setOpaque(false);
        centro.add(vuoto, VUOTO);
        centro.add(pieno, DATI);
        return centro;
    }

    private JPanel Dettaglio() {
        JPanel doc = Bordo(0, 8), testaDoc = Bordo(10, 0), sud = new JPanel(new GridBagLayout());
        sud.setOpaque(false);
        sud.add(SezioniUI.Leggero("Apri la cartella", "ApriLink", "Apre la cartella con le copie dei documenti", () -> {
            Dichiarazione d = Scelta();
            if (d != null) Principale_Dichiarazioni.ApriFile(new File(d.Cartella, d.Documenti.isEmpty() ? "" : Dichiarazioni.CARTELLA_DOCUMENTI), Finestra());
        }));
        testaDoc.add(testoDocumenti, BorderLayout.CENTER);
        testaDoc.add(sud, BorderLayout.EAST);
        doc.add(testaDoc, BorderLayout.NORTH);
        doc.add(new JScrollPane(documenti), BorderLayout.CENTER);
        JPanel cont = Bordo(0, 8);
        cont.add(avvisoContinuita, BorderLayout.NORTH);
        cont.add(scorriContinuita, BorderLayout.CENTER);
        testoNiente.setForeground(MascheraUI.ColoreSecondario());
        JPanel niente = Bordo(0, 0);
        niente.add(testoNiente, BorderLayout.NORTH);
        dettaglio.setOpaque(false);
        dettaglio.add(new JScrollPane(righiRT), RT);
        dettaglio.add(ConScorrimento(righiRW), RW);
        dettaglio.add(ConScorrimento(righiDSU), DSU);
        dettaglio.add(new JScrollPane(totali), TOTALI);
        dettaglio.add(new JScrollPane(opzioni), OPZIONI);
        dettaglio.add(doc, DOCUMENTI);
        dettaglio.add(cont, CONTINUITA);
        dettaglio.add(new JScrollPane(confronto), CONFRONTO);
        dettaglio.add(niente, NIENTE);
        dettaglio.setMinimumSize(new Dimension(200, 90));
        return dettaglio;
    }

    /** Una tabella che scorre di lato quando le colonne non ci stanno nemmeno strette. */
    private static JScrollPane ConScorrimento(JTable t) {
        JScrollPane s = new JScrollPane(t);
        SegueLarghezza(t, s, ALTEZZA_INTESTAZIONE);
        return s;
    }

    private void PreparaTabelle() {
        elenco.setRowSorter(ordine);
        elenco.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        elenco.putClientProperty("ColonneSenzaSomma", Set.of(NOME, STATO, DATA, BREVE, FILE, NOTA, ID));
        Tabelle.Tabelle_InizializzaHeader(elenco);
        Tabelle.ColoraTabellaSemplice(elenco);
        PreparaElenco(elenco, ALTEZZA_INTESTAZIONE);
        Colonna(elenco, NOME, "Dichiarazione", 80, 112, new Cella(Colonne.TESTO));
        Colonna(elenco, STATO, "Stato", 114, 126, new ColonnaPastiglie() {
            @Override
            StatoAnno Stato(JTable t, int r) {
                return Principale_ArchivioVista.Stato(righe.get(r));
            }

            @Override
            String Suggerimento(JTable t, int r) {
                return Principale_ArchivioVista.Stato(righe.get(r)).inPiu();
            }
        });
        Colonna(elenco, DATA, "Data", 80, 92, new Cella(Colonne.TESTO));
        Colonna(elenco, BREVE, "In breve", 92, 180, new Cella(Colonne.TESTO));
        Colonna(elenco, FILE, "File", 74, 116, new ColonnaPastiglie() {
            @Override
            StatoAnno Stato(JTable t, int r) {
                return Principale_ArchivioVista.Integrita(Integrita(righe.get(r)));
            }

            @Override
            String Suggerimento(JTable t, int r) {
                return Principale_ArchivioVista.Integrita(Integrita(righe.get(r))).inPiu();
            }
        });
        Colonna(elenco, NOTA, "Nota e allegati", 0, 360, new Cella(Colonne.TESTO));
        Nascondi(elenco, ID);
        SegueLarghezza(elenco, scorriElenco, ALTEZZA_INTESTAZIONE);
        Tabelle.TooltipHeaderColonne(elenco, "Il quadro e l'anno d'imposta, per la DSU l'anno in cui si presenta", "Presentata, in preparazione o bozza",
                "Quando è stata presentata, o l'ultima volta che è cambiata", "Il risultato della dichiarazione", "Se i file sono ancora quelli scritti dal programma",
                "Quanti allegati ha, e la nota", null);
        elenco.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || riempimento) return;
            RicordaScelte();
            MostraScelte();
        });

        Colonna(righiRT, 0, "Da dove viene", 120, 600, new Cella(Colonne.TESTO));
        Colonna(righiRT, 1, "Plusvalenza", 100, 170, new Cella(Colonne.RISULTATO));
        int[] minime = {90, 90, 140, 96, 96, 54, 80, 50, 70}, larghe = {170, 120, 170, 125, 125, 70, 100, 90, 200};
        Colonne[] tipi = {Colonne.TESTO, Colonne.TESTO, Colonne.TESTO, Colonne.EURO, Colonne.EURO, Colonne.QUANTITA, Colonne.EURO, Colonne.TESTO, Colonne.TESTO};
        for (int i = 0; i < tipi.length; i++) Colonna(righiRW, i, righiRW.getModel().getColumnName(i), minime[i], larghe[i], new Cella(tipi[i]));
        for (int i = 0; i < STRETTE_DSU.length; i++) {
            Colonna(righiDSU, i, righiDSU.getModel().getColumnName(i), STRETTE_DSU[i], COMODE_DSU[i], new Cella(i < 5 || i > 7 ? Colonne.TESTO : Colonne.EURO));
        }
        for (JTable t : new JTable[] {totali, opzioni}) {
            Colonna(t, 0, t.getModel().getColumnName(0), 120, 380, new Cella(Colonne.TESTO));
            Colonna(t, 1, t.getModel().getColumnName(1), 120, 460, new Cella(Colonne.TESTO));
        }
        Colonna(documenti, 0, "Documento", 140, 560, new Cella(Colonne.TESTO));
        Colonna(documenti, 1, "Cartella", 80, 150, new Cella(Colonne.TESTO));
        Colonna(documenti, 2, "Stato", 80, 130, new ColonnaPastiglie() {
            @Override
            StatoAnno Stato(JTable t, int r) {
                String s = String.valueOf(t.getModel().getValueAt(r, 2));
                return s.equals(StatoFile.INTEGRO.Descrizione) ? new StatoAnno("Integro", SezioniUI.Colore.VERDE, "")
                        : new StatoAnno(s.equals(StatoFile.MANCANTE.Descrizione) ? "Mancante" : "Cambiato", SezioniUI.Colore.ARANCIO, s);
            }
        });
        Nascondi(documenti, 3);
        documenti.setToolTipText("Doppio clic per aprire il documento");
        documenti.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                int r = documenti.rowAtPoint(e.getPoint());
                Dichiarazione d = Scelta();
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e) && r >= 0 && d != null) {
                    Principale_Dichiarazioni.ApriFile(new File(d.Cartella, documenti.getModel().getValueAt(r, 3).toString()), Finestra());
                }
            }
        });
        Colonna(continuita, 0, "Rigo", 100, 200, new Cella(Colonne.TESTO));
        for (int i = 1; i < 4; i++) Colonna(continuita, i, continuita.getModel().getColumnName(i), 84, 130, new Cella(Colonne.EURO));
        Colonna(continuita, 4, "Esito", 84, 170, new ColonnaPastiglie() {
            @Override
            StatoAnno Stato(JTable t, int r) {
                String s = String.valueOf(t.getModel().getValueAt(r, 4));
                return new StatoAnno(s, s.equals("Coincide") ? SezioniUI.Colore.VERDE : s.equals("Diverso") ? SezioniUI.Colore.ARANCIO : SezioniUI.Colore.GRIGIO, "");
            }
        });
        Colonna(confronto, 0, "Che cosa cambia", 130, 330, new Cella(Colonne.TESTO));
        for (int i = 1; i < 3; i++) Colonna(confronto, i, "", 100, 300, new Cella(Colonne.TESTO));
    }

    // ------------------------------------------------------------------------------------------------ riempimento

    /** Rilegge l'archivio e verifica i file, tenendo l'anno, la vista e le dichiarazioni scelte se ci sono ancora. */
    public final void Ricarica() {
        Component c = Finestra() != null ? Finestra() : this;
        c.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            //I PDF di quelle in preparazione seguono le risposte: chi li apre da qui deve trovarli già riscritti
            Principale_DichiarazioneAnno.AggiornaPdf(Principale_MieDichiarazioni.Leggi(java.time.LocalDate.now()));
            tutte = Ordina(Dichiarazioni.Elenco());
            integrita.clear();
            for (Dichiarazione d : tutte) integrita.put(d.Id(), Dichiarazioni.VerificaIntegrita(d));
        } finally {
            c.setCursor(Cursor.getDefaultCursor());
        }
        List<String> anni = Anni(tutte);
        anno = Principale_RT_Vista.AnnoDaMostrare(anni, anno, Year.now().getValue());
        carte.Riempi(anni.reversed(), this::Carta, this::ScegliAnno);
        carte.setVisible(!anni.isEmpty());
        carteCentro.show(centro, anni.isEmpty() ? VUOTO : DATI);
        Riempi();
    }

    private Map<String, StatoFile> Integrita(Dichiarazione d) {
        return integrita.getOrDefault(d.Id(), Map.of());
    }

    private CartaAnno Carta(String a) {
        Principale_ArchivioVista.Anno x = RiassuntoAnno(DellAnno(tutte, a));
        return new CartaAnno(a, x.stato().testo(), x.stato().colore(), x.quadri(), null, MascheraUI.EtichettaPiccola(x.quando()));
    }

    /** Un anno scelto dalle carte: da «Tutti gli anni» si torna alle sue dichiarazioni. */
    void ScegliAnno(String a) {
        anno = a;
        diTutti = false;
        periodo[0].setSelected(true);
        scelte.clear();
        Riempi();
    }

    private void Riempi() {
        carte.Accendi(diTutti ? null : anno);
        if (anno != null) {
            periodo[0].setText("Anno " + anno);
            periodo[0].setPreferredSize(null);
            periodo[0].setPreferredSize(new Dimension(periodo[0].getPreferredSize().width, 30));
        }
        List<Dichiarazione> nuove = anno == null ? List.of() : diTutti ? tutte : DellAnno(tutte, anno);
        riempimento = true;
        try {
            GUI_CoperturaRapporti.Riempi(ordine, modello, () -> {
                righe = nuove;
                for (Dichiarazione d : righe) {
                    modello.addRow(new Object[] {Nome(d), Stato(d).testo(), Quando(d), InBreve(d), Principale_ArchivioVista.Integrita(Integrita(d)).testo(), NotaEAllegati(d), d.Id()});
                }
            });
        } finally {
            riempimento = false;
        }
        AltezzaElenco();
        ApplicaFiltri();
    }

    /** L'elenco è alto quanto le sue righe, ma lascia sempre posto al dettaglio: oltre, scorre. */
    private void AltezzaElenco() {
        int alta = elenco.getRowHeight(), ciStanno = getHeight() <= 0 ? 6 : Math.max(3, Math.min(9, (getHeight() - 400) / (2 * alta)));
        int alte = ALTEZZA_INTESTAZIONE + Math.max(1, Math.min(ciStanno, righe.size())) * alta + 3;
        if (scorriElenco.isPreferredSizeSet() && scorriElenco.getPreferredSize().height == alte) return;
        scorriElenco.setPreferredSize(new Dimension(100, alte));
        scorriElenco.setMinimumSize(new Dimension(100, ALTEZZA_INTESTAZIONE + 2 * alta));
        SwingUtilities.invokeLater(this::revalidate);
    }

    /** Applica i filtri per colonna e <i>Solo presentate</i>, poi rimette le dichiarazioni scelte, o la prima. */
    private void ApplicaFiltri() {
        riempimento = true;
        try {
            Map<Integer, javax.swing.RowFilter<DefaultTableModel, Integer>> filtri = Tabelle.tableFilters.computeIfAbsent(elenco, k -> new HashMap<>());
            if (soloPresentate.isSelected()) {
                filtri.put(-1, new javax.swing.RowFilter<>() {
                    @Override
                    public boolean include(Entry<? extends DefaultTableModel, ? extends Integer> riga) {
                        return righe.get(riga.getIdentifier()).Definitiva;
                    }
                });
            } else filtri.remove(-1);
            if (popup == null && Finestra() != null) popup = new Tabelle_PopupSelezioneMultipla(Finestra());
            GUI_CoperturaRapporti.Filtra(elenco, null, popup);
            elenco.clearSelection();
            for (int i = 0; i < elenco.getRowCount(); i++) {
                if (scelte.contains(righe.get(elenco.convertRowIndexToModel(i)).Id())) elenco.addRowSelectionInterval(i, i);
            }
            if (elenco.getSelectedRow() < 0 && elenco.getRowCount() > 0) elenco.setRowSelectionInterval(0, 0);
            if (elenco.getSelectedRow() >= 0) elenco.scrollRectToVisible(elenco.getCellRect(elenco.getSelectedRow(), 0, true));
        } finally {
            riempimento = false;
        }
        AdattaScorrimento(elenco, scorriElenco, ALTEZZA_INTESTAZIONE);
        RicordaScelte();
        MostraScelte();
    }

    private void RicordaScelte() {
        scelte.clear();
        for (Dichiarazione d : Scelte()) scelte.add(d.Id());
    }

    private List<Dichiarazione> Scelte() {
        List<Dichiarazione> l = new ArrayList<>();
        for (int r : elenco.getSelectedRows()) l.add(righe.get(elenco.convertRowIndexToModel(r)));
        return l;
    }

    /** @return la dichiarazione scelta, {@code null} se non è una sola */
    private Dichiarazione Scelta() {
        List<Dichiarazione> l = Scelte();
        return l.size() == 1 ? l.get(0) : null;
    }

    // ------------------------------------------------------------------------------------------------ dettaglio

    private void MostraScelte() {
        MostraDettaglio();
        MostraSchede();
        revalidate();
        repaint();
        //di una dichiarazione si guarda per primo che cos'è
        if (colonnaDestra != null) SwingUtilities.invokeLater(() -> colonnaDestra.getVerticalScrollBar().setValue(0));
    }

    /** Quello che sta sotto l'elenco: la vista scelta di una dichiarazione, o il confronto fra due. */
    private void MostraDettaglio() {
        List<Dichiarazione> l = Scelte();
        Dichiarazione d = l.size() == 1 ? l.get(0) : null;
        selettoreViste.setVisible(d != null);
        notaDettaglio.setText("");
        if (d == null) {
            MostraConfronto(l);
            return;
        }
        titoloDettaglio.setText(Nome(d));
        viste[VISTA_CONTINUITA].setVisible(d.Fam == Famiglia.RW);
        if (vista == VISTA_CONTINUITA && d.Fam != Famiglia.RW) {
            vista = VISTA_RIGHI;
            viste[vista].setSelected(true);
        }
        viste[VISTA_RIGHI].setText(d.Fam == Famiglia.RW ? "Righi" : d.Fam == Famiglia.RT ? "Tipologie" : "Rapporti");
        viste[VISTA_RIGHI].setPreferredSize(null);
        viste[VISTA_RIGHI].setPreferredSize(new Dimension(viste[VISTA_RIGHI].getPreferredSize().width, 30));
        switch (vista) {
            case VISTA_TOTALI -> {
                Metti(totali, Dati(d));
                carteDettaglio.show(dettaglio, TOTALI);
            }
            case VISTA_OPZIONI -> {
                Metti(opzioni, Principale_ArchivioVista.Opzioni(d));
                carteDettaglio.show(dettaglio, OPZIONI);
            }
            case VISTA_DOCUMENTI -> {
                testoDocumenti.setText(TestoDocumenti(d, Integrita(d)));
                Metti(documenti, Documenti(d, Integrita(d)));
                carteDettaglio.show(dettaglio, DOCUMENTI);
            }
            case VISTA_CONTINUITA -> MostraContinuita(d);
            default -> MostraRighi(d);
        }
        dettaglio.revalidate();
        dettaglio.repaint();
    }

    private void MostraRighi(Dichiarazione d) {
        if (d.Righi.isEmpty()) {
            testoNiente.setText("Questa dichiarazione non ha " + (d.Fam == Famiglia.RW ? "righi" : d.Fam == Famiglia.RT ? "plusvalenze divise per tipologia" : "rapporti") + ".\nI suoi numeri sono in Totali.");
            carteDettaglio.show(dettaglio, NIENTE);
            return;
        }
        if (d.Fam == Famiglia.RT) {
            Metti(righiRT, RighiRT(d));
            carteDettaglio.show(dettaglio, RT);
            return;
        }
        boolean rw = d.Fam == Famiglia.RW;
        JTable t = rw ? righiRW : righiDSU;
        Metti(t, rw ? RighiRW(d) : RighiDSU(d));
        if (rw) {
            //periodo, stato estero ed errori solo se qualche rigo li ha
            SoloSePiena(t, 2, "Periodo", 140, 170);
            SoloSePiena(t, 7, "Stato estero", 50, 90);
            SoloSePiena(t, 8, "Errori", 70, 200);
        } else {
            //giacenza media solo per i conti, media informativa solo per i rapporti 99
            for (int i = 4; i < STRETTE_DSU.length; i++) if (i != 5) SoloSePiena(t, i, t.getModel().getColumnName(i), STRETTE_DSU[i], COMODE_DSU[i]);
        }
        JScrollPane s = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, t);
        AdattaScorrimento(t, s, ALTEZZA_INTESTAZIONE);
        carteDettaglio.show(dettaglio, rw ? RW : DSU);
    }

    private void MostraContinuita(Dichiarazione d) {
        Continuo c = Continuita(d, tutte);
        Striscia s = new Striscia(c.colore());
        s.Mostra(c.titolo(), c.testo());
        avvisoContinuita.removeAll();
        avvisoContinuita.add(s, BorderLayout.CENTER);
        Metti(continuita, c.righe());
        ColonnaDi(continuita, 1).setHeaderValue("Finale " + AnnoPrima(d.Anno));
        ColonnaDi(continuita, 2).setHeaderValue("Iniziale " + d.Anno);
        scorriContinuita.setVisible(!c.righe().isEmpty());
        carteDettaglio.show(dettaglio, CONTINUITA);
    }

    private void MostraConfronto(List<Dichiarazione> l) {
        titoloDettaglio.setText(l.isEmpty() ? " " : "Confronto");
        if (l.size() == 2 && l.get(0).Fam == l.get(1).Fam) {
            Dichiarazione[] x = InOrdine(l);
            List<Object[]> diff = Differenze(x[0], x[1]);
            if (!diff.isEmpty()) {
                notaDettaglio.setText("solo quello che cambia");
                Metti(confronto, diff);
                ColonnaDi(confronto, 1).setHeaderValue(Principale_ArchivioVista.Colonna(x[0]));
                ColonnaDi(confronto, 2).setHeaderValue(Principale_ArchivioVista.Colonna(x[1]));
                carteDettaglio.show(dettaglio, CONFRONTO);
                return;
            }
            testoNiente.setText("Le due dichiarazioni hanno gli stessi valori, opzioni ed errori.");
        } else if (l.isEmpty()) {
            testoNiente.setText("Seleziona una dichiarazione per vedere i suoi valori.\nCon Ctrl ne selezioni due dello stesso quadro e vedi che cosa cambia.");
        } else {
            testoNiente.setText(l.size() == 2 ? "Si confrontano solo dichiarazioni dello stesso quadro.\nUna è " + l.get(0).Fam.Etichetta + ", l'altra " + l.get(1).Fam.Etichetta + "."
                    : "Per il confronto selezionane due dello stesso quadro.");
        }
        carteDettaglio.show(dettaglio, NIENTE);
    }

    /** La più vecchia prima, per anno e poi per data di preparazione. */
    private static Dichiarazione[] InOrdine(List<Dichiarazione> due) {
        Dichiarazione a = due.get(0), b = due.get(1);
        return (a.Anno + a.Creata).compareTo(b.Anno + b.Creata) <= 0 ? new Dichiarazione[] {a, b} : new Dichiarazione[] {b, a};
    }

    // ------------------------------------------------------------------------------------------------ schede di destra

    private void MostraSchede() {
        List<Dichiarazione> l = Scelte();
        Dichiarazione d = l.size() == 1 ? l.get(0) : null;
        schedaFile.setVisible(d != null);
        schedaNota.setVisible(d != null);
        schedaAzioni.setVisible(!l.isEmpty());
        if (d == null) {
            MostraPiuScelte(l);
            return;
        }
        Metti(dentroScelta, 8, CheCosE(d));
        Metti(dentroFile, 8, RigheFile(d));
        Metti(dentroNota, 8, RigheNota(d));
        JButton segno = SezioniUI.Bottone(d.Definitiva ? "Togli il segno" : "Segna presentata", "Conferma", null), elimina = SezioniUI.Bottone("Elimina", "Cestino", null);
        segno.addActionListener(e -> {
            if (d.Definitiva ? Principale_Dichiarazioni.TogliDefinitiva(d, Finestra()) : Principale_Dichiarazioni.SegnaDefinitiva(d, Finestra())) Ricarica();
        });
        elimina.addActionListener(e -> Elimina(List.of(d)));
        Metti(dentroAzioni, 0, List.of(SezioniUI.Affiancati(2, 8, Azione(segno, segno.getText(), d.Definitiva ? "Toglie il segno di presentata, se l'hai messo per errore"
                : "Segna questa come la dichiarazione presentata per l'anno, una sola per quadro"), Azione(elimina, "Elimina", "Cancella la dichiarazione e i suoi file"))));
    }

    /** Che cos'è: stato, date, quello che c'è da sapere, i numeri principali. */
    private List<JComponent> CheCosE(Dichiarazione d) {
        boolean inCorso = Principale_DichiarazioneAnno.InPreparazione(d);
        List<JComponent> l = new ArrayList<>(List.of(Pillola(Stato(d)), Titolo(Nome(d)), GUI_Dashboard.TestoACapo(Storia(d))));
        if (Dichiarazioni.DaAltroProfilo(d)) l.add(Avviso(SezioniUI.Colore.ARANCIO, "È di un altro profilo", "È stata preparata nel profilo " + NomeProfilo(d) + "."));
        if (inCorso) l.add(Avviso(SezioniUI.Colore.BLU, "I PDF seguono le tue risposte", d.Aggiornata.isEmpty() ? "" : "Riscritti il " + Istante(d.Aggiornata) + "."));
        String[] file = AvvisoFile(Integrita(d));
        if (!file[0].isEmpty()) l.add(Avviso(SezioniUI.Colore.ARANCIO, file[0], file[1]));
        if (!d.Errori.isBlank()) l.add(Avviso(SezioniUI.Colore.ARANCIO, "Preparata con degli errori", TestoErrori(d)));
        String soglia = Principale_RT_Soglia.NotaElenco(d.Totali);
        if (!soglia.isEmpty()) l.add(Avviso(SezioniUI.Colore.BLU, "Sotto la soglia dei 51.645,69 euro", Maiuscola(soglia.substring(soglia.lastIndexOf(", ") + 2)) + "."));
        String avviso = d.Totali.getOrDefault(Principale_Dichiarazioni.TOT_AVVISO, "");
        if (!avviso.isBlank()) l.add(Avviso(SezioniUI.Colore.BLU, "Avviso", avviso));
        JPanel numeri = new JPanel(new GridLayout(0, 2, 14, 6));
        numeri.setOpaque(false);
        for (String[] x : InEvidenza(d)) {
            JLabel v = Testuale(new JLabel(" "));
            v.setText(x[1]);
            BigDecimal b = x[2] == null ? null : Numero(x[2]);
            if (b != null && b.signum() != 0) v.setForeground(b.signum() > 0 ? Principale_GiacenzeaData_Maschera.Verde() : Principale_GiacenzeaData_Maschera.Rosso());
            numeri.add(MascheraUI.Campo(x[0], v));
        }
        l.add(numeri);
        if (inCorso) {
            JButton vai = SezioniUI.Bottone("Vai a Le mie dichiarazioni", "Documento", null);
            Primario(vai, "Vai a Le mie dichiarazioni", "Documento", "La scheda in cui si completa e si segna come presentata");
            vai.addActionListener(e -> vaiAllaDichiarazione.accept(d.Anno));
            l.add(vai);
        }
        return l;
    }

    private List<JComponent> RigheFile(Dichiarazione d) {
        List<JComponent> l = new ArrayList<>();
        Map<String, StatoFile> stato = Integrita(d);
        for (String f : d.File.keySet()) {
            l.add(RigaFile(NomeFile(f), TipoFile(f), stato.get(f), SezioniUI.Leggero("Apri", "Documento", "Apre " + f, () -> Principale_Dichiarazioni.ApriFile(new File(d.Cartella, f), Finestra()))));
        }
        if (Principale_ReportHtml_Dati.Previsto(d) && !d.File.containsKey(Principale_ReportHtml_Dati.NomeFile(d))) {
            l.add(RigaFile("Report", "Non archiviato, si crea con i dati di adesso", StatoFile.INTEGRO,
                    SezioniUI.Leggero("Crea", "Avvia", "Crea il report con i dati di adesso e lo salva dove scegli, la dichiarazione archiviata non cambia", () -> Principale_Dichiarazioni.ApriReport(d, Finestra()))));
        }
        JPanel piede = SezioniUI.FilaACapo(2, SezioniUI.Leggero("Esporta in uno zip", "Condividi", "Salva in uno zip tutti i file, per esempio per il commercialista", () -> Principale_Dichiarazioni.Esporta(d, Finestra())),
                SezioniUI.Leggero("Apri la cartella", "ApriLink", "Apre la cartella con i file della dichiarazione", () -> Principale_Dichiarazioni.ApriFile(d.Cartella, Finestra())));
        piede.setBorder(BorderFactory.createEmptyBorder(0, -8, 0, 0));
        l.add(piede);
        return l;
    }

    private List<JComponent> RigheNota(Dichiarazione d) {
        List<JComponent> l = new ArrayList<>();
        if (!d.Nota.isBlank()) l.add(GUI_Dashboard.TestoACapo(d.Nota));
        Map<String, StatoFile> stato = Integrita(d);
        for (String f : d.Allegati.keySet()) {
            l.add(RigaFile(NomeFile(f), TipoFile(f), stato.get(f), SezioniUI.Leggero("Apri", "Documento", "Apre l'allegato", () -> Principale_Dichiarazioni.ApriFile(new File(d.Cartella, f), Finestra())),
                    SezioniUI.Leggero("Togli", "Cestino", "Cancella l'allegato dalla dichiarazione", () -> {
                        if (Principale_Dichiarazioni.RimuoviAllegato(d, f, Finestra())) Ricarica();
                    })));
        }
        if (l.isEmpty()) l.add(MascheraUI.EtichettaPiccola("Per esempio la ricevuta di presentazione o il protocollo"));
        JPanel piede = SezioniUI.FilaACapo(2, SezioniUI.Leggero(d.Nota.isBlank() ? "Scrivi una nota" : "Modifica la nota", "Modifica", "Un testo libero, per esempio la data di invio o il protocollo", () -> {
            if (Principale_Dichiarazioni.ModificaNota(d, Finestra())) Ricarica();
        }), SezioniUI.Leggero("Allega un file", "Carica", "Conserva un file con la dichiarazione, per esempio la ricevuta di presentazione", () -> {
            if (Principale_Dichiarazioni.AggiungiAllegato(d, Finestra())) Ricarica();
        }));
        piede.setBorder(BorderFactory.createEmptyBorder(0, -8, 0, 0));
        l.add(piede);
        return l;
    }

    private void MostraPiuScelte(List<Dichiarazione> l) {
        if (l.isEmpty()) {
            JTextArea aiuto = GUI_Dashboard.TestoACapo("Seleziona una dichiarazione per aprire i suoi file, scrivere una nota o allegare la ricevuta.");
            aiuto.setForeground(MascheraUI.ColoreSecondario());
            Metti(dentroScelta, 8, List.of(Titolo("Nessuna dichiarazione selezionata"), aiuto));
            return;
        }
        List<JComponent> k = new ArrayList<>(List.of(Pillola(new StatoAnno(l.size() + " dichiarazioni scelte", SezioniUI.Colore.BLU, ""))));
        if (l.size() == 2 && l.get(0).Fam == l.get(1).Fam) {
            Dichiarazione[] x = InOrdine(l);
            int n = Dichiarazioni.Confronta(x[0], x[1]).size();
            k.add(Titolo(x[0].Anno.equals(x[1].Anno) ? Nome(x[0]) : Nome(x[0]) + " e " + Nome(x[1]).replaceAll(".* ", "")));
            k.add(new JLabel(n == 0 ? "Sono uguali" : "Cambia" + (n == 1 ? " una voce" : "no " + n + " voci") + " fra valori, righi e opzioni"));
        }
        for (Dichiarazione d : l) {
            JPanel r = Bordo(8, 1);
            JLabel breve = new JLabel(Nome(d) + ", " + InBreve(d).toLowerCase());
            r.add(breve, BorderLayout.CENTER);
            Pastiglia p = new Pastiglia();
            p.Di(Stato(d).testo(), Stato(d).colore().Da());
            r.add(p, BorderLayout.EAST);
            r.add(MascheraUI.EtichettaPiccola("Preparata il " + Istante(d.Creata) + ", versione " + d.Versione), BorderLayout.SOUTH);
            k.add(r);
        }
        Metti(dentroScelta, 8, k);
        JButton elimina = SezioniUI.Bottone("Elimina", "Cestino", null);
        elimina.addActionListener(e -> Elimina(l));
        Metti(dentroAzioni, 0, List.of(SezioniUI.Affiancati(2, 8, Azione(elimina, "Elimina tutte e " + l.size(), "Cancella le dichiarazioni scelte e i loro file"))));
    }

    // ------------------------------------------------------------------------------------------------ azioni

    private Window Finestra() {
        return SwingUtilities.getWindowAncestor(this);
    }

    private void Elimina(List<Dichiarazione> l) {
        if (Principale_Dichiarazioni.Elimina(l, Finestra())) Ricarica();
    }

    // ------------------------------------------------------------------------------------------------ prova

    /** Per i test e le prove: la tabella delle dichiarazioni. */
    JTable Elenco() {
        return elenco;
    }

    /** Per i test e le prove: le carte degli anni, dalla più recente. */
    List<JToggleButton> CarteDegliAnni() {
        return carte.Carte();
    }

    /** Per i test e le prove: la vista sotto l'elenco, come se si premesse il suo pulsante. */
    void ScegliVista(int quale) {
        viste[quale].doClick(0);
    }

    /** Per i test e le prove: anno scelto o tutti gli anni. */
    void TuttiGliAnni(boolean si) {
        periodo[si ? 1 : 0].doClick(0);
    }

    /** Per i test e le prove: accende o spegne <i>Solo presentate</i>. */
    void SoloPresentate(boolean si) {
        if (soloPresentate.isSelected() != si) soloPresentate.doClick(0);
    }

    /** Per i test e le prove: la tabella sotto l'elenco che si vede adesso, {@code null} se c'è un testo. */
    JTable TabellaDettaglio() {
        for (JTable t : new JTable[] {righiRT, righiRW, righiDSU, totali, opzioni, documenti, continuita, confronto}) {
            boolean siVede = true;
            for (Component c = t; c != null && c != dettaglio; c = c.getParent()) siVede &= c.isVisible();
            if (siVede) return t;
        }
        return null;
    }
}
