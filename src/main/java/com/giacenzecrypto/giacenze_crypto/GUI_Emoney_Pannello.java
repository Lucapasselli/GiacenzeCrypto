package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.OpzioniUI.*;
import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import com.giacenzecrypto.giacenze_crypto.Principale_EmoneyVista.Elenchi;
import com.giacenzecrypto.giacenze_crypto.Principale_EmoneyVista.Token;
import java.awt.BorderLayout;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.LayoutManager;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.RowFilter;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

/**
 * La pagina <i>E-Money Token (EMT)</i> di Opzioni, scritta a mano (26/12/2026): i token in tabella, sotto le stablecoin dei movimenti che non ci sono, a destra quello
 * scelto con la data, che cosa cambia sui movimenti e come era nelle dichiarazioni presentate. I testi e i conti sono in {@link Principale_EmoneyVista}.
 *
 * <p>La tabella vera è {@code Principale.Mappa_EMoney}, che il motore legge: qui si rilegge dopo ogni modifica, e il token scelto si ritrova per nome.</p>
 */
public final class GUI_Emoney_Pannello extends JPanel implements Principale_Menu.ConOpzioni {

    private static final long serialVersionUID = 1L;

    /** Quello che la pagina chiede alla finestra. */
    interface Azioni {
        /**
         * Scrive i token nuovi o cambiati ({@code data|SI o NO}), toglie gli altri e rifà i calcoli una volta sola.
         */
        void Applica(Map<String, String> scrivi, Collection<String> togli);

        /** Il nome di un token da aggiungere, {@code null} se l'utente ha annullato. */
        String ChiediNome();

        boolean ConfermaTogli(String token);

        /** Il menu del tasto destro delle tabelle. */
        void Menu(JTable tabella, MouseEvent e);

        void Apri(Principale_Menu.Voce pagina);

        void Guida();
    }

    private static final int TOKEN = 0, FAMIGLIA = 1, DAL = 2, ESATTE = 3, MOVIMENTI = 4, SCAMBI = 5;
    private static final int ALTEZZA_INTESTAZIONE = 30;

    private final transient Azioni azioni;
    private final transient Prove prove = new Prove();
    private transient Collection<Dichiarazioni.Dichiarazione> archivio = List.of();
    private transient Elenchi elenchi;
    private transient List<Token> token = List.of();

    private final JTextField cerca = new JTextField(17);
    private final JLabel quanti = MascheraUI.EtichettaPiccola(" ");
    private final JButton rimetti = SezioniUI.Bottone("Rimetti com'era", "Annulla", "Torna alla tabella di prima"), aggiungi = SezioniUI.Bottone("Aggiungi un token", "Nuovo", null);
    private final Striscia striscia = new Striscia(SezioniUI.Colore.BLU, rimetti);
    private final Elenco dentro = new Elenco(false), fuori = new Elenco(true);
    private final JPanel vuoto = Riquadro(MascheraUI.Colonna(4, Grande("La tabella è vuota", 1f),
            Spento("Finché è vuota il programma tratta ogni stablecoin come le altre cripto.\nAggiungi qui i token che per te sono moneta elettronica, uno alla volta o più insieme con i pulsanti a destra.")), 14);
    private final JPanel titoloFuori = SezioniUI.Fila(FlowLayout.LEFT, 10, Grande("Stablecoin nei tuoi movimenti che non sono in tabella", 1f),
            MascheraUI.EtichettaPiccola("adesso il programma le tratta come le altre cripto"));
    private final Scheda scelta = new Scheda(null), effetto = new Scheda("Con i tuoi movimenti"), presentate = new Scheda("Dichiarazioni presentate"), insieme = new Scheda("Aggiungi più token insieme");
    private final JScrollPane colonnaDestra;

    private String scelto;
    private boolean riempimento;
    /** La tabella prima dell'ultima modifica fatta qui, con i totali di prima e di dopo. */
    private transient Map<String, String> prima, dopo;
    private transient TreeMap<String, BigDecimal> totaliPrima, totaliDopo;

