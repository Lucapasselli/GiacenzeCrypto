package com.giacenzecrypto.giacenze_crypto;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.IntConsumer;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;

/**
 * La scheda <i>Dashboard</i>: schede riassuntive di un anno, la tabella di tutti gli anni e un grafico a barre.
 *
 * <p>È costruita a codice (niente {@code .form}) e aggiunta a {@code Principale.CDC} dopo {@code initComponents()}, come
 * {@link GUI_RT_Derivati}. Non legge né calcola nulla da sé: riceve un {@link Principale_Dashboard.Riepilogo} e i
 * contatori degli errori da {@code Principale}, e riporta indietro solo i due clic (<i>Aggiorna</i> e <i>Apri errori</i>). Le schede di
 * {@link Principale_Dashboard.Voce} si aprono con un clic nell'elenco dei movimenti che le compongono ({@link GUI_DashboardMovimenti}),
 * ricavato dai movimenti del riepilogo mostrato.
 * I colori vengono da {@code UIManager} e da {@link Tabelle}, quindi seguono qualunque tema senza confronti sul nome.</p>
 *
 * <p>I valori sono <b>informativi</b>: il quadro RT ha la sua elaborazione. Il testo in testa alla scheda lo dice.</p>
 *
 * <p>Il valore del patrimonio a inizio e fine anno è l'unica cosa lenta (può cercare prezzi): la scheda lo chiede a {@code Principale}
 * con {@link RichiestaValore} <b>solo per l'anno scelto</b>, mostra «calcolo in corso» e lo riceve con {@link #ValoreCalcolato}. Ogni
 * {@link #Imposta} apre una nuova «epoca»: una risposta di un'epoca vecchia (registro cambiato nel frattempo) si ignora.</p>
 */
final class GUI_Dashboard extends JPanel {

    /** Larghezza che serve a una scheda perché il suo testo stia intero: il numero di colonne si ricava da qui. */
    private static final int LARGHEZZA_SCHEDA = 295;
    private static final int COLONNE_MINIME = 2;
    private static final int COLONNE_MASSIME = 6;
    private static final String[] INTESTAZIONI = {"Anno", "Movimenti", "Costi di carico", "Corrispettivi", "Plusvalenze",
        "Minusvalenze", "Risultato netto", "Derivati", "Errori", "Dichiarazioni archiviate"};
    private static final int COLONNA_ERRORI = 8;
    private static final int COLONNA_DICHIARAZIONI = 9;

    /** Un importo nella tabella: il numero serve al colore, il testo a ciò che si vede. */
    private record Importo(BigDecimal valore, String testo, boolean colora) {
        @Override
        public String toString() {
            return testo;
        }
    }

    /** Chiede a {@code Principale} il valore di un anno (fuori dall'EDT), indicando l'epoca in cui lo si chiede. */
    @FunctionalInterface
    interface RichiestaValore {
        void richiedi(int anno, int epoca);
    }

    private static final DateTimeFormatter FORMATO_DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final Runnable aggiorna;
    private final Runnable apriErrori;
    private final RichiestaValore richiediValore;
    private final BiConsumer<String, String> apriTransazioni;
    private final JButton bottoneTransazioni = new JButton();
    private final java.util.function.Consumer<String> apriCostiNetti;
    private final JButton bottoneCostiNetti = new JButton();
    private final Map<Integer, Principale_Dashboard.ValoreAnno> valori = new HashMap<>();
    private final Map<Integer, String> rimandati = new HashMap<>();
    private final Set<Integer> richiesti = new HashSet<>();
    private int epoca;
    private final JLabel avviso = new JLabel(" ");
    /** I pulsanti di Transazioni Crypto per caricare i dati (CSV, wallet, API), aggiunti da {@link #AggiungiAzioni}. */
    private final JPanel azioni = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
    /** Il riquadro dei movimenti non salvati, in fondo alla testata, riempito da {@link #AggiungiSalvataggio}. */
    private final JPanel nonSalvati = new JPanel(new BorderLayout());
    private final JLabel titoloAnno = new JLabel();
    private final javax.swing.JComboBox<String> sceltaAnno = new javax.swing.JComboBox<>();
    /** Cosa si vede e in che ordine, scelto con <i>Personalizza</i> ({@link Principale_DashboardLayout}). */
    private List<Principale_DashboardLayout.Voce<Principale_DashboardLayout.Riquadro>> sceltaRiquadri =
            Principale_DashboardLayout.LeggiRiquadri();
    private List<Principale_DashboardLayout.Voce<Principale_DashboardLayout.Grafico>> sceltaGrafici =
            Principale_DashboardLayout.LeggiGrafici();
    private final JPanel riquadroTabella = new JPanel(new BorderLayout(0, 8));
    private final JPanel riquadroBarre = new JPanel(new BorderLayout(0, 4));
    private final JPanel parteBassa = new JPanel();
    private final JLabel nessunRiquadro = new JLabel("Tutti i riquadri e i grafici sono nascosti: si scelgono con Personalizza, in alto.");
    private final JPanel schede = new GrigliaSchede();
    private final DefaultTableModel modello = new DefaultTableModel(INTESTAZIONI, 0) {
        @Override
        public boolean isCellEditable(int riga, int colonna) {
            return false;
        }
    };
    private final JTable tabella = new JTable(modello);
    private final Grafico grafico = new Grafico(this::SelezionaAnno, this::ApriTransazioni);
    private final GUI_DashboardAndamento andamento = new GUI_DashboardAndamento();
    private final GUI_DashboardTorta torta = new GUI_DashboardTorta();
    private final GUI_DashboardTorta tortaGruppi = new GUI_DashboardTorta(true);

    private Principale_Dashboard.Riepilogo riepilogo;
    private Principale_Errori.Contatori errori;
    private int annoScelto;
    private boolean sincronizzando;

    /**
     * @param aggiorna eseguita dal pulsante <i>Aggiorna</i> (rilegge il registro)
     * @param apriErrori eseguita dal pulsante <i>Apri gli errori</i> (apre il dialogo degli errori del programma)
     * @param richiediValore chiede il valore di un anno (vedi {@link RichiestaValore})
     * @param apriTransazioni imposta il periodo (prima e ultima data, {@code yyyy-MM-dd}) e apre <i>Transazioni Crypto</i>
     * @param apriCostiNetti apre il dialogo dei costi netti (lo stesso di <i>Giacenze a data</i>, tutti i wallet) alla data
     *     {@code yyyy-MM-dd}
     */
    GUI_Dashboard(Runnable aggiorna, Runnable apriErrori, RichiestaValore richiediValore, BiConsumer<String, String> apriTransazioni,
            java.util.function.Consumer<String> apriCostiNetti) {
        super(new BorderLayout());
        this.aggiorna = aggiorna;
        this.apriErrori = apriErrori;
        this.richiediValore = richiediValore;
        this.apriTransazioni = apriTransazioni;
        this.apriCostiNetti = apriCostiNetti;
        Costruisci();
    }

