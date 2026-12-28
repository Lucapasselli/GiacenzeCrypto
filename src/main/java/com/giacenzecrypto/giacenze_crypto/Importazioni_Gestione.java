package com.giacenzecrypto.giacenze_crypto;

import java.io.File;
import java.util.ArrayList;

/**
 * I tipi di file che il programma sa importare: gli importatori interni e le configurazioni JSON, raggruppati per piattaforma ({@link #RaccogliEstrazioni}), e i nomi
 * degli exchange e dei wallet da proporre. Fino al 26/12/2026 era anche la finestra <i>Import da File</i>: ora la finestra è {@link GUI_CaricaFile}, i testi, il
 * riconoscimento e il controllo del file stanno in {@link Principale_CaricaFile} e l'importazione in {@link EsecuzioneImport}.
 *
 * @author luca.passelli
 */
public final class Importazioni_Gestione {

    private Importazioni_Gestione() {
    }

    static String Exchanges[]=new String[]{"----------","*Nome Personalizzato*",
    "Abra","Acx","AscendEX","BSDEX","BTC Markets","BTCPay Bybit","Bybit",
    "BYDFI","Binance","Binance US","Bison","Bitcoin Suisse","Bitcoin.de",
    "Bitfinex","Bithumb Glo.","Bitpanda","Bitpanda Pro","Bitrue","Bitstamp",
    "Bittrex","BlockFi","CEX","Cake Defl","Celsius","Changelly",
    "Circle","CoinEx","Coinbase","Coinbase Pro","Coinmate","Coinmerce",
    "Coinmetro","Coss","Crex24","Criptan","Crypto.com","Crypto.com Exchange",
    "DFX.swiss","Deribit","Digital Surge","Gate.lo","Gemini","HRBTC",
    "Haru","Hodinaut","Hotbit","Iconomi","Idex","Kraken",
    "KuCoin","Localbitcoins","Luxor","MEXC","Mercatox","NFTBank",
    "Nexo","Northcrypto","OKColn","OKX","Phemex","Pocket Bitcoin",
    "Poloniex","Relal","Revolut","STEX","SwissBorg","Swyftx","Tradeogre",
    "Uphold","Voyager","Yield App","Zerion"};
    
    static String Wallets[]=new String[]{"----------","*Nome Personalizzato*",
    "BitBox","Citcoin Core Client","Blochchain.com","Electrum","Exodus","Gate Hub","Ledger Live","Mycellum","Trezor"};
    
    //Le reti della voce "Transazioni BlockChain" stanno in config/varie/Reti.json: Reti.EtichetteImport()

    /**
     * Ordina alfabeticamente, ignorando maiuscole e minuscole, le voci di una lista di scelta, lasciando
     * in testa — nel loro ordine originale — le voci speciali: il separatore {@code ----------}, il
     * segnaposto {@code - nessuno -} e {@code *Nome Personalizzato*}, che non sono nomi di exchange e
     * devono restare le prime.
     * <p>L'ordinamento avviene qui e non negli array sorgente, così aggiungere un exchange significa
     * accodarlo senza doverlo inserire nel punto giusto.
     * @param voci le voci da ordinare, non modificato
     * @return un nuovo array con le voci speciali in testa e le altre in ordine alfabetico
     */
    static String[] ordinaVoci(String[] voci) {
        java.util.List<String> speciali = new ArrayList<>();
        java.util.List<String> nomi = new ArrayList<>();

        for (String v : voci) {
            if (LoghiImport.isVoceSpeciale(v)) {
                speciali.add(v);
            } else {
                nomi.add(v);
            }
        }
        nomi.sort(String.CASE_INSENSITIVE_ORDER);

        java.util.List<String> ordinate = new ArrayList<>(speciali);
        ordinate.addAll(nomi);
        return ordinate.toArray(new String[0]);
    }

