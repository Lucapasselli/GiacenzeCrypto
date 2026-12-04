/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Importazioni.ColonneTabella;
import static com.giacenzecrypto.giacenze_crypto.Importazioni.RiempiVuotiArray;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 *
 * @author lucap
 */
public class MovimentiCrypto {
    
    /*
    

    
    -SCAMBIO CRYPTO-CRYPTO -> SC -> SCAMBIO CRYPTO
    -DUST-CONVERSION -> SC -> SCAMBIO CRYPTO
    -SCAMBIO CRYPTO -> SC -> SCAMBIO CRYPTO
    
    -STAKING REWARDS -> RW -> STAKING REWARD
    -STAKING REWARD -> RW -> STAKING REWARD
    -EARN -> RW -> EARN
    -CASHBACK -> RW -> CASHBACK
    -REWARD -> RW -> REWARD
    -ALTRE-REWARD -> RW -> REWARD
    -AIRDROP -> RW -> AIRDROP  
        
    -ACQUISTO CRYPTO -> AC -> ACQUISTO CRYPTO
    -VENDITA CRYPTO -> VC -> VENDITA CRYPTO
    
    -TRASFERIMENTO-CRYPTO-INTERNO -> TI -> TRASFERIMENTO INTERNO
    -TRASFERIMENTO INTERNO -> TI -> TRASFERIMENTO INTERNO
    
    TRASFERIMENTO-CRYPTO -> DC o PC a seconda se sono movimenti in uscita o entrata (Quinfi DEPOSITO CRYPTO o PRELIEVO CRYPTO)
    
    NON CONSIDERARE
    IGNORA
    
    DEPOSITO FIAT -> DF -> DEPOSITO FIAT
    PRELIEVO FIAT -> PF -> PRELIEVO FIAT
    
    -COMMISSIONI -> CM -> COMMISSIONI

    */
    

    //Pagamento con carta saldato in cripto: un cashout (la famiglia PCO fa realizzare plusvalenza) con un nome suo.
    //Non e' nella mappa qui sotto di proposito: non e' un tipo che una configurazione CSV possa scrivere (TIPI_INTERNI, schema),
    //lo assegnano gli importatori della carta (ether.fi, OKX X Layer) e la classificazione manuale dei prelievi.
    static final String CAMPO5_SPESA_CON_CARTA = "SPESA CON CARTA";
    static final String CAMPO18_SPESA_CON_CARTA = "PCO - SPESA CON CARTA";

    /** Marca un prelievo gia' costruito (di solito un {@code CASHOUT O SIMILARE}) come spesa con carta: cambia solo campo 5 e 18, il calcolo e' quello del cashout. */
    static void MarcaSpesaConCarta(String[] rt) {
        rt[5] = CAMPO5_SPESA_CON_CARTA;
        rt[18] = CAMPO18_SPESA_CON_CARTA;
    }

    /** La descrizione (campo 5) delle commissioni: la stessa che la mappa delle tipologie dà a "COMMISSIONE" e "COMMISSIONI". */
    public static final String CAMPO5_COMMISSIONI = "COMMISSIONI";
    /** La forma al singolare, scritta dagli import prima del 16/03/2026 e dalla classificazione fino al 29/11/2026: si migra al caricamento. */
    static final String CAMPO5_COMMISSIONE_PRECEDENTE = "COMMISSIONE";

    /** @return {@code true} se il campo 5 descrive una commissione, al singolare (righe precedenti) o al plurale */
    public static boolean IsCampo5Commissione(String campo5) {
        if (campo5 == null) return false;
        String c = campo5.trim();
        return CAMPO5_COMMISSIONI.equalsIgnoreCase(c) || CAMPO5_COMMISSIONE_PRECEDENTE.equalsIgnoreCase(c);
    }

    /**
     * Porta a "COMMISSIONI" il campo 5 scritto "COMMISSIONE". Solo descrizione: il motore riconosce le commissioni dalla categoria e
     * da {@code contains("COMMISSION")}, le chiavi di deduplica non usano il campo 5.
     *
     * @return {@code true} se ha cambiato qualcosa
     */
    public static boolean NormalizzaCampo5Commissione(String[] v) {
        if (v == null || v.length <= 5 || !CAMPO5_COMMISSIONE_PRECEDENTE.equals(v[5])) return false;
        v[5] = CAMPO5_COMMISSIONI;
        return true;
    }

    /**
     * Il campo 5 come lo scriverebbe la versione attuale (commissioni al plurale, giroconti del margine dei derivati con il loro nome),
     * senza toccare la riga: per confrontare una riga dello storico con quella di adesso senza vedere come modifica una migrazione.
     */
    public static String Campo5Attuale(String[] v) {
        if (v == null || v.length <= 5) return "";
        String[] c = v.clone();
        NormalizzaCampo5Commissione(c);
        Derivati.NormalizzaCampo5Margine(c);
        return c[5] == null ? "" : c[5];
    }

