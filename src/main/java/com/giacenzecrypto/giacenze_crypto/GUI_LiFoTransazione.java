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
        this.Bottone_ME_FrecciaDestra.setIcon(Icone.FrecciaDestra);
        this.Bottone_MU_FrecciaDestra.setIcon(Icone.FrecciaDestra);
        this.Bottone_ME_FrecciaSinistra.setIcon(Icone.FrecciaSinistra);
        this.Bottone_MU_FrecciaSinistra.setIcon(Icone.FrecciaSinistra);
        setIconImage(icon.getImage());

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
        LabelMovimento.setText("<html><center><b><span style=\"font-size: 18px;\">"+Movimento[5]+" ("+Movimento[6]+")</span></b></html>");
         //Inizializza Label e Bottoni
        if (!Movimento[8].isBlank()){
            LabelLifoMU.setText("<html>L.i.F.o. Moneta Uscita : <b><span style=\"font-size: 18px;\">"+Movimento[10]+" "+Movimento[8]+"</span></b></html>");
            this.Bottone_MU_FrecciaDestra.setEnabled(true);
            this.Bottone_MU_FrecciaDestra.setToolTipText("<html>Vedi stack relativo al movimento successivo di : <b>"+Movimento[8]+"</b></html>");
            this.Bottone_MU_FrecciaSinistra.setEnabled(true);
            this.Bottone_MU_FrecciaSinistra.setToolTipText("<html>Vedi stack relativo al movimento precedente di : <b>"+Movimento[8]+"</b></html>");
        }else
        {
            LabelLifoMU.setText("<html>L.i.F.o. Moneta Uscita</html>");
            this.Bottone_MU_FrecciaDestra.setEnabled(false);
            this.Bottone_MU_FrecciaDestra.setToolTipText("");
            this.Bottone_MU_FrecciaSinistra.setEnabled(false);
            this.Bottone_MU_FrecciaSinistra.setToolTipText("");
        }
        if (!Movimento[11].isBlank()){
            LabelLifoME.setText("<html>L.i.F.o. Moneta Entrata : <b><span style=\"font-size: 18px;\">"+Movimento[13]+" "+Movimento[11]+"</span></b></html>");
            this.Bottone_ME_FrecciaDestra.setEnabled(true);
            this.Bottone_ME_FrecciaDestra.setToolTipText("<html>Vedi stack relativo al movimento successivo di : <b>"+Movimento[11]+"</b></html>");
            this.Bottone_ME_FrecciaSinistra.setEnabled(true);
            this.Bottone_ME_FrecciaSinistra.setToolTipText("<html>Vedi stack relativo al movimento precedente di : <b>"+Movimento[11]+"</b></html>");           
        }else
        {
            LabelLifoME.setText("<html>L.i.F.o. Moneta Entrata</html>");
            this.Bottone_ME_FrecciaDestra.setEnabled(false);
            this.Bottone_ME_FrecciaDestra.setToolTipText("");
            this.Bottone_ME_FrecciaSinistra.setEnabled(false);
            this.Bottone_ME_FrecciaSinistra.setToolTipText("");
        }
        
        
        if (Funzioni.MovimentoRilevante(Movimento)) {
            //Movimento Rilevante
            String text = "<html>"
                    + "<div style='font-family: Noto Sans, sans-serif; font-size: 11px;'>"
                    + "<b>Il movimento è <span style='color: #FF6600;'>RILEVANTE</span></b>, e significa che:"
                    + "<br>"
                    + "<ul style='margin-left: 15px;'>"
                    + "<li>Se esistono movimenti evidenziati in <b style='color:red;'>rosso</b> nella parte alta, "
                    + "questi genereranno una <b>plusvalenza</b> e verranno rimossi dallo stack <i>LIFO</i> relativo al token in uscita.</li>"
                    + "<li>Se esiste un movimento evidenziato in <b style='color:green;'>verde</b> nella parte bassa, "
                    + "indicherà il nuovo <b>costo di carico</b> per il token in entrata, pari al valore della transazione. "
                    + "Questo verrà aggiunto allo stack <i>LIFO</i> del token entrante.<br>"
                    + "<b>Nota:</b> in caso di <b>EARN</b> o altre forme di <i><b>rendita da detenzione</b></i>, "
                    + "verrà generata una <b>plusvalenza</b> pari al valore della transazione.<br>"
                    + "<b>Nota 2:</b> Nel caso di altri proventi e a seconda delle opzioni scelte potrebbe essere che il costo di carico sia pari a Zero"
                    + "</li>"
                    + PrestitoInformativo(Movimento)
                    + "</ul>"
                    + "</div>"
                    + "</html>";
            Label_Informazioni.setText(text);

        }else{
            //Movimento non Rilevante
            String text = "<html>"
                    + "<div style='font-family: Noto Sans, sans-serif; font-size: 11px;'>"
                    + "<b>Il movimento è <span style='color: #FF6600;'> NON RILEVANTE</span></b>, e significa che:"
                    + "<br>"
                    + "<ul style='margin-left: 15px;'>"
                    + "<li>Se esistono movimenti evidenziati in <b style='color:red;'>rosso</b> nella parte alta, "
                    + "questi verranno rimosso dallo stack <i>LIFO</i> relativo al token in uscita.</li>"
                    + "<li>Se esiste un movimento evidenziato in <b style='color:green;'>verde</b> nella parte bassa, "
                    + "indicherà il nuovo <b>costo di carico</b> per il token in entrata, pari al valore della somma dei movimenti rimossi al primo punto. "
                    + "Questo verrà aggiunto allo stack <i>LIFO</i> del token entrante.<br>"
                    + "</li>"
                    + "</ul>"
                    + "</div>"
                    + "</html>";
            Label_Informazioni.setText(text);
        }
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
        }
        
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
                riga[3]=mov[6];
            }else{
                riga[2]="Giacenza negativa";
                riga[3]="Manca movimento in ingresso";
            }
            riga[4]=ultimoRecupero[0];
            riga[5]=ultimoRecupero[1];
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
        Label_Informazioni = new javax.swing.JLabel();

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

        Label_Informazioni.setText("Testo Informativo");

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(Label_Informazioni, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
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
                .addComponent(Label_Informazioni, javax.swing.GroupLayout.PREFERRED_SIZE, 163, javax.swing.GroupLayout.PREFERRED_SIZE)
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
    private javax.swing.JLabel Label_Informazioni;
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
    private static String PrestitoInformativo(String[] Movimento) {
        if (!Prestiti.CorrispettivoDiverso(Movimento)) return "";
        StringBuilder t = new StringBuilder("<li>Il <b>corrispettivo</b> della plusvalenza è <b>€ " + Prestiti.CorrispettivoFiscale(Movimento)
                + "</b>, il valore dei fondi ricevuti con il prestito, e non il valore della transazione:");
        for (String r : Prestiti.Spiegazione(Movimento[0])) t.append("<br>").append(r);
        return t.append("</li>").toString();
    }
}
