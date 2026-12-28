package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.PulizieUI.*;

import com.giacenzecrypto.giacenze_crypto.ProfiliUtente.DatiContribuente;
import com.giacenzecrypto.giacenze_crypto.ProfiliUtente.Profilo;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.Window;
import java.io.File;
import java.io.IOException;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * La finestra <i>Nuovo profilo</i> (27/12/2026): prima erano due dialoghi uno dopo l'altro, e un nome già usato faceva perdere quello che si era scritto (B74). Qui un errore si legge accanto
 * al suo campo, e finché c'è non si può creare. Il nome non va mai nel log.
 */
final class GUI_NuovoProfilo extends JDialog {

    private static final long serialVersionUID = 1L;

    static final int VUOTO = 0, COPIA = 1, BACKUP = 2;

    private Profilo creato;

    /** @return il profilo creato, {@code null} se si è rinunciato o non è riuscito */
    static Profilo Mostra(Window owner) {
        GUI_NuovoProfilo d = new GUI_NuovoProfilo(owner);
        d.setVisible(true);
        return d.creato;
    }

    private GUI_NuovoProfilo(Window owner) {
        super(owner, "Nuovo profilo", ModalityType.APPLICATION_MODAL);
        Pannello p = new Pannello(VarStatiche.getCartellaComune(), () -> ImportUI.Riadatta(this));
        JButton annulla = ImportUI.Pulsante("Annulla", "Annulla", false, 38, this::dispose);
        p.crea.addActionListener(e -> {
            creato = p.Crea(this);
            if (creato != null) dispose();
        });
        p.scegli.addActionListener(e -> p.ScegliBackup(this));
        p.add(ImportUI.Pronto(ImportUI.Piede(null, annulla, p.crea)), BorderLayout.SOUTH);
        getRootPane().setDefaultButton(p.crea);
        ImportUI.PreparaSuMisura(this, p, 960, owner);
        SwingUtilities.invokeLater(p.nomeProfilo::requestFocusInWindow);
    }

    /** La finestra senza la finestra. */
    static final class Pannello extends JPanel {
        private static final long serialVersionUID = 1L;

        private final String comune;
        private final transient Runnable cambiato;
        final SceltaARighe daCosa;
        final JTextField nomeProfilo = new JTextField(), nome = new JTextField(), cognome = new JTextField(), codiceFiscale = new JTextField(), note = new JTextField();
        final JTextArea avvisoNome = Errore(), avvisoDati = Errore(), delBackup = OpzioniUI.Spento(" "), chiChiede = OpzioniUI.Spento(" ");
        final JButton crea = ImportUI.Pulsante("Crea il profilo", "Conferma", true, 38, () -> { }), scegli = ImportUI.Pulsante("Scegli il backup", "Ripristina", false, 34, () -> { });
        final JCheckBox aspetto = Casella("Aspetto e finestre", true), impostazioni = Casella("Opzioni di calcolo", true), emoney = Casella("E-Money Token", true), chiavi = Casella("Chiavi delle reti", true),
                chiaviCopia = Casella("Anche le chiavi degli exchange e delle reti", true);
        private final JPanel schedaCopia, schedaBackup, schedaTutto, caselle = Coppie(aspetto, impostazioni, emoney, chiavi);
        private transient File backup;
        private transient Backup_Restore.Manifest manifest;
        private boolean pronto, nomeToccato;

        Pannello(String comune, Runnable cambiato) {
            super(new BorderLayout(0, 14));
            this.comune = comune;
            this.cambiato = cambiato;
            setBorder(BorderFactory.createEmptyBorder(16, 20, 14, 20));
            daCosa = new SceltaARighe(List.of(new String[] {"Vuoto", "Senza movimenti, wallet e documenti"}, new String[] {"Copia di quello aperto", "Con quello che c'è in un suo backup"},
                    new String[] {"Da un backup", "Anche di un altro profilo o computer"}), VUOTO, i -> Mostra());
            for (JTextField f : new JTextField[] {nomeProfilo, nome, cognome, codiceFiscale, note}) f.setPreferredSize(new Dimension(150, 34));
            ImportUI.AlCambiare(nomeProfilo, () -> {
                nomeToccato = true;
                Controlla();
            });
            for (JTextField f : new JTextField[] {nome, cognome, codiceFiscale, note}) ImportUI.AlCambiare(f, this::Controlla);
            schedaCopia = MascheraUI.Scheda("Da copiare dal profilo aperto", ImportUI.InColonna(8, caselle,
                    OpzioniUI.Spento("Le chiavi degli exchange, i wallet e i gruppi non si copiano mai.")), null);
            schedaTutto = MascheraUI.Scheda("Che cosa si copia", ImportUI.InColonna(8, OpzioniUI.Spento("Movimenti, opzioni, wallet, prezzi a mano, documenti e dichiarazioni.\nI dati entrano quando lo apri la prima volta."
                    + (Principale.TransazioniCrypto_DaSalvare ? "\nI movimenti non ancora salvati non ci sono." : "")), chiaviCopia), null);
            schedaBackup = MascheraUI.Scheda("Il backup", ImportUI.InColonna(8, delBackup, SezioniUI.Fila(java.awt.FlowLayout.LEFT, 0, scegli)), null);
            JPanel campi = ImportUI.InColonna(10, MascheraUI.Campo("Nome del profilo", nomeProfilo), avvisoNome, Due(MascheraUI.Campo("Nome (facoltativo)", nome), MascheraUI.Campo("Cognome (facoltativo)", cognome)),
                    Due(MascheraUI.Campo("Codice fiscale (facoltativo)", codiceFiscale), MascheraUI.Campo("Note (facoltative)", note)), avvisoDati, schedaBackup, schedaTutto, schedaCopia);
            JPanel sinistra = new JPanel(new BorderLayout());
            sinistra.setOpaque(false);
            sinistra.add(daCosa, BorderLayout.NORTH);
            JPanel corpo = new JPanel(new BorderLayout(18, 0));
            corpo.setOpaque(false);
            corpo.add(sinistra, BorderLayout.WEST);
            corpo.add(campi, BorderLayout.CENTER);
            add(ImportUI.Pronto(corpo), BorderLayout.CENTER);
            sinistra.setPreferredSize(new Dimension(320, sinistra.getPreferredSize().height));
            pronto = true;
            Mostra();
        }

