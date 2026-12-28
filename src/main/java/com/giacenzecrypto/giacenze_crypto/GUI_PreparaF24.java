package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * Dialogo con cui si crea il PDF del modello F24 dalla scheda «Versamenti», costruito a codice.
 *
 * <p>Si sceglie il giorno in cui si versa: entro la scadenza ordinaria il modello porta i soli tributi, dopo porta anche la sanzione
 * ridotta e gli interessi del ravvedimento ({@link Principale_Ravvedimento}), un modello per scadenza e anno di riferimento. Quello
 * che non entra si elenca con il motivo.
 *
 * <p>Codice fiscale, cognome e nome si propongono dal profilo aperto e si possono correggere nel dialogo senza salvarli. Gli altri dati
 * anagrafici e il domicilio fiscale vengono dal profilo ({@link ProfiliUtente.DatiAnagrafici}) e, se mancano, restano in bianco sul
 * modulo. Nessuno di questi dati va nel log.
 */
public class GUI_PreparaF24 extends JDialog {

    private static final long serialVersionUID = 1L;
    private static final String OPZIONE_CARTELLA_F24 = "Versamenti_CartellaF24";
    private static final DateTimeFormatter DATA_FILE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final List<Principale_Versamenti.Riga> righe;
    private final int anno;
    private final LocalDate oggi;
    private Principale_Versamenti.Preparazione preparazione = new Principale_Versamenti.Preparazione(List.of(), List.of());
    private final JTextField DataVersamento = new JTextField(10);
    private final JComboBox<String> Modello = new JComboBox<>();
    private final JTextArea Riepilogo = new JTextArea(9, 70);
    private final JTextField CodiceFiscale = new JTextField(18);
    private final JTextField Cognome = new JTextField(22);
    private final JTextField Nome = new JTextField(18);
    private final JLabel DatiProfilo = new JLabel(" ");
    private final javax.swing.JCheckBox SottoMinimo = new javax.swing.JCheckBox("Scrivi anche sanzione e interessi sotto 1,03 euro");
    private final JButton Crea = new JButton("Crea il PDF");
    private ProfiliUtente.DatiContribuente DatiDelProfilo = ProfiliUtente.DatiContribuente.VUOTI;
    private File Modulo = Principale_F24Pdf.ModuloPredefinito();
    private boolean creato;
    private boolean InAggiornamento;

