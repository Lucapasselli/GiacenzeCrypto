package com.giacenzecrypto.giacenze_crypto;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Conserva una copia dei file da cui sono stati importati i movimenti e li lega ai movimenti stessi
 * attraverso il campo {@code [41]}, che contiene l'identificativo numerico del documento di origine.
 *
 * <p>Le copie stanno in {@link VarStatiche#getCartella_DocumentiFonte()}, <b>sempre compresse in gzip</b>
 * (scelta dell'utente: i CSV degli exchange e soprattutto l'NDJSON degli scarichi API si comprimono molto,
 * e i documenti non vengono mai cancellati). Il registro è la tabella {@code DOCUMENTIFONTE} di
 * {@code personale.mv.db}: è dato dell'utente, non registro né cache.
 *
 * <p>Tre cose non ovvie, tutte e tre già costate un ragionamento:
 * <ul>
 *   <li><b>L'impronta si calcola sul contenuto originale, non sul file compresso.</b> Il formato gzip include
 *       il timestamp di modifica e un byte di sistema operativo, quindi comprimere due volte lo stesso CSV
 *       produce due file diversi: usare l'impronta del {@code .gz} distruggerebbe il riconoscimento dei
 *       reimport, su cui si basano sia il riuso dell'id sia la regola di annullamento.</li>
 *   <li><b>{@link #Apri(int)} non può aprire il file conservato.</b> Nessun programma esterno apre un
 *       {@code .csv.gz} con un doppio clic, quindi il documento viene prima scompattato in
 *       {@code Temporanei/} con il suo nome originale. Che quella cartella venga svuotata dopo 24 h è
 *       corretto: la copia estratta è di comodo, l'archivio resta il {@code .gz}.</li>
 *   <li><b>{@link #Annulla(int)} va invocato solo su una registrazione con {@code Nuovo == true}.</b>
 *       Reimportare un file già importato è precisamente il caso che aggiunge zero movimenti <i>e</i> riusa
 *       l'id esistente per via del riconoscimento per impronta: cancellarlo lascerebbe orfani i movimenti
 *       della <i>prima</i> importazione.</li>
 *   <li><b>Cancellare un documento insieme ai suoi movimenti è provvisorio quanto la cancellazione dei
 *       movimenti stessi.</b> {@link #AccodaCancellazione(int)} lo fa sparire subito da {@link #Elenco()}
 *       ma non tocca copia né riga di registro: lo fa {@link #SalvaBuffer(java.util.Map)}, chiamata da
 *       {@code Importazioni.Scrivi_Movimenti_Crypto} esattamente come {@code MovimentiStorico.SalvaBuffer},
 *       cioè nello stesso istante in cui la cancellazione dei movimenti smette di essere annullabile.
 *       {@link #Leggi(int)} deliberatamente <b>non</b> nasconde questi documenti — {@code Annulla} lo
 *       chiama per risalire al file da cancellare, e filtrarlo lì lascerebbe il {@code .gz} orfano per
 *       sempre.</li>
 * </ul>
 *
 * <p>Nello stile delle estrazioni recenti: tutti i metodi sono {@code static}, la classe non ha campi Swing
 * e non conosce {@link Principale}.
 */
public class DocumentiFonte {

    /** Tipi logici, scritti nella colonna {@code Tipo} del registro. Restano logici anche se il file è {@code .gz}. */
    public static final String TIPO_CSV = "CSV";
    public static final String TIPO_JSON = "JSON";
    public static final String TIPO_NDJSON = "NDJSON";
    /** Documento di supporto in PDF letto dal programma (estratto conto della carta OKX). */
    public static final String TIPO_PDF = "PDF";
    /** Giustificativo di spesa scelto dall'utente (estratto conto, ricevuta): un file, di solito PDF o immagine. */
    public static final String TIPO_GIUSTIFICATIVO = "GIUSTIFICATIVO";
    /** Nota dell'utente al posto di un giustificativo («non richiede giustificativo»): un breve testo. */
    public static final String TIPO_NOTA = "NOTA";

    /** Sessioni di scarico API aperte, id documento -> flusso su cui appendere le risposte. Vedi {@link #ApriSessione}. */
    private static final Map<Integer, Writer> SessioniAperte = new HashMap<>();

    /**
     * Descrizione leggibile dell'ultima importazione avviata ({@code "Crypto.com App CSV"},
     * {@code "OKX CSV (formato storico)"}, il nome del file di configurazione per i CSV generici,
     * …) e nome del file da cui proveniva. Serve a {@link GUI_ResocontoImport} per il pulsante
     * "Invia segnalazione": dai soli righi d'errore non si capirebbe a quale import si riferiscono.
     * Volutamente <b>non</b> riazzerati in un {@code finally} (a differenza di
     * {@link Importazioni#DocumentoFonteCorrente}): il resoconto viene aperto subito dopo
     * l'import e ne legge il valore alla costruzione, non all'invio.
     */
    public static volatile String UltimaDescrizioneImport = "";
    public static volatile String UltimoFileImport = "";
    /** {@code true} se l'ultimo {@link #EseguiImportDaFile} e' stato interrotto dall'utente: il resoconto
     *  lo legge come le due qui sopra, e cosi' lo sanno tutti i punti di ingresso senza toccarli uno a uno. */
    public static volatile boolean UltimoImportInterrotto = false;

    /**
     * Esito di una registrazione.
     *
     * <p>Il flag {@link #Nuovo} non è decorativo: distingue il documento appena creato da uno riconosciuto per
     * impronta e riusato, e solo il primo può essere annullato.
     */
    public static final class Registrazione {

        /** Identificativo del documento, {@code 0} se la registrazione non è riuscita (l'import prosegue senza timbrare). */
        public int Id = 0;
        /** {@code true} se il documento è stato creato ora, {@code false} se è stato riconosciuto e riusato. */
        public boolean Nuovo = false;

        public Registrazione() {
        }

        public Registrazione(int Id, boolean Nuovo) {
            this.Id = Id;
            this.Nuovo = Nuovo;
        }
    }

    /** Riga del registro, nella forma che serve all'interfaccia. */
    public static final class Documento {

        public int Id = 0;
        /** Nome del file conservato dentro {@code DocumentiFonte/}, compreso il suffisso {@code .gz} */
        public String PercorsoRelativo = "";
        /** Nome del file come lo aveva l'utente, senza {@code .gz}: è questo che va mostrato */
        public String NomeOriginale = "";
        public String Tipo = "";
        /** Da dove veniva: nome del file di configurazione, dell'exchange, dell'importatore nativo */
        public String Origine = "";
        public long DataImport = 0;
        public String Hash = "";
        /** Quanti movimenti sono stati aggiunti da questo documento (somma di tutte le importazioni che lo hanno usato) */
        public int Movimenti = 0;
        /** Primo giorno coperto dal documento ({@code yyyy-MM-dd}), vuoto se non è stato indicato: solo giustificativi */
        public String PeriodoDal = "";
        /** Ultimo giorno coperto dal documento ({@code yyyy-MM-dd}), vuoto se non è stato indicato */
        public String PeriodoAl = "";
        /** Descrizione scritta dall'utente («Estratto conto 2024»), vuota per i documenti di importazione */
        public String Descrizione = "";
        /**
         * Il rapporto bancario a cui appartiene un estratto conto, scritto dall'utente («Conto corrente Banca X»): serve alla vista
         * <i>Copertura per rapporto</i>. Vuoto per i documenti di importazione e per i giustificativi che non lo indicano.
         */
        public String Rapporto = "";

        /** @return {@code true} se è un documento che l'utente ha scelto a giustificazione di una spesa o di un deposito */
        public boolean EGiustificativo() {
            return TIPO_GIUSTIFICATIVO.equalsIgnoreCase(Tipo);
        }

        /** @return {@code true} se è una nota «non richiede giustificativo» */
        public boolean ENota() {
            return TIPO_NOTA.equalsIgnoreCase(Tipo);
        }

        /**
         * @param Giorno {@code yyyy-MM-dd}
         * @return {@code true} se il giorno cade nel periodo del documento. Un periodo non indicato (o solo a metà) non
         *         esclude niente: l'utente non ha detto cosa copre, quindi il controllo non ha niente da obiettare.
         */
        public boolean CopreIlGiorno(String Giorno) {
            if (Funzioni.noData(Giorno)) return true;
            if (!Funzioni.noData(PeriodoDal) && Giorno.compareTo(PeriodoDal) < 0) return false;
            return Funzioni.noData(PeriodoAl) || Giorno.compareTo(PeriodoAl) <= 0;
        }
    }

    //=====================================================================================================
    //=== REGISTRAZIONE
    //=====================================================================================================
    /**
     * Copia in {@code DocumentiFonte/} il file appena scelto dall'utente, comprimendolo, e lo registra.
     *
     * <p>Se un documento con la stessa impronta è già stato conservato non ne crea un secondo: ritorna l'id
     * esistente con {@code Nuovo == false}. È il caso normale di chi rilancia un import con "sovrascrivi".
     *
     * @param Origine file sorgente scelto dall'utente
     * @param Tipo uno fra {@link #TIPO_CSV}, {@link #TIPO_JSON}, {@link #TIPO_NDJSON}
     * @param DescrizioneOrigine da dove viene (nome dell'importatore nativo o del file di configurazione)
     * @return la registrazione; {@code Id == 0} se non è stato possibile conservare il documento
     */
    public static Registrazione Registra(File Origine, String Tipo, String DescrizioneOrigine) {
        if (Origine == null || !Origine.isFile()) {
            return new Registrazione();
        }
        try {
            //A1: l'impronta si calcola sul contenuto originale (vedi la nota di classe), quindi prima si legge
            //il file per l'impronta e solo dopo, se serve davvero, lo si comprime
            String impronta = ImprontaFile(Origine);

            int esistente = CercaPerImpronta(impronta);
            if (esistente > 0) {
                //Rimportarlo lo rende di nuovo vivo: se una sua cancellazione era in coda, Elenco() non
                //deve continuare a nasconderlo fino al prossimo salvataggio
                BufferCancellazioni.remove(Integer.valueOf(esistente));
                return new Registrazione(esistente, false);
            }

            int Id = ProssimoId();
            if (Id <= 0) {
                return new Registrazione();
            }
            String nomeOriginale = NomePulito(Origine.getName());
            String relativo = Id + "_" + nomeOriginale + ".gz";

            File destinazione = new File(CartellaDocumenti(), relativo);
            try (InputStream in = new BufferedInputStream(new FileInputStream(Origine));
                 OutputStream out = new GZIPOutputStream(new FileOutputStream(destinazione))) {
                in.transferTo(out);
            }

            if (!InserisciRiga(Id, relativo, nomeOriginale, Tipo, DescrizioneOrigine, impronta)) {
                destinazione.delete();
                return new Registrazione();
            }
            return new Registrazione(Id, true);
        } catch (Exception e) {
            System.out.println("DocumentiFonte.Registra : " + e.getMessage());
            return new Registrazione();
        }
    }

    /**
     * Come {@link #Registra} ma partendo da un contenuto in memoria: serve alle importazioni via API, dove il
     * documento su disco non esiste e va creato perché ci sia qualcosa a cui puntare.
     *
     * @param Contenuto testo da conservare
     * @param NomeFile nome da dare al documento, estensione compresa (senza {@code .gz})
     * @param Tipo uno fra {@link #TIPO_CSV}, {@link #TIPO_JSON}, {@link #TIPO_NDJSON}
     * @param DescrizioneOrigine da dove viene
     * @return la registrazione; {@code Id == 0} se non è stato possibile conservare il documento
     */
    public static Registrazione RegistraContenuto(String Contenuto, String NomeFile, String Tipo, String DescrizioneOrigine) {
        if (Contenuto == null) {
            return new Registrazione();
        }
        try {
            byte[] dati = Contenuto.getBytes(StandardCharsets.UTF_8);
            String impronta = Impronta(dati);

            int esistente = CercaPerImpronta(impronta);
            if (esistente > 0) {
                //Vedi la nota gemella in Registra(File, ...)
                BufferCancellazioni.remove(Integer.valueOf(esistente));
                return new Registrazione(esistente, false);
            }

            int Id = ProssimoId();
            if (Id <= 0) {
                return new Registrazione();
            }
            String nomeOriginale = NomePulito(NomeFile);
            String relativo = Id + "_" + nomeOriginale + ".gz";

            File destinazione = new File(CartellaDocumenti(), relativo);
            try (OutputStream out = new GZIPOutputStream(new FileOutputStream(destinazione))) {
                out.write(dati);
            }

            if (!InserisciRiga(Id, relativo, nomeOriginale, Tipo, DescrizioneOrigine, impronta)) {
                destinazione.delete();
                return new Registrazione();
            }
            return new Registrazione(Id, true);
        } catch (Exception e) {
            System.out.println("DocumentiFonte.RegistraContenuto : " + e.getMessage());
            return new Registrazione();
        }
    }

    /**
     * Conserva il file, esegue l'importazione con il campo {@code [41]} timbrato su ogni movimento che ne
     * deriva, aggiorna il conteggio del documento e, se l'importazione non ha prodotto nulla di nuovo,
     * annulla la registrazione appena creata.
     *
     * <p>Esiste perché l'ordine delle operazioni non è banale e va identico in tutti i punti di ingresso:
     * <ol>
     *   <li>la copia esiste <b>prima</b> che l'import parta, così se l'import esplode a metà il documento
     *       resta comunque conservato;</li>
     *   <li>{@link Importazioni#DocumentoFonteCorrente} viene riazzerato in un {@code finally} che avvolge
     *       direttamente la chiamata: lo scarico da tutti gli exchange incatena più importazioni sullo stesso
     *       thread e la seconda non deve ereditare l'id della prima;</li>
     *   <li>{@code TransazioniAggiunte} si legge <b>dentro</b> il {@code finally}, perché è uno statico che
     *       l'importazione successiva sovrascriverebbe (è la stessa ragione per cui esiste
     *       {@link Importazioni.Esito});</li>
     *   <li>l'annullamento è condizionato a {@code Nuovo}: reimportare un file già importato aggiunge zero
     *       movimenti <i>e</i> riusa l'id esistente, e cancellarlo lascerebbe orfani i movimenti della prima
     *       importazione.</li>
     * </ol>
     *
     * @param Origine file scelto dall'utente
     * @param Tipo uno fra {@link #TIPO_CSV}, {@link #TIPO_JSON}
     * @param DescrizioneOrigine da dove viene (importatore nativo o file di configurazione)
     * @param Importazione l'importazione vera e propria, che ritorna il proprio esito
     * @return quello che ha ritornato {@code Importazione}
     */
    public static boolean EseguiImportDaFile(File Origine, String Tipo, String DescrizioneOrigine,
            java.util.function.BooleanSupplier Importazione) {
        return EseguiImportDaFile(Origine, Tipo, DescrizioneOrigine, null, Importazione);
    }

    /**
     * Come {@link #EseguiImportDaFile(File, String, String, java.util.function.BooleanSupplier)}, ma con
     * la finestra di avanzamento dell'operazione.
     *
     * <p>Qui si aprono anche i due scope che valgono per <b>tutti</b> gli import da file, e questo è il
     * punto giusto perché è l'unico attraversato da tutti e otto i punti di ingresso:
     * <ul>
     *   <li>{@link Interruzione}, che prima era aperto solo da {@code CcxtInterop.fetchMovimentiConBar}:
     *       durante un import da CSV il tasto Interrompi non arrivava alla fase prezzi, che è la parte
     *       lunga. Vale l'invariante scritta nel javadoc di {@link Interruzione}: dentro lo scope non
     *       deve chiudersi nessun'altra finestra {@link Download} oltre a quella dell'operazione —
     *       {@code Download.formWindowClosed} chiama {@code Chiedi()} a ogni chiusura, anche quella
     *       normale di fine lavoro. Qui regge perché la finestra dell'operazione è l'unica aperta
     *       durante l'import e viene chiusa dal chiamante <b>dopo</b> il ritorno di questo metodo;</li>
     *   <li>{@link AttesaConnessione}, che rende l'assenza di rete un motivo di abbandono invece che una
     *       fila di movimenti scritti senza prezzo.</li>
     * </ul>
     *
     * @param Origine file scelto dall'utente
     * @param Tipo uno fra {@link #TIPO_CSV}, {@link #TIPO_JSON}
     * @param DescrizioneOrigine da dove viene (importatore nativo o file di configurazione)
     * @param Avanzamento finestra di avanzamento dell'operazione, può essere {@code null}
     * @param Importazione l'importazione vera e propria, che ritorna il proprio esito
     * @return quello che ha ritornato {@code Importazione}
     */
    public static boolean EseguiImportDaFile(File Origine, String Tipo, String DescrizioneOrigine,
            Download Avanzamento, java.util.function.BooleanSupplier Importazione) {
        UltimaDescrizioneImport = DescrizioneOrigine == null ? "" : DescrizioneOrigine;
        UltimoFileImport = Origine == null ? "" : Origine.getName();
        UltimoImportInterrotto = false;
        Registrazione R = Registra(Origine, Tipo, DescrizioneOrigine);
        int aggiunte;
        Importazioni.DocumentoFonteCorrente = R.Id;
        boolean esito;
        Interruzione.Apri();
        AttesaConnessione.Apri(Avanzamento);
        try {
            esito = Importazione.getAsBoolean();
        } finally {
            aggiunte = Importazioni.TransazioniAggiunte;
            Importazioni.DocumentoFonteCorrente = 0;
            AttesaConnessione.Chiudi();
            //Va letto prima di Chiudi(): fuori dallo scope Richiesta() e' false per costruzione.
            UltimoImportInterrotto = Interruzione.Richiesta();
            Interruzione.Chiudi();
        }
        //Con l'importazione abbandonata aggiunte è 0 e la registrazione, se nuova, viene annullata:
        //è esattamente quello che serve, il documento non deve restare in archivio senza movimenti.
        ChiudiRegistrazione(R, aggiunte);
        return esito;
    }

    /**
     * Chiude una registrazione a importazione finita: aggiorna il conteggio dei movimenti derivati oppure,
     * se la registrazione era nuova e non ne è derivato nulla, la annulla.
     *
     * @param R la registrazione ritornata da {@link #Registra} / {@link #RegistraContenuto} / {@link #ApriSessione}
     * @param MovimentiAggiunti movimenti effettivamente aggiunti da questa importazione
     */
    public static void ChiudiRegistrazione(Registrazione R, int MovimentiAggiunti) {
        if (R == null || R.Id <= 0) {
            return;
        }
        if (R.Nuovo && MovimentiAggiunti <= 0) {
            Annulla(R.Id);
        } else {
            AggiornaMovimenti(R.Id, MovimentiAggiunti);
        }
    }

    //=====================================================================================================
    //=== SESSIONI DI SCARICO DALLE API
    //=====================================================================================================
    /**
     * Apre una sessione di scarico da API: un solo documento NDJSON (una risposta per riga) per l'intero
     * scarico, non uno per chiamata.
     *
     * <p>La cardinalità è il motivo di questa scelta: {@code OKX_Bills} pagina a 100 record per volta,
     * {@code Binance_Trades} gira una volta per token e {@code OKX_Archivio} raccoglie fino a 21 trimestri.
     * Un documento per risposta produrrebbe centinaia di file per un solo scarico.
     *
     * <p>La riga di registro viene inserita subito, perché l'id serve a timbrare i movimenti <i>mentre</i>
     * lo scarico è in corso.
     *
     * @param DescrizioneOrigine exchange da cui si sta scaricando
     * @return l'id del documento, {@code 0} se la sessione non si è potuta aprire
     */
    public static int ApriSessione(String DescrizioneOrigine) {
        UltimaDescrizioneImport = Funzioni.noData(DescrizioneOrigine) ? "" : DescrizioneOrigine;
        UltimoFileImport = "";
        UltimoImportInterrotto = false;
        try {
            int Id = ProssimoId();
            if (Id <= 0) {
                return 0;
            }
            String nomeOriginale = NomePulito(Funzioni.noData(DescrizioneOrigine) ? "scarico" : DescrizioneOrigine)
                    + "_" + Formatta(System.currentTimeMillis(), "yyyyMMdd_HHmmss") + ".ndjson";
            String relativo = Id + "_" + nomeOriginale + ".gz";

            File destinazione = new File(CartellaDocumenti(), relativo);
            Writer w = new OutputStreamWriter(new GZIPOutputStream(new FileOutputStream(destinazione)), StandardCharsets.UTF_8);

            //L'impronta resta vuota: uno scarico API è unico per definizione, non c'è nessun reimport da riconoscere
            if (!InserisciRiga(Id, relativo, nomeOriginale, TIPO_NDJSON, DescrizioneOrigine, "")) {
                w.close();
                destinazione.delete();
                return 0;
            }
            synchronized (SessioniAperte) {
                SessioniAperte.put(Id, w);
            }
            return Id;
        } catch (Exception e) {
            System.out.println("DocumentiFonte.ApriSessione : " + e.getMessage());
            return 0;
        }
    }

    /**
     * Appende una risposta alla sessione aperta.
     *
     * <p><b>Le credenziali non devono mai finire qui dentro.</b> {@code apiKey}, {@code secret} e
     * {@code passphrase} sono argomenti posizionali degli script Node: chi chiama deve passare il nome dello
     * script e i soli argomenti non segreti, mai {@code process.argv} per intero. Questo file contiene già
     * l'intera storia transazionale dell'utente; aggiungerci le chiavi API lo renderebbe un singolo punto di
     * compromissione dell'account.
     *
     * @param Id id di sessione ritornato da {@link #ApriSessione}, {@code 0} per non registrare nulla
     * @param NomeScript nome dello script Node interrogato
     * @param Argomenti argomenti <b>non segreti</b> della chiamata, già in forma leggibile
     * @param RispostaJson la risposta ricevuta
     */
    public static void AggiungiAllaSessione(int Id, String NomeScript, String Argomenti, String RispostaJson) {
        if (Id <= 0) {
            return;
        }
        Writer w;
        synchronized (SessioniAperte) {
            w = SessioniAperte.get(Id);
        }
        if (w == null) {
            return;
        }
        try {
            StringBuilder sb = new StringBuilder();
            sb.append("{\"ts\":").append(System.currentTimeMillis());
            sb.append(",\"script\":\"").append(EscapeJson(NomeScript)).append("\"");
            sb.append(",\"argomenti\":\"").append(EscapeJson(Argomenti)).append("\"");
            //Se la risposta non è JSON (errore in chiaro, HTML di un proxy, testo troncato) la si registra
            //come stringa: una riga NDJSON malformata renderebbe illeggibile l'intero documento
            String risposta = "null";
            if (!Funzioni.noData(RispostaJson)) {
                char primo = RispostaJson.trim().charAt(0);
                risposta = (primo == '{' || primo == '[') ? RispostaJson : "\"" + EscapeJson(RispostaJson) + "\"";
            }
            sb.append(",\"risposta\":").append(risposta);
            sb.append("}\n");
            synchronized (w) {
                w.write(sb.toString());
            }
        } catch (Exception e) {
            System.out.println("DocumentiFonte.AggiungiAllaSessione : " + e.getMessage());
        }
    }

    /**
     * Appende alla sessione la risposta di una chiamata HTTP fatta a un explorer di blockchain.
     *
     * <p>Gli explorer vogliono la chiave API <b>dentro l'URL</b> ({@code &apikey=...}), quindi l'URL non può
     * essere registrato così com'è: {@link #UrlSenzaChiave} la sostituisce prima che finisca nel documento.
     *
     * @param Id id di sessione, {@code 0} per non registrare nulla
     * @param Url URL interrogato, chiave API compresa: viene oscurata qui
     * @param Risposta corpo della risposta
     */
    public static void AggiungiRispostaWeb(int Id, String Url, String Risposta) {
        if (Id <= 0) {
            return;
        }
        AggiungiAllaSessione(Id, "explorer", UrlSenzaChiave(Url), Risposta);
    }

    /** @return l'URL con il valore delle chiavi API sostituito da {@code ***} */
    static String UrlSenzaChiave(String Url) {
        if (Funzioni.noData(Url)) {
            return "";
        }
        //Solo i nomi che sono davvero chiavi: un "token=USDT" è un dato del movimento, non un segreto,
        //e oscurarlo renderebbe il documento meno leggibile senza proteggere niente
        String Pulito = Url.replaceAll("(?i)([?&](apikey|api_key|apikey_secret|key)=)[^&]*", "$1***");
        //NodeReal (e gli altri provider JSON-RPC con lo stesso schema) porta la chiave in un SEGMENTO DI
        //PERCORSO, https://bsc-mainnet.nodereal.io/v1/<chiave>, non in un parametro: la regola qui sopra
        //non la vedrebbe nemmeno, e la chiave finirebbe in chiaro dentro un documento che contiene già
        //tutta la storia delle transazioni dell'utente. Il filtro è volutamente stretto — host e prefisso
        //di versione espliciti — perché un "oscura il segmento che sembra una chiave" colpirebbe anche
        //hash e indirizzi, che nel documento devono restare leggibili.
        Pulito = Pulito.replaceAll("(?i)(//[a-z0-9.\\-]*nodereal\\.io/v[0-9]+/)[^/?#]+", "$1***");
        return Pulito;
    }

    /** Chiude il flusso della sessione. Da chiamare sempre, anche se lo scarico è fallito. */
    public static void ChiudiSessione(int Id) {
        if (Id <= 0) {
            return;
        }
        Writer w;
        synchronized (SessioniAperte) {
            w = SessioniAperte.remove(Id);
        }
        if (w == null) {
            return;
        }
        try {
            w.close();
        } catch (Exception e) {
            System.out.println("DocumentiFonte.ChiudiSessione : " + e.getMessage());
        }
    }

    //=====================================================================================================
    //=== AGGIORNAMENTO E ANNULLAMENTO
    //=====================================================================================================
    /**
     * Somma al conteggio del documento i movimenti che ne sono appena derivati.
     * <p>Somma e non assegna: un documento reimportato con "sovrascrivi" può aggiungerne altri, e il totale
     * deve restare il numero di movimenti che gli si possono attribuire.
     */
    public static void AggiornaMovimenti(int Id, int Aggiunti) {
        if (Id <= 0 || Aggiunti <= 0) {
            return;
        }
        try (PreparedStatement ps = DatabaseH2.connectionPersonale.prepareStatement(
                "UPDATE DOCUMENTIFONTE SET Movimenti = Movimenti + ? WHERE Id = ?")) {
            ps.setInt(1, Aggiunti);
            ps.setInt(2, Id);
            ps.executeUpdate();
        } catch (Exception e) {
            System.out.println("DocumentiFonte.AggiornaMovimenti : " + e.getMessage());
        }
    }

    /** Documenti la cui cancellazione è stata chiesta ma non ancora resa permanente, vedi {@link #AccodaCancellazione(int)}. */
    private static final List<Integer> BufferCancellazioni = new ArrayList<>();

    /**
     * Accoda la cancellazione provvisoria di un documento: sparisce subito da {@link #Elenco()} — e quindi
     * dalle tabelle che lo elencano — ma copia e riga di registro restano finché
     * {@link #SalvaBuffer(java.util.Map)} non le tocca davvero.
     *
     * <p>Segue lo stesso disegno di {@code MovimentiStorico.AccodaCancellazione}, e per lo stesso motivo:
     * chi chiama questo metodo ha appena tolto dalla mappa i movimenti agganciati con
     * {@code Funzioni.RimuoviMovimentazioneXID}, e quella rimozione è essa stessa provvisoria finché
     * l'utente non preme Salva. Cancellare subito copia e registro renderebbe irreversibile un'operazione
     * che nel resto dell'applicazione non lo è ancora: un <i>Annulla</i> sulla tabella dei movimenti (che
     * li rilegge dal file) li farebbe ricomparire puntando a un documento già sparito.
     *
     * @param Id documento la cui cancellazione va accodata; ignorato se non positivo o già in coda
     */
    public static void AccodaCancellazione(int Id) {
        if (Id > 0 && !BufferCancellazioni.contains(Id)) {
            BufferCancellazioni.add(Id);
        }
    }

    /**
     * Rende reali le cancellazioni accodate da {@link #AccodaCancellazione(int)}.
     *
     * <p>Da chiamare da {@code Importazioni.Scrivi_Movimenti_Crypto}, <b>dopo</b> che la scrittura del file
     * dei movimenti è andata a buon fine, esattamente come {@code MovimentiStorico.SalvaBuffer} — è lo
     * stesso istante in cui la cancellazione dei movimenti smette di essere provvisoria.
     *
     * <p>Un documento accodato ma i cui movimenti sono poi ricomparsi (l'utente ha premuto <i>Annulla</i>
     * sulla tabella, che li rilegge dal file) non viene cancellato: si ricontrolla qui, sulla mappa che sta
     * davvero per essere salvata — non necessariamente {@code Principale.MappaCryptoWallet}, vedi il
     * parametro di {@code MovimentiStorico.SalvaBuffer} — la stessa condizione di {@link #Riepiloghi()},
     * nessun movimento vivo che vi punti ancora. La voce esce comunque dal buffer, risolta in un modo o
     * nell'altro.
     *
     * @param MovimentiVivi la mappa dei movimenti che si sta davvero persistendo
     */
    public static void SalvaBuffer(Map<String, String[]> MovimentiVivi) {
        for (int Id : BufferCancellazioni) {
            if (!DocumentoVivo(MovimentiVivi, Id)) {
                Annulla(Id);
            }
        }
        BufferCancellazioni.clear();
    }

    /**
     * Scarta le cancellazioni ancora in coda, senza eseguirle.
     *
     * <p>Da chiamare quando l'utente annulla tutte le modifiche non salvate ai movimenti (pulsante
     * <i>Annulla</i> di "Transazioni Crypto"): a quel punto anche i movimenti che avevano reso il documento
     * eliminabile sono tornati come da file. Senza questa chiamata il documento resterebbe nascosto dal
     * pannello fino al prossimo salvataggio vero, anche se la cancellazione che lo riguardava non c'è più.
     */
    public static void ScartaBuffer() {
        BufferCancellazioni.clear();
    }

    /** @return {@code true} se il documento è in attesa di essere davvero cancellato */
    public static boolean InAttesaDiCancellazione(int Id) {
        return BufferCancellazioni.contains(Id);
    }

    /** @return {@code true} se almeno un movimento della mappa punta ancora a quel documento, come origine o supporto */
    private static boolean DocumentoVivo(Map<String, String[]> Movimenti, int Id) {
        if (Movimenti == null) {
            return false;
        }
        for (String[] v : Movimenti.values()) {
            if (v != null && v.length > 41 && Collegato(v[41], Id)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Elimina copia e riga di registro.
     *
     * <p><b>Va invocato solo su una registrazione con {@code Nuovo == true}</b>: su un documento riusato
     * cancellerebbe il file a cui puntano i movimenti di un'importazione precedente. Vedi la nota di classe.
     */
    public static void Annulla(int Id) {
        if (Id <= 0) {
            return;
        }
        ChiudiSessione(Id);
        Documento d = Leggi(Id);
        try (PreparedStatement ps = DatabaseH2.connectionPersonale.prepareStatement(
                "DELETE FROM DOCUMENTIFONTE WHERE Id = ?")) {
            ps.setInt(1, Id);
            ps.executeUpdate();
        } catch (Exception e) {
            System.out.println("DocumentiFonte.Annulla : " + e.getMessage());
        }
        if (d != null && !Funzioni.noData(d.PercorsoRelativo)) {
            new File(CartellaDocumenti(), d.PercorsoRelativo).delete();
        }
        //Gli scarti registrati puntano al documento per poter essere riletti: senza il file non c'e' piu' nulla
        ScartiImport.CancellaDocumento(Id);
        //L'id si riusa (MAX+1, vedi ProssimoId): un versamento che lo tenesse avrebbe come quietanza il prossimo documento importato
        VersamentiF24.TogliQuietanza(Id);
    }

    //=====================================================================================================
    //=== LETTURA
    //=====================================================================================================
    /** @return la riga di registro, {@code null} se l'id non esiste (più) */
    public static Documento Leggi(int Id) {
        if (Id <= 0) {
            return null;
        }
        try (PreparedStatement ps = DatabaseH2.connectionPersonale.prepareStatement(
                "SELECT Id, PercorsoRelativo, NomeOriginale, Tipo, Origine, DataImport, Hash, Movimenti, "
                + "PeriodoDal, PeriodoAl, Descrizione, Rapporto FROM DOCUMENTIFONTE WHERE Id = ?")) {
            ps.setInt(1, Id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return DaResultSet(rs);
                }
            }
        } catch (Exception e) {
            System.out.println("DocumentiFonte.Leggi : " + e.getMessage());
        }
        return null;
    }

    /**
     * @return tutti i documenti registrati, dal più recente al più vecchio, esclusi quelli la cui
     *         cancellazione è accodata da {@link #AccodaCancellazione(int)} — devono sparire dalla tabella
     *         subito, anche se non sono ancora stati cancellati per davvero. {@link #Leggi(int)} non
     *         applica lo stesso filtro: {@link #Annulla(int)} lo usa per risalire al file da cancellare.
     */
    public static List<Documento> Elenco() {
        List<Documento> elenco = new ArrayList<>();
        try (Statement st = DatabaseH2.connectionPersonale.createStatement();
             ResultSet rs = st.executeQuery(
                     "SELECT Id, PercorsoRelativo, NomeOriginale, Tipo, Origine, DataImport, Hash, Movimenti, "
                     + "PeriodoDal, PeriodoAl, Descrizione, Rapporto FROM DOCUMENTIFONTE ORDER BY Id DESC")) {
            while (rs.next()) {
                Documento d = DaResultSet(rs);
                if (!BufferCancellazioni.contains(d.Id)) {
                    elenco.add(d);
                }
            }
        } catch (Exception e) {
            System.out.println("DocumentiFonte.Elenco : " + e.getMessage());
        }
        return elenco;
    }

    /** @return il documento con lo stesso contenuto del file, {@code null} se non è mai stato importato (o la sua cancellazione è in attesa del Salva) */
    static Documento GiaConservato(File file) {
        try {
            int id = CercaPerImpronta(ImprontaFile(file));
            return id <= 0 || BufferCancellazioni.contains(id) ? null : Leggi(id);
        } catch (IOException e) {
            return null;
        }
    }

    /** @return il file compresso conservato, {@code null} se il documento non esiste più o il file è sparito */
    public static File FileConservato(int Id) {
        Documento d = Leggi(Id);
        if (d == null || Funzioni.noData(d.PercorsoRelativo)) {
            return null;
        }
        File f = new File(CartellaDocumenti(), d.PercorsoRelativo);
        return f.isFile() ? f : null;
    }

    /** @return {@code true} se la copia del documento c'è ancora; a differenza di {@link #FileConservato} non rilegge il registro */
    static boolean Conservato(Documento d) {
        return !Funzioni.noData(d.PercorsoRelativo) && new File(CartellaDocumenti(), d.PercorsoRelativo).isFile();
    }

    /**
     * Scompatta il documento in {@code Temporanei/} con il suo nome originale e ne ritorna il percorso.
     * <p>Il documento conservato è un {@code .gz}, che nessun programma esterno apre con un doppio clic.
     * La copia estratta è di comodo, e la cancellazione automatica di {@code Temporanei/} dopo 24 h la
     * riguarda legittimamente.
     *
     * @return il file scompattato, {@code null} se il documento non è disponibile
     */
    public static File EstraiPerApertura(int Id) {
        File conservato = FileConservato(Id);
        if (conservato == null) {
            return null;
        }
        Documento d = Leggi(Id);
        try {
            File cartella = new File(VarStatiche.getCartella_Temporanei());
            if (!cartella.exists()) {
                cartella.mkdirs();
            }
            File estratto = new File(cartella, Id + "_" + d.NomeOriginale);
            try (InputStream in = new GZIPInputStream(new FileInputStream(conservato));
                 OutputStream out = new FileOutputStream(estratto)) {
                in.transferTo(out);
            }
            return estratto;
        } catch (Exception e) {
            System.out.println("DocumentiFonte.EstraiPerApertura : " + e.getMessage());
            return null;
        }
    }

    /**
     * Scompatta il documento e lo apre con l'applicazione predefinita del sistema.
     * @return {@code true} se il documento è stato aperto
     */
    public static boolean Apri(int Id) {
        File estratto = EstraiPerApertura(Id);
        if (estratto == null) {
            return false;
        }
        try {
            if (!java.awt.Desktop.isDesktopSupported()) {
                return false;
            }
            java.awt.Desktop.getDesktop().open(estratto);
            return true;
        } catch (Exception e) {
            System.out.println("DocumentiFonte.Apri : " + e.getMessage());
            return false;
        }
    }

    //=====================================================================================================
    //=== IL CAMPO [41]
    //=====================================================================================================
    /**
     * Pregresso (2026-10-05): i movimenti generati da alcune classificazioni nascevano senza documento di origine
     * (gambe e reward dei Dual Investment a moneta uguale, gambe speculari e reward dei trasferimenti verso e da
     * piattaforma, il prelievo di WCRO dello scambio WCRO-CRO), e il filtro per documento li lasciava fuori. Ora lo
     * copiano alla creazione dal movimento da cui nascono. Qui si completano quelli già in archivio, al caricamento:
     * ogni generato ({@code AU}) senza documento prende quello dei movimenti originali del suo gruppo {@code [20]}
     * (vedi {@link #DocumentoDaOriginali}). Non accende Salva e non ricalcola: il campo è fuori dall'impronta del
     * motore, e se l'utente non salva si rifà all'apertura successiva. Una passata sulla mappa, con ricerche solo per
     * i generati senza documento.
     * @return quanti movimenti hanno ricevuto il documento
     */
    static int CompletaDocumentoGenerati(java.util.Map<String, String[]> Mappa) {
        int n = 0;
        for (String[] v : Mappa.values()) {
            if (v == null || v.length <= 41 || v[22] == null || !v[22].equalsIgnoreCase("AU")) continue;
            if (IdDaCampo41(v[41]) > 0 || v[20] == null || v[20].isBlank()) continue;
            String Documento = DocumentoDaOriginali(v, Mappa);
            if (Documento != null) {
                //I supporti che il generato ha gia' restano: si completa solo l'origine
                v[41] = ConOrigine(v[41], Documento);
                n++;
            }
        }
        return n;
    }

    /**
     * Il documento di origine che spetta a un movimento generato, dai movimenti originali (non {@code AU}) del suo
     * gruppo {@code [20]}: quello dell'originale con lo stesso istante nell'ID, che è il movimento da cui il generato
     * nasce (la stessa regola con cui Trasla Orario riconosce i movimenti nati da un altro). Se nessun originale ha lo
     * stesso istante, quello comune a tutti gli originali; se sono diversi, nessuno.
     * @return l'id dell'origine, o {@code null}
     */
    static String DocumentoDaOriginali(String[] v, java.util.Map<String, String[]> Mappa) {
        String Istante = v[0].split("_")[0];
        java.util.Set<String> Documenti = new java.util.LinkedHashSet<>();
        String StessoIstante = null;
        for (String ID : v[20].split(",")) {
            String[] m = ID.isBlank() ? null : Mappa.get(ID.trim());
            //Solo l'origine: due originali dello stesso file con supporti diversi hanno lo stesso documento
            String origine = m == null || m.length <= 41 ? "" : SoloOrigine(m[41]);
            if (m == null || "AU".equalsIgnoreCase(m[22]) || origine.isEmpty()) continue;
            Documenti.add(origine);
            if (StessoIstante == null && m[0].split("_")[0].equals(Istante)) StessoIstante = origine;
        }
        if (StessoIstante != null) return StessoIstante;
        return Documenti.size() == 1 ? Documenti.iterator().next() : null;
    }

    /**
     * Il movimento è stato importato da un file CSV (il suo documento d'origine è di tipo {@link #TIPO_CSV}). Senza origine
     * nota non lo è.
     * @param v riga del movimento
     * @param cache esiti già letti per id di documento, per non rileggere il registro a ogni riga
     */
    public static boolean EDaFileCsv(String[] v, java.util.Map<Integer, Boolean> cache) {
        if (v == null || v.length <= 41) return false;
        int id = IdDaCampo41(v[41]);
        if (id <= 0) return false;
        return cache.computeIfAbsent(id, k -> {
            Documento d = Leggi(k);
            return d != null && TIPO_CSV.equalsIgnoreCase(d.Tipo);
        });
    }

    /**
     * Estrae l'id del documento di <b>origine</b> dal campo {@code [41]} di un movimento.
     *
     * <p>Il campo è {@code origine|supporto,supporto}: prima della barra il documento da cui il movimento nasce,
     * dopo i documenti <b>di supporto</b>, che lo spiegano o lo classificano senza averlo creato (il file Dual
     * Investment, i file Subscription e Redemption dell'Auto-Invest, in futuro un estratto di bonifici). Le
     * versioni dalla 1.0.60 leggono già solo la parte prima della barra, quindi vedono l'origine e ignorano il
     * resto. {@code "|12"} è un movimento senza origine con un documento di supporto.
     *
     * @param Campo41 il contenuto del campo, anche {@code null}
     * @return l'id del documento, {@code 0} se assente o non numerico
     */
    public static int IdDaCampo41(String Campo41) {
        if (Funzioni.noData(Campo41)) {
            return 0;
        }
        String s = Campo41.trim();
        int barra = s.indexOf('|');
        if (barra >= 0) {
            s = s.substring(0, barra).trim();
        }
        try {
            int id = Integer.parseInt(s);
            return id > 0 ? id : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /**
     * I documenti di supporto del campo {@code [41]}, la parte dopo la barra (vedi {@link #IdDaCampo41}).
     * @return gli id nell'ordine in cui sono scritti, senza ripetizioni, vuoto se non ce ne sono
     */
    public static List<Integer> Supporti(String Campo41) {
        List<Integer> ids = new ArrayList<>();
        if (Funzioni.noData(Campo41)) return ids;
        int barra = Campo41.indexOf('|');
        if (barra < 0) return ids;
        for (String s : Campo41.substring(barra + 1).split(",")) {
            int id = IdDaCampo41(s);
            if (id > 0 && !ids.contains(id)) ids.add(id);
        }
        return ids;
    }

    /** @return la sola origine del campo {@code [41]}, vuota se non c'è: è quello che eredita un movimento generato */
    public static String SoloOrigine(String Campo41) {
        int id = IdDaCampo41(Campo41);
        return id > 0 ? String.valueOf(id) : "";
    }

    /** @return {@code true} se il documento è l'origine o un supporto del movimento */
    public static boolean Collegato(String Campo41, int Id) {
        return Id > 0 && (IdDaCampo41(Campo41) == Id || Supporti(Campo41).contains(Id));
    }

    /** Il campo {@code [41]} scritto da origine e supporti: senza supporti è il solo id, come prima. */
    static String Campo41(int Origine, List<Integer> Supporti) {
        String o = Origine > 0 ? String.valueOf(Origine) : "";
        if (Supporti.isEmpty()) return o;
        StringBuilder s = new StringBuilder(o).append('|');
        for (int i = 0; i < Supporti.size(); i++) s.append(i > 0 ? "," : "").append(Supporti.get(i));
        return s.toString();
    }

    /** @return il campo con l'origine data (prima vuota), i supporti invariati */
    public static String ConOrigine(String Campo41, String Origine) {
        return Campo41(IdDaCampo41(Origine), Supporti(Campo41));
    }

    /**
     * Aggiunge un documento di supporto al movimento. Non fa nulla se è già la sua origine o già fra i supporti, quindi
     * ripassare lo stesso file non duplica niente.
     * @return {@code true} se il campo è cambiato
     */
    public static boolean AggiungiSupporto(String[] v, int Id) {
        if (v == null || v.length <= 41 || Id <= 0 || Collegato(v[41], Id)) return false;
        List<Integer> supporti = Supporti(v[41]);
        supporti.add(Id);
        v[41] = Campo41(IdDaCampo41(v[41]), supporti);
        return true;
    }

    /**
     * Collega un documento di supporto a un movimento e a tutto il suo gruppo {@code [20]}, generati compresi: è quello
     * che rende esatto l'annullamento della classificazione ({@link #SupportiDeiGenerati}).
     * @return quanti movimenti hanno ricevuto il collegamento
     */
    public static int CollegaAlGruppo(String[] v, int Id) {
        if (v == null || Id <= 0) return 0;
        int n = AggiungiSupporto(v, Id) ? 1 : 0;
        if (v.length > 20 && !Funzioni.noData(v[20])) {
            for (String ID : v[20].split(",")) {
                String[] m = ID.isBlank() ? null : Principale.MappaCryptoWallet.get(ID.trim());
                if (m != null && m != v && AggiungiSupporto(m, Id)) n++;
            }
        }
        return n;
    }

    /** Toglie i documenti di supporto indicati, l'origine resta. @return {@code true} se il campo è cambiato */
    public static boolean TogliSupporti(String[] v, java.util.Collection<Integer> Ids) {
        if (v == null || v.length <= 41 || Ids.isEmpty()) return false;
        List<Integer> supporti = Supporti(v[41]);
        if (!supporti.removeAll(Ids)) return false;
        v[41] = Campo41(IdDaCampo41(v[41]), supporti);
        return true;
    }

    /**
     * I documenti di supporto di una classificazione, letti dai suoi movimenti generati ({@code AU}). Un generato
     * eredita solo l'origine ({@link #SoloOrigine}) e riceve i supporti dalla classificazione che lo crea, quindi i suoi
     * supporti sono esattamente quelli che l'annullamento deve togliere dagli originali. Un supporto messo a mano su un
     * originale (un bonifico) non è sui generati e resta.
     */
    public static java.util.Set<Integer> SupportiDeiGenerati(java.util.Collection<String[]> Generati) {
        java.util.Set<Integer> ids = new java.util.HashSet<>();
        for (String[] g : Generati) {
            if (g != null && g.length > 41) ids.addAll(Supporti(g[41]));
        }
        return ids;
    }

    /**
     * Toglie un documento da tutti i movimenti di cui è supporto: è l'eliminazione di un documento di supporto, che non
     * cancella movimenti. Provvisoria come le altre modifiche alla mappa, finché l'utente non salva.
     * @return quanti movimenti hanno perso il collegamento
     */
    public static int Scollega(int Id) {
        int n = 0;
        for (String[] v : Principale.MappaCryptoWallet.values()) {
            if (TogliSupporti(v, List.of(Id))) n++;
        }
        return n;
    }

    /**
     * Il campo {@code [41]} di un movimento nato dall'unione di altri: l'origine del primo che ne ha una, i supporti di
     * tutti. Un documento collegato a uno dei movimenti uniti resta collegato al risultato.
     * @param Movimenti i movimenti uniti, nell'ordine in cui conta la loro origine
     */
    public static String Unione(List<String[]> Movimenti) {
        int origine = 0;
        List<Integer> supporti = new ArrayList<>();
        for (String[] m : Movimenti) {
            if (m == null || m.length <= 41) continue;
            if (origine <= 0) origine = IdDaCampo41(m[41]);
            for (int s : Supporti(m[41])) if (!supporti.contains(s)) supporti.add(s);
        }
        supporti.remove(Integer.valueOf(origine));
        return Campo41(origine, supporti);
    }

    /** @return le descrizioni dei documenti di supporto, una per documento, nel formato di {@link #Descrizione} */
    public static List<String> DescrizioniSupporti(String Campo41) {
        List<String> d = new ArrayList<>();
        for (int Id : Supporti(Campo41)) d.add(Descrizione(String.valueOf(Id)));
        return d;
    }

    /**
     * Descrizione del documento di origine da mostrare nel dettaglio di un movimento.
     * <p>Degrada dolcemente: se il registro non ha più quell'id (backup ripristinato su un'altra
     * installazione) o il file è sparito, lo dice invece di fallire.
     *
     * @param Campo41 il contenuto del campo {@code [41]} del movimento
     * @return la descrizione, stringa vuota se il movimento non ha un documento di origine
     */
    public static String Descrizione(String Campo41) {
        int Id = IdDaCampo41(Campo41);
        if (Id <= 0) {
            return "";
        }
        Documento d = Leggi(Id);
        if (d == null) {
            return "documento " + Id + " non più disponibile";
        }
        String s = Id + " - " + d.NomeOriginale;
        if (d.DataImport > 0) {
            s = s + " (importato il " + Formatta(d.DataImport, "dd/MM/yyyy") + ")";
        }
        if (FileConservato(Id) == null) {
            s = s + " - file non più presente";
        }
        return s;
    }

    /** @return {@code true} se il movimento ha un documento di origine il cui file è ancora conservato */
    public static boolean Apribile(String Campo41) {
        return FileConservato(IdDaCampo41(Campo41)) != null;
    }

    //=====================================================================================================
    //=== RIEPILOGO DEI MOVIMENTI AGGANCIATI
    //=====================================================================================================
    /**
     * Quello che si sa di un documento guardando i movimenti che vi puntano, e che nel registro non c'è.
     *
     * <p>Il conteggio del registro ({@link Documento#Movimenti}) è storico: dice quanti movimenti quel
     * documento ha prodotto al momento dell'importazione, e resta fermo se poi l'utente ne cancella o ne
     * separa qualcuno. Questo invece è il conteggio <b>attuale</b>, ed è l'unico su cui si possa decidere
     * se un documento sia eliminabile.
     */
    public static final class Riepilogo {

        /** Movimenti attualmente in mappa che nascono da questo documento (origine) */
        public int Movimenti = 0;
        /** Movimenti attualmente in mappa di cui questo documento è un supporto */
        public int Collegati = 0;
        /** Wallet/exchange su cui quei movimenti si trovano (campo {@code [3]}) */
        public final java.util.TreeSet<String> Wallet = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        /** Data del movimento più vecchio, nel formato {@code yyyyMMddHHmmss} del prefisso degli ID */
        public String PrimaData = "";
        /** Data del movimento più recente, stesso formato */
        public String UltimaData = "";

        /** @return il periodo coperto nella forma {@code aaaa-mm-gg / aaaa-mm-gg}, vuoto se non ci sono movimenti */
        public String Periodo() {
            if (Funzioni.noData(PrimaData) || Funzioni.noData(UltimaData)) {
                return "";
            }
            return DataLeggibile(PrimaData) + " / " + DataLeggibile(UltimaData);
        }

        /** @return i wallet separati da virgola */
        public String WalletInRiga() {
            return String.join(", ", Wallet);
        }

        private static String DataLeggibile(String DataID) {
            return DataID.length() >= 8
                    ? DataID.substring(0, 4) + "-" + DataID.substring(4, 6) + "-" + DataID.substring(6, 8)
                    : DataID;
        }
    }

    /**
     * Riepiloga in <b>un solo passaggio</b> su {@link Principale#MappaCryptoWallet} i movimenti agganciati a
     * ciascun documento.
     *
     * <p>Un passaggio solo, e non una scansione per documento: la mappa dei movimenti è la struttura più
     * grande dell'applicazione e il pannello di gestione li elenca tutti insieme.
     *
     * <p>Le date si confrontano come <b>stringhe</b>, non come istanti: il prefisso degli ID è
     * {@code yyyyMMddHHmmss}, quindi l'ordine lessicografico è già quello cronologico — ed è lo stesso
     * ordine su cui si basa tutto il motore di calcolo. Convertirle costerebbe un parsing per movimento e,
     * sulle date non valide, una riga di log per ognuna.
     *
     * @return id documento → riepilogo (origine e collegati contati a parte), senza voci per i documenti a cui non
     *         punta nessun movimento
     */
    public static Map<Integer, Riepilogo> Riepiloghi() {
        Map<Integer, Riepilogo> mappa = new HashMap<>();
        for (String v[] : Principale.MappaCryptoWallet.values()) {
            if (v == null || v.length <= 41) {
                continue;
            }
            int Id = IdDaCampo41(v[41]);
            if (Id > 0) {
                Riepilogo r = mappa.computeIfAbsent(Id, k -> new Riepilogo());
                r.Movimenti++;
                AggiungiAlRiepilogo(r, v);
            }
            //Wallet e periodo valgono anche per i collegati: per un documento di supporto sono gli unici che ci sono
            for (int S : Supporti(v[41])) {
                Riepilogo r = mappa.computeIfAbsent(S, k -> new Riepilogo());
                r.Collegati++;
                AggiungiAlRiepilogo(r, v);
            }
        }
        return mappa;
    }

    private static void AggiungiAlRiepilogo(Riepilogo r, String[] v) {
        if (!Funzioni.noData(v[3])) {
            r.Wallet.add(v[3].trim());
        }
        String data = v[0] == null ? "" : v[0].split("_")[0];
        if (!data.isBlank()) {
            if (r.PrimaData.isEmpty() || data.compareTo(r.PrimaData) < 0) {
                r.PrimaData = data;
            }
            if (r.UltimaData.isEmpty() || data.compareTo(r.UltimaData) > 0) {
                r.UltimaData = data;
            }
        }
    }

    /**
     * Scompatta il documento nella cartella indicata, conservandone il nome originale.
     *
     * <p>Se in quella cartella esiste già un file con quel nome — due export diversi possono chiamarsi
     * entrambi {@code transactions.csv} — si antepone l'id, che è univoco per costruzione, invece di
     * sovrascrivere qualcosa che l'utente non si aspetta di perdere.
     *
     * @param Id documento da esportare
     * @param Cartella cartella di destinazione scelta dall'utente
     * @return il file scritto, {@code null} se il documento non è disponibile o la scrittura è fallita
     */
    public static File EsportaDecompresso(int Id, File Cartella) {
        File conservato = FileConservato(Id);
        if (conservato == null || Cartella == null) {
            return null;
        }
        Documento d = Leggi(Id);
        try {
            if (!Cartella.exists()) {
                Cartella.mkdirs();
            }
            File destinazione = new File(Cartella, d.NomeOriginale);
            if (destinazione.exists()) {
                destinazione = new File(Cartella, Id + "_" + d.NomeOriginale);
            }
            try (InputStream in = new GZIPInputStream(new FileInputStream(conservato));
                 OutputStream out = new FileOutputStream(destinazione)) {
                in.transferTo(out);
            }
            return destinazione;
        } catch (Exception e) {
            System.out.println("DocumentiFonte.EsportaDecompresso : " + e.getMessage());
            return null;
        }
    }

    /**
     * Come {@link #EsportaDecompresso} ma se nella cartella c'e' gia' una copia identica del documento (con il nome
     * originale o con l'id davanti) la riusa: esportare due volte nella stessa cartella non lascia duplicati.
     */
    public static File EsportaDecompressoSenzaDuplicati(int Id, File Cartella) {
        File conservato = FileConservato(Id);
        Documento d = Leggi(Id);
        if (conservato == null || Cartella == null || d == null) {
            return null;
        }
        try {
            byte[] contenuto;
            try (InputStream in = new GZIPInputStream(new FileInputStream(conservato))) {
                contenuto = in.readAllBytes();
            }
            for (String nome : new String[]{d.NomeOriginale, Id + "_" + d.NomeOriginale}) {
                File esistente = new File(Cartella, nome);
                if (esistente.isFile() && java.util.Arrays.equals(contenuto, java.nio.file.Files.readAllBytes(esistente.toPath()))) {
                    return esistente;
                }
            }
        } catch (Exception e) {
            System.out.println("DocumentiFonte.EsportaDecompressoSenzaDuplicati : " + e.getMessage());
        }
        return EsportaDecompresso(Id, Cartella);
    }

    /** @return la dimensione su disco del documento conservato (compresso), {@code 0} se il file non c'è */
    public static long Dimensione(int Id) {
        File f = FileConservato(Id);
        return f == null ? 0 : f.length();
    }

    /**
     * @param Id documento
     * @return la dimensione del documento <b>prima</b> della compressione, {@code 0} se non determinabile.
     *
     * <p>Si legge dagli ultimi 4 byte del file: il formato gzip chiude con {@code ISIZE}, la lunghezza
     * dell'originale in little-endian. Non serve quindi scompattare niente per mostrarla in un elenco —
     * cosa che su documenti da qualche megabyte renderebbe lento l'unico pannello che li elenca tutti.
     * Il campo è a 32 bit, quindi il valore è esatto solo sotto i 4 GB: nessun export di exchange ci arriva
     * neanche lontanamente, e in caso contrario il numero sarebbe comunque solo indicativo.
     */
    public static long DimensioneOriginale(int Id) {
        File f = FileConservato(Id);
        if (f == null || f.length() < 4) {
            return 0;
        }
        try (java.io.RandomAccessFile raf = new java.io.RandomAccessFile(f, "r")) {
            raf.seek(f.length() - 4);
            byte b[] = new byte[4];
            raf.readFully(b);
            return ((long) (b[0] & 0xFF))
                    | ((long) (b[1] & 0xFF) << 8)
                    | ((long) (b[2] & 0xFF) << 16)
                    | ((long) (b[3] & 0xFF) << 24);
        } catch (Exception e) {
            System.out.println("DocumentiFonte.DimensioneOriginale : " + e.getMessage());
            return 0;
        }
    }

    //=====================================================================================================
    //=== GIUSTIFICATIVI DI SPESA
    //=====================================================================================================
    /**
     * Conserva un giustificativo scelto dall'utente (estratto conto, ricevuta) e ne scrive periodo e descrizione. È la
     * stessa strada dei documenti di importazione, quindi lo stesso file ricaricato non si duplica: se esisteva già con
     * un altro tipo (un CSV importato) resta del suo tipo e riceve solo i dati che non ha.
     *
     * @param Dal primo giorno coperto ({@code yyyy-MM-dd}), vuoto se non si sa
     * @param Al ultimo giorno coperto, vuoto se non si sa
     * @return la registrazione; {@code Id == 0} se il file non si è potuto conservare
     */
    public static Registrazione RegistraGiustificativo(File File, String Descrizione, String Dal, String Al) {
        return RegistraGiustificativo(File, Descrizione, Dal, Al, "");
    }

    /**
     * Come {@link #RegistraGiustificativo(File, String, String, String)}, con il rapporto bancario a cui appartiene il documento.
     * Un rapporto vuoto non cancella quello già scritto: ricaricare lo stesso file senza ripeterlo non lo deve perdere.
     */
    public static Registrazione RegistraGiustificativo(File File, String Descrizione, String Dal, String Al, String Rapporto) {
        List<Integer> cancellazioniPrima = new ArrayList<>(BufferCancellazioni);
        Registrazione r = Registra(File, TIPO_GIUSTIFICATIVO, "Giustificativi di spesa");
        if (r.Id > 0 && !r.Nuovo && !UsabileComeGiustificativo(r.Id)) {
            //Lo stesso file e' gia' il documento di origine di un'importazione: resta quello, e non entra nell'elenco dei giustificativi.
            //Registra l'ha tolto dalle cancellazioni in coda: se l'utente lo aveva appena cancellato, la cancellazione torna com'era
            RipristinaCancellazioni(cancellazioniPrima);
            return new Registrazione();
        }
        if (r.Id > 0) {
            ImpostaDatiGiustificativo(r.Id, Descrizione, Dal, Al);
            if (!Funzioni.noData(Rapporto)) ImpostaRapporto(r.Id, Rapporto);
        }
        return r;
    }

    /** Rimette la coda delle cancellazioni provvisorie com'era prima di una registrazione rifiutata. */
    private static void RipristinaCancellazioni(List<Integer> Prima) {
        BufferCancellazioni.clear();
        BufferCancellazioni.addAll(Prima);
    }

    /** @return {@code true} se il documento e' un giustificativo o una nota (un documento di importazione non lo diventa) */
    private static boolean UsabileComeGiustificativo(int Id) {
        Documento d = Leggi(Id);
        return d != null && (d.EGiustificativo() || d.ENota());
    }

    /**
     * Conserva una nota «non richiede giustificativo». Lo stesso testo è lo stesso documento (stessa impronta): collegarlo
     * a più movimenti è il caso normale («arrivato dalla vendita su un altro exchange»).
     */
    public static Registrazione RegistraNota(String Testo) {
        String t = Testo == null ? "" : Testo.trim();
        if (t.isEmpty()) return new Registrazione();
        String nome = "Nota - " + (t.length() > 60 ? t.substring(0, 60) : t) + ".txt";
        List<Integer> cancellazioniPrima = new ArrayList<>(BufferCancellazioni);
        Registrazione r = RegistraContenuto(t + "\n", nome, TIPO_NOTA, "Giustificativi di spesa");
        if (r.Id > 0 && !r.Nuovo && !UsabileComeGiustificativo(r.Id)) {
            RipristinaCancellazioni(cancellazioniPrima);
            return new Registrazione();
        }
        if (r.Id > 0 && r.Nuovo) ImpostaDatiGiustificativo(r.Id, t.length() > 200 ? t.substring(0, 200) : t, "", "");
        return r;
    }

    /**
     * Scrive periodo e descrizione di un documento. Un dato vuoto non cancella quello che c'è: ricaricare lo stesso file
     * senza ripetere il periodo non deve perderlo. Il rapporto non si tocca.
     */
    public static boolean ImpostaDatiGiustificativo(int Id, String Descrizione, String Dal, String Al) {
        Documento d = Leggi(Id);
        if (d == null) return false;
        String desc = Funzioni.noData(Descrizione) ? d.Descrizione : Descrizione.trim();
        String dal = Funzioni.noData(Dal) ? d.PeriodoDal : Dal.trim();
        String al = Funzioni.noData(Al) ? d.PeriodoAl : Al.trim();
        return ScriviDatiGiustificativo(Id, desc, dal, al, null);
    }

    /**
     * Come {@link #ImpostaDatiGiustificativo} ma scrive esattamente quello che riceve, vuoti compresi (la modifica dell'utente).
     * Il rapporto non si tocca: lo cambia {@link #ModificaDatiGiustificativo(int, String, String, String, String)}.
     */
    public static boolean ModificaDatiGiustificativo(int Id, String Descrizione, String Dal, String Al) {
        return ScriviDatiGiustificativo(Id, Descrizione == null ? "" : Descrizione.trim(), Dal == null ? "" : Dal.trim(),
                Al == null ? "" : Al.trim(), null);
    }

    /** Come {@link #ModificaDatiGiustificativo(int, String, String, String)}, scrivendo anche il rapporto (vuoto compreso). */
    public static boolean ModificaDatiGiustificativo(int Id, String Descrizione, String Dal, String Al, String Rapporto) {
        return ScriviDatiGiustificativo(Id, Descrizione == null ? "" : Descrizione.trim(), Dal == null ? "" : Dal.trim(),
                Al == null ? "" : Al.trim(), NormalizzaRapporto(Rapporto));
    }

    /** Scrive il solo rapporto di un documento, lasciando descrizione e periodo come sono. */
    public static boolean ImpostaRapporto(int Id, String Rapporto) {
        Documento d = Leggi(Id);
        return d != null && ScriviDatiGiustificativo(Id, d.Descrizione, d.PeriodoDal, d.PeriodoAl, NormalizzaRapporto(Rapporto));
    }

    /** Lunghezza massima del rapporto, quella della colonna. */
    public static final int RAPPORTO_MAX = 100;

    /**
     * Il rapporto come si conserva: senza spazi in testa e in coda, con gli spazi interni ridotti a uno e senza caratteri di
     * controllo. Due scritture che differiscono solo per questo sono lo stesso rapporto.
     */
    public static String NormalizzaRapporto(String Rapporto) {
        if (Rapporto == null) return "";
        String r = Rapporto.replaceAll("\\p{Cntrl}", " ").replaceAll("\\s+", " ").trim();
        return r.length() > RAPPORTO_MAX ? r.substring(0, RAPPORTO_MAX).trim() : r;
    }

    /** @param Rapporto il rapporto da scrivere, {@code null} per lasciare quello che c'è */
    private static boolean ScriviDatiGiustificativo(int Id, String Descrizione, String Dal, String Al, String Rapporto) {
        String sql = "UPDATE DOCUMENTIFONTE SET Descrizione = ?, PeriodoDal = ?, PeriodoAl = ?"
                + (Rapporto == null ? "" : ", Rapporto = ?") + " WHERE Id = ?";
        try (PreparedStatement ps = DatabaseH2.connectionPersonale.prepareStatement(sql)) {
            ps.setString(1, Descrizione.length() > 500 ? Descrizione.substring(0, 500) : Descrizione);
            ps.setString(2, Dal);
            ps.setString(3, Al);
            int i = 4;
            if (Rapporto != null) ps.setString(i++, Rapporto);
            ps.setInt(i, Id);
            return ps.executeUpdate() > 0;
        } catch (Exception e) {
            System.out.println("DocumentiFonte.ScriviDatiGiustificativo : " + e.getMessage());
            return false;
        }
    }

    //=====================================================================================================
    //=== UTILITÀ INTERNE
    //=====================================================================================================
    /** @return la cartella dei documenti, creandola se manca */
    private static File CartellaDocumenti() {
        File cartella = new File(VarStatiche.getCartella_DocumentiFonte());
        if (!cartella.exists()) {
            cartella.mkdirs();
        }
        return cartella;
    }

    /**
     * @return il prossimo id libero, {@code 0} in caso di errore.
     *         <p>{@code MAX(Id)+1} invece di una sequenza H2: il progetto non ne usa e non c'è concorrenza,
     *         l'applicazione è a istanza singola per via del lock di H2.
     */
    private static int ProssimoId() {
        try (Statement st = DatabaseH2.connectionPersonale.createStatement();
             ResultSet rs = st.executeQuery("SELECT COALESCE(MAX(Id),0)+1 FROM DOCUMENTIFONTE")) {
            if (rs.next()) {
                return rs.getInt(1);
            }
        } catch (Exception e) {
            System.out.println("DocumentiFonte.ProssimoId : " + e.getMessage());
        }
        return 0;
    }

    /** @return l'id del documento con quell'impronta, {@code 0} se non c'è (o se l'impronta è vuota) */
    private static int CercaPerImpronta(String Impronta) {
        if (Funzioni.noData(Impronta)) {
            return 0;
        }
        try (PreparedStatement ps = DatabaseH2.connectionPersonale.prepareStatement(
                "SELECT Id FROM DOCUMENTIFONTE WHERE Hash = ?")) {
            ps.setString(1, Impronta);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        } catch (Exception e) {
            System.out.println("DocumentiFonte.CercaPerImpronta : " + e.getMessage());
        }
        return 0;
    }

    private static boolean InserisciRiga(int Id, String Relativo, String NomeOriginale, String Tipo, String Origine, String Impronta) {
        try (PreparedStatement ps = DatabaseH2.connectionPersonale.prepareStatement(
                "INSERT INTO DOCUMENTIFONTE (Id, PercorsoRelativo, NomeOriginale, Tipo, Origine, DataImport, Hash, Movimenti) "
                + "VALUES (?,?,?,?,?,?,?,0)")) {
            ps.setInt(1, Id);
            ps.setString(2, Relativo);
            ps.setString(3, NomeOriginale);
            ps.setString(4, Tipo == null ? "" : Tipo);
            ps.setString(5, Origine == null ? "" : Origine);
            ps.setLong(6, System.currentTimeMillis());
            ps.setString(7, Impronta == null ? "" : Impronta);
            return ps.executeUpdate() > 0;
        } catch (Exception e) {
            System.out.println("DocumentiFonte.InserisciRiga : " + e.getMessage());
            return false;
        }
    }

    private static Documento DaResultSet(ResultSet rs) throws java.sql.SQLException {
        Documento d = new Documento();
        d.Id = rs.getInt("Id");
        d.PercorsoRelativo = Funzioni.noData(rs.getString("PercorsoRelativo")) ? "" : rs.getString("PercorsoRelativo");
        d.NomeOriginale = Funzioni.noData(rs.getString("NomeOriginale")) ? "" : rs.getString("NomeOriginale");
        d.Tipo = Funzioni.noData(rs.getString("Tipo")) ? "" : rs.getString("Tipo");
        d.Origine = Funzioni.noData(rs.getString("Origine")) ? "" : rs.getString("Origine");
        d.DataImport = rs.getLong("DataImport");
        d.Hash = Funzioni.noData(rs.getString("Hash")) ? "" : rs.getString("Hash");
        d.Movimenti = rs.getInt("Movimenti");
        d.PeriodoDal = Funzioni.noData(rs.getString("PeriodoDal")) ? "" : rs.getString("PeriodoDal");
        d.PeriodoAl = Funzioni.noData(rs.getString("PeriodoAl")) ? "" : rs.getString("PeriodoAl");
        d.Descrizione = Funzioni.noData(rs.getString("Descrizione")) ? "" : rs.getString("Descrizione");
        d.Rapporto = Funzioni.noData(rs.getString("Rapporto")) ? "" : rs.getString("Rapporto");
        return d;
    }

    /**
     * Ripulisce il nome del file da tutto ciò che non può stare in un nome sul disco.
     * <p>Il prefisso numerico che gli viene anteposto rende comunque impossibile la collisione fra due
     * {@code transactions.csv} scaricati in momenti diversi.
     */
    private static String NomePulito(String Nome) {
        if (Funzioni.noData(Nome)) {
            return "documento";
        }
        String s = Nome.trim().replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_");
        if (s.length() > 120) {
            s = s.substring(s.length() - 120);
        }
        return s;
    }

    /** @return il timestamp formattato secondo {@code Schema}, nel fuso locale */
    private static String Formatta(long Timestamp, String Schema) {
        return java.time.format.DateTimeFormatter.ofPattern(Schema)
                .format(java.time.Instant.ofEpochMilli(Timestamp).atZone(java.time.ZoneId.systemDefault()));
    }

    /**
     * Dice se un file con questo contenuto è già archiviato, senza archiviarlo (a differenza di {@link #Registra}).
     * @return l'id del documento, {@code 0} se non c'è o il file non si legge
     */
    public static int IdArchiviato(File f) {
        if (f == null || !f.isFile()) return 0;
        try {
            return CercaPerImpronta(ImprontaFile(f));
        } catch (IOException e) {
            LoggerGC.ScriviErrore(e);
            return 0;
        }
    }

    /** @return SHA-256 esadecimale del contenuto del file, letto a blocchi */
    private static String ImprontaFile(File f) throws IOException {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[16384];
            try (InputStream in = new BufferedInputStream(new FileInputStream(f))) {
                int letti;
                while ((letti = in.read(buffer)) > 0) {
                    md.update(buffer, 0, letti);
                }
            }
            return Esadecimale(md.digest());
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
    }

    /** @return SHA-256 esadecimale del contenuto */
    private static String Impronta(byte[] dati) throws IOException {
        try {
            return Esadecimale(MessageDigest.getInstance("SHA-256").digest(dati));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
    }

    private static String Esadecimale(byte[] b) {
        StringBuilder sb = new StringBuilder(b.length * 2);
        for (byte x : b) {
            sb.append(Character.forDigit((x >> 4) & 0xF, 16));
            sb.append(Character.forDigit(x & 0xF, 16));
        }
        return sb.toString();
    }

    private static String EscapeJson(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }
}
