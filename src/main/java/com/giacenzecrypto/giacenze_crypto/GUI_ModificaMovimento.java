/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/GUIForms/JFrame.java to edit this template
 */

package com.giacenzecrypto.giacenze_crypto;


import com.toedter.calendar.JTextFieldDateEditor;
import static com.giacenzecrypto.giacenze_crypto.Principale.MappaCryptoWallet;
import java.awt.Color;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.ImageIcon;
import javax.swing.JComboBox;
import static com.giacenzecrypto.giacenze_crypto.Principale.Mappa_Wallets_e_Dettagli;
import java.awt.Component;

/**
 *
 * @author luca.passelli
 */
public class GUI_ModificaMovimento extends javax.swing.JDialog {
private static final long serialVersionUID = 9L;
    /**
     * Creates new form MovimentoManuale_GUI
     */
    //Map<String, List<String>> Wallets_e_Dettagli = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    String IDNuovo="";
    transient List<String> Lista_Cryptovalute = new ArrayList<>();
    transient List<String> Lista_NFT = new ArrayList<>();
    transient List<String> Lista_FIAT = new ArrayList<>();
    /** I token dei contratti derivati (tipologia {@link Derivati#TIPOLOGIA}): sono nel menu a parte, non fra le cripto-attività. */
    transient List<String> Lista_Derivati = new ArrayList<>();
    boolean ModificaMovimento=false;

    /**
     * Il movimento aperto si può cambiare solo in prezzo e note: è generato dal programma ({@code AU}) oppure
     * fa parte di un gruppo classificato ({@code [20]} non vuoto). Vedi {@link #SoloPrezzoENote(String[])}.
     */
    boolean SoloPrezzoENote=false;

    /** Suggerimento sui campi bloccati in modalità {@link #SoloPrezzoENote}. */
    static final String SUGGERIMENTO_SOLO_PREZZO = "<html>Movimento generato dal programma o collegato ad altri movimenti:<br>"
            + "si possono cambiare solo prezzo e note.<br>"
            + "Per modificare il resto annulla prima la classificazione (Modifica movimento dalla tabella).</html>";

    /**
     * Un movimento generato dalla classificazione ({@code [22] = "AU"}) o che fa parte di un gruppo classificato
     * ({@code [20]} non vuoto) si modifica solo in prezzo e note. Quantità, monete, wallet e data sono legati agli
     * altri movimenti del gruppo: cambiarli qui, senza sciogliere il gruppo, lascia gruppi incoerenti (una gamba
     * speculare con una quantità diversa dal movimento da cui è nata, la commissione di un trasferimento calcolata
     * su un prelievo che non c'è più). La strada normale non passa di qui: {@code Funzione_ModificaMovimento}
     * annulla prima la classificazione, e il dialogo si apre con {@code [20]} vuoto. Ci passano i generati, che non
     * si sciolgono da soli, e la modifica proposta dalla tabella del quadro RW, pensata per il prezzo.
     */
    static boolean SoloPrezzoENote(String[] riga) {
        if (riga == null) return false;
        boolean Automatico = riga.length > 22 && riga[22] != null && riga[22].equalsIgnoreCase("AU");
        boolean Collegato = riga.length > 20 && riga[20] != null && !riga[20].isBlank();
        return Automatico || Collegato;
    }

    /**
     * La modifica in modalità {@link #SoloPrezzoENote}: scrive sul movimento soltanto valore, note e informazioni
     * sul prezzo, nient'altro, e la accoda allo storico come le altre modifiche sul posto.
     * @param riga il movimento in mappa (modificato sul posto)
     * @param Valore valore della transazione già normalizzato a due decimali
     * @param Note note già normalizzate
     * @param Valorizzato {@code true} se il movimento risulta valorizzato (campo 32 a "SI")
     * @param Riga40 informazioni sul prezzo (campo 40)
     */
    static void ScriviSoloPrezzoENote(String[] riga, String Valore, String Note, boolean Valorizzato, String Riga40) {
        String Lignaggio = MovimentiStorico.AssicuraLignaggio(riga);
        MovimentiStorico.AccodaModifica(Lignaggio, riga[0], riga[0], Importazioni.SerializzaRiga(riga),
                MovimentiStorico.OP_IN_PLACE);
        riga[15] = Valore;
        riga[21] = Note;
        if (Valorizzato) riga[32] = "SI";
        riga[40] = Riga40;
    }
    String MovimentoRiportato[]=new String[Importazioni.ColonneTabella];
    String MonetaE="";
    String MonetaU="";
    String MonetaETipo="";
    String MonetaUTipo="";
    String MonetaUAddress="";
    String MonetaEQta="";
    String MonetaEAddress="";
    String MonetaUQta="";
    String ValoreTransazione="";
    String Wallet="";
    String WalletDettaglio="";
   // String TipoMovimentoAM="M";//M se è un movimento inserito a mano, A se deriva da importazioni
   // String IDOriginale="";
    
    long DataLong=0;
    
    public GUI_ModificaMovimento() {
        setModalityType(ModalityType.APPLICATION_MODAL);
        initComponents();
        Bottone_Ok.setIcon(Icone.Salva);
        Bottone_Annulla.setIcon(Icone.Annulla);
        Bottone_ModificaPrezzo.setIcon(Icone.Euro);
        jButton1.setIcon(Icone.Unlock);
        Bottone_ImportaTransazione.setIcon(Icone.Catena);
        ((JTextFieldDateEditor)Data_Datachooser.getDateEditor()).setBackground(SfondoCampo());
        
        //questo serve affinchè succeda qualcosa quando scrivo nei combobox
         MonetaUscita_ComboBox.getEditor().getEditorComponent().addKeyListener(new KeyAdapter() {
            @Override
            public void keyReleased(KeyEvent e) {
                FiltraItemsComboBoxMonete(MonetaUscita_ComboBox,MonetaUscita_ComboBox.getEditor().getItem().toString(),MonetaUscitaTipo_ComboBox,true);
            }
        });
         MonetaEntrata_ComboBox.getEditor().getEditorComponent().addKeyListener(new KeyAdapter() {
            @Override
            public void keyReleased(KeyEvent e) {
                FiltraItemsComboBoxMonete(MonetaEntrata_ComboBox,MonetaEntrata_ComboBox.getEditor().getItem().toString(),MonetaEntrataTipo_ComboBox,true);
            }
        });
                 
        this.setTitle("Nuovo movimento");
        ImageIcon icon = new ImageIcon(VarStatiche.getPathRisorse()+"logo.png");
        this.setIconImage(icon.getImage());
        //adesso recupero i vari wallet dalla lista e li metto nella combobox
        CreaMappeXComboBox();
        CompilaComboBoxWallet();
        //Compilo la mappa delle FIAT
        //Compilo la mappa delle Crypto
        //Compilo la mappa degli NFT

        //La disposizione a schede: gli stessi componenti di initComponents(), messi in un altro ordine (vedi CostruisciMaschera)
        CostruisciMaschera();

        //ora lancio EvidenziaProblemi che mi colora di giallo le parti da compilare
        EvidenziaProblemi();
    }

    /** Un movimento nuovo su questo wallet: è solo una proposta, si cambia dalla tendina. */
    void ProponiWallet(String wallet) {
        Wallet_ComboBox.setSelectedItem(wallet);
        EvidenziaProblemi();
    }

    // ═══════════════════════════════════════════════════════════════════════════════════════════
    // LA DISPOSIZIONE A SCHEDE
    //
    // Il .form e initComponents() creano i componenti con i loro gestori, e restano com'erano: quello che qui cambia è dove stanno.
    // CostruisciMaschera() li toglie dal pannello generato (un GroupLayout) e li mette in schede costruite a codice. Chi apre il
    // form in NetBeans vede quindi la disposizione vecchia: per spostare un campo si lavora qui, non nel designer.
    // ═══════════════════════════════════════════════════════════════════════════════════════════

    /** I tipi di operazione: nome, icona, tipo della moneta in uscita, tipo di quella in entrata. {@code *} = tiene la scelta attuale, {@code null} = non tocca. */
    private static final String[][] TIPI_OPERAZIONE = {
        {"Acquisto", "Prezzo", "FIAT", "Crypto"},
        {"Vendita", "Upload", "Crypto", "FIAT"},
        {"Scambio", "FrecceContrapposte", "Crypto", "Crypto"},
        {"Deposito", "FrecciaSotto", "-----", "*"},
        {"Prelievo", "FrecciaSu", "*", "-----"},
        {"Altro", "Modifica", null, null}};
    /** La larghezza del pannello delle avanzate, a destra. */
    private static final int LARGHEZZA_AVANZATE = 330;
    /** La larghezza con cui si apre: basta a un movimento normale, un wallet con l'indirizzo o un token dal nome lungo la fanno crescere. */
    private static final int LARGHEZZA_APERTURA = 940;

    /** Le dimensioni della maschera che l'utente ha scelto, senza la parte avanzata (opzioni della sessione, come la finestra principale). */
    private static final String OPZIONE_LARGHEZZA = "Maschera_Movimento_Larghezza";
    private static final String OPZIONE_ALTEZZA = "Maschera_Movimento_Altezza";
    /** L'ultima dimensione data dal codice: se la finestra ne ha un'altra, l'ha cambiata l'utente. */
    private java.awt.Dimension dimensioneImpostata = new java.awt.Dimension();
    /** La stessa misura senza i bordi della finestra (vedi {@link #RidimensionataDallUtente()}). */
    private java.awt.Dimension internaImpostata = new java.awt.Dimension();
    /** C'è una dimensione salvata, o l'utente ha già ridimensionato la finestra: il codice non la cambia più da solo. */
    private boolean dimensioneScelta = false;
    /** Di quanto l'apertura delle avanzate ha allargato la finestra: meno di {@link #LARGHEZZA_AVANZATE} se lo schermo non bastava, zero se sono chiuse. */
    private int allargataDi = 0;
    private javax.swing.JScrollPane Scorrimento;
    private static final int OP_DEPOSITO = 3;
    private static final int OP_PRELIEVO = 4;
    private static final int OP_ALTRO = 5;

    private javax.swing.JToggleButton[] Tipo_Bottoni;
    private final javax.swing.ButtonGroup Tipo_Gruppo = new javax.swing.ButtonGroup();
    private javax.swing.JPanel Uscita_Scheda;
    private javax.swing.JPanel Entrata_Scheda;
    private javax.swing.JPanel Freccia_Pannello;
    private javax.swing.JPanel Avanzate_Pannello;
    private javax.swing.JButton Avanzate_Bottone;
    private javax.swing.JLabel Prezzo_Riepilogo;
    private javax.swing.JLabel Riepilogo_Label;
    private javax.swing.JButton Bottone_SalvaENuovo;
    private GUI_CommissioniManuali Commissioni_Pannello;
    private javax.swing.JPanel Commissioni_Scheda;
    private javax.swing.JLabel Commissioni_Esistenti;
    /** Le commissioni da scrivere dopo il movimento: le decide {@link #RisolviCommissioni()} subito prima di salvare. */
    private transient List<Principale_CommissioniManuali.Voce> CommissioniDaScrivere = List.of();
    private boolean SalvaENuovo = false;
    /** Le quantità messe dal programma aprendo un movimento: non le ha scritte l'utente, quindi non si chiedono. */
    private final java.util.Set<String> QtaDiPartenza = new java.util.HashSet<>();
    /**
     * In uscita e in entrata, la parte intera con il punto se l'utente ha scritto la virgola: la maschera la cambia in punto mentre si scrive, ma quel numero non ha
     * nessun dubbio. {@code null} se non l'ha scritta.
     */
    private final String[] ConVirgola = new String[2];

