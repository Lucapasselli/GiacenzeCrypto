package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Window;
import java.io.File;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.RowSorter;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableRowSorter;

/**
 * Copertura per rapporto (18/12/2026): per ogni conto che l'utente ha indicato sugli estratti conto, quali giorni dell'anno hanno un
 * estratto e quali no. Si apre dalla scheda <i>Giustificativi</i> di Dichiarazioni. In alto i rapporti con i giorni coperti e le
 * lacune, sotto gli estratti (quelli del rapporto scelto, o tutti i giustificativi senza una scelta) con i pulsanti per aggiungerne,
 * assegnarli a un rapporto e aprirli. A codice, senza {@code .form}. Il calcolo è in {@link Principale_CoperturaRapporti}.
 *
 * <p>Il disegno segue quello del dialogo delle plusvalenze per aliquota ({@link GUI_PlusvalenzeAliquote}): schede con i totali,
 * tabella in alto (il totale è nelle schede e sotto la tabella, che segue i filtri per colonna) e quella dei documenti sotto, con
 * ricerca. Gli estratti stanno nel registro dei documenti e si scrivono subito, senza passare dal Salva dei movimenti.</p>
 */
public class GUI_CoperturaRapporti extends JDialog {

    /** Mostra la finestra (modale). */
    public static void Mostra(Window owner) {
        new GUI_CoperturaRapporti(owner, LocalDate.now()).setVisible(true);
    }

    private static final String OPZIONE_CARTELLA_FILE = "Copertura_CartellaFile";

    private static final String[] COLONNE_RAPPORTI = {"Rapporto", "Estratti nell'anno", "Periodo atteso", "Giorni coperti",
        "Giorni scoperti", "Stato", "Lacune"};
    private static final int R_STATO = 5;

    private static final String[] COLONNE_ESTRATTI = {"Documento", "Rapporto", "Primo giorno", "Ultimo giorno", "Acquisti collegati", "Id"};
    private static final int E_ID = COLONNE_ESTRATTI.length - 1;

    private final LocalDate oggi;
    private final JComboBox<String> anno = new JComboBox<>();
    private boolean inRiempimento = false;
    private final DefaultTableModel modelloRapporti = new DefaultTableModel(COLONNE_RAPPORTI, 0) {
        @Override
        public boolean isCellEditable(int riga, int colonna) {
            return false;
        }

        @Override
        public Class<?> getColumnClass(int colonna) {
            return colonna == 1 ? Integer.class : colonna == 3 || colonna == 4 ? Long.class : Object.class;
        }
    };
    private final DefaultTableModel modelloEstratti = new DefaultTableModel(COLONNE_ESTRATTI, 0) {
        @Override
        public boolean isCellEditable(int riga, int colonna) {
            return false;
        }

        @Override
        public Class<?> getColumnClass(int colonna) {
            return colonna == 4 || colonna == E_ID ? Integer.class : Object.class;
        }
    };
    private final JTable tabellaRapporti = new JTable(modelloRapporti);
    private final JTable tabellaEstratti = new JTable(modelloEstratti);
    //Un sorter per tabella, per tutta la vita della tabella: il filtro per colonna di Tabelle si aggancia al primo che trova
    private final TableRowSorter<DefaultTableModel> ordineRapporti = new TableRowSorter<>(modelloRapporti);
    private final TableRowSorter<DefaultTableModel> ordineEstratti = new TableRowSorter<>(modelloEstratti);
    private final Tabelle_PopupSelezioneMultipla popup;
    private final JTextField cerca = new JTextField(18);
    private final JLabel titoloEstratti = new JLabel(" ");
    private final JLabel totaleRapporti = new JLabel(" ");
    private final JLabel totaleEstratti = new JLabel(" ");
    private final JPanel schede = new JPanel(new GridLayout(1, 0, 12, 0));
    /** La chiave del rapporto di ogni riga del modello della tabella in alto, nello stesso ordine. */
    private final List<String> chiaviRighe = new ArrayList<>();
    private List<Principale_CoperturaRapporti.Riga> righeAnno = new ArrayList<>();
    private int giustificativiSenzaRapporto = 0;

