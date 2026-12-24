package com.giacenzecrypto.giacenze_crypto;

import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.Window;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.swing.JFileChooser;
import org.dhatim.fastexcel.Workbook;
import org.dhatim.fastexcel.Worksheet;
import org.jsoup.Jsoup;

/**
 * Operazioni sull'archivio delle dichiarazioni che coinvolgono l'utente: la generazione congiunta dei
 * file di una dichiarazione (PDF ed Excel) e le azioni del pannello <i>Archivio dichiarazioni</i>.
 *
 * <p>Segue lo schema delle altre estrazioni ({@link Principale_Backup}, {@link Principale_GiacenzeaData}):
 * metodi {@code public static}, nessun campo Swing, la finestra a cui agganciare i dialoghi passata da
 * chi chiama. L'archivio vero e proprio (cartelle, manifest, definitiva) è {@link Dichiarazioni}.
 */
public final class Principale_Dichiarazioni {

    /** Ultima cartella scelta per esportare una dichiarazione ({@code personale.mv.db}). */
    static final String OPZIONE_CARTELLA_ESPORTA = "Dichiarazioni_CartellaEsporta";

    /**
     * L'ultimo anno d'imposta di cui {@code Immagini/} contiene i moduli dei quadri T e RT. Dal 2026 il quadro ha due sezioni per
     * le cripto-attività (33% e 26%): stampare un anno dopo questo sul modulo del 2025 metterebbe tutto nella sezione sbagliata.
     * Si alza solo insieme ai moduli nuovi, ai loro righi in {@link Stampe} e alle note di compilazione.
     */
    public static final int ULTIMO_ANNO_MODULI_RT = 2025;

    /** Perché un anno del quadro T/RT non si può stampare né archiviare: titolo e testo (HTML) dell'avviso. */
    public record BloccoStampa(String titolo, String testo) {
    }

    private Principale_Dichiarazioni() {
    }

    /**
     * Dice se il quadro T/RT di un anno si può stampare e archiviare (PDF ed Excel nascono insieme, quindi vale per tutti e due).
     *
     * @param Anno l'anno d'imposta del rigo
     * @param AnnoInCorso l'anno solare di oggi
     * @return {@code null} se si può, altrimenti il motivo da mostrare
     */
    public static BloccoStampa RT_BloccoStampa(int Anno, int AnnoInCorso) {
        //L'anno in corso non e' chiuso: il suo rigo si basa sui prezzi di oggi (PrezziIstantanei) e cambia a ogni calcolo, quindi non e'
        //una dichiarazione che si possa archiviare, ne' stampare (ogni stampa e' archiviata). Decisione dell'utente, 12/12/2026
        if (Anno == AnnoInCorso) {
            return new BloccoStampa("Anno in corso", "<b>L'anno " + Anno + " è ancora in corso.</b><br>"
                    + "Il suo rigo si basa sui prezzi di adesso e cambia a ogni calcolo.<br>"
                    + "Per questo non si può stampare né archiviare.<br>");
        }
        if (Anno > ULTIMO_ANNO_MODULI_RT) {
            return new BloccoStampa("Modulo non disponibile", "<b>Questa versione del programma non ha il modulo del quadro T/RT per il " + Anno + ".</b><br>"
                    + "Dal 2026 il quadro divide le cripto-attività in due sezioni, una con l'aliquota del 33% e una con quella del 26%.<br>"
                    + "Il modulo del " + ULTIMO_ANNO_MODULI_RT + " ne ha una sola, quindi i valori finirebbero nella sezione sbagliata.<br>"
                    + "Per questo l'anno non si può stampare né archiviare.<br>"
                    + "I valori calcolati restano nella tabella.<br>");
        }
        return null;
    }

    /**
     * Scrive i file di una dichiarazione nella cartella che riceve. Ogni errore, compreso un PDF che non
     * risulta valido, deve diventare un'eccezione con un messaggio che dica quale file non è riuscito.
     */
    @FunctionalInterface
    public interface Scrittore {

        void Scrivi(File Cartella) throws Exception;
    }

    // =================================================================================================
    // GENERAZIONE
    // =================================================================================================
    /**
     * Genera e archivia una dichiarazione: tutti i file nascono dallo stesso calcolo e vengono registrati
     * insieme, oppure nessuno.
     *
     * <p>Se l'ultima dichiarazione dello stesso anno e famiglia ha gli stessi valori, opzioni ed errori
     * (stessa {@link Dichiarazioni.Dichiarazione#Impronta()}) e i suoi file sono integri, si chiede se
     * aprire quella invece di archiviarne un doppione.
     *
     * @param Bozza i valori stampati (anno, famiglia, totali, righi, opzioni, errori)
     * @param FileAttesi i nomi dei file che lo scrittore deve produrre
     * @param S lo scrittore dei file
     * @param DaAprire il file da aprire alla fine (uno di {@code FileAttesi}), {@code null} per nessuno
     * @param owner la finestra a cui agganciare i dialoghi
     * @return la dichiarazione archiviata (o quella già presente scelta dall'utente), {@code null} se
     *         annullata o fallita
     */
    public static Dichiarazioni.Dichiarazione Genera(Dichiarazioni.Dichiarazione Bozza, List<String> FileAttesi,
            Scrittore S, String DaAprire, Window owner) {
        Dichiarazioni.Dichiarazione uguale = Dichiarazioni.UltimaUguale(Bozza);
        if (uguale != null && TuttiIntegri(uguale)) {
            AppDialog.DialogResult r = AppDialog.builder(owner)
                    .windowTitle("Dichiarazione già archiviata")
                    .bodyTitle("Questa dichiarazione è già nell'archivio")
                    .showTitleInBody(true)
                    .theme()
                    .type(AppDialog.DialogType.INFO)
                    .message("L'ultima dichiarazione " + Bozza.Descrizione()
                            + " archiviata il " + uguale.Creata + " ha gli stessi valori, le stesse opzioni e gli stessi errori.")
                    .details("Puoi aprire i file già archiviati, oppure archiviarne una nuova copia.")
                    .action(AppDialog.DialogAction.builder("annulla", "Annulla")
                            .role(AppDialog.ActionRole.SECONDARY).build())
                    .action(AppDialog.DialogAction.builder("nuova", "Archivia una nuova copia")
                            .role(AppDialog.ActionRole.SECONDARY).build())
                    .action(AppDialog.DialogAction.builder("apri", "Apri quella archiviata")
                            .role(AppDialog.ActionRole.PRIMARY).build())
                    .showDialog();
            if (r == null || r.isAction("annulla")) {
                return null;
            }
            if (r.isAction("apri")) {
                if (DaAprire != null) {
                    ApriFile(new File(uguale.Cartella, DaAprire), owner);
                }
                return uguale;
            }
        }

        //Documenti di origine dei movimenti: si chiede quali includere prima di scrivere qualsiasi file
        Dichiarazioni.DocumentiDiOrigine documenti = RaccogliDocumenti(Bozza.Anno);
        int scelta = ScegliDocumenti(documenti, Bozza.Anno, -1, owner);
        if (scelta < 0) {
            return null;
        }

        File temporanea = null;
        Dichiarazioni.Dichiarazione registrata;
        try {
            temporanea = Dichiarazioni.NuovaCartellaTemporanea();
            S.Scrivi(temporanea);
            for (String nome : FileAttesi) {
                if (nome.toLowerCase().endsWith(".pdf") && !Stampe.PdfValido(new File(temporanea, nome))) {
                    throw new IOException("il file " + nome + " non risulta un PDF valido");
                }
            }
            IncludiDocumenti(Bozza, temporanea, documenti, scelta);
            registrata = Dichiarazioni.Registra(temporanea, Bozza, FileAttesi);
        } catch (Exception e) {
            Dichiarazioni.Scarta(temporanea);
            LoggerGC.ScriviErrore(e);
            Messaggi.WarningMessage("Dichiarazione non generata",
                    "Non è stato archiviato nessun file.",
                    "La generazione si è interrotta: " + (e.getMessage() == null ? e.toString() : e.getMessage())
                    + "<br><br>PDF ed Excel si archiviano solo insieme, così da avere sempre gli stessi valori.",
                    owner);
            return null;
        }
        if (DaAprire != null) {
            ApriFile(new File(registrata.Cartella, DaAprire), owner);
        }
        return registrata;
    }

    /** @return i documenti di origine dei movimenti dell'anno, da passare a {@link #ScegliDocumenti} e {@link #IncludiDocumenti} */
    static Dichiarazioni.DocumentiDiOrigine RaccogliDocumenti(String Anno) {
        return Dichiarazioni.RaccogliDocumenti(Principale.MappaCryptoWallet.values(), Anno,
                w -> DatabaseH2.Pers_GruppoWallet_Leggi(w, true), DocumentiFonte::Leggi);
    }

    /**
     * Copia nella cartella temporanea i documenti di origine scelti e lo scrive nella bozza.
     *
     * @param scelta il valore di {@link #ScegliDocumenti}
     * @throws IOException se una copia non si scrive: la dichiarazione nasce intera oppure non nasce
     */
    static void IncludiDocumenti(Dichiarazioni.Dichiarazione Bozza, File temporanea, Dichiarazioni.DocumentiDiOrigine documenti, int scelta) throws IOException {
        Bozza.MovimentiSenzaDocumento = documenti.MovimentiAnnoSenzaDocumento;
        Bozza.Documenti.clear();
        Bozza.DocumentiInclusi = Dichiarazioni.INCLUSI_NESSUNO;
        Bozza.GiustificativiInclusi = false;
        //La scelta porta tre bit: 1 documenti dell'anno, 2 anche degli anni prima, 4 giustificativi di spesa dell'anno
        if (scelta > 0) {
            Map<String, String[]> alias = DatabaseH2.Pers_GruppoAlias_LeggiTabella();
            try {
                Bozza.Documenti.putAll(Dichiarazioni.CopiaDocumenti(temporanea, documenti, Bozza.Anno,
                        (scelta & SCELTA_ANNO) != 0, (scelta & SCELTA_PRECEDENTI) != 0, (scelta & SCELTA_GIUSTIFICATIVI) != 0,
                        g -> {
                            String[] a = alias.get(g);
                            return a != null && a.length > 1 ? a[1] : "";
                        }, DocumentiFonte::FileConservato));
            } catch (IOException e) {
                throw new IOException("errore nella copia dei documenti di origine: " + e.getMessage(), e);
            }
            Bozza.DocumentiInclusi = (scelta & SCELTA_PRECEDENTI) != 0 ? Dichiarazioni.INCLUSI_TUTTI
                    : (scelta & SCELTA_ANNO) != 0 ? Dichiarazioni.INCLUSI_ANNO : Dichiarazioni.INCLUSI_NESSUNO;
            Bozza.GiustificativiInclusi = (scelta & SCELTA_GIUSTIFICATIVI) != 0;
        }
    }