    /**
     * Toglie gli spazi all'inizio e alla fine dei nomi delle due monete (campi 8 e 11). Il nome è la chiave della pila LIFO e delle
     * sue copie (Giacenze a data, quadri, giacenze negative): {@code " (0x…)"} e {@code "(0x…)"} erano due token diversi. Lo spazio
     * iniziale lo scriveva l'import DeFi per gli NFT senza simbolo ({@code TransazioneDefi.ValoriToken.RitornaIDToken}), mentre la
     * modifica manuale toglie gli spazi: una riga modificata a mano finiva su un'altra pila (LiFo mancante e giacenze negative).
     *
     * @return {@code true} se ha cambiato qualcosa
     */
    public static boolean NormalizzaNomiMonete(String[] v) {
        if (v == null || v.length <= 11) return false;
        boolean cambiato = false;
        if (v[8] != null && !v[8].equals(v[8].trim())) {
            v[8] = v[8].trim();
            cambiato = true;
        }
        if (v[11] != null && !v[11].equals(v[11].trim())) {
            v[11] = v[11].trim();
            cambiato = true;
        }
        return cambiato;
    }

    /**
     * {@link #NormalizzaNomiMonete} su tutti i movimenti: prima di ogni ricalcolo, per le righe arrivate da un percorso che non passa
     * dal caricamento né da {@link Importazioni#InserisciMovimentosuMappaCryptoWallet} (ripristini, righe generate).
     *
     * @return quanti movimenti ha cambiato
     */
    public static int NormalizzaNomiMonete(Iterable<String[]> movimenti) {
        int n = 0;
        if (movimenti == null) return 0;
        for (String[] v : movimenti) {
            if (NormalizzaNomiMonete(v)) n++;
        }
        return n;
    }

    /** Il nome della moneta del campo indicato (8 o 11) come lo scriverebbe la versione attuale, senza toccare la riga. */
    public static String NomeMonetaAttuale(String[] v, int campo) {
        if (v == null || v.length <= campo || v[campo] == null) return "";
        return v[campo].trim();
    }

