/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.giacenzecrypto.giacenze_crypto;


import static com.giacenzecrypto.giacenze_crypto.Principale.Funzioni_isNumeric;
import static com.giacenzecrypto.giacenze_crypto.Principale.MappaCryptoWallet;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Year;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 *
 * @author luca.passelli
 */
public class Calcoli_RT {
    
    




  
    
    /**
     * L'istantanea dei prezzi di adesso con cui l'ultimo calcolo ha valutato l'anno in corso ({@link PrezziIstantanei}), {@code null} se
     * non c'era (anni chiusi, niente rete). Il dettaglio LiFo si apre dopo il calcolo, magari oltre i dieci minuti: deve usare la stessa
     * istantanea del riepilogo, o le righe dei lotti non sommerebbero al totale.
     */
    private static volatile PrezziIstantanei.Istantanea IstantaneaCorrenteRT;

    /** L'istantanea dei prezzi di adesso dell'ultimo calcolo, {@code null} se l'anno in corso non è stato valutato con quella. */
    static PrezziIstantanei.Istantanea IstantaneaAnnoCorrente() {
        return IstantaneaCorrenteRT;
    }

    /**
     * Ricalcola da zero il quadro RT (plusvalenze fiscali) per tutti gli anni presenti in
     * {@code Principale.MappaCryptoWallet}: è il metodo che orchestra l'intero motore del quadro
     * RT, analogo a {@code Calcoli_PlusvalenzeNew.AggiornaPlusvalenze} per il motore LIFO
     * principale. Scorre i movimenti in ordine cronologico raggruppandoli per gruppo wallet
     * (secondo l'opzione {@code PlusXWallet}) e, a ogni cambio di anno, chiude l'anno precedente
     * ({@link #ChiudiAnno}) calcolando la plusvalenza latente sulle giacenze residue. Rileva anche
     * due categorie di errore complessivi: movimenti privi di classificazione (campo 18 vuoto su
     * depositi/prelievi rilevanti) e movimenti rilevanti fiscalmente privi di prezzo.
     *
     * @param progress finestra di progresso/interruzione: se l'utente annulla ({@code progress.FineThread()}), il calcolo si interrompe restituendo {@code null}
     * @return un {@link AnalisiPlus} con le plusvalenze per anno e la mappa completa gruppo wallet/moneta, oppure {@code null} se l'elaborazione è stata interrotta dall'utente
     */
    public static AnalisiPlus CalcoliPlusvalenzeXAnno(Download progress){
        IstantaneaCorrenteRT = null;
        // DefaultTableModel ModelloTabellaRT = (DefaultTableModel) RT_Tabella_Principale.getModel();
      //  Funzioni_Tabelle_PulisciTabella(ModelloTabellaRT);
        String Errori="0";
        //Errori=0 -> Nessun errore
        //Errori=1 -> Errore Mancanza Classificazione
        //Errori=2 -> Errore Mancanza Prezzi
        //Errori=12 oppure 21 -> Tutti gli errori (In sostanza l'errore deve contenere tutti i codici di errore singoli trovati)
        AnalisiPlus ritorno=new AnalisiPlus();
        
        //ANNO,GRUPPOWALLET,MONETA,STACK della moneta
        Map<String, Map<String, Map<String, PlusXMoneta>>> MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta = new TreeMap<>();
        Map<String, Map<String, PlusXMoneta>> MappaGrWallet_MappaMoneta_PlusXMoneta= new TreeMap<>();
        Map<String,PlusXMoneta> MappaMoneta_PlusXMoneta;
        
        //controllo se devo o meno prendere in considerazione i gruppi wallet per il calcolo della plusvalenza
        boolean PlusXWallet=false;
        //P2 (ContoDerivati): i giroconti fra spot e conto derivati scaricano e caricano le pile come nel motore
        boolean ContoP2 = ContoDerivati.Attivo();
        String PlusXW=DatabaseH2.Pers_Opzioni_Leggi("PlusXWallet");
        if(PlusXW!=null && PlusXW.equalsIgnoreCase("SI")){
            PlusXWallet=true;
        }
        //Con il LiFo globale i gruppi wallet non hanno una pila propria: la tabella per gruppo si ricava
        //da quanto accumulato qui sotto (realizzato per movimento, quantità per gruppo), senza toccare il calcolo
        ritorno.GlobaleDivisoPerGruppo=!PlusXWallet;
        
        //Opzione della scheda "Plusvalenze (T/RT)": se attiva, l'anno in corso non viene calcolato.
        //I suoi movimenti non vengono nemmeno letti, così l'ultimo anno chiuso resta il precedente
        //e si evita il recupero dei prezzi attuali di tutte le monete in giacenza (la parte lenta di ChiudiAnno).
        boolean EscludiAnnoCorrente=false;
        String EAC=DatabaseH2.Pers_Opzioni_Leggi("RT_EscludiAnnoCorrente");
        if(EAC!=null && EAC.equalsIgnoreCase("SI")){
            EscludiAnnoCorrente=true;
        }
        String AnnoCorrente=String.valueOf(Year.now().getValue());
        String Anno=null;
        Map<String,BigDecimal[]> PlusvalenzeXAnno = new TreeMap<>(); 
        //BigDecimal[] così composto
        //0 - Anno
        //1 - Tot. Costi di Carico
        //2 - Tot. Realizzato
        //3 - Tot. Plusvalenza
        //4 - Tot. Plusvalenza non realizzata/latente
        //5 - Valore di Fine Anno
        //6 - Errori
        //String = Anno
        BigDecimal Plusvalenza = new BigDecimal("0");
        BigDecimal CostiCarico = new BigDecimal("0");
        BigDecimal Vendite = new BigDecimal("0");
     //   setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        for (String[] v : MappaCryptoWallet.values()) {
            
            //Il salto è in testa al ciclo perché i movimenti dell'anno escluso non devono contribuire
            //nemmeno a "Errori", che è cumulativo e finirebbe sulla riga dell'ultimo anno analizzato
            if (EscludiAnnoCorrente && v[1].split("-")[0].equals(AnnoCorrente)) continue;
            
           //Verifico se il movimento contiene errori di mancata classificazione
            String TipoMovimento=v[0].split("_")[4].trim();
            if ((v[22]!=null&&!v[22].equalsIgnoreCase("AU"))//Escludo movimenti automatici
                  &&
                  v[18].trim().equalsIgnoreCase("")//Includo solo movimenti senza causale
                  &&
                  (TipoMovimento.equalsIgnoreCase("DC")&&!Funzioni.isSCAM(v[11])&&new BigDecimal(v[13]).compareTo(BigDecimal.ZERO)!=0//Includo movimenti di deposito non scam
                      ||
                  TipoMovimento.equalsIgnoreCase("PC")&&!Funzioni.isSCAM(v[8])&&new BigDecimal(v[10]).compareTo(BigDecimal.ZERO)!=0))//Includo movimenti di prelievo
          {
                //Gestisco l'errore
                if(Errori.equals("0"))Errori="1";
                if (Errori.contains("2")&&!Errori.contains("1"))Errori=Errori+"1";
                ritorno.NonClassificatiXAnno.computeIfAbsent(v[1].split("-")[0], k -> new ArrayList<>()).add(v[0]);
          }
           //Verifico se il movimento contiene errori di mancato prezzo.
           //Controllo che il movimento non abbia prezzo e sia rilevante fiscalmente, o che sia una commissione da dedurre in un altro.
            if (!Prezzi.isMovimentoPrezzato(v)&&(v[33].equals("S")||DeduzioneCommissioni.ServeIlPrezzo(v[0]))) {           
                //Gestisco l'errore
                if(Errori.equals("0"))Errori="2";
                if (Errori.contains("1")&&!Errori.contains("2"))Errori=Errori+"2";
                ritorno.SenzaPrezzoXAnno.computeIfAbsent(v[1].split("-")[0], k -> new ArrayList<>()).add(v[0]);
          } 
            
            
            
           //System.out.println(progress.FineThread());
            if (progress.FineThread())
            {
                return null;
            }
            //if (Anno.isBlank())
            if (Anno!=null&&!Anno.equals(v[1].split("-")[0])){
                //Questa funzione va poi replicata a fine ciclo
                //Se sto facendo un cambio anno allora devo prendere l'intero stack e calcolare la pluvalenza latente per ogni crypto quindi fare le somme
                //inoltre mi copio lo stack che poi mi servirà in futuro
               
                //Questa mappa sarà quela che poi andrò a popolare e terrò da parte per analisi future
                //Per ora non la utilizzerò
                //ANNO,GRUPPOWALLET,MONETA,STACK della moneta
              //  Map<String, Map<String, Map<String, ArrayDeque>>> MappaAnno_MappaGrWallet_CryptoStack = new TreeMap<>();

              //la funzione ritorna false solo se ho premuto il pulsante interrompi nella progress bar
                ritorno.FotografaQtaGruppi(Anno);
                if(!ChiudiAnno(PlusvalenzeXAnno,Anno,MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta,progress,v[1].split("-")[0]))return null;               
            }
            
            Anno=v[1].split("-")[0];
            //Identifico e creo una o più mappe per il cryptostack a seconda che sia o meno gestiti gli stack divisi per Wallet
            
            
            

            
            String GruppoWallet=DatabaseH2.Pers_GruppoWallet_Leggi(v[3],true);
            String GruppoReale=GruppoWallet;
                if(!PlusXWallet)GruppoWallet="Globale";

            //A - INIZIALIZZA MAPPE PER ANNO

            if (MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta.get(Anno)==null){
                //Se non esiste la mappa per l'anno controllo se esiste già una mappa che arriva dagli anni passati
                //Se non esiste ne creo una nuova
                //Altrimenti duplico quella precedente e la aggiungo alla mappa
                //La mappa es. del 2022 deve infatti contenere tutti i dati degli anni passati + quelli del 2022 e così via per gli anni successivi
                if (MappaGrWallet_MappaMoneta_PlusXMoneta.isEmpty())
                   { 
                       MappaGrWallet_MappaMoneta_PlusXMoneta= new TreeMap<>();
                   }
                else{
                    //in questo caso devo clonare la mappa e tutti i suoi contenuti
                    //Questo perchè devo partire da dove ero arrivato ma con dei nuovi oggetti per il nuovo anno
                    MappaGrWallet_MappaMoneta_PlusXMoneta=new TreeMap<>(MappaGrWallet_MappaMoneta_PlusXMoneta);
                    for(String Wallet:MappaGrWallet_MappaMoneta_PlusXMoneta.keySet()){
                        MappaMoneta_PlusXMoneta=new TreeMap<>(MappaGrWallet_MappaMoneta_PlusXMoneta.get(Wallet));
                        MappaGrWallet_MappaMoneta_PlusXMoneta.put(Wallet, MappaMoneta_PlusXMoneta);
                        for(String Monetaa:MappaMoneta_PlusXMoneta.keySet()){
                            PlusXMoneta a = MappaMoneta_PlusXMoneta.get(Monetaa);
                            PlusXMoneta b = new PlusXMoneta();
                            b.movimentatoAnno=false;
                            b.Mon=a.Mon.ClonaMoneta();
                            b.CostoVendite="0.00";
                            b.ValVendita="0.00";
                            b.PlusLatente="0.00";
                            b.PlusRealizzata="0.00";
                            b.Mon.Prezzo="0.00";
                           // b.CompilaCampiDaMoneta(b.Mon);
                           //Adesso clono lo stack
                            if (a.Stack!=null){
                                b.Stack=a.Stack.clone();
                                }
                            MappaMoneta_PlusXMoneta.put(Monetaa, b);
                        }
                    }
                }
                MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta.put(Anno, MappaGrWallet_MappaMoneta_PlusXMoneta);
                }
            else {
                //Altrimenti la recupero
                MappaGrWallet_MappaMoneta_PlusXMoneta=MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta.get(Anno);
            }
            // Se adesso non esiste la mappa per wallet la creo
            if (MappaGrWallet_MappaMoneta_PlusXMoneta.get(GruppoWallet)==null){
               // CryptoStack2 = new TreeMap<>();
                MappaMoneta_PlusXMoneta= new TreeMap<>();
                MappaGrWallet_MappaMoneta_PlusXMoneta.put(GruppoWallet, MappaMoneta_PlusXMoneta);
                }
            else {
                //Altrimenti la recupero
                MappaMoneta_PlusXMoneta=MappaGrWallet_MappaMoneta_PlusXMoneta.get(GruppoWallet);
            }
            
   
            
            //B - Gestisco lo stack LiFo e aggiorno le quantità per tutti i movimenti
            //Dovrò escludere movimenti interni e spostamenti tra wallet (DA FARE!!!!)
            int Uscita=0;
            int Entrata=1;
            String IDTS[]=v[0].split("_");
            String Data=v[1];
            Moneta Monete[]=Moneta.RitornaMoneteDaMov(v);
            //P2: un movimento sul conto derivati ha la sua pila, come nel motore. Qui sta nella stessa mappa del gruppo con la moneta
            //col suffisso (chiave interna: Mon.Moneta resta il simbolo vero, per prezzi e alias)
            boolean SulConto = ContoP2 && ContoDerivati.SulContoP2(v, Principale.MappaCryptoWallet);
            String ChiaveU = ContoDerivati.ChiaveMoneta(Monete[Uscita].Moneta, SulConto);
            String ChiaveE = ContoDerivati.ChiaveMoneta(Monete[Entrata].Moneta, SulConto);
            

            for (int i = 0; i < 2; i++) {
                String ChiaveI = i == Uscita ? ChiaveU : ChiaveE;
                //Se l moneata ha un tipo e quel tipo è divers da fiat vado avanti
                if (!Monete[i].Tipo.isBlank() && !Monete[i].Tipo.equalsIgnoreCase("FIAT")) {
                    if(!PlusXWallet&&!SulConto)ritorno.AggiungiQtaGruppo(GruppoReale,Monete[i].Moneta,Monete[i].Qta);
                    //PARTE 1
                    //Faccio la somma delle qta e le scrivo nella mappa
                    //Questa parte va fatta senza filtri perchè per le quantità conto tutte le uscite e le entrate      
                    if (MappaMoneta_PlusXMoneta.get(ChiaveI) == null) {
                        //Se non ho ancora codificato la moneta nella mappa delle qta la inserisco
                        //e la inserisco nella mappa dei dettagli delle moneta
                        PlusXMoneta PlusXm = new PlusXMoneta();
                        PlusXm.movimentatoAnno=true;
                        PlusXm.CompilaCampiDaMoneta(Monete[i]);
                       // PlusXm.Put_Anno(Anno);
                      //  PlusXm.Put_Wallet(GruppoWallet);
                        MappaMoneta_PlusXMoneta.put(ChiaveI, PlusXm);
                    } else {
                        //adesso faccio la somma della qta nuova sulla vecchia                
                        PlusXMoneta PlusXm = MappaMoneta_PlusXMoneta.get(ChiaveI);
                        PlusXm.movimentatoAnno=true;
                        BigDecimal Qta = PlusXm.Get_Giacenza();
                        Qta = Qta.add(new BigDecimal(Monete[i].Qta));
                        PlusXm.Put_Giacenza(Qta.toPlainString());

                    }
                    
                    
                    //PARTE 2
                    //SISTEMO GLI SCAMBI TRA WALLET
                    //Con P2 una gamba del giroconto del margine scarica (uscita) e carica al valore (entrata) anche se e' TI o PTW/DTW.
                    //Le pile qui sono per gruppo e, per il conto derivati, per moneta col suffisso (ChiaveMoneta): come il motore, spot e conto
                    //hanno pile e giacenze separate. Il totale delle plusvalenze comunque non viene dalle pile (v[19])
                    boolean GirocontoP2 = ContoP2 && ContoDerivati.IsGirocontoP2(v, Principale.MappaCryptoWallet);
                    if (i==Uscita&&!Monete[Uscita].CostoCarico.isBlank()&&((!v[18].contains("PTW")&&!IDTS[4].equalsIgnoreCase("TI"))||GirocontoP2)){
                        //I movimenti interni (TI) non voglio vengano considerati
                        //Tolgo il token dallo stack se non sono PTW, i PTW infatti vengono scaricati nel momento in cui arrivano a detinazione
                        //e solo se si è deciso di distinguere le plusvalenze per gruppo wallet altrimenti vengono considerati alla stregua di un trasferimento interno
                        //PTW sono prelievi che vanno ad altro wallet di proprietà
                        //in ogni caso non vanno trasferiti in questa sezione
                        //NFT di una posizione di liquidità con le quote della posizione: la pila si scarica sulle quote, come nel motore
                        StackLIFO_TogliQta(MappaMoneta_PlusXMoneta,ChiaveU,PosizioniLiquidita.QtaPila(v, Monete[Uscita].Moneta, true, Monete[Uscita].Qta),true);
                    }
                    
                    if (i == Entrata && !Monete[Entrata].CostoCarico.isBlank()) {
                        if (!IDTS[4].equalsIgnoreCase("TI") || GirocontoP2) {
                            if (!v[18].contains("DTW") || GirocontoP2) {
                                StackLIFO_InserisciValore(MappaMoneta_PlusXMoneta, ChiaveE, PosizioniLiquidita.QtaPila(v, Monete[Entrata].Moneta, false, Monete[Entrata].Qta), Monete[Entrata].CostoCarico,Data,v[0]);
                            } else {
                                //Se è un DTW devo quindi anche scaricare il movimento PTW contrario
                                //se è attiva la funzione delle divisione delle plusvalenze per gruppo
                                //e se lo scambio avviene tra wallet di gruppi diversi
                                //Recupero quindi il tutto dalla funzione che c'è nel calcolo delle pluvalenze
                                String ris[] = Calcoli_PlusvalenzeNew.RitornaIDeGruppoControparteSeGruppoDiverso(v);
                                String IDControparte = ris[0];
                                String WalletControparte = ris[1];
                                //IDControparte è null se i wallet di origine e destinazione sono uguali o se
                                //non è attiva la funzione per separare le plusvalenze per wallet
                                if (IDControparte != null) {
                                    StackLIFO_InserisciValore(MappaMoneta_PlusXMoneta, ChiaveE, PosizioniLiquidita.QtaPila(v, Monete[Entrata].Moneta, false, Monete[Entrata].Qta), Monete[Entrata].CostoCarico,Data,v[0]);
                                    Map<String, PlusXMoneta> CryptoStack2 = MappaGrWallet_MappaMoneta_PlusXMoneta.get(WalletControparte);
                                    String Mov[] = Principale.MappaCryptoWallet.get(IDControparte);
                                    StackLIFO_TogliQta(CryptoStack2, ContoDerivati.ChiaveMoneta(Mov[8], ContoP2 && ContoDerivati.SulContoP2(Mov, Principale.MappaCryptoWallet)), PosizioniLiquidita.QtaPila(Mov, Mov[8], true, Mov[10]), true);
                                }

                            }
                        }
                    }
                }
            }
            
            
            
            
            //PARTE D
            //ANALISI DEI SOLI MOVIMENTI RILEVANTI E INSERIMENTO DEI DATI IN TABELLA
            
            
            //Se inoltre è un movimento fiscalmente rilevante mi salvo costo di carico, valore transazione e plusvalenza divisa per anno
            //dobbiamo controllare i cashback come vengono gestiti.
            if (v[33].equals("S")) {
                //Corrispettivo: il valore della riga, salvo restituzioni e liquidazioni dei prestiti al valore del prestito (Prestiti)
                String Corrispettivo = Prestiti.CorrispettivoFiscale(v);
                //Costo: quello dei lotti piu' le commissioni dedotte, se l'utente le deduce (DeduzioneCommissioni)
                String Costo = DeduzioneCommissioni.CostoFiscale(v);
                //Un deposito FIAT che realizza (rimborso da fallimento oltre il credito, FallimentiPiattaforme) non ha
                //una voce per moneta, perche' la PARTE 1 salta i FIAT: gliene do una a giacenza zero, per la plusvalenza
                if (Monete[Uscita].Moneta.isBlank() && MappaMoneta_PlusXMoneta.get(ChiaveE) == null) {
                    PlusXMoneta PlusXm = new PlusXMoneta();
                    PlusXm.movimentatoAnno = true;
                    Moneta m = Monete[Entrata].ClonaMoneta();
                    m.Qta = "0";
                    m.Prezzo = "0.00";
                    PlusXm.CompilaCampiDaMoneta(m);
                    MappaMoneta_PlusXMoneta.put(ChiaveE, PlusXm);
                }
                if(!PlusXWallet){
                    //Stessa moneta su cui il blocco qui sotto scrive vendite, costi e plusvalenza
                    String MonetaRealizzo=Monete[Uscita].Moneta.isBlank()?Monete[Entrata].Moneta:Monete[Uscita].Moneta;
                    ritorno.AccumulaRealizzatoGruppo(Anno,GruppoReale,MonetaRealizzo,
                            Corrispettivo.isEmpty()?BigDecimal.ZERO:new BigDecimal(Corrispettivo),
                            Costo.isEmpty()?BigDecimal.ZERO:new BigDecimal(Costo),
                            Funzioni_isNumeric(v[19], false)?new BigDecimal(v[19]):BigDecimal.ZERO);
                }
                //Per prima cosa verifico se l'anno è vuoto e in quel caso lo valorizzo
                BigDecimal PlusAnno[];
                if (PlusvalenzeXAnno.get(Anno)==null)
                {
                    PlusAnno=new BigDecimal[9];   
                    //System.out.println(Anno);
                    PlusAnno[0]=new BigDecimal(Anno);//Anno
                    PlusAnno[1]=new BigDecimal(0);//Costo Carico
                    PlusAnno[2]=new BigDecimal(0);//Realizzato
                    PlusAnno[3]=new BigDecimal(0);//Plusvalenza
                    PlusAnno[4]=new BigDecimal(0);//Plusvalenza Latente
                    PlusAnno[5]=new BigDecimal(0);//Valore Rimanenze
                    PlusAnno[6]=new BigDecimal(Errori);//Errori
                    PlusAnno[7]=new BigDecimal(0);//Plusvalenza Latente del conto derivati
                    PlusAnno[8]=new BigDecimal(0);//Valore Rimanenze del conto derivati
                    PlusvalenzeXAnno.put(Anno, PlusAnno);
                    
                    
                }
                else
                {
                    PlusAnno=PlusvalenzeXAnno.get(Anno);
                    PlusAnno[6]=new BigDecimal(Errori);//Aggiorno il campo errori qualora ve ne fossero
                }
                if (Funzioni_isNumeric(v[19], false)) {
                    Plusvalenza = Plusvalenza.add(new BigDecimal(v[19]));
                    PlusAnno[3] = PlusAnno[3].add(new BigDecimal(v[19]));
                    //La plusvalenza la realizzo o vendendo oppure se ho un earn
                    //Quindi adesso vedo se il movimento contiene solo un token in ingresso e ha relizzato pluvalenza
                    //vuol dire che devo mettere su quel token la plusvalenza
                    //in alternativa lo devo mettere sul token in uscita
                    BigDecimal PlusVal;
                    if (Monete[Uscita].Moneta.isBlank()){
                        PlusVal=MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta
                            .get(Anno)
                            .get(GruppoWallet)
                            .get(ChiaveE)
                            .Get_PlusRealizzata().add(new BigDecimal(v[19]));
                        MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta
                            .get(Anno)
                            .get(GruppoWallet)
                            .get(ChiaveE)
                            .Put_PlusRealizzata(PlusVal.toPlainString());
                    }
                    else{
                        PlusVal=MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta
                            .get(Anno)
                            .get(GruppoWallet)
                            .get(ChiaveU)
                            .Get_PlusRealizzata().add(new BigDecimal(v[19]));
                        MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta
                            .get(Anno)
                            .get(GruppoWallet)
                            .get(ChiaveU)
                            .Put_PlusRealizzata(PlusVal.toPlainString());
                    
                    }
                }
                if (!Corrispettivo.isEmpty()) {
                    //System.out.println(Monete[Uscita].Moneta);
                    Vendite = Vendite.add(new BigDecimal(Corrispettivo));
                    PlusAnno[2] = PlusAnno[2].add(new BigDecimal(Corrispettivo));
                    //adesso solo per le moete uscite salvo il valore della vendita per moneta
                    //DA FARE!!!
                    //Il Valore Vendita lo realizzo o vendendo oppure se ho un earn
                    //Quindi adesso vedo se il movimento contiene solo un token in ingresso e ha relizzato pluvalenza
                    //vuol dire che devo mettere su quel token la plusvalenza
                    //in alternativa lo devo mettere sul token in uscita
                    BigDecimal ValVen;
                    if (Monete[Uscita].Moneta.isBlank()){
                        ValVen=MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta
                            .get(Anno)
                            .get(GruppoWallet)
                            .get(ChiaveE)
                            .Get_ValVendite().add(new BigDecimal(Corrispettivo));
                        MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta
                            .get(Anno)
                            .get(GruppoWallet)
                            .get(ChiaveE)
                            .Put_ValVendite(ValVen.toPlainString());
                    }
                    else{
                        ValVen=MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta
                            .get(Anno)
                            .get(GruppoWallet)
                            .get(ChiaveU)
                            .Get_ValVendite().add(new BigDecimal(Corrispettivo));
                        MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta
                            .get(Anno)
                            .get(GruppoWallet)
                            .get(ChiaveU)
                            .Put_ValVendite(ValVen.toPlainString());
                    }
                }
                if (!Costo.isEmpty()) {
                    CostiCarico = CostiCarico.add(new BigDecimal(Costo));
                    PlusAnno[1] = PlusAnno[1].add(new BigDecimal(Costo));
                    //adesso solo per le moete uscite salvo il costo di carico per moneta
                    //Il Valore Vendita lo realizzo o vendendo oppure se ho un earn
                    //Quindi adesso vedo se il movimento contiene solo un token in ingresso e ha relizzato pluvalenza
                    //vuol dire che devo mettere su quel token la plusvalenza
                    //in alternativa lo devo mettere sul token in uscita
                    BigDecimal ValCosto;
                    if (Monete[Uscita].Moneta.isBlank()){
                        ValCosto=MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta
                            .get(Anno)
                            .get(GruppoWallet)
                            .get(ChiaveE)
                            .Get_ValCosto().add(new BigDecimal(Costo));
                        MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta
                            .get(Anno)
                            .get(GruppoWallet)
                            .get(ChiaveE)
                            .Put_ValCosto(ValCosto.toPlainString());
                    }
                    else{
                        ValCosto=MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta
                            .get(Anno)
                            .get(GruppoWallet)
                            .get(ChiaveU)
                            .Get_ValCosto().add(new BigDecimal(Costo));
                        MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta
                            .get(Anno)
                            .get(GruppoWallet)
                            .get(ChiaveU)
                            .Put_ValCosto(ValCosto.toPlainString());
                    }
                }
            }
            

                                            
        }
              //ChiudiAnno(PlusvalenzeXAnno,Anno,MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta,progress);
          //Con l'anno corrente escluso si passa l'anno corrente stesso: dentro ChiudiAnno il riempimento
          //dei buchi scatta solo se la distanza è maggiore di 1, quindi la riga esclusa non viene ricreata
          String year = String.valueOf(Year.now().getValue()+(EscludiAnnoCorrente?0:1));
          ritorno.FotografaQtaGruppi(Anno);
          //System.out.println(year);
          if(!ChiudiAnno(PlusvalenzeXAnno,Anno,MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta,progress,year))return null;
      // return PlusvalenzeXAnno;
       ritorno.Put_PluvalenzeXAnno(PlusvalenzeXAnno);
       ritorno.Put_MappaCompleta(MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta);
       
       
       
       
       
       
       