        static JTextArea Errore() {
            JTextArea a = GUI_Dashboard.TestoACapo("");
            a.setForeground(Principale_GiacenzeaData_Maschera.Rosso());
            a.setVisible(false);
            return a;
        }

        static JPanel Due(JComponent... c) {
            JPanel p = new JPanel(new GridLayout(1, 0, 12, 0));
            p.setOpaque(false);
            for (JComponent x : c) p.add(x);
            return p;
        }

        private static JPanel Coppie(JComponent... c) {
            JPanel p = new JPanel(new GridLayout(0, 2, 12, 6));
            p.setOpaque(false);
            for (JComponent x : c) p.add(x);
            return p;
        }

        private void Mostra() {
            if (!pronto) return;
            int s = daCosa.Scelta();
            //la copia parte dai dati del profilo aperto, chi crea per un'altra persona li cambia
            DatiContribuente d = ProfiliUtente.Aperto().dati();
            boolean suoi = nome.getText().equals(d.nome()) && cognome.getText().equals(d.cognome()) && codiceFiscale.getText().equals(d.codiceFiscale()), vuoti = nome.getText().isBlank()
                    && cognome.getText().isBlank() && codiceFiscale.getText().isBlank();
            if (s == COPIA && vuoti) {
                nome.setText(d.nome());
                cognome.setText(d.cognome());
                codiceFiscale.setText(d.codiceFiscale());
            } else if (s != COPIA && suoi && !vuoti) {
                nome.setText("");
                cognome.setText("");
                codiceFiscale.setText("");
            }
            String proposto = ProfiliUtente.Aperto().nome() + " (copia)";
            if (s == COPIA && nomeProfilo.getText().isBlank() && proposto.length() <= ProfiliUtente.NOME_MAX) nomeProfilo.setText(proposto);
            else if (s != COPIA && nomeProfilo.getText().equals(proposto)) nomeProfilo.setText("");
            nomeToccato = !nomeProfilo.getText().isBlank();
            schedaBackup.setVisible(s == BACKUP);
            schedaTutto.setVisible(s == COPIA);
            schedaCopia.setVisible(s != COPIA);
            //il backup ha già le sue opzioni e i suoi token
            caselle.removeAll();
            for (JCheckBox c : s == VUOTO ? List.of(aspetto, impostazioni, emoney, chiavi) : List.of(aspetto, chiavi)) caselle.add(c);
            Controlla();
        }

        /** Che cosa non va nel nome, vuoto se va bene. */
        String NomeNonVa() {
            if (nomeProfilo.getText().isBlank()) return "Scrivi un nome per il profilo.";
            String n = ProfiliUtente.NomeValido(nomeProfilo.getText());
            if (n == null) return "Il nome è più lungo di " + ProfiliUtente.NOME_MAX + " caratteri.";
            return ProfiliUtente.NomeGiaUsato(ProfiliUtente.Leggi(comune), n, null) ? "C'è già un profilo con questo nome." : "";
        }

        String DatiNonVanno() {
            try {
                Dati();
                return "";
            } catch (IOException e) {
                return e.getMessage();
            }
        }

        private DatiContribuente Dati() throws IOException {
            return ProfiliUtente.DatiValidi(nome.getText(), cognome.getText(), codiceFiscale.getText(), note.getText());
        }

