package com.giacenzecrypto.giacenze_crypto;

import java.awt.Window;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.JFileChooser;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * Le operazioni della pagina <i>Backup e ripristino</i> ({@link GUI_Backup_Pannello}), con la finestra di avanzamento e i messaggi quando qualcosa non riesce.
 *
 * <p>Segue lo schema delle altre estrazioni ({@code Principale_DocumentiFonte},
 * {@code Principale_GiacenzeaData}) : metodi {@code public static}, nessun campo Swing, nessun
 * riferimento a {@link Principale}, la {@code Window} per i dialoghi passata dal chiamante. Il motore
 * vero è {@link Backup_Restore}, i testi della pagina sono in {@link Principale_BackupVista}, le scelte dell'utente in {@link GUI_FaiBackup} e {@link GUI_RipristinaBackup}.
 */
public class Principale_Backup {

    /** Ultima cartella scelta per esportare o importare un archivio, ricordata in {@code personale.mv.db} */
    private static final String OPZIONE_CARTELLA = "Backup_CartellaEsterna";

    // =================================================================================================
    // ESECUZIONE DEL BACKUP
    // =================================================================================================
    /**
     * Fa un backup con le scelte dell'utente, con barra di avanzamento.
     *
     * <p>La finestra {@link Download} resta aperta e modale per tutta la durata, con il lavoro su un
     * thread separato: l'esportazione dei prezzi completi può durare minuti e l'interfaccia non deve
     * sembrare bloccata.
     *
     * @param owner finestra proprietaria dei dialoghi
     * @return il file creato, {@code null} se l'operazione è stata interrotta o è fallita (e il messaggio l'ha già detto)
     */
    static File EseguiBackup(Backup_Restore.OpzioniBackup opz, Window owner) {
        final File[] creato = new File[1];
        Download progress = new Download();
        progress.setLocationRelativeTo(owner);
        //Se il backup lancia un'eccezione il dialogo si chiude comunque e creato[0] resta null: segue l'avviso
        progress.EseguiBloccante(() -> {
            progress.Titolo("Backup in corso");
            progress.SetLabel("Preparazione...");
            creato[0] = Backup_Restore.Esegui(opz, progress);
        });
        if (creato[0] == null) {
            Messaggi.WarningMessage("Backup",
                    "Il backup non è stato completato.",
                    "L'operazione è stata interrotta, oppure il file non si è potuto scrivere: può mancare lo spazio.<br>"
                    + "La parte già scritta è stata eliminata, nell'elenco non compare niente di incompleto.",
                    owner);
        }
        return creato[0];
    }

    /**
     * Un backup che il programma fa da solo prima di un'operazione delicata, riletto fino in fondo.
     *
     * @param nota   perché l'ha fatto
     * @param chiavi anche le chiavi API, se l'operazione può sostituirle
     * @return {@code null} se non è riuscito: chi chiama si ferma e lo dice
     */
    static File BackupDelProgramma(Window owner, String nota, boolean chiavi) {
        final File[] creato = new File[1];
        Download progress = new Download();
        progress.setLocationRelativeTo(owner);
        progress.NascondiInterrompi();
        progress.EseguiBloccante(() -> {
            progress.Titolo("Backup in corso");
            progress.SetLabel("Backup di com'è adesso...");
            creato[0] = Sicurezza(nota, chiavi);
        });
        return creato[0];
    }

    private static File Sicurezza(String nota, boolean chiavi) {
        Backup_Restore.OpzioniBackup o = new Backup_Restore.OpzioniBackup();
        o.Automatico = true;
        o.ChiaviApi = chiavi;
        //Anche i token già controllati: il ripristino li sostituisce, e ricostruirli costa una interrogazione per token a GoPlusLabs e a Helius
        o.CacheToken = true;
        o.Nota = nota;
        File f = Backup_Restore.Esegui(o, null);
        if (f == null) return null;
        Backup_Restore.Controllo c = Backup_Restore.Controlla(f);
        if (c.Integro()) return f;
        LoggerGC.ScriviErrore("Backup del programma scartato: " + c.errore());
        Backup_Restore.Elimina(f);
        return null;
    }