    /** @return la scelta dei documenti fatta per una dichiarazione già archiviata, da ripetere quando la si prepara di nuovo */
    static int SceltaDi(Dichiarazioni.Dichiarazione D) {
        int scelta = Dichiarazioni.INCLUSI_TUTTI.equals(D.DocumentiInclusi) ? SCELTA_ANNO | SCELTA_PRECEDENTI
                : Dichiarazioni.INCLUSI_ANNO.equals(D.DocumentiInclusi) ? SCELTA_ANNO : 0;
        return D.GiustificativiInclusi ? scelta | SCELTA_GIUSTIFICATIVI : scelta;
    }

    /** Le mancanze che non sono risposte da dare, per l'elenco sotto la scritta INCOMPLETA. */
    static final String MANCA_ERRORI = "La correzione dei movimenti senza prezzo o non classificati, segnalati come errori.",
            MANCA_CALCOLO_RIGHI = "Il calcolo dei righi che dipendono dagli anni prima, che non è riuscito: il motivo è nel log.";

    /**
     * @return i file da registrare: quelli attesi e, fra i facoltativi, solo quelli che lo scrittore ha davvero prodotto (non vuoti)
     */
    static List<String> FileDaRegistrare(File Cartella, List<String> FileAttesi, List<String> FileFacoltativi) {
        List<String> daRegistrare = new java.util.ArrayList<>(FileAttesi);
        for (String nome : FileFacoltativi) {
            File f = new File(Cartella, nome);
            if (f.isFile() && f.length() > 0) {
                daRegistrare.add(nome);
            }
        }
        return daRegistrare;
    }

    /**
     * Chiede quali documenti di origine includere: quelli con movimenti nell'anno (spuntata) e, a scelta,
     * anche quelli con movimenti solo negli anni prima. Se non ce n'è nessuno non chiede niente.
     *
     * @param Prima la scelta da riproporre ({@link #SceltaDi}), {@code -1} per quella di partenza (i documenti dell'anno)
     * @return {@code 0} nessuno, altrimenti la somma di {@link #SCELTA_ANNO} (quelli dell'anno),
     *         {@link #SCELTA_PRECEDENTI} (anche degli anni fino a quello della dichiarazione) e
     *         {@link #SCELTA_GIUSTIFICATIVI} (i giustificativi di spesa dell'anno); {@code -1} se l'utente annulla
     */
    static int ScegliDocumenti(Dichiarazioni.DocumentiDiOrigine D, String Anno, int Prima, Window owner) {
        if (D.Anno.isEmpty() && D.Precedenti.isEmpty() && D.Giustificativi.isEmpty()) {
            return 0;
        }
        String dettagli = "Copie dei file importati (CSV, JSON, NDJSON) da cui nascono i movimenti, così come sono"
                + " stati scaricati, nella sottocartella <i>" + Dichiarazioni.CARTELLA_DOCUMENTI + "</i>. Il nome di"
                + " ogni copia dice gruppo wallet, exchange o wallet e periodo, e un indice li elenca tutti."
                + "<br><br>I documenti con movimenti solo negli anni successivi al " + Anno + " non vengono inclusi.";
        if (D.MovimentiAnnoSenzaDocumento > 0) {
            dettagli += "<br><br>" + D.MovimentiAnnoSenzaDocumento + " movimenti del " + Anno
                    + " non hanno un documento di origine (importati prima che venisse conservato, o inseriti a mano).";
        }
        if (!D.Giustificativi.isEmpty()) {
            dettagli += "<br><br>I giustificativi di spesa (estratti conto, ricevute) sono un'altra cosa e si includono a parte,"
                    + " nella sottocartella <i>" + Dichiarazioni.CartellaGiustificativi(Anno) + "</i>."
                    + " Un estratto conto contiene anche le altre operazioni del conto: includilo solo se serve.";
        }
        AppDialog.Builder b = AppDialog.builder(owner)
                .windowTitle("Documenti di origine")
                .bodyTitle("Includere i documenti di origine dei movimenti?")
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.INFO)
                .message("")
                .details(dettagli);
        int caselle = 0;
        int casellaAnno = -1;
        int casellaTutti = -1;
        int casellaGiustificativi = -1;
        if (!D.Anno.isEmpty()) {
            b.checkBoxField("Documenti con movimenti del " + Anno + " (" + DescriviDocumenti(D.Anno) + ")", Prima < 0 || (Prima & SCELTA_ANNO) != 0);
            casellaAnno = caselle++;
        }
        if (!D.Precedenti.isEmpty()) {
            b.checkBoxField("Tutti gli anni fino al " + Anno + ": anche i documenti con movimenti solo negli anni"
                    + " precedenti (" + DescriviDocumenti(D.Precedenti) + ")", Prima > 0 && (Prima & SCELTA_PRECEDENTI) != 0);
            casellaTutti = caselle++;
        }
        if (!D.Giustificativi.isEmpty()) {
            b.checkBoxField("Giustificativi di spesa con movimenti del " + Anno + " (" + DescriviDocumenti(D.Giustificativi) + ")", Prima > 0 && (Prima & SCELTA_GIUSTIFICATIVI) != 0);
            casellaGiustificativi = caselle;
        }
        AppDialog.DialogResult r = b
                .action(AppDialog.DialogAction.builder("annulla", "Annulla")
                        .role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("prosegui", "Prosegui")
                        .role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (r == null || !r.isAction("prosegui")) {
            return -1;
        }
        int scelta = 0;
        if (casellaAnno >= 0 && r.isChecked(casellaAnno)) {
            scelta |= SCELTA_ANNO;
        }
        if (casellaTutti >= 0 && r.isChecked(casellaTutti)) {
            scelta |= SCELTA_ANNO | SCELTA_PRECEDENTI;
        }
        if (casellaGiustificativi >= 0 && r.isChecked(casellaGiustificativi)) {
            scelta |= SCELTA_GIUSTIFICATIVI;
        }
        return scelta;
    }

    /** I bit della scelta di {@link #ScegliDocumenti}. */
    static final int SCELTA_ANNO = 1;
    static final int SCELTA_PRECEDENTI = 2;
    static final int SCELTA_GIUSTIFICATIVI = 4;

    /** {@code "12 file, 3,4 MB"}: la dimensione è quella dei file scompattati, come verranno copiati. */
    private static String DescriviDocumenti(List<Dichiarazioni.DocumentoDiOrigine> Elenco) {
        long byteTotali = 0;
        for (Dichiarazioni.DocumentoDiOrigine d : Elenco) {
            byteTotali += DocumentiFonte.DimensioneOriginale(d.Id);
        }
        return Elenco.size() + " file, " + Dimensione(byteTotali);
    }

    private static String Dimensione(long Byte) {
        if (Byte < 1024 * 1024) {
            return Math.max(1, Math.round(Byte / 1024.0)) + " KB";
        }
        return String.format(java.util.Locale.ITALY, "%.1f MB", Byte / (1024.0 * 1024.0));
    }

    private static boolean TuttiIntegri(Dichiarazioni.Dichiarazione D) {
        for (Dichiarazioni.StatoFile s : Dichiarazioni.VerificaIntegrita(D).values()) {
            if (s != Dichiarazioni.StatoFile.INTEGRO) {
                return false;
            }
        }
        return !D.File.isEmpty();
    }

    /** @return {@code " - Contribuente: ... - Codice fiscale: ..."} del profilo aperto per il titolo di un Excel, vuoto se non c'è */
    private static String ConContribuente() {
        String riga = ProfiliUtente.Aperto().dati().riga();
        return riga.isEmpty() ? "" : " - " + riga;
    }

    /**
     * Scrive l'Excel di dettaglio del quadro T/RT di un anno.
     *
     * @param f il file da scrivere
     * @param Anno l'anno d'imposta
     * @param IntestazioneRiepilogo intestazioni del rigo dell'anno (tabella principale RT)
     * @param RigaRiepilogo il rigo dell'anno
     * @param IntestazioneMonete intestazioni del dettaglio per gruppo wallet e moneta
     * @param Monete righe del dettaglio ({@code Calcoli_RT.AnalisiPlus.RitornaTabellaAnno})
     * @param Gruppi plusvalenze per gruppo wallet ({@code Calcoli_RT.AnalisiPlus.RitornaTabellaGruppiAnno}),
     *        colonne {@link Calcoli_RT.AnalisiPlus#COLONNE_GRUPPI}
     * @param Tipologie plusvalenze per tipologia e mese
     * @param Movimenti movimenti fiscalmente rilevanti dell'anno
     *        ({@link Principale_RT_Tipologie#MovimentiRilevanti}), colonne
     *        {@link Principale_RT_Tipologie#COLONNE_MOVIMENTI}
     * @param NoteRiepilogo righe di testo scritte sotto il riepilogo (la nota della soglia dei 51.645,69 euro di un anno
     *        azzerato nel quadro RT), vuoto se non ce ne sono
     * @param Quadratura la quadratura per cessione dell'anno ({@link Principale_QuadraturaCessioni#CalcolaAnno}), informativa: il foglio
     *        «Lotti per cessione» si scrive solo se c'è e ha almeno una cessione
     * @throws IOException se la scrittura fallisce
     */
    public static void RT_CreaExcel(File f, String Anno, String[] IntestazioneRiepilogo, Object[] RigaRiepilogo,
            String[] IntestazioneMonete, List<Object[]> Monete, List<Object[]> Gruppi,
            Principale_RT_Tipologie.DatiTipologie Tipologie, List<Object[]> Movimenti, String[] NoteRiepilogo,
            Principale_RT_Derivati.Esito Derivati, Principale_QuadraturaCessioni.Esito Quadratura) throws IOException {
        Map<String, String[]> alias = DatabaseH2.Pers_GruppoAlias_LeggiTabella();
        try (FileOutputStream fos = new FileOutputStream(f)) {
            Workbook wb = new Workbook(fos, "excel1", "1.0");

            Worksheet ws = wb.newWorksheet("Riepilogo " + Anno);
            ws.value(0, 0, "Quadro T/RT - riepilogo anno " + Anno + ConContribuente());
            ScriviRiga(ws, 1, IntestazioneRiepilogo);
            ScriviRiga(ws, 2, RigaRiepilogo);
            int rn = 4;
            //Una riga per frase: dopo ogni punto della nota si va a capo, e una cella senza "testo a capo" non mostra i ritorni
            for (String nota : NoteRiepilogo) {
                for (String frase : nota.split("\n")) {
                    ws.value(rn++, 0, frase);
                }
                rn++;
            }
            ws.finish();

            ws = wb.newWorksheet("Monete " + Anno);
            ScriviRiga(ws, 0, ConColonnaAlias(IntestazioneMonete, null, alias));
            int r = 1;
            for (Object[] riga : Monete) {
                ScriviRiga(ws, r++, ConColonnaAlias(riga, riga[0], alias));
            }
            ws.finish();

            ws = wb.newWorksheet("Gruppi wallet " + Anno);
            ScriviRiga(ws, 0, ConColonnaAlias(Calcoli_RT.AnalisiPlus.COLONNE_GRUPPI, null, alias));
            r = 1;
            for (Object[] riga : Gruppi) {
                ScriviRiga(ws, r++, ConColonnaAlias(riga, riga[0], alias));
            }
            ws.finish();

            ws = wb.newWorksheet("Tipologie " + Anno);
            ScriviRiga(ws, 0, Principale_RT_Tipologie.COLONNE_TIPOLOGIE);
            r = 1;
            for (Map.Entry<String, BigDecimal[]> e : Tipologie.perTipologia.entrySet()) {
                ScriviRiga(ws, r++, RigaTipologia(e.getKey(), e.getValue()));
            }
            if (!Tipologie.perTipologia.isEmpty()) {
                ScriviRiga(ws, r, RigaTipologia(Principale_RT_Tipologie.RIGA_TOTALE, Tipologie.totaleMensile));
            }
            ws.finish();

            ws = wb.newWorksheet("Movimenti rilevanti " + Anno);
            //Dopo "Wallet" (colonna 3, il nome dell'exchange/wallet del movimento) il gruppo wallet e il suo alias
            ScriviRiga(ws, 0, ConColonneGruppoWallet(Principale_RT_Tipologie.COLONNE_MOVIMENTI, 3, null, alias));
            r = 1;
            for (Object[] riga : Movimenti) {
                String gruppo = DatabaseH2.Pers_GruppoWallet_Leggi(String.valueOf(riga[3]), true);
                ScriviRiga(ws, r++, ConColonneGruppoWallet(riga, 3, gruppo, alias));
            }
            ws.finish();

            if (Quadratura != null && !Quadratura.vuoto()) ScriviFoglioQuadratura(wb.newWorksheet("Lotti per cessione " + Anno), Anno, Quadratura);

            if (Derivati != null && Derivati.presente()) ScriviFoglioDerivati(wb.newWorksheet("Derivati " + Anno), Derivati);

            wb.finish();
        }
    }