    //Questa mappa contiene gli abbinamenti che servono per assegnare correttamente tipo e nome della transazioni
static final Map<String, String[]> TipologieMovimento = Collections.unmodifiableMap(creaMappaTipologie());

private static Map<String, String[]> creaMappaTipologie() {
    Map<String, String[]> m = new TreeMap<>();
   // m.put("DEPOSITO FIAT",        new String[]{"DF", "DEPOSITO FIAT",""});//Li faccio decidere al programma
   // m.put("PRELIEVO FIAT",        new String[]{"PF", "PRELIEVO FIAT",""});//Li faccio decidere al programma
    
    m.put("COMMISSIONI",        new String[]{"CM", "COMMISSIONI",""});
    m.put("COMMISSIONE",        new String[]{"CM", "COMMISSIONI",""});
    
    m.put("AIRDROP",        new String[]{"RW", "AIRDROP",""});
    m.put("ALTRE-REWARD",   new String[]{"RW", "REWARD",""});
    m.put("REWARD",  new String[]{"RW", "REWARD",""});
    m.put("CASHBACK",       new String[]{"RW", "CASHBACK",""});
    m.put("EARN",           new String[]{"RW", "EARN",""});
    m.put("STAKING REWARD",   new String[]{"RW", "STAKING REWARD",""});
    m.put("STAKING REWARDS",  new String[]{"RW", "STAKING REWARD",""});
    
   // m.put("SCAMBIO CRYPTO",       new String[]{"SC", "SCAMBIO CRYPTO",""});//Li faccio decidere al programma
   // m.put("SCAMBIO CRYPTO-CRYPTO",           new String[]{"SC", "SCAMBIO CRYPTO",""});//Li faccio decidere al programma
   // m.put("DUST-CONVERSION",           new String[]{"SC", "SCAMBIO CRYPTO",""});//Li faccio decidere al programma
    
   // m.put("ACQUISTO CRYPTO",           new String[]{"AC", "ACQUISTO CRYPTO",""});//Li faccio decidere al programma
   // m.put("VENDITA CRYPTO",           new String[]{"VC", "VENDITA CRYPTO",""});//Li faccio decidere al programma
    
    m.put("TRASFERIMENTO INTERNO",           new String[]{"TI", "TRASFERIMENTO INTERNO",""});
    m.put("TRASFERIMENTO-CRYPTO-INTERNO",           new String[]{"TI", "TRASFERIMENTO INTERNO",""});
    m.put("TRANSAZIONE TECNICA INTERNA",           new String[]{"TI", "TRASFERIMENTO INTERNO",""});
    
    m.put("CASHOUT O SIMILARE",           new String[]{"PC", "CASHOUT O SIMILARE","PCO - CASHOUT O SIMILARE"});
    m.put("RETTIFICA GIACENZA",           new String[]{"PC", "RETTIFICA GIACENZA","PWN - RETTIFICA GIACENZA"});
    
    m.put("DEPOSITO A COSTO 0",           new String[]{"DC", "DEPOSITO A COSTO 0","DCZ - DEPOSITO A COSTO 0"});   

    return m;
}

    
    /**
     * Indici che un ciclo di ricopia campo-per-campo su un movimento ricostruito da
     * {@link #creaMovimento} non deve toccare — <b>blocklist</b>, non whitelist: ogni indice che non
     * compare qui viene copiato verbatim dal movimento vecchio a quello nuovo, incluso un campo di
     * provenienza aggiunto in futuro alla riga (attualmente 45 colonne,
     * {@code Importazioni.ColonneTabella}) senza bisogno di ricordarsi di aggiungerlo a un elenco. È
     * la lacuna che ha causato il bug M10 di {@code nocommit/Documentazione/Analisi_Bug_Criticita.md}:
     * {@code GUI_ModificaMovimento} ricopiava solo 5 campi scelti a mano invece di ragionare
     * "tutto tranne...", perdendo in silenzio il documento di origine.
     *
     * <p>Sta qui, accanto a {@code creaMovimento}, perché è di {@code creaMovimento} che descrive il
     * contratto, ed è condivisa da {@code Principale_TraslaOrario} e {@code GUI_ModificaMovimento}:
     * due copie della stessa lista tornerebbero a divergere, che è il modo in cui M10 è nato.</p>
     *
     * <p><b>Il campo 42 (lignaggio dello storico modifiche) non va aggiunto qui</b>, ed è l'unico caso
     * in cui l'assenza da questa lista è una scelta esplicita invece che il comportamento
     * predefinito: è proprio questa copia automatica a trasportare la catena delle versioni dal
     * movimento vecchio a quello nuovo quando una modifica ne ricalcola l'ID. Vedi
     * {@link MovimentiStorico#CAMPO_LIGNAGGIO}.</p>
     *
     * <p>Un campo va aggiunto qui, e non lasciato alla copia automatica, solo se cade in una di queste
     * categorie — altrimenti la copia verbatim è quella giusta:</p>
     * <ul>
     *   <li><b>popolato da {@link #creaMovimento} a partire dai parametri che riceve</b> (wallet,
     *       monete, ID, prezzo, timestamp, nota, hash, rete...): 0,1,3,4,5,6,8,9,10,11,12,13,15,18,21,
     *       22,24,25,26,27,28,29,32,34,40. Attenzione: questi campi <b>non</b> sono "già a posto" in
     *       senso assoluto — il valore che assumono dipende da cosa il chiamante passa a
     *       {@code creaMovimento} (in Trasla Orario i valori vecchi invariati, in Modifica Movimento
     *       quelli nuovi scritti dall'utente). Il contratto è "li decide il chiamante tramite i
     *       parametri, non sovrascriverli qui";</li>
     *   <li><b>calcolato dal motore delle plusvalenze</b>: 16/17 (costo di carico), 19/33
     *       (plusvalenza), 38 (flag di anomalia), 31 (data/ora fine trasferimento) — vanno lasciati
     *       vuoti e rigenerati dal ricalcolo, mai riportati con lo stato vecchio;</li>
     *   <li><b>35</b>, backup temporaneo del prezzo usato dalla classificazione manuale;</li>
     *   <li><b>20</b>, movimenti associati: dopo {@code RimuoviMovimentazioneXID} è sempre vuoto,
     *       elencato qui per esplicitare l'invariante.</li>
     * </ul>
     */
    public static final Set<Integer> CampiNonCopiabiliVerbatim = Set.of(
            0, 1, 3, 4, 5, 6, 8, 9, 10, 11, 12, 13, 15, 18, 21, 22, 24, 25, 26, 27, 28, 29, 32, 34, 40,
            16, 17, 19, 31, 33, 38,
            46,
            35,
            20
    );

