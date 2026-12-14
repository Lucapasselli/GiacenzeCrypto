package com.giacenzecrypto.giacenze_crypto;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;
import java.util.TreeMap;
import org.json.JSONObject;

/**
 * Mappe di conversione delle causali degli import nativi (causale grezza dell'exchange → categoria
 * interna), lette da file JSON invece che scritte nel codice.
 * <p>Il file JSON è l'unica fonte: nel codice non esiste più nessuna copia della mappa. Questo permette
 * di correggere o aggiungere una causale distribuendo un file, senza rilasciare una nuova versione del
 * programma. I file vivono in {@code config/importmappe/} e vengono allineati al repository all'avvio da
 * {@link Funzioni#AggiornamentoConfigDaRepositoryUnicaChiamata}; una copia di default è inclusa nel jar sotto
 * {@code /ImportMappe/} e viene usata come ripiego se il file su disco manca o è illeggibile.
 * <p>La mappa viene riletta da disco a ogni import, così un file aggiornato a mano ha effetto subito;
 * gli aggiornamenti scaricati dal repository, invece, sono scaricati in background e diventano effettivi
 * al riavvio successivo.
 *
 * @author luca.passelli
 */
public class MappeCausali {

    /** Import nativo del CSV Binance storico (voce {@code Binance_Old}) */
    public static final String BINANCE_OLD = "Binance_Old";
    /** Import nativo del Binance Financial/Tax Report */
    public static final String BINANCE_FINANCIAL_REPORT = "BinanceFinancialReport";
    /** Import OKX, condiviso fra CSV storico (voce {@code OKX_Old}) e import via API/CCXT */
    public static final String OKX = "OKX";
    /** Import nativo del CSV dell'app Crypto.com */
    public static final String CRYPTOCOM_APP = "CryptoCom_App";
    /** Import nativo del CSV di Crypto.com Exchange */
    public static final String CRYPTOCOM_EXCHANGE = "CryptoCom_Exchange";
    /** Import nativo del CSV Tatax vecchio formato (voce {@code Tatax_Old}) */
    public static final String TATAX_OLD = "Tatax_Old";

    /**
     * Elenco delle <b>mappe causali</b> distribuite con il programma, cioe' dei soli file con la forma
     * {@code causale → categoria} letta da {@link #Interpreta}.
     * <p>Non e' l'elenco dei file di {@code config/importmappe/}: quella cartella ospita anche tabelle di
     * forma diversa, come {@link TipiOKX}, che qui non possono entrare perche' i loro valori non sono
     * categorie interne e il loro JSON e' annidato. Per l'installazione dei default e per la verifica delle
     * risorse del jar vale invece {@link #FILE_DI_SISTEMA}.
     */
    static final String[] MAPPE_DI_SISTEMA = new String[]{
        BINANCE_OLD, BINANCE_FINANCIAL_REPORT, OKX, CRYPTOCOM_APP, CRYPTOCOM_EXCHANGE, TATAX_OLD
    };

    /**
     * Tutti i file distribuiti in {@code config/importmappe/}: le mappe causali piu' le tabelle di forma
     * diversa. E' questo l'elenco usato per estrarre dal jar i default mancanti.
     * <p>La voce {@code <resource>} del {@code pom.xml} copre l'intera cartella con un {@code *.json}, quindi
     * un file nuovo entra nel jar da solo: va aggiunto solo qui.
     */
    static final String[] FILE_DI_SISTEMA = new String[]{
        BINANCE_OLD, BINANCE_FINANCIAL_REPORT, OKX, CRYPTOCOM_APP, CRYPTOCOM_EXCHANGE, TATAX_OLD,
        TipiOKX.NOME, DatiPredefinitiRW.NOME
    };

