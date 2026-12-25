package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale_GiustificativiVista.*;
import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import com.giacenzecrypto.giacenze_crypto.Principale_RT_Vista.StatoAnno;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.io.File;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.ListSelectionModel;
import javax.swing.RowSorter;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

/**
 * La vista <i>Conti ed estratti</i> della scheda <i>Giustificativi acquisti</i> ({@link GUI_Giustificativi_Pannello}): per ogni conto che
 * l'utente ha indicato sugli estratti, quali giorni dell'anno hanno un estratto e quali no. A sinistra i conti con l'anno disegnato a mesi e
 * sotto i loro estratti, a destra il conto scelto con i periodi che mancano. Il calcolo è in {@link Principale_CoperturaRapporti}. Fino al
 * 24/12/2026 era una finestra a parte, <i>Copertura per rapporto</i>.
 *
 * <p>Gli estratti stanno nel registro dei documenti e si scrivono subito, senza passare dal Salva dei movimenti. Le due tabelle hanno i filtri
 * per colonna, quella degli estratti anche la ricerca.</p>
 */
final class GUI_CoperturaRapporti {

    private static final String OPZIONE_CARTELLA_FILE = "Copertura_CartellaFile";
    private static final int C_CONTO = 0, C_NASTRO = 1, C_GIORNI = 2, C_ESTRATTI = 3, C_STATO = 4;
    private static final int E_DOCUMENTO = 0, E_CONTO = 1, E_DAL = 2, E_AL = 3, E_ACQUISTI = 4, E_FILE = 5, E_ID = 6;
    /** Oltre questi conti la tabella in alto scorre, e lascia posto agli estratti. */
    private static final int CONTI_A_VISTA = 5;
    private static final int ALTEZZA_INTESTAZIONE = 30;

    private final JPanel pagina;
    private final Runnable dopoModifica;
    private final LocalDate oggi;

    private final DefaultTableModel modelloConti = Modello(new String[] {"Conto", "Giorni con un estratto", "Giorni coperti", "Estratti", "Stato"},
            Set.of(C_GIORNI, C_ESTRATTI));
    private final DefaultTableModel modelloEstratti = Modello(new String[] {"Estratto", "Conto", "Dal", "Al", "Acquisti", "File", "Id"},
            Set.of(E_ACQUISTI, E_ID));
    private final JTable conti = new JTable(modelloConti), estratti = new JTable(modelloEstratti);
    //Un sorter per tabella, per tutta la vita della tabella: il filtro per colonna di Tabelle si aggancia al primo che trova
    private final TableRowSorter<DefaultTableModel> ordineConti = new TableRowSorter<>(modelloConti), ordineEstratti = new TableRowSorter<>(modelloEstratti);
    private final JScrollPane scorriConti = new JScrollPane(conti), scorriEstratti = new JScrollPane(estratti);
    private final JLabel titoloEstratti = Testuale(Grande(" ", 1f)), notaEstratti = MascheraUI.EtichettaPiccola(" ");
    private final JTextField cerca = new JTextField(13);
    private final JToggleButton tutti = new JToggleButton("Tutti i conti");
    private JPanel vista;

    private final Pastiglia pastiglia = new Pastiglia();
    private final JLabel nome = Testuale(Grande(" ", 7f)), giorni = new JLabel(" ");
    private final JTextArea aiuto = GUI_Dashboard.TestoACapo("Scrivi su un estratto il conto a cui appartiene e i giorni che copre.\n"
            + "Qui vedi, mese per mese, quali giorni dell'anno hanno un estratto e quali no.");
    private final Striscia lacune = new Striscia(SezioniUI.Colore.ARANCIO);
    private final JButton aggiungi = SezioniUI.Bottone("Aggiungi un estratto", "Upload", null);
    private final JPanel dentroConto = Bordo(0, 0), dentroEstratto = Bordo(0, 0);
    private final JPanel schedaConto = Riquadro(dentroConto, 12), schedaEstratto = MascheraUI.Scheda("Estratto scelto", dentroEstratto, null);

