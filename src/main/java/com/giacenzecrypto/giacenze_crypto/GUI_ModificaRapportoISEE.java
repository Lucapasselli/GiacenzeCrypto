package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.time.LocalDate;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * Dati di un rapporto ISEE scritti dall'utente (identificativo, codice operatore, apertura, chiusura), aperto dal
 * tab ISEE ({@link Principale_ISEE#ModificaDati}). I campi partono dai dati salvati: quello che il calcolo ricava
 * (nome del gruppo, operatore del periodo FIAT, primo movimento) sta solo nelle note sotto i campi, così confermare
 * senza toccare nulla non lo trasforma in un dato scritto a mano.
 *
 * <p>La maschera è costruita a codice dopo {@code initComponents()} ({@link #CostruisciMaschera}): il {@code .form} tiene i
 * componenti, non la disposizione, quindi un campo si sposta qui e non nel designer. Ha tre schede (identificazione, periodo,
 * per una carta il saldo), un riquadro che mostra come i dati compariranno nel prospetto e un campo di aiuto che cambia con il
 * campo selezionato. Gli avvisi sotto i campi non bloccano mai il salvataggio, tranne i limiti delle colonne del database.</p>
 */
public class GUI_ModificaRapportoISEE extends javax.swing.JDialog {

    private static final long serialVersionUID = 1L;

    /** Un IBAN è di al massimo 34 caratteri: oltre, l'identificativo è probabilmente sbagliato (solo un avviso). */
    static final int IDENT_MAX_IBAN = 34;
    /** Le colonne di {@code ISEE_RAPPORTI} (vedi {@link RapportiISEE}): oltre, la scrittura nel database fallisce. */
    static final int IDENT_MAX_SALVABILE = 255, OPERATORE_MAX_SALVABILE = 40;
    /** Il codice operatore del quadro FC2: un codice fiscale (16) o la E seguita da al massimo 15 caratteri. */
    static final int OPERATORE_MAX = 1 + Calcoli_ISEE.MAX_CODICE_ESTERO;

    public boolean confermato = false;
    public Calcoli_ISEE.DatiUtente risultato;

    private final String titolo;
    private final String nomeGruppo;
    private final String operatorePeriodo;
    private boolean carta = false;
    private int annoCarta;
    private String saldoCalcolato = "";
    private boolean costruito = false;

    // testi che cambiano fra gruppo e carta
    private String notaIdentVuota, notaOperatoreVuota, notaChiusuraNormale;
    private String introTesto;

    // componenti aggiunti a codice (il .form non li conosce)
    private JLabel Anteprima_Ident, Anteprima_Operatore, Aiuto_Titolo;
    private JTextArea Aiuto_Testo;
    private JButton Bottone_Valori;
    private JLabel Label_Saldo, Nota_Saldo;

    /**
     * @param salvati           i dati già scritti, {@code null} se non ce ne sono
     * @param nomeGruppo        il nome usato quando l'identificativo è vuoto
     * @param operatorePeriodo  il codice operatore ricavato dal periodo FIAT
     */
    public GUI_ModificaRapportoISEE(java.awt.Window owner, String titolo, Calcoli_ISEE.DatiUtente salvati,
            String nomeGruppo, String operatorePeriodo) {
        super(owner, ModalityType.APPLICATION_MODAL);
        try {
            setIconImage(new javax.swing.ImageIcon(VarStatiche.getPathRisorse() + "logo.png").getImage());
        } catch (RuntimeException ignore) {
        }
        this.titolo = titolo;
        this.nomeGruppo = nomeGruppo == null ? "" : nomeGruppo;
        this.operatorePeriodo = operatorePeriodo == null ? "" : operatorePeriodo;
        initComponents();
        // Subito dopo initComponents e prima di configurare le date, come prima: dopo, il grigio chiaro che RwDialoghi.configura dà al
        // calendario fa credere all'adattamento che il campo sia chiaro e rende il testo scuro nel tema Scuro.
        Icone.AdattaIconeAlTema(this);
        setTitle(titolo);

        RwDialoghi.configura(Data_Apertura);
        RwDialoghi.configura(Data_Chiusura);
        TestiGruppo();
        if (salvati != null) {
            Campo_Ident.setText(salvati.identificativo);
            Campo_Operatore.setText(salvati.operatore);
            RwDialoghi.impostaData(Data_Apertura, salvati.apertura == null ? "" : salvati.apertura.toString());
            RwDialoghi.impostaData(Data_Chiusura, salvati.chiusura == null ? "" : salvati.chiusura.toString());
        } else {
            RwDialoghi.impostaData(Data_Apertura, "");
            RwDialoghi.impostaData(Data_Chiusura, "");
        }
        // Il calendario ha uno sfondo grigio chiaro fisso (RwDialoghi.configura): il campo di testo delle date prende i colori del tema,
        // se no nel tema Scuro la data si legge male. Dopo l'adattamento al tema, che qui non si chiama più.
        for (com.toedter.calendar.JDateChooser dc : new com.toedter.calendar.JDateChooser[] {Data_Apertura, Data_Chiusura}) {
            JComponent editor = (JComponent) dc.getDateEditor().getUiComponent();
            Color fondo = UIManager.getColor("TextField.background");
            Color testo = UIManager.getColor("TextField.foreground");
            if (fondo != null && testo != null) {
                editor.setBackground(fondo);
                editor.setForeground(testo);
            }
        }
        CostruisciMaschera();
        CollegaAiutoEAvvisi();
        costruito = true;
        AggiornaIndicazioni();
        getRootPane().setDefaultButton(Bottone_Ok);
        pack();
        setLocationRelativeTo(owner);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowOpened(java.awt.event.WindowEvent e) {
                Campo_Ident.requestFocusInWindow();
            }
        });
    }

    // --- testi e regole (statici: si provano senza schermo) --------------------------------

    /** L'avviso sull'identificativo scritto, {@code ""} se va bene. Sopra 255 caratteri il salvataggio è rifiutato. */
    static String AvvisoIdentificativo(String ident) {
        int n = ident == null ? 0 : ident.trim().length();
        if (n > IDENT_MAX_SALVABILE) {
            return "Troppo lungo, al massimo " + IDENT_MAX_SALVABILE + " caratteri";
        }
        if (n > IDENT_MAX_IBAN) {
            return "Più lungo di un IBAN (al massimo " + IDENT_MAX_IBAN + " caratteri), controlla";
        }
        return "";
    }

    /** L'avviso sul codice operatore scritto, {@code ""} se va bene. Solo lettere e cifre, al massimo {@value #OPERATORE_MAX}. */
    static String AvvisoOperatore(String operatore) {
        String o = operatore == null ? "" : operatore.trim();
        if (o.isEmpty()) {
            return "";
        }
        if (!o.matches("[A-Za-z0-9]+")) {
            return "Solo lettere e cifre, senza spazi né trattini";
        }
        if (o.length() > OPERATORE_MAX) {
            return "Al massimo " + OPERATORE_MAX + " caratteri, cioè la E e 15 per un operatore estero";
        }
        return "";
    }

    /** L'identificativo come comparirà nel prospetto: il nome del gruppo (o della carta) e quello scritto, separati da " - ". */
    static String AnteprimaIdentificativo(String nome, String ident) {
        String i = ident == null ? "" : ident.trim();
        return i.isEmpty() ? nome + " (solo il nome, con un avviso)" : nome + " - " + i;
    }

    /** Il codice operatore come comparirà nel prospetto: quello scritto, altrimenti quello del periodo FIAT (END per una carta). */
    static String AnteprimaOperatore(String operatore, String operatorePeriodo, boolean carta) {
        String o = operatore == null ? "" : operatore.trim().toUpperCase();
        if (!o.isEmpty()) {
            return o;
        }
        if (carta || operatorePeriodo == null || operatorePeriodo.isBlank()) {
            return Calcoli_ISEE.OPERATORE_END + " (con un avviso)";
        }
        return operatorePeriodo + " (dal periodo FIAT)";
    }

    static String AiutoGenerale(boolean carta, int anno) {
        return carta
                ? "Identificativo, operatore e date valgono per tutti gli anni.\nIl saldo al 31/12 vale solo per il " + anno + ".\n"
                + "Un campo vuoto si ricava dalle righe della carta.\nSeleziona un campo per leggerne la spiegazione."
                : "Tutti i campi sono facoltativi.\nUn campo vuoto si ricava dai movimenti e dal periodo FIAT del gruppo.\n"
                + "I dati valgono per tutti gli anni e si scrivono una volta sola.\nSeleziona un campo per leggerne la spiegazione.";
    }

    static String AiutoIdentificativo(boolean carta) {
        return carta
                ? "Il numero della carta.\nNel prospetto compare dopo il nome della carta.\nVuoto = solo il nome, con un avviso."
                : "Il numero con cui l'operatore identifica il tuo rapporto.\nPer un conto con IBAN scrivi l'IBAN, che ha al massimo "
                + IDENT_MAX_IBAN + " caratteri.\nPer un exchange scrivi l'ID utente (UID) oppure il numero di conto.\n"
                + "Nel prospetto compare dopo il nome del gruppo.\nVuoto = solo il nome, con un avviso.";
    }

    static String AiutoOperatore(boolean carta, String operatorePeriodo) {
        return carta
                ? "Il codice dell'emittente della carta nel quadro FC2 della DSU.\nEmittente italiano: il suo codice fiscale.\n"
                + "Emittente estero senza codice fiscale: la E e al massimo " + Calcoli_ISEE.MAX_CODICE_ESTERO
                + " tra lettere e cifre.\nNessun identificativo disponibile: END (non disponibile).\nVuoto = END, con un avviso."
                : "Il codice dell'operatore finanziario nel quadro FC2 della DSU.\nOperatore italiano: il suo codice fiscale.\n"
                + "Operatore estero senza codice fiscale: la E e al massimo " + Calcoli_ISEE.MAX_CODICE_ESTERO
                + " tra lettere e cifre, di solito il numero di registro o la partita IVA.\n"
                + "Nessun identificativo disponibile: END (non disponibile).\n"
                + "Scrivilo solo se il periodo FIAT non ha il dato o è sbagliato.\n"
                + "Vuoto = quello del periodo FIAT: " + operatorePeriodo + ".";
    }

    static String AiutoApertura(boolean carta) {
        return carta
                ? "Il giorno in cui la carta è stata attivata.\nPuò essere di un anno diverso da quello calcolato.\nVuota = dalla prima riga della carta."
                : "Il giorno in cui hai aperto il rapporto presso l'operatore.\nPuò essere di un anno diverso da quello calcolato.\n"
                + "Vuota = dal primo movimento del gruppo, o dal cambio di operatore.";
    }

    static String AiutoChiusura(boolean carta) {
        return carta
                ? "Il giorno in cui la carta è stata chiusa.\nVuota = carta ancora attiva."
                : "Il giorno in cui il rapporto è stato chiuso.\nVuota = rapporto ancora aperto, o fino al cambio di operatore.";
    }

    static String AiutoSaldo(int anno, String calcolato) {
        return "Il saldo della carta al 31/12/" + anno + ", in euro, da scrivere solo se non vuoi quello ricostruito.\n"
                + "Vale solo per il " + anno + " e non può essere negativo.\nVuoto = il saldo dalle righe della carta: " + calcolato + ".";
    }

    private void TestiGruppo() {
        carta = false;
        introTesto = "Dati validi per tutti gli anni.<br>Un campo vuoto si ricava dai movimenti e dal periodo FIAT del gruppo.";
        Label_Ident.setText("Identificativo (IBAN, numero di conto o ID utente)");
        Label_Operatore.setText("Codice operatore");
        Label_Apertura.setText("Data di apertura");
        Label_Chiusura.setText("Data di chiusura");
        notaIdentVuota = "Vuoto = solo il nome del gruppo, con un avviso";
        notaOperatoreVuota = "Vuoto = quello del periodo FIAT: " + operatorePeriodo;
        Nota_Apertura.setText("Vuota = dal primo movimento del gruppo");
        notaChiusuraNormale = "Vuota = rapporto ancora aperto";
        Nota_Chiusura.setText(notaChiusuraNormale);
    }

    /** Carta: il saldo al 31/12 dell'anno scritto a mano, {@code null} = quello ricavato dalle righe della carta. */
    public java.math.BigDecimal valoreAnno;
    /** Il campo del saldo a mano: c'è solo per una carta prepagata ({@link #PerCarta}). */
    private javax.swing.JTextField Campo_ValoreAnno;

    /**
     * Adatta il dialogo a una carta prepagata: i testi non parlano più di gruppo e periodo FIAT, e si aggiunge il saldo
     * al 31/12 dell'anno, che vale solo per quell'anno (gli altri campi valgono per tutti).
     *
     * @param salvato   il saldo già scritto per l'anno, {@code null} se non c'è
     * @param calcolato il saldo ricostruito dalle righe della carta
     */
    public void PerCarta(int anno, java.math.BigDecimal salvato, java.math.BigDecimal calcolato) {
        carta = true;
        annoCarta = anno;
        introTesto = "Identificativo, operatore e date valgono per tutti gli anni.<br>Il saldo al 31/12 vale solo per il " + anno + ".";
        Label_Ident.setText("Identificativo (numero della carta)");
        Label_Operatore.setText("Codice operatore (emittente della carta)");
        notaIdentVuota = "Vuoto = solo il nome della carta, con un avviso";
        notaOperatoreVuota = "Vuoto = END, con un avviso";
        Nota_Apertura.setText("Vuota = dalla prima riga della carta");
        notaChiusuraNormale = "Vuota = carta ancora attiva";
        Nota_Chiusura.setText(notaChiusuraNormale);
        saldoCalcolato = calcolato == null ? "" : calcolato.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString().replace('.', ',');
        Label_Saldo = new JLabel("Saldo al 31/12/" + anno + " (EUR)");
        Nota_Saldo = new JLabel("Vuoto = il saldo dalle righe della carta: " + saldoCalcolato);
        Campo_ValoreAnno = new JTextField(14);
        if (salvato != null) {
            Campo_ValoreAnno.setText(salvato.toPlainString().replace('.', ','));
        }
        Campo_ValoreAnno.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                AggiornaIndicazioni();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                AggiornaIndicazioni();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                AggiornaIndicazioni();
            }
        });
        Collega(Campo_ValoreAnno, "Saldo al 31/12/" + anno, () -> AiutoSaldo(annoCarta, saldoCalcolato), Label_Saldo, Nota_Saldo);
        CostruisciMaschera();
        AggiornaIndicazioni();
        pack();
        setLocationRelativeTo(getOwner());
    }

    // --- disposizione -------------------------------------------------------------------------

    private static String Html(String corpo, int larghezza) {
        return "<html><body style='width:" + larghezza + "px'>" + corpo + "</body></html>";
    }

    /** Testo piccolo e attenuato. Parte dal font del tema, non da quello dell'etichetta: la maschera si ricostruisce e rimpicciolirebbe ogni volta. */
    private static void Piccolo(JLabel l) {
        Font base = UIManager.getFont("Label.font");
        if (base == null) {
            base = l.getFont();
        }
        l.setFont(base.deriveFont(Font.PLAIN, Math.max(10f, base.getSize2D() - 1.5f)));
        l.setForeground(MascheraUI.ColoreSecondario());
    }

    /** Un campo: etichetta piccola sopra, il campo (di larghezza fissa se {@code larghezzaCampo > 0}), la nota sotto. */
    private static JPanel Blocco(JLabel etichetta, JComponent campo, JLabel nota, int larghezzaCampo) {
        Piccolo(etichetta);
        Piccolo(nota);
        JComponent centro = campo;
        if (larghezzaCampo > 0) {
            MascheraUI.Larghezza(campo, larghezzaCampo);
            JPanel w = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
            w.setOpaque(false);
            w.add(campo);
            centro = w;
        }
        return MascheraUI.Colonna(3, etichetta, centro, nota);
    }

    /** Un arancio leggibile sul fondo chiaro e su quello scuro (il giallo del tema sul bianco non si legge). */
    private static Color ColoreAvviso() {
        return com.formdev.flatlaf.FlatLaf.isLafDark() ? new Color(0xE8A93C) : new Color(0xB05A00);
    }

    private static Color ColoreAccento() {
        Color c = UIManager.getColor("Component.focusColor");
        return c != null ? c : MascheraUI.ColoreBordo();
    }

    private void CostruisciMaschera() {
        getContentPane().removeAll();
        getContentPane().setLayout(new BorderLayout());
        Pannello_Campi.removeAll();
        Pannello_Campi.setLayout(new javax.swing.BoxLayout(Pannello_Campi, javax.swing.BoxLayout.Y_AXIS));
        Pannello_Campi.setBorder(BorderFactory.createEmptyBorder(16, 18, 6, 18));

        // testata: titolo e frase d'introduzione
        JLabel t = new JLabel(titolo);
        t.setFont(t.getFont().deriveFont(Font.BOLD, t.getFont().getSize2D() + 3f));
        Label_Intro.setText(Html(introTesto, 560));
        Piccolo(Label_Intro);
        JPanel testata = MascheraUI.Colonna(4, t, Label_Intro);

        // schede dei campi
        Campo_Ident.setColumns(36);
        JPanel schedaIdent = MascheraUI.Scheda("Identificazione", MascheraUI.Colonna(12,
                Blocco(Label_Ident, Campo_Ident, Nota_Ident, 0),
                Blocco(Label_Operatore, Campo_Operatore, Nota_Operatore, 240)), null);
        JPanel schedaPeriodo = MascheraUI.Scheda("Periodo di validità", MascheraUI.Riga(18, new JComponent[] {
            Blocco(Label_Apertura, Data_Apertura, Nota_Apertura, 190),
            Blocco(Label_Chiusura, Data_Chiusura, Nota_Chiusura, 190)}, new double[] {1, 1}), null);
        JPanel schedaSaldo = carta ? MascheraUI.Scheda("Saldo dell'anno",
                Blocco(Label_Saldo, Campo_ValoreAnno, Nota_Saldo, 190), null) : null;

        // anteprima di come i dati compariranno nel prospetto
        Anteprima_Ident = new JLabel();
        Anteprima_Operatore = new JLabel();
        Anteprima_Ident.setFont(Anteprima_Ident.getFont().deriveFont(Font.BOLD));
        Anteprima_Operatore.setFont(Anteprima_Operatore.getFont().deriveFont(Font.BOLD));
        JPanel anteprima = new JPanel(new GridBagLayout());
        anteprima.setOpaque(false);
        RigaAnteprima(anteprima, 0, "Identificativo", Anteprima_Ident);
        RigaAnteprima(anteprima, 1, "Operatore", Anteprima_Operatore);
        JPanel schedaAnteprima = MascheraUI.Scheda("Come comparirà nel prospetto", anteprima, null);

        // campo di aiuto: spiega il campo selezionato (altezza fissa, così la finestra non salta)
        Aiuto_Titolo = new JLabel("Come si compila");
        Aiuto_Titolo.setFont(Aiuto_Titolo.getFont().deriveFont(Font.BOLD));
        Aiuto_Testo = new JTextArea(AiutoGenerale(carta, annoCarta), 7, 58);
        Aiuto_Testo.setEditable(false);
        Aiuto_Testo.setFocusable(false);
        Aiuto_Testo.setOpaque(false);
        Aiuto_Testo.setLineWrap(true);
        Aiuto_Testo.setWrapStyleWord(true);
        Aiuto_Testo.setBorder(null);
        JLabel icona = new JLabel(new javax.swing.ImageIcon(getClass().getResource("/Images/24_Info.png")));
        icona.setVerticalAlignment(javax.swing.SwingConstants.TOP);
        JPanel aiutoCentro = new JPanel(new BorderLayout(0, 4));
        aiutoCentro.setOpaque(false);
        aiutoCentro.add(Aiuto_Titolo, BorderLayout.NORTH);
        aiutoCentro.add(Aiuto_Testo, BorderLayout.CENTER);
        JPanel aiuto = new JPanel(new BorderLayout(10, 0));
        aiuto.setBackground(MascheraUI.ColoreScheda());
        aiuto.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 4, 0, 0, ColoreAccento()),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)));
        aiuto.add(icona, BorderLayout.WEST);
        aiuto.add(aiutoCentro, BorderLayout.CENTER);
        Icone.AdattaIconeAlTema(aiuto);

        JComponent[] riquadri = carta
                ? new JComponent[] {testata, schedaIdent, schedaPeriodo, schedaSaldo, schedaAnteprima, aiuto}
                : new JComponent[] {testata, schedaIdent, schedaPeriodo, schedaAnteprima, aiuto};
        Pannello_Campi.add(MascheraUI.Colonna(12, riquadri));
        getContentPane().add(Pannello_Campi, BorderLayout.CENTER);

        // pulsanti: a sinistra il ritorno ai valori calcolati, a destra OK e Annulla
        if (Bottone_Valori == null) {
            Bottone_Valori = new JButton("Torna ai valori calcolati");
            Icone.Imposta(Bottone_Valori, "Ripristina");
            Bottone_Valori.setToolTipText("Svuota tutti i campi: tornano i valori ricavati dai movimenti e dal periodo FIAT");
            Bottone_Valori.addActionListener(e -> {
                Campo_Ident.setText("");
                Campo_Operatore.setText("");
                RwDialoghi.impostaData(Data_Apertura, "");
                RwDialoghi.impostaData(Data_Chiusura, "");
                if (Campo_ValoreAnno != null) {
                    Campo_ValoreAnno.setText("");
                }
                AggiornaIndicazioni();
            });
        }
        JPanel destra = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        destra.setOpaque(false);
        destra.add(Bottone_Ok);
        destra.add(Bottone_Annulla);
        Pannello_Pulsanti.removeAll();
        Pannello_Pulsanti.setLayout(new BorderLayout());
        Pannello_Pulsanti.setBorder(BorderFactory.createEmptyBorder(4, 18, 14, 18));
        Pannello_Pulsanti.add(Bottone_Valori, BorderLayout.WEST);
        Pannello_Pulsanti.add(destra, BorderLayout.EAST);
        getContentPane().add(Pannello_Pulsanti, BorderLayout.SOUTH);
        getContentPane().revalidate();
    }

    private static void RigaAnteprima(JPanel p, int riga, String etichetta, JLabel valore) {
        JLabel e = new JLabel(etichetta);
        Piccolo(e);
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0;
        g.gridy = riga;
        g.anchor = GridBagConstraints.LINE_START;
        g.insets = new Insets(0, 0, 3, 16);
        p.add(e, g);
        g = new GridBagConstraints();
        g.gridx = 1;
        g.gridy = riga;
        g.weightx = 1.0;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.anchor = GridBagConstraints.LINE_START;
        g.insets = new Insets(0, 0, 3, 0);
        p.add(valore, g);
    }

    // --- aiuto e avvisi in tempo reale ----------------------------------------------------

    private void MostraAiuto(String titoloAiuto, String testo) {
        if (Aiuto_Titolo != null) {
            Aiuto_Titolo.setText(titoloAiuto);
            Aiuto_Testo.setText(testo);
        }
    }

    /**
     * Quando il campo prende il fuoco, o ci passa sopra il mouse, il campo di aiuto mostra la sua spiegazione (il testo si legge al momento,
     * segue la carta). Il mouse vale anche sull'etichetta e sulla nota del campo, così l'aiuto di un campo si legge senza selezionarlo.
     *
     * @param zone altri componenti del campo (etichetta, nota, pulsante del calendario) su cui il mouse mostra lo stesso aiuto
     */
    private void Collega(JComponent campo, String titoloAiuto, Supplier<String> testo, JComponent... zone) {
        campo.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                MostraAiuto(titoloAiuto, testo.get());
            }
        });
        java.awt.event.MouseAdapter mouse = new java.awt.event.MouseAdapter() {
            @Override
            public void mouseEntered(java.awt.event.MouseEvent e) {
                MostraAiuto(titoloAiuto, testo.get());
            }
        };
        campo.addMouseListener(mouse);
        for (JComponent z : zone) {
            if (z != null) {
                z.addMouseListener(mouse);
            }
        }
    }

    private void CollegaAiutoEAvvisi() {
        Collega(Campo_Ident, "Identificativo", () -> AiutoIdentificativo(carta), Label_Ident, Nota_Ident);
        Collega(Campo_Operatore, "Codice operatore", () -> AiutoOperatore(carta, operatorePeriodo), Label_Operatore, Nota_Operatore);
        Collega((JComponent) Data_Apertura.getDateEditor().getUiComponent(), "Data di apertura", () -> AiutoApertura(carta),
                Label_Apertura, Nota_Apertura, Data_Apertura, Data_Apertura.getCalendarButton());
        Collega((JComponent) Data_Chiusura.getDateEditor().getUiComponent(), "Data di chiusura", () -> AiutoChiusura(carta),
                Label_Chiusura, Nota_Chiusura, Data_Chiusura, Data_Chiusura.getCalendarButton());
        DocumentListener ascolta = new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                AggiornaIndicazioni();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                AggiornaIndicazioni();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                AggiornaIndicazioni();
            }
        };
        Campo_Ident.getDocument().addDocumentListener(ascolta);
        Campo_Operatore.getDocument().addDocumentListener(ascolta);
        Data_Apertura.addPropertyChangeListener("date", e -> AggiornaIndicazioni());
        Data_Chiusura.addPropertyChangeListener("date", e -> AggiornaIndicazioni());
    }

    private static void ImpostaNota(JLabel nota, String testo, boolean avviso) {
        nota.setText(testo);
        nota.setForeground(avviso ? ColoreAvviso() : MascheraUI.ColoreSecondario());
    }

    /** Rilegge i campi: note sotto i campi (avvisi compresi) e anteprima del prospetto. */
    private void AggiornaIndicazioni() {
        if (!costruito) {
            return;
        }
        String ident = Campo_Ident.getText().trim();
        String avvisoIdent = AvvisoIdentificativo(ident);
        ImpostaNota(Nota_Ident, !avvisoIdent.isEmpty() ? avvisoIdent
                : ident.isEmpty() ? notaIdentVuota : ident.length() + (ident.length() == 1 ? " carattere" : " caratteri"),
                !avvisoIdent.isEmpty());
        String operatore = Campo_Operatore.getText().trim();
        String avvisoOperatore = AvvisoOperatore(operatore);
        ImpostaNota(Nota_Operatore, !avvisoOperatore.isEmpty() ? avvisoOperatore
                : operatore.isEmpty() ? notaOperatoreVuota : "Codice " + operatore.toUpperCase(), !avvisoOperatore.isEmpty());
        String apertura = RwDialoghi.leggiData(Data_Apertura);
        String chiusura = RwDialoghi.leggiData(Data_Chiusura);
        boolean invertite = !apertura.isEmpty() && !chiusura.isEmpty() && LocalDate.parse(chiusura).isBefore(LocalDate.parse(apertura));
        ImpostaNota(Nota_Chiusura, invertite ? "Precedente alla data di apertura" : notaChiusuraNormale, invertite);
        if (Nota_Saldo != null && Campo_ValoreAnno != null) {
            boolean valido;
            try {
                java.math.BigDecimal v = LeggiImporto(Campo_ValoreAnno.getText());
                valido = v == null || v.signum() >= 0;
            } catch (NumberFormatException e) {
                valido = false;
            }
            ImpostaNota(Nota_Saldo, valido ? "Vuoto = il saldo dalle righe della carta: " + saldoCalcolato
                    : "Scrivi un importo in euro non negativo, per esempio 1234,56", !valido);
        }
        Anteprima_Ident.setText(AnteprimaIdentificativo(nomeGruppo, ident));
        Anteprima_Operatore.setText(AnteprimaOperatore(operatore, operatorePeriodo, carta));
    }

    /**
     * Un importo scritto dall'utente, con la virgola o il punto per i decimali ({@code 1234,56}, {@code 1234.56}, {@code 1.234,56}). {@code null} se vuoto.
     *
     * @throws NumberFormatException se non è un numero
     */
    static java.math.BigDecimal LeggiImporto(String testo) {
        String t = testo == null ? "" : testo.trim().replace(" ", "");
        if (t.isEmpty()) {
            return null;
        }
        if (t.contains(",")) {
            t = t.replace(".", "").replace(',', '.');
        }
        return new java.math.BigDecimal(t);
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {
        java.awt.GridBagConstraints gridBagConstraints;

        Pannello_Campi = new javax.swing.JPanel();
        Label_Intro = new javax.swing.JLabel();
        Label_Ident = new javax.swing.JLabel();
        Campo_Ident = new javax.swing.JTextField();
        Nota_Ident = new javax.swing.JLabel();
        Label_Operatore = new javax.swing.JLabel();
        Campo_Operatore = new javax.swing.JTextField();
        Nota_Operatore = new javax.swing.JLabel();
        Label_Apertura = new javax.swing.JLabel();
        Data_Apertura = new com.giacenzecrypto.giacenze_crypto.SelettoreData();
        Nota_Apertura = new javax.swing.JLabel();
        Label_Chiusura = new javax.swing.JLabel();
        Data_Chiusura = new com.giacenzecrypto.giacenze_crypto.SelettoreData();
        Nota_Chiusura = new javax.swing.JLabel();
        Pannello_Pulsanti = new javax.swing.JPanel();
        Bottone_Ok = new javax.swing.JButton();
        Bottone_Annulla = new javax.swing.JButton();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setTitle("Dati del rapporto ISEE");
        setModalityType(java.awt.Dialog.ModalityType.APPLICATION_MODAL);

        Pannello_Campi.setBorder(javax.swing.BorderFactory.createEmptyBorder(12, 12, 8, 12));
        Pannello_Campi.setLayout(new java.awt.GridBagLayout());

        Label_Intro.setText("<html>Dati validi per tutti gli anni. Un campo vuoto si ricava dai movimenti e dal periodo FIAT del gruppo.</html>");
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.gridwidth = 2;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.LINE_START;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 12, 0);
        Pannello_Campi.add(Label_Intro, gridBagConstraints);

        Label_Ident.setText("Identificativo (IBAN o numero di conto) :");
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 1;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.LINE_START;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 2, 10);
        Pannello_Campi.add(Label_Ident, gridBagConstraints);

        Campo_Ident.setColumns(28);
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 1;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 2, 0);
        Pannello_Campi.add(Campo_Ident, gridBagConstraints);

        Nota_Ident.setText("Vuoto = il nome del gruppo, con un avviso");
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 2;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.LINE_START;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 10, 0);
        Pannello_Campi.add(Nota_Ident, gridBagConstraints);

        Label_Operatore.setText("Codice operatore :");
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 3;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.LINE_START;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 2, 10);
        Pannello_Campi.add(Label_Operatore, gridBagConstraints);

        Campo_Operatore.setColumns(28);
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 3;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 2, 0);
        Pannello_Campi.add(Campo_Operatore, gridBagConstraints);

        Nota_Operatore.setText("Vuoto = quello del periodo FIAT");
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 4;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.LINE_START;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 10, 0);
        Pannello_Campi.add(Nota_Operatore, gridBagConstraints);

        Label_Apertura.setText("Data di apertura :");
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 5;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.LINE_START;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 2, 10);
        Pannello_Campi.add(Label_Apertura, gridBagConstraints);
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 5;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 2, 0);
        Pannello_Campi.add(Data_Apertura, gridBagConstraints);

        Nota_Apertura.setText("Vuota = dal primo movimento del gruppo, o dal cambio di operatore");
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 6;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.LINE_START;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 10, 0);
        Pannello_Campi.add(Nota_Apertura, gridBagConstraints);

        Label_Chiusura.setText("Data di chiusura :");
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 7;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.LINE_START;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 2, 10);
        Pannello_Campi.add(Label_Chiusura, gridBagConstraints);
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 7;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 2, 0);
        Pannello_Campi.add(Data_Chiusura, gridBagConstraints);

        Nota_Chiusura.setText("Vuota = rapporto aperto, o fino al cambio di operatore");
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 8;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.LINE_START;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 6, 0);
        Pannello_Campi.add(Nota_Chiusura, gridBagConstraints);

        getContentPane().add(Pannello_Campi, java.awt.BorderLayout.CENTER);

        Pannello_Pulsanti.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 10, 10, 10));
        Pannello_Pulsanti.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT));

        Bottone_Ok.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/24_Salva.png"))); // NOI18N
        Bottone_Ok.setText("OK");
        Bottone_Ok.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_OkActionPerformed(evt);
            }
        });
        Pannello_Pulsanti.add(Bottone_Ok);

        Bottone_Annulla.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/24_Annulla.png"))); // NOI18N
        Bottone_Annulla.setText("Annulla");
        Bottone_Annulla.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_AnnullaActionPerformed(evt);
            }
        });
        Pannello_Pulsanti.add(Bottone_Annulla);

        getContentPane().add(Pannello_Pulsanti, java.awt.BorderLayout.SOUTH);

        pack();
    }// </editor-fold>//GEN-END:initComponents

    private void Bottone_OkActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_OkActionPerformed
        Calcoli_ISEE.DatiUtente d = new Calcoli_ISEE.DatiUtente();
        d.identificativo = Campo_Ident.getText().trim();
        d.operatore = Campo_Operatore.getText().trim().toUpperCase();
        String apertura = RwDialoghi.leggiData(Data_Apertura);
        String chiusura = RwDialoghi.leggiData(Data_Chiusura);
        if (d.identificativo.length() > IDENT_MAX_SALVABILE) {
            Messaggi.WarningMessage("Identificativo troppo lungo", "L'identificativo può avere al massimo " + IDENT_MAX_SALVABILE
                    + " caratteri, quello scritto ne ha " + d.identificativo.length() + ".", this);
            return;
        }
        if (d.operatore.length() > OPERATORE_MAX_SALVABILE) {
            Messaggi.WarningMessage("Codice operatore troppo lungo", "Il codice operatore può avere al massimo " + OPERATORE_MAX_SALVABILE
                    + " caratteri, quello scritto ne ha " + d.operatore.length() + ".", this);
            return;
        }
        d.apertura = apertura.isEmpty() ? null : LocalDate.parse(apertura);
        d.chiusura = chiusura.isEmpty() ? null : LocalDate.parse(chiusura);
        if (d.apertura != null && d.chiusura != null && d.chiusura.isBefore(d.apertura)) {
            Messaggi.WarningMessage("Date non valide", "La data di chiusura è precedente alla data di apertura.", this);
            return;
        }
        if (Campo_ValoreAnno != null) {
            if (NumeroDubbio.Chiarisci(Campo_ValoreAnno, true, this) == NumeroDubbio.Esito.ANNULLATO) return;
            try {
                valoreAnno = LeggiImporto(Campo_ValoreAnno.getText());
            } catch (NumberFormatException e) {
                valoreAnno = null;
            }
            if (valoreAnno == null && !Campo_ValoreAnno.getText().isBlank() || valoreAnno != null && valoreAnno.signum() < 0) {
                Messaggi.WarningMessage("Saldo non valido", "Il saldo al 31/12 deve essere un importo in euro non negativo.", this);
                return;
            }
        }
        risultato = d;
        confermato = true;
        dispose();
    }//GEN-LAST:event_Bottone_OkActionPerformed

    private void Bottone_AnnullaActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_AnnullaActionPerformed
        dispose();
    }//GEN-LAST:event_Bottone_AnnullaActionPerformed

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton Bottone_Annulla;
    private javax.swing.JButton Bottone_Ok;
    private javax.swing.JTextField Campo_Ident;
    private javax.swing.JTextField Campo_Operatore;
    private com.toedter.calendar.JDateChooser Data_Apertura;
    private com.toedter.calendar.JDateChooser Data_Chiusura;
    private javax.swing.JLabel Label_Apertura;
    private javax.swing.JLabel Label_Chiusura;
    private javax.swing.JLabel Label_Ident;
    private javax.swing.JLabel Label_Intro;
    private javax.swing.JLabel Label_Operatore;
    private javax.swing.JLabel Nota_Apertura;
    private javax.swing.JLabel Nota_Chiusura;
    private javax.swing.JLabel Nota_Ident;
    private javax.swing.JLabel Nota_Operatore;
    private javax.swing.JPanel Pannello_Campi;
    private javax.swing.JPanel Pannello_Pulsanti;
    // End of variables declaration//GEN-END:variables
}