    //=== IDENTIFICATIVI DEGLI IMPORT NATIVI ===
    //Sono codici interni, distinti dall'etichetta mostrata: così rinominare una voce nella combo non
    //tocca lo smistamento. Prima l'etichetta era anche il discriminante (confronti su "Binance CSV",
    //"OKX CSV", prefisso "[JSON]") e ogni rinomina rischiava di rompere silenziosamente un ramo.
    static final String NAT_CDC_APP        = "CDC_APP";
    static final String NAT_CDC_EXCHANGE   = "CDC_EXCHANGE";
    /** Fiat Wallet e carta Crypto.com: non creano movimenti, vanno negli stessi file dei pulsanti della scheda Crypto.com */
    static final String NAT_CDC_FIAT_WALLET = "CDC_FIAT_WALLET";
    static final String NAT_CDC_CARTA       = "CDC_CARTA";
    static final String NAT_BINANCE_OLD    = "BINANCE_OLD";
    static final String NAT_BINANCE_REPORT = "BINANCE_REPORT";
    static final String NAT_BINANCE_DUAL_INVESTMENT = "BINANCE_DUAL_INVESTMENT";
    static final String NAT_BINANCE_AUTO_INVEST = "BINANCE_AUTO_INVEST";
    static final String NAT_MINIPAY_CARTA = "MINIPAY_CARTA";
    static final String NAT_ETHERFI_CARTA = "ETHERFI_CARTA";
    static final String NAT_OKX_CARTA = "OKX_CARTA";
    static final String NAT_BYBIT_DEPOSITI_PRELIEVI = "BYBIT_DEPOSITI_PRELIEVI";
    static final String NAT_BYBIT_EU_DEPOSITI_PRELIEVI = "BYBIT_EU_DEPOSITI_PRELIEVI";
    static final String NAT_COINTRACKING   = "COINTRACKING";
    static final String NAT_TATAX_OLD      = "TATAX_OLD";
    static final String NAT_OKX_OLD        = "OKX_OLD";

    /**
     * Fornitori riconosciuti dalla parola contenuta nel nome del file di configurazione.
     * <p>Serve ai formati che non appartengono a un singolo exchange: l'esportazione di un servizio di
     * rendicontazione contiene i movimenti di piattaforme diverse — quale si sceglie poi nella finestra —
     * quindi la configurazione non fissa nessun {@code nomeExchange} da cui dedurre il raggruppamento.
     * Per gli exchange veri il problema non si pone, il nome della piattaforma è già nella configurazione.
     * <p>Le chiavi vanno scritte normalizzate: minuscole e senza caratteri non alfanumerici.
     */
    private static final java.util.Map<String, String> FORNITORI_DA_NOME_FILE = new java.util.LinkedHashMap<>();

    static {
        FORNITORI_DA_NOME_FILE.put("cointracking", "CoinTracking");
        //Refuso presente nei nomi dei file distribuiti: "Cointraking", senza la seconda c
        FORNITORI_DA_NOME_FILE.put("cointraking", "CoinTracking");
        FORNITORI_DA_NOME_FILE.put("tatax", "Tatax");
    }

    /**
     * Riconosce il fornitore dalla parola contenuta nel nome di un file di configurazione.
     * @param nomeFile nome del file senza estensione
     * @return il nome del fornitore, oppure {@code null} se il nome non contiene nessuna delle parole note
     */
    static String FornitoreDaNomeFile(String nomeFile) {
        //Stessa normalizzazione dello slug dei loghi, meno i trattini: così "Cointraking (Vecchio
        //Layout)", "cointracking_2024" e "CoinTracking.info" cadono tutti sulla stessa chiave
        String normalizzato = LoghiImport.Slug(nomeFile).replace("-", "");
        for (java.util.Map.Entry<String, String> e : FORNITORI_DA_NOME_FILE.entrySet()) {
            if (normalizzato.contains(e.getKey())) {
                return e.getValue();
            }
        }
        return null;
    }

    /**
     * Una voce del menù "tipo di file da importare": o un import nativo, scritto nel programma, o una
     * configurazione JSON letta da {@code config/import/} (o dalla vecchia {@code ImportConfig/}).
     * <p>Le due famiglie convivono nello stesso elenco ordinato alfabeticamente, senza più il prefisso
     * {@code [JSON]} che le distingueva a vista: la distinzione ora è nei campi, non nel testo.
     */
    static final class VoceImport implements LoghiImport.VoceConTooltip {

