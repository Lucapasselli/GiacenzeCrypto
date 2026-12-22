package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Window;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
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
 * Scheda «Versamenti» di Dichiarazioni (17/12/2026), scritta a mano: per un anno d'imposta, i cinque righi del modello F24 delle
 * imposte sulle cripto-attività, quanto è già stato versato e quanto resta. Le regole sono in {@link Principale_Versamenti}, i
 * dati scritti dall'utente in {@link VersamentiF24}. Informativa: non scrive nulla nell'archivio delle dichiarazioni né nei
 * movimenti. Si rilegge ogni volta che diventa visibile, perché le dichiarazioni si archiviano da altre schede.
 */
public class GUI_Versamenti_Pannello extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final int COLONNA_ID = 7;
    private static final int[] COLONNE_IMPORTO_RIEPILOGO = {5, 6, 7};

    private final JComboBox<Integer> Anno = new JComboBox<>();
    private final JLabel Fonti = new JLabel(" ");
    private final JTextField Rt90 = new JTextField(9);
    private final JTextField Rw8Col2 = new JTextField(7);
    private final JTextField Rw8Col3 = new JTextField(7);
    private final JLabel PropostaRw8 = new JLabel(" ");
    /** Quello che la scheda propone per RW8 colonna 2 dell'anno scelto, {@code null} se non propone niente. */
    private Principale_Versamenti.PropostaColonna2 UltimaProposta;
    private final JLabel Riepilogo = new JLabel(" ");
    private final DefaultTableModel ModelloRighe;
    private final JTable TabellaRighe;
    private final DefaultTableModel ModelloVersamenti;
    private final JTable TabellaVersamenti;
    private List<Principale_Versamenti.Versamento> Mostrati = new ArrayList<>();
    /** I righi come sono stati calcolati nell'ultima lettura: sono quelli che il pulsante dell'F24 prepara. */
    private List<Principale_Versamenti.Riga> UltimeRighe = new ArrayList<>();
    /** La data della valutazione: oggi, salvo nelle prove. */
    private java.util.function.Supplier<LocalDate> Oggi = LocalDate::now;
    private boolean InRiempimento;

    public GUI_Versamenti_Pannello() {
        setLayout(new BorderLayout(0, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        javax.swing.JTextArea Testo = GUI_Dashboard.TestoACapo("I versamenti con il modello F24 delle imposte sulle cripto-attività di un anno d'imposta."
                + "\nGli importi partono dalle dichiarazioni archiviate: il bollo è il totale IC del W/RW, l'imposta sostitutiva sulle plusvalenze la scrivi tu dal rigo RT90, quella sui redditi finanziari (per esempio i derivati) dal rigo RT74."
                + "\nI versamenti già fatti si scrivono qui con la loro data: la scheda li toglie dal dovuto e mostra il residuo. La maggiorazione dello 0,40% compresa in un versamento non conta come imposta versata."
                + "\nPer il bollo le colonne 2 e 3 di RW8 (eccedenza della dichiarazione precedente e eccedenza compensata con il modello F24) le scrivi tu: la scheda propone la colonna 2 dal credito dell'anno prima."
                + "\nNon sono considerati compensazioni nel modello F24, metodo previsionale, rateazione, il prospetto 730-3 del modello 730 e IVAFE."
                + "\nPer sapere che cosa contiene un rigo passa il mouse sul campo o sulla riga della tabella, oppure premi l'icona Info accanto al campo."
                + "\nLa maggiorazione dello 0,40% entro 30 giorni dalla scadenza e il ravvedimento di un rigo scaduto si calcolano da Prepara l'F24."
                + "\nLa scheda non scrive nulla nelle dichiarazioni né nei movimenti.");
        JPanel Filtri = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        Filtri.add(new JLabel("Anno d'imposta:"));
        for (int a = Principale_Versamenti.ANNO_MASSIMO; a >= Principale_Versamenti.ANNO_MINIMO; a--) Anno.addItem(a);
        Filtri.add(Anno);
        JButton Aggiorna = Bottone("Aggiorna", "Aggiorna", "Rilegge le dichiarazioni archiviate e i versamenti");
        Filtri.add(Aggiorna);
        JButton Guida = Bottone("Guida", "Libro", "Apre il manuale dei versamenti");
        Filtri.add(Guida);
        Filtri.add(new JLabel("   RT90 dichiarato, in euro:"));
        Rt90.setToolTipText(SpiegazioniRighi.Html(TestoRt90()));
        Filtri.add(Rt90);
        Filtri.add(InfoRigo.Icona(() -> "Rigo " + SpiegazioniRighi.Nome(SpiegazioniRighi.Voce.RT90, AnnoScelto()), this::TestoRt90));
        JButton SalvaRt90 = Bottone("Salva RT90", "Salva", "Scrive l'importo del rigo RT90 per questo anno, zero se non c'è imposta da versare, vuoto lo cancella");
        Filtri.add(SalvaRt90);
        JPanel Bollo = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        Bollo.add(new JLabel("RW8 colonna 2, in euro:"));
        Rw8Col2.setToolTipText(SpiegazioniRighi.Html(SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.RW8_COL2, AnnoScelto())));
        Bollo.add(Rw8Col2);
        Bollo.add(InfoRigo.Icona("RW8 colonna 2", SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.RW8_COL2, AnnoScelto())));
        Bollo.add(new JLabel("colonna 3, in euro:"));
        Rw8Col3.setToolTipText(SpiegazioniRighi.Html(SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.RW8_COL3, AnnoScelto())));
        Bollo.add(Rw8Col3);
        Bollo.add(InfoRigo.Icona("RW8 colonna 3", SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.RW8_COL3, AnnoScelto())));
        JButton SalvaRw8 = Bottone("Salva RW8", "Salva", "Scrive le colonne 2 e 3 di RW8 per questo anno, zero se non c'era un credito, vuote le cancellano");
        Bollo.add(SalvaRw8);
        JButton UsaProposta = Bottone("Usa la proposta", "Conferma", "Scrive come colonna 2 il credito dell'anno prima");
        Bollo.add(UsaProposta);
        JPanel Campi = new JPanel(new GridLayout(3, 1));
        Campi.add(Filtri);
        Campi.add(Bollo);
        Campi.add(PropostaRw8);
        JPanel Nord = new JPanel(new BorderLayout(0, 6));
        Nord.add(Testo, BorderLayout.NORTH);
        Nord.add(Campi, BorderLayout.CENTER);
        JPanel Info = new JPanel(new GridLayout(2, 1));
        Fonti.setToolTipText(SpiegazioniRighi.Html(SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.RW8_COL1, AnnoScelto())));
        Info.add(Fonti);
        Info.add(Riepilogo);
        Nord.add(Info, BorderLayout.SOUTH);
        add(Nord, BorderLayout.NORTH);

        ModelloRighe = new DefaultTableModel(new String[]{"Voce", "Codice", "Anno rif.", "Rateazione", "Scadenza", "Dovuto €",
            "Versato €", "Residuo €", "Stato", "Note"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }

            @Override
            public Class<?> getColumnClass(int c) {
                return c == 5 || c == 6 || c == 7 ? BigDecimal.class : String.class;
            }
        };
        TabellaRighe = Tabella(ModelloRighe);
        TabellaRighe.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        int[] LarghezzeRighe = {340, 55, 70, 120, 90, 85, 85, 85, 190, 500};
        for (int i = 0; i < LarghezzeRighe.length; i++) TabellaRighe.getColumnModel().getColumn(i).setPreferredWidth(LarghezzeRighe[i]);
        Tabelle.TooltipHeaderColonne(TabellaRighe, "Riga del modello F24. Passa il mouse su una riga per sapere che cosa versa", "Codice tributo da esporre nella sezione Erario",
                "Anno d'imposta da scrivere nel campo anno di riferimento", "Valore del campo rateazione, vuoto se non si compila",
                "Scadenza ordinaria, senza maggiorazione dello 0,40% e senza ravvedimento", "Importo dovuto secondo le regole della scheda",
                "Versamenti scritti qui con quel codice e quell'anno di riferimento, senza la maggiorazione dello 0,40%", "Dovuto meno versato", "Come sta la riga", "Da dove viene l'importo");

        ModelloVersamenti = new DefaultTableModel(new String[]{"Data", "Codice", "Anno rif.", "Importo €", "Di cui 0,40% €", "Nota", "Quietanza", "Id"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }

            @Override
            public Class<?> getColumnClass(int c) {
                return c == 3 || c == 4 ? BigDecimal.class : String.class;
            }
        };
        TabellaVersamenti = Tabella(ModelloVersamenti);
        TabellaVersamenti.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        TabellaVersamenti.removeColumn(TabellaVersamenti.getColumnModel().getColumn(COLONNA_ID));
        int[] LarghezzeVersamenti = {90, 60, 70, 100, 100, 480, 150};
        for (int i = 0; i < LarghezzeVersamenti.length; i++) TabellaVersamenti.getColumnModel().getColumn(i).setPreferredWidth(LarghezzeVersamenti[i]);
        SpiegazioniCelle(TabellaRighe);
        Tabelle.TooltipHeaderColonne(TabellaVersamenti, "Giorno del versamento", "Codice tributo del modello F24", "Anno di riferimento del versamento",
                "Tutto l'importo versato con quel codice", "Quanto dell'importo è la maggiorazione dello 0,40%, che non conta come tributo versato", "Nota scritta dall'utente", "Documento della quietanza, se collegato", null);

        //I righi sono sempre cinque: la tabella prende lo spazio che serve, il resto va ai versamenti
        JPanel Centro = new JPanel(new BorderLayout(0, 8));
        JScrollPane SpRighe = new JScrollPane(TabellaRighe);
        SpRighe.setBorder(BorderFactory.createTitledBorder("Righi del modello F24"));
        SpRighe.setPreferredSize(new java.awt.Dimension(100, 40 + 5 * TabellaRighe.getRowHeight() + TabellaRighe.getTableHeader().getPreferredSize().height));
        JScrollPane SpVersamenti = new JScrollPane(TabellaVersamenti);
        SpVersamenti.setBorder(BorderFactory.createTitledBorder("Versamenti già fatti"));
        Centro.add(SpRighe, BorderLayout.NORTH);
        Centro.add(SpVersamenti, BorderLayout.CENTER);
        add(Centro, BorderLayout.CENTER);

        JPanel Azioni = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        JButton Nuovo = Bottone("Aggiungi un versamento", "Nuovo", "Scrive un versamento già fatto con il modello F24");
        JButton Modifica = Bottone("Modifica", "Modifica", "Corregge il versamento selezionato");
        JButton Elimina = Bottone("Elimina", "Cestino", "Toglie il versamento selezionato, la quietanza resta tra i documenti");
        JButton ApriQuietanza = Bottone("Apri la quietanza", "Documento", "Apre la quietanza del versamento selezionato");
        JButton PreparaF24 = Bottone("Prepara l'F24", "PDF", "Crea il PDF del modello F24 con i righi da versare, sopra il modulo ufficiale");
        for (JButton b : new JButton[]{Nuovo, Modifica, Elimina, ApriQuietanza, PreparaF24}) Azioni.add(b);
        add(Azioni, BorderLayout.SOUTH);

        Aggiorna.addActionListener(e -> Ricarica());
        Guida.addActionListener(e -> DocumentiAiuto.Apri(DocumentiAiuto.VERSAMENTI));
        SalvaRt90.addActionListener(e -> SalvaRt90());
        SalvaRw8.addActionListener(e -> SalvaRw8());
        UsaProposta.addActionListener(e -> UsaProposta());
        Nuovo.addActionListener(e -> Nuovo());
        Modifica.addActionListener(e -> Modifica());
        Elimina.addActionListener(e -> Elimina());
        ApriQuietanza.addActionListener(e -> ApriQuietanza());
        PreparaF24.addActionListener(e -> PreparaF24());
        Anno.addActionListener(e -> {
            if (!InRiempimento) Ricarica();
        });
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) Ricarica();
        });
        Icone.AdattaIconeAlTema(this);
    }

    /** La spiegazione dell'RT90 con il nome del rigo dell'anno scelto (RT39 per il 2023) e il codice con cui si versa. */
    private String TestoRt90() {
        return SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.RT90, AnnoScelto());
    }

    /**
     * Nella tabella dei righi il passaggio del mouse spiega la cella: il codice tributo e la voce dicono che cosa si versa, l'anno e
     * la rateazione come si compilano quei campi, la nota si legge per intero.
     */
    private static void SpiegazioniCelle(JTable t) {
        t.addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
            @Override
            public void mouseMoved(java.awt.event.MouseEvent e) {
                int r = t.rowAtPoint(e.getPoint()), c = t.columnAtPoint(e.getPoint());
                if (r < 0 || c < 0) {
                    t.setToolTipText(null);
                    return;
                }
                int mr = t.convertRowIndexToModel(r), mc = t.convertColumnIndexToModel(c);
                Object codice = t.getModel().getValueAt(mr, 1);
                String testo = switch (mc) {
                    case 0, 1 -> SpiegazioniRighi.Codice(codice == null ? null : codice.toString());
                    case 2 -> SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.ANNO_RIFERIMENTO, 0);
                    case 3 -> SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.RATEAZIONE, 0);
                    default -> {
                        Object v = t.getModel().getValueAt(mr, mc);
                        yield v == null || v.toString().isBlank() ? null : v.toString();
                    }
                };
                t.setToolTipText(SpiegazioniRighi.Html(testo));
            }
        });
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
        //ColoraTabellaSemplice colora solo Object, Double e Integer: gli importi (BigDecimal) hanno una copia del suo renderer, così
        //seguono il motivo a righe e restano a destra senza spostarci le altre colonne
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
        return a == null ? Principale_Versamenti.ANNO_MASSIMO : (Integer) a;
    }

    /** @return quante righe del modello F24 mostra la tabella adesso */
    int RigheMostrate() {
        return ModelloRighe.getRowCount();
    }

    /** @return quanti versamenti mostra la tabella adesso */
    int VersamentiMostrati() {
        return ModelloVersamenti.getRowCount();
    }

    /** Fissa la data della valutazione al posto di quella di oggi: serve ai test e alle prove. */
    void ImpostaOggi(LocalDate data) {
        Oggi = () -> data;
    }

    /** Sceglie l'anno come farebbe l'utente con la tendina. */
    void ImpostaAnno(int anno) {
        Anno.setSelectedItem(anno);
    }

    /** Rilegge dichiarazioni, importo RT90 e versamenti e ridisegna le due tabelle. */
    public void Ricarica() {
        InRiempimento = true;
        try {
            int anno = AnnoScelto();
            BigDecimal rt90 = VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RT90, anno);
            Rt90.setText(FormatoNumeri.PerCampo(rt90));
            Rt90.setToolTipText(SpiegazioniRighi.Html(TestoRt90()));
            Principale_Versamenti.Dati dati = Principale_Versamenti.LeggiDati(anno, rt90);
            Rw8Col2.setText(FormatoNumeri.PerCampo(dati.rw8Colonna2()));
            Rw8Col3.setText(FormatoNumeri.PerCampo(dati.rw8Colonna3()));
            Fonti.setText("Dichiarazioni usate: W/RW " + anno + " " + dati.fonteRW() + ", T/RT " + anno + " " + dati.fonteRT()
                    + (dati.rw8Colonna1() == null ? "" : ". RW8 colonna 1 (totale IC): " + dati.rw8Colonna1().toPlainString() + " euro"));
            List<Principale_Versamenti.Versamento> tutti = VersamentiF24.Leggi();
            List<Principale_Versamenti.Riga> righe = Principale_Versamenti.Calcola(dati, tutti, Oggi.get());
            UltimeRighe = righe;
            AggiornaProposta(anno, tutti);

            ModelloRighe.setRowCount(0);
            BigDecimal daVersare = BigDecimal.ZERO;
            for (Principale_Versamenti.Riga r : righe) {
                ModelloRighe.addRow(new Object[]{r.voce().nome, r.voce().codice, r.annoRiferimento(), r.voce().rateazione.isEmpty() ? "non si compila" : r.voce().rateazione,
                    r.scadenza().format(GUI_VersamentoF24.FORMATO_DATA), r.dovuto(), r.versato(), r.residuo(), r.stato().testo, r.nota()});
                if ((r.stato() == Principale_Versamenti.Stato.DA_VERSARE || r.stato() == Principale_Versamenti.Stato.IN_PROROGA
                        || r.stato() == Principale_Versamenti.Stato.SCADUTO) && r.residuo() != null) {
                    daVersare = daVersare.add(r.residuo());
                }
            }
            long scaduti = righe.stream().filter(r -> r.stato() == Principale_Versamenti.Stato.SCADUTO).count();
            Riepilogo.setText("Residuo da versare: " + daVersare.setScale(2, RoundingMode.HALF_UP).toPlainString() + " euro"
                    + (scaduti > 0 ? ", di cui " + scaduti + (scaduti == 1 ? " riga oltre la scadenza ordinaria" : " righe oltre la scadenza ordinaria") : "") + ".");

            ModelloVersamenti.setRowCount(0);
            Mostrati = new ArrayList<>();
            for (Principale_Versamenti.Versamento v : tutti) {
                boolean dellAnno = false;
                for (Principale_Versamenti.Riga r : righe) {
                    if (r.voce().codice.equals(v.codice()) && r.annoRiferimento() == v.annoRiferimento()) dellAnno = true;
                }
                if (!dellAnno) continue;
                Mostrati.add(v);
                ModelloVersamenti.addRow(new Object[]{v.data().format(GUI_VersamentoF24.FORMATO_DATA), v.codice(), v.annoRiferimento(),
                    v.importo(), v.maggiorazione(), v.nota(), v.documento() > 0 ? "Documento " + v.documento() : "", v.id()});
            }
        } finally {
            InRiempimento = false;
        }
    }

    private void SalvaRt90() {
        BigDecimal valore = null;
        if (!Rt90.getText().isBlank()) {
            valore = FormatoNumeri.LeggiNonNegativo(Rt90.getText());
            if (valore == null) {
                Messaggi.WarningMessage("Versamenti", "L'importo del rigo RT90 non è valido.", "Scrivi un importo uguale o maggiore di zero, per esempio 1.234, oppure lascia il campo vuoto per cancellarlo.", Proprietario());
                return;
            }
            //Il rigo RT90 è in unità di euro come tutta la dichiarazione
            valore = valore.setScale(0, RoundingMode.HALF_UP);
        }
        if (!VersamentiF24.ScriviDichiarato(VersamentiF24.CHIAVE_RT90, AnnoScelto(), valore)) {
            Messaggi.WarningMessage("Versamenti", "L'importo non si è potuto salvare.", "Riprova dopo aver controllato che il database sia aperto.", Proprietario());
            return;
        }
        Ricarica();
    }

    /** Ricava dal bollo dell'anno prima la proposta per la colonna 2 e la scrive sotto i campi. */
    private void AggiornaProposta(int anno, List<Principale_Versamenti.Versamento> tutti) {
        UltimaProposta = null;
        if (anno <= Principale_Versamenti.ANNO_MINIMO) {
            PropostaRw8.setText("Il " + Principale_Versamenti.ANNO_MINIMO + " è il primo anno del bollo sulle cripto-attività: la colonna 2 non ha un anno prima da cui partire.");
            return;
        }
        Principale_Versamenti.Dati prima = Principale_Versamenti.LeggiDati(anno - 1, VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RT90, anno - 1));
        UltimaProposta = Principale_Versamenti.ProponiColonna2(prima, tutti, VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RX27_COL4, anno - 1));
        PropostaRw8.setText("<html>" + UltimaProposta.nota().replace("&", "&amp;").replace("<", "&lt;") + "</html>");
    }

    /** @return {@code null} se il testo non è un importo valido, zero per un campo vuoto, altrimenti l'importo (anche zero) in unità di euro */
    private static BigDecimal ImportoCampo(JTextField campo) {
        if (campo.getText().isBlank()) return BigDecimal.ZERO;
        BigDecimal v = FormatoNumeri.LeggiNonNegativo(campo.getText());
        return v == null ? null : v.setScale(0, RoundingMode.HALF_UP);
    }

    private void SalvaRw8() {
        boolean col2Vuota = Rw8Col2.getText().trim().isEmpty(), col3Vuota = Rw8Col3.getText().trim().isEmpty();
        BigDecimal c2 = ImportoCampo(Rw8Col2), c3 = ImportoCampo(Rw8Col3);
        if (c2 == null || c3 == null) {
            Messaggi.WarningMessage("Versamenti", "Un importo di RW8 non è valido.", "Scrivi un importo uguale o maggiore di zero, per esempio 1.234, oppure lascia il campo vuoto per cancellarlo.", Proprietario());
            return;
        }
        int anno = AnnoScelto();
        if (!VersamentiF24.ScriviDichiarato(VersamentiF24.CHIAVE_RW8_COL2, anno, col2Vuota ? null : c2)
                || !VersamentiF24.ScriviDichiarato(VersamentiF24.CHIAVE_RW8_COL3, anno, col3Vuota ? null : c3)) {
            Messaggi.WarningMessage("Versamenti", "Gli importi non si sono potuti salvare.", "Riprova dopo aver controllato che il database sia aperto.", Proprietario());
            return;
        }
        Ricarica();
    }

    /**
     * Scrive come colonna 2 il credito dell'anno prima meno la parte chiesta a rimborso nel rigo RX27 colonna 4, che chiede nello stesso
     * dialogo delle domande dell'archiviazione.
     */
    private void UsaProposta() {
        if (UltimaProposta == null || UltimaProposta.importo() == null) {
            Messaggi.InfoMessage("Versamenti", "Per questo anno la scheda non ha una proposta per la colonna 2.", Proprietario());
            return;
        }
        int anno = AnnoScelto();
        BigDecimal rimborso = VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RX27_COL4, anno - 1);
        //Il credito è quello dell'anno prima: senza la colonna 2 già scritta (null) la domanda si fa anche per correggere una risposta
        Principale_RiportiGuida.Domanda domanda = Principale_RiportiGuida.DomandaRimborsoBollo(anno, VersamentiF24.Leggi(),
                Principale_Versamenti.LeggiDati(anno - 1, VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RT90, anno - 1)), null,
                rimborso == null ? BigDecimal.ZERO : rimborso);
        if (domanda == null) {
            //Nessun credito da riportare: la colonna 2 è zero
            if (!VersamentiF24.ScriviDichiarato(VersamentiF24.CHIAVE_RW8_COL2, anno, UltimaProposta.importo().setScale(0, RoundingMode.HALF_UP))) {
                Messaggi.WarningMessage("Versamenti", "L'importo non si è potuto salvare.", "Riprova dopo aver controllato che il database sia aperto.", Proprietario());
                return;
            }
            Ricarica();
            return;
        }
        List<Principale_RiportiGuida.Risposta> risposte = GUI_RiportiGuida.Chiedi(Proprietario(), "Proposta per RW8 colonna 2",
                UltimaProposta.nota(), List.of(domanda), "Scrivi come colonna 2");
        if (risposte == null) return;
        if (!Principale_RiportiGuida.Applica(risposte)) {
            Messaggi.WarningMessage("Versamenti", "L'importo non si è potuto salvare.", "Riprova dopo aver controllato che il database sia aperto.", Proprietario());
            return;
        }
        Ricarica();
    }

    /** @return i righi come sono stati calcolati nell'ultima lettura: serve ai test e alle prove */
    List<Principale_Versamenti.Riga> RigheCalcolate() {
        return UltimeRighe;
    }

    /** @return la proposta per la colonna 2 dell'ultima lettura: serve ai test e alle prove */
    Principale_Versamenti.PropostaColonna2 PropostaCorrente() {
        return UltimaProposta;
    }

    private Principale_Versamenti.Versamento Selezionato() {
        int v = TabellaVersamenti.getSelectedRow();
        if (v < 0) {
            Messaggi.InfoMessage("Versamenti", "Seleziona prima un versamento nella tabella.", Proprietario());
            return null;
        }
        int id = (Integer) ModelloVersamenti.getValueAt(TabellaVersamenti.convertRowIndexToModel(v), COLONNA_ID);
        for (Principale_Versamenti.Versamento x : Mostrati) {
            if (x.id() == id) return x;
        }
        return null;
    }

    private void Nuovo() {
        GUI_VersamentoF24.Risultato r = new GUI_VersamentoF24(Proprietario(), AnnoScelto(), null).Mostra();
        if (r == null) return;
        if (VersamentiF24.Aggiungi(r.codice(), r.annoRiferimento(), r.data(), r.importo(), r.maggiorazione(), r.nota(), r.documento()) < 0) {
            Messaggi.WarningMessage("Versamenti", "Il versamento non si è potuto salvare.", "Riprova dopo aver controllato che il database sia aperto.", Proprietario());
        }
        Ricarica();
    }

    private void Modifica() {
        Principale_Versamenti.Versamento v = Selezionato();
        if (v == null) return;
        GUI_VersamentoF24.Risultato r = new GUI_VersamentoF24(Proprietario(), AnnoScelto(), v).Mostra();
        if (r == null) return;
        if (!VersamentiF24.Modifica(v.id(), r.codice(), r.annoRiferimento(), r.data(), r.importo(), r.maggiorazione(), r.nota(), r.documento())) {
            Messaggi.WarningMessage("Versamenti", "Il versamento non si è potuto salvare.", "Riprova dopo aver controllato che il database sia aperto.", Proprietario());
        }
        Ricarica();
    }

    private void Elimina() {
        Principale_Versamenti.Versamento v = Selezionato();
        if (v == null) return;
        AppDialog.DialogResult r = AppDialog.builder(Proprietario()).windowTitle("Elimina il versamento").bodyTitle("Toglie il versamento dalla scheda")
                .showTitleInBody(true).theme().type(AppDialog.DialogType.WARNING).message("")
                .details("Il versamento di " + v.importo().toPlainString() + " euro con il codice " + v.codice() + " del "
                        + v.data().format(GUI_VersamentoF24.FORMATO_DATA) + " non conta più nel residuo."
                        + (v.documento() > 0 ? "<br>La quietanza resta tra i documenti." : ""))
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("elimina", "Elimina").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (r == null || !r.isAction("elimina")) return;
        if (!VersamentiF24.Elimina(v.id())) {
            Messaggi.WarningMessage("Versamenti", "Il versamento non si è potuto eliminare.", "Riprova dopo aver controllato che il database sia aperto.", Proprietario());
        }
        Ricarica();
    }

    private void ApriQuietanza() {
        Principale_Versamenti.Versamento v = Selezionato();
        if (v == null) return;
        if (v.documento() <= 0) {
            Messaggi.InfoMessage("Versamenti", "Questo versamento non ha una quietanza collegata.", Proprietario());
            return;
        }
        if (!DocumentiFonte.Apri(v.documento())) {
            Messaggi.WarningMessage("Versamenti", "La quietanza non si è potuta aprire.", "Il documento potrebbe essere stato eliminato dalla Gestione Documentale.", Proprietario());
        }
    }

    private void PreparaF24() {
        new GUI_PreparaF24(Proprietario(), AnnoScelto(), UltimeRighe, Oggi.get()).setVisible(true);
    }
}
