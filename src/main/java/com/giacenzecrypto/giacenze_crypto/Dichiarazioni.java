package com.giacenzecrypto.giacenze_crypto;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * L'archivio delle dichiarazioni generate: una cartella per ogni stampa dei quadri W/RW o T/RT, con i
 * PDF, l'Excel di dettaglio, a scelta le copie dei documenti di origine dei movimenti
 * ({@link #CARTELLA_DOCUMENTI}) e un {@code manifest.json} che descrive cosa contengono.
 *
 * <p>Logica pura, senza Swing: la generazione dei file sta in {@code Principale} (che ha i dati dei
 * quadri), i dialoghi in {@link Principale_Dichiarazioni}, la parte grafica in
 * {@link GUI_ArchivioDichiarazioni_Pannello}.
 *
 * <p>Tre scelte su cui il resto si appoggia:
 * <ul>
 *   <li><b>Il manifest è l'unica fonte</b>, compresi il segno di <i>definitiva</i> e la nota. Un
 *       registro in {@code personale.mv.db} verrebbe riscritto da un ripristino, mentre le cartelle
 *       delle dichiarazioni al ripristino si aggiungono soltanto ({@link Backup_Restore}): flag e
 *       cartelle andrebbero ognuno per conto suo.</li>
 *   <li><b>Una dichiarazione esiste solo se tutti i suoi file sono stati scritti.</b> I file nascono in
 *       una cartella temporanea dentro l'archivio ({@link #NuovaCartellaTemporanea()}) e
 *       {@link #Registra} la rinomina nel nome definitivo solo alla fine: PDF ed Excel di una
 *       dichiarazione vengono sempre dallo stesso calcolo, oppure non c'è niente.</li>
 *   <li><b>Al massimo una definitiva per anno e famiglia</b> (W/RW e T/RT sono famiglie distinte). Se
 *       un ripristino ne riporta una seconda, vale quella segnata per ultima ({@link #Elenco}).</li>
 * </ul>
 */
public final class Dichiarazioni {

    /** Nome del file che descrive la dichiarazione dentro la sua cartella. */
    public static final String NOME_MANIFEST = "manifest.json";

    /** Prefisso delle cartelle ancora in scrittura: {@link #Elenco} le ignora. */
    static final String PREFISSO_TEMPORANEA = ".in_corso_";

    /** Versione del formato del manifest. */
    static final int FORMATO = 1;

    private static final DateTimeFormatter FMT_NOME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final DateTimeFormatter FMT_LEGGIBILE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** Cartella radice dell'archivio; {@code null} = quella della directory di lavoro. Solo per i test. */
    static File RadiceDiProva = null;

    private Dichiarazioni() {
    }

    /**
     * Le famiglie di dichiarazioni: una definitiva per anno ciascuna. Per la DSU l'anno è quello del patrimonio
     * (31/12), non quello di presentazione: così i documenti di origine sono quelli dei movimenti di quell'anno, come
     * per i quadri. Una versione che non conosce una famiglia ne ignora le cartelle ({@link #Leggi}).
     */
    public enum Famiglia {
        RW("W/RW", "RW"),
        RT("T/RT", "RT"),
        ISEE("DSU", "ISEE");

        /** Etichetta mostrata all'utente. */
        public final String Etichetta;
        /** Sigla usata nel nome della cartella e nel manifest. */
        public final String Sigla;

        Famiglia(String Etichetta, String Sigla) {
            this.Etichetta = Etichetta;
            this.Sigla = Sigla;
        }

        /** @return la famiglia con quella sigla, {@code null} se sconosciuta */
        public static Famiglia DaSigla(String s) {
            for (Famiglia f : values()) {
                if (f.Sigla.equalsIgnoreCase(s)) {
                    return f;
                }
            }
            return null;
        }
    }

    /**
     * Una dichiarazione: quello che il manifest descrive.
     *
     * <p>{@link #Righi}, {@link #Totali} e {@link #Opzioni} sono la fotografia dei valori stampati, presa
     * prima di scrivere i file. Servono al pannello (senza aprire PDF o Excel) e a riconoscere una
     * ristampa identica ({@link #Impronta()}).
     */
    public static final class Dichiarazione {

        /** La cartella; {@code null} per una bozza non ancora registrata. */
        public File Cartella;
        public Famiglia Fam;
        public String Anno = "";
        /** {@code yyyy-MM-dd HH:mm:ss}. */
        public String Creata = "";
        public String Versione = "";
        /**
         * Profilo utente in cui è stata generata ({@link ProfiliUtente}): id e nome. Vuoti nei manifest scritti prima dei
         * profili, che vengono tutti dal profilo principale.
         */
        public String Profilo = "";
        public String ProfiloNome = "";
        /**
         * Intestatario ("Cognome Nome") e codice fiscale del profilo al momento della stampa
         * ({@link ProfiliUtente.DatiContribuente}): la stessa fotografia riportata nei PDF. Vuoti se il profilo non li aveva
         * e nei manifest scritti prima. Fuori da {@link #Impronta()}: una ristampa identica resta tale.
         */
        public String Contribuente = "";
        public String CodiceFiscale = "";
        /** Descrizione degli errori presenti al momento della stampa, vuota se non ce n'erano. */
        public String Errori = "";
        /** Voce → valore, nell'ordine in cui vanno mostrati. */
        public final Map<String, String> Totali = new LinkedHashMap<>();
        /** Un rigo per ogni rigo del quadro: intestazione → valore. */
        public final List<Map<String, String>> Righi = new ArrayList<>();
        /** Opzione di calcolo → valore scelto. */
        public final Map<String, String> Opzioni = new LinkedHashMap<>();
        /** Nome del file → SHA-256, scritto da {@link #Registra}. */
        public final Map<String, String> File = new LinkedHashMap<>();
        public boolean Definitiva;
        /** Quando è stata segnata definitiva ({@code yyyy-MM-dd HH:mm:ss}), vuoto se non lo è. */
        public String DefinitivaDal = "";
        public String Nota = "";
        /**
         * Nome dell'archivio di backup creato quando è stata segnata definitiva ({@code ArchivioBackup/}),
         * vuoto se non c'è: è ciò che permette di ricostruire i dati da cui sono nati i valori dichiarati.
         */
        public String Backup = "";
        /** File allegati dall'utente (ricevuta, modello inviato): nome nella cartella → SHA-256. */
        public final Map<String, String> Allegati = new LinkedHashMap<>();
        /**
         * Documenti di origine copiati nella dichiarazione (vedi {@link #CopiaDocumenti}): percorso relativo
         * alla cartella, con {@code /}, → SHA-256. Comprende l'indice. Come gli allegati, non entrano
         * nell'impronta né nel confronto: due stampe con gli stessi valori restano la stessa dichiarazione.
         */
        public final Map<String, String> Documenti = new LinkedHashMap<>();
        /** Quali documenti di origine sono stati inclusi ({@link #INCLUSI_ANNO}...), vuoto se la dichiarazione non li prevedeva. */
        public String DocumentiInclusi = "";
        /** {@code true} se sono stati inclusi anche i giustificativi di spesa dell'anno ({@link #CartellaGiustificativi}). */
        public boolean GiustificativiInclusi = false;
        /**
         * Impronta dei righi che i PDF compilano con le risposte dell'utente ({@link Principale_RighiStampa#ImprontaRT}), vuota nei
         * manifest scritti prima e nell'ISEE. Solo un digest, senza importi, e fuori da {@link #Impronta()}: i valori dichiarati non cambiano,
         * ma una ristampa con altre risposte ha dei PDF diversi.
         */
        public String ImprontaRighi = "";
        /**
         * La {@linkplain FotografiaQuadri fotografia} del quadro T/RT o W/RW in JSON, vuota nei manifest scritti prima e nell'ISEE. Chi ce l'ha
         * e non è definitiva è <b>in preparazione</b> ({@link Principale_DichiarazioneAnno#InPreparazione}): i suoi PDF seguono le risposte.
         * Toglierla la blocca per sempre com'è. Fuori da {@link #Impronta()}.
         */
        public String Fotografia = "";
        /** Quando i PDF sono stati riscritti con altre risposte ({@code yyyy-MM-dd HH:mm:ss}), vuoto se sono quelli della generazione. */
        public String Aggiornata = "";
        /**
         * Impronta dei movimenti e delle opzioni da cui è nato il calcolo ({@link Principale_DichiarazioneAnno#ImprontaDati}), vuota se non
         * rilevata: dice che il quadro è da ricalcolare senza ricalcolarlo. Solo un digest, fuori da {@link #Impronta()}.
         */
        public String ImprontaDati = "";
        /** Movimenti dell'anno senza documento di origine al momento della generazione, {@code -1} se non rilevato. */
        public int MovimentiSenzaDocumento = -1;

        /**
         * @return famiglia e anno come li legge l'utente: {@code "W/RW 2024"}, e per la DSU, il cui anno è quello
         *         del patrimonio, {@code "DSU 2026 (patrimonio al 31/12/2024)"}
         */
        public String Descrizione() {
            if (Fam == Famiglia.ISEE) {
                try {
                    return Fam.Etichetta + " " + (Integer.parseInt(Anno) + 2) + " (patrimonio al 31/12/" + Anno + ")";
                } catch (NumberFormatException e) {
                    return Fam.Etichetta + " (patrimonio al 31/12/" + Anno + ")";
                }
            }
            return (Fam == null ? "" : Fam.Etichetta) + " " + Anno;
        }

        /** @return il nome della cartella, che fa da identificativo; vuoto per una bozza */
        public String Id() {
            return Cartella == null ? "" : Cartella.getName();
        }

        /**
         * @return un'impronta di ciò che è stato dichiarato (anno, famiglia, totali, righi, opzioni):
         *         due stampe con la stessa impronta hanno prodotto gli stessi numeri
         */
        public String Impronta() {
            JSONObject o = new JSONObject();
            o.put("anno", Anno);
            o.put("famiglia", Fam == null ? "" : Fam.Sigla);
            o.put("totali", OggettoOrdinato(Totali));
            JSONArray r = new JSONArray();
            for (Map<String, String> rigo : Righi) {
                r.put(OggettoOrdinato(rigo));
            }
            o.put("righi", r);
            o.put("opzioni", OggettoOrdinato(Opzioni));
            o.put("errori", Errori);
            return Sha256(o.toString().getBytes(StandardCharsets.UTF_8));
        }
    }

    // =================================================================================================
    // CARTELLE
    // =================================================================================================
    /** @return la cartella radice dell'archivio (non necessariamente esistente) */
    public static File Radice() {
        return RadiceDiProva != null ? RadiceDiProva : new File(VarStatiche.getCartella_Dichiarazioni());
    }

    /**
     * Crea una cartella temporanea dentro l'archivio in cui scrivere i file di una nuova dichiarazione.
     * Sta nell'archivio e non in {@code Temporanei/} perché la rinomina finale resti sullo stesso disco.
     *
     * @return la cartella creata
     * @throws IOException se non è possibile crearla
     */
    public static File NuovaCartellaTemporanea() throws IOException {
        File radice = Radice();
        if (!radice.exists() && !radice.mkdirs()) {
            throw new IOException("Impossibile creare la cartella " + radice);
        }
        String base = PREFISSO_TEMPORANEA + LocalDateTime.now().format(FMT_NOME);
        File f = new File(radice, base);
        int n = 2;
        while (f.exists()) {
            f = new File(radice, base + "_" + n++);
        }
        if (!f.mkdirs()) {
            throw new IOException("Impossibile creare la cartella " + f);
        }
        return f;
    }

    /** @return data e ora di adesso come nei manifest, {@code yyyy-MM-dd HH:mm:ss} */
    static String Adesso() {
        return LocalDateTime.now().format(FMT_LEGGIBILE);
    }

    /** Cancella una cartella temporanea e quello che contiene. Non fa nulla su {@code null}. */
    public static void Scarta(File Temporanea) {
        if (Temporanea != null) {
            CancellaRicorsivo(Temporanea);
        }
    }

    /**
     * Registra una dichiarazione: calcola gli SHA-256 dei file presenti nella cartella temporanea,
     * scrive il manifest e rinomina la cartella nel nome definitivo {@code <anno>_<sigla>_<data>}.
     *
     * <p>Se qualcosa fallisce la cartella temporanea viene cancellata e nulla risulta registrato.
     *
     * @param Temporanea cartella creata da {@link #NuovaCartellaTemporanea()}, con i file già scritti
     * @param Bozza la descrizione; {@code Creata} e {@code Versione}, se vuoti, vengono valorizzati qui
     * @param FileAttesi i nomi dei file che devono esserci, non vuoti
     * @return la dichiarazione registrata, con {@code Cartella} valorizzata
     * @throws IOException se manca un file atteso o non si riesce a scrivere/rinominare
     */
    public static Dichiarazione Registra(File Temporanea, Dichiarazione Bozza, List<String> FileAttesi) throws IOException {
        try {
            LocalDateTime adesso = LocalDateTime.now();
            if (Bozza.Creata.isEmpty()) {
                Bozza.Creata = adesso.format(FMT_LEGGIBILE);
            }
            if (Bozza.Versione.isEmpty()) {
                Bozza.Versione = VarStatiche.Versione == null ? "" : VarStatiche.Versione;
            }
            if (Bozza.Profilo.isEmpty()) {
                Bozza.Profilo = ProfiliUtente.Aperto().id();
                Bozza.ProfiloNome = ProfiliUtente.Aperto().nome();
                Bozza.Contribuente = ProfiliUtente.Aperto().dati().intestatario();
                Bozza.CodiceFiscale = ProfiliUtente.Aperto().dati().codiceFiscale();
            }
            Bozza.File.clear();
            for (String nome : FileAttesi) {
                File f = new File(Temporanea, nome);
                if (!f.isFile() || f.length() == 0) {
                    throw new IOException("File " + nome + " non generato");
                }
                Bozza.File.put(nome, Sha256(f));
            }
            Files.write(new File(Temporanea, NOME_MANIFEST).toPath(),
                    ManifestAJson(Bozza).toString(2).getBytes(StandardCharsets.UTF_8));

            String base = Bozza.Anno + "_" + Bozza.Fam.Sigla + "_" + adesso.format(FMT_NOME);
            File dest = new File(Temporanea.getParentFile(), base);
            int n = 2;
            while (dest.exists()) {
                dest = new File(Temporanea.getParentFile(), base + "_" + n++);
            }
            Sposta(Temporanea, dest);
            Bozza.Cartella = dest;
            //Sola lettura: aperti dall'archivio, PDF ed Excel non si modificano per sbaglio (il programma
            //che li apre lo dice). Il manifest resta scrivibile per definitiva e nota.
            for (String nome : FileAttesi) {
                new File(dest, nome).setReadOnly();
            }
            for (String rel : Bozza.Documenti.keySet()) {
                new File(dest, rel).setReadOnly();
            }
            for (String nome : Bozza.Allegati.keySet()) {
                new File(dest, nome).setReadOnly();
            }
            return Bozza;
        } catch (IOException | RuntimeException e) {
            Scarta(Temporanea);
            throw e instanceof IOException io ? io : new IOException(e.getMessage(), e);
        }
    }

    // =================================================================================================
    // ELENCO E MODIFICHE
    // =================================================================================================
    /**
     * Legge tutte le dichiarazioni dell'archivio, dalla più recente.
     *
     * <p>Le cartelle temporanee rimaste da una generazione interrotta (più vecchie di un giorno) vengono
     * cancellate. Se per un anno e una famiglia risultano più definitive (succede dopo un ripristino che
     * ha riportato una cartella segnata in un altro momento), resta definitiva quella segnata per ultima
     * e le altre vengono corrette anche su disco.
     *
     * @return l'elenco, ordinato per anno decrescente e poi per data di creazione decrescente
     */
    public static List<Dichiarazione> Elenco() {
        List<Dichiarazione> elenco = new ArrayList<>();
        File[] cartelle = Radice().listFiles(File::isDirectory);
        if (cartelle == null) {
            return elenco;
        }
        long unGiornoFa = System.currentTimeMillis() - 86_400_000L;
        for (File c : cartelle) {
            if (c.getName().startsWith(PREFISSO_TEMPORANEA)) {
                if (c.lastModified() < unGiornoFa) {
                    CancellaRicorsivo(c);
                }
                continue;
            }
            if (c.getName().startsWith(".")) {
                continue;
            }
            Dichiarazione d = Leggi(c);
            if (d != null) {
                elenco.add(d);
            }
        }
        elenco.sort(Comparator.comparing((Dichiarazione d) -> d.Anno).reversed()
                .thenComparing(Comparator.comparing((Dichiarazione d) -> d.Creata).reversed())
                .thenComparing(Comparator.comparing(Dichiarazione::Id).reversed()));
        RisolviDefinitiveDoppie(elenco);
        return elenco;
    }

    /**
     * @return la dichiarazione descritta dal manifest della cartella, {@code null} se il manifest manca
     *         o non è leggibile
     */
    public static Dichiarazione Leggi(File Cartella) {
        File m = new File(Cartella, NOME_MANIFEST);
        if (!m.isFile()) {
            return null;
        }
        try {
            JSONObject o = new JSONObject(Files.readString(m.toPath(), StandardCharsets.UTF_8));
            Dichiarazione d = JsonAManifest(o);
            if (d.Fam == null) {
                return null;
            }
            d.Cartella = Cartella;
            return d;
        } catch (IOException | RuntimeException e) {
            System.out.println("Dichiarazioni.Leggi : manifest illeggibile in " + Cartella + " : " + e.getMessage());
            return null;
        }
    }

    /**
     * @return la definitiva di quell'anno e famiglia, {@code null} se non ce n'è
     */
    public static Dichiarazione Definitiva(Famiglia Fam, String Anno) {
        for (Dichiarazione d : Elenco()) {
            if (d.Definitiva && d.Fam == Fam && d.Anno.equals(Anno)) {
                return d;
            }
        }
        return null;
    }

    /**
     * @return la dichiarazione più recente di quell'anno e famiglia con la stessa impronta della bozza,
     *         {@code null} se l'ultima registrata è diversa (o non ce n'è)
     */
    public static Dichiarazione UltimaUguale(Dichiarazione Bozza) {
        String impronta = Bozza.Impronta();
        for (Dichiarazione d : Elenco()) {
            if (d.Fam == Bozza.Fam && d.Anno.equals(Bozza.Anno)) {
                return impronta.equals(d.Impronta()) ? d : null;
            }
        }
        return null;
    }

    /**
     * Segna (o toglie) la definitiva. Segnarla toglie il segno alle altre dichiarazioni dello stesso anno
     * e famiglia.
     *
     * @throws IOException se non si riesce a riscrivere un manifest
     */
    public static void ImpostaDefinitiva(Dichiarazione D, boolean Definitiva) throws IOException {
        if (Definitiva) {
            for (Dichiarazione altra : Elenco()) {
                if (altra.Definitiva && altra.Fam == D.Fam && altra.Anno.equals(D.Anno)
                        && !altra.Id().equals(D.Id())) {
                    altra.Definitiva = false;
                    altra.DefinitivaDal = "";
                    //Era quella presentata: non torna in preparazione, i suoi PDF devono restare quelli di allora
                    altra.Fotografia = "";
                    Riscrivi(altra);
                }
            }
            D.Definitiva = true;
            D.DefinitivaDal = LocalDateTime.now().format(FMT_LEGGIBILE);
        } else {
            D.Definitiva = false;
            D.DefinitivaDal = "";
        }
        Riscrivi(D);
    }

    /** Sostituisce la nota della dichiarazione. */
    public static void ImpostaNota(Dichiarazione D, String Nota) throws IOException {
        D.Nota = Nota == null ? "" : Nota.strip();
        Riscrivi(D);
    }

    /** Imposta il nome del backup collegato alla dichiarazione. */
    public static void ImpostaBackup(Dichiarazione D, String NomeBackup) throws IOException {
        D.Backup = NomeBackup == null ? "" : NomeBackup;
        Riscrivi(D);
    }

    /** Prefisso dei file allegati nella cartella, così non si confondono con quelli generati. */
    static final String PREFISSO_ALLEGATO = "Allegato - ";

    /**
     * Copia un file nella cartella della dichiarazione come allegato (sola lettura, con SHA-256 nel manifest).
     *
     * @return il nome dato all'allegato nella cartella
     * @throws IOException se la copia o il manifest non si scrivono
     */
    public static String AggiungiAllegato(Dichiarazione D, File Sorgente) throws IOException {
        String nome = NomeLibero(D.Cartella, PREFISSO_ALLEGATO + Sorgente.getName().replace(";", " "));
        File dest = new File(D.Cartella, nome);
        Files.copy(Sorgente.toPath(), dest.toPath());
        try {
            D.Allegati.put(nome, Sha256(dest));
            Riscrivi(D);
        } catch (IOException | RuntimeException e) {
            D.Allegati.remove(nome);
            dest.delete();
            throw e;
        }
        dest.setReadOnly();
        return nome;
    }

    /** @return {@code Base} se nella cartella non c'è, altrimenti lo stesso nome con "(2)", "(3)"... prima dell'estensione */
    private static String NomeLibero(File Cartella, String Base) {
        String nome = Base;
        int punto = Base.lastIndexOf('.');
        for (int n = 2; new File(Cartella, nome).exists(); n++) {
            nome = punto > PREFISSO_ALLEGATO.length()
                    ? Base.substring(0, punto) + " (" + n + ")" + Base.substring(punto)
                    : Base + " (" + n + ")";
        }
        return nome;
    }

    /**
     * Copia in una cartella temporanea gli allegati di una dichiarazione che sta per essere sostituita. Le dichiarazioni sostituite possono
     * essere due (dopo il ripristino di un backup, o se su Windows quella di prima non si è potuta cancellare): lo stesso file non si
     * copia due volte, e due file diversi con lo stesso nome restano tutti e due, il secondo con un numero nel nome.
     *
     * @param Copiati nome → SHA-256 degli allegati già nella cartella temporanea: vi si aggiungono quelli copiati adesso
     * @throws IOException se una copia non riesce: la dichiarazione di prima non va cancellata
     */
    static void CopiaAllegati(Dichiarazione D, File Temporanea, Map<String, String> Copiati) throws IOException {
        Set<String> diPrima = Set.copyOf(Copiati.values());
        for (String nome : D.Allegati.keySet()) {
            File da = new File(D.Cartella, nome);
            if (!da.isFile() || diPrima.contains(Sha256(da))) {
                continue;
            }
            String libero = NomeLibero(Temporanea, nome);
            File a = new File(Temporanea, libero);
            Files.copy(da.toPath(), a.toPath());
            Copiati.put(libero, Sha256(a));
        }
    }

    /**
     * Sostituisce alcuni file della dichiarazione con quelli appena scritti in una cartella temporanea, e riscrive il manifest: o tutti o
     * nessuno. I file di prima si spostano da parte e non si sovrascrivono, perché su Windows un file aperto in un altro programma non si
     * sposta: in quel caso tornano tutti al loro posto e la dichiarazione resta com'era.
     *
     * @param Temporanea cartella di {@link #NuovaCartellaTemporanea()} con i file nuovi; alla fine viene cancellata
     * @param Prima di riscrivere il manifest: i campi da aggiornare insieme ai file
     * @throws IOException se un file non si può sostituire
     */
    static void SostituisciFile(Dichiarazione D, File Temporanea, List<String> Nomi, Runnable Prima) throws IOException {
        File daParte = new File(Temporanea, "prima");
        List<String> spostati = new ArrayList<>(), messi = new ArrayList<>();
        Map<String, String> sha = new LinkedHashMap<>(D.File);
        try {
            if (!daParte.mkdirs()) {
                throw new IOException("Impossibile creare la cartella " + daParte);
            }
            for (String nome : Nomi) {
                File nuovo = new File(Temporanea, nome);
                if (!nuovo.isFile() || nuovo.length() == 0) {
                    throw new IOException("File " + nome + " non generato");
                }
                sha.put(nome, Sha256(nuovo));
            }
            for (String nome : Nomi) {
                File vecchio = new File(D.Cartella, nome);
                if (!vecchio.exists()) {
                    continue;
                }
                Sposta(vecchio, new File(daParte, nome));
                spostati.add(nome);
            }
            for (String nome : Nomi) {
                Sposta(new File(Temporanea, nome), new File(D.Cartella, nome));
                messi.add(nome);
            }
            Map<String, String> shaDiPrima = new LinkedHashMap<>(D.File);
            D.File.clear();
            D.File.putAll(sha);
            try {
                Prima.run();
                Riscrivi(D);
            } catch (IOException | RuntimeException e) {
                D.File.clear();
                D.File.putAll(shaDiPrima);
                throw e;
            }
            for (String nome : Nomi) {
                new File(D.Cartella, nome).setReadOnly();
            }
        } catch (IOException | RuntimeException e) {
            for (String nome : messi) {
                Files.deleteIfExists(new File(D.Cartella, nome).toPath());
            }
            for (String nome : spostati) {
                Sposta(new File(daParte, nome), new File(D.Cartella, nome));
            }
            throw e instanceof IOException io ? io : new IOException(e.getMessage(), e);
        } finally {
            Scarta(Temporanea);
        }
    }

    /** Toglie un allegato: lo cancella dalla cartella e dal manifest. */
    public static void RimuoviAllegato(Dichiarazione D, String Nome) throws IOException {
        if (!D.Allegati.containsKey(Nome)) {
            return;
        }
        D.Allegati.remove(Nome);
        Riscrivi(D);
        File f = new File(D.Cartella, Nome);
        f.setWritable(true);
        Files.deleteIfExists(f.toPath());
    }

    /**
     * @return nome dell'archivio di backup → la definitiva che lo cita, per avvisare prima di cancellarlo
     */
    public static Map<String, Dichiarazione> BackupDelleDefinitive() {
        Map<String, Dichiarazione> m = new LinkedHashMap<>();
        for (Dichiarazione d : Elenco()) {
            if (d.Definitiva && !d.Backup.isBlank()) {
                m.put(d.Backup, d);
            }
        }
        return m;
    }

    // =================================================================================================
    // CONFRONTO FRA DUE DICHIARAZIONI
    // =================================================================================================
    /**
     * Le differenze fra due fotografie degli stessi quadri: totali, righi (riconosciuti per nome, natura e
     * periodo, o per tipologia), errori e opzioni di calcolo. I numeri si confrontano come numeri, così
     * {@code 2.0} e {@code 2.00} sono uguali. Le voci di {@link #OPZIONI_SOLO_CON_I_VALORI} da sole non sono una differenza.
     *
     * @return una riga per differenza: {@code {voce, valore in A, valore in B}}, vuoto se coincidono
     */
    public static List<String[]> Confronta(Dichiarazione A, Dichiarazione B) {
        List<String[]> diff = new ArrayList<>();
        Map<String, String> ta = new LinkedHashMap<>(A.Totali);
        Map<String, String> tb = new LinkedHashMap<>(B.Totali);
        TOTALI_NON_CONFRONTATI.forEach(k -> { ta.remove(k); tb.remove(k); });
        ConfrontaMappe("", ta, tb, diff);
        Map<String, Map<String, String>> ra = RighiPerChiave(A);
        Map<String, Map<String, String>> rb = RighiPerChiave(B);
        java.util.Set<String> chiavi = new java.util.LinkedHashSet<>(ra.keySet());
        chiavi.addAll(rb.keySet());
        for (String k : chiavi) {
            Map<String, String> x = ra.get(k);
            Map<String, String> y = rb.get(k);
            if (x == null) {
                diff.add(new String[]{"Rigo " + k, "(assente)", "presente"});
            } else if (y == null) {
                diff.add(new String[]{"Rigo " + k, "presente", "(assente)"});
            } else {
                ConfrontaMappe("Rigo " + k + ": ", x, y, diff);
            }
        }
        if (!A.Errori.equals(B.Errori)) {
            diff.add(new String[]{"Errori", A.Errori.isBlank() ? "nessuno" : A.Errori, B.Errori.isBlank() ? "nessuno" : B.Errori});
        }
        Map<String, String> oa = new LinkedHashMap<>(A.Opzioni);
        Map<String, String> ob = new LinkedHashMap<>(B.Opzioni);
        OPZIONI_TOLTE.forEach(k -> { oa.remove(k); ob.remove(k); });
        //Fino al 2022 le versioni prima della 1.0.68 scrivevano qui la regola degli anni dopo (B76): quella vera è in Principale_RT_Opzioni.SCAMBI_2022
        if (A.Fam == Famiglia.RT && A.Anno.trim().compareTo("2023") < 0) {
            oa.remove(Principale_RT_Opzioni.SCAMBI);
            ob.remove(Principale_RT_Opzioni.SCAMBI);
        }
        //diff ha solo i valori, a questo punto: totali, righi ed errori
        if (diff.isEmpty()) {
            OPZIONI_SOLO_CON_I_VALORI.forEach(k -> { oa.remove(k); ob.remove(k); });
            for (String k : OPZIONI_SCRITTE_MALE.keySet()) {
                if (OpzioneDubbia(A, k) || OpzioneDubbia(B, k)) {
                    oa.remove(k);
                    ob.remove(k);
                }
            }
        }
        ConfrontaMappe("Opzione: ", oa, ob, diff);
        return diff;
    }

    /**
     * Voci che dipendono anche dalla cache dei prezzi e non solo da quello che ha scelto l'utente: {@code PrezziPoolDex.InfluisceSullAnno}
     * diventa vero al primo prezzo delle pool scaricato per l'anno, da qualunque scheda e anche se il quadro non lo usa. Si riportano solo
     * accanto a dei valori cambiati, che possono spiegare: da sole direbbero diversa una definitiva con gli stessi numeri. Ci sono anche le voci
     * aggiunte dopo per opzioni che esistevano già ({@link Principale_RT_Opzioni#VOCI}), che le dichiarazioni archiviate prima non hanno.
     */
    static final java.util.Set<String> OPZIONI_SOLO_CON_I_VALORI = java.util.stream.Stream.concat(java.util.stream.Stream.of(Principale.NOME_OPZIONE_POOL_DEX),
            Principale_RT_Opzioni.VOCI.stream()).collect(java.util.stream.Collectors.toUnmodifiableSet());

    /** I nomi nel manifest di due opzioni che le versioni fino alla {@link #ULTIMA_CON_OPZIONI_SCRITTE_MALE} potevano scrivere sbagliate. */
    static final String OPZIONE_TRASFERIMENTI = "Trasferimenti tra wallet", OPZIONE_CASHBACK_FIAT = "Cashback come FIAT";
    static final String TRASFERIMENTI_CHIUDONO = "chiudono il periodo e ne aprono uno nuovo", TRASFERIMENTI_ORIGINE = "valore iniziale sul wallet di origine",
            TRASFERIMENTI_NON_CONTANO = "non conteggiati";

    /**
     * Le voci lette da una pagina che all'avvio non riprendeva la scelta salvata (bug B24 e B25): il calcolo usava quella giusta, nel manifest finiva
     * quella con cui la pagina nasceva, che è il valore qui sotto.
     */
    private static final Map<String, String> OPZIONI_SCRITTE_MALE = Map.of(OPZIONE_TRASFERIMENTI, TRASFERIMENTI_CHIUDONO, OPZIONE_CASHBACK_FIAT, "dal 2010");
    static final String ULTIMA_CON_OPZIONI_SCRITTE_MALE = "1.0.67.02";

    /**
     * @return {@code true} se la voce può essere sbagliata: il testo è quello con cui nasceva la pagina e la dichiarazione è di una versione col difetto.
     *         Da sola non è una differenza: se la scelta è davvero cambiata, di solito sono cambiati anche i valori
     */
    static boolean OpzioneDubbia(Dichiarazione D, String Voce) {
        String sospetto = OPZIONI_SCRITTE_MALE.get(Voce);
        return sospetto != null && sospetto.equals(D.Opzioni.get(Voce)) && !D.Versione.isBlank()
                && Funzioni.ConfrontaVersioni(D.Versione, ULTIMA_CON_OPZIONI_SCRITTE_MALE) <= 0;
    }

    /**
     * Opzioni che il programma non ha più: restano scritte nei manifest delle dichiarazioni già archiviate, ma una
     * bozza nuova non le ha, e senza questo elenco ogni definitiva risulterebbe diversa dal ricalcolo. Un effetto
     * sui valori, se c'è, compare comunque fra le differenze dei totali e dei righi.
     */
    static final java.util.Set<String> OPZIONI_TOLTE = java.util.Set.of(
            //tolta il 2026-10-25: gli alias dei prezzi valgono per tutti gli anni (AliasPrezziToken)
            "Prezzi dagli exchange anche per gli anni già dichiarati");

    /**
     * Voci dei totali che non sono valori: l'avviso sui derivati ({@code Avviso}, {@link Derivati#TestoAvvisoArchivio}) ha cambiato
     * testo e regola il 18/11/2026, e le definitive archiviate prima risulterebbero diverse senza che i valori cambino. Un effetto
     * sui valori compare comunque fra le differenze dei totali e dei righi.
     */
    static final java.util.Set<String> TOTALI_NON_CONFRONTATI = java.util.Set.of(Principale_Dichiarazioni.TOT_AVVISO);

    /** Campi che identificano un rigo invece di essere suoi valori. */
    /** I campi che identificano un rigo nel confronto ({@code Rapporto} è quello dei prospetti DSU). */
    private static final List<String> CAMPI_CHIAVE = List.of("Rigo", "Natura", "Periodo", "Tipologia", "Rapporto");

    private static Map<String, Map<String, String>> RighiPerChiave(Dichiarazione D) {
        Map<String, Map<String, String>> m = new LinkedHashMap<>();
        for (Map<String, String> r : D.Righi) {
            StringBuilder k = new StringBuilder();
            for (String c : CAMPI_CHIAVE) {
                String v = r.getOrDefault(c, "");
                if (!v.isBlank() && !"CRYPTO".equals(v)) {
                    k.append(k.length() > 0 ? " - " : "").append(v);
                }
            }
            String chiave = k.toString();
            int n = 2;
            while (m.containsKey(chiave)) {
                chiave = k + " (" + n++ + ")";
            }
            Map<String, String> valori = new LinkedHashMap<>(r);
            CAMPI_CHIAVE.forEach(valori::remove);
            m.put(chiave, valori);
        }
        return m;
    }

    private static void ConfrontaMappe(String Prefisso, Map<String, String> A, Map<String, String> B, List<String[]> Diff) {
        java.util.Set<String> chiavi = new java.util.LinkedHashSet<>(A.keySet());
        chiavi.addAll(B.keySet());
        for (String k : chiavi) {
            String a = A.getOrDefault(k, "");
            String b = B.getOrDefault(k, "");
            if (!Uguali(a, b)) {
                Diff.add(new String[]{Prefisso + k, a, b});
            }
        }
    }

    private static boolean Uguali(String a, String b) {
        if (a.equals(b)) {
            return true;
        }
        try {
            return new java.math.BigDecimal(a.trim()).compareTo(new java.math.BigDecimal(b.trim())) == 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /**
     * Cancella la cartella della dichiarazione e tutto il suo contenuto, oppure niente. La cartella prima cambia nome: su Windows non si può
     * finché un suo file è aperto in un altro programma, e così la dichiarazione resta intera e visibile, invece di perdere il manifest e
     * lasciare una cartella che il programma non vede più.
     *
     * @return {@code false} se non si può cancellare: la dichiarazione è ancora tutta lì
     */
    public static boolean Elimina(Dichiarazione D) {
        if (D == null || D.Cartella == null || !D.Cartella.isDirectory()) {
            return false;
        }
        File via = new File(D.Cartella.getParentFile(), PREFISSO_TEMPORANEA + D.Cartella.getName());
        try {
            Sposta(D.Cartella, via);
        } catch (IOException e) {
            System.out.println("Dichiarazioni : impossibile cancellare " + D.Id() + " : " + e.getClass().getSimpleName());
            return false;
        }
        CancellaRicorsivo(via);
        return true;
    }

    /** Esito della verifica di un file della dichiarazione. */
    public enum StatoFile {
        INTEGRO("integro"),
        MANCANTE("mancante"),
        ALTERATO("modificato dopo la generazione");

        public final String Descrizione;

        StatoFile(String Descrizione) {
            this.Descrizione = Descrizione;
        }
    }

    /**
     * Confronta ogni file con lo SHA-256 scritto nel manifest.
     *
     * @return nome del file → esito, nell'ordine del manifest
     */
    public static Map<String, StatoFile> VerificaIntegrita(Dichiarazione D) {
        Map<String, StatoFile> esito = new LinkedHashMap<>();
        Map<String, String> tutti = new LinkedHashMap<>(D.File);
        tutti.putAll(D.Allegati);
        tutti.putAll(D.Documenti);
        for (Map.Entry<String, String> e : tutti.entrySet()) {
            File f = new File(D.Cartella, e.getKey());
            if (!f.isFile()) {
                esito.put(e.getKey(), StatoFile.MANCANTE);
                continue;
            }
            try {
                esito.put(e.getKey(), e.getValue().equalsIgnoreCase(Sha256Memo(f)) ? StatoFile.INTEGRO : StatoFile.ALTERATO);
            } catch (IOException ex) {
                esito.put(e.getKey(), StatoFile.MANCANTE);
            }
        }
        return esito;
    }

    // =================================================================================================
    // CONTINUITÀ FRA DUE ANNI (W/RW)
    // =================================================================================================
    /** Opzione del manifest W/RW con il metodo di calcolo dei giorni di detenzione. */
    public static final String OPZIONE_METODO_RW = "Metodo";
    /**
     * Il metodo W/RW in cui il valore iniziale di un anno è il valore finale dell'anno prima: l'unico con
     * cui il confronto fra due anni ha senso. Con gli altri i lotti si valorizzano al carico, e valore
     * finale e iniziale differiscono per costruzione.
     */
    public static final String METODO_RW_SOLO_VALORI_INIZIO_FINE = "Solo valori di inizio e fine anno";

    /** Esito di {@link #ConfrontaContinuita}. */
    public static final class Continuita {

        /** Perché il confronto non si fa; vuoto se è stato fatto. */
        public String NonVerificabile = "";
        /** Righi confrontati. */
        public int Confrontati;
        /** Righi il cui valore finale dell'anno prima non coincide col valore iniziale dell'anno dopo. */
        public final List<String> Differenze = new ArrayList<>();
        /** Righi presenti in uno solo dei due anni, o divisi per periodo (quindi non confrontabili). */
        public final List<String> NonConfrontati = new ArrayList<>();
        /** Opzioni scritte in una sola delle due dichiarazioni: non fermano il confronto, ma possono spiegare una differenza. */
        public final List<String> OpzioniInUnaSola = new ArrayList<>();
        /** I righi confrontati con i due valori interi, nell'ordine dell'anno prima: gli stessi contati in {@link #Confrontati}. */
        public final List<RigoContinuo> Righi = new ArrayList<>();
    }

    /**
     * Un rigo di {@link Continuita}: il valore finale di un anno e quello iniziale dell'anno dopo.
     *
     * @param coincide lo dice il confronto all'euro, come nel quadro: due valori diversi di qualche centesimo coincidono
     */
    public record RigoContinuo(String rigo, String finale, String iniziale, boolean coincide) {
    }

    /**
     * Confronta, rigo per rigo, il valore finale della dichiarazione W/RW di un anno con il valore iniziale
     * di quella dell'anno dopo.
     *
     * <p>Il confronto si fa solo se le due dichiarazioni hanno <b>le stesse opzioni</b> e il metodo
     * {@link #METODO_RW_SOLO_VALORI_INIZIO_FINE}: con gli altri metodi, o con opzioni diverse, i due valori
     * differiscono per costruzione e il confronto darebbe solo falsi allarmi. Un'opzione scritta in una sola delle due non è
     * un'opzione diversa: molte voci (conto derivati, crediti da fallimento, pool DEX) stanno nel manifest solo negli anni in cui
     * contano, e il primo anno che ne ha una non si potrebbe mai confrontare con quello prima. Si confrontano i righi crypto
     * interi del gruppo (non la liquidità FIAT, il cui valore finale può essere una giacenza media, né i
     * righi divisi per periodo), arrotondati all'euro come nel quadro.
     *
     * @param Prec la dichiarazione dell'anno prima
     * @param Succ quella dell'anno dopo
     */
    public static Continuita ConfrontaContinuita(Dichiarazione Prec, Dichiarazione Succ) {
        Continuita c = new Continuita();
        if (Prec == null || Succ == null || Prec.Fam != Famiglia.RW || Succ.Fam != Famiglia.RW) {
            c.NonVerificabile = "Il confronto vale solo fra due dichiarazioni W/RW.";
            return c;
        }
        if (!METODO_RW_SOLO_VALORI_INIZIO_FINE.equals(Prec.Opzioni.get(OPZIONE_METODO_RW))
                || !METODO_RW_SOLO_VALORI_INIZIO_FINE.equals(Succ.Opzioni.get(OPZIONE_METODO_RW))) {
            c.NonVerificabile = "Il confronto ha senso solo se entrambe le dichiarazioni sono calcolate con il metodo \""
                    + METODO_RW_SOLO_VALORI_INIZIO_FINE + "\": con gli altri metodi valore finale e valore iniziale differiscono per costruzione.";
            return c;
        }
        List<String> diverse = new ArrayList<>();
        java.util.Set<String> chiavi = new java.util.TreeSet<>(Prec.Opzioni.keySet());
        chiavi.addAll(Succ.Opzioni.keySet());
        for (String k : chiavi) {
            String a = Prec.Opzioni.getOrDefault(k, ""), b = Succ.Opzioni.getOrDefault(k, "");
            if (a.equals(b) || OpzioneDubbia(Prec, k) || OpzioneDubbia(Succ, k)) {
                continue;
            }
            if (a.isBlank() || b.isBlank()) {
                c.OpzioniInUnaSola.add(k + " (solo nel " + (a.isBlank() ? Succ.Anno : Prec.Anno) + ")");
            } else {
                diverse.add(k);
            }
        }
        if (!diverse.isEmpty()) {
            c.NonVerificabile = "Le due dichiarazioni sono calcolate con opzioni diverse (" + String.join(", ", diverse) + ").";
            return c;
        }
        Map<String, String> finali = RighiCryptoInteri(Prec, "Valore finale", c.NonConfrontati);
        Map<String, String> iniziali = RighiCryptoInteri(Succ, "Valore iniziale", c.NonConfrontati);
        for (Map.Entry<String, String> e : finali.entrySet()) {
            String iniziale = iniziali.remove(e.getKey());
            if (iniziale == null) {
                c.NonConfrontati.add(e.getKey() + ": solo nel " + Prec.Anno);
                continue;
            }
            c.Confrontati++;
            java.math.BigDecimal f = Euro(e.getValue());
            java.math.BigDecimal i = Euro(iniziale);
            c.Righi.add(new RigoContinuo(e.getKey(), e.getValue(), iniziale, f.compareTo(i) == 0));
            if (f.compareTo(i) != 0) {
                c.Differenze.add(e.getKey() + ": valore finale " + Prec.Anno + " " + f.toPlainString()
                        + ", valore iniziale " + Succ.Anno + " " + i.toPlainString());
            }
        }
        for (String k : iniziali.keySet()) {
            c.NonConfrontati.add(k + ": solo nel " + Succ.Anno);
        }
        return c;
    }

    /** Rigo → valore della colonna indicata, per i soli righi crypto non divisi per periodo. */
    private static Map<String, String> RighiCryptoInteri(Dichiarazione D, String Colonna, List<String> Esclusi) {
        Map<String, String> m = new LinkedHashMap<>();
        for (Map<String, String> r : D.Righi) {
            if ("FIAT".equalsIgnoreCase(r.getOrDefault("Natura", ""))) {
                continue;
            }
            String nome = r.getOrDefault("Rigo", "");
            if (!r.getOrDefault("Periodo", "").isBlank()) {
                String voce = nome + ": diviso per periodi nel " + D.Anno;
                if (!Esclusi.contains(voce)) {
                    Esclusi.add(voce);
                }
                continue;
            }
            m.put(nome, r.getOrDefault(Colonna, "0"));
        }
        return m;
    }

    private static java.math.BigDecimal Euro(String v) {
        try {
            return new java.math.BigDecimal(v.trim()).setScale(0, java.math.RoundingMode.HALF_UP);
        } catch (NumberFormatException | NullPointerException e) {
            return java.math.BigDecimal.ZERO;
        }
    }

    // =================================================================================================
    // DOCUMENTI DI ORIGINE
    // =================================================================================================
    /** Sottocartella della dichiarazione con le copie dei documenti di origine dei movimenti. */
    public static final String CARTELLA_DOCUMENTI = "Documenti di origine";
    /** Dentro {@link #CARTELLA_DOCUMENTI}: i documenti che hanno movimenti solo negli anni prima. */
    public static final String CARTELLA_PRECEDENTI = "Anni precedenti";
    /** Dentro {@link #CARTELLA_DOCUMENTI}: l'elenco dei documenti, apribile con un foglio di calcolo. */
    public static final String NOME_INDICE = "Indice documenti.csv";
    /** Valori di {@link Dichiarazione#DocumentiInclusi}. */
    public static final String INCLUSI_ANNO = "anno";
    public static final String INCLUSI_TUTTI = "tutti";
    public static final String INCLUSI_NESSUNO = "nessuno";
    /** Lunghezza massima del nome di un documento copiato: il percorso intero deve restare sotto i 260 caratteri di Windows. */
    static final int LUNGHEZZA_MAX_NOME = 120;

    /** @return la sottocartella dei documenti con movimenti nell'anno d'imposta */
    public static String CartellaAnno(String Anno) {
        return "Anno " + Anno;
    }

    /** @return la sottocartella dei giustificativi di spesa (estratti conto, ricevute) dei movimenti dell'anno */
    public static String CartellaGiustificativi(String Anno) {
        return "Giustificativi " + Anno;
    }

    /** Un documento di origine e quello che dicono di lui i movimenti che vi puntano. */
    public static final class DocumentoDiOrigine {

        public int Id;
        /** {@code null} se il registro non ha più quell'id. */
        public DocumentiFonte.Documento Registro;
        public final java.util.TreeSet<String> Gruppi = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        public final java.util.TreeSet<String> Wallet = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        /** Giorno del primo e dell'ultimo movimento ({@code yyyyMMdd}), su tutti i suoi movimenti. */
        public String PrimaData = "";
        public String UltimaData = "";
        public int MovimentiAnno;
        public int MovimentiTotali;

        /** @return il nome originale del file, o un nome di ripiego se il registro non lo conosce più */
        public String NomeOriginale() {
            return Registro != null && !Registro.NomeOriginale.isBlank() ? Registro.NomeOriginale : "documento " + Id;
        }
    }

    /** Esito di {@link #RaccogliDocumenti}. */
    public static final class DocumentiDiOrigine {

        /** Documenti con almeno un movimento nell'anno d'imposta. */
        public final List<DocumentoDiOrigine> Anno = new ArrayList<>();
        /** Documenti con movimenti solo negli anni prima. */
        public final List<DocumentoDiOrigine> Precedenti = new ArrayList<>();
        /**
         * Giustificativi di spesa e note con almeno un movimento nell'anno (documenti di {@code Tipo} GIUSTIFICATIVO o NOTA,
         * 16/12/2026). Non sono documenti di origine: stanno fuori da {@link #Anno} e {@link #Precedenti}, e si includono solo
         * a richiesta, perché un estratto conto contiene anche tutto il resto del conto.
         */
        public final List<DocumentoDiOrigine> Giustificativi = new ArrayList<>();
        /** Movimenti dell'anno senza documento di origine (importati prima di {@code [41]}, inseriti a mano...). */
        public int MovimentiAnnoSenzaDocumento;
    }

    /**
     * Sceglie i documenti di origine che riguardano una dichiarazione, da tutti i movimenti (non da quelli
     * filtrati): quelli con movimenti nell'anno, e a parte quelli con movimenti solo negli anni prima, da cui
     * vengono costo di carico e giacenze iniziali. I documenti con movimenti solo negli anni dopo restano fuori.
     *
     * @param Movimenti le righe dei movimenti ({@code [0]} ID che comincia con {@code yyyyMMdd}, {@code [3]}
     *        wallet, {@code [41]} documento)
     * @param Anno l'anno d'imposta
     * @param GruppoDiWallet wallet ({@code [3]}) → gruppo wallet
     * @param Registro id → riga del registro dei documenti, {@code null} se non c'è più
     */
    public static DocumentiDiOrigine RaccogliDocumenti(java.util.Collection<String[]> Movimenti, String Anno,
            java.util.function.Function<String, String> GruppoDiWallet,
            java.util.function.IntFunction<DocumentiFonte.Documento> Registro) {
        DocumentiDiOrigine esito = new DocumentiDiOrigine();
        Map<Integer, DocumentoDiOrigine> perId = new java.util.TreeMap<>();
        for (String[] v : Movimenti) {
            if (v == null || v.length == 0 || v[0] == null || v[0].length() < 8) {
                continue;
            }
            String giorno = v[0].substring(0, 8);
            String anno = giorno.substring(0, 4);
            int origine = v.length > 41 ? DocumentiFonte.IdDaCampo41(v[41]) : 0;
            if (origine <= 0 && anno.equals(Anno)) {
                esito.MovimentiAnnoSenzaDocumento++;
            }
            //Anche i documenti collegati (Dual Investment, Subscription...) spiegano i movimenti dell'anno
            List<Integer> ids = v.length > 41 ? DocumentiFonte.Supporti(v[41]) : new ArrayList<>();
            if (origine > 0) ids.add(0, origine);
            for (int id : ids) {
                DocumentoDiOrigine d = perId.computeIfAbsent(id, k -> {
                    DocumentoDiOrigine n = new DocumentoDiOrigine();
                    n.Id = k;
                    return n;
                });
                d.MovimentiTotali++;
                if (anno.equals(Anno)) {
                    d.MovimentiAnno++;
                }
                if (d.PrimaData.isEmpty() || giorno.compareTo(d.PrimaData) < 0) {
                    d.PrimaData = giorno;
                }
                if (d.UltimaData.isEmpty() || giorno.compareTo(d.UltimaData) > 0) {
                    d.UltimaData = giorno;
                }
                String wallet = v.length > 3 && v[3] != null ? v[3].trim() : "";
                if (!wallet.isEmpty()) {
                    d.Wallet.add(wallet);
                    String g = GruppoDiWallet.apply(wallet);
                    if (g != null && !g.isBlank()) {
                        d.Gruppi.add(g.trim());
                    }
                }
            }
        }
        for (DocumentoDiOrigine d : perId.values()) {
            d.Registro = Registro.apply(d.Id);
            if (d.Registro != null && (d.Registro.EGiustificativo() || d.Registro.ENota())) {
                //Solo quelli dell'anno: un giustificativo di un anno prima è della dichiarazione di quell'anno
                if (d.MovimentiAnno > 0) esito.Giustificativi.add(d);
                continue;
            }
            if (d.MovimentiAnno > 0) {
                esito.Anno.add(d);
            } else if (d.PrimaData.substring(0, 4).compareTo(Anno) < 0) {
                esito.Precedenti.add(d);
            }
        }
        return esito;
    }

    /**
     * Il nome della copia di un documento nella dichiarazione, che dice da solo a cosa appartiene:
     * {@code Wallet 04 (Binance) - Binance - 2025-01-03_2025-12-28 - doc 12 - export.csv}. Un documento
     * con più gruppi o più wallet lo dice ({@code Più gruppi}, {@code Più wallet}), gli indirizzi si accorciano,
     * e il nome originale si tronca (estensione esclusa) oltre {@link #LUNGHEZZA_MAX_NOME}: l'id lo tiene univoco.
     *
     * @param AliasGruppo gruppo → alias, vuoto se non ne ha
     */
    static String NomeDocumento(DocumentoDiOrigine d, java.util.function.Function<String, String> AliasGruppo) {
        String gruppo;
        if (d.Gruppi.size() == 1) {
            gruppo = d.Gruppi.first();
            String alias = AliasGruppo.apply(gruppo);
            if (alias != null && !alias.isBlank()) {
                gruppo = gruppo + " (" + alias.trim() + ")";
            }
        } else {
            gruppo = d.Gruppi.isEmpty() ? "Senza gruppo" : "Più gruppi";
        }
        String wallet = d.Wallet.size() == 1 ? AccorciaIndirizzi(d.Wallet.first())
                : d.Wallet.isEmpty() ? "Senza wallet" : "Più wallet";
        String prefisso = PulisciNome(gruppo) + " - " + PulisciNome(wallet) + " - "
                + GiornoIso(d.PrimaData) + "_" + GiornoIso(d.UltimaData) + " - doc " + d.Id + " - ";
        String originale = PulisciNome(d.NomeOriginale());
        int spazio = LUNGHEZZA_MAX_NOME - prefisso.length();
        if (originale.length() > spazio) {
            int punto = originale.lastIndexOf('.');
            String est = punto > 0 && originale.length() - punto <= 10 ? originale.substring(punto) : "";
            String base = originale.substring(0, originale.length() - est.length());
            base = base.substring(0, Math.max(1, Math.min(base.length(), spazio - est.length()))).strip();
            originale = base + est;
        }
        return prefisso + originale;
    }

    /** Toglie i caratteri che un nome di file non ammette (Windows compreso) e i punti/spazi finali. */
    static String PulisciNome(String s) {
        String r = s == null ? "" : s.replaceAll("[<>:\"/\\\\|?*\\p{Cntrl}]", "_").strip();
        while (r.endsWith(".")) {
            r = r.substring(0, r.length() - 1).strip();
        }
        return r.isEmpty() ? "_" : r;
    }

    /** Ogni parola più lunga di 24 caratteri (un indirizzo) diventa {@code primi6..ultimi4}. */
    static String AccorciaIndirizzi(String s) {
        StringBuilder sb = new StringBuilder();
        for (String p : s.split(" ", -1)) {
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append(p.length() > 24 ? p.substring(0, 6) + ".." + p.substring(p.length() - 4) : p);
        }
        return sb.toString();
    }

    private static String GiornoIso(String yyyyMMdd) {
        return yyyyMMdd.length() >= 8
                ? yyyyMMdd.substring(0, 4) + "-" + yyyyMMdd.substring(4, 6) + "-" + yyyyMMdd.substring(6, 8)
                : yyyyMMdd;
    }

    /**
     * Copia i documenti di origine scelti nella cartella (temporanea) della dichiarazione, scompattati e con
     * il nome di {@link #NomeDocumento}, in {@code Documenti di origine/Anno <anno>/} e, se richiesto,
     * {@code Documenti di origine/Anni precedenti/}, più l'indice {@link #NOME_INDICE}.
     *
     * <p>Un documento il cui file conservato manca o non si legge non ferma la generazione: resta nell'indice
     * con il suo stato. Un errore nello <b>scrivere</b> la copia invece sì (eccezione): la dichiarazione
     * nasce intera oppure non nasce.
     *
     * @param Conservato id → il {@code .gz} in {@code DocumentiFonte/}, {@code null} se non c'è più
     * @return percorso relativo ({@code /}) → SHA-256 di ogni file scritto, indice compreso; vuoto se non
     *         c'era niente da copiare
     * @throws IOException se una copia o l'indice non si scrivono
     */
    public static Map<String, String> CopiaDocumenti(File Cartella, DocumentiDiOrigine D, String Anno,
            boolean AncheAnniPrecedenti, java.util.function.Function<String, String> AliasGruppo,
            java.util.function.IntFunction<File> Conservato) throws IOException {
        return CopiaDocumenti(Cartella, D, Anno, true, AncheAnniPrecedenti, false, AliasGruppo, Conservato);
    }

    /**
     * Come sopra, ma con la scelta separata dei tre gruppi: i documenti di origine dell'anno, quelli degli anni prima e i
     * giustificativi di spesa dell'anno ({@link #CartellaGiustificativi}). Ogni gruppo ha la sua sottocartella e tutti stanno
     * nello stesso indice.
     */
    public static Map<String, String> CopiaDocumenti(File Cartella, DocumentiDiOrigine D, String Anno,
            boolean ConDocumentiAnno, boolean AncheAnniPrecedenti, boolean ConGiustificativi,
            java.util.function.Function<String, String> AliasGruppo,
            java.util.function.IntFunction<File> Conservato) throws IOException {
        Map<String, String> scritti = new LinkedHashMap<>();
        List<String[]> indice = new ArrayList<>();
        List<Object[]> lavori = new ArrayList<>();
        if (ConDocumentiAnno) {
            for (DocumentoDiOrigine d : D.Anno) {
                lavori.add(new Object[]{CartellaAnno(Anno), d});
            }
        }
        if (ConGiustificativi) {
            for (DocumentoDiOrigine d : D.Giustificativi) {
                lavori.add(new Object[]{CartellaGiustificativi(Anno), d});
            }
        }
        if (AncheAnniPrecedenti) {
            for (DocumentoDiOrigine d : D.Precedenti) {
                lavori.add(new Object[]{CARTELLA_PRECEDENTI, d});
            }
        }
        if (lavori.isEmpty()) {
            return scritti;
        }
        for (Object[] l : lavori) {
            String sotto = (String) l[0];
            DocumentoDiOrigine d = (DocumentoDiOrigine) l[1];
            String nome = NomeDocumento(d, AliasGruppo);
            String rel = CARTELLA_DOCUMENTI + "/" + sotto + "/" + nome;
            String stato;
            String sha = "";
            byte[] contenuto = null;
            File gz = d.Registro == null ? null : Conservato.apply(d.Id);
            if (gz == null) {
                stato = d.Registro == null ? "non più nel registro dei documenti" : "file non più presente";
            } else {
                try (InputStream in = new java.util.zip.GZIPInputStream(Files.newInputStream(gz.toPath()))) {
                    contenuto = in.readAllBytes();
                    stato = "copiato";
                } catch (IOException e) {
                    stato = "file non leggibile (" + e.getMessage() + ")";
                }
            }
            if (contenuto != null) {
                File dest = new File(Cartella, rel);
                Files.createDirectories(dest.getParentFile().toPath());
                Files.write(dest.toPath(), contenuto);
                sha = Sha256(contenuto);
                scritti.put(rel, sha);
            } else {
                nome = "";
            }
            DocumentiFonte.Documento r = d.Registro;
            indice.add(new String[]{sotto, nome, String.valueOf(d.Id), d.NomeOriginale(),
                r == null ? "" : r.Tipo, r == null ? "" : r.Origine,
                r == null || r.DataImport <= 0 ? "" : LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(r.DataImport),
                        java.time.ZoneId.systemDefault()).format(FMT_LEGGIBILE),
                String.join(", ", d.Gruppi), String.join(", ", d.Wallet), GiornoIso(d.PrimaData), GiornoIso(d.UltimaData),
                String.valueOf(d.MovimentiAnno), String.valueOf(d.MovimentiTotali), stato, sha});
        }
        StringBuilder csv = new StringBuilder().append((char) 0xFEFF);
        RigaCsv(csv, new String[]{"Cartella", "File nella dichiarazione", "Id documento", "Nome originale", "Tipo",
            "Origine", "Importato il", "Gruppi wallet", "Wallet", "Primo movimento", "Ultimo movimento",
            "Movimenti nell'anno " + Anno, "Movimenti totali", "Stato", "SHA-256"});
        for (String[] r : indice) {
            RigaCsv(csv, r);
        }
        csv.append("\r\n");
        RigaCsv(csv, new String[]{"Movimenti dell'anno " + Anno + " senza documento di origine",
            String.valueOf(D.MovimentiAnnoSenzaDocumento)});
        byte[] b = csv.toString().getBytes(StandardCharsets.UTF_8);
        String relIndice = CARTELLA_DOCUMENTI + "/" + NOME_INDICE;
        File fIndice = new File(Cartella, relIndice);
        Files.createDirectories(fIndice.getParentFile().toPath());
        Files.write(fIndice.toPath(), b);
        scritti.put(relIndice, Sha256(b));
        return scritti;
    }

    /** Una riga CSV col separatore {@code ;} (quello che un foglio di calcolo italiano apre da sé). */
    private static void RigaCsv(StringBuilder sb, String[] valori) {
        for (int i = 0; i < valori.length; i++) {
            String v = valori[i] == null ? "" : valori[i];
            if (i > 0) {
                sb.append(';');
            }
            if (v.contains(";") || v.contains("\"") || v.contains("\n") || v.contains("\r")) {
                sb.append('"').append(v.replace("\"", "\"\"")).append('"');
            } else {
                sb.append(v);
            }
        }
        sb.append("\r\n");
    }

    // =================================================================================================
    // INTERNI
    // =================================================================================================
    /** Lascia definitiva una sola dichiarazione per anno e famiglia: quella segnata per ultima. */
    private static void RisolviDefinitiveDoppie(List<Dichiarazione> Elenco) {
        Map<String, Dichiarazione> vincente = new LinkedHashMap<>();
        for (Dichiarazione d : Elenco) {
            if (!d.Definitiva) {
                continue;
            }
            String chiave = d.Fam.Sigla + "|" + d.Anno;
            Dichiarazione v = vincente.get(chiave);
            if (v == null || PiuRecente(d, v)) {
                vincente.put(chiave, d);
            }
        }
        for (Dichiarazione d : Elenco) {
            if (d.Definitiva && vincente.get(d.Fam.Sigla + "|" + d.Anno) != d) {
                d.Definitiva = false;
                d.DefinitivaDal = "";
                d.Fotografia = "";
                try {
                    Riscrivi(d);
                } catch (IOException e) {
                    System.out.println("Dichiarazioni : manifest non corretto in " + d.Cartella + " : " + e.getMessage());
                }
            }
        }
    }

    /** {@code true} se {@code a} è stata segnata dopo {@code b}; a parità, la più recente di creazione. */
    private static boolean PiuRecente(Dichiarazione a, Dichiarazione b) {
        int c = a.DefinitivaDal.compareTo(b.DefinitivaDal);
        if (c != 0) {
            return c > 0;
        }
        c = a.Creata.compareTo(b.Creata);
        return c != 0 ? c > 0 : a.Id().compareTo(b.Id()) > 0;
    }

    /** Riscrive il manifest passando da un file temporaneo, così un errore a metà non lo tronca. */
    private static void Riscrivi(Dichiarazione D) throws IOException {
        File m = new File(D.Cartella, NOME_MANIFEST);
        File tmp = new File(D.Cartella, NOME_MANIFEST + ".tmp");
        Files.write(tmp.toPath(), ManifestAJson(D).toString(2).getBytes(StandardCharsets.UTF_8));
        try {
            Files.move(tmp.toPath(), m.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(tmp.toPath(), m.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void Sposta(File Da, File A) throws IOException {
        try {
            Files.move(Da.toPath(), A.toPath(), StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(Da.toPath(), A.toPath());
        }
    }

    /**
     * @return {@code true} se la dichiarazione è stata generata in un profilo diverso da quello aperto ({@link ProfiliUtente}):
     *         per esempio arrivata col ripristino del backup di un altro contribuente. Un manifest senza profilo è di prima
     *         dei profili, quindi del profilo principale.
     */
    static boolean DaAltroProfilo(Dichiarazione D) {
        String profilo = D.Profilo == null || D.Profilo.isBlank() ? ProfiliUtente.ID_PREDEFINITO : D.Profilo;
        return !profilo.equals(ProfiliUtente.Aperto().id());
    }

    static JSONObject ManifestAJson(Dichiarazione D) {
        JSONObject o = new JSONObject();
        o.put("formato", FORMATO);
        o.put("famiglia", D.Fam.Sigla);
        o.put("anno", D.Anno);
        o.put("creata", D.Creata);
        o.put("versione", D.Versione);
        o.put("profilo", D.Profilo);
        o.put("profiloNome", D.ProfiloNome);
        //Le chiavi ci sono solo se compilate: il manifest di chi non usa l'anagrafica resta quello di prima
        if (!D.Contribuente.isBlank()) {
            o.put("contribuente", D.Contribuente);
        }
        if (!D.CodiceFiscale.isBlank()) {
            o.put("codiceFiscale", D.CodiceFiscale);
        }
        o.put("errori", D.Errori);
        o.put("definitiva", D.Definitiva);
        o.put("definitivaDal", D.DefinitivaDal);
        o.put("nota", D.Nota);
        o.put("backup", D.Backup);
        o.put("totali", Coppie(D.Totali));
        JSONArray r = new JSONArray();
        for (Map<String, String> rigo : D.Righi) {
            r.put(Coppie(rigo));
        }
        o.put("righi", r);
        o.put("opzioni", Coppie(D.Opzioni));
        o.put("file", Coppie(D.File));
        o.put("allegati", Coppie(D.Allegati));
        o.put("documenti", Coppie(D.Documenti));
        o.put("documentiInclusi", D.DocumentiInclusi);
        //Solo se presente: un manifest senza la chiave resta quello di sempre
        if (D.GiustificativiInclusi) o.put("giustificativiInclusi", true);
        if (!D.ImprontaRighi.isEmpty()) o.put("improntaRighi", D.ImprontaRighi);
        if (!D.ImprontaDati.isEmpty()) o.put("improntaDati", D.ImprontaDati);
        if (!D.Aggiornata.isEmpty()) o.put("aggiornata", D.Aggiornata);
        if (!D.Fotografia.isEmpty()) o.put("fotografia", new JSONObject(D.Fotografia));
        o.put("movimentiSenzaDocumento", D.MovimentiSenzaDocumento);
        return o;
    }

    static Dichiarazione JsonAManifest(JSONObject o) {
        Dichiarazione d = new Dichiarazione();
        d.Fam = Famiglia.DaSigla(o.optString("famiglia"));
        d.Anno = o.optString("anno");
        d.Creata = o.optString("creata");
        d.Versione = o.optString("versione");
        d.Profilo = o.optString("profilo");
        d.ProfiloNome = o.optString("profiloNome");
        d.Contribuente = o.optString("contribuente");
        d.CodiceFiscale = o.optString("codiceFiscale");
        d.Errori = o.optString("errori");
        d.Definitiva = o.optBoolean("definitiva");
        d.DefinitivaDal = o.optString("definitivaDal");
        d.Nota = o.optString("nota");
        d.Backup = o.optString("backup");
        LeggiCoppie(o.optJSONArray("totali"), d.Totali);
        JSONArray r = o.optJSONArray("righi");
        if (r != null) {
            for (int i = 0; i < r.length(); i++) {
                Map<String, String> rigo = new LinkedHashMap<>();
                LeggiCoppie(r.optJSONArray(i), rigo);
                d.Righi.add(rigo);
            }
        }
        LeggiCoppie(o.optJSONArray("opzioni"), d.Opzioni);
        LeggiCoppie(o.optJSONArray("file"), d.File);
        LeggiCoppie(o.optJSONArray("allegati"), d.Allegati);
        LeggiCoppie(o.optJSONArray("documenti"), d.Documenti);
        d.DocumentiInclusi = o.optString("documentiInclusi");
        d.GiustificativiInclusi = o.optBoolean("giustificativiInclusi", false);
        d.ImprontaRighi = o.optString("improntaRighi");
        d.ImprontaDati = o.optString("improntaDati");
        d.Aggiornata = o.optString("aggiornata");
        JSONObject foto = o.optJSONObject("fotografia");
        d.Fotografia = foto == null ? "" : foto.toString();
        d.MovimentiSenzaDocumento = o.optInt("movimentiSenzaDocumento", -1);
        return d;
    }

    /**
     * Una mappa come array di coppie {@code [chiave, valore]}: un {@code JSONObject} non conserva
     * l'ordine, e l'ordine delle voci è quello in cui il pannello le mostra.
     */
    private static JSONArray Coppie(Map<String, String> m) {
        JSONArray a = new JSONArray();
        for (Map.Entry<String, String> e : m.entrySet()) {
            a.put(new JSONArray().put(e.getKey()).put(e.getValue() == null ? "" : e.getValue()));
        }
        return a;
    }

    private static void LeggiCoppie(JSONArray a, Map<String, String> m) {
        if (a == null) {
            return;
        }
        for (int i = 0; i < a.length(); i++) {
            JSONArray c = a.optJSONArray(i);
            if (c != null && c.length() >= 2) {
                m.put(c.optString(0), c.optString(1));
            }
        }
    }

    /** Per l'impronta: chiavi ordinate, così conta il contenuto e non l'ordine di inserimento. */
    private static JSONObject OggettoOrdinato(Map<String, String> m) {
        return new JSONObject(new java.util.TreeMap<>(m));
    }

    static String Sha256(File f) throws IOException {
        try (InputStream in = Files.newInputStream(f.toPath())) {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) {
                md.update(buf, 0, n);
            }
            return HexFormat.of().formatHex(md.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Impronte già calcolate, per percorso: valida finché il file ha la stessa lunghezza e la stessa data di
     * modifica. Il pannello verifica tutti i file di tutte le dichiarazioni a ogni ricarica, e con i documenti
     * di origine sarebbero megabyte da rileggere ogni volta.
     */
    private static final Map<String, String[]> CACHE_SHA = new java.util.concurrent.ConcurrentHashMap<>();

    static String Sha256Memo(File f) throws IOException {
        String chiave = f.getAbsolutePath();
        String firma = f.length() + "|" + f.lastModified();
        String[] c = CACHE_SHA.get(chiave);
        if (c != null && c[0].equals(firma)) {
            return c[1];
        }
        String h = Sha256(f);
        CACHE_SHA.put(chiave, new String[]{firma, h});
        return h;
    }

    static String Sha256(byte[] dati) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(dati));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * @return {@code true} per i file di blocco che i programmi d'ufficio lasciano accanto a un file
     *         aperto ({@code .~lock.*#} di LibreOffice, {@code ~$*} di Office): non fanno parte della
     *         dichiarazione e restano fuori da backup ed esportazioni
     */
    public static boolean FileDiBlocco(String Nome) {
        return Nome.startsWith(".~lock.") || Nome.startsWith("~$");
    }

    private static void CancellaRicorsivo(File f) {
        //Su Windows un file di sola lettura non si cancella
        f.setWritable(true);
        File[] figli = f.listFiles();
        if (figli != null) {
            for (File c : figli) {
                CancellaRicorsivo(c);
            }
        }
        if (!f.delete() && f.exists()) {
            System.out.println("Dichiarazioni : impossibile cancellare " + f);
        }
    }
}
