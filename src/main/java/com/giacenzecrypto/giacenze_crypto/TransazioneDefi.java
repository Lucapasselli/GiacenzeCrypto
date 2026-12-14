/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.giacenzecrypto.giacenze_crypto;


import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import javax.swing.JOptionPane;

/**
 *
 * @author Luca
 */

public class TransazioneDefi {

  public String Wallet;
  public String DataOra;
  public String HashTransazione;
  /**
   * Solana: la transazione raccoglie le commissioni di una posizione Orca ({@code collect_fees}): all'importazione le righe si
   * dividono in capitale e commissioni ({@link PosizioniLiquidita#ClassificaOrca}).
   */
  public boolean RaccoltaCommissioniOrca;
  /**
   * Solana: SOL dei conti di una posizione Orca (affitto) che questa transazione versa dal wallet (positivo) o gli restituisce
   * (negativo) e che l'importazione sposta con due giroconti da e verso il sottowallet {@link CauzionePosizioni#SOTTOWALLET}.
   * Zero se non c'è niente da spostare.
   */
  public BigDecimal Cauzione = BigDecimal.ZERO;
  /** Solana: per conto della posizione, quanto di {@link #Cauzione} va nel libro dell'archivio ({@link CauzionePosizioni#Libro}). */
  public java.util.Map<String, BigDecimal> CauzioneSegnati = new java.util.LinkedHashMap<>();
  /**
   * Solana: operazioni di staking nativo di questa transazione (delega, prelievo dal conto di staking), che l'importazione scrive con
   * giroconti verso e dal sottowallet {@link StakingSolana#SOTTOWALLET} e, al prelievo, con la ricompensa. Vuota se non ce ne sono.
   */
  public java.util.List<StakingSolana.Operazione> Staking = new java.util.ArrayList<>();
  /**
   * Solana: per conto token del wallet, l'affitto che questa transazione ha lasciato fuori dalla gamba SOL (positivo) o reso (negativo),
   * da scrivere nel libro dell'archivio ({@link AffittoContiToken}). Vuota se il libro non cambia.
   */
  public java.util.Map<String, BigDecimal> AffittoEscluso = new java.util.LinkedHashMap<>();
  public String Blocco;
  public String Rete;
  public boolean TransazioneOK;
  public String TipoTransazione; //E' il Tipo Transazione segnata sulla blockchain ovvero il nome delle funzione sostanzialmente
  public String TipologiaTrans;//es. Scambio Crypto,Deposito Crypto, Prelievo Crypto, Acquisto NFT, Vendita NFT, Deposito NFT, Prelievo NFT,Scambio NFT
  public String MonetaCommissioni;
  public String QtaCommissioni;
  public String TimeStamp;
  /**
   * Per {@link TokenTruffa}: la lettura EVM generica ({@link Importazioni#DeFi_RitornaTransazioni}) ha la lista delle
   * transazioni del wallet, quindi sa se questa l'ha firmata il wallet ({@link #FirmataDalWallet}). Gli importatori con
   * una strada propria (ether.fi, Solana, TRX...) lasciano {@code false} e le regole non si applicano.
   */
  public boolean FirmaVerificabile;
  /** La transazione compare nella lista del wallet con {@code from} uguale al wallet. */
  public boolean FirmataDalWallet;
  /** La lettura copre tutta la storia del wallet (non i nodi pubblici, che leggono da adesso in poi). */
  public boolean StoriaCompleta;
  /**
   * Saldo iniziale dei nodi pubblici (decisione D6): i saldi che il wallet ha gia' al primo blocco letto. Le righe sono depositi da
   * classificare con la nota {@link NodoPubblicoDefi.Scansione#NOTA_SALDO_INIZIALE} e la chiave {@code saldoIniziale} in {@code [47]},
   * che la classificazione automatica salta ({@link Principale_DepositiPrelievi#SaldoIniziale}).
   */
  public boolean SaldoIniziale;
  private final Map<String, ValoriToken> MappaToken;
  private final Map<String, ValoriToken> MappaTokenUscita;
  private final Map<String, ValoriToken> MappaTokenEntrata;
  private final Map<String, ValoriToken> MappaTokenTecniciEntrata;
  private final Map<String, ValoriToken> MappaTokenTecniciUscita;
  private boolean EccezioniApplicate;//true dopo che le eccezioni di EccezioniDefi sono già state applicate
  /**
   * Righe già costruite da chi importa, restituite tali e quali da {@link #RitornaRigheTabella}. Serve a X Layer
   * ({@link Trans_XLayer}): qui i token si sommano per indirizzo, e nel pagamento con la carta gli interessi Aave e
   * l'uscita dello stesso aToken si annullerebbero in un movimento solo. Costruite solo quando servono, perché
   * {@code creaMovimento} cerca i prezzi e l'importazione controlla l'interruzione proprio in quel momento.
   */
  public java.util.function.Supplier<List<String[]>> RighePronte;

    public TransazioneDefi() {
        this.MappaToken = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        this.MappaTokenEntrata = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        this.MappaTokenUscita = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        this.MappaTokenTecniciEntrata = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        this.MappaTokenTecniciUscita = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        this.TransazioneOK = true;
    }
    
    
   /** @return il numero di token distinti usciti in questa transazione */
   public int RitornaNumeroTokenUscita() {
       return MappaTokenUscita.size();
   }
      /** @return il numero di token distinti entrati in questa transazione */
      public int RitornaNumeroTokenentrata() {
       return MappaTokenEntrata.size();
   }
   /** @return la mappa (indirizzo → {@link ValoriToken}) dei token entrati in questa transazione */
   public Map<String,ValoriToken> RitornaMappaTokenEntrata(){
      /* //Prima di tornare la mappa dei token devo mettere tutti i prezzi in positivo
       for (ValoriToken monete : MappaTokenEntrata.values()){
           monete.Prezzo=monete.Prezzo.replace("-", "");
       }*/
       return MappaTokenEntrata;
   }
   /** @return la mappa (indirizzo → {@link ValoriToken}) dei token usciti in questa transazione */
   public Map<String,ValoriToken> RitornaMappaTokenUscita(){
     /*  //Prima di tornare la mappa dei token devo mettere tutti i prezzi in positivo
        for (ValoriToken monete : MappaTokenUscita.values()){
           monete.Prezzo=monete.Prezzo.replace("-", "");
       }*/
       return MappaTokenUscita;
   }
    
