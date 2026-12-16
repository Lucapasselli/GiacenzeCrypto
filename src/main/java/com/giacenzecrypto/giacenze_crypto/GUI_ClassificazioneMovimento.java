/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/GUIForms/JFrame.java to edit this template
 */
package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale.MappaCryptoWallet;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.swing.ComboBoxModel;
import javax.swing.DefaultComboBoxModel;
import javax.swing.table.DefaultTableModel;
import java.awt.Cursor;
import java.awt.event.ItemEvent;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import javax.swing.ImageIcon;
import javax.swing.SwingUtilities;

/**
 *
 * @author luca.passelli
 */
public class GUI_ClassificazioneMovimento extends javax.swing.JDialog {
    private static final long serialVersionUID = 1L;
    

    /*
     * Creates new form ClassificazioneTrasf_Modifica
     */
    //CLASSIFICAZIONE TRASFERIMENTI
    
    //PWN -> Trasf. su wallet morto...tolto dal lifo (prelievo)
    //PCO -> Cashout o similare (prelievo)
    //PTW -> Trasferimento tra Wallet (prelievo)
    //PSC -> Scambio Crypto Differito (Scambio crypto non simultaneo ma differito nel tempo) (Non Utilizzato per ora)
    //DTW -> Trasferimento tra Wallet (deposito)
    //DAI -> Airdrop o similare (deposito)
    //DCZ -> Costo di carico 0 (deposito)
    //DAC -> Acquisto Crypto (deposito)  
    //DDO -> Donazioni (deposito)  
   //////////// //DSC -> Scambio Crypto Differito (Scambio crypto non simultaneo ma differito nel tempo) (Non Utilizzato per ora)

    //DEFINIZIONI CAMPI COMBOBOX
    
    //COMBOBOX DEPOSITI
    static final String CB_NESSUNASELEZIONE="- nessuna selezione / disassocia movimento -";
    
    static final String CB_DC_REWARDS="AIRDROP, CASHBACK, EARN etc...";
    static final String CB_DC_COSTO0="DEPOSITO CON COSTO DI CARICO A ZERO";
    static final String CB_DC_TRASFERIMENTO="TRASFERIMENTO TRA WALLET DI PROPRIETA' (bisognerà selezionare il movimento di prelievo nella tabella sotto)";
    static final String CB_DC_ACQUISTO="ACQUISTO CRYPTO (Tramite contanti,servizi esterni etc...) o DONAZIONE";
    static final String CB_DC_SCAMBIODIFF="SCAMBIO CRYPTO DIFFERITO";
    static final String CB_DC_ARENDITA="TRASFERIMENTO DA VAULT/PIATTAFORMA A RENDITA";
    static final String CB_DC_PRESTITO="PRESTITO - RICEZIONE FONDI";
    static final String CB_DC_COLLATERALE="PRESTITO - SBLOCCO COLLATERALE (Chiusura del prestito)";
    static final String CB_DC_ANNULLOSPESA="ANNULLO SPESA CARTA (rimborso di un pagamento con carta, se si vuole si può selezionare il pagamento nella tabella sotto)";
    static final String CB_DC_RITIROPOSIZIONE="RITIRO DA POSIZIONE DI LIQUIDITA' (Orca, Uniswap e simili: si sceglie la posizione e la quota ritirata)";
    /** Descrizione ({@code [5]}) e dettaglio ({@code [18]}) di un deposito classificato come annullo di una spesa con carta. */
    static final String CAMPO5_ANNULLO_SPESA_CARTA="ANNULLO SPESA CARTA";
    static final String CAMPO18_ANNULLO_SPESA_CARTA="DAC - Annullo spesa carta";
    //ComboBox completo per singolo movimento
    static String[] CB_DC_SINGOLO = new String[]{
        CB_NESSUNASELEZIONE,
        CB_DC_REWARDS,
        CB_DC_COSTO0,
        CB_DC_TRASFERIMENTO,
        CB_DC_ACQUISTO,
        CB_DC_SCAMBIODIFF,
        CB_DC_ARENDITA,
        CB_DC_PRESTITO,
        CB_DC_COLLATERALE,
        //In fondo: gli indici delle voci sopra sono scritti a mano nei costruttori
        CB_DC_ANNULLOSPESA,
        CB_DC_RITIROPOSIZIONE
    };
    /** Dettaglio ({@code [18]}) di un deposito classificato come ricezione dei fondi di un prestito: un acquisto, costo = valore. */
    static final String CAMPO18_PRESTITO="DAC - Prestito";
    /** Dettaglio ({@code [18]}) di un prelievo classificato come liquidazione forzata del collaterale: un cashout. */
    static final String CAMPO18_LIQUIDAZIONE_PRESTITO="PCO - Liquidazione";
    /** Posizione della voce «Prestito - ricezione fondi» nella combo di un deposito singolo. */
    static final int NTIPO_PRESTITO = 7;
    /** Posizione della voce «Annullo spesa carta» nella combo di un deposito singolo. */
    static final int NTIPO_ANNULLO_SPESA_CARTA = 9;
    //ComboBox completo per movimento multiplo
    static String[] CB_DC_MULTIPLO = new String[]{
        CB_NESSUNASELEZIONE,
        CB_DC_REWARDS,
        CB_DC_COSTO0
    };
    
    //COMBOBOX PRELIEVI
    static final String CB_PC_CASHOUTCOMMISSIONE="CASHOUT / COMMISSIONI";
    static final String CB_PC_DONAZIONEFURTO="DONAZIONE, FURTO, BURN di Cripto-Attività";
    static final String CB_PC_TRASFERIMENTO="TRASFERIMENTO TRA WALLET DI PROPRIETA' (bisognerà selezionare il movimento di deposito nella tabella sotto)";
    static final String CB_PC_SCAMBIODIFF="SCAMBIO CRYPTO DIFFERITO";
    static final String CB_PC_DARENDITA="TRASFERIMENTO A VAULT/PIATTAFORMA A RENDITA";
    static final String CB_PC_LIQUIDAZIONEPRESTITO="PRESTITO - LIQUIDAZIONE FORZATA";
    static final String CB_PC_COLLATERALE="PRESTITO - MESSA A COLLATERALE";
    static final String CB_PC_SPESACARTA="SPESA CON CARTA (pagamento con carta saldato in cripto, si sceglie il valore in euro della spesa)";
    static final String CB_PC_RESTITUZIONEPRESTITO="PRESTITO - RESTITUZIONE (rimborso dei fondi presi in prestito, interessi compresi)";
    static final String CB_PC_VERSAMENTOPOSIZIONE="VERSAMENTO IN POSIZIONE DI LIQUIDITA' (aggiunta a una posizione già aperta: si sceglie la posizione)";
    /** Descrizione ({@code [5]}) e dettaglio ({@code [18]}) della restituzione di un prestito: un cashout. */
    static final String CAMPO5_RESTITUZIONE_PRESTITO="RESTITUZIONE PRESTITO";
    static final String CAMPO18_RESTITUZIONE_PRESTITO="PCO - Restituzione prestito";
    //ComboBox completo per singolo movimento
    static String[] CB_PC_SINGOLO = new String[]{
        CB_NESSUNASELEZIONE,
        CB_PC_CASHOUTCOMMISSIONE,
        CB_PC_DONAZIONEFURTO,
        CB_PC_TRASFERIMENTO,
        CB_PC_SCAMBIODIFF,
        CB_PC_DARENDITA,
        CB_PC_LIQUIDAZIONEPRESTITO,
        CB_PC_COLLATERALE,
        //In fondo: gli indici delle voci sopra sono scritti a mano nei costruttori
        CB_PC_SPESACARTA,
        CB_PC_RESTITUZIONEPRESTITO,
        CB_PC_VERSAMENTOPOSIZIONE
    };
    /** Posizione della voce «Spesa con carta» nella combo di un prelievo singolo. */
    static final int NTIPO_SPESA_CON_CARTA = 8;
    /** Posizione della voce «Prestito - restituzione» nella combo di un prelievo singolo. */
    static final int NTIPO_RESTITUZIONE_PRESTITO = 9;
    //ComboBox completo per movimento multiplo
    static String[] CB_PC_MULTIPLO = new String[]{
        CB_NESSUNASELEZIONE,
        CB_PC_CASHOUTCOMMISSIONE,
        CB_PC_DONAZIONEFURTO,
        CB_PC_LIQUIDAZIONEPRESTITO,
        CB_PC_RESTITUZIONEPRESTITO
    };

    //COMBOBOX DEPOSITI/PRELIEVI FIAT
    //L'unica classificazione di un movimento in valuta è il giroconto verso/da un altro wallet proprio
    //(vedi GirocontiFiat): un DF/PF non classificato è già un versamento/prelievo vero e non è un errore.
    //Il testo contiene "TRASFERIMENTO TRA WALLET", che CompilaTabellaMovimetiAssociabili cerca.
    static final String CB_DF_TRASFERIMENTO="TRASFERIMENTO TRA WALLET DI PROPRIETA' - giroconto FIAT (bisognerà selezionare il prelievo nella tabella sotto)";
    static final String CB_PF_TRASFERIMENTO="TRASFERIMENTO TRA WALLET DI PROPRIETA' - giroconto FIAT (bisognerà selezionare il deposito nella tabella sotto)";
    static String[] CB_DF_SINGOLO = new String[]{
        CB_NESSUNASELEZIONE,
        CB_DF_TRASFERIMENTO
    };
    //Restituzione di un prestito in cripto pagata in euro (Prestiti.IsRestituzioneInValuta): stessi campo 5 e 18 della restituzione
    //di un prelievo cripto, la finestra di chiusura chiede il debito estinto nella moneta del prestito. Il motore non calcola plusvalenza
    static final String CB_PF_RESTITUZIONEPRESTITO="PRESTITO - RESTITUZIONE pagata in euro (chiude il debito di un prestito ricevuto in cripto)";
    static String[] CB_PF_SINGOLO = new String[]{
        CB_NESSUNASELEZIONE,
        CB_PF_TRASFERIMENTO,
        CB_PF_RESTITUZIONEPRESTITO
    };
    /** Posizione della restituzione in {@link #CB_PF_SINGOLO}. */
    static final int NTIPO_PF_RESTITUZIONE_PRESTITO = 2;
    //Selezione multipla di movimenti FIAT : un giroconto si abbina uno a uno, resta solo il disassocia
    static String[] CB_FIAT_MULTIPLO = new String[]{
        CB_NESSUNASELEZIONE
    };
    //Selezione multipla di soli prelievi FIAT: anche la restituzione di un prestito, riga per riga in ordine di data
    static String[] CB_PF_MULTIPLO = new String[]{
        CB_NESSUNASELEZIONE,
        CB_PF_RESTITUZIONEPRESTITO
    };

    /** La voce da evidenziare per un movimento FIAT: giroconto, restituzione di un prestito (solo prelievi) o nessuna. */
    static int NtipoFiat(String ID, String tipomov) {
        if (tipomov.equalsIgnoreCase("PTW") || tipomov.equalsIgnoreCase("DTW")) return 1;
        if (ID.split("_")[4].equalsIgnoreCase("PF") && Prestiti.IsRestituzione(MappaCryptoWallet.get(ID))) return NTIPO_PF_RESTITUZIONE_PRESTITO;
        return 0;
    }

    /** Categoria FIAT ({@code DF}/{@code PF}) dall'ID del movimento. */
    static boolean isFiat(String ID) {
        String cat = ID.split("_")[4];
        return cat.equalsIgnoreCase("DF") || cat.equalsIgnoreCase("PF");
    }

    /** Vero per un prelievo, crypto o FIAT ({@code PC}/{@code PF}). */
    static boolean isPrelievo(String ID) {
        String cat = ID.split("_")[4];
        return cat.equalsIgnoreCase("PC") || cat.equalsIgnoreCase("PF");
    }

    /** Opzioni della combo per un singolo movimento, secondo la sua categoria. */
    static String[] OpzioniSingolo(String ID) {
        String cat = ID.split("_")[4];
        //Scambio nato dalla classificazione di una posizione di liquidità: si può solo annullare (tornano le righe dell'importazione)
        if (!Set.of("DC", "PC", "DF", "PF").contains(cat.toUpperCase()) && PosizioniLiquidita.Gruppo(MappaCryptoWallet.get(ID), MappaCryptoWallet) != null) {
            return new String[]{CB_NESSUNASELEZIONE};
        }
        if (cat.equalsIgnoreCase("DF")) return CB_DF_SINGOLO;
        if (cat.equalsIgnoreCase("PF")) return CB_PF_SINGOLO;
        if (cat.equalsIgnoreCase("DC")) return CB_DC_SINGOLO;
        return CB_PC_SINGOLO;
    }

    

    
    
    //I due filtri in fondo alla finestra (escursione sul valore e sui giorni) si ricordano fra una classificazione
    //e l'altra: l'ultima scelta dell'utente viene riproposta alla successiva (personale.mv.db)
    static final String OPZIONE_ESCURSIONE_PERCENTUALE="Classificazione_EscursionePercentuale";
    static final String OPZIONE_ESCURSIONE_GIORNI="Classificazione_EscursioneGiorni";
    //Vero mentre si rimettono i valori salvati: i combo non devono né risalvare né ricompilare le tabelle
    //(la combo del tipo di movimento in quel momento non ha ancora un modello)
    private boolean RipristinoFiltriInCorso=false;

    /** La disposizione a codice (tessere dei tipi, scheda informativa, candidati): vedi {@link ClassificazioneMaschera}. */
    private ClassificazioneMaschera maschera;

    /**
     * Rifà la disposizione della finestra sui componenti di {@code initComponents()}. Da chiamare a fine costruttore, quando la combo
     * ha il suo modello e la sua selezione: le tessere si fanno dal modello.
     */
    private void CostruisciMaschera(Set<String> IDs) {
        Set<String> categorie = new HashSet<>();
        for (String id : IDs) categorie.add(id.split("_")[4].toUpperCase());
        maschera = ClassificazioneMaschera.Costruisci(this, new ClassificazioneMaschera.Componenti(
                jTable1, jScrollPane2, ComboBox_TipoMovimento, Tabella_MovimentiAbbinati, jScrollPane3,
                jLabel4, jScrollPane1, TextArea_Note,
                jLabel_EscursioneMassima, ComboBox_EscursioneMassimaPercentuale, jLabel5, ComboBox_EscursioneMassimaGiorni,
                Bottone_OK, Bottone_Annulla),
                categorie.size() == 1 ? categorie.iterator().next() : "", IDs.size());
    }

    static String IDTrans="";
    static Set<String> IDsTrans=new HashSet<>();
    boolean ModificaEffettuata=false;
    @SuppressWarnings("unchecked")
    public GUI_ClassificazioneMovimento(String ID) {
        ModificaEffettuata=false;
        IDTrans=ID;
        //Bottone_OK classifica IDsTrans: senza questa riga restava la selezione della finestra precedente
        IDsTrans=new HashSet<>(Set.of(ID));
        setModalityType(ModalityType.APPLICATION_MODAL);
        ImageIcon icon = new ImageIcon(VarStatiche.getPathRisorse()+"logo.png");
        this.setIconImage(icon.getImage());
        this.setTitle("Classificazione Movimento");
        initComponents();
        RipristinaFiltriAssociazione();
        PortaColonnaGruppoAccantoAlWallet();
        AggiungiMenuMovimenti();
        Tabelle.Tabelle_ApplicaHeaderBoldCentrato(jTable1);
        Tabelle.Tabelle_ApplicaHeaderBoldCentrato(Tabella_MovimentiAbbinati);
        DefaultTableModel ModelloTabellaDepositiPrelievi = (DefaultTableModel) this.jTable1.getModel();
        Tabelle.Funzioni_PulisciTabella(ModelloTabellaDepositiPrelievi);
        Tabelle.ColoraRigheTabellaCrypto(jTable1);
        String riga[]=DammiRigaTabellaDaID(ID);
        ModelloTabellaDepositiPrelievi.addRow(riga);
        //System.out.println(riga[6]);
        String tipomov=riga[6].split("-")[0].trim();
        int ntipo=0;//e' il numero di quello che deve essere evidenziato nella combobox
        if (tipomov.equalsIgnoreCase("PWN")) {
            ntipo = 2;
            TransferNO();
        } else if (tipomov.equalsIgnoreCase("PCO")) {
            ntipo = 1;
            if (riga[6].contains("Liquidazione"))ntipo=6;
            if (riga[6].contains("Restituzione prestito"))ntipo=NTIPO_RESTITUZIONE_PRESTITO;
            if (riga[6].toUpperCase().contains("SPESA CON CARTA"))ntipo=NTIPO_SPESA_CON_CARTA;
            TransferNO();
        } else if (tipomov.equalsIgnoreCase("PTW")) {
            ntipo = 3;
            if (riga[6].contains("Scambio"))ntipo=4;
            if (riga[6].contains("Rendita"))ntipo=5;//Prelievo per Piattoforma a rendita
            if (riga[6].contains("Collaterale"))ntipo=7;//Prelievo per messa a collaterale prestito
            TransferSI();
        } else if (tipomov.equalsIgnoreCase("DTW")) {
            ntipo = 3;
            if (riga[6].contains("Scambio"))ntipo=5;//Deposito per Scambio Differito
            if (riga[6].contains("Rendita"))ntipo=6;//Deposito da Piattoforma a rendita
            if (riga[6].contains("Collaterale"))ntipo=8;//Deposito da sblocco collaterale prestito
            TransferSI();
        } else if (tipomov.equalsIgnoreCase("DAI")) {
            ntipo = 1;
            TransferNO();
        } else if (tipomov.equalsIgnoreCase("DCZ")) {
            ntipo = 2;
            TransferNO();
        } else if (tipomov.equalsIgnoreCase("DAC")||tipomov.equalsIgnoreCase("DDO")) {
            ntipo = 4;
            if (riga[6].contains("Prestito"))ntipo=NTIPO_PRESTITO;
            if (riga[6].contains("Annullo spesa carta"))ntipo=NTIPO_ANNULLO_SPESA_CARTA;
            if (ntipo==NTIPO_ANNULLO_SPESA_CARTA) TransferSI(); else TransferNO();
        }
        else {
            TransferNO();
        }

        ArrayList<String> elements = new ArrayList<>();
        elements.addAll(java.util.Arrays.asList(OpzioniSingolo(ID)));
        //Per i FIAT la combo ha "nessuna selezione", il giroconto e, per i prelievi, la restituzione di un prestito
        if (isFiat(ID)) ntipo = NtipoFiat(ID, tipomov);

       
            //ComboBoxModel model = new DefaultComboBoxModel(elements.toArray());
            ComboBoxModel<String> model = new DefaultComboBoxModel<>(elements.toArray(String[]::new));
            ComboBox_TipoMovimento.setModel(model);
            this.ComboBox_TipoMovimento.setSelectedIndex(ntipo);
            String v[]=MappaCryptoWallet.get(ID);
            TextArea_Note.setText(v[21].replace("<br>" ,"\n"));
            
            //Anche se ho un solo elemento lo inserisco nella lista, verrà utilizzato successivamente
            IDsTrans.clear();
            IDsTrans.add(IDTrans);
        //    CompilaTabellaMovimetiAssociabili(ID);
            CostruisciMaschera(IDsTrans);

        
        
    }
    
    public GUI_ClassificazioneMovimento(Set<String> IDs) {
        ModificaEffettuata=false;
        IDsTrans=IDs;
        IDTrans=IDs.toArray()[0].toString();
        boolean MovimentoMultiplo=false;
        if (IDs.size()>1)MovimentoMultiplo=true;
        //Controllo che tutti i movimenti appartegano alla stessa categoria
        boolean trovatoDeposito=false;
        boolean trovatoPrelievo=false;
        boolean trovatoFiat=false;
        boolean trovatoCrypto=false;
        for (String ID:IDsTrans){
            if(ID.split("_")[4].equalsIgnoreCase("DC"))trovatoDeposito=true;
            if(ID.split("_")[4].equalsIgnoreCase("PC"))trovatoPrelievo=true;
            if(isFiat(ID))trovatoFiat=true;
            else trovatoCrypto=true;
        }
 
  
        //IDTrans=ID;
        setModalityType(ModalityType.APPLICATION_MODAL);
        ImageIcon icon = new ImageIcon(VarStatiche.getPathRisorse()+"logo.png");
        this.setIconImage(icon.getImage());
        this.setTitle("Classificazione Movimento");
        initComponents();
        RipristinaFiltriAssociazione();
        PortaColonnaGruppoAccantoAlWallet();
        AggiungiMenuMovimenti();
        Tabelle.Tabelle_ApplicaHeaderBoldCentrato(jTable1);
        Tabelle.Tabelle_ApplicaHeaderBoldCentrato(Tabella_MovimentiAbbinati);
        DefaultTableModel ModelloTabellaDepositiPrelievi = (DefaultTableModel) this.jTable1.getModel();
        Tabelle.Funzioni_PulisciTabella(ModelloTabellaDepositiPrelievi);
        Tabelle.ColoraRigheTabellaCrypto(jTable1);
        for (String ID:IDs){
            String riga[] = DammiRigaTabellaDaID(ID);
            ModelloTabellaDepositiPrelievi.addRow(riga);
        }
        
        
 
        
        ArrayList<String> elements = new ArrayList<>();
        if (!MovimentoMultiplo) {
            String ID=IDs.toArray()[0].toString();
            IDTrans=ID;
            String riga[] = DammiRigaTabellaDaID(ID);            
            String tipomov = riga[6].split("-")[0].trim();
            int ntipo = 0;//e' il numero di quello che deve essere evidenziato nella combobox
            if (tipomov.equalsIgnoreCase("PWN")) {
                ntipo = 2;
                TransferNO();
            } else if (tipomov.equalsIgnoreCase("PCO")) {
                ntipo = 1;
                if (riga[6].toUpperCase().contains("SPESA CON CARTA")) {
                    ntipo = NTIPO_SPESA_CON_CARTA;
                }
                if (riga[6].contains("Liquidazione")) {
                    ntipo = 6;
                }
                if (riga[6].contains("Restituzione prestito")) {
                    ntipo = NTIPO_RESTITUZIONE_PRESTITO;
                }
                TransferNO();
            } else if (tipomov.equalsIgnoreCase("PTW")) {
                ntipo = 3;
                if (riga[6].contains("Scambio")) {
                    ntipo = 4;
                }
                if (riga[6].contains("Rendita")) {
                    ntipo = 5;//Prelievo per Piattoforma a rendita
                }
                if (riga[6].contains("Collaterale")) {
                    ntipo = 7;//Prelievo per messa a collaterale prestito
                }
                TransferSI();
            } else if (tipomov.equalsIgnoreCase("DTW")) {
                ntipo = 3;
                if (riga[6].contains("Scambio")) {
                    ntipo = 5;//Deposito per Scambio Differito
                }
                if (riga[6].contains("Rendita")) {
                    ntipo = 6;//Deposito da Piattoforma a rendita
                }
                if (riga[6].contains("Collaterale")) {
                    ntipo = 8;//Deposito da sblocco collaterale prestito
                }
                TransferSI();
            } else if (tipomov.equalsIgnoreCase("DAI")) {
                ntipo = 1;
                TransferNO();
            } else if (tipomov.equalsIgnoreCase("DCZ")) {
                ntipo = 2;
                TransferNO();
            } else if (tipomov.equalsIgnoreCase("DAC")||tipomov.equalsIgnoreCase("DDO")) {
                ntipo = 4;
                //Come nel costruttore a ID singolo: un prestito già classificato si riapre sulla sua voce, non su «Acquisto»
                if (riga[6].contains("Prestito"))ntipo=NTIPO_PRESTITO;
                if (riga[6].contains("Annullo spesa carta"))ntipo=NTIPO_ANNULLO_SPESA_CARTA;
                if (ntipo==NTIPO_ANNULLO_SPESA_CARTA) TransferSI(); else TransferNO();
            }
            else {
                TransferNO();
            }


            elements.addAll(java.util.Arrays.asList(OpzioniSingolo(ID)));
            //Per i FIAT la combo ha "nessuna selezione", il giroconto e, per i prelievi, la restituzione di un prestito
            if (isFiat(ID)) ntipo = NtipoFiat(ID, tipomov);
            ComboBoxModel<String> model = new DefaultComboBoxModel<>(elements.toArray(String[]::new));
            ComboBox_TipoMovimento.setModel(model);
            this.ComboBox_TipoMovimento.setSelectedIndex(ntipo);
            String v[]=MappaCryptoWallet.get(ID);
            TextArea_Note.setText(v[21].replace("<br>" ,"\n"));

        } else {

            if (trovatoFiat && !trovatoCrypto && IDs.stream().allMatch(i -> i.split("_")[4].equalsIgnoreCase("PF"))) {
                elements.addAll(java.util.Arrays.asList(CB_PF_MULTIPLO));
            } else if (trovatoFiat) {
                elements.addAll(java.util.Arrays.asList(CB_FIAT_MULTIPLO));
            } else if (trovatoDeposito) {
                elements.addAll(java.util.Arrays.asList(CB_DC_MULTIPLO));
            } else {
                elements.addAll(java.util.Arrays.asList(CB_PC_MULTIPLO));
            }
            ComboBoxModel<String> model = new DefaultComboBoxModel<>(elements.toArray(String[]::new));
            ComboBox_TipoMovimento.setModel(model);

        }
            
        CostruisciMaschera(IDs);
        if (trovatoDeposito&&trovatoPrelievo)
        {
            //Se ho sia depositi che prelievi esco dalla funzione perchè non possono essere categorizzati assieme
            Messaggi.InfoMessage("Classificazione Multipla", "Non è possibile eseguire una classificazione multipla su movimenti disomogenei,<br>"
                    + "selezionare solo depositi o solo prelievi.", this);
            SwingUtilities.invokeLater(() -> dispose());
        } else if (trovatoFiat&&trovatoCrypto)
        {
            Messaggi.InfoMessage("Classificazione Multipla", "Non è possibile eseguire una classificazione multipla su movimenti disomogenei,<br>"
                    + "selezionare solo movimenti crypto o solo movimenti FIAT.", this);
            SwingUtilities.invokeLater(() -> dispose());
        }
        
        
    }
  
    
    
    /**
     * Indica se il dialogo ha effettivamente classificato/modificato almeno un movimento.
     * @return {@code true} se è stata effettuata una modifica, {@code false} altrimenti
     */
    public boolean getModificaEffettuata(){
        return ModificaEffettuata;
    }
    

    /**
     * Alias del gruppo wallet a cui appartiene il wallet indicato; se il gruppo non ha un alias mostra il nome
     * del gruppo, se il wallet non e' assegnato a nessun gruppo restituisce una stringa vuota. Non assegna
     * mai un gruppo (ritornaWallet1seNull=false): aprire questo dialogo non deve scrivere nel DB personale.
     * @param Wallet campo [3] del movimento
     * @param MappaAlias mappa gruppo -> {gruppo, alias, ...}, letta una volta sola dal chiamante
     */
    private static String AliasGruppoWallet(String Wallet, Map<String, String[]> MappaAlias) {
        if (Wallet == null || Wallet.isBlank()) return "";
        return AliasDelGruppo(DatabaseH2.Pers_GruppoWallet_Leggi(Wallet, false), MappaAlias);
    }

    /**
     * Alias di un gruppo wallet gia' noto (nome del gruppo se manca l'alias, vuoto se il gruppo e' null).
     * Condivisa con la tabella Depositi/Prelievi di {@code Principale}, che il gruppo lo ha gia' letto.
     */
    public static String AliasDelGruppo(String Gruppo, Map<String, String[]> MappaAlias) {
        if (Gruppo == null) return "";
        String[] a = MappaAlias.get(Gruppo);
        return (a != null && a[1] != null && !a[1].isBlank()) ? a[1] : Gruppo;
    }

