/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.giacenzecrypto.giacenze_crypto;


import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.TreeMap;

/**
 *
 * @author luca.passelli
 */
/**
 * This class manages the connection to an H2 database.  It provides methods for creating tables, inserting, updating, and retrieving data.  It uses two database connections, one for general data and another for personalized data.
 */
public class DatabaseH2 {

    //Gli URL JDBC vengono risolti in CreaoCollegaDatabase() e non qui:
    //la working directory deve poter essere impostata prima della connessione
    //anche se la classe è già stata caricata (es. nei test automatici)
    static String jdbcUrl;
    static String jdbcUrl2;
    static String jdbcPrezzi;
    static String usernameH2 = "sa";
    static String passwordH2 = "";
    static Connection connection;
    static Connection connectionPersonale;
    static Connection connectionPrezzi;

    /**
     * Opzioni di connessione del database dei prezzi.
     *
     * <p>Sono una costante e non una stringa scritta sul posto perché la riapertura dopo una
     * compattazione ({@link #CompattaPrezzi(boolean)}) deve usare <b>esattamente</b> le stesse:
     * riaprire con flag diversi cambierebbe in silenzio la messa a punto scelta per il caricamento.
     * {@code AUTO_COMPACT_FILL_RATE=0} e {@code RETENTION_TIME=0} tolgono i cicli di compattazione
     * dal percorso di caricamento, ed è il motivo per cui il file va compattato a comando.
     */
    static final String OPZIONI_H2_PREZZI = ";AUTO_COMPACT_FILL_RATE=0;MAX_COMPACT_TIME=5000;RETENTION_TIME=0;CACHE_SIZE=131072";
    //C5: memorizza l'ultima eccezione di connessione, per permettere al chiamante di distinguere
    //il lock da un altro processo (H2 error code 90020) da qualsiasi altro errore (DB corrotto, disco pieno, versione H2 incompatibile...)
    private static SQLException ultimaEccezioneConnessione;
    //Nome (database, personale, prezzi) del file la cui apertura era in corso quando CreaoCollegaDatabase è
    //fallita, o null se l'errore è venuto dopo l'apertura (creazione delle tabelle): solo l'errore di apertura
    //dice quale file è danneggiato, il testo di H2 a volte non nomina il file (codice 50000)
    private static String fileInApertura;
    private static String ultimoFileInErrore;
    /** I gruppi di {@link #ConGruppi}, solo per il thread che li prova. */
    private static final ThreadLocal<Map<String, String>> GruppiInProva = new ThreadLocal<>();

    /**
     * Esegue {@code lavoro} come se questi wallet fossero in altri gruppi, senza scriverlo: come {@link #ConOpzioni}, vale solo nel thread che la chiama.
     *
     * @param gruppi wallet (campo {@code [3]}) e gruppo da provare
     */
    static <T> T ConGruppi(Map<String, String> gruppi, java.util.function.Supplier<T> lavoro) {
        Map<String, String> prima = GruppiInProva.get();
        GruppiInProva.set(gruppi);
        try {
            return lavoro.get();
        } finally {
            if (prima == null) GruppiInProva.remove();
            else GruppiInProva.set(prima);
        }
    }

    /** I gruppi in prova in questo thread, vuoto di norma. */
    static Map<String, String> GruppiInProva() {
        Map<String, String> m = GruppiInProva.get();
        return m == null ? Map.of() : m;
    }

    static Map<String, String> Mappa_Wallet_Gruppo = new TreeMap<>();//memorizzo anche qua l'associazione dei gruppi per rendere più veloce la ricerca

