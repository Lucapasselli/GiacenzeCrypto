package com.giacenzecrypto.giacenze_crypto;

import java.awt.Component;
import java.awt.Cursor;
import java.io.File;
import java.util.ArrayList;
import javax.swing.DefaultComboBoxModel;
import javax.swing.ImageIcon;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/GUIForms/JFrame.java to edit this template
 */

/**
 *
 * @author luca.passelli
 */
public class Importazioni_Gestione extends javax.swing.JDialog {
    private static final long serialVersionUID = 7L;

    /**
     * Creates new form Gestione_Importazioni
     */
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
    
    static String NomeWallet="";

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
            if (isVoceSpeciale(v)) {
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

    /**
     * @return {@code true} se la voce è un separatore o un segnaposto, non un nome da ordinare
     *         <p>Stessa regola con cui {@link LoghiImport} decide a quali voci non mettere il logo: una
     *         voce speciale non è il nome di una piattaforma né in un elenco né nell'altro.
     */
    private static boolean isVoceSpeciale(String voce) {
        return LoghiImport.isVoceSpeciale(voce);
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

        /** Exchange o fornitore dei dati: è la voce della prima combo e raggruppa le estrazioni */
        final String fornitore;
        /** Nome dell'estrazione dentro il fornitore: è la voce della seconda combo */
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

    //Il renderer con il logo sta in LoghiImport.RenderComboConLogo: lo usa anche la combo della rete
    //nella gestione dei wallet, e una copia per finestra sarebbe destinata a divergere.

    public Importazioni_Gestione() {
        ImageIcon icon = new ImageIcon(VarStatiche.getPathRisorse()+"logo.png");
        this.setIconImage(icon.getImage());
         this.setTitle("Import da File");
        setModalityType(ModalityType.APPLICATION_MODAL);
        initComponents();
        //Segnaposto finché non si sceglie che cosa importare: da quel momento il modello viene
        //rimpiazzato con Exchanges, Wallets o BlockChain in ComboBox_TipoImportItemStateChanged.
        //Prima nel .form c'era una copia completa e disallineata dell'array Exchanges, mai usata.
        ComboBox_Exchanges.setModel(new DefaultComboBoxModel<>(new String[]{" - nessuno -"}));
        ComboBox_Exchanges.setRenderer(new LoghiImport.RenderComboConLogo());
        //Le estrazioni non hanno logo (il renderer lo cerca solo per le voci di testo), ma da qui prendono il tooltip
        //riga per riga e il corsivo delle configurazioni personalizzate
        ComboBox_TipoEstrazione.setRenderer(new LoghiImport.RenderComboConLogo());
        //Si clicca per aprire la guida dell'exchange (cursore e colore qui e non nel .form, come i collegamenti
        //di Principale): il colore è quello dei link del tema, che il .form non conosce
        Label_Particolarita.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        java.awt.Color coloreLink = javax.swing.UIManager.getColor("Component.linkColor");
        if (coloreLink != null) {
            Label_Particolarita.setForeground(coloreLink);
        }
        popolaComboTipoFile();
    }

    /**
     * Registra la {@code JList} interna del popup di una combo con il {@link javax.swing.ToolTipManager},
     * così {@code JList.getToolTipText(MouseEvent)} interroga il renderer riga per riga e il tooltip
     * impostato da {@link LoghiImport.RenderComboConLogo} compare passando il mouse sulle voci a tendina.
     * <p>Chiamata dopo ogni {@code setModel}: {@code ToolTipManager.registerComponent} è idempotente
     * (rimuove i propri listener prima di riaggiungerli) e a modello sostituito la {@code JList} del
     * popup potrebbe non essere la stessa. Chiamarla qui, non nel costruttore, evita anche di forzare
     * la creazione del popup prima che la finestra sia realizzata.
     */
    private static void registraTooltipTendina(javax.swing.JComboBox<?> combo) {
        try {
            Object popup = combo.getUI().getAccessibleChild(combo, 0);
            if (popup instanceof javax.swing.plaf.basic.BasicComboPopup bcp) {
                javax.swing.ToolTipManager.sharedInstance().registerComponent(bcp.getList());
            }
        } catch (Exception ex) {
            LoggerGC.ScriviErrore(ex);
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
 * Tutte le estrazioni disponibili, native e da configurazione JSON, raggruppate per fornitore.
 * <p>Costruita una volta all'apertura della finestra e usata per riempire le due combo: la prima elenca
 * le chiavi, la seconda le estrazioni del fornitore scelto.
 */
private java.util.Map<String, java.util.List<VoceImport>> estrazioniPerFornitore =
        new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);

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

/**
 * Riempie la combo dei fornitori con le chiavi raccolte, in ordine alfabetico ignorando maiuscole e
 * minuscole, e a cascata quella delle estrazioni.
 * <p>Le due combo sono volutamente vuote nel {@code .form}: il loro contenuto dipende dai file presenti
 * su disco, quindi non può stare nel modello generato dal Designer.
 */
private void popolaComboTipoFile() {
    estrazioniPerFornitore = RaccogliEstrazioni();

    //setModel selezionerebbe la prima voce facendo scattare ComboBox_TipoFileItemStateChanged su una
    //finestra non ancora inizializzata: stacco il listener e allineo lo stato una volta sola alla fine
    java.awt.event.ItemListener[] listeners = ComboBox_TipoFile.getItemListeners();
    for (java.awt.event.ItemListener l : listeners) {
        ComboBox_TipoFile.removeItemListener(l);
    }
    //La TreeMap è già ordinata ignorando maiuscole e minuscole
    ComboBox_TipoFile.setModel(new DefaultComboBoxModel<>(
            estrazioniPerFornitore.keySet().toArray(new String[0])));
    for (java.awt.event.ItemListener l : listeners) {
        ComboBox_TipoFile.addItemListener(l);
    }
    ComboBox_TipoFile.setRenderer(new LoghiImport.RenderComboConLogo());
    registraTooltipTendina(ComboBox_TipoFile);

    popolaComboTipoEstrazione();
}

/**
 * Riempie la combo delle estrazioni con quelle del fornitore selezionato, e la abilita solo se c'è più
 * di una scelta da fare: con una sola estrazione la voce resta visibile — così si sa che cosa verrà
 * importato — ma non c'è nulla da scegliere.
 */
private void popolaComboTipoEstrazione() {
    Object fornitore = ComboBox_TipoFile.getSelectedItem();
    java.util.List<VoceImport> elenco = fornitore == null
            ? java.util.List.of()
            : estrazioniPerFornitore.getOrDefault(fornitore.toString(), java.util.List.of());

    java.awt.event.ItemListener[] listeners = ComboBox_TipoEstrazione.getItemListeners();
    for (java.awt.event.ItemListener l : listeners) {
        ComboBox_TipoEstrazione.removeItemListener(l);
    }
    ComboBox_TipoEstrazione.setModel(new DefaultComboBoxModel<>(elenco.toArray(new VoceImport[0])));
    for (java.awt.event.ItemListener l : listeners) {
        ComboBox_TipoEstrazione.addItemListener(l);
    }
    //Fa comparire il tooltip della descrizione anche sulle righe della tendina (non solo sulla combo
    //chiusa): la JList del popup può cambiare a modello sostituito, registerComponent è idempotente
    registraTooltipTendina(ComboBox_TipoEstrazione);

    boolean daScegliere = elenco.size() > 1;
    ComboBox_TipoEstrazione.setEnabled(daScegliere);
    Label_TipoEstrazione.setEnabled(daScegliere);

    aggiornaCollegamentoParticolarita();
    aggiornaStatoPerVoceSelezionata();
}

/**
 * Riscrive il collegamento alla guida dell'exchange selezionato ({@link DocumentiAiuto#PARTICOLARITA_EXCHANGE}).
 * <p>Segue il fornitore e non l'estrazione: la guida spiega insieme tutti i file di un exchange, accessori compresi,
 * e l'ordine in cui caricarli. Un fornitore senza sezione nella pagina (una configurazione scritta dall'utente) apre
 * la pagina dall'inizio.
 */
private void aggiornaCollegamentoParticolarita() {
    String fornitore = fornitoreSelezionato();
    Label_Particolarita.setVisible(fornitore != null);
    if (fornitore != null) {
        //Il nome di una configurazione dell'utente è testo libero: va reso innocuo per l'HTML della JLabel
        String nome = SenzaHtml(DocumentiAiuto.NomeFornitore(fornitore));
        Label_Particolarita.setText("<html><u>Particolarit&agrave; dell'import " + nome
                + "</u>: cosa scaricare e in che ordine</html>");
    }
}

/**
 * Sceglie il fornitore di un exchange, se c'è: un exchange senza un formato suo lascia la scelta com'è. {@code Crypto.com App} sta sotto
 * {@code Crypto.com}, e il resto del nome dice quale estrazione.
 */
void ProponiFornitore(String exchange) {
    if (exchange == null) return;
    String trovato = null;
    for (String f : estrazioniPerFornitore.keySet()) {
        if (f.equalsIgnoreCase(exchange)) trovato = f;
    }
    String resto = "";
    for (String f : estrazioniPerFornitore.keySet()) {
        if (trovato != null || !exchange.toLowerCase().startsWith(f.toLowerCase() + " ")) continue;
        trovato = f;
        resto = exchange.substring(f.length() + 1).toLowerCase();
    }
    if (trovato == null) return;
    ComboBox_TipoFile.setSelectedItem(trovato);
    for (int i = 0; !resto.isEmpty() && i < ComboBox_TipoEstrazione.getItemCount(); i++) {
        if (ComboBox_TipoEstrazione.getItemAt(i).estrazione.toLowerCase().startsWith(resto)) {
            ComboBox_TipoEstrazione.setSelectedIndex(i);
            return;
        }
    }
}

/** Per i test: il fornitore e l'estrazione scelti. */
String Scelta() {
    VoceImport v = voceSelezionata();
    return v == null ? "" : v.fornitore + " - " + v.estrazione;
}

/** @return il fornitore selezionato nella prima combo, {@code null} se non ce n'è uno vero */
private String fornitoreSelezionato() {
    Object fornitore = ComboBox_TipoFile.getSelectedItem();
    return fornitore == null || isVoceSpeciale(fornitore.toString()) ? null : fornitore.toString();
}

/** Apre la guida sulla sezione dell'exchange selezionato, o dall'inizio se non ce n'è uno. */
private void apriParticolarita() {
    String fornitore = fornitoreSelezionato();
    DocumentiAiuto.Apri(DocumentiAiuto.PARTICOLARITA_EXCHANGE,
            fornitore == null ? null : DocumentiAiuto.AncoraFornitore(fornitore));
}

/** @return l'estrazione selezionata, {@code null} se non ce n'è nessuna disponibile */
private VoceImport voceSelezionata() {
    return (VoceImport) ComboBox_TipoEstrazione.getSelectedItem();
}
   
   
    
    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        Label_TipoFile = new javax.swing.JLabel();
        ComboBox_TipoFile = new javax.swing.JComboBox<>();
        Label_TipoEstrazione = new javax.swing.JLabel();
        ComboBox_TipoEstrazione = new javax.swing.JComboBox<>();
        Label_Particolarita = new javax.swing.JLabel();
        Bottone_SelezionaFile = new javax.swing.JButton();
        Label_NomeExchange = new javax.swing.JLabel();
        ScrollPane_Attenzione = new javax.swing.JScrollPane();
        TextPane_Attenzione = new javax.swing.JTextPane();
        Bottone_Annulla = new javax.swing.JButton();
        CheckBox_Sovrascrivi = new javax.swing.JCheckBox();
        ComboBox_Exchanges = new javax.swing.JComboBox<>();
        Text_NomeWallet = new javax.swing.JTextField();
        Label_NomeWallet = new javax.swing.JLabel();
        ComboBox_TipoImport = new javax.swing.JComboBox<>();
        Label_TipoImport = new javax.swing.JLabel();
        Bottone_Manuale = new javax.swing.JButton();
        Bottone_ProvaConfigurazione = new javax.swing.JButton();
        Bottone_Community = new javax.swing.JButton();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setResizable(false);

        Label_TipoFile.setFont(new java.awt.Font("Noto Sans", 0, 14)); // NOI18N
        Label_TipoFile.setText("Selezionare l'exchange o il fornitore dei dati");

        ComboBox_TipoFile.setFont(new java.awt.Font("Noto Sans", 1, 14)); // NOI18N
        ComboBox_TipoFile.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent evt) {
                ComboBox_TipoFileItemStateChanged(evt);
            }
        });

        Label_TipoEstrazione.setFont(new java.awt.Font("Noto Sans", 0, 14)); // NOI18N
        Label_TipoEstrazione.setText("Selezionare il tipo di estrazione");
        Label_TipoEstrazione.setEnabled(false);

