package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.io.File;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;

/**
 * Dialogo con cui si scrive o si corregge un versamento fatto con il modello F24 ({@link VersamentiF24}), costruito a codice.
 * Il codice tributo propone da solo l'anno di riferimento (quello dell'anno della scheda per i saldi, il successivo per gli
 * acconti) e la data della scadenza. La quietanza, se c'è, si sceglie come file e si conserva solo alla conferma: annullare non
 * lascia nessun documento nel registro.
 */
public class GUI_VersamentoF24 extends JDialog {

    private static final long serialVersionUID = 1L;
    static final DateTimeFormatter FORMATO_DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String OPZIONE_CARTELLA_QUIETANZE = "Versamenti_CartellaQuietanze";

    /** Quello che l'utente ha scritto. {@code documento} è l'id della quietanza già conservata, 0 se non c'è. */
    public record Risultato(String codice, int annoRiferimento, LocalDate data, BigDecimal importo, String nota, int documento) {
    }

    private final int annoScheda;
    private final JComboBox<Principale_Versamenti.Voce> Codice = new JComboBox<>(Principale_Versamenti.Voce.values());
    private final JTextField AnnoRiferimento = new JTextField(6);
    private final JTextField Data = new JTextField(10);
    private final JTextField Importo = new JTextField(10);
    private final JTextField Nota = new JTextField(34);
    private final JLabel Quietanza = new JLabel("Nessuna quietanza");
    private File NuovaQuietanza;
    private int DocumentoEsistente;
    private Risultato esito;
    private boolean InImpostazione;