    /** Le righe della tabella dei conti, nell'ordine del modello. */
    private List<Principale_CoperturaRapporti.Riga> righe = new ArrayList<>();
    private List<DocumentiFonte.Documento> documenti = List.of();
    private Map<Integer, Integer> usi = Map.of();
    private boolean riempimento;
    /** Il conto e l'estratto guardati per ultimi: dopo una modifica si riprende da lì. */
    private String ultimoConto;
    private int ultimoEstratto;
    private Tabelle_PopupSelezioneMultipla popup;

    /**
     * @param pagina la scheda che ospita la vista
     * @param dopoModifica che cosa rileggere quando un estratto è aggiunto o cambiato: anche lo stato degli acquisti dipende dal periodo
     */
    GUI_CoperturaRapporti(JPanel pagina, Runnable dopoModifica, LocalDate oggi) {
        this.pagina = pagina;
        this.dopoModifica = dopoModifica;
        this.oggi = oggi;
        PreparaTabelle();
        Costruisci();
    }

    private static DefaultTableModel Modello(String[] colonne, Set<Integer> numeri) {
        return new DefaultTableModel(colonne, 0) {
            @Override
            public boolean isCellEditable(int riga, int colonna) {
                return false;
            }

            @Override
            public Class<?> getColumnClass(int colonna) {
                return numeri.contains(colonna) ? Integer.class : Object.class;
            }
        };
    }

    /** I conti e i loro estratti. */
    JPanel Vista() {
        return vista;
    }

    /** Le schede della colonna di destra. */
    JComponent[] Schede() {
        JTextArea note = GUI_Dashboard.TestoACapo(TestoNote());
        note.setVisible(false);
        JButton mostra = SezioniUI.Leggero("Mostra", "Info", "Che cosa dice e che cosa non dice questa vista", () -> { });
        JPanel daSapere = MascheraUI.Scheda("Da sapere", note, mostra);
        mostra.addActionListener(e -> {
            note.setVisible(!note.isVisible());
            mostra.setText(note.isVisible() ? "Nascondi" : "Mostra");
            pagina.revalidate();
        });
        return new JComponent[] {schedaConto, schedaEstratto, daSapere};
    }

    // ------------------------------------------------------------------------------------------------ costruzione