    /**
     * File distribuiti in {@code config/varie/}: testi e tabelle che non c'entrano con l'import (oggi le
     * note di compilazione dei quadri W/RW e T/RT, gli alias address/rete dei prezzi). Stessa strada di {@link #FILE_DI_SISTEMA}: default
     * nel jar sotto {@code /Varie/}, installati al primo avvio, riallineati dal repository. Anche l'elenco dei token di
     * moneta elettronica noti ({@link EmoneyToken}).
     */
    static final String[] FILE_VARIE = new String[]{
        NoteCompilazione.NOME, AliasPrezziToken.NOME, EmoneyToken.NOME, ListeSimboli.NOME, StatiEsteri.NOME, ParametriAbbinamento.NOME, VersioniRuntime.NOME,
        Reti.NOME, IndirizziServizi.NOME, Trans_EtherFi.NOME, Trans_MiniPay.NOME, TokenTruffa.NOME, ValoriContratti.NOME,
        Principale_CarteCategorie.NOME, PrezziPoolDex.NOME, TokenPool.NOME, TokenRebasing.NOME
    };

    /**
     * Le cartelle di {@code config/} che seguono la strada "file su disco, ripiego sulla copia nel jar".
     * Una sola strada per tutte, cambia solo dove stanno i file.
     */
    enum Cartella {
        /** {@code config/importmappe/}, copia di default in {@code /ImportMappe/} */
        MAPPE("/ImportMappe/") {
            @Override String disco() { return VarStatiche.getCartella_ConfigImportMappe(); }
            @Override String[] file() { return FILE_DI_SISTEMA; }
        },
        /** {@code config/varie/}, copia di default in {@code /Varie/} */
        VARIE("/Varie/") {
            @Override String disco() { return VarStatiche.getCartella_ConfigVarie(); }
            @Override String[] file() { return FILE_VARIE; }
        };

        /** Cartella delle risorse nel jar che contiene le copie di default */
        final String risorsaJar;

        Cartella(String risorsaJar) {
            this.risorsaJar = risorsaJar;
        }

        /** @return il percorso della cartella su disco, nella directory di lavoro */
        abstract String disco();

        /** @return i file distribuiti in questa cartella, senza estensione */
        abstract String[] file();
    }

    /**
     * Legge da disco la mappa causali indicata, con ripiego sulla copia inclusa nel jar.
     * <p>La lettura avviene a ogni chiamata: non c'è cache, così un file corretto a mano ha effetto
     * al primo import successivo senza riavviare.
     *
     * @param nome nome della mappa senza estensione, una delle costanti di questa classe
     * @return la mappa causale → categoria, case-insensitive come quelle che sostituisce, oppure
     *         {@code null} se la mappa non è disponibile né su disco né nel jar. Il chiamante
     *         <b>deve</b> interrompere l'import in quel caso: proseguire con una mappa vuota
     *         classificherebbe ogni movimento come sconosciuto.
     */
    public static Map<String, String> Carica(String nome) {
        return CaricaConRipiego(nome, MappeCausali::Interpreta);
    }

    /**
     * Come interpretare il contenuto di un file di {@code config/importmappe/}.
     * <p>Esiste perché in quella cartella non vivono solo mappe {@code causale → categoria}: {@link TipiOKX}
     * ha un JSON annidato e una forma tutta sua, ma la <b>strada</b> per arrivarci — file su disco, ripiego
     * sulla copia nel jar, errore se manca da entrambe le parti — deve restare una sola.
     *
     * @param <T> tipo della tabella prodotta
     */
    interface Analizzatore<T> {

        /**
         * @param contenuto testo del file
         * @param nome nome della tabella, per i messaggi di errore
         * @return la tabella, oppure {@code null} se il contenuto non è valido
         */
        T Interpreta(String contenuto, String nome);
    }

    /**
     * Legge un file di {@code config/importmappe/} da disco e, se manca o non è valido, dalla copia inclusa
     * nel jar.
     * <p>Il ripiego scatta anche quando il file su disco <b>esiste ma non è valido</b>: una modifica a mano
     * andata storta non deve rendere impossibile l'importazione finché non si ripristina il file.
     *
     * @param <T> tipo della tabella prodotta
     * @param nome nome del file senza estensione
     * @param analizzatore come interpretare il contenuto
     * @return la tabella, oppure {@code null} se non è disponibile né su disco né nel jar
     */
    static <T> T CaricaConRipiego(String nome, Analizzatore<T> analizzatore) {
        return CaricaConRipiego(nome, Cartella.MAPPE, analizzatore);
    }

