package com.giacenzecrypto.giacenze_crypto;

/**
 * I manuali che le varie schermate aprono nel browser dell'utente.
 * <p>I file sono pubblicati sul sito del progetto, le cui sorgenti stanno in {@code docs/} nel
 * repository (GitHub Pages): è lo stesso dominio dell'informativa privacy dichiarata a Microsoft.
 * <p>Fino al 18/08/2026 stavano invece su SourceForge, e ogni schermata ne scriveva l'indirizzo per
 * conto proprio — nove copie a mano dello stesso URL, una delle quali ripetuta. Il cambio di sede non è
 * un obbligo di policy (aprire un PDF nel browser non è né esecuzione di codice scaricato né
 * installazione di software, cioè non tocca le 10.2.2 e 10.2.3): un indirizzo {@code /download} di
 * SourceForge apre una pagina con pubblicità e con l'elenco dei file scaricabili, installer compresi,
 * qualche rete aziendale la blocca, e nove letterali sono nove occasioni di refuso.
 * <p>I nomi dei file sono <b>tutti minuscoli e senza spazi</b>: un indirizzo con gli spazi va
 * codificato a mano ({@code %20}) e ogni chiamante deve ricordarsene.
 * <p>Dal 18/08/2026 i manuali sono <b>pagine</b> e non più PDF: la sorgente è il Markdown in
 * {@code docs/documentazione/}, che GitHub Pages pubblica come {@code .html} con lo stesso nome. I PDF
 * restano pubblicati accanto alle pagine, rigenerati dallo stesso Markdown da
 * {@code docs/strumenti/genera-pdf.sh}, perché le versioni fino alla 1.0.61 li aprono a
 * quell'indirizzo e non devono trovare un 404 né un testo vecchio. Un nome qui va quindi cambiato
 * <b>solo</b> insieme al nome del file sorgente.
 *
 * @author luca.passelli
 */
public class DocumentiAiuto {

    /** Cartella pubblica dei manuali. Le copie da pubblicare stanno in {@code docs/documentazione/}. */
    static final String BASE = "https://lucapasselli.github.io/GiacenzeCrypto/documentazione/";

    public static final String OPZIONI_CALCOLO_RW = "opzioni-calcolo-rw.html";
    public static final String DISCLAIMER = "disclaimer.html";
    public static final String AVVERTENZE_PROBLEMI_NOTI = "avvertenze-problemi-noti.html";
    public static final String CALCOLO_PLUSVALENZE_OPZIONI = "calcolo-plusvalenze-opzioni.html";
    public static final String CLASSIFICAZIONI_MOVIMENTI = "classificazioni-movimenti.html";
    public static final String EXPORT_IMPORT_CSV = "export-import-csv.html";
    public static final String CREAZIONE_JSON_IMPORTAZIONI = "creazione-json-importazioni-personalizzate.html";

    /**
     * Che cosa scaricare da ogni exchange, quali file accessori servono e in che ordine importarli. Una sezione per
     * fornitore della finestra di importazione, con ancora {@link #AncoraFornitore(String)}: è la versione lunga del
     * tooltip {@code descrizione} delle singole estrazioni, non un doppione.
     */
    public static final String PARTICOLARITA_EXCHANGE = "particolarita-exchange.html";

    /** Guida passo per passo ai fallimenti delle piattaforme (scheda Analisi Crypto, Fallimenti piattaforme). */
    public static final String FALLIMENTI_PIATTAFORME = "fallimenti-piattaforme.html";

    /** Pulsante <i>Guida</i> delle pagine Carta Crypto.com e Fiat Wallet Crypto.com. */
    public static final String CARTA_FIAT_WALLET = "carta-fiat-wallet-cryptocom.html";

    /** La pagina «Tutte le carte»: quanto si spende, dove e con quale carta, le categorie e che cosa manca */
    public static final String TUTTE_LE_CARTE = "tutte-le-carte.html";

    /** La cornice della finestra: menu laterale, periodo, <i>Vai a</i>, salvataggio, errori, profilo e dove sono le schede di prima. */
    public static final String FINESTRA_PRINCIPALE = "finestra-principale.html";

    /** La scheda <i>Transazioni Crypto</i>: riquadri, filtri, la scheda del movimento scelto e che cosa c'è da salvare. */
    public static final String TRANSAZIONI_CRYPTO = "transazioni-crypto.html";

    /** Le pagine <i>Pulizie</i> e <i>Backup e ripristino</i> di Opzioni. */
    public static final String PULIZIE_BACKUP = "pulizie-backup.html";
    /** La pagina Normative: leggere, cercare, confrontare due versioni di un articolo e aggiornare l'archivio */
    public static final String NORMATIVE = "normative.html";

