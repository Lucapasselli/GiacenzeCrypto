/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/GUIForms/JFrame.java to edit this template
 */
package com.giacenzecrypto.giacenze_crypto;


import java.awt.Color;
import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.StringSelection;
import java.nio.charset.StandardCharsets;




/**
 *
 * @author luca.passelli
 */
public class Importazioni_Resoconto extends javax.swing.JDialog {
private static final long serialVersionUID = 8L;
    /**
     * Creates new form Importazioni_Resoconto
     */
    
    /*    int Transazioni=0;
        int TransazioniAggiunte=0;
        int TrasazioniScartate=0;
        String movimentiSconosciuti="";*/
    
    // Contesto dell'importazione appena eseguita, per il pulsante "Invia segnalazione errori":
    // dai soli righi d'errore (movimenti sconosciuti) non si capirebbe a quale import si
    // riferiscono. Catturati alla costruzione perché il resoconto viene aperto subito dopo
    // l'import (vedi DocumentiFonte.UltimaDescrizioneImport).
    private String contestoDescrizione = "";
    /** L'import da file e' stato interrotto dall'utente: vedi {@link DocumentiFonte#UltimoImportInterrotto}. */
    private boolean interrotto = false;
    private String contestoFile = "";
    private int cTotali;
    private int cAggiunte;
    private int cScartate;
    private int cSconosciute;
    private String movimentiSconosciuti = "";

    // Avviso fiscale sui prodotti derivati (Dual Investment e simili): tenuto da parte invece che
    // incassato in un riquadro del resoconto, e mostrato come dialog separato alla chiusura - vedi dispose().
    private String avvisoDerivati = "";
    private boolean avvisoDerivatiMostrato = false;

    /**
     * Soglia oltre la quale l'invio della segnalazione passa dal JSON diretto (endpoint
     * {@code /segnalazioni/errore-import}, limite server 256 KB sul corpo della richiesta) allo
     * stesso canale compresso usato per i log ({@code /segnalazioni/log}, tetto 10 MB): con
     * migliaia di transazioni scartate il testo supera facilmente 256 KB e l'invio falliva con un
     * messaggio pensato per l'altro percorso ("usa il bundle diagnostico"), che qui non significa
     * nulla. Tenuta ben sotto il limite server (e sotto i 200.000 caratteri a cui il server
     * comunque tronca il corpo diretto) per lasciare margine all'overhead di escaping del JSON.
     */
    private static final int SOGLIA_COMPRESSIONE_BYTE = 150 * 1024;

    public Importazioni_Resoconto() {
        setModalityType(ModalityType.APPLICATION_MODAL);
        initComponents();
        //Nascondo gli scrollpane e non solo i TextPane che contengono: nascondendo solo questi ultimi
        //resterebbero visibili due riquadri vuoti anche quando non c'è nulla da segnalare.
        jScrollPane1.setVisible(false);
        jScrollPane2.setVisible(false);
        TextPane_Attenzione.setVisible(false);
        TextPane_Errori.setVisible(false);
        //Il testo si legge dall'inizio: con il cursore che segue l'ultima riga scritta il riquadro si apriva già scorso
        //in fondo e la prima riga delle note restava tagliata sopra.
        for (javax.swing.text.JTextComponent t : new javax.swing.text.JTextComponent[]{TextPane_Attenzione, TextPane_Errori}) {
            if (t.getCaret() instanceof javax.swing.text.DefaultCaret c) c.setUpdatePolicy(javax.swing.text.DefaultCaret.NEVER_UPDATE);
        }

        //Il vecchio pulsante "Copia errori negli appunti" diventa l'invio diretto della segnalazione
        //(il .form resta invariato: qui si cambia solo l'etichetta e, nell'handler, il comportamento).
        Bottone_CopiaAppunti.setText("Invia segnalazione errori");

        contestoDescrizione = DocumentiFonte.UltimaDescrizioneImport == null ? "" : DocumentiFonte.UltimaDescrizioneImport;
        contestoFile = DocumentiFonte.UltimoFileImport == null ? "" : DocumentiFonte.UltimoFileImport;
        interrotto = DocumentiFonte.UltimoImportInterrotto;
    }

    /**
     * Popola il riepilogo a partire dall'esito di un'importazione, intestandolo con la sua origine.
     * <p>È la forma usata dallo scaricamento via API degli exchange, dove più importazioni possono essere
     * sommate in un unico esito e mostrate in una sola finestra.
     * @param E esito dell'importazione (o somma degli esiti di più exchange)
     */
    public void ImpostaValori(Importazioni.Esito E) {
        if (!E.Origine.isBlank()) {
            Label_Titolo.setText("RESOCONTO IMPORTAZIONE - " + E.Origine.toUpperCase());
            //L'origine dell'esito (scaricamento API di più exchange sommati) è più precisa della
            //descrizione dell'ultimo documento: la si preferisce quando c'è.
            contestoDescrizione = E.Origine;
        }
        //Il conteggio di più importazioni sommate prende il posto di quello dell'ultima, che il resoconto legge
        Importazioni.ClassificazioniAnnullate = E.ClassificazioniAnnullate;
        ImpostaValori(E.Transazioni, E.Aggiunte, E.Scartate, E.Sconosciute, E.MovimentiSconosciuti);
    }