    // =================================================================================================
    // RIPRISTINO
    // =================================================================================================
    /**
     * Controlla l'archivio, fa il backup di com'è adesso e ripristina i gruppi scelti. <b>Senza quel backup non si tocca niente</b>: fino alla 1.0.67 se non riusciva il ripristino andava avanti lo
     * stesso, senza dirlo (B45).
     *
     * <p>Non ricarica niente : al ritorno tocca al chiamante rileggere i movimenti, invalidare le cache
     * del motore incrementale e rifare i calcoli. La sequenza è documentata in
     * {@code nocommit/Documentazione/Analisi_Backup_Ripristino.md} §7.4 e sta in {@code Principale} perché
     * la funzione che ricarica {@code MappaCryptoWallet} è privata di quella classe.
     *
     * @param m archivio da ripristinare, già giudicato compatibile
     * @param gruppi le scelte dell'utente
     * @param owner finestra proprietaria dei dialoghi
     * @return l'esito con il backup di prima in {@code Sicurezza}, {@code null} se non è cambiato niente o se un errore l'ha interrotto (e il messaggio l'ha già detto)
     */
    static Backup_Restore.EsitoRipristino Ripristina(Backup_Restore.Manifest m, Set<Backup_Restore.Gruppo> gruppi, Window owner) {
        if (gruppi == null || gruppi.isEmpty()) {
            return null;
        }
        final Backup_Restore.EsitoRipristino[] esito = new Backup_Restore.EsitoRipristino[1];
        final String[] fermo = new String[1];
        Download progress = new Download();
        progress.setLocationRelativeTo(owner);
        progress.NascondiInterrompi();
        Throwable errore = progress.EseguiBloccante(() -> {
            progress.Titolo("Ripristino in corso");
            progress.SetLabel("Controllo del backup...");
            Backup_Restore.Controllo c = Backup_Restore.Controlla(m.Archivio);
            if (!c.Integro()) {
                fermo[0] = "Il backup non si legge tutto. " + c.errore();
                return;
            }
            progress.SetLabel("Backup di com'è adesso...");
            File sicurezza = Sicurezza("Prima di ripristinare il backup del " + Principale_BackupVista.Data(m.Creato), true);
            if (sicurezza == null) {
                fermo[0] = "Il backup di com'è adesso non è riuscito: può mancare lo spazio, o il permesso di scrivere.";
                return;
            }
            progress.SetLabel("Ripristino dei dati...");
            esito[0] = Backup_Restore.Ripristina(m.Archivio, gruppi, progress);
            esito[0].Sicurezza = sicurezza;
        }, "il ripristino del backup", owner);
        if (fermo[0] != null) {
            Messaggi.WarningMessage("Ripristino", "Non è cambiato niente", fermo[0] + "<br>Senza, il programma non ripristina.<br>Il dettaglio è nel log.", owner);
            return null;
        }
        //Un errore a metà lascia l'archivio in uno stato che solo il backup di prima sa riportare indietro
        //(il dialogo ha già avvisato): non si finge un ripristino riuscito
        return errore == null ? esito[0] : null;
    }

    // =================================================================================================
    // ESPORTA / IMPORTA / ELIMINA
    // =================================================================================================
    /**
     * Copia un archivio in una cartella a scelta.
     * @return {@code true} se la copia è riuscita
     */
    public static boolean EsportaBackup(File Zip, Window owner) {
        if (Zip == null) {
            return false;
        }
        JFileChooser fc = new JFileChooser(DatabaseH2.Pers_Opzioni_Leggi(OPZIONE_CARTELLA, ""));
        fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        fc.setDialogTitle("Cartella in cui esportare il backup");
        if (fc.showSaveDialog(owner) != JFileChooser.APPROVE_OPTION) {
            return false;
        }
        File cartella = fc.getSelectedFile();
        DatabaseH2.Pers_Opzioni_Scrivi(OPZIONE_CARTELLA, cartella.getAbsolutePath());
        File scritto = Backup_Restore.Esporta(Zip, cartella);
        if (scritto == null) {
            Messaggi.WarningMessage("Esportazione backup",
                    "Non è stato possibile copiare l'archivio.",
                    "Verifica che ci sia spazio sufficiente e che la cartella sia scrivibile.", owner);
            return false;
        }
        Messaggi.SuccessMessage("Esportazione backup",
                "Archivio esportato : " + Backup_Restore.DimensioneLeggibile(scritto.length()),
                "Destinazione : " + scritto.getAbsolutePath(), owner);
        return true;
    }

