package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.Window;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;

/**
 * Finestra «Raccorda un estratto» (17/12/2026), a codice e senza {@code .form}: sceglie la configurazione con cui un file è stato
 * importato, il nome dell'exchange usato e i file, mostra cosa si riconoscerebbe in archivio e, solo dopo, collega i file ai
 * movimenti riconosciuti. La logica è in {@link Principale_RaccordoDocumentale}.
 *
 * <p>I collegamenti restano in memoria fino a Salva come ogni modifica ai movimenti: chi ospita la finestra lo sa da
 * {@code dopoModifica}, che rende salvabile la mappa.
 */
public class GUI_RaccordoDocumentale extends JDialog {

    private static final long serialVersionUID = 1L;
    private static final String OPZIONE_CARTELLA_FILE = "Raccordo_CartellaFile";
    private static final String OPZIONE_CONFIGURAZIONE = "Raccordo_Configurazione";

    private final Runnable dopoModifica;
    private final JComboBox<File> configurazione = new JComboBox<>();
    private final JComboBox<String> exchange = new JComboBox<>();
    private final JLabel fileScelti = new JLabel("Nessun file scelto");
    private final JTextArea esito = new JTextArea();
    private final JButton analizza = new JButton("Analizza");
    private final JButton collega = new JButton("Collega ai movimenti");
    private final List<File> file = new ArrayList<>();
    /** Le analisi dell'ultimo giro, nello stesso ordine di {@link #file}; vuota se non c'è un'analisi aggiornata. */
    private final List<Principale_RaccordoDocumentale.Analisi> analisi = new ArrayList<>();

