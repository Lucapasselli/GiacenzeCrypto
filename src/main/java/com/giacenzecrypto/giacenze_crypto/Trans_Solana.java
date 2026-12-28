/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.giacenzecrypto.giacenze_crypto;

/**
 *
 * @author luca.passelli
 */
import okhttp3.*;
import org.json.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.*;
import java.util.logging.Level;
import java.util.logging.Logger;

public class Trans_Solana {
    
    private static String HELIUS_API_KEY; //letta a ogni importazione da getAllTransactions, non al caricamento della classe (servirebbe il DB)
    private static final String HELIUS_RPC_URL = "https://api.helius.xyz/v0/addresses/";
    private static final String HELIUS_RPC_URL2 = "https://mainnet.helius-rpc.com/";
    private static final OkHttpClient httpClient = new OkHttpClient();
    private static final Map<String, String> tokenNameCache = new HashMap<>();
    /** {@code false} se l'ultima lettura si è fermata per un errore o un'interruzione: senza transazioni non si distinguerebbe da «niente di nuovo». */
    static volatile boolean LetturaCompleta = false;
    private static volatile boolean erroreLettura = false;
    //Il log verboso è ora governato da VarCondivise.LogJsonDefi (checkbox in Opzioni -> Varie).


    /**
     * Scarica da Helius tutte le transazioni Solana di un wallet a partire da un blocco, e le converte in
     * oggetti {@link TransazioneDefi} tramite {@link #parseTransactions}.
     * @param walletAddress indirizzo del wallet Solana
     * @param afterBlock numero di blocco a partire dal quale recuperare le transazioni
     * @return mappa signature → {@link TransazioneDefi} delle transazioni trovate, oppure {@code null} se non ci sono transazioni o si verifica un errore di rete
     * @throws InterruptedException se il thread viene interrotto durante l'attesa tra le richieste
     */
    public static Map<String, TransazioneDefi> fetchAndParseTransactions(String walletAddress, int afterBlock) throws InterruptedException {
        try {
            
            LetturaCompleta = false;
            erroreLettura = false;
            //JSONArray transactions = getParsedTransactions(walletAddress, afterSignature);
            JSONArray transactions =  getAllTransactions(walletAddress, afterBlock);
            LetturaCompleta = transactions != null && !erroreLettura;
            
            if (transactions != null) {
                return parseTransactions(transactions, walletAddress);
            } else {
                System.out.println("Nessuna transazione trovata.");
                return null;
            }
        } catch (IOException e) {
            System.err.println("Errore nel recupero delle transazioni: " + e.getMessage());
            return null;
        }
    }

    
  private static JSONArray fetchTransactions(String walletAddress, int afterBlock, boolean useTokenFilter) throws IOException {
    JSONArray allTransactions = new JSONArray();
    String beforeSignature = null; // Per iterare le pagine delle transazioni
    boolean hasMore = true;
    int limit = 40; // Numero di transazioni per richiesta
    int Ntrans = 1;

    while (hasMore) {
        if(useTokenFilter) System.out.println("Scaricamento Transazioni TOKEN da "+Ntrans+" a "+(Ntrans+limit-1));
        else System.out.println("Scaricamento Transazioni SOL da "+Ntrans+" a "+(Ntrans+limit-1));
        Ntrans=Ntrans+limit;
        String url = HELIUS_RPC_URL + walletAddress + "/transactions?api-key=" + HELIUS_API_KEY + "&limit=" + limit;
        if (useTokenFilter) {
            url += "&token-accounts=balanceChanged";
        }

        // Se abbiamo una signature precedente, la usiamo per continuare indietro nel tempo
        if (beforeSignature != null) {
            url += "&before=" + beforeSignature;
        }

        Request request = new Request.Builder()
                .url(url)
                .get()
                .build();

        try (Response response = httpClient.newCall(request).execute()) {
            if (response.body() != null) {
                String jsonString = response.body().string();
                if (VarCondivise.LogJsonDefi) {
                    System.out.println(jsonString);
                }
                if (Funzioni.isValidJSONArray(jsonString)&&!Principale.InterrompiCiclo) {
                    JSONArray transactions = new JSONArray(jsonString);

                    if (transactions.length() > 0) {
                        for (int i = 0; i < transactions.length(); i++) {
                            JSONObject tx = transactions.getJSONObject(i);
                            // String currentSignature = tx.getString("signature");
                            //String currentBlock = tx.getString("slot");
                            int currentBlock = tx.optInt("slot", 0);
                            // se il blocco trovato è minore o uguale al blocco di riferimento fermo lo scaricamento delle transazioni
                            if (currentBlock <= afterBlock) {
                                hasMore = false;
                                break;
                            }
                            //System.out.println("Transazione scaricata"+tx);
                            allTransactions.put(tx);
                        }

                        // Imposta la signature dell'ultima transazione per continuare il download
                        beforeSignature = transactions.getJSONObject(transactions.length() - 1).getString("signature");
                    } else {
                        hasMore = false; // Se non ci sono più transazioni, fermiamo il ciclo
                    }
                }else{
                    //Se trovo un errore devo pulire tutte le transazioni e interrompere il ciclo
                    //Siccome le transazioni vengono prese a ritroso poi si rischierebbe di non importare quelle vecchie
                    Principale.InterrompiCiclo=false;
                    erroreLettura = true;
                    allTransactions.clear();
                    hasMore = false;
                    break;
                }
            }
        }

        // Aggiunge un ritardo tra le richieste per evitare di sovraccaricare l'API
        try {
            Thread.sleep(1000); // 1000 ms di pausa tra una richiesta e l'altra
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    return allTransactions;
  }

  private static JSONArray getAllTransactions(String walletAddress, int afterBlock) throws IOException {
    HELIUS_API_KEY = DatabaseH2.Opzioni_Leggi("ApiKey_Helius");
    
    // Pass 1: Fetch transazioni generali (SOL, Swap native, ecc)
    JSONArray txs1 = fetchTransactions(walletAddress, afterBlock, false);
    
    // Pass 2: Fetch transazioni SPL Token (che altrimenti rischierebbero di essere ignorate)
    JSONArray txs2 = fetchTransactions(walletAddress, afterBlock, true);

    // Merge evitando i duplicati (basandosi sulla signature)
    Map<String, JSONObject> mergedMap = new HashMap<>();
    
    for (int i = 0; i < txs1.length(); i++) {
        JSONObject tx = txs1.getJSONObject(i);
        mergedMap.put(tx.getString("signature"), tx);
    }
    for (int i = 0; i < txs2.length(); i++) {
        JSONObject tx = txs2.getJSONObject(i);
        mergedMap.put(tx.getString("signature"), tx);
    }

    JSONArray mergedArray = new JSONArray();
    for (JSONObject tx : mergedMap.values()) {
        mergedArray.put(tx);
    }

    return sortTransactionsByTimestamp(mergedArray);
}


  /**
   * Verifica la validità di una API key Helius effettuando una chiamata JSON-RPC {@code getBalance} sull'indirizzo
   * di sistema Solana {@code 11111111111111111111111111111111}.
   * @param ApiKey API key da validare
   * @return {@code true} se la risposta è andata a buon fine e contiene il campo {@code "result"}, {@code false} altrimenti (inclusi gli errori di rete)
   */
  public static boolean isApiKeyValida(String ApiKey) {
      //HELIUS_RPC_URL2+"?api-key="+ApiKey
        //System.out.println(ApiKey);
        String jsonPayload = "{"
                + "\"jsonrpc\":\"2.0\","
                + "\"id\":1,"
                + "\"method\":\"getBalance\","
                + "\"params\":[\"11111111111111111111111111111111\"]"
                + "}";

        
        RequestBody body = RequestBody.create(jsonPayload, MediaType.get("application/json"));
        Request request = new Request.Builder()
                .url(HELIUS_RPC_URL2+"?api-key="+ApiKey)
                .post(body)
                .build();

        try (Response response = httpClient.newCall(request).execute()) {
            if (response.body() != null) {
                String responseString = response.body().string();
                //System.out.println(responseString);
                return response.isSuccessful() && responseString.contains("\"result\"");
            }
        } catch (Exception e) {
            System.err.println("Errore nella verifica API Key: " + e.getMessage());
        }
        return false;
    }

  
  
    
    
  
  
// Funzione per ordinare le transazioni dal più vecchio al più recente
private static JSONArray sortTransactionsByTimestamp(JSONArray transactions) {
    List<JSONObject> transactionList = new ArrayList<>();

    for (int i = 0; i < transactions.length(); i++) {
        transactionList.add(transactions.getJSONObject(i));
    }

    transactionList.sort(Comparator.comparingLong(t -> t.optLong("timestamp", 0)));

    return new JSONArray(transactionList);
}


    private static Map<String, TransazioneDefi> parseTransactions(JSONArray transactions, String walletAddress) {
        Map<String, TransazioneDefi> MappaTransazioniDefi = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        //System.out.println("\n Transazioni per il wallet: " + walletAddress);

        Map<String, String> tokenAccountOwnerBatch = CostruisciMappaTokenAccountOwner(transactions);

        //Prezzi di tutta l'importazione a gruppi (DefiLlama per i token SPL, exchange per SOL), prima che
        //InserisciMonete li chieda uno per uno
        PrezziImportDeFi.PreScarica(PrezziImportDeFi.RaccogliSolana(transactions, walletAddress), "import SOL", null);

        //Affitto delle posizioni di liquidità per conto, letto dall'archivio alla prima transazione che ne ha bisogno e aggiornato in ordine
        //di tempo: una chiusura restituisce al wallet solo quello che quel conto ha davvero nel deposito (CauzionePosizioni.Applica)
        Map<String, BigDecimal> LibroCauzione = null;
        //Capitale in staking per conto di staking, letto dall'archivio alla prima transazione di staking e aggiornato in ordine di tempo
        Map<String, BigDecimal> LibroStaking = null;
        //Affitto lasciato fuori dalle gambe SOL per conto token, letto dall'archivio alla prima transazione che ne ha bisogno (AffittoContiToken)
        Map<String, BigDecimal> LibroAffitto = null;

        for (int i = 0; i < transactions.length(); i++) {
            int numMovimenti = 0;
            TransazioneDefi trans = new TransazioneDefi();
            trans.Rete = "SOL";
            trans.Wallet = walletAddress;
            JSONObject tx = transactions.getJSONObject(i);

            String description = tx.optString("description", "N/A");
            String signature = tx.optString("signature", "N/A");
            String block = tx.optString("slot", "N/A");
            long timestamp = tx.optLong("timestamp", 0);
            String formattedTimestamp = FunzioniDate.ConvertiDatadaLongAlSecondo(timestamp * 1000);
            BigDecimal fee = BigDecimal.ZERO;

            String feePayer = tx.optString("feePayer", "N/A");
            if (feePayer.equalsIgnoreCase(walletAddress)) {
                fee = tx.optBigDecimal("fee", BigDecimal.ZERO).divide(new BigDecimal(1_000_000_000));
                numMovimenti++;
                trans.QtaCommissioni = "-" + fee.toPlainString();
            }

            trans.Blocco = block;
            trans.HashTransazione = signature;
            trans.RaccoltaCommissioniOrca = HaRaccoltaCommissioniOrca(tx);
            trans.MonetaCommissioni = "SOL";
            if (VarCondivise.LogJsonDefi) {
                System.out.println("\nTimestamp: " + formattedTimestamp + " - Transazione #" + (i + 1) + " - Signature: " + signature);
            }
            trans.DataOra = formattedTimestamp;
            if (VarCondivise.LogJsonDefi) {
                System.out.println("Descrizione: " + description);
            }
            String AddressNoWallet = "";

            //SOL entrati o usciti dai conti token del wallet stesso (affitto alla creazione, rimborso alla chiusura):
            //restano del wallet, quindi non devono finire nella gamba SOL dello scambio
            BigDecimal SolContiPropri = VariazioneSolContiTokenPropri(tx, walletAddress);
            //L'affitto dei conti di una posizione Orca resta fuori dalla gamba SOL, ma non sparisce: due giroconti lo portano nel
            //sottowallet della cauzione e lo riportano indietro alla chiusura (CauzionePosizioni). Quello che il sottowallet
            //non ha (posizione aperta da un'importazione precedente, che l'affitto lo contava nello scambio) torna nella gamba SOL
            Map<String, BigDecimal> ContiPosizione = VariazioniContiPosizione(tx, walletAddress);
            BigDecimal Cauzione = BigDecimal.ZERO;
            Map<String, BigDecimal> CauzioneSegnati = new LinkedHashMap<>();
            if (!ContiPosizione.isEmpty()) {
                if (LibroCauzione == null) LibroCauzione = CauzionePosizioni.Libro(Principale.MappaCryptoWallet.values(), walletAddress);
                BigDecimal PosizioneOrca = BigDecimal.ZERO;
                for (BigDecimal v : ContiPosizione.values()) PosizioneOrca = PosizioneOrca.add(v);
                CauzionePosizioni.Esito esitoCauzione = CauzionePosizioni.Applica(ContiPosizione, LibroCauzione);
                Cauzione = esitoCauzione.netto();
                CauzioneSegnati = esitoCauzione.segnati();
                SolContiPropri = SolContiPropri.subtract(PosizioneOrca).add(Cauzione);
            }

            //L'affitto dei conti token si lascia fuori dalla gamba SOL conto per conto: un conto che rende lamport senza chiudersi
            //(withdrawExcessLamports) conta solo per quanto ne era stato lasciato fuori all'apertura (AffittoContiToken)
            Set<String> SoloSeNelLibro = new HashSet<>();
            Map<String, BigDecimal> CambiConti = VariazioniContiTokenPropri(tx, walletAddress, SoloSeNelLibro);
            if (!CambiConti.isEmpty()) {
                if (LibroAffitto == null) LibroAffitto = AffittoContiToken.Libro(Principale.MappaCryptoWallet.values(), walletAddress);
                BigDecimal SommaConti = BigDecimal.ZERO;
                for (Map.Entry<String, BigDecimal> c : CambiConti.entrySet()) {
                    if (!SoloSeNelLibro.contains(c.getKey())) SommaConti = SommaConti.add(c.getValue());
                }
                AffittoContiToken.Esito affitto = AffittoContiToken.Applica(CambiConti, SoloSeNelLibro, LibroAffitto);
                SolContiPropri = SolContiPropri.subtract(SommaConti).add(affitto.escluso());
                trans.AffittoEscluso = affitto.segnati();
            }

            //Staking nativo: il SOL versato a un conto di staking o prelevato da lì non e' una gamba SOL, lo scrivono righe a parte
            //(StakingSolana). Tutto o niente: una forma non riconosciuta resta com'e'
            BigDecimal NettoStaking = BigDecimal.ZERO;
            if (StakingSolana.HaIstruzioniStake(tx)) {
                if (LibroStaking == null) LibroStaking = StakingSolana.Libro(Principale.MappaCryptoWallet.values(), walletAddress);
                List<StakingSolana.Operazione> OpStaking = StakingSolana.Riconosci(tx, walletAddress, LibroStaking);
                if (!OpStaking.isEmpty()) {
                    trans.Staking = OpStaking;
                    NettoStaking = StakingSolana.NettoSol(OpStaking);
                }
            }

            JSONArray AccountChanges = tx.optJSONArray("accountData");
            BigDecimal NativeSOL = new BigDecimal(0);
            if (AccountChanges != null && AccountChanges.length() > 0) {
                if (VarCondivise.LogJsonDefi) {
                    System.out.println("AccountChanges:");
                }
                for (int j = 0; j < AccountChanges.length(); j++) {
                    JSONObject AccountChange = AccountChanges.getJSONObject(j);
                    String account = AccountChange.optString("account", "N/A");
                    BigDecimal nativeSolAmount = AccountChange.optBigDecimal("nativeBalanceChange", BigDecimal.ZERO).divide(new BigDecimal(1_000_000_000));

                    if (account.equalsIgnoreCase(walletAddress) && nativeSolAmount.compareTo(BigDecimal.ZERO) != 0) {
                        //Se arrivo qua vuol dire che ho dei nativeSOL da gestire
                        //Il totale dei NativeSol Movimentati sarà quindi quello che vedo nel change meno le fee
                        NativeSOL = nativeSolAmount.add(fee).add(SolContiPropri).add(NettoStaking);
                        if (ResiduoDaCommissione(NativeSOL, tx, walletAddress)) {
                            //Resto minuscolo di una transazione di posizione: costo della transazione, non moneta scambiata
                            fee = fee.subtract(NativeSOL);
                            trans.QtaCommissioni = "-" + fee.toPlainString();
                            NativeSOL = BigDecimal.ZERO;
                        }
                        if (NativeSOL.compareTo(BigDecimal.ZERO) != 0) {
                            numMovimenti++;
                            trans.InserisciMonete("SOL", "SOL", "SOL", AddressNoWallet, NativeSOL.toPlainString(), "Crypto");
                        }
                    }
                    //Adesso controllo il "tokenBalanceChanges" che è un array JSON
                    //per controllare qui token di cui è cambiata la giacenza
                    JSONArray tokenBalanceChanges = AccountChange.optJSONArray("tokenBalanceChanges");
                    if (tokenBalanceChanges != null && tokenBalanceChanges.length() > 0) {
                        for (int k = 0; k < tokenBalanceChanges.length(); k++) {
                            // System.out.println("numero tokenBalanceChanges "+tokenBalanceChanges.length());
                            JSONObject tokenBalanceChange = tokenBalanceChanges.getJSONObject(k);
                            String userAccount = tokenBalanceChange.optString("userAccount", "N/A");
                            if (userAccount.isBlank() || userAccount.equalsIgnoreCase("N/A")) {
                                String tokenAccount = tokenBalanceChange.optString("tokenAccount", "");
                                userAccount = RisolviOwnerTokenAccount(tokenAccount, signature, tokenAccountOwnerBatch);
                            }
                            if (userAccount.equalsIgnoreCase(walletAddress)) {
                                String mint = tokenBalanceChange.optString("mint", "N/A");
                                JSONObject dettagli = tokenBalanceChange.getJSONObject("rawTokenAmount");
                                BigDecimal decimals = BigDecimal.TEN.pow(dettagli.optInt("decimals", 0));
                                if (decimals.compareTo(BigDecimal.ZERO) != 0) {
                                    BigDecimal tokenAmount = dettagli.optBigDecimal("tokenAmount", BigDecimal.ZERO).divide(decimals);
                                    if (tokenAmount.compareTo(BigDecimal.ZERO) != 0) {
                                        String tokenName = "N/A";
                                        String tokenSymbol = mint;
                                        String Tipologia = "Crypto";
                                        try {
                                            String DettagliMoneta[]= getTokenName(mint);
                                            tokenSymbol = DettagliMoneta[0];
                                            tokenName = DettagliMoneta[1];
                                            Tipologia = DettagliMoneta[2];
                                        } catch (IOException ex) {
                                            Logger.getLogger(Trans_Solana.class.getName()).log(Level.SEVERE, null, ex);
                                        }
                                        //Il wSOL non è un token a sé: quando paga il wallet i suoi lamport sono già in SolContiPropri,
                                        //il controllo sul mint copre anche il caso in cui getAsset non restituisca il simbolo
                                        if (!mint.equals(MINT_WSOL) && !tokenSymbol.equalsIgnoreCase("SOL")) {
                                            numMovimenti++;
                                            trans.InserisciMonete(tokenSymbol, tokenName, mint, AddressNoWallet, tokenAmount.toPlainString(), Tipologia);
                                        }
                                    }
                                }
                            }
                        }
                    }

                }
            }

            //Una transazione senza gambe ha solo la commissione: una delega o disattivazione di staking, o l'apertura di un conto token il cui affitto
            //resta fuori dalla gamba SOL (M13). Senza un tipo il classificatore la direbbe «non contemplata», con una finestra per ognuna e
            //senza nemmeno la riga della commissione: il SOL del programma resterebbe più alto della blockchain
            if (trans.TipoTransazione == null && trans.isEmpty()) trans.TipoTransazione = StakingSolana.HaIstruzioniStake(tx) ? "Staking" : "Senza movimenti";
            if (numMovimenti > 0) {
                trans.Cauzione = Cauzione;
                trans.CauzioneSegnati = CauzioneSegnati;
                MappaTransazioniDefi.put(walletAddress + "." + trans.HashTransazione, trans);
            }

        }
        return MappaTransazioniDefi;
    }


    static final String MINT_WSOL = "So11111111111111111111111111111111111111112";
    private static final Set<String> PROGRAMMI_TOKEN = Set.of(
            "TokenkegQfeZyiNwAJbNbGKPFXCWuBvf9Ss623VQ5DA",  //SPL Token
            "TokenzQdBNbLqP5VEhdkAS6EPFLC1PHnBqCXEpPxuEb"); //Token-2022
    private static final String PROGRAMMA_ATA = "ATokenGPvbdGVxr1b2hvZbsiqW5xWH25efTNsLJA8knL";

    /**
     * Variazione, in SOL, dei soli conti di una posizione di liquidità Orca ({@link #ContiPosizioniLiquidita}): positiva se la
     * transazione versa l'affitto (apertura, tick array che crescono), negativa se lo restituisce (chiusura, tick array che si
     * svuotano). È la parte di {@link #VariazioneSolContiTokenPropri} che l'importazione porta nel sottowallet
     * {@link CauzionePosizioni#SOTTOWALLET}. Zero se il wallet non paga la transazione.
     * @param tx transazione nel formato "enhanced" di Helius
     * @param walletAddress indirizzo del wallet
     */
    static Map<String, BigDecimal> VariazioniContiPosizione(JSONObject tx, String walletAddress) {
        Map<String, BigDecimal> m = new LinkedHashMap<>();
        if (!tx.optString("feePayer", "").equalsIgnoreCase(walletAddress)) return m;
        Set<String> conti = ContiPosizioniLiquidita(tx, walletAddress);
        JSONArray AccountChanges = tx.optJSONArray("accountData");
        if (conti.isEmpty() || AccountChanges == null) return m;
        for (int j = 0; j < AccountChanges.length(); j++) {
            JSONObject AccountChange = AccountChanges.getJSONObject(j);
            String conto = AccountChange.optString("account", "");
            BigDecimal lamport = AccountChange.optBigDecimal("nativeBalanceChange", BigDecimal.ZERO);
            if (conti.contains(conto) && lamport.signum() != 0) m.merge(conto, lamport.divide(new BigDecimal(1_000_000_000)), BigDecimal::add);
        }
        return m;
    }

    /** Somma di {@link #VariazioniContiPosizione}. */
    static BigDecimal VariazioneSolContiPosizione(JSONObject tx, String walletAddress) {
        if (!tx.optString("feePayer", "").equalsIgnoreCase(walletAddress)) return BigDecimal.ZERO;
        Set<String> conti = ContiPosizioniLiquidita(tx, walletAddress);
        JSONArray AccountChanges = tx.optJSONArray("accountData");
        if (conti.isEmpty() || AccountChanges == null) return BigDecimal.ZERO;
        BigDecimal lamport = BigDecimal.ZERO;
        for (int j = 0; j < AccountChanges.length(); j++) {
            JSONObject AccountChange = AccountChanges.getJSONObject(j);
            if (conti.contains(AccountChange.optString("account", ""))) {
                lamport = lamport.add(AccountChange.optBigDecimal("nativeBalanceChange", BigDecimal.ZERO));
            }
        }
        return lamport.divide(new BigDecimal(1_000_000_000));
    }

    /**
     * Variazione, in SOL, dei conti token di proprietà del wallet in una transazione firmata dal wallet stesso.
     * <p>
     * Ogni conto token Solana trattiene un deposito in SOL (l'"affitto", 0,00203928 per un conto SPL): lo paga chi crea
     * il conto e lo restituisce la chiusura. Quando il conto è del wallet quel SOL resta del wallet, ma Helius lo riporta
     * dentro {@code nativeBalanceChange} del wallet, e finiva nella gamba SOL dello scambio (5,5 SOL ceduti diventavano
     * 5,50203928) o diventava da solo una gamba ceduta. Sommando alla variazione del wallet quella dei suoi conti token,
     * apertura e chiusura si annullano e resta solo il SOL uscito davvero verso altri, compreso l'affitto pagato per il
     * conto di un destinatario, che è perso.
     * <p>
     * Vale solo se il wallet paga la transazione: se il conto lo apre un altro (chi manda un token), l'affitto non è
     * uscito dal wallet e contarlo lo farebbe comparire come SOL ricevuto. I lamport di un conto wSOL del wallet sono
     * sommati allo stesso modo, ed è giusto, perché il wSOL è SOL.
     * @param tx transazione nel formato "enhanced" di Helius
     * @param walletAddress indirizzo del wallet
     * @return variazione in SOL (positiva se i conti propri hanno ricevuto lamport), zero se il wallet non paga la transazione
     */
    static BigDecimal VariazioneSolContiTokenPropri(JSONObject tx, String walletAddress) {
        if (!tx.optString("feePayer", "").equalsIgnoreCase(walletAddress)) return BigDecimal.ZERO;
        Set<String> conti = ContiTokenDelWallet(tx, walletAddress);
        //Stessa cosa per i conti di una posizione di liquidità: l'affitto torna al wallet quando la posizione si chiude
        conti.addAll(ContiPosizioniLiquidita(tx, walletAddress));
        JSONArray AccountChanges = tx.optJSONArray("accountData");
        if (conti.isEmpty() || AccountChanges == null) return BigDecimal.ZERO;
        BigDecimal lamport = BigDecimal.ZERO;
        for (int j = 0; j < AccountChanges.length(); j++) {
            JSONObject AccountChange = AccountChanges.getJSONObject(j);
            if (conti.contains(AccountChange.optString("account", ""))) {
                lamport = lamport.add(AccountChange.optBigDecimal("nativeBalanceChange", BigDecimal.ZERO));
            }
        }
        return lamport.divide(new BigDecimal(1_000_000_000));
    }

    /**
     * Variazione di SOL di ogni conto token del wallet in una transazione firmata dal wallet stesso, conto per conto: quella che
     * {@link #VariazioneSolContiTokenPropri} somma. Comprende anche i conti da cui il wallet ritira lamport in eccesso senza chiuderli
     * (istruzione {@code withdrawExcessLamports}, tag 38, [conto, destinazione, autorità]), che da sole non dicono se il loro affitto era
     * stato lasciato fuori: quelli finiscono in {@code soloSeNelLibro} ({@link AffittoContiToken}).
     *
     * @param soloSeNelLibro riceve i conti riconosciuti solo dall'istruzione di ritiro dell'eccesso
     * @return conto → variazione in SOL (solo i conti con variazione diversa da zero), vuoto se il wallet non paga la transazione
     */
    static Map<String, BigDecimal> VariazioniContiTokenPropri(JSONObject tx, String walletAddress, Set<String> soloSeNelLibro) {
        Map<String, BigDecimal> m = new LinkedHashMap<>();
        if (!tx.optString("feePayer", "").equalsIgnoreCase(walletAddress)) return m;
        Set<String> conti = ContiTokenDelWallet(tx, walletAddress);
        Set<String> eccesso = ContiEccessoLamport(tx, walletAddress);
        for (String c : eccesso) {
            if (!conti.contains(c)) soloSeNelLibro.add(c);
        }
        conti.addAll(eccesso);
        JSONArray AccountChanges = tx.optJSONArray("accountData");
        if (conti.isEmpty() || AccountChanges == null) return m;
        for (int j = 0; j < AccountChanges.length(); j++) {
            JSONObject AccountChange = AccountChanges.getJSONObject(j);
            String conto = AccountChange.optString("account", "");
            if (!conti.contains(conto)) continue;
            BigDecimal lamport = AccountChange.optBigDecimal("nativeBalanceChange", BigDecimal.ZERO);
            if (lamport.signum() != 0) m.merge(conto, lamport.divide(new BigDecimal(1_000_000_000)), BigDecimal::add);
        }
        return m;
    }

    /** Conti da cui il wallet ritira lamport in eccesso con l'istruzione del programma token {@code withdrawExcessLamports} (tag 38). */
    static Set<String> ContiEccessoLamport(JSONObject tx, String walletAddress) {
        Set<String> conti = new HashSet<>();
        JSONArray istruzioni = tx.optJSONArray("instructions");
        if (istruzioni == null) return conti;
        for (int i = 0; i < istruzioni.length(); i++) {
            JSONObject istruzione = istruzioni.getJSONObject(i);
            AggiungiEccesso(istruzione, walletAddress, conti);
            JSONArray interne = istruzione.optJSONArray("innerInstructions");
            if (interne == null) continue;
            for (int k = 0; k < interne.length(); k++) AggiungiEccesso(interne.getJSONObject(k), walletAddress, conti);
        }
        conti.remove("");
        conti.removeIf(c -> c.equalsIgnoreCase(walletAddress));
        return conti;
    }

    private static void AggiungiEccesso(JSONObject istruzione, String walletAddress, Set<String> conti) {
        if (!PROGRAMMI_TOKEN.contains(istruzione.optString("programId", ""))) return;
        JSONArray account = istruzione.optJSONArray("accounts");
        byte[] dati = DecodificaBase58(istruzione.optString("data", ""));
        if (account == null || dati == null || dati.length != 1 || dati[0] != 38) return;
        if (account.length() > 2 && account.optString(1).equalsIgnoreCase(walletAddress) && account.optString(2).equalsIgnoreCase(walletAddress)) {
            conti.add(account.optString(0));
        }
    }

    /**
     * Conti token di cui il wallet è proprietario tra quelli toccati dalla transazione. Il proprietario di un conto token
     * non è chi lo paga: si legge dai saldi token ({@code userAccount}) e, per i conti senza variazione di saldo (un conto
     * aperto vuoto, o chiuso), dalle istruzioni del programma token e del programma ATA, interne comprese.
     */
    static Set<String> ContiTokenDelWallet(JSONObject tx, String walletAddress) {
        Set<String> conti = new HashSet<>();
        JSONArray AccountChanges = tx.optJSONArray("accountData");
        if (AccountChanges != null) {
            for (int j = 0; j < AccountChanges.length(); j++) {
                JSONArray tokenBalanceChanges = AccountChanges.getJSONObject(j).optJSONArray("tokenBalanceChanges");
                if (tokenBalanceChanges == null) continue;
                for (int k = 0; k < tokenBalanceChanges.length(); k++) {
                    JSONObject tokenBalanceChange = tokenBalanceChanges.getJSONObject(k);
                    if (tokenBalanceChange.optString("userAccount", "").equalsIgnoreCase(walletAddress)) {
                        conti.add(tokenBalanceChange.optString("tokenAccount", ""));
                    }
                }
            }
        }
        byte[] walletBytes = DecodificaBase58(walletAddress);
        JSONArray istruzioni = tx.optJSONArray("instructions");
        if (istruzioni != null) {
            for (int i = 0; i < istruzioni.length(); i++) {
                JSONObject istruzione = istruzioni.getJSONObject(i);
                AggiungiContoDaIstruzione(istruzione, walletAddress, walletBytes, conti);
                JSONArray interne = istruzione.optJSONArray("innerInstructions");
                if (interne == null) continue;
                for (int k = 0; k < interne.length(); k++) {
                    AggiungiContoDaIstruzione(interne.getJSONObject(k), walletAddress, walletBytes, conti);
                }
            }
        }
        conti.remove("");
        conti.removeIf(c -> c.equalsIgnoreCase(walletAddress));
        return conti;
    }

    /** Programma delle pool a liquidità concentrata di Orca (Whirlpool). */
    static final String PROGRAMMA_WHIRLPOOL = "whirLbMiicVdio4qvUfM5KAg6Ct8VwpYzGff3uctyCc";

    /**
     * Istruzioni Whirlpool (discriminatore Anchor, primi 8 byte dei dati, in esadecimale) e posizione dei conti il cui affitto
     * torna al wallet: conto della posizione e mint dell'NFT all'apertura e alla chiusura, tick array nelle variazioni di
     * liquidità (i tick array dinamici crescono quando si apre un tick e restituiscono l'affitto quando si svuota). Il conto
     * dei metadati di {@code open_position_with_metadata} (posizione 4) non c'è di proposito: Orca non lo chiude, quel SOL è
     * speso davvero. Il conto token dell'NFT è già fra i conti token del wallet.
     * <p>
     * <b>Il mint dell'NFT conta solo con le istruzioni {@code _with_token_extensions}</b> (mint Token-2022, che la chiusura chiude e
     * rimborsa). Il mint classico ({@code open_position}, {@code open_position_with_metadata}, {@code close_position}) non lo chiude
     * nessuno: 0,0014616 SOL versati all'apertura che non tornano, verificato il 13/12/2026 su una chiusura vera (rimborso 0,00443352 =
     * posizione 0,00239424 + conto token 0,00203928, mint escluso). Contarlo qui lo faceva sparire dalla gamba SOL dell'apertura e,
     * col sottowallet {@link CauzionePosizioni}, lo lasciava per sempre come «cauzione» che non torna.
     */
    private static final Map<String, int[]> CONTI_RIMBORSABILI_WHIRLPOOL = Map.of(
            "87802f4d0f98f031", new int[]{2},       //open_position (mint classico: non si rimborsa)
            "f21d86303a6e0e3c", new int[]{2},       //open_position_with_metadata (idem)
            "d42f5f5c726683fa", new int[]{2, 3},    //open_position_with_token_extensions
            "7b86510031446262", new int[]{2},       //close_position (il mint classico resta)
            "01b6873b9b1963df", new int[]{2, 3},    //close_position_with_token_extensions
            "2e9cf3760dcdfbb2", new int[]{9, 10},   //increase_liquidity
            "a026d06f685b2c01", new int[]{9, 10},   //decrease_liquidity
            "851d59df45eeb00a", new int[]{13, 14},  //increase_liquidity_v2
            "3a7fbc3e4f52c460", new int[]{13, 14},  //decrease_liquidity_v2
            "effb097cd2c6352b", new int[]{13, 14}); //increase_liquidity_by_token_amounts_v2

    /**
     * Conti di una posizione di liquidità Orca toccati dalla transazione il cui affitto resta del wallet (vedi
     * {@link #CONTI_RIMBORSABILI_WHIRLPOOL}). All'apertura di una posizione il wallet paga ~0,0069 SOL di affitto che la
     * chiusura gli restituisce: Helius li riporta nella variazione del wallet, e finivano nella gamba SOL dello scambio contro
     * l'NFT della posizione (una terza gamba sulle pool senza SOL), quindi ceduti all'apertura e ricomprati alla chiusura.
     * Istruzioni dirette o interne (chiamate da un altro programma).
     * @param tx transazione nel formato "enhanced" di Helius
     * @param walletAddress indirizzo del wallet
     * @return i conti, vuoto se la transazione non tocca posizioni Orca
     */
    static Set<String> ContiPosizioniLiquidita(JSONObject tx, String walletAddress) {
        Set<String> conti = new HashSet<>();
        JSONArray istruzioni = tx.optJSONArray("instructions");
        if (istruzioni == null) return conti;
        for (int i = 0; i < istruzioni.length(); i++) {
            JSONObject istruzione = istruzioni.getJSONObject(i);
            AggiungiContiPosizione(istruzione, conti);
            JSONArray interne = istruzione.optJSONArray("innerInstructions");
            if (interne == null) continue;
            for (int k = 0; k < interne.length(); k++) AggiungiContiPosizione(interne.getJSONObject(k), conti);
        }
        conti.remove("");
        conti.removeIf(c -> c.equalsIgnoreCase(walletAddress));
        return conti;
    }

    /**
     * Vero se la transazione ha un'istruzione Whirlpool {@code collect_fees} (diretta o interna): all'importazione le righe di una
     * posizione si dividono in capitale e commissioni ({@link PosizioniLiquidita#ClassificaOrca}). Solo questo: le quantità si
     * leggono poi dalla transazione ({@link CommissioniOrca}), qui basta sapere che vale la pena di leggerla.
     * @param tx transazione nel formato "enhanced" di Helius
     */
    static boolean HaRaccoltaCommissioniOrca(JSONObject tx) {
        JSONArray istruzioni = tx.optJSONArray("instructions");
        if (istruzioni == null) return false;
        for (int i = 0; i < istruzioni.length(); i++) {
            JSONObject istruzione = istruzioni.getJSONObject(i);
            if (ERaccoltaFees(istruzione)) return true;
            JSONArray interne = istruzione.optJSONArray("innerInstructions");
            if (interne == null) continue;
            for (int k = 0; k < interne.length(); k++) if (ERaccoltaFees(interne.getJSONObject(k))) return true;
        }
        return false;
    }

    private static boolean ERaccoltaFees(JSONObject istruzione) {
        if (!PROGRAMMA_WHIRLPOOL.equals(istruzione.optString("programId", ""))) return false;
        byte[] dati = DecodificaBase58(istruzione.optString("data", ""));
        if (dati == null || dati.length < 8) return false;
        StringBuilder discriminatore = new StringBuilder();
        for (int b = 0; b < 8; b++) discriminatore.append(String.format("%02x", dati[b]));
        return discriminatore.toString().equals(ValorePosizioniLiquidita.Discriminatore("collect_fees"))
                || discriminatore.toString().equals(ValorePosizioniLiquidita.Discriminatore("collect_fees_v2"));
    }

    /** Sotto questa uscita di SOL (0,0001) il resto di una transazione di posizione va nella commissione. */
    static final BigDecimal SOGLIA_RESIDUO_POSIZIONE = new BigDecimal("0.0001");

    /**
     * Tolto l'affitto dei conti della posizione, nelle aperture e chiusure Orca vere resta spesso un'uscita di pochi
     * lamport (1.000-9.000: mancia o contributo a un conto di servizio). Da sola diventava una gamba SOL dello scambio,
     * che si divideva in quattro righe con una frazione d'NFT a valore zero. È un costo della transazione: va nella
     * commissione. Solo per le uscite, solo sotto {@link #SOGLIA_RESIDUO_POSIZIONE}, solo se la transazione tocca una
     * posizione e il wallet la paga (altrimenti non c'è commissione a cui sommarla), e mai se il wallet versa WSOL
     * ({@link #WsolDalWallet}): allora il SOL entra davvero nella pool, anche se è pochissimo, e resta nello scambio.
     * @param NativeSOL gamba SOL già calcolata (variazione del wallet + commissione + conti propri)
     * @param tx transazione nel formato "enhanced" di Helius
     * @param walletAddress indirizzo del wallet
     * @return vero se la gamba va sommata alla commissione
     */
    static boolean ResiduoDaCommissione(BigDecimal NativeSOL, JSONObject tx, String walletAddress) {
        if (NativeSOL.signum() >= 0 || NativeSOL.negate().compareTo(SOGLIA_RESIDUO_POSIZIONE) >= 0) return false;
        if (!tx.optString("feePayer", "").equalsIgnoreCase(walletAddress)) return false;
        if (WsolDalWallet(tx, walletAddress)) return false;
        return !ContiPosizioniLiquidita(tx, walletAddress).isEmpty();
    }

    /**
     * Vero se nella transazione esce WSOL dal wallet: il SOL versato in una pool che lo contiene passa sempre da un trasferimento
     * di WSOL (verificato su transazioni vere di Helius l'08/12/2026: aperture su pool con SOL col trasferimento, su pool senza
     * SOL o con il solo altro token versato nessun WSOL, e lì il resto è una mancia).
     * @param tx transazione nel formato "enhanced" di Helius
     * @param walletAddress indirizzo del wallet
     */
    static boolean WsolDalWallet(JSONObject tx, String walletAddress) {
        JSONArray trasferimenti = tx.optJSONArray("tokenTransfers");
        if (trasferimenti == null) return false;
        for (int i = 0; i < trasferimenti.length(); i++) {
            JSONObject t = trasferimenti.optJSONObject(i);
            if (t != null && MINT_WSOL.equals(t.optString("mint", ""))
                    && t.optString("fromUserAccount", "").equalsIgnoreCase(walletAddress)
                    && t.optBigDecimal("tokenAmount", BigDecimal.ZERO).signum() > 0) {
                return true;
            }
        }
        return false;
    }

    /**
     * I conti rimborsabili di ogni protocollo di posizioni di liquidità: programma → (discriminatore Anchor, i primi 8 byte dei dati in
     * esadecimale → posizioni dei conti nell'istruzione). Orca ({@link #CONTI_RIMBORSABILI_WHIRLPOOL}) e gli altri, ognuno verificato su
     * transazioni vere (apertura e chiusura della stessa posizione): un conto entra solo se è davvero tornato al wallet.
     */
    static final Map<String, Map<String, int[]>> CONTI_RIMBORSABILI_PROGRAMMI = new HashMap<>();

    /** Programma delle pool a liquidità distribuita in bin di Meteora (DLMM). */
    static final String PROGRAMMA_METEORA_DLMM = "LBUZKhRxPF3XUpBCjp4YzTKgLccjZhTSDM9YuVaPwxo";

    /**
     * Conti rimborsabili di Meteora DLMM, <b>verificati il 14/12/2026 su transazioni vere</b>: il wallet finanzia il conto della posizione
     * (8.120 byte, 21.238.600 lamport) con {@code initialize_position} (posizione 1 nell'istruzione) o {@code initialize_position_pda}
     * (posizione 2), e {@code close_position_if_empty} (posizione 0) lo restituisce, uguale al lamport. Non ci sono i bin array (non risultano
     * creati dal wallet nelle transazioni viste) né {@code close_position} e {@code close_position2}, che non ho ancora visto su una chiusura vera.
     */
    private static final Map<String, int[]> CONTI_RIMBORSABILI_METEORA_DLMM = Map.of(
            "dbc0ea47bebf6650", new int[]{1},   //initialize_position [pagatore, posizione, pool, proprietario, ...]
            "2e527d92558de499", new int[]{2},   //initialize_position_pda [pagatore, base, posizione, pool, ...]
            "3b7cd4765b986e9d", new int[]{0});  //close_position_if_empty [posizione, mittente, destinatario dell'affitto, ...]

    /** Programma delle pool a liquidità concentrata di Raydium (CLMM). */
    static final String PROGRAMMA_RAYDIUM_CLMM = "CAMMCzo5YL8w4VFF8KVHrK22GGUsp5VTaW7grrKgrWqK";

    /**
     * Conti rimborsabili di Raydium CLMM, <b>verificati il 14/12/2026 su una posizione vera</b> (apertura del 4/12, chiusura del 14/12): il wallet
     * finanzia il mint dell'NFT Token-2022 (3.088.640 lamport, dopo l'estensione dei metadati) e la posizione personale (2.077.720) e li riavrebbe
     * alla chiusura, uguali al lamport. Il conto token dell'NFT (1.513.840) è un conto token del wallet e resta nella compensazione di sempre.
     * Non ci sono qui: la protocol position e i tick array (esistono già o, se li crea il wallet, non tornano), e le aperture di versioni non
     * verificate ({@code open_position}, {@code open_position_v2}, con mint classico): per quelle il libro non ha il conto e la chiusura resta com'era.
     */
    private static final Map<String, int[]> CONTI_RIMBORSABILI_RAYDIUM_CLMM = Map.of(
            "4dffae527d1dc92e", new int[]{2, 8},    //open_position_with_token22_nft [pagatore, proprietario, mint NFT, conto NFT, ... posizione personale]
            "7b86510031446262", new int[]{1, 3});   //close_position [proprietario, mint NFT, conto NFT, posizione personale, ...]

    static {
        CONTI_RIMBORSABILI_PROGRAMMI.put(PROGRAMMA_WHIRLPOOL, CONTI_RIMBORSABILI_WHIRLPOOL);
        CONTI_RIMBORSABILI_PROGRAMMI.put(PROGRAMMA_RAYDIUM_CLMM, CONTI_RIMBORSABILI_RAYDIUM_CLMM);
        CONTI_RIMBORSABILI_PROGRAMMI.put(PROGRAMMA_METEORA_DLMM, CONTI_RIMBORSABILI_METEORA_DLMM);
    }

    private static void AggiungiContiPosizione(JSONObject istruzione, Set<String> conti) {
        Map<String, int[]> tabella = CONTI_RIMBORSABILI_PROGRAMMI.get(istruzione.optString("programId", ""));
        if (tabella == null) return;
        JSONArray account = istruzione.optJSONArray("accounts");
        byte[] dati = DecodificaBase58(istruzione.optString("data", ""));
        if (account == null || dati == null || dati.length < 8) return;
        StringBuilder discriminatore = new StringBuilder();
        for (int b = 0; b < 8; b++) discriminatore.append(String.format("%02x", dati[b]));
        int[] posizioni = tabella.get(discriminatore.toString());
        if (posizioni == null) return;
        for (int p : posizioni) {
            if (p < account.length()) conti.add(account.optString(p));
        }
    }

    private static void AggiungiContoDaIstruzione(JSONObject istruzione, String walletAddress, byte[] walletBytes, Set<String> conti) {
        String programma = istruzione.optString("programId", "");
        JSONArray account = istruzione.optJSONArray("accounts");
        if (account == null) return;
        if (programma.equals(PROGRAMMA_ATA)) {
            //create e createIdempotent: [pagatore, conto, proprietario, mint, ...]
            if (account.length() > 2 && account.optString(2).equalsIgnoreCase(walletAddress)) {
                conti.add(account.optString(1));
            }
            return;
        }
        if (!PROGRAMMI_TOKEN.contains(programma) || account.length() == 0) return;
        byte[] dati = DecodificaBase58(istruzione.optString("data", ""));
        if (dati == null || dati.length == 0) return;
        switch (dati[0]) {
            //initializeAccount [conto, mint, proprietario, rent] e closeAccount [conto, destinazione, proprietario]
            case 1, 9 -> {
                if (account.length() > 2 && account.optString(2).equalsIgnoreCase(walletAddress)) {
                    conti.add(account.optString(0));
                }
            }
            //initializeAccount2 e 3: il proprietario è nei dati, dopo il primo byte
            case 16, 18 -> {
                if (walletBytes != null && dati.length >= 33
                        && Arrays.equals(Arrays.copyOfRange(dati, 1, 33), walletBytes)) {
                    conti.add(account.optString(0));
                }
            }
            default -> { }
        }
    }

    private static final String ALFABETO_BASE58 = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz";

    /** @return i byte rappresentati dalla stringa base58, {@code null} se contiene caratteri non base58 */
    static byte[] DecodificaBase58(String testo) {
        if (testo == null) return null;
        java.math.BigInteger valore = java.math.BigInteger.ZERO;
        java.math.BigInteger base = java.math.BigInteger.valueOf(58);
        int zeriIniziali = 0;
        boolean inizio = true;
        for (char c : testo.toCharArray()) {
            int cifra = ALFABETO_BASE58.indexOf(c);
            if (cifra < 0) return null;
            if (inizio && cifra == 0) zeriIniziali++;
            else inizio = false;
            valore = valore.multiply(base).add(java.math.BigInteger.valueOf(cifra));
        }
        byte[] corpo = valore.signum() == 0 ? new byte[0] : valore.toByteArray();
        if (corpo.length > 1 && corpo[0] == 0) corpo = Arrays.copyOfRange(corpo, 1, corpo.length);
        byte[] risultato = new byte[zeriIniziali + corpo.length];
        System.arraycopy(corpo, 0, risultato, zeriIniziali, corpo.length);
        return risultato;
    }

    private static Map<String, String> CostruisciMappaTokenAccountOwner(JSONArray transactions) {
        Map<String, String> mappa = new HashMap<>();
        for (int i = 0; i < transactions.length(); i++) {
            JSONArray AccountChanges = transactions.getJSONObject(i).optJSONArray("accountData");
            if (AccountChanges == null) continue;
            for (int j = 0; j < AccountChanges.length(); j++) {
                JSONArray tokenBalanceChanges = AccountChanges.getJSONObject(j).optJSONArray("tokenBalanceChanges");
                if (tokenBalanceChanges == null) continue;
                for (int k = 0; k < tokenBalanceChanges.length(); k++) {
                    JSONObject tokenBalanceChange = tokenBalanceChanges.getJSONObject(k);
                    String userAccount = tokenBalanceChange.optString("userAccount", "");
                    String tokenAccount = tokenBalanceChange.optString("tokenAccount", "");
                    if (!userAccount.isBlank() && !tokenAccount.isBlank()) {
                        mappa.put(tokenAccount, userAccount);
                    }
                }
            }
        }
        return mappa;
    }

    private static String RisolviOwnerTokenAccount(String tokenAccount, String signature, Map<String, String> tokenAccountOwnerBatch) {
        if (tokenAccount.isBlank()) return "";
        String owner = null;
        try {
            owner = getAccountOwner(tokenAccount);
        } catch (IOException ex) {
            Logger.getLogger(Trans_Solana.class.getName()).log(Level.WARNING, "Errore interrogando getAccountInfo per tokenAccount " + tokenAccount, ex);
        }
        if (owner == null) {
            owner = tokenAccountOwnerBatch.get(tokenAccount);
        }
        if (owner == null) {
            Logger.getLogger(Trans_Solana.class.getName()).log(Level.WARNING, "Owner non risolvibile per tokenAccount {0} nella transazione {1}: il movimento potrebbe essere classificato in modo errato", new Object[]{tokenAccount, signature});
            return "";
        }
        return owner;
    }

    /**
     * Slot della transazione {@code firma} (finalizzata), {@code -1} se Helius non la conosce: l'importazione di una
     * transazione singola ({@link ImportaTransazioneSingola}) riparte da lì. Senza ApiKey Helius non si legge Solana.
     */
    static long SlotDiTransazione(String firma) throws IOException {
        if (Funzioni.ReteDisabilitataPerTest) throw new IOException("rete disabilitata nei test");
        String chiave = DatabaseH2.Opzioni_Leggi("ApiKey_Helius");
        if (chiave == null || chiave.isBlank()) throw new IOException("manca la ApiKey Helius (Opzioni - Reti e chiavi)");
        String corpo = new JSONObject().put("jsonrpc", "2.0").put("id", 1).put("method", "getTransaction")
                .put("params", new JSONArray().put(firma).put(new JSONObject().put("encoding", "json")
                        .put("maxSupportedTransactionVersion", 0).put("commitment", "finalized"))).toString();
        Request request = new Request.Builder().url(HELIUS_RPC_URL2 + "?api-key=" + chiave)
                .post(RequestBody.create(corpo, MediaType.get("application/json"))).build();
        try (Response response = httpClient.newCall(request).execute()) {
            String testo = response.body() == null ? "" : response.body().string();
            //Mai l'indirizzo nel messaggio: contiene la chiave
            if (!response.isSuccessful()) throw new IOException("HTTP " + response.code() + " da Helius");
            JSONObject j = new JSONObject(testo);
            if (j.optJSONObject("error") != null) throw new IOException("Helius: " + j.getJSONObject("error").optString("message"));
            JSONObject ris = j.optJSONObject("result");
            return ris == null ? -1 : ris.optLong("slot", -1);
        }
    }

    private static final int MAX_RETRY_GET_ACCOUNT_OWNER = 3;

    private static String getAccountOwner(String tokenAccount) throws IOException {
        String jsonPayload = "{" +
                "\"jsonrpc\":\"2.0\"," +
                "\"id\":\"text\"," +
                "\"method\":\"getAccountInfo\"," +
                "\"params\": [\"" + tokenAccount + "\", {\"encoding\": \"jsonParsed\"}]}";

        RequestBody body = RequestBody.create(jsonPayload, MediaType.get("application/json"));
        // Usa l'endpoint RPC Helius (già pagato con HELIUS_API_KEY) invece del nodo pubblico:
        // quest'ultimo è pesantemente rate-limitato e causava perdite silenziose di movimenti
        // sugli import massivi quando Helius non fornisce già "userAccount" in tokenBalanceChanges.
        Request request = new Request.Builder()
                .url(HELIUS_RPC_URL2 + "?api-key=" + HELIUS_API_KEY)
                .post(body)
                .build();

        IOException ultimoErrore = null;
        for (int tentativo = 1; tentativo <= MAX_RETRY_GET_ACCOUNT_OWNER; tentativo++) {
            try (Response response = httpClient.newCall(request).execute()) {
                if (response.isSuccessful() && response.body() != null) {
                    String jsonString = response.body().string();
                    if (VarCondivise.LogJsonDefi) {
                        System.out.println(jsonString);
                    }
                    JSONObject jsonResponse = new JSONObject(jsonString);
                    JSONObject result = jsonResponse.optJSONObject("result");
                    JSONObject value = result != null ? result.optJSONObject("value") : null;
                    if (value != null) {
                        JSONObject data = value.optJSONObject("data");
                        JSONObject parsed = data != null ? data.optJSONObject("parsed") : null;
                        JSONObject info = parsed != null ? parsed.optJSONObject("info") : null;
                        if (info != null) {
                            return info.optString("owner", null);
                        }
                    }
                    return null;
                }
            } catch (IOException ex) {
                ultimoErrore = ex;
            }
            if (tentativo < MAX_RETRY_GET_ACCOUNT_OWNER) {
                try {
                    Thread.sleep(500L * tentativo);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        if (ultimoErrore != null) {
            throw ultimoErrore;
        }
        return null;
    }

    private static String[] getTokenName(String mintAddress) throws IOException {
        //campo[0]=Simbolo
        //campo[1]=Nome Token
        //campo[2]=Tipo
        String ritorno[]=new String[3];
        
        if (DatabaseH2.TokenSolana_Leggi(mintAddress)!=null||tokenNameCache.get(mintAddress)!=null) {
            if (tokenNameCache.get(mintAddress)!=null&&tokenNameCache.get(mintAddress).equalsIgnoreCase("N/A"))
            {
                ritorno[0]="N/A";
                ritorno[1]="N/A";
                ritorno[2]="Crypto";
                return ritorno;
            }else{
                ritorno=DatabaseH2.TokenSolana_Leggi(mintAddress);
                //String fullTokenName = ritorno[0].isEmpty() ? ritorno[1] : ritorno[1] + " (" + ritorno[0] + ")";
                return ritorno;
            }
        }

        String jsonPayload = "{" +
                "\"jsonrpc\":\"2.0\"," +
                "\"id\":\"text\"," +
                "\"method\":\"getAsset\"," +
                "\"params\": {\"id\": \"" + mintAddress + "\"}}";

        RequestBody body = RequestBody.create(jsonPayload, MediaType.get("application/json"));
        Request request = new Request.Builder()
                .url(HELIUS_RPC_URL2 + "?api-key=" + HELIUS_API_KEY)
                .post(body)
                .build();

        try (Response response = httpClient.newCall(request).execute()) {
            if (response.body() != null) {
                String jsonString = response.body().string();
                if (VarCondivise.LogJsonDefi) {
                    System.out.println("Risposta JSON completa getTokenName: " + jsonString);
                }
                JSONObject jsonResponse = new JSONObject(jsonString);
                if (jsonResponse.has("result")) {
                    JSONObject metadata = jsonResponse.getJSONObject("result").optJSONObject("content").optJSONObject("metadata");
                    String Tipologia = jsonResponse.getJSONObject("result").optString("interface");
                    if (metadata != null) {
                        ritorno[1] = metadata.optString("name", "N/A");
                        ritorno[0] = metadata.optString("symbol", "");
                        if (Tipologia!=null && !Tipologia.equalsIgnoreCase("FungibleToken"))ritorno[2]="NFT";
                        else ritorno[2]="Crypto";
                        // Salva nella cache e restituisce il valore
                        //String fullTokenName = ritorno[0].isEmpty() ? ritorno[1] : ritorno[1] + " (" + ritorno[0] + ")";
                        DatabaseH2.TokenSolana_AggiungiToken(mintAddress, ritorno[0], ritorno[1],ritorno[2]);
                        return ritorno;
                    }
                }
            }
        }
        //DatabaseH2.TokenSolana_AggiungiToken(mintAddress, "N/A", "N/A");
        tokenNameCache.put(mintAddress, "N/A");
        ritorno[0]="N/A";
        ritorno[1]="N/A";
        ritorno[2]="Crypto";
        return ritorno;
    }
}






