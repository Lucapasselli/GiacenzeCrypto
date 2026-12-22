package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Window;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Year;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;

/**
 * Scheda «Riporti» di Dichiarazioni (18/12/2026), scritta a mano: le minusvalenze da cripto-attività che si riportano da un anno
 * all'altro, quanto ne resta e quanto si può usare nell'anno scelto. Le regole sono in {@link Principale_Riporti}, i dati
 * scritti dall'utente in {@link RiportiFiscali}. Non scrive nulla nell'archivio delle dichiarazioni né nei movimenti e non cambia
 * nessun valore dei quadri. Si rilegge ogni volta che diventa visibile, perché le dichiarazioni si archiviano da altre schede.
 */
public class GUI_Riporti_Pannello extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final int COLONNA_ID = 11;

    private final JComboBox<Integer> Anno = new JComboBox<>();
    private final JLabel Fonti = new JLabel(" ");
    private final JTextField NettoCripto = new JTextField(9);
    private final JTextField NettoFinanziario = new JTextField(9);
    private final JTextField Rt45 = new JTextField(7);
    private final JLabel EtichettaRt45 = new JLabel("Credito dell'anno prima, per intero:");
    private final JTextField Rt112Col2 = new JTextField(7);
    private final JLabel EtichettaRt112 = new JLabel("già usato in F24 (RT112 colonna 2):");
    private final java.awt.Component IconaRt112;
    private final JTextField Rt111Col1 = new JTextField(7);
    private final JTextField Rt111Col2 = new JTextField(7);
    private final JLabel RiepilogoRt74 = new JLabel(" ");
    private Principale_RedditiFinanziari.Catena UltimaCatena;
    private Principale_Riporti.PropostaRt45 UltimaPropostaRt45;
    private final JLabel RiepilogoCripto = new JLabel(" ");
    private final JLabel RiepilogoFinanziario = new JLabel(" ");
    private final JLabel RiepilogoRighi = new JLabel(" ");
    private final DefaultTableModel ModelloMinus;
    private final JTable TabellaMinus;
    private final DefaultTableModel ModelloProposta;
    private final JTable TabellaProposta;
    private List<Principale_Riporti.Minusvalenza> Mostrate = new ArrayList<>();
    private List<Principale_Riporti.Utilizzo> Utilizzi = new ArrayList<>();
    /** Le proposte come sono state calcolate nell'ultima lettura: sono quelle che il pulsante registra. */
    private Principale_Riporti.Proposta UltimaCripto;
    private Principale_Riporti.Proposta UltimaFinanziario;
    private Principale_Riporti.Righi UltimiRighi;
    private boolean InRiempimento;

    public GUI_Riporti_Pannello() {
        setLayout(new BorderLayout(0, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        javax.swing.JTextArea Testo = GUI_Dashboard.TestoACapo("Le minusvalenze delle cripto-attività si riportano nei quattro anni dopo quello in cui sono realizzate."
                + "\nSi riportano solo se sono indicate nella dichiarazione di quell'anno: lo scrivi tu, il programma non può saperlo."
                + "\nPer le cripto del 2023 e del 2024 si riporta solo la parte oltre i 2.000 euro, come nella Circolare 30/E. Dal 2025 si riporta tutto. Le plusvalenze di quei due anni contano solo oltre i 2.000 euro."
                + "\nI gruppi non si compensano fra loro. Le minusvalenze cripto dal 2023 si usano solo contro le plusvalenze cripto dal 2023 (rigo RT43)."
                + "\nLe minusvalenze dei redditi finanziari, cioè i derivati e le cripto fino al 2022, si usano solo contro i redditi finanziari, come i derivati (rigo RT13)."
                + "\nIl risultato dell'anno parte dalla dichiarazione T/RT archiviata, e puoi cambiarlo per provare."
                + "\nL'uso proposto parte dalla minusvalenza più vecchia, perché è la prima a scadere. Le fonti non dicono un ordine."
                + "\nIl credito d'imposta che avanza dall'anno prima lo scrivi tu per intero, oppure lo proponi dall'eccedenza non usata nel T/RT dell'anno prima."
                + "\nIn RT45 va solo la parte che serve, il resto passa all'anno dopo."
                + "\nI righi RT88, RT89 e RT90 si calcolano solo fino al 2025, con l'aliquota del 26%."
                + "\nLe istruzioni 2026 del rigo RT13 parlano di una quota del 76,92 per cento per le minusvalenze di RT102, mentre quelle 2025 la riferiscono alle perdite del vecchio regime: la scheda usa le minusvalenze per intero."
                + "\nNon sono considerate le minusvalenze certificate dagli intermediari e gli altri redditi finanziari, che puoi scrivere a mano nel risultato del gruppo."
                + "\nPer i redditi finanziari la scheda calcola anche l'imposta sostitutiva del 26% (righi RT52, RT71, RT72, RT73, RT15 e RT74) per il 2024 e il 2025, con il risultato del gruppo, l'uso proposto e l'RT111 che scrivi tu. Non conta RT5, RT14 né la rideterminazione del valore."
                + "\nPer sapere che cosa contiene un rigo passa il mouse sul campo, oppure premi l'icona Info accanto."
                + "\nLa scheda non scrive nulla nelle dichiarazioni né nei movimenti.");
        JPanel Filtri = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        Filtri.add(new JLabel("Uso nell'anno d'imposta:"));
        for (int a = Year.now().getValue() + 1; a >= Principale_Riporti.ANNO_MINIMO + 1; a--) Anno.addItem(a);
        Anno.setSelectedItem(Year.now().getValue() - 1);
        Filtri.add(Anno);
        JButton Aggiorna = Bottone("Aggiorna", "Aggiorna", "Rilegge le dichiarazioni archiviate e le minusvalenze registrate");
        Filtri.add(Aggiorna);
        JButton Guida = Bottone("Guida", "Libro", "Apre il manuale dei riporti");
        Filtri.add(Guida);
        JPanel Risultati = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        Risultati.add(new JLabel("Risultato cripto dal 2023, in euro:"));
        NettoCripto.setToolTipText(SpiegazioniRighi.Html(SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.RISULTATO_CRIPTO, AnnoScelto())));
        Risultati.add(NettoCripto);
        Risultati.add(InfoRigo.Icona("Risultato delle cripto-attività", SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.RISULTATO_CRIPTO, AnnoScelto())));
        Risultati.add(new JLabel("   Risultato redditi finanziari, in euro:"));
        NettoFinanziario.setToolTipText(SpiegazioniRighi.Html(SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.RISULTATO_FINANZIARIO, AnnoScelto())));
        Risultati.add(NettoFinanziario);
        Risultati.add(InfoRigo.Icona("Risultato dei redditi finanziari", SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.RISULTATO_FINANZIARIO, AnnoScelto())));
        JButton Ricalcola = Bottone("Ricalcola", "Calcolatrice", "Rifà le proposte con i risultati scritti qui");
        Risultati.add(Ricalcola);
        JPanel Credito = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        Credito.add(EtichettaRt45);
        Credito.add(Rt45);
        Credito.add(InfoRigo.Icona(() -> "Rigo " + SpiegazioniRighi.Nome(SpiegazioniRighi.Voce.RT45, AnnoScelto()),
                () -> SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.RT45, AnnoScelto())));
        Credito.add(EtichettaRt112);
        Credito.add(Rt112Col2);
        String testoRt112 = SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.RT112_COL2, 2024);
        Rt112Col2.setToolTipText(SpiegazioniRighi.Html(testoRt112));
        IconaRt112 = InfoRigo.Icona("RT112 colonna 2", testoRt112);
        Credito.add(IconaRt112);
        JButton SalvaRt45 = Bottone("Salva il credito", "Salva", "Scrive il credito sulle plusvalenze dell'anno prima, zero se non c'era, vuoto lo cancella");
        Credito.add(SalvaRt45);
        JButton ProponiRt45 = Bottone("Proponi RT45", "Conferma", "Propone come credito l'eccedenza non usata nel T/RT dell'anno prima");
        Credito.add(ProponiRt45);
        JPanel Finanziari = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        Finanziari.add(new JLabel("Redditi finanziari, RT111 colonna 1:"));
        Rt111Col1.setToolTipText(SpiegazioniRighi.Html(SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.RT111_COL1, AnnoScelto())));
        Finanziari.add(Rt111Col1);
        Finanziari.add(InfoRigo.Icona("RT111 colonna 1", SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.RT111_COL1, AnnoScelto())));
        Finanziari.add(new JLabel("colonna 2:"));
        Rt111Col2.setToolTipText(SpiegazioniRighi.Html(SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.RT111_COL2, AnnoScelto())));
        Finanziari.add(Rt111Col2);
        Finanziari.add(InfoRigo.Icona("RT111 colonna 2", SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.RT111_COL2, AnnoScelto())));
        JButton SalvaRt111 = Bottone("Salva RT111", "Salva", "Scrive le colonne 1 e 2 del rigo RT111 per questo anno, vuoto le cancella");
        Finanziari.add(SalvaRt111);
        JPanel Comandi = new JPanel(new GridLayout(4, 1, 0, 4));
        Comandi.add(Filtri);
        Comandi.add(Risultati);
        Comandi.add(Credito);
        Comandi.add(Finanziari);
        JPanel Nord = new JPanel(new BorderLayout(0, 6));
        Nord.add(Testo, BorderLayout.NORTH);
        Nord.add(Comandi, BorderLayout.CENTER);
        JPanel Info = new JPanel(new GridLayout(5, 1));
        Info.add(Fonti);
        Info.add(ConInfo(RiepilogoCripto, () -> "Rigo " + SpiegazioniRighi.Nome(SpiegazioniRighi.Voce.GRUPPO_CRIPTO, AnnoScelto()),
                () -> SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.GRUPPO_CRIPTO, AnnoScelto())));
        Info.add(ConInfo(RiepilogoFinanziario, () -> "Rigo " + SpiegazioniRighi.Nome(SpiegazioniRighi.Voce.GRUPPO_FINANZIARIO, AnnoScelto()),
                () -> SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.GRUPPO_FINANZIARIO, AnnoScelto())));
        Info.add(ConInfo(RiepilogoRighi, () -> "I righi delle plusvalenze del " + AnnoScelto(), () -> SpiegazioniRighi.CatenaCripto(AnnoScelto())));
        Info.add(ConInfo(RiepilogoRt74, () -> "I righi dei redditi finanziari del " + AnnoScelto(), () -> SpiegazioniRighi.CatenaFinanziaria(AnnoScelto())));
        Nord.add(Info, BorderLayout.SOUTH);
        add(Nord, BorderLayout.NORTH);

        ModelloMinus = new DefaultTableModel(new String[]{"Anno", "Gruppo", "Perdita €", "Riportabile €", "Indicata", "Ultimo anno", "Usato €",
            "Residuo €", "Stato nell'anno scelto", "Provenienza", "Nota", "Id"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }

            @Override
            public Class<?> getColumnClass(int c) {
                return c == 2 || c == 3 || c == 6 || c == 7 ? BigDecimal.class : String.class;
            }
        };
        TabellaMinus = Tabella(ModelloMinus);
        TabellaMinus.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        TabellaMinus.removeColumn(TabellaMinus.getColumnModel().getColumn(COLONNA_ID));
        int[] LarghezzeMinus = {60, 260, 90, 100, 70, 90, 90, 90, 210, 170, 300};
        for (int i = 0; i < LarghezzeMinus.length; i++) TabellaMinus.getColumnModel().getColumn(i).setPreferredWidth(LarghezzeMinus[i]);
        Tabelle.TooltipHeaderColonne(TabellaMinus, "Anno d'imposta in cui la perdita è stata realizzata", "Gruppo di redditi: le minusvalenze di un gruppo si usano solo contro i redditi dello stesso gruppo",
                "Perdita netta dell'anno", "Quello che si porta in avanti, dopo la soglia dei 2.000 euro per il 2023 e il 2024",
                "Se è indicata nella dichiarazione di quell'anno", "Ultimo anno in cui si può usare, cioè l'anno di origine più quattro",
                "Quanto è stato usato negli anni registrati", "Riportabile meno usato, senza contare l'uso dell'anno scelto",
                "Come sta la minusvalenza nell'anno scelto", "Da dove viene il dato", "Nota scritta dall'utente", null);

        ModelloProposta = new DefaultTableModel(new String[]{"Gruppo", "Anno di origine", "Disponibile €", "Da usare €"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }

            @Override
            public Class<?> getColumnClass(int c) {
                return c <= 1 ? String.class : BigDecimal.class;
            }
        };
        TabellaProposta = Tabella(ModelloProposta);
        TabellaProposta.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        //il gruppo di una riga della proposta dice in quale rigo si usa la minusvalenza e contro che cosa
        TabellaProposta.addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
            @Override
            public void mouseMoved(java.awt.event.MouseEvent e) {
                int r = TabellaProposta.rowAtPoint(e.getPoint()), c = TabellaProposta.columnAtPoint(e.getPoint());
                String testo = null;
                if (r >= 0 && c >= 0 && TabellaProposta.convertColumnIndexToModel(c) == 0) {
                    Object g = ModelloProposta.getValueAt(TabellaProposta.convertRowIndexToModel(r), 0);
                    boolean cripto = g != null && g.toString().startsWith(Principale_Riporti.Gruppo.CRIPTO.testo);
                    testo = SpiegazioniRighi.Testo(cripto ? SpiegazioniRighi.Voce.GRUPPO_CRIPTO : SpiegazioniRighi.Voce.GRUPPO_FINANZIARIO, AnnoScelto());
                }
                TabellaProposta.setToolTipText(SpiegazioniRighi.Html(testo));
            }
        });
        Tabelle.TooltipHeaderColonne(TabellaProposta, "Gruppo di redditi e rigo del modulo in cui si usa", "Anno in cui è nata la minusvalenza", "Quanto resta da riportare, senza contare l'uso dell'anno scelto",
                "Quanto se ne propone di usare nell'anno scelto, dal più vecchio e senza superare la plusvalenza");

        JPanel Centro = new JPanel(new BorderLayout(0, 8));
        JScrollPane SpMinus = new JScrollPane(TabellaMinus);
        SpMinus.setBorder(BorderFactory.createTitledBorder("Minusvalenze da riportare"));
        JScrollPane SpProposta = new JScrollPane(TabellaProposta);
        SpProposta.setBorder(BorderFactory.createTitledBorder("Uso proposto nell'anno scelto"));
        SpProposta.setPreferredSize(new java.awt.Dimension(100, 40 + 4 * TabellaProposta.getRowHeight() + TabellaProposta.getTableHeader().getPreferredSize().height));
        Centro.add(SpMinus, BorderLayout.CENTER);
        Centro.add(SpProposta, BorderLayout.SOUTH);
        add(Centro, BorderLayout.CENTER);

        JPanel Azioni = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        JButton Nuova = Bottone("Aggiungi una minusvalenza", "Nuovo", "Scrive la perdita di un anno da riportare");
        JButton Modifica = Bottone("Modifica", "Modifica", "Corregge la minusvalenza selezionata");
        JButton Elimina = Bottone("Elimina", "Cestino", "Toglie la minusvalenza selezionata e il suo uso");
        JButton Leggi = Bottone("Leggi dalle dichiarazioni", "Documento", "Aggiunge le perdite degli anni in cui il T/RT archiviato chiude in perdita");
        JButton Registra = Bottone("Registra l'uso proposto", "Conferma", "Scrive come usato nell'anno scelto quello che la tabella propone");
        JButton Togli = Bottone("Togli l'uso dell'anno", "Annulla", "Cancella l'uso registrato per l'anno scelto");
        JButton ScriviRt90 = Bottone("Scrivi RT90 in Versamenti", "Invia", "Scrive in Versamenti l'RT90 calcolato qui, che puoi correggere");
        JButton ScriviRt74 = Bottone("Scrivi RT74 in Versamenti", "Invia", "Scrive in Versamenti l'RT74 dei redditi finanziari calcolato qui, che puoi correggere");
        for (JButton b : new JButton[]{Nuova, Modifica, Elimina, Leggi, Registra, Togli, ScriviRt90, ScriviRt74}) Azioni.add(b);
        add(Azioni, BorderLayout.SOUTH);

        Aggiorna.addActionListener(e -> Ricarica());
        Guida.addActionListener(e -> DocumentiAiuto.Apri(DocumentiAiuto.RIPORTI));
        Ricalcola.addActionListener(e -> Ricarica(true));
        SalvaRt45.addActionListener(e -> SalvaRt45());
        ProponiRt45.addActionListener(e -> ProponiRt45());
        ScriviRt90.addActionListener(e -> ScriviRt90());
        ScriviRt74.addActionListener(e -> ScriviRt74());
        SalvaRt111.addActionListener(e -> SalvaRt111());
        Nuova.addActionListener(e -> Nuova());
        Modifica.addActionListener(e -> Modifica());
        Elimina.addActionListener(e -> Elimina());
        Leggi.addActionListener(e -> LeggiDalleDichiarazioni());
        Registra.addActionListener(e -> Registra());
        Togli.addActionListener(e -> TogliUso());
        Anno.addActionListener(e -> {
            if (!InRiempimento) Ricarica();
        });
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) Ricarica();
        });
        Icone.AdattaIconeAlTema(this);
    }

    /** Una riga di riepilogo con l'icona della spiegazione davanti, e la stessa spiegazione come tooltip della riga. */
    private static JPanel ConInfo(JLabel riga, java.util.function.Supplier<String> titolo, java.util.function.Supplier<String> testo) {
        JPanel p = new JPanel(new BorderLayout(6, 0));
        p.add(InfoRigo.Icona(titolo, testo), BorderLayout.WEST);
        p.add(riga, BorderLayout.CENTER);
        return p;
    }

    private static JButton Bottone(String Testo, String Icona, String Suggerimento) {
        JButton b = new JButton(Testo);
        Icone.Imposta(b, Icona);
        b.setToolTipText(Suggerimento);
        return b;
    }

    /** Una tabella nello stile delle altre: intestazione, righe alternate, importi a destra con due decimali. */
    private static JTable Tabella(DefaultTableModel modello) {
        JTable t = new JTable(modello);
        t.setAutoCreateRowSorter(true);
        Tabelle.Tabelle_InizializzaHeader(t);
        Tabelle.ColoraTabellaSemplice(t);
        JTable Appoggio = new JTable();
        Tabelle.ColoraTabellaSemplice(Appoggio);
        TableCellRenderer RendererRighe = Appoggio.getDefaultRenderer(Object.class);
        t.setDefaultRenderer(BigDecimal.class, (tab, v, selezionata, fuoco, riga, colonna) -> {
            Component c = RendererRighe.getTableCellRendererComponent(tab,
                    v instanceof BigDecimal b ? b.setScale(2, RoundingMode.HALF_UP).toPlainString() : "", selezionata, fuoco, riga, colonna);
            if (c instanceof JLabel etichetta) etichetta.setHorizontalAlignment(JLabel.RIGHT);
            return c;
        });
        return t;
    }

    private Window Proprietario() {
        return SwingUtilities.getWindowAncestor(this);
    }

    private int AnnoScelto() {
        Object a = Anno.getSelectedItem();
        return a == null ? Year.now().getValue() - 1 : (Integer) a;
    }

    /** @return quante minusvalenze mostra la tabella adesso */
    int MinusvalenzeMostrate() {
        return ModelloMinus.getRowCount();
    }

    /** @return quante righe ha la proposta adesso */
    int RigheProposta() {
        return ModelloProposta.getRowCount();
    }

    /** @return la proposta cripto dell'ultima lettura, {@code null} se non ce n'è ancora una */
    Principale_Riporti.Proposta UltimaPropostaCripto() {
        return UltimaCripto;
    }

    /** @return la proposta dei redditi finanziari dell'ultima lettura, {@code null} se non ce n'è ancora una */
    Principale_Riporti.Proposta UltimaPropostaFinanziario() {
        return UltimaFinanziario;
    }

    /** @return i righi RT dell'ultima lettura, {@code null} se non ce ne sono ancora */
    Principale_Riporti.Righi UltimiRighi() {
        return UltimiRighi;
    }

    /** Sceglie l'anno come farebbe l'utente con la tendina. */
    void ImpostaAnno(int anno) {
        Anno.setSelectedItem(anno);
    }

    /** Scrive i risultati come farebbe l'utente e ricalcola le proposte. */
    void ImpostaNetti(String cripto, String finanziario) {
        NettoCripto.setText(cripto);
        NettoFinanziario.setText(finanziario);
        Ricarica(true);
    }

    /** Rilegge dichiarazioni e registro e ridisegna le tabelle, con i risultati delle dichiarazioni archiviate. */
    public void Ricarica() {
        Ricarica(false);
    }

    private static String Due(BigDecimal b) {
        return b.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    /** @return il numero scritto nel campo, {@code null} se è vuoto, {@code ERRORE} se non è un numero */
    private static final BigDecimal ERRORE = new BigDecimal("-0.0000001");

    private static BigDecimal Leggi(JTextField campo) {
        if (campo.getText().isBlank()) return null;
        BigDecimal v = FormatoNumeri.Leggi(campo.getText());
        return v == null ? ERRORE : v;
    }

    /** Come {@link #Leggi}, ma un campo rimasto come la scheda lo ha riempito vale l'importo archiviato, con tutti i suoi decimali. */
    private static BigDecimal Leggi(JTextField campo, BigDecimal archiviato) {
        BigDecimal v = Leggi(campo);
        return archiviato != null && v != null && v != ERRORE && campo.getText().trim().equals(FormatoNumeri.PerCampo(archiviato)) ? archiviato : v;
    }

    private void Ricarica(boolean ConNettiScritti) {
        InRiempimento = true;
        try {
            int anno = AnnoScelto();
            List<Dichiarazioni.Dichiarazione> dichiarazioni = Dichiarazioni.Elenco();
            BigDecimal criptoArchiviato = Principale_Riporti.NettoArchiviato(dichiarazioni, anno);
            BigDecimal derivatiArchiviati = Principale_Riporti.DerivatiArchiviati(dichiarazioni, anno);
            BigDecimal nettoCripto = criptoArchiviato;
            BigDecimal derivati = derivatiArchiviati;
            if (ConNettiScritti) {
                BigDecimal c = Leggi(NettoCripto, criptoArchiviato);
                BigDecimal f = Leggi(NettoFinanziario, derivatiArchiviati);
                if (c == ERRORE || f == ERRORE) {
                    Messaggi.WarningMessage("Riporti", "Un risultato non è valido.", "Scrivi un importo, per esempio 1.234,56, negativo se è una perdita, oppure lascia il campo vuoto.", Proprietario());
                } else {
                    nettoCripto = c;
                    derivati = f;
                }
            } else {
                NettoCripto.setText(FormatoNumeri.PerCampo(criptoArchiviato));
                NettoFinanziario.setText(FormatoNumeri.PerCampo(derivatiArchiviati));
            }
            BigDecimal rt45 = VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RT45, anno);
            Rt45.setText(FormatoNumeri.PerCampo(rt45));
            boolean conColonna2 = Principale_Riporti.HaRt112Colonna2(anno);
            Rt112Col2.setText(conColonna2 ? FormatoNumeri.PerCampo(VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RT112_COL2, anno)) : "");
            for (Component c : new Component[]{EtichettaRt112, Rt112Col2, IconaRt112}) c.setVisible(conColonna2);
            Rt45.setToolTipText(SpiegazioniRighi.Html(SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.RT45, anno)));
            EtichettaRt45.setText("Credito dell'anno prima, per intero (" + (anno > Principale_Riporti.PRIMO_ANNO_CRIPTO ? "RT112 colonna 1, usato in " : "usato in ")
                    + SpiegazioniRighi.Nome(SpiegazioniRighi.Voce.RT45, anno) + "), in euro:");
            RiepilogoRighi.setToolTipText(SpiegazioniRighi.Html(SpiegazioniRighi.CatenaCripto(anno)));
            RiepilogoCripto.setToolTipText(SpiegazioniRighi.Html(SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.GRUPPO_CRIPTO, anno)));
            RiepilogoFinanziario.setToolTipText(SpiegazioniRighi.Html(SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.GRUPPO_FINANZIARIO, anno)));
            RiepilogoRt74.setToolTipText(SpiegazioniRighi.Html(SpiegazioniRighi.CatenaFinanziaria(anno)));
            BigDecimal rt111c1 = VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RT111_COL1, anno);
            BigDecimal rt111c2 = VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RT111_COL2, anno);
            Rt111Col1.setText(FormatoNumeri.PerCampo(rt111c1));
            Rt111Col2.setText(FormatoNumeri.PerCampo(rt111c2));
            Fonti.setText(criptoArchiviato == null ? "Per il " + anno + " non c'è un T/RT archiviato: scrivi i risultati."
                    : "T/RT " + anno + " archiviato: risultato cripto " + Due(criptoArchiviato) + " euro"
                    + (derivatiArchiviati == null ? ", senza derivati." : ", derivati " + Due(derivatiArchiviati) + " euro."));

            List<Principale_Riporti.Minusvalenza> minus = RiportiFiscali.LeggiMinusvalenze();
            Utilizzi = RiportiFiscali.LeggiUtilizzi();
            Mostrate = minus;
            ModelloMinus.setRowCount(0);
            for (Principale_Riporti.Minusvalenza m : minus) {
                BigDecimal usato = Principale_Riporti.Utilizzato(m, Utilizzi, -1);
                ModelloMinus.addRow(new Object[]{String.valueOf(m.origine()), m.gruppo().testo, m.realizzata(), m.riportabile(),
                    m.indicata() ? "Sì" : "No", String.valueOf(Principale_Riporti.UltimoAnno(m.origine())), usato, Principale_Riporti.Residuo(m, Utilizzi, -1),
                    Principale_Riporti.StatoNell(anno, m, Utilizzi).testo, m.provenienza(), m.nota(), m.id()});
            }

            //Il risultato cripto agisce nel gruppo cripto solo dal 2023: prima le cripto stavano nei redditi finanziari
            BigDecimal criptoNelGruppo = Principale_Riporti.GruppoDelRisultatoCripto(anno) == Principale_Riporti.Gruppo.CRIPTO ? nettoCripto : null;
            BigDecimal nettoFin = Principale_Riporti.NettoFinanziario(anno, nettoCripto, derivati, null);
            UltimaCripto = Principale_Riporti.Proponi(Principale_Riporti.Gruppo.CRIPTO, anno, criptoNelGruppo, minus, Utilizzi);
            UltimaFinanziario = Principale_Riporti.Proponi(Principale_Riporti.Gruppo.FINANZIARIO, anno, nettoFin, minus, Utilizzi);
            ModelloProposta.setRowCount(0);
            for (Principale_Riporti.Proposta p : List.of(UltimaCripto, UltimaFinanziario)) {
                for (Principale_Riporti.RigoProposta r : p.righe()) {
                    ModelloProposta.addRow(new Object[]{p.gruppo().testo + " (" + p.gruppo().rigo(anno) + ")", String.valueOf(r.minus().origine()), r.disponibile(), r.daUsare()});
                }
            }
            RiepilogoCripto.setText(Riga(UltimaCripto, criptoNelGruppo));
            RiepilogoFinanziario.setText(Riga(UltimaFinanziario, nettoFin));
            UltimaCatena = Principale_RedditiFinanziari.Calcola(anno, nettoFin,
                    Principale_RedditiFinanziari.MinusUsate(anno, UltimaFinanziario, minus, Utilizzi), rt111c1, rt111c2);
            RiepilogoRt74.setText(UltimaCatena.Calcolata() ? "Redditi finanziari " + anno + ": " + UltimaCatena.nota() : UltimaCatena.nota());

            Principale_Riporti.RighiDelloAnno calcolati = Principale_Riporti.CalcolaRighiDelloAnno(anno, criptoNelGruppo, criptoArchiviato,
                    Principale_Riporti.CorrispettiviECostiArchiviati(dichiarazioni, anno), minus, Utilizzi, VersamentiF24.LeggiEccedenzaRt45(anno));
            BigDecimal registratoCripto = calcolati.usoRegistrato();
            UltimiRighi = calcolati.righi();
            Principale_Riporti.NomiRighi n = Principale_Riporti.Nomi(anno);
            RiepilogoRighi.setText(UltimiRighi.rt90() == null ? UltimiRighi.nota()
                    : "Righi " + anno + ": " + n.rt57() + " " + UltimiRighi.rt57().toPlainString() + ", " + n.rt43() + " " + UltimiRighi.rt43().toPlainString() + ", " + n.rt88() + " " + UltimiRighi.rt88().toPlainString()
                    + ", " + n.rt89() + " " + UltimiRighi.rt89().toPlainString() + ", " + n.rt45() + " " + UltimiRighi.rt45().toPlainString() + ", " + n.rt90() + " " + UltimiRighi.rt90().toPlainString() + " euro"
                    + (UltimiRighi.creditoRt112().signum() > 0 ? ", " + n.credito() + " " + UltimiRighi.creditoRt112().toPlainString() + " euro." : ".")
                    + (registratoCripto.signum() > 0 ? " L'uso del " + n.rt43() + " è quello già registrato." : ""));
        } finally {
            InRiempimento = false;
        }
    }

    private static String Riga(Principale_Riporti.Proposta p, BigDecimal netto) {
        String nome = p.gruppo().testo + " (" + p.gruppo().rigo(p.anno()) + "): ";
        if (netto == null) return nome + "senza un risultato non si propone niente.";
        return nome + "risultato " + Due(netto) + " euro, plusvalenza su cui agiscono i riporti " + Due(p.base()) + " euro, uso proposto " + Due(p.totale())
                + " euro, restano " + Due(p.restante()) + " euro.";
    }

    private Principale_Riporti.Minusvalenza Selezionata() {
        int v = TabellaMinus.getSelectedRow();
        if (v < 0) {
            Messaggi.InfoMessage("Riporti", "Seleziona prima una minusvalenza nella tabella.", Proprietario());
            return null;
        }
        int id = (Integer) ModelloMinus.getValueAt(TabellaMinus.convertRowIndexToModel(v), COLONNA_ID);
        for (Principale_Riporti.Minusvalenza m : Mostrate) {
            if (m.id() == id) return m;
        }
        return null;
    }

    private void Nuova() {
        GUI_Riporto.Risultato r = new GUI_Riporto(Proprietario(), null).Mostra();
        if (r == null) return;
        if (Mostrate.stream().anyMatch(m -> m.origine() == r.origine() && m.gruppo() == r.gruppo())) {
            AppDialog.DialogResult s = AppDialog.builder(Proprietario()).windowTitle("Anno già registrato").bodyTitle("Per questo anno c'è già una minusvalenza")
                    .showTitleInBody(true).theme().type(AppDialog.DialogType.WARNING).message("")
                    .details("Salvando, la minusvalenza del " + r.origine() + " di questo gruppo viene sostituita e il suo uso registrato resta.")
                    .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                    .action(AppDialog.DialogAction.builder("sostituisci", "Sostituisci").role(AppDialog.ActionRole.PRIMARY).build())
                    .showDialog();
            if (s == null || !s.isAction("sostituisci")) return;
        }
        Salva(new Principale_Riporti.Minusvalenza(0, r.gruppo(), r.origine(), r.realizzata(), r.riportabile(), r.indicata(), Principale_Riporti.PROVENIENZA_MANUALE, r.nota()));
    }

    private void Modifica() {
        Principale_Riporti.Minusvalenza m = Selezionata();
        if (m == null) return;
        GUI_Riporto.Risultato r = new GUI_Riporto(Proprietario(), m).Mostra();
        if (r == null) return;
        Salva(new Principale_Riporti.Minusvalenza(m.id(), m.gruppo(), m.origine(), r.realizzata(), r.riportabile(), r.indicata(),
                Principale_Riporti.ProvenienzaDopoModifica(m, r.realizzata(), r.riportabile(), r.indicata()), r.nota()));
    }

    private void Salva(Principale_Riporti.Minusvalenza m) {
        if (RiportiFiscali.ScriviMinusvalenza(m) < 0) {
            Messaggi.WarningMessage("Riporti", "La minusvalenza non si è potuta salvare.", "Riprova dopo aver controllato che il database sia aperto.", Proprietario());
        }
        Ricarica();
    }

    private void Elimina() {
        Principale_Riporti.Minusvalenza m = Selezionata();
        if (m == null) return;
        AppDialog.DialogResult r = AppDialog.builder(Proprietario()).windowTitle("Elimina la minusvalenza").bodyTitle("Toglie la minusvalenza dal registro")
                .showTitleInBody(true).theme().type(AppDialog.DialogType.WARNING).message("")
                .details("La minusvalenza del " + m.origine() + " di " + m.riportabile().setScale(2, RoundingMode.HALF_UP).toPlainString()
                        + " euro riportabili esce dal registro, insieme all'uso che ne è stato registrato negli anni.")
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("elimina", "Elimina").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (r == null || !r.isAction("elimina")) return;
        if (!RiportiFiscali.EliminaMinusvalenza(m.id())) {
            Messaggi.WarningMessage("Riporti", "La minusvalenza non si è potuta eliminare.", "Riprova dopo aver controllato che il database sia aperto.", Proprietario());
        }
        Ricarica();
    }

    private void LeggiDalleDichiarazioni() {
        List<Principale_Riporti.Minusvalenza> nuove = Principale_Riporti.DaDichiarazioni(Dichiarazioni.Elenco(), RiportiFiscali.LeggiMinusvalenze());
        if (nuove.isEmpty()) {
            Messaggi.InfoMessage("Riporti", "Nessuna perdita da aggiungere.", Proprietario());
            return;
        }
        StringBuilder sb = new StringBuilder("Vengono aggiunte " + nuove.size() + (nuove.size() == 1 ? " minusvalenza" : " minusvalenze") + ":<br>");
        for (Principale_Riporti.Minusvalenza m : nuove) {
            sb.append(m.origine()).append(": perdita ").append(m.realizzata().setScale(2, RoundingMode.HALF_UP).toPlainString()).append(" euro, riportabili ")
                    .append(m.riportabile().setScale(2, RoundingMode.HALF_UP).toPlainString()).append(" euro, ")
                    .append(m.indicata() ? "indicata (dichiarazione definitiva)" : "da confermare (dichiarazione non definitiva)").append("<br>");
        }
        sb.append("<br>Quelle da confermare non si usano finché non segni che sono indicate nella dichiarazione.");
        AppDialog.DialogResult r = AppDialog.builder(Proprietario()).windowTitle("Leggi dalle dichiarazioni").bodyTitle("Aggiunge le perdite degli anni archiviati")
                .showTitleInBody(true).theme().type(AppDialog.DialogType.INFO).message("").details(sb.toString())
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("aggiungi", "Aggiungi").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (r == null || !r.isAction("aggiungi")) return;
        List<String> fallite = new ArrayList<>();
        for (Principale_Riporti.Minusvalenza m : nuove) {
            if (RiportiFiscali.ScriviMinusvalenza(m) < 0) fallite.add(String.valueOf(m.origine()));
        }
        if (!fallite.isEmpty()) {
            Messaggi.WarningMessage("Riporti", "Non si è potuto salvare: " + String.join(", ", fallite) + ".", "Riprova dopo aver controllato che il database sia aperto.", Proprietario());
        }
        Ricarica();
    }

    private void Registra() {
        BigDecimal totale = BigDecimal.ZERO;
        if (UltimaCripto != null) totale = totale.add(UltimaCripto.totale());
        if (UltimaFinanziario != null) totale = totale.add(UltimaFinanziario.totale());
        if (totale.signum() == 0) {
            Messaggi.InfoMessage("Riporti", "Non c'è niente da registrare per questo anno.", Proprietario());
            return;
        }
        int anno = AnnoScelto();
        AppDialog.DialogResult r = AppDialog.builder(Proprietario()).windowTitle("Registra l'uso").bodyTitle("Scrive l'uso proposto per il " + anno)
                .showTitleInBody(true).theme().type(AppDialog.DialogType.INFO).message("")
                .details("Risultano usati " + Due(totale) + " euro di minusvalenze nel " + anno
                        + ". Quello che era già registrato per quell'anno viene sostituito.")
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("registra", "Registra").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (r == null || !r.isAction("registra")) return;
        List<Principale_Riporti.Utilizzo> nuovi = Principale_Riporti.UtilizziDa(anno, UltimaCripto, UltimaFinanziario);
        if (!RiportiFiscali.SostituisciUtilizzi(anno, nuovi)) {
            Messaggi.WarningMessage("Riporti", "L'uso non si è potuto registrare.", "Quello di prima è rimasto. Riprova dopo aver controllato che il database sia aperto.", Proprietario());
        }
        Ricarica();
    }

    private void SalvaRt45() {
        BigDecimal valore = Leggi(Rt45);
        if (valore == ERRORE || (valore != null && valore.signum() < 0)) {
            Messaggi.WarningMessage("Riporti", "Il credito dell'anno prima non è valido.", "Scrivi un importo uguale o maggiore di zero, per esempio 1.234, oppure lascia il campo vuoto per cancellarlo.", Proprietario());
            return;
        }
        if (valore != null) valore = valore.setScale(0, RoundingMode.HALF_UP);
        int anno = AnnoScelto();
        boolean conColonna2 = Principale_Riporti.HaRt112Colonna2(anno);
        BigDecimal usato = conColonna2 ? Leggi(Rt112Col2) : null;
        if (usato != null && usato != ERRORE) usato = usato.setScale(0, RoundingMode.HALF_UP);
        if (usato == ERRORE || (usato != null && (usato.signum() < 0 || usato.compareTo(valore == null ? BigDecimal.ZERO : valore) > 0))) {
            Messaggi.WarningMessage("Riporti", "La parte del credito già usata in F24 non è valida.", "Scrivi un importo fra zero e il credito dell'anno prima, oppure lascia il campo vuoto.", Proprietario());
            return;
        }
        if (!VersamentiF24.ScriviDichiarato(VersamentiF24.CHIAVE_RT45, anno, valore)
                || (conColonna2 && !VersamentiF24.ScriviDichiarato(VersamentiF24.CHIAVE_RT112_COL2, anno, usato))) {
            Messaggi.WarningMessage("Riporti", "L'importo non si è potuto salvare.", "Riprova dopo aver controllato che il database sia aperto.", Proprietario());
            return;
        }
        //i risultati scritti nei campi restano, come per l'RT111
        Ricarica(true);
    }

    /**
     * Ricava dal T/RT dell'anno prima l'eccedenza non usata e, dopo aver chiesto la parte chiesta a rimborso nel rigo RX21 colonna 4,
     * scrive il resto come RT45.
     */
    private void ProponiRt45() {
        int anno = AnnoScelto();
        List<Dichiarazioni.Dichiarazione> dichiarazioni = Dichiarazioni.Elenco();
        List<Principale_Riporti.Minusvalenza> minus = RiportiFiscali.LeggiMinusvalenze();
        List<Principale_Riporti.Utilizzo> utilizzi = RiportiFiscali.LeggiUtilizzi();
        BigDecimal rt45Prima = VersamentiF24.LeggiEccedenzaRt45(anno - 1);
        BigDecimal rimborso = VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RX21_COL4, anno - 1);
        Principale_Riporti.PropostaRt45 p = Principale_Riporti.ProponiRt45(anno, dichiarazioni, minus, utilizzi, rt45Prima, rimborso);
        UltimaPropostaRt45 = p;
        if (p.importo() == null) {
            Messaggi.InfoMessage("Riporti", p.nota(), Proprietario());
            return;
        }
        //La domanda si fa anche se l'RT45 c'è già (rt45 null): qui si corregge una risposta, non si aspetta quella dell'archiviazione
        Principale_RiportiGuida.Domanda domanda = Principale_RiportiGuida.DomandaRimborso(anno, dichiarazioni, minus, utilizzi, null, rt45Prima, rimborso);
        BigDecimal attuale = VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RT45, anno);
        if (domanda == null) {
            //Nessuna eccedenza dell'anno prima: il credito è zero, non c'è niente da chiedere
            Messaggi.InfoMessage("Riporti", p.nota(), Proprietario());
            return;
        }
        //Qui il pulsante scrive sempre l'RT45: senza una risposta data si parte da zero rimborsato, e il campo lo mostra
        if (domanda.rimborsoNoto() == null) {
            domanda = new Principale_RiportiGuida.Domanda(domanda.tipo(), domanda.anno(), domanda.minus(), domanda.credito(), BigDecimal.ZERO,
                    domanda.titolo(), domanda.testo());
        }
        List<Principale_RiportiGuida.Risposta> risposte = GUI_RiportiGuida.Chiedi(Proprietario(), "Proposta per RT45",
                p.nota()
                + (attuale == null ? "" : " Quello scritto adesso è " + attuale.toPlainString() + " euro e viene sostituito."),
                List.of(domanda), "Scrivi come RT45");
        if (risposte == null || !Principale_RiportiGuida.Applica(risposte)) {
            if (risposte != null) {
                Messaggi.WarningMessage("Riporti", "L'importo non si è potuto salvare.", "Riprova dopo aver controllato che il database sia aperto.", Proprietario());
            }
            return;
        }
        Ricarica();
    }

    /** @return l'ultima proposta per RT45 fatta dal pulsante: serve ai test e alle prove */
    Principale_Riporti.PropostaRt45 UltimaPropostaRt45() {
        return UltimaPropostaRt45;
    }

    private void ScriviRt90() {
        if (UltimiRighi == null || UltimiRighi.rt90() == null) {
            Messaggi.InfoMessage("Riporti", "Per questo anno l'RT90 non si calcola.", Proprietario());
            return;
        }
        int anno = AnnoScelto();
        BigDecimal attuale = VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RT90, anno);
        AppDialog.DialogResult r = AppDialog.builder(Proprietario()).windowTitle("RT90 in Versamenti").bodyTitle("Scrive l'RT90 calcolato in Versamenti")
                .showTitleInBody(true).theme().type(AppDialog.DialogType.INFO).message("")
                .details("L'" + Principale_Riporti.Nomi(anno).rt90() + " del " + anno + " risulta " + UltimiRighi.rt90().toPlainString() + " euro ("
                        + Principale_Riporti.Nomi(anno).rt89() + " " + UltimiRighi.rt89().toPlainString()
                        + " meno " + Principale_Riporti.Nomi(anno).rt45() + " " + UltimiRighi.rt45().toPlainString() + ")."
                        + (attuale == null ? "" : "<br>Sostituisce quello scritto adesso: " + attuale.toPlainString() + " euro.")
                        + "<br>Nella scheda Versamenti lo puoi correggere."
                        + "<br><br>" + SpiegazioniRighi.HtmlSenzaTag(SpiegazioniRighi.PrimaFrase(SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.RT89, anno))
                                + "\n" + SpiegazioniRighi.PrimaFrase(SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.RT45, anno))
                                + "\n" + SpiegazioniRighi.PrimaFrase(SpiegazioniRighi.Codice("1715"))))
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("scrivi", "Scrivi").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (r == null || !r.isAction("scrivi")) return;
        if (!VersamentiF24.ScriviDichiarato(VersamentiF24.CHIAVE_RT90, anno, UltimiRighi.rt90())) {
            Messaggi.WarningMessage("Riporti", "L'RT90 non si è potuto scrivere.", "Riprova dopo aver controllato che il database sia aperto.", Proprietario());
        }
    }

    private void SalvaRt111() {
        BigDecimal c1 = Leggi(Rt111Col1), c2 = Leggi(Rt111Col2);
        if (c1 == ERRORE || c2 == ERRORE || (c1 != null && c1.signum() < 0) || (c2 != null && c2.signum() < 0)) {
            Messaggi.WarningMessage("Riporti", "Un importo del rigo RT111 non è valido.", "Scrivi un importo uguale o maggiore di zero, per esempio 1.234, oppure lascia il campo vuoto per cancellarlo.", Proprietario());
            return;
        }
        int anno = AnnoScelto();
        if (!VersamentiF24.ScriviDichiarato(VersamentiF24.CHIAVE_RT111_COL1, anno, c1 == null ? null : c1.setScale(0, RoundingMode.HALF_UP))
                || !VersamentiF24.ScriviDichiarato(VersamentiF24.CHIAVE_RT111_COL2, anno, c2 == null ? null : c2.setScale(0, RoundingMode.HALF_UP))) {
            Messaggi.WarningMessage("Riporti", "Gli importi non si sono potuti salvare.", "Riprova dopo aver controllato che il database sia aperto.", Proprietario());
            return;
        }
        //i risultati scritti nei campi restano, come per «Ricalcola»: l'RT111 non li deve cancellare
        Ricarica(true);
    }

    private void ScriviRt74() {
        if (UltimaCatena == null || !UltimaCatena.Calcolata()) {
            Messaggi.InfoMessage("Riporti", UltimaCatena == null ? "Per questo anno l'RT74 non si calcola." : UltimaCatena.nota(), Proprietario());
            return;
        }
        int anno = AnnoScelto();
        BigDecimal attuale = VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RT74, anno);
        AppDialog.DialogResult r = AppDialog.builder(Proprietario()).windowTitle("RT74 in Versamenti").bodyTitle("Scrive l'RT74 calcolato in Versamenti")
                .showTitleInBody(true).theme().type(AppDialog.DialogType.INFO).message("")
                .details("L'RT74 del " + anno + " risulta " + UltimaCatena.rt74().toPlainString() + " euro (RT73 " + UltimaCatena.rt73().toPlainString()
                        + " meno RT15 " + UltimaCatena.rt15().toPlainString() + "). Si versa con il codice tributo 1100."
                        + (attuale == null ? "" : "<br>Sostituisce quello scritto adesso: " + attuale.toPlainString() + " euro.")
                        + "<br>Nella scheda Versamenti lo puoi correggere."
                        + "<br><br>" + SpiegazioniRighi.HtmlSenzaTag(SpiegazioniRighi.PrimaFrase(SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.RT73, anno))
                                + "\n" + SpiegazioniRighi.PrimaFrase(SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.RT15, anno))))
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("scrivi", "Scrivi").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (r == null || !r.isAction("scrivi")) return;
        if (!VersamentiF24.ScriviDichiarato(VersamentiF24.CHIAVE_RT74, anno, UltimaCatena.rt74())) {
            Messaggi.WarningMessage("Riporti", "L'RT74 non si è potuto scrivere.", "Riprova dopo aver controllato che il database sia aperto.", Proprietario());
        }
    }

    /** @return i righi dei redditi finanziari dell'ultima lettura: serve ai test e alle prove */
    Principale_RedditiFinanziari.Catena UltimaCatena() {
        return UltimaCatena;
    }

    private void TogliUso() {
        int anno = AnnoScelto();
        if (Utilizzi.stream().noneMatch(u -> u.anno() == anno)) {
            Messaggi.InfoMessage("Riporti", "Per il " + anno + " non c'è un uso registrato.", Proprietario());
            return;
        }
        if (!RiportiFiscali.SostituisciUtilizzi(anno, List.of())) {
            Messaggi.WarningMessage("Riporti", "L'uso non si è potuto togliere.", "Riprova dopo aver controllato che il database sia aperto.", Proprietario());
        }
        Ricarica();
    }
}
