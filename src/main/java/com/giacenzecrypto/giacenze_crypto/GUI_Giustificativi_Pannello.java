package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Window;
import java.io.File;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.DefaultTableModel;

/**
 * Scheda «Giustificativi acquisti» di Dichiarazioni (16/12/2026), scritta a mano: gli acquisti da giustificare (la regola del
 * Capitale investito della Dashboard), con i documenti che li dimostrano. Un documento si collega a una o più righe scelte, quindi
 * un estratto conto annuale può coprire tutti i bonifici dell'anno. La logica è in {@link Principale_Giustificativi}.
 *
 * <p>I collegamenti restano in memoria fino a Salva come ogni modifica ai movimenti: il pannello avvisa chi lo ospita con
 * {@code DopoModifica}, che rende salvabile la mappa. Si rilegge ogni volta che diventa visibile, perché i movimenti si caricano
 * dopo il costruttore.
 */
public class GUI_Giustificativi_Pannello extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final String TUTTI_ANNI = "Tutti gli anni";
    private static final String TUTTI_STATI = "Tutti";
    private static final String DA_GIUSTIFICARE = "Da giustificare";
    private static final String OPZIONE_CARTELLA_FILE = "Giustificativi_CartellaFile";
    private static final String OPZIONE_CARTELLA_FASCICOLO = "Giustificativi_CartellaFascicolo";
    /** Oltre questa dimensione si chiede conferma: i documenti stanno in ogni backup. */
    static final long DIMENSIONE_AVVISO = 20L * 1024 * 1024;

    private static final int COLONNA_IMPORTO = 3;
    private static final int COLONNA_ID = 6;

    private final Runnable DopoModifica;
    private final JComboBox<String> Anno = new JComboBox<>();
    private final JComboBox<String> Stato = new JComboBox<>(new String[]{TUTTI_STATI, DA_GIUSTIFICARE,
        Principale_Giustificativi.Stato.COPERTO.testo, Principale_Giustificativi.Stato.FUORI_PERIODO.testo,
        Principale_Giustificativi.Stato.NON_RICHIESTO.testo, Principale_Giustificativi.Stato.NON_COPERTO.testo});
    private final JLabel Riepilogo = new JLabel(" ");
    private final DefaultTableModel Modello;
    private final JTable Tabella;
    /** Le righe mostrate, nello stesso ordine del modello (la riga i del modello è la i di questa lista). */
    private List<Principale_Giustificativi.Riga> Visibili = new ArrayList<>();
    private List<Principale_Giustificativi.Riga> Tutte = new ArrayList<>();
    private boolean InRiempimento;

    /** @param DopoModifica cosa fare dopo un collegamento o uno scollegamento: rendere salvabili i movimenti */
    public GUI_Giustificativi_Pannello(Runnable DopoModifica) {
        this.DopoModifica = DopoModifica;
        setLayout(new BorderLayout(0, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        javax.swing.JTextArea Testo = GUI_Dashboard.TestoACapo("Gli acquisti di cripto da giustificare: i depositi FIAT e gli acquisti diretti con carta o contanti."
                + "\nSono gli stessi movimenti del Capitale investito della Dashboard, senza i giroconti fra propri wallet."
                + "\nIl bonifico della banca corrisponde al deposito sull'exchange, quindi il giustificativo si allega al deposito."
                + "\nUn documento si può collegare a più acquisti: un estratto conto annuale copre tutti i bonifici dell'anno."
                + "\nSe un deposito non arriva da una banca, per esempio una vendita su un altro exchange, si scrive una nota."
                + "\nI collegamenti diventano definitivi con Salva nella scheda Transazioni Crypto."
                + "\nI documenti restano nei backup così come sono: un estratto conto contiene anche le altre operazioni del conto.");
        JPanel Filtri = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        Filtri.add(new JLabel("Anno:"));
        Filtri.add(Anno);
        Filtri.add(new JLabel("Stato:"));
        Filtri.add(Stato);
        JButton Aggiorna = Bottone("Aggiorna", "Aggiorna", "Rilegge gli acquisti dai movimenti");
        Filtri.add(Aggiorna);
        JButton SelezionaNonCoperti = Bottone("Seleziona i non coperti", "SelezionaTutto",
                "Seleziona tutti gli acquisti mostrati che non hanno né un giustificativo né una nota");
        Filtri.add(SelezionaNonCoperti);
        JButton Guida = Bottone("Guida", "Libro", "Apre il manuale dei giustificativi di spesa");
        Filtri.add(Guida);
        JPanel Nord = new JPanel(new BorderLayout(0, 6));
        Nord.add(Testo, BorderLayout.NORTH);
        Nord.add(Filtri, BorderLayout.CENTER);
        Nord.add(Riepilogo, BorderLayout.SOUTH);
        add(Nord, BorderLayout.NORTH);

        Modello = new DefaultTableModel(new String[]{"Data", "Wallet", "Tipo", "Importo €", "Stato", "Documenti", "ID"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }

            @Override
            public Class<?> getColumnClass(int c) {
                return c == COLONNA_IMPORTO ? BigDecimal.class : String.class;
            }
        };
        Tabella = new JTable(Modello);
        Tabella.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        Tabella.setAutoCreateRowSorter(true);
        Tabelle.Tabelle_InizializzaHeader(Tabella);
        Tabelle.ColoraTabellaSemplice(Tabella);
        //L'importo è un BigDecimal (si ordina per valore): ColoraTabellaSemplice colora solo Object, Double e Integer, e il renderer
        //di default dei numeri lascerebbe la colonna fuori dal motivo a righe. Si usa una copia dedicata del suo renderer, presa da
        //una tabella d'appoggio, perché l'allineamento a destra non deve passare alle altre colonne (il renderer è uno per classe)
        JTable Appoggio = new JTable();
        Tabelle.ColoraTabellaSemplice(Appoggio);
        TableCellRenderer RendererRighe = Appoggio.getDefaultRenderer(Object.class);
        Tabella.setDefaultRenderer(BigDecimal.class, (t, v, selezionata, fuoco, riga, colonna) -> {
            Component c = RendererRighe.getTableCellRendererComponent(t,
                    v instanceof BigDecimal b ? b.setScale(2, RoundingMode.HALF_UP).toPlainString() : "", selezionata, fuoco, riga, colonna);
            if (c instanceof JLabel etichetta) etichetta.setHorizontalAlignment(JLabel.RIGHT);
            return c;
        });
        Tabella.removeColumn(Tabella.getColumnModel().getColumn(COLONNA_ID));
        int[] Larghezze = {90, 120, 110, 90, 150, 480};
        for (int i = 0; i < Larghezze.length; i++) Tabella.getColumnModel().getColumn(i).setPreferredWidth(Larghezze[i]);
        Tabelle.TooltipHeaderColonne(Tabella, "Giorno del movimento", "Exchange o wallet su cui è arrivato il deposito o l'acquisto",
                "Deposito FIAT o acquisto diretto con carta o contanti", "Valore in euro del movimento",
                "Coperto da un giustificativo, coperto ma con la data fuori dal periodo del documento, non richiesto (nota) o non coperto",
                "Giustificativi e note collegati al movimento", null);
        Tabella.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseReleased(java.awt.event.MouseEvent evt) {
                Principale.ApriMenuMovimenti(Tabella, evt, COLONNA_ID, Funzioni.ProfiloMenuMovimenti.COMPLETO,
                        GUI_Giustificativi_Pannello.this::Ricarica);
            }
        });
        add(new JScrollPane(Tabella), BorderLayout.CENTER);

        JPanel Azioni = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        JButton AllegaFile = Bottone("Allega un file", "Upload", "Conserva un file (estratto conto, ricevuta) e lo collega agli acquisti selezionati");
        JButton Collega = Bottone("Collega un documento già archiviato", "Catena", "Collega agli acquisti selezionati un giustificativo o una nota già archiviati");
        JButton Nota = Bottone("Non richiede giustificativo", "Modifica", "Scrive una nota al posto del giustificativo, per esempio la provenienza dei fondi");
        JButton Scollega = Bottone("Scollega", "Cestino", "Toglie un documento dagli acquisti selezionati, il documento e i movimenti restano");
        JButton Apri = Bottone("Apri il documento", "Documento", "Apre un documento collegato all'acquisto selezionato");
        JButton Dati = Bottone("Periodo e descrizione", "Dettagli", "Modifica descrizione e periodo coperto di un documento collegato");
        JButton Fascicolo = Bottone("Fascicolo dell'anno", "Condividi", "Scrive in una cartella l'elenco degli acquisti dell'anno e i documenti collegati");
        JButton Copertura = Bottone("Copertura per rapporto", "Tabella", "Mostra, per ogni conto, quali giorni dell'anno hanno un estratto e quali no");
        for (JButton b : new JButton[]{AllegaFile, Collega, Nota, Scollega, Apri, Dati, Fascicolo, Copertura}) Azioni.add(b);
        add(Azioni, BorderLayout.SOUTH);

        Aggiorna.addActionListener(e -> Ricarica());
        SelezionaNonCoperti.addActionListener(e -> SelezionaNonCoperti());
        Guida.addActionListener(e -> DocumentiAiuto.Apri(DocumentiAiuto.GIUSTIFICATIVI, "giustificativi-acquisti"));
        AllegaFile.addActionListener(e -> AllegaFile());
        Collega.addActionListener(e -> CollegaArchiviato());
        Nota.addActionListener(e -> ScriviNota());
        Scollega.addActionListener(e -> Scollega());
        Apri.addActionListener(e -> Apri());
        Dati.addActionListener(e -> ModificaDati());
        Fascicolo.addActionListener(e -> Fascicolo());
        Copertura.addActionListener(e -> {
            GUI_CoperturaRapporti.Mostra(Proprietario());
            Ricarica();
        });
        Anno.addActionListener(e -> {
            if (!InRiempimento) Riempi();
        });
        Stato.addActionListener(e -> {
            if (!InRiempimento) Riempi();
        });
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) Ricarica();
        });
        //Il pannello nasce dopo initComponents: le icone nere vanno adattate al tema qui (Icone è idempotente)
        Icone.AdattaIconeAlTema(this);
    }

    private static JButton Bottone(String Testo, String Icona, String Suggerimento) {
        JButton b = new JButton(Testo);
        Icone.Imposta(b, Icona);
        b.setToolTipText(Suggerimento);
        return b;
    }

    /** @return quante righe mostra la tabella adesso, dopo i filtri di anno e di stato */
    int RigheMostrate() {
        return Visibili.size();
    }

    /** @return lo sfondo con cui è disegnata una cella (indici di vista): serve a controllare che tutte le colonne seguano le righe alternate */
    java.awt.Color SfondoCella(int Riga, int Colonna) {
        return Tabella.prepareRenderer(Tabella.getCellRenderer(Riga, Colonna), Riga, Colonna).getBackground();
    }

    /** Sceglie l'anno e lo stato da mostrare, come farebbe l'utente con le due tendine. */
    void ImpostaFiltri(String AnnoScelto, String StatoScelto) {
        Anno.setSelectedItem(AnnoScelto);
        Stato.setSelectedItem(StatoScelto);
    }

    private Window Proprietario() {
        return SwingUtilities.getWindowAncestor(this);
    }

    //=====================================================================================================
    //=== RIEMPIMENTO
    //=====================================================================================================
    /** Rilegge gli acquisti dai movimenti e riempie la tabella, tenendo anno e stato scelti se ci sono ancora. */
    public final void Ricarica() {
        Tutte = Principale_Giustificativi.Righe();
        InRiempimento = true;
        Object scelto = Anno.getSelectedItem();
        Anno.removeAllItems();
        Anno.addItem(TUTTI_ANNI);
        List<String> anni = Principale_Giustificativi.Anni(Tutte);
        for (String a : anni) Anno.addItem(a);
        Anno.setSelectedItem(scelto != null && (anni.contains(scelto.toString()) || TUTTI_ANNI.equals(scelto)) ? scelto : TUTTI_ANNI);
        InRiempimento = false;
        Riempi();
    }

    private boolean Passa(Principale_Giustificativi.Riga r) {
        Object a = Anno.getSelectedItem();
        if (a != null && !TUTTI_ANNI.equals(a) && !r.giorno().startsWith(a.toString())) return false;
        String s = String.valueOf(Stato.getSelectedItem());
        if (TUTTI_STATI.equals(s)) return true;
        if (DA_GIUSTIFICARE.equals(s)) {
            return r.stato() == Principale_Giustificativi.Stato.NON_COPERTO || r.stato() == Principale_Giustificativi.Stato.FUORI_PERIODO;
        }
        return r.stato().testo.equals(s);
    }

    private void Riempi() {
        InRiempimento = true;
        Modello.setRowCount(0);
        Visibili = new ArrayList<>();
        for (Principale_Giustificativi.Riga r : Tutte) {
            if (!Passa(r)) continue;
            Visibili.add(r);
            Modello.addRow(new Object[]{r.giorno(), r.wallet(), r.tipo(), r.importo(), r.stato().testo, r.nomiDocumenti(), r.id()});
        }
        InRiempimento = false;
        Principale_Giustificativi.Totali t = Principale_Giustificativi.Somma(Visibili);
        StringBuilder sb = new StringBuilder("<html>").append(t.movimenti()).append(t.movimenti() == 1 ? " acquisto" : " acquisti")
                .append(" per <b>").append(E(t.euro())).append(" €</b>, coperti ").append(t.coperti() + t.fuoriPeriodo())
                .append(" (").append(E(t.euroCoperti())).append(" €)");
        if (t.nonRichiesti() > 0) sb.append(", non richiesti ").append(t.nonRichiesti());
        if (t.fuoriPeriodo() > 0) sb.append(", <font color='#c0392b'>").append(t.fuoriPeriodo()).append(" con la data fuori dal periodo del documento</font>");
        if (t.nonCoperti() > 0) {
            sb.append(", <font color='#c0392b'>non coperti ").append(t.nonCoperti()).append(" (").append(E(t.euroNonCoperti())).append(" €)</font>");
        }
        Riepilogo.setText(sb.append("</html>").toString());
    }

    private void SelezionaNonCoperti() {
        Tabella.clearSelection();
        for (int i = 0; i < Visibili.size(); i++) {
            if (Visibili.get(i).stato() == Principale_Giustificativi.Stato.NON_COPERTO) {
                int v = Tabella.convertRowIndexToView(i);
                if (v >= 0) Tabella.addRowSelectionInterval(v, v);
            }
        }
    }

    /** Le righe selezionate, nell'ordine della tabella. */
    private List<Principale_Giustificativi.Riga> Selezionate() {
        List<Principale_Giustificativi.Riga> sel = new ArrayList<>();
        for (int v : Tabella.getSelectedRows()) {
            int m = Tabella.convertRowIndexToModel(v);
            if (m >= 0 && m < Visibili.size()) sel.add(Visibili.get(m));
        }
        return sel;
    }

    /** Le righe selezionate, o {@code null} dopo aver detto all'utente di sceglierne. */
    private List<Principale_Giustificativi.Riga> SelezionateORichiedi() {
        List<Principale_Giustificativi.Riga> sel = Selezionate();
        if (sel.isEmpty()) {
            Messaggi.InfoMessage("Giustificativi di spesa", "Seleziona prima uno o più acquisti nella tabella.", Proprietario());
            return null;
        }
        return sel;
    }

    private void Modificato(String Titolo, String Messaggio) {
        DopoModifica.run();
        Ricarica();
        Messaggi.SuccessMessage(Titolo, Messaggio, Proprietario());
    }

    //=====================================================================================================
    //=== AZIONI
    //=====================================================================================================
    private void AllegaFile() {
        List<Principale_Giustificativi.Riga> sel = SelezionateORichiedi();
        if (sel == null) return;
        JFileChooser fc = new JFileChooser(DatabaseH2.Pers_Opzioni_Leggi(OPZIONE_CARTELLA_FILE, ""));
        fc.setDialogTitle("Scegli il giustificativo da collegare");
        if (fc.showOpenDialog(Proprietario()) != JFileChooser.APPROVE_OPTION) return;
        File file = fc.getSelectedFile();
        DatabaseH2.Pers_Opzioni_Scrivi(OPZIONE_CARTELLA_FILE, file.getParent() == null ? "" : file.getParent());
        if (!file.isFile()) return;
        if (!ConfermaFileGrande(Proprietario(), file)) return;
        String[] periodo = Principale_Giustificativi.PeriodoProposto(sel);
        String[] dati = ChiediDati(Proprietario(), "Giustificativo di spesa", file.getName(), nomeSenzaEstensione(file.getName()),
                periodo[0], periodo[1], "", sel.size());
        if (dati == null) return;
        DocumentiFonte.Registrazione reg = DocumentiFonte.RegistraGiustificativo(file, dati[0], dati[1], dati[2], dati[3]);
        if (reg.Id <= 0) {
            Messaggi.WarningMessage("Giustificativi di spesa", "Il file non si è potuto conservare.",
                    "Controlla che il file si possa leggere e riprova.<br>Se è lo stesso file di un'importazione, è già conservato come documento di origine e non si usa anche come giustificativo.", Proprietario());
            return;
        }
        int n = Principale_Giustificativi.Allega(sel, reg.Id);
        Modificato("Giustificativo collegato", n + (n == 1 ? " acquisto collegato" : " acquisti collegati") + (reg.Nuovo ? "." : ", il file era già archiviato."));
    }

    /** @return {@code false} se il file è grande e l'utente rinuncia: i documenti stanno in ogni backup, quindi si chiede conferma */
    static boolean ConfermaFileGrande(Window Proprietario, File file) {
        if (file.length() <= DIMENSIONE_AVVISO) return true;
        AppDialog.DialogResult r = AppDialog.builder(Proprietario).windowTitle("File grande").bodyTitle("Il file è grande").showTitleInBody(true)
                .theme().type(AppDialog.DialogType.WARNING).message("")
                .details("Il file pesa " + file.length() / (1024 * 1024) + " MB e resterà in ogni backup così com'è.<br>"
                        + "Se contiene più del necessario, meglio collegarne una copia con le sole pagine utili.")
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("prosegui", "Prosegui").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        return r != null && r.isAction("prosegui");
    }

    private void CollegaArchiviato() {
        List<Principale_Giustificativi.Riga> sel = SelezionateORichiedi();
        if (sel == null) return;
        List<DocumentiFonte.Documento> disponibili = Principale_Giustificativi.DocumentiDisponibili();
        if (disponibili.isEmpty()) {
            Messaggi.InfoMessage("Giustificativi di spesa", "Non c'è ancora nessun giustificativo o nota archiviati.<br>Usa <i>Allega un file</i> o <i>Non richiede giustificativo</i>.",
                    Proprietario());
            return;
        }
        DocumentiFonte.Documento d = ScegliDocumento("Collega un documento", "Documento da collegare a " + sel.size()
                + (sel.size() == 1 ? " acquisto" : " acquisti"), disponibili);
        if (d == null) return;
        int n = Principale_Giustificativi.Allega(sel, d.Id);
        Modificato("Documento collegato", n == 0 ? "Gli acquisti selezionati avevano già questo documento." : n + (n == 1 ? " acquisto collegato." : " acquisti collegati."));
    }

    private void ScriviNota() {
        List<Principale_Giustificativi.Riga> sel = SelezionateORichiedi();
        if (sel == null) return;
        AppDialog.DialogResult r = AppDialog.builder(Proprietario()).windowTitle("Non richiede giustificativo").bodyTitle("Perché non serve un giustificativo?")
                .showTitleInBody(true).theme().type(AppDialog.DialogType.INFO).message("")
                .details("La nota si collega a " + sel.size() + (sel.size() == 1 ? " acquisto" : " acquisti") + " al posto del giustificativo.<br>"
                        + "Una stessa nota scritta due volte è un solo documento, e si ritrova nell'elenco dei documenti da collegare.")
                .inputField("Motivo, per esempio: arrivato dalla vendita su un altro exchange").inputColumns(40)
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("salva", "Collega la nota").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (r == null || !r.isAction("salva")) return;
        DocumentiFonte.Registrazione reg = DocumentiFonte.RegistraNota(r.getInputValue());
        if (reg.Id <= 0) {
            Messaggi.InfoMessage("Giustificativi di spesa", "La nota non si è registrata.<br>Scrivi il motivo: una nota vuota non si registra.", Proprietario());
            return;
        }
        int n = Principale_Giustificativi.Allega(sel, reg.Id);
        Modificato("Nota collegata", n + (n == 1 ? " acquisto segnato" : " acquisti segnati") + " come non bisognosi di giustificativo.");
    }

    private void Scollega() {
        List<Principale_Giustificativi.Riga> sel = SelezionateORichiedi();
        if (sel == null) return;
        List<DocumentiFonte.Documento> collegati = DocumentiDelle(sel);
        if (collegati.isEmpty()) {
            Messaggi.InfoMessage("Giustificativi di spesa", "Gli acquisti selezionati non hanno documenti collegati.", Proprietario());
            return;
        }
        DocumentiFonte.Documento d = ScegliDocumento("Scollega un documento", "Documento da togliere dagli acquisti selezionati", collegati);
        if (d == null) return;
        int n = Principale_Giustificativi.Scollega(sel, d.Id);
        Modificato("Documento scollegato", n + (n == 1 ? " acquisto scollegato" : " acquisti scollegati")
                + ".<br>Il documento resta archiviato: lo elimini da Gestione Documentale.");
    }

    private void Apri() {
        List<Principale_Giustificativi.Riga> sel = SelezionateORichiedi();
        if (sel == null) return;
        List<DocumentiFonte.Documento> collegati = DocumentiDelle(sel);
        if (collegati.isEmpty()) {
            Messaggi.InfoMessage("Giustificativi di spesa", "Gli acquisti selezionati non hanno documenti collegati.", Proprietario());
            return;
        }
        DocumentiFonte.Documento d = collegati.size() == 1 ? collegati.get(0)
                : ScegliDocumento("Apri un documento", "Documento da aprire", collegati);
        if (d == null) return;
        Principale_DocumentiFonte.ApriDocumento(d.Id, Proprietario());
    }

    private void ModificaDati() {
        List<Principale_Giustificativi.Riga> sel = SelezionateORichiedi();
        if (sel == null) return;
        List<DocumentiFonte.Documento> giustificativi = new ArrayList<>();
        for (DocumentiFonte.Documento d : DocumentiDelle(sel)) {
            if (d.EGiustificativo()) giustificativi.add(d);
        }
        if (giustificativi.isEmpty()) {
            Messaggi.InfoMessage("Giustificativi di spesa", "Gli acquisti selezionati non hanno giustificativi collegati.", Proprietario());
            return;
        }
        DocumentiFonte.Documento d = giustificativi.size() == 1 ? giustificativi.get(0)
                : ScegliDocumento("Periodo e descrizione", "Documento da modificare", giustificativi);
        if (d == null) return;
        String[] dati = ChiediDati(Proprietario(), "Periodo e descrizione", d.NomeOriginale, d.Descrizione, d.PeriodoDal, d.PeriodoAl,
                d.Rapporto, 0);
        if (dati == null) return;
        DocumentiFonte.ModificaDatiGiustificativo(d.Id, dati[0], dati[1], dati[2], dati[3]);
        Ricarica();
    }

    private void Fascicolo() {
        if (Tutte.isEmpty()) {
            Messaggi.InfoMessage("Fascicolo dell'anno", "Non ci sono acquisti da giustificare.", Proprietario());
            return;
        }
        String anno = String.valueOf(Anno.getSelectedItem());
        if (TUTTI_ANNI.equals(anno)) {
            List<String> anni = Principale_Giustificativi.Anni(Tutte);
            AppDialog.DialogResult r = AppDialog.builder(Proprietario()).windowTitle("Fascicolo dell'anno").bodyTitle("Di quale anno?").showTitleInBody(true)
                    .theme().type(AppDialog.DialogType.INFO).message("")
                    .comboField("Anno", anni.toArray(new String[0]))
                    .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                    .action(AppDialog.DialogAction.builder("prosegui", "Prosegui").role(AppDialog.ActionRole.PRIMARY).build())
                    .showDialog();
            if (r == null || !r.isAction("prosegui") || Funzioni.noData(r.getInputValue())) return;
            anno = r.getInputValue();
        }
        JFileChooser fc = new JFileChooser(DatabaseH2.Pers_Opzioni_Leggi(OPZIONE_CARTELLA_FASCICOLO, ""));
        fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        fc.setDialogTitle("Cartella in cui scrivere il fascicolo del " + anno);
        if (fc.showSaveDialog(Proprietario()) != JFileChooser.APPROVE_OPTION) return;
        DatabaseH2.Pers_Opzioni_Scrivi(OPZIONE_CARTELLA_FASCICOLO, fc.getSelectedFile().getAbsolutePath());
        File cartella = new File(fc.getSelectedFile(), "Giustificativi acquisti " + anno);
        try {
            int scritti = Principale_Giustificativi.EsportaFascicolo(anno, Tutte, cartella);
            int scoperti = 0;
            for (Principale_Giustificativi.Riga r : Tutte) {
                if (r.giorno().startsWith(anno) && r.stato() == Principale_Giustificativi.Stato.NON_COPERTO) scoperti++;
            }
            Messaggi.SuccessMessage("Fascicolo scritto", "Documenti scritti: " + scritti + ".",
                    "Cartella: " + cartella.getAbsolutePath() + (scoperti == 0 ? "" : "<br>Acquisti del " + anno + " ancora senza giustificativo né nota: " + scoperti + "."),
                    Proprietario());
        } catch (java.io.IOException e) {
            LoggerGC.ScriviErrore(e);
            Messaggi.WarningMessage("Fascicolo non scritto", "La scrittura si è interrotta.", e.getMessage(), Proprietario());
        }
    }

    //=====================================================================================================
    //=== DIALOGHI
    //=====================================================================================================
    /** I documenti collegati alle righe, senza ripetizioni. */
    private static List<DocumentiFonte.Documento> DocumentiDelle(List<Principale_Giustificativi.Riga> Righe) {
        Map<Integer, DocumentiFonte.Documento> m = new LinkedHashMap<>();
        for (Principale_Giustificativi.Riga r : Righe) {
            for (DocumentiFonte.Documento d : r.giustificativi()) m.putIfAbsent(d.Id, d);
            for (DocumentiFonte.Documento d : r.note()) m.putIfAbsent(d.Id, d);
        }
        return new ArrayList<>(m.values());
    }

    private static String Voce(DocumentiFonte.Documento d) {
        String periodo = d.PeriodoDal.isEmpty() && d.PeriodoAl.isEmpty() ? ""
                : " (" + (d.PeriodoDal.isEmpty() ? "?" : FunzioniDate.DataItaliana(d.PeriodoDal)) + " / "
                        + (d.PeriodoAl.isEmpty() ? "?" : FunzioniDate.DataItaliana(d.PeriodoAl)) + ")";
        return d.Id + " - " + (d.ENota() ? "Nota: " : "") + Principale_Giustificativi.Etichetta(d) + periodo;
    }

    private DocumentiFonte.Documento ScegliDocumento(String Titolo, String Domanda, List<DocumentiFonte.Documento> Elenco) {
        String[] voci = new String[Elenco.size()];
        for (int i = 0; i < voci.length; i++) voci[i] = Voce(Elenco.get(i));
        AppDialog.DialogResult r = AppDialog.builder(Proprietario()).windowTitle(Titolo).bodyTitle(Domanda).showTitleInBody(true)
                .theme().type(AppDialog.DialogType.INFO).message("")
                .comboField("Documento", voci)
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("prosegui", "Prosegui").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (r == null || !r.isAction("prosegui") || Funzioni.noData(r.getInputValue())) return null;
        for (int i = 0; i < voci.length; i++) {
            if (voci[i].equals(r.getInputValue())) return Elenco.get(i);
        }
        return null;
    }

    /**
     * Chiede descrizione, periodo e rapporto di un documento, e li ripete finché le date non sono valide. Lo usa anche la finestra
     * della copertura per rapporto. A video le date sono {@code gg/mm/aaaa}, in entrata e in uscita {@code yyyy-MM-dd}.
     *
     * @param Rapporto il rapporto bancario a cui appartiene il documento, vuoto se non lo si indica
     * @param Righe quanti acquisti riceveranno il documento, {@code 0} se non si sta collegando
     * @return {@code {descrizione, dal, al, rapporto}}, {@code null} se l'utente annulla
     */
    static String[] ChiediDati(Window Proprietario, String Titolo, String NomeFile, String Descrizione, String Dal, String Al,
            String Rapporto, int Righe) {
        String dal = FunzioniDate.DataItaliana(Dal), al = FunzioniDate.DataItaliana(Al), desc = Descrizione, rapporto = Rapporto == null ? "" : Rapporto, errore = "";
        while (true) {
            Collection<String> usati = Principale_CoperturaRapporti.Rapporti(DocumentiFonte.Elenco()).values();
            String dettagli = "File: <i>" + Principale_FiltriMovimenti.EscapeHtml(NomeFile) + "</i>"
                    + (Righe > 0 ? "<br>Sarà collegato a " + Righe + (Righe == 1 ? " acquisto." : " acquisti.") : "")
                    + "<br><br>Il periodo è quello che il documento copre, come è scritto sul documento: serve a controllare che la data"
                    + " dell'acquisto ci rientri e, con il rapporto, a vedere quali giorni dell'anno hanno un estratto. Si può lasciare vuoto,"
                    + " e allora il controllo non si fa."
                    + "<br>Le date si scrivono nella forma gg/mm/aaaa."
                    + "<br>Il rapporto è il conto a cui appartiene l'estratto, per esempio Conto corrente Banca X. Si può lasciare vuoto."
                    + (usati.isEmpty() ? "" : "<br>Rapporti già indicati: " + Principale_FiltriMovimenti.EscapeHtml(String.join(", ", usati)) + ".")
                    + (errore.isEmpty() ? "" : "<br><br><font color='#c0392b'>" + errore + "</font>");
            AppDialog.DialogResult r = AppDialog.builder(Proprietario).windowTitle(Titolo).bodyTitle("Descrizione, periodo e rapporto del documento")
                    .showTitleInBody(true).theme().type(AppDialog.DialogType.INFO).message("").details(dettagli)
                    .inputField("Descrizione, per esempio: Estratto conto 2024", desc)
                    .extraInputField("Primo giorno coperto", dal)
                    .extraInputField("Ultimo giorno coperto", al)
                    .extraInputField("Rapporto", rapporto)
                    .inputColumns(30)
                    .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                    .action(AppDialog.DialogAction.builder("salva", "Conferma").role(AppDialog.ActionRole.PRIMARY).build())
                    .showDialog();
            if (r == null || !r.isAction("salva")) return null;
            desc = r.getInputValue() == null ? "" : r.getInputValue().trim();
            dal = r.getExtraInputValue(0).trim();
            al = r.getExtraInputValue(1).trim();
            rapporto = DocumentiFonte.NormalizzaRapporto(r.getExtraInputValue(2));
            String dalIso = FunzioniDate.GiornoDigitato(dal), alIso = FunzioniDate.GiornoDigitato(al);
            if (!dal.isEmpty() && dalIso.isEmpty()) {
                errore = "Il primo giorno non è una data valida.";
            } else if (!al.isEmpty() && alIso.isEmpty()) {
                errore = "L'ultimo giorno non è una data valida.";
            } else if (!dal.isEmpty() && !al.isEmpty() && dalIso.compareTo(alIso) > 0) {
                errore = "Il primo giorno viene dopo l'ultimo.";
            } else {
                return new String[]{desc, dalIso, alIso, rapporto};
            }
        }
    }

    private static String nomeSenzaEstensione(String Nome) {
        int p = Nome.lastIndexOf('.');
        return p > 0 ? Nome.substring(0, p) : Nome;
    }

    private static String E(BigDecimal b) {
        return b == null ? "" : b.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