    public static String[] creaMovimento(
            Moneta MonetaOUT, Moneta MonetaIN,
            String Wallet, String Wallet2,
            long Timestamp,
            String Prezzo, String FontePrezzo,
            int numMovimento, int numMovimento2,
            String IDMovimento,//Fornisco un ID movimento in formato giacenze crypto da rispettare
            String Nota,
            String CarattereMovAutomatico, //Valorizzare ad A o a M
            String IDTransHash, //hash transazione
            String TipoTr,
            String IdentificazioneID    //E' il secondo campo dell'ID se null viene valorizzato con il nome del wallet altrimenti con quello passato in questo campo
    ) {
        //========== SISTEMO I NOMI IN MODO CHE SIANO SAFE ===========
        Wallet=normalizzaNome(Wallet);
        Wallet2=normalizzaNome(Wallet2);
        Nota=normalizzaNome(Nota);
        IDTransHash=normalizzaNome(IDTransHash);
        IdentificazioneID=normalizzaNome(IdentificazioneID);
        
        //========== GESTISCO LE DATE ===========
        if (IDMovimento != null) {
            //Se mi forniscono l'id del movimento il timestamp lo prendo da li per coerenza
            String d = IDMovimento.split("_")[0];
            Timestamp = FunzioniDate.ConvertiDataIDinLong(d);
        }
        String data = FunzioniDate.ConvertiDatadaLongAlSecondo(Timestamp);
        String DataID = data.replaceAll(" |-|:", "");
        String dataa = data.trim().substring(0, data.length() - 3);

        //========== GESTISCO LE MONETE SCAMBIATE ===========   
        Moneta Mon[] = new Moneta[]{MonetaOUT, MonetaIN};
        String MOut = "";
        String TOut = "";
        String QOut = "";
        String AddressOut = "";
        String NomeEstesoOut = "";
        String MIn = "";
        String TIn = "";
        String QIn = "";
        String AddressIn = "";
        String NomeEstesoIn= "";
        String Rete = "";
        String RT2[] = new String[ColonneTabella];

        for (Moneta MON : Mon) {
            //La moneta deve :
            //1 - Esistere
            //2 - La sua qta deve essere un numero
            //3 - La sua qta deve essere diversa da 0
            if (MON != null &&
                Funzioni.isNumeric(MON.Qta, false)&&
                new BigDecimal(MON.Qta).abs().compareTo(BigDecimal.ZERO)!=0) {
                //Correzione M7: la direzione si ricava dal SEGNO della quantità, non dalla presenza di un
                //trattino nella stringa. Con il vecchio test testuale una quantità positiva in notazione
                //scientifica con esponente negativo (es. "2.5E-9", tipica dei token con molti decimali)
                //veniva scambiata per una quantità in uscita. Il segno è sicuro da leggere qui perché le
                //due condizioni sopra hanno già verificato che la quantità sia numerica e non nulla.
                if (new BigDecimal(MON.Qta).signum() < 0) {
                    if (!MOut.isBlank()){
                        LoggerGC.ScriviErrore("Movimento incoerente, ci sono due monete in uscita : "+MOut+" e "+MON.Moneta+ " data movimento : "+data);
                        return null;
                    }
                        MOut = normalizzaMoneta(MON.Moneta);
                        TOut = MON.Tipo;
                        QOut = MON.Qta;
                        Rete = MON.Rete;
                        AddressOut = MON.MonetaAddress;
                        NomeEstesoOut = normalizzaMoneta(MON.GetNomeEsteso());
                } else {
                    if (!MIn.isBlank()){
                        LoggerGC.ScriviErrore("Movimento incoerente, ci sono due monete in ingresso : "+MIn+" e "+MON.Moneta+ " data movimento : "+data);
                        return null;
                    }
                        MIn = normalizzaMoneta(MON.Moneta);
                        TIn = MON.Tipo;
                        QIn = MON.Qta;
                        Rete = MON.Rete;
                        AddressIn = MON.MonetaAddress;
                        NomeEstesoIn = normalizzaMoneta(MON.GetNomeEsteso());
                }
            
            }
        }
        //Se nessuna moneta è valida termino la richiesta e ritorno null.
        if (MOut.isBlank()&&MIn.isBlank())
        {
            //LoggerGC.logInfo("Nessuna moneta è valida nella riga, probabilmente per qta=0");
            System.out.println("Nessuna moneta è valida nella riga, probabilmente per qta=0, Data del movimento : "+FunzioniDate.ConvertiDatadaLongAlSecondo(Timestamp));
            return null;
        }
        //========== GESTISCO IL CARATTERE CHE IDENTIFICA SE IL MOVIMENTO E' DERIVANTE DA CSV/DEFI O MANUALE ===========
        if (CarattereMovAutomatico==null && 
                (!Arrays.asList("M", "A", "AU").contains(CarattereMovAutomatico))
                )
        {
            CarattereMovAutomatico="M";
        }
        
        //Se IDTrans è null la valorizzo a blanc
        if (IDTransHash == null) {
            IDTransHash = "";
        }

        
        
        //========== GESTISCO IL PREZZO DELLA TRANSAZIONE ===========
        Moneta MPR = DammiMonetaPrioritaria(Mon[0], Mon[1], Timestamp);
        //Se passo il prezzo della transazione uso quello
        
        //=== 1 - Controllo se passo il prezzo della transazione ===
        if (Prezzo != null && PrezzoPrezzato(Prezzo)) {
            Prezzo = new BigDecimal(Prezzo).abs().setScale(2, RoundingMode.HALF_UP).toPlainString();//Questo impedisce che il prezzo sia negativo
            if (FontePrezzo == null) {   
                FontePrezzo = "Personalizzato";
            }
            RT2[40] = "|||" + FontePrezzo;
            RT2[32] = "SI";
        } //Se non passo il prezzo ma lo trovo nelle monete l'infoprezzo
        
        //=== 2 - Controllo se la moneta ha un infoprezzo associato e in tal caso prendo il prezzo da quello ===        
        else if (MPR!=null&&MPR.InfoPrezzo != null && MPR.InfoPrezzo.Qta != null && MPR.InfoPrezzo.prezzoUnitario != null) {
            Prezzi.InfoPrezzo IP = MPR.InfoPrezzo;
                //E' importante sempre fare il calcolo del prezzo e non prendere quello salvato in prezzoqta perchè potrebbe non essere giusto
                //se arriva da molteplici scambi ad esempio nella classe TransazioneDefi
                Prezzo = MPR.GetQtaBD().multiply(IP.prezzoUnitario).setScale(2, RoundingMode.HALF_UP).abs().toPlainString();
                RT2[40] = IP.Ritorna40();
                RT2[32] = "SI";
               // System.out.println("Prezzi presi dall'info prezzo singolo token");
        } //se la moneta non ha infoprezzo ma ha prezzo prendo quello
        
        //=== 3 - Controllo se trovo il prezzo sulla moneta ===
        else if (MPR!=null&&MPR.Prezzo != null && PrezzoPrezzato(MPR.Prezzo)) {
            Prezzo = new BigDecimal(MPR.Prezzo).abs().setScale(2, RoundingMode.HALF_UP).toPlainString();//Questo impedisce che il prezzo sia negativo
            if (FontePrezzo == null) {
                if (MPR.InfoPrezzo!=null&&MPR.InfoPrezzo.Fonte!=null&&!MPR.InfoPrezzo.Fonte.isBlank())
                {
                    FontePrezzo=MPR.InfoPrezzo.Fonte;
                }
                else 
                {
                    FontePrezzo = "Personalizzato";
                }
            }
            RT2[32] = "SI";
            RT2[40] = "|||" + FontePrezzo;

            
            //System.out.println("Prezzi presi dal prezzo singolo token");
        } //se non lo trovo neanche la allora lo calcolo
        
        //=== 3 - Non trovo nessun prezzo, lo calcolo ===
        else {
            Prezzi.InfoPrezzo IP = Prezzi.DammiPrezzoInfoTransazione(Mon[0], Mon[1], Timestamp, Rete, Wallet);
            if (IP != null) {
                Prezzo = IP.prezzoQta.setScale(2, RoundingMode.HALF_UP).abs().toPlainString();
                RT2[40] = IP.Ritorna40();
                RT2[32] = "SI";
            } else {
                Prezzo = "0.00";
                RT2[32] = "NO";
            }
        }
        
        
        //========== GESTISCO IL TIPO DELLA TRANSAZIONE ===========  
        if (TipoTr == null)TipoTr="";
        //Tipologie[] ->   0-codiceTipo(nell'id),  1-Descrizione Tipo(posizione5),  2-Sottotipo(posizione18)
        String Tipologie[]=TipologieMovimento.get(TipoTr);
        if (Tipologie == null) {
                Tipologie=new String[3];
                Tipologie[0] = Importazioni.RitornaTipologiaTransazione(TOut, TIn, 0);
                Tipologie[1] = Importazioni.RitornaTipologiaTransazione(TOut, TIn, 1);
                Tipologie[2] = "";
            }
        else{
            //Nel caso in cui recupero correttamente il movimento se è un movimento RW di uscita devo inserire rimborso davanti alla descrizione
            if (Tipologie[0].equals("RW")&&MIn.isBlank()){
                //Questa istruzione serve per modificare una copia dell'array estratto e non quello originale
                Tipologie = java.util.Arrays.copyOf(Tipologie, Tipologie.length);
                Tipologie[1]="RIMBORSO "+Tipologie[1];
                //In caso di Rimborso devo anche azzerare il prezzo
                Prezzo="0.00";
            }
            //Nel caso in cui recupero correttamente il movimento se è un movimento CM (Commissione) di ingresso devo inserirlo come cashback
            else if (Tipologie[0].equals("CM")&&MOut.isBlank()){
                //Questa istruzione serve per modificare una copia dell'array estratto e non quello originale
                Tipologie = java.util.Arrays.copyOf(Tipologie, Tipologie.length);
                Tipologie[1]="CASHBACK";
                Tipologie[0]="RW";
            }

        }
        
        
        //========== GESTISCO L'ID ELLA TRANSAZIONE =========== 
        
        if(IdentificazioneID.isBlank())IdentificazioneID=Wallet;//Non serve il test del null perchè il campo è già normalizzato
        
        //caso commissioni
        if (Tipologie[0].equals("CM")&&MIn.isBlank()){
                //Questa istruzione serve per modificare una copia dell'array estratto e non quello originale
                IdentificazioneID=IdentificazioneID+"C";
            }
        
        //Adesso controllo se è un movimento Interno se così fosse devo fare in modo che i prelievi siano sempre prima dei depositi
        //Questo perchè sono 2 movimenti contemporanei tolgo da una parte e metto dall'altra.
        //Per far questo sui depositi inserisco una A dopo il nome del Wallet. quindi dopo trunk 1
     /*   if (Tipologie[0].equals("TI")&&MOut.isBlank()){
                //Questa istruzione serve per modificare una copia dell'array estratto e non quello originale
               // IdentificazioneID=IdentificazioneID+"A";
            }*/
        
        //===== parte sicuramente da fare in futuro =====
        //Questo fa si che il numero sia formato da almeno 2 caratteri in modo che possa giorstrare la numerazione fino a 99 movimenti nello stesso secondo
        String nm1=String.format("%03d", numMovimento);
        String nm2=String.format("%03d", numMovimento2);

        //A parità di secondo e di wallet l'ordinamento di MappaCryptoWallet (TreeMap sull'ID, case-insensitive)
        //cade sul codice categoria in coda all'ID, e "AC" < "DF": un deposito fiat e l'acquisto fatto con quel
        //denaro nello stesso istante (tipico degli acquisti Nexo) entravano invertiti, con una giacenza fiat
        //momentaneamente negativa. Portando nm1 a "000" per il solo deposito fiat "puro" (nessuna moneta in
        //uscita) il deposito torna a precedere ogni altro movimento dello stesso secondo. Non tocca la deduplica
        //del re-import (F_buildKeyMovimento usa solo la parte data dell'ID) né i ricalcoli (nm1 non è mai letto),
        //e l'univocità resta garantita da getIDUnivoco, che incrementa nm2.
        if (Tipologie[0].equals("DF") && MOut.isBlank()) {
            nm1 = "000";
        }

        RT2[0] = DataID + "_" + IdentificazioneID + "_" + nm1 + "_" + nm2 + "_" + Tipologie[0];
        if (IDMovimento != null) {
            //Nel caso in cui prendo l'id passato recupero però sempre il codice tipologia reale
            String IDMovimentoS[]=IDMovimento.split("_");
            if (IDMovimentoS.length==5){
                RT2[0] = IDMovimentoS[0]+"_"+IDMovimentoS[1]+"_"+IDMovimentoS[2]+"_"+IDMovimentoS[3]+"_"+Tipologie[0];
            }
        }

        //========== CREO IL MOVIMENTO ===========
        RT2[1] = dataa;
        RT2[3] = Wallet;
        RT2[4] = Wallet2;
        RT2[5] = Tipologie[1];
        
        String Out=MOut;
        if (!NomeEstesoOut.isBlank())Out=NomeEstesoOut;
        String In = MIn;
        if (!NomeEstesoIn.isBlank())In=NomeEstesoIn;
        RT2[6] = (Out + " -> " + In).trim();
        
        RT2[8] = MOut;
        RT2[9] = TOut;
        RT2[10] = QOut;
        RT2[11] = MIn;
        RT2[12] = TIn;
        RT2[13] = QIn;
        RT2[15] = Prezzo;
        RT2[18] = Tipologie[2];
        RT2[21] = Nota;
        RT2[22] = CarattereMovAutomatico;
        RT2[24] = IDTransHash;
        RT2[25] = NomeEstesoOut;
        RT2[26] = AddressOut;//Address moneta Out
        RT2[27] = NomeEstesoIn;
        RT2[28] = AddressIn;//Address Moneta In
        RT2[29] = String.valueOf(Timestamp);
        RT2[34] = Rete;
        RiempiVuotiArray(RT2);
        return RT2;
    }
    
    
    
static String normalizzaNome(String nome) {
    if (nome == null) return "";
    return nome.trim()
               .replaceAll("[;,_]", "")
               .replaceAll("\\s+", " ")  // Opzionale: normalizza spazi multipli
               //Un "~" iniziale e' il marcatore di OrdineTrasferimenti sul segmento 1 dell'ID: un nome non puo' iniziare cosi'
               .replaceAll("^~+", "")
               ;
}
static String normalizzaMoneta(String nome) {
    if (nome == null) return "";
    return nome.trim()
               .replaceAll("[;,]", "")
               .replaceAll("\\s+", " ")  // Opzionale: normalizza spazi multipli
               ;
}    

//Controlla se il prezzo inserito è prezzato o meno, in sostanza se il prezzo non è un numero mette false
//se il prezzo è un numero pari a 0 ma non è espressamente 0.00 metto false
//altrimenti metto true
static boolean PrezzoPrezzato(String Prezzo) {
    if (!Funzioni.isNumeric(Prezzo, false))return false;
    else if (new BigDecimal(Prezzo).compareTo(BigDecimal.ZERO)==0 && !Prezzo.equals("0.00")){
        return false;
    }
    return true;
}    