    /**
     * Aggiunge (o somma, se già presente per lo stesso indirizzo) un movimento di token a questa transazione
     * DeFi, calcolandone il prezzo tramite {@link Prezzi#DammiPrezzoTransazione}. Le quantità in uscita devono
     * arrivare già con il segno meno.
     * @param Moneta simbolo del token
     * @param MonetaName nome completo del token
     * @param MonetaAddress indirizzo di contratto del token (usato come chiave della mappa interna)
     * @param AddressNoWallet indirizzo del token non riferito a un wallet (usato per casi tecnici)
     * @param Qta quantità movimentata (negativa se in uscita)
     * @param Tipologia tipo del token ({@code NFT}, {@code FIAT} o {@code Crypto})
     */
    public void InserisciMonete(String Moneta,String MonetaName,String MonetaAddress,String AddressNoWallet,String Qta, String Tipologia){
        InserisciMonete(Moneta, MonetaName, MonetaAddress, AddressNoWallet, Qta, Tipologia, null);
    }

    /**
     * La chiave con cui un token si somma dentro una transazione: l'indirizzo, o indirizzo#id per un NFT con id.
     */
    static String ChiaveToken(String MonetaAddress, String Tipologia, String TokenId) {
        String IdNFT = "NFT".equalsIgnoreCase(Tipologia) ? IdentitaNFT.TokenIdNormalizzato(TokenId) : null;
        return IdNFT == null ? MonetaAddress : MonetaAddress + "#" + IdNFT;
    }

    /**
     * Come {@link #InserisciMonete(String, String, String, String, String, String)}, con l'id dell'NFT. Un NFT con id si somma
     * per indirizzo + id, non per solo indirizzo: prima più id dello stesso contratto nella stessa transazione diventavano una riga
     * col nome del primo, e un'uscita e un'entrata dello stesso contratto si annullavano. I token normali si sommano ancora per
     * indirizzo (più trasferimenti dello stesso token in una transazione sono lo stesso bene).
     * @param TokenId id dell'NFT, {@code null} per i token normali
     */
    public void InserisciMonete(String Moneta,String MonetaName,String MonetaAddress,String AddressNoWallet,String Qta, String Tipologia, String TokenId){
        String IdNFT = "NFT".equalsIgnoreCase(Tipologia) ? IdentitaNFT.TokenIdNormalizzato(TokenId) : null;
        String Chiave = ChiaveToken(MonetaAddress, Tipologia, TokenId);
        ValoriToken monete;
        //le monete in uscita avranno il meno davanti alla qta mentre quelle in ingresso no
//DA FARE!!!!!!Se i BNB arrivano dai movimenti interni sarebbe da verificarli prima di inserirli qua dentro
//DA FARE!!!!!!infatti da un rapido controllo sembrerebbe che mi risultino in giacenza più bnb di quelli reali
//DA FARE!!!!!!E' una cosa che posso gestire alla fine, una volta generato tutti gli algoritmi di calcolo
//conviene forse verificare la cosa già prima di cercare di buttare i token qua dentro
        //String dataAlMinuto=DataOra.trim().substring(0, DataOra.length()-3);
        long DataSecondo=FunzioniDate.ConvertiDatainLongSecondo(DataOra);
        
        if (MappaToken.get(Chiave)==null)
            {
                //se non esiste lo inserisco
            monete=new ValoriToken();
            monete.IndirizzoNoWallet=AddressNoWallet;
         /*   if (Moneta.trim().equalsIgnoreCase("cake-lp")){
                Moneta=Moneta+" ("+MonetaAddress+")";
                MonetaName=MonetaName+" ("+MonetaAddress+")";
            }*/
            monete.Tipo=Tipologia;
            monete.Moneta=Moneta;
            monete.MonetaAddress=MonetaAddress;
            monete.MonetaName=MonetaName;
            monete.Qta=Qta;
            monete.TokenId=IdNFT;
            monete.Chiave=Chiave;
            MappaToken.put(Chiave,monete);
            Moneta M1=new Moneta();
            M1.InserisciValori(Moneta,Qta,MonetaAddress,Tipologia);
            monete.Prezzo=Prezzi.DammiPrezzoTransazione(M1,null,DataSecondo, "0",true,30,Rete,"");
            //System.out.println("InseriscoPrezzo");


            }
        else 
            {
                //altrimenti faccio la somma
            monete=MappaToken.get(Chiave);
            monete.Qta=new BigDecimal(Qta).add(new BigDecimal(monete.Qta)).stripTrailingZeros().toPlainString();
            Moneta M1=new Moneta();
            M1.InserisciValori(Moneta,monete.Qta,MonetaAddress,Tipologia);
            monete.Prezzo=Prezzi.DammiPrezzoTransazione(M1,null,DataSecondo, "0",true,30,Rete,"");
            //System.out.println("InseriscoPrezzo");
            }
    }
    
    
    
   
    /**
     * Come {@link #InserisciMonete}, ma per movimenti provenienti da un exchange centralizzato (CEX): riceve
     * direttamente un {@link Moneta} già prezzato (invece di ricalcolare il prezzo) e aggrega per simbolo
     * (invece che per indirizzo di contratto). In caso di somma con un movimento già presente, allinea il
     * segno del prezzo a quello della quantità prima di sommarlo.
     * @param Moneta moneta movimentata (con quantità già firmata: negativa se in uscita)
     * @param Wallet wallet/sottowallet secondario di provenienza
     * @param CausaleOriginale causale originale del movimento, così come importata
     * @param IDT identificativo della transazione
     */
    public void InserisciMoneteCEX(Moneta Moneta,String Wallet,String CausaleOriginale,String IDT){
        ValoriToken monete;
        //le monete in uscita avranno il meno davanti alla qta mentre quelle in ingresso no
        //conviene forse verificare la cosa già prima di cercare di buttare i token qua dentro

        
        
        
        if (MappaToken.get(Moneta.Moneta)==null)
            {
            //se non esiste lo inserisco
            monete=new ValoriToken();
            monete.Tipo=Moneta.Tipo;
            monete.Moneta=Moneta.Moneta;
            monete.Qta=Moneta.Qta; 
           // if (Moneta.Qta.contains("-")&&!Moneta.Prezzo.contains("-"))Moneta.Prezzo="-"+Moneta.Prezzo;
            monete.Prezzo=Moneta.Prezzo;
            monete.MonetaAddress=Moneta.MonetaAddress;
            monete.WalletSecondario=Wallet;//poi sarà da vedere se esistono casi di monete identiche presi da wallet dioversi, in quel caso bisognerà differenziarli
            monete.CausaleOriginale=CausaleOriginale;
            monete.IDTransazione=IDT;  
            monete.InfoPrezzo=Moneta.InfoPrezzo;
            MappaToken.put(Moneta.Moneta,monete);
            }
        else 
            {
            //altrimenti faccio la somma
            monete=MappaToken.get(Moneta.Moneta);
            //Questo serve per sapere se il prezzo vecchio devo prenderlo negativo o meno
            boolean VecchioSegno=Funzioni.isNegativo(monete.Qta)&&!monete.Prezzo.contains("-");
          //  System.out.print("QTA: + "+Moneta.Qta+" + "+monete.Qta);
            monete.Qta=new BigDecimal(Moneta.Qta).add(new BigDecimal(monete.Qta)).stripTrailingZeros().toPlainString();
           // System.out.println(" = "+monete.Qta);
           //Se la qta è negativa anche il prezzo deve essere preso in negativo
            if (Funzioni.isNegativo(Moneta.Qta)&&!Moneta.Prezzo.contains("-"))Moneta.Prezzo="-"+Moneta.Prezzo;
           // System.out.print("PREZZO:"+Moneta.Prezzo+" + "+monete.Prezzo);
           if (VecchioSegno)monete.Prezzo="-"+monete.Prezzo;//Se la qta è negativa nella somma anche il prezzo deve essere preso in negativo
            monete.Prezzo=new BigDecimal(Moneta.Prezzo).add(new BigDecimal(monete.Prezzo)).stripTrailingZeros().abs().toPlainString();            
          //  System.out.println(" = "+monete.Prezzo);

            
            }
    }
        