    private void Costruisci() {
        JPanel contenuto = new JPanel();
        contenuto.setLayout(new BoxLayout(contenuto, BoxLayout.Y_AXIS));
        contenuto.setBorder(BorderFactory.createEmptyBorder(8, 14, 10, 14));

        // Testata su una riga: titolo e pulsanti di caricamento a sinistra, Personalizza e Aggiorna a destra; sotto una riga di
        // spiegazione e l'avviso, che occupa spazio solo quando c'è
        JLabel titolo = new JLabel("Dashboard");
        titolo.setFont(titolo.getFont().deriveFont(Font.BOLD, titolo.getFont().getSize2D() * 1.4f));
        titolo.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 16));
        JButton bottoneAggiorna = new JButton("Aggiorna", Icona("24_Aggiorna.png"));
        bottoneAggiorna.setToolTipText("Rilegge il registro e ricompone il riepilogo");
        bottoneAggiorna.addActionListener(e -> aggiorna.run());
        JButton bottonePersonalizza = new JButton("Personalizza", Icona("24_Modifica.png"));
        bottonePersonalizza.setToolTipText("Sceglie quali riquadri e grafici mostrare e in che ordine");
        bottonePersonalizza.addActionListener(e -> Personalizza());
        //GridBagLayout: i due pulsanti al centro dell'altezza della riga, come i pulsanti di caricamento
        JPanel destra = new JPanel(new java.awt.GridBagLayout());
        java.awt.GridBagConstraints posto = new java.awt.GridBagConstraints();
        posto.insets = new java.awt.Insets(0, 8, 0, 0);
        destra.add(bottonePersonalizza, posto);
        destra.add(bottoneAggiorna, posto);
        JPanel riga = new JPanel(new BorderLayout(0, 0));
        riga.add(titolo, BorderLayout.WEST);
        riga.add(azioni, BorderLayout.CENTER);
        riga.add(destra, BorderLayout.EAST);
        JTextArea spiegazione = TestoACapo("Quadro informativo dei risultati già calcolati: i quadri RT e W/RW hanno la loro elaborazione.");
        spiegazione.setForeground(UIManager.getColor("Label.disabledForeground"));
        avviso.setForeground(Tabelle.rosso);
        avviso.setVisible(false);
        JPanel sotto = new JPanel(new BorderLayout(0, 2));
        sotto.add(spiegazione, BorderLayout.NORTH);
        sotto.add(avviso, BorderLayout.SOUTH);
        sotto.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));
        JPanel testata = new JPanel(new BorderLayout(0, 0));
        testata.add(riga, BorderLayout.NORTH);
        testata.add(sotto, BorderLayout.CENTER);
        nonSalvati.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));
        nonSalvati.setVisible(false);
        testata.add(nonSalvati, BorderLayout.SOUTH);
        testata.setAlignmentX(Component.LEFT_ALIGNMENT);
        contenuto.add(testata);
        contenuto.add(Box.createVerticalStrut(8));

        // Le schede dell'anno scelto
        titoloAnno.setFont(titoloAnno.getFont().deriveFont(Font.BOLD, titoloAnno.getFont().getSize2D() * 1.25f));
        bottoneTransazioni.setIcon(Icona("24_Tabella.png"));
        bottoneTransazioni.addActionListener(e -> ApriTransazioni(annoScelto));
        bottoneTransazioni.setToolTipText("<html>Apre <i>Transazioni</i> con il periodo impostato su questo anno.<br>"
                + "<i>Azzera filtri</i> rimette il periodo di prima.<br>Vale anche il doppio clic su una riga o su una barra.</html>");
        JPanel intestazioneAnno = new JPanel(new BorderLayout(12, 0));
        //La scelta dell'anno non dipende dalla tabella e dal grafico per anno, che si possono nascondere
        sceltaAnno.setToolTipText("L'anno dei riquadri e dei grafici mese per mese");
        sceltaAnno.addActionListener(e -> {
            if (sincronizzando || riepilogo == null || sceltaAnno.getSelectedIndex() < 0) return;
            SelezionaAnno(AnnoDaVoce(sceltaAnno.getSelectedItem()));
        });
        JPanel sinistraAnno = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        sinistraAnno.add(titoloAnno);
        sinistraAnno.add(Box.createHorizontalStrut(12));
        sinistraAnno.add(sceltaAnno);
        intestazioneAnno.add(sinistraAnno, BorderLayout.WEST);
        bottoneCostiNetti.setIcon(Icona("24_CostiNetti.png"));
        bottoneCostiNetti.addActionListener(e -> apriCostiNetti.accept(DataCostiNetti(annoScelto, LocalDate.now()).toString()));
        bottoneCostiNetti.setToolTipText("<html>Costo medio netto, spese, vendite e profitti/perdite di ogni token, con tutti i wallet insieme<br>"
                + "(informativo, non fiscale). È lo stesso dialogo del pulsante <i>Costi netti</i> di <i>Giacenze a data</i>.</html>");
        JPanel destraAnno = new JPanel(new java.awt.GridBagLayout());
        java.awt.GridBagConstraints postoAnno = new java.awt.GridBagConstraints();
        postoAnno.insets = new java.awt.Insets(0, 8, 0, 0);
        destraAnno.add(bottoneCostiNetti, postoAnno);
        destraAnno.add(bottoneTransazioni, postoAnno);
        intestazioneAnno.add(destraAnno, BorderLayout.EAST);
        intestazioneAnno.setAlignmentX(Component.LEFT_ALIGNMENT);
        intestazioneAnno.setMaximumSize(new Dimension(Integer.MAX_VALUE, intestazioneAnno.getPreferredSize().height + 6));
        contenuto.add(intestazioneAnno);
        contenuto.add(Box.createVerticalStrut(6));
        schede.setAlignmentX(Component.LEFT_ALIGNMENT);
        contenuto.add(schede);
        contenuto.add(Box.createVerticalStrut(12));

        // Sotto i riquadri: la tabella di tutti gli anni e i grafici, nell'ordine scelto (DisponiParteBassa)
        nessunRiquadro.setAlignmentX(Component.LEFT_ALIGNMENT);
        nessunRiquadro.setForeground(UIManager.getColor("Label.disabledForeground"));
        contenuto.add(nessunRiquadro);
        JLabel titoloTabella = new JLabel("Tutti gli anni");
        titoloTabella.setFont(titoloTabella.getFont().deriveFont(Font.BOLD, titoloTabella.getFont().getSize2D() * 1.25f));
        PreparaTabella();
        riquadroTabella.add(titoloTabella, BorderLayout.NORTH);
        riquadroTabella.add(new JScrollPane(tabella), BorderLayout.CENTER);
        riquadroTabella.setPreferredSize(new Dimension(470, 290));
        riquadroBarre.add(TestoACapo("Plusvalenze (verde) e minusvalenze (rosso) di ogni anno.\nIl rombo è il risultato netto."),
                BorderLayout.NORTH);
        riquadroBarre.add(grafico, BorderLayout.CENTER);
        riquadroBarre.setPreferredSize(new Dimension(430, 250));
        parteBassa.setLayout(new BoxLayout(parteBassa, BoxLayout.Y_AXIS));
        parteBassa.setAlignmentX(Component.LEFT_ALIGNMENT);
        contenuto.add(parteBassa);
        DisponiParteBassa();

        JPanel base = new Pagina();
        base.add(contenuto, BorderLayout.NORTH);
        JScrollPane pagina = new JScrollPane(base);
        pagina.setBorder(BorderFactory.createEmptyBorder());
        pagina.getVerticalScrollBar().setUnitIncrement(24);
        add(pagina, BorderLayout.CENTER);
    }

    /**
     * Mette nella parte bassa la tabella e i grafici visibili, nell'ordine scelto, due per riga ({@link Principale_DashboardLayout#Righe}).
     * In una riga con la tabella la tabella prende lo spazio e l'altro elemento resta alla sua larghezza, due grafici si dividono la riga.
     * I componenti sono sempre gli stessi: si spostano, non si ricreano.
     */
    private void DisponiParteBassa() {
        parteBassa.removeAll();
        List<Principale_DashboardLayout.Grafico> visibili = Principale_DashboardLayout.Visibili(sceltaGrafici);
        for (List<Principale_DashboardLayout.Grafico> elementi : Principale_DashboardLayout.Righe(visibili)) {
            JPanel riga;
            int conTabella = elementi.indexOf(Principale_DashboardLayout.Grafico.TABELLA_ANNI);
            if (elementi.size() == 2 && conTabella >= 0) {
                riga = new JPanel(new BorderLayout(14, 0));
                //Aggiunti nell'ordine in cui si vedono, da sinistra
                if (conTabella == 1) riga.add(Componente(elementi.get(0)), BorderLayout.WEST);
                riga.add(Componente(Principale_DashboardLayout.Grafico.TABELLA_ANNI), BorderLayout.CENTER);
                if (conTabella == 0) riga.add(Componente(elementi.get(1)), BorderLayout.EAST);
            } else {
                riga = new JPanel(new java.awt.GridLayout(1, elementi.size(), 14, 0));
                for (Principale_DashboardLayout.Grafico g : elementi) riga.add(Componente(g));
            }
            int altezza = 0;
            for (Component c : riga.getComponents()) altezza = Math.max(altezza, c.getPreferredSize().height);
            riga.setPreferredSize(new Dimension(900, altezza));
            riga.setMaximumSize(new Dimension(Integer.MAX_VALUE, altezza + 40));
            riga.setAlignmentX(Component.LEFT_ALIGNMENT);
            if (parteBassa.getComponentCount() > 0) parteBassa.add(Box.createVerticalStrut(12));
            parteBassa.add(riga);
        }
        nessunRiquadro.setVisible(visibili.isEmpty() && Principale_DashboardLayout.Visibili(sceltaRiquadri).isEmpty());
        parteBassa.revalidate();
        parteBassa.repaint();
    }

    private JPanel Componente(Principale_DashboardLayout.Grafico g) {
        return switch (g) {
            case TABELLA_ANNI -> riquadroTabella;
            case BARRE_ANNI -> riquadroBarre;
            case CAPITALE_MESI -> andamento.RiquadroCapitale();
            case PLUSVALENZA_MESI -> andamento.RiquadroPlusvalenza();
            case TORTA_POSSEDIMENTI -> torta.Riquadro();
            case TORTA_GRUPPI -> tortaGruppi.Riquadro();
        };
    }

    /** Il dialogo di <i>Personalizza</i>: alla conferma salva la scelta in {@code personale.mv.db} e ridispone la Dashboard. */
    private void Personalizza() {
        GUI_DashboardPersonalizza d = new GUI_DashboardPersonalizza(javax.swing.SwingUtilities.getWindowAncestor(this), sceltaRiquadri,
                sceltaGrafici);
        d.setVisible(true);
        if (d.Riquadri() == null) return;
        sceltaRiquadri = d.Riquadri();
        sceltaGrafici = d.Grafici();
        Principale_DashboardLayout.Salva(sceltaRiquadri, sceltaGrafici);
        DisponiParteBassa();
        if (riepilogo != null) AggiornaSchede();
    }

    private static int AnnoDaVoce(Object voce) {
        try {
            return Integer.parseInt(String.valueOf(voce));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Un'icona di {@code /Images/} ricolorata per il tema (la Dashboard è costruita a codice, dopo il giro di {@code AdattaIconeAlTema}). */
    static javax.swing.Icon Icona(String nome) {
        return Icone.Adatta(new javax.swing.ImageIcon(GUI_Dashboard.class.getResource("/Images/" + nome)));
    }

    /**
     * Mette in testata una copia di ciascun pulsante: il clic lo preme ({@code doClick}), quindi la logica resta una sola, e testo,
     * icona, suggerimento, abilitazione e visibilità seguono quelli dell'originale (la versione dello Store nasconde le API, il
     * tema cambia le icone).
     */
    void AggiungiAzioni(javax.swing.AbstractButton... originali) {
        for (javax.swing.AbstractButton originale : originali) {
            if (azioni.getComponentCount() > 0) azioni.add(Box.createHorizontalStrut(8));
            azioni.add(Copia(originale));
        }
        azioni.revalidate();
    }

    /**
     * Il riquadro dei movimenti non salvati, in testata, con una copia di <i>Salva</i> e <i>Annulla</i> di Transazioni Crypto (le
     * copie li premono, come in {@link #AggiungiAzioni}). Si vede finché {@code salva} è abilitato: è lo stesso stato che alla chiusura
     * fa chiedere se salvare, quindi il riquadro non ha un interruttore suo. Non è fra i riquadri di <i>Personalizza</i>: non si
     * nasconde e non dipende dall'anno scelto.
     */
    void AggiungiSalvataggio(javax.swing.AbstractButton salva, javax.swing.AbstractButton annulla) {
        JPanel scheda = new JPanel(new BorderLayout(16, 0));
        Color fondo = UIManager.getColor("TextField.background");
        scheda.setBackground(fondo == null ? Color.WHITE : fondo);
        scheda.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Tabelle.rosso, 2),
                BorderFactory.createEmptyBorder(7, 10, 7, 10)));
        JLabel titolo = new JLabel("Movimenti non salvati");
        titolo.setFont(titolo.getFont().deriveFont(Font.BOLD, titolo.getFont().getSize2D() * 1.25f));
        titolo.setForeground(Tabelle.rosso);
        JTextArea testo = TestoACapo("Ci sono movimenti importati o modificati che non sono ancora stati salvati.\n"
                + "Salva li scrive nell'archivio, Annulla torna all'ultimo salvataggio.");
        JPanel scritte = new JPanel(new BorderLayout(0, 2));
        scritte.setOpaque(false);
        scritte.add(titolo, BorderLayout.NORTH);
        scritte.add(testo, BorderLayout.CENTER);
        //GridBagLayout: i due pulsanti al centro dell'altezza del riquadro
        JPanel pulsanti = new JPanel(new java.awt.GridBagLayout());
        pulsanti.setOpaque(false);
        java.awt.GridBagConstraints posto = new java.awt.GridBagConstraints();
        posto.insets = new java.awt.Insets(0, 8, 0, 0);
        pulsanti.add(Copia(salva), posto);
        pulsanti.add(Copia(annulla), posto);
        scheda.add(scritte, BorderLayout.CENTER);
        scheda.add(pulsanti, BorderLayout.EAST);
        nonSalvati.removeAll();
        nonSalvati.add(scheda, BorderLayout.CENTER);
        nonSalvati.setVisible(salva.isEnabled());
        salva.addPropertyChangeListener("enabled", e -> {
            nonSalvati.setVisible(salva.isEnabled());
            nonSalvati.revalidate();
            nonSalvati.repaint();
        });
    }

    /**
     * Una copia di un pulsante di un'altra scheda: il clic preme l'originale ({@code doClick}), quindi la logica resta una sola, e testo,
     * icona, suggerimento, abilitazione e visibilità seguono quelli dell'originale.
     */
    private static JButton Copia(javax.swing.AbstractButton originale) {
        JButton copia = new JButton(originale.getText(), Icone.Adatta(originale.getIcon()));
        copia.setToolTipText(originale.getToolTipText());
        copia.setPreferredSize(originale.getPreferredSize());
        copia.setEnabled(originale.isEnabled());
        copia.setVisible(originale.isVisible());
        copia.addActionListener(e -> originale.doClick());
        originale.addPropertyChangeListener(e -> {
            switch (e.getPropertyName()) {
                case "enabled" -> copia.setEnabled(originale.isEnabled());
                case "icon" -> copia.setIcon(Icone.Adatta(originale.getIcon()));
                case "text" -> copia.setText(originale.getText());
                case "ToolTipText" -> copia.setToolTipText(originale.getToolTipText());
                default -> {
                }
            }
        });
        originale.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentShown(java.awt.event.ComponentEvent e) {
                copia.setVisible(true);
            }

            @Override
            public void componentHidden(java.awt.event.ComponentEvent e) {
                copia.setVisible(false);
            }
        });
        return copia;
    }

    /**
     * Un testo descrittivo che va a capo alla larghezza che il contenitore gli dà, non a una larghezza fissa: una {@code JLabel} HTML con
     * {@code width} fissa restava di quella larghezza anche su una finestra stretta, e senza {@code width} calcolava l'altezza di una riga
     * sola. Il {@code \n} chiude una frase su una riga sua. Con lo stesso carattere e colore delle etichette, non selezionabile.
     */
    static JTextArea TestoACapo(String testo) {
        JTextArea area = new JTextArea(testo) {
            /** Va a capo, quindi può stringersi: il minimo di una JTextArea è la sua riga più lunga, e dentro uno scorrimento
             *  (SchedeAdattabili) farebbe comparire la barra orizzontale anche su un monitor grande. */
            @Override
            public Dimension getMinimumSize() {
                return new Dimension(120, super.getMinimumSize().height);
            }
        };
        area.setEditable(false);
        area.setFocusable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setOpaque(false);
        area.setBorder(BorderFactory.createEmptyBorder());
        area.setFont(UIManager.getFont("Label.font"));
        area.setForeground(UIManager.getColor("Label.foreground"));
        //Il cursore non deve portare a video questa riga: a ogni setText farebbe scorrere la pagina fino a qui. NEVER_UPDATE da solo non
        //basta, il testo del costruttore accoda uno scorrimento che arriva dopo, a pagina già disegnata (la Dashboard si apriva già scorsa)
        area.setCaret(new javax.swing.text.DefaultCaret() {
            @Override
            protected void adjustVisibility(Rectangle dove) {
            }
        });
        ((javax.swing.text.DefaultCaret) area.getCaret()).setUpdatePolicy(javax.swing.text.DefaultCaret.NEVER_UPDATE);
        return area;
    }

    /**
     * Le schede in una griglia con le colonne che la larghezza permette (da 2 a 6): su una finestra stretta la pagina non esce dai bordi
     * e su un monitor grande le righe sono meno e il resto della pagina si vede senza scorrere. Il numero di colonne si decide al
     * disegno e, se cambia, la pagina si rifà una volta sola (l'altezza dipende dalle colonne).
     */
    private static final class GrigliaSchede extends JPanel {
        GrigliaSchede() {
            super(new GridLayout(0, 4, 8, 8));
        }

        @Override
        public void doLayout() {
            GridLayout griglia = (GridLayout) getLayout();
            int colonne = Math.max(COLONNE_MINIME, Math.min(COLONNE_MASSIME, getWidth() / LARGHEZZA_SCHEDA));
            if (getWidth() > 0 && griglia.getColumns() != colonne) {
                griglia.setColumns(colonne);
                revalidate();
            }
            super.doLayout();
        }

        /** Senza questo la larghezza minima è quella di tutte le colonne affiancate e la pagina verrebbe tagliata a destra. */
        @Override
        public Dimension getMinimumSize() {
            return new Dimension(LARGHEZZA_SCHEDA * COLONNE_MINIME, super.getMinimumSize().height);
        }
    }

    /**
     * Il contenitore scorrevole: segue la larghezza della finestra (niente barra orizzontale) e lascia al contenuto la
     * sua altezza, senza stirarlo quando la finestra è più alta.
     */
    private static final class Pagina extends JPanel implements Scrollable {
        Pagina() {
            super(new BorderLayout());
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            // La finestra principale parte da qui (pack): chiedere tutta l'altezza della pagina la faceva più alta del monitor
            Dimension intera = getPreferredSize();
            return new Dimension(Math.min(intera.width, 1000), Math.min(intera.height, 560));
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibile, int orientamento, int direzione) {
            return 24;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibile, int orientamento, int direzione) {
            return Math.max(24, visibile.height - 24);
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    /** Stile come le altre tabelle del programma (righe alternate a tema, intestazione in grassetto) e colori dei risultati. */
    private void PreparaTabella() {
        tabella.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabella.setRowHeight(tabella.getRowHeight() + 6);
        tabella.setFillsViewportHeight(true);
        tabella.getTableHeader().setReorderingAllowed(false);
        Tabelle.Tabelle_ApplicaHeaderBoldCentrato(tabella);
        Tabelle.ColoraTabellaSemplice(tabella);
        final TableCellRenderer base = tabella.getDefaultRenderer(Object.class);
        tabella.setDefaultRenderer(Object.class, (t, valore, selezionata, fuoco, riga, colonna) -> {
            Component c = base.getTableCellRendererComponent(t, valore, selezionata, fuoco, riga, colonna);
            if (c instanceof JLabel etichetta) {
                etichetta.setHorizontalAlignment(colonna == 0 || colonna == COLONNA_DICHIARAZIONI ? SwingConstants.LEFT : SwingConstants.RIGHT);
                boolean totale = riga == t.getRowCount() - 1;
                etichetta.setFont(t.getFont().deriveFont(totale ? Font.BOLD : Font.PLAIN));
                if (!selezionata) {
                    Color colore = t.getForeground();
                    if (valore instanceof Importo i && i.colora() && i.valore() != null) {
                        colore = i.valore().signum() > 0 ? Tabelle.verdeScuro : i.valore().signum() < 0 ? Tabelle.rosso : colore;
                    }
                    if (colonna == COLONNA_ERRORI && valore instanceof Integer n && n > 0) colore = Tabelle.rosso;
                    etichetta.setForeground(colore);
                }
            }
            return c;
        });
        int[] larghezze = {90, 80, 120, 120, 120, 120, 120, 110, 70, 190};
        for (int i = 0; i < larghezze.length; i++) {
            tabella.getColumnModel().getColumn(i).setPreferredWidth(larghezze[i]);
        }
        tabella.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || sincronizzando || riepilogo == null) return;
            int riga = tabella.getSelectedRow();
            if (riga < 0) return;
            Object anno = modello.getValueAt(riga, 0);
            SelezionaAnno(anno instanceof Integer a ? a : 0);
        });
        tabella.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() != 2 || riepilogo == null) return;
                int riga = tabella.rowAtPoint(e.getPoint());
                if (riga < 0) return;
                Object anno = modello.getValueAt(riga, 0);
                ApriTransazioni(anno instanceof Integer a ? a : 0);
            }
        });
    }

    /**
     * Mostra il riepilogo.
     *
     * @param annoPreferito l'anno da selezionare se esiste, 0 per il totale storico, altrimenti (anche un valore negativo) il più recente
     */
    void Imposta(Principale_Dashboard.Riepilogo nuovo, int annoPreferito, Principale_Errori.Contatori contatori) {
        riepilogo = nuovo;
        errori = contatori;
        //Registro riletto: i valori dei patrimoni calcolati prima non valgono piu', e le risposte ancora in viaggio nemmeno
        epoca++;
        valori.clear();
        rimandati.clear();
        richiesti.clear();
        avviso.setText(" ");
        avviso.setVisible(false);
        modello.setRowCount(0);
        List<Principale_Dashboard.RigaAnno> anni = nuovo.anni();
        for (int i = anni.size() - 1; i >= 0; i--) {
            modello.addRow(Celle(anni.get(i)));
        }
        modello.addRow(Celle(nuovo.totale()));
        sincronizzando = true;
        try {
            sceltaAnno.removeAllItems();
            sceltaAnno.addItem("Totale storico");
            for (int i = anni.size() - 1; i >= 0; i--) sceltaAnno.addItem(Integer.toString(anni.get(i).anno()));
        } finally {
            sincronizzando = false;
        }
        if (annoPreferito == 0 || nuovo.anno(annoPreferito) != null) annoScelto = annoPreferito;
        else annoScelto = anni.isEmpty() ? 0 : anni.get(anni.size() - 1).anno();
        grafico.Imposta(anni, annoScelto);
        andamento.Imposta(nuovo, annoScelto);
        SelezionaRigaTabella();
        AggiornaSchede();
    }

    /** Il riepilogo è fermo mentre il registro si sta ricalcolando: si dice e si lascia quello che c'è. */
    void MostraAvviso(String testo) {
        avviso.setText(testo == null || testo.isBlank() ? " " : testo);
        avviso.setVisible(testo != null && !testo.isBlank());
    }

    /**
     * I contatori degli errori del programma cambiano anche senza che il registro cambi (i controlli sull'intero registro finiscono
     * dopo il caricamento della tabella): si riscrive solo la scheda che li mostra.
     */
    void ImpostaContatori(Principale_Errori.Contatori contatori) {
        if (contatori.equals(errori)) return;
        errori = contatori;
        if (riepilogo != null) AggiornaSchede(isShowing());
    }

    /** La scheda torna a video: se il valore dell'anno scelto non e' stato ancora chiesto (o era stato rimandato) lo si chiede ora. */
    void AlMostrarsi() {
        if (riepilogo != null) AggiornaSchede(true);
    }

    /** Il valore di un anno è pronto (sull'EDT). Una risposta di un'epoca vecchia si scarta. */
    void ValoreCalcolato(int anno, int epocaRichiesta, Principale_Dashboard.ValoreAnno valore) {
        if (epocaRichiesta != epoca) return;
        richiesti.remove(anno);
        valori.put(anno, valore);
        if (ServeAlloScelto(anno) && riepilogo != null) AggiornaSchede();
    }

    /** Il valore di un anno non si è potuto calcolare adesso: si scrive il motivo, e si riprova alla prossima scelta di quell'anno. */
    void ValoreRimandato(int anno, int epocaRichiesta, String motivo) {
        if (epocaRichiesta != epoca) return;
        richiesti.remove(anno);
        rimandati.put(anno, motivo);
        if (ServeAlloScelto(anno) && riepilogo != null) AggiornaSchede();
    }

    /** Il valore di quest'anno serve a ciò che si vede ora: alle schede dell'anno scelto o alla torta (per il totale storico è l'anno in corso). */
    private boolean ServeAlloScelto(int anno) {
        return anno == annoScelto || anno == Principale_Dashboard.AnnoValore(annoScelto, LocalDate.now());
    }

    /** Apre le transazioni dell'anno (0 = dal primo all'ultimo anno del registro). */
    private void ApriTransazioni(int anno) {
        if (riepilogo == null || riepilogo.anni().isEmpty()) return;
        if (anno != 0 && riepilogo.anno(anno) == null) return;
        int primo = anno == 0 ? riepilogo.anni().get(0).anno() : anno;
        int ultimo = anno == 0 ? riepilogo.anni().get(riepilogo.anni().size() - 1).anno() : anno;
        apriTransazioni.accept(primo + "-01-01", ultimo + "-12-31");
    }

    /**
     * La data dei costi netti per l'anno scelto: il 31 dicembre di un anno chiuso, oggi per l'anno in corso (o uno futuro) e per il
     * totale storico ({@code anno} = 0).
     */
    static LocalDate DataCostiNetti(int anno, LocalDate oggi) {
        return anno == 0 || anno >= oggi.getYear() ? oggi : LocalDate.of(anno, 12, 31);
    }

    /** @return l'anno scelto (0 = totale storico) */
    int AnnoScelto() {
        return annoScelto;
    }

    private void SelezionaAnno(int anno) {
        if (riepilogo == null || (anno != 0 && riepilogo.anno(anno) == null)) return;
        annoScelto = anno;
        //Riscegliere un anno e' il modo di riprovare un valore rimandato: anche quello dell'anno in corso del totale storico
        rimandati.remove(anno);
        rimandati.remove(Principale_Dashboard.AnnoValore(anno, LocalDate.now()));
        grafico.Imposta(riepilogo.anni(), annoScelto);
        andamento.Imposta(riepilogo, annoScelto);
        SelezionaRigaTabella();
        AggiornaSchede();
    }

    private void SelezionaRigaTabella() {
        sincronizzando = true;
        try {
            int riga = modello.getRowCount() - 1;
            for (int i = 0; i < modello.getRowCount() - 1; i++) {
                if (Integer.valueOf(annoScelto).equals(modello.getValueAt(i, 0))) {
                    riga = i;
                    break;
                }
            }
            if (riga >= 0) {
                tabella.setRowSelectionInterval(riga, riga);
                tabella.scrollRectToVisible(tabella.getCellRect(riga, 0, true));
            }
            sceltaAnno.setSelectedItem(annoScelto == 0 ? "Totale storico" : Integer.toString(annoScelto));
        } finally {
            sincronizzando = false;
        }
    }

    private static Object[] Celle(Principale_Dashboard.RigaAnno r) {
        return new Object[] {
            r.anno() == 0 ? "Totale storico" : (Object) r.anno(),
            r.movimenti(),
            new Importo(r.costi(), Principale_Dashboard.Euro(r.costi()), false),
            new Importo(r.corrispettivi(), Principale_Dashboard.Euro(r.corrispettivi()), false),
            new Importo(r.plusvalenze(), Principale_Dashboard.Euro(r.plusvalenze()), true),
            new Importo(r.minusvalenze(), Principale_Dashboard.Euro(r.minusvalenze()), true),
            new Importo(r.netto(), Principale_Dashboard.EuroConSegno(r.netto()), true),
            r.derivati() == null ? "-" : new Importo(r.derivati(), Principale_Dashboard.EuroConSegno(r.derivati()), true),
            r.errori().totale(),
            r.dichiarazioni().isEmpty() ? "nessuna" : r.dichiarazioni()
        };
    }

    //=== SCHEDE ===

    private void AggiornaSchede() {
        AggiornaSchede(true);
    }

    /** @param richiedi {@code false} per solo ridisegnare (scheda non a video): il calcolo del valore parte quando la scheda si mostra */
    private void AggiornaSchede(boolean richiedi) {
        schede.removeAll();
        nessunRiquadro.setVisible(Principale_DashboardLayout.Visibili(sceltaRiquadri).isEmpty()
                && Principale_DashboardLayout.Visibili(sceltaGrafici).isEmpty());
        Principale_Dashboard.RigaAnno r = annoScelto == 0 ? riepilogo.totale() : riepilogo.anno(annoScelto);
        titoloAnno.setText(annoScelto == 0 ? "Totale storico" : "Anno " + annoScelto);
        bottoneTransazioni.setText(annoScelto == 0 ? "Apri tutte le transazioni" : "Apri le transazioni del " + annoScelto);
        bottoneTransazioni.setEnabled(r != null && !riepilogo.anni().isEmpty());
        LocalDate oggi = LocalDate.now();
        LocalDate dataCosti = DataCostiNetti(annoScelto, oggi);
        bottoneCostiNetti.setText(dataCosti.equals(oggi) ? "Costi netti a oggi" : "Costi netti al " + dataCosti.format(FORMATO_DATA));
        bottoneCostiNetti.setEnabled(r != null && !riepilogo.anni().isEmpty());
        if (r == null) {
            schede.revalidate();
            schede.repaint();
            return;
        }
        java.util.Map<Principale_DashboardLayout.Riquadro, JPanel> fatte = new java.util.EnumMap<>(Principale_DashboardLayout.Riquadro.class);
        fatte.put(Principale_DashboardLayout.Riquadro.COSTI, Elenco(Scheda("Costi di carico", Principale_Dashboard.Euro(r.costi()), "Righe con effetto sul riepilogo", null),
                Principale_Dashboard.Voce.COSTI));
        fatte.put(Principale_DashboardLayout.Riquadro.CORRISPETTIVI, Elenco(Scheda("Corrispettivi", Principale_Dashboard.Euro(r.corrispettivi()), "Righe con effetto sul riepilogo", null),
                Principale_Dashboard.Voce.CORRISPETTIVI));
        fatte.put(Principale_DashboardLayout.Riquadro.NETTO, Elenco(Scheda("Plusvalenza netta cripto", Principale_Dashboard.EuroConSegno(r.netto()), "Plusvalenze meno minusvalenze",
                r.netto()), Principale_Dashboard.Voce.NETTO));
        JPanel derivati = Scheda("Redditi da derivati", r.derivati() == null ? "-" : Principale_Dashboard.EuroConSegno(r.derivati()),
                r.derivati() == null ? "Nessun derivato" : "A parte, non è nella plusvalenza", r.derivati());
        fatte.put(Principale_DashboardLayout.Riquadro.DERIVATI, r.derivati() == null ? derivati : Elenco(derivati, Principale_Dashboard.Voce.DERIVATI));
        fatte.put(Principale_DashboardLayout.Riquadro.PLUSVALENZE, Elenco(Scheda("Plusvalenze", Principale_Dashboard.EuroConSegno(r.plusvalenze()), "Solo le righe in guadagno",
                r.plusvalenze()), Principale_Dashboard.Voce.PLUSVALENZE));
        fatte.put(Principale_DashboardLayout.Riquadro.MINUSVALENZE, Elenco(Scheda("Minusvalenze", Principale_Dashboard.EuroConSegno(r.minusvalenze()), "Solo le righe in perdita",
                r.minusvalenze()), Principale_Dashboard.Voce.MINUSVALENZE));
        AggiungiSchedeValore(fatte);
        AggiungiSchedeCapitale(r, fatte);
        fatte.put(Principale_DashboardLayout.Riquadro.MOVIMENTI, Cliccabile(Scheda("Movimenti", Integer.toString(r.movimenti()), "Righe del registro, comprese le generate", null),
                annoScelto == 0 ? "Clic per aprire tutte le transazioni" : "Clic per aprire le transazioni del " + annoScelto,
                () -> ApriTransazioni(annoScelto)));
        fatte.put(Principale_DashboardLayout.Riquadro.WALLET, Scheda("Wallet", Integer.toString(r.wallet()), "Exchange e wallet distinti", null));
        fatte.put(Principale_DashboardLayout.Riquadro.DOCUMENTI, Scheda("Documenti", Integer.toString(r.documenti()), "Documenti di origine e di supporto", null));
        fatte.put(Principale_DashboardLayout.Riquadro.DICHIARAZIONI, Scheda("Dichiarazioni archiviate", r.dichiarazioni().isEmpty() ? "nessuna" : r.dichiarazioni(),
                annoScelto == 0 ? "In tutti gli anni" : "Dall'archivio delle dichiarazioni", null));
        fatte.put(Principale_DashboardLayout.Riquadro.ERRORI, SchedaErrori(r));
        int senzaData = riepilogo.senzaData();
        fatte.put(Principale_DashboardLayout.Riquadro.ANNI, Scheda("Anni nel registro", riepilogo.anni().isEmpty() ? "-"
                : riepilogo.anni().get(0).anno() + " - " + riepilogo.anni().get(riepilogo.anni().size() - 1).anno(),
                senzaData > 0 ? senzaData + " movimenti senza data, fuori dagli anni" : "Dal primo all'ultimo movimento", null));
        //Nell'ordine scelto, solo i visibili
        List<Principale_DashboardLayout.Riquadro> visibili = Principale_DashboardLayout.Visibili(sceltaRiquadri);
        for (Principale_DashboardLayout.Riquadro q : visibili) schede.add(fatte.get(q));
        schede.setVisible(!visibili.isEmpty());
        //Il valore (prezzi da cercare) si chiede solo se serve a qualcosa che si vede: uno dei due riquadri del valore (che non hanno senso
        //per il totale storico) o la torta dei possedimenti, che per il totale storico guarda l'anno in corso
        int annoValore = Principale_Dashboard.AnnoValore(annoScelto, oggi);
        boolean riquadriValore = annoScelto != 0 && (visibili.contains(Principale_DashboardLayout.Riquadro.VALORE_INIZIO)
                || visibili.contains(Principale_DashboardLayout.Riquadro.VALORE_FINE));
        boolean tortaVisibile = Principale_DashboardLayout.Visibili(sceltaGrafici).contains(Principale_DashboardLayout.Grafico.TORTA_POSSEDIMENTI)
                || Principale_DashboardLayout.Visibili(sceltaGrafici).contains(Principale_DashboardLayout.Grafico.TORTA_GRUPPI);
        //Un valore con i prezzi di adesso piu' vecchio di dieci minuti si chiede di nuovo (resta a video quello vecchio finche' non arriva il nuovo):
        //e' il momento in cui i prezzi in memoria sono scaduti, quindi la richiesta li scarica di nuovo
        Principale_Dashboard.ValoreAnno attuale = valori.get(annoValore);
        boolean scaduto = attuale != null && attuale.ConPrezziDiAdesso() && PrezziIstantanei.Scaduta(attuale.prezziIstante());
        boolean daRichiedere = (riquadriValore || tortaVisibile) && (attuale == null || scaduto) && !rimandati.containsKey(annoValore)
                && !richiesti.contains(annoValore);
        AggiornaTorta(annoValore);
        schede.revalidate();
        schede.repaint();
        //La richiesta parte per ultima: se risponde subito (anno rimandato) la scheda e' gia' completa
        if (daRichiedere && richiedi) {
            richiesti.add(annoValore);
            richiediValore.richiedi(annoValore, epoca);
        }
    }

    /**
     * Le due schede del valore delle cripto-attività a inizio e fine anno. Se il valore non c'è ancora lo scrive «in corso» o col motivo
     * del rinvio: chiederlo lo decide {@link #AggiornaSchede(boolean)}.
     */
    private void AggiungiSchedeValore(java.util.Map<Principale_DashboardLayout.Riquadro, JPanel> fatte) {
        final String nota = "A prezzi di mercato o personalizzati";
        if (annoScelto == 0) {
            fatte.put(Principale_DashboardLayout.Riquadro.VALORE_INIZIO, Scheda("Valore a inizio anno", "-", "Scegli un anno", null));
            fatte.put(Principale_DashboardLayout.Riquadro.VALORE_FINE, Scheda("Valore a fine anno", "-", "Scegli un anno", null));
            return;
        }
        Principale_Dashboard.ValoreAnno v = valori.get(annoScelto);
        if (v == null) {
            String motivo = rimandati.get(annoScelto);
            String simbolo = motivo != null ? "-" : "...";
            String sotto = motivo != null ? motivo : "Calcolo in corso, la scheda resta utilizzabile";
            fatte.put(Principale_DashboardLayout.Riquadro.VALORE_INIZIO, Scheda("Valore a inizio anno", simbolo, sotto, null, motivo != null));
            fatte.put(Principale_DashboardLayout.Riquadro.VALORE_FINE, Scheda("Valore a fine anno", simbolo, motivo != null ? "Premi Aggiorna o riseleziona l'anno" : "Cerco i prezzi", null));
            return;
        }
        String avvisoPrezzi = v.senzaPrezzo() > 0 ? "Prezzo non trovato per " + v.senzaPrezzo()
                + " asset, valore parziale" : null;
        fatte.put(Principale_DashboardLayout.Riquadro.VALORE_INIZIO, Scheda("Valore a inizio anno", Principale_Dashboard.Euro(v.inizio()), avvisoPrezzi != null ? avvisoPrezzi : nota, null,
                avvisoPrezzi != null));
        if (v.fine() == null) {
            fatte.put(Principale_DashboardLayout.Riquadro.VALORE_FINE, Scheda("Valore a fine anno", "-", "Anno appena iniziato", null));
        } else {
            boolean parziale = !v.fineAl().endsWith("-12-31");
            String data = nota;
            if (parziale) {
                data = "Al " + LocalDate.parse(v.fineAl()).format(FORMATO_DATA) + (v.ConPrezziDiAdesso()
                        ? ", prezzi di adesso (" + PrezziIstantanei.OraDi(v.prezziIstante()) + ")" + (v.daCache() > 0
                                ? ", " + v.daCache() + (v.daCache() == 1 ? " moneta" : " monete") + " con l'ultimo prezzo salvato" : "")
                        : ", anno in corso");
            }
            fatte.put(Principale_DashboardLayout.Riquadro.VALORE_FINE, Scheda("Valore a fine anno", Principale_Dashboard.Euro(v.fine()), avvisoPrezzi != null ? avvisoPrezzi : data, null,
                    avvisoPrezzi != null));
        }
    }

    /**
     * La torta dei possedimenti a fine periodo, dal valore dell'anno già calcolato (o il motivo per cui non c'è). Lo stesso valore delle
     * schede, quindi la torta somma al riquadro <i>Valore a fine anno</i>.
     */
    private void AggiornaTorta(int annoValore) {
        Principale_Dashboard.ValoreAnno v = valori.get(annoValore);
        if (v == null) {
            String motivo = rimandati.get(annoValore);
            String messaggio = motivo != null ? motivo + ". Premi Aggiorna o riseleziona l'anno" : "Calcolo in corso, cerco i prezzi";
            torta.Messaggio(messaggio);
            tortaGruppi.Messaggio(messaggio);
        } else if (v.composizione() == null) {
            torta.Messaggio("Anno appena iniziato");
            tortaGruppi.Messaggio("Anno appena iniziato");
        } else {
            long istante = v.ConPrezziDiAdesso() ? v.prezziIstante() : 0;
            torta.Imposta(v.composizione(), v.fineAl(), istante, v.daCache());
            tortaGruppi.Imposta(v.composizione(), v.perGruppo(), v.fineAl(), istante, v.daCache());
        }
    }

    /**
     * Le tre schede del capitale: investito e cashout dell'anno (o del totale storico) e capitale ancora a rischio a fine anno, cumulato
     * dal primo anno. Se il cashout supera l'investito il rischio è zero e la scheda dice di quanto. I depositi e prelievi non classificati
     * non sono nel conto: la scheda del rischio li dichiara in rosso, perché potrebbero cambiarlo.
     */
    private void AggiungiSchedeCapitale(Principale_Dashboard.RigaAnno r, java.util.Map<Principale_DashboardLayout.Riquadro, JPanel> fatte) {
        Principale_Dashboard.Capitale c = r.capitale();
        fatte.put(Principale_DashboardLayout.Riquadro.INVESTITO, Elenco(Scheda("Capitale investito", Principale_Dashboard.Euro(c.investito()),
                "Depositi FIAT e acquisti diretti, non i giroconti", null), Principale_Dashboard.Voce.INVESTITO));
        fatte.put(Principale_DashboardLayout.Riquadro.CASHOUT, Elenco(Scheda("Cashout e spese", Principale_Dashboard.Euro(c.cashout()),
                "Prelievi FIAT, cashout e carte, senza commissioni", null), Principale_Dashboard.Voce.CASHOUT));
        Principale_Dashboard.NonInclusi esclusi = Principale_Dashboard.NonInclusiFinoAnno(riepilogo, annoScelto);
        String periodo = annoScelto == 0 ? "dal primo anno a oggi" : "dal primo anno al " + annoScelto;
        String nota = c.oltreInvestito().signum() > 0
                ? "Nessun rischio: recuperati " + Principale_Dashboard.Euro(c.oltreInvestito()) + " oltre l'investito"
                : "Investito meno cashout " + periodo;
        String avviso = esclusi.Testo();
        JPanel s = Scheda("Capitale a rischio", Principale_Dashboard.Euro(c.aRischio()),
                avviso == null ? nota : "<html>" + nota + "<br>" + avviso + "</html>", null, avviso != null);
        s.setToolTipText("<html>Euro entrati dall'esterno meno euro usciti o spesi, cumulati " + periodo + ".<br>"
                + "Le commissioni non sono nel conto. Non è un dato fiscale.</html>");
        fatte.put(Principale_DashboardLayout.Riquadro.RISCHIO, s);
    }

    private JPanel SchedaErrori(Principale_Dashboard.RigaAnno r) {
        int globali = errori == null ? 0 : errori.totale();
        int n = annoScelto == 0 ? globali : r.errori().totale();
        String nota;
        if (annoScelto == 0) {
            nota = globali == 0 ? "Nessun errore segnalato" : "Tutto il registro, giacenze negative e collegamenti compresi";
        } else {
            Principale_Dashboard.ErroriAnno e = r.errori();
            StringBuilder dettaglio = new StringBuilder();
            Aggiungi(dettaglio, e.senzaPrezzo(), "senza prezzo");
            Aggiungi(dettaglio, e.nonClassificati(), "non classificati");
            Aggiungi(dettaglio, e.lifoMancante(), "LiFo mancante");
            nota = "<html>" + (n == 0 ? "Nessun errore in questo anno" : dettaglio)
                    + (globali > 0 ? "<br>Tutto il registro: " + globali : "") + "</html>";
        }
        JPanel s = Scheda("Errori del registro", Integer.toString(n), nota, null, n > 0);
        if (globali > 0) {
            JButton apri = new JButton("Apri gli errori", Icona("24_Attenzione.png"));
            apri.setToolTipText("Apre l'elenco degli errori di tutto il registro, non solo di questo anno");
            apri.addActionListener(e -> apriErrori.run());
            JPanel sotto = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 4));
            sotto.setOpaque(false);
            sotto.add(apri);
            s.add(sotto, BorderLayout.EAST);
        }
        return s;
    }

    /** Una scheda che con un clic apre l'elenco dei movimenti che la compongono, per l'anno scelto. */
    private JPanel Elenco(JPanel scheda, Principale_Dashboard.Voce voce) {
        return Cliccabile(scheda, "Clic per vedere i movimenti che compongono questo numero", () -> ApriElenco(voce));
    }

    private void ApriElenco(Principale_Dashboard.Voce voce) {
        if (riepilogo == null) return;
        GUI_DashboardMovimenti.Mostra(javax.swing.SwingUtilities.getWindowAncestor(this), voce,
                annoScelto == 0 ? "totale storico" : "anno " + annoScelto, riepilogo.Righe(voce, annoScelto));
    }

    /**
     * Rende cliccabile una scheda: mano come cursore, bordo evidenziato al passaggio, suggerimento. Il gestore va anche sui figli, perché
     * un'etichetta con un suggerimento proprio terrebbe per sé i clic.
     */
    private static JPanel Cliccabile(JPanel scheda, String suggerimento, Runnable azione) {
        javax.swing.border.Border normale = scheda.getBorder();
        Color accento = UIManager.getColor("Component.focusColor");
        javax.swing.border.Border evidenziato = BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(accento == null ? Tabelle.verdeScuro : accento, 1),
                BorderFactory.createEmptyBorder(7, 10, 7, 10));
        MouseAdapter gestore = new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (javax.swing.SwingUtilities.isLeftMouseButton(e)) azione.run();
            }

            @Override
            public void mouseEntered(MouseEvent e) {
                scheda.setBorder(evidenziato);
            }

            @Override
            public void mouseExited(MouseEvent e) {
                //Uscire dalla scheda verso un suo figlio genera anche questo: il bordo torna normale solo fuori dalla scheda
                java.awt.Point p = javax.swing.SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), scheda);
                if (!scheda.contains(p)) scheda.setBorder(normale);
            }
        };
        String testo = scheda.getToolTipText() == null ? suggerimento
                : scheda.getToolTipText().replace("</html>", "<br>" + suggerimento + "</html>");
        Aggancia(scheda, gestore, testo);
        return scheda;
    }

    private static void Aggancia(Component c, MouseAdapter gestore, String suggerimento) {
        c.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        c.addMouseListener(gestore);
        if (c instanceof javax.swing.JComponent j) j.setToolTipText(suggerimento);
        if (c instanceof java.awt.Container contenitore) {
            for (Component figlio : contenitore.getComponents()) Aggancia(figlio, gestore, suggerimento);
        }
    }

    private static void Aggiungi(StringBuilder sb, int quanti, String testo) {
        if (quanti <= 0) return;
        if (sb.length() > 0) sb.append(" · ");
        sb.append(quanti).append(' ').append(testo);
    }

    private static JPanel Scheda(String titolo, String valore, String nota, BigDecimal risultato) {
        return Scheda(titolo, valore, nota, risultato, false);
    }

    /** Una scheda: titolo piccolo, valore grande (colorato se è un risultato), nota (in rosso se è un avviso). */
    private static JPanel Scheda(String titolo, String valore, String nota, BigDecimal risultato, boolean avviso) {
        JPanel p = new JPanel(new BorderLayout(0, 1));
        Color fondo = UIManager.getColor("TextField.background");
        p.setBackground(fondo == null ? Color.WHITE : fondo);
        Color bordo = UIManager.getColor("Component.borderColor");
        p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(bordo == null ? Color.LIGHT_GRAY : bordo),
                BorderFactory.createEmptyBorder(7, 10, 7, 10)));
        JLabel t = new JLabel(titolo);
        t.setForeground(UIManager.getColor("Label.disabledForeground"));
        JLabel v = new JLabel("<html>" + valore.replace("&", "&amp;").replace("<", "&lt;") + "</html>");
        v.setFont(v.getFont().deriveFont(Font.BOLD, v.getFont().getSize2D() * 1.6f));
        if (risultato != null && risultato.signum() != 0) {
            v.setForeground(risultato.signum() > 0 ? Tabelle.verdeScuro : Tabelle.rosso);
        }
        JLabel n = new JLabel(nota);
        n.setFont(n.getFont().deriveFont(n.getFont().getSize2D() * 0.9f));
        n.setForeground(avviso ? Tabelle.rosso : UIManager.getColor("Label.disabledForeground"));
        p.add(t, BorderLayout.NORTH);
        p.add(v, BorderLayout.CENTER);
        p.add(n, BorderLayout.SOUTH);
        return p;
    }

    //=== GRAFICO ===

    /**
     * Barre per anno: la plusvalenza sopra lo zero, la minusvalenza sotto, un rombo sul risultato netto. Dipinto a mano come
     * {@link RT_GraficoPlusvalenze} (nessuna libreria), ma con i colori di {@code UIManager}: segue il tema senza confronti.
     * Un clic seleziona l'anno, il doppio clic apre le sue transazioni.
     */
    private static final class Grafico extends JPanel {
        private static final int MARGINE_SX = 62;
        private static final int MARGINE_DX = 10;
        private static final int MARGINE_SU = 10;
        private final IntConsumer sceltaAnno;
        private final IntConsumer doppioClic;
        private List<Principale_Dashboard.RigaAnno> anni = List.of();
        private int selezionato;

        Grafico(IntConsumer sceltaAnno, IntConsumer doppioClic) {
            this.sceltaAnno = sceltaAnno;
            this.doppioClic = doppioClic;
            setOpaque(true);
            setMinimumSize(new Dimension(260, 160));
            setToolTipText("");
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    int i = Indice(e.getX());
                    if (i < 0) return;
                    Grafico.this.sceltaAnno.accept(anni.get(i).anno());
                    if (e.getClickCount() == 2) Grafico.this.doppioClic.accept(anni.get(i).anno());
                }
            });
        }

        void Imposta(List<Principale_Dashboard.RigaAnno> nuovi, int anno) {
            anni = nuovi;
            selezionato = anno;
            repaint();
        }

        private int Indice(int x) {
            if (anni.isEmpty()) return -1;
            double fetta = (getWidth() - MARGINE_SX - MARGINE_DX) / (double) anni.size();
            int i = (int) Math.floor((x - MARGINE_SX) / fetta);
            return i >= 0 && i < anni.size() ? i : -1;
        }

        @Override
        public String getToolTipText(MouseEvent e) {
            int i = Indice(e.getX());
            if (i < 0) return null;
            Principale_Dashboard.RigaAnno r = anni.get(i);
            return "<html><b>" + r.anno() + "</b><br>Plusvalenze " + Principale_Dashboard.EuroConSegno(r.plusvalenze())
                    + "<br>Minusvalenze " + Principale_Dashboard.EuroConSegno(r.minusvalenze())
                    + "<br>Netto " + Principale_Dashboard.EuroConSegno(r.netto()) + "</html>";
        }

        @Override
        protected void paintComponent(Graphics g) {
            Color fondo = UIManager.getColor("TextField.background");
            setBackground(fondo == null ? Color.WHITE : fondo);
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                Color testo = UIManager.getColor("Label.foreground");
                Color griglia = UIManager.getColor("Component.borderColor");
                g2.setFont(UIManager.getFont("Label.font"));
                FontMetrics fm = g2.getFontMetrics();
                int w = getWidth();
                int h = getHeight();
                int margineGiu = fm.getHeight() + 8;
                int plotW = w - MARGINE_SX - MARGINE_DX;
                int plotH = h - MARGINE_SU - margineGiu;
                if (anni.isEmpty() || plotW < 40 || plotH < 40) {
                    g2.setColor(testo);
                    String m = "Nessun movimento";
                    g2.drawString(m, (w - fm.stringWidth(m)) / 2, h / 2);
                    return;
                }
                double max = 0;
                double min = 0;
                for (Principale_Dashboard.RigaAnno r : anni) {
                    max = Math.max(max, r.plusvalenze().doubleValue());
                    min = Math.min(min, r.minusvalenze().doubleValue());
                }
                if (max == min) max = min + 1;
                double intervallo = max - min;
                int zero = MARGINE_SU + (int) Math.round(max / intervallo * plotH);
                // Zero, massimo e minimo
                g2.setColor(griglia);
                g2.drawLine(MARGINE_SX, zero, MARGINE_SX + plotW, zero);
                g2.drawLine(MARGINE_SX, MARGINE_SU, MARGINE_SX + plotW, MARGINE_SU);
                g2.drawLine(MARGINE_SX, MARGINE_SU + plotH, MARGINE_SX + plotW, MARGINE_SU + plotH);
                g2.setColor(testo);
                Etichetta(g2, fm, max, MARGINE_SU);
                Etichetta(g2, fm, 0, zero);
                if (min < 0) Etichetta(g2, fm, min, MARGINE_SU + plotH);
                double fetta = plotW / (double) anni.size();
                int larghezza = (int) Math.min(fetta * 0.55, 46);
                for (int i = 0; i < anni.size(); i++) {
                    Principale_Dashboard.RigaAnno r = anni.get(i);
                    int centro = MARGINE_SX + (int) Math.round(fetta * (i + 0.5));
                    if (r.anno() == selezionato) {
                        Color sel = UIManager.getColor("Table.selectionBackground");
                        g2.setColor(sel == null ? griglia : new Color(sel.getRed(), sel.getGreen(), sel.getBlue(), 45));
                        g2.fillRect((int) Math.round(MARGINE_SX + fetta * i), MARGINE_SU, (int) Math.round(fetta), plotH);
                    }
                    int alto = MARGINE_SU + (int) Math.round((max - r.plusvalenze().doubleValue()) / intervallo * plotH);
                    int basso = MARGINE_SU + (int) Math.round((max - r.minusvalenze().doubleValue()) / intervallo * plotH);
                    g2.setColor(Tabelle.verdeScuro);
                    if (zero > alto) g2.fillRect(centro - larghezza / 2, alto, larghezza, zero - alto);
                    g2.setColor(Tabelle.rosso);
                    if (basso > zero) g2.fillRect(centro - larghezza / 2, zero, larghezza, basso - zero);
                    int yNetto = MARGINE_SU + (int) Math.round((max - r.netto().doubleValue()) / intervallo * plotH);
                    Polygon rombo = new Polygon(new int[] {centro, centro + 5, centro, centro - 5},
                            new int[] {yNetto - 5, yNetto, yNetto + 5, yNetto}, 4);
                    g2.setColor(testo);
                    g2.fillPolygon(rombo);
                    g2.setColor(fondo == null ? Color.WHITE : fondo);
                    g2.setStroke(new BasicStroke(1f));
                    g2.drawPolygon(rombo);
                    g2.setColor(testo);
                    String a = Integer.toString(r.anno());
                    g2.drawString(a, centro - fm.stringWidth(a) / 2, MARGINE_SU + plotH + fm.getAscent() + 4);
                }
            } finally {
                g2.dispose();
            }
        }

        private static void Etichetta(Graphics2D g2, FontMetrics fm, double valore, int y) {
            String s = GUI_DashboardAndamento.Compatto(valore);
            g2.drawString(s, MARGINE_SX - 6 - fm.stringWidth(s), y + fm.getAscent() / 2 - 1);
        }

    }
}