    /**
     * Menu dei movimenti della finestra principale sulle due tabelle (ID nella colonna 0 del modello), ridotto alla
     * consultazione: dettagli, LiFo, documento di origine, copia. Una modifica a metà classificazione cambierebbe i
     * movimenti che questo dialogo sta abbinando.
     */
    private void AggiungiMenuMovimenti() {
        for (javax.swing.JTable t : new javax.swing.JTable[]{jTable1, Tabella_MovimentiAbbinati}) {
            t.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mouseReleased(java.awt.event.MouseEvent evt) {
                    //Senza trasferimento la tabella dei candidati è grigia e non conta
                    if (t.isEnabled()) Principale.ApriMenuMovimenti(t, evt, 0, Funzioni.ProfiloMenuMovimenti.CONSULTAZIONE, null);
                }
            });
        }
    }

    /**
     * Il "Gruppo Wallet" e' l'ultima colonna del modello (indice 8) e viene portato in vista subito dopo
     * "Exchange/Wallet". Si sposta solo la vista: gli indici di modello (Tipo=3, Moneta=4, Qta=5, [6]=v[18],
     * Prezzo=7) letti dai renderer di {@link Tabelle} e dal codice qui sotto restano quelli di prima.
     */
    private void PortaColonnaGruppoAccantoAlWallet() {
        for (javax.swing.JTable t : new javax.swing.JTable[]{jTable1, Tabella_MovimentiAbbinati}) {
            t.moveColumn(8, 3);
            javax.swing.table.TableColumn c = t.getColumnModel().getColumn(3);
            c.setMinWidth(100);
            c.setPreferredWidth(140);
        }
    }

    /**
     * Costruisce la riga da mostrare nella tabella dei movimenti a partire dal movimento
     * identificato da {@code ID}, scegliendo moneta e quantità di uscita o di entrata a seconda
     * che il movimento sia un prelievo ({@code "PC"}/{@code "PF"}) o un deposito.
     * @param ID identificativo del movimento da cui estrarre i dati
     * @return array di 8 colonne pronto per essere inserito nel modello della tabella
     */
    public static String[] DammiRigaTabellaDaID(String ID){
          String v[]=MappaCryptoWallet.get(ID);

            String riga[]=new String[9];
            riga[0]=v[0];
            riga[1]=FunzioniDate.DataOraAlSecondo(v);//data al secondo (secondi dall'ID, solo vista)
            riga[2]=v[3];
            riga[3]=v[5];
            if (isPrelievo(v[0]))
                {
                riga[4]=v[8];
                riga[5]=new BigDecimal(v[10]).stripTrailingZeros().toPlainString();
                }
            else
                {
                riga[4]=v[11];
                riga[5]=new BigDecimal(v[13]).stripTrailingZeros().toPlainString();
                }
            riga[6]=v[18];
            riga[7]=v[15];
            riga[8]=AliasGruppoWallet(v[3],DatabaseH2.Pers_GruppoAlias_LeggiTabella());
           return riga;                                              
    }                

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jLabel1 = new javax.swing.JLabel();
        jLabel2 = new javax.swing.JLabel();
        ComboBox_TipoMovimento = new javax.swing.JComboBox<>();
        Bottone_OK = new javax.swing.JButton();
        Bottone_Annulla = new javax.swing.JButton();
        jLabel3 = new javax.swing.JLabel();
        jScrollPane2 = new javax.swing.JScrollPane();
        jTable1 = new javax.swing.JTable();
        jScrollPane3 = new javax.swing.JScrollPane();
        Tabella_MovimentiAbbinati = new javax.swing.JTable();
        jLabel4 = new javax.swing.JLabel();
        jScrollPane1 = new javax.swing.JScrollPane();
        TextArea_Note = new javax.swing.JTextArea();
        jLabel_EscursioneMassima = new javax.swing.JLabel();
        ComboBox_EscursioneMassimaPercentuale = new javax.swing.JComboBox<>();
        ComboBox_EscursioneMassimaGiorni = new javax.swing.JComboBox<>();
        jLabel5 = new javax.swing.JLabel();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);

        jLabel1.setText("Dettaglio Movimento:");

        jLabel2.setText("Scegli la tipologia di movimento dalla lista :");

        ComboBox_TipoMovimento.setFont(new java.awt.Font("Noto Sans", 1, 12)); // NOI18N
        ComboBox_TipoMovimento.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent evt) {
                ComboBox_TipoMovimentoItemStateChanged(evt);
            }
        });

        Bottone_OK.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/24_Salva.png"))); // NOI18N
        Bottone_OK.setText("OK");
        Bottone_OK.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_OKActionPerformed(evt);
            }
        });

        Bottone_Annulla.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/24_Annulla.png"))); // NOI18N
        Bottone_Annulla.setText("Annulla");
        Bottone_Annulla.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_AnnullaActionPerformed(evt);
            }
        });

        jLabel3.setText("Scegli movimento da abbinare qua sotto :");

        jTable1.setFont(new java.awt.Font("Noto Sans", 1, 12)); // NOI18N
        jTable1.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {
                {null, null, null, null, null, null, null, null, null}
            },
            new String [] {
                "ID", "Data e Ora", "Exchange/Wallet", "Tipo", "Moneta", "Qta", "null", "Prezzo", "Gruppo Wallet"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false, false, false, false, false, false, false, false
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        jTable1.setFocusable(false);
        jTable1.setRequestFocusEnabled(false);
        jTable1.setRowSelectionAllowed(false);
        jScrollPane2.setViewportView(jTable1);
        if (jTable1.getColumnModel().getColumnCount() > 0) {
            jTable1.getColumnModel().getColumn(0).setMinWidth(1);
            jTable1.getColumnModel().getColumn(0).setPreferredWidth(1);
            jTable1.getColumnModel().getColumn(0).setMaxWidth(1);
            jTable1.getColumnModel().getColumn(1).setMinWidth(140);
            jTable1.getColumnModel().getColumn(1).setPreferredWidth(140);
            jTable1.getColumnModel().getColumn(1).setMaxWidth(140);
            jTable1.getColumnModel().getColumn(2).setMinWidth(200);
            jTable1.getColumnModel().getColumn(2).setPreferredWidth(200);
            jTable1.getColumnModel().getColumn(2).setMaxWidth(200);
            jTable1.getColumnModel().getColumn(3).setMinWidth(200);
            jTable1.getColumnModel().getColumn(3).setPreferredWidth(200);
            jTable1.getColumnModel().getColumn(3).setMaxWidth(200);
            jTable1.getColumnModel().getColumn(4).setMinWidth(60);
            jTable1.getColumnModel().getColumn(4).setPreferredWidth(60);
            jTable1.getColumnModel().getColumn(4).setMaxWidth(100);
            jTable1.getColumnModel().getColumn(6).setMinWidth(0);
            jTable1.getColumnModel().getColumn(6).setPreferredWidth(0);
            jTable1.getColumnModel().getColumn(6).setMaxWidth(0);
        }

        Tabella_MovimentiAbbinati.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "ID", "Data e Ora", "Exchange/Wallet", "Tipo", "Moneta", "Qta", "null", "Prezzo", "Gruppo Wallet"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false, false, false, false, false, false, false, false
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        jScrollPane3.setViewportView(Tabella_MovimentiAbbinati);
        if (Tabella_MovimentiAbbinati.getColumnModel().getColumnCount() > 0) {
            Tabella_MovimentiAbbinati.getColumnModel().getColumn(0).setMinWidth(1);
            Tabella_MovimentiAbbinati.getColumnModel().getColumn(0).setPreferredWidth(1);
            Tabella_MovimentiAbbinati.getColumnModel().getColumn(0).setMaxWidth(1);
            Tabella_MovimentiAbbinati.getColumnModel().getColumn(1).setMinWidth(140);
            Tabella_MovimentiAbbinati.getColumnModel().getColumn(1).setPreferredWidth(140);
            Tabella_MovimentiAbbinati.getColumnModel().getColumn(1).setMaxWidth(140);
            Tabella_MovimentiAbbinati.getColumnModel().getColumn(2).setMinWidth(200);
            Tabella_MovimentiAbbinati.getColumnModel().getColumn(2).setPreferredWidth(200);
            Tabella_MovimentiAbbinati.getColumnModel().getColumn(2).setMaxWidth(200);
            Tabella_MovimentiAbbinati.getColumnModel().getColumn(3).setMinWidth(200);
            Tabella_MovimentiAbbinati.getColumnModel().getColumn(3).setPreferredWidth(200);
            Tabella_MovimentiAbbinati.getColumnModel().getColumn(3).setMaxWidth(200);
            Tabella_MovimentiAbbinati.getColumnModel().getColumn(4).setMinWidth(60);
            Tabella_MovimentiAbbinati.getColumnModel().getColumn(4).setPreferredWidth(60);
            Tabella_MovimentiAbbinati.getColumnModel().getColumn(4).setMaxWidth(100);
            Tabella_MovimentiAbbinati.getColumnModel().getColumn(6).setMinWidth(0);
            Tabella_MovimentiAbbinati.getColumnModel().getColumn(6).setPreferredWidth(0);
            Tabella_MovimentiAbbinati.getColumnModel().getColumn(6).setMaxWidth(0);
        }

        jLabel4.setText("Note :");

        TextArea_Note.setColumns(20);
        TextArea_Note.setRows(5);
        jScrollPane1.setViewportView(TextArea_Note);

        jLabel_EscursioneMassima.setText("Escursione Massima per trasferimenti  (in percentule sul valore) :");

        ComboBox_EscursioneMassimaPercentuale.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "0", "10", "20", "30", "40", "50", "60", "70", "80", "90", "100" }));
        ComboBox_EscursioneMassimaPercentuale.setSelectedIndex(3);
        ComboBox_EscursioneMassimaPercentuale.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent evt) {
                ComboBox_EscursioneMassimaPercentualeItemStateChanged(evt);
            }
        });

        ComboBox_EscursioneMassimaGiorni.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "1", "15", "30", "45", "60", "90", "120", "240", "365" }));
        ComboBox_EscursioneMassimaGiorni.setSelectedIndex(1);
        ComboBox_EscursioneMassimaGiorni.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent evt) {
                ComboBox_EscursioneMassimaGiorniItemStateChanged(evt);
            }
        });

        jLabel5.setText("Escursione Massima per scambi differiti  (in giorni) :");

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(ComboBox_TipoMovimento, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(jLabel5, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(jLabel_EscursioneMassima, javax.swing.GroupLayout.DEFAULT_SIZE, 388, Short.MAX_VALUE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(ComboBox_EscursioneMassimaPercentuale, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(ComboBox_EscursioneMassimaGiorni, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(Bottone_OK, javax.swing.GroupLayout.PREFERRED_SIZE, 100, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(Bottone_Annulla))
                    .addComponent(jScrollPane3, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, 854, Short.MAX_VALUE)
                    .addComponent(jScrollPane2)
                    .addGroup(layout.createSequentialGroup()
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jLabel1)
                            .addComponent(jLabel2)
                            .addComponent(jLabel3))
                        .addGap(0, 0, Short.MAX_VALUE))
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(jLabel4, javax.swing.GroupLayout.PREFERRED_SIZE, 44, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(jScrollPane1)))
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jLabel1)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jScrollPane2, javax.swing.GroupLayout.PREFERRED_SIZE, 96, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jLabel2)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(ComboBox_TipoMovimento, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jLabel4)
                    .addComponent(jScrollPane1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jLabel3)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jScrollPane3, javax.swing.GroupLayout.PREFERRED_SIZE, 208, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                    .addGroup(layout.createSequentialGroup()
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jLabel5)
                            .addComponent(ComboBox_EscursioneMassimaGiorni, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jLabel_EscursioneMassima)
                            .addComponent(ComboBox_EscursioneMassimaPercentuale, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
                    .addComponent(Bottone_OK, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(Bottone_Annulla, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addContainerGap())
        );

        pack();
    }// </editor-fold>//GEN-END:initComponents

    private void Bottone_AnnullaActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_AnnullaActionPerformed
        // TODO add your handling code here:
        this.dispose();
    }//GEN-LAST:event_Bottone_AnnullaActionPerformed

    private void Bottone_OKActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_OKActionPerformed
        // TODO add your handling code here:
        //PWN -> Trasf. su wallet morto...tolto dal lifo (prelievo)
        //PCO -> Cashout o similare (prelievo)
        //PTW -> Trasferimento tra Wallet (prelievo)
        //DTW -> Trasferimento tra Wallet (deposito)
        //DAI -> Airdrop o similare (deposito)
        //DCZ -> Costo di carico 0 (deposito)
        //for (IDTrans:IDsTrans){
        if (IDTrans==null||IDTrans.isBlank())IDTrans=IDsTrans.toArray()[0].toString();
        this.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        String sceltaS = this.ComboBox_TipoMovimento.getSelectedItem().toString();

        String descrizione;
        String dettaglio;
        //String Note=jTextField1.getText();
        //Come nelle altre finestre delle note: il ";" separa i campi di movimenti.crypto.db e un a capo spezzerebbe la riga
        String Note = TextArea_Note.getText().replace(";", " ").replace("\r", "").replace("\n", "<br>");
        
        //Se scelgo nessuna selezione riporto tutto allo stato originale
        if (sceltaS.equals(CB_NESSUNASELEZIONE)){
            PulisciMovimentiAssociati(IDsTrans);
            ModificaEffettuata=true;
            setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
            this.dispose();
            return;
        }

        //Una riga creata dalla classificazione automatica di AAVE (reward, parte divisa, rinnovo) sparisce quando la si annulla:
        //riclassificarla non si può, si annulla prima e si classificano i movimenti dell'importazione che tornano
        for (String id : IDsTrans) {
            if (AaveAutomatico.RigaNuova(MappaCryptoWallet.get(id), MappaCryptoWallet)) {
                setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                Messaggi.WarningMessage("Movimento creato dalla classificazione di AAVE",
                        "Questo movimento non c'era all'importazione: l'ha creato la classificazione automatica della transazione AAVE."
                        + " Per classificarla a mano scegli prima \"" + CB_NESSUNASELEZIONE + "\": tutti i movimenti della transazione"
                        + " tornano come all'importazione e si possono classificare.", this);
                return;
            }
            if (PosizioniLiquidita.RigaNuova(MappaCryptoWallet.get(id), MappaCryptoWallet)) {
                setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                Messaggi.WarningMessage("Movimento creato dalla classificazione di una posizione di liquidità",
                        "Questo movimento non c'era all'importazione: l'ha creato la classificazione automatica della posizione di liquidità.<br>"
                        + "Per classificarlo a mano scegli prima \"" + CB_NESSUNASELEZIONE + "\": tutti i movimenti della transazione"
                        + " tornano come all'importazione e si possono classificare.", this);
                return;
            }
        }

        if (isFiat(IDTrans)) {
            //Giroconto FIAT : unica classificazione prevista
            if (sceltaS.equals(CB_DF_TRASFERIMENTO) || sceltaS.equals(CB_PF_TRASFERIMENTO)) {
                ModificaEffettuata=Crea_Trasferimenti(IDsTrans,"TRASFERIMENTO TRA WALLET",Note);
                setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                if (ModificaEffettuata) this.dispose();
                return;
            }
            //Restituzione di un prestito pagata in euro: la finestra di chiusura chiede moneta e debito estinto (Prestiti.IsRestituzioneInValuta)
            if (sceltaS.equals(CB_PF_RESTITUZIONEPRESTITO)) {
                ClassificaMovimenti(IDsTrans,CAMPO5_RESTITUZIONE_PRESTITO,CAMPO18_RESTITUZIONE_PRESTITO,Note,"",false);
                ModificaEffettuata=true;
                setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                ChiediChiusure(IDsTrans, this);
                Messaggi.SuccessMessage("Modifiche effettuate con successo.", "Modifiche effettuate, ricordarsi di Salvare! <br>(sezione Transazioni Crypto)", this);
                this.dispose();
                return;
            }
        } else if (IDTrans.split("_")[4].equalsIgnoreCase("DC")) {
            //in questo caso sono in presenza di un movimento di deposito
            switch (sceltaS) {
                case CB_DC_REWARDS -> {
                    //Può essere un movimento multiplo
                    //Parte relativa alle rewards
                    ModificaEffettuata=Crea_Reward(IDsTrans,Note);
                    setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                    this.dispose();
                    return;
                }
                case CB_DC_COSTO0 -> {
                    //Può essere un movimento multiplo
                    descrizione = "DEPOSITO CRYPTO (a costo zero)";
                    dettaglio = "DCZ - Deposito a costo zero (no plusvalenza)";
                    ClassificaMovimenti(IDsTrans,descrizione,dettaglio,Note,"",true);
                    ModificaEffettuata=true;
                    setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                    this.dispose();
                    return;
                }
                case CB_DC_TRASFERIMENTO -> {
                    descrizione = "TRASFERIMENTO TRA WALLET";
                    ModificaEffettuata=Crea_Trasferimenti(IDsTrans,descrizione,Note);
                    setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                    this.dispose();
                    return;
                }
                case CB_DC_ACQUISTO -> {
                    //movimento solo singolo, fatta comunque predisposizione per poterlo cambiare in multiplo successivamente
                    ModificaEffettuata=Crea_Acquisto(IDsTrans,Note,CB_DC_ACQUISTO);
                    setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                    this.dispose();
                    return;
                }
                case CB_DC_PRESTITO -> {
                    //movimento solo singolo, fatta comunque predisposizione per poterlo cambiare in multiplo successivamente
                    ModificaEffettuata=Crea_Acquisto(IDsTrans,Note,CB_DC_PRESTITO);
                    setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                    this.dispose();
                    return;
                }
                case CB_DC_SCAMBIODIFF -> {
                    descrizione = "SCAMBIO CRYPTO DIFFERITO";
                    ModificaEffettuata=Crea_Trasferimenti(IDsTrans,descrizione,Note);
                    setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                    this.dispose();
                    return;
                }
                case CB_DC_RITIROPOSIZIONE -> {
                    ModificaEffettuata=ClassificaPosizione(IDTrans,Note);
                    setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                    if (ModificaEffettuata) this.dispose();
                    return;
                }
                case CB_DC_ANNULLOSPESA -> {
                    //Singolo : il pagamento si sceglie nella tabella. Se non si conferma la finestra resta aperta
                    ModificaEffettuata=Crea_AnnulloSpesaCarta(IDsTrans,Note);
                    setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                    if (ModificaEffettuata) this.dispose();
                    return;
                }
                case CB_DC_ARENDITA -> {
                    descrizione = "TRASFERIMENTO DA PIATTAFORMA";
                    dettaglio = "DTW - Trasferimento da Vault/Piattaforma a Rendita";
                    CreaMovimentiTrasferimentoDa(IDTrans, descrizione, dettaglio, false, Note);
                    setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                    this.dispose();
                    return;
                }
                case CB_DC_COLLATERALE -> {
                    descrizione = "SBLOCCO COLLATERALE";
                    dettaglio = "DTW - Trasferimento da Collaterale";
                    CreaMovimentiTrasferimentoDa(IDTrans, descrizione, dettaglio, true, Note);
                    setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                    this.dispose();
                    return;
                }
            }

        } else {
            //in questo caso sono in presenza di un movimento di prelievo
            switch (sceltaS) {
                case CB_PC_CASHOUTCOMMISSIONE -> {
                    //può essere un movimento multiplo
                    ModificaEffettuata=Crea_CashoutCommissioni(IDsTrans,Note);
                    setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                    this.dispose();
                    return;
                }
                case CB_PC_DONAZIONEFURTO -> {
                    ModificaEffettuata=Crea_DonazioneFurto(IDsTrans,Note);
                    setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                    this.dispose();
                    return;
                }
                case CB_PC_TRASFERIMENTO -> {
                    descrizione = "TRASFERIMENTO TRA WALLET";
                    ModificaEffettuata=Crea_Trasferimenti(IDsTrans,descrizione,Note);
                    setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                    this.dispose();
                    return;
                }
                case CB_PC_SCAMBIODIFF -> {
                    descrizione = "SCAMBIO CRYPTO DIFFERITO";
                    ModificaEffettuata=Crea_Trasferimenti(IDsTrans,descrizione,Note);
                    setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                    this.dispose();
                    return;
                }
                case CB_PC_SPESACARTA -> {
                    //Singolo : il valore in euro si sceglie nella finestra. Se non si conferma la finestra resta aperta
                    ModificaEffettuata=Crea_SpesaConCarta(IDsTrans,Note);
                    setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                    if (ModificaEffettuata) this.dispose();
                    return;
                }
                case CB_PC_DARENDITA -> {
                    descrizione = "TRASFERIMENTO A PIATTAFORMA";
                    dettaglio = "PTW - Trasferimento a Vault/Piattaforma a Rendita";
                    CreaMovimentiTrasferimentoA(IDTrans, descrizione, dettaglio, false, Note);
                    setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                    this.dispose();
                    return;
                }
                case CB_PC_LIQUIDAZIONEPRESTITO -> {
                    //Può essere un movimento multiplo
                    descrizione = "LIQUIDAZIONE PRESTITO";
                    dettaglio = CAMPO18_LIQUIDAZIONE_PRESTITO;
                    ClassificaMovimenti(IDsTrans,descrizione,dettaglio,Note,"",false);
                    //Le cripto messe a collaterale stanno sul sotto-wallet del collaterale: la liquidazione le riprende da lì
                    int DalCollaterale=0;
                    //In ordine cronologico (l'ordine della mappa): ciascuna prende quanto le precedenti hanno lasciato
                    java.util.TreeSet<String> InOrdine = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
                    InOrdine.addAll(IDsTrans);
                    for (String id : InOrdine) {
                        if (ScaricaLiquidazioneDalCollaterale(id) != null) DalCollaterale++;
                    }
                    ModificaEffettuata=true;
                    setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                    //Prestiti chiusi, interessi e debito estinto (Prestiti, D2 del 03/12 e D-P2 del 05/12/2026): con il debito la
                    //liquidazione chiude il prestito al suo valore, senza resta al valore di mercato
                    ChiediChiusure(InOrdine, this);
                    String Testo = "Modifiche effettuate, ricordarsi di Salvare! <br>(sezione Transazioni Crypto)";
                    if (DalCollaterale > 0) Testo = (DalCollaterale == 1 ? "La liquidazione riprende" : DalCollaterale + " liquidazioni riprendono")
                            + " le cripto dal collaterale bloccato del wallet, con due movimenti di sblocco nello stesso istante.<br><br>" + Testo;
                    Messaggi.SuccessMessage("Modifiche effettuate con successo.", Testo, this);
                    this.dispose();
                    return;
                }
                case CB_PC_RESTITUZIONEPRESTITO -> {
                    //Può essere un movimento multiplo. Realizza al valore del prestito che chiude, gli interessi al valore di mercato (Prestiti)
                    ClassificaMovimenti(IDsTrans,CAMPO5_RESTITUZIONE_PRESTITO,CAMPO18_RESTITUZIONE_PRESTITO,Note,"",false);
                    ModificaEffettuata=true;
                    setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                    //Quali prestiti chiude, interessi maturati e, con un'altra moneta, il debito estinto (D-P2, D-P4 del 05/12/2026)
                    ChiediChiusure(IDsTrans, this);
                    Messaggi.SuccessMessage("Modifiche effettuate con successo.", "Modifiche effettuate, ricordarsi di Salvare! <br>(sezione Transazioni Crypto)", this);
                    this.dispose();
                    return;
                }
                case CB_PC_VERSAMENTOPOSIZIONE -> {
                    ModificaEffettuata=ClassificaPosizione(IDTrans,Note);
                    setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                    if (ModificaEffettuata) this.dispose();
                    return;
                }
                case CB_PC_COLLATERALE -> {
                    descrizione = "BLOCCO COLLATERALE";
                    dettaglio = "PTW - Trasferimento a Collaterale";
                    CreaMovimentiTrasferimentoA(IDTrans, descrizione, dettaglio, true, Note);
                    setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                    this.dispose();
                    return;
                }

            }
                    }
setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));

    }//GEN-LAST:event_Bottone_OKActionPerformed

    
    /**
     * Ritiro da una posizione di liquidità (deposito) o versamento in una posizione aperta (prelievo): chiede la posizione e, per il
     * ritiro, la quota ({@link GUI_PosizioneLiquidita}) e classifica tutte le righe della transazione ({@link PosizioniLiquidita#ClassificaAMano}).
     * @return vero se ha classificato, o se ha comunque tolto la classificazione precedente della riga (modifica da salvare)
     */
    private boolean ClassificaPosizione(String ID, String Note) {
        GUI_PosizioneLiquidita.Scelta s = GUI_PosizioneLiquidita.Chiedi(ID, this);
        if (s == null) return false;
        //Come le altre classificazioni: la riga già classificata (trasferimento, reward...) torna prima com'era all'importazione,
        //altrimenti la controparte resterebbe con un [20] verso un ID sparito e l'annullamento rimetterebbe la vecchia classificazione
        String[] Scelta = MappaCryptoWallet.get(ID);
        String IDRipristinato = ID;
        boolean Ripristinata = Scelta != null && (!Scelta[18].isBlank() || !Scelta[20].isBlank());
        if (Ripristinata) {
            Set<String> Ripristinati = PulisciMovimentiAssociati(new HashSet<>(Set.of(ID)));
            if (!Ripristinati.isEmpty()) IDRipristinato = Ripristinati.iterator().next();
        }
        int n;
        try {
            n = PosizioniLiquidita.ClassificaAMano(IDRipristinato, s.Posizione(), s.Valore(), s.Fonte(), Note, MappaCryptoWallet);
        } catch (IllegalStateException ex) {
            //ID nuovi esauriti: PosizioniLiquidita.Scrivi ha già rimesso le righe com'erano
            LoggerGC.ScriviErrore(ex);
            n = 0;
        }
        if (n == 0) {
            Messaggi.WarningMessage("Classificazione non riuscita",
                    "I movimenti della transazione non si possono classificare così.<br>"
                    + "Per un ritiro servono depositi di token, per un versamento prelievi di token, tutti ancora da classificare."
                    + (Ripristinata ? "<br>La classificazione precedente del movimento è stata tolta." : ""), this);
            //Il ripristino della vecchia classificazione è comunque una modifica da salvare
            return Ripristinata;
        }
        Messaggi.SuccessMessage("Modifiche effettuate con successo.", "Modifiche effettuate, ricordarsi di Salvare! <br>(sezione Transazioni Crypto)", this);
        return true;
    }

    private Set<String> PulisciMovimentiAssociati(Set<String> IDsTr){
     Map<String,String[]> PartiCoinvolte=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
              
        //Pulisco i vecchi movimenti
        for(String id:IDsTr){
            String att[] = MappaCryptoWallet.get(id);
            String PartiMovimento[] = (id + "," + att[20]).split(",");
            PartiCoinvolte.put(id,PartiMovimento);
        }
        
        return RiportaTransazioniASituazioneIniziale(PartiCoinvolte);
    }
    
    private boolean Crea_Reward(Set<String> IDsTr, String Note) {
        //Può essere un movimento multiplo
        /*   Map<String,String[]> PartiCoinvolte=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
              
        //Pulisco i vecchi movimenti
        for(String id:IDsTr){
            String att[] = MappaCryptoWallet.get(id);
            String PartiMovimento[] = (id + "," + att[20]).split(",");
            PartiCoinvolte.put(id,PartiMovimento);
        }*/

        //Se scelgo il caso 1 faccio scegliere che tipo di reward voglio
        String descrizione;
        String dettaglio = "DAI - Airdrop,Cashback,Rewards etc.. ";

        AppDialog.DialogResult result = AppDialog.builder(this)
                .windowTitle("Classificazione del movimento")
                .bodyTitle("Tipo di provento")
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.INFO)
                .message("Decidi a quale tipologia di provento appartiene il movimento di deposito.")
                .details("Come vuoi classificare il movimento?")
                .action(AppDialog.DialogAction.builder("cancel", "Annulla")
                        .role(AppDialog.ActionRole.NEUTRAL)
                        .build())
                .action(AppDialog.DialogAction.builder("REWARD", "REWARD")
                        .role(AppDialog.ActionRole.NEUTRAL)
                        .build())
                .action(AppDialog.DialogAction.builder("STAKING REWARD", "STAKING REWARD")
                        .role(AppDialog.ActionRole.NEUTRAL)
                        .build())
                .action(AppDialog.DialogAction.builder("EARN", "EARN")
                        .role(AppDialog.ActionRole.NEUTRAL)
                        .build())
                .action(AppDialog.DialogAction.builder("CASHBACK", "CASHBACK")
                        .role(AppDialog.ActionRole.NEUTRAL)
                        .build())
                .action(AppDialog.DialogAction.builder("AIRDROP", "AIRDROP")
                        .role(AppDialog.ActionRole.NEUTRAL)
                        .build())
                .showDialog();

        if (result == null || result.isAction("cancel") || result.getActionId() == null) {
            return false;
        }
        descrizione = result.getActionId();

        ClassificaMovimenti(IDsTr, descrizione, dettaglio, Note, "", false);

        //FASE 2 :  CONTROLLO SE CI SONO MOVIMENTI ANALOGHI SULLA CHAIN
        if (IDsTr.size() == 1) {//La faccio solo se seleziono il singolo movimento
            //Se effettuo una scelta valida controllo se è un movimento in defi
            //Qualora lo fosse e trovo movimenti identici chiedo se si vuole classificare anche tutti gli altri movimenti allo stesso modo
            //Se rispondo si li faccio tutti
            //FASE 1: recupero tutti i movimenti con la stessa moneta e stesso contratto
            String IDSingolo = IDsTr.toArray()[0].toString();
            String attuale[] = MappaCryptoWallet.get(IDSingolo);
            String Moneta = attuale[11];
            String AddressMoneta = attuale[28];
            String AddressContratto = null;
            if (attuale.length > 30) {
                AddressContratto = attuale[30];
            }
            ArrayList<String> ListaIDMovimentiUguali = new ArrayList<>();
            //for (String[] v : MappaCryptoWallet.values()) {
            for (String IDnc : Principale_DepositiPrelievi.IDPresenti(Principale.DepositiPrelieviDaCategorizzare, MappaCryptoWallet)) {
                String v[] = MappaCryptoWallet.get(IDnc);
                //considero solo i movimenti che hanno l'address del contratto in memoria
                //perchè a me interessa trovare i movimenti dello stesso tipo e l'unica è basarsi sul contratto
                if (v.length > 30) {
                    String AddContratto = v[30];
                    if (AddressContratto != null && AddContratto != null
                            && !AddressContratto.isBlank() && !AddContratto.isBlank()
                            && AddressContratto.equalsIgnoreCase(AddContratto)
                            && !v[0].equals(IDSingolo)
                            && v[0].split("_")[4].equalsIgnoreCase("DC")
                            && v[11].equals(Moneta)
                            && v[28].equals(AddressMoneta)
                            && v[18].isBlank()) {//questo serve per trovare solo i movimenti non ancora classificati

                        //Sotto questa if ci sono tutti i movimenti di deposito
                        //che riguardano la stessa moneta e lo stesso contratto
                        ListaIDMovimentiUguali.add(v[0]);
                    }

                }
            }
            //boolean TuttiiMovimenti = false;
            if (!ListaIDMovimentiUguali.isEmpty()) {
                String message = "Sono stati trovati altri " + ListaIDMovimentiUguali.size()
                        + " movimenti analoghi non ancora classificati.";
                String details = "Vuoi applicare la stessa classificazione anche agli altri movimenti simili?";

                result = AppDialog.builder(this)
                        .windowTitle("Classificazione movimenti multipli")
                        .bodyTitle("Applicare la stessa classificazione")
                        .showTitleInBody(true)
                        .theme()
                        .type(AppDialog.DialogType.WARNING)
                        .message(message)
                        .details(details)
                        .action(AppDialog.DialogAction.builder("no", "No")
                                .role(AppDialog.ActionRole.SECONDARY)
                                .build())
                        .action(AppDialog.DialogAction.builder("yes", "Sì")
                                .role(AppDialog.ActionRole.PRIMARY)
                                .build())
                        .showDialog();

                if (result != null && "yes".equals(result.getActionId())) {
                    for (String idMov : ListaIDMovimentiUguali) {
                        String[] mov = MappaCryptoWallet.get(idMov);
                        mov[5] = descrizione;
                        mov[18] = dettaglio;
                        mov[20] = "";
                        mov[21] = Note;
                        MappaCryptoWallet.put(idMov, mov);
                    }
                }
            }
        }

        Messaggi.SuccessMessage("Modifiche effettuate con successo.", "Modifiche effettuate, ricordarsi di Salvare! <br>(sezione Transazioni Crypto)", this);

        return true;
    }
    
    /**
     * Classifica i movimenti indicati come cash out o come commissione (scelta chiesta all'utente),
     * assegnando il dettaglio {@code "PCO - Cashout, acquisti con crypto etc.. (plusvalenza)"}.
     * <p>
     * Se la scelta è il cash out ed è stato selezionato un singolo movimento DeFi (con rete, address
     * del token uscito e address della controparte valorizzati), cerca fra i prelievi non ancora
     * classificati quelli analoghi — stessa rete, stesso token uscito, stesso address controparte e
     * stessa causale originale — e, previa conferma dell'utente, applica anche a questi la stessa
     * classificazione (come già avviene per i trasferimenti a vault/piattaforma e per le reward).
     * @param IDsTr insieme degli ID dei movimenti di prelievo da classificare
     * @param Note note testuali da assegnare ai movimenti classificati
     * @return {@code true} se la classificazione è stata effettuata, {@code false} se l'utente ha annullato
     */
    private boolean Crea_CashoutCommissioni(Set<String> IDsTr, String Note) {
        //Può essere un movimento multiplo

        String descrizione;
        String dettaglio = "PCO - Cashout, acquisti con crypto etc.. (plusvalenza)";

        AppDialog.DialogResult result = AppDialog.builder(this)
                .windowTitle("Classificazione del movimento")
                .bodyTitle("Tipo di provento")
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.INFO)
                .message("Decidi a quale tipologia appartiene il movimento di prelievo.")
                .details("Come vuoi classificare il movimento?")
                .action(AppDialog.DialogAction.builder("cancel", "Annulla")
                        .role(AppDialog.ActionRole.SECONDARY)
                        .build())
                .action(AppDialog.DialogAction.builder("CASH OUT", "CASH OUT")
                        .role(AppDialog.ActionRole.NEUTRAL)
                        .build())
                .action(AppDialog.DialogAction.builder("COMMISSIONI", "COMMISSIONI")
                        .role(AppDialog.ActionRole.NEUTRAL)
                        .build())
                .showDialog();

        if (result == null) {
            return false;
        }

        String actionId = result.getActionId();
        if (actionId == null || "cancel".equals(actionId)) {
            return false;
        }

        descrizione = actionId;

        ClassificaMovimenti(IDsTr, descrizione, dettaglio, Note, "", false);

        //FASE 2 :  CONTROLLO SE CI SONO MOVIMENTI ANALOGHI SULLA CHAIN
        //Lo faccio solo per il cash out (non per le commissioni) e solo se ho selezionato un singolo movimento
        if ("CASH OUT".equals(descrizione) && IDsTr.size() == 1) {
            //Se il movimento è un movimento defi (ha rete, address del token uscito e address della controparte)
            //cerco tutti i prelievi non ancora classificati che riguardano lo stesso token, la stessa controparte
            //e la stessa causale originale e chiedo se voglio classificarli allo stesso modo
            String IDSingolo = IDsTr.toArray()[0].toString();
            String attuale[] = MappaCryptoWallet.get(IDSingolo);
            if (attuale != null && attuale.length > 34) {
                String Rete = Funzioni.TrovaReteDaIMovimento(attuale);
                String Moneta = attuale[8];
                String AddressMoneta = attuale[26];
                String AddressControparte = attuale[30];
                String CausaleOriginale = attuale[7];

                if (Rete != null && !Rete.isBlank()
                        && AddressMoneta != null && !AddressMoneta.isBlank()
                        && AddressControparte != null && !AddressControparte.isBlank()) {

                    ArrayList<String> ListaIDMovimentiUguali = new ArrayList<>();
                    for (String IDnc : Principale_DepositiPrelievi.IDPresenti(Principale.DepositiPrelieviDaCategorizzare, MappaCryptoWallet)) {
                        String v[] = MappaCryptoWallet.get(IDnc);
                        if (v == null || v.length <= 34) continue;
                        if (!v[0].equals(IDSingolo)
                                && v[0].split("_")[4].equalsIgnoreCase("PC")
                                && v[18].isBlank()//questo serve per trovare solo i movimenti non ancora classificati
                                && v[8].equals(Moneta)
                                && v[26].equalsIgnoreCase(AddressMoneta)
                                && v[30].equalsIgnoreCase(AddressControparte)
                                && v[7].equalsIgnoreCase(CausaleOriginale)) {

                            //Controllo la rete per ultimo perchè è il controllo più oneroso
                            //(lo stesso address di contratto su reti diverse è un token diverso)
                            String ReteMov = Funzioni.TrovaReteDaIMovimento(v);
                            if (ReteMov != null && ReteMov.equalsIgnoreCase(Rete)) {
                                //Sotto questa if ci sono tutti i movimenti di prelievo non classificati
                                //che riguardano lo stesso token, la stessa controparte e la stessa causale originale
                                ListaIDMovimentiUguali.add(v[0]);
                            }
                        }
                    }

                    if (!ListaIDMovimentiUguali.isEmpty()) {
                        String message = "Sono stati trovati altri " + ListaIDMovimentiUguali.size()
                                + " prelievi analoghi non ancora classificati (stesso token, stessa controparte e stessa causale originale).";
                        String details = "Vuoi classificare come cash out anche gli altri movimenti simili?";

                        result = AppDialog.builder(this)
                                .windowTitle("Classificazione movimenti multipli")
                                .bodyTitle("Applicare la stessa classificazione")
                                .showTitleInBody(true)
                                .theme()
                                .type(AppDialog.DialogType.WARNING)
                                .message(message)
                                .details(details)
                                .action(AppDialog.DialogAction.builder("no", "No")
                                        .role(AppDialog.ActionRole.SECONDARY)
                                        .build())
                                .action(AppDialog.DialogAction.builder("yes", "Sì")
                                        .role(AppDialog.ActionRole.PRIMARY)
                                        .build())
                                .showDialog();

                        if (result != null && "yes".equals(result.getActionId())) {
                            for (String idMov : ListaIDMovimentiUguali) {
                                String[] mov = MappaCryptoWallet.get(idMov);
                                mov[5] = descrizione;
                                mov[17] = "";
                                mov[18] = dettaglio;
                                mov[19] = "";
                                mov[20] = "";
                                mov[21] = Note;
                                MappaCryptoWallet.put(idMov, mov);
                            }
                        }
                    }
                }
            }
        }

        Messaggi.SuccessMessage("Modifiche effettuate con successo.", "Modifiche effettuate, ricordarsi di Salvare! <br>(sezione Transazioni Crypto)", this);

        return true;
    }
     
    private boolean Crea_DonazioneFurto(Set<String> IDsTr, String Note) {
        //Può essere un movimento multiplo
        //può essere un movimento multiplo
        //descrizione = "PRELIEVO CRYPTO (tolgo dai calcoli)";
        // dettaglio = "PWN - Tolgo dai calcoli delle medie (no plusvalenza)";
        String descrizione;
        String dettaglio;

        AppDialog.DialogResult result = AppDialog.builder(this)
                .windowTitle("Classificazione del movimento")
                .bodyTitle("Tipo di movimento")
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.WARNING)
                .message("Scegli come classificare il movimento.")
                .details("Opzioni disponibili: furto, donazione o burn.")
                .action(AppDialog.DialogAction.builder("cancel", "Annulla")
                        .role(AppDialog.ActionRole.SECONDARY)
                        .build())
                .action(AppDialog.DialogAction.builder("furto", "FURTO")
                        .role(AppDialog.ActionRole.NEUTRAL)
                        .build())
                .action(AppDialog.DialogAction.builder("donazione", "DONAZIONE")
                        .role(AppDialog.ActionRole.NEUTRAL)
                        .build())
                .action(AppDialog.DialogAction.builder("burn", "BURN")
                        .role(AppDialog.ActionRole.NEUTRAL)
                        .build())
                .showDialog();

        if (result == null) {
            return false;
        }

        String actionId = result.getActionId();
        if (actionId == null || "cancel".equals(actionId)) {
            return false;
        }

        switch (actionId) {
            case "furto" -> {
                descrizione = "FURTO";
                dettaglio = "PWN - Furto";
            }
            case "donazione" -> {
                descrizione = "DONAZIONE";
                dettaglio = "PWN - Donazione";
            }
            case "burn" -> {
                descrizione = "BURN";
                dettaglio = "PWN - Burn";
            }
            default -> {
                return false;
            }
        }

        ClassificaMovimenti(IDsTr, descrizione, dettaglio, Note, "", false);

        Messaggi.SuccessMessage("Modifiche effettuate con successo.", "Modifiche effettuate, ricordarsi di Salvare! <br>(sezione Transazioni Crypto)", this);

        return true;
    }
     
     private boolean Crea_Trasferimenti(Set<String> IDsTr, String descrizione,String Note) {
        if (Tabella_MovimentiAbbinati.getSelectedRow() >= 0&&IDsTr.size()==1) {
                    
                    int rigaselezionata = Tabella_MovimentiAbbinati.getSelectedRow();
                    String IDTransazioneControparte = Tabella_MovimentiAbbinati.getValueAt(rigaselezionata, 0).toString();
                    //devo aggiungere che dettaglioTrasferimento deve essere vuoto!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!
                    String attualeControparte[] = MappaCryptoWallet.get(IDTransazioneControparte);
                    String IDPrelievo;
                    String IDDeposito;
                    //se il movimento selezionato non è associato a nulla alloro lo associo, altrimenti faccio uscire un messaggio di errore
                    if (attualeControparte[20].equalsIgnoreCase("")) {

                        //Giroconto FIAT : un deposito più alto del prelievo diventerebbe una reward in euro
                        //(CreaMovimentiTrasferimentosuWalletProprio, caso "Qta prelievo minore"), che non ha senso.
                        //La differenza opposta resta ammessa : è la commissione del bonifico, in euro.
                        String idSelezionato = IDsTr.toArray()[0].toString();
                        if (isFiat(idSelezionato) && !QtaGirocontoFiatAmmessa(
                                isPrelievo(idSelezionato) ? idSelezionato : IDTransazioneControparte,
                                isPrelievo(idSelezionato) ? IDTransazioneControparte : idSelezionato)) {
                            Messaggi.WarningMessage("Attenzione richiesta!",
                                    "L'importo depositato è più alto di quello prelevato.<br>"
                                    + "Un giroconto FIAT può avere solo una commissione, non un importo in più.", this);
                            return false;
                        }

                        //Scambio differito fra la stessa moneta: la permuterebbe con se stessa, e con il deposito prima del prelievo
                        //le monete cedute sarebbero quelle ricevute con il deposito (saldo negativo e LiFo mancante). Si rifiuta prima di
                        //toccare i movimenti. Solo qui, nella classificazione a mano: gli abbinamenti automatici non lo fanno già
                        //(Dual Investment a moneta uguale ha la sua forma) e la riparazione degli scambi esistenti non va bloccata
                        if (descrizione.equalsIgnoreCase("SCAMBIO CRYPTO DIFFERITO")) {
                            String[] prelievo = MappaCryptoWallet.get(isPrelievo(idSelezionato) ? idSelezionato : IDTransazioneControparte);
                            String[] deposito = MappaCryptoWallet.get(isPrelievo(idSelezionato) ? IDTransazioneControparte : idSelezionato);
                            if (StessaMonetaScambioDifferito(prelievo, deposito)) {
                                Messaggi.WarningMessage("Scambio differito non possibile",
                                        "Il prelievo e il deposito sono della stessa moneta (" + Principale_FiltriMovimenti.EscapeHtml(prelievo[8].trim()) + "):<br>"
                                        + "uno scambio differito permuterebbe la moneta con se stessa.<br>"
                                        + "I due movimenti non sono stati abbinati.", this);
                                return false;
                            }
                        }

                        //Se arrivo qua vuol dire che posso pulire il movimento
                        IDsTr=PulisciMovimentiAssociati(IDsTr);
                        String id=IDsTr.toArray()[0].toString();
                        String attuale[] = MappaCryptoWallet.get(id);

                        if (!isPrelievo(id)) {
                            // tipoControparte = "PTW - Trasferimento tra Wallet di proprietà (no plusvalenza)";
                            IDDeposito = id;
                            IDPrelievo = IDTransazioneControparte;
                            //creo movimento di commissione etc
                            if (descrizione.equalsIgnoreCase("TRASFERIMENTO TRA WALLET")) {
                                CreaMovimentiTrasferimentosuWalletProprio(IDPrelievo, IDDeposito);
                            } else if (descrizione.equalsIgnoreCase("SCAMBIO CRYPTO DIFFERITO")) {
                                if (!CreaMovimentiScambioCryptoDifferito(IDPrelievo, IDDeposito)) return ScambioDifferitoNonCreato();

                            }
                        } else {
                            IDDeposito = IDTransazioneControparte;
                            IDPrelievo = id;
                            //creo movimento di commissione e valori
                            if (descrizione.equalsIgnoreCase("TRASFERIMENTO TRA WALLET")) {
                                CreaMovimentiTrasferimentosuWalletProprio(IDPrelievo, IDDeposito);
                            } else if (descrizione.equalsIgnoreCase("SCAMBIO CRYPTO DIFFERITO")) {
                                if (!CreaMovimentiScambioCryptoDifferito(IDPrelievo, IDDeposito)) return ScambioDifferitoNonCreato();

                            }

                        }
                        attuale[21] = Note;

        Messaggi.SuccessMessage("Modifiche effettuate con successo.", "Modifiche effettuate, ricordarsi di Salvare! <br>(sezione Transazioni Crypto)", this);

                        return true;

                    } else {
        Messaggi.WarningMessage("Attenzione richiesta!", 
                "Il movimento selezionato dalla tabella è già abbinato ad un altro movimento!<br>"
                + "Scegliere altro movimento oppure disabbinare dal movimento precedentemente associato e ripetere la procedura.", this);

                        return false;
                    }
                } else {
        Messaggi.WarningMessage("Attenzione richiesta!", 
                "Per questo tipo di movimentazione è obbligatorio selezionare il movimento corrispondente nella tabella!", this);
                    return false;
                }
    }
    
    
    /** Avviso per uno scambio differito non creato (nessun ID univoco disponibile): i movimenti restano com'erano. */
    private boolean ScambioDifferitoNonCreato() {
        Messaggi.WarningMessage("Scambio differito non creato",
                "Non è stato possibile generare gli identificativi dei movimenti dello scambio.<br>"
                + "I due movimenti non sono stati abbinati, i dettagli sono nel log.", this);
        return false;
    }

    /**
     * Vero se prelievo e deposito sono della stessa moneta, quindi uno scambio differito fra i due non si può fare. Stessa moneta
     * vuol dire stesso nome ({@code [8]} del prelievo e {@code [11]} del deposito), anche con address diversi: il nome è la
     * chiave della pila LIFO, quindi due contratti con lo stesso nome finiscono comunque sulla stessa pila.
     *
     * <p>Lo scambio differito fra la stessa moneta permuterebbe la moneta con se stessa, e con il deposito prima del prelievo
     * (forma con il token {@code X.DA_CONSEGNARE}) le monete cedute dallo scambio sarebbero proprio quelle che il deposito porta,
     * che nel giro sono il risultato dello scambio: saldo negativo e LiFo mancante nello stesso istante.
     */
    static boolean StessaMonetaScambioDifferito(String[] Prelievo, String[] Deposito) {
        if (Prelievo == null || Deposito == null) return false;
        String MonetaUscita = Prelievo[8] == null ? "" : Prelievo[8].trim();
        String MonetaEntrata = Deposito[11] == null ? "" : Deposito[11].trim();
        return !MonetaUscita.isEmpty() && MonetaUscita.equals(MonetaEntrata);
    }

    /** Vero se il deposito del giroconto FIAT non supera il prelievo (al più ne manca la commissione). */
    static boolean QtaGirocontoFiatAmmessa(String IDPrelievo, String IDDeposito) {
        String[] prelievo = MappaCryptoWallet.get(IDPrelievo);
        String[] deposito = MappaCryptoWallet.get(IDDeposito);
        return new BigDecimal(deposito[13]).abs().compareTo(new BigDecimal(prelievo[10]).abs()) <= 0;
    }

    /** Vero se il valore è un numero maggiore di zero (il valore di un movimento non prezzato è vuoto o zero). */
    static boolean ValorePositivo(String valore) {
        if (valore == null || !Principale.Funzioni_isNumeric(valore.trim(), false)) return false;
        return new BigDecimal(valore.trim()).signum() > 0;
    }

    /**
     * Chiede per ogni restituzione o liquidazione indicata quali prestiti chiude, gli interessi maturati e, se serve, il debito
     * estinto ({@link GUI_ChiusuraPrestito}, decisioni D-P2 e D-P4 del 05/12/2026). In ordine cronologico, così la proposta di
     * ognuna tiene conto delle precedenti. Con "usa le proposte per le altre righe" le successive prendono la proposta senza
     * finestra. Le chiusure di AAVE classificate da sole non si chiedono.
     *
     * @return vero se almeno una riga è cambiata
     */
    static boolean ChiediChiusure(java.util.Collection<String> IDs, java.awt.Window Owner) {
        java.util.TreeSet<String> Ordinati = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        Ordinati.addAll(IDs);
        java.util.List<String> InOrdine = new java.util.ArrayList<>();
        for (String id : Ordinati) {
            if (GUI_ChiusuraPrestito.DaChiedere(Principale.MappaCryptoWallet.get(id))) InOrdine.add(id);
        }
        boolean Modificato = false, Proposte = false;
        for (int i = 0; i < InOrdine.size(); i++) {
            String id = InOrdine.get(i);
            if (Proposte) {
                if (GUI_ChiusuraPrestito.ApplicaProposta(id)) Modificato = true;
                continue;
            }
            GUI_ChiusuraPrestito.Risposta r = GUI_ChiusuraPrestito.Chiedi(id, Owner, InOrdine.size() - i - 1);
            if (r.Esito() != GUI_ChiusuraPrestito.Esito.ANNULLATO) Modificato = true;
            if (r.ProposteAlleRestanti()) Proposte = true;
        }
        return Modificato;
    }

    /**
     * Chiede un importo in euro. Ritorna il testo con il punto decimale, o {@code null} se l'utente annulla o lascia vuoto.
     * La validità del numero la controlla il chiamante.
     */
    private String ChiediValore(String messaggio, String proposto) {
        AppDialog.DialogResult inputResult = AppDialog.builder(this)
                .windowTitle("Valore del movimento")
                .bodyTitle("Inserimento importo")
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.INFO)
                .message(messaggio)
                .inputField(proposto, proposto)
                .inputColumns(18)
                .action(AppDialog.DialogAction.builder("cancel", "Annulla")
                        .role(AppDialog.ActionRole.SECONDARY)
                        .build())
                .action(AppDialog.DialogAction.builder("confirm", "Conferma")
                        .role(AppDialog.ActionRole.PRIMARY)
                        .build())
                .showDialog();
        if (inputResult == null) return null;
        String inputActionId = inputResult.getActionId();
        if (inputActionId == null || "cancel".equals(inputActionId)) return null;
        String m = inputResult.getInputValue();
        if (m == null || m.trim().isBlank()) return null;
        //sostituisco le virgole con i punti per la separazione corretta dei decimali
        return m.trim().replace(",", ".").trim();
    }

    private boolean Crea_Acquisto(Set<String> IDsTr, String Note, String Tipologia) {
        boolean ritorno = false;
        for (String id : IDsTr) {
            Set<String> IDSetSingolo = new HashSet<>();
            IDSetSingolo.add(id);

            String[] attuale = MappaCryptoWallet.get(id);

            String descrizione;
            String dettaglio;
            String promptValore;
            String m = attuale[15];

            if (Tipologia.equals(CB_DC_PRESTITO)) {
                descrizione = "PRESTITO";
                dettaglio = CAMPO18_PRESTITO;
                //Il valore del movimento diventa il costo di carico senza domande. Se manca o è zero (token non prezzato)
                //lo si chiede: prima la classificazione falliva con «numero non valido» o caricava i fondi a costo zero
                if (!ValorePositivo(m)) {
                    m = ChiediValore("Il movimento non ha un valore in euro.<br>Indica il valore dei fondi ricevuti in prestito:",
                            m == null ? "" : m);
                    if (m == null) return ritorno;
                }
            } else {
                AppDialog.DialogResult sceltaTipo = AppDialog.builder(this)
                        .windowTitle("Classificazione del movimento")
                        .bodyTitle("Tipo di movimento")
                        .showTitleInBody(true)
                        .theme()
                        .type(AppDialog.DialogType.INFO)
                        .message("Scegli come classificare il movimento di deposito.")
                        .details("Opzioni disponibili: acquisto crypto oppure donazione.")
                        .action(AppDialog.DialogAction.builder("cancel", "Annulla")
                                .role(AppDialog.ActionRole.SECONDARY)
                                .build())
                        .action(AppDialog.DialogAction.builder("acquisto-crypto", "ACQUISTO CRYPTO")
                                .role(AppDialog.ActionRole.NEUTRAL)
                                .build())
                        .action(AppDialog.DialogAction.builder("donazione", "DONAZIONE")
                                .role(AppDialog.ActionRole.NEUTRAL)
                                .build())
                        .showDialog();

                if (sceltaTipo == null) {
                    return false;
                }

                String actionId = sceltaTipo.getActionId();
                if (actionId == null || "cancel".equals(actionId)) {
                    return false;
                }

                switch (actionId) {
                    case "acquisto-crypto" -> {
                        descrizione = "ACQUISTO CRYPTO";
                        dettaglio = "DAC - Acquisto Crypto";
                        promptValore = "Indica il valore di acquisto corretto in Euro:";
                    }
                    case "donazione" -> {
                        descrizione = "DONAZIONE";
                        dettaglio = "DDO - Donazione";
                        promptValore = "Indica il costo di carico della donazione ricevuta:";
                    }
                    default -> {
                        return false;
                    }
                }

                m = ChiediValore(promptValore, attuale[15]);
                if (m == null) {
                    return false;
                }
            }
        
            if (Principale.Funzioni_isNumeric(m, false)) {
                //Se trovo un prezzo vecchio in 35 significa che sto ricodificando lo stesso movimento
                //A questo punto prima di andare avanti ripristino la situazione orginale
                /*     if (attuale[35]!=null&&!attuale[35].isBlank()){
                                    attuale[15]=attuale[35];
                                    attuale[35]="";
                                }
                                String PrzVecchio = attuale[15];*/
                //attuale[15] = m;
                m = new BigDecimal(m).setScale(2, RoundingMode.HALF_UP).toPlainString();
                String NuovoPrezzo = m;
                ClassificaMovimenti(IDSetSingolo, descrizione, dettaglio, Note, NuovoPrezzo, false);
                ritorno = true;
            } else {
                Messaggi.WarningMessage("Numero non valido",
                        "Attenzione, " + m + " non è un numero valido!", this);
            }
        }

        return ritorno;
    }
    
    /**
     * Classifica un deposito come annullo di una spesa con carta : il pagamento resta com'è (cashout, realizza al suo
     * valore) e il token riaccreditato entra come un acquisto ({@code DAC}), a costo di carico pari al valore del
     * pagamento, quindi senza plusvalenza. Il pagamento si sceglie nella tabella; senza pagamento il costo proposto è
     * il valore del deposito (prezzo di mercato). Il costo si può correggere prima di confermare.
     * <p>Con un pagamento scelto i due movimenti si citano a vicenda in {@code [20]} (solo informativo : il motore
     * legge {@code [20]} soltanto per i trasferimenti). Annullare la classificazione del rimborso scioglie il legame
     * senza toccare il pagamento ({@link #RiportaTransazioniASituazioneIniziale(String[], String)}).
     * @return {@code true} se il movimento è stato classificato
     */
    private boolean Crea_AnnulloSpesaCarta(Set<String> IDsTr, String Note) {
        if (IDsTr.size() != 1) return false;
        String id = IDsTr.iterator().next();
        String[] rimborso = MappaCryptoWallet.get(id);
        String[] pagamento = null;
        int riga = Tabella_MovimentiAbbinati.getSelectedRow();
        if (riga >= 0) {
            String IDPagamento = Tabella_MovimentiAbbinati.getValueAt(riga, 0).toString();
            pagamento = MappaCryptoWallet.get(IDPagamento);
            if (pagamento == null || !PagamentoAbbinabileAnnullo(rimborso, pagamento, Long.MAX_VALUE / 4)) {
                Messaggi.WarningMessage("Attenzione richiesta!",
                        "Il movimento selezionato dalla tabella è già abbinato ad un altro movimento o non è più un pagamento valido!<br>"
                        + "Scegliere altro movimento oppure disabbinare dal movimento precedentemente associato e ripetere la procedura.", this);
                return false;
            }
        }
        String proposto = ValoreProposto_AnnulloSpesaCarta(rimborso, pagamento);
        String NuovoPrezzo = ChiediValoreEuro("Costo di carico del rimborso", pagamento != null
                ? "Indica il costo di carico in Euro del token riaccreditato (proposto il valore del pagamento):"
                : "Nessun pagamento selezionato. Indica il costo di carico in Euro del token riaccreditato (proposto il valore al momento del rimborso):",
                proposto);
        if (NuovoPrezzo == null) return false;
        Set<String> IDSetSingolo = new HashSet<>();
        IDSetSingolo.add(id);
        ClassificaMovimenti(IDSetSingolo, CAMPO5_ANNULLO_SPESA_CARTA, CAMPO18_ANNULLO_SPESA_CARTA, Note, NuovoPrezzo, false);
        //ClassificaMovimenti azzera [20] : il legame si scrive dopo, in tutti e due i versi
        if (pagamento != null) {
            AbbinaAnnulloSpesaCarta(MappaCryptoWallet.get(id), pagamento);
        }
        return true;
    }

    /**
     * Classifica un prelievo come spesa con carta : un cashout ({@code PCO}, quindi con plusvalenza o minusvalenza) con il
     * nome suo. Si sceglie il valore in euro della spesa, proposto quello calcolato per la transazione, e il valore
     * scelto sostituisce quello della transazione (l'originale resta in {@code [35]}, come per l'acquisto manuale).
     * @return {@code true} se il movimento è stato classificato
     */
    private boolean Crea_SpesaConCarta(Set<String> IDsTr, String Note) {
        if (IDsTr.size() != 1) return false;
        String id = IDsTr.iterator().next();
        String[] attuale = MappaCryptoWallet.get(id);
        String NuovoPrezzo = ChiediValoreEuro("Valore della spesa con carta",
                "Indica il valore in Euro della spesa con carta (proposto il valore calcolato della transazione):",
                ValoreOriginale(attuale));
        if (NuovoPrezzo == null) return false;
        Set<String> IDSetSingolo = new HashSet<>();
        IDSetSingolo.add(id);
        ClassificaMovimenti(IDSetSingolo, MovimentiCrypto.CAMPO5_SPESA_CON_CARTA, MovimentiCrypto.CAMPO18_SPESA_CON_CARTA, Note, NuovoPrezzo, false);
        return true;
    }

    /**
     * Il valore in euro che il programma ha calcolato per un movimento : se è già stato classificato con un valore
     * scelto dall'utente, quello originale che la classificazione ha messo da parte in {@code [35]}.
     * @return il valore, a due decimali e senza segno
     */
    static String ValoreOriginale(String[] v) {
        String Proprio = v[35] != null && !v[35].isBlank() ? v[35] : v[15];
        try {
            return new BigDecimal(Proprio.trim()).abs().setScale(2, RoundingMode.HALF_UP).toPlainString();
        } catch (NumberFormatException | NullPointerException e) {
            //Un movimento senza valore: si propone zero e lo si scrive a mano
            return "0.00";
        }
    }

    /**
     * Un importo in euro scritto dall'utente (virgola o punto decimale), a due decimali.
     * @return l'importo, o {@code null} se il testo è vuoto, non è un numero o è negativo
     */
    static String NormalizzaValoreEuro(String testo) {
        if (testo == null || testo.isBlank()) return null;
        try {
            BigDecimal b = new BigDecimal(testo.replace(",", ".").trim());
            if (b.signum() < 0) return null;
            return b.setScale(2, RoundingMode.HALF_UP).toPlainString();
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Chiede un importo in euro con una casella di testo (virgola o punto decimale).
     * @return l'importo normalizzato a due decimali, o {@code null} se si annulla o il testo non è un numero
     */
    private String ChiediValoreEuro(String titolo, String messaggio, String proposto) {
        AppDialog.DialogResult inputResult = AppDialog.builder(this)
                .windowTitle("Valore del movimento")
                .bodyTitle(titolo)
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.INFO)
                .message(messaggio)
                .inputField(proposto, proposto)
                .inputColumns(18)
                .action(AppDialog.DialogAction.builder("cancel", "Annulla")
                        .role(AppDialog.ActionRole.SECONDARY)
                        .build())
                .action(AppDialog.DialogAction.builder("confirm", "Conferma")
                        .role(AppDialog.ActionRole.PRIMARY)
                        .build())
                .showDialog();
        if (inputResult == null || inputResult.getActionId() == null || "cancel".equals(inputResult.getActionId())) return null;
        String m = inputResult.getInputValue();
        if (m == null || m.isBlank()) return null;
        String Valore = NormalizzaValoreEuro(m);
        if (Valore == null) {
            Messaggi.WarningMessage("Numero non valido", "Attenzione, " + m.trim() + " non è un importo valido!<br>"
                    + "Serve un numero uguale o maggiore di zero.", this);
        }
        return Valore;
    }

    /** Scrive il legame simmetrico {@code [20]} fra il rimborso e il pagamento che annulla. */
    static void AbbinaAnnulloSpesaCarta(String[] rimborso, String[] pagamento) {
        rimborso[20] = pagamento[0];
        pagamento[20] = rimborso[0];
    }

    /**
     * Applica la classificazione scelta dall'utente (descrizione, dettaglio, note, eventuale nuovo
     * prezzo) a tutti i movimenti indicati e ai loro movimenti associati (ripuliti prima tramite
     * {@link #PulisciMovimentiAssociati(Set)}). Se il dettaglio è una donazione ({@code "DDO"}) il
     * nuovo prezzo viene registrato solo come costo di carico senza alterare il valore della
     * transazione; altrimenti sostituisce il valore della transazione, salvando il precedente in
     * campo 35.
     * @param IDsTr insieme degli ID dei movimenti da classificare
     * @param descrizione descrizione da assegnare; se vuota viene dedotta automaticamente dal tipo di movimento
     * @param dettaglio codice di dettaglio/categoria da assegnare
     * @param Note note testuali da assegnare
     * @param NuovoPrezzo nuovo prezzo/valore da applicare, o stringa vuota per non modificarlo
     * @param MostraMessaggioFine se {@code true} mostra un messaggio di conferma al termine
     */
    public void ClassificaMovimenti(Set<String> IDsTr,String descrizione,String dettaglio,String Note,String NuovoPrezzo,boolean MostraMessaggioFine){
        //Questa funzione si occupa di pulire tutti i movimenti compresi quelli associati e farli tornare alla situazione originale
        IDsTr=PulisciMovimentiAssociati(IDsTr);
     
        for (String IDTr : IDsTr) {

                    String attuale[] = MappaCryptoWallet.get(IDTr);
                    if (descrizione.isBlank()) {
                       
                        descrizione = Importazioni.RitornaTipologiaTransazione(attuale[9], attuale[12], 1);
                    }
                    attuale[5] = descrizione;
                    attuale[17] = "";
                    attuale[18] = dettaglio;
                    attuale[19] = "";
                    attuale[20] = "";
                    attuale[21] = Note;
                    //se il dettaglio è una donazione il prezzo lo metto come costo di carico ma non altero il prezzo della transazione
                    if (dettaglio.contains("DDO")) attuale[17] = NuovoPrezzo;
                    else if (!NuovoPrezzo.isBlank()){
                        attuale[35]=attuale[15];
                        attuale[15]=NuovoPrezzo;
                    }
                    
                    if(MostraMessaggioFine){

        Messaggi.SuccessMessage("Modifiche effettuate con successo.", "Modifiche effettuate, ricordarsi di Salvare! <br>(sezione Transazioni Crypto)", this);

                    }

                    //in teoria avendo preso l'oggetto e modificandone il contenuto non serve questa seconda parte
                    //MappaCryptoWallet.put(IDTrans, attuale);
                }
     }
    
    /**
     * Riclassifica una coppia prelievo/deposito come trasferimento tra wallet di proprietà (senza
     * plusvalenza), confrontando le quantità prelevata e depositata:
     * <ul>
     *   <li>se la quantità prelevata è maggiore, crea un movimento di commissione ({@code CM}) pari
     *       alla differenza, con valore proporzionale al valore unitario del prelievo;</li>
     *   <li>se sono uguali, si limita a collegare i due movimenti tra loro;</li>
     *   <li>se la quantità prelevata è minore, crea invece un movimento reward ({@code RW}) pari
     *       alla differenza a favore del deposito.</li>
     * </ul>
     * I due movimenti originali vengono aggiornati (descrizione, dettaglio, importi, riferimenti
     * incrociati) e l'eventuale movimento di commissione/reward viene inserito in {@code MappaCryptoWallet}.
     * @param IDPrelievo ID del movimento di prelievo
     * @param IDDeposito ID del movimento di deposito corrispondente
     */
    public static void CreaMovimentiTrasferimentosuWalletProprio(String IDPrelievo,String IDDeposito){
        //come prima cosa devo generare un nuovo id per il prelievo
       // System.out.println("Creo commissione");
        String MovimentoPrelievo[]=MappaCryptoWallet.get(IDPrelievo);
        String MovimentoDeposito[]=MappaCryptoWallet.get(IDDeposito);
        
        BigDecimal QtaPrelievoValoreAssoluto=new BigDecimal(MovimentoPrelievo[10]).stripTrailingZeros().abs();
        BigDecimal QtaDepositoValoreAssoluto=new BigDecimal(MovimentoDeposito[13]).stripTrailingZeros().abs();
        //Vado avanti solo se la qta prelevata è maggiore o uguale di quelòla ricevuta
  //      if (QtaPrelievoValoreAssoluto.compareTo(QtaDepositoValoreAssoluto)>=0){
            
        MovimentoPrelievo[5]="TRASFERIMENTO TRA WALLET";
        MovimentoDeposito[5]="TRASFERIMENTO TRA WALLET";
        MovimentoPrelievo[18]="PTW - Trasferimento tra Wallet di proprietà (no plusvalenza)";
        MovimentoDeposito[18]="DTW - Trasferimento tra Wallet di proprietà (no plusvalenza)"; 
        

        
        String IDPrelivoSpezzato[]=IDPrelievo.split("_");
        
        
            //Se movimento di Prelievo è uguale a movimento di deposito allora non devo creare nessuna commissione
            switch (QtaPrelievoValoreAssoluto.compareTo(QtaDepositoValoreAssoluto)) {
                case 1 -> {
                    int numTransazione=Integer.parseInt(IDPrelivoSpezzato[2])+1;
                    String IDCommissione = IDPrelivoSpezzato[0] + "_" + IDPrelivoSpezzato[1] + "_" + numTransazione + "_1_CM";
                    String QtaCommissione = new BigDecimal(MovimentoPrelievo[10]).abs().subtract(new BigDecimal(MovimentoDeposito[13]).abs()).toPlainString();
                    String ValoreCommissione = new BigDecimal(MovimentoPrelievo[15]).abs().divide(new BigDecimal(MovimentoPrelievo[10]).abs(), VarStatiche.DecimaliCalcoli, RoundingMode.HALF_UP).multiply(new BigDecimal(QtaCommissione)).abs().setScale(2, RoundingMode.HALF_UP).toPlainString();

                    // ── Moneta in uscita (commissione trattenuta; qta negativa) ──
                    Moneta MonetaCommissioneOUT = new Moneta();
                    MonetaCommissioneOUT.Moneta = MovimentoPrelievo[8];
                    MonetaCommissioneOUT.Tipo = MovimentoPrelievo[9];
                    MonetaCommissioneOUT.Qta = "-" + QtaCommissione;
                    MonetaCommissioneOUT.NomeEsteso = MovimentoPrelievo[25];
                    MonetaCommissioneOUT.MonetaAddress = MovimentoPrelievo[26];

                    String MovimentoCommissione[] = MovimentiCrypto.creaMovimento(
                            MonetaCommissioneOUT, null,
                            MovimentoPrelievo[3], MovimentoPrelievo[4],
                            FunzioniDate.ConvertiDataIDinLong(IDPrelivoSpezzato[0]),
                            ValoreCommissione, null,   // Prezzo esplicito = valore commissione calcolato
                            1, 1,
                            null,
                            null,
                            "AU",
                            null,
                            null,
                            null
                    );

                    // ── Forzatura dei campi che la vecchia logica valorizzava in modo specifico ──
                    MovimentoCommissione[0] = IDCommissione;
                    MovimentoCommissione[1] = MovimentoPrelievo[1];
                    MovimentoCommissione[2] = "1 di 1";
                    MovimentoCommissione[5] = MovimentiCrypto.CAMPO5_COMMISSIONI;
                    MovimentoCommissione[6] = MovimentoPrelievo[6];   // [6] copiato verbatim dal prelievo
                    MovimentoCommissione[15] = ValoreCommissione;     // verbatim: evito .abs().setScale(2)
                    MovimentoCommissione[20] = IDPrelievo + "," + IDDeposito;
                    MovimentoCommissione[29] = "";                    // in origine [29] restava vuoto
                    MovimentoCommissione[32] = MovimentoPrelievo[32]; // [32] copiato dal prelievo
                    MovimentoCommissione[40] = "";
                    MovimentoCommissione[41] = DocumentiFonte.SoloOrigine(MovimentoPrelievo[41]); // documento di origine: descrive la stessa riga del prelievo
                    Derivati.Marca(MovimentoCommissione, Derivati.Tipo(MovimentoPrelievo)); // tipo di derivato, stessa provenienza
                    //Se Qta prelievo maggiore di Qta Depositata
                    MappaCryptoWallet.put(IDCommissione, MovimentoCommissione);
                    MovimentoPrelievo[10]=new BigDecimal(MovimentoPrelievo[10]).subtract(new BigDecimal(MovimentoCommissione[10])).toPlainString();
                    MovimentoPrelievo[15]=new BigDecimal(MovimentoPrelievo[15]).subtract(new BigDecimal(MovimentoCommissione[15])).toPlainString();
                    MovimentoPrelievo[20]=IDDeposito+","+IDCommissione;
                    MovimentoDeposito[20]=IDPrelievo+","+IDCommissione;
                }
                case 0 -> {
                    //Se Qta Prelievo uguale a Qta depositata
                    MovimentoPrelievo[20]=IDDeposito;
                    MovimentoDeposito[20]=IDPrelievo;
                }
                default -> {
                    //Questo ultimo caso si verifica quando la Qta Prelievo è minore di quella depositata
                    String numTransazione="0"+IDPrelivoSpezzato[2];
                    String IDReward=IDPrelivoSpezzato[0]+"_"+IDPrelivoSpezzato[1]+"_"+numTransazione+"_1_RW";
                    String QtaReward=new BigDecimal(MovimentoDeposito[13]).abs().subtract(new BigDecimal(MovimentoPrelievo[10]).abs()).toPlainString();
                    String ValoreReward=new BigDecimal(MovimentoPrelievo[15]).abs().divide(new BigDecimal(MovimentoPrelievo[10]).abs(), VarStatiche.DecimaliCalcoli, RoundingMode.HALF_UP).multiply(new BigDecimal(QtaReward)).abs().setScale(2, RoundingMode.HALF_UP).toPlainString();

                    // ── Moneta in ingresso (reward ricevuto; qta positiva) ──
                    Moneta MonetaRewardIN = new Moneta();
                    MonetaRewardIN.Moneta = MovimentoPrelievo[8];
                    MonetaRewardIN.Tipo = MovimentoPrelievo[9];
                    MonetaRewardIN.Qta = QtaReward;
                    MonetaRewardIN.NomeEsteso = MovimentoPrelievo[25];
                    MonetaRewardIN.MonetaAddress = MovimentoPrelievo[26];

                    String MovimentoReward[] = MovimentiCrypto.creaMovimento(
                            null, MonetaRewardIN,
                            MovimentoPrelievo[3], MovimentoPrelievo[4],
                            FunzioniDate.ConvertiDataIDinLong(IDPrelivoSpezzato[0]),
                            ValoreReward, null,        // Prezzo esplicito = valore reward calcolato
                            1, 1,
                            null,
                            null,
                            "AU",
                            null,
                            null,
                            null
                    );

                    // ── Forzatura dei campi che la vecchia logica valorizzava in modo specifico ──
                    MovimentoReward[0] = IDReward;
                    MovimentoReward[1] = MovimentoPrelievo[1];
                    MovimentoReward[2] = "1 di 1";
                    MovimentoReward[5] = "REWARD";
                    MovimentoReward[6] = MovimentoDeposito[6];   // [6] copiato verbatim dal deposito
                    MovimentoReward[15] = ValoreReward;          // verbatim: evito .abs().setScale(2)
                    MovimentoReward[20] = IDPrelievo + "," + IDDeposito;
                    MovimentoReward[29] = "";                    // in origine [29] restava vuoto
                    MovimentoReward[32] = MovimentoPrelievo[32]; // [32] copiato dal prelievo
                    MovimentoReward[40] = "";
                    MovimentoReward[41] = DocumentiFonte.SoloOrigine(MovimentoDeposito[41]); // documento di origine: il reward nasce dal deposito
                    Derivati.Marca(MovimentoReward, Derivati.Tipo(MovimentoDeposito)); // tipo di derivato, stessa provenienza

                    MappaCryptoWallet.put(IDReward, MovimentoReward);
                    MovimentoPrelievo[10]=new BigDecimal(MovimentoPrelievo[10]).subtract(new BigDecimal(MovimentoReward[13])).toPlainString();
                    MovimentoPrelievo[15]=new BigDecimal(MovimentoPrelievo[15]).add(new BigDecimal(MovimentoReward[15])).toPlainString();
                    MovimentoPrelievo[20]=IDDeposito+","+IDReward;
                    MovimentoDeposito[20]=IDPrelievo+","+IDReward;
                }
            }
            //Se i due movimenti sono nello stesso secondo e il deposito ordina prima del prelievo la coppia viene annotata:
            //lo spostamento si fa a inizio Funzioni_AggiornaTutto, mai qui, perché i cicli di classificazione automatica
            //scorrono ID raccolti prima e un deposito rinominato a metà darebbe null al get (OrdineTrasferimenti)
            OrdineTrasferimenti.Registra(MovimentoPrelievo, MovimentoDeposito);
            //Parte che modifica i movimenti preesistenti
              
       //  }
        
        
        
                
    }
    
    /** Sotto-wallet ({@code [4]}) su cui la messa a collaterale sposta le cripto bloccate. */
    static final String WALLET_COLLATERALE = "Collaterale Bloccato";
    /** Descrizione ({@code [5]}) delle due gambe che riportano il collaterale bloccato sul wallet della liquidazione. */
    static final String CAMPO5_SBLOCCO_PER_LIQUIDAZIONE = "SBLOCCO PER LIQUIDAZIONE";

    /**
     * Quanto di una moneta si può riprendere dal collaterale bloccato di un wallet ({@code [3]} uguale, {@code [4]} =
     * {@link #WALLET_COLLATERALE}) in un certo punto dell'archivio: la giacenza prima dell'ID indicato, ma non più del
     * <b>minimo</b> che la giacenza tocca dopo, nell'ordine della mappa. Senza il minimo, due liquidazioni classificate dalla
     * più recente (o insieme, da un insieme senza ordine) vedevano entrambe tutto il collaterale e lo mandavano sotto zero.
     */
    static BigDecimal GiacenzaCollaterale(java.util.NavigableMap<String, String[]> mappa, String wallet, String moneta, String ID) {
        BigDecimal saldo = BigDecimal.ZERO;
        for (String[] v : mappa.headMap(ID, false).values()) saldo = saldo.add(QtaSulCollaterale(v, wallet, moneta));
        BigDecimal minimo = saldo;
        for (String[] v : mappa.tailMap(ID, false).values()) {
            BigDecimal q = QtaSulCollaterale(v, wallet, moneta);
            if (q.signum() == 0) continue;
            saldo = saldo.add(q);
            if (saldo.compareTo(minimo) < 0) minimo = saldo;
        }
        return minimo.max(BigDecimal.ZERO);
    }

    /** Variazione della moneta sul collaterale bloccato del wallet portata dal movimento (zero se è altrove). */
    private static BigDecimal QtaSulCollaterale(String[] v, String wallet, String moneta) {
        if (!wallet.equals(v[3]) || !WALLET_COLLATERALE.equals(v[4])) return BigDecimal.ZERO;
        BigDecimal q = BigDecimal.ZERO;
        if (moneta.equals(v[8]) && Principale.Funzioni_isNumeric(v[10], false)) q = q.add(new BigDecimal(v[10]));
        if (moneta.equals(v[11]) && Principale.Funzioni_isNumeric(v[13], false)) q = q.add(new BigDecimal(v[13]));
        return q;
    }

    /**
     * ID dell'uscita dal collaterale e dell'entrata sul wallet che riportano il collaterale prima della liquidazione {@code ID}:
     * stesso secondo, stesso segmento del wallet e stesso quarto segmento, un prefisso davanti al terzo. Deve valere
     * uscita &lt; entrata &lt; liquidazione nell'ordine della mappa, altrimenti il saldo del wallet scende sotto zero fra la
     * liquidazione e il rientro. {@code 00}/{@code 01} non bastano quando il terzo segmento comincia con «0» ({@code 001},
     * {@code 0}: {@code 01001} viene dopo {@code 001}), quindi si prova anche {@code ..}/{@code .0} (il punto davanti al terzo
     * segmento lo usano già le importazioni) e si prende la prima coppia che ordina davvero.
     * @return {uscita, entrata}, {@code null} se nessuna coppia sta prima della liquidazione
     */
    static String[] IDGambePrimaDi(String ID, java.util.Comparator<? super String> ordine) {
        java.util.Comparator<? super String> c = ordine != null ? ordine : java.util.Comparator.naturalOrder();
        String[] s = ID.split("_");
        if (s.length < 5) return null;
        for (String[] prefissi : new String[][]{{"00", "01"}, {"..", ".0"}}) {
            String uscita = s[0] + "_" + s[1] + "_" + prefissi[0] + s[2] + "_" + s[3] + "_PC";
            String entrata = s[0] + "_" + s[1] + "_" + prefissi[1] + s[2] + "_" + s[3] + "_DC";
            if (c.compare(uscita, entrata) < 0 && c.compare(entrata, ID) < 0) return new String[]{uscita, entrata};
        }
        return null;
    }

    /**
     * Liquidazione forzata di cripto messe a collaterale con {@code PRESTITO - MESSA A COLLATERALE}: la messa a collaterale
     * le ha spostate sul sotto-wallet {@link #WALLET_COLLATERALE}, la liquidazione esce invece dal wallet del movimento. Senza
     * altro, il wallet andrebbe in giacenza negativa e sul collaterale resterebbe un saldo che non esiste più.
     * <p>Qui si riporta la quantità liquidata (al più la giacenza del collaterale prima della liquidazione) dal collaterale al
     * wallet della liquidazione, nello stesso istante e prima di lei: un {@code PTW - Trasferimento Interno} in uscita dal
     * collaterale e un {@code DTW - Trasferimento da Collaterale} in entrata, entrambi {@code AU}, con valore in proporzione
     * alla quantità. Stesso gruppo wallet: nessun effetto sul LIFO né sulla plusvalenza della liquidazione. I tre movimenti si
     * citano a vicenda in {@code [20]}, così l'annullamento della classificazione toglie le due gambe.</p>
     * @return la quantità riportata dal collaterale, {@code null} se non c'era collaterale di quella moneta o il movimento
     *         non si presta (già sul collaterale, non cripto, già collegato, ID occupati)
     */
    static BigDecimal ScaricaLiquidazioneDalCollaterale(String ID) {
        String[] liq = MappaCryptoWallet.get(ID);
        if (liq == null || !ID.split("_")[4].equalsIgnoreCase("PC")) return null;
        if (WALLET_COLLATERALE.equals(liq[4]) || liq[8].isBlank() || !liq[20].isBlank()) return null;
        if (!Principale.Funzioni_isNumeric(liq[10], false)) return null;
        BigDecimal qtaLiquidata = new BigDecimal(liq[10]).abs();
        if (qtaLiquidata.signum() == 0) return null;
        BigDecimal bloccata = GiacenzaCollaterale(MappaCryptoWallet, liq[3], liq[8], ID);
        if (bloccata.signum() <= 0) return null;
        BigDecimal q = bloccata.min(qtaLiquidata);

        String[] s = ID.split("_");
        String[] idGambe = IDGambePrimaDi(ID, MappaCryptoWallet.comparator());
        if (idGambe == null) {
            LoggerGC.ScriviErrore("Liquidazione " + ID + ": nessun ID delle gambe dal collaterale ordinato prima di lei, collaterale non scaricato");
            return null;
        }
        String idUscita = idGambe[0];
        String idEntrata = idGambe[1];
        if (MappaCryptoWallet.containsKey(idUscita) || MappaCryptoWallet.containsKey(idEntrata)) {
            LoggerGC.ScriviErrore("Liquidazione " + ID + ": ID delle gambe dal collaterale già occupati, collaterale non scaricato");
            return null;
        }
        String valore = Principale.Funzioni_isNumeric(liq[15], false)
                ? new BigDecimal(liq[15]).abs().multiply(q).divide(qtaLiquidata, 2, RoundingMode.HALF_UP).toPlainString()
                : liq[15];
        long istante = FunzioniDate.ConvertiDataIDinLong(s[0]);

        Moneta out = new Moneta();
        out.Moneta = liq[8];
        out.Tipo = liq[9];
        out.Qta = q.negate().stripTrailingZeros().toPlainString();
        out.NomeEsteso = liq[25];
        out.MonetaAddress = liq[26];
        String[] uscita = MovimentiCrypto.creaMovimento(out, null, liq[3], WALLET_COLLATERALE, istante, valore, null,
                1, 1, null, null, "AU", liq[24], null, null);

        Moneta in = new Moneta();
        in.Moneta = liq[8];
        in.Tipo = liq[9];
        in.Qta = q.stripTrailingZeros().toPlainString();
        in.NomeEsteso = liq[25];
        in.MonetaAddress = liq[26];
        String[] entrata = MovimentiCrypto.creaMovimento(null, in, liq[3], liq[4], istante, valore, null,
                1, 1, null, null, "AU", liq[24], null, null);

        //Come le gambe speculari del collaterale: campi forzati, prezzo non cercato
        for (String[] g : new String[][]{uscita, entrata}) {
            g[1] = liq[1];
            g[2] = "1 di 1";
            g[3] = liq[3];  //verbatim: il wallet è la chiave del gruppo e del saldo, creaMovimento lo normalizza
            g[5] = CAMPO5_SBLOCCO_PER_LIQUIDAZIONE;
            g[15] = valore;
            g[22] = "AU";
            g[23] = liq[23];
            g[29] = liq[29];
            g[32] = "";
            g[40] = "";
            g[41] = DocumentiFonte.SoloOrigine(liq[41]);
        }
        uscita[0] = idUscita;
        uscita[4] = WALLET_COLLATERALE;
        entrata[4] = liq[4];
        uscita[18] = "PTW - Trasferimento Interno";
        uscita[20] = ID + "," + idEntrata;
        entrata[0] = idEntrata;
        entrata[18] = "DTW - Trasferimento da Collaterale";
        entrata[20] = ID + "," + idUscita;
        MappaCryptoWallet.put(idUscita, uscita);
        MappaCryptoWallet.put(idEntrata, entrata);
        liq[20] = idUscita + "," + idEntrata;
        return q;
    }

    // Funzione accorpata: gestisce sia il trasferimento A Piattaforma/DeFi sia A Collaterale (Collaterale=true).
    // Prima erano CreaMovimentiTrasferimentoAVault e CreaMovimentiTrasferimentoACollaterale.
    private void CreaMovimentiTrasferimentoA(String ID,String Descrizione,String Dettaglio,boolean Collaterale,String Note){
            //controllo se ho movimenti simili e chiedo se voglio classificarli nella stessa maniera
            //poi creo movimento di deposito su Vault/Collaterale e movifico il movimento originale

            // Stringhe che distinguono il caso Vault/Piattaforma dal caso Collaterale
            String WalletControparte     = Collaterale ? "Collaterale Bloccato" : "Piattaforma/DeFi";
            String DescrizioneMovimentoA = Collaterale ? "BLOCCO COLLATERALE" : "TRASFERIMENTO A PIATTAFORMA";
            String DescrizioneReclassDa  = Collaterale ? "SBLOCCO COLLATERALE" : "TRASFERIMENTO DA PIATTAFORMA";
            String DettaglioReclassDa    = Collaterale ? "DTW - Trasferimento da Collaterale" : "DTW - Trasferimento da Vault/Piattaforma a Rendita";
            String FraseTipoRientro      = Collaterale ? "sblocco collaterale" : "rientro";

            //FASE 1: recupero tutti i movimenti con la stessa moneta e stesso contratto
            String Movimento[]=MappaCryptoWallet.get(ID);
            String Moneta=Movimento[8];
            String AddressContratto=null;
            if (Movimento.length>30)AddressContratto=Movimento[30];
            ArrayList<String> ListaIDMovimentiUguali = new ArrayList<>();
            //for (String[] v : MappaCryptoWallet.values()) {
            for (String IDnc : Principale_DepositiPrelievi.IDPresenti(Principale.DepositiPrelieviDaCategorizzare, MappaCryptoWallet)){
                String v[]=MappaCryptoWallet.get(IDnc);
                //considero solo i movimenti che hanno l'address del contratto in memoria
                //perchè a me interessa trovare i movimenti dello stesso tipo e l'unica è basarsi sul contratto
                if (v.length>30){
                    String AddContratto=v[30];
                    if (AddressContratto!=null&&AddContratto!=null&&
                        !AddressContratto.isBlank()&&!AddContratto.isBlank()&&    
                        AddressContratto.equalsIgnoreCase(AddContratto)&&
                        !v[0].equals(ID)&&
                        v[0].split("_")[4].equalsIgnoreCase("PC")&&
                            v[8].equals(Moneta)&&
                            v[18].isBlank()){//questo serve per trovare solo i movimenti non ancora classificati
                        
                        //Sotto questa if ci sono tutti i movimenti di deposito
                        //che riguardano la stessa moneta e lo stesso contratto
                        ListaIDMovimentiUguali.add(v[0]);                       
                    }
                    
                }
            }
            boolean TuttiiMovimenti=false;
            //FASE 2: Se trovo movimenti identici chiedo se voglio che anche questi siano classificati come Vault
            if (!ListaIDMovimentiUguali.isEmpty()){
                String message = "Sono stati trovati altri " + ListaIDMovimentiUguali.size()
                        + " movimenti analoghi non ancora classificati.";
                String details = "Vuoi considerarli allo stesso modo?";

                AppDialog.DialogResult result = AppDialog.builder(this)
                        .windowTitle("Classificazione movimenti multipli")
                        .bodyTitle("Applicare la stessa classificazione")
                        .showTitleInBody(true)
                        .theme()
                        .type(AppDialog.DialogType.INFO)
                        .message(message)
                        .details(details)
                        .action(AppDialog.DialogAction.builder("cancel", "Annulla")
                                .role(AppDialog.ActionRole.SECONDARY)
                                .build())
                        .action(AppDialog.DialogAction.builder("no", "No")
                                .role(AppDialog.ActionRole.SECONDARY)
                                .build())
                        .action(AppDialog.DialogAction.builder("yes", "Sì")
                                .role(AppDialog.ActionRole.PRIMARY)
                                .build())
                        .showDialog();

                if (result == null) {
                    Messaggi.WarningMessage("Operazione Annullata", "", this);
                    return;
                } else {
                    String actionId = result.getActionId();

                    if (null == actionId) {
                        Messaggi.WarningMessage("Operazione Annullata", "", this);
                        return;
                    } else switch (actionId) {
                        case "cancel" -> {
                            Messaggi.WarningMessage("Operazione Annullata", "", this);
                            return;
                        }
                        case "yes" -> {
                            //classifico il movimento in questione e tutti quelli successivi trovati
                            CreaMovimentoTrasferimentoA(ID, Descrizione, Dettaglio, WalletControparte, DescrizioneMovimentoA);
                            for (String IDMov : ListaIDMovimentiUguali) {
                                CreaMovimentoTrasferimentoA(IDMov, Descrizione, Dettaglio, WalletControparte, DescrizioneMovimentoA);
                            }   ModificaEffettuata = true;
                            TuttiiMovimenti = true;
                        }
                        case "no" -> {
                            CreaMovimentoTrasferimentoA(ID, Descrizione, Dettaglio, WalletControparte, DescrizioneMovimentoA);
                            ModificaEffettuata = true;
                        }
                        default -> {
                            return;
                        }
                    }
                }
            }else{
                //FASE 3:modifico il solo movimento interessato
                CreaMovimentoTrasferimentoA(ID,Descrizione,Dettaglio, WalletControparte, DescrizioneMovimentoA);
                ModificaEffettuata=true;
                TuttiiMovimenti=true;
            }
            
            
            //Adesso verifico se ci sono movimenti di rientro di denaro dal vault e chiedo se voglio sistemare anche quelli
            //Questo lo faccio controllando contratto, moneta e tipo movimento, se contratto e moneta coincidono e tipo movimento è inverso allora ho 
            //trovato movimenti papaili per la richiesta
            //la richiesta la devo fare solo se alla domanda se volevo categorizzare tutti i movimenti è stato risposto si.
            //!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!
            ListaIDMovimentiUguali = new ArrayList<>();
        if (TuttiiMovimenti) {
            //Verifico se trovo movimenti di rientro e eventualmente avviso se si vuole classificarli in automatico
            // for (String[] v : MappaCryptoWallet.values()) {
            for (String IDnc : Principale_DepositiPrelievi.IDPresenti(Principale.DepositiPrelieviDaCategorizzare, MappaCryptoWallet)) {
                String v[] = MappaCryptoWallet.get(IDnc);

                String AddContratto = v[30];
                if (AddressContratto != null && AddContratto != null
                        && !AddressContratto.isBlank() && !AddContratto.isBlank()
                        && AddressContratto.equalsIgnoreCase(AddContratto)
                        && !v[0].equals(ID)
                        && v[0].split("_")[4].equalsIgnoreCase("DC")
                        && v[11].equals(Moneta)
                        && v[18].isBlank()) {//questo serve per trovare solo i movimenti non ancora classificati
                    ListaIDMovimentiUguali.add(v[0]);
                }

            }

            if (!ListaIDMovimentiUguali.isEmpty()) {
                Descrizione = DescrizioneReclassDa;
                Dettaglio = DettaglioReclassDa;

                String message = "Sono stati trovati " + ListaIDMovimentiUguali.size()
                        + " movimenti di " + FraseTipoRientro + " da questo contratto non ancora classificati.";
                String details = "Vuoi che vengano classificati automaticamente?";

                AppDialog.DialogResult result = AppDialog.builder(this)
                        .windowTitle("Classificazione movimenti multipli")
                        .bodyTitle("Classificazione automatica")
                        .showTitleInBody(true)
                        .theme()
                        .type(AppDialog.DialogType.INFO)
                        .message(message)
                        .details(details)
                        .action(AppDialog.DialogAction.builder("no", "No")
                                .role(AppDialog.ActionRole.SECONDARY)
                                .build())
                        .action(AppDialog.DialogAction.builder("yes", "Sì")
                                .role(AppDialog.ActionRole.PRIMARY)
                                .build())
                        .showDialog();

                if (result != null && "yes".equals(result.getActionId())) {
                    for (String IDMov : ListaIDMovimentiUguali) {
                        CreaMovimentoTrasferimentoDa(IDMov, Descrizione, Dettaglio, WalletControparte, DescrizioneReclassDa);
                    }
                    ModificaEffettuata = true;
                }
            }
        }
        if (ModificaEffettuata) {
            //La nota va sul solo movimento scelto, non sugli analoghi, sui rientri né sulle righe generate
            Movimento[21] = Note;
            Messaggi.SuccessMessage("Modifiche effettuate con successo.", "Modifiche effettuate, ricordarsi di Salvare! <br>(sezione Transazioni Crypto)", this);
        }
    }
    
    
    
    
    
    
        /**
         * Classifica come "trasferimento a piattaforma/DeFi non presidiata" il prelievo indicato
         * (tramite {@link #CreaMovimentoTrasferimentoA}) e, di riflesso, tutti gli altri movimenti
         * non ancora classificati che condividono lo stesso indirizzo di contratto e la stessa
         * moneta: i prelievi analoghi vengono trattati come nuovi trasferimenti verso la stessa
         * piattaforma, mentre i depositi con tipo movimento inverso vengono trattati come rientri
         * (tramite {@link #CreaMovimentoTrasferimentoDa}).
         * @param ID ID del movimento di prelievo di partenza da classificare
         * @return numero totale di movimenti classificati (quello originale più tutti quelli analoghi trovati)
         */
        public static int CreaMovimentiTrasferimentoAVaultNonPresidiati(String ID){
            //controllo se ho movimenti simili e chiedo se voglio classificarli nella stessa maniera
            //poi creo movimento di deposito su Vault e movifico il movimento originale
            int movimentimodificati=1;
            String Descrizione="TRASFERIMENTO A PIATTAFORMA";
            String Dettaglio="PTW - Trasferimento a Vault/Piattaforma a Rendita";
            
            //FASE 1: recupero tutti i movimenti con la stessa moneta e stesso contratto
            String Movimento[]=MappaCryptoWallet.get(ID);
            String Moneta=Movimento[8];
            String AddressContratto=null;
            if (Movimento.length>30)AddressContratto=Movimento[30];
            ArrayList<String> ListaIDMovimentiUguali = new ArrayList<>();
            for (String IDnc : Principale_DepositiPrelievi.IDPresenti(Principale.DepositiPrelieviDaCategorizzare, MappaCryptoWallet)){
            String v[]=MappaCryptoWallet.get(IDnc);
            //for (String[] v : MappaCryptoWallet.values()) {
           // String v[]=MappaCryptoWallet.get(IDnc);
                //considero solo i movimenti che hanno l'address del contratto in memoria
                //perchè a me interessa trovare i movimenti dello stesso tipo e l'unica è basarsi sul contratto
                if (v.length>30){
                    String AddContratto=v[30];
                    if (AddressContratto!=null&&AddContratto!=null&&
                             !AddressContratto.isBlank() && !AddContratto.isBlank()&&
                        AddressContratto.equalsIgnoreCase(AddContratto)&&
                        !v[0].equals(ID)&&
                        v[0].split("_")[4].equalsIgnoreCase("PC")&&
                            v[8].equals(Moneta)&&
                            v[18].isBlank()){//questo serve per trovare solo i movimenti non ancora classificati
                        
                        //Sotto questa if ci sono tutti i movimenti di deposito
                        //che riguardano la stessa moneta e lo stesso contratto
                        ListaIDMovimentiUguali.add(v[0]); 
                        movimentimodificati++;
                    }
                    
                }
            }

            //FASE 2: Se trovo movimenti identici chiedo se voglio che anche questi siano classificati come Vault
            CreaMovimentoTrasferimentoA(ID,Descrizione,Dettaglio, "Piattaforma/DeFi", "TRASFERIMENTO A PIATTAFORMA");
            if (!ListaIDMovimentiUguali.isEmpty()){
                        //FASE 3:modifico tutti i movimenti
                        for (String IDMov:ListaIDMovimentiUguali){
                            CreaMovimentoTrasferimentoA(IDMov,Descrizione,Dettaglio, "Piattaforma/DeFi", "TRASFERIMENTO A PIATTAFORMA");
                        }
            }
            
            
            //Adesso verifico se ci sono movimenti di rientro di denaro dal vault e chiedo se voglio sistemare anche quelli
            //Questo lo faccio controllando contratto, moneta e tipo movimento, se contratto e moneta coincidono e tipo movimento è inverso allora ho 
            //trovato movimenti papaili per la richiesta
            //la richiesta la devo fare solo se alla domanda se volevo categorizzare tutti i movimenti è stato risposto si.
            //!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!
            ListaIDMovimentiUguali = new ArrayList<>();

                //Verifico se trovo movimenti di rientro e eventualmente avviso se si vuole classificarli in automatico
               // for (String[] v : MappaCryptoWallet.values()) {
                for (String IDnc : Principale_DepositiPrelievi.IDPresenti(Principale.DepositiPrelieviDaCategorizzare, MappaCryptoWallet)){
                    String v[]=MappaCryptoWallet.get(IDnc);
                    if (v.length > 30) {
                        String AddContratto = v[30];
                        if (AddressContratto != null && AddContratto != null
                                && !AddressContratto.isBlank() && !AddContratto.isBlank()
                                && AddressContratto.equalsIgnoreCase(AddContratto)
                                && !v[0].equals(ID)
                                && v[0].split("_")[4].equalsIgnoreCase("DC")
                                && v[11].equals(Moneta)
                                && v[18].isBlank()) {//questo serve per trovare solo i movimenti non ancora classificati
                            ListaIDMovimentiUguali.add(v[0]);
                            movimentimodificati++;
                            //Il rientro si classifica qui, UNA volta, appena trovato. Prima il blocco di classificazione stava
                            //fuori da questo if, dentro il ciclo: a ogni elemento della lista (anche non pertinente) rifaceva la
                            //classificazione di tutti i rientri già raccolti, e ogni classificazione scorre l'intera mappa per
                            //sommare il saldo della piattaforma. Stesso risultato, costo (lista x rientri) invece di (rientri)
                            CreaMovimentoTrasferimentoDa(v[0], "TRASFERIMENTO DA PIATTAFORMA",
                                    "DTW - Trasferimento da Vault/Piattaforma a Rendita", "Piattaforma/DeFi", "TRASFERIMENTO DA PIATTAFORMA");
                        }

                    }
                }
                return movimentimodificati;
    }
    
    // Funzione accorpata: gestisce sia il trasferimento A Piattaforma/DeFi sia A Collaterale.
    // WalletControparte e DescrizioneMovimento distinguono i due casi (prima erano
    // CreaMovimentoTrasferimentoAVault e CreaMovimentoTrasferimentoACollaterale).
    /**
     * Classifica un prelievo come trasferimento verso un wallet di controparte esterno al giro dei
     * wallet gestiti (piattaforma/DeFi non presidiata o collaterale bloccato, a seconda dei
     * parametri passati dal chiamante): crea un movimento di deposito speculare sul wallet di
     * controparte indicato (stessa moneta, quantità opposta, stesso valore) e aggiorna il movimento
     * originale con la descrizione, il dettaglio e il riferimento incrociato al nuovo movimento.
     * @param ID ID del movimento di prelievo da classificare
     * @param Descrizione descrizione da assegnare al movimento originale
     * @param Dettaglio codice di dettaglio da assegnare al movimento originale
     * @param WalletControparte nome del wallet di controparte su cui creare il deposito speculare
     * @param DescrizioneMovimento descrizione da assegnare al nuovo movimento di deposito creato
     */
    public static void CreaMovimentoTrasferimentoA(String ID,String Descrizione,String Dettaglio,String WalletControparte,String DescrizioneMovimento){
        //Devo modificare il movimento originale + crearne uno nuovo
        String Movimento[]=MappaCryptoWallet.get(ID);
        //fase 1: creo il nuovo movimento
        String IDSpezzato[]=Movimento[0].split("_");

        String IDNuovoMov=IDSpezzato[0]+"_"+IDSpezzato[1]+"_"+IDSpezzato[2]+"A_"+IDSpezzato[3]+"_DC";

        // ── Costruzione della moneta in ingresso (stesso token che esce dal movimento originale) ──
        Moneta MonetaIN = new Moneta();
        MonetaIN.Moneta = Movimento[8];
        MonetaIN.Tipo = Movimento[9];
        MonetaIN.Qta = new BigDecimal(Movimento[10]).multiply(new BigDecimal(-1)).stripTrailingZeros().toPlainString();
        if (Movimento.length>29){
            MonetaIN.NomeEsteso = Movimento[25];
            MonetaIN.MonetaAddress = Movimento[26];
        }

        String MT[] = MovimentiCrypto.creaMovimento(
                null, MonetaIN,
                Movimento[3], WalletControparte,
                FunzioniDate.ConvertiDataIDinLong(IDSpezzato[0]),
                Movimento[15], null,       // Prezzo esplicito = quello del movimento originale
                1, 1,
                null,                      // IDMovimento: forzato manualmente sotto per garantire identità
                null,
                "AU",
                Movimento.length>29 ? Movimento[24] : null,
                null,
                null
        );

        // ── Forzatura dei campi che la vecchia logica valorizzava in modo specifico ──
        // (creaMovimento non conosce descrizione/dettaglio/ID custom di questo tipo di trasferimento,
        // e valorizza [32]/[40] con l'esito della ricerca prezzo, che qui va invece lasciato vuoto)
        MT[0]=IDNuovoMov;
        MT[1]=Movimento[1];
        MT[2]="1 di 1";
        MT[5]=DescrizioneMovimento;
        MT[15]=Movimento[15];   // verbatim: evito il .abs().setScale(2) applicato da creaMovimento
        MT[18]="DTW - Trasferimento Interno";
        MT[20]=ID;
        MT[32]="";
        MT[40]="";
        if (Movimento.length>29){
            MT[23]=Movimento[23];
            MT[29]=Movimento[29];
        }
        //Documento di origine: la gamba speculare nasce dal movimento, come i generati dello scambio differito
        MT[41]=DocumentiFonte.SoloOrigine(Movimento[41]);
        MappaCryptoWallet.put(IDNuovoMov, MT);
        //fase 2: modifico il movimento originale aggiungendogli qualcosina
        Movimento[5]=Descrizione;
        Movimento[18]=Dettaglio;
        Movimento[20]=IDNuovoMov;


    }
    
    
    
    
    /**
     * Prelievi non classificati che fermano il rientro {@code Rientro} da una piattaforma: potrebbero essere versamenti
     * mancanti sulla piattaforma, e senza di loro la reward correttiva della giacenza negativa
     * ({@link #CreaMovimentoTrasferimentoDa}) verrebbe sbagliata. Quella giacenza è per wallet ({@code [3]} + piattaforma),
     * quindi contano solo i prelievi {@code PC} dello stesso wallet, della stessa moneta, con campo 18 vuoto e non dopo il
     * rientro. Per lo sblocco del collaterale la reward non nasce e la lista è sempre vuota: prima il controllo fermava anche
     * quello, per un prelievo qualunque della moneta su qualunque wallet o exchange.
     * @param Movimenti movimenti dell'archivio
     * @param Rientro riga del deposito da classificare come rientro
     * @param Collaterale vero per lo sblocco del collaterale
     * @return i prelievi che fermano la classificazione (vuota se nessuno)
     */
    static java.util.List<String[]> PrelieviNonClassificatiPrimaDelRientro(java.util.Collection<String[]> Movimenti, String[] Rientro, boolean Collaterale) {
        java.util.List<String[]> Trovati = new ArrayList<>();
        if (Collaterale) return Trovati;
        long DataOraRientro = FunzioniDate.ConvertiDatainLongMinuto(Rientro[1]);
        for (String[] v : Movimenti) {
            if (v[0].split("_")[4].equalsIgnoreCase("PC")
                    && v[3].equals(Rientro[3])
                    && v[8].equals(Rientro[11])
                    && v[18].isBlank()
                    && !v[10].equals("-0")
                    && DataOraRientro >= FunzioniDate.ConvertiDatainLongMinuto(v[1])) {
                Trovati.add(v);
            }
        }
        return Trovati;
    }

    /** Quanti prelievi elenca al massimo l'avviso dei prelievi non classificati. */
    static final int MAX_PRELIEVI_ELENCATI = 10;

    /**
     * Testo dell'avviso che ferma un trasferimento da Vault: dice quali prelievi della moneta, sullo stesso wallet e non
     * classificati, vengono prima del rientro, così l'utente può trovarli (prima il messaggio non ne citava nessuno).
     * @param Moneta moneta del rientro
     * @param Wallet wallet ({@code [3]}) del rientro
     * @param Prelievi righe dei prelievi non classificati
     * @return testo HTML per il dettaglio del dialogo
     */
    static String MessaggioPrelieviNonClassificati(String Moneta, String Wallet, java.util.List<String[]> Prelievi) {
        StringBuilder sb = new StringBuilder();
        sb.append("Sul wallet ").append(Principale_FiltriMovimenti.EscapeHtml(Wallet)).append(" ci sono prelievi di ")
                .append(Principale_FiltriMovimenti.EscapeHtml(Moneta))
                .append(" non classificati precedenti al movimento attuale.<br>")
                .append("Potrebbero essere versamenti sulla piattaforma e senza di loro la giacenza della piattaforma risulterebbe sbagliata.<br>")
                .append("Procedere prima alla loro classificazione.<br><br>");
        java.util.List<String[]> Ordinati = new ArrayList<>(Prelievi);
        Ordinati.sort(java.util.Comparator.comparing(v -> v[0]));
        int n = 0;
        for (String[] v : Ordinati) {
            if (n++ == MAX_PRELIEVI_ELENCATI) {
                sb.append("e altri ").append(Ordinati.size() - MAX_PRELIEVI_ELENCATI).append("<br>");
                break;
            }
            sb.append(Principale_FiltriMovimenti.EscapeHtml(v[1])).append(" - ")
                    .append(Principale_FiltriMovimenti.EscapeHtml(v[3]));
            if (v[4] != null && !v[4].isBlank()) sb.append(" (").append(Principale_FiltriMovimenti.EscapeHtml(v[4])).append(")");
            sb.append(" - ").append(Principale_FiltriMovimenti.EscapeHtml(v[10])).append(" ")
                    .append(Principale_FiltriMovimenti.EscapeHtml(v[8])).append("<br>");
        }
        return sb.toString();
    }

    // Funzione accorpata: gestisce sia il trasferimento DA Piattaforma/DeFi (Vault) sia DA Collaterale (Collaterale=true).
    // Prima erano CreaMovimentiTrasferimentoDaVault e CreaMovimentiTrasferimentoDaCollaterale.
    private void CreaMovimentiTrasferimentoDa(String ID,String Descrizione,String Dettaglio,boolean Collaterale,String Note){
                   //controllo se ho movimenti simili e chiedo se voglio classificarli nella stessa maniera
            //poi creo movimento di sblocco da Vault/Collaterale e movifico il movimento originale

            // Stringhe che distinguono il caso Vault/Piattaforma dal caso Collaterale
            String WalletControparte      = Collaterale ? "Collaterale Bloccato" : "Piattaforma/DeFi";
            String DescrizioneMovimentoDa = Collaterale ? "SBLOCCO COLLATERALE" : "TRASFERIMENTO DA PIATTAFORMA";
            String FraseGiacenza          = Collaterale ? "collaterale" : "Vault";

            //FASE 1: recupero tutti i movimenti con la stessa moneta e stesso contratto
            String Movimento[]=MappaCryptoWallet.get(ID);
            long DataOraMovimento=FunzioniDate.ConvertiDatainLongMinuto(Movimento[1]);
            String Moneta=Movimento[11];
            String AddressContratto=null;
            long DataOra;
            if (Movimento.length>30)AddressContratto=Movimento[30];
            ArrayList<String> ListaIDMovimentiUguali = new ArrayList<>();
            java.util.List<String[]> PrelieviNonClassificati = PrelieviNonClassificatiPrimaDelRientro(MappaCryptoWallet.values(), Movimento, Collaterale);
            for (String[] v : MappaCryptoWallet.values()) {
                DataOra=FunzioniDate.ConvertiDatainLongMinuto(v[1]);
                if (v.length>30){
                    String AddContratto=v[30];
                    
                   /*     if (AddressContratto!=null&&AddContratto!=null&&
                        AddressContratto.equalsIgnoreCase(AddContratto)&&
                        !v[0].equals(ID)&&
                        v[0].split("_")[4].equalsIgnoreCase("DC")){
                               System.out.println("Arrivato Qua -"+AddressContratto+"-"+AddContratto);             
                                        }*/
                      // System.out.println(v[8]+"-"+Moneta);
                    if (AddressContratto!=null&&AddContratto!=null&&
                        !AddressContratto.isBlank()&&!AddContratto.isBlank()&&   
                        AddressContratto.equalsIgnoreCase(AddContratto)&&
                        !v[0].equals(ID)&&
                        v[0].split("_")[4].equalsIgnoreCase("DC")&&
                            v[11].equals(Moneta)&&
                        DataOraMovimento>=DataOra&&
                            v[18].length()<1){//questo serve per trovare solo i movimenti non ancora classificati
                        //Sotto questa if ci sono tutti i movimenti di deposito
                        //che riguardano la stessa moneta e lo stesso contratto
                        ListaIDMovimentiUguali.add(v[0]);                       
                    }
                    
                
                    
                    
                }
            }
            
        if (!PrelieviNonClassificati.isEmpty()) {
            Messaggi.WarningMessage("Impossibile proseguire", MessaggioPrelieviNonClassificati(Moneta, Movimento[3], PrelieviNonClassificati), this);
        } //FASE 2: Se trovo movimenti identici chiedo se voglio che anche questi siano classificati come Vault
        else if (!ListaIDMovimentiUguali.isEmpty()) {
            String message = "Sono stati trovati altri " + ListaIDMovimentiUguali.size()
                    + " movimenti analoghi non ancora classificati.";

            //Il movimento correttivo (reward) nasce solo per il Vault: CreaMovimentoTrasferimentoDa lo salta per il collaterale,
            //quindi per lo sblocco il dialogo non lo promette
            String details = Collaterale
                    ? """
        Vuoi applicare la stessa classificazione anche agli altri movimenti simili?

        Per lo sblocco del collaterale non viene creato nessun movimento correttivo: se si sblocca più di quanto bloccato, la giacenza del collaterale resta negativa.
        """
                    : """
        Vuoi applicare la stessa classificazione anche agli altri movimenti simili?

        In caso di giacenza negativa sul %s verrà creato un movimento correttivo per portare la giacenza a zero.

        Questo movimento positivo verrà considerato come una reward.
        """.formatted(FraseGiacenza);

            AppDialog.DialogResult result = AppDialog.builder(this)
                    .windowTitle("Movimenti analoghi")
                    .bodyTitle("Applicare la stessa classificazione")
                    .showTitleInBody(true)
                    .theme()
                    .type(AppDialog.DialogType.WARNING)
                    .message(message)
                    .details(details)
                    .action(AppDialog.DialogAction.builder("cancel", "Annulla")
                            .role(AppDialog.ActionRole.SECONDARY)
                            .build())
                    .action(AppDialog.DialogAction.builder("current-only", "NO")
                            .role(AppDialog.ActionRole.SECONDARY)
                            .build())
                    .action(AppDialog.DialogAction.builder("apply-all", "SI")
                            .role(AppDialog.ActionRole.PRIMARY)
                            .build())
                    .showDialog();

            if (result == null) {
                Messaggi.WarningMessage("Operazione Annullata", "", this);
                return;
            }

            String actionId = result.getActionId();
            if (actionId == null || "cancel".equals(actionId)) {
                Messaggi.WarningMessage("Operazione Annullata", "", this);
                return;
            }

            CreaMovimentoTrasferimentoDa(ID, Descrizione, Dettaglio, WalletControparte, DescrizioneMovimentoDa);
            ModificaEffettuata = true;

            if ("apply-all".equals(actionId)) {
                for (String IDMov : ListaIDMovimentiUguali) {
                    CreaMovimentoTrasferimentoDa(IDMov, Descrizione, Dettaglio, WalletControparte, DescrizioneMovimentoDa);
                }
            }
               // System.out.println(risposta);
            }else{
                //FASE 3:modifico il solo movimento interessato
                CreaMovimentoTrasferimentoDa(ID,Descrizione,Dettaglio, WalletControparte, DescrizioneMovimentoDa);
                ModificaEffettuata=true;
            }
        if (ModificaEffettuata){
                //La nota va sul solo movimento scelto, non sugli analoghi né sulle righe generate
                Movimento[21] = Note;
                Messaggi.SuccessMessage("Modifiche effettuate con successo.",
                        "Modifiche effettuate, ricordarsi di Salvare! <br>(sezione Transazioni Crypto)", this);
        }
               
    }
    
        // Funzione accorpata: gestisce sia il trasferimento DA Piattaforma/DeFi sia DA Collaterale.
        // WalletControparte e DescrizioneMovimento distinguono i due casi (prima erano
        // CreaMovimentoTrasferimentoDaVault e CreaMovimentoTrasferimentoDaCollaterale).
        /**
         * Classifica un deposito come rientro da un wallet di controparte esterno (piattaforma/DeFi
         * non presidiata o sblocco di collaterale, a seconda del chiamante): individua ed etichetta
         * come "REWARD" eventuali altri movimenti di deposito non ancora categorizzati con lo stesso
         * hash di transazione (rendimenti aggiuntivi in altra moneta arrivati nella stessa
         * transazione), poi crea sul wallet di controparte indicato un movimento di prelievo
         * speculare (stessa moneta, quantità opposta, stesso valore) e aggiorna il movimento
         * originale con descrizione, dettaglio e riferimento incrociato al nuovo movimento.
         * @param ID ID del movimento di deposito da classificare
         * @param Descrizione descrizione da assegnare al movimento originale
         * @param Dettaglio codice di dettaglio da assegnare al movimento originale
         * @param WalletControparte nome del wallet di controparte su cui creare il prelievo speculare
         * @param DescrizioneMovimento descrizione da assegnare al nuovo movimento di prelievo creato
         */
        public static void CreaMovimentoTrasferimentoDa(String ID,String Descrizione,String Dettaglio,String WalletControparte,String DescrizioneMovimento){

        // Quando si sblocca il collaterale (WalletControparte = "Collaterale Bloccato") NON si deve
        // creare il movimento correttivo di reward: la gestione della reward vale solo per Vault/Piattaforma.
        boolean Collaterale = "Collaterale Bloccato".equals(WalletControparte);

        //In questa funzione devo gestire le eventuali rewards aggiuntive ad esempio in altra moneta che rientrano assieme ai token di rientro
         //Per trovale e classificarle devo seguire le seguenti regole
         //1 - Cerco nella MappaCryptoWallet o meglio nella tabella depositiprelievi se ho movimenti con lo stesso hashtransazione del movimento analizzato
         //2 - Controllo se questo movimento è un movimento di deposito (DC)
         //3 - Controllo che questo movimento non sia già stato categorizzato
         //4 - Verifico che non si tratti lo stesso id del movimento che sto analizzando
         //Se soddisfa questi requisiti allora dovrò gestire il movimento come reward
         
         String Movimento[]=MappaCryptoWallet.get(ID);   
         String Moneta=Movimento[11];
         String HashT="";
         if (Movimento.length>29)HashT=Movimento[24];


        //In questa prima funzione devo gestire le eventuali rewards aggiuntive ad esempio in altra moneta che rientrano assieme ai token di rientro
         //Per trovale e classificarle devo seguire le seguenti regole
         //1 - Cerco nella MappaCryptoWallet o meglio nella tabella depositiprelievi se ho movimenti con lo stesso hashtransazione del movimento analizzato
         //2 - Controllo se questo movimento è un movimento di deposito (DC)
         //3 - Controllo che questo movimento non sia già stato categorizzato
         //4 - Verifico che non si tratti lo stesso id del movimento che sto analizzando
         //Se soddisfa questi requisiti allora dovrò gestire il movimento come reward
         
       for (String IDnc : Principale_DepositiPrelievi.IDPresenti(Principale.DepositiPrelieviDaCategorizzare, MappaCryptoWallet)){
           String Mov[]=MappaCryptoWallet.get(IDnc);
           if (Mov.length>29){//Verifico che il movimento sia in defi
               String HashTnc=Mov[24];
               if (HashT.equalsIgnoreCase(HashTnc)&&!HashT.isBlank()&&//Verifico che abbiano lo stesso hash
                       Mov[0].split("_")[4].equals("DC")&&//Verifico che sia un movimento di deposito
                       !Mov[0].equals(Movimento[0])&&//Verifico che si tratti di un movimento diverso
                       Mov[18].isBlank())//Verifico che il movimento non sia già categorizzato
               {
                   //Se soddisfo tutti questi requisiti categorizzo il movimento come reward
                   Mov[5]="REWARD";
                   Mov[18]="DAI - Reward da Piattaforma Defi";
                   //Non lo lego ai movimenti originali ma lo lascio separato (Non compilo il campo [20])
               }
           }
           
       }// Fine prima funzione per la categorizzazione delle reward, ora passo alla successiva
         
         
        //Devo modificare il movimento originale + crearne uno nuovo
        
        //fase 1: creo il nuovo movimento
        String IDSpezzato[]=Movimento[0].split("_");

        String IDNuovoMov=IDSpezzato[0]+"_"+IDSpezzato[1]+"_0"+IDSpezzato[2]+"_"+IDSpezzato[3]+"_PC";

        // ── Costruzione della moneta in uscita (token che esce dalla piattaforma; qta negativa) ──
        Moneta MonetaOUT = new Moneta();
        MonetaOUT.Moneta = Movimento[11];
        MonetaOUT.Tipo = Movimento[12];
        MonetaOUT.Qta = new BigDecimal(Movimento[13]).multiply(new BigDecimal(-1)).stripTrailingZeros().toPlainString();
        if (Movimento.length>29){
            MonetaOUT.NomeEsteso = Movimento[27];
            MonetaOUT.MonetaAddress = Movimento[28];
        }

        String MT[] = MovimentiCrypto.creaMovimento(
                MonetaOUT, null,
                Movimento[3], WalletControparte,
                FunzioniDate.ConvertiDataIDinLong(IDSpezzato[0]),
                Movimento[15], null,       // Prezzo esplicito = quello del movimento originale
                1, 1,
                null,                      // IDMovimento: forzato manualmente sotto per garantire identità
                null,
                "AU",
                Movimento.length>29 ? Movimento[24] : null,
                null,
                null
        );

        // ── Forzatura dei campi che la vecchia logica valorizzava in modo specifico ──
        // [20] volutamente non impostato qui: viene valorizzato più sotto (MT[20]=ID+","+IDMovCorrettivo)
        MT[0]=IDNuovoMov;
        MT[1]=Movimento[1];
        MT[2]="1 di 1";
        MT[5]=DescrizioneMovimento;
        MT[15]=Movimento[15];   // verbatim: evito il .abs().setScale(2) applicato da creaMovimento
        MT[18]="PTW - Trasferimento Interno";
        MT[32]="";
        MT[40]="";
        if (Movimento.length>29){
            MT[23]=Movimento[23];
            MT[29]=Movimento[29];
        }


         long DataOraMovimento=FunzioniDate.ConvertiDatainLongMinuto(Movimento[1]);
         long DataOra;
         BigDecimal QtaMovimentata=new BigDecimal(Movimento[13]);
         BigDecimal Somma=new BigDecimal(0);
        //faccio la somma dei movimenti del vault di questa moneta/wallet
        //Mi serve sapere la giacenza residua e vedere se sottraendo il movimento in uscita va o meno sotto zero
        //qualora vada sotto zero devo creare un movimento che compensi la cosa
        String CoppiaWalletVault=Movimento[3]+WalletControparte;
        for (String[] v : MappaCryptoWallet.values()) {
            DataOra=FunzioniDate.ConvertiDatainLongMinuto(v[1]);
            String MonetaUscita=v[8];
            String QtaUscita=v[10];
            String MonetaEntrata=v[11];
            String QtaEntrata=v[13];
            //nella if devo mettere il limite sulla data
            if ((v[3]+v[4]).equals(CoppiaWalletVault)&&
                    DataOraMovimento>DataOra){
               if (MonetaUscita.equals(Moneta)){
                  Somma=Somma.add(new BigDecimal(QtaUscita));
               }
               if (MonetaEntrata.equals(Moneta)){
                  Somma=Somma.add(new BigDecimal(QtaEntrata)); 
               }
            }
        }
        BigDecimal QtaResiduaVault=Somma.subtract(QtaMovimentata);
        String IDMovCorrettivo="";
        if (!Collaterale && QtaResiduaVault.compareTo(new BigDecimal(0))==-1){
            //!!!!Se la qta residua sul vault è minore di zero allora creo il nuovo movimento per sistemare la giacenza negativa del vault
            //(escluso il caso di sblocco collaterale, dove il movimento di reward non va creato)
        IDMovCorrettivo=IDSpezzato[0]+"_"+IDSpezzato[1]+"_00"+IDSpezzato[2]+"_"+IDSpezzato[3]+"_DC";

        // Qta e valore del reward: precalcolati per poterli fornire a creaMovimento e reimporli identici
        String QtaResiduaVaultStr=QtaResiduaVault.multiply(new BigDecimal(-1)).stripTrailingZeros().toPlainString();
        String ValoreReward=new BigDecimal(QtaResiduaVaultStr).divide(new BigDecimal(Movimento[13]), VarStatiche.DecimaliCalcoli, RoundingMode.HALF_UP).multiply(new BigDecimal(Movimento[15])).setScale(2, RoundingMode.HALF_UP).toPlainString();

        // ── Moneta in ingresso (reward, qta positiva) ──
        Moneta MonetaINReward = new Moneta();
        MonetaINReward.Moneta = Movimento[11];
        MonetaINReward.Tipo = Movimento[12];
        MonetaINReward.Qta = QtaResiduaVaultStr;
        if (Movimento.length>29){
            MonetaINReward.NomeEsteso = Movimento[27];
            MonetaINReward.MonetaAddress = Movimento[28];
        }

        String MT2[] = MovimentiCrypto.creaMovimento(
                null, MonetaINReward,
                Movimento[3], WalletControparte,
                FunzioniDate.ConvertiDataIDinLong(IDSpezzato[0]),
                ValoreReward, null,        // Prezzo esplicito = valore reward calcolato
                1, 1,
                null,
                null,
                "AU",
                null,
                null,
                null
        );

        MT2[0]=IDMovCorrettivo;
        MT2[1]=Movimento[1];
        MT2[2]="1 di 1";
        MT2[5]="REWARD";
        MT2[15]=ValoreReward;   // verbatim: identico al valore calcolato in origine
        MT2[18]="DAI - Reward";
        MT2[20]=ID+","+IDNuovoMov;
        MT2[32]="";
        MT2[40]="";
        if (Movimento.length>29){
            MT2[29]=Movimento[29];
        }
        MT2[41]=DocumentiFonte.SoloOrigine(Movimento[41]);
        MappaCryptoWallet.put(IDMovCorrettivo, MT2);
        }
        MT[20]=ID+","+IDMovCorrettivo;
        //Documento di origine: gamba speculare e reward correttiva nascono dal movimento
        MT[41]=DocumentiFonte.SoloOrigine(Movimento[41]);
        MappaCryptoWallet.put(IDNuovoMov, MT);
        //fase 2: modifico il movimento originale aggiungendogli qualcosina
        Movimento[5]=Descrizione;
        Movimento[18]=Dettaglio;
        Movimento[20]=IDNuovoMov+","+IDMovCorrettivo;

    }

    // NOTA: CreaMovimentiTrasferimentoACollaterale è stata accorpata in CreaMovimentiTrasferimentoA
    // (chiamare con Collaterale=true). Il dispatcher unico deriva internamente tutte le stringhe
    // che distinguono il caso Collaterale da quello Piattaforma/DeFi (Vault).

    // NOTA: CreaMovimentiTrasferimentoDaCollaterale è stata accorpata in CreaMovimentiTrasferimentoDa
    // (chiamare con Collaterale=true). Il dispatcher unico deriva internamente tutte le stringhe
    // che distinguono il caso Collaterale da quello Piattaforma/DeFi (Vault).

    /**
     * Classifica una coppia prelievo/deposito come "scambio crypto differito": il caso in cui la
     * moneta prelevata da un wallet non è la stessa depositata su un altro (ad es. si deposita USDT
     * su una piattaforma e, in tempi successivi, se ne preleva un token diverso ottenuto tramite
     * scambio/airdrop). Riassegna nuovi ID ai due movimenti originali (per mantenerne l'ordine
     * cronologico) e inserisce tra loro tre movimenti sintetici: un trasferimento in uscita verso
     * una "piattaforma di scambio" fittizia, un movimento di scambio/acquisto/vendita crypto e un trasferimento in entrata
     * verso il wallet di deposito originale. Tutti i movimenti vengono collegati tra loro tramite i
     * riferimenti incrociati e scritti in {@code MappaCryptoWallet}.
     * @param IDPrelievo ID del movimento di prelievo originale
     * @param IDDeposito ID del movimento di deposito originale (moneta diversa da quella prelevata)
     * @return {@code false} se non è stato fatto nulla (movimenti inesistenti o nessun ID univoco
     *         disponibile per i movimenti generati), vedi {@link #IDScambioDifferito}
     */
    //Descrizioni (campo 5) dei movimenti dello scambio differito: il ruolo per primo, perché la colonna le tronca, e la stessa coda per tutte,
    //così un filtro sul testo le raccoglie. Il testo è solo mostrato, nessun calcolo lo legge. Lo scambio (MS) resta SCAMBIO/VENDITA/ACQUISTO CRYPTO
    static final String DESCRIZIONE_DIFFERITO_CONSEGNA="CONSEGNA PER SCAMBIO DIFFERITO";//prelievo originale
    static final String DESCRIZIONE_DIFFERITO_INCASSO="INCASSO PER SCAMBIO DIFFERITO";//deposito originale
    static final String DESCRIZIONE_DIFFERITO_INGRESSO="INGRESSO TECNICO PER SCAMBIO DIFFERITO";//MT1 con la piattaforma
    static final String DESCRIZIONE_DIFFERITO_POSSESSO="POSSESSO DA CONSEGNARE PER SCAMBIO DIFFERITO";//MT1 con il token X.DA_CONSEGNARE
    static final String DESCRIZIONE_DIFFERITO_USCITA="USCITA TECNICA PER SCAMBIO DIFFERITO";//MT2

    public static boolean CreaMovimentiScambioCryptoDifferito(String IDPrelievo,String IDDeposito){
        return CreaMovimentiScambioCryptoDifferito(IDPrelievo, IDDeposito, "Piattaforma di scambio");
    }

    /**
     * Come {@link #CreaMovimentiScambioCryptoDifferito(String, String)}, ma con il nome del
     * sotto-wallet su cui stanno i tre movimenti sintetici. Serve solo a distinguerli in tabella
     * (es. "Dual Savings" per i Dual Investment di Binance): il sotto-wallet [4] non entra nel
     * calcolo, che ragiona per exchange [3] / gruppo wallet e per campo 18.
     * @param WalletPiattaforma nome del sotto-wallet dei movimenti sintetici
     * @return {@code false} se non è stato fatto nulla, vedi {@link #CreaMovimentiScambioCryptoDifferito(String, String)}
     */
    public static boolean CreaMovimentiScambioCryptoDifferito(String IDPrelievo,String IDDeposito,String WalletPiattaforma){
        //come prima cosa devo generare un nuovo id per il prelievo
        //System.out.println("Creo 3 movimenti");
        String MovimentoPrelievo[]=MappaCryptoWallet.get(IDPrelievo);
        String MovimentoDeposito[]=MappaCryptoWallet.get(IDDeposito);
        if (MovimentoPrelievo==null||MovimentoDeposito==null){
            LoggerGC.ScriviErrore("Scambio differito: movimento non trovato ("+IDPrelievo+" / "+IDDeposito+"), nessuna modifica");
            return false;
        }
        //Gli ID si decidono PRIMA di togliere i due movimenti dalla mappa: se uno non si può generare si
        //rinuncia senza aver toccato nulla, come fa Trasla Orario
        String[] ID=IDScambioDifferito(IDPrelievo, IDDeposito);
        if (ID==null){
            LoggerGC.ScriviErrore("Scambio differito: impossibile generare ID univoci per "+IDPrelievo+" / "+IDDeposito+", nessuna modifica");
            return false;
        }
                    //Rimuovo le movimentazioni perchè devo codificarle con altro id per metterle in ordine corretto
            //E' l'id infatti che da l'ordine alle transazioni
            //poi ricreo i movimenti ma con il nuovo ID
            Funzioni.RimuoviMovimentazioneXID(IDPrelievo);
            Funzioni.RimuoviMovimentazioneXID(IDDeposito);

       // BigDecimal QtaPrelievoValoreAssoluto=new BigDecimal(MovimentoPrelievo[10]).stripTrailingZeros().abs();
       // BigDecimal QtaDepositoValoreAssoluto=new BigDecimal(MovimentoDeposito[13]).stripTrailingZeros().abs();
        //Vado avanti solo se la qta prelevata è maggiore o uguale di quelòla ricevuta
     //   if (QtaPrelievoValoreAssoluto.compareTo(QtaDepositoValoreAssoluto)>=0){
            
        MovimentoPrelievo[5]=DESCRIZIONE_DIFFERITO_CONSEGNA;
        MovimentoDeposito[5]=DESCRIZIONE_DIFFERITO_INCASSO;
        
        

         
        //System.out.println(IDPrelievo);
        String MT1[]=new String[Importazioni.ColonneTabella];
        String MS[]=new String[Importazioni.ColonneTabella];
        String MT2[]=new String[Importazioni.ColonneTabella];
        boolean PrelievoFIAT=IDPrelievo.split("_")[4].equalsIgnoreCase("PF");
        boolean DepositoFIAT=IDDeposito.split("_")[4].equalsIgnoreCase("DF");
        MovimentoPrelievo[0]=ID[0];
        String IDTrasferimento1=ID[1];
        String IDScambio=ID[2];
        String IDTrasferimento2=ID[3];
        MovimentoDeposito[0]=ID[4];
        MT1[0]=IDTrasferimento1;
        MS[0]=IDScambio;
        MT2[0]=IDTrasferimento2;
        /*System.out.println(IDTrasferimento1);
        System.out.println(IDScambio);
        System.out.println(IDTrasferimento2);*/
        MT1[1]=IstanteDepositoPrecedente(IDPrelievo, IDDeposito)?MovimentoDeposito[1]:MovimentoPrelievo[1];
        MS[1]=MovimentoDeposito[1];
        MT2[1]=MovimentoDeposito[1];
        MT1[2]="1 di 1";
        MS[2]="1 di 1";
        MT2[2]="1 di 1";
        MT1[3]=MovimentoPrelievo[3];
        MS[3]=MovimentoPrelievo[3];
        MT2[3]=MovimentoPrelievo[3];
        MT1[4]=WalletPiattaforma;//da mettere defi se il movimento è in defi
        MS[4]=WalletPiattaforma;//da mettere defi se il movimento è in defi
        MT2[4]=WalletPiattaforma;//da mettere defi se il movimento è in defi
        MT1[5]=DESCRIZIONE_DIFFERITO_INGRESSO;
        MS[5]="SCAMBIO CRYPTO";
        if (DepositoFIAT)
        {
            MS[5]="VENDITA CRYPTO";
        }
        if (PrelievoFIAT)
        {
            MS[5]="ACQUISTO CRYPTO";
        }
        MT2[5]=DESCRIZIONE_DIFFERITO_USCITA;
        String MonetaUscita=MovimentoPrelievo[8];
        if (!MovimentoPrelievo[25].isBlank())MonetaUscita=MovimentoPrelievo[25];
        String MonetaEntrata=MovimentoDeposito[11];
        if (!MovimentoDeposito[27].isBlank())MonetaEntrata=MovimentoDeposito[27];
        MT1[6]="-> "+MonetaUscita;
        MS[6]=MonetaUscita+" -> "+MonetaEntrata;
        MT2[6]=MonetaEntrata +" ->";
        
        MS[8]=MovimentoPrelievo[8];
        MT2[8]=MovimentoDeposito[11];        
        MS[9]=MovimentoPrelievo[9];
        MT2[9]=MovimentoDeposito[12];        
        MS[10]=MovimentoPrelievo[10];
        MT2[10]=new BigDecimal(MovimentoDeposito[13]).multiply(new BigDecimal(-1)).stripTrailingZeros().toPlainString();
        
        MT1[11]=MovimentoPrelievo[8];
        MS[11]=MovimentoDeposito[11];
        MT1[12]=MovimentoPrelievo[9];
        MS[12]=MovimentoDeposito[12];
        MT1[13]=new BigDecimal(MovimentoPrelievo[10]).multiply(new BigDecimal(-1)).stripTrailingZeros().toPlainString();
        MS[13]=MovimentoDeposito[13];

        MT1[15]=MovimentoPrelievo[15];
            
            //Il prezzo si prende alla data del deposito, quando lo scambio si conclude, ed e' il valore della
            //moneta RICEVUTA (circolare 30/E p. 50-51): DammiPrezzoTransazione sceglie la gamba in entrata dal
            //2026-09-29. Prima sceglieva la gamba "piu' affidabile", spesso quella ceduta, che negli scambi a
            //termine valutata alla data del deposito si allontana molto dal valore di cio' che si riceve.
            long DatalongDeposito=FunzioniDate.ConvertiDatainLongMinuto(MovimentoDeposito[1]);
            //Moneta Uscita
            Moneta M1 = new Moneta();
            M1.InserisciValori(MovimentoPrelievo[8], MovimentoPrelievo[10], MovimentoPrelievo[26], MovimentoPrelievo[9]);
            //Moneta Entrata
            /*Moneta M2 = new Moneta();
            M2.InserisciValori(MovimentoDeposito[11], MovimentoDeposito[13], MovimentoPrelievo[28], MovimentoPrelievo[12]);*/
            String Prezzo;
            String Rete=Funzioni.TrovaReteDaID(MovimentoPrelievo[0]);
                Moneta M2 = new Moneta();
                M2.InserisciValori(MovimentoDeposito[11], MovimentoDeposito[13], MovimentoDeposito[28], MovimentoDeposito[12]);
                Prezzo=Prezzi.DammiPrezzoTransazione(M1, M2, DatalongDeposito, "0", true, 3, Rete,"");
                // Se il prezzo è uguale a zero allora prendo il prezzo di deposito se esiste
                if(Prezzo.equals("0.00")){
                    Prezzo=MovimentoDeposito[15];
                }

            if(Prezzo.equals("0.00")){
                //Se il prezzo è 0.00 vuol dire che la crypto è senza prezzo
                MS[32]="No";
            }
            MS[15]=new BigDecimal(Prezzo).setScale(2,RoundingMode.HALF_UP).toPlainString();
        
        MT2[15]=MovimentoDeposito[15];
        
        MovimentoPrelievo[18]="PTW - Scambio Differito";
        MT1[18]="DTW - Trasferimento Interno";
        MT2[18]="PTW - Trasferimento Interno";
        MovimentoDeposito[18]="DTW - Scambio Differito"; 
        
        MovimentoPrelievo[20]=IDTrasferimento1+","+IDScambio+","+IDTrasferimento2+","+MovimentoDeposito[0];
        MT1[20]=MovimentoPrelievo[0]+","+IDScambio+","+IDTrasferimento2+","+MovimentoDeposito[0];
        MS[20]=MovimentoPrelievo[0]+","+IDTrasferimento1+","+IDTrasferimento2+","+MovimentoDeposito[0];
        MT2[20]=MovimentoPrelievo[0]+","+IDTrasferimento1+","+IDScambio+","+MovimentoDeposito[0];
        MovimentoDeposito[20]=MovimentoPrelievo[0]+","+IDTrasferimento1+","+IDScambio+","+IDTrasferimento2;
        
        MT1[22]="AU";
        MS[22]="AU";
        MT2[22]="AU";
        
        if (MovimentoDeposito.length>29){ 
            MS[28]=MovimentoDeposito[28];//Entra
            MS[27]=MovimentoDeposito[27];
            MT2[26]=MovimentoDeposito[28];//Esce
            MT2[25]=MovimentoDeposito[27];
            MS[29]=MovimentoDeposito[29];
            MT2[29]=MovimentoDeposito[29];     
          //  System.out.println(MovimentoDeposito[27]+" - "+MovimentoDeposito[28]);
        }
        if (MovimentoPrelievo.length>29){ 
            MT1[28]=MovimentoPrelievo[26];//Entra
            MT1[27]=MovimentoPrelievo[25];
            MS[26]=MovimentoPrelievo[26];//Esce
            MS[25]=MovimentoPrelievo[25];
            //MS[29] resta quello del deposito (scritto sopra): lo scambio sta alla data del deposito, e fino al 2026-11-29 qui
            //lo si sovrascriveva con il timestamp del prelievo (campo solo informativo)
            if (MovimentoDeposito.length<=29) MS[29]=MovimentoPrelievo[29];
            //Con il deposito anteriore MT1 ha l'istante del deposito: [29] (timestamp, solo informativo) lo segue
            MT1[29]=IstanteDepositoPrecedente(IDPrelievo, IDDeposito)&&MovimentoDeposito.length>29?MovimentoDeposito[29]:MovimentoPrelievo[29];  
        //    System.out.println(MovimentoPrelievo[25]+" - "+MovimentoPrelievo[26]);
        }

            //Documento di origine: i tre movimenti generati (trasferimento, scambio, trasferimento) descrivono
            //quello che è successo fra il prelievo e il deposito, quindi risalgono agli stessi file. Va scritto
            //qui perché sono costruiti da zero e non passano dal punto di strozzatura dell'import, che è già
            //stato attraversato dai due movimenti di partenza
            MT1[41]=DocumentiFonte.SoloOrigine(MovimentoPrelievo[41]);
            MS[41]=DocumentiFonte.SoloOrigine(DocumentiFonte.IdDaCampo41(MovimentoPrelievo[41])>0?MovimentoPrelievo[41]:MovimentoDeposito[41]);
            MT2[41]=DocumentiFonte.SoloOrigine(MovimentoDeposito[41]);
            //Tipo di derivato (campo 44, Derivati): stessa provenienza del documento di origine
            Derivati.Marca(MT1,Derivati.Tipo(MovimentoPrelievo));
            Derivati.Marca(MS,Derivati.isDerivato(MovimentoPrelievo)?Derivati.Tipo(MovimentoPrelievo):Derivati.Tipo(MovimentoDeposito));
            Derivati.Marca(MT2,Derivati.Tipo(MovimentoDeposito));
            //Commissioni collegate (CommissioniCollegate): lo scambio è l'operazione a cui la commissione
            //appartiene davvero, quindi ne porta la chiave. Solo lo scambio, non i due trasferimenti, e
            //senza fondere i gruppi del prelievo e del deposito: MS è generato automaticamente e sparisce
            //quando la classificazione viene annullata, mentre una fusione resterebbe
            String ChiavePrelievo=CommissioniCollegate.Chiave(MovimentoPrelievo);
            MS[CommissioniCollegate.CAMPO]=ChiavePrelievo.isEmpty()?CommissioniCollegate.Chiave(MovimentoDeposito):ChiavePrelievo;

            //Deposito prima del prelievo: forma con il token di possesso X.DA_CONSEGNARE (vedi UsaTokenDaConsegnare)
            if (UsaTokenDaConsegnare(MovimentoPrelievo, MovimentoDeposito, WalletPiattaforma)) {
                String DaConsegnare=TokenDaConsegnare.Di(MonetaUscita);
                //Il prelievo esce come X.DA_CONSEGNARE: il motore lo tratta come prima (PTW di scambio differito, nessun effetto sulla pila)
                MovimentoPrelievo[8]=TokenDaConsegnare.Di(MovimentoPrelievo[8]);
                //MT1 fa entrare i token di possesso alla data del deposito, quando la cessione si realizza (principio di cassa)
                MT1[11]=MovimentoPrelievo[8];
                //Scambio e trasferimenti stanno sul wallet del prelievo, non su una piattaforma fittizia: la moneta ricevuta
                //(MT2 la fa uscire dal wallet del prelievo come ogni scambio differito) e quella ceduta sono lì davvero
                MT1[4]=MovimentoPrelievo[4];
                MS[4]=MovimentoPrelievo[4];
                MT2[4]=MovimentoPrelievo[4];
                //Il valore è quello della moneta ceduta (non quello della moneta ricevuta che prezza MS) alla data dello scambio, non a quella
                //del prelievo: è la moneta che resta nel wallet e che il RW e Giacenze a data valorizzano. Senza prezzo si ripiega sul valore dello scambio
                String ValoreCeduta=Prezzi.DammiPrezzoTransazione(M1, null, DatalongDeposito, "0", true, 2, Rete,"");
                MT1[15]=new BigDecimal(ValoreCeduta).signum()==0?MS[15]:ValoreCeduta;
                MT1[5]=DESCRIZIONE_DIFFERITO_POSSESSO;
                MT1[21]="Entrata dei "+MonetaUscita+" già ceduti con lo scambio del "+MovimentoDeposito[1]+" e ancora nel wallet fino al prelievo del "
                        +MovimentoPrelievo[1]+" (token fittizio "+DaConsegnare+", senza costo né plusvalenza: la plusvalenza è nello scambio, per cassa alla data del deposito)";
                MS[21]="Scambio alla data del deposito (principio di cassa): i "+MonetaUscita+" escono ora con la plusvalenza ma restano nel wallet fino al prelievo del "
                        +MovimentoPrelievo[1]+", che li scarica dal token "+DaConsegnare;
                //MT2 non ha un'utilità propria: compensa l'ingresso dei BTC che MS ha già fatto sul wallet del prelievo, perché il
                //deposito reale li registra una seconda volta. Con wallet diversi li sposta anche, con lo stesso wallet è solo la compensazione
                if (MovimentoPrelievo[3].equals(MovimentoDeposito[3])) {
                    MT2[21]="Uscita tecnica dei "+MonetaEntrata+" ricevuti: compensa l'ingresso fatto dallo scambio, perché il deposito reale che segue li registra sullo stesso wallet. "
                            +"Nessun trasferimento vero, il saldo finale è quello del deposito";
                } else {
                    MT2[21]="Uscita dei "+MonetaEntrata+" ricevuti dal wallet del prelievo: compensa l'ingresso fatto dallo scambio, i "+MonetaEntrata
                            +" risultano ricevuti sul wallet del deposito reale che segue";
                }
            }

            Importazioni.RiempiVuotiArray(MT1);
            Importazioni.RiempiVuotiArray(MS);
            Importazioni.RiempiVuotiArray(MT2);

            

            MappaCryptoWallet.put(MovimentoPrelievo[0], MovimentoPrelievo);
            MappaCryptoWallet.put(IDTrasferimento1, MT1);
            MappaCryptoWallet.put(IDScambio, MS);
            MappaCryptoWallet.put(IDTrasferimento2, MT2);
            MappaCryptoWallet.put(MovimentoDeposito[0], MovimentoDeposito);

      //   }
        return true;
    }

    /**
     * Se lo scambio differito va fatto nella forma con il token di possesso {@code X.DA_CONSEGNARE}: il deposito è
     * strettamente anteriore al prelievo (OTC visto da chi incassa prima di spedire), il prelievo è cripto e il
     * deposito cripto o euro (vendita differita, dal 2026-11-29), la moneta ceduta non è SCAM né già un DA_CONSEGNARE, i movimenti stanno sul wallet normale (non sul conto
     * derivati, che ha pila propria con P2, né marcati come derivati) e lo scambio ha la piattaforma predefinita
     * (non "Dual Savings"). Negli altri casi resta la forma con la piattaforma fittizia, e lo stesso vale per uno scarto
     * nello stesso giorno con la moneta ceduta già nel wallet al deposito ({@link #MonetaPresenteAlDeposito}).
     *
     * <p>Con il token la moneta ceduta entra alla data del deposito (MT1) ed esce al prelievo, e il suo possesso si
     * vede nel wallet fra le due date senza saldi negativi, senza pila e senza plusvalenza latente di fine anno.
     * @param Prelievo movimento di prelievo originale, prima della classificazione
     * @param Deposito movimento di deposito originale, prima della classificazione
     * @param WalletPiattaforma sotto-wallet richiesto per i movimenti sintetici
     */
    static boolean UsaTokenDaConsegnare(String[] Prelievo, String[] Deposito, String WalletPiattaforma) {
        if (!MovimentiCollegati.WALLET_PIATTAFORMA_PREDEFINITO.equals(WalletPiattaforma)) return false;
        if (!IstanteDepositoPrecedente(Prelievo[0], Deposito[0])) return false;
        //La moneta ceduta deve essere una cripto (PC). Quella ricevuta puo' essere cripto (DC) o euro (DF): la vendita OTC con il
        //bonifico prima della consegna e' il caso piu' comune di chi incassa prima di spedire. Lo scambio (VC) e l'uscita tecnica
        //degli euro (PF) stanno allo stesso istante sul wallet del prelievo, quindi gli euro non vi restano nemmeno un giorno.
        //Un prelievo in euro (acquisto pagato dopo aver ricevuto la cripto) resta nella forma con la piattaforma: un
        //EUR.DA_CONSEGNARE non avrebbe senso
        String TipoDeposito = Deposito[0].split("_")[4];
        if (!Prelievo[0].split("_")[4].equalsIgnoreCase("PC") || !(TipoDeposito.equalsIgnoreCase("DC") || TipoDeposito.equalsIgnoreCase("DF"))) return false;
        String Moneta=Prelievo[25].isBlank()?Prelievo[8]:Prelievo[25];
        if (Moneta.isBlank()||Funzioni.isSCAM(Moneta)||TokenDaConsegnare.Is(Moneta)||Funzioni.isSCAM(Prelievo[8])||TokenDaConsegnare.Is(Prelievo[8])) return false;
        if (Funzioni.isSCAM(Deposito[11])||TokenDaConsegnare.Is(Deposito[11])) return false;
        if (Derivati.isDerivato(Prelievo)||Derivati.isDerivato(Deposito)) return false;
        if (ContoDerivati.SulContoP2(Prelievo, MappaCryptoWallet)||ContoDerivati.SulContoP2(Deposito, MappaCryptoWallet)) return false;
        //Scarto breve (stesso giorno) con la moneta ceduta già nel wallet: il token non serve, basta la forma con la piattaforma, con l'ingresso
        //alla data del deposito. Il controllo sulla giacenza è la parte che conta: se la moneta ceduta NON c'è ancora al deposito (si compra dopo,
        //prima del prelievo) la pila non ha niente da vendere e il LiFo mancante comparirebbe senza un saldo negativo che lo spieghi: con il token
        //il negativo è dichiarato sulla moneta. Stesso giorno vuol dire anche che l'anno non cambia fra le due date.
        if (Prelievo[0].substring(0,8).equals(Deposito[0].substring(0,8))
                &&MonetaPresenteAlDeposito(Prelievo, Deposito[0])) return false;
        return true;
    }

    /**
     * Se, alla data del deposito, il wallet e il sotto-wallet del prelievo hanno già almeno la quantità di moneta che il prelievo spedirà
     * (somma delle quantità dei movimenti anteriori alla data del deposito, prelievo escluso, la stessa chiave
     * {@code exchange;sotto-wallet;moneta} di {@link Funzioni#ControllaSaldiNegativi}).
     * @return {@code false} se la quantità non basta o non si riesce a leggere: nel dubbio si usa il token
     */
    static boolean MonetaPresenteAlDeposito(String[] Prelievo, String IDDeposito) {
        try {
            String Moneta=Prelievo[8];
            BigDecimal Richiesta=new BigDecimal(Prelievo[10]).abs();
            BigDecimal Saldo=BigDecimal.ZERO;
            for (String[] v : MappaCryptoWallet.values()) {
                if (v[0].equals(Prelievo[0])||v[0].compareTo(IDDeposito)>=0) continue;
                if (!v[3].equals(Prelievo[3])||!v[4].equals(Prelievo[4])) continue;
                if (Moneta.equals(v[8])&&!v[10].isBlank()) Saldo=Saldo.add(new BigDecimal(v[10]));
                if (Moneta.equals(v[11])&&!v[13].isBlank()) Saldo=Saldo.add(new BigDecimal(v[13]));
            }
            return Saldo.compareTo(Richiesta)>=0;
        } catch (NumberFormatException | NullPointerException ex) {
            return false;
        }
    }

    /**
     * @return {@code true} se l'istante del deposito (primo segmento dell'ID, aaaaMMggHHmmss) è strettamente
     *         anteriore a quello del prelievo: lo scambio differito è visto dal lato di chi riceve prima di spedire
     */
    static boolean IstanteDepositoPrecedente(String IDPrelievo, String IDDeposito) {
        String p=IDPrelievo.split("_")[0];
        String d=IDDeposito.split("_")[0];
        return d.compareTo(p)<0;
    }

    /**
     * Gli ID dei cinque movimenti di uno scambio differito, nell'ordine prelievo rinumerato, trasferimento
     * verso la piattaforma (MT1), scambio (MS), trasferimento dalla piattaforma (MT2), deposito rinumerato.
     *
     * <p>MS e MT2 prendono l'istante del <b>deposito</b> e la coda dell'ID del <b>prelievo</b>: due scambi
     * differiti con lo stesso istante di deposito e prelievi con la stessa coda (per Binance la coda è quasi
     * sempre la stessa, e i Dual Investment liquidano tutti allo stesso orario) davano lo stesso ID, e il
     * secondo sovrascriveva in silenzio lo scambio del primo. Per questo i tre movimenti generati passano da
     * {@link MovimentiCrypto#getIDUnivoco}, che incrementa il quarto segmento: l'ordine resta deciso dai
     * prefissi {@code 01}/{@code 02}/{@code 03}. I due originali rinumerati ({@code 00}/{@code 04}) non ci
     * passano: derivano da un ID già univoco, e l'annullamento della classificazione toglie il prefisso
     * aspettandosi di ritrovare l'ID di partenza. Se uno di loro esiste già si rinuncia, per non
     * sovrascriverlo.
     *
     * <p>Non modifica la mappa.
     * @return i cinque ID, o {@code null} se non si possono generare (ID malformato, quarto segmento non
     *         numerico o arrivato a 999, ID rinumerato già occupato)
     */
    static String[] IDScambioDifferito(String IDPrelievo, String IDDeposito) {
        String IDSpezzato[]=IDPrelievo.split("_");
        String IDSpezzatoDeposito[]=IDDeposito.split("_");
        if (IDSpezzato.length<5||IDSpezzatoDeposito.length<5) return null;
        boolean PrelievoFIAT=IDSpezzato[4].equalsIgnoreCase("PF");
        boolean DepositoFIAT=IDSpezzatoDeposito[4].equalsIgnoreCase("DF");
        String Coda="_"+IDSpezzato[2]+"_"+IDSpezzato[3];
        String IDPrelievoNuovo=IDSpezzato[0]+"_00"+IDSpezzato[1]+Coda+"_"+IDSpezzato[4];
        //Se il deposito PRECEDE il prelievo (OTC visto da chi incassa prima di spedire) lo scambio cade alla data del
        //deposito, quando la cessione si realizza per cassa. L'entrata sulla piattaforma della moneta ceduta deve
        //quindi stare alla stessa data, non a quella del prelievo: altrimenti lo scambio vende una moneta non ancora
        //entrata (saldo negativo della piattaforma) e a fine anno la moneta ceduta, ancora nel wallet, non comparirebbe
        String IstanteTrasferimento1=IstanteDepositoPrecedente(IDPrelievo, IDDeposito)?IDSpezzatoDeposito[0]:IDSpezzato[0];
        String IDTrasferimento1=IstanteTrasferimento1+"_01"+IDSpezzato[1]+Coda+(PrelievoFIAT?"_DF":"_DC");
        String CategoriaScambio=PrelievoFIAT?"_AC":DepositoFIAT?"_VC":"_SC";
        String IDScambio=IDSpezzatoDeposito[0]+"_02"+IDSpezzato[1]+Coda+CategoriaScambio;
        String IDTrasferimento2=IDSpezzatoDeposito[0]+"_03"+IDSpezzato[1]+Coda+(DepositoFIAT?"_PF":"_PC");
        String IDDepositoNuovo=IDSpezzatoDeposito[0]+"_04"+IDSpezzatoDeposito[1]+"_"+IDSpezzatoDeposito[2]+"_"+IDSpezzatoDeposito[3]+"_"+IDSpezzatoDeposito[4];
        if (MappaCryptoWallet.containsKey(IDPrelievoNuovo)||MappaCryptoWallet.containsKey(IDDepositoNuovo)) return null;
        IDTrasferimento1=MovimentiCrypto.getIDUnivoco(MappaCryptoWallet, IDTrasferimento1);
        IDScambio=MovimentiCrypto.getIDUnivoco(MappaCryptoWallet, IDScambio);
        IDTrasferimento2=MovimentiCrypto.getIDUnivoco(MappaCryptoWallet, IDTrasferimento2);
        if (IDTrasferimento1==null||IDScambio==null||IDTrasferimento2==null) return null;
        return new String[]{IDPrelievoNuovo,IDTrasferimento1,IDScambio,IDTrasferimento2,IDDepositoNuovo};
    }
    
    
    private void ComboBox_TipoMovimentoItemStateChanged(java.awt.event.ItemEvent evt) {//GEN-FIRST:event_ComboBox_TipoMovimentoItemStateChanged

        //Serve per sistemare le tabelle accessorie e pulsanti in caso di cambiamento su combobox
        //utile sopratutto quando si passa a movimenti di trasferimento
        if (IDTrans==null||IDTrans.isBlank())IDTrans=IDsTrans.toArray()[0].toString();
       
        String sceltaS=ComboBox_TipoMovimento.getSelectedItem().toString();
        if (evt.getStateChange() == ItemEvent.SELECTED){

          if (sceltaS.equals(CB_DC_TRASFERIMENTO)||sceltaS.equals(CB_DC_SCAMBIODIFF)||
                  sceltaS.equals(CB_PC_TRASFERIMENTO)||sceltaS.equals(CB_PC_SCAMBIODIFF)||
                  sceltaS.equals(CB_DF_TRASFERIMENTO)||sceltaS.equals(CB_PF_TRASFERIMENTO)||
                  sceltaS.equals(CB_DC_ANNULLOSPESA))
          {
            TransferSI();
          }
          else
          {
            TransferNO();
          }
        
        }
    }//GEN-LAST:event_ComboBox_TipoMovimentoItemStateChanged

    private void ComboBox_EscursioneMassimaPercentualeItemStateChanged(java.awt.event.ItemEvent evt) {//GEN-FIRST:event_ComboBox_EscursioneMassimaPercentualeItemStateChanged
        // TODO add your handling code here:
     if (evt.getStateChange() == ItemEvent.SELECTED && !RipristinoFiltriInCorso) {
        DatabaseH2.Pers_Opzioni_Scrivi(OPZIONE_ESCURSIONE_PERCENTUALE, evt.getItem().toString());
        ComboBox_TipoMovimentoItemStateChanged(evt);
      //  System.out.println("Elemento selezionato: " + selectedItem);
    }
           

    }//GEN-LAST:event_ComboBox_EscursioneMassimaPercentualeItemStateChanged

    private void ComboBox_EscursioneMassimaGiorniItemStateChanged(java.awt.event.ItemEvent evt) {//GEN-FIRST:event_ComboBox_EscursioneMassimaGiorniItemStateChanged
        // TODO add your handling code here:
        if (evt.getStateChange() == ItemEvent.SELECTED && !RipristinoFiltriInCorso) {
        DatabaseH2.Pers_Opzioni_Scrivi(OPZIONE_ESCURSIONE_GIORNI, evt.getItem().toString());
        ComboBox_TipoMovimentoItemStateChanged(evt);
      //  System.out.println("Elemento selezionato: " + selectedItem);
    }
    }//GEN-LAST:event_ComboBox_EscursioneMassimaGiorniItemStateChanged
                                      
    private void RipristinaFiltriAssociazione(){
        RipristinoFiltriInCorso=true;
        try {
            RipristinaSelezione(ComboBox_EscursioneMassimaPercentuale, OPZIONE_ESCURSIONE_PERCENTUALE);
            RipristinaSelezione(ComboBox_EscursioneMassimaGiorni, OPZIONE_ESCURSIONE_GIORNI);
        } catch (Exception ex) {
            LoggerGC.ScriviErrore("Classificazione: filtri salvati non letti: "+ex.getMessage());
        } finally {
            RipristinoFiltriInCorso=false;
        }
    }

    /** Seleziona il valore salvato se è fra quelli offerti dalla combo, altrimenti lascia il predefinito. */
    private static void RipristinaSelezione(javax.swing.JComboBox<String> combo, String opzione){
        String salvato=DatabaseH2.Pers_Opzioni_Leggi(opzione);
        if (salvato==null) return;
        for (int i=0;i<combo.getItemCount();i++){
            if (combo.getItemAt(i).equals(salvato.trim())){
                combo.setSelectedIndex(i);
                return;
            }
        }
    }

    private void TransferSI(){
                  if (maschera!=null) maschera.MostraAbbinamento(true);
                  Tabella_MovimentiAbbinati.setEnabled(true);
                  jLabel3.setEnabled(true);
                  Tabelle.ColoraRigheTabellaCrypto(Tabella_MovimentiAbbinati);
                  CompilaTabellaMovimetiAssociabili(IDTrans);
    }
    private void TransferNO(){
                  if (maschera!=null) maschera.MostraAbbinamento(false);
                  Tabella_MovimentiAbbinati.setEnabled(false);
                  jLabel3.setEnabled(false);
                  Tabelle.ColoraTabelladiGrigio(Tabella_MovimentiAbbinati);
    }
    
    
    //MAP <ID Analizzato,Lista movimenti coinvolti>
    /**
     * Annulla la classificazione di più gruppi di movimenti collegati, riportando ciascun gruppo
     * alla situazione originale tramite {@link #RiportaTransazioniASituazioneIniziale(String[], String)}.
     * @param PartiConvolte mappa dall'ID del movimento principale all'elenco degli ID dei movimenti
     *                      coinvolti (originali e generati automaticamente) da ripristinare
     * @return insieme degli ID originali (eventualmente rinominati, nel caso di scambi differiti) su
     *         cui è stato effettuato il ripristino
     */
    public static Set<String> RiportaTransazioniASituazioneIniziale(Map<String,String[]> PartiConvolte){
        //In ritorno torno gli IDOriginali che nel frattempo potrebbero cambiare
        Set<String> IDsRitorno=new HashSet<>();
        for(String IDs:PartiConvolte.keySet()){
        String IDPartiConvolte[]=PartiConvolte.get(IDs);
        String IDRitorno;       
        IDRitorno=RiportaTransazioniASituazioneIniziale(IDPartiConvolte,IDs);
        //IDRitorno è uguale all'id originale se non sono state fatte modifiche all'id altrimenti è il nuovo id del movimento
        //può essere diverso solo nel caso di scambi differiti
        IDsRitorno.add(IDRitorno);
        }
        //Ritorno il set con gli ID su cui devo fare le modifiche e una volta tornati allo stato originale
        return IDsRitorno;
    }
    
/**
 * Annulla la classificazione di un gruppo di movimenti collegati, riportandoli alla situazione
 * precedente alla categorizzazione: rimuove i movimenti generati automaticamente (commissione
 * "CM" o reward "RW", marcati "AU"), sommando/sottraendo la relativa quantità e valore al
 * movimento di prelievo originale per compensarne l'effetto, quindi azzera su ciascun movimento
 * residuo descrizione, dettaglio, note e riferimenti incrociati. Se il movimento fa parte di uno
 * scambio differito (creato da {@link #CreaMovimentiScambioCryptoDifferito}), ne ripristina anche
 * l'ID originale rimuovendo il prefisso aggiunto in fase di classificazione. Ripristina infine
 * l'eventuale prezzo precedente salvato in campo 35 (movimenti riclassificati come acquisto o
 * donazione).
 * @param IDPartiConvolte elenco degli ID dei movimenti (originali e generati automaticamente) da ripristinare
 * @param IDOri ID originale del movimento su cui si sta operando
 * @return ID originale, oppure il nuovo ID assegnato al movimento se si trattava di uno scambio differito
 */
public static String RiportaTransazioniASituazioneIniziale(String IDPartiConvolte[],String IDOri){
        //In ritorno torno gli IDOriginali che nel frattempo potrebbero cambiare
        //if (IDPartiConvolte.length<2) return IDOri;
        String IDRitorno=IDOri;
        //Classificazione automatica AAVE (AaveAutomatico): le righe originali della transazione tornano tutte com'erano
        String RipristinoAave=AaveAutomatico.Ripristina(IDPartiConvolte,IDOri,MappaCryptoWallet);
        if (RipristinoAave!=null) return RipristinoAave;
        //Classificazione automatica delle posizioni di liquidità (PosizioniLiquidita): stesso meccanismo
        String RipristinoPosizione=PosizioniLiquidita.Ripristina(IDPartiConvolte,IDOri,MappaCryptoWallet);
        if (RipristinoPosizione!=null) return RipristinoPosizione;

        //1 - Recupero dalla commissione e dalla reward generate la qta e il prezzo che andranno restituiti al movimento
        //di prelievo per far tornare tutto alla situazione originale, poi cancello tutti i movimenti generati
        BigDecimal Generati[]=GeneratiDaCompensare(IDPartiConvolte);
        BigDecimal QtaCommissione=Generati[0];
        BigDecimal PrezzoCommissione=Generati[1];
        BigDecimal QtaReward=Generati[2];
        BigDecimal PrezzoReward=Generati[3];
        //I documenti di supporto che la classificazione aveva collegato (Dual Investment, Subscription...) stanno anche
        //sui suoi generati, che ereditano solo l'origine: sono quelli da togliere agli originali. Righe e non ID,
        //perche' lo scambio differito rinomina gli originali durante il ripristino
        List<String[]> GeneratiRimossi=new ArrayList<>();
        List<String[]> Rimasti=new ArrayList<>();
        for (String ID:IDPartiConvolte){
            String attuale[]=MappaCryptoWallet.get(ID);
            if (attuale!=null&&attuale[22].equalsIgnoreCase("AU")){
                GeneratiRimossi.add(attuale);
                MappaCryptoWallet.remove(ID);
            }else if (attuale!=null) Rimasti.add(attuale);
        }
        Set<Integer> SupportiClassificazione=DocumentiFonte.SupportiDeiGenerati(GeneratiRimossi);

        //Un annullo di spesa con carta lega il rimborso al pagamento, che però è un cashout a sé : si riconosce prima
        //del ripristino, perché il rimborso può essere già stato azzerato quando si arriva al pagamento
        boolean ConAnnulloSpesaCarta = false;
        for (String ID : IDPartiConvolte) {
            String attuale[] = MappaCryptoWallet.get(ID);
            if (attuale != null && attuale[18] != null && attuale[18].trim().startsWith(CAMPO18_ANNULLO_SPESA_CARTA)) ConAnnulloSpesaCarta = true;
        }

        //Faccio il ripristino vero e proprio
        for (String ID : IDPartiConvolte) {

            String attuale[] = MappaCryptoWallet.get(ID);
            if (attuale != null) {

                //Il pagamento di un annullo di spesa con carta non si tocca : perde solo il legame col rimborso.
                //Se è il pagamento stesso il movimento che si sta ripristinando, il ripristino è completo come per ogni altro
                if (ConAnnulloSpesaCarta && !ID.equalsIgnoreCase(IDOri) && ID.split("_")[4].equalsIgnoreCase("PC")) {
                    attuale[20] = "";
                    continue;
                }
                
                //Adesso restano i movimenti che non sono stati generati automaticamente
                if (ID.split("_")[4].equalsIgnoreCase("DC")) {

                    attuale[5] = "DEPOSITO CRYPTO";
                   // System.out.println("Deposito "+attuale[18]+" - "+attuale[19]);

                } else if (ID.split("_")[4].equalsIgnoreCase("PC")) {
                    //Essendo questo il prelievo devo farci delle modifiche sopra
                    //ovvero sistemare un pò di qta e prezzo transazione (posizione 10 e 15)

                    attuale[5] = "PRELIEVO CRYPTO";
                    //Scambio differito con token di possesso: il prelievo torna alla sua moneta
                    attuale[8] = TokenDaConsegnare.Base(attuale[8]);
                    
                   // System.out.println("Prelievo "+attuale[18]+" - "+attuale[19]);
                    if (QtaCommissione != null) {
                        attuale[10] = new BigDecimal(attuale[10]).add(QtaCommissione).toPlainString();
                        attuale[15] = new BigDecimal(attuale[15]).add(PrezzoCommissione).toPlainString();
                    }
                    if (QtaReward != null) {
                        attuale[10] = new BigDecimal(attuale[10]).add(QtaReward).toPlainString();
                        attuale[15] = new BigDecimal(attuale[15]).subtract(PrezzoReward).toPlainString();
                       // attuale[15] = new BigDecimal(attuale[15]).add(PrezzoCommissione).toPlainString();
                    }

                } else if (ID.split("_")[4].equalsIgnoreCase("DF")) {
                    //Giroconto FIAT tra wallet (GirocontiFiat o classificazione manuale)
                    attuale[5] = "DEPOSITO FIAT";
                } else if (ID.split("_")[4].equalsIgnoreCase("PF")) {
                    attuale[5] = "PRELIEVO FIAT";
                    //La commissione del bonifico era stata tolta dal prelievo : torna al suo posto.
                    //Una reward non c'è mai (QtaGirocontoFiatAmmessa la impedisce)
                    if (QtaCommissione != null) {
                        attuale[10] = new BigDecimal(attuale[10]).add(QtaCommissione).toPlainString();
                        attuale[15] = new BigDecimal(attuale[15]).add(PrezzoCommissione).toPlainString();
                    }
                }
                String Old18=attuale[18].trim();
                //Il debito estinto e i dati del registro dei prestiti (Prestiti) li scrive la classificazione: con lei se ne vanno
                Prestiti.TogliDatiRegistro(attuale);
                attuale[18] = "";
                attuale[19] = "";
                attuale[20] = "";//Questi sono i movimenti associati che ovvimante vanno annullati
                attuale[31] = "";//data e ora di fine trasferimento
                
                //Adesso controllo se è un movimento di scambio differito fatto con la nuova funzione
                //Ovvero la seconda parte dell'ID deve iniziare con 00 o con 04
                String[] IDSplittato = attuale[0].split("_");
                if ((Old18.equalsIgnoreCase("PTW - Scambio Differito")
                        || Old18.equalsIgnoreCase("DTW - Scambio Differito"))
                        && (IDSplittato[1].startsWith("00") || IDSplittato[1].startsWith("04"))) 
                {
                    //Appurato che è uno scambio differito gestito con il nuovo metodo ripristo l'id originale al movimento
                    
                    //Recupero ID Originale
                    IDSplittato[1] = IDSplittato[1].substring(2);
                    attuale[0] = String.join("_", IDSplittato);
                    //Cancello movimento con id modificato
                    MappaCryptoWallet.remove(ID);
                    //Se questo è il movimento che sto analizzando cambio anche l'IDTrans che indica appunto il movimento analizzato
                    //non lo facessi poi la funzione andrebbe in errore perchè cercherebbe un movimento che non esiste più.
                    if (ID.equals(IDOri))IDRitorno=attuale[0];
                    //System.out.println("Rimuovo "+ID);
                    //Ricreo il movimenti con l'id Corretto
                    MappaCryptoWallet.put(attuale[0], attuale);

                }
                
                //Un deposito spostato dopo il suo prelievo (OrdineTrasferimenti) riprende l'ID di partenza, come lo scambio
                //differito qui sopra. Se quell'ID nel frattempo è stato occupato il marcatore resta: meglio un ID in più
                //che sovrascrivere un movimento
                String IDSenzaMarcatore = OrdineTrasferimenti.IDSenzaMarcatore(attuale[0]);
                if (IDSenzaMarcatore != null && !MappaCryptoWallet.containsKey(IDSenzaMarcatore)
                        && (attuale[0].split("_")[4].equalsIgnoreCase("DC") || attuale[0].split("_")[4].equalsIgnoreCase("DF"))) {
                    MappaCryptoWallet.remove(attuale[0]);
                    if (attuale[0].equals(IDOri)) IDRitorno = IDSenzaMarcatore;
                    attuale[0] = IDSenzaMarcatore;
                    MappaCryptoWallet.put(attuale[0], attuale);
                }

                //Come ultima cosa controllo se il movimento aveva un vecchio prezzo salvato e lo ripristino
                //Succede se sono dei movimenti successivamente classificati come Acquisto o donazione
                if (attuale[35] != null && !attuale[35].isBlank()) {
                    attuale[15] = attuale[35];
                    attuale[35] = "";
                }
            }
        }
        for (String[] r : Rimasti) DocumentiFonte.TogliSupporti(r, SupportiClassificazione);
        //IDRitorno è uguale all'id originale se non sono state fatte modifiche all'id altrimenti è il nuovo id del movimento
        //può essere diverso solo nel caso di scambi differiti
        //IDsRitorno.add(IDRitorno);
        
        //Ritorno il set con gli ID su cui devo fare le modifiche e una volta tornati allo stato originale
        return IDRitorno;
        //return IDsRitorno;
    }

    /**
     * La commissione ({@code CM}) e la reward ({@code RW}) generate ({@code AU}) classificando un trasferimento fra
     * wallet, fra i movimenti indicati: la classificazione le ha tolte o aggiunte alla quantità e al valore del
     * prelievo, e annullarla le restituisce. Unica lettura per l'annullamento
     * ({@link #RiportaTransazioniASituazioneIniziale(String[], String)}) e per la deduplica dei reimport
     * ({@link #PrelievoPrimaDellaClassificazione}), che non possono divergere.
     * @param IDPartiCoinvolte ID del gruppo (il prelievo e il suo campo 20)
     * @return {qta commissione, valore commissione, qta reward, valore reward}, {@code null} dove manca
     */
    static BigDecimal[] GeneratiDaCompensare(String IDPartiCoinvolte[]) {
        return GeneratiDaCompensare(IDPartiCoinvolte, MappaCryptoWallet);
    }

    /**
     * Come {@link #GeneratiDaCompensare(String[])} su una mappa qualunque di movimenti: serve a chi ha le righe
     * di un gruppo ma non nell'archivio (l'anteprima del ripristino delle modifiche manuali).
     */
    static BigDecimal[] GeneratiDaCompensare(String IDPartiCoinvolte[], Map<String, String[]> Movimenti) {
        BigDecimal Ritorno[] = new BigDecimal[4];
        for (String ID : IDPartiCoinvolte) {
            String attuale[] = ID.isBlank() ? null : Movimenti.get(ID);
            if (attuale == null || !attuale[22].equalsIgnoreCase("AU")) continue;
            String Spezzato[] = ID.split("_");
            if (Spezzato.length < 5) continue;
            if (Spezzato[4].equalsIgnoreCase("CM")) {
                Ritorno[0] = new BigDecimal(attuale[10]);
                Ritorno[1] = new BigDecimal(attuale[15]);
            } else if (Spezzato[4].equalsIgnoreCase("RW")) {
                Ritorno[2] = new BigDecimal(attuale[13]);
                Ritorno[3] = new BigDecimal(attuale[15]);
            }
        }
        return Ritorno;
    }

    /**
     * Il prelievo com'era prima che la classificazione di un trasferimento gli togliesse la commissione o gli
     * aggiungesse la reward generate: la stessa compensazione dell'annullamento, fatta su una copia. Serve alla
     * deduplica dei reimport senza «sovrascrivi», che confronta la quantità con quella del file: con la quantità
     * ridotta la riga del file non veniva riconosciuta e rientrava come doppione.
     * @param Movimento un movimento qualunque dell'archivio
     * @return una copia con la quantità originale, oppure {@code null} se non è un prelievo classificato o se la
     *         classificazione non ne ha cambiato la quantità
     */
    static String[] PrelievoPrimaDellaClassificazione(String Movimento[]) {
        return PrelievoPrimaDellaClassificazione(Movimento, MappaCryptoWallet);
    }

    /** Come {@link #PrelievoPrimaDellaClassificazione(String[])}, con i generati cercati nella mappa indicata. */
    static String[] PrelievoPrimaDellaClassificazione(String Movimento[], Map<String, String[]> Movimenti) {
        if (Movimento == null || Movimento.length < 23 || Funzioni.noData(Movimento[20])
                || "AU".equalsIgnoreCase(Movimento[22])) return null;
        String Spezzato[] = Movimento[0].split("_");
        if (Spezzato.length < 5 || !(Spezzato[4].equalsIgnoreCase("PC") || Spezzato[4].equalsIgnoreCase("PF"))) return null;
        try {
            BigDecimal Generati[] = GeneratiDaCompensare((Movimento[0] + "," + Movimento[20]).split(","), Movimenti);
            //Il prelievo di uno scambio differito con token di possesso porta X.DA_CONSEGNARE: prima della classificazione era X
            boolean DaConsegnare = TokenDaConsegnare.Is(Movimento[8]);
            if (Generati[0] == null && Generati[2] == null && !DaConsegnare) return null;
            BigDecimal Qta = new BigDecimal(Movimento[10]);
            if (Generati[0] != null) Qta = Qta.add(Generati[0]);
            //La reward si restituisce solo a un prelievo crypto, come nell'annullamento
            if (Generati[2] != null && Spezzato[4].equalsIgnoreCase("PC")) Qta = Qta.add(Generati[2]);
            String Copia[] = Movimento.clone();
            Copia[10] = Qta.toPlainString();
            Copia[8] = TokenDaConsegnare.Base(Copia[8]);
            return Copia;
        } catch (NumberFormatException ex) {
            return null;
        }
    }
    
    

    /**
     * Intervallo in cui deve cadere la data di un movimento candidato come controparte di uno scambio
     * differito: {@code giorniMs} da entrambe le parti, con almeno 24 ore. Di solito il deposito segue il
     * prelievo (chi paga spedisce e poi riceve), ma dal 2026-11-29 anche il verso opposto ha l'escursione scelta
     * dall'utente: l'OTC visto da chi incassa prima di spedire (BTC o euro ricevuti, ETH spediti giorni dopo) si
     * classifica con il token {@code X.DA_CONSEGNARE} ({@link #UsaTokenDaConsegnare}), e con le sole 24 ore di
     * prima non compariva mai fra i candidati. La parte "inversa" pesa comunque di più nell'ordine dei candidati
     * ({@link #PENALITA_ORDINE_TEMPORALE}) e la tabella la dichiara ({@link #NOTA_DEPOSITO_PRIMA}). Prima del
     * 2026-10-11 la data del candidato veniva spostata di {@code giorniMs} e poi confrontata con un intervallo
     * già spostato: il risultato era [attuale, attuale + giorni + 24 ore] (o il suo speculare).
     * @param prelievoAttuale vero se il movimento che si sta classificando è un prelievo (oggi non cambia l'intervallo)
     * @param dataOraAttuale data del movimento attuale in millisecondi
     * @param giorniMs escursione massima scelta dall'utente, in millisecondi
     * @return {minimo, massimo} della data del candidato, estremi inclusi
     */
    static long[] FinestraScambioDifferito(boolean prelievoAttuale, long dataOraAttuale, long giorniMs) {
        final long Giorno = 86400000L;
        long Inverso = Math.max(giorniMs, Giorno);
        if (prelievoAttuale) return new long[]{dataOraAttuale - Inverso, dataOraAttuale + giorniMs};
        return new long[]{dataOraAttuale - giorniMs, dataOraAttuale + Inverso};
    }

    /**
     * Aggiunte alla descrizione di un candidato dello scambio differito il cui deposito precede il prelievo, rispetto al movimento
     * che si classifica: un deposito che viene prima del prelievo, o un prelievo che viene dopo il deposito. Corte perché la
     * colonna del tipo è stretta (circa 200 pixel: «DEPOSITO CRYPTO (prima)» ci sta, una frase intera veniva troncata).
     */
    static final String NOTA_DEPOSITO_PRIMA = " (prima)";
    static final String NOTA_PRELIEVO_DOPO = " (dopo)";

    /** La nota per un candidato, vuota se l'abbinamento ha l'ordine normale (deposito dopo il prelievo). */
    static String NotaOrdineInverso(String IDAttuale, String IDCandidato) {
        if (!CandidatoConDepositoPrima(IDAttuale, IDCandidato)) return "";
        return isPrelievo(IDAttuale) ? NOTA_DEPOSITO_PRIMA : NOTA_PRELIEVO_DOPO;
    }

    /**
     * Vero se, abbinando il movimento attuale al candidato in uno scambio differito, il deposito verrebbe prima del
     * prelievo (stessa regola di {@link #IstanteDepositoPrecedente}, sui due ID).
     */
    static boolean CandidatoConDepositoPrima(String IDAttuale, String IDCandidato) {
        return isPrelievo(IDAttuale) ? IstanteDepositoPrecedente(IDAttuale, IDCandidato) : IstanteDepositoPrecedente(IDCandidato, IDAttuale);
    }

    /** Scarto massimo in percentuale fra il valore in euro del candidato e quello del movimento, per evidenziarlo nello scambio differito. */
    static final BigDecimal TOLLERANZA_VALORE_DIFFERITO = new BigDecimal("5");

    /**
     * Vero se i due valori in euro (in valore assoluto) differiscono al massimo di {@code percentuale} per cento
     * dal valore del movimento attuale. Un valore attuale nullo o non numerico non evidenzia nulla, come un candidato non numerico.
     */
    static boolean ValoriVicini(String valoreAttuale, String valoreCandidato, BigDecimal percentuale) {
        BigDecimal attuale = NumeroAssoluto(valoreAttuale);
        if (attuale.signum() == 0) return false;
        if (valoreCandidato == null || valoreCandidato.isBlank()) return false;
        try {
            BigDecimal candidato = new BigDecimal(valoreCandidato.trim()).abs();
            BigDecimal scarto = candidato.subtract(attuale).abs();
            return scarto.compareTo(attuale.multiply(percentuale).divide(new BigDecimal(100))) <= 0;
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    /** Finestra di confronto della data per un trasferimento tra wallet: 24 ore, la stessa in cui si cercano i candidati. */
    static final long FINESTRA_TRASFERIMENTO_MS = 86400000L;
    /** Peso aggiunto al punteggio di un candidato che sta dalla parte "sbagliata" nel tempo (deposito prima del prelievo o viceversa). */
    static final BigDecimal PENALITA_ORDINE_TEMPORALE = new BigDecimal("0.5");
    /** Quanto può superare il punteggio del migliore un altro candidato per essere evidenziato anch'esso (pari merito). */
    static final BigDecimal MARGINE_PARI_MERITO = new BigDecimal("0.25");

    /**
     * Esito della valutazione dei candidati di un abbinamento.
     * @param valoriVicini ID dei candidati il cui valore in euro è entro la tolleranza da quello del movimento
     * @param probabili ID dei candidati più probabili: valore entro la tolleranza e, fra questi, il punteggio migliore
     *                  (con data e valore insieme) più gli eventuali pari merito
     */
    record EvidenziatiAbbinamento(Set<String> valoriVicini, Set<String> probabili) { }

    /** Quantità della gamba che interessa di un movimento: quella uscita per un prelievo, quella entrata per un deposito. */
    private static String QtaGamba(String[] v) {
        return isPrelievo(v[0]) ? v[10] : v[13];
    }

    /**
     * Sceglie i candidati da evidenziare per un abbinamento, usando insieme data e ora e valore in euro. Il valore è
     * quello che il programma ha calcolato ({@link #ValoreOriginale}), non quello eventualmente scelto a mano.
     * <p>Un candidato può essere "più probabile" solo se il suo valore è entro {@link #TOLLERANZA_VALORE_DIFFERITO}
     * dal movimento attuale. Fra questi il punteggio è la somma di due termini, ciascuno riportato alla propria scala
     * perché nessuno pesi più dell'altro: lo scarto di valore diviso la tolleranza e la distanza nel tempo divisa
     * {@code finestraMs}. A questo si aggiunge {@link #PENALITA_ORDINE_TEMPORALE} se il candidato sta dalla parte
     * sbagliata (il deposito deve seguire il prelievo). Vince il punteggio più basso, e sono evidenziati anche i
     * candidati che lo superano di meno di {@link #MARGINE_PARI_MERITO}, perché due quasi uguali vanno visti
     * entrambi.</p>
     * <p>Per un trasferimento fra wallet la moneta è la stessa: se il valore manca (token senza prezzo) al suo posto
     * si usa lo scarto di quantità. Per lo scambio differito, con monete diverse, senza valore un candidato non è
     * valutabile.</p>
     * @param attuale il movimento che si sta classificando
     * @param candidati i movimenti proposti come controparte
     * @param trasferimento vero per un trasferimento fra wallet, falso per uno scambio differito
     * @param finestraMs ampiezza della finestra temporale di ricerca, in millisecondi
     */
    static EvidenziatiAbbinamento ValutaCandidati(String[] attuale, List<String[]> candidati, boolean trasferimento, long finestraMs) {
        Set<String> Vicini = new HashSet<>();
        Map<String, BigDecimal> Punteggi = new HashMap<>();
        String ValoreAttuale = ValoreOriginale(attuale);
        BigDecimal QtaAttuale = NumeroAssoluto(QtaGamba(attuale));
        long DataAttuale = FunzioniDate.ConvertiDatainLongMinuto(attuale[1]);
        boolean AttualePrelievo = isPrelievo(attuale[0]);
        BigDecimal Finestra = new BigDecimal(Math.max(1L, finestraMs));
        for (String[] v : candidati) {
            String ValoreCandidato = ValoreOriginale(v);
            BigDecimal Scarto;
            if (ValoriVicini(ValoreAttuale, ValoreCandidato, TOLLERANZA_VALORE_DIFFERITO)) {
                Vicini.add(v[0]);
            }
            BigDecimal ValoreA = NumeroAssoluto(ValoreAttuale);
            BigDecimal ValoreC = NumeroAssoluto(ValoreCandidato);
            if (ValoreA.signum() != 0 && ValoreC.signum() != 0) {
                Scarto = ValoreC.subtract(ValoreA).abs().divide(ValoreA, 10, RoundingMode.HALF_UP);
            } else if (trasferimento && QtaAttuale.signum() != 0 && NumeroAssoluto(QtaGamba(v)).signum() != 0) {
                Scarto = NumeroAssoluto(QtaGamba(v)).subtract(QtaAttuale).abs().divide(QtaAttuale, 10, RoundingMode.HALF_UP);
            } else {
                continue;
            }
            BigDecimal Tolleranza = TOLLERANZA_VALORE_DIFFERITO.divide(new BigDecimal(100));
            if (Scarto.compareTo(Tolleranza) > 0) continue;
            long Distanza = FunzioniDate.ConvertiDatainLongMinuto(v[1]) - DataAttuale;
            BigDecimal Punteggio = Scarto.divide(Tolleranza, 10, RoundingMode.HALF_UP)
                    .add(new BigDecimal(Math.abs(Distanza)).divide(Finestra, 10, RoundingMode.HALF_UP));
            //Il deposito segue il prelievo: la controparte dalla parte opposta pesa di più, ma non esclude (gli orari
            //di exchange diversi possono non coincidere)
            if (AttualePrelievo ? Distanza < 0 : Distanza > 0) Punteggio = Punteggio.add(PENALITA_ORDINE_TEMPORALE);
            Punteggi.put(v[0], Punteggio);
        }
        Set<String> Probabili = new HashSet<>();
        if (!Punteggi.isEmpty()) {
            BigDecimal Migliore = Collections.min(Punteggi.values());
            BigDecimal Limite = Migliore.add(MARGINE_PARI_MERITO);
            for (Map.Entry<String, BigDecimal> e : Punteggi.entrySet()) {
                if (e.getValue().compareTo(Limite) <= 0) Probabili.add(e.getKey());
            }
        }
        return new EvidenziatiAbbinamento(Vicini, Probabili);
    }

    /**
     * Mette nella tabella dei candidati le righe, segna quelle da evidenziare e porta in vista la prima delle
     * più probabili (senza selezionarla: l'abbinamento agisce sulla riga selezionata, e un OK distratto su una riga già
     * scelta dal programma sarebbe una classificazione fiscale sbagliata).
     * @param righe righe del modello, nello stesso ordine di {@code movimenti}
     * @param movimenti i movimenti candidati, da cui {@link #ValutaCandidati} ricava i punteggi
     */
    private void MostraCandidati(DefaultTableModel modello, List<String[]> righe, List<String[]> movimenti,
            String[] attuale, boolean trasferimento, long finestraMs) {
        for (String[] riga : righe) modello.addRow(riga);
        EvidenziatiAbbinamento ev = ValutaCandidati(attuale, movimenti, trasferimento, finestraMs);
        Tabella_MovimentiAbbinati.putClientProperty(Tabelle.PROP_VALORI_VICINI, ev.valoriVicini());
        Tabella_MovimentiAbbinati.putClientProperty(Tabelle.PROP_CANDIDATI_PROBABILI, ev.probabili());
        for (int i = 0; i < righe.size(); i++) {
            if (ev.probabili().contains(righe.get(i)[0])) {
                final int modelRow = i;
                SwingUtilities.invokeLater(() -> {
                    int view = Tabella_MovimentiAbbinati.convertRowIndexToView(modelRow);
                    if (view >= 0) {
                        Tabella_MovimentiAbbinati.scrollRectToVisible(Tabella_MovimentiAbbinati.getCellRect(view, 0, true));
                    }
                });
                break;
            }
        }
    }

    /**
     * Popola la tabella dei movimenti potenzialmente associabili al movimento {@code ID}, in base al
     * tipo di classificazione selezionata in {@code ComboBox_TipoMovimento} ("trasferimento tra
     * wallet" o "scambio differito"). Cerca tra tutti i movimenti non ancora generati
     * automaticamente quelli di tipo opposto (prelievo/deposito), con moneta compatibile (identica
     * per i trasferimenti tra wallet, diversa per gli scambi differiti), quantità entro
     * l'escursione percentuale massima configurata e distanza temporale entro il numero di giorni
     * configurato, proponendoli come possibili controparti da abbinare manualmente.
     * @param ID ID del movimento per cui cercare i movimenti associabili
     */
    public void CompilaTabellaMovimetiAssociabili(String ID) {
        DefaultTableModel ModelloTabellaDepositiPrelievi = (DefaultTableModel) this.Tabella_MovimentiAbbinati.getModel();
        Tabelle.Funzioni_PulisciTabella(ModelloTabellaDepositiPrelievi);
        Tabella_MovimentiAbbinati.putClientProperty(Tabelle.PROP_VALORI_VICINI, null);
        Tabella_MovimentiAbbinati.putClientProperty(Tabelle.PROP_CANDIDATI_PROBABILI, null);
        //Tabelle.ColoraRigheTabellaCrypto(jTable2);
        Map<String, String[]> MappaAlias = DatabaseH2.Pers_GruppoAlias_LeggiTabella();
        String attuale[] = MappaCryptoWallet.get(ID);
        long DataOraAttuale = FunzioniDate.ConvertiDatainLongMinuto(attuale[1]);
        String TipoMovimentoAttuale = attuale[0].split("_")[4].trim();
        String WalletAttuale=attuale[3]+attuale[4];
        String TipoMovimentoRichiesto;
        Set<String> SetMovimentiRichiesti;
        String MonetaAttuale;
        BigDecimal QtaAttuale;
        long Giorni=Long.parseLong(ComboBox_EscursioneMassimaGiorni.getSelectedItem().toString())*86400000;
        String Escursione=ComboBox_EscursioneMassimaPercentuale.getSelectedItem().toString();
        BigDecimal escursioneMassima = new BigDecimal(Escursione);
       // System.out.println(ComboBox_TipoMovimento);
       
       //1 - TRASMERIMENTI TRA WALLET
        if (ComboBox_TipoMovimento.getSelectedItem()!=null&&ComboBox_TipoMovimento.getSelectedItem().toString().contains("TRASFERIMENTO TRA WALLET")) {
            //Permetto di classificare movimenti in cui il deposito è più alto del prelievo solo se la differenza è inferiore allo 0,1%
            BigDecimal EscursioneContraria=new BigDecimal(0.1);
            BigDecimal QtaAttualeMax;
            BigDecimal QtaAttualeMin;
            //Un giroconto FIAT si abbina a un FIAT (PF<->DF), uno crypto a un crypto (PC<->DC)
            boolean Fiat = isFiat(attuale[0]);
            if (isPrelievo(attuale[0])) {
                MonetaAttuale = attuale[8].trim();
                QtaAttuale = new BigDecimal(attuale[10]).stripTrailingZeros();
                TipoMovimentoRichiesto = Fiat ? "DF" : "DC";
                QtaAttualeMin = QtaAttuale.subtract(QtaAttuale.multiply(escursioneMassima).divide(new BigDecimal(100))).abs();
                QtaAttualeMax = QtaAttuale.add(QtaAttuale.multiply(EscursioneContraria).divide(new BigDecimal(100))).abs();
            } else {
                MonetaAttuale = attuale[11].trim();
                QtaAttuale = new BigDecimal(attuale[13]).stripTrailingZeros();
                TipoMovimentoRichiesto = Fiat ? "PF" : "PC";
                QtaAttualeMin = QtaAttuale.subtract(QtaAttuale.multiply(EscursioneContraria).divide(new BigDecimal(100))).abs();
                QtaAttualeMax = QtaAttuale.add(QtaAttuale.multiply(escursioneMassima).divide(new BigDecimal(100))).abs();
            }
            
          //  BigDecimal QtaAttualeMax = QtaAttuale.add(QtaAttuale.multiply(escursioneMassima).divide(new BigDecimal(100))).abs();
          //  BigDecimal QtaAttualeMin = QtaAttuale.subtract(QtaAttuale.multiply(escursioneMassima).divide(new BigDecimal(100))).abs();

            // a questo punto in tabella metto le righe che soddisfano le seguenti condizioni
            //1 - La moneta deve essere la stessa
            //2 - Il movimento deve essere opposto
            //3 - Qta deve essere compreso tra qtaMax e QtaMin che sono un 5%
            //4 - il movimento deve essere fatto nel giro di max 24 ore dopo quello analizzata e massimo 24 ore prima
            //5 - La qta uscita non deve essere mai inferiore alla qta ricevuta
            //6 - Exchange+Wallet non deve essere lo stesso (DA FARE!!!!!!!!!!!!!!!!)
            
            List<String[]> RigheCandidati = new ArrayList<>();
            List<String[]> MovimentiCandidati = new ArrayList<>();
            for (String[] v : MappaCryptoWallet.values()) {
                String TipoMovimento = v[0].split("_")[4].trim();
                if (v[22]!=null&&!v[22].equalsIgnoreCase("AU")&&TipoMovimento.equalsIgnoreCase(TipoMovimentoRichiesto)) {
                    String WalletRiferimento=v[3]+v[4];
                    BigDecimal Qta;
                    BigDecimal QtanoABS;
                    //BigDecimal DiffPrec;
                    String Moneta;
                    long DataOra = FunzioniDate.ConvertiDatainLongMinuto(v[1]);
                    long DataMinima=DataOraAttuale- 86400000;
                    long DataMassima=DataOraAttuale+ 86400000;
                    if (TipoMovimento.equalsIgnoreCase("DC")||TipoMovimento.equalsIgnoreCase("DF"))
                    {
                        Qta = new BigDecimal(v[13]).abs();
                        QtanoABS = new BigDecimal(v[13]);
                       /* if (Funzioni.isBigDecimalNonZero(v[13])){
                            DiffPrec = QtaAttuale.divide(new BigDecimal(v[13]),10,RoundingMode.HALF_UP).subtract(BigDecimal.ONE).abs();
                        }else DiffPrec = null;*/
                        Moneta = v[11].trim();

                    } else// if (TipoMovimento.equalsIgnoreCase("PC"))
                    {                       
                        Qta = new BigDecimal(v[10]).abs();
                        QtanoABS = new BigDecimal(v[10]);
                       /* if (Funzioni.isBigDecimalNonZero(v[10])){
                            DiffPrec = QtaAttuale.divide(new BigDecimal(v[10]),10,RoundingMode.HALF_UP).subtract(BigDecimal.ONE).abs();
                        }
                        else DiffPrec = null;*/
                        Moneta = v[8].trim();
                    }

                    if (Qta != null &&/* DiffPrec != null && */Moneta != null
                            && MonetaAttuale.equals(Moneta)
                            && Qta.compareTo(QtaAttualeMax) <= 0 && Qta.compareTo(QtaAttualeMin) >= 0
                            && DataOra < (DataMassima)
                            && DataOra > (DataMinima)
                            && !WalletRiferimento.equals(WalletAttuale)
                           // && DiffPrec.compareTo(new BigDecimal(1)) <= 0
                            ) 
                    {
                        String riga[] = new String[9];
                        riga[0] = v[0];
                        riga[1] = FunzioniDate.DataOraAlSecondo(v);
                        riga[2] = v[3];
                        riga[3] = v[5];
                        riga[4] = Moneta;
                        riga[5] = QtanoABS.stripTrailingZeros().toPlainString();
                        riga[6] = v[18];
                        riga[7] = v[15];
                        riga[8] = AliasGruppoWallet(v[3], MappaAlias);
                        
                        RigheCandidati.add(riga);
                        MovimentiCandidati.add(v);

                    }

                    //   ModelloTabellaDepositiPrelievi.addRow(riga); 
                }
            }
            //Data e valore dicono quali candidati sono i più probabili, vedi ValutaCandidati
            MostraCandidati(ModelloTabellaDepositiPrelievi, RigheCandidati, MovimentiCandidati, attuale, true, FINESTRA_TRASFERIMENTO_MS);

            
            //PARTE RELATIVA ASCAMBIO DIFFERITO
        }else if (ComboBox_TipoMovimento.getSelectedItem()!=null&&ComboBox_TipoMovimento.getSelectedItem().toString().contains("SCAMBIO CRYPTO DIFFERITO")) {
           // System.out.println("Differito");
           
           //Intervallo in cui deve cadere la data del candidato (non quella del movimento attuale)
           long FinestraMin;
           long FinestraMax;
            if (TipoMovimentoAttuale.equalsIgnoreCase("PC")) {
                MonetaAttuale = attuale[8].trim();
                SetMovimentiRichiesti = Set.of("DC", "DF");
            } else {
                MonetaAttuale = attuale[11].trim();
                SetMovimentiRichiesti = Set.of("PC", "PF");
            }
            long[] Finestra = FinestraScambioDifferito(TipoMovimentoAttuale.equalsIgnoreCase("PC"), DataOraAttuale, Giorni);
            FinestraMin = Finestra[0];
            FinestraMax = Finestra[1];
            //I candidati il cui valore in euro e' entro il 5% da quello del movimento attuale si evidenziano in verde,
            //i più probabili per data e valore insieme (ValutaCandidati) colorano tutta la riga
            List<String[]> RigheCandidati = new ArrayList<>();
            List<String[]> MovimentiCandidati = new ArrayList<>();
            //In questo caso i movimenti per essere accettati bisogna che abbiano le seguenti carattaristiche
            //1 - Devono essere del tipo movimento opposto a quello del movimento evidenziato
            //2 - Devono essere di una moneta con nome differente (questo limite lo tolgo)
            //3 - Non deve essere passato più di 1 mese 
            //(Metto un mese per gestire anche casi come GMR in cui i soldi li caricavi in una piattaforma e quando pronto il cambio di contratto ti giravano i nuovi token)
            for (String[] v : MappaCryptoWallet.values()) {
               // System.out.println("Differito");
                String TipoMovimento = v[0].split("_")[4].trim();
                if (v[22]!=null&&!v[22].equalsIgnoreCase("AU")&&SetMovimentiRichiesti.contains(TipoMovimento.toUpperCase())) {
                    
                    BigDecimal QtanoABS = null;
                    String Moneta = null;
                    long DataOra = 0;
                    
                    if (TipoMovimento.equalsIgnoreCase("DC")||TipoMovimento.equalsIgnoreCase("DF"))
                    {
                        QtanoABS = new BigDecimal(v[13]);
                        Moneta = v[11].trim();
                        DataOra = FunzioniDate.ConvertiDatainLongMinuto(v[1]);

                    } else if (TipoMovimento.equalsIgnoreCase("PC")||TipoMovimento.equalsIgnoreCase("PF"))
                    {
                        QtanoABS = new BigDecimal(v[10]);
                        DataOra = FunzioniDate.ConvertiDatainLongMinuto(v[1]);
                        Moneta = v[8].trim();
                    }
                    if (Moneta != null && QtanoABS!=null
                           // && !MonetaAttuale.equalsIgnoreCase(Moneta)  //TOLGO MOMENTANEAMENTE QUESTO FILTRO, DA VALUTARE CON CALMA
                            && DataOra <= FinestraMax
                            && DataOra >= FinestraMin
                            ) 
                    {
                                            
                        String riga[] = new String[9];
                        riga[0] = v[0];
                        riga[1] = FunzioniDate.DataOraAlSecondo(v);
                        riga[2] = v[3];
                        //L'abbinamento con il deposito prima del prelievo crea una forma diversa (token X.DA_CONSEGNARE): si dice
                        riga[3] = v[5] + NotaOrdineInverso(attuale[0], v[0]);
                        riga[4] = Moneta;
                        riga[5] = QtanoABS.stripTrailingZeros().toPlainString();
                        riga[6] = v[18];
                        riga[7] = v[15];
                        riga[8] = AliasGruppoWallet(v[3], MappaAlias);
                        RigheCandidati.add(riga);
                        MovimentiCandidati.add(v);
                    
                    }
                }}
            MostraCandidati(ModelloTabellaDepositiPrelievi, RigheCandidati, MovimentiCandidati, attuale, false, Math.max(Giorni, FINESTRA_TRASFERIMENTO_MS));
            
        }else if (ComboBox_TipoMovimento.getSelectedItem()!=null&&ComboBox_TipoMovimento.getSelectedItem().toString().equals(CB_DC_ANNULLOSPESA)) {
            //ANNULLO SPESA CARTA : i pagamenti che il rimborso può annullare, dal più recente
            List<String[]> Candidati = new ArrayList<>();
            for (String[] v : MappaCryptoWallet.values()) {
                if (PagamentoAbbinabileAnnullo(attuale, v, Giorni)) Candidati.add(v);
            }
            Collections.reverse(Candidati);
            for (String[] v : Candidati) {
                String riga[] = new String[9];
                riga[0] = v[0];
                riga[1] = FunzioniDate.DataOraAlSecondo(v);
                riga[2] = v[3];
                riga[3] = v[5];
                riga[4] = v[8].trim();
                riga[5] = new BigDecimal(v[10]).stripTrailingZeros().toPlainString();
                riga[6] = v[18];
                riga[7] = v[15];
                riga[8] = AliasGruppoWallet(v[3], MappaAlias);
                ModelloTabellaDepositiPrelievi.addRow(riga);
            }
        }
    }

    /**
     * Un movimento che l'annullo di una spesa con carta può annullare : un prelievo classificato come cashout
     * ({@code PCO}), non generato, non già abbinato, fatto prima del rimborso e al massimo {@code giorniMs} prima.
     * Moneta e wallet sono liberi : il rimborso può arrivare in un altro token e su un altro wallet.
     * @param rimborso il deposito che si sta classificando
     * @param candidato il movimento da valutare
     * @param giorniMs finestra massima fra pagamento e rimborso, in millisecondi
     */
    static boolean PagamentoAbbinabileAnnullo(String[] rimborso, String[] candidato, long giorniMs) {
        if (candidato == null || candidato[0] == null || candidato[0].split("_").length < 5) return false;
        if (!candidato[0].split("_")[4].trim().equalsIgnoreCase("PC")) return false;
        if (candidato[22] == null || candidato[22].equalsIgnoreCase("AU")) return false;
        if (candidato[18] == null || !candidato[18].contains("PCO")) return false;
        //Già abbinato ad altro : lo stesso rimborso che si riclassifica non conta
        if (candidato[20] != null && !candidato[20].isBlank() && !CitaID(candidato[20], rimborso[0])) return false;
        long DataRimborso = FunzioniDate.ConvertiDatainLongMinuto(rimborso[1]);
        long DataPagamento = FunzioniDate.ConvertiDatainLongMinuto(candidato[1]);
        return DataPagamento <= DataRimborso && DataPagamento >= DataRimborso - giorniMs;
    }

    /** Vero se l'elenco di ID separati da virgola ({@code [20]}) contiene {@code ID}, senza badare alle maiuscole. */
    private static boolean CitaID(String elenco, String ID) {
        for (String c : elenco.split(",")) if (c.trim().equalsIgnoreCase(ID)) return true;
        return false;
    }

    /**
     * Costo di carico proposto per il token riaccreditato da un annullo di spesa con carta : il valore in euro del
     * pagamento (non il suo prezzo unitario, perché il rimborso può essere in un altro token). Se il rimborso è dello
     * stesso token ma di quantità minore, il valore si riduce in proporzione. Senza pagamento abbinato, il valore del
     * deposito stesso (il prezzo di mercato al momento del rimborso).
     * @param rimborso il deposito
     * @param pagamento il prelievo abbinato, o {@code null}
     * @return il valore in euro, a due decimali
     */
    static String ValoreProposto_AnnulloSpesaCarta(String[] rimborso, String[] pagamento) {
        //Un deposito già classificato come acquisto ha in [15] il valore scelto, e quello originale in [35]
        BigDecimal Valore = new BigDecimal(ValoreOriginale(rimborso));
        if (pagamento != null) {
            Valore = NumeroAssoluto(pagamento[15]);
            BigDecimal QtaPagata = NumeroAssoluto(pagamento[10]);
            BigDecimal QtaRimborsata = NumeroAssoluto(rimborso[13]);
            String MonetaPagata = pagamento[8] == null ? "" : pagamento[8].trim();
            String MonetaRimborsata = rimborso[11] == null ? "" : rimborso[11].trim();
            if (MonetaPagata.equals(MonetaRimborsata) && QtaPagata.signum() > 0
                    && QtaRimborsata.compareTo(QtaPagata) < 0) {
                Valore = Valore.multiply(QtaRimborsata).divide(QtaPagata, VarStatiche.DecimaliCalcoli, RoundingMode.HALF_UP);
            }
        }
        return Valore.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    /** Il valore assoluto di un numero scritto in un campo del movimento, zero se il campo è vuoto o non è un numero. */
    private static BigDecimal NumeroAssoluto(String testo) {
        try {
            return new BigDecimal(testo.trim()).abs();
        } catch (NumberFormatException | NullPointerException e) {
            return BigDecimal.ZERO;
        }
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton Bottone_Annulla;
    private javax.swing.JButton Bottone_OK;
    private javax.swing.JComboBox<String> ComboBox_EscursioneMassimaGiorni;
    private javax.swing.JComboBox<String> ComboBox_EscursioneMassimaPercentuale;
    private javax.swing.JComboBox<String> ComboBox_TipoMovimento;
    private javax.swing.JTable Tabella_MovimentiAbbinati;
    private javax.swing.JTextArea TextArea_Note;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel jLabel2;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JLabel jLabel4;
    private javax.swing.JLabel jLabel5;
    private javax.swing.JLabel jLabel_EscursioneMassima;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JScrollPane jScrollPane2;
    private javax.swing.JScrollPane jScrollPane3;
    private javax.swing.JTable jTable1;
    // End of variables declaration//GEN-END:variables
}