      /**
       * Analizza i token inseriti tramite {@link #InserisciMonete}, smistandoli in {@code MappaTokenEntrata}
       * (quantità positive) e {@code MappaTokenUscita} (quantità negative), separando gli eventuali movimenti
       * tecnici del token {@code DIVIDEND_TRACKER} (indirizzo nullo) nelle rispettive mappe tecniche e
       * rimuovendoli dalla mappa generale. Determina infine il tipo della transazione in base a cosa è stato trovato.
       * @return {@code "Scambio"} se ci sono sia entrate che uscite non tecniche, {@code "Deposito"} se solo entrate,
       *         {@code "Prelievo"} se solo uscite, {@code "Commissioni"} se nessuna delle due
       */
      public String IdentificaTipoTransazione(){
          String Tipo;
          //Normalmente le eccezioni sono già state applicate da RitornaRigheTabella;
          //la chiamata qui è una sicurezza per eventuali usi diretti di questo metodo (non riapplica nulla)
          ApplicaEccezioni();
          boolean trovataEntrata=false;
          boolean trovataUscita=false;
          List<String> daEliminare=new ArrayList<>();
        //  System.out.println();
          for(ValoriToken token : MappaToken.values())
              {
               //   System.out.print(token.MonetaName+" _ "+token.Qta+" - ");
                //  if (new BigDecimal(token.Qta).compareTo(new BigDecimal("0"))==1)
                  if (!Funzioni.isNegativo(token.Qta))
                   {

                       if (token.IndirizzoNoWallet!=null&&token.IndirizzoNoWallet.equalsIgnoreCase("0x0000000000000000000000000000000000000000")&&token.Moneta.toUpperCase().contains("DIVIDEND_TRACKER")){
                            //se trovo un movimento tecnico lo tolgo dalla lista generica e lo metto nelle movimentazioni specifiche tecniche
                            MappaTokenTecniciEntrata.put(token.ChiaveMappa(), token);
                            //System.out.println(token.MonetaAddress);
                           // MappaToken.remove(token.MonetaAddress);
                            daEliminare.add(token.ChiaveMappa());
                       }
                       else{
                            MappaTokenEntrata.put(token.ChiaveMappa(), token);
                           // System.out.println(token.Moneta+" - "+token.Qta);
                            trovataEntrata=true;
                       }
                   }  
                  //if (new BigDecimal(token.Qta).compareTo(new BigDecimal("0"))==-1)
                  if (Funzioni.isNegativo(token.Qta))
                   {

                       if (token.IndirizzoNoWallet.equalsIgnoreCase("0x0000000000000000000000000000000000000000")&&token.Moneta.toUpperCase().contains("DIVIDEND_TRACKER")){
                            //se trovo un movimento tecnico lo tolgo dalla lista generica e lo metto nelle movimentazioni specifiche tecniche
                            MappaTokenTecniciUscita.put(token.ChiaveMappa(), token);
                            daEliminare.add(token.ChiaveMappa());
                            //System.out.println(token.MonetaAddress);
                           // MappaToken.remove(token.MonetaAddress);
                       }
                       else{
                            MappaTokenUscita.put(token.ChiaveMappa(), token);
                            trovataUscita=true;
                       }
                   } 
             //     System.out.println(token.Moneta+" - "+token.Qta);
              }
          if(trovataEntrata&&trovataUscita)Tipo="Scambio";
          else if(trovataEntrata&&!trovataUscita)Tipo="Deposito";
          else if(!trovataEntrata&&trovataUscita)Tipo="Prelievo";
          else Tipo="Commissioni";
       //   System.out.println(Tipo);
       //   System.out.println("-----------------------------------------");
       //Elimino ora dalla mappa le transazioni interne
       for (String add : daEliminare){
           MappaToken.remove(add);
       }
       
       
          return Tipo;
    }   
     