    /**
     * Popola i campi del riepilogo con i conteggi dell'importazione appena eseguita, evidenziando in
     * rosso le transazioni scartate/sconosciute quando presenti e abilitando il pulsante di copia degli
     * errori se sono presenti movimenti sconosciuti.
     * @param T numero totale di transazioni elaborate
     * @param TAggiunte numero di transazioni importate con successo
     * @param TScartate numero di transazioni scartate perché già esistenti
     * @param TSconosciute numero di transazioni scartate perché di tipo sconosciuto
     * @param movScon testo con l'elenco dei movimenti sconosciuti, vuoto se nessuno
     */
    public void ImpostaValori(int T,int TAggiunte,int TScartate,int TSconosciute,String movScon){

        this.Text_TransTotali.setText(String.valueOf(T));
        this.Text_TransImportate.setText(String.valueOf(TAggiunte));
        this.Text_TransScartate.setText(String.valueOf(TScartate));
        this.Text_TransSconosciute.setText(String.valueOf(TSconosciute));
        this.cTotali = T;
        this.cAggiunte = TAggiunte;
        this.cScartate = TScartate;
        this.cSconosciute = TSconosciute;
        this.movimentiSconosciuti = movScon == null ? "" : movScon;
        if (TSconosciute==0) Text_TransSconosciute.setForeground(Color.BLACK); else Text_TransSconosciute.setForeground(Color.RED);
        if (TScartate==0) this.Text_TransScartate.setForeground(Color.BLACK); else Text_TransScartate.setForeground(Color.RED);
        //Dopo un Interrompi i conteggi sono parziali: senza questo avviso il resoconto sembrava quello di
        //un'importazione finita (e un'importazione CSV interrotta non scrive nulla, quindi "0 importate").
        String avvisoInterruzione = "";
        if (interrotto) {
            Label_Titolo.setText("IMPORTAZIONE INTERROTTA");
            Label_Titolo.setForeground(Color.RED);
            avvisoInterruzione = "<b><center>IMPORTAZIONE INTERROTTA</b><br><br>"
                    + "<center>L'importazione è stata interrotta prima della fine: i conteggi qui sotto riguardano"
                    + " solo la parte elaborata fino a quel momento.<br>"
                    + "<center>Per completarla ripeti l'importazione dello stesso file:"
                    + " i movimenti già presenti non vengono duplicati.";
        }
        //Informativo, non un errore : i giroconti FIAT abbinati (GirocontiFiat), che su un reimport sono
        //l'unico effetto visibile dell'importazione
        String notaGiroconti = GirocontiFiat.TestoResoconto();
        //Scambi fatti dalle pool interne degli exchange, registrati da soli (PoolInterne)
        String notaPool = PoolInterne.TestoResoconto();
        if (!notaPool.isEmpty()) {
            notaGiroconti = notaGiroconti.isEmpty() ? notaPool : notaGiroconti + "<br><br>" + notaPool;
        }
        //Prestiti e restituzioni della Credit Line di Nexo classificati da soli (NexoCreditLine)
        String notaNexo = NexoCreditLine.TestoResoconto();
        if (!notaNexo.isEmpty()) {
            notaGiroconti = notaGiroconti.isEmpty() ? notaNexo : notaGiroconti + "<br><br>" + notaNexo;
        }
        //Gli scambi differiti che il programma ha abbinato da solo per tempo e valore: l'utente deve poterli vedere
        String notaDifferiti = Importazioni.TestoScambiDifferitiAutomatici();
        if (!notaDifferiti.isEmpty()) {
            notaGiroconti = notaGiroconti.isEmpty() ? notaDifferiti : notaGiroconti + "<br><br>" + notaDifferiti;
        }
        //I trasferimenti fra wallet propri classificati da soli perché provati (Principale_GirocontiAutomatici)
        String notaGirocontiAuto = Principale_GirocontiAutomatici.TestoResoconto();
        if (!notaGirocontiAuto.isEmpty()) {
            notaGiroconti = notaGiroconti.isEmpty() ? notaGirocontiAuto : notaGiroconti + "<br><br>" + notaGirocontiAuto;
        }
        //Anche questa informativa: i movimenti classificati che «sovrascrivi esistenti» ha riportato da classificare
        String notaClassificazioni = Importazioni.TestoClassificazioniAnnullate();
        if (!notaClassificazioni.isEmpty()) {
            notaGiroconti = notaGiroconti.isEmpty() ? notaClassificazioni : notaGiroconti + "<br><br>" + notaClassificazioni;
        }
        //E le opzioni della configurazione che questa versione non conosce (ImportazioneGenerica.CHIAVI_NOTE)
        String notaChiavi = Importazioni.TestoChiaviConfigSconosciute();
        if (!notaChiavi.isEmpty()) {
            notaGiroconti = notaGiroconti.isEmpty() ? notaChiavi : notaGiroconti + "<br><br>" + notaChiavi;
        }
        //E i valori della configurazione che dovrebbero essere tipi interni e non lo sono (TipiSconosciuti)
        String notaTipi = Importazioni.TestoTipiConfigSconosciuti();
        if (!notaTipi.isEmpty()) {
            notaGiroconti = notaGiroconti.isEmpty() ? notaTipi : notaGiroconti + "<br><br>" + notaTipi;
        }
        if (!movScon.trim().equalsIgnoreCase("")){
            this.Bottone_CopiaAppunti.setEnabled(true);
            this.jScrollPane1.setVisible(true);
            this.jScrollPane2.setVisible(true);
            this.TextPane_Attenzione.setVisible(true);
            this.TextPane_Errori.setVisible(true);
            this.TextPane_Errori.setText(movScon);
            //Il riquadro d'avviso non manda più a una mail: c'è il pulsante "Invia segnalazione errori".
            this.TextPane_Attenzione.setText("<html><body><p style=\"margin-top:0\">"
                    + (avvisoInterruzione.isEmpty() ? "" : avvisoInterruzione + "<br><br>")
                    + "<b><center>ATTENZIONE: alcune transazioni non sono state importate.</b><br><br>"
                    + "<center>I movimenti elencati qui sotto non sono riconosciuti dall'import del programma.<br>"
                    + "<center>Premi il pulsante <b>Invia segnalazione errori</b> per mandarli all'autore:"
                    + " verranno spediti solo queste righe, il tipo di importazione e la versione del programma."
                    + (notaGiroconti.isEmpty() ? "" : "<br><br>" + FunzioniDate.DataItaliana(notaGiroconti))
                    + "</p></body></html>");
        } else if (interrotto || !notaGiroconti.isEmpty()) {
            this.jScrollPane1.setVisible(true);
            this.TextPane_Attenzione.setVisible(true);
            String separatore = avvisoInterruzione.isEmpty() || notaGiroconti.isEmpty() ? "" : "<br><br>";
            this.TextPane_Attenzione.setText("<html><body><p style=\"margin-top:0\">" + avvisoInterruzione
                    + separatore + FunzioniDate.DataItaliana(notaGiroconti)
                    + "</p></body></html>");
        }
        this.avvisoDerivati = Importazioni.TestoAvvisoDerivati();
        pack();


    }

