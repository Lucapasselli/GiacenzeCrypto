/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale.MappaCryptoWallet;
import static com.giacenzecrypto.giacenze_crypto.Principale.MappaRetiSupportate;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.AWTException;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.MouseInfo;
import java.awt.Point;
import java.awt.Robot;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.attribute.BasicFileAttributes;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JSeparator;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.table.TableModel;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.dhatim.fastexcel.Workbook;
import org.dhatim.fastexcel.Worksheet;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.jsoup.Jsoup;

/**
 *
 * @author Luca
 */
public class Funzioni {

    //A5: client OkHttp condiviso invece di uno nuovo per chiamata (evita di accumulare connection pool/dispatcher inutilizzati)
    private static final OkHttpClient HTTP_CLIENT = new OkHttpClient();

    /** Repository e ramo da cui si allineano le configurazioni distribuite (vedi {@link #AggiornamentoConfigDaRepositoryUnicaChiamata}). */
    static final String REPO_GITHUB = "Lucapasselli/GiacenzeCrypto";
    static final String BRANCH_GITHUB = "master";
    /** Cartella radice delle configurazioni nel repository: è l'albero chiesto con la chiamata unica. */
    private static final String RADICE_CONFIG_REPO = "config";

    private static final Set<String> PREFISSI_VALIDI_TrovaReteDaIMovimento = Set.of(
        "BC", "00BC", "01BC", "02BC", "03BC", "04BC", "ZZBC"
);

    
        /**
         * Rimuove da {@link Principale#MappaCryptoWallet} tutti i movimenti di un wallet compresi in un
         * intervallo di date, sistemando anche i movimenti correlati tramite {@link #RimuoviMovimentazioneXID}.
         * @param Wallet nome del wallet su cui operare, oppure {@code null} per operare su tutti i wallet
         * @param DataIniziale inizio dell'intervallo (incluso), millisecondi epoch; ignorato insieme a {@code DataFinale} se entrambi sono 0
         * @param DataFinale fine dell'intervallo (escluso), millisecondi epoch; ignorato insieme a {@code DataIniziale} se entrambi sono 0
         * @return il numero di movimenti cancellati
         */
        public static int CancellaMovimentazioniXWallet(String Wallet,long DataIniziale,long DataFinale){
        
        //Se Wallet=null  allora la pulizia la faccio su tutti i wallet
        int movimentiCancellati=0;
       //this.TransazioniCryptoFiltro_Text.setText("");
        //questo server per velocizzare la ricerca
        //disabilito il filtro e poi lo riabilito finito l'eleaborazione
        
        List<String> Cancellare=new ArrayList<>();
        

            for (String v : Principale.MappaCryptoWallet.keySet()) {
                String WalletRiga = Principale.MappaCryptoWallet.get(v)[3].trim();
                long DataMovimento=FunzioniDate.ConvertiDatainLong(Principale.MappaCryptoWallet.get(v)[1].split(" ")[0]);
                if (Wallet==null || WalletRiga.equalsIgnoreCase(Wallet.trim())) {
                    if ((DataMovimento >= DataIniziale
                            && DataMovimento < DataFinale) ||
                            (DataIniziale==0)&&(DataFinale==0)) {//Se data finale e iniziale sono a zero significa che non valgolo i limiti di date
                        Cancellare.add(v);
                    }

                }
            }
        //Per righe e non per ID: gli scambi differiti rinominano i loro movimenti quando se ne annulla la
        //classificazione (vedi RimuoviMovimenti). Si contano le righe uscite davvero dall'archivio, compresi i
        //movimenti generati che spariscono con il loro gruppo: prima i chiamanti lanciavano la funzione due volte
        //per recuperare i depositi saltati, e il conteggio sommava i due giri
        int RighePrima=Principale.MappaCryptoWallet.size();
        RimuoviMovimenti(Cancellare);
        movimentiCancellati=RighePrima-Principale.MappaCryptoWallet.size();
        
           // MappaCryptoWallet.clear();
   
        return movimentiCancellati;
    }
        
         /**
          * Rimuove da {@link Principale#MappaCryptoWallet} il movimento indicato, sistemando prima gli eventuali
          * movimenti correlati (es. se si rimuove un prelievo associato a un deposito, i riferimenti al prelievo
          * vengono tolti dal deposito) tramite {@link GUI_ClassificazioneMovimento#RiportaTransazioniASituazioneIniziale}.
          * @param ID identificativo del movimento da rimuovere
          */
         public static void RimuoviMovimentazioneXID(String ID){
             
            String Annessi[]=Principale.MappaCryptoWallet.get(ID);
            if (Annessi!=null){
            String PartiCoinvolte[]=(ID+","+Annessi[20]).split(",");
            if (Annessi[20]!=null && !Annessi[20].equalsIgnoreCase("")){
                //L'ID può infatti cambiare in fase di ripristino dei movimenti
                ID=GUI_ClassificazioneMovimento.RiportaTransazioniASituazioneIniziale(PartiCoinvolte,ID);
            }
            Principale.MappaCryptoWallet.remove(ID);
            } 
         }

         /**
          * Rimuove più movimenti, seguendo le <b>righe</b> e non gli ID raccolti all'inizio.
          *
          * <p>Rimuovere un movimento classificato annulla la classificazione del suo gruppo
          * ({@link #RimuoviMovimentazioneXID}), e in uno scambio differito l'annullamento <b>rinomina</b> gli altri
          * movimenti del gruppo: il deposito perde il prefisso {@code 04} e torna all'ID di partenza. Un ciclo sugli ID
          * raccolti prima non lo trovava più e lo saltava, quindi selezionando prelievo e deposito il deposito restava
          * (bug corretto il 2026-10-05). Qui si raccolgono le righe stesse, gli oggetti in mappa: la rinomina cambia l'ID
          * sulla stessa riga, e al momento di rimuoverla se ne legge l'ID attuale. Il confronto è di identità, non di
          * contenuto, quindi un altro movimento con gli stessi dati non viene mai toccato. Una riga che nel frattempo non
          * è più in mappa (un movimento generato, tolto insieme al gruppo di un'altra riga) si salta.
          *
          * <p>Per ogni movimento rimosso accoda allo storico delle modifiche la cancellazione del suo lignaggio, che
          * diventa definitiva al salvataggio come la cancellazione stessa.
          * @param IDs ID dei movimenti da rimuovere, come sono adesso
          * @return quanti dei movimenti indicati sono stati rimossi davvero
          */
         public static int RimuoviMovimenti(Collection<String> IDs){
            if (IDs == null) return 0;
            Set<String[]> Viste = Collections.newSetFromMap(new IdentityHashMap<>());
            List<String[]> Righe = new ArrayList<>();
            for (String ID : IDs) {
                String[] v = ID == null ? null : Principale.MappaCryptoWallet.get(ID);
                if (v != null && Viste.add(v)) Righe.add(v);
            }
            int Rimossi = 0;
            for (String[] v : Righe) {
                String ID = v[0];
                if (Principale.MappaCryptoWallet.get(ID) != v) continue;
                //Transazione AAVE classificata in automatico (AaveAutomatico) cancellata per intero: le sue righe si tolgono senza
                //rimettere quelle dell'importazione, che hanno altri ID e resterebbero in archivio. In parte: annullamento come sempre
                //Stessa cosa per le transazioni delle posizioni di liquidità classificate in automatico (PosizioniLiquidita)
                java.util.List<String> GruppoAave = AaveAutomatico.Gruppo(v, Principale.MappaCryptoWallet);
                if (GruppoAave == null) GruppoAave = PosizioniLiquidita.Gruppo(v, Principale.MappaCryptoWallet);
                if (GruppoAave != null) {
                    boolean Tutte = true;
                    for (String g : GruppoAave) {
                        String[] r = Principale.MappaCryptoWallet.get(g);
                        if (r == null || !Viste.contains(r)) Tutte = false;
                    }
                    if (Tutte) {
                        for (String g : GruppoAave) {
                            String Lign = MovimentiStorico.LignaggioDi(g);
                            Principale.MappaCryptoWallet.remove(g);
                            MovimentiStorico.AccodaCancellazione(Lign);
                            Rimossi++;
                        }
                        continue;
                    }
                }
                String Lignaggio = MovimentiStorico.LignaggioDi(ID);
                RimuoviMovimentazioneXID(ID);
                MovimentiStorico.AccodaCancellazione(Lignaggio);
                Rimossi++;
            }
            return Rimossi;
         }
        
        
         
        /**
         * @return la directory che contiene il JAR (o la classe, se eseguita non impacchettata) di questa applicazione
         * @throws RuntimeException se l'URI della sorgente del codice non è valido
         */
        public static Path getJarPath() {
        try {
            return new File(
                Funzioni.class.getProtectionDomain()
                           .getCodeSource()
                           .getLocation()
                           .toURI()
            ).getParentFile().toPath();
        } catch (URISyntaxException e) {
            throw new RuntimeException("Impossibile ottenere il path del JAR", e);
        }
    } 
       
        

        
    static boolean ConnInternetAttiva=false;
    static long TimesTampUltimoControlloInternet=0;   

    /**
     * Solo per i test: finche' vale {@code true}, {@link #CeConnessioneInternet()} risponde "nessuna
     * connessione" senza provare la rete. Forzare {@link #ConnInternetAttiva} a {@code false} non basta:
     * quell'esito vale 60 secondi, poi il metodo rifa' il test vero, e un golden master che dura di piu'
     * scaricava prezzi a meta' esecuzione (risultato diverso a ogni run, 2026-09-29).
     */
    static volatile boolean ReteDisabilitataPerTest = false;

    /**
     * Fa scadere subito la cache di {@link #CeConnessioneInternet()}, cosi' la prossima chiamata esegue
     * un test vero invece di ripetere l'esito precedente.
     *
     * <p>Serve a {@link AttesaConnessione}: la cache dura un minuto e la pausa fra i tentativi e' di
     * tre, quindi oggi sarebbe scaduta da se' — ma legare la correttezza del riprova alla durata della
     * pausa vuol dire romperlo il giorno in cui qualcuno la accorcia per provarlo.
     */
    static void ScadeCacheConnessione() {
        TimesTampUltimoControlloInternet = 0;
    }

    /** Vero sui thread dentro {@link #SenzaRete}: per loro la rete "non c'e'", e le fonti di prezzo restano le sole gia' salvate. */
    private static final ThreadLocal<Boolean> SENZA_RETE = ThreadLocal.withInitial(() -> false);

    /**
     * Esegue {@code lavoro} sul thread corrente come se non ci fosse connessione: {@link #CeConnessioneInternet()} risponde no e
     * {@link AttesaConnessione#Attendi()} non aspetta, quindi i prezzi si leggono dalla cache e dai personalizzati e <b>niente si scarica</b>
     * (e nessun "prezzo irrecuperabile" viene scritto: non si e' cercato). Vale solo per questo thread, e solo per la durata del lavoro: una
     * importazione che gira altrove continua a usare la rete. Serve alla Dashboard, che non deve far partire scaricamenti aprendo una scheda.
     */
    static <T> T SenzaRete(java.util.function.Supplier<T> lavoro) {
        boolean prima = SENZA_RETE.get();
        SENZA_RETE.set(true);
        try {
            return lavoro.get();
        } finally {
            SENZA_RETE.set(prima);
        }
    }

    /** @return vero dentro {@link #SenzaRete} sul thread corrente */
    static boolean SenzaReteSuQuestoThread() {
        return SENZA_RETE.get();
    }

    static boolean CeConnessioneInternet() {
        if (ReteDisabilitataPerTest || SENZA_RETE.get()) return false;
        String[] urls = {
            "https://www.google.com",
            "https://cloudflare.com",
            "https://www.microsoft.com"
        };

        //questa parte impedisce di fare test della connessione internet se non sono passati almeno 30 secondi dall'ultimo controllo
        long TO = System.currentTimeMillis();
        if (TO - TimesTampUltimoControlloInternet > 60000) {
            System.out.println("Testo connessione Internet...");
            for (String url : urls) {
                try {
                    HttpURLConnection conn
                            = (HttpURLConnection) new URL(url).openConnection();

                    conn.setRequestMethod("HEAD");
                    conn.setConnectTimeout(2500);
                    conn.setReadTimeout(2500);
                    conn.connect();

                    int code = conn.getResponseCode();
                    if (code >= 200 && code < 400) {
                        TimesTampUltimoControlloInternet = System.currentTimeMillis();
                        ConnInternetAttiva = true;
                        System.out.println("Internet Disponibile");
                      //LoggerGC.logInfo("Internet Disponibile");
                        return true;
                    }
                } catch (IOException ignored) {
                }
            }
            ConnInternetAttiva = false;
            TimesTampUltimoControlloInternet = System.currentTimeMillis();
            System.out.println("Internet NON Disponibile");
            return false;
        } else {
            return ConnInternetAttiva;
        }
    }
        
        
        
    /**
     * Restituisce il gruppo di prezzi personalizzati a cui appartiene un wallet. Attualmente ritorna sempre
     * {@code "TUTTI"} (i prezzi personalizzati non sono differenziati per wallet, per evitare confusione),
     * ma il parametro {@code Wallet} è mantenuto per un'eventuale differenziazione futura.
     * @param Wallet nome del wallet (attualmente non utilizzato)
     * @return sempre {@code "TUTTI"}
     */
    public static String getGruppoWalletXPrezzi(String Wallet){
        return "TUTTI";
        //Questa funzione servirà in futuro se vorro differenziare i prezi personalizzati per Wallet
        //per ora li metto tutti uguali, credo che altrimenti la cosa generi troppa confusione
        //
        
        
    }    
        
        
    /**
     * Estrae data e ora dal prefisso timestamp di un ID movimento (formato {@code yyyyMMddHHmmss_...}).
     * Se il prefisso non è nel formato atteso, ripiega sulla data/ora già salvata nel movimento corrispondente
     * in {@link Principale#MappaCryptoWallet}, con secondi impostati a {@code :00}.
     * @param ID identificativo del movimento
     * @return la data/ora formattata come {@code yyyy-MM-dd HH:mm:ss}
     */
    public static String getOradaID(String ID) {
        String input = ID.split("_")[0];
        DateTimeFormatter inputFormatter = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
        DateTimeFormatter outputFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

        try {
            LocalDateTime dateTime = LocalDateTime.parse(input, inputFormatter);
            return dateTime.format(outputFormatter);
        } catch (DateTimeParseException e) {
            return Principale.MappaCryptoWallet.get(ID)[1]+":00";
        }
    }
    
        
        
        
    
        /**
         * Formatta un {@link BigDecimal} secondo le convenzioni italiane (punto come separatore delle migliaia,
         * virgola come separatore decimale).
         * @param numero valore da formattare
         * @param decimali se {@code true} mostra sempre 2 decimali (pattern {@code #,##0.00}), altrimenti nessun decimale (pattern {@code #,##0})
         * @return la stringa formattata
         */
        public static String formattaBigDecimal(BigDecimal numero,boolean decimali) {
        // Crea un'istanza di DecimalFormatSymbols per il locale italiano
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.ITALY);
        symbols.setGroupingSeparator('.'); // Separatore delle migliaia
        symbols.setDecimalSeparator(',');  // Separatore decimale

