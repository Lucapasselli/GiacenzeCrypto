package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale_RW_Vista.*;
import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JToggleButton;
import javax.swing.UIManager;
import javax.swing.table.TableModel;

/**
 * La disposizione della scheda <i>Valori e bollo (W/RW)</i> (24/12/2026): in alto l'anno e i totali, a sinistra i righi del quadro e il
 * dettaglio di quello scelto, a destra la riga di dettaglio con i valori da modificare, i movimenti e le correzioni.
 *
 * <p>Come {@link Principale_RT_Maschera}: i componenti restano quelli di {@code initComponents()} con i loro gestori. Un componente nuovo
 * va aggiunto a {@link Componenti} <b>e</b> in {@code Principale.RW_CostruisciMaschera} ({@code Principale_RW_MascheraTest}).</p>
 *
 * <p>Regole da non rompere:</p>
 * <ul>
 * <li><b>La scelta passa dalle tabelle</b>: chi vuole mostrare un rigo o una riga di dettaglio la seleziona, il resto si riempie da solo
 * ({@link Azioni#RigoScelto}, {@link Azioni#DettaglioScelto}).</li>
 * <li><b>L'anno è quello della tendina</b>, che non si vede: i pulsanti degli anni la cambiano e la seguono.</li>
 * <li><b>Numeri, trattini, nomi dei wallet e pastiglie sono solo disegno</b>: i modelli li leggono la fotografia del quadro, i PDF, l'Excel e
 * l'archivio. Le colonne si nascondono e si spostano nella vista, mai nel modello.</li>
 * <li>Quale errore si corregge per primo lo dice {@link Principale_RW_Vista.Correzione}, la stessa regola del pulsante.</li>
 * </ul>
 */
final class Principale_RW_Maschera {

    /** I componenti della scheda, creati da {@code initComponents()}. */
    static final class Componenti {
        JPanel pannello;
        JComboBox<String> anno;
        JButton calcola;
        JButton guida;
        JButton dichiarazione;
        JScrollPane scrollRighi;
        JTable righi;
        JScrollPane scrollDettaglio;
        JTable dettaglio;
        JLabel movimentiLabel;
        JTable movimenti;
        JButton correggi;
        JButton scam;
        JButton valoreIniziale;
        JButton valoreFinale;
        JCheckBox soloErrori;
        JLabel avviso;
        JLabel definitiva;
    }

    /** Quello che la scheda chiede a {@code Principale}. */
    interface Azioni {

        /** Riempie il dettaglio del rigo scelto. */
        void RigoScelto();

        /** Riempie i movimenti della riga di dettaglio scelta e accende i pulsanti che le servono. */
        void DettaglioScelto();

        /** Tutte le righe di dettaglio di un rigo, senza il filtro degli errori. */
        List<String[]> DettaglioDelRigo(int rigaModello);

        /** Apre <i>Giacenze a Data</i> sulla moneta della riga scelta, a fine anno. */
        void GiacenzeAData();
    }

    /** Ci sta il titolo con la somma su due righe. */
    static final int ALTEZZA_INTESTAZIONE = 46;
    /** Oltre questi righi l'elenco in alto scorre, per lasciare spazio al dettaglio. */
    private static final int RIGHI_A_VISTA = 7;
    private static final String VUOTO = "vuoto", DATI = "dati";
    private static final DateTimeFormatter QUANDO = DateTimeFormatter.ofPattern("dd/MM/yyyy 'alle' HH:mm");

    private final Componenti c;
    private final Azioni azioni;

    private final JLabel sottotitolo = MascheraUI.EtichettaPiccola(" ");
    private final JPanel anni = Bordo(0, 0), totali = Bordo(0, 0);
    private final JPanel avanzamento = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
    private final JLabel aPosto = Grande(" ", 0f), resto = new JLabel(" ");
    private final JProgressBar barra = new JProgressBar();
    private final CardLayout carte = new CardLayout();
    private final JPanel centro = new JPanel(carte);
    private final JLabel testoVuoto = Grande(" ", 2f);
    private final JTextArea spiegaVuoto = GUI_Dashboard.TestoACapo("");
    private final JLabel titoloDettaglio = Testuale(Grande(" ", 1f)), notaDettaglio = MascheraUI.EtichettaPiccola(" ");

    private final Pastiglia pastiglia = new Pastiglia();
    private final JPanel pastiglie = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
    private final JLabel titolo = Testuale(Grande(" ", 9f)), sotto = Testuale(new JLabel(" "));
    private SchedaUI.TestaMoneta testa;
    private final JTextArea aiuto = GUI_Dashboard.TestoACapo("");
    private final Striscia problema = new Striscia(SezioniUI.Colore.ARANCIO);
    private final JLabel iniziale = Grande("-", 3f), finale = Grande("-", 3f), quandoIniziale = MascheraUI.EtichettaPiccola(" "),
            quandoFinale = MascheraUI.EtichettaPiccola(" ");
    private final JButton giacenze = new JButton();
    private final VoceMovimento disegnoMovimenti = new VoceMovimento();
    private JPanel estremi, schedaMovimenti, schedaAzioni;