    GUI_Emoney_Pannello(Azioni azioni) {
        this.azioni = azioni;
        setLayout(new BorderLayout(0, 10));
        setBorder(BorderFactory.createEmptyBorder(14, 18, 12, 18));
        add(Alto(), BorderLayout.NORTH);
        titoloFuori.setBorder(BorderFactory.createEmptyBorder(0, -10, 0, 0));
        colonnaDestra = ColonnaDestra(this, scelta.scheda, effetto.scheda, insieme.scheda, presentate.scheda);
        JPanel elenchiSinistra = new JPanel(new Uno_sotto_l_altro());
        elenchiSinistra.setOpaque(false);
        elenchiSinistra.add(vuoto);
        elenchiSinistra.add(dentro.scorri);
        elenchiSinistra.add(titoloFuori);
        elenchiSinistra.add(fuori.scorri);
        JPanel centro = Bordo(14, 0);
        centro.add(elenchiSinistra, BorderLayout.CENTER);
        centro.add(colonnaDestra, BorderLayout.EAST);
        add(centro, BorderLayout.CENTER);
        setMinimumSize(new Dimension(760, 380));
    }

    // ------------------------------------------------------------------------------------------------ costruzione

    private JPanel Alto() {
        JPanel titoli = Bordo(0, 2);
        titoli.add(Grande("E-Money Token (EMT)", 6f), BorderLayout.NORTH);
        titoli.add(MascheraUI.EtichettaPiccola("I token trattati come moneta elettronica: uno scambio con una cripto genera plusvalenza."), BorderLayout.CENTER);
        JButton guida = SezioniUI.Bottone("Guida", "Libro", null);
        guida.addActionListener(e -> azioni.Guida());
        JPanel testata = Bordo(12, 0);
        testata.add(titoli, BorderLayout.CENTER);
        testata.add(Fila(8, Piatto(guida, "Guida", "Apre il manuale con gli esempi")), BorderLayout.EAST);

        rimetti.addActionListener(e -> Rimetti());
        aggiungi.setName("emoney.aggiungi");
        Primario(aggiungi, "Aggiungi un token", "Nuovo", "Scrive il nome di un token da trattare come E-Money");
        aggiungi.setPreferredSize(Largo(aggiungi, 178, 32));
        aggiungi.addActionListener(e -> Nuovo());
        cerca.setName("emoney.cerca");
        cerca.putClientProperty("JTextField.placeholderText", "Cerca un token");
        cerca.putClientProperty("JTextField.showClearButton", true);
        cerca.setPreferredSize(new Dimension(cerca.getPreferredSize().width + 20, 30));
        cerca.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                Riempi();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                Riempi();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
            }
        });
        JPanel sinistra = SezioniUI.Fila(FlowLayout.LEFT, 12, aggiungi, quanti);
        sinistra.setBorder(BorderFactory.createEmptyBorder(0, -12, 0, 0));
        JPanel alto = new JPanel(new Pila(10));
        alto.setOpaque(false);
        alto.add(testata);
        alto.add(striscia);
        alto.add(new DueEstremi(sinistra, Fila(0, cerca)));
        return alto;
    }

    /** Una delle due tabelle. */
    private final class Elenco {
        final DefaultTableModel modello = new DefaultTableModel(new String[] {"Token", "Da dove viene", "E-Money dal", "Maiuscole esatte", "Nei tuoi movimenti", "Scambi con una cripto"}, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }

            @Override
            public Class<?> getColumnClass(int c) {
                return c >= MOVIMENTI ? Integer.class : String.class;
            }
        };
        final JTable tabella = new JTable(modello);
        final TableRowSorter<DefaultTableModel> ordine = new TableRowSorter<>(modello);
        final JScrollPane scorri = new JScrollPane(tabella);

        /** @param fuori la tabella dei token che mancano, senza data e maiuscole */
        Elenco(boolean fuori) {
            tabella.setRowSorter(ordine);
            tabella.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            tabella.putClientProperty("ColonneSenzaSomma", Set.of(TOKEN, FAMIGLIA, DAL, ESATTE, MOVIMENTI, SCAMBI));
            Tabelle.Tabelle_InizializzaHeader(tabella);
            Tabelle.ColoraTabellaSemplice(tabella);
            PreparaElenco(tabella, ALTEZZA_INTESTAZIONE);
            Colonna(tabella, TOKEN, "Token", 80, 130, new Cella(Colonne.TESTO));
            Colonna(tabella, FAMIGLIA, "Da dove viene", 110, 170, new Cella(Colonne.TESTO));
            Colonna(tabella, DAL, "E-Money dal", 90, 120, new Cella(Colonne.TESTO) {
                @Override
                String Testo(JTable t, Object valore, int rigaModello) {
                    return valore instanceof String d && Principale_EmoneyVista.Da(d).equals("da sempre") && !d.isEmpty() ? "Da sempre" : super.Testo(t, valore, rigaModello);
                }
            });
            Colonna(tabella, ESATTE, "Maiuscole esatte", 116, 126, new Cella(Colonne.TESTO));
            Colonna(tabella, MOVIMENTI, "Nei tuoi movimenti", 126, 140, new Numeri());
            Colonna(tabella, SCAMBI, "Scambi con una cripto", 146, 160, new Numeri());
            if (fuori) Nascondi(tabella, DAL, ESATTE);
            else scorri.getViewport().addComponentListener(new java.awt.event.ComponentAdapter() {
                /** Su una finestra stretta le maiuscole, che si leggono anche a destra, lasciano il posto ai conti. */
                @Override
                public void componentResized(java.awt.event.ComponentEvent e) {
                    if (scorri.getViewport().getWidth() < 690) Nascondi(tabella, ESATTE);
                    else Colonna(tabella, ESATTE, "Maiuscole esatte", 116, 126, null);
                }
            });
            SegueLarghezza(tabella, scorri, ALTEZZA_INTESTAZIONE);
            tabella.getSelectionModel().addListSelectionListener(e -> {
                if (e.getValueIsAdjusting() || riempimento || tabella.getSelectedRow() < 0) return;
                Scegli((String) modello.getValueAt(tabella.convertRowIndexToModel(tabella.getSelectedRow()), TOKEN));
            });
            tabella.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseReleased(MouseEvent e) {
                    azioni.Menu(tabella, e);
                }
            });
        }

        void Riempi(List<Token> l) {
            modello.setRowCount(0);
            for (Token t : l) modello.addRow(new Object[] {t.nome(), t.famiglia().nome, t.dal(), t.esatte() ? "Sì" : "", t.movimenti(), t.scambi()});
            String testo = Principale_Menu.Normalizza(cerca.getText());
            ordine.setRowFilter(testo.isEmpty() ? null : new RowFilter<>() {
                @Override
                public boolean include(Entry<? extends DefaultTableModel, ? extends Integer> e) {
                    return Principale_Menu.Normalizza(e.getStringValue(TOKEN) + " " + e.getStringValue(FAMIGLIA)).contains(testo);
                }
            });
        }

        boolean Seleziona(String nome) {
            for (int r = 0; r < tabella.getRowCount(); r++) {
                if (!modello.getValueAt(tabella.convertRowIndexToModel(r), TOKEN).equals(nome)) continue;
                tabella.setRowSelectionInterval(r, r);
                tabella.scrollRectToVisible(tabella.getCellRect(r, 0, true));
                return true;
            }
            tabella.clearSelection();
            return false;
        }

        int Alta() {
            return ALTEZZA_INTESTAZIONE + Math.max(1, tabella.getRowCount()) * tabella.getRowHeight() + 3;
        }
    }

    /** Un numero che a zero lascia la cella vuota. */
    private static final class Numeri extends Cella {
        Numeri() {
            super(Colonne.QUANTITA);
        }

        @Override
        String Testo(JTable t, Object valore, int rigaModello) {
            return valore instanceof Integer i && i > 0 ? Principale_SituazioneImport.Numero(i) : "";
        }
    }

    /** Le due tabelle alte quanto serve alle loro righe: se non ci stanno insieme si dividono lo spazio, e scorrono. */
    private final class Uno_sotto_l_altro implements LayoutManager {
        private static final int SPAZIO = 12;

        @Override
        public void addLayoutComponent(String nome, java.awt.Component c) {
        }

        @Override
        public void removeLayoutComponent(java.awt.Component c) {
        }

        @Override
        public Dimension preferredLayoutSize(Container k) {
            return new Dimension(500, 300);
        }

        @Override
        public Dimension minimumLayoutSize(Container k) {
            return new Dimension(380, 220);
        }

        @Override
        public void layoutContainer(Container k) {
            int w = k.getWidth(), h = k.getHeight(), y = 0;
            boolean sotto = fuori.scorri.isVisible();
            int titolo = titoloFuori.getPreferredSize().height, due = sotto ? fuori.Alta() : 0, resto = h - (sotto ? SPAZIO + titolo + 6 : 0);
            if (vuoto.isVisible()) {
                int alto = vuoto.getPreferredSize().height;
                vuoto.setBounds(0, 0, w, alto);
                y = alto;
            } else {
                int uno = dentro.Alta();
                if (uno + due > resto) {
                    due = Math.min(due, Math.max(ALTEZZA_INTESTAZIONE + 60, resto / 3));
                    uno = Math.min(uno, resto - due);
                }
                dentro.scorri.setBounds(0, 0, w, uno);
                y = uno;
            }
            if (!sotto) return;
            y += SPAZIO;
            titoloFuori.setBounds(0, y, w, titolo);
            y += titolo + 6;
            fuori.scorri.setBounds(0, y, w, Math.max(ALTEZZA_INTESTAZIONE, Math.min(due, h - y)));
        }
    }

    // ------------------------------------------------------------------------------------------------ dati

    /** Rilegge la tabella, i movimenti e le dichiarazioni. Da chiamare quando la pagina si apre. */
    void Aggiorna() {
        archivio = Archivio();
        elenchi = Elenchi.Carica();
        //la striscia parla della tabella lasciata da qui: se è cambiata da un'altra parte non è più vera
        if (dopo != null && !dopo.equals(Adesso())) prima = null;
        Rileggi();
    }

    private void Rileggi() {
        token = Principale_EmoneyVista.Token(Principale.MappaCryptoWallet.values(), Principale.Mappa_EMoney, Principale.Mappa_EMoney_CaseSensitive, elenchi);
        if (scelto == null || token.stream().noneMatch(t -> t.nome().equals(scelto))) scelto = token.isEmpty() ? null : token.get(0).nome();
        if (prima == null) striscia.Mostra("", "");
        else striscia.Mostra(Principale_EmoneyVista.CheCosaHaiFatto(prima, dopo), Manuale() ? "Le plusvalenze cambiano quando premi «Ricalcola Plusvalenze» in Transazioni." : Principale_OpzioniVista.Differenza(totaliPrima, totaliDopo));
        Riempi();
        MostraScelto(false);
    }

    private static boolean Manuale() {
        return Principale_OpzioniVista.Valore(Principale_OpzioniVista.MANUALE).equals(Principale_OpzioniVista.SI);
    }

    private static Map<String, String> Adesso() {
        Map<String, String> m = new LinkedHashMap<>();
        Principale.Mappa_EMoney.forEach((t, d) -> m.put(t, d + "|" + ("SI".equalsIgnoreCase(Principale.Mappa_EMoney_CaseSensitive.get(t)) ? "SI" : "NO")));
        return m;
    }

    private void Riempi() {
        riempimento = true;
        try {
            List<Token> si = token.stream().filter(Token::InTabella).toList(), no = token.stream().filter(t -> !t.InTabella()).toList();
            dentro.Riempi(si);
            fuori.Riempi(no);
            dentro.scorri.setVisible(!si.isEmpty());
            vuoto.setVisible(si.isEmpty());
            fuori.scorri.setVisible(!no.isEmpty());
            titoloFuori.setVisible(!no.isEmpty());
            quanti.setText(si.size() + " token in tabella");
            dentro.Seleziona(scelto);
            fuori.Seleziona(scelto);
        } finally {
            riempimento = false;
        }
        revalidate();
        repaint();
    }

    private void Scegli(String nome) {
        scelto = nome;
        riempimento = true;
        dentro.Seleziona(nome);
        fuori.Seleziona(nome);
        riempimento = false;
        MostraScelto(false);
        SwingUtilities.invokeLater(() -> colonnaDestra.getVerticalScrollBar().setValue(0));
    }

    // ------------------------------------------------------------------------------------------------ modifiche

    /** @param nuova la tabella intera come deve diventare */
    private void Cambia(Map<String, String> nuova, String daScegliere) {
        Map<String, String> era = Adesso(), scrivi = new LinkedHashMap<>();
        nuova.forEach((t, v) -> {
            if (!v.equals(era.get(t))) scrivi.put(t, v);
        });
        List<String> togli = era.keySet().stream().filter(t -> !nuova.containsKey(t)).toList();
        if (scrivi.isEmpty() && togli.isEmpty()) return;
        TreeMap<String, BigDecimal> totali = Totali();
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            azioni.Applica(scrivi, togli);
        } finally {
            setCursor(null);
        }
        prima = era;
        dopo = Adesso();
        totaliPrima = totali;
        totaliDopo = Totali();
        if (daScegliere != null) scelto = daScegliere;
        Rileggi();
    }

    private static TreeMap<String, BigDecimal> Totali() {
        return Principale_OpzioniVista.PerAnno(Principale.MappaCryptoWallet.values());
    }

    private void Rimetti() {
        if (prima == null) return;
        Cambia(prima, null);
        prima = null;
        Rileggi();
    }

    private void Metti(String nome, String valore) {
        Map<String, String> m = Adesso();
        m.put(nome, valore);
        Cambia(m, nome);
    }

    private void Nuovo() {
        String nome = azioni.ChiediNome();
        if (nome == null || nome.isBlank()) return;
        nome = nome.trim();
        String gia = Principale_EmoneyVista.Riconosciuto(nome, Principale.Mappa_EMoney, Principale.Mappa_EMoney_CaseSensitive);
        cerca.setText("");
        if (gia != null) {
            Scegli(gia);
            Messaggi.WarningMessage("Token esistente", "In tabella c'è già " + gia + ".", SwingUtilities.getWindowAncestor(this));
            return;
        }
        Metti(nome, Principale_EmoneyVista.DA_SEMPRE + "|NO");
    }

    // ------------------------------------------------------------------------------------------------ la scheda di destra

    /** @param calcola {@code true} se l'utente ha chiesto la prova, anche se ci vuole qualche secondo */
    private void MostraScelto(boolean calcola) {
        Token t = token.stream().filter(x -> x.nome().equals(scelto)).findFirst().orElse(null);
        scelta.Mostra(9, t == null ? List.of(Titolone("Nessun token", 5f), Spento("Aggiungi un token per vedere che cosa cambia.")) : CheCosE(t));
        effetto.Mostra(9, t == null ? List.of() : Effetto(t, calcola));
        insieme.Mostra(8, Insieme());
        presentate.Mostra(8, t == null ? List.of() : Presentate(InArchivio(t), () -> azioni.Apri(Principale_Menu.Voce.ARCHIVIO)));
        revalidate();
        repaint();
    }

    private List<String> InArchivio(Token t) {
        Map<String, List<String>> m = new TreeMap<>(java.util.Comparator.reverseOrder());
        for (Dichiarazioni.Dichiarazione d : archivio) {
            String s = d.Definitiva ? Principale_EmoneyVista.Archiviato(t.nome(), d) : null;
            if (s == null) continue;
            List<String> q = m.computeIfAbsent(d.Anno + "|" + s, k -> new ArrayList<>());
            String quadro = d.Fam == Dichiarazioni.Famiglia.RT ? "T/RT" : "W/RW";
            if (!q.contains(quadro)) q.add(quadro);
        }
        List<String> l = new ArrayList<>();
        m.forEach((k, q) -> l.add(k.substring(0, 4) + ", " + String.join(" e ", q.stream().sorted().toList()) + ": " + k.substring(5)));
        return l;
    }

    private List<JComponent> CheCosE(Token t) {
        List<JComponent> l = new ArrayList<>();
        Pastiglia p = new Pastiglia();
        p.Di(t.InTabella() ? "E-Money " + Principale_EmoneyVista.Da(t.dal()) : "Non è in tabella", (t.InTabella() ? SezioniUI.Colore.VERDE : SezioniUI.Colore.GRIGIO).Da());
        l.add(SezioniUI.Fila(FlowLayout.LEFT, 0, p));
        l.add(Titolone(t.nome(), 5f));
        l.add(GUI_Dashboard.TestoACapo(Principale_EmoneyVista.CheCosE(t, elenchi)));
        if (!t.InTabella()) {
            String da = elenchi.mica().decorrenza();
            l.add(GUI_Dashboard.TestoACapo("Se lo aggiungi, dal " + FunzioniDate.DataItaliana(da) + " uno scambio fra " + t.nome() + " e una cripto genera plusvalenza.\nLa data si cambia dopo, da qui."));
            JButton b = Pulsante("Aggiungi alla tabella", "Nuovo", true, () -> Metti(t.nome(), da + "|NO"));
            b.setName("emoney.metti");
            l.add(b);
            return l;
        }
        SelettoreData data = new SelettoreData();
        data.setName("emoney.data");
        data.setPreferredSize(new Dimension(150, 30));
        try {
            data.setDate(new SimpleDateFormat("yyyy-MM-dd").parse(t.dal()));
        } catch (ParseException e) {
            LoggerGC.ScriviErrore(e);
        }
        String esatte = t.esatte() ? "SI" : "NO";
        data.getDateEditor().addPropertyChangeListener("date", e -> {
            if (!(e.getNewValue() instanceof Date d)) return;
            String nuova = new SimpleDateFormat("yyyy-MM-dd").format(d);
            //dopo l'evento: la modifica rifà la scheda, e con lei questo campo
            if (!nuova.equals(t.dal())) SwingUtilities.invokeLater(() -> Metti(t.nome(), nuova + "|" + esatte));
        });
        l.add(GUI_Dashboard.TestoACapo("Dal giorno qui sotto uno scambio fra " + t.nome() + " e una cripto genera plusvalenza."));
        l.add(SezioniUI.Fila(FlowLayout.LEFT, 0, MascheraUI.Campo("E-Money dal", data)));
        Interruttore i = new Interruttore("Maiuscole esatte", t.esatte());
        i.setName("emoney.esatte");
        i.addActionListener(e -> Metti(t.nome(), t.dal() + "|" + (i.isSelected() ? "SI" : "NO")));
        JPanel riga = Bordo(10, 0);
        riga.add(i, BorderLayout.WEST);
        riga.add(MascheraUI.Colonna(1, Grande("Maiuscole esatte", 0f), GUI_Dashboard.TestoACapo(t.esatte() ? "Accesa: vale solo per " + t.nome() + " scritto così." : "Spenta: vale anche se è scritto con altre maiuscole.")), BorderLayout.CENTER);
        l.add(riga);
        JButton togli = Pulsante("Togli dalla tabella", "Cestino", false, () -> {
            if (!azioni.ConfermaTogli(t.nome())) return;
            Map<String, String> m = Adesso();
            m.remove(t.nome());
            Cambia(m, null);
        });
        togli.setName("emoney.togli");
        l.add(togli);
        return l;
    }

    private List<JComponent> Effetto(Token t, boolean calcola) {
        List<JComponent> l = new ArrayList<>();
        String da = t.InTabella() ? t.dal() : elenchi.mica().decorrenza(), quando = Principale_EmoneyVista.Da(da).equals("da sempre") ? "" : " " + Principale_EmoneyVista.Da(da);
        l.add(GUI_Dashboard.TestoACapo(t.movimenti() == 0 ? "Nei tuoi movimenti non c'è." : t.scambi() == 0 ? "Nei tuoi movimenti non ci sono scambi con una cripto" + quando + "."
                : t.scambi() == 1 ? "C'è uno scambio con una cripto" + quando + "." : "Ci sono " + Principale_SituazioneImport.Numero(t.scambi()) + " scambi con una cripto" + quando + "."));
        if (t.scambi() == 0) return l;
        if (Manuale() && Calcoli_PlusvalenzeNew.PassataNecessaria()) {
            l.add(Spento("Le plusvalenze sono da ricalcolare.\nDopo «Ricalcola Plusvalenze», in Transazioni, qui vedi come cambiano gli anni."));
            return l;
        }
        Map<String, String> altra = new TreeMap<>(Principale.Mappa_EMoney);
        if (t.InTabella()) altra.remove(t.nome());
        else altra.put(t.nome(), da);
        List<TreeMap<String, BigDecimal>> r;
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            r = prove.Fai(calcola, List.of(t.InTabella() ? "-" + t.nome() : "+" + t.nome() + "|" + da), List.of(() -> Calcoli_PlusvalenzeNew.Prova(Map.of(), altra, GUI_Emoney_Pannello::Totali)));
        } finally {
            setCursor(null);
        }
        if (r == null) l.addAll(Prove.Chiedi(1, () -> MostraScelto(true)));
        else if (t.InTabella()) l.addAll(Confronto(List.of("Senza", "Adesso"), List.of(r.get(1), r.get(0))));
        else l.addAll(Confronto(List.of("Adesso", "In tabella"), r));
        return l;
    }

    private List<JComponent> Insieme() {
        List<JComponent> l = new ArrayList<>();
        String[] nomi = {"Elenco MiCA", "MiCA e dubbie", "Tutte le stablecoin"};
        String[] suggerimenti = {"I token MiCA del programma: " + String.join(", ", elenchi.mica().simboli()), "Anche " + String.join(", ", elenchi.dubbie()), "Anche " + String.join(", ", elenchi.altre())};
        int mancano = 0;
        for (int i = 0; i < nomi.length; i++) {
            Map<String, String> nuovi = Principale_EmoneyVista.DaAggiungere(i, elenchi, Principale.Mappa_EMoney, Principale.Mappa_EMoney_CaseSensitive);
            mancano = nuovi.size();
            JButton b = Pulsante(nomi[i] + (nuovi.isEmpty() ? ", ci sono già" : nuovi.size() == 1 ? ", 1 da aggiungere" : ", " + nuovi.size() + " da aggiungere"), "Auto", false, () -> {
                Map<String, String> m = Adesso();
                nuovi.forEach((t, d) -> m.put(t, d + "|NO"));
                Cambia(m, null);
            });
            b.setName("emoney.insieme." + i);
            b.setEnabled(!nuovi.isEmpty());
            b.setToolTipText(SchedaUI.Suggerimento(suggerimenti[i]));
            l.add(b);
        }
        if (mancano > 0) l.add(SezioniUI.Nota("Valgono dal " + FunzioniDate.DataItaliana(elenchi.mica().decorrenza()) + ".\nI token già in tabella tengono la loro data.\nGli elenchi possono non essere completi."));
        return l;
    }

    // ------------------------------------------------------------------------------------------------ Vai a

    @Override
    public List<Principale_Menu.Opzione> Opzioni(Principale_Menu.Voce pagina) {
        return List.of(new Principale_Menu.Opzione(pagina, "Aggiungi un token E-Money", "emt stablecoin nuovo", (Runnable) aggiungi::requestFocusInWindow),
                new Principale_Menu.Opzione(pagina, "Elenco dei token MiCA", "precompilazione rapida stablecoin", (Runnable) this::requestFocusInWindow));
    }
}
