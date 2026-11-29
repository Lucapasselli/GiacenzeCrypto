/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/GUIForms/JFrame.java to edit this template
 */
package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale.MappaCryptoWallet;
import static com.giacenzecrypto.giacenze_crypto.Principale.Mappa_Wallet;
//import static com.giacenzecrypto.giacenze_crypto.Prezzi.MappaWallets;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.ImageIcon;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableModel;

/**
 *
 * @author luca.passelli
 */

/*
Funzioni da sistemare per aggiungere nuova rete

-> Prezzi.RecuperaCoinsCoingecko
-> Funzioni.CompilaMappaChain
-> GestioneWallets

*/
public class GUI_GestioneWallets extends javax.swing.JDialog {

    private static final long serialVersionUID = 1L;

    /**
     * Creates new form GestioneWallets
     */

    
    public boolean TabellaDaAggiornare=false;

    /** Codice rete (come sta nei dati: {@code ARB}, {@code BTC}, …) → nome del file del logo */
    private Map<String, String> LoghiPerRete = Map.of();

    public GUI_GestioneWallets() {
        ImageIcon icon = new ImageIcon(VarStatiche.getPathRisorse()+"logo.png");
        this.setIconImage(icon.getImage());
        initComponents();
        Tabelle.Tabelle_ApplicaHeaderBoldCentrato(TabellaWallets);
        AggiungiVoceEtherFi();
        MostraLoghiRete();
    }

    /**
     * Aggiunge "ether.fi Cash (OP)" all'elenco delle reti, subito dopo Optimism (in fondo se Optimism non c'è). Il wallet si
     * salva comunque su OP: la voce serve a chi non sa che un conto ether.fi sta su Optimism, e fa verificare l'indirizzo
     * prima di inserirlo ({@link #InserisciEtherFi}).
     */
    private void AggiungiVoceEtherFi() {
        Reti.Rete op = Reti.Get(Trans_EtherFi.RETE);
        int dopo = ComboBox_Rete.getItemCount();
        for (int i = 0; op != null && i < ComboBox_Rete.getItemCount(); i++) {
            if (op.etichetta().equals(ComboBox_Rete.getItemAt(i))) dopo = i + 1;
        }
        ComboBox_Rete.insertItemAt(Trans_EtherFi.ETICHETTA_WALLET, dopo);
        //"MiniPay (CELO)" subito dopo Celo: chi usa MiniPay non deve sapere che sta su Celo. Si salva su CELO come un
        //wallet qualsiasi, la Safe della carta la trova l'importazione (Trans_MiniPay)
        Reti.Rete celo = Reti.Get(Trans_MiniPay.RETE);
        dopo = ComboBox_Rete.getItemCount();
        for (int i = 0; celo != null && i < ComboBox_Rete.getItemCount(); i++) {
            if (celo.etichetta().equals(ComboBox_Rete.getItemAt(i))) dopo = i + 1;
        }
        ComboBox_Rete.insertItemAt(Trans_MiniPay.ETICHETTA_WALLET, dopo);
    }