    private boolean calcolato = false, caricamento = false, daMostrare = false;
    private LocalDateTime calcolatoIl;
    /** Quante righe con un errore ha ogni rigo, per riga del modello. */
    private int[] errori = new int[0];
    /** Il rigo e la riga di dettaglio guardati per ultimi: dopo un calcolo si riprende da lì. */
    private String ultimoRigo, ultimoDettaglio;

    private Principale_RW_Maschera(Componenti c, Azioni azioni) {
        this.c = c;
        this.azioni = azioni;
    }

    static Principale_RW_Maschera Ricostruisci(Componenti c, Azioni azioni) {
        Principale_RW_Maschera m = new Principale_RW_Maschera(c, azioni);
        m.Costruisci();
        return m;
    }

    // ------------------------------------------------------------------------------------------------ costruzione

    private void Costruisci() {
        Pulisci(c.calcola, c.guida, c.dichiarazione, c.correggi, c.scam, c.valoreIniziale, c.valoreFinale);
        ComeStriscia(c.avviso, SezioniUI.Colore.ARANCIO);
        c.avviso.setText("I movimenti o le opzioni sono cambiati. Premi Calcola per aggiornare i numeri.");
        ComeStriscia(c.definitiva, SezioniUI.Colore.ROSSO);

        JPanel d = c.pannello;
        d.removeAll();
        d.setLayout(new BorderLayout(0, 10));
        d.setBorder(BorderFactory.createEmptyBorder(14, 18, 12, 18));
        JPanel alto = Bordo(0, 2);
        alto.add(Testata(), BorderLayout.NORTH);
        alto.add(Sopra(), BorderLayout.CENTER);
        d.add(alto, BorderLayout.NORTH);
        d.add(Centro(), BorderLayout.CENTER);

        c.righi.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !caricamento) MostraRigoScelto();
        });
        c.dettaglio.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !caricamento) MostraDettaglioScelto();
        });
        //il primo riempimento dopo un calcolo fatto da un'altra scheda aspetta che questa si veda
        d.addHierarchyListener(e -> {
            if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0 && d.isShowing() && daMostrare) Riprendi();
        });
        AggiornaStato();
    }

    private JPanel Testata() {
        JPanel titoli = Bordo(0, 2);
        titoli.add(Grande("Valori e bollo (W/RW)", 6f), BorderLayout.NORTH);
        titoli.add(sottotitolo, BorderLayout.CENTER);
        Primario(c.calcola, "Calcola", "Calcolatrice", "Calcola il quadro dell'anno scelto");
        c.calcola.setPreferredSize(null);
        c.calcola.setPreferredSize(new Dimension(c.calcola.getPreferredSize().width + 10, 32));
        JPanel t = Bordo(12, 0);
        t.add(titoli, BorderLayout.CENTER);
        t.add(Fila(6, Piatto(c.dichiarazione, "Vai alla dichiarazione", c.dichiarazione.getToolTipText()),
                Piatto(c.guida, "Guida", "Apre il manuale del W/RW"), c.calcola), BorderLayout.EAST);
        return t;
    }

    private JPanel Sopra() {
        RiempiAnni();
        //gli anni si aggiungono da soli quando ne finisce uno
        c.anno.getModel().addListDataListener(new javax.swing.event.ListDataListener() {
            @Override
            public void intervalAdded(javax.swing.event.ListDataEvent e) {
                RiempiAnni();
            }

            @Override
            public void intervalRemoved(javax.swing.event.ListDataEvent e) {
                RiempiAnni();
            }

            @Override
            public void contentsChanged(javax.swing.event.ListDataEvent e) {
                //è anche il segnale di una scelta fatta dal programma
                RiempiAnni();
                if (!calcolato) AggiornaStato();
            }
        });
        JPanel f = Bordo(10, 0);
        f.add(anni, BorderLayout.WEST);
        f.add(totali, BorderLayout.EAST);

        barra.setPreferredSize(new Dimension(200, 8));
        avanzamento.setOpaque(false);
        avanzamento.setBorder(BorderFactory.createEmptyBorder(0, -12, 0, 0));
        for (JComponent x : new JComponent[] {aPosto, barra, resto}) avanzamento.add(x);

        JPanel s = new JPanel(new GridBagLayout());
        s.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(10, 0, 0, 0);
        for (JComponent x : new JComponent[] {c.avviso, Riquadro(f, 8), c.definitiva, avanzamento}) s.add(x, g);
        return s;
    }

    private void RiempiAnni() {
        JToggleButton[] voci = new JToggleButton[c.anno.getItemCount()];
        for (int i = 0; i < voci.length; i++) voci[i] = new JToggleButton(c.anno.getItemAt(i), i == c.anno.getSelectedIndex());
        JPanel s = Selettore(voci, i -> {
            if (c.anno.getSelectedIndex() != i) c.anno.setSelectedIndex(i);
        });
        anni.removeAll();
        anni.add(s, BorderLayout.CENTER);
        anni.revalidate();
        anni.repaint();
    }

    private JPanel Centro() {
        JPanel vuoto = new JPanel(new GridBagLayout());
        vuoto.setOpaque(false);
        spiegaVuoto.setForeground(MascheraUI.ColoreSecondario());
        JPanel testi = MascheraUI.Colonna(6, testoVuoto, spiegaVuoto);
        testi.setPreferredSize(new Dimension(520, 90));
        vuoto.add(testi);
        //un testo che va a capo, prima di avere una larghezza, chiede un'altezza enorme: senza questo la pagina scorrerebbe
        vuoto.setMinimumSize(new Dimension(200, 90));

        c.soloErrori.setText("Solo da sistemare");
        c.soloErrori.setToolTipText("Mostra solo le righe del dettaglio con un errore da correggere");
        JToggleButton solo = Principale_GiacenzeaData_Maschera.Pillola(c.soloErrori);
        solo.setPreferredSize(new Dimension(solo.getPreferredSize().width, 30));
        JPanel testa = Bordo(10, 0);
        JPanel nome = new JPanel(new GridBagLayout());
        nome.setOpaque(false);
        nome.add(titoloDettaglio);
        nome.add(javax.swing.Box.createHorizontalStrut(10));
        nome.add(notaDettaglio);
        testa.add(nome, BorderLayout.WEST);
        testa.add(solo, BorderLayout.EAST);
        JPanel sotto = Bordo(0, 6);
        sotto.add(testa, BorderLayout.NORTH);
        sotto.add(c.scrollDettaglio, BorderLayout.CENTER);
        JPanel sinistra = Bordo(0, 10);
        sinistra.add(c.scrollRighi, BorderLayout.NORTH);
        sinistra.add(sotto, BorderLayout.CENTER);

        JPanel pieno = Bordo(14, 0);
        pieno.add(sinistra, BorderLayout.CENTER);
        pieno.add(Destra(), BorderLayout.EAST);
        centro.setOpaque(false);
        centro.add(vuoto, VUOTO);
        centro.add(pieno, DATI);
        PreparaTabelle();
        return centro;
    }

    /** Colonne, titoli e disegno. I modelli non cambiano, l'ordine a video sì. */
    private void PreparaTabelle() {
        JTable t = c.righi;
        SchedaUI.PreparaElenco(t, ALTEZZA_INTESTAZIONE);
        Colonna(t, R_RIGO, "Rigo", 110, 200, new Cella(Colonne.TESTO) {
            @Override
            String Testo(JTable tabella, Object v, int r) {
                return NomeRigoBreve(Principale_RW_Vista.Testo(v));
            }

            @Override
            String Suggerimento(JTable tabella, Object v, int r, String testo) {
                return "Gruppo wallet " + Principale_RW_Vista.Testo(v);
            }
        });
        Colonna(t, R_NATURA, "Che cosa", 96, 110, new Cella(Colonne.TESTO) {
            @Override
            String Testo(JTable tabella, Object v, int r) {
                return CheCosa(Principale_RW_Vista.Testo(v));
            }
        });
        Colonna(t, R_INIZIALE, "Valore iniziale", 96, 110, new Cella(Colonne.EURO));
        Colonna(t, R_FINALE, "Valore finale", 96, 110, new Cella(Colonne.EURO));
        Colonna(t, R_GIORNI, "Giorni", 56, 65, new Cella(Colonne.QUANTITA));
        Colonna(t, R_IMPOSTA, "Imposta", 74, 90, new Cella(Colonne.EURO) {
            @Override
            String Testo(JTable tabella, Object v, int r) {
                return "SI".equals(Principale_RW_Vista.Testo(tabella.getModel().getValueAt(r, R_BOLLO))) ? "già pagato" : super.Testo(tabella, v, r);
            }
        });
        Colonna(t, R_ERRORI, "Stato", 116, 125, new ColonnaPastiglie() {
            @Override
            Principale_RT_Vista.StatoAnno Stato(JTable tabella, int r) {
                boolean conErrori = ConErrori(tabella.getModel().getValueAt(r, R_ERRORI));
                return new Principale_RT_Vista.StatoAnno(StatoRigo(conErrori, r < errori.length ? errori[r] : 0),
                        conErrori ? SezioniUI.Colore.ARANCIO : SezioniUI.Colore.VERDE, "");
            }
        });
        Colonna(t, R_STATO, "Stato estero", 60, 80, new Cella(Colonne.TESTO));
        Nascondi(t, R_CHIAVE, R_BOLLO);
        Ordina(t, R_RIGO, R_NATURA, R_INIZIALE, R_FINALE, R_GIORNI, R_IMPOSTA, R_ERRORI, R_STATO);
        SegueLarghezza(t, c.scrollRighi, ALTEZZA_INTESTAZIONE);

        t = c.dettaglio;
        SchedaUI.PreparaElenco(t, ALTEZZA_INTESTAZIONE);
        Cella giorno = new Cella(Colonne.TESTO) {
            @Override
            String Testo(JTable tabella, Object v, int r) {
                return Giorno(Principale_RW_Vista.Testo(v));
            }

            @Override
            String Suggerimento(JTable tabella, Object v, int r, String testo) {
                return FunzioniDate.DataItaliana(Principale_RW_Vista.Testo(v));
            }
        };
        Cella gruppo = new Cella(Colonne.TESTO) {
            @Override
            String Testo(JTable tabella, Object v, int r) {
                return NomeGruppo(Principale_RW_Vista.Testo(v));
            }
        };
        Colonna(t, D_DATA_INI, "Dal", 82, 88, giorno);
        Colonna(t, D_GRUPPO_INI, "Da", 80, 100, gruppo);
        Colonna(t, D_MONETA_INI, "Moneta", 52, 70, new Cella(Colonne.TESTO));
        Colonna(t, D_QTA_INI, "Quantità", 66, 88, new Cella(Colonne.QUANTITA));
        Colonna(t, D_VALORE_INI, "Valore", 82, 96, new Cella(Colonne.EURO));
        Colonna(t, D_DATA_FIN, "Al", 82, 88, giorno);
        Colonna(t, D_GRUPPO_FIN, "A", 80, 100, gruppo);
        Colonna(t, D_MONETA_FIN, "Moneta", 56, 70, new Cella(Colonne.TESTO));
        Colonna(t, D_QTA_FIN, "Quantità", 66, 88, new Cella(Colonne.QUANTITA));
        Colonna(t, D_VALORE_FIN, "Valore", 82, 96, new Cella(Colonne.EURO));
        Colonna(t, D_GIORNI, "Giorni", 48, 55, new Cella(Colonne.QUANTITA));
        Colonna(t, D_CAUSALE, "Chiuso per", 72, 88, new Cella(Colonne.TESTO));
        Colonna(t, D_ERRORE, "Da sistemare", 110, 126, new ColonnaPastiglie() {
            @Override
            Principale_RT_Vista.StatoAnno Stato(JTable tabella, int r) {
                return StatoDettaglio(Principale_RW_Vista.Testo(tabella.getModel().getValueAt(r, D_ERRORE)));
            }

            @Override
            String Suggerimento(JTable tabella, int r) {
                return TestoErrore(Principale_RW_Vista.Testo(tabella.getModel().getValueAt(r, D_ERRORE))).replace('\n', ' ');
            }
        });
        Colonna(t, D_STATO, "Stato estero", 60, 80, new Cella(Colonne.TESTO));
        Nascondi(t, 0, D_ID_INI, D_ID_FIN, 16);
        Ordina(t, D_DATA_INI, D_GRUPPO_INI, D_MONETA_INI, D_QTA_INI, D_VALORE_INI, D_DATA_FIN, D_GRUPPO_FIN, D_MONETA_FIN, D_QTA_FIN, D_VALORE_FIN,
                D_GIORNI, D_CAUSALE, D_ERRORE, D_STATO);
        //i giorni di periodi diversi non si sommano
        t.putClientProperty("ColonneSenzaSomma", Set.of(0, D_GIORNI));
        t.putClientProperty("QtaPerToken", Map.of(D_QTA_INI, D_MONETA_INI, D_QTA_FIN, D_MONETA_FIN));
        SegueLarghezza(t, c.scrollDettaglio, ALTEZZA_INTESTAZIONE);
    }

    /** Mette le colonne del modello in quest'ordine, da sinistra; le altre restano in fondo. */
    private static void Ordina(JTable t, int... modello) {
        for (int i = 0; i < modello.length; i++) t.moveColumn(t.convertColumnIndexToView(modello[i]), i);
    }

    private static Principale_RT_Vista.StatoAnno StatoDettaglio(String errore) {
        if (Scam(errore)) return new Principale_RT_Vista.StatoAnno("SCAM", SezioniUI.Colore.GRIGIO, "");
        Correzione x = Correzione.Di(errore);
        if (x == Correzione.NESSUNA) return null;
        return new Principale_RT_Vista.StatoAnno(x.pastiglia, x == Correzione.GIACENZA_NEGATIVA ? SezioniUI.Colore.ROSSO : SezioniUI.Colore.ARANCIO, "");
    }

    private JScrollPane Destra() {
        pastiglie.setOpaque(false);
        pastiglie.add(pastiglia);
        testa = new SchedaUI.TestaMoneta(pastiglie, titolo);
        aiuto.setForeground(MascheraUI.ColoreSecondario());
        Primario(c.correggi, "Correggi", "Classifica", null);
        JPanel uno = Riquadro(MascheraUI.Colonna(8, pastiglie, testa.pannello, sotto, aiuto, problema, c.correggi), 12);

        estremi = new JPanel(new GridLayout(1, 2, 8, 0));
        estremi.setOpaque(false);
        estremi.add(Estremo("Valore iniziale", iniziale, quandoIniziale, c.valoreIniziale));
        estremi.add(Estremo("Valore finale", finale, quandoFinale, c.valoreFinale));

        ComeElencoBreve(c.movimenti, disegnoMovimenti);
        c.movimentiLabel.setText("MOVIMENTI COINVOLTI");
        c.movimentiLabel.setFont(UIManager.getFont("Label.font").deriveFont(java.awt.Font.BOLD, Math.max(10f, UIManager.getFont("Label.font").getSize2D() - 1.5f)));
        c.movimentiLabel.setForeground(MascheraUI.ColoreSecondario());
        JPanel m = Bordo(0, 6);
        m.add(c.movimentiLabel, BorderLayout.NORTH);
        m.add(c.movimenti, BorderLayout.CENTER);
        schedaMovimenti = Riquadro(m, 10);

        Icone.Imposta(giacenze, "Cerca");
        giacenze.addActionListener(e -> azioni.GiacenzeAData());
        JPanel altre = SezioniUI.Affiancati(2, 8, Azione(giacenze, "Giacenze a data", "Apre Giacenze a data sulla moneta di questa riga, a fine anno"),
                Azione(c.scam, "Identifica come SCAM", "Porta a Giacenze a data, dove il token si segna o si toglie dagli SCAM"));
        schedaAzioni = MascheraUI.Scheda("Altre azioni", altre, null);
        return ColonnaDestra(c.pannello, uno, estremi, schedaAzioni, schedaMovimenti);
    }

    private static JPanel Estremo(String nome, JLabel valore, JLabel quando, JButton modifica) {
        modifica.setText("Modifica");
        modifica.setToolTipText("Cambia il " + nome.toLowerCase() + " di questa riga");
        modifica.setPreferredSize(new Dimension(10, 30));
        JPanel z = Bordo(0, 6);
        z.add(MascheraUI.Colonna(2, MascheraUI.EtichettaPiccola(nome), valore, quando), BorderLayout.CENTER);
        z.add(modifica, BorderLayout.SOUTH);
        return Riquadro(z, 8);
    }

    // ------------------------------------------------------------------------------------------------ calcolo

    /** Da chiamare prima di svuotare le tabelle: finché il calcolo non è finito le selezioni che si perdono non contano. */
    void InizioCalcolo() {
        caricamento = true;
    }

    /** Da chiamare a calcolo finito: il rigo e la riga guardati prima restano scelti, così si riprende dal punto in cui si stava lavorando. */
    void FineCalcolo(boolean riuscito) {
        caricamento = false;
        calcolato = riuscito;
        calcolatoIl = riuscito ? LocalDateTime.now() : null;
        errori = new int[c.righi.getModel().getRowCount()];
        for (int r = 0; r < errori.length; r++) errori[r] = RigheConErrore(azioni.DettaglioDelRigo(r));
        AggiornaStato();
        if (c.pannello.isShowing()) Riprendi();
        else daMostrare = true;
    }

    /** Il quadro è stato svuotato perché l'anno è cambiato: i numeri di un anno non restano sotto un altro. */
    void Svuotato() {
        caricamento = false;
        calcolato = false;
        daMostrare = false;
        calcolatoIl = null;
        errori = new int[0];
        AggiornaStato();
    }

    private void Riprendi() {
        daMostrare = false;
        TableModel m = c.righi.getModel();
        int scelto = -1;
        for (int r = 0; r < m.getRowCount(); r++) {
            if (Testo(m.getValueAt(r, R_CHIAVE)).equals(ultimoRigo)) {
                scelto = r;
                break;
            }
            if (scelto < 0 && ConErrori(m.getValueAt(r, R_ERRORI))) scelto = r;
        }
        if (scelto < 0 && m.getRowCount() > 0) scelto = 0;
        if (scelto < 0) return;
        if (c.righi.getSelectedRow() == scelto) MostraRigoScelto();
        else c.righi.setRowSelectionInterval(scelto, scelto);
        c.righi.scrollRectToVisible(c.righi.getCellRect(scelto, 0, true));
    }

    private String Anno() {
        return Testo(c.anno.getSelectedItem());
    }

    private void AggiornaStato() {
        Totali t = Totali(c.righi.getModel());
        boolean pieno = calcolato && t.righi() > 0;
        sottotitolo.setText(calcolato ? "Calcolato il " + QUANDO.format(calcolatoIl) + ". Qui si guardano i numeri e si correggono gli errori."
                : "Qui si guardano i numeri e si correggono gli errori. La dichiarazione si prepara in Le mie dichiarazioni.");
        testoVuoto.setText(calcolato ? "Nel " + Anno() + " non ci sono righi" : "Il quadro del " + Anno() + " non è ancora calcolato");
        spiegaVuoto.setText(calcolato ? "Per quest'anno non risultano wallet con giacenze o movimenti da riportare nel W/RW."
                : "Premi Calcola per vedere i righi del quadro, i valori da cui vengono e gli errori da sistemare.");
        totali.removeAll();
        if (pieno) {
            JPanel f = SezioniUI.Fila(FlowLayout.RIGHT, 22, Importo("Valore iniziale", t.iniziale()), Importo("Valore finale", t.finale()), Importo("Bollo del " + Anno(), t.bollo()));
            if (t.conIvafe()) f.add(Importo("IVAFE", t.ivafe()));
            f.setToolTipText("Valori e bollo delle sole cripto-attività" + (t.conIvafe() ? ", l'IVAFE di liquidità e derivati è a parte" : ""));
            totali.add(f, BorderLayout.CENTER);
        }
        avanzamento.setVisible(pieno);
        aPosto.setText("Righi a posto " + t.APosto() + " di " + t.righi());
        barra.setMaximum(Math.max(1, t.righi()));
        barra.setValue(t.APosto());
        resto.setText(t.TestoStato());
        resto.setForeground(t.conErrori() == 0 ? Principale_GiacenzeaData_Maschera.Verde() : Principale_GiacenzeaData_Maschera.Arancio());

        boolean estero = false;
        for (int r = 0; r < c.righi.getModel().getRowCount(); r++) estero |= !Testo(c.righi.getModel().getValueAt(r, R_STATO)).isEmpty();
        if (estero) Colonna(c.righi, R_STATO, "Stato estero", 60, 80, null);
        else Nascondi(c.righi, R_STATO);
        int alte = c.righi.getTableHeader().getPreferredSize().height + Math.max(1, Math.min(RIGHI_A_VISTA, t.righi())) * c.righi.getRowHeight() + 3;
        c.scrollRighi.setPreferredSize(new Dimension(100, alte));
        c.scrollRighi.setMinimumSize(new Dimension(100, Math.min(alte, ALTEZZA_INTESTAZIONE + 2 * c.righi.getRowHeight())));
        AdattaScorrimento(c.righi, c.scrollRighi, ALTEZZA_INTESTAZIONE);
        carte.show(centro, pieno ? DATI : VUOTO);
        c.pannello.revalidate();
        c.pannello.repaint();
    }

    private static JPanel Importo(String nome, BigDecimal importo) {
        return Valore(nome, Principale_GiacenzeaData_Maschera.Euro(importo), null);
    }

    // ------------------------------------------------------------------------------------------------ rigo

    private void MostraRigoScelto() {
        int r = c.righi.getSelectedRow();
        if (r < 0) return;
        ultimoRigo = Testo(c.righi.getModel().getValueAt(r, R_CHIAVE));
        azioni.RigoScelto();
    }

    /** Da chiamare prima di svuotare la tabella del dettaglio. */
    void InizioDettaglio() {
        caricamento = true;
    }

    /** Da chiamare dopo averla riempita: mostra le colonne che servono e sceglie la riga di prima, o la prima con un errore. */
    void FineDettaglio() {
        caricamento = false;
        TableModel m = c.dettaglio.getModel();
        int r = c.righi.getSelectedRow(), righe = m.getRowCount();
        String gruppo = r < 0 ? "" : NomeGruppo(Testo(c.righi.getModel().getValueAt(r, R_RIGO)));
        titoloDettaglio.setText(r < 0 ? "" : NomeRigo(Testo(c.righi.getModel().getValueAt(r, R_RIGO))));
        int tutte = r < 0 ? 0 : azioni.DettaglioDelRigo(r).size();
        notaDettaglio.setText(righe < tutte ? righe + " di " + tutte + " righe" : righe == 0 ? "Nessuna quantità in quest'anno" : righe == 1 ? "1 riga" : righe + " righe, una per ogni quantità tenuta nello stesso periodo");

        boolean altroWallet = false, altraMoneta = false, estero = false;
        for (int i = 0; i < righe; i++) {
            String da = NomeGruppo(Testo(m.getValueAt(i, D_GRUPPO_INI))), a = NomeGruppo(Testo(m.getValueAt(i, D_GRUPPO_FIN)));
            altroWallet |= !da.isEmpty() && !da.equals(gruppo) || !a.isEmpty() && !a.equals(gruppo);
            String mi = Testo(m.getValueAt(i, D_MONETA_INI)), mf = Testo(m.getValueAt(i, D_MONETA_FIN));
            altraMoneta |= !mf.isEmpty() && !mf.equals(mi);
            estero |= !Testo(m.getValueAt(i, D_STATO)).isEmpty();
        }
        //wallet e moneta finali si vedono solo dove cambiano qualcosa: di solito ripetono quelli iniziali
        Mostra(altroWallet, D_GRUPPO_INI, "Da", 80, 100);
        Mostra(altroWallet, D_GRUPPO_FIN, "A", 80, 100);
        Mostra(altraMoneta, D_MONETA_FIN, "Moneta", 56, 70);
        Mostra(estero, D_STATO, "Stato estero", 60, 80);
        AdattaScorrimento(c.dettaglio, c.scrollDettaglio, ALTEZZA_INTESTAZIONE);

        int scelta = -1;
        for (int i = 0; i < c.dettaglio.getRowCount(); i++) {
            int k = c.dettaglio.convertRowIndexToModel(i);
            if (Chiave(m, k).equals(ultimoDettaglio)) {
                scelta = i;
                break;
            }
            if (scelta < 0 && Correzione.Di(Testo(m.getValueAt(k, D_ERRORE))) != Correzione.NESSUNA) scelta = i;
        }
        if (scelta < 0 && c.dettaglio.getRowCount() > 0) scelta = 0;
        if (scelta < 0) {
            c.dettaglio.clearSelection();
            MostraDettaglioScelto();
        } else {
            if (c.dettaglio.getSelectedRow() == scelta) MostraDettaglioScelto();
            else c.dettaglio.setRowSelectionInterval(scelta, scelta);
            c.dettaglio.scrollRectToVisible(c.dettaglio.getCellRect(scelta, 0, true));
        }
    }

    private void Mostra(boolean si, int modello, String titoloColonna, int minima, int preferita) {
        if (si) Colonna(c.dettaglio, modello, titoloColonna, minima, preferita, null);
        else Nascondi(c.dettaglio, modello);
    }

    // ------------------------------------------------------------------------------------------------ riga di dettaglio

    private void MostraDettaglioScelto() {
        int vista = c.dettaglio.getSelectedRow();
        boolean una = vista >= 0;
        for (JComponent x : new JComponent[] {pastiglie, sotto, estremi, schedaAzioni}) x.setVisible(una);
        aiuto.setVisible(!una);
        if (!una) {
            testa.Mostra("", null, false, null);
            titolo.setText("Nessuna riga selezionata");
            Carattere(3f);
            aiuto.setText(c.soloErrori.isSelected() ? "In questo rigo non c'è niente da sistemare."
                    : "Seleziona una riga del dettaglio per vederne i valori, i movimenti e correggere gli errori.");
            problema.setVisible(false);
            c.correggi.setVisible(false);
            Tabelle.Funzioni_PulisciTabella((javax.swing.table.DefaultTableModel) c.movimenti.getModel());
        } else {
            int riga = c.dettaglio.convertRowIndexToModel(vista);
            ultimoDettaglio = Chiave(c.dettaglio.getModel(), riga);
            azioni.DettaglioScelto();
            MostraDettaglio(riga);
        }
        boolean movimenti = c.movimenti.getRowCount() > 0;
        schedaMovimenti.setVisible(movimenti);
        if (movimenti) {
            Tabelle.AzzeraAltezzeRighe(c.movimenti);
            disegnoMovimenti.Riempi(c.movimenti.getModel(), 0);
            c.movimenti.setRowHeight(disegnoMovimenti.Altezza());
        }
        c.pannello.revalidate();
        c.pannello.repaint();
    }

    private void Carattere(float inPiu) {
        titolo.setFont(UIManager.getFont("Label.font").deriveFont(java.awt.Font.BOLD, UIManager.getFont("Label.font").getSize2D() + inPiu));
    }

    private void MostraDettaglio(int r) {
        TableModel m = c.dettaglio.getModel();
        String errore = Testo(m.getValueAt(r, D_ERRORE));
        Correzione x = Correzione.Di(errore);
        Principale_RT_Vista.StatoAnno s = StatoDettaglio(errore);
        if (s == null) pastiglia.Di("A posto", Principale_GiacenzeaData_Maschera.Verde());
        else pastiglia.Di(s.testo(), s.colore().Da());

        String monetaIni = Testo(m.getValueAt(r, D_MONETA_INI)), monetaFin = Testo(m.getValueAt(r, D_MONETA_FIN));
        String fine = (Quantita(m.getValueAt(r, D_QTA_FIN)) + " " + monetaFin).trim(), inizio = (Quantita(m.getValueAt(r, D_QTA_INI)) + " " + NomiNFT.InRiga(monetaIni)).trim();
        String t = fine.isEmpty() ? inizio : fine;
        titolo.setText(t);
        titolo.setToolTipText(t.length() > 26 ? Suggerimento(t) : null);
        Carattere(t.length() > 34 ? 0f : t.length() > 22 ? 4f : 9f);
        NomiNFT.Nft nft = NomiNFT.Di(fine.isEmpty() ? monetaIni : monetaFin);
        testa.Mostra(Quantita(m.getValueAt(r, fine.isEmpty() ? D_QTA_INI : D_QTA_FIN)), nft, nft != null, null);
        String da = Testo(m.getValueAt(r, D_DATA_INI)), a = Testo(m.getValueAt(r, D_DATA_FIN));
        String gruppoIni = NomeGruppo(Testo(m.getValueAt(r, D_GRUPPO_INI))), gruppoFin = NomeGruppo(Testo(m.getValueAt(r, D_GRUPPO_FIN)));
        String giorni = Quantita(m.getValueAt(r, D_GIORNI));
        List<String> dove = new ArrayList<>();
        dove.add(gruppoIni.isEmpty() || gruppoIni.equals(gruppoFin) ? gruppoFin : "Da " + gruppoIni + " a " + gruppoFin);
        dove.add(Periodo(da, a));
        if (!giorni.isEmpty()) dove.add(giorni + (giorni.equals("1") ? " giorno" : " giorni"));
        dove.removeIf(String::isBlank);
        sotto.setText(String.join(", ", dove));
        sotto.setToolTipText(monetaIni.equals(monetaFin) || inizio.isEmpty() ? null : "All'inizio erano " + inizio);

        if (Scam(errore)) problema.Mostra("Token SCAM", "Il quadro non lo conta.");
        else if (x == Correzione.NESSUNA) problema.Mostra("", "");
        else if (x == Correzione.ALTRO) problema.Mostra(x.pastiglia, TestoErrore(errore));
        else problema.Mostra(x.titolo, x.effetto);
        c.correggi.setVisible(x.Guidata());
        if (x.Guidata()) {
            c.correggi.setText(x.pulsante);
            IconaPrimario(c.correggi, x.icona);
        }

        iniziale.setText(Principale_GiacenzeaData_Maschera.Euro(Testo(m.getValueAt(r, D_VALORE_INI))));
        finale.setText(Principale_GiacenzeaData_Maschera.Euro(Testo(m.getValueAt(r, D_VALORE_FIN))));
        quandoIniziale.setText(FunzioniDate.DataItaliana(da) + (monetaIni.isEmpty() || monetaIni.equals(monetaFin) ? "" : ", " + inizio));
        quandoFinale.setText(FunzioniDate.DataItaliana(a));
        c.valoreIniziale.setEnabled(Modificabile(m.getValueAt(r, D_QTA_INI)));
        c.valoreFinale.setEnabled(Modificabile(m.getValueAt(r, D_QTA_FIN)));
        giacenze.setEnabled(!t.isEmpty() && !gruppoFin.isEmpty());
    }

    /** Un movimento coinvolto: che cosa si muove e quanto vale, sotto che movimento è e quando. */
    private static final class VoceMovimento extends Voce {
        private static final long serialVersionUID = 1L;

        @Override
        void Riempi(TableModel m, int r) {
            String esce = Gamba(m.getValueAt(r, 3)), entra = Gamba(m.getValueAt(r, 4));
            cosa.setText(esce.isEmpty() && entra.isEmpty() ? "Nessuna giacenza" : esce.isEmpty() ? entra : entra.isEmpty() ? esce : esce + " per " + entra);
            quanto.setText(Principale_GiacenzeaData_Maschera.Euro(Testo(m.getValueAt(r, 5))));
            dettaglio.setText(Tipo(Testo(m.getValueAt(r, 2))) + ", " + FunzioniDate.DataItaliana(Testo(m.getValueAt(r, 0))));
        }
    }
}
