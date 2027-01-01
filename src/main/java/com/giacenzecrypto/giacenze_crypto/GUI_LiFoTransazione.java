/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/GUIForms/JFrame.java to edit this template
 */
package com.giacenzecrypto.giacenze_crypto;


import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayDeque;
import java.util.Map;
import javax.swing.ImageIcon;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

/**
 *
 * @author lucap
 */
public class GUI_LiFoTransazione extends javax.swing.JFrame {

    /**
     * Creates new form Gui_LiFo_Transazione
     */
    //Di questa finestra, non statico: con due finestre del LiFo aperte le frecce e il ricalcolo dopo una modifica
    //lavoravano sul movimento dell'ultima aperta
    private String ID="";
   // private String Movimento[];
    public Tabelle_PopupSelezioneMultipla popup = new Tabelle_PopupSelezioneMultipla(this);

    /**
     * Numero di maschere di dettaglio LIFO aperte. Il motore non registra gli stack LIFO completi
     * per non pagarne il costo su ogni movimento di ogni ricalcolo (vedi
     * {@code Calcoli_PlusvalenzeNew.DettagliLifoCompleti}): li si chiede all'apertura di questa
     * finestra e li si rilascia alla chiusura dell'ultima, non della prima, altrimenti chiudendo
     * una di due finestre aperte l'altra si troverebbe senza dati appena si usano le frecce di
     * navigazione.
     */
    private static int FinestreAperte = 0;

    /** Evita che questa finestra scali {@link #FinestreAperte} due volte (rilascio + evento di chiusura). */
    private boolean RilasciataQuestaFinestra = false;

    /**
     * Segnala che questa maschera non ha più bisogno degli stack LIFO completi e, se era l'ultima
     * aperta, li fa liberare al motore. È idempotente: può essere chiamata sia dall'evento di
     * chiusura sia dal costruttore quando l'inizializzazione fallisce.
     */
    private void RilasciaDettagliLifo() {
        if (RilasciataQuestaFinestra) return;
        RilasciataQuestaFinestra = true;
        FinestreAperte--;
        if (FinestreAperte <= 0) {
            FinestreAperte = 0;
            Calcoli_PlusvalenzeNew.ImpostaDettagliLifoCompleti(false);
        }
    }