    /**
     * @param iniziale il versamento da correggere, {@code null} per scriverne uno nuovo
     */
    public GUI_VersamentoF24(Window owner, int annoScheda, Principale_Versamenti.Versamento iniziale) {
        super(owner, iniziale == null ? "Nuovo versamento" : "Modifica il versamento", ModalityType.APPLICATION_MODAL);
        this.annoScheda = annoScheda;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        Codice.setRenderer((lista, v, i, sel, fuoco) -> {
            JLabel l = new JLabel(v == null ? "" : v.codice + " · " + v.nome);
            l.setOpaque(true);
            l.setBorder(BorderFactory.createEmptyBorder(1, 4, 1, 4));
            l.setBackground(sel ? lista.getSelectionBackground() : lista.getBackground());
            l.setForeground(sel ? lista.getSelectionForeground() : lista.getForeground());
            return l;
        });

        JPanel campi = new JPanel(new GridBagLayout());
        campi.setBorder(BorderFactory.createEmptyBorder(12, 12, 6, 12));
        int riga = 0;
        Aggiungi(campi, riga++, "Codice tributo", Codice, "Il codice con cui è stato versato nel modello F24");
        Aggiungi(campi, riga++, "Anno di riferimento", AnnoRiferimento, "L'anno d'imposta del versamento: per gli acconti è quello dell'anno dopo la dichiarazione");
        Aggiungi(campi, riga++, "Data del versamento", Data, "Giorno, mese e anno, per esempio 30/06/2026");
        Aggiungi(campi, riga++, "Importo in euro", Importo, "L'importo versato con quel codice, con i centesimi se ci sono");
        Aggiungi(campi, riga++, "Nota", Nota, "Facoltativa: per esempio la banca o il numero dell'operazione");
        JButton ScegliFile = new JButton("Scegli la quietanza");
        Icone.Imposta(ScegliFile, "Upload");
        ScegliFile.setToolTipText("Conserva la quietanza del pagamento tra i documenti, nei backup");
        JButton TogliFile = new JButton("Togli");
        Icone.Imposta(TogliFile, "Cestino");
        TogliFile.setToolTipText("Non collega nessuna quietanza a questo versamento");
        JPanel quietanza = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        quietanza.add(ScegliFile);
        quietanza.add(TogliFile);
        quietanza.add(Quietanza);
        Aggiungi(campi, riga, "Quietanza", quietanza, "");

        JButton Conferma = new JButton("Salva");
        Icone.Imposta(Conferma, "Salva");
        JButton Annulla = new JButton("Annulla");
        Icone.Imposta(Annulla, "Annulla");
        JPanel azioni = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 6));
        azioni.add(Annulla);
        azioni.add(Conferma);
        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(campi, BorderLayout.CENTER);
        getContentPane().add(azioni, BorderLayout.SOUTH);

        InImpostazione = true;
        if (iniziale != null) {
            for (Principale_Versamenti.Voce v : Principale_Versamenti.Voce.values()) {
                if (v.codice.equals(iniziale.codice())) Codice.setSelectedItem(v);
            }
            AnnoRiferimento.setText(String.valueOf(iniziale.annoRiferimento()));
            Data.setText(iniziale.data().format(FORMATO_DATA));
            Importo.setText(iniziale.importo().toPlainString());
            Nota.setText(iniziale.nota());
            DocumentoEsistente = iniziale.documento();
            AggiornaQuietanza();
        } else {
            Codice.setSelectedItem(Principale_Versamenti.Voce.SALDO_RW);
            ProponiPerCodice();
        }
        InImpostazione = false;

        Codice.addActionListener(e -> {
            if (!InImpostazione) ProponiPerCodice();
        });
        ScegliFile.addActionListener(e -> ScegliQuietanza());
        TogliFile.addActionListener(e -> {
            NuovaQuietanza = null;
            DocumentoEsistente = 0;
            AggiornaQuietanza();
        });
        Annulla.addActionListener(e -> dispose());
        Conferma.addActionListener(e -> Conferma());
        getRootPane().setDefaultButton(Conferma);
        Icone.AdattaIconeAlTema(this);
        pack();
        setLocationRelativeTo(owner);
    }

    private static void Aggiungi(JPanel p, int riga, String etichetta, java.awt.Component c, String suggerimento) {
        GridBagConstraints g = new GridBagConstraints();
        g.gridy = riga;
        g.insets = new Insets(3, 3, 3, 3);
        g.anchor = GridBagConstraints.WEST;
        JLabel l = new JLabel(etichetta);
        g.gridx = 0;
        p.add(l, g);
        g.gridx = 1;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        p.add(c, g);
        if (!suggerimento.isEmpty() && c instanceof javax.swing.JComponent jc) jc.setToolTipText(suggerimento);
    }

    /** Il codice scelto propone l'anno di riferimento e, se la data è vuota o già proposta, la scadenza ordinaria. */
    private void ProponiPerCodice() {
        Principale_Versamenti.Voce v = (Principale_Versamenti.Voce) Codice.getSelectedItem();
        if (v == null) return;
        AnnoRiferimento.setText(String.valueOf(v.annoRiferimento(annoScheda)));
        if (Data.getText().isBlank()) Data.setText(v.scadenza(annoScheda).format(FORMATO_DATA));
    }

    private void ScegliQuietanza() {
        JFileChooser fc = new JFileChooser(DatabaseH2.Pers_Opzioni_Leggi(OPZIONE_CARTELLA_QUIETANZE, ""));
        fc.setDialogTitle("Scegli la quietanza del versamento");
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File f = fc.getSelectedFile();
        DatabaseH2.Pers_Opzioni_Scrivi(OPZIONE_CARTELLA_QUIETANZE, f.getParent() == null ? "" : f.getParent());
        if (!f.isFile()) return;
        NuovaQuietanza = f;
        AggiornaQuietanza();
    }

    private void AggiornaQuietanza() {
        if (NuovaQuietanza != null) Quietanza.setText(NuovaQuietanza.getName());
        else if (DocumentoEsistente > 0) Quietanza.setText("Documento " + DocumentoEsistente);
        else Quietanza.setText("Nessuna quietanza");
    }

    /** @return l'importo scritto con la virgola o il punto, ai centesimi, {@code null} se non è un importo positivo */
    static BigDecimal LeggiImporto(String testo) {
        if (testo == null) return null;
        String t = testo.trim().replace(" ", "").replace(',', '.');
        if (t.isEmpty()) return null;
        try {
            BigDecimal b = new BigDecimal(t).setScale(2, RoundingMode.HALF_UP);
            return b.signum() > 0 ? b : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void Conferma() {
        BigDecimal importo = LeggiImporto(Importo.getText());
        LocalDate data;
        int anno;
        try {
            data = LocalDate.parse(Data.getText().trim(), FORMATO_DATA);
        } catch (DateTimeParseException e) {
            Messaggi.WarningMessage("Versamento", "La data non è valida.", "Scrivila come giorno, mese e anno, per esempio 30/06/2026.", this);
            return;
        }
        try {
            anno = Integer.parseInt(AnnoRiferimento.getText().trim());
        } catch (NumberFormatException e) {
            Messaggi.WarningMessage("Versamento", "L'anno di riferimento non è valido.", "Scrivilo con quattro cifre, per esempio 2025.", this);
            return;
        }
        if (importo == null) {
            Messaggi.WarningMessage("Versamento", "L'importo non è valido.", "Scrivi un importo maggiore di zero, per esempio 500,00.", this);
            return;
        }
        int documento = DocumentoEsistente;
        if (NuovaQuietanza != null) {
            DocumentiFonte.Registrazione reg = DocumentiFonte.Registra(NuovaQuietanza, VersamentiF24.TIPO_QUIETANZA, "Versamenti F24");
            if (reg.Id <= 0) {
                Messaggi.WarningMessage("Versamento", "La quietanza non si è potuta conservare.", "Controlla che il file si possa leggere e riprova.", this);
                return;
            }
            documento = reg.Id;
        }
        Principale_Versamenti.Voce voce = (Principale_Versamenti.Voce) Codice.getSelectedItem();
        esito = new Risultato(voce.codice, anno, data, importo, Nota.getText().trim(), documento);
        dispose();
    }

    /** @return quello che l'utente ha confermato, {@code null} se ha annullato */
    public Risultato Mostra() {
        setVisible(true);
        return esito;
    }
}
