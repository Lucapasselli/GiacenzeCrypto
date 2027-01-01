/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */





/*Dati che compongono il nuovo database una volta importati i dati

0 - TrasID -> es. 202112031045_Binance_ScambioCryptoCrypto
1 - Data e ora -> es. 2021/12/03 10:45
2 - Numero di movimenti che compongono la transazione -> es. 1 di 3 (ovvero questa transazione è composta da 3 movimenti e questo è il primo movimento)
3 - Exchange -> es. Crypto.com
4 - Wallet -> es. EARN - FINANZIAMENTO oppure indirizzo wallet
5 - Tipo Transazione -> es. Scambio Crypto/Crypto (descrizione generica del tipo di transazione)
6 - Dettaglio Movimento -> es. Trasferimento Fiat - scambio CRO/USD - pool liquidità (descrizione dettagliata)
7 - Causale originale -> Causale originale come da CSV (es. Crypto_exchange)
8 - Moneta Venduta/Trasferita -> es. CRO oppure ETH oppure EUR
9 - Tipo Moneta Venduta/Trasferita -> es. Crypto oppure FIAT
10 - Quantità Venduta/Trasferita -> es. 10
11 - Moneta Acq/Ricevuta -> es. CRO oppure ETH oppure EUR
12 - Tipo Moneta Acq./Ricevuta -> es. Crypto oppure FIAT
13 - Quantità Acq./Ricevuta -> es. 10
14 - Valore di Mercato transazione (come da csv) -> es. 10 USD
15 - Valore di Mercato Transazione in EURO -> es. 9
16 - Costo di Carico Moneta Uscente
17 - Costo di carico Moneta Entrante
18 - Tipo Trasferimento (Ad esempio PCO - Commissione) Serve per l'dentificazione dei movimenti di deposito e prelievo
19 - Plusvalenza in EUR della Transazione -> es 3
20 - Riferimento x Trasferimenti -> Se è un traferimento si mette il riferimento al wallet/ transazione che l'ha generato es. 202112031045_Crypto.com_TraferimentoCrypto
21 - Note -> Eventuali note sulla transazione o sulla singola parte della transazione.
22 - Auto -> Segno con M se i valori sono stati modificati manualmente o con A se sono stati presi in automatico o AU se movimenti generati in automatico dal programma per trasferimenti interni
23 - [DEFI] Blocco Transazione
24 - [DEFI] Hash Transazione o ID Transazione Exchange come da CSV
25 - [DEFI] Nome Token Uscita
26 - [DEFI] Address Token Uscita
27 - [DEFI] Nome Token Entrata
28 - [DEFI] Address Token Entrata
29 - [DEFI (si può utilizzare anche per altro)] Timestamp
30 - [DEFI (si può utilizzare anche per altro)] Address Controparte
31 - Data Fine trasferimento crypto (viene anche utilizzata come data per lo spostamento del costo di carico tra wallet)
32 - Movimento ha prezzo (Valorizzato a Si o No)  //Serve per sapere se l'eventuale prezzo a zero è voluto o semplicemente non ho trovato i prezzi sul movimento
33 - Movimento che genera plusvalenza (Valorizzato a S o N)
34 - Rete (Attualmente solo BSC,ETH,CRO,ARB,BASE)//da implementare, per ora non gestito
35 - Campo di appoggio per prezzo transazione originale quando si classifica il movimento di deposito come Acquisto o Donazione
36 - Address di Provenienza (Attualmente implementato solo in BinanceTaxReport)
37 - Address di Destinazione (Attualmente Implementato solo in BananceTaxReport)
38 - Campo Segnalazione Errori
    A -> Manca parte del LiFo
    B -> Da Implementare
    C -> Da Implementare
39 - Fonte dati (Per il momento implementata solo sulle nuove funzioni di import dati tramite API Exchange)
    A -> API Exchange
    B -> API Explorer
    C -> CSV Exchange
    D -> CSV Generico
    E -> Inserimento Manuale
40 - Fonte prezzi così composta : Token | Timestamp | PrezzoUnitario | FontePrezzi
41 - Id del documento di origine dell'importazione (vedi DocumentiFonte.java/DocumentoFonteCorrente) -> solo l'id numerico, mai un path; 0/vuoto se il movimento non è collegato a un documento
42 - Lignaggio: UUID generato la prima volta che il movimento viene modificato a mano, chiave della sua storia in MOVIMENTI_STORICO (vedi MovimentiStorico.CAMPO_LIGNAGGIO). Vuoto = mai modificato manualmente. Va sempre copiato verbatim da chi ricostruisce un movimento
43 - Libero, non ancora utilizzato
44 - Libero, non ancora utilizzato
*/







         //PER ID TRANSAZIONE QUESTI SONO GLI ACRONIMI
         //TI=Trasferimento Interno
         //TC=Trasferimento Criptoattività          -> non dovrebbe essere utilizzato
         //DC=Deposito Criptoattività
         //PC=Prelievo Criptoattività
         //DF=Deposito Fiat
         //PF=Prelievo Fiat
         //SF=Scambio Fiat                          -> Non utilizzato
         //TF=Trasferimento Fiat                    -> non dovrebbe essere utilizzato
         //AC=Acquisto Criptoattività (con FIAT)
         //VC=Vendita Criptoattività (per FIAT)
         //SC=Scambio Criptoattività
         //AN=Acquisto NFT (con fiat o crypto)  //non più utilizzata, viene utilizzata la stessa nomenclatura delle crypto essendo entrambe criptoattività
         //VN=Vendita NFT (per Fiat o Crypto)   //non più utilizzata, viene utilizzata la stessa nomenclatura delle crypto essendo entrambe criptoattività
         //SN=Scambio NFT                       //non più utilizzata, viene utilizzata la stessa nomenclatura delle crypto essendo entrambe criptoattività
         //RW=Staking/caschback/airdrop etc....
         //CM=Commissioni/Fees






package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale.MappaCryptoWallet;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Map;
import java.util.TreeMap;
import static com.giacenzecrypto.giacenze_crypto.Principale.Funzioni_Date_ConvertiDatainLong;
import static com.giacenzecrypto.giacenze_crypto.GUI_ClassificazioneMovimento.RiportaTransazioniASituazioneIniziale;
import com.giacenzecrypto.giacenze_crypto.TransazioneDefi.ValoriToken;
import java.awt.Component;
import java.io.File;
import java.io.InputStreamReader;
import java.io.UnsupportedEncodingException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.security.InvalidKeyException;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Base64;
import java.util.concurrent.TimeUnit;
import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;
import javax.swing.JOptionPane;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.List;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import javax.crypto.BadPaddingException;
import javax.crypto.IllegalBlockSizeException;
import javax.crypto.NoSuchPaddingException;


/**
 *
 * @author luca.passelli
 */
public class Importazioni {
    
    public static int Transazioni=0;
    public static int TransazioniAggiunte=0;
    public static int TrasazioniScartate=0;
    public static int TrasazioniSconosciute=0;
    public static int ColonneTabella=48;
    /**
     * Id del documento di origine dell'importazione in corso, timbrato nel campo {@code [41]} di ogni movimento
     * che passa da {@link #ScriviListaSuMappaCrypto}; {@code 0} quando non c'è un documento da collegare.
     *
     * <p>È lo stesso schema di {@link #Transazioni} e {@link #TransazioniAggiunte}: statici che descrivono
     * "l'importazione corrente". <b>Non va azzerato in {@link #AzzeraContatori()}</b>, che in più rami di
     * {@code Importazioni_Gestione} viene chiamato due volte (una fuori dal thread e una dentro {@code run()}):
     * il secondo azzeramento cancellerebbe l'id e tutti i movimenti di quell'import uscirebbero con {@code [41]}
     * vuoto, senza alcun errore visibile. Chi importa lo imposta e lo riazzera in un {@code try/finally} che
     * avvolge direttamente la chiamata di importazione.
     */
    public static int DocumentoFonteCorrente=0;
    //La mappa delle chain conterrà per ogni chain l'indirizzo del chain explorer e relativa api
    /**
     * Righe scartate e avvisi dell'importazione in corso, mostrati nel resoconto. Era una {@code String} accodata con
     * {@code +=}: ogni riga ricopiava tutto il testo, quadratico, e un file grande letto con la configurazione sbagliata
     * (decine di migliaia di righe scartate) lo teneva fermo: 13 s per 40.000 righe contro 0,3 s, e quattro volte le
     * righe costavano quindici volte il tempo (misurato il 2026-11-06). Si scrive solo con i metodi
     * qui sotto, sincronizzati perche' alcune importazioni lavorano su piu' thread.
     */
    private static final StringBuilder MovimentiSconosciuti = new StringBuilder();

    /** Accoda il testo cosi' com'e' (chi chiama mette il suo {@code "\n"}). */
    public static synchronized void AccodaSconosciuti(String Testo) {
        MovimentiSconosciuti.append(Testo);
    }

    /** Mette il testo in testa, prima delle righe gia' accodate. */
    public static synchronized void PremettiSconosciuti(String Testo) {
        MovimentiSconosciuti.insert(0, Testo);
    }

    /** @return le righe scartate e gli avvisi accodati finora */
    public static synchronized String Sconosciuti() {
        return MovimentiSconosciuti.toString();
    }

    public static synchronized void AzzeraSconosciuti() {
        MovimentiSconosciuti.setLength(0);
    }

    /** Sostituisce tutto il testo: serve a chi deve rimettere il contenuto di prima. */
    public static synchronized void ImpostaSconosciuti(String Testo) {
        MovimentiSconosciuti.setLength(0);
        MovimentiSconosciuti.append(Testo);
    }
    /**
     * Movimenti classificati che l'importazione con «sovrascrivi esistenti» ha riportato da classificare,
     * sostituendoli con la riga del file (vedi {@link #InserisciMovimentosuMappaCryptoWallet}). Informativo: il
     * resoconto lo dice ({@link Principale_ResocontoImport#DaFare}), perché altrimenti la perdita sarebbe invisibile.
     */
    public static int ClassificazioniAnnullate=0;

    /**
     * Gli scambi differiti abbinati da soli durante l'importazione corrente ({@link #ConsolidaMovimentiDifferiti}), uno per coppia,
     * per l'avviso del resoconto ({@link Principale_ResocontoImport#Fatto}). L'abbinamento lo decide il programma da tempo e valore,
     * quindi l'utente deve poterlo vedere (decisione del 12/12/2026: un avviso, senza conferma). Azzerato da {@link #AzzeraContatori()}.
     */
    public static final List<String> ScambiDifferitiAutomatici = java.util.Collections.synchronizedList(new ArrayList<>());

    /**
     * Causali CSV (testo grezzo) incontrate durante l'importazione corrente e presenti nella
     * {@code causaliAllertaDerivati} della configurazione — tipicamente prodotti derivati/a termine
     * che il programma importa e tratta come cripto per approssimazione. Popolata da
     * {@link #SegnalaCausaleDerivato}, azzerata da {@link #AzzeraContatori()}, letta da
     * {@link GUI_ResocontoImport} tramite {@link #TestoAvvisoDerivati()}.
     *
     * <p>Volutamente indipendente da {@link #Sconosciuti()}: qui i movimenti sono importati
     * correttamente, non sono errori di riconoscimento — è un avviso fiscale, non uno di import.
     */
    public static Set<String> CausaliDerivatiSegnalate = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

    /**
     * Causali che importano un <b>Dual Investment</b> (tipo {@link Derivati#DUAL} nella {@code causaliDerivati} della configurazione,
     * piu' le due di Binance): un registro della sessione, non uno stato dell'importazione, quindi non si azzera. Serve a
     * {@link #TestoAvvisoDerivati()} per separarle dalle causali dei derivati: dal 21/11/2026 (decisione D5, lettura A) il programma
     * tratta i Dual Investment come cripto-attivita' per scelta, e l'avviso lo dichiara invece di dirlo "non corretto".
     */
    static final Set<String> CausaliDual = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

    static {
        CausaliDual.add(Binance_DualInvestment.CAUSALE_PURCHASE);
        CausaliDual.add(Binance_DualInvestment.CAUSALE_SETTLEMENT);
    }

    /**
     * Testo premesso a {@link #Sconosciuti()} quando l'importazione viene abbandonata per
     * mancanza di connessione. Finisce nel riquadro degli errori di {@code GUI_ResocontoImport},
     * che e' l'unico punto attraversato da tutte le strade di import: senza, l'utente vedrebbe solo
     * "0 transazioni importate" senza sapere perche'.
     */
    public static final String AVVISO_IMPORT_ABBANDONATO =
            "IMPORTAZIONE ANNULLATA: connessione assente dopo " + AttesaConnessione.TENTATIVI
            + " tentativi. Nessun movimento e' stato inserito: i movimenti sarebbero rimasti senza\n"
            + "prezzo. Ripetere l'importazione quando la connessione e' stabile.\n\n";
    
    /**
     * Esito di una singola importazione, nella forma che serve a {@link GUI_ResocontoImport}.
     *
     * <p>Esiste perché i contatori qui sopra sono statici e valgono solo per l'ultima importazione eseguita:
     * quando se ne incatenano più di una (lo scaricamento da tutti gli exchange della lista) i numeri del
     * primo exchange verrebbero sovrascritti da quelli del secondo. Fotografandoli man mano si può poi
     * sommarli e mostrare un resoconto unico.
     */
    public static class Esito {

        /** Exchange (o file) da cui proviene questo esito, usato per intestare il resoconto */
        public String Origine = "";
        public int Transazioni = 0;
        public int Aggiunte = 0;
        public int Scartate = 0;
        public int Sconosciute = 0;
        public String MovimentiSconosciuti = "";
        /** Movimenti classificati riportati da classificare dalla sovrascrittura, vedi {@link Importazioni#ClassificazioniAnnullate}. */
        public int ClassificazioniAnnullate = 0;

        /** Esito vuoto, da riempire sommando quelli delle singole importazioni. */
        public Esito() {
        }

        /**
         * @param Origine exchange o file di provenienza
         * @param Transazioni movimenti elaborati in totale
         * @param Aggiunte movimenti effettivamente importati
         * @param Scartate movimenti scartati perché già presenti
         * @param Sconosciute movimenti scartati perché di causale non riconosciuta
         * @param MovimentiSconosciuti elenco testuale dei movimenti non riconosciuti
         */
        public Esito(String Origine, int Transazioni, int Aggiunte, int Scartate, int Sconosciute, String MovimentiSconosciuti) {
            this.Origine = Origine == null ? "" : Origine;
            this.Transazioni = Transazioni;
            this.Aggiunte = Aggiunte;
            this.Scartate = Scartate;
            this.Sconosciute = Sconosciute;
            this.MovimentiSconosciuti = MovimentiSconosciuti == null ? "" : MovimentiSconosciuti;
        }

        /**
         * Fotografa i contatori statici al termine di un'importazione che li valorizza tutti.
         * <p><b>Da usare solo dopo un'importazione che chiami {@link #AzzeraContatori()}</b>, altrimenti si
         * leggerebbero i numeri di quella precedente: {@link #ScriviListaSuMappaCrypto} da sola non li tocca.
         * @param Origine exchange o file di provenienza
         * @return l'esito corrispondente ai contatori attuali
         */
        public static Esito daiContatori(String Origine) {
            //I nomi vanno qualificati: i campi di Esito hanno lo stesso nome dei contatori statici
            Esito E = new Esito(Origine, Importazioni.Transazioni, Importazioni.TransazioniAggiunte,
                    Importazioni.TrasazioniScartate, Importazioni.TrasazioniSconosciute,
                    Importazioni.Sconosciuti());
            E.ClassificazioniAnnullate = Importazioni.ClassificazioniAnnullate;
            return E;
        }

        /**
         * Somma a questo esito quello di un'altra importazione, per il resoconto unico di più exchange.
         * L'elenco dei movimenti sconosciuti viene intestato con l'origine, che altrimenti non sarebbe
         * ricostruibile dalle righe una volta messe una di seguito all'altra.
         * @param Altro esito da sommare, eventualmente {@code null} (importazione non portata a termine)
         */
        public void Somma(Esito Altro) {
            if (Altro == null) return;
            Transazioni += Altro.Transazioni;
            Aggiunte += Altro.Aggiunte;
            Scartate += Altro.Scartate;
            Sconosciute += Altro.Sconosciute;
            ClassificazioniAnnullate += Altro.ClassificazioniAnnullate;
            if (!Origine.isBlank() && !Altro.Origine.isBlank()) Origine = Origine + " + " + Altro.Origine;
            else if (Origine.isBlank()) Origine = Altro.Origine;
            if (!Altro.MovimentiSconosciuti.isBlank()) {
                if (!MovimentiSconosciuti.isBlank()) MovimentiSconosciuti = MovimentiSconosciuti + "\n";
                MovimentiSconosciuti = MovimentiSconosciuti
                        + "----- " + Altro.Origine + " -----\n" + Altro.MovimentiSconosciuti;
            }
        }
    }

    /** Azzera i contatori statici di sessione usati per riepilogare l'esito di un'importazione (transazioni totali, aggiunte, scartate, sconosciute) e la lista dei movimenti sconosciuti. */
    public static void AzzeraContatori()
            {
                Transazioni=0;
                TransazioniAggiunte=0;
                TrasazioniScartate=0;
                TrasazioniSconosciute=0;
                AzzeraSconosciuti();
                CausaliDerivatiSegnalate.clear();
                GirocontiFiat.AbbinatiImportazione=0;
                PoolInterne.ScambiImportazione=0;
                PoolInterne.NonRicostruitiImportazione=0;
                NexoCreditLine.PrestitiImportazione=0;
                NexoCreditLine.RestituzioniImportazione=0;
                NexoCreditLine.TolteImportazione=0;
                ClassificazioniAnnullate=0;
                ScambiDifferitiAutomatici.clear();
                Principale_GirocontiAutomatici.Abbinati.clear();
                ChiaviConfigSconosciute.clear();
                TipiConfigSconosciuti.clear();
            }

    /**
     * Chiavi della configurazione d'import usata che questa versione non legge (percorsi puntati, vedi
     * {@code ImportazioneGenerica.ConfigurazioneImport.CHIAVI_NOTE}). Riempita da {@code ImportazioneGenerica.importaRighe},
     * azzerata da {@link #AzzeraContatori()}, letta dal resoconto tramite {@link Principale_ResocontoImport#DaFare}.
     * Non passa da {@link #Sconosciuti()}: nessuna riga e' stata scartata, e' un avviso.
     */
    public static Set<String> ChiaviConfigSconosciute = new TreeSet<>();

    /**
     * Valori della configurazione d'import usata che dovrebbero essere tipi interni e non lo sono (vedi
     * {@code ImportazioneGenerica.ConfigurazioneImport.TipiSconosciuti}): riempita da {@code ImportazioneGenerica.importaRighe},
     * azzerata da {@link #AzzeraContatori()}, letta dal resoconto tramite {@link Principale_ResocontoImport#DaFare}.
     */
    public static Set<String> TipiConfigSconosciuti = new TreeSet<>();

    /** La quantità senza il segno in testa (mai {@code replace("-","")}: toglierebbe il meno di un esponente, bug M7). */
    private static String QtaSenzaSegno(String q) {
        if (q == null) return "";
        String t = q.trim();
        return t.startsWith("-") ? t.substring(1) : t;
    }

    /**
     * Una coppia abbinata, per {@link #ScambiDifferitiAutomatici} e per il log: istante del prelievo, exchange e wallet, quantità
     * e monete date e ricevute, minuti fra le due righe.
     */
    static String DescriviScambioDifferitoAutomatico(String[] prelievo, String[] deposito, long minuti) {
        return prelievo[1] + ", " + prelievo[3] + " " + prelievo[4] + ": dà " + QtaSenzaSegno(prelievo[10]) + " " + prelievo[8]
                + ", riceve " + QtaSenzaSegno(deposito[13]) + " " + deposito[11] + " dopo " + minuti + " minuti";
    }

    /**
     * Segnala che l'importazione corrente ha incontrato una riga con una causale elencata in
     * {@code causaliAllertaDerivati} (config JSON). Chiamata da {@link ImportazioneGenerica#consolidaGruppo}
     * per ogni riga che la incontra, indipendentemente dall'esito dell'abbinamento fiscale della riga,
     * ma non per le righe mappate {@code IGNORA}/{@code NON CONSIDERARE}, che non entrano nell'archivio.
     * @param causale causale CSV grezza (non quella mappata) che ha fatto scattare l'avviso
     */
    public static void SegnalaCausaleDerivato(String causale) {
        CausaliDerivatiSegnalate.add(causale);
    }

    /** Come {@link #SegnalaCausaleDerivato(String)}, e ricorda le causali di tipo {@link Derivati#DUAL} ({@link #CausaliDual}). */
    public static void SegnalaCausaleDerivato(String causale, String tipo) {
        //Il giroconto fra spot e conto derivati (MARGINE) non e' un'operazione su un contratto: niente avviso
        if (Derivati.MARGINE.equalsIgnoreCase(tipo == null ? "" : tipo.trim())) return;
        SegnalaCausaleDerivato(causale);
        if (causale != null && Derivati.DUAL.equalsIgnoreCase(tipo == null ? "" : tipo.trim())) CausaliDual.add(causale);
    }

    /**
     * Testo HTML dell'avviso fiscale sui derivati mostrato da {@link GUI_ResocontoImport} in un
     * dialog separato (non più incassato nel riquadro del resoconto, dove si leggeva poco), o stringa
     * vuota se {@link #CausaliDerivatiSegnalate} è vuoto (nessuna causale a rischio incontrata). I tag
     * {@code <b>} evidenziano i punti salienti — è testo destinato a un {@code JLabel}/{@code JTextPane}
     * in modalità HTML, non testo semplice.
     * <p>Vale per ogni strumento derivato (perpetui e futures di Bybit, OKX, Binance...): l'art. 67, comma 1, lett. c-quater)
     * del TUIR e la Circolare Agenzia Entrate 30/E del 27/10/2023 (§2.3.2) li inquadrano fra i redditi diversi di natura
     * finanziaria, non fra le plusvalenze da cripto-attività della lett. c-sexies). Fino al 2026-09-29 il testo parlava di
     * "permuta cripto-cripto", che era vero solo per i Dual Investment e falso per i perpetui.
     * <p>Le causali dei Dual Investment ({@link #CausaliDual}) hanno un paragrafo a parte (dal 21/11/2026, decisione D5, lettura A):
     * il programma li tratta come cripto-attività per scelta (contratto con consegna della cripto, assimilabile alla cessione a
     * termine che la circolare 30/E §3 mette nella lettera c-sexies), e il testo dichiara la scelta e la lettura alternativa.
     * @return il testo HTML dell'avviso, o {@code ""} se non c'è nulla da segnalare
     */
    public static String TestoAvvisoDerivati() {
        if (CausaliDerivatiSegnalate.isEmpty()) return "";
        StringBuilder elenco = new StringBuilder();
        StringBuilder dual = new StringBuilder();
        boolean rientri = false;
        for (String c : CausaliDerivatiSegnalate) {
            if (c.startsWith(OKXDerivati.CAUSALE_RIENTRO + "|")) {
                rientri = true;
                continue;
            }
            StringBuilder dove = CausaliDual.contains(c) ? dual : elenco;
            if (dove.length() > 0) dove.append(", ");
            dove.append(EscapeHtml(c));
        }
        String testoDual = dual.length() == 0 ? "" : TestoAvvisoDual(dual.toString());
        //Chiusure di posizioni aperte con la forma delle versioni fino alla 1.0.66 (OKXDerivati.FiltraPerSaldoAperto)
        String testoRientri = !rientri ? "" : "Alcune posizioni su derivati di OKX erano state aperte con una versione precedente "
                + "del programma, che registrava l'uscita del margine come un prelievo da classificare. Alla loro chiusura il margine "
                + "rientra con un deposito <i>" + OKXDerivati.CAUSALE_RIENTRO + "</i>, anch'esso da classificare e non marcato come "
                + "derivato, così il saldo della moneta torna uguale a quello dell'exchange. Il funding della posizione che non è fra i "
                + "movimenti, perché la versione precedente non lo importava, resta compreso nel margine che rientra.\n\n";
        if (elenco.length() == 0) {
            String parti = testoDual + (testoDual.isEmpty() || testoRientri.isEmpty() ? "" : "\n\n") + testoRientri.replace("\n\n", "");
            return parti;
        }
        return "Sono stati importati movimenti di tipo: <b>" + elenco + "</b>.\n\n"
                + "Si tratta di operazioni su <b>strumenti derivati</b> (contratti perpetui, futures), "
                + "non di semplici compravendite di "
                + "cripto-attività a pronti. Questi movimenti sono stati marcati come derivati.\n\n"
                + "Secondo l'<b>art. 67, comma 1, lettera c-quater) del TUIR</b> e la <b>Circolare dell'Agenzia "
                + "delle Entrate 30/E del 27/10/2023 (§2.3.2)</b>, i redditi da contratti derivati, anche "
                + "quando hanno come sottostante cripto-attività, sono <b>redditi diversi di natura "
                + "finanziaria</b>: si dichiarano in una sezione diversa del quadro RT/T, <b>non sono "
                + "compensabili</b> con plus/minusvalenze da cripto-attività e i contratti esteri vanno nel "
                + "quadro RW con un codice proprio.\n\n"
                + "Il programma li gestisce come derivati (le opzioni non ancora). Profitti, perdite, funding, commissioni e bonus "
                + "appena importati sono già <b>classificati come derivati</b> (salvo quelli di anni con una dichiarazione "
                + "presentata, per cui il programma chiede): il loro risultato va nella colonna "
                + "<i>Derivati</i> della tabella dei movimenti, separato dalle plusvalenze delle cripto-attività. "
                + "Il conto derivati è parte del derivato: il passaggio di cripto-attività dallo spot al conto è una cessione, "
                + "per i perpetui e i futures di OKX il contratto è neutro e il reddito è calcolato in "
                + "<b>LIFO</b>. Il risultato compare nel quadro <b>T/RT</b>, nella sezione dei redditi diversi di natura "
                + "finanziaria, e il valore del conto derivati nel quadro <b>W/RW</b> con il codice 9. "
                + "Gli eventuali movimenti importati prima, e non ancora classificati, restano <b>trattati come "
                + "cripto-attività</b> finché non si classificano con <i>Classifica come derivato</i>. "
                + "Le stampe dei quadri W/RW e T/RT lo segnalano per gli anni interessati. Si consiglia di "
                + "verificare con un professionista la qualificazione di questi importi."
                + (testoDual.isEmpty() ? "" : "\n\n" + testoDual)
                + (testoRientri.isEmpty() ? "" : "\n\n" + testoRientri.replace("\n\n", ""));
    }

    /**
     * Il paragrafo sui Dual Investment dell'avviso (decisione D5, lettura A, 21/11/2026): dichiara come il programma li tratta e
     * perché, e la lettura che non applica. Dice l'effetto, mai come dichiarare.
     *
     * @param causali le causali incontrate, già pronte per l'HTML
     */
    static String TestoAvvisoDual(String causali) {
        return "Sono stati importati movimenti di <b>Dual Investment</b> (<b>" + causali + "</b>). Il programma li tratta come "
                + "<b>cripto-attività</b> (art. 67, comma 1, lettera c-sexies, del TUIR): alla scadenza il contratto consegna una "
                + "cripto-attività, come una cessione a termine, che la circolare 30/E del 27/10/2023 elenca fra le operazioni su "
                + "cripto-attività. Con la liquidazione in una moneta diversa acquisto e liquidazione sono uno scambio fra le due "
                + "monete, con la liquidazione nella stessa moneta l'eccedenza incassata è un provento.\n\n"
                + "Nessuna fonte ufficiale parla dei Dual Investment: è una <b>scelta del programma</b>. Una lettura diversa vede nel "
                + "contratto un deposito più un'opzione venduta e tratta il premio come reddito da derivati (lettera c-quater), "
                + "separato dalla cripto-attività e non compensabile con le sue minusvalenze. Il programma non la applica, e la voce "
                + "<i>Classifica come derivato</i> non vale per questi movimenti.";
    }

    /** Escape minimo per inserire testo non fidato (causali CSV) dentro l'HTML di {@link #TestoAvvisoDerivati()}. */
    private static String EscapeHtml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /**
     * Avvisa l'utente che una mappa causali non è disponibile e annota il motivo nel riepilogo di import.
     * <p>Le mappe delle causali non sono più scritte nel codice ma lette da {@code config/importmappe/}
     * (vedi {@link MappeCausali}): se il file manca del tutto, l'import va interrotto invece di proseguire
     * con una mappa vuota, che classificherebbe come sconosciuto ogni singolo movimento del file.
     * @param nome nome della mappa mancante, una delle costanti di {@link MappeCausali}
     * @param c componente parent per il dialog, può essere {@code null}
     */
    static void SegnalaMappaCausaliNonDisponibile(String nome, Component c) {
        String messaggio = MappeCausali.MessaggioMappaNonDisponibile(nome);
        AccodaSconosciuti(messaggio + "\n");
        //Il contatore va incrementato perché alcuni chiamanti (es. CcxtInterop) ignorano il valore di
        //ritorno e giudicano l'esito dai soli contatori: senza questo l'import fallito passerebbe per
        //un import riuscito con zero movimenti
        TrasazioniSconosciute++;
        LoggerGC.ScriviErrore(messaggio);
        Dialoghi.showMessageDialog(c, messaggio, "Mappa causali non disponibile",
                javax.swing.JOptionPane.ERROR_MESSAGE);
    }
           

    //23->Blocco Transazione
    //24->Hash Transazione
    //25->Nome Moneta Uscita
    //26->Contratto Moneta Uscita
    //27->Nome Moneta Entrata
    //28->Contratto Moneta Entrata
    //29->Timestamp
    //
    
        /**
         * Importa un file CSV di export OKX: legge le righe, salta le transazioni già presenti in memoria
         * (identificate per ID OKX), mappa le causali OKX verso le categorie interne (trasferimenti interni,
         * depositi/prelievi, scambi crypto-crypto, reward, movimenti da ignorare) e delega il consolidamento
         * dei movimenti raggruppati per timestamp a {@link #Ex_OKX_Consolida}.
         * @param fileOKX percorso del file CSV OKX da importare
         * @param SovrascriEsistenti se {@code true} sovrascrive i movimenti già presenti con lo stesso ID
         * @param c componente parent per eventuali dialog
         * @param progressb finestra di progresso su cui riportare l'avanzamento
         * @return {@code true} se l'importazione è andata a buon fine, {@code false} in caso di errore di lettura del file
         */
        public static boolean Ex_OKX_Importa(String fileOKX,boolean SovrascriEsistenti,Component c,Download progressb) {
        //Da sistemare problema su prezzi della giornata odierna/precendere che vanno in loop
        //Da sistemare problema con conversione dust su secondi diversi che da problemi
        //Da sistemare problema con il nuovo stakin che non viene conteggiato (FATTO MA NON SO IL RITIRO DALLO STAKING con che causale sarà segnalato) bisognerà fare delle prove
        //mettere almeno 1 secondo di tempo tra una richiesta e l'altra verso banchitalia
        
        AzzeraContatori();
        List<String[]> listaScambiDifferiti=new ArrayList<>();
        
        
        //Siccome OKX cambia le ore sul file csv a seconda della data in cui questo viene scaricato per prima cosa bisogna trovare tutte le transazioni di okx che ho in memoria
        //e recuparare tutti gli id, se ho transazioni con lo stesso id di transazioni in memoria allora non le devo importare.
        Map<String, String> MappaIDOKX=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (String Trans[]:Principale.MappaCryptoWallet.values()){
            if (Trans[3].equalsIgnoreCase("OKX")){

                    MappaIDOKX.put(Trans[24], "");
                
            }
        }
        
        String fileDaImportare = fileOKX;
       // System.out.println(fileBinance);
        Map<String, String> Mappa_Conversione_Causali = Ex_OKX_MappaCausali();
        if (Mappa_Conversione_Causali == null) {
            SegnalaMappaCausaliNonDisponibile(MappeCausali.OKX, c);
            return false;
        }

        //il movimento che devo comporre per poi mandare al consolidamento deve avere le seguenti caratteristiche
        /*
        0 - Timestamp               (es. 2023-01-01 22:30:54)
        1 - Nome Exchange           (es. OKX)
        2 - Wallet exchange         (es. Principale)
        3 - Tipo Movimento Generico (es. SCAMBIO CRYPTO-CRYPTO)
        4 - Tipo Movimento da CSV   (es.redeem staking)
        5 - Moneta                  (es. BTC)
        6 - Qta                     (es. 1)
        7 - Tipo Moneta             (es. CRYPTO)
        8 - Moneta quotazione scambio (es. USD)
        9 - Quotazione scambio      (es. 25000)
        10 - Tipo Moneta Quotazione (es. FIAT)
        11 - Moneta Fee             (es. BTC)
        12 - Qta Fee                (es 0.0001) 
        13 - Tipo Moneta Fee        (es. CRYPTO)
        14 - Trasaction ID da CSV   (es. aadre111)
        15 - Doppio movimento Trasferimento interno (es. SI o NO)
                    se SI creo sia movimento di uscita che di entrata su nuovo wallet
                    se NO creo solo il movimento di entrata
        16 - Wallet di destinazione (nel caso in cui stia trasferendo qualcosa in un wallet conosciuto o da un wallet conosciuto)
        17 - Giacenza inizio movimento da CSV
        18 - Giacenza fine movimento da CSV
         */
        //come prima cosa leggo il file csv e lo ordino in maniera corretta (dal più recente)
        //se ci sono movimenti con la stessa ora devo mantenere l'ordine inverso del file.
        //ad esempio questo succede per i dust conversion etc....
        //Map<String, String[]> Mappa_Movimenti = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        List<String[]> listaCompleta = new ArrayList<>();
        String riga;
        List<String[]> listaMovimentidaConsolidare = new ArrayList<>();
        List<String> righeFile = new ArrayList<>();
        int ColID=99,ColTime=99,ColTipoTrans=99,ColMoneta=99,ColQta=99,ColGiacIni=99,ColGiacFin=99,ColFee=99,ColMonFee=99;
            try ( FileReader fire = new FileReader(fileDaImportare);  BufferedReader bure = new BufferedReader(fire);) {

                //in questo modo butto tutto il in un array
                while ((riga = bure.readLine()) != null) {
                    //Primo giro del file recupero gli ID delle colonne e metto il tutto in ordine di ID che per fortuna è la prima colonna
                    //Quindi mi basta metterlo in un array ordinato e poi scorrere l'array
                    //devo metterli in ordine di id perchè è proprio quello che stabilisce l'ordine cronologico
                    //movimenti con la stessa data vengono infatti messi in ordine casuale e non corretto
                    riga=riga.replace("\"", "");//rimuovo le virgolette dal file
                    riga=riga.replaceAll("\\p{C}", ""); //rimuovo i carattere speciali ad inizio csv               
                    
                    //Trovo ora dove sono i campi del csv
                    String splittata[] = riga.split(",");
                    boolean SoloTesto=true;
                    for (String a :splittata){
                        if (Funzioni.isNumeric(a, false))SoloTesto=false;
                        
                    }
                    if (SoloTesto){
                        //Qui devo identificare le colonne e assegnarle il valore corretto
                        //System.out.println("Solo testo");
                        for (int i=0;i<splittata.length;i++){  
                           // System.out.println("."+splittata[i]+".");
                            if (splittata[i].trim().equalsIgnoreCase("Time")) ColTime=i;
                            
                            else if (splittata[i].trim().equalsIgnoreCase("Type")) ColTipoTrans=i;
                            else if (splittata[i].trim().equalsIgnoreCase("Action")) ColTipoTrans=i;
                            
                            else if (splittata[i].trim().equalsIgnoreCase("Amount")) ColQta=i;
                            
                            else if (splittata[i].trim().equalsIgnoreCase("Before Balance")) ColGiacIni=i;
                            else if (splittata[i].trim().equalsIgnoreCase("After Balance")) ColGiacFin=i;
                            else if (splittata[i].trim().equalsIgnoreCase("Balance")) ColGiacFin=i;
                            
                            else if (splittata[i].trim().equalsIgnoreCase("Symbol")) ColMoneta=i;                             
                            else if (splittata[i].trim().equalsIgnoreCase("Balance Unit")) ColMoneta=i;
                            else if (splittata[i].trim().equalsIgnoreCase("Unit")) ColMoneta=i;
                            
                            else if (splittata[i].trim().equalsIgnoreCase("Fee Unit")) ColMonFee=i;
                            else if (splittata[i].trim().equalsIgnoreCase("Fee")) ColFee=i;
                            
                            else if (splittata[i].trim().equalsIgnoreCase("id")) ColID=i;
                        }
                        if (ColMonFee==99)ColMonFee=ColMoneta;
                    }
                    else {
                        righeFile.add(riga);
                    }
                }
             //   bure.close();
              //  fire.close();
            } catch (FileNotFoundException ex) {
                
                LoggerGC.ScriviErrore(ex);
            } catch (IOException ex) {
                LoggerGC.ScriviErrore(ex);
            }
            Collections.sort(righeFile);
            if (progressb != null) progressb.SetMassimo(righeFile.size());
            if (progressb != null) progressb.SetAvanzamento(0);
            //System.out.println(righeFile.size());

            //Primo giro del file recupero gli ID delle colonne e metto il tutto in ordine di ID che per fortuna è la prima colonna
            //Quindi mi basta metterlo in un array ordinato e poi scorrere l'array
            //devo metterli in ordine di id perchè è proprio quello che stabilisce l'ordine cronologico
            //movimenti con la stessa data vengono infatti messi in ordine casuale e non corretto
            
            for (int w=0;w<righeFile.size();w++){
                if (progressb != null) progressb.avanzamento++;
                if (progressb != null) progressb.SetAvanzamento(progressb.avanzamento);
                if (progressb != null && progressb.FineThread()){
                    //se è stato interrotta la finestra di progresso interrompo il ciclo
                    return false;
                }
                riga=righeFile.get(w);
                //System.out.println(riga);
               
                String splittata[] = riga.split(",");
                //Se splittata è minore di 6 vuol dire che ci troviamo di fronte alla prima riga del file, in quel caso la salto
                //li infatti ci sono solo i dati cliente

                if (splittata.length>6){
                    //Adesso verifico se tra i campi c'è almeno un campo numerico
                    //cosi non fosse quella è l'intestazione del file e vado a leggere le colonne per capire che cosa sto importando
                if (FunzioniDate.ConvertiDatainLongSecondo(splittata[ColTime]) != 0)// se la riga riporta una data valida allora proseguo con l'importazione
                {
                   // System.out.println("sono qua");
                    //se trovo movimento con stessa data oppure la data differisce di un solo secondosolo se è un dust conversion allora lo aggiungo alla lista che compone il movimento e vado avanti
                    //ho dovuto aggiungere la parte del secondo perchè quando fa i dust conversion può capitare che ci metta 1 secondo a fare tutti i movimenti
                    String MovGenerico=Mappa_Conversione_Causali.get(splittata[ColTipoTrans]);
                    if (MovGenerico==null)
                        {
                                //   System.out.println("Errore in importazione da CDCAPP csv: "+movimento);
                                   AccodaSconosciuti(riga+"\n");
                                   TrasazioniSconosciute++;
                        }
                    String WalletDestinazione="";
                    if (splittata[ColTipoTrans].equalsIgnoreCase("Savings subscription"))WalletDestinazione="Savings";
                    else if (splittata[ColTipoTrans].equalsIgnoreCase("Savings redemption"))WalletDestinazione="Savings";
                    else if (splittata[ColTipoTrans].equalsIgnoreCase("Stake"))WalletDestinazione="Stake";
                    else if (splittata[ColTipoTrans].equalsIgnoreCase("Redeem staking"))WalletDestinazione="Stake";
                    else if (splittata[ColTipoTrans].equalsIgnoreCase("From unified trading account"))WalletDestinazione="Trading";
                    else if (splittata[ColTipoTrans].equalsIgnoreCase("To unified trading account"))WalletDestinazione="Trading";
                    else if (splittata[ColTipoTrans].equalsIgnoreCase("Simple Earn subscription"))WalletDestinazione="Earn";
                    else if (splittata[ColTipoTrans].equalsIgnoreCase("Simple Earn redemption"))WalletDestinazione="Earn";
                    //System.out.println(splittata[ColID]+"-"+splittata[ColTipoTrans]+"-"+splittata[ColTime]);
                    
                  
                    String DatoRiga[]=new String[19];
                    if (ColTime!=99) DatoRiga[0]=splittata[ColTime];//Timestamp
                    DatoRiga[1]="OKX";//exchange
                    //Un solo wallet per OKX, come per l'import via API e per gli ImportConfig/OKX_*.json:
                    //il conto di provenienza (Funding o Trading, che qui si sarebbe dedotto dalla posizione
                    //della colonna Time) non e' un portafoglio a se', perche' i giroconti fra i due conti
                    //sono causali NON CONSIDERARE e non vengono importati.
                    DatoRiga[2]=WALLET_OKX;//Wallet
                    DatoRiga[3]="";//conversione tipo movimento
                    if (MovGenerico!=null)DatoRiga[3]=MovGenerico;//conversione tipo movimento
                    if (ColTipoTrans!=99) DatoRiga[4]=splittata[ColTipoTrans];//Tipo Movimento csv
                    if (ColMoneta!=99) DatoRiga[5]=splittata[ColMoneta];//Moneta
                    if (ColQta!=99) DatoRiga[6]=splittata[ColQta];//Qta.... se tipo =sell allora devo mettere un meno davanti
                    if (splittata[ColTipoTrans].equalsIgnoreCase("sell"))DatoRiga[6]="-"+DatoRiga[6];
                    DatoRiga[7]="";
                    DatoRiga[8]="";
                    DatoRiga[9]="";
                    DatoRiga[10]="";
                    if (ColMonFee!=99) DatoRiga[11]=splittata[ColMonFee];//Moneta fee
                    if (ColFee!=99) DatoRiga[12]=new BigDecimal(splittata[ColFee]).stripTrailingZeros().toPlainString();//Qta fee
                    if (Funzioni.isNumeric(DatoRiga[12], false)&&
                            new BigDecimal(DatoRiga[12]).compareTo(new BigDecimal(0))==0){
                        //al posto di lasciare il campo vuoto mette 0-E8 ogni tanto per cui devo individuarlo e valorizzare il campo a vuoto dovessi individuarlo
                        DatoRiga[12]="";
                    }
                    //System.out.println(DatoRiga[12]);
                    DatoRiga[13]="";
                    if (ColID!=99) DatoRiga[14]=splittata[ColID];//ID                    
                    DatoRiga[15]="SI";
                    DatoRiga[16]=WalletDestinazione;
                    if (ColGiacIni!=99) DatoRiga[17]=splittata[ColGiacIni];
                    if (ColGiacFin!=99) DatoRiga[18]=splittata[ColGiacFin];
                    RiempiVuotiArray(DatoRiga);

                    listaMovimentidaConsolidare.add(DatoRiga);

                }

                }
            }
            //Il raggruppamento per orario e il consolidamento sono condivisi con l'import via API
            listaCompleta.addAll(Ex_OKX_RaggruppaEConsolida(listaMovimentidaConsolidare, Mappa_Conversione_Causali, listaScambiDifferiti, progressb));


         //   bure.close();
          //  fire.close();
        
        //Se trovo IDTransazione già importati nella mappa principale e non è attivo "Sovrascrivi movimenti" devo escludere questi movimenti dall'importazione
        //Il motivo è scritto a inizio funzione
        List<String[]> listaDaImportare = new ArrayList<>();
        for(String ElementoLista[]:listaCompleta){
            String IDdaCSV=ElementoLista[24];
            if (MappaIDOKX.get(IDdaCSV)!=null//o se trovo lo stesso id dal csv scarto il movimento (la mappa degli id la genero prima di far partire l'importazione)
                   ||SovrascriEsistenti)
           {
               listaDaImportare.add(ElementoLista);
           }
        }
        int InsScart[]=ScriviListaSuMappaCrypto(listaDaImportare,SovrascriEsistenti);
        TransazioniAggiunte=InsScart[0];
        TrasazioniScartate=InsScart[1];
        Transazioni=InsScart[0]+InsScart[1];

       //questo lo faccio alla fine perchè vado ad agire direttamente sulla mappa già compilata
       //assengnado i movimenti aggiuntivi
       ConsolidaMovimentiDifferiti(listaScambiDifferiti,SovrascriEsistenti);
    //   System.out.println(listaScambiDifferiti.get(0)[5]);
    //   System.out.println(MappaCryptoWallet.get(listaScambiDifferiti.get(0)[0])[5]);
     //  System.out.println("TotaleMovimenti="+numeromov);
     //  System.out.println("TotaleScartati="+numeroscartati);
//////////////////////////////////////////////////////       Scrivi_Movimenti_Crypto(MappaCryptoWallet);

        if (TransazioniAggiunte>0)Principale.TabellaCryptodaAggiornare=true;


    return true;
    }

    /**
     * Mappa causale originale OKX → categoria interna, condivisa dall'import del CSV
     * ({@link #Ex_OKX_Importa}) e da quello via API ({@link #Ex_OKX_ImportaDaAPI}).
     * <p>fee, sell, buy, Transaction Fee, Transaction Spend, Transaction Buy, Transaction Revenue,
     * Transaction Sold sono tutte descrizioni che fanno parte di uno scambio tra crypto: in quel caso il
     * movimento si compone di tre parti principali, che però possono essere multiple, e sono le fee, la
     * moneta venduta e la moneta acquistata. Per gestire la transazione si prendono tutte le righe con lo
     * stesso orario e si sommano per ottenere i dati della transazione di scambio.
     * <p>Il contenuto è letto da {@code config/importmappe/OKX.json} (vedi {@link MappeCausali}).
     * @return la mappa causale → categoria, case-insensitive, oppure {@code null} se il file non è disponibile
     */
    public static Map<String, String> Ex_OKX_MappaCausali() {
        return MappeCausali.Carica(MappeCausali.OKX);
    }

    /**
     * Unico wallet ({@code [4]} del movimento) su cui vengono registrati i movimenti OKX.
     * <p>E' lo stesso valore che gli import da CSV dichiarano in {@code ImportConfig/OKX_Funding.json} e
     * {@code ImportConfig/OKX_Trading.json} con la chiave {@code nomeWallet}: le due strade devono
     * concordare, altrimenti lo stesso movimento importato dall'una e dall'altra finirebbe su due
     * portafogli diversi.
     */
    static final String WALLET_OKX = "Principale";

    /**
     * Raggruppa per orario le righe grezze OKX in formato intermedio a 19 campi (già ordinate
     * cronologicamente) e le consolida in movimenti completi tramite {@link #Ex_OKX_Consolida}.
     * <p>Estratta da {@link #Ex_OKX_Importa} per essere condivisa con l'import via API: la logica di
     * raggruppamento è delicata (uno scambio è composto da più righe con lo stesso timestamp) e va
     * mantenuta in un solo punto.
     * <p>Un gruppo si chiude quando cambia l'orario, oppure — a parità di orario — non appena il gruppo
     * contiene sia una riga {@code Buy} sia una riga {@code Sell}, perché a quel punto lo scambio è
     * completo e le righe successive appartengono già al movimento seguente. Le righe {@code Convert} che
     * arrivano a un solo secondo di distanza vengono tenute nello stesso gruppo, perché OKX impiega a
     * volte un secondo a registrare tutte le righe di una dust conversion.
     * @param righeOrdinate righe in formato intermedio a 19 campi, in ordine cronologico
     * @param Mappa_Conversione_Causali mappa causale originale → categoria interna
     * @param listaScambiDifferiti lista su cui accumulare gli scambi differiti, valorizzata da {@link #Ex_OKX_Consolida}
     * @return la lista di movimenti consolidati nel formato standard dell'applicazione
     */
    /**
     * Divide un gruppo di righe OKX gia' raccolte per orario in sottogruppi, uno per <b>ordine</b>
     * ({@code ordId}, campo {@code [13]}), conservando l'ordine di prima comparsa.
     *
     * <p><b>Perche' serve.</b> Le righe di uno stesso istante non appartengono per forza alla stessa
     * operazione. In un export vero, nello stesso secondo, ci sono <b>righe che sono ordini
     * distinti</b>, con le gambe interlacciate nel file. Raggruppare per solo orario li fonde in un unico
     * scambio (e' cio' che faceva l'import da CSV), mentre chiudere il gruppo alla prima coppia Buy+Sell li
     * spezza a caso e separa anche le due gambe di un ordine eseguito in piu' fill (e' cio' che faceva
     * l'import da API). Suddividere per {@code ordId} da' la risposta giusta in tutti e due i casi, e la da'
     * <b>uguale sulle due strade</b>, che e' il presupposto perche' la deduplica possa riconoscere lo stesso
     * movimento importato da CSV e da API.
     *
     * <p><b>Perche' resta ancorata all'orario</b> invece di raggruppare per ordine su tutto il file: in un
     * export vero alcuni ordini si estendono su piu' istanti, anche per molti minuti. Un gruppo che attraversa piu' orari costringerebbe a scegliere quale data dare al movimento
     * consolidato; restando ancorati all'istante quei due ordini restano due movimenti, che e' il
     * comportamento odierno di entrambe le strade.
     *
     * <p><b>Righe senza {@code ordId}.</b> Finiscono tutte in un unico sottogruppo residuo, in coda. Sono i
     * movimenti del conto Funding (depositi, prelievi, giroconti, rendimenti), che non sono ordini e non
     * formano scambi. Verificato sui bill di un export: <b>nessun bill di trade e' privo di {@code ordId}</b>,
     * l'unico caso incontrato e' un {@code Withdrawal} del Funding.
     *
     * <p>Se <b>nessuna</b> riga del gruppo ha un {@code ordId} viene restituito il gruppo originale intatto:
     * cosi' l'import del CSV storico ({@link #Ex_OKX_Importa}), le cui righe hanno {@code [13]} vuoto per
     * costruzione, si comporta esattamente come prima.
     *
     * @param gruppo righe gia' raccolte per orario, in formato intermedio a 19 campi
     * @return i sottogruppi da consolidare separatamente, nell'ordine in cui gli ordini compaiono
     */
    /** @return {@code true} se almeno una riga del gruppo porta un {@code ordId} nel campo {@code [13]} */
    static boolean Ex_OKX_GruppoHaOrdini(List<String[]> gruppo) {
        if (gruppo == null) return false;
        for (String[] r : gruppo) {
            if (r != null && r.length > 13 && r[13] != null && !r[13].trim().isEmpty()) return true;
        }
        return false;
    }

    

    static List<List<String[]>> Ex_OKX_SuddividiPerOrdine(List<String[]> gruppo) {
        List<List<String[]>> sottogruppi = new ArrayList<>();
        if (gruppo == null || gruppo.isEmpty()) return sottogruppi;

        Map<String, List<String[]>> perOrdine = new LinkedHashMap<>();
        List<String[]> senzaOrdine = new ArrayList<>();

        for (String[] riga : gruppo) {
            String ordId = (riga != null && riga.length > 13 && riga[13] != null) ? riga[13].trim() : "";
            if (ordId.isEmpty()) senzaOrdine.add(riga);
            else perOrdine.computeIfAbsent(ordId, k -> new ArrayList<>()).add(riga);
        }

        //Nessun ordine riconoscibile: si restituisce il gruppo com'era, senza cambiare nulla
        if (perOrdine.isEmpty()) {
            sottogruppi.add(gruppo);
            return sottogruppi;
        }

        sottogruppi.addAll(perOrdine.values());
        if (!senzaOrdine.isEmpty()) sottogruppi.add(senzaOrdine);
        return sottogruppi;
    }

    /**
     * Scarica a lotti i prezzi che {@link #Ex_OKX_Consolida} cerchera' sulle righe a 19 campi, cosi' il consolidamento
     * li trova in cache. Vale per le tre strade che consolidano righe OKX: scaricamento via API, CSV e recupero degli
     * scarti. Non cambia quale prezzo viene scelto, solo quanto costa averlo: la fonte e' la stessa {@code "okx"} del
     * consolidamento.
     */
    static void Ex_OKX_PreScaricaPrezzi(List<String[]> righe, Download progress) {
        Prezzi.PreScaricaPrezziSimboli(Ex_OKX_SimboliDaPrezzare(righe), progress, "import OKX", "okx");
        //Anche a zero richieste: il filtro della cache ha gia' cambiato l'etichetta, che resterebbe per tutto il consolidamento
        if (progress != null) {
            progress.SetLabel("Importazione in corso...");
            progress.SetMessaggioAvanzamento("");
        }
    }

    /**
     * Le coppie (moneta, istante) che {@link #Ex_OKX_Consolida} prezzera': la moneta {@code [5]} di ogni riga e quella
     * della commissione {@code [11]}, che diventa un movimento a se', all'istante {@code [0]}. Le valute
     * ({@link Moneta#AssegnaTipoAuto}) e le quantita' nulle si saltano: le prime si prezzano col cambio, le seconde
     * non si prezzano affatto ({@code Prezzi.OrdineGambe}).
     */
    static List<Prezzi.SimboloIstante> Ex_OKX_SimboliDaPrezzare(List<String[]> righe) {
        List<Prezzi.SimboloIstante> coppie = new ArrayList<>();
        if (righe == null) return coppie;
        for (String[] r : righe) {
            if (r == null || r.length < 13) continue;
            //La riga portatrice di un contratto non ha prezzi da cercare: quantita' di contratti e margine in valuta
            if (OKXDerivati.IsRiga(r)) continue;
            long istante = FunzioniDate.ConvertiDatainLongSecondo(r[0]);
            if (istante <= 0) continue;
            if (Ex_OKX_DaPrezzare(r[5], r[6])) coppie.add(new Prezzi.SimboloIstante(r[5], istante));
            if (Ex_OKX_DaPrezzare(r[11], r[12])) coppie.add(new Prezzi.SimboloIstante(r[11], istante));
        }
        return coppie;
    }

    /** Moneta non vuota, non valuta, con quantita' leggibile e diversa da zero. */
    private static boolean Ex_OKX_DaPrezzare(String moneta, String qta) {
        if (moneta == null || moneta.isBlank() || qta == null || qta.isBlank()) return false;
        Moneta m = new Moneta();
        m.Moneta = moneta;
        m.AssegnaTipoAuto();
        if (m.Tipo.equals("FIAT")) return false;
        try {
            return new BigDecimal(qta).signum() != 0;
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    public static List<String[]> Ex_OKX_RaggruppaEConsolida(List<String[]> righeOrdinate,
            Map<String, String> Mappa_Conversione_Causali, List<String[]> listaScambiDifferiti) {
        return Ex_OKX_RaggruppaEConsolida(righeOrdinate, Mappa_Conversione_Causali, listaScambiDifferiti, null);
    }

    /**
     * Come sopra, con i prezzi scaricati a lotti <b>prima</b> del consolidamento ({@link #Ex_OKX_PreScaricaPrezzi}):
     * {@link #Ex_OKX_Consolida} prezza una riga alla volta, e ogni prezzo mancante era un processo Node a se'.
     * @param progress finestra di avanzamento facoltativa
     */
    static List<String[]> Ex_OKX_RaggruppaEConsolida(List<String[]> righeOrdinate,
            Map<String, String> Mappa_Conversione_Causali, List<String[]> listaScambiDifferiti, Download progress) {
        Ex_OKX_PreScaricaPrezzi(righeOrdinate, progress);

        List<String[]> listaCompleta = new ArrayList<>();
        for (List<String[]> gruppo : Ex_OKX_Raggruppa(righeOrdinate)) {
            listaCompleta.addAll(Ex_OKX_Consolida(gruppo, Mappa_Conversione_Causali, listaScambiDifferiti));
        }
        return listaCompleta;
    }

    /**
     * Il raggruppamento di {@link #Ex_OKX_RaggruppaEConsolida} senza il consolidamento: i gruppi di righe che
     * diventeranno movimenti, nell'ordine in cui verrebbero consolidati, già divisi per ordine
     * ({@link #Ex_OKX_SuddividiPerOrdine}).
     *
     * <p>Separato perché serve anche a {@link ScartiImport}, che deve sapere quali bill finirebbero nello stesso
     * movimento <b>senza</b> consolidare: il consolidamento cerca il prezzo di ogni riga, cioè va in rete.
     * Legge solo l'orario {@code [0]}, la causale {@code [4]} e l'ordine {@code [13]}.
     *
     * @param righeOrdinate righe in formato intermedio a 19 campi, in ordine cronologico
     * @return i gruppi, nessuno vuoto
     */
    static List<List<String[]>> Ex_OKX_Raggruppa(List<String[]> righeOrdinate) {

        List<List<String[]>> gruppi = new ArrayList<>();
        List<String[]> listaMovimentidaConsolidare = new ArrayList<>();
        String ultimaData = "";

        for (String DatoRiga[] : righeOrdinate) {
            String orario = DatoRiga[0];

            //Calcolo l'orario diminuito di un secondo per intercettare le dust conversion spezzate su 2 secondi
            String DataMeno1Secondo = "";
            String pezzi[] = orario.split(":");
            if (pezzi.length == 3) {
                String secondo = String.valueOf(Integer.parseInt(pezzi[2].trim()) - 1);
                if (secondo.length() == 1) secondo = "0" + secondo;
                DataMeno1Secondo = pezzi[0] + ":" + pezzi[1] + ":" + secondo;
            }

            if (orario.equalsIgnoreCase(ultimaData)) {
                listaMovimentidaConsolidare.add(DatoRiga);

                //Chiusura anticipata alla prima coppia Buy+Sell: e' un ripiego che serve solo quando non si
                //sa a quale ordine appartenga una riga. Quando l'ordine e' noto separa a caso righe di ordini
                //diversi arrivati nello stesso secondo, quindi si lascia accumulare l'intero istante e si
                //divide dopo, per ordine, in Ex_OKX_SuddividiPerOrdine.
                if (listaMovimentidaConsolidare.size() > 1 && !Ex_OKX_GruppoHaOrdini(listaMovimentidaConsolidare)) {
                    //Scorro la lista se esiste un movimento di sell e uno di buy consolido il movimento
                    boolean trovatoBuy = false;
                    boolean trovatoSell = false;
                    for (String rigaLista[] : listaMovimentidaConsolidare) {
                        if (rigaLista[4].equalsIgnoreCase("Buy"))  trovatoBuy = true;
                        if (rigaLista[4].equalsIgnoreCase("Sell")) trovatoSell = true;
                    }
                    if (trovatoSell && trovatoBuy) {
                        gruppi.addAll(Ex_OKX_SuddividiPerOrdine(listaMovimentidaConsolidare));
                        //una volta fatto tutto svuoto la lista movimenti e la preparo per il prossimo
                        listaMovimentidaConsolidare = new ArrayList<>();
                    }
                }
            } else if (DataMeno1Secondo.equalsIgnoreCase(ultimaData)
                    && DatoRiga[4].contains("Convert")) {//intercetto i movimenti che avvengono ad 1 secondo di distanza
                listaMovimentidaConsolidare.add(DatoRiga);
            } else //altrimenti chiudo il gruppo precedente
            {
                gruppi.addAll(Ex_OKX_SuddividiPerOrdine(listaMovimentidaConsolidare));

                //una volta fatto tutto svuoto la lista movimenti e la preparo per il prossimo
                listaMovimentidaConsolidare = new ArrayList<>();
                listaMovimentidaConsolidare.add(DatoRiga);
            }
            ultimaData = orario;
        }

        gruppi.addAll(Ex_OKX_SuddividiPerOrdine(listaMovimentidaConsolidare));
        return gruppi;
    }

    /**
     * Chiave con cui {@link #Ex_OKX_ImportaDaAPI} confronta l'ID originale OKX ({@code [24]}) di un
     * movimento appena scaricato con quelli gia' in archivio.
     *
     * <p>Non e' la stringa grezza perche' <b>l'ID degli scambi ha cambiato forma il 02/04/2026</b>: fino ad
     * allora {@code RitornaScambi} univa le due gambe con {@code _} ({@code <idUscita>_<idEntrata>}), da
     * allora con {@code -}. Confrontate carattere per carattere le due forme non si riconoscono, quindi uno
     * scambio importato prima di quella data veniva reinserito tale e quale dallo scaricamento via API
     * (difetto <b>C12</b>). In pratica le due forme convivono nello storico di uno stesso utente.
     *
     * <p>La normalizzazione e' <b>volutamente stretta</b>: agisce solo su {@code <cifre>_<cifre>}, che e'
     * esattamente la forma dell'ID composto, e lascia intatto tutto il resto. Serve a non toccare gli ID
     * dei rendimenti Earn ({@code EARN-<moneta>-<aaaammgg>}), che un {@code replace} generico dei
     * separatori avrebbe rimescolato.
     *
     * <p>Vale <b>solo per il confronto</b>: gli ID salvati non vengono riscritti. Riscriverli sposterebbe
     * il golden master e sporcherebbe il ricalcolo incrementale senza cambiare un solo risultato fiscale.
     *
     * @param id contenuto del campo {@code [24]}, anche {@code null}
     * @return la chiave normalizzata da usare nel confronto
     */
    static String ChiaveDedupOKX(String id) {
        if (id == null) return "";
        String s = id.trim();
        int sep = s.indexOf('_');
        if (sep <= 0 || sep == s.length() - 1) return s;
        if (s.indexOf('_', sep + 1) >= 0) return s;
        if (!SoloCifre(s.substring(0, sep)) || !SoloCifre(s.substring(sep + 1))) return s;
        return s.substring(0, sep) + "-" + s.substring(sep + 1);
    }

    /** @return {@code true} se la stringa non e' vuota ed e' fatta di sole cifre decimali */
    private static boolean SoloCifre(String s) {
        if (s.isEmpty()) return false;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) < '0' || s.charAt(i) > '9') return false;
        return true;
    }

    /**
     * Ordina cronologicamente le righe OKX in formato intermedio a 19 campi e assegna a ciascuna la
     * categoria interna, contando le causali non riconosciute. <b>Non consolida e non scrive nulla.</b>
     *
     * <p>L'ordine cronologico è un prerequisito del raggruppamento: due righe dello stesso scambio devono
     * arrivare consecutive. Il CSV si affidava all'ordinamento lessicografico della riga grezza (l'id era
     * la prima colonna); qui l'ordinamento va fatto esplicitamente su timestamp e, a parità di timestamp,
     * su billId numerico, che in OKX è crescente nel tempo.
     *
     * <p>Le causali non riconosciute (i codici numerici OKX non ancora mappati) restano <b>senza
     * categoria</b> e vengono elencate nel riepilogo dei movimenti sconosciuti, esattamente come fa
     * l'import da CSV: è quell'elenco a dire quali codici restano da decodificare.
     *
     * <p>È estratta da {@link #Ex_OKX_ImportaDaAPI} perché serve <b>anche da sola</b>: quando lo
     * scaricamento OKX torna incompleto non si importa nulla (difetto C13), ma il resoconto delle causali
     * sconosciute va prodotto lo stesso — vedi {@link #Ex_OKX_SoloCausaliSconosciute}. I contatori statici
     * NON vengono azzerati qui: è il chiamante a farlo, perché è lui a sapere se sta iniziando
     * un'importazione o proseguendone una.
     *
     * <p>Le righe vengono modificate <b>sul posto</b> nel campo {@code [3]}: la lista restituita è una
     * nuova lista, ma contiene gli stessi array.
     *
     * @param righe righe in formato intermedio a 19 campi, in ordine qualsiasi
     * @param Mappa_Conversione_Causali mappa causale originale → categoria interna
     * @return le stesse righe, ordinate cronologicamente e con {@code [3]} valorizzato
     */
    static List<String[]> Ex_OKX_OrdinaEClassifica(List<String[]> righe, Map<String, String> Mappa_Conversione_Causali) {
        List<String[]> righeOrdinate = Ex_OKX_Ordina(righe);

        for (String riga[] : righeOrdinate) {
            //Riga portatrice di un fill su derivati (OKXDerivati): la genera il programma, non sta nella mappa causali
            if (OKXDerivati.IsRiga(riga)) {
                riga[3] = OKXDerivati.CATEGORIA;
                continue;
            }
            String MovGenerico = Mappa_Conversione_Causali.get(riga[4]);
            if (MovGenerico == null) {
                AccodaSconosciuti(riga[0] + " " + riga[2] + " " + riga[4] + " " + riga[5] + " " + riga[6] + "\n");
                TrasazioniSconosciute++;
                riga[3] = "";
            } else {
                riga[3] = MovGenerico;
            }
        }
        return righeOrdinate;
    }

    /**
     * L'ordinamento di {@link #Ex_OKX_OrdinaEClassifica}, da solo: per timestamp e, a parità, per billId
     * numerico. Lo usa anche {@link ScartiImport}, che deve raggruppare le righe come l'import senza toccare i
     * contatori dei movimenti sconosciuti.
     *
     * @param righe righe in formato intermedio a 19 campi, in ordine qualsiasi
     * @return una nuova lista con gli stessi array, in ordine cronologico
     */
    static List<String[]> Ex_OKX_Ordina(List<String[]> righe) {
        List<String[]> righeOrdinate = new ArrayList<>(righe);
        righeOrdinate.sort((r1, r2) -> {
            int cmp = r1[0].compareTo(r2[0]);
            if (cmp != 0) return cmp;
            if (Funzioni.isNumeric(r1[14], false) && Funzioni.isNumeric(r2[14], false)) {
                return new BigDecimal(r1[14]).compareTo(new BigDecimal(r2[14]));
            }
            return r1[14].compareTo(r2[14]);
        });
        return righeOrdinate;
    }

    /**
     * Classifica le righe OKX <b>senza importarne nessuna</b> e restituisce l'esito con le sole causali
     * non riconosciute, da mostrare nel resoconto di fine scaricamento.
     *
     * <p>Serve al caso dello scaricamento incompleto (difetto <b>C13</b>): lì non si scrive nulla, perché
     * importare una parte sposterebbe in avanti la data di partenza della corsa successiva e lascerebbe un
     * buco permanente nello storico. Uscire e basta, però, faceva perdere anche l'elenco dei codici
     * {@code type} non ancora decodificati — che è l'unico modo in cui quei codici vengono alla luce, ed è
     * esattamente così che è stato scoperto il {@code type} 30 del conto Trading.
     *
     * <p>Si ferma <b>prima</b> del consolidamento, che non serve a nessuno qui e non è gratis: è lui a
     * scaricare i prezzi mancanti, un processo Node per quotazione.
     *
     * <p>Restituisce {@code null} quando non c'è niente da segnalare, così il resoconto non si apre a
     * vuoto subito dopo l'avviso di scaricamento incompleto ({@code MostraResoconto} ignora il {@code null}).
     *
     * @param righe righe in formato intermedio a 19 campi, in ordine qualsiasi
     * @param Origine exchange di provenienza, per l'intestazione del resoconto
     * @return l'esito con le sole causali sconosciute, oppure {@code null} se non ce ne sono
     */
    public static Esito Ex_OKX_SoloCausaliSconosciute(List<String[]> righe, String Origine) {
        AzzeraContatori();
        Map<String, String> Mappa_Conversione_Causali = Ex_OKX_MappaCausali();
        if (Mappa_Conversione_Causali == null) {
            SegnalaMappaCausaliNonDisponibile(MappeCausali.OKX, null);
            return Esito.daiContatori(Origine);
        }
        Ex_OKX_OrdinaEClassifica(righe, Mappa_Conversione_Causali);
        if (TrasazioniSconosciute == 0) return null;
        //Transazioni/Aggiunte/Scartate restano a zero: nessuna riga e' stata importata, ed e' proprio
        //cio' che il resoconto deve mostrare accanto all'elenco delle sconosciute.
        return Esito.daiContatori(Origine);
    }

    /**
     * Importa i movimenti OKX scaricati via API, già convertiti nel formato intermedio a 19 campi da
     * {@link CcxtInterop#convertOKXBills}. Riusa lo stesso raggruppamento e consolidamento dell'import
     * del CSV ({@link #Ex_OKX_RaggruppaEConsolida}), quindi la classificazione fiscale è identica sulle
     * due strade.
     * <p>La deduplica è fatta sull'ID originale OKX (il {@code billId}, in posizione {@code [24]} del
     * movimento consolidato) confrontato con i movimenti OKX già presenti in {@link Principale#MappaCryptoWallet}:
     * uno scarico incrementale ripetuto sullo stesso periodo non crea doppioni.
     * @param righe righe in formato intermedio a 19 campi, in ordine qualsiasi
     * @return array {@code [movimenti inseriti, movimenti scartati]}
     */
    public static int[] Ex_OKX_ImportaDaAPI(List<String[]> righe) {
        return Ex_OKX_ImportaDaAPI(righe, null);
    }

    /** Come {@link #Ex_OKX_ImportaDaAPI(List)}, con la finestra su cui mostrare il pre-scarico dei prezzi. */
    public static int[] Ex_OKX_ImportaDaAPI(List<String[]> righe, Download progress) {
        AzzeraContatori();
        Map<String, String> Mappa_Conversione_Causali = Ex_OKX_MappaCausali();
        if (Mappa_Conversione_Causali == null) {
            SegnalaMappaCausaliNonDisponibile(MappeCausali.OKX, null);
            return new int[]{0, 0};
        }

        List<String[]> righeOrdinate = Ex_OKX_OrdinaEClassifica(righe, Mappa_Conversione_Causali);
        //I bill scartati perche' sconosciuti si annotano adesso, finche' [2] dice ancora da quale conto
        //vengono: subito sotto diventa "Principale" per tutti. Si registrano solo a scrittura avvenuta.
        List<String[]> Sconosciute = ScartiImport.RigheSconosciute(righeOrdinate);

        //I movimenti scaricati da OKX finiscono tutti sul wallet "Principale": i conti Funding e Trading
        //non sono piu' due portafogli distinti, perche' i giroconti fra l'uno e l'altro sono causali
        //NON CONSIDERARE e non vengono importati. Tenerli separati produceva due wallet fittizi in cui
        //la stessa moneta risultava spezzata senza che nessun movimento ne giustificasse il passaggio.
        //
        //DOVE va fatto: qui, e non in CcxtInterop.convertOKXBills. Il conto di provenienza serve fino a
        //un attimo prima:
        //  - a convertOKXBills, per decodificare i codici "type", che hanno significati diversi sui due
        //    conti (vedi causaleBillOKX);
        //  - a deduplicaBillOKX, che discrimina su [2]+billId per togliere i doppioni delle finestre
        //    temporali sovrapposte, e che gira PRIMA di questa funzione (CcxtInterop.fetchMovimenti);
        //  - al riepilogo delle causali sconosciute qui sopra, che nomina il conto della riga.
        //Se la deduplica venisse spostata dopo questa normalizzazione, un billId del Funding e uno del
        //Trading diventerebbero indistinguibili.
        for (String riga[] : righeOrdinate) {
            riga[2] = WALLET_OKX;
        }

        List<String[]> listaScambiDifferiti = new ArrayList<>();
        List<String[]> listaCompleta = Ex_OKX_RaggruppaEConsolida(righeOrdinate, Mappa_Conversione_Causali, listaScambiDifferiti, progress);

        //INTERROMPI premuto durante il consolidamento, cioe' durante lo scaricamento dei prezzi: si esce
        //senza scrivere nulla. E' l'ultimo punto in cui si puo' farlo in modo pulito, perche' fin qui il
        //consolidamento non tocca MappaCryptoWallet — la prima scrittura e' ScriviListaSuMappaCrypto qui
        //sotto, e ConsolidaMovimentiDifferiti (che invece la modifica sul posto) viene dopo di quella.
        if (Interruzione.Richiesta()) {
            System.out.println("Import OKX: interrotto dall'utente durante il consolidamento, nessun movimento inserito.");
            return new int[]{0, 0};
        }

        //Recupero gli ID OKX già importati per non reinserire movimenti già presenti.
        //Il confronto passa da ChiaveDedupOKX e non dalla stringa grezza: vedi il suo javadoc.
        Map<String, String> MappaIDOKX = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (String Trans[] : Principale.MappaCryptoWallet.values()) {
            if (Trans[3].equalsIgnoreCase("OKX")) {
                MappaIDOKX.put(ChiaveDedupOKX(Trans[24]), "");
            }
        }

        List<String[]> listaDaImportare = new ArrayList<>();
        for (String ElementoLista[] : listaCompleta) {
            if (MappaIDOKX.get(ChiaveDedupOKX(ElementoLista[24])) == null) {
                listaDaImportare.add(ElementoLista);
            }
        }

        //Token e margine di una chiusura che non ha la posizione aperta fra i movimenti non si creano (OKXDerivati)
        listaDaImportare = OKXDerivati.FiltraPerSaldoAperto(listaDaImportare, Principale.MappaCryptoWallet.values());

        int InsScart[] = ScriviListaSuMappaCryptoOKX(listaDaImportare);
        TransazioniAggiunte = InsScart[0];
        TrasazioniScartate = InsScart[1];
        Transazioni = InsScart[0] + InsScart[1];

        //questo lo faccio alla fine perchè vado ad agire direttamente sulla mappa già compilata
        ConsolidaMovimentiDifferiti(listaScambiDifferiti, false);

        //Dopo la scrittura e non prima: un'importazione abbandonata non ha scartato nulla, alla corsa successiva
        //gli stessi bill tornano. Registrati, invece, potranno essere recuperati dal documento quando le
        //mappe li riconosceranno, anche se la data di partenza degli scaricamenti li ha ormai superati.
        if (!AttesaConnessione.Abortita()) {
            ScartiImport.Registra(ScartiImport.ORIGINE_OKX, DocumentoFonteCorrente, Sconosciute);
        }

        //Bill 325 appena arrivati (anche dal recupero degli scarti): abbinati alle ricariche sul wallet della carta
        if (TransazioniAggiunte > 0) OKX_CartaAbbina.Abbina();

        //Derivati: le righe salvate senza il valore del contratto (lettura non riuscita a un import precedente) si completano ora.
        //Il campo dati sta fuori dall'impronta del motore, che non se ne accorgerebbe: il passo del LIFO si rifa' qui
        if (!AttesaConnessione.Abortita() && OKXDerivati.CompletaValoriContratto(Principale.MappaCryptoWallet.values()) > 0) {
            DerivatiLifo.AggiornaRisultati(Principale.MappaCryptoWallet);
            Principale.TabellaCryptodaAggiornare = true;
        }

        if (TransazioniAggiunte > 0) Principale.TabellaCryptodaAggiornare = true;
        return InsScart;
    }


    /**
     * Mappa causale originale Binance → categoria interna, usata dall'import del CSV storico
     * ({@link #Ex_Binance_Importa}, voce {@code Binance_Old} nella finestra di import).
     * <p>Il contenuto è letto da {@code config/importmappe/Binance_Old.json} (vedi {@link MappeCausali}).
     * @return la mappa causale → categoria, case-insensitive, oppure {@code null} se il file non è disponibile
     */
    public static Map<String, String> Ex_Binance_MappaCausali() {
        return MappeCausali.Carica(MappeCausali.BINANCE_OLD);
    }

        /**
     * Importa un file CSV di export Binance: legge le righe, salta le transazioni già presenti in memoria,
     * mappa le causali Binance verso le categorie interne e delega il consolidamento dei movimenti
     * raggruppati per timestamp a {@link #Ex_Binance_Consolida}.
     * @param fileBinance percorso del file CSV Binance da importare
     * @param SovrascriEsistenti se {@code true} sovrascrive i movimenti già presenti con lo stesso ID
     * @param c componente parent per eventuali dialog
     * @param progressb finestra di progresso su cui riportare l'avanzamento
     * @return {@code true} se l'importazione è andata a buon fine, {@code false} in caso di errore di lettura del file
     */
    public static boolean Ex_Binance_Importa(String fileBinance,boolean SovrascriEsistenti,Component c,Download progressb) {
        //Da sistemare problema su prezzi della giornata odierna/precendere che vanno in loop
        //Da sistemare problema con conversione dust su secondi diversi che da problemi
        //Da sistemare problema con il nuovo stakin che non viene conteggiato (FATTO MA NON SO IL RITIRO DALLO STAKING con che causale sarà segnalato) bisognerà fare delle prove
        //mettere almeno 1 secondo di tempo tra una richiesta e l'altra verso banchitalia

        AzzeraContatori();
        List<String[]> listaScambiDifferiti=new ArrayList<>();

        String fileDaImportare = fileBinance;
       // System.out.println(fileBinance);
        Map<String, String> Mappa_Conversione_Causali = Ex_Binance_MappaCausali();
        if (Mappa_Conversione_Causali == null) {
            SegnalaMappaCausaliNonDisponibile(MappeCausali.BINANCE_OLD, c);
            return false;
        }

        //come prima cosa leggo il file csv e lo ordino in maniera corretta (dal più recente)
        //se ci sono movimenti con la stessa ora devo mantenere l'ordine inverso del file.
        //ad esempio questo succede per i dust conversion etc....

        String riga;
        String ultimaData = "";
        List<String> listaMovimentidaConsolidare = new ArrayList<>();
        List<String[]> listaCompleta = new ArrayList<>();
        List<String> righeFile = new ArrayList<>();
            try ( FileReader fire = new FileReader(fileDaImportare);  BufferedReader bure = new BufferedReader(fire);) {

                //in questo modo butto tutto il in un array
                while ((riga = bure.readLine()) != null) {
                    riga=riga.replace("\"", "");//rimuovo le virgolette dal file
                    righeFile.add(riga);
                }
            } catch (FileNotFoundException ex) {
                LoggerGC.ScriviErrore(ex);
            } catch (IOException ex) {
                LoggerGC.ScriviErrore(ex);
            }
            if (progressb != null) progressb.SetMassimo(righeFile.size());
            if (progressb != null) progressb.SetAvanzamento(0);
            int OffSetTimestamp=extractUtcOffsetBinance(fileDaImportare);
            System.out.println("Offset timestamp rilevato dal file di binance : "+OffSetTimestamp);
      /*  int avanzamento=0;
        for (String str : Mappa_MovimentiTemporanea.keySet()) {
            if (progressb != null && progressb.FineThread()){
            //se è stato interrotta la finestra di progresso interrompo il ciclo
                return false;
                }*/
            //System.out.println(righeFile.size());
            for (int w=0;w<righeFile.size();w++){
                if (progressb != null) progressb.avanzamento++;
                if (progressb != null) progressb.SetAvanzamento(progressb.avanzamento);
                if (progressb != null && progressb.FineThread()){
                    //se è stato interrotta la finestra di progresso interrompo il ciclo
                    return false;
                }
                riga=righeFile.get(w);               
                String splittata[] = riga.split(",");
               /*  System.out.println(riga);
                System.out.print(splittata[1]+" : ");
                System.out.println(FunzioniDate.ConvertiDatainLongSecondo(splittata[1]));*/
                if (FunzioniDate.ConvertiDatainLongSecondo(splittata[1]) != 0)// se la riga riporta una data valida allora proseguo con l'importazione
                {
                   // System.out.println(riga);
                   // System.out.println("sono qua");
                    //se trovo movimento con stessa data oppure la data differisce di un solo secondosolo se è un dust conversion allora lo aggiungo alla lista che compone il movimento e vado avanti
                    //ho dovuto aggiungere la parte del secondo perchè quando fa i dust conversion può capitare che ci metta 1 secondo a fare tutti i movimenti
                    String secondo=splittata[1].split(":")[2];
                    int secondoInt=Integer.parseInt(secondo)-1;
                    secondo=String.valueOf(secondoInt);//secondo è secondo meno 1
                    if (secondo.length()==1)secondo="0"+secondo;
                    String DataMeno1Secondo=splittata[1].split(":")[0]+":"+splittata[1].split(":")[1]+":"+secondo;                   
                    if (splittata[1].equalsIgnoreCase(ultimaData)) {
                        listaMovimentidaConsolidare.add(riga);
                    }else if(DataMeno1Secondo.equalsIgnoreCase(ultimaData)&&splittata[3].contains("Small Assets Exchange BNB")||
                            DataMeno1Secondo.equalsIgnoreCase(ultimaData)&&splittata[3].contains("Binance Convert")||
                            DataMeno1Secondo.equalsIgnoreCase(ultimaData)&&splittata[3].contains("Transaction Related")){//SOLO per i dust conversion,binance convert e transaction related
                        listaMovimentidaConsolidare.add(riga);
                        }
                    else //altrimenti consolido il movimento precedente
                    {
                     //   System.out.println(riga);
                        List<String[]> listaConsolidata = Ex_Binance_Consolida(listaMovimentidaConsolidare, Mappa_Conversione_Causali,listaScambiDifferiti,OffSetTimestamp);
                        listaCompleta.addAll(listaConsolidata);

                        //una volta fatto tutto svuoto la lista movimenti e la preparo per il prossimo
                        listaMovimentidaConsolidare = new ArrayList<>();
                        listaMovimentidaConsolidare.add(riga);
                    }
                    ultimaData = splittata[1];

                }

            }
            List<String[]> listaConsolidata = Ex_Binance_Consolida(listaMovimentidaConsolidare, Mappa_Conversione_Causali,listaScambiDifferiti,OffSetTimestamp);
            listaCompleta.addAll(listaConsolidata);

     

        
       int InsScart[]=ScriviListaSuMappaCrypto(listaCompleta,SovrascriEsistenti);
       TransazioniAggiunte=InsScart[0];
        TrasazioniScartate=InsScart[1];
        Transazioni=InsScart[0]+InsScart[1];

       //questo lo faccio alla fine perchè vado ad agire direttamente sulla mappa già compilata
       //assengnado i movimenti aggiuntivi
       ConsolidaMovimentiDifferiti(listaScambiDifferiti,SovrascriEsistenti);
        if (TransazioniAggiunte>0)Principale.TabellaCryptodaAggiornare=true;
        
        
    return true;    
    }
    
    
        
        
        
        
        
    
    /**
     * Inserisce (o sostituisce) un movimento in {@link Principale#MappaCryptoWallet}: se un movimento con lo
     * stesso ID esiste già, prima rimuove le eventuali associazioni di trasferimento che lo coinvolgevano
     * tramite {@link GUI_ClassificazioneMovimento#RiportaTransazioniASituazioneIniziale}, per evitare di
     * lasciare riferimenti incrociati non aggiornati.
     *
     * <p>Il movimento esistente si cerca anche nella forma <b>rinominata</b> dello scambio differito
     * ({@link #IDRinominatoScambioDifferito}): classificando uno scambio differito prelievo e deposito prendono il
     * prefisso {@code 00}/{@code 04} nell'ID, e un reimport con «sovrascrivi esistenti» non li trovava più con l'ID
     * del file e li aggiungeva una seconda volta (bug corretto il 2026-10-05). Ritrovato, lo scambio si annulla come
     * ogni altra classificazione: i generati spariscono, prelievo e deposito tornano all'ID di partenza, e la riga
     * del file prende il posto del movimento. Si contano in {@link #ClassificazioniAnnullate} i movimenti originali
     * che perdono la classificazione: gli altri del gruppo annullato, e il sostituito se la riga del file non porta la
     * stessa classificazione.
     * @param Chiave ID del movimento (chiave nella mappa)
     * @param Valore riga di movimento da inserire
     */
    public static void InserisciMovimentosuMappaCryptoWallet(String Chiave, String[] Valore) {
        InserisciMovimentosuMappaCryptoWallet(Chiave, Valore, false);
    }

    /**
     * Come {@link #InserisciMovimentosuMappaCryptoWallet(String, String[])}.
     * @param Sovrascrivendo {@code true} solo per un'importazione con «sovrascrivi esistenti»: allora il movimento
     *        esistente si cerca anche nella forma rinominata dello scambio differito e nelle altre forme di
     *        {@link FormeImportate}. Negli altri casi il chiamante ha già reso l'ID univoco e la riga è un movimento
     *        nuovo: cercarla in un'altra forma la farebbe prendere per un movimento che ha soltanto lo stesso ID di
     *        partenza, o la stessa chiave, e lo sostituirebbe
     */
    public static void InserisciMovimentosuMappaCryptoWallet(String Chiave, String[] Valore, boolean Sovrascrivendo) {
        InserisciMovimentosuMappaCryptoWallet(Chiave, Valore,
                Sovrascrivendo ? FormeImportate.Indice(java.util.List.<String[]>of(Valore)) : null);
    }

    /**
     * Come {@link #InserisciMovimentosuMappaCryptoWallet(String, String[], boolean)}, con l'indice dei movimenti da
     * sostituire costruito una volta per tutta l'importazione ({@link ScriviListaSuMappaCrypto}).
     * @param Indice non {@code null} solo con «sovrascrivi esistenti»: se l'ID della riga non c'è in archivio, né nella
     *        forma rinominata dello scambio differito, il movimento da sostituire si cerca per ID precedente nello storico
     *        modifiche e per chiave logica (Trasla Orario, Modifica movimento, ID di una versione precedente)
     * @return {@code true} se la riga è un movimento nuovo, oppure sostituisce un movimento che era classificato come
     *         derivato: solo allora l'importazione può classificarla da sé come derivato
     *         ({@link Principale_Derivati#ClassificaAllImportazione}). Una riga che sostituisce un movimento lasciato da
     *         classificare deve restare così (anni già dichiarati)
     */
    static boolean InserisciMovimentosuMappaCryptoWallet(String Chiave, String[] Valore, FormeImportate.Indice Indice) {
       //QUA DOVRO' INSERIRE ANCHE L'EVENTUALE CAMBIO NOME DEL TOKEN
       //PER EVITARE DI FARLO AD OGNI CARICAMENTO DI TABELLA E AUMENTARE LA VELOCITA' MA LO VEDRO' CON CALMA PIU' AVANTI  
       //POSSO ANCHE GESTIRE L'EVENTUALE IDENTIFICAZIONE DI UN TOKEN SCAM (DA VEDERE CON CALMA)
      /*  String AddressUscita=Valore[25];
        String AddressEntrata=Valore[27];
        String Rete = Funzioni.TrovaReteDaID(Chiave);*/

        //Questa funzione inserisce il movimento in mappa ma prima di fare ciò elimina eventuali associazioni sul movimento precedente
        //FASE 1 : VERIFICO SE IL MOVIMENTO ESISTE, anche con l'ID rinominato di uno scambio differito
        String Esistente = Chiave;
        String[] Vecchio = MappaCryptoWallet.get(Chiave);
        if (Indice != null && Vecchio == null) {
            String Rinominato = IDRinominatoScambioDifferito(Chiave);
            Vecchio = Rinominato != null ? MappaCryptoWallet.get(Rinominato) : Indice.Trova(Valore);
            if (Vecchio != null) Esistente = Vecchio[0];
        }
        //Prima dell'annullamento, che svuota il campo 18
        boolean ClassificabileComeDerivato = Vecchio == null || Derivati.HaMarcatore(Vecchio);
        if (Vecchio != null) {
            //Con «sovrascrivi» un movimento che ha già uno storico lo passa alla riga del file, con una voce che conserva
            //il movimento sostituito: da "Versioni precedenti" si vede cosa la sovrascrittura ha scartato. Va fotografato
            //prima dell'annullamento, che svuota la classificazione. Una riga che porta già un lignaggio non si tocca
            if (Indice != null && Valore != null && Valore.length > MovimentiStorico.CAMPO_LIGNAGGIO
                    && Funzioni.noData(Valore[MovimentiStorico.CAMPO_LIGNAGGIO])
                    && !Funzioni.noData(Vecchio[MovimentiStorico.CAMPO_LIGNAGGIO])) {
                Valore[MovimentiStorico.CAMPO_LIGNAGGIO] = Vecchio[MovimentiStorico.CAMPO_LIGNAGGIO];
                MovimentiStorico.AccodaModifica(Vecchio[MovimentiStorico.CAMPO_LIGNAGGIO], Chiave, Esistente,
                        SerializzaRiga(Vecchio), MovimentiStorico.OP_SOVRASCRITTURA);
            }
            //FASE 2 : SE ESISTE IL MOVIMENTO ELIMINA EVENTUALI ASSOCIAZIONI VECCHIE SUL MOVIMENTO DA SOSTITUIRE
            String PartiCoinvolte[] = (Esistente + "," + Vecchio[20]).split(",");
            //Prima dell'annullamento, che svuota il campo 18: si contano i movimenti originali che perdono la
            //classificazione, cioè gli altri del gruppo e il sostituito se la riga del file non la ripete
            for (String ID : PartiCoinvolte) {
                String[] m = ID.isBlank() ? null : MappaCryptoWallet.get(ID);
                if (m == null || Funzioni.noData(m[18]) || "AU".equalsIgnoreCase(m[22])) continue;
                if (m == Vecchio && Valore != null && Valore.length > 18 && Vecchio[18].equals(Valore[18])) continue;
                ClassificazioniAnnullate++;
            }
            //Su uno scambio differito l'annullamento riporta il movimento al suo ID di partenza, cioè Chiave
            RiportaTransazioniASituazioneIniziale(PartiCoinvolte,Esistente);
            //Il sostituito può avere un ID diverso dalla riga del file (spostato, modificato, formato precedente):
            //va tolto, l'annullamento lo ha lasciato nell'array con il suo ID attuale
            if (MappaCryptoWallet.get(Vecchio[0]) == Vecchio) MappaCryptoWallet.remove(Vecchio[0]);
        }
        //Un file o un ripristino delle versioni beta porta ancora "Crypto" sul token di un contratto
        Derivati.NormalizzaTipologia(Valore);
        Derivati.NormalizzaCampo5Margine(Valore);
        MovimentiCrypto.NormalizzaCampo5Commissione(Valore);
        MovimentiCrypto.NormalizzaNomiMonete(Valore);
        MappaCryptoWallet.put(Chiave, Valore);
        return ClassificabileComeDerivato;
    }

    /**
     * L'ID con cui un movimento importato si trova in archivio quando è un estremo di uno scambio differito
     * classificato: lo stesso ID con {@code 00} (prelievo) o {@code 04} (deposito) davanti al secondo segmento, come lo
     * scrive {@link GUI_ClassificazioneMovimento#IDScambioDifferito}. Si accetta solo se quel movimento è davvero un
     * estremo di scambio differito (campo 18), per non confonderlo con un movimento qualunque.
     * @return l'ID rinominato presente in archivio, o {@code null}
     */
    static String IDRinominatoScambioDifferito(String ID) {
        if (ID == null) return null;
        String[] s = ID.split("_");
        if (s.length < 5) return null;
        String[][] Forme = {{"00", "PTW - Scambio Differito"}, {"04", "DTW - Scambio Differito"}};
        for (String[] F : Forme) {
            String Candidato = s[0] + "_" + F[0] + s[1] + "_" + s[2] + "_" + s[3] + "_" + s[4];
            String[] v = MappaCryptoWallet.get(Candidato);
            if (v != null && v.length > 18 && F[1].equals(v[18])) return Candidato;
        }
        return null;
    }
    
    
    /**
     * Mappa causale originale dell'app Crypto.com → categoria interna, usata da {@link #Ex_CDCAPP_Importa}.
     * <p>Il contenuto è letto da {@code config/importmappe/CryptoCom_App.json} (vedi {@link MappeCausali}).
     * @return la mappa causale → categoria, case-insensitive, oppure {@code null} se il file non è disponibile
     */
    public static Map<String, String> Ex_CDCAPP_MappaCausali() {
        return MappeCausali.Carica(MappeCausali.CRYPTOCOM_APP);
    }

    /**
     * Importa un file CSV di export dell'app Crypto.com (wallet crypto): legge le righe, mappa le decine di
     * causali specifiche dell'app (cashback, earn, staking, scambi, trasferimenti, acquisti/vendite) verso le
     * categorie interne e delega il consolidamento a {@link #Ex_CDCAPP_Consolida}.
     * @param fileCDCapp percorso del file CSV Crypto.com App da importare
     * @param SovrascriEsistenti se {@code true} sovrascrive i movimenti già presenti con lo stesso ID
     * @param progressb finestra di avanzamento, può essere {@code null}: avanza una riga del file alla volta
     *        (la parte lenta è la ricerca dei prezzi dentro {@link #Ex_CDCAPP_Consolida}) e il suo Interrompi
     *        abbandona l'importazione senza scrivere nulla, come negli altri import da CSV
     * @return {@code false} se l'importazione è stata interrotta o la mappa causali non è disponibile
     */
    public static boolean Ex_CDCAPP_Importa(String fileCDCapp, boolean SovrascriEsistenti, Download progressb) {
        //Da sistemare problema su prezzi della giornata odierna/precendere che vanno in loop
        //Da sistemare problema con conversione dust su secondi diversi che da problemi
        //Da sistemare problema con il nuovo stakin che non viene conteggiato (FATTO MA NON SO IL RITIRO DALLO STAKING con che causale sarà segnalato) bisognerà fare delle prove
        //mettere almeno 1 secondo di tempo tra una richiesta e l'altra verso banchitalia

        AzzeraContatori();

        String fileDaImportare = fileCDCapp;
        Map<String, String> Mappa_Conversione_Causali = Ex_CDCAPP_MappaCausali();
        if (Mappa_Conversione_Causali == null) {
            SegnalaMappaCausaliNonDisponibile(MappeCausali.CRYPTOCOM_APP, null);
            return false;
        }

        //come prima cosa leggo il file csv e lo ordino in maniera corretta (dal più recente)
        //se ci sono movimenti con la stessa ora devo mantenere l'ordine inverso del file.
        //ad esempio questo succede per i dust conversion etc....
        // Map<String, String[]> Mappa_Movimenti = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        List<String[]> listaCompleta = new ArrayList<>();
        // Map<String, String[]> Mappa_Movimenti = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        String riga;
        String ultimaData = "";
        List<String> listaMovimentidaConsolidare = new ArrayList<>();
        try (FileReader fire = new FileReader(fileDaImportare); BufferedReader bure = new BufferedReader(fire);) {
            List<String> righeFile = new ArrayList<>();

            //in questo modo butto tutto il file in un array che poi verrà riordinato in modo da avere i movimenti in ordine di data
            while ((riga = bure.readLine()) != null) {
                righeFile.add(riga);
            }
            Collections.sort(righeFile);
            Collections.sort(righeFile);

            if (progressb != null) progressb.SetMassimo(righeFile.size());
            for (int w = 0; w < righeFile.size(); w++) {
                if (progressb != null) {
                    //se è stata interrotta la finestra di progresso abbandono senza scrivere nulla
                    if (progressb != null && progressb.FineThread()) return false;
                    if (progressb != null) progressb.SetAvanzamento(w + 1);
                }

                riga = righeFile.get(w);
                //System.out.println(riga);
                String splittata[] = riga.split(",");
                //se non ho almeno 10 colonne vuol dire che mancano dei dati e salto la riga
                if (splittata.length >= 10) {
                    String TipologiaOperazione = Mappa_Conversione_Causali.get(splittata[9]);
                    if (Funzioni_Date_ConvertiDatainLong(splittata[0]) != 0)// se la riga riporta una data valida allora proseguo con l'importazione
                    {
                        //se trovo movimento con stessa data oppure la data differisce di un solo secondosolo se è un dust conversion allora lo aggiungo alla lista che compone il movimento e vado avanti
                        //ho dovuto aggiungere la parte del secondo perchè quando fa i dust conversion può capitare che ci metta 1 secondo a fare tutti i movimenti
                        String data_1 = FunzioniDate.ConvertiDatadaLongAlSecondo(FunzioniDate.ConvertiDatainLongSecondo(splittata[0]) - 1000);

                        if (splittata[0].equalsIgnoreCase(ultimaData)) {
                            listaMovimentidaConsolidare.add(riga);
                        } else if (data_1.equalsIgnoreCase(ultimaData) && TipologiaOperazione != null && TipologiaOperazione.contains("DUST")) {//SOLO per i dust conversion
                            listaMovimentidaConsolidare.add(riga);
                        } else //altrimenti consolido il movimento precedente
                        {
                            List<String[]> listaConsolidata = Ex_CDCAPP_Consolida(listaMovimentidaConsolidare, Mappa_Conversione_Causali);
                            listaCompleta.addAll(listaConsolidata);

                            //una volta fatto tutto svuoto la lista movimenti e la preparo per il prossimo
                            listaMovimentidaConsolidare = new ArrayList<>();
                            listaMovimentidaConsolidare.add(riga);
                        }
                        ultimaData = splittata[0];

                    }
                } else {
                    if (!riga.isBlank()) {
                        AccodaSconosciuti(riga + "\n");
                        TrasazioniSconosciute++;
                    }
                }
            }
            List<String[]> listaConsolidata = Ex_CDCAPP_Consolida(listaMovimentidaConsolidare, Mappa_Conversione_Causali);
            listaCompleta.addAll(listaConsolidata);

        } catch (FileNotFoundException ex) {
            LoggerGC.ScriviErrore(ex);
        } catch (IOException ex) {
            LoggerGC.ScriviErrore(ex);
        }

        int InsScart[]=ScriviListaSuMappaCrypto(listaCompleta,SovrascriEsistenti);
        TransazioniAggiunte=InsScart[0];
        TrasazioniScartate=InsScart[1];
        Transazioni=InsScart[0]+InsScart[1];
        if (TransazioniAggiunte > 0) {
            Principale.TabellaCryptodaAggiornare = true;
        }
        return true;
    }
    
    /** Acceso solo dentro {@link #SoloLettura}: {@link #ScriviListaSuMappaCrypto} raccoglie qui le righe invece di scriverle. */
    private static final ThreadLocal<List<String[]>> RACCOLTA = new ThreadLocal<>();

    /**
     * Le righe che un importatore interno scriverebbe, senza scriverle: niente archivio, niente rete. Serve al controllo
     * del file prima di importarlo ({@link Principale_CaricaFile}). Funziona perché tutti gli importatori da file scrivono solo da
     * {@link #ScriviListaSuMappaCrypto}. <b>Non per le configurazioni JSON</b>: {@link ImportazioneGenerica#importa} dopo la scrittura
     * lavora su tutto l'archivio (giroconti, pool interne), per quelle c'è {@link ProvaConfigurazioneImport#LeggiMovimenti}.
     * I contatori restano quelli della lettura: li azzera chi chiama, dopo averli letti.
     *
     * @param importazione  l'importatore, con l'avanzamento a {@code null}
     * @param prezziSalvati legge i prezzi che il programma ha già, come {@link ProvaConfigurazioneImport#LeggiMovimenti(java.io.File, java.io.File, String, String, boolean)}
     * @return le righe, {@code null} se l'importatore si è fermato
     */
    static List<String[]> SoloLettura(java.util.function.BooleanSupplier importazione, boolean prezziSalvati) {
        List<String[]> righe = new ArrayList<>();
        RACCOLTA.set(righe);
        try {
            return Funzioni.SenzaRete(() -> prezziSalvati ? importazione.getAsBoolean() : Prezzi.SenzaValorizzare(importazione::getAsBoolean)) ? righe : null;
        } finally {
            RACCOLTA.remove();
        }
    }

    /**
     * Inserisce una lista di movimenti già consolidati in {@link Principale#MappaCryptoWallet}, dopo averne
     * reso univoci gli eventuali ID duplicati ({@link #CreaListaConIDUnivoco}) e, se {@code SovrascriEsistenti}
     * è {@code false}, aver filtrato solo i movimenti effettivamente nuovi ({@link #F_ritornaSoloElementiNuovi}).
     * @param lista movimenti consolidati da importare
     * @param SovrascriEsistenti se {@code true} sovrascrive i movimenti già presenti con lo stesso ID, se {@code false} li scarta
     * @return array di 2 interi: {@code [0]} movimenti effettivamente aggiunti, {@code [1]} movimenti scartati
     */
    public static int[] ScriviListaSuMappaCrypto(List<String[]> lista,boolean SovrascriEsistenti){
        return ScriviListaSuMappaCrypto(lista, SovrascriEsistenti, DocumentoFonteCorrente);
    }

    /**
     * Come {@link #ScriviListaSuMappaCrypto(List, boolean)}, ma timbrando esplicitamente nel campo {@code [41]}
     * di ogni movimento l'id del documento di origine.
     *
     * <p>Questo è il punto di strozzatura attraversato da tutti gli importatori da file e dalle due strade
     * CCXT: timbrare qui copre CSV e API in un colpo solo, senza toccare i ~50 punti in cui vengono costruite
     * le righe.
     *
     * @param lista movimenti consolidati da importare
     * @param SovrascriEsistenti se {@code true} sovrascrive i movimenti già presenti con lo stesso ID, se {@code false} li scarta
     * @param IdDocumento id del documento di origine, {@code 0} per non timbrare nulla
     * @return array di 2 interi: {@code [0]} movimenti effettivamente aggiunti, {@code [1]} movimenti scartati
     */
    public static int[] ScriviListaSuMappaCrypto(List<String[]> lista,boolean SovrascriEsistenti,int IdDocumento){
        return ScriviListaSuMappaCrypto(lista, SovrascriEsistenti, IdDocumento, false, null);
    }

    /**
     * Scrittura dello scaricamento API di OKX, gia' privo dei bill presenti in archivio (confronto per billId,
     * {@link #ChiaveDedupOKX}). Il controllo dei doppioni per chiave logica ({@link #F_ritornaSoloElementiNuovi}) resta, ma una
     * riga con un billId non si confronta con le righe di OKX dell'archivio che ne hanno un altro: sono di sicuro un altro bill.
     * Altrimenti due fill dello stesso secondo con la stessa quantita' (token del contratto, commissione) arrivati in due
     * scaricamenti diversi si scontravano e il secondo si perdeva. Vale per i soli derivati ({@link #ConBillOKX}), e verso le righe
     * senza billId (un CSV) la protezione resta.
     */
    static int[] ScriviListaSuMappaCryptoOKX(List<String[]> lista){
        return ScriviListaSuMappaCrypto(lista, false, DocumentoFonteCorrente, false, Importazioni::ConBillOKX);
    }

    /**
     * Scrittura dei token dei contratti creati dai file CSV ({@link DerivatiDaCsv}): chi chiama li ha gia' confrontati con l'archivio per
     * identificativo ({@code [3]} e {@code [24]}). Il confronto per chiave logica li confronta solo con le righe che non sono token, cosi' due
     * esecuzioni dello stesso secondo con la stessa quantita' non si scontrano (come {@link #ConBillOKX}, bug B16).
     */
    static int[] ScriviListaSuMappaCryptoToken(List<String[]> lista){
        return ScriviListaSuMappaCrypto(lista, false, DocumentoFonteCorrente, false,
                v -> DerivatiLifo.IsRigaToken(v) && v.length > 24 && v[24] != null && !v[24].isBlank());
    }

    /**
     * @return {@code true} se il movimento e' un derivato di OKX (token, giroconto, profitto, commissione, funding) e il suo campo 24 e' un
     *         billId (cifre, con l'eventuale suffisso della penale). Solo i derivati: per le altre righe di OKX il confronto resta quello di sempre
     */
    static boolean ConBillOKX(String[] v) {
        if (v == null || v.length <= 24 || v[3] == null || !v[3].equalsIgnoreCase("OKX") || v[24] == null || !Derivati.isDerivato(v)) return false;
        return ChiaveDedupOKX(v[24]).matches("\\d+(-\\d+)?(" + java.util.regex.Pattern.quote(CcxtInterop.SUFFISSO_BILL_PENALE) + ")?");
    }

    /**
     * Scrittura dello scaricamento API di Binance: sovrascrive per ID come ogni scaricamento API, ma una riga che
     * l'archivio contiene già in un'altra forma (tipicamente da un file CSV) non rientra come doppione
     * ({@link RiconciliazioneBinance}). Una riga il cui ID è già in archivio la sostituisce come sempre.
     * @param lista movimenti consolidati scaricati
     * @return come {@link #ScriviListaSuMappaCrypto(List, boolean)}: aggiunti e scartati
     */
    public static int[] ScriviListaSuMappaCryptoRiconciliando(List<String[]> lista){
        return ScriviListaSuMappaCrypto(lista, true, DocumentoFonteCorrente, true, null);
    }

    /**
     * Le righe di uno scaricamento API di Binance che vanno davvero scritte. Una riga che è lo stesso movimento già in
     * archivio (stesso ID e stessa chiave logica: lo stesso scaricamento ripetuto) resta com'è e si sostituisce come sempre,
     * tranne quando il movimento dell'archivio viene da un file CSV: quello si tiene.
     * Ogni altra riga si confronta con l'archivio ({@link RiconciliazioneBinance}) e, se l'archivio ha già quel movimento
     * in un'altra forma (un file CSV), si scarta: il movimento dell'archivio non si tocca mai. Una riga nuova che ha però
     * l'ID di un movimento diverso dell'archivio (le due fonti numerano gli ID allo stesso modo) prende un ID libero:
     * sovrascrivere distruggerebbe un movimento vero.
     */
    private static List<String[]> RiconciliaApiBinance(List<String[]> lista) {
        List<String[]> altre = new ArrayList<>();
        Map<Integer, Boolean> origineCsv = new java.util.HashMap<>();
        for (String[] r : lista) {
            String[] esistente = r != null && r[0] != null ? MappaCryptoWallet.get(r[0]) : null;
            boolean stessoMovimento = esistente != null && r.length >= ColonneTabella && esistente.length >= ColonneTabella
                    && F_buildKeyMovimento(esistente).equals(F_buildKeyMovimento(r));
            //lo stesso movimento già importato da un CSV non si sostituisce con la riga dell'API: si tiene quello
            if (!stessoMovimento || DocumentiFonte.EDaFileCsv(esistente, origineCsv)) altre.add(r);
        }
        RiconciliazioneBinance.Risultato ric = RiconciliazioneBinance.Riconcilia(altre, MappaCryptoWallet.values());
        if (!ric.giaPresenti.isEmpty()) {
            LoggerGC.logInfo("Binance, integrazione CSV/API: " + ric.giaPresenti.size()
                    + " movimenti scartati perché già presenti in un'altra forma " + ric.perMotivo);
        }
        java.util.Set<String[]> scartate = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        scartate.addAll(ric.giaPresenti);
        Map<String, String[]> occupati = null;//mappa + ID in arrivo, creata solo se c'è un ID da cambiare
        for (String[] r : ric.nuove) {
            if (r == null || r[0] == null || MappaCryptoWallet.get(r[0]) == null) continue;
            if (occupati == null) {
                occupati = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
                occupati.putAll(MappaCryptoWallet);
                for (String[] x : lista) if (x != null && x[0] != null) occupati.putIfAbsent(x[0], x);
            }
            String nuovoID = MovimentiCrypto.getIDUnivoco(occupati, r[0]);
            if (nuovoID == null) continue;//formato dell'ID non riconosciuto: resta com'è, come prima
            LoggerGC.logInfo("Binance, integrazione CSV/API: l'ID " + r[0] + " è di un altro movimento, la riga prende " + nuovoID);
            r[0] = nuovoID;
            occupati.put(nuovoID, r);
        }
        List<String[]> restanti = new ArrayList<>();
        for (String[] r : lista) if (!scartate.contains(r)) restanti.add(r);
        return restanti;
    }

    private static int[] ScriviListaSuMappaCrypto(List<String[]> lista,boolean SovrascriEsistenti,int IdDocumento,boolean RiconciliaAltreFonti,
            java.util.function.Predicate<String[]> IdentificatoAParte){
        //===== 0 - IMPORTAZIONE ABBANDONATA PER MANCANZA DI CONNESSIONE: NON SI SCRIVE NULLA =====
        //Meglio non importare che importare senza prezzo. Non scrivere nulla e' anche cio' che rende
        //l'abbandono ripetibile: la prossima esecuzione riparte dallo stesso punto, esattamente come
        //per l'import OKX incompleto (bug C13). Fuori da un'importazione Abortita() e' sempre false.
        if (AttesaConnessione.Abortita()) {
            LoggerGC.ScriviErrore("Importazione abbandonata: connessione assente, "
                    + lista.size() + " movimenti NON scritti");
            PremettiSconosciuti(AVVISO_IMPORT_ABBANDONATO);
            return new int[]{0, 0};
        }

        //===== 1 - CONTROLLA LA LISTA PER VEDERE CHE NON CI SIANO ID DUPLICATI, NEL QUAL CASO LI RENDE UNIVOCI =====
        lista=CreaListaConIDUnivoco(lista);
        if (RACCOLTA.get() != null) {
            RACCOLTA.get().addAll(lista);
            return new int[]{0, 0};
        }
        
        
        int numI = lista.size();
        int ritorno[]=new int[2];
        ritorno[0]=0;//Movimenti Aggiunti
        ritorno[1]=0;//Movimenti Scartati
        
        //===== 2 - SE NON INDICO DI SOVRASCRIVERE GLI ESISTENTI RECUPERO LA LISTA DEI SOLO MOVIMENTI NUOVI =====
        if (!SovrascriEsistenti) {
            lista = Importazioni.F_ritornaSoloElementiNuovi(lista, IdentificatoAParte);
        }
        //Con «sovrascrivi» la deduplica non gira: lo scaricamento API di Binance riconcilia le sue righe con l'archivio
        if (SovrascriEsistenti && RiconciliaAltreFonti) {
            lista = RiconciliaApiBinance(lista);
        }
        ritorno[1] = numI - lista.size();
        
        //Con «sovrascrivi» il movimento da sostituire si cerca anche nelle forme che aveva prima di essere modificato:
        //l'indice si costruisce una volta sola, prima di scrivere, e dà ogni movimento dell'archivio a una riga sola
        FormeImportate.Indice Indice = SovrascriEsistenti ? FormeImportate.Indice(lista) : null;

        //===== 3 - OGNI MOVIMENTO DELLA LISTA VIENE CONTROLLATO ED INSERITO NELLA MAPPACRYPTO
        List<String[]> DerivatiDaClassificare = new ArrayList<>();
        for (String mov[] : lista) {
            //Se non devo sovrascrivere i movimenti e trovo lo stesso id per qualche motivo nella lista allora cambio l'ID e lo rendo univoco           
            if (!SovrascriEsistenti) {
                mov[0]=MovimentiCrypto.getIDUnivoco(MappaCryptoWallet, mov[0]);
            }
            //Timbro il documento di origine. Non sovrascrivo un [41] già valorizzato: chi conosce l'origine
            //esatta di quella riga l'ha già scritta. Il controllo sulla lunghezza è una difesa: se un
            //produttore costruisse righe più corte di ColonneTabella l'accesso diretto lancerebbe a metà import.
            if (IdDocumento>0 && mov!=null && mov.length>41 && DocumentiFonte.IdDaCampo41(mov[41])<=0) {
                mov[41]=DocumentiFonte.ConOrigine(mov[41], String.valueOf(IdDocumento));
            }
            if (mov[0]!=null){
                //Un movimento nuovo marcato come derivato nasce già classificato (decisione dell'utente del 17/11/2026):
                //qui passano tutti gli importatori, da file e da API
                if (InserisciMovimentosuMappaCryptoWallet(mov[0], mov, Indice)) DerivatiDaClassificare.add(mov);
                ritorno[0]++;
            }else{
                ritorno[1]++;
            }
        }
        //Dopo il ciclo: una commissione collegata segue il suo movimento, che può venire dopo di lei nella lista
        Principale_Derivati.ClassificaAllImportazione(DerivatiDaClassificare);
        //Rientri del margine di posizioni aperte con la 1.0.66: alla chiusura del resoconto si propone di abbinarli
        Principale_RientroMargine.RegistraNuovi(DerivatiDaClassificare);
        //Ricariche dei conti ether.fi Cash: il prelievo d'origine (da un exchange, da un wallet) puo' arrivare dopo
        if (ritorno[0] > 0) Trans_EtherFi.Abbina();
        if (ritorno[0] > 0) Trans_MiniPay.Abbina();
        //Trasferimenti fra wallet propri di cui si ha la prova (stesso hash, indirizzi che coincidono): nascono classificati
        if (ritorno[0] > 0) Principale_GirocontiAutomatici.ClassificaDopoImport(lista);
        return ritorno;
    }

        
        
        
    
    
        


        
        
    

    public static boolean Ex_CoinTracking_Importa(String fileCoinTracking, boolean SovrascriEsistenti,
            String Exchange, Component c, boolean PrezzoZero, Download progressb) {

        AzzeraContatori();

        // 1 - Leggo il file CSV, formatto le date e filtro le righe valide
        List<String> lista = new ArrayList<>();
        try (BufferedReader bure = new BufferedReader(new FileReader(fileCoinTracking))) {
            String riga;
            while ((riga = bure.readLine()) != null) {
                riga = riga.replace("\"", "");
                String[] splittata = riga.split(",", -1);

                int indiceData;
                if (splittata.length == 13) {
                    indiceData = 12;
                } else if (splittata.length == 16) {
                    indiceData = 10;
                } else {
                    continue;
                }

                String data = FunzioniDate.Formatta_Data_CoinTracking(splittata[indiceData]);
                if (FunzioniDate.ConvertiDatainLongSecondo(data) == 0) {
                    continue; // riga con data non valida, la scarto
                }

                splittata[indiceData] = data;
                lista.add(String.join(",", splittata));
            }
        } catch (IOException ex) {
            LoggerGC.ScriviErrore(ex);
        }

        // 2 - Ordino la lista per data (dal più vecchio al più recente)
        lista.sort((r1, r2) -> {
            String[] s1 = r1.split(",", -1);
            String[] s2 = r2.split(",", -1);
            long d1 = FunzioniDate.ConvertiDatainLongSecondo(s1[s1.length == 13 ? 12 : 10]);
            long d2 = FunzioniDate.ConvertiDatainLongSecondo(s2[s2.length == 13 ? 12 : 10]);
            return Long.compare(d1, d2);
        });

        // 3 - Scorro la lista, raggruppo per data e consolido i movimenti
        List<String[]> listaCompleta = new ArrayList<>();
        List<String> listaMovimentidaConsolidare = new ArrayList<>();
        String ultimaData = "";

        if (progressb != null) progressb.SetMassimo(lista.size());
        int avanzamento = 0;

        for (String str : lista) {
            if (progressb != null && progressb.FineThread()) {
                return false;
            }

            String[] splittata = str.split(",", -1);
            String data = splittata[splittata.length == 13 ? 12 : 10];

            if (data.equalsIgnoreCase(ultimaData)) {
                listaMovimentidaConsolidare.add(str);
            } else {
                if (!listaMovimentidaConsolidare.isEmpty()) {
                    listaCompleta.addAll(
                            Ex_CoinTracking_ConsolidaMovimenti(listaMovimentidaConsolidare, Exchange, PrezzoZero)
                    );
                }
                listaMovimentidaConsolidare = new ArrayList<>();
                listaMovimentidaConsolidare.add(str);
                ultimaData = data;
            }

            if (progressb != null) progressb.SetAvanzamento(++avanzamento);
        }

        // Consolido l'ultimo gruppo rimasto
        if (!listaMovimentidaConsolidare.isEmpty()) {
            listaCompleta.addAll(
                    Ex_CoinTracking_ConsolidaMovimenti(listaMovimentidaConsolidare, Exchange, PrezzoZero)
            );
        }

        // 4 - Scrivo i risultati
        int[] InsScart = ScriviListaSuMappaCrypto(listaCompleta, SovrascriEsistenti);
        TransazioniAggiunte = InsScart[0];
        TrasazioniScartate = InsScart[1];
        Transazioni = InsScart[0] + InsScart[1];

        if (TransazioniAggiunte > 0) {
            Principale.TabellaCryptodaAggiornare = true;
        }

        return true;
    }

/**
 * Scorre una lista di movimenti consolidati e, per ogni eventuale collisione di ID all'interno della lista
 * stessa, lo rende univoco tramite {@link MovimentiCrypto#getIDUnivoco}.
 * @param listaConsolidata movimenti consolidati da rendere univoci
 * @return la lista con gli ID resi univoci (i movimenti per cui non è stato possibile ottenere un ID valido vengono esclusi)
 */
public static List<String[]> CreaListaConIDUnivoco(List<String[]> listaConsolidata){
 
            List<String[]> ListaUnivoca=new ArrayList<>();
            Map<String, String[]> Mappa_Movimenti = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            int nElementi = listaConsolidata.size();
            for (int i = 0; i < nElementi; i++) {
                String consolidata[] = listaConsolidata.get(i);
                //Questa funzione inserisce l'id in maniera univoca sulla mappa ma non serve
                consolidata[0]=MovimentiCrypto.getIDUnivoco(Mappa_Movimenti, consolidata[0]);
                //System.out.println("--"+consolidata[0]);
                Mappa_Movimenti.put(consolidata[0], consolidata);
                if (consolidata[0]!=null){
                    ListaUnivoca.add(consolidata);
                }
                
            }
            return ListaUnivoca;
}


/**
 * Mappa causale originale del Financial/Tax Report Binance → categoria interna, usata da
 * {@link #Ex_BinanceTaxReport_Importa}.
 * <p>La chiave è la concatenazione delle colonne 2, 3 e 4 del report separate da un punto, quindi
 * contiene punti anche quando una delle tre colonne è vuota (es. {@code "BUY..SPOT"}).
 * <p>Il contenuto è letto da {@code config/importmappe/BinanceFinancialReport.json} (vedi {@link MappeCausali}).
 * @return la mappa causale → categoria, case-insensitive, oppure {@code null} se il file non è disponibile
 */
public static Map<String, String> Ex_BinanceTaxReport_MappaCausali() {
        return MappeCausali.Carica(MappeCausali.BINANCE_FINANCIAL_REPORT);
}

/**
 * Importa un file di Financial/Tax Report Binance: legge le righe secondo il formato specifico del report
 * (con data in fuso CET) e delega il consolidamento dei movimenti a {@link #Ex_BinanceTaxReport_Consolida}.
 * @param fileBinanceTaxReport percorso del file Tax Report Binance da importare
 * @param SovrascriEsistenti se {@code true} sovrascrive i movimenti già presenti con lo stesso ID
 * @param c componente parent per eventuali dialog
 * @param progressb finestra di progresso su cui riportare l'avanzamento
 * @return {@code true} se l'importazione è andata a buon fine, {@code false} in caso di errore di lettura del file
 */
public static boolean Ex_BinanceTaxReport_Importa(String fileBinanceTaxReport,boolean SovrascriEsistenti,Component c,Download progressb ) {
        

   /*
    QUI SOTTO I CAPITESTA DEL FILE FINANCIAL REPORT di BINANCE
    
    0 - ID Movimento
    1 - Data in formato CET es : 2021-01-01-02:00:50
    2 - Tipo generico di movimento (es. Trade, Receive, Send)
    3 - Label (Es. Reward)
    4 - Dettaglio Transazione es. (EARN,SPOT,CRYPTO_DEPOSIT etc....)
    5 - Order Type (Es. LIMIT)
    6 - Qta Uscita
    7 - Moneta Inviata
    8 - Valore in Euro Moneta Inviata
    9 - Indirizzo di Invio
    10 - Qta Ricevuta
    11 - Moneta Ricevuta
    12 - Valore in Euro Monete ricevute
    13 - Indirizzo di ricezione delle Coin
    14 - Qta Fee
    15 - Moneta con cui vengono pagate le fee
    16 - Valore Fee in Euro    
    */
  
 AzzeraContatori();

   Map<String, String> Mappa_Conversione_Causali = Ex_BinanceTaxReport_MappaCausali();
        if (Mappa_Conversione_Causali == null) {
            SegnalaMappaCausaliNonDisponibile(MappeCausali.BINANCE_FINANCIAL_REPORT, c);
            return false;
        }

        String fileDaImportare = fileBinanceTaxReport;

        //come prima cosa salvo il file in un array per conoscerne la lunghezza
        //mi servirà poi per gestire la barra di scorrimento
         String riga;
         List<String> file=new ArrayList<>();
         List<String[]> listaCompleta = new ArrayList<>();
        try ( FileReader fire = new FileReader(fileDaImportare);  BufferedReader bure = new BufferedReader(fire);) {
                while ((riga = bure.readLine()) != null) {
                    file.add(riga);
                }
        } catch (FileNotFoundException ex) {
            LoggerGC.ScriviErrore(ex);
        } catch (IOException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        int NumeroRighe = file.size();
        if (progressb != null) progressb.SetMassimo(NumeroRighe);
        for (int i = 0; i < NumeroRighe; i++) {
            if (progressb != null) progressb.SetAvanzamento(i+1);
            
            riga=file.get(i);
            String splittata[] = riga.split(",",-1); 
                   // System.out.println(splittata.length);
                    if (splittata.length==17){
                        long DataLong=FunzioniDate.ConvertiDataBinanceTaxReportinLong(splittata[1]);
                       // System.out.println(DataLong);
                        //Se DataLong è uguale a zero significa che non è una data valida quindi salto la riga che molto probabilmente è l'intestazione
                        if (DataLong != 0) {
                            //Prima di consolidare mi accerto che il movimento sia gestito nella mappa, se non lo è lo aggiungo ai movimenti
                            //da segnalare come errore (questa cosa è da vedere se è meglio farla in fare da analisi del movimento oppure già ora
                            List<String[]> listaConsolidata = Ex_BinanceTaxReport_Consolida(riga, Mappa_Conversione_Causali);
                            listaCompleta.addAll(listaConsolidata);
                        }else if (i!=0)
                    {
                        AccodaSconosciuti("FORMATO DATA ERRATO : "+riga+"\n");
                        TrasazioniSconosciute++;
                    }
                    }else
                    {
                        AccodaSconosciuti("LUNGHEZZA RIGA ERRATA : "+riga+"\n");
                        TrasazioniSconosciute++;
                    }
        }
        
       
       int InsScart[]=ScriviListaSuMappaCrypto(listaCompleta,SovrascriEsistenti);
       TransazioniAggiunte=InsScart[0];
        TrasazioniScartate=InsScart[1];
        Transazioni=InsScart[0]+InsScart[1];
        if (TransazioniAggiunte>0) 
            Principale.TabellaCryptodaAggiornare=true;
            
        
        return true;
       
                   
                 
            
        
       
        
    }
    
    /**
 * Mappa causale originale Tatax → categoria interna, usata dall'import del CSV Tatax vecchio formato
 * ({@link #Ex_Tatax_Importa}, voce {@code Tatax_Old} nella finestra di import).
 * <p>Il contenuto è letto da {@code config/importmappe/Tatax_Old.json} (vedi {@link MappeCausali}).
 * @return la mappa causale → categoria, case-insensitive, oppure {@code null} se il file non è disponibile
 */
public static Map<String, String> Ex_Tatax_MappaCausali() {
        return MappeCausali.Carica(MappeCausali.TATAX_OLD);
}

    /**
 * Importa un file CSV di export Tatax (formato generico multi-exchange): legge le righe e delega il
 * consolidamento a {@link #ConsolidaMovimentiSingolaRiga}.
 * @param fileTatax percorso del file CSV Tatax da importare
 * @param SovrascriEsistenti se {@code true} sovrascrive i movimenti già presenti con lo stesso ID
 * @param Exchange nome dell'exchange di provenienza dei movimenti nel file
 * @param c componente parent per eventuali dialog
 * @param PrezzoZero se {@code true} assegna prezzo zero ai movimenti senza prezzo invece di provare a recuperarlo
 * @param progressb finestra di progresso su cui riportare l'avanzamento
 * @return {@code true} se l'importazione è andata a buon fine, {@code false} in caso di errore di lettura del file
 */
public static boolean Ex_Tatax_Importa(String fileTatax, boolean SovrascriEsistenti, String Exchange, Component c, boolean PrezzoZero, Download progressb) {

        AzzeraContatori();
        String fileDaImportare = fileTatax;

        Map<String, String> Mappa_Conversione_Causali = Ex_Tatax_MappaCausali();
        if (Mappa_Conversione_Causali == null) {
            SegnalaMappaCausaliNonDisponibile(MappeCausali.TATAX_OLD, c);
            return false;
        }

        //come prima cosa leggo il file csv e lo ordino in maniera corretta (dal più recente)
        //se ci sono movimenti con la stessa ora devo mantenere l'ordine inverso del file.
        //ad esempio questo succede per i dust conversion etc....
        String riga;
        // 1- come prima cosa metto in una mappa il file, in questo modo viene anche ordinato
        Map<String, String[]> Mappa_MovimentiTemporanea = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        try (FileReader fire = new FileReader(fileDaImportare); BufferedReader bure = new BufferedReader(fire);) {
            while ((riga = bure.readLine()) != null) {
                String riga2 = riga;
                riga = riga.replaceAll("\"", "");//toglie le barre, dovrebbero esistere solo nelle date
                String splittata[] = riga.split(",", -1);
                if (splittata.length == 11 && Funzioni.isNumeric(splittata[4], false)) {
                    // Definisci il formato della data
                    // DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
                    String utcDateStr = splittata[2];
                    String Data = FunzioniDate.Formatta_Data_UTC(utcDateStr);
                    if (Data == null) {
                        //In questo caso verrà segnalato lo scarto a fine importazione
                        Data = "2021-01-01 00:00:00";
                        splittata[3] = "FORMATO DATA ERRATO : " + riga2;
                    }

                    String Movimento[] = new String[20];
                    Movimento[0] = Data;//Data
                    Movimento[1] = Exchange;//Wallet Principale
                    Movimento[2] = "Principale";//Wallet Secondario                            
                    Movimento[3] = splittata[3];//Tipologia di Movimento
                    Movimento[4] = splittata[3];//Causale Originale
                    Movimento[5] = splittata[0];//Moneta
                    //Dalla moneta tolgo la tipologia di tatax, voglio vedere solo il nome
                    if (Movimento[5].contains(".STAKING@")) {
                        Movimento[5] = Movimento[5].split(".STAKING@")[0];
                    }
                    if (Movimento[5].contains(".LENDING@")) {
                        Movimento[5] = Movimento[5].split(".LENDING@")[0];
                    }
                    Movimento[6] = splittata[4];//Qta
                    Movimento[7] = splittata[1];//Address Moneta
                    if (Funzioni.isNumeric(splittata[5], false) && !splittata[5].equals("0") && splittata[6].trim().equals("EUR")) {
                        Movimento[8] = new BigDecimal(splittata[5]).toPlainString().replace("-", "");//Valore Originale Euro                      
                    } 
                    else if (Funzioni.isNumeric(splittata[5], false) && !splittata[5].equals("0") && splittata[6].trim().equals("USD")) {
                     //   Movimento[8] = new BigDecimal(splittata[5]).toPlainString().replace("-", "");//Valore Originale Euro 
                        Movimento[8] = Prezzi.CambioUSDEUR(new BigDecimal(splittata[5]).toPlainString().replace("-", ""), Data.split(" ")[0]);
                    }                  
                    else {
                        Movimento[8] = "";
                    }
                    if (Movimento[8]==null)Movimento[8]="";

                    Movimento[9] = "";//ID Originale
                    Movimento[10] = "";//Rete 

                    //Metto il tutto in una mappa in modo che venga anche già ordinato in base alla data
                    if (Mappa_MovimentiTemporanea.get(Data + " " + riga) == null) {
                        Mappa_MovimentiTemporanea.put(Data + " " + riga, Movimento);
                    } else {
                        //se arrivo qua vuol dire che ho trovato un movimento doppio
                        //per cui non devo far altro che sommare le quantità e i prezzi
                        String Mov[] = Mappa_MovimentiTemporanea.get(Data + " " + riga);
                        Movimento[6] = new BigDecimal(Mov[6]).add(new BigDecimal(Movimento[6])).toPlainString();
                        if (!Movimento[8].isBlank()) {
                            Movimento[8] = new BigDecimal(Mov[8]).add(new BigDecimal(Movimento[8])).toPlainString();
                        }
                        Mappa_MovimentiTemporanea.put(Data + " " + riga, Movimento);
                    }
                    //lista.add(riga);
                }
                if ((splittata.length == 7 || splittata.length == 9) && Funzioni.isNumeric(splittata[4], false)) {
                    //QUESTO SERVE PER IL NUOVO FORMATO DI TATAX
                    // Definisci il formato della data
                    // DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
                    String utcDateStr = splittata[2];
                    String Data = FunzioniDate.Formatta_Data_UTC(utcDateStr);
                    if (Data == null) {
                        //In questo caso verrà segnalato lo scarto a fine importazione
                        Data = "2021-01-01 00:00:00";
                        splittata[3] = "FORMATO DATA ERRATO : " + riga2;
                    }

                    String Movimento[] = new String[20];
                    Movimento[0] = Data;//Data
                    Movimento[1] = Exchange;//Wallet Principale
                    Movimento[2] = "Principale";//Wallet Secondario                            
                    Movimento[3] = splittata[3];//Tipologia di Movimento
                    Movimento[4] = splittata[3];//Causale Originale
                    Movimento[5] = splittata[0];//Moneta
                    //Dalla moneta tolgo la tipologia di tatax, voglio vedere solo il nome
                    if (Movimento[5].contains(".STAKING@")) {
                        Movimento[5] = Movimento[5].split(".STAKING@")[0];
                    }
                    if (Movimento[5].contains(".LENDING@")) {
                        Movimento[5] = Movimento[5].split(".LENDING@")[0];
                    }
                    Movimento[6] = splittata[4];//Qta
                    Movimento[7] = splittata[1];//Address Moneta
                    if (Funzioni.isNumeric(splittata[5], false) && !splittata[5].equals("0")) {
                        Movimento[8] = new BigDecimal(splittata[5]).toPlainString().replace("-", "");//Valore Originale Euro
                    } else {
                        Movimento[8] = "";
                    }

                    Movimento[9] = "";//ID Originale
                    Movimento[10] = "";//Rete 

                    //Metto il tutto in una mappa in modo che venga anche già ordinato in base alla data
                    if (Mappa_MovimentiTemporanea.get(Data + " " + riga) == null) {
                        Mappa_MovimentiTemporanea.put(Data + " " + riga, Movimento);
                    } else {
                        //se arrivo qua vuol dire che ho trovato un movimento doppio
                        //per cui non devo far altro che sommare le quantità e i prezzi
                        String Mov[] = Mappa_MovimentiTemporanea.get(Data + " " + riga);
                        Movimento[6] = new BigDecimal(Mov[6]).add(new BigDecimal(Movimento[6])).toPlainString();
                        if (!Movimento[8].isBlank()) {
                            Movimento[8] = new BigDecimal(Mov[8]).add(new BigDecimal(Movimento[8])).toPlainString();
                        }
                        Mappa_MovimentiTemporanea.put(Data + " " + riga, Movimento);
                    }
                    //lista.add(riga);
                }
            }
            //    bure.close();
            //    fire.close();
        } catch (FileNotFoundException ex) {
            LoggerGC.ScriviErrore(ex);
        } catch (IOException ex) {
            LoggerGC.ScriviErrore(ex);
        }

        // System.out.println(Mappa_MovimentiTemporanea.size());
        //Map<String, String[]> Mappa_Movimenti = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        List<String[]> listaCompleta = new ArrayList<>();

        //  String riga;
        String ultimaData = "";
        //Iterator<String> iteratore=Mappa_MovimentiTemporanea.keySet().iterator();
        List<String[]> listaMovimentidaConsolidare = new ArrayList<>();
        if (progressb != null) progressb.SetMassimo(Mappa_MovimentiTemporanea.size());
        int avanzamento = 0;
        for (String splittata[] : Mappa_MovimentiTemporanea.values()) {
            if (progressb != null && progressb.FineThread()) {
                //se è stato interrotta la finestra di progresso interrompo il ciclo
                return false;
            }

            String data = splittata[0];

            if (FunzioniDate.ConvertiDatainLongSecondo(data) != 0)// se la riga riporta una data valida allora proseguo con l'importazione
            {
                // System.out.println(riga);
                //se trovo movimento con stessa data e ora lo aggiungo alla lista che compone il movimento e vado avanti
                if (data.equalsIgnoreCase(ultimaData)) {
                    listaMovimentidaConsolidare.add(splittata);
                } else //altrimenti consolido il movimento precedente
                {
                    //System.out.println(listaMovimentidaConsolidare.size());
                    List<String[]> listaConsolidata = ConsolidaMovimentiSingolaRiga(listaMovimentidaConsolidare, Mappa_Conversione_Causali, "");
                    listaCompleta.addAll(listaConsolidata);

                    //una volta fatto tutto svuoto la lista movimenti e la preparo per il prossimo
                    listaMovimentidaConsolidare = new ArrayList<>();
                    listaMovimentidaConsolidare.add(splittata);
                }
                ultimaData = splittata[0];

            }
            avanzamento++;
            if (progressb != null) progressb.SetAvanzamento(avanzamento);
        }

        List<String[]> listaConsolidata = ConsolidaMovimentiSingolaRiga(listaMovimentidaConsolidare, Mappa_Conversione_Causali, "");
        listaCompleta.addAll(listaConsolidata);

        int InsScart[] = ScriviListaSuMappaCrypto(listaCompleta, SovrascriEsistenti);
        TransazioniAggiunte = InsScart[0];
        TrasazioniScartate = InsScart[1];
        Transazioni = InsScart[0] + InsScart[1];

        if (TransazioniAggiunte > 0) {
            Principale.TabellaCryptodaAggiornare = true;
        }

        return true;

    }
    
    
      /**
       * Mappa causale originale di Crypto.com Exchange → categoria interna, usata da
       * {@link #Ex_CryptoComExchange_Importa}.
       * <p>Il contenuto è letto da {@code config/importmappe/CryptoCom_Exchange.json} (vedi {@link MappeCausali}).
       * @return la mappa causale → categoria, case-insensitive, oppure {@code null} se il file non è disponibile
       */
      public static Map<String, String> Ex_CryptoComExchange_MappaCausali() {
        return MappeCausali.Carica(MappeCausali.CRYPTOCOM_EXCHANGE);
      }

      /**
       * Importa un file CSV di export Crypto.com Exchange (distinto dall'app Crypto.com): legge le righe, mappa
       * le causali specifiche dell'exchange (staking, trading, commissioni, dust conversion, trasferimenti)
       * verso le categorie interne e delega il consolidamento a {@link #ConsolidaMovimentiSingolaRiga}.
       * @param cdcExchange percorso del file CSV Crypto.com Exchange da importare
       * @param SovrascriEsistenti se {@code true} sovrascrive i movimenti già presenti con lo stesso ID
       * @param c componente parent per eventuali dialog
       * @param PrezzoZero se {@code true} assegna prezzo zero ai movimenti senza prezzo invece di provare a recuperarlo
       * @param progressb finestra di progresso su cui riportare l'avanzamento
       * @return {@code true} se l'importazione è andata a buon fine, {@code false} in caso di errore di lettura del file
       */
      public static boolean Ex_CryptoComExchange_Importa(String cdcExchange,boolean SovrascriEsistenti,Component c,boolean PrezzoZero,Download progressb ) {
       
    
  
        AzzeraContatori();        
        String fileDaImportare = cdcExchange;
        String Exchange="Crypto.com Exchange";
        
         Map<String, String> Mappa_Conversione_Causali = Ex_CryptoComExchange_MappaCausali();
        if (Mappa_Conversione_Causali == null) {
            SegnalaMappaCausaliNonDisponibile(MappeCausali.CRYPTOCOM_EXCHANGE, c);
            return false;
        }

        //come prima cosa leggo il file csv e lo ordino in maniera corretta (dal più recente)
        //se ci sono movimenti con la stessa ora devo mantenere l'ordine inverso del file.
        //ad esempio questo succede per i dust conversion etc....
        
         String riga;
        // 1- come prima cosa metto in una mappa il file, in questo modo viene anche ordinato
        Map<String, String[]> Mappa_MovimentiTemporanea = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        try ( FileReader fire = new FileReader(fileDaImportare);  BufferedReader bure = new BufferedReader(fire);) {
                while ((riga = bure.readLine()) != null) {
                    String riga2=riga;
                    riga=riga.replaceAll("\"", "");//toglie le barre, dovrebbero esistere solo nelle date
                    String splittata[] = riga.split(",",-1); 
                    
                    //Se il csv ha 16 campi vuol dire che è il nuovo formato, a noi però i primi 2 campi non servono quindi li escludo
                    if (splittata.length==16){
                        splittata = Arrays.copyOfRange(splittata, 2, 16);
                    }
                    
                    if (splittata.length==14&&Funzioni.isNumeric(splittata[7], false)){//splittata7 è la qta
                        // Definisci il formato della data
                       // DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
                        String utcDateStr = splittata[1];//File delle transazioni
                        String Monet=splittata[4];
                        
                        
                        String Data=FunzioniDate.Formatta_Data_UTC(utcDateStr);

                        //se utcDateStr non è una data (lunghezza minore di 19 e splittata[13] è un numero) vuol dire che sono in presenza dell'estratto mensile 
                        //e non del file delle transazioni quindi cambio le impostazioni per avere a che fare con il nuovo file
                        if (utcDateStr.length()<19&&Funzioni.isNumeric(splittata[13], false))
                        {     
                            Data=FunzioniDate.ConvertiDatadaLongAlSecondo(Long.parseLong(splittata[13])/1000000);
                            Monet=splittata[1];
                        }
                        
                        if (Data==null) {
                            //In questo caso verrà segnalato lo scarto a fine importazione
                            Data="2021-01-01 00:00:00";
                            splittata[3]="FORMATO DATA ERRATO : "+riga2;
                        }
                        //Adesso normalizzo il nome moneta infatti potrebbe essere che crypto.com rinomini es. "AVAX" in "AVAX (staked)"
                        Monet=Monet.replaceAll("\\s*\\([^)]*\\)$", "");
                        /*
                        \\s* → rimuove eventuali spazi prima della parentesi (anche nessuno)
                        \\( → parentesi aperta
                        [^)]* → qualunque testo dentro
                        \\) → parentesi chiusa
                        $ → solo se è alla fine della stringa
                        */
                        //Le monete possono anche essere rinominate da AVAX ad AVAX.staked quindi devo sistemare anche quella casistica
                        Monet=Monet.split("\\.")[0];

                            String Movimento[]=new String[20];
                            Movimento[0]=Data;//Data
                            Movimento[1]=Exchange;//Wallet Principale
                            Movimento[2]="Principale";//Wallet Secondario                            
                            Movimento[3]=splittata[3];//Tipologia di Movimento
                            Movimento[4]=splittata[3];//Causale Originale
                            Movimento[5]=Monet;//Moneta
                            
                            //Sistemo il nome della moneta nel caso si tratti di USD infatti per crypto.com è associata a USDC
                            if (Movimento[5].equalsIgnoreCase("USD_Stable_Coin"))Movimento[5]="USDC";
                            if (Movimento[5].equalsIgnoreCase("USD"))Movimento[5]="USDC";
                            
                            Movimento[6]=splittata[7];//Qta
                            Movimento[7]="";//Address Moneta
                            Movimento[8]="";//Vallre Originale Euro                        
                            Movimento[9]="";//ID Originale
                            Movimento[10]="";//Rete 
                            
                            //Metto il tutto in una mappa in modo che venga anche già ordinato in base alla data
                            if (Mappa_MovimentiTemporanea.get(Data+" "+riga)==null){
                                Mappa_MovimentiTemporanea.put(Data+" "+riga, Movimento);
                                }
                            else{
                                //se arrivo qua vuol dire che ho trovato un movimento doppio
                                //per cui non devo far altro che sommare le quantità e i prezzi
                                String Mov[]=Mappa_MovimentiTemporanea.get(Data+" "+riga);
                                Movimento[6]=new BigDecimal(Mov[6]).add(new BigDecimal(Movimento[6])).toPlainString();
                                if (!Movimento[8].isBlank()) Movimento[8]=new BigDecimal(Mov[8]).add(new BigDecimal(Movimento[8])).toPlainString();
                                Mappa_MovimentiTemporanea.put(Data+" "+riga, Movimento);
                            }
                            //lista.add(riga);
                        }
                }
              } catch (FileNotFoundException ex) {  
            LoggerGC.ScriviErrore(ex);
        } catch (IOException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        

        List<String[]> listaCompleta = new ArrayList<>();
        
      //  String riga;
        String ultimaData = "";
        //Iterator<String> iteratore=Mappa_MovimentiTemporanea.keySet().iterator();
        List<String[]> listaMovimentidaConsolidare = new ArrayList<>();
      if (progressb != null) progressb.SetMassimo(Mappa_MovimentiTemporanea.size());
        int avanzamento=0;
        for (String splittata[] : Mappa_MovimentiTemporanea.values()) {
            if (progressb != null && progressb.FineThread()){
            //se è stato interrotta la finestra di progresso interrompo il ciclo
                return false;
                }

            String data=splittata[0];

            if (FunzioniDate.ConvertiDatainLongSecondo(data) != 0)// se la riga riporta una data valida allora proseguo con l'importazione
            {
                //se trovo movimento con stessa data e ora lo aggiungo alla lista che compone il movimento e vado avanti
                if (data.equalsIgnoreCase(ultimaData)) {
                    listaMovimentidaConsolidare.add(splittata);
                } else //altrimenti consolido il movimento precedente
                {
                    List<String[]> listaConsolidata = ConsolidaMovimentiSingolaRiga(listaMovimentidaConsolidare,Mappa_Conversione_Causali,"cryptocom");
                    listaCompleta.addAll(listaConsolidata);
                    
                    //una volta fatto tutto svuoto la lista movimenti e la preparo per il prossimo
                    listaMovimentidaConsolidare = new ArrayList<>();
                    listaMovimentidaConsolidare.add(splittata);
                }
                ultimaData = splittata[0];
                
            }
            avanzamento++;
             if (progressb != null) progressb.SetAvanzamento(avanzamento);
        }
            
            List<String[]> listaConsolidata = ConsolidaMovimentiSingolaRiga(listaMovimentidaConsolidare,Mappa_Conversione_Causali,"cryptocom");
            listaCompleta.addAll(listaConsolidata);

        int InsScart[]=ScriviListaSuMappaCrypto(listaCompleta,SovrascriEsistenti);
        TransazioniAggiunte=InsScart[0];
        TrasazioniScartate=InsScart[1];
        Transazioni=InsScart[0]+InsScart[1];
        
       
        if (TransazioniAggiunte>0) 
            Principale.TabellaCryptodaAggiornare=true;
            
        
        return true;
       
                   
                 
            
        
       
        
    }
    
    
    
    
        /**
         * Sostituisce con {@code ""} tutti gli elementi {@code null} di un array di stringhe.
         * @param array array da normalizzare (modificato in place)
         * @return lo stesso array passato, con gli elementi {@code null} sostituiti da {@code ""}
         */
        public static String[] RiempiVuotiArray(String[] array){
            for (int i=0;i<array.length;i++) {
                if(array[i]==null){
                    array[i]="";
                }
            }
            return array;
        }
        
        
    
    
    
        /**
         * Serializza l'intera mappa dei movimenti su file (formato CSV a punto e virgola, senza escaping —
         * i {@code ;} nei valori vengono rimossi), sostituendo il file di movimenti esistente. Prima della
         * scrittura rinomina il file precedente come backup: nella cartella {@code Backup/} con timestamp se
         * {@code SalvataggioPermanente} è {@code true}, altrimenti come singolo file di backup temporaneo
         * (sovrascrivendo quello precedente).
         * @param Mappa_Movimenti mappa ID → riga di movimento da salvare
         * @param SalvataggioPermanente se {@code true} crea un backup permanente e timestampato nella cartella {@code Backup/}
         */
        public static void Scrivi_Movimenti_Crypto(Map<String, String[]> Mappa_Movimenti,boolean SalvataggioPermanente) {
            
        File f = new File(VarStatiche.getFile_CryptoWallet());
        File f2 = new File(VarStatiche.getCartellaProfilo()+"/movimenti.crypto.backup");
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
            LocalDateTime now = LocalDateTime.now();
            String DataOra=now.format(formatter);
        if (SalvataggioPermanente)f2 = new File(VarStatiche.getCartellaProfilo()+"/Backup/movimenti.crypto.backup."+DataOra);
    if(f.exists()){
        if(f2.exists())f2.delete();
        f.renameTo(f2);
    }
         try { 
            FileWriter w=new FileWriter(VarStatiche.getFile_CryptoWallet());
            BufferedWriter b=new BufferedWriter (w);
       for (String[] v : Mappa_Movimenti.values()) {
           b.write(SerializzaRiga(v)+"\n");
       }
       b.close();
       w.close();
       //Lo storico delle modifiche si riversa SOLO qui, e solo dopo che il file dei movimenti è stato
       //chiuso senza errori: se la scrittura fallisce, l'IOException salta questa riga e il buffer
       //resta intatto per il tentativo successivo, invece di raccontare una modifica che su disco non
       //c'è. Per lo stesso motivo la chiamata sta QUI dentro e non nei chiamanti: così non può essere
       //dimenticata da un futuro quinto punto che salvi i movimenti.
       MovimentiStorico.SalvaBuffer(Mappa_Movimenti);
       //Stessa logica, stesso istante: un documento la cui cancellazione è stata accodata (documento +
       //movimenti eliminati insieme, vedi Principale_DocumentiFonte) diventa davvero cancellato solo
       //quando i movimenti smettono di essere provvisori, cioè qui.
       DocumentiFonte.SalvaBuffer(Mappa_Movimenti);
       //E le letture dei wallet arrivate in fondo: valgono solo se i movimenti che hanno trovato sono stati salvati
       ScarichiWallet.SalvaBuffer(Mappa_Movimenti);
       //E i dati dei piani delle piattaforme fallite, che vanno insieme alle righe delle loro procedure
       FallimentiPiattaforme.SalvaBuffer();
       //Da qui i movimenti in memoria sono quelli del file: l'avviso «da salvare» riparte da zero
       MovimentiDaSalvare.Fotografa(Mappa_Movimenti.values());
    }catch (IOException ex) {
                   LoggerGC.ScriviErrore(ex);
               }
    }

        /**
         * Serializza una riga di movimento nel formato del file {@code movimenti.crypto.db}: campi
         * separati da {@code ;}, senza escaping — gli eventuali {@code ;} presenti nei valori vengono
         * <b>rimossi</b>, perché romperebbero il file.
         *
         * <p>Lo stesso vale per i ritorni a capo ({@code \n}, {@code \r}): il file si rilegge con
         * {@code readLine()}, quindi un a capo dentro un campo spezzerebbe il movimento in due righe, la
         * prima completata in silenzio con campi vuoti e la seconda letta come un movimento a sé. Nella
         * nota (campo 21) diventano {@code <br>}, come fanno le finestre delle note, negli altri campi uno
         * spazio. Possono arrivare da testi che il programma non controlla, per esempio nome e simbolo di
         * un token letti dalla blockchain.</p>
         *
         * <p>Logica estratta da {@link #Scrivi_Movimenti_Crypto}, dove era in linea, per poterla
         * riusare nello storico delle modifiche ({@link MovimentiStorico}).</p>
         *
         * @param v riga di movimento, anche più corta di {@link #ColonneTabella}
         * @return la riga serializzata, senza il {@code ;} finale
         */
        public static String SerializzaRiga(String[] v) {
            StringBuilder riga = new StringBuilder();
            for (int i = 0; i < v.length; i++) {
                String v1 = v[i] == null ? "" : v[i];
                if (v1.indexOf('\n') >= 0 || v1.indexOf('\r') >= 0) {
                    String aCapo = i == 21 ? "<br>" : " ";
                    v1 = v1.replace("\r\n", aCapo).replace("\r", aCapo).replace("\n", aCapo);
                }
                riga.append(v1.replace(";", "")).append(";");
            }
            //Tolgo l'ultimo ";" in quanto superfluo
            if (riga.length() > 0) riga.setLength(riga.length() - 1);
            return riga.toString();
        }

        /**
         * Inverso di {@link #SerializzaRiga}: rilegge una riga serializzata riportandola a
         * {@link #ColonneTabella} campi, con lo stesso padding usato per le righe corte caricate dal
         * file dei movimenti.
         *
         * <p>Non è un round-trip perfetto, e non può esserlo: i {@code ;} eventualmente presenti nei
         * valori sono già stati persi in scrittura.</p>
         *
         * @param Riga la riga serializzata, eventualmente {@code null}
         * @return array di {@link #ColonneTabella} elementi, mai {@code null}, senza celle {@code null}
         */
        public static String[] DeserializzaRiga(String Riga) {
            String[] Campi = (Riga == null ? "" : Riga).split(";", -1);
            String[] v = new String[ColonneTabella];
            System.arraycopy(Campi, 0, v, 0, Math.min(Campi.length, ColonneTabella));
            return RiempiVuotiArray(v);
        }
        
    
    /**
     * Converte una {@link TransazioneDefi} (raggruppamento di token entrati/usciti di una singola transazione
     * DeFi/CEX) nelle righe di movimento standard dell'applicazione, in base al tipo identificato tramite
     * {@link TransazioneDefi#IdentificaTipoTransazioneCEX} (deposito, prelievo o scambio), assegnando a
     * ciascun token il peso calcolato da {@link TransazioneDefi#AssegnaPesiaPartiTransazione} per ripartire
     * proporzionalmente il valore complessivo tra le monete coinvolte.
     * @param Scambio la transazione DeFi/CEX da convertire
     * @param data data/ora della transazione, già formattata
     * @param WalletPrincipale nome del wallet/exchange principale su cui registrare i movimenti
     * @param WalletID identificativo del wallet/sottowallet
     * @return la lista di righe di movimento generate, oppure lista vuota se la transazione non contiene token
     */
    public static List<String[]> RitornaScambi(TransazioneDefi Scambio,String data,String WalletPrincipale,String WalletID) {
        List<String[]> lista=new ArrayList<>();
        if (!Scambio.isEmpty()) {
            //System.out.println("scambioooooooo");
            String TipoScambio = Scambio.IdentificaTipoTransazioneCEX();
            Scambio.AssegnaPesiaPartiTransazione();
            Map<String, ValoriToken> MappaTokenUscita = Scambio.RitornaMappaTokenUscita();
            Map<String, ValoriToken> MappaTokenEntrata = Scambio.RitornaMappaTokenEntrata();
            //Se il tipo scambio è disverso da scambio vuol dire che c'è un errore e lo segnalo

            if (TipoScambio.equalsIgnoreCase("Deposito")) {
                int i = 1;
                //int totMov = MappaTokenEntrata.size();
                for (ValoriToken tokenE : MappaTokenEntrata.values()) {
                    Moneta MDeposito = tokenE.ConvertiInMoneta();
                    Long TimeStamp = FunzioniDate.ConvertiDatainLongSecondo(data);

                    String RT[];

                    String FontePrezzo = MDeposito.getFontePrezzo();

                    RT = MovimentiCrypto.creaMovimento(MDeposito, null,
                            WalletPrincipale, tokenE.WalletSecondario,
                            TimeStamp,
                            MDeposito.Prezzo, FontePrezzo,
                            i, 1, null, null, "A", tokenE.IDTransazione, null, WalletID);

                    if (RT != null) {
                        lista.add(RT);
                        RT[7] = tokenE.CausaleOriginale;
                    }
                    i++;
                }
            } else if (TipoScambio.equalsIgnoreCase("Prelievo")) {

                int i = 1;
                //int totMov = MappaTokenUscita.size();
                for (ValoriToken tokenU : MappaTokenUscita.values()) {
                    Moneta MPrelievo = tokenU.ConvertiInMoneta();
                    long TimeStamp = FunzioniDate.ConvertiDatainLongSecondo(data);
                    String RT[];
                    String FontePrz = MPrelievo.getFontePrezzo();
                    RT = MovimentiCrypto.creaMovimento(MPrelievo, null, WalletPrincipale, tokenU.WalletSecondario, 
                            TimeStamp, MPrelievo.Prezzo, FontePrz, i, 1, null, null, "A", tokenU.IDTransazione, null, WalletID);
                    if (RT != null) {
                        RT[7] = tokenU.CausaleOriginale;
                        lista.add(RT);
                    }
                    i++;

                }

            } else if (TipoScambio.equalsIgnoreCase("Scambio")) {
                int i = 1;
                //int totMov = MappaTokenEntrata.size() * MappaTokenUscita.size();

                for (ValoriToken tokenE : MappaTokenEntrata.values()) {
                    for (ValoriToken tokenU : MappaTokenUscita.values()) {
                        String QuantitaEntrata = new BigDecimal(tokenE.Qta).multiply(new BigDecimal(tokenU.Peso)).stripTrailingZeros().toPlainString();
                        BigDecimal PrezzoEntrata = new BigDecimal(tokenE.Prezzo).multiply(new BigDecimal(tokenU.Peso));
                        String QuantitaUscita = new BigDecimal(tokenU.Qta).multiply(new BigDecimal(tokenE.Peso)).stripTrailingZeros().toPlainString();
                        BigDecimal PrezzoUscita = new BigDecimal(tokenU.Prezzo).multiply(new BigDecimal(tokenE.Peso));

                        Moneta M1 = new Moneta();
                        M1.InserisciValori(tokenU.Moneta, QuantitaUscita, tokenU.MonetaAddress, tokenU.Tipo);
                        M1.InfoPrezzo = tokenU.InfoPrezzo;
                        //M1.Prezzo = PrezzoUscita.stripTrailingZeros().toPlainString();
                        M1.SetPrezzo(PrezzoUscita.stripTrailingZeros().toPlainString());

                        Moneta M2 = new Moneta();
                        M2.InserisciValori(tokenE.Moneta, QuantitaEntrata, tokenE.MonetaAddress, tokenE.Tipo);
                        M2.InfoPrezzo = tokenE.InfoPrezzo;
                        //M2.Prezzo = PrezzoEntrata.stripTrailingZeros().toPlainString();
                        M2.SetPrezzo(PrezzoEntrata.stripTrailingZeros().toPlainString());
                      /*  if (M1.GetNome().equals("BURGER")||M2.GetNome().equals("BURGER"))
                            System.out.println(M1.GetNome()+"."+M1.Prezzo+"."+M1.InfoPrezzo.prezzoQta+" - "+M2.GetNome()+"."+M2.Prezzo+"."+M2.InfoPrezzo.prezzoQta);
*/
                        long TimeStamp = FunzioniDate.ConvertiDatainLongSecondo(data);
                        String RT[];

                        //Questa parte non è il massimo della precisione ma può andare difficile che si sbagli la fonte
                        String FontePrz = M2.getFontePrezzo();
                        if (FontePrz == null) {
                            FontePrz = M1.getFontePrezzo();
                        }
                        
                        //=== sono sequenze speciali che servono per personalizzare il walletID in certi casi===
                        if (WalletID!=null){
                            //Sostituisco $IDU$ con l'id della transazione in uscita
                            WalletID=WalletID.replace("$IDU$", tokenU.IDTransazione);
                            //Sostituisco $IDE$ con l'id della transazione in entrata
                            WalletID=WalletID.replace("$IDE$", tokenE.IDTransazione);
                        }
                        
                        RT = MovimentiCrypto.creaMovimento(M1, M2,
                                WalletPrincipale, tokenE.WalletSecondario,
                                TimeStamp, null, FontePrz, i, 1, null, null, "A", tokenU.IDTransazione + "-" + tokenE.IDTransazione, 
                                null, WalletID);
                        if (RT != null) {
                            RT[7] = tokenU.CausaleOriginale + " - " + tokenE.CausaleOriginale;
                            lista.add(RT);
                        }
                        i++;
                        // }
                    }
                }

            } else {
                //se arrivo qua non so che movimento sia
                AccodaSconosciuti("Errore su un movimento del " + data + " - " + TipoScambio + "\n");
                TrasazioniSconosciute++;
            }
        }
        
        //Se ci sono degli id duplicati questa funzione li rende univoci                
        lista=CreaListaConIDUnivoco(lista);  
        return lista;

    }
        
         /**
 * Consolida le righe grezze già categorizzate dell'app Crypto.com ({@link #Ex_CDCAPP_Importa}) in movimenti
 * completi nel formato standard dell'applicazione, raggruppando le righe con lo stesso timestamp/transazione
 * (scambio, trasferimento, reward, ecc.) secondo le categorie in {@code Mappa_Conversione_Causali}.
 * @param listaMovimentidaConsolidare righe grezze del CSV, già filtrate e in formato intermedio
 * @param Mappa_Conversione_Causali mappa causale originale → categoria interna
 * @return la lista di righe di movimento consolidate nel formato standard dell'applicazione
 */
public static List<String[]> Ex_CDCAPP_Consolida(List<String> listaMovimentidaConsolidare,Map<String, String> Mappa_Conversione_Causali){
         //PER ID TRANSAZIONE QUESTI SONO GLI ACRONIMI
         //TI=Trasferimento Interno
         //TC=Trasferimento Criptoattività          -> non dovrebbe essere utilizzato
         //DC=Deposito Criptoattività
         //PC=Prelievo Criptoattività
         //DF=Deposito Fiat
         //PF=Prelievo Fiat
         //SF=Scambio Fiat                          -> Non utilizzato
         //TF=Trasferimento Fiat                    -> non dovrebbe essere utilizzato
         //AC=Acquisto Criptoattività (con FIAT)
         //VC=Vendita Criptoattività (per FIAT)
         //SC=Scambio Criptoattività
         //AN=Acquisto NFT (con fiat o crypto)  //non più utilizzata, viene utilizzata la stessa nomenclatura delle crypto essendo entrambe criptoattività
         //VN=Vendita NFT (per Fiat o Crypto)   //non più utilizzata, viene utilizzata la stessa nomenclatura delle crypto essendo entrambe criptoattività
         //SN=Scambio NFT                       //non più utilizzata, viene utilizzata la stessa nomenclatura delle crypto essendo entrambe criptoattività
         //RW=Staking/caschback/airdrop etc....
         //CM=Commissioni/Fees
         
         List<String[]> lista=new ArrayList<>();
         TransazioneDefi Scambio=new TransazioneDefi(); 
         TransazioneDefi ScambioLock=new TransazioneDefi(); 
         int numMovimenti=listaMovimentidaConsolidare.size();
                        String data="";
                        for (int k=0;k<numMovimenti;k++){
                            String RT[];
                            String movimento=listaMovimentidaConsolidare.get(k);
                            String movimentoSplittato[]=movimento.split(",");
                            data=movimentoSplittato[0];
                            data=FunzioniDate.Formatta_Data_UTC(data);
                            long Datalong=0;
                            
                            
                            //===== ASSEGNO LE MONETE =====
                            Moneta M1=new Moneta();
                            M1.Moneta=movimentoSplittato[2];
                            M1.Qta=movimentoSplittato[3];
                            M1.AssegnaTipoAuto();
                            Moneta M2=new Moneta();
                            M2.Moneta=movimentoSplittato[4];
                            M2.Qta=movimentoSplittato[5];
                            M2.AssegnaTipoAuto();
                            
                            //===== VERIFICO SE IL CSV MI FORNISCE I PREZZI =====
                            String valoreEuro = null;
                            String FontePrezzo=null;
                            if (movimentoSplittato[9].trim().equalsIgnoreCase("viban_purchase")) {
                                if (movimentoSplittato[2].trim().equalsIgnoreCase("EUR")) {
                                    valoreEuro = movimentoSplittato[3];                                   
                                    FontePrezzo= "CSV";
                                } else if (movimentoSplittato[2].trim().equalsIgnoreCase("USD")) {
                                    valoreEuro = Prezzi.CambioUSDEUR(movimentoSplittato[3], data.split(" ")[0]);
                                    FontePrezzo = "CSV";
                                }

                            } else {
                                if (movimentoSplittato[6].trim().equalsIgnoreCase("EUR")) {
                                    valoreEuro = movimentoSplittato[7];
                                    FontePrezzo = "CSV";
                                } else if (movimentoSplittato[6].trim().equalsIgnoreCase("USD")) {
                                    valoreEuro = Prezzi.CambioUSDEUR(movimentoSplittato[7], data.split(" ")[0]);
                                    FontePrezzo = "CSV";
                                }
                            }
                            M1.setFontePrezzo(FontePrezzo);
                            M2.setFontePrezzo(FontePrezzo);
         
                            //===== SE LA DATA NON E' CORRETTA SCARTO LA RIGA (MovimentoConvertito==null) =====
                            String movimentoConvertito=Mappa_Conversione_Causali.get(movimentoSplittato[9]);
                            if (data==null) {
                                movimentoConvertito=null;
                                movimento="FORMATO DATA ERRATO : "+movimento;
                            }
                            else
                            {
                                Datalong=FunzioniDate.ConvertiDatainLongSecondo(data);
                             //   String inputValue = "2012-08-15T22:56:02.038Z";

                                // Se il CSV non fornisce un controvalore EUR/USD (blocco sopra), il prezzo
                                // arriverebbe a creaMovimento null e questo ricadrebbe sul proprio calcolo
                                // interno usando "Crypto.com App" (il Wallet passato piu' sotto, letterale in
                                // ogni ramo di questa funzione) come fonte - stringa che non trova mai
                                // l'exchange "cryptocom" nella cache prezzi. Calcolando qui il prezzo con la
                                // fonte esplicita, valoreEuro/FontePrezzo (gia' passati a ogni creaMovimento
                                // di questa funzione) portano la preferenza corretta senza toccare il Wallet.
                                if (valoreEuro == null) {
                                    Prezzi.InfoPrezzo ipCdc = Prezzi.DammiPrezzoInfoTransazione(M1, M2, Datalong, null, "cryptocom");
                                    if (ipCdc != null) {
                                        valoreEuro = ipCdc.prezzoQta.toPlainString();
                                        FontePrezzo = ipCdc.Fonte;
                                        M1.setFontePrezzo(FontePrezzo);
                                        M2.setFontePrezzo(FontePrezzo);
                                    }
                                }
                            }

                           // System.out.println(movimentoSplittato[9]);
                           if (movimentoConvertito==null)
                                {
                                //   System.out.println("Errore in importazione da CDCAPP csv: "+movimento);
                                   AccodaSconosciuti(movimento+"\n");
                                   TrasazioniSconosciute++;
                                }
                           else if (movimentoConvertito.trim().equalsIgnoreCase("CASHBACK")||
                                    movimentoConvertito.trim().equalsIgnoreCase("STAKING REWARD")||
                                    movimentoConvertito.trim().equalsIgnoreCase("EARN")||
                                    movimentoConvertito.trim().equalsIgnoreCase("REWARD")||
                                    movimentoConvertito.trim().equalsIgnoreCase("ALTRE-REWARD"))
                            {
                                
                                 RT = MovimentiCrypto.creaMovimento(M1, null,
                                        "Crypto.com App", "Crypto Wallet",
                                        Datalong, valoreEuro, FontePrezzo, k + 1, 1, null, null, "A",
                                        null, movimentoConvertito, "CDCAPP");
                                 if (RT!=null){
                                        RT[7] = movimentoSplittato[9] + "(" + movimentoSplittato[1] + ")"; 
                                        RT[14] = movimentoSplittato[6] + " " + movimentoSplittato[7];
                                        lista.add(RT);
                                 }else{
                                     AccodaSconosciuti(movimento+"\n");
                                     TrasazioniSconosciute++;
                                 }
                                
                            }
                           else if (movimentoConvertito.trim().equalsIgnoreCase("ACQUISTO CRYPTO"))
                            {
                                
                                //===== AGGIUNGO IL TRASFERIMENTO FIAT =====    
                                Moneta MFiat=new Moneta();
                                MFiat.Tipo="FIAT";
                                String PrezzoCSVOri;
                                if (movimentoSplittato[9].trim().equalsIgnoreCase("viban_purchase")){
                                    MFiat.Moneta=movimentoSplittato[2];
                                    MFiat.Qta=new BigDecimal(movimentoSplittato[3]).abs().toPlainString();
                                    PrezzoCSVOri=movimentoSplittato[2]+" "+movimentoSplittato[3];
                                }else{
                                    MFiat.Moneta="EUR";
                                    MFiat.Qta=valoreEuro;
                                    //Attenzione che c'è il rischio che il valore sia nullo,se non lo è questa verrà scartata dal sistema
                                    PrezzoCSVOri=movimentoSplittato[6]+" "+movimentoSplittato[7];
                                
                                }
                                //Se sono del crypto basket non devo aggiungere nessun movimento di deposito
                                if (!movimentoSplittato[9].contains("crypto_basket")) {
                                    
                                }
                                
                               //Particolarità se acquisti relativi Crypto Basket
                                if (movimentoSplittato[9].contains("crypto_basket")) {
                                    
                                    RT = MovimentiCrypto.creaMovimento(M1, M2,
                                            "Crypto.com App", "Crypto Basket",
                                            Datalong, valoreEuro, FontePrezzo, k + 1, 2, null, null, "A",
                                            null, movimentoConvertito, "CDCAPP.B");
                                    if (RT!=null){
                                        RT[7] = movimentoSplittato[9] + "(" + movimentoSplittato[1] + ")";
                                        RT[14] = PrezzoCSVOri;
                                        lista.add(RT);
                                    }else{
                                        AccodaSconosciuti(movimento+"\n");
                                        TrasazioniSconosciute++;
                                    }
                                    
                                    
                                    //SE E' UN MOVIMENTO DI ACQUISTO DI UN MOVIMENTO "sale" dal Wallet Basket devo creare anche un movimento interno
                                //Per spostare i token dal wallet Basket al Crypto Wallet
                                //Questo perchè nel momento in cui acquisto la crypto scelta poi questa viene riportata nel cryptowallet
                                //In sostanza accade quando chiudo i wallet
                                    if (movimentoSplittato[9].contains("sale")){
                                        String ExchangeID = "CDCAPP";
                                        String WalletPartenza = "Crypto Basket";
                                        String WalletDestinazione = "Crypto Wallet";
                                        Moneta MT=M1.ClonaMoneta();
                                        MT.Qta="-"+Funzioni.TogliSegno(MT.Qta);
                                        RT = MovimentiCrypto.creaMovimento(MT, null,
                                            "Crypto.com App", WalletPartenza,
                                            Datalong, valoreEuro, FontePrezzo, k + 1, 1, null, null, "A",
                                            null, "TRASFERIMENTO INTERNO", ExchangeID);
                                        RT[7] = movimentoSplittato[9] + "(" + movimentoSplittato[1] + ")";
                                        RT[14] = PrezzoCSVOri;
                                        lista.add(RT);
                                        
                                        MT.Qta=Funzioni.TogliSegno(MT.Qta);
                                        RT = MovimentiCrypto.creaMovimento(MT, null,
                                            "Crypto.com App", WalletDestinazione,
                                            Datalong, valoreEuro, FontePrezzo, k + 1, 2, null, null, "A",
                                            null, "TRASFERIMENTO INTERNO", ExchangeID);
                                        if (RT!=null){
                                            RT[7] = movimentoSplittato[9] + "(" + movimentoSplittato[1] + ")";
                                            RT[14] = PrezzoCSVOri;
                                            lista.add(RT);
                                        }else{
                                            AccodaSconosciuti(movimento+"\n");
                                            TrasazioniSconosciute++;
                                        }
                                        
                                    }

                                } else {// NON CRYPTO BASKET
                                    
                                    
                                    
                                    boolean AggiungoFIAT=true;

                                    //recurring_buy_order scrive la valuta pagata con importo positivo (EUR,70.00,BTC,...),
                                    //viban_purchase la scrive negativa: con due monete in ingresso creaMovimento ritorna null
                                    if (M2.Moneta != null && !M2.Moneta.isBlank() && !Funzioni.isNegativo(M1.Qta) && !Funzioni.isNegativo(M2.Qta)) {
                                        M1.InvertiQta();
                                    }

                                    //=== MOVIMENTO DI SCAMBIO ====
                                    RT = MovimentiCrypto.creaMovimento(M1, M2,
                                            "Crypto.com App", "Crypto Wallet",
                                            Datalong, valoreEuro, FontePrezzo, k + 1, 2, null, null, "A",
                                            null, movimentoConvertito, "CDCAPP");
                                    if (RT!=null){
                                        //Forzo il fatto che sia un acquisto crypto
                                        String[] parts = RT[0].split("_");
                                        //Se risulta come deposito crypto lo forzo come acquisto
                                        if (parts[4].equals("DC")){
                                            AggiungoFIAT=false;
                                            parts[4]="AC";
                                            RT[0] = String.join("_", parts);
                                            RT[5] = "ACQUISTO CRYPTO";
                                        }
                                        RT[7] = movimentoSplittato[9] + "(" + movimentoSplittato[1] + ")";
                                        RT[14] = PrezzoCSVOri;
                                        lista.add(RT);
                                    }else{
                                        //senza lo scambio l'arrivo delle FIAT resterebbe un deposito orfano
                                        AggiungoFIAT=false;
                                        AccodaSconosciuti(movimento+"\n");
                                        TrasazioniSconosciute++;
                                    }

                                    //=== AGGIUNGO MOVIMENTO DI ARRIVO DELLE FIAT ===
                                    //Aggiungo FIAT se nel movimento precedente ci sono FIAT altrimenti no
                                    if (AggiungoFIAT){
                                    RT = MovimentiCrypto.creaMovimento(MFiat, null,
                                            "Crypto.com App", "Crypto Wallet",
                                            Datalong, valoreEuro, FontePrezzo, k + 1, 1, null, null, "A",
                                            null, movimentoConvertito, "CDCAPP");
                                    if (RT!=null){
                                        RT[7] = movimentoSplittato[9] + "(" + movimentoSplittato[1] + ")";
                                        RT[14] = PrezzoCSVOri;
                                        lista.add(RT);
                                    }else{
                                        AccodaSconosciuti(movimento+"\n");
                                        TrasazioniSconosciute++;
                                    }
                                    }
                                }

                                
                            }
                            else if (movimentoConvertito.trim().equalsIgnoreCase("VENDITA CRYPTO"))
                            {
                                
                                //Vendite x Crypto Basket
                                if (movimentoSplittato[9].contains("crypto_basket")) {
                                    RT = MovimentiCrypto.creaMovimento(M1, M2,
                                            "Crypto.com App", "Crypto Basket",
                                            Datalong, valoreEuro, FontePrezzo, k + 1, 1, null, null, "A",
                                            null, movimentoConvertito, "CDCAPP.A");
                                    if (RT!=null){
                                        RT[7] = movimentoSplittato[9] + "(" + movimentoSplittato[1] + ")";
                                        RT[14] = movimentoSplittato[6] + " " + movimentoSplittato[7];
                                        lista.add(RT);
                                    }else{
                                        AccodaSconosciuti(movimento+"\n");
                                        TrasazioniSconosciute++;
                                    }
                                } //Vendita Crypto x Servizio                                
                                else if (movimentoSplittato[9].equalsIgnoreCase("crypto_payment")
                                        || movimentoSplittato[9].equalsIgnoreCase("card_top_up")) {
                                    RT = MovimentiCrypto.creaMovimento(M1, null,
                                            "Crypto.com App", "Crypto Wallet",
                                            Datalong, valoreEuro, FontePrezzo, k + 1, 1, null, null, "A",
                                            null, movimentoConvertito, "CDCAPP");
                                    if (RT!=null){
                                        String[] parts = RT[0].split("_");
                                        parts[4]="VC";
                                        RT[0] = String.join("_", parts);
                                        RT[5] = "VENDITA CRYPTO";
                                        RT[7] = movimentoSplittato[9] + "(" + movimentoSplittato[1] + ")";
                                        RT[14] = movimentoSplittato[6] + " " + movimentoSplittato[7];
                                        lista.add(RT);
                                    }else{
                                        AccodaSconosciuti(movimento+"\n");
                                        TrasazioniSconosciute++;
                                    }
                                }
                                else
                                {//Vendita Crypto x Euro
                                    RT = MovimentiCrypto.creaMovimento(M1, M2,
                                            "Crypto.com App", "Crypto Wallet",
                                            Datalong, valoreEuro, FontePrezzo, k + 1, 1, null, null, "A",
                                            null, movimentoConvertito, "CDCAPP");
                                    if (RT!=null){
                                        RT[7] = movimentoSplittato[9] + "(" + movimentoSplittato[1] + ")";
                                        RT[14] = movimentoSplittato[6] + " " + movimentoSplittato[7];
                                        lista.add(RT); 
                                    }else{
                                        AccodaSconosciuti(movimento+"\n");
                                        TrasazioniSconosciute++;
                                    }
                                
                                
                                //trasferimento FIAT
                                M2.Qta="-"+Funzioni.TogliSegno(M2.Qta);
                                RT = MovimentiCrypto.creaMovimento(null, M2,
                                            "Crypto.com App", "Crypto Wallet",
                                            Datalong, valoreEuro, FontePrezzo, k + 1, 2, null, null, "A",
                                            null, movimentoConvertito, "CDCAPP");
                                if (RT!=null){
                                    RT[7] = movimentoSplittato[9] + "(" + movimentoSplittato[1] + ")";
                                    RT[14] = movimentoSplittato[6] + " " + movimentoSplittato[7];
                                    lista.add(RT);
                                    }else{
                                     AccodaSconosciuti(movimento+"\n");
                                     TrasazioniSconosciute++;
                                 }
                                }
                            }
                            
                            // === SCAMBIO CRYPTO ===
                            else if (movimentoConvertito.trim().equalsIgnoreCase("SCAMBIO CRYPTO-CRYPTO"))
                            {
                                //Scambio Crypto Crypto
                                String wallet="Crypto Wallet";
                                if (movimentoSplittato[9].toLowerCase().contains("crypto_basket"))
                                {
                                    wallet="Crypto Basket";
                                    
                                }
                                RT = MovimentiCrypto.creaMovimento(M1, M2,
                                            "Crypto.com App", wallet,
                                            Datalong, valoreEuro, FontePrezzo, k + 1, 1, null, null, "A",
                                            null, movimentoConvertito, "CDCAPP");
                                if (RT!=null){
                                    RT[7] = movimentoSplittato[9] + "(" + movimentoSplittato[1] + ")";
                                    RT[14] = movimentoSplittato[6] + " " + movimentoSplittato[7];
                                    lista.add(RT); 
                                    }else{
                                     AccodaSconosciuti(movimento+"\n");
                                     TrasazioniSconosciute++;
                                 }
                            }
                            
                            // === DUST CONVERSION ===
                            else if (movimentoConvertito.trim().equalsIgnoreCase("DUST-CONVERSION"))
                            {
                                
                                // serve solo per il calcolo della percentuale di cro da attivare
                                if (valoreEuro==null){
                                    
                                    Prezzi.InfoPrezzo IP=Prezzi.DammiPrezzoInfoTransazione(M1, null, Datalong, null,"cryptocom");
                                    if (IP==null)
                                            valoreEuro = "0.00";
                                        else 
                                        {
                                            valoreEuro = IP.prezzoQta.toPlainString();
                                        }
                                }

                                M1.Prezzo=new BigDecimal(valoreEuro).abs().toPlainString();

                                String WalletSecondario="Crypto Wallet";
                                
                                if (movimentoSplittato[9].toLowerCase().contains("lockup_swap_debited"))WalletSecondario="Fondi Bloccati";
                                String CausaleOriginale=movimentoSplittato[9];
                                String IDOriginale="";
                                //E' MIn perchè in caso di dust viene valorizzato solo il primo campo che ho chiamato MIn
                                if (movimentoSplittato[9].toLowerCase().contains("lockup_swap_credited")||
                                        movimentoSplittato[9].toLowerCase().contains("lockup_swap_debited")){
                                    WalletSecondario="Fondi Bloccati";
                                    ScambioLock.InserisciMoneteCEX(M1,WalletSecondario,CausaleOriginale,IDOriginale);
                                }
                                else Scambio.InserisciMoneteCEX(M1,WalletSecondario,CausaleOriginale,IDOriginale);
                                }
                            
                            // === TRASFERIMENTO INTERNO TRA WALLET ===
                            else if (movimentoConvertito.trim().equalsIgnoreCase("TRASFERIMENTO-CRYPTO-INTERNO"))
                            {
                                
                               
                                //come prima cosa devo individuare il portafoglio nel quale vanno i token
                                String WalletPartenza="";
                                String WalletDestinazione="";
                                String ExchangeID="CDCAPP";                               
                                
                                if (movimentoSplittato[9].toLowerCase().contains("supercharger"))
                                {
                                    if (Funzioni.isNegativo(movimentoSplittato[3]))
                                    {
                                        WalletPartenza="Crypto Wallet";
                                        WalletDestinazione="Supercharger";
                                    }
                                    else
                                    {
                                        WalletPartenza="Supercharger";
                                        WalletDestinazione="Crypto Wallet";                                        
                                    }
                                }else if (movimentoSplittato[9].toLowerCase().contains("staking"))
                                {
                                    if (Funzioni.isNegativo(movimentoSplittato[3]))
                                    {
                                        WalletPartenza="Crypto Wallet";
                                        WalletDestinazione="Staking";
                                    }
                                    else
                                    {
                                        WalletPartenza="Staking";
                                        WalletDestinazione="Crypto Wallet";                                        
                                    }
                                }else if (movimentoSplittato[9].toLowerCase().contains("earn"))
                                {
                                    if (Funzioni.isNegativo(movimentoSplittato[3]))
                                    {
                                        WalletPartenza="Crypto Wallet";
                                        WalletDestinazione="Earn";
                                    }
                                    else
                                    {
                                        WalletPartenza="Earn";
                                        WalletDestinazione="Crypto Wallet";                                        
                                    }
                                }else if (movimentoSplittato[9].toLowerCase().contains("lock"))
                                {
                                    if (Funzioni.isNegativo(movimentoSplittato[3]))
                                    {
                                        WalletPartenza="Crypto Wallet";
                                        WalletDestinazione="Fondi Bloccati";
                                    }
                                    else
                                    {
                                        WalletPartenza="Fondi Bloccati";
                                        WalletDestinazione="Crypto Wallet";                                        
                                    }
                                }else if (movimentoSplittato[9].toLowerCase().contains("crypto_basket"))
                                {
                                    //Questi movimenti possono essere preceduti o seguiti dai movimenti di scambio
                                    if (movimentoSplittato[9].toLowerCase().contains("purchase")){
                                        //Se è un movimento di acquisto il movimento interno deve avvenire prima degli altri movimenti
                                        //Per far si che questo accada aggiungo la lettera B davanti al nome dell'exchange
                                        ExchangeID="CDCAPP.A";
                                    }else{
                                        //Se è un movimento di vendita il movimento interno deve avvenire successivamente agli altri movimenti
                                        //Per far si che questo accada aggiungo la lettera D davanti al nome dell'exchange
                                        ExchangeID="CDCAPP~B";
                                    }
                                    if (!Funzioni.isNegativo(movimentoSplittato[3]))
                                    {
                                        WalletPartenza="Crypto Wallet";
                                        WalletDestinazione="Crypto Basket";
                                    }
                                    else
                                    {
                                        WalletPartenza="Crypto Basket";
                                        WalletDestinazione="Crypto Wallet";                                        
                                    }
                                }
                                else {
                                    System.out.println("Movimento non contemplato_ Consolida CDCAPP : "+movimento);
                                }
                                
                                
                                //MOVIMENTO DI USCITA
                                M1.Qta="-"+Funzioni.TogliSegno(M1.Qta);
                                RT = MovimentiCrypto.creaMovimento(M1, null,
                                            "Crypto.com App", WalletPartenza,
                                            Datalong, valoreEuro, FontePrezzo, k + 1, 1, null, null, "A",
                                            null, movimentoConvertito, ExchangeID);
                                if (RT!=null){
                                    RT[7] = movimentoSplittato[9] + "(" + movimentoSplittato[1] + ")";
                                    RT[14] = movimentoSplittato[6] + " " + movimentoSplittato[7];
                                    lista.add(RT); 
                                    }else{
                                     AccodaSconosciuti(movimento+"\n");
                                     TrasazioniSconosciute++;
                                 }
                                
                                //MOVIMENTO DI ENTRATA
                                M1.Qta=Funzioni.TogliSegno(M1.Qta);
                                RT = MovimentiCrypto.creaMovimento(M1, null,
                                            "Crypto.com App", WalletDestinazione,
                                            Datalong, valoreEuro, FontePrezzo, k + 1, 2, null, null, "A",
                                            null, movimentoConvertito, ExchangeID);
                                if (RT!=null){
                                    RT[7] = movimentoSplittato[9] + "(" + movimentoSplittato[1] + ")";
                                    RT[14] = movimentoSplittato[6] + " " + movimentoSplittato[7];
                                    lista.add(RT); 
                                    }else{
                                     AccodaSconosciuti(movimento+"\n");
                                     TrasazioniSconosciute++;
                                 }
                            }
                                
                                
                            //=== TRASFERIMENTO CRYPTO ===
                               else if (movimentoConvertito.trim().equalsIgnoreCase("TRASFERIMENTO-CRYPTO"))
                            {
                                RT = MovimentiCrypto.creaMovimento(M1, null,
                                            "Crypto.com App", "Crypto Wallet",
                                            Datalong, valoreEuro, FontePrezzo, k + 1, 1, null, null, "A",
                                            null, movimentoConvertito, "CDCAPP");
                                if (RT!=null){
                                    RT[7] = movimentoSplittato[9] + "(" + movimentoSplittato[1] + ")";
                                    RT[14] = movimentoSplittato[6] + " " + movimentoSplittato[7];
                                    lista.add(RT); 
                                    }else{
                                     AccodaSconosciuti(movimento+"\n");
                                     TrasazioniSconosciute++;
                                 }
                             
                            }
                            else if (movimentoConvertito.trim().equalsIgnoreCase("IGNORA"))
                            {
                                System.out.println("Movimento ignorato : "+movimento);
                            }
                           else
                                    {
                                        //qui ci saranno tutti i movimenti scartati
                                    //    System.out.println(movimento);
                                        AccodaSconosciuti(movimento+"\n");
                                        TrasazioniSconosciute++;
                                    }

                           
                        }
                        
                      // A fine ciclo verifico se ho degli scambi da inserire e li inserisco
                            // Li inserisco alla fine perchè non so quando teminino
                        //  if (k == numMovimenti - 1) {
                        
                        List<String[]> lista2=RitornaScambi(Scambio,data,"Crypto.com App","CDCAPP");
                        lista.addAll(lista2);
                        List<String[]> lista3=RitornaScambi(ScambioLock,data,"Crypto.com App","CDCAPP");
                        lista.addAll(lista3);
                        
        //Se ci sono degli id duplicati questa funzione li rende univoci                
        lista=CreaListaConIDUnivoco(lista);               
        return lista;
    }      
        
         
 
     /**
      * @param s stringa da verificare
      * @return {@code true} se {@code s} è un numero decimale valido e diverso da zero, {@code false} altrimenti (incluso {@code null}/vuota o non numerica)
      */
     public static boolean F_isNumeroNonZero(String s) {
    if (s == null || s.trim().isEmpty()) {
        return false;
    }
    
    try {
        double valore = Double.parseDouble(s.trim());
        return valore != 0.0;
    } catch (NumberFormatException e) {
        return false;
    }
}
     
   /*  public static TreeMap<String, String[]> F_filtraRangeChiavi(
        TreeMap<String, String[]> mappa,
        String chiaveIniziale,
        String chiaveFinale) {
    // Molto più veloce per range!
TreeMap<String, String[]> filtrata = new TreeMap<>(mappa.subMap(chiaveIniziale, true, chiaveFinale, true));
return filtrata;
}*/
     
     
     
     /**
      * Estrae l'offset UTC dal nome di un file di export Binance (es. {@code "...(UTC+2).csv"}), così da
      * poter correggere le date anche se l'utente non ha specificato l'offset in fase di export.
      * @param fileName nome del file da cui estrarre l'offset
      * @return l'offset UTC in ore (positivo o negativo), oppure {@code 0} se non trovato nel nome del file
      */
     public static int extractUtcOffsetBinance(String fileName) {
         Pattern UTC_PATTERN =Pattern.compile("\\(UTC([+-]?\\d*)\\)");
        Matcher matcher = UTC_PATTERN.matcher(fileName);

        if (!matcher.find()) {
            System.out.println ("Nessun OffSet rilevato, lo imposto a UTC+0");
            return 0;
        }

        String offsetStr = matcher.group(1); // es. "", "+2", "-5", "0"

        if (offsetStr.isEmpty() || offsetStr.equals("+") || offsetStr.equals("-")) {
            return 0;
        }

        return Integer.parseInt(offsetStr);
    }
     
     
     
 /**
 * Filtra una lista di movimenti crypto tornando SOLO gli elementi NON presenti 
 * nella mappa esistente MappaCryptoWallet.
 * 
 * ALGORITMO:
 * 1. Precalcola tutte le chiavi logiche dei movimenti esistenti → HashSet O(1) lookup
 * 2. Per ogni riga della lista nuova: calcola chiave logica → verifica se già esiste
 * 3. Ritorna solo elementi nuovi (non duplicati)
 * 
 * IDENTIFICAZIONE DUPLICATO:
 * Un movimento è "duplicato" se ha IDENTICI:
 * - Istante al secondo (primo segmento del campo 0: "20250102143025_Binance_..."), non il solo giorno
 * - Exchange (campo 3) 
 * - Moneta Uscita + Qta Uscita (campi 8+10) SE qta!=0
 * - Moneta Entrata + Qta Entrata (campi 11+13) SE qta!=0
 * Un prelievo classificato come trasferimento conta anche con la quantita' che aveva prima della
 * classificazione ({@link GUI_ClassificazioneMovimento#PrelievoPrimaDellaClassificazione}).
 * 
 * Per Binance, dopo la chiave esatta, {@link RiconciliazioneBinance} toglie anche i movimenti che l'archivio ha già
 * da un'altra fonte (CSV contro API) in una forma diversa.
 *
 * @param lista Lista di nuovi movimenti da verificare contro MappaCryptoWallet
 * @return Lista contenente SOLO i movimenti nuovi (non presenti in MappaCryptoWallet)
 */
public static List<String[]> F_ritornaSoloElementiNuovi(List<String[]> lista) {
    return F_ritornaSoloElementiNuovi(lista, null);
}

/**
 * Come {@link #F_ritornaSoloElementiNuovi(List)}. Con {@code IdentificatoAParte} non nullo, una riga per cui vale si confronta
 * solo con le righe dell'archivio per cui non vale: due righe identificate a parte (per OKX, dal billId) con identificativi
 * diversi non sono mai lo stesso movimento, anche con la stessa chiave logica. Le stesse righe le ha gia' confrontate chi
 * chiama, per identificativo.
 */
static List<String[]> F_ritornaSoloElementiNuovi(List<String[]> lista, java.util.function.Predicate<String[]> IdentificatoAParte) {
    // STEP 1: l'indice delle chiavi logiche dei movimenti esistenti (lookup O(1)), e a parte quello dei movimenti che non sono
    // identificati a parte. L'indice comprende le forme che un movimento aveva prima di essere modificato nel programma
    // (vedi F_indiceMovimenti): sono quelle che il file riporta ancora, altrimenti la riga del file rientrerebbe come doppione.
    // L'indice e' lo stesso di F_riconosciMovimenti, cosi' deduplica e raccordo documentale non possono divergere
    // Un solo passaggio sull'archivio: la lettura dello storico di ogni movimento costa, non si fa due volte
    var movimentiEsistenti = new java.util.HashMap<String, String[]>();
    var esistentiNonIdentificati = IdentificatoAParte == null ? movimentiEsistenti : new java.util.HashMap<String, String[]>();
    for (String[] v : Principale.MappaCryptoWallet.values()) {
        boolean aParte = IdentificatoAParte != null && IdentificatoAParte.test(v);
        for (String chiave : F_chiaviMovimento(v)) {
            movimentiEsistenti.merge(chiave, v, Importazioni::F_univoca);
            if (!aParte && esistentiNonIdentificati != movimentiEsistenti) {
                esistentiNonIdentificati.merge(chiave, v, Importazioni::F_univoca);
            }
        }
    }

    List<String[]> listaNew = new ArrayList<>();  // Risultato: solo elementi nuovi

    // STEP 2: Per ogni riga nuova, verifica se la chiave logica esiste già
    for (String[] valoreLista : lista) {
        String chiave = F_buildKeyMovimento(valoreLista);  // Calcola chiave univoca
        var confronto = IdentificatoAParte != null && IdentificatoAParte.test(valoreLista) ? esistentiNonIdentificati : movimentiEsistenti;
        if (!confronto.containsKey(chiave)) {
            listaNew.add(valoreLista);                     // Nuovo → lo tengo
        }
        // Se chiave già presente → skip (duplicato)
    }

    // STEP 3: Binance ha due fonti (file CSV e API) che descrivono lo stesso fatto in forme diverse: una riga che la chiave
    // esatta non riconosce ma che l'archivio contiene già in un'altra forma si scarta qui (mai si tocca l'esistente)
    RiconciliazioneBinance.Risultato riconciliate = RiconciliazioneBinance.Riconcilia(listaNew, Principale.MappaCryptoWallet.values());
    if (!riconciliate.giaPresenti.isEmpty()) {
        LoggerGC.logInfo("Binance, integrazione CSV/API: " + riconciliate.giaPresenti.size()
                + " movimenti scartati perché già presenti in un'altra forma " + riconciliate.perMotivo);
        listaNew = riconciliate.nuove;
    }

    return listaNew;  // Lista ripulita da duplicati
}

/** Marcatore di una chiave che piu' movimenti dell'archivio hanno in comune: c'e', ma non indica una riga sola. */
private static final String[] CHIAVE_AMBIGUA = new String[0];

/**
 * Le chiavi logiche ({@link #F_buildKeyMovimento}) dei movimenti, correnti e precedenti (le forme che il movimento aveva
 * prima di essere modificato nel programma, {@link FormeImportate#FormePrecedenti}), ognuna con la riga viva a cui porta:
 * la riga stessa se la chiave e' univoca, {@code CHIAVE_AMBIGUA} se due righe diverse la condividono (due movimenti
 * identici nello stesso secondo).
 */
private static Map<String, String[]> F_indiceMovimenti(java.util.Collection<String[]> archivio,
        java.util.function.Predicate<String[]> include) {
    var indice = new java.util.HashMap<String, String[]>();
    for (String[] movimento : archivio) {
        if (!include.test(movimento)) continue;
        for (String chiave : F_chiaviMovimento(movimento)) indice.merge(chiave, movimento, Importazioni::F_univoca);
    }
    return indice;
}

/** La chiave attuale del movimento e quelle delle forme che aveva prima, senza ripetizioni. */
private static Set<String> F_chiaviMovimento(String[] movimento) {
    var chiavi = new java.util.LinkedHashSet<String>();
    chiavi.add(F_buildKeyMovimento(movimento));
    for (String[] forma : FormeImportate.FormePrecedenti(movimento)) chiavi.add(F_buildKeyMovimento(forma));
    return chiavi;
}

private static String[] F_univoca(String[] prima, String[] seconda) {
    return prima == seconda ? prima : CHIAVE_AMBIGUA;
}

/**
 * Esito di {@link #F_riconosciMovimenti}: per ogni riga riconosciuta il movimento dell'archivio, e le righe che non si
 * possono abbinare con certezza.
 * @param collegamenti movimento dell'archivio (chiave) → riga del file (valore), uno a uno
 * @param righeAmbigue righe del file che portano a piu' movimenti, o che portano allo stesso movimento di un'altra riga
 */
record CorrispondenzeNative(Map<String[], String[]> collegamenti, Set<String[]> righeAmbigue) {}

/**
 * Riconosce le righe di un file fra i movimenti gia' in archivio con la stessa chiave logica della deduplica
 * ({@link #F_ritornaSoloElementiNuovi}), senza scrivere niente e <b>uno a uno</b>: una riga che porta a piu' movimenti, o
 * piu' righe che portano allo stesso movimento, restano tutte fuori e finiscono fra le ambigue. Non usa la riconciliazione
 * Binance CSV/API: un movimento che l'archivio ha in un'altra forma risulta senza corrispondenza.
 */
static CorrispondenzeNative F_riconosciMovimenti(List<String[]> righe, java.util.Collection<String[]> archivio) {
    var indice = F_indiceMovimenti(archivio, v -> true);
    var riconosciuti = new java.util.HashMap<String[], String[]>();
    var ambigue = new HashSet<String[]>();
    for (String[] riga : righe) {
        var movimento = indice.get(F_buildKeyMovimento(riga));
        if (movimento == CHIAVE_AMBIGUA) ambigue.add(riga);
        else if (movimento != null) riconosciuti.put(riga, movimento);
    }
    var scontrati = new HashSet<String[]>();
    var collegamenti = new java.util.HashMap<String[], String[]>();
    riconosciuti.forEach((riga, movimento) -> {
        if (scontrati.contains(movimento)) {
            ambigue.add(riga);
            return;
        }
        var altra = collegamenti.putIfAbsent(movimento, riga);
        if (altra != null) {
            ambigue.add(altra);
            ambigue.add(riga);
            scontrati.add(movimento);
            collegamenti.remove(movimento);
        }
    });
    return new CorrispondenzeNative(collegamenti, ambigue);
}

/**
 * Costruisce una CHIAVE UNIVOCA per identificare un movimento crypto.
 * Serve per deduplicazione rapida con HashSet.contains().
 * 
 * FORMAT CHIAVE: "data|exchange|mu|qtaU|me|qtaE"
 * - Campi vuoti per qta=0 → stringa vuota ""
 * - Separatore "|" → impossibile collisioni (no "|" nei dati)
 * 
 * @param riga Array String[] con 14+ campi del movimento
 * @return Chiave univoca "20250102|BINANCE|||BTC|1.234"
 */
static String F_buildKeyMovimento(String[] riga) {
    String data = F_estraiData(riga[0]);     // Campo 0: "20250102143025_..." → "20250102143025"
    String exchange = F_safe(riga[3]);       // Campo 3: nome exchange

    // USCITA (campi 8=moneta, 10=qta): includi SOLO se qta != 0
    String mu = "";
    String qtaU = "";
    if (F_isNumeroNonZero(riga[10])) {       // Campo 10 != "0"
        mu = F_safe(riga[8]).trim();         // Campo 8: moneta uscita (senza spazi ai bordi, come in archivio: NormalizzaNomiMonete)
        qtaU = F_normalizzaQta(riga[10]);    // Campo 10: quantità uscita, come numero
    }

    // ENTRATA (campi 11=moneta, 13=qta): includi SOLO se qta != 0
    String me = "";
    String qtaE = "";
    if (F_isNumeroNonZero(riga[13])) {       // Campo 13 != "0"
        me = F_safe(riga[11]).trim();        // Campo 11: moneta entrata (senza spazi ai bordi, come in archivio)
        qtaE = F_normalizzaQta(riga[13]);    // Campo 13: quantità entrata, come numero
    }

    // CHIAVE FINALE: tutti i campi rilevanti uniti con "|"
    return data + "|" + exchange + "|" + mu + "|" + qtaU + "|" + me + "|" + qtaE;
}

/**
 * Normalizza una quantità per il confronto nella chiave di dedup: la riduce al valore numerico
 * (BigDecimal, senza zeri non significativi) invece di confrontare la stringa così com'è. Serve perché
 * la stessa quantità può arrivare rappresentata diversamente ("1.50" da un movimento già importato prima
 * di {@code stripTrailingZeros}, "1.5" da uno nuovo): confrontando le stringhe sarebbero due movimenti
 * diversi e verrebbe importato un duplicato.
 * @param s quantità così come scritta nel campo del movimento
 * @return la stessa quantità come {@code BigDecimal.toPlainString()} senza zeri non significativi,
 *         oppure {@code s} invariata se non è un numero valido (per non far fallire l'intero confronto)
 */
private static String F_normalizzaQta(String s) {
    String t = F_safe(s).trim();
    if (t.isEmpty() || !Funzioni.isNumeric(t, false)) {
        return t;
    }
    return new BigDecimal(t).stripTrailingZeros().toPlainString();
}

/**
 * Estrae dall'ID l'istante del movimento, il primo segmento "yyyyMMddHHmmss": "20250102143025_Binance_..." → "20250102143025".
 * La chiave di deduplica confronta quindi l'istante al secondo, non il giorno.
 * 
 * @param valore Campo 0 (ID del movimento)
 * @return tutto cio' che precede il primo "_", o il valore intero se non ce n'e'
 */
private static String F_estraiData(String valore) {
    int pos = valore.indexOf('_');           // Trova primo "_"
    return pos >= 0 ? valore.substring(0, pos) : valore;  // Tutto prima di "_" o intero
}

/**
 * Ritorna stringa sicura: null → "" (evita NPE in concatenazione chiave)
 * 
 * @param s Stringa potenzialmente null
 * @return s se non null, altrimenti ""
 */
private static String F_safe(String s) {
    return s == null ? "" : s;
}
     
     
     
     
     /**
 * Consolida un singolo record del Financial/Tax Report Binance (formato specifico con data in fuso CET) in
 * una o più righe di movimento nel formato standard dell'applicazione, secondo le categorie in
 * {@code Mappa_Conversione_Causali}.
 * @param movimento riga grezza del report, così come letta dal file
 * @param Mappa_Conversione_Causali mappa causale originale → categoria interna
 * @return la lista di righe di movimento consolidate generate da questo record
 */
public static List<String[]> Ex_BinanceTaxReport_Consolida(String movimento,Map<String, String> Mappa_Conversione_Causali){
         //PER ID TRANSAZIONE QUESTI SONO GLI ACRONIMI
         //TI=Trasferimento Interno
         //TC=Trasferimento Criptoattività          -> non dovrebbe essere utilizzato
         //DC=Deposito Criptoattività
         //PC=Prelievo Criptoattività
         //DF=Deposito Fiat
         //PF=Prelievo Fiat
         //SF=Scambio Fiat                          -> Non utilizzato
         //TF=Trasferimento Fiat                    -> non dovrebbe essere utilizzato
         //AC=Acquisto Criptoattività (con FIAT)
         //VC=Vendita Criptoattività (per FIAT)
         //SC=Scambio Criptoattività
         //AN=Acquisto NFT (con fiat o crypto)  //non più utilizzata, viene utilizzata la stessa nomenclatura delle crypto essendo entrambe criptoattività
         //VN=Vendita NFT (per Fiat o Crypto)   //non più utilizzata, viene utilizzata la stessa nomenclatura delle crypto essendo entrambe criptoattività
         //SN=Scambio NFT                       //non più utilizzata, viene utilizzata la stessa nomenclatura delle crypto essendo entrambe criptoattività
         //RW=Staking/caschback/airdrop etc....
         //CM=Commissioni/Fees
         
         List<String[]> lista = new ArrayList<>();
         String movimentoSplittato[] = movimento.split(",", -1);
         String RT[] = new String[ColonneTabella];
         String TipoMovimento = movimentoSplittato[2].toUpperCase() + "." + movimentoSplittato[3].toUpperCase() + "." + movimentoSplittato[4].toUpperCase();
         String movimentoConvertito = Mappa_Conversione_Causali.get(TipoMovimento);

         String idBinance = movimentoSplittato[0].replace("_", "");
         long DataLong = FunzioniDate.ConvertiDataBinanceTaxReportinLong(movimentoSplittato[1]);        

         if (movimentoConvertito == null) {
             AccodaSconosciuti(movimento + "\n");
             TrasazioniSconosciute++;
         } else if (movimentoConvertito.trim().equalsIgnoreCase("EARN")
                 || movimentoConvertito.trim().equalsIgnoreCase("CASHBACK")) {
             
             String valoreEuro;
             String TipoCrypto;
             String MIn = movimentoSplittato[11];
             String MInQta = movimentoSplittato[10];
             if (MIn.equals("EUR")) {
                 TipoCrypto = "FIAT";
                 valoreEuro = new BigDecimal(movimentoSplittato[10]).setScale(2, RoundingMode.HALF_UP).abs().toString();
             } else {
                 TipoCrypto = "Crypto";
                 valoreEuro = new BigDecimal(movimentoSplittato[12]).setScale(2, RoundingMode.HALF_UP).abs().toString();
             }
             
             Moneta M1 = new Moneta();
             M1.InserisciValori(MIn, MInQta, "", TipoCrypto);
             
             RT = MovimentiCrypto.creaMovimento(M1, null,
                     "Binance", "Principale",
                     DataLong, valoreEuro, "CSV", 1, 1, null, null, "A",
                     idBinance, movimentoConvertito, "Binance." + idBinance);
             
             //Inserisco dei dati specifici di questo format, da capire in futuro se integrarli nel resto qualora vi siano
             if (RT != null) {
                 RT[7] = TipoMovimento;
                 RT[14] = "€ "+movimentoSplittato[12];
                 RT[36] = movimentoSplittato[9];
                 RT[37] = movimentoSplittato[13];
                 lista.add(RT);
             }

         } else if (movimentoConvertito.trim().equalsIgnoreCase("DEPOSITO FIAT")) {
             BigDecimal TotRicevuto = new BigDecimal(movimentoSplittato[10]);
             BigDecimal ValoreTot = new BigDecimal(movimentoSplittato[12]);

             //imposto il valore della transazione come da file con la differenza che se sono euro
             //il valore è il quantitativo in euro
             //se non sono euro prendo invece il controvalore che mi da binance
             String valoreEuro;
             //Se la moneta delle fee è uguale a quella ricevuta sommo i valori
             if (movimentoSplittato[11].equals(movimentoSplittato[15])) {
                 //Se la moneta delle fee è uguale a quella ricevuta allora devo sommare le fee alla moneta ricevuta per trovare il totale
                 TotRicevuto = TotRicevuto.add(new BigDecimal(movimentoSplittato[14]));
                 ValoreTot = ValoreTot.add(new BigDecimal(movimentoSplittato[16]));
             }
             if (movimentoSplittato[11].equalsIgnoreCase("EUR")) {
                 valoreEuro = TotRicevuto.setScale(2, RoundingMode.HALF_UP).abs().toString();
             } else {
                 valoreEuro = ValoreTot.setScale(2, RoundingMode.HALF_UP).abs().toString();
             }

             if (!movimentoSplittato[11].equalsIgnoreCase("EUR")) {
                 valoreEuro = new BigDecimal(movimentoSplittato[12]).setScale(2, RoundingMode.HALF_UP).abs().toString();
             }

             String MIn = movimentoSplittato[11];
             String MInQta = TotRicevuto.toPlainString();

             Moneta M1 = new Moneta();
             M1.InserisciValori(MIn, MInQta, "", "FIAT");

             RT = MovimentiCrypto.creaMovimento(M1, null,
                     "Binance", "Principale",
                     DataLong, valoreEuro, "CSV", 1, 1, null, null, "A",
                     idBinance, movimentoConvertito, "Binance." + idBinance);

             if (RT != null) {
                 RT[7] = TipoMovimento;
                 RT[14] = "€ " + movimentoSplittato[12];
                 lista.add(RT);
             }
         } else if (movimentoConvertito.trim().equalsIgnoreCase("PRELIEVO FIAT")) {
             BigDecimal TotRicevuto = new BigDecimal(movimentoSplittato[6]);
             BigDecimal ValoreTot = new BigDecimal(movimentoSplittato[8]);
             //imposto il valore della transazione come da file con la differenza che se sono euro
             //il valore è il quantitativo in euro
             //se non sono euro prendo invece il controvalore che mi da binance
             String valoreEuro;
             //Se la moneta delle fee è uguale a quella ricevuta sommo i valori
             if (movimentoSplittato[7].equals(movimentoSplittato[15])) {
                 //Se la moneta delle fee è uguale a quella ricevuta allora devo sommare le fee alla moneta ricevuta per trovare il totale
                 //  TotRicevuto=TotRicevuto.add(new BigDecimal(movimentoSplittato[14])); 
                 //  ValoreTot=ValoreTot.add(new BigDecimal(movimentoSplittato[16]));
             }
             if (movimentoSplittato[7].equalsIgnoreCase("EUR")) {
                 valoreEuro = TotRicevuto.setScale(2, RoundingMode.HALF_UP).abs().toString();
             } else {
                 valoreEuro = ValoreTot.setScale(2, RoundingMode.HALF_UP).abs().toString();
             }
             if (!movimentoSplittato[7].equalsIgnoreCase("EUR")) {
                 //QUESTO E' UN DOPPIONE DI QUELLO SOPRA BISOGNA CAPIRE SE LE FEE SONO GIA' SCALATE O MENO
                 valoreEuro = new BigDecimal(movimentoSplittato[8]).setScale(2, RoundingMode.HALF_UP).abs().toString();
             }

             String MOut = movimentoSplittato[7];
             String MOutQta = TotRicevuto.abs().multiply(BigDecimal.valueOf(-1)).toPlainString();

             Moneta M1 = new Moneta();
             M1.InserisciValori(MOut, MOutQta, "", "FIAT");

             RT = MovimentiCrypto.creaMovimento(M1, null,
                     "Binance", "Principale",
                     DataLong, valoreEuro, "CSV", 1, 1, null, null, "A",
                     idBinance, movimentoConvertito, "Binance." + idBinance);

             if (RT != null) {
                 RT[7] = TipoMovimento;
                 RT[14] = "€ " + movimentoSplittato[8];
                 lista.add(RT);
             }

         } else if (movimentoConvertito.trim().equalsIgnoreCase("SCAMBIO CRYPTO")) {

             String valoreEuro = new BigDecimal(movimentoSplittato[12]).setScale(2, RoundingMode.HALF_UP).abs().toString();
             String MOut = movimentoSplittato[7];
             String MOutQta = new BigDecimal(movimentoSplittato[6]).abs().multiply(BigDecimal.valueOf(-1)).toPlainString();
             String MIn = movimentoSplittato[11];
             String MInQta = movimentoSplittato[10];

             Moneta M1 = new Moneta();
             M1.InserisciValori(MOut, MOutQta, "", "Crypto");
             Moneta M2 = new Moneta();
             M2.InserisciValori(MIn, MInQta, "", "Crypto");

             RT = MovimentiCrypto.creaMovimento(M1, M2,
                     "Binance", "Principale",
                     DataLong, valoreEuro, "CSV", 1, 1, null, null, "A",
                     idBinance, movimentoConvertito, "Binance." + idBinance);

             if (RT != null) {
                 RT[7] = TipoMovimento;
                 RT[14] = "€ " + movimentoSplittato[12];
                 RT[36] = movimentoSplittato[9];
                 RT[37] = movimentoSplittato[13];
                 lista.add(RT);
             }

         } else if (movimentoConvertito.trim().equalsIgnoreCase("ACQUISTO CRYPTO")) {

             String valoreEuro;
             if (movimentoSplittato[11].equals("EUR")) {
                 valoreEuro = new BigDecimal(RT[10]).setScale(2, RoundingMode.HALF_UP).abs().toString();
             } else {
                 valoreEuro = new BigDecimal(movimentoSplittato[8]).setScale(2, RoundingMode.HALF_UP).abs().toString();
             }
             String MOut = movimentoSplittato[7];
             String MOutQta = new BigDecimal(movimentoSplittato[6]).abs().multiply(BigDecimal.valueOf(-1)).toPlainString();
             String MIn = movimentoSplittato[11];
             String MInQta = movimentoSplittato[10];
             Moneta M1 = new Moneta();
             M1.InserisciValori(MOut, MOutQta, "", "FIAT");
             Moneta M2 = new Moneta();
             M2.InserisciValori(MIn, MInQta, "", "Crypto");

             RT = MovimentiCrypto.creaMovimento(M1, M2,
                     "Binance", "Principale",
                     DataLong, valoreEuro, "CSV", 1, 1, null, null, "A",
                     idBinance, movimentoConvertito, "Binance." + idBinance);
             
             if (RT!=null){
                RT[7] = TipoMovimento;
                RT[14] = "€ " + movimentoSplittato[12];
                RT[36] = movimentoSplittato[9];
                RT[37] = movimentoSplittato[13];
                lista.add(RT);
             }

         }
         else if (movimentoConvertito.trim().equalsIgnoreCase("VENDITA CRYPTO")) {

             String valoreEuro;
             if (movimentoSplittato[11].equals("EUR")) {
                 valoreEuro = new BigDecimal(movimentoSplittato[10]).setScale(2, RoundingMode.HALF_UP).abs().toString();
             } else {
                 valoreEuro = new BigDecimal(movimentoSplittato[12]).setScale(2, RoundingMode.HALF_UP).abs().toString();
             }
             String MOut = movimentoSplittato[7];
             String MOutQta = new BigDecimal(movimentoSplittato[6]).abs().multiply(BigDecimal.valueOf(-1)).toPlainString();
             String MIn = movimentoSplittato[11];
             String MInQta = movimentoSplittato[10];
             Moneta M1 = new Moneta();
             M1.InserisciValori(MOut, MOutQta, "", "Crypto");
             Moneta M2 = new Moneta();
             M2.InserisciValori(MIn, MInQta, "", "FIAT");

             RT = MovimentiCrypto.creaMovimento(M1, M2,
                     "Binance", "Principale",
                     DataLong, valoreEuro, "CSV", 1, 1, null, null, "A",
                     idBinance, movimentoConvertito, "Binance." + idBinance);
             if (RT != null) {
                 RT[7] = TipoMovimento;
                 RT[14] = "€ " + movimentoSplittato[12];
                 RT[36] = movimentoSplittato[9];
                 RT[37] = movimentoSplittato[13];
                 lista.add(RT);
             }

         } else if (movimentoConvertito.trim().equalsIgnoreCase("TRASFERIMENTO-CRYPTO")) {
             String PrezzoOriginale;
             String valoreEuro;
             if (TipoMovimento.contains("SEND.")) {
                 PrezzoOriginale = "€ " + movimentoSplittato[8];
                 valoreEuro = new BigDecimal(movimentoSplittato[8]).setScale(2, RoundingMode.HALF_UP).abs().toString();
             } else {
                 PrezzoOriginale = "€ " + movimentoSplittato[12];
                 valoreEuro = new BigDecimal(movimentoSplittato[12]).setScale(2, RoundingMode.HALF_UP).abs().toString();
             }

             String MOut = movimentoSplittato[7];
             String MOutQta = new BigDecimal(movimentoSplittato[6]).abs().multiply(BigDecimal.valueOf(-1)).toPlainString();
             String MIn = movimentoSplittato[11];
             String MInQta = movimentoSplittato[10];
             
             Moneta M1 = new Moneta();
             M1.SetNome(MOut);
             M1.SetQta(MOutQta);
             M1.Tipo="Crypto";

             Moneta M2 = new Moneta();
             M2.SetNome(MIn);
             M2.SetQta(MInQta);
             M2.Tipo="Crypto";

             RT = MovimentiCrypto.creaMovimento(M1, M2,
                     "Binance", "Principale",
                     DataLong, valoreEuro, "CSV", 1, 1, null, null, "A",
                     idBinance, movimentoConvertito, "Binance." + idBinance);
             if (RT != null) {
                 RT[7] = TipoMovimento;
                 RT[14] = PrezzoOriginale;
                 RT[36] = movimentoSplittato[9];
                 RT[37] = movimentoSplittato[13];
                 lista.add(RT);
             }
         }

        //Per ultimo aggiungo i movimenti di fee se questo non sono zero
        if (!movimentoSplittato[15].isBlank()) {
            String valoreEuro = new BigDecimal(movimentoSplittato[16]).setScale(2, RoundingMode.HALF_UP).abs().toString();
            String MOut = movimentoSplittato[15];
            String MOutQta = new BigDecimal(movimentoSplittato[14]).abs().multiply(BigDecimal.valueOf(-1)).toPlainString();
            //Se la qta è 0 non faccio nulla
            if (new BigDecimal(MOutQta).abs().compareTo(BigDecimal.ZERO)!=0) {
                Moneta M1 = new Moneta();
                M1.SetNome(MOut);
                M1.SetQta(MOutQta);
                M1.AssegnaTipoAuto();
                RT = MovimentiCrypto.creaMovimento(M1, null,
                        "Binance", "Principale",
                        DataLong, valoreEuro, "CSV", 1, 2, null, null, "A",
                        idBinance, "COMMISSIONI", "Binance." + idBinance);
                if (RT != null) {
                    RT[7] = TipoMovimento;
                    RT[14] = "€ " + movimentoSplittato[16];
                    lista.add(RT);
                }
            }
        }

        //Se ci sono degli id duplicati questa funzione li rende univoci                
        //Una riga del report fiscale e' una sola operazione: la sua commissione va al movimento che produce
        CommissioniCollegate.CollegaGruppo(lista);
        lista=CreaListaConIDUnivoco(lista);  
        return lista;
    }   
  
     
        /**
         * @param riga movimento da esaminare
         * @return {@code true} se {@code riga} è un prelievo (categoria {@code PC} o {@code PF} in coda
         *         all'ID) non ancora classificato (campo {@code [18]} vuoto)
         */
        static boolean EPrelievoDaClassificare(String[] riga){
            String parti[] = riga[0].split("_");
            if (parti.length < 5) return false;
            String categoria = parti[4];
            return (categoria.equalsIgnoreCase("PC") || categoria.equalsIgnoreCase("PF"))
                    && (riga[18]==null || riga[18].isBlank());
        }

        /**
         * @param riga movimento da esaminare
         * @return {@code true} se {@code riga} è un deposito (categoria {@code DC} o {@code DF} in coda
         *         all'ID) non ancora classificato (campo {@code [18]} vuoto)
         */
        static boolean EDepositoDaClassificare(String[] riga){
            String parti[] = riga[0].split("_");
            if (parti.length < 5) return false;
            String categoria = parti[4];
            return (categoria.equalsIgnoreCase("DC") || categoria.equalsIgnoreCase("DF"))
                    && (riga[18]==null || riga[18].isBlank());
        }

        /**
         * Individua e associa automaticamente gli scambi differiti (prelievo su un exchange seguito da un
         * deposito equivalente su un altro entro {@code minutiTolleranza} minuti, con prezzo che non si
         * discosta più del 10%), usando la stessa funzione di associazione manuale
         * {@link GUI_ClassificazioneMovimento#CreaMovimentiScambioCryptoDifferito}.
         *
         * <p>Prelievo e deposito si riconoscono dalla <b>categoria in coda all'ID</b> ({@code PC}/{@code PF}
         * e {@code DC}/{@code DF}), non dal testo di campo {@code [5]}: quel testo ("PRELIEVO CRYPTO",
         * "DEPOSITO FIAT"...) è identico su un {@code TRASFERIMENTO-CRYPTO} qualunque, perché entrambe le
         * causali passano dallo stesso ramo di fallback di {@code MovimentiCrypto.creaMovimento}
         * ({@code RitornaTipologiaTransazione}) quando il {@code TipoTr} non è nella mappa interna. A
         * evitare di riconsiderare un movimento già abbinato (che mantiene la stessa categoria: la
         * rinumerazione di {@code CreaMovimentiScambioCryptoDifferito} non la tocca) è campo {@code [18]},
         * valorizzato solo alla classificazione. La causale giusta (solo quelle mappate su
         * {@code SCAMBIO DIFFERITO}) è già garantita a monte: questa funzione scandisce solo
         * {@code listaMovimentidaConsolidare}, e in ogni chiamante quella lista è popolata esclusivamente
         * quando la causale risolve in {@code SCAMBIO DIFFERITO} — un controllo aggiuntivo qui su campo
         * {@code [7]} (la causale grezza del CSV) duplicherebbe quella lista senza aggiungere protezione.
         *
         * <p>Ogni movimento entra in <b>al più un</b> abbinamento: un prelievo si ferma al primo deposito
         * compatibile trovato (non ne cerca un secondo) e un deposito già usato non viene più riproposto
         * ad altri prelievi. Senza questa regola {@code CreaMovimentiScambioCryptoDifferito} verrebbe
         * richiamata più volte sullo stesso ID, che al secondo tentativo non esiste più in
         * {@link Principale#MappaCryptoWallet} (rinominato dal primo abbinamento).
         *
         * @param listaMovimentidaConsolidare movimenti da analizzare per la ricerca di scambi differiti
         * @param SovrascrivoEsistenti se {@code true} analizza anche i movimenti già presenti in {@link Principale#MappaCryptoWallet} con lo stesso ID
         * @param minutiTolleranza tolleranza, in minuti, tra prelievo e deposito perché siano considerati abbinabili
         */
        public static void ConsolidaMovimentiDifferiti(List<String[]> listaMovimentidaConsolidare,boolean SovrascrivoEsistenti,long minutiTolleranza){
            ConsolidaMovimentiDifferiti(listaMovimentidaConsolidare, SovrascrivoEsistenti, minutiTolleranza, null);
        }

        /**
         * Come {@link #ConsolidaMovimentiDifferiti(List, boolean, long)}, ma con la lista dei "già
         * esistenti" calcolata dal chiamante <b>prima</b> della scrittura in {@link Principale#MappaCryptoWallet},
         * invece che rilevata qui dentro.
         *
         * <p>Questa funzione gira sempre <b>dopo</b> che {@link Importazioni#ScriviListaSuMappaCrypto} ha
         * già scritto i movimenti (serve a {@code CreaMovimentiScambioCryptoDifferito}, che li rilegge per
         * ID): a quel punto un movimento genuinamente nuovo di questo stesso import è già in mappa quanto
         * uno che c'era da prima, e {@code MappaCryptoWallet.get(id)==null} non li distingue più. Passare
         * qui l'insieme rilevato <b>prima</b> della scrittura è l'unico modo corretto di sapere quali fossero
         * davvero già presenti.
         *
         * <p>{@code giaEsistentiPrimaDellImport == null} riproduce esattamente il comportamento storico
         * (il controllo post-scrittura qui sotto, con il suo difetto noto: quando {@code SovrascrivoEsistenti}
         * è {@code false}, che è il default della casella "Sovrascrivere movimenti già presenti", ogni
         * movimento appena scritto risulta "già in mappa" e viene escluso, quindi l'abbinamento automatico
         * non scatta mai su un'importazione normale). Non è stato toccato per non spostare l'esito fiscale
         * degli importatori CSV storici Binance/OKX, che chiamano solo le overload a 2/3 argomenti.
         *
         * @param listaMovimentidaConsolidare movimenti da analizzare per la ricerca di scambi differiti
         * @param SovrascrivoEsistenti se {@code true} analizza anche i movimenti già presenti in {@link Principale#MappaCryptoWallet} con lo stesso ID
         * @param minutiTolleranza tolleranza, in minuti, tra prelievo e deposito perché siano considerati abbinabili
         * @param giaEsistentiPrimaDellImport ID (campo {@code [0]}) dei movimenti di {@code listaMovimentidaConsolidare}
         *        già presenti in {@link Principale#MappaCryptoWallet} <b>prima</b> di questo import, o
         *        {@code null} per il vecchio comportamento (rilevazione post-scrittura)
         */
        public static void ConsolidaMovimentiDifferiti(List<String[]> listaMovimentidaConsolidare,boolean SovrascrivoEsistenti,long minutiTolleranza,Set<String> giaEsistentiPrimaDellImport){
            //Importazione abbandonata: i movimenti non verranno scritti, quindi accoppiarli sarebbe
            //lavoro buttato e, peggio, CreaMovimentiScambioCryptoDifferito agirebbe su ID che in
            //MappaCryptoWallet non esistono.
            if (AttesaConnessione.Abortita()) return;
            //Sola lettura: niente è stato scritto, quindi non c'è niente da abbinare
            if (RACCOLTA.get() != null) return;
            Map<String, String[]> Mappa_Movimenti = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            int nElementi = listaMovimentidaConsolidare.size();
            //Con questo ordino i movimenti
            for (int i = 0; i < nElementi; i++) {
                String consolidata[] = listaMovimentidaConsolidare.get(i);
                boolean giaEsistente = giaEsistentiPrimaDellImport != null
                        ? giaEsistentiPrimaDellImport.contains(consolidata[0])
                        : MappaCryptoWallet.get(consolidata[0]) != null; //comportamento storico, post-scrittura
                if (SovrascrivoEsistenti||!giaEsistente){
                    //Aggiungo alla mappa da verificare solo i movimenti nuovi o se è attiva la spunta di sovrascrivere i movimenti esistenti
                    Mappa_Movimenti.put(consolidata[0], consolidata);
                }
            }

            long tolleranzaMs = minutiTolleranza * 60000L;
            //ID già coinvolti in un abbinamento: né un prelievo né un deposito possono essere riusati una
            //seconda volta (vedi javadoc).
            Set<String> giaAssociati = new HashSet<>();

            for(String[] riga:Mappa_Movimenti.values()){
                //Se trovo un prelievo devo vedere se nella finestra di tolleranza c'è stato un deposito e lo associo.
                //MappaCryptoWallet.containsKey(riga[0]) e' una difesa: un movimento di un vero re-import (stesso
                //CSV una seconda volta) puo' finire qui pur non essendo mai stato scritto - deduplicato per
                //contenuto da F_ritornaSoloElementiNuovi contro la copia già rinumerata dal primo abbinamento.
                //CreaMovimentiScambioCryptoDifferito rilegge per ID: senza questo controllo andrebbe in
                //NullPointerException invece di lasciare quella riga (già gestita al primo import) da sola.
                if (EPrelievoDaClassificare(riga) && !giaAssociati.contains(riga[0]) && MappaCryptoWallet.containsKey(riga[0])){
                    //leggo l'ora
                    long timestampPrelievo=FunzioniDate.ConvertiDatainLongMinuto(riga[1]);
                    // una volta letto l'ora vado a vedere se nella finestra configurata c'è un deposito, in quel caso
                    // lo associo a questo movimenti di prelievo solo se il prezzo tra le due monete non si discosta di più del 10%
                    // oppure se non riesco a trovare il prezzo
                    // altrimenti lascio tutto com'è
                    for(String[] rigaConfronto:Mappa_Movimenti.values()){
                        if (EDepositoDaClassificare(rigaConfronto) && !giaAssociati.contains(rigaConfronto[0]) && MappaCryptoWallet.containsKey(rigaConfronto[0])){
                            BigDecimal PrezzoPrelievo=new BigDecimal(riga[15]);
                            BigDecimal PrezzoDeposito=new BigDecimal(rigaConfronto[15]);
                            BigDecimal Diecipercento=PrezzoPrelievo.divide(new BigDecimal(10));
                            long timestampDeposito=FunzioniDate.ConvertiDatainLongMinuto(rigaConfronto[1]);
                            //Se il tempo intercorso tra deposito e prelievo è inferiore alla tolleranza controllo il prezzo
                            if (timestampDeposito-timestampPrelievo>0 && timestampDeposito-timestampPrelievo<tolleranzaMs&&
                                    PrezzoPrelievo.subtract(PrezzoDeposito).abs().compareTo(Diecipercento)==-1){
                                //Se la differenza tra il prezzo di prelievo e deposito è inferiore al 10% allora associo
                                //i movimenti, li marco come già usati e passo al prossimo prelievo (break): un prelievo
                                //si abbina al più a un deposito, e viceversa.
                                //Se gli ID dello scambio non si possono generare la coppia resta com'era e si prova
                                //il deposito successivo. La descrizione si prende prima: l'abbinamento rinumera gli ID
                                String descrizione = DescriviScambioDifferitoAutomatico(riga, rigaConfronto,
                                        (timestampDeposito - timestampPrelievo) / 60000L);
                                if (GUI_ClassificazioneMovimento.CreaMovimentiScambioCryptoDifferito(riga[0], rigaConfronto[0])) {
                                    ScambiDifferitiAutomatici.add(descrizione);
                                    LoggerGC.logInfo("[ScambioDifferito] abbinato dal programma: " + descrizione);
                                    giaAssociati.add(riga[0]);
                                    giaAssociati.add(rigaConfronto[0]);
                                    break;
                                }
                            }
                        }
                    }

                }
            }

        }

        /**
         * Come {@link #ConsolidaMovimentiDifferiti(List, boolean, long)}, con la tolleranza storica di 15
         * minuti (quella degli importatori Binance/OKX storici).
         * @param listaMovimentidaConsolidare movimenti da analizzare per la ricerca di scambi differiti
         * @param SovrascrivoEsistenti se {@code true} analizza anche i movimenti già presenti in {@link Principale#MappaCryptoWallet} con lo stesso ID
         */
        public static void ConsolidaMovimentiDifferiti(List<String[]> listaMovimentidaConsolidare,boolean SovrascrivoEsistenti){
            ConsolidaMovimentiDifferiti(listaMovimentidaConsolidare, SovrascrivoEsistenti, 15);
        }

        
          /**
           * Consolida le righe grezze già categorizzate del CSV Binance ({@link #Ex_Binance_Importa}) in
           * movimenti completi nel formato standard dell'applicazione, correggendo le date in base all'offset
           * UTC rilevato ({@link #extractUtcOffsetBinance}) e integrando gli eventuali movimenti di auto-invest.
           * @param listaMovimentidaConsolidare righe grezze del CSV, già filtrate e in formato intermedio
           * @param Mappa_Conversione_Causali mappa causale originale → categoria interna
           * @param listaAutoinvest righe relative ai piani di auto-invest, da integrare nel consolidamento
           * @param offset offset UTC (in ore) da applicare alle date, secondo il fuso indicato nel nome del file esportato
           * @return la lista di righe di movimento consolidate nel formato standard dell'applicazione
           */
          public static List<String[]> Ex_Binance_Consolida(List<String> listaMovimentidaConsolidare,Map<String, String> Mappa_Conversione_Causali,List<String[]> listaAutoinvest,int offset){
         //PER ID TRANSAZIONE QUESTI SONO GLI ACRONIMI
         //TI=Trasferimento Interno
         //TC=Trasferimento Criptoattività          -> non dovrebbe essere utilizzato
         //DC=Deposito Criptoattività
         //PC=Prelievo Criptoattività
         //DF=Deposito Fiat
         //PF=Prelievo Fiat
         //SF=Scambio Fiat                          -> Non utilizzato
         //TF=Trasferimento Fiat                    -> non dovrebbe essere utilizzato
         //AC=Acquisto Criptoattività (con FIAT)
         //VC=Vendita Criptoattività (per FIAT)
         //SC=Scambio Criptoattività
         //AN=Acquisto NFT (con fiat o crypto)  //non più utilizzata, viene utilizzata la stessa nomenclatura delle crypto essendo entrambe criptoattività
         //VN=Vendita NFT (per Fiat o Crypto)   //non più utilizzata, viene utilizzata la stessa nomenclatura delle crypto essendo entrambe criptoattività
         //SN=Scambio NFT                       //non più utilizzata, viene utilizzata la stessa nomenclatura delle crypto essendo entrambe criptoattività
         //RW=Staking/caschback/airdrop etc....
         //CM=Commissioni/Fees
         
         List<String[]> lista=new ArrayList<>();
         int numMovimenti=listaMovimentidaConsolidare.size();
        // String dataa="";
         long Datalong;
         String data="";
         
         //System.out.println("Numero righi Binance : "+numMovimenti);
         TransazioneDefi Scambio=new TransazioneDefi();         
                        for (int k=0;k<numMovimenti;k++){
                            String RT[]=new String[ColonneTabella];
                            String movimento=listaMovimentidaConsolidare.get(k);
                            String movimentoSplittato[]=movimento.split(",");
                            data=movimentoSplittato[1];
                            data=FunzioniDate.Formatta_Data_UTC(data);
                            
                            
                            //Le nuove esportazioni restituiscono direttamente le informazioni nel formato data corretto
                            //quindi se la funzione precedente restituisce null prendo direttamente la data dal file senza elaborazione
                            //l'offset verrà utilizzato solo per il nuovo tipo di import
                            if (data==null)
                            {
                                data=movimentoSplittato[1];
                                //Siccome l'import è in UTC+X trovo il timestamp corretto
                                Datalong=FunzioniDate.ConvertiDatainLongSecondoUTC2(data,offset);
                                data=FunzioniDate.ConvertiDatadaLongAlSecondo(Datalong);
                            }
                           // System.out.println(data);
                            
                            Moneta Mon=new Moneta();
                            Mon.Moneta=movimentoSplittato[4];
                            Mon.Qta=new BigDecimal(movimentoSplittato[5]).toPlainString();
                            Mon.AssegnaTipoAuto();//Assegna il tipo della moneta in automatico
                            
                            
                            Datalong=FunzioniDate.ConvertiDatainLongSecondo(data);
                           
                            Prezzi.InfoPrezzo IP=Prezzi.DammiPrezzoInfoTransazione(Mon, null, Datalong, null,"binance");
                            Mon.InfoPrezzo=IP;
                                        if (IP==null)
                                            Mon.SetPrezzo("0");
                                        else 
                                        {
                                            Mon.SetPrezzo(IP.prezzoQta.toPlainString());
                                            RT[40]=IP.Ritorna40();
                                        }
                            //Mon.Prezzo = Prezzi.DammiPrezzoTransazione(Mon, null, Datalong, null, true, 10, null,"binance");
                           // String valoreEuro;// = new BigDecimal(Mon.Prezzo).setScale(2, RoundingMode.HALF_UP).toPlainString();
                           // String WalletSecondario=movimentoSplittato[2];
                           // WalletSecondario="Principale";
                            String CausaleOriginale=movimentoSplittato[3];
                              
                                                  
                            String movimentoConvertito=Mappa_Conversione_Causali.get(movimentoSplittato[3]);
                            if (data==null) {
                                movimentoConvertito=null;
                                movimento="FORMATO DATA ERRATO : "+movimento;
                            }
                            //else dataa=data.trim().substring(0, data.length()-3);
                           
                           if (movimentoConvertito==null)
                                {
                                //   System.out.println("Errore in importazione da CDCAPP csv: "+movimento);
                                   AccodaSconosciuti(movimento+"\n");
                                   TrasazioniSconosciute++;
                                }
                           else if (movimentoConvertito.trim().equalsIgnoreCase("CASHBACK")||
                                    movimentoConvertito.trim().equalsIgnoreCase("STAKING REWARDS")||
                                    movimentoConvertito.trim().equalsIgnoreCase("EARN")||
                                    movimentoConvertito.trim().equalsIgnoreCase("REWARD")||
                                    movimentoConvertito.trim().equalsIgnoreCase("ALTRE-REWARD")||
                                    movimentoConvertito.trim().equalsIgnoreCase("AIRDROP"))
                            {

                                RT = MovimentiCrypto.creaMovimento(Mon, null,
                                        "Binance", "Principale",
                                        Datalong, null, null, k + 1, 1, null, null, "A",
                                        null, movimentoConvertito, null);

                                if (RT != null) {
                                    RT[7]=CausaleOriginale;
                                    lista.add(RT);
                                }

                            }
                           else if (movimentoConvertito.trim().equalsIgnoreCase("DEPOSITO FIAT")||
                                   (movimentoConvertito.trim().equalsIgnoreCase("ACQUISTO CRYPTO")&&Mon.Tipo.equals("FIAT")&&!Funzioni.isNegativo(Mon.Qta))
                                   )
                            {
                                 RT = MovimentiCrypto.creaMovimento(Mon, null,
                                        "Binance", "Principale",
                                        Datalong, null, null, k + 1, 1, null, null, "A",
                                        null, movimentoConvertito, null);

                                if (RT != null) {
                                    RT[7]=CausaleOriginale;
                                    lista.add(RT);
                                }
                            }
                            else if (movimentoConvertito.trim().equalsIgnoreCase("PRELIEVO FIAT"))
                            {
                                RT = MovimentiCrypto.creaMovimento(Mon, null,
                                        "Binance", "Principale",
                                        Datalong, null, null, k + 1, 1, null, null, "A",
                                        null, movimentoConvertito, null);

                                //Cambio la descrizione in taluni casi particolari
                                if (RT != null) {
                                    if (Funzioni.isNegativo(Mon.Qta)) {
                                        if (CausaleOriginale.trim().equalsIgnoreCase("Binance Card Spending"))RT[5]="SPESA CON CARTA";
                                    }
                                    else{
                                        RT[5]="RIMBORSO SU CARTA";
                                    }
                                    RT[7]=CausaleOriginale;
                                    lista.add(RT);
                                }
                            }
                            else if (movimentoConvertito.trim().equalsIgnoreCase("VENDITA CRYPTO"))
                            {
                                //Vendita Crypto, ad esempio per pagamento tasse
                                RT = MovimentiCrypto.creaMovimento(Mon, null,
                                        "Binance", "Principale",
                                        Datalong, null, null, k + 1, 1, null, null, "A",
                                        null, movimentoConvertito, null);

                                if (RT != null) {
                                    RT[7]=CausaleOriginale;
                                    lista.add(RT);
                                }
                            }
                            else if (movimentoConvertito.trim().equalsIgnoreCase("COMMISSIONI"))
                            {
                                //il C dopo binance mi serve per far si che le commissioni le metta per ultime
                                RT = MovimentiCrypto.creaMovimento(Mon, null,
                                        "Binance", "Principale",
                                        Datalong, null, null, k + 1, 1, null, null, "A",
                                        null, movimentoConvertito, null);
                                if (RT != null) {
                                    RT[7]=CausaleOriginale;
                                    lista.add(RT);  
                                }                                
                            }
                            else if (movimentoConvertito.trim().equalsIgnoreCase("DUST-CONVERSION")||
                                    movimentoConvertito.trim().equalsIgnoreCase("SCAMBIO CRYPTO-CRYPTO")||
                                    (movimentoConvertito.trim().equalsIgnoreCase("ACQUISTO CRYPTO")&&Mon.Tipo.equals("FIAT")&&Funzioni.isNegativo(Mon.Qta))||
                                    (movimentoConvertito.trim().equalsIgnoreCase("ACQUISTO CRYPTO")&&!Mon.Tipo.equals("FIAT"))
                                    )
                            {

                                // serve solo per il calcolo della percentuale di cro da attivare
                                    Scambio.InserisciMoneteCEX(Mon,"Principale",CausaleOriginale,"");
                                   // System.out.println(CausaleOriginale+" - "+dataa+ " - "+Mon.Moneta+" _ "+Mon.Qta);

                           // se è l'ultimo movimento allora creo anche le righe

                                }
                                else if (movimentoConvertito.trim().equalsIgnoreCase("TRASFERIMENTO-CRYPTO-INTERNO"))
                            {
                               //I movimenti di trasferimento interno gli salto perchè non sono rilevanti sono dei semplici spostamenti
                                //all'interno dello stesso exchange.
                                //Sono ad esempio gli spostamenti in earn e ritorno, genererebbero solo tantissimi movimenti inutili e 
                                //appesantirebbero il database.
                            }
                               else if (movimentoConvertito.trim().equalsIgnoreCase("TRASFERIMENTO-CRYPTO")||
                                       movimentoConvertito.trim().equalsIgnoreCase("SCAMBIO DIFFERITO"))
                            {
                                RT = MovimentiCrypto.creaMovimento(Mon, null,
                                        "Binance", "Principale",
                                        Datalong, null, null, k + 1, 1, null, null, "A",
                                        null, movimentoConvertito, null);
                                if (RT != null) {
                                    RT[7]=CausaleOriginale;
                                    lista.add(RT);  
                                }           
                                
                                if (movimentoConvertito.trim().equalsIgnoreCase("SCAMBIO DIFFERITO"))
                                {
                                    //Gli scambi differiti li analizzarò poi alla fine di tutto
                                  //  String RTcopy[]=new String[ColonneTabella];
                                   // System.arraycopy(RT, 0, RTcopy, 0, ColonneTabella);
                                listaAutoinvest.add(RT);
                                }//else
                                 // {
                                      
                                 // }  
                                //La lista autoinvest serve per individuare i movimenti di autoinvest che sono degli scambi differiti e successivamente analizzarla e sistemarli
                               // else if (movimentoConvertito.trim().equalsIgnoreCase("SCAMBIO DIFFERITO"))listaAutoinvest.add(RT);
                            }
                           else
                                    {
                                        //qui ci saranno tutti i movimenti scartati
                                    //    System.out.println(movimento);
                                        AccodaSconosciuti(movimento+"\n");
                                        TrasazioniSconosciute++;
                                    }
                           
                           
                        }
                              
                        //Mancano le transazioni di solo acquisto o solo vendita!!!!!!!
                        
                            // A fine ciclo verifico se ho degli scambi da inserire e li inserisco
                            // Li inserisco alla fine perchè non so quando teminino                        
                            List<String[]> lista2=RitornaScambi(Scambio,data,"Binance",null);
                            lista.addAll(lista2);
        //Se ci sono degli id duplicati questa funzione li rende univoci                
        //Le commissioni di Binance sono commissioni di scambio: vanno sullo scambio ricostruito se c'e'
        CommissioniCollegate.CollegaGruppo(lista, lista2);
        lista=CreaListaConIDUnivoco(lista);  
        return lista;
    }   
     
    /**
 * Consolida le righe grezze già categorizzate del CSV OKX ({@link #Ex_OKX_Importa}) in movimenti completi
 * nel formato standard dell'applicazione, integrando gli eventuali movimenti di auto-invest.
 * @param listaMovimentidaConsolidare righe grezze del CSV, già filtrate e in formato intermedio
 * @param Mappa_Conversione_Causali mappa causale originale → categoria interna
 * @param listaAutoinvest righe relative ai piani di auto-invest, da integrare nel consolidamento
 * @return la lista di righe di movimento consolidate nel formato standard dell'applicazione
 */
/**
 * Decide il numero di movimento da usare nell'identificativo di una riga di commissione OKX.
 *
 * <p>È una scelta che tocca la <b>deduplica</b>, non l'estetica dell'ID. Il numero di movimento entra
 * nell'identificativo, e usare la posizione della riga nel gruppo di consolidamento lo rende dipendente da
 * <i>quali altre righe sono state scaricate insieme</i>: lo stesso bill, preso una volta dai 3 mesi di
 * {@code account/bills-archive} e una volta dall'archivio trimestrale — due finestre che si sovrappongono —
 * si trova in posizioni diverse e ottiene due identificativi diversi. Il risultato è che la stessa
 * commissione entra <b>due volte</b> invece di essere riconosciuta come già presente.
 *
 * <p>Verificato su movimenti veri: decine di commissioni duplicate in un solo mese, ognuna con lo stesso
 * {@code billId}, la stessa data e la stessa quantità, e identificativi che differivano soltanto per questo
 * contatore ({@code _001_} contro {@code _002_}, {@code _003_}, {@code _011_}).
 *
 * <p>Quando l'ID originale c'è — e sui bill di OKX c'è sempre — è già univoco ed è già dentro
 * l'identificazione del movimento: il contatore diventa ridondante e va tenuto fisso, così l'identificativo
 * dipende solo dal movimento e non da come lo si è scaricato. Resta il vecchio comportamento come ripiego
 * per le righe senza ID originale, dove il contatore è l'unica cosa che le distingue.
 *
 * @param IDOriginale identificativo del bill così come arriva da OKX; può essere vuoto o {@code null}
 * @param posizioneNelGruppo indice della riga dentro il gruppo di consolidamento, a base zero
 * @return il numero di movimento da passare a {@code creaMovimento}
 */
static int Ex_OKX_NumMovimentoCommissione(String IDOriginale, int posizioneNelGruppo) {
    if (IDOriginale != null && !IDOriginale.isBlank()) return 1;
    return posizioneNelGruppo + 1;
}

/**
 * Scrive nelle note di un movimento OKX su derivati il contratto su cui si e' operato. Il campo 7 della riga
 * intermedia lo porta da {@code convertOKXBills}. Le note si scrivono direttamente e non da {@code creaMovimento}, che
 * toglie i trattini bassi dei nomi e storpierebbe {@code BTC-USD_UM_XPERP-991231}. Un movimento che ha gia' delle note
 * non le perde. Non fa nulla per un movimento che non e' un derivato o senza contratto.
 *
 * @param RT il movimento appena creato
 * @param tipoDerivato il tipo di derivato della riga, vuoto se non lo e'
 * @param contratto {@code instId} del bill, anche vuoto
 */
static void NotaContrattoDerivato(String[] RT, String tipoDerivato, String contratto) {
    if (RT == null || tipoDerivato == null || tipoDerivato.isEmpty() || contratto == null || contratto.isBlank()) return;
    String nota = "Contratto " + contratto.trim();
    RT[21] = RT[21] == null || RT[21].isBlank() ? nota : RT[21] + " - " + nota;
}

public static List<String[]> Ex_OKX_Consolida(List<String[]> listaMovimentidaConsolidare, Map<String, String> Mappa_Conversione_Causali, List<String[]> listaAutoinvest) {

        //int mov è un indice che viene aggiunto all'ID per permettere a più transazioni con lo stesso id di coesistere
        //es. ho sue scambi identici alla stessa ora su 2 movimenti consolidati diversi, in questo caso idichero a un movimento Mov=1 e all'altro Mov=2
        //PER ID TRANSAZIONE QUESTI SONO GLI ACRONIMI
        //TI=Trasferimento Interno
        //TC=Trasferimento Criptoattività          -> non dovrebbe essere utilizzato
        //DC=Deposito Criptoattività
        //PC=Prelievo Criptoattività
        //DF=Deposito Fiat
        //PF=Prelievo Fiat
        //SF=Scambio Fiat                          -> Non utilizzato
        //TF=Trasferimento Fiat                    -> non dovrebbe essere utilizzato
        //AC=Acquisto Criptoattività (con FIAT)
        //VC=Vendita Criptoattività (per FIAT)
        //SC=Scambio Criptoattività
        //AN=Acquisto NFT (con fiat o crypto)  //non più utilizzata, viene utilizzata la stessa nomenclatura delle crypto essendo entrambe criptoattività
        //VN=Vendita NFT (per Fiat o Crypto)   //non più utilizzata, viene utilizzata la stessa nomenclatura delle crypto essendo entrambe criptoattività
        //SN=Scambio NFT                       //non più utilizzata, viene utilizzata la stessa nomenclatura delle crypto essendo entrambe criptoattività
        //RW=Staking/caschback/airdrop etc....
        //CM=Commissioni/Fees
        /*ListaMovimentidaConsolidare ->
            [0]=Data
            [1]=Wallet Principale
            [2]=Wallet Secondario
            [3]=Tipologia di Movimento 
         (CASHBACK,STAKING REWARDS,EARN,REWARD,ALTRE-REWARD,DEPOSITO FIAT,ACQUISTO CRYPTO,PRELIEVO FIAT,COMMISSIONI,DUST-CONVERSION,
         SCAMBIO CRYPTO-CRYPTO,ACQUISTO CRYPTO,TRASFERIMENTO-CRYPTO-INTERNO,TRASFERIMENTO-CRYPTO,SCAMBIO DIFFERITO,NON CONSIDERARE)
            [4]=Causale Originale
            [5]=Moneta
            [6]=Qta
            [7]=
            [8]=
            [9]=
            [10]=
            [11]=Moneta fee
            [12]=Qta fee
            [13]=
            [14]=ID Originale
            [15]=Se "SI" creo un movimento opposto sul Wallet di Destinazione 
            [16]=Wallet Destinazione
            [17]=Giacenza Iniziale
            [18]=Giacenza Finale
         
         */
        List<String[]> lista = new ArrayList<>();
        int numMovimenti = listaMovimentidaConsolidare.size();
        long Datalong;
        String data = "";
        String WalletPrincipale = "";
        String IDOriginale;
        TransazioneDefi Scambio = new TransazioneDefi();
        List<String[]> CommissioniScambio = new ArrayList<>();
        for (int k = 0; k < numMovimenti; k++) {
            int InizioRiga = lista.size();
            boolean RigaNelloScambio = false;
            String RT[];
            String movimentoSplittato[] = listaMovimentidaConsolidare.get(k);
            data = movimentoSplittato[0];
            //Fill su un contratto (OKXDerivati): margine parcheggiato e token, senza prezzi da cercare. Gli altri movimenti
            //dello stesso fill (pnl, commissione) sono righe a parte e seguono la strada di sempre.
            if (OKXDerivati.IsRiga(movimentoSplittato)) {
                WalletPrincipale = movimentoSplittato[1];
                lista.addAll(OKXDerivati.CreaMovimenti(movimentoSplittato));
                continue;
            }
            Moneta Mon = new Moneta();
            Mon.Moneta = movimentoSplittato[5];
            Mon.Qta = new BigDecimal(movimentoSplittato[6]).toPlainString();
            Mon.AssegnaTipoAuto();
            Datalong = FunzioniDate.ConvertiDatainLongSecondo(data);

            //La parte del prezzo va sempre messa nel caso in cui ci siano scambi tipo dust conversion
            //altrimenti il sistema non riesce a calcolare le percentuali per la divisione degli scambi.
            //Fonte "okx" esplicita: condivisa fra l'import CSV storico e quello via API (entrambi passano
            //da questa funzione), cosi' un prezzo gia' scaricato da OKX per lo stesso istante non viene
            //scartato a favore di un altro exchange scelto per caso dalla ricerca senza preferenza.
            Prezzi.InfoPrezzo IP = Prezzi.DammiPrezzoInfoTransazione(Mon, null, Datalong, null, "okx");
            if (IP == null) {
                Mon.SetPrezzo("0");
            } else {
                Mon.SetInfoPrezzo(IP);
            }

            WalletPrincipale = movimentoSplittato[1];
            String WalletSecondario = movimentoSplittato[2];
            String CausaleOriginale = movimentoSplittato[4];
            IDOriginale = movimentoSplittato[14];

            //Futures, perpetui e opzioni (causale "Sell|SWAP"...): identificati con il marcatore derivato e segnalati
            //nel resoconto. Il calcolo resta quello delle cripto-attivita', come per ogni derivato (vedi Derivati).
            String tipoDerivato = CcxtInterop.TipoDerivatoDaCausaleOKX(CausaleOriginale);
            if (!tipoDerivato.isEmpty()) SegnalaCausaleDerivato(CausaleOriginale);
            long TimeStamp = FunzioniDate.ConvertiDatainLongSecondo(data);

            String movimentoConvertito = movimentoSplittato[3];
            //Prima di tutto controllo se il movimento ha delle fee e qualora dovesse averle creo il movimento
            //=== COMMISSIONI ===
            if (!movimentoSplittato[12].isEmpty()) {
                Moneta m = new Moneta();
                m.Moneta = movimentoSplittato[11];
                m.Qta = movimentoSplittato[12];
                m.AssegnaTipoAuto();

                int numMovimentoFee = Ex_OKX_NumMovimentoCommissione(IDOriginale, k);

                RT = MovimentiCrypto.creaMovimento(m, null,
                        WalletPrincipale, WalletSecondario,
                        TimeStamp, null,
                        null, numMovimentoFee, 1, null, null, "A",
                        IDOriginale, "COMMISSIONI", WalletPrincipale + IDOriginale);
                if (RT != null) {
                    lista.add(RT);
                    Derivati.Marca(RT, tipoDerivato.isEmpty() ? "" : Derivati.COMMISSIONE);
                    NotaContrattoDerivato(RT, tipoDerivato, movimentoSplittato[7]);
                }

            }

            if (movimentoSplittato[3].isBlank()) {
                //non faccio nulla tanto ho già salvato il movimento nel primo ciclo
                //altrimenti vado a vanti
            } else if (movimentoConvertito.trim().equalsIgnoreCase("CASHBACK")
                    || movimentoConvertito.trim().equalsIgnoreCase("STAKING REWARDS")
                    || movimentoConvertito.trim().equalsIgnoreCase("EARN")
                    || movimentoConvertito.trim().equalsIgnoreCase("REWARD")
                    || movimentoConvertito.trim().equalsIgnoreCase("ALTRE-REWARD")
                    || movimentoConvertito.trim().equalsIgnoreCase("DEPOSITO FIAT")
                    || movimentoConvertito.trim().equalsIgnoreCase("ACQUISTO CRYPTO")
                    || movimentoConvertito.trim().equalsIgnoreCase("PRELIEVO FIAT")
                    || movimentoConvertito.trim().equalsIgnoreCase("COMMISSIONI")
                    || movimentoConvertito.trim().equalsIgnoreCase("TRASFERIMENTO-CRYPTO")) //SE commissioni aggiungo una C automatica nella funzione generale successiva
            {
                RT = MovimentiCrypto.creaMovimento(Mon, null,
                        WalletPrincipale, WalletSecondario,
                        TimeStamp, null,
                        null, k + 1, 1, null, null, "A",
                        IDOriginale, movimentoConvertito, WalletPrincipale + IDOriginale);
                if (RT != null) {
                    lista.add(RT);
                    RT[7] = CausaleOriginale;
                    Derivati.Marca(RT, tipoDerivato);
                    NotaContrattoDerivato(RT, tipoDerivato, movimentoSplittato[7]);
                }
            }
            
            else if (movimentoConvertito.trim().equalsIgnoreCase("DUST-CONVERSION")
                    || movimentoConvertito.trim().equalsIgnoreCase("SCAMBIO CRYPTO-CRYPTO")
                    || (movimentoConvertito.trim().equalsIgnoreCase("ACQUISTO CRYPTO") && Mon.Tipo.equals("FIAT") && Funzioni.isNegativo(Mon.Qta))
                    || (movimentoConvertito.trim().equalsIgnoreCase("ACQUISTO CRYPTO") && !Mon.Tipo.equals("FIAT"))) {
                // serve solo per il calcolo della percentuale di cro da attivare
                Scambio.InserisciMoneteCEX(Mon, WalletSecondario, CausaleOriginale, IDOriginale);
                RigaNelloScambio = true;

                // se è l'ultimo movimento allora creo anche le righe
            } else if (movimentoConvertito.trim().equalsIgnoreCase("TRASFERIMENTO-CRYPTO-INTERNO")) {

                //come prima cosa devo individuare il portafoglio nel quale vanno i token
                // String Wallet=movimentoSplittato[16];
                RT = MovimentiCrypto.creaMovimento(Mon, null,
                        WalletPrincipale, WalletSecondario,
                        TimeStamp, null,
                        null, k + 1, 1, null, null, "A",
                        IDOriginale, movimentoConvertito, WalletPrincipale + IDOriginale);
                if (RT != null) {
                    lista.add(RT);
                    RT[7] = CausaleOriginale;
                }

                //Se si creo anche il movimento opposto che arriva a destinazione
                //oppure parte dall'origine
                if (movimentoSplittato[15].equalsIgnoreCase("SI")) {
                    //System.out.println("Ma qui ci arrivo???");
                    Mon.InvertiQta();
                    RT = MovimentiCrypto.creaMovimento(Mon, null,
                            WalletPrincipale, movimentoSplittato[16],
                            TimeStamp, null,
                            null, k + 1, 1, null, null, "A",
                            IDOriginale, movimentoConvertito, WalletPrincipale + IDOriginale);
                    if (RT != null) {
                        lista.add(RT);
                        RT[7] = CausaleOriginale;                       
                    }

                } else if (movimentoConvertito.trim().equalsIgnoreCase("SCAMBIO DIFFERITO")) {

                    RT = MovimentiCrypto.creaMovimento(Mon, null,
                            WalletPrincipale, WalletSecondario,
                            TimeStamp, null,
                            null, k + 1, 1, null, null, "A",
                            IDOriginale, movimentoConvertito, WalletPrincipale + IDOriginale);
                    if (RT != null) {
                        lista.add(RT);
                        RT[7] = CausaleOriginale;
                        //Gli scambi differiti li analizzarò poi alla fine di tutto
                        //La lista autoinvest serve per individuare i movimenti di autoinvest che sono degli scambi differiti e successivamente analizzarla e sistemarli
                        listaAutoinvest.add(RT);
                    }

                    //La lista autoinvest serve per individuare i movimenti di autoinvest che sono degli scambi differiti e successivamente analizzarla e sistemarli
                } else if (movimentoConvertito.trim().equalsIgnoreCase("NON CONSIDERARE")) {

                } else {
                    //qui ci saranno tutti i movimenti scartati
                    //    System.out.println(movimento);
                    AccodaSconosciuti(movimentoSplittato[3] + " SCONOSCIUTO\n");
                    TrasazioniSconosciute++;
                }

            }
            //Commissione della riga: va sui movimenti prodotti dalla riga stessa, oppure, se la riga e' una
            //gamba di uno scambio, sullo scambio che RitornaScambi ricostruira' a fine ciclo
            List<String[]> RigheDiK = new ArrayList<>(lista.subList(InizioRiga, lista.size()));
            if (RigaNelloScambio) {
                for (String[] r : RigheDiK) if (CommissioniCollegate.isCommissione(r)) CommissioniScambio.add(r);
            } else CommissioniCollegate.CollegaGruppo(RigheDiK);
        }

        // A fine ciclo verifico se ho degli scambi da inserire e li inserisco
        // Li inserisco alla fine perchè non so quando teminino
        //  if (k == numMovimenti - 1) {
        List<String[]> lista2 = RitornaScambi(Scambio, data, WalletPrincipale, WalletPrincipale+"$IDE$");
        lista.addAll(lista2);
        //Le commissioni delle righe confluite nello scambio appartengono allo scambio ricostruito
        CommissioniCollegate.Collega(lista2, CommissioniScambio);
        
        //Se ci sono degli id duplicati questa funzione li rende univoci                
        lista=CreaListaConIDUnivoco(lista);  
        return lista;
    }  
    
         
    /**
     * Consolida righe grezze in formato "singola riga" (un'unica riga CSV rappresenta l'intero movimento, a
     * differenza dei formati multi-riga come Binance/OKX) in movimenti completi nel formato standard
     * dell'applicazione, usato ad esempio da Tatax e Crypto.com Exchange. Ogni riga viene classificata secondo
     * le categorie in {@code Mappa_Conversione_Causali} e convertita nel corrispondente tipo di movimento
     * (trasferimento interno, deposito/prelievo, acquisto/vendita, scambio, ecc.).
     * @param listaMovimentidaConsolidare righe grezze da consolidare, una per movimento
     * @param Mappa_Conversione_Causali mappa causale originale → categoria interna
     * @param FontePrezzi fonte da usare per il recupero del prezzo dei movimenti
     * @return la lista di righe di movimento consolidate nel formato standard dell'applicazione
     */
    public static List<String[]> ConsolidaMovimentiSingolaRiga(List<String[]> listaMovimentidaConsolidare, Map<String, String> Mappa_Conversione_Causali, String FontePrezzi) {

        //int mov è un indice che viene aggiunto all'ID per permettere a più transazioni con lo stesso id di coesistere
        //es. ho sue scambi identici alla stessa ora su 2 movimenti consolidati diversi, in questo caso idichero a un movimento Mov=1 e all'altro Mov=2
        //PER ID TRANSAZIONE QUESTI SONO GLI ACRONIMI
        //TI=Trasferimento Interno
        //TC=Trasferimento Criptoattività          -> non dovrebbe essere utilizzato
        //DC=Deposito Criptoattività
        //PC=Prelievo Criptoattività
        //DF=Deposito Fiat
        //PF=Prelievo Fiat
        //SF=Scambio Fiat                          -> Non utilizzato
        //TF=Trasferimento Fiat                    -> non dovrebbe essere utilizzato
        //AC=Acquisto Criptoattività (con FIAT)
        //VC=Vendita Criptoattività (per FIAT)
        //SC=Scambio Criptoattività
        //AN=Acquisto NFT (con fiat o crypto)  //non più utilizzata, viene utilizzata la stessa nomenclatura delle crypto essendo entrambe criptoattività
        //VN=Vendita NFT (per Fiat o Crypto)   //non più utilizzata, viene utilizzata la stessa nomenclatura delle crypto essendo entrambe criptoattività
        //SN=Scambio NFT                       //non più utilizzata, viene utilizzata la stessa nomenclatura delle crypto essendo entrambe criptoattività
        //RW=Staking/caschback/airdrop etc....
        //CM=Commissioni/Fees
        /*ListaMovimentidaConsolidare ->
            [0]=Data
            [1]=Wallet Principale
            [2]=Wallet Secondario
            [3]=Tipologia di Movimento 
         (CASHBACK,STAKING REWARDS,EARN,REWARD,ALTRE-REWARD,DEPOSITO FIAT,ACQUISTO CRYPTO,PRELIEVO FIAT,COMMISSIONI,DUST-CONVERSION,
         SCAMBIO CRYPTO-CRYPTO,ACQUISTO CRYPTO,TRASFERIMENTO-CRYPTO-INTERNO,TRASFERIMENTO-CRYPTO,SCAMBIO DIFFERITO,NON CONSIDERARE)
            [4]=Causale Originale
            [5]=Moneta
            [6]=Qta
            [7]=Address Moneta
            [8]=Valore Originale in EURO
            [9]=ID Originale
            [10]=Rete
         
         */
        List<String[]> lista = new ArrayList<>();
        int numMovimenti = listaMovimentidaConsolidare.size();

        long Datalong;
        String data = "";
        String WalletPrincipale = "";
        String IDOriginale;
        //String FontePrz = null;
        TransazioneDefi Scambio = new TransazioneDefi();
        for (int k = 0; k < numMovimenti; k++) {
            //System.out.println("sono qui");
            String FontePrz = null;
            String RT[];
            String movimentoSplittato[] = listaMovimentidaConsolidare.get(k);
            data = movimentoSplittato[0];
            Moneta Mon = new Moneta();
            Mon.Moneta = movimentoSplittato[5];
            Mon.Qta = new BigDecimal(movimentoSplittato[6]).toPlainString();
            Mon.MonetaAddress = movimentoSplittato[7];
            Datalong = FunzioniDate.ConvertiDatainLongSecondo(data);

            if (Mon.Moneta.equalsIgnoreCase("EUR") || Mon.Moneta.equalsIgnoreCase("USD")) {
                Mon.Tipo = "FIAT";
            } else {
                Mon.Tipo = "Crypto";
            }

            //=========== GESTIONE DEL PREZZO DELLA MONETA ===============
            Prezzi.InfoPrezzo IP;
            //Recupero il prezzo corretto, mi servira per passarlo alla funzione TransazioneDefi.InserisciMoneteCEX
            if (movimentoSplittato[8].isBlank()) {
                IP = Prezzi.DammiPrezzoInfoTransazione(Mon, null, Datalong, null, FontePrezzi);
                if (IP == null) {
                    Mon.Prezzo = "0";//è volutamente valorizzato a 0 e non 0.00 in modo che venga riconosciuto che è un movimento senza prezzo
                } else {

                    if (IP.prezzoQta == null) {
                        IP.prezzoQta = Mon.GetQtaBD().multiply(IP.prezzoUnitario).abs();

                    }
                    Mon.Prezzo = IP.prezzoQta.toPlainString();
                    Mon.InfoPrezzo = IP;
                }
            } else {
                Mon.Prezzo = movimentoSplittato[8];
                FontePrz = "CSV";
                Mon.setFontePrezzo("CSV");
            }

            //============================================================
            WalletPrincipale = movimentoSplittato[1];
            String WalletSecondario = movimentoSplittato[2];
            String CausaleOriginale = movimentoSplittato[4];
            IDOriginale = movimentoSplittato[9];
            long TimeStamp = FunzioniDate.ConvertiDatainLongSecondo(data);

            String movimentoConvertito = Mappa_Conversione_Causali.get(movimentoSplittato[3]);
            if (movimentoConvertito == null) {
                movimentoConvertito = movimentoSplittato[3];
            }

            if (movimentoSplittato[3].isBlank()) {
                //non faccio nulla tanto ho già salvato il movimento nel primo ciclo
                //altrimenti vado a vanti
            } else if (movimentoConvertito.trim().equalsIgnoreCase("CASHBACK")
                    || movimentoConvertito.trim().equalsIgnoreCase("STAKING REWARDS")
                    || movimentoConvertito.trim().equalsIgnoreCase("EARN")
                    || movimentoConvertito.trim().equalsIgnoreCase("REWARD")
                    || movimentoConvertito.trim().equalsIgnoreCase("ALTRE-REWARD")
                    || movimentoConvertito.trim().equalsIgnoreCase("AIRDROP")
                    || movimentoConvertito.trim().equalsIgnoreCase("COMMISSIONI")
                    || movimentoConvertito.trim().equalsIgnoreCase("TRASFERIMENTO-CRYPTO")) {

                //String IDdaDare = RT[0]=data.replaceAll(" |-|:", "") +"_"+WalletPrincipale+IDOriginale+"_"+String.valueOf(k+1)+ "_1_RW";
                RT = MovimentiCrypto.creaMovimento(Mon, null, 
                        WalletPrincipale, WalletSecondario, 
                        TimeStamp, movimentoSplittato[8], 
                        FontePrz, k + 1, 1, null, null, "A", 
                        IDOriginale, movimentoConvertito,null);
                if (RT != null) {
                    lista.add(RT);
                }

            } else if (movimentoConvertito.trim().equalsIgnoreCase("DUST-CONVERSION")
                    || movimentoConvertito.trim().equalsIgnoreCase("SCAMBIO CRYPTO-CRYPTO")
                    || (movimentoConvertito.trim().equalsIgnoreCase("ACQUISTO CRYPTO") && Mon.Tipo.equals("FIAT") && Funzioni.isNegativo(Mon.Qta))
                    || (movimentoConvertito.trim().equalsIgnoreCase("ACQUISTO CRYPTO") && !Mon.Tipo.equals("FIAT"))) {

                Scambio.InserisciMoneteCEX(Mon, WalletSecondario, CausaleOriginale, IDOriginale);

                // se è l'ultimo movimento allora creo anche le righe
            } else if (movimentoConvertito.trim().equalsIgnoreCase("TRASFERIMENTO-CRYPTO-INTERNO")) {

                //come prima cosa devo individuare il portafoglio nel quale vanno i token
                RT = MovimentiCrypto.creaMovimento(Mon, null, WalletPrincipale, WalletSecondario, TimeStamp, movimentoSplittato[8], FontePrz, k + 1, 1, null, null, "A", IDOriginale, movimentoConvertito,null);
                if (RT != null) {
                    lista.add(RT);
                }
                //Se si creo anche il movimento opposto che arriva a destinazione
                //oppure parte dall'origine
                if (movimentoSplittato[15].equalsIgnoreCase("SI")) {
                    Mon.InvertiQta();
                    RT = MovimentiCrypto.creaMovimento(Mon, null, WalletPrincipale, movimentoSplittato[16], TimeStamp, movimentoSplittato[8], FontePrz, k + 1, 1, null, null, "A", IDOriginale, movimentoConvertito,null);
                    if (RT != null) {
                        lista.add(RT);
                    }

                }

            } else if (movimentoConvertito.trim().equalsIgnoreCase("NON CONSIDERARE")) {

            } else {
                //qui ci saranno tutti i movimenti scartati
                AccodaSconosciuti(movimentoSplittato[3] + " SCONOSCIUTO\n");
                TrasazioniSconosciute++;
            }

        }

        // A fine ciclo verifico se ho degli scambi da inserire e li inserisco
        // Li inserisco alla fine perchè non so quando teminino
        List<String[]> lista2=RitornaScambi(Scambio,data,WalletPrincipale,null);
        lista.addAll(lista2);
        
        //Se ci sono degli id duplicati questa funzione li rende univoci                
        //Commissioni del gruppo sullo scambio ricostruito, se c'e', altrimenti sugli altri movimenti
        CommissioniCollegate.CollegaGruppo(lista, lista2);
        lista=CreaListaConIDUnivoco(lista);  
        return lista;
    }
          
    
    /**
     * @param numero numero come stringa decimale
     * @return {@code numero} senza zeri decimali finali superflui, oppure {@code numero} invariato se non è un valore numerico valido
     */
    public static String Funzioni_RitornaNumeroSenzaZeriFinali(String numero){
        if (Funzioni.isNumeric(numero, false)){
            return new BigDecimal(numero).stripTrailingZeros().toPlainString();
        }
        else return numero;
    }
    
    /**
     * Consolida le righe grezze di export CoinTracking ({@link #Ex_CoinTracking_ImportaOLD}) in movimenti
     * completi nel formato standard dell'applicazione.
     * @param listaMovimentidaConsolidare righe grezze del CSV CoinTracking, già filtrate e in formato intermedio
     * @param Exchange nome dell'exchange di provenienza dei movimenti nel file
     * @param PrezzoZero se {@code true} assegna prezzo zero ai movimenti senza prezzo invece di provare a recuperarlo
     * @return la lista di righe di movimento consolidate nel formato standard dell'applicazione
     */
    public static List<String[]> Ex_CoinTracking_ConsolidaMovimenti(List<String> listaMovimentidaConsolidare, String Exchange, boolean PrezzoZero) {
        //PER ID TRANSAZIONE QUESTI SONO GLI ACRONIMI
        //TI=Trasferimento Interno
        //TC=Trasferimento Criptoattività          -> non dovrebbe essere utilizzato
        //DC=Deposito Criptoattività
        //PC=Prelievo Criptoattività
        //DF=Deposito Fiat
        //PF=Prelievo Fiat
        //SF=Scambio Fiat                          -> Non utilizzato
        //TF=Trasferimento Fiat                    -> non dovrebbe essere utilizzato
        //AC=Acquisto Criptoattività (con FIAT)
        //VC=Vendita Criptoattività (per FIAT)
        //SC=Scambio Criptoattività
        //AN=Acquisto NFT (con fiat o crypto)  //non più utilizzata, viene utilizzata la stessa nomenclatura delle crypto essendo entrambe criptoattività
        //VN=Vendita NFT (per Fiat o Crypto)   //non più utilizzata, viene utilizzata la stessa nomenclatura delle crypto essendo entrambe criptoattività
        //SN=Scambio NFT                       //non più utilizzata, viene utilizzata la stessa nomenclatura delle crypto essendo entrambe criptoattività
        //RW=Staking/caschback/airdrop etc....
        //CM=Commissioni/Fees

        List<String[]> lista = new ArrayList<>();
        int numMovimenti = listaMovimentidaConsolidare.size();

        for (int k = 0; k < numMovimenti; k++) {

            String RT[];
            String movimento = listaMovimentidaConsolidare.get(k);
            String movimentoSplittato[] = movimento.split(",",-1);
            
            
            boolean CTcommissioniNew = false;
            boolean CTtradizionale = true;//è a true se è il file con 13 colonne altrimenti è a false
            if (movimentoSplittato.length != 13) {
                CTtradizionale = false;
            }

            String ME, MU, QtaU, QtaE, Exch, data;
            Moneta MonU = new Moneta();
            Moneta MonE = new Moneta();
            Moneta MonC = new Moneta();//MonetaCommissioni
            
            String AddressProvenienza="";
            String AddressDestinazione="";
            String HashTansazione="";
            String Tipologia = movimentoSplittato[0].trim();
            if (CTtradizionale) {
                QtaE = Funzioni_RitornaNumeroSenzaZeriFinali(movimentoSplittato[1]);
                MonE.SetQta(QtaE);
                ME = movimentoSplittato[2].trim();
                MonE.SetNome(ME);

                QtaU = Funzioni_RitornaNumeroSenzaZeriFinali(movimentoSplittato[5]);
                MonU.SetQta("-" + QtaU);

                MU = movimentoSplittato[6].trim();
                MonU.SetNome(MU);
                //PrzE = movimentoSplittato[4].trim();
                if (Funzioni.isNumeric(movimentoSplittato[4].trim(), false)&&
                        new BigDecimal(movimentoSplittato[4]).compareTo(BigDecimal.ZERO)!=0
                        ){
                    MonE.SetPrezzo(movimentoSplittato[4].trim());
                    MonE.setFontePrezzo("Cointraking");
                }
                //PrzU = movimentoSplittato[8].trim();
                if (Funzioni.isNumeric(movimentoSplittato[8].trim(), false)&&
                        new BigDecimal(movimentoSplittato[8]).compareTo(BigDecimal.ZERO)!=0
                        ){
                MonU.SetPrezzo(movimentoSplittato[8].trim());
                MonU.setFontePrezzo("Cointraking");
                }
                MonE.AssegnaTipoAuto();
                MonU.AssegnaTipoAuto();
                Exch = movimentoSplittato[10].trim();
                data = movimentoSplittato[12].trim();
            } else {
                //Quindi il movimento è lungo 16
                QtaE = Funzioni_RitornaNumeroSenzaZeriFinali(movimentoSplittato[1]);
                MonE.SetQta(QtaE);
                ME = movimentoSplittato[2].trim();
                MonE.SetNome(ME);
                QtaU = "-" + Funzioni_RitornaNumeroSenzaZeriFinali(movimentoSplittato[3]);
                MonU.SetQta(QtaU);
                MU = movimentoSplittato[4].trim();
                MonU.SetNome(MU);
                Exch = movimentoSplittato[7].trim();
                data = movimentoSplittato[10].trim();

                String QtaC="-" +Funzioni_RitornaNumeroSenzaZeriFinali(movimentoSplittato[5]);
                MonC.SetQta(QtaC);
                MonC.SetNome(movimentoSplittato[6].trim());

                MonE.AssegnaTipoAuto();
                MonU.AssegnaTipoAuto();
                MonC.AssegnaTipoAuto();

                                
                AddressProvenienza=movimentoSplittato[11].trim();
                AddressDestinazione=movimentoSplittato[12].trim();
                HashTansazione=movimentoSplittato[13].trim();
                
                //System.out.println("s "+HashTansazione);
                
                if (ME.equals(MonC.GetNome()) && !ME.isBlank()) {
                    //Sommo le commissioni alla QtaEntrata se sono della stessa moneta
                    QtaE = new BigDecimal(QtaE).add(new BigDecimal(MonC.GetQta()).abs()).stripTrailingZeros().toPlainString();
                    MonE.SetQta(QtaE);
                    CTcommissioniNew = true;
                }
                if (MU.equals(MonC.GetNome()) && !MU.isBlank()) {
                    //In questo caso sommo lo stesso la qta delle commissionianche se in realtà è una sottrazione perche la qtu è negativa
                    QtaU = new BigDecimal(QtaU).add(new BigDecimal(MonC.GetQta()).abs()).stripTrailingZeros().toPlainString();
                    MonU.SetQta(QtaU);
                    CTcommissioniNew = true;
                }

            }
            // System.out.println(movimentoSplittato[9]);
            Long Datalong = FunzioniDate.ConvertiDatainLongSecondo(data);

            if (Tipologia.equalsIgnoreCase("Trade") || Tipologia.equalsIgnoreCase("Operazione")) {

                //==== PARTE DEL TRADE =====
                RT = MovimentiCrypto.creaMovimento(MonU, MonE,
                        Exchange, Exch,
                        Datalong, null, null, k + 1, 1, null, null, "A",
                        HashTansazione, "SCAMBIO CRYPTO", null);

                if (RT != null) {
                    
                    RT[36] = AddressProvenienza;
                    RT[37] = AddressDestinazione;
                    RT[7] = Tipologia;
                    lista.add(RT);
                }

                String[] RTScambio = RT;
                //==== PARTE DELLE COMMISSIONI ====
                if (CTcommissioniNew) {
                    //Commissioni
                    RT = MovimentiCrypto.creaMovimento(MonC, null,
                            Exchange, Exch,
                            Datalong, null, null, k + 1, 1, null, null, "A",
                            HashTansazione, "COMMISSIONI", null);

                    if (RT != null) {
                        RT[7] = Tipologia;
                        lista.add(RT);
                    }
                    //La commissione e' sulla stessa riga del CSV dello scambio: appartiene a lui
                    CommissioniCollegate.Collega(RTScambio, RT);
                    //Se l'importazione è quella dal file completo devo gestire anche le fee

                }
            } else if (Tipologia.equalsIgnoreCase("Other Income")
                    || Tipologia.equalsIgnoreCase("Altri redditi")
                    || Tipologia.equalsIgnoreCase("Reddito da interessi")
                    || Tipologia.equalsIgnoreCase("Ricompensa / Bonus")) {
                //Rewards di vario tipo
                RT = MovimentiCrypto.creaMovimento(MonU, MonE,
                        Exchange, Exch,
                        Datalong, null, null, k + 1, 1, null, null, "A",
                        HashTansazione, "ALTRE-REWARD", null);

                if (RT != null) {
                    RT[36] = AddressProvenienza;
                    RT[37] = AddressDestinazione;
                    RT[7] = Tipologia;
                    lista.add(RT);
                }
            } else if (Tipologia.equalsIgnoreCase("Staking")) {
                //Rewards di vario tipo
                //Rewards di vario tipo
                RT = MovimentiCrypto.creaMovimento(null, MonE,
                        Exchange, Exch,
                        Datalong, null, null, k + 1, 1, null, null, "A",
                        HashTansazione, "STAKING REWARD", null);

                if (RT != null) {
                    RT[36] = AddressProvenienza;
                    RT[37] = AddressDestinazione;
                    RT[7] = Tipologia;
                    lista.add(RT);
                }

            } else if (Tipologia.equalsIgnoreCase("Other Fee")
                    || Tipologia.equalsIgnoreCase("Altra commissione")) {
                //Commissioni
                RT = MovimentiCrypto.creaMovimento(MonU, null,
                        Exchange, Exch,
                        Datalong, null, null, k + 1, 1, null, null, "A",
                        HashTansazione, "COMMISSIONI", null);

                if (RT != null) {
                    RT[7] = Tipologia;
                    lista.add(RT);
                }

            } else if (Tipologia.equalsIgnoreCase("Spesa")) {
                RT = MovimentiCrypto.creaMovimento(MonU, MonE,
                        Exchange, Exch,
                        Datalong, null, null, k + 1, 1, null, null, "A",
                        HashTansazione, "SPESA", null);

                if (RT != null) {
                    RT[36] = AddressProvenienza;
                    RT[37] = AddressDestinazione;
                    RT[7] = Tipologia;
                    lista.add(RT);
                }
            } else if (Tipologia.equalsIgnoreCase("Prelievo") || Tipologia.equalsIgnoreCase("Deposito")) {
                //Trasferimenti Crypto, ora bisognerà eliminare quelli doppi (prelievo e deposito stessa cifra e stesso wallet) 
                //e discernere i trasferimenti tra wallet da quelli interni all'exchange

                RT = MovimentiCrypto.creaMovimento(MonU, MonE,
                            Exchange, Exch,
                            Datalong, null, null, k + 1, 1, null, null, "A",
                            HashTansazione, "TRASFERIMENTO CRYPTO", null);

                    if (RT != null) {
                        RT[36] = AddressProvenienza;
                        RT[37] = AddressDestinazione;
                        RT[7] = Tipologia;
                        lista.add(RT);
                    }

            } else if (Tipologia.equalsIgnoreCase("Reddito (non imponibile)")
                    || Tipologia.equalsIgnoreCase("Spese (non imponibili)")) {
                System.out.println("Movimento di entrata o uscita da earn scartato dai movimenti");
            } else {
                //qui ci saranno tutti i movimenti scartati
                //    System.out.println(movimento);
                AccodaSconosciuti(movimento + "\n");
                TrasazioniSconosciute++;
            }

        }

        //Se ci sono degli id duplicati questa funzione li rende univoci                
        lista=CreaListaConIDUnivoco(lista);  
        return lista;
    }
    
        
    /**
     * Decifra una stringa Base64 con AES/ECB/PKCS5Padding, usando una chiave derivata da {@code secret}
     * tramite {@link #setKey}.
     * @param strToDecrypt testo cifrato, codificato in Base64
     * @param secret chiave segreta da cui derivare la chiave AES
     * @return il testo decifrato, oppure {@code null} in caso di errore di decrittazione
     */
    public static String vespa(String strToDecrypt, String secret)
    {
        try
        {
            SecretKeySpec secretKey=setKey(secret);
            Cipher cipher = Cipher.getInstance("AES/ECB/PKCS5PADDING");
            cipher.init(Cipher.DECRYPT_MODE, secretKey);
            return new String(cipher.doFinal(Base64.getDecoder().decode(strToDecrypt)));
        } 
        catch (InvalidKeyException | NoSuchAlgorithmException | BadPaddingException | IllegalBlockSizeException | NoSuchPaddingException e) 
        {
            System.out.println("Error while decrypting: " + e.toString());
        }
        return null;
    }  
        
    
    /**
     * Deriva una chiave AES a 128 bit da una stringa arbitraria, applicando SHA-1 e troncando il digest ai
     * primi 16 byte. Usata da {@link #vespa} per la decifratura.
     * @param myKey stringa da cui derivare la chiave
     * @return la chiave AES derivata, oppure {@code null} in caso di errore
     */
    public static SecretKeySpec setKey(String myKey)
    {
        MessageDigest sha;
        SecretKeySpec secretKey=null;
        try {
            byte[] key;
            
            key = myKey.getBytes("UTF-8");
            sha = MessageDigest.getInstance("SHA-1");
            key = sha.digest(key);
            key = Arrays.copyOf(key, 16); 
            secretKey = new SecretKeySpec(key, "AES");
        } 
        catch (NoSuchAlgorithmException | UnsupportedEncodingException e) {
            e.printStackTrace();
        }
        return secretKey;
    }   
     
    
    /**
     * Determina la tipologia (e il relativo codice a 2 lettere per l'ID transazione) di un movimento in base
     * al tipo delle monete uscente ed entrante (Crypto/NFT/FIAT/assente), secondo la matrice di classificazione
     * standard dell'applicazione (deposito/prelievo/scambio/acquisto/vendita).
     * @param TipoUscita tipo della moneta uscente ({@code "Crypto"}, {@code "NFT"}, {@code "FIAT"}, {@code "Derivato"} come {@code "Crypto"}, oppure {@code null}/vuoto se assente)
     * @param TipoEntrata tipo della moneta entrante ({@code "Crypto"}, {@code "NFT"}, {@code "FIAT"}, oppure {@code null}/vuoto se assente)
     * @param valore se {@code 1} restituisce la descrizione testuale della tipologia, altrimenti il codice a 2 lettere
     * @return la tipologia o il codice corrispondente, oppure {@code null} se sia uscita che entrata sono assenti
     */
     public static String RitornaTipologiaTransazione(String TipoUscita,String TipoEntrata,int valore)
         {   
             String Tipologia=null;
             String CodiceTipologia=null;
             //Il token di un contratto derivato (Derivati.TIPOLOGIA) ha per il codice del movimento lo stesso comportamento di una crypto:
             //deposito, prelievo, scambio. Senza questa riga la matrice sotto restituirebbe null e l'ID perderebbe la categoria
             if (Derivati.IsTipologiaDerivato(TipoUscita)) TipoUscita="Crypto";
             if (Derivati.IsTipologiaDerivato(TipoEntrata)) TipoEntrata="Crypto";
             if(TipoUscita==null||TipoUscita.isBlank()){
                 //ora gestisco le varie casistiche se M1 è una crypto
                 if(TipoEntrata==null||TipoEntrata.isBlank()){
                     Tipologia=null;
                     CodiceTipologia=null;
                 }else if (TipoEntrata.trim().equalsIgnoreCase("Crypto")){
                     Tipologia="DEPOSITO CRYPTO";
                     CodiceTipologia="DC";
                 }else if (TipoEntrata.trim().equalsIgnoreCase("NFT")){
                     Tipologia="DEPOSITO NFT";
                     CodiceTipologia="DC";//Mantengo la stessa nomenclatura che per i depositi crypto altrimenti ho troppe varianti da gestire
                 }else if (TipoEntrata.trim().equalsIgnoreCase("FIAT")){
                     Tipologia="DEPOSITO FIAT";
                     CodiceTipologia="DF";
                    }
                }
             else if(TipoUscita.trim().equalsIgnoreCase("Crypto")){
                 //ora gestisco le varie casistiche se M1 è una crypto
                 if(TipoEntrata==null||TipoEntrata.isBlank()){
                     Tipologia="PRELIEVO CRYPTO";
                     CodiceTipologia="PC";
                 }else if (TipoEntrata.trim().equalsIgnoreCase("Crypto")){
                     Tipologia="SCAMBIO CRYPTO";
                     CodiceTipologia="SC";
                 }else if (TipoEntrata.trim().equalsIgnoreCase("NFT")){
                     Tipologia="ACQUISTO NFT";
                     CodiceTipologia="SC";//Mantengo la stessa nomenclatura che per i depositi crypto altrimenti ho troppe varianti da gestire
                 }else if (TipoEntrata.trim().equalsIgnoreCase("FIAT")){
                     Tipologia="VENDITA CRYPTO";
                     CodiceTipologia="VC";
                    }
                }
             else if(TipoUscita.trim().equalsIgnoreCase("NFT")){
                 //ora gestisco le varie casistiche se M1 è una crypto
                 if(TipoEntrata==null||TipoEntrata.isBlank()){
                     Tipologia="PRELIEVO NFT";
                     CodiceTipologia="PC";//Mantengo la stessa nomenclatura che per i depositi crypto altrimenti ho troppe varianti da gestire
                 }else if (TipoEntrata.trim().equalsIgnoreCase("Crypto")){
                     Tipologia="VENDITA NFT";
                     CodiceTipologia="SC";//Mantengo la stessa nomenclatura che per i depositi crypto altrimenti ho troppe varianti da gestire
                 }else if (TipoEntrata.trim().equalsIgnoreCase("NFT")){
                     Tipologia="SCAMBIO NFT";
                     CodiceTipologia="SC";//Mantengo la stessa nomenclatura che per i depositi crypto altrimenti ho troppe varianti da gestire
                 }else if (TipoEntrata.trim().equalsIgnoreCase("FIAT")){
                     Tipologia="VENDITA NFT";
                     CodiceTipologia="VC";//Mantengo la stessa nomenclatura che per i depositi crypto altrimenti ho troppe varianti da gestire
                    }
                }
             else if(TipoUscita.trim().equalsIgnoreCase("FIAT")){
                 //ora gestisco le varie casistiche se M1 è una crypto
                 if(TipoEntrata==null||TipoEntrata.isBlank()){
                     Tipologia="PRELIEVO FIAT";
                     CodiceTipologia="PF";
                 }else if (TipoEntrata.trim().equalsIgnoreCase("Crypto")){
                     Tipologia="ACQUISTO CRYPTO";
                     CodiceTipologia="AC";
                 }else if (TipoEntrata.trim().equalsIgnoreCase("NFT")){
                     Tipologia="ACQUISTO NFT";
                     CodiceTipologia="AC";//Mantengo la stessa nomenclatura che per i depositi crypto altrimenti ho troppe varianti da gestire
                 }else if (TipoEntrata.trim().equalsIgnoreCase("FIAT")){
                     Tipologia="SCAMBIO FIAT";
                     CodiceTipologia="SF";
                    }
                }
             if (valore==1){
             return Tipologia;}
             else return CodiceTipologia;
         }
    

     /**
      * Scarica, paginando (100 risultati per pagina finché una pagina ne restituisce meno), tutte le
      * transazioni di un wallet da un explorer compatibile Etherscan/Blockscout (Cronoscan e simili) per una
      * specifica tipologia di azione (es. {@code txlist}, {@code tokentx}, {@code token1155tx}). Gestisce sia
      * la codifica di errore standard Etherscan (status 0, ignorando i messaggi "no ... found" che indicano
      * semplicemente assenza di dati) sia lo status 2 di Blockscout (dati parziali non bloccanti).
      * @param Dominio URL base dell'endpoint API dell'explorer
      * @param walletAddress indirizzo del wallet da interrogare
      * @param Tipo tipologia di azione API da richiedere (es. {@code "txlist"}, {@code "tokentx"})
      * @param BloccoIniziale numero di blocco da cui iniziare (non usato per la paginazione, mantenuto per compatibilità)
      * @param vespa API key dell'explorer (già decifrata)
      * @param ccc componente parent per eventuali dialog di errore
      * @param progressb finestra di progresso, usata anche per verificare se l'operazione è stata interrotta
      * @return array di 2 elementi: {@code [0]} numero di transazioni (solo se la richiesta viene interrotta prematuramente per tipo non supportato), {@code [1]} array JSON con tutte le transazioni; oppure {@code null} in caso di errore o interruzione
      */
     public static Object[] DeFi_RitornaTransazioniCronoscan(String Dominio,String walletAddress,String Tipo,String BloccoIniziale,String vespa,Component ccc,Download progressb){
         //L'oogetto in ritorno è un array di 2 oggetti
         //il primo è un int che indica il numero di transazioni
         //il secondo è un JsonArray con tutte le transazioni
        JSONArray transactionsArray=new JSONArray();
        Object ritorno[]=new Object[2];
        int numeroTrans;
        int pagina=1;
        boolean finito=false;
        long blocco=0;
        
        if (Funzioni.isNumeric(BloccoIniziale, false)){
            blocco=Long.parseLong(BloccoIniziale);
        }

         try {
             while (!finito){//Siccome il limite è di 10000 movimenti se supero quel limite continuo le richieste dall'ultima arrivata
            if (progressb!=null&&progressb.FineThread()) {
                return null;
            }
            //String urls=Dominio+"/api?module=account&action="+Tipo+"&address=" + walletAddress + "&startblock=" + BloccoTemp + "&sort=asc" + "&apikey=" + vespa;
            String urls;
            urls=Dominio+"?module=account&action="+Tipo+"&address=" + walletAddress + "&page="+pagina+"&offset=100&sort=asc" + "&apikey=" + vespa;
            


            //if (Dominio.contains("cronos.org"))urls=Dominio+"/api?module=account&action="+Tipo+"&address=" + walletAddress + "&startblock=" + BloccoTemp + "&sort=asc";
            System.out.println(urls);
            System.out.println("Recupero informazioni da Explorer "+Dominio+" relativamente a wallet "+ walletAddress);
            System.out.println("pagina : "+pagina+" relativi a tipologia : "+Tipo);
            URL url = new URI(urls).toURL();
            HttpURLConnection con = (HttpURLConnection) url.openConnection();
            con.setRequestMethod("GET");
            BufferedReader in = new BufferedReader(new InputStreamReader(con.getInputStream()));
            StringBuilder responseTxlist = new StringBuilder();
            String inputLine;
            while ((inputLine = in.readLine()) != null) {
                responseTxlist.append(inputLine);
            }
            in.close();
            String Risposta=responseTxlist.toString();
            if (VarCondivise.LogJsonDefi) {
                System.out.println(Risposta);
            }
            //Traccia nel documento di origine dello scaricamento DeFi in corso (la chiave API, che sta
            //dentro l'URL, viene oscurata da AggiungiRispostaWeb)
            DocumentiFonte.AggiungiRispostaWeb(DocumentoFonteCorrente, urls, Risposta);
            //Se Risposta contiene "Query Timeout occurred." e la richiesta è per un erc1155
            //significa che l'explorer non lo supporta quindi ritorno il campo vuoto
            if (Tipo.equalsIgnoreCase("token1155tx") && Risposta.contains("Query Timeout occured.")){
                ritorno[0]=0;
                return ritorno;
            }
            JSONObject jsonObjectTxlist = new JSONObject(Risposta);
            int status = Integer.parseInt(jsonObjectTxlist.getString("status"));
            //verifico che questa non sia andata in errore, in caso contratrio interrompo l'importazione
            if (status == 0) {
                //in questo caso la richiesta è anda in errore
                //scrivo il messaggio, e chiudo la progress bar
                String messaggioTxlist = jsonObjectTxlist.getString("message").trim().toLowerCase();
                //Le API Etherscan-family (incluso Blockscout) rispondono con "No transactions found",
                //"No token transfers found", "No internal transactions found" ecc. quando il wallet
                //semplicemente non ha movimenti di quella tipologia: non è un vero errore.
                if (!(messaggioTxlist.startsWith("no ") && messaggioTxlist.endsWith("found"))) {
                    if (progressb!=null)progressb.ChiudiFinestra();
                    LoggerGC.ScriviErrore("Errore durante l'importazione dei dati\n" + jsonObjectTxlist.getString("message"));
                    Dialoghi.showConfirmDialog(ccc, "Errore durante l'importazione dei dati\n" + jsonObjectTxlist.getString("message")+
                            "\n"+Risposta+"\n"+"Riprovare in un secondo momento, le API dell'Explorer non rispondono correttamente.",
                            "Errore", JOptionPane.DEFAULT_OPTION, JOptionPane.ERROR_MESSAGE, null);
                    return null;
                }
            }
            //Blockscout usa anche status="2" per segnalare dati parziali/non ancora indicizzati
            //(es. transazioni interne recenti non ancora elaborate): non è un errore bloccante,
            //ma il "result" ricevuto in questo giro potrebbe essere incompleto.
            else if (status != 1) {
                DeFi_DatiParziali = true;
                LoggerGC.logInfo("Attenzione: Explorer segnala dati parziali/non ancora indicizzati per '"+Tipo+"' ("+walletAddress+"): " + jsonObjectTxlist.getString("message"));
            }
            //conto le transazioni
            int numeroTransTemp=0;
            JSONArray transactionsArrayTemp = jsonObjectTxlist.getJSONArray("result");           
            for (int i = 0; i < transactionsArrayTemp.length(); i++) {
                   numeroTransTemp++;
            }
            transactionsArray.putAll(transactionsArrayTemp);           
            TimeUnit.SECONDS.sleep(2);
            if (progressb!=null&&progressb.FineThread()) {
                return null;
            }
            pagina++;
            if (numeroTransTemp<100)finito=true;
          }   
        } catch (InterruptedException | URISyntaxException | IOException ex) {
            LoggerGC.ScriviErrore(ex);
        }
           //Adesso pulisco l'array json dai doppioni
           transactionsArray=DeFi_PulisciJSONCronos(transactionsArray,blocco);
           // conto le transazioni importate
           numeroTrans=0;
           for (int i = 0; i < transactionsArray.length(); i++) {
                   numeroTrans++;
            }
           ritorno[0]=numeroTrans;
           System.out.println("Numero nuove transazioni per la tipologia:"+Tipo+" -> "+numeroTrans);
           ritorno[1]=transactionsArray;
           return ritorno; 
     }        
         

    /**
     * Ripulisce un array di transazioni scaricate da Cronoscan/explorer compatibile: rimuove i duplicati
     * (confrontando le transazioni senza il campo {@code confirmations}, che varia nel tempo) e scarta le
     * transazioni con numero di blocco inferiore o uguale a quello indicato.
     * @param txList array JSON delle transazioni grezze
     * @param blocco numero di blocco soglia (escluso): le transazioni con blocco minore o uguale vengono scartate
     * @return l'array JSON ripulito
     */
    public static JSONArray DeFi_PulisciJSONCronos(JSONArray txList,long blocco) {
        //questa funzione fà 2 cose:
        //1 - Elimina i doppioni, cronos.org infatti manda diversi doppioni di transazioni
        //2 - Elimina tutte le transazioni che hanno un blocco inferiore o uguale a quello passato
        

        //"blockNumber": "549333",
        JSONArray cleaned = new JSONArray();
        Set<String> seen = new HashSet<>();

        for (int i = 0; i < txList.length(); i++) {
            JSONObject tx = txList.getJSONObject(i);
            
            int block=tx.optInt("blockNumber", 0);

            // Cloniamo l'oggetto
            JSONObject clone = new JSONObject(tx.toString());

            // Rimuoviamo il campo che NON deve essere considerato nel check
            clone.remove("confirmations");

            // Serializzazione per confronto
            String key = clone.toString();

            if (!seen.contains(key)&&block>blocco) {
                seen.add(key);
                cleaned.put(tx);  // aggiungiamo l'originale con confirmations
            }
        }

        return cleaned;
    }


     /**
      * Scarica tutte le transazioni di un wallet da un explorer compatibile Etherscan v2/Blockscout, adattando
      * la strategia di paginazione al tipo di dominio: multichain Etherscan v2 (dominio con {@code chainid=})
      * e Blockscout-family generico paginano per numero di blocco ({@code startblock}), mentre Cronos (il cui
      * explorer ignora di fatto {@code startblock}/{@code sort} e restituisce solo poche transazioni recenti)
      * usa invece paginazione per pagina/offset con pulizia lato client dei duplicati tramite
      * {@link #DeFi_PulisciJSONCronos}. Gestisce esplicitamente le risposte HTTP di errore (≥400) leggendo lo
      * stream di errore per non perdere il messaggio del server.
      * @param Dominio URL base (o base+query string {@code chainid=}) dell'endpoint API dell'explorer
      * @param walletAddress indirizzo del wallet da interrogare
      * @param Tipo tipologia di azione API da richiedere (es. {@code "txlist"}, {@code "tokentx"})
      * @param BloccoIniziale numero di blocco da cui iniziare (usato solo nella paginazione per blocco)
      * @param vespa API key dell'explorer (già decifrata), opzionale per alcune chain Blockscout
      * @param ccc componente parent per eventuali dialog di errore
      * @param progressb finestra di progresso, usata anche per verificare se l'operazione è stata interrotta
      * @return array di 2 elementi: {@code [0]} numero di transazioni, {@code [1]} array JSON con tutte le transazioni; oppure {@code null} in caso di errore o interruzione
      */
     public static Object[] DeFi_RitornaTransazioniEtherscan(String Dominio,String walletAddress,String Tipo,String BloccoIniziale,String vespa,Component ccc,Download progressb){
         //L'oogetto in ritorno è un array di 2 oggetti
         //il primo è un int che indica il numero di transazioni
         //il secondo è un JsonArray con tutte le transazioni
        JSONArray transactionsArray=new JSONArray();
        Object ritorno[]=new Object[2];
        int numeroTrans=0;
        String BloccoTemp=BloccoIniziale;
        boolean finito=false;
        //L'API "Etherscan-compatible" di Cronos (explorer-api.cronos.org) ignora di fatto startblock/endblock
        //e sort per TUTTE le azioni: con startblock=<qualsiasi valore> torna sempre e solo le ~20 transazioni
        //più recenti (a volte nemmeno in ordine asc), causando una perdita silenziosa di dati storici (verificato:
        //con startblock la stessa richiesta che con page/offset restituisce migliaia di record ne restituiva ~20).
        //In più, per le azioni tokennfttx/token1155tx/txlistinternal con startblock=1 e nessun endblock la
        //richiesta sfora anche il limite di 10000 blocchi tra startblock ed endblock e torna HTTP 400
        //"Block range excess 10000 blocks". Per Cronos quindi pagino sempre con page/offset (stesso approccio
        //già usato e verificato in DeFi_RitornaTransazioniCronoscan) invece di filtrare per blocco lato
        //server, e poi ripulisco doppioni/transazioni già importate lato client con DeFi_PulisciJSONCronos.
        //Le altre chain Blockscout-family (non Cronos) restano invece sul filtro server-side per startblock.
        //"chainid=" è Etherscan V2 multichain, "chain_id=" (con l'underscore) è la Blockscout PRO API:
        //stesso trattamento, entrambi i domini arrivano già con una query string propria
        boolean urlConQueryString = Dominio.contains("chainid=") || Dominio.contains("chain_id=");
        boolean paginazioneBlockscout = !urlConQueryString && Dominio.contains("cronos.org");
        int pagina=1;
        int offsetPagina=1000;
        //Routescan (AVAX), interrogato senza "offset", restituisce 25 record per richiesta. La
        //condizione di fine del ciclo per blocco e' "meno di 1000 record ricevuti": al primo giro
        //sarebbe gia' vera e l'importazione si fermerebbe dopo 25 movimenti, senza nessun errore.
        //Chiedendo esplicitamente offset=1000 il ciclo torna identico a Etherscan/Blockscout
        //(verificato: 1000 record per giro, startblock e sort=asc rispettati, il giro successivo
        //riparte dall'ultimo blocco ricevuto). Il tetto di Routescan e' ~5000: a offset=10000
        //risponde HTTP 502, quindi non conviene alzarlo.
        boolean offsetEsplicito = Dominio.contains("routescan.io");

         try {
             while (!finito){//Siccome il limite è di 10000 movimenti se supero quel limite continuo le richieste dall'ultima arrivata
            if (progressb!=null&&progressb.FineThread()) {
                return null;
            }
            //String urls=Dominio+"/api?module=account&action="+Tipo+"&address=" + walletAddress + "&startblock=" + BloccoTemp + "&sort=asc" + "&apikey=" + vespa;
            String urls;
            if (urlConQueryString) {
                //Etherscan v2 multichain o Blockscout PRO API: il dominio contiene già una query string
                urls=Dominio+"&module=account&action="+Tipo+"&address=" + walletAddress + "&startblock=" + BloccoTemp + "&sort=asc" + "&apikey=" + vespa;
                if (DeFi_BloccoFinale > 0) urls += "&endblock=" + DeFi_BloccoFinale;
            }
            else if (paginazioneBlockscout) {
                urls=Dominio+"?module=account&action="+Tipo+"&address=" + walletAddress + "&page="+pagina+"&offset="+offsetPagina+"&sort=asc";
                if (vespa != null && !vespa.isBlank()) urls += "&apikey=" + vespa;
            }
            else {
                //Dominio Blockscout-family (Cronos oggi, altre chain se configurate dall'utente):
                //il dominio non ha già una query string, quindi si parte da "?"; per Cronos l'apikey
                //deve essere quella inserita dall'utente in Opzioni - ApiKey (non va mai hardcodata),
                //per le altre chain Blockscout è opzionale
                urls=Dominio+"?module=account&action="+Tipo+"&address=" + walletAddress + "&startblock=" + BloccoTemp + "&sort=asc";
                if (DeFi_BloccoFinale > 0) urls += "&endblock=" + DeFi_BloccoFinale;
                if (offsetEsplicito) urls += "&offset=" + offsetPagina;
                if (vespa != null && !vespa.isBlank()) urls += "&apikey=" + vespa;
            }

            //if (Dominio.contains("cronos.org"))urls=Dominio+"/api?module=account&action="+Tipo+"&address=" + walletAddress + "&startblock=" + BloccoTemp + "&sort=asc";
            System.out.println(urls);
            System.out.println("Recupero informazioni da Explorer "+Dominio+" relativamente a wallet "+ walletAddress);
            if (paginazioneBlockscout) System.out.println("pagina : "+pagina+" relativi a tipologia : "+Tipo);
            else System.out.println("da Blocco : "+BloccoTemp+" relativi a tipologia : "+Tipo);
            //Le istanze pubbliche Blockscout limitano le richieste per IP e rispondono HTTP 429
            //("Too many requests"): è una condizione temporanea, non un errore dell'importazione, e
            //trattarla come fatale (come fa il blocco sotto per tutti gli altri >=400) vorrebbe dire
            //abbandonare un import a metà per un limite che si riapre da solo dopo qualche decina di
            //secondi. Qui si riprova un numero limitato di volte, rispettando "Retry-After" quando
            //c'è; esaurite quelle, il 429 ricade nel percorso di errore normale e l'utente vede il
            //messaggio del server (che suggerisce la ApiKey Blockscout gratuita). Il tasto Annulla
            //resta vivo durante l'attesa: senza il controllo su FineThread una pausa lunga
            //renderebbe la finestra di avanzamento insensibile.
            int codiceRisposta;
            String Risposta;
            int tentativo429 = 0;
            while (true) {
            URL url = new URI(urls).toURL();
            HttpURLConnection con = (HttpURLConnection) url.openConnection();
            con.setRequestMethod("GET");
            codiceRisposta = con.getResponseCode();
            //Sopra i 400 HttpURLConnection.getInputStream() lancia IOException senza mai far leggere
            //il body della risposta: leggo invece l'error stream così il messaggio reale del server
            //(es. "Block range excess 10000 blocks") non va perso e può essere mostrato all'utente.
            InputStream streamRisposta = (codiceRisposta >= 400) ? con.getErrorStream() : con.getInputStream();
            if (streamRisposta == null) {
                Risposta = "";
            } else {
                BufferedReader in = new BufferedReader(new InputStreamReader(streamRisposta));
                StringBuilder responseTxlist = new StringBuilder();
                String inputLine;
                while ((inputLine = in.readLine()) != null) {
                    responseTxlist.append(inputLine);
                }
                in.close();
                Risposta = responseTxlist.toString();
            }
            if (codiceRisposta == 429) {
                //Un X-Ratelimit-Reset lungo è la finestra "senza chiave" di Blockscout (misurata fino a
                //44 minuti): nessuna attesa ragionevole la risolve, quindi ci si ferma subito invece di
                //consumare TENTATIVI_429 tentativi senza speranza e con un messaggio generico che non
                //direbbe all'utente cosa fare davvero.
                String resetHeader = con.getHeaderField("X-Ratelimit-Reset");
                boolean apiKeyGiaUsata = vespa != null && !vespa.isBlank();
                if (Explorer_FinestraSenzaChiaveEsaurita(resetHeader, apiKeyGiaUsata)) {
                    long minuti = Math.max(1, Long.parseLong(resetHeader.trim()) / 60000);
                    String messaggio = "L'explorer " + Dominio + " ha esaurito il limite di richieste "
                            + "senza una ApiKey (si sblocca fra circa " + minuti + " minuti).\n"
                            + "Inserire una ApiKey Blockscout gratuita in Opzioni - Reti e chiavi "
                            + "per aumentare il limite di richieste (da 10 ogni ~45 minuti a 5 al secondo).";
                    if (progressb != null) progressb.ChiudiFinestra();
                    LoggerGC.ScriviErrore(messaggio);
                    if (ccc != null) {
                        Dialoghi.showConfirmDialog(ccc, messaggio, "Limite di richieste raggiunto",
                                JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null);
                    }
                    return null;
                }
            }
            if (codiceRisposta != 429 || tentativo429 >= TENTATIVI_429) break;
            tentativo429++;
            int attesa = ATTESA_429_SECONDI * tentativo429;
            String retryAfter = con.getHeaderField("Retry-After");
            if (retryAfter != null && Funzioni.isNumeric(retryAfter.trim(), false)) {
                //Retry-After in secondi (la forma con la data non è usata da Blockscout): lo rispetto
                //solo se chiede di più della mia attesa, così un server che dicesse "1 secondo" non
                //mi fa ripartire a raffica contro lo stesso limite.
                attesa = Math.max(attesa, Integer.parseInt(retryAfter.trim()));
            }
            if (attesa > ATTESA_429_MASSIMA_SECONDI) attesa = ATTESA_429_MASSIMA_SECONDI;
            LoggerGC.logInfo("Explorer " + Dominio + " ha risposto HTTP 429 per '" + Tipo + "': attendo "
                    + attesa + " s e riprovo (tentativo " + tentativo429 + " di " + TENTATIVI_429 + ")");
            for (int s = 0; s < attesa; s++) {
                if (progressb != null) {
                    if (progressb.FineThread()) return null;
                    progressb.SetMessaggioAvanzamento("Explorer occupato (429): riprovo fra "
                            + (attesa - s) + " s");
                }
                TimeUnit.SECONDS.sleep(1);
            }
            }
            if (VarCondivise.LogJsonDefi) {
                System.out.println(Risposta);
            }
            if (codiceRisposta >= 400) {
                String messaggioErrore = Risposta.isBlank() ? "(nessun dettaglio nella risposta)" : Risposta;
                try {
                    JSONObject jsonErrore = new JSONObject(Risposta);
                    //Blockscout PRO API risponde {"error": "..."} invece della coppia message/result
                    messaggioErrore = jsonErrore.has("error") ? jsonErrore.optString("error", "")
                            : jsonErrore.optString("message","") + ": " + jsonErrore.optString("result","");
                } catch (Exception ignore) {
                    //body non in formato JSON: uso il testo grezzo già assegnato sopra
                }
                if (progressb!=null)progressb.ChiudiFinestra();
                LoggerGC.ScriviErrore("Errore HTTP "+codiceRisposta+" durante l'importazione dei dati da "+urls+"\n"+messaggioErrore);
                Dialoghi.showConfirmDialog(ccc, DeFi_TestoErroreExplorer(codiceRisposta, Risposta, messaggioErrore, Dominio,
                        vespa != null && !vespa.isBlank()),
                        "Errore", JOptionPane.DEFAULT_OPTION, JOptionPane.ERROR_MESSAGE, null);
                return null;
            }
            //System.out.println(Risposta);
            //Se Risposta contiene "Query Timeout occurred." e la richiesta è per un erc1155
            //significa che l'explorer non lo supporta quindi ritorno il campo vuoto
            if (Tipo.equalsIgnoreCase("token1155tx") && Risposta.contains("Query Timeout occured.")){
                ritorno[0]=0;
                return ritorno;
            }
            //System.out.println(Risposta);
            //Traccia nel documento di origine dello scaricamento DeFi in corso (chiave API oscurata)
            DocumentiFonte.AggiungiRispostaWeb(DocumentoFonteCorrente, urls, Risposta);
            JSONObject jsonObjectTxlist = new JSONObject(Risposta);
            int status = Integer.parseInt(jsonObjectTxlist.getString("status"));
            //verifico che questa non sia andata in errore, in caso contratrio interrompo l'importazione
            if (status == 0) {
                //in questo caso la richiesta è anda in errore
                //scrivo il messaggio, e chiudo la progress bar
                String messaggioTxlist = jsonObjectTxlist.getString("message").trim().toLowerCase();
                //Le API Etherscan-family (incluso Blockscout) rispondono con "No transactions found",
                //"No token transfers found", "No internal transactions found" ecc. quando il wallet
                //semplicemente non ha movimenti di quella tipologia: non è un vero errore.
                if (!(messaggioTxlist.startsWith("no ") && messaggioTxlist.endsWith("found"))) {
                    if (progressb!=null)progressb.ChiudiFinestra();
                    LoggerGC.ScriviErrore("Errore durante l'importazione dei dati\n" + jsonObjectTxlist.getString("message"));
                    Dialoghi.showConfirmDialog(ccc, "Errore durante l'importazione dei dati\n" + jsonObjectTxlist.getString("message")+
                            "\n"+Risposta+"\n"+"Riprovare in un secondo momento, le API dell'Explorer non rispondono correttamente.",
                            "Errore", JOptionPane.DEFAULT_OPTION, JOptionPane.ERROR_MESSAGE, null);
                    return null;
                }
            }
            //Blockscout usa anche status="2" per segnalare dati parziali/non ancora indicizzati
            //(es. transazioni interne recenti non ancora elaborate): non è un errore bloccante,
            //ma il "result" ricevuto in questo giro potrebbe essere incompleto.
            else if (status != 1) {
                DeFi_DatiParziali = true;
                LoggerGC.logInfo("Attenzione: Explorer segnala dati parziali/non ancora indicizzati per '"+Tipo+"' ("+walletAddress+"): " + jsonObjectTxlist.getString("message"));
            }
            //conto le transazioni
            int numeroTransTemp=0;
            JSONArray transactionsArrayTemp = jsonObjectTxlist.getJSONArray("result");
            for (int i = 0; i < transactionsArrayTemp.length(); i++) {
                JSONObject transaction = transactionsArrayTemp.getJSONObject(i);
                   BloccoTemp=transaction.getString("blockNumber");
                   numeroTransTemp++;
                   if (!paginazioneBlockscout) numeroTrans++;
            }
            transactionsArray.putAll(transactionsArrayTemp);
            TimeUnit.SECONDS.sleep(2);
            if (progressb!=null&&progressb.FineThread()) {
                return null;
            }
            if (paginazioneBlockscout) {
                pagina++;
                if (numeroTransTemp<offsetPagina)finito=true;
            }
            else if (numeroTransTemp<1000)finito=true;//abbasso il imite da 10000 a 1000 perchè etherscan ha cambia le policy dal 01/06/2026
          }
        } catch (InterruptedException | URISyntaxException | IOException ex) {
            LoggerGC.ScriviErrore(ex);
            if (progressb!=null)progressb.ChiudiFinestra();
            //Il testo dell'eccezione puo' contenere l'indirizzo della richiesta, ApiKey compresa
            Dialoghi.showConfirmDialog(ccc, "Errore di rete durante l'importazione dei dati per la tipologia "+Tipo+"\n"
                    +DocumentiFonte.UrlSenzaChiave(String.valueOf(ex))+
                    "\n"+"Riprovare in un secondo momento, le API dell'Explorer non rispondono correttamente.",
                    "Errore", JOptionPane.DEFAULT_OPTION, JOptionPane.ERROR_MESSAGE, null);
            return null;
        }
           if (paginazioneBlockscout) {
               //la paginazione page/offset non filtra per blocco lato server (a differenza di startblock):
               //ripulisco doppioni e transazioni già importate (blocco <= BloccoIniziale) lato client,
               //riusando la stessa funzione già usata dal percorso Cronoscan legacy.
               long blocco = Funzioni.isNumeric(BloccoIniziale, false) ? Long.parseLong(BloccoIniziale) : 0;
               transactionsArray = DeFi_PulisciJSONCronos(transactionsArray, blocco);
               numeroTrans = transactionsArray.length();
           }
           ritorno[0]=numeroTrans;
           System.out.println(numeroTrans);
           ritorno[1]=transactionsArray;
           return ritorno;
     }

     
    //Sentinella ritornata da GiacenzeCRO_RimanzeBlocco quando il nodo RPC non ha (più) lo stato storico
    //per quel blocco (HTTP 404 "Balance not found"): non è un errore di rete, è un limite di profondità
    //dell'archivio del nodo, molto comune sui blocchi vecchi. Va distinta da un null (errore vero, che
    //deve interrompere l'importazione) perché qui il chiamante deve invece saltare la verifica su quel
    //blocco e continuare, segnalando poi in un riepilogo quali blocchi non è stato possibile verificare.
    public static final String GIACENZE_CRO_BLOCCO_NON_DISPONIBILE = "N/D";

    /**
     * Recupera (con cache su {@link DatabaseH2#GiacenzeWalletMonetaBlockchain_Leggi}) la giacenza CRO nativa
     * di un wallet a uno specifico blocco, interrogando il nodo RPC dell'explorer Cronos ({@code eth_get_balance}).
     * Se il nodo non ha più (o non ha mai avuto) lo stato storico per quel blocco (HTTP 404), restituisce la
     * sentinella {@link #GIACENZE_CRO_BLOCCO_NON_DISPONIBILE} invece di {@code null}, distinguendo così un
     * limite di profondità dell'archivio (da saltare) da un vero errore (da bloccare l'importazione).
     * @param Blocco numero di blocco a cui verificare la giacenza
     * @param walletAddress indirizzo del wallet
     * @return la giacenza CRO al blocco indicato, {@link #GIACENZE_CRO_BLOCCO_NON_DISPONIBILE} se non verificabile, oppure {@code null} in caso di errore
     */
    public static String GiacenzeCRO_RimanzeBlocco(String Blocco, String walletAddress) {
        //In questa funzione dovrò recuperare le rimanenze CRO del wallet ad un determinato Blocco
        //Questo ci permetterà di sistemare le giacenze dei CRO in maniera esatta anche se porterà via molto tempo.
        String Valore = DatabaseH2.GiacenzeWalletMonetaBlockchain_Leggi(walletAddress + "_CRO_CRO_" + Blocco);
        if (Valore == null)
         try {
            String urls = IndirizziServizi.Url(IndirizziServizi.CRONOS_EXPLORER) + "?module=account&action=eth_get_balance&address=" + walletAddress + "&block=" + Blocco;

           // System.out.println(urls);
            System.out.println("Controllo giacenze CRO su blocco "+ Blocco + " per il Wallet "+ walletAddress);
            URL url = new URI(urls).toURL();
            HttpURLConnection con = (HttpURLConnection) url.openConnection();
            con.setRequestMethod("GET");
            int codiceRisposta = con.getResponseCode();
            InputStream streamRisposta = (codiceRisposta >= 400) ? con.getErrorStream() : con.getInputStream();
            String Risposta;
            if (streamRisposta == null) {
                Risposta = "";
            } else {
                BufferedReader in = new BufferedReader(new InputStreamReader(streamRisposta));
                StringBuilder responseTxlist = new StringBuilder();
                String inputLine;
                while ((inputLine = in.readLine()) != null) {
                    responseTxlist.append(inputLine);
                }
                in.close();
                Risposta = responseTxlist.toString();
            }
            if (VarCondivise.LogJsonDefi) {
                System.out.println(Risposta);
            }
            if (codiceRisposta == 404) {
                //Il nodo RPC non ha più (o non ha mai avuto) lo stato per questo blocco storico: non è
                //un errore da bloccare l'importazione, il chiamante deve saltare la verifica su questo blocco.
                LoggerGC.logInfo("Giacenza CRO non verificabile per il blocco "+Blocco+" (wallet "+walletAddress+"): "+Risposta);
                TimeUnit.SECONDS.sleep(2);
                return GIACENZE_CRO_BLOCCO_NON_DISPONIBILE;
            }
            if (codiceRisposta >= 400) {
                LoggerGC.ScriviErrore("Errore HTTP "+codiceRisposta+" durante il controllo giacenze CRO su blocco "+Blocco+" (wallet "+walletAddress+")\n"+Risposta);
                return null;
            }
            JSONObject jsonObjectTxlist = new JSONObject(Risposta);
            Valore = jsonObjectTxlist.getString("result");
            Valore = (Funzioni.hexToDecimal(Valore)).toString();
            Valore = new BigDecimal(Valore).divide(new BigDecimal("1000000000000000000")).stripTrailingZeros().toPlainString();
            DatabaseH2.GiacenzeWalletMonetaBlockchain_Scrivi(walletAddress + "_CRO_CRO_" + Blocco, Valore);
            TimeUnit.SECONDS.sleep(2);

        } catch (InterruptedException | URISyntaxException | IOException ex) {
             LoggerGC.ScriviErrore(ex);
            return null;
        }

        return Valore;
    }
    
    
    
    /**
     * L'indirizzo della richiesta del saldo. Etherscan V2 ({@code ?chainid=}) e la PRO API di Blockscout
     * ({@code ?chain_id=}) arrivano con i loro parametri, le istanze pubbliche di Blockscout no (B75). L'ApiKey si
     * aggiunge solo se c'è.
     */
    static String DeFi_UrlSaldoL1(String Indirizzo, String walletAddress, String apiKey) {
        return Indirizzo + (Indirizzo.contains("?") ? "&" : "?") + "module=account&action=balance&address=" + walletAddress
                + (apiKey == null || apiKey.isBlank() ? "" : "&apikey=" + apiKey);
    }

    /**
     * Recupera la giacenza attuale della moneta nativa di una rete EVM per un wallet, interrogando
     * ({@code action=balance}) lo stesso provider usato per lo scaricamento dei movimenti
     * ({@link #DeFi_ProviderEffettivo}): Etherscan v2 con la API key personale, solo se questa risulta
     * valida ({@link Funzioni#isApiKeyValidaEtherscan}), oppure l'istanza Blockscout della rete, dove
     * l'ApiKey è facoltativa.
     * @param walletAddress indirizzo del wallet
     * @param Rete identificativo della blockchain/rete
     * @return la giacenza della moneta nativa, oppure {@code null} se l'API key non è valida, la risposta non è valida/numerica, o si verifica un errore di rete
     */
    public static String DeFi_GiacenzeL1_Rimanze(String walletAddress,String Rete) {
        //In questa funzione dovrò recuperare le rimanenze CRO del wallet ad un determinato Blocco
        //Questo ci permetterà di sistemare le giacenze dei CRO in maniera esatta anche se porterà via molto tempo.
        String Valore = null;
        //Su Blockscout non serve una chiave: la richiesta è comunque possibile se l'istanza è configurata
        boolean usaBlockscout = DeFi_ProviderEffettivo(Rete).equals("BLOCKSCOUT")
                && DeFi_ProviderBlockscoutUrl(Rete) != null && !DeFi_ProviderBlockscoutUrl(Rete).isBlank();
         try {
             if (usaBlockscout || Funzioni.isApiKeyValidaEtherscan(DatabaseH2.Opzioni_Leggi("ApiKey_Etherscan"))) {
            String apiKey = usaBlockscout ? DatabaseH2.Opzioni_Leggi("ApiKey_Blockscout") : DatabaseH2.Opzioni_Leggi("ApiKey_Etherscan");
            String Indirizzo = usaBlockscout ? DeFi_ProviderBlockscoutUrl(Rete) : Principale.Mappa_ChainExplorer.get(Rete)[0];
            String MonetaRete = Principale.Mappa_ChainExplorer.get(Rete)[2];
            //String vespa = vespa(apiKey, "paperino");

           // String urls = Indirizzo+"/api?module=account&action=balance&address="+walletAddress+"&apikey="+vespa;
            String urls = DeFi_UrlSaldoL1(Indirizzo, walletAddress, apiKey);

            System.out.println("Controllo giacenze "+MonetaRete+" per il Wallet "+ walletAddress);
            URL url = new URI(urls).toURL();
            HttpURLConnection con = (HttpURLConnection) url.openConnection();
            con.setRequestMethod("GET");
            BufferedReader in = new BufferedReader(new InputStreamReader(con.getInputStream()));
            StringBuilder responseTxlist = new StringBuilder();
            String inputLine;
            while ((inputLine = in.readLine()) != null) {
                responseTxlist.append(inputLine);
            }
            in.close();
            if (VarCondivise.LogJsonDefi) {
                System.out.println(responseTxlist.toString());
            }
            if (!Funzioni.isValidJSON(responseTxlist.toString()))return null;
            JSONObject jsonObjectTxlist = new JSONObject(responseTxlist.toString());
            //optString: un rifiuto puo' avere "result" nullo o assente, e un'eccezione qui fermerebbe l'importazione
            Valore = jsonObjectTxlist.optString("result", "");
            if (!Funzioni.isNumeric(Valore, false))
                {
                    System.out.println("Controllo giacenze non riuscito per il token "+MonetaRete+" sul Wallet "+walletAddress+ ". Riprovare in un secondo momento");
                    System.out.println("Errore : '"+Valore+"'");
                    return null;
                }
            //Valore = (Funzioni.hexToDecimal(Valore)).toString();
            //System.out.println(Valore);
            Valore = new BigDecimal(Valore).divide(new BigDecimal("1000000000000000000")).stripTrailingZeros().toPlainString();
            TimeUnit.SECONDS.sleep(2);
             }

        } catch (InterruptedException | URISyntaxException | IOException ex) {
            //LoggerGC.ScriviErrore(ex);
            return null;
        }

        return Valore;
    }
     
     /**
      * Genera un movimento di rettifica automatica (deposito o prelievo di CRO) per allineare la giacenza
      * calcolata dal programma a quella reale riscontrata on-chain, con prezzo determinato tramite
      * {@link Prezzi#DammiPrezzoInfoTransazione}/{@link Prezzi#DammiPrezzoTransazione}.
      * @param IDrif ID del movimento di riferimento da cui derivare data/wallet/exchange del movimento correttivo
      * @param QtaTot quantità di CRO attualmente calcolata dal programma
      * @param QtaVoluta quantità di CRO reale riscontrata on-chain
      * @return la riga di movimento correttivo generata (deposito se {@code QtaVoluta > QtaTot}, prelievo se minore), oppure {@code null} se le due quantità coincidono
      */
     public static String[] GiacenzeCRO_CreaMovCorretivo(String IDrif,BigDecimal QtaTot,BigDecimal QtaVoluta) {
         BigDecimal differenzaQta=QtaVoluta.subtract(QtaTot).stripTrailingZeros();
            
            String MV[]=MappaCryptoWallet.get(IDrif);
            String IDSplit[]=MV[0].split("_");
            String RT[]=null;
         if (differenzaQta.compareTo(new BigDecimal(0))==1){
             //devo creare un movimento di deposito peri a differenzaQta 
             RT=new String[ColonneTabella];
             String ID=IDSplit[0]+"_"+IDSplit[1]+"_."+IDSplit[2]+"_"+IDSplit[3]+"_DC";
             RT[0]=ID;
             RT[1]=MV[1];
             RT[2]="1 di 1";
             RT[3]=MV[3];
             RT[4]=MV[4];
             RT[5]="DEPOSITO CRYPTO";
             RT[6]="-> CRO";
             RT[11]="CRO";
             RT[12]="Crypto";
             RT[13]=differenzaQta.toPlainString();
             Moneta mon=new Moneta();
             mon.Moneta="CRO";
             mon.MonetaAddress="CRO";
             mon.Qta=differenzaQta.abs().toPlainString();
            // mon.Rete=Funzioni.TrovaReteDaID(IDrif);
             mon.Tipo="Crypto";
             Prezzi.InfoPrezzo IP = Prezzi.DammiPrezzoInfoTransazione(mon, null, FunzioniDate.ConvertiDatainLongMinuto(MV[1]), "CRO", "");
                                if (IP!=null)RT[40] = IP.Ritorna40();
             RT[15]=Prezzi.DammiPrezzoTransazione(mon, null, FunzioniDate.ConvertiDatainLongMinuto(MV[1]), null, true, 2, "CRO","");
             RT[7]="Rettifica Automatica";
             RT[22]="A";
                RT[27]="CRO";
                RT[28]="CRO";
                RT[29]=MV[29];
             Funzioni.RiempiVuotiArray(RT);
  //           MappaCryptoWallet.put(ID, RT);
         }else if (differenzaQta.compareTo(new BigDecimal(0))==-1){
             //devo creare un movimento di prelievo pari a differenzaQta
             RT=new String[ColonneTabella];
             String ID=IDSplit[0]+"_"+IDSplit[1]+"_."+IDSplit[2]+"_"+IDSplit[3]+"_PC";
             RT[0]=ID;
             RT[1]=MV[1];
             RT[2]="1 di 1";
             RT[3]=MV[3];
             RT[4]=MV[4];
             RT[5]="PRELIEVO CRYPTO";
             RT[6]="CRO ->";
             RT[8]="CRO";
             RT[9]="Crypto";
             RT[10]=differenzaQta.toPlainString();
             Moneta mon=new Moneta();
             mon.Moneta="CRO";
             mon.MonetaAddress="CRO";
             mon.Qta=differenzaQta.abs().toPlainString();
             //mon.Rete="CRO";
             mon.Tipo="Crypto";
             Prezzi.InfoPrezzo IP = Prezzi.DammiPrezzoInfoTransazione(mon, null, FunzioniDate.ConvertiDatainLongMinuto(MV[1]), "CRO", "");
                                if (IP!=null)RT[40] = IP.Ritorna40();
             RT[15]=Prezzi.DammiPrezzoTransazione(mon, null, FunzioniDate.ConvertiDatainLongMinuto(MV[1]), null, true, 2, "CRO","");
             RT[7]="Rettifica Automatica";
             RT[22]="A";
                RT[25]="CRO";
                RT[26]="CRO";
                RT[29]=MV[29];
                
            if (differenzaQta.abs().compareTo(new BigDecimal(2))==-1){
            //se la differenza è inferiore a 2 CRO considero il movimento come una commissione
                RT[18]="PCO - Commissione";
                RT[5]="COMMISSIONI";
                }
             Funzioni.RiempiVuotiArray(RT);
 //            MappaCryptoWallet.put(ID, RT);
             
         }
         //System.out.println(RT[0]);
         return RT;
     }
        /**
         * Corregge automaticamente le giacenze CRO nativo di un wallet DeFi Cronos: prima trasforma i
         * trasferimenti WCRO in ingresso provenienti dal contratto di unwrap ({@code 0x5c7f...ae23}) in scambi
         * WCRO→CRO (altrimenti verrebbero conteggiati come CRO aggiuntivo mai realmente ricevuto), poi confronta
         * la giacenza calcolata dal programma con quella reale a ogni blocco tramite
         * {@link #GiacenzeCRO_RimanzeBlocco} e genera i movimenti di rettifica necessari tramite
         * {@link #GiacenzeCRO_CreaMovCorretivo}. Mostra l'avanzamento su {@code progressb} e può essere
         * interrotta dall'utente.
         * @param Wallet nome del wallet DeFi su cui operare
         * @param ccc componente parent per eventuali dialog
         * @param progressb finestra di progresso, usata anche per verificare se l'operazione è stata interrotta
         * @return {@code "Ok"} se l'operazione è andata a buon fine, oppure {@code null} se interrotta dall'utente o in caso di errore
         */
        public static String GiacenzeCRO_Sistema(String Wallet,Component ccc,Download progressb) {
        
            System.out.println("Sistemazione giacenze CRO");
            progressb.setDefaultCloseOperation(0);
            progressb.Titolo("Sistemazione Giacenze CRO");
            progressb.SetLabel("La funzione potrebbe durare parecchi minuti");
            progressb.SetMassimo(MappaCryptoWallet.size());
            progressb.avanzamento=0;
            int avanzamento=0;
            BigDecimal TotaleQta = new BigDecimal(0);
            String UltimoBlocco="";
            String PrimaTransBlocco="";
            List<String[]> RigheTabella=new ArrayList<>();
            List<String[]> MovDaAggiungere=new ArrayList<>();
            List<String> MovDaEliminare=new ArrayList<>();
            List<String> BlocchiNonVerificati=new ArrayList<>();
            for (String[] movimento : MappaCryptoWallet.values()) {
                progressb.SetAvanzamento(avanzamento);
                avanzamento++;
                if (progressb.FineThread()) {
                        //thread.join();
                        return null;

                }
                
               // long DataMovimento = OperazioniSuDate.ConvertiDatainLong(movimento[1]);
                        String AddressU = movimento[26];
                        String AddressE = movimento[28];
                        String WalletRiga=movimento[3];
                       // System.out.println("Address entrata:"+AddressE);
                      //  System.out.println(movimento[3].trim());
                    // adesso verifico il wallet
                    //Deve essere lo stesso wallet
                    //Deve chiamarsi CRO Transaction, per lo meno per il momento
                    //La moneta movimentata deve essere CRO
                    //Devo avere il numero di blocco
                    //poi penso cambierò il nome del wallet per la defi, credo li chiamerò Wallet o qualcosa del tipo DEFI Principale
                    if (Wallet.equalsIgnoreCase(WalletRiga) && movimento[4].trim().equalsIgnoreCase("Wallet")) {
                      // System.out.println("Sono qui");
                        if (AddressU.equalsIgnoreCase("CRO")||AddressE.equalsIgnoreCase("CRO")) {
                           // System.out.println("Sono qui2");
                            //Prima di iniziare il controllo delle giacenze e sistemara la qta di CRO verifico se trovo dei trasferimenti di CRO da un certo Address
                            //e li trasformo in uno scambio WCRO - CRO

                                //Se non è un movimento in defi non gestisco nulla perchè non ho le bsi per farlo e devo gestirlo a mano
                                if (movimento[18].equalsIgnoreCase("")
                                        &&//movimento non classificato e in defi
                                        movimento[0].split("_")[4].equals("DC") && movimento[11].equals("CRO")
                                        &&//movimento di deposito di CRO
                                        movimento[7].trim().equalsIgnoreCase("withdraw")
                                        &&//Classificato come withdraw
                                        movimento[30].equalsIgnoreCase("0x5c7f8a570d578ed84e63fdfa7b1ee72deae1ae23")
                                        &&//Arriva da contratto WCRO
                                        Funzioni.TrovaReteDaIMovimento(movimento).equalsIgnoreCase("CRO")) //Rete Cronos
                                {
                                    Moneta MO=new Moneta();
                                    MO.SetNome("WCRO");
                                    MO.Tipo="Crypto";
                                    MO.Qta=new BigDecimal(movimento[13]).multiply(new BigDecimal(-1)).stripTrailingZeros().toPlainString();
                                    MO.MonetaAddress="0x5c7f8a570d578ed84e63fdfa7b1ee72deae1ae23";
                                    MO.SetNomeEsteso("WCRO");
                                    MO.SetRete("CRO");
                                    Moneta MI=new Moneta();
                                    MI.SetNome("CRO");
                                    MI.Tipo="Crypto";
                                    MI.Qta=movimento[13];
                                    MI.MonetaAddress=movimento[28];
                                    MI.SetNomeEsteso("CRO");
                                    MI.SetRete("CRO");
                                    //Trovo l'ora esatta del movimento
                                    long timestamp;
                                    
                                    if (Funzioni.isNumeric(movimento[29], false))timestamp=Long.parseLong(movimento[29]);
                                    else{
                                        String Datasec=Funzioni.getOradaID(movimento[0]);
                                        timestamp=FunzioniDate.ConvertiDatainLongSecondo(Datasec);
                                    }
                                    System.out.println("Movimento Cronos WCRO -> CRO trovato");
                                    String MT[];
                                    MT = MovimentiCrypto.creaMovimento(MO, MI,
                                        movimento[3], movimento[4],
                                        timestamp, null, null, 1, 1, null, null, "A",
                                        movimento[24], null, null);
                                    MT[30] = movimento[30];
                                    //Creo un movimento di uscita di WCRO che poi verrà trasformato in scambio differito dal sistema
                                    MovDaAggiungere.add(MT);
                                    MovDaEliminare.add(movimento[0]);
                                    System.out.println("Sistemato movimento WCRO");
                                   // MappaCryptoWallet.put(IDNuovoMov, MT);
                                   // ClassificazioneTrasf_Modifica.CreaMovimentiScambioCryptoDifferito(IDNuovoMov, movimento[0]);
                                    // System.out.println("Trovato scambio con WCRO");
                                
                                }
                            
                            
                            
                            
                            
                            
                            
                            
                            
                            
                            
                            if (!movimento[23].equals(UltimoBlocco)&&!UltimoBlocco.isBlank()){
                                //Se il blocco che sto analizzando è diverso dal blocco precedente allora posso fare le verifiche sulla giacenza del blocco precedente e sistemare le cose
                                
                                // System.out.println("Sono qui");
                                String rima=GiacenzeCRO_RimanzeBlocco(UltimoBlocco,Wallet.split(" ")[0]);
                                //a questo punto faccio il check e se il risultato è null annullare tutto
                                //questo perchè altrimenti rischio di mandare avanti un conto sbagliato
                                //Ovviamente annullo mandando fuori un errore
                                if (rima==null){
                                    String testoMessaggio="""
                                                       Errore nello scaricamento delle rimanenze dei singoli blocchi di CRO
                                                       Verra' interrotta l'analisi, riprovare pi\u00f9 tardi""";
                                    Dialoghi.showConfirmDialog(ccc,testoMessaggio,"Errore",JOptionPane.DEFAULT_OPTION, JOptionPane.ERROR_MESSAGE,null);
                                    LoggerGC.ScriviErrore(testoMessaggio);
                                    return null;

                                }
                                //Blocco troppo vecchio per lo stato storico del nodo RPC: non è un errore bloccante,
                                //ma la verifica per questo blocco non è possibile. Salto la riconciliazione per questo
                                //singolo blocco (mantengo il totale calcolato dai movimenti importati, senza crearne
                                //uno correttivo) e lo segnalo nel riepilogo finale.
                                else if (rima.equals(GIACENZE_CRO_BLOCCO_NON_DISPONIBILE)){
                                    BlocchiNonVerificati.add(UltimoBlocco);
                                }
                                else {
                                BigDecimal TotaleVoluto=new BigDecimal(rima);
                                if (TotaleVoluto.compareTo(TotaleQta)!=0){//se i 2 totali non corrispondono creo il movimento che sistema le cose
                                    String RT[]=GiacenzeCRO_CreaMovCorretivo(PrimaTransBlocco,TotaleQta,TotaleVoluto);
                                    if(RT!=null)RigheTabella.add(RT);
                                    TotaleQta=TotaleVoluto;//A Questo punto il nuovo totale dovrà essere quello voluto
                                    //break;
                                }
                                }
     
                                
                               
                               
                                
                            }
                            if (!movimento[23].equals(UltimoBlocco)){
                                PrimaTransBlocco=movimento[0];
                            }
                            //Finite le varie verifiche procedo con la somma e incremento la voce ultimo blocco
                            if (AddressU.equalsIgnoreCase("CRO"))
                            {
                                //se non è un campo numerico vuol dire che c'è un errore nel campo quindi esco
                                if (!Funzioni.isNumeric(movimento[10], false))
                                {
                                    LoggerGC.ScriviErrore("Errore su id:"+movimento[0]+" qta(campo 10):"+movimento[10]+" non è numerico");
                                    return null;
                                }
                                TotaleQta = TotaleQta.add(new BigDecimal(movimento[10])).stripTrailingZeros();
                            }
                            if (AddressE.equalsIgnoreCase("CRO"))
                            {
                                //se non è un campo numerico vuol dire che c'è un errore nel campo quindi esco
                                if (!Funzioni.isNumeric(movimento[13], false))
                                    {
                                        LoggerGC.ScriviErrore("Errore su id:"+movimento[0]+" qta(campo 13):"+movimento[13]+" non è numerico");
                                        return null;
                                    }
                                TotaleQta = TotaleQta.add(new BigDecimal(movimento[13])).stripTrailingZeros();
                            }
                            UltimoBlocco=movimento[23];
                        }
                    }
                
            }
            
            //Ora creo tutti i movimenti correttivi che ho messo da parte nella lista
            for (String RT[]:RigheTabella){
                MappaCryptoWallet.put(RT[0], RT);
               // System.out.println("Sto correggendo");
            }
            for (String RT[]:MovDaAggiungere){
                MappaCryptoWallet.put(RT[0], RT);
            }
            for (String id:MovDaEliminare){
                MappaCryptoWallet.remove(id);
            }
            if (!RigheTabella.isEmpty())Principale.TabellaCryptodaAggiornare=true;
            if (!MovDaAggiungere.isEmpty())Principale.TabellaCryptodaAggiornare=true;
            if (!MovDaEliminare.isEmpty())Principale.TabellaCryptodaAggiornare=true;
            //Il nodo RPC usato per la verifica (cronos.org/explorer/api) non conserva lo stato storico
            //per blocchi troppo vecchi: per quei blocchi la riconciliazione è stata saltata (vedi
            //GiacenzeCRO_RimanzeBlocco). Lo segnalo qui perché non è un errore ma un limite reale:
            //il totale delle giacenze CRO su quei tratti storici resta quello calcolato dai soli
            //movimenti importati, senza la verifica di riscontro contro la blockchain.
            if (!BlocchiNonVerificati.isEmpty()){
                String elenco = BlocchiNonVerificati.size()<=20
                        ? String.join(", ", BlocchiNonVerificati)
                        : String.join(", ", BlocchiNonVerificati.subList(0,20))+", ... (+"+(BlocchiNonVerificati.size()-20)+" altri)";
                String testoAvviso="Attenzione: per "+BlocchiNonVerificati.size()+" blocchi la giacenza CRO storica non era più disponibile sul nodo RPC "+
                        "(limite di profondità dell'archivio) e la riconciliazione è stata saltata per quei blocchi:\n"+elenco+
                        "\nIl totale calcolato dai movimenti importati non è stato verificato contro la blockchain per questi tratti storici.";
                LoggerGC.logInfo(testoAvviso);
                Dialoghi.showConfirmDialog(ccc,testoAvviso,"Attenzione",JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE,null);
            }
    return "Ok";

    }
        
    /** Esito di {@link #DeFi_GiacenzeL1_Sistema} quando il saldo sulla blockchain non si è potuto leggere. */
    static final String SALDO_NON_LETTO = "Saldo non letto";

    /**
     * Se {@link #DeFi_GiacenzeL1_Sistema} controlla questa rete. Restano fuori quelle con una strada loro e quelle lette dai
     * nodi pubblici, dove la moneta della rete viene dallo stato del blocco ed è già esatta.
     */
    static boolean DeFi_GiacenzeL1_SiControlla(String Rete) {
        return !Rete.equals("SOL")&&!Rete.equals("BSC")&&!Rete.equals("BASE")&&!Rete.equals("AVAX")&&!Rete.equals("CRO")&&!Rete.equals("BTC")
                &&!Reti.IMPORT_NATIVI.contains(Rete)&&!NodoPubblicoDefi.PROVIDER.equals(DeFi_ProviderEffettivo(Rete));
    }

    /**
 * Come {@link #GiacenzeCRO_Sistema}, ma generico per la moneta nativa (L1) di qualsiasi rete EVM diversa da
 * Solana, BSC, Base, Avalanche, Cronos e Bitcoin (gestite separatamente): somma i movimenti della moneta
 * nativa registrati sul wallet, confronta il totale con la giacenza reale on-chain
 * ({@link #DeFi_GiacenzeL1_Rimanze}) e genera un movimento di rettifica accanto all'ultimo movimento della moneta: una
 * commissione se il programma ha calcolato più giacenza del reale, un deposito a costo zero se ne ha calcolata meno.
 * Non fa nulla (ma restituisce comunque {@code "Ok"}) se {@code Rete} è tra quelle gestite separatamente.
 * @param Wallet nome del wallet DeFi su cui operare
 * @param Rete identificativo della blockchain/rete
 * @param ccc componente parent per eventuali dialog
 * @param progressb finestra di progresso, usata anche per verificare se l'operazione è stata interrotta
 * @return {@code "Ok"} al termine dell'elaborazione (anche se non applicabile alla rete indicata), {@link #SALDO_NON_LETTO} se il
 *         saldo sulla blockchain non si è potuto leggere (nessun movimento), oppure {@code null} se interrotta dall'utente
 */
public static String DeFi_GiacenzeL1_Sistema(String Wallet, String Rete, Component ccc, Download progressb) {
        //sistemo le giacenze sulle rete ethereum compatibili
        if (DeFi_GiacenzeL1_SiControlla(Rete)){
        progressb.setDefaultCloseOperation(0);
        progressb.Titolo("Sistemazione Giacenze moneta di Scambio su Wallet " + Wallet);
        progressb.SetLabel("Sistemazione Giacenze");
        progressb.SetMassimo(MappaCryptoWallet.size());
        progressb.avanzamento = 0;
        int avanzamento = 0;
        BigDecimal TotaleQta = new BigDecimal(0);
        String IDUltimoMovimento=null;
        String MonetaRete = Principale.Mappa_ChainExplorer.get(Rete)[2];
        for (String[] movimento : MappaCryptoWallet.values()) {
            progressb.SetAvanzamento(avanzamento);
            avanzamento++;
            if (progressb.FineThread()) {
                //thread.join();
                return null;

            }

            // long DataMovimento = OperazioniSuDate.ConvertiDatainLong(movimento[1]);
            String AddressU = movimento[26];
            String AddressE = movimento[28];
            String WalletRiga = movimento[3].split("\\(")[0].trim();
            String ReteMov=Funzioni.TrovaReteDaIMovimento(movimento);           
            if (Wallet.equalsIgnoreCase(WalletRiga) && movimento[4].trim().equalsIgnoreCase("Wallet")){
                //if (ReteMov==null)System.out.println("ERRORE NEL RECUPERO DELLA RETE : "+movimento[0]);
                if (ReteMov!=null&&ReteMov.equalsIgnoreCase(Rete)) {
                    //Finite le varie verifiche procedo con la somma e incremento la voce ultimo blocco
                    if (AddressU.equalsIgnoreCase(MonetaRete)&&!movimento[8].isBlank()) {
                       /* System.out.println(movimento[0]);
                        System.out.println(movimento[3]+" - " +AddressU+" - "+MonetaRete);
                        System.out.println(movimento[10]+" - "+TotaleQta);
                        System.out.println("----");*/
                        TotaleQta = TotaleQta.add(new BigDecimal(movimento[10])).stripTrailingZeros();
                        IDUltimoMovimento = movimento[0];
                    }
                    if (AddressE.equalsIgnoreCase(MonetaRete)&&!movimento[11].isBlank()) {
                        TotaleQta = TotaleQta.add(new BigDecimal(movimento[13])).stripTrailingZeros();
                        IDUltimoMovimento = movimento[0];
                    }
                }
            }
        }
        String GiacenzaReale=DeFi_GiacenzeL1_Rimanze(Wallet.split(" ")[0],Rete);
        if (GiacenzaReale==null) {
            LoggerGC.logInfo("[Rettifica] Saldo di "+MonetaRete+" non letto su "+Rete+" per il wallet "+Wallet+": giacenza non controllata");
            return SALDO_NON_LETTO;
        }
        String QtaNuovoMovimento = null;
        if (GiacenzaReale!=null) QtaNuovoMovimento = new BigDecimal(GiacenzaReale).subtract(TotaleQta).stripTrailingZeros().toPlainString();       
        if (QtaNuovoMovimento!=null && IDUltimoMovimento!=null && !QtaNuovoMovimento.equals("0") && QtaNuovoMovimento.contains("-")) {
                        
                                //adesso compilo la parte comune del movimento
                                String RTOri[] = MappaCryptoWallet.get(IDUltimoMovimento);
                                long DataRiferimento = FunzioniDate.ConvertiDatainLongMinuto(RTOri[1]);
                                //il movimento in questo caso deve finire successivamente a quello selezionato
                                //quindi aggiungo 1 secondo al tempo del movimento originale per trovare quello da mettere
                                long NuovoOrario = Long.parseLong(RTOri[0].split("_")[0]) + 1;
                                String RT[] = new String[ColonneTabella];
                                RT[0] = "";//questo può variare in caso di movimento di commissione per cui lo metto nel capitolo successivo
                                String IDOriSplittato[] = RTOri[0].split("_");
                                for(int ki=1;ki<30;ki++){
                                            RT[0] = NuovoOrario + "_" + IDOriSplittato[1] + ".Rettifica_1_"+ki+"_PC";
                                            if(MappaCryptoWallet.get(RT[0])==null){
                                               break;
                                            }
                                        }
                                RT[1] = RTOri[1];
                                RT[2] = "1 di 1";
                                RT[3] = RTOri[3];
                                RT[4] = RTOri[4];
                                RT[5] = "COMMISSIONI";
                                RT[18] = "PCO - COMMISSIONE";
                                RT[6] = MonetaRete + " ->";
                                RT[8] = MonetaRete;
                                RT[9] = "Crypto";//da prendere dalla tabella prima
                                RT[10] = QtaNuovoMovimento;
                                Moneta M1 = new Moneta();
                                M1.Moneta = MonetaRete;
                                M1.MonetaAddress = MonetaRete;
                                M1.Qta = QtaNuovoMovimento;
                                M1.Tipo = "Crypto";
                                M1.Rete = Funzioni.TrovaReteDaIMovimento(RTOri);
                                Prezzi.InfoPrezzo IP = Prezzi.DammiPrezzoInfoTransazione(M1, null, DataRiferimento, M1.Rete, "");
                                if (IP!=null)RT[40] = IP.Ritorna40();
                                BigDecimal Prezzo=new BigDecimal(Prezzi.DammiPrezzoTransazione(M1, null, DataRiferimento, null, true, 2, M1.Rete,""));
                                /*if (Prezzo.compareTo(new BigDecimal(0))==0){
                                    Prezzo=ValoreUnitarioToken.multiply(new BigDecimal(QtaNuovoMovimento)).setScale(2,RoundingMode.HALF_UP).abs();
                                }*/
                                RT[15] = Prezzo.toPlainString();
                                RT[21] = "Rettifica Giacenza";
                                RT[22] = "M";
                                RT[26] = MonetaRete;
                                RT[29] = RTOri[29];
                                RiempiVuotiArray(RT);
                                //Adesso scrivo il movimento
                                MappaCryptoWallet.put(RT[0], RT);
                                Principale.TabellaCryptodaAggiornare = true;        
                            
                        
                    } else if (QtaNuovoMovimento!=null && IDUltimoMovimento!=null && !QtaNuovoMovimento.equals("0")){
                        //Gestisco i movimenti di Carico (Depositi)
                                //adesso compilo la parte comune del movimento
                               //System.out.println(IDUltimoMovimento);
                                String RTOri[] = MappaCryptoWallet.get(IDUltimoMovimento);
                                String IDOriSplittato[] = RTOri[0].split("_");
                                long DataRiferimento = FunzioniDate.ConvertiDatainLongMinuto(RTOri[1]);
                                //il movimento in questo caso deve finire successivamente a quello selezionato
                                //quindi tolgo 1 secondo al tempo del movimento originale per trovare quello da mettere
                                long NuovoOrario = Long.parseLong(RTOri[0].split("_")[0]) - 1;
                                String RT[] = new String[ColonneTabella];
                                for(int ki=1;ki<30;ki++){
                                            RT[0] = NuovoOrario + "_" + IDOriSplittato[1] + ".Rettifica_1_"+ki+"_DC";
                                            if(MappaCryptoWallet.get(RT[0])==null){
                                               break;
                                            }
                                        }
                                RT[1] = RTOri[1];
                                RT[2] = "1 di 1";
                                RT[3] = RTOri[3];
                                RT[4] = RTOri[4];
                                RT[5] = "DEPOSITO A COSTO 0";
                                RT[18] = "DCZ - DEPOSITO A COSTO 0";
                                RT[6] = " ->" + MonetaRete;
                                RT[11] = MonetaRete;
                                RT[12] = "Crypto";
                                RT[13] = QtaNuovoMovimento;
                                Moneta M1 = new Moneta();
                                M1.Moneta = MonetaRete;
                                M1.MonetaAddress = MonetaRete;
                                M1.Qta = QtaNuovoMovimento;
                                M1.Tipo = "Crypto";
                                M1.Rete = Funzioni.TrovaReteDaIMovimento(RTOri);
                                Prezzi.InfoPrezzo IP = Prezzi.DammiPrezzoInfoTransazione(M1, null, DataRiferimento, M1.Rete, "");
                                if (IP!=null)RT[40] = IP.Ritorna40();
                                BigDecimal Prezzo=new BigDecimal(Prezzi.DammiPrezzoTransazione(M1, null, DataRiferimento, null, true, 2, M1.Rete,""));
                                /*if (Prezzo.compareTo(new BigDecimal(0))==0){
                                    Prezzo=ValoreUnitarioToken.multiply(new BigDecimal(SQta)).setScale(2,RoundingMode.HALF_UP).abs();
                                }*/
                                RT[15] = Prezzo.toPlainString();
                                RT[21] = "Rettifica Giacenza";
                                RT[22] = "M";
                                RT[28] = MonetaRete;
                                RT[29] = RTOri[29];
                                RiempiVuotiArray(RT);
                                //Adesso scrivo il movimento
                                MappaCryptoWallet.put(RT[0], RT);
                                Principale.TabellaCryptodaAggiornare = true;
                    }
        }
        return "Ok";

    }
    
    /**
     * Scarica tramite l'API Moralis {@code getWalletHistory} (usata solo per BSC, Base e Avalanche) la
     * cronologia delle transazioni di un wallet a partire da un blocco, paginando tramite cursore fino a un
     * massimo di 4 pagine (~500 movimenti) per limitare il consumo della quota API, e le raggruppa in oggetti
     * {@link TransazioneDefi} per transazione. Scarta le transazioni (hash+blocco) già presenti in
     * {@link Principale#MappaCryptoWallet} per evitare duplicati.
     * @param walletAddress indirizzo del wallet da interrogare
     * @param Rete identificativo della blockchain/rete (una tra quelle supportate da Moralis)
     * @param Blocco numero di blocco da cui iniziare (incrementato di 1 rispetto all'ultimo importato, quindi qui decrementato di 1 per ripartire da quello potenzialmente incompleto)
     * @param ccc componente parent per eventuali dialog
     * @param progressb finestra di progresso, usata anche per verificare se l'operazione è stata interrotta
     * @return mappa hash transazione → {@link TransazioneDefi} con le transazioni scaricate
     */
    public static Map<String, TransazioneDefi> DeFi_RitornaTransazioniMoralis(String walletAddress, String Rete, String Blocco,Component ccc,Download progressb) {
        Map<String, TransazioneDefi> MappaTransazioniDefi = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        DeFi_MoralisCompleto = false;
       // progressb.setDefaultCloseOperation(0);
       // progressb.Titolo("Importazione dati da Moralis getWalletHistory");
        //Tramite Moralis voglio scaricare solo BSC, BASE e Avalanche
        progressb.SetLabel("Scaricamento da " + walletAddress + " ("+Rete+") in corso...");
        progressb.setIndeterminate(true);
        String apiKey = DatabaseH2.Opzioni_Leggi("ApiKey_Moralis");
        String Block=String.valueOf(Long.parseLong(Blocco)-1);//il blocco di partenza è già incrementato di 1 per cui tolgo 1 perchè voglio partire dall'ultimo che potrebbe essere incompleto

        //Siccome potrebbe capitare che venga scaricato un movimento che ho già devo verificare il transaction hash e blocco e se li ho già non devo aggiungere il movimento
        //Adesso scorro il database e recupero tutti gli hash + blocco del wallet in questione
        Set<String> setBlockHash = new HashSet<>();
        for (String Movimento[]:MappaCryptoWallet.values()){
            setBlockHash.add(Movimento[23]+Movimento[24]);
        }
       /* Dialoghi.showConfirmDialog(ccc, Block,
                    "Scaricati 5000 movimenti",JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE,null);*/
        
        
        try {
                String MonetaRete = Principale.Mappa_ChainExplorer.get(Rete)[2];
                String chain = Rete.toLowerCase(); // Esempio: "bsc", "eth"
               // String Blocco = walletInfo.split(";")[1];

                String cursor = null;
                boolean continueFetching = true;
                //int ava = 0;
                
                //contatore e cicli massimi mi servono per evitare di terminare la quota delle api moralis
                //quindi al massimo per ogni wallet scarico 1000 transazioni
                int contatore=0;
                int ciclimassimi=4;//circa 500 movimenti

                while (continueFetching && !progressb.FineThread()) {
                    contatore++;
                    String url = "https://deep-index.moralis.io/api/v2.2/wallets/" + walletAddress + "/history?chain=" + chain + "&limit=100&from_block=" + Block + "&order=asc";
                    if (DeFi_BloccoFinale > 0) url += "&to_block=" + DeFi_BloccoFinale;
                    if (cursor != null && !cursor.isEmpty() &&!cursor.equalsIgnoreCase("null")) {
                        url += "&cursor=" + cursor;
                    }
//continueFetching=false;
                    // Chiamata GET a Moralis
                    System.out.println(url);
                    URL obj = new URL(url);
                    HttpURLConnection con = (HttpURLConnection) obj.openConnection();
                    con.setRequestMethod("GET");
                    con.setRequestProperty("accept", "application/json");
                    //con.setRequestProperty("X-API-Key", DatabaseH2.Opzioni_Leggi("ApiKey_Moralis"));
                    
                    
/*System.out.println("API Key length: " + (apiKey != null ? apiKey.length() : "NULL") + 
                   " | First chars: " + (apiKey != null && apiKey.length() > 5 ? apiKey.substring(0, 5) + "..." : "vuota"));*/

                    con.setRequestProperty("X-API-Key", apiKey);
                    
                    

                    int responseCode = con.getResponseCode();
                    if (responseCode != 200) {
                        String Errore="Errore nella richiesta API Moralis, codice: " + responseCode;
                        LoggerGC.ScriviErrore(Errore);
                        Dialoghi.showConfirmDialog(ccc, Errore+
                            "\nRiprovare in un secondo momento.",
                            "Errore", JOptionPane.DEFAULT_OPTION, JOptionPane.ERROR_MESSAGE, null);
                        return null;
                    }

                    BufferedReader in = new BufferedReader(new InputStreamReader(con.getInputStream()));
                    String inputLine;
                    StringBuilder response = new StringBuilder();
                    while ((inputLine = in.readLine()) != null) {
                        response.append(inputLine);
                    }
                    in.close();
                    
                 
              /*   //Parte per i test così non devo interrogare morali ogni volta visto che il json ce l'ho
                    Path path = Paths.get("c:/java/json.json");
                    StringBuilder response = new StringBuilder();
                    try {
                        Files.lines(path).forEach(line -> response.append(line).append(System.lineSeparator()));
                    } catch (IOException e) {
                    e.printStackTrace();
                    }*/
                    
                    if (VarCondivise.LogJsonDefi) {
                        LoggerGC.logInfo("Risposta: "+response);
                    }

                    //Traccia nel documento di origine dello scaricamento DeFi in corso. Qui la chiave API
                    //viaggia nell'header X-API-Key e non nell'URL, quindi non c'è nulla da oscurare
                    DocumentiFonte.AggiungiRispostaWeb(DocumentoFonteCorrente, url, response.toString());
                    JSONObject jsonResponse = new JSONObject(response.toString());
                    JSONArray results = jsonResponse.getJSONArray("result");
                    cursor = jsonResponse.optString("cursor", "");  // aggiornamento cursor
                    if (contatore>ciclimassimi)
                    {
                        cursor=null;
                        String text="Sono stati scaricati molti movimenti per il wallet "+walletAddress+" su chain "+chain+".\n\n"
                                + "Lo scaricamento viene interrotto per evitare di terminare le chiamate api a Moralis senza terminare l'import.\n\n"
                                + "Per continuare con l'import degli altri movimenti scaricare nuovamente i dati dal wallet.\n";
                        Dialoghi.showConfirmDialog(ccc, text,
                    "Scaricati molti movimenti",JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE,null);
                    }
                    //cursor=null;
                    if (cursor==null||cursor.isEmpty()||cursor.equalsIgnoreCase("null")){
                        continueFetching=false;
                    }

                    //Prezzi della pagina a gruppi (vedi il percorso explorer)
                    PrezziImportDeFi.PreScarica(PrezziImportDeFi.RaccogliMoralis(results, walletAddress, Rete, MonetaRete),
                            "import Moralis " + Rete, progressb);

                    // Elaboro ogni transazione
                    for (int i = 0; i < results.length(); i++) {
                        if (progressb.FineThread()) {
                            return null;
                        }
                        JSONObject tx = results.getJSONObject(i);

                        String hash = tx.getString("hash");
                        String BloccoT = tx.optString("block_number", null);
                        
                        
                        //Controllo se la combo blocco+hash è già presente, così lo fosse salto il movimento
                        //non serve controllare il wallet tanto la probabilità di avere blocco+hash uguale è praticamente nulla
                        String BloccoHash = BloccoT+hash;
                        if (setBlockHash.contains(BloccoHash))
                        {
                            //Continuo con i movimento successivo
                            continue;
                        }

                        // Recupera o crea transazione
                        TransazioneDefi trans = MappaTransazioniDefi.get(walletAddress + "." + hash);
                        if (trans == null) {
                            trans = new TransazioneDefi();
                            MappaTransazioniDefi.put(walletAddress + "." + hash, trans);
                        }

                        // --------------------------
                        //   CAMPI BASE DELLA TX (Qua valorizzo solo le eventuali commissioni)
                        // --------------------------
                        // Timestamp ISO 8601
                        // Esempio: "2024-07-22T01:53:29.000Z"
                        String timeStampISO = tx.optString("block_timestamp", null);

                        // Converto in long
                        long epochMs = FunzioniDate.ConvertiISO8601toMillis(timeStampISO);
                        //Moralis è l'unico provider che espone la data in ISO 8601: tutti gli altri
                        //(Etherscan, Blockscout, mempool.space) valorizzano TransazioneDefi.TimeStamp con un
                        //epoch, ed è quello che si aspetta TransazioneDefi.RitornaRigheTabella, che altrimenti
                        //fallisce il Long.parseLong e ripiega su DataOra segnalando un errore per ogni movimento.
                        //Normalizzo quindi qui, alla sorgente, mantenendo l'invariante comune a tutti i provider.
                        if (timeStampISO != null) trans.TimeStamp = String.valueOf(epochMs);
                        trans.DataOra = FunzioniDate.ConvertiDatadaLongAlSecondo(epochMs);
                        
                        trans.Wallet = walletAddress;
                        trans.HashTransazione = hash;
                        trans.Rete = Rete;
                        trans.Blocco = tx.optString("block_number", null);
                        trans.MonetaCommissioni=MonetaRete;
                        trans.QtaCommissioni=null;
                        boolean SPAM = tx.optBoolean("possible_spam",false);
                        
                        String from1 = tx.optString("from_address", null);
                        //String to1 = tx.optString("to_address", null);
                        String fee = tx.optString("transaction_fee", null);
                        //String value = new BigDecimal(transaction.getString("value")).multiply(new BigDecimal("1e-" + tokenDecimal)).stripTrailingZeros().toPlainString();
                        if (fee!=null&&Funzioni.isNumeric(fee, false)&&!fee.equalsIgnoreCase("0")){
                             if (from1.equalsIgnoreCase(walletAddress)) {
                                //le commissioni le ho solo quando è il mio wallet che chiama la transazione
                                trans.QtaCommissioni = "-" + fee;
                            }
                        }
                        if (SPAM)trans.TipoTransazione=tx.optString("category", "")+" - Possibile SPAM";
                        else trans.TipoTransazione = tx.optString("category", "");
                        trans.TransazioneOK = tx.optInt("receipt_status", 0) == 1;

                      //  String category = tx.optString("category", "");

                        // ------------------------------------------------
                        //          TRASFERIMENTI ERC20
                        // ------------------------------------------------
                        //Questa stringa serve per compararla con quella degli NFT nella parte sotto
                        //Se corrisponde vuol dire che quello non è un NFT ma una riga doppia mal interpretata da moralis
                        //ovvero interpreta il movimento sia come NFT che come Token
                        String TokenAddressERC20="";
                        if (tx.has("erc20_transfers")) {
                            JSONArray erc20 = tx.getJSONArray("erc20_transfers");

                            for (int j = 0; j < erc20.length(); j++) {
                                JSONObject tok = erc20.getJSONObject(j);

                                String tokenSymbol = tok.optString("token_symbol");
                                String tokenName = tok.optString("token_name","");
                                TokenAddressERC20 = tok.optString("address");
                                String from = tok.optString("from_address");
                                String to = tok.optString("to_address");
                                String valueFormatted = tok.optString("value_formatted", "0");
                                try {
                                    BigDecimal valorePuro = new BigDecimal(tok.optString("value", "0"));
                                    int decimali = tok.optInt("token_decimals", 0);
                                    if (valorePuro.signum() != 0 && decimali > 0) {
                                        valueFormatted = valorePuro.movePointLeft(decimali).toPlainString();
                                    }
                                } catch (NumberFormatException e) {
                                    //inquesto caso non faccio nulla e uso il valueFormatted perchè vuol dire che gli alri valori non sono disponibili
                                }
                                boolean outgoing = from.equalsIgnoreCase(walletAddress);

                                String qta = outgoing ? "-" + valueFormatted : valueFormatted;
                                String addr = outgoing ? to : from;

                                trans.InserisciMonete(
                                        tokenSymbol,
                                        tokenName,
                                        TokenAddressERC20,
                                        addr,
                                        qta,
                                        "Crypto"
                                );
                            }
                        }

                        // ------------------------------------------------
                        //          TRASFERIMENTI NATIVI (BNB/ETH/MATIC)
                        // ------------------------------------------------
                        if (tx.has("native_transfers")) {
                            JSONArray nat = tx.getJSONArray("native_transfers");
                            String precedente="";
                            boolean InternalPrecedente=false;

                            for (int j = 0; j < nat.length(); j++) {
                                JSONObject nt = nat.getJSONObject(j);

                                String from = nt.optString("from_address");
                                String to = nt.optString("to_address");
                                String symbol = nt.optString("token_symbol", MonetaRete);
                                String valueFormatted = nt.optString("value_formatted", "0");
                               // String InternalTransaction = nt.optString("internal_transaction","");
                                boolean InternalTransactionB = nt.optBoolean("internal_transaction",false);
                                String attuale=from+to+symbol+valueFormatted;
                                //String direction = nt.optString("direction", "");

                                boolean outgoing = from.equalsIgnoreCase(walletAddress);

                                String qta = outgoing ? "-" + valueFormatted : valueFormatted;
                                String addr = outgoing ? to : from;
                                
                                boolean attualeUgualePrecedente=attuale.equalsIgnoreCase(precedente);
                                
                                //Se entrambi i movimenti hanno internal transaction false li devo il movimento lo devo sicuramente scrivere
                                boolean continuaComunque=!InternalPrecedente&&!InternalTransactionB;
                                
                               //se il movimento è diverso dal precedente o se è uguale ma i movimenti sono entrambi non interni allora scrivo
                               //il movimento, se uno è unterno e l'altro no non devo scrivere nulla in qunto è già stato fatto nel movimento precedente
                               if(!attualeUgualePrecedente||
                                       (attualeUgualePrecedente&&continuaComunque))
                               {
                                    trans.InserisciMonete(
                                        symbol,
                                        symbol,
                                        symbol,
                                        addr,
                                        qta,
                                        "Crypto"
                                );
                                }
                               precedente=attuale;
                               InternalPrecedente=InternalTransactionB;
                            }
                        }

                        // ------------------------------------------------
                        //                  NFT
                        // ------------------------------------------------
                        if (tx.has("nft_transfers")) {
                            JSONArray nft = tx.getJSONArray("nft_transfers");

                            for (int j = 0; j < nft.length(); j++) {
                                JSONObject nt = nft.getJSONObject(j);

                                String tokenId = nt.optString("token_id");
                                String tokenSymbol = nt.optString("token_symbol");
                                if (tokenSymbol.isBlank())tokenSymbol=tokenId;
                                if (tokenSymbol.isBlank())tokenSymbol="NFT";
                                if (!tokenId.isBlank())tokenSymbol=tokenSymbol+"-"+tokenId;
                                String addressNFT = nt.optString("token_address");
                               // tokenSymbol=tokenSymbol+"-"+addressNFT;
                                String fromNFT = nt.optString("from_address");
                                String toNFT = nt.optString("to_address");
                                String amountNFT = nt.optString("amount", "1");

                                boolean outgoing = fromNFT.equalsIgnoreCase(walletAddress);

                                String qta = outgoing ? "-" + amountNFT : amountNFT;
                                String addr = outgoing ? toNFT : fromNFT;

                                if (!TokenAddressERC20.equalsIgnoreCase(addressNFT))
                                {
                                    //Se entroqua vuol dire che è un NFT vero e proprio e non un doppione mal interpretato di un token
                                    trans.InserisciMonete(
                                            tokenSymbol,
                                            tokenSymbol,
                                            addressNFT,
                                            addr,
                                            qta,
                                            "NFT",
                                            tokenId
                                    );
                                }
                            }
                        }
                    }
                }
                //Fine ciclo
                DeFi_MoralisCompleto = contatore <= ciclimassimi && !progressb.FineThread();
            
        } catch (Exception e) {
           LoggerGC.ScriviErrore(e);
           
        }
        return MappaTransazioniDefi;
    }

    
      
    /** Quante volte si riprova una richiesta a un explorer che ha risposto HTTP 429 prima di arrendersi. */
    private static final int TENTATIVI_429 = 4;
    /**
     * Attesa base fra un tentativo e il successivo dopo un HTTP 429; cresce a ogni tentativo (2, 4, 6, 8 s).
     * <p>E' tarata sulla PRO API di Blockscout, l'unico 429 che un'attesa possa davvero risolvere: li' il
     * limite e' 5 richieste al secondo su una finestra di **un secondo** (misurato: 12 richieste in
     * parallelo, 5 passate e 7 rifiutate, e nessun header {@code Retry-After}), quindi bastano pochi
     * secondi. Sulle vecchie istanze pubbliche per-chain il 429 e' invece una finestra di decine di
     * minuti: nessuna attesa ragionevole la risolve, e infatti li' i tentativi servono solo a non
     * abbandonare l'importazione al primo colpo prima di riportare il messaggio del server.
     */
    private static final int ATTESA_429_SECONDI = 2;
    /** Tetto all'attesa dopo un HTTP 429, anche quando il server chiede di più con Retry-After. */
    private static final int ATTESA_429_MASSIMA_SECONDI = 90;
    /**
     * Soglia, in millisecondi, sopra la quale un {@code X-Ratelimit-Reset} indica la finestra "senza
     * chiave" di Blockscout e non quella della PRO API. Misurato il 13/09/2026 su ETH/ARB/BASE/POL/
     * GNOSIS/OP/INK: senza chiave la finestra è di almeno 44 minuti (2.647.368 ms osservati), con la
     * chiave sulla PRO API è di circa un secondo. 30 secondi sta comodamente fra i due, con margine
     * enorme su entrambi i lati.
     */
    private static final long SOGLIA_FINESTRA_LUNGA_MS = 30_000;

    /**
     * Decide se un HTTP 429 di un explorer Blockscout-family è la finestra "senza chiave" (fino a
     * decine di minuti, misurata) o una finestra breve dove riprovare ha senso (la PRO API con chiave,
     * ~1 secondo, o un altro explorer). Il segnale è il valore dell'header {@code X-Ratelimit-Reset} in
     * millisecondi: nessuna attesa ragionevole risolve il primo caso, quindi lì l'importazione si ferma
     * subito con un avviso invece di consumare {@link #TENTATIVI_429} tentativi senza speranza.
     * <p>Non guarda l'host: la stessa istanza (es. {@code gnosis.blockscout.com}) rimanda a un dominio
     * diverso per chain ({@code gnosisscan.io}) ma espone lo stesso limite, quindi un elenco di host
     * sarebbe fragile. Una chiave già in uso per questa richiesta esclude sempre il caso "senza
     * chiave", anche se per qualche motivo il reset fosse comunque lungo.
     * @param resetMs valore grezzo dell'header {@code X-Ratelimit-Reset}, o {@code null}/non numerico
     *                 se l'header manca
     * @param apiKeyPresente se per questa richiesta è già stata usata una ApiKey Blockscout
     */
    static boolean Explorer_FinestraSenzaChiaveEsaurita(String resetMs, boolean apiKeyPresente) {
        if (apiKeyPresente || resetMs == null) return false;
        String v = resetMs.trim();
        if (!Funzioni.isNumeric(v, false)) return false;
        try {
            return Long.parseLong(v) > SOGLIA_FINESTRA_LUNGA_MS;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /**
     * Provider di default per una chain, usato quando l'utente non ha salvato
     * una preferenza esplicita nella tabella PROVIDERDEFI.
     * Cronos usa Blockscout di default perché il vecchio provider Cronoscan
     * non permette di impostare un blocco di partenza per lo scaricamento.
     * Gnosis (chainid 100) usa Blockscout perché dal 01/09/2026 esce dal piano
     * gratuito di Etherscan V2: l'istanza pubblica gnosis.blockscout.com risponde
     * senza chiave a tutte e 5 le azioni usate dall'importazione, rispetta
     * startblock/sort e restituisce fino a 10000 record per richiesta, quindi la
     * paginazione per blocco già usata per Etherscan funziona identica.
     */
    public static String DeFi_ProviderDefault(String Rete) {
        if (Rete.equalsIgnoreCase("CRO")) return "BLOCKSCOUT";
        if (Rete.equalsIgnoreCase("GNOSIS")) return "BLOCKSCOUT";
        //OP è fuori dal piano gratuito di Etherscan V2; l'istanza pubblica Blockscout risponde a tutte
        //e 5 le azioni usate dall'import, quindi la chain è utilizzabile senza chiave a pagamento
        if (Rete.equalsIgnoreCase("OP")) return "BLOCKSCOUT";
        //Ink non è affatto su Etherscan V2 (a differenza di OP/GNOSIS, che ci sono ma a pagamento):
        //qui BLOCKSCOUT è l'unico provider possibile, non solo il default (vedi
        //DeFi_ProviderDisponibili, che per questo non offre ETHERSCAN per INK)
        if (Rete.equalsIgnoreCase("INK")) return "BLOCKSCOUT";
        if (Rete.equalsIgnoreCase("ROBINHOOD")) return "BLOCKSCOUT"; //stesso caso di Ink, vedi sopra
        //Moralis non pubblica piu' un piano gratuito (solo Starter 149 $/mese): tenerlo come default
        //vorrebbe dire che chi installa il programma oggi non riesce a scaricare nulla su queste chain
        //finche' non paga un abbonamento. Dettagli e verifiche in
        //nocommit/Documentazione/Analisi_Provider_BSC.md.
        // - AVAX (uscita da Moralis il 13/09/2026): Routescan risponde senza chiave a tutte e cinque
        //   le azioni piu' balance e non limita le richieste (15 consecutive, tutte 200).
        // - BASE (uscita da Moralis il 14/09/2026): l'istanza Blockscout ufficiale funziona senza
        //   chiave, ma le istanze ospitate su blockscout.com concedono solo 10 richieste per finestra
        //   di ~45 minuti per IP (misurato sugli header x-ratelimit-*): sufficiente per un uso
        //   occasionale, lento con piu' wallet. Una ApiKey Blockscout gratuita (pagina "Reti e chiavi") fa
        //   passare il programma da solo alla PRO API, che ne concede 5 al secondo.
        // - BSC e' l'unica chain senza nessun explorer Etherscan-compatibile gratuito: NodeReal (vedi
        //   NodeRealDefi) e' l'alternativa gratuita, gia' verificata contro i wallet reali dell'utente
        //   (stessi hash trovati da Moralis, nessuno mancante). Fino al 15/09/2026 restava condizionato
        //   alla ApiKey Moralis (chi l'aveva gia' compilata restava su Moralis). Verificato quel giorno
        //   con una chiamata reale (sia a latestBlockNumber sia a getWalletHistory, con una chiave vera
        //   dell'utente, ben formata) che l'account risponde 401 "Your Moralis Free usage is paused" a
        //   prescindere dalla chiave: il piano gratuito non esiste piu' per nessuno, quindi tenere
        //   Moralis come default per chi ha gia' una chiave non evita piu' un'interruzione silenziosa,
        //   la garantisce. NodeReal e' quindi il default incondizionato di BSC, come per BASE/AVAX.
        // - BASE (uscita da Blockscout il 10/10/2026): la PRO API risponde 402 "Featured chain 8453 requires one
        //   of the following plans" anche con la chiave gratuita, l'istanza e' dietro la verifica Cloudflare,
        //   Etherscan e Routescan non la danno gratis. Si legge dai nodi pubblici (NodoPubblicoDefi).
        if (Rete.equalsIgnoreCase("BASE")) return NodoPubblicoDefi.PROVIDER;
        if (Rete.equalsIgnoreCase("AVAX")) return "BLOCKSCOUT";
        if (Rete.equalsIgnoreCase("BSC")) return NodeRealDefi.PROVIDER;
        if (Rete.equalsIgnoreCase("SOL")) return "HELIUS";
        if (Rete.equalsIgnoreCase("BTC")) return "BITCOIN";
        //Nessun explorer: nodo pubblico con la scansione per stati (Trans_XLayer)
        if (Rete.equalsIgnoreCase(Trans_XLayer.RETE)) return "NODO PUBBLICO";
        //Indexer pubblico di Nodely, senza chiave (Trans_Algorand)
        if (Rete.equalsIgnoreCase(Trans_Algorand.RETE)) return Trans_Algorand.PROVIDER;
        //Nodo pubblico di Ripple con la storia completa, senza chiave (Trans_XRPL)
        if (Rete.equalsIgnoreCase(Trans_XRPL.RETE)) return Trans_XRPL.PROVIDER;
        //TronGrid e TronScan senza chiave (Trans_Tron)
        if (Rete.equalsIgnoreCase(Trans_Tron.RETE)) return Trans_Tron.PROVIDER;
        //Celo (MiniPay e la sua carta): log di Tenderly su tutta la catena, senza chiavi (Trans_MiniPay)
        if (Rete.equalsIgnoreCase(Trans_MiniPay.RETE)) return Trans_MiniPay.PROVIDER;
        return "ETHERSCAN";
    }

    /**
     * Testo per l'utente quando l'explorer risponde con un errore HTTP durante lo scaricamento.
     *
     * <p>Caso a parte, verificato il 2026-10-09: senza ApiKey le istanze pubbliche Blockscout di ARB, BASE, POL e
     * Robinhood rispondono 403 con una pagina di verifica Cloudflare ({@code cf-mitigated: challenge}), e la PRO
     * API risponde {@code "Proceed with API key"}. Prima l'utente vedeva l'intera pagina HTML e l'invito a
     * riprovare piu' tardi, che non serve: senza chiave non funzionera' mai. Con una ApiKey Blockscout salvata
     * l'importazione passa dalla PRO API ({@link #DeFi_ProviderBlockscoutProUrl}).
     *
     * <p>Dal 10/10/2026 nemmeno quella basta per BASE e POL: la PRO API risponde 402 ("Featured chain ... requires
     * one of the following plans"), e il testo lo dice invece di invitare a riprovare.
     *
     * @param risposta corpo grezzo della risposta
     * @param dettaglio dettaglio gia' estratto dal JSON di errore, o il corpo grezzo
     * @param conChiave se la richiesta portava una ApiKey
     */
    static String DeFi_TestoErroreExplorer(int codice, String risposta, String dettaglio, String dominio, boolean conChiave) {
        String corpo = risposta == null ? "" : risposta.trim();
        boolean paginaWeb = corpo.startsWith("<");
        boolean chiedeChiave = corpo.toLowerCase().contains("api key");
        String host = dominio;
        try {
            host = java.net.URI.create(dominio).getHost();
        } catch (RuntimeException ex) {
            //dominio non valido come URI: si mostra com'e'
        }
        //Dal 10/10/2026 la PRO API risponde 402 "Featured chain 8453 requires one of the following plans: Builder,
        //Business, Pro" anche con una ApiKey gratuita valida: BASE e POL (137) sono passate ai soli piani a
        //pagamento. Riprovare o inserire una chiave gratuita non serve, e va detto.
        if (codice == 402 || corpo.toLowerCase().contains("requires one of the following plans")) {
            return "L'explorer " + host + " ha rifiutato la richiesta (HTTP " + codice + "): per questa rete "
                    + "Blockscout fornisce i dati solo con un piano a pagamento, la ApiKey gratuita non basta.\n"
                    + "Dettaglio del server: " + dettaglio;
        }
        if ((codice == 401 || codice == 403) && !conChiave && (paginaWeb || chiedeChiave)) {
            return "L'explorer " + host + " ha rifiutato la richiesta (HTTP " + codice + "): senza ApiKey non permette "
                    + "di scaricare i movimenti di questa rete.\n"
                    + "Inserire una ApiKey Blockscout in 'Opzioni' - 'Reti e chiavi' e ripetere l'importazione.";
        }
        //Un 5xx con una pagina web e' il server o il suo proxy in errore (502, 503, 504 di nginx), non una verifica anti-bot:
        //visto l'11/12/2026 su Etherscan con un 504 Gateway Time-out
        if (paginaWeb && codice >= 500) dettaglio = "(il server dell'explorer è in errore o non ha risposto in tempo)";
        else if (paginaWeb) dettaglio = "(l'explorer ha risposto con una pagina web invece che con i dati, "
                + "probabilmente una verifica anti-bot)";
        return "Errore HTTP " + codice + " durante l'importazione dei dati\n" + dettaglio
                + "\nRiprovare in un secondo momento, le API dell'Explorer non rispondono correttamente.";
    }

    /**
     * Provider effettivamente da usare per una chain: quello salvato
     * dall'utente in PROVIDERDEFI, o il default se non configurato.
     */
    public static String DeFi_ProviderEffettivo(String Rete) {
        String scelto = DeFi_ProviderScelto(Rete);
        return scelto != null ? scelto : DeFi_ProviderSenzaPreferenza(Rete, DeFi_ChiaveAssente());
    }

    /** Vero per l'opzione di una chiave non compilata. */
    static java.util.function.Predicate<String> DeFi_ChiaveAssente() {
        return chiave -> Funzioni.TrasformaNullinBlanc(DatabaseH2.Opzioni_Leggi(chiave)).isBlank();
    }

    /**
     * Le reti in cui l'utente ha scelto il servizio dalla pagina <i>Reti e chiavi</i>, separate da una virgola: la' ogni scelta e' voluta, anche se
     * e' uguale a quella automatica o a quella predefinita (Etherscan su HyperEVM, per chi ha un piano a pagamento). Una riga di
     * {@code PROVIDERDEFI} senza questo segno puo' averla scritta il vecchio <i>Salva</i> ({@link #DeFi_PreferenzaNonScelta}).
     */
    static final String OPZIONE_PROVIDER_SCELTI = "ProviderDefi_Scelti";

    private static Set<String> DeFi_RetiScelte() {
        Set<String> reti = new java.util.TreeSet<>();
        if (DatabaseH2.connection == null) return reti;
        for (String r : Funzioni.TrasformaNullinBlanc(DatabaseH2.Opzioni_Leggi(OPZIONE_PROVIDER_SCELTI)).split(",")) if (!r.isBlank()) reti.add(r.trim().toUpperCase());
        return reti;
    }

    /** @return il provider scelto dall'utente per una rete, {@code null} se lo decide il programma */
    static String DeFi_ProviderScelto(String Rete) {
        String[] pref = DatabaseH2.ProviderDefi_LeggiTutti().get(Rete);
        if (pref == null || pref[0] == null || pref[0].isBlank()) return null;
        return DeFi_RetiScelte().contains(Rete.toUpperCase()) || !DeFi_PreferenzaNonScelta(Rete, pref[0], pref[1], DeFi_ChiaveAssente()) ? pref[0] : null;
    }

    /**
     * Scrive la scelta dell'utente per una rete.
     *
     * @param Provider {@code null} per lasciar decidere il programma
     * @param UrlBlockscout l'indirizzo di un'istanza Blockscout sua, vuoto altrimenti: mai quello predefinito, che vincerebbe sulla
     *        chiave aggiunta dopo (B71)
     */
    static void DeFi_ScegliProvider(String Rete, String Provider, String UrlBlockscout) {
        Set<String> scelte = DeFi_RetiScelte();
        if (Provider == null) {
            scelte.remove(Rete.toUpperCase());
            DatabaseH2.ProviderDefi_Cancella(Rete);
        } else {
            scelte.add(Rete.toUpperCase());
            DatabaseH2.ProviderDefi_Scrivi(Rete, Provider, DeFi_UrlBlockscoutPredefinito(Rete, UrlBlockscout) ? "" : UrlBlockscout.trim());
        }
        DatabaseH2.Opzioni_Scrivi(OPZIONE_PROVIDER_SCELTI, String.join(",", scelte));
    }

    /** Un indirizzo vuoto o uguale a quello che il programma userebbe da solo: l'istanza pubblica, o la PRO API con la ApiKey. */
    static boolean DeFi_UrlBlockscoutPredefinito(String Rete, String url) {
        String u = url == null ? "" : url.trim(), chainIdPro = CHAIN_ID_BLOCKSCOUT_PRO.get(Rete.toUpperCase());
        return u.isEmpty() || u.equalsIgnoreCase(Funzioni.TrasformaNullinBlanc(DeFi_ProviderBlockscoutUrlIstanza(Rete)).trim())
                || (chainIdPro != null && u.equalsIgnoreCase("https://api.blockscout.com/v2/api?chain_id=" + chainIdPro));
    }

    /**
     * Una riga di {@code PROVIDERDEFI} che non e' una scelta dell'utente. Il <i>Salva</i> delle preferenze ha sempre scritto una
     * riga per ogni rete, col provider mostrato (il predefinito o quello automatico) e l'URL Blockscout predefinito: una riga cosi'
     * vincerebbe per sempre sulla scelta automatica di oggi, e chi non ha la chiave resterebbe su un explorer che senza chiave
     * non funziona invece di passare ai nodi (D3), o chi aggiunge la chiave resterebbe sui nodi (D5). Conta solo una riga con
     * un provider diverso da quei due, o con un URL Blockscout suo.
     *
     * @param chiaveAssente vero per l'opzione di una chiave non compilata (vedi {@link #DeFi_ProviderSenzaPreferenza})
     */
    static boolean DeFi_PreferenzaNonScelta(String Rete, String provider, String url, java.util.function.Predicate<String> chiaveAssente) {
        if (provider == null || provider.isBlank()) return true;
        //L'URL mostrato al Salva era quello predefinito: l'istanza pubblica, o la PRO API se c'era una ApiKey Blockscout
        if (!DeFi_UrlBlockscoutPredefinito(Rete, url)) return false;
        return provider.equalsIgnoreCase(DeFi_ProviderDefault(Rete))
                || provider.equalsIgnoreCase(DeFi_ProviderSenzaPreferenza(Rete, chiaveAssente));
    }

    /**
     * Reti con Etherscan come explorer predefinito che il piano gratuito di Etherscan V2 non copre, e senza un Blockscout gratuito:
     * HYPEREVM (chainlist del 10/12/2026). La chiave gratuita non basta, quindi si leggono i nodi pubblici anche con la chiave (D3).
     * Sempre: una riga ETHERSCAN salvata nelle preferenze e' uguale al provider predefinito, quindi non conta come scelta
     * ({@link #DeFi_PreferenzaNonScelta}), e non si distingue da quelle scritte dal vecchio Salva.
     */
    static final Set<String> ETHERSCAN_A_PAGAMENTO = Set.of("HYPEREVM");

    /**
     * Reti il cui explorer predefinito (provider BLOCKSCOUT) senza la sua chiave non si puo' usare, con l'opzione della chiave.
     * ROBINHOOD (misurato il 09/10/2026) e GNOSIS ({@code gnosis.blockscout.com} rimanda a {@code gnosisscan.io}, misurato
     * l'11/12/2026) rispondono ai programmi con la verifica Cloudflare, e con la ApiKey Blockscout gratuita la PRO API le da'
     * tutte e due. CRO legge {@code explorer-api.cronos.org}, che vuole la ApiKey Cronos.org: senza, l'importazione si ferma.
     * INK e OP senza chiave rispondono, ma lenti ({@link #BLOCKSCOUT_LENTO_SENZA_CHIAVE}): l'utente ha scelto i nodi anche li'.
     */
    static final Map<String, String> CHIAVE_EXPLORER_NECESSARIA = Map.of("GNOSIS", "ApiKey_Blockscout",
            "ROBINHOOD", "ApiKey_Blockscout", "CRO", "ApiKey_Cronos", "INK", "ApiKey_Blockscout", "OP", "ApiKey_Blockscout");

    /**
     * Reti il cui Blockscout senza chiave risponde, ma lento: 10 richieste ogni ~22 minuti, circa un wallet ogni 20 minuti
     * (misurato l'11/12/2026). Senza chiave si leggono i nodi, salvo il caso di {@link #DeFi_ExplorerPrimaDeiNodi}.
     */
    static final Set<String> BLOCKSCOUT_LENTO_SENZA_CHIAVE = Set.of("INK", "OP");

    /**
     * L'explorer da usare per una volta al posto dei nodi pubblici, {@code null} se valgono i nodi (decisione dell'utente
     * dell'11/12/2026). I nodi di OP partono da Bedrock e quelli di Arbitrum da Nitro ({@code bloccoIniziale}): per un wallet gia'
     * importato fino a un blocco precedente lascerebbero un tratto senza movimenti, e senza saldo iniziale perche' il wallet e'
     * gia' in archivio. Se l'explorer predefinito risponde anche senza chiave (il Blockscout di OP, lento ma con tutta la storia),
     * quel wallet si legge ancora da li': dopo e' oltre il blocco iniziale e torna ai nodi. Solo quando i nodi sono la scelta
     * automatica: chi li ha scelti avendo la chiave dell'explorer li tiene. Etherscan senza chiave non risponde: su Arbitrum
     * resta l'avviso del tratto mancante.
     *
     * @param ultimoBlocco l'ultimo blocco importato del wallet ("0" se mai importato: allora i nodi danno il saldo iniziale)
     * @param chiaveAssente vero per l'opzione di una chiave non compilata (vedi {@link #DeFi_ProviderSenzaPreferenza})
     */
    static String DeFi_ExplorerPrimaDeiNodi(String Rete, String Provider, String ultimoBlocco,
            java.util.function.Predicate<String> chiaveAssente) {
        if (!NodoPubblicoDefi.PROVIDER.equals(Provider) || !NodoPubblicoDefi.PROVIDER.equals(DeFi_ProviderSenzaPreferenza(Rete, chiaveAssente))) {
            return null;
        }
        NodoPubblicoDefi.Configurazione c = NodoPubblicoDefi.ConfigurazioneRete(Rete);
        long ultimo;
        try {
            ultimo = Long.parseLong(ultimoBlocco == null ? "" : ultimoBlocco.trim());
        } catch (NumberFormatException e) {
            return null;
        }
        if (c == null || ultimo < 1 || ultimo >= c.bloccoIniziale()) return null;
        String d = DeFi_ProviderDefault(Rete);
        return "BLOCKSCOUT".equals(d) && BLOCKSCOUT_LENTO_SENZA_CHIAVE.contains(Rete.toUpperCase()) ? d : null;
    }

    /**
     * Se il valore di una transazione va dal wallet al wallet stesso: allora non entra e non esce, e non diventa un movimento.
     * Contato come uscita si sommava a quella interna della stessa transazione (un Abstract Global Wallet che si manda l'ETH e lo
     * gira a un contratto, misurato l'11/12/2026), e l'ETH usciva due volte.
     */
    static boolean DeFi_ValoreASeStesso(String from, String to, String walletAddress) {
        return from != null && to != null && from.equalsIgnoreCase(walletAddress) && to.equalsIgnoreCase(walletAddress);
    }

    /** {@link #DeFi_ProviderSenzaPreferenza(String, java.util.function.Predicate)} con le sole chiavi Etherscan e Blockscout. */
    static String DeFi_ProviderSenzaPreferenza(String Rete, boolean chiaveEtherscanAssente) {
        return DeFi_ProviderSenzaPreferenza(Rete, chiaveEtherscanAssente, false);
    }

    /** {@link #DeFi_ProviderSenzaPreferenza(String, java.util.function.Predicate)} con le sole chiavi Etherscan e Blockscout. */
    static String DeFi_ProviderSenzaPreferenza(String Rete, boolean chiaveEtherscanAssente, boolean chiaveBlockscoutAssente) {
        return DeFi_ProviderSenzaPreferenza(Rete, chiave -> chiave.equals("ApiKey_Etherscan") ? chiaveEtherscanAssente
                : chiave.equals("ApiKey_Blockscout") && chiaveBlockscoutAssente);
    }

    /**
     * Provider di una chain senza preferenza salvata. Il default e' {@link #DeFi_ProviderDefault}, salvo una chain che
     * si legge anche dai nodi pubblici ({@link NodoPubblicoDefi#ReteSupportata}) e il cui explorer predefinito senza chiave
     * non si puo' usare: Etherscan senza ApiKey Etherscan (ETH, e le reti di {@code nodoPubblicoV2} in {@code Reti.json}), o
     * un explorer di {@link #CHIAVE_EXPLORER_NECESSARIA} senza la sua chiave. Allora si leggono i nodi, cosi' nessuno deve
     * crearsi un account per importare (decisione dell'utente del 10/12/2026). Chi ha la chiave resta sull'explorer.
     *
     * @param chiaveAssente vero per l'opzione di una chiave ({@code ApiKey_Etherscan}, {@code ApiKey_Blockscout},
     *        {@code ApiKey_Cronos}) non compilata
     */
    static String DeFi_ProviderSenzaPreferenza(String Rete, java.util.function.Predicate<String> chiaveAssente) {
        String d = DeFi_ProviderDefault(Rete);
        if (!NodoPubblicoDefi.ReteSupportata(Rete)) return d;
        if ("ETHERSCAN".equals(d) && (chiaveAssente.test("ApiKey_Etherscan") || ETHERSCAN_A_PAGAMENTO.contains(Rete.toUpperCase()))) {
            return NodoPubblicoDefi.PROVIDER;
        }
        String chiave = CHIAVE_EXPLORER_NECESSARIA.get(Rete.toUpperCase());
        if ("BLOCKSCOUT".equals(d) && chiave != null && chiaveAssente.test(chiave)) return NodoPubblicoDefi.PROVIDER;
        return d;
    }

    /**
     * Provider disponibili per una chain nella colonna "Provider Scelto" delle opzioni. SOL e BTC hanno un unico provider
     * fisso (informativo, non c'entra Blockscout). Una rete che si legge anche dai nodi pubblici
     * ({@link NodoPubblicoDefi#ReteSupportata}, da {@code Reti.json}) li ha in fondo all'elenco, se non ci sono gia'.
     */
    static String[] DeFi_ProviderDisponibili(String rete) {
        String[] base = DeFi_ProviderDisponibiliBase(rete);
        if (!NodoPubblicoDefi.ReteSupportata(rete) || java.util.Arrays.asList(base).contains(NodoPubblicoDefi.PROVIDER)) return base;
        String[] conNodi = java.util.Arrays.copyOf(base, base.length + 1);
        conNodi[base.length] = NodoPubblicoDefi.PROVIDER;
        return conNodi;
    }

    /** {@link #DeFi_ProviderDisponibili} senza i nodi pubblici delle reti aggiunte dalla configurazione. */
    private static String[] DeFi_ProviderDisponibiliBase(String rete) {
        if (rete.equalsIgnoreCase("SOL")) return new String[]{"HELIUS"};
        if (rete.equalsIgnoreCase("BTC")) return new String[]{"BITCOIN"};
        if (rete.equalsIgnoreCase(Trans_XLayer.RETE)) return new String[]{"NODO PUBBLICO"};
        if (rete.equalsIgnoreCase(Trans_Algorand.RETE)) return new String[]{Trans_Algorand.PROVIDER};
        if (rete.equalsIgnoreCase(Trans_XRPL.RETE)) return new String[]{Trans_XRPL.PROVIDER};
        if (rete.equalsIgnoreCase(Trans_Tron.RETE)) return new String[]{Trans_Tron.PROVIDER};
        if (rete.equalsIgnoreCase(Trans_MiniPay.RETE)) return new String[]{Trans_MiniPay.PROVIDER};
        //BSC è l'unica chain senza nessun explorer Etherscan-compatibile gratuito: NodeReal (richiede
        //una ApiKey NodeReal gratuita) è proposto per primo perché è l'alternativa gratuita ed è anche
        //il default effettivo (DeFi_ProviderDefault), incondizionato dal 15/09/2026 — Moralis non ha
        //più nessun piano gratuito e un account verificato risponde 401 anche con una chiave già
        //compilata, quindi non è più un default sicuro per nessuno. Resta comunque selezionabile a
        //mano in questa combo per chi ha un abbonamento Moralis a pagamento.
        if (rete.equalsIgnoreCase("BSC")) return new String[]{NodeRealDefi.PROVIDER, "BLOCKSCOUT", "MORALIS"};
        //BASE: dal 10/10/2026 Blockscout la da' solo a pagamento, il default sono i nodi pubblici (NodoPubblicoDefi)
        if (rete.equalsIgnoreCase("BASE")) return new String[]{NodoPubblicoDefi.PROVIDER, "BLOCKSCOUT", "MORALIS"};
        //ETH: senza ApiKey Etherscan il default sono i nodi pubblici, con la chiave resta Etherscan
        if (rete.equalsIgnoreCase("ETH")) return new String[]{"ETHERSCAN", NodoPubblicoDefi.PROVIDER, "BLOCKSCOUT"};
        if (rete.equalsIgnoreCase("AVAX")) return new String[]{"BLOCKSCOUT", "MORALIS"};
        if (rete.equalsIgnoreCase("CRO")) return new String[]{"BLOCKSCOUT", "CRONOSCAN"};
        //Ink non è mai stata su Etherscan (nemmeno a pagamento, a differenza di OP/GNOSIS): offrire
        //ETHERSCAN qui punterebbe a Mappa_ChainExplorer.get("INK")[0], lasciato vuoto apposta perché
        //non esiste nessun endpoint da preservare
        if (rete.equalsIgnoreCase("INK")) return new String[]{"BLOCKSCOUT"};
        if (rete.equalsIgnoreCase("ROBINHOOD")) return new String[]{"BLOCKSCOUT"}; //stesso caso di INK
        return new String[]{"ETHERSCAN", "BLOCKSCOUT"};
    }

    /**
     * URL Blockscout personalizzato salvato dall'utente per una chain, se presente. Un indirizzo predefinito non conta: il vecchio <i>Salva</i>
     * scriveva quello che la tabella mostrava, e da allora vinceva sulla chiave aggiunta o tolta dopo (B71).
     */
    public static String DeFi_ProviderUrlCustom(String Rete) {
        String[] pref = DatabaseH2.ProviderDefi_LeggiTutti().get(Rete);
        return pref == null || DeFi_UrlBlockscoutPredefinito(Rete, pref[1]) ? null : pref[1];
    }

    /**
     * Chain id delle sole chain verificate come supportate dalla Blockscout PRO API (13/09/2026):
     * interrogate con una chiave reale, AVAX/CRO/BERA rispondono {@code "Network not supported"} e
     * restano quindi sull'endpoint per-istanza. Tabella separata da {@code GOPLUS_CHAIN_ID} in
     * {@code Principale} — quella serve a uno scopo diverso (le chain che GoPlus dichiara di coprire)
     * e non contiene INK/ROBINHOOD.
     */
    private static final Map<String, String> CHAIN_ID_BLOCKSCOUT_PRO = Map.ofEntries(
            Map.entry("ETH", "1"),
            Map.entry("ARB", "42161"),
            Map.entry("BASE", "8453"),
            Map.entry("POL", "137"),
            Map.entry("GNOSIS", "100"),
            Map.entry("OP", "10"),
            Map.entry("INK", "57073"),
            Map.entry("ROBINHOOD", "4663")
    );

    /**
     * URL della Blockscout PRO API per una chain, se l'utente ha salvato una ApiKey Blockscout e la
     * chain è fra quelle verificate ({@link #CHAIN_ID_BLOCKSCOUT_PRO}). Dal 01/07/2026 le API
     * per-istanza sono dismesse: senza chiave concedono comunque 10 richieste per finestra (misurata
     * fino a 44 minuti), con la chiave la PRO API ne concede 5 al secondo, quasi 1800 volte tanto.
     * Dettagli e misure in {@code nocommit/Documentazione/Analisi_Provider_BSC.md}.
     * @return {@code null} se manca la chiave o la chain non è fra quelle verificate: il chiamante
     *         ricade allora sull'endpoint per-istanza
     */
    static String DeFi_ProviderBlockscoutProUrl(String Rete) {
        //Opzioni_Leggi non è null-safe se il database non è ancora aperto (succede nei test che non
        //passano da CreaoCollegaDatabase prima di questa chiamata): stessa guardia di
        //DatabaseH2.ProviderDefi_LeggiTutti.
        if (DatabaseH2.connection == null) return null;
        String apiKey = DatabaseH2.Opzioni_Leggi("ApiKey_Blockscout");
        if (apiKey == null || apiKey.isBlank()) return null;
        String chainId = CHAIN_ID_BLOCKSCOUT_PRO.get(Rete.toUpperCase());
        if (chainId == null) return null;
        return "https://api.blockscout.com/v2/api?chain_id=" + chainId;
    }

    /**
     * URL base dell'istanza Blockscout da usare per una chain: quello personalizzato salvato
     * dall'utente se presente, altrimenti la PRO API se c'è una ApiKey Blockscout e la chain è fra
     * quelle verificate ({@link #DeFi_ProviderBlockscoutProUrl}), altrimenti un endpoint pubblico
     * per-istanza verificato (ETH/ARB/BASE/POL/CRO/GNOSIS/OP/INK/ROBINHOOD su Blockscout, AVAX su
     * Routescan). Per le altre chain (es. BSC/BERA/MONAD)
     * ritorna null: l'utente deve compilare l'URL personalizzato nella tabella
     * "Reti e chiavi" prima di poter usare Blockscout su quella chain.
     */
    public static String DeFi_ProviderBlockscoutUrl(String Rete) {
        String custom = DeFi_ProviderUrlCustom(Rete);
        if (custom != null && !custom.isBlank()) return custom;
        String pro = DeFi_ProviderBlockscoutProUrl(Rete);
        if (pro != null) return pro;
        return DeFi_ProviderBlockscoutUrlIstanza(Rete);
    }

    /** L'endpoint pubblico per-istanza di {@link #DeFi_ProviderBlockscoutUrl}, senza URL personalizzato ne' PRO API. */
    static String DeFi_ProviderBlockscoutUrlIstanza(String Rete) {
        if (Rete.equalsIgnoreCase("ETH")) return "https://eth.blockscout.com/api";
        if (Rete.equalsIgnoreCase("ARB")) return "https://arbitrum.blockscout.com/api";
        if (Rete.equalsIgnoreCase("BASE")) return "https://base.blockscout.com/api";
        //AVAX non ha nessuna istanza Blockscout: la chain 43114 non e' nel registro ufficiale
        //chains.blockscout.com. L'endpoint Etherscan-compatibile e' quello di Routescan (lo stesso
        //motore che alimenta Snowtrace), che risponde senza chiave a tutte e cinque le azioni piu'
        //balance e rispetta startblock/sort. Non e' Blockscout: qui "BLOCKSCOUT" vuol dire
        //"explorer Etherscan-compatibile diverso da Etherscan", ed e' il motivo per cui questo
        //metodo resta il punto unico da cui passa l'URL. Vedi anche offsetEsplicito in
        //DeFi_RitornaTransazioniEtherscan: senza "offset" Routescan torna 25 record per richiesta.
        if (Rete.equalsIgnoreCase("AVAX")) return "https://api.routescan.io/v2/network/mainnet/evm/43114/etherscan/api";
        if (Rete.equalsIgnoreCase("POL")) return "https://polygon.blockscout.com/api";
        if (Rete.equalsIgnoreCase("CRO")) return "https://explorer-api.cronos.org/mainnet/api/v2";
        if (Rete.equalsIgnoreCase("GNOSIS")) return "https://gnosis.blockscout.com/api";
        if (Rete.equalsIgnoreCase("OP")) return "https://optimism.blockscout.com/api";
        if (Rete.equalsIgnoreCase("INK")) return "https://explorer.inkonchain.com/api";
        if (Rete.equalsIgnoreCase("ROBINHOOD")) return "https://robinhoodchain.blockscout.com/api";
        return null;
    }

    /**
     * Legge un campo di metadati opzionale dal JSON di una transazione restituito da un explorer,
     * trattando allo stesso modo i tre casi di campo non valorizzato: assente, JSON {@code null} e
     * stringa vuota.
     * <p>Blockscout/Etherscan restituiscono {@code null} su {@code tokenName}, {@code tokenSymbol},
     * {@code tokenDecimal} e {@code value} quando il contratto non implementa i corrispondenti metodi
     * ERC (tipico dei contratti di spam/airdrop): {@code getString()} su un {@code JSONObject.NULL}
     * solleva {@link org.json.JSONException}, che non essendo gestita fa abortire l'importazione
     * dell'intero wallet scartando anche le transazioni già scaricate correttamente.
     * @param transaction oggetto JSON della singola transazione
     * @param campo nome del campo da leggere
     * @return il valore del campo ripulito dagli spazi, oppure stringa vuota se non valorizzato
     */
    private static String DeFi_LeggiCampoOpzionale(JSONObject transaction, String campo) {
        if (transaction.isNull(campo)) return "";
        return transaction.optString(campo, "").trim();
    }

    /**
     * Ricava l'hash della transazione dal JSON restituito da un explorer per l'endpoint {@code txlistinternal}:
     * Etherscan valorizza il campo {@code hash}, Blockscout invece lo chiama {@code transactionHash} (e non
     * espone affatto {@code hash}), per cui la sola {@code getString("hash")} solleva
     * {@link org.json.JSONException} facendo abortire l'importazione dell'intero wallet.
     * <p>A differenza dei metadati letti con {@link #DeFi_LeggiCampoOpzionale}, l'hash <b>non</b> è un campo
     * opzionale: è la chiave con cui le transazioni vengono accorpate in {@code MappaTransazioniDefi}
     * ({@code indirizzo + "." + hash}), quindi restituire stringa vuota farebbe confluire movimenti scorrelati
     * sulla stessa {@link TransazioneDefi}. In assenza di entrambi i campi si restituisce stringa vuota perché
     * il chiamante possa scartare il singolo record, senza mai usarla come chiave.
     * @param transaction oggetto JSON della singola transazione
     * @return l'hash della transazione, oppure stringa vuota se l'explorer non lo ha valorizzato
     */
    private static String DeFi_RicavaHashTransazione(JSONObject transaction) {
        String hash = DeFi_LeggiCampoOpzionale(transaction, "hash");
        if (hash.isBlank()) hash = DeFi_LeggiCampoOpzionale(transaction, "transactionHash");
        return hash;
    }

    /** Indirizzo, chiave e strada dell'explorer di una rete per un provider: la regola dell'importazione DeFi. */
    record EndpointExplorer(String indirizzo, String apiKey, boolean cronoscanLegacy) {
    }

    /**
     * Indirizzo e chiave dell'explorer per una rete e un provider ({@link #DeFi_ProviderEffettivo}). Unica copia della regola: la usano
     * l'importazione ({@link #DeFi_RitornaTransazioni}) e la conversione degli NFT ({@link #DeFi_TrasferimentiNFT}).
     */
    static EndpointExplorer DeFi_EndpointExplorer(String Rete, String Provider) {
        //Cronoscan legacy solo se scelto: prima di dicembre 2026 lo era con ogni provider diverso da Blockscout, nodi compresi
        boolean usaCronoscanLegacy = Rete.equalsIgnoreCase("CRO") && !Provider.equals("BLOCKSCOUT")
                && !Provider.equals(NodoPubblicoDefi.PROVIDER);
        String apiKey;
        String Indirizzo = Principale.Mappa_ChainExplorer.get(Rete)[0];
        if (Provider.equals(NodoPubblicoDefi.PROVIDER)) {
            //Nodi pubblici: nessuna chiave, gli indirizzi stanno in Reti.json
            apiKey = "";
        } else if (Rete.equalsIgnoreCase("CRO")) {
            apiKey = DatabaseH2.Opzioni_Leggi("ApiKey_Cronos");
        } else if (Provider.equals("BLOCKSCOUT")) {
            apiKey = DatabaseH2.Opzioni_Leggi("ApiKey_Blockscout");
            Indirizzo = DeFi_ProviderBlockscoutUrl(Rete);
        } else if (Provider.equals(NodeRealDefi.PROVIDER)) {
            //NodeReal non ha un "dominio explorer": l'endpoint lo compone NodeRealDefi dalla rete
            //e dalla chiave, che sta in un segmento di percorso e non in un parametro
            apiKey = DatabaseH2.Opzioni_Leggi(NodeRealDefi.OPZIONE_APIKEY);
        } else {
            apiKey = DatabaseH2.Opzioni_Leggi("ApiKey_Etherscan");
        }
        return new EndpointExplorer(Indirizzo, apiKey, usaCronoscanLegacy);
    }

    /** Una lista dell'explorer ({@code txlist}, {@code tokentx}, {@code tokennfttx}, {@code token1155tx}, {@code txlistinternal}) dal provider giusto. */
    static Object[] DeFi_ScaricaLista(EndpointExplorer e, String Provider, String Rete, String walletAddress, String Tipo, String Blocco,
            Component ccc, Download progressb) {
        if (e.cronoscanLegacy()) return DeFi_RitornaTransazioniCronoscan(e.indirizzo(), walletAddress, Tipo, Blocco, e.apiKey(), ccc, progressb);
        if (Provider.equals(NodeRealDefi.PROVIDER)) return NodeRealDefi.Scarica(e.apiKey(), Rete, walletAddress, Tipo, Blocco, ccc, progressb);
        if (Provider.equals(NodoPubblicoDefi.PROVIDER)) return NodoPubblicoDefi.Scarica(Rete, walletAddress, Tipo, Blocco, ccc, progressb);
        return DeFi_RitornaTransazioniEtherscan(e.indirizzo(), walletAddress, Tipo, Blocco, e.apiKey(), ccc, progressb);
    }

    /** {@code true} se la rete con quel provider si legge da Moralis (BSC, Base, Avalanche fuori da Blockscout, NodeReal e nodi pubblici). */
    static boolean DeFi_UsaMoralis(String Rete, String Provider) {
        return (Rete.equalsIgnoreCase("BSC") || Rete.equalsIgnoreCase("BASE") || Rete.equalsIgnoreCase("AVAX"))
                && !Provider.equals("BLOCKSCOUT") && !Provider.equals(NodeRealDefi.PROVIDER)
                && !Provider.equals(NodoPubblicoDefi.PROVIDER);
    }

    /**
     * I trasferimenti NFT di un contratto per un wallet, riscaricati dall'explorer con la stessa strada dell'importazione: servono alla
     * conversione di un contratto da per contratto a per id ({@link Principale_ConversioneNFT}), per le righe importate senza l'id.
     * Nessuna riga viene scritta.
     *
     * @param daBlocco primo blocco da leggere (quello della riga più vecchia del contratto)
     * @return righe {@code {hash, tokenId, quantità con segno per il wallet}}, {@code null} se lo scaricamento non è riuscito
     */
    static List<String[]> DeFi_TrasferimentiNFT(String walletAddress, String Rete, String Contratto, long daBlocco, Component ccc, Download progressb) {
        String Provider = DeFi_ProviderEffettivo(Rete);
        //I nodi pubblici seguono in avanti gli stati dei token gia' noti: la storia dei trasferimenti NFT di un contratto non la danno
        //(provato il 02/12/2026 su Base: 3 minuti e nessun trasferimento). Al loro posto Blockscout, o Etherscan con la chiave
        boolean NodiSostituiti = Provider.equals(NodoPubblicoDefi.PROVIDER);
        if (NodiSostituiti) {
            String ChiaveEtherscan = DatabaseH2.Opzioni_Leggi("ApiKey_Etherscan");
            String Blockscout = DeFi_ProviderBlockscoutUrl(Rete);
            //Prima Blockscout: senza chiave e con tutta la storia. Etherscan con la chiave gratuita non copre tutte le reti (Base no)
            if (Blockscout != null && !Blockscout.isBlank()) Provider = "BLOCKSCOUT";
            else if (ChiaveEtherscan != null && !ChiaveEtherscan.isBlank()) Provider = "ETHERSCAN";
            else {
                LoggerGC.ScriviErrore("Numeri dei token NFT su " + Rete + ": con i nodi pubblici non si possono cercare, serve una ApiKey Etherscan o un'istanza Blockscout");
                return null;
            }
        }
        List<String[]> out = new ArrayList<>();
        String Blocco = String.valueOf(Math.max(0, daBlocco));
        //Moralis solo se e' la strada dell'importazione: al posto dei nodi pubblici si usa sempre l'explorer scelto qui sopra
        if (!NodiSostituiti && DeFi_UsaMoralis(Rete, Provider)) {
            Map<String, TransazioneDefi> mappa = DeFi_RitornaTransazioniMoralis(walletAddress, Rete, Blocco, ccc, progressb);
            if (mappa == null) return null;
            for (TransazioneDefi t : mappa.values()) {
                t.IdentificaTipoTransazione();
                for (Map<String, TransazioneDefi.ValoriToken> lato : List.of(t.RitornaMappaTokenEntrata(), t.RitornaMappaTokenUscita())) {
                    for (TransazioneDefi.ValoriToken v : lato.values()) {
                        if (v.TokenId != null && Contratto.equalsIgnoreCase(v.MonetaAddress)) out.add(new String[]{t.HashTransazione, v.TokenId, v.Qta});
                    }
                }
            }
            return out;
        }
        EndpointExplorer e = DeFi_EndpointExplorer(Rete, Provider);
        for (String Tipo : new String[]{"tokennfttx", "token1155tx"}) {
            Object[] Risposta = DeFi_ScaricaLista(e, Provider, Rete, walletAddress, Tipo, Blocco, ccc, progressb);
            if (Risposta == null) return null;
            JSONArray lista = (JSONArray) Risposta[1];
            if (lista == null) continue;
            for (int i = 0; i < lista.length(); i++) {
                JSONObject t = lista.getJSONObject(i);
                if (!Contratto.equalsIgnoreCase(DeFi_LeggiCampoOpzionale(t, "contractAddress"))) continue;
                String id = IdentitaNFT.TokenIdNormalizzato(DeFi_LeggiCampoOpzionale(t, "tokenID"));
                if (id == null) continue;
                String qta = "1";
                if (Tipo.equals("token1155tx")) {
                    qta = DeFi_LeggiCampoOpzionale(t, "tokenValue");
                    if (qta.isBlank()) qta = DeFi_LeggiCampoOpzionale(t, "value");
                    if (qta.isBlank()) continue;
                }
                String hash = DeFi_LeggiCampoOpzionale(t, "hash");
                String from = DeFi_LeggiCampoOpzionale(t, "from");
                String to = DeFi_LeggiCampoOpzionale(t, "to");
                //Un trasferimento al proprio indirizzo e' un'uscita e un'entrata
                if (walletAddress.equalsIgnoreCase(from)) out.add(new String[]{hash, id, "-" + qta});
                if (walletAddress.equalsIgnoreCase(to)) out.add(new String[]{hash, id, qta});
            }
        }
        return out;
    }

    /**
     * Ricava il simbolo di un token dai metadati dell'explorer applicando i fallback previsti quando il
     * contratto non espone {@code symbol()}: prima il {@code tokenID} (che per NFT/ERC1155 identifica il
     * singolo pezzo), poi l'indirizzo del contratto, che l'explorer valorizza sempre. Garantisce così un
     * simbolo mai vuoto, necessario perché a valle {@link TransazioneDefi#InserisciMonete} lo usa come
     * nome della moneta per la ricerca del prezzo.
     * <p><b>Non</b> va concatenato qui l'indirizzo del contratto per disambiguare token omonimi: ci pensa
     * già {@link TransazioneDefi.ValoriToken#RitornaIDToken()}, che per gli NFT produce la forma storica
     * {@code simbolo (indirizzo)}. Aggiungerlo anche qui lo duplicherebbe, generando nomi moneta diversi
     * da quelli dei movimenti già importati e impedendo così il riporto dei costi di carico nel LIFO.
     * @param transaction oggetto JSON della singola transazione
     * @param tokenAddress indirizzo del contratto, usato come fallback finale
     * @return il simbolo del token, mai vuoto
     */
    private static String DeFi_RicavaSimboloToken(JSONObject transaction, String tokenAddress) {
        String simbolo = DeFi_LeggiCampoOpzionale(transaction, "tokenSymbol");
        if (simbolo.isBlank()) simbolo = DeFi_LeggiCampoOpzionale(transaction, "tokenID");
        if (simbolo.isBlank()) simbolo = tokenAddress;
        return simbolo;
    }

    /**
     * Ultimo blocco da leggere, {@code 0} = fino all'ultimo della catena (il caso di sempre). Lo imposta solo
     * l'importazione di una transazione singola ({@link ImportaTransazioneSingola}), che legge il solo blocco della
     * transazione, e lo rimette a {@code 0} in un {@code finally}. È un tetto di velocità, non di correttezza:
     * i downloader che non lo leggono (Tron, Solana, Bitcoin, Cronos) scaricano fino all'ultimo blocco e
     * il filtro per hash tiene comunque la sola transazione chiesta.
     */
    static volatile long DeFi_BloccoFinale = 0;

    /**
     * I wallet ({@code indirizzo (RETE)}, come nel campo {@code [3]}) che l'ultima {@link #DeFi_RitornaTransazioni} ha letto <b>fino in fondo</b>.
     * Un ramo nuovo aggiunge il suo solo quando sa di aver letto tutto: serve a {@link ScarichiWallet}, e chi manca resta com'era.
     */
    static final Set<String> DeFi_WalletLetti = java.util.Collections.synchronizedSet(new java.util.LinkedHashSet<>());

    /** Un explorer ha risposto con dati che dichiara parziali: si importano, ma la lettura non è arrivata in fondo. */
    private static volatile boolean DeFi_DatiParziali = false;

    /** {@code false} se l'ultima lettura da Moralis si è fermata per un errore, un'interruzione o il tetto di pagine. */
    private static volatile boolean DeFi_MoralisCompleto = false;

    /** {@code min(ultimo, DeFi_BloccoFinale)} quando il tetto è impostato. */
    static long DeFi_LimitaBlocco(long ultimo) {
        long tetto = DeFi_BloccoFinale;
        return tetto > 0 && tetto < ultimo ? tetto : ultimo;
    }

    /**
     * Testo dell'avviso per un wallet di una rete chiusa ({@link Reti#Chiusa}): dice l'effetto, una frase per riga.
     */
    static String Testo_ReteChiusa(String Rete, String ChiusaIl) {
        Reti.Rete r = Reti.Get(Rete);
        String nome = r != null ? r.nome() : Rete;
        String data = ChiusaIl;
        try {
            data = java.time.LocalDate.parse(ChiusaIl).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        } catch (java.time.format.DateTimeParseException e) {
            //data gia' validata da Reti.Interpreta: qui non succede
        }
        return "La rete " + nome + " è stata chiusa il " + data + ".\n"
                + "I suoi wallet non si importano più.\n"
                + "I movimenti già in archivio restano.";
    }

    /**
     * Scarica le transazioni DeFi per una lista di wallet (ciascuno nel formato {@code indirizzo;blocco;rete}),
     * instradando ogni wallet verso il provider più adatto in base alla rete: Helius per Solana (via
     * {@link Trans_Solana#fetchAndParseTransactions}), Moralis per BSC/Base/Avalanche quando non gestite da
     * Blockscout (via {@link #DeFi_RitornaTransazioniMoralis}), altrimenti gli explorer compatibili
     * Etherscan/Blockscout (via {@link #DeFi_RitornaTransazioniEtherscan}/{@link #DeFi_RitornaTransazioniCronoscan}).
     * @param Portafogli lista di wallet da analizzare, ciascuno nel formato {@code indirizzo;ultimoBlocco;rete}
     * @param ccc componente parent per eventuali dialog
     * @param progressb finestra di progresso su cui riportare l'avanzamento
     * @return mappa chiave (indirizzo+hash) → {@link TransazioneDefi} con tutte le transazioni scaricate per tutti i wallet
     */
    public static Map<String, TransazioneDefi> DeFi_RitornaTransazioni(List<String> Portafogli, Component ccc, Download progressb) {
        //Portafigli contiene la lista dei portafogli da analizzare e comprende indirizzo,ultimoblocco e rete
        //la mappa seguente va popolata per ogni chain explorer che viene implementato a programma 

        //List<String> Portafogli2 = new ArrayList<>();
        progressb.setDefaultCloseOperation(0);
        progressb.Titolo("Importazione dati da explorer");
//  progressb.RipristinaStdout();
        AzzeraContatori();
        DeFi_WalletLetti.clear();
        Map<String, TransazioneDefi> MappaTransazioniDefi = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        //Un avviso di ApiKey mancante/non valida va mostrato una sola volta per provider, non una volta
        //per ogni wallet di quel provider nella lista (altrimenti piu' wallet BSC senza chiave aprono
        //piu' finestre modali identiche di seguito)
        Set<String> AvvisiApiKeyMostrati = new HashSet<>();
        //Le reti chiuse (Reti.json, "chiusa") restano per i prezzi e per i movimenti in archivio, ma i loro wallet non si
        //importano piu': l'avviso una volta per rete, il wallet saltato senza toccare il suo ultimo blocco
        Set<String> AvvisiReteChiusa = new HashSet<>();
        int avaTot=0;
        //I TradingSafe ether.fi (su Ethereum) si importano insieme al loro Safe: quelli gia' scoperti si aggiungono qui,
        //uno scoperto durante il giro si accoda a quelli ancora da fare
        List<String> ElencoWallet = new ArrayList<>(Portafogli);
        ElencoWallet.addAll(Trans_EtherFi.VociTradingSafe(ElencoWallet, MappaCryptoWallet));
        for (int indiceWallet = 0; indiceWallet < ElencoWallet.size(); indiceWallet++) {
            String wallets = ElencoWallet.get(indiceWallet);
            avaTot++;
            int ava = 0;
            
            String walletAddress = wallets.split(";")[0];
            String Blocco = wallets.split(";")[1];
            String Rete = wallets.split(";")[2];
            String ChiusaIl = Reti.Chiusa(Rete);
            if (ChiusaIl != null) {
                LoggerGC.logInfo("Importazione: " + walletAddress + " saltato, la rete " + Rete + " e' chiusa dal " + ChiusaIl);
                if (ccc != null && AvvisiReteChiusa.add(Rete.toUpperCase())) {
                    Dialoghi.showConfirmDialog(ccc, Testo_ReteChiusa(Rete, ChiusaIl), "Rete chiusa",
                            JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE, null);
                }
                continue;
            }
            String Provider = DeFi_ProviderEffettivo(Rete);
            //Il TradingSafe ether.fi e' un contratto: solo i nodi pubblici sanno leggerlo dai log (NodoPubblicoDefi.EseguiPerLog),
            //anche se c'e' una chiave Etherscan che per un altro wallet Ethereum avrebbe la precedenza
            if (Rete.equalsIgnoreCase(Trans_EtherFi.RETE_TRADING_SAFE) && Trans_EtherFi.isTradingSafeRegistrato(walletAddress)) {
                Provider = NodoPubblicoDefi.PROVIDER;
            }
            //OP dai nodi parte da Bedrock: un wallet gia' importato fino a prima si legge ancora una volta dall'explorer, che
            //senza chiave e' lento ma ha tutta la storia (decisione dell'utente dell'11/12/2026)
            String PrimaDeiNodi = DeFi_ExplorerPrimaDeiNodi(Rete, Provider, Blocco,
                    chiave -> Funzioni.TrasformaNullinBlanc(DatabaseH2.Opzioni_Leggi(chiave)).isBlank());
            if (PrimaDeiNodi != null) {
                LoggerGC.logInfo("Importazione: " + walletAddress + " su " + Rete + " fermo al blocco " + Blocco
                        + ", prima del primo blocco dei nodi pubblici: questa volta da " + PrimaDeiNodi);
                Provider = PrimaDeiNodi;
            }
            //System.out.println(Rete);
            //Se trovo delle reti non supportate da etherscan le aggiungo ad un'altra lista e le passo alla funzione successiva
            progressb.Titolo(avaTot+" di "+ElencoWallet.size()+" Importazione di " + walletAddress + "da explorer");
            //In caso di SOL devo passargli l'ultimo blocco disponibile, non il blocco+1
            if (!Rete.equalsIgnoreCase("SOL")) Blocco = String.valueOf(Integer.parseInt(Blocco) + 1);            
            //ether.fi Cash su Optimism: dai log dei contratti del protocollo, mai dall'explorer, anche quando i nodi non
            //rispondono (Trans_EtherFi): la strada generica scriverebbe righe sbagliate e sposterebbe avanti l'ultimo blocco
            Trans_EtherFi.Strada stradaEtherFi = Rete.equalsIgnoreCase(Trans_EtherFi.RETE) ? Trans_EtherFi.Strada(walletAddress) : null;
            if (stradaEtherFi == Trans_EtherFi.Strada.NON_VERIFICABILE) {
                LoggerGC.ScriviErrore("ether.fi " + walletAddress + ": riconoscimento non riuscito, wallet saltato");
                if (ccc != null) Dialoghi.showConfirmDialog(ccc,
                        "Non è stato possibile verificare se il wallet " + walletAddress + " su Optimism è un conto ether.fi Cash "
                        + "(nodi di Optimism non raggiungibili). Per non importare movimenti sbagliati non si importa nulla.\n"
                        + "Riprovare più tardi.", "ether.fi", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null);
            }
            else if (stradaEtherFi == Trans_EtherFi.Strada.ETHERFI || stradaEtherFi == Trans_EtherFi.Strada.ETHERFI_NUOVO) {
                boolean nuovoEtherFi = stradaEtherFi == Trans_EtherFi.Strada.ETHERFI_NUOVO;
                if (Trans_EtherFi.isPrimaImportazione(walletAddress)) {
                    //Movimenti scritti prima dalla strada generica: per questo tipo di conto sono quelli sbagliati
                    List<String> precedenti = Trans_EtherFi.MovimentiPrecedenti(MappaCryptoWallet, walletAddress);
                    if (ccc != null && !precedenti.isEmpty()) {
                        int scelta = Dialoghi.showConfirmDialog(ccc, (nuovoEtherFi ? Trans_EtherFi.TestoRiconosciuto(walletAddress) + "\n\n" : "")
                                + "In archivio ci sono " + precedenti.size() + " movimenti di questo wallet importati prima con la lettura "
                                + "generica, che per un conto ether.fi è incompleta (ricariche e scambi mancanti, spese con la carta "
                                + "assenti). Toglierli e reimportare tutto dagli eventi ether.fi?\n"
                                + "Rispondendo No restano, e si importa solo ciò che è successo dopo l'ultimo di loro.",
                                "ether.fi", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE, null);
                        if (scelta == JOptionPane.YES_OPTION) Funzioni.RimuoviMovimenti(precedenti);
                    } else if (ccc != null && nuovoEtherFi) {
                        Dialoghi.showConfirmDialog(ccc, Trans_EtherFi.TestoRiconosciuto(walletAddress), "ether.fi",
                                JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE, null);
                    }
                }
                progressb.setIndeterminate(true);
                progressb.SetLabel("Scaricamento di " + walletAddress + " (ether.fi Cash) in corso...");
                //Il blocco di partenza dall'archivio, non dalla tabella dei wallet: dopo la rimozione qui sopra e' cambiato
                long daBlocco = Trans_EtherFi.UltimoBloccoImportato(MappaCryptoWallet, walletAddress) + 1;
                Trans_EtherFi.Esito esito = Trans_EtherFi.Scarica(walletAddress, daBlocco, progressb::FineThread,
                        DocumentoFonteCorrente, progressb::SetMessaggioAvanzamento);
                progressb.setIndeterminate(false);
                for (String avviso : esito.avvisi()) {
                    LoggerGC.ScriviErrore("ether.fi " + walletAddress + ": " + avviso);
                }
                if (!esito.completo()) {
                    //Come gli altri importatori nativi: meglio niente che una parte
                    if (ccc != null && !progressb.FineThread()) Dialoghi.showConfirmDialog(ccc,
                            "Scaricamento del conto ether.fi " + walletAddress + " non completato, nessun movimento importato.\n"
                            + String.join("\n", esito.avvisi()), "ether.fi", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null);
                } else {
                    MappaTransazioniDefi.putAll(Trans_EtherFi.ComeTransazioniDefi(walletAddress, esito.transazioni()));
                    DeFi_WalletLetti.add(walletAddress + " (" + Rete + ")");
                    Trans_EtherFi.SegnaImportato(walletAddress);
                    //Il secondo conto di ether.fi (TradingSafe, Ethereum) dove arrivano gli swap verso un'altra catena: senza il suo
                    //wallet la gamba in arrivo non esiste. Si scopre dagli swap e dalle uscite del Safe, e si importa in questo stesso giro
                    List<String> tradingSafeNuovi = Trans_EtherFi.ScopriTradingSafe(walletAddress,
                            Trans_EtherFi.CandidatiTradingSafe(MappaCryptoWallet, walletAddress, esito.transazioni()), progressb::FineThread);
                    for (String ts : tradingSafeNuovi) {
                        ElencoWallet.add(Trans_EtherFi.VoceTradingSafe(ts, MappaCryptoWallet));
                        //Nessun avviso all'utente (13/11): il TradingSafe si importa da solo insieme al Safe, non c'e' niente da decidere
                        LoggerGC.logInfo("ether.fi: scoperto il TradingSafe " + ts + " del conto " + walletAddress + ", importato insieme al Safe");
                    }
                    if (ccc != null && !esito.avvisi().isEmpty()) Dialoghi.showConfirmDialog(ccc,
                            "Conto ether.fi " + walletAddress + ":\n" + String.join("\n", esito.avvisi())
                            + "\nI movimenti vengono importati comunque.",
                            "ether.fi", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null);
                }
            }
            //X Layer prima dei controlli sulle ApiKey: si legge dal nodo pubblico, senza chiavi (Trans_XLayer)
            else if (Rete.equalsIgnoreCase(Trans_XLayer.RETE)) {
                progressb.setIndeterminate(true);
                progressb.SetLabel("Scansione di " + walletAddress + " (" + Rete + ") in corso...");
                Trans_XLayer.Esito esito = Trans_XLayer.Scarica(walletAddress, Long.parseLong(Blocco),
                        OKX_WalletCarta.RpcXLayer(), progressb::FineThread, DocumentoFonteCorrente,
                        progressb::SetMessaggioAvanzamento);
                progressb.setIndeterminate(false);
                for (String avviso : esito.avvisi()) {
                    LoggerGC.ScriviErrore("X Layer " + walletAddress + ": " + avviso);
                }
                if (!esito.completo()) {
                    //Meglio niente che una parte: il blocco di partenza della prossima importazione e' l'ultimo
                    //movimento scritto, e i movimenti non letti resterebbero indietro per sempre
                    if (ccc != null && !progressb.FineThread()) Dialoghi.showConfirmDialog(ccc,
                            "Scansione del wallet " + walletAddress + " su X Layer non completata, nessun movimento importato.\n"
                            + String.join("\n", esito.avvisi()), "X Layer", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null);
                } else {
                    MappaTransazioniDefi.putAll(Trans_XLayer.ComeTransazioniDefi(walletAddress, esito.transazioni()));
                    DeFi_WalletLetti.add(walletAddress + " (" + Rete + ")");
                    if (ccc != null && !esito.avvisi().isEmpty()) Dialoghi.showConfirmDialog(ccc,
                            "Wallet " + walletAddress + " su X Layer:\n" + String.join("\n", esito.avvisi()),
                            "X Layer", JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE, null);
                }
            }
            //Algorand prima dei controlli sulle ApiKey: indexer pubblico, senza chiavi (Trans_Algorand)
            else if (Rete.equalsIgnoreCase(Trans_Algorand.RETE)) {
                progressb.setIndeterminate(true);
                progressb.SetLabel("Scaricamento di " + walletAddress + " (" + Rete + ") in corso...");
                Trans_Algorand.Esito esito = Trans_Algorand.Scarica(walletAddress, Long.parseLong(Blocco),
                        progressb::FineThread, DocumentoFonteCorrente, progressb::SetMessaggioAvanzamento);
                progressb.setIndeterminate(false);
                for (String avviso : esito.avvisi()) {
                    LoggerGC.ScriviErrore("Algorand " + walletAddress + ": " + avviso);
                }
                if (!esito.completo()) {
                    //Come X Layer: meglio niente che una parte, la prossima importazione riparte dall'ultimo round scritto
                    if (ccc != null && !progressb.FineThread()) Dialoghi.showConfirmDialog(ccc,
                            "Scaricamento del wallet " + walletAddress + " su Algorand non completato, nessun movimento importato.\n"
                            + String.join("\n", esito.avvisi()), "Algorand", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null);
                } else {
                    MappaTransazioniDefi.putAll(Trans_Algorand.ComeTransazioniDefi(walletAddress, esito));
                    DeFi_WalletLetti.add(walletAddress + " (" + Rete + ")");
                    //Gli avvisi di un'importazione completa sono saldi che non tornano (Trans_Algorand.VerificaSaldi)
                    if (ccc != null && !esito.avvisi().isEmpty()) Dialoghi.showConfirmDialog(ccc,
                            "Wallet " + walletAddress + " su Algorand: la somma dei movimenti scaricati non coincide con il saldo"
                            + " sulla blockchain.\n" + String.join("\n", esito.avvisi())
                            + "\nI movimenti vengono importati comunque, le differenze vanno controllate a mano.",
                            "Algorand", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null);
                }
            }
            //Celo: log di Tenderly, senza chiavi. Il wallet MiniPay porta con se' la Safe della sua carta (Trans_MiniPay)
            else if (Rete.equalsIgnoreCase(Trans_MiniPay.RETE)) {
                progressb.setIndeterminate(true);
                progressb.SetLabel("Scaricamento di " + walletAddress + " (" + Rete + ") in corso...");
                Trans_MiniPay.Esito esito = Trans_MiniPay.Scarica(walletAddress,
                        w -> Trans_MiniPay.UltimoBloccoImportato(MappaCryptoWallet, w),
                        progressb::FineThread, DocumentoFonteCorrente, progressb::SetMessaggioAvanzamento);
                progressb.setIndeterminate(false);
                for (String avviso : esito.avvisi()) {
                    LoggerGC.ScriviErrore("Celo " + walletAddress + ": " + avviso);
                }
                if (!esito.completo()) {
                    //Come gli altri importatori nativi: meglio niente che una parte
                    if (ccc != null && !progressb.FineThread()) Dialoghi.showConfirmDialog(ccc,
                            "Scaricamento del wallet " + walletAddress + " su Celo non completato, nessun movimento importato.\n"
                            + String.join("\n", esito.avvisi()), "Celo", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null);
                } else {
                    if (ccc != null && esito.safeNuova()) Dialoghi.showConfirmDialog(ccc,
                            Trans_MiniPay.TestoRiconosciuto(walletAddress, esito.safe()), "MiniPay",
                            JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE, null);
                    MappaTransazioniDefi.putAll(Trans_MiniPay.ComeTransazioniDefi(esito.transazioni()));
                    DeFi_WalletLetti.add(walletAddress + " (" + Rete + ")");
                    //La Safe della carta si legge insieme al wallet
                    if (esito.safe() != null && !esito.safe().isBlank()) DeFi_WalletLetti.add(esito.safe() + " (" + Rete + ")");
                    if (ccc != null && !esito.avvisi().isEmpty()) Dialoghi.showConfirmDialog(ccc,
                            "Wallet " + walletAddress + " su Celo:\n" + String.join("\n", esito.avvisi())
                            + "\nI movimenti vengono importati comunque.",
                            "Celo", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null);
                }
            }
            //Tron: TronGrid e TronScan, senza chiavi (Trans_Tron)
            else if (Rete.equalsIgnoreCase(Trans_Tron.RETE)) {
                progressb.setIndeterminate(true);
                progressb.SetLabel("Scaricamento di " + walletAddress + " (" + Rete + ") in corso...");
                Trans_Tron.Esito esito = Trans_Tron.Scarica(walletAddress, Long.parseLong(Blocco),
                        progressb::FineThread, DocumentoFonteCorrente, progressb::SetMessaggioAvanzamento);
                progressb.setIndeterminate(false);
                for (String avviso : esito.avvisi()) {
                    LoggerGC.ScriviErrore("Tron " + walletAddress + ": " + avviso);
                }
                if (!esito.completo()) {
                    if (ccc != null && !progressb.FineThread()) Dialoghi.showConfirmDialog(ccc,
                            "Scaricamento del wallet " + walletAddress + " su Tron non completato, nessun movimento importato.\n"
                            + String.join("\n", esito.avvisi()), "Tron", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null);
                } else {
                    MappaTransazioniDefi.putAll(Trans_Tron.ComeTransazioniDefi(walletAddress, esito));
                    DeFi_WalletLetti.add(walletAddress + " (" + Rete + ")");
                    if (ccc != null && !esito.avvisi().isEmpty()) Dialoghi.showConfirmDialog(ccc,
                            "Wallet " + walletAddress + " su Tron:\n" + String.join("\n", esito.avvisi())
                            + "\nI movimenti vengono importati comunque.",
                            "Tron", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null);
                }
            }
            //XRP Ledger: nodo pubblico con la storia completa, senza chiavi (Trans_XRPL)
            else if (Rete.equalsIgnoreCase(Trans_XRPL.RETE)) {
                progressb.setIndeterminate(true);
                progressb.SetLabel("Scaricamento di " + walletAddress + " (" + Rete + ") in corso...");
                Trans_XRPL.Esito esito = Trans_XRPL.Scarica(walletAddress, Long.parseLong(Blocco),
                        progressb::FineThread, DocumentoFonteCorrente, progressb::SetMessaggioAvanzamento);
                progressb.setIndeterminate(false);
                for (String avviso : esito.avvisi()) {
                    LoggerGC.ScriviErrore("XRP Ledger " + walletAddress + ": " + avviso);
                }
                if (!esito.completo()) {
                    if (ccc != null && !progressb.FineThread()) Dialoghi.showConfirmDialog(ccc,
                            "Scaricamento del wallet " + walletAddress + " su XRP Ledger non completato, nessun movimento importato.\n"
                            + String.join("\n", esito.avvisi()), "XRP Ledger", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null);
                } else {
                    MappaTransazioniDefi.putAll(Trans_XRPL.ComeTransazioniDefi(walletAddress, esito));
                    DeFi_WalletLetti.add(walletAddress + " (" + Rete + ")");
                    if (ccc != null && !esito.avvisi().isEmpty()) Dialoghi.showConfirmDialog(ccc,
                            "Wallet " + walletAddress + " su XRP Ledger:\n" + String.join("\n", esito.avvisi())
                            + "\nI movimenti vengono importati comunque.",
                            "XRP Ledger", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null);
                }
            }
            else if (Rete.equalsIgnoreCase("SOL")) {

                try {
                    if (Trans_Solana.isApiKeyValida(DatabaseH2.Opzioni_Leggi("ApiKey_Helius"))) {
                        int BloccoSol = Integer.parseInt(Blocco);
                        progressb.setIndeterminate(true);
                        Map<String, TransazioneDefi> MappaTransazioniDefiSol = Trans_Solana.fetchAndParseTransactions(walletAddress, BloccoSol);
                        progressb.setIndeterminate(false);
                        if (MappaTransazioniDefiSol != null) {
                            for (TransazioneDefi T : MappaTransazioniDefiSol.values()) {
                                MappaTransazioniDefi.put(walletAddress + "." + T.HashTransazione, T);
                            }
                        }
                        if (Trans_Solana.LetturaCompleta) DeFi_WalletLetti.add(walletAddress + " (" + Rete + ")");
                    } else {
                        System.out.println("Non possono essere scaricate le transazioni del Wallet Solana " + walletAddress + " per mancaza di ApiKey");
                        System.out.println("Andare nella sezione 'Opzioni' - 'Reti e chiavi' per inserire l'apiKey relativa ad Helius");
                        TimeUnit.SECONDS.sleep(5);
                    }
                } catch (InterruptedException ex) {
                    LoggerGC.ScriviErrore(ex);
                }

            } 
            else if (DeFi_UsaMoralis(Rete, Provider)) {

                    //Se ho dei portafogli non gestiti da etherscan li passo alla funzione che si occupa di cercare i dati su Moralis
            String moralisApiKey = DatabaseH2.Opzioni_Leggi("ApiKey_Moralis");
            if (moralisApiKey == null || moralisApiKey.isBlank()) {
                //Chiave non inserita: distinto dal caso sotto (chiave inserita ma la verifica e' fallita),
                //altrimenti l'utente legge lo stesso messaggio "manca la ApiKey" anche quando l'ha già
                //compilata (bug segnalato 2026-09-15)
                if (AvvisiApiKeyMostrati.add("MORALIS_MANCANTE")) {
                    String msg = "Non è stata inserita una ApiKey Moralis, necessaria per scaricare " + Rete + ".\n"
                            + "Andare in 'Opzioni' - 'Reti e chiavi' per inserirla.";
                    LoggerGC.ScriviErrore(msg);
                    if (ccc != null) Dialoghi.showConfirmDialog(ccc, msg, "ApiKey Moralis mancante",
                            JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null);
                }
            }
            else if (Funzioni.isApiKeyValidaMoralis(moralisApiKey)) {
                //A questo punto aggiungo alla mappa anche i wallet presi da moralis
                Map<String, TransazioneDefi> MappaTransazioniDefi2 = DeFi_RitornaTransazioniMoralis(walletAddress,Rete,Blocco,ccc,progressb);
                progressb.setIndeterminate(false);
                if (MappaTransazioniDefi2!=null){
                    for (String k : MappaTransazioniDefi2.keySet()) {
                        MappaTransazioniDefi.put(k, MappaTransazioniDefi2.get(k));
                    }
                    if (DeFi_MoralisCompleto) DeFi_WalletLetti.add(walletAddress + " (" + Rete + ")");
                }
            }
            else {
                //Chiave presente ma la richiesta di verifica (contro la chain Ethereum, indipendente da
                //quella che si vuole scaricare) non ha risposto 200: puo' essere una chiave scaduta/errata,
                //ma anche un piano che non copre Ethereum o un errore temporaneo, quindi il messaggio non
                //deve suggerire "manca la chiave" quando la chiave c'e'
                if (AvvisiApiKeyMostrati.add("MORALIS_NON_VALIDA")) {
                    String msg = "La ApiKey Moralis inserita non ha superato la verifica (richiesta di controllo su Ethereum non riuscita).\n"
                            + "Il wallet " + walletAddress + " (" + Rete + ") non può essere scaricato da Moralis.\n"
                            + "Controllare che la chiave sia corretta e attiva, o riprovare più tardi (dettaglio nel log).";
                    LoggerGC.ScriviErrore(msg);
                    if (ccc != null) Dialoghi.showConfirmDialog(ccc, msg, "Verifica ApiKey Moralis non riuscita",
                            JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null);
                }
            }
        

            }

            else if (Rete.equalsIgnoreCase("BTC")) {
                try {
                    String uniSatApiKey = Funzioni.TrasformaNullinBlanc(
                            DatabaseH2.Opzioni_Leggi("ApiKey_UniSat"));
                    Map<String, TransazioneDefi> btcResult;
                    if (!uniSatApiKey.isBlank()) {
                        btcResult = Trans_Bitcoin.fetchAndParseTransactionsWithUniSat(
                                walletAddress, Integer.parseInt(Blocco), uniSatApiKey, ccc, progressb);
                    } else {
                        btcResult = Trans_Bitcoin.fetchAndParseTransactions(
                                walletAddress, Integer.parseInt(Blocco), ccc, progressb);
                    }
                    if (btcResult != null) {
                        MappaTransazioniDefi.putAll(btcResult);
                    }
                    if (Trans_Bitcoin.LetturaCompleta) DeFi_WalletLetti.add(walletAddress + " (" + Rete + ")");
                } catch (InterruptedException ex) {
                    LoggerGC.ScriviErrore(ex);
                }
            }

            //Qui da sostituire con cronoscan
            else if (Rete.equalsIgnoreCase("CRO") && !Provider.equals(NodoPubblicoDefi.PROVIDER)
                    && !Funzioni.isApiKeyValidaCronos(DatabaseH2.Opzioni_Leggi("ApiKey_Cronos"))){
                //Vale sia con Blockscout che con Cronoscan legacy: entrambi usano lo stesso dominio/ApiKey di explorer-api.cronos.org
                //Stessa distinzione applicata a Moralis/NodeReal (bug segnalato 2026-09-15): chiave assente
                //e chiave presente-ma-verifica-fallita sono casi diversi e non vanno confusi nel messaggio
                String cronosApiKey = Funzioni.TrasformaNullinBlanc(DatabaseH2.Opzioni_Leggi("ApiKey_Cronos"));
                if (cronosApiKey.isBlank()) {
                    if (AvvisiApiKeyMostrati.add("CRONOS_MANCANTE")) {
                        String msg = "Non è stata inserita una ApiKey Cronos.org, necessaria per scaricare " + Rete + ".\n"
                                + "Andare in 'Opzioni' - 'Reti e chiavi' per inserirla.";
                        LoggerGC.ScriviErrore(msg);
                        if (ccc != null) Dialoghi.showConfirmDialog(ccc, msg, "ApiKey Cronos.org mancante",
                                JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null);
                    }
                } else if (AvvisiApiKeyMostrati.add("CRONOS_NON_VALIDA")) {
                    String msg = "La ApiKey Cronos.org inserita non ha superato la verifica.\n"
                            + "Il wallet " + walletAddress + " (" + Rete + ") non può essere scaricato.\n"
                            + "Controllare che la chiave sia corretta e attiva, o riprovare più tardi (dettaglio nel log).";
                    LoggerGC.ScriviErrore(msg);
                    if (ccc != null) Dialoghi.showConfirmDialog(ccc, msg, "Verifica ApiKey Cronos.org non riuscita",
                            JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null);
                }
            }
            else if (Provider.equals(NodeRealDefi.PROVIDER)
                    && Funzioni.TrasformaNullinBlanc(DatabaseH2.Opzioni_Leggi(NodeRealDefi.OPZIONE_APIKEY)).isBlank()){
                //Prima (bug segnalato 2026-09-15) qui si scriveva solo su console e si proseguiva: senza
                //ApiKey NodeReal e' il default per BSC (DeFi_ProviderDefault), quindi un utente che non
                //l'ha ancora compilata vedeva l'import terminare con zero movimenti, senza nessun avviso
                if (AvvisiApiKeyMostrati.add("NODEREAL_MANCANTE")) {
                    String msg = "Non è stata inserita una ApiKey NodeReal, necessaria per scaricare BSC.\n"
                            + "Andare in 'Opzioni' - 'Reti e chiavi' per inserirla.";
                    LoggerGC.ScriviErrore(msg);
                    if (ccc != null) Dialoghi.showConfirmDialog(ccc, msg, "ApiKey NodeReal mancante",
                            JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null);
                }
            }
            else if (Provider.equals("BLOCKSCOUT") && !Rete.equalsIgnoreCase("CRO") && (DeFi_ProviderBlockscoutUrl(Rete)==null || DeFi_ProviderBlockscoutUrl(Rete).isBlank())){
                System.out.println("Non possono essere scaricate le transazioni del Wallet " + walletAddress + " perché non è configurato un URL Blockscout per la rete " + Rete);
                        System.out.println("Andare nella sezione 'Opzioni' - 'Reti e chiavi' per inserire l'URL dell'istanza Blockscout");
                    try {
                        TimeUnit.SECONDS.sleep(5);
                    } catch (InterruptedException ex) {
                        LoggerGC.ScriviErrore(ex);
                    }

            }
            else if (!Provider.equals("BLOCKSCOUT") && !Provider.equals(NodeRealDefi.PROVIDER)
                    && !Provider.equals(NodoPubblicoDefi.PROVIDER)
                    && !Rete.equalsIgnoreCase("CRO")&&!Funzioni.isApiKeyValidaEtherscan(DatabaseH2.Opzioni_Leggi("ApiKey_Etherscan"))){
                //Stessa distinzione applicata a Moralis/NodeReal/Cronos (bug segnalato 2026-09-15): chiave
                //assente e chiave presente-ma-verifica-fallita sono casi diversi e non vanno confusi
                String etherscanApiKey = Funzioni.TrasformaNullinBlanc(DatabaseH2.Opzioni_Leggi("ApiKey_Etherscan"));
                if (etherscanApiKey.isBlank()) {
                    if (AvvisiApiKeyMostrati.add("ETHERSCAN_MANCANTE")) {
                        String msg = "Non è stata inserita una ApiKey Etherscan, necessaria per scaricare " + Rete + ".\n"
                                + "Andare in 'Opzioni' - 'Reti e chiavi' per inserirla.";
                        LoggerGC.ScriviErrore(msg);
                        if (ccc != null) Dialoghi.showConfirmDialog(ccc, msg, "ApiKey Etherscan mancante",
                                JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null);
                    }
                } else if (AvvisiApiKeyMostrati.add("ETHERSCAN_NON_VALIDA")) {
                    String msg = "La ApiKey Etherscan inserita non ha superato la verifica.\n"
                            + "Il wallet " + walletAddress + " (" + Rete + ") non può essere scaricato.\n"
                            + "Controllare che la chiave sia corretta e attiva, o riprovare più tardi (dettaglio nel log).";
                    LoggerGC.ScriviErrore(msg);
                    if (ccc != null) Dialoghi.showConfirmDialog(ccc, msg, "Verifica ApiKey Etherscan non riuscita",
                            JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null);
                }
            }
            else{

                //CRO usa sempre l'ApiKey Cronos (stesso dominio explorer-api.cronos.org, sia con Blockscout che con Cronoscan legacy);
                //per le altre chain, se Provider è Blockscout uso l'URL Blockscout (verificato o personalizzato) con l'eventuale ApiKey Blockscout opzionale;
                //altrimenti Etherscan v2 come prima
                //Indirizzo e chiave dell'explorer: una regola sola (DeFi_EndpointExplorer), usata anche dalla conversione degli NFT
                EndpointExplorer Endpoint = DeFi_EndpointExplorer(Rete, Provider);
                boolean usaCronoscanLegacy = Endpoint.cronoscanLegacy();
                String apiKey = Endpoint.apiKey();
                String Indirizzo = Endpoint.indirizzo();
                String MonetaRete = Principale.Mappa_ChainExplorer.get(Rete)[2];
                //String vespa = vespa(apiKey, "paperino");
                progressb.SetLabel("Scaricamento da " + walletAddress + " ("+Rete+") in corso...");

                //Come prima cosa recupero tutte le risposte per riuscire poi ad avere il numero totale di transazioni da elaborare
                //e popolare correttamente la progressbar
                progressb.SetAvanzamento(0);
                progressb.SetMassimo(4);
                int numeroTrans = 0;

                //PARTE 1 : Recupero la lista delle transazioni
                DeFi_DatiParziali = false;
                progressb.SetMessaggioAvanzamento("Preparazione fase 1 di 5");
                Object Risposta[];
                Risposta = DeFi_ScaricaLista(Endpoint, Provider, Rete, walletAddress, "txlist", Blocco, ccc, progressb);
                if (Risposta == null) {
                    return null;//se in errore termino il ciclo
                }
                JSONArray transactionsTxlist = (JSONArray) Risposta[1];
                numeroTrans = numeroTrans + (int) Risposta[0];

                //PARTE 2  : Recupero la lista delle transazioni dei token bsc20 
                progressb.SetMessaggioAvanzamento("Preparazione fase 2 di 5");
                Risposta = DeFi_ScaricaLista(Endpoint, Provider, Rete, walletAddress, "tokentx", Blocco, ccc, progressb);
                 if (Risposta == null) {
                    return null;//se in errore termino il ciclo
                }
                JSONArray transactionsTokentx = (JSONArray) Risposta[1];
                numeroTrans = numeroTrans + (int) Risposta[0];

                //PARTE 3: Recupero la lista delle transazioni dei token erc721 (NFT) 
                progressb.SetMessaggioAvanzamento("Preparazione fase 3 di 5");
                Risposta = DeFi_ScaricaLista(Endpoint, Provider, Rete, walletAddress, "tokennfttx", Blocco, ccc, progressb);
                if (Risposta == null) {
                    return null;//se in errore termino il ciclo
                }
                JSONArray transactionsTokenntfttx = (JSONArray) Risposta[1];
                numeroTrans = numeroTrans + (int) Risposta[0];
                
                //PARTE 4: Recupero la lista delle transazioni dei token erc1155 
                progressb.SetMessaggioAvanzamento("Preparazione fase 4 di 5");
                Risposta = DeFi_ScaricaLista(Endpoint, Provider, Rete, walletAddress, "token1155tx", Blocco, ccc, progressb);
                if (Risposta == null) {
                    return null;//se in errore termino il ciclo
                }
                JSONArray transactionsTokenERC1155 = (JSONArray) Risposta[1];
                numeroTrans = numeroTrans + (int) Risposta[0];

                //PARTE 5: Recupero delle transazioni interne
                progressb.SetMessaggioAvanzamento("Preparazione fase 5 di 5");
                Risposta = DeFi_ScaricaLista(Endpoint, Provider, Rete, walletAddress, "txlistinternal", Blocco, ccc, progressb);
                if (Risposta == null) {
                    return null;//se in errore termino il ciclo
                }
                JSONArray transactionsTxlistinternal = (JSONArray) Risposta[1];
                numeroTrans = numeroTrans + (int) Risposta[0];

                //Cronos (via Blockscout) manda doppioni indipendentemente dallo stile di paginazione usato:
                //applico la stessa pulizia usata da DeFi_RitornaTransazioniCronoscan anche su questo percorso
                if (Rete.equalsIgnoreCase("CRO") && Provider.equals("BLOCKSCOUT") && Funzioni.isNumeric(Blocco, false)) {
                    long bloccoSoglia = Long.parseLong(Blocco);
                    transactionsTxlist = DeFi_PulisciJSONCronos(transactionsTxlist, bloccoSoglia);
                    transactionsTokentx = DeFi_PulisciJSONCronos(transactionsTokentx, bloccoSoglia);
                    transactionsTokenntfttx = DeFi_PulisciJSONCronos(transactionsTokenntfttx, bloccoSoglia);
                    transactionsTokenERC1155 = DeFi_PulisciJSONCronos(transactionsTokenERC1155, bloccoSoglia);
                    transactionsTxlistinternal = DeFi_PulisciJSONCronos(transactionsTxlistinternal, bloccoSoglia);
                }

                //Prezzi di tutta l'importazione a gruppi (DefiLlama per i token, exchange per la moneta della rete
                //e i token con alias), prima che InserisciMonete li chieda uno per uno
                PrezziImportDeFi.PreScarica(PrezziImportDeFi.RaccogliEVM(transactionsTxlist, transactionsTxlistinternal,
                        transactionsTokentx, walletAddress, Rete, MonetaRete), "import " + Rete, progressb);

                //   System.out.println(numeroTransTemp);
                progressb.SetMassimo(numeroTrans);
                // return null;

// PARTE B1:  ANALIZZO I RISULTATO DELLA PARTE 1 E SCRIVO I DATI 
                for (int i = 0; i < transactionsTxlist.length(); i++) {
                    if (progressb.FineThread()) {
                        return null;
                    }
                    String AddressNoWallet;
                    String qta;
                    JSONObject transaction = transactionsTxlist.getJSONObject(i);
                    // System.out.println(transaction.toString());
                    String hash = transaction.getString("hash");
                    String from = transaction.getString("from");

                    String to = transaction.getString("to");
                    String Data = FunzioniDate.ConvertiDatadaLongAlSecondo(Long.parseLong(transaction.getString("timeStamp")) * 1000);
                    String value = new BigDecimal(transaction.getString("value")).multiply(new BigDecimal("1e-18")).stripTrailingZeros().toPlainString();
                    TransazioneDefi trans;
                    if (MappaTransazioniDefi.get(walletAddress + "." + hash) == null) {
                        trans = new TransazioneDefi();
                        MappaTransazioniDefi.put(walletAddress + "." + hash, trans);
                    } else {
                        trans = MappaTransazioniDefi.get(walletAddress + "." + hash);
                    }
                    trans.Rete = Rete;
                    trans.Blocco = transaction.getString("blockNumber");
                    trans.DataOra = Data;//Da modificare con data e ora reale
                    trans.TimeStamp = transaction.getString("timeStamp");
                    trans.HashTransazione = hash;
                    trans.MonetaCommissioni = MonetaRete;
                    trans.TransazioneOK = transaction.getString("isError").equalsIgnoreCase("0");
                    trans.Wallet = walletAddress;
                    //Saldo iniziale dei nodi pubblici (D6): deposito da classificare con la sua nota
                    if ("1".equals(transaction.optString(NodoPubblicoDefi.CAMPO_SALDO_INIZIALE))) trans.SaldoIniziale = true;
                    BigDecimal gasUsed = new BigDecimal(transaction.getString("gasUsed"));
                    BigDecimal gasPrice = new BigDecimal(transaction.getString("gasPrice"));
                    //I nodi pubblici (NodoPubblicoDefi) mandano la commissione intera in "commissioneWei": sulle reti
                    //OP-stack gasUsed x gasPrice non comprende la quota L1. Gli altri provider non hanno il campo.
                    BigDecimal commissioneWei = transaction.has("commissioneWei") ? new BigDecimal(transaction.getString("commissioneWei"))
                            : gasUsed.multiply(gasPrice);
                    String qtaCommissione = commissioneWei.multiply(new BigDecimal("1e-18")).stripTrailingZeros().toPlainString();
                    trans.QtaCommissioni = null;
                    //trans.QtaCommissioni = "-" + qtaCommissione;
                    //Blockscout, a differenza di Etherscan, non sempre include "functionName" nella risposta
                    trans.TipoTransazione = transaction.optString("functionName", "");
                    //Valore mandato dal wallet a se stesso: non entra e non esce. Contato come uscita si sommava a quella
                    //interna della stessa transazione (Abstract Global Wallet che si manda l'ETH e lo gira a un contratto,
                    //misurato l'11/12/2026) e l'ETH usciva due volte
                    if (!value.equalsIgnoreCase("0") && !DeFi_ValoreASeStesso(from, to, walletAddress)) {
                        if (from.equalsIgnoreCase(walletAddress)) {
                            AddressNoWallet = to;
                            qta = "-" + value;
                        } else {
                            AddressNoWallet = from;
                            qta = value;
                        }
                        progressb.SetMessaggioAvanzamento("Scaricamento Prezzi del " + Data.split(" ")[0] + " in corso");
                        trans.InserisciMonete(MonetaRete, MonetaRete, MonetaRete, AddressNoWallet, qta, "Crypto");

                    }
                    if (from.equalsIgnoreCase(walletAddress)) {
                        //le commissioni le ho solo quando è il mio wallet che chiama la transazione
                        trans.QtaCommissioni = "-" + qtaCommissione;
                        trans.FirmataDalWallet = true;
                    }

                    //System.out.println(from + " - "+hash+" - B1 - "+trans.QtaCommissioni );
                    ava++;
                    progressb.SetAvanzamento(ava);
                }

                
                //PARTE B2: Recupero la lista delle transazioni dei token bsc20   
                for (int i = 0; i < transactionsTokentx.length(); i++) {
                    if (progressb.FineThread()) {
                        return null;
                    }
                    //System.out.println("sono qui");
                    String AddressNoWallet;
                    String qta;
                    JSONObject transaction = transactionsTokentx.getJSONObject(i);
                    //    System.out.println(transaction.toString());
                    String Data = FunzioniDate.ConvertiDatadaLongAlSecondo(Long.parseLong(transaction.getString("timeStamp")) * 1000);
                    String tokenAddress = transaction.getString("contractAddress");
                    //i contratti di spam/airdrop spesso non implementano symbol()/name(): l'explorer
                    //restituisce null e i metadati vanno quindi letti in modo difensivo
                    String tokenSymbol = DeFi_RicavaSimboloToken(transaction, tokenAddress);
                    String tokenName = DeFi_LeggiCampoOpzionale(transaction, "tokenName");
                    if (tokenName.isBlank()) tokenName = tokenSymbol;
                    //Blockscout lascia tokenDecimal vuoto quando il contratto non implementa decimals()
                    //(verificato: tipico di token-scam/dust senza decimals() on-chain, dove
                    //totalSupply ha senso solo a 0 decimali); uso 0 come fallback
                    String tokenDecimal = DeFi_LeggiCampoOpzionale(transaction, "tokenDecimal");
                    if (tokenDecimal.isBlank()) tokenDecimal = "0";
                    String hash = transaction.getString("hash");
                    String from = transaction.getString("from");
                    //System.out.println(from + " - "+hash+" B2");
                    String to = transaction.getString("to");
                    String value = new BigDecimal(transaction.getString("value")).multiply(new BigDecimal("1e-" + tokenDecimal)).stripTrailingZeros().toPlainString();
                    TransazioneDefi trans;
                    if (MappaTransazioniDefi.get(walletAddress + "." + hash) == null) {
                        trans = new TransazioneDefi();
                        MappaTransazioniDefi.put(walletAddress + "." + hash, trans);
                    } else {
                        trans = MappaTransazioniDefi.get(walletAddress + "." + hash);
                    }
                    trans.Rete = Rete;

                    trans.Blocco = transaction.getString("blockNumber");
                    trans.Wallet = walletAddress;
                    trans.DataOra = Data;//Da modificare con data e ora reale
                    trans.TimeStamp = transaction.getString("timeStamp");
                    trans.HashTransazione = hash;

                    trans.MonetaCommissioni = MonetaRete;
                    if ("1".equals(transaction.optString(NodoPubblicoDefi.CAMPO_SALDO_INIZIALE))) trans.SaldoIniziale = true;
                    // trans.TransazioneOK = transaction.getString("isError").equalsIgnoreCase("0");
    //                BigDecimal gasUsed = new BigDecimal(transaction.getString("gasUsed"));
    //                BigDecimal gasPrice = new BigDecimal(transaction.getString("gasPrice"));
                    //in teoria le commissioni non serve prenderle da qua perchè le ho già prese al punto B1
                    //String qtaCommissione = gasUsed.multiply(gasPrice).multiply(new BigDecimal("1e-18")).stripTrailingZeros().toPlainString();

                    if (from.equalsIgnoreCase(walletAddress)) {
                        //trans.QtaCommissioni = "-" + qtaCommissione;
                        AddressNoWallet = to;
                        qta = "-" + value;
                    } else {
                        AddressNoWallet = from;
                        qta = value;
                    }
                    progressb.SetMessaggioAvanzamento("Scaricamento Prezzi del " + Data.split(" ")[0] + " in corso");
                    trans.InserisciMonete(tokenSymbol, tokenName, tokenAddress, AddressNoWallet, qta, "Crypto");

                    // System.out.println(tokenSymbol+" - "+qta);
                    //System.out.println(from + " - "+hash+" - B2 - "+trans.QtaCommissioni );
                    ava++;
                    progressb.SetAvanzamento(ava);
                }
                
                

                //PARTE B3: Recupero la lista delle transazioni dei token erc721 (NFT)  
                for (int i = 0; i < transactionsTokenntfttx.length(); i++) {
                    if (progressb.FineThread()) {
                        return null;
                    }
                    //System.out.println("sono qui");
                    String AddressNoWallet;
                    String qta;
                    JSONObject transaction = transactionsTokenntfttx.getJSONObject(i);
                    //    System.out.println(transaction.toString());
                    String Data = FunzioniDate.ConvertiDatadaLongAlSecondo(Long.parseLong(transaction.getString("timeStamp")) * 1000);
                    String tokenAddress = transaction.getString("contractAddress");
                    //per gli NFT il "simbolo" è il tokenID: l'indirizzo del contratto che lo rende univoco
                    //viene aggiunto a valle da ValoriToken.RitornaIDToken(), non qui
                    String tokenSymbol = DeFi_LeggiCampoOpzionale(transaction, "tokenID");
                    if (tokenSymbol.isBlank()) tokenSymbol = DeFi_RicavaSimboloToken(transaction, tokenAddress);
                    String tokenName = DeFi_LeggiCampoOpzionale(transaction, "tokenName");
                    if (tokenName.isBlank()) tokenName = tokenSymbol;
                    // String tokenDecimal=transaction.getString("tokenDecimal");
                    String hash = transaction.getString("hash");
                    String from = transaction.getString("from");
                    //System.out.println(from + " - "+hash+" B3");
                    String to = transaction.getString("to");
                    //  String value = new BigDecimal(transaction.getString("value")).multiply(new BigDecimal("1e-"+tokenDecimal)).stripTrailingZeros().toPlainString();
                    String value = "1";
                    TransazioneDefi trans;
                    if (MappaTransazioniDefi.get(walletAddress + "." + hash) == null) {
                        trans = new TransazioneDefi();
                        MappaTransazioniDefi.put(walletAddress + "." + hash, trans);
                    } else {
                        trans = MappaTransazioniDefi.get(walletAddress + "." + hash);
                    }
                    trans.Rete = Rete;

                    trans.Blocco = transaction.getString("blockNumber");
                    trans.Wallet = walletAddress;
                    trans.DataOra = Data;//Da modificare con data e ora reale
                    trans.TimeStamp = transaction.getString("timeStamp");
                    trans.HashTransazione = hash;

                    trans.MonetaCommissioni = MonetaRete;
                    // trans.TransazioneOK = transaction.getString("isError").equalsIgnoreCase("0");
    //                BigDecimal gasUsed = new BigDecimal(transaction.getString("gasUsed"));
    //                BigDecimal gasPrice = new BigDecimal(transaction.getString("gasPrice"));
                    //in teoria le commissioni non serve prenderle da qua perchè le ho già prese al punto B1
                    //String qtaCommissione = gasUsed.multiply(gasPrice).multiply(new BigDecimal("1e-18")).stripTrailingZeros().toPlainString();
                    //trans.QtaCommissioni=null;
                    if (from.equalsIgnoreCase(walletAddress)) {
                        //trans.QtaCommissioni = "-" + qtaCommissione;
                        AddressNoWallet = to;
                        qta = "-" + value;
                    } else {
                        AddressNoWallet = from;
                        qta = value;
                    }
                    progressb.SetMessaggioAvanzamento("Scaricamento Prezzi del " + Data.split(" ")[0] + " in corso");
                    //L'id entra nel nome dell'NFT (IdentitaNFT) e tiene separati gli id dello stesso contratto nella stessa transazione
                    trans.InserisciMonete(tokenSymbol, tokenName, tokenAddress, AddressNoWallet, qta, "NFT", DeFi_LeggiCampoOpzionale(transaction, "tokenID"));
                    // System.out.println(from + " - "+hash+" - B3 - "+trans.QtaCommissioni );
                    ava++;
                    progressb.SetAvanzamento(ava);
                }
                
                //PARTE B4: Recupero la lista delle transazioni dei token ERC1155
                //transactionsTokenERC1155 potrebbe essere null in caso non sia supportato dall'explorer
                //in quel caso mi faccio spedire un json null
                    if (transactionsTokenERC1155 != null) {
                        for (int i = 0; i < transactionsTokenERC1155.length(); i++) {
                            if (progressb.FineThread()) {
                                return null;
                            }
                            //System.out.println("sono qui");
                            String AddressNoWallet;
                            String qta;
                            JSONObject transaction = transactionsTokenERC1155.getJSONObject(i);
                            //    System.out.println(transaction.toString());
                            String Data = FunzioniDate.ConvertiDatadaLongAlSecondo(Long.parseLong(transaction.getString("timeStamp")) * 1000);
                            String tokenAddress = transaction.getString("contractAddress");
                            //vedi commento analogo nel blocco tokentx: i contratti ERC1155 usati per gli
                            //airdrop di spam restituiscono tokenName/tokenSymbol a null
                            String tokenSymbol = DeFi_RicavaSimboloToken(transaction, tokenAddress);
                            String tokenName = DeFi_LeggiCampoOpzionale(transaction, "tokenName");
                            if (tokenName.isBlank()) tokenName = tokenSymbol;
                            String tokenDecimal;
                            String value = "0";
                            String Tipo = "Crypto";
                            //Blockscout non sempre valorizza entrambi i campi "tokenDecimal" e "value" insieme
                            if (transaction.has("tokenDecimal") && transaction.has("value")) {
                                tokenDecimal = DeFi_LeggiCampoOpzionale(transaction, "tokenDecimal");
                                //vedi commento analogo nel blocco tokentx: tokenDecimal vuoto -> 0
                                if (tokenDecimal.isBlank()) tokenDecimal = "0";
                                String valoreGrezzo = DeFi_LeggiCampoOpzionale(transaction, "value");
                                //value nullo o vuoto: non c'è nessuna quantità da calcolare, resta 0
                                if (!valoreGrezzo.isBlank()) {
                                    value = new BigDecimal(valoreGrezzo).multiply(new BigDecimal("1e-" + tokenDecimal)).stripTrailingZeros().toPlainString();
                                }

                            }
                            String tokenValue;
                            if (transaction.has("tokenValue")) {
                                tokenValue = DeFi_LeggiCampoOpzionale(transaction, "tokenValue");
                                if (!tokenValue.isBlank()) value = tokenValue;
                                Tipo = "NFT";
                            }
                            String hash = transaction.getString("hash");
                            String from = transaction.getString("from");
                            //System.out.println(from + " - "+hash+" B2");
                            String to = transaction.getString("to");
                            TransazioneDefi trans;
                            if (MappaTransazioniDefi.get(walletAddress + "." + hash) == null) {
                                trans = new TransazioneDefi();
                                MappaTransazioniDefi.put(walletAddress + "." + hash, trans);
                            } else {
                                trans = MappaTransazioniDefi.get(walletAddress + "." + hash);
                            }
                            trans.Rete = Rete;

                            trans.Blocco = transaction.getString("blockNumber");
                            trans.Wallet = walletAddress;
                            trans.DataOra = Data;//Da modificare con data e ora reale
                            trans.TimeStamp = transaction.getString("timeStamp");
                            trans.HashTransazione = hash;

                            trans.MonetaCommissioni = MonetaRete;
                            // trans.TransazioneOK = transaction.getString("isError").equalsIgnoreCase("0");
                            //                BigDecimal gasUsed = new BigDecimal(transaction.getString("gasUsed"));
                            //                BigDecimal gasPrice = new BigDecimal(transaction.getString("gasPrice"));
                            //in teoria le commissioni non serve prenderle da qua perchè le ho già prese al punto B1
                            //String qtaCommissione = gasUsed.multiply(gasPrice).multiply(new BigDecimal("1e-18")).stripTrailingZeros().toPlainString();

                            if (from.equalsIgnoreCase(walletAddress)) {
                                //trans.QtaCommissioni = "-" + qtaCommissione;
                                AddressNoWallet = to;
                                qta = "-" + value;
                            } else {
                                AddressNoWallet = from;
                                qta = value;
                            }
                            progressb.SetMessaggioAvanzamento("Scaricamento Prezzi del " + Data.split(" ")[0] + " in corso");
                            trans.InserisciMonete(tokenSymbol, tokenName, tokenAddress, AddressNoWallet, qta, Tipo, DeFi_LeggiCampoOpzionale(transaction, "tokenID"));

                            // System.out.println(tokenSymbol+" - "+qta);
                            //System.out.println(from + " - "+hash+" - B2 - "+trans.QtaCommissioni );
                            ava++;
                            progressb.SetAvanzamento(ava);
                        }
                    }
                
                

                //PARTE B5: Recupero delle transazioni interne
                for (int i = 0; i < transactionsTxlistinternal.length(); i++) {
                    if (progressb.FineThread()) {
                        return null;
                    }

                    String qta;
                    String AddressNoWallet;
                    JSONObject transaction = transactionsTxlistinternal.getJSONObject(i);
                    //Etherscan usa "hash", Blockscout "transactionHash": vedi DeFi_RicavaHashTransazione
                    String hash = DeFi_RicavaHashTransazione(transaction);
                    if (hash.isBlank()) {
                        //senza hash non è possibile accorpare la transazione interna a quella principale:
                        //scarto il solo record anziché far fallire l'intera importazione del wallet
                        System.out.println("Attenzione: transazione interna senza hash scartata (" + walletAddress + " - " + Rete + "): " + transaction);
                        ava++;
                        progressb.SetAvanzamento(ava);
                        continue;
                    }
                    String Data = FunzioniDate.ConvertiDatadaLongAlSecondo(Long.parseLong(transaction.getString("timeStamp")) * 1000);
                    String from = transaction.getString("from");
                    //System.out.println(from + " - "+hash+" B4");
                    String to = transaction.getString("to");
                    String value = new BigDecimal(transaction.getString("value")).multiply(new BigDecimal("1e-18")).stripTrailingZeros().toPlainString();
                    TransazioneDefi trans;

                    if (MappaTransazioniDefi.get(walletAddress + "." + hash) == null) {
                        trans = new TransazioneDefi();
                        MappaTransazioniDefi.put(walletAddress + "." + hash, trans);
                    } else {
                        trans = MappaTransazioniDefi.get(walletAddress + "." + hash);
                    }
                    trans.Rete = Rete;
                    if (from.equalsIgnoreCase(walletAddress)) {
                        AddressNoWallet = to;
                        qta = "-" + value;
                    } else {
                        AddressNoWallet = from;
                        qta = value;
                    }
                    trans.Blocco = transaction.getString("blockNumber");
                    trans.Wallet = walletAddress;
                    trans.DataOra = Data;
                    trans.TimeStamp = transaction.getString("timeStamp");
                    trans.HashTransazione = hash;

                    trans.MonetaCommissioni = MonetaRete;
                    if (trans.QtaCommissioni != null && new BigDecimal(trans.QtaCommissioni).abs().compareTo(new BigDecimal(qta).abs()) == 1
                            && !(trans.TipoTransazione != null && trans.TipoTransazione.toLowerCase().contains("swap") && (trans.RitornaNumeroTokenUscita() > 0 && trans.RitornaNumeroTokenentrata() > 0))) {
                        // se il valore della commissione è maggiore del bnb di ritorno allora lo sottraggo dalle commissioni
                        //anzichè metterlo come importo dei trasferimenti
                        // questo non deve essere fatto però se è uno swap di cui questi bnb sono gli unici in ritorno
                        //questa cosa la devo gestire
                        //System.out.println(trans.QtaCommissioni +" ---- "+qta);
                        //faccio somma e non sottrazione perchè le commissioni sono già negative
                        trans.QtaCommissioni = new BigDecimal(trans.QtaCommissioni).add(new BigDecimal(qta)).toPlainString();
                    } else {
                        progressb.SetMessaggioAvanzamento("Scaricamento Prezzi del " + Data.split(" ")[0] + " in corso");
                        trans.InserisciMonete(MonetaRete, MonetaRete, MonetaRete, AddressNoWallet, qta, "Crypto");
                        //   System.out.println(trans.HashTransazione+ " - "+ qta);
                    }

                    //  System.out.println(value+" - "+hash);
                    //System.out.println(from + " - "+hash+" - B4 - "+trans.QtaCommissioni );
                    ava++;
                    progressb.SetAvanzamento(ava);
                }

                //Per TokenTruffa: qui la firma del wallet si conosce (lista delle transazioni, PARTE B1). La storia è
                //completa se non si legge dai nodi pubblici, nemmeno in passato: su una rete che li aveva gia' (BASE, ETH)
                //l'archivio può avere movimenti dei nodi anche se oggi si legge da un explorer. Le reti di nodoPubblicoV2
                //prima della 1.0.67 si leggevano solo dagli explorer: chi ci resta con la chiave ha la storia completa
                boolean storiaCompleta = !Provider.equals(NodoPubblicoDefi.PROVIDER)
                        && !NodoPubblicoDefi.RETI_DAI_NODI_PRIMA_DELLA_1067.contains(Rete.toUpperCase());
                for (Map.Entry<String, TransazioneDefi> e : MappaTransazioniDefi.entrySet()) {
                    TransazioneDefi t = e.getValue();
                    if (e.getKey().startsWith(walletAddress + ".") && Rete.equalsIgnoreCase(t.Rete)) {
                        t.FirmaVerificabile = true;
                        t.StoriaCompleta = storiaCompleta;
                    }
                }
                //Ogni errore di questo ramo è uscito prima con null: qui le cinque liste sono state lette tutte
                if (!DeFi_DatiParziali) DeFi_WalletLetti.add(walletAddress + " (" + Rete + ")");

            }
        }
//        Prezzi.ScriviFileConversioneXXXEUR();



        return MappaTransazioniDefi;
    }

    
    
    
        /**
         * Corregge i movimenti DeFi in cui il deposito di un token LP su una piattaforma (farm, vault
         * auto-compounding, ecc.) genera in cambio un altro token: individua i movimenti di scambio
         * crypto-crypto con token uscente LP (simbolo contenente {@code "-LP"}) e causale originale
         * {@code "deposit"}, li elimina e li sostituisce con un prelievo del token LP (verso la piattaforma
         * DeFi) e un deposito generico (non classificato) dell'altra moneta, da categorizzare manualmente
         * nella tabella Depositi/Prelievi. Non viene classificato automaticamente come reward perché il
         * token in arrivo può anche essere un token-quota di un vault (es. i "moo..." di Beefy Finance),
         * cioè una semplice ricevuta della stessa posizione depositata e non un reddito. Da eseguire al
         * termine di ogni importazione DeFi, o una tantum sul pregresso prima del primo caricamento della
         * tabella Depositi/Prelievi (non ad ogni caricamento, per non appesantire l'operazione).
         */
        public static void ConvertiScambiLPinDepositiPrelievi(){
        //Ci sono alcuni depositi su piattaforma defi che nel momento in cui fai il deposito
        //ad esempio di un token lp sulla piattaforma poi ti restituiscono un altro token (reward accumulate
        //oppure, ad esempio nei vault auto-compounding, un token-quota della stessa posizione depositata)
        //Questo fa si che il programma identifichi il movimento come uno scambio invece che come un deposito/prelievo
        //Questa funzione cancellerà il movimento di scambio e lo trasformerà in un prelievo/deposito
        //Dove il prelievo viene fatto dal wallet verso una piattaforma defi
        //mentre il deposito sul wallet resta generico (non classificato), perché non è detto sia una reward:
        //va categorizzato a mano nella tabella Depositi/Prelievi

        //Le conzioni perchè questo avvenga sono:
        //Trovo il movimento di scambio crypto-crypto
        //il token in uscita è un token LP
        //il movimento viene classificato come "deposit" sulla defi

        //Cosa devo fare se le condizioni sono soddisfatte:
        //Genero un movimento di prelievo del token LP
        //Genero movimento di deposito dell'altro token, lasciandolo non classificato (generico)
        //Cancello il vecchio movimento
        
        //Ovviamente tutto questo lo devo fare su tutto il database
        //
        //Questa funzione bisogna che vengaeseguita ad ogni fine importazione da defi
        //Per Sistemare il pregresso invece bisognerà per il momento almeno prima del primo caricamento della tabella DepositiPrelievi
        //Non lo farei fare ad ogni caricmaneto perchè diventa pesante
        List<String> Trovati = new ArrayList<>();
        
        for (String Movimento[]:MappaCryptoWallet.values()){
            String Rete=Funzioni.TrovaReteDaIMovimento(Movimento);
            if(Movimento[0].split("_")[4].equalsIgnoreCase("SC")&&
                    Movimento[8].contains("-LP")&&
                    Rete!=null&&
                    Movimento[7].trim().equalsIgnoreCase("deposit")){
                //Condizione tovata
                //Faccio la lista degli id da modificare
                Trovati.add(Movimento[0]);
                }}
            for(String idmov:Trovati){
//1 - Genero il movimento di Prelievo
                String Movimento[]=MappaCryptoWallet.get(idmov);
                String RT[]=new String[ColonneTabella];
                System.arraycopy(Movimento, 0, RT, 0, ColonneTabella); //ricopio tutti i movimenti
                //adesso modifico quelli che mi interessano
                String PartiID[];
                PartiID=Movimento[0].split("_");
                String ID=PartiID[0]+"_"+PartiID[1]+"_"+PartiID[2]+"_0"+PartiID[3]+"_PC";
                RT[0]=ID;
                RT[5]="PRELIEVO CRYPTO";
                RT[6]=Movimento[8]+" ->";
                RT[11]="";
                RT[12]="";
                RT[13]="";
                RT[27]="";
                RT[28]="";
                Funzioni.RiempiVuotiArray(RT);
                MappaCryptoWallet.put(ID, RT);
                
                //2 - Genero il movimento di Deposito, lasciandolo generico (non classificato):
                //va categorizzato a mano, perché non è detto sia una reward (es. token-quota di un vault)
                RT=new String[ColonneTabella];
                System.arraycopy(Movimento, 0, RT, 0, ColonneTabella); //ricopio tutti i movimenti
                //adesso modifico quelli che mi interessano
                PartiID=Movimento[0].split("_");
                ID=PartiID[0]+"_"+PartiID[1]+"_"+PartiID[2]+"_"+PartiID[3]+"_DC";
                RT[0]=ID;
                RT[5]="DEPOSITO CRYPTO";
                RT[6]="-> "+Movimento[11];
                RT[8]="";
                RT[9]="";
                RT[10]="";
                RT[18]="";
                RT[25]="";
                RT[26]="";
                Funzioni.RiempiVuotiArray(RT);
                MappaCryptoWallet.put(ID, RT);
                
                //3 - Cancello il vecchi movimento
                MappaCryptoWallet.remove(Movimento[0]);
                Principale.TabellaCryptodaAggiornare=true;
              /*  Plusvalenze.AggiornaPlusvalenze();
                TransazioniCrypto_Funzioni_CaricaTabellaCryptoDaMappa(this.TransazioniCrypto_CheckBox_EscludiTI.isSelected());
                DepositiPrelievi_Caricatabella();*/
                
                
            
        }
        
    }
    
    
    
    
    
    
}