        private void Controlla() {
            if (!pronto) return;
            String n = NomeNonVa(), d = DatiNonVanno();
            //un campo ancora vuoto non è un errore: lo dice il pulsante spento
            avvisoNome.setText(n);
            avvisoNome.setVisible(!n.isEmpty() && nomeToccato && !nomeProfilo.getText().isBlank());
            nomeProfilo.putClientProperty("JComponent.outline", avvisoNome.isVisible() ? "error" : null);
            avvisoDati.setText(d);
            avvisoDati.setVisible(!d.isEmpty());
            boolean manca = daCosa.Scelta() == BACKUP && backup == null;
            delBackup.setText(backup == null ? "Scegli il file da cui partire." : "Fatto il " + FunzioniDate.DataItaliana(manifest.Creato) + ", " + QuantiMovimenti(manifest.MovimentiTotali)
                    + (manifest.ChiaviApi ? " e le chiavi." : ".") + "\nI dati entrano quando apri il profilo la prima volta, il file resta dov'è.");
            crea.setEnabled(n.isEmpty() && d.isEmpty() && !manca);
            cambiato.run();
        }

        private static String QuantiMovimenti(int n) {
            return n == 1 ? "1 movimento" : Principale_SituazioneImport.Numero(n) + " movimenti";
        }

        void ScegliBackup(Window f) {
            JFileChooser fc = new JFileChooser(VarStatiche.getCartella_ArchivioBackup());
            fc.setDialogTitle("Scegli il backup da cui parte il nuovo profilo");
            fc.setFileFilter(new FileNameExtensionFilter("Backup di Giacenze Crypto (*.zip)", "zip"));
            if (fc.showOpenDialog(f) == JFileChooser.APPROVE_OPTION) Backup(fc.getSelectedFile(), f);
        }

        /** @param f {@code null} nei test */
        void Backup(File zip, Window f) {
            Backup_Restore.Manifest m = Backup_Restore.LeggiManifest(zip);
            Backup_Compatibilita.Verdetto v = m == null ? null : Backup_Compatibilita.Verifica(m);
            if (m == null || !v.Ripristinabile()) {
                if (f != null) Messaggi.WarningMessage("Nuovo profilo", m == null ? "Questo file non è un backup del programma." : "Questo backup non si può ripristinare su questa versione.", m == null ? "" : v.Descrizione(), f);
                return;
            }
            backup = zip;
            manifest = m;
            Controlla();
        }

        /** @return {@code null} se non è riuscito: l'utente l'ha già saputo */
        Profilo Crea(Window f) {
            if (!NomeNonVa().isEmpty() || !DatiNonVanno().isEmpty()) return null;
            Profilo p = null;
            File copia = null, manifestCopia = null;
            try {
                DatiContribuente dati = Dati();
                int s = daCosa.Scelta();
                if (s == COPIA) {
                    //prima il backup, che è la parte lunga: se non riesce il profilo non nasce
                    copia = BackupDelAperto(f);
                    if (copia == null) return null;
                    manifestCopia = new File(copia.getParentFile(), copia.getName().replaceAll("\\.zip$", ".json"));
                }
                p = ProfiliUtente.Crea(comune, nomeProfilo.getText(), dati);
                String cartella = ProfiliUtente.CartellaDi(comune, p);
                if (s == COPIA) ProfiliUtente.PreparaRipristino(cartella, copia, true);
                if (s == BACKUP) ProfiliUtente.PreparaRipristino(cartella, backup, false);
                ProfiliUtente.ScriviSemina(cartella, s == COPIA ? ProfiliUtente.Raccogli(true, false, false, false)
                        : ProfiliUtente.Raccogli(aspetto.isSelected(), s == VUOTO && impostazioni.isSelected(), s == VUOTO && emoney.isSelected(), chiavi.isSelected()));
                return p;
            } catch (IOException e) {
                LoggerGC.ScriviErrore(e);
                if (copia != null) copia.delete();
                if (p != null) ProfiliUtente.AnnullaCreazione(comune, p);
                if (f != null) Messaggi.WarningMessage("Nuovo profilo", "Il profilo non è stato creato", e.getMessage(), f);
                return null;
            } finally {
                //il backup della copia non resta fra quelli del profilo aperto
                if (manifestCopia != null) manifestCopia.delete();
            }
        }

        private File BackupDelAperto(Window f) {
            Backup_Restore.OpzioniBackup o = new Backup_Restore.OpzioniBackup();
            o.ChiaviApi = chiaviCopia.isSelected();
            o.CacheToken = true;
            File[] fatto = new File[1];
            Download progress = new Download();
            progress.setLocationRelativeTo(f);
            Throwable errore = progress.EseguiBloccante(() -> {
                progress.Titolo("Copia del profilo");
                progress.SetLabel("Backup del profilo aperto...");
                fatto[0] = Backup_Restore.Esegui(o, progress);
            }, "la copia del profilo", f);
            if (errore == null && fatto[0] == null) Messaggi.WarningMessage("Nuovo profilo", "Il profilo non è stato creato", "Il backup del profilo aperto non è stato completato.", f);
            return errore == null ? fatto[0] : null;
        }
    }
}