    /**
     * Il foglio «Lotti per cessione»: i tre controlli con i loro conteggi, poi una riga per cessione con la quantità, il costo e la
     * plusvalenza della riga accanto a quelli dei lotti usciti dalla pila. Informativo (vedi {@link Principale_QuadraturaCessioni}):
     * non entra nel manifest e non cambia nessun valore del quadro.
     */
    private static void ScriviFoglioQuadratura(Worksheet ws, String Anno, Principale_QuadraturaCessioni.Esito Quadratura) throws IOException {
        ws.value(0, 0, "Quadro T/RT - lotti per cessione, controllo di quadratura anno " + Anno);
        int r = 2;
        for (String frase : Quadratura.TestoControlli()) {
            ws.value(r++, 0, frase);
        }
        r++;
        ScriviRiga(ws, r++, Principale_QuadraturaCessioni.COLONNE);
        for (Principale_QuadraturaCessioni.Riga riga : Quadratura.righe) {
            ScriviRiga(ws, r++, riga.RigaExcel());
        }
        ws.finish();
    }

    /**
     * Scrive l'Excel di dettaglio del quadro W/RW di un anno: il prospetto da conservare per la
     * compilazione aggregata del quadro (istruzioni RW, "apposito prospetto ... in cui sono specificati i
     * dati delle singole attività").
     *
     * <p>Un foglio di riepilogo con tutti i righi del quadro, poi per ogni <b>gruppo wallet</b> (non per
     * rigo: un gruppo diviso per periodi o con la liquidità ha più righi, e prima ognuno ripeteva gli stessi
     * fogli):
     * <ul>
     *   <li><i>Calcoli</i>: le righe di dettaglio del motore RW, con il <b>periodo</b> del rigo a cui
     *       appartengono (quello che contiene la data di fine della riga, come nel quadro);</li>
     *   <li><i>Giacenze</i>: inizio e fine di ogni periodo, dalla <b>stessa fotografia</b> usata dal calcolo
     *       del quadro ({@code Calcoli_RW_Giacenze}, passata da chi chiama): niente euro, giacenze negative a
     *       zero e segnalate, nessun prezzo chiesto di nuovo. Sono i valori del quadro con l'opzione A e nei
     *       periodi col bollo pagato; con la media ponderata il quadro somma le righe di <i>Calcoli</i>;</li>
     *   <li><i>Liquidità</i>: i righi FIAT con giacenza media, codice bene, Stato estero e IVAFE, se il
     *       gruppo ne ha;</li>
     *   <li><i>Movimenti</i>: i movimenti dell'anno del gruppo.</li>
     * </ul>
     *
     * @param Quadro il model di {@code RW_Tabella} (righi del quadro)
     * @param Anno l'anno d'imposta
     * @param f il file da scrivere
     * @param Fotografia gruppo → giacenze per periodo, quella del calcolo del quadro
     * @throws IOException se la scrittura fallisce
     */
    public static void RW_CreaExcel(javax.swing.table.TableModel Quadro, String Anno, File f,
            Map<String, List<String[]>> Fotografia) throws IOException {
        Map<String, String[]> alias = DatabaseH2.Pers_GruppoAlias_LeggiTabella();
        //I gruppi nell'ordine dei righi del quadro, letti dalla chiave di sintesi (colonna 6: "Wallet NN|...")
        java.util.LinkedHashSet<String> gruppi = new java.util.LinkedHashSet<>();
        for (int i = 0; i < Quadro.getRowCount(); i++) {
            Object k = Quadro.getValueAt(i, 6);
            String g = k == null ? "" : k.toString().split("\\|")[0].trim();
            if (!g.isEmpty()) {
                gruppi.add(g);
            }
        }
        //I movimenti dell'anno divisi per gruppo in una sola passata
        Map<String, List<String[]>> movimenti = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (String[] v : Principale.MappaCryptoWallet.values()) {
            if (v[1] != null && v[1].startsWith(Anno)) {
                movimenti.computeIfAbsent(DatabaseH2.Pers_GruppoWallet_Leggi(v[3], true), k -> new ArrayList<>()).add(v);
            }
        }

        try (FileOutputStream fos = new FileOutputStream(f)) {
            Workbook wb = new Workbook(fos, "excel1", "1.0");

            Worksheet ws = wb.newWorksheet("Riepilogo " + Anno);
            ws.value(0, 0, "Quadro W/RW - riepilogo anno " + Anno + ConContribuente());
            ScriviRiga(ws, 1, new Object[]{"Rigo", "Natura", "Periodo", "Valore iniziale", "Valore finale",
                "Giorni di detenzione", "IC / IVAFE dovuta", "Bollo pagato", "Stato estero", "Errori"});
            for (int i = 0; i < Quadro.getRowCount(); i++) {
                String nome = Testo(Quadro.getValueAt(i, 0));
                String periodo = "anno intero";
                java.util.regex.Matcher mt = java.util.regex.Pattern.compile("\\[(\\d{4}-\\d{2}-\\d{2}) / (\\d{4}-\\d{2}-\\d{2})\\]").matcher(nome);
                if (mt.find()) {
                    periodo = EtichettaPeriodo(mt.group(1), mt.group(2));
                    nome = nome.substring(0, mt.start()).trim();
                }
                String natura = Quadro.getColumnCount() > 8 ? Testo(Quadro.getValueAt(i, 8)) : "";
                ScriviRiga(ws, i + 2, new Object[]{nome, natura.isEmpty() ? "CRYPTO" : natura, periodo,
                    Quadro.getValueAt(i, 1), Quadro.getValueAt(i, 2), Quadro.getValueAt(i, 3), Quadro.getValueAt(i, 5),
                    Quadro.getValueAt(i, 7), Quadro.getColumnCount() > 9 ? Quadro.getValueAt(i, 9) : "",
                    Quadro.getValueAt(i, 4)});
            }
            ws.finish();

            for (String gruppo : gruppi) {
                String[] a = alias.get(gruppo);
                String num = gruppo.contains(" ") ? gruppo.substring(gruppo.indexOf(' ') + 1).trim() : gruppo;
                String titolo = num + (a != null && a.length > 1 && a[1] != null && !a[1].isBlank() ? " ( " + a[1] + " )" : "");
                List<String[]> tratti = Calcoli_RW_PeriodiCrypto.trattiCrypto(gruppo, Anno);

                List<String[]> calcoli = Principale.Mappa_RW_ListeXGruppoWallet.get(gruppo);
                if (calcoli != null && !calcoli.isEmpty()) {
                    ws = wb.newWorksheet(num + " - Calcoli");
                    ws.value(0, 0, titolo + " - righe di dettaglio del quadro W/RW " + Anno);
                    ScriviRiga(ws, 1, new Object[]{"Periodo", "Gruppo iniziale", "Moneta iniziale", "Qta iniziale",
                        "Data iniziale", "Valore iniziale", "Gruppo finale", "Moneta finale", "Qta finale", "Data finale",
                        "Valore finale", "Giorni di detenzione", "Motivo fine detenzione", "Movimento di apertura",
                        "Movimento di chiusura", "Errori"});
                    int r = 2;
                    for (String[] l : calcoli) {
                        ScriviRiga(ws, r++, new Object[]{PeriodoDellaData(Data(l, 9), tratti),
                            NomeGruppo(l[1], alias), l[2], l[3], l[4], l[5], NomeGruppo(l[6], alias), l[7], l[8], l[9],
                            l[10], l[11], l[12], l[13], l[14], l.length > 15 ? l[15] : ""});
                    }
                    ws.finish();
                }

                List<String[]> foto = Fotografia == null ? null : Fotografia.get(gruppo);
                if (foto != null && !foto.isEmpty()) {
                    ws = wb.newWorksheet(num + " - Giacenze");
                    //Sono i valori del quadro solo con l'opzione A e nei periodi col bollo pagato: con la media
                    //ponderata il quadro somma le righe di Calcoli, e le giacenze ai confini restano un riscontro
                    ws.value(0, 0, titolo + " - giacenze di inizio e fine di ogni periodo " + Anno
                            + ", calcolate come nel quadro (sono i valori del quadro con l'opzione A e nei periodi col bollo pagato)");
                    ScriviRiga(ws, 1, new Object[]{"Periodo", "Moneta", "Data inizio", "Qta inizio", "Valore inizio",
                        "Data fine", "Qta fine", "Valore fine", "Errori"});
                    int r = 2;
                    for (String[] l : foto) {
                        ScriviRiga(ws, r++, new Object[]{PeriodoDellaData(Data(l, 9), tratti), l[2], l[4], l[3], l[5],
                            l[9], l[8], l[10], l.length > 15 ? l[15] : ""});
                    }
                    ws.finish();
                }

                Calcoli_RW_Derivati.Rigo der = Principale.Mappa_RW_Derivati.get(gruppo);
                if (der != null && !der.prospetto.isEmpty()) {
                    ws = wb.newWorksheet(num + " - Derivati");
                    ws.value(0, 0, titolo + " - contratti derivati, rigo codice 9 " + Anno + " (prospetto dei singoli valori)");
                    ScriviRiga(ws, 1, new Object[]{"Voce", "Monete", "Data inizio", "Valore iniziale", "Data fine", "Valore finale", "Giorni",
                        "IVAFE", "Stato estero", "Avvisi"});
                    int r = 2;
                    for (String[] p : der.prospetto) {
                        ScriviRiga(ws, r++, new Object[]{p[Calcoli_RW_Derivati.P_VOCE], p[Calcoli_RW_Derivati.P_MONETA], p[Calcoli_RW_Derivati.P_DATA_INI],
                            p[Calcoli_RW_Derivati.P_VAL_INI], p[Calcoli_RW_Derivati.P_DATA_FINE], p[Calcoli_RW_Derivati.P_VAL_FIN],
                            p[Calcoli_RW_Derivati.P_GIORNI], p[Calcoli_RW_Derivati.P_IVAFE], p[Calcoli_RW_Derivati.P_STATO], p[Calcoli_RW_Derivati.P_AVVISI]});
                    }
                    ScriviRiga(ws, r + 1, new Object[]{"Rigo", "", "", der.valoreIniziale.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString(), "",
                        der.valoreFinale.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString(), der.giorni,
                        der.ivafe.toPlainString(), der.stato, String.join(" - ", der.avvisi)});
                    ws.finish();
                }

                List<String[]> fiat = Principale.Mappa_RW_ListeXGruppoWallet_Fiat.get(gruppo);
                if (fiat != null && !fiat.isEmpty()) {
                    ws = wb.newWorksheet(num + " - Liquidità");
                    ws.value(0, 0, titolo + " - liquidità presso l'intermediario estero " + Anno);
                    ScriviRiga(ws, 1, new Object[]{"Periodo", "Valute", "Data inizio", "Valore iniziale", "Data fine",
                        "Saldo finale", "Giacenza media", "Valore finale dichiarato", "Valore massimo", "Giorni",
                        "Codice bene", "Stato estero", "IVAFE dovuta", "Solo monitoraggio", "Avvisi"});
                    int r = 2;
                    for (String[] d : fiat) {
                        ScriviRiga(ws, r++, new Object[]{EtichettaPeriodo(Data(d, 4), Data(d, 9)), d[2], d[4], d[5],
                            d[9], d[10], d[Calcoli_RW_Fiat.FIAT_COL_VALORE_MEDIO],
                            Calcoli_RW_Fiat.valoreFinaleDichiarato(d), d[Calcoli_RW_Fiat.FIAT_COL_VALORE_MASSIMO], d[11],
                            d[Calcoli_RW_Fiat.FIAT_COL_CODICE_BENE], d[Calcoli_RW_Fiat.FIAT_COL_STATO_ESTERO],
                            d[Calcoli_RW_Fiat.FIAT_COL_IVAFE], d[Calcoli_RW_Fiat.FIAT_COL_SOLO_MONITORAGGIO], d[15]});
                    }
                    ws.finish();
                }

                ws = wb.newWorksheet(num + " - Movimenti");
                ws.value(0, 0, titolo + " - movimenti " + Anno);
                ScriviRiga(ws, 1, new Object[]{"ID", "Data", "Wallet Principale/Exchange", "Dettaglio Wallet",
                    "Rete Wallet", "Tipo Transazione", "Token Venduto/Ceduto", "Tipo Token Venduto/Ceduto",
                    "Address Token Venduto/Ceduto", "Quantità Venduta/Ceduta", "Token Acquistato/Ricevuto",
                    "Tipo Token Acquistato/Ricevuto", "Address Token Acquistato/Ricevuto", "Quantità Acquistata/Ricevuta",
                    "Valore Transazione", "Riferimento Trasferimenti", "Note"});
                int r = 2;
                for (String[] v : movimenti.getOrDefault(gruppo, List.of())) {
                    ScriviRiga(ws, r++, new Object[]{v[0], v[1], v[3], v[4], Funzioni.TrovaReteDaID(v[0]), v[5],
                        v[8], v[9], v[26], v[10], v[11], v[12], v[28], v[13], v[15], v[20], v[21]});
                }
                ws.finish();
            }
            wb.finish();
        }
    }