        /** Exchange o fornitore dei dati: è la voce dell'elenco delle piattaforme e raggruppa le estrazioni */
        final String fornitore;
        /** Nome dell'estrazione dentro il fornitore:  */
        final String estrazione;
        /** Identificativo dell'import nativo, {@code null} per le configurazioni JSON */
        final String idNativo;
        /** File di configurazione JSON, {@code null} per gli import nativi */
        final java.io.File fileJson;
        /** Testo del campo {@code descrizione} del JSON, mostrato come tooltip sulla voce; può essere vuoto */
        final String descrizione;
        /**
         * Configurazione JSON scritta dall'utente, cioè non marcata {@code "centralizzato": true}: il programma
         * non la distribuisce né la aggiorna. Si vede a colpo d'occhio nella tendina (prefisso, corsivo, in coda
         * alle voci ufficiali del fornitore), perché una configurazione personale con lo stesso
         * {@code nomeExchange} di un exchange noto finisce sotto quel fornitore, accanto alle voci ufficiali.
         */
        final boolean personalizzata;
        /**
         * Configurazione scaricata dal catalogo della community ({@code config/community/}, vedi
         * {@link CommunityConfigurazioni}): scritta da un altro utente. Come le personalizzate si vede a colpo d'occhio,
         * e la sua descrizione e' sempre trattata come testo semplice.
         */
        final boolean community;

        static final String PREFISSO_PERSONALIZZATA = "Personalizzata: ";
        static final String PREFISSO_COMMUNITY = "Community: ";

        VoceImport(String fornitore, String estrazione, String idNativo, java.io.File fileJson) {
            this(fornitore, estrazione, idNativo, fileJson, null);
        }

        VoceImport(String fornitore, String estrazione, String idNativo, java.io.File fileJson, String descrizione) {
            this(fornitore, estrazione, idNativo, fileJson, descrizione, false);
        }

        VoceImport(String fornitore, String estrazione, String idNativo, java.io.File fileJson, String descrizione,
                boolean personalizzata) {
            this(fornitore, estrazione, idNativo, fileJson, descrizione, personalizzata, false);
        }

        VoceImport(String fornitore, String estrazione, String idNativo, java.io.File fileJson, String descrizione,
                boolean personalizzata, boolean community) {
            this.community = community && fileJson != null;
            this.fornitore = fornitore;
            this.estrazione = estrazione;
            this.idNativo = idNativo;
            this.fileJson = fileJson;
            this.descrizione = descrizione == null ? "" : descrizione.trim();
            this.personalizzata = personalizzata && fileJson != null && !this.community;
        }

        /**
         * @return la descrizione da mostrare come tooltip, {@code null} se assente. Per una configurazione
         *         personalizzata il tooltip c'è sempre: dice che è dell'utente e quale file è.
         */
        @Override
        public String tooltip() {
            if (community) {
                //Testo di un altro utente: mai interpretato come HTML, anche se server e controlli locali rifiutano gia' il "<"
                String testo = "<b>Configurazione della community</b> (file " + SenzaHtml(fileJson.getName())
                        + "): scritta da un altro utente e controllata dall'autore del programma. Provala sul tuo file"
                        + " con \"Prova configurazione\" prima di importare.";
                if (!descrizione.isBlank()) testo += "<br><br>" + SenzaHtml(descrizione);
                return "<html><div style='width:380px'>" + testo + "</div></html>";
            }
            if (!personalizzata) {
                return descrizione.isBlank() ? null : descrizione;
            }
            String testo = "<b>Configurazione personalizzata</b> (file " + SenzaHtml(fileJson.getName())
                    + " nella cartella " + SenzaHtml(fileJson.getAbsoluteFile().getParentFile().getName())
                    + "): scritta dall'utente, non distribuita né aggiornata dal programma.";
            if (!descrizione.isBlank()) {
                //La descrizione del JSON può essere già HTML (come nelle configurazioni ufficiali) o testo semplice
                String d = descrizione.replaceAll("(?i)</?html>", "");
                testo += "<br><br>" + (descrizione.regionMatches(true, 0, "<html>", 0, 6) ? d : SenzaHtml(d));
            }
            return "<html><div style='width:380px'>" + testo + "</div></html>";
        }