        // Definisce il pattern di formattazione
        DecimalFormat formatter;               
        if (decimali) formatter = new DecimalFormat("#,##0.00", symbols);
        else formatter = new DecimalFormat("#,##0", symbols);
        return formatter.format(numero);
    }
         
       /** Simula la pressione della combinazione di tasti Ctrl+C tramite {@link Robot} (copia negli appunti). */
       public static void simulaCtrlC() {
        try {
            Robot robot = new Robot();

            // Preme Ctrl
            robot.keyPress(KeyEvent.VK_CONTROL);
            // Preme C
            robot.keyPress(KeyEvent.VK_C);

            // Rilascia C
            robot.keyRelease(KeyEvent.VK_C);
            // Rilascia Ctrl
            robot.keyRelease(KeyEvent.VK_CONTROL);

           // System.out.println("Simulato Ctrl+C");

        } catch (AWTException e) {
            e.printStackTrace();
        }
    }  
        
              /** Simula la pressione della combinazione di tasti Ctrl+V tramite {@link Robot} (incolla dagli appunti). */
              public static void simulaCtrlV() {
        try {
            Robot robot = new Robot();
            robot.keyPress(KeyEvent.VK_CONTROL);
            robot.keyPress(KeyEvent.VK_V);
            robot.keyRelease(KeyEvent.VK_V);
            robot.keyRelease(KeyEvent.VK_CONTROL);

        } catch (AWTException e) {
            e.printStackTrace();
        }
    }  
    
    /**
     * Verifica se un movimento di deposito/prelievo può essere classificato manualmente dall'utente: deve
     * essere di tipo {@code DC}/{@code PC} (crypto, con la relativa moneta non scam) oppure, se richiesto
     * tramite {@code VediFIAT}, di tipo {@code DF}/{@code PF} (fiat); in ogni caso non deve essere un
     * movimento generato automaticamente (campo 22 diverso da {@code "AU"}).
     * @param ID identificativo del movimento (se {@code null}, viene ricavato da {@code v[0]})
     * @param v riga di movimento grezza (se {@code null}, viene recuperata da {@link Principale#MappaCryptoWallet} tramite {@code ID})
     * @param VediFIAT se {@code true}, considera classificabili anche i movimenti fiat
     * @return {@code true} se il movimento è classificabile
     */
    public static boolean isDepositoPrelievoClassificabile(String ID,String v[],boolean VediFIAT){
        //posso passare alla funzione sia l'ID della transazione sia la transazione per intero o entrambe
        //I depositi classificabili sono quelli di tipo DC e PC che non sono movimenti artificiali
        //il movimento inoltre non deve contemplare token scam
        if (ID==null)ID=v[0];
        String TipoMovimento=ID.split("_")[4].trim();
        if(v==null) v=Principale.MappaCryptoWallet.get(ID);
        
        //In questa parte considero il movimento ok se è per crypto e se è di fiat ma solo se il booleano è a true
        //Set<String> movimentiCrypto = Set.of("DC", "PC");
        Set<String> movimentiFiat = Set.of("DF", "PF");
        boolean tipoMovimentoOK
                = TipoMovimento != null//il movimento non deve essere null
                &&
                (
                (TipoMovimento.equalsIgnoreCase("DC")&&!Funzioni.isSCAM(v[11]))//può essere DC e non scam
                || (TipoMovimento.equalsIgnoreCase("PC")&&!Funzioni.isSCAM(v[8]))//può essere PC e non scam
                || (VediFIAT && movimentiFiat.contains(TipoMovimento.toUpperCase()))//può essere fiat se espressamente richiesto
                )&& 
                v[22]!=null&&!v[22].equalsIgnoreCase("AU")//non deve essere un movimento automaticamente generato
                
                ;
        return tipoMovimentoOK;

    }         
              
              
    /** Testo della voce di menu che conferma a zero i movimenti senza prezzo (le voci si trovano per testo). */
    public static final String POPUP_VOCE_PREZZO_ZERO = "Conferma che il token non ha prezzo (valorizza a Zero)";

    /**
     * Testo della voce di menu che marca come SCAM i token dei depositi e prelievi selezionati, con le stesse
     * regole del pulsante "Identifica come SCAM" di Depositi e Prelievi (le voci si trovano per testo).
     */
    public static final String POPUP_VOCE_TOKEN_SCAM = "Identifica il token come SCAM";

    /**
     * Vero se fra i movimenti selezionati c'è almeno un deposito o prelievo cripto ({@code DC}/{@code PC}) non
     * ancora classificato: solo quelli possono diventare SCAM. Gira a ogni clic destro, quindi guarda solo la
     * selezione: gli altri controlli (indirizzo e rete, token già SCAM, valorizzato) li fa la marcatura e
     * il riepilogo ne spiega l'esito.
     */
    public static boolean isTokenMarcabileScam(List<String> IDs) {
        if (IDs == null) return false;
        for (String ID : IDs) {
            String[] v = ID == null ? null : Principale.MappaCryptoWallet.get(ID);
            if (v == null) continue;
            String[] parti = ID.split("_");
            if (parti.length < 5) continue;
            String Tipo = parti[4];
            String Nome = Tipo.equalsIgnoreCase("PC") ? v[8] : Tipo.equalsIgnoreCase("DC") ? v[11] : null;
            if (Nome != null && !Nome.isBlank() && (v[18] == null || v[18].isBlank())) return true;
        }
        return false;
    }

    /** Testo della voce di menu che rifà la ricerca del prezzo sui movimenti selezionati, token KO compresi. */
    public static final String POPUP_VOCE_RICALCOLA_PREZZI = "Ricalcola Prezzi";

    /** Testi delle voci del menu contestuale per le commissioni collegate (vedi {@link Principale_CommissioniCollegate}) */
    public static final String POPUP_VOCE_COLLEGA_COMMISSIONI = "Collega commissioni ai movimenti";
    /** Voce del menu contestuale che seleziona tutte le righe che la tabella mostra, cioe' quelle che passano i filtri. */
    public static final String POPUP_VOCE_SELEZIONA_VISIBILI = "Seleziona tutte le righe visibili";
    public static final String POPUP_VOCE_SCOLLEGA_COMMISSIONI = "Scollega commissioni";

    /**
     * Voci del menu contestuale dei movimenti che operano su <b>un solo</b> movimento e vanno quindi
     * disattivate quando la selezione ne contiene più di uno.
     *
     * <p>Le stringhe devono corrispondere <b>esattamente</b> al testo delle voci, perché
     * {@link #PopUp_disabilitaMenuDatesto} confronta le etichette: una stringa sbagliata non produce
     * nessun errore, semplicemente non disabilita nulla. È già accaduto con "Chiedi a IA", scritta così
     * qui dentro mentre la voce di menu si chiama "Chiedi all'IA", e quindi mai disabilitata. La
     * corrispondenza è verificata da {@code PopUpMenuVociSingoloMovimentoTest} contro {@code Principale.form}.</p>
     */
    public static final List<String> POPUP_VOCI_SOLO_SINGOLO_MOVIMENTO = List.of(
            "Copia ID Transazione",
            "Modifica Movimento",
            "Mostra LiFo Transazione",
            "Chiedi all'IA",
            "Apri documento di origine",
            "Modifica Prezzo",
            "Dettagli Movimento",
            Principale_ConversioneNFT.VOCE_MENU);

    /**
     * Voci del menu dei movimenti che <b>cambiano</b> i movimenti. I profili ridotti
     * ({@link ProfiloMenuMovimenti}) nascondono queste e lasciano le altre: una voce nuova che modifica va
     * aggiunta qui, altrimenti comparirebbe anche nei dialoghi di sola consultazione.
     * {@code PopUpMenuVociSingoloMovimentoTest} verifica che ogni voce del form stia qui o in
     * {@link #POPUP_VOCI_CONSULTAZIONE}.
     */
    public static final List<String> POPUP_VOCI_MODIFICA = List.of(
            "Modifica Movimento",
            "Classifica Movimento",
            "Elimina Movimento",
            "Modifica Prezzo",
            POPUP_VOCE_RICALCOLA_PREZZI,
            POPUP_VOCE_PREZZO_ZERO,
            "Separa in Deposito/Prelievo",
            "Crea movimento di scambio da Deposito/Prelievo",
            "Unisci movimenti omogenei (somma quantità)",
            POPUP_VOCE_COLLEGA_COMMISSIONI,
            POPUP_VOCE_SCOLLEGA_COMMISSIONI,
            "Modifica Note",
            "Cambia Tipologia Reward",
            POPUP_VOCE_TOKEN_SCAM,
            Principale_Derivati.VOCE_MENU,
            Principale_DerivatiMarcatura.VOCE_MENU,
            Principale_RientroMargine.VOCE_MENU,
            Principale_ConversioneNFT.VOCE_MENU,
            "Trasla Orario");

    /** Voci del menu dei movimenti che non cambiano niente: restano in tutti i profili. */
    public static final List<String> POPUP_VOCI_CONSULTAZIONE = List.of(
            "Dettagli Movimento",
            "Mostra LiFo Transazione",
            "Apri documento di origine",
            Principale_Derivati.VOCE_RIEPILOGO,
            Principale_GiroMovimento.VOCE_MENU,
            "Chiedi all'IA",
            "Copia ID Transazione",
            "Copia selezione",
            "Incolla",
            POPUP_VOCE_SELEZIONA_VISIBILI,
            "Esporta Tabella in Excel");

    /**
     * Quali voci del menu dei movimenti mostra una finestra. Il menu è uno solo, quello di {@code Principale},
     * aperto anche dalle altre finestre con {@code Principale.ApriMenuMovimenti}.
     */
    public enum ProfiloMenuMovimenti {
        /** Tutte le voci: le tabelle della finestra principale, il LiFo, i fallimenti. */
        COMPLETO,
        /**
         * Solo le voci che non cambiano i movimenti: i dialoghi in cui una modifica a metà lavoro sarebbe
         * pericolosa (la classificazione) o in cui la finestra resterebbe vecchia, e il LiFo quando un dialogo
         * modale è aperto sotto.
         */
        CONSULTAZIONE,
        /**
         * Il dettaglio di un movimento: consultazione più prezzo e note, che il dettaglio sa rileggere. Niente
         * "Dettagli Movimento", che riaprirebbe lo stesso dettaglio sopra se stesso.
         */
        DETTAGLIO_MOVIMENTO,
        /**
         * Il dettaglio aperto da una finestra in sola consultazione (la classificazione, un LiFo aperto da un dialogo
         * modale): nessuna voce che modifica, come la finestra da cui viene. Anche i suoi pulsanti di modifica sono spenti.
         */
        DETTAGLIO_SOLA_LETTURA;

        /** @return vero se la voce con questa etichetta va mostrata nel profilo */
        public boolean Mostra(String voce) {
            if (voce == null || this == COMPLETO) return true;
            if (this == DETTAGLIO_MOVIMENTO || this == DETTAGLIO_SOLA_LETTURA) {
                if (voce.equalsIgnoreCase("Dettagli Movimento")) return false;
            }
            if (this == DETTAGLIO_MOVIMENTO) {
                if (voce.equalsIgnoreCase("Modifica Prezzo") || voce.equalsIgnoreCase("Modifica Note")) return true;
            }
            return POPUP_VOCI_MODIFICA.stream().noneMatch(voce::equalsIgnoreCase);
        }

        /**
         * @return vero se un dettaglio aperto da un menu con questo profilo deve essere in sola lettura: una finestra
         *         che non lascia modificare non deve farlo fare passando dal dettaglio
         */
        public boolean DettaglioInSolaLettura() {
            return this == CONSULTAZIONE || this == DETTAGLIO_SOLA_LETTURA;
        }
    }

    /**
     * Mostra o nasconde le voci secondo il profilo. Le categorie (sottomenu di primo livello) le decide dopo
     * {@link #PopUp_SistemaCategorieESeparatori}, in base alle voci rimaste visibili.
     */
    public static void PopUp_ApplicaProfilo(JPopupMenu popupMenu, ProfiloMenuMovimenti profilo) {
        for (JMenuItem item : PopUp_getAllMenuItems(popupMenu)) {
            if (item instanceof JMenu && item.getParent() == popupMenu) continue;
            item.setVisible(profilo.Mostra(item.getText()));
        }
    }

    /**
     * Vero se è visibile un dialogo modale. Chi apre il menu dei movimenti da una finestra che i dialoghi modali
     * non bloccano (il LiFo) lo usa per ridursi alla consultazione: una modifica partita da lì cambierebbe i
     * movimenti sotto il dialogo aperto.
     */
    public static boolean DialogoModaleAperto() {
        for (java.awt.Window w : java.awt.Window.getWindows()) {
            if (w instanceof java.awt.Dialog d && d.isShowing() && d.isModal()) return true;
        }
        return false;
    }

    /**
     * Vero se "Seleziona tutte le righe visibili" ha senso sulla tabella: serve la selezione multipla e almeno due righe nella
     * <b>vista</b> (le righe nascoste dai filtri non contano, {@code JTable.selectAll()} non le prende).
     */
    public static boolean PuoSelezionareTutteLeRighe(JTable tabella) {
        return tabella.getSelectionModel().getSelectionMode() != javax.swing.ListSelectionModel.SINGLE_SELECTION
                && tabella.getRowCount() > 1;
    }

    /**
     * Gestisce l'apertura del menu contestuale (tasto destro) su una tabella o campo di testo, abilitando o
     * disabilitando le singole voci in base al contesto: se non è passato un ID movimento disabilita tutte le
     * voci relative al movimento; altrimenti le abilita e regola "Classifica Movimento" in base a
     * {@link #isDepositoPrelievoClassificabile} e "Cambia Tipologia Reward" in base al tipo di movimento.
     * Distingue inoltre tra origine tabella (mostra "Esporta Tabella in Excel" e "Seleziona tutte le righe visibili")
     * e campo di testo (mostra "Incolla"): le voci dell'altro caso si nascondono, non si ingrigiscono.
     * Alla fine {@link #PopUp_SistemaCategorieESeparatori} ingrigisce le categorie senza voci attive.
     * Le voci elencate in {@link #POPUP_VOCI_SOLO_SINGOLO_MOVIMENTO} vengono infine disattivate se la
     * selezione contiene più di un movimento.
     * @param c componente rispetto a cui posizionare il menu
     * @param e evento del mouse che ha aperto il menu
     * @param pop il menu contestuale da configurare e mostrare
     * @param ID identificativo del movimento selezionato, oppure {@code null} se nessuno
     */
    public static void PopUpMenu(Component c, java.awt.event.MouseEvent e, JPopupMenu pop,String ID) {
        //if (e.isPopupTrigger()) {
            if (e.getButton() == MouseEvent.BUTTON3) {
            //Component focusedComponent = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
            //salvo l'ID passato dalla funzione, servirà nel caso in cui prema su alcune funzioni
            Principale.PopUp_IDTrans=ID;
            Principale.PopUp_Component=c;
            //System.out.println(CDC_Grafica.PopUp_Component);
            Component C_chiamante=e.getComponent();
            //Il menu si aggancia al pannello radice della finestra, non alla finestra: con FlatLaf un menu agganciato
            //a un dialogo modale si chiudeva al clic del mouse senza eseguire la voce (da tastiera funzionava).
            //PopUp_Component resta la finestra, proprietaria dei dialoghi delle voci
            Component Invocante=PopUp_Invocante(c);
            Point Coordinata = MouseInfo.getPointerInfo().getLocation();
            SwingUtilities.convertPointFromScreen(Coordinata, Invocante);
            //Se non passo l'id della transazione ingrigisco il tasto dettaglio movimento
            if (ID==null)
            {
                PopUp_disabilitaMenuDatesto(pop,"Dettagli Movimento");
                PopUp_disabilitaMenuDatesto(pop,"Modifica Movimento");
                PopUp_disabilitaMenuDatesto(pop,"Elimina Movimento");
                PopUp_disabilitaMenuDatesto(pop,"Classifica Movimento");
                PopUp_disabilitaMenuDatesto(pop,"Copia ID Transazione");
                PopUp_disabilitaMenuDatesto(pop,"Modifica Prezzo");
                PopUp_disabilitaMenuDatesto(pop,"Modifica Note");
                PopUp_disabilitaMenuDatesto(pop,"Cambia Tipologia Reward");
                PopUp_disabilitaMenuDatesto(pop,POPUP_VOCE_TOKEN_SCAM);
                PopUp_disabilitaMenuDatesto(pop,Principale_Derivati.VOCE_MENU);
                PopUp_disabilitaMenuDatesto(pop,Principale_Derivati.VOCE_RIEPILOGO);
                PopUp_disabilitaMenuDatesto(pop,Principale_GiroMovimento.VOCE_MENU);
                PopUp_disabilitaMenuDatesto(pop,Principale_DerivatiMarcatura.VOCE_MENU);
                PopUp_disabilitaMenuDatesto(pop,Principale_RientroMargine.VOCE_MENU);
                PopUp_disabilitaMenuDatesto(pop,"Mostra LiFo Transazione");
                PopUp_disabilitaMenuDatesto(pop,"Separa in Deposito/Prelievo");
                PopUp_disabilitaMenuDatesto(pop,"Crea movimento di scambio da Deposito/Prelievo");
                PopUp_disabilitaMenuDatesto(pop,"Chiedi all'IA");
                PopUp_disabilitaMenuDatesto(pop,"Apri documento di origine");
                PopUp_disabilitaMenuDatesto(pop,POPUP_VOCE_PREZZO_ZERO);
                PopUp_disabilitaMenuDatesto(pop,POPUP_VOCE_RICALCOLA_PREZZI);
                PopUp_disabilitaMenuDatesto(pop,POPUP_VOCE_COLLEGA_COMMISSIONI);
                PopUp_disabilitaMenuDatesto(pop,POPUP_VOCE_SCOLLEGA_COMMISSIONI);

            }else{
                PopUp_abilitaMenuDaTesto(pop,"Dettagli Movimento");
                PopUp_abilitaMenuDaTesto(pop,"Modifica Movimento");
                PopUp_abilitaMenuDaTesto(pop,"Elimina Movimento");
                PopUp_abilitaMenuDaTesto(pop,"Copia ID Transazione");
                PopUp_abilitaMenuDaTesto(pop,"Modifica Prezzo");
                PopUp_abilitaMenuDaTesto(pop,"Modifica Note");
                PopUp_abilitaMenuDaTesto(pop,"Mostra LiFo Transazione");

                //"Chiedi a IA" costruisce la domanda sui dati del movimento: serve che il movimento ci sia
                //davvero, perché il popup è condiviso con tabelle le cui righe non sono movimenti
                if (Principale.MappaCryptoWallet.get(ID)!=null){
                    PopUp_abilitaMenuDaTesto(pop,"Chiedi all'IA");
                }else PopUp_disabilitaMenuDatesto(pop,"Chiedi all'IA");

                //"Apri documento di origine" ha senso solo se il movimento viene da un file ancora conservato:
                //i movimenti manuali non ne hanno uno, quelli importati prima di questa versione nemmeno, e un
                //backup ripristinato altrove può puntare a un id che qui non esiste. In tutti e tre i casi si
                //ingrigisce la voce, non si fallisce
                if (Principale.MappaCryptoWallet.get(ID)!=null
                        && DocumentiFonte.Apribile(Principale.MappaCryptoWallet.get(ID)[41])){
                    PopUp_abilitaMenuDaTesto(pop,"Apri documento di origine");
                }else PopUp_disabilitaMenuDatesto(pop,"Apri documento di origine");

                //Anche gli scambi nati dalla classificazione di una posizione di liquidità: la finestra offre solo l'annullamento
                if (isDepositoPrelievoClassificabile(ID, null,true)
                        || PosizioniLiquidita.Gruppo(Principale.MappaCryptoWallet.get(ID), Principale.MappaCryptoWallet) != null){//i FIAT: solo giroconto tra wallet
                   PopUp_abilitaMenuDaTesto(pop,"Classifica Movimento"); 
                }else PopUp_disabilitaMenuDatesto(pop,"Classifica Movimento");
                
                if(Principale_TipologiaReward.isReward(Principale.MappaCryptoWallet.get(ID)))
                    PopUp_abilitaMenuDaTesto(pop,"Cambia Tipologia Reward");
                else PopUp_disabilitaMenuDatesto(pop,"Cambia Tipologia Reward");

                //Token SCAM: agisce sull'intera selezione, serve almeno un deposito o prelievo cripto non classificato
                List<String> SelezioneScam = Principale.PopUp_IDTransSelezionati.isEmpty()
                        ? List.of(ID) : Principale.PopUp_IDTransSelezionati;
                if (isTokenMarcabileScam(SelezioneScam)) PopUp_abilitaMenuDaTesto(pop,POPUP_VOCE_TOKEN_SCAM);
                else PopUp_disabilitaMenuDatesto(pop,POPUP_VOCE_TOKEN_SCAM);

                //"Classifica come derivato": basta che uno dei movimenti selezionati sia marcato come derivato,
                //l'anteprima dice poi quali si classificano e quali no
                boolean ConDerivati = Principale_Derivati.VoceAttiva(Principale.MappaCryptoWallet.get(ID));
                for (String IDSel : Principale.PopUp_IDTransSelezionati) {
                    if (ConDerivati) break;
                    ConDerivati = Principale_Derivati.VoceAttiva(Principale.MappaCryptoWallet.get(IDSel));
                }
                if (ConDerivati) PopUp_abilitaMenuDaTesto(pop,Principale_Derivati.VOCE_MENU);
                else PopUp_disabilitaMenuDatesto(pop,Principale_Derivati.VOCE_MENU);

                //"Marca come derivato": sempre attiva su una selezione, l'anteprima dice quali movimenti le configurazioni riconoscono
                PopUp_abilitaMenuDaTesto(pop,Principale_DerivatiMarcatura.VOCE_MENU);

                //Riepilogo della posizione: solo su un movimento di contratto o di margine, di cui si ricava la posizione
                if (Principale_Derivati.RiepilogoDisponibile(Principale.MappaCryptoWallet.get(ID))) PopUp_abilitaMenuDaTesto(pop,Principale_Derivati.VOCE_RIEPILOGO);
                else PopUp_disabilitaMenuDatesto(pop,Principale_Derivati.VOCE_RIEPILOGO);

                //Giro del movimento: su un movimento solo. Nessun calcolo qui (gira a ogni clic destro): lo fa il dialogo
                if (Principale.PopUp_IDTransSelezionati.size() <= 1) PopUp_abilitaMenuDaTesto(pop,Principale_GiroMovimento.VOCE_MENU);
                else PopUp_disabilitaMenuDatesto(pop,Principale_GiroMovimento.VOCE_MENU);

                //Abbinamento del rientro del margine (posizione aperta con la 1.0.66): solo su un rientro ancora da classificare
                if (Principale_RientroMargine.VoceAttiva(Principale.MappaCryptoWallet.get(ID))) PopUp_abilitaMenuDaTesto(pop,Principale_RientroMargine.VOCE_MENU);
                else PopUp_disabilitaMenuDatesto(pop,Principale_RientroMargine.VOCE_MENU);

                //Divisione di un NFT per numero del token: solo su un movimento con un NFT per contratto (IdentitaNFT)
                if (Principale_ConversioneNFT.VoceAttiva(Principale.MappaCryptoWallet.get(ID))) PopUp_abilitaMenuDaTesto(pop,Principale_ConversioneNFT.VOCE_MENU);
                else PopUp_disabilitaMenuDatesto(pop,Principale_ConversioneNFT.VOCE_MENU);

                //Separazione: solo su selezione singola di un movimento che coinvolge due monete
                if (Principale.PopUp_IDTransSelezionati.size()==1
                        && Principale_Movimenti_SeparaUnisci.isSeparabileInDepositoPrelievo(ID)){
                    PopUp_abilitaMenuDaTesto(pop,"Separa in Deposito/Prelievo");
                }else PopUp_disabilitaMenuDatesto(pop,"Separa in Deposito/Prelievo");

                //Fusione: solo su due movimenti non classificati (un deposito e un prelievo) fondibili
                if (Principale_Movimenti_SeparaUnisci.isUnibileInScambio(Principale.PopUp_IDTransSelezionati)){
                    PopUp_abilitaMenuDaTesto(pop,"Crea movimento di scambio da Deposito/Prelievo");
                }else PopUp_disabilitaMenuDatesto(pop,"Crea movimento di scambio da Deposito/Prelievo");

                //"Conferma che il token non ha prezzo": solo se TUTTI i movimenti selezionati sono senza
                //prezzo. Agisce sull'intera selezione, quindi non sta fra le voci a movimento singolo
                if (Principale_Movimenti_PrezzoZero.isConfermabile(Principale.PopUp_IDTransSelezionati)){
                    PopUp_abilitaMenuDaTesto(pop,POPUP_VOCE_PREZZO_ZERO);
                }else PopUp_disabilitaMenuDatesto(pop,POPUP_VOCE_PREZZO_ZERO);

                //"Ricalcola Prezzi": agisce sull'intera selezione (non è fra le voci a movimento singolo) e
                //serve almeno un movimento a cui il prezzo si possa rifare
                if (Principale_Movimenti_RicalcolaPrezzi.isRicalcolabile(Principale.PopUp_IDTransSelezionati)){
                    PopUp_abilitaMenuDaTesto(pop,POPUP_VOCE_RICALCOLA_PREZZI);
                }else PopUp_disabilitaMenuDatesto(pop,POPUP_VOCE_RICALCOLA_PREZZI);

                //Commissioni collegate: agiscono sull'intera selezione. Collegare richiede almeno una
                //commissione e un altro movimento, scollegare almeno una riga gia' collegata
                List<String> SelezioneCommissioni = Principale.PopUp_IDTransSelezionati.isEmpty()
                        ? List.of(ID) : Principale.PopUp_IDTransSelezionati;
                if (Principale_CommissioniCollegate.isCollegabile(SelezioneCommissioni)){
                    PopUp_abilitaMenuDaTesto(pop,POPUP_VOCE_COLLEGA_COMMISSIONI);
                }else PopUp_disabilitaMenuDatesto(pop,POPUP_VOCE_COLLEGA_COMMISSIONI);
                if (Principale_CommissioniCollegate.isScollegabile(SelezioneCommissioni)){
                    PopUp_abilitaMenuDaTesto(pop,POPUP_VOCE_SCOLLEGA_COMMISSIONI);
                }else PopUp_disabilitaMenuDatesto(pop,POPUP_VOCE_SCOLLEGA_COMMISSIONI);

                //Voci che hanno senso su un solo movimento: su selezione multipla vanno disattivate, perché
                //lavorano tutte sul solo PopUp_IDTrans (la prima riga selezionata) e darebbero all'utente
                //l'impressione di agire su tutta la selezione. Il blocco sta in fondo di proposito: deve
                //vincere sulle abilitazioni fatte sopra. Non c'è un ramo "else" da scrivere perché la
                //riabilitazione la fanno già le PopUp_abilitaMenuDaTesto all'inizio di questo stesso ramo
                //("Chiedi all'IA" compresa, dentro il controllo sulla presenza del movimento)
                if (Principale.PopUp_IDTransSelezionati.size()>1){
                    for (String voce : POPUP_VOCI_SOLO_SINGOLO_MOVIMENTO){
                        PopUp_disabilitaMenuDatesto(pop,voce);
                    }
                }
            }
            
            //Se è una tabella mi comporto in questo modo
            if (C_chiamante instanceof JTable table)
            {                
                int row = table.getSelectedRow();
                if (row == -1) return;
                PopUp_mostraMenuDaTesto(pop,"Incolla",false);
                PopUp_mostraMenuDaTesto(pop,"Esporta Tabella in Excel",true);
                PopUp_abilitaMenuDaTesto(pop,"Esporta Tabella in Excel");
                PopUp_mostraMenuDaTesto(pop,POPUP_VOCE_SELEZIONA_VISIBILI,true);
                if (PuoSelezionareTutteLeRighe(table)) PopUp_abilitaMenuDaTesto(pop,POPUP_VOCE_SELEZIONA_VISIBILI);
                else PopUp_disabilitaMenuDatesto(pop,POPUP_VOCE_SELEZIONA_VISIBILI);
                Principale.PopUp_Tabella=table;
                PopUp_SistemaCategorieESeparatori(pop);
                pop.show(Invocante, Coordinata.x, Coordinata.y);
            }
            else if (C_chiamante instanceof JTextField)
            {
                PopUp_mostraMenuDaTesto(pop,"Incolla",true);
                PopUp_abilitaMenuDaTesto(pop,"Incolla");
                PopUp_mostraMenuDaTesto(pop,"Esporta Tabella in Excel",false);
                PopUp_mostraMenuDaTesto(pop,POPUP_VOCE_SELEZIONA_VISIBILI,false);
                PopUp_SistemaCategorieESeparatori(pop);
                pop.show(Invocante, Coordinata.x, Coordinata.y);
                Principale.PopUp_Tabella=null;
            }
            //Se è un campo di testo in quest'altro



        }
    }

    /**
     * Il componente a cui agganciare un menu contestuale aperto "su una finestra": il suo pannello radice. Con FlatLaf
     * un {@link JPopupMenu} mostrato con la finestra stessa come invocante, se la finestra è un dialogo modale, si chiude
     * al clic del mouse su una voce senza eseguirla (la tastiera invece funziona). Un componente che non è una finestra
     * resta quello che è.
     */
    static Component PopUp_Invocante(Component c) {
        return c instanceof javax.swing.RootPaneContainer r && r.getRootPane() != null ? r.getRootPane() : c;
    }
    
    
    /**
     * Verifica se una stringa rappresenta un valore decimale diverso da zero.
     * @param valore stringa da valutare
     * @return {@code true} se {@code valore} è un {@link BigDecimal} valido e diverso da zero, {@code false} altrimenti (incluso il caso di stringa non numerica)
     */
    public static boolean isBigDecimalNonZero(String valore) {
    try {
        return new BigDecimal(valore).compareTo(BigDecimal.ZERO) != 0;
    } catch (Exception e) {
        return false;
    }
}

    /**
     * Verifica se una quantità è negativa, cioè se rappresenta un movimento in <b>uscita</b>.
     *
     * <p>Nasce dalla correzione <b>M7</b> (vedi {@code Documentazione/Analisi_Bug_Criticita.md}): in tutto
     * il programma la direzione di un movimento veniva dedotta cercando un trattino <i>in qualunque
     * posizione</i> della stringa ({@code Qta.contains("-")}). Una quantità <b>positiva</b> scritta in
     * notazione scientifica con esponente negativo ({@code 2.5E-9}, tipica dei token con molti decimali e
     * prodotta spontaneamente da {@code BigDecimal.toString()}) contiene un trattino e veniva quindi
     * scambiata per una quantità in uscita, rovesciando la classificazione del movimento.</p>
     *
     * <p>Per i valori <b>non numerici</b> viene mantenuto il vecchio comportamento testuale, in modo che
     * la correzione cambi esito soltanto nel caso che intende correggere e non introduca differenze su
     * dati malformati.</p>
     *
     * @param valore quantità da valutare
     * @return {@code true} se la quantità è negativa; {@code false} se è positiva, nulla o {@code null}
     */
    public static boolean isNegativo(String valore) {
        if (valore == null) return false;
        if (!isNumeric(valore, false)) return valore.contains("-");
        return new BigDecimal(valore).signum() < 0;
    }

    /**
     * La quantità senza il segno iniziale ({@code -} o {@code +}), il resto del testo invariato. Da usare al posto di
     * {@code replace("-","")}, che su una quantità in notazione scientifica toglie anche il meno dell'esponente:
     * {@code 1.5E-8} diventava {@code 1.5E8} (bug M7, punti rimasti corretti il 2026-12-08 come B18).
     * @param Qta la quantità, anche non numerica
     * @return la quantità senza segno iniziale, {@code null} se {@code Qta} è {@code null}
     */
    public static String TogliSegno(String Qta) {
        if (Qta == null) return null;
        String v = Qta.trim();
        if (v.startsWith("-") || v.startsWith("+")) v = v.substring(1).trim();
        return v;
    }

    /**
     * Confronta due versioni "punteggiate" (es. {@code "1.0.65"} vs {@code "1.0.64"}), numero per
     * numero da sinistra a destra. Le versioni possono avere un numero diverso di segmenti (es.
     * {@code "1.0.58.03"}): i segmenti mancanti valgono 0.
     * @return negativo se {@code a < b}, zero se uguali, positivo se {@code a > b}
     */
    public static int ConfrontaVersioni(String a, String b) {
        String[] pa = (a == null ? "" : a.trim()).split("\\.");
        String[] pb = (b == null ? "" : b.trim()).split("\\.");
        int n = Math.max(pa.length, pb.length);
        for (int i = 0; i < n; i++) {
            int va = i < pa.length ? numeroSegmentoVersione(pa[i]) : 0;
            int vb = i < pb.length ? numeroSegmentoVersione(pb[i]) : 0;
            if (va != vb) return Integer.compare(va, vb);
        }
        return 0;
    }

    private static int numeroSegmentoVersione(String segmento) {
        try {
            return Integer.parseInt(segmento.trim());
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    /**
     * {@code true} se la versione dell'applicazione in esecuzione ({@code versioneApp}) è sufficiente
     * per una funzionalità che richiede almeno {@code versioneMinima}. Una {@code versioneMinima} vuota
     * non pone alcun vincolo (sempre {@code true}); una {@code versioneApp} non interpretabile (es.
     * {@code "sconosciuta"}, build senza il filtering Maven di {@code version.properties}) non blocca
     * per prudenza — vedi {@code VarStatiche.leggiVersione} — ma la libera scelta è di chi chiama.
     */
    public static boolean VersioneAppAlmeno(String versioneApp, String versioneMinima) {
        if (versioneMinima == null || versioneMinima.isBlank()) return true;
        if (versioneApp == null || versioneApp.isBlank() || !Character.isDigit(versioneApp.trim().charAt(0))) return true;
        return ConfrontaVersioni(versioneApp, versioneMinima) >= 0;
    }

    /**
     * Riduce una credenziale (chiave API, secret, passphrase) alla forma abbreviata da usare nei log:
     * le prime quattro cifre seguite da puntini. Serve a poter riconoscere <i>quale</i> credenziale sia
     * in gioco senza scriverla per intero nei file di log, che possono essere allegati a una segnalazione.
     * @param credenziale credenziale da mascherare
     * @return la credenziale abbreviata, o {@code "(vuota)"} se non è valorizzata
     */
    public static String MascheraCredenziale(String credenziale) {
        if (credenziale == null || credenziale.isBlank()) return "(vuota)";
        if (credenziale.length() <= 4) return "…";
        return credenziale.substring(0, 4) + "…";
    }

    /**
     * Verifica se un clic del mouse su una tabella è avvenuto su una riga già presente nella selezione corrente
     * (utile per decidere se un click destro deve preservare una selezione multipla esistente).
     * @param table tabella su cui è avvenuto il clic
     * @param e evento del mouse
     * @return {@code true} se la riga cliccata è tra quelle selezionate, {@code false} se il clic è fuori da ogni riga o su una riga non selezionata
     */
    public static boolean PopUp_ClickInternoASelezione(JTable table,java.awt.event.MouseEvent e){
        int clickedRow = table.rowAtPoint(e.getPoint());
        if (clickedRow == -1) return false; // clic fuori da qualsiasi riga

        // Ottieni tutte le righe attualmente selezionate
        int[] selectedRows = table.getSelectedRows();

        // Verifica se la riga cliccata è tra quelle selezionate
        for (int row : selectedRows) {
            if (row == clickedRow) {
                //Trovato riga selezionata
                return true;
            }
        }
        return false;
    }
    
    
        /**
         * Le voci si cercano anche dentro i sottomenu: le voci del menu dei movimenti sono raggruppate in
         * sottomenu (Analizza, Prezzi...), e una ricerca sul solo primo livello lascerebbe le voci spostate
         * sempre nello stato dell'ultima apertura, senza alcun errore.
         * @param popupMenu il menu contestuale da esaminare
         * @return la lista di tutti i {@link JMenuItem} contenuti in {@code popupMenu}, sottomenu compresi
         *         (il {@link JMenu} stesso e le sue voci)
         */
        public static List<JMenuItem> PopUp_getAllMenuItems(JPopupMenu popupMenu) {
        List<JMenuItem> items = new ArrayList<>();
        PopUp_AggiungiVoci(popupMenu.getComponents(), items);
        return items;
    }

    private static void PopUp_AggiungiVoci(Component[] componenti, List<JMenuItem> items) {
        for (Component comp : componenti) {
            if (comp instanceof JMenuItem voce) {
                items.add(voce);
                if (voce instanceof JMenu sottomenu) PopUp_AggiungiVoci(sottomenu.getMenuComponents(), items);
            }
        }
    }

    /**
     * Mostra o nasconde la voce il cui testo corrisponde (case-insensitive) a quello indicato. Serve per le
     * voci che dipendono dal tipo di componente (tabella o campo di testo) e non dalla selezione: quelle non
     * hanno mai senso nell'altro caso, e ingrigite allungherebbero soltanto il menu.
     */
    public static void PopUp_mostraMenuDaTesto(JPopupMenu popupMenu, String testo, boolean visibile) {
        for (JMenuItem item : PopUp_getAllMenuItems(popupMenu)) {
            if (item.getText() != null && item.getText().equalsIgnoreCase(testo)) {
                item.setVisible(visibile);
            }
        }
    }

    /**
     * Ultimo passo prima di mostrare il menu. Ogni sottomenu di <b>primo livello</b> è una categoria di voci:
     * sparisce quando un profilo ha nascosto tutte le sue voci e si ingrigisce quando nessuna sua voce visibile
     * è attiva, così non si apre un sottomenu vuoto o tutto grigio.
     * Un sottomenu riempito di dati come "Chiedi all'IA" va quindi messo dentro una categoria, non al primo
     * livello: le sue voci sono sempre attive e la regola annullerebbe la disattivazione fatta per testo.
     * Poi si nascondono i separatori rimasti all'inizio, in fondo o accostati dopo le voci nascoste, sia nel menu
     * sia dentro le categorie.
     */
    static void PopUp_SistemaCategorieESeparatori(JPopupMenu popupMenu) {
        for (Component comp : popupMenu.getComponents()) {
            if (comp instanceof JMenu categoria) {
                PopUp_SistemaSeparatori(categoria.getMenuComponents());
                boolean visibile = false, attiva = false;
                for (Component figlio : categoria.getMenuComponents()) {
                    if (figlio instanceof JMenuItem voce && voce.isVisible()) {
                        visibile = true;
                        if (voce.isEnabled()) attiva = true;
                    }
                }
                categoria.setVisible(visibile);
                categoria.setEnabled(attiva);
            }
        }
        PopUp_SistemaSeparatori(popupMenu.getComponents());
    }

    private static void PopUp_SistemaSeparatori(Component[] componenti) {
        Component separatoreInSospeso = null;
        boolean vocePrecedente = false;
        for (Component comp : componenti) {
            if (comp instanceof JSeparator) {
                comp.setVisible(vocePrecedente);
                if (vocePrecedente) separatoreInSospeso = comp;
                vocePrecedente = false;
            } else if (comp.isVisible()) {
                vocePrecedente = true;
                separatoreInSospeso = null;
            }
        }
        if (separatoreInSospeso != null) separatoreInSospeso.setVisible(false);
    }
    
    
    /**
     * Disabilita, all'interno di un menu contestuale, la voce il cui testo corrisponde (case-insensitive) a quello indicato.
     * @param popupMenu il menu contestuale da modificare
     * @param textToDisable testo della voce da disabilitare
     */
    public static void PopUp_disabilitaMenuDatesto(JPopupMenu popupMenu, String textToDisable) {
        for (JMenuItem item : PopUp_getAllMenuItems(popupMenu)) {
            if (item.getText() != null && item.getText().equalsIgnoreCase(textToDisable)) {
                item.setEnabled(false);
            }
        }
    }
        /**
         * Abilita, all'interno di un menu contestuale, la voce il cui testo corrisponde (case-insensitive) a quello indicato.
         * @param popupMenu il menu contestuale da modificare
         * @param textToDisable testo della voce da abilitare
         */
        public static void PopUp_abilitaMenuDaTesto(JPopupMenu popupMenu, String textToDisable) {
        for (JMenuItem item : PopUp_getAllMenuItems(popupMenu)) {
            if (item.getText() != null && item.getText().equalsIgnoreCase(textToDisable)) {
                item.setEnabled(true);
            }
        }
    }
   






        
        

        


/**
 * Permette di modificare il prezzo di una transazione usando AppDialog al posto di JOptionPane.
 *
 * <p>Il flusso è composto da queste fasi:</p>
 * <ol>
 *   <li>Se la data del movimento è disponibile, chiede se il prezzo verrà inserito in euro o in dollari.</li>
 *   <li>Recupera e mostra un prezzo automatico di supporto calcolato dal programma.</li>
 *   <li>Chiede il nuovo prezzo, valida che sia numerico e lo converte eventualmente in euro.</li>
 *   <li>Se il valore finale è 0.00, richiede una conferma esplicita prima di salvare.</li>
 * </ol>
 *
 * <p>In caso di annullamento o chiusura di uno dei dialog, il metodo restituisce {@code false}.</p>
 *
 * @param c componente parent del dialog
 * @param ID identificativo del movimento da modificare
 * @return {@code true} se il prezzo viene modificato, {@code false} se l'operazione viene annullata
 *         o se non si arriva a un valore valido
 */
public static boolean GUIModificaPrezzo(Component c, String ID) {

    // Recupero la transazione da modificare.
    String[] trans = Principale.MappaCryptoWallet.get(ID);

    // Prezzo attualmente memorizzato sul movimento.
    String prezzo = trans[15];

    // Data del movimento, usata sia per la UI sia per eventuali conversioni USD -> EUR.
    long dataPrezzo = FunzioniDate.ConvertiDatainLongMinuto(trans[1]);

    // =========================
    // PARTE 1: valuta di input
    // =========================
    String monRiferimento = "EURO";

    if (dataPrezzo != 0) {
        AppDialog.DialogResult valutaResult = AppDialog.builder(SwingUtilities.getWindowAncestor(c))
                .windowTitle("Moneta di riferimento")
                .bodyTitle("Valuta del prezzo")
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.INFO)
                .message("Indica se vuoi inserire il prezzo in EURO o in DOLLARI.")
                .details("""
                        Se scegli dollari, il prezzo verrà poi convertito in euro
                        usando il tasso di cambio della giornata di Banca d'Italia.
                        """)
                .action(AppDialog.DialogAction.builder("cancel", "Annulla")
                        .role(AppDialog.ActionRole.SECONDARY)
                        .build())
                .action(AppDialog.DialogAction.builder("euro", "EURO")
                        .role(AppDialog.ActionRole.PRIMARY)
                        .build())
                .action(AppDialog.DialogAction.builder("dollari", "DOLLARI")
                        .role(AppDialog.ActionRole.NEUTRAL)
                        .build())
                .showDialog();

        if (valutaResult == null) {
            return false;
        }

        String actionId = valutaResult.getActionId();
        if (actionId == null || "cancel".equals(actionId)) {
            return false;
        }

        if ("dollari".equals(actionId)) {
            monRiferimento = "DOLLARI";

            // Se il prezzo è già valorizzato, lo converto in dollari solo per
            // mostrarlo in modo coerente nel campo di input.
            if (prezzo != null) {
                String giorno = FunzioniDate.ConvertiDatadaLong(dataPrezzo);
                String val1Dollaro = Prezzi.CambioUSDEUR("1", giorno);

                prezzo = new BigDecimal(prezzo)
                        .divide(new BigDecimal(val1Dollaro), 2, RoundingMode.HALF_UP)
                        .toPlainString();
            }
        }
    }

    // ==============================================
    // PARTE 2: recupero del prezzo automatico
    // ==============================================
    c.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    String prezzoAuto = Prezzi.DammiPrezzoDaTransazione(trans, 2);
    if (prezzoAuto == null) {
        prezzoAuto = "0.00";
    }
    c.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));

    String messaggioInput = "Indica il prezzo in " + monRiferimento + " relativo alla transazione del " + trans[1] + ".";
    String dettagliInput = """
            Movimentazione: %s

            Il prezzo recuperato in automatico dal programma è pari a €%s.

            NB: il prezzo recuperato automaticamente potrebbe non coincidere con quello del CSV memorizzato nel programma.
            """.formatted(trans[6], prezzoAuto);

    // ======================================================
    // PARTE 3: input, validazione e conferma valore zero
    // ======================================================
    while (true) {
        AppDialog.DialogResult inputResult = AppDialog.builder(SwingUtilities.getWindowAncestor(c))
                .windowTitle("Modifica prezzo")
                .bodyTitle("Prezzo della transazione")
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.INFO)
                .message(messaggioInput)
                .details(dettagliInput)
                .inputField("Prezzo attuale in Euro : "+prezzo,prezzo)
                .inputColumns(18)
                .action(AppDialog.DialogAction.builder("cancel", "Annulla")
                        .role(AppDialog.ActionRole.SECONDARY)
                        .build())
                .action(AppDialog.DialogAction.builder("confirm", "Conferma")
                        .role(AppDialog.ActionRole.PRIMARY)
                        .build())
                .showDialog();

        if (inputResult == null) {
            return false;
        }

        String actionId = inputResult.getActionId();
        if (actionId == null || "cancel".equals(actionId)) {
            return false;
        }

        String prezz = inputResult.getInputValue();
        if (prezz == null) {
            return false;
        }

        // Uniformo il formato decimale.
        prezz = prezz.replace(",", ".").trim();

        // Se il valore non è numerico, mostro l'errore e ripropongo il dialog.
        if (!Principale.Funzioni_isNumeric(prezz, false)) {
            AppDialog.builder(SwingUtilities.getWindowAncestor(c))
                    .windowTitle("Valore non valido")
                    .showTitleInBody(false)
                    .theme()
                    .type(AppDialog.DialogType.WARNING)
                    .message("Attenzione, " + prezz + " non è un numero valido.")
                    .primaryAction("ok", "OK")
                    .showDialog();
            continue;
        }

        // Se l'utente ha inserito il valore in dollari, lo converto in euro.
        if (!"EURO".equals(monRiferimento)) {
            String giorno = FunzioniDate.ConvertiDatadaLong(dataPrezzo);
            prezz = Prezzi.CambioUSDEUR(prezz, giorno);
        }

        // Normalizzo il prezzo finale a due decimali.
        prezz = new BigDecimal(prezz)
                .setScale(2, RoundingMode.HALF_UP).abs()
                .toPlainString();

        // Se il prezzo finale è zero, richiedo conferma esplicita.
        if ("0.00".equals(prezz)) {
            AppDialog.DialogResult zeroResult = AppDialog.builder(SwingUtilities.getWindowAncestor(c))
                    .windowTitle("Conferma prezzo")
                    .bodyTitle("Prezzo a zero")
                    .showTitleInBody(true)
                    .theme()
                    .type(AppDialog.DialogType.WARNING)
                    .message("Attenzione: il prezzo del movimento è valorizzato a 0.00.")
                    .details("Confermi questo valore? Il movimento verrà considerato come valorizzato a zero.")
                    .action(AppDialog.DialogAction.builder("no", "No")
                            .role(AppDialog.ActionRole.SECONDARY)
                            .build())
                    .action(AppDialog.DialogAction.builder("yes", "Sì")
                            .role(AppDialog.ActionRole.DANGER)
                            .build())
                    .showDialog();

            if (zeroResult == null) {
                AppDialog.builder(SwingUtilities.getWindowAncestor(c))
                        .windowTitle("Operazione annullata")
                        .showTitleInBody(false)
                        .theme()
                        .type(AppDialog.DialogType.INFO)
                        .message("Operazione annullata.")
                        .primaryAction("ok", "OK")
                        .showDialog();
                return false;
            }

            String zeroActionId = zeroResult.getActionId();
            if (zeroActionId == null || "no".equals(zeroActionId)) {
                AppDialog.builder(SwingUtilities.getWindowAncestor(c))
                        .windowTitle("Operazione annullata")
                        .showTitleInBody(false)
                        .theme()
                        .type(AppDialog.DialogType.INFO)
                        .message("Operazione annullata.")
                        .primaryAction("ok", "OK")
                        .showDialog();
                return false;
            }

            if ("yes".equals(zeroActionId)) {
                //Una modifica a mano va nello storico, prima di scrivere sulla riga
                MovimentiStorico.AccodaPrimaDiModificare(trans, MovimentiStorico.OP_PREZZO);
                trans[15] = prezz;
                trans[32] = "SI";
                return true;
            }

            return false;
        }

        // Caso normale: salvo il prezzo e marco il movimento come modificato.
        //Una modifica a mano va nello storico, prima di scrivere sulla riga
        MovimentiStorico.AccodaPrimaDiModificare(trans, MovimentiStorico.OP_PREZZO);
        trans[15] = prezz;
        trans[32] = "SI";
        return true;
    }
}

        
        
        
        
        
        /**
 * Mostra una sequenza di dialog per modificare o inserire un prezzo associato
 * a una coppia di monete, utilizzando AppDialog al posto di JOptionPane.
 *
 * <p>Il flusso è composto da queste fasi:</p>
 * <ol>
 *   <li>Se la data del prezzo è disponibile, chiede se l'importo verrà inserito in euro o in dollari.</li>
 *   <li>Recupera un prezzo automatico di supporto sulla base delle monete e della data.</li>
 *   <li>Chiede il prezzo, valida che sia numerico e restituisce il valore finale in euro.</li>
 * </ol>
 *
 * <p>Se l'utente annulla o chiude uno dei dialog, il metodo restituisce {@code null}.</p>
 *
 * @param c componente parent del dialog
 * @param MU moneta di uscita o principale, può essere null
 * @param ME moneta di entrata o secondaria, può essere null
 * @param Prezzo prezzo iniziale da proporre nel campo input
 * @param DataPrezzo data del prezzo in formato long
 * @param Rete rete di riferimento usata per il recupero automatico del prezzo
 * @return il prezzo finale in euro come stringa, oppure {@code null} se l'operazione viene annullata
 */