    /**
     * Popola il riepilogo con l'esito di un abbinamento {@link Binance_DualInvestment}, rietichettando
     * i quattro campi del resoconto generico invece di aggiungerne di nuovi al {@code .form}: le
     * etichette e i colori non hanno lo stesso significato di un import CSV (qui non ci sono
     * "transazioni scartate perché già esistenti", e "non ancora liquidati" non è un errore), ma la
     * struttura del dialogo - titolo, quattro conteggi, elenco dei casi da rivedere - è la stessa.
     * {@link Binance_DualInvestment#Abbina} segnala sempre le causali Dual Savings Purchase/Settlement,
     * quindi l'avviso fiscale sui derivati (mostrato come dialog separato da {@link #dispose()}, non più
     * incassato qui) compare sempre, indipendentemente da quanti contratti siano stati abbinati.
     * @param E esito dell'abbinamento
     */
    public void ImpostaValoriDualInvestment(Binance_DualInvestment.Esito E) {
        Label_Titolo.setText("RESOCONTO ABBINAMENTO DUAL INVESTMENT");
        Label_TransTotali.setText("Contratti nel file :");
        Label_TransImportate.setText("Abbinati o aggiornati :");
        Label_TransScartate.setText("Non liquidati o già a posto :");
        Label_TransSconosciute.setText("Ambigui o non trovati in archivio :");

        //Aggiornati: già abbinati da una versione precedente, a cui è stato scritto il gruppo del contratto
        int aggiunti = E.abbinati + E.aggiornati;
        int scartati = E.nonAncoraLiquidati + E.giaAPosto;
        this.Text_TransTotali.setText(String.valueOf(E.contrattiTotali));
        this.Text_TransImportate.setText(String.valueOf(aggiunti));
        this.Text_TransScartate.setText(String.valueOf(scartati));
        //Un contratto ancora aperto non è un errore: colore neutro anche se diverso da zero.
        this.Text_TransScartate.setForeground(Color.BLACK);
        int nonAbbinati = E.ambigui + E.nonTrovati;
        this.Text_TransSconosciute.setText(String.valueOf(nonAbbinati));
        this.Text_TransSconosciute.setForeground(nonAbbinati == 0 ? Color.BLACK : Color.RED);

        this.cTotali = E.contrattiTotali;
        this.cAggiunte = aggiunti;
        this.cScartate = scartati;
        this.cSconosciute = nonAbbinati;
        this.movimentiSconosciuti = String.join("\n", E.dettagli);

        if (!E.dettagli.isEmpty()) {
            this.Bottone_CopiaAppunti.setEnabled(true);
            this.jScrollPane1.setVisible(true);
            this.jScrollPane2.setVisible(true);
            this.TextPane_Attenzione.setVisible(true);
            this.TextPane_Errori.setVisible(true);
            this.TextPane_Errori.setText(FunzioniDate.DataItaliana(this.movimentiSconosciuti));
            this.TextPane_Attenzione.setText("<html><body><p style=\"margin-top:0\">"
                    + "<b><center>ATTENZIONE: alcuni contratti non sono stati abbinati automaticamente.</b><br><br>"
                    + "<center>I contratti elencati qui sotto sono ambigui oppure non sono stati trovati in archivio.<br>"
                    + "<center>Premi il pulsante <b>Invia segnalazione errori</b> per mandarli all'autore:"
                    + " verranno spediti solo queste righe, il tipo di importazione e la versione del programma."
                    + "</p></body></html>");
        }

        this.avvisoDerivati = Importazioni.TestoAvvisoDerivati();
        pack();
    }