    /** Rimette in schede i componenti già creati da {@code initComponents()}. Va chiamato dopo averli riempiti, prima di {@link #EvidenziaProblemi()}. */
    private void CostruisciMaschera() {
        // ── Tipo di operazione ──────────────────────────────────────────────────────────────
        Tipo_Bottoni = new javax.swing.JToggleButton[TIPI_OPERAZIONE.length];
        javax.swing.JPanel tipi = new javax.swing.JPanel(new java.awt.GridLayout(1, TIPI_OPERAZIONE.length, 4, 0));
        tipi.setOpaque(false);
        for (int i = 0; i < TIPI_OPERAZIONE.length; i++) {
            final int indice = i;
            javax.swing.JToggleButton b = new javax.swing.JToggleButton(TIPI_OPERAZIONE[i][0]);
            Icone.Imposta(b, TIPI_OPERAZIONE[i][1]);
            b.addActionListener(e -> ApplicaTipoOperazione(indice));
            Tipo_Gruppo.add(b);
            Tipo_Bottoni[i] = b;
            tipi.add(b);
        }

        // ── Data, ora e wallet ──────────────────────────────────────────────────────────────
        javax.swing.JPanel dataWallet = MascheraUI.Riga(10, new javax.swing.JComponent[]{
            MascheraUI.Larghezza(MascheraUI.Campo("Data", Data_Datachooser), 150),
            MascheraUI.Larghezza(MascheraUI.Campo("Ora", Ora_ComboBox), 66),
            MascheraUI.Larghezza(MascheraUI.Campo("Minuti", Minuto_ComboBox), 66),
            MascheraUI.Larghezza(MascheraUI.Campo("Secondi", Secondo_ComboBox), 66),
            //Il wallet può essere un indirizzo intero: quando lo spazio non basta ne prende il doppio dei dettagli
            MascheraUI.CampoElenco("Exchange / Wallet", Wallet_ComboBox, 160, 420),
            MascheraUI.CampoElenco("Dettagli wallet", WalletDettaglio_ComboBox, 110, 260)}, new double[]{0, 0, 0, 0, 2, 1});
        //Il campo si è appena segnato la larghezza della nuova voce: la finestra la segue subito dopo
        for (JComboBox<String> c : List.of(Wallet_ComboBox, WalletDettaglio_ComboBox)) {
            c.addItemListener(e -> javax.swing.SwingUtilities.invokeLater(this::AdattaDimensioni));
        }

        // ── Esce e entra ────────────────────────────────────────────────────────────────────
        Uscita_Scheda = MascheraUI.Scheda("Esce", MascheraUI.Colonna(8,
                MascheraUI.Riga(8, new javax.swing.JComponent[]{
                    MascheraUI.Larghezza(MascheraUI.Campo("Tipo", MonetaUscitaTipo_ComboBox), 110),
                    MascheraUI.CampoElenco("Moneta", MonetaUscita_ComboBox, 120, 300)}, new double[]{0, 1}),
                MascheraUI.Campo("Quantità", MonetaUscitaQuantita_TextField)), null);
        Entrata_Scheda = MascheraUI.Scheda("Entra", MascheraUI.Colonna(8,
                MascheraUI.Riga(8, new javax.swing.JComponent[]{
                    MascheraUI.Larghezza(MascheraUI.Campo("Tipo", MonetaEntrataTipo_ComboBox), 110),
                    MascheraUI.CampoElenco("Moneta", MonetaEntrata_ComboBox, 120, 300)}, new double[]{0, 1}),
                MascheraUI.Campo("Quantità", MonetaEntrataQuantita_TextField)), null);
        Freccia_Pannello = new javax.swing.JPanel(new java.awt.GridBagLayout());
        Freccia_Pannello.setOpaque(false);
        Freccia_Pannello.add(new javax.swing.JLabel(Icone.Adatta(new com.formdev.flatlaf.extras.FlatSVGIcon("Images/FrecciaDestra.svg", 24, 24))));
        javax.swing.JPanel lati = MascheraUI.Riga(8, new javax.swing.JComponent[]{Uscita_Scheda, Freccia_Pannello, Entrata_Scheda},
                new double[]{1, 0, 1});
        //Le due schede devono avere la stessa altezza anche quando una è più bassa
        lati.setAlignmentX(0f);
        for (java.awt.Component c : lati.getComponents()) {
            java.awt.GridBagConstraints g = ((java.awt.GridBagLayout) lati.getLayout()).getConstraints(c);
            g.fill = java.awt.GridBagConstraints.BOTH;
            g.anchor = java.awt.GridBagConstraints.CENTER;
            ((java.awt.GridBagLayout) lati.getLayout()).setConstraints(c, g);
        }

        // ── Valore e prezzo ─────────────────────────────────────────────────────────────────
        for (javax.swing.JButton b : new javax.swing.JButton[]{Bottone_ModificaPrezzo, Bottone_PrezzoAutomatico, Bottone_PrezzoManuale}) {
            b.setMinimumSize(null);
            b.setPreferredSize(null);
            b.setMaximumSize(null);
        }
        javax.swing.JPanel azioniPrezzo = new javax.swing.JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 6, 0));
        azioniPrezzo.setOpaque(false);
        azioniPrezzo.add(Bottone_ModificaPrezzo);
        azioniPrezzo.add(Bottone_PrezzoAutomatico);
        azioniPrezzo.add(Bottone_PrezzoManuale);
        Prezzo_Riepilogo = new javax.swing.JLabel();
        javax.swing.JPanel prezzo = MascheraUI.Riga(14, new javax.swing.JComponent[]{
            MascheraUI.Larghezza(MascheraUI.Campo("Valore in euro", ValoreTransazione_TextField), 170), Prezzo_Riepilogo},
                new double[]{0, 1});
        Prezzo_Riepilogo.setForeground(MascheraUI.ColoreSecondario());
        for (javax.swing.JTextField t : new javax.swing.JTextField[]{P_TextFonte, P_TextMoneta, P_TextPU, P_TextTimeFonte}) {
            t.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
                @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { AggiornaRiepilogoPrezzo(); }
                @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { AggiornaRiepilogoPrezzo(); }
                @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { AggiornaRiepilogoPrezzo(); }
            });
        }
        AggiornaRiepilogoPrezzo();

        // ── Commissioni ─────────────────────────────────────────────────────────────────────
        Commissioni_Pannello = new GUI_CommissioniManuali(this::MoneteDelTipo, this::CommissionePredefinita, this::PrezzoCommissione, () -> {
            EvidenziaProblemi();
            AdattaDimensioni();
        });
        javax.swing.JPanel azioniCommissioni = new javax.swing.JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 6, 0));
        azioniCommissioni.setOpaque(false);
        azioniCommissioni.add(Commissioni_Pannello.BottoneCalcola());
        azioniCommissioni.add(Commissioni_Pannello.BottoneAggiungi());

        Commissioni_Esistenti = new javax.swing.JLabel();
        Commissioni_Esistenti.setVisible(false);
        Commissioni_Scheda = MascheraUI.Scheda("Commissioni", MascheraUI.Colonna(8, Commissioni_Esistenti, Commissioni_Pannello),
                azioniCommissioni);

        // ── Note e dati avanzati ────────────────────────────────────────────────────────────
        Note_TextArea.setLineWrap(true);
        Note_TextArea.setWrapStyleWord(true);
        Note_ScrollPane.setPreferredSize(new java.awt.Dimension(100, 62));
        Avanzate_Bottone = new javax.swing.JButton("Avanzate");
        Avanzate_Bottone.setToolTipText("ID, indirizzi dei token e dettagli del prezzo");
        Avanzate_Bottone.addActionListener(e -> ApriAvanzate(!Avanzate_Pannello.isVisible()));
        //Le avanzate stanno a destra e non sotto: aprirle allarga la finestra invece di allungarla
        javax.swing.JLabel titoloAvanzate = new javax.swing.JLabel("AVANZATE");
        titoloAvanzate.setFont(titoloAvanzate.getFont().deriveFont(java.awt.Font.BOLD, Math.max(10f, titoloAvanzate.getFont().getSize2D() - 1.5f)));
        titoloAvanzate.setForeground(MascheraUI.ColoreSecondario());
        javax.swing.JLabel titoloPrezzo = new javax.swing.JLabel("DETTAGLI DEL PREZZO");
        titoloPrezzo.setFont(titoloAvanzate.getFont());
        titoloPrezzo.setForeground(MascheraUI.ColoreSecondario());
        javax.swing.JPanel avanzateContenuto = MascheraUI.Colonna(10,
                titoloAvanzate,
                MascheraUI.Campo("ID transazione", ID_TextField),
                MascheraUI.Campo("Indirizzo del token in uscita", MonetaUscitaAddress_TextField),
                MascheraUI.Campo("Indirizzo del token in entrata", MonetaEntrataAddress_TextField),
                titoloPrezzo,
                MascheraUI.Campo("Fonte del prezzo", P_TextFonte),
                MascheraUI.Campo("Moneta di riferimento", P_TextMoneta),
                MascheraUI.Campo("Prezzo unitario", P_TextPU),
                MascheraUI.Campo("Istante della fonte", P_TextTimeFonte));
        avanzateContenuto.setBorder(javax.swing.BorderFactory.createEmptyBorder(14, 16, 14, 16));
        Avanzate_Pannello = new javax.swing.JPanel(new java.awt.BorderLayout());
        Avanzate_Pannello.setBorder(javax.swing.BorderFactory.createMatteBorder(0, 1, 0, 0, MascheraUI.ColoreBordo()));
        Avanzate_Pannello.add(avanzateContenuto, java.awt.BorderLayout.NORTH);
        MascheraUI.Larghezza(Avanzate_Pannello, LARGHEZZA_AVANZATE);
        Avanzate_Pannello.setVisible(false);
        ApriAvanzate(false);

        // ── Riepilogo di ciò che verrà scritto, o di ciò che manca ──────────────────────────
        Riepilogo_Label = new javax.swing.JLabel(" ");
        Riepilogo_Label.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                javax.swing.BorderFactory.createLineBorder(MascheraUI.ColoreBordo()),
                javax.swing.BorderFactory.createEmptyBorder(7, 10, 7, 10)));

        // ── Il corpo, che scorre se la finestra è più bassa dello schermo ───────────────────
        javax.swing.JPanel corpo = MascheraUI.Colonna(12,
                MascheraUI.Colonna(4, MascheraUI.EtichettaPiccola("Tipo di operazione"), tipi),
                dataWallet,
                lati,
                MascheraUI.Scheda("Valore e prezzo", prezzo, azioniPrezzo),
                Commissioni_Scheda,
                MascheraUI.Campo("Note", Note_ScrollPane),
                Riepilogo_Label);
        corpo.setBorder(javax.swing.BorderFactory.createEmptyBorder(14, 18, 10, 18));
        //In alto, a un'altezza sua: se la finestra è più alta del contenuto lo spazio avanza in fondo e non fra le schede
        //In larghezza segue la finestra: se è più stretta del contenuto (schermo piccolo, misura scelta dall'utente, barra verticale) si
        //stringono i campi e non compare la barra orizzontale. Sotto la larghezza minima del contenuto, invece, si scorre
        javax.swing.JPanel ancorato = new SchedaUI.Colonna() {
            @Override
            public boolean getScrollableTracksViewportWidth() {
                return getParent() == null || getParent().getWidth() >= getMinimumSize().width;
            }
        };
        ancorato.setOpaque(true);
        ancorato.add(corpo, java.awt.BorderLayout.NORTH);
        Scorrimento = new javax.swing.JScrollPane(ancorato);
        Scorrimento.setBorder(null);

        // ── I pulsanti, sempre visibili in fondo ────────────────────────────────────────────
        Bottone_Ok.setText("Salva");
        Bottone_SalvaENuovo = new javax.swing.JButton("Salva e nuovo");
        Icone.Imposta(Bottone_SalvaENuovo, "Nuovo");
        Bottone_SalvaENuovo.setToolTipText("Salva il movimento e ne prepara un altro con gli stessi data e wallet");
        Bottone_SalvaENuovo.addActionListener(e -> {
            SalvaENuovo = true;
            try {
                Bottone_OkActionPerformed(e);
            } finally {
                SalvaENuovo = false;
            }
        });
        jButton1.setVisible(false);
        javax.swing.JPanel sinistra = new javax.swing.JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 8, 0));
        sinistra.setOpaque(false);
        sinistra.add(Bottone_ImportaTransazione);
        sinistra.add(Avanzate_Bottone);
        sinistra.add(jButton1);
        javax.swing.JPanel destra = new javax.swing.JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 8, 0));
        destra.setOpaque(false);
        destra.add(Bottone_SalvaENuovo);
        destra.add(Bottone_Ok);
        destra.add(Bottone_Annulla);
        javax.swing.JPanel piede = new javax.swing.JPanel(new java.awt.BorderLayout());
        piede.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                javax.swing.BorderFactory.createMatteBorder(1, 0, 0, 0, MascheraUI.ColoreBordo()),
                javax.swing.BorderFactory.createEmptyBorder(10, 18, 10, 18)));
        piede.add(sinistra, java.awt.BorderLayout.WEST);
        piede.add(destra, java.awt.BorderLayout.EAST);

        // Ctrl+Invio salva, come il pulsante
        getRootPane().registerKeyboardAction(e -> {
            if (Bottone_Ok.isEnabled()) Bottone_Ok.doClick();
        }, javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, java.awt.event.InputEvent.CTRL_DOWN_MASK),
                javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);

        TogliColoriFissi(corpo);

        //Il pannello generato (un GroupLayout) va svuotato prima di cambiare gestore: i suoi vincoli non reggono altri componenti
        getContentPane().removeAll();
        getContentPane().setLayout(new java.awt.BorderLayout());
        getContentPane().add(Scorrimento, java.awt.BorderLayout.CENTER);
        getContentPane().add(Avanzate_Pannello, java.awt.BorderLayout.EAST);
        getContentPane().add(piede, java.awt.BorderLayout.SOUTH);
        setMinimumSize(new java.awt.Dimension(720, 420));
        pack();
        //Mai più grande dello schermo: i pulsanti in fondo devono restare raggiungibili, il resto scorre
        java.awt.Rectangle schermo = AreaUtile();
        ImpostaDimensioni(Math.min(Math.max(getWidth(), LARGHEZZA_APERTURA), schermo.width), Math.min(getHeight(), schermo.height));
        RipristinaDimensioniSalvate();
        AdattaDimensioni();
        //Quando i contenuti crescono (un tipo di operazione scelto, una commissione, un messaggio in più) la finestra li segue,
        //se l'utente non ha scelto una dimensione sua
        corpo.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                javax.swing.SwingUtilities.invokeLater(() -> AdattaDimensioni());
            }
        });
    }

    /**
     * Il .form dà ai campi un testo grigio scuro (51,51,51), pensato per lo sfondo bianco che avevano: sul fondo del tema Scuro
     * non si leggerebbe. Lo si toglie, così il colore lo decide il tema.
     */
    private static void TogliColoriFissi(java.awt.Container c) {
        for (java.awt.Component f : c.getComponents()) {
            if ((f instanceof JComboBox || f instanceof javax.swing.text.JTextComponent)
                    && new Color(51, 51, 51).equals(f.getForeground())) f.setForeground(null);
            if (f instanceof java.awt.Container) TogliColoriFissi((java.awt.Container) f);
        }
    }

    /**
     * Lo sfondo di un campo da compilare. Nel tema Scuro dev'essere scuro: uno sfondo chiaro scritto dal codice fa credere a
     * {@code Icone.AdattaIconeAlTema} che il campo sia rimasto chiaro, e quella mette al testo un grigio scuro che poi non si
     * legge più quando lo sfondo torna normale.
     */
    private static Color ColoreProblema() {
        return com.formdev.flatlaf.FlatLaf.isLafDark() ? new Color(110, 42, 42) : Color.getHSBColor(20, 20, 20);
    }

    /** Lo sfondo di un campo senza problemi: quello del tema (il bianco fisso stonava nel tema Scuro). */
    private static Color SfondoCampo() {
        Color c = javax.swing.UIManager.getColor("TextField.background");
        return c != null ? c : Color.WHITE;
    }

    /** L'area dello schermo su cui sta la finestra, senza barre e pannelli di sistema. */
    private java.awt.Rectangle AreaUtile() {
        java.awt.GraphicsConfiguration gc = getGraphicsConfiguration();
        //Prima di aprirsi la finestra risulta sempre sullo schermo principale: conta quello dove è stata messa
        if (!isShowing()) {
            java.awt.Point centro = new java.awt.Point(getX() + getWidth() / 2, getY() + getHeight() / 2);
            for (java.awt.GraphicsDevice d : java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices()) {
                if (d.getDefaultConfiguration().getBounds().contains(centro)) gc = d.getDefaultConfiguration();
            }
        }
        if (gc == null) gc = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration();
        java.awt.Rectangle b = gc.getBounds();
        java.awt.Insets i = java.awt.Toolkit.getDefaultToolkit().getScreenInsets(gc);
        return new java.awt.Rectangle(b.x + i.left, b.y + i.top, b.width - i.left - i.right, b.height - i.top - i.bottom);
    }

    /** Dà una dimensione alla finestra e se la ricorda, per distinguerla poi da una scelta dell'utente. */
    private void ImpostaDimensioni(int larghezza, int altezza) {
        if (dimensioneImpostata.width > 0 && RidimensionataDallUtente()) dimensioneScelta = true;
        setSize(larghezza, altezza);
        dimensioneImpostata = getSize();
        internaImpostata = DimensioneInterna();
    }

    /** La finestra senza i suoi bordi. */
    private java.awt.Dimension DimensioneInterna() {
        java.awt.Insets i = getInsets();
        return new java.awt.Dimension(getWidth() - i.left - i.right, getHeight() - i.top - i.bottom);
    }

    /**
     * L'utente ha cambiato la dimensione data dal codice (qualche pixel di tolleranza per il gestore delle finestre). Devono essere cambiate sia
     * la misura esterna sia quella interna: appena la finestra si apre lo spessore dei bordi, che Java aveva solo stimato, viene corretto, e una
     * delle due cambia senza che nessuno l'abbia toccata.
     */
    private boolean RidimensionataDallUtente() {
        if (dimensioneScelta || dimensioneImpostata.width == 0) return dimensioneScelta;
        java.awt.Dimension interna = DimensioneInterna();
        return (Math.abs(getWidth() - dimensioneImpostata.width) > 3 && Math.abs(interna.width - internaImpostata.width) > 3)
                || (Math.abs(getHeight() - dimensioneImpostata.height) > 3 && Math.abs(interna.height - internaImpostata.height) > 3);
    }

    /** Se l'utente aveva ridimensionato la maschera in una sessione precedente, riparte da quella misura (mai oltre lo schermo). */
    private void RipristinaDimensioniSalvate() {
        try {
            String l = DatabaseH2.Opzioni_Leggi(OPZIONE_LARGHEZZA);
            String a = DatabaseH2.Opzioni_Leggi(OPZIONE_ALTEZZA);
            if (l == null || a == null) return;
            java.awt.Rectangle schermo = AreaUtile();
            int larghezza = Math.max(getMinimumSize().width, Math.min(Integer.parseInt(l.trim()), schermo.width));
            int altezza = Math.max(getMinimumSize().height, Math.min(Integer.parseInt(a.trim()), schermo.height));
            ImpostaDimensioni(larghezza, altezza);
            dimensioneScelta = true;
        } catch (RuntimeException ex) {
            //Nessun database aperto (prove) o valore non numerico: si resta con la misura data dai contenuti
        }
    }

    /** Alla chiusura, se l'utente ha ridimensionato la finestra, ne ricorda la misura per la prossima volta. */
    private void SalvaDimensioni() {
        if (!isShowing() || !RidimensionataDallUtente()) return;
        try {
            int larghezza = getWidth() - allargataDi;
            DatabaseH2.Opzioni_Scrivi(OPZIONE_LARGHEZZA, String.valueOf(larghezza));
            DatabaseH2.Opzioni_Scrivi(OPZIONE_ALTEZZA, String.valueOf(getHeight()));
        } catch (RuntimeException ex) {
            //Nessun database aperto (prove): niente da ricordare
        }
    }

    /**
     * Prima di aprirsi rientra nello schermo dove è stata messa, che può essere più piccolo del principale: la posizione la dà chi la apre
     * (a volte quella di un'altra finestra), quando la larghezza non è ancora nota.
     */
    @Override
    public void setVisible(boolean visibile) {
        if (visibile && !isShowing()) {
            java.awt.Rectangle schermo = AreaUtile();
            if (getWidth() > schermo.width || getHeight() > schermo.height) {
                ImpostaDimensioni(Math.min(getWidth(), schermo.width), Math.min(getHeight(), schermo.height));
            }
            RientraNelloSchermo();
        }
        super.setVisible(visibile);
    }

    @Override
    public void dispose() {
        SalvaDimensioni();
        super.dispose();
    }

    /** Riporta la finestra dentro lo schermo, se un ingrandimento l'ha fatta uscire in basso o a destra. */
    private void RientraNelloSchermo() {
        java.awt.Rectangle s = AreaUtile();
        int x = Math.max(s.x, Math.min(getX(), s.x + s.width - getWidth()));
        int y = Math.max(s.y, Math.min(getY(), s.y + s.height - getHeight()));
        if (x != getX() || y != getY()) setLocation(x, y);
    }

    /**
     * Porta la finestra alla misura che serve ai contenuti, ma mai oltre lo schermo e mai più piccola di com'è. Va chiamato anche dopo aver
     * riempito i campi da un movimento: la misura di apertura è quella della maschera vuota. Non fa niente se la misura l'ha scelta
     * l'utente (ridimensionando la finestra ora o in una sessione precedente).
     */
    private void AdattaDimensioni() {
        if (RidimensionataDallUtente()) return;
        java.awt.Rectangle schermo = AreaUtile();
        java.awt.Dimension serve = getPreferredSize();
        //Se l'altezza non basta compare la barra verticale, che si prende un pezzo della larghezza
        int barra = serve.height > schermo.height ? Scorrimento.getVerticalScrollBar().getPreferredSize().width : 0;
        int larghezza = Math.max(getWidth(), Math.min(serve.width + barra, schermo.width));
        int altezza = Math.max(getHeight(), Math.min(serve.height, schermo.height));
        if (larghezza > getWidth() || altezza > getHeight()) {
            ImpostaDimensioni(larghezza, altezza);
            if (isShowing()) RientraNelloSchermo();
        }
    }

    /**
     * L'anteprima del prezzo di una commissione, alla data e ora del movimento. Come il prezzo automatico del movimento: con la
     * finestra di attesa, e nella rete del movimento se si sta modificando (per un token con indirizzo).
     * @return il prezzo, {@code null} se non c'è o se manca la data (in quel caso lo dice qui)
     */
    private Prezzi.InfoPrezzo PrezzoCommissione(String tipo, String moneta, String quantita) {
        if (Data_Datachooser.getDate() == null) {
            Messaggi.WarningMessage("Manca la data", "Scegli la data del movimento: il prezzo si cerca a quell'istante.", this);
            return null;
        }
        //La data si legge qui e non da DataLong: quello lo aggiorna EvidenziaProblemi, che potrebbe non aver ancora visto l'ultima modifica
        final long istante = FunzioniDate.ConvertiDatainLongSecondo(new SimpleDateFormat("yyyy-MM-dd").format(Data_Datachooser.getDate())
                + " " + Ora_ComboBox.getSelectedItem() + ":" + Minuto_ComboBox.getSelectedItem() + ":" + Secondo_ComboBox.getSelectedItem());
        Moneta m = new Moneta();
        m.Moneta = moneta;
        m.MonetaAddress = AddressCommissione(tipo, moneta);
        m.Qta = "-" + quantita;
        m.Tipo = tipo;
        final String rete = ModificaMovimento ? Funzioni.TrovaReteDaID(MovimentoRiportato[0]) : null;
        final Prezzi.InfoPrezzo[] risultato = new Prezzi.InfoPrezzo[1];
        Download progress = new Download();
        progress.MostraProgressAttesa("Scaricamento Prezzi", "Attendi scaricamento dei prezzi...");
        progress.setLocationRelativeTo(this);
        progress.EseguiBloccante(() -> risultato[0] = Prezzi.DammiPrezzoInfoTransazione(m, null, istante, rete, ""),
                "il calcolo del prezzo della commissione", this);
        return risultato[0];
    }

    /**
     * L'indirizzo con cui nasce una commissione: quello della gamba del movimento nella stessa moneta e dello stesso tipo (prima
     * l'uscita, poi l'entrata), vuoto se la moneta non è nel movimento. Le monete native di una rete importata hanno per indirizzo il
     * simbolo ({@code BNB} su BSC), i token il contratto: con l'indirizzo vuoto la commissione si prezzerebbe per simbolo e finirebbe in
     * Giacenze a data su una riga diversa da quella della moneta.
     */
    private String AddressCommissione(String tipo, String moneta) {
        if (moneta == null || moneta.isBlank()) return "";
        Object[][] lati = {
            {MonetaUscitaTipo_ComboBox.getSelectedItem(), MonetaUscita_ComboBox.getSelectedItem(), MonetaUscitaAddress_TextField.getText()},
            {MonetaEntrataTipo_ComboBox.getSelectedItem(), MonetaEntrata_ComboBox.getSelectedItem(), MonetaEntrataAddress_TextField.getText()}};
        for (Object[] l : lati) {
            if (l[0] == null || l[1] == null || l[2] == null) continue;
            if (l[1].toString().trim().equals(moneta.trim()) && l[0].toString().trim().equalsIgnoreCase(tipo == null ? "" : tipo.trim())) {
                return l[2].toString().trim();
            }
        }
        return "";
    }

    /** Le monete di un tipo ({@code Crypto} o {@code FIAT}) già nell'archivio, per le commissioni. */
    private List<String> MoneteDelTipo(String tipo) {
        return "FIAT".equalsIgnoreCase(tipo) ? Lista_FIAT : Lista_Cryptovalute;
    }

    /** Tipo e moneta con cui nasce una riga di commissione: quelli della moneta in uscita, se ce n'è una. */
    private String[] CommissionePredefinita() {
        Object tipo = MonetaUscitaTipo_ComboBox.getSelectedItem();
        Object moneta = MonetaUscita_ComboBox.getSelectedItem();
        if (tipo == null || moneta == null || moneta.toString().isBlank()) return null;
        if (!tipo.toString().equalsIgnoreCase("Crypto") && !tipo.toString().equalsIgnoreCase("FIAT")) return null;
        return new String[]{tipo.toString(), moneta.toString().trim()};
    }

    /** Apre o chiude la parte avanzata (ID, indirizzi dei token, dettagli del prezzo). */
    private void ApriAvanzate(boolean aperta) {
        boolean eraAperta = Avanzate_Pannello.isVisible();
        Avanzate_Pannello.setVisible(aperta);
        Avanzate_Bottone.setIcon(Icone.Adatta(new com.formdev.flatlaf.extras.FlatSVGIcon(
                aperta ? "Images/FrecciaSinistra.svg" : "Images/FrecciaDestra.svg", 20, 20)));
        //Il pannello sta a destra: la finestra si allarga di quanto occupa, e si restringe quando si chiude
        if (aperta != eraAperta) {
            java.awt.Rectangle schermo = AreaUtile();
            int attuale = getWidth();
            int nuova = Math.max(getMinimumSize().width,
                    aperta ? Math.min(attuale + LARGHEZZA_AVANZATE, schermo.width) : attuale - allargataDi);
            allargataDi = aperta ? nuova - attuale : 0;
            ImpostaDimensioni(nuova, getHeight());
            AdattaDimensioni();
            if (isShowing()) RientraNelloSchermo();
            revalidate();
        }
    }

    /** Apre la parte avanzata se contiene qualcosa che l'utente deve poter vedere: un indirizzo di token. */
    private void ApriAvanzateSeServono() {
        boolean servono = !MonetaUscitaAddress_TextField.getText().isBlank() || !MonetaEntrataAddress_TextField.getText().isBlank();
        if (servono) ApriAvanzate(true);
    }

    /** Il testo sotto il valore: da dove viene il prezzo che l'utente sta guardando. */
    private void AggiornaRiepilogoPrezzo() {
        if (Prezzo_Riepilogo == null) return;
        String fonte = P_TextFonte.getText().trim(), moneta = P_TextMoneta.getText().trim(), pu = P_TextPU.getText().trim(),
                istante = P_TextTimeFonte.getText().trim();
        String t;
        if (fonte.isEmpty() && pu.isEmpty()) t = "Nessun prezzo assegnato";
        else if (pu.isEmpty()) t = "Prezzo " + fonte.toLowerCase();
        else t = (moneta.isEmpty() ? "" : moneta + " a ") + pu + " euro<br>Fonte " + fonte + (istante.isEmpty() ? "" : ", " + istante);
        Prezzo_Riepilogo.setText("<html>" + t.replace("<", "&lt;").replace("&lt;br>", "<br>") + "</html>");
    }

    /** Il tipo di operazione che descrivono i due tipi di moneta, come indice di {@link #TIPI_OPERAZIONE}, o -1 se nessuno dei due lati è scelto. */
    static int TipoOperazioneDa(String tipoU, String tipoE) {
        boolean u = tipoU != null && !tipoU.equals("-----") && !tipoU.isBlank();
        boolean e = tipoE != null && !tipoE.equals("-----") && !tipoE.isBlank();
        if (!u && !e) return -1;
        if (!u) return OP_DEPOSITO;
        if (!e) return OP_PRELIEVO;
        boolean uFiat = tipoU.equalsIgnoreCase("FIAT"), eFiat = tipoE.equalsIgnoreCase("FIAT");
        if (uFiat && !eFiat) return 0;
        if (!uFiat && eFiat) return 1;
        if (!uFiat && !eFiat) return 2;
        return OP_ALTRO;
    }

    /** Un clic su un tipo di operazione: imposta i tipi di moneta e nasconde il lato che non serve, svuotandolo. */
    private void ApplicaTipoOperazione(int indice) {
        String[] t = TIPI_OPERAZIONE[indice];
        String attualeU = String.valueOf(MonetaUscitaTipo_ComboBox.getSelectedItem());
        String attualeE = String.valueOf(MonetaEntrataTipo_ComboBox.getSelectedItem());
        if (indice == OP_DEPOSITO) {
            SvuotaLato(true);
            MonetaEntrataTipo_ComboBox.setSelectedItem("-----".equals(attualeE) ? "Crypto" : attualeE);
        } else if (indice == OP_PRELIEVO) {
            SvuotaLato(false);
            MonetaUscitaTipo_ComboBox.setSelectedItem("-----".equals(attualeU) ? "Crypto" : attualeU);
        } else if (t[2] != null) {
            MonetaUscitaTipo_ComboBox.setSelectedItem(t[2]);
            MonetaEntrataTipo_ComboBox.setSelectedItem(t[3]);
        }
        ImpostaLati(indice != OP_DEPOSITO, indice != OP_PRELIEVO);
        EvidenziaProblemi();
    }

    /** Toglie tutto da un lato (tipo, moneta, quantità, indirizzo), perché un lato nascosto non deve portare dati che non si vedono. */
    private void SvuotaLato(boolean uscita) {
        JComboBox<String> moneta = uscita ? MonetaUscita_ComboBox : MonetaEntrata_ComboBox;
        moneta.setSelectedItem("");
        (uscita ? MonetaUscitaQuantita_TextField : MonetaEntrataQuantita_TextField).setText("");
        (uscita ? MonetaUscitaAddress_TextField : MonetaEntrataAddress_TextField).setText("");
        (uscita ? MonetaUscitaTipo_ComboBox : MonetaEntrataTipo_ComboBox).setSelectedItem("-----");
    }

    private void ImpostaLati(boolean uscita, boolean entrata) {
        Uscita_Scheda.setVisible(uscita);
        Entrata_Scheda.setVisible(entrata);
        Freccia_Pannello.setVisible(uscita && entrata);
    }

    /** Mette in evidenza il tipo di operazione che i campi descrivono adesso, senza toccare i campi. */
    private void AggiornaBottoniTipo() {
        if (Tipo_Bottoni == null) return;
        int i = TipoOperazioneDa(String.valueOf(MonetaUscitaTipo_ComboBox.getSelectedItem()),
                String.valueOf(MonetaEntrataTipo_ComboBox.getSelectedItem()));
        if (i < 0) Tipo_Gruppo.clearSelection();
        else Tipo_Bottoni[i].setSelected(true);
    }

    /**
     * Dopo che i campi sono stati riempiti da un movimento esistente: evidenzia il tipo di operazione e nasconde il lato vuoto di un
     * deposito o di un prelievo. Solo qui e nel clic sul tipo i lati cambiano visibilità, mai mentre l'utente digita.
     */
    private void SincronizzaTipoOperazione() {
        int i = TipoOperazioneDa(String.valueOf(MonetaUscitaTipo_ComboBox.getSelectedItem()),
                String.valueOf(MonetaEntrataTipo_ComboBox.getSelectedItem()));
        ImpostaLati(i != OP_DEPOSITO, i != OP_PRELIEVO);
        AggiornaBottoniTipo();
    }

    /** Il riepilogo in fondo: il primo problema se c'è, altrimenti ciò che verrà scritto. */
    private void AggiornaRiepilogo(String problema) {
        if (Riepilogo_Label == null) return;
        if (problema != null) {
            java.awt.Color errore = javax.swing.UIManager.getColor("Component.error.focusedBorderColor");
            Riepilogo_Label.setForeground(errore != null ? errore : new java.awt.Color(0xC62828));
            Riepilogo_Label.setText(problema);
            return;
        }
        Riepilogo_Label.setForeground(javax.swing.UIManager.getColor("Label.foreground"));
        if (SoloPrezzoENote) {
            Riepilogo_Label.setText("Movimento generato dal programma: si cambiano solo prezzo e note");
            return;
        }
        String nome = Importazioni.RitornaTipologiaTransazione(MonetaUTipo, MonetaETipo, 1);
        String codice = Importazioni.RitornaTipologiaTransazione(MonetaUTipo, MonetaETipo, 0);
        String testo = nome == null ? "" : nome.substring(0, 1) + nome.substring(1).toLowerCase() + (codice == null ? "" : " (" + codice + ")");
        int fee = Commissioni_Pannello == null ? 0 : Commissioni_Pannello.Numero();
        if (fee > 0) testo += " e " + fee + (ModificaMovimento ? (fee == 1 ? " nuova commissione collegata" : " nuove commissioni collegate")
                : (fee == 1 ? " commissione collegata" : " commissioni collegate"));
        Riepilogo_Label.setText((ModificaMovimento ? "Verrà modificato: " : "Verrà creato: ") + testo);
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        ID_Label = new javax.swing.JLabel();
        Data_Label = new javax.swing.JLabel();
        Data_Datachooser = new com.giacenzecrypto.giacenze_crypto.SelettoreData();
        Ora_Label = new javax.swing.JLabel();
        Ora_ComboBox = new javax.swing.JComboBox<>();
        Minuto_Label = new javax.swing.JLabel();
        Minuto_ComboBox = new javax.swing.JComboBox<>();
        MonetaUscita_Label = new javax.swing.JLabel();
        MonetaEntrata_Label = new javax.swing.JLabel();
        MonetaUscitaTipo_Label = new javax.swing.JLabel();
        MonetaEntrataTipo_Label = new javax.swing.JLabel();
        MonetaEntrataTipo_ComboBox = new javax.swing.JComboBox<>();
        MonetaUscitaTipo_ComboBox = new javax.swing.JComboBox<>();
        MonetaUscitaQuantita_Label = new javax.swing.JLabel();
        MonetaUscitaQuantita_TextField = new javax.swing.JTextField();
        MonetaEntrataQuantita_Label = new javax.swing.JLabel();
        MonetaEntrataQuantita_TextField = new javax.swing.JTextField();
        Freccia1_Label = new javax.swing.JLabel();
        Freccia2_Label = new javax.swing.JLabel();
        Freccia3_Label = new javax.swing.JLabel();
        Note_Label = new javax.swing.JLabel();
        Note_ScrollPane = new javax.swing.JScrollPane();
        Note_TextArea = new javax.swing.JTextArea();
        jSeparator1 = new javax.swing.JSeparator();
        jSeparator2 = new javax.swing.JSeparator();
        ValoreTransazione_Label = new javax.swing.JLabel();
        ValoreTransazione_TextField = new javax.swing.JTextField();
        Bottone_ModificaPrezzo = new javax.swing.JButton();
        Bottone_Ok = new javax.swing.JButton();
        Bottone_Annulla = new javax.swing.JButton();
        ID_TextField = new javax.swing.JTextField();
        jSeparator3 = new javax.swing.JSeparator();
        Wallet_Label = new javax.swing.JLabel();
        WalletDettaglio_Label = new javax.swing.JLabel();
        Wallet_ComboBox = new javax.swing.JComboBox<>();
        WalletDettaglio_ComboBox = new javax.swing.JComboBox<>();
        Secondo_Label = new javax.swing.JLabel();
        Secondo_ComboBox = new javax.swing.JComboBox<>();
        MonetaUscita_ComboBox = new javax.swing.JComboBox<>();
        MonetaEntrata_ComboBox = new javax.swing.JComboBox<>();
        MonetaUscitaAddress_Label = new javax.swing.JLabel();
        MonetaUscitaAddress_TextField = new javax.swing.JTextField();
        MonetaEntrataAddress_Label = new javax.swing.JLabel();
        MonetaEntrataAddress_TextField = new javax.swing.JTextField();
        jButton1 = new javax.swing.JButton();
        Bottone_ImportaTransazione = new javax.swing.JButton();
        P_LabelFonte = new javax.swing.JLabel();
        P_LabelMoneta = new javax.swing.JLabel();
        P_LabelPU = new javax.swing.JLabel();
        P_LabelTimeFonte = new javax.swing.JLabel();
        P_TextFonte = new javax.swing.JTextField();
        P_TextMoneta = new javax.swing.JTextField();
        P_TextPU = new javax.swing.JTextField();
        P_TextTimeFonte = new javax.swing.JTextField();
        Bottone_PrezzoAutomatico = new javax.swing.JButton();
        Bottone_PrezzoManuale = new javax.swing.JButton();
        Freccia3_Label1 = new javax.swing.JLabel();
        jSeparator4 = new javax.swing.JSeparator();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        addWindowListener(new java.awt.event.WindowAdapter() {
            public void windowOpened(java.awt.event.WindowEvent evt) {
                formWindowOpened(evt);
            }
        });

        ID_Label.setText("ID Transazione : ");

        Data_Label.setText("Data : ");

        Data_Datachooser.setDateFormatString("dd/MM/yyyy");
        Data_Datachooser.addPropertyChangeListener(new java.beans.PropertyChangeListener() {
            public void propertyChange(java.beans.PropertyChangeEvent evt) {
                Data_DatachooserPropertyChange(evt);
            }
        });

        Ora_Label.setText("Ora :");

        Ora_ComboBox.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "00", "01", "02", "03", "04", "05", "06", "07", "08", "09", "10", "11", "12", "13", "14", "15", "16", "17", "18", "19", "20", "21", "22", "23" }));
        Ora_ComboBox.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent evt) {
                Ora_ComboBoxItemStateChanged(evt);
            }
        });
        Ora_ComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Ora_ComboBoxActionPerformed(evt);
            }
        });

        Minuto_Label.setText("Minuto :");

        Minuto_ComboBox.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "00", "01", "02", "03", "04", "05", "06", "07", "08", "09", "10", "11", "12", "13", "14", "15", "16", "17", "18", "19", "20", "21", "22", "23", "24", "25", "26", "27", "28", "29", "30", "31", "32", "33", "34", "35", "36", "37", "38", "39", "40", "41", "42", "43", "44", "45", "46", "47", "48", "49", "50", "51", "52", "53", "54", "55", "56", "57", "58", "59" }));
        Minuto_ComboBox.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent evt) {
                Minuto_ComboBoxItemStateChanged(evt);
            }
        });

        MonetaUscita_Label.setText("Moneta Uscita : ");

        MonetaEntrata_Label.setText("Moneta Entrata : ");

        MonetaUscitaTipo_Label.setText("Tipo Moneta Uscita : ");

        MonetaEntrataTipo_Label.setText("Tipo Moneta Entrata : ");

        MonetaEntrataTipo_ComboBox.setForeground(new java.awt.Color(51, 51, 51));
        MonetaEntrataTipo_ComboBox.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "-----", "Crypto", "NFT", "FIAT", "Derivato" }));
        MonetaEntrataTipo_ComboBox.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent evt) {
                MonetaEntrataTipo_ComboBoxItemStateChanged(evt);
            }
        });

        MonetaUscitaTipo_ComboBox.setForeground(new java.awt.Color(51, 51, 51));
        MonetaUscitaTipo_ComboBox.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "-----", "Crypto", "NFT", "FIAT", "Derivato" }));
        MonetaUscitaTipo_ComboBox.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent evt) {
                MonetaUscitaTipo_ComboBoxItemStateChanged(evt);
            }
        });

        MonetaUscitaQuantita_Label.setText("Quantità Uscita : ");

        MonetaUscitaQuantita_TextField.setForeground(new java.awt.Color(51, 51, 51));
        MonetaUscitaQuantita_TextField.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                MonetaUscitaQuantita_TextFieldActionPerformed(evt);
            }
        });
        MonetaUscitaQuantita_TextField.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyReleased(java.awt.event.KeyEvent evt) {
                MonetaUscitaQuantita_TextFieldKeyReleased(evt);
            }
        });

        MonetaEntrataQuantita_Label.setText("Quantità Entrata : ");

        MonetaEntrataQuantita_TextField.setForeground(new java.awt.Color(51, 51, 51));
        MonetaEntrataQuantita_TextField.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyReleased(java.awt.event.KeyEvent evt) {
                MonetaEntrataQuantita_TextFieldKeyReleased(evt);
            }
        });

        Freccia1_Label.setText("->");

        Freccia2_Label.setText("->");

        Freccia3_Label.setText("->");

        Note_Label.setText("Note : ");

        Note_TextArea.setColumns(20);
        Note_TextArea.setRows(5);
        Note_ScrollPane.setViewportView(Note_TextArea);

        ValoreTransazione_Label.setText("Valore Transazione in EURO : ");

        ValoreTransazione_TextField.setEditable(false);
        ValoreTransazione_TextField.setFont(new java.awt.Font("Noto Sans", 1, 18)); // NOI18N
        ValoreTransazione_TextField.setForeground(new java.awt.Color(51, 51, 51));
        ValoreTransazione_TextField.setHorizontalAlignment(javax.swing.JTextField.CENTER);
        ValoreTransazione_TextField.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyReleased(java.awt.event.KeyEvent evt) {
                ValoreTransazione_TextFieldKeyReleased(evt);
            }
        });

        Bottone_ModificaPrezzo.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/24_Modifica.png"))); // NOI18N
        Bottone_ModificaPrezzo.setText("Scelta Prezzo");
        Bottone_ModificaPrezzo.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_ModificaPrezzoActionPerformed(evt);
            }
        });

        Bottone_Ok.setFont(new java.awt.Font("Noto Sans", 1, 14)); // NOI18N
        Bottone_Ok.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/24_Salva.png"))); // NOI18N
        Bottone_Ok.setText("OK");
        Bottone_Ok.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_OkActionPerformed(evt);
            }
        });

        Bottone_Annulla.setFont(new java.awt.Font("Noto Sans", 1, 14)); // NOI18N
        Bottone_Annulla.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/24_Annulla.png"))); // NOI18N
        Bottone_Annulla.setText("Annulla");
        Bottone_Annulla.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_AnnullaActionPerformed(evt);
            }
        });

        ID_TextField.setEnabled(false);

        Wallet_Label.setText("Exchange / Wallet : ");

        WalletDettaglio_Label.setText("Dettagli Wallet : ");

        Wallet_ComboBox.setEditable(true);
        Wallet_ComboBox.setForeground(new java.awt.Color(51, 51, 51));
        Wallet_ComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Wallet_ComboBoxActionPerformed(evt);
            }
        });

        WalletDettaglio_ComboBox.setEditable(true);
        WalletDettaglio_ComboBox.setForeground(new java.awt.Color(51, 51, 51));
        WalletDettaglio_ComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                WalletDettaglio_ComboBoxActionPerformed(evt);
            }
        });

        Secondo_Label.setText("Secondo : ");

        Secondo_ComboBox.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "00", "01", "02", "03", "04", "05", "06", "07", "08", "09", "10", "11", "12", "13", "14", "15", "16", "17", "18", "19", "20", "21", "22", "23", "24", "25", "26", "27", "28", "29", "30", "31", "32", "33", "34", "35", "36", "37", "38", "39", "40", "41", "42", "43", "44", "45", "46", "47", "48", "49", "50", "51", "52", "53", "54", "55", "56", "57", "58", "59" }));

        MonetaUscita_ComboBox.setEditable(true);
        MonetaUscita_ComboBox.setForeground(new java.awt.Color(51, 51, 51));
        MonetaUscita_ComboBox.setMaximumSize(new java.awt.Dimension(250, 250));
        MonetaUscita_ComboBox.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent evt) {
                MonetaUscita_ComboBoxItemStateChanged(evt);
            }
        });

        MonetaEntrata_ComboBox.setEditable(true);
        MonetaEntrata_ComboBox.setForeground(new java.awt.Color(51, 51, 51));
        MonetaEntrata_ComboBox.setMaximumSize(new java.awt.Dimension(250, 250));
        MonetaEntrata_ComboBox.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent evt) {
                MonetaEntrata_ComboBoxItemStateChanged(evt);
            }
        });

        MonetaUscitaAddress_Label.setText("Address Uscita :");

        MonetaEntrataAddress_Label.setText("Address Entrata :");

        jButton1.setText("Sblocca Modifiche");
        jButton1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton1ActionPerformed(evt);
            }
        });

        Bottone_ImportaTransazione.setText("Importa da blockchain");
        Bottone_ImportaTransazione.setToolTipText("Importa una transazione di un wallet già importato conoscendo il suo hash");
        Bottone_ImportaTransazione.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_ImportaTransazioneActionPerformed(evt);
            }
        });

        P_LabelFonte.setText("Fonte Prezzo :");

        P_LabelMoneta.setText("Moneta di riferimento :");

        P_LabelPU.setText("Prezzo Unitario :");

        P_LabelTimeFonte.setText("Timestamp Fonte :");

        P_TextFonte.setEditable(false);

        P_TextMoneta.setEditable(false);

        P_TextPU.setEditable(false);

        P_TextTimeFonte.setEditable(false);

        Bottone_PrezzoAutomatico.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/24_Prezzo.png"))); // NOI18N
        Bottone_PrezzoAutomatico.setText("Prezzo Automatico");
        Bottone_PrezzoAutomatico.setMaximumSize(new java.awt.Dimension(146, 35));
        Bottone_PrezzoAutomatico.setMinimumSize(new java.awt.Dimension(146, 35));
        Bottone_PrezzoAutomatico.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_PrezzoAutomaticoActionPerformed(evt);
            }
        });

        Bottone_PrezzoManuale.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/24_Modifica.png"))); // NOI18N
        Bottone_PrezzoManuale.setText("Prezzo Manuale");
        Bottone_PrezzoManuale.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_PrezzoManualeActionPerformed(evt);
            }
        });

        Freccia3_Label1.setText("->");

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jSeparator3)
                    .addComponent(jSeparator2, javax.swing.GroupLayout.Alignment.TRAILING)
                    .addComponent(jSeparator1)
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(ID_Label)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(ID_TextField)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(Bottone_ImportaTransazione))
                    .addGroup(layout.createSequentialGroup()
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addComponent(Wallet_Label)
                            .addComponent(WalletDettaglio_Label))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(Wallet_ComboBox, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(WalletDettaglio_ComboBox, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)))
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(Note_Label)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(Note_ScrollPane)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(Bottone_Ok, javax.swing.GroupLayout.PREFERRED_SIZE, 130, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(Bottone_Annulla, javax.swing.GroupLayout.PREFERRED_SIZE, 130, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(layout.createSequentialGroup()
                                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addGroup(layout.createSequentialGroup()
                                        .addGap(29, 29, 29)
                                        .addComponent(ValoreTransazione_TextField, javax.swing.GroupLayout.PREFERRED_SIZE, 200, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                        .addComponent(P_LabelFonte))
                                    .addGroup(layout.createSequentialGroup()
                                        .addGap(0, 0, Short.MAX_VALUE)
                                        .addComponent(P_LabelMoneta)))
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(P_TextFonte, javax.swing.GroupLayout.PREFERRED_SIZE, 150, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addComponent(P_TextMoneta, javax.swing.GroupLayout.PREFERRED_SIZE, 150, javax.swing.GroupLayout.PREFERRED_SIZE))
                                .addGap(18, 18, 18)
                                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                                        .addComponent(P_LabelTimeFonte)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED))
                                    .addGroup(layout.createSequentialGroup()
                                        .addComponent(P_LabelPU)
                                        .addGap(19, 19, 19)))
                                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                                    .addComponent(P_TextPU, javax.swing.GroupLayout.DEFAULT_SIZE, 220, Short.MAX_VALUE)
                                    .addComponent(P_TextTimeFonte)))
                            .addGroup(layout.createSequentialGroup()
                                .addGap(42, 42, 42)
                                .addComponent(ValoreTransazione_Label)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addComponent(Bottone_PrezzoManuale, javax.swing.GroupLayout.PREFERRED_SIZE, 170, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(18, 18, 18)
                                .addComponent(Bottone_PrezzoAutomatico, javax.swing.GroupLayout.PREFERRED_SIZE, 170, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(18, 18, 18)
                                .addComponent(Bottone_ModificaPrezzo, javax.swing.GroupLayout.PREFERRED_SIZE, 170, javax.swing.GroupLayout.PREFERRED_SIZE)))
                        .addGap(10, 10, 10))
                    .addGroup(layout.createSequentialGroup()
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(layout.createSequentialGroup()
                                .addGap(20, 20, 20)
                                .addComponent(Data_Label)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                .addComponent(Data_Datachooser, javax.swing.GroupLayout.PREFERRED_SIZE, 110, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(18, 18, 18)
                                .addComponent(Ora_Label)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(Ora_ComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, 57, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(18, 18, 18)
                                .addComponent(Minuto_Label)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(Minuto_ComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, 55, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addComponent(MonetaUscitaTipo_Label))
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(layout.createSequentialGroup()
                                .addGap(18, 18, 18)
                                .addComponent(Secondo_Label)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(Secondo_ComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, 60, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addComponent(jButton1, javax.swing.GroupLayout.PREFERRED_SIZE, 180, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 95, Short.MAX_VALUE)
                                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                                    .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                        .addComponent(MonetaEntrata_Label)
                                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                                            .addComponent(MonetaEntrataQuantita_Label)
                                            .addComponent(MonetaEntrataAddress_Label)
                                            .addComponent(MonetaEntrataAddress_TextField)
                                            .addComponent(MonetaEntrataQuantita_TextField)
                                            .addComponent(MonetaEntrata_ComboBox, 0, 390, Short.MAX_VALUE)))
                                    .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                        .addComponent(MonetaEntrataTipo_ComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, 390, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addComponent(MonetaEntrataTipo_Label)))
                                .addGap(12, 12, 12))))
                    .addGroup(layout.createSequentialGroup()
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(MonetaUscita_Label)
                            .addGroup(layout.createSequentialGroup()
                                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                                    .addComponent(MonetaUscitaTipo_ComboBox, javax.swing.GroupLayout.Alignment.LEADING, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                    .addComponent(MonetaUscita_ComboBox, javax.swing.GroupLayout.Alignment.LEADING, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                    .addComponent(MonetaUscitaQuantita_Label, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, 376, Short.MAX_VALUE)
                                    .addComponent(MonetaUscitaQuantita_TextField, javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(MonetaUscitaAddress_TextField, javax.swing.GroupLayout.Alignment.LEADING))
                                .addGap(40, 40, 40)
                                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(Freccia3_Label)
                                    .addComponent(Freccia2_Label)
                                    .addComponent(Freccia1_Label)
                                    .addComponent(Freccia3_Label1)))
                            .addComponent(jSeparator4, javax.swing.GroupLayout.PREFERRED_SIZE, 865, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(MonetaUscitaAddress_Label, javax.swing.GroupLayout.PREFERRED_SIZE, 115, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(0, 0, Short.MAX_VALUE)))
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(ID_Label)
                    .addComponent(ID_TextField, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(Bottone_ImportaTransazione))
                .addGap(18, 18, 18)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(Data_Label)
                    .addComponent(Data_Datachooser, javax.swing.GroupLayout.PREFERRED_SIZE, 27, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                        .addComponent(Ora_Label)
                        .addComponent(Ora_ComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addComponent(Minuto_Label)
                        .addComponent(Minuto_ComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addComponent(Secondo_Label)
                        .addComponent(Secondo_ComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addComponent(jButton1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(jSeparator3, javax.swing.GroupLayout.PREFERRED_SIZE, 10, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(Wallet_Label)
                    .addComponent(Wallet_ComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(WalletDettaglio_Label)
                    .addComponent(WalletDettaglio_ComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(jSeparator1, javax.swing.GroupLayout.PREFERRED_SIZE, 10, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(MonetaEntrataTipo_Label)
                    .addComponent(MonetaUscitaTipo_Label))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(MonetaUscitaTipo_ComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(MonetaEntrataTipo_ComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(Freccia1_Label))
                .addGap(18, 18, 18)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(MonetaUscita_Label)
                    .addComponent(MonetaEntrata_Label))
                .addGap(7, 7, 7)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(MonetaEntrata_ComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(MonetaUscita_ComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(Freccia2_Label))
                .addGap(18, 18, 18)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(MonetaUscitaQuantita_Label)
                    .addComponent(MonetaEntrataQuantita_Label))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(MonetaUscitaQuantita_TextField, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(MonetaEntrataQuantita_TextField, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(Freccia3_Label))
                .addGap(18, 18, 18)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(MonetaUscitaAddress_Label)
                    .addComponent(MonetaEntrataAddress_Label))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(MonetaUscitaAddress_TextField, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(MonetaEntrataAddress_TextField, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(Freccia3_Label1))
                .addGap(21, 21, 21)
                .addComponent(jSeparator2, javax.swing.GroupLayout.PREFERRED_SIZE, 16, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(4, 4, 4)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                        .addComponent(Bottone_PrezzoManuale, javax.swing.GroupLayout.PREFERRED_SIZE, 44, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(Bottone_ModificaPrezzo, javax.swing.GroupLayout.PREFERRED_SIZE, 44, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(Bottone_PrezzoAutomatico, javax.swing.GroupLayout.PREFERRED_SIZE, 44, javax.swing.GroupLayout.PREFERRED_SIZE)))
                    .addComponent(ValoreTransazione_Label))
                .addGap(6, 6, 6)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(P_LabelFonte)
                    .addComponent(P_LabelPU)
                    .addComponent(P_TextFonte, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(P_TextPU, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(ValoreTransazione_TextField, javax.swing.GroupLayout.PREFERRED_SIZE, 44, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(P_LabelMoneta)
                    .addComponent(P_LabelTimeFonte)
                    .addComponent(P_TextMoneta, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(P_TextTimeFonte, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(18, 18, 18)
                .addComponent(jSeparator4, javax.swing.GroupLayout.PREFERRED_SIZE, 8, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createSequentialGroup()
                        .addGap(40, 40, 40)
                        .addComponent(Note_Label))
                    .addGroup(layout.createSequentialGroup()
                        .addGap(10, 10, 10)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(Bottone_Ok, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.PREFERRED_SIZE, 96, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(Note_ScrollPane, javax.swing.GroupLayout.PREFERRED_SIZE, 97, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(Bottone_Annulla, javax.swing.GroupLayout.PREFERRED_SIZE, 96, javax.swing.GroupLayout.PREFERRED_SIZE))))
                .addGap(11, 11, 11))
        );

        pack();
    }// </editor-fold>//GEN-END:initComponents

    private void CreaMappeXComboBox(){
      //          Wallets_e_Dettagli = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
                //dedup con Set: contains() su ArrayList era O(M) per movimento
                java.util.Set<String> setCrypto = new java.util.HashSet<>();
                java.util.Set<String> setNFT    = new java.util.HashSet<>();
                java.util.Set<String> setFIAT   = new java.util.HashSet<>();
                setFIAT.add("EUR");
                java.util.Set<String> setDerivati = new java.util.HashSet<>();
          for (String[] v : MappaCryptoWallet.values()) {
              //PARTE 1: Recupero Wallet e dettagli del wallet
              //Parte 2 recupero della lista delle crypto, lista nft etc...
              String TipoUscita=v[9];
              String MonetaUscita=v[8];
              String TipoEntrata=v[12];
              String MonetaEntrata=v[11];
              //qui elenco le monete in uscita
              if (TipoUscita.equalsIgnoreCase("Crypto")){
                  setCrypto.add(MonetaUscita);
              }else if (TipoUscita.equalsIgnoreCase("NFT")){
                  setNFT.add(MonetaUscita);
              }else if (TipoUscita.equalsIgnoreCase("FIAT")){
                  setFIAT.add(MonetaUscita);
              }else if (Derivati.IsTipologiaDerivato(TipoUscita)){
                  setDerivati.add(MonetaUscita);
              }
              //qui quelle in entrata mettendole ovviamente nella stessa mappa chemi servirà solo per avere poi l'elenco
              if (TipoEntrata.equalsIgnoreCase("Crypto")){
                  setCrypto.add(MonetaEntrata);
              }else if (TipoEntrata.equalsIgnoreCase("NFT")){
                  setNFT.add(MonetaEntrata);
              }else if (TipoEntrata.equalsIgnoreCase("FIAT")){
                  setFIAT.add(MonetaEntrata);
              }else if (Derivati.IsTipologiaDerivato(TipoEntrata)){
                  setDerivati.add(MonetaEntrata);
              }
          }
          //un solo sort a fine ciclo: prima era 3*N ordinamenti dentro il for
          Lista_Cryptovalute = new ArrayList<>(setCrypto);
          Lista_NFT          = new ArrayList<>(setNFT);
          Lista_FIAT         = new ArrayList<>(setFIAT);
          Lista_Derivati     = new ArrayList<>(setDerivati);
          Collections.sort(Lista_Derivati);
          Collections.sort(Lista_Cryptovalute);
          Collections.sort(Lista_NFT);
          Collections.sort(Lista_FIAT);
    }
    
 
    
        private void FiltraItemsComboBoxMonete(JComboBox<String> combobox,String filter,JComboBox<String> comboboxTipo,boolean apriMenu) {
        String Tipo=comboboxTipo.getSelectedItem().toString();
        List<String> Lista=new ArrayList<>();
        if (Tipo.equalsIgnoreCase("Crypto")) {
            Lista=Lista_Cryptovalute;
        } else if (Tipo.equalsIgnoreCase("NFT")) {
            Lista=Lista_NFT;
        } else if (Tipo.equalsIgnoreCase("FIAT")) {
            Lista=Lista_FIAT;
        } else if (Derivati.IsTipologiaDerivato(Tipo)) {
            Lista=Lista_Derivati;
        }
        combobox.setPopupVisible(false);
        combobox.removeAllItems();
        combobox.addItem(filter);
        for (String item : Lista) {
            if (item.toLowerCase().contains(filter.toLowerCase())) {
                if(!filter.equals(item))combobox.addItem(item);
            }
        }       
        if (apriMenu)combobox.setPopupVisible(true);
    }
        
    private void MonetaUscitaQuantita_TextFieldActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_MonetaUscitaQuantita_TextFieldActionPerformed
        // TODO add your handling code here:
        EvidenziaProblemi();
    }//GEN-LAST:event_MonetaUscitaQuantita_TextFieldActionPerformed

    private void Ora_ComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Ora_ComboBoxActionPerformed
        // TODO add your handling code here:
        EvidenziaProblemi();
    }//GEN-LAST:event_Ora_ComboBoxActionPerformed

    private void Bottone_OkActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_OkActionPerformed
        // TODO add your handling code here:
        //con una quantità diversa da quella letta fino a qui il valore in euro può non andare più bene: prima si rivede la maschera
        if (ChiarisciQuantita() != NumeroDubbio.Esito.COME_LETTO) return;
        //Come prima cosa controllo che il prezzo sia congruo con quello in memoria
        //Quindi il prezzo della transazione deve essere uguale a quella calcolata partendo dal prezzo unitario preso dalla fonte.
        //Potrebbe infatti essere diverso nel momento in cui ambio un quantitativo dopo aver assegnato il prezzo.
        String PrezzoUnitario = P_TextPU.getText();
        String MonetaFonte = P_TextMoneta.getText();
        String ValoreTrans = ValoreTransazione_TextField.getText();
        String ValoreTransCalcolato = "";
        if (!MonetaFonte.isBlank() && !PrezzoUnitario.isBlank()) {
            if (MonetaFonte.equals(MonetaU)) {
                ValoreTransCalcolato = new BigDecimal(MonetaUQta).multiply(new BigDecimal(PrezzoUnitario)).abs().setScale(2, RoundingMode.HALF_UP).toPlainString();
            }
            else if (MonetaFonte.equals(MonetaE)) {
                ValoreTransCalcolato = new BigDecimal(MonetaEQta).multiply(new BigDecimal(PrezzoUnitario)).abs().setScale(2, RoundingMode.HALF_UP).toPlainString();
            }
            else {
                P_TextFonte.setText("Personalizzato");
                P_TextMoneta.setText("");
                P_TextPU.setText("");
                P_TextTimeFonte.setText("");
            }

        }
        //Se il valore transcalcolato=blanc significa che non ho prezzi presi da una fonte quindi vado avanti
        if (!ValoreTransCalcolato.equals(ValoreTrans)&&!ValoreTransCalcolato.isBlank()) {
            //segnalo che il prezzo non è congruo e torno alla schermata del prezzo
            Messaggi.WarningMessage("Prezzo imputato non corretto", "Attenzione!<br>"
                    + "Il prezzo imputato alla transazione non è corretto e congruo con la fonte scelta<br>"
                    + "Modificare il prezzo della transazione.", this);
        } else {
            
            //Se arrivo qua vuol dire che il prezzo è congruo e finalizzo la transazione
            String ID = CalcolaID();
            //Le commissioni si preparano prima di scrivere qualunque cosa: prezzi cercati, zeri confermati, righe costruibili.
            //Chi annulla qui non lascia nulla di scritto
            List<Principale_CommissioniManuali.Voce> voci = RisolviCommissioni();
            if (voci == null) return;
            String[] provvisorio = new String[Importazioni.ColonneTabella];
            java.util.Arrays.fill(provvisorio, "");
            provvisorio[0] = ID;
            provvisorio[3] = Wallet;
            provvisorio[4] = WalletDettaglio;
            if (Principale_CommissioniManuali.Costruisci(MappaCryptoWallet, provvisorio, voci) == null) {
                Messaggi.WarningMessage("Commissioni non valide", "Non è possibile creare le commissioni indicate.<br>"
                        + "Controlla moneta, quantità e valore di ogni riga.", this);
                return;
            }
            CommissioniDaScrivere = voci;
            try {
                ScritturaDati(ID);
            } finally {
                CommissioniDaScrivere = List.of();
            }
        }
        
        
    }//GEN-LAST:event_Bottone_OkActionPerformed

    /**
     * Valida i campi del form (tramite {@link #EvidenziaProblemi()}) e, se non emergono problemi,
     * scrive il movimento in {@code MappaCryptoWallet}. Se l'ID proposto collide con un movimento
     * già esistente e non si sta modificando un movimento esistente, tenta di generare un nuovo ID
     * univoco e richiama se stesso ricorsivamente con il nuovo ID; se l'ID non ha il formato atteso
     * mostra un messaggio di avviso invitando a variare l'orario della transazione. In caso di
     * scrittura riuscita chiude il dialogo.
     * @param ID identificativo proposto per il movimento da salvare
     */
    public void ScritturaDati(String ID){
    if(!EvidenziaProblemi()){
            //se non trovo problemi nella compilazione allora procedo con l'inserimento del movimento
            
            //prima cosa genero l'id della transazione
           // String ID=CalcolaID();
            //System.out.println(ID);
            
            //verifico che non esista già una transazione non lo stesso id in quel caso chiedo se sovrascriverla o aggiungerla
            //per trovare l'id ovviamente devo cercarla nella mappa delle transazioni
            if(MappaCryptoWallet.get(ID)!=null && !ModificaMovimento){
              //se entro qua significa che ho già un movimento con lo stesso id 
              
              //provo a generare un nuovo ID aggiungendo 1 al penultimo campo
              String IDsplit[]=ID.split("_");
              if (Funzioni.isNumeric(IDsplit[IDsplit.length-2], false)){
                  ID=MovimentiCrypto.getIDUnivoco(MappaCryptoWallet, ID);
                  //il nuovo valore sarà quello vecchio incrementato di 1
               /*   IDsplit[IDsplit.length-2]=String.valueOf(Long.parseLong(IDsplit[IDsplit.length-2])+1);
                  ID="";
                  for(String II:IDsplit){
                      ID=ID+II+"_";
                  }
                  ID=ID.substring(0, ID.length()-1);*/
                  ScritturaDati(ID);
              }
              //adesso devo far scegliere che fare
              //la cosa più semplice per ora è inserire un messaggio in cui si chiede di cambiare l'orario
              //o qualcosa del genere
              else Messaggi.WarningMessage("Movimento con Stesso ID", 
                      "Attenzione!<br>"
                              + "Esiste un movimento con lo stesso ID Transazione<br>"
                              + "Provare a modificare l'ora della transazione anche di un solo secondo per risolvere il problema", this);
            }else{
              //se invece arrivo qua posso inserire il movimento nella mappa  
              if (ScriviMovimento(ID)){
                ScriviCommissioni();
                Principale.TabellaCryptodaAggiornare=true;
                //Salva e nuovo: la maschera resta aperta, pronta per il movimento successivo (solo in inserimento)
                if (SalvaENuovo && !ModificaMovimento) PreparaNuovoInserimento();
                else this.dispose();
              }
            }
  
            
            
        }
    }
    
    
    /**
     * Precompila tutti i campi del form (data, wallet, monete, quantità, valore, note, prezzo) con
     * i dati del movimento esistente identificato da {@code IDTransazione}, per consentirne la
     * modifica. Se il movimento non è di tipo manuale ("M") né una rettifica automatica, disabilita
     * i campi che non devono poter essere alterati (data, ID, wallet, monete, quantità, indirizzi),
     * lasciando modificabili solo valore e note. Al termine richiama {@link #EvidenziaProblemi()}.
     * @param IDTransazione ID del movimento da cui leggere i dati da precompilare
     */
    public void CompilaCampidaID(String IDTransazione){
        try {
            String riga[]=Principale.MappaCryptoWallet.get(IDTransazione);
            MovimentoRiportato=riga;
            String DataOraMinutiSecondo=riga[0].split("_")[0];
            SimpleDateFormat f = new SimpleDateFormat("yyyyMMdd");
            Date d = f.parse(DataOraMinutiSecondo.substring(0,8));
            this.Data_Datachooser.setDate(d);
            this.Ora_ComboBox.setSelectedItem(DataOraMinutiSecondo.substring(8,10));
            this.Minuto_ComboBox.setSelectedItem(DataOraMinutiSecondo.substring(10,12));
            this.Secondo_ComboBox.setSelectedItem(DataOraMinutiSecondo.substring(12,14));
            this.ID_TextField.setText(riga[0]);
            this.Wallet_ComboBox.setSelectedItem(riga[3]);
            this.WalletDettaglio_ComboBox.setSelectedItem(riga[4]);
            this.MonetaUscitaTipo_ComboBox.setSelectedItem(riga[9]);
            this.MonetaUscita_ComboBox.setSelectedItem(riga[8]);
            this.MonetaUscitaQuantita_TextField.setText(riga[10]);
            this.MonetaUscitaAddress_TextField.setText(riga[26]);
            this.MonetaEntrataTipo_ComboBox.setSelectedItem(riga[12]);
            this.MonetaEntrata_ComboBox.setSelectedItem(riga[11]);
            this.MonetaEntrataQuantita_TextField.setText(riga[13]);
            QtaDiPartenza.addAll(java.util.Arrays.asList(riga[10], riga[13]));
            this.MonetaEntrataAddress_TextField.setText(riga[28]);
            this.ValoreTransazione_TextField.setText(riga[15]);
            this.Note_TextArea.setText(riga[21].replace("<br>", "\n"));
            if(!riga[40].isBlank()){
                Prezzi.InfoPrezzo IP=new Prezzi.InfoPrezzo(riga[40]);
                if (IP.Moneta!=null)P_TextMoneta.setText(IP.Moneta);
                if (IP.Fonte!=null)P_TextFonte.setText(IP.Fonte);
                if (IP.prezzoUnitario!=null)this.P_TextPU.setText(IP.prezzoUnitario.toPlainString());
                if (IP.timestamp!=0)P_TextTimeFonte.setText(FunzioniDate.DataItaliana(IP.RitornaStringData()));
            }
//            TipoMovimentoAM=riga[22];
            //System.out.println(riga[22]);
            ModificaMovimento=true;
            setTitle("Modifica movimento");
            //In modifica non si importa e non si salva per inserirne un altro: i pulsanti servono solo all'inserimento
            Bottone_ImportaTransazione.setVisible(false);
            Bottone_SalvaENuovo.setVisible(false);
            ApriAvanzateSeServono();
            MostraCommissioniEsistenti(riga);
            //Adesso se è un movimento automatico do la possibilità di variarne solo il valore in euro
            //Altrimenti potrei dare la possibilità di variare tutto ma questo dovrebbe comportare  
            //che dovrò eseguire la cancellazione del vecchio elemento e l'inserimento del nuovo con un nuovo possibile IDTransazione
            //Per ora direi che è sufficiente dare la possibilita di variare i solo valore della transazione o le note
            //quindi
            SoloPrezzoENote = SoloPrezzoENote(riga);
            if (SoloPrezzoENote) {
                //Bloccati anche quelli che un movimento importato lascia liberi, compreso l'orario:
                //cambiarlo ricalcolerebbe l'ID, cosa vietata su un generato e che su un collegato
                //scioglierebbe il gruppo da qui, dove l'utente stava cambiando un prezzo
                javax.swing.JComponent[] Bloccati = {Data_Datachooser, Ora_ComboBox, Minuto_ComboBox, Secondo_ComboBox,
                    ID_TextField, Wallet_ComboBox, WalletDettaglio_ComboBox,
                    Tipo_Bottoni[0], Tipo_Bottoni[1], Tipo_Bottoni[2], Tipo_Bottoni[3], Tipo_Bottoni[4], Tipo_Bottoni[5],
                    MonetaUscitaTipo_ComboBox, MonetaUscita_ComboBox, MonetaUscitaQuantita_TextField, MonetaUscitaAddress_TextField,
                    MonetaEntrataTipo_ComboBox, MonetaEntrata_ComboBox, MonetaEntrataQuantita_TextField, MonetaEntrataAddress_TextField};
                for (javax.swing.JComponent C : Bloccati) {
                    C.setEnabled(false);
                    C.setToolTipText(SUGGERIMENTO_SOLO_PREZZO);
                }
                setTitle("Modifica movimento - solo prezzo e note");
                //Un movimento generato o collegato non riceve commissioni da qui: annullare la classificazione le lascerebbe senza movimento
                Commissioni_Scheda.setVisible(false);
            }
            else if (!riga[22].equals("M")&&!riga[7].equalsIgnoreCase("Rettifica Automatica")) {
                this.Data_Datachooser.setEnabled(false);
                //this.Ora_ComboBox.setEnabled(false);
                //this.Minuto_ComboBox.setEnabled(false);
                //this.Secondo_ComboBox.setEnabled(false);
                this.ID_TextField.setEnabled(false);
                this.Wallet_ComboBox.setEnabled(false);
                this.WalletDettaglio_ComboBox.setEnabled(false);
                this.MonetaUscitaTipo_ComboBox.setEnabled(false);
                this.MonetaUscita_ComboBox.setEnabled(false);
                this.MonetaUscitaQuantita_TextField.setEnabled(false);
                this.MonetaUscitaAddress_TextField.setEnabled(false);
                this.MonetaEntrataTipo_ComboBox.setEnabled(false);
                this.MonetaEntrata_ComboBox.setEnabled(false);
                this.MonetaEntrataQuantita_TextField.setEnabled(false);
                this.MonetaEntrataAddress_TextField.setEnabled(false);
                for (javax.swing.JToggleButton b : Tipo_Bottoni) b.setEnabled(false);
                //Qui i campi sono bloccati: il pulsante che li sblocca serve solo in questo caso
                jButton1.setVisible(true);
            }    
            
            SincronizzaTipoOperazione();
            EvidenziaProblemi();
            AdattaDimensioni();
        } catch (ParseException ex) {
            Logger.getLogger(GUI_ModificaMovimento.class.getName()).log(Level.SEVERE, null, ex);
        }
    }
    
        /**
         * Precompila solo i campi principali (data/ora e wallet) del form con i dati del movimento
         * identificato da {@code IDTransazione}, senza toccare monete, quantità o valore.
         * @param IDTransazione ID del movimento da cui leggere data e wallet
         */
        public void CompilaCampiPrincipalidaID(String IDTransazione){
        try {
            String riga[]=Principale.MappaCryptoWallet.get(IDTransazione);
            MovimentoRiportato=riga;
            String DataOraMinutiSecondo=riga[0].split("_")[0];
            SimpleDateFormat f = new SimpleDateFormat("yyyyMMdd");
            Date d = f.parse(DataOraMinutiSecondo.substring(0,8));
            this.Data_Datachooser.setDate(d);
            this.Ora_ComboBox.setSelectedItem(DataOraMinutiSecondo.substring(8,10));
            this.Minuto_ComboBox.setSelectedItem(DataOraMinutiSecondo.substring(10,12));
            this.Secondo_ComboBox.setSelectedItem(DataOraMinutiSecondo.substring(12,14));
            this.Wallet_ComboBox.setSelectedItem(riga[3]);
            this.WalletDettaglio_ComboBox.setSelectedItem(riga[4]);           
            AdattaDimensioni();
           // EvidenziaProblemi();
        } catch (ParseException ex) {
            Logger.getLogger(GUI_ModificaMovimento.class.getName()).log(Level.SEVERE, null, ex);
        }
    }
        
            /**
             * Precompila il form con i dati del movimento identificato da {@code IDTransazione}
             * invertendo moneta/quantità/indirizzo di entrata e uscita, per creare rapidamente il
             * movimento speculare (ad es. la contropartita di un trasferimento). Data/ora vengono
             * copiate identiche, wallet e wallet di dettaglio restano invariati (non impostati qui).
             * @param IDTransazione ID del movimento di cui creare l'opposto
             */
            public void CompilaMovimentoOppostoID(String IDTransazione){
        try {
            String riga[]=Principale.MappaCryptoWallet.get(IDTransazione);
            MovimentoRiportato=riga;
            String DataOraMinutiSecondo=riga[0].split("_")[0];
            SimpleDateFormat f = new SimpleDateFormat("yyyyMMdd");
            Date d = f.parse(DataOraMinutiSecondo.substring(0,8));
            this.Data_Datachooser.setDate(d);
            this.Ora_ComboBox.setSelectedItem(DataOraMinutiSecondo.substring(8,10));
            this.Minuto_ComboBox.setSelectedItem(DataOraMinutiSecondo.substring(10,12));
            this.Secondo_ComboBox.setSelectedItem(DataOraMinutiSecondo.substring(12,14));
            //this.Wallet_ComboBox.setSelectedItem(riga[3]);
            //this.WalletDettaglio_ComboBox.setSelectedItem(riga[4]);
            this.MonetaEntrata_ComboBox.setSelectedItem(riga[8]);
            this.MonetaUscita_ComboBox.setSelectedItem(riga[11]);
            this.MonetaEntrataAddress_TextField.setText(riga[26]);
            this.MonetaUscitaAddress_TextField.setText(riga[28]);
            this.MonetaEntrataQuantita_TextField.setText(riga[10]);
            this.MonetaUscitaQuantita_TextField.setText(riga[13]);
            QtaDiPartenza.addAll(java.util.Arrays.asList(riga[10], riga[13]));
            this.MonetaEntrataTipo_ComboBox.setSelectedItem(riga[9]);
            this.MonetaUscitaTipo_ComboBox.setSelectedItem(riga[12]);
            this.ValoreTransazione_TextField.setText(riga[15]);
            SincronizzaTipoOperazione();
            ApriAvanzateSeServono();
            AdattaDimensioni();
           // EvidenziaProblemi();
        } catch (ParseException ex) {
            Logger.getLogger(GUI_ModificaMovimento.class.getName()).log(Level.SEVERE, null, ex);
        }
    }
        
    
    private void MonetaUscitaQuantita_TextFieldKeyReleased(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_MonetaUscitaQuantita_TextFieldKeyReleased
        // TODO add your handling code here:
        EvidenziaProblemi();
    }//GEN-LAST:event_MonetaUscitaQuantita_TextFieldKeyReleased

    private void MonetaEntrataQuantita_TextFieldKeyReleased(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_MonetaEntrataQuantita_TextFieldKeyReleased
        // TODO add your handling code here:
        EvidenziaProblemi();
    }//GEN-LAST:event_MonetaEntrataQuantita_TextFieldKeyReleased

    private void ValoreTransazione_TextFieldKeyReleased(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_ValoreTransazione_TextFieldKeyReleased
        // TODO add your handling code here:
       // EvidenziaProblemi();
    }//GEN-LAST:event_ValoreTransazione_TextFieldKeyReleased

    private void MonetaUscitaTipo_ComboBoxItemStateChanged(java.awt.event.ItemEvent evt) {//GEN-FIRST:event_MonetaUscitaTipo_ComboBoxItemStateChanged
        // TODO add your handling code here:
        //Se cambio la tipologia per prima cosa carico la mappa per la combobox
       // this.CompilaComboBoxMoneteUscite();
        FiltraItemsComboBoxMonete(MonetaUscita_ComboBox,MonetaUscita_ComboBox.getEditor().getItem().toString(),MonetaUscitaTipo_ComboBox,false);
        //come seconda cosa faccio il controllo che tutto sia compilato correttamente
        EvidenziaProblemi();
    }//GEN-LAST:event_MonetaUscitaTipo_ComboBoxItemStateChanged

    private void MonetaEntrataTipo_ComboBoxItemStateChanged(java.awt.event.ItemEvent evt) {//GEN-FIRST:event_MonetaEntrataTipo_ComboBoxItemStateChanged
        // TODO add your handling code here:
        //this.CompilaComboBoxMoneteEntrate();
        FiltraItemsComboBoxMonete(MonetaEntrata_ComboBox,MonetaEntrata_ComboBox.getEditor().getItem().toString(),MonetaEntrataTipo_ComboBox,false);
        EvidenziaProblemi();
    }//GEN-LAST:event_MonetaEntrataTipo_ComboBoxItemStateChanged

    private void Data_DatachooserPropertyChange(java.beans.PropertyChangeEvent evt) {//GEN-FIRST:event_Data_DatachooserPropertyChange
        // TODO add your handling code here:
        EvidenziaProblemi();
    }//GEN-LAST:event_Data_DatachooserPropertyChange

    private void Wallet_ComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Wallet_ComboBoxActionPerformed
        // TODO add your handling code here:
                //Se cambiano le proprietà di questo oggetto devo cambiare di conseguenza l'oggetto del dettaglio del wallet
        this.WalletDettaglio_ComboBox.removeAllItems();
        List<String> Dettagli = Mappa_Wallets_e_Dettagli.get(Wallet_ComboBox.getSelectedItem().toString());
        if (Dettagli != null) {
            this.WalletDettaglio_ComboBox.addItem("");
            for (String v : Dettagli) {
                this.WalletDettaglio_ComboBox.addItem(v);
            }
        }
        EvidenziaProblemi();
    }//GEN-LAST:event_Wallet_ComboBoxActionPerformed

    private void WalletDettaglio_ComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_WalletDettaglio_ComboBoxActionPerformed
        // TODO add your handling code here:
        EvidenziaProblemi();
    }//GEN-LAST:event_WalletDettaglio_ComboBoxActionPerformed

    private void Bottone_AnnullaActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_AnnullaActionPerformed
        // TODO add your handling code here:
        this.dispose();
    }//GEN-LAST:event_Bottone_AnnullaActionPerformed

    private void MonetaUscita_ComboBoxItemStateChanged(java.awt.event.ItemEvent evt) {//GEN-FIRST:event_MonetaUscita_ComboBoxItemStateChanged
        // TODO add your handling code here:
        EvidenziaProblemi();
    }//GEN-LAST:event_MonetaUscita_ComboBoxItemStateChanged

    private void MonetaEntrata_ComboBoxItemStateChanged(java.awt.event.ItemEvent evt) {//GEN-FIRST:event_MonetaEntrata_ComboBoxItemStateChanged
        // TODO add your handling code here:
        EvidenziaProblemi();
    }//GEN-LAST:event_MonetaEntrata_ComboBoxItemStateChanged

    private void Ora_ComboBoxItemStateChanged(java.awt.event.ItemEvent evt) {//GEN-FIRST:event_Ora_ComboBoxItemStateChanged
        // TODO add your handling code here:
        EvidenziaProblemi();
    }//GEN-LAST:event_Ora_ComboBoxItemStateChanged

    private void Minuto_ComboBoxItemStateChanged(java.awt.event.ItemEvent evt) {//GEN-FIRST:event_Minuto_ComboBoxItemStateChanged
        // TODO add your handling code here:
        EvidenziaProblemi();
    }//GEN-LAST:event_Minuto_ComboBoxItemStateChanged

    private void Bottone_ModificaPrezzoActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_ModificaPrezzoActionPerformed
        // TODO add your handling code here:

        if (ChiarisciQuantita() != NumeroDubbio.Esito.ANNULLATO && !EvidenziaProblemi()) {

            //Creo gli oggetti moneta
            Moneta MU = new Moneta();
            Moneta ME = new Moneta();
            MU.Moneta = this.MonetaU;
            MU.MonetaAddress = this.MonetaUAddress;
            MU.Qta = this.MonetaUQta;
            MU.Tipo = this.MonetaUTipo;
            ME.Moneta = this.MonetaE;
            ME.MonetaAddress = this.MonetaEAddress;
            ME.Qta = this.MonetaEQta;
            ME.Tipo = this.MonetaETipo;
            
            


            //Creo l'oggetto Infoprezzo
            BigDecimal PrezzoTot=BigDecimal.ZERO;
            if (Funzioni.isNumeric(this.ValoreTransazione, false)) {
               PrezzoTot=new BigDecimal(this.ValoreTransazione) ;
            }
            String Fonte = P_TextFonte.getText();
            String MonetaFonte = P_TextMoneta.getText();
            String PUnitario = P_TextPU.getText();
            String TimeSFonte = IstanteIso(P_TextTimeFonte.getText());
            BigDecimal BD_PUnitario = null;
            if (Funzioni.isNumeric(PUnitario, false)) {
                BD_PUnitario = new BigDecimal(PUnitario);
            }
            long l_TimeStampFonte = 0;
            if (TimeSFonte!=null&&!TimeSFonte.isBlank()) {
                TimeSFonte=TimeSFonte.replaceAll("XX", "00");
                l_TimeStampFonte = FunzioniDate.ConvertiDatainLongSecondo(TimeSFonte);
            }
            Prezzi.InfoPrezzo IPr = new Prezzi.InfoPrezzo(BD_PUnitario, Fonte, l_TimeStampFonte, PrezzoTot, null, MonetaFonte);

            String Ritorno[]=new String[2];
            //Oggetto 0 -> Prezzo
            //Oggetto 1 -> Token+"|"+TimeStamp+"|"+PrezzoU+"|"+Fonte;
            String Rete=ModificaMovimento ? Funzioni.TrovaReteDaID(MovimentoRiportato[0]) : null;
            Principale_PrezzoVista.Scelta Scelto = GUI_ModificaPrezzo.Chiedi(GUI_ModificaPrezzo.Attesa(this),
                    () -> Principale_PrezzoVista.DiMonete(Principale_PrezzoVista.Uso.MASCHERA, MU, ME, IPr, DataLong, Rete, null).Leggi(), this, "la ricerca dei prezzi");
            if (Scelto != null) {
                Ritorno[0]=Scelto.valore();
                Ritorno[1]=Scelto.riferimento();
            }

            //Ora elaboro i dati in ritorno
            //System.out.println(Ritorno[0]);
            if (Ritorno[0]!=null){
                //Ho il prezzo di ritorno
                if (Funzioni.isNumeric(Ritorno[0], false)){
                    ValoreTransazione_TextField.setText(Ritorno[0]);
                }else ValoreTransazione_TextField.setText("0.00");
            }
            if (Ritorno[1]!=null&&Ritorno[1].split("\\|",-1).length==4){
                //Ho i dettagli in ritorno
                Prezzi.InfoPrezzo IP=new Prezzi.InfoPrezzo(Ritorno[1]);
                if (IP.Fonte!=null) P_TextFonte.setText(IP.Fonte);else P_TextFonte.setText("");
                if (IP.Moneta!=null)P_TextMoneta.setText(IP.Moneta);else P_TextMoneta.setText("");
                if (IP.prezzoUnitario!=null)P_TextPU.setText(IP.prezzoUnitario.toPlainString());else P_TextPU.setText("");
                if (IP.timestamp!=0)P_TextTimeFonte.setText(FunzioniDate.DataItaliana(IP.RitornaStringData()));else P_TextTimeFonte.setText("");
                
            }
            
            //System.out.println(Ritorno[0]);
            
        }

 
    }//GEN-LAST:event_Bottone_ModificaPrezzoActionPerformed

    private void formWindowOpened(java.awt.event.WindowEvent evt) {//GEN-FIRST:event_formWindowOpened
        // TODO add your handling code here:
        Bottone_ModificaPrezzo.requestFocus();
        //Verifico se se è un movimento che è associato ad un altro movimento nel qual cosa avverto che per poter modificare il movimento bisogna 
        //prima eliminare le eventuali associazioni

        
    }//GEN-LAST:event_formWindowOpened

    private void Bottone_ImportaTransazioneActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_ImportaTransazioneActionPerformed
        //Wallet proposto: quello scelto nella maschera, se è un wallet DeFi ("indirizzo (RETE)")
        String wallet = null, rete = null;
        Object scelto = Wallet_ComboBox.getSelectedItem();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(\\S+) \\(([A-Za-z0-9]+)\\)$")
                .matcher(scelto == null ? "" : scelto.toString().trim());
        if (m.matches()) {
            wallet = m.group(1);
            rete = m.group(2);
        }
        //Movimenti importati: la maschera di inserimento non serve più, la tabella si aggiorna alla sua chiusura
        if (GUI_ImportaTransazione.Mostra(this, wallet, rete) > 0) dispose();
    }//GEN-LAST:event_Bottone_ImportaTransazioneActionPerformed

    private void jButton1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton1ActionPerformed
        // TODO add your handling code here:
        Wallet_ComboBox.setEnabled(true);
        WalletDettaglio_ComboBox.setEnabled(true);
        this.Data_Datachooser.setEnabled(true);
        this.MonetaEntrataAddress_TextField.setEnabled(true);
        this.MonetaUscitaAddress_TextField.setEnabled(true);
        this.MonetaEntrataQuantita_TextField.setEnabled(true);
        this.MonetaUscitaQuantita_TextField.setEnabled(true);
        this.MonetaEntrata_ComboBox.setEnabled(true);
        this.MonetaUscita_ComboBox.setEnabled(true);
        this.MonetaEntrataTipo_ComboBox.setEnabled(true);
        this.MonetaUscitaTipo_ComboBox.setEnabled(true);
        for (javax.swing.JToggleButton b : Tipo_Bottoni) b.setEnabled(true);
        jButton1.setVisible(false);
    }//GEN-LAST:event_jButton1ActionPerformed

    private void Bottone_PrezzoAutomaticoActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_PrezzoAutomaticoActionPerformed
        // TODO add your handling code here:
         if (ChiarisciQuantita() != NumeroDubbio.Esito.ANNULLATO && !EvidenziaProblemi()) {

            //Creo gli oggetti moneta
            Moneta MU = new Moneta();
            Moneta ME = new Moneta();
            MU.Moneta = this.MonetaU;
            MU.MonetaAddress = this.MonetaUAddress;
            MU.Qta = this.MonetaUQta;
            MU.Tipo = this.MonetaUTipo;
            ME.Moneta = this.MonetaE;
            ME.MonetaAddress = this.MonetaEAddress;
            ME.Qta = this.MonetaEQta;
            ME.Tipo = this.MonetaETipo;
            

            String Fonte = P_TextFonte.getText();


            Download progress = new Download();
            progress.MostraProgressAttesa("Scaricamento Prezzi", "Attendi scaricamento dei prezzi...");
            progress.setLocationRelativeTo(this);

            Prezzi.InfoPrezzo IPp[]=new Prezzi.InfoPrezzo[1];
            //Oggetto 0 -> Prezzo
            //Oggetto 1 -> Token+"|"+TimeStamp+"|"+PrezzoU+"|"+Fonte;

            progress.EseguiBloccante(new Runnable() {
                /** Recupera in background il prezzo della transazione tramite {@link Prezzi#DammiPrezzoInfoTransazione}. */
                public void run() {
                    String Rete=null;
                    if (ModificaMovimento) Rete=Funzioni.TrovaReteDaID(MovimentoRiportato[0]);
                    IPp[0]=Prezzi.DammiPrezzoInfoTransazione(MU, ME, DataLong, Rete, Fonte);
                }
            }, "il recupero del prezzo", this);
          
         
            
            
            
            //Ora elaboro i dati in ritorno
            //System.out.println(Ritorno[0]);
            if (IPp[0]!=null){
                //Ho il prezzo di ritorno
             /*   System.out.println(IPp[0].Fonte);
                System.out.println(IPp[0].Moneta);
                System.out.println(IPp[0].OggettoMoneta);
                System.out.println(IPp[0].Qta);
                System.out.println(IPp[0].prezzoQta);
                System.out.println(IPp[0].prezzoUnitario);
                System.out.println(IPp[0].timestamp);*/
                if (IPp[0].Fonte!=null) P_TextFonte.setText(IPp[0].Fonte);else P_TextFonte.setText("");
                if (IPp[0].Moneta!=null)P_TextMoneta.setText(IPp[0].Moneta);else P_TextMoneta.setText("");
                if (IPp[0].prezzoUnitario!=null)P_TextPU.setText(IPp[0].prezzoUnitario.toPlainString());else P_TextPU.setText("");
                if (IPp[0].timestamp!=0)P_TextTimeFonte.setText(FunzioniDate.DataItaliana(IPp[0].RitornaStringData()));else P_TextTimeFonte.setText("");
                if (IPp[0].prezzoQta!=null)ValoreTransazione_TextField.setText(IPp[0].prezzoQta.setScale(2,RoundingMode.HALF_UP).toPlainString());

            }
            else {
                Messaggi.WarningMessage("Operazione Annullata","Non è stato trovato nessun prezzo per l'operazione in maniera automatica<br> "
                                        + "Procedere con la modifica manuale", this);
                
                P_TextFonte.setText("Personalizzato");
                P_TextMoneta.setText("");
                P_TextPU.setText("");
                P_TextTimeFonte.setText("");

                
            }


                
                
          
            
            //System.out.println(Ritorno[0]);
            
        }
        
    }//GEN-LAST:event_Bottone_PrezzoAutomaticoActionPerformed

    private void Bottone_PrezzoManualeActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_PrezzoManualeActionPerformed
        // TODO add your handling code here:
         //Creo gli oggetti moneta
            Moneta MU = new Moneta();
            Moneta ME = new Moneta();
            MU.Moneta = this.MonetaU;
            MU.MonetaAddress = this.MonetaUAddress;
            MU.Qta = this.MonetaUQta;
            MU.Tipo = this.MonetaUTipo;
            ME.Moneta = this.MonetaE;
            ME.MonetaAddress = this.MonetaEAddress;
            ME.Qta = this.MonetaEQta;
            ME.Tipo = this.MonetaETipo;
            String PrezzoT=ValoreTransazione_TextField.getText();
            if (PrezzoT.isBlank())PrezzoT="0";
            String Rete=null;
            if (ModificaMovimento) Rete=Funzioni.TrovaReteDaID(MovimentoRiportato[0]);
            
        String ritPrz = Funzioni.GUIModificaPrezzo(this, MU, ME, PrezzoT, DataLong, Rete);
           
            if (ritPrz != null) {
                ValoreTransazione_TextField.setText(ritPrz);
                P_TextFonte.setText("Personalizzato");
                P_TextMoneta.setText("");
                P_TextPU.setText("");
                P_TextTimeFonte.setText("");
            }
    }//GEN-LAST:event_Bottone_PrezzoManualeActionPerformed

    /**
     * Le commissioni della maschera pronte da scrivere: a ogni riga senza valore cerca il prezzo (con la finestra di attesa), e se per
     * qualcuna non lo trova chiede se salvarla a zero. Non scrive niente.
     * @return le commissioni (anche nessuna), oppure {@code null} se l'utente rinuncia
     */
    private List<Principale_CommissioniManuali.Voce> RisolviCommissioni() {
        if (!Commissioni_Pannello.ChiarisciValori()) return null;
        List<Principale_CommissioniManuali.Voce> voci = new ArrayList<>();
        int senzaPrezzo = 0;
        for (GUI_CommissioniManuali.RigaCommissione r : Commissioni_Pannello.Righe()) {
            String valore = r.valore;
            String info40 = r.info40;
            if (valore.isBlank()) {
                Prezzi.InfoPrezzo ip = PrezzoCommissione(r.tipo, r.moneta, r.quantita);
                if (ip != null && ip.prezzoQta != null) {
                    valore = ip.prezzoQta.abs().setScale(2, RoundingMode.HALF_UP).toPlainString();
                    info40 = ip.Ritorna40();
                } else {
                    senzaPrezzo++;
                    valore = "0.00";
                    info40 = "";
                }
            }
            voci.add(new Principale_CommissioniManuali.Voce(r.tipo, r.moneta, r.quantita, valore, info40, AddressCommissione(r.tipo, r.moneta)));
        }
        if (senzaPrezzo > 0 && !Messaggi.ConfermaCommissioniSenzaPrezzo(this, senzaPrezzo)) return null;
        return voci;
    }

    /**
     * Scrive le commissioni preparate da {@link #RisolviCommissioni()} e le collega al movimento appena salvato. Il movimento principale
     * c'è già: se per qualche motivo le commissioni non si scrivono lo si dice, senza lasciar credere che sia andato tutto.
     */
    private void ScriviCommissioni() {
        if (CommissioniDaScrivere.isEmpty()) return;
        //Nel caso a ID invariato (modifica sul posto) IDNuovo non viene scritto: il movimento è quello riportato
        String idPrincipale = ModificaMovimento && IDNuovo.isEmpty() ? MovimentoRiportato[0] : IDNuovo;
        String[] principale = MappaCryptoWallet.get(idPrincipale);
        if (principale == null || Principale_CommissioniManuali.Scrivi(MappaCryptoWallet, principale, CommissioniDaScrivere) == null) {
            Messaggi.WarningMessage("Commissioni non scritte", "Il movimento è stato salvato ma le commissioni no.<br>"
                    + "Inseriscile con un nuovo movimento e collegale dalla tabella.", this);
        }
    }

    /** Quantità senza segno, mai con {@code replace("-","")}: toglierebbe anche il meno dell'esponente ({@code 1.5E-8}, bug M7). */
    static String QtaSenzaSegno(String Qta) {
        try {
            return new BigDecimal(Qta.trim()).abs().toPlainString();
        } catch (NumberFormatException | NullPointerException ex) {
            return Qta == null ? "" : (Qta.trim().startsWith("-") ? Qta.trim().substring(1) : Qta.trim());
        }
    }

    /** In modifica: elenca le commissioni già collegate al movimento, che qui si possono solo vedere. */
    private void MostraCommissioniEsistenti(String[] riga) {
        String chiave = CommissioniCollegate.Chiave(riga);
        if (chiave.isEmpty() || CommissioniCollegate.isCommissione(riga)) return;
        StringBuilder t = new StringBuilder("<html>Già collegate a questo movimento:");
        int n = 0;
        for (String id : CommissioniCollegate.Membri(chiave)) {
            String[] c = MappaCryptoWallet.get(id);
            if (c == null || !CommissioniCollegate.isCommissione(c)) continue;
            n++;
            t.append("<br>").append(QtaSenzaSegno(c[10]).replace("<", "&lt;")).append(" ").append(c[8].replace("<", "&lt;"))
                    .append(" (").append(c[15]).append(" euro)");
        }
        if (n == 0) return;
        Commissioni_Esistenti.setText(t.append("</html>").toString());
        Commissioni_Esistenti.setVisible(true);
    }

    /**
     * Dopo "Salva e nuovo": svuota ciò che riguarda il movimento appena scritto e tiene data, ora, wallet e tipo di operazione, che di
     * solito valgono anche per il successivo. La lista delle monete si rifà, perché il movimento salvato può averne portata una nuova.
     */
    private void PreparaNuovoInserimento() {
        MovimentoRiportato = new String[Importazioni.ColonneTabella];
        MonetaUscita_ComboBox.setSelectedItem("");
        MonetaEntrata_ComboBox.setSelectedItem("");
        MonetaUscitaQuantita_TextField.setText("");
        MonetaEntrataQuantita_TextField.setText("");
        MonetaUscitaAddress_TextField.setText("");
        MonetaEntrataAddress_TextField.setText("");
        ValoreTransazione_TextField.setText("0.00");
        P_TextFonte.setText("");
        P_TextMoneta.setText("");
        P_TextPU.setText("");
        P_TextTimeFonte.setText("");
        Note_TextArea.setText("");
        ID_TextField.setText("");
        Commissioni_Pannello.Svuota();
        CreaMappeXComboBox();
        EvidenziaProblemi();
        Riepilogo_Label.setForeground(javax.swing.UIManager.getColor("Label.foreground"));
        Riepilogo_Label.setText("Movimento salvato. Compila il successivo");
        MonetaUscitaQuantita_TextField.requestFocusInWindow();
    }

    private void CompilaComboBoxWallet(){
        this.Wallet_ComboBox.removeAllItems();
        this.Wallet_ComboBox.addItem("");
        for (String v : Mappa_Wallets_e_Dettagli.keySet()) {
              this.Wallet_ComboBox.addItem(v);
          }
    }
    
    /**
     * L'istante della fonte del prezzo com'è nel movimento ({@code yyyy-MM-dd ...}): il campo lo mostra in formato italiano, e quello che
     * si salva si legge dal campo. Chi rilegge {@code P_TextTimeFonte} passa da qui, o l'istante si perde.
     */
    static String IstanteIso(String mostrato) {
        return mostrato == null ? null : mostrato.replaceAll("\\b(\\d{2})/(\\d{2})/(\\d{4})\\b", "$3-$2-$1");
    }

    private String CompilaRiga40(){
    String TimeFonte=Prezzi.InfoPrezzo.ConvertiDataATimestamp(IstanteIso(P_TextTimeFonte.getText()));
        if (TimeFonte==null)TimeFonte="";  
        String Riga40="";
        if (!(P_TextMoneta.getText()+TimeFonte+P_TextPU.getText()+P_TextFonte.getText()).isBlank())
        {
            Riga40=(P_TextMoneta.getText()+"|"+TimeFonte+"|"+P_TextPU.getText()+"|"+P_TextFonte.getText());
        }
        return Riga40;
        
    }

    /**
     * Persiste il movimento crypto nella mappa in memoria ({@link Principale#MappaCryptoWallet}).
     *
     * <p>Il metodo è il punto di scrittura finale: viene chiamato da {@link #ScritturaDati(String)}
     * dopo che {@link #EvidenziaProblemi()} ha già validato i campi GUI e
     * {@link #CalcolaID()} ha prodotto l'ID da usare.</p>
     *
     * <p>Gestisce tre scenari distinti in base al flag {@link #ModificaMovimento} e al confronto
     * tra l'ID del vecchio movimento ({@code MovimentoRiportato[0]}) e l'ID ricalcolato ({@code ID}):</p>
     *
     * <ol>
     *   <li><b>Modifica in-place (ID invariato)</b> — wallet, monete e tipi non sono cambiati:
     *       solo prezzo, note e quantità vengono aggiornati direttamente sull'array già presente
     *       in {@code MappaCryptoWallet}, senza rimuovere né reinserire la entry.
     *       Il nome esteso (RT[6]) viene preservato dal vecchio movimento se i simboli non sono cambiati.</li>
     *
     *   <li><b>Modifica con nuovo ID</b> — wallet, monete o tipi sono cambiati e quindi l'ID ricalcolato
     *       differisce da quello originale. Il metodo:
     *       <ul>
     *         <li>Blocca i movimenti di tipo AU (automatici): per questi è consentito variare solo prezzo e note.</li>
     *         <li>Chiede conferma all'utente tramite dialog prima di procedere.</li>
     *         <li>Rimuove il vecchio movimento tramite {@link Funzioni#RimuoviMovimentazioneXID(String)}.</li>
     *         <li>Per i tipi RW/CM/AC/VC conserva la descrizione verbosa del vecchio movimento (RT[5]);
     *             per i TI forza la stringa "TRASFERIMENTO INTERNO".</li>
     *         <li>Garantisce l'univocità dell'ID con {@link MovimentiCrypto#getIDUnivoco}: se l'ID calcolato
     *             è ancora occupato (raro, possibile se coincide con un terzo movimento), incrementa
     *             il quarto campo finché trova uno libero, senza bloccare né avvisare l'utente.</li>
     *         <li>Costruisce il nuovo array tramite {@link MovimentiCrypto#creaMovimento}, passando le
     *             Monete con NomeEsteso preservato dal vecchio movimento quando il simbolo non è cambiato.</li>
     *         <li>Reintegra manualmente i campi che {@code creaMovimento} non popola: RT[2] (progressivo),
     *             RT[14], RT[23], RT[30], RT[31], copiandoli dal vecchio movimento.</li>
     *       </ul>
     *   </li>
     *
     *   <li><b>Nuovo movimento</b> ({@code ModificaMovimento == false}) — nessun vecchio movimento da
     *       gestire. Il movimento viene costruito ex-novo tramite {@link MovimentiCrypto#creaMovimento}
     *       e inserito in mappa con RT[2] fissato a "1 di 1".</li>
     * </ol>
     *
     * <p><b>Gestione del prezzo zero:</b> se {@code ValoreTransazione} vale "0.00" l'utente viene
     * interrogato per confermare esplicitamente l'assenza di prezzo. Solo dopo conferma
     * {@code MovimentoValorizzato} è {@code true} e RT[32] risulterà "SI"; in caso di rifiuto il
     * metodo restituisce {@code false} senza scrivere nulla.</p>
     *
     * <p><b>Override post-creaMovimento:</b> RT[40] (info prezzo/fonte composita calcolata dalla GUI
     * tramite {@link #CompilaRiga40()}) e RT[32] (flag valorizzazione) vengono sempre sovrascritti
     * dopo la chiamata a {@code creaMovimento}, poiché quest'ultimo imposta solo una fonte semplice
     * mentre la GUI può avere un'info strutturata con moneta, timestamp, prezzo unitario e fonte.</p>
     *
     * <p>Al termine, il campo {@link #IDNuovo} contiene l'ID effettivamente scritto in mappa,
     * che può differire dal parametro {@code ID} se è stato necessario generare un ID univoco.</p>
     *
     * @param ID  ID del movimento calcolato da {@link #CalcolaID()}, nel formato
     *            {@code yyyyMMddHHmmss_Wallet_nnn_nnn_TIPO}. Può essere ri-assegnato internamente
     *            se è necessario generare un ID univoco tramite {@link MovimentiCrypto#getIDUnivoco}.
     * @return {@code true} se il movimento è stato scritto correttamente in {@code MappaCryptoWallet};
     *         {@code false} se l'utente ha annullato, se il movimento è di tipo AU (automatico) in
     *         modalità modifica con ID diverso, o se si è verificato un errore di generazione ID.
     */
    private boolean ScriviMovimento(String ID) {

        // ── Lettura info prezzo dalla GUI (moneta fonte, timestamp, prezzo unitario, fonte) ──────
        String Riga40 = CompilaRiga40();
        
        // ── Normalizzazione Note (rimozione separatori CSV e conversione newline per HTML) ───────
        String Note = this.Note_TextArea.getText().replace(";", " ").replace("\n", "<br>");

        // ── Normalizzazione valore transazione a 2 decimali fissi ───────────────────────────────
        ValoreTransazione = new BigDecimal(ValoreTransazione).setScale(2, RoundingMode.HALF_UP).toString();

        // ── Forzo il segno delle quantità: MonetaUQta (uscita) deve essere negativa,
        //    MonetaEQta (entrata) deve essere positiva ──────────────────────────────────────────
        MonetaUQta = QtaSenzaSegno(MonetaUQta);
        if (Funzioni.isNumeric(MonetaUQta, false) && !MonetaUQta.equalsIgnoreCase("0")) {
            MonetaUQta = "-" + MonetaUQta;
        }
        MonetaEQta = QtaSenzaSegno(MonetaEQta);

        boolean MovimentoValorizzato = false;

        // ── Calcolo stringa data nel formato atteso da creaMovimento ("yyyy-MM-dd HH:mm") ────────
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd ");
        String Data = f.format(Data_Datachooser.getDate())
                + Ora_ComboBox.getSelectedItem().toString() + ":"
                + Minuto_ComboBox.getSelectedItem().toString();

        // ── Tipo transazione calcolato dalle tipologie di MonetaU/E (es. "ACQUISTO CRIPTO") ─────
        String TipoTransazione = Importazioni.RitornaTipologiaTransazione(MonetaUTipo, MonetaETipo, 1);

      /*  String Rete = Funzioni.TrovaReteDaID(ID);
        if (ModificaMovimento&&Rete==null) Rete=Funzioni.TrovaReteDaIMovimento(MovimentoRiportato);*/

        // ── Gestione prezzo zero: se il valore è 0.00 chiedo conferma esplicita all'utente ──────
        // Se il prezzo è diverso da zero, il movimento è automaticamente considerato valorizzato.
        if (ValoreTransazione.equals("0.00")) {
            // Costruisco temporaneamente gli oggetti Moneta per futuri controlli prezzo
            // (la logica di ricerca automatica del prezzo è attualmente commentata qui sotto)
            Moneta MU ;
            Moneta ME ;
            if (!MonetaU.isEmpty()) {
                MU = new Moneta();
                MU.Moneta = this.MonetaU;
                MU.MonetaAddress = this.MonetaUAddress;
                MU.Qta = this.MonetaUQta;
                MU.Tipo = this.MonetaUTipo;
            }
            if (!MonetaE.isEmpty()) {
                ME = new Moneta();
                ME.Moneta = this.MonetaE;
                ME.MonetaAddress = this.MonetaEAddress;
                ME.Qta = this.MonetaEQta;
                ME.Tipo = this.MonetaETipo;
            }
           // long dataLong = FunzioniDate.ConvertiDatainLongMinuto(Data);
           // String Prezzo = Prezzi.DammiPrezzoTransazione(MU, ME, dataLong, null, true, 15, Rete,"");

            // Leggo il valore dal campo testo (già validato da EvidenziaProblemi)
            String Prezzo = ValoreTransazione_TextField.getText();
            if (Prezzo.equals("0.00")) {
                // Il prezzo è effettivamente zero: chiedo conferma all'utente
                if (Messaggi.ConfermaMovimentoSenzaPrezzo(this)) MovimentoValorizzato = true;
                else {
                    Messaggi.WarningMessage("Operazione Annullata", "", this);
                    return false;
                }
            } else {
                // Il campo testo ha un valore diverso da zero: valorizzo comunque
                MovimentoValorizzato = true;
            }
        } else {
            // Prezzo diverso da zero: movimento valorizzato senza necessità di conferma
            MovimentoValorizzato = true;
        }

        // ── Normalizzo a stringa vuota i tipi null (creaMovimento li gestisce come blank) ───────
        if (MonetaETipo == null) MonetaETipo = "";
        if (MonetaUTipo == null) MonetaUTipo = "";
        
        // ════════════════════════════════════════════════════════════════════════════════════════
        // CASO A — MODIFICA DI UN MOVIMENTO ESISTENTE (ModificaMovimento == true)
        // ════════════════════════════════════════════════════════════════════════════════════════
        if (ModificaMovimento) {
            //Generato o collegato: solo prezzo e note, sul posto, qualunque cosa dicano gli altri campi
            if (SoloPrezzoENote) {
                ScriviSoloPrezzoENote(MovimentoRiportato, ValoreTransazione, Note, MovimentoValorizzato, Riga40);
                return true;
            }
            String IDtsOri[] = MovimentoRiportato[0].split("_"); // campi dell'ID originale
            String IDts[]    = ID.split("_");                    // campi dell'ID ricalcolato dalla GUI

            // ── Tentativo di conservare l'ID originale ────────────────────────────────────────
            // Se wallet, monete e tipi non sono cambiati, ricostruisco l'ID tenendo i campi
            // identificativi (wallet, progressivi, tipo) dell'originale e aggiornando solo il
            // timestamp (primo campo) con quello nuovo da GUI. Questo evita di considerare
            // "diverso" un movimento in cui è cambiata solo la data/ora.
            // String IDTemp="";
            if (MovimentoRiportato[3].equals(Wallet) && MovimentoRiportato[4].equals(WalletDettaglio)
                    && MonetaU.trim().equals(MovimentoRiportato[8]) && MonetaE.trim().equals(MovimentoRiportato[11])
                    && MonetaUTipo.trim().equals(MovimentoRiportato[9]) && MonetaETipo.trim().equals(MovimentoRiportato[12])) {
                // Ricostruisco: timestamp nuovo + campi wallet/progressivo/tipo dall'originale
                ID = IDts[0] + "_" + IDtsOri[1] + "_" + IDtsOri[2] + "_" + IDtsOri[3] + "_" + IDtsOri[4];
            }

            // ── CASO A1: ID invariato → aggiornamento in-place sull'array già in mappa ─────────
            // L'ID coincide con quello originale: nessuna rimozione né reinserzione.
            // Aggiorno direttamente i campi dell'array MovimentoRiportato che è già referenziato
            // da MappaCryptoWallet, quindi la mappa riflette immediatamente le modifiche.
            if (MovimentoRiportato[0].equals(ID)) {
                            // Storico: lo snapshot va preso QUI, prima delle assegnazioni sotto.
                            // MovimentoRiportato È l'array vivo dentro MappaCryptoWallet (assegnato per
                            // riferimento da CompilaCampidaID), quindi subito dopo sarebbe già mutato e
                            // la "versione precedente" non esisterebbe più da nessuna parte.
                            // L'ID non cambia, quindi la voce ha IdVecchio == IdNuovo ed è marcata
                            // ModificaInPlace, che qui è solo un'etichetta per il visualizzatore.
                            // Il lignaggio si timbra PRIMA dello snapshot, così anche la versione
                            // salvata porta la stessa chiave della catena: è ciò che permette di
                            // ritrovare questa modifica anche dopo che un'altra avrà cambiato l'ID.
                            String LignaggioInPlace = MovimentiStorico.AssicuraLignaggio(MovimentoRiportato);
                            MovimentiStorico.AccodaModifica(LignaggioInPlace, MovimentoRiportato[0],
                                    MovimentoRiportato[0], Importazioni.SerializzaRiga(MovimentoRiportato),
                                    MovimentiStorico.OP_IN_PLACE);

                            // Prezzo e note: sempre aggiornati
                            MovimentoRiportato[15] = ValoreTransazione;
                            MovimentoRiportato[21] = Note;

                            // Nome visualizzato (RT[6]): preservo il NomeEsteso se il simbolo non è cambiato,
                            // altrimenti uso il simbolo grezzo (es. "BTC -> EUR")
                            String VecchioMov[]=MovimentoRiportato[6].split("->",-1);
                            if (VecchioMov.length==2){
                                String mu=MonetaU;
                                if (MovimentoRiportato[8].equals(MonetaU))mu=VecchioMov[0].trim(); // NomeEsteso uscita
                                //else MovimentoRiportato[25]="";
                                String me=MonetaE;
                                if (MovimentoRiportato[11].equals(MonetaE))me=VecchioMov[1].trim(); // NomeEsteso entrata
                                //else MovimentoRiportato[27]="";
                                MovimentoRiportato[6] = (mu + " -> " + me).trim();
                            }
                            //MovimentoRiportato[6] = (MonetaU + " -> " + MonetaE).trim();

                            // Aggiorno simboli, tipi, quantità e indirizzi
                            MovimentoRiportato[8] = MonetaU;
                            MovimentoRiportato[9] = MonetaUTipo;
                            MovimentoRiportato[10] = MonetaUQta;
                            MovimentoRiportato[11] = MonetaE;
                            MovimentoRiportato[12] = MonetaETipo;
                            MovimentoRiportato[13] = MonetaEQta;
                            MovimentoRiportato[26] = MonetaUAddress;
                            MovimentoRiportato[28] = MonetaEAddress;

                            // Flag valorizzazione e info prezzo strutturata dalla GUI
                            if (MovimentoValorizzato) {
                                MovimentoRiportato[32] = "SI";
                            }
                            MovimentoRiportato[40] = Riga40;
             }              
             
            // ── CASO A2: ID diverso → rimozione del vecchio + creazione di uno nuovo ───────────────
            // Wallet, monete o tipi sono cambiati: l'ID ricalcolato differisce dall'originale.
            else{

                // Blocco: i movimenti automatici (AU) non possono essere strutturalmente modificati;
                // per questi è consentito variare solo prezzo e note (gestito nel Caso A1 in-place)
                if (MovimentoRiportato[22].equalsIgnoreCase("AU")) {
                    Messaggi.WarningMessage("Modifica su movimento automatico", "Attenzione!<br>"
                            + "Su questo tipo di movimento è consentito variare solamente Prezzo e Note<br>"
                            + "La modifica non può essere fatta", this);
                    return false;
                }

                // Chiedo conferma: la modifica strutturale ricalcola l'ID ed elimina le associazioni
                String Messaggio = "Attenzione!<br> "
                        + "Il movimento ha subito variazioni di stato per cui verrà ricalcolato l'id ed eliminate le eventuali associazioni già fatte.<br>"
                        + "Si vuole Proseguire?";
                AppDialog.DialogResult result = AppDialog.builder(this)
                    .windowTitle("Ricalcolo ID ed eliminazione movimenti associati")
                    .bodyTitle("Ricalcolo ID ed eliminazione movimenti associati")
                    .showTitleInBody(false)
                    .theme()
                    .type(AppDialog.DialogType.WARNING)
                    .message("")
                    .details(Messaggio)
                    .action(AppDialog.DialogAction.builder("cancel", "Annulla")
                            .role(AppDialog.ActionRole.SECONDARY)
                            .build())
                    .action(AppDialog.DialogAction.builder("si", "Ricalcola ed elimina associazioni")
                            .role(AppDialog.ActionRole.DANGER)
                            .build())
                    .showDialog();

                if(result != null && result.isAction("si")){

                            // Storico: ID e riga vanno catturati ORA, prima della rimozione.
                            // RimuoviMovimentazioneXID, se il movimento è abbinato, muta l'array in place
                            // (azzera [18]/[19]/[20]/[31] e può riscrivere [0] negli scambi differiti)
                            // prima di toglierlo dalla mappa. Nota: essendo la cattura fatta qui, la riga
                            // salvata è lo stato al momento della conferma — non quello "mai toccato":
                            // Funzione_ModificaMovimento può già aver sciolto il gruppo aprendo il dialogo.
                            // Il lignaggio va timbrato sul movimento vecchio PRIMA di serializzarlo: il
                            // ciclo di ricopia più sotto (blocklist) lo porta poi sul movimento nuovo,
                            // che è il modo in cui la catena sopravvive al cambio di ID.
                            String LignaggioStorico = MovimentiStorico.AssicuraLignaggio(MovimentoRiportato);
                            String IDVecchioStorico = MovimentoRiportato[0];
                            String RigaOriginaleStorico = Importazioni.SerializzaRiga(MovimentoRiportato);

                            // Rimozione del vecchio movimento dalla mappa (e dai DB collegati se presenti)
                            Funzioni.RimuoviMovimentazioneXID(MovimentoRiportato[0]);

                            // ── Correzione del TipoTransazione in base al tipo codificato nell'ID ───────
                            // Per alcuni tipi (RW, CM, AC, VC) il tipo descrittivo deve essere preservato
                            // dal vecchio movimento perché potrebbe essere più specifico di quello ricalcolato.
                            // Per TI (Trasferimento Interno) forzo la stringa canonica.
                            String splitID[] = ID.split("_");
                            if (splitID[4].equalsIgnoreCase("RW")
                                    ||
                                    splitID[4].equalsIgnoreCase("CM")
                                    ||
                                    splitID[4].equalsIgnoreCase("AC")
                                    ||
                                    splitID[4].equalsIgnoreCase("VC")
                                    ) {
                                TipoTransazione = MovimentoRiportato[5];
                            }

                         /*   if (splitID[4].equalsIgnoreCase("CM")) {
                                TipoTransazione = MovimentoRiportato[5];
                            }*/

                            if (splitID[4].equalsIgnoreCase("TI")) {
                                //Il giroconto del margine dei derivati tiene la sua descrizione (versamento o rientro)
                                TipoTransazione = Derivati.IsCampo5Margine(MovimentoRiportato[5]) ? MovimentoRiportato[5] : "TRASFERIMENTO INTERNO";
                            }

                            // ── Garanzia univocità ID ─────────────────────────────────────────────────
                            // Dopo la rimozione del vecchio, l'ID calcolato potrebbe essere ancora occupato
                            // da un terzo movimento (raro ma possibile). In tal caso incrementa il quarto
                            // campo dell'ID finché trova uno libero, senza bloccare né avvisare l'utente.
                           // System.out.println(ID);
                            ID = MovimentiCrypto.getIDUnivoco(MappaCryptoWallet, ID);
                            if (ID == null) {
                                Messaggi.WarningMessage("Errore generazione ID", "Impossibile generare un ID univoco per il nuovo movimento", this);
                                return false;
                            }

                            // ── Costruzione oggetti Moneta per creaMovimento ──────────────────────────
                            // MonetaUQta è già negativa (uscita) e MonetaEQta è già positiva (entrata):
                            // creaMovimento determina quale sia OUT e quale IN dal segno della quantità.
                            // NomeEsteso viene preservato dal vecchio movimento se il simbolo non è cambiato
                            // (es. se BTC era "Bitcoin" rimane "Bitcoin" nel nuovo movimento).
                            Moneta MOU = null;
                            if (!MonetaU.isBlank()) {
                                MOU = new Moneta();
                                MOU.Moneta = MonetaU;
                                MOU.Qta    = MonetaUQta;
                                MOU.Tipo   = MonetaUTipo;
                                MOU.MonetaAddress = MonetaUAddress;
                                if (MovimentoRiportato[25] != null && !MovimentoRiportato[25].isBlank() && MonetaU.trim().equals(MovimentoRiportato[8].trim()))
                                    MOU.NomeEsteso = MovimentoRiportato[25];
                            }
                            Moneta MIN = null;
                            if (!MonetaE.isBlank()) {
                                MIN = new Moneta();
                                MIN.Moneta = MonetaE;
                                MIN.Qta    = MonetaEQta;
                                MIN.Tipo   = MonetaETipo;
                                MIN.MonetaAddress = MonetaEAddress;
                                if (MovimentoRiportato[27] != null && !MovimentoRiportato[27].isBlank() && MonetaE.trim().equals(MovimentoRiportato[11].trim()))
                                    MIN.NomeEsteso = MovimentoRiportato[27];
                            }

                            // Timestamp al secondo: estratto dall'ID (primo campo yyyyMMddHHmmss).
                            // Passare IDMovimento a creaMovimento causa l'override interno del Timestamp
                            // con quello estratto dall'ID stesso; lo passiamo esplicitamente per coerenza.
                            long TimestampMod = FunzioniDate.ConvertiDataIDinLong(ID.split("_")[0]);

                            // ── Creazione del nuovo array movimento tramite la funzione centralizzata ──
                            // creaMovimento gestisce: normalizzazione nomi, calcolo tipo, gestione prezzi,
                            // costruzione ID, riempimento campi vuoti. Passiamo IDMovimento=ID affinché
                            // l'ID prodotto mantenga i quattro campi già calcolati e aggiorni solo il codice
                            // tipo finale (quinto campo) in base alle monete reali.
                            String RT[] = MovimentiCrypto.creaMovimento(
                                MOU, MIN,
                                Wallet, WalletDettaglio,
                                TimestampMod,
                                ValoreTransazione, null,    // null = nessuna fonte passata (verrà sovrascritta sotto)
                                1, 1,                       // progressivi di default (ignorati quando IDMovimento != null)
                                ID,                         // IDMovimento: forza i primi 4 campi dell'ID
                                Note,
                                "M",                        // movimento Manuale
                                MovimentoRiportato[24],     // hash transazione originale (RT[24])
                                TipoTransazione,
                                null                        // IdentificazioneID: null → usa il nome del wallet
                            );

                            // ── Reintegro i campi non popolati da creaMovimento ───────────────────────
                            // Prima si ricopiavano a mano solo 5 campi (2,14,23,30,31) e si perdevano in
                            // silenzio la causale originale (7), gli address di provenienza/destinazione
                            // (36/37), la fonte dati (39) e soprattutto il documento di origine (41):
                            // è il bug M10. Ora il criterio è rovesciato — si copia tutto tranne ciò che
                            // decide il chiamante o che ricalcola il motore — con la stessa blocklist
                            // usata da Trasla Orario, così i due punti non possono più divergere.
                            // Effetto collaterale voluto: il 31 (data fine trasferimento, scritta dal
                            // motore) non viene più riportato stantio, perché è nella blocklist.
                            for (int Campo = 0; Campo < RT.length && Campo < MovimentoRiportato.length; Campo++) {
                                if (!MovimentiCrypto.CampiNonCopiabiliVerbatim.contains(Campo))
                                    RT[Campo] = MovimentoRiportato[Campo];
                            }

                            // ── Override info prezzo/fonte con i valori della GUI ─────────────────────
                            // creaMovimento imposta RT[40] con una fonte semplice ("|||NomeFonte"), mentre
                            // la GUI può avere un'info strutturata "Moneta|Timestamp|PrezzoUnitario|Fonte".
                            // Sovrascriviamo sempre con Riga40 per garantire coerenza con quanto mostrato
                            // all'utente. Stessa cosa per RT[32] se il movimento non è valorizzato.
                            RT[40] = Riga40;
                            if (!MovimentoValorizzato) RT[32] = "NO";

                            MappaCryptoWallet.put(RT[0], RT);
                            IDNuovo = RT[0];

                            // Storico: solo accodamento in memoria, nessuna scrittura sul database. La
                            // modifica è provvisoria finché l'utente non salva i movimenti, e lo storico
                            // deve seguire esattamente lo stesso destino della modifica che descrive.
                            MovimentiStorico.AccodaModifica(LignaggioStorico, RT[0], IDVecchioStorico,
                                    RigaOriginaleStorico, "ModificaMovimento");
                            return true;

                        } else {
                            Messaggi.WarningMessage("Operazione Annullata", "", this);
                            return false;
                        }
        }

        // ════════════════════════════════════════════════════════════════════════════════════════
        // CASO B — NUOVO MOVIMENTO (ModificaMovimento == false)
        // ════════════════════════════════════════════════════════════════════════════════════════
        } else {
            // Nessun vecchio movimento da gestire: costruisco il nuovo ex-novo

                            // ── Costruzione oggetti Moneta per creaMovimento ──────────────────────────────────
                            // Non c'è un vecchio movimento da cui ereditare NomeEsteso: i nuovi movimenti manuali
                            // usano solo il simbolo grezzo inserito dall'utente nella GUI.
                            Moneta MOU_N = null;
                            if (!MonetaU.isBlank()) {
                                MOU_N = new Moneta();
                                MOU_N.Moneta = MonetaU;
                                MOU_N.Qta    = MonetaUQta;
                                MOU_N.Tipo   = MonetaUTipo;
                                MOU_N.MonetaAddress = MonetaUAddress;
                            }
                            Moneta MIN_N = null;
                            if (!MonetaE.isBlank()) {
                                MIN_N = new Moneta();
                                MIN_N.Moneta = MonetaE;
                                MIN_N.Qta    = MonetaEQta;
                                MIN_N.Tipo   = MonetaETipo;
                                MIN_N.MonetaAddress = MonetaEAddress;
                            }

                            // Timestamp al secondo estratto dall'ID calcolato da CalcolaID() (primo campo yyyyMMddHHmmss)
                            long TimestampNew = FunzioniDate.ConvertiDataIDinLong(ID.split("_")[0]);

                            // ── Creazione del nuovo array movimento ───────────────────────────────────────────
                            // IDMovimento=ID forza creaMovimento a usare i primi 4 campi calcolati da CalcolaID()
                            // e ad aggiornare solo il codice tipo in base alle monete effettive.
                            String RT[] = MovimentiCrypto.creaMovimento(
                                MOU_N, MIN_N,
                                Wallet, WalletDettaglio,
                                TimestampNew,
                                ValoreTransazione, null,    // null = nessuna fonte passata (verrà sovrascritta sotto)
                                1, 1,                       // progressivi di default (ignorati quando IDMovimento != null)
                                ID,                         // IDMovimento: forza i primi 4 campi dell'ID
                                Note,
                                "M",                        // movimento Manuale
                                "",                         // nessun hash di transazione per movimenti manuali
                                TipoTransazione,
                                null                        // IdentificazioneID: null → usa il nome del wallet
                            );


                            // Override info prezzo/fonte con i valori della GUI (vedi spiegazione nel Caso A2)
                            RT[40] = Riga40;
                            if (!MovimentoValorizzato) RT[32] = "NO";

                            MappaCryptoWallet.put(RT[0], RT);
                            IDNuovo = RT[0];
        }

        return true;
    }
    
    /** Le quantità si tengono con il punto. La virgola si ricorda finché la parte intera resta quella. */
    private void PuntoPerVirgola(javax.swing.JTextField campo, int lato) {
        String t = campo.getText();
        if (t.contains(",")) ConVirgola[lato] = t.substring(0, t.indexOf(',')) + ".";
        else if (ConVirgola[lato] != null && !t.startsWith(ConVirgola[lato])) ConVirgola[lato] = null;
        campo.setText(t.replace(",", "."));
    }

    /**
     * Una quantità che si può leggere in due modi ({@link FormatoNumeri#Dubbio}) si chiede solo se è in valuta: per le cripto tre decimali sono normali.
     *
     * @param conVirgola l'utente ha scritto la virgola, che separa solo i decimali
     * @param diPartenza le quantità che c'erano già
     */
    static boolean QuantitaDaChiedere(String testo, Object tipo, boolean conVirgola, java.util.Set<String> diPartenza) {
        return tipo != null && "FIAT".equalsIgnoreCase(tipo.toString()) && !conVirgola && !diPartenza.contains(testo) && FormatoNumeri.Dubbio(testo);
    }

    /** Chiede le quantità in valuta scritte dall'utente che si possono leggere in due modi. */
    private NumeroDubbio.Esito ChiarisciQuantita() {
        javax.swing.JTextField[] campi = {MonetaUscitaQuantita_TextField, MonetaEntrataQuantita_TextField};
        Object[] tipi = {MonetaUscitaTipo_ComboBox.getSelectedItem(), MonetaEntrataTipo_ComboBox.getSelectedItem()};
        NumeroDubbio.Esito esito = NumeroDubbio.Esito.COME_LETTO;
        for (int i = 0; i < campi.length; i++) {
            if (!campi[i].isEnabled() || !QuantitaDaChiedere(campi[i].getText(), tipi[i], ConVirgola[i] != null, QtaDiPartenza)) continue;
            NumeroDubbio.Esito e = NumeroDubbio.Chiarisci(campi[i], false, this);
            if (e == NumeroDubbio.Esito.ANNULLATO) return e;
            if (e == NumeroDubbio.Esito.CAMBIATO) esito = e;
        }
        EvidenziaProblemi();
        return esito;
    }

    private boolean EvidenziaProblemi() {                                           
        // TODO add your handling code here:
       // System.out.println(Data_Datachooser.getDate());

       //Se non è compilato il campo prezzo lo valorizzo a zero
       
       if (ValoreTransazione_TextField.getText().isBlank())ValoreTransazione_TextField.setText("0.00");
        //per prima cosa sostituisco le virgole con i punti nei campi numerici
        PuntoPerVirgola(MonetaUscitaQuantita_TextField, 0);
        //MonetaUscita_TextField.setText(MonetaUscita_TextField.getText().toUpperCase().replace(";", ""));
        PuntoPerVirgola(MonetaEntrataQuantita_TextField, 1);
        //MonetaEntrata_TextField.setText(MonetaEntrata_TextField.getText().toUpperCase().replace(";", ""));
        ValoreTransazione_TextField.setText(ValoreTransazione_TextField.getText().replace(",", "."));
        
        //adesso leggo tutti gli oggetti e li metto in stringhe
        Date Data=this.Data_Datachooser.getDate();
        //String MonetaU=this.MonetaUscita_TextField.getText().trim();
        if (MonetaUscita_ComboBox.getSelectedItem()!=null)MonetaU=this.MonetaUscita_ComboBox.getSelectedItem().toString().replace(";", "").replace(",", "").trim();
        MonetaUQta=this.MonetaUscitaQuantita_TextField.getText().trim();
        MonetaUTipo=this.MonetaUscitaTipo_ComboBox.getSelectedItem().toString();
        MonetaUAddress=this.MonetaUscitaAddress_TextField.getText().trim();
        MonetaEAddress=this.MonetaEntrataAddress_TextField.getText().trim();
        //String MonetaE=this.MonetaEntrata_TextField.getText().trim();
        if (MonetaEntrata_ComboBox.getSelectedItem()!=null)MonetaE=this.MonetaEntrata_ComboBox.getSelectedItem().toString().replace(";", "").replace(",", "").trim();
        MonetaEQta=this.MonetaEntrataQuantita_TextField.getText().trim();
        MonetaETipo=this.MonetaEntrataTipo_ComboBox.getSelectedItem().toString();
        if (MonetaUTipo.equalsIgnoreCase("-----"))MonetaUTipo=null;
        if (MonetaETipo.equalsIgnoreCase("-----"))MonetaETipo=null;
        ValoreTransazione=this.ValoreTransazione_TextField.getText().trim();
        

      if (Wallet_ComboBox.getSelectedItem()!=null)Wallet=this.Wallet_ComboBox.getSelectedItem().toString().replace(";", "").replace(",", "").trim();
      if (WalletDettaglio_ComboBox.getSelectedItem()!=null)WalletDettaglio=this.WalletDettaglio_ComboBox.getSelectedItem().toString().replace(";", "").replace(",", "").trim();

        
        //adesso testo tutti i campi e vedo se manca qualcosa, in quel caso evidenzio i campi mancanti
        boolean nonCompleto=false;
        //Il primo problema trovato, detto a parole in fondo alla maschera: il colore da solo non spiega cosa manca
        String problema=null;
        if (Wallet.equalsIgnoreCase("")){
            nonCompleto=true;
            problema="Scegli l'exchange o il wallet";
            this.Wallet_ComboBox.setBackground(ColoreProblema());
        }else {
            this.Wallet_ComboBox.setBackground(SfondoCampo());
        }
        
       if (WalletDettaglio.equalsIgnoreCase("")){
            nonCompleto=true;
            if (problema==null) problema="Scegli i dettagli del wallet";
            this.WalletDettaglio_ComboBox.setBackground(ColoreProblema());
        }else {
            this.WalletDettaglio_ComboBox.setBackground(SfondoCampo());
        }
       
        if (/*ValoreTransazione.equalsIgnoreCase("")||*/!Funzioni.isNumeric(ValoreTransazione,false)){
            nonCompleto=true;
            if (problema==null) problema="Il valore in euro non è un numero";
            this.ValoreTransazione_TextField.setBackground(ColoreProblema());
        }else {
            this.ValoreTransazione_TextField.setBackground(SfondoCampo());
        }
        
        if (Data==null){
            nonCompleto=true;
            if (problema==null) problema="Scegli la data";
            this.Data_Datachooser.setBackground(Color.orange);
        }else {
            this.Data_Datachooser.setBackground(this.getBackground());
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd");
            String DataString=f.format(Data_Datachooser.getDate())+" "+Ora_ComboBox.getSelectedItem().toString()+":"+
            Minuto_ComboBox.getSelectedItem().toString()+":"+Secondo_ComboBox.getSelectedItem().toString();
            long dataPrima = DataLong;
            DataLong=FunzioniDate.ConvertiDatainLongSecondo(DataString);
            //I valori delle commissioni calcolati per un altro istante non valgono più
            if (dataPrima != DataLong && Commissioni_Pannello != null) Commissioni_Pannello.InvalidaCalcolati();
        }
        
        
        //in questa prima parte esamino se i blocchi sono interamente compilati o interamente vuoti
        boolean tuttoCompilatoE=false;
        boolean tuttoCompilatoU=false;
        boolean tuttoVuotoE=false;
        boolean tuttoVuotoU=false;
        if (MonetaU.equalsIgnoreCase("")&&MonetaUQta.equalsIgnoreCase("")&&MonetaUTipo==null)
            {
            tuttoVuotoU=true;
            tuttoCompilatoU=false;
            }
        if (!MonetaU.equalsIgnoreCase("")&&!MonetaUQta.equalsIgnoreCase("")&&MonetaUTipo!=null)
            {
            tuttoVuotoU=false;
            tuttoCompilatoU=true;
            }
        
        if (MonetaE.equalsIgnoreCase("")&&MonetaEQta.equalsIgnoreCase("")&&MonetaETipo==null)
            {
            tuttoVuotoE=true;
            tuttoCompilatoE=false;
            }
        if (!MonetaE.equalsIgnoreCase("")&&!MonetaEQta.equalsIgnoreCase("")&&MonetaETipo!=null)
            {
            tuttoVuotoE=false;
            tuttoCompilatoE=true;
            }
      /*  System.out.println(tuttoCompilatoU);
        System.out.println(tuttoCompilatoE);
        System.out.println(tuttoVuotoU);
        System.out.println(tuttoVuotoE);
        System.out.println(MonetaUQta);
        System.out.println(MonetaU);
        System.out.println(MonetaUTipo);
        System.out.println("----");*/
        //se trovo delle compilazioni a metà in uno dei 2 blocchi devo evidenziare il problema
        //se trovo che nessuno dei 2 blocchi è compilato devo evidenziare il problema
        //se invece le 2 situazioni di prima non sono vere vuol dire che va tutto bene

        
        //se trovo delle compilazioni a metà in uno dei 2 blocchi devo evidenziare il problema
        //oppure se trovo che nessuno dei 2 blocchi è compilato devo evidenziare il problema
        //oppure se i campi numerici non sono numerici devo evidenziare il problema
       // System.out.println(CDC_Grafica.Funzioni_isNumeric(MonetaUQta,false));
        if (((tuttoVuotoE==false&&tuttoCompilatoE==false)||(tuttoVuotoU==false&&tuttoCompilatoU==false))||
                (tuttoVuotoE==true&&tuttoVuotoU==true)||
                (!Funzioni.isNumeric(MonetaUQta,true)||!Funzioni.isNumeric(MonetaEQta,true))){
            nonCompleto=true;
            if (problema==null) {
                if (tuttoVuotoE&&tuttoVuotoU) problema="Indica almeno una moneta in uscita o in entrata";
                else if (!Funzioni.isNumeric(MonetaUQta,true)||!Funzioni.isNumeric(MonetaEQta,true)) problema="Le quantità devono essere numeri";
                else problema="Completa tipo, moneta e quantità di ogni lato";
            }
            if (MonetaU.equalsIgnoreCase(""))MonetaUscita_ComboBox.setBackground(ColoreProblema());else MonetaUscita_ComboBox.setBackground(SfondoCampo());
            if (/*MonetaUQta.equalsIgnoreCase("")||*/!Funzioni.isNumeric(MonetaUQta,false))MonetaUscitaQuantita_TextField.setBackground(ColoreProblema());else MonetaUscitaQuantita_TextField.setBackground(SfondoCampo());
            if (MonetaUTipo==null)MonetaUscitaTipo_ComboBox.setBackground(ColoreProblema());else MonetaUscitaTipo_ComboBox.setBackground(SfondoCampo());
            if (MonetaE.equalsIgnoreCase(""))MonetaEntrata_ComboBox.setBackground(ColoreProblema());else MonetaEntrata_ComboBox.setBackground(SfondoCampo());
            if (/*MonetaEQta.equalsIgnoreCase("")||*/!Funzioni.isNumeric(MonetaEQta,false))MonetaEntrataQuantita_TextField.setBackground(ColoreProblema());else MonetaEntrataQuantita_TextField.setBackground(SfondoCampo());
            if (MonetaETipo==null)MonetaEntrataTipo_ComboBox.setBackground(ColoreProblema());else MonetaEntrataTipo_ComboBox.setBackground(SfondoCampo());
        } 
        //se invece le 2 situazioni di prima non sono vere vuol dire che va tutto bene
        else{
            MonetaUscita_ComboBox.setBackground(SfondoCampo());
            MonetaUscitaQuantita_TextField.setBackground(SfondoCampo());
            MonetaUscitaTipo_ComboBox.setBackground(SfondoCampo());
            MonetaEntrata_ComboBox.setBackground(SfondoCampo());
            MonetaEntrataQuantita_TextField.setBackground(SfondoCampo());
            MonetaEntrataTipo_ComboBox.setBackground(SfondoCampo());
            
            }
        
        //La tipologia Derivato e' dei soli token dei contratti (DERIV.<contratto>.LONG|SHORT), e quei token hanno solo quella: un'altra
        //scelta darebbe due chiavi allo stesso token (Giacenze a data) e un codice del movimento sbagliato
        String testoTipoDerivato = null;
        boolean tipoUIncoerente = MonetaU != null && !MonetaU.isBlank() && MonetaUTipo != null
                && Derivati.IsTokenContratto(MonetaU) != Derivati.IsTipologiaDerivato(MonetaUTipo);
        boolean tipoEIncoerente = MonetaE != null && !MonetaE.isBlank() && MonetaETipo != null
                && Derivati.IsTokenContratto(MonetaE) != Derivati.IsTipologiaDerivato(MonetaETipo);
        if (tipoUIncoerente || tipoEIncoerente) {
            nonCompleto = true;
            if (problema==null) problema="Il tipo Derivato è dei soli contratti derivati (token DERIV.…)";
            testoTipoDerivato = "Derivato è la tipologia dei soli contratti derivati (token DERIV.…), e quei token hanno solo questa";
            if (tipoUIncoerente) MonetaUscitaTipo_ComboBox.setBackground(ColoreProblema());
            if (tipoEIncoerente) MonetaEntrataTipo_ComboBox.setBackground(ColoreProblema());
        }
        MonetaUscitaTipo_ComboBox.setToolTipText(tipoUIncoerente ? testoTipoDerivato : null);
        MonetaEntrataTipo_ComboBox.setToolTipText(tipoEIncoerente ? testoTipoDerivato : null);

        //Le commissioni: una riga a metà blocca il salvataggio come un campo mancante
        String problemaCommissioni = Commissioni_Pannello == null ? null : Commissioni_Pannello.Problema();
        if (problemaCommissioni != null) {
            nonCompleto = true;
            if (problema == null) problema = problemaCommissioni;
        }

        Bottone_Ok.setEnabled(!nonCompleto);
        if (Bottone_SalvaENuovo != null) Bottone_SalvaENuovo.setEnabled(!nonCompleto);
        AggiornaBottoniTipo();
        AggiornaRiepilogo(problema);
    
    return nonCompleto;
    
    }  
    
    
    
    private String CalcolaID() {
        String ID="";
        if (Data_Datachooser.getDate()!=null)
            {
            SimpleDateFormat f = new SimpleDateFormat("yyyyMMdd");
            String Data=f.format(Data_Datachooser.getDate());
            ID=ID+Data+Ora_ComboBox.getSelectedItem().toString()+
                    Minuto_ComboBox.getSelectedItem().toString()+
                    Secondo_ComboBox.getSelectedItem().toString()+
                    "_";         
            }
        if (Wallet_ComboBox.getSelectedItem()!=null)
            ID=ID+Wallet_ComboBox.getSelectedItem().toString().replace(";", "").replace(" ", "").replace(".", "").replace(",", "").replace("_", "").trim()+"_001_001_";
        
     /*   if (WalletDettaglio_ComboBox.getSelectedItem()!=null)
            ID=ID+WalletDettaglio_ComboBox.getSelectedItem().toString().replace(";", "").replace(" ", "").replace(".", "").replace(",", "").replace("_", "").trim()+"_001_001_";
        else
            ID=ID+"Principale"+"_001_001_";//Se non esiste il Wallet dettaglio lo chiamo Principale*/
        //Adesso devo individuare la tipologia di movimento quindi possono essere le seguenti
         //TI=Trasferimento Interno
         //DC=Deposito Criptoattività
         //PC=Prelievo Criptoattività
         //DF=Deposito Fiat
         //PF=Prelievo Fiat
         //AC=Acquisto Criptoattività (con FIAT)
         //VC=Vendita Criptoattività (per FIAT)
         //SC=Scambio Criptoattività
         //RW=Staking/caschback/airdrop etc....
         //CM=Commissioni/Fees
        ID=ID+Importazioni.RitornaTipologiaTransazione(MonetaUTipo,MonetaETipo,0);
       // System.out.println(ID);
      // String IDScritto=this.ID_TextField.getText();
       //se ho recuperato l'id dalla transazione tengo quello
     //  if (IDScritto.equalsIgnoreCase(""))
        return ID;
      // else return IDScritto;
    }
    

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton Bottone_Annulla;
    private javax.swing.JButton Bottone_ModificaPrezzo;
    private javax.swing.JButton Bottone_Ok;
    private javax.swing.JButton Bottone_PrezzoAutomatico;
    private javax.swing.JButton Bottone_PrezzoManuale;
    private com.toedter.calendar.JDateChooser Data_Datachooser;
    private javax.swing.JLabel Data_Label;
    private javax.swing.JLabel Freccia1_Label;
    private javax.swing.JLabel Freccia2_Label;
    private javax.swing.JLabel Freccia3_Label;
    private javax.swing.JLabel Freccia3_Label1;
    private javax.swing.JLabel ID_Label;
    private javax.swing.JTextField ID_TextField;
    private javax.swing.JComboBox<String> Minuto_ComboBox;
    private javax.swing.JLabel Minuto_Label;
    private javax.swing.JLabel MonetaEntrataAddress_Label;
    private javax.swing.JTextField MonetaEntrataAddress_TextField;
    private javax.swing.JLabel MonetaEntrataQuantita_Label;
    private javax.swing.JTextField MonetaEntrataQuantita_TextField;
    private javax.swing.JComboBox<String> MonetaEntrataTipo_ComboBox;
    private javax.swing.JLabel MonetaEntrataTipo_Label;
    private javax.swing.JComboBox<String> MonetaEntrata_ComboBox;
    private javax.swing.JLabel MonetaEntrata_Label;
    private javax.swing.JLabel MonetaUscitaAddress_Label;
    private javax.swing.JTextField MonetaUscitaAddress_TextField;
    private javax.swing.JLabel MonetaUscitaQuantita_Label;
    private javax.swing.JTextField MonetaUscitaQuantita_TextField;
    private javax.swing.JComboBox<String> MonetaUscitaTipo_ComboBox;
    private javax.swing.JLabel MonetaUscitaTipo_Label;
    private javax.swing.JComboBox<String> MonetaUscita_ComboBox;
    private javax.swing.JLabel MonetaUscita_Label;
    private javax.swing.JLabel Note_Label;
    private javax.swing.JScrollPane Note_ScrollPane;
    private javax.swing.JTextArea Note_TextArea;
    private javax.swing.JComboBox<String> Ora_ComboBox;
    private javax.swing.JLabel Ora_Label;
    private javax.swing.JLabel P_LabelFonte;
    private javax.swing.JLabel P_LabelMoneta;
    private javax.swing.JLabel P_LabelPU;
    private javax.swing.JLabel P_LabelTimeFonte;
    private javax.swing.JTextField P_TextFonte;
    private javax.swing.JTextField P_TextMoneta;
    private javax.swing.JTextField P_TextPU;
    private javax.swing.JTextField P_TextTimeFonte;
    private javax.swing.JComboBox<String> Secondo_ComboBox;
    private javax.swing.JLabel Secondo_Label;
    private javax.swing.JLabel ValoreTransazione_Label;
    private javax.swing.JTextField ValoreTransazione_TextField;
    private javax.swing.JComboBox<String> WalletDettaglio_ComboBox;
    private javax.swing.JLabel WalletDettaglio_Label;
    private javax.swing.JComboBox<String> Wallet_ComboBox;
    private javax.swing.JLabel Wallet_Label;
    private javax.swing.JButton jButton1;
    private javax.swing.JButton Bottone_ImportaTransazione;
    private javax.swing.JSeparator jSeparator1;
    private javax.swing.JSeparator jSeparator2;
    private javax.swing.JSeparator jSeparator3;
    private javax.swing.JSeparator jSeparator4;
    // End of variables declaration//GEN-END:variables
}
