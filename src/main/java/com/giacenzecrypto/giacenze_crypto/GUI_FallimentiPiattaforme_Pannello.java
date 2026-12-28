package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.PulizieUI.*;
import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import com.giacenzecrypto.giacenze_crypto.FallimentiPiattaforme.TokenCredito;
import com.giacenzecrypto.giacenze_crypto.Principale_FallimentiVista.Conto;
import com.giacenzecrypto.giacenze_crypto.Principale_FallimentiVista.Procedura;
import com.giacenzecrypto.giacenze_crypto.Principale_FallimentiVista.Tappa;
import com.giacenzecrypto.giacenze_crypto.Principale_PulizieVista.Effetto;
import com.giacenzecrypto.giacenze_crypto.Principale_RT_Vista.StatoAnno;
import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Fatto;
import com.giacenzecrypto.giacenze_crypto.SezioniUI.Colore;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.HierarchyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JToggleButton;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

/**
 * La pagina <i>Fallimenti piattaforme</i> di Analisi, scritta a mano (rifatta il 27/12/2026): un riquadro per ogni procedura, le sue tappe dalla domanda all'ultimo rimborso, com'è andata e come si
 * calcola. I testi sono in {@link Principale_FallimentiVista}, i movimenti li scrive {@link Principale_Fallimenti}, le finestre sono {@link GUI_NuovaProceduraFallimento},
 * {@link GUI_RegistraTrancheFallimento}, {@link GUI_DatiProcedura} e {@link GUI_ChiudiProcedura}.
 *
 * <p>Regole da non rompere:</p>
 * <ul>
 * <li>Movimenti e dati del piano cambiano insieme: definitivi col Salva, com'erano con Annulla ({@link FallimentiPiattaforme#ScartaBuffer}, B60).</li>
 * <li>Un importo scritto dall'utente si legge solo con {@link Principale_FallimentiVista#Importo} (B59).</li>
 * <li>Lo stato si ricava dai movimenti, mai dalla tabella delle procedure.</li>
 * </ul>
 */
public final class GUI_FallimentiPiattaforme_Pannello extends JPanel {

    private static final long serialVersionUID = 1L;

    /** Quello che la pagina chiede alla finestra principale. */
    interface Azioni {
        /** I movimenti sono cambiati: si rifanno i calcoli e le tabelle. */
        void MovimentiCambiati();

        /** Cambia solo il valore dei crediti: il W/RW e le Giacenze a data già calcolati vanno rifatti, le plusvalenze no. */
        void ValoriCambiati();

        /** I dati del piano sono cambiati: basta accendere il Salva. */
        void DaSalvare();

        void Salva();

        void Annulla();

        /** Transazioni con i soli movimenti di una procedura in un giorno. */
        void VediMovimenti(String wallet, String sottoWallet, LocalDate giorno);
    }

    enum Vista {
        TAPPE("Tappe"), CREDITO("Credito, moneta per moneta"), EURO("Parte in euro"), CALCOLO("Come si calcola");

        final String testo;

        Vista(String testo) {
            this.testo = testo;
        }
    }

    private static final int M_ID = 7;

    private final transient Azioni azioni;
    private final JButton annulla = SezioniUI.Bottone("Annulla", "Annulla", "Toglie tutte le modifiche non salvate ai movimenti"), salva = SezioniUI.Bottone("Salva", "Salva", "Rende definitive le modifiche");
    private final transient Striscia striscia = new Striscia(Colore.BLU, annulla, salva);
    private final CarteAnni carte = new CarteAnni(this, 230);
    private final JToggleButton[] voci = new JToggleButton[Vista.values().length];
    private final CardLayout carteCentro = new CardLayout();
    private final JPanel centro = new JPanel(carteCentro), destra = new JPanel(new Pila(10)), calcolo = new JPanel(new Pila(8)), selettore;
    private final JLabel titoloMovimenti = Testuale(Grande(" ", 1f));
    private final JButton vedi = SezioniUI.Leggero("Vedi in Transazioni", "Transazioni", "I movimenti di questa tappa, nella pagina Transazioni", this::Vedi);
    private JScrollPane colonnaDestra;

    private final DefaultTableModel modelloTappe = Modello(Tipi(9), "Data", "Che cosa", "Monete", "Dove", "Pagato", "Valore", "Plus o minus", "Resta", "N");
    private final DefaultTableModel modelloMovimenti = Modello(Tipi(8), "Data", "Piattaforma", "Che cosa", "Esce", "Entra", "Valore", "Plus o minus", "ID");
    private final DefaultTableModel modelloCrediti = Modello(Tipi(7), "Moneta", "Bloccate", "Costo di carico", "Valore alla domanda", "Usate dai rimborsi", "Restano", "Si chiama");
    private final DefaultTableModel modelloEuro = Modello(Tipi(5), "Data", "Che cosa", "Credito usato", "Ricevuto", "Differenza");
    private final JTable tabellaTappe = new JTable(modelloTappe), tabellaMovimenti = new JTable(modelloMovimenti), tabellaCrediti = new JTable(modelloCrediti), tabellaEuro = new JTable(modelloEuro);
    //Un sorter solo per tutta la vita di ogni tabella
    private final transient Map<JTable, TableRowSorter<DefaultTableModel>> ordini = new java.util.HashMap<>();
    private final Map<JTable, JScrollPane> scorri = new java.util.HashMap<>();
    private final JLabel notaEuro = Testuale(MascheraUI.EtichettaPiccola(" "));

    private transient List<Procedura> procedure = List.of();
    private transient List<Tappa> tappe = List.of();
    private transient List<String> presentati = List.of();
    private String scelta;
    private int tappa = 1;
    private Vista vista = Vista.TAPPE;
    private boolean riempimento, cambiato, primaCalcolo;
    private final transient OpzioniUI.Prove prove = new OpzioniUI.Prove();