    /**
     * Popola il riepilogo con l'esito di un arricchimento {@link Bybit_DepositiPrelievi}, rietichettando i
     * quattro campi come fa {@link #ImpostaValoriDualInvestment}: qui non si aggiungono movimenti, si
     * completano quelli esistenti, e una riga già letta in un giro precedente non è un errore.
     * @param E esito dell'arricchimento
     */
    public void ImpostaValoriBybitDepositiPrelievi(Bybit_DepositiPrelievi.Esito E) {
        Label_Titolo.setText("RESOCONTO DEPOSITI E PRELIEVI BYBIT");
        Label_TransTotali.setText("Righe nei file :");
        Label_TransImportate.setText("Movimenti completati :");
        Label_TransScartate.setText("Già completati o non conclusi :");
        Label_TransSconosciute.setText("Ambigui o non trovati in archivio :");

        int scartate = E.giaArricchiti + E.nonCompletati;
        int nonAbbinati = E.ambigui + E.nonTrovati;
        this.Text_TransTotali.setText(String.valueOf(E.righeTotali));
        this.Text_TransImportate.setText(String.valueOf(E.arricchiti));
        this.Text_TransScartate.setText(String.valueOf(scartate));
        this.Text_TransScartate.setForeground(Color.BLACK);
        this.Text_TransSconosciute.setText(String.valueOf(nonAbbinati));
        this.Text_TransSconosciute.setForeground(nonAbbinati == 0 ? Color.BLACK : Color.RED);

        this.cTotali = E.righeTotali;
        this.cAggiunte = E.arricchiti;
        this.cScartate = scartate;
        this.cSconosciute = nonAbbinati;
        this.movimentiSconosciuti = String.join("\n", E.dettagli);

        if (!E.dettagli.isEmpty()) {
            this.Bottone_CopiaAppunti.setEnabled(true);
            this.jScrollPane1.setVisible(true);
            this.jScrollPane2.setVisible(true);
            this.TextPane_Attenzione.setVisible(true);
            this.TextPane_Errori.setVisible(true);
            this.TextPane_Errori.setText(FunzioniDate.DataItaliana(this.movimentiSconosciuti));
            this.TextPane_Attenzione.setText("<html><body><p style=\"margin-top:0\">"
                    + "<b><center>ATTENZIONE: alcune righe non sono state abbinate a un movimento.</b><br><br>"
                    + "<center>Se mancano i movimenti, importa prima gli Asset Change Details dei conti Spot e Funding"
                    + " e poi rileggi questo file: le righe gi&agrave; completate non vengono toccate."
                    + "</p></body></html>");
        }

        this.avvisoDerivati = Importazioni.TestoAvvisoDerivati();
        pack();
    }

    /**
     * Popola il riepilogo con l'esito di un abbinamento {@link Binance_AutoInvest}, rietichettando i quattro campi come
     * fa {@link #ImpostaValoriDualInvestment}. Si contano esecuzioni dei piani, ribilanciamenti e riscatti; "già a
     * posto" comprende gli scambi differiti automatici che coincidevano col file e sono stati lasciati com'erano.
     * @param E esito dell'abbinamento
     */
    public void ImpostaValoriAutoInvest(Binance_AutoInvest.Esito E) {
        Label_Titolo.setText("RESOCONTO PIANI AUTO-INVEST");
        Label_TransTotali.setText("Esecuzioni, ribilanciamenti e riscatti :");
        Label_TransImportate.setText("Abbinati :");
        Label_TransScartate.setText("Già a posto :");
        Label_TransSconosciute.setText("Non abbinati :");

        int nonAbbinati = E.NonSistemati();
        this.Text_TransTotali.setText(String.valueOf(E.Totali()));
        this.Text_TransImportate.setText(String.valueOf(E.Creati()));
        this.Text_TransScartate.setText(String.valueOf(E.GiaAPosto()));
        this.Text_TransScartate.setForeground(Color.BLACK);
        this.Text_TransSconosciute.setText(String.valueOf(nonAbbinati));
        this.Text_TransSconosciute.setForeground(nonAbbinati == 0 ? Color.BLACK : Color.RED);

        this.cTotali = E.Totali();
        this.cAggiunte = E.Creati();
        this.cScartate = E.GiaAPosto();
        this.cSconosciute = nonAbbinati;
        java.util.List<String> righe = new java.util.ArrayList<>(E.avvisi);
        righe.addAll(E.dettagli);
        if (E.monetePerPrezzo > 0) {
            righe.add(0, "Verso dei ribilanciamenti ricavato dai prezzi di mercato per " + E.monetePerPrezzo + " monete"
                    + " (piano non ancora riscattato): le quantità di pochi centesimi possono avere il verso sbagliato");
        }
        this.movimentiSconosciuti = String.join("\n", righe);

        if (!righe.isEmpty()) {
            this.Bottone_CopiaAppunti.setEnabled(true);
            this.jScrollPane1.setVisible(true);
            this.jScrollPane2.setVisible(true);
            this.TextPane_Attenzione.setVisible(true);
            this.TextPane_Errori.setVisible(true);
            this.TextPane_Errori.setText(FunzioniDate.DataItaliana(this.movimentiSconosciuti));
            this.TextPane_Attenzione.setText("<html><body><p style=\"margin-top:0\">"
                    + "<b><center>ATTENZIONE: verificare le righe qui sotto.</b><br><br>"
                    + "<center>Se mancano i movimenti, importa prima il CSV delle transazioni Binance del periodo e poi"
                    + " rileggi i file Auto-Invest: quello che &egrave; gi&agrave; stato abbinato non viene toccato."
                    + "</p></body></html>");
        }

        this.avvisoDerivati = Importazioni.TestoAvvisoDerivati();
        pack();
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        Label_Titolo = new javax.swing.JLabel();
        Label_TransTotali = new javax.swing.JLabel();
        Label_TransImportate = new javax.swing.JLabel();
        Label_TransScartate = new javax.swing.JLabel();
        jScrollPane1 = new javax.swing.JScrollPane();
        TextPane_Attenzione = new javax.swing.JTextPane();
        jScrollPane2 = new javax.swing.JScrollPane();
        TextPane_Errori = new javax.swing.JTextPane();
        Text_TransTotali = new javax.swing.JTextField();
        Text_TransImportate = new javax.swing.JTextField();
        Text_TransScartate = new javax.swing.JTextField();
        Bottone_Ok = new javax.swing.JButton();
        Bottone_CopiaAppunti = new javax.swing.JButton();
        Label_TransSconosciute = new javax.swing.JLabel();
        Text_TransSconosciute = new javax.swing.JTextField();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);