    /** La pagina <i>Token scam</i>: i token segnati, quelli sospetti e che cosa cambia togliendoli. */
    public static final String TOKEN_SCAM = "token-scam.html";

    /** Le chiavi dei servizi e chi legge ogni blockchain, pagina <i>Reti e chiavi</i> di Opzioni. */
    public static final String RETI_E_CHIAVI = "reti-e-chiavi.html";

    /** I file per Tatax e le modifiche fatte a mano, pagina <i>Esportazioni</i> di Opzioni. */
    public static final String ESPORTAZIONI = "esportazioni.html";

    /** Tema, caratteri, aggiornamenti e log, pagina <i>Aspetto e programma</i> di Opzioni. */
    public static final String ASPETTO_PROGRAMMA = "aspetto-programma.html";

    /** Le finestre che si aprono da un movimento: dettaglio, prezzo e versioni precedenti. */
    public static final String DETTAGLIO_MOVIMENTO = "dettaglio-movimento.html";

    /**
     * Il manuale della scheda Analisi Crypto, Giacenze a Data: la tabella dei token, il dettaglio movimenti, la
     * rettifica della giacenza, i confronti con blockchain ed exchange e il dialogo dei costi netti (che
     * ha anche un manuale proprio, {@link #COSTO_MEDIO_NETTO}).
     */
    public static final String GIACENZE_A_DATA = "giacenze-a-data.html";

    /**
     * La scheda <i>Verifica Saldi Negativi</i>: che cos'è un saldo negativo, da dove nasce, che cosa dicono i movimenti e come si corregge.
     */
    public static final String SALDI_NEGATIVI = "verifica-saldi-negativi.html";

    /**
     * La scheda <i>Situazione Import Crypto</i>: fin dove arrivano i movimenti di ogni wallet, che cosa vogliono dire gli stati e che cosa si
     * controlla prima di preparare una dichiarazione.
     */
    public static final String SITUAZIONE_IMPORT = "situazione-import.html";

    /** La scheda Gestione Documentale di Analisi Crypto: i documenti conservati, a che cosa servono e che cosa succede eliminandoli. */
    public static final String GESTIONE_DOCUMENTALE = "gestione-documentale.html";

    /**
     * Che cosa è il dialogo dei costi netti di Giacenze a data (pulsante <i>Costi netti</i>) e come si
     * calcolano: speso, incassato, prezzo di pareggio, profitti/perdite totali e il trattamento di ogni movimento.
     */
    public static final String COSTO_MEDIO_NETTO = "costo-medio-netto.html";

    /**
     * Il manuale del tab Dichiarazioni, ISEE: i rapporti del Quadro FC2 della DSU, i dati scritti a mano, la media
     * giornaliera dei rapporti 99 e i prezzi mancanti.
     */
    public static final String ISEE = "isee.html";

    /**
     * Come il programma tratta i derivati (perpetui e futures), funzione in bozza: classificazione, doppio effetto, conto
     * derivati, token del contratto e LIFO, quadri T/RT e W/RW. Rimanda alle sezioni dei manuali con gli esempi.
     */
    public static final String DERIVATI = "derivati.html";

    /**
     * Come il programma tratta i prestiti in cripto (collaterale, fondi, interessi, restituzione, liquidazione, rinnovo), il giro
     * di AAVE versione 3 classificato da solo e la classificazione a mano, con esempi completi.
     */
    public static final String PRESTITI = "prestiti.html";

    /**
     * I profili utente: più contribuenti nello stesso programma, cosa è di ogni profilo e cosa è in comune, creazione con
     * le preferenze copiate, apertura, backup e dichiarazioni con più profili, riservatezza.
     */
    public static final String PROFILI = "profili.html";

    /**
     * I giustificativi di spesa degli acquisti: quali movimenti si giustificano, come si collega un estratto conto a più acquisti,
     * la nota «non richiede giustificativo», il periodo coperto, il fascicolo per il controllo e l'inclusione nell'archivio delle
     * dichiarazioni.
     */
    public static final String GIUSTIFICATIVI = "giustificativi-acquisti.html";

    /**
     * I versamenti con il modello F24 delle imposte sulle cripto-attività: i cinque righi (1715, 1100, 1727, 1728, 1729), da dove
     * vengono gli importi, le soglie, le scadenze, come si scrivono i versamenti già fatti e che cosa la scheda non copre.
     */
    public static final String VERSAMENTI = "versamenti.html";

    /**
     * I riporti delle minusvalenze da cripto-attività: per quanti anni si riportano, la soglia dei 2.000 euro del 2023 e 2024, che cosa
     * serve scrivere a mano, come si propone l'uso di un anno e che cosa la scheda non copre.
     */
    public static final String RIPORTI = "riporti.html";