    /**
     * Come {@link #CaricaConRipiego(String, Analizzatore)}, per un file di una cartella di {@code config/}
     * diversa da {@code importmappe}.
     *
     * @param cartella dove cercare il file su disco e nel jar
     */
    static <T> T CaricaConRipiego(String nome, Cartella cartella, Analizzatore<T> analizzatore) {
        String suDisco = LeggiTesto(PercorsoSuDisco(nome, cartella));
        if (RichiedeVersionePiuNuova(suDisco)) {
            //Il file su disco usa un formato piu' recente di questa versione: non lo si legge, vale la copia nel jar,
            //che e' quella con cui questa versione e' stata provata. Dopo la 1.0.65.07 la sincronizzazione non sovrascrive
            //piu' una copia leggibile con un file di questo tipo (Funzioni.TrattieniCopiaLocale): qui si arriva solo
            //con un file scaricato da una versione precedente, o senza nessuna copia compatibile su disco
            LoggerGC.logInfo("Config \"" + nome + "\" su disco richiede almeno la versione " + VersioneMinimaDichiarata(suDisco)
                    + " (questa e' la " + VarStatiche.Versione + "): uso la copia nel jar.");
            suDisco = null;
        }
        T tabella = analizzatore.Interpreta(suDisco, nome);
        if (tabella != null) {
            return tabella;
        }
        tabella = analizzatore.Interpreta(LeggiTestoDaJar(nome, cartella), nome);
        if (tabella != null) {
            System.out.println("MappeCausali: uso la copia di default nel jar per " + nome);
            return tabella;
        }
        LoggerGC.ScriviErrore("MappeCausali: '" + nome + "' non disponibile, né in "
                + cartella.disco() + " né fra le risorse del programma");
        return null;
    }

    /**
     * Messaggio da mostrare all'utente quando {@link #Carica(String)} non trova la mappa.
     * @param nome nome della mappa non disponibile
     * @return il testo dell'avviso
     */
    public static String MessaggioMappaNonDisponibile(String nome) {
        return "Impossibile eseguire l'importazione: manca la mappa delle causali \"" + nome + "\".\n\n"
                + "Il file dovrebbe trovarsi in:\n" + VarStatiche.getCartella_ConfigImportMappe() + nome + ".json\n\n"
                + "Riavviare il programma con la connessione a internet attiva per scaricarlo di nuovo.";
    }

    /**
     * Copia in {@code config/importmappe/} le mappe di default incluse nel jar che non sono già presenti
     * su disco. Da richiamare all'avvio, dopo la creazione delle cartelle: serve al primo avvio, anche
     * senza rete, e dà all'aggiornamento da repository un file locale con cui confrontare lo sha.
     * <p>I file già esistenti non vengono mai toccati, così un aggiornamento scaricato dal repository o
     * una modifica dell'utente non vengono sovrascritti dalla copia (più vecchia) contenuta nel jar.
     */
    public static void InstallaDefaultSeMancanti() {
        for (Cartella cartella : Cartella.values()) {
            for (String nome : cartella.file()) {
                try {
                    Path destinazione = PercorsoSuDisco(nome, cartella);
                    if (Files.exists(destinazione)) {
                        continue;
                    }
                    try (InputStream in = MappeCausali.class.getResourceAsStream(cartella.risorsaJar + nome + ".json")) {
                        if (in == null) {
                            LoggerGC.ScriviErrore("MappeCausali: risorsa di default mancante nel jar per " + nome);
                            continue;
                        }
                        Files.createDirectories(destinazione.getParent());
                        Files.write(destinazione, in.readAllBytes());
                        System.out.println("MappeCausali: installato il file di default " + nome + ".json");
                    }
                } catch (Exception ex) {
                    LoggerGC.ScriviErrore(ex);
                }
            }
        }
    }