    /**
     * Sceglie un archivio esterno, lo verifica e lo copia nell'elenco.
     * @return il file importato, {@code null} se annullato o non valido
     */
    public static File ImportaBackup(Window owner) {
        JFileChooser fc = new JFileChooser(DatabaseH2.Pers_Opzioni_Leggi(OPZIONE_CARTELLA, ""));
        fc.setFileSelectionMode(JFileChooser.FILES_ONLY);
        fc.setDialogTitle("Archivio di backup da importare");
        fc.setFileFilter(new FileNameExtensionFilter("Archivi di backup (*.zip)", "zip"));
        if (fc.showOpenDialog(owner) != JFileChooser.APPROVE_OPTION) {
            return null;
        }
        File scelto = fc.getSelectedFile();
        if (scelto.getParentFile() != null) {
            DatabaseH2.Pers_Opzioni_Scrivi(OPZIONE_CARTELLA, scelto.getParentFile().getAbsolutePath());
        }

        Backup_Restore.Manifest m = Backup_Restore.LeggiManifest(scelto);
        if (m == null) {
            Messaggi.WarningMessage("Importazione backup",
                    "Il file selezionato non è un archivio di backup valido.",
                    "Non contiene il manifest che descrive il contenuto : potrebbe essere danneggiato, "
                    + "oppure essere uno zip qualsiasi.", owner);
            return null;
        }
        File importato = Backup_Restore.Importa(scelto);
        if (importato == null) {
            Messaggi.WarningMessage("Importazione backup",
                    "Non è stato possibile importare l'archivio.",
                    "Verifica che ci sia spazio sufficiente nella cartella di lavoro.", owner);
            return null;
        }

        return importato;
    }

    /**
     * Elimina gli archivi selezionati, previa conferma.
     * <p>La ritenzione è eterna e non c'è potatura automatica — {@code ArchivioBackup/} è volutamente
     * fuori dalla cartella {@code Backup/}, che invece viene potata a 180 giorni all'avvio — quindi
     * questo è l'unico modo per liberare spazio.
     *
     * @return {@code true} se qualcosa è stato eliminato
     */
    public static boolean EliminaBackup(List<File> Archivi, Window owner) {
        if (Archivi == null || Archivi.isEmpty()) {
            return false;
        }
        long byteTotali = 0;
        for (File f : Archivi) {
            byteTotali += f.length();
        }
        AppDialog.DialogResult r = AppDialog.builder(owner)
                .windowTitle("Conferma eliminazione")
                .bodyTitle("Eliminare " + (Archivi.size() == 1 ? "questo backup" : "questi backup") + "?")
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.WARNING)
                .message("")
                .details("Stai per eliminare " + Archivi.size()
                        + (Archivi.size() == 1 ? " archivio" : " archivi")
                        + " per un totale di " + Backup_Restore.DimensioneLeggibile(byteTotali)
                        + ".<br><br>L'operazione non è reversibile : gli archivi non sono ricostruibili.")
                .action(AppDialog.DialogAction.builder("cancel", "Annulla")
                        .role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("elimina", "Elimina")
                        .role(AppDialog.ActionRole.DANGER).build())
                .showDialog();
        if (r == null || !r.isAction("elimina")) {
            return false;
        }
        //Un backup creato segnando una dichiarazione definitiva e' quello da cui si ricostruiscono i valori
        //dichiarati: conferma in piu', con l'elenco delle dichiarazioni che lo citano
        Map<String, Dichiarazioni.Dichiarazione> collegati = Dichiarazioni.BackupDelleDefinitive();
        List<String> citati = new ArrayList<>();
        for (File f : Archivi) {
            Dichiarazioni.Dichiarazione d = collegati.get(f.getName());
            if (d != null) {
                citati.add(f.getName() + " : dichiarazione " + d.Descrizione() + " del " + d.Creata);
            }
        }
        if (!citati.isEmpty()) {
            AppDialog.DialogResult r2 = AppDialog.builder(owner)
                    .windowTitle("Conferma eliminazione")
                    .bodyTitle("Backup collegati a dichiarazioni presentate")
                    .showTitleInBody(true)
                    .theme()
                    .type(AppDialog.DialogType.WARNING)
                    .message("")
                    .details("Questi backup sono stati creati segnando una dichiarazione come presentata e"
                            + " contengono i dati da cui nascono i valori dichiarati:<br><br>"
                            + String.join("<br>", citati))
                    .action(AppDialog.DialogAction.builder("cancel", "Annulla")
                            .role(AppDialog.ActionRole.SECONDARY).build())
                    .action(AppDialog.DialogAction.builder("elimina", "Elimina comunque")
                            .role(AppDialog.ActionRole.DANGER).build())
                    .showDialog();
            if (r2 == null || !r2.isAction("elimina")) {
                return false;
            }
        }
        int eliminati = 0;
        for (File f : Archivi) {
            if (Backup_Restore.Elimina(f)) {
                eliminati++;
            }
        }
        return eliminati > 0;
    }

    /** Non istanziabile. */
    private Principale_Backup() {
    }
}