    /**
     * Apre (creandoli se non esistono) i tre database H2 dell'applicazione — principale, personale
     * e prezzi — usando i percorsi correnti risolti da {@link VarStatiche}, e crea/allinea tutte le
     * tabelle applicative (opzioni, wallet, gruppi wallet, cache prezzi/token, GoPlusLabs, ecc.),
     * incluse le migrazioni per i database creati con schemi precedenti. Invalida anche la cache
     * delle opzioni personali e la mappa wallet→gruppo, così un cambio di database (es. nei test)
     * riparte pulito. In caso di errore (tipicamente un lock di un'altra sessione già aperta, vedi
     * {@link #isErroreDatabaseGiaAperto()}) la {@link SQLException} viene salvata e recuperabile
     * tramite {@link #getUltimaEccezioneConnessione()}.
     *
     * @return {@code true} se la connessione e la creazione delle tabelle sono andate a buon fine
     * @see #CompattaPrezzi(boolean) per la compattazione del file, che qui non viene mai fatta
     */
    public static boolean CreaoCollegaDatabase() {
        boolean successo=false;
        //A1: se mi sto collegando a un database diverso (o ricollegando) le cache in memoria
        //della sessione precedente non sono più valide
        Pers_Opzioni_InvalidaCache();
        Mappa_Wallet_Gruppo.clear();
        ultimaEccezioneConnessione = null;
        fileInApertura = null;
        ultimoFileInErrore = null;
        try {
            jdbcUrl = VarStatiche.getDBPrincipale();
            jdbcUrl2 = VarStatiche.getDBPersonale();
            jdbcPrezzi = VarStatiche.getDBPrezzi();
            fileInApertura = RecuperoDatabase.FILE_PRINCIPALE;
            connection = DriverManager.getConnection(jdbcUrl, usernameH2, passwordH2);
            fileInApertura = RecuperoDatabase.FILE_PERSONALE;
            connectionPersonale = DriverManager.getConnection(jdbcUrl2, usernameH2, passwordH2);

            // Versione ottimizzata per bloccare i cicli in background e potenziare le prestazioni:
            fileInApertura = RecuperoDatabase.FILE_PREZZI;
            connectionPrezzi = DriverManager.getConnection(jdbcPrezzi + OPZIONI_H2_PREZZI, usernameH2, passwordH2);
            fileInApertura = null;
            //connectionPrezzi = DriverManager.getConnection(jdbcPrezzi, usernameH2, passwordH2);
            // Creazione delle tabelle se non esistono
        /*    String createTableSQL = "CREATE TABLE IF NOT EXISTS Address_Senza_Prezzo  (address_chain VARCHAR(255) PRIMARY KEY, data VARCHAR(255))";
            EseguiDDL(connection, createTableSQL);*/
        

            EseguiDDL(connectionPrezzi, "CREATE TABLE IF NOT EXISTS PrezziNew (" +
                        "timestamp BIGINT NOT NULL, " +
                        "exchange VARCHAR(100) NOT NULL, " +
                        "symbol VARCHAR(100) NOT NULL, " +
                        "rete VARCHAR(100) NOT NULL, " +
                        "address VARCHAR(255) NOT NULL, " +
                        "prezzo DOUBLE, " +
                        "PRIMARY KEY (timestamp, exchange, symbol, rete, address)" +
                        ")");
            
            //il fatto stesso di essere in questa lista fa si che il prezzo del prodotto si intenda non recuperabile
            EseguiDDL(connectionPrezzi, "CREATE TABLE IF NOT EXISTS PrezziKO (" +
                        "timestamp BIGINT NOT NULL, " +
                        "symbol VARCHAR(100) NOT NULL, " +
                        "rete VARCHAR(100) NOT NULL, " +
                        "address VARCHAR(255) NOT NULL, " +
                        "PRIMARY KEY (timestamp, symbol, rete, address)" +
                        ")");

            //Token che pochi giorni fa non avevano una pool utile (PrezziPoolDex), con l'istante della ricerca: con la data di oggi
            //non si ricercano a ogni calcolo. A parte da PrezziKO di proposito: quella vale per un istante e la legge anche il fiscale
            EseguiDDL(connectionPrezzi, "CREATE TABLE IF NOT EXISTS PoolDexSenzaPool (" +
                        "rete VARCHAR(100) NOT NULL, " +
                        "address VARCHAR(255) NOT NULL, " +
                        "cercato BIGINT NOT NULL, " +
                        "PRIMARY KEY (rete, address)" +
                        ")");

            //Prezzi giornalieri del grafico delle giacenze (PrezziGiornalieri): una quotazione per moneta e giorno UTC.
            //Tabella a parte di proposito: in PrezziNew un'apertura giornaliera diventerebbe la quotazione piu'
            //vicina di qualche valorizzazione fiscale. Nessun calcolo la legge. "moneta" e' il simbolo per le monete
            //prezzate dagli exchange, "rete:address" per i token prezzati da DefiLlama.
            EseguiDDL(connectionPrezzi, "CREATE TABLE IF NOT EXISTS PrezziGiornalieri (" +
                        "moneta VARCHAR(300) NOT NULL, " +
                        "giorno BIGINT NOT NULL, " +
                        "prezzo DOUBLE NOT NULL, " +
                        "fonte VARCHAR(100) NOT NULL, " +
                        "PRIMARY KEY (moneta, giorno)" +
                        ")");

            //Giorni (yyyyMMdd, fuso Europe/Rome) per cui le quotazioni dei 7 exchange CCXT sono
            //gia' state scaricate per intero: marcatore persistente usato da Prezzi.CambioXXXEUR
            //per non rilanciare Node a ogni richiesta. Il giorno corrente non viene mai scritto.
            EseguiDDL(connectionPrezzi, "CREATE TABLE IF NOT EXISTS PrezziGiorniCCXT (" +
                        "symbol VARCHAR(100) NOT NULL, " +
                        "giorno INT NOT NULL, " +
                        "PRIMARY KEY (symbol, giorno)" +
                        ")");

            //Marcatore per ORA e PER EXCHANGE: sostituisce PrezziGiorniCCXT, che resta sul disco come
            //storico ma non viene piu' letto (la sua chiave non ha l'exchange, quindi "giornata fatta"
            //significava "fatta per tutti e otto" e impediva di tornare a chiedere il singolo exchange
            //che serviva davvero).
            //`ora` e' un intero yyyyMMddHH, fuso Europe/Rome, come `giorno` e' yyyyMMdd.
            //UNA RIGA SIGNIFICA "CHIESTO", NON "RIUSCITO": che i dati esistano lo dice PrezziNew. Si
            //scrive solo quando l'exchange ha RISPOSTO (anche senza dati); mai quando la chiamata e'
            //fallita, altrimenti un blip di rete congelerebbe quel buco per sempre.
            EseguiDDL(connectionPrezzi, "CREATE TABLE IF NOT EXISTS PrezziOraCCXT (" +
                        "symbol VARCHAR(100) NOT NULL, " +
                        "ora BIGINT NOT NULL, " +
                        "exchange VARCHAR(100) NOT NULL, " +
                        "PRIMARY KEY (symbol, ora, exchange)" +
                        ")");
            
            //Mark price dei contratti derivati (OKX, Bybit) a un minuto, per il non realizzato delle posizioni aperte al 31/12 nel quadro W/RW
            //(MarkPriceDerivati). Solo cache di una lettura riuscita: il prezzo e' una stringa per non perdere cifre. Non e' un prezzo di
            //PrezziNew e nessun'altra valorizzazione lo legge.
            EseguiDDL(connectionPrezzi, "CREATE TABLE IF NOT EXISTS PrezziMarkDerivati (" +
                        "piattaforma VARCHAR(30) NOT NULL, " +
                        "simbolo VARCHAR(100) NOT NULL, " +
                        "minuto BIGINT NOT NULL, " +
                        "prezzo VARCHAR(40) NOT NULL, " +
                        "PRIMARY KEY (piattaforma, simbolo, minuto)" +
                        ")");

            //Prezzi personalizzati (inseriti a mano dall'utente). A differenza della cache in
            //prezzi.mv.db, qui `gruppo` sta in una colonna sua invece di essere incollato dentro
            //`exchange` come "Personalizzato (TUTTI)": la colonna serve alla preferenza prezzi per
            //gruppo wallet, e tenerla separata evita che il lettore debba cercare per sottostringa.
            //Oggi vale sempre 'TUTTI' (nessuna preferenza), vedi Funzioni.getGruppoWalletXPrezzi.
            EseguiDDL(connectionPersonale, "CREATE TABLE IF NOT EXISTS PrezziNew (" +
                        "timestamp BIGINT NOT NULL, " +
                        "exchange VARCHAR(100) NOT NULL, " +
                        "symbol VARCHAR(100) NOT NULL, " +
                        "rete VARCHAR(100) NOT NULL, " +
                        "address VARCHAR(255) NOT NULL, " +
                        "gruppo VARCHAR(255) DEFAULT 'TUTTI' NOT NULL, " +
                        "prezzo DOUBLE, " +
                        "PRIMARY KEY (timestamp, exchange, symbol, rete, address, gruppo)" +
                        ")");
            //Migrazione per i database creati prima della colonna `gruppo`. Gira una volta sola:
            //la guardia è l'assenza della colonna, quindi il cambio di chiave primaria non si ripete.
            //Qui NON si può lasciar cadere la tabella come per MOVIMENTI_STORICO: contiene i prezzi
            //di fine anno inseriti a mano dall'utente, cioè il dato su cui si regge il quadro RW.
            //L'ordine dei passi non è arbitrario: H2 pretende che le colonne di chiave siano NOT NULL
            //(errore 90023), e ADD COLUMN ... DEFAULT crea una colonna nullable, quindi il SET NOT NULL
            //deve stare dopo il riempimento e prima della nuova chiave.
            try (Statement stPrezziPers = connectionPersonale.createStatement()) {
                if (TabellaSenzaColonna(stPrezziPers, "PREZZINEW", "GRUPPO")) {
                    stPrezziPers.execute("ALTER TABLE PrezziNew ADD COLUMN IF NOT EXISTS gruppo VARCHAR(255) DEFAULT 'TUTTI'");
                    stPrezziPers.execute("UPDATE PrezziNew SET gruppo = 'TUTTI' WHERE gruppo IS NULL");
                    //Spacchetta il composito storico "Fonte (Gruppo)" nelle due colonne. Le righe che
                    //non hanno la parentesi (fonti normali) restano com'erano, col gruppo di default.
                    stPrezziPers.execute("UPDATE PrezziNew SET "
                            + "gruppo = TRIM(REGEXP_REPLACE(exchange, '^.*\\((.*)\\)$', '$1')), "
                            + "exchange = TRIM(REGEXP_REPLACE(exchange, '^(.*?)\\s*\\(.*\\)$', '$1')) "
                            + "WHERE exchange LIKE '%(%)'");
                    stPrezziPers.execute("ALTER TABLE PrezziNew ALTER COLUMN gruppo SET NOT NULL");
                    stPrezziPers.execute("ALTER TABLE PrezziNew DROP PRIMARY KEY");
                    stPrezziPers.execute("ALTER TABLE PrezziNew ADD PRIMARY KEY (timestamp, exchange, symbol, rete, address, gruppo)");
                    LoggerGC.logInfo("PrezziNew (personale): gruppo separato dalla fonte, chiave primaria aggiornata");
                }
            }
        
            String createTableSQL = "CREATE TABLE IF NOT EXISTS Prezzo_ora_Address_Chain  (ora_address_chain VARCHAR(255) PRIMARY KEY, prezzo VARCHAR(255))";
            EseguiDDL(connection, createTableSQL);
            EseguiDDL(connectionPersonale, createTableSQL);

         /*   createTableSQL = "CREATE TABLE IF NOT EXISTS USDTEUR  (data VARCHAR(255) PRIMARY KEY, prezzo VARCHAR(255))";
            EseguiDDL(connection, createTableSQL);*/
            
            createTableSQL = "CREATE TABLE IF NOT EXISTS XXXEUR  (dataSimbolo VARCHAR(255) PRIMARY KEY, prezzo VARCHAR(255))";
            EseguiDDL(connection, createTableSQL);
            EseguiDDL(connectionPersonale, createTableSQL);
            
             
            createTableSQL = "CREATE TABLE IF NOT EXISTS GESTITIBINANCE  (Coppia VARCHAR(255) PRIMARY KEY)";
            EseguiDDL(connection, createTableSQL);
            
            createTableSQL = "CREATE TABLE IF NOT EXISTS GESTITICOINBASE  (Simbolo VARCHAR(255) PRIMARY KEY)";
            EseguiDDL(connection, createTableSQL);
            
            createTableSQL = "CREATE TABLE IF NOT EXISTS GESTITICOINGECKO  (Address_Chain VARCHAR(255) PRIMARY KEY, Simbolo VARCHAR(255), Nome VARCHAR (255))";
            EseguiDDL(connection, createTableSQL);
            
            createTableSQL = "CREATE TABLE IF NOT EXISTS TOKENSOLANA  (Address VARCHAR(255) PRIMARY KEY, Simbolo VARCHAR(255), Nome VARCHAR (255), Tipo VARCHAR (255))";
            EseguiDDL(connection, createTableSQL);
            
            createTableSQL = "CREATE TABLE IF NOT EXISTS GESTITICRYPTOHISTORY  (Symbol VARCHAR(255) PRIMARY KEY, Nome VARCHAR(255))";
            EseguiDDL(connection, createTableSQL);

            //Mappa simbolo -> id di CoinMarketCap con TUTTE le monete di un simbolo (gli omonimi), non piu' una
            //sola: fra omonimi si sceglie alla data, per volume (Prezzi.RecuperaPrezziDaCoinMarketCap). La
            //vecchia tabella (Symbol chiave) e' solo una cache giornaliera: la si butta e la si riscarica.
            try (Statement stCmc = connection.createStatement()) {
                if (TabellaSenzaColonna(stCmc, "GESTITICOINMARKETCAP", "NOME")) {
                    stCmc.execute("DROP TABLE GESTITICOINMARKETCAP");
                    stCmc.execute("DELETE FROM OPZIONI WHERE Opzione = 'Data_Lista_CoinMarketCap'");
                }
            } catch (SQLException ex) {
                LoggerGC.ScriviErrore(ex);
            }
            createTableSQL = "CREATE TABLE IF NOT EXISTS GESTITICOINMARKETCAP " + SCHEMA_GESTITICOINMARKETCAP;
            EseguiDDL(connection, createTableSQL);
                       
            createTableSQL = "CREATE TABLE IF NOT EXISTS OPZIONI (Opzione VARCHAR(255) PRIMARY KEY, Valore VARCHAR(1000))";
            EseguiDDL(connection, createTableSQL);
            aggiornaDimensioneColonnaValoreH2Opzioni(connection);

            createTableSQL = "CREATE TABLE IF NOT EXISTS PROVIDERDEFI (Rete VARCHAR(20) PRIMARY KEY, Provider VARCHAR(50), UrlCustom VARCHAR(500))";
            EseguiDDL(connection, createTableSQL);
            ProviderDefi_MigraGnosisSuBlockscout();
            ProviderDefi_MigraBaseSuNodoPubblico();

            createTableSQL = "CREATE TABLE IF NOT EXISTS GIACENZEBLOCKCHAIN (Wallet_Blocco VARCHAR(255) PRIMARY KEY, Valore VARCHAR(255))";
            EseguiDDL(connectionPersonale, createTableSQL);
            
            createTableSQL = "CREATE TABLE IF NOT EXISTS WALLETS (Wallet_Rete VARCHAR(255) PRIMARY KEY, Wallet VARCHAR(255), Rete VARCHAR(255))";
            EseguiDDL(connectionPersonale, createTableSQL);
            //Colonna aggiunta dopo: "SI" = il wallet non si scarica con "Scarica nuovi movimenti da tutti" (Gestione Portafogli),
            //solo selezionandolo. Il MERGE di Pers_Wallets_Scrivi non la nomina, quindi la lascia com'è
            EseguiDDL(connectionPersonale, "ALTER TABLE WALLETS ADD COLUMN IF NOT EXISTS EsclusoDaTutti VARCHAR(3) DEFAULT 'NO'");

            //Indirizzi dei wallet BTC multi-indirizzo: il wallet sta in WALLETS con un nome al posto
            //dell'indirizzo, qui ci sono gli indirizzi che lo compongono (vedi WalletBtcMultiIndirizzo)
            createTableSQL = "CREATE TABLE IF NOT EXISTS WALLET_BTC_INDIRIZZI (Wallet VARCHAR(255), Indirizzo VARCHAR(255), PRIMARY KEY (Wallet, Indirizzo))";
            EseguiDDL(connectionPersonale, createTableSQL);

            //Questa tabella è stata creata principalmente per gestire i token di binance che vengono usati nei trades
            //Serve per poter aggiungere manualmente una lista di tokens di cui verranno richiesti i trades
            createTableSQL = "CREATE TABLE IF NOT EXISTS EXCHANGETOKENS (Exchange_Token VARCHAR(255) PRIMARY KEY, Exchange VARCHAR(255), Token VARCHAR(255))";
            EseguiDDL(connectionPersonale, createTableSQL);
            
            createTableSQL = "CREATE TABLE IF NOT EXISTS RINOMINATOKEN (address_chain VARCHAR(255) PRIMARY KEY, VecchioNome VARCHAR(255), NuovoNome VARCHAR(255))";
            EseguiDDL(connection, createTableSQL);

            //Cache delle risposte dell'API token_security di GoPlusLabs, per non dover reinterrogare le API per un token già verificato
            createTableSQL = "CREATE TABLE IF NOT EXISTS GOPLUSSECURITY (address_chain VARCHAR(255) PRIMARY KEY, Rete VARCHAR(50), Address VARCHAR(255), "
                    + "is_honeypot VARCHAR(5), is_blacklisted VARCHAR(5), cannot_sell_all VARCHAR(5), is_true_token VARCHAR(5), "
                    + "is_airdrop_scam VARCHAR(5), trust_list VARCHAR(5), sell_tax VARCHAR(20), mintable VARCHAR(5), "
                    + "freezable VARCHAR(5), closable VARCHAR(5), balance_mutable_authority VARCHAR(5), trusted_token VARCHAR(5), "
                    + "fake_token VARCHAR(5), holder_count VARCHAR(20), dex_count VARCHAR(10), is_open_source VARCHAR(5), "
                    + "TimestampVerifica BIGINT)";
            EseguiDDL(connection, createTableSQL);
            //Migrazione: aggiunge le colonne dei nuovi campi (rilevazione SPAM) ai database creati prima della loro introduzione
            try (Statement stmtGoPlus = connection.createStatement()) {
                stmtGoPlus.execute("ALTER TABLE GOPLUSSECURITY ADD COLUMN IF NOT EXISTS fake_token VARCHAR(5)");
                stmtGoPlus.execute("ALTER TABLE GOPLUSSECURITY ADD COLUMN IF NOT EXISTS holder_count VARCHAR(20)");
                stmtGoPlus.execute("ALTER TABLE GOPLUSSECURITY ADD COLUMN IF NOT EXISTS dex_count VARCHAR(10)");
                stmtGoPlus.execute("ALTER TABLE GOPLUSSECURITY ADD COLUMN IF NOT EXISTS is_open_source VARCHAR(5)");
            }

            //Cache del testo estratto dai documenti di Normativa/ (PDF/XML/Markdown), per la ricerca a testo
            //libero del tab "Normative". Sta nel database principale e non in quello personale perché è una
            //cache ricostruibile in ogni momento dai file stessi, non dato dell'utente - come GESTITICOINGECKO
            //e le altre tabelle di questo blocco. Chiave di validità: lo sha256 di fonti.csv (Percorso è il
            //path relativo sotto Normativa/); uno sha diverso da quello salvato dice che il file è cambiato
            //(es. dopo un aggiornamento da GitHub) e il testo va ri-estratto.
            createTableSQL = "CREATE TABLE IF NOT EXISTS NORMATIVA_TESTO (Percorso VARCHAR(500) PRIMARY KEY, "
                    + "Sha256 VARCHAR(64), Testo CLOB)";
            EseguiDDL(connection, createTableSQL);

            //Nell'edizione Store la tabella non viene nemmeno creata: quella build non scarica i movimenti
            //dai conti exchange e non ha quindi nessuna credenziale da conservare. "Non ci sono chiavi API"
            //e "la tabella c'è ma è vuota" non sono la stessa affermazione, ed è la prima che va sostenuta
            //davanti alla policy 10.8.3. Nessun accesso resta scoperto: gli unici lettori della tabella
            //sono in GUI_ExchangeAPI, che in quella edizione non è raggiungibile.
            if (!VarStatiche.EdizioneStore()) {
                createTableSQL = "CREATE TABLE IF NOT EXISTS EXCHANGEAPI (Nome VARCHAR(255) PRIMARY KEY, Exchange VARCHAR(255), Chiave VARCHAR(255), Segreto VARCHAR(255),Opzionale VARCHAR(255))";
                EseguiDDL(connectionPersonale, createTableSQL);
            }

            //Registro dei documenti di origine dei movimenti: le copie dei file importati stanno compresse in
            //DocumentiFonte/ e il campo [41] di ogni movimento contiene l'Id della riga di questa tabella.
            //Sta nel database personale perché è dato dell'utente, non registro né cache. Hash è l'impronta
            //SHA-256 del contenuto ORIGINALE (non del .gz), ed è ciò che riconosce il reimport dello stesso file.
            createTableSQL = "CREATE TABLE IF NOT EXISTS DOCUMENTIFONTE ("
                    + "Id INT PRIMARY KEY, "
                    + "PercorsoRelativo VARCHAR(500) NOT NULL, "
                    + "NomeOriginale VARCHAR(255), "
                    + "Tipo VARCHAR(20), "
                    + "Origine VARCHAR(255), "
                    + "DataImport BIGINT, "
                    + "Hash VARCHAR(64), "
                    + "Movimenti INT DEFAULT 0)";
            EseguiDDL(connectionPersonale, createTableSQL);
            try (Statement stmtDoc = connectionPersonale.createStatement()) {
                stmtDoc.execute("CREATE INDEX IF NOT EXISTS IDX_DOCUMENTIFONTE_HASH ON DOCUMENTIFONTE (Hash)");
                //Giustificativi di spesa (16/12/2026): periodo coperto dal documento (yyyy-MM-dd) e descrizione libera.
                //Vuoti per tutti i documenti di importazione. Il backup riassocia le colonne per nome.
                stmtDoc.execute("ALTER TABLE DOCUMENTIFONTE ADD COLUMN IF NOT EXISTS PeriodoDal VARCHAR(10) DEFAULT ''");
                stmtDoc.execute("ALTER TABLE DOCUMENTIFONTE ADD COLUMN IF NOT EXISTS PeriodoAl VARCHAR(10) DEFAULT ''");
                stmtDoc.execute("ALTER TABLE DOCUMENTIFONTE ADD COLUMN IF NOT EXISTS Descrizione VARCHAR(500) DEFAULT ''");
                //Copertura per rapporto (18/12/2026): il rapporto bancario a cui appartiene un estratto conto, scritto dall'utente.
                //Vuoto per tutti i documenti esistenti. Il backup riassocia le colonne per nome.
                stmtDoc.execute("ALTER TABLE DOCUMENTIFONTE ADD COLUMN IF NOT EXISTS Rapporto VARCHAR(100) DEFAULT ''");
            }

            //Registro dei record grezzi che un'importazione ha scartato perche' sconosciuti (es. un codice
            //type OKX non ancora mappato), e dei documenti gia' riletti alla loro ricerca: vedi ScartiImport.
            //Stato: ATTESA (scartato, da riproporre quando le mappe lo riconosceranno), IGNORATO (l'utente
            //ha detto di non recuperarlo). Chiave e' l'identita' del record grezzo, es. "Funding:<billId>".
            createTableSQL = "CREATE TABLE IF NOT EXISTS SCARTI_IMPORT ("
                    + "Origine VARCHAR(40) NOT NULL, "
                    + "Chiave VARCHAR(200) NOT NULL, "
                    + "IdDocumento INT, "
                    + "Causale VARCHAR(255), "
                    + "DataMovimento VARCHAR(19), "
                    + "Stato VARCHAR(12), "
                    + "PRIMARY KEY (Origine, Chiave))";
            EseguiDDL(connectionPersonale, createTableSQL);
            createTableSQL = "CREATE TABLE IF NOT EXISTS SCARTI_ANALISI ("
                    + "IdDocumento INT PRIMARY KEY, "
                    + "Impronta VARCHAR(64))";
            EseguiDDL(connectionPersonale, createTableSQL);

            //Storico delle modifiche ai movimenti: una riga per ogni modifica manuale che ricalcola l'ID
            //(GUI_ModificaMovimento CASO A2), per ogni traslazione oraria e per ogni modifica in place.
            //RigaOriginale è la riga com'era PRIMA, serializzata come nel file movimenti.crypto.db.
            //
            //DUE CHIAVI DIVERSE, DI PROPOSITO:
            // - Lignaggio (campo [42] del movimento) è la chiave di LETTURA e di CANCELLAZIONE: tutte le
            //   versioni di uno stesso movimento la condividono, anche quando l'ID cambia a ogni modifica.
            //   È il motivo per cui l'indice sta lì e non sull'ID;
            // - (IdMovimentoNuovo, DataModifica) resta l'IDENTITÀ della singola riga, ed è la chiave
            //   dichiarata a Backup_Compatibilita. Il Lignaggio NON è unico per riga e non può servire a
            //   quello scopo: separando un movimento le due gambe ereditano lo stesso lignaggio, e
            //   traslandole nella stessa selezione si ottengono due righe con lignaggio e millisecondo
            //   identici, che il ripristino del backup collasserebbe in una sola.
            //
            //Transitorio (2026-09-16): la prima versione della tabella era chiavata sull'ID del movimento
            //e non aveva la colonna Lignaggio. Nessun archivio utente contiene storico (la funzione non è
            //mai stata pubblicata), quindi invece di una migrazione si lascia cadere la tabella vecchia.
            //CREATE TABLE IF NOT EXISTS su una tabella già esistente non fa nulla e non fallisce: senza
            //questo passaggio ogni INSERT fallirebbe a runtime finendo solo nel log.
            try (Statement stmtVecchia = connectionPersonale.createStatement()) {
                if (TabellaSenzaColonna(stmtVecchia, "MOVIMENTI_STORICO", "LIGNAGGIO")) {
                    stmtVecchia.execute("DROP TABLE MOVIMENTI_STORICO");
                    LoggerGC.logInfo("MOVIMENTI_STORICO: schema precedente rimosso, la tabella viene ricreata con il lignaggio");
                }
            }
            createTableSQL = "CREATE TABLE IF NOT EXISTS MOVIMENTI_STORICO ("
                    + "Lignaggio VARCHAR(64) NOT NULL, "
                    + "DataModifica BIGINT NOT NULL, "
                    + "IdMovimentoNuovo VARCHAR(255) NOT NULL, "
                    + "IdMovimentoVecchio VARCHAR(255), "
                    + "RigaOriginale VARCHAR(8000), "
                    + "Operazione VARCHAR(50))";
            EseguiDDL(connectionPersonale, createTableSQL);
            try (Statement stmtStorico = connectionPersonale.createStatement()) {
                stmtStorico.execute("CREATE INDEX IF NOT EXISTS IDX_MOVSTORICO_LIGNAGGIO ON MOVIMENTI_STORICO (Lignaggio)");
                //Controllo rumoroso: se la colonna non c'è, lo storico non funziona e deve dirlo qui,
                //invece di lasciarlo scoprire a una serie di INSERT falliti in silenzio nel log
                if (TabellaSenzaColonna(stmtStorico, "MOVIMENTI_STORICO", "LIGNAGGIO")) {
                    LoggerGC.logInfo("ATTENZIONE: MOVIMENTI_STORICO non ha la colonna Lignaggio, lo storico delle modifiche non sarà registrato");
                }
            }

            //Tabella che associa i Wallet ad un Gruppo per poter poi gestire correttamente i quadri RW
            createTableSQL = "CREATE TABLE IF NOT EXISTS WALLETGRUPPO  (Wallet VARCHAR(255) PRIMARY KEY, Gruppo VARCHAR(255))";
            EseguiDDL(connectionPersonale, createTableSQL);
            
            //Tabella Gruppi Wallet Fatta così NomeGruppoOriginale,Alias,PagaBollo(Valorizzato S o N)
            //NomeGruppoOriginale è il Campo Univoco e sarà Wallet 01, Wallet 02, Wallet 03 etc....
            createTableSQL = "CREATE TABLE IF NOT EXISTS GRUPPO_ALIAS  (Gruppo VARCHAR(255) PRIMARY KEY, Alias VARCHAR(255), PagaBollo VARCHAR(25))";
            EseguiDDL(connectionPersonale, createTableSQL);
            //Provenienza (2026-09-08): va aggiunta PRIMA della prima Pers_GruppoAlias_Leggi qui sotto,
            //altrimenti la SELECT con la colonna Origine fallisce sui DB creati prima di questa feature.
            try (Statement stAlias = connectionPersonale.createStatement()) {
                stAlias.execute("ALTER TABLE GRUPPO_ALIAS ADD COLUMN IF NOT EXISTS Origine VARCHAR(10)");
            }
            if (Pers_GruppoAlias_Leggi("Wallet 01")[0] == null) {
                for (int i = 1; i < 41; i++) {
                    String gruppo;
                    if (i < 10) {
                        gruppo = "Wallet 0" + i;
                    } else {
                        gruppo = "Wallet " + i;
                    }
                    Pers_GruppoAlias_Scrivi(gruppo, gruppo, false);
                }
            } else if (Pers_GruppoAlias_Leggi("Wallet 21")[0] == null){
                // Migrazione per installazioni esistenti: aggiunge i gruppi 21-40 se mancanti
                for (int i = 21; i < 41; i++) {
                    String gruppo = "Wallet " + i;
                    if (Pers_GruppoAlias_Leggi(gruppo)[0] == null) {
                        Pers_GruppoAlias_Scrivi(gruppo, gruppo, false);
                    }
                }
            }
            // Wallet 99 – alias fisso "Wallet da Classificare", sempre garantito
            if (Pers_GruppoAlias_Leggi("Wallet 99")[0] == null) {
                Pers_GruppoAlias_Scrivi("Wallet 99", "Wallet da Classificare", false);
            }
            
            createTableSQL = "CREATE TABLE IF NOT EXISTS EMONEY  (Moneta VARCHAR(255) PRIMARY KEY, Data VARCHAR(255))";
            EseguiDDL(connectionPersonale, createTableSQL);
            //Colonna aggiunta dopo: "SI" = il token va riconosciuto solo con la capitalizzazione
            //identica; qualunque altro valore (compreso NULL sui DB creati prima) = confronto
            //case-insensitive, che e' il default. CREATE TABLE IF NOT EXISTS non tocca le tabelle
            //gia' esistenti, quindi serve l'ALTER esplicito (idempotente).
            EseguiDDL(connectionPersonale, "ALTER TABLE EMONEY ADD COLUMN IF NOT EXISTS CaseSensitive VARCHAR(3) DEFAULT 'NO'");

            createTableSQL = "CREATE TABLE IF NOT EXISTS OPZIONI (Opzione VARCHAR(255) PRIMARY KEY, Valore VARCHAR(255))";
            EseguiDDL(connectionPersonale, createTableSQL);

            //Categorie delle spese con carta scelte dall'utente (scheda Carte, Principale_CarteCategorie): esercente o "movimento:<ID>" -> categoria.
            //Informative: nessun calcolo le legge
            EseguiDDL(connectionPersonale, "CREATE TABLE IF NOT EXISTS CARTE_CATEGORIE (Chiave VARCHAR(1000) PRIMARY KEY, Categoria VARCHAR(255))");
            //Token LP/vault segnati a mano come di pool o no (sezione Pool di liquidita', TokenPool): chiave RETE|indirizzo o simbolo:SIMBOLO.
            //Informativi: nessun calcolo fiscale li legge
            EseguiDDL(connectionPersonale, "CREATE TABLE IF NOT EXISTS TOKEN_POOL (Chiave VARCHAR(1000) PRIMARY KEY, Scelta VARCHAR(3), Simbolo VARCHAR(255))");
            //Fino a quando sono stati letti i wallet scaricati da API e blockchain, e quelli segnati "Non aspetto altri movimenti" (scheda
            //Situazione Import Crypto, ScarichiWallet). Informativa: nessun calcolo la legge
            EseguiDDL(connectionPersonale, "CREATE TABLE IF NOT EXISTS SITUAZIONE_IMPORT (Wallet VARCHAR(1000) PRIMARY KEY, LettoIl BIGINT, UltimoMovimento VARCHAR(14), NonAspetto VARCHAR(3))");
            aggiornaDimensioneColonnaValoreH2Opzioni(connectionPersonale);

            //Procedure di fallimento delle piattaforme e loro tranche (2026-10-28, FallimentiPiattaforme)
            FallimentiPiattaforme.CreaTabelle(connectionPersonale);

            //--- Quadro RW : periodi di detenzione dei gruppi wallet (2026-08-30, rifatta il 2026-09-09) ---
            //UNA sola tabella di dati dell'utente (gruppo GRUPPI_WALLET nel backup). Fino al 2026-09-08
            //erano quattro : GRUPPO_PERIODO_RW più EXCHANGE_ANAGRAFICA / EXCHANGE_PERIODO (i dati fiscali
            //dell'exchange) e GRUPPO_RIFERIMENTO_ESTERO (il collegamento gruppo→exchange). I dati fiscali
            //(Stato estero, identificativo, note, fonte) sono ora colonne del periodo FIAT del gruppo :
            //un cambio di Stato estero è un periodo in più, esattamente come un cambio di regime del bollo.
            //Le tre tabelle vengono eliminate : erano state introdotte pochi giorni prima e nessuna
            //release le ha mai distribuite, quindi non c'è nulla da convertire.
            EseguiDDL(connectionPersonale, "DROP TABLE IF EXISTS EXCHANGE_PERIODO");
            EseguiDDL(connectionPersonale, "DROP TABLE IF EXISTS EXCHANGE_ANAGRAFICA");
            EseguiDDL(connectionPersonale, "DROP TABLE IF EXISTS GRUPPO_RIFERIMENTO_ESTERO");

            //Periodi di detenzione per gruppo wallet, distinti per rigo CRYPTO e rigo FIAT. Chiave
            //sintetica a colonna singola (idioma WALLET_RETE / EXCHANGE_TOKEN : U_ScriviRecord accetta una
            //sola primaryKeyColumn). Gruppo / TipoRigo / Progressivo restano anche come colonne interrogabili.
            //I campi fiscali (StatoEstero/IdentificativoFiscale/NoteFiscali/FonteFiscale) valgono SOLO sui
            //righi FIAT ; IdentificativoISEE è storico : dal 2026-11-05 i dati del rapporto ISEE stanno in
            //ISEE_RAPPORTI e RapportiISEE.MigraIdentificativiPeriodi sposta lì il valore e svuota la colonna.
            createTableSQL = "CREATE TABLE IF NOT EXISTS GRUPPO_PERIODO_RW ("
                    + "Gruppo_Tipo_Prog VARCHAR(300) PRIMARY KEY, "
                    + "Gruppo VARCHAR(255), "
                    + "TipoRigo VARCHAR(10), "
                    + "Progressivo INT, "
                    + "DataInizio VARCHAR(20), "
                    + "DataFine VARCHAR(20), "
                    + "ValoreInizialeManuale VARCHAR(40), "
                    + "NotaValoreIniziale VARCHAR(1000), "
                    + "ValoreFinaleManuale VARCHAR(40), "
                    + "NotaValoreFinale VARCHAR(1000), "
                    + "ModalitaCalcoloIniziale VARCHAR(30), "
                    + "ModalitaCalcoloFinale VARCHAR(30), "
                    + "PagaBolloPeriodo VARCHAR(2))";
            EseguiDDL(connectionPersonale, createTableSQL);
            //Migrazione: "SI"/"NO" del bollo per singolo periodo, aggiunto dopo la Fase 1 (i DB creati
            //allora hanno la tabella senza questa colonna).
            try (Statement stmtPeriodo = connectionPersonale.createStatement()) {
                stmtPeriodo.execute("ALTER TABLE GRUPPO_PERIODO_RW ADD COLUMN IF NOT EXISTS PagaBolloPeriodo VARCHAR(2)");
            }

            //Provenienza delle righe RW (2026-09-08): Origine = SISTEMA (seminata da RW_Predefiniti.json e
            //mai piu' toccata) / UTENTE (creata o modificata a mano). NULL sui DB pre-esistenti = trattato
            //come UTENTE dal reconcile (conservativo). ChiaveDefault = identita' stabile della riga di
            //default fra un aggiornamento del JSON e l'altro. Vedi DatiPredefinitiRW / Pers_RW_SeminaERiconcilia.
            //Dati fiscali del rigo FIAT (2026-09-09) : arrivavano da EXCHANGE_PERIODO, ora stanno qui.
            try (Statement st = connectionPersonale.createStatement()) {
                // GRUPPO_ALIAS.Origine è già aggiunta sopra (serve prima del seed dei Wallet 01..40)
                st.execute("ALTER TABLE GRUPPO_PERIODO_RW ADD COLUMN IF NOT EXISTS Origine VARCHAR(10)");
                st.execute("ALTER TABLE GRUPPO_PERIODO_RW ADD COLUMN IF NOT EXISTS ChiaveDefault VARCHAR(64)");
                st.execute("ALTER TABLE GRUPPO_PERIODO_RW ADD COLUMN IF NOT EXISTS StatoEstero VARCHAR(3)");
                st.execute("ALTER TABLE GRUPPO_PERIODO_RW ADD COLUMN IF NOT EXISTS IdentificativoFiscale VARCHAR(255)");
                st.execute("ALTER TABLE GRUPPO_PERIODO_RW ADD COLUMN IF NOT EXISTS NoteFiscali VARCHAR(1000)");
                st.execute("ALTER TABLE GRUPPO_PERIODO_RW ADD COLUMN IF NOT EXISTS FonteFiscale VARCHAR(500)");
                st.execute("ALTER TABLE GRUPPO_PERIODO_RW ADD COLUMN IF NOT EXISTS IdentificativoISEE VARCHAR(255)");
                // EContoCorrente (2026-09-10) : "SI"/"NO" sul rigo FIAT = l'intermediario estero e' una
                // banca e il conto in valuta e' un vero conto corrente estero (codice individuazione bene 1,
                // IVAFE in misura fissa 34,20 €). Calcolo in Calcoli_RW_Fiat.applicaContoCorrente.
                st.execute("ALTER TABLE GRUPPO_PERIODO_RW ADD COLUMN IF NOT EXISTS EContoCorrente VARCHAR(2)");
            }

            //I dati predefiniti (gruppi Wallet 101..114 e i loro periodi di detenzione, righi FIAT con i
            //dati fiscali degli exchange compresi) vivono in config/importmappe/RW_Predefiniti.json e si
            //riversano qui toccando SOLO le righe Origine=SISTEMA.
            Principale_GruppiWalletRW.Pers_RW_SeminaERiconcilia();
            PrezziPersonalizzati_MigraSymbolMaiuscolo();
            PrezziPersonalizzati_MigraSymbolSenzaSpazi();

            //Dati dei rapporti ISEE scritti dall'utente (2026-11-05, RapportiISEE). L'identificativo ISEE che
            //stava sul periodo FIAT si sposta qui a ogni apertura (anche dopo il ripristino di un backup
            //vecchio): una migrazione che non riesce non deve impedire di aprire il database.
            RapportiISEE.CreaTabella(connectionPersonale);
            //Versamenti con il modello F24 e importi dichiarati della scheda "Versamenti" di Dichiarazioni (17/12/2026)
            VersamentiF24.CreaTabelle(connectionPersonale);
            //Minusvalenze da riportare e loro utilizzi della scheda "Riporti" di Dichiarazioni (18/12/2026)
            RiportiFiscali.CreaTabelle(connectionPersonale);
            try {
                RapportiISEE.MigraIdentificativiPeriodi();
            } catch (RuntimeException ex) {
                LoggerGC.ScriviErrore(ex);
            }

            successo=true;
            

            //DROP TABLE IF EXISTS " + tableName;
            /*  String insertSQL = "INSERT INTO AddressSenzaPrezzo (address_chain, data) VALUES (?, ?)";
            preparedStatement = connection.prepareStatement(insertSQL);
                preparedStatement.setString(1, "Mario");
                preparedStatement.setString(2, "Pippo");
                preparedStatement.executeUpdate();*/
        } catch (SQLException ex) {
            ultimaEccezioneConnessione = ex;
            ultimoFileInErrore = fileInApertura;
            fileInApertura = null;
            LoggerGC.ScriviErrore(ex);

        }
        return successo;
    }

    /**
     * @return {@code true} se l'ultimo fallimento di {@link #CreaoCollegaDatabase()} è dovuto a un
     * lock di un'altra sessione già aperta (H2 error code 90020 = {@code DATABASE_ALREADY_OPEN_1});
     * {@code false} per qualsiasi altro errore (DB corrotto, disco pieno, versione H2 incompatibile...)
     * o se non c'è stato nessun errore
     */
    public static boolean isErroreDatabaseGiaAperto() {
        return ultimaEccezioneConnessione != null && ultimaEccezioneConnessione.getErrorCode() == 90020;
    }

    /**
     * @return l'ultima {@link SQLException} verificatasi in {@link #CreaoCollegaDatabase()}, o {@code null} se l'ultima connessione è riuscita
     */
    public static SQLException getUltimaEccezioneConnessione() {
        return ultimaEccezioneConnessione;
    }

    /**
     * @return il file (una delle costanti {@code RecuperoDatabase.FILE_*}) che {@link #CreaoCollegaDatabase()}
     * stava aprendo quando è fallita, o {@code null} se l'errore è venuto dopo l'apertura dei tre file
     */
    public static String getFileDatabaseInErrore() {
        return ultimoFileInErrore;
    }

    /**
     * @return {@code true} se l'ultimo fallimento di {@link #CreaoCollegaDatabase()} è un file H2 danneggiato
     * (e non un lock, una versione diversa del formato o un errore delle tabelle) e si sa quale file è
     * @see RecuperoDatabase#eCorruzione(Throwable)
     */
    public static boolean isErroreDatabaseCorrotto() {
        return ultimoFileInErrore != null && RecuperoDatabase.eCorruzione(ultimaEccezioneConnessione);
    }

    /**
     * Chiude le connessioni rimaste aperte da un {@link #CreaoCollegaDatabase()} fallito a metà e le azzera:
     * serve prima di spostare un file, perché su Windows un file aperto non si rinomina.
     */
    static void ChiudiConnessioniAperte() {
        Connection[] aperte = {connection, connectionPersonale, connectionPrezzi};
        connection = null;
        connectionPersonale = null;
        connectionPrezzi = null;
        for (Connection c : aperte) {
            if (c != null) {
                try {
                    c.close();
                } catch (SQLException ex) {
                    LoggerGC.ScriviErrore(ex);
                }
            }
        }
    }

