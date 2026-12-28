package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.io.File;
import java.math.BigDecimal;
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

    /**
     * Quello che l'utente ha scritto.
     *
     * @param maggiorazione quanto di {@code importo} è la maggiorazione dello 0,40%, {@code null} se non c'è
     * @param documento l'id della quietanza già conservata, 0 se non c'è
     */
    public record Risultato(String codice, int annoRiferimento, LocalDate data, BigDecimal importo, BigDecimal maggiorazione, String nota,
            int documento) {
    }

    private final int annoScheda;
    private final JComboBox<Principale_Versamenti.Voce> Codice = new JComboBox<>(Principale_Versamenti.Voce.values());
    private final JTextField AnnoRiferimento = new JTextField(6);
    private final JTextField Data = new JTextField(10);
    private final JTextField Importo = new JTextField(10);
    private final JTextField Maggiorazione = new JTextField(10);
    private final JTextField Nota = new JTextField(34);
    private final JLabel Quietanza = new JLabel("Nessuna quietanza");
    private File NuovaQuietanza;
    private int DocumentoEsistente;
    private Risultato esito;
    private boolean InImpostazione;
    /** Gli altri versamenti già scritti: dicono se il primo di quel codice è stato fatto nel termine con la maggiorazione. */
    private final java.util.List<Principale_Versamenti.Versamento> Altri = new java.util.ArrayList<>();
    /** L'utente ha scritto lui la maggiorazione: la proposta non la tocca più. */
    private boolean MaggiorazioneAMano;
    /** La riga che si sta pagando con <i>Ho pagato</i>, {@code null} negli altri casi: propone l'importo per il giorno scritto. */
    private Principale_Versamenti.Riga DaPagare;
    /** L'importo proposto per ultimo: finché il campo lo mostra segue la data, poi è una scelta dell'utente. */
    private String ImportoProposto = "";

    /**
     * @param iniziale il versamento da correggere, {@code null} per scriverne uno nuovo
     */
    public GUI_VersamentoF24(Window owner, int annoScheda, Principale_Versamenti.Versamento iniziale) {
        super(owner, iniziale == null ? "Nuovo versamento" : "Modifica il versamento", ModalityType.APPLICATION_MODAL);
        this.annoScheda = annoScheda;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        for (Principale_Versamenti.Versamento v : VersamentiF24.Leggi()) {
            if (iniziale == null || v.id() != iniziale.id()) Altri.add(v);
        }

        Codice.setRenderer((lista, v, i, sel, fuoco) -> {
            JLabel l = new JLabel(v == null ? "" : v.codice + " · " + v.nome);
            l.setFont(lista.getFont());
            l.setOpaque(true);
            l.setBorder(BorderFactory.createEmptyBorder(1, 4, 1, 4));
            l.setBackground(sel ? lista.getSelectionBackground() : lista.getBackground());
            l.setForeground(sel ? lista.getSelectionForeground() : lista.getForeground());
            return l;
        });

        JPanel campi = new JPanel(new GridBagLayout());
        campi.setBorder(BorderFactory.createEmptyBorder(12, 12, 6, 12));
        int riga = 0;
        JPanel codice = new JPanel(new BorderLayout(6, 0));
        codice.add(Codice, BorderLayout.CENTER);
        codice.add(InfoRigo.Icona(() -> "Codice tributo " + CodiceScelto(), this::TestoCodice), BorderLayout.EAST);
        Aggiungi(campi, riga++, "Codice tributo", codice, "");
        JPanel anno = new JPanel(new BorderLayout(6, 0));
        anno.add(AnnoRiferimento, BorderLayout.CENTER);
        anno.add(InfoRigo.Icona("Anno di riferimento", SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.ANNO_RIFERIMENTO, annoScheda)), BorderLayout.EAST);
        Aggiungi(campi, riga++, "Anno di riferimento", anno, "");
        AnnoRiferimento.setToolTipText(SpiegazioniRighi.Html(SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.ANNO_RIFERIMENTO, annoScheda)));
        Aggiungi(campi, riga++, "Data del versamento", Data, "Giorno, mese e anno, per esempio 30/06/2026");
        Aggiungi(campi, riga++, "Importo in euro", Importo, "Tutto l'importo versato con quel codice, con i centesimi se ci sono, per esempio 1234,56");
        JPanel maggiorazione = new JPanel(new BorderLayout(6, 0));
        maggiorazione.add(Maggiorazione, BorderLayout.CENTER);
        String testoMaggiorazione = SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.MAGGIORAZIONE, annoScheda);
        maggiorazione.add(InfoRigo.Icona(SpiegazioniRighi.Nome(SpiegazioniRighi.Voce.MAGGIORAZIONE, annoScheda), testoMaggiorazione), BorderLayout.EAST);
        Maggiorazione.setToolTipText(SpiegazioniRighi.Html(testoMaggiorazione));
        Aggiungi(campi, riga++, "Di cui maggiorazione 0,40%", maggiorazione, "");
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
            Importo.setText(FormatoNumeri.PerCampo(iniziale.importo()));
            BigDecimal scritta = iniziale.maggiorazione() == null ? BigDecimal.ZERO : iniziale.maggiorazione();
            Maggiorazione.setText(scritta.signum() == 0 ? "" : FormatoNumeri.PerCampo(scritta));
            //se è quella che la scheda proporrebbe continua a seguire data e importo, altrimenti è una scelta dell'utente
            MaggiorazioneAMano = scritta.compareTo(Principale_Versamenti.MaggiorazioneProposta(iniziale.codice(), iniziale.annoRiferimento(),
                    iniziale.data(), iniziale.importo(), Altri)) != 0;
            Nota.setText(iniziale.nota());
            DocumentoEsistente = iniziale.documento();
            AggiornaQuietanza();
        } else {
            Codice.setSelectedItem(Principale_Versamenti.Voce.SALDO_RW);
            ProponiPerCodice();
        }
        InImpostazione = false;

        Codice.addActionListener(e -> {
            Codice.setToolTipText(SpiegazioniRighi.Html(TestoCodice()));
            if (!InImpostazione) ProponiPerCodice();
            ProponiMaggiorazione();
        });
        QuandoCambia(Importo, this::ProponiMaggiorazione);
        QuandoCambia(Data, () -> {
            ProponiImporto();
            ProponiMaggiorazione();
        });
        QuandoCambia(AnnoRiferimento, this::ProponiMaggiorazione);
        QuandoCambia(Maggiorazione, () -> {
            if (!InImpostazione) MaggiorazioneAMano = true;
        });
        Codice.setToolTipText(SpiegazioniRighi.Html(TestoCodice()));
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
        MascheraUI.CaratteriDaDialogo(getContentPane());
        pack();
        setLocationRelativeTo(owner);
    }

    /**
     * Il versamento di una riga che resta da pagare, con codice, anno, giorno e importo già scritti: il pulsante <i>Ho pagato</i>.
     *
     * @param oggi il giorno della valutazione
     */
    static GUI_VersamentoF24 PerRiga(Window owner, int annoScheda, Principale_Versamenti.Riga riga, LocalDate oggi) {
        GUI_VersamentoF24 d = new GUI_VersamentoF24(owner, annoScheda, null);
        d.InImpostazione = true;
        d.Codice.setSelectedItem(riga.voce());
        d.AnnoRiferimento.setText(String.valueOf(riga.annoRiferimento()));
        d.Data.setText(Principale_VersamentiVista.DataProposta(riga, oggi).format(FORMATO_DATA));
        d.DaPagare = riga;
        d.InImpostazione = false;
        d.ProponiImporto();
        d.ProponiMaggiorazione();
        return d;
    }

    /** Riscrive l'importo della riga da pagare quando cambia la data, finché l'utente non ne scrive uno suo. */
    private void ProponiImporto() {
        if (DaPagare == null || InImpostazione || !Importo.getText().equals(ImportoProposto)) return;
        if (Codice.getSelectedItem() != DaPagare.voce()) return;
        try {
            ImportoProposto = FormatoNumeri.PerCampo(Principale_VersamentiVista.ImportoProposto(DaPagare, LocalDate.parse(Data.getText().trim(), FORMATO_DATA)));
            Importo.setText(ImportoProposto);
        } catch (DateTimeParseException e) {
            //data ancora a metà: resta l'importo di prima
        }
    }

    private String CodiceScelto() {
        Principale_Versamenti.Voce v = (Principale_Versamenti.Voce) Codice.getSelectedItem();
        return v == null ? "" : v.codice;
    }

    /** @return che cosa versa il codice scelto */
    private String TestoCodice() {
        String t = SpiegazioniRighi.Codice(CodiceScelto());
        return t == null ? SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.CODICE_TRIBUTO, annoScheda) : t;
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

    private static void QuandoCambia(JTextField campo, Runnable azione) {
        campo.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                azione.run();
            }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                azione.run();
            }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                azione.run();
            }
        });
    }

    /** Ricalcola la maggiorazione da codice, anno, data e importo, finché l'utente non la scrive lui. */
    private void ProponiMaggiorazione() {
        if (MaggiorazioneAMano || InImpostazione) return;
        BigDecimal proposta = BigDecimal.ZERO;
        try {
            proposta = Principale_Versamenti.MaggiorazioneProposta(CodiceScelto(), Integer.parseInt(AnnoRiferimento.getText().trim()),
                    LocalDate.parse(Data.getText().trim(), FORMATO_DATA), LeggiImporto(Importo.getText()), Altri);
        } catch (NumberFormatException | DateTimeParseException e) {
            //anno o data ancora a metà: per adesso nessuna proposta
        }
        InImpostazione = true;
        try {
            Maggiorazione.setText(proposta.signum() == 0 ? "" : FormatoNumeri.PerCampo(proposta));
        } finally {
            InImpostazione = false;
        }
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

    /** @return l'importo scritto in formato italiano, ai centesimi, {@code null} se non è un importo maggiore di zero */
    static BigDecimal LeggiImporto(String testo) {
        BigDecimal b = FormatoNumeri.Leggi(testo);
        return b == null || b.signum() <= 0 ? null : b;
    }

    private void Conferma() {
        //un importo diverso da quello letto fino a qui può riproporre la maggiorazione: prima la si rivede
        NumeroDubbio.Esito dubbio = NumeroDubbio.Chiarisci(Importo, true, this);
        if (dubbio == NumeroDubbio.Esito.ANNULLATO || dubbio == NumeroDubbio.Esito.CAMBIATO && !Maggiorazione.getText().isBlank()) return;
        if (NumeroDubbio.Chiarisci(Maggiorazione, true, this) == NumeroDubbio.Esito.ANNULLATO) return;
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
            Messaggi.WarningMessage("Versamento", "L'importo non è valido.", "Scrivi un importo maggiore di zero, per esempio 1234,56.", this);
            return;
        }
        BigDecimal maggiorazione = Maggiorazione.getText().isBlank() ? BigDecimal.ZERO : FormatoNumeri.LeggiNonNegativo(Maggiorazione.getText());
        if (maggiorazione == null || maggiorazione.compareTo(importo) >= 0) {
            Messaggi.WarningMessage("Versamento", "La maggiorazione non è valida.",
                    "È la parte dell'importo che corrisponde allo 0,40%, per esempio 4,00 su 1004,00. Lascia il campo vuoto se non c'è.", this);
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
        esito = new Risultato(voce.codice, anno, data, importo, maggiorazione.signum() == 0 ? null : maggiorazione, Nota.getText().trim(), documento);
        dispose();
    }

    /** @return quello che l'utente ha confermato, {@code null} se ha annullato */
    public Risultato Mostra() {
        setVisible(true);
        return esito;
    }
}