        Label_Titolo.setFont(new java.awt.Font("Noto Sans", 1, 14)); // NOI18N
        Label_Titolo.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        Label_Titolo.setText("RESOCONTO IMPORTAZIONE");

        Label_TransTotali.setText("Transazioni Totali :");

        Label_TransImportate.setText("Transazioni Importate :");

        Label_TransScartate.setText("Transazioni Scartate perchè già esistenti :");

        TextPane_Attenzione.setEditable(false);
        TextPane_Attenzione.setContentType("text/html"); // NOI18N
        TextPane_Attenzione.setText("<html>\r\n  <head>\r\n\r\n  </head>\r\n  <body>\r\n    <p style=\"margin-top: 0\">\r\n      \r<b><center>ATTENZIONE!!! &#9    ALCUNE TRANSAZIONI SONO STATE SCARTATE!</b><br><br>\n<center> Le transazioni di seguito elencate non sono contemplate dall'import del programma<br>\n<center>e' quindi importate segnalare la cosa affinchè possano essere aggiunte all'import<br><br>\n<center>Mandare una mail all'indirizzo <b>giacenzecrypto@gmail.com</b> con il dettaglio dei movimenti presenti <br>\n<center>qua sotto se si vuole che vengano implementate nelle versioni successive del programma<br>\n    </p>\r\n  </body>\r\n</html>\r\n");
        jScrollPane1.setViewportView(TextPane_Attenzione);

        TextPane_Errori.setEditable(false);
        jScrollPane2.setViewportView(TextPane_Errori);

        Text_TransTotali.setEditable(false);
        Text_TransTotali.setFont(new java.awt.Font("Noto Sans", 1, 12)); // NOI18N

        Text_TransImportate.setEditable(false);
        Text_TransImportate.setFont(new java.awt.Font("Noto Sans", 1, 12)); // NOI18N

        Text_TransScartate.setEditable(false);
        Text_TransScartate.setFont(new java.awt.Font("Noto Sans", 1, 12)); // NOI18N
        Text_TransScartate.setForeground(new java.awt.Color(204, 0, 0));