    /** @return il percorso del file nella cartella di {@code config/} indicata */
    /**
     * La {@code versioneMinimaApp} dichiarata al primo livello del file, o {@code ""}. Una chiave opzionale di ogni file di
     * {@code config/varie} e {@code config/importmappe} (tutti oggetti JSON), da scrivere quando si cambia il significato
     * di un file che le versioni gia' installate leggono: una chiave aggiunta, che quelle ignorerebbero applicando il file
     * a meta'. Vale solo per le versioni che contengono questo controllo, cioe' dalla prossima in poi. Lo usa anche la
     * sincronizzazione ({@code Funzioni.TrattieniCopiaLocale}), che dopo la 1.0.65.07 tiene la copia locale invece di
     * scaricare un file che questa versione non saprebbe leggere.
     */
    static String VersioneMinimaDichiarata(String contenuto) {
        if (contenuto == null || !contenuto.contains("versioneMinimaApp")) return "";
        try {
            return new JSONObject(contenuto).optString("versioneMinimaApp", "").trim();
        } catch (Exception e) {
            return "";
        }
    }

    /** @return {@code true} se il file dichiara una versione minima piu' recente di questa (vedi {@link #VersioneMinimaDichiarata}) */
    static boolean RichiedeVersionePiuNuova(String contenuto) {
        return !Funzioni.VersioneAppAlmeno(VarStatiche.Versione, VersioneMinimaDichiarata(contenuto));
    }

    private static Path PercorsoSuDisco(String nome, Cartella cartella) {
        return Paths.get(cartella.disco(), nome + ".json");
    }

    /** @return il testo del file, oppure {@code null} se assente o illeggibile */
    private static String LeggiTesto(Path percorso) {
        try {
            if (!Files.exists(percorso)) {
                return null;
            }
            return new String(Files.readAllBytes(percorso), StandardCharsets.UTF_8);
        } catch (Exception ex) {
            LoggerGC.ScriviErrore(ex);
            return null;
        }
    }

    /** @return il testo della risorsa {@code <cartella del jar>/<nome>.json}, oppure {@code null} */
    private static String LeggiTestoDaJar(String nome, Cartella cartella) {
        try (InputStream in = MappeCausali.class.getResourceAsStream(cartella.risorsaJar + nome + ".json")) {
            if (in == null) {
                return null;
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (Exception ex) {
            LoggerGC.ScriviErrore(ex);
            return null;
        }
    }

    /**
     * Converte il contenuto di un file mappa nella {@code TreeMap} case-insensitive attesa dagli import.
     * @param contenuto testo JSON del file
     * @param nome nome della mappa, solo per i messaggi di errore
     * @return la mappa, oppure {@code null} se il JSON non è valido o il blocco {@code mappaCausali} è vuoto
     */
    private static Map<String, String> Interpreta(String contenuto, String nome) {
        if (contenuto == null) {
            return null;
        }
        try {
            JSONObject root = new JSONObject(contenuto);
            if (!root.has("mappaCausali")) {
                LoggerGC.ScriviErrore("MappeCausali: il file della mappa " + nome + " non contiene il blocco mappaCausali");
                return null;
            }
            JSONObject mc = root.getJSONObject("mappaCausali");
            Map<String, String> mappa = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            for (String chiave : mc.keySet()) {
                mappa.put(chiave, mc.getString(chiave));
            }
            //Una mappa vuota è indistinguibile da un file corrotto e renderebbe sconosciuto ogni movimento
            if (mappa.isEmpty()) {
                LoggerGC.ScriviErrore("MappeCausali: la mappa " + nome + " è vuota, la considero non valida");
                return null;
            }
            return mappa;
        } catch (Exception ex) {
            LoggerGC.ScriviErrore(ex);
            return null;
        }
    }
}