      /** @return {@code true} se non è stato inserito alcun token in questa transazione tramite {@link #InserisciMonete} */
      public boolean isEmpty(){
          int i=0;
        for(ValoriToken token : MappaToken.values())
              {
                  i++;
              }
      return i==0;
      }
      
      
          /**
           * Come {@link #IdentificaTipoTransazione}, ma per movimenti da exchange centralizzato (CEX): smista i
           * token inseriti tramite {@link #InserisciMoneteCEX} tra entrate e uscite (per simbolo, senza gestione
           * dei movimenti tecnici) e determina il tipo della transazione di conseguenza.
           * @return {@code "Scambio"} se ci sono sia entrate che uscite, {@code "Deposito"} se solo entrate,
           *         {@code "Prelievo"} se solo uscite, {@code "Commissioni"} se nessuna delle due
           */
          public String IdentificaTipoTransazioneCEX(){
          String Tipo;
          boolean trovataEntrata=false;
          boolean trovataUscita=false;
          for(ValoriToken token : MappaToken.values())
              {
               //   System.out.print(token.MonetaName+" _ "+token.Qta+" - ");
                //  if (new BigDecimal(token.Qta).compareTo(new BigDecimal("0"))==1)
                 /// System.out.println(token.Moneta);
                  if (!Funzioni.isNegativo(token.Qta))
                   {

                            MappaTokenEntrata.put(token.Moneta, token);
                            //System.out.println("Moneta Entrata : "+token.Moneta+" - "+token.Qta);
                            trovataEntrata=true;
                       
                   }  
                  //if (new BigDecimal(token.Qta).compareTo(new BigDecimal("0"))==-1)
                  if (Funzioni.isNegativo(token.Qta))
                   {

                            MappaTokenUscita.put(token.Moneta, token);
                            //System.out.println("Moneta Uscita : "+token.Moneta+" - "+token.Qta);
                            trovataUscita=true;
                       
                   } 
             //     System.out.println(token.Moneta+" - "+token.Qta);
              }
          if(trovataEntrata&&trovataUscita)Tipo="Scambio";
          else if(trovataEntrata&&!trovataUscita)Tipo="Deposito";
          else if(!trovataEntrata&&trovataUscita)Tipo="Prelievo";
          else Tipo="Commissioni";
          //System.out.println(Tipo);
          return Tipo;
    }    
      
      
    /**
     * Assegna a ciascun token entrato/uscito un "peso" (frazione del valore totale della transazione) da
     * usare per ripartire proporzionalmente il valore complessivo tra i vari token coinvolti in uno scambio
     * multi-token. Se si riesce a determinare un valore complessivo della transazione (somma dei prezzi dei
     * token in entrata o, se maggiore, in uscita, con tutti i token prezzati), il peso di ogni token è
     * proporzionale al proprio prezzo rispetto al totale (i token senza prezzo si dividono equamente il peso
     * residuo); altrimenti il peso viene distribuito equamente tra tutti i token dello stesso lato (entrata/uscita).
     */
    /**
     * Base su cui calcolare i pesi dei token di un lato: il valore della transazione, ma mai meno della somma
     * dei valori già noti su quel lato. Senza questo limite un valore della transazione sottostimato (un
     * prezzo sbagliato sull'altro lato, per esempio un omonimo di CoinMarketCap che vale quasi zero) dava a
     * un token prezzato un peso maggiore di 1, tagliato a 1, e agli altri token peso zero: in una
     * conversione di piccoli saldi tutta la moneta ricevuta finiva su una sola moneta ceduta.
     */
    private static BigDecimal BaseLato(Map<String, ValoriToken> Lato, BigDecimal ValoreTransazione) {
        BigDecimal somma = BigDecimal.ZERO;
        for (ValoriToken a : Lato.values()) {
            if (a.Prezzo != null && Funzioni.isNumeric(a.Prezzo, false)) somma = somma.add(new BigDecimal(a.Prezzo).abs());
        }
        return somma.max(ValoreTransazione);
    }