    /** Con la data di oggi passata da fuori, per le prove. */
    GUI_CoperturaRapporti(Window owner, LocalDate oggi) {
        super(owner, "Copertura per rapporto", ModalityType.APPLICATION_MODAL);
        this.oggi = oggi;
        //Con la X la finestra si distrugge (non si nasconde): serve a liberare le tabelle in windowClosed
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        popup = new Tabelle_PopupSelezioneMultipla(this);

        JLabel titolo = new JLabel("Copertura per rapporto");
        titolo.setFont(titolo.getFont().deriveFont(Font.BOLD, titolo.getFont().getSize2D() * 1.7f));
        JTextArea spiegazione = GUI_Dashboard.TestoACapo("Per ogni conto che hai indicato sugli estratti conto, i giorni dell'anno che hanno un estratto e quelli che non ce l'hanno.\n"
                + "Il periodo di un estratto è quello che hai scritto tu sul documento: il programma non lo ricava dai movimenti.\n"
                + "Per l'anno in corso si contano i giorni fino a oggi.\n"
                + "Un estratto senza periodo, o con un solo estremo, non copre niente.\n"
                + "Scegli un conto in alto per vedere sotto i suoi estratti, con Ctrl li vedi tutti.");
        JPanel scelta = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        scelta.add(new JLabel("Anno:"));
        scelta.add(anno);
        JPanel testata = new JPanel(new BorderLayout(0, 8));
        testata.add(spiegazione, BorderLayout.CENTER);
        testata.add(scelta, BorderLayout.SOUTH);
        JPanel alto = new JPanel(new BorderLayout(0, 10));
        alto.add(titolo, BorderLayout.NORTH);
        JPanel centroAlto = new JPanel(new BorderLayout(0, 10));
        centroAlto.add(testata, BorderLayout.NORTH);
        centroAlto.add(schede, BorderLayout.CENTER);
        alto.add(centroAlto, BorderLayout.CENTER);

        PreparaTabellaRapporti();
        PreparaTabellaEstratti();

        JLabel etichettaRapporti = new JLabel("Per rapporto");
        etichettaRapporti.setFont(etichettaRapporti.getFont().deriveFont(Font.BOLD));
        JPanel sezioneRapporti = new JPanel(new BorderLayout(0, 4));
        sezioneRapporti.add(etichettaRapporti, BorderLayout.NORTH);
        sezioneRapporti.add(new JScrollPane(tabellaRapporti), BorderLayout.CENTER);
        totaleRapporti.setBorder(BorderFactory.createEmptyBorder(2, 4, 0, 4));
        sezioneRapporti.add(totaleRapporti, BorderLayout.SOUTH);

        titoloEstratti.setFont(titoloEstratti.getFont().deriveFont(Font.BOLD));
        cerca.setToolTipText("Mostra solo gli estratti che contengono il testo in una qualsiasi colonna");
        cerca.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                Tabelle.Tabelle_FiltroColonne(tabellaEstratti, cerca, popup);
            }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                Tabelle.Tabelle_FiltroColonne(tabellaEstratti, cerca, popup);
            }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                Tabelle.Tabelle_FiltroColonne(tabellaEstratti, cerca, popup);
            }
        });
        JButton azzera = new JButton("Azzera filtri");
        Icone.Imposta(azzera, "ImbutoX");
        azzera.setToolTipText("Toglie la ricerca e i filtri sulle colonne degli estratti");
        azzera.addActionListener(e -> AzzeraFiltri());
        JPanel strumenti = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        strumenti.add(new JLabel("Cerca"));
        strumenti.add(cerca);
        strumenti.add(azzera);
        JPanel testaEstratti = new JPanel(new BorderLayout());
        testaEstratti.add(titoloEstratti, BorderLayout.WEST);
        testaEstratti.add(strumenti, BorderLayout.EAST);

        JButton aggiungi = new JButton("Aggiungi un estratto");
        Icone.Imposta(aggiungi, "Upload");
        aggiungi.setToolTipText("Conserva un file (estratto conto) e lo assegna a un rapporto, senza collegarlo ad acquisti");
        JButton modifica = new JButton("Rapporto e periodo");
        Icone.Imposta(modifica, "Dettagli");
        modifica.setToolTipText("Cambia rapporto, periodo e descrizione dell'estratto scelto");
        JButton apri = new JButton("Apri il documento");
        Icone.Imposta(apri, "Documento");
        apri.setToolTipText("Apre l'estratto scelto con l'applicazione del sistema");
        aggiungi.addActionListener(e -> AggiungiEstratto());
        modifica.addActionListener(e -> ModificaEstratto());
        apri.addActionListener(e -> ApriEstratto());
        JPanel azioni = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        azioni.add(aggiungi);
        azioni.add(modifica);
        azioni.add(apri);

        JPanel sezioneEstratti = new JPanel(new BorderLayout(0, 4));
        JPanel nordEstratti = new JPanel(new BorderLayout());
        nordEstratti.add(testaEstratti, BorderLayout.NORTH);
        nordEstratti.add(azioni, BorderLayout.SOUTH);
        sezioneEstratti.add(nordEstratti, BorderLayout.NORTH);
        sezioneEstratti.add(new JScrollPane(tabellaEstratti), BorderLayout.CENTER);
        totaleEstratti.setBorder(BorderFactory.createEmptyBorder(2, 4, 0, 4));
        sezioneEstratti.add(totaleEstratti, BorderLayout.SOUTH);

        JSplitPane divisore = new JSplitPane(JSplitPane.VERTICAL_SPLIT, sezioneRapporti, sezioneEstratti);
        divisore.setBorder(null);
        divisore.setResizeWeight(0.0);
        divisore.setContinuousLayout(true);

        JTextArea testoNote = GUI_Dashboard.TestoACapo(TestoNote());
        JButton mostraNote = new JButton("Mostra");
        Icone.Imposta(mostraNote, "Info");
        JPanel schedaNote = MascheraUI.Scheda("Note", testoNote, mostraNote);
        testoNote.setVisible(false);
        mostraNote.addActionListener(e -> {
            boolean visibile = !testoNote.isVisible();
            testoNote.setVisible(visibile);
            mostraNote.setText(visibile ? "Nascondi" : "Mostra");
            schedaNote.revalidate();
            revalidate();
        });
        JButton chiudi = new JButton("Chiudi");
        Icone.Imposta(chiudi, "Annulla");
        chiudi.addActionListener(e -> dispose());
        JPanel pulsanti = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        pulsanti.add(chiudi);
        JPanel sud = new JPanel(new BorderLayout(0, 8));
        sud.add(schedaNote, BorderLayout.CENTER);
        sud.add(pulsanti, BorderLayout.SOUTH);

        JPanel contenuto = new JPanel(new BorderLayout(0, 12));
        contenuto.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));
        contenuto.add(alto, BorderLayout.NORTH);
        contenuto.add(divisore, BorderLayout.CENTER);
        contenuto.add(sud, BorderLayout.SOUTH);
        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(contenuto, BorderLayout.CENTER);

        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosed(java.awt.event.WindowEvent e) {
                popup.hide();
                Tabelle.Tabelle_Rilascia(tabellaRapporti);
                Tabelle.Tabelle_Rilascia(tabellaEstratti);
            }
        });
        //Esc chiude. Niente pulsante predefinito: Invio nel campo Cerca chiuderebbe il dialogo
        getRootPane().registerKeyboardAction(e -> dispose(), javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0),
                javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);

        anno.addActionListener(e -> {
            if (!inRiempimento) RiempiRapporti(null);
        });

        pack();
        java.awt.Rectangle schermo = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setSize(Math.min(1180, schermo.width - 40), Math.min(860, schermo.height - 40));
        setMinimumSize(new Dimension(760, 560));
        setResizable(true);
        setLocationRelativeTo(owner);
        Icone.AdattaIconeAlTema(this);
        Ricarica(null);
        //Pochi rapporti e molti estratti: alla tabella in alto bastano le sue righe, il resto va a quella dei documenti
        divisore.setDividerLocation(Math.min(300, 150 + 20 * Math.max(1, righeAnno.size())));
    }

    // ------------------------------------------------------------------------------------------------ dati

    /** Rilegge il registro dei documenti, ripropone gli anni e rimette la scelta di prima se esiste ancora. */
    private void Ricarica(String chiaveDaTenere) {
        List<DocumentiFonte.Documento> documenti = DocumentiFonte.Elenco();
        List<Integer> altri = new ArrayList<>();
        for (String a : Principale_Giustificativi.Anni(Principale_Giustificativi.Righe())) {
            try {
                altri.add(Integer.parseInt(a));
            } catch (NumberFormatException e) {
                //un anno non numerico non si propone
            }
        }
        List<Integer> anni = Principale_CoperturaRapporti.Anni(documenti, oggi, altri);
        Object scelto = anno.getSelectedItem();
        inRiempimento = true;
        anno.removeAllItems();
        for (int a : anni) anno.addItem(String.valueOf(a));
        String iniziale = scelto != null && anni.contains(Integer.parseInt(scelto.toString())) ? scelto.toString() : AnnoIniziale(documenti, anni);
        anno.setSelectedItem(iniziale);
        inRiempimento = false;
        RiempiRapporti(chiaveDaTenere);
    }

    /** L'anno più recente in cui almeno un rapporto ha un estratto, altrimenti l'anno in corso. */
    private String AnnoIniziale(List<DocumentiFonte.Documento> documenti, List<Integer> anni) {
        for (int a : anni) {
            for (Principale_CoperturaRapporti.Riga r : Principale_CoperturaRapporti.Calcola(a, documenti, oggi)) {
                if (r.estrattiNellAnno() > 0) return String.valueOf(a);
            }
        }
        return String.valueOf(oggi.getYear());
    }

    private int AnnoScelto() {
        Object o = anno.getSelectedItem();
        return o == null ? oggi.getYear() : Integer.parseInt(o.toString());
    }

    private void RiempiRapporti(String chiaveDaTenere) {
        List<DocumentiFonte.Documento> documenti = DocumentiFonte.Elenco();
        righeAnno = Principale_CoperturaRapporti.Calcola(AnnoScelto(), documenti, oggi);
        giustificativiSenzaRapporto = 0;
        for (DocumentiFonte.Documento d : documenti) {
            if (d.EGiustificativo() && !Principale_CoperturaRapporti.Partecipa(d)) giustificativiSenzaRapporto++;
        }
        List<? extends RowSorter.SortKey> ordine = new ArrayList<>(ordineRapporti.getSortKeys());
        ordineRapporti.setRowFilter(null);
        ordineRapporti.setSortKeys(null);
        Tabelle.Funzioni_PulisciTabella(modelloRapporti);
        chiaviRighe.clear();
        for (Principale_CoperturaRapporti.Riga r : righeAnno) {
            chiaviRighe.add(Principale_CoperturaRapporti.Chiave(r.nome()));
            modelloRapporti.addRow(new Object[] {r.nome(), r.estrattiNellAnno(), r.atteso().dal() + " / " + r.atteso().al(),
                r.giorniCoperti(), r.giorniScoperti(), r.stato().etichetta, TestoLacuneConAvviso(r)});
        }
        ordineRapporti.setSortKeys(ordine);
        Tabelle.Tabelle_FiltroColonne(tabellaRapporti, null, popup);
        AggiornaSchede();
        AggiornaTotaleRapporti();
        int daSelezionare = chiaveDaTenere == null ? -1 : chiaviRighe.indexOf(chiaveDaTenere);
        if (daSelezionare >= 0) {
            int vista = tabellaRapporti.convertRowIndexToView(daSelezionare);
            if (vista >= 0) tabellaRapporti.setRowSelectionInterval(vista, vista);
        } else if (tabellaRapporti.getSelectedRow() >= 0) {
            tabellaRapporti.clearSelection();
        }
        RiempiEstratti();
    }

    /** Le lacune, con in coda quanti estratti senza periodo potrebbero coprirle. */
    private static String TestoLacuneConAvviso(Principale_CoperturaRapporti.Riga r) {
        String l = r.testoLacune();
        if (r.senzaPeriodo() == 0) return l;
        String avviso = r.senzaPeriodo() + (r.senzaPeriodo() == 1 ? " estratto senza periodo" : " estratti senza periodo");
        return l.isEmpty() ? avviso : l + " (" + avviso + ")";
    }

    private void AggiornaSchede() {
        int coperti = 0, daVedere = 0;
        long scoperti = 0, attesi = 0;
        for (Principale_CoperturaRapporti.Riga r : righeAnno) {
            if (r.stato() == Principale_CoperturaRapporti.Stato.COPERTO) coperti++;
            else daVedere++;
            scoperti += r.giorniScoperti();
            attesi += r.giorniAttesi();
        }
        schede.removeAll();
        schede.add(Scheda("Rapporti", String.valueOf(righeAnno.size()), "indicati sugli estratti"));
        schede.add(Scheda("Coperti per intero", String.valueOf(coperti), "ogni giorno dell'anno ha un estratto"));
        schede.add(Scheda("Con lacune o senza estratti", String.valueOf(daVedere), "da controllare"));
        schede.add(Scheda("Giorni scoperti", String.valueOf(scoperti), "su " + attesi + " giorni attesi, somma dei rapporti"));
        schede.revalidate();
        schede.repaint();
    }

    private static JPanel Scheda(String titolo, String valore, String sottotitolo) {
        JLabel v = new JLabel(valore);
        v.setFont(v.getFont().deriveFont(Font.BOLD, v.getFont().getSize2D() * 1.6f));
        JPanel corpo = new JPanel(new BorderLayout(0, 2));
        corpo.setOpaque(false);
        corpo.add(v, BorderLayout.CENTER);
        corpo.add(MascheraUI.EtichettaPiccola(sottotitolo), BorderLayout.SOUTH);
        return MascheraUI.Scheda(titolo, corpo, null);
    }

    // ------------------------------------------------------------------------------------------------ tabelle

    private void PreparaTabellaRapporti() {
        //Le somme stanno nelle schede e sotto la tabella: un numero di giorni con due decimali nell'intestazione confonderebbe
        tabellaRapporti.putClientProperty("ColonneSenzaSomma", Set.of(0, 1, 2, 3, 4, 5, 6));
        tabellaRapporti.setRowSorter(ordineRapporti);
        ordineRapporti.addRowSorterListener(e -> AggiornaTotaleRapporti());
        tabellaRapporti.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabellaRapporti.setToolTipText("Scegli un rapporto per vedere sotto i suoi estratti, con Ctrl li vedi tutti");
        tabellaRapporti.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        Tabelle.Tabelle_InizializzaHeader(tabellaRapporti);
        Tabelle.ColoraTabellaSemplice(tabellaRapporti);
        Renderer(tabellaRapporti, R_STATO);
        int[] larghezze = {210, 120, 170, 100, 100, 170, 360};
        for (int c = 0; c < larghezze.length; c++) tabellaRapporti.getColumnModel().getColumn(c).setPreferredWidth(larghezze[c]);
        Tabelle.TooltipHeaderColonne(tabellaRapporti, "Il conto, come lo hai scritto sull'estratto",
                "Quanti estratti hanno un periodo che tocca l'anno", "I giorni dell'anno che si vogliono coperti",
                "Giorni dell'anno con almeno un estratto", "Giorni dell'anno senza nessun estratto",
                "Coperto, con lacune, senza estratti nell'anno", "I tratti scoperti, e quanti estratti del rapporto non hanno un periodo valido");
        Tabelle.Tabelle_FiltroColonne(tabellaRapporti, null, popup);
        tabellaRapporti.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) RiempiEstratti();
        });
    }

    private void PreparaTabellaEstratti() {
        tabellaEstratti.putClientProperty("ColonneSenzaSomma", Set.of(0, 1, 2, 3, 4, E_ID));
        tabellaEstratti.setRowSorter(ordineEstratti);
        ordineEstratti.addRowSorterListener(e -> AggiornaTotaleEstratti());
        tabellaEstratti.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabellaEstratti.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        //L'Id serve per aprire e modificare, non si vede: la colonna del modello resta, quella della vista si toglie
        tabellaEstratti.getColumnModel().removeColumn(tabellaEstratti.getColumnModel().getColumn(E_ID));
        Tabelle.Tabelle_InizializzaHeader(tabellaEstratti);
        Tabelle.ColoraTabellaSemplice(tabellaEstratti);
        Renderer(tabellaEstratti, -1);
        int[] larghezze = {380, 230, 110, 110, 130};
        for (int c = 0; c < larghezze.length; c++) tabellaEstratti.getColumnModel().getColumn(c).setPreferredWidth(larghezze[c]);
        Tabelle.Tabelle_FiltroColonne(tabellaEstratti, cerca, popup);
    }

    /**
     * Gli estratti del rapporto scelto in alto, o tutti i giustificativi se non c'è una scelta (quelli senza rapporto si vedono
     * così, e da qui si assegnano). Il modello si riempie senza ordinamento e senza filtro, poi si rimettono.
     */
    private void RiempiEstratti() {
        String chiave = ChiaveScelta();
        List<? extends RowSorter.SortKey> ordine = new ArrayList<>(ordineEstratti.getSortKeys());
        ordineEstratti.setRowFilter(null);
        ordineEstratti.setSortKeys(null);
        Tabelle.Funzioni_PulisciTabella(modelloEstratti);
        Map<Integer, Integer> collegati = AcquistiCollegati();
        List<DocumentiFonte.Documento> documenti = DocumentiFonte.Elenco();
        //Due scritture dello stesso rapporto si mostrano con il nome della tabella in alto, così non sembrano due rapporti
        Map<String, String> nomi = Principale_CoperturaRapporti.Rapporti(documenti);
        int n = 0;
        for (DocumentiFonte.Documento d : Principale_CoperturaRapporti.Estratti(documenti)) {
            String k = Principale_CoperturaRapporti.Chiave(d.Rapporto);
            if (chiave != null && !k.equals(chiave)) continue;
            n++;
            modelloEstratti.addRow(new Object[] {Principale_Giustificativi.Etichetta(d), nomi.getOrDefault(k, ""), d.PeriodoDal, d.PeriodoAl,
                collegati.getOrDefault(d.Id, 0), d.Id});
        }
        ordineEstratti.setSortKeys(ordine);
        String nome = chiave == null ? null : righeAnno.get(chiaviRighe.indexOf(chiave)).nome();
        titoloEstratti.setText((nome == null ? "Tutti i giustificativi" : "Estratti di " + nome) + ": " + n
                + (nome == null && giustificativiSenzaRapporto > 0 ? " (" + giustificativiSenzaRapporto + " senza rapporto, non contano)" : ""));
        Tabelle.Tabelle_FiltroColonne(tabellaEstratti, cerca, popup);
        AggiornaTotaleEstratti();
    }

    /** Quanti acquisti hanno ciascun documento come giustificativo. */
    private static Map<Integer, Integer> AcquistiCollegati() {
        Map<Integer, Integer> m = new java.util.HashMap<>();
        for (Principale_Giustificativi.Riga r : Principale_Giustificativi.Righe()) {
            for (DocumentiFonte.Documento d : r.giustificativi()) m.merge(d.Id, 1, Integer::sum);
        }
        return m;
    }

    private String ChiaveScelta() {
        int vista = tabellaRapporti.getSelectedRow();
        if (vista < 0) return null;
        int modello = tabellaRapporti.convertRowIndexToModel(vista);
        return modello >= 0 && modello < chiaviRighe.size() ? chiaviRighe.get(modello) : null;
    }

    private void AggiornaTotaleRapporti() {
        long scoperti = 0, coperti = 0;
        int visibili = tabellaRapporti.getRowCount();
        for (int i = 0; i < visibili; i++) {
            int m = tabellaRapporti.convertRowIndexToModel(i);
            if (modelloRapporti.getValueAt(m, 3) instanceof Long l) coperti += l;
            if (modelloRapporti.getValueAt(m, 4) instanceof Long l) scoperti += l;
        }
        int totale = modelloRapporti.getRowCount();
        totaleRapporti.setText((visibili == totale ? totale + (totale == 1 ? " rapporto" : " rapporti")
                : "Visibili " + visibili + " di " + totale + " rapporti") + ", giorni coperti " + coperti + ", giorni scoperti " + scoperti);
    }

    private void AggiornaTotaleEstratti() {
        int visibili = tabellaEstratti.getRowCount();
        int totale = modelloEstratti.getRowCount();
        totaleEstratti.setText(visibili == totale ? totale + (totale == 1 ? " estratto" : " estratti")
                : "Visibili " + visibili + " di " + totale + " estratti");
    }

    private void AzzeraFiltri() {
        cerca.setText("");
        Map<Integer, javax.swing.RowFilter<DefaultTableModel, Integer>> f = Tabelle.tableFilters.get(tabellaEstratti);
        if (f != null) f.clear();
        Tabelle.Tabelle_FiltroColonne(tabellaEstratti, cerca, popup);
        tabellaEstratti.getTableHeader().repaint();
        AggiornaTotaleEstratti();
    }

    /**
     * Righe alternate come le altre tabelle, numeri a destra e, nella colonna dello stato, il colore che dice a colpo d'occhio se il
     * rapporto è a posto. Un solo componente disegna tutte le colonne: allineamento e colore si reimpostano a ogni cella.
     */
    private static void Renderer(JTable t, int colonnaStato) {
        TableCellRenderer base = t.getDefaultRenderer(Object.class);
        TableCellRenderer celle = (tab, valore, sel, fuoco, riga, col) -> {
            Component c = base.getTableCellRendererComponent(tab, valore, sel, fuoco, riga, col);
            if (c instanceof JLabel l) {
                l.setHorizontalAlignment(valore instanceof Number ? SwingConstants.RIGHT : SwingConstants.LEADING);
                if (!sel) {
                    Color colore = tab.getForeground();
                    if (colonnaStato >= 0 && tab.convertColumnIndexToModel(col) == colonnaStato && valore != null) {
                        String s = valore.toString();
                        colore = s.equals(Principale_CoperturaRapporti.Stato.COPERTO.etichetta) ? Tabelle.verdeScuro
                                : s.equals(Principale_CoperturaRapporti.Stato.CON_LACUNE.etichetta) ? Tabelle.rosso : Tabelle.ambra;
                    }
                    l.setForeground(colore);
                }
            }
            return c;
        };
        t.setDefaultRenderer(Object.class, celle);
        t.setDefaultRenderer(Integer.class, celle);
        t.setDefaultRenderer(Long.class, celle);
    }

    // ------------------------------------------------------------------------------------------------ azioni

    private int IdScelto() {
        int vista = tabellaEstratti.getSelectedRow();
        if (vista < 0) return 0;
        return (Integer) modelloEstratti.getValueAt(tabellaEstratti.convertRowIndexToModel(vista), E_ID);
    }

    private void AggiungiEstratto() {
        JFileChooser fc = new JFileChooser(DatabaseH2.Pers_Opzioni_Leggi(OPZIONE_CARTELLA_FILE, ""));
        fc.setDialogTitle("Scegli l'estratto conto da conservare");
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File file = fc.getSelectedFile();
        DatabaseH2.Pers_Opzioni_Scrivi(OPZIONE_CARTELLA_FILE, file.getParent() == null ? "" : file.getParent());
        if (!file.isFile() || !GUI_Giustificativi_Pannello.ConfermaFileGrande(this, file)) return;
        String chiave = ChiaveScelta();
        String rapportoProposto = chiave == null ? "" : righeAnno.get(chiaviRighe.indexOf(chiave)).nome();
        String nome = file.getName();
        int punto = nome.lastIndexOf('.');
        String[] dati = GUI_Giustificativi_Pannello.ChiediDati(this, "Estratto conto", nome, punto > 0 ? nome.substring(0, punto) : nome,
                "", "", rapportoProposto, 0);
        if (dati == null) return;
        DocumentiFonte.Registrazione reg = DocumentiFonte.RegistraGiustificativo(file, dati[0], dati[1], dati[2], dati[3]);
        if (reg.Id <= 0) {
            Messaggi.WarningMessage("Copertura per rapporto", "Il file non si è potuto conservare.",
                    "Controlla che il file si possa leggere e riprova.<br>Se è lo stesso file di un'importazione, è già conservato come documento di origine e non si usa anche come estratto.", this);
            return;
        }
        Principale.GestioneDocumentaleDaAggiornare = true;
        Ricarica(Principale_CoperturaRapporti.Chiave(dati[3]));
    }

    private void ModificaEstratto() {
        int id = IdScelto();
        DocumentiFonte.Documento d = id <= 0 ? null : DocumentiFonte.Leggi(id);
        if (d == null) {
            Messaggi.InfoMessage("Copertura per rapporto", "Scegli prima un estratto nella tabella in basso.", this);
            return;
        }
        String[] dati = GUI_Giustificativi_Pannello.ChiediDati(this, "Rapporto e periodo", d.NomeOriginale, d.Descrizione, d.PeriodoDal,
                d.PeriodoAl, d.Rapporto, 0);
        if (dati == null) return;
        DocumentiFonte.ModificaDatiGiustificativo(d.Id, dati[0], dati[1], dati[2], dati[3]);
        Principale.GestioneDocumentaleDaAggiornare = true;
        Ricarica(ChiaveScelta());
    }

    private void ApriEstratto() {
        int id = IdScelto();
        if (id <= 0) {
            Messaggi.InfoMessage("Copertura per rapporto", "Scegli prima un estratto nella tabella in basso.", this);
            return;
        }
        Principale_DocumentiFonte.ApriDocumento(id, this);
    }

    // ------------------------------------------------------------------------------------------------ note

    /** Le note in fondo: che cosa è e che cosa non è questa vista. Ogni frase va a capo. */
    static String TestoNote() {
        return "È un controllo di completezza dei documenti, non una verifica del patrimonio.\n"
                + "Un conto chiuso prima dell'anno scelto compare con tutti i giorni scoperti: il programma non sa quando un conto si chiude.\n"
                + "Per l'anno in corso gli ultimi giorni mancano di solito perché l'estratto non è ancora uscito.\n"
                + "Contano solo i giustificativi a cui hai assegnato un rapporto e un periodo.\n"
                + "Le note e i documenti di importazione non contano.\n"
                + "Non entra in nessun calcolo né nell'archivio delle dichiarazioni.";
    }

    // ------------------------------------------------------------------------------------------------ prova

    /** Per le prove: le righe mostrate in alto, nell'ordine del modello. */
    List<Principale_CoperturaRapporti.Riga> RigheMostrate() {
        return righeAnno;
    }

    /** Per le prove: quanti estratti mostra la tabella in basso. */
    int EstrattiMostrati() {
        return tabellaEstratti.getRowCount();
    }

    /** Per le prove: sceglie l'anno come farebbe l'utente con la tendina. */
    void ImpostaAnno(int a) {
        anno.setSelectedItem(String.valueOf(a));
    }

    /** Per le prove: sceglie un rapporto (indice di vista) come con un clic, o nessuno con un numero negativo. */
    void ScegliRapporto(int vista) {
        if (vista < 0) tabellaRapporti.clearSelection();
        else tabellaRapporti.setRowSelectionInterval(vista, vista);
    }
}