    /**
     * Inserisce un conto ether.fi Cash scelto dall'elenco: prima verifica, fuori dal thread grafico, che l'indirizzo sia
     * davvero un Safe ether.fi. Se non lo è non si inserisce nulla. Se i nodi non rispondono si inserisce su Optimism e
     * il riconoscimento si rifà al primo "Aggiorna". Un wallet OP già in elenco viene solo riconosciuto.
     */
    private void InserisciEtherFi(String Wallet, boolean giaPresente) {
        Bottone_InserisciWallet.setEnabled(false);
        setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.WAIT_CURSOR));
        Thread verifica = new Thread(() -> {
            Trans_EtherFi.Strada strada = Trans_EtherFi.Strada(Wallet);
            SwingUtilities.invokeLater(() -> {
                setCursor(java.awt.Cursor.getDefaultCursor());
                Bottone_InserisciWallet.setEnabled(true);
                if (strada == Trans_EtherFi.Strada.GENERICA) {
                    Messaggi.WarningMessage("Non è un conto ether.fi Cash", "L'indirizzo " + Wallet
                            + " non risulta un conto ether.fi Cash su Optimism.<br>Controllare di aver copiato l'indirizzo"
                            + " del conto ether.fi, quello su cui si ricevono le ricariche.", this);
                    return;
                }
                if (!giaPresente) {
                    DatabaseH2.Pers_Wallets_Scrivi(Wallet, Trans_EtherFi.RETE);
                    System.out.println("Scrivo il Wallet nel Database : " + Wallet + "_" + Trans_EtherFi.RETE + " (ether.fi Cash)");
                }
                PopolaTabella();
                if (strada == Trans_EtherFi.Strada.NON_VERIFICABILE) {
                    Messaggi.WarningMessage("ether.fi Cash", "Non è stato possibile verificare ora che l'indirizzo sia un conto"
                            + " ether.fi Cash (nodi di Optimism non raggiungibili).<br>Il wallet è stato inserito su Optimism"
                            + " e verrà riconosciuto al primo \"Aggiorna\".", this);
                } else {
                    Messaggi.InfoMessage("ether.fi Cash", Trans_EtherFi.TestoRiconosciuto(Wallet)
                            .replace("\n\n", "<br><br>").replace("\n", " "), this);
                }
            });
        }, "Riconoscimento ether.fi");
        verifica.setDaemon(true);
        verifica.start();
    }

    /**
     * Mette il logo della blockchain accanto al nome nella combo della rete e accanto al codice nella
     * colonna "Rete" della tabella.
     * <p>La corrispondenza codice → logo si ricava dalle etichette della combo stessa
     * ({@code "Arbitrum (ARB)"} → {@code arbitrum-arb.png}): i wallet in tabella sono stati inseriti da
     * lì, quindi aggiungere una rete alla combo basta perché l'icona compaia anche in tabella. Come
     * secondo elenco vengono le blockchain della finestra di import, che coprono i codici arrivati dalla
     * migrazione del vecchio {@code Wallets.db} e mai proposti da questa combo (DOGE, ADA, …).
     * <p>Una rete senza file del logo — oggi Berachain, per cui {@link GeneraLoghi} non ha ancora
     * prodotto il PNG — riceve un segnaposto trasparente e resta incolonnata con le altre.
     */
    private void MostraLoghiRete() {
        String[] etichetteCombo = new String[ComboBox_Rete.getItemCount()];
        for (int i = 0; i < etichetteCombo.length; i++) {
            etichetteCombo[i] = ComboBox_Rete.getItemAt(i);
        }
        LoghiPerRete = LoghiImport.MappaLoghiRete(etichetteCombo, Reti.EtichetteImport());

        ComboBox_Rete.setRenderer(new LoghiImport.RenderComboConLogo());

        //il renderer viaggia con la colonna: se l'utente riordina le colonne resta sulla rete
        TabellaWallets.getColumnModel().getColumn(2).setCellRenderer(
                new LoghiImport.RenderTabellaConLogo(v -> v == null
                        ? null
                        : LoghiPerRete.get(v.toString().trim().toUpperCase())));
    }


    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        Bottone_InserisciWallet = new javax.swing.JButton();
        Bottone_RimuoviWallet = new javax.swing.JButton();
        ScrollPaneTabellaWallets = new javax.swing.JScrollPane();
        TabellaWallets = new javax.swing.JTable();
        Label_IndirizzoWallet = new javax.swing.JLabel();
        Label_Rete = new javax.swing.JLabel();
        TextField_IndirizzoWallet = new javax.swing.JTextField();
        ComboBox_Rete = new javax.swing.JComboBox<>();
        Bottone_Aggiorna = new javax.swing.JButton();
        Bottone_AggiornaSelezionati = new javax.swing.JButton();
        Bottone_IndirizziBTC = new javax.swing.JButton();
        Bottone_CercaToken = new javax.swing.JButton();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setModalityType(java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        addWindowFocusListener(new java.awt.event.WindowFocusListener() {
            public void windowGainedFocus(java.awt.event.WindowEvent evt) {
                formWindowGainedFocus(evt);
            }
            public void windowLostFocus(java.awt.event.WindowEvent evt) {
            }
        });
        addWindowListener(new java.awt.event.WindowAdapter() {
            public void windowClosed(java.awt.event.WindowEvent evt) {
                formWindowClosed(evt);
            }
            public void windowOpened(java.awt.event.WindowEvent evt) {
                formWindowOpened(evt);
            }
        });

        Bottone_InserisciWallet.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/24_Nuovo.png"))); // NOI18N
        Bottone_InserisciWallet.setText("Inserisci Wallet");
        Bottone_InserisciWallet.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_InserisciWalletActionPerformed(evt);
            }
        });

        Bottone_RimuoviWallet.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/24_Cestino.png"))); // NOI18N
        Bottone_RimuoviWallet.setText("Rimuovi Wallet Selezionato");
        Bottone_RimuoviWallet.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_RimuoviWalletActionPerformed(evt);
            }
        });

        TabellaWallets.setAutoCreateRowSorter(true);
        TabellaWallets.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null},
                {null, null, null, null, null}
            },
            new String [] {
                "Nome Wallet", "Indirizo Wallet", "Rete", "<html><center>Data Ultimo Movimento<br>Importato</html>", "Ultimo Blocco"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false, false, false, false
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        TabellaWallets.setCellSelectionEnabled(true);
        ScrollPaneTabellaWallets.setViewportView(TabellaWallets);
        if (TabellaWallets.getColumnModel().getColumnCount() > 0) {
            TabellaWallets.getColumnModel().getColumn(0).setPreferredWidth(150);
            TabellaWallets.getColumnModel().getColumn(0).setMaxWidth(150);
            TabellaWallets.getColumnModel().getColumn(2).setPreferredWidth(110);
            TabellaWallets.getColumnModel().getColumn(2).setMaxWidth(110);
            TabellaWallets.getColumnModel().getColumn(3).setPreferredWidth(200);
            TabellaWallets.getColumnModel().getColumn(3).setMaxWidth(200);
            TabellaWallets.getColumnModel().getColumn(4).setPreferredWidth(100);
            TabellaWallets.getColumnModel().getColumn(4).setMaxWidth(100);
        }
        TabellaWallets.getTableHeader().setPreferredSize(new Dimension(TabellaWallets.getColumnModel().getTotalColumnWidth(), 48));

        Label_IndirizzoWallet.setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
        Label_IndirizzoWallet.setText("Indirizzo Wallet :");

        Label_Rete.setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
        Label_Rete.setText("Rete :");

        TextField_IndirizzoWallet.setFont(new java.awt.Font("Noto Sans", 0, 14)); // NOI18N

        ComboBox_Rete.setFont(new java.awt.Font("Noto Sans", 0, 14)); // NOI18N
        ComboBox_Rete.setModel(new javax.swing.DefaultComboBoxModel<>(Reti.EtichetteComboWallet()));

        Bottone_Aggiorna.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/24_Aggiorna.png"))); // NOI18N
        Bottone_Aggiorna.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_AggiornaActionPerformed(evt);
            }
        });

        Bottone_AggiornaSelezionati.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/24_Aggiorna.png"))); // NOI18N
        Bottone_AggiornaSelezionati.setText("Aggiorna Selezionati");
        Bottone_AggiornaSelezionati.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_AggiornaSelezionatiActionPerformed(evt);
            }
        });

        Bottone_IndirizziBTC.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/24_Wallet.png"))); // NOI18N
        Bottone_IndirizziBTC.setText("<html>Indirizzi del<br>wallet BTC...</html>");
        Bottone_IndirizziBTC.setToolTipText("<html>Wallet Bitcoin composto da piu' indirizzi: si crea inserendo un nome (non un indirizzo) con rete Bitcoin,<br>poi qui si indicano gli indirizzi che lo compongono</html>");
        Bottone_IndirizziBTC.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_IndirizziBTCActionPerformed(evt);
            }
        });

        Bottone_CercaToken.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/24_DeFi.png"))); // NOI18N
        Bottone_CercaToken.setText("<html>Token da<br>cercare...</html>");
        Bottone_CercaToken.setToolTipText("<html>Wallet letto dai nodi pubblici (BASE): cerca i movimenti di un token ricevuto senza fare nulla<br>e mai spostato, che lo scaricamento normale non vede, indicandone il contratto</html>");
        Bottone_CercaToken.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_CercaTokenActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createSequentialGroup()
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addComponent(Label_IndirizzoWallet)
                            .addComponent(Label_Rete, javax.swing.GroupLayout.PREFERRED_SIZE, 89, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                                .addComponent(ComboBox_Rete, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(Bottone_InserisciWallet))
                            .addComponent(TextField_IndirizzoWallet, javax.swing.GroupLayout.PREFERRED_SIZE, 433, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(Bottone_RimuoviWallet, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(Bottone_AggiornaSelezionati, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(Bottone_IndirizziBTC)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(Bottone_CercaToken)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(Bottone_Aggiorna, javax.swing.GroupLayout.DEFAULT_SIZE, 242, Short.MAX_VALUE))
                    .addComponent(ScrollPaneTabellaWallets))
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(ScrollPaneTabellaWallets, javax.swing.GroupLayout.PREFERRED_SIZE, 362, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createSequentialGroup()
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(TextField_IndirizzoWallet)
                            .addComponent(Label_IndirizzoWallet)
                            .addComponent(Bottone_RimuoviWallet, javax.swing.GroupLayout.PREFERRED_SIZE, 40, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(7, 7, 7)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(ComboBox_Rete, javax.swing.GroupLayout.PREFERRED_SIZE, 40, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(Label_Rete)
                            .addComponent(Bottone_InserisciWallet, javax.swing.GroupLayout.PREFERRED_SIZE, 40, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(Bottone_AggiornaSelezionati, javax.swing.GroupLayout.PREFERRED_SIZE, 40, javax.swing.GroupLayout.PREFERRED_SIZE)))
                    .addComponent(Bottone_Aggiorna, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(Bottone_IndirizziBTC, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(Bottone_CercaToken, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addContainerGap())
        );

        Bottone_Aggiorna.setText("<html>Scarica nuovi movimenti<br>da tutti i Wallet della lista</html>");

        pack();
    }// </editor-fold>//GEN-END:initComponents

    private void Bottone_InserisciWalletActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_InserisciWalletActionPerformed
        // TODO add your handling code here:
        Map<String, String> MappaWallets=DatabaseH2.Pers_Wallets_LeggiTabella();
        String Wallet=TextField_IndirizzoWallet.getText().trim();
        String Rete=ComboBox_Rete.getItemAt(ComboBox_Rete.getSelectedIndex());
        if (Rete.split("\\(").length>1){
            Rete=Rete.split("\\(")[1].trim().substring(0, Rete.split("\\(")[1].length()-1);
        } else {
        }
        if(ComboBox_Rete.getSelectedIndex()==0){
            //non è valido la selezione della combobox
            Messaggi.WarningMessage("Rete non valida", "Attenzione! <br>Devi selezionare una rete valida", this);
        }
        else if (Rete.equalsIgnoreCase(WalletBtcMultiIndirizzo.RETE) && !Funzioni_WalletDeFi.isValidAddress(Wallet,Rete)){
            //Su Bitcoin un testo che non e' un indirizzo ne' una chiave estesa e' il nome di un wallet
            //multi-indirizzo: gli indirizzi si inseriscono subito dopo
            String Motivo = Trans_Bitcoin.isNomeWalletValido(Wallet);
            if (Motivo != null) {
                Messaggi.WarningMessage("Wallet non Valido", "Attenzione! <br>" + Motivo, this);
            } else if (MappaWallets.get(Wallet+"_"+Rete)!=null){
                Messaggi.WarningMessage("Wallet gia' presente", "Attenzione! <br>Wallet gia' prensente nella lista", this);
            } else {
                DatabaseH2.Pers_Wallets_Scrivi(Wallet, Rete);
                PopolaTabella();
                GUI_WalletBtcIndirizzi.Mostra(Wallet, this);
                PopolaTabella();
            }
        }
        else if (Rete.equalsIgnoreCase(WalletBtcMultiIndirizzo.RETE)
                && DatabaseH2.Pers_WalletBtcIndirizzi_LeggiTutti().get(Wallet) != null){
            Messaggi.WarningMessage("Wallet gia' presente", "Attenzione! <br>L'indirizzo fa gia' parte del wallet \""
                    + DatabaseH2.Pers_WalletBtcIndirizzi_LeggiTutti().get(Wallet) + "\"", this);
        }
        else if (!Funzioni_WalletDeFi.isValidAddress(Wallet,Rete)
                || (Rete.equalsIgnoreCase(Trans_Algorand.RETE) && !Trans_Algorand.isIndirizzoConto(Wallet))
                || (Rete.equalsIgnoreCase(Trans_XRPL.RETE) && !Trans_XRPL.isIndirizzoConto(Wallet))
                || (Rete.equalsIgnoreCase(Trans_Tron.RETE) && !Trans_Tron.isIndirizzo(Wallet))){
                //non è un indirizzo di wallet valido (su Algorand, XRP e Tron isValidAddress accetta anche un token)
            Messaggi.WarningMessage("Wallet non Valido", "Attenzione! <br>Il Wallet specificato non è valido", this);
        }
        else if (Trans_EtherFi.ETICHETTA_WALLET.equals(ComboBox_Rete.getSelectedItem())) {
            //Conto ether.fi scelto dall'elenco: si verifica prima di inserirlo
            InserisciEtherFi(Wallet, MappaWallets.get(Wallet+"_"+Rete)!=null);
        }
        else{
            //Se arrivo qui i dati sono corretti adesso devo
            //1 - Controllare se non esiste già un wallet della stessa rete con lo stesso indirizzo
            if (MappaWallets.get(Wallet+"_"+Rete)!=null){
                Messaggi.WarningMessage("Wallet gia' presente", "Attenzione! <br>Wallet gia' prensente nella lista", this);
            }
            //2 - Inserisco il wallet nella lista
            else{
               // MappaWallets.put(Wallet+"_"+Rete, Wallet+";"+Rete);
                DatabaseH2.Pers_Wallets_Scrivi(Wallet, Rete);
                System.out.println("Scrivo il Wallet nel Database : "+Wallet+"_"+Rete);
               // ScriviFileWallets();
                PopolaTabella();
                //Un conto ether.fi Cash si riconosce subito per dirlo all'utente, fuori dal thread grafico (i nodi possono
                //rispondere lenti); se non rispondono lo si rifà a "Aggiorna"
                if (Rete.equalsIgnoreCase(Trans_EtherFi.RETE)) {
                    final String WalletEtherFi = Wallet;
                    Thread riconoscimento = new Thread(() -> {
                        if (Trans_EtherFi.Strada(WalletEtherFi) == Trans_EtherFi.Strada.ETHERFI_NUOVO) {
                            SwingUtilities.invokeLater(() -> Messaggi.InfoMessage("ether.fi Cash",
                                    Trans_EtherFi.TestoRiconosciuto(WalletEtherFi).replace("\n\n", "<br><br>").replace("\n", " "), this));
                        }
                    }, "Riconoscimento ether.fi");
                    riconoscimento.setDaemon(true);
                    riconoscimento.start();
                }
            }
        }
    }//GEN-LAST:event_Bottone_InserisciWalletActionPerformed

    
    private void PopolaTabella(){

        DefaultTableModel ModelloTabellaWallets = (DefaultTableModel) TabellaWallets.getModel();
        Tabelle.Funzioni_PulisciTabella(ModelloTabellaWallets);
        Tabelle.ColoraTabellaSemplice(TabellaWallets);
       // Map<String, String> MappaWallets=DatabaseH2.Pers_Wallets_LeggiTabella();
        //prima di fare il tutto dovrei scorrere tutti i miei wallet e vedere se trovo corrispondenze con quelli in tabella
        //se così è allora devo cercare la data dell'ultimo movimento e segnarlo nella tabella
        Mappa_Wallet.clear();
        for (String[] v : MappaCryptoWallet.values()) {
            if (Funzioni.isNumeric(v[23], false)){
                if (Mappa_Wallet.get(v[3])!=null && Mappa_Wallet.get(v[3]).split(";").length>1){
                        int bloccoMaggiore=Integer.parseInt(Mappa_Wallet.get(v[3]).split(";")[1]);
                        int bloccoUltimaTransazione=Integer.parseInt(v[23]);
                        if(bloccoUltimaTransazione>bloccoMaggiore){
                            Mappa_Wallet.put(v[3], v[1]+";"+v[23]);
                        }                   
                }else Mappa_Wallet.put(v[3], v[1]+";"+v[23]);               
            }        
         //   System.out.println("A-"+v[3]);
        }
        //Questa sotto è la mappa dei wallet nella tabella
        for (String riga:DatabaseH2.Pers_Wallets_LeggiTabella().values())
        {
                String splittata[] = riga.split(";");
                String rigaTabella[]=new String[5];
                String w=splittata[0]+" ("+splittata[1]+")";
                //Alcune reti (MiniPay su Celo) salvano movimenti e gruppo con l'indirizzo in minuscolo: la chiave scritta
                //come l'ha digitata l'utente non la trova e, con ritornaWallet1seNull, cadrebbe su Wallet 99
                String gruppoW=DatabaseH2.Pers_GruppoWallet_Leggi(w,false);
                //Solo l'indirizzo va in minuscolo: la rete resta com'è ("... (CELO)"), come la scrivono i movimenti e il gruppo.
                //Mettere in minuscolo tutta la chiave dava "... (celo)", che non esiste, e il wallet restava in Wallet 99
                String wMinuscolo=splittata[0].toLowerCase()+" ("+splittata[1]+")";
                //"Wallet 99" puo' essere stato scritto da una lettura precedente di questa stessa chiave: vale la minuscola
                if ((gruppoW==null || "Wallet 99".equals(gruppoW)) && !wMinuscolo.equals(w)) {
                    String gruppoMinuscolo=DatabaseH2.Pers_GruppoWallet_Leggi(wMinuscolo,false);
                    if (gruppoMinuscolo!=null) gruppoW=gruppoMinuscolo;
                }
                if (gruppoW==null) gruppoW=DatabaseH2.Pers_GruppoWallet_Leggi(w,true);
                rigaTabella[0]=DatabaseH2.Pers_GruppoAlias_Leggi(gruppoW)[1];
                rigaTabella[1]=splittata[0];
                rigaTabella[2]=splittata[1];
           //     System.out.println(w);
                String ultimoW=Mappa_Wallet.get(w);
                if (ultimoW==null) ultimoW=Mappa_Wallet.get(wMinuscolo);
                if (ultimoW==null){
                    rigaTabella[3]="0";
                    rigaTabella[4]="0";
                }
                else{
                    if (ultimoW.split(";").length>1)
                    {
                    rigaTabella[3]=ultimoW.split(";")[0];
                    rigaTabella[4]=ultimoW.split(";")[1];
                    }
                }
                    
                ModelloTabellaWallets.addRow(rigaTabella);            
            }

    }
    
    
    
    /**
     * Scarica in background i nuovi movimenti DeFi per i wallet indicati (o per tutti i wallet
     * gestiti da un explorer supportato, se {@code selezionati} è {@code null}), li aggiunge a
     * {@code MappaCryptoWallet} e, su conferma dell'utente, esegue la rettifica delle giacenze del
     * token nativo delle chain coinvolte (escluse BSC, Avalanche, Base, Cronos e Solana, gestite
     * altrove). Se l'utente interrompe l'operazione durante il recupero prezzi, scarta tutti i
     * movimenti raccolti nella sessione corrente. Al termine aggiorna anche le conversioni LP e le
     * giacenze Cronos e mostra un messaggio di riepilogo.
     * @param selezionati lista degli indirizzi wallet da aggiornare, o {@code null} per aggiornarli tutti
     */
    public void AggiornaWallets(List<String> selezionati) {
        Component c = com.giacenzecrypto.giacenze_crypto.GUI_GestioneWallets.this;
        Download progress = new Download();
        progress.setLocationRelativeTo(this);
        Map<String, String> MappaWallets=DatabaseH2.Pers_Wallets_LeggiTabella();
        //Token truffa marcati SCAM in questa importazione (TokenTruffa), per il messaggio finale
        List<TokenTruffa.Marcatura> TokenMarcati = new ArrayList<>();
//progress.RipristinaStdout();


        Thread thread;
        thread = new Thread() {
            /** Esegue il recupero e la scrittura dei movimenti DeFi descritti in {@link #AggiornaWallets}. */
            public void run() {
                int i = 0;
                List<String> Portafogli = new ArrayList<>();
                if (selezionati==null){
                for (String riga : MappaWallets.values()) {
                    String splittata[] = riga.split(";");
                    String blocco = Mappa_Wallet.get(splittata[0] + " (" + splittata[1] + ")");
                    if (blocco != null) {
                        blocco = blocco.split(";")[1];
                    } else {
                        blocco = "0";
                    }
                    //boolean retecompatibile=false;
                    for(String rete : Principale.Mappa_ChainExplorer.keySet()){
                        if (rete.equalsIgnoreCase(splittata[1]))
                        {
                           if (selezionati==null)  {
                                Portafogli.add(splittata[0] + ";" + blocco+";"+splittata[1]);
                           }else{
                               for(String p:selezionati){
                                   if (p.equals(splittata[0])){
                                       Portafogli.add(splittata[0] + ";" + blocco+";"+splittata[1]);
                                   }
                               }
                           }
                        }
                    }
                }
                }else{
                    Portafogli=selezionati;
                    }

                //Documento di origine dello scaricamento: come per le API degli exchange non c'è nessun file
                //da copiare, quindi se ne crea uno NDJSON con le risposte degli explorer (le chiavi API
                //vengono oscurate). Un documento per scaricamento, non uno per chiamata: un solo wallet può
                //richiedere decine di pagine per ognuna delle tipologie di transazione
                //Azzerato prima di aprire la sessione: se lo scaricamento non arriva a valorizzarlo (nessuna
                //transazione trovata) la chiusura leggerebbe il conteggio di un'importazione precedente e
                //conserverebbe un documento a cui non punta nessun movimento
                Importazioni.TransazioniAggiunte = 0;
                final int IdDocumentoDefi = DocumentiFonte.ApriSessione("DeFi");
                Importazioni.DocumentoFonteCorrente = IdDocumentoDefi;

                //Questa strada non passa da Importazioni.ScriviListaSuMappaCrypto (scrive un movimento
                //alla volta, vedi sotto), quindi lo scope di AttesaConnessione va aperto qui e la resa va
                //controllata a mano insieme a "interrotto". Interruzione non serve: qui l'annullamento
                //passa gia' da progress.FineThread(), che AttesaConnessione legge dalla finestra.
                AttesaConnessione.Apri(progress);
                try {

                //Tutte le nuove operazioni trovat vengono messe nella mappaTransazioniDefi
                Map<String,String[]> Mappa_Wallet_Dati = new TreeMap<>();
                Map<String, TransazioneDefi> MappaTransazioniDefi = Importazioni.DeFi_RitornaTransazioni(Portafogli, c, progress);
               // System.out.println("DIM:"+MappaTransazioniDefi.size());
                boolean interrotto = false;
                if (MappaTransazioniDefi != null) {
                    //La classificazione fatta da RitornaRigheTabella() include una seconda fase di
                    //recupero prezzi: va quindi controllato anche qui il pulsante "Interrompi".
                    //Le righe vengono prima solo raccolte in un buffer e scritte nelle mappe
                    //principali (MappaCryptoWallet, Mappa_Wallet) solo se l'operazione arriva in
                    //fondo senza essere interrotta, così un'interruzione non lascia nessuna
                    //traccia parziale della sessione, esattamente come già avviene per la prima fase.
                    List<String[]> RigheDaScrivere = new ArrayList<>();
                    List<TokenTruffa.Riga> RighePerTruffe = new ArrayList<>();
                    int NumTrans = 0, TotTrans = MappaTransazioniDefi.size();
                    if (TotTrans > 0) System.out.println("Classificazione e prezzi di " + TotTrans + " transazioni...");
                    outer:
                    for (TransazioneDefi v : MappaTransazioniDefi.values()) {
                        if (progress.FineThread()) {
                            interrotto = true;
                            break;
                        }
                        NumTrans++;
                        progress.SetMessaggioAvanzamento("Classificazione e prezzi: transazione " + NumTrans + " di " + TotTrans);
                        for (String[] st : v.RitornaRigheTabella()) {
                            if (progress.FineThread()) {
                                interrotto = true;
                                break outer;
                            }
                            RigheDaScrivere.add(st);
                            RighePerTruffe.add(new TokenTruffa.Riga(st, v.FirmaVerificabile, v.FirmataDalWallet, v.StoriaCompleta));
                        }
                    }

                    if (interrotto || AttesaConnessione.Abortita()) {
                        //L'utente ha premuto "Interrompi" durante la seconda fase di recupero prezzi, oppure
                        //e' caduta la connessione e non e' tornata: scarto tutti i movimenti scaricati in
                        //questa sessione, come già avviene se l'interruzione avviene durante la prima fase
                        //(Importazioni.DeFi_RitornaTransazioni). Meglio niente che movimenti senza prezzo.
                        if (AttesaConnessione.Abortita()) {
                            Importazioni.PremettiSconosciuti(Importazioni.AVVISO_IMPORT_ABBANDONATO);
                            LoggerGC.ScriviErrore("Scaricamento DeFi abbandonato: connessione assente, "
                                    + RigheDaScrivere.size() + " movimenti NON scritti");
                        }
                        Importazioni.TransazioniAggiunte = 0;
                    } else {
                    //Token truffa certi marcati SCAM prima della scrittura: i nomi delle righe sono già aggiornati
                    TokenMarcati.addAll(TokenTruffa.MarcaAllImportazione(RighePerTruffe, MappaCryptoWallet.values()));
                    for (String[] st : RigheDaScrivere) {
                        Principale.Funzione_AggiornaMappaWallets(st);//questo aggiorna la tabella wallet
                        //deve essere aggiornata perchè serve per sistemare poi le giacenze dei cronos

                        //Questo serve a fare in modo che se per qualche motivo trovo qualche movimento con lo stesso id lo aggiorno affinchè diventi univoco
                        //prima di inserire il tutto enlla mappa
                        st[0]=MovimentiCrypto.getIDUnivoco(MappaCryptoWallet, st[0]);

                        //Timbro qui il documento di origine perché questa strada NON passa dal punto di
                        //strozzatura Importazioni.ScriviListaSuMappaCrypto, dove lo fanno tutte le altre
                        if (IdDocumentoDefi>0 && st.length>41 && DocumentiFonte.IdDaCampo41(st[41])<=0) st[41]=DocumentiFonte.ConOrigine(st[41], String.valueOf(IdDocumentoDefi));

                        Importazioni.InserisciMovimentosuMappaCryptoWallet(st[0], st);
                     //   MappaCryptoWallet.put(st[0], st);
                        i++;

                        //Questa parte serve per memorizzare in una mappa tutti i wallet che hanno avuto aggiornamenti con questa funzione
                        //in questo modo posso poi andare a cercare le giacenze di fine importazione per quanbto riguarda il token di riferimento
                        //ad es. eth per base, o bnb per la binance smart chain
                        //Salto la cronoschain perchè quella viene gestita a parte
                        String WalletRete=st[3];
                        String Wallet=st[3].split("\\(")[0].trim();
                        String ReteW=st[34];
                        //String ReteW=Funzioni.TrovaReteDaID(st[0]);
                        String Dati[]=new String[]{Wallet,ReteW};
                        //X Layer non ha un explorer da cui leggere il saldo di OKB (vedi Trans_XLayer); le reti con
                        //importatore proprio confrontano da sole i saldi alla prima importazione (Reti.IMPORT_NATIVI)
                        //Neanche i conti ether.fi Cash: il saldo non sta nel wallet ma nel collaterale (Trans_EtherFi.VerificaSaldi)
                        if (!ReteW.equals("CRO") && !ReteW.equals(Trans_XLayer.RETE) && !Reti.IMPORT_NATIVI.contains(ReteW)
                                && !(ReteW.equals(Trans_EtherFi.RETE) && Trans_EtherFi.isRegistrato(Wallet))
                                //Il TradingSafe e' un contratto che non muove la moneta della rete nei log: nessuna rettifica di ETH
                                && !(ReteW.equals(Trans_EtherFi.RETE_TRADING_SAFE) && Trans_EtherFi.isTradingSafeRegistrato(Wallet)))Mappa_Wallet_Dati.put(WalletRete,Dati);
                    }

                    //Ricariche e cashback della carta OKX, se fra i movimenti c'e' il suo wallet su X Layer
                    if (i > 0) OKX_CartaAbbina.Abbina();
                    //Ricariche dei conti ether.fi Cash, col prelievo d'origine (anche da un wallet appena aggiornato)
                    if (i > 0) Trans_EtherFi.Abbina();
                    //Ricariche e prelievi della carta MiniPay, fra il wallet e la Safe della carta (stessa transazione)
                    if (i > 0) Trans_MiniPay.Abbina();

                    //Adesso per ogni wallet coinvolto controllo le giacenze di fine importazione e sistemo in caso di discrepanze
                    //Salto la cronoschain perchè quella viene gestita a parte
                    String mess="Vuoi che venga controllata la giacenza del token di riferimento delle chain "
                         + "e in caso di differenze creato un movimento di rettifica?<br><br>"
                            + "Valida solo per reti gestite da etherscan (No BSC,AVA,BASE,CRO,SOL)";
                    //Nessuna rete da controllare (es. solo X Layer): la domanda non avrebbe effetto. Nemmeno nella
                    //ricerca di token indicati dall'utente, che non tocca la moneta della rete
                    AppDialog.DialogResult result = Mappa_Wallet_Dati.isEmpty() || NodoPubblicoDefi.RicercaTokenAttiva() ? null : AppDialog.builder(SwingUtilities.getWindowAncestor(c))
                    .windowTitle("Rettifiche movimenti")
                    .bodyTitle("Rettifiche movimenti")
                    .showTitleInBody(false)
                    .theme()
                    .type(AppDialog.DialogType.INFO)
                    .message("")
                    .details(mess)
                    .action(AppDialog.DialogAction.builder("cancel", "Annulla")
                            .role(AppDialog.ActionRole.SECONDARY)
                            .build())
                    .action(AppDialog.DialogAction.builder("si", "SI")
                            .role(AppDialog.ActionRole.PRIMARY)
                            .build())
                    .showDialog();

                 
              //  System.out.println(r);
                if(result != null && result.isAction("si")){
                    //System.out.println("Sistemo le giacenze");
                    for (String Dati[]:Mappa_Wallet_Dati.values()){
                        // System.out.println(Dati[0]);
                        Importazioni.DeFi_GiacenzeL1_Sistema(Dati[0], Dati[1], c, progress);
                    }}
                   // Importazioni.DeFi_GiacenzeL1_Rimanze(Portafogli,"pippo");
                 //   Prezzi.ScriviFileConversioneXXXEUR();
                    Importazioni.TransazioniAggiunte = i;
                    if (Importazioni.TransazioniAggiunte != 0) {
                        Principale.TabellaCryptodaAggiornare = true;
                    }

                }
                }

                } finally {
                    AttesaConnessione.Chiudi();
                }

                //Chiusura del documento di origine: uno scaricamento che non ha aggiunto nulla (nessuna
                //novità, o interruzione dell'utente) butta via il proprio NDJSON, altrimenti il registro si
                //riempirebbe di documenti a cui nessun movimento fa riferimento
                Importazioni.DocumentoFonteCorrente = 0;
                DocumentiFonte.ChiudiSessione(IdDocumentoDefi);
                DocumentiFonte.ChiudiRegistrazione(
                        new DocumentiFonte.Registrazione(IdDocumentoDefi, true), Importazioni.TransazioniAggiunte);

                progress.dispose();

            }
        };
        progress.SetThread(thread);
        thread.start();
        progress.setVisible(true);
        //progress parte in modalità esclusiva quindi le istruzioni qua sotto non vengono eseguite fino a che la finestra non viene chiusa
        Importazioni.ConvertiScambiLPinDepositiPrelievi();
        CorreggiGiacenzeCronos();
         Messaggi.SuccessMessage("Importazione Terminata",
                 "Importazione Terminata <br>Sono stati inseriti " + Importazioni.TransazioniAggiunte + " nuovi movimenti"
                 + TokenTruffa.Resoconto(TokenMarcati), this);
        PopolaTabella();
        c.setCursor(Cursor.getDefaultCursor());

    }
 
    private void CorreggiGiacenzeCronos() {
         Component c = this;
        Download progress = new Download();
        progress.setLocationRelativeTo(this);
                Thread thread;
        thread = new Thread() {
            /** Applica {@link Importazioni#GiacenzeCRO_Sistema} a tutti i wallet su rete Cronos. */
            public void run() {
                //Importazioni.GiacenzeCRO_Sistema("", c, progress, thread);
                        for (String v : Mappa_Wallet.keySet()) {
                            if (v.contains("(CRO)")){
                              //  System.out.println(v);
                                Importazioni.GiacenzeCRO_Sistema(v, c, progress);
                            }
            //Mappa_Wallet.put(v[3], v[1]);
        }
             //   Importazioni.GiacenzeCRO_Sistema("<indirizzo wallet>", c, progress);//da gestire il wallet
                progress.dispose();
                //in teoria dovrei trovarli e gestirli in automatico
                //in qualche variabile dovrei avere l'elenco dei wallet da cui estrarre solo quelli su rete CRO
            }
         };
        progress.SetThread(thread);
        thread.start();
        progress.setVisible(true);
    }
    
    private void formWindowOpened(java.awt.event.WindowEvent evt) {//GEN-FIRST:event_formWindowOpened
        // TODO add your handling code here:
        LeggiFileWallets();
        PopolaTabella();
    }//GEN-LAST:event_formWindowOpened

    private void Bottone_RimuoviWalletActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_RimuoviWalletActionPerformed
        // TODO add your handling code here:
        if (TabellaWallets.getSelectedRow() >= 0) {
            int rigaselezionata = TabellaWallets.getRowSorter().convertRowIndexToModel(TabellaWallets.getSelectedRow());

            String walletAddress = TabellaWallets.getModel().getValueAt(rigaselezionata, 1).toString();
            String walletRete    = TabellaWallets.getModel().getValueAt(rigaselezionata, 2).toString();
            // chiave primaria del DB (es. "0x1234..._ETH" oppure "xpub6..._BTC")
            String walletReteKey = walletAddress + "_" + walletRete;
            // formato usato nella colonna wallet dei movimenti (es. "0x1234... (ETH)")
            String walletStringa = walletAddress + " (" + walletRete + ")";

            AppDialog.DialogResult result = AppDialog.builder(this)
                    .windowTitle("Eliminazione del Wallet selezionato")
                    .bodyTitle("Eliminazione del Wallet selezionato")
                    .showTitleInBody(false)
                    .theme()
                    .type(AppDialog.DialogType.INFO)
                    .message("")
                    .details("Attenzione! <br>Sei sicuro di voler eliminare il wallet?")
                    .action(AppDialog.DialogAction.builder("cancel", "Annulla")
                            .role(AppDialog.ActionRole.SECONDARY)
                            .build())
                    .action(AppDialog.DialogAction.builder("si", "ELIMINA")
                            .role(AppDialog.ActionRole.DANGER)
                            .build())
                    .showDialog();

            if (result != null && result.isAction("si")) {
                DatabaseH2.Pers_Wallets_Cancella(walletReteKey);
                if (isWalletBtcMultiIndirizzo(walletAddress, walletRete)) {
                    DatabaseH2.Pers_WalletBtcIndirizzi_Scrivi(walletAddress, java.util.Set.of());
                }
                PopolaTabella();

                result = AppDialog.builder(this)
                        .windowTitle("Eliminazione delle transazioni")
                        .bodyTitle("Eliminazione delle transazioni")
                        .showTitleInBody(false)
                        .theme()
                        .type(AppDialog.DialogType.INFO)
                        .message("")
                        .details("Il Wallet è stato cancellato.<br>Vuoi cancellare anche tutte le movimentazioni importate finora?")
                        .action(AppDialog.DialogAction.builder("cancel", "NO")
                                .role(AppDialog.ActionRole.SECONDARY)
                                .build())
                        .action(AppDialog.DialogAction.builder("si", "ELIMINA")
                                .role(AppDialog.ActionRole.DANGER)
                                .build())
                        .showDialog();

                if (result != null && result.isAction("si")) {
                    int movEliminati = Funzioni.CancellaMovimentazioniXWallet(walletStringa, 0, 0);
                    if (movEliminati > 0) {
                        Principale.TabellaCryptodaAggiornare = true;
                        Messaggi.SuccessMessage("Cancellazione transazioni Crypto terminata",
                                "Numero movimenti cancellati : " + movEliminati + "<br>Ricordarsi di Salvare per non perdere le modifiche fatte sui movimenti.", this);
                    }
                }
            }
        }else
           {
            Messaggi.WarningMessage("Nessun Wallet selezionato",
                 "Attenzione! <br>Devi selezionare un Wallet per poterlo eliminare", this);
           }          
    }//GEN-LAST:event_Bottone_RimuoviWalletActionPerformed

    private void Bottone_AggiornaActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_AggiornaActionPerformed
        // TODO add your handling code here:
        AggiornaWallets(null);
        
    }//GEN-LAST:event_Bottone_AggiornaActionPerformed

    private void formWindowClosed(java.awt.event.WindowEvent evt) {//GEN-FIRST:event_formWindowClosed
        // TODO add your handling code here:
       // TransazioniCrypto_Funzioni_AggiornaPlusvalenze();
        
    }//GEN-LAST:event_formWindowClosed

    private void formWindowGainedFocus(java.awt.event.WindowEvent evt) {//GEN-FIRST:event_formWindowGainedFocus
        // TODO add your handling code here:
    }//GEN-LAST:event_formWindowGainedFocus

    private void Bottone_AggiornaSelezionatiActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_AggiornaSelezionatiActionPerformed
        // TODO add your handling code here:
        int[] selectedRows = TabellaWallets.getSelectedRows();
        if (selectedRows.length == 0) {
            //System.out.println("Nessuna riga selezionata.");
            return;
            }
        TableModel model = TabellaWallets.getModel();
        
        List<String> selezionati = new ArrayList<>();
        for (int viewRow : selectedRows) {
            int modelRow = TabellaWallets.convertRowIndexToModel(viewRow);

            String wallet = model.getValueAt(modelRow, 1).toString(); // 1 = seconda colonna
            String blocco = model.getValueAt(modelRow, 4).toString(); // 1 = seconda colonna
            String rete = model.getValueAt(modelRow, 2).toString(); // 1 = seconda colonna
            selezionati.add(wallet+";"+blocco+";"+rete);
        }
        AggiornaWallets(selezionati);
    }//GEN-LAST:event_Bottone_AggiornaSelezionatiActionPerformed

    private void Bottone_IndirizziBTCActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_IndirizziBTCActionPerformed
        if (TabellaWallets.getSelectedRow() < 0) {
            Messaggi.WarningMessage("Nessun Wallet selezionato",
                    "Seleziona un wallet BTC multi-indirizzo.<br>Per crearne uno si inserisce un nome (non un indirizzo) con rete Bitcoin.", this);
            return;
        }
        int riga = TabellaWallets.convertRowIndexToModel(TabellaWallets.getSelectedRow());
        String Wallet = TabellaWallets.getModel().getValueAt(riga, 1).toString();
        String Rete = TabellaWallets.getModel().getValueAt(riga, 2).toString();
        if (!isWalletBtcMultiIndirizzo(Wallet, Rete)) {
            Messaggi.WarningMessage("Wallet non multi-indirizzo",
                    "Il wallet selezionato e' un indirizzo singolo o una chiave estesa.<br>"
                    + "Per un wallet con piu' indirizzi si inserisce un nome (non un indirizzo) con rete Bitcoin.", this);
            return;
        }
        GUI_WalletBtcIndirizzi.Mostra(Wallet, this);
        PopolaTabella();
    }//GEN-LAST:event_Bottone_IndirizziBTCActionPerformed

    private void Bottone_CercaTokenActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_CercaTokenActionPerformed
        if (TabellaWallets.getSelectedRow() < 0) {
            Messaggi.WarningMessage("Nessun Wallet selezionato",
                    "Seleziona il wallet in cui cercare i token.", this);
            return;
        }
        int riga = TabellaWallets.convertRowIndexToModel(TabellaWallets.getSelectedRow());
        String Wallet = TabellaWallets.getModel().getValueAt(riga, 1).toString();
        String Rete = TabellaWallets.getModel().getValueAt(riga, 2).toString();
        Object Blocco = TabellaWallets.getModel().getValueAt(riga, 4);
        if (!NodoPubblicoDefi.ReteSupportata(Rete)
                || !NodoPubblicoDefi.PROVIDER.equals(Importazioni.DeFi_ProviderEffettivo(Rete))) {
            Messaggi.WarningMessage("Ricerca non necessaria",
                    "La ricerca serve solo per i wallet letti dai nodi pubblici (Base, e Ethereum senza ApiKey Etherscan).<br>"
                    + "Gli altri explorer restituiscono gia' tutti i token ricevuti.", this);
            return;
        }
        long UltimoBlocco = 0;
        try {
            UltimoBlocco = Long.parseLong(Blocco == null ? "" : Blocco.toString().trim());
        } catch (NumberFormatException ex) {
            //nessun movimento importato: la ricerca e' tutta scaricamento normale (NodoPubblicoDefi.CercaToken)
        }
        List<String> Token = GUI_CercaTokenWallet.Mostra(Wallet, Rete, this);
        if (Token.isEmpty()) return;
        NodoPubblicoDefi.ImpostaRicercaToken(new NodoPubblicoDefi.RicercaToken(Rete, Wallet, Token, UltimoBlocco));
        try {
            AggiornaWallets(List.of(Wallet + ";" + UltimoBlocco + ";" + Rete));
        } finally {
            NodoPubblicoDefi.ImpostaRicercaToken(null);
        }
    }//GEN-LAST:event_Bottone_CercaTokenActionPerformed

    /** Un wallet BTC della lista che ha un nome al posto dell'indirizzo, vedi {@link WalletBtcMultiIndirizzo} */
    private static boolean isWalletBtcMultiIndirizzo(String Wallet, String Rete) {
        return Rete.equalsIgnoreCase(WalletBtcMultiIndirizzo.RETE) && !Trans_Bitcoin.isValidBitcoinAddress(Wallet);
    }

    

    
    /**
     * Migra i wallet dal vecchio file {@code Wallets.db} (formato {@code IndirizzoWallet;Rete} per
     * riga) al database, se il file esiste ancora. Passo di compatibilità con versioni precedenti
     * del programma, quando i wallet non erano ancora persistiti nel database.
     */
    public static void LeggiFileWallets() {

            //Il file wallet è così composto
            //IndirizzoWallet;Rete;
            //la mappa che andrò a generare invece sarà
            //key:IndirizzoWallet_Rete
            //Dati:IndirizzoWallet;Rete
            File file = new File("Wallets.db");
          /*  if (!file.exists()) {
                //Se il file non esiste adesso lo creo ma successivamente non lo farò più, i dati verranno infatti messi nel database
                file.createNewFile();
            }*/
            if (file.exists()) {
                //Se il file esiste recupero i dati e lo metto nel database
                //successivamente leggerò i dati dal database
                String riga;
                try (FileReader fire = new FileReader("Wallets.db"); BufferedReader bure = new BufferedReader(fire);) {
                    while ((riga = bure.readLine()) != null) {
                        String rigaSplittata[] = riga.split(";");
                        if (rigaSplittata.length == 2) {
                            DatabaseH2.Pers_Wallets_Scrivi(rigaSplittata[0], rigaSplittata[1]);
                        }
                    }     
                } catch (FileNotFoundException ex) {
                    Logger.getLogger(GUI_GestioneWallets.class.getName()).log(Level.SEVERE, null, ex);
                } catch (IOException ex) {
                    Logger.getLogger(GUI_GestioneWallets.class.getName()).log(Level.SEVERE, null, ex);
                }
                //A questo punto devo cancellare il file, ho salvato tutto nel database
                file.delete();

            }
            
            //Leggo i dati dal database
        //    MappaWallets=DatabaseH2.Pers_Wallets_LeggiTabella();
            

       
    }
    
    
    
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton Bottone_Aggiorna;
    private javax.swing.JButton Bottone_AggiornaSelezionati;
    private javax.swing.JButton Bottone_CercaToken;
    private javax.swing.JButton Bottone_IndirizziBTC;
    private javax.swing.JButton Bottone_InserisciWallet;
    private javax.swing.JButton Bottone_RimuoviWallet;
    private javax.swing.JComboBox<String> ComboBox_Rete;
    private javax.swing.JLabel Label_IndirizzoWallet;
    private javax.swing.JLabel Label_Rete;
    private javax.swing.JScrollPane ScrollPaneTabellaWallets;
    private javax.swing.JTable TabellaWallets;
    private javax.swing.JTextField TextField_IndirizzoWallet;
    // End of variables declaration//GEN-END:variables
}