       return ritorno;
    }
    
    
       /**
        * Chiude l'elaborazione RT di {@code Anno}: per ogni gruppo wallet e moneta con giacenza
        * residua positiva, estrae dal LIFO RT il costo di carico corrispondente ({@link #StackLIFO_TogliQta}
        * in sola lettura), recupera il prezzo di mercato a fine anno (o alla data odierna se
        * {@code Anno} è l'anno corrente) e calcola la plusvalenza latente, accumulandola nel totale
        * annuo ({@code PlusvalenzeXAnno}). Se tra {@code Anno} e {@code AnnoSuccessivo} ci sono anni
        * senza movimenti, la mappa viene clonata e la chiusura richiamata ricorsivamente su
        * quegli anni "vuoti" così da avere comunque un rigo per ciascuno.
        *
        * @param PlusvalenzeXAnno mappa anno → totali RT ({@code BigDecimal[9]}: anno, costo carico, realizzato, plusvalenza, plusvalenza latente, valore rimanenze, errori, plusvalenza latente e valore rimanenze del conto derivati), aggiornata in place
        * @param Anno anno da chiudere; se {@code null} non fa nulla e ritorna {@code true} (buco tra un anno e il successivo)
        * @param MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta mappa completa anno/gruppo wallet/moneta con lo stato LIFO RT
        * @param progress finestra di progresso/interruzione, controllata a ogni moneta elaborata
        * @param AnnoSuccessivo anno immediatamente successivo nel ciclo dei movimenti, usato per rilevare ed elaborare anni intermedi senza movimenti
        * @return {@code false} se l'utente ha interrotto l'elaborazione tramite {@code progress}; {@code true} altrimenti
        */
       public static boolean ChiudiAnno(Map<String,BigDecimal[]> PlusvalenzeXAnno,
            String Anno,
            Map<String, Map<String, Map<String, PlusXMoneta>>> MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta,
            Download progress,
            String AnnoSuccessivo){

          // System.out.println(Anno);
            //Questo serve se ci sono anni buchi tra quello che sto analizzando e il prossimo       
            if (Anno==null)return true;
            boolean ritorno=true;
            //1 - Prendo ogni wallet
            //2 - Per ogni wallet estraggo tutte le monete che lo compongono
            //3 - Per ogni moneta trovo la plusvalenza sottraendo le rimanenze (QTA)
            //Recupero i dati dell'anno da analizzare
                BigDecimal PlusAnno[]=PlusvalenzeXAnno.get(Anno);
                if (PlusAnno==null){
                    PlusAnno=new BigDecimal[9];   
                    //System.out.println(Anno);
                    PlusAnno[0]=new BigDecimal(Anno);//Anno
                    PlusAnno[1]=new BigDecimal(0);//Costo Carico
                    PlusAnno[2]=new BigDecimal(0);//Realizzato
                    PlusAnno[3]=new BigDecimal(0);//Plusvalenza
                    PlusAnno[4]=new BigDecimal(0);//Plusvalenza Latente
                    PlusAnno[5]=new BigDecimal(0);//Valore Rimanenze
                    PlusAnno[6]=new BigDecimal(0);//Errori
                    PlusAnno[7]=new BigDecimal(0);//Plusvalenza Latente del conto derivati
                    PlusAnno[8]=new BigDecimal(0);//Valore Rimanenze del conto derivati
                    PlusvalenzeXAnno.put(Anno, PlusAnno);
                }
                //BigDecimal PluvalenzaLatente=PlusAnno[4];
               // long d=Long.parseLong("1731667965000");
                long d=System.currentTimeMillis();
                //i prezzi attuali saranno quelli di inizio giornata
                
                String DataAttualeAllOra=FunzioniDate.ConvertiDatadaLong(d)+" 00:00";
               String AnnoAttuale=DataAttualeAllOra.split("-")[0];
               d=FunzioniDate.ConvertiDatainLongMinuto(DataAttualeAllOra);
                if (!AnnoAttuale.equals(Anno)){
                    String Data=String.valueOf(Integer.parseInt(Anno)+1)+"-01-01 00:00";
                    //System.out.println(Data);
                    d= FunzioniDate.ConvertiDatainLongMinuto(Data);
                }
                Map<String, Map<String, PlusXMoneta>> MappaGrWallet_MappaMoneta_PlusXMoneta=MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta.get(Anno);

                //Pre-scarico: raccolgo qui le stesse monete (qta>0, in ogni wallet dell'anno) che il
                //doppio ciclo qui sotto sta per valorizzare una per una a 'd', e le chiedo a lotti invece
                //di lasciare che DammiPrezzoTransazione lanci un processo Node per ognuna non ancora in
                //cache. Non cambia quale prezzo viene scelto (vedi Prezzi.PreScaricaPrezziMonete).
                List<Moneta> MoneteDaValorizzare = new ArrayList<>();
                for (Map<String, PlusXMoneta> MappaMoneta : MappaGrWallet_MappaMoneta_PlusXMoneta.values()) {
                    for (PlusXMoneta px : MappaMoneta.values()) {
                        Moneta mCandidata = px.Get_Moneta();
                        if (new BigDecimal(mCandidata.Qta).compareTo(BigDecimal.ZERO) > 0) {
                            MoneteDaValorizzare.add(mCandidata);
                        }
                    }
                }
                //Anno in corso: prezzi di adesso (PrezziIstantanei, solo in memoria) al posto di quelli di stamattina. Il personalizzato vince, e una
                //moneta senza un prezzo di adesso ripiega sulla strada normale (cache, poi rete) come prima: solo queste si pre-scaricano
                final PrezziIstantanei.Istantanea IstantaneaAnno = AnnoAttuale.equals(Anno) ? PrezziIstantanei.Ottieni(MoneteDaValorizzare) : null;
                if (IstantaneaAnno != null) {
                    IstantaneaCorrenteRT = IstantaneaAnno;
                    final long dMarcatore = d;
                    MoneteDaValorizzare.removeIf(mv -> IstantaneaAnno.CopreMoneta(mv, dMarcatore));
                }
                Prezzi.PreScaricaPrezziMonete(MoneteDaValorizzare, d, progress, "RT");

                for (String Wallet : MappaGrWallet_MappaMoneta_PlusXMoneta.keySet()){
                    Map<String, PlusXMoneta> MappaMoneta_PlusXMoneta=MappaGrWallet_MappaMoneta_PlusXMoneta.get(Wallet);
                    for (String Moneta : MappaMoneta_PlusXMoneta.keySet()){
                        if (progress.FineThread())
                        {
                            progress.dispose();
                            return false;
                        }
                        Moneta mon=MappaMoneta_PlusXMoneta.get(Moneta).Get_Moneta();
                        BigDecimal qta = new BigDecimal(mon.Qta);
                        //Se la qyìta è minoreo uguale a zeno non faccio nulla
                        if (qta.compareTo(new BigDecimal(0)) > 0) {

                            //questa funzione ritorna il valore al costo di carico della moneta appena levata dallo stack
                            //L'NFT di una posizione di liquidità con aggiunte ha la pila in quote (PosizioniLiquidita): si legge tutta
                            String QtaDaLeggere = qta.toPlainString();
                            ArrayDeque<String[]> PilaFine = MappaMoneta_PlusXMoneta.get(Moneta).Get_CryptoStack();
                            if (PosizioniLiquidita.PilaAQuote(PilaFine, 4, mon.Moneta)) {
                                BigDecimal Tutta = BigDecimal.ZERO;
                                for (String[] l : PilaFine) Tutta = Tutta.add(new BigDecimal(l[1]).abs());
                                QtaDaLeggere = Tutta.toPlainString();
                            }
                            BigDecimal CostoCarico = new BigDecimal(StackLIFO_TogliQta(MappaMoneta_PlusXMoneta, Moneta, QtaDaLeggere, false));
                            //MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta.get(Anno).get(Wallet).get(Moneta).Put_ValCosto(CostoCarico.toPlainString());
                           // MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta.get(Anno).get(Wallet).get(Moneta).Mon.Qta="100";
                            //Adesso devo trovare il Valore di Vendita della Moneta
                            //mon.MonetaAddress="";
                            
                            //System.out.println(mon.Moneta+"-"+mon.MonetaAddress+"-"+mon.Qta+"-"+mon.Rete+"-"+d);
                            final Moneta monPrezzo = mon;
                            final long dPrezzo = d;
                            BigDecimal PrezzoV = new BigDecimal(PrezziIstantanei.Con(IstantaneaAnno, dPrezzo,
                                    () -> Prezzi.DammiPrezzoTransazione(monPrezzo, null, dPrezzo, "0", false, 2, monPrezzo.Rete, "")));
                            //Token X.DA_CONSEGNARE: la moneta è già stata ceduta con lo scambio e la sua plusvalenza è realizzata alla data
                            //del deposito, quindi qui il costo è il valore di fine anno: la riga resta visibile, il valore entra nelle
                            //rimanenze e la plusvalenza latente è zero (senza lotti, il costo zero darebbe una latente pari all'intero valore)
                            CostoCarico = TokenDaConsegnare.CostoDiCarico(mon.Moneta, PrezzoV, CostoCarico);
                            
                            MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta.get(Anno).get(Wallet).get(Moneta).Mon.Prezzo=PrezzoV.toPlainString();
                          //  System.out.println(Anno+" - "+MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta.get(Anno).get(Wallet).get(Moneta).Mon.Prezzo);
                            
                          /*  if (MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta.get(String.valueOf(Integer.parseInt(Anno)-1))!=null){
                            System.out.println(Integer.parseInt(Anno)-1+" - "+MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta.get(String.valueOf(Integer.parseInt(Anno)-1)).get(Wallet).get(Moneta).Mon.Prezzo);
                            }
                            System.out.println("-------");*/
                            //System.out.println(MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta.get(Anno).get(Wallet).get(Moneta).Mon.Prezzo);
                            //BigDecimal PrezzoV = new BigDecimal(Prezzi.DammiPrezzoTransazione(mon, null, d, null, true, 15, null));
                            PlusAnno[ContoDerivati.IsChiaveConto(Moneta) ? 8 : 5] = PlusAnno[ContoDerivati.IsChiaveConto(Moneta) ? 8 : 5].add(PrezzoV);
                            /*if (Anno.equals("2023")&&Moneta.equalsIgnoreCase("ETH")) {
                                System.out.println(mon.Moneta + " - " + Wallet+" - "+mon.Qta+" - "+Anno+" - "+PrezzoV);
                                System.out.println(mon.Rete + " - " + Wallet+" - "+mon.MonetaAddress+" - "+Anno+" - "+PrezzoV);
                                System.out.println(d);
                                }*/
                            //per trovare la plusvalenza devo quindi prima trovare il prezzo a fine anno e fare la sottrazione
                            BigDecimal PluvalenzaLatente = PrezzoV.subtract(CostoCarico);                          
                            MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta.get(Anno).get(Wallet).get(Moneta).Put_PlusLatente(PluvalenzaLatente.toPlainString());
                            MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta.get(Anno).get(Wallet).get(Moneta).Put_PMC(CostoCarico.divide(qta,5,RoundingMode.HALF_UP).stripTrailingZeros().toPlainString());
                            PlusAnno[ContoDerivati.IsChiaveConto(Moneta) ? 7 : 4] = PlusAnno[ContoDerivati.IsChiaveConto(Moneta) ? 7 : 4].add(PluvalenzaLatente);
                            /*if (Moneta.equalsIgnoreCase("CRO")){
                            System.out.println(Wallet+" - "+qta+" - "+Anno+" - "+PluvalenzaLatente);
                        }*/
                        }
                        else{
                            MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta.get(Anno).get(Wallet).get(Moneta).Mon.Prezzo="0.00";
                        }
                    }
                }
                //Se anno successivo non è il successivo ma magari è 2 anni più in la significa che negli anni intermedi non ho avuto movimenti
           //In ogni caso dovrò creare la riga anche per gli anni senza movimenti per cui richiamo la stessa funzione in maniera ricorsiva aggiungendo 1 anno
           if (Integer.valueOf(AnnoSuccessivo)-Integer.valueOf(Anno)>1){
               System.out.println(Anno+" - "+AnnoSuccessivo);
                //Qua va scritto il tutto
                //clono la mappa dell'anno e la metto sull'anno successivo
                Map<String, Map<String, PlusXMoneta>> temp=new TreeMap<>(MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta.get(Anno));
                Anno=String.valueOf(Integer.parseInt(Anno)+1);
                System.out.println(Anno+"-------------");
               // MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta.put(Anno, temp);
                
                
           /*    if (temp.isEmpty())
                   { 
                       temp= new TreeMap<>();
                   }
                else{*/
                    //in questo caso devo clonare la mappa e tutti i suoi contenuti
                    //Questo perchè devo partire da dove ero arrivato ma con dei nuovi oggetti per il nuovo anno
                    temp=new TreeMap<>(temp);
                    for(String Wallet:temp.keySet()){
                        Map<String, PlusXMoneta> MappaMoneta_PlusXMoneta=new TreeMap<>(temp.get(Wallet));
                        //inserisco il nuovo oggetto
                        temp.put(Wallet, MappaMoneta_PlusXMoneta);
                        for(String Monetaa:MappaMoneta_PlusXMoneta.keySet()){
                            PlusXMoneta a = MappaMoneta_PlusXMoneta.get(Monetaa);
                            PlusXMoneta b = new PlusXMoneta();
                           // PlusXMoneta b = MappaMoneta_PlusXMoneta.get(Monetaa);
                            b.movimentatoAnno=false;
                            b.Mon=a.Mon.ClonaMoneta();
                           //Adesso clono lo stack
                            if (a.Stack!=null){
                                b.Stack=a.Stack.clone();
                                }
                            MappaMoneta_PlusXMoneta.put(Monetaa, b);
                        }
                    }
                
                MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta.put(Anno, temp);
               // MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta.put(Anno, MappaGrWallet_MappaMoneta_PlusXMoneta);
          //      }
                
                
                
                
                
                
                //richiamo la funzione
                ritorno=ChiudiAnno(PlusvalenzeXAnno,Anno,MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta,progress,AnnoSuccessivo);
           }
                return ritorno;
    } 
    
     /**
      * Inserisce (push) un lotto nello stack LIFO RT della moneta indicata, analogo a
      * {@code Calcoli_PlusvalenzeNew.StackLIFO_InserisciValore} ma per il motore del quadro RT
      * (lo stack è tenuto dentro il {@link PlusXMoneta} della moneta invece che in una mappa esterna).
      *
      * @param MappaMoneta_PlusXMoneta mappa moneta → stato RT del gruppo wallet corrente; deve già contenere una entry per {@code Moneta}
      * @param Moneta simbolo della criptoattività del lotto in ingresso
      * @param Qta quantità del lotto (il segno non è rilevante, viene usato il valore assoluto)
      * @param Valore costo di carico del lotto
      * @param Data data del lotto
      * @param ID ID della transazione di origine del lotto
      */
     public static void StackLIFO_InserisciValore(Map<String, PlusXMoneta> MappaMoneta_PlusXMoneta, String Moneta,String Qta,String Valore,String Data,String ID) {
   // MappaMoneta_PlusXMoneta
           // Map<String, ArrayDeque> CryptoStack
    ArrayDeque<String[]> stack;
    String valori[]=new String[5];
    valori[0]=Moneta;
    valori[1]=new BigDecimal(Qta).abs().toPlainString();
    valori[2]=Valore;
    valori[3]=Data;
    valori[4]=ID;

        if(MappaMoneta_PlusXMoneta.get(Moneta).Get_CryptoStack()==null){
           stack = new ArrayDeque<>(); 
        }else{
            stack=MappaMoneta_PlusXMoneta.get(Moneta).Get_CryptoStack();
        }
        stack.push(valori);
        MappaMoneta_PlusXMoneta.get(Moneta).Put_CryptoStack(stack);
        //Adesso dovrei ributtare nella mappa il valore ma non credo che serva
        //Da testare

}  
     
     
  
      /**
       * Estrae dallo stack LIFO RT di {@code Moneta} i lotti necessari a coprire {@code Qta} e ne
       * calcola il costo di carico complessivo, analogo a {@code Calcoli_PlusvalenzeNew.StackLIFO_TogliQta}
       * ma per il motore del quadro RT (lo stack è tenuto dentro il {@link PlusXMoneta} della moneta).
       *
       * @param MappaMoneta_PlusXMoneta mappa moneta → stato RT del gruppo wallet corrente
       * @param Moneta simbolo della criptoattività da cui estrarre
       * @param Qta quantità da estrarre (il segno non è rilevante, viene usato il valore assoluto); se vuota o {@code Moneta} è vuota non viene fatto nulla
       * @param toglidaStack se {@code true} lo stack viene effettivamente modificato; se {@code false} si opera su un clone (sola lettura/simulazione, usato da {@link #ChiudiAnno})
       * @return il costo di carico complessivo estratto, come stringa decimale (scala 2); "0.00" se lo stack della moneta non esiste, stringa vuota se {@code Qta}/{@code Moneta} sono vuote
       */
      public static String StackLIFO_TogliQta(Map<String, PlusXMoneta> MappaMoneta_PlusXMoneta, String Moneta,String Qta,boolean toglidaStack) {
    
    //come ritorno ci invio il valore della movimentazione
    String ritorno="0.00";
    if (!Qta.isBlank()&&!Moneta.isBlank()){//non faccio nulla se la momenta o la qta non è valorizzata
    ArrayDeque<String[]> stack;

    BigDecimal qtaRimanente=new BigDecimal(Qta).abs();
    BigDecimal costoTransazione=new BigDecimal("0");
    //prima cosa individuo la moneta e prendo lo stack corrispondente
    if(MappaMoneta_PlusXMoneta.get(Moneta).Get_CryptoStack()==null){
        //ritorno="0";
    }else{
          //  System.out.println("OKokokokoko");
            
        if (toglidaStack)stack=MappaMoneta_PlusXMoneta.get(Moneta).Get_CryptoStack();
        else{
            ArrayDeque<String[]> stack2=MappaMoneta_PlusXMoneta.get(Moneta).Get_CryptoStack();
            stack=stack2.clone();
        }
       // ArrayDeque<String[]> stack2=CryptoStack.get(Moneta);
       // stack=stack2.clone();
        //System.out.println(Moneta+" - "+stack.size()+" - "+qtaRimanente.compareTo(new BigDecimal ("0")));
        while (qtaRimanente.compareTo(new BigDecimal ("0"))>0 && !stack.isEmpty()){ //in sostanza fino a che la qta rimanente è maggiore di zero oppure ho finito lo stack
           // System.out.println(Moneta+" - "+stack.size()+" - "+qtaRimanente.compareTo(new BigDecimal ("0")));
            String ultimoRecupero[];
            ultimoRecupero=stack.pop();
            BigDecimal qtaEstratta=new BigDecimal(ultimoRecupero[1]).abs();            
            BigDecimal costoEstratta=new BigDecimal(ultimoRecupero[2]).abs();
            String Data=ultimoRecupero[3];
            String IDIniziale=ultimoRecupero[4];
            
            
         //  if (Moneta.equalsIgnoreCase("usdt")){ 
         //       System.out.println(ultimoRecupero[1]+" - "+ultimoRecupero[2]+" - "+stack.size());
          //      System.out.println(qtaRimanente);
          //      }
            //System.out.println(qtaEstratta+" - "+costoEstratta);
            if (qtaEstratta.compareTo(qtaRimanente)<=0)//se qta estratta è minore o uguale alla qta rimanente allora
                {
                //imposto il nuovo valore su qtarimanente che è uguale a qtarimanente-qtaestratta
                qtaRimanente=qtaRimanente.subtract(qtaEstratta);
                //System.out.println(qtaRimanente);
                //recupero il valore di quella transazione e la aggiungo al costoTransazione
                costoTransazione=costoTransazione.add(costoEstratta);
            }else{
                //in quersto caso dove la qta estratta dallo stack è maggiore di quella richiesta devo fare dei calcoli ovvero
                //recuperare il prezzo della sola qta richiesta e aggiungerla al costo di transazione totale
                //recuperare il prezzo della qta rimanente e la qta rimanente e riaggiungerla allo stack
                //non ho più qta rimanente
                String qtaRimanenteStack=qtaEstratta.subtract(qtaRimanente).toPlainString();
                //System.out.println(qtaRimanenteStack);
               // System.out.println(qtaEstratta+" - "+qtaRimanente+"- "+qtaRimanenteStack);
                String valoreRimanenteSatck=costoEstratta.divide(qtaEstratta,VarStatiche.DecimaliCalcoli+10,RoundingMode.HALF_UP).multiply(new BigDecimal(qtaRimanenteStack)).setScale(VarStatiche.DecimaliCalcoli,RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
                String valori[]=new String[]{Moneta,qtaRimanenteStack,valoreRimanenteSatck,Data,IDIniziale};
                stack.push(valori);
                costoTransazione=costoTransazione.add(costoEstratta.subtract(new BigDecimal(valoreRimanenteSatck)));
                qtaRimanente=new BigDecimal("0");//non ho più qta rimanente
            }
            
        }
        //pop -> toglie dello stack l'ultimo e recupera il dato
        //peek - > recupera solo il dato

    }
    ritorno=costoTransazione.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }else return "";
   // System.out.println(ritorno);
    return ritorno;
   // System.out.println(Moneta +" - "+stack.size());
}      
     
 

      
      
      
  public static class AnalisiPlus {


  Map<String,BigDecimal[]> PlusvalenzeXAnno;
  Map<String, Map<String, Map<String, PlusXMoneta>>> MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta;
  
  
  public String ListaIDcoinvolti="";

  /**
   * {@code true} se il LiFo è globale (opzione {@code PlusXWallet} spenta): la mappa completa ha allora il solo
   * gruppo {@code "Globale"} e {@link #RitornaTabellaGruppiAnno} ripartisce i risultati per gruppo wallet con i
   * dati qui sotto. Informativo: la pila e i totali dell'anno restano quelli globali.
   */
  boolean GlobaleDivisoPerGruppo=false;

  /**
   * Gli ID dei movimenti che accendono gli errori della riga di un anno, per anno del movimento: non classificati e senza prezzo. La riga
   * porta anche gli errori degli anni prima (i costi arrivano da lì), quindi chi legge somma da qui all'indietro. Le regole sono quelle di
   * {@link Calcoli_RT#CalcoliPlusvalenzeXAnno}, che li raccoglie: nessuno le ripeta altrove.
   */
  final TreeMap<String, List<String>> NonClassificatiXAnno=new TreeMap<>(), SenzaPrezzoXAnno=new TreeMap<>();
  //Anno → gruppo wallet → {valore movimenti rilevanti, costo di carico, plusvalenza realizzata}
  private final Map<String, Map<String, BigDecimal[]>> RealizzatoXGruppo=new TreeMap<>();
  //Quantità cumulata gruppo wallet → moneta (somma di tutti i movimenti fin qui, trasferimenti compresi)
  private final Map<String, Map<String, BigDecimal>> QtaGruppiCorrente=new TreeMap<>();
  //Fotografia di QtaGruppiCorrente a fine di ogni anno con movimenti: anno → gruppo → moneta → quantità
  private final TreeMap<String, Map<String, Map<String, BigDecimal>>> QtaGruppiXAnno=new TreeMap<>();

  void AggiungiQtaGruppo(String Gruppo, String Moneta, String Qta){
      QtaGruppiCorrente.computeIfAbsent(Gruppo, k -> new TreeMap<>()).merge(Moneta, new BigDecimal(Qta), BigDecimal::add);
  }

  void FotografaQtaGruppi(String Anno){
      if (Anno==null||!GlobaleDivisoPerGruppo) return;
      Map<String, Map<String, BigDecimal>> copia=new TreeMap<>();
      for (Map.Entry<String, Map<String, BigDecimal>> e : QtaGruppiCorrente.entrySet()){
          copia.put(e.getKey(), new TreeMap<>(e.getValue()));
      }
      QtaGruppiXAnno.put(Anno, copia);
  }

  /**
   * Token che le tabelle per token e per gruppo non mostrano: gli SCAM e i token dei contratti su derivati
   * ({@link Derivati#IsTokenContratto}), che sono la fotografia di una posizione a valore zero e non una cripto-attività.
   * Nessun effetto sui totali: il loro costo, corrispettivo e plusvalenza sono sempre zero.
   */
  static boolean NonMostrare(String Moneta) {
      String Simbolo = ContoDerivati.SimboloDaChiave(Moneta);
      return Funzioni.isSCAM(Simbolo) || Derivati.IsTokenContratto(Simbolo);
  }

  void AccumulaRealizzatoGruppo(String Anno, String Gruppo, String Moneta, BigDecimal Vendite, BigDecimal Costi, BigDecimal Plus){
      if (NonMostrare(Moneta)) return;//Come nella tabella per token, i token SCAM non compaiono
      BigDecimal[] r=RealizzatoXGruppo.computeIfAbsent(Anno, k -> new TreeMap<>()).computeIfAbsent(Gruppo, k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
      r[0]=r[0].add(Vendite);
      r[1]=r[1].add(Costi);
      r[2]=r[2].add(Plus);
  }
  
  /**
   * Imposta la mappa dei totali RT per anno.
   *
   * @param PlusXAnno mappa anno → totali RT ({@code BigDecimal[7]}, vedi {@link Calcoli_RT#ChiudiAnno})
   */
  public void Put_PluvalenzeXAnno(Map<String,BigDecimal[]> PlusXAnno){
      PlusvalenzeXAnno=PlusXAnno;
  }

  /**
   * @return la mappa dei totali RT per anno, così come impostata da {@link #Put_PluvalenzeXAnno}
   */
  public Map<String,BigDecimal[]>  Get_TabellaPlusXAnno(){
      return PlusvalenzeXAnno;
  }

  /**
   * Imposta la mappa completa anno/gruppo wallet/moneta con lo stato LIFO RT.
   *
   * @param MappaAnno_MappaGrWallet_MappaMoneta_PlusXMonetaA mappa anno → gruppo wallet → moneta → stato RT
   */
  public void Put_MappaCompleta(Map<String, Map<String, Map<String, PlusXMoneta>>> MappaAnno_MappaGrWallet_MappaMoneta_PlusXMonetaA){
     MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta=MappaAnno_MappaGrWallet_MappaMoneta_PlusXMonetaA;
  }

  /**
   * Costruisce le righe da mostrare nella tabella RT di riepilogo dell'anno indicato: una riga per
   * ogni coppia gruppo wallet/moneta non SCAM che ha avuto movimentazioni nell'anno o ha ancora
   * giacenza diversa da zero, con vendite, costi, plusvalenza realizzata/latente, giacenza,
   * prezzo e un'eventuale colonna di errore (giacenza negativa, token senza prezzo).
   *
   * @param Anno anno di cui costruire la tabella
   * @return lista di righe ({@code Object[13]}: wallet, moneta, tipo, valore vendite, costo vendite, plus realizzata, plus latente, giacenza, prezzo, PMC, errori HTML, address, rete)
   */
  public List<Object[]> RitornaTabellaAnno(String Anno){
      Map<String, Map<String, PlusXMoneta>> MappaGrWallet_MappaMoneta_PlusXMoneta=MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta.get(Anno);
      List<Object[]> Tabella=new ArrayList<>();
      Object rigaTabella[];
      for(String Wallet : MappaGrWallet_MappaMoneta_PlusXMoneta.keySet()){
          Map<String, PlusXMoneta> MappaMoneta_PlusXMoneta=MappaGrWallet_MappaMoneta_PlusXMoneta.get(Wallet);
          for(String Moneta : MappaMoneta_PlusXMoneta.keySet()){
              //Non voglio vedere i token SCAM
              
              if (!NonMostrare(Moneta)){ 
                  //NON voglio vedere i token con giacenza zero e che non hanno avuto movimentazioni nell'anno
                  PlusXMoneta plus=MappaMoneta_PlusXMoneta.get(Moneta);
                  //System.out.println(Moneta+" - "+plus.Mon.Qta+ " - "+plus.Mon.Prezzo);
                  //System.out.println(Moneta+" - "+plus.movimentatoAnno+" - "+plus.Mon.Qta);
                if (plus.movimentatoAnno||!(new BigDecimal(plus.Mon.Qta).compareTo(BigDecimal.ZERO)==0)){ 
                    String Errori="<html>";
                    rigaTabella=new Object[13];
                    rigaTabella[0]=Wallet;
                    rigaTabella[1]=Moneta;
                    rigaTabella[2]=plus.Mon.Tipo;
                    rigaTabella[3]=Double.valueOf(plus.ValVendita);
                    rigaTabella[4]=Double.valueOf(plus.CostoVendite);
                    rigaTabella[5]=Double.valueOf(plus.PlusRealizzata);
                    rigaTabella[6]=Double.valueOf(plus.PlusLatente);
                    if (Funzioni.isNegativo(plus.Mon.Qta))Errori=Errori+"Giacenza Negativa<br>";
                    rigaTabella[7]=new BigDecimal(plus.Mon.Qta).stripTrailingZeros().toPlainString();
                    rigaTabella[8]=new BigDecimal(plus.Mon.Prezzo); 
                    if (plus.Mon.Prezzo.equals("0"))Errori=Errori+"Token senza prezzo";
                    
                    rigaTabella[9]=Double.valueOf(plus.PMC);
                    Errori=Errori+"</html>";
                    rigaTabella[10]=Errori;
                    rigaTabella[11]="";
                    rigaTabella[12]="";
                    if (plus.Mon.MonetaAddress!=null)rigaTabella[11]=plus.Mon.MonetaAddress;
                    if (plus.Mon.Rete!=null)rigaTabella[12]=plus.Mon.Rete;
                    Tabella.add(rigaTabella);                   
                }
              }
          }
      }
      return Tabella;
  }
  
  /** Intestazioni delle righe di {@link #RitornaTabellaGruppiAnno}. */
  public static final String[] COLONNE_GRUPPI = {"Wallet", "<html>Valore Movimenti<br>Rilevanti</html>",
      "<html>Costo Carico<br>Movimenti Rilevanti</html>", "Plusvalenze Realizzate", "Plusvalenze Latenti",
      "Valore Rimanenze", "Errori"};

  /**
   * Somma per gruppo wallet le righe di {@link #RitornaTabellaAnno}: stesse monete (niente SCAM, solo quelle
   * movimentate nell'anno o con giacenza), quindi i totali tornano con la tabella per token.
   * Il valore delle rimanenze e' giacenza per prezzo di ogni moneta.
   *
   * @param Anno anno di cui costruire la tabella
   * @return una riga per gruppo ({@code Object[7]}, colonne {@link #COLONNE_GRUPPI}), nell'ordine dei gruppi
   */
  public List<Object[]> RitornaTabellaGruppiAnno(String Anno){
      if (GlobaleDivisoPerGruppo) return TabellaGruppiDaLiFoGlobale(Anno);
      Map<String, Map<String, PlusXMoneta>> MappaGrWallet_MappaMoneta_PlusXMoneta=MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta.get(Anno);
      List<Object[]> Tabella=new ArrayList<>();
      for(String Wallet : MappaGrWallet_MappaMoneta_PlusXMoneta.keySet()){
          BigDecimal vendite=BigDecimal.ZERO;
          BigDecimal costi=BigDecimal.ZERO;
          BigDecimal realizzata=BigDecimal.ZERO;
          BigDecimal latente=BigDecimal.ZERO;
          BigDecimal rimanenze=BigDecimal.ZERO;
          int negativi=0;
          int senzaPrezzo=0;
          boolean presente=false;
          Map<String, PlusXMoneta> MappaMoneta_PlusXMoneta=MappaGrWallet_MappaMoneta_PlusXMoneta.get(Wallet);
          for(String Moneta : MappaMoneta_PlusXMoneta.keySet()){
              //Il conto derivati non e' una cripto-attivita': le sue righe restano nella tabella per token, fuori dai totali del gruppo
              if (NonMostrare(Moneta)||ContoDerivati.IsChiaveConto(Moneta)) continue;
              PlusXMoneta plus=MappaMoneta_PlusXMoneta.get(Moneta);
              BigDecimal qta=new BigDecimal(plus.Mon.Qta);
              if (!plus.movimentatoAnno&&qta.compareTo(BigDecimal.ZERO)==0) continue;
              presente=true;
              vendite=vendite.add(new BigDecimal(plus.ValVendita));
              costi=costi.add(new BigDecimal(plus.CostoVendite));
              realizzata=realizzata.add(new BigDecimal(plus.PlusRealizzata));
              latente=latente.add(new BigDecimal(plus.PlusLatente));
              //Mon.Prezzo e' il valore dell'intera giacenza (DammiPrezzoTransazione), non il prezzo unitario
              rimanenze=rimanenze.add(new BigDecimal(plus.Mon.Prezzo));
              if (Funzioni.isNegativo(plus.Mon.Qta)) negativi++;
              if (plus.Mon.Prezzo.equals("0")) senzaPrezzo++;
          }
          if (!presente) continue;
          String Errori="<html>";
          if (negativi>0) Errori=Errori+negativi+" token con giacenza negativa<br>";
          if (senzaPrezzo>0) Errori=Errori+senzaPrezzo+" token senza prezzo";
          Errori=Errori+"</html>";
          Tabella.add(new Object[]{Wallet, vendite.doubleValue(), costi.doubleValue(), realizzata.doubleValue(),
              latente.doubleValue(), rimanenze.setScale(2, RoundingMode.HALF_UP).doubleValue(), Errori});
      }
      return Tabella;
  }

  /**
   * La tabella per gruppo wallet quando il LiFo è globale. I totali tornano con la tabella per token:
   * <ul>
   *   <li>valore movimenti, costo di carico e plusvalenza realizzata sono quelli dei movimenti rilevanti di
   *       ogni gruppo (il gruppo del wallet del movimento), a prescindere da quale lotto della pila globale
   *       sia stato consumato;</li>
   *   <li>rimanenze e plusvalenza latente di ogni token sono ripartite in proporzione alla quantità che ogni
   *       gruppo detiene a fine anno (somma dei suoi movimenti), cioè al costo medio della pila globale:
   *       un valore informativo, non un costo di carico proprio del gruppo.</li>
   * </ul>
   */
  private List<Object[]> TabellaGruppiDaLiFoGlobale(String Anno){
      Map<String, Map<String, PlusXMoneta>> mappaAnno=MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta.get(Anno);
      Map<String, PlusXMoneta> globale=mappaAnno==null?null:mappaAnno.get("Globale");
      Map<String, BigDecimal[]> realizzati=RealizzatoXGruppo.getOrDefault(Anno, Map.of());
      Map.Entry<String, Map<String, Map<String, BigDecimal>>> foto=QtaGruppiXAnno.floorEntry(Anno);
      Map<String, Map<String, BigDecimal>> qtaGruppi=foto==null?Map.of():foto.getValue();

      //Per ogni token la somma delle quantità positive dei gruppi: il denominatore della ripartizione
      Map<String, BigDecimal> sommaPositive=new TreeMap<>();
      for (Map<String, BigDecimal> m : qtaGruppi.values()){
          for (Map.Entry<String, BigDecimal> e : m.entrySet()){
              if (e.getValue().signum()>0) sommaPositive.merge(e.getKey(), e.getValue(), BigDecimal::add);
          }
      }
      java.util.Set<String> gruppi=new TreeSet<>(realizzati.keySet());
      for (Map.Entry<String, Map<String, BigDecimal>> g : qtaGruppi.entrySet()){
          for (Map.Entry<String, BigDecimal> e : g.getValue().entrySet()){
              if (e.getValue().signum()!=0&&!NonMostrare(e.getKey())) gruppi.add(g.getKey());
          }
      }
      List<Object[]> Tabella=new ArrayList<>();
      for (String Gruppo : gruppi){
          BigDecimal[] r=realizzati.getOrDefault(Gruppo, new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
          BigDecimal latente=BigDecimal.ZERO;
          BigDecimal rimanenze=BigDecimal.ZERO;
          int negativi=0;
          int senzaPrezzo=0;
          Map<String, BigDecimal> mieQta=qtaGruppi.getOrDefault(Gruppo, Map.of());
          for (Map.Entry<String, BigDecimal> e : mieQta.entrySet()){
              PlusXMoneta plus=globale==null?null:globale.get(e.getKey());
              if (plus==null||NonMostrare(e.getKey())) continue;
              BigDecimal qtaGruppo=e.getValue();
              if (qtaGruppo.signum()<0&&Funzioni.isNegativo(plus.Mon.Qta)) negativi++;
              BigDecimal denominatore=sommaPositive.get(e.getKey());
              if (qtaGruppo.signum()<=0||denominatore==null||new BigDecimal(plus.Mon.Qta).signum()<=0) continue;
              BigDecimal quota=qtaGruppo.divide(denominatore, java.math.MathContext.DECIMAL128);
              BigDecimal valore=new BigDecimal(plus.Mon.Prezzo);
              if (valore.signum()==0) senzaPrezzo++;
              rimanenze=rimanenze.add(valore.multiply(quota));
              latente=latente.add(new BigDecimal(plus.PlusLatente).multiply(quota));
          }
          String Errori="<html>";
          if (negativi>0) Errori=Errori+negativi+" token con giacenza negativa<br>";
          if (senzaPrezzo>0) Errori=Errori+senzaPrezzo+" token senza prezzo";
          Errori=Errori+"</html>";
          Tabella.add(new Object[]{Gruppo, r[0].doubleValue(), r[1].doubleValue(), r[2].doubleValue(),
              latente.setScale(2, RoundingMode.HALF_UP).doubleValue(), rimanenze.setScale(2, RoundingMode.HALF_UP).doubleValue(), Errori});
      }
      return Tabella;
  }

  /**
   * Costruisce le righe di dettaglio LIFO per la coppia gruppo wallet/moneta indicata nell'anno
   * {@code Anno}: simula l'estrazione dell'intera giacenza residua dallo stack LIFO RT (senza
   * modificarlo) e produce una riga per ciascun lotto attraversato, con quantità/costo estratti,
   * prezzo di mercato alla data di riferimento (fine anno, o data odierna per l'anno corrente) e
   * plusvalenza latente progressiva. Usato dalla GUI per il dettaglio del calcolo di un singolo token.
   *
   * @param Anno anno di riferimento
   * @param Wallet gruppo wallet di riferimento
   * @param Moneta simbolo della criptoattività di cui mostrare il dettaglio
   * @return lista di righe ({@code Object[10]}: data, moneta, wallet, qta estratta, costo estratto, prezzo, plus latente lotto, qta progressiva, plus latente progressiva, ID transazione origine); vuota se non c'è stato/giacenza per quella moneta
   */
  public List<Object[]> RitornaTabellaLiFo(String Anno,String Wallet,String Moneta){
        PlusXMoneta PlusXMon=MappaAnno_MappaGrWallet_MappaMoneta_PlusXMoneta.get(Anno).get(Wallet).get(Moneta);
        List<Object[]> Tabella=new ArrayList<>();
        Object rigaTabella[];
        ArrayDeque<String[]> stack;
        if (PlusXMon!=null&&PlusXMon.Stack!=null){
        stack=PlusXMon.Stack.clone();
        BigDecimal qtaRimanente=new BigDecimal(PlusXMon.Mon.Qta).abs();
        BigDecimal costoTransazione=new BigDecimal("0");
        BigDecimal QtaProgressiva=new BigDecimal("0");
        BigDecimal PlusLatenteProgressiva=new BigDecimal("0");
        
        //Prendo la data corretta per i prezzi
        //Che sarà per gli anni precedenti la mezzanotte del 31/12
        //per l'anno attuale le ore 00:00 del giorno corrente
        //Questo perchè non sempre posso avere i prezzi dell'ultimo minuto dai provider
            long d = System.currentTimeMillis();
            //i prezzi attuali saranno quelli di inizio giornata

            String DataAttualeAllOra = FunzioniDate.ConvertiDatadaLong(d) + " 00:00";
            String AnnoAttuale = DataAttualeAllOra.split("-")[0];
            d = FunzioniDate.ConvertiDatainLongMinuto(DataAttualeAllOra);
            if (!AnnoAttuale.equals(Anno)) {
                String Data1 = String.valueOf(Integer.parseInt(Anno) + 1) + "-01-01 00:00";
                d = FunzioniDate.ConvertiDatainLongMinuto(Data1);
            }
            //Anno in corso: la stessa istantanea dei prezzi di adesso del riepilogo (anche se e' passato piu' di un quarto d'ora)
            final PrezziIstantanei.Istantanea IstantaneaLiFo = AnnoAttuale.equals(Anno) ? IstantaneaCorrenteRT : null;
            final long dLiFo = d;

        while (qtaRimanente.compareTo(new BigDecimal ("0"))>0 && !stack.isEmpty()){ //in sostanza fino a che la qta rimanente è maggiore di zero oppure ho finito lo stack
           // System.out.println(Moneta+" - "+stack.size()+" - "+qtaRimanente.compareTo(new BigDecimal ("0")));
            String ultimoRecupero[];
            ultimoRecupero=stack.pop();
            BigDecimal qtaEstratta=new BigDecimal(ultimoRecupero[1]).abs();            
            BigDecimal costoEstratta=new BigDecimal(ultimoRecupero[2]).abs();
            String Data=ultimoRecupero[3];
            String IDIniziale=ultimoRecupero[4];
            
         /*  if (Moneta.equalsIgnoreCase("usdt")){ 
                System.out.println(ultimoRecupero[1]+" - "+ultimoRecupero[2]+" - "+stack.size());
                System.out.println(qtaRimanente);
                }*/
            //System.out.println(qtaEstratta+" - "+costoEstratta);
            if (qtaEstratta.compareTo(qtaRimanente)<=0)//se qta estratta è minore o uguale alla qta rimanente allora
                {
                //imposto il nuovo valore su qtarimanente che è uguale a qtarimanente-qtaestratta
                qtaRimanente=qtaRimanente.subtract(qtaEstratta);
                //System.out.println(qtaRimanente);
                //recupero il valore di quella transazione e la aggiungo al costoTransazione
                costoTransazione=costoTransazione.add(costoEstratta);
                rigaTabella=new Object[10];
                rigaTabella[0]=Data;
                rigaTabella[1]=PlusXMon.Mon.Moneta;
                rigaTabella[2]=Wallet;
                rigaTabella[3]=qtaEstratta.stripTrailingZeros().toPlainString();
                QtaProgressiva=QtaProgressiva.add(qtaEstratta);
                rigaTabella[4]=costoEstratta.setScale(2, RoundingMode.HALF_UP);
                Moneta monCalcoli=PlusXMon.Mon.ClonaMoneta();
                monCalcoli.Qta=qtaEstratta.stripTrailingZeros().toPlainString();
                final Moneta monLotto = monCalcoli;
                String PrezzoEsatto=PrezziIstantanei.Con(IstantaneaLiFo, dLiFo,
                        () -> Prezzi.DammiPrezzoTransazione(monLotto, null, dLiFo, null, true, VarStatiche.DecimaliCalcoli, PlusXMon.Mon.Rete,""));
                rigaTabella[5]=new BigDecimal(PrezzoEsatto).setScale(2, RoundingMode.HALF_UP).toPlainString();
                BigDecimal PlusLatenteEsatta=new BigDecimal(PrezzoEsatto).subtract(costoEstratta);
                rigaTabella[6]=new BigDecimal((String)rigaTabella[5]).subtract(costoEstratta).setScale(2, RoundingMode.HALF_UP).toPlainString();
                PlusLatenteProgressiva=PlusLatenteProgressiva.add(PlusLatenteEsatta);
                rigaTabella[7]=QtaProgressiva.stripTrailingZeros().toPlainString();
                rigaTabella[8]=PlusLatenteProgressiva.stripTrailingZeros().setScale(2, RoundingMode.HALF_UP).toPlainString();
                rigaTabella[9]=IDIniziale;
                Tabella.add(rigaTabella);
                
            }else{
                //in quersto caso dove la qta estratta dallo stack è maggiore di quella richiesta devo fare dei calcoli ovvero
                //recuperare il prezzo della sola qta richiesta e aggiungerla al costo di transazione totale
                //recuperare il prezzo della qta rimanente e la qta rimanente e riaggiungerla allo stack
                //non ho più qta rimanente
                String qtaRimanenteStack=qtaEstratta.subtract(qtaRimanente).toPlainString();
                //System.out.println(qtaRimanenteStack);
               // System.out.println(qtaEstratta+" - "+qtaRimanente+"- "+qtaRimanenteStack);
                String valoreRimanenteSatck=costoEstratta.divide(qtaEstratta,VarStatiche.DecimaliCalcoli+10,RoundingMode.HALF_UP).multiply(new BigDecimal(qtaRimanenteStack)).setScale(VarStatiche.DecimaliCalcoli,RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
                String valori[]=new String[]{Moneta,qtaRimanenteStack,valoreRimanenteSatck,IDIniziale};
                stack.push(valori);
                costoTransazione=costoTransazione.add(costoEstratta.subtract(new BigDecimal(valoreRimanenteSatck)));
                qtaRimanente=new BigDecimal("0");//non ho più qta rimanente
                rigaTabella=new Object[10];
                rigaTabella[0]=Data;
                rigaTabella[1]=PlusXMon.Mon.Moneta;
                rigaTabella[2]=Wallet;
                rigaTabella[3]=qtaEstratta.stripTrailingZeros().toPlainString();
                QtaProgressiva=QtaProgressiva.add(qtaEstratta);
                rigaTabella[4]=costoEstratta.subtract(new BigDecimal(valoreRimanenteSatck)).setScale(2, RoundingMode.HALF_UP);
                Moneta monCalcoli=PlusXMon.Mon.ClonaMoneta();
                monCalcoli.Qta=qtaEstratta.stripTrailingZeros().toPlainString();
                //System.out.println(DecimaliCalcoli);
                final Moneta monLotto = monCalcoli;
                String PrezzoEsatto=PrezziIstantanei.Con(IstantaneaLiFo, dLiFo,
                        () -> Prezzi.DammiPrezzoTransazione(monLotto, null, dLiFo, null, true, VarStatiche.DecimaliCalcoli, PlusXMon.Mon.Rete,""));
                rigaTabella[5]=new BigDecimal(PrezzoEsatto).setScale(2, RoundingMode.HALF_UP).toPlainString();
                BigDecimal PlusLatenteEsatta=new BigDecimal(PrezzoEsatto).subtract(costoEstratta);
                rigaTabella[6]=new BigDecimal((String)rigaTabella[5]).subtract(costoEstratta).setScale(2, RoundingMode.HALF_UP).toPlainString();
                PlusLatenteProgressiva=PlusLatenteProgressiva.add(PlusLatenteEsatta);
                rigaTabella[7]=QtaProgressiva.stripTrailingZeros().toPlainString();
                rigaTabella[8]=PlusLatenteProgressiva.stripTrailingZeros().setScale(2, RoundingMode.HALF_UP).toPlainString();
                rigaTabella[9]=IDIniziale;
                Tabella.add(rigaTabella);
            }
            
        }
        }
        //pop -> toglie dello stack l'ultimo e recupera il dato
        //peek - > recupera solo il dato

    
    //ritorno=costoTransazione.setScale(2, RoundingMode.HALF_UP).toPlainString();

      return Tabella;
  }
  
  
  
 }
  
      public static class PlusXMoneta {

          //String Anno;
          //String Wallet;
          boolean movimentatoAnno=false;
          String ValVendita="0.00";
          String CostoVendite="0.00";
          String PlusRealizzata="0.00";
          String PlusLatente="0.00";
          String PMC="0.00";
         // String Errori;
          Moneta Mon;
          ArrayDeque<String[]> Stack;
          
          
          /**
           * Sostituisce lo stack LIFO RT di questa moneta.
           * @param PMStack nuovo stack (lotti moneta/quantità/costo/data/ID)
           */
          public void Put_CryptoStack(ArrayDeque<String[]> PMStack)
          {
            Stack=PMStack;
          }
          /** @return lo stack LIFO RT di questa moneta, o {@code null} se non ancora movimentata */
          public ArrayDeque<String[]> Get_CryptoStack()
          {
            return Stack;
          }
        /*  public void Put_Anno(String PMAnno)
          {
            Anno=PMAnno;
          }  */
         /* public void Put_Wallet(String PMWallet)
          {
            Wallet=PMWallet;
          } */
          
          
          /**
           * Imposta il valore complessivo delle vendite dell'anno per questa moneta.
           * @param PMValVendite valore delle vendite, come stringa decimale
           */
          public void Put_ValVendite(String PMValVendite)
          {
            ValVendita=PMValVendite;
          }
          /** @return il valore complessivo delle vendite dell'anno per questa moneta */
          public BigDecimal Get_ValVendite()
          {
            return new BigDecimal(ValVendita);
          }
          /**
           * Imposta il costo di carico complessivo delle vendite dell'anno per questa moneta.
           * @param Put_ValCosto costo di carico, come stringa decimale
           */
          public void Put_ValCosto(String Put_ValCosto)
          {
            CostoVendite=Put_ValCosto;
          }
          /** @return il costo di carico complessivo delle vendite dell'anno per questa moneta */
          public BigDecimal Get_ValCosto()
          {
            return new BigDecimal(CostoVendite);
          }
          /**
           * Imposta la plusvalenza realizzata dell'anno per questa moneta.
           * @param PMPlusRealizzata plusvalenza realizzata, come stringa decimale
           */
          public void Put_PlusRealizzata(String PMPlusRealizzata)
          {
            PlusRealizzata=PMPlusRealizzata;
          }
          /** @return la plusvalenza realizzata dell'anno per questa moneta */
          public BigDecimal Get_PlusRealizzata()
          {
            return new BigDecimal(PlusRealizzata);
          }
          /**
           * Imposta la plusvalenza latente (non realizzata) di fine anno per questa moneta, calcolata da {@link Calcoli_RT#ChiudiAnno}.
           * @param PMPlusLatente plusvalenza latente, come stringa decimale
           */
          public void Put_PlusLatente(String PMPlusLatente)
          {
            PlusLatente=PMPlusLatente;
          }
          /**
           * Imposta il prezzo medio di carico (PMC) di fine anno per questa moneta.
           * @param PMCx prezzo medio di carico, come stringa decimale
           */
          public void Put_PMC(String PMCx)
          {
            PMC=PMCx;
          }
          /**
           * Imposta la giacenza sull'oggetto {@link Moneta} sottostante.
           * @param PMGiacenza quantità in giacenza, come stringa decimale
           */
          public void Put_Giacenza(String PMGiacenza)
          {
            Mon.Qta=PMGiacenza;
          }
          /** @return la giacenza corrente di questa moneta */
          public BigDecimal Get_Giacenza()
          {
            return new BigDecimal(Mon.Qta);
          }
        /*  public void Put_Errori(String PMErrori)
          {
            Errori=PMErrori;
          } */
          /**
           * Imposta l'oggetto {@link Moneta} sottostante, sostituendo simbolo/tipo/giacenza/prezzo/rete in blocco.
           * @param monet moneta da associare
           */
          public void CompilaCampiDaMoneta(Moneta monet){
              Mon=monet;
          }
          /** @return l'oggetto {@link Moneta} sottostante (simbolo, tipo, giacenza, prezzo, rete) */
          public Moneta Get_Moneta(){
              return Mon;
          }
      }     
      
      
      
      
}