    /** Il giorno ({@code yyyy-MM-dd}) di una colonna data-ora di una riga, vuoto se manca. */
    private static String Data(String[] l, int Colonna) {
        String d = l.length > Colonna && l[Colonna] != null ? l[Colonna].trim() : "";
        return d.length() >= 10 ? d.substring(0, 10) : d;
    }

    /**
     * Fa disegnare nella colonna {@code colonna} di {@code tabella} il nome del gruppo con l'alias ({@link #NomeGruppo}) al posto
     * di {@code "Wallet 04"}, <b>senza toccare il modello</b>: le celle sono rilette come chiave di ricerca e il filtro per colonna
     * lavora sul valore grezzo. Delega al renderer di default della tabella al momento del disegno, cosi' segue il cambio di tema.
     * @param alias fornisce la mappa gruppo → riga di {@code GRUPPO_ALIAS}, riletta a ogni disegno (non va quindi interrogato il DB)
     */
    static void MostraAliasGruppo(javax.swing.JTable tabella, int colonna,
            java.util.function.Supplier<Map<String, String[]>> alias) {
        tabella.getColumnModel().getColumn(colonna).setCellRenderer((t, valore, selezionata, fuoco, riga, col) ->
                t.getDefaultRenderer(Object.class).getTableCellRendererComponent(t,
                        valore == null ? null : NomeGruppo(valore.toString(), alias.get()),
                        selezionata, fuoco, riga, col));
    }

    /**
     * La riga con, subito dopo la prima colonna (il gruppo wallet), una colonna con l'alias del gruppo.
     *
     * @param Valori la riga, o le intestazioni
     * @param Gruppo il gruppo della riga ({@code "Wallet 04"}); {@code null} per le intestazioni
     * @param Alias gruppo → alias ({@code DatabaseH2.Pers_GruppoAlias_LeggiTabella})
     */
    static Object[] ConColonnaAlias(Object[] Valori, Object Gruppo, Map<String, String[]> Alias) {
        Object[] r = new Object[Valori.length + 1];
        r[0] = Valori[0];
        if (Gruppo == null) {
            r[1] = "Alias gruppo wallet";
        } else {
            String[] a = Alias.get(Gruppo.toString());
            r[1] = a != null && a.length > 1 && a[1] != null ? a[1] : "";
        }
        System.arraycopy(Valori, 1, r, 2, Valori.length - 1);
        return r;
    }

    /**
     * La riga con, subito dopo la colonna {@code Dopo}, il gruppo wallet e il suo alias (due colonne in piu').
     *
     * @param Valori la riga, o le intestazioni
     * @param Dopo indice della colonna dopo cui inserire le due nuove
     * @param Gruppo il gruppo della riga ({@code "Wallet 04"}); {@code null} per le intestazioni
     * @param Alias gruppo → alias ({@code DatabaseH2.Pers_GruppoAlias_LeggiTabella})
     */
    static Object[] ConColonneGruppoWallet(Object[] Valori, int Dopo, String Gruppo, Map<String, String[]> Alias) {
        Object[] r = new Object[Valori.length + 2];
        System.arraycopy(Valori, 0, r, 0, Dopo + 1);
        if (Gruppo == null) {
            r[Dopo + 1] = "Gruppo wallet";
            r[Dopo + 2] = "Alias gruppo wallet";
        } else {
            String[] a = Alias.get(Gruppo);
            r[Dopo + 1] = Gruppo;
            r[Dopo + 2] = a != null && a.length > 1 && a[1] != null ? a[1] : "";
        }
        System.arraycopy(Valori, Dopo + 1, r, Dopo + 3, Valori.length - Dopo - 1);
        return r;
    }

    /** {@code "Wallet 04"} → {@code "04 ( Binance )"} se il gruppo ha un alias. */
    static String NomeGruppo(String Gruppo, Map<String, String[]> Alias) {
        String[] a = Gruppo == null ? null : Alias.get(Gruppo);
        if (a == null || a.length < 2 || a[1] == null || a[1].isBlank() || !Gruppo.contains(" ")) {
            return Gruppo == null ? "" : Gruppo;
        }
        return Gruppo.substring(Gruppo.indexOf(' ') + 1).trim() + " ( " + a[1] + " )";
    }

    /** {@code "dal 01/01 al 30/06"}, oppure {@code "anno intero"} per 1° gennaio - 31 dicembre dello stesso anno. */
    static String EtichettaPeriodo(String Inizio, String Fine) {
        if (Inizio.length() < 10 || Fine.length() < 10) {
            return "";
        }
        if (Inizio.endsWith("-01-01") && Fine.endsWith("-12-31") && Inizio.substring(0, 4).equals(Fine.substring(0, 4))) {
            return "anno intero";
        }
        return "dal " + Inizio.substring(8, 10) + "/" + Inizio.substring(5, 7)
                + " al " + Fine.substring(8, 10) + "/" + Fine.substring(5, 7);
    }

    /**
     * Il periodo a cui appartiene una riga con quella data di fine: il tratto che la contiene, la stessa regola
     * con cui il quadro attribuisce le righe di dettaglio ai righi di periodo.
     *
     * @param DataFine giorno {@code yyyy-MM-dd}
     * @param Tratti i tratti CRYPTO del gruppo ({@link Calcoli_RW_PeriodiCrypto#trattiCrypto})
     * @return l'etichetta del periodo, vuota se nessun tratto la contiene
     */
    static String PeriodoDellaData(String DataFine, List<String[]> Tratti) {
        for (String[] t : Tratti) {
            String di = t[Calcoli_RW_PeriodiCrypto.TC_DATA_INIZIO];
            String df = t[Calcoli_RW_PeriodiCrypto.TC_DATA_FINE];
            if (DataFine.compareTo(di) >= 0 && DataFine.compareTo(df) <= 0) {
                return EtichettaPeriodo(di, df);
            }
        }
        return "";
    }