    //Esegue una singola istruzione DDL/SQL senza risultato chiudendo subito lo statement (correzione M1: niente leak di risorse JDBC)
    private static void EseguiDDL(Connection con, String sql) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.execute();
        }
    }

    /**
     * Migrazione: se la colonna {@code VALORE} della tabella {@code OPZIONI} è più corta di 1000
     * caratteri (schema creato da una versione precedente dell'app), la allarga a
     * {@code VARCHAR(1000)}. Non fa nulla se la colonna è già della dimensione corretta o se la
     * tabella non esiste ancora.
     *
     * @param connection connessione al database su cui verificare/allargare la colonna
     */
    public static void aggiornaDimensioneColonnaValoreH2Opzioni(Connection connection) {
    try (Statement stmt = connection.createStatement()) {
        // 1. Controlla la dimensione corrente della colonna
        ResultSet rs = stmt.executeQuery(
            "SELECT COLUMN_NAME, CHARACTER_MAXIMUM_LENGTH " +
            "FROM INFORMATION_SCHEMA.COLUMNS " +
            "WHERE TABLE_NAME = 'OPZIONI' AND COLUMN_NAME = 'VALORE'"
        );
        
        if (rs.next()) {
            int lunghezzaCorrente = rs.getInt("CHARACTER_MAXIMUM_LENGTH");
            //System.out.println("Dimensione corrente colonna VALORE: " + lunghezzaCorrente);
            
            if (lunghezzaCorrente < 1000) {
                // 2. Aggiorna a 1000
                stmt.execute("ALTER TABLE OPZIONI ALTER COLUMN VALORE VARCHAR(1000)");
                System.out.println("Colonna VALORE aggiornata a 1000 caratteri");
            } else {
               // System.out.println("Valore colonna già aggiornata");
            }
        } else {
            System.out.println("Tabella OPZIONI non trovata o colonna VALORE mancante");
        }
    } catch (SQLException e) {
        System.err.println("Errore aggiornamento dimensione colonna: " + e.getMessage());
        LoggerGC.ScriviErrore(e);
    }
}

    
    
    /**
     * Devo predisporre la cancellazione dei record dei prezzi nulli all'apertura del gestionale
     * Cancella le righe senza prezzo o nulle dal database
     */
    public static void CancellaPrezziVuoti() {
        try {
            String SQL = "DELETE FROM XXXEUR WHERE PREZZO='ND'";
            try (PreparedStatement checkStatement = connection.prepareStatement(SQL)) {
                checkStatement.executeUpdate();
            }
            SQL = "DELETE FROM XXXEUR WHERE PREZZO='null'";
            try (PreparedStatement checkStatement = connection.prepareStatement(SQL)) {
                checkStatement.executeUpdate();
            }
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
    }
    
/**
 * Salva (o sovrascrive) un prezzo personalizzato per un token, inserito manualmente dall'utente,
 * su {@code connectionPersonale}. Se {@code Address}/{@code Rete} sono valorizzati il prezzo viene
 * indicizzato per address+rete, altrimenti per nome moneta; prima dell'inserimento cancella
 * eventuali valori precedenti per la stessa chiave (sia al {@code Timestamp} indicato sia a
 * {@code timestampDaCancellare}, tipicamente il timestamp del prezzo di mercato che si sta
 * sostituendo) e anche i vecchi valori residui nelle tabelle legacy {@code XXXEUR} e
 * {@code Prezzo_ora_Address_Chain}.
 *
 * @param Timestamp istante (epoch minuti) a cui associare il prezzo personalizzato
 * @param Fonte etichetta della fonte del prezzo (viene ripulita di eventuali suffissi tra parentesi e ricomposta con {@code Gruppo})
 * @param Moneta simbolo della criptoattività (usato quando {@code Address}/{@code Rete} sono vuoti)
 * @param VU valore unitario del prezzo, come stringa numerica
 * @param Rete rete blockchain del token (vuota per prezzo indicizzato per nome)
 * @param Address indirizzo del contratto del token (vuota per prezzo indicizzato per nome); se non valido per {@code Rete} viene azzerato
 * @param Gruppo gruppo wallet a cui applicare il prezzo personalizzato ("TUTTI" se vuoto)
 * @param timestampDaCancellare timestamp aggiuntivo di cui cancellare eventuali vecchi valori prima di inserire il nuovo
 * @return {@code true} se il prezzo è stato salvato; {@code false} se {@code VU} non è numerico, se manca sia {@code Moneta} sia {@code Address}/{@code Rete}, o in caso di errore SQL (già loggato)
 */
public static boolean InserisciPrezzoPresonalizzato(long Timestamp, String Fonte, String Moneta, String VU, String Rete, String Address, String Gruppo,long timestampDaCancellare) {
    try {
        Double ValoreUnitario = Double.valueOf(VU);
        //System.out.println(Timestamp);
        //System.out.println(timestampDaCancellare);
        //System.out.println(Moneta+"-"+Timestamp+"-"+Rete+"-"+Address+"-"+Rete+"-"+Gruppo);
        // Controllo validity address
        if (!isEmpty(Address) && !Funzioni_WalletDeFi.isValidAddress(Address, Rete)) {
            Address = "";
        }

        if (Rete==null||Principale.Mappa_ChainExplorer.get(Rete) == null) Rete = "";

        // Fonte e gruppo vanno in due colonne distinte: `exchange` porta solo la fonte, `gruppo` solo
        // il gruppo wallet. Fino al 2026-09-17 venivano incollati in una stringa sola
        // ("Personalizzato (TUTTI)") e il lettore doveva cercarli per sottostringa; lo spacchettamento
        // dei dati già salvati avviene nella migrazione in CreaoCollegaDatabase.
        // Lo strip della parentesi resta perché i chiamanti passano ancora la fonte così come la
        // leggono dalla GUI, che può mostrarla nel vecchio formato composito.
        if (Fonte.contains("(")) Fonte = Fonte.split("\\(")[0].trim();
        if (isEmpty(Gruppo)) Gruppo = "TUTTI";

        // --- Determino modalità ---
        boolean perNome = (isEmpty(Address) || isEmpty(Rete)) && !isEmpty(Moneta);
        boolean perAddress = (!isEmpty(Address) || !isEmpty(Rete));

        //Il simbolo in PrezziNew (ricerca "per nome") e' per convenzione SEMPRE maiuscolo: tutte le fonti
        //prezzo lo normalizzano cosi' (CoinMarketCap: RecuperaPrezziDaCoinMarketCap; CCXT:
        //RecuperaPrezziDaCCXTRange) e tutti i lettori confrontano dopo symbol.toUpperCase(). Questa
        //funzione era l'unica a scriverlo verbatim: un prezzo personalizzato su un token/NFT dal nome
        //non maiuscolo (tipico degli NFT inseriti a mano, es. "OWP (indirizzo)") veniva salvato ma mai
        //riletto. Si normalizza solo la chiave di PrezziNew; le DELETE legacy qui sopra restano sul
        //nome originale (quel percorso confronta a case invariato da entrambi i lati).
        String MonetaKey = isEmpty(Moneta) ? Moneta : Moneta.toUpperCase();
        
        //CANCELLO i vecchi valori se esistono nel vecchio database XXXEUR     
        String cancellaXXXEUR = """
            DELETE FROM XXXEUR
            WHERE dataSimbolo = ?
        """;
        String Datasimbolo=FunzioniDate.ConvertiDatadaLongallOra(Timestamp) + " " + Moneta;
        try (PreparedStatement del = DatabaseH2.connectionPersonale.prepareStatement(cancellaXXXEUR)) {
            del.setString(1, Datasimbolo);
            del.executeUpdate();
        }
        //Adesso cancello i vecchi valori personalizzati per address
        String cancellaAddressEUR = """
            DELETE FROM Prezzo_ora_Address_Chain
            WHERE ora_address_chain = ?
        """;
        Datasimbolo=FunzioniDate.ConvertiDatadaLongallOra(Timestamp) + "_" + Address+"_"+Rete;
        try (PreparedStatement del = DatabaseH2.connectionPersonale.prepareStatement(cancellaAddressEUR)) {
            del.setString(1, Datasimbolo);
            del.executeUpdate();
        }

        //timestampDaCancellare
       /* try (PreparedStatement del = DatabaseH2.connection.prepareStatement(cancellaXXXEUR)) {
            del.setString(1, Datasimbolo);
            del.executeUpdate();
        }*/

        // --- 1) DELETE esistente ---
        String deleteSql;
        if (perNome) {
            deleteSql = """
                DELETE FROM PrezziNew 
                WHERE timestamp = ?
                  AND gruppo = ?
                  AND symbol = ?
                  AND rete = ''
                  AND address = ''
                """;
        } else if (perAddress) {
            deleteSql = """
                DELETE FROM PrezziNew
                WHERE timestamp = ?
                  AND gruppo = ?
                  AND symbol = ''
                  AND rete = ?
                  AND address = ?
                """;
        } else {
            return false;
        }

        try (PreparedStatement del = DatabaseH2.connectionPersonale.prepareStatement(deleteSql)) {
            del.setLong(1, Timestamp);
            del.setString(2, Gruppo);
            if (perNome) {
                del.setString(3, MonetaKey);
            } else {
                del.setString(3, Rete);
                del.setString(4, Address);
            }
            del.executeUpdate();
        }
        try (PreparedStatement del = DatabaseH2.connectionPersonale.prepareStatement(deleteSql)) {
            del.setLong(1, timestampDaCancellare);
            del.setString(2, Gruppo);
            if (perNome) {
                del.setString(3, MonetaKey);
            } else {
                del.setString(3, Rete);
                del.setString(4, Address);
            }
            del.executeUpdate();
        }

        // --- 2) MERGE nuovo valore ---
        //La KEY deve elencare la chiave primaria per intero, gruppo compreso: con una KEY parziale
        //H2 aggiornerebbe la riga sbagliata quando lo stesso istante avrà prezzi di gruppi diversi.
        String mergeSql = """
            MERGE INTO PrezziNew (timestamp, exchange, symbol, prezzo, rete, address, gruppo)
            KEY (timestamp, exchange, symbol, rete, address, gruppo)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """;

        try (PreparedStatement ps = DatabaseH2.connectionPersonale.prepareStatement(mergeSql)) {

            if (perNome) {
                ps.setLong(1, Timestamp);
                ps.setString(2, Fonte);
                ps.setString(3, MonetaKey);
                ps.setDouble(4, ValoreUnitario);
                ps.setString(5, "");
                ps.setString(6, "");
            } else {
                ps.setLong(1, Timestamp);
                ps.setString(2, Fonte);
                ps.setString(3, "");
                ps.setDouble(4, ValoreUnitario);
                ps.setString(5, Rete);
                ps.setString(6, Address);
            }
            ps.setString(7, Gruppo);

            //System.out.println("InserisciPrezzoPresonalizzato : "+ps.toString());
            ps.executeUpdate();
        }

        return true;
    } catch (NumberFormatException | SQLException ex) {
        LoggerGC.ScriviErrore(ex);
        return false;
    }
}

    private static boolean isEmpty(String s) {
    return s == null || s.isBlank();
}

    
    /**
 * Gestisce l'inserimento o l'aggiornamento di dati nella tabella EMONEY.
 * Se una voce con la stessa moneta esiste già, viene aggiornata la data; altrimenti, viene creata una nuova voce.
 * La funzione aggiorna anche una mappa di riferimento in memoria (CDC_Grafica.Mappa_EMoney).  
 * L'utilizzo di questa mappa è finalizzato ad accelerare le ricerche successive, a scapito di una potenziale incoerenza tra mappa e database in caso di problemi.  È necessario garantire la coerenza tra la mappa e il database tramite meccanismi di sincronizzazione appropriati, se si desidera una maggiore robustezza del sistema.
 *
 * @param Moneta La valuta (es. "EUR", "USD").  Non deve essere nullo o vuoto.
 * @param Data La data nel formato appropriato per il database. Non deve essere nullo.
 * //@throws SQLException Se si verifica un errore durante l'interazione con il database.
 * @throws IllegalArgumentException Se `Moneta` è nullo o vuoto, o se `Data` è nullo.
 */
       public static void Pers_Emoney_Scrivi(String Moneta, String Data) {
        if (Moneta == null || Moneta.isEmpty()) {
            throw new IllegalArgumentException("Moneta non può essere nullo o vuoto.");
        }
        //Conserva la marcatura case sensitive gia' presente per il token: MERGE elenca le colonne,
        //e una colonna omessa verrebbe riportata a NULL. La mappa in memoria e' la fonte del valore
        //corrente (allineata al DB da Pers_Emoney_PopolaMappaEmoney all'avvio e da qui in poi).
        String caseSensitiveCorrente = Principale.Mappa_EMoney_CaseSensitive.getOrDefault(Moneta, "NO");
        Pers_Emoney_Scrivi(Moneta, Data, caseSensitiveCorrente);
    }

    /**
     * Come {@link #Pers_Emoney_Scrivi(String, String)}, impostando esplicitamente se il token va
     * riconosciuto solo con la capitalizzazione identica.
     *
     * @param Moneta simbolo del token e-money (non nullo/vuoto)
     * @param Data data di decorrenza (non nulla)
     * @param CaseSensitive {@code "SI"} per il confronto case sensitive, qualsiasi altro valore per
     *                       il confronto case-insensitive predefinito
     */
    public static void Pers_Emoney_Scrivi(String Moneta, String Data, String CaseSensitive) {
        // Validazione degli input
        if (Moneta == null || Moneta.isEmpty()) {
            throw new IllegalArgumentException("Moneta non può essere nullo o vuoto.");
        }
        if (Data == null) {
            throw new IllegalArgumentException("Data non può essere nullo.");
        }
        String cs = "SI".equalsIgnoreCase(CaseSensitive == null ? "" : CaseSensitive.trim()) ? "SI" : "NO";
        //B5: un solo MERGE INTO al posto di SELECT COUNT + UPDATE/INSERT. Tutte le colonne di EMONEY
        //sono elencate qui: una colonna omessa verrebbe riportata a NULL dal MERGE.
        Map<String, Object> values = new HashMap<>();
        values.put("Moneta", Moneta);
        values.put("Data", Data);
        values.put("CaseSensitive", cs);
        if (!U_ScriviRecord("EMONEY", values, "Moneta", connectionPersonale)) {
            //La SQLException è già stata registrata da U_ScriviRecord. Si continua a sollevare
            //un'eccezione, come faceva la versione precedente: se la scrittura fallisce la mappa
            //in memoria NON va aggiornata, altrimenti divergerebbe dal database senza alcun segnale.
            throw new RuntimeException("Errore durante il salvataggio della moneta EMoney " + Moneta);
        }
        //Se aggiungo una riga al DB la aggiungo anche alle mappe di riferimento
        //Lavorare con le mappe risulta infatti + veloce del DB e uso quella come base per le ricerche
        Principale.Mappa_EMoney.put(Moneta, Data);
        Principale.Mappa_EMoney_CaseSensitive.put(Moneta, cs);
    }
        
    /** @return le categorie delle spese con carta scelte dall'utente, chiave → categoria (vuota se il database non risponde) */
    public static Map<String, String> Pers_CarteCategorie_LeggiTutte() {
        Map<String, String> m = new java.util.HashMap<>();
        if (connectionPersonale == null) return m;
        try (PreparedStatement st = connectionPersonale.prepareStatement("SELECT Chiave, Categoria FROM CARTE_CATEGORIE");
             ResultSet rs = st.executeQuery()) {
            while (rs.next()) m.put(rs.getString("Chiave"), rs.getString("Categoria"));
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return m;
    }

    /** Salva (o sostituisce) la categoria scelta per un esercente o un movimento. */
    public static void Pers_CarteCategorie_Scrivi(String Chiave, String Categoria) {
        if (connectionPersonale == null || Chiave == null || Chiave.isBlank()) return;
        try (PreparedStatement st = connectionPersonale.prepareStatement("MERGE INTO CARTE_CATEGORIE (Chiave, Categoria) KEY (Chiave) VALUES (?, ?)")) {
            st.setString(1, Chiave);
            st.setString(2, Categoria);
            st.executeUpdate();
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
    }

    /** @return le scelte a mano sui token di pool, chiave → SI/NO (vuota se il database non risponde) */
    public static Map<String, String> Pers_TokenPool_LeggiTutte() {
        Map<String, String> m = new java.util.HashMap<>();
        if (connectionPersonale == null) return m;
        try (PreparedStatement st = connectionPersonale.prepareStatement("SELECT Chiave, Scelta FROM TOKEN_POOL");
             ResultSet rs = st.executeQuery()) {
            while (rs.next()) m.put(rs.getString("Chiave"), rs.getString("Scelta"));
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return m;
    }

    /** Salva (o sostituisce) la scelta a mano su un token di pool: SI è di pool, NO non lo è. */
    public static void Pers_TokenPool_Scrivi(String Chiave, String Scelta, String Simbolo) {
        if (connectionPersonale == null || Chiave == null || Chiave.isBlank()) return;
        try (PreparedStatement st = connectionPersonale.prepareStatement("MERGE INTO TOKEN_POOL (Chiave, Scelta, Simbolo) KEY (Chiave) VALUES (?, ?, ?)")) {
            st.setString(1, Chiave);
            st.setString(2, Scelta);
            st.setString(3, Simbolo);
            st.executeUpdate();
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
    }

    /** Toglie la scelta a mano: il token torna alle regole di TokenPool.json. */
    public static void Pers_TokenPool_Cancella(String Chiave) {
        if (connectionPersonale == null || Chiave == null) return;
        try (PreparedStatement st = connectionPersonale.prepareStatement("DELETE FROM TOKEN_POOL WHERE Chiave = ?")) {
            st.setString(1, Chiave);
            st.executeUpdate();
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
    }

    /** Toglie la scelta: l'esercente torna alla categoria delle regole. */
    public static void Pers_CarteCategorie_Cancella(String Chiave) {
        if (connectionPersonale == null || Chiave == null) return;
        try (PreparedStatement st = connectionPersonale.prepareStatement("DELETE FROM CARTE_CATEGORIE WHERE Chiave = ?")) {
            st.setString(1, Chiave);
            st.executeUpdate();
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
    }

        /**
         * Cancella la moneta dall'elenco delle Emoney.
        * @param Moneta
         */
        public static void Pers_Emoney_Cancella(String Moneta) {
        if (Moneta == null || Moneta.isEmpty()) {
            throw new IllegalArgumentException("Moneta non può essere nullo o vuoto.");
        }
        try {
            String sql = "DELETE FROM EMONEY WHERE Moneta = ?";
            try (PreparedStatement statement = connectionPersonale.prepareStatement(sql)) {
                statement.setString(1, Moneta);
                int rowsAffected = statement.executeUpdate();
                if (rowsAffected == 0) {
                    //Logger.getLogger(DatabaseH2.class.getName()).log(Level.WARNING, "Nessuna riga eliminata per Moneta: " + Moneta);
                    System.out.println("DatabaseH2.Pers_Emoney_Cancella - Nessuna riga eliminate per Moneta: "+Moneta);
                } else {
                    Principale.Mappa_EMoney.remove(Moneta);
                    Principale.Mappa_EMoney_CaseSensitive.remove(Moneta);
                }
            }
        } catch (SQLException ex) {
            //Logger.getLogger(DatabaseH2.class.getName()).log(Level.SEVERE, "Errore durante l'eliminazione di Moneta: " + Moneta, ex);
            LoggerGC.ScriviErrore(ex);
            throw new RuntimeException("Errore durante l'accesso al database: " + ex.getMessage(), ex);
        }
    }
        
        /**
         * Legge dal database la data a partire dalla quale {@code Moneta} è considerata e-money/stablecoin.
         *
         * @param Moneta simbolo della criptoattività da cercare
         * @return la data di decorrenza registrata, o {@code null} se {@code Moneta} non è in {@code EMONEY}
         * @throws IllegalArgumentException se {@code Moneta} è nulla o vuota
         */
        public static String Pers_Emoney_Leggi(String Moneta) {
        if (Moneta == null || Moneta.isEmpty()) {
            throw new IllegalArgumentException("Moneta non può essere nullo o vuoto.");
        }
        String Risultato = null;
        try {
            String checkIfExistsSQL = "SELECT Moneta, Data FROM EMONEY WHERE Moneta = ?";
            try (PreparedStatement checkStatement = connectionPersonale.prepareStatement(checkIfExistsSQL)) {
                checkStatement.setString(1, Moneta);
                try (ResultSet resultSet = checkStatement.executeQuery()) {
                    if (resultSet.next()) {
                        Risultato = resultSet.getString("Data");
                    }
                }
            }
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return Risultato;
    }
     
        /**
         * Legge tutti i wallet DeFi salvati dall'utente.
         *
         * @return mappa "{@code Wallet}_{@code Rete}" → "{@code Wallet};{@code Rete}" (formato mantenuto per retrocompatibilità con il vecchio formato su file)
         */
        public static Map<String, String> Pers_Wallets_LeggiTabella() {
            //List<String> tabella= new ArrayList<>();
            Map<String, String> Mappa_Wallet = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

            //String Risultato;
        try {
            String checkIfExistsSQL = "SELECT Wallet, Rete FROM WALLETS";
            try (PreparedStatement checkStatement = connectionPersonale.prepareStatement(checkIfExistsSQL)) {
                try (ResultSet resultSet = checkStatement.executeQuery()) {
                    while (resultSet.next()) {
                        //Il risultato lo restituisco in questa forma per retrocompatibilità
                        //I dati prima venivano infatti messi in un file
                        String Risultato = resultSet.getString("Wallet")+";"+resultSet.getString("Rete");
                        String ID = resultSet.getString("Wallet")+"_"+resultSet.getString("Rete");
                        Mappa_Wallet.put(ID, Risultato);
                        
                        //tabella.add(Risultato);
                    }
                }
            }
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return Mappa_Wallet;
    }    
   
    
        
    /**
     * Salva (o aggiorna) un wallet DeFi tracciato dall'utente.
     *
     * @param Wallet indirizzo del wallet
     * @param Rete rete blockchain del wallet
     */
    public static void Pers_Wallets_Scrivi(String Wallet, String Rete) {
      /*  if (Wallet == null || Wallet.isEmpty()) {
            throw new IllegalArgumentException("Wallet non può essere nullo o vuoto.");
        }
        if (Rete == null || Rete.isEmpty()) {
            throw new IllegalArgumentException("Rete non può essere nulla o vuota.");
        }*/

        String walletRete = Wallet + "_" + Rete;

        String sql = """
        MERGE INTO WALLETS (Wallet_Rete, Wallet, Rete)
        KEY (Wallet_Rete)
        VALUES (?, ?, ?)
    """;

        try (PreparedStatement ps = connectionPersonale.prepareStatement(sql)) {
            ps.setString(1, walletRete);
            ps.setString(2, Wallet);
            ps.setString(3, Rete);
            ps.executeUpdate();
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
    }

        
        
        
        
        /**
         * Elimina un wallet DeFi tracciato dall'utente.
         *
         * @param IDWallet chiave del wallet nel formato "{@code Wallet}_{@code Rete}"
         */
        public static void Pers_Wallets_Cancella(String IDWallet) {
               //completamente da gestire
        try {
            String checkIfExistsSQL = "DELETE FROM WALLETS WHERE Wallet_Rete = ?";
            try (PreparedStatement checkStatement = connectionPersonale.prepareStatement(checkIfExistsSQL)) {
                checkStatement.setString(1, IDWallet);
                checkStatement.executeUpdate();
            }

        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
    }

    /**
     * I wallet esclusi da "Scarica nuovi movimenti da tutti" di Gestione Portafogli: si scaricano solo selezionandoli.
     *
     * @return le chiavi {@code Wallet_Rete}, maiuscole e minuscole indifferenti come in {@link #Pers_Wallets_LeggiTabella}
     */
    public static java.util.Set<String> Pers_Wallets_LeggiEsclusi() {
        java.util.Set<String> esclusi = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        if (connectionPersonale == null) return esclusi;
        try (PreparedStatement ps = connectionPersonale.prepareStatement(
                "SELECT Wallet_Rete FROM WALLETS WHERE EsclusoDaTutti = 'SI'");
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) esclusi.add(rs.getString(1));
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return esclusi;
    }

    /**
     * Esclude un wallet da "Scarica nuovi movimenti da tutti", o lo rimette. Scrive subito.
     *
     * @param IDWallet chiave del wallet nel formato "{@code Wallet}_{@code Rete}"
     */
    public static void Pers_Wallets_ScriviEscluso(String IDWallet, boolean escluso) {
        if (connectionPersonale == null) return;
        try (PreparedStatement ps = connectionPersonale.prepareStatement(
                "UPDATE WALLETS SET EsclusoDaTutti = ? WHERE Wallet_Rete = ?")) {
            ps.setString(1, escluso ? "SI" : "NO");
            ps.setString(2, IDWallet);
            ps.executeUpdate();
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
    }

    /**
     * Gli indirizzi di un wallet BTC multi-indirizzo.
     *
     * @param Wallet nome del wallet (come sta in {@code WALLETS.Wallet})
     * @return gli indirizzi in ordine di inserimento; vuoto se il wallet non ne ha
     */
    public static Set<String> Pers_WalletBtcIndirizzi_Leggi(String Wallet) {
        Set<String> Indirizzi = new LinkedHashSet<>();
        String sql = "SELECT Indirizzo FROM WALLET_BTC_INDIRIZZI WHERE Wallet = ? ORDER BY Indirizzo";
        try (PreparedStatement ps = connectionPersonale.prepareStatement(sql)) {
            ps.setString(1, Wallet);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Indirizzi.add(rs.getString("Indirizzo"));
                }
            }
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return Indirizzi;
    }

    /**
     * Tutti gli indirizzi di tutti i wallet BTC multi-indirizzo.
     *
     * @return indirizzo → nome del wallet che lo contiene
     */
    public static Map<String, String> Pers_WalletBtcIndirizzi_LeggiTutti() {
        Map<String, String> Mappa = new TreeMap<>();
        String sql = "SELECT Wallet, Indirizzo FROM WALLET_BTC_INDIRIZZI";
        try (PreparedStatement ps = connectionPersonale.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Mappa.put(rs.getString("Indirizzo"), rs.getString("Wallet"));
            }
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return Mappa;
    }

    /**
     * Sostituisce l'elenco degli indirizzi di un wallet BTC multi-indirizzo. Un elenco vuoto toglie
     * tutti gli indirizzi (e' anche il modo di ripulire la tabella quando il wallet viene eliminato).
     *
     * @return {@code true} se la scrittura e' andata a buon fine
     */
    public static boolean Pers_WalletBtcIndirizzi_Scrivi(String Wallet, Set<String> Indirizzi) {
        try {
            boolean AutoCommit = connectionPersonale.getAutoCommit();
            connectionPersonale.setAutoCommit(false);
            try {
                try (PreparedStatement ps = connectionPersonale.prepareStatement(
                        "DELETE FROM WALLET_BTC_INDIRIZZI WHERE Wallet = ?")) {
                    ps.setString(1, Wallet);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = connectionPersonale.prepareStatement(
                        "INSERT INTO WALLET_BTC_INDIRIZZI (Wallet, Indirizzo) VALUES (?, ?)")) {
                    for (String Indirizzo : Indirizzi) {
                        ps.setString(1, Wallet);
                        ps.setString(2, Indirizzo);
                        ps.executeUpdate();
                    }
                }
                connectionPersonale.commit();
            } catch (SQLException ex) {
                connectionPersonale.rollback();
                throw ex;
            } finally {
                connectionPersonale.setAutoCommit(AutoCommit);
            }
            return true;
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
            return false;
        }
    }
        
        /**
         * Ricarica da zero {@code Principale.Mappa_EMoney} (svuotata prima) con tutte le coppie
         * moneta/data di decorrenza e-money salvate nel database. Chiamata all'avvio dell'app.
         */
        public static void Pers_Emoney_PopolaMappaEmoney() {

        Principale.Mappa_EMoney.clear();
        Principale.Mappa_EMoney_CaseSensitive.clear();
        try {
            // Connessione al database
            String checkIfExistsSQL = "SELECT * FROM EMONEY";
            try (PreparedStatement checkStatement = connectionPersonale.prepareStatement(checkIfExistsSQL);
                 ResultSet resultSet = checkStatement.executeQuery()) {
                //System.out.println(resultSet.getFetchSize());
                while (resultSet.next()) {
                    String Moneta = resultSet.getString("Moneta");
                    String Data = resultSet.getString("Data");
                    //Colonna aggiunta dopo: NULL sui DB piu' vecchi = "NO" (case-insensitive, il default).
                    String CaseSensitive = resultSet.getString("CaseSensitive");
                    Principale.Mappa_EMoney.put(Moneta, Data);
                    Principale.Mappa_EMoney_CaseSensitive.put(Moneta,
                            "SI".equalsIgnoreCase(CaseSensitive == null ? "" : CaseSensitive.trim()) ? "SI" : "NO");
                    //System.out.println(Moneta);
                }
            }
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }


        //Con questa query ritorno sia il vecchio che il nuovo nome
    }
    
    /**
     * Posiziona il Wallet in uno specifico gruppo
     *
     * @param Wallet Il Wallet di riferimento
     * @param Gruppo Il Gruppo Wallet dove deve finire
     *
     * @throws IllegalArgumentException se il wallet o il Gruppo sono blank o
     * null
     */
    public static void Pers_GruppoWallet_Scrivi(String Wallet, String Gruppo) {
        if (Wallet == null || Wallet.isEmpty()) {
            throw new IllegalArgumentException("Wallet non pu\u00f2 essere nullo o vuoto.");
        }
        if (Gruppo == null || Gruppo.isEmpty()) {
            throw new IllegalArgumentException("Gruppo non pu\u00f2 essere nullo o vuoto.");
        }

        String sql = """
        MERGE INTO WALLETGRUPPO (Wallet, Gruppo)
        KEY (Wallet)
        VALUES (?, ?)
    """;

        try (PreparedStatement ps = connectionPersonale.prepareStatement(sql)) {
            ps.setString(1, Wallet);
            ps.setString(2, Gruppo);
            ps.executeUpdate();

            // Aggiorna la mappa in memoria
            Mappa_Wallet_Gruppo.put(Wallet, Gruppo);
            CambiGruppi++;

        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
    }

    
    
    
    
    /**
     *
     * @param Wallet
     * @param ritornaWallet1seNull
     * @return
     */
    public static String Pers_GruppoWallet_Leggi(String Wallet,boolean ritornaWallet1seNull) {
        if (Wallet == null || Wallet.isEmpty()) {
            //return null;
            throw new IllegalArgumentException("Wallet non può essere nullo o vuoto.");
        }
        String inProva = GruppiInProva().get(Wallet);
        if (inProva != null) return inProva;
        String Risultato = Mappa_Wallet_Gruppo.get(Wallet);
        if (Risultato == null) {
            try {
                //Wallet = NormalizzaCampo(Wallet);
                String checkIfExistsSQL = "SELECT Wallet,Gruppo FROM WALLETGRUPPO WHERE Wallet = ?";
                try (PreparedStatement checkStatement = connectionPersonale.prepareStatement(checkIfExistsSQL)) {
                    checkStatement.setString(1, Wallet);
                    try (ResultSet resultSet = checkStatement.executeQuery()) {
                        if (resultSet.next()) {
                            Risultato = resultSet.getString("Gruppo");
                           // System.out.println(Wallet+" - "+Risultato);
                            //A1: memorizzo il risultato nella mappa (la put mancava): senza di questa
                            //ogni movimento del loop plusvalenze rifaceva la stessa query sul DB
                            Mappa_Wallet_Gruppo.put(Wallet, Risultato);
                        }
                    }
                }
            } catch (SQLException ex) {
                LoggerGC.ScriviErrore(ex);
            }
        }
        
        if (Risultato == null&&ritornaWallet1seNull) {
            Pers_GruppoWallet_Scrivi(Wallet, "Wallet 99");
            Risultato = "Wallet 99";
        }
        return Risultato;
    }

    /** Rimuove l'associazione wallet→gruppo (se presente) da {@code WALLETGRUPPO} e dalla cache in memoria. */
    public static void Pers_GruppoWallet_Cancella(String Wallet) {
        if (Wallet == null || Wallet.isEmpty()) {
            throw new IllegalArgumentException("Wallet non può essere nullo o vuoto.");
        }
        try (PreparedStatement ps = connectionPersonale.prepareStatement("DELETE FROM WALLETGRUPPO WHERE Wallet = ?")) {
            ps.setString(1, Wallet);
            ps.executeUpdate();
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        Mappa_Wallet_Gruppo.remove(Wallet);
        CambiGruppi++;
    }

    /** Nomi wallet ({@code v[3]}) associati al gruppo indicato, ordinati (case-insensitive). */
    public static List<String> Pers_GruppoWallet_WalletDelGruppo(String Gruppo) {
        List<String> out = new ArrayList<>();
        if (Gruppo == null || Gruppo.isBlank()) {
            return out;
        }
        try (PreparedStatement ps = connectionPersonale.prepareStatement(
                "SELECT Wallet FROM WALLETGRUPPO WHERE Gruppo = ? ORDER BY LOWER(Wallet)")) {
            ps.setString(1, Gruppo);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(rs.getString(1));
                }
            }
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return out;
    }

    /**
     * Tutti i nomi wallet (campo {@code v[3]} del movimento) che hanno già un'associazione di gruppo
     * in {@code WALLETGRUPPO}. Usato dal congelamento del pregresso dell'auto-associazione ai gruppi
     * preconfigurati ({@code Principale_GruppiWalletRW.congelaPreesistentiSeNecessario}).
     */
    public static List<String> Pers_GruppoWallet_LeggiTuttiIWallet() {
        List<String> out = new ArrayList<>();
        try (PreparedStatement ps = connectionPersonale.prepareStatement("SELECT Wallet FROM WALLETGRUPPO");
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                out.add(rs.getString(1));
            }
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return out;
    }

    /**
     *
     * @param Gruppo
     * @return
     */
    public static String[] Pers_GruppoAlias_Leggi(String Gruppo) {
        String[] Risultato = new String[4];
        if (Gruppo == null || Gruppo.isEmpty()) {
            throw new IllegalArgumentException("Gruppo non pu\u00f2 essere nullo o vuoto.");
        }
        try {
            String checkIfExistsSQL = "SELECT Gruppo,Alias,PagaBollo,Origine FROM GRUPPO_ALIAS WHERE Gruppo = ?";
            try (PreparedStatement checkStatement = connectionPersonale.prepareStatement(checkIfExistsSQL)) {
                checkStatement.setString(1, Gruppo);
                try (ResultSet resultSet = checkStatement.executeQuery()) {
                    if (resultSet.next()) {
                        Risultato[0] = resultSet.getString("Gruppo");
                        Risultato[1] = resultSet.getString("Alias");
                        Risultato[2] = resultSet.getString("PagaBollo");
                        Risultato[3] = resultSet.getString("Origine");
                    }
                }
            }
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return Risultato;
    }
        
    /**
     *
     * @return
     */
    public static Map<String, String[]> Pers_GruppoAlias_LeggiTabella() {
        Map<String, String[]> Mappa_GruppiAlias = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        try {
            String checkIfExistsSQL = "SELECT Gruppo, Alias, PagaBollo, Origine FROM GRUPPO_ALIAS";
            try (PreparedStatement checkStatement = connectionPersonale.prepareStatement(checkIfExistsSQL);
                    ResultSet resultSet = checkStatement.executeQuery()) {
                while (resultSet.next()) {
                    String[] Risultato = new String[4];
                    Risultato[0] = resultSet.getString("Gruppo");
                    Risultato[1] = resultSet.getString("Alias");
                    Risultato[2] = resultSet.getString("PagaBollo");
                    Risultato[3] = resultSet.getString("Origine");
                    Mappa_GruppiAlias.put(Risultato[0], Risultato);
                }
            }
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return Mappa_GruppiAlias;
    }
       
 
    /**
     *
     * @param Gruppo
     * @param Alias
     * @param PagaBollo
     */
    public static void Pers_GruppoAlias_Scrivi(String Gruppo, String Alias, boolean PagaBollo) {
        Pers_GruppoAlias_Scrivi(Gruppo, Alias, PagaBollo, null);
    }

    /**
     * @param Origine {@code "SISTEMA"} / {@code "UTENTE"} / {@code null}. Se {@code null} la colonna
     *        {@code Origine} non viene toccata (MERGE : le colonne non elencate restano com'erano),
     *        cosi' i chiamanti legacy non azzerano il marcatore.
     */
    public static void Pers_GruppoAlias_Scrivi(String Gruppo, String Alias, boolean PagaBollo, String Origine) {
        String Pagabollo = PagaBollo ? "S" : "N";

        Map<String, Object> values = new HashMap<>();
        values.put("Gruppo", Gruppo);
        values.put("Alias", Alias);
        values.put("Pagabollo", Pagabollo);
        if (Origine != null) {
            values.put("Origine", Origine);
        }
        U_ScriviRecord("GRUPPO_ALIAS", values, "Gruppo", connectionPersonale);
        CambiGruppi++;
    }

    // ============================================================================
    //  Quadro RW - periodi di detenzione dei gruppi wallet (GRUPPO_PERIODO_RW)
    //  (2026-09-09) Una sola tabella di dati dell'utente : i dati fiscali dell'exchange
    //  (Stato estero, identificativo, note, fonte) sono colonne del rigo FIAT del periodo.
    // ============================================================================

    //Gli exchange noti e i loro gruppi wallet preconfigurati (Wallet 101...) non stanno piu' qui: vengono da
    //config/importmappe/RW_Predefiniti.json (vedi DatiPredefinitiRW e Principale_GruppiWalletRW.gruppoPreconfigurato).

    /** Quante volte si sono scritti gruppi, bollo o periodi. */
    private static volatile long CambiGruppi = 0;

    /**
     * Cresce a ogni scrittura di un gruppo, del suo bollo o dei suoi periodi, che da sole non rifanno le plusvalenze: chi tiene da parte un risultato del W/RW
     * guarda anche questo, oltre a {@link Calcoli_PlusvalenzeNew#Passate()}.
     */
    static long CambiGruppi() {
        return CambiGruppi;
    }

    // ---- GRUPPO_PERIODO_RW ----

    private static String chiavePeriodoRW(String Gruppo, String TipoRigo, int Progressivo) {
        return Gruppo + "_" + TipoRigo + "_" + Progressivo;
    }

    /** Le colonne di {@code GRUPPO_PERIODO_RW} nell'ordine in cui {@link #rigaPeriodoRW} le restituisce. */
    private static final String COLONNE_PERIODO_RW =
            "Gruppo_Tipo_Prog,Gruppo,TipoRigo,Progressivo,DataInizio,DataFine,"
            + "ValoreInizialeManuale,NotaValoreIniziale,ValoreFinaleManuale,NotaValoreFinale,"
            + "ModalitaCalcoloIniziale,ModalitaCalcoloFinale,PagaBolloPeriodo,Origine,ChiaveDefault,"
            + "StatoEstero,IdentificativoFiscale,NoteFiscali,FonteFiscale,IdentificativoISEE,EContoCorrente";

    /**
     * Periodi di detenzione di un gruppo, ordinati per {@code TipoRigo} poi {@code Progressivo}.
     * Ogni riga : {@code [Gruppo_Tipo_Prog, Gruppo, TipoRigo, Progressivo, DataInizio, DataFine,
     * ValoreInizialeManuale, NotaValoreIniziale, ValoreFinaleManuale, NotaValoreFinale,
     * ModalitaCalcoloIniziale, ModalitaCalcoloFinale, PagaBolloPeriodo, Origine, ChiaveDefault,
     * StatoEstero, IdentificativoFiscale, NoteFiscali, FonteFiscale, IdentificativoISEE,
     * EContoCorrente]} — gli ultimi sei campi valgono solo sui righi {@code FIAT}.
     */
    public static List<String[]> Pers_GruppoPeriodoRW_LeggiGruppo(String Gruppo) {
        List<String[]> out = new ArrayList<>();
        if (Gruppo == null || Gruppo.isBlank()) {
            throw new IllegalArgumentException("Gruppo non può essere nullo o vuoto.");
        }
        try {
            String sql = "SELECT " + COLONNE_PERIODO_RW + " FROM GRUPPO_PERIODO_RW WHERE Gruppo = ? "
                    + "ORDER BY TipoRigo, Progressivo";
            try (PreparedStatement ps = connectionPersonale.prepareStatement(sql)) {
                ps.setString(1, Gruppo);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        out.add(rigaPeriodoRW(rs));
                    }
                }
            }
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return out;
    }

    public static Map<String, List<String[]>> Pers_GruppoPeriodoRW_LeggiTabella() {
        Map<String, List<String[]>> m = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        try {
            String sql = "SELECT " + COLONNE_PERIODO_RW + " FROM GRUPPO_PERIODO_RW "
                    + "ORDER BY Gruppo, TipoRigo, Progressivo";
            try (PreparedStatement ps = connectionPersonale.prepareStatement(sql);
                    ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String[] r = rigaPeriodoRW(rs);
                    m.computeIfAbsent(r[1], k -> new ArrayList<>()).add(r);
                }
            }
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return m;
    }

    private static String[] rigaPeriodoRW(ResultSet rs) throws SQLException {
        return new String[] {
            rs.getString("Gruppo_Tipo_Prog"), rs.getString("Gruppo"), rs.getString("TipoRigo"),
            String.valueOf(rs.getInt("Progressivo")), rs.getString("DataInizio"), rs.getString("DataFine"),
            rs.getString("ValoreInizialeManuale"), rs.getString("NotaValoreIniziale"),
            rs.getString("ValoreFinaleManuale"), rs.getString("NotaValoreFinale"),
            rs.getString("ModalitaCalcoloIniziale"), rs.getString("ModalitaCalcoloFinale"),
            rs.getString("PagaBolloPeriodo"), rs.getString("Origine"), rs.getString("ChiaveDefault"),
            rs.getString("StatoEstero"), rs.getString("IdentificativoFiscale"),
            rs.getString("NoteFiscali"), rs.getString("FonteFiscale"), rs.getString("IdentificativoISEE"),
            rs.getString("EContoCorrente")
        };
    }

    public static void Pers_GruppoPeriodoRW_Scrivi(String Gruppo, String TipoRigo, int Progressivo,
            String DataInizio, String DataFine, String ValoreInizialeManuale, String NotaValoreIniziale,
            String ValoreFinaleManuale, String NotaValoreFinale,
            String ModalitaCalcoloIniziale, String ModalitaCalcoloFinale, String PagaBolloPeriodo) {
        Pers_GruppoPeriodoRW_Scrivi(Gruppo, TipoRigo, Progressivo, DataInizio, DataFine, ValoreInizialeManuale,
                NotaValoreIniziale, ValoreFinaleManuale, NotaValoreFinale, ModalitaCalcoloIniziale,
                ModalitaCalcoloFinale, PagaBolloPeriodo, null, null, null, null, null, null, null, null);
    }

    /**
     * @param Origine {@code "SISTEMA"} / {@code "UTENTE"} / {@code null} (colonna non toccata)
     * @param ChiaveDefault identita' stabile della riga di default in {@code RW_Predefiniti.json},
     *        {@code null} = colonna non toccata
     * @param IdentificativoISEE vecchio identificativo ISEE (storico, vedi {@code RapportiISEE}). {@code null} =
     *        <b>colonna non toccata</b>, ed è quello che rende il campo "sempre a mano" anche sulle righe
     *        {@code SISTEMA} : il reconcile dei predefiniti passa sempre {@code null}, quindi la MERGE
     *        riscrive tutto il resto e lascia stare questo. Dalla GUI il campo si svuota lo stesso, perché
     *        {@code Principale_GruppiWalletRW.salvaPeriodi} cancella e reinserisce l'intero gruppo.
     */
    public static void Pers_GruppoPeriodoRW_Scrivi(String Gruppo, String TipoRigo, int Progressivo,
            String DataInizio, String DataFine, String ValoreInizialeManuale, String NotaValoreIniziale,
            String ValoreFinaleManuale, String NotaValoreFinale,
            String ModalitaCalcoloIniziale, String ModalitaCalcoloFinale, String PagaBolloPeriodo,
            String Origine, String ChiaveDefault,
            String StatoEstero, String IdentificativoFiscale, String NoteFiscali, String FonteFiscale,
            String IdentificativoISEE, String EContoCorrente) {
        if (Gruppo == null || Gruppo.isBlank()) {
            throw new IllegalArgumentException("Gruppo non può essere nullo o vuoto.");
        }
        if (TipoRigo == null || TipoRigo.isBlank()) {
            throw new IllegalArgumentException("TipoRigo non può essere nullo o vuoto.");
        }
        Map<String, Object> v = new HashMap<>();
        v.put("Gruppo_Tipo_Prog", chiavePeriodoRW(Gruppo, TipoRigo, Progressivo));
        v.put("Gruppo", Gruppo);
        v.put("TipoRigo", TipoRigo);
        v.put("Progressivo", Progressivo);
        v.put("DataInizio", DataInizio);
        v.put("DataFine", DataFine);
        v.put("ValoreInizialeManuale", ValoreInizialeManuale);
        v.put("NotaValoreIniziale", NotaValoreIniziale);
        v.put("ValoreFinaleManuale", ValoreFinaleManuale);
        v.put("NotaValoreFinale", NotaValoreFinale);
        v.put("ModalitaCalcoloIniziale", ModalitaCalcoloIniziale);
        v.put("ModalitaCalcoloFinale", ModalitaCalcoloFinale);
        v.put("PagaBolloPeriodo", PagaBolloPeriodo);
        v.put("StatoEstero", StatoEstero);
        v.put("IdentificativoFiscale", IdentificativoFiscale);
        v.put("NoteFiscali", NoteFiscali);
        v.put("FonteFiscale", FonteFiscale);
        v.put("EContoCorrente", EContoCorrente);
        if (Origine != null) {
            v.put("Origine", Origine);
        }
        if (ChiaveDefault != null) {
            v.put("ChiaveDefault", ChiaveDefault);
        }
        if (IdentificativoISEE != null) {
            v.put("IdentificativoISEE", IdentificativoISEE);
        }
        U_ScriviRecord("GRUPPO_PERIODO_RW", v, "Gruppo_Tipo_Prog", connectionPersonale);
        CambiGruppi++;
    }

    public static void Pers_GruppoPeriodoRW_Cancella(String Gruppo, String TipoRigo, int Progressivo) {
        try (PreparedStatement ps = connectionPersonale.prepareStatement(
                "DELETE FROM GRUPPO_PERIODO_RW WHERE Gruppo_Tipo_Prog = ?")) {
            ps.setString(1, chiavePeriodoRW(Gruppo, TipoRigo, Progressivo));
            ps.executeUpdate();
            CambiGruppi++;
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
    }

    /** Cancella tutti i periodi di un gruppo (pattern GUI "salva tutto" : delete + reinsert). */
    public static void Pers_GruppoPeriodoRW_CancellaGruppo(String Gruppo) {
        try (PreparedStatement ps = connectionPersonale.prepareStatement(
                "DELETE FROM GRUPPO_PERIODO_RW WHERE Gruppo = ?")) {
            ps.setString(1, Gruppo);
            ps.executeUpdate();
            CambiGruppi++;
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
    }

    
    
    
        /**
         * Legge le credenziali API salvate per un exchange.
         *
         * @param Nome nome/chiave con cui è stata salvata la credenziale
         * @return array {@code [Nome, Exchange, Chiave, Segreto, Opzionale]}; tutti {@code null} se {@code Nome} non è presente in {@code EXCHANGEAPI}.
         *         {@code Opzionale} è la terza credenziale richiesta da alcuni exchange (es. la passphrase di OKX), vuota per gli altri
         */
        public static String[] Pers_ExchangeApi_Leggi(String Nome) {
                String Risultato[] = new String[5];
        try {
            // Connessione al database
            String checkIfExistsSQL = "SELECT Nome,Exchange,Chiave,Segreto,Opzionale FROM EXCHANGEAPI WHERE Nome = ?";
            try (PreparedStatement checkStatement = connectionPersonale.prepareStatement(checkIfExistsSQL)) {
                checkStatement.setString(1, Nome);
                try (ResultSet resultSet = checkStatement.executeQuery()) {
                    if (resultSet.next()) {
                        Risultato[0] = resultSet.getString("Nome");
                        Risultato[1] = resultSet.getString("Exchange");
                        Risultato[2] = resultSet.getString("Chiave");
                        Risultato[3] = resultSet.getString("Segreto");
                        Risultato[4] = resultSet.getString("Opzionale");
                        if (Risultato[4] == null) Risultato[4] = "";
                    }
                }
            }

        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return Risultato;
        //Con questa query ritorno sia il vecchio che il nuovo nome
    }   
        
        
            /**
             * Legge tutte le credenziali API exchange salvate.
             *
             * @return mappa Nome → {@code [Nome, Exchange, Chiave, Segreto, Opzionale]}, dove {@code Opzionale} è la
             *         terza credenziale richiesta da alcuni exchange (es. la passphrase di OKX), vuota per gli altri
             */
            public static Map<String, String[]> Pers_ExchangeApi_LeggiTabella() {
            //List<String> tabella= new ArrayList<>();
            Map<String, String[]> Mappa_Wallet = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

            //String Risultato;
        try {
            String checkIfExistsSQL = "SELECT Nome,Exchange,Chiave,Segreto,Opzionale FROM EXCHANGEAPI";
            try (PreparedStatement checkStatement = connectionPersonale.prepareStatement(checkIfExistsSQL)) {
                try (ResultSet resultSet = checkStatement.executeQuery()) {
                    while (resultSet.next()) {
                        String record[]=new String[5];
                        record[0] = resultSet.getString("Nome");
                        record[1] = resultSet.getString("Exchange");
                        record[2] = resultSet.getString("Chiave");
                        record[3] = resultSet.getString("Segreto");
                        record[4] = resultSet.getString("Opzionale");
                        if (record[4] == null) record[4] = "";
                        Mappa_Wallet.put(record[0], record);
                    }
                }
            }
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return Mappa_Wallet;
    }     
            
            
        /**
         * Salva (o aggiorna) le credenziali API di un exchange, usando {@code Exchange} anche come
         * chiave univoca ({@code Nome}) del record.
         *
         * @param Exchange nome dell'exchange, usato anche come chiave del record
         * @param Chiave API key
         * @param Segreto API secret
         */
        public static void Pers_ExchangeApi_Scrivi(String Exchange,String Chiave,String Segreto) {
            Pers_ExchangeApi_Scrivi(Exchange, Chiave, Segreto, "");
        }

        /**
         * Salva (o aggiorna) le credenziali API di un exchange, usando {@code Exchange} anche come
         * chiave univoca ({@code Nome}) del record.
         *
         * @param Exchange nome dell'exchange, usato anche come chiave del record
         * @param Chiave API key
         * @param Segreto API secret
         * @param Opzionale terza credenziale richiesta da alcuni exchange (la passphrase di OKX); stringa vuota
         *                  per gli exchange che non la prevedono
         */
        public static void Pers_ExchangeApi_Scrivi(String Exchange,String Chiave,String Segreto,String Opzionale) {
            if (Opzionale == null) Opzionale = "";

            //B5: un solo MERGE INTO al posto di SELECT COUNT + UPDATE/INSERT.
            //Vanno elencate TUTTE e cinque le colonne della tabella: quelle omesse resterebbero a
            //NULL sul percorso di inserimento, e dimenticare Opzionale cancellerebbe in silenzio la
            //passphrase di OKX, annullando la correzione M5. Nome è la chiave primaria e riceve lo
            //stesso valore di Exchange, come faceva la INSERT precedente.
            Map<String, Object> values = new HashMap<>();
            values.put("Nome", Exchange);
            values.put("Exchange", Exchange);
            values.put("Chiave", Chiave);
            values.put("Segreto", Segreto);
            values.put("Opzionale", Opzionale);
            U_ScriviRecord("EXCHANGEAPI", values, "Nome", connectionPersonale);
    }
    
        
    /**
     * Aggiunge un token alla lista, specifica per exchange, dei token di cui recuperare i trade
     * tramite le API (es. Binance). Upsert sulla chiave "{@code Exchange}_{@code Token}".
     *
     * @param Exchange nome dell'exchange
     * @param Token simbolo del token da aggiungere alla lista
     */
    public static void Pers_ExchangeTokens_Scrivi(String Exchange, String Token) {
        Map<String, Object> values = new HashMap<>();
        values.put("Exchange_Token", Exchange + "_" + Token);
        values.put("Exchange", Exchange);
        values.put("Token", Token);
        U_ScriviRecord("EXCHANGETOKENS", values, "Exchange_Token",connectionPersonale);

    }      
        
    /**
 * Inserisce o aggiorna dinamicamente un record in una tabella del database utilizzando un'unica istruzione SQL {@code MERGE INTO}.
 * <p>
 * Il metodo analizza la mappa di campi {@code fieldValues}, individua la chiave primaria specificata da {@code primaryKeyColumn}
 * e costruisce dinamicamente una query {@code MERGE INTO} che effettua un upsert (inserimento o aggiornamento) del record.
 * <p>
 * Esempio di query generata:
 * <pre>
 * MERGE INTO CLIENTI (ID, Nome, Saldo)
 * KEY (ID)
 * VALUES (?, ?, ?)
 * </pre>
 *
 * <h3>Comportamento</h3>
 * <ul>
 *   <li>Se il record con la chiave primaria esiste → viene aggiornato con i nuovi valori.</li>
 *   <li>Se il record non esiste → viene inserita una nuova riga.</li>
 * </ul>
 *
 * <h3>Note</h3>
 * <ul>
 *   <li>È necessario che la tabella abbia una chiave primaria o un vincolo univoco sulla colonna specificata da {@code primaryKeyColumn}.</li>
 *   <li>Tutte le colonne specificate nella mappa vengono incluse nella clausola {@code VALUES}.</li>
 *   <li>Il metodo è compatibile con H2 e altri database che supportano la sintassi {@code MERGE INTO}.</li>
 * </ul>
 *
 * @param tableName         nome della tabella in cui scrivere il record (es. {@code "CLIENTI"}).
 * @param fieldValues       mappa contenente le coppie {@code nomeColonna → valore} del record da inserire o aggiornare.
 *                          Deve includere anche la chiave primaria.
 * @param primaryKeyColumn  nome della colonna che rappresenta la chiave primaria nella tabella.
 * @param con               connessione JDBC aperta verso il database.
 *
 * <p>
 * <b>Attenzione alle colonne omesse</b>: sul percorso di inserimento le colonne della tabella non
 * presenti in {@code fieldValues} restano a {@code NULL}. La mappa deve quindi elencare <i>tutte</i>
 * le colonne che il record deve avere valorizzate, non solo quelle che stanno cambiando.
 *
 * @param tableName         nome della tabella in cui scrivere il record (es. {@code "CLIENTI"}).
 * @param fieldValues       mappa contenente le coppie {@code nomeColonna → valore} del record da inserire o aggiornare.
 *                          Deve includere anche la chiave primaria.
 * @param primaryKeyColumn  nome della colonna che rappresenta la chiave primaria nella tabella.
 * @param con               connessione JDBC aperta verso il database.
 * @return {@code true} se il record è stato scritto, {@code false} se la scrittura è fallita per un
 *         errore SQL (già registrato con {@link LoggerGC#ScriviErrore}). L'esito è stato introdotto
 *         con la voce B5 perché i chiamanti che prima gestivano da soli la {@code SQLException}
 *         potessero continuare a distinguere il fallimento invece di proseguire come se fosse
 *         andato tutto bene; i chiamanti che non se ne curano possono ignorarlo.
 *
 * @throws IllegalArgumentException se la mappa {@code fieldValues} non contiene la chiave primaria specificata.
 *
 * @see java.sql.Connection
 * @see java.sql.PreparedStatement
 * @see java.sql.SQLException
 */

    public static boolean U_ScriviRecord(String tableName, Map<String, Object> fieldValues, String primaryKeyColumn, Connection con) {
    try {
        //1 Validazione chiave primaria
        Object primaryKeyValue = fieldValues.get(primaryKeyColumn);
        if (primaryKeyValue == null) {
            throw new IllegalArgumentException("La mappa deve contenere il campo chiave: " + primaryKeyColumn);
        }

        //2 Costruzione dinamica delle colonne
        StringBuilder columnsSQL = new StringBuilder();
        StringBuilder placeholdersSQL = new StringBuilder();
        for (String col : fieldValues.keySet()) {
            columnsSQL.append(col).append(", ");
            placeholdersSQL.append("?, ");
        }
        columnsSQL.setLength(columnsSQL.length() - 2);       // rimuove ", "
        placeholdersSQL.setLength(placeholdersSQL.length() - 2);

       //3 Costruzione della query MERGE dinamica
        String sql = String.format("""
            MERGE INTO %s (%s)
            KEY (%s)
            VALUES (%s)
        """, tableName, columnsSQL, primaryKeyColumn, placeholdersSQL);

        //4 Esecuzione con PreparedStatement
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            int i = 1;
            for (Object value : fieldValues.values()) {
                ps.setObject(i++, value);
            }
            ps.executeUpdate();
        }
        return true;

    } catch (SQLException ex) {
        LoggerGC.ScriviErrore(ex);
        return false;
    }
}


        
    /**
     * Legge dinamicamente le righe di una tabella, con filtro opzionale in AND su una o più colonne
     * (tutte in uguaglianza), costruendo la {@code SELECT} a runtime dai parametri.
     *
     * @param tableName nome della tabella da interrogare
     * @param columnsToRead colonne da leggere; {@code null} o vuoto per {@code SELECT *}
     * @param filters mappa colonna → valore da usare come condizione {@code WHERE ... = ? AND ...}; {@code null} o vuota per nessun filtro
     * @param con connessione JDBC su cui eseguire la query
     * @return lista di righe, ciascuna come mappa nome-colonna (maiuscolo) → valore; vuota in caso di errore SQL (già loggato) o nessun risultato
     */
    public static List<Map<String, Object>> U_LeggiRecords(
            String tableName,
            List<String> columnsToRead,
            Map<String, Object> filters,
            Connection con) {

        List<Map<String, Object>> results = new ArrayList<>();

        try {
            // 1. Costruisco la SELECT
            String cols = (columnsToRead == null || columnsToRead.isEmpty())
                    ? "*"
                    : String.join(", ", columnsToRead);

            StringBuilder sql = new StringBuilder("SELECT " + cols + " FROM " + tableName);

            if (filters != null && !filters.isEmpty()) {
                sql.append(" WHERE ");
                for (String col : filters.keySet()) {
                    sql.append(col).append(" = ? AND ");
                }
                sql.setLength(sql.length() - 5); // tolgo ultimo " AND "
            }

            try (PreparedStatement stmt = con.prepareStatement(sql.toString())) {
                // 2. Aggiungo i parametri del filtro
                if (filters != null) {
                    int i = 1;
                    for (Object value : filters.values()) {
                        stmt.setObject(i++, value);
                    }
                }

                // 3. Eseguo query e riempio la lista
                try (ResultSet rs = stmt.executeQuery()) {
                    ResultSetMetaData meta = rs.getMetaData();
                    int colCount = meta.getColumnCount();

                    while (rs.next()) {
                        Map<String, Object> row = new HashMap<>();
                        for (int i = 1; i <= colCount; i++) {
                            row.put(meta.getColumnName(i), rs.getObject(i));
                        }
                        results.add(row);
                    }
                }
            }

        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }

    return results;
}
      
        
        
    /**
     * Legge la lista dei token registrati per un exchange (vedi {@link #Pers_ExchangeTokens_Scrivi}).
     *
     * @param Exchange nome dell'exchange
     * @return lista dei simboli dei token registrati per quell'exchange
     */
    public static List<String> Pers_ExchangeTokens_LeggiTokensExchange(String Exchange) {
        Map<String, Object> filters = new HashMap<>();
        filters.put("Exchange", Exchange);

        //Questa la lista di tutti i token dell'exchange
        List<Map<String, Object>> rows = U_LeggiRecords(
                "EXCHANGETOKENS",
                List.of("Token".toUpperCase()),
                filters,
                connectionPersonale
        );

        // Ritorno solo la lista di String relativa alla colonna Token
        List<String> tokens = rows.stream()
                .map(r -> (String) r.get("Token".toUpperCase()))
                .toList();
        
        return tokens;
    }
        
        /**
         * Rimuove un token dalla lista dei token registrati per un exchange.
         *
         * @param Exchange nome dell'exchange
         * @param Token simbolo del token da rimuovere
         */
        public static void Pers_ExchangeTokens_Cancella(String Exchange,String Token) {
        //completamente da gestire
        Map<String, Object> filters = new HashMap<>();
        filters.put("Exchange_Token", Exchange + "_" + Token);
        U_CancellaRecords("EXCHANGETOKENS", filters);

    }    
        
     /**
      * Cancella dinamicamente le righe di una tabella che soddisfano tutte le condizioni di
      * {@code filters} (in AND, tutte in uguaglianza), costruendo la {@code DELETE} a runtime.
      *
      * @param tableName nome della tabella da cui cancellare
      * @param filters mappa colonna → valore da usare come condizione {@code WHERE ... = ? AND ...}; obbligatoria e non vuota
      * @throws IllegalArgumentException se {@code filters} è nullo o vuoto
      */
     public static void U_CancellaRecords(String tableName, Map<String, Object> filters) {
    try {
        if (filters == null || filters.isEmpty()) {
            throw new IllegalArgumentException("È necessario specificare almeno una condizione per cancellare i record.");
        }

        // 1. Costruisco la DELETE dinamica
        StringBuilder sql = new StringBuilder("DELETE FROM " + tableName + " WHERE ");
        for (String col : filters.keySet()) {
            sql.append(col).append(" = ? AND ");
        }
        sql.setLength(sql.length() - 5); // rimuovo ultimo " AND "

        try (PreparedStatement stmt = connectionPersonale.prepareStatement(sql.toString())) {
            // 2. Setto i parametri
            int i = 1;
            for (Object value : filters.values()) {
                stmt.setObject(i++, value);
            }

            // 3. Eseguo la DELETE
            stmt.executeUpdate();
        }

    } catch (SQLException ex) {
        LoggerGC.ScriviErrore(ex);
    }
}
   
    
            /**
             * Elimina le credenziali API salvate per un exchange.
             *
             * @param Exchange nome/chiave con cui è stata salvata la credenziale (colonna {@code Nome})
             */
            public static void Pers_ExchangeApi_Cancella(String Exchange) {
               //completamente da gestire
        try {
            String checkIfExistsSQL = "DELETE FROM EXCHANGEAPI WHERE Nome = ?";
            try (PreparedStatement checkStatement = connectionPersonale.prepareStatement(checkIfExistsSQL)) {
                checkStatement.setString(1, Exchange);
                checkStatement.executeUpdate();
            }

        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
    }    
        
    
    /**
     *
     * @param address_chain
     * @param VecchioNome
     * @param NuovoNome
     */
    public static void RinominaToken_Scrivi(String address_chain, String VecchioNome, String NuovoNome) {
        if (address_chain == null || address_chain.isEmpty()) {
            throw new IllegalArgumentException("address_chain non pu\u00f2 essere nullo o vuoto.");
        }
        //I nomi delle monete non hanno spazi ai bordi (MovimentiCrypto.NormalizzaNomiMonete): il nuovo nome si scrive sui movimenti
        //a ogni caricamento della tabella, con uno spazio rimetterebbe il token su un'altra pila
        if (VecchioNome != null) VecchioNome = VecchioNome.trim();
        if (NuovoNome != null) NuovoNome = NuovoNome.trim();
        if (VecchioNome == null || VecchioNome.isEmpty()) {
            throw new IllegalArgumentException("VecchioNome non pu\u00f2 essere nullo o vuoto.");
        }
        if (NuovoNome == null || NuovoNome.isEmpty()) {
            throw new IllegalArgumentException("NuovoNome non pu\u00f2 essere nullo o vuoto.");
        }
        //B5: MERGE INTO al posto di SELECT COUNT + UPDATE/INSERT. Qui però l'UPDATE precedente
        //scriveva DI PROPOSITO il solo NuovoNome, lasciando intatto VecchioNome: è il nome
        //ORIGINALE del token, quello a cui viene aggiunto il suffisso " **" della marcatura SCAM,
        //e perderlo sarebbe definitivo. Il MERGE riscrive tutte le colonne elencate, quindi quella
        //protezione va riprodotta esplicitamente: se la riga esiste si riusa il VecchioNome già
        //salvato e si ignora quello passato dal chiamante, esattamente come faceva la UPDATE.
        String[] esistente = RinominaToken_Leggi(address_chain);
        String vecchioNomeDaSalvare = (esistente != null && esistente[0] != null) ? esistente[0] : VecchioNome;

        Map<String, Object> values = new HashMap<>();
        values.put("address_chain", address_chain);
        values.put("VecchioNome", vecchioNomeDaSalvare);
        values.put("NuovoNome", NuovoNome);
        U_ScriviRecord("RINOMINATOKEN", values, "address_chain", connection);
    }
        
    /** Dimentica la rinomina di un token: il suo nome torna quello dei movimenti. */
    static void RinominaToken_Cancella(String address_chain) {
        try (PreparedStatement p = connection.prepareStatement("DELETE FROM RINOMINATOKEN WHERE address_chain = ?")) {
            p.setString(1, address_chain);
            p.executeUpdate();
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
    }

        /**
         * Legge il vecchio e nuovo nome registrati per un token rinominato (es. marcatura SCAM).
         *
         * @param address_chain chiave "{@code Address}_{@code Rete}" del token
         * @return array {@code [VecchioNome, NuovoNome]}; entrambi {@code null} se il token non è mai stato rinominato
         */
        public static String[] RinominaToken_Leggi(String address_chain) {
                String Risultato[] = new String[2];
        try {
            // Connessione al database
            String checkIfExistsSQL = "SELECT address_chain,VecchioNome,NuovoNome FROM RINOMINATOKEN WHERE address_chain = ?";
            try (PreparedStatement checkStatement = connection.prepareStatement(checkIfExistsSQL)) {
                checkStatement.setString(1, address_chain);
                try (ResultSet resultSet = checkStatement.executeQuery()) {
                    if (resultSet.next()) {
                        //Senza spazi ai bordi anche per le righe salvate prima del 02/12/2026 (vedi RinominaToken_Scrivi)
                        Risultato[0] = SenzaSpaziAiBordi(resultSet.getString("VecchioNome"));
                        Risultato[1] = SenzaSpaziAiBordi(resultSet.getString("NuovoNome"));
                    }
                }
            }

        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return Risultato;
        //Con questa query ritorno sia il vecchio che il nuovo nome
    }

    private static final String[] GOPLUSSECURITY_CAMPI = {
        "is_honeypot", "is_blacklisted", "cannot_sell_all", "is_true_token", "is_airdrop_scam",
        "trust_list", "sell_tax", "mintable", "freezable", "closable", "balance_mutable_authority", "trusted_token",
        "fake_token", "holder_count", "dex_count", "is_open_source"
    };

    /**
     * Legge dalla cache i dati di sicurezza GoPlusLabs già verificati per un token (address_chain = Address + "_" + Rete).
     * Ritorna null se il token non è mai stato verificato in precedenza.
     */
    public static Map<String, String> GoPlusSecurity_Leggi(String address_chain) {
        Map<String, String> risultato = null;
        try {
            String sql = "SELECT " + String.join(",", GOPLUSSECURITY_CAMPI) + " FROM GOPLUSSECURITY WHERE address_chain = ?";
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setString(1, address_chain);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        risultato = new HashMap<>();
                        for (String campo : GOPLUSSECURITY_CAMPI) {
                            risultato.put(campo, rs.getString(campo));
                        }
                    }
                }
            }
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return risultato;
    }

    /**
     * Salva nella cache i dati essenziali di sicurezza/affidabilità restituiti da GoPlusLabs per un token,
     * in modo da non dover reinterrogare le API la prossima volta che lo stesso token viene verificato.
     */
    public static void GoPlusSecurity_Scrivi(String address_chain, String rete, String address, Map<String, String> valori) {
        //B5: MERGE INTO al posto di SELECT COUNT + UPDATE/INSERT. La mappa elenca tutte e 20 le
        //colonne della tabella (chiave + Rete + Address + i 16 campi di dettaglio + il timestamp):
        //quelle omesse resterebbero a NULL sul percorso di inserimento, svuotando la cache.
        //I campi che l'API non restituisce su una certa rete restano null com'era già prima.
        Map<String, Object> values = new HashMap<>();
        values.put("address_chain", address_chain);
        values.put("Rete", rete);
        values.put("Address", address);
        for (String campo : GOPLUSSECURITY_CAMPI) {
            values.put(campo, valori.get(campo));
        }
        values.put("TimestampVerifica", System.currentTimeMillis());
        U_ScriviRecord("GOPLUSSECURITY", values, "address_chain", connection);
    }

        /**
         * Legge la giacenza salvata per una moneta di un wallet blockchain.
         *
         * @param wallet_blocco chiave del wallet/blocco (es. "{@code Wallet}_{@code Moneta}")
         * @return la giacenza salvata, o {@code null} se non presente in {@code GIACENZEBLOCKCHAIN}
         */
        public static String GiacenzeWalletMonetaBlockchain_Leggi(String wallet_blocco) {
                String Valore = null;
        try {
            // Connessione al database
            String checkIfExistsSQL = "SELECT Valore FROM GIACENZEBLOCKCHAIN WHERE Wallet_Blocco = ?";
            try (PreparedStatement checkStatement = connectionPersonale.prepareStatement(checkIfExistsSQL)) {
                checkStatement.setString(1, wallet_blocco);
                try (ResultSet resultSet = checkStatement.executeQuery()) {
                    if (resultSet.next()) {
                        Valore = resultSet.getString("Valore");
                    }
                }
            }

        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return Valore;
        //Con questa query ritorno sia il vecchio che il nuovo nome
    }    
        
        /**
         * Salva (o aggiorna) la giacenza di una moneta di un wallet blockchain.
         *
         * @param wallet_blocco chiave del wallet/blocco (es. "{@code Wallet}_{@code Moneta}")
         * @param Valore giacenza da salvare
         */
        public static void GiacenzeWalletMonetaBlockchain_Scrivi(String wallet_blocco, String Valore) {
        //B5: MERGE INTO al posto di SELECT COUNT + UPDATE/INSERT. La tabella ha due sole colonne
        //ed entrambe sono elencate qui: quelle omesse resterebbero a NULL.
        Map<String, Object> values = new HashMap<>();
        values.put("Wallet_Blocco", wallet_blocco);
        values.put("Valore", Valore);
        U_ScriviRecord("GIACENZEBLOCKCHAIN", values, "Wallet_Blocco", connectionPersonale);
    }
        
        /**
         * Legge tutti i token rinominati (es. marcatura SCAM).
         *
         * @return mappa "{@code Address}_{@code Rete}" → nuovo nome del token
         */
        public static Map<String, String> RinominaToken_LeggiTabella() {
        Map<String, String> Mappa_NomiToken = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        try {
            // Connessione al database
            String checkIfExistsSQL = "SELECT * FROM RINOMINATOKEN";
            try (PreparedStatement checkStatement = connection.prepareStatement(checkIfExistsSQL);
                 ResultSet resultSet = checkStatement.executeQuery()) {
                while (resultSet.next()) {
                    String Nome = SenzaSpaziAiBordi(resultSet.getString("NuovoNome"));
                    String ID = resultSet.getString("address_chain");
                    Mappa_NomiToken.put(ID, Nome);
                }
            }

        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return Mappa_NomiToken;
        //Con questa query ritorno sia il vecchio che il nuovo nome
    }

    /** Un nome di token senza spazi all'inizio e alla fine, {@code null} resta {@code null}. */
    private static String SenzaSpaziAiBordi(String nome) {
        return nome == null ? null : nome.trim();
    }
        
        
    

    /**
     * Legge il prezzo salvato per un token identificato da ora+address+chain, cercando prima tra i
     * prezzi personalizzati ({@code connectionPersonale}) e, se assente, tra quelli globali
     * ({@code connection}).
     *
     * @param ora_address_chain chiave "{@code ora}_{@code Address}_{@code Rete}" (address non normalizzato a maiuscolo per la rete Solana, case-sensitive)
     * @return il prezzo salvato, o {@code null} se non trovato o se {@code ora_address_chain} non ha almeno 3 segmenti separati da "_"
     */
    public static String PrezzoAddressChain_Leggi(String ora_address_chain) {
        //System.out.println(ora_address_chain);
        String Risultato = null;
        String OAC[]=ora_address_chain.split("_");
        if (OAC.length<3)
        {
            System.out.println("Errore nella funzione DatabaseH2.PrezzoAddressChain_Leggi, stringa con errore : "+ora_address_chain);
            return null;
        }
        if (!OAC[2].equals("SOL")) ora_address_chain=ora_address_chain.toUpperCase();
        try {
            // Connessione al database
            String checkIfExistsSQL = "SELECT ora_address_chain,prezzo FROM Prezzo_ora_Address_Chain WHERE ora_address_chain = ?";
            try (PreparedStatement checkStatement = connectionPersonale.prepareStatement(checkIfExistsSQL)) {
                checkStatement.setString(1, ora_address_chain);
                try (ResultSet resultSet = checkStatement.executeQuery()) {
                    if (resultSet.next()) {
                        Risultato = resultSet.getString("prezzo");
                    }
                }
            }
            if (Risultato==null){
                //Risultato è null se non ho trovato prezzi personalizzati, nel qual caso cerco tra i prezzi globali
                try (PreparedStatement checkStatement = connection.prepareStatement(checkIfExistsSQL)) {
                    checkStatement.setString(1, ora_address_chain);
                    try (ResultSet resultSet = checkStatement.executeQuery()) {
                        if (resultSet.next()) {
                            Risultato = resultSet.getString("prezzo");
                        }
                    }
                }
            }

        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return Risultato;
    }
    
    /**
     * Legge il prezzo personalizzato salvato per un token identificato da ora+address+chain, solo
     * dai prezzi personalizzati ({@code connectionPersonale}), senza fare fallback su quelli globali.
     *
     * @param ora_address_chain chiave "{@code ora}_{@code Address}_{@code Rete}" (address non normalizzato a maiuscolo per la rete Solana, case-sensitive)
     * @return il prezzo personalizzato salvato, o {@code null} se non trovato o se {@code ora_address_chain} non ha almeno 3 segmenti separati da "_"
     */
    public static String PrezzoAddressChainPers_Leggi(String ora_address_chain) {
        //System.out.println(ora_address_chain);
        String Risultato = null;
        String OAC[]=ora_address_chain.split("_");
        if (OAC.length<3)
        {
            System.out.println("Errore nella funzione DatabaseH2.PrezzoAddressChain_Leggi, stringa con errore : "+ora_address_chain);
            return null;
        }
        if (!OAC[2].equals("SOL")) ora_address_chain=ora_address_chain.toUpperCase();
        try {
            // Connessione al database
            String checkIfExistsSQL = "SELECT ora_address_chain,prezzo FROM Prezzo_ora_Address_Chain WHERE ora_address_chain = ?";
            try (PreparedStatement checkStatement = connectionPersonale.prepareStatement(checkIfExistsSQL)) {
                checkStatement.setString(1, ora_address_chain);
                try (ResultSet resultSet = checkStatement.executeQuery()) {
                    if (resultSet.next()) {
                        Risultato = resultSet.getString("prezzo");
                    }
                }
            }

        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return Risultato;
    }

    



  
    
       /**
        * Legge il prezzo orario salvato per una moneta/data (tabella {@code XXXEUR}), cercando prima
        * tra i prezzi personalizzati ({@code connectionPersonale}) e, se assente, tra quelli globali
        * ({@code connection}).
        *
        * @param dataSimbolo chiave "{@code data ora}_{@code Moneta}"
        * @return il prezzo salvato, o {@code null} se non trovato o se il valore salvato è letteralmente "null"
        */
       public static String XXXEUR_Leggi(String dataSimbolo) {
       
        String Risultato = null;
        try {
            // Connessione al database
            String SQL = "SELECT dataSimbolo,prezzo FROM XXXEUR WHERE dataSimbolo = ?";
            try (PreparedStatement checkStatement = connectionPersonale.prepareStatement(SQL)) {
                checkStatement.setString(1, dataSimbolo);
                try (ResultSet resultSet = checkStatement.executeQuery()) {
                    if (resultSet.next()) {
                        Risultato = resultSet.getString("prezzo");
                    }
                }
            }
            if (Risultato==null){
                //Risultato è null se non ho trovato prezzi personalizzati, nel qual caso cerco tra i prezzi globali
                try (PreparedStatement checkStatement = connection.prepareStatement(SQL)) {
                    checkStatement.setString(1, dataSimbolo);
                    try (ResultSet resultSet = checkStatement.executeQuery()) {
                        if (resultSet.next()) {
                            Risultato = resultSet.getString("prezzo");
                        }
                    }
                }
            }

        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        if (Risultato!=null && Risultato.equalsIgnoreCase("null"))
            {
                System.out.println("DatabaseH2.XXXEUR_LEGGI prezzo Errato "+dataSimbolo);
            return null;
            }
        return Risultato;
    }
   
           /**
            * Legge il prezzo orario personalizzato salvato per una moneta/data (tabella {@code XXXEUR}),
            * solo dai prezzi personalizzati ({@code connectionPersonale}), senza fallback sui prezzi globali.
            *
            * @param dataSimbolo chiave "{@code data ora}_{@code Moneta}"
            * @return il prezzo personalizzato salvato, o {@code null} se non trovato o se il valore salvato è letteralmente "null"
            */
           public static String XXXEUR_LeggiPers(String dataSimbolo) {
       
        String Risultato = null;
        try {
            // Connessione al database
            String SQL = "SELECT dataSimbolo,prezzo FROM XXXEUR WHERE dataSimbolo = ?";
            try (PreparedStatement checkStatement = connectionPersonale.prepareStatement(SQL)) {
                checkStatement.setString(1, dataSimbolo);
                try (ResultSet resultSet = checkStatement.executeQuery()) {
                    if (resultSet.next()) {
                        Risultato = resultSet.getString("prezzo");
                    }
                }
            }

        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        if (Risultato!=null && Risultato.equalsIgnoreCase("null"))
            {
                System.out.println("DatabaseH2.XXXEUR_LEGGI prezzo Errato "+dataSimbolo);
            return null;
            }
        return Risultato;
    }
    
    /**
     * Salva (upsert via {@code MERGE INTO}) il prezzo orario di una moneta/data (tabella
     * {@code XXXEUR}). Nonostante il prefisso "OLD" è l'unica scrittura viva dei prezzi orari.
     *
     * @param dataSimbolo chiave "{@code data ora}_{@code Moneta}"
     * @param prezzo prezzo da salvare
     * @param personalizzato se {@code true} scrive su {@code connectionPersonale}, altrimenti su {@code connection}
     * @throws IllegalArgumentException se {@code dataSimbolo} è nullo o vuoto
     */
    public static void OLD_XXXEUR_Scrivi(String dataSimbolo, String prezzo, boolean personalizzato) {
        if (dataSimbolo == null || dataSimbolo.isEmpty()) {
            throw new IllegalArgumentException("dataSimbolo non può essere nullo o vuoto.");
        }

        Connection connessione = personalizzato ? connectionPersonale : connection;

        String sql = """
        MERGE INTO XXXEUR (dataSimbolo, prezzo)
        KEY (dataSimbolo)
        VALUES (?, ?)
    """;

        try (PreparedStatement ps = connessione.prepareStatement(sql)) {
            ps.setString(1, dataSimbolo);
            ps.setString(2, prezzo);
            ps.executeUpdate();
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
    }

    
    
        
        
    /**
     *
     * @param Gestito
     * @return
     */
    public static String GestitiCoingecko_Leggi(String Gestito) {
        String Risultato = null;
        if (Gestito.split("_").length<2)return null;
        String Rete = Gestito.split("_")[1];
        if (!Rete.equals("SOL")) {
            Gestito = Gestito.toUpperCase();
        }
        try (PreparedStatement checkStatement = connection.prepareStatement("SELECT Address_Chain FROM GESTITICOINGECKO WHERE Address_Chain = ?")) {
            checkStatement.setString(1, Gestito);
            try (ResultSet resultSet = checkStatement.executeQuery()) {
                if (resultSet.next()) {
                    Risultato = resultSet.getString("Address_Chain");
                }
            }
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return Risultato;
    }
            
         
                        
      
  
        
        
         
        
     
        
        
        /**
         * Ricrea da zero la tabella {@code GESTITICOINGECKO} (drop + create) e la ripopola con
         * l'elenco dei token gestiti da Coingecko, tipicamente scaricato via API. Pulisce apostrofi
         * dal simbolo/nome e rimuove l'eventuale suffisso tra parentesi dal nome (mantenuto per
         * compatibilità con i nomi già salvati dalle versioni precedenti).
         *
         * @param Gestiti elenco di righe {@code [Address_Chain, Simbolo, Nome]} da salvare
         */
        public static void GestitiCoingecko_ScriviNuovaTabella(List<String[]> Gestiti) {
        try {
            // Connessione al database
            EseguiDDL(connection, "DROP TABLE IF EXISTS GESTITICOINGECKO");
            EseguiDDL(connection, "CREATE TABLE IF NOT EXISTS GESTITICOINGECKO  (Address_Chain VARCHAR(255) PRIMARY KEY, Simbolo VARCHAR(255), Nome VARCHAR (255))");
            String insertSQL = "INSERT INTO GESTITICOINGECKO (Address_Chain,Simbolo,Nome) VALUES (?, ?, ?)";
            try (PreparedStatement insertStatement = connection.prepareStatement(insertSQL)) {
                for (String[] gestito:Gestiti){
                    //la pulizia degli apostrofi viene mantenuta per non cambiare i nomi salvati rispetto alle versioni precedenti
                    gestito[1]=gestito[1].replace("'", "");
                    gestito[2]=gestito[2].replace("'", "");
                    gestito[2]=gestito[2].split("\\(")[0].trim();//questo serve per eliminare i nomi delle chain tra parentesi nel nome qualora vi fosse
                    insertStatement.setString(1, gestito[0]);
                    insertStatement.setString(2, gestito[1]);
                    insertStatement.setString(3, gestito[2]);
                    insertStatement.executeUpdate();
                }
            }
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
    }
        
      /**
       * Salva (o aggiorna) i metadati di un token Solana identificato dal suo address.
       *
       * @param Address indirizzo del token (mint address, case-sensitive)
       * @param Simbolo simbolo del token
       * @param Nome nome esteso del token
       * @param Tipo tipologia del token
       */
      public static void TokenSolana_AggiungiToken(String Address, String Simbolo, String Nome, String Tipo) {
        //B5: MERGE INTO al posto di SELECT COUNT + UPDATE/INSERT. Tutte e 4 le colonne sono
        //elencate qui: quelle omesse resterebbero a NULL. L'address è la chiave ed è
        //case-sensitive, ma il confronto della KEY è lo stesso della WHERE precedente.
        Map<String, Object> values = new HashMap<>();
        values.put("Address", Address);
        values.put("Simbolo", Simbolo);
        values.put("Nome", Nome);
        values.put("Tipo", Tipo);
        U_ScriviRecord("TOKENSOLANA", values, "Address", connection);
    }
     
        /**
     * Legge i metadati salvati per un token Solana.
     *
     * @param Address indirizzo del token (mint address, case-sensitive)
     * @return array {@code [Simbolo, Nome, Tipo]}, o {@code null} se il token non è presente in {@code TOKENSOLANA}
     */
    public static String[] TokenSolana_Leggi(String Address) {
        String Risultato[]=new String[3];
        try {
            // Connessione al database
            String checkIfExistsSQL = "SELECT Simbolo,Nome,Tipo FROM TOKENSOLANA WHERE Address = ?";
            try (PreparedStatement checkStatement = connection.prepareStatement(checkIfExistsSQL)) {
                checkStatement.setString(1, Address);
                try (ResultSet resultSet = checkStatement.executeQuery()) {
                    if (resultSet.next()) {
                        Risultato[0] = resultSet.getString("Simbolo");
                        Risultato[1] = resultSet.getString("Nome");
                        Risultato[2] = resultSet.getString("Tipo");
                    }else return null;
                }
            }

        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return Risultato;
    }  
        
      
        
    /** Colonne della mappa CoinMarketCap: una riga per moneta, piu' righe per un simbolo con omonimi. */
    static final String SCHEMA_GESTITICOINMARKETCAP =
            "(Symbol VARCHAR(255), CmcId INT, Nome VARCHAR(255), Rango INT, PRIMARY KEY (Symbol, CmcId))";

    /** Una moneta della mappa CoinMarketCap. */
    public static final class MonetaCoinMarketCap {
        public final int Id;
        public final String Nome;
        public final int Rango;

        public MonetaCoinMarketCap(int Id, String Nome, int Rango) {
            this.Id = Id;
            this.Nome = Nome;
            this.Rango = Rango;
        }
    }

    /**
     * Tutte le monete CoinMarketCap con il simbolo indicato, dalla migliore per rank di oggi. Più di una vuol
     * dire omonimi: la scelta fra loro si fa alla data del prezzo, non qui.
     *
     * @param Symbol simbolo del token (confrontato in maiuscolo)
     * @return le monete, lista vuota se il simbolo non è in {@code GESTITICOINMARKETCAP}
     */
    public static List<MonetaCoinMarketCap> GestitiCoinMarketCap_LeggiTutti(String Symbol) {
        List<MonetaCoinMarketCap> ritorno = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT CmcId, Nome, Rango FROM GESTITICOINMARKETCAP WHERE Symbol = ? ORDER BY Rango ASC, CmcId ASC")) {
            ps.setString(1, Symbol.toUpperCase());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) ritorno.add(new MonetaCoinMarketCap(rs.getInt("CmcId"), rs.getString("Nome"), rs.getInt("Rango")));
            }
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return ritorno;
    }

    /**
     * L'ID CoinMarketCap di un simbolo, il primo per rank di oggi se ci sono omonimi (per i prezzi
     * storici usare {@link #GestitiCoinMarketCap_LeggiTutti} e scegliere alla data).
     *
     * @return l'ID, o {@code null} se il simbolo non è in {@code GESTITICOINMARKETCAP}
     */
    public static Integer GestitiCoinMarketCap_Leggi(String Symbol) {
        List<MonetaCoinMarketCap> tutte = GestitiCoinMarketCap_LeggiTutti(Symbol);
        return tutte.isEmpty() ? null : tutte.get(0).Id;
    }

    /** I simboli con più di una moneta nella mappa CoinMarketCap (gli omonimi). */
    public static List<String> GestitiCoinMarketCap_SimboliAmbigui() {
        List<String> ritorno = new ArrayList<>();
        try (Statement st = connection.createStatement();
                ResultSet rs = st.executeQuery("SELECT Symbol FROM GESTITICOINMARKETCAP GROUP BY Symbol HAVING COUNT(*) > 1")) {
            while (rs.next()) ritorno.add(rs.getString(1));
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return ritorno;
    }

    /**
     * Ricrea da zero la tabella {@code GESTITICOINMARKETCAP} (drop + create) e la ripopola con
     * l'elenco delle monete CoinMarketCap, omonimi compresi, tipicamente scaricato via API.
     *
     * @param gestiti elenco di righe {@code [Symbol, CmcId, Nome, Rango]}
     */
    public static void GestitiCoinMarketCap_ScriviNuovaTabella(List<String[]> gestiti) {
        try (Statement stmt = connection.createStatement()) {
            stmt.execute("DROP TABLE IF EXISTS GESTITICOINMARKETCAP");
            stmt.execute("CREATE TABLE GESTITICOINMARKETCAP " + SCHEMA_GESTITICOINMARKETCAP);
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
            return;
        }
        //MERGE e non INSERT: una stessa moneta ripetuta nella risposta non deve far fallire il batch
        String insertSQL = "MERGE INTO GESTITICOINMARKETCAP (Symbol, CmcId, Nome, Rango) KEY (Symbol, CmcId) VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(insertSQL)) {
            for (String[] entry : gestiti) {
                ps.setString(1, entry[0].toUpperCase());
                ps.setInt(2, Integer.parseInt(entry[1]));
                ps.setString(3, entry.length > 2 ? entry[2] : "");
                ps.setInt(4, entry.length > 3 ? Integer.parseInt(entry[3]) : Integer.MAX_VALUE);
                ps.addBatch();
            }
            ps.executeBatch();
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
    }

    /**
     * Cancella dalla cache prezzi le righe di CoinMarketCap dei simboli indicati. Serve una volta sola, per i
     * simboli con omonimi: fino al 2026-09-29 venivano scaricati per la moneta col rank migliore di oggi,
     * spesso non quella del movimento (BIT: Biconomy invece di BitDAO). Cancellati, vengono riscaricati
     * scegliendo l'omonimo per volume.
     *
     * @return quante righe sono state cancellate
     */
    public static int PrezziCoinMarketCap_CancellaSimboli(List<String> Simboli) {
        //Restituisce -1 se la cancellazione non e' andata a buon fine (es. interrotta alla chiusura del
        //programma): il chiamante non deve segnarla come fatta, altrimenti non si ripete piu'.
        if (Simboli == null || Simboli.isEmpty()) return 0;
        //Una sola DELETE con tutti i simboli: la chiave di PrezziNew comincia col timestamp, quindi ogni
        //condizione su exchange/simbolo scorre l'intera tabella (decine di milioni di righe, mezzo minuto a
        //passata). Una DELETE per simbolo, con centinaia di simboli, durava ore e bloccava il programma.
        String segnaposto = String.join(",", java.util.Collections.nCopies(Simboli.size(), "?"));
        try (PreparedStatement ps = connectionPrezzi.prepareStatement(
                "DELETE FROM PrezziNew WHERE exchange LIKE 'CoinMarketCap%' AND symbol IN (" + segnaposto + ")")) {
            for (int k = 0; k < Simboli.size(); k++) ps.setString(k + 1, Simboli.get(k).toUpperCase());
            return ps.executeUpdate();
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
            return -1;
        }
    }
        
        /**
         * Legge un'opzione di sessione dal database principale (tabella {@code OPZIONI}, non
         * cache-ata a differenza delle opzioni personali, vedi {@link #Pers_Opzioni_Leggi(String)}).
         *
         * @param Opzione nome dell'opzione
         * @return il valore salvato, o {@code null} se l'opzione non è presente
         */
        public static String Opzioni_Leggi(String Opzione) {
        String Risultato = null;
        try {
            // Connessione al database
            String checkIfExistsSQL = "SELECT Opzione,valore FROM OPZIONI WHERE Opzione = ?";
            try (PreparedStatement checkStatement = connection.prepareStatement(checkIfExistsSQL)) {
                checkStatement.setString(1, Opzione);
                try (ResultSet resultSet = checkStatement.executeQuery()) {
                    if (resultSet.next()) {
                        Risultato = resultSet.getString("valore");
                    }
                }
            }

        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return Risultato;
    }

    /**
     * Le opzioni del database principale il cui nome comincia con {@code Prefisso} (per esempio {@code ApiKey_}, le chiavi
     * degli explorer da copiare in un profilo nuovo, {@link ProfiliUtente}). Solo i valori non nulli.
     *
     * @return nome → valore, in ordine di nome. Vuota se non ce n'è nessuna o in caso di errore (che va nel log)
     */
    static Map<String, String> Opzioni_LeggiConPrefisso(String Prefisso) {
        Map<String, String> trovate = new TreeMap<>();
        try (PreparedStatement ps = connection.prepareStatement("SELECT Opzione, Valore FROM OPZIONI WHERE Opzione LIKE ? ESCAPE '\\'")) {
            ps.setString(1, Prefisso.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%");
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    if (rs.getString(2) != null) {
                        trovate.put(rs.getString(1), rs.getString(2));
                    }
                }
            }
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return trovate;
    }

    //A1: cache in memoria delle opzioni personali, per evitare di rieseguire la stessa query
    //migliaia di volte dentro il loop del calcolo plusvalenze. La mappa non ammette null,
    //quindi le opzioni assenti dal DB vengono memorizzate con il segnaposto CACHE_OPZIONE_ASSENTE.
    //La cache viene aggiornata/invalidata da Pers_Opzioni_Scrivi e Pers_Opzioni_CancellaOpzione
    //(l'app è a istanza singola grazie al file-lock H2, quindi nessun altro processo può cambiare il DB).
    private static final Map<String, String> CacheOpzioniPersonali = new java.util.concurrent.ConcurrentHashMap<>();
    private static final String CACHE_OPZIONE_ASSENTE = " OPZIONE_ASSENTE ";

    /**
     * Svuota la cache delle opzioni personali. Da chiamare se la tabella {@code OPZIONI} viene
     * modificata senza passare da {@link #Pers_Opzioni_Scrivi} / {@link #Pers_Opzioni_CancellaOpzione}
     * (es. SQL diretto nei test) o quando si collega un database diverso (vedi {@link #CreaoCollegaDatabase()}).
     */
    public static void Pers_Opzioni_InvalidaCache() {
        CacheOpzioniPersonali.clear();
    }

    /** I nomi di tutte le opzioni salvate in {@code personale.mv.db}. */
    static java.util.List<String> Pers_Opzioni_Tutte() {
        java.util.List<String> l = new java.util.ArrayList<>();
        try (Statement st = connectionPersonale.createStatement(); ResultSet rs = st.executeQuery("SELECT Opzione FROM OPZIONI")) {
            while (rs.next()) l.add(rs.getString(1));
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return l;
    }

    /** Le opzioni di {@link #ConOpzioni}, solo per il thread che le prova. */
    private static final ThreadLocal<Map<String, String>> OpzioniInProva = new ThreadLocal<>();

    /**
     * Esegue {@code lavoro} come se le opzioni personali avessero altri valori, senza scriverle: gli altri thread, il file e la cache restano con
     * quelle vere, e se il programma si chiude a metà non resta niente di cambiato. Serve per far vedere l'effetto di una scelta prima di farla
     * ({@link Calcoli_PlusvalenzeNew#Prova}, {@link Principale_ConfrontoRw}). Vale solo nel thread che la chiama.
     */
    static <T> T ConOpzioni(Map<String, String> opzioni, java.util.function.Supplier<T> lavoro) {
        Map<String, String> prima = OpzioniInProva.get(), adesso = new HashMap<>();
        if (prima != null) adesso.putAll(prima);
        adesso.putAll(opzioni);
        OpzioniInProva.set(adesso);
        try {
            return lavoro.get();
        } finally {
            if (prima == null) OpzioniInProva.remove();
            else OpzioniInProva.set(prima);
        }
    }

    /**
     * Legge un'opzione personale (tabella {@code OPZIONI} di {@code connectionPersonale}), servendo
     * dalla cache in memoria {@link #CacheOpzioniPersonali} se già letta in questa sessione. Le
     * letture fallite per errore SQL non vengono messe in cache (per non "congelare" un errore
     * momentaneo per tutta la sessione).
     *
     * @param Opzione nome dell'opzione
     * @return il valore salvato, o {@code null} se l'opzione non è presente
     */
    public static String Pers_Opzioni_Leggi(String Opzione) {
        Map<String, String> inProva = OpzioniInProva.get();
        if (inProva != null && inProva.containsKey(Opzione)) return inProva.get(Opzione);
        String inCache = CacheOpzioniPersonali.get(Opzione);
        if (inCache != null) {
            return CACHE_OPZIONE_ASSENTE.equals(inCache) ? null : inCache;
        }
        String Risultato = null;
        boolean letturaRiuscita = false;
        try {
            // Connessione al database
            String checkIfExistsSQL = "SELECT Opzione,valore FROM OPZIONI WHERE Opzione = ?";
            try (PreparedStatement checkStatement = connectionPersonale.prepareStatement(checkIfExistsSQL)) {
                checkStatement.setString(1, Opzione);
                try (ResultSet resultSet = checkStatement.executeQuery()) {
                    if (resultSet.next()) {
                        Risultato = resultSet.getString("valore");
                    }
                }
            }
            letturaRiuscita = true;
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        //non metto in cache il risultato di una lettura fallita, altrimenti un errore
        //momentaneo del DB resterebbe "congelato" per tutta la sessione
        if (letturaRiuscita) {
            CacheOpzioniPersonali.put(Opzione, Risultato != null ? Risultato : CACHE_OPZIONE_ASSENTE);
        }
        return Risultato;
    }

    /**
     * Variante di {@link #Pers_Opzioni_Leggi(String)} che non ritorna mai {@code null}: se l'opzione
     * non è mai stata scritta nel DB (database nuovo o ripristino parziale) torna
     * {@code ValoreDefault}. Da usare nei punti dove il risultato viene dereferenziato direttamente.
     *
     * @param Opzione nome dell'opzione
     * @param ValoreDefault valore da ritornare se l'opzione non è presente
     * @return il valore salvato, o {@code ValoreDefault} se l'opzione non è presente
     */
    public static String Pers_Opzioni_Leggi(String Opzione, String ValoreDefault) {
        String Risultato = Pers_Opzioni_Leggi(Opzione);
        return Risultato != null ? Risultato : ValoreDefault;
    }
        
        
    /**
     * Inserisce o aggiorna un'opzione nella tabella OPZIONI generali
     *
     * @param Opzione Nome dell'opzione da salvare.
     * @param Valore Valore associato all'opzione.
     */
    public static void Opzioni_Scrivi(String Opzione, String Valore) {
        if (Opzione == null || Opzione.isEmpty()) {
            throw new IllegalArgumentException("Opzione non può essere nulla o vuota.");
        }

        try {
            String sql = """
            MERGE INTO OPZIONI (Opzione, Valore)
            KEY (Opzione)
            VALUES (?, ?)
        """;

            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setString(1, Opzione);
                ps.setString(2, Valore);
                ps.executeUpdate();
            }

        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
    }

    /**
     * Legge dalla cache {@code NORMATIVA_TESTO} lo sha256 salvato per un documento di
     * {@code Normativa/}, senza portare in memoria il testo estratto (che può pesare quanto il
     * documento stesso). Usato per decidere se l'estrazione è ancora valida: se lo sha atteso
     * (quello di {@code fonti.csv}) è diverso da questo, il file è cambiato e va ri-estratto.
     *
     * @param Percorso percorso relativo del documento sotto {@code Normativa/}
     * @return lo sha256 salvato, o {@code null} se il documento non è (ancora) in cache
     */
    public static String NormativaTesto_LeggiSha(String Percorso) {
        String Risultato = null;
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT Sha256 FROM NORMATIVA_TESTO WHERE Percorso = ?")) {
            ps.setString(1, Percorso);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Risultato = rs.getString("Sha256");
                }
            }
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return Risultato;
    }

    /**
     * Legge il testo cachato di un documento di {@code Normativa/}, indipendentemente dallo sha
     * salvato: chi chiama ha già deciso (con {@link #NormativaTesto_LeggiSha(String)}) che la
     * cache è valida.
     *
     * @param Percorso percorso relativo del documento sotto {@code Normativa/}
     * @return il testo estratto, o {@code null} se il documento non è in cache
     */
    public static String NormativaTesto_Leggi(String Percorso) {
        String Risultato = null;
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT Testo FROM NORMATIVA_TESTO WHERE Percorso = ?")) {
            ps.setString(1, Percorso);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Risultato = rs.getString("Testo");
                }
            }
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return Risultato;
    }

    /**
     * Inserisce o aggiorna in cache il testo estratto di un documento di {@code Normativa/}.
     *
     * @param Percorso percorso relativo del documento sotto {@code Normativa/}
     * @param Sha256 sha256 del documento al momento dell'estrazione (da {@code fonti.csv})
     * @param Testo testo estratto
     */
    public static void NormativaTesto_Scrivi(String Percorso, String Sha256, String Testo) {
        try (PreparedStatement ps = connection.prepareStatement("""
                MERGE INTO NORMATIVA_TESTO (Percorso, Sha256, Testo)
                KEY (Percorso)
                VALUES (?, ?, ?)
                """)) {
            ps.setString(1, Percorso);
            ps.setString(2, Sha256);
            ps.setString(3, Testo);
            ps.executeUpdate();
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
    }


     /**
     * Inserisce o aggiorna un'opzione nella tabella OPZIONI personali
     *
     * @param Opzione Nome dell'opzione da salvare.
     * @param Valore Valore associato all'opzione.
     */           
    public static void Pers_Opzioni_Scrivi(String Opzione, String Valore) {
        if (Opzione == null || Opzione.isEmpty()) {
            throw new IllegalArgumentException("Opzione non può essere nulla o vuota.");
        }

        String sql = """
        MERGE INTO OPZIONI (Opzione, Valore)
        KEY (Opzione)
        VALUES (?, ?)
    """;

        try (PreparedStatement ps = connectionPersonale.prepareStatement(sql)) {
            ps.setString(1, Opzione);
            ps.setString(2, Valore);
            ps.executeUpdate();
            //A1: tengo allineata la cache delle opzioni personali
            CacheOpzioniPersonali.put(Opzione, Valore != null ? Valore : CACHE_OPZIONE_ASSENTE);
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
    }

    /**
     * Legge tutte le preferenze provider DeFi salvate.
     *
     * @return Mappa Rete -&gt; {Provider, UrlCustom}
     */
    public static Map<String, String[]> ProviderDefi_LeggiTutti() {
        Map<String, String[]> Risultato = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        //Senza database aperto non ci sono preferenze salvate: i chiamanti ricadono sui default del codice
        if (connection == null) {
            return Risultato;
        }
        try {
            String sql = "SELECT Rete, Provider, UrlCustom FROM PROVIDERDEFI";
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                var resultSet = ps.executeQuery();
                while (resultSet.next()) {
                    Risultato.put(resultSet.getString("Rete"),
                            new String[]{resultSet.getString("Provider"), resultSet.getString("UrlCustom")});
                }
            }
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return Risultato;
    }

    /**
     * Inserisce o aggiorna la preferenza di provider DeFi per una chain.
     *
     * @param Rete Codice chain (es. ETH, CRO, BSC).
     * @param Provider Codice provider scelto (es. ETHERSCAN, BLOCKSCOUT, MORALIS, CRONOSCAN).
     * @param UrlCustom URL Blockscout personalizzato (può essere null/vuoto se non necessario).
     */
    public static void ProviderDefi_Scrivi(String Rete, String Provider, String UrlCustom) {
        if (Rete == null || Rete.isEmpty()) {
            throw new IllegalArgumentException("Rete non può essere nulla o vuota.");
        }

        String sql = """
        MERGE INTO PROVIDERDEFI (Rete, Provider, UrlCustom)
        KEY (Rete)
        VALUES (?, ?, ?)
    """;

        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, Rete);
            ps.setString(2, Provider);
            ps.setString(3, UrlCustom);
            ps.executeUpdate();
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
    }

    /**
     * Migrazione una tantum: sposta GNOSIS da Etherscan a Blockscout anche per chi ha
     * già una preferenza esplicita salvata in PROVIDERDEFI.
     * <p>
     * Serve perché il bottone "Salva" della scheda "Preferenze Provider DeFi" riscrive
     * <b>tutte</b> le righe della tabella con il provider effettivo del momento, non solo
     * quelle modificate: chi ha salvato anche una sola volta ha quindi una riga
     * GNOSIS-&gt;ETHERSCAN esplicita, che vincerebbe sul nuovo default di
     * {@link Importazioni#DeFi_ProviderDefault(String)} e lascerebbe l'importazione rotta
     * dal 01/09/2026, quando Gnosis esce dal piano gratuito di Etherscan V2.
     * <p>
     * Viene toccata solo la riga che vale esattamente ETHERSCAN, e in due modi diversi a
     * seconda dell'URL: se l'utente ha davvero indicato un'istanza Blockscout sua, la riga
     * viene solo spostata su BLOCKSCOUT conservando l'URL; altrimenti viene cancellata, così
     * tornano a valere insieme il provider e l'URL di default. Il secondo caso è quello
     * normale ma <b>non</b> ha l'URL vuoto: la tabella delle opzioni mostra in colonna
     * l'URL Blockscout predefinito anche quando il provider è Etherscan, e il Salva lo
     * scrive tale e quale in UrlCustom. L'URL di default è ripetuto qui come costante
     * perché una migrazione deve restare ferma a com'era il codice quando è stata scritta.
     * <p>
     * L'opzione di controllo è versionata (come {@code OKX_ArchivioProposto}): cambiando il
     * valore atteso la migrazione si ripete una volta sola ovunque.
     */
    private static void ProviderDefi_MigraGnosisSuBlockscout() {
        final String OPZIONE = "MigrazioneProviderDefi_Gnosis";
        final String VALORE = "SI-BLOCKSCOUT";
        final String URL_DEFAULT = "https://gnosis.blockscout.com/api";
        try {
            if (VALORE.equals(Opzioni_Leggi(OPZIONE))) {
                return;
            }
            int Spostate = 0;
            //Prima l'URL personalizzato: passando a BLOCKSCOUT la riga esce dal filtro della DELETE
            String sql = "UPDATE PROVIDERDEFI SET Provider='BLOCKSCOUT' WHERE UPPER(Rete)='GNOSIS' AND UPPER(Provider)='ETHERSCAN'"
                    + " AND UrlCustom IS NOT NULL AND TRIM(UrlCustom)<>'' AND TRIM(UrlCustom)<>?";
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setString(1, URL_DEFAULT);
                Spostate += ps.executeUpdate();
            }
            sql = "DELETE FROM PROVIDERDEFI WHERE UPPER(Rete)='GNOSIS' AND UPPER(Provider)='ETHERSCAN'";
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                Spostate += ps.executeUpdate();
            }
            if (Spostate > 0) {
                LoggerGC.logInfo("Preferenza provider DeFi di GNOSIS spostata su Blockscout: Etherscan non sarà più gratuito per questa chain dal 01/09/2026.");
            }
            Opzioni_Scrivi(OPZIONE, VALORE);
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
    }

    /**
     * Migrazione una tantum: riporta BASE sul provider predefinito (i nodi pubblici, {@link NodoPubblicoDefi}) per chi
     * aveva una riga BASE-&gt;BLOCKSCOUT salvata. Dal 10/10/2026 la PRO API di Blockscout risponde 402 su Base anche con
     * la chiave gratuita, e la riga salvata vincerebbe sul nuovo default lasciando l'importazione rotta.
     * <p>
     * Stessa logica di {@link #ProviderDefi_MigraGnosisSuBlockscout}: il Salva delle preferenze scrive tutte le righe
     * con l'URL di default in colonna, quindi si cancella la riga quando l'URL e' vuoto o e' quello di default, e si
     * lascia stare chi ha indicato un'istanza Blockscout sua. Le righe MORALIS non si toccano: Moralis non e' piu'
     * gratuito, ma chi lo ha scelto puo' avere un piano a pagamento.
     */
    private static void ProviderDefi_MigraBaseSuNodoPubblico() {
        final String OPZIONE = "MigrazioneProviderDefi_Base";
        final String VALORE = "SI-NODOPUBBLICO";
        final String URL_DEFAULT = "https://base.blockscout.com/api";
        try {
            if (VALORE.equals(Opzioni_Leggi(OPZIONE))) {
                return;
            }
            String sql = "DELETE FROM PROVIDERDEFI WHERE UPPER(Rete)='BASE' AND UPPER(Provider)='BLOCKSCOUT'"
                    + " AND (UrlCustom IS NULL OR TRIM(UrlCustom)='' OR TRIM(UrlCustom)=?)";
            int Spostate;
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setString(1, URL_DEFAULT);
                Spostate = ps.executeUpdate();
            }
            if (Spostate > 0) {
                LoggerGC.logInfo("Preferenza provider DeFi di BASE riportata sui nodi pubblici: Blockscout non e' piu' gratuito per questa chain dal 10/10/2026.");
            }
            Opzioni_Scrivi(OPZIONE, VALORE);
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
    }

    /**
     * I nomi delle monete non hanno spazi ai bordi dal 02/12/2026 ({@link MovimentiCrypto#NormalizzaNomiMonete}): un prezzo
     * personalizzato salvato per nome con uno spazio (un NFT senza simbolo, {@code " (0X…)"}) non verrebbe più riletto. Una volta sola,
     * come {@link #PrezziPersonalizzati_MigraSymbolMaiuscolo}: il simbolo senza spazi, senza mai sovrascrivere un prezzo che c'è già.
     */
    private static void PrezziPersonalizzati_MigraSymbolSenzaSpazi() {
        final String OPZIONE = "MigrazionePrezziPersonalizzati_SymbolSenzaSpazi";
        try {
            if ("SI".equals(Pers_Opzioni_Leggi(OPZIONE))) return;
            java.util.Map<String, String> rinomine = new java.util.LinkedHashMap<>();
            try (PreparedStatement ps = connectionPersonale.prepareStatement(
                    "SELECT DISTINCT symbol FROM PrezziNew WHERE rete = '' AND address = '' AND symbol <> TRIM(symbol)");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) rinomine.put(rs.getString(1), rs.getString(1).trim());
            }
            int n = PrezziPersonalizzati_RinominaSimboli(rinomine);
            if (n > 0) LoggerGC.logInfo("Prezzi personalizzati: tolti gli spazi ai bordi del simbolo su " + n + " prezzi salvati per nome.");
            Pers_Opzioni_Scrivi(OPZIONE, "SI");
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
    }

    /**
     * Sposta i prezzi personalizzati salvati <b>per nome</b> (rete e indirizzo vuoti) da un simbolo a un altro, quando il nome della
     * moneta cambia (nomi degli NFT, {@link IdentitaNFT#NormalizzaArchivio}). I prezzi per indirizzo e rete non dipendono dal nome e non
     * si toccano. Un prezzo che c'è già con il simbolo nuovo (stesso istante, fonte e gruppo) resta e quello vecchio si lascia com'è.
     *
     * @param rinomine simbolo vecchio → simbolo nuovo (il confronto è sul maiuscolo, come la chiave di {@code PrezziNew})
     * @return quanti prezzi sono stati spostati
     */
    static int PrezziPersonalizzati_RinominaSimboli(java.util.Map<String, String> rinomine) {
        return PrezziPersonalizzati_RinominaSimboli(rinomine, Long.MIN_VALUE, Long.MAX_VALUE);
    }

    /**
     * Come {@link #PrezziPersonalizzati_RinominaSimboli(java.util.Map)}, solo per i prezzi con l'istante fra {@code tsMin} e {@code tsMax}:
     * serve quando un nome vecchio diventa più nomi nuovi (divisione di un NFT per numero del token) e il prezzo va a quello del
     * movimento del suo istante.
     */
    static int PrezziPersonalizzati_RinominaSimboli(java.util.Map<String, String> rinomine, long tsMin, long tsMax) {
        if (rinomine == null || rinomine.isEmpty() || connectionPersonale == null) return 0;
        int spostati = 0;
        String select = "SELECT timestamp, exchange, prezzo, gruppo FROM PrezziNew WHERE rete = '' AND address = '' AND symbol = ?"
                + " AND timestamp BETWEEN ? AND ?";
        String esiste = "SELECT COUNT(*) FROM PrezziNew WHERE timestamp = ? AND exchange = ? AND symbol = ? AND rete = '' AND address = '' AND gruppo = ?";
        String inserisci = "INSERT INTO PrezziNew (timestamp, exchange, symbol, prezzo, rete, address, gruppo) VALUES (?, ?, ?, ?, '', '', ?)";
        String cancella = "DELETE FROM PrezziNew WHERE timestamp = ? AND exchange = ? AND symbol = ? AND rete = '' AND address = '' AND gruppo = ?";
        try (PreparedStatement psS = connectionPersonale.prepareStatement(select);
             PreparedStatement psE = connectionPersonale.prepareStatement(esiste);
             PreparedStatement psI = connectionPersonale.prepareStatement(inserisci);
             PreparedStatement psD = connectionPersonale.prepareStatement(cancella)) {
            for (java.util.Map.Entry<String, String> r : rinomine.entrySet()) {
                if (r.getKey() == null || r.getValue() == null) continue;
                String vecchio = r.getKey();
                String nuovo = r.getValue().trim().toUpperCase(java.util.Locale.ROOT);
                //Il vecchio si cerca com'è e in maiuscolo: la chiave è maiuscola, ma la migrazione degli spazi passa il valore salvato
                for (String chiave : new java.util.LinkedHashSet<>(java.util.List.of(vecchio, vecchio.toUpperCase(java.util.Locale.ROOT)))) {
                    if (chiave.equals(nuovo)) continue;
                    java.util.List<Object[]> righe = new java.util.ArrayList<>();
                    psS.setString(1, chiave);
                    psS.setLong(2, tsMin);
                    psS.setLong(3, tsMax);
                    try (ResultSet rs = psS.executeQuery()) {
                        while (rs.next()) righe.add(new Object[]{rs.getLong(1), rs.getString(2), rs.getDouble(3), rs.getString(4)});
                    }
                    for (Object[] x : righe) {
                        psE.setLong(1, (Long) x[0]);
                        psE.setString(2, (String) x[1]);
                        psE.setString(3, nuovo);
                        psE.setString(4, (String) x[3]);
                        boolean presente;
                        try (ResultSet rs = psE.executeQuery()) {
                            presente = rs.next() && rs.getInt(1) > 0;
                        }
                        if (presente) continue;
                        psI.setLong(1, (Long) x[0]);
                        psI.setString(2, (String) x[1]);
                        psI.setString(3, nuovo);
                        psI.setDouble(4, (Double) x[2]);
                        psI.setString(5, (String) x[3]);
                        psI.executeUpdate();
                        psD.setLong(1, (Long) x[0]);
                        psD.setString(2, (String) x[1]);
                        psD.setString(3, chiave);
                        psD.setString(4, (String) x[3]);
                        psD.executeUpdate();
                        spostati++;
                    }
                }
            }
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return spostati;
    }

    /**
     * Migrazione una tantum: porta a MAIUSCOLO il campo {@code symbol} dei prezzi personalizzati
     * salvati "per nome" (righe di {@code PrezziNew} su {@code connectionPersonale} con
     * {@code rete=''} e {@code address=''}).
     * <p>
     * In {@code PrezziNew} il simbolo per la ricerca per nome è per convenzione sempre maiuscolo:
     * tutte le fonti prezzo lo normalizzano (CoinMarketCap, CCXT) e tutti i lettori confrontano
     * dopo {@code symbol.toUpperCase()}. {@link #InserisciPrezzoPresonalizzato} era l'unica a
     * scriverlo verbatim, quindi un prezzo personalizzato su un token/NFT dal nome non maiuscolo
     * (tipico degli NFT inseriti a mano, es. {@code "OWP (indirizzo)"}) veniva salvato ma mai
     * riletto. Il writer è stato corretto; questa migrazione recupera le righe già presenti.
     * <p>
     * Si usa MERGE+DELETE riga per riga (non un {@code UPDATE ... SET symbol=UPPER(symbol)}) per
     * non violare la chiave primaria {@code (timestamp, exchange, symbol, rete, address, gruppo)}
     * nel caso raro in cui, per lo stesso istante/exchange, esista già la variante maiuscola.
     */
    private static void PrezziPersonalizzati_MigraSymbolMaiuscolo() {
        //Il flag sta in personale.mv.db (Pers_Opzioni_*), accanto ai dati che migra: se si ripristina
        //un personale.mv.db da backup su un database.mv.db piu' recente, la migrazione riparte.
        final String OPZIONE = "MigrazionePrezziPersonalizzati_SymbolMaiuscolo";
        final String VALORE = "SI";
        try {
            if (VALORE.equals(Pers_Opzioni_Leggi(OPZIONE))) {
                return;
            }
            java.util.List<Object[]> daMigrare = new java.util.ArrayList<>();
            //`gruppo` viaggia insieme alla riga: fa parte della chiave primaria, quindi una MERGE con
            //KEY parziale aggiornerebbe la riga di un altro gruppo e la DELETE ne cancellerebbe più
            //di una. Oggi il gruppo è sempre 'TUTTI' e la differenza non si vede, ma la migrazione
            //deve restare corretta quando la preferenza prezzi per gruppo wallet esisterà davvero.
            String select = "SELECT timestamp, exchange, symbol, prezzo, gruppo FROM PrezziNew "
                    + "WHERE rete = '' AND address = '' AND symbol <> UPPER(symbol)";
            try (PreparedStatement ps = connectionPersonale.prepareStatement(select);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    daMigrare.add(new Object[]{rs.getLong(1), rs.getString(2), rs.getString(3),
                        rs.getDouble(4), rs.getString(5)});
                }
            }
            if (!daMigrare.isEmpty()) {
                String merge = "MERGE INTO PrezziNew (timestamp, exchange, symbol, prezzo, rete, address, gruppo) "
                        + "KEY (timestamp, exchange, symbol, rete, address, gruppo) VALUES (?, ?, ?, ?, '', '', ?)";
                String del = "DELETE FROM PrezziNew WHERE timestamp = ? AND exchange = ? AND symbol = ? "
                        + "AND rete = '' AND address = '' AND gruppo = ?";
                try (PreparedStatement psM = connectionPersonale.prepareStatement(merge);
                     PreparedStatement psD = connectionPersonale.prepareStatement(del)) {
                    for (Object[] r : daMigrare) {
                        psM.setLong(1, (Long) r[0]);
                        psM.setString(2, (String) r[1]);
                        psM.setString(3, ((String) r[2]).toUpperCase());
                        psM.setDouble(4, (Double) r[3]);
                        psM.setString(5, (String) r[4]);
                        psM.executeUpdate();
                        psD.setLong(1, (Long) r[0]);
                        psD.setString(2, (String) r[1]);
                        psD.setString(3, (String) r[2]);
                        psD.setString(4, (String) r[4]);
                        psD.executeUpdate();
                    }
                }
                LoggerGC.logInfo("Prezzi personalizzati: normalizzati a maiuscolo " + daMigrare.size()
                        + " simboli salvati per nome (prima non venivano riletti).");
            }
            Pers_Opzioni_Scrivi(OPZIONE, VALORE);
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
    }

    /**
     * Cancella tutte le preferenze provider DeFi salvate dall'utente, in modo che
     * DeFi_ProviderEffettivo/DeFi_ProviderBlockscoutUrl tornino a usare i default
     * hardcoded nel codice per ogni chain.
     */
    public static void ProviderDefi_CancellaTutti() {
        String sql = "DELETE FROM PROVIDERDEFI";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.executeUpdate();
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
    }

    /** Cancella la preferenza provider DeFi salvata per una chain: torna la scelta automatica ({@code DeFi_ProviderEffettivo}). */
    public static void ProviderDefi_Cancella(String Rete) {
        String sql = "DELETE FROM PROVIDERDEFI WHERE UPPER(Rete)=UPPER(?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, Rete);
            ps.executeUpdate();
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
    }

                
                
    /**
     * Cancella un'opzione dalla tabella {@code OPZIONI} di {@code connectionPersonale} (il database principale ha una
     * tabella con lo stesso nome, che non c'entra) e invalida l'eventuale voce corrispondente
     * nella cache delle opzioni personali {@link #CacheOpzioniPersonali}, così la prossima lettura
     * tramite {@link #Pers_Opzioni_Leggi(String)} reinterroga il database.
     *
     * @param Opzione nome dell'opzione da cancellare
     */
    public static void Pers_Opzioni_CancellaOpzione(String Opzione) {
        try {
            String checkIfExistsSQL = "DELETE FROM OPZIONI WHERE Opzione = ?";
            try (PreparedStatement checkStatement = connectionPersonale.prepareStatement(checkIfExistsSQL)) {
                checkStatement.setString(1, Opzione);
                checkStatement.executeUpdate();
            }
            //A1: invalido l'eventuale valore in cache così la prossima lettura reinterroga il DB
            CacheOpzioniPersonali.remove(Opzione);

        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
    }

    // =================================================================================================
    // COMPATTAZIONE DEI FILE H2
    // =================================================================================================
    /**
     * Percentuale di riempimento dei chunk sotto la quale la compattazione vale la pena.
     *
     * <p>Misurata sull'archivio di sviluppo: {@code prezzi.mv.db} sta a <b>35</b> con 2.847 MB di file
     * per 565 MB di dati, {@code database.mv.db} sta a <b>84</b>. La soglia sta in mezzo apposta,
     * perché la compattazione di un file già in ordine costa tempo e non restituisce niente.
     */
    static final int SOGLIA_RIEMPIMENTO_COMPATTAZIONE = 60;

    /**
     * Dimensione sotto la quale non si compatta comunque: su un file piccolo anche il 20% di spazio
     * morto sono pochi MB, e non valgono l'attesa alla chiusura.
     */
    static final long SOGLIA_DIMENSIONE_COMPATTAZIONE = 50L * 1024L * 1024L;

    /**
     * Codice di errore H2 {@code DATABASE_IS_CLOSED}: {@code SHUTDOWN} chiude il database mentre lo sta
     * eseguendo, quindi il driver lo incontra rilasciando lo statement. Non è un fallimento.
     */
    private static final int ERRORE_H2_DATABASE_CHIUSO = 90121;

    /**
     * Quanto spazio morto contiene il file di un database, senza aprire né leggere niente di pesante.
     *
     * <p>I due valori arrivano da {@code INFORMATION_SCHEMA.SETTINGS}, che MVStore tiene già calcolati:
     * l'interrogazione costa poche decine di millisecondi anche su un file da qualche GB, ed è questo
     * che permette di decidere alla chiusura se conviene compattare invece di compattare sempre.
     */
    public static class StatoCompattazione {

        /** Percentuale di riempimento dei chunk ({@code info.CHUNKS_FILL_RATE}), -1 se non leggibile. */
        public int Riempimento = -1;
        /** Dimensione del file in byte ({@code info.FILE_SIZE}), -1 se non leggibile. */
        public long DimensioneFile = -1;

        /** @return i byte di dati vivi stimati, cioè quanto resterebbe dopo la compattazione */
        public long DimensioneUtile() {
            if (Riempimento < 0 || DimensioneFile < 0) {
                return -1;
            }
            return DimensioneFile * Riempimento / 100L;
        }

        /** @return i byte che la compattazione libererebbe, 0 se non calcolabile */
        public long SpazioRecuperabile() {
            long utile = DimensioneUtile();
            return utile < 0 ? 0 : DimensioneFile - utile;
        }

        /** @return {@code true} se il file è abbastanza grande e abbastanza sprecato da valere la compattazione */
        public boolean Conviene() {
            return Riempimento >= 0
                    && Riempimento < SOGLIA_RIEMPIMENTO_COMPATTAZIONE
                    && DimensioneFile >= SOGLIA_DIMENSIONE_COMPATTAZIONE;
        }
    }

    /**
     * Legge lo stato di frammentazione del file di una connessione aperta.
     *
     * @param Connessione connessione da interrogare; {@code null} è ammesso e produce uno stato vuoto
     * @return lo stato letto, con i campi a -1 se non è stato possibile leggerli
     */
    public static StatoCompattazione LeggiStatoCompattazione(Connection Connessione) {
        StatoCompattazione stato = new StatoCompattazione();
        if (Connessione == null) {
            return stato;
        }
        String sql = "SELECT SETTING_NAME, SETTING_VALUE FROM INFORMATION_SCHEMA.SETTINGS "
                + "WHERE SETTING_NAME IN ('info.CHUNKS_FILL_RATE', 'info.FILE_SIZE')";
        try (Statement st = Connessione.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                String nome = rs.getString(1);
                String valore = rs.getString(2);
                try {
                    if ("info.CHUNKS_FILL_RATE".equals(nome)) {
                        stato.Riempimento = Integer.parseInt(valore.trim());
                    } else if ("info.FILE_SIZE".equals(nome)) {
                        stato.DimensioneFile = Long.parseLong(valore.trim());
                    }
                } catch (NumberFormatException ignorata) {
                    //Un valore illeggibile lascia il campo a -1, che Conviene() tratta come "non compattare"
                }
            }
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return stato;
    }

    /**
     * Esegue {@code SHUTDOWN DEFRAG} su una connessione. Al ritorno il database è <b>chiuso</b> e il
     * lock del file rilasciato: è responsabilità del chiamante riaprirlo se la sessione continua.
     *
     * @param Connessione connessione su cui eseguire la compattazione
     * @return {@code true} se la compattazione è andata a buon fine
     */
    private static boolean EseguiDefrag(Connection Connessione) {
        try (Statement st = Connessione.createStatement()) {
            st.execute("SHUTDOWN DEFRAG");
            return true;
        } catch (SQLException ex) {
            if (ex.getErrorCode() == ERRORE_H2_DATABASE_CHIUSO) {
                return true;
            }
            LoggerGC.ScriviErrore(ex);
            return false;
        }
    }

    /**
     * Compatta {@code prezzi.mv.db}, recuperando lo spazio che {@code AUTO_COMPACT_FILL_RATE=0} non
     * libera mai da solo. Non cancella nessuna riga: al termine il contenuto è identico.
     *
     * <p>Sull'archivio di sviluppo porta il file da 2.847 MB a 565 MB in circa 11 secondi, a parità di
     * 15.063.245 righe.
     *
     * <p>Se la riapertura fallisce, {@link #connectionPrezzi} resta valorizzata con la connessione
     * <b>chiusa</b> anziché essere azzerata: i chiamanti in {@code Prezzi} sono tutti dentro un
     * {@code catch (SQLException)}, mentre un {@code null} darebbe {@code NullPointerException} lungo
     * percorsi che nessuno di loro protegge.
     *
     * @param Riapri {@code true} per riaprire la connessione al termine (obbligatorio se la sessione
     *               continua); {@code false} quando si sta chiudendo l'applicazione
     * @return {@code true} se la compattazione — e, se richiesta, la riapertura — sono riuscite
     */
    public static boolean CompattaPrezzi(boolean Riapri) {
        if (connectionPrezzi == null) {
            return false;
        }
        EsitoCompattazione esito = CompattaConCopia(connectionPrezzi, RecuperoDatabase.FILE_PREZZI,
                VarStatiche.getDBPrezzi() + OPZIONI_H2_PREZZI, Riapri);
        if (esito.riaperta != null) {
            connectionPrezzi = esito.riaperta;
        }
        return esito.compattato && (!Riapri || esito.riaperta != null);
    }

    /**
     * Compatta {@code database.mv.db}, con le stesse regole di {@link #CompattaPrezzi(boolean)}.
     *
     * <p>Recupera molto meno — il file sta intorno agli 84% di riempimento — ma le tabelle
     * {@code XXXEUR} e {@code PREZZO_ORA_ADDRESS_CHAIN} lo fanno crescere di continuo, e la
     * compattazione è comunque a costo di sole righe morte.
     *
     * @param Riapri {@code true} per riaprire la connessione al termine
     * @return {@code true} se la compattazione — e, se richiesta, la riapertura — sono riuscite
     */
    public static boolean CompattaPrincipale(boolean Riapri) {
        if (connection == null) {
            return false;
        }
        //Nessuna cache da invalidare dopo la riapertura: la compattazione non cambia il contenuto, solo
        //come è disposto nel file, quindi quello che è già stato letto resta valido
        EsitoCompattazione esito = CompattaConCopia(connection, RecuperoDatabase.FILE_PRINCIPALE,
                VarStatiche.getDBPrincipale(), Riapri);
        if (esito.riaperta != null) {
            connection = esito.riaperta;
        }
        return esito.compattato && (!Riapri || esito.riaperta != null);
    }

    /** Esito di {@link #CompattaConCopia}: se ha compattato e la connessione riaperta ({@code null} se non richiesta o fallita). */
    private static final class EsitoCompattazione {

        final boolean compattato;
        final Connection riaperta;

        EsitoCompattazione(boolean compattato, Connection riaperta) {
            this.compattato = compattato;
            this.riaperta = riaperta;
        }
    }

    /**
     * Compatta un database con una copia di sicurezza davanti: {@code SHUTDOWN} normale (libera il lock del
     * file, perché un {@code .mv.db} aperto non è copiabile), copia in {@code <nome>.mv.db.precompattazione}
     * ({@link RecuperoDatabase#creaCopiaPrecompattazione}), riapertura e solo allora {@code SHUTDOWN DEFRAG}.
     *
     * <p>Se la copia non riesce (spazio, disco) <b>non si compatta</b>: la compattazione è un'ottimizzazione, la
     * copia è la rete che la rende sicura. Dopo lo {@code SHUTDOWN} il database è chiuso, quindi con
     * {@code Riapri} si riapre comunque, compattato o no.
     *
     * @param corrente connessione aperta del database
     * @param file     nome del file senza estensione (costanti di {@link RecuperoDatabase})
     * @param url      URL JDBC completa di opzioni, la stessa con cui il database è stato aperto
     */
    private static EsitoCompattazione CompattaConCopia(Connection corrente, String file, String url, boolean Riapri) {
        boolean compattato = false;
        boolean chiuso = EseguiShutdown(corrente);
        try {
            corrente.close();
        } catch (SQLException ignorata) {
            //Il database è già chiuso da SHUTDOWN: la chiusura dell'oggetto è solo pulizia
        }
        if (chiuso) {
            try {
                String cartella = VarStatiche.getCartellaDatabase(file);
                RecuperoDatabase.creaCopiaPrecompattazione(cartella, file);
                //Solo database.mv.db (dati dell'utente, meno di un secondo): la copia deve coincidere con l'originale
                //chiuso prima di compattare, altrimenti la si scarta e non si compatta
                String improntaCopia = RecuperoDatabase.FILE_PRINCIPALE.equals(file)
                        ? RecuperoDatabase.improntaCopiaVerificata(cartella, file) : null;
                Connection daCompattare = DriverManager.getConnection(url, usernameH2, passwordH2);
                try {
                    compattato = EseguiDefrag(daCompattare);
                } finally {
                    try {
                        daCompattare.close();
                    } catch (SQLException ignorata) {
                        //Come sopra: SHUTDOWN DEFRAG ha già chiuso il database
                    }
                }
                //Il file compattato deve avere lo stesso contenuto della copia, altrimenti si torna alla copia
                if (compattato && improntaCopia != null && !RecuperoDatabase.confermaCompattazione(cartella, file, improntaCopia)) {
                    compattato = false;
                    LoggerGC.ScriviErrore(new IOException("Compattazione di " + file + ".mv.db non confermata, ripristinata la copia di sicurezza"));
                }
            } catch (IOException | SQLException ex) {
                //Un errore dopo il DEFRAG (conferma, ripristino della copia) non lascia dire che sia andata bene
                compattato = false;
                LoggerGC.ScriviErrore(ex);
            }
        }
        Connection riaperta = null;
        if (Riapri) {
            try {
                riaperta = DriverManager.getConnection(url, usernameH2, passwordH2);
            } catch (SQLException ex) {
                LoggerGC.ScriviErrore(ex);
            }
        }
        return new EsitoCompattazione(compattato, riaperta);
    }

    /**
     * Una <b>nuova</b> connessione allo stesso database già aperto dall'applicazione, con lo stesso URL e le stesse
     * opzioni: serve al controllo in background ({@link RecuperoDatabase#VerificaEEliminaCopieInBackground()}), che
     * non deve bloccare la connessione dell'applicazione per la durata di una scansione. Chiuderla non chiude il
     * database, perché la connessione dell'applicazione resta aperta.
     *
     * @param file una delle costanti {@code RecuperoDatabase.FILE_*}
     */
    static Connection NuovaConnessione(String file) throws SQLException {
        switch (file) {
            case RecuperoDatabase.FILE_PRINCIPALE:
                return DriverManager.getConnection(VarStatiche.getDBPrincipale(), usernameH2, passwordH2);
            case RecuperoDatabase.FILE_PERSONALE:
                return DriverManager.getConnection(VarStatiche.getDBPersonale(), usernameH2, passwordH2);
            default:
                return DriverManager.getConnection(VarStatiche.getDBPrezzi() + OPZIONI_H2_PREZZI, usernameH2, passwordH2);
        }
    }

    /**
     * Esegue {@code SHUTDOWN} (senza compattare) su una connessione: il database si chiude normalmente e il
     * lock del file viene rilasciato.
     *
     * @return {@code true} se il database risulta chiuso
     */
    private static boolean EseguiShutdown(Connection Connessione) {
        try (Statement st = Connessione.createStatement()) {
            st.execute("SHUTDOWN");
            return true;
        } catch (SQLException ex) {
            if (ex.getErrorCode() == ERRORE_H2_DATABASE_CHIUSO) {
                return true;
            }
            LoggerGC.ScriviErrore(ex);
            return false;
        }
    }

    // ============================================================================
    //  Storico delle modifiche ai movimenti (MOVIMENTI_STORICO, personale.mv.db)
    //  Meccanica completa in nocommit/Documentazione/Analisi_Storico_Modifiche_Movimenti.md
    // ============================================================================

    /**
     * @return {@code true} se la tabella esiste ma <b>non</b> ha la colonna indicata (nomi in maiuscolo,
     *         come li cataloga H2); {@code false} anche quando la tabella non esiste affatto
     */
    private static boolean TabellaSenzaColonna(Statement st, String Tabella, String Colonna) throws SQLException {
        try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES "
                + "WHERE TABLE_NAME = '" + Tabella + "'")) {
            if (!rs.next() || rs.getInt(1) == 0) {
                return false;
            }
        }
        try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS "
                + "WHERE TABLE_NAME = '" + Tabella + "' AND COLUMN_NAME = '" + Colonna + "'")) {
            return rs.next() && rs.getInt(1) == 0;
        }
    }

    /**
     * Scrive una voce di storico.
     *
     * @param Lignaggio identificativo della catena di modifiche, campo {@code [42]} del movimento
     * @param DataModifica parametro <b>in ingresso</b>, non generato qui: deve essere l'istante in cui
     *        la modifica è avvenuta, non quello (successivo, anche di molto) del salvataggio — è ciò
     *        che ordina le versioni dentro il lignaggio
     * @return {@code true} se la riga è stata scritta
     */
    public static boolean StoricoMovimenti_Scrivi(String Lignaggio, String IdNuovo, String IdVecchio,
            String RigaOriginale, String Operazione, long DataModifica) {
        String sql = "INSERT INTO MOVIMENTI_STORICO "
                + "(Lignaggio, DataModifica, IdMovimentoNuovo, IdMovimentoVecchio, RigaOriginale, Operazione) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connectionPersonale.prepareStatement(sql)) {
            ps.setString(1, Lignaggio);
            ps.setLong(2, DataModifica);
            ps.setString(3, IdNuovo);
            ps.setString(4, IdVecchio);
            ps.setString(5, RigaOriginale);
            ps.setString(6, Operazione);
            ps.executeUpdate();
            return true;
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
            return false;
        }
    }

    /**
     * Tutte le versioni precedenti di un movimento, dalla più recente.
     *
     * <p>La lettura è per <b>lignaggio</b> e non per ID: è ciò che rende l'elenco completo anche quando
     * una modifica ha ricalcolato l'ID: con la chiave sull'ID, una versione salvata quando il movimento
     * si chiamava ancora in un altro modo resterebbe agganciata a un ID che non esiste più e l'utente
     * non la vedrebbe mai.</p>
     *
     * @param Lignaggio lignaggio del movimento (campo {@code [42]}); se vuoto l'elenco è vuoto
     * @return righe {@code {IdVecchio, DataModifica, RigaOriginale, Operazione, IdNuovo}}, mai {@code null}
     */
    public static List<String[]> StoricoMovimenti_Leggi(String Lignaggio) {
        List<String[]> Righe = new ArrayList<>();
        if (Lignaggio == null || Lignaggio.isBlank()) {
            return Righe;
        }
        String sql = "SELECT IdMovimentoVecchio, DataModifica, RigaOriginale, Operazione, IdMovimentoNuovo "
                + "FROM MOVIMENTI_STORICO WHERE Lignaggio = ? ORDER BY DataModifica DESC";
        try (PreparedStatement ps = connectionPersonale.prepareStatement(sql)) {
            ps.setString(1, Lignaggio);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Righe.add(new String[]{rs.getString(1), String.valueOf(rs.getLong(2)),
                        rs.getString(3), rs.getString(4), rs.getString(5)});
                }
            }
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return Righe;
    }

    /**
     * Tutte le voci dello storico, di tutti i lignaggi, dalla più vecchia: serve all'esportazione delle
     * modifiche manuali, che altrimenti dovrebbe fare una query per movimento.
     *
     * @return righe {@code {Lignaggio, IdVecchio, DataModifica, RigaOriginale, Operazione, IdNuovo}}, mai {@code null}
     */
    public static List<String[]> StoricoMovimenti_LeggiTutto() {
        List<String[]> Righe = new ArrayList<>();
        String sql = "SELECT Lignaggio, IdMovimentoVecchio, DataModifica, RigaOriginale, Operazione, IdMovimentoNuovo "
                + "FROM MOVIMENTI_STORICO ORDER BY DataModifica ASC";
        try (PreparedStatement ps = connectionPersonale.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Righe.add(new String[]{rs.getString(1), rs.getString(2), String.valueOf(rs.getLong(3)),
                    rs.getString(4), rs.getString(5), rs.getString(6)});
            }
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return Righe;
    }

    /**
     * Se di un lignaggio esiste almeno una versione salvata.
     *
     * <p>È questa, e non "il campo {@code [42]} è valorizzato", la domanda da fare per sapere se un
     * movimento ha uno storico: un movimento può avere un lignaggio e nessuna riga, perché il lignaggio
     * viene timbrato prima della conferma finale di una modifica che l'utente può ancora annullare.</p>
     *
     * @param Lignaggio lignaggio da cercare
     * @return {@code true} se esiste almeno una riga
     */
    public static boolean StoricoMovimenti_Esiste(String Lignaggio) {
        if (Lignaggio == null || Lignaggio.isBlank()) {
            return false;
        }
        String sql = "SELECT 1 FROM MOVIMENTI_STORICO WHERE Lignaggio = ? LIMIT 1";
        try (PreparedStatement ps = connectionPersonale.prepareStatement(sql)) {
            ps.setString(1, Lignaggio);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
            return false;
        }
    }

    /**
     * Cancella tutte le versioni di un lignaggio: è l'intera pulizia che segue la cancellazione di un
     * movimento.
     *
     * <p>Una sola istruzione sostituisce la risalita ad anelli della prima versione di questa
     * funzionalità: finché la catena era ricostruita abbinando ID vecchi e ID nuovi, una stringa ID
     * riusata dopo un reimport rendeva ambiguo il confine fra due catene e la risalita doveva fermarsi
     * lì. Con il lignaggio quell'ambiguità non esiste: le righe da cancellare sono esattamente quelle
     * che lo portano.</p>
     *
     * @param Lignaggio lignaggio da cancellare
     * @return {@code true} se la cancellazione è riuscita (anche se non ha trovato nulla da cancellare)
     */
    public static boolean StoricoMovimenti_CancellaLignaggio(String Lignaggio) {
        if (Lignaggio == null || Lignaggio.isBlank()) {
            return true;
        }
        String sql = "DELETE FROM MOVIMENTI_STORICO WHERE Lignaggio = ?";
        try (PreparedStatement ps = connectionPersonale.prepareStatement(sql)) {
            ps.setString(1, Lignaggio);
            ps.executeUpdate();
            return true;
        } catch (SQLException ex) {
            LoggerGC.ScriviErrore(ex);
            return false;
        }
    }
                
                
}