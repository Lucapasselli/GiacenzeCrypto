package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Window;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.io.IOException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;

/**
 * Scheda "Profili" di Opzioni (scritta a mano, senza {@code .form}): l'elenco dei contribuenti dell'installazione, con
 * apertura (riavvio del programma), creazione, modifica (nome del profilo e dati del contribuente) e rimozione dall'elenco. La logica è in {@link ProfiliUtente}.
 */
public class GUI_Profili extends JPanel {

    private final Consumer<String> ApriProfilo;
    private final Runnable AggiornaTitolo;
    private final DefaultTableModel Modello = new DefaultTableModel(
            new Object[]{"Nome", "Contribuente", "Codice fiscale", "Note", "Cartella", "Creato il", "Ultima apertura", "Stato", "Id"}, 0) {
        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }
    };
    private final JTable Tabella = new JTable(Modello);
    private final javax.swing.JLabel Avviso = new javax.swing.JLabel(" ");

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.systemDefault());
    private static final int COLONNA_ID = 8;

    /**
     * @param ApriProfilo apre il profilo con l'id dato (chiusura ordinata e riavvio, in {@code Principale})
     * @param AggiornaTitolo ricompone il titolo della finestra principale dopo una creazione o una rinomina
     */
    public GUI_Profili(Consumer<String> ApriProfilo, Runnable AggiornaTitolo) {
        this.ApriProfilo = ApriProfilo;
        this.AggiornaTitolo = AggiornaTitolo;
        setLayout(new BorderLayout(0, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        javax.swing.JTextArea Testo = GUI_Dashboard.TestoACapo("Ogni profilo è un contribuente, con i suoi movimenti, le sue opzioni, i documenti di origine, "
                + "le dichiarazioni archiviate e i backup."
                + "\nI prezzi di mercato già scaricati, le configurazioni di importazione e Node.js sono in comune fra tutti i profili."
                + "\nSi apre un profilo per volta: aprirne un altro chiude il programma e lo riapre con quel profilo."
                + "\nTogliere un profilo dall'elenco non cancella la sua cartella, che resta sul disco con tutti i dati.");

        JPanel Pulsanti = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        JButton Apri = new JButton("Apri il profilo");
        Icone.Imposta(Apri, "Avvia");
        Apri.setToolTipText("Chiude il programma e lo riapre con il profilo selezionato");
        Apri.addActionListener(e -> Apri());
        JButton Nuovo = new JButton("Nuovo profilo");
        Icone.Imposta(Nuovo, "Nuovo");
        Nuovo.setToolTipText("Crea un profilo senza movimenti, con la possibilità di copiare aspetto, impostazioni, EMoney Token e chiavi degli explorer da quello aperto");
        Nuovo.addActionListener(e -> Nuovo());
        JButton Rinomina = new JButton("Modifica");
        Icone.Imposta(Rinomina, "Modifica");
        Rinomina.setToolTipText("Cambia il nome del profilo selezionato (la cartella non cambia) e i dati del contribuente: nome, cognome, codice fiscale e note");
        Rinomina.addActionListener(e -> Modifica());
        JButton Togli = new JButton("Togli dall'elenco");
        Icone.Imposta(Togli, "Cestino");
        Togli.setToolTipText("Toglie il profilo selezionato dall'elenco, lasciando la sua cartella sul disco");
        Togli.addActionListener(e -> Togli());
        Pulsanti.add(Apri);
        Pulsanti.add(Nuovo);
        Pulsanti.add(Rinomina);
        Pulsanti.add(Togli);
        JButton Guida = new JButton("Guida");
        Icone.Imposta(Guida, "Libro");
        Guida.setToolTipText("Apre il manuale dei profili");
        Guida.addActionListener(e -> DocumentiAiuto.Apri(DocumentiAiuto.PROFILI, "scheda-profili"));
        Pulsanti.add(Guida);

        JPanel Nord = new JPanel(new BorderLayout(0, 6));
        Nord.add(Testo, BorderLayout.NORTH);
        Nord.add(Pulsanti, BorderLayout.CENTER);
        Avviso.setForeground(Tabelle.rosso);
        Nord.add(Avviso, BorderLayout.SOUTH);
        add(Nord, BorderLayout.NORTH);

        Tabella.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        Tabella.getTableHeader().setReorderingAllowed(false);
        Tabella.removeColumn(Tabella.getColumnModel().getColumn(COLONNA_ID));
        Tabelle.Tabelle_ApplicaHeaderBoldCentrato(Tabella);
        Tabella.getColumnModel().getColumn(0).setPreferredWidth(200);
        Tabella.getColumnModel().getColumn(1).setPreferredWidth(180);
        Tabella.getColumnModel().getColumn(2).setPreferredWidth(150);
        Tabella.getColumnModel().getColumn(3).setPreferredWidth(220);
        Tabella.getColumnModel().getColumn(4).setPreferredWidth(200);
        Tabella.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)) {
                    Apri();
                }
            }
        });
        add(new JScrollPane(Tabella), BorderLayout.CENTER);

        //Il registro si rilegge ogni volta che la scheda diventa visibile
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentShown(ComponentEvent e) {
                Riempi();
            }
        });
        Riempi();
    }

    private Window Finestra() {
        return SwingUtilities.getWindowAncestor(this);
    }

    private String Comune() {
        return VarStatiche.getCartellaComune();
    }

    /** Rilegge il registro e riempie la tabella. */
    final void Riempi() {
        String selezionato = Selezionato();
        Modello.setRowCount(0);
        ProfiliUtente.Registro r = ProfiliUtente.Leggi(Comune());
        String aperto = ProfiliUtente.Aperto().id();
        for (ProfiliUtente.Profilo p : r.Elenco()) {
            Modello.addRow(new Object[]{
                p.nome(),
                p.dati().intestatario(),
                p.dati().codiceFiscale(),
                p.dati().note().replaceAll("\\s*\n\\s*", " "),
                p.predefinito() ? "(cartella di lavoro)" : p.cartella(),
                p.creato() > 0 ? DATA.format(Instant.ofEpochMilli(p.creato())) : "",
                p.ultimoUso() > 0 ? DATA.format(Instant.ofEpochMilli(p.ultimoUso())) : "",
                p.id().equals(aperto) ? "Aperto" : "",
                p.id()});
        }
        for (int i = 0; i < Modello.getRowCount(); i++) {
            if (Modello.getValueAt(i, COLONNA_ID).equals(selezionato != null ? selezionato : aperto)) {
                int v = Tabella.convertRowIndexToView(i);
                Tabella.setRowSelectionInterval(v, v);
            }
        }
        Avviso.setText(r.leggibile ? " " : "Il registro dei profili (" + ProfiliUtente.FILE_REGISTRO + ") non è leggibile: "
                + "si vede solo il profilo principale e il registro non viene modificato.");
    }

    /** @return l'id del profilo selezionato, o {@code null} */
    private String Selezionato() {
        int v = Tabella.getSelectedRow();
        if (v < 0) {
            return null;
        }
        return (String) Modello.getValueAt(Tabella.convertRowIndexToModel(v), COLONNA_ID);
    }

    private String NomeDi(String Id) {
        ProfiliUtente.Profilo p = ProfiliUtente.Leggi(Comune()).Trova(Id);
        return p != null ? p.nome() : Id;
    }

    private void Apri() {
        String id = Selezionato();
        if (id == null) {
            Messaggi.InfoMessage("Profili", "Seleziona il profilo da aprire.", Finestra());
            return;
        }
        if (id.equals(ProfiliUtente.Aperto().id())) {
            Messaggi.InfoMessage("Profili", "Il profilo \"" + NomeDi(id) + "\" è già quello aperto.", Finestra());
            return;
        }
        AppDialog.DialogResult r = AppDialog.builder(Finestra())
                .windowTitle("Apri il profilo")
                .bodyTitle("Aprire il profilo \"" + NomeDi(id) + "\"?")
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.INFO)
                .message("Il programma si chiude e si riapre con il profilo scelto.")
                .details("Se ci sono movimenti non salvati, prima della chiusura verrà chiesto se salvarli.")
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("apri", "Apri il profilo").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (r != null && r.isAction("apri")) {
            ApriProfilo.accept(id);
        }
    }

    private void Nuovo() {
        AppDialog.DialogResult scelta = AppDialog.builder(Finestra())
                .windowTitle("Nuovo profilo")
                .bodyTitle("Da cosa parte il nuovo profilo?")
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.INFO)
                .message("Un profilo nuovo può partire vuoto, da una copia del profilo aperto o da un backup.")
                .details("Il profilo vuoto non ha movimenti, wallet e documenti, e può prendere dal profilo aperto l'aspetto, "
                        + "le impostazioni, gli EMoney Token e le chiavi degli explorer."
                        + "\nLa copia del profilo aperto contiene tutto quello che contiene un suo backup: movimenti, opzioni, "
                        + "wallet e gruppi wallet, prezzi inseriti a mano, EMoney Token, documenti di origine e dichiarazioni archiviate."
                        + "\nDa un backup si sceglie un archivio di backup, anche di un altro profilo o di un'altra installazione.")
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("add-vuoto", "Profilo vuoto").role(AppDialog.ActionRole.NEUTRAL).build())
                .action(AppDialog.DialogAction.builder("copia-profilo", "Copia del profilo aperto").role(AppDialog.ActionRole.NEUTRAL).build())
                .action(AppDialog.DialogAction.builder("ripristina-backup", "Da un backup").role(AppDialog.ActionRole.NEUTRAL).build())
                .showDialog();
        if (scelta == null) {
            return;
        }
        if (scelta.isAction("add-vuoto")) {
            NuovoVuoto();
        } else if (scelta.isAction("copia-profilo")) {
            NuovoCopia();
        } else if (scelta.isAction("ripristina-backup")) {
            NuovoDaBackup();
        }
    }

    private void NuovoVuoto() {
        AppDialog.DialogResult r = AppDialog.builder(Finestra())
                .windowTitle("Nuovo profilo")
                .bodyTitle("Nuovo profilo vuoto")
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.INFO)
                .message("Il profilo nasce senza movimenti, wallet e documenti.")
                .details("Dal profilo aperto si può copiare quello che si sceglie qui sotto."
                        + "\nL'aspetto è il tema, le dimensioni delle finestre, le colonne delle tabelle e il canale degli aggiornamenti."
                        + "\nLe impostazioni sono le opzioni di calcolo delle plusvalenze, dei rewards e dei quadri RW e RT, e le preferenze delle schede."
                        + "\nQuello che non si copia parte dai valori predefiniti."
                        + "\nLe chiavi degli exchange, i wallet e i gruppi wallet non vengono mai copiati.")
                .inputField("Nome del profilo", "")
                .inputColumns(30)
                .extraInputField("Nome (facoltativo)", "")
                .extraInputField("Cognome (facoltativo)", "")
                .extraInputField("Codice fiscale (facoltativo)", "")
                .textAreaField("Note (facoltative)", "")
                .textAreaSize(2, 30)
                .checkBoxField("Copia l'aspetto dal profilo aperto", true)
                .checkBoxField("Copia le impostazioni dal profilo aperto", true)
                .checkBoxField("Copia l'elenco degli EMoney Token dal profilo aperto", true)
                .checkBoxField("Copia le chiavi API degli explorer dal profilo aperto", true)
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("crea", "Crea il profilo").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (r == null || !r.isAction("crea")) {
            return;
        }
        ProfiliUtente.Profilo p = null;
        try {
            p = ProfiliUtente.Crea(Comune(), r.getInputValue(), DatiDa(r));
            ProfiliUtente.ScriviSemina(ProfiliUtente.CartellaDi(Comune(), p), ProfiliUtente.Raccogli(r.isChecked(0), r.isChecked(1), r.isChecked(2), r.isChecked(3)));
        } catch (IOException ex) {
            LoggerGC.ScriviErrore(ex);
            if (p != null) ProfiliUtente.AnnullaCreazione(Comune(), p);
            Messaggi.WarningMessage("Nuovo profilo", "Profilo non creato", ex.getMessage(), Finestra());
            Riempi();
            return;
        }
        ChiediSeAprire(p);
    }

    /**
     * Copia del profilo aperto: un backup completo (con le chiavi se l'utente lo sceglie) spostato nella cartella del nuovo
     * profilo, ripristinato alla sua prima apertura ({@link ProfiliUtente#ApplicaRipristinoIniziale}). L'aspetto, che i
     * backup non contengono, passa dalla semina.
     */
    private void NuovoCopia() {
        String nomeAperto = ProfiliUtente.Aperto().nome();
        String suggerito = nomeAperto.length() > ProfiliUtente.NOME_MAX - 8 ? "" : nomeAperto + " (copia)";
        AppDialog.DialogResult r = AppDialog.builder(Finestra())
                .windowTitle("Copia del profilo aperto")
                .bodyTitle("Copia del profilo \"" + nomeAperto + "\"")
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.INFO)
                .message("Il nuovo profilo contiene quello che contiene un backup del profilo aperto.")
                .details("Movimenti, opzioni di calcolo, wallet e gruppi wallet, prezzi inseriti a mano, EMoney Token, documenti di origine, "
                        + "dichiarazioni archiviate e categorie delle spese con carta."
                        + "\nL'aspetto (tema, finestre, colonne delle tabelle) si copia sempre."
                        + "\nI dati vengono ripristinati alla prima apertura del nuovo profilo."
                        + "\nI dati del contribuente sono quelli del profilo aperto: cambiali se la copia è per un'altra persona."
                        + (Principale.TransazioniCrypto_DaSalvare
                                ? "\nCi sono movimenti non salvati: la copia prende i movimenti salvati sul disco." : ""))
                .inputField("Nome del profilo", suggerito)
                .inputColumns(30)
                .extraInputField("Nome (facoltativo)", ProfiliUtente.Aperto().dati().nome())
                .extraInputField("Cognome (facoltativo)", ProfiliUtente.Aperto().dati().cognome())
                .extraInputField("Codice fiscale (facoltativo)", ProfiliUtente.Aperto().dati().codiceFiscale())
                .textAreaField("Note (facoltative)", ProfiliUtente.Aperto().dati().note())
                .textAreaSize(2, 30)
                .checkBoxField("Copia anche le chiavi API degli exchange e degli explorer", true)
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("crea", "Crea la copia").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (r == null || !r.isAction("crea")) {
            return;
        }
        String nome = ProfiliUtente.NomeValido(r.getInputValue());
        if (nome == null || ProfiliUtente.NomeGiaUsato(ProfiliUtente.Leggi(Comune()), nome, null)) {
            Messaggi.WarningMessage("Copia del profilo aperto", "Profilo non creato",
                    nome == null ? "Il nome del profilo è vuoto o più lungo di " + ProfiliUtente.NOME_MAX + " caratteri."
                            : "Esiste già un profilo con questo nome.", Finestra());
            return;
        }
        //Prima del backup, che è la parte lunga: un dato non valido non deve costare una copia fatta per niente
        final ProfiliUtente.DatiContribuente dati;
        try {
            dati = DatiDa(r);
        } catch (IOException ex) {
            Messaggi.WarningMessage("Copia del profilo aperto", "Profilo non creato", ex.getMessage(), Finestra());
            return;
        }
        Backup_Restore.OpzioniBackup opz = new Backup_Restore.OpzioniBackup();
        opz.ChiaviApi = r.isChecked(0);
        opz.CacheToken = true;
        final java.io.File[] creato = new java.io.File[1];
        Download progress = new Download();
        progress.setLocationRelativeTo(Finestra());
        Throwable errore = progress.EseguiBloccante(() -> {
            progress.Titolo("Copia del profilo");
            progress.SetLabel("Backup del profilo aperto...");
            creato[0] = Backup_Restore.Esegui(opz, progress);
        }, "la copia del profilo", Finestra());
        if (errore != null) {
            return;
        }
        if (creato[0] == null) {
            Messaggi.WarningMessage("Copia del profilo aperto", "Profilo non creato",
                    "Il backup del profilo aperto non è stato completato.", Finestra());
            return;
        }
        java.io.File manifestAffiancato = new java.io.File(creato[0].getParentFile(),
                creato[0].getName().replaceAll("\\.zip$", ".json"));
        ProfiliUtente.Profilo p = null;
        try {
            p = ProfiliUtente.Crea(Comune(), nome, dati);
            String cartella = ProfiliUtente.CartellaDi(Comune(), p);
            ProfiliUtente.PreparaRipristino(cartella, creato[0], true);
            ProfiliUtente.ScriviSemina(cartella, ProfiliUtente.Raccogli(true, false, false, false));
        } catch (IOException ex) {
            LoggerGC.ScriviErrore(ex);
            creato[0].delete();
            if (p != null) ProfiliUtente.AnnullaCreazione(Comune(), p);
            Messaggi.WarningMessage("Copia del profilo aperto", "Profilo non creato", ex.getMessage(), Finestra());
            Riempi();
            return;
        } finally {
            //Il backup della copia non resta fra quelli del profilo aperto
            manifestAffiancato.delete();
        }
        ChiediSeAprire(p);
    }

    /** Profilo da un backup scelto dall'utente: il file viene copiato nella cartella del nuovo profilo e ripristinato alla prima apertura. */
    private void NuovoDaBackup() {
        javax.swing.JFileChooser fc = new javax.swing.JFileChooser(VarStatiche.getCartella_ArchivioBackup());
        fc.setDialogTitle("Scegli il backup da cui parte il nuovo profilo");
        fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Backup di Giacenze Crypto (*.zip)", "zip"));
        if (fc.showOpenDialog(Finestra()) != javax.swing.JFileChooser.APPROVE_OPTION) {
            return;
        }
        java.io.File zip = fc.getSelectedFile();
        Backup_Restore.Manifest m = Backup_Restore.LeggiManifest(zip);
        if (m == null) {
            Messaggi.WarningMessage("Nuovo profilo da un backup", "Il file scelto non è un backup del programma.", Finestra());
            return;
        }
        Backup_Compatibilita.Verdetto v = Backup_Compatibilita.Verifica(m);
        if (!v.Ripristinabile()) {
            Messaggi.WarningMessage("Nuovo profilo da un backup", "Questo backup non può essere ripristinato su questa versione.",
                    v.Descrizione(), Finestra());
            return;
        }
        AppDialog.DialogResult r = AppDialog.builder(Finestra())
                .windowTitle("Nuovo profilo da un backup")
                .bodyTitle("Nuovo profilo dal backup del " + m.Creato)
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.INFO)
                .message("Il backup contiene " + m.MovimentiTotali + (m.MovimentiTotali == 1 ? " movimento" : " movimenti")
                        + (m.ChiaviApi ? " e le chiavi API." : "."))
                .details("I dati vengono ripristinati alla prima apertura del nuovo profilo e il file del backup resta dov'è."
                        + "\nDal profilo aperto si possono copiare l'aspetto e le chiavi degli explorer che il backup non contiene."
                        + (v.Avvisi.isEmpty() ? "" : "\nAvvisi di compatibilità: " + v.Descrizione()))
                .inputField("Nome del profilo", "")
                .inputColumns(30)
                .extraInputField("Nome (facoltativo)", "")
                .extraInputField("Cognome (facoltativo)", "")
                .extraInputField("Codice fiscale (facoltativo)", "")
                .textAreaField("Note (facoltative)", "")
                .textAreaSize(2, 30)
                .checkBoxField("Copia l'aspetto dal profilo aperto", true)
                .checkBoxField("Copia le chiavi API degli explorer dal profilo aperto", true)
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("crea", "Crea il profilo").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (r == null || !r.isAction("crea")) {
            return;
        }
        ProfiliUtente.Profilo p = null;
        try {
            p = ProfiliUtente.Crea(Comune(), r.getInputValue(), DatiDa(r));
            String cartella = ProfiliUtente.CartellaDi(Comune(), p);
            ProfiliUtente.PreparaRipristino(cartella, zip, false);
            ProfiliUtente.ScriviSemina(cartella, ProfiliUtente.Raccogli(r.isChecked(0), false, false, r.isChecked(1)));
        } catch (IOException ex) {
            LoggerGC.ScriviErrore(ex);
            if (p != null) ProfiliUtente.AnnullaCreazione(Comune(), p);
            Messaggi.WarningMessage("Nuovo profilo da un backup", "Profilo non creato", ex.getMessage(), Finestra());
            Riempi();
            return;
        }
        ChiediSeAprire(p);
    }

    /** L'anagrafica scritta nei campi facoltativi di un dialogo di creazione, ripulita. @throws IOException con un messaggio per l'utente se non è valida */
    private static ProfiliUtente.DatiContribuente DatiDa(AppDialog.DialogResult r) throws IOException {
        return ProfiliUtente.DatiValidi(r.getExtraInputValue(0), r.getExtraInputValue(1), r.getExtraInputValue(2), r.getTextAreaValue());
    }

    /** Dopo la creazione: aggiorna elenco e titolo e chiede se aprire subito il profilo. */
    private void ChiediSeAprire(ProfiliUtente.Profilo p) {
        Riempi();
        AggiornaTitolo.run();
        AppDialog.DialogResult apri = AppDialog.builder(Finestra())
                .windowTitle("Nuovo profilo")
                .bodyTitle("Profilo \"" + p.nome() + "\" creato")
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.SUCCESS)
                .message("Aprirlo ora?")
                .details("Il programma si chiude e si riapre con il nuovo profilo."
                        + "\nSe ci sono movimenti non salvati, prima della chiusura verrà chiesto se salvarli.")
                .action(AppDialog.DialogAction.builder("dopo", "Più tardi").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("apri", "Apri il profilo").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (apri != null && apri.isAction("apri")) {
            ApriProfilo.accept(p.id());
        }
    }

    private void Modifica() {
        String id = Selezionato();
        if (id == null) {
            Messaggi.InfoMessage("Profili", "Seleziona il profilo da modificare.", Finestra());
            return;
        }
        ProfiliUtente.Profilo p = ProfiliUtente.Leggi(Comune()).Trova(id);
        if (p == null) {
            Riempi();
            return;
        }
        javax.swing.JTextField nome = new javax.swing.JTextField(p.nome(), 30);
        javax.swing.JTextField nomeContribuente = new javax.swing.JTextField(p.dati().nome(), 30);
        javax.swing.JTextField cognome = new javax.swing.JTextField(p.dati().cognome(), 30);
        javax.swing.JTextField codiceFiscale = new javax.swing.JTextField(p.dati().codiceFiscale(), 20);
        ProfiliUtente.DatiAnagrafici an = p.dati().anagrafica();
        String nascitaTesto = an.nascita() == null ? "" : an.nascita().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/uuuu"));
        javax.swing.JTextField dataNascita = new javax.swing.JTextField(nascitaTesto, 12);
        javax.swing.JComboBox<String> sesso = new javax.swing.JComboBox<>(new String[]{"", "M", "F"});
        sesso.setSelectedItem(an.sesso());
        javax.swing.JTextField comuneNascita = new javax.swing.JTextField(an.comuneNascita(), 30);
        javax.swing.JTextField provinciaNascita = new javax.swing.JTextField(an.provinciaNascita(), 4);
        javax.swing.JTextField comuneDomicilio = new javax.swing.JTextField(an.comuneDomicilio(), 30);
        javax.swing.JTextField provinciaDomicilio = new javax.swing.JTextField(an.provinciaDomicilio(), 4);
        javax.swing.JTextField indirizzo = new javax.swing.JTextField(an.indirizzo(), 30);
        javax.swing.JTextArea note = new javax.swing.JTextArea(p.dati().note(), 5, 30);
        note.setLineWrap(true);
        note.setWrapStyleWord(true);
        //Tab sposta il fuoco invece di inserire una tabulazione, come nelle altre aree di testo del programma
        note.setFocusTraversalKeys(java.awt.KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, null);
        note.setFocusTraversalKeys(java.awt.KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, null);

        JPanel form = new JPanel(new java.awt.GridBagLayout());
        java.awt.GridBagConstraints c = new java.awt.GridBagConstraints();
        c.insets = new java.awt.Insets(3, 3, 3, 3);
        c.anchor = java.awt.GridBagConstraints.WEST;
        Object[][] righe = {
            {"Nome del profilo", nome}, {"Nome", nomeContribuente}, {"Cognome", cognome},
            {"Codice fiscale", codiceFiscale}, {"Data di nascita (gg/mm/aaaa)", dataNascita}, {"Sesso (M o F)", sesso},
            {"Comune di nascita", comuneNascita}, {"Provincia di nascita (2 lettere)", provinciaNascita},
            {"Comune del domicilio fiscale", comuneDomicilio}, {"Provincia del domicilio (2 lettere)", provinciaDomicilio},
            {"Via e numero civico", indirizzo}, {"Note", new JScrollPane(note)}};
        for (int i = 0; i < righe.length; i++) {
            c.gridx = 0;
            c.gridy = i;
            c.fill = java.awt.GridBagConstraints.NONE;
            c.weightx = 0;
            c.anchor = i == righe.length - 1 ? java.awt.GridBagConstraints.NORTHWEST : java.awt.GridBagConstraints.WEST;
            form.add(new javax.swing.JLabel((String) righe[i][0]), c);
            c.gridx = 1;
            c.fill = java.awt.GridBagConstraints.HORIZONTAL;
            c.weightx = 1;
            form.add((java.awt.Component) righe[i][1], c);
        }
        javax.swing.JTextArea Spiegazione = GUI_Dashboard.TestoACapo("Nome, cognome, codice fiscale, dati anagrafici e note sono facoltativi."
                + "\nNome, cognome e codice fiscale compaiono nelle dichiarazioni che si generano dopo averli scritti."
                + "\nData e luogo di nascita, sesso e domicilio fiscale servono solo a precompilare il modello F24 e non compaiono altrove."
                + "\nLe note si vedono solo in questo elenco. Nessun dato entra nei backup.");

        JPanel contenuto = new JPanel(new BorderLayout(0, 8));
        contenuto.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        contenuto.add(Spiegazione, BorderLayout.NORTH);
        contenuto.add(form, BorderLayout.CENTER);

        java.awt.Window f = Finestra();
        javax.swing.JDialog d = new javax.swing.JDialog(f, "Modifica il profilo", java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        d.setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        final boolean[] salvato = {false};
        JButton Salva = new JButton("Salva");
        Icone.Imposta(Salva, "Salva");
        Salva.addActionListener(e -> {
            salvato[0] = true;
            d.dispose();
        });
        JButton Annulla = new JButton("Annulla");
        Icone.Imposta(Annulla, "Annulla");
        Annulla.addActionListener(e -> d.dispose());
        JPanel Bottoni = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8));
        Bottoni.add(Annulla);
        Bottoni.add(Salva);
        d.getRootPane().setDefaultButton(Salva);
        d.getRootPane().registerKeyboardAction(e -> d.dispose(), javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0),
                JPanel.WHEN_IN_FOCUSED_WINDOW);
        d.getContentPane().setLayout(new BorderLayout());
        d.getContentPane().add(contenuto, BorderLayout.CENTER);
        d.getContentPane().add(Bottoni, BorderLayout.SOUTH);
        d.pack();
        d.setLocationRelativeTo(f);
        d.setVisible(true);
        if (!salvato[0]) {
            return;
        }
        try {
            ProfiliUtente.DatiContribuente dati = ProfiliUtente.DatiValidi(nomeContribuente.getText(), cognome.getText(),
                    codiceFiscale.getText(), note.getText(),
                    new ProfiliUtente.DatiAnagrafici(dataNascita.getText(), String.valueOf(sesso.getSelectedItem()), comuneNascita.getText(),
                            provinciaNascita.getText(), comuneDomicilio.getText(), provinciaDomicilio.getText(), indirizzo.getText()));
            ProfiliUtente.ModificaDati(Comune(), id, nome.getText(), dati);
            if (id.equals(ProfiliUtente.Aperto().id())) {
                ProfiliUtente.Profilo aggiornato = ProfiliUtente.Leggi(Comune()).Trova(id);
                if (aggiornato != null) {
                    ProfiliUtente.ImpostaAperto(aggiornato, null);
                }
            }
        } catch (IOException ex) {
            Messaggi.WarningMessage("Modifica il profilo", "Profilo non modificato", ex.getMessage(), Finestra());
        }
        Riempi();
        AggiornaTitolo.run();
    }

    private void Togli() {
        String id = Selezionato();
        if (id == null) {
            Messaggi.InfoMessage("Profili", "Seleziona il profilo da togliere dall'elenco.", Finestra());
            return;
        }
        ProfiliUtente.Profilo p = ProfiliUtente.Leggi(Comune()).Trova(id);
        if (p == null) {
            Riempi();
            return;
        }
        //Si rifiuta prima di chiedere conferma: una conferma seguita da un rifiuto fa credere che l'azione fosse possibile
        if (p.predefinito() || id.equals(ProfiliUtente.Aperto().id())) {
            Messaggi.InfoMessage("Togli dall'elenco", p.predefinito()
                    ? "Il profilo principale non si può togliere dall'elenco."
                    : "Il profilo aperto non si può togliere dall'elenco.\nPer toglierlo, apri prima un altro profilo.", Finestra());
            return;
        }
        AppDialog.DialogResult r = AppDialog.builder(Finestra())
                .windowTitle("Togli dall'elenco")
                .bodyTitle("Togliere il profilo \"" + p.nome() + "\" dall'elenco?")
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.WARNING)
                .message("Il profilo non comparirà più nell'elenco.")
                .details("La sua cartella resta sul disco con tutti i dati, e si può cancellare a mano:"
                        + "\n" + ProfiliUtente.CartellaDi(Comune(), p))
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("togli", "Togli dall'elenco").role(AppDialog.ActionRole.DANGER).build())
                .showDialog();
        if (r == null || !r.isAction("togli")) {
            return;
        }
        try {
            ProfiliUtente.RimuoviDallElenco(Comune(), id, ProfiliUtente.Aperto().id());
        } catch (IOException ex) {
            Messaggi.WarningMessage("Togli dall'elenco", "Profilo non tolto", ex.getMessage(), Finestra());
        }
        Riempi();
        AggiornaTitolo.run();
    }
}