        @Override
        public boolean inCorsivo() {
            return personalizzata || community;
        }

        /** @return {@code true} se la voce è una configurazione JSON */
        boolean isJson() {
            return fileJson != null;
        }

        /**
         * @param id uno degli identificativi {@code NAT_*}
         * @return {@code true} se la voce è l'import nativo indicato
         */
        boolean isNativo(String id) {
            return id.equals(idNativo);
        }

        /** Nella seconda combo si mostra solo l'estrazione: il fornitore è già nella prima. */
        @Override
        public String toString() {
            return community ? PREFISSO_COMMUNITY + estrazione
                    : personalizzata ? PREFISSO_PERSONALIZZATA + estrazione : estrazione;
        }
    }

    /**
     * Elenca le configurazioni di import disponibili, unendo le due cartelle in cui possono trovarsi.
     * <p>Da {@code config/import/} (sincronizzata con il repository) vengono prese tutte le configurazioni;
     * dalla vecchia {@code ImportConfig/}, che non è più sincronizzata e resta solo per retrocompatibilità,
     * vengono prese quelle scritte dall'utente, cioè NON marcate {@code "centralizzato": true}: le altre
     * sono la copia obsoleta di file ora gestiti sotto {@code config/} e comparirebbero doppie.
     * <p>Lo scarto delle centralizzate scatta però solo se {@code config/import/} contiene già qualcosa.
     * Al primo avvio dopo l'aggiornamento la cartella nuova è vuota — viene riempita in background, e la
     * finestra di import può essere aperta prima che il download finisca, o senza connessione — e senza
     * questa condizione sparirebbero dall'elenco tutte le configurazioni distribuite col programma.
     * A parità di nome file vince comunque la versione in {@code config/import/}.
     * @return i file di configurazione da proporre, ordinati per nome
     */
    static java.util.List<java.io.File> elencoConfigurazioniImport() {
        java.util.Map<String, java.io.File> perNome = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);

        java.io.File[] nuovi = new java.io.File(VarStatiche.getCartella_ConfigImport())
                .listFiles((dir, name) -> name.toLowerCase().endsWith(".json"));
        if (nuovi != null) {
            for (java.io.File f : nuovi) {
                perNome.put(f.getName(), f);
            }
        }
        boolean cartellaNuovaPopolata = !perNome.isEmpty();

        java.io.File[] vecchi = new java.io.File(VarStatiche.getCartella_ImportConfig())
                .listFiles((dir, name) -> name.toLowerCase().endsWith(".json"));
        if (vecchi != null) {
            for (java.io.File f : vecchi) {
                if (perNome.containsKey(f.getName())) {
                    continue;
                }
                if (cartellaNuovaPopolata) {
                    try {
                        String contenuto = new String(java.nio.file.Files.readAllBytes(f.toPath()),
                                java.nio.charset.StandardCharsets.UTF_8);
                        if (new org.json.JSONObject(contenuto).optBoolean("centralizzato", false)) {
                            continue;
                        }
                    } catch (Exception ex) {
                        //File illeggibile o non JSON: lo propongo comunque, sarà il caricamento a segnalare l'errore
                        LoggerGC.ScriviErrore(ex);
                    }
                }
                perNome.put(f.getName(), f);
            }
        }