    private static String Testo(Object v) {
        return v == null ? "" : Jsoup.parse(v.toString()).text().trim();
    }

    private static Object[] RigaTipologia(String Etichetta, BigDecimal[] Mesi) {
        Object[] riga = new Object[14];
        riga[0] = Etichetta;
        for (int m = 0; m < 12; m++) {
            riga[m + 1] = Mesi[m];
        }
        riga[13] = Principale_RT_Tipologie.somma(Mesi);
        return riga;
    }

    /** Intestazioni del foglio dei redditi da derivati dell'Excel T/RT. */
    static final String[] COLONNE_DERIVATI = {"Data", "ID movimento", "Exchange", "Tipo", "Contratto", "PnL Derivati in Euro", "Colonna RT11/T11"};

    /**
     * Il foglio dei redditi da derivati: un movimento per riga con il suo risultato e la colonna in cui va, poi i totali. La somma
     * del foglio rifà RT11/T11 (criterio movimento per movimento, D2).
     */
    static void ScriviFoglioDerivati(Worksheet ws, Principale_RT_Derivati.Esito D) throws IOException {
        ws.value(0, 0, "Redditi da derivati " + D.anno + ", movimento per movimento: risultato positivo in colonna 1, negativo in colonna 2 senza segno");
        ScriviRiga(ws, 1, COLONNE_DERIVATI);
        int r = 2;
        for (Principale_RT_Derivati.Voce v : D.voci) {
            ScriviRiga(ws, r++, new Object[]{v.data, v.id, v.exchange, Principale_RT_Derivati.DescrizioneTipo(v.tipo, v.conguaglio), v.contratto, v.valore, v.colonna});
        }
        r++;
        ScriviRiga(ws, r++, new Object[]{"Totale colonna 1 (centesimi)", "", "", "", "", D.positivi, ""});
        ScriviRiga(ws, r++, new Object[]{"Totale colonna 2 (centesimi)", "", "", "", "", D.negativi, ""});
        ScriviRiga(ws, r++, new Object[]{"RT11/T11 colonna 1 (euro)", "", "", "", "", D.colonna1(), ""});
        ScriviRiga(ws, r++, new Object[]{"RT11/T11 colonna 2 (euro)", "", "", "", "", D.colonna2(), ""});
        ScriviRiga(ws, r, new Object[]{"Risultato (RT52, euro)", "", "", "", "", D.risultato(), ""});
        ws.finish();
    }

    /** Scrive una riga: i numeri come numeri, le date come date ({@link DataExcel}), il resto come testo ripulito dall'HTML. */
    private static void ScriviRiga(Worksheet ws, int Riga, Object[] Valori) {
        for (int c = 0; c < Valori.length; c++) {
            Object v = Valori[c];
            if (v instanceof BigDecimal b) {
                ws.value(Riga, c, b);
            } else if (v instanceof Number n) {
                ws.value(Riga, c, n.doubleValue());
            } else {
                String s = v == null ? "" : Jsoup.parse(v.toString()).text();
                if (Funzioni.isNumeric(s, false)) {
                    ws.value(Riga, c, new BigDecimal(s));
                } else {
                    DataExcel.Scrivi(ws, Riga, c, s);
                }
            }
        }
    }

    // =================================================================================================
    // AZIONI DEL PANNELLO
    // =================================================================================================
    /**
     * Segna la dichiarazione come definitiva, chiedendo conferma (con un avviso in più se aveva errori,
     * e dicendo quale definitiva precedente perde il segno).
     *
     * @return {@code true} se il segno è stato messo
     */
    public static boolean SegnaDefinitiva(Dichiarazioni.Dichiarazione D, Window owner) {
        if (D == null || D.Definitiva) {
            return false;
        }
        //Come «Segna come presentata»: da qui i PDF non cambiano più, quindi prima si riprova a riscriverli con le risposte di adesso
        Principale_MieDichiarazioni.Dati dati = Principale_MieDichiarazioni.Leggi(java.time.LocalDate.now());
        boolean pdfVecchi = Principale_DichiarazioneAnno.AggiornaPdf(dati).nonRiuscite().containsKey(D.Id());
        String id = D.Id();
        D = dati.elenco().stream().filter(x -> x.Id().equals(id)).findFirst().orElse(D);
        Dichiarazioni.Dichiarazione precedente = Dichiarazioni.Definitiva(D.Fam, D.Anno);
        StringBuilder dettagli = new StringBuilder();
        dettagli.append("Serve a ricordare quale delle dichiarazioni ").append(D.Descrizione())
                .append(" è quella presentata.");
        if (precedente != null) {
            dettagli.append("<br><br>La dichiarazione del ").append(precedente.Creata)
                    .append(", oggi definitiva, non lo sarà più.");
        }
        if (!D.Errori.isBlank()) {
            dettagli.append("<br><br><b>Al momento della stampa c'erano degli errori:</b> ").append(D.Errori);
        }
        if (pdfVecchi) {
            dettagli.append("<br><br>").append(Principale_DichiarazioneAnno.AvvisoPdfVecchi("I PDF", true));
        }
        dettagli.append("<br><br>Viene creato anche un backup dei dati come sono adesso, collegato alla dichiarazione:"
                + " serve a ricostruire i valori dichiarati anche dopo modifiche successive ai movimenti.");
        AppDialog.DialogResult r = AppDialog.builder(owner)
                .windowTitle("Dichiarazione definitiva")
                .bodyTitle("Segnare come definitiva?")
                .showTitleInBody(true)
                .theme()
                .type(D.Errori.isBlank() && !pdfVecchi ? AppDialog.DialogType.INFO : AppDialog.DialogType.WARNING)
                .message("Dichiarazione " + D.Descrizione() + " del " + D.Creata)
                .details(dettagli.toString())
                .action(AppDialog.DialogAction.builder("annulla", "Annulla")
                        .role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("segna", "Segna come definitiva")
                        .role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (r == null || !r.isAction("segna")) {
            return false;
        }
        try {
            Dichiarazioni.ImpostaDefinitiva(D, true);
        } catch (IOException e) {
            LoggerGC.ScriviErrore(e);
            Messaggi.WarningMessage("Dichiarazione definitiva", "Non è stato possibile salvare la scelta.",
                    String.valueOf(e.getMessage()), owner);
            return false;
        }
        File zip = CreaBackup(owner);
        if (zip == null) {
            Messaggi.WarningMessage("Dichiarazione definitiva", "La dichiarazione è definitiva, ma il backup non è stato creato.",
                    "Si può creare a mano da Opzioni - Backup / Ripristino.", owner);
            return true;
        }
        try {
            Dichiarazioni.ImpostaBackup(D, zip.getName());
            return true;
        } catch (IOException e) {
            LoggerGC.ScriviErrore(e);
            Messaggi.WarningMessage("Dichiarazione definitiva", "Non è stato possibile salvare la scelta.",
                    String.valueOf(e.getMessage()), owner);
            return false;
        }
    }

    /**
     * Crea un backup con le opzioni predefinite (prezzi necessari, niente chiavi API), con la finestra di
     * avanzamento ma senza chiedere nulla: è il backup collegato a una definitiva.
     *
     * @return l'archivio creato, {@code null} se interrotto o fallito
     */
    static File CreaBackup(Window owner) {
        final File[] creato = new File[1];
        Download progress = new Download();
        progress.setLocationRelativeTo(owner);
        //Se il backup fallisce la finestra si chiude comunque e il chiamante riceve null
        progress.EseguiBloccante(() -> {
            progress.Titolo("Backup della dichiarazione definitiva");
            progress.SetLabel("Preparazione...");
            creato[0] = Backup_Restore.Esegui(new Backup_Restore.OpzioniBackup(), progress);
        });
        return creato[0];
    }

    /** Toglie il segno di definitiva, previa conferma. @return {@code true} se tolto */
    public static boolean TogliDefinitiva(Dichiarazioni.Dichiarazione D, Window owner) {
        if (D == null || !D.Definitiva) {
            return false;
        }
        AppDialog.DialogResult r = AppDialog.builder(owner)
                .windowTitle("Dichiarazione definitiva")
                .bodyTitle("Togliere il segno di definitiva?")
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.WARNING)
                .message("Dichiarazione " + D.Descrizione() + " del " + D.Creata)
                .details("Non resterà nessuna dichiarazione " + D.Descrizione() + " definitiva." + (D.Fotografia.isEmpty()
                        ? "<br>I file non vengono toccati."
                        : "<br>La dichiarazione torna in preparazione: i suoi PDF si riscrivono con le risposte di adesso."
                        + "<br>Per correggere una dichiarazione già inviata usa invece Prepara una nuova versione, nella scheda Le mie dichiarazioni, che lascia questa com'è."))
                .action(AppDialog.DialogAction.builder("annulla", "Annulla")
                        .role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("togli", "Togli il segno")
                        .role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (r == null || !r.isAction("togli")) {
            return false;
        }
        try {
            Dichiarazioni.ImpostaDefinitiva(D, false);
            return true;
        } catch (IOException e) {
            LoggerGC.ScriviErrore(e);
            Messaggi.WarningMessage("Dichiarazione definitiva", "Non è stato possibile salvare la scelta.",
                    String.valueOf(e.getMessage()), owner);
            return false;
        }
    }

    /** Modifica la nota. @return {@code true} se cambiata */
    public static boolean ModificaNota(Dichiarazioni.Dichiarazione D, Window owner) {
        if (D == null) {
            return false;
        }
        AppDialog.DialogResult r = AppDialog.builder(owner)
                .windowTitle("Nota della dichiarazione")
                .bodyTitle("Nota")
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.INFO)
                .message("Dichiarazione " + D.Descrizione() + " del " + D.Creata)
                .details("Ad esempio la data di invio o il numero di protocollo telematico.")
                .textAreaField("Nota:", D.Nota)
                .textAreaSize(8, 40)
                .resizable(true)
                .action(AppDialog.DialogAction.builder("annulla", "Annulla")
                        .role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("salva", "Salva")
                        .role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (r == null || !r.isAction("salva")) {
            return false;
        }
        try {
            Dichiarazioni.ImpostaNota(D, r.getInputValue());
            return true;
        } catch (IOException e) {
            LoggerGC.ScriviErrore(e);
            Messaggi.WarningMessage("Nota", "Non è stato possibile salvare la nota.", String.valueOf(e.getMessage()), owner);
            return false;
        }
    }

    /**
     * Elimina le dichiarazioni, previa conferma. Se fra queste c'è una definitiva la conferma è doppia.
     *
     * @return {@code true} se almeno una è stata eliminata
     */
    public static boolean Elimina(List<Dichiarazioni.Dichiarazione> Elenco, Window owner) {
        if (Elenco == null || Elenco.isEmpty()) {
            return false;
        }
        int definitive = 0;
        for (Dichiarazioni.Dichiarazione d : Elenco) {
            if (d.Definitiva) {
                definitive++;
            }
        }
        AppDialog.DialogResult r = AppDialog.builder(owner)
                .windowTitle("Conferma eliminazione")
                .bodyTitle("Eliminare " + (Elenco.size() == 1 ? "questa dichiarazione" : Elenco.size() + " dichiarazioni") + "?")
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.WARNING)
                .message("")
                .details("Vengono cancellati i PDF, l'Excel, i documenti di origine copiati, gli allegati e la nota."
                        + "<br><br>L'operazione non è reversibile, salvo ripristinare un backup che le contiene.")
                .action(AppDialog.DialogAction.builder("annulla", "Annulla")
                        .role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("elimina", "Elimina")
                        .role(AppDialog.ActionRole.DANGER).build())
                .showDialog();
        if (r == null || !r.isAction("elimina")) {
            return false;
        }
        if (definitive > 0) {
            AppDialog.DialogResult r2 = AppDialog.builder(owner)
                    .windowTitle("Conferma eliminazione")
                    .bodyTitle(definitive == 1 ? "Stai eliminando una dichiarazione definitiva" : "Stai eliminando " + definitive + " dichiarazioni definitive")
                    .showTitleInBody(true)
                    .theme()
                    .type(AppDialog.DialogType.WARNING)
                    .message("")
                    .details("La definitiva è quella segnata come presentata. Dopo l'eliminazione per quell'anno non ne resterà nessuna.")
                    .action(AppDialog.DialogAction.builder("annulla", "Annulla")
                            .role(AppDialog.ActionRole.SECONDARY).build())
                    .action(AppDialog.DialogAction.builder("elimina", "Elimina comunque")
                            .role(AppDialog.ActionRole.DANGER).build())
                    .showDialog();
            if (r2 == null || !r2.isAction("elimina")) {
                return false;
            }
        }
        int eliminate = 0;
        for (Dichiarazioni.Dichiarazione d : Elenco) {
            if (Dichiarazioni.Elimina(d)) {
                eliminate++;
            }
        }
        return eliminate > 0;
    }