    /**
     * La guida ai righi, ai crediti e al modello F24: le tre imposte, debito, credito e perdita, saldo e acconti, il modello F24 e la
     * compensazione, i righi dei quadri RT, RW e RX, nove casi studio con numeri inventati e come gestirli nel programma.
     */
    public static final String GUIDA_RIGHI_F24 = "guida-righi-crediti-f24.html";

    /**
     * La scheda «Le mie dichiarazioni»: un riquadro per ogni anno con quello che manca, quello che risulta e quello che resta da
     * versare, e le domande in parole semplici.
     */
    public static final String MIE_DICHIARAZIONI = "le-mie-dichiarazioni.html";

    /** Elenco delle novità di ogni versione: pagina sola, non ha una copia in PDF */
    public static final String NOVITA_VERSIONI = "changelog.html";

    /** Tutti i documenti, per le verifiche: un nome qui e nessun file pubblicato è un collegamento rotto */
    static final String[] TUTTI = {
        OPZIONI_CALCOLO_RW, DISCLAIMER, AVVERTENZE_PROBLEMI_NOTI, CALCOLO_PLUSVALENZE_OPZIONI,
        CLASSIFICAZIONI_MOVIMENTI, EXPORT_IMPORT_CSV, CREAZIONE_JSON_IMPORTAZIONI, PARTICOLARITA_EXCHANGE,
        FALLIMENTI_PIATTAFORME, TOKEN_SCAM, RETI_E_CHIAVI, ESPORTAZIONI, ASPETTO_PROGRAMMA, PULIZIE_BACKUP, NORMATIVE, FINESTRA_PRINCIPALE, TRANSAZIONI_CRYPTO, DETTAGLIO_MOVIMENTO, TUTTE_LE_CARTE, CARTA_FIAT_WALLET, GIACENZE_A_DATA, SALDI_NEGATIVI, SITUAZIONE_IMPORT, GESTIONE_DOCUMENTALE, COSTO_MEDIO_NETTO, ISEE, DERIVATI, PRESTITI, PROFILI, GIUSTIFICATIVI, VERSAMENTI, RIPORTI, GUIDA_RIGHI_F24, MIE_DICHIARAZIONI, NOVITA_VERSIONI
    };

    private DocumentiAiuto() {
    }

    /** @return l'indirizzo pubblico del documento indicato */
    static String Url(String Documento) {
        return BASE + Documento;
    }

    /**
     * @param Ancora id di una sezione della pagina (il {@code {#id}} del Markdown), senza {@code #}
     * @return l'indirizzo pubblico del documento, posizionato sulla sezione. Un'ancora che la pagina non ha non è un
     *         errore: il browser apre la pagina dall'inizio.
     */
    static String Url(String Documento, String Ancora) {
        return Ancora == null || Ancora.isBlank() ? Url(Documento) : Url(Documento) + "#" + Ancora;
    }

    /**
     * L'ancora della sezione di {@link #PARTICOLARITA_EXCHANGE} dedicata a un fornitore della finestra di
     * importazione: lo stesso slug dei loghi ({@code "Bybit EU"} diventa {@code bybit-eu}), così una sezione nuova
     * non richiede nessuna tabella di corrispondenza nel codice. Una nota fra parentesi in coda al nome non conta:
     * le configurazioni distribuite l'hanno portata fino all'ottobre 2026 ({@code "KuCoin (utilizzabile dalla
     * versione …)"}), e una configurazione scritta dall'utente può ancora averne una.
     * @param Fornitore la voce della prima combo di {@code Importazioni_Gestione}
     * @return l'id da scrivere come {@code {#id}} sul titolo della sezione
     */
    static String AncoraFornitore(String Fornitore) {
        return LoghiImport.Slug(NomeFornitore(Fornitore));
    }

    /**
     * @param Fornitore la voce della prima combo di {@code Importazioni_Gestione}
     * @return il nome dell'exchange senza l'eventuale nota fra parentesi in coda, vedi {@link #AncoraFornitore}
     */
    static String NomeFornitore(String Fornitore) {
        return Fornitore == null ? "" : Fornitore.replaceAll("\\s*\\([^()]*\\)\\s*$", "").trim();
    }

    /**
     * Apre il documento nel browser predefinito.
     * @param Documento una delle costanti di questa classe
     */
    public static void Apri(String Documento) {
        Funzioni.ApriWeb(Url(Documento));
    }

    /**
     * Apre il documento nel browser predefinito, sulla sezione indicata.
     * @param Documento una delle costanti di questa classe
     * @param Ancora id della sezione, senza {@code #}
     */
    public static void Apri(String Documento, String Ancora) {
        Funzioni.ApriWeb(Url(Documento, Ancora));
    }
}