    public void AssegnaPesiaPartiTransazione() {

        //Prima di tutto scorro le 2 mappe e controllo se ce n'è almeno una di cui riesco a trovare il prezzo completo della transazione
        boolean trovatoValoreTransazione = true;
        BigDecimal ValoreTransazioneEntrata = new BigDecimal("0");
        BigDecimal ValoreTransazioneUscita = new BigDecimal("0");
        BigDecimal ValoreTransazione = new BigDecimal("0");
        for (ValoriToken a : MappaTokenEntrata.values()) {
           // System.out.println(a.Moneta);           
            if (new BigDecimal(a.Prezzo).compareTo(new BigDecimal("0"))==0) {
                //Se trovo un prezzo a zero valorizzo il booleano a false
                trovatoValoreTransazione = false;
                

             //   ValoreTransazioneEntrata = ValoreTransazioneEntrata.add(new BigDecimal(a.Prezzo));
            }
          //  System.out.println(a.Qta+" - "+a.Moneta+" - Euro "+a.Prezzo);
            ValoreTransazioneEntrata = ValoreTransazioneEntrata.add(new BigDecimal(a.Prezzo));
        }
        if (trovatoValoreTransazione)// se trovo il totale allora vuol dire che ho trovato il valore della transazione lo salvo
        {
            ValoreTransazione = ValoreTransazioneEntrata;

        } 
        //cerco il valore della transazione anche nei valori in uscita
        //else {
            trovatoValoreTransazione = true;
            for (ValoriToken a : MappaTokenUscita.values()) {
                if (new BigDecimal(a.Prezzo).compareTo(new BigDecimal("0"))==0) {
                    //Se trovo un prezzo a zero valorizzo il booleano a false
                    trovatoValoreTransazione = false;
                }
                ValoreTransazioneUscita = ValoreTransazioneUscita.add(new BigDecimal(a.Prezzo));
             //   System.out.println(a.Qta+" - "+a.Moneta+" - Euro "+a.Prezzo);
            }
            if (trovatoValoreTransazione) {
                //sostituisco il valore Transazione trovato preedentemente solo se questo risulta maggiore
                //Voglio sempre avere il valore più alto tra la somma dei token in uscita e la somma dei token in entrata
                //questo serve per valorizzare al meglio gli scambi
                if(ValoreTransazioneUscita.compareTo(ValoreTransazione)>0)
                    ValoreTransazione = ValoreTransazioneUscita;
            }
      //            }
      //adesso controllo se ho trovato il valore della transazione
      //e lo segno nel booleano che mi servirà più avanti per l'analisi dei movimenti
      trovatoValoreTransazione = ValoreTransazione.compareTo(new BigDecimal("0"))!=0;
        //System.out.println("APPT "+MappaTokenUscita.size());
        //System.out.println("APPT "+MappaTokenEntrata.size());
        //Ora calcolo i pesi dei vari token
        //La funzione si divide in 2, se non trovo il valore transazione allora do lo stesso peso ai vari token
        if (!trovatoValoreTransazione)// se trovo il totale allora vuol dire che ho trovato il valore della transazione lo salvo
        {
            int numTokenRimenenti = MappaTokenEntrata.size();
            BigDecimal PesoRimanente = new BigDecimal(1);
            for (ValoriToken a : MappaTokenEntrata.values()) {
                numTokenRimenenti--;
                if (numTokenRimenenti==0){
                    a.Peso=PesoRimanente.toPlainString(); 
                }
                else{
                    a.Peso = new BigDecimal(1).divide(new BigDecimal(MappaTokenEntrata.size()), 10, RoundingMode.HALF_UP).toPlainString();
                }
                PesoRimanente = PesoRimanente.subtract(new BigDecimal(a.Peso));
            }
            numTokenRimenenti = MappaTokenUscita.size();
            PesoRimanente = new BigDecimal(1);
            for (ValoriToken a : MappaTokenUscita.values()) {
                numTokenRimenenti--;
                if (numTokenRimenenti==0){
                    a.Peso=PesoRimanente.toPlainString();
                }
                else{
                    a.Peso = new BigDecimal(1).divide(new BigDecimal(MappaTokenUscita.size()), 10, RoundingMode.HALF_UP).toPlainString();
                }
                PesoRimanente = PesoRimanente.subtract(new BigDecimal(a.Peso));
            }
        } else // se trovo il totale allora vuol dire che ho trovato il valore della transazione lo salvo e rifaccio i pesi in base ai valori
        //bisogna capire ora come sviluppare questo ciclo
        {
           // System.out.println(ValoreTransazione + " - " + HashTransazione);
            
            int numTokenRimenenti = MappaTokenEntrata.size();
            BigDecimal PesoRimanente = new BigDecimal(1);

            //primo ciclo do i pesi ai token con i prezzi
            for (ValoriToken a : MappaTokenEntrata.values()) {
                //Se ha prezzo riduco di 1 il numero dei token rimanenti e faccio il calcolo del peso
                //il peso lo calcolo dividendo il prezzo per il valore della transazione

                if (new BigDecimal(a.Prezzo).compareTo(new BigDecimal("0"))!=0) {

                    numTokenRimenenti--;
                    if (numTokenRimenenti==0){
                        a.Peso=PesoRimanente.toPlainString();

                    }else   
                    {                 
                        a.Peso = new BigDecimal(a.Prezzo).divide(BaseLato(MappaTokenEntrata, ValoreTransazione), 20, RoundingMode.HALF_UP).toPlainString();

                        //Se a.peso è maggiore di pesoRimanente allora a.Peso=Pesorimanente
                        if (new BigDecimal(a.Peso).compareTo(PesoRimanente)==1){
                            a.Peso=PesoRimanente.toPlainString();
                        }
                    }
                    
                    PesoRimanente = PesoRimanente.subtract(new BigDecimal(a.Peso));
                }
            }
            //secondo ciclo do i pesi ai token senza prezzo
            for (ValoriToken a : MappaTokenEntrata.values()) {
                // New BigDecimal pesi;
                if (a.Peso==null||new BigDecimal(a.Peso).compareTo(new BigDecimal("0"))==0) {//se non ha peso vuol dire che non l'ho ancora conteggiato
                    // a questo punto calcolo il peso dei token che è peso rimanente/nomTokenRimenti
                    if(numTokenRimenenti==0) System.out.println(a.Moneta);
                    else a.Peso = PesoRimanente.divide(new BigDecimal(numTokenRimenenti), 20, RoundingMode.HALF_UP).toPlainString();
                   // System.out.println("Siamo a zero"+a.Moneta+" - "+a.Peso);
                }
            }
            
            numTokenRimenenti = MappaTokenUscita.size();
            PesoRimanente = new BigDecimal(1);
            //primo ciclo do i pesi ai token con i prezzi
            for (ValoriToken a : MappaTokenUscita.values()) {
                //Se ha prezzo riduco di 1 il numero dei token rimanenti e faccio il calcolo del peso
                //il peso lo calcolo dividendo il prezzo per il valore della transazione
                if (new BigDecimal(a.Prezzo).compareTo(new BigDecimal("0"))!=0) {
                    numTokenRimenenti--;
                    if (numTokenRimenenti==0){
                        a.Peso=PesoRimanente.toPlainString();
                       // System.out.println("Siamo a zero"+a.Moneta+" - "+a.Peso);
                    }
                    else   
                    {                 
                        a.Peso = new BigDecimal(a.Prezzo).divide(BaseLato(MappaTokenUscita, ValoreTransazione), 20, RoundingMode.HALF_UP).toPlainString();
                        if (new BigDecimal(a.Peso).compareTo(PesoRimanente)==1){
                            a.Peso=PesoRimanente.toPlainString();
                        }
                        //System.out.println(a.Moneta+" - "+a.Peso);
                    }
                    PesoRimanente = PesoRimanente.subtract(new BigDecimal(a.Peso));
               }
            }
            //secondo ciclo do i pesi ai token senza prezzo
            for (ValoriToken a : MappaTokenUscita.values()) {
                // New BigDecimal pesi;
                if (a.Peso==null||new BigDecimal(a.Peso).compareTo(new BigDecimal("0"))==0) {//se non ha peso vuol dire che non l'ho ancora conteggiato
                    // a questo punto calcolo il peso dei token che è peso rimanente/nomTokenRimenti
                    if(numTokenRimenenti==0) System.out.println(a.Moneta +"-"+ ValoreTransazione);
                    else a.Peso = PesoRimanente.divide(new BigDecimal(numTokenRimenenti), 20, RoundingMode.HALF_UP).toPlainString();
                  //  System.out.println("Siamo a zero"+a.Moneta+" - "+a.Peso);
                }
            }
        }
      /*  for (ValoriToken a : MappaTokenEntrata.values()) {
         //   System.out.println(a.Qta+" - "+a.Moneta+" - Euro "+a.Prezzo+" - Peso : "+a.Peso);
        }*/
    }

  
 
    /**
     * Applica alla transazione le eccezioni note delle importazioni DeFi raccolte in {@link EccezioniDefi},
     * eliminando dalla mappa dei token i movimenti che l'explorer registra ma che non sono realmente
     * transitati dal wallet (es. token movimentati sul vecchio contratto insieme al nuovo dopo una
     * migrazione). Va eseguito quando tutti i token della transazione sono stati inseriti e prima di
     * qualsiasi elaborazione ({@link #IdentificaTipoTransazione}, calcolo dei pesi, generazione righe);
     * viene eseguito una sola volta anche se invocato più di una volta.
     */
    public void ApplicaEccezioni() {
        if (EccezioniApplicate) return;
        EccezioniApplicate = true;
        for (String Indirizzo : EccezioniDefi.IndirizziDaEliminare(Rete, MappaToken)) {
            MappaToken.remove(Indirizzo);
        }
    }