    /**
     * La gamba il cui prezzo, già noto, fa il valore del movimento. Stessa regola di
     * {@link Prezzi#DammiPrezzoInfoTransazione} (circolare 30/E, valore della cripto-attività ricevuta),
     * nello stesso ordine di {@link Prezzi#OrdineGambe}:
     * <ol>
     *   <li>la gamba FIAT, anche senza prezzo (lo calcola poi {@code DammiPrezzoInfoTransazione}, esatto
     *       per l'euro)</li>
     *   <li>la gamba in entrata, se ha un prezzo diverso da zero e <b>preciso</b>
     *       ({@link Prezzi#isPrezzoPreciso}: quotato entro 5 minuti dal movimento, oppure personalizzato o
     *       esplicito, come il controvalore del CSV)</li>
     *   <li>la gamba in uscita, alle stesse condizioni</li>
     *   <li>poi, senza guardare la precisione, l'entrata e l'uscita con un prezzo diverso da zero</li>
     *   <li>una gamba con un prezzo impreciso cerca prima il prezzo al minuto
     *       ({@link Prezzi#CercaPrezzoPreciso}), che il vecchio archivio orario avrebbe nascosto</li>
     *   <li>se la gamba scelta ha un prezzo di CoinMarketCap che si discosta di oltre il 10% dall'altra
     *       gamba, prezzata da una fonte diversa, vince l'altra: quasi sicuramente è un omonimo</li>
     *   <li>altrimenti la prima, nello stesso ordine, che porta un prezzo esplicito a zero</li>
     * </ol>
     * Restituisce {@code null} se nessuna gamba ha un prezzo: lo calcola allora
     * {@code DammiPrezzoInfoTransazione} con la stessa regola. Fino al 2026-09-29 la scelta cadeva sulla
     * gamba "più affidabile" (FIAT, USD, monete di {@link Prezzi#SimboliPrioritari()}, poi la prima con un
     * prezzo, cioè quella in uscita).
     *
     * <p>L'ordine degli argomenti non conta: {@code creaMovimento} li riceve come capita e l'entrata si
     * riconosce dal segno della quantità.
     */
    static Moneta DammiMonetaPrioritaria(Moneta Moneta1a, Moneta Moneta2a, long Timestamp) {
        Moneta mon[] = new Moneta[]{Moneta1a, Moneta2a};
        int ordine[] = Prezzi.OrdineGambe(mon);
        Moneta Scelta = null;
        for (int k : ordine) {
            if (Prezzi.isGambaFiat(mon[k])) return mon[k];
            if (!PrezzoNonZero(mon[k])) continue;
            if (!PrezzoPreciso(mon[k], Timestamp) && ordine.length == 2) {
                //Il prezzo arrivato con la moneta e' impreciso (tipicamente il vecchio archivio orario, letto
                //prima della cache al minuto): prima di scartarlo cerco il prezzo al minuto
                Prezzi.InfoPrezzo Preciso = Prezzi.CercaPrezzoPreciso(mon[k], Timestamp, mon[k].Rete, "");
                if (Preciso != null) {
                    mon[k].InfoPrezzo = Preciso;
                    mon[k].Prezzo = Preciso.prezzoQta.toPlainString();
                }
            }
            if (PrezzoPreciso(mon[k], Timestamp)) {
                Scelta = mon[k];
                break;
            }
        }
        if (Scelta == null) {
            for (int k : ordine) {
                if (PrezzoNonZero(mon[k])) {
                    Scelta = mon[k];
                    break;
                }
            }
        }
        if (Scelta != null) {
            //Omonimi di CoinMarketCap (vedi Prezzi.ValoriTroppoDiversi): se il valore scelto viene da li' ed e'
            //troppo lontano da quello dell'altra gamba, prendo l'altra
            if (ordine.length == 2 && Prezzi.isFonteCoinMarketCap(Scelta.InfoPrezzo)) {
                Moneta Altra = mon[ordine[0]] == Scelta ? mon[ordine[1]] : mon[ordine[0]];
                if (PrezzoNonZero(Altra) && !Prezzi.isFonteCoinMarketCap(Altra.InfoPrezzo)
                        && Prezzi.ValoriTroppoDiversi(ValoreMoneta(Scelta), ValoreMoneta(Altra))) {
                    return Altra;
                }
            }
            return Scelta;
        }
        for (int k : ordine) {
            if (mon[k].Prezzo != null && Funzioni.isNumeric(mon[k].Prezzo, false)) return mon[k];
            if (mon[k].InfoPrezzo != null && mon[k].InfoPrezzo.Qta != null && mon[k].InfoPrezzo.prezzoUnitario != null) return mon[k];
        }
        return null;
    }