    private void PreparaTabelle() {
        conti.setRowSorter(ordineConti);
        conti.putClientProperty("ColonneSenzaSomma", Set.of(C_CONTO, C_NASTRO, C_GIORNI, C_ESTRATTI, C_STATO));
        Prepara(conti);
        conti.setRowHeight(Math.max(36, conti.getRowHeight() + 8));
        Colonna(conti, C_CONTO, "Conto", 88, 170, new Cella(Colonne.TESTO));
        NastroCopertura nastro = new NastroCopertura();
        JPanel cella = Bordo(0, 0);
        cella.setOpaque(true);
        cella.setBorder(BorderFactory.createEmptyBorder(3, 8, 5, 8));
        cella.add(nastro, BorderLayout.CENTER);
        Colonna(conti, C_NASTRO, "Giorni con un estratto", 110, 380, (t, valore, scelta, fuoco, r, k) -> {
            cella.setBackground(scelta ? Tabelle.SfondoSelezione(r) : SfondoRiga(r));
            nastro.Di(righe.get(t.convertRowIndexToModel(r)), scelta ? t.getSelectionForeground() : null);
            String testo = String.valueOf(valore);
            cella.setToolTipText(testo.isEmpty() ? "Ogni giorno ha un estratto" : Suggerimento("Mancano: " + FunzioniDate.DataItaliana(testo)));
            return cella;
        });
        Colonna(conti, C_GIORNI, "Giorni coperti", 84, 110, new Cella(Colonne.QUANTITA) {
            @Override
            String Testo(JTable t, Object valore, int r) {
                return righe.get(r).giorniCoperti() + " su " + righe.get(r).giorniAttesi();
            }
        });
        Colonna(conti, C_ESTRATTI, "Estratti", 54, 72, new Cella(Colonne.QUANTITA));
        Colonna(conti, C_STATO, "Stato", 104, 128, new ColonnaPastiglie() {
            @Override
            StatoAnno Stato(JTable t, int r) {
                return Conto(righe.get(r));
            }
        });
        SegueLarghezza(conti, scorriConti, ALTEZZA_INTESTAZIONE);
        Tabelle.TooltipHeaderColonne(conti, "Il conto, come lo hai scritto sull'estratto", "L'anno mese per mese: i tratti rigati non hanno un estratto",
                "Giorni con almeno un estratto, sui giorni dell'anno (fino a oggi per l'anno in corso)", "Quanti estratti hanno un periodo che tocca l'anno",
                "Coperto, con lacune, senza estratti nell'anno");
        conti.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || riempimento) return;
            ultimoConto = ChiaveScelta();
            //chi sceglie un conto vuole vedere i suoi estratti
            tutti.setSelected(false);
            RiempiEstratti();
            MostraConto();
        });

        estratti.setRowSorter(ordineEstratti);
        estratti.putClientProperty("ColonneSenzaSomma", Set.of(E_DOCUMENTO, E_CONTO, E_DAL, E_AL, E_ACQUISTI, E_FILE, E_ID));
        estratti.putClientProperty(Tabelle.PROP_COLONNE_RICERCA, new int[] {E_DOCUMENTO, E_CONTO, E_DAL, E_AL, E_FILE});
        Prepara(estratti);
        Colonna(estratti, E_DOCUMENTO, "Estratto", 130, 320, new Cella(Colonne.TESTO));
        Colonna(estratti, E_CONTO, "Conto", 60, 140, new Cella(Colonne.TESTO));
        Colonna(estratti, E_DAL, "Dal", 80, 90, new Cella(Colonne.TESTO));
        Colonna(estratti, E_AL, "Al", 80, 90, new Cella(Colonne.TESTO));
        Colonna(estratti, E_ACQUISTI, "Acquisti", 58, 72, new Cella(Colonne.QUANTITA));
        Colonna(estratti, E_FILE, "File", 50, 200, new Cella(Colonne.TESTO));
        Nascondi(estratti, E_ID);
        SegueLarghezza(estratti, scorriEstratti, ALTEZZA_INTESTAZIONE);
        Tabelle.TooltipHeaderColonne(estratti, "La descrizione che hai scritto, o il nome del file", "Il conto a cui appartiene", "Primo giorno coperto",
                "Ultimo giorno coperto", "Quanti acquisti hanno questo documento", "Il nome che aveva il file", null);
        estratti.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || riempimento) return;
            ultimoEstratto = IdScelto();
            MostraEstratto();
        });
        estratti.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e) && IdScelto() > 0) Principale_DocumentiFonte.ApriDocumento(IdScelto(), Finestra());
            }
        });
    }

    private static void Prepara(JTable t) {
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        Tabelle.Tabelle_InizializzaHeader(t);
        Tabelle.ColoraTabellaSemplice(t);
        PreparaElenco(t, ALTEZZA_INTESTAZIONE);
    }

    private void Costruisci() {
        Principale_GiacenzeaData_Maschera.StilePillola(tutti);
        tutti.setPreferredSize(new Dimension(tutti.getPreferredSize().width, 30));
        tutti.setToolTipText("Mostra gli estratti di tutti i conti, anche quelli su cui non hai scritto il conto");
        tutti.addActionListener(e -> RiempiEstratti());
        cerca.putClientProperty("JTextField.placeholderText", "Cerca un estratto");
        cerca.putClientProperty("JTextField.showClearButton", true);
        cerca.setToolTipText("Mostra solo gli estratti che contengono il testo");
        cerca.setPreferredSize(new Dimension(cerca.getPreferredSize().width, 30));
        cerca.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                Filtra(estratti, cerca);
            }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                Filtra(estratti, cerca);
            }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                Filtra(estratti, cerca);
            }
        });
        JPanel titolo = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        titolo.setOpaque(false);
        titolo.setBorder(BorderFactory.createEmptyBorder(0, -8, 0, 0));
        titolo.add(titoloEstratti);
        titolo.add(notaEstratti);
        JPanel sotto = Bordo(0, 6);
        sotto.add(new DueEstremi(titolo, Fila(6, cerca, tutti)), BorderLayout.NORTH);
        sotto.add(scorriEstratti, BorderLayout.CENTER);
        vista = Bordo(0, 12);
        vista.add(scorriConti, BorderLayout.NORTH);
        vista.add(sotto, BorderLayout.CENTER);

        aiuto.setForeground(MascheraUI.ColoreSecondario());
        Primario(aggiungi, "Aggiungi un estratto", "Upload", "Conserva un estratto conto e lo assegna a un conto, senza collegarlo ad acquisti");
        aggiungi.addActionListener(e -> AggiungiEstratto());
    }

    // ------------------------------------------------------------------------------------------------ riempimento

    /** Rilegge la vista per l'anno, tenendo il conto e l'estratto scelti se ci sono ancora. */
    void Riempi(int anno, List<DocumentiFonte.Documento> tuttiIDocumenti, Map<Integer, Integer> usiPerDocumento) {
        documenti = tuttiIDocumenti;
        usi = usiPerDocumento;
        List<Principale_CoperturaRapporti.Riga> nuove = Principale_CoperturaRapporti.Calcola(anno, documenti, oggi);
        riempimento = true;
        try {
            Riempi(ordineConti, modelloConti, () -> {
                righe = nuove;
                for (Principale_CoperturaRapporti.Riga r : righe) {
                    modelloConti.addRow(new Object[] {r.nome(), r.testoLacune(), (int) r.giorniCoperti(), r.estrattiNellAnno(), Conto(r).testo()});
                }
            });
            ColonnaDi(conti, C_NASTRO).setHeaderValue("Giorni con un estratto nel " + anno);
            Filtra(conti, null);
            int scelta = -1;
            for (int i = 0; i < conti.getRowCount(); i++) {
                Principale_CoperturaRapporti.Riga r = righe.get(conti.convertRowIndexToModel(i));
                if (Principale_CoperturaRapporti.Chiave(r.nome()).equals(ultimoConto)) {
                    scelta = i;
                    break;
                }
                //il primo con qualcosa che manca
                if (scelta < 0 && r.stato() != Principale_CoperturaRapporti.Stato.COPERTO) scelta = i;
            }
            if (scelta < 0 && conti.getRowCount() > 0) scelta = 0;
            if (scelta >= 0) conti.setRowSelectionInterval(scelta, scelta);
            else conti.clearSelection();
        } finally {
            riempimento = false;
        }
        int alte = ALTEZZA_INTESTAZIONE + Math.max(1, Math.min(CONTI_A_VISTA, righe.size())) * conti.getRowHeight() + 3;
        scorriConti.setPreferredSize(new Dimension(100, alte));
        scorriConti.setMinimumSize(new Dimension(100, Math.min(alte, ALTEZZA_INTESTAZIONE + 2 * conti.getRowHeight())));
        AdattaScorrimento(conti, scorriConti, ALTEZZA_INTESTAZIONE);
        RiempiEstratti();
        MostraConto();
    }

    /** Senza ordinamento e senza filtro mentre si riempie: con il sorter attivo ogni riga aggiunta rifarebbe l'ordine di tutte. */
    static void Riempi(TableRowSorter<DefaultTableModel> sorter, DefaultTableModel modello, Runnable righe) {
        List<? extends RowSorter.SortKey> ordine = new ArrayList<>(sorter.getSortKeys());
        sorter.setRowFilter(null);
        sorter.setSortKeys(null);
        Tabelle.Funzioni_PulisciTabella(modello);
        righe.run();
        sorter.setSortKeys(ordine);
    }

    /** Applica ricerca e filtri per colonna. Il popup dei filtri vuole una finestra: si crea quando la scheda è già in una. */
    private void Filtra(JTable t, JTextField ricerca) {
        if (popup == null && Finestra() != null) popup = new Tabelle_PopupSelezioneMultipla(Finestra());
        Filtra(t, ricerca, popup);
    }

    @SuppressWarnings("unchecked")
    static void Filtra(JTable t, JTextField ricerca, Tabelle_PopupSelezioneMultipla popup) {
        if (popup != null) Tabelle.Tabelle_FiltroColonne(t, ricerca, popup);
        else Tabelle.Tabelle_applyCombinedFilter(t, (TableRowSorter<DefaultTableModel>) t.getRowSorter(), ricerca == null ? "" : ricerca.getText());
    }

    private void RiempiEstratti() {
        String chiave = tutti.isSelected() ? null : ChiaveScelta();
        //Due scritture dello stesso conto si mostrano con il nome della tabella in alto, così non sembrano due conti
        Map<String, String> nomi = Principale_CoperturaRapporti.Rapporti(documenti);
        int[] conta = new int[2];
        riempimento = true;
        try {
            Riempi(ordineEstratti, modelloEstratti, () -> {
                for (DocumentiFonte.Documento d : Principale_CoperturaRapporti.Estratti(documenti).reversed()) {
                    String k = Principale_CoperturaRapporti.Chiave(d.Rapporto);
                    if (chiave != null && !k.equals(chiave)) continue;
                    conta[0]++;
                    if (k.isEmpty()) conta[1]++;
                    modelloEstratti.addRow(new Object[] {Principale_Giustificativi.Etichetta(d), nomi.getOrDefault(k, ""), d.PeriodoDal, d.PeriodoAl,
                        usi.getOrDefault(d.Id, 0), d.NomeOriginale, d.Id});
                }
            });
            Filtra(estratti, cerca);
            for (int i = 0; i < estratti.getRowCount(); i++) {
                if (modelloEstratti.getValueAt(estratti.convertRowIndexToModel(i), E_ID).equals(ultimoEstratto)) estratti.setRowSelectionInterval(i, i);
            }
        } finally {
            riempimento = false;
        }
        if (chiave == null) Colonna(estratti, E_CONTO, "Conto", 60, 140, null);
        else Nascondi(estratti, E_CONTO);
        titoloEstratti.setText(chiave == null ? "Tutti gli estratti" : nomi.get(chiave));
        notaEstratti.setText(Quanti(conta[0], "estratto", "estratti") + ", di tutti gli anni"
                + (conta[1] > 0 ? ", " + conta[1] + " senza conto" : ""));
        tutti.setVisible(!righe.isEmpty());
        AdattaScorrimento(estratti, scorriEstratti, ALTEZZA_INTESTAZIONE);
        MostraEstratto();
    }

    private Principale_CoperturaRapporti.Riga ContoScelto() {
        int r = conti.getSelectedRow();
        return r < 0 ? null : righe.get(conti.convertRowIndexToModel(r));
    }

    private String ChiaveScelta() {
        Principale_CoperturaRapporti.Riga r = ContoScelto();
        return r == null ? null : Principale_CoperturaRapporti.Chiave(r.nome());
    }

    private int IdScelto() {
        int r = estratti.getSelectedRow();
        return r < 0 ? 0 : (Integer) modelloEstratti.getValueAt(estratti.convertRowIndexToModel(r), E_ID);
    }

    // ------------------------------------------------------------------------------------------------ schede di destra

    private void MostraConto() {
        Principale_CoperturaRapporti.Riga r = ContoScelto();
        dentroConto.removeAll();
        if (r == null) {
            nome.setText("Nessun conto indicato");
            nome.setToolTipText(null);
            dentroConto.add(MascheraUI.Colonna(8, nome, aiuto, aggiungi));
        } else {
            StatoAnno s = Conto(r);
            pastiglia.Di(s.testo(), s.colore().Da());
            nome.setText(r.nome());
            nome.setToolTipText(Suggerimento(r.nome()));
            giorni.setText(GiorniCoperti(r, oggi));
            String[] t = TestoLacune(r);
            lacune.Mostra(t[0], t[1]);
            List<JComponent> l = new ArrayList<>(List.of(SezioniUI.Fila(FlowLayout.LEFT, 0, pastiglia), nome, giorni));
            if (!t[0].isEmpty()) l.add(lacune);
            l.add(aggiungi);
            dentroConto.add(MascheraUI.Colonna(8, l.toArray(JComponent[]::new)));
        }
        pagina.revalidate();
        pagina.repaint();
    }

    private void MostraEstratto() {
        int id = IdScelto();
        DocumentiFonte.Documento d = documenti.stream().filter(x -> x.Id == id).findFirst().orElse(null);
        schedaEstratto.setVisible(d != null);
        dentroEstratto.removeAll();
        if (d != null) {
            dentroEstratto.add(GUI_Giustificativi_Pannello.VoceDocumento(d, TestoUsi(usi.getOrDefault(d.Id, 0)),
                    SezioniUI.Leggero("Apri", "Documento", "Apre l'estratto con l'applicazione del sistema", () -> Principale_DocumentiFonte.ApriDocumento(d.Id, Finestra())),
                    SezioniUI.Leggero("Modifica", "Modifica", "Cambia conto, periodo e descrizione dell'estratto", () -> Modifica(d))));
        }
        pagina.revalidate();
        pagina.repaint();
    }

    // ------------------------------------------------------------------------------------------------ azioni

    private Window Finestra() {
        return SwingUtilities.getWindowAncestor(pagina);
    }

    private void AggiungiEstratto() {
        JFileChooser fc = new JFileChooser(DatabaseH2.Pers_Opzioni_Leggi(OPZIONE_CARTELLA_FILE, ""));
        fc.setDialogTitle("Scegli l'estratto conto da conservare");
        if (fc.showOpenDialog(Finestra()) != JFileChooser.APPROVE_OPTION) return;
        File file = fc.getSelectedFile();
        DatabaseH2.Pers_Opzioni_Scrivi(OPZIONE_CARTELLA_FILE, file.getParent() == null ? "" : file.getParent());
        if (!file.isFile() || !GUI_Giustificativi_Pannello.ConfermaFileGrande(Finestra(), file)) return;
        Principale_CoperturaRapporti.Riga r = ContoScelto();
        String[] dati = GUI_Giustificativi_Pannello.ChiediDati(Finestra(), "Estratto conto", file.getName(),
                GUI_Giustificativi_Pannello.nomeSenzaEstensione(file.getName()), "", "", r == null ? "" : r.nome(), 0, true);
        if (dati == null) return;
        DocumentiFonte.Registrazione reg = DocumentiFonte.RegistraGiustificativo(file, dati[0], dati[1], dati[2], dati[3]);
        if (reg.Id <= 0) {
            Messaggi.WarningMessage("Conti ed estratti", "Il file non si è potuto conservare.",
                    "Controlla che il file si possa leggere e riprova.<br>Se è lo stesso file di un'importazione, è già conservato come documento di origine e non si usa anche come estratto.", Finestra());
            return;
        }
        Cambiato(reg.Id, dati[3]);
    }

    private void Modifica(DocumentiFonte.Documento d) {
        String[] dati = GUI_Giustificativi_Pannello.ChiediDati(Finestra(), "Conto e periodo", d.NomeOriginale, d.Descrizione, d.PeriodoDal,
                d.PeriodoAl, d.Rapporto, 0, false);
        if (dati == null) return;
        DocumentiFonte.ModificaDatiGiustificativo(d.Id, dati[0], dati[1], dati[2], dati[3]);
        Cambiato(d.Id, dati[3]);
    }

    /** Dopo una modifica si guarda il conto e l'estratto appena toccati. */
    private void Cambiato(int id, String conto) {
        ultimoEstratto = id;
        String chiave = Principale_CoperturaRapporti.Chiave(conto);
        if (!chiave.isEmpty()) ultimoConto = chiave;
        dopoModifica.run();
    }

    // ------------------------------------------------------------------------------------------------ note

    /** Che cosa è e che cosa non è questa vista. Ogni frase va a capo. */
    static String TestoNote() {
        return "È un controllo di completezza dei documenti, non una verifica del patrimonio.\n"
                + "Il periodo di un estratto è quello che hai scritto tu: il programma non lo ricava dai movimenti.\n"
                + "Un conto chiuso prima dell'anno scelto compare con tutti i giorni scoperti: il programma non sa quando un conto si chiude.\n"
                + "Per l'anno in corso gli ultimi giorni mancano di solito perché l'estratto non è ancora uscito.\n"
                + "Contano solo i giustificativi su cui hai scritto un conto e un periodo.\n"
                + "Le note e i documenti di importazione non contano.\n"
                + "Non entra in nessun calcolo né nell'archivio delle dichiarazioni.";
    }

    // ------------------------------------------------------------------------------------------------ prova

    /** Per le prove: le righe dei conti, nell'ordine del modello. */
    List<Principale_CoperturaRapporti.Riga> RigheMostrate() {
        return righe;
    }

    /** Per le prove: quanti estratti mostra la tabella in basso. */
    int EstrattiMostrati() {
        return estratti.getRowCount();
    }

    /** Per le prove: sceglie un conto (indice di vista) come con un clic. */
    void ScegliConto(int riga) {
        conti.setRowSelectionInterval(riga, riga);
    }

    /** Per le prove: le due tabelle, da rilasciare alla fine di un test. */
    Component[] TabelleDaRilasciare() {
        return new Component[] {conti, estratti};
    }
}