public static String GUIModificaPrezzo(Component c, Moneta MU, Moneta ME, String Prezzo, long DataPrezzo, String Rete) {

    // Converto la data in formato testuale per mostrarla nel dialog.
    String dataString = FunzioniDate.ConvertiDatadaLongAlSecondo(DataPrezzo);

    // =========================
    // PARTE 1: valuta di input
    // =========================
    String monRiferimento = "EURO";

    if (DataPrezzo != 0) {
        AppDialog.DialogResult valutaResult = AppDialog.builder(SwingUtilities.getWindowAncestor(c))
                .windowTitle("Moneta di riferimento")
                .bodyTitle("Valuta del prezzo")
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.INFO)
                .message("Indica se vuoi inserire il prezzo in EURO o in DOLLARI.")
                .details("""
                        Se scegli dollari, il prezzo verrà poi convertito in euro
                        usando il tasso di cambio della giornata di Banca d'Italia.
                        """)
                .action(AppDialog.DialogAction.builder("cancel", "Annulla")
                        .role(AppDialog.ActionRole.SECONDARY)
                        .build())
                .action(AppDialog.DialogAction.builder("euro", "EURO")
                        .role(AppDialog.ActionRole.PRIMARY)
                        .build())
                .action(AppDialog.DialogAction.builder("dollari", "DOLLARI")
                        .role(AppDialog.ActionRole.NEUTRAL)
                        .build())
                .showDialog();

        if (valutaResult == null) {
            return null;
        }

        String actionId = valutaResult.getActionId();
        if (actionId == null || "cancel".equals(actionId)) {
            return null;
        }

        if ("dollari".equals(actionId)) {
            monRiferimento = "DOLLARI";

            // Se ho già un prezzo iniziale, lo converto in dollari solo per
            // mostrarlo correttamente nel campo input successivo.
            if (Prezzo != null) {
                String giorno = FunzioniDate.ConvertiDatadaLong(DataPrezzo);
                String val1Dollaro = Prezzi.CambioUSDEUR("1", giorno);

                Prezzo = new BigDecimal(Prezzo)
                        .divide(new BigDecimal(val1Dollaro), 2, RoundingMode.HALF_UP)
                        .toPlainString();
            }
        }
    }

    // ==============================================
    // PARTE 2: recupero del prezzo automatico
    // ==============================================
    c.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

    //Uscita e poi entrata, come vuole DammiPrezzoInfoTransazione (che sceglie l'entrata)
    Prezzi.InfoPrezzo IPT = Prezzi.DammiPrezzoInfoTransazione(MU, ME, DataPrezzo, Rete, "");

    if (ME == null) {
        ME = new Moneta();
        ME.Moneta = "";
    }

    if (MU == null) {
        MU = new Moneta();
        MU.Moneta = "";
    }

    BigDecimal bgPrezzoTot = new BigDecimal("0.00");
    if (IPT != null) {
        bgPrezzoTot = IPT.prezzoQta;
    }

    String prezzoAuto = "0.00";
    if (bgPrezzoTot != null) {
        prezzoAuto = bgPrezzoTot.toPlainString();
    }
    if (prezzoAuto == null) {
        prezzoAuto = "0.00";
    }

    c.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));

    // ==========================
    // PARTE 3: inserimento input
    // ==========================
    String messaggioInput = "Indica il prezzo in " + monRiferimento + " relativo alla transazione del " + dataString + ".";
    String dettagliInput = """
            Movimentazioni coinvolte: %s %s

            Il prezzo recuperato in automatico dal programma è pari a €%s.

            NB: il prezzo recuperato automaticamente potrebbe non coincidere con quello del CSV memorizzato nel programma.
            """.formatted(MU.Moneta, ME.Moneta, prezzoAuto);

    // Ripeto il dialog finché l'utente inserisce un numero valido oppure annulla.
    while (true) {
        AppDialog.DialogResult inputResult = AppDialog.builder(SwingUtilities.getWindowAncestor(c))
                .windowTitle("Modifica prezzo")
                .bodyTitle("Prezzo della transazione")
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.INFO)
                .message(messaggioInput)
                .details(dettagliInput)
                .inputField("Prezzo attuale in Euro : "+Prezzo,Prezzo)
                .inputColumns(18)
                .action(AppDialog.DialogAction.builder("cancel", "Annulla")
                        .role(AppDialog.ActionRole.SECONDARY)
                        .build())
                .action(AppDialog.DialogAction.builder("confirm", "Conferma")
                        .role(AppDialog.ActionRole.PRIMARY)
                        .build())
                .showDialog();

        if (inputResult == null) {
            return null;
        }

        String actionId = inputResult.getActionId();
        if (actionId == null || "cancel".equals(actionId)) {
            return null;
        }

        String prezz = inputResult.getInputValue();
        if (prezz == null) {
            return null;
        }

        // Uniformo il separatore decimale.
        prezz = prezz.replace(",", ".").trim();

        // Se il valore non è numerico, mostro l'errore e ripropongo l'input.
        if (!Principale.Funzioni_isNumeric(prezz, false)) {
            AppDialog.builder(SwingUtilities.getWindowAncestor(c))
                    .windowTitle("Valore non valido")
                    .showTitleInBody(false)
                    .theme()
                    .type(AppDialog.DialogType.WARNING)
                    .message("Attenzione, " + prezz + " non è un numero valido.")
                    .primaryAction("ok", "OK")
                    .showDialog();
            continue;
        }

        // Se il prezzo è stato inserito in dollari, lo converto in euro.
        if (!"EURO".equals(monRiferimento)) {
            String giorno = FunzioniDate.ConvertiDatadaLong(DataPrezzo);
            prezz = Prezzi.CambioUSDEUR(prezz, giorno);
        }

        // Normalizzo il valore finale a due decimali.
        prezz = new BigDecimal(prezz)
                .setScale(2, RoundingMode.HALF_UP).abs()
                .toPlainString();

        return prezz;
    }
}
        
                
        
        
        
       /**
        * Mostra il dialog di modifica delle note testuali di un movimento (campo 21).
        * Delega a {@link #GUIModificaNote(Component, List)}, che è l'unica implementazione.
        * @param c componente da cui ricavare la finestra proprietaria dei dialoghi
        * @param ID identificativo del movimento di cui modificare le note
        * @return {@code true} se le note sono state salvate, {@code false} se l'operazione è stata annullata
        */
       public static boolean GUIModificaNote(Component c,String ID) {
        return GUIModificaNote(c, List.of(ID));
    }

       /**
        * Mostra il dialog di modifica delle note testuali (campo 21) di uno o più movimenti, tramite
        * {@link Messaggi#Personalizzati_Input_Note}, e ne applica il risultato. I ritorni a capo inseriti
        * vengono convertiti in {@code <br>} e i punto e virgola sostituiti con spazi prima del salvataggio,
        * perché {@code movimenti.crypto.db} è un file di testo con i campi separati da {@code ;} e una nota
        * che ne contenesse uno spezzerebbe la riga.
        *
        * <p>Su <b>selezione singola</b> il comportamento è quello di sempre: l'area di testo parte con la nota
        * attuale, che si modifica direttamente.</p>
        *
        * <p>Su <b>selezione multipla</b> l'area parte vuota — i movimenti selezionati possono avere note diverse
        * e non ce n'è una da mostrare. Se almeno uno di essi ha già una nota, prima di scrivere viene chiesto se
        * <i>accodare</i> il nuovo testo a capo sotto quello esistente oppure <i>sostituirlo</i>. La domanda non
        * viene posta quando le note sono tutte vuote, perché le due scelte darebbero lo stesso risultato.</p>
        *
        * @param c componente da cui ricavare la finestra proprietaria della domanda accoda/sostituisci
        * @param IDs identificativi dei movimenti di cui modificare le note
        * @return {@code true} se almeno un movimento è stato modificato, {@code false} se l'operazione è stata
        *         annullata o non c'era nulla da cambiare
        */
       public static boolean GUIModificaNote(Component c,List<String> IDs) {
        if (IDs == null || IDs.isEmpty()) return false;

        //Copia locale: quando arriva da PopUp_IDTransSelezionati è la lista viva che
        //Funzioni_RichiamaPopUpdaTabella ricrea ad ogni apertura del menu contestuale.
        //Scarto gli ID che non sono (più) movimenti, così il conteggio annunciato e la domanda
        //accoda/sostituisci si basano solo su righe realmente scrivibili
        List<String> daModificare = new ArrayList<>();
        for (String ID : IDs) {
            if (ID != null && MappaCryptoWallet.get(ID) != null) daModificare.add(ID);
        }
        if (daModificare.isEmpty()) return false;
        boolean multipli = daModificare.size() > 1;

        //Su selezione multipla non c'è una nota da precaricare: partirei da quella di un movimento
        //arbitrario e la si finirebbe per copiare sugli altri senza accorgersene
        String TestoArea = multipli ? "" : MappaCryptoWallet.get(daModificare.get(0))[21].replace("<br>", "\n");

        //Il controllo su c non è di prudenza: SwingUtilities.getWindowAncestor(null) solleva
        //NullPointerException, non restituisce null. Senza owner i dialoghi restano senza proprietario,
        //come le altre AppDialog di questa classe, che è statica e non ha un frame su cui ripiegare
        Window finestra = c != null ? SwingUtilities.getWindowAncestor(c) : null;

        String inputText = Messaggi.Personalizzati_Input_Note(daModificare.size(), TestoArea, finestra);

        // Gestione risultato
        if (inputText != null) {
            inputText = inputText.replace(";", " ").replace("\n", "<br>");//Tolgo i caratteri che potrebbero dar fastidio alle note

            //Sulla singola riga si è modificato direttamente il testo esistente: accodare o sostituire
            //non ha senso, quello che c'è nell'area è già il risultato voluto
            boolean accoda = false;
            int conNota = multipli ? ConteggioNoteNonVuote(daModificare) : 0;
            if (conNota > 0) {
                AppDialog.DialogResult scelta = AppDialog.builder(finestra)
                        .windowTitle("Note già presenti")
                        .bodyTitle("Come applicare la nota?")
                        .showTitleInBody(true)
                        .theme()
                        .type(AppDialog.DialogType.WARNING)
                        //Il numero cambia la decisione: sostituire 1 nota su 30 e sostituirne 30 su 30 sono
                        //due cose diverse, e senza il conteggio non si capisce in quale dei due casi si è
                        .message(conNota + " dei " + daModificare.size() + " movimenti selezionati "
                                + (conNota == 1 ? "ha" : "hanno") + " già una nota.")
                        .details("""
                                Accoda: la nuova nota viene aggiunta a capo sotto quella esistente.
                                Sostituisci: la nota esistente viene cancellata e rimpiazzata da quella appena scritta.

                                I movimenti senza nota ricevono in ogni caso soltanto il nuovo testo.
                                Annulla non scrive nulla, e il testo appena digitato viene perso.
                                """)
                        .action(AppDialog.DialogAction.builder("cancel", "Annulla")
                                .role(AppDialog.ActionRole.SECONDARY)
                                .build())
                        .action(AppDialog.DialogAction.builder("accoda", "Accoda")
                                .role(AppDialog.ActionRole.PRIMARY)
                                .build())
                        .action(AppDialog.DialogAction.builder("sostituisci", "Sostituisci")
                                .role(AppDialog.ActionRole.DANGER)
                                .build())
                        .showDialog();

                if (scelta == null || !(scelta.isAction("accoda") || scelta.isAction("sostituisci"))) return false;
                accoda = scelta.isAction("accoda");
            }

            return ApplicaNotaAiMovimenti(daModificare, inputText, accoda) > 0;
            //System.out.println("Hai scritto:\n" + inputText);
        } else {
           // System.out.println("Operazione annullata.");
        }
        return false;
    }

       /**
        * Conta quanti dei movimenti indicati hanno già una nota (campo 21) con del testo. Il numero serve
        * nella domanda accoda/sostituisci: sapere <b>quante</b> note verrebbero sovrascritte è ciò su cui si
        * decide. Un campo che contiene solo separatori {@code <br>} viene considerato vuoto: è quello che si
        * ottiene salvando un'area di testo con delle righe bianche, e accodarci sotto lascerebbe uno stacco
        * casuale.
        * @param IDs identificativi dei movimenti da esaminare
        * @return quante note non sono vuote; {@code 0} se sono tutte vuote
        */
       static int ConteggioNoteNonVuote(List<String> IDs) {
        int conNota = 0;
        for (String ID : IDs) {
            String trans[] = MappaCryptoWallet.get(ID);
            if (trans != null && !NotaVuota(trans[21])) conNota++;
        }
        return conNota;
    }

       /** Una nota è vuota se, togliendo i separatori di riga {@code <br>}, non resta nulla di visibile. */
       static boolean NotaVuota(String nota) {
        return nota == null || nota.replace("<br>", "").isBlank();
    }

       /**
        * Compone la nota da scrivere in un movimento, nel formato interno con {@code <br>} come ritorno a capo.
        * @param notaEsistente nota attualmente presente sul movimento
        * @param nuovaNota testo appena scritto dall'utente
        * @param accoda {@code true} per aggiungere la nuova nota a capo sotto quella esistente, {@code false}
        *        per sostituirla
        * @return la nota risultante
        */
       static String ComponiNota(String notaEsistente,String nuovaNota,boolean accoda) {
        if (!accoda || NotaVuota(notaEsistente)) return nuovaNota == null ? "" : nuovaNota;
        //Accodare il vuoto non deve lasciare un <br> in coda: la nota resta com'era
        if (NotaVuota(nuovaNota)) return notaEsistente;
        return notaEsistente + "<br>" + nuovaNota;
    }

       /**
        * Scrive la nota nei movimenti indicati, accodandola o sostituendola secondo {@link #ComponiNota}.
        * @param IDs identificativi dei movimenti da modificare
        * @param nuovaNota nota già nel formato interno (senza {@code ;}, con {@code <br>} al posto dei ritorni a capo)
        * @param accoda {@code true} per accodare alla nota esistente, {@code false} per sostituirla
        * @return quanti movimenti hanno effettivamente cambiato nota
        */
       static int ApplicaNotaAiMovimenti(List<String> IDs,String nuovaNota,boolean accoda) {
        int modificati = 0;
        for (String ID : IDs) {
            String trans[] = MappaCryptoWallet.get(ID);
            if (trans == null) continue;
            String risultato = ComponiNota(trans[21], nuovaNota, accoda);
            if (!risultato.equals(trans[21])) {
                trans[21] = risultato;
                modificati++;
            }
        }
        return modificati;
    }
        
    /**
 * Mostra una sequenza di dialog per ottenere un prezzo da associare a un movimento,
 * utilizzando AppDialog al posto di JOptionPane.
 *
 * <p>Il flusso è composto da tre fasi:</p>
 * <ol>
 *   <li>Se la data del prezzo è disponibile, chiede se l'importo verrà inserito in euro o in dollari.</li>
 *   <li>Se sono disponibili nome moneta e quantità diversa da 1, chiede se il prezzo inserito
 *       sarà totale oppure unitario.</li>
 *   <li>Chiede l'importo, valida che sia numerico e restituisce sempre il prezzo finale in euro.
 *       Se il prezzo è unitario, calcola il totale moltiplicando per la quantità.</li>
 * </ol>
 *
 * <p>Se l'utente annulla in uno qualsiasi dei passaggi, il metodo restituisce {@code null}.</p>
 *
 * @param c componente parent del dialog
 * @param NomeMon nome della moneta/token, può essere null
 * @param DataPrezzo data del prezzo in formato long; se vale 0 non viene chiesta la valuta di riferimento
 * @param Qta quantità del token, può essere null
 * @param Prezzo prezzo iniziale da proporre nel campo input; se null viene usato "0"
 * @return il prezzo finale in euro come stringa, oppure {@code null} se l'operazione viene annullata
 */