    /**
     * Esporta la dichiarazione come zip (PDF, Excel, manifest) in una cartella scelta dall'utente.
     *
     * @return il file creato, {@code null} se annullato o fallito
     */
    public static File Esporta(Dichiarazioni.Dichiarazione D, Window owner) {
        if (D == null || D.Cartella == null) {
            return null;
        }
        JFileChooser fc = new JFileChooser(DatabaseH2.Pers_Opzioni_Leggi(OPZIONE_CARTELLA_ESPORTA, ""));
        fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        fc.setDialogTitle("Cartella in cui esportare la dichiarazione");
        if (fc.showSaveDialog(owner) != JFileChooser.APPROVE_OPTION || fc.getSelectedFile() == null) {
            return null;
        }
        File cartella = fc.getSelectedFile();
        DatabaseH2.Pers_Opzioni_Scrivi(OPZIONE_CARTELLA_ESPORTA, cartella.getAbsolutePath());
        File zip = new File(cartella, "Dichiarazione_" + D.Id() + ".zip");
        try {
            ScriviZip(D, zip);
        } catch (IOException e) {
            zip.delete();
            LoggerGC.ScriviErrore(e);
            Messaggi.WarningMessage("Esportazione", "Esportazione non riuscita.", String.valueOf(e.getMessage()), owner);
            return null;
        }
        Messaggi.SuccessMessage("Esportazione", "Dichiarazione esportata in " + zip.getAbsolutePath(), owner);
        return zip;
    }

    /**
     * Apre il report HTML di una dichiarazione. Se è stata archiviata con il suo report (sempre dalla versione che lo
     * ha introdotto) apre quello, che dice i dati di quel giorno. Altrimenti lo crea adesso con i dati attuali del programma,
     * lo salva nella cartella scelta (mai dentro la dichiarazione archiviata, che non si modifica) e lo apre.
     *
     * <p>Una dichiarazione di un altro profilo non si può rifare: i dati attuali sono quelli del profilo aperto.
     *
     * @return il file aperto, {@code null} se non c'è niente da aprire o l'utente annulla
     */
    public static File ApriReport(Dichiarazioni.Dichiarazione D, Window owner) {
        if (D == null || D.Cartella == null) {
            return null;
        }
        if (!Principale_ReportHtml_Dati.Previsto(D)) {
            Messaggi.WarningMessage("Report", "Per questa dichiarazione non c'è un report.",
                    "Il report è previsto per i quadri W/RW e T/RT.", owner);
            return null;
        }
        String nome = Principale_ReportHtml_Dati.NomeFile(D);
        File archiviato = new File(D.Cartella, nome);
        if (D.File.containsKey(nome) && archiviato.isFile()) {
            ApriFile(archiviato, owner);
            return archiviato;
        }
        if (Dichiarazioni.DaAltroProfilo(D)) {
            Messaggi.WarningMessage("Report", "Questa dichiarazione è di un altro profilo.",
                    "Il report si crea con i dati del profilo aperto: apri quel profilo per farlo.", owner);
            return null;
        }
        JFileChooser fc = new JFileChooser(DatabaseH2.Pers_Opzioni_Leggi(OPZIONE_CARTELLA_ESPORTA, ""));
        fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        fc.setDialogTitle("Cartella in cui salvare il report");
        if (fc.showSaveDialog(owner) != JFileChooser.APPROVE_OPTION || fc.getSelectedFile() == null) {
            return null;
        }
        File cartella = fc.getSelectedFile();
        DatabaseH2.Pers_Opzioni_Scrivi(OPZIONE_CARTELLA_ESPORTA, cartella.getAbsolutePath());
        File destinazione = new File(cartella, nome);
        if (destinazione.exists() && Dialoghi.showConfirmDialog(owner, "Nella cartella c'è già " + nome + ". Lo sostituisco?",
                "Report", javax.swing.JOptionPane.YES_NO_OPTION) != javax.swing.JOptionPane.YES_OPTION) {
            return null;
        }
        try {
            Principale_ReportHtml_Dati.Scrivi(cartella, D, null);
        } catch (IOException | RuntimeException e) {
            LoggerGC.ScriviErrore(e);
            Messaggi.WarningMessage("Report", "Report non creato.", String.valueOf(e.getMessage()), owner);
            return null;
        }
        ApriFile(destinazione, owner);
        return destinazione;
    }

    /**
     * Allega un file scelto dall'utente (per esempio la ricevuta di presentazione) alla dichiarazione.
     *
     * @return {@code true} se allegato
     */
    public static boolean AggiungiAllegato(Dichiarazioni.Dichiarazione D, Window owner) {
        if (D == null) {
            return false;
        }
        JFileChooser fc = new JFileChooser(DatabaseH2.Pers_Opzioni_Leggi(OPZIONE_CARTELLA_ALLEGATI, ""));
        fc.setDialogTitle("File da allegare alla dichiarazione " + D.Descrizione());
        if (fc.showOpenDialog(owner) != JFileChooser.APPROVE_OPTION || fc.getSelectedFile() == null
                || !fc.getSelectedFile().isFile()) {
            return false;
        }
        DatabaseH2.Pers_Opzioni_Scrivi(OPZIONE_CARTELLA_ALLEGATI, fc.getSelectedFile().getParent());
        try {
            Dichiarazioni.AggiungiAllegato(D, fc.getSelectedFile());
            return true;
        } catch (IOException e) {
            LoggerGC.ScriviErrore(e);
            Messaggi.WarningMessage("Allegato", "Il file non è stato allegato.", String.valueOf(e.getMessage()), owner);
            return false;
        }
    }