        return new java.util.ArrayList<>(perNome.values());
    }

    /** @return le configurazioni scaricate dal catalogo della community ({@code config/community/community-*.json}) */
    private static java.util.List<java.io.File> elencoConfigurazioniCommunity() {
        java.io.File[] f = new java.io.File(VarStatiche.getCartella_ConfigCommunity())
                .listFiles((dir, name) -> name.startsWith(CommunityConfigurazioni.PREFISSO_FILE) && name.toLowerCase().endsWith(".json"));
        java.util.List<java.io.File> elenco = f == null ? new ArrayList<>() : new ArrayList<>(java.util.Arrays.asList(f));
        elenco.sort(java.util.Comparator.comparing(java.io.File::getName));
        return elenco;
    }

    /**
     * Raccoglie gli import nativi e le configurazioni JSON e li raggruppa per fornitore.
     * <p>Il nome dell'estrazione è volutamente scritto senza il fornitore davanti: quello sta già nella
     * prima combo, ripeterlo allungherebbe le voci senza aggiungere informazione.
     * <p>Statica perché la usa anche {@code ParticolaritaExchangeTest}, che verifica che ogni fornitore abbia la sua
     * sezione nella guida {@link DocumentiAiuto#PARTICOLARITA_EXCHANGE}.
     * @return le estrazioni per fornitore, in ordine alfabetico ignorando maiuscole e minuscole
     */
    static java.util.Map<String, java.util.List<VoceImport>> RaccogliEstrazioni() {
        java.util.Map<String, java.util.List<VoceImport>> estrazioniPerFornitore =
                new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);

        aggiungiEstrazione(estrazioniPerFornitore, new VoceImport("Crypto.com",   "App CSV",          NAT_CDC_APP,        null));
        aggiungiEstrazione(estrazioniPerFornitore, new VoceImport("Crypto.com",   "Exchange CSV",     NAT_CDC_EXCHANGE,   null));
        aggiungiEstrazione(estrazioniPerFornitore, new VoceImport("Crypto.com",   "Fiat Wallet CSV",  NAT_CDC_FIAT_WALLET, null,
                "<html><div style='width:380px'>Crypto.com &ndash; export <b>Fiat Wallet</b> dell'app. Non aggiunge movimenti:"
                + " le righe vanno nella scheda <b>Crypto.com</b>, sotto-scheda <b>Fiat Wallet</b>, come con il pulsante"
                + " <i>Carica Dati Fiat Wallet</i>, e servono anche alla parte FIAT del quadro W/RW. Le righe gi&agrave;"
                + " caricate non si duplicano.</div></html>"));
        aggiungiEstrazione(estrazioniPerFornitore, new VoceImport("Crypto.com",   "Carta CSV",        NAT_CDC_CARTA,      null,
                "<html><div style='width:380px'>Crypto.com &ndash; export della <b>carta</b> dell'app. Non aggiunge movimenti:"
                + " le righe vanno nella scheda <b>Crypto.com</b>, sotto-scheda <b>Carta</b>, come con il pulsante"
                + " <i>Carica Dati Carta</i>, e compaiono anche nella scheda <b>Carte</b>. Le righe gi&agrave; caricate"
                + " non si duplicano.</div></html>"));
        aggiungiEstrazione(estrazioniPerFornitore, new VoceImport("Binance",      "Formato storico",  NAT_BINANCE_OLD,    null));
        aggiungiEstrazione(estrazioniPerFornitore, new VoceImport("Binance",      "Financial Report", NAT_BINANCE_REPORT, null));
        aggiungiEstrazione(estrazioniPerFornitore, new VoceImport("Binance",      "Dettaglio Dual Investment", NAT_BINANCE_DUAL_INVESTMENT, null));
        aggiungiEstrazione(estrazioniPerFornitore, new VoceImport("Binance",      "Dettaglio Auto-Invest", NAT_BINANCE_AUTO_INVEST, null,
                "<html><div style='width:380px'>Binance &ndash; export <b>Auto-Invest History</b>: scegliere insieme i file"
                + " Subscription, Rebalancing e Redemption (anche in pi&ugrave; parti). Non importa nuove righe: sistema i"
                + " movimenti Auto-Invest gi&agrave; importati dal CSV delle transazioni, che va quindi letto prima, e"
                + " ricostruisce acquisti, ribilanciamenti e riscatti dei piani indice sul sotto-wallet Auto-Invest.</div></html>"));
        aggiungiEstrazione(estrazioniPerFornitore, new VoceImport("ether.fi",     "Spese della carta (CSV)", NAT_ETHERFI_CARTA, null,
                "<html><div style='width:380px'>ether.fi Cash &ndash; export <b>transaction history</b> dell'app. Non aggiunge"
                + " movimenti: abbina le spese con la carta gi&agrave; scaricate dalla catena (conto ether.fi Cash in Gestione"
                + " Wallet), sostituisce il loro valore in euro con quello reale della spesa e scrive nelle note il dettaglio"
                + " del pagamento, il cashback e lo spread. Le spese ancora in attesa si ignorano. Se la catena non &egrave;"
                + " aggiornata fino all'ultima spesa del file propone di scaricarla prima.</div></html>"));
        aggiungiEstrazione(estrazioniPerFornitore, new VoceImport("MiniPay",      "Spese della carta (CSV)", NAT_MINIPAY_CARTA, null,
                "<html><div style='width:380px'>MiniPay &ndash; export <b>card history</b> dell'app. Non aggiunge movimenti:"
                + " abbina le spese con la carta gi&agrave; scaricate dalla catena (wallet MiniPay in Gestione Wallet),"
                + " sostituisce il loro valore in euro con quello reale della spesa e scrive nelle note il dettaglio del"
                + " pagamento e lo spread. Se la catena non &egrave; aggiornata fino all'ultima riga del file propone di"
                + " scaricarla prima.</div></html>"));
        aggiungiEstrazione(estrazioniPerFornitore, new VoceImport("Bybit",        "Dettaglio depositi e prelievi", NAT_BYBIT_DEPOSITI_PRELIEVI, null,
                "<html><div style='width:380px'>Bybit &ndash; export <b>Withdraw &amp; Deposit History</b>"
                + " (assetHistory_withdrawDepositHistory_...). Non aggiunge movimenti: completa i depositi e i"
                + " prelievi gi&agrave; importati dagli Asset Change Details di Spot e Funding con hash della"
                + " transazione, indirizzo e rete. Va quindi letto dopo di loro.</div></html>"));
        aggiungiEstrazione(estrazioniPerFornitore, new VoceImport("Bybit EU",     "Dettaglio depositi e prelievi", NAT_BYBIT_EU_DEPOSITI_PRELIEVI, null,
                "<html><div style='width:380px'>Bybit EU &ndash; export <b>Withdraw &amp; Deposit History</b>"
                + " (assetHistory_withdrawDepositHistory_...). Non aggiunge movimenti: completa i depositi e i"
                + " prelievi gi&agrave; importati dagli Asset Change Details del Funding con hash della"
                + " transazione, indirizzo e rete. Va quindi letto dopo di loro.</div></html>"));
        aggiungiEstrazione(estrazioniPerFornitore, new VoceImport("CoinTracking", "Formato storico",  NAT_COINTRACKING,   null));
        aggiungiEstrazione(estrazioniPerFornitore, new VoceImport("Tatax",        "Formato storico",  NAT_TATAX_OLD,      null));
        aggiungiEstrazione(estrazioniPerFornitore, new VoceImport("OKX",          "Formato storico",  NAT_OKX_OLD,        null));
        aggiungiEstrazione(estrazioniPerFornitore, new VoceImport("OKX",          "Estratto conto della carta (PDF)", NAT_OKX_CARTA, null,
                "<html><div style='width:380px'>OKX &ndash; <b>estratto conto mensile della carta</b> (OKX Card Statement, PDF"
                + " dell'app), anche pi&ugrave; mesi insieme.<br>Non aggiunge movimenti: abbina le spese con la carta gi&agrave;"
                + " scaricate dal wallet della carta su X Layer, sostituisce il loro valore in euro con quello addebitato e scrive"
                + " nelle note esercente, addebito e spread.<br>Una spesa pagata in due movimenti (USDG e aXlrUSDG) divide l'addebito"
                + " fra i due.<br>Se la catena non &egrave; aggiornata fino alla fine dell'estratto propone di scaricarla prima.</div></html>"));

        try {
            //Le configurazioni della community (config/community/) dopo le altre: stessa lettura, voce marcata a parte
            java.util.List<java.io.File> daLeggere = new ArrayList<>(elencoConfigurazioniImport());
            java.util.Set<java.io.File> dallaCommunity = new java.util.HashSet<>(elencoConfigurazioniCommunity());
            daLeggere.addAll(dallaCommunity);
            for (java.io.File f : daLeggere) {
                boolean community = dallaCommunity.contains(f);
                // Il nome base è sempre il nome del file senza estensione
                String nomeBase = f.getName().replaceAll("(?i)\\.json$", "");

                //La parola nel nome del file viene riconosciuta prima ancora di leggere la configurazione,
                //così una esportazione CoinTracking o Tatax finisce sotto il proprio fornitore anche se il
                //file è illeggibile
                String daNomeFile = FornitoreDaNomeFile(nomeBase);
                //Senza nessun indizio la configurazione resta utilizzabile: diventa un fornitore a sé con
                //una sola estrazione, che è come si comportano le configurazioni scritte dall'utente
                String fornitore = daNomeFile != null ? daNomeFile : community ? "Community" : nomeBase;
                String estrazione = nomeBase;
                String descrizione = null;
                boolean nonAncoraSupportata = false;
                //Un file che non si riesce a leggere non è una configurazione distribuita: resta personalizzata
                boolean personalizzata = true;

                try {
                    ImportazioneGenerica.ConfigurazioneImport cfg =
                            ImportazioneGenerica.ConfigurazioneImport.carica(f.getAbsolutePath());

                    // Configurazione che usa una funzionalità del formato più recente di questa
                    // installazione (vedi ConfigurazioneImport.versioneMinimaApp): non si propone, altrimenti
                    // l'utente la sceglierebbe e otterrebbe un import silenziosamente sbagliato (campi nuovi
                    // ignorati) invece che il messaggio esplicito di questo skip. Un caricamento diretto (non
                    // da questa finestra) resta possibile: il vincolo è solo qui, non in
                    // ConfigurazioneImport.carica.
                    if (!Funzioni.VersioneAppAlmeno(VarStatiche.Versione, cfg.versioneMinimaApp)) {
                        LoggerGC.logInfo("Configurazione di import \"" + f.getName() + "\" richiede almeno la versione "
                                + cfg.versioneMinimaApp + " (questa è la " + VarStatiche.Versione + "): non proposta.");
                        nonAncoraSupportata = true;
                    }

                    if (cfg.fornitore != null && !cfg.fornitore.isBlank()) {
                        //Indicazione esplicita: vince su tutto
                        fornitore = cfg.fornitore.trim();
                    } else if (daNomeFile == null && cfg.nomeExchange != null && !cfg.nomeExchange.isBlank()) {
                        //Formato di un singolo exchange: il nome della piattaforma è già nella configurazione
                        fornitore = cfg.nomeExchange.trim();
                    }

                    if (cfg.estrazione != null && !cfg.estrazione.isBlank()) {
                        estrazione = cfg.estrazione.trim();
                    }

                    if (cfg.testing) {
                        estrazione = estrazione + " (In fase di test, utilizzo consapevole)";
                    }

                    descrizione = cfg.descrizione;
                    personalizzata = !cfg.centralizzato;

                } catch (Exception ex) {
                    LoggerGC.ScriviErrore(ex);
                }

                if (nonAncoraSupportata) {
                    continue;
                }
                aggiungiEstrazione(estrazioniPerFornitore,
                        new VoceImport(fornitore, estrazione, null, f, descrizione, personalizzata && !community, community));
            }
        } catch (Exception ex) {
            LoggerGC.ScriviErrore(ex);
        }

        //Dentro ogni fornitore le estrazioni restano in ordine alfabetico, come le voci della prima combo, con quelle
        //personalizzate dopo le ufficiali
        for (java.util.List<VoceImport> elenco : estrazioniPerFornitore.values()) {
            elenco.sort(java.util.Comparator.<VoceImport, Integer>comparing(v -> v.community ? 2 : v.personalizzata ? 1 : 0)
                    .thenComparing(v -> v.estrazione, String.CASE_INSENSITIVE_ORDER));
        }
        return estrazioniPerFornitore;
    }

    /** Registra una estrazione sotto il proprio fornitore. */
    private static void aggiungiEstrazione(java.util.Map<String, java.util.List<VoceImport>> estrazioniPerFornitore,
            VoceImport voce) {
        estrazioniPerFornitore.computeIfAbsent(voce.fornitore, f -> new ArrayList<>()).add(voce);
    }

    /** Un nome di file dentro l'HTML di un dialogo: i caratteri che l'HTML interpreta diventano testo. */
    static String SenzaHtml(String testo) {
        return testo.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