    /**
     * Il prezzo della moneta è preciso ({@link Prezzi#isPrezzoPreciso}). Senza InfoPrezzo il prezzo è un
     * valore esplicito (controvalore del CSV, prezzo passato dal chiamante), quindi preciso.
     */
    private static boolean PrezzoPreciso(Moneta m, long Timestamp) {
        return m.InfoPrezzo == null || Prezzi.isPrezzoPreciso(m.InfoPrezzo, Timestamp);
    }

    /**
     * Valore della moneta come lo calcola {@code creaMovimento}: quantità per prezzo unitario se c'è un
     * InfoPrezzo completo, altrimenti il campo Prezzo.
     */
    private static BigDecimal ValoreMoneta(Moneta m) {
        if (m.InfoPrezzo != null && m.InfoPrezzo.prezzoUnitario != null && m.Qta != null && Funzioni.isNumeric(m.Qta, false)) {
            return new BigDecimal(m.Qta).multiply(m.InfoPrezzo.prezzoUnitario).abs();
        }
        if (m.Prezzo != null && Funzioni.isNumeric(m.Prezzo, false)) return new BigDecimal(m.Prezzo).abs();
        return null;
    }

    /** La moneta porta un prezzo diverso da zero, nell'InfoPrezzo o nel campo Prezzo. */
    private static boolean PrezzoNonZero(Moneta m) {
        if (m.InfoPrezzo != null && m.InfoPrezzo.Qta != null && m.InfoPrezzo.prezzoUnitario != null
                && m.InfoPrezzo.prezzoUnitario.signum() != 0 && m.InfoPrezzo.Qta.signum() != 0) return true;
        return m.Prezzo != null && Funzioni.isNumeric(m.Prezzo, false) && new BigDecimal(m.Prezzo).signum() != 0;
    }

    
     /**
      * Trova un ID univoco per un movimento, incrementando il 4° campo dell'ID (tramite un helper interno)
      * finché non se ne trova uno assente dalla mappa indicata.
      * @param map mappa in cui verificare l'unicità dell'ID (tipicamente {@link Principale#MappaCryptoWallet})
      * @param id ID di partenza da cui iniziare la ricerca
      * @return un ID univoco non presente in {@code map}, oppure {@code null} se l'ID non è nel formato atteso o si raggiunge il limite 999 sul 4° campo
      */
     public static String getIDUnivoco(Map<String, String[]> map, String id) {
        String currentId = id;

        while (true) {
            if (map.get(currentId)==null){
                return currentId; 
            }
            //System.out.println("Movimento con Stesso ID : "+currentId+" Ne cerco uno nuovo");
            LoggerGC.logInfo("Movimento con Stesso ID : "+currentId+" Ne cerco uno nuovo");
            currentId = incrementaQuartoCampoID(currentId);
            if (currentId==null)return null;
        }
    }