    public GUI_LiFoTransazione(String IDtr) {
      //  ID=IDtr;
        initComponents();
        //Nei lotti il numero d'ordine (0) e il costo unitario (8) non si sommano: sommare costi unitari non ha senso.
        //La Qta (5) solo se i lotti visibili sono dello stesso token (4)
        for (JTable lotti : new JTable[]{Tabella_Lifo_Entrata, Tabella_Lifo_Uscita}) {
            lotti.putClientProperty("ColonneSenzaSomma", java.util.Set.of(0, 8));
            lotti.putClientProperty("QtaPerToken", java.util.Map.of(5, 4));
        }
        Tabelle.Tabelle_InizializzaHeader(Tabella_Lifo_Entrata);
        Tabelle.Tabelle_InizializzaHeader(Tabella_Lifo_Uscita);
        Tabelle.Tabelle_InizializzaHeader(jTable1);
        //Menu dei movimenti della finestra principale su tutte e tre le tabelle (ID nella colonna 1 dei lotti, 0 del
        //movimento). La finestra si apre anche dal dettaglio e dalla classificazione, dialoghi modali che la
        //bloccherebbero: in quel caso, e solo in quello, resta esclusa dal blocco. Una finestra esclusa però non
        //viene tenuta sotto i dialoghi modali delle altre finestre (la conferma di "Elimina Movimento" finiva sotto
        //il LiFo): per questo esclusa vuol dire anche menu di sola consultazione, e appena non resta aperto nessun
        //dialogo modale la finestra torna normale (RientraNelBloccoModale)
        if (Funzioni.DialogoModaleAperto()
                && getToolkit().isModalExclusionTypeSupported(java.awt.Dialog.ModalExclusionType.APPLICATION_EXCLUDE)) {
            setModalExclusionType(java.awt.Dialog.ModalExclusionType.APPLICATION_EXCLUDE);
            for (java.awt.Window w : java.awt.Window.getWindows()) {
                if (w instanceof java.awt.Dialog d && d.isShowing() && d.isModal()) {
                    d.addWindowListener(new java.awt.event.WindowAdapter() {
                        @Override
                        public void windowClosed(java.awt.event.WindowEvent e) {
                            javax.swing.SwingUtilities.invokeLater(GUI_LiFoTransazione.this::RientraNelBloccoModale);
                        }
                    });
                    d.addComponentListener(new java.awt.event.ComponentAdapter() {
                        @Override
                        public void componentHidden(java.awt.event.ComponentEvent e) {
                            javax.swing.SwingUtilities.invokeLater(GUI_LiFoTransazione.this::RientraNelBloccoModale);
                        }
                    });
                }
            }
            //Se sotto si era aperto un altro dialogo modale (un dettaglio dal LiFo stesso), la finestra rientra quando
            //torna attiva dopo la sua chiusura
            addWindowListener(new java.awt.event.WindowAdapter() {
                @Override
                public void windowActivated(java.awt.event.WindowEvent e) {
                    javax.swing.SwingUtilities.invokeLater(GUI_LiFoTransazione.this::RientraNelBloccoModale);
                }
            });
        }
        AggiungiMenuMovimenti(Tabella_Lifo_Uscita, 1);
        AggiungiMenuMovimenti(Tabella_Lifo_Entrata, 1);
        AggiungiMenuMovimenti(jTable1, 0);
        ImageIcon icon = new ImageIcon(VarStatiche.getPathRisorse()+"logo.png");
        setIconImage(icon.getImage());
        CostruisciMaschera();

        //Gli stack LIFO completi che questa maschera mostra non vengono registrati dal ricalcolo
        //normale: li chiedo qui e ricalcolo, così i dati mostrati vengono comunque dal motore
        //reale e non da un secondo calcolo che potrebbe divergerne.
        //Contatore e listener PRIMA del ricalcolo: se il costruttore si interrompe dopo (movimento
        //non più in mappa, errore nel ricalcolo) il percorso di rilascio deve comunque esistere,
        //altrimenti il flag resterebbe attivo per tutta la sessione rimettendo in piedi, senza
        //alcun sintomo visibile, proprio le copie per movimento che questa modifica ha tolto.
        FinestreAperte++;
        RilasciataQuestaFinestra = false;
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosed(java.awt.event.WindowEvent evt) {
                RilasciaDettagliLifo();
            }
        });
        try {
            Calcoli_PlusvalenzeNew.AggiornaPlusvalenzeConDettagliLifo();
            InizializzaOggetti(IDtr);
        } catch (RuntimeException ex) {
            //La finestra non è utilizzabile: rilascio subito senza contare sull'evento di
            //chiusura, che non arriva se la finestra non è mai diventata visibile
            LoggerGC.ScriviErrore(ex);
            RilasciaDettagliLifo();
            dispose();
            throw ex;
        }
    }
    
    /**
     * Toglie l'esclusione dal blocco dei dialoghi modali quando non ne resta aperto nessuno: da qui in poi i dialoghi
     * modali della finestra principale bloccano di nuovo il LiFo e gli restano sopra, e il menu torna completo.
     * L'esclusione cambia solo nascondendo e rimostrando la finestra, che resta dov'era.
     */
    private void RientraNelBloccoModale() {
        if (!isDisplayable() || getModalExclusionType() == java.awt.Dialog.ModalExclusionType.NO_EXCLUDE
                || Funzioni.DialogoModaleAperto()) return;
        java.awt.Rectangle posizione = getBounds();
        setVisible(false);
        setModalExclusionType(java.awt.Dialog.ModalExclusionType.NO_EXCLUDE);
        setBounds(posizione);
        setVisible(true);
    }

    private void AggiungiMenuMovimenti(JTable tabella, int colonnaID) {
        tabella.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseReleased(java.awt.event.MouseEvent evt) {
                boolean esclusa = getModalExclusionType() != java.awt.Dialog.ModalExclusionType.NO_EXCLUDE;
                Principale.ApriMenuMovimenti(tabella, evt, colonnaID, esclusa || Funzioni.DialogoModaleAperto()
                        ? Funzioni.ProfiloMenuMovimenti.CONSULTAZIONE : Funzioni.ProfiloMenuMovimenti.COMPLETO,
                        GUI_LiFoTransazione.this::RicaricaDopoModifica);
            }
        });
    }

    /**
     * Dopo una voce del menu che ha cambiato i movimenti: rifà il calcolo del movimento mostrato, o chiude la
     * finestra se il movimento non c'è più (eliminato, o rinominato riportando il suo gruppo alla situazione iniziale).
     */
    private void RicaricaDopoModifica() {
        if (Principale.MappaCryptoWallet.get(ID) == null) {
            dispose();
            return;
        }
        try {
            Calcoli_PlusvalenzeNew.AggiornaPlusvalenzeConDettagliLifo();
            InizializzaOggetti(ID);
        } catch (RuntimeException ex) {
            LoggerGC.ScriviErrore(ex);
            dispose();
        }
    }

    private void InizializzaOggetti(String IDtr){
        ID=IDtr;
        String Movimento[]=Principale.MappaCryptoWallet.get(IDtr);
        setTitle("LiFo Transazione : "+IDtr);
        LabelMovimento.setText(TitoloLeggibile(Movimento[5]));
         //Inizializza Label e Bottoni
        if (!Movimento[8].isBlank()){
            LabelLifoMU.setText("<html>Pila LIFO della moneta in uscita:&nbsp; <b><span style=\"font-size: 13px;\">"+Principale_ReportHtml.Html(Principale_TransazioniVista.Gamba(Movimento, true, true, NomiNFT.Breve(Movimento[8])))+"</span></b></html>");
            LabelLifoMU.setToolTipText(Movimento[8]);
            this.Bottone_MU_FrecciaDestra.setEnabled(true);
            this.Bottone_MU_FrecciaDestra.setToolTipText("<html>Vedi stack relativo al movimento successivo di : <b>"+Movimento[8]+"</b></html>");
            this.Bottone_MU_FrecciaSinistra.setEnabled(true);
            this.Bottone_MU_FrecciaSinistra.setToolTipText("<html>Vedi stack relativo al movimento precedente di : <b>"+Movimento[8]+"</b></html>");
        }else
        {
            LabelLifoMU.setText("Pila LIFO della moneta in uscita: nessuna moneta in uscita");
            LabelLifoMU.setToolTipText(null);
            this.Bottone_MU_FrecciaDestra.setEnabled(false);
            this.Bottone_MU_FrecciaDestra.setToolTipText("");
            this.Bottone_MU_FrecciaSinistra.setEnabled(false);
            this.Bottone_MU_FrecciaSinistra.setToolTipText("");
        }
        if (!Movimento[11].isBlank()){
            LabelLifoME.setText("<html>Pila LIFO della moneta in entrata:&nbsp; <b><span style=\"font-size: 13px;\">"+Principale_ReportHtml.Html(Principale_TransazioniVista.Gamba(Movimento, false, true, NomiNFT.Breve(Movimento[11])))+"</span></b></html>");
            LabelLifoME.setToolTipText(Movimento[11]);
            this.Bottone_ME_FrecciaDestra.setEnabled(true);
            this.Bottone_ME_FrecciaDestra.setToolTipText("<html>Vedi stack relativo al movimento successivo di : <b>"+Movimento[11]+"</b></html>");
            this.Bottone_ME_FrecciaSinistra.setEnabled(true);
            this.Bottone_ME_FrecciaSinistra.setToolTipText("<html>Vedi stack relativo al movimento precedente di : <b>"+Movimento[11]+"</b></html>");           
        }else
        {
            LabelLifoME.setText("Pila LIFO della moneta in entrata: nessuna moneta in entrata");
            LabelLifoME.setToolTipText(null);
            this.Bottone_ME_FrecciaDestra.setEnabled(false);
            this.Bottone_ME_FrecciaDestra.setToolTipText("");
            this.Bottone_ME_FrecciaSinistra.setEnabled(false);
            this.Bottone_ME_FrecciaSinistra.setToolTipText("");
        }
        
        
        boolean Rilevante = Funzioni.MovimentoRilevante(Movimento);
        TestoInformativo.setText(TestoSpiegazione(Movimento, Rilevante));
        TestoInformativo.setCaretPosition(0);
        AggiornaIntestazione(Movimento, Rilevante);
        //Compilo le tabelle
        Tabelle.Funzioni_PulisciTabella((DefaultTableModel)Tabella_Lifo_Entrata.getModel());
        Tabelle.Funzioni_PulisciTabella((DefaultTableModel)Tabella_Lifo_Uscita.getModel());
        Tabelle.Funzioni_PulisciTabella((DefaultTableModel)jTable1.getModel());
        String rigaTab[]=new String[]{Movimento[0],Movimento[1],Movimento[5],Movimento[6],Movimento[8],Movimento[10],Movimento[11],Movimento[13],Movimento[15],Movimento[19]};
        DefaultTableModel ModelloTabella=(DefaultTableModel)jTable1.getModel();
        ModelloTabella.addRow(rigaTab);
        
        Calcoli_PlusvalenzeNew.LifoXID lifoID=Calcoli_PlusvalenzeNew.getIDLiFo(IDtr);
        if (lifoID!=null){
        ArrayDeque<String[]> StackEntrato=lifoID.Get_CryptoStackEntrato();
        //Stack della moneta entrata prima el movimento
        ArrayDeque<String[]> StackEntratoPreMovimento=lifoID.Get_CryptoStackEntratoPreMovimento();
        //Parte dello stack della moneta uscita relativo alla transazione
        ArrayDeque<String[]> StackUscito=lifoID.Get_CryptoStackUscito();
        //Rimanenze dello stack della moneta uscita dopo la transazione
        ArrayDeque<String[]> StackUscitoRimanenze=lifoID.Get_CryptoStackUscitoRimanenze();       
        int ordinamento =PopolaTabella(Tabella_Lifo_Entrata,StackEntrato,true,0);
        PopolaTabella(Tabella_Lifo_Entrata,StackEntratoPreMovimento,false,ordinamento);
        ordinamento =PopolaTabella(Tabella_Lifo_Uscita,StackUscito,true,0);
        PopolaTabella(Tabella_Lifo_Uscita,StackUscitoRimanenze,false,ordinamento);
        AggiornaPiedi(Movimento, StackUscito, StackUscitoRimanenze, StackEntrato, StackEntratoPreMovimento);
        } else {
            AggiornaPiedi(Movimento, new ArrayDeque<>(), new ArrayDeque<>(), new ArrayDeque<>(), new ArrayDeque<>());
        }
        jTable1.setRowSelectionInterval(0, 0);
        
    }

    
    
    private int PopolaTabella(JTable table,ArrayDeque<String[]> Stack,boolean RealtivoAMovimento,int ordinamento){
        DefaultTableModel ModelloTabella;
        if (ordinamento==0)ModelloTabella = inizializzaTabella(table);
        else ModelloTabella = (DefaultTableModel) table.getModel();
        ArrayDeque<String[]> stack=Stack.clone();
        int i=ordinamento;
        while (!stack.isEmpty()) {
          //  String ordine=String.valueOf(i);           
            String[] ultimoRecupero = stack.pop();
            String mov[]=Principale.MappaCryptoWallet.get(ultimoRecupero[3]);
            Object[] riga = new Object[9];
            riga[0]=i;
            riga[1]=ultimoRecupero[3];
            if (mov!=null){
                riga[2]=mov[1];
                riga[3]=TitoloLeggibile(mov[5]) + (mov[6] == null || mov[6].isBlank() ? "" : " · " + mov[6]);
            }else{
                riga[2]="Giacenza negativa";
                riga[3]="Manca movimento in ingresso";
            }
            riga[4]=ultimoRecupero[0];
            BigDecimal Qta=Numero(ultimoRecupero[1]);
            riga[5]=Qta==null?ultimoRecupero[1]:Qta.signum()==0?"0":Qta.stripTrailingZeros().toPlainString();
            riga[6]=formattaNumero(ultimoRecupero[2]);
            riga[7]=RealtivoAMovimento;
            if(!ultimoRecupero[1].isBlank()&&new BigDecimal(ultimoRecupero[1]).compareTo(BigDecimal.ZERO)!=0)
                riga[8]=formattaNumero(new BigDecimal(ultimoRecupero[2]).divide(new BigDecimal(ultimoRecupero[1]), VarStatiche.DecimaliCalcoli, RoundingMode.HALF_UP).abs().stripTrailingZeros().toPlainString());
            ModelloTabella.addRow(riga);
            i++;
        }
    return i;
    }
    
    
    private String formattaNumero(String Sinput) {
        
        /*
         Massimo 10 cifre significative, sempre.
         Almeno 2 decimali, anche se le cifre intere sono molte.        
        */
        BigDecimal input=new BigDecimal(Sinput);
        
        if (input == null) return null;

        // Rimuove zeri inutili per contare correttamente le cifre
        input = input.stripTrailingZeros();

        // Applica massimo 10 cifre significative
        BigDecimal rounded = input.round(new MathContext(10, RoundingMode.HALF_UP));

        // Assicura almeno 2 decimali
        if (rounded.scale() < 2) {
            rounded = rounded.setScale(2, RoundingMode.HALF_UP);
        }

        return rounded.stripTrailingZeros().toPlainString();
    }
    
    private void CaricaMovimentoSuccessivo(String IDtr, String Moneta) {
        String IDCiclo = IDtr;
        Map.Entry<String, String[]> suc;
        while (true) {
            suc = Principale.MappaCryptoWallet.higherEntry(IDCiclo);
            if (suc != null) {
                IDCiclo = suc.getKey();
                if (suc.getValue()[8].equals(Moneta) || suc.getValue()[11].equals(Moneta)) {
                    if (Calcoli_PlusvalenzeNew.getIDLiFo(IDCiclo)!=null){
                        InizializzaOggetti(IDCiclo);
                        break;
                    }
                }
            } else {
                break;
            }

        }
    }
    private void CaricaMovimentoPrecedente(String IDtr, String Moneta){
            String IDCiclo = IDtr;
        Map.Entry<String, String[]> suc;
        while (true) {
            suc = Principale.MappaCryptoWallet.lowerEntry(IDCiclo);
            if (suc != null) {
                IDCiclo = suc.getKey();
                if (suc.getValue()[8].equals(Moneta) || suc.getValue()[11].equals(Moneta)) {
                    if (Calcoli_PlusvalenzeNew.getIDLiFo(IDCiclo)!=null){
                        InizializzaOggetti(IDCiclo);
                        break;
                    }
                }
            } else {
                break;
            }

        }
    
    }
    
    
    private DefaultTableModel inizializzaTabella(JTable table){
        DefaultTableModel ModelloTabella = (DefaultTableModel) table.getModel();
        Tabelle.Funzioni_PulisciTabella(ModelloTabella);
        Tabelle.ColoraTabellaLiFoTransazione(table);
        Tabelle.Tabelle_FiltroColonne(table,null,popup);
        return ModelloTabella;
    }
    
    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        LabelLifoMU = new javax.swing.JLabel();
        LabelLifoME = new javax.swing.JLabel();
        jScrollPane1 = new javax.swing.JScrollPane();
        Tabella_Lifo_Uscita = new javax.swing.JTable();
        jScrollPane2 = new javax.swing.JScrollPane();
        Tabella_Lifo_Entrata = new javax.swing.JTable();
        Bottone_MU_FrecciaSinistra = new javax.swing.JButton();
        Bottone_MU_FrecciaDestra = new javax.swing.JButton();
        Bottone_ME_FrecciaDestra = new javax.swing.JButton();
        Bottone_ME_FrecciaSinistra = new javax.swing.JButton();
        jScrollPane4 = new javax.swing.JScrollPane();
        jTable1 = new javax.swing.JTable();
        LabelMovimento = new javax.swing.JLabel();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);

        LabelLifoMU.setText("L.i.F.o. Moneta Uscita");

        LabelLifoME.setText("L.i.F.o. Moneta Entrata");

        Tabella_Lifo_Uscita.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Ordine", "ID", "Data Origine", "Movimento Origine", "Moneta", "Qta", "Costo di Carico", "Relativo a Movimento", "Costo Unitario"
            }
        ) {
            Class[] types = new Class [] {
                java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Boolean.class, java.lang.Object.class
            };
            boolean[] canEdit = new boolean [] {
                false, false, false, false, false, false, false, false, false
            };

            public Class getColumnClass(int columnIndex) {
                return types [columnIndex];
            }

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        Tabella_Lifo_Uscita.setName("Uscita"); // NOI18N
        jScrollPane1.setViewportView(Tabella_Lifo_Uscita);
        if (Tabella_Lifo_Uscita.getColumnModel().getColumnCount() > 0) {
            Tabella_Lifo_Uscita.getColumnModel().getColumn(0).setMinWidth(0);
            Tabella_Lifo_Uscita.getColumnModel().getColumn(0).setPreferredWidth(0);
            Tabella_Lifo_Uscita.getColumnModel().getColumn(0).setMaxWidth(0);
            Tabella_Lifo_Uscita.getColumnModel().getColumn(1).setMinWidth(0);
            Tabella_Lifo_Uscita.getColumnModel().getColumn(1).setPreferredWidth(0);
            Tabella_Lifo_Uscita.getColumnModel().getColumn(1).setMaxWidth(0);
            Tabella_Lifo_Uscita.getColumnModel().getColumn(7).setMinWidth(0);
            Tabella_Lifo_Uscita.getColumnModel().getColumn(7).setPreferredWidth(0);
            Tabella_Lifo_Uscita.getColumnModel().getColumn(7).setMaxWidth(0);
        }

        Tabella_Lifo_Entrata.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Ordine", "ID", "Data Origine", "Movimento Origine", "Moneta", "Qta", "Costo di Carico", "Relativo a Movimento", "Costo Unitario"
            }
        ) {
            Class[] types = new Class [] {
                java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Boolean.class, java.lang.Object.class
            };
            boolean[] canEdit = new boolean [] {
                false, false, false, false, false, false, false, false, false
            };

            public Class getColumnClass(int columnIndex) {
                return types [columnIndex];
            }

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        Tabella_Lifo_Entrata.setName("Entrata"); // NOI18N
        jScrollPane2.setViewportView(Tabella_Lifo_Entrata);
        if (Tabella_Lifo_Entrata.getColumnModel().getColumnCount() > 0) {
            Tabella_Lifo_Entrata.getColumnModel().getColumn(0).setMinWidth(0);
            Tabella_Lifo_Entrata.getColumnModel().getColumn(0).setPreferredWidth(0);
            Tabella_Lifo_Entrata.getColumnModel().getColumn(0).setMaxWidth(0);
            Tabella_Lifo_Entrata.getColumnModel().getColumn(1).setMinWidth(0);
            Tabella_Lifo_Entrata.getColumnModel().getColumn(1).setPreferredWidth(0);
            Tabella_Lifo_Entrata.getColumnModel().getColumn(1).setMaxWidth(0);
            Tabella_Lifo_Entrata.getColumnModel().getColumn(7).setMinWidth(0);
            Tabella_Lifo_Entrata.getColumnModel().getColumn(7).setPreferredWidth(0);
            Tabella_Lifo_Entrata.getColumnModel().getColumn(7).setMaxWidth(0);
        }

        Bottone_MU_FrecciaSinistra.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/40_FrecciaSinistra.png"))); // NOI18N
        Bottone_MU_FrecciaSinistra.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_MU_FrecciaSinistraActionPerformed(evt);
            }
        });

        Bottone_MU_FrecciaDestra.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/40_FrecciaDestra.png"))); // NOI18N
        Bottone_MU_FrecciaDestra.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_MU_FrecciaDestraActionPerformed(evt);
            }
        });

        Bottone_ME_FrecciaDestra.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/40_FrecciaDestra.png"))); // NOI18N
        Bottone_ME_FrecciaDestra.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_ME_FrecciaDestraActionPerformed(evt);
            }
        });

        Bottone_ME_FrecciaSinistra.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/40_FrecciaSinistra.png"))); // NOI18N
        Bottone_ME_FrecciaSinistra.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_ME_FrecciaSinistraActionPerformed(evt);
            }
        });

        jTable1.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "ID", "Data", "Tipo Movimento", "Title 4", "Moneta Uscita", "Qta Uscita", "Moneta Entrata", "Qta Entrata", "Valore Transazione", "Plusvalenza"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false, false, false, false, false, false, false, false, false
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        jScrollPane4.setViewportView(jTable1);
        if (jTable1.getColumnModel().getColumnCount() > 0) {
            jTable1.getColumnModel().getColumn(0).setMinWidth(0);
            jTable1.getColumnModel().getColumn(0).setPreferredWidth(0);
            jTable1.getColumnModel().getColumn(0).setMaxWidth(0);
        }

        LabelMovimento.setText("Movimento di riferimento :");

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jScrollPane4)
                    .addComponent(jScrollPane1)
                    .addComponent(jScrollPane2, javax.swing.GroupLayout.DEFAULT_SIZE, 1012, Short.MAX_VALUE)
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(LabelLifoME, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addGap(18, 18, 18)
                        .addComponent(Bottone_ME_FrecciaSinistra)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(Bottone_ME_FrecciaDestra))
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                        .addComponent(LabelLifoMU, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addGap(18, 18, 18)
                        .addComponent(Bottone_MU_FrecciaSinistra)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(Bottone_MU_FrecciaDestra))
                    .addComponent(LabelMovimento, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(LabelMovimento, javax.swing.GroupLayout.PREFERRED_SIZE, 28, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jScrollPane4, javax.swing.GroupLayout.PREFERRED_SIZE, 55, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                    .addComponent(Bottone_MU_FrecciaDestra, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(Bottone_MU_FrecciaSinistra, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(LabelLifoMU, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jScrollPane1, 80, 150, Short.MAX_VALUE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(Bottone_ME_FrecciaDestra, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(Bottone_ME_FrecciaSinistra, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(LabelLifoME, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jScrollPane2, 80, 147, Short.MAX_VALUE)
                .addContainerGap())
        );

        pack();
    }// </editor-fold>//GEN-END:initComponents

    private void Bottone_MU_FrecciaDestraActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_MU_FrecciaDestraActionPerformed
        // TODO add your handling code here:
        String MU=Principale.MappaCryptoWallet.get(ID)[8];
        CaricaMovimentoSuccessivo(ID, MU);
    }//GEN-LAST:event_Bottone_MU_FrecciaDestraActionPerformed

    private void Bottone_ME_FrecciaDestraActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_ME_FrecciaDestraActionPerformed
        // TODO add your handling code here:
        String ME=Principale.MappaCryptoWallet.get(ID)[11];
        CaricaMovimentoSuccessivo(ID, ME);
    }//GEN-LAST:event_Bottone_ME_FrecciaDestraActionPerformed

    private void Bottone_ME_FrecciaSinistraActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_ME_FrecciaSinistraActionPerformed
        // TODO add your handling code here:
        String ME=Principale.MappaCryptoWallet.get(ID)[11];
        CaricaMovimentoPrecedente(ID, ME);
    }//GEN-LAST:event_Bottone_ME_FrecciaSinistraActionPerformed

    private void Bottone_MU_FrecciaSinistraActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_MU_FrecciaSinistraActionPerformed
        // TODO add your handling code here:
        String MU=Principale.MappaCryptoWallet.get(ID)[8];
        CaricaMovimentoPrecedente(ID, MU);
    }//GEN-LAST:event_Bottone_MU_FrecciaSinistraActionPerformed

    

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton Bottone_ME_FrecciaDestra;
    private javax.swing.JButton Bottone_ME_FrecciaSinistra;
    private javax.swing.JButton Bottone_MU_FrecciaDestra;
    private javax.swing.JButton Bottone_MU_FrecciaSinistra;
    private javax.swing.JLabel LabelLifoME;
    private javax.swing.JLabel LabelLifoMU;
    private javax.swing.JLabel LabelMovimento;
    private javax.swing.JTable Tabella_Lifo_Entrata;
    private javax.swing.JTable Tabella_Lifo_Uscita;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JScrollPane jScrollPane2;
    private javax.swing.JScrollPane jScrollPane4;
    private javax.swing.JTable jTable1;
    // End of variables declaration//GEN-END:variables

    /**
     * Voce dell'elenco informativo per una restituzione o liquidazione al valore del prestito ({@link Prestiti}): la plusvalenza
     * non è il valore della transazione meno il costo dei lotti rossi. Vuota per gli altri movimenti.
     */
    // ------------------------------------------------------------------------------------ disposizione (08/12/2026)

    /** Spiegazione del movimento, a capo da sola nella colonna di sinistra: mai tagliata, scorre se è più lunga. */
    private final javax.swing.JEditorPane TestoInformativo = new javax.swing.JEditorPane();
    private final javax.swing.JLabel Sottotitolo = new javax.swing.JLabel();
    private final Pillola Rilevanza = new Pillola();
    private final Riquadro RqEsce = new Riquadro("Esce", true), RqEntra = new Riquadro("Entra", true), RqValore = new Riquadro("Valore della transazione", false),
            RqCosto = new Riquadro("Costo uscito (LIFO)", false), RqPlus = new Riquadro("Plusvalenza", false);
    private final javax.swing.JLabel PiedeUscita = new javax.swing.JLabel(), PiedeEntrata = new javax.swing.JLabel();

    private static boolean Scuro() {
        return Principale.tema != null && Principale.tema.equalsIgnoreCase("Scuro");
    }
    static java.awt.Color Rosso() { return Scuro() ? new java.awt.Color(0xFF7B72) : new java.awt.Color(0xC62828); }
    static java.awt.Color Verde() { return Scuro() ? new java.awt.Color(0x7EE787) : new java.awt.Color(0x2E7D32); }
    static java.awt.Color Arancio() { return Scuro() ? new java.awt.Color(0xFFA657) : new java.awt.Color(0xE65100); }
    static java.awt.Color Tenue() {
        java.awt.Color c = javax.swing.UIManager.getColor("Label.disabledForeground");
        return c != null ? c : java.awt.Color.GRAY;
    }
    static java.awt.Color SfondoRiquadro() {
        java.awt.Color c = javax.swing.UIManager.getColor("Table.background");
        return c != null ? c : java.awt.Color.WHITE;
    }
    static java.awt.Color Bordo() {
        java.awt.Color c = javax.swing.UIManager.getColor("Component.borderColor");
        return c != null ? c : java.awt.Color.LIGHT_GRAY;
    }

    /**
     * Disposizione della maschera (proposta B scelta dall'utente l'08/12/2026, prototipo in {@code nocommit/Prototipi/DettaglioLifo}):
     * intestazione, spiegazione a sinistra per tutta l'altezza, a destra il riepilogo a riquadri e le due pile LIFO. Si costruisce qui
     * dopo {@code initComponents()}: il {@code .form} tiene i componenti, non la disposizione, quindi un campo si sposta qui e mai nel
     * designer. La riga del movimento ({@code jTable1}) resta nascosta: serve al menu dei movimenti, che si apre col tasto destro
     * sull'intestazione e sui riquadri.
     */
    private void CostruisciMaschera() {
        java.awt.Font Base = javax.swing.UIManager.getFont("defaultFont");
        if (Base == null) Base = LabelMovimento.getFont();
        LabelMovimento.setFont(Base.deriveFont(java.awt.Font.BOLD, Base.getSize2D() + 8f));
        Sottotitolo.setForeground(Tenue());
        LabelLifoMU.setFont(Base.deriveFont(Base.getSize2D() + 1f));
        LabelLifoME.setFont(Base.deriveFont(Base.getSize2D() + 1f));
        PiedeUscita.setForeground(Tenue());
        PiedeEntrata.setForeground(Tenue());
        PiedeUscita.setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
        PiedeEntrata.setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);

        //Pulsanti di navigazione: icona e testo come gli altri dell'applicazione
        for (javax.swing.JButton b : new javax.swing.JButton[]{Bottone_MU_FrecciaSinistra, Bottone_ME_FrecciaSinistra}) {
            b.setText("Precedente");
            Icone.Imposta(b, "FrecciaSu");
        }
        for (javax.swing.JButton b : new javax.swing.JButton[]{Bottone_MU_FrecciaDestra, Bottone_ME_FrecciaDestra}) {
            b.setText("Successivo");
            Icone.Imposta(b, "FrecciaGiu");
        }

        //Tabelle dei lotti: la colonna 0 (ordine) diventa lo stato del lotto, la moneta (una sola per pila) si nasconde
        for (JTable t : new JTable[]{Tabella_Lifo_Uscita, Tabella_Lifo_Entrata}) {
            javax.swing.table.TableColumn Stato = t.getColumnModel().getColumn(0);
            Stato.setHeaderValue("Stato");
            //prima la massima: nel form è zero, e una minima più grande non verrebbe presa
            Stato.setMaxWidth(110);
            Stato.setMinWidth(76);
            Stato.setPreferredWidth(84);
            Stato.setCellRenderer(new RendererStato());
            javax.swing.table.TableColumn Moneta = t.getColumnModel().getColumn(4);
            Moneta.setMinWidth(0);
            Moneta.setMaxWidth(0);
            Moneta.setPreferredWidth(0);
            //data, movimento, quantità (fino a diciotto decimali), costo di carico (con la somma sotto il titolo) e costo unitario: misura voluta e minima
            for (int[] k : new int[][]{{2, 125, 112}, {3, 205, 100}, {5, 165, 80}, {6, 135, 75}, {8, 105, 75}}) {
                t.getColumnModel().getColumn(k[0]).setPreferredWidth(k[1]);
                t.getColumnModel().getColumn(k[0]).setMinWidth(k[2]);
            }
            t.setRowHeight(Math.max(t.getRowHeight(), 24));
            t.setShowVerticalLines(false);
        }

        TestoInformativo.setContentType("text/html");
        TestoInformativo.setEditable(false);
        TestoInformativo.setOpaque(false);
        TestoInformativo.putClientProperty(javax.swing.JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
        TestoInformativo.setFont(Base);
        javax.swing.JScrollPane ScorriTesto = new javax.swing.JScrollPane(TestoInformativo);
        ScorriTesto.setBorder(null);
        ScorriTesto.setOpaque(false);
        ScorriTesto.getViewport().setOpaque(false);
        javax.swing.JLabel TitoloSpiegazione = new javax.swing.JLabel("Cosa succede in questo movimento");
        TitoloSpiegazione.setFont(Base.deriveFont(java.awt.Font.BOLD, Base.getSize2D() + 1f));
        TitoloSpiegazione.setIcon(new ImageIcon(getClass().getResource("/Images/24_Info.png")));
        TitoloSpiegazione.setIconTextGap(8);
        javax.swing.JPanel Spiegazione = new Scheda();
        Spiegazione.setLayout(new java.awt.BorderLayout(0, 8));
        Spiegazione.setBorder(javax.swing.BorderFactory.createEmptyBorder(10, 14, 10, 14));
        Spiegazione.add(TitoloSpiegazione, java.awt.BorderLayout.NORTH);
        Spiegazione.add(ScorriTesto, java.awt.BorderLayout.CENTER);
        Spiegazione.setPreferredSize(new java.awt.Dimension(340, 10));

        //Intestazione: titolo, sottotitolo, rilevanza; la riga del movimento nascosta per il menu
        javax.swing.JPanel Titoli = new javax.swing.JPanel();
        Titoli.setOpaque(false);
        Titoli.setLayout(new javax.swing.BoxLayout(Titoli, javax.swing.BoxLayout.Y_AXIS));
        Titoli.add(LabelMovimento);
        Titoli.add(javax.swing.Box.createVerticalStrut(2));
        Titoli.add(Sottotitolo);
        javax.swing.JPanel PostoPillola = new javax.swing.JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 14, 6));
        PostoPillola.setOpaque(false);
        PostoPillola.add(Rilevanza);
        jScrollPane4.setVisible(false);
        PostoPillola.add(jScrollPane4);
        javax.swing.JPanel Intestazione = new javax.swing.JPanel(new java.awt.BorderLayout());
        Intestazione.setOpaque(false);
        Intestazione.add(Titoli, java.awt.BorderLayout.WEST);
        Intestazione.add(PostoPillola, java.awt.BorderLayout.CENTER);
        for (GUI_OrigineCommissioni.Vista vista : GUI_OrigineCommissioni.Vista.values()) {
            javax.swing.JButton b = new javax.swing.JButton(vista.pulsante);
            BottoniCommissioni[vista.ordinal()] = b;
            b.setToolTipText(vista.suggerimento);
            Icone.Imposta(b, "Cerca");
            b.addActionListener(e -> GUI_OrigineCommissioni.Apri(vista, String.valueOf(jTable1.getModel().getValueAt(0, 0)), this));
        }
        Icone.Imposta(BottoneCosto, "Cerca");
        BottoneCosto.setToolTipText(GUI_OrigineCosto.SUGGERIMENTO);
        BottoneCosto.addActionListener(e -> GUI_OrigineCosto.Apri(String.valueOf(jTable1.getModel().getValueAt(0, 0)), this));
        Intestazione.add(ImportUI.AlCentro(ImportUI.Fila(6, BottoneCosto, ImportUI.Fila(6, BottoniCommissioni))), java.awt.BorderLayout.EAST);

        javax.swing.JPanel Riquadri = new javax.swing.JPanel(new java.awt.GridLayout(1, 5, 10, 0));
        Riquadri.setOpaque(false);
        for (Riquadro r : new Riquadro[]{RqEsce, RqEntra, RqValore, RqCosto, RqPlus}) Riquadri.add(r);

        javax.swing.JPanel Pile = new javax.swing.JPanel(new java.awt.GridLayout(2, 1, 0, 12));
        Pile.setOpaque(false);
        Pile.add(SezionePila(LabelLifoMU, Bottone_MU_FrecciaSinistra, Bottone_MU_FrecciaDestra, jScrollPane1, PiedeUscita));
        Pile.add(SezionePila(LabelLifoME, Bottone_ME_FrecciaSinistra, Bottone_ME_FrecciaDestra, jScrollPane2, PiedeEntrata));

        javax.swing.JPanel Destra = new javax.swing.JPanel(new java.awt.BorderLayout(0, 12));
        Destra.setOpaque(false);
        Destra.add(Riquadri, java.awt.BorderLayout.NORTH);
        Destra.add(Pile, java.awt.BorderLayout.CENTER);

        javax.swing.JPanel Corpo = new javax.swing.JPanel(new java.awt.BorderLayout(14, 0));
        Corpo.setOpaque(false);
        Corpo.add(Spiegazione, java.awt.BorderLayout.WEST);
        Corpo.add(Destra, java.awt.BorderLayout.CENTER);

        javax.swing.JPanel Radice = new javax.swing.JPanel(new java.awt.BorderLayout(0, 12));
        Radice.setBorder(javax.swing.BorderFactory.createEmptyBorder(14, 18, 16, 18));
        Radice.add(Intestazione, java.awt.BorderLayout.NORTH);
        Radice.add(Corpo, java.awt.BorderLayout.CENTER);
        setContentPane(Radice);

        //Menu dei movimenti (tasto destro) e dettaglio (doppio clic) del movimento mostrato, dall'intestazione e dai riquadri
        java.awt.event.MouseAdapter MenuMovimento = new java.awt.event.MouseAdapter() {
            @Override
            public void mouseReleased(java.awt.event.MouseEvent evt) {
                if (jTable1.getRowCount() == 0) return;
                jTable1.setRowSelectionInterval(0, 0);
                boolean esclusa = getModalExclusionType() != java.awt.Dialog.ModalExclusionType.NO_EXCLUDE;
                Principale.ApriMenuMovimenti(jTable1, evt, 0, esclusa || Funzioni.DialogoModaleAperto()
                        ? Funzioni.ProfiloMenuMovimenti.CONSULTAZIONE : Funzioni.ProfiloMenuMovimenti.COMPLETO,
                        GUI_LiFoTransazione.this::RicaricaDopoModifica);
            }
        };
        for (java.awt.Component c : new java.awt.Component[]{Intestazione, LabelMovimento, Sottotitolo, Rilevanza, RqEsce, RqEntra, RqValore, RqCosto, RqPlus}) {
            c.addMouseListener(MenuMovimento);
        }
        Intestazione.setToolTipText("Tasto destro: menu del movimento");

        java.awt.Rectangle Schermo = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setMinimumSize(new java.awt.Dimension(Math.min(980, Schermo.width), Math.min(600, Schermo.height)));
        setSize(Math.min(1320, Schermo.width - 20), Math.min(820, Schermo.height - 20));
    }

    private javax.swing.JPanel SezionePila(javax.swing.JLabel Titolo, javax.swing.JButton Prec, javax.swing.JButton Succ,
            javax.swing.JScrollPane Tabella, javax.swing.JLabel Piede) {
        javax.swing.JPanel Testa = new javax.swing.JPanel();
        Testa.setOpaque(false);
        Testa.setLayout(new javax.swing.BoxLayout(Testa, javax.swing.BoxLayout.X_AXIS));
        Testa.add(Titolo);
        Testa.add(javax.swing.Box.createHorizontalGlue());
        javax.swing.JLabel Nav = new javax.swing.JLabel("Movimenti di questa moneta  ");
        Nav.setForeground(Tenue());
        //su una finestra stretta si accorciano i testi, non i pulsanti
        Titolo.setMinimumSize(new java.awt.Dimension(20, 10));
        Nav.setMinimumSize(new java.awt.Dimension(0, 10));
        Testa.add(Nav);
        Testa.add(Prec);
        Testa.add(javax.swing.Box.createHorizontalStrut(6));
        Testa.add(Succ);
        javax.swing.JPanel p = new javax.swing.JPanel(new java.awt.BorderLayout(0, 6));
        p.setOpaque(false);
        p.add(Testa, java.awt.BorderLayout.NORTH);
        p.add(Tabella, java.awt.BorderLayout.CENTER);
        p.add(Piede, java.awt.BorderLayout.SOUTH);
        return p;
    }

    /** Dove è nato il costo dei lotti usati ({@link GUI_OrigineCosto}), quando questo movimento ne ha. */
    private final javax.swing.JButton BottoneCosto = new javax.swing.JButton(GUI_OrigineCosto.PULSANTE);

    /** Le commissioni dedotte una per una ({@link GUI_OrigineCommissioni}), quando questo movimento ne ha. */
    private final javax.swing.JButton[] BottoniCommissioni = new javax.swing.JButton[GUI_OrigineCommissioni.Vista.values().length];

    /** Sottotitolo, rilevanza e riquadri del riepilogo per il movimento mostrato. */
    private void AggiornaIntestazione(String[] v, boolean Rilevante) {
        for (GUI_OrigineCommissioni.Vista vista : GUI_OrigineCommissioni.Vista.values()) BottoniCommissioni[vista.ordinal()].setVisible(vista.Serve(v));
        BottoneCosto.setVisible(OrigineCosto.Serve(v));
        StringBuilder sb = new StringBuilder(FunzioniDate.DataItaliana(FunzioniDate.DataOraAlSecondo(v[0], v[1])));
        if (!v[3].isBlank()) sb.append("  ·  ").append(v[3]);
        if (!v[4].isBlank()) sb.append("  ·  wallet ").append(v[4]);
        if (v[6] != null && !v[6].isBlank()) sb.append("  ·  ").append(v[6]);
        Sottotitolo.setText(sb.toString());
        Rilevanza.Imposta(Rilevante ? "RILEVANTE" : "NON RILEVANTE", Rilevante ? Arancio() : Tenue());
        Rilevanza.setToolTipText(Rilevante ? "Il valore della transazione conta ai fini fiscali"
                : "Il movimento non genera plusvalenze: " + (ScambiMultipli.Righe(v[0]) != null ? "il costo di tutto lo scambio si divide fra le monete in entrata" : "il costo passa dalla moneta in uscita a quella in entrata"));
        RqEsce.ImpostaMoneta(RiquadroMoneta(v, true), "nessuna moneta in uscita", Rosso(), NomiNFT.Di(v[8]));
        RqEntra.ImpostaMoneta(RiquadroMoneta(v, false), "nessuna moneta in entrata", Verde(), NomiNFT.Di(v[11]));
        BigDecimal Valore = Numero(v[15]);
        RqValore.Imposta(Valore == null ? "—" : TestoEuro(Valore) + " €",
                Prestiti.CorrispettivoDiverso(v) ? "corrispettivo fiscale € " + Prestiti.CorrispettivoFiscale(v) : "valore di mercato", null, null);
        BigDecimal Costo = Numero(v[16]);
        Calcoli_PlusvalenzeNew.LifoXID Lifo = Calcoli_PlusvalenzeNew.getIDLiFo(v[0]);
        int Lotti = Lifo == null ? 0 : Lifo.Get_CryptoStackUscito().size();
        RqCosto.Imposta(Costo == null ? "—" : TestoEuro(Costo.abs()) + " €",
                Lotti == 0 ? "nessun lotto uscito" : Lotti == 1 ? "1 lotto" : Lotti + " lotti", null, null);
        BigDecimal Plus = Numero(v[19]), Commissioni = DeduzioneCommissioni.Dedotte(v);
        if (!Rilevante) {
            RqPlus.Imposta("—", "movimento non rilevante", Tenue(), null);
        } else if (Plus == null) {
            RqPlus.Imposta("—", "non calcolata", null, null);
        } else {
            RqPlus.Imposta((Plus.signum() < 0 ? "−" : "") + TestoEuro(Plus.abs()) + " €",
                    Commissioni.signum() != 0 ? "tolti " + TestoEuro(Commissioni) + " € di commissioni"
                            : Plus.signum() < 0 ? "minusvalenza" : Plus.signum() > 0 ? "plusvalenza" : "nessun guadagno né perdita",
                    Plus.signum() < 0 ? Rosso() : Plus.signum() > 0 ? Verde() : null, null);
        }
    }

    /** Un riquadro è largo poco più di cento pixel: una quantità di una blockchain, fino a diciotto decimali, ci sta solo accorciata. */
    private static final int CIFRE_NEL_RIQUADRO = 13;

    /**
     * Che cosa si legge nel riquadro di una moneta. La moneta ha una riga sua: accanto a una quantità lunga non si leggeva.
     *
     * @return quantità, moneta, tipo e la gamba per intero per il suggerimento, {@code null} se la gamba non c'è
     */
    static String[] RiquadroMoneta(String[] v, boolean Esce) {
        String Moneta = v[Esce ? 8 : 11];
        if (Moneta == null || Moneta.isBlank()) return null;
        Principale_TransazioniVista.Quanto q = Principale_TransazioniVista.InDuePezzi(v, Esce);
        String Numero = q == null ? "" : q.numero();
        if (q != null && q.valore() != null && Numero.length() > CIFRE_NEL_RIQUADRO) Numero = Principale_PrestitiVista.QtaBreve(q.valore(), "");
        return new String[] {Numero, MonetaCorta(Moneta), Principale_TransazioniVista.TipoMoneta(v, Esce), ((q == null ? "" : q.numero()) + " " + NomiNFT.Intero(Moneta)).trim() + ", " + Principale_TransazioniVista.TipoMoneta(v, Esce)};
    }

    /** Totali sotto le due pile: costo che esce e che resta, costo che entra e che c'era già. */
    private void AggiornaPiedi(String[] v, ArrayDeque<String[]> Uscito, ArrayDeque<String[]> Rimanenze, ArrayDeque<String[]> Entrato,
            ArrayDeque<String[]> Prima) {
        if (v[8].isBlank()) PiedeUscita.setText(" ");
        else PiedeUscita.setText(Uscito.isEmpty() ? "Nessun lotto esce dalla pila" : "Escono " + TestoEuro(SommaCosti(Uscito)) + " €  ·  "
                + (Rimanenze.isEmpty() ? "la pila resta vuota" : "restano " + TestoEuro(SommaCosti(Rimanenze)) + " €"));
        if (v[11].isBlank()) PiedeEntrata.setText(" ");
        else PiedeEntrata.setText((Entrato.isEmpty() ? "Nessun lotto entra nella pila" : "Entrano " + TestoEuro(SommaCosti(Entrato)) + " €") + "  ·  "
                + (Prima.isEmpty() ? "prima la pila era vuota" : "nella pila c'erano già " + TestoEuro(SommaCosti(Prima)) + " €"));
    }

    private static BigDecimal SommaCosti(ArrayDeque<String[]> Pila) {
        BigDecimal t = BigDecimal.ZERO;
        for (String[] l : Pila) {
            BigDecimal c = Numero(l[2]);
            if (c != null) t = t.add(c.abs());
        }
        return t;
    }

    /** La spiegazione del movimento in HTML, un paragrafo per argomento e una frase per riga. */
    private static String TestoSpiegazione(String[] Movimento, boolean Rilevante) {
        String R = Esa(Rosso()), V = Esa(Verde()), A = Esa(Arancio()), T = Esa(Tenue());
        StringBuilder h = new StringBuilder("<html><body style='margin:0'>");
        boolean EsceCripto = !Movimento[8].isBlank() && !"FIAT".equalsIgnoreCase(Movimento[9]);
        boolean EsceFiat = !Movimento[8].isBlank() && !EsceCripto;
        if (Rilevante) {
            //Rilevante vuol dire che il valore della transazione conta: non sempre c'è una plusvalenza (un acquisto con euro non ne ha)
            h.append("<p style='margin-top:0'><b style='color:").append(A).append("'>Movimento rilevante</b><br>")
                    .append("Il valore della transazione conta ai fini fiscali.<br>");
            if (EsceCripto) {
                h.append("La differenza fra il valore della transazione e il costo dei lotti che escono è la plusvalenza o la minusvalenza.");
            } else if (EsceFiat) {
                h.append("Esce una valuta FIAT, quindi non c'è plusvalenza né minusvalenza.<br>")
                        .append("Ciò che entra prende come costo di carico il valore della transazione.");
            } else {
                h.append("Non esce nessuna moneta.<br>Ciò che entra prende come costo di carico il valore della transazione.");
            }
            h.append("</p>");
        } else {
            h.append("<p style='margin-top:0'><b style='color:").append(A).append("'>Movimento non rilevante</b><br>")
                    .append("Non genera plusvalenze.<br>").append(ScambiMultipli.Righe(Movimento[0]) != null ? "Il costo di tutto lo scambio si divide fra le monete in entrata.</p>"
                            : "Il costo passa dalla moneta in uscita a quella in entrata.</p>");
        }
        h.append(PosizioneInformativo(Movimento));
        if (EsceCripto) {
            h.append("<p><b style='color:").append(R).append("'>Lotti in rosso</b><br>")
                    .append("Escono dalla pila LIFO della moneta in uscita.<br>")
                    .append(Rilevante ? "Il loro costo è il costo di carico che si confronta con il valore della transazione.</p>"
                            : ScambiMultipli.Righe(Movimento[0]) != null ? "Il loro costo entra in quello di tutto lo scambio.</p>" : "Il loro costo passa alla moneta in entrata.</p>");
        }
        h.append("<p><b style='color:").append(V).append("'>Lotto in verde</b><br>")
                .append("Entra nella pila LIFO della moneta in entrata.<br>")
                .append(ScambiMultipli.Righe(Movimento[0]) != null && ScambiMultipli.StessaEntrata(Movimento).size() > 1 ? "Il suo costo di carico è la sua parte del costo di tutto lo scambio.</p>"
                        : Rilevante ? "Il suo costo di carico è il valore della transazione.</p>"
                        : "Il suo costo di carico è la somma del costo dei lotti in rosso.</p>");
        h.append("<p>I lotti senza colore restano nella pila della moneta in uscita o c'erano già in quella della moneta in entrata.</p>");
        h.append(ScambioInformativo(Movimento));
        h.append(PrestitoInformativo(Movimento));
        if (Rilevante && Movimento[8].isBlank()) {
            h.append("<p style='color:").append(T).append("'>Per earn e altre rendite da detenzione la plusvalenza è uguale al valore della transazione.<br>")
                    .append("Per altri proventi, a seconda delle opzioni scelte, il costo di carico può essere zero.</p>");
        }
        return h.append("</body></html>").toString();
    }

    /** Uno scambio con più monete: che cosa esce in tutto e come si divide il costo. Le due pile di questa finestra sono solo quelle della riga. */
    private static String ScambioInformativo(String[] v) {
        String frase = Principale_ScambiMultipliVista.Frase(v);
        if (frase.isEmpty()) return "";
        StringBuilder h = new StringBuilder("<p><b>Scambio con più monete</b><br>").append(Principale_ReportHtml.Html(frase).replace("\n", "<br>")).append("</p>");
        Principale_ScambiMultipliVista.Costo k = Principale_ScambiMultipliVista.Costo(v, 8);
        if (k == null) return h.toString();
        h.append("<table width='100%' cellpadding='1' cellspacing='0'>");
        Righe(h, k.testaEscono(), k.escono());
        for (Principale_TransazioniVista.Riga r : k.conto()) Totale(h, r);
        h.append("<tr><td colspan='3'>&nbsp;</td></tr>");
        Righe(h, k.testaEntrano(), k.entrano());
        Totale(h, k.questa());
        return h.append("</table>").toString();
    }

    private static void Righe(StringBuilder h, String[] Titoli, java.util.List<String[]> Righe) {
        h.append("<tr style='color:").append(Esa(Tenue())).append("'>");
        for (int i = 0; i < 3; i++) h.append(i == 0 ? "<td>" : "<td align='right'>").append(Titoli[i]).append("</td>");
        h.append("</tr>");
        for (String[] r : Righe) {
            h.append("<tr>");
            for (int i = 0; i < 3; i++) h.append(i == 0 ? "<td>" : "<td align='right'>").append(Principale_ReportHtml.Html(r[i])).append("</td>");
            h.append("</tr>");
        }
    }

    private static void Totale(StringBuilder h, Principale_TransazioniVista.Riga r) {
        String Prima = r.totale() ? "<b>" : "", Dopo = r.totale() ? "</b>" : "";
        h.append("<tr><td colspan='2'>").append(Prima).append(Principale_ReportHtml.Html(r.nome())).append(Dopo).append("</td><td align='right'>").append(Prima).append(Principale_ReportHtml.Html(r.valore())).append(Dopo).append("</td></tr>");
    }

    /** «RITIRO DA POSIZIONE DI LIQUIDITA'» diventa «Ritiro da posizione di liquidità». */
    static String TitoloLeggibile(String Tipo) {
        if (Tipo == null || Tipo.isBlank()) return "";
        String t = Tipo.trim().replace("A'", "À").replace("E'", "È").replace("I'", "Ì").replace("O'", "Ò").replace("U'", "Ù")
                .toLowerCase(java.util.Locale.ITALY);
        return Character.toUpperCase(t.charAt(0)) + t.substring(1);
    }

    /**
     * Il nome di una moneta con gli indirizzi accorciati: «#77 (ARB:0x7777…7777)», con davanti quello della collezione se è un NFT ({@link NomiNFT}). Il nome
     * intero resta nel suggerimento.
     */
    static String MonetaCorta(String Moneta) {
        if (Moneta == null) return "";
        NomiNFT.Nft n = NomiNFT.Di(Moneta);
        return n != null ? n.InRiga() : Moneta.replaceAll("0x([0-9a-fA-F]{4})[0-9a-fA-F]{6,}([0-9a-fA-F]{4})", "0x$1…$2");
    }

    private static BigDecimal Numero(String s) {
        try {
            return s == null || s.isBlank() ? null : new BigDecimal(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String TestoEuro(BigDecimal x) {
        java.text.DecimalFormat f = new java.text.DecimalFormat("#,##0.00", java.text.DecimalFormatSymbols.getInstance(java.util.Locale.ITALY));
        return f.format(x.setScale(2, RoundingMode.HALF_UP));
    }

    private static String Esa(java.awt.Color c) {
        return String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue());
    }

    /** Pannello con angoli arrotondati e bordo sottile, nei colori del tema. */
    private static class Scheda extends javax.swing.JPanel {
        Scheda() {
            setOpaque(false);
        }

        @Override
        protected void paintComponent(java.awt.Graphics g) {
            java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
            g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(SfondoRiquadro());
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
            g2.setColor(Bordo());
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
            g2.dispose();
        }
    }

    /** Un riquadro del riepilogo: titolo piccolo, valore grande, una riga sotto. */
    private static class Riquadro extends Scheda {
        private final javax.swing.JLabel Valore = new javax.swing.JLabel(), Tipo = new javax.swing.JLabel();
        private final SchedaUI.NomeStretto Sotto = new SchedaUI.NomeStretto();
        private final java.awt.Font Piccolo, Nome;

        /** @param ConTipo se accanto al titolo ci va il tipo della moneta */
        Riquadro(String Titolo, boolean ConTipo) {
            setLayout(new javax.swing.BoxLayout(this, javax.swing.BoxLayout.Y_AXIS));
            setBorder(javax.swing.BorderFactory.createEmptyBorder(8, 12, 8, 12));
            java.awt.Font Base = javax.swing.UIManager.getFont("defaultFont");
            if (Base == null) Base = Valore.getFont();
            javax.swing.JLabel t = new javax.swing.JLabel(Titolo.toUpperCase(java.util.Locale.ITALY));
            t.setFont(Base.deriveFont(java.awt.Font.BOLD, Base.getSize2D() - 2f));
            t.setForeground(Tenue());
            Valore.setFont(Base.deriveFont(java.awt.Font.BOLD, Base.getSize2D() + 6f));
            Piccolo = Base.deriveFont(Base.getSize2D() - 1f);
            Nome = Base.deriveFont(java.awt.Font.BOLD, Base.getSize2D() + 1f);
            Sotto.setFont(Piccolo);
            Sotto.setForeground(Tenue());
            Tipo.setFont(Base.deriveFont(Base.getSize2D() - 2f));
            Tipo.setForeground(Tenue());
            javax.swing.JPanel Alto = new javax.swing.JPanel(new java.awt.BorderLayout(6, 0));
            Alto.setOpaque(false);
            Alto.setAlignmentX(0f);
            //il titolo viene prima: su una finestra stretta si accorcia il tipo, che è anche nel suggerimento
            Alto.add(t, ConTipo ? java.awt.BorderLayout.WEST : java.awt.BorderLayout.CENTER);
            if (ConTipo) Alto.add(Tipo, java.awt.BorderLayout.CENTER);
            Tipo.setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
            Alto.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, Alto.getPreferredSize().height));
            add(Alto);
            add(javax.swing.Box.createVerticalStrut(3));
            add(Valore);
            add(Sotto);
        }

        /** @param m vedi {@link #RiquadroMoneta} */
        void ImpostaMoneta(String[] m, String Vuoto, java.awt.Color Colore, NomiNFT.Nft Nft) {
            Imposta(m == null ? "—" : m[0], m == null ? Vuoto : m[1], m == null ? null : Colore, m == null ? null : SchedaUI.Suggerimento(m[3]));
            Tipo.setText(m == null ? "" : m[2]);
            Tipo.setFont(Piccolo.deriveFont(m == null || m[2].equals("Cripto") || m[2].equals("Valuta") ? java.awt.Font.PLAIN : java.awt.Font.BOLD));
            Sotto.setFont(m == null ? Piccolo : FontApplicazione.PerTesto(Nome, m[1]));
            Sotto.setForeground(m == null ? Tenue() : javax.swing.UIManager.getColor("Label.foreground"));
            if (m != null) Sotto.Di(m[1], Nft);
        }

        void Imposta(String v, String s, java.awt.Color Colore, String Suggerimento) {
            Valore.setText(v);
            Valore.setForeground(Colore != null ? Colore : javax.swing.UIManager.getColor("Label.foreground"));
            Sotto.Di(s == null || s.isBlank() ? " " : s, null);
            setToolTipText(Suggerimento);
        }
    }

    /** Etichetta a forma di pillola (rilevanza, stato del lotto). */
    private static class Pillola extends javax.swing.JLabel {
        private java.awt.Color Colore = java.awt.Color.GRAY;

        Pillola() {
            java.awt.Font Base = javax.swing.UIManager.getFont("defaultFont");
            if (Base == null) Base = getFont();
            setFont(Base.deriveFont(java.awt.Font.BOLD, Base.getSize2D() - 2f));
            setBorder(javax.swing.BorderFactory.createEmptyBorder(2, 9, 2, 9));
        }

        void Imposta(String t, java.awt.Color c) {
            setText(t);
            Colore = c;
            setForeground(c);
        }

        @Override
        protected void paintComponent(java.awt.Graphics g) {
            java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
            g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            int h = getHeight() - 1;
            g2.setColor(new java.awt.Color(Colore.getRed(), Colore.getGreen(), Colore.getBlue(), 40));
            g2.fillRoundRect(0, 0, getWidth() - 1, h, h, h);
            g2.setColor(Colore);
            g2.drawRoundRect(0, 0, getWidth() - 1, h, h, h);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /**
     * Lo stato del lotto nella colonna 0: nella pila della moneta in uscita «esce» o «resta», in quella in entrata «entra» o
     * «c'era». Lo sfondo è quello della riga, dato dal renderer delle altre colonne.
     */
    private static class RendererStato implements javax.swing.table.TableCellRenderer {
        private final Pillola p = new Pillola();
        private final javax.swing.JPanel Contenitore = new javax.swing.JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 6, 3));

        RendererStato() {
            Contenitore.add(p);
        }

        @Override
        public java.awt.Component getTableCellRendererComponent(JTable t, Object v, boolean Sel, boolean Fuoco, int Riga, int Col) {
            java.awt.Component Altro = t.getCellRenderer(Riga, 2).getTableCellRendererComponent(t, t.getValueAt(Riga, 2), Sel, false, Riga, 2);
            Contenitore.setBackground(Altro.getBackground());
            int m = t.convertRowIndexToModel(Riga);
            Object r = t.getModel().getValueAt(m, 7);
            boolean Movimento = r instanceof Boolean b && b;
            boolean Uscita = "Uscita".equalsIgnoreCase(t.getName());
            if (Uscita) p.Imposta(Movimento ? "ESCE" : "RESTA", Movimento ? new java.awt.Color(0xC62828) : java.awt.Color.GRAY);
            else p.Imposta(Movimento ? "ENTRA" : "C'ERA", Movimento ? new java.awt.Color(0x2E7D32) : java.awt.Color.GRAY);
            return Contenitore;
        }
    }

    /**
     * Voce dell'elenco per le righe di una posizione di liquidità con le quote della posizione (decisione del 09/12/2026): il ritiro
     * parziale, l'aggiunta, la chiusura dopo aggiunte o ritiri. Nella pila dell'NFT la colonna della quantità porta le quote.
     */
    private static String PosizioneInformativo(String[] Movimento) {
        String u = PosizioniLiquidita.SpiegazioneQuantita(Movimento, true);
        String e = PosizioniLiquidita.SpiegazioneQuantita(Movimento, false);
        String t = u != null ? u : e;
        if (t == null) return "";
        t = t.replace("<html>", "").replace("</html>", "");
        if (u != null && PosizioniLiquidita.TestoQuantita(Movimento, true) != null) {
            t += "<br>Nella pila dell'NFT la colonna della quantità mostra le quote della posizione, che escono in LIFO come per ogni altra"
                    + " moneta: prima i lotti più recenti, poi la parte che manca dal lotto più vecchio."
                    + "<br>L'NFT conserva la quantità.";
        } else if (u != null || e != null) {
            t += "<br>Nella pila dell'NFT la colonna della quantità mostra le quote della posizione, non la quantità dell'NFT.";
        }
        return "<p><b>Posizione di liquidità</b><br>" + t + "</p>";
    }

    private static String PrestitoInformativo(String[] Movimento) {
        if (!Prestiti.CorrispettivoDiverso(Movimento)) return "";
        StringBuilder t = new StringBuilder("<p><b>Prestito</b><br>Il <b>corrispettivo</b> della plusvalenza è <b>€ " + Prestiti.CorrispettivoFiscale(Movimento)
                + "</b>, il valore dei fondi ricevuti con il prestito, e non il valore della transazione:");
        for (String r : Prestiti.Spiegazione(Movimento[0])) t.append("<br>").append(r);
        return t.append("</p>").toString();
    }
}