    GUI_FallimentiPiattaforme_Pannello(Azioni azioni) {
        this.azioni = azioni;
        for (Vista v : Vista.values()) voci[v.ordinal()] = new JToggleButton(v.testo);
        selettore = Selettore(voci, i -> Vai(Vista.values()[i]));
        PreparaTabelle();
        setLayout(new BorderLayout(0, 10));
        setBorder(BorderFactory.createEmptyBorder(14, 18, 12, 18));
        annulla.addActionListener(e -> {
            azioni.Annulla();
            ChiudiStriscia();
            Ricarica();
        });
        salva.addActionListener(e -> {
            azioni.Salva();
            ChiudiStriscia();
            Ricarica();
        });
        JPanel alto = new JPanel(new Pila(10));
        alto.setOpaque(false);
        for (JComponent x : new JComponent[] {Testata(), striscia, carte}) alto.add(x);
        add(alto, BorderLayout.NORTH);
        add(Centro(), BorderLayout.CENTER);
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                Larghezze();
            }
        });
        //i movimenti si caricano dopo il costruttore, e possono cambiare altrove
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) {
                SalvatoAltrove();
                Ricarica();
            }
        });
        Icone.AdattaIconeAlTema(this);
    }

    /** Salvando o annullando da un'altra parte la striscia non dice più niente di vero. */
    void SalvatoAltrove() {
        if (cambiato && !FallimentiPiattaforme.DaSalvare() && MovimentiDaSalvare.Confronta(Principale.MappaCryptoWallet.values()).Nessuna()) ChiudiStriscia();
    }

    private static Class<?>[] Tipi(int n) {
        Class<?>[] t = new Class<?>[n];
        java.util.Arrays.fill(t, Object.class);
        return t;
    }

    // ------------------------------------------------------------------------------------------------ costruzione

    private JPanel Testata() {
        JLabel piccola = Testuale(MascheraUI.EtichettaPiccola("Quello che era sulla piattaforma diventa un credito, che i rimborsi consumano."));
        piccola.setMinimumSize(new Dimension(150, piccola.getPreferredSize().height));
        JPanel titoli = Bordo(0, 2);
        titoli.add(Grande("Fallimenti piattaforme", 6f), BorderLayout.NORTH);
        titoli.add(piccola, BorderLayout.CENTER);
        JButton guida = SezioniUI.Bottone("Guida", "Libro", null), nuova = SezioniUI.Bottone("Nuova procedura", "Nuovo", null);
        Primario(nuova, "Nuova procedura", "Nuovo", null);
        nuova.setPreferredSize(null);
        nuova.setPreferredSize(new Dimension(nuova.getPreferredSize().width + 16, 34));
        nuova.setMinimumSize(nuova.getPreferredSize());
        nuova.addActionListener(e -> Nuova());
        nuova.setToolTipText("Una piattaforma fallita su cui avevi qualcosa");
        guida.addActionListener(e -> DocumentiAiuto.Apri(DocumentiAiuto.FALLIMENTI_PIATTAFORME));
        JPanel t = Bordo(12, 0);
        t.add(titoli, BorderLayout.CENTER);
        t.add(Fila(8, Piatto(guida, "Guida", "Apre la guida passo per passo con gli esempi di Celsius, FTX e Voyager"), nuova), BorderLayout.EAST);
        return t;
    }

    private JPanel Centro() {
        JPanel t = Bordo(0, 12), sotto = Bordo(0, 6), euro = Bordo(0, 8);
        t.add(scorri.get(tabellaTappe), BorderLayout.NORTH);
        sotto.add(new DueEstremi(SezioniUI.Fila(FlowLayout.LEFT, 0, titoloMovimenti), vedi), BorderLayout.NORTH);
        sotto.add(scorri.get(tabellaMovimenti), BorderLayout.CENTER);
        t.add(sotto, BorderLayout.CENTER);
        euro.add(scorri.get(tabellaEuro), BorderLayout.CENTER);
        euro.add(notaEuro, BorderLayout.SOUTH);
        calcolo.setOpaque(false);
        centro.setOpaque(false);
        centro.add(t, Vista.TAPPE.name());
        centro.add(scorri.get(tabellaCrediti), Vista.CREDITO.name());
        centro.add(euro, Vista.EURO.name());
        centro.add(ImportUI.Scorri(calcolo), Vista.CALCOLO.name());
        destra.setOpaque(false);
        colonnaDestra = ColonnaDestra(this, destra);
        JPanel sinistra = Bordo(0, 8), pieno = Bordo(14, 0);
        sinistra.add(selettore, BorderLayout.NORTH);
        sinistra.add(centro, BorderLayout.CENTER);
        pieno.add(sinistra, BorderLayout.CENTER);
        pieno.add(colonnaDestra, BorderLayout.EAST);
        return pieno;
    }

    private void Tabella(JTable t, String nome, int[] nascoste, String... aiuti) {
        TableRowSorter<DefaultTableModel> o = new TableRowSorter<>((DefaultTableModel) t.getModel());
        JScrollPane s = new JScrollPane(t);
        ordini.put(t, o);
        scorri.put(t, s);
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        Prepara(t, "Fallimenti_" + nome, o, s, nascoste, aiuti);
    }

    /** Il testo com'è, a destra come i numeri. */
    private static final class ADestra extends Cella {
        ADestra() {
            super(Colonne.QUANTITA);
        }

        @Override
        String Testo(JTable t, Object valore, int r) {
            return valore == null ? "" : valore.toString();
        }
    }

    private void Disegni(JTable t, Colonne tipo, int... colonne) {
        for (int c : colonne) {
            ColonnaDi(t, c).setCellRenderer(new Cella(tipo));
            ordini.get(t).setComparator(c, (a, b) -> Principale_FallimentiVista.Numero(String.valueOf(a)).compareTo(Principale_FallimentiVista.Numero(String.valueOf(b))));
        }
    }

    private void PreparaTabelle() {
        Tabella(tabellaTappe, "Tappe", new int[] {8}, null, null, null, "Dove sono arrivate le monete", "Quanta parte del credito ha pagato, secondo la procedura", null,
                "Quello che finisce nei quadri", "Quanto credito rimane dopo", null);
        Disegni(tabellaTappe, Colonne.EURO, 5);
        Disegni(tabellaTappe, Colonne.RISULTATO, 6);
        for (int c : new int[] {4, 7}) {
            ColonnaDi(tabellaTappe, c).setCellRenderer(new ADestra());
            ordini.get(tabellaTappe).setSortable(c, false);
        }
        Tabella(tabellaMovimenti, "Movimenti", new int[] {M_ID}, (String) null, null, null, null, null, null, null, null);
        Disegni(tabellaMovimenti, Colonne.EURO, 5);
        Disegni(tabellaMovimenti, Colonne.RISULTATO, 6);
        for (int c : new int[] {3, 4}) ColonnaDi(tabellaMovimenti, c).setCellRenderer(new ADestra());
        Tabella(tabellaCrediti, "Crediti", new int[0], null, "Quante ce n'erano alla domanda", null, "Quanto valevano quel giorno, o il valore ammesso dalla procedura", null, null,
                "Il nome nei movimenti e nelle giacenze");
        Disegni(tabellaCrediti, Colonne.QUANTITA, 1, 4, 5);
        Disegni(tabellaCrediti, Colonne.EURO, 2, 3);
        Tabella(tabellaEuro, "Euro", new int[0], null, null, "Al valore del giorno della domanda", null, null);
        Disegni(tabellaEuro, Colonne.EURO, 2, 3);
        Disegni(tabellaEuro, Colonne.RISULTATO, 4);
        tabellaTappe.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || riempimento || tabellaTappe.getSelectedRow() < 0) return;
            tappa = Integer.parseInt(String.valueOf(modelloTappe.getValueAt(tabellaTappe.convertRowIndexToModel(tabellaTappe.getSelectedRow()), 8)));
            RiempiMovimenti();
        });
        //Dopo una modifica la procedura si rilegge dai movimenti, che sono la sua sola fonte
        tabellaMovimenti.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseReleased(MouseEvent e) {
                Principale.ApriMenuMovimenti(tabellaMovimenti, e, M_ID, Funzioni.ProfiloMenuMovimenti.COMPLETO, GUI_FallimentiPiattaforme_Pannello.this::Ricarica);
            }
        });
    }

    private void Larghezze() {
        boolean stretta = getWidth() > 0 && getWidth() < 1180, moltoStretta = getWidth() > 0 && getWidth() < 1000;
        Larghe(tabellaTappe, new int[] {84, 104, 100, 110, 60, 80, 90, 50}, new int[] {95, 170, 215, 165, 75, 105, 115, 80});
        if (stretta) Nascondi(tabellaTappe, 3, 4);
        Larghe(tabellaMovimenti, new int[] {112, 80, 110, 110, 90, 80, 84}, new int[] {130, 95, 230, 190, 160, 100, 110});
        if (stretta) Nascondi(tabellaMovimenti, 1);
        if (moltoStretta) Nascondi(tabellaMovimenti, 5);
        Larghe(tabellaCrediti, new int[] {60, 80, 96, 120, 120, 80, 130}, new int[] {80, 110, 120, 140, 140, 110, 210});
        if (moltoStretta) Nascondi(tabellaCrediti, 4, 6);
        Larghe(tabellaEuro, new int[] {118, 110, 100, 90, 90}, new int[] {150, 170, 130, 130, 130});
        scorri.forEach((t, s) -> AdattaScorrimento(t, s, INTESTAZIONE));
    }

    private static void Larghe(JTable t, int[] minime, int[] larghe) {
        for (int i = 0; i < minime.length; i++) Colonna(t, i, t.getModel().getColumnName(i), minime[i], larghe[i], null);
    }

    // ------------------------------------------------------------------------------------------------ riempimento

    /** Rilegge procedure e movimenti, tenendo scelta la procedura che lo era. */
    public void Ricarica() {
        java.util.Collection<Dichiarazioni.Dichiarazione> archivio = OpzioniUI.Archivio();
        TreeSet<String> anni = new TreeSet<>(Principale_GruppiVista.Presentati(archivio, Dichiarazioni.Famiglia.RW));
        anni.addAll(Principale_GruppiVista.Presentati(archivio, Dichiarazioni.Famiglia.RT));
        presentati = new ArrayList<>(anni);
        procedure = Principale_FallimentiVista.Leggi();
        if (procedure.stream().noneMatch(p -> p.Id().equals(scelta))) {
            scelta = procedure.isEmpty() ? null : procedure.get(0).Id();
            tappa = 1;
        }
        Riquadri();
        Mostra();
    }

    private Procedura Scelta() {
        return procedure.stream().filter(p -> p.Id().equals(scelta)).findFirst().orElse(null);
    }

    private void Riquadri() {
        carte.setVisible(!procedure.isEmpty());
        carte.Riempi(procedure.stream().map(Procedura::Id).toList(), id -> {
            Procedura p = procedure.stream().filter(x -> x.Id().equals(id)).findFirst().orElseThrow();
            String quanto = switch (p.Stato()) {
                case APERTA -> "Resta il " + Principale_FallimentiVista.Per(p.Resta());
                case FINITO -> "Credito finito";
                case CHIUSA -> "Chiusa";
            };
            return new CartaAnno(p.Nome(), quanto, Testuale(MascheraUI.EtichettaPiccola(!p.HaRimborsi() ? "nessun rimborso" : "ricevuti " + SezioniUI.ConSimbolo(p.Ricevuto())
                    + (p.Risultato().signum() == 0 ? "" : ", risultato " + ConSegno(p.Risultato())))));
        }, id -> {
            scelta = id;
            tappa = 1;
            Mostra();
        });
        carte.Accendi(scelta);
        Icone.AdattaIconeAlTema(this);
    }

    static String ConSegno(BigDecimal b) {
        return (b.signum() > 0 ? "+" : "") + SezioniUI.ConSimbolo(b);
    }

    void Vai(Vista v) {
        vista = v;
        voci[v.ordinal()].setSelected(true);
        Mostra();
    }

    private void Mostra() {
        Procedura p = Scelta();
        selettore.setVisible(p != null);
        voci[Vista.EURO.ordinal()].setVisible(p != null && p.InEuro());
        if (vista == Vista.EURO && (p == null || !p.InEuro())) vista = Vista.TAPPE;
        voci[vista.ordinal()].setSelected(true);
        RiempiTappe(p);
        RiempiCrediti(p);
        if (vista == Vista.CALCOLO && p != null) Calcolo(false);
        carteCentro.show(centro, vista.name());
        centro.setVisible(p != null);
        Larghezze();
        Destra();
    }

    private void Riempi(JTable t, Runnable righe) {
        boolean era = riempimento;
        riempimento = true;
        try {
            GUI_CoperturaRapporti.Riempi(ordini.get(t), (DefaultTableModel) t.getModel(), righe);
        } finally {
            riempimento = era;
        }
    }

    private static String Testo(BigDecimal b) {
        return b == null ? "" : b.toPlainString();
    }

    private void RiempiTappe(Procedura p) {
        tappe = p == null ? List.of() : Principale_FallimentiVista.Tappe(p);
        tappa = Math.max(0, Math.min(tappa, tappe.size() - 1));
        Riempi(tabellaTappe, () -> {
            for (int i = 0; i < tappe.size(); i++) {
                Tappa t = tappe.get(i);
                modelloTappe.addRow(new Object[] {t.Giorno(), t.che(), t.monete(), t.dove(), t.pagato() == null ? "" : Principale_FallimentiVista.Per(t.pagato()), Testo(t.valore()), Testo(t.plus()),
                    Principale_FallimentiVista.Per(t.resta()), i});
            }
        });
        boolean era = riempimento;
        riempimento = true;
        Riseleziona(tabellaTappe, 8, List.of(String.valueOf(tappa)), true);
        riempimento = era;
        JScrollPane s = scorri.get(tabellaTappe);
        s.setPreferredSize(new Dimension(100, INTESTAZIONE + Math.max(2, Math.min(8, tappe.size())) * tabellaTappe.getRowHeight() + 3));
        s.revalidate();
        RiempiMovimenti();
    }

    private void RiempiMovimenti() {
        Tappa t = tappe.isEmpty() ? null : tappe.get(tappa);
        titoloMovimenti.setText(t == null ? " " : "I movimenti del " + FunzioniDate.DataItaliana(t.Giorno()));
        Riempi(tabellaMovimenti, () -> {
            if (t == null) return;
            for (String id : t.ids()) {
                String[] v = Principale.MappaCryptoWallet.get(id);
                if (v == null) continue;
                modelloMovimenti.addRow(new Object[] {v[1], v[3], Principale_FallimentiVista.Tipo(v[5]), Gamba(v, 8), Gamba(v, 11), v[15], "S".equals(v[33]) ? v[19] : "", id});
            }
        });
    }

    private static String Gamba(String[] v, int c) {
        return Funzioni.noData(v[c]) ? "" : Principale_FallimentiVista.Quantita(Principale_FallimentiVista.Numero(v[c + 2])) + " " + Principale_FallimentiVista.Moneta(v[c]);
    }

    private void RiempiCrediti(Procedura p) {
        Riempi(tabellaCrediti, () -> {
            if (p == null) return;
            for (TokenCredito t : p.crediti()) {
                BigDecimal resta = t.QtaAl(Long.MAX_VALUE).max(BigDecimal.ZERO);
                modelloCrediti.addRow(new Object[] {t.MonetaOriginale, Testo(t.Qta), t.Fiat ? "0" : Testo(t.Costo), Testo(t.ValoreEUR), Testo(t.Qta.subtract(resta)), Testo(resta), t.Simbolo});
            }
        });
        BigDecimal[] tutto = {BigDecimal.ZERO};
        Riempi(tabellaEuro, () -> {
            if (p == null) return;
            for (Principale_Fallimenti.RisultatoValuta r : Principale_Fallimenti.RisultatiValuta(p.Id())) {
                modelloEuro.addRow(new Object[] {r.Data, r.Tipo, Testo(r.Consumato), Testo(r.Ricevuto), Testo(r.Differenza())});
                tutto[0] = tutto[0].add(r.Differenza());
            }
        });
        notaEuro.setText(modelloEuro.getRowCount() == 0 ? "Nessun rimborso l'ha ancora usata." : "In tutto " + ConSegno(tutto[0]) + ". Non è una plusvalenza su cripto, e il programma non la mette in nessun quadro.");
    }

    // ------------------------------------------------------------------------------------------------ come si calcola

    private JPanel Riga(ButtonGroup g, String nome, String sotto, boolean si, List<String[]> numeri, Runnable scegli) {
        JRadioButton b = new JRadioButton("", si);
        b.setOpaque(false);
        b.getAccessibleContext().setAccessibleName(nome);
        g.add(b);
        b.addActionListener(e -> scegli.run());
        JPanel r = Bordo(10, 0), sinistra = Bordo(0, 0), destra2 = new JPanel(new Pila(5));
        sinistra.add(b, BorderLayout.NORTH);
        destra2.setOpaque(false);
        for (String[] n : numeri) {
            JLabel v = new JLabel(n[1]);
            if (n[1].startsWith("-") && n[1].length() > 1) v.setForeground(Principale_GiacenzeaData_Maschera.Rosso());
            destra2.add(new DueEstremi(SezioniUI.Fila(FlowLayout.LEFT, 0, MascheraUI.EtichettaPiccola(n[0])), SezioniUI.Fila(FlowLayout.RIGHT, 0, v)));
        }
        destra2.setPreferredSize(new Dimension(300, destra2.getPreferredSize().height));
        r.add(sinistra, BorderLayout.WEST);
        r.add(MascheraUI.Colonna(3, Grande(nome, 1f), OpzioniUI.Spento(sotto)), BorderLayout.CENTER);
        r.add(destra2, BorderLayout.EAST);
        JPanel s = Riquadro(r, 12);
        if (si) s.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Interruttore.Blu()), BorderFactory.createEmptyBorder(12, 12, 12, 12)));
        s.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (!b.isSelected()) b.doClick(0);
            }
        });
        return s;
    }

    /** @param richiesta la prova si fa anche se ci vuole qualche secondo */
    private void Calcolo(boolean richiesta) {
        boolean permuta = FallimentiPiattaforme.RimborsoComePermuta();
        primaCalcolo |= richiesta;
        Cursor era = getCursor();
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        List<TreeMap<String, BigDecimal>> r;
        try {
            r = prove.Fai(primaCalcolo, List.of("permuta " + !permuta), List.of(() -> Principale_FallimentiVista.PerAnno(!permuta)));
        } finally {
            setCursor(era);
        }
        List<String[]> adesso = new ArrayList<>(), dopo = new ArrayList<>();
        if (r != null) {
            List<String> anni = Principale_OpzioniVista.AnniCambiati(r);
            for (String a : anni.subList(0, Math.min(4, anni.size()))) {
                adesso.add(new String[] {"Plusvalenza " + a, SezioniUI.ConSimbolo(r.get(0).getOrDefault(a, BigDecimal.ZERO))});
                dopo.add(new String[] {"Plusvalenza " + a, SezioniUI.ConSimbolo(r.get(1).getOrDefault(a, BigDecimal.ZERO))});
            }
            if (anni.isEmpty()) dopo.add(new String[] {"Con i tuoi rimborsi", "non cambia niente"});
        }
        List<JComponent> l = new ArrayList<>();
        ButtonGroup g = new ButtonGroup(), h = new ButtonGroup();
        l.add(Grande("Un rimborso in cripto", 3f));
        l.add(Riga(g, "È un realizzo", "La differenza fra quanto ricevi e il costo del credito è plusvalenza o minusvalenza.\nÈ la scelta di partenza.", !permuta, permuta ? dopo : adesso, () -> ScegliPermuta(false)));
        l.add(Riga(g, "È uno scambio fra cripto", "Fra monete simili non c'è plusvalenza, e il costo passa alla moneta ricevuta.\nUn rimborso in euro resta un realizzo.", permuta, permuta ? adesso : dopo,
                () -> ScegliPermuta(true)));
        if (r == null) l.add(OpzioniUI.Pulsante("Calcola la differenza", "Calcolatrice", false, () -> Calcolo(true)));
        l.add(Grande("Quanto vale il credito nel W/RW e in Giacenze a data", 3f));
        String valore = DatabaseH2.Pers_Opzioni_Leggi(FallimentiPiattaforme.OPZIONE_VALORE, FallimentiPiattaforme.VALORE_CREDITO);
        List<String> anni = Principale_FallimentiVista.AnniConCredito(procedure, LocalDate.now().getYear());
        String[][] v = {{FallimentiPiattaforme.VALORE_CREDITO, "Quello che manca da rimborsare", "I dollari del credito meno i rimborsi, al cambio del giorno.\nÈ la scelta di partenza."},
            {FallimentiPiattaforme.VALORE_PREZZO_ORIGINALE, "Il prezzo della moneta che avevi", "Come se fosse ancora tua, al prezzo di mercato."}, {FallimentiPiattaforme.VALORE_COSTO, "Il costo di carico", "Quanto l'avevi pagata."}};
        for (String[] x : v) {
            List<String[]> n = new ArrayList<>();
            for (String a : anni) {
                BigDecimal b = Principale_FallimentiVista.ValoreDeiCrediti(procedure, x[0], a);
                n.add(new String[] {"Tutti i crediti a fine " + a, b == null ? "n.d." : SezioniUI.ConSimbolo(b)});
            }
            l.add(Riga(h, x[1], x[2], x[0].equalsIgnoreCase(valore), n, () -> ScegliValore(x[0])));
        }
        l.add(MascheraUI.EtichettaPiccola("n.d. vuol dire che un prezzo non è ancora in archivio: il W/RW lo cerca quando lo calcoli."));
        calcolo.removeAll();
        for (JComponent c : l) calcolo.add(c);
        Icone.AdattaIconeAlTema(calcolo);
        calcolo.revalidate();
        calcolo.repaint();
    }

    private void ScegliPermuta(boolean si) {
        if (si == FallimentiPiattaforme.RimborsoComePermuta()) return;
        TreeMap<String, BigDecimal> era = Principale_OpzioniVista.PerAnno(Principale.MappaCryptoWallet.values());
        DatabaseH2.Pers_Opzioni_Scrivi(FallimentiPiattaforme.OPZIONE_RIMBORSO_PERMUTA, si ? "SI" : "NO");
        //cambia le plusvalenze: l'opzione sta in OpzioniRicalcolo.Epoca(), quindi il ricalcolo riparte da solo
        azioni.MovimentiCambiati();
        azioni.ValoriCambiati();
        Dillo(si ? "I rimborsi in cripto sono scambi." : "I rimborsi in cripto sono realizzi.", Principale_OpzioniVista.Differenza(era, Principale_OpzioniVista.PerAnno(Principale.MappaCryptoWallet.values()))
                + "\nPer tornare indietro scegli l'altra.", false);
        Ricarica();
    }

    private void ScegliValore(String quale) {
        if (quale.equalsIgnoreCase(DatabaseH2.Pers_Opzioni_Leggi(FallimentiPiattaforme.OPZIONE_VALORE, FallimentiPiattaforme.VALORE_CREDITO))) return;
        DatabaseH2.Pers_Opzioni_Scrivi(FallimentiPiattaforme.OPZIONE_VALORE, quale);
        azioni.ValoriCambiati();
        Dillo("Il valore del credito è cambiato.", "Le plusvalenze restano uguali. Il W/RW e le Giacenze a data già calcolati vanno rifatti.", false);
        Ricarica();
    }

    // ------------------------------------------------------------------------------------------------ a destra

    /** Quanto credito è stato usato e quanto resta. */
    static final class BarraCredito extends JComponent {
        private static final long serialVersionUID = 1L;
        private final double[] parti;
        private final transient Colore[] colori;

        BarraCredito(double[] parti, Colore... colori) {
            this.parti = parti;
            this.colori = colori;
            setPreferredSize(new Dimension(100, 12));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.clip(new RoundRectangle2D.Double(0, 1, getWidth(), 10, 8, 8));
            g.setColor(Misto(MascheraUI.ColoreScheda(), MascheraUI.ColoreBordo(), 0.4));
            g.fillRect(0, 0, getWidth(), 12);
            double x = 0;
            for (int i = 0; i < parti.length; i++) {
                double w = Math.max(0, parti[i]) * getWidth();
                Color c = colori[i].Da();
                g.setColor(c);
                g.fill(new Rectangle2D.Double(x, 0, Math.max(0, w - (x + w < getWidth() - 1 ? 2 : 0)), 12));
                x += w;
            }
            g.dispose();
        }
    }

    private static JPanel Voce(String nome, JLabel valore) {
        return new DueEstremi(SezioniUI.Fila(FlowLayout.LEFT, 0, new JLabel(nome)), SezioniUI.Fila(FlowLayout.RIGHT, 0, valore));
    }

    static JLabel Cifra(BigDecimal b, boolean segno) {
        JLabel l = Grande(b.signum() == 0 ? "nessuna" : segno ? ConSegno(b) : SezioniUI.ConSimbolo(b), 0f);
        if (segno && b.signum() != 0) l.setForeground(b.signum() < 0 ? Principale_GiacenzeaData_Maschera.Rosso() : Principale_GiacenzeaData_Maschera.Verde());
        return l;
    }

    static JPanel Linea() {
        JPanel l = new JPanel();
        l.setPreferredSize(new Dimension(10, 1));
        l.setBackground(MascheraUI.ColoreBordo());
        return l;
    }

    /** Un conto che si legge come una somma, con il risultato sotto la riga. */
    static JPanel ContoDi(List<String[]> voci, String nome, BigDecimal risultato) {
        JPanel k = new JPanel(new Pila(5));
        k.setOpaque(false);
        for (String[] v : voci) k.add(Voce(v[0], new JLabel(v[1])));
        k.add(Linea());
        JPanel r = Voce(nome, Cifra(risultato, true));
        k.add(r);
        for (JLabel l : Etichette(r)) if (l.getText().equals(nome)) l.setFont(Grande("", 0f).getFont());
        return k;
    }

    private static List<JLabel> Etichette(java.awt.Container k) {
        List<JLabel> l = new ArrayList<>();
        for (java.awt.Component c : k.getComponents()) {
            if (c instanceof JLabel x) l.add(x);
            else if (c instanceof java.awt.Container x) l.addAll(Etichette(x));
        }
        return l;
    }

    private void Destra() {
        Procedura p = Scelta();
        List<JComponent> l = new ArrayList<>();
        if (p == null) {
            l.add(Riquadro(MascheraUI.Colonna(9, Titolo("Nessuna piattaforma fallita"), OpzioniUI.Spento("Se avevi qualcosa su Celsius, FTX, Voyager o un'altra piattaforma fallita, crea la sua procedura.\nQuello che avevi "
                    + "diventa un credito con lo stesso costo, e i rimborsi lo consumano."), OpzioniUI.Pulsante("Nuova procedura", "Nuovo", true, this::Nuova)), 12));
        } else if (vista == Vista.CALCOLO) {
            l.add(MascheraUI.Scheda("Vale per tutte le procedure", GUI_Dashboard.TestoACapo("Le due scelte non dipendono dalla procedura che stai guardando.\nLa prima cambia le plusvalenze, la seconda solo il W/RW e "
                    + "le giacenze."), null));
            List<JComponent> k = new ArrayList<>();
            int primo = procedure.stream().mapToInt(x -> Integer.parseInt(x.piano().DataDomanda.substring(0, 4))).min().orElse(0);
            for (Fatto f : Principale_FallimentiVista.Presentati(presentati, primo)) k.add(EffettoSpostamento.Fatto(f.titolo(), f.testo()));
            k.add(EffettoSpostamento.Fatto("La scelta si vede nei quadri", "Compare fra le opzioni usate, negli anni in cui conta."));
            l.add(MascheraUI.Scheda("Prima di cambiare", MascheraUI.Colonna(9, k.toArray(JComponent[]::new)), null));
        } else {
            l.add(Riquadro(Pannello(p), 12));
            if (p.HaRimborsi()) {
                l.add(ComeAndata(p));
                TreeMap<String, BigDecimal> anni = p.PerAnno();
                if (anni.values().stream().anyMatch(b -> b.signum() != 0)) {
                    JPanel k = new JPanel(new Pila(5));
                    k.setOpaque(false);
                    anni.forEach((a, b) -> k.add(Voce(a, Cifra(b, true))));
                    l.add(MascheraUI.Scheda("Nei quadri, per anno", k, null));
                }
            }
        }
        destra.removeAll();
        for (JComponent x : l) destra.add(x);
        Icone.AdattaIconeAlTema(destra);
        colonnaDestra.revalidate();
        colonnaDestra.repaint();
        SwingUtilities.invokeLater(() -> colonnaDestra.getVerticalScrollBar().setValue(0));
    }

    private JPanel Pannello(Procedura p) {
        List<JComponent> k = new ArrayList<>();
        BigDecimal resta = p.Resta();
        k.add(Pillola(new StatoAnno(p.Stato().testo, p.Stato().colore, "")));
        k.add(Titolo(p.Nome()));
        k.add(Piccola("Domanda di fallimento del " + FunzioniDate.DataItaliana(p.piano().DataDomanda) + (p.chiusa() == null ? "" : ", chiusa il " + FunzioniDate.DataItaliana(p.chiusa().substring(0, 10)))));
        if (p.chiusa() == null) {
            k.add(new BarraCredito(new double[] {1 - resta.doubleValue() / 100, resta.doubleValue() / 100}, Colore.VERDE, Colore.BLU));
            k.add(new DueEstremi(SezioniUI.Fila(FlowLayout.LEFT, 0, MascheraUI.EtichettaPiccola("Usato il " + Principale_FallimentiVista.Per(Principale_FallimentiVista.CENTO.subtract(resta)))),
                    SezioniUI.Fila(FlowLayout.RIGHT, 0, MascheraUI.EtichettaPiccola("Resta il " + Principale_FallimentiVista.Per(resta)))));
        }
        k.add(Griglia(Dato("Credito ammesso", Principale_FallimentiVista.Dollari(p.piano().CreditoUSD)), Dato("Recupero atteso", Principale_FallimentiVista.Per(p.piano().RecuperoAtteso))));
        if (p.piano().CreditoUSD == null) k.add(EffettoSpostamento.Fatto("Manca il credito in dollari", (p.senzaPiano() ? "I dati della procedura si sono persi, i movimenti ci sono tutti.\n" : "")
                + "Senza, nel W/RW il credito vale quanto valeva alla domanda.\nSi scrive da «Correggi i dati»."));
        k.add(OpzioniUI.Pulsante("Registra un rimborso", "Prezzo", true, this::Registra));
        JButton chiudi = OpzioniUI.Pulsante("Chiudi", "Chiave", false, this::Chiudi), annullaUltimo = OpzioniUI.Pulsante(p.chiusa() != null ? "Riapri" : "Annulla l'ultimo", "Annulla", false, this::AnnullaUltimo);
        chiudi.setEnabled(p.Stato() == Principale_FallimentiVista.Stato.APERTA);
        chiudi.setToolTipText(chiudi.isEnabled() ? "Il credito che resta esce senza valore" : "Non c'è più credito da chiudere");
        annullaUltimo.setEnabled(!p.rimborsi().isEmpty());
        annullaUltimo.setToolTipText(p.chiusa() != null ? "Toglie la chiusura" : "Toglie l'ultimo rimborso registrato");
        k.add(Affianco(OpzioniUI.Pulsante("Correggi i dati", "Modifica", false, this::Correggi), chiudi));
        k.add(Affianco(annullaUltimo, OpzioniUI.Pulsante("Elimina", "Cestino", false, this::Elimina)));
        return MascheraUI.Colonna(9, k.toArray(JComponent[]::new));
    }

    private JPanel ComeAndata(Procedura p) {
        Conto c = Principale_FallimentiVista.Conto(p);
        List<JComponent> k = new ArrayList<>();
        List<String[]> v = new ArrayList<>();
        if (c.ricevuto().signum() != 0 || c.usato().signum() != 0) {
            v.add(new String[] {"Ricevuto per le cripto", SezioniUI.ConSimbolo(c.ricevuto())});
            v.add(new String[] {"Costo che ha usato", SezioniUI.ConSimbolo(c.usato().negate())});
        }
        if (c.passato().signum() != 0) {
            v.add(new String[] {v.isEmpty() ? "Ricevuto senza realizzare" : "Ricevuto anche, senza realizzare", SezioniUI.ConSimbolo(c.trasferito())});
            v.add(new String[] {"Costo passato alle monete ricevute", SezioniUI.ConSimbolo(c.passato())});
        }
        k.add(ContoDi(v, "Plusvalenze e minusvalenze", c.Risultato()));
        BigDecimal resta = p.CostoCheResta();
        if (resta.signum() > 0) k.add(OpzioniUI.Spento("Restano " + SezioniUI.ConSimbolo(resta) + " di costo sul credito che manca.\nChiudendo la procedura escono senza minusvalenza."));
        if (p.InEuro()) k.add(new DueEstremi(SezioniUI.Fila(FlowLayout.LEFT, 0, MascheraUI.EtichettaPiccola("Parte in euro, fuori dai quadri")), SezioniUI.Fila(FlowLayout.RIGHT, 0,
                MascheraUI.EtichettaPiccola(ConSegno(Principale_FallimentiVista.DifferenzaInEuro(p.Id()))))));
        return MascheraUI.Scheda("Com'è andata", MascheraUI.Colonna(9, k.toArray(JComponent[]::new)), null);
    }

    // ------------------------------------------------------------------------------------------------ azioni

    private Window Finestra() {
        return SwingUtilities.getWindowAncestor(this);
    }

    private void Dillo(String titolo, String testo, boolean siAnnulla) {
        cambiato = siAnnulla;
        annulla.setVisible(siAnnulla);
        salva.setVisible(siAnnulla);
        striscia.Mostra(titolo, testo);
    }

    private void ChiudiStriscia() {
        cambiato = false;
        striscia.Mostra("", "");
    }

    /** I movimenti sono cambiati: calcoli, tabelle e che cosa è successo alle plusvalenze. */
    private void Fatto(String titolo, TreeMap<String, BigDecimal> era, String altro) {
        azioni.MovimentiCambiati();
        Dillo(titolo, Principale_OpzioniVista.Differenza(era, Principale_OpzioniVista.PerAnno(Principale.MappaCryptoWallet.values())) + "\n" + altro + "Fino al Salva puoi annullare.", true);
        Ricarica();
    }

    private static TreeMap<String, BigDecimal> Adesso() {
        return Principale_OpzioniVista.PerAnno(Principale.MappaCryptoWallet.values());
    }

    private void Avviso(String titolo, String testo) {
        Messaggi.WarningMessage("Fallimenti piattaforme", titolo, testo, Finestra());
    }

    private void Vedi() {
        Procedura p = Scelta();
        if (p != null && !tappe.isEmpty()) azioni.VediMovimenti(p.Nome(), Principale_Fallimenti.SOTTOWALLET, LocalDate.parse(tappe.get(tappa).Giorno()));
    }

    private void Nuova() {
        TreeMap<String, BigDecimal> era = Adesso();
        String id = GUI_NuovaProceduraFallimento.Mostra(Finestra(), presentati);
        if (id == null) return;
        scelta = id;
        tappa = 0;
        vista = Vista.TAPPE;
        Fatto("La procedura " + id + " è creata.", era, "Quando arriva un rimborso, registralo da qui.\n");
    }

    private void Registra() {
        Procedura p = Scelta();
        if (p == null) return;
        TreeMap<String, BigDecimal> era = Adesso();
        if (!GUI_RegistraTrancheFallimento.Mostra(Finestra(), p, presentati)) return;
        tappa = Integer.MAX_VALUE;
        vista = Vista.TAPPE;
        Fatto("Registrato un rimborso di " + p.Nome() + ".", era, "");
        //la chiusura, se c'è, viene dopo
        if (Scelta() != null && Scelta().chiusa() != null && tappa > 1) {
            tappa--;
            Mostra();
        }
    }

    private void Correggi() {
        Procedura p = Scelta();
        if (p == null || !GUI_DatiProcedura.Mostra(Finestra(), p)) return;
        azioni.DaSalvare();
        azioni.ValoriCambiati();
        Dillo("I dati di " + p.Nome() + " sono cambiati.", "Le plusvalenze e i rimborsi già registrati restano uguali. Il W/RW e le Giacenze a data già calcolati vanno rifatti.\nFino al Salva puoi annullare.", true);
        Ricarica();
    }

    private void Chiudi() {
        Procedura p = Scelta();
        if (p == null) return;
        TreeMap<String, BigDecimal> era = Adesso();
        if (!GUI_ChiudiProcedura.Mostra(Finestra(), p, presentati)) return;
        tappa = Integer.MAX_VALUE;
        Fatto("La procedura di " + p.Nome() + " è chiusa.", era, "Se arriva un altro rimborso si registra lo stesso.\n");
    }

    /** @return {@code null} se la prova non è riuscita: si chiede lo stesso, senza i numeri */
    private Effetto Prova(List<String> ids) {
        Cursor era = getCursor();
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            return Principale_PulizieVista.Prova(ids);
        } catch (RuntimeException e) {
            LoggerGC.ScriviErrore(e);
            return null;
        } finally {
            setCursor(era);
        }
    }

    private boolean Conferma(String titolo, List<String> righe, String si) {
        AppDialog.DialogResult r = AppDialog.builder(Finestra()).windowTitle("Fallimenti piattaforme").bodyTitle(titolo).showTitleInBody(true).theme().type(AppDialog.DialogType.WARNING).message("")
                .details(String.join("<br>", righe))
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("si", si).role(AppDialog.ActionRole.DANGER).build()).showDialog();
        return r != null && r.isAction("si");
    }

    private List<String> Effetti(List<String> ids, int anno) {
        List<String> l = new ArrayList<>();
        Effetto e = Prova(ids);
        if (e != null) {
            List<String> d = Principale_FallimentiVista.Differenze(e);
            l.addAll(d.isEmpty() ? List.of("Le plusvalenze non cambiano.") : d.size() > 4 ? d.subList(0, 4) : d);
            if (e.sciolti() > 0) l.add(e.sciolti() == 1 ? "Un deposito torna da classificare." : e.sciolti() + " movimenti tornano da classificare.");
        }
        for (Fatto f : Principale_FallimentiVista.Presentati(presentati, anno)) l.add(f.titolo() + ". " + f.testo());
        l.add("Fino al Salva puoi annullare.");
        return l;
    }

    private void AnnullaUltimo() {
        Procedura p = Scelta();
        Principale_Fallimenti.Operazione o = p == null ? null : Principale_Fallimenti.UltimaOperazione(p.Id());
        if (o == null || o.ID.isEmpty()) return;
        String quando = Principale.MappaCryptoWallet.get(o.ID.get(0))[1];
        if (!Conferma("Togliere " + FunzioniDate.DataItaliana(o.Descrizione) + "?", Effetti(o.ID, Integer.parseInt(quando.substring(0, 4))), "Togli")) return;
        TreeMap<String, BigDecimal> era = Adesso();
        String errore = Principale_Fallimenti.AnnullaUltimaOperazione(p.Id());
        if (errore != null) Avviso("Non è andato tutto bene", errore);
        tappa = Integer.MAX_VALUE;
        String che = FunzioniDate.DataItaliana(o.Descrizione);
        Fatto((che.startsWith("la ") ? "Tolta " : "Tolto ") + che + ".", era, "");
    }

    private void Elimina() {
        Procedura p = Scelta();
        if (p == null) return;
        List<String> l = new ArrayList<>(List.of("Spariscono " + Principale_OpzioniVista.Movimenti(p.movimenti().size()) + ": il blocco, i rimborsi e la chiusura.", "Le monete tornano su " + p.Nome() + ", com'erano prima."));
        l.addAll(Effetti(p.movimenti(), Integer.parseInt(p.piano().DataDomanda.substring(0, 4))));
        if (!Conferma("Eliminare la procedura di " + p.Nome() + "?", l, "Elimina")) return;
        TreeMap<String, BigDecimal> era = Adesso();
        Principale_Fallimenti.EliminaProcedura(p.Id());
        Fatto("La procedura di " + p.Nome() + " è eliminata.", era, "");
    }

    // ------------------------------------------------------------------------------------------------ prove e test

    void Scegli(String id) {
        scelta = id;
        tappa = 1;
        carte.Accendi(id);
        Mostra();
    }

    JTable Tappe() {
        return tabellaTappe;
    }

    JTable Movimenti() {
        return tabellaMovimenti;
    }

    String Striscia() {
        return striscia.isVisible() ? striscia.Testo() : "";
    }
}