  //Parte nuova per la Defi
  // RT[23]=Blocco Transazione
  // RT[24]=Hash Transazione
  // RT[25]=Nome Token Uscita
  // RT[26]=Address Token Uscita
  // RT[27]=Nome Token Entrata
  // RT[28]=Address Token Entrata
  // RT[29]=Timestamp
  // RT[30]=Address Controparte
  /**
   * Converte questa transazione DeFi in una o più righe nel formato tabella movimenti dell'applicazione
   * (deposito, prelievo, scambio o sola commissione a seconda del tipo identificato e dell'esito della
   * transazione on-chain), popolando anche i campi specifici DeFi (blocco, hash, address controparte, ecc.).
   * <p>
   * Prima di qualsiasi elaborazione applica alla transazione le eccezioni note delle importazioni DeFi
   * tramite {@link #ApplicaEccezioni}.
   * @return la lista di righe di movimento generate da questa transazione
   */
  public List<String[]> RitornaRigheTabella(){
      if (RighePronte != null) return RighePronte.get();
      String RT[];
      //Correggo la transazione dai casi anomali noti prima di smistare e classificare i token
      ApplicaEccezioni();
      List<String[]> righe=new ArrayList<>();
      //String dataAlMinuto=DataOra.trim().substring(0, DataOra.length()-3);
      long TimeStampL=FunzioniDate.ConvertiDatainLongSecondo(DataOra);
      try {
          if (TimeStamp == null || TimeStamp.trim().isEmpty()) TimeStamp = String.valueOf(TimeStampL);
          if (Long.parseLong(TimeStamp) < 100000000000L) TimeStamp = String.valueOf(Long.parseLong(TimeStamp) * 1000);
          TimeStampL=Long.parseLong(TimeStamp);
      } catch (Exception e) { LoggerGC.ScriviErrore(e); }
      //String PrimaParteID=DataOra.replaceAll(" |-|:", "")+"_BC."+Rete+"."+Wallet+"."+HashTransazione;
      if (TipoTransazione!=null) TipoTransazione=TipoTransazione.split("\\(")[0].trim();

     
     //Recupero i dati della moneta relativa alle commissioni
               Moneta MC=new Moneta();
               MC.SetNome(MonetaCommissioni);
               MC.Tipo="Crypto";
               MC.Qta=QtaCommissioni;
               MC.MonetaAddress=MonetaCommissioni;
               MC.SetNomeEsteso(MonetaCommissioni);
               MC.SetRete(Rete);
               
      if(!TransazioneOK){
           //Transazione non andata a buon fine
           //Considero solo le commisioni
           //System.out.println(QtaCommissioni);
           if (QtaCommissioni!=null &&!QtaCommissioni.equalsIgnoreCase("-0")){
              
              RT = MovimentiCrypto.creaMovimento(MC, null,
                                        Wallet+" ("+Rete+")", "Wallet",
                                        TimeStampL, null, null, 1, 1, null, null, "A",
                                        HashTransazione, "COMMISSIONE", null);

               if (RT != null) {
                   RT[6]="Per Operazione Fallita";
                   RT[7] = TipoTransazione;
                   RT[23]=Blocco;
                   Importazioni.RiempiVuotiArray(RT);
                   righe.add(RT);
               }
           }
              //chiudo il cilco perchè questa è una transazione unica
              return righe;
       }
      else if (TipoTransazione!=null&&IdentificaTipoTransazione().equalsIgnoreCase("commissioni"))
          {
              if (QtaCommissioni != null&&!QtaCommissioni.equalsIgnoreCase("-0")) {
              
              RT = MovimentiCrypto.creaMovimento(MC, null,
                                        Wallet+" ("+Rete+")", "Wallet",
                                        TimeStampL, null, null, 1, 1, null, null, "A",
                                        HashTransazione, "COMMISSIONE", null);

               if (RT != null) {
                   RT[6]="Per "+TipoTransazione;
                   RT[7] = TipoTransazione;
                   RT[23]=Blocco;
                   Importazioni.RiempiVuotiArray(RT);
                   righe.add(RT);
               }
              }
              //chiudo il ciclo perchè questa è una transazione unica
              return righe;
          }
       else if(IdentificaTipoTransazione()!=null && IdentificaTipoTransazione().equalsIgnoreCase("deposito")){
         //Deposito (No commissioni)
         //Potrebbero esserci commissioni se è un deposito da piattaforma defi
         //Quindi controllo se c'è la causale prima di applicare la commissione
         //Se non c'è la causale probabilmente arriva da exchange
         // System.out.println("---" + QtaCommissioni + "---");
          if (QtaCommissioni != null&&!QtaCommissioni.equalsIgnoreCase("-0")) {
              
              RT = MovimentiCrypto.creaMovimento(MC, null,
                                        Wallet+" ("+Rete+")", "Wallet",
                                        TimeStampL, null, null, 1, 1, null, null, "A",
                                        HashTransazione, "COMMISSIONE", null);

               if (RT != null) {
                   RT[6]="Per Deposito";
                   RT[7] = TipoTransazione;
                   RT[23]=Blocco;
                   Importazioni.RiempiVuotiArray(RT);
                   righe.add(RT);
               }
          }
         
         
         //int numeroDepositi=MappaToken.size();
         int i=1;
         for(ValoriToken token : MappaToken.values()){
              
             
              Moneta M2=new Moneta();
              M2.InserisciValori(token.RitornaIDToken(),token.Qta,token.MonetaAddress,token.Tipo);
              M2.SetNomeEsteso(token.MonetaName);
              M2.SetRete(Rete);
              
              RT = MovimentiCrypto.creaMovimento(M2, null,
                                        Wallet+" ("+Rete+")", "Wallet",
                                        TimeStampL, null, null, i, 1, null, null, "A",
                                        HashTransazione, null, null);

               if (RT != null) {
                  // RT[6]="-> "+token.RitornaNomeToken();
                   RT[7] = TipoTransazione;
                   RT[23]=Blocco;
                   RT[30]=token.IndirizzoNoWallet;
                   Importazioni.RiempiVuotiArray(RT);
                   IdentitaNFT.ScriviIdDaImport(RT, token.RitornaIDToken(), token.TokenId);
                   if (SaldoIniziale) Principale_DepositiPrelievi.MarcaSaldoIniziale(RT, Blocco);
                   righe.add(RT);
               }


              i++;
              }

      }else if(IdentificaTipoTransazione()!=null && IdentificaTipoTransazione().equalsIgnoreCase("prelievo")){
         //Prelievo (considero le commissioni) 
         if (QtaCommissioni != null&&!QtaCommissioni.equalsIgnoreCase("-0")) {     
              
              RT = MovimentiCrypto.creaMovimento(MC, null,
                                        Wallet+" ("+Rete+")", "Wallet",
                                        TimeStampL, null, null, 1, 1, null, null, "A",
                                        HashTransazione, "COMMISSIONE", null);

               if (RT != null) {
                   //RT[6]="Per Prelievo";
                   RT[7] = TipoTransazione;
                   RT[23]=Blocco;
                   Importazioni.RiempiVuotiArray(RT);
                   righe.add(RT);
               }
                }
         
            
             // int numeroPrelievi=MappaToken.size();
              int i=1;
              for(ValoriToken token : MappaToken.values()){
                  //Se l'indirizzo del destinatazio è diverso dal mio wallet sono in presenza di un prelievo
                  //Altrimenti significa che per sbaglio ho messo il mio indirizzo come destinazione
                  //in questo caso lo devo trattare come uno scambio con la stessa moneta
                  //di fatto invio e ricevo lo stesso token con la stessa qta
              if(!token.IndirizzoNoWallet.equalsIgnoreCase(Wallet)){
              
              Moneta M2=new Moneta();
              M2.InserisciValori(token.RitornaIDToken(),token.Qta,token.MonetaAddress,token.Tipo);  
              M2.SetNomeEsteso(token.MonetaName);
              M2.SetRete(Rete);
              
              
              RT = MovimentiCrypto.creaMovimento(M2, null,
                                        Wallet+" ("+Rete+")", "Wallet",
                                        TimeStampL, null, null, i, 1, null, null, "A",
                                        HashTransazione, null, null);

               if (RT != null) {
                  // RT[6]="-> "+token.RitornaNomeToken();
                   RT[7] = TipoTransazione;
                   RT[23]=Blocco;
                   RT[30]=token.IndirizzoNoWallet;
                   Importazioni.RiempiVuotiArray(RT);
                   IdentitaNFT.ScriviIdDaImport(RT, token.RitornaIDToken(), token.TokenId);
                   righe.add(RT);
               }
              
              
              }else{
                  //Altrimenti significa che per sbaglio ho messo il mio indirizzo come destinazione
                  //in questo caso lo devo trattare come uno scambio con la stessa moneta
                  //di fatto invio e ricevo lo stesso token con la stessa qta
              
              Moneta M2=new Moneta();
              M2.InserisciValori(token.RitornaIDToken(),token.Qta,token.MonetaAddress,token.Tipo);
              M2.SetNomeEsteso(token.MonetaName);
              M2.SetRete(Rete);
              
              Moneta M1=new Moneta();
              M1.InserisciValori(token.RitornaIDToken(),Funzioni.TogliSegno(token.Qta),token.MonetaAddress,token.Tipo);
              M1.SetNomeEsteso(token.MonetaName);
              M1.SetRete(Rete);
              
              RT = MovimentiCrypto.creaMovimento(M2, M1,
                                        Wallet+" ("+Rete+")", "Wallet",
                                        TimeStampL, null, null, i, 1, null, null, "A",
                                        HashTransazione, null, null);

               if (RT != null) {
                  // RT[6]=token.RitornaNomeToken()+" -> "+token.RitornaNomeToken();
                   RT[7] = TipoTransazione;
                   RT[23]=Blocco;
                   RT[30]=token.IndirizzoNoWallet;
                   Importazioni.RiempiVuotiArray(RT);
                   IdentitaNFT.ScriviIdDaImport(RT, token.RitornaIDToken(), token.TokenId);
                   righe.add(RT);
               }
              
              
              
              }
              i++;
              }
              
      }else if(IdentificaTipoTransazione()!=null && IdentificaTipoTransazione().equalsIgnoreCase("scambio")){
          //prima di tutto genero il movimento di commissione
          if (QtaCommissioni != null&&!QtaCommissioni.equalsIgnoreCase("-0")) { 
              
              RT = MovimentiCrypto.creaMovimento(MC, null,
                                        Wallet+" ("+Rete+")", "Wallet",
                                        TimeStampL, null, null, 1, 1, null, null, "A",
                                        HashTransazione, "COMMISSIONE", null);

               if (RT != null) {
                  // RT[6]="Per Scambio";
                   RT[7] = TipoTransazione;
                   RT[23]=Blocco;
                   Importazioni.RiempiVuotiArray(RT);
                   righe.add(RT);
               }
          }
            AssegnaPesiaPartiTransazione();  
          // in seconda istanza a seconda del numero di token che compongono la transazione creo i vari scambi 
          int i=1;
         // int totMov=MappaTokenEntrata.size()*MappaTokenUscita.size();
       //   System.out.println("Numero Token in Entrata = "+MappaTokenEntrata.size()+" - Numero Token in uscita = "+MappaTokenUscita.size());
          for (ValoriToken tokenE : MappaTokenEntrata.values()) {
              for (ValoriToken tokenU : MappaTokenUscita.values()) {
                  //PESOOOOOOOOOOOOOOOOOOOOO
                  if (new BigDecimal(tokenU.Peso).compareTo(new BigDecimal(1))!=0||new BigDecimal(tokenE.Peso).compareTo(new BigDecimal(1))!=0){
                //  System.out.print(tokenU.Moneta+" - "+tokenU.Peso+" - "+tokenU.Qta+" _____ ");
                 // System.out.println(tokenE.Moneta+" - "+tokenE.Peso+" - "+tokenE.Qta);
                  }
                  //peso transazione                  
             /* BigDecimal PesoTransazione=new BigDecimal(tokenE.Peso).multiply(new BigDecimal(tokenU.Peso));
              if (MappaTokenEntrata.size()==1&&MappaTokenUscita.size()==1) PesoTransazione=new BigDecimal(1);*/
             // System.out.println(PesoTransazione + " - "+HashTransazione);
              String QuantitaEntrata=new BigDecimal(tokenE.Qta).multiply(new BigDecimal(tokenU.Peso)).stripTrailingZeros().toPlainString();
              String QuantitaUscita=new BigDecimal(tokenU.Qta).multiply(new BigDecimal(tokenE.Peso)).stripTrailingZeros().toPlainString();
              
              Moneta M1=new Moneta();
              M1.InserisciValori(tokenU.RitornaIDToken(),QuantitaUscita,tokenU.MonetaAddress,tokenU.Tipo);
              M1.SetNomeEsteso(tokenU.MonetaName);
              M1.SetRete(Rete);
              
              Moneta M2=new Moneta();
              M2.InserisciValori(tokenE.RitornaIDToken(),QuantitaEntrata,tokenE.MonetaAddress,tokenE.Tipo);
              M2.SetNomeEsteso(tokenE.MonetaName);
              M2.SetRete(Rete);
              
              RT = MovimentiCrypto.creaMovimento(M2, M1,
                                        Wallet+" ("+Rete+")", "Wallet",
                                        TimeStampL, null, null, i, 1, null, null, "A",
                                        HashTransazione, null, null);

               if (RT != null) {
                   //RT[6]=tokenU.RitornaNomeToken()+" -> "+tokenE.RitornaNomeToken();
                   RT[7] = TipoTransazione;
                   RT[23]=Blocco;
                   RT[30]=tokenU.IndirizzoNoWallet;
                   Importazioni.RiempiVuotiArray(RT);
                   IdentitaNFT.ScriviIdDaImport(RT, tokenU.RitornaIDToken(), tokenU.TokenId);
                   IdentitaNFT.ScriviIdDaImport(RT, tokenE.RitornaIDToken(), tokenE.TokenId);
                   righe.add(RT);
               }
              
              
              
              i++;
              }
          }
          //scambio crypto crypto
 

              
      }else{
          System.out.println("Transazione non contemplata "+HashTransazione);
                      Dialoghi.showConfirmDialog(null, "Transazione non contemplata "+HashTransazione,
                    "Transazione non contemplata",JOptionPane.DEFAULT_OPTION, JOptionPane.ERROR_MESSAGE,null);
          
      }
      
      //transazioni interne di deposito
      //int numeroDepositi=MappaTokenTecniciEntrata.size();
      int i=1;
      //mi occupo ora di inserire le transazioni tecniche
      for(ValoriToken token : MappaTokenTecniciEntrata.values()){
              

              Moneta M2=new Moneta();
              M2.InserisciValori(token.Moneta,token.Qta,token.MonetaAddress,token.Tipo);
              M2.SetNomeEsteso(token.MonetaName);
              M2.SetRete(Rete);
              
              RT = MovimentiCrypto.creaMovimento(M2, null,
                                        Wallet+" ("+Rete+")", "Wallet",
                                        TimeStampL, null, null, i, 1, null, null, "A",
                                        HashTransazione,"TRANSAZIONE TECNICA INTERNA", null);

               if (RT != null) {
                   //RT[6]="-> "+token.MonetaName;
                   RT[7] = TipoTransazione;
                   RT[23]=Blocco;
                   RT[30]=token.IndirizzoNoWallet;
                   Importazioni.RiempiVuotiArray(RT);
                   IdentitaNFT.ScriviIdDaImport(RT, token.RitornaIDToken(), token.TokenId);
                   righe.add(RT);
               }
              
              i++;
      }
      
      //Transazioni interne di prelievo
      //int numeroPrelievi=MappaTokenTecniciUscita.size();
      i=1;     
      for(ValoriToken token : MappaTokenTecniciUscita.values()){
              
              Moneta M2=new Moneta();
              M2.InserisciValori(token.Moneta,token.Qta,token.MonetaAddress,token.Tipo);
              M2.SetNomeEsteso(token.MonetaName);
              M2.SetRete(Rete);
              
              RT = MovimentiCrypto.creaMovimento(M2, null,
                                        Wallet+" ("+Rete+")", "Wallet",
                                        TimeStampL, null, null, i, 1, null, null, "A",
                                        HashTransazione,"TRANSAZIONE TECNICA INTERNA", null);

               if (RT != null) {
                   //RT[6]="-> "+token.MonetaName;
                   RT[7] = TipoTransazione;
                   RT[23]= Blocco;
                   RT[30]=token.IndirizzoNoWallet;
                   Importazioni.RiempiVuotiArray(RT);
                   IdentitaNFT.ScriviIdDaImport(RT, token.RitornaIDToken(), token.TokenId);
                   righe.add(RT);
               }
              
              
              i++;
      }

      //Il gas paga l'intera transazione: la commissione va collegata a tutti i movimenti che ha prodotto
      CommissioniCollegate.CollegaGruppo(righe);
      return righe;
  }

  
  