    private static String incrementaQuartoCampoID(String id) {
        String[] parts = id.split("_");

        if (parts.length < 5) {
           // throw new IllegalArgumentException("Formato ID non valido: " + id);
            LoggerGC.ScriviErrore("Formato ID non valido: " + id);
            return null;
        }
        if (!Funzioni.isNumeric(parts[3], false)){
            LoggerGC.ScriviErrore("Quarto campo ID non valido: " + id);
            return null;
        }
        if(Integer.parseInt(parts[3])==999){
            LoggerGC.ScriviErrore("Raggiunto limite campo 999");
            return null;
        }
        
        int fourthField = Integer.parseInt(parts[3]);
        //parts[3] = String.valueOf(fourthField + 1);
        parts[3] =String.format("%03d", fourthField + 1);

        return String.join("_", parts);
    }
    
    
    /**
     * Genera un nuovo ID posizionato immediatamente prima o dopo l'ID indicato, forzando l'ordinamento tramite
     * l'aggiunta di un carattere speciale ({@code ~} per posizionarlo dopo, {@code $} per posizionarlo prima)
     * su uno dei campi di ordinamento. Se l'ID generato collide già con uno esistente in
     * {@link Principale#MappaCryptoWallet}, continua ad aggiungere il carattere opposto (fino a 40 tentativi)
     * per garantire che resti nella posizione relativa desiderata.
     * @param id ID di riferimento rispetto a cui posizionare il nuovo movimento
     * @param n_campo campo dell'ID su cui operare: {@code 1}=exchange, {@code 2}=primo campo numerico di ordinamento, {@code 3}=secondo campo numerico di ordinamento
     * @param incrementa se {@code true} posiziona il nuovo ID subito dopo quello di riferimento, se {@code false} subito prima
     * @return il nuovo ID univoco, oppure {@code null} se l'ID non è nel formato atteso, {@code n_campo} non è compreso tra 1 e 3, o si supera il limite di tentativi
     */
    public static String IncDecID(String id,int n_campo, boolean incrementa) {
        
        //Questa funzione usa i caratteri speciali per forzare un movimento subito dopo o subito prima un'altro
        
        //n_campo deve essere compreso tra 1 e 3 altrimenti viene tornato errore
        //campo=0 -> Data
        //campo=1 -> Exchange
        //campo=2 -> primo campo numerico di ordinamento
        //campo=3 -> secondo campo numerico di ordinamento
        
        //se incrementa è true l'ID viene incrementato altrimenti viene decrementato
        String NuovoID;
        
        String carAggiunta;//carattere da aggiungere alla stringa per posizionere il movimento dopo o prima quello scelto
        String invCarAggiunta;
        if(incrementa)
        {
            carAggiunta="~";
            invCarAggiunta="$";
        }
        else{ 
            carAggiunta="$";
            invCarAggiunta="~";
        }
        String[] parts = id.split("_");

        if (parts.length < 5) {
           // throw new IllegalArgumentException("Formato ID non valido: " + id);
            LoggerGC.ScriviErrore("Formato ID non valido: " + id);
            return null;
        }
        if (!Funzioni.isNumeric(parts[3], false)){
            LoggerGC.ScriviErrore("Quarto campo ID non valido: " + id);
            return null;
        }
        if (n_campo<1||n_campo>3){
            LoggerGC.ScriviErrore("il numero campo indicato da incremnetare/decrementare non è valito : " + n_campo);
            return null;
        }
        
            parts[n_campo]=parts[n_campo]+carAggiunta;
            NuovoID=String.join("_", parts);
            //Adesso controllo che il nuovo ID non esista già nel qual caso aggiungo un carattere opposto a quello già inserito per essere sicuro che sia
            //che l'ID sia immediatamente successivo a quello di riferimento
            int i=0;
            while (Principale.MappaCryptoWallet.get(NuovoID)!=null){
                parts[n_campo]=parts[n_campo]+invCarAggiunta;
                NuovoID=String.join("_", parts);
                i++;
                if (i>40)
                {
                    LoggerGC.ScriviErrore("l'ID sta venendo troppo lungo interrompo il ciclo");
                    return null;//e i>40 ritorno null perchè verrebbe un id troppo lungo
                }
                
            }
        return NuovoID;
    }   
    
}