public static String GUIDammiPrezzo(Component c, String NomeMon, long DataPrezzo, String Qta, String Prezzo) {

    // Se il prezzo iniziale non è valorizzato, propongo 0 come default.
    if (Prezzo == null) {
        Prezzo = "0";
    }

    // =========================
    // PARTE 1: valuta di input
    // =========================
    String monRiferimento = "EURO";

    if (DataPrezzo != 0) {
        AppDialog.DialogResult valutaResult = AppDialog.builder(SwingUtilities.getWindowAncestor(c))
                .windowTitle("Moneta di riferimento")
                .bodyTitle("Valuta del prezzo")
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.INFO)
                .message("Indica se vuoi inserire il prezzo in EURO o in DOLLARI.")
                .details("""
                        Se scegli dollari, il prezzo verrà poi convertito in euro
                        usando il tasso di cambio della giornata di Banca d'Italia.
                        """)
                .action(AppDialog.DialogAction.builder("cancel", "Annulla")
                        .role(AppDialog.ActionRole.SECONDARY)
                        .build())
                .action(AppDialog.DialogAction.builder("euro", "EURO")
                        .role(AppDialog.ActionRole.PRIMARY)
                        .build())
                .action(AppDialog.DialogAction.builder("dollari", "DOLLARI")
                        .role(AppDialog.ActionRole.NEUTRAL)
                        .build())
                .showDialog();

        if (valutaResult == null) {
            return null;
        }

        String actionId = valutaResult.getActionId();
        if (actionId == null || "cancel".equals(actionId)) {
            return null;
        }

        if ("dollari".equals(actionId)) {
            monRiferimento = "DOLLARI";

            // Converto il prezzo iniziale da euro a dollari solo per mostrarlo
            // in modo coerente nel campo di input successivo.
            String giorno = FunzioniDate.ConvertiDatadaLong(DataPrezzo);
            String val1Dollaro = Prezzi.CambioUSDEUR("1", giorno);

            Prezzo = new BigDecimal(Prezzo)
                    .divide(new BigDecimal(val1Dollaro), 2, RoundingMode.HALF_UP)
                    .toPlainString();
        }
    }

    // ====================================
    // PARTE 2: prezzo totale o unitario
    // ====================================
    boolean prezzoUnitario = false;

    if (NomeMon != null && Qta != null && !Qta.equals("1")) {
        AppDialog.DialogResult tipoPrezzoResult = AppDialog.builder(SwingUtilities.getWindowAncestor(c))
                .windowTitle("Prezzo unitario o totale")
                .bodyTitle("Modalità di inserimento")
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.INFO)
                .message("Per il token " + NomeMon + " vuoi indicare il prezzo totale o quello unitario?")
                .details("Se scegli il prezzo unitario, il totale verrà poi calcolato automaticamente dal programma.")
                .action(AppDialog.DialogAction.builder("cancel", "Annulla")
                        .role(AppDialog.ActionRole.SECONDARY)
                        .build())
                .action(AppDialog.DialogAction.builder("totale", "TOTALE")
                        .role(AppDialog.ActionRole.PRIMARY)
                        .build())
                .action(AppDialog.DialogAction.builder("unitario", "UNITARIO")
                        .role(AppDialog.ActionRole.PRIMARY)
                        .build())
                .showDialog();

        if (tipoPrezzoResult == null) {
            return null;
        }

        String actionId = tipoPrezzoResult.getActionId();
        if (actionId == null || "cancel".equals(actionId)) {
            return null;
        }

        if ("unitario".equals(actionId)) {
            prezzoUnitario = true;
        }
    }

    // ==========================
    // PARTE 3: inserimento input
    // ==========================
    String messaggioInput;
    String dettagliInput = null;

    if (NomeMon != null && Qta != null) {
        if (prezzoUnitario) {
            messaggioInput = "Indica il prezzo unitario in " + monRiferimento + " relativo al token " + NomeMon + ".";
            dettagliInput = "Il prezzo totale verrà poi calcolato automaticamente dal programma.";
        } else {
            messaggioInput = "Indica il prezzo in " + monRiferimento + " relativo a " + Qta + " " + NomeMon + ".";
        }
    } else {
        messaggioInput = "Indica il prezzo in " + monRiferimento + ".";
    }

    // Ripeto il dialog finché l'utente inserisce un numero valido oppure annulla.
    while (true) {
        AppDialog.DialogResult inputResult = AppDialog.builder(SwingUtilities.getWindowAncestor(c))
                .windowTitle("Inserimento prezzo")
                .bodyTitle("Valore del movimento")
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.INFO)
                .message(messaggioInput)
                .details(dettagliInput)
                .inputField("Prezzo totale attuale in Euro : "+Prezzo,"")
                .inputColumns(18)
                .action(AppDialog.DialogAction.builder("cancel", "Annulla")
                        .role(AppDialog.ActionRole.SECONDARY)
                        .build())
                .action(AppDialog.DialogAction.builder("confirm", "Conferma")
                        .role(AppDialog.ActionRole.PRIMARY)
                        .build())
                .showDialog();

        if (inputResult == null) {
            return null;
        }

        String actionId = inputResult.getActionId();
        if (actionId == null || "cancel".equals(actionId)) {
            return null;
        }

        String prezz = inputResult.getInputValue();
        if (prezz == null) {
            return null;
        }

        // Uniformo i decimali sostituendo la virgola con il punto.
        prezz = prezz.replace(",", ".").trim();

        // Se non è un numero valido, mostro un messaggio e ripeto il dialog.
        if (!Principale.Funzioni_isNumeric(prezz, false)) {
            AppDialog.builder(SwingUtilities.getWindowAncestor(c))
                    .windowTitle("Valore non valido")
                    .showTitleInBody(false)
                    .theme()
                    .type(AppDialog.DialogType.WARNING)
                    .message("Attenzione, " + prezz + " non è un numero valido.")
                    .primaryAction("ok", "OK")
                    .showDialog();
            continue;
        }

        // Se l'importo è stato inserito in dollari, lo converto in euro.
        if (!"EURO".equals(monRiferimento)) {
            String giorno = FunzioniDate.ConvertiDatadaLong(DataPrezzo);
            prezz = Prezzi.CambioUSDEUR(prezz, giorno);
        }

        // Se il prezzo era unitario, lo trasformo in totale moltiplicando per la quantità.
        if (prezzoUnitario) {
            prezz = new BigDecimal(prezz)
                    .multiply(new BigDecimal(Qta))
                    .setScale(2, RoundingMode.HALF_UP).abs()
                    .toPlainString();
        }

        return prezz;
    }
}    
        
        
         
        
        /**
         * Verifica se la versione dell'applicazione salvata nell'opzione {@code Versione} è diversa da quella
         * indicata (o assente), e aggiorna comunque l'opzione con la versione corrente passata.
         * @param Versione versione corrente dell'applicazione
         * @return {@code true} se la versione salvata era assente o diversa da {@code Versione}
         */
        public static boolean CambiataVersione(String Versione){
            boolean VersioneCambiata=false;
            String Ver=DatabaseH2.Opzioni_Leggi("Versione");
            if (Ver==null){
                VersioneCambiata=true;
            }
            else {
                if (!Ver.equals(Versione)){
                    VersioneCambiata=true;
                }
            }
            DatabaseH2.Opzioni_Scrivi("Versione",Versione);
            return VersioneCambiata;
         }     
        
         
        
        /**
         * @param stringa stringa da normalizzare
         * @return {@code ""} se {@code stringa} è {@code null}, altrimenti {@code stringa} invariata
         */
        public static String TrasformaNullinBlanc(String stringa){
            if (stringa==null)return "";
            else return stringa;
        }
         
        /**
         * Rimuove da un nome i caratteri {@code ;} e {@code ,} che potrebbero interferire con la separazione
         * dei campi nei file CSV/interni.
         * @param Nome nome da normalizzare
         * @return il nome ripulito
         */
        public static String NormalizzaNome(String Nome){
            String NuovoNome=Nome.replace(";", "")
                   // .replace(" ", "")
                   // .replace(".", "")
                    .replace(",", "")
                   // .replace("_", "")
                   // .replace("\"", "")
                   // .replace("'", "")
                    ;    
            return NuovoNome;
         }
        
         /**
          * Come {@link #NormalizzaNome}, ma più aggressiva: rimuove anche {@code _} e le sequenze letterali
          * {@code \(} e {@code \)} (nota: essendo {@link String#replace(CharSequence, CharSequence)} non un
          * regex, le semplici parentesi {@code (}/{@code )} senza backslash non vengono rimosse).
          * @param Nome nome da normalizzare
          * @return il nome ripulito
          */
         public static String NormalizzaNomeStringente(String Nome){
            String NuovoNome=Nome.replace(";", "")
                   // .replace(" ", "")
                   // .replace(".", "")
                    .replace(",", "")
                    .replace("_", "")
                    .replace("\\(", "")
                    .replace("\\)", "")
                    ;    
            return NuovoNome;
         }
        
    /**
     * Un movimento che fa parte di un gruppo classificato ({@code [20]} non vuoto: trasferimento, scambio differito,
     * contratto Dual) non si duplica. Il duplicato si dichiarerebbe parte di un gruppo che non lo cita, e per un
     * deposito di un trasferimento fra gruppi wallet diversi il motore sposterebbe il costo di carico dal prelievo una
     * seconda volta; la sua quantità può essere quella già ridotta della commissione, che resta dell'originale. Per
     * duplicarlo si annulla prima la classificazione. Un movimento generato ({@code AU}) non si duplica comunque.
     * Nemmeno una riga di token di un contratto derivato o di margine ({@link Derivati#IsRigaContrattoOMargine}): il duplicato
     * raddoppierebbe i contratti aperti o il margine nel sotto-wallet dei derivati, e con loro il LIFO della posizione.
     * @return {@code true} se il movimento si può duplicare
     */
    public static boolean isDuplicabile(String[] riga) {
        if (riga == null) return false;
        if (riga.length > 22 && riga[22] != null && riga[22].equalsIgnoreCase("AU")) return false;
        if (Derivati.IsRigaContrattoOMargine(riga)) return false;
        return riga.length <= 20 || riga[20] == null || riga[20].isBlank();
    }

    /**
     * Duplica un movimento esistente in {@link Principale#MappaCryptoWallet}, assegnandogli un nuovo ID
     * ottenuto incrementando progressivamente il 4° segmento dell'ID originale (fino a 9 tentativi) finché
     * non se ne trova uno libero. Il duplicato viene marcato come aggiunto manualmente (campo 22 = {@code "M"}).
     *
     * <p>Il duplicato è un movimento <b>indipendente</b> (2026-10-05): non appartiene al gruppo delle commissioni né
     * all'operazione dell'originale, e ha uno storico delle modifiche suo (lignaggio vuoto, prima condivideva quello
     * dell'originale). Tiene la classificazione di un movimento singolo (una reward, un airdrop), che non dipende da
     * nessun altro, e il documento di origine, da cui vengono i suoi dati. Un movimento che fa parte di un gruppo
     * classificato invece non si duplica ({@link #isDuplicabile}).
     * @param ID identificativo del movimento da duplicare
     * @return {@code true} se il duplicato è stato creato, {@code false} se il movimento non è duplicabile, se l'ID non ha il formato atteso o non si trova un ID libero entro i tentativi previsti
     */
    public static boolean DuplicaMovimento(String ID){
        String riga[]=Principale.MappaCryptoWallet.get(ID);
        if (!isDuplicabile(riga)) return false;
        String nuovariga[]=riga.clone();
        //Storico delle modifiche suo: con il lignaggio dell'originale le due catene si mescolerebbero
        nuovariga[MovimentiStorico.CAMPO_LIGNAGGIO]="";
        //Il duplicato e' un movimento indipendente: non appartiene al gruppo di commissioni dell'originale
        if (nuovariga.length>CommissioniCollegate.CAMPO) nuovariga[CommissioniCollegate.CAMPO]="";
        //Né alla stessa operazione (contratto Dual Investment)
        GruppoOperazione.Scrivi(nuovariga, "");
        String IDori=nuovariga[0];
        String idSplit[]=IDori.split("_");
        if (idSplit.length>4){
            for(int k=1;k<10;k++){
                String split3;
                if (Funzioni.isNumeric(idSplit[3], false)){
                    split3=String.valueOf((int)Double.parseDouble(idSplit[3])+k);
                    
                }
                else {split3=idSplit[3]+k;}
                String newID=idSplit[0]+"_"+idSplit[1]+"_"+idSplit[2]+"_"+split3+"_"+idSplit[4];
                if (Principale.MappaCryptoWallet.get(newID)==null){
                    //ho trovato un id libero, creo il nuovo movimento
                    nuovariga[0]=newID;//imposto il nuovo ID
                    nuovariga[22]="M";//Dico che il movimento è stato aggiunto manualmente
                    Principale.MappaCryptoWallet.put(newID, nuovariga);
                    return true;
                }
            }
        }
        return false;
    }   
        
    /**
     * Converte una stringa esadecimale (con o senza prefisso {@code 0x}) nel corrispondente {@link BigInteger}.
     * @param hexNumber stringa esadecimale da convertire
     * @return il valore decimale corrispondente
     * @throws IllegalArgumentException se {@code hexNumber} è {@code null} o vuota
     * @throws NumberFormatException se {@code hexNumber} non è una stringa esadecimale valida
     */
    public static BigInteger hexToDecimal(String hexNumber) {
        // Verifica se la stringa fornita è vuota o nulla
        if (hexNumber == null || hexNumber.isEmpty()) {
            throw new IllegalArgumentException("La stringa esadecimale non può essere vuota o nulla.");
        }

        // Rimuove il prefisso "0x" se presente
        if (hexNumber.startsWith("0x")) {
            hexNumber = hexNumber.substring(2);
        }

        // Converte la stringa esadecimale in decimale utilizzando il metodo parseLong della classe Long
        return new BigInteger(hexNumber , 16);
        
    }
        
    
        /**
     * Verifica se una stringa è un array JSON sintatticamente valido.
     * @param jsonString stringa da validare
     * @return {@code true} se {@code jsonString} è un {@link JSONArray} valido, {@code false} altrimenti
     */
    public static boolean isValidJSONArray(String jsonString) {
        try {
            new JSONArray(jsonString); // Prova a creare un JSONArray
            return true;
        } catch (JSONException e) {
            System.out.println("ERRORE : "+jsonString+" non è un array di stringhe valido");
            return false; // Se genera un'eccezione, non è un JSONArray valido
        }
    }
 
        
    /**
     * Esporta il contenuto di una {@link JTable} in un file Excel (.xlsx) nella cartella temporanei
     * ({@link VarStatiche#getCartella_Temporanei()}), nominato {@code Tabella_<timestamp>.xlsx}. Applica un
     * layout di colonne dedicato per {@code TabellaMovimentiCrypto} (35 colonne fisse, con la colonna 1
     * sostituita dalla data leggibile calcolata da {@link #getOradaID}) e per {@code RW_Tabella} (esclude la
     * colonna 6); per ogni altra tabella esporta tutte le colonne del model così come sono. L'HTML
     * eventualmente presente nelle celle/intestazioni viene ripulito tramite Jsoup prima della scrittura.
     * Una cella {@code null} viene scritta vuota: capita quando il model ha più colonne delle righe che vi
     * vengono aggiunte (i dettagli RW, 18 colonne, ricevono righe CRYPTO da 17 campi) e fino al 2026-10-16
     * faceva fallire l'export lasciando in Temporanei un file da 0 byte, senza nessuna traccia nel log.
     * @param tabella la tabella da esportare
     * @return {@code true} se il file è stato scritto e aperto, {@code false} se l'export non è riuscito
     *         (l'errore è nel log e l'eventuale file incompleto viene cancellato)
     */
    public static boolean Export_CreaExcelDaTabella(JTable tabella) {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
        String DataOra = LocalDateTime.now().format(formatter);
        File f = new File(VarStatiche.getCartella_Temporanei() + "Tabella_" + DataOra + ".xlsx");
        //Si intercetta Exception e non solo IOException: chi chiama è uno SwingWorker, che un'eccezione a
        //runtime la tratterrebbe nel suo Future senza scriverla da nessuna parte
        try {
            Export_ScriviExcelDaTabella(tabella, f);
        } catch (Exception ex) {
            LoggerGC.ScriviErrore(ex);
            if (f.exists() && !f.delete()) {
                LoggerGC.ScriviErrore("Export Excel: impossibile cancellare il file incompleto " + f.getName());
            }
            return false;
        }
        try {
            Desktop.getDesktop().open(f);
            return true;
        } catch (Exception ex) {
            LoggerGC.ScriviErrore(ex);
            return false;
        }
    }

    /**
     * Scrive il contenuto di una {@link JTable} nel file Excel indicato, con le regole descritte in
     * {@link #Export_CreaExcelDaTabella}. Lo stream viene chiuso anche in caso di errore.
     * @param tabella la tabella da esportare
     * @param f il file .xlsx da scrivere
     * @throws IOException se il file non può essere scritto
     */
    static void Export_ScriviExcelDaTabella(JTable tabella, File f) throws IOException {
        try (FileOutputStream fos = new FileOutputStream(f)) {
            Workbook wb = new Workbook(fos, "excel1", "1.0");
            Worksheet ws = wb.newWorksheet("Riepilogo Tabella ");

            TableModel model = tabella.getModel();
            //Scrivo l'intestazione della tabella riepilogo
            int NumColonne = tabella.getColumnCount();
            //System.out.println(model.getColumnCount());
            String NomeTabella = tabella.getName();
            if (NomeTabella != null && NomeTabella.equalsIgnoreCase("TabellaMovimentiCrypto")) {
                NumColonne = 35;
                String riga[] = new String[NumColonne];
                //Scrivo i titoli
                for (int i = 0; i < NumColonne; i++) {
                    String NomeColonna = model.getColumnName(i);
                    NomeColonna = Jsoup.parse(NomeColonna).text();
                    riga[i] = NomeColonna;
                }
                ScriviRigaExcel(riga, ws, 0);
                //Scrivo le righe
                for (int i = 0; i < tabella.getRowCount(); i++) {
                    int modelRow = tabella.convertRowIndexToModel(i);
                    riga = new String[NumColonne];
                    for (int k = 0; k < NumColonne; k++) {
                        if (k == 1) {
                            riga[k] = Funzioni.getOradaID(model.getValueAt(modelRow, 0).toString());
                            riga[k] = Jsoup.parse(riga[k]).text();
                        } else {
                            riga[k] = Export_TestoCella(model, modelRow, k);
                        }
                    }
                    ScriviRigaExcel(riga, ws, i + 1);

                }
                
            } 
            else if (NomeTabella != null && NomeTabella.equalsIgnoreCase("RW_Tabella")) {
                String riga[] = new String[NumColonne-1];
                //Scrivo i titoli
                int p=0;
                for (int i = 0; i < NumColonne; i++) {
                    if (i != 6) {
                        String NomeColonna = model.getColumnName(i);
                        NomeColonna = Jsoup.parse(NomeColonna).text();
                        riga[p] = NomeColonna;
                        p++;
                    }
                }
                ScriviRigaExcel(riga, ws, 0);
                //Scrivo le righe
                for (int i = 0; i < tabella.getRowCount(); i++) {
                    int modelRow = tabella.convertRowIndexToModel(i);
                    riga = new String[NumColonne-1];
                    p=0;
                    for (int k = 0; k < NumColonne; k++) {
                        if (k != 6) {
                            riga[p] = Export_TestoCella(model, modelRow, k);
                            p++;
                        }
                    }
                    ScriviRigaExcel(riga, ws, i + 1);

                }
            }
            else {
                String riga[] = new String[NumColonne];
                //Scrivo i titoli
                for (int i = 0; i < NumColonne; i++) {
                    String NomeColonna = model.getColumnName(i);
                    NomeColonna = Jsoup.parse(NomeColonna).text();
                    riga[i] = NomeColonna;
                }
                ScriviRigaExcel(riga, ws, 0);
                //Scrivo le righe
                for (int i = 0; i < tabella.getRowCount(); i++) {
                    int modelRow = tabella.convertRowIndexToModel(i);
                    riga = new String[NumColonne];
                    for (int k = 0; k < NumColonne; k++) {
                        riga[k] = Export_TestoCella(model, modelRow, k);
                    }
                    ScriviRigaExcel(riga, ws, i + 1);

                }
            }
            ws.finish();
            ws.close();
            wb.finish();
            wb.close();
        }
    }

    /**
     * Testo di una cella del model per l'export in Excel: vuoto per una cella {@code null}, altrimenti
     * il {@code toString()} ripulito dall'eventuale HTML.
     */
    private static String Export_TestoCella(TableModel model, int riga, int colonna) {
        Object valore = model.getValueAt(riga, colonna);
        if (valore == null) return "";
        return Jsoup.parse(valore.toString()).text();
    }

    /**
     * Avvisa l'utente che l'esportazione della tabella in Excel non è riuscita.
     * @param owner finestra a cui agganciare il dialogo
     */
    public static void Export_AvvisaNonRiuscito(java.awt.Window owner) {
        AppDialog.builder(owner)
                .windowTitle("Esporta Tabella in Excel")
                .bodyTitle("Esportazione non riuscita")
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.WARNING)
                .message("Non è stato possibile creare o aprire il file Excel della tabella.")
                .details("Il dettaglio dell'errore è nel log.")
                .action(AppDialog.DialogAction.builder("ok", "OK")
                        .role(AppDialog.ActionRole.PRIMARY)
                        .build())
                .showDialog();
    }
        
    
        
        
    /**
     * Cancella tutti i file regolari in una directory la cui data di creazione risale a più di {@code Ore} ore fa.
     * Gli errori di accesso a singoli file o alla directory vengono loggati su console e non interrompono la scansione.
     * @param directory percorso della directory da ripulire
     * @param Ore soglia di età in ore oltre la quale un file viene cancellato
     */
    public static void Files_CancellaOltreTOTh(String directory, int Ore) {
        Path dir = Paths.get(directory);
        Instant now = Instant.now();
        System.out.println("Inizio procedura di pulizia file obsoleti in : "+directory);

        try (Stream<Path> paths = Files.list(dir)) {
            paths.filter(Files::isRegularFile)
                .forEach(path -> {
                    try {
                        BasicFileAttributes attrs = Files.readAttributes(path, BasicFileAttributes.class);
                        Instant creationTime = attrs.creationTime().toInstant();

                        Duration age = Duration.between(creationTime, now);
                        if (age.toHours() > Ore) {
                            Files.delete(path);
                            System.out.println("Cancellato file: " + path);
                        }
                    } catch (IOException e) {
                        System.err.println("Errore nella gestione del file: " + path + " - " + e.getMessage());
                    }
                });
        } catch (IOException e) {
            System.err.println("Errore nell'accesso alla directory: " + directory + " - " + e.getMessage());
        }
    }    
        
        
        
        
    /**
     * Costruisce una mappa gruppo wallet → ID del primo movimento incontrato per quel gruppo, scorrendo
     * {@link Principale#MappaCryptoWallet} nell'ordine di iterazione della mappa.
     * @return la mappa gruppo wallet → ID del primo movimento associato
     */
    public static Map<String, String>  MappaPrimoMovimentoXGruppoWallet() {
        Map<String, String> Mappa_Gruppi = new TreeMap<>();//la mappa è così composta, (Gruppo,ID Primo Movimento)
        for (String[] v : MappaCryptoWallet.values()) {
            String GruppoWallet = DatabaseH2.Pers_GruppoWallet_Leggi(v[3],true);
            if (Mappa_Gruppi.get(GruppoWallet)==null)Mappa_Gruppi.put(GruppoWallet, v[0]);
        }
        return Mappa_Gruppi;
    }
    
    
    /**
     * Scrive un array di valori come riga di un {@link Worksheet}, convertendo automaticamente in numero
     * (double) le stringhe che rappresentano valori numerici, in data quelle che sono una data ({@link DataExcel}) e lasciando le
     * altre come testo.
     * @param Valori valori da scrivere, una cella per elemento dell'array
     * @param ws foglio Excel su cui scrivere
     * @param riga indice della riga di destinazione (0-based)
     */
    public static void ScriviRigaExcel(String Valori[], Worksheet ws, int riga) {
        int colonna = 0;
        for (String Valore : Valori) {
            if (isNumeric(Valore, false)) {
                double val = Double.parseDouble(Valore);
                ws.value(riga, colonna, val);
            } else {
                DataExcel.Scrivi(ws, riga, colonna, Valore);
            }
            colonna++;
        }
    }
    
    
    

    
    
    
      /**
       * Giacenze cripto di inizio e fine di ogni tratto CRYPTO (periodi del gruppo; senza periodi l'anno intero)
       * di ogni gruppo wallet, un rigo per moneta e per tratto, nel formato delle
       * liste del quadro RW. Delega a {@link Calcoli_RW_Giacenze#GiacenzePerTratti(String)}, l'unica
       * routine che calcola questa fotografia (la stessa della Rilevanza A), e applica poi
       * {@link Calcoli_RW#SistemaErroriInListe} per le segnalazioni di prezzo mancante.
       * @param Anno anno di riferimento, formato {@code yyyy}
       * @return mappa gruppo wallet → lista di righe di dettaglio (una per moneta con giacenza diversa da zero in almeno uno dei due estremi)
       */
      public static Map<String, List<String[]>> RW_GiacenzeInizioFineAnno(String Anno){
        Map<String, List<String[]>> MappaLista = Calcoli_RW_Giacenze.GiacenzePerTratti(Anno);
        Calcoli_RW.SistemaErroriInListe(MappaLista);
        return MappaLista;
      }
      
    
    /**
     * Individua le combinazioni exchange/wallet/token per cui il saldo netto delle sole uscite (movimenti in
     * cui il token compare come token ceduto) risulta negativo in un qualsiasi momento della cronologia,
     * segnale tipico di un movimento in entrata mancante o mal classificato.
     * @return la lista ordinata delle chiavi {@code exchange;wallet;token} segnalate come saldo negativo
     */
    public static List<String> ControllaSaldiNegativi(){
        return ControllaSaldiNegativi(MappaCryptoWallet.values());
    }

    /**
     * Come {@link #ControllaSaldiNegativi()}, ma sui movimenti passati invece che direttamente su
     * {@code MappaCryptoWallet}. Serve a poter eseguire il calcolo <b>fuori dall'EDT</b> su una
     * copia della collezione scattata sull'EDT: iterare la mappa viva da un altro thread mentre
     * l'EDT la modifica produrrebbe una {@code ConcurrentModificationException}.
     * <p>
     * Le righe restano condivise con la mappa (si copiano i riferimenti, non i contenuti): è
     * sicuro perché qui si leggono solo i campi 3, 4, 8, 10, 11 e 13, mentre il motore delle
     * plusvalenze scrive esclusivamente 16, 17, 19, 33 e 38.
     *
     * @param movimenti movimenti da esaminare
     * @return la lista ordinata delle chiavi {@code exchange;wallet;token} con saldo negativo
     */
    public static List<String> ControllaSaldiNegativi(java.util.Collection<String[]> movimenti){

         Map<String, BigDecimal> saldi = new HashMap<>();
        Set<String> segnalati = new HashSet<>();

        for (String[] movimento : movimenti) {
            String tokenUscita = movimento[8];
            String tokenEntrata = movimento[11];

            //Un movimento senza token né in uscita né in entrata non tocca alcun saldo: prima si
            //costruivano comunque le chiavi e si tentavano le due conversioni
            if (tokenUscita.isEmpty() && tokenEntrata.isEmpty()) continue;

            String exchange = movimento[3];
            String wallet = movimento[4];
            //Il prefisso della chiave di controllo è lo stesso per uscita ed entrata: prima veniva
            //ricostruito due volte, toLowerCase compresi.
            //Nota: il token NON viene abbassato di caso, solo exchange e wallet - comportamento
            //preesistente, cambiarlo unirebbe o spezzerebbe righe nella tabella dei saldi
            String prefissoChiave = exchange.toLowerCase() + ";" + wallet.toLowerCase() + ";";

            // Uscita
            if (!tokenUscita.isEmpty()) {
                //merge = una sola operazione sulla mappa al posto di getOrDefault + put + get
                BigDecimal saldo = saldi.merge(prefissoChiave + tokenUscita,
                        parseBigDecimalSafe(movimento[10]), BigDecimal::add);
                if (saldo.compareTo(BigDecimal.ZERO) < 0) {
                    //La chiave che conserva le maiuscole serve solo quando c'è davvero da
                    //segnalare: prima veniva costruita per ogni movimento
                    segnalati.add(exchange + ";" + wallet + ";" + tokenUscita);
                }
            }

            // Entrata (non genera mai segnalazioni, solo saldo)
            if (!tokenEntrata.isEmpty()) {
                saldi.merge(prefissoChiave + tokenEntrata,
                        parseBigDecimalSafe(movimento[13]), BigDecimal::add);
            }
        }

        List<String> listaOrdinata = new ArrayList<>(segnalati);
        Collections.sort(listaOrdinata);
        return listaOrdinata; 
        
        
    }
    
    
    
    
    /**
     * Converte una quantità in {@link BigDecimal}, restituendo {@link BigDecimal#ZERO} se il valore
     * è {@code null}, vuoto o non numerico.
     * <p>
     * Passa da {@link #NumeroONull}, che scarta i valori non numerici <b>senza costruire
     * l'eccezione</b>: su {@link #ControllaSaldiNegativi} circa 62.000 delle 202.000 conversioni
     * riguardano quantità vuote (movimenti con la sola gamba in entrata o in uscita), e prima ognuna
     * costava una {@code NumberFormatException} completa di stack trace.
     * <p>
     * Il {@code trim()} viene fatto <b>prima</b> del controllo, come nella versione precedente:
     * invertirlo farebbe scartare valori validi con spazi attorno (es. {@code " 12"}).
     *
     * @param s quantità da convertire
     * @return il valore convertito, oppure {@link BigDecimal#ZERO} se non convertibile
     */
    private static BigDecimal parseBigDecimalSafe(String s) {
        if (s == null) return BigDecimal.ZERO;
        BigDecimal v = NumeroONull(s.trim());
        return v != null ? v : BigDecimal.ZERO;
    }
    
    
    /**
     * Apre un URL nel browser predefinito del sistema, usando {@link Desktop#browse} se disponibile, altrimenti
     * (solo su Linux, se il desktop non supporta l'apertura browser) tentando {@code xdg-open} come fallback.
     * Nota: nel ramo di fallback {@code xdg-open}, il metodo ritorna {@code true} anche se {@code exec} lancia
     * {@link IOException} (l'eccezione viene solo loggata).
     * @param Url indirizzo da aprire
     * @return {@code true} se l'apertura tramite {@link Desktop#browse} è riuscita, oppure se si è tentato il fallback {@code xdg-open}; {@code false} solo se {@link Desktop#browse} fallisce o se il sistema non è Linux e nessun metodo è supportato
     */
    public static boolean ApriWeb(String Url) {

        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
            try {


                Desktop.getDesktop().browse(new URI(Url));
                return true;

            } catch (URISyntaxException | IOException ex) {
                LoggerGC.ScriviErrore(ex);
            }
        } else {
            String os = System.getProperty("os.name").toUpperCase();
            if (os.contains("LINUX")) {
                try {
                    Runtime.getRuntime().exec(new String[]{"xdg-open", Url});

                } catch (IOException ex) {
                    LoggerGC.ScriviErrore(ex);
                    return true;
                }
            }
        }
        return false;
    }
    
    
        
    
    
        //Questa funzione è da lanciare al termine di un importazione dati DeFi e se imposto un token come scam
    //controlla se ci sono commissioni imputate a movimenti di prelievo defi scam
    //questi movimenti non sono veri movimenti ma vengono solo visti dagli explorer come tali
    //le commissioni non vanno quindi imputate al wallet e vanno quindi tolte.
    
    //Questa funzione che si occupa di:
                    //1 - Eliminae le commissioni fittizzie sui movimenti di prelievo scam
                    //2 - Cancellare i prelievi e le commissioni con quantità zero perchè anch'essi scam
                    //3 - Trasformare i prelievi fatti da se stessi per se stessi in scambio con la stessa moneta
                    //Se per sbaglio infatti invio cripto al mio stesso wallet questo viene identificato come prelievo
                    //ma non vi è nessun movimento di deposito, il risultato sarebbero delle giacenze errate
    
    //Da Lanciare a fine importazione wallets e dopo aver identificato un token come scam

    
    
    
    
    /**
     * Determina se un movimento è fiscalmente rilevante ai fini del calcolo delle plusvalenze, in base al suo
     * tipo (5° segmento dell'ID) e, quando serve, alla sottoclassificazione nel campo 18: vendite/commissioni
     * ({@code VC}/{@code CM}) e acquisti ({@code AC}) sono sempre rilevanti; depositi/prelievi/scambi fiat e
     * trasferimenti interni non lo sono mai; reward ({@code RW}) e airdrop/costo-zero ({@code DAI}/{@code DCZ})
     * dipendono da {@link #RewardRilevante} e dalle opzioni {@code Plusvalenze_Pre2023EarnCostoZero} per i
     * movimenti antecedenti al 2023-01-01; scambi crypto ({@code SC}) sono rilevanti solo se le due monete
     * scambiate hanno tipo diverso secondo {@link #RitornaTipoCrypto} (a meno che l'opzione
     * {@code Plusvalenze_Pre2023ScambiRilevanti} non li renda sempre rilevanti prima del 2023, o che
     * {@code Plusvalenze_ScambiSempreRilevanti} li renda sempre rilevanti in qualunque anno); depositi/prelievi
     * crypto non classificati dipendono dall'opzione {@code PL_CosiderareMovimentiNC}. Un ID malformato (meno di
     * 5 segmenti) viene normalizzato e loggato come errore anziché causare un'eccezione.
     * @param Mov riga di movimento grezza
     * @return {@code true} se il movimento è fiscalmente rilevante
     */
    public static boolean MovimentoRilevante(String[] Mov){
        String ID = Mov[0];
        String IDTS[] = ID.split("_");
        //A3: un ID malformato (meno di 5 segmenti) non deve far crashare la valutazione:
        //normalizzo a 5 segmenti con tipo vuoto, così la classificazione ricade sul campo 18
        if (IDTS.length <= 4) {
            LoggerGC.ScriviErrore("MovimentoRilevante: ID transazione malformato \"" + ID + "\"");
            IDTS = java.util.Arrays.copyOf(IDTS, 5);
            for (int i = 0; i < IDTS.length; i++) if (IDTS[i] == null) IDTS[i] = "";
        }
        //P2 (ContoDerivati): ogni gamba del giroconto fra spot e conto derivati tocca le pile come nel motore (cessione in uscita
        //dallo spot, reddito da derivati in uscita dal conto, carico al valore in entrata)
        if (ContoDerivati.Attivo() && ContoDerivati.IsGirocontoP2(Mov, Principale.MappaCryptoWallet)) return true;
        Moneta m[] = Moneta.RitornaMoneteDaMov(Mov);
        String Data = Mov[1];
        boolean Pre2023EarnCostoZero = false;
        boolean Pre2023ScambiRilevanti = false;
        boolean ScambiSempreRilevanti = false;
        long long2023 = FunzioniDate.ConvertiDatainLongMinuto("2023-01-01 00:00");
        long dataLong = FunzioniDate.ConvertiDatainLongMinuto(Data);
        boolean DataSuperiore2023 = true;
        if (dataLong < long2023) {
            DataSuperiore2023 = false;
        }
        String Plusvalenze_Pre2023EarnCostoZero = DatabaseH2.Pers_Opzioni_Leggi("Plusvalenze_Pre2023EarnCostoZero");
        if (Plusvalenze_Pre2023EarnCostoZero != null && Plusvalenze_Pre2023EarnCostoZero.equalsIgnoreCase("SI")) {
            Pre2023EarnCostoZero = true;
        }
        String Plusvalenze_Pre2023ScambiRilevanti = DatabaseH2.Pers_Opzioni_Leggi("Plusvalenze_Pre2023ScambiRilevanti");
        if (Plusvalenze_Pre2023ScambiRilevanti != null && Plusvalenze_Pre2023ScambiRilevanti.equalsIgnoreCase("SI")) {
            Pre2023ScambiRilevanti = true;
        }
        String Plusvalenze_ScambiSempreRilevanti = DatabaseH2.Pers_Opzioni_Leggi("Plusvalenze_ScambiSempreRilevanti");
        if (Plusvalenze_ScambiSempreRilevanti != null && Plusvalenze_ScambiSempreRilevanti.equalsIgnoreCase("SI")) {
            ScambiSempreRilevanti = true;
        }
        //Con questa opzione decido che fare in caso di movimenti non classificati, se conteggiarli o meno
       boolean ConsideraMovimentiNC=true;
       if(DatabaseH2.Pers_Opzioni_Leggi("PL_CosiderareMovimentiNC","SI").equalsIgnoreCase("NO"))ConsideraMovimentiNC=false;
        
        
        boolean rilevante=true;
        boolean plusvalenza=true;

        //Rimborso da fallimento oltre il credito: deposito cripto o FIAT che realizza sempre (FallimentiPiattaforme)
        if (FallimentiPiattaforme.RimborsoOltreIlCredito(Mov[18])) {
            rilevante=true;
            plusvalenza=true;
        } else if (IDTS[4].equals("VC")                //Vendita Cripto Rilevante
                || IDTS[4].equals("CM"))         //Commissione Rilevante
        {
            rilevante=true;
            plusvalenza=true;
        } else if (IDTS[4].equals("RW")) //Rewards Rilevante
        {
            //A seconda dei casi può generare plusvalenza o meno
            if ((DataSuperiore2023 && Funzioni.RewardRilevante(ID))
                    || (!DataSuperiore2023 && !Pre2023EarnCostoZero && Funzioni.RewardRilevante(ID))) {
                plusvalenza = true;

            } else {
                plusvalenza = false;
            }
            rilevante = true;
        }else if (IDTS[4].equals("AC"))//Acquisto Cripto Rilvente ma no Plusvalenza
                {
            rilevante=true;
            plusvalenza=false;
        }
            else if (IDTS[4].equals("DF")//deposito Fiat
                        || IDTS[4].equals("PF")//Prelievo Fiat
                        || IDTS[4].equals("SF")//Scambio Fiat
                        || IDTS[4].equals("TI"))//Trasferimento Interno
                {
            rilevante=false;
            plusvalenza=false;
        }
        else if (IDTS[4].equals("SC"))//scambio Crypto
        {
            //NFT di una posizione di liquidita' come cripto, stessa regola del motore (PosizioniLiquidita.TipoNelloScambio)
            boolean PosizioniComeCripto = PosizioniLiquidita.ComeCripto() && !Mov[8].isBlank() && !Mov[11].isBlank();
            String Tipo1 = PosizioniLiquidita.TipoNelloScambio(m[0].Moneta, Mov[25], m[0].Tipo, Data, PosizioniComeCripto);
            String Tipo2 = PosizioniLiquidita.TipoNelloScambio(m[1].Moneta, Mov[27], m[1].Tipo, Data, PosizioniComeCripto);
            //Rimborso da fallimento trattato come permuta ordinaria: il credito ha il tipo della moneta depositata
            boolean RimborsoPermuta = FallimentiPiattaforme.Realizza(Mov[18]) && FallimentiPiattaforme.RimborsoComePermuta();
            if (RimborsoPermuta) Tipo1 = FallimentiPiattaforme.TipoNelRimborso(m[0].Moneta, Data, m[0].Tipo);
            //Stessa condizione del motore (Calcoli_PlusvalenzeNew.ElaboraMovimento, tipologia 1):
            //con ScambiSempreRilevanti attiva anche lo scambio fra monete dello stesso tipo e' rilevante.
            //Blocco, restituzione in natura e rimborso da fallimento decidono da soli (FallimentiPiattaforme)
            if (FallimentiPiattaforme.TrasferisceCosto(Mov[18])) {
                rilevante = false;
                plusvalenza = false;
            } else if (FallimentiPiattaforme.Realizza(Mov[18]) && !RimborsoPermuta) {
                rilevante = true;
                plusvalenza = true;
            } else if ((DataSuperiore2023 || !Pre2023ScambiRilevanti) && !ScambiSempreRilevanti) {
                if (Tipo1.equalsIgnoreCase(Tipo2)) {
                    rilevante = false;
                    plusvalenza = false;
                } else {
                    rilevante = true;
                    plusvalenza = true;
                }
            }else{
                rilevante = true;
                plusvalenza = true;
            }
        }
        else if (Mov[18].isBlank() && (IDTS[4].equals("DC")//Deposito Crypto, solo se non classificato: gli altri proseguono sul campo 18
                || IDTS[4].equals("PC")))//Prelievo Crypto
        {
            //Le tipologie possono essere le seguenti
            //PWN -> Trasf. su wallet morto...tolto dal lifo (prelievo)
            //PCO -> Cashout o similare (prelievo)
            //PTW -> Trasferimento tra Wallet (prelievo)
            //DTW -> Trasferimento tra Wallet (deposito)
            //DAI -> Airdrop o similare (deposito)
            //DCZ -> Costo di carico 0 (deposito)
            //DAC -> Acquisto Crypto (deposito)  
            if (Mov[18].isBlank()) {
                //Movimento non classificato
                if(ConsideraMovimentiNC){
                    rilevante = true;
                    plusvalenza = IDTS[4].equals("PC");
                    
                }
                else{
                    rilevante = false;
                    plusvalenza = false;
                }
            }
        } else if (Mov[18].contains(Derivati.MARCATORE_ADDEBITO)) {
            //PDV -> addebito per derivati: lato cripto e' una cessione (come nel motore, decisione D10)
            rilevante=true;
            plusvalenza=true;
        } else if (Mov[18].contains("PWN")) {
            //PWN -> Trasf. su wallet morto...tolto dal lifo (prelievo)
            rilevante=false;
            plusvalenza=false;
        }  else if (Mov[18].contains("PCO")) {
            rilevante=true;
            plusvalenza=false;
        }else if (Mov[18].contains("DAI") || Mov[18].contains("DCZ")) {
            //A seconda dei casi può generare plusvalenza o meno
            //plusvalenza è true se rispetta queste condizioni altrimenti è false
            plusvalenza = (DataSuperiore2023 && Funzioni.RewardRilevante(ID))|| 
                          (!DataSuperiore2023 && !Pre2023EarnCostoZero && Funzioni.RewardRilevante(ID));
            rilevante = true;
        }
        else if (Mov[18].contains("PTW") || Mov[18].contains("DTW")) {
            //Trasferimento tra wallet
            rilevante=false;
            plusvalenza=false;
        }
        else if (Mov[18].contains("DAC")||Mov[18].contains("DDO")||Mov[18].contains(Derivati.MARCATORE_ACCREDITO)) {
            //Acquisto Crypto (DDV: accredito da derivati, la moneta entra al valore del momento)
            rilevante=true;
            plusvalenza=false;
        }
        return rilevante;
    }
        
    
    
    /**
     * Data di decorrenza e-money registrata per {@code Token} in {@link Principale#Mappa_EMoney},
     * oppure {@code null} se il token non e' un e-money token.
     * <p>Il confronto e' <b>case-insensitive per impostazione predefinita</b>: un token indicato
     * nella tabella EMONEY come {@code "EURe"} viene riconosciuto anche se nei movimenti compare
     * come {@code "EURE"} o {@code "eure"}. La corrispondenza esatta (stessa capitalizzazione)
     * ha comunque la precedenza. Un token marcato <i>case sensitive</i>
     * ({@link Principale#Mappa_EMoney_CaseSensitive} = {@code "SI"}) viene riconosciuto solo con
     * la capitalizzazione identica: serve per i rari casi in cui due token distinti differiscono
     * unicamente per maiuscole/minuscole e solo uno e' e-money.
     *
     * @param Token simbolo del token cercato
     * @return la data di decorrenza (formato {@code yyyy-MM-dd}), o {@code null}
     */
    public static String DataDecorrenzaEmoney(String Token) {
        if (Token == null) return null;
        //1 - corrispondenza esatta: vale sempre, anche per i token case sensitive
        String esatta = Principale.Mappa_EMoney.get(Token);
        if (esatta != null) return esatta;
        //2 - corrispondenza case-insensitive: solo sui token NON marcati case sensitive
        for (java.util.Map.Entry<String, String> e : Principale.Mappa_EMoney.entrySet()) {
            if (e.getKey().equalsIgnoreCase(Token)
                    && !"SI".equalsIgnoreCase(Principale.Mappa_EMoney_CaseSensitive.get(e.getKey()))) {
                return e.getValue();
            }
        }
        return null;
    }

    /**
     * Restituisce il tipo effettivo di un token alla data indicata: se il token è classificato come
     * {@code "Crypto"} ma è presente in {@link Principale#Mappa_EMoney} con una data di conversione a e-money
     * anteriore o uguale alla data dello scambio, il tipo restituito diventa {@code "EMoney"}.
     * @param Token simbolo del token
     * @param Data data dello scambio
     * @param Tipologia tipo dichiarato del token
     * @return {@code "EMoney"} se il token è diventato e-money entro la data indicata, altrimenti {@code Tipologia} invariata
     */
    public static String RitornaTipoCrypto(String Token,String Data,String Tipologia) {
       String Tipo=Tipologia;
       String DataEmoney=DataDecorrenzaEmoney(Token);
       if(Tipologia.equalsIgnoreCase("Crypto")&&DataEmoney!=null){
           long dataemoney=FunzioniDate.ConvertiDatainLong(DataEmoney);
           long datascambio=FunzioniDate.ConvertiDatainLong(Data);
           if (datascambio>=dataemoney) Tipo="EMoney";
       }
       return Tipo;
   }
    
    
      /**
       * Determina se una reward (staking, airdrop, cashback, earn, reward generico) genera plusvalenza,
       * in base alla sottostringa contenuta nella descrizione del movimento (campo 5) e alla relativa opzione
       * personale ({@code PDD_CashBack}, {@code PDD_Staking}, {@code PDD_Airdrop}, {@code PDD_Earn},
       * {@code PDD_Reward}, {@code PDD_Interessi}, tutte con default {@code "SI"}). Si applica solo ai movimenti classificati come
       * reward alla fonte ({@code RW}) o riclassificati come tali ({@code DAI} nel campo 18); per ogni altro
       * movimento (o se il movimento non è trovato o l'ID è malformato) restituisce sempre {@code true} come
       * comportamento prudente di default.
       * @param ID identificativo del movimento
       * @return {@code true} se la reward è fiscalmente rilevante
       */
      public static boolean RewardRilevante(String ID) {

       String[] Mov=MappaCryptoWallet.get(ID);
       String IDTS[]=ID.split("_");
       //A2/A3: movimento assente dalla mappa o ID malformato (meno di 5 segmenti):
       //non posso stabilire il tipo, considero la reward fiscalmente rilevante (default prudente)
       if (Mov == null || IDTS.length <= 4) {
           LoggerGC.ScriviErrore("RewardRilevante: movimento \"" + ID + "\" " + (Mov == null ? "non trovato nella mappa" : "con ID malformato"));
           return true;
       }
       String TipoTrasf=Mov[18].split("-")[0].trim();

       //Perchè sia una reward devo verificare se è classificata come tale alla fonte (RW)
       //oppure se è stata classificata dopo quindi DAI
       if (IDTS[4].equals("RW")||
              TipoTrasf.equals("DAI") ){
           
           String Opzione = OpzioneReward(Mov[5]);
           if (Opzione != null) return DatabaseH2.Pers_Opzioni_Leggi(Opzione,"SI").equalsIgnoreCase("SI");
           return true;

       }
       //se non soddisfa nessuno dei casi sopra allora metto che è fiscalmente rilevante
       return true;
      

   }  
    
      /**
       * L'opzione delle {@code Opzioni Rewards} che decide una reward, dalla prima parola trovata nella descrizione (campo 5):
       * cashback, staking, airdrop, earn, reward, poi interessi. Unica copia dell'ordine, usata da {@link #RewardRilevante} e
       * dall'archivio delle dichiarazioni. Gli interessi vengono per ultimi, così una reward che contiene un'altra parola resta
       * com'era: ci ricadono gli interessi degli aToken AAVE ({@code AaveAutomatico.CAMPO5_INTERESSI}) e ogni altro provento
       * detto interessi, che fino al 04/12/2026 erano sempre proventi.
       * @param campo5 la descrizione del movimento
       * @return il nome dell'opzione personale ({@code PDD_...}), {@code null} se la descrizione non ne contiene nessuna
       */
      static String OpzioneReward(String campo5) {
          String d = campo5 == null ? "" : campo5.toUpperCase();
          if (d.contains("CASHBACK")) return "PDD_CashBack";
          if (d.contains("STAKING")) return "PDD_Staking";
          if (d.contains("AIRDROP")) return "PDD_Airdrop";
          if (d.contains("EARN")) return "PDD_Earn";
          if (d.contains("REWARD")) return "PDD_Reward";
          if (d.contains("INTERESS") || d.contains("INTEREST")) return OPZIONE_REWARD_INTERESSI;
          return null;
      }

      /** Opzione della casella <i>Interessi</i> di <i>Opzioni Rewards</i> (default {@code "SI"}, provento). */
      static final String OPZIONE_REWARD_INTERESSI = "PDD_Interessi";

      /**
       * @return vero se fino all'anno indicato compreso c'è una reward decisa dalla casella <i>Interessi</i>: solo allora
       *         l'opzione spenta entra nell'archivio delle dichiarazioni (anche le reward degli anni prima cambiano i costi)
       */
      static boolean RewardInteressiFinoAllAnno(String Anno) {
          if (Anno == null) return false;
          for (String[] v : MappaCryptoWallet.values()) {
              if (v[1] == null || v[1].length() < 4 || v[1].substring(0, 4).compareTo(Anno) > 0) continue;
              String[] p = v[0].split("_");
              boolean Reward = (p.length > 4 && p[4].equals("RW")) || (v[18] != null && v[18].split("-")[0].trim().equals("DAI"));
              if (Reward && OPZIONE_REWARD_INTERESSI.equals(OpzioneReward(v[5]))) return true;
          }
          return false;
      }

      /**
       * Determina se un movimento di cashback (classificato come reward {@code RW} o riclassificato {@code DAI})
       * deve essere trattato fiscalmente come fiat invece che come reward crypto, in base all'opzione personale
       * {@code CashBackComeFIAT} (default {@code "NO"}) e, se attiva, all'anno del movimento rispetto alla soglia
       * configurata in {@code CashBackComeFIATAnno} (default 2010, quindi applicata a tutti gli anni se non impostata).
       * Restituisce {@code false} se il movimento non è trovato, l'ID è malformato o non ha un anno iniziale valido,
       * o se non è classificato come cashback.
       * @param ID identificativo del movimento
       * @return {@code true} se il cashback va trattato come fiat
       */
      public static boolean CashbackComeFIAT(String ID) {

       String[] Mov=MappaCryptoWallet.get(ID);
       String IDTS[]=ID.split("_");
       //A2/A3: movimento assente dalla mappa o ID malformato (meno di 5 segmenti o senza
       //anno iniziale): non posso applicare l'assimilazione a fiat, la reward resta tassata
       if (Mov == null || IDTS.length <= 4) {
           LoggerGC.ScriviErrore("CashbackComeFIAT: movimento \"" + ID + "\" " + (Mov == null ? "non trovato nella mappa" : "con ID malformato"));
           return false;
       }
       String TipoTrasf=Mov[18].split("-")[0].trim();
       int AnnoInt;
       try {
           AnnoInt=Integer.parseInt(Mov[0].substring(0, 4));
       } catch (NumberFormatException | StringIndexOutOfBoundsException ex) {
           LoggerGC.ScriviErrore("CashbackComeFIAT: ID \"" + ID + "\" senza anno iniziale valido");
           return false;
       }
       
       boolean CashbackComeFiat=false;
       
       //Perchè sia una reward devo verificare se è classificata come tale alla fonte (RW) 
       //oppure se è stata classificata dopo quindi DAI
       if (IDTS[4].equals("RW")||
              TipoTrasf.equals("DAI") ){
           
           if (Mov[5].toUpperCase().contains("CASHBACK"))
           {               
               CashbackComeFiat = DatabaseH2.Pers_Opzioni_Leggi("CashBackComeFIAT","NO").equalsIgnoreCase("SI");
               if (CashbackComeFiat) {
                   String AnnoDB = DatabaseH2.Pers_Opzioni_Leggi("CashBackComeFIATAnno");
                   int AnnoDBInt = 2010;
                   if (AnnoDB != null && !AnnoDB.isBlank()) {
                       AnnoDBInt = Integer.parseInt(AnnoDB);
                   }
                   CashbackComeFiat=AnnoInt>=AnnoDBInt;
               }
           }           
           
           else return CashbackComeFiat;

       }
       //se non soddisfa nessuno dei casi sopra allora metto che è fiscalmente rilevante
       return CashbackComeFiat;
      

   }  
    
    
        /**
         * Costruisce le due monete (uscente ed entrante) coinvolte in un movimento, a partire dai suoi campi grezzi.
         * @param ID identificativo del movimento
         * @return array di 2 elementi: {@code [0]} moneta uscente, {@code [1]} moneta entrante
         */
        public static Moneta[] RitornaMoneteDaID(String ID){
            //Moneta[0] sarà la moneta uscente
            //Moneta[1] srà quella entrante
            Moneta m[]=new Moneta[2];
            String[] Mov=MappaCryptoWallet.get(ID);
            m[0]=new Moneta();
            m[0].Moneta=Mov[8];
            m[0].MonetaAddress=Mov[26];
            m[0].Prezzo=Mov[15];
            m[0].Qta=Mov[10];
            m[0].Rete=TrovaReteDaID(ID);
            m[0].Tipo=Mov[9];
            m[1]=new Moneta();
            m[1].Moneta=Mov[11];
            m[1].MonetaAddress=Mov[28];
            m[1].Prezzo=Mov[15];
            m[1].Qta=Mov[13];
            m[1].Rete=TrovaReteDaID(ID);
            m[1].Tipo=Mov[12];
            return m;
        }
        
        /**
         * Verifica se un nome di moneta è marcato come scam, riconoscendo la convenzione interna del suffisso {@code " **"}.
         * @param Nome nome della moneta da verificare
         * @return {@code true} se il nome termina con {@code " **"}
         */
        public static boolean isSCAM(String Nome){
            boolean SCAM=false;
            int Lnome=Nome.length();
            //verifico se la moneta è già considerata come scam
            if (Lnome>3 && " **".equals(Nome.substring(Lnome-3, Lnome))){
                SCAM=true;
            }
            return SCAM;
        }
        
        /**
         * Converte una riga di movimento da array di {@link String} ad array di {@link Object}, trasformando in
         * {@link BigDecimal} le colonne 15 (prezzo) e 19 (plusvalenza) e lasciando le altre colonne come stringa.
         * Se la colonna 19 è vuota viene trattata come {@code "0"}.
         * @param riga riga di movimento grezza
         * @return la riga convertita, con le colonne 15 e 19 come {@link BigDecimal}
         */
        public static Object[] Converti_String_Object(String[] riga){
            Object ritorno[]=new Object[riga.length];
           /* ritorno=riga.clone();
            ritorno[15]=new BigDecimal(riga[15]);
            ritorno[19]=new BigDecimal(riga[19]);*/
            for (int i=0;i<ritorno.length;i++){
                
                if (i==19||i==15){
                    //Questo imposta la plusvalenza a zero qualora non esista
                    if(i==19&&riga[i].isBlank())riga[i]="0";
                 //  if (!Funzioni.isNumeric(riga[i], false))System.out.println("a-"+riga[i]+"-a");
                    ritorno[i]=new BigDecimal(riga[i]);
                }else
                  {
                      ritorno[i]=riga[i];
                  }  
            }
            return ritorno;
        }
        
       /* public static boolean noData(String Valore){
            boolean noData=false;
            //verifico se la moneta è già considerata come scam
            if (Valore==null||Valore.trim().equals("")){
                noData=true;
            }
            return noData;
        }*/
        
    /**
     * @param valore stringa da verificare
     * @return {@code true} se {@code valore} è {@code null} o vuota/composta solo da spazi
     */
    public static boolean noData(String valore) {
        return valore == null || valore.isBlank();
    }

        
        /**
         * Determina la rete blockchain associata a un movimento a partire dal suo ID: se il movimento è già in
         * {@link Principale#MappaCryptoWallet}, delega a {@link #TrovaReteDaIMovimento}; altrimenti ricava la
         * rete direttamente dall'ID, riconoscendo il formato automatico {@code BC.<rete>....} (con uno dei
         * prefissi validi) o il formato manuale {@code ...(<rete>)} (solo se la rete è tra quelle supportate).
         * @param ID identificativo del movimento
         * @return il codice della rete individuata, oppure {@code null} se non determinabile
         */
        public static String TrovaReteDaID(String ID) {
        if (MappaCryptoWallet.get(ID) != null) {
            return TrovaReteDaIMovimento(Principale.MappaCryptoWallet.get(ID));
        } else {
            String Rete = null;
            //System.out.println(ID);
            //per trovare la rete devo scindere l'ID in più parti e verificarne alcune caratteristiche

            String IDSplittato[] = ID.split("_");
            String IDDettSplittato[] = IDSplittato[1].split("\\.");
            List<String> prefixValidi = Arrays.asList("BC", "00BC", "01BC", "02BC", "03BC", "04BC");
            if ((IDDettSplittato.length == 4 || IDDettSplittato.length == 5)
                    && prefixValidi.contains(IDDettSplittato[0].toUpperCase())) {//00BC viene usato negli scambi differiti automatici
                Rete = IDDettSplittato[1];
                return Rete;
            }

            //Se il primo if non trova la rete la cerco tra i movimenti manuali, a patto che la chain sia supportata
            if (IDSplittato[1].contains("(") && IDSplittato[1].contains(")") && IDSplittato[1].split("\\(").length > 1) {
                // String Mov[] = MappaCryptoWallet.get(ID);
                String ret = IDSplittato[1].split("\\(")[1].split("\\)")[0].trim();
                if (MappaRetiSupportate.get(ret) != null) {//se è una chain supportata allora la gestisco come tale
                    Rete = ret;
                    return Rete;
                }
            }

            return Rete;
        }
    }
        
        /**
         * Determina la rete blockchain di un movimento, usando la cache nel campo 34 se già valorizzata,
         * altrimenti ricavandola dall'ID: formato automatico {@code BC.<rete>....} (con uno dei prefissi validi
         * in {@link #PREFISSI_VALIDI_TrovaReteDaIMovimento}, la rete trovata viene poi salvata nel campo 34 per
         * le chiamate successive), o formato manuale {@code ...(<rete>)} (solo se la rete è tra quelle
         * supportate in {@link Principale#MappaRetiSupportate}, in questo caso non viene salvata in cache).
         * @param mov riga di movimento grezza
         * @return il codice della rete individuata, oppure {@code null} se non determinabile
         */
        public static String TrovaReteDaIMovimento(String[] mov){
        //boolean controllaAddress=false;
        //String Rete=null;
        String ID=mov[0];
        if (!mov[34].isBlank()) {
            //se è valorizzato a N ritorno null altrimenti ritorno il valore della rete NON PIU GESTITO COSI
           // return mov[34].equals("N") ? null : mov[34];
           //Se il boolean controllaAddress è true verifico anche gli address e se questi sono vuoti anche la rete la restituisco vuota
           //if(controllaAddress&&mov[28].isBlank()&&mov[26].isBlank())return "";
           //Altrimenti la valorizzo così com'è.
           //System.out.println(mov[34]);
           return mov[34];
        }
        // Se è blank, prosegue senza return
        
        //System.out.println(ID);
        //per trovare la rete devo scindere l'ID in più parti e verificarne alcune caratteristiche

            String IDSplittato[]=ID.split("_");
            String IDDettSplittato[]=IDSplittato[1].split("\\.");
           // List<String> prefixValidi = Arrays.asList("BC", "00BC", "01BC", "02BC", "03BC", "04BC", "ZZBC");
            if ((IDDettSplittato.length==4 ||IDDettSplittato.length==5) && 
                //    PREFISSI_VALIDI_TrovaReteDaIMovimento.contains(IDDettSplittato[0].toUpperCase())){//00BC viene usato negli scambi differiti automatici
                PREFISSI_VALIDI_TrovaReteDaIMovimento.contains(IDDettSplittato[0].toUpperCase())){//00BC viene usato negli scambi differiti automatici
                //Rete=IDDettSplittato[1];
                mov[34]=IDDettSplittato[1];
                //System.out.println(Rete);
                return mov[34];
            }

         
            //Se il primo if non trova la rete la cerco tra i movimenti manuali, a patto che la chain sia supportata
            if (IDSplittato[1].contains("(") && IDSplittato[1].contains(")")&& IDSplittato[1].split("\\(").length > 1) {
               // String Mov[] = MappaCryptoWallet.get(ID);
                String ret=IDSplittato[1].split("\\(")[1].split("\\)")[0].trim();
                if (MappaRetiSupportate.containsKey(ret)) {//se è una chain supportata allora la gestisco come tale
                   /* Rete = ret;
                    System.out.println(Rete);*/
                    return ret;
                }
            }
        
       // if (Rete==null)mov[34]="N";//N Significa che non ha reti, per ora non lo metto, preferisco che venga ogni volta controllato se la rete è valida
        return null;
           // return "";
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
     * Verifica se una stringa rappresenta un numero decimale valido.
     * @param str stringa da verificare
     * @param CampoVuotoContacomeNumero se {@code true}, una stringa vuota/composta solo da spazi è considerata numerica
     * @return {@code true} se {@code str} è un {@link BigDecimal} valido (o vuota con {@code CampoVuotoContacomeNumero=true}), {@code false} se {@code null} o non numerica
     */
    public static boolean isNumeric(String str, boolean CampoVuotoContacomeNumero) {
        
        if (str==null)return false;
        //ritorna vero se il campo è vuoto oppure è un numero
        if (CampoVuotoContacomeNumero && str.isBlank()) {
            return true;
        }
        try {
            BigDecimal B = new BigDecimal(str);
        } catch (NumberFormatException nfe) {
            //System.out.println(nfe);
            return false;
        }
        return true;

    }

    /**
     * Filtro rapido che scarta i valori che {@link BigDecimal#BigDecimal(String)} rifiuterebbe
     * sicuramente, senza costruire l'eccezione. Riconosce la sola grammatica accettata da
     * {@code BigDecimal}: segno opzionale, cifre con eventuale punto decimale (almeno una cifra
     * nella mantissa) ed eventuale esponente {@code e/E} con segno opzionale e almeno una cifra.
     * <p>
     * <b>È volutamente asimmetrico</b>: non deve MAI scartare una stringa che {@code BigDecimal}
     * accetterebbe (un falso negativo cambierebbe i totali), mentre un falso positivo è innocuo
     * perché il chiamante tenta comunque la conversione dentro un {@code try/catch}. Per questo
     * accetta anche la notazione scientifica, che è il formato in cui {@code BigDecimal.toString()}
     * emette le quantità piccole (es. {@code 2.5E-9}).
     *
     * @param s stringa da esaminare (non {@code null})
     * @return {@code false} solo se la stringa non è certamente un numero
     */
    private static boolean PuoEssereNumero(String s) {
        int n = s.length();
        if (n == 0) return false;

        int i = 0;
        char c = s.charAt(i);
        if (c == '+' || c == '-') i++;

        //mantissa: cifre, al massimo un punto decimale, almeno una cifra in tutto
        boolean cifraMantissa = false;
        boolean punto = false;
        while (i < n) {
            c = s.charAt(i);
            if (c >= '0' && c <= '9') { cifraMantissa = true; i++; }
            else if (c == '.' && !punto) { punto = true; i++; }
            else break;
        }
        if (!cifraMantissa) return false;
        if (i == n) return true;

        //esponente: e/E, segno opzionale, almeno una cifra, poi deve finire la stringa
        c = s.charAt(i);
        if (c != 'e' && c != 'E') return false;
        i++;
        if (i < n) {
            c = s.charAt(i);
            if (c == '+' || c == '-') i++;
        }
        boolean cifraEsponente = false;
        while (i < n) {
            c = s.charAt(i);
            if (c < '0' || c > '9') return false;
            cifraEsponente = true;
            i++;
        }
        return cifraEsponente;
    }

    /**
     * Converte in {@link BigDecimal} il valore di una cella di tabella, restituendo {@code null}
     * se non è un numero. Pensata per i cicli su molte celle (vedi
     * {@link Tabelle#Tabelle_getSommeColonne}), dove il costo dominante non è la conversione ma
     * la costruzione della {@link NumberFormatException} sulle celle non numeriche (date, ID,
     * simboli token, indirizzi): la maggior parte delle celle viene scartata da
     * {@link #PuoEssereNumero} senza lanciare nulla.
     * <p>
     * Se il valore è già un {@code BigDecimal} (nella tabella principale le colonne 15 e 19 lo
     * sono, vedi {@link #Converti_String_Object}) viene restituito così com'è, senza passare da
     * {@code toString()}.
     *
     * @param valore contenuto della cella, tipicamente da {@code TableModel.getValueAt}
     * @return il valore convertito, oppure {@code null} se {@code null}, vuoto o non numerico
     */
    public static BigDecimal NumeroONull(Object valore) {
        if (valore == null) return null;
        if (valore instanceof BigDecimal bd) return bd;

        String s = valore.toString();
        if (!PuoEssereNumero(s)) return null;
        try {
            return new BigDecimal(s);
        } catch (NumberFormatException nfe) {
            //rete di sicurezza: PuoEssereNumero è volutamente permissivo
            return null;
        }
    }

/**
 * Verifica la validità di una API key Moralis effettuando una richiesta minimale (numero ultimo blocco Ethereum).
 * @param apiKey API key da validare
 * @return {@code true} se la richiesta risponde con codice HTTP 200, {@code false} altrimenti (inclusi gli errori di rete)
 */
public static boolean isApiKeyValidaMoralis(String apiKey) {
    try {
        // SUPEREFFICIENTE - solo numero blocco!
        URL url = new URL("https://deep-index.moralis.io/api/v2.2/latestBlockNumber/eth");
        HttpURLConnection con = (HttpURLConnection) url.openConnection();
        con.setRequestMethod("GET");
        con.setRequestProperty("X-API-Key", apiKey);
        
        int status = con.getResponseCode();
        System.out.println("Stato Moralis (latestBlock): " + status);
        return status == 200;
    } catch (IOException e) {
        LoggerGC.ScriviErrore(e);
        return false;
    }
}







    
    /**
     * Verifica la validità di una API key Etherscan (v2, chain Ethereum) effettuando una richiesta {@code eth_blockNumber}.
     * @param ApiKey API key da validare
     * @return {@code true} se la risposta è una richiesta JSON-RPC 2.0 andata a buon fine, {@code false} altrimenti (inclusi gli errori di rete o parsing)
     */
    public static boolean isApiKeyValidaEtherscan(String ApiKey) {
       // return true;
        String ETHERSCAN_URL = "https://api.etherscan.io/v2/api?chainid=1&module=proxy&action=eth_blockNumber&apikey=";
        OkHttpClient client = HTTP_CLIENT;
        String url = ETHERSCAN_URL + ApiKey;
        Request request = new Request.Builder().url(url).build();
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                return false; // Errore di connessione o chiave non valida
            }
            String responseBody = response.body().string();
            //System.out.println(responseBody);
            //Risposta se ok -> {"jsonrpc":"2.0","id":83,"result":"0x14f857d"}
            //Risposta se non ok -> {"status": "0","message": "NOTOK","result": "Invalid API Key"}
            // Parsing JSON con Gson
            JsonObject json = JsonParser.parseString(responseBody).getAsJsonObject();
            return json.has("jsonrpc") && "2.0".equals(json.get("jsonrpc").getAsString());
        } catch (Exception e) {
           // e.printStackTrace();
            LoggerGC.ScriviErrore(e);
            return false;
        }
    }
    
    /**
     * Verifica la validità di una API key per l'explorer Cronos effettuando una richiesta {@code eth_blockNumber}.
     * @param ApiKey API key da validare
     * @return {@code true} se la risposta è una richiesta JSON-RPC 2.0 andata a buon fine, {@code false} altrimenti (inclusi gli errori di rete o parsing)
     */
    public static boolean isApiKeyValidaCronos(String ApiKey) {
       // return true;
        String ETHERSCAN_URL = "https://explorer-api.cronos.org/mainnet/api/v2?module=proxy&action=eth_blockNumber&apikey=";
        OkHttpClient client = HTTP_CLIENT;
        String url = ETHERSCAN_URL + ApiKey;
        Request request = new Request.Builder().url(url).build();
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                return false; // Errore di connessione o chiave non valida
            }
            String responseBody = response.body().string();
            //System.out.println(responseBody);
            //Risposta se ok -> {"jsonrpc":"2.0","id":83,"result":"0x14f857d"}
            //Risposta se non ok -> {"status": "0","message": "NOTOK","result": "Invalid API Key"}
            // Parsing JSON con Gson
            JsonObject json = JsonParser.parseString(responseBody).getAsJsonObject();
            return json.has("jsonrpc") && "2.0".equals(json.get("jsonrpc").getAsString());
        } catch (Exception e) {
           // e.printStackTrace();
            LoggerGC.ScriviErrore(e);
            return false;
        }
    }

    

    /**
     * Verifica la validità di una API key coingecko effettuando una richiesta all'endpoint {@code /ping}.
     * @param ApiKey API key da validare
     * @return {@code true} se la risposta contiene il campo {@code gecko_says}, {@code false} altrimenti (inclusi gli errori di rete o parsing)
     */
    public static boolean isApiKeyValidaCoingecko(String ApiKey) {
        OkHttpClient client = HTTP_CLIENT;
        Request request = new Request.Builder().url("https://api.coingecko.com/api/v3/ping").get().addHeader("accept", "application/json").addHeader("x-cg-demo-api-key", ApiKey).build();
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                return false; // Errore di connessione o chiave non valida
            }
            String responseBody = response.body().string();
            //System.out.println(responseBody);
            // Parsing JSON con Gson
            JsonObject json = JsonParser.parseString(responseBody).getAsJsonObject();
            return json.has("gecko_says");
        } catch (Exception e) {
            System.out.println("Trans_Solana.isApiKeyValidaCoingecko " + e.getMessage());
            return false;
        }
    }

    /**
     * Controlla i file di una cartella di configurazione locale rispetto alla corrispondente cartella
     * del repository GitHub e aggiorna quelli obsoleti o mancanti.
     * <p>Il confronto avviene sullo sha blob git, quindi non scarica nulla se il contenuto coincide.
     * Il download passa da {@code scaricaBytesDaUrl}, che restituisce i byte grezzi: va bene anche per i
     * file binari (loghi PNG).
     * <p><b>Nota di retrocompatibilità:</b> la cartella {@code ImportConfig/} del repository non va
     * svuotata né rimossa. Le versioni installate prima dell'introduzione di {@code config/} continuano
     * a sincronizzarsi da lì e cancellano i propri file marcati {@code "centralizzato": true} che non
     * trovano più nel repository.
     *
     * @param cartellaLocale path assoluta della cartella locale da allineare
     * @param pathRepo path della cartella nel repository (es. {@code "config/importmappe"})
     * @param estensione estensione dei file da considerare, minuscola e con il punto (es. {@code ".json"})
     * @param cancellaOrfaniCentralizzati se {@code true} cancella i file locali marcati
     *        {@code "centralizzato": true} non più presenti nel repository; da tenere a {@code false}
     *        per le cartelle che non contengono JSON (il parse fallirebbe su ogni file)
     * @return lista dei nomi dei file effettivamente aggiornati/scaricati
     */
    public static List<String> AggiornamentoConfigDaRepository(String cartellaLocale, String pathRepo,
            String estensione, boolean cancellaOrfaniCentralizzati) {
        List<String> fileAggiornati = new ArrayList<>();
        String apiUrl = "https://api.github.com/repos/" + REPO_GITHUB + "/contents/" + pathRepo + "?ref=" + BRANCH_GITHUB;

        OkHttpClient client = HTTP_CLIENT;
        Request request = new Request.Builder()
                .url(apiUrl)
                .header("User-Agent", "GiacenzeCrypto")
                .header("Accept", "application/vnd.github.v3+json")
                .build();

        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                System.out.println("AggiornamentoConfig [" + pathRepo + "]: risposta API GitHub non valida, codice " + response.code());
                return fileAggiornati;
            }

            JsonArray files = JsonParser.parseString(response.body().string()).getAsJsonArray();

            Set<String> nomiRemoti = new HashSet<>();
            for (JsonElement el : files) {
                JsonObject file = el.getAsJsonObject();
                if (!"file".equals(file.get("type").getAsString())) continue;

                String name = file.get("name").getAsString();
                if (!name.toLowerCase().endsWith(estensione)) continue;

                nomiRemoti.add(name);
                if (allineaFileConfig(client, pathRepo, cartellaLocale, name,
                        file.get("sha").getAsString(), file.get("download_url").getAsString(), ".json".equals(estensione))) {
                    fileAggiornati.add(name);
                }
            }

            // Cancella file locali centralizzati non più presenti nel repository
            if (cancellaOrfaniCentralizzati && !nomiRemoti.isEmpty()) {
                cancellaConfigOrfani(cartellaLocale, pathRepo, estensione, nomiRemoti);
            }
        } catch (Exception e) {
            System.out.println("AggiornamentoConfig [" + pathRepo + "]: errore durante il controllo - " + e.getMessage());
            LoggerGC.ScriviErrore(e);
        }

        return fileAggiornati;
    }

    /**
     * Cartella di configurazione da allineare al repository, usata da
     * {@link #AggiornamentoConfigDaRepositoryUnicaChiamata(List)}.
     */
    public static class CartellaConfig {

        /** Path assoluta della cartella locale da allineare. */
        public final String cartellaLocale;
        /** Nome della sottocartella dentro {@code config/} nel repository (es. {@code "importmappe"}). */
        public final String sottoCartellaRepo;
        /** Estensione dei file da considerare, minuscola e con il punto (es. {@code ".json"}). */
        public final String estensione;
        /** Se cancellare i file locali marcati {@code "centralizzato": true} spariti dal repository. */
        public final boolean cancellaOrfaniCentralizzati;

        public CartellaConfig(String cartellaLocale, String sottoCartellaRepo, String estensione,
                boolean cancellaOrfaniCentralizzati) {
            this.cartellaLocale = cartellaLocale;
            this.sottoCartellaRepo = sottoCartellaRepo;
            this.estensione = estensione;
            this.cancellaOrfaniCentralizzati = cancellaOrfaniCentralizzati;
        }

        /** @return il path della cartella nel repository, usato nei log (es. {@code "config/loghi"}). */
        String pathRepo() {
            return RADICE_CONFIG_REPO + "/" + sottoCartellaRepo;
        }
    }

    /**
     * Allinea in una sola chiamata all'API GitHub tutte le sottocartelle di {@code config/}.
     * <p>Invece di un {@code contents/<cartella>} per cartella, chiede l'albero git della sola radice
     * {@code config} con {@code recursive=1}: una richiesta restituisce nome e sha blob di ogni file di
     * tutte le sottocartelle. Il confronto sullo sha e il download restano identici a quelli di
     * {@link #AggiornamentoConfigDaRepository}, e i file veri e propri si scaricano da
     * {@code raw.githubusercontent.com}, che non consuma quota API.
     * <p>Se l'albero non è disponibile (errore di rete, risposta non valida) o è {@code truncated},
     * si ripiega sul metodo per cartella, che fa di nuovo una chiamata per cartella ma è comunque
     * corretto.
     * <p><b>La cancellazione degli orfani non parte mai su un elenco vuoto:</b> una sottocartella che non
     * compare nell'albero viene trattata come "elenco non disponibile", non come "cartella vuota nel
     * repository". Senza questa cautela un albero incompleto svuoterebbe {@code config/importmappe/} e
     * bloccherebbe tutti gli import nativi.
     *
     * @param cartelle cartelle da allineare
     * @return mappa {@code sottoCartellaRepo} → nomi dei file effettivamente aggiornati/scaricati
     */
    public static Map<String, List<String>> AggiornamentoConfigDaRepositoryUnicaChiamata(List<CartellaConfig> cartelle) {
        Map<String, List<String>> risultato = new HashMap<>();
        for (CartellaConfig c : cartelle) {
            risultato.put(c.sottoCartellaRepo, new ArrayList<>());
        }

        String apiUrl = "https://api.github.com/repos/" + REPO_GITHUB + "/git/trees/"
                + BRANCH_GITHUB + ":" + RADICE_CONFIG_REPO + "?recursive=1";

        OkHttpClient client = HTTP_CLIENT;
        Request request = new Request.Builder()
                .url(apiUrl)
                .header("User-Agent", "GiacenzeCrypto")
                .header("Accept", "application/vnd.github.v3+json")
                .build();

        // sottoCartella -> (nome file -> sha blob)
        Map<String, Map<String, String>> remoti = new HashMap<>();
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                System.out.println("AggiornamentoConfig: albero GitHub non disponibile, codice " + response.code()
                        + " - ripiego sulle chiamate per cartella");
                return AggiornamentoConfigPerCartella(cartelle);
            }

            JsonObject albero = JsonParser.parseString(response.body().string()).getAsJsonObject();
            if (albero.has("truncated") && albero.get("truncated").getAsBoolean()) {
                System.out.println("AggiornamentoConfig: albero GitHub troncato - ripiego sulle chiamate per cartella");
                return AggiornamentoConfigPerCartella(cartelle);
            }

            for (JsonElement el : albero.getAsJsonArray("tree")) {
                JsonObject nodo = el.getAsJsonObject();
                if (!"blob".equals(nodo.get("type").getAsString())) continue;

                String path = nodo.get("path").getAsString();
                int sep = path.indexOf('/');
                // Solo i file direttamente dentro una sottocartella: un eventuale annidamento più
                // profondo verrebbe altrimenti appiattito nella cartella locale.
                if (sep <= 0 || path.indexOf('/', sep + 1) >= 0) continue;

                String sottoCartella = path.substring(0, sep);
                String name = path.substring(sep + 1);
                remoti.computeIfAbsent(sottoCartella, k -> new TreeMap<>()).put(name, nodo.get("sha").getAsString());
            }
        } catch (Exception e) {
            System.out.println("AggiornamentoConfig: errore nella lettura dell'albero GitHub - " + e.getMessage()
                    + " - ripiego sulle chiamate per cartella");
            LoggerGC.ScriviErrore(e);
            return AggiornamentoConfigPerCartella(cartelle);
        }

        for (CartellaConfig c : cartelle) {
            String pathRepo = c.pathRepo();
            Map<String, String> fileRemoti = remoti.get(c.sottoCartellaRepo);
            if (fileRemoti == null || fileRemoti.isEmpty()) {
                System.out.println("AggiornamentoConfig [" + pathRepo + "]: nessun file nell'albero, cartella ignorata");
                continue;
            }

            Set<String> nomiRemoti = new HashSet<>();
            for (Map.Entry<String, String> e : fileRemoti.entrySet()) {
                String name = e.getKey();
                if (!name.toLowerCase().endsWith(c.estensione)) continue;
                nomiRemoti.add(name);
                try {
                    String downloadUrl = urlRawGitHub(c.sottoCartellaRepo, name);
                    if (allineaFileConfig(client, pathRepo, c.cartellaLocale, name, e.getValue(), downloadUrl,
                            ".json".equals(c.estensione))) {
                        risultato.get(c.sottoCartellaRepo).add(name);
                    }
                } catch (Exception ex) {
                    System.out.println("AggiornamentoConfig [" + pathRepo + "]: errore su " + name + " - " + ex.getMessage());
                    LoggerGC.ScriviErrore(ex);
                }
            }

            if (c.cancellaOrfaniCentralizzati && !nomiRemoti.isEmpty()) {
                cancellaConfigOrfani(c.cartellaLocale, pathRepo, c.estensione, nomiRemoti);
            }
        }

        return risultato;
    }

    /** Ripiego di {@link #AggiornamentoConfigDaRepositoryUnicaChiamata(List)}: una chiamata per cartella. */
    private static Map<String, List<String>> AggiornamentoConfigPerCartella(List<CartellaConfig> cartelle) {
        Map<String, List<String>> risultato = new HashMap<>();
        for (CartellaConfig c : cartelle) {
            risultato.put(c.sottoCartellaRepo, AggiornamentoConfigDaRepository(c.cartellaLocale, c.pathRepo(),
                    c.estensione, c.cancellaOrfaniCentralizzati));
        }
        return risultato;
    }

    /** @return l'URL raw del file, con i segmenti del path codificati (i nomi contengono spazi e parentesi). */
    private static String urlRawGitHub(String sottoCartellaRepo, String nomeFile) {
        return "https://raw.githubusercontent.com/" + REPO_GITHUB + "/" + BRANCH_GITHUB + "/"
                + RADICE_CONFIG_REPO + "/" + codificaSegmentoUrl(sottoCartellaRepo) + "/" + codificaSegmentoUrl(nomeFile);
    }

    /**
     * Esito di {@link #AggiornamentoNormativaDaRepository()}.
     * @param aggiornati path relativi dei file scaricati perché mancanti o con sha diverso da quello remoto
     * @param cancellati path relativi dei file locali rimossi perché non più presenti nell'albero remoto
     * @param riuscito {@code false} se l'albero remoto non è stato raggiungibile (nessun file toccato)
     */
    public record RisultatoNormativa(List<String> aggiornati, List<String> cancellati, boolean riuscito) {}

    /**
     * Allinea {@link VarStatiche#getCartella_Normativa()} al contenuto di {@code Normativa/} nel
     * repository GitHub del progetto, con la stessa tecnica di
     * {@link #AggiornamentoConfigDaRepositoryUnicaChiamata(List)}: un'unica chiamata all'albero git
     * ({@code git/trees/{branch}:Normativa?recursive=1}), confronto sullo sha blob, download da
     * {@code raw.githubusercontent.com} (non consuma quota API) per i soli file mancanti o cambiati.
     * <p>Due differenze rispetto a {@code config/}, entrambe volute:
     * <ul>
     * <li>nessun vincolo di profondità — {@code Normativa/} è annidata su più livelli (es.
     *     {@code Leggi/Originale/LeggiBilancio/...}) e {@link #allineaFileConfig} accetta già un
     *     {@code name} con degli slash, quindi è riusato così com'è, senza bisogno di adattarlo;</li>
     * <li>nessun flag {@code "centralizzato"} da rispettare — l'intera cartella locale è uno specchio
     *     1:1 del repository, senza file propri dell'utente, quindi un file assente dall'albero remoto
     *     va sempre cancellato ({@link #cancellaOrfaniNormativa}). Ma solo quando l'albero remoto non è
     *     vuoto: un errore di rete o una risposta troncata non deve svuotare l'archivio.</li>
     * </ul>
     * @return il riepilogo dell'operazione
     */
    public static RisultatoNormativa AggiornamentoNormativaDaRepository() {
        String cartellaLocale = VarStatiche.getCartella_Normativa();
        List<String> aggiornati = new ArrayList<>();
        List<String> cancellati = new ArrayList<>();

        String apiUrl = "https://api.github.com/repos/" + REPO_GITHUB + "/git/trees/"
                + BRANCH_GITHUB + ":Normativa?recursive=1";
        OkHttpClient client = HTTP_CLIENT;
        Request request = new Request.Builder()
                .url(apiUrl)
                .header("User-Agent", "GiacenzeCrypto")
                .header("Accept", "application/vnd.github.v3+json")
                .build();

        // path relativo (con gli slash) -> sha blob
        Map<String, String> remoti = new TreeMap<>();
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                System.out.println("AggiornamentoNormativa: risposta API GitHub non valida, codice " + response.code());
                return new RisultatoNormativa(aggiornati, cancellati, false);
            }
            JsonObject albero = JsonParser.parseString(response.body().string()).getAsJsonObject();
            if (albero.has("truncated") && albero.get("truncated").getAsBoolean()) {
                System.out.println("AggiornamentoNormativa: albero GitHub troncato, aggiornamento annullato");
                return new RisultatoNormativa(aggiornati, cancellati, false);
            }
            for (JsonElement el : albero.getAsJsonArray("tree")) {
                JsonObject nodo = el.getAsJsonObject();
                if (!"blob".equals(nodo.get("type").getAsString())) continue;
                remoti.put(nodo.get("path").getAsString(), nodo.get("sha").getAsString());
            }
        } catch (Exception e) {
            System.out.println("AggiornamentoNormativa: errore nella lettura dell'albero GitHub - " + e.getMessage());
            LoggerGC.ScriviErrore(e);
            return new RisultatoNormativa(aggiornati, cancellati, false);
        }

        if (remoti.isEmpty()) {
            System.out.println("AggiornamentoNormativa: albero remoto vuoto, aggiornamento annullato");
            return new RisultatoNormativa(aggiornati, cancellati, false);
        }

        for (Map.Entry<String, String> e : remoti.entrySet()) {
            String pathRelativo = e.getKey();
            try {
                if (allineaFileConfig(client, "Normativa", cartellaLocale, pathRelativo, e.getValue(),
                        urlRawGitHubNormativa(pathRelativo), false)) {
                    aggiornati.add(pathRelativo);
                }
            } catch (Exception ex) {
                System.out.println("AggiornamentoNormativa: errore su " + pathRelativo + " - " + ex.getMessage());
                LoggerGC.ScriviErrore(ex);
            }
        }

        cancellati.addAll(cancellaOrfaniNormativa(cartellaLocale, remoti.keySet()));

        return new RisultatoNormativa(aggiornati, cancellati, true);
    }

    /** @return l'URL raw del file sotto Normativa/, con ogni segmento del path codificato singolarmente. */
    private static String urlRawGitHubNormativa(String pathRelativo) {
        StringBuilder sb = new StringBuilder(
                "https://raw.githubusercontent.com/" + REPO_GITHUB + "/" + BRANCH_GITHUB + "/Normativa");
        for (String segmento : pathRelativo.split("/")) {
            sb.append("/").append(codificaSegmentoUrl(segmento));
        }
        return sb.toString();
    }

    /**
     * Cancella dalla cartella locale, ricorsivamente, i file che non compaiono più nell'albero remoto.
     * A differenza di {@link #cancellaConfigOrfani}: nessun vincolo {@code "centralizzato"} (l'intera
     * cartella è uno specchio del repository, non un mix di file centralizzati e dell'utente) e ricorre
     * nelle sottocartelle ({@code Normativa/} è annidata su più livelli, {@code config/} no).
     * Da chiamare solo con un elenco remoto non vuoto - lo garantisce già {@link #AggiornamentoNormativaDaRepository()}.
     * <p>Non {@code private}: la logica di cancellazione degli orfani è testata direttamente, senza rete
     * (vedi {@code FunzioniNormativaTest}), sul modello dei package-private raggiunti dai test del progetto.
     * @return i path relativi dei file cancellati
     */
    static List<String> cancellaOrfaniNormativa(String cartellaLocale, Set<String> pathRemoti) {
        List<String> cancellati = new ArrayList<>();
        Path radice = Paths.get(cartellaLocale);
        if (!Files.isDirectory(radice)) return cancellati;
        try (Stream<Path> stream = Files.walk(radice)) {
            stream.filter(Files::isRegularFile).forEach(p -> {
                String relativo = radice.relativize(p).toString().replace(File.separatorChar, '/');
                if (!pathRemoti.contains(relativo)) {
                    try {
                        Files.delete(p);
                        cancellati.add(relativo);
                        System.out.println("AggiornamentoNormativa: rimosso file non più nel repository: " + relativo);
                    } catch (IOException ex) {
                        System.out.println("AggiornamentoNormativa: impossibile cancellare " + relativo + " - " + ex.getMessage());
                    }
                }
            });
        } catch (IOException ex) {
            LoggerGC.ScriviErrore(ex);
        }
        return cancellati;
    }

    private static String codificaSegmentoUrl(String segmento) {
        try {
            return java.net.URLEncoder.encode(segmento, java.nio.charset.StandardCharsets.UTF_8.name()).replace("+", "%20");
        } catch (java.io.UnsupportedEncodingException e) {
            return segmento; // UTF-8 c'è sempre
        }
    }

    /**
     * Scarica il file di configurazione se manca in locale o se il suo sha blob differisce da quello remoto.
     * @param trattieniSePiuNuova se il file remoto puo' essere scartato a favore della copia locale quando richiede
     *        una versione piu' recente di questa (vedi {@link #TrattieniCopiaLocale}): {@code true} per i JSON di
     *        {@code config/}, {@code false} per {@code Normativa/} e per i loghi
     * @return {@code true} se il file è stato effettivamente scaricato e scritto
     */
    private static boolean allineaFileConfig(OkHttpClient client, String pathRepo, String cartellaLocale,
            String name, String remoteSha, String downloadUrl, boolean trattieniSePiuNuova) throws Exception {
        Path localPath = Paths.get(cartellaLocale, name);

        boolean daAggiornare;
        if (!Files.exists(localPath)) {
            daAggiornare = true;
            System.out.println("AggiornamentoConfig [" + pathRepo + "]: file non presente localmente: " + name);
        } else {
            daAggiornare = !remoteSha.equalsIgnoreCase(calcolaBlobShaGit(localPath));
            if (daAggiornare) {
                System.out.println("AggiornamentoConfig [" + pathRepo + "]: file da aggiornare (sha diverso): " + name);
            }
        }

        if (daAggiornare) {
            byte[] remoto = scaricaBytesDaUrl(client, downloadUrl);
            if (trattieniSePiuNuova && Files.exists(localPath) && TrattieniCopiaLocale(remoto, Files.readAllBytes(localPath))) {
                LoggerGC.logInfo("AggiornamentoConfig [" + pathRepo + "]: " + name + " richiede almeno la versione "
                        + MappeCausali.VersioneMinimaDichiarata(new String(remoto, java.nio.charset.StandardCharsets.UTF_8))
                        + " (questa e' la " + VarStatiche.Versione + "): resta la copia locale");
                return false;
            }
            Files.createDirectories(localPath.getParent());
            Files.write(localPath, remoto);
            System.out.println("AggiornamentoConfig [" + pathRepo + "]: aggiornato " + name);
        }
        return daAggiornare;
    }

    /**
     * Se un file di configurazione scaricato va scartato per tenere la copia gia' su disco: quando dichiara una
     * {@code versioneMinimaApp} che questa installazione non raggiunge, mentre la copia locale e' un JSON valido che
     * questa versione sa leggere. Senza, la sincronizzazione sovrascriveva la copia funzionante con una che la
     * versione installata nasconde ({@code config/import}, che non ha copia nel jar) o sostituisce con quella del
     * jar ({@code config/varie}, {@code config/importmappe}): una versione minima aggiunta a una config in uso
     * toglieva la voce a chi non aveva ancora aggiornato. Vale per le versioni successive alla 1.0.65.07, le precedenti
     * sovrascrivono come prima.
     * <p>Il file remoto si riscarica a ogni avvio finche' il programma non si aggiorna: sono pochi kB da
     * {@code raw.githubusercontent.com}, che non consuma quota API.
     *
     * @param remoto contenuto del file scaricato
     * @param locale contenuto della copia su disco
     * @return {@code true} se va tenuta la copia locale
     */
    static boolean TrattieniCopiaLocale(byte[] remoto, byte[] locale) {
        String testoRemoto = new String(remoto, java.nio.charset.StandardCharsets.UTF_8);
        if (!MappeCausali.RichiedeVersionePiuNuova(testoRemoto)) return false;
        String testoLocale = new String(locale, java.nio.charset.StandardCharsets.UTF_8);
        try {
            new JSONObject(testoLocale);
        } catch (JSONException ex) {
            //Una copia locale illeggibile non vale nulla: meglio il file nuovo (e, se non va, il ripiego sul jar)
            return false;
        }
        return !MappeCausali.RichiedeVersionePiuNuova(testoLocale);
    }

    /**
     * Cancella dalla cartella locale i file marcati {@code "centralizzato": true} che non compaiono più
     * fra quelli remoti. Da chiamare solo con un elenco remoto non vuoto: su un elenco vuoto o non
     * disponibile svuoterebbe la cartella.
     */
    private static void cancellaConfigOrfani(String cartellaLocale, String pathRepo, String estensione,
            Set<String> nomiRemoti) {
        File[] locali = new File(cartellaLocale).listFiles((dir, n) -> n.toLowerCase().endsWith(estensione));
        if (locali == null) return;

        for (File f : locali) {
            if (nomiRemoti.contains(f.getName())) continue;
            try {
                StringBuilder sb = new StringBuilder();
                try (java.io.BufferedReader br = new java.io.BufferedReader(new java.io.FileReader(f))) {
                    String riga;
                    while ((riga = br.readLine()) != null) sb.append(riga);
                }
                if (new JSONObject(sb.toString()).optBoolean("centralizzato", false)) {
                    Files.delete(f.toPath());
                    System.out.println("AggiornamentoConfig [" + pathRepo + "]: rimosso file centralizzato non più nel repository: " + f.getName());
                }
            } catch (Exception ex) {
                System.out.println("AggiornamentoConfig [" + pathRepo + "]: errore nella verifica di " + f.getName() + " - " + ex.getMessage());
            }
        }
    }

    private static String calcolaBlobShaGit(Path filePath) throws Exception {
        byte[] content = Files.readAllBytes(filePath);
        java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-1");
        byte[] header = ("blob " + content.length + "\0").getBytes(java.nio.charset.StandardCharsets.UTF_8);
        digest.update(header);
        digest.update(content);
        byte[] hash = digest.digest();
        StringBuilder sb = new StringBuilder();
        for (byte b : hash) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    private static byte[] scaricaBytesDaUrl(OkHttpClient client, String url) throws IOException {
        Request req = new Request.Builder()
                .url(url)
                .header("User-Agent", "GiacenzeCrypto")
                .build();
        try (Response resp = client.newCall(req).execute()) {
            if (!resp.isSuccessful()) {
                throw new IOException("Download fallito per " + url + ", codice: " + resp.code());
            }
            return resp.body().bytes();
        }
    }

    /**
     * Verifica se una stringa è JSON sintatticamente valido, provando prima come oggetto e poi come array.
     * @param test stringa da validare
     * @return {@code true} se {@code test} è un {@link JSONObject} o un {@link JSONArray} valido, {@code false} altrimenti
     */
    public static boolean isValidJSON(String test) {
        try {
            new JSONObject(test);
        } catch (JSONException ex) {
            try {
                new JSONArray(test);
            } catch (JSONException ex1) {
                LoggerGC.ScriviErrore("JSON non valido : " + test);
                return false;
            }
        }
        return true;
    }
}