 public class ValoriToken {

  public String WalletSecondario;//utilizzato solo per i cex per identificare da dove movimentano i token
  public String CausaleOriginale;//utilizzato solo per i cex per identificare da dove movimentano i token
  public String Moneta;
  public String Qta;
  public String MonetaAddress;
  public String MonetaName;
  public String IndirizzoNoWallet;
  public String Prezzo;
  public String Peso;
  public String Tipo; //NFT, FIAT o CRYPTO
  public String IDTransazione;
  public Prezzi.InfoPrezzo InfoPrezzo;
  /** Id dell'NFT in decimale, {@code null} per i token normali e per gli NFT senza id. */
  public String TokenId;
  /** Chiave con cui il token sta nelle mappe della transazione: indirizzo, o indirizzo#id per un NFT con id. */
  public String Chiave;

  /** La chiave del token nelle mappe della transazione ({@link #Chiave}, l'indirizzo per i token costruiti altrove). */
  String ChiaveMappa() {
      return Chiave != null ? Chiave : MonetaAddress;
  }

  /**
   * Converte questo {@code ValoriToken} in un oggetto {@link Moneta} equivalente (simbolo, indirizzo,
   * quantità, prezzo, tipo).
   * @return il {@link Moneta} corrispondente
   */
  public Moneta ConvertiInMoneta(){
      Moneta Mon=new Moneta();
      Mon.Moneta=Moneta;
      Mon.MonetaAddress=MonetaAddress;
      Mon.Qta=Qta;
      Mon.InfoPrezzo=InfoPrezzo;
      Mon.Prezzo=Prezzo;
      Mon.Tipo=Tipo;
      return Mon;
  }
  