    public GUI_RaccordoDocumentale(Window proprietario, Runnable dopoModifica) {
        super(proprietario, "Raccorda un estratto", ModalityType.APPLICATION_MODAL);
        this.dopoModifica = dopoModifica == null ? () -> {
        } : dopoModifica;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        Costruisci();
        pack();
        Dimension schermo = Toolkit.getDefaultToolkit().getScreenSize();
        setSize(Math.min(820, schermo.width - 40), Math.min(700, schermo.height - 40));
        setLocationRelativeTo(proprietario);
        getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);
    }

    //=====================================================================================================
    //=== COSTRUZIONE
    //=====================================================================================================
    private void Costruisci() {
        JPanel radice = new JPanel(new BorderLayout(0, 12));
        radice.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        setContentPane(radice);

        JPanel testa = new JPanel(new BorderLayout(0, 6));
        testa.setOpaque(false);
        JLabel titolo = new JLabel("Raccorda un estratto ai movimenti");
        titolo.setFont(titolo.getFont().deriveFont(Font.BOLD, titolo.getFont().getSize2D() + 5f));
        testa.add(titolo, BorderLayout.NORTH);
        testa.add(GUI_Dashboard.TestoACapo("Collega un estratto già importato per un'altra strada ai movimenti dell'archivio.\n"
                + "Il file si legge come in importazione, senza cercare prezzi in rete e senza scrivere movimenti.\n"
                + "I movimenti riconosciuti ricevono il file come documento di supporto, l'origine non cambia.\n"
                + "Il nome dell'exchange e il fuso sono quelli usati importando: fanno parte di come un movimento si riconosce."),
                BorderLayout.CENTER);
        radice.add(testa, BorderLayout.NORTH);

        JPanel centro = new JPanel(new BorderLayout(0, 12));
        centro.setOpaque(false);
        centro.add(SchedaImpostazioni(), BorderLayout.NORTH);
        esito.setEditable(false);
        esito.setLineWrap(true);
        esito.setWrapStyleWord(true);
        esito.setFont(new Font(Font.MONOSPACED, Font.PLAIN, esito.getFont().getSize()));
        esito.setMargin(new Insets(8, 10, 8, 10));
        esito.setText("Scegli la configurazione e i file, poi premi Analizza.");
        centro.add(MascheraUI.Scheda("Esito", new JScrollPane(esito), null), BorderLayout.CENTER);
        radice.add(centro, BorderLayout.CENTER);

        JPanel azioni = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        azioni.setOpaque(false);
        Icone.Imposta(analizza, "Cerca");
        analizza.setToolTipText("Legge i file come in importazione e li confronta con i movimenti, senza scrivere niente");
        Icone.Imposta(collega, "Catena");
        collega.setToolTipText("Conserva i file fra i documenti e li collega ai movimenti riconosciuti");
        JButton chiudi = new JButton("Chiudi");
        Icone.Imposta(chiudi, "Annulla");
        azioni.add(analizza);
        azioni.add(collega);
        azioni.add(chiudi);
        radice.add(azioni, BorderLayout.SOUTH);

        collega.setEnabled(false);
        analizza.addActionListener(e -> Analizza());
        collega.addActionListener(e -> Collega());
        chiudi.addActionListener(e -> dispose());
    }

    private JPanel SchedaImpostazioni() {
        for (File f : Principale_RaccordoDocumentale.Configurazioni()) configurazione.addItem(f);
        configurazione.setRenderer((lista, valore, indice, selezionato, fuoco) -> {
            JLabel l = new JLabel(valore == null ? "" : valore.getName().replaceFirst("(?i)\\.json$", ""));
            l.setOpaque(true);
            l.setBorder(BorderFactory.createEmptyBorder(2, 6, 2, 6));
            l.setBackground(selezionato ? lista.getSelectionBackground() : lista.getBackground());
            l.setForeground(selezionato ? lista.getSelectionForeground() : lista.getForeground());
            return l;
        });
        String ultima = DatabaseH2.Pers_Opzioni_Leggi(OPZIONE_CONFIGURAZIONE, "");
        for (int i = 0; i < configurazione.getItemCount(); i++) {
            if (configurazione.getItemAt(i).getName().equals(ultima)) configurazione.setSelectedIndex(i);
        }
        exchange.setEditable(true);
        for (String nome : Principale_RaccordoDocumentale.NomiExchangeInArchivio()) exchange.addItem(nome);
        configurazione.addActionListener(e -> {
            AggiornaExchange();
            Azzera();
        });
        AggiornaExchange();

        JButton scegli = new JButton("Scegli i file");
        Icone.Imposta(scegli, "Scegli");
        scegli.setToolTipText("Uno o più file della stessa configurazione");
        scegli.addActionListener(e -> ScegliFile());

        JPanel p = new JPanel(new GridBagLayout());
        p.setOpaque(false);
        Riga(p, 0, "Configurazione con cui è stato importato", configurazione, null);
        Riga(p, 1, "Nome dell'exchange usato importando", exchange, null);
        Riga(p, 2, "File", fileScelti, scegli);
        return MascheraUI.Scheda("Come è stato importato", p, null);
    }

    private static void Riga(JPanel p, int riga, String etichetta, JComponent campo, JComponent azione) {
        GridBagConstraints g = new GridBagConstraints();
        g.gridy = riga;
        g.insets = new Insets(3, 0, 3, 8);
        g.anchor = GridBagConstraints.WEST;
        g.gridx = 0;
        p.add(MascheraUI.EtichettaPiccola(etichetta), g);
        g.gridx = 1;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(3, 0, 3, azione == null ? 0 : 8);
        p.add(campo, g);
        if (azione != null) {
            g.gridx = 2;
            g.weightx = 0;
            g.fill = GridBagConstraints.NONE;
            g.insets = new Insets(3, 0, 3, 0);
            p.add(azione, g);
        }
    }

    /** Se la configurazione fissa il nome dell'exchange lo si mostra e non si cambia, altrimenti lo si sceglie fra quelli in archivio. */
    private void AggiornaExchange() {
        File cfg = (File) configurazione.getSelectedItem();
        String fissato = cfg == null ? "" : Principale_RaccordoDocumentale.ExchangeFissato(cfg);
        exchange.setEnabled(fissato.isEmpty());
        if (!fissato.isEmpty()) {
            exchange.setSelectedItem(fissato);
        } else {
            exchange.setSelectedItem("");
        }
    }

    /** Un cambio di impostazioni invalida l'analisi fatta: il collegamento riparte da una nuova. */
    private void Azzera() {
        analisi.clear();
        collega.setEnabled(false);
    }

    /**
     * Parte da un exchange già scelto: la configurazione che lo fissa, se c'è, altrimenti il suo nome dove la configurazione scelta lo chiede.
     *
     * @param nome come sta nel campo {@code [3]} dei movimenti, {@code null} per non proporre niente
     */
    void ProponiExchange(String nome) {
        if (nome == null) return;
        for (int i = 0; i < configurazione.getItemCount(); i++) {
            if (Principale_RaccordoDocumentale.ExchangeFissato(configurazione.getItemAt(i)).equalsIgnoreCase(nome)) {
                configurazione.setSelectedIndex(i);
                return;
            }
        }
        if (exchange.isEnabled()) exchange.setSelectedItem(nome);
    }

    //=====================================================================================================
    //=== AZIONI
    //=====================================================================================================
    private void ScegliFile() {
        JFileChooser fc = new JFileChooser(DatabaseH2.Pers_Opzioni_Leggi(OPZIONE_CARTELLA_FILE, ""));
        fc.setDialogTitle("Scegli gli estratti da raccordare");
        fc.setMultiSelectionEnabled(true);
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        ImpostaFile(List.of(fc.getSelectedFiles()));
    }

    /** I file da raccordare, come se li avesse scelti l'utente (anche per le prove sul display virtuale). */
    void ImpostaFile(List<File> scelti) {
        file.clear();
        for (File f : scelti) if (f.isFile()) file.add(f);
        if (!file.isEmpty() && file.get(0).getParent() != null) {
            DatabaseH2.Pers_Opzioni_Scrivi(OPZIONE_CARTELLA_FILE, file.get(0).getParent());
        }
        fileScelti.setText(file.isEmpty() ? "Nessun file scelto"
                : file.size() == 1 ? file.get(0).getName() : file.size() + " file, il primo è " + file.get(0).getName());
        Azzera();
    }

    private void Analizza() {
        File cfg = (File) configurazione.getSelectedItem();
        if (cfg == null) {
            Messaggi.InfoMessage("Raccordo documentale", "Non c'è nessuna configurazione di importazione da usare.", this);
            return;
        }
        if (file.isEmpty()) {
            Messaggi.InfoMessage("Raccordo documentale", "Scegli prima uno o più file.", this);
            return;
        }
        String nome = exchange.getSelectedItem() == null ? "" : exchange.getSelectedItem().toString().trim();
        if (nome.isEmpty()) {
            Messaggi.InfoMessage("Raccordo documentale", "Indica il nome dell'exchange con cui il file è stato importato.", this);
            return;
        }
        //Il fuso, come in importazione: configurazione o nome del file, e se manca si chiede una volta sola per tutti i file
        List<String> fusi = new ArrayList<>();
        String scelto = null;
        for (File f : file) {
            String fuso = Principale_RaccordoDocumentale.FusoProposto(cfg, f);
            if (fuso == null) {
                if (scelto == null) {
                    scelto = AppDialog.showComboBoxDialog(this, "Fuso orario non specificato", "Seleziona il fuso orario",
                            "Il fuso orario non è specificato nella configurazione né nel nome del file.\n\n"
                            + "Selezionare il fuso orario con cui i dati sono stati importati:", "Fuso orario:",
                            "UTC", "UTC+1", "UTC+2", "CET", "Europe/Rome");
                    if (scelto == null) return;
                }
                fuso = scelto;
            }
            fusi.add(fuso);
        }
        DatabaseH2.Pers_Opzioni_Scrivi(OPZIONE_CONFIGURAZIONE, cfg.getName());

        List<Principale_RaccordoDocumentale.Analisi> risultati = new ArrayList<>();
        Download progress = new Download();
        progress.MostraProgressAttesa("Raccordo documentale", "Lettura dei file e confronto con i movimenti");
        progress.setLocationRelativeTo(this);
        Throwable errore = progress.EseguiBloccante(() -> {
            for (int i = 0; i < file.size(); i++) {
                if (progress.FineThread()) return;
                risultati.add(Principale_RaccordoDocumentale.Analizza(cfg, file.get(i), nome, fusi.get(i)));
            }
        }, "l'analisi dei file", this);
        if (errore != null || risultati.size() != file.size()) {
            Azzera();
            return;
        }
        analisi.clear();
        analisi.addAll(risultati);
        MostraEsito();
    }

    private void MostraEsito() {
        StringBuilder sb = new StringBuilder();
        int nuovi = 0, giaCollegati = 0;
        for (Principale_RaccordoDocumentale.Analisi a : analisi) {
            sb.append(a.testo()).append("\n\n");
            if (a.errore() == null) {
                nuovi += a.nuovi();
                giaCollegati += a.giaCollegati();
            }
        }
        sb.append(nuovi > 0
                ? "Con Collega ai movimenti " + nuovi + (nuovi == 1 ? " movimento riceve" : " movimenti ricevono") + " il documento.\n"
                + "I collegamenti diventano definitivi con Salva nella scheda Transazioni."
                : giaCollegati > 0 ? "Tutti i movimenti riconosciuti hanno già il documento."
                : "Nessun movimento dell'archivio è stato riconosciuto: il file non viene archiviato.");
        esito.setText(sb.toString());
        esito.setCaretPosition(0);
        collega.setEnabled(nuovi > 0);
    }

    private void Collega() {
        File cfg = (File) configurazione.getSelectedItem();
        if (cfg == null || analisi.isEmpty()) return;
        int movimenti = 0, documentiNuovi = 0;
        for (Principale_RaccordoDocumentale.Analisi a : analisi) {
            Principale_RaccordoDocumentale.Collegamento c = Principale_RaccordoDocumentale.Collega(a, cfg);
            movimenti += c.collegati();
            if (c.nuovoDocumento()) documentiNuovi++;
        }
        analisi.clear();
        collega.setEnabled(false);
        if (movimenti > 0) dopoModifica.run();
        esito.setText(movimenti == 0 ? "Nessun movimento è cambiato."
                : movimenti + (movimenti == 1 ? " movimento ha" : " movimenti hanno") + " ricevuto il documento"
                + (documentiNuovi > 0 ? ", " + documentiNuovi + (documentiNuovi == 1 ? " file archiviato" : " file archiviati") : "") + ".\n"
                + "I collegamenti diventano definitivi con Salva nella scheda Transazioni.");
        Messaggi.SuccessMessage("Raccordo documentale", movimenti == 0 ? "Nessun movimento è cambiato."
                : movimenti + (movimenti == 1 ? " movimento collegato." : " movimenti collegati."), this);
    }
}