    /** Toglie un allegato, previa conferma. @return {@code true} se tolto */
    public static boolean RimuoviAllegato(Dichiarazioni.Dichiarazione D, String Nome, Window owner) {
        if (D == null || Nome == null) {
            return false;
        }
        AppDialog.DialogResult r = AppDialog.builder(owner)
                .windowTitle("Allegato")
                .bodyTitle("Togliere l'allegato?")
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.WARNING)
                .message(Nome)
                .details("Il file viene cancellato dalla cartella della dichiarazione.")
                .action(AppDialog.DialogAction.builder("annulla", "Annulla")
                        .role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("togli", "Togli")
                        .role(AppDialog.ActionRole.DANGER).build())
                .showDialog();
        if (r == null || !r.isAction("togli")) {
            return false;
        }
        try {
            Dichiarazioni.RimuoviAllegato(D, Nome);
            return true;
        } catch (IOException e) {
            LoggerGC.ScriviErrore(e);
            Messaggi.WarningMessage("Allegato", "L'allegato non è stato tolto.", String.valueOf(e.getMessage()), owner);
            return false;
        }
    }

    /** Ultima cartella da cui si è allegato un file ({@code personale.mv.db}). */
    static final String OPZIONE_CARTELLA_ALLEGATI = "Dichiarazioni_CartellaAllegati";

    /**
     * Mostra le differenze fra due dichiarazioni della stessa famiglia in una tabella
     * ({@link Dichiarazioni#Confronta}). La più vecchia va nella prima colonna.
     */
    public static void MostraConfronto(Dichiarazioni.Dichiarazione A, Dichiarazioni.Dichiarazione B, Window owner) {
        if (A == null || B == null) {
            return;
        }
        if (A.Fam != B.Fam) {
            Messaggi.InfoMessage("Confronta", "Si confrontano solo dichiarazioni dello stesso quadro.",
                    "Una è " + A.Fam.Etichetta + ", l'altra " + B.Fam.Etichetta + ".", owner);
            return;
        }
        if ((A.Anno + A.Creata).compareTo(B.Anno + B.Creata) > 0) {
            Dichiarazioni.Dichiarazione t = A;
            A = B;
            B = t;
        }
        List<String[]> diff = Dichiarazioni.Confronta(A, B);
        if (diff.isEmpty()) {
            Messaggi.SuccessMessage("Confronta", "Le due dichiarazioni hanno gli stessi valori, opzioni ed errori.", owner);
            return;
        }
        String colA = A.Anno + " del " + A.Creata;
        String colB = B.Anno + " del " + B.Creata;
        javax.swing.table.DefaultTableModel modello = new javax.swing.table.DefaultTableModel(
                new Object[]{"Voce", colA, colB}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        for (String[] d : diff) {
            modello.addRow(d);
        }
        javax.swing.JTable tabella = new javax.swing.JTable(modello);
        tabella.setAutoCreateRowSorter(true);
        Tabelle.Tabelle_ApplicaHeaderBoldCentrato(tabella);
        Tabelle.ColoraTabellaSemplice(tabella);
        tabella.getColumnModel().getColumn(0).setPreferredWidth(420);
        tabella.getColumnModel().getColumn(1).setPreferredWidth(260);
        tabella.getColumnModel().getColumn(2).setPreferredWidth(260);
        javax.swing.JScrollPane sp = new javax.swing.JScrollPane(tabella);
        sp.setPreferredSize(new java.awt.Dimension(960, Math.min(520, 60 + 22 * diff.size())));
        javax.swing.JPanel p = new javax.swing.JPanel(new java.awt.BorderLayout(0, 8));
        p.add(new javax.swing.JLabel(diff.size() + (diff.size() == 1 ? " differenza" : " differenze")
                + " fra le dichiarazioni " + A.Fam.Etichetta + " " + colA + " e " + colB + "."), java.awt.BorderLayout.NORTH);
        p.add(sp, java.awt.BorderLayout.CENTER);
        Dialoghi.showMessageDialog(owner, p, "Confronto fra dichiarazioni", javax.swing.JOptionPane.PLAIN_MESSAGE);
    }

    /** Scrive nello zip i file della cartella della dichiarazione (manifest e documenti di origine compresi). */
    static void ScriviZip(Dichiarazioni.Dichiarazione D, File Zip) throws IOException {
        if (!D.Cartella.isDirectory()) {
            throw new IOException("cartella non leggibile: " + D.Cartella);
        }
        List<java.nio.file.Path> file;
        try (java.util.stream.Stream<java.nio.file.Path> s = Files.walk(D.Cartella.toPath())) {
            file = s.filter(Files::isRegularFile).sorted().toList();
        }
        try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(Zip))) {
            for (java.nio.file.Path f : file) {
                if (Dichiarazioni.FileDiBlocco(f.getFileName().toString())) {
                    continue;
                }
                String rel = D.Cartella.toPath().relativize(f).toString().replace(File.separatorChar, '/');
                out.putNextEntry(new ZipEntry(D.Id() + "/" + rel));
                out.write(Files.readAllBytes(f));
                out.closeEntry();
            }
        }
    }

    /**
     * Su richiesta (pulsante <i>Continuità</i>): confronta la dichiarazione W/RW selezionata con la
     * definitiva W/RW dell'anno prima, alle condizioni di {@link Dichiarazioni#ConfrontaContinuita}.
     * Non è automatico di proposito: con molte opzioni di calcolo i due valori differiscono per costruzione.
     */
    public static void VerificaContinuita(Dichiarazioni.Dichiarazione D, Window owner) {
        if (D == null || D.Fam != Dichiarazioni.Famiglia.RW) {
            return;
        }
        String annoPrec;
        try {
            annoPrec = String.valueOf(Integer.parseInt(D.Anno) - 1);
        } catch (NumberFormatException e) {
            return;
        }
        Dichiarazioni.Dichiarazione prec = Dichiarazioni.Definitiva(Dichiarazioni.Famiglia.RW, annoPrec);
        if (prec == null) {
            Messaggi.InfoMessage("Continuità", "Nessun confronto possibile.",
                    "Non c'è una dichiarazione W/RW definitiva per l'anno " + annoPrec + ".", owner);
            return;
        }
        Dichiarazioni.Continuita c = Dichiarazioni.ConfrontaContinuita(prec, D);
        if (!c.NonVerificabile.isEmpty()) {
            Messaggi.InfoMessage("Continuità", "Confronto non verificabile con queste opzioni.", c.NonVerificabile, owner);
            return;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("Confrontata la definitiva ").append(annoPrec).append(" del ").append(prec.Creata)
                .append(" con la dichiarazione ").append(D.Anno).append(" del ").append(D.Creata)
                .append(": ").append(c.Confrontati).append(c.Confrontati == 1 ? " rigo." : " righi.");
        if (!c.Differenze.isEmpty()) {
            sb.append("<br><br><b>Valori che non coincidono:</b><br>").append(String.join("<br>", c.Differenze));
            if (!c.OpzioniInUnaSola.isEmpty()) {
                sb.append("<br><br><b>Opzioni scritte in una sola delle due dichiarazioni, possono spiegare la differenza:</b><br>")
                        .append(String.join("<br>", c.OpzioniInUnaSola));
            }
        }
        if (!c.NonConfrontati.isEmpty()) {
            sb.append("<br><br><b>Righi non confrontati:</b><br>").append(String.join("<br>", c.NonConfrontati));
        }
        Messaggi.Message("Continuità",
                c.Differenze.isEmpty() ? "I valori finali " + annoPrec + " coincidono con i valori iniziali " + D.Anno + "."
                        : c.Differenze.size() + (c.Differenze.size() == 1 ? " rigo non coincide." : " righi non coincidono."),
                sb.toString(),
                c.Differenze.isEmpty() ? AppDialog.DialogType.SUCCESS : AppDialog.DialogType.WARNING, owner);
    }

    /** Apre un file con l'applicazione predefinita del sistema, avvisando se non è possibile. */
    public static void ApriFile(File f, Window owner) {
        if (owner != null) {
            owner.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        }
        try {
            if (f == null || !f.exists()) {
                Messaggi.WarningMessage("File mancante", "Il file non esiste più.", f == null ? "" : f.getAbsolutePath(), owner);
                return;
            }
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(f);
            }
        } catch (IOException | RuntimeException e) {
            LoggerGC.ScriviErrore(e);
            Messaggi.WarningMessage("Apertura file", "Impossibile aprire il file.", f.getAbsolutePath(), owner);
        } finally {
            if (owner != null) {
                owner.setCursor(Cursor.getDefaultCursor());
            }
        }
    }

    // =================================================================================================
    // ETICHETTA "VALORI DIVERSI DALLA DEFINITIVA"
    // =================================================================================================
    /**
     * Le prime differenze di un anno, per il suggerimento dell'etichetta rossa dei quadri e del tab ISEE.
     *
     * @param Anno l'anno come lo legge l'utente (per la DSU {@link Dichiarazioni.Dichiarazione#Descrizione()})
     * @param Diff le differenze di {@link Dichiarazioni#Confronta}: voce, valore nella definitiva, valore ora
     */
    public static String TestoDifferenze(String Anno, Dichiarazioni.Dichiarazione Def, List<String[]> Diff) {
        StringBuilder sb = new StringBuilder("<b>").append(Anno).append("</b>, definitiva del ").append(Def.Creata)
                .append(": ").append(Diff.size()).append(Diff.size() == 1 ? " differenza" : " differenze").append("<br>");
        if (Dichiarazioni.DaAltroProfilo(Def)) {
            sb.append("&nbsp;&nbsp;la definitiva è stata generata in un altro profilo<br>");
        }
        int n = 0;
        for (String[] d : Diff) {
            if (n++ == 12) {
                sb.append("&nbsp;&nbsp;...<br>");
                break;
            }
            sb.append("&nbsp;&nbsp;").append(d[0]).append(": ").append(d[1].isBlank() ? "(vuoto)" : d[1])
                    .append(" nella definitiva, ").append(d[2].isBlank() ? "(vuoto)" : d[2]).append(" ora");
            if (d[0].startsWith(PREFISSO_TOT_DERIVATI) && d[1].isBlank()) sb.append(" (la definitiva non comprendeva i redditi da derivati)");
            sb.append("<br>");
        }
        return sb.toString();
    }

    /**
     * Mostra (o nasconde, se {@code Anni} è vuota) l'etichetta rossa "valori diversi dalla definitiva", con le
     * differenze nel suggerimento. Solo l'effetto, nessuna indicazione su cosa fare.
     */
    public static void MostraEtichettaDefinitiva(javax.swing.JLabel Etichetta, List<String> Anni, StringBuilder Dettaglio) {
        if (Anni.isEmpty()) {
            Etichetta.setVisible(false);
            return;
        }
        Etichetta.setText("Valori diversi dalla dichiarazione definitiva " + String.join(", ", Anni));
        Etichetta.setToolTipText("<html>" + Dettaglio + "<br>Il confronto completo si fa dall'archivio delle dichiarazioni"
                + " (pulsante Confronta). Clic per aprirlo.</html>");
        Etichetta.setVisible(true);
    }

    // =================================================================================================
    // RIGHE PER LE DUE TABELLE DEL PANNELLO
    // =================================================================================================
    /** Intestazioni della tabella superiore: devono corrispondere a {@link #RigheElenco}. */
    static final String[] COLONNE_ELENCO = {
        "Anno", "Quadri", "Definitiva", "Generata il", "Valore finale / Plusvalenze", "Imposta / Corrispettivi",
        "Errori", "File", "Versione", "Nota"
    };

    /**
     * @return una riga per dichiarazione; la colonna 2 (definitiva) è un {@code Boolean}
     */
    public static List<Object[]> RigheElenco(List<Dichiarazioni.Dichiarazione> Elenco) {
        List<Object[]> righe = new ArrayList<>();
        for (Dichiarazioni.Dichiarazione d : Elenco) {
            String v1, v2;
            if (d.Fam == Dichiarazioni.Famiglia.RW) {
                v1 = d.Totali.getOrDefault(TOT_RW_FINALE, "");
                v2 = d.Totali.getOrDefault(TOT_RW_IC, "");
            } else if (d.Fam == Dichiarazioni.Famiglia.ISEE) {
                //Nessuna imposta: la seconda colonna resta vuota
                v1 = d.Totali.getOrDefault(TOT_ISEE_VALORE, "");
                v2 = "";
            } else {
                v1 = d.Totali.getOrDefault(TOT_RT_PLUS, "");
                v2 = d.Totali.getOrDefault(TOT_RT_CORRISPETTIVI, "");
            }
            boolean integri = true;
            for (Dichiarazioni.StatoFile s : Dichiarazioni.VerificaIntegrita(d).values()) {
                integri &= s == Dichiarazioni.StatoFile.INTEGRO;
            }
            righe.add(new Object[]{
                d.Anno,
                d.Fam.Etichetta,
                d.Definitiva,
                d.Creata,
                v1,
                v2,
                d.Errori.isBlank() ? "" : "Sì",
                integri ? "integri" : "da verificare",
                d.Versione,
                NotaElenco(d)
            });
        }
        return righe;
    }

    /**
     * La colonna «Nota» dell'elenco: la nota breve della soglia dei 51.645,69 euro, se la dichiarazione ne ha una, poi la
     * nota scritta dall'utente. Solo per la lettura: la nota dell'utente resta quella salvata nel manifest.
     */
    static String NotaElenco(Dichiarazioni.Dichiarazione d) {
        String soglia = Principale_RT_Soglia.NotaElenco(d.Totali);
        String utente = d.Nota.replace('\n', ' ');
        if (soglia.isEmpty() || utente.isBlank()) {
            return soglia.isEmpty() ? utente : soglia;
        }
        return soglia + " - " + utente;
    }

    /** Voce del dettaglio con il riepilogo dei documenti di origine: un doppio clic apre la loro cartella. */
    static final String RIGA_DOCUMENTI = "Documenti di origine";

    /** Totali scritti dalla generazione W/RW e letti dall'elenco. */
    public static final String TOT_RW_INIZIALE = "Valore iniziale complessivo (crypto)";
    public static final String TOT_RW_FINALE = "Valore finale complessivo (crypto)";
    public static final String TOT_RW_IC = "IC dovuta complessiva";
    /** IVAFE dei righi codice 9 (derivati), scritto solo se il quadro ne ha. */
    public static final String TOT_RW_DER_IVAFE = "IVAFE dei contratti derivati (codice 9)";
    /** Vedi {@link Dichiarazioni#OPZIONE_METODO_RW}. */
    public static final String OPZIONE_METODO_RW = Dichiarazioni.OPZIONE_METODO_RW;
    /** Vedi {@link Dichiarazioni#METODO_RW_SOLO_VALORI_INIZIO_FINE}. */
    public static final String METODO_RW_SOLO_VALORI_INIZIO_FINE = Dichiarazioni.METODO_RW_SOLO_VALORI_INIZIO_FINE;
    /** Totali scritti dalla generazione T/RT e letti dall'elenco. */
    public static final String TOT_RT_COSTI = "Totale dei costi o valori di acquisto";
    public static final String TOT_RT_CORRISPETTIVI = "Totale dei corrispettivi";
    public static final String TOT_RT_PLUS = "Plusvalenze realizzate";
    /** Prefisso comune dei totali dei redditi da derivati (sezione II-A del RT, sezione II del T), vedi {@link #AggiungiTotaliDerivati}. */
    public static final String PREFISSO_TOT_DERIVATI = "Redditi da derivati: ";
    public static final String TOT_RT_DER_POSITIVI = PREFISSO_TOT_DERIVATI + "differenziali positivi e proventi (RT11/T11 col. 1)";
    public static final String TOT_RT_DER_NEGATIVI = PREFISSO_TOT_DERIVATI + "differenziali negativi e oneri (RT11/T11 col. 2)";
    public static final String TOT_RT_DER_RISULTATO = PREFISSO_TOT_DERIVATI + "risultato (RT52)";

    /**
     * Scrive nei totali di una dichiarazione T/RT i redditi da derivati dell'anno, ai centesimi, <b>solo se l'anno ne ha</b>: le
     * definitive archiviate prima non hanno queste voci, e un totale vuoto contro uno zero risulterebbe diverso. Così un anno senza
     * derivati resta identico, e una definitiva di un anno con derivati stampata senza di loro risulta diversa (decisione R4 del
     * 19/11/2026, {@link #TestoDifferenze} lo dice).
     */
    public static void AggiungiTotaliDerivati(Map<String, String> Totali, Principale_RT_Derivati.Esito Derivati) {
        if (Derivati == null || !Derivati.presente()) return;
        Totali.put(TOT_RT_DER_POSITIVI, Derivati.positivi.toPlainString());
        Totali.put(TOT_RT_DER_NEGATIVI, Derivati.negativi.toPlainString());
        Totali.put(TOT_RT_DER_RISULTATO, Derivati.risultatoCentesimi().toPlainString());
    }
    /** Totale scritto dalla generazione del prospetto DSU ({@link Principale_ISEE_Prospetto}) e letto dall'elenco. */
    public static final String TOT_ISEE_VALORE = "Valore complessivo al 31/12 (Sez. I e II)";
    /** Avviso sui derivati nei totali W/RW e T/RT ({@link Derivati#TestoAvvisoArchivio}): fuori dal confronto con la definitiva. */
    public static final String TOT_AVVISO = "Avviso";

    /**
     * Righe della tabella inferiore ({@code Voce}, {@code Valore}): stato, totali, righi, file con la
     * loro integrità, nota e opzioni di calcolo.
     */
    public static List<Object[]> RigheDettaglio(Dichiarazioni.Dichiarazione D) {
        List<Object[]> righe = new ArrayList<>();
        if (D == null) {
            return righe;
        }
        righe.add(new Object[]{"Dichiarazione", D.Fam == Dichiarazioni.Famiglia.ISEE
                ? D.Descrizione()
                : D.Fam.Etichetta + " anno d'imposta " + D.Anno});
        righe.add(new Object[]{"Generata il", D.Creata + " (versione " + D.Versione + ")"});
        if (Dichiarazioni.DaAltroProfilo(D)) {
            righe.add(new Object[]{"Profilo", (D.ProfiloNome.isBlank() ? ProfiliUtente.NOME_PREDEFINITO : D.ProfiloNome)
                    + ", diverso dal profilo aperto"});
        } else if (!D.ProfiloNome.isBlank()) {
            righe.add(new Object[]{"Profilo", D.ProfiloNome});
        }
        if (!D.Contribuente.isBlank()) {
            righe.add(new Object[]{"Contribuente", D.Contribuente});
        }
        if (!D.CodiceFiscale.isBlank()) {
            righe.add(new Object[]{"Codice fiscale", D.CodiceFiscale});
        }
        righe.add(new Object[]{"Stato", D.Definitiva ? "Definitiva dal " + D.DefinitivaDal
                : Principale_DichiarazioneAnno.InPreparazione(D) ? "In preparazione, i PDF seguono le risposte date nel programma" : "Non definitiva"});
        if (!D.Aggiornata.isEmpty()) {
            righe.add(new Object[]{"PDF riscritti il", D.Aggiornata});
        }
        righe.add(new Object[]{"Errori al momento della stampa", D.Errori.isBlank() ? "nessuno" : D.Errori});
        if (!D.Nota.isBlank()) {
            righe.add(new Object[]{"Nota", D.Nota.replace('\n', ' ')});
        }
        if (!D.Backup.isBlank()) {
            boolean presente = new File(VarStatiche.getCartella_ArchivioBackup(), D.Backup).isFile();
            righe.add(new Object[]{"Backup dei dati", D.Backup + (presente ? "" : " (non più presente)")});
        }
        for (Map.Entry<String, String> e : D.Totali.entrySet()) {
            righe.add(new Object[]{e.getKey(), e.getValue()});
        }
        int n = 1;
        for (Map<String, String> rigo : D.Righi) {
            StringBuilder sb = new StringBuilder();
            String nome = "";
            for (Map.Entry<String, String> e : rigo.entrySet()) {
                if (nome.isEmpty()) {
                    nome = e.getValue();
                    continue;
                }
                if (e.getValue() == null || e.getValue().isBlank()) {
                    continue;
                }
                if (sb.length() > 0) {
                    sb.append("   |   ");
                }
                sb.append(e.getKey()).append(": ").append(e.getValue());
            }
            righe.add(new Object[]{"Rigo " + n++ + " - " + nome, sb.toString()});
        }
        //I documenti di origine possono essere decine: una riga di riepilogo, e una per file solo se non e' integro
        int documenti = 0;
        int giustificativi = 0;
        String prefissoGiustificativi = Dichiarazioni.CARTELLA_DOCUMENTI + "/" + Dichiarazioni.CartellaGiustificativi(D.Anno) + "/";
        int documentiDaVerificare = 0;
        List<Object[]> righeDocumenti = new ArrayList<>();
        for (Map.Entry<String, Dichiarazioni.StatoFile> e : Dichiarazioni.VerificaIntegrita(D).entrySet()) {
            if (!D.Documenti.containsKey(e.getKey())) {
                righe.add(new Object[]{"File " + e.getKey(), e.getValue().Descrizione});
                continue;
            }
            if (e.getKey().startsWith(prefissoGiustificativi)) {
                giustificativi++;
            } else {
                documenti++;
            }
            if (e.getValue() != Dichiarazioni.StatoFile.INTEGRO) {
                documentiDaVerificare++;
                righeDocumenti.add(new Object[]{"File " + e.getKey(), e.getValue().Descrizione});
            }
        }
        if (!D.DocumentiInclusi.isBlank() || D.GiustificativiInclusi) {
            String inclusi = switch (D.DocumentiInclusi) {
                case Dichiarazioni.INCLUSI_ANNO -> "quelli con movimenti del " + D.Anno;
                case Dichiarazioni.INCLUSI_TUTTI -> "quelli con movimenti del " + D.Anno + " e degli anni precedenti";
                default -> "nessuno";
            };
            boolean origineInclusa = Dichiarazioni.INCLUSI_ANNO.equals(D.DocumentiInclusi)
                    || Dichiarazioni.INCLUSI_TUTTI.equals(D.DocumentiInclusi);
            String integrita = documentiDaVerificare == 0 ? "tutti integri" : documentiDaVerificare + " da verificare";
            String testo;
            if (!D.GiustificativiInclusi) {
                testo = documenti == 0 ? "nessuno incluso"
                        : documenti + " file (indice compreso), inclusi " + inclusi + ", " + integrita
                        + ". Doppio clic per aprire la cartella";
            } else {
                //Con i soli giustificativi l'indice dei documenti di origine non conta: non c'e' nessun documento di origine
                String origine = origineInclusa ? documenti + " file (indice compreso), inclusi " + inclusi
                        : "documenti di origine non inclusi";
                testo = origine + ", più " + giustificativi + (giustificativi == 1 ? " giustificativo di spesa" : " giustificativi di spesa")
                        + ", " + integrita + ". Doppio clic per aprire la cartella";
            }
            righe.add(new Object[]{RIGA_DOCUMENTI, testo});
            righe.addAll(righeDocumenti);
        }
        if (D.MovimentiSenzaDocumento > 0) {
            righe.add(new Object[]{"Movimenti dell'anno senza documento di origine", String.valueOf(D.MovimentiSenzaDocumento)});
        }
        for (Map.Entry<String, String> e : D.Opzioni.entrySet()) {
            righe.add(new Object[]{"Opzione: " + e.getKey(), e.getValue()});
        }
        return righe;
    }
}