    /**
     * Costruisce un identificativo testuale del token adatto a distinguere token con lo stesso simbolo ma
     * indirizzo diverso: per NFT o token LP (simbolo che termina in {@code -LP}) include l'indirizzo di
     * contratto tra parentesi, altrimenti restituisce il solo simbolo. Un NFT su una rete EVM ha il nome di
     * {@link IdentitaNFT} ({@code #id (RETE:indirizzo)}, o la forma per contratto): il simbolo non entra nel nome.
     * @return l'identificativo del token
     */
    public String RitornaIDToken(){
      String nome;
      if (Tipo.equalsIgnoreCase("NFT")){
          String NomeNFT = IdentitaNFT.NomeDaImport(Rete, MonetaAddress, TokenId);
          nome = NomeNFT != null ? NomeNFT : Moneta+" ("+MonetaAddress+")";
      }
      else if (Moneta.trim().length()>2&&Moneta.trim().substring(Moneta.trim().length()-3, Moneta.trim().length()).equals("-LP")){
                nome=Moneta+" ("+MonetaAddress+")";
            }
      else nome=Moneta;
      if (!Tipo.equalsIgnoreCase("NFT")){
          //Lo stesso contratto con un nome solo: il nome che ha già in archivio (USDC.E dell'explorer contro USDC.e dei nodi)
          String InArchivio = NomiTokenArchivio.Nome(Rete, MonetaAddress);
          if (InArchivio != null) nome = InArchivio;
      }
      //Un NFT senza simbolo dava " (0x…)": il nome è la chiave della pila LIFO, senza spazi ai bordi (MovimentiCrypto.NormalizzaNomiMonete)
      return nome == null ? null : nome.trim();
  }
}
 
}