        Bottone_Ok.setFont(new java.awt.Font("Noto Sans", 1, 12)); // NOI18N
        Bottone_Ok.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/24_Salva.png"))); // NOI18N
        Bottone_Ok.setText("OK");
        Bottone_Ok.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_OkActionPerformed(evt);
            }
        });

        Bottone_CopiaAppunti.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/24_Copia.png"))); // NOI18N
        Bottone_CopiaAppunti.setText("Copia errori negli appunti");
        Bottone_CopiaAppunti.setEnabled(false);
        Bottone_CopiaAppunti.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_CopiaAppuntiActionPerformed(evt);
            }
        });

        Label_TransSconosciute.setText("Transazioni Scartate perchè sconosciute :");

        Text_TransSconosciute.setEditable(false);
        Text_TransSconosciute.setFont(new java.awt.Font("Noto Sans", 1, 12)); // NOI18N
        Text_TransSconosciute.setForeground(new java.awt.Color(255, 51, 51));

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jScrollPane2)
                    .addComponent(Label_Titolo, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, 563, Short.MAX_VALUE)
                    .addComponent(jScrollPane1, javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(Bottone_CopiaAppunti, javax.swing.GroupLayout.PREFERRED_SIZE, 260, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(Bottone_Ok, javax.swing.GroupLayout.PREFERRED_SIZE, 100, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(layout.createSequentialGroup()
                        .addGap(6, 6, 6)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(Label_TransSconosciute, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(Label_TransImportate, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(Label_TransScartate, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(Label_TransTotali, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                        .addGap(18, 18, 18)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(Text_TransTotali)
                            .addComponent(Text_TransImportate)
                            .addComponent(Text_TransScartate)
                            .addComponent(Text_TransSconosciute))))
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(Label_Titolo)
                .addGap(26, 26, 26)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(Label_TransTotali)
                    .addComponent(Text_TransTotali, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(Label_TransImportate)
                    .addComponent(Text_TransImportate, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(Label_TransScartate)
                    .addComponent(Text_TransScartate, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(Text_TransSconosciute, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(Label_TransSconosciute))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jScrollPane1, javax.swing.GroupLayout.PREFERRED_SIZE, 128, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jScrollPane2, javax.swing.GroupLayout.PREFERRED_SIZE, 194, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(Bottone_CopiaAppunti, javax.swing.GroupLayout.DEFAULT_SIZE, 50, Short.MAX_VALUE)
                    .addComponent(Bottone_Ok, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        pack();
    }// </editor-fold>//GEN-END:initComponents

    private void Bottone_OkActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_OkActionPerformed
        // TODO add your handling code here:
        this.dispose();
    }//GEN-LAST:event_Bottone_OkActionPerformed

    /**
     * Oltre a chiudere la finestra, fa comparire l'avviso fiscale sui derivati (se presente) come dialog
     * separato: intercetta sia il pulsante OK sia la chiusura dalla X, che finiscono comunque qui perché
     * {@code defaultCloseOperation} è {@code DISPOSE_ON_CLOSE}. Un riquadro incassato nel resoconto, fra i
     * conteggi e gli errori, si leggeva poco; qui compare da solo, dopo che l'utente ha già visto l'esito
     * dell'importazione.
     */
    @Override
    public void dispose() {
        if (!avvisoDerivatiMostrato) {
            avvisoDerivatiMostrato = true;
            if (!avvisoDerivati.isBlank()) MostraAvvisoDerivati();
            ChiediDerivatiAnniDichiarati();
            ChiediScambiPool();
            ChiediAbbinamentoRientriMargine();
        }
        super.dispose();
    }

    /**
     * Movimenti su derivati appena importati con la data in un anno che ha una dichiarazione definitiva: sono nati da
     * classificare ({@link Principale_Derivati#InAttesa}). Si chiede se classificarli adesso, per esempio perché la
     * dichiarazione di quell'anno non è ancora stata presentata, o lasciarli per la voce di menu.
     */
    private void ChiediDerivatiAnniDichiarati() {
        java.util.List<String[]> inAttesa = Principale_Derivati.InAttesa();
        if (inAttesa.isEmpty()) {
            Principale_Derivati.ScartaInAttesa();
            return;
        }
        String anni = String.join(", ", Principale_Derivati.AnniInAttesa());
        int n = inAttesa.size();
        //Con P2 quelli sul conto derivati contano gia' come derivati anche da classificare (ContoDerivati.CalcolatoComeDerivato)
        long sulConto = !ContoDerivati.Attivo() ? 0
                : inAttesa.stream().filter(v -> ContoDerivati.CalcolatoComeDerivato(v, Principale.MappaCryptoWallet)).count();
        String notaConto = sulConto == 0 ? ""
                : "\n\n" + (sulConto == n ? (n == 1 ? "Questo movimento sta" : "Questi movimenti stanno")
                : sulConto + " di questi movimenti stanno") + " sul conto derivati e contano già come derivati anche da classificare: "
                + "il loro risultato va nella colonna PnL Derivati in Euro e la classificazione non lo cambia.";
        AppDialog.DialogResult r = AppDialog.builder(this)
                .windowTitle("Derivati in anni già dichiarati")
                .bodyTitle("Movimenti su derivati in anni con una dichiarazione definitiva")
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.WARNING)
                .message((n == 1 ? "1 movimento su derivati appena importato ha" : n + " movimenti su derivati appena importati hanno")
                        + " la data in anni con una dichiarazione definitiva archiviata (" + anni + "). "
                        + (n == 1 ? "È rimasto" : "Sono rimasti") + " da classificare, per non cambiare i valori di quegli anni.")
                .details("Da classificare sono trattati come cripto-attività: concorrono a plusvalenze e giacenze cripto, e il loro "
                        + "risultato non va nella colonna PnL Derivati in Euro.\n\n"
                        + "Classificandoli adesso nascono come gli altri movimenti su derivati importati: il loro risultato esce dalle "
                        + "plusvalenze delle cripto-attività e cambiano le plusvalenze e le giacenze di quegli anni e dei successivi. "
                        + "Il confronto con la dichiarazione definitiva segnalerà la differenza. Ha senso, per esempio, se la "
                        + "dichiarazione di quegli anni non è ancora stata presentata.\n\n"
                        + "Lasciandoli da classificare si possono classificare anche dopo, con la voce Classifica come derivato del "
                        + "menu dei movimenti." + notaConto)
                .action(AppDialog.DialogAction.builder("classifica", "Classificali adesso")
                        .role(AppDialog.ActionRole.SECONDARY).build())
                //Il pulsante principale e la chiusura con la X lasciano tutto com'e': un anno dichiarato non cambia senza una scelta
                .action(AppDialog.DialogAction.builder("lascia", "Lasciali da classificare")
                        .role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (r != null && r.isAction("classifica")) {
            if (Principale_Derivati.ClassificaInAttesa() > 0) Principale.TabellaCryptodaAggiornare = true;
        } else {
            Principale_Derivati.ScartaInAttesa();
        }
    }

    /**
     * Scambi delle pool interne ({@link PoolInterne}) calcolati dall'importazione: nessuno è stato scritto, perché sono movimenti
     * ricavati dal programma e non dal file (decisione dell'utente del 12/12/2026). Si elencano e si chiede se registrarli, con un
     * avviso a parte per quelli in anni con una dichiarazione definitiva. Né il pulsante principale né la X creano movimenti.
     */
    private void ChiediScambiPool() {
        java.util.List<PoolInterne.Scambio> inAttesa = PoolInterne.InAttesa();
        if (inAttesa.isEmpty()) return;
        int n = inAttesa.size();
        String dichiarati = String.join(", ", PoolInterne.AnniDichiaratiInAttesa());
        StringBuilder elenco = new StringBuilder();
        int mostrati = 0;
        for (PoolInterne.Scambio s : inAttesa) {
            if (mostrati == 100) {
                elenco.append("e altri ").append(n - mostrati).append(".\n");
                break;
            }
            elenco.append(PoolInterne.Descrizione(s)).append("\n");
            mostrati++;
        }
        String avvisoDichiarati = dichiarati.isEmpty() ? ""
                : "\nAlcuni scambi hanno la data in anni con una dichiarazione definitiva archiviata (" + dichiarati + ").\n"
                + "Registrandoli cambiano le plusvalenze e le giacenze di quegli anni e il confronto con la definitiva segnalerà la differenza.";
        AppDialog.DialogResult r = AppDialog.builder(this)
                .windowTitle("Scambi delle pool interne")
                .bodyTitle(n == 1 ? "Uno scambio di una pool interna da confermare" : n + " scambi delle pool interne da confermare")
                .showTitleInBody(true)
                .theme()
                .type(dichiarati.isEmpty() ? AppDialog.DialogType.INFO : AppDialog.DialogType.WARNING)
                .message("La pool interna dell'exchange restituisce le due monete in proporzioni diverse da quelle versate, perché nel "
                        + "frattempo ne scambia una parte.\n"
                        + "Il programma ha ricavato questo scambio dalle quantità versate e ritirate, uno per ogni ritiro, ma non "
                        + (n == 1 ? "lo ha registrato" : "li ha registrati") + ".\n"
                        + "Registrandoli il sotto-wallet della pool torna a zero e il costo di carico passa dalla moneta data a quella "
                        + "ricevuta."
                        + avvisoDichiarati)
                .detailsScrollable()
                .details("Scambi calcolati (data del ritiro, pool, moneta data e ricevuta):\n" + elenco
                        + "\nSenza lo scambio la differenza resta sul sotto-wallet della pool: una moneta risulta negativa e compare fra le "
                        + "giacenze negative, la moneta ricevuta in più non ha costo di carico e quella data conserva il suo.\n\n"
                        + "Più tardi: non si registra niente e la domanda torna alla prossima importazione di questo exchange.\n"
                        + "Lasciali così: non si registra niente e questi ritiri non vengono più proposti all'importazione.\n"
                        + "Si possono riprendere da Analisi Crypto, Verifica Saldi Negativi, pulsante Scambi delle pool.")
                .action(AppDialog.DialogAction.builder("registra", n == 1 ? "Registralo" : "Registrali")
                        .role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("lascia", "Lasciali così")
                        .role(AppDialog.ActionRole.NEUTRAL).build())
                //Il pulsante principale e la X non registrano e non marcano niente: la domanda torna alla prossima importazione
                .action(AppDialog.DialogAction.builder("dopo", "Più tardi")
                        .role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (r != null && r.isAction("registra")) {
            PoolInterne.ScriviInAttesa();
        } else if (r != null && r.isAction("lascia")) {
            PoolInterne.LasciaInAttesa();
        } else {
            PoolInterne.ScartaInAttesa();
        }
    }

    /**
     * Posizioni OKX aperte con la versione 1.0.66 e chiuse in questa importazione: il margine e' rientrato con un deposito da
     * classificare. Si propone di abbinarlo subito ai prelievi di allora ({@link Principale_RientroMargine}), una posizione alla volta,
     * oppure di lasciarlo per la voce di menu. Mai in automatico: i prelievi li sceglie l'utente.
     */
    private void ChiediAbbinamentoRientriMargine() {
        java.util.List<String> rientri = Principale_RientroMargine.DaAbbinareDopoImportazione();
        if (rientri.isEmpty()) return;
        int n = rientri.size();
        AppDialog.DialogResult r = AppDialog.builder(this)
                .windowTitle("Rientro del margine")
                .bodyTitle("Posizioni aperte con la versione 1.0.66 e chiuse adesso")
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.INFO)
                .message((n == 1 ? "1 posizione su derivati aperta" : n + " posizioni su derivati aperte")
                        + " con la versione 1.0.66 " + (n == 1 ? "si è chiusa" : "si sono chiuse") + " in questa importazione. "
                        + "Il margine è rientrato con un deposito da classificare, e il prelievo del margine di allora è ancora da classificare.")
                .details("Da classificare tutti e due compaiono fra gli errori e, con l'impostazione iniziale in cui i movimenti non "
                        + "classificati entrano nel calcolo delle plusvalenze, il prelievo conta come una cessione e il deposito entra a "
                        + "costo zero.\n\n"
                        + "Abbinandoli diventano un blocco e uno sblocco di collaterale: il costo di carico segue il margine. Il margine "
                        + "che non è rientrato, cioè il funding pagato prima dell'aggiornamento, diventa un addebito per derivati alla "
                        + "data della chiusura.\n\n"
                        + "Si possono abbinare anche dopo, con la voce Abbina rientro del margine del menu dei movimenti (Altre modifiche).")
                .action(AppDialog.DialogAction.builder("dopo", "Più tardi")
                        .role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("abbina", "Abbina adesso")
                        .role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (r == null || !r.isAction("abbina")) return;
        boolean fatto = false;
        for (String id : rientri) {
            if (GUI_RientroMargine.Mostra(this, id)) fatto = true;
        }
        if (fatto) Principale.TabellaCryptodaAggiornare = true;
    }

    private void MostraAvvisoDerivati() {
        AppDialog.builder(this)
                .windowTitle("Avviso fiscale")
                .bodyTitle("Movimenti su strumenti derivati")
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.INFO)
                .message("Alcuni dei movimenti importati riguardano strumenti derivati: il programma li classifica "
                        + "come tali e ne calcola il risultato a parte dalle plusvalenze delle cripto-attività.")
                .details(avvisoDerivati)
                .action(AppDialog.DialogAction.builder("ok", "Ho capito")
                        .role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
    }

    private void Bottone_CopiaAppuntiActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_CopiaAppuntiActionPerformed
        final String corpo = TextPane_Errori.getText();
        if (corpo == null || corpo.isBlank()) {
            return;
        }
        String tipo = contestoDescrizione.isBlank() ? "(sconosciuto)" : contestoDescrizione;

        AppDialog.DialogResult r = AppDialog.builder(this)
                .windowTitle("Invia segnalazione errori")
                .bodyTitle("Inviare la segnalazione?")
                .showTitleInBody(false)
                .theme()
                .type(AppDialog.DialogType.INFO)
                .message("Verranno inviati all'autore: le righe dei movimenti sconosciuti mostrate qui sopra, "
                        + "il tipo di importazione (<b>" + escapeHtml(tipo) + "</b>), il nome del file, il numero di righe "
                        + "importate e scartate e la versione del programma, del sistema operativo e di Java. "
                        + "Nessun altro dato.")
                .details("Il servizio conserva la segnalazione al massimo 30 giorni, solo per la diagnosi.")
                .action(AppDialog.DialogAction.builder("cancel", "Annulla")
                        .role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("send", "Invia")
                        .role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (r == null || !r.isAction("send")) {
            return;
        }

        SegnalazioniClient.DescrittoreImport d = new SegnalazioniClient.DescrittoreImport(
                contestoDescrizione, contestoFile, cTotali, cAggiunte, cScartate, cSconosciute);

        Download dow = new Download();
        dow.NascondiInterrompi();
        dow.MostraProgressAttesa("Invio segnalazione", "Invio in corso...");
        dow.SetLabel("Invio in corso, attendere...");
        dow.setLocationRelativeTo(this);

        final boolean corpoGrande = corpo.getBytes(StandardCharsets.UTF_8).length > SOGLIA_COMPRESSIONE_BYTE;

        final SegnalazioniClient.Esito[] esito = new SegnalazioniClient.Esito[1];
        dow.EseguiBloccante(() -> {
            try {
                esito[0] = corpoGrande
                        ? SegnalazioniClient.inviaLog(SegnalazioneBundle.gzip(corpo), "errore-import-grande", d)
                        : SegnalazioniClient.inviaErroreImport(corpo, d);
            } catch (RuntimeException ex) {
                LoggerGC.ScriviErrore(ex);
                esito[0] = new SegnalazioniClient.Esito(false, 0, "Errore imprevisto: " + ex.getMessage());
            }
        });

        SegnalazioniClient.Esito e = esito[0];
        if (e != null && e.ok()) {
            Messaggi.SuccessMessage("Inviata", e.messaggio(), this);
            Bottone_CopiaAppunti.setEnabled(false);
        } else {
            Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
            clipboard.setContents(new StringSelection(corpo), null);
            Messaggi.WarningMessage("Invio non riuscito",
                    (e != null ? e.messaggio() : "Nessuna risposta dal servizio.")
                    + " Gli errori sono stati copiati negli appunti: puoi incollarli in una mail all'autore.",
                    this);
        }
    }//GEN-LAST:event_Bottone_CopiaAppuntiActionPerformed

    private static String escapeHtml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton Bottone_CopiaAppunti;
    private javax.swing.JButton Bottone_Ok;
    private javax.swing.JLabel Label_Titolo;
    private javax.swing.JLabel Label_TransImportate;
    private javax.swing.JLabel Label_TransScartate;
    private javax.swing.JLabel Label_TransSconosciute;
    private javax.swing.JLabel Label_TransTotali;
    private javax.swing.JTextPane TextPane_Attenzione;
    private javax.swing.JTextPane TextPane_Errori;
    private javax.swing.JTextField Text_TransImportate;
    private javax.swing.JTextField Text_TransScartate;
    private javax.swing.JTextField Text_TransSconosciute;
    private javax.swing.JTextField Text_TransTotali;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JScrollPane jScrollPane2;
    // End of variables declaration//GEN-END:variables
}