        ComboBox_TipoEstrazione.setFont(new java.awt.Font("Noto Sans", 1, 14)); // NOI18N
        ComboBox_TipoEstrazione.setEnabled(false);
        ComboBox_TipoEstrazione.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent evt) {
                ComboBox_TipoEstrazioneItemStateChanged(evt);
            }
        });

        Label_Particolarita.setFont(new java.awt.Font("Noto Sans", 0, 14)); // NOI18N
        Label_Particolarita.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                Label_ParticolaritaMouseClicked(evt);
            }
        });

        Bottone_SelezionaFile.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/24_Upload.png"))); // NOI18N
        Bottone_SelezionaFile.setText("<html><center><h2>Seleziona file da importare</h2></html>");
        Bottone_SelezionaFile.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_SelezionaFileActionPerformed(evt);
            }
        });

        Label_NomeExchange.setFont(new java.awt.Font("Noto Sans", 0, 14)); // NOI18N
        Label_NomeExchange.setText("Scegli il nome dell'Exchange/Wallet/Blockchain da Importare");
        Label_NomeExchange.setEnabled(false);

        TextPane_Attenzione.setEditable(false);
        TextPane_Attenzione.setContentType("text/html"); // NOI18N
        TextPane_Attenzione.setFont(new java.awt.Font("Noto Sans", 0, 14)); // NOI18N
        TextPane_Attenzione.setText("<html>\n<head>\n<style>\n  body {\n    font-family: 'Noto Sans', Arial, sans-serif;\n    font-size: 13px;\n    margin: 10px 14px;\n    line-height: 1.6;\n  }\n  p { margin: 5px 0; }\n  b { font-weight: bold; }\n  .mono {\n    font-family: monospace;\n    font-size: 12px;\n    font-weight: bold;\n  }\n  ul {\n    margin: 6px 0 4px 18px;\n    padding: 0;\n  }\n  li { margin-bottom: 3px; }\n</style>\n</head>\n<body>\n\n<p><b>Attenzione <br>\nImportazione da cointracking.info o Tatax</b></p>\n\n<p>Per una corretta importazione &egrave; necessario:</p>\n\n<ul>\n  <li>Importare i dati <b>un solo exchange / wallet per volta</b></li>\n  <li>Impostare il <b>nome dell&#39;exchange o wallet</b> nel campo sottostante</li>\n</ul>\n\n<p><i>Esempio:</i> &nbsp;<span class=\"mono\">Binance</span></p>\n\n</body>\n</html>\n");
        TextPane_Attenzione.setEnabled(false);
        ScrollPane_Attenzione.setViewportView(TextPane_Attenzione);

        Bottone_Annulla.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/24_Annulla.png"))); // NOI18N
        Bottone_Annulla.setText("<html><h2>Annulla</h2></html>");
        Bottone_Annulla.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_AnnullaActionPerformed(evt);
            }
        });

        CheckBox_Sovrascrivi.setFont(new java.awt.Font("Noto Sans", 0, 14)); // NOI18N
        CheckBox_Sovrascrivi.setText("Sovrascrivere movimenti già presenti");

        ComboBox_Exchanges.setFont(new java.awt.Font("Noto Sans", 0, 14)); // NOI18N
        ComboBox_Exchanges.setEnabled(false);
        ComboBox_Exchanges.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent evt) {
                ComboBox_ExchangesItemStateChanged(evt);
            }
        });

        Text_NomeWallet.setEnabled(false);
        Text_NomeWallet.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyReleased(java.awt.event.KeyEvent evt) {
                Text_NomeWalletKeyReleased(evt);
            }
        });

        Label_NomeWallet.setFont(new java.awt.Font("Noto Sans", 0, 14)); // NOI18N
        Label_NomeWallet.setText("Indicare nome o indirizzo del Wallet");
        Label_NomeWallet.setEnabled(false);

        ComboBox_TipoImport.setFont(new java.awt.Font("Noto Sans", 0, 14)); // NOI18N
        ComboBox_TipoImport.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "------------", "Exchange", "Wallet", "Transazioni Blockchain" }));
        ComboBox_TipoImport.setEnabled(false);
        ComboBox_TipoImport.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent evt) {
                ComboBox_TipoImportItemStateChanged(evt);
            }
        });

        Label_TipoImport.setFont(new java.awt.Font("Noto Sans", 0, 14)); // NOI18N
        Label_TipoImport.setText("Scegliere che cosa si vuole importare");
        Label_TipoImport.setEnabled(false);

        Bottone_Manuale.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/24_Libro.png"))); // NOI18N
        Bottone_Manuale.setText("<html><h2>Istruzioni</h2></html>");
        Bottone_Manuale.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_ManualeActionPerformed(evt);
            }
        });

        Bottone_ProvaConfigurazione.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/24_Tabella.png"))); // NOI18N
        Bottone_ProvaConfigurazione.setText("<html><center><b>Prova<br>configurazione</b></center></html>");
        Bottone_ProvaConfigurazione.setToolTipText("<html>Prova una configurazione JSON su un file CSV senza importare nulla:<br>mostra i movimenti che produrrebbe e le righe che scarterebbe.</html>");
        Bottone_ProvaConfigurazione.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_ProvaConfigurazioneActionPerformed(evt);
            }
        });

        Bottone_Community.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/24_FrecciaSotto.png"))); // NOI18N
        Bottone_Community.setText("Configurazioni della community");
        Bottone_Community.setToolTipText("<html>Configurazioni di importazione scritte da altri utenti e controllate dall'autore del programma:<br>si scaricano da qui e compaiono nelle tendine con il prefisso Community.</html>");
        Bottone_Community.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_CommunityActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(Label_NomeExchange, javax.swing.GroupLayout.DEFAULT_SIZE, 589, Short.MAX_VALUE)
                    .addComponent(CheckBox_Sovrascrivi, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(Label_TipoImport, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(ComboBox_TipoImport, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(ComboBox_Exchanges, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(Text_NomeWallet)
                    .addComponent(Label_TipoFile, javax.swing.GroupLayout.DEFAULT_SIZE, 589, Short.MAX_VALUE)
                    .addComponent(Label_NomeWallet, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(Bottone_SelezionaFile, javax.swing.GroupLayout.PREFERRED_SIZE, 240, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 109, Short.MAX_VALUE)
                        .addComponent(Bottone_Annulla, javax.swing.GroupLayout.PREFERRED_SIZE, 240, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addComponent(ComboBox_TipoFile, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(Label_TipoEstrazione, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(ComboBox_TipoEstrazione, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(Label_Particolarita, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 13, Short.MAX_VALUE)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(ScrollPane_Attenzione, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.PREFERRED_SIZE, 403, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(Bottone_Community, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.PREFERRED_SIZE, 403, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                        .addComponent(Bottone_ProvaConfigurazione, javax.swing.GroupLayout.PREFERRED_SIZE, 155, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(Bottone_Manuale, javax.swing.GroupLayout.PREFERRED_SIZE, 240, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(Label_TipoFile, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(ComboBox_TipoFile, javax.swing.GroupLayout.PREFERRED_SIZE, 40, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(Label_TipoEstrazione, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(ComboBox_TipoEstrazione, javax.swing.GroupLayout.PREFERRED_SIZE, 40, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(Label_Particolarita, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(CheckBox_Sovrascrivi, javax.swing.GroupLayout.PREFERRED_SIZE, 40, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(Label_TipoImport, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(ComboBox_TipoImport, javax.swing.GroupLayout.PREFERRED_SIZE, 40, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(18, 18, 18)
                        .addComponent(Label_NomeExchange, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(ComboBox_Exchanges, javax.swing.GroupLayout.PREFERRED_SIZE, 40, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(18, 18, 18)
                        .addComponent(Label_NomeWallet, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(Text_NomeWallet, javax.swing.GroupLayout.PREFERRED_SIZE, 40, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(ScrollPane_Attenzione)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(Bottone_Community, javax.swing.GroupLayout.PREFERRED_SIZE, 40, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                        .addComponent(Bottone_Annulla, javax.swing.GroupLayout.PREFERRED_SIZE, 60, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addComponent(Bottone_Manuale, javax.swing.GroupLayout.PREFERRED_SIZE, 60, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addComponent(Bottone_SelezionaFile, javax.swing.GroupLayout.PREFERRED_SIZE, 60, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(Bottone_ProvaConfigurazione, javax.swing.GroupLayout.PREFERRED_SIZE, 60, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        pack();
    }// </editor-fold>//GEN-END:initComponents

    private void ComboBox_TipoFileItemStateChanged(java.awt.event.ItemEvent evt) {//GEN-FIRST:event_ComboBox_TipoFileItemStateChanged
        //Cambiando fornitore cambiano le estrazioni disponibili; lo stato dei campi viene poi
        //riallineato da popolaComboTipoEstrazione sulla nuova selezione
        popolaComboTipoEstrazione();
    }//GEN-LAST:event_ComboBox_TipoFileItemStateChanged

    private void ComboBox_TipoEstrazioneItemStateChanged(java.awt.event.ItemEvent evt) {//GEN-FIRST:event_ComboBox_TipoEstrazioneItemStateChanged
        aggiornaStatoPerVoceSelezionata();
    }//GEN-LAST:event_ComboBox_TipoEstrazioneItemStateChanged

    /**
     * Abilita i campi della finestra in base alla voce selezionata nella combo del tipo di file.
     * <p>Richiamata sia dall'evento della combo sia una volta al termine di {@link #popolaComboTipoFile()},
     * perché il riempimento avviene con il listener staccato.
     */
    private void aggiornaStatoPerVoceSelezionata() {
        VoceImport voceSelezionata = voceSelezionata();

        //Descrizione dell'import come tooltip: sulla combo delle estrazioni (chiusa e a tendina, via
        //renderer) e anche su quella dei fornitori, che resta sempre abilitata quando l'estrazione è
        //unica e la sua combo è disattivata.
        String tip = voceSelezionata != null ? voceSelezionata.tooltip() : null;
        ComboBox_TipoEstrazione.setToolTipText(tip);
        ComboBox_TipoFile.setToolTipText(tip);

        if (voceSelezionata == null) {
            disabilitaCampiImport();
            return;
        }

        if (voceSelezionata.isJson()) {

            try {
                ImportazioneGenerica.ConfigurazioneImport cfg
                        = ImportazioneGenerica.ConfigurazioneImport.carica(voceSelezionata.fileJson.getAbsolutePath());

                String nomeExchange = cfg.nomeExchange != null ? cfg.nomeExchange.trim() : "";

                if (nomeExchange.isBlank()) {
                    ComboBox_Exchanges.setModel(new DefaultComboBoxModel<>(ordinaVoci(Exchanges)));

                    Label_TipoImport.setEnabled(true);
                    ComboBox_TipoImport.setEnabled(true);
                    TextPane_Attenzione.setEnabled(true);
                    ComboBox_TipoImport.setSelectedIndex(0);

                    Label_NomeExchange.setEnabled(true);
                    ComboBox_Exchanges.setEnabled(true);
                    Bottone_SelezionaFile.setEnabled(false);

                } else {
                    Label_TipoImport.setEnabled(false);
                    ComboBox_TipoImport.setEnabled(false);
                    Label_NomeExchange.setEnabled(false);
                    ComboBox_Exchanges.setEnabled(false);
                    Text_NomeWallet.setEnabled(false);
                    TextPane_Attenzione.setEnabled(false);
                    Bottone_SelezionaFile.setEnabled(true);
                }

            } catch (Exception ex) {
                LoggerGC.ScriviErrore(ex);
                disabilitaCampiImport();
            }
        } else if (voceSelezionata.isNativo(NAT_COINTRACKING)
                || voceSelezionata.isNativo(NAT_TATAX_OLD)) {

            // --- Comportamento originale CoinTracking / Tatax ---
            Label_TipoImport.setEnabled(true);
            ComboBox_TipoImport.setEnabled(true);
            TextPane_Attenzione.setEnabled(true);
            ComboBox_TipoImport.setSelectedIndex(0);
            Bottone_SelezionaFile.setEnabled(false);

        } else {

            // --- Tutte le altre voci native ---
            Label_NomeExchange.setEnabled(false);
            Label_TipoImport.setEnabled(false);
            ComboBox_Exchanges.setEnabled(false);
            ComboBox_TipoImport.setEnabled(false);
            Text_NomeWallet.setEnabled(false);
            TextPane_Attenzione.setEnabled(false);
            Bottone_SelezionaFile.setEnabled(true);
        }
    }

    /** Disabilita i campi dipendenti dal tipo di file, usato quando la voce selezionata non è utilizzabile. */
    private void disabilitaCampiImport() {
        Label_NomeExchange.setEnabled(false);
        Label_TipoImport.setEnabled(false);
        ComboBox_Exchanges.setEnabled(false);
        ComboBox_TipoImport.setEnabled(false);
        Text_NomeWallet.setEnabled(false);
        TextPane_Attenzione.setEnabled(false);
        Bottone_SelezionaFile.setEnabled(false);
    }

    private void Bottone_AnnullaActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_AnnullaActionPerformed
        // TODO add your handling code here:
        this.dispose();
    }//GEN-LAST:event_Bottone_AnnullaActionPerformed

    private void Bottone_ProvaConfigurazioneActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_ProvaConfigurazioneActionPerformed
        //Prova di una configurazione JSON su un CSV, senza scrivere nulla (ProvaConfigurazioneImport)
        File json = ScegliConfigurazioneDaProvare();
        if (json == null) {
            return;
        }
        File[] csv = ScegliFileDaImportare(false);
        if (csv == null) {
            return;
        }
        GUI_ProvaConfigurazione.Avvia(this, json, csv[0]);
    }//GEN-LAST:event_Bottone_ProvaConfigurazioneActionPerformed

    private void Bottone_CommunityActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_CommunityActionPerformed
        //Catalogo delle configurazioni condivise: se ne sono state scaricate o eliminate, le tendine vanno ricaricate
        if (GUI_ConfigurazioniCommunity.Mostra(this)) {
            popolaComboTipoFile();
        }
    }//GEN-LAST:event_Bottone_CommunityActionPerformed

    /**
     * La configurazione da provare: quella selezionata nelle tendine, se e' un JSON e l'utente la conferma, altrimenti
     * un file scelto a mano (anche fuori dalle cartelle del programma, per esempio appena scritto con un'IA).
     * @return il file, oppure {@code null} se l'utente ha annullato
     */
    private File ScegliConfigurazioneDaProvare() {
        VoceImport voce = voceSelezionata();
        if (voce != null && voce.isJson() && voce.fileJson.exists()) {
            Object[] opzioni = {"Usa la configurazione selezionata", "Scegli un altro file JSON", "Annulla"};
            int scelta = Dialoghi.showOptionDialog(this,
                    "Provare la configurazione selezionata (" + voce.fileJson.getName() + ")\n"
                    + "oppure un altro file JSON?",
                    "Prova della configurazione", JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE,
                    null, opzioni, opzioni[0]);
            if (scelta == 0) return voce.fileJson;
            if (scelta != 1) return null;
        }
        String cartella = DatabaseH2.Pers_Opzioni_Leggi("Directory_ProvaConfigurazione");
        JFileChooser fc = new JFileChooser(cartella != null && !cartella.isBlank() ? cartella
                : VarStatiche.getCartella_ConfigImport());
        fc.setDialogTitle("Configurazione JSON da provare");
        fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Configurazioni JSON", "json"));
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION || fc.getSelectedFile() == null) {
            return null;
        }
        DatabaseH2.Pers_Opzioni_Scrivi("Directory_ProvaConfigurazione", fc.getSelectedFile().getParent());
        return fc.getSelectedFile();
    }
   
    
    
    /**
     * Apre la scelta dei file da importare partendo dall'ultima cartella usata, e la ricorda.
     * @param multipla {@code true} per permettere di scegliere piu' file in una volta
     * @return i file scelti (almeno uno), oppure {@code null} se l'utente ha annullato
     */
    private File[] ScegliFileDaImportare(boolean multipla) {
        JFileChooser fc = new JFileChooser(DatabaseH2.Pers_Opzioni_Leggi("Directory_ImportazioniGestione"));
        fc.setMultiSelectionEnabled(multipla);
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return null;
        }
        File[] files = multipla ? fc.getSelectedFiles() : new File[]{fc.getSelectedFile()};
        if (files == null || files.length == 0 || files[0] == null) {
            return null;
        }
        DatabaseH2.Pers_Opzioni_Scrivi("Directory_ImportazioniGestione", files[0].getParent());
        return files;
    }

    /**
     * Controlla i file scelti per una delle voci dell'app Crypto.com (App CSV, Fiat Wallet CSV, Carta CSV) prima di
     * importarli: i tre export hanno la stessa intestazione, quindi per ognuno che sembra un altro dei tre, o nemmeno
     * un export dell'app, dice con quale voce va caricato e lascia scegliere se saltarlo o importarlo comunque (il
     * riconoscimento puo' sbagliare, quindi non blocca mai).
     * @param files i file scelti
     * @param atteso il tipo di file della voce scelta
     * @return i file da importare, oppure {@code null} se non ne resta nessuno
     */
    private File[] FileCDCDaImportare(File[] files, CDC_FiatECardWallet.TipoFileCDC atteso) {
        java.util.List<File> daImportare = new ArrayList<>();
        for (File file : files) {
            CDC_FiatECardWallet.TipoFileCDC tipo = CDC_FiatECardWallet.RiconosciFile(file);
            String messaggio;
            if (tipo == atteso) {
                messaggio = null;
            } else if (tipo == CDC_FiatECardWallet.TipoFileCDC.SCONOSCIUTO) {
                messaggio = "Il file \"" + file.getName() + "\" non sembra un export dell'App Crypto.com:\n"
                        + "manca l'intestazione \"Timestamp (UTC),Transaction Description,...\".\n\n"
                        + "Controllare di aver scelto il file giusto, o il tipo di importazione giusto.";
            } else {
                String scheda = switch (tipo) {
                    case FIAT_WALLET -> ",\noppure dalla scheda \"Crypto.com\", sotto-scheda \"Fiat Wallet\"";
                    case CARD_WALLET -> ",\noppure dalla scheda \"Crypto.com\", sotto-scheda \"Carta\"";
                    default -> "";
                };
                String effetto = switch (atteso) {
                    case FIAT_WALLET -> "Caricato qui, le sue righe finirebbero fra quelle del Fiat Wallet,\n"
                            + "da cui si calcola anche la parte FIAT del quadro W/RW.";
                    case CARD_WALLET -> "Caricato qui, le sue righe finirebbero fra quelle della carta.";
                    default -> "Importato qui, i suoi movimenti risulterebbero sconosciuti.";
                };
                messaggio = "Il file \"" + file.getName() + "\" sembra " + DescrizioneFileCDC(tipo) + " di Crypto.com,\n"
                        + "non " + DescrizioneFileCDC(atteso) + ".\n\n"
                        + "Va caricato con la voce \"Crypto.com - " + VoceFileCDC(tipo) + "\" di questa finestra" + scheda + ".\n"
                        + effetto;
            }
            if (messaggio == null) {
                daImportare.add(file);
                continue;
            }
            Object[] opzioni = {"Salta il file", "Importa comunque"};
            int scelta = Dialoghi.showOptionDialog(this, messaggio, "File non riconosciuto",
                    JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, opzioni, opzioni[0]);
            if (scelta == 1) {
                daImportare.add(file);
            }
        }
        return daImportare.isEmpty() ? null : daImportare.toArray(new File[0]);
    }

    /** @return come si chiama nei messaggi un export dell'app Crypto.com */
    private static String DescrizioneFileCDC(CDC_FiatECardWallet.TipoFileCDC tipo) {
        return switch (tipo) {
            case FIAT_WALLET -> "l'estratto del Fiat Wallet";
            case CARD_WALLET -> "l'estratto della carta";
            default -> "l'export delle transazioni crypto dell'App";
        };
    }

    /** @return la voce della seconda combo che importa quell'export dell'app Crypto.com */
    private static String VoceFileCDC(CDC_FiatECardWallet.TipoFileCDC tipo) {
        return switch (tipo) {
            case FIAT_WALLET -> "Fiat Wallet CSV";
            case CARD_WALLET -> "Carta CSV";
            default -> "App CSV";
        };
    }

    /**
     * Carica i CSV del Fiat Wallet o della carta Crypto.com dove li caricano i pulsanti della scheda <i>Crypto.com</i>
     * ({@link Principale#CDC_CaricaCsvDaImportazione}), poi dice quante righe sono entrate e dove si vedono, visto che
     * fra i movimenti non compaiono. Niente documento di origine e niente ricalcolo: i movimenti non cambiano.
     * @param files i file scelti, gia' controllati
     * @param fiatWallet {@code true} per il Fiat Wallet, {@code false} per la carta
     */
    private void CaricaFiatWalletOCartaCDC(File[] files, boolean fiatWallet) {
        String titolo = fiatWallet ? "Fiat Wallet Crypto.com" : "Carta Crypto.com";
        java.util.List<String> percorsi = new ArrayList<>();
        for (File f : files) {
            percorsi.add(f.getAbsolutePath());
        }
        int[] esito;
        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            esito = Principale.CDC_CaricaCsvDaImportazione(percorsi, fiatWallet);
        } finally {
            this.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
        }
        if (esito == null) {
            Messaggi.WarningMessage(titolo, "La finestra principale non &egrave; aperta: nessun file &egrave; stato caricato.", this);
            return;
        }
        String righe;
        if (esito[0] == 0) {
            righe = "Nessuna riga nuova: " + (files.length == 1 ? "il file era gi&agrave; caricato" : "i file erano gi&agrave; caricati")
                    + " (" + esito[1] + " righe in tutto).";
        } else {
            righe = (esito[0] == 1 ? "1 riga nuova caricata" : esito[0] + " righe nuove caricate")
                    + (files.length > 1 ? " da " + files.length + " file" : "") + " (" + esito[1] + " righe in tutto).";
        }
        String dove = fiatWallet
                ? "nella scheda <b>Crypto.com</b>, sotto-scheda <b>Fiat Wallet</b>.<br>Le stesse righe servono alla parte FIAT del quadro W/RW."
                : "nella scheda <b>Crypto.com</b>, sotto-scheda <b>Carta</b>, e nella scheda <b>Carte</b> insieme alle altre carte.";
        Messaggi.SuccessMessage(titolo, righe + "<br><br>Queste righe non sono movimenti e non compaiono fra le Transazioni Crypto.<br>"
                + "I risultati si trovano " + dove, this);
        dispose();
    }

    /** L'importazione di un singolo file: restituisce quello che restituisce {@link DocumentiFonte#EseguiImportDaFile}. */
    private interface ImportDaFile {
        boolean importa(File file, Download progressb);
    }

    /**
     * Importa uno dopo l'altro i file scelti con lo stesso import, in background e con una sola finestra di
     * avanzamento, e alla fine mostra un solo resoconto con la somma di tutti.
     * <p>Ogni file resta un documento di origine a se' ({@code EseguiImportDaFile} per file), cosi' la
     * deduplica, il campo [41] e l'eventuale cancellazione del documento funzionano come per un file solo.
     * Un Interrompi ferma il file in corso e non fa partire i successivi.
     * @param files i file da importare, nell'ordine in cui sono stati scelti
     * @param ripristinaStdout {@code true} per gli import che a fine lavoro staccavano il log dalla finestra
     * @param importazione l'import di un file
     */
    private void ImportaFileInSequenza(File[] files, boolean ripristinaStdout, ImportDaFile importazione) {
        Component c = this;
        Download progressb = new Download();
        Bottone_SelezionaFile.setEnabled(false);
        Bottone_Annulla.setEnabled(false);
        Bottone_ProvaConfigurazione.setEnabled(false);
        Bottone_Community.setEnabled(false);
        Thread thread = new Thread() {
            /** Esegue in background l'importazione dei file scelti. */
            @Override
            public void run() {
                try {
                    c.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
                    RiepilogoImport riepilogo = new RiepilogoImport();
                    for (int i = 0; i < files.length; i++) {
                        if (riepilogo.interrotto || progressb.FineThread) {
                            break;
                        }
                        if (files.length > 1) {
                            progressb.setTitle("File " + (i + 1) + " di " + files.length + " - " + files[i].getName());
                        }
                        Importazioni.AzzeraContatori();
                        boolean ok = importazione.importa(files[i], progressb);
                        if (ok && Importazioni.TransazioniAggiunte > 0) {
                            Principale.TabellaCryptodaAggiornare = true;
                        }
                        riepilogo.aggiungi(files[i]);
                    }
                    c.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                    riepilogo.mostra(c);
                    if (ripristinaStdout) {
                        progressb.RipristinaStdout();
                    }
                    dispose();
                } catch (Exception ex) {
                    LoggerGC.ScriviErrore(ex);
                } finally {
                    c.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                    Bottone_SelezionaFile.setEnabled(true);
                    Bottone_Annulla.setEnabled(true);
                    Bottone_ProvaConfigurazione.setEnabled(true);
                    Bottone_Community.setEnabled(true);
                    progressb.dispose();
                }
            }
        };
        progressb.SetThread(thread);
        thread.start();
        progressb.setDefaultCloseOperation(0);
        progressb.setLocationRelativeTo(this);
        progressb.setVisible(true);
    }

    /**
     * Fa scegliere i file Auto-Invest e, se c'è il Rebalancing senza Subscription o senza Redemption, avvisa
     * <b>prima</b> di abbinare: il verso dei ribilanciamenti si ricava da quei due file letti nello stesso passaggio,
     * e un ribilanciamento creato non viene più rifatto ({@link Binance_AutoInvest#MancantiPerRibilanciamenti}).
     * L'utente può rifare la selezione, proseguire comunque o rinunciare.
     * @return i file da abbinare, {@code null} se l'utente rinuncia
     */
    private File[] ScegliFileAutoInvest() {
        while (true) {
            File[] files = ScegliFileDaImportare(true);
            if (files == null) {
                return null;
            }
            switch (ControllaSelezioneAutoInvest(files)) {
                case ABBINA:
                    return files;
                case RIFAI:
                    continue;
                default:
                    return null;
            }
        }
    }

    /** Che cosa fare dei file Auto-Invest scelti, dopo il controllo di {@link #ControllaSelezioneAutoInvest}. */
    private enum SceltaAutoInvest { ABBINA, RIFAI, ANNULLA }

    /**
     * Controlla i file Auto-Invest scelti e, se manca qualcosa ai ribilanciamenti, chiede che cosa fare.
     * @param files i file scelti
     * @return {@code ABBINA} se la scelta è completa o l'utente prosegue comunque, {@code RIFAI} per tornare alla
     *         selezione, {@code ANNULLA} se rinuncia o chiude il dialogo
     */
    private SceltaAutoInvest ControllaSelezioneAutoInvest(File[] files) {
        //Il tipo si riconosce dall'intestazione, non dal nome: l'utente può aver rinominato i file
        java.util.Set<Binance_AutoInvest.TipoFile> tipi = java.util.EnumSet.noneOf(Binance_AutoInvest.TipoFile.class);
        StringBuilder scelti = new StringBuilder();
        StringBuilder nonLetti = new StringBuilder();
        int riconosciuti = 0;
        for (File f : files) {
            Binance_AutoInvest.TipoFile tipo = Binance_AutoInvest.RiconosciFile(f);
            tipi.add(tipo);
            scelti.append("\n- ").append(SenzaHtml(f.getName())).append(" (")
                    .append(tipo == Binance_AutoInvest.TipoFile.SCONOSCIUTO ? "non riconosciuto" : tipo.nome)
                    .append(")");
            if (tipo == Binance_AutoInvest.TipoFile.TRANSAZIONI) {
                nonLetti.append("\n- ").append(SenzaHtml(f.getName())).append(": è il file delle transazioni"
                        + " Binance, va importato con la voce CSV, prima di questa.");
            } else if (tipo == Binance_AutoInvest.TipoFile.SCONOSCIUTO) {
                nonLetti.append("\n- ").append(SenzaHtml(f.getName())).append(": la prima riga non è l'intestazione"
                        + " di un file Subscription, Rebalancing o Redemption.");
            } else {
                riconosciuti++;
            }
        }
        if (nonLetti.length() > 0) {
            int n = files.length - riconosciuti;
            AppDialog.Builder avviso = AppDialog.builder(this)
                    .windowTitle("File Auto-Invest non riconosciuti")
                    .bodyTitle(n == 1 ? "Un file scelto non è un file di dettaglio Auto-Invest"
                            : n + " file scelti non sono file di dettaglio Auto-Invest")
                    .showTitleInBody(true)
                    .theme()
                    .type(AppDialog.DialogType.WARNING)
                    .message(riconosciuti == 0 ? "Nessuno dei file scelti può essere letto da questa voce."
                            : "Questi file non verranno letti, gli altri sì.")
                    .details("Il tipo di ogni file si riconosce dal contenuto, cioè dalla prima riga, non dal nome:"
                            + " i file rinominati vanno bene. Un file aperto e risalvato con un foglio di calcolo può"
                            + " non essere più riconosciuto, in quel caso va riscaricato da Binance.\n" + nonLetti
                            + "\n\nFile scelti:" + scelti)
                    .action(AppDialog.DialogAction.builder("annulla", "Annulla")
                            .role(AppDialog.ActionRole.SECONDARY)
                            .build());
            if (riconosciuti > 0) {
                avviso.action(AppDialog.DialogAction.builder("prosegui", "Prosegui senza quei file")
                        .role(AppDialog.ActionRole.NEUTRAL)
                        .build());
            }
            AppDialog.DialogResult esito = avviso
                    .action(AppDialog.DialogAction.builder("rifai", "Rifai la selezione")
                            .role(AppDialog.ActionRole.PRIMARY)
                            .build())
                    .showDialog();
            if (esito == null || !esito.isAction("prosegui")) {
                return esito != null && esito.isAction("rifai") ? SceltaAutoInvest.RIFAI : SceltaAutoInvest.ANNULLA;
            }
        }
        java.util.List<Binance_AutoInvest.TipoFile> mancanti = Binance_AutoInvest.MancantiPerRibilanciamenti(tipi);
        if (mancanti.isEmpty()) {
            return SceltaAutoInvest.ABBINA;
        }
        String elencoMancanti = mancanti.size() == 2
                ? "i file " + mancanti.get(0).nome + " e " + mancanti.get(1).nome
                : "il file " + mancanti.get(0).nome;
        AppDialog.DialogResult result = AppDialog.builder(this)
                .windowTitle("File Auto-Invest incompleti")
                .bodyTitle("Manca" + (mancanti.size() == 2 ? "no " : " ") + elencoMancanti)
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.WARNING)
                .message("Il file Rebalancing va scelto insieme ai file Subscription e Redemption.")
                .details("Il file Rebalancing non dice quali monete sono state vendute e quali comprate: il programma"
                        + " lo ricava dagli acquisti del file Subscription e dai riscatti del file Redemption, solo se"
                        + " sono scelti nello stesso passaggio. Senza, il verso viene stimato dai prezzi di mercato,"
                        + " e un ribilanciamento ricostruito non viene rifatto ai passaggi successivi: per correggerlo"
                        + " andrebbe prima cancellato.\n\nFile scelti:" + scelti)
                .action(AppDialog.DialogAction.builder("annulla", "Annulla")
                        .role(AppDialog.ActionRole.SECONDARY)
                        .build())
                .action(AppDialog.DialogAction.builder("prosegui", "Prosegui comunque")
                        .role(AppDialog.ActionRole.NEUTRAL)
                        .build())
                .action(AppDialog.DialogAction.builder("rifai", "Rifai la selezione")
                        .role(AppDialog.ActionRole.PRIMARY)
                        .build())
                .showDialog();
        if (result != null && result.isAction("prosegui")) {
            return SceltaAutoInvest.ABBINA;
        }
        return result != null && result.isAction("rifai") ? SceltaAutoInvest.RIFAI : SceltaAutoInvest.ANNULLA;
    }

    /** Quanti movimenti dell'archivio puntano a ciascuno dei documenti dati (campo [41]), come origine o supporto. */
    private static java.util.Map<Integer, Integer> MovimentiPerDocumento(java.util.Collection<Integer> ids) {
        java.util.Map<Integer, Integer> conteggi = new java.util.HashMap<>();
        if (ids.isEmpty()) return conteggi;
        for (String[] v : Principale.MappaCryptoWallet.values()) {
            if (v == null || v.length <= 41) continue;
            for (int id : ids) {
                if (DocumentiFonte.Collegato(v[41], id)) conteggi.merge(id, 1, Integer::sum);
            }
        }
        return conteggi;
    }

    /** Un nome di file dentro l'HTML di un dialogo: i caratteri che l'HTML interpreta diventano testo. */
    private static String SenzaHtml(String testo) {
        return testo.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /**
     * Il CSV della carta MiniPay ({@link MiniPay_SpeseCarta}): controlla che il wallet MiniPay esista e che la catena sia
     * scaricata fino all'ultima riga del file (altrimenti propone di scaricarla), mostra cosa verra' corretto con lo spread
     * e, su conferma, scrive valori e note e conserva il file come documento di supporto.
     */
    private void ImportaSpeseCartaMiniPay() {
        File[] files = ScegliFileDaImportare(false);
        if (files == null) {
            return;
        }
        File file = files[0];
        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            java.util.List<MiniPay_SpeseCarta.Riga> righe;
            try {
                righe = MiniPay_SpeseCarta.Leggi(java.nio.file.Files.readString(file.toPath(), java.nio.charset.StandardCharsets.UTF_8));
            } catch (IllegalArgumentException ex) {
                Messaggi.WarningMessage("Carta MiniPay", "Il file non &egrave; la cronologia della carta MiniPay:<br>"
                        + ex.getMessage(), this);
                return;
            } catch (java.io.IOException ex) {
                Messaggi.WarningMessage("Carta MiniPay", "Impossibile leggere il file:<br>" + ex.getMessage(), this);
                return;
            }

            //1. Il wallet MiniPay deve esistere: senza, nessun movimento da correggere e nessun posto dove scaricarli
            String prefisso = MiniPay_SpeseCarta.PrefissoWallet(righe);
            java.util.List<String> wallet = MiniPay_SpeseCarta.WalletCompatibili(
                    DatabaseH2.Pers_Wallets_LeggiTabella().values(), prefisso);
            if (wallet.isEmpty()) {
                Messaggi.WarningMessage("Carta MiniPay - importazione annullata",
                        "In Gestione Wallet non c'&egrave; nessun wallet sulla rete Celo"
                        + (prefisso == null ? "" : " il cui indirizzo inizi per <b>" + prefisso + "</b>")
                        + ".<br>Aggiungi prima il wallet MiniPay (voce <b>MiniPay (CELO)</b>) e poi rileggi il file.", this);
                return;
            }
            if (wallet.size() > 1) {
                Messaggi.WarningMessage("Carta MiniPay - importazione annullata",
                        "In Gestione Wallet ci sono " + wallet.size() + " wallet sulla rete Celo e il file non contiene un"
                        + " deposito dal quale riconoscere quello giusto.", this);
                return;
            }
            String walletMiniPay = wallet.get(0);
            String safe = Trans_MiniPay.SafeRegistrate().get(walletMiniPay.toLowerCase());
            java.util.Set<String> nomi = MiniPay_SpeseCarta.NomiWallet(walletMiniPay, safe);

            //2. Le spese del file devono essere nell'archivio: se l'ultimo movimento scaricato e' precedente all'ultima
            //riga approvata del file si scarica prima (il pagamento puo' comunque non essere ancora sulla catena)
            long finoA = MiniPay_SpeseCarta.UltimoApprovatoMs(righe);
            long scaricatoFino = MiniPay_SpeseCarta.UltimoMovimentoMs(Principale.MappaCryptoWallet, nomi);
            if (scaricatoFino < finoA) {
                this.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                AppDialog.DialogResult scarica = AppDialog.builder(this)
                        .windowTitle("Carta MiniPay")
                        .bodyTitle("Movimenti non aggiornati")
                        .showTitleInBody(true)
                        .theme()
                        .type(AppDialog.DialogType.INFO)
                        .message("I movimenti del wallet MiniPay sono scaricati fino al <b>"
                                + (scaricatoFino == 0 ? "- (nessuno)" : FunzioniDate.ConvertiDatadaLongAlSecondo(scaricatoFino))
                                + "</b>, il file arriva al <b>" + FunzioniDate.ConvertiDatadaLongAlSecondo(finoA) + "</b>.")
                        .details("Prima di abbinare le spese scarico i nuovi movimenti dalla catena. Se rinunci l'importazione"
                                + " viene annullata.")
                        .action(AppDialog.DialogAction.builder("annulla", "Annulla importazione")
                                .role(AppDialog.ActionRole.SECONDARY).build())
                        .action(AppDialog.DialogAction.builder("scarica", "Scarica ora")
                                .role(AppDialog.ActionRole.PRIMARY).build())
                        .showDialog();
                if (scarica == null || !"scarica".equals(scarica.getActionId())) {
                    return;
                }
                GUI_GestioneWallets gestione = new GUI_GestioneWallets();
                gestione.setLocationRelativeTo(this);
                gestione.AggiornaWallets(java.util.List.of(walletMiniPay + ";"
                        + Trans_MiniPay.UltimoBloccoImportato(Principale.MappaCryptoWallet, walletMiniPay) + ";" + Trans_MiniPay.RETE));
                safe = Trans_MiniPay.SafeRegistrate().get(walletMiniPay.toLowerCase());
                nomi = MiniPay_SpeseCarta.NomiWallet(walletMiniPay, safe);
                this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
            }

            //3. Anteprima: niente viene scritto prima della conferma
            MiniPay_SpeseCarta.Piano piano = MiniPay_SpeseCarta.Pianifica(righe, Principale.MappaCryptoWallet, nomi,
                    Prezzi::CambioUSDEUR);
            this.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
            if (piano.abbinamenti.isEmpty() && piano.conferme.isEmpty()) {
                Messaggi.InfoMessage("Carta MiniPay", "Nessuna spesa da correggere.",
                        MiniPay_SpeseCarta.RiepilogoHtml(piano, 15), this);
                return;
            }
            AppDialog.DialogResult conferma = AppDialog.builder(this)
                    .windowTitle("Carta MiniPay")
                    .bodyTitle("Spese della carta MiniPay")
                    .showTitleInBody(true)
                    .theme()
                    .type(AppDialog.DialogType.INFO)
                    .message("Movimenti che verranno corretti: <b>" + piano.abbinamenti.size() + "</b>."
                            + (piano.movimentiDaDividere() + piano.movimentiDaRiorare() == 0 ? ""
                                    : "<br>Con l'orario del pagamento con la carta: <b>" + piano.movimentiDaDividere()
                                    + "</b> divisi (in <b>" + piano.pezziDaCreare() + "</b> movimenti) e <b>"
                                    + piano.movimentiDaRiorare() + "</b> spostati.")
                            + (piano.conferme.isEmpty() ? "" : "<br>Movimenti con pagamento in attesa ora confermato: <b>"
                                    + piano.conferme.size() + "</b>."))
                    .details(MiniPay_SpeseCarta.RiepilogoHtml(piano, 15))
                    .detailsScrollable()
                    .action(AppDialog.DialogAction.builder("annulla", "Annulla")
                            .role(AppDialog.ActionRole.SECONDARY).build())
                    .action(AppDialog.DialogAction.builder("applica", "Applica")
                            .role(AppDialog.ActionRole.PRIMARY).build())
                    .showDialog();
            if (conferma == null || !"applica".equals(conferma.getActionId())) {
                return;
            }

            //4. Il file si conserva come documento di supporto e si collega a tutto il gruppo di ogni movimento corretto
            DocumentiFonte.Registrazione documento = DocumentiFonte.Registra(file, DocumentiFonte.TIPO_CSV, "MiniPay carta");
            int corretti = MiniPay_SpeseCarta.Applica(piano, documento.Id);
            if (corretti == 0 && documento.Nuovo) {
                DocumentiFonte.Annulla(documento.Id);
            }
            Principale.TabellaCryptodaAggiornare = true;
            Messaggi.SuccessMessage("Carta MiniPay", "Movimenti corretti: <b>" + corretti + "</b>"
                    + (piano.movimentiDaDividere() + piano.movimentiDaRiorare() == 0 ? "" : " (divisi: <b>" + piano.movimentiDaDividere()
                            + "</b>, orario spostato: <b>" + piano.movimentiDaRiorare() + "</b>)") + ".<br>"
                    + "Spread complessivo: <b>" + MiniPay_SpeseCarta.Segno(piano.totaleSalvato().subtract(piano.totaleReale()))
                    + " EUR (" + MiniPay_SpeseCarta.Segno(piano.spreadPercentuale()) + "%)</b>.<br><br>"
                    + "Il valore in euro dei movimenti &egrave; cambiato: le plusvalenze e le giacenze degli anni interessati"
                    + " vengono ricalcolate.<br>Premi <b>Salva</b> nella sezione 'Transazioni Crypto' per rendere permanenti"
                    + " le modifiche.", this);
            dispose();
        } catch (Exception ex) {
            LoggerGC.ScriviErrore(ex);
            Messaggi.WarningMessage("Carta MiniPay", "Errore durante l'importazione: " + ex.getMessage(), this);
        } finally {
            this.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
        }
    }

    /**
     * Il CSV della carta ether.fi ({@link EtherFi_SpeseCarta}): stesso percorso di {@link #ImportaSpeseCartaMiniPay}, con il
     * conto ether.fi Cash (la Safe) al posto del wallet MiniPay e l'abbinamento per tempo e importo coerente.
     */
    private void ImportaSpeseCartaEtherFi() {
        File[] files = ScegliFileDaImportare(false);
        if (files == null) {
            return;
        }
        File file = files[0];
        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            java.util.List<EtherFi_SpeseCarta.Riga> righe;
            try {
                righe = EtherFi_SpeseCarta.Leggi(java.nio.file.Files.readString(file.toPath(), java.nio.charset.StandardCharsets.UTF_8));
            } catch (IllegalArgumentException ex) {
                Messaggi.WarningMessage("Carta ether.fi", "Il file non &egrave; la cronologia della carta ether.fi:<br>"
                        + ex.getMessage(), this);
                return;
            } catch (java.io.IOException ex) {
                Messaggi.WarningMessage("Carta ether.fi", "Impossibile leggere il file:<br>" + ex.getMessage(), this);
                return;
            }

            //1. Il conto ether.fi Cash deve esistere (e essere stato riconosciuto da un'importazione): il file non porta
            //nessun indirizzo, quindi con piu' conti si chiede quale
            java.util.List<String> wallet = EtherFi_SpeseCarta.WalletCompatibili(
                    DatabaseH2.Pers_Wallets_LeggiTabella().values(), Trans_EtherFi.SafeRegistrati());
            if (wallet.isEmpty()) {
                Messaggi.WarningMessage("Carta ether.fi - importazione annullata",
                        "In Gestione Wallet non c'&egrave; nessun conto <b>ether.fi Cash (OP)</b> gi&agrave; importato.<br>"
                        + "Aggiungilo prima da Gestione Wallet, scarica i suoi movimenti e poi rileggi il file.", this);
                return;
            }
            String walletEtherFi = wallet.get(0);
            if (wallet.size() > 1) {
                walletEtherFi = AppDialog.showComboBoxDialog(this, "Carta ether.fi", "Quale conto?",
                        "In Gestione Wallet ci sono " + wallet.size() + " conti ether.fi Cash e il file non dice di quale sia.",
                        "Conto:", wallet.toArray(new String[0]));
                if (walletEtherFi == null) {
                    return;
                }
            }

            //2. Le spese del file devono essere nell'archivio: se l'ultimo movimento scaricato e' precedente all'ultima
            //spesa conclusa si scarica prima (l'evento sulla catena e' al momento del pagamento)
            long finoA = EtherFi_SpeseCarta.UltimaSpesaConclusaMs(righe);
            long scaricatoFino = EtherFi_SpeseCarta.UltimoMovimentoMs(Principale.MappaCryptoWallet, walletEtherFi);
            if (scaricatoFino < finoA) {
                this.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                AppDialog.DialogResult scarica = AppDialog.builder(this)
                        .windowTitle("Carta ether.fi")
                        .bodyTitle("Movimenti non aggiornati")
                        .showTitleInBody(true)
                        .theme()
                        .type(AppDialog.DialogType.INFO)
                        .message("I movimenti del conto ether.fi Cash sono scaricati fino al <b>"
                                + (scaricatoFino == 0 ? "- (nessuno)" : FunzioniDate.ConvertiDatadaLongAlSecondo(scaricatoFino))
                                + "</b>, la ultima spesa conclusa del file &egrave; del <b>"
                                + FunzioniDate.ConvertiDatadaLongAlSecondo(finoA) + "</b>.")
                        .details("Prima di abbinare le spese scarico i nuovi movimenti dalla catena. Se rinunci l'importazione"
                                + " viene annullata.")
                        .action(AppDialog.DialogAction.builder("annulla", "Annulla importazione")
                                .role(AppDialog.ActionRole.SECONDARY).build())
                        .action(AppDialog.DialogAction.builder("scarica", "Scarica ora")
                                .role(AppDialog.ActionRole.PRIMARY).build())
                        .showDialog();
                if (scarica == null || !"scarica".equals(scarica.getActionId())) {
                    return;
                }
                GUI_GestioneWallets gestione = new GUI_GestioneWallets();
                gestione.setLocationRelativeTo(this);
                gestione.AggiornaWallets(java.util.List.of(walletEtherFi + ";"
                        + Trans_EtherFi.UltimoBloccoImportato(Principale.MappaCryptoWallet, walletEtherFi) + ";" + Trans_EtherFi.RETE));
                this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
            }

            //3. Anteprima: niente viene scritto prima della conferma
            EtherFi_SpeseCarta.Piano piano = EtherFi_SpeseCarta.Pianifica(righe, Principale.MappaCryptoWallet, walletEtherFi,
                    Prezzi::CambioUSDEUR);
            this.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
            if (piano.abbinamenti.isEmpty()) {
                Messaggi.InfoMessage("Carta ether.fi", "Nessuna spesa da correggere.",
                        EtherFi_SpeseCarta.RiepilogoHtml(piano, 15), this);
                return;
            }
            AppDialog.DialogResult conferma = AppDialog.builder(this)
                    .windowTitle("Carta ether.fi")
                    .bodyTitle("Spese della carta ether.fi")
                    .showTitleInBody(true)
                    .theme()
                    .type(AppDialog.DialogType.INFO)
                    .message("Movimenti che verranno corretti: <b>" + piano.abbinamenti.size() + "</b>.")
                    .details(EtherFi_SpeseCarta.RiepilogoHtml(piano, 15))
                    .detailsScrollable()
                    .action(AppDialog.DialogAction.builder("annulla", "Annulla")
                            .role(AppDialog.ActionRole.SECONDARY).build())
                    .action(AppDialog.DialogAction.builder("applica", "Applica")
                            .role(AppDialog.ActionRole.PRIMARY).build())
                    .showDialog();
            if (conferma == null || !"applica".equals(conferma.getActionId())) {
                return;
            }

            //4. Il file si conserva come documento di supporto e si collega a tutto il gruppo di ogni movimento corretto
            DocumentiFonte.Registrazione documento = DocumentiFonte.Registra(file, DocumentiFonte.TIPO_CSV, "ether.fi carta");
            int corretti = EtherFi_SpeseCarta.Applica(piano, documento.Id);
            if (corretti == 0 && documento.Nuovo) {
                DocumentiFonte.Annulla(documento.Id);
            }
            Principale.TabellaCryptodaAggiornare = true;
            Messaggi.SuccessMessage("Carta ether.fi", "Movimenti corretti: <b>" + corretti + "</b>.<br>"
                    + "Spread complessivo: <b>" + MiniPay_SpeseCarta.Segno(piano.totaleSalvato().subtract(piano.totaleReale()))
                    + " EUR (" + MiniPay_SpeseCarta.Segno(piano.spreadPercentuale()) + "%)</b>.<br><br>"
                    + "Il valore in euro dei movimenti &egrave; cambiato: le plusvalenze e le giacenze degli anni interessati"
                    + " vengono ricalcolate.<br>Premi <b>Salva</b> nella sezione 'Transazioni Crypto' per rendere permanenti"
                    + " le modifiche.", this);
            dispose();
        } catch (Exception ex) {
            LoggerGC.ScriviErrore(ex);
            Messaggi.WarningMessage("Carta ether.fi", "Errore durante l'importazione: " + ex.getMessage(), this);
        } finally {
            this.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
        }
    }

    /**
     * Gli estratti conto PDF della carta OKX ({@link OKX_SpeseCarta}): stesso percorso di {@link #ImportaSpeseCartaEtherFi}, con
     * il wallet della carta su X Layer individuato dallo scaricamento OKX e piu' estratti mensili insieme.
     */
    private void ImportaSpeseCartaOKX() {
        File[] files = ScegliFileDaImportare(true);
        if (files == null) {
            return;
        }
        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            java.util.List<OKX_SpeseCarta.Estratto> estratti = new java.util.ArrayList<>();
            for (int i = 0; i < files.length; i++) {
                try {
                    String testo = OKX_SpeseCarta.TestoDaPdf(java.nio.file.Files.readAllBytes(files[i].toPath()));
                    estratti.add(OKX_SpeseCarta.Leggi(testo, i));
                } catch (IllegalArgumentException ex) {
                    Messaggi.WarningMessage("Carta OKX", "Il file \"" + files[i].getName() + "\" non &egrave; un estratto conto"
                            + " della carta OKX:<br>" + ex.getMessage(), this);
                    return;
                } catch (java.io.IOException | RuntimeException ex) {
                    Messaggi.WarningMessage("Carta OKX", "Impossibile leggere il file \"" + files[i].getName() + "\":<br>"
                            + ex.getMessage(), this);
                    return;
                }
            }

            //1. Il wallet della carta lo individua lo scaricamento OKX via API (bill 325) e deve essere fra i wallet DeFi
            String wallet = DatabaseH2.Pers_Opzioni_Leggi(OKX_WalletCarta.OPZIONE_WALLET);
            if (wallet == null || wallet.isBlank()
                    || DatabaseH2.Pers_Wallets_LeggiTabella().get(wallet.trim() + "_" + Trans_XLayer.RETE) == null) {
                Messaggi.WarningMessage("Carta OKX - importazione annullata",
                        "Il wallet della carta OKX su X Layer non &egrave; ancora stato individuato.<br>"
                        + "Lo trova da solo lo scaricamento di OKX da Exchange API, alla prima ricarica della carta: scarica"
                        + " prima OKX e poi rileggi gli estratti.", this);
                return;
            }
            wallet = wallet.trim();

            //2. Le spese degli estratti devono essere nell'archivio: il regolamento sulla catena arriva fino a un giorno dopo
            java.time.LocalDate ultimo = OKX_SpeseCarta.UltimoGiorno(estratti);
            long finoA = ultimo.plusDays(1).atStartOfDay(java.time.ZoneId.of("Europe/Rome")).toInstant().toEpochMilli();
            long scaricatoFino = OKX_SpeseCarta.UltimoMovimentoMs(Principale.MappaCryptoWallet, wallet);
            if (scaricatoFino < finoA && System.currentTimeMillis() > scaricatoFino) {
                this.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                AppDialog.DialogResult scarica = AppDialog.builder(this)
                        .windowTitle("Carta OKX")
                        .bodyTitle("Movimenti forse non aggiornati")
                        .showTitleInBody(true)
                        .theme()
                        .type(AppDialog.DialogType.INFO)
                        .message("I movimenti del wallet della carta arrivano fino al <b>"
                                + (scaricatoFino == 0 ? "- (nessuno)" : FunzioniDate.ConvertiDatadaLongAlSecondo(scaricatoFino))
                                + "</b>, gli estratti fino al <b>" + ultimo.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                                + "</b>.")
                        .details("Le spese vengono regolate sulla catena anche un giorno dopo: prima di abbinarle posso scaricare i"
                                + " nuovi movimenti del wallet della carta.")
                        .action(AppDialog.DialogAction.builder("annulla", "Annulla importazione")
                                .role(AppDialog.ActionRole.SECONDARY).build())
                        .action(AppDialog.DialogAction.builder("prosegui", "Prosegui senza scaricare")
                                .role(AppDialog.ActionRole.SECONDARY).build())
                        .action(AppDialog.DialogAction.builder("scarica", "Scarica ora")
                                .role(AppDialog.ActionRole.PRIMARY).build())
                        .showDialog();
                if (scarica == null || "annulla".equals(scarica.getActionId())) {
                    return;
                }
                if ("scarica".equals(scarica.getActionId())) {
                    final Trans_XLayer.EsitoCarta[] esito = {null};
                    Download progress = new Download();
                    progress.setIndeterminate(true);
                    progress.SetLabel("Aggiornamento del wallet della carta OKX su X Layer");
                    progress.setLocationRelativeTo(this);
                    progress.EseguiBloccante(() -> esito[0] = Trans_XLayer.AggiornaWalletCarta(() -> progress.FineThread,
                            progress::SetMessaggioAvanzamento), "Aggiornamento del wallet della carta OKX", this);
                    if (esito[0] != null && !esito[0].completo()) {
                        Messaggi.WarningMessage("Carta OKX", "Aggiornamento del wallet della carta non completato: abbino con i"
                                + " movimenti gi&agrave; presenti.", this);
                    }
                }
                this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
            }

            //3. Anteprima: niente viene scritto prima della conferma
            OKX_SpeseCarta.Piano piano = OKX_SpeseCarta.Pianifica(estratti, Principale.MappaCryptoWallet, wallet);
            this.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
            if (piano.abbinamenti.isEmpty()) {
                Messaggi.InfoMessage("Carta OKX", "Nessuna spesa da correggere.", OKX_SpeseCarta.RiepilogoHtml(piano, 15), this);
                return;
            }
            AppDialog.DialogResult conferma = AppDialog.builder(this)
                    .windowTitle("Carta OKX")
                    .bodyTitle("Spese della carta OKX")
                    .showTitleInBody(true)
                    .theme()
                    .type(AppDialog.DialogType.INFO)
                    .message("Spese abbinate: <b>" + piano.abbinamenti.size() + "</b>, movimenti che verranno corretti: <b>"
                            + piano.movimentiCorretti() + "</b>.")
                    .details(OKX_SpeseCarta.RiepilogoHtml(piano, 15))
                    .detailsScrollable()
                    .action(AppDialog.DialogAction.builder("annulla", "Annulla")
                            .role(AppDialog.ActionRole.SECONDARY).build())
                    .action(AppDialog.DialogAction.builder("applica", "Applica")
                            .role(AppDialog.ActionRole.PRIMARY).build())
                    .showDialog();
            if (conferma == null || !"applica".equals(conferma.getActionId())) {
                return;
            }

            //4. Ogni estratto si conserva come documento di supporto e si collega alle gambe delle sue spese
            int[] idDocumenti = new int[files.length];
            boolean[] nuovi = new boolean[files.length];
            for (int i = 0; i < files.length; i++) {
                DocumentiFonte.Registrazione documento = DocumentiFonte.Registra(files[i], DocumentiFonte.TIPO_PDF, "OKX carta");
                idDocumenti[i] = documento.Id;
                nuovi[i] = documento.Nuovo;
            }
            int corretti = OKX_SpeseCarta.Applica(piano, idDocumenti);
            java.util.Set<Integer> usati = new java.util.HashSet<>();
            for (OKX_SpeseCarta.Abbinamento a : piano.abbinamenti) usati.add(a.pagamento.file());
            for (int i = 0; i < files.length; i++) {
                if (nuovi[i] && idDocumenti[i] > 0 && !usati.contains(i)) DocumentiFonte.Annulla(idDocumenti[i]);
            }
            Principale.TabellaCryptodaAggiornare = true;
            Messaggi.SuccessMessage("Carta OKX", "Movimenti corretti: <b>" + corretti + "</b>.<br>"
                    + "Spread complessivo: <b>" + MiniPay_SpeseCarta.Segno(piano.totaleSalvato().subtract(piano.totaleReale()))
                    + " EUR (" + MiniPay_SpeseCarta.Segno(piano.spreadPercentuale()) + "%)</b>.<br><br>"
                    + "Il valore in euro dei movimenti &egrave; cambiato: le plusvalenze e le giacenze degli anni interessati"
                    + " vengono ricalcolate.<br>Premi <b>Salva</b> nella sezione 'Transazioni Crypto' per rendere permanenti"
                    + " le modifiche.", this);
            dispose();
        } catch (Exception ex) {
            LoggerGC.ScriviErrore(ex);
            Messaggi.WarningMessage("Carta OKX", "Errore durante l'importazione: " + ex.getMessage(), this);
        } finally {
            this.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
        }
    }

    /**
     * L'avviso mostrato prima di scegliere i file Auto-Invest: cosa cambia nei movimenti importati, cosa il programma aggiunge
     * con le quantità del file e cosa ricostruisce da sé (il verso e gli abbinamenti dei ribilanciamenti). La risposta va nel log
     * come ogni {@link AppDialog}.
     *
     * @return {@code true} per proseguire con la scelta dei file
     */
    private boolean AvvisoAutoInvest() {
        AppDialog.DialogResult r = AppDialog.builder(this)
                .windowTitle("Piani Auto-Invest di Binance")
                .bodyTitle("Come vengono usati i file Auto-Invest")
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.INFO)
                .message("I file Subscription, Rebalancing e Redemption completano i movimenti già importati dal file delle transazioni.\n"
                        + "Le righe importate cambiano solo nella classificazione, quantità e valori restano quelli del file.\n"
                        + "Il resto viene scritto subito su un sotto-wallet Auto-Invest dello stesso exchange, senza una conferma "
                        + "riga per riga, e alla fine il resoconto conta quello che è stato scritto.")
                .detailsScrollable()
                .details("Acquisti dei piani.\n"
                        + "Ogni acquisto del file Subscription diventa uno scambio sul sotto-wallet, con le quantità del file.\n"
                        + "Per esempio un piano BTC ed ETH da 100 USDT diventa il trasferimento dei 100 USDT sul sotto-wallet, "
                        + "uno scambio da 60 USDT in BTC e uno da 40 USDT in ETH, e il ritorno di BTC ed ETH sullo Spot.\n\n"
                        + "Piani pagati da Flexible Savings prima di metà 2023.\n"
                        + "Il file delle transazioni non registra il prelievo da Flexible Savings, c'è solo l'entrata delle monete comprate.\n"
                        + "Il programma aggiunge quel prelievo, con l'importo del file Subscription e il valore delle monete ricevute.\n\n"
                        + "Ribilanciamenti dei piani legati a un indice.\n"
                        + "Il file Rebalancing dà le quantità ma non dice quali monete sono state vendute e quali comprate.\n"
                        + "Per un piano già riscattato il verso è l'unico che riporta tutte le monete a zero, per un piano ancora "
                        + "aperto il programma lo stima dai prezzi di mercato.\n"
                        + "Le monete vendute si dividono fra quelle comprate in proporzione al valore: gli scambi fra cripto dei "
                        + "ribilanciamenti sono quindi ricostruiti dal programma, il file non li mostra.\n\n"
                        + "I tre file vanno scelti insieme: il verso dei ribilanciamenti si ricava da tutti.\n"
                        + "Annullando la classificazione di un movimento si toglie l'intera esecuzione, il ribilanciamento o il "
                        + "riscatto di cui fa parte, e i movimenti importati tornano com'erano.")
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("continua", "Scegli i file").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        return r != null && r.isAction("continua");
    }

    /**
     * Abbina i piani Auto-Invest ({@link Binance_AutoInvest}) in background: gli acquisti dei piani indice pagati in
     * stablecoin e i ribilanciamenti vanno prezzati, anche in rete. Alla fine il resoconto, come per il Dual Investment.
     */
    private void AbbinaAutoInvest(File[] files) {
        java.awt.Window c = this;
        Download progressb = new Download();
        progressb.MostraProgressAttesa("Piani Auto-Invest", "Abbinamento in corso...");
        Bottone_SelezionaFile.setEnabled(false);
        Bottone_Annulla.setEnabled(false);
        Bottone_ProvaConfigurazione.setEnabled(false);
        Bottone_Community.setEnabled(false);
        Thread thread = new Thread(() -> {
            Binance_AutoInvest.Esito esito = null;
            Exception errore = null;
            //Ogni file riconosciuto si conserva fra i documenti di origine: il Rebalancing e' l'origine dei ribilanciamenti,
            //Subscription e Redemption si collegano come supporto ai movimenti che spiegano, nati dal CSV principale
            java.util.Map<File, DocumentiFonte.Registrazione> registrazioni = new java.util.LinkedHashMap<>();
            java.util.Map<File, Integer> documenti = new java.util.HashMap<>();
            java.util.Map<Integer, Integer> primaDellAbbinamento = new java.util.HashMap<>();
            //Con la linea assente i prezzi verrebbero scritti a zero: si aspetta e, se non torna, ci si ferma
            AttesaConnessione.Apri(progressb);
            try {
                c.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
                //Niente derivati qui: senza azzerarle il resoconto ripeterebbe l'avviso di un import precedente
                Importazioni.CausaliDerivatiSegnalate.clear();
                for (File f : files) {
                    Binance_AutoInvest.TipoFile tipo = Binance_AutoInvest.RiconosciFile(f);
                    if (tipo != Binance_AutoInvest.TipoFile.SUBSCRIPTION && tipo != Binance_AutoInvest.TipoFile.REBALANCING
                            && tipo != Binance_AutoInvest.TipoFile.REDEMPTION) continue;
                    DocumentiFonte.Registrazione r = DocumentiFonte.Registra(f, DocumentiFonte.TIPO_CSV,
                            "Binance Auto-Invest " + tipo.nome);
                    if (r.Id <= 0) continue;
                    registrazioni.put(f, r);
                    documenti.put(f, r.Id);
                }
                primaDellAbbinamento.putAll(MovimentiPerDocumento(documenti.values()));
                esito = Binance_AutoInvest.Abbina(documenti, files);
                if (esito.Creati() > 0 || esito.scambiDifferitiSostituiti > 0 || esito.documentiCompletati > 0
                        || esito.collegati > 0) {
                    Principale.TabellaCryptodaAggiornare = true;
                }
            } catch (Exception ex) {
                LoggerGC.ScriviErrore(ex);
                errore = ex;
            } finally {
                //Un documento nuovo resta se l'abbinamento e' arrivato in fondo, anche senza movimenti suoi; se e'
                //fallito si toglie, come fa ChiudiRegistrazione per un import che non ha aggiunto nulla, salvo che
                //qualche ribilanciamento creato prima dell'errore vi punti gia'
                java.util.Map<Integer, Integer> dopo = MovimentiPerDocumento(documenti.values());
                for (DocumentiFonte.Registrazione r : registrazioni.values()) {
                    if (errore != null && r.Nuovo && dopo.getOrDefault(r.Id, 0) == 0) {
                        DocumentiFonte.Annulla(r.Id);
                        continue;
                    }
                    DocumentiFonte.AggiornaMovimenti(r.Id,
                            dopo.getOrDefault(r.Id, 0) - primaDellAbbinamento.getOrDefault(r.Id, 0));
                }
                AttesaConnessione.Chiudi();
                c.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                Bottone_SelezionaFile.setEnabled(true);
                Bottone_Annulla.setEnabled(true);
                Bottone_ProvaConfigurazione.setEnabled(true);
                Bottone_Community.setEnabled(true);
            }
            final Binance_AutoInvest.Esito esitoF = esito;
            final Exception erroreF = errore;
            //La chiusura passa dall'EDT: se il lavoro finisce prima che la finestra modale compaia, questo gira
            //dentro il suo ciclo di eventi e la chiude, invece di lasciarla aperta per sempre
            SwingUtilities.invokeLater(() -> {
                progressb.ChiudiFineLavoro();
                if (erroreF != null) {
                    Messaggi.WarningMessage("Piani Auto-Invest", "Errore durante la lettura dei file: " + erroreF.getMessage(), c);
                    return;
                }
                Importazioni_Resoconto res = new Importazioni_Resoconto();
                res.ImpostaValoriAutoInvest(esitoF);
                res.setLocationRelativeTo(c);
                res.setVisible(true);
                //Uno scambio differito automatico rifatto cambia una permuta in un anno che può essere già dichiarato
                if (!esitoF.riparazioni.isEmpty()) {
                    Messaggi.InfoMessage("Scambi differiti rifatti", "Scambi differiti automatici che univano movimenti di "
                            + "esecuzioni diverse, annullati e rifatti dal file: <b>" + esitoF.riparazioni.size() + "</b>.<br>"
                            + "Possono cambiare le plusvalenze di quegli anni e i costi delle cessioni successive, anche in "
                            + "anni già dichiarati:<br>" + String.join("<br>", esitoF.riparazioni) + "<br><br>"
                            + "Premi <b>Salva</b> nella sezione 'Transazioni Crypto' per rendere permanenti le modifiche.", c);
                }
                dispose();
            });
        });
        progressb.SetThread(thread);
        thread.start();
        progressb.setLocationRelativeTo(this);
        progressb.setVisible(true);
    }

    /**
     * Somma gli esiti di piu' file importati di seguito per mostrarne un solo resoconto.
     * <p>Ogni import chiama {@link Importazioni#AzzeraContatori()}, che oltre ai contatori azzera anche le
     * causali derivati segnalate e i giroconti FIAT abbinati: qui si raccolgono file per file e si rimettono
     * al loro posto prima di aprire il resoconto, che li legge da li'. Con un file solo il resoconto e'
     * identico a quello di prima della selezione multipla.
     */
    private static final class RiepilogoImport {
        private final Importazioni.Esito esito = new Importazioni.Esito();
        private final java.util.Set<String> derivati = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        private int giroconti = 0;
        private int poolNonRicostruiti = 0;
        private final java.util.List<String> scambiDifferiti = new java.util.ArrayList<>();
        private final java.util.List<String> girocontiAutomatici = new java.util.ArrayList<>();
        private int numeroFile = 0;
        /** L'ultimo file e' stato interrotto dall'utente: i successivi non vanno importati. */
        boolean interrotto = false;

        /** Raccoglie l'esito dell'import appena finito, letto dai contatori statici. */
        void aggiungi(File file) {
            esito.Somma(Importazioni.Esito.daiContatori(file.getName()));
            derivati.addAll(Importazioni.CausaliDerivatiSegnalate);
            giroconti += GirocontiFiat.AbbinatiImportazione;
            //Ogni passata conta i ritiri di tutto l'archivio dell'exchange: vale la più recente con delle pool
            if (PoolInterne.NonRicostruitiImportazione > 0) poolNonRicostruiti = PoolInterne.NonRicostruitiImportazione;
            synchronized (Importazioni.ScambiDifferitiAutomatici) {
                scambiDifferiti.addAll(Importazioni.ScambiDifferitiAutomatici);
            }
            synchronized (Principale_GirocontiAutomatici.Abbinati) {
                girocontiAutomatici.addAll(Principale_GirocontiAutomatici.Abbinati);
            }
            interrotto = DocumentiFonte.UltimoImportInterrotto;
            numeroFile++;
        }

        /** Mostra il resoconto (modale) di tutti i file importati. */
        void mostra(Component c) {
            if (numeroFile == 0) {
                return;
            }
            Importazioni.CausaliDerivatiSegnalate.clear();
            Importazioni.CausaliDerivatiSegnalate.addAll(derivati);
            GirocontiFiat.AbbinatiImportazione = giroconti;
            if (poolNonRicostruiti > 0) PoolInterne.NonRicostruitiImportazione = poolNonRicostruiti;
            Importazioni.ScambiDifferitiAutomatici.clear();
            Importazioni.ScambiDifferitiAutomatici.addAll(scambiDifferiti);
            Principale_GirocontiAutomatici.Abbinati.clear();
            Principale_GirocontiAutomatici.Abbinati.addAll(girocontiAutomatici);
            DocumentiFonte.UltimoImportInterrotto = interrotto;
            Importazioni_Resoconto res = new Importazioni_Resoconto();
            if (numeroFile == 1) {
                res.ImpostaValori(Importazioni.Transazioni, Importazioni.TransazioniAggiunte, Importazioni.TrasazioniScartate,
                        Importazioni.TrasazioniSconosciute, Importazioni.Sconosciuti());
            } else {
                //Somma() concatena le origini ("a.csv + b.csv + ..."): per il titolo basta il tipo di import
                //e il numero di file, i nomi restano come intestazioni nell'elenco dei movimenti sconosciuti
                String descrizione = DocumentiFonte.UltimaDescrizioneImport == null ? "" : DocumentiFonte.UltimaDescrizioneImport;
                esito.Origine = (descrizione.isBlank() ? "" : descrizione + " ") + "(" + numeroFile + " file)";
                res.ImpostaValori(esito);
            }
            res.setLocationRelativeTo(c);
            res.setVisible(true);
        }
    }

    private void Bottone_SelezionaFileActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_SelezionaFileActionPerformed

        // boolean selezioneok[]=new boolean[]{false};
        //this.setCursor(Cursor.WAIT_CURSOR);
final VoceImport voce = voceSelezionata();

if (voce == null) {
    return;
}

if (voce.isJson()) {

    final String percorsoJson = voce.fileJson.getAbsolutePath();

    if (!voce.fileJson.exists()) {
        Dialoghi.showMessageDialog(
                this,
                "Configurazione JSON non trovata.",
                "Attenzione",
                JOptionPane.WARNING_MESSAGE
        );
        this.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
        return;
    }

    final String[] nomeExchangeFinale = new String[1];
    final String[] fusoFinale = new String[]{""};

    try {
        ImportazioneGenerica.ConfigurazioneImport cfg =
                ImportazioneGenerica.ConfigurazioneImport.carica(percorsoJson);

        String nomeExchangeDaJson = (cfg.nomeExchange != null)
                ? cfg.nomeExchange.trim()
                : "";

        fusoFinale[0] = cfg.fuso != null ? cfg.fuso.trim() : "";

        // Se il nome exchange è già nel JSON uso quello
        if (!nomeExchangeDaJson.isBlank()) {
            nomeExchangeFinale[0] = nomeExchangeDaJson;
        } else {
            // Altrimenti lo chiedo dalla combo
            nomeExchangeFinale[0] = ComboBox_Exchanges.getSelectedItem().toString().trim();

            if (nomeExchangeFinale[0].equalsIgnoreCase("----------")
                    || nomeExchangeFinale[0].isBlank()) {
                Dialoghi.showMessageDialog(
                        this,
                        "Selezionare un Exchange/Wallet prima di procedere.",
                        "Attenzione",
                        JOptionPane.WARNING_MESSAGE
                );
                this.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                return;
            }

            // Gestione nome personalizzato
            if (nomeExchangeFinale[0].equalsIgnoreCase("Nome Personalizzato")) {
                nomeExchangeFinale[0] = Dialoghi.showInputDialog(
                        this,
                        "Inserisci il nome personalizzato",
                        "Nome Exchange",
                        JOptionPane.PLAIN_MESSAGE
                );

                if (nomeExchangeFinale[0] == null || nomeExchangeFinale[0].isBlank()) {
                    this.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                    return;
                }
            }
        }

    } catch (Exception ex) {
        LoggerGC.ScriviErrore(ex);
        Dialoghi.showMessageDialog(
                this,
                "Errore nella lettura della configurazione JSON.",
                "Errore",
                JOptionPane.ERROR_MESSAGE
        );
        this.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
        return;
    }

    //Selezione multipla: si possono importare in una volta sola piu' file dello stesso formato
    File[] files = ScegliFileDaImportare(true);
    if (files == null) {
        return;
    }

    // Risolvo il fuso orario file per file, se non specificato nel JSON
    boolean PrioritaNomeFile=false;
    //Se c'e il ? affianco al fuso allora do priorità al fuso sul file invece che quello scritto
    if (fusoFinale[0].contains("?")){
        PrioritaNomeFile=true;
        fusoFinale[0]=fusoFinale[0].replace("?", "");
    }
    //Il fuso si legge dal nome di ciascun file; se non c'e' ne' li' ne' nella configurazione si chiede una
    //volta sola e vale per tutti i file che ne sono privi
    final String[] fusoPerFile = new String[files.length];
    String fusoScelto = null;
    for (int i = 0; i < files.length; i++) {
        String fusoFile = ImportazioneGenerica.estraiTZdaNomeFile(files[i].getName());
        boolean fusoNelNome = fusoFile != null && !fusoFile.isBlank();
        if (PrioritaNomeFile && fusoNelNome) {
            fusoPerFile[i] = fusoFile;
        } else if (!fusoFinale[0].isBlank()) {
            fusoPerFile[i] = fusoFinale[0];
        } else if (fusoNelNome) {
            fusoPerFile[i] = fusoFile;
        } else {
            if (fusoScelto == null) {
                fusoScelto = AppDialog.showComboBoxDialog(
                        this,
                        "Fuso orario non specificato",
                        "Seleziona il fuso orario",
                        "Il fuso orario non è specificato nella configurazione né nel nome del file.\n\n"
                        + "Selezionare il fuso orario corretto per i dati da importare:",
                        "Fuso orario:",
                        "UTC", "UTC+1", "UTC+2", "CET", "Europe/Rome"
                );
                if (fusoScelto == null) {
                    this.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                    return;
                }
            }
            fusoPerFile[i] = fusoScelto;
        }
    }

    final boolean SovrascriEsistenti = this.CheckBox_Sovrascrivi.isSelected();
    final java.util.List<File> elenco = java.util.Arrays.asList(files);

    ImportaFileInSequenza(files, false, (file, progressb) -> {
        String FileDaImportare = file.getAbsolutePath();
        String fuso = fusoPerFile[elenco.indexOf(file)];
        return DocumentiFonte.EseguiImportDaFile(
                file, DocumentiFonte.TIPO_CSV, new File(percorsoJson).getName(), progressb,
                () -> ImportazioneGenerica.importa(
                        FileDaImportare,
                        percorsoJson,
                        SovrascriEsistenti,
                        progressb,
                        nomeExchangeFinale[0],
                        fuso
                ));
    });
}
        
        else if (voce.isNativo(NAT_BINANCE_DUAL_INVESTMENT)) {
            this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
            //Un file solo: non e' un'importazione ma l'abbinamento dei contratti di un file di dettaglio,
            //con un resoconto suo (ImpostaValoriDualInvestment) che non si somma su piu' file
            File[] files = ScegliFileDaImportare(false);
            if (files != null) {
                String FileDaImportare = files[0].getAbsolutePath();
                //Il file si conserva fra i documenti di origine come quelli Auto-Invest e si collega come documento di
                //supporto ai contratti abbinati: i movimenti restano nati dal CSV principale
                DocumentiFonte.Registrazione documento = DocumentiFonte.Registra(files[0], DocumentiFonte.TIPO_CSV,
                        "Binance Dual Investment");
                boolean letto = false;
                try {
                    Binance_DualInvestment.Esito esito = Binance_DualInvestment.Abbina(new File(FileDaImportare), documento.Id);
                    //Un file senza contratti non e' un file Dual Investment: non resta fra i documenti
                    letto = esito.contrattiTotali > 0;
                    //Anche i contratti gia' abbinati a cui si e' scritto il gruppo: Funzioni_AggiornaTutto rende salvabile
                    if (esito.abbinati > 0 || esito.aggiornati > 0 || esito.collegati > 0) {
                        Principale.TabellaCryptodaAggiornare = true;
                    }
                    Importazioni_Resoconto res = new Importazioni_Resoconto();
                    this.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                    res.ImpostaValoriDualInvestment(esito);
                    res.setLocationRelativeTo(this);
                    res.setVisible(true);
                    //Contratti già abbinati sistemati da questo passaggio: non sono errori, ma la riparazione
                    //aggiunge una permuta in un anno che può essere già stato dichiarato, e va detto
                    if (esito.migrati > 0 || esito.riparati > 0) {
                        StringBuilder testo = new StringBuilder();
                        if (esito.migrati > 0) {
                            testo.append("Contratti nella stessa moneta portati alla forma attuale: <b>").append(esito.migrati)
                                    .append("</b>.<br>La reward ora sta sul sotto-wallet Dual Savings e il Settlement ")
                                    .append("riporta l'intero importo liquidato. Nessun calcolo cambia.<br><br>");
                        }
                        if (esito.riparati > 0) {
                            testo.append("Scambi differiti ricostruiti: <b>").append(esito.riparati).append("</b>.<br>")
                                    .append("Erano stati sovrascritti da un altro contratto liquidato nello stesso secondo. ")
                                    .append("Ogni ricostruzione aggiunge una permuta nell'anno indicato e toglie dal ")
                                    .append("sotto-wallet Dual Savings un saldo che non esisteva. Possono quindi cambiare ")
                                    .append("le plusvalenze di quell'anno, i costi delle cessioni successive e le giacenze ")
                                    .append("di fine anno (quadro W/RW) da quell'anno in poi, anche in anni già dichiarati:<br>")
                                    .append(String.join("<br>", esito.riparazioni)).append("<br><br>");
                        }
                        testo.append("Premi <b>Salva</b> nella sezione 'Transazioni Crypto' per rendere permanenti le modifiche.");
                        Messaggi.InfoMessage("Contratti Dual Investment aggiornati", testo.toString(), this);
                    }
                } catch (Exception ex) {
                    LoggerGC.ScriviErrore(ex);
                    Messaggi.WarningMessage("Abbinamento Dual Investment",
                            "Errore durante la lettura del file: " + ex.getMessage(), this);
                } finally {
                    //Come per l'Auto-Invest: un errore a meta' puo' aver gia' collegato dei contratti, e il documento resta
                    if (!letto && documento.Nuovo && MovimentiPerDocumento(java.util.List.of(documento.Id)).isEmpty()) {
                        DocumentiFonte.Annulla(documento.Id);
                    }
                }
                dispose();
            }
            this.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
        }

        else if (voce.isNativo(NAT_BINANCE_AUTO_INVEST)) {
            //Come il Dual Investment: completa i movimenti gia' importati dal CSV principale, con un resoconto suo.
            //I file Subscription, Rebalancing e Redemption vanno scelti insieme: il verso dei ribilanciamenti si
            //ricava da tutti e tre
            //Prima della scelta dei file, ogni volta: cosa il programma scrive da solo e cosa ricostruisce (decisione dell'utente
            //del 12/12/2026, niente conferma riga per riga ma un avviso che spiega il funzionamento)
            File[] files = AvvisoAutoInvest() ? ScegliFileAutoInvest() : null;
            if (files != null) {
                AbbinaAutoInvest(files);
            }
        }

        else if (voce.isNativo(NAT_MINIPAY_CARTA)) {
            ImportaSpeseCartaMiniPay();
        }

        else if (voce.isNativo(NAT_ETHERFI_CARTA)) {
            ImportaSpeseCartaEtherFi();
        }

        else if (voce.isNativo(NAT_OKX_CARTA)) {
            ImportaSpeseCartaOKX();
        }

        else if (voce.isNativo(NAT_BYBIT_DEPOSITI_PRELIEVI) || voce.isNativo(NAT_BYBIT_EU_DEPOSITI_PRELIEVI)) {
            //Come il Dual Investment: non crea movimenti, completa quelli gia' importati, con un
            //resoconto suo. Piu' file insieme (uno per anno) danno un solo resoconto.
            File[] files = ScegliFileDaImportare(true);
            if (files != null) {
                this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
                try {
                    //Niente derivati qui: senza azzerarle il resoconto ripeterebbe l'avviso di un import precedente
                    Importazioni.CausaliDerivatiSegnalate.clear();
                    Bybit_DepositiPrelievi.Esito esito = Bybit_DepositiPrelievi.Arricchisci(files,
                            voce.isNativo(NAT_BYBIT_EU_DEPOSITI_PRELIEVI)
                                    ? Bybit_DepositiPrelievi.EXCHANGE_EU : Bybit_DepositiPrelievi.EXCHANGE);
                    if (esito.arricchiti > 0) {
                        Principale.TabellaCryptodaAggiornare = true;
                    }
                    Importazioni_Resoconto res = new Importazioni_Resoconto();
                    this.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                    res.ImpostaValoriBybitDepositiPrelievi(esito);
                    res.setLocationRelativeTo(this);
                    res.setVisible(true);
                } catch (Exception ex) {
                    LoggerGC.ScriviErrore(ex);
                    Messaggi.WarningMessage("Depositi e prelievi Bybit",
                            "Errore durante la lettura del file: " + ex.getMessage(), this);
                }
                dispose();
            }
            this.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
        }

        else if (voce.isNativo(NAT_CDC_APP)) {
            File[] files = ScegliFileDaImportare(true);
            if (files != null) {
                //Controllo preventivo: Fiat Wallet e carta hanno la stessa intestazione dell'App, e caricati
                //qui finiscono tutti fra le causali sconosciute
                files = FileCDCDaImportare(files, CDC_FiatECardWallet.TipoFileCDC.APP);
            }
            if (files != null) {
                boolean SovrascriEsistenti = this.CheckBox_Sovrascrivi.isSelected();
                ImportaFileInSequenza(files, false, (file, progressb) -> DocumentiFonte.EseguiImportDaFile(
                        file, DocumentiFonte.TIPO_CSV, "Crypto.com App CSV", progressb,
                        () -> Importazioni.Ex_CDCAPP_Importa(file.getAbsolutePath(), SovrascriEsistenti, progressb)));
            }
        } else if (voce.isNativo(NAT_CDC_FIAT_WALLET) || voce.isNativo(NAT_CDC_CARTA)) {
            //Non sono movimenti: vanno negli stessi file dei pulsanti della scheda Crypto.com
            boolean fiatWallet = voce.isNativo(NAT_CDC_FIAT_WALLET);
            File[] files = ScegliFileDaImportare(true);
            if (files != null) {
                files = FileCDCDaImportare(files, fiatWallet
                        ? CDC_FiatECardWallet.TipoFileCDC.FIAT_WALLET : CDC_FiatECardWallet.TipoFileCDC.CARD_WALLET);
            }
            if (files != null) {
                CaricaFiatWalletOCartaCDC(files, fiatWallet);
            }
        } else if (voce.isNativo(NAT_CDC_EXCHANGE)) {
            File[] files = ScegliFileDaImportare(true);
            if (files != null) {
                Component c = this;
                boolean SovrascriEsistenti = CheckBox_Sovrascrivi.isSelected();
                //in questo caso siccome cointracking sbaglia molto spesso i prezzi delle shitcoin imposto il prezzo a zero
                //su tutti gli scambi nel caso in cui binance non abbia i prezi corretti
                final boolean PrezzoZeroF = ComboBox_TipoImport.getSelectedItem().toString().trim().equalsIgnoreCase("Transazioni Blockchain");
                ImportaFileInSequenza(files, true, (file, progressb) -> DocumentiFonte.EseguiImportDaFile(
                        file, DocumentiFonte.TIPO_CSV, "Crypto.com Exchange CSV", progressb,
                        () -> Importazioni.Ex_CryptoComExchange_Importa(file.getAbsolutePath(), SovrascriEsistenti, c, PrezzoZeroF, progressb)));
            }
            this.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
        } else if (voce.isNativo(NAT_COINTRACKING)) {

            if (ComboBox_TipoImport.getSelectedItem().toString().trim().equalsIgnoreCase("Transazioni Blockchain")) {
                NomeWallet = Text_NomeWallet.getText().trim() + " " + ComboBox_Exchanges.getSelectedItem().toString().trim().substring(ComboBox_Exchanges.getSelectedItem().toString().indexOf("("), ComboBox_Exchanges.getSelectedItem().toString().indexOf(")") + 1);

            } else {
                NomeWallet = ComboBox_Exchanges.getSelectedItem().toString().trim();
            }
            if (NomeWallet.equalsIgnoreCase("*Nome Personalizzato*")) {
                NomeWallet = "";
                Object[] options = Principale.Mappa_Wallet.keySet().toArray();
                JLabel label = new JLabel("<html>Indica o scegli il Nome che vuoi dare al Wallet<br>"
                        + "</html>");
                JComboBox<Object> comboBox = new JComboBox<>(options);
                comboBox.insertItemAt("", 0);
                comboBox.setSelectedIndex(0);
                comboBox.setEditable(true);

                Object[] message = {
                    label,
                    comboBox
                };

                int result = Dialoghi.showConfirmDialog(
                        this,
                        message,
                        "Scegli il nome del Wallet",
                        JOptionPane.OK_CANCEL_OPTION
                );
                if (result == JOptionPane.OK_OPTION) {
                    if (comboBox.getSelectedItem() != null) {
                        NomeWallet = comboBox.getSelectedItem().toString();
                    }

                }
            }

            //Se alla fine non ho un nome valido torno alla schermata principale
            if (NomeWallet == null || NomeWallet.isBlank()) {
                return;
            }

            File[] files = ScegliFileDaImportare(true);
            if (files == null) {
                return;
            }
            Component c = this;
            boolean SovrascriEsistenti = CheckBox_Sovrascrivi.isSelected();
            //in questo caso siccome cointracking sbaglia molto spesso i prezzi delle shitcoin imposto il prezzo a zero
            //su tutti gli scambi nel caso in cui binance non abbia i prezi corretti
            final boolean PrezzoZeroF = ComboBox_TipoImport.getSelectedItem().toString().trim().equalsIgnoreCase("Transazioni Blockchain");
            final String NomeWalletF = NomeWallet;
            ImportaFileInSequenza(files, false, (file, progressb) -> DocumentiFonte.EseguiImportDaFile(
                    file, DocumentiFonte.TIPO_CSV, "CoinTracking CSV", progressb,
                    () -> Importazioni.Ex_CoinTracking_Importa(file.getAbsolutePath(), SovrascriEsistenti, NomeWalletF, c, PrezzoZeroF, progressb)));
            /* else {

                //QUA Devo gestire il joptionpane che mi avvisa di scegliere un exchange dalla lista
                //Poi devo anche gestire la corretta importazione del nome dell'exchange
                Dialoghi.showInternalConfirmDialog(null, "Attenzione, non è stata fatta nessuna scelta dal menù a tendina",
                            "Attenzione",JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE,null);
                
                

            }*/

        } else if (voce.isNativo(NAT_TATAX_OLD)) {

            if (ComboBox_TipoImport.getSelectedItem().toString().trim().equalsIgnoreCase("Transazioni Blockchain")) {
                NomeWallet = Text_NomeWallet.getText().trim() + " " + ComboBox_Exchanges.getSelectedItem().toString().trim().substring(ComboBox_Exchanges.getSelectedItem().toString().indexOf("("), ComboBox_Exchanges.getSelectedItem().toString().indexOf(")") + 1);

            } else {
                NomeWallet = ComboBox_Exchanges.getSelectedItem().toString().trim();
            }
            if (NomeWallet.equalsIgnoreCase("*Nome Personalizzato*")) {
                NomeWallet = "";
                Object[] options = Principale.Mappa_Wallet.keySet().toArray();
                JLabel label = new JLabel("<html>Indica o scegli il Nome che vuoi dare al Wallet<br>"
                        + "</html>");
                JComboBox<Object> comboBox = new JComboBox<>(options);
                comboBox.insertItemAt("", 0);
                comboBox.setSelectedIndex(0);
                comboBox.setEditable(true);

                Object[] message = {
                    label,
                    comboBox
                };

                int result = Dialoghi.showConfirmDialog(
                        this,
                        message,
                        "Scegli il nome del Wallet",
                        JOptionPane.OK_CANCEL_OPTION
                );
                if (result == JOptionPane.OK_OPTION) {
                    if (comboBox.getSelectedItem() != null) {
                        NomeWallet = comboBox.getSelectedItem().toString();
                    }

                }
            }

            //Se alla fine non ho un nome valido torno alla schermata principale
            if (NomeWallet == null || NomeWallet.isBlank()) {
                return;
            }

            File[] files = ScegliFileDaImportare(true);
            if (files == null) {
                return;
            }
            Component c = this;
            boolean SovrascriEsistenti = CheckBox_Sovrascrivi.isSelected();
            //in questo caso siccome cointracking sbaglia molto spesso i prezzi delle shitcoin imposto il prezzo a zero
            //su tutti gli scambi nel caso in cui binance non abbia i prezi corretti
            final boolean PrezzoZeroF = ComboBox_TipoImport.getSelectedItem().toString().trim().equalsIgnoreCase("Transazioni Blockchain");
            final String NomeWalletF = NomeWallet;
            ImportaFileInSequenza(files, true, (file, progressb) -> DocumentiFonte.EseguiImportDaFile(
                    file, DocumentiFonte.TIPO_CSV, "Tatax CSV", progressb,
                    () -> Importazioni.Ex_Tatax_Importa(file.getAbsolutePath(), SovrascriEsistenti, NomeWalletF, c, PrezzoZeroF, progressb)));
            /* else {

                //QUA Devo gestire il joptionpane che mi avvisa di scegliere un exchange dalla lista
                //Poi devo anche gestire la corretta importazione del nome dell'exchange
                Dialoghi.showInternalConfirmDialog(null, "Attenzione, non è stata fatta nessuna scelta dal menù a tendina",
                            "Attenzione",JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE,null);
                
                

            }*/

        } else if (voce.isNativo(NAT_BINANCE_OLD)) {
            File[] files = ScegliFileDaImportare(true);
            if (files == null) {
                return;
            }
            Component c = this;
            boolean SovrascriEsistenti = this.CheckBox_Sovrascrivi.isSelected();
            ImportaFileInSequenza(files, false, (file, progressb) -> DocumentiFonte.EseguiImportDaFile(
                    file, DocumentiFonte.TIPO_CSV, "Binance CSV (formato storico)", progressb,
                    () -> Importazioni.Ex_Binance_Importa(file.getAbsolutePath(), SovrascriEsistenti, c, progressb)));
        } else if (voce.isNativo(NAT_BINANCE_REPORT)) {
            File[] files = ScegliFileDaImportare(true);
            if (files == null) {
                return;
            }
            Component c = this;
            boolean SovrascriEsistenti = this.CheckBox_Sovrascrivi.isSelected();
            ImportaFileInSequenza(files, false, (file, progressb) -> DocumentiFonte.EseguiImportDaFile(
                    file, DocumentiFonte.TIPO_CSV, "Binance Financial Report", progressb,
                    () -> Importazioni.Ex_BinanceTaxReport_Importa(file.getAbsolutePath(), SovrascriEsistenti, c, progressb)));
        } else if (voce.isNativo(NAT_OKX_OLD)) {
            File[] files = ScegliFileDaImportare(true);
            if (files == null) {
                return;
            }
            Component c = this;
            boolean SovrascriEsistenti = this.CheckBox_Sovrascrivi.isSelected();
            ImportaFileInSequenza(files, false, (file, progressb) -> DocumentiFonte.EseguiImportDaFile(
                    file, DocumentiFonte.TIPO_CSV, "OKX CSV (formato storico)", progressb,
                    () -> Importazioni.Ex_OKX_Importa(file.getAbsolutePath(), SovrascriEsistenti, c, progressb)));
        }


    }//GEN-LAST:event_Bottone_SelezionaFileActionPerformed

    private void ComboBox_TipoImportItemStateChanged(java.awt.event.ItemEvent evt) {//GEN-FIRST:event_ComboBox_TipoImportItemStateChanged
        // TODO add your handling code here:
        if (ComboBox_TipoImport.getSelectedItem().toString().trim().equalsIgnoreCase("Exchange"))
        {
            Label_TipoImport.setEnabled(true);
            ComboBox_TipoImport.setEnabled(true);
            TextPane_Attenzione.setEnabled(true);
            ComboBox_Exchanges.setEnabled(true);
            Label_NomeExchange.setEnabled(true);
            
            ComboBox_Exchanges.setModel(new DefaultComboBoxModel<>(ordinaVoci(Exchanges)));
            Bottone_SelezionaFile.setEnabled(false);

        }else if (ComboBox_TipoImport.getSelectedItem().toString().trim().equalsIgnoreCase("Wallet"))
        {
            Label_TipoImport.setEnabled(true);
            ComboBox_TipoImport.setEnabled(true);
            TextPane_Attenzione.setEnabled(true);
            ComboBox_Exchanges.setEnabled(true);
            Label_NomeExchange.setEnabled(true);
            ComboBox_Exchanges.setModel(new DefaultComboBoxModel<>(ordinaVoci(Wallets)));
            Bottone_SelezionaFile.setEnabled(false);

        }else if (ComboBox_TipoImport.getSelectedItem().toString().trim().equalsIgnoreCase("Transazioni BlockChain"))
        {
            Label_TipoImport.setEnabled(true);
            ComboBox_TipoImport.setEnabled(true);
            TextPane_Attenzione.setEnabled(true);
            ComboBox_Exchanges.setEnabled(true);
            Label_NomeExchange.setEnabled(true);
            ComboBox_Exchanges.setModel(new DefaultComboBoxModel<>(ordinaVoci(Reti.EtichetteImport())));
            Bottone_SelezionaFile.setEnabled(false);

        }
        else
          {
            Label_NomeExchange.setEnabled(false);
            Label_NomeExchange.setEnabled(false);
            ComboBox_Exchanges.setEnabled(false);
            Text_NomeWallet.setEnabled(false);
            Bottone_SelezionaFile.setEnabled(false);


          }  

    }//GEN-LAST:event_ComboBox_TipoImportItemStateChanged

    private void ComboBox_ExchangesItemStateChanged(java.awt.event.ItemEvent evt) {//GEN-FIRST:event_ComboBox_ExchangesItemStateChanged
        // TODO add your handling code here:
        if ((ComboBox_TipoImport.getSelectedItem().toString().trim().equalsIgnoreCase("Exchange")||
                ComboBox_TipoImport.getSelectedItem().toString().trim().equalsIgnoreCase("Wallet"))&&
                !ComboBox_Exchanges.getSelectedItem().toString().trim().equalsIgnoreCase("----------"))
        {
            Bottone_SelezionaFile.setEnabled(true);
            Label_NomeWallet.setEnabled(false);
            Text_NomeWallet.setEnabled(false);

        }else if (ComboBox_TipoImport.getSelectedItem().toString().trim().equalsIgnoreCase("Transazioni BlockChain")&&
                !ComboBox_Exchanges.getSelectedItem().toString().trim().equalsIgnoreCase("----------"))
        {
            Label_NomeWallet.setEnabled(true);
            Text_NomeWallet.setEnabled(true);
            Bottone_SelezionaFile.setEnabled(false);
            if (!this.Text_NomeWallet.getText().trim().equalsIgnoreCase("")) Bottone_SelezionaFile.setEnabled(true);
        
           // System.out.println("ss");

        }
        else
          {
            Bottone_SelezionaFile.setEnabled(false);
            Label_NomeWallet.setEnabled(false);
            Text_NomeWallet.setEnabled(false);
          //  System.out.println("hh");
          }  
    }//GEN-LAST:event_ComboBox_ExchangesItemStateChanged

    private void Text_NomeWalletKeyReleased(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_Text_NomeWalletKeyReleased
        // TODO add your handling code here:
        if (!this.Text_NomeWallet.getText().trim().equalsIgnoreCase(""))
            Bottone_SelezionaFile.setEnabled(true);
    }//GEN-LAST:event_Text_NomeWalletKeyReleased

    private void Bottone_ManualeActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_ManualeActionPerformed
        // TODO add your handling code here:
       
        AppDialog.DialogResult result = AppDialog.builder(this)
                .windowTitle("Scegli le istruzioni da scaricare")
                .bodyTitle("Quali istruzioni scaricare")
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.INFO)
                .details("Scegliere quali, tra le istruzioni disponibili, scaricare o vedere : ")
                .action(AppDialog.DialogAction.builder("cancel", "Annulla")
                        .role(AppDialog.ActionRole.SECONDARY)
                        .build())
                .action(AppDialog.DialogAction.builder("generale", "IMPORT CSV")
                        .role(AppDialog.ActionRole.NEUTRAL)
                        .build())
                .action(AppDialog.DialogAction.builder("video", "VIDEO SU IMPORT CSV")
                        .role(AppDialog.ActionRole.NEUTRAL)
                        .build())
                .action(AppDialog.DialogAction.builder("personalizzata", "IMPORTAZIONI PERSONALIZZATE")
                        .role(AppDialog.ActionRole.NEUTRAL)
                        .build())
                .action(AppDialog.DialogAction.builder("particolarita", "PARTICOLARITÀ EXCHANGE")
                        .role(AppDialog.ActionRole.NEUTRAL)
                        .build())
                .showDialog();

        if (result != null && result.getActionId() != null ){
            
            if (result.getActionId().equals("generale"))
                {DocumentiAiuto.Apri(DocumentiAiuto.EXPORT_IMPORT_CSV);}
            if (result.getActionId().equals("personalizzata"))
                {DocumentiAiuto.Apri(DocumentiAiuto.CREAZIONE_JSON_IMPORTAZIONI);}
            if (result.getActionId().equals("video"))
                {Funzioni.ApriWeb("https://youtu.be/ZwYyV0-LbXk?si=Jb1jfk0ofNazshn3");}
            if (result.getActionId().equals("particolarita"))
                {apriParticolarita();}
        }
        
    }//GEN-LAST:event_Bottone_ManualeActionPerformed

    private void Label_ParticolaritaMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_Label_ParticolaritaMouseClicked
        apriParticolarita();
    }//GEN-LAST:event_Label_ParticolaritaMouseClicked

    

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton Bottone_Annulla;
    private javax.swing.JButton Bottone_Manuale;
    private javax.swing.JButton Bottone_ProvaConfigurazione;
    private javax.swing.JButton Bottone_Community;
    private javax.swing.JButton Bottone_SelezionaFile;
    private javax.swing.JCheckBox CheckBox_Sovrascrivi;
    private javax.swing.JComboBox<String> ComboBox_Exchanges;
    private javax.swing.JComboBox<VoceImport> ComboBox_TipoEstrazione;
    private javax.swing.JComboBox<String> ComboBox_TipoFile;
    private javax.swing.JComboBox<String> ComboBox_TipoImport;
    private javax.swing.JLabel Label_NomeExchange;
    private javax.swing.JLabel Label_NomeWallet;
    private javax.swing.JLabel Label_Particolarita;
    private javax.swing.JLabel Label_TipoEstrazione;
    private javax.swing.JLabel Label_TipoFile;
    private javax.swing.JLabel Label_TipoImport;
    private javax.swing.JScrollPane ScrollPane_Attenzione;
    private javax.swing.JTextPane TextPane_Attenzione;
    private javax.swing.JTextField Text_NomeWallet;
    // End of variables declaration//GEN-END:variables
}