    public GUI_PreparaF24(Window owner, int anno, List<Principale_Versamenti.Riga> righe, LocalDate oggi) {
        super(owner, "Prepara l'F24", ModalityType.APPLICATION_MODAL);
        this.righe = righe;
        this.anno = anno;
        this.oggi = oggi;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel nord = new JPanel(new BorderLayout(0, 6));
        nord.setBorder(BorderFactory.createEmptyBorder(10, 12, 4, 12));
        nord.add(GUI_Dashboard.TestoACapo("Il modello F24 ordinario compilato per le imposte sulle cripto-attività, sopra il modulo ufficiale dell'Agenzia delle entrate."
                + "\nScegli il giorno in cui versi: nei termini il modello porta i soli tributi."
                + "\nEntro 30 giorni dalla scadenza il saldo e il primo acconto si versano con la maggiorazione dello 0,40%, senza sanzione."
                + "\nPassato anche quel termine servono sanzione ridotta e interessi del ravvedimento.\nSe non hai versato niente il ritardo si conta dalla scadenza ordinaria, senza lo 0,40%."
                + "\nIl ravvedimento vale solo se la violazione non è già stata constatata e non sono iniziati controlli."
                + "\nCredito e spazi della banca restano in bianco, da scrivere a mano."
                + "\nPrima di versare conviene riscontrare gli importi con un professionista."), BorderLayout.NORTH);

        JPanel centro = new JPanel(new GridBagLayout());
        centro.setBorder(BorderFactory.createEmptyBorder(4, 12, 4, 12));
        int riga = 0;
        Campo(centro, riga++, "Giorno del versamento", DataVersamento);
        Campo(centro, riga++, "Modello", Modello);
        SottoMinimo.setToolTipText("Nessuna fonte ufficiale dice come trattare una sanzione o degli interessi sotto il minimo di 1,03 euro per rigo. "
                + "Spuntata, si scrive l'importo calcolato, che è la prassi più citata ma non è confermata");
        Campo(centro, riga++, "", SottoMinimo);
        Riepilogo.setEditable(false);
        Riepilogo.setLineWrap(true);
        Riepilogo.setWrapStyleWord(true);
        Riepilogo.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0;
        g.gridy = riga++;
        g.gridwidth = 2;
        g.fill = GridBagConstraints.BOTH;
        g.weightx = 1;
        g.weighty = 1;
        g.insets = new Insets(6, 3, 6, 3);
        JScrollPane sp = new JScrollPane(Riepilogo);
        sp.setBorder(BorderFactory.createTitledBorder("Righi del modello"));
        centro.add(sp, g);
        Campo(centro, riga++, "Codice fiscale", CodiceFiscale);
        Campo(centro, riga++, "Cognome", Cognome);
        Campo(centro, riga++, "Nome", Nome);
        Campo(centro, riga, "Altri dati", DatiProfilo);

        Icone.Imposta(Crea, "PDF");
        Crea.setToolTipText("Sceglie dove salvare il PDF del modello e lo apre");
        JButton chiudi = new JButton("Chiudi");
        Icone.Imposta(chiudi, "Annulla");
        JPanel azioni = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 6));
        azioni.add(chiudi);
        azioni.add(Crea);

        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(nord, BorderLayout.NORTH);
        getContentPane().add(centro, BorderLayout.CENTER);
        getContentPane().add(azioni, BorderLayout.SOUTH);

        //Dal profilo aperto, se c'è: i dati non vanno mai nel log
        try {
            DatiDelProfilo = ProfiliUtente.Aperto().dati();
            CodiceFiscale.setText(DatiDelProfilo.codiceFiscale());
            Cognome.setText(DatiDelProfilo.cognome());
            Nome.setText(DatiDelProfilo.nome());
        } catch (RuntimeException e) {
            // nessun profilo aperto: campi in bianco
        }
        DatiProfilo.setText(DescriviAnagrafica(DatiDelProfilo.anagrafica()));

        DataVersamento.setText(oggi.format(GUI_VersamentoF24.FORMATO_DATA));
        DataVersamento.setToolTipText("Giorno, mese e anno, per esempio 30/06/2026. Non prima di oggi");
        DataVersamento.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                Ricalcola();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                Ricalcola();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                Ricalcola();
            }
        });
        Modello.addActionListener(e -> {
            if (!InAggiornamento) AggiornaRiepilogo();
        });
        SottoMinimo.addActionListener(e -> Ricalcola());
        Crea.addActionListener(e -> Crea());
        chiudi.addActionListener(e -> dispose());
        Ricalcola();
        Icone.AdattaIconeAlTema(this);
        setMinimumSize(new java.awt.Dimension(780, 640));
        pack();
        setLocationRelativeTo(owner);
    }

    /**
     * Che cosa versa ogni codice del modello e che cosa vogliono dire anno e rateazione, per chi non conosce i righi.
     *
     * @return il blocco da mettere sotto il totale, vuoto se non c'è nessun rigo
     */
    static String ComeSiLeggono(List<Principale_Versamenti.RigoF24> righi) {
        if (righi == null || righi.isEmpty()) return "";
        StringBuilder sb = new StringBuilder("\nCome si leggono i righi:\n");
        java.util.Set<String> visti = new java.util.LinkedHashSet<>();
        boolean conRateazione = false;
        for (Principale_Versamenti.RigoF24 r : righi) {
            if (!r.rateazione().isEmpty()) conRateazione = true;
            if (!visti.add(r.codice())) continue;
            String t = SpiegazioniRighi.Codice(r.codice());
            if (t != null) sb.append("  ").append(SpiegazioniRighi.PrimaFrase(t)).append('\n');
        }
        sb.append("  Anno: ").append(SpiegazioniRighi.PrimaFrase(SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.ANNO_RIFERIMENTO, 0))
                .replaceFirst("^L'", "l'")).append('\n');
        if (conRateazione) sb.append("  Rateazione 0101: versamento in un'unica soluzione, senza rate mensili.\n");
        return sb.toString();
    }

    private static void Campo(JPanel p, int riga, String etichetta, java.awt.Component c) {
        GridBagConstraints g = new GridBagConstraints();
        g.gridy = riga;
        g.insets = new Insets(3, 3, 3, 3);
        g.anchor = GridBagConstraints.WEST;
        g.gridx = 0;
        p.add(new JLabel(etichetta), g);
        g.gridx = 1;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        p.add(c, g);
    }

    /** Una riga che dice quali dati anagrafici e di domicilio il profilo ha, senza mostrarli. */
    static String DescriviAnagrafica(ProfiliUtente.DatiAnagrafici a) {
        List<String> mancano = new java.util.ArrayList<>();
        if (a.nascita() == null) mancano.add("data di nascita");
        if (a.sesso().isEmpty()) mancano.add("sesso");
        if (a.comuneNascita().isEmpty() || a.provinciaNascita().isEmpty()) mancano.add("luogo di nascita");
        if (a.comuneDomicilio().isEmpty() || a.provinciaDomicilio().isEmpty() || a.indirizzo().isEmpty()) mancano.add("domicilio fiscale");
        return mancano.isEmpty() ? "Nascita, sesso e domicilio fiscale dal profilo aperto."
                : "Dal profilo aperto. Mancano e restano in bianco: " + String.join(", ", mancano)
                + ". Si scrivono in Opzioni, Profili, con Completa i dati.";
    }

    /** Legge il giorno del versamento e ricalcola i modelli: un giorno non valido o precedente a oggi non ne produce. */
    private void Ricalcola() {
        LocalDate pagamento;
        try {
            pagamento = LocalDate.parse(DataVersamento.getText().trim(), GUI_VersamentoF24.FORMATO_DATA);
        } catch (DateTimeParseException e) {
            Svuota("Scrivi il giorno del versamento come giorno, mese e anno, per esempio 30/06/2026.");
            return;
        }
        if (pagamento.isBefore(oggi)) {
            Svuota("Il giorno del versamento non può essere precedente a oggi. Un versamento già fatto si scrive con Aggiungi un versamento.");
            return;
        }
        preparazione = Principale_Versamenti.PreparaModelli(righe, pagamento, SottoMinimo.isSelected());
        InAggiornamento = true;
        try {
            Modello.removeAllItems();
            for (Principale_Versamenti.Modello m : preparazione.modelli()) {
                StringBuilder sb = new StringBuilder("Scadenza " + m.scadenza().format(GUI_VersamentoF24.FORMATO_DATA) + " · codici");
                for (Principale_Versamenti.RigoF24 r : m.righiF24()) sb.append(' ').append(r.codice());
                if (m.ravvedimento()) sb.append(" · con ravvedimento");
                else if (m.maggiorazione()) sb.append(" · con maggiorazione 0,40%");
                Modello.addItem(sb.toString());
            }
        } finally {
            InAggiornamento = false;
        }
        AggiornaRiepilogo();
    }

    private void Svuota(String messaggio) {
        preparazione = new Principale_Versamenti.Preparazione(List.of(), List.of());
        InAggiornamento = true;
        try {
            Modello.removeAllItems();
        } finally {
            InAggiornamento = false;
        }
        Riepilogo.setText(messaggio + "\n");
        Crea.setEnabled(false);
    }

    private Principale_Versamenti.Modello Scelto() {
        int i = Modello.getSelectedIndex();
        return i < 0 || i >= preparazione.modelli().size() ? null : preparazione.modelli().get(i);
    }

    private void AggiornaRiepilogo() {
        StringBuilder sb = new StringBuilder();
        Principale_Versamenti.Modello m = Scelto();
        if (m == null) {
            sb.append("Per il giorno scelto non c'è nessun rigo da versare, quindi non c'è un modello da preparare.\n");
        } else {
            for (Principale_Versamenti.RigoF24 r : m.righiF24()) {
                sb.append(r.codice()).append("  anno ").append(r.annoRiferimento())
                        .append(r.rateazione().isEmpty() ? "" : "  rateazione " + r.rateazione())
                        .append("  ").append(Principale_F24Pdf.Euro(r.importo())).append(" euro  ").append(r.descrizione()).append('\n');
            }
            sb.append("Totale ").append(Principale_F24Pdf.Euro(m.totale())).append(" euro\n");
            sb.append(ComeSiLeggono(m.righiF24()));
            if (m.maggiorazione() && !m.ravvedimento()) {
                sb.append("\nVersamento entro il ").append(m.righe().get(0).scadenzaLunga().format(GUI_VersamentoF24.FORMATO_DATA))
                        .append(", trenta giorni dopo la scadenza: le somme sono maggiorate dello 0,40% a titolo di interesse corrispettivo.")
                        .append(" La maggiorazione è parte del tributo e sta nello stesso rigo, con lo stesso codice. Non c'è sanzione.\n");
            }
            if (m.ravvedimento()) {
                if (m.maggiorazione()) {
                    sb.append("\nIl primo versamento è stato fatto nel termine con la maggiorazione dello 0,40%, scaduto il ").append(m.scadenza().format(GUI_VersamentoF24.FORMATO_DATA))
                            .append(". Per quello che resta il ritardo si conta da quel giorno, e sanzione e interessi si calcolano sulla somma maggiorata, che sta nel rigo del tributo (Circolare 27/E del 2013).\n");
                } else if (m.righe().get(0).scadenzaLunga() != null) {
                    sb.append("\nIl ritardo si conta dalla scadenza ordinaria del ").append(m.scadenza().format(GUI_VersamentoF24.FORMATO_DATA))
                            .append(", senza la maggiorazione dello 0,40%, perché nel termine lungo non è stato fatto il primo versamento (Circolare 27/E del 2013).\n");
                }
                sb.append("\nRavvedimento, versamento il ").append(m.pagamento().format(GUI_VersamentoF24.FORMATO_DATA)).append(":\n");
                for (Principale_Ravvedimento.Calcolo c : m.calcoli()) {
                    sb.append("  ").append(c.giorni()).append(c.giorni() == 1 ? " giorno" : " giorni").append(" di ritardo su ")
                            .append(Principale_F24Pdf.Euro(c.imposta())).append(" euro, ").append(c.fascia()).append(".\n");
                }
                sb.append("I codici ").append(Principale_Ravvedimento.CODICE_SANZIONE).append(" e ").append(Principale_Ravvedimento.CODICE_INTERESSI)
                        .append(" sono quelli della tabella ufficiale per le altre imposte sui redditi e le altre imposte sostitutive.")
                        .append(" Per il bollo sulle cripto-attività non c'è un codice dedicato e l'abbinamento non è confermato da una fonte ufficiale.\n");
            }
        }
        if (!preparazione.escluse().isEmpty()) {
            sb.append("\nNon entrano:\n");
            for (Principale_Versamenti.Esclusa e : preparazione.escluse()) {
                sb.append(e.riga().voce().codice).append("  ").append(e.riga().voce().nome).append(": ").append(e.motivo()).append('\n');
            }
        }
        Riepilogo.setText(sb.toString());
        Riepilogo.setCaretPosition(0);
        Crea.setEnabled(m != null);
    }

    private void Crea() {
        Principale_Versamenti.Modello m = Scelto();
        if (m == null) return;
        JFileChooser fc = new JFileChooser(DatabaseH2.Pers_Opzioni_Leggi(OPZIONE_CARTELLA_F24, ""));
        fc.setDialogTitle("Dove salvare il modello F24");
        fc.setSelectedFile(new File(fc.getCurrentDirectory(), "F24_" + anno + "_" + m.scadenza().format(DATA_FILE)
                + (m.ravvedimento() ? "_ravvedimento" : "") + ".pdf"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File dest = fc.getSelectedFile();
        if (!dest.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".pdf")) dest = new File(dest.getPath() + ".pdf");
        DatabaseH2.Pers_Opzioni_Scrivi(OPZIONE_CARTELLA_F24, dest.getParent() == null ? "" : dest.getParent());
        if (dest.exists()) {
            AppDialog.DialogResult r = AppDialog.builder(this).windowTitle("Il file esiste già").bodyTitle("Sostituire il file?").showTitleInBody(true)
                    .theme().type(AppDialog.DialogType.WARNING).message("")
                    .details("Esiste già un file con questo nome nella cartella scelta.<br>Se prosegui viene sostituito.")
                    .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                    .action(AppDialog.DialogAction.builder("sostituisci", "Sostituisci").role(AppDialog.ActionRole.PRIMARY).build())
                    .showDialog();
            if (r == null || !r.isAction("sostituisci")) return;
        }
        //I dati del profilo, con codice fiscale, cognome e nome come sono nei campi
        ProfiliUtente.DatiAnagrafici a = DatiDelProfilo.anagrafica();
        Principale_F24Pdf.Contribuente contribuente = new Principale_F24Pdf.Contribuente(CodiceFiscale.getText(), Cognome.getText(),
                Nome.getText(), a.nascita(), a.sesso(), a.comuneNascita(), a.provinciaNascita(), a.comuneDomicilio(),
                a.provinciaDomicilio(), a.indirizzo());
        try {
            Principale_F24Pdf.Scrivi(Modulo, dest, contribuente, m.righiF24());
        } catch (IllegalArgumentException | IOException e) {
            Messaggi.WarningMessage("Prepara l'F24", "Il modello non si è potuto creare.", e.getMessage(), this);
            return;
        }
        creato = true;
        boolean aperto = false;
        try {
            if (java.awt.Desktop.isDesktopSupported()) {
                java.awt.Desktop.getDesktop().open(dest);
                aperto = true;
            }
        } catch (IOException | RuntimeException e) {
            // il file c'è comunque
        }
        Messaggi.InfoMessage("Prepara l'F24", "Il modello è stato creato.",
                "Il file è in " + dest.getParent() + (aperto ? "." : ".<br>Non si è potuto aprire in automatico."), this);
    }

    /** @return {@code true} se è stato creato almeno un PDF */
    boolean Creato() {
        return creato;
    }

    /** @return i modelli del giorno scelto, per le prove */
    Principale_Versamenti.Preparazione Preparazione() {
        return preparazione;
    }

    /** Il modulo da usare al posto di quello nella cartella {@code Immagini/}: serve alle prove. */
    void ImpostaModulo(File modulo) {
        this.Modulo = modulo;
    }

    /** Fissa i dati del profilo da usare, per le prove. */
    void ImpostaDatiProfilo(ProfiliUtente.DatiContribuente dati) {
        DatiDelProfilo = dati;
        CodiceFiscale.setText(dati.codiceFiscale());
        Cognome.setText(dati.cognome());
        Nome.setText(dati.nome());
        DatiProfilo.setText(DescriviAnagrafica(dati.anagrafica()));
    }
}
