package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;

/**
 * Scheda «Pool di liquidità» di Analisi Crypto (12/12/2026), scritta a mano: le posizioni nelle pool ricavate dai movimenti (NFT
 * delle posizioni, token LP e vault, pool interne degli exchange), aperte e chiuse, con risultato economico, confronto col tenere
 * fermi i token e plusvalenze fiscali, più i token riconosciuti e i problemi. <b>Informativa</b>: non scrive movimenti. La logica e i
 * testi del dettaglio sono in {@link Principale_PoolLiquidita}. Si rilegge ogni volta che diventa visibile; i valori che chiedono un
 * prezzo (valore attuale, confronto col tenere) si calcolano in sottofondo dopo.
 */
public class GUI_PoolLiquidita_Pannello extends JPanel {

    private final JComboBox<String> Famiglia = new JComboBox<>(new String[]{"Tutte le famiglie", "Posizioni NFT", "Token LP e vault", "Pool interne"});
    private final JComboBox<String> Stato = new JComboBox<>(new String[]{"Tutte", "Aperte", "Chiuse"});
    private final JComboBox<String> Gruppo = new JComboBox<>();
    private final JTextField Cerca = new JTextField(18);
    /** Il popup dei filtri per colonna vuole una finestra: si crea alla prima apertura, quando la scheda è già in una finestra. */
    private Tabelle_PopupSelezioneMultipla Popup;
    private final JLabel Riepilogo = new JLabel(" ");
    private final JLabel Avanzamento = new JLabel(" ");
    private final JTabbedPane Schede = new JTabbedPane();
    private final DefaultTableModel MPosizioni, MOperazioni, MTutte, MToken, MProblemi;
    private final JTable TPosizioni, TOperazioni, TTutte, TToken, TProblemi;
    private final JLabel TitoloOperazioni = new JLabel(" ");
    private final PaginaDettaglio Dettaglio = new PaginaDettaglio();
    private Principale_PoolLiquidita.Quadro Quadro;
    private boolean InRiempimento;
    private boolean DivisoreImpostato;
    private SwingWorker<Void, Principale_PoolLiquidita.Posizione> Valutazione;

    private static final String TUTTI = "Tutti i gruppi";
    /** Colonne del modello delle posizioni: la chiave della posizione e l'ID della prima riga (per il menu dei movimenti), nascoste. */
    private static final int P_VALORE = 5, P_RISULTATO = 6, P_RISPETTO = 7, P_CHIAVE = 9, P_ID = 10;

    public GUI_PoolLiquidita_Pannello() {
        setLayout(new BorderLayout(0, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        //La spiegazione lunga sta dietro il pulsante Info: di solito toglieva spazio alle tabelle
        javax.swing.JTextArea Testo = GUI_Dashboard.TestoACapo("Le posizioni nelle pool di liquidità ricavate dai movimenti: gli NFT delle posizioni (Orca, "
                + "Uniswap versione 3 e simili), i token LP e le quote dei vault, le pool interne degli exchange."
                + "\nUna posizione va dal primo versamento a quando il token della pool torna a zero, anche se nel frattempo passa da un wallet all'altro."
                + "\nIl risultato economico è ritirato più commissioni (più il valore attuale se è aperta), meno versato e costi di rete."
                + "\nIl confronto col tenere valuta alla stessa data i token versati e quelli ritirati: la differenza dice quanto la pool ha reso rispetto al tenere."
                + "\nLe plusvalenze fiscali sono quelle del calcolo, un dato a parte che non si somma al risultato economico."
                + "\nLa sezione è solo informativa: non cambia nessun calcolo.");
        Testo.setVisible(false);
        JPanel Filtri = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        Filtri.add(new JLabel("Famiglia:"));
        Filtri.add(Famiglia);
        Filtri.add(new JLabel("Posizioni:"));
        Filtri.add(Stato);
        Filtri.add(new JLabel("Gruppo wallet:"));
        Filtri.add(Gruppo);
        Filtri.add(new JLabel("Cerca:"));
        Cerca.setToolTipText("Mostra solo le posizioni che contengono il testo in una qualsiasi colonna."
                + "\nCon il tasto destro sull'intestazione di una colonna si sceglie fra i suoi valori");
        Filtri.add(Cerca);
        JButton Aggiorna = new JButton("Aggiorna");
        Icone.Imposta(Aggiorna, "Aggiorna");
        Aggiorna.setToolTipText("Rilegge le posizioni dai movimenti e ricalcola i valori");
        Filtri.add(Aggiorna);
        JButton Guida = new JButton("Guida");
        Icone.Imposta(Guida, "Libro");
        Guida.setToolTipText("Apre il manuale alla sezione Pool di liquidità");
        Filtri.add(Guida);
        JButton Info = new JButton("Info");
        Icone.Imposta(Info, "Info");
        Info.setToolTipText("Mostra o nasconde la spiegazione di come si leggono le posizioni");
        Info.addActionListener(e -> {
            Testo.setVisible(!Testo.isVisible());
            revalidate();
        });
        Filtri.add(Info);
        JPanel Nord = new JPanel(new BorderLayout(0, 6));
        Nord.add(Testo, BorderLayout.NORTH);
        Nord.add(Filtri, BorderLayout.CENTER);
        JPanel Righe = new JPanel(new java.awt.GridLayout(2, 1));
        Righe.add(Riepilogo);
        Avanzamento.setForeground(javax.swing.UIManager.getColor("Label.disabledForeground"));
        Righe.add(Avanzamento);
        Nord.add(Righe, BorderLayout.SOUTH);
        add(Nord, BorderLayout.NORTH);

        //Poche colonne per leggere la tabella a colpo d'occhio: il resto (token, rete, wallet, commissioni, costi di rete, se tenuti
        //fermi, pool contro tenere fermi) sta nel dettaglio della riga selezionata
        MPosizioni = Modello("Famiglia", "Pool", "Periodo", "Versato €", "Ritirato €", "Valore attuale €", "Risultato €", "Rispetto al tenere €",
                "Plusvalenze fiscali €", "Chiave", "ID");
        TPosizioni = Tabella(MPosizioni, P_ID, P_CHIAVE);
        Tabelle.Tabelle_OrdinamentoNumerico(TPosizioni, 3, 4, 5, 6, 7, 8);
        //La ricerca di testo guarda le colonne che si vedono, non la chiave e l'ID di servizio
        TPosizioni.putClientProperty(Tabelle.PROP_COLONNE_RICERCA, new int[]{0, 1, 2, 3, 4, 5, 6, 7, 8});
        Cerca.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                ApplicaRicerca();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                ApplicaRicerca();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                ApplicaRicerca();
            }
        });
        //Larghezze di partenza (colonne di vista: chiave e ID sono tolte)
        int[] Larghezze = {120, 280, 200, 110, 110, 120, 110, 140, 135};
        for (int i = 0; i < Larghezze.length; i++) TPosizioni.getColumnModel().getColumn(i).setPreferredWidth(Larghezze[i]);
        TPosizioni.setAutoResizeMode(JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);
        Tabelle.TooltipHeaderColonne(TPosizioni, "Posizione NFT, token LP o vault, pool interna di un exchange",
                "I token versati nella posizione e, fra parentesi, il token della pool. Token, rete e wallet sono nel dettaglio",
                "Dal primo versamento a quando il token della pool è tornato a zero (\"aperta\" se è ancora in corso)",
                "Valore dei token versati quando sono entrati",
                "Valore dei token ritirati quando sono usciti, più le commissioni raccolte dalla posizione. Il dettaglio le tiene separate",
                "Valore di oggi della posizione aperta (n.d. senza prezzo)",
                "Ritirato più commissioni più valore attuale, meno versato e costi di rete",
                "Quanto la posizione ha reso rispetto al tenere fermi i token versati, commissioni comprese. Il dettaglio spiega i passaggi",
                "Somma delle plusvalenze scritte dal calcolo sulle righe della posizione: non si somma al risultato",
                null, null);
        MOperazioni = Modello("Data", "Operazione", "Wallet", "Dati", "Ricevuti", "Valore €", "Plusvalenza €", "Note", "ID");
        TOperazioni = Tabella(MOperazioni, 8);
        Tabelle.Tabelle_OrdinamentoNumerico(TOperazioni, 5, 6);
        MTutte = Modello("Data", "Famiglia", "Pool", "Operazione", "Wallet", "Dati", "Ricevuti", "Valore €", "Plusvalenza €", "ID");
        TTutte = Tabella(MTutte, 9);
        Tabelle.Tabelle_OrdinamentoNumerico(TTutte, 7, 8);
        MToken = Modello("Token", "Nome esteso", "Rete", "Indirizzo", "Di pool", "Riconosciuto da", "Righe", "Chiave");
        TToken = Tabella(MToken, 7);
        Tabelle.Tabelle_OrdinamentoNumerico(TToken, 6);
        Tabelle.TooltipHeaderColonne(TToken, "Simbolo del token", "Nome esteso del token", "Rete", "Indirizzo del contratto", "Sì se la sezione lo tratta come token di pool",
                "La regola di TokenPool.json o la scelta a mano", "Quante gambe di movimenti lo muovono", null);
        MProblemi = Modello("Data", "Pool o token", "Gravità", "Problema", "ID");
        TProblemi = Tabella(MProblemi, 4);
        TProblemi.getColumnModel().getColumn(3).setPreferredWidth(650);

        JPanel PannelloOperazioni = new JPanel(new BorderLayout(0, 4));
        PannelloOperazioni.add(TitoloOperazioni, BorderLayout.NORTH);
        PannelloOperazioni.add(new JScrollPane(TOperazioni), BorderLayout.CENTER);
        JScrollPane SP = new JScrollPane(TPosizioni);
        SP.setPreferredSize(new Dimension(100, 200));
        JSplitPane Divisione = new JSplitPane(JSplitPane.VERTICAL_SPLIT, SP, PannelloOperazioni);
        Divisione.setResizeWeight(0.6);
        Schede.addTab("Posizioni", Divisione);
        Schede.addTab("Tutte le operazioni", new JScrollPane(TTutte));
        JPanel PannelloToken = new JPanel(new BorderLayout(0, 6));
        JPanel PulsantiToken = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        JButton Si = new JButton("È una pool");
        Icone.Imposta(Si, "Conferma");
        Si.setToolTipText("Il token selezionato è di una pool: la scelta vince sulle regole");
        JButton No = new JButton("Non è una pool");
        Icone.Imposta(No, "Deseleziona");
        No.setToolTipText("Il token selezionato non è di una pool: la scelta vince sulle regole");
        JButton Togli = new JButton("Togli la scelta");
        Icone.Imposta(Togli, "Ripristina");
        Togli.setToolTipText("Il token selezionato torna alle regole di TokenPool.json");
        JButton Altro = new JButton("Segna un altro token");
        Icone.Imposta(Altro, "Nuovo");
        Altro.setToolTipText("Sceglie fra i token dei movimenti uno che le regole non riconoscono");
        PulsantiToken.add(Si);
        PulsantiToken.add(No);
        PulsantiToken.add(Togli);
        PulsantiToken.add(Altro);
        PannelloToken.add(GUI_Dashboard.TestoACapo("I token LP e vault che le regole riconoscono, e quelli scelti a mano."
                + "\nLe regole sono in config/varie/TokenPool.json e la scelta a mano vince sempre."
                + "\nLe posizioni NFT (Orca, Uniswap versione 3) e le pool interne il programma le riconosce da solo."), BorderLayout.NORTH);
        PannelloToken.add(new JScrollPane(TToken), BorderLayout.CENTER);
        PannelloToken.add(PulsantiToken, BorderLayout.SOUTH);
        Schede.addTab("Token di pool", PannelloToken);
        Schede.addTab("Problemi", new JScrollPane(TProblemi));

        JScrollPane SD = new JScrollPane(Dettaglio);
        SD.getVerticalScrollBar().setUnitIncrement(16);
        SD.setBorder(BorderFactory.createTitledBorder("Dettaglio della riga selezionata"));
        SD.setPreferredSize(new Dimension(100, 330));
        JSplitPane DivisioneDettaglio = new JSplitPane(JSplitPane.VERTICAL_SPLIT, Schede, SD);
        DivisioneDettaglio.setResizeWeight(0.5);
        add(DivisioneDettaglio, BorderLayout.CENTER);

        Aggiorna.addActionListener(e -> Ricarica());
        Famiglia.addActionListener(e -> {
            if (!InRiempimento) Riempi();
        });
        Stato.addActionListener(e -> {
            if (!InRiempimento) Riempi();
        });
        Gruppo.addActionListener(e -> {
            if (!InRiempimento) Riempi();
        });
        TPosizioni.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !InRiempimento) {
                RiempiOperazioni();
                MostraDettaglio(TPosizioni);
            }
        });
        TOperazioni.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !InRiempimento && TOperazioni.getSelectedRow() >= 0) MostraDettaglio(TOperazioni);
        });
        TTutte.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !InRiempimento) MostraDettaglio(TTutte);
        });
        TProblemi.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !InRiempimento) MostraDettaglio(TProblemi);
        });
        TToken.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !InRiempimento) Dettaglio.Mostra(null);
        });
        Schede.addChangeListener(e -> MostraDettaglio(TabellaVisibile()));
        Si.addActionListener(e -> Scegli(TokenPool.SI));
        No.addActionListener(e -> Scegli(TokenPool.NO));
        Togli.addActionListener(e -> Scegli(null));
        Altro.addActionListener(e -> SegnaAltro());
        Guida.addActionListener(e -> DocumentiAiuto.Apri(DocumentiAiuto.CLASSIFICAZIONI_MOVIMENTI, "sezione-pool-liquidita"));
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) {
                Ricarica();
                if (!DivisoreImpostato) {
                    DivisoreImpostato = true;
                    SwingUtilities.invokeLater(() -> DivisioneDettaglio.setDividerLocation(0.5));
                }
            }
        });
        //Il pannello nasce dopo initComponents: le icone nere vanno adattate al tema qui (Icone è idempotente)
        Icone.AdattaIconeAlTema(this);
    }

    private static DefaultTableModel Modello(String... Colonne) {
        return new DefaultTableModel(Colonne, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
    }

    /** Tabella di sola lettura con l'ID nascosto nella colonna indicata del modello, altre colonne nascoste e il menu dei movimenti. */
    private JTable Tabella(DefaultTableModel M, int ColonnaId, int... Nascoste) {
        JTable t = new JTable(M);
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        t.setAutoCreateRowSorter(true);
        Tabelle.Tabelle_InizializzaHeader(t);
        Tabelle.ColoraTabellaSemplice(t);
        Set<Integer> Via = new TreeSet<>(java.util.Comparator.reverseOrder());
        Via.add(ColonnaId);
        for (int n : Nascoste) Via.add(n);
        for (int c : Via) t.removeColumn(t.getColumnModel().getColumn(c));
        if (M != MToken) {
            t.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mouseReleased(java.awt.event.MouseEvent evt) {
                    Principale.ApriMenuMovimenti(t, evt, ColonnaId, Funzioni.ProfiloMenuMovimenti.COMPLETO, GUI_PoolLiquidita_Pannello.this::Ricarica);
                }
            });
        }
        return t;
    }

    /** Ricalcola il quadro dalle righe di adesso, riempie le tabelle e fa partire la valutazione in sottofondo. */
    public final void Ricarica() {
        if (Valutazione != null) Valutazione.cancel(false);
        Quadro = Principale_PoolLiquidita.Calcola();
        InRiempimento = true;
        Object Scelto = Gruppo.getSelectedItem();
        Gruppo.removeAllItems();
        Gruppo.addItem(TUTTI);
        Set<String> G = new TreeSet<>();
        for (Principale_PoolLiquidita.Posizione p : Quadro.Posizioni()) G.add(p.Gruppo);
        G.forEach(Gruppo::addItem);
        Gruppo.setSelectedItem(Scelto != null && G.contains(Scelto.toString()) ? Scelto : TUTTI);
        InRiempimento = false;
        Riempi();
        Valuta();
    }

    private boolean Mostrata(Principale_PoolLiquidita.Posizione p) {
        Object g = Gruppo.getSelectedItem();
        if (g != null && !TUTTI.equals(g) && !g.toString().equals(p.Gruppo)) return false;
        String s = String.valueOf(Stato.getSelectedItem());
        if ("Aperte".equals(s) && !p.Aperta || "Chiuse".equals(s) && p.Aperta) return false;
        return switch (Famiglia.getSelectedIndex()) {
            case 1 -> p.Tipo == Principale_PoolLiquidita.Tipo.NFT;
            case 2 -> p.Tipo == Principale_PoolLiquidita.Tipo.LP;
            case 3 -> p.Tipo == Principale_PoolLiquidita.Tipo.INTERNA;
            default -> true;
        };
    }

    private void Riempi() {
        if (Quadro == null) return;
        InRiempimento = true;
        String Selezionata = ChiaveSelezionata();
        MPosizioni.setRowCount(0);
        Set<String> Mostrate = new LinkedHashSet<>();
        for (Principale_PoolLiquidita.Posizione p : Quadro.Posizioni()) {
            if (!Mostrata(p)) continue;
            Mostrate.add(p.Chiave());
            MPosizioni.addRow(RigaPosizione(p));
        }
        ApplicaRicerca();
        MTutte.setRowCount(0);
        for (Principale_PoolLiquidita.Operazione o : Quadro.Operazioni()) {
            if (!Mostrate.contains(o.Posizione.Chiave())) continue;
            MTutte.addRow(new Object[]{o.Data, o.Posizione.Tipo.Testo, o.Posizione.Nome, o.Tipo.Testo, o.Wallet, o.TestoDati(), o.TestoRicevuti(),
                Principale_PoolLiquidita.E(o.Valore), Principale_PoolLiquidita.E(o.Plusvalenza), o.Id});
        }
        MToken.setRowCount(0);
        for (Principale_PoolLiquidita.TokenVisto t : Quadro.Token()) {
            MToken.addRow(new Object[]{t.Simbolo(), t.NomeEsteso(), t.Rete(), t.Address(), t.Pool() ? "Sì" : "No", t.Motivo(), t.Righe(), t.Chiave()});
        }
        MProblemi.setRowCount(0);
        int Errori = 0;
        for (Principale_PoolLiquidita.Problema x : Quadro.Problemi()) {
            if (!x.Avviso()) Errori++;
            MProblemi.addRow(new Object[]{x.Data(), x.Pool(), x.Avviso() ? "Avviso" : "Da correggere", x.Testo(), x.Id()});
        }
        Schede.setTitleAt(3, "Problemi (" + MProblemi.getRowCount() + ")");
        AggiornaRiepilogo(Errori);
        if (Selezionata != null) {
            for (int r = 0; r < MPosizioni.getRowCount(); r++) {
                if (Selezionata.equals(MPosizioni.getValueAt(r, P_CHIAVE))) {
                    int v = TPosizioni.convertRowIndexToView(r);
                    if (v >= 0) TPosizioni.setRowSelectionInterval(v, v);
                }
            }
        }
        InRiempimento = false;
        RiempiOperazioni();
        MostraDettaglio(TabellaVisibile());
    }

    /** Ricerca libera in AND con i filtri per colonna (tasto destro sull'intestazione), come nelle altre tabelle del programma. */
    private void ApplicaRicerca() {
        if (Popup == null) {
            java.awt.Window F = SwingUtilities.getWindowAncestor(this);
            if (F == null) return;
            Popup = new Tabelle_PopupSelezioneMultipla(F);
        }
        Tabelle.Tabelle_FiltroColonne(TPosizioni, Cerca, Popup);
    }

    private Object[] RigaPosizione(Principale_PoolLiquidita.Posizione p) {
        String Dal = p.Apertura.length() >= 10 ? p.Apertura.substring(0, 10) : p.Apertura;
        String Al = p.Chiusura.length() >= 10 ? p.Chiusura.substring(0, 10) : p.Chiusura;
        return new Object[]{p.Tipo.Testo, p.Nome, "dal " + Dal + (p.Aperta ? ", aperta" : " al " + Al), Principale_PoolLiquidita.E(p.Versato),
            Principale_PoolLiquidita.E(p.Ritirato.add(p.Commissioni)), p.Aperta ? Valore(p, p.ValoreAttuale) : "", Valore(p, p.Risultato()),
            Valore(p, p.RispettoAlTenere()), Principale_PoolLiquidita.E(p.Plusvalenze), p.Chiave(), p.PrimoId};
    }

    /** Un valore che chiede la valutazione: vuoto finché non è fatta, n.d. se manca un prezzo. */
    private static String Valore(Principale_PoolLiquidita.Posizione p, BigDecimal b) {
        if (b != null) return Principale_PoolLiquidita.E(b);
        return p.Valutata ? "n.d." : "";
    }

    private void AggiornaRiepilogo(int Errori) {
        int Aperte = 0, Chiuse = 0, SenzaValore = 0;
        BigDecimal Valore = BigDecimal.ZERO, RisultatoChiuse = BigDecimal.ZERO, Plus = BigDecimal.ZERO;
        boolean InCalcolo = false;
        for (Principale_PoolLiquidita.Posizione p : Quadro.Posizioni()) {
            if (!Mostrata(p)) continue;
            Plus = Plus.add(p.Plusvalenze);
            if (p.Aperta) {
                Aperte++;
                if (p.ValoreAttuale != null) Valore = Valore.add(p.ValoreAttuale);
                else if (p.Valutata) SenzaValore++;
                else InCalcolo = true;
            } else {
                Chiuse++;
                RisultatoChiuse = RisultatoChiuse.add(p.Risultato());
            }
        }
        StringBuilder sb = new StringBuilder("<html>Aperte: <b>").append(Aperte).append("</b>");
        //Un token morto senza prezzo non deve nascondere il valore delle altre: somma parziale, e quante non hanno prezzo
        if (Aperte > 0 && InCalcolo) sb.append(", valore attuale in calcolo");
        else if (Aperte > 0) {
            sb.append(", valore attuale <b>").append(SenzaValore == Aperte ? "n.d." : Principale_PoolLiquidita.E(Valore) + " €").append("</b>");
            if (SenzaValore > 0 && SenzaValore < Aperte) sb.append(" (").append(SenzaValore).append(SenzaValore == 1 ? " senza prezzo)" : " senza prezzo)");
        }
        sb.append(" · Chiuse: <b>").append(Chiuse).append("</b>, risultato economico <b>").append(Principale_PoolLiquidita.E(RisultatoChiuse)).append(" €</b>");
        sb.append(" · Plusvalenze fiscali: <b>").append(Principale_PoolLiquidita.E(Plus)).append(" €</b>");
        if (Errori > 0) sb.append(" · <font color='#c0392b'>").append(Errori).append(Errori == 1 ? " problema" : " problemi").append(" da correggere</font>");
        Riepilogo.setText(sb.append("</html>").toString());
    }

    /** La valutazione in sottofondo: prima le posizioni aperte (prezzo di oggi), poi le chiuse (prezzi alla chiusura). */
    private void Valuta() {
        List<Principale_PoolLiquidita.Posizione> Da = new ArrayList<>();
        for (Principale_PoolLiquidita.Posizione p : Quadro.Posizioni()) if (p.Aperta) Da.add(p);
        for (Principale_PoolLiquidita.Posizione p : Quadro.Posizioni()) if (!p.Aperta) Da.add(p);
        if (Da.isEmpty()) {
            Avanzamento.setText(" ");
            return;
        }
        final Principale_PoolLiquidita.Quadro Q = Quadro;
        long Adesso = System.currentTimeMillis();
        //I prezzi di adesso (in memoria, mai nella cache) servono alle sole posizioni aperte, che si valutano con quelli o per intero sulla strada normale
        final long Marcatore = FunzioniDate.ConvertiDatainLongMinuto(FunzioniDate.ConvertiDatadaLong(Adesso) + " 00:00");
        final PrezziIstantanei.Istantanea[] Istantanea = new PrezziIstantanei.Istantanea[1];
        Valutazione = new SwingWorker<>() {
            @Override
            protected Void doInBackground() {
                Istantanea[0] = PrezziIstantanei.Ottieni(Principale_PoolLiquidita.MoneteDelleAperte(Da));
                for (Principale_PoolLiquidita.Posizione p : Da) {
                    if (isCancelled()) return null;
                    try {
                        //Orca: le commissioni dentro il ritirato delle posizioni già in archivio (lette dalla blockchain, solo a video)
                        Principale_PoolLiquidita.CommissioniOrcaDaCatena(p, CommissioniOrca::DaFirma);
                        Principale_PoolLiquidita.ValutaAdesso(p, Principale_PoolLiquidita.PREZZI, Istantanea[0], Marcatore, Adesso);
                    } catch (RuntimeException ex) {
                        LoggerGC.ScriviErrore(ex);
                        p.Valutata = true;
                    }
                    publish(p);
                }
                return null;
            }

            @Override
            protected void process(List<Principale_PoolLiquidita.Posizione> l) {
                if (Q != Quadro) return;
                int Fatte = 0;
                for (Principale_PoolLiquidita.Posizione p : Da) if (p.Valutata) Fatte++;
                Avanzamento.setText("Valutazione dei prezzi: " + Fatte + " di " + Da.size() + " posizioni");
                for (Principale_PoolLiquidita.Posizione p : l) AggiornaRiga(p);
            }

            @Override
            protected void done() {
                try {
                    if (!isCancelled()) get();
                } catch (Exception ex) {
                    LoggerGC.ScriviErrore(ex);
                }
                if (Q != Quadro || isCancelled()) return;
                Avanzamento.setText(Istantanea[0] == null ? "Valori calcolati con i prezzi a oggi per le aperte e alla chiusura per le chiuse."
                        : "Valori calcolati con i prezzi di adesso (" + Istantanea[0].Ora() + ") per le aperte e alla chiusura per le chiuse.");
                AggiornaRiepilogo(ErroriMostrati());
                MostraDettaglio(TabellaVisibile());
            }
        };
        Avanzamento.setText("Valutazione dei prezzi: 0 di " + Da.size() + " posizioni");
        Valutazione.execute();
    }

    private int ErroriMostrati() {
        int n = 0;
        for (Principale_PoolLiquidita.Problema x : Quadro.Problemi()) if (!x.Avviso()) n++;
        return n;
    }

    /** Riscrive i valori della posizione nella sua riga, se è mostrata. */
    private void AggiornaRiga(Principale_PoolLiquidita.Posizione p) {
        for (int r = 0; r < MPosizioni.getRowCount(); r++) {
            if (!p.Chiave().equals(MPosizioni.getValueAt(r, P_CHIAVE))) continue;
            Object[] Nuova = RigaPosizione(p);
            for (int c : new int[]{P_VALORE, P_RISULTATO, P_RISPETTO}) MPosizioni.setValueAt(Nuova[c], r, c);
        }
        String Sel = ChiaveSelezionata();
        if (p.Chiave().equals(Sel) && Schede.getSelectedIndex() == 0 && TOperazioni.getSelectedRow() < 0) MostraDettaglio(TPosizioni);
    }

    private String ChiaveSelezionata() {
        int r = TPosizioni.getSelectedRow();
        return r < 0 ? null : String.valueOf(MPosizioni.getValueAt(TPosizioni.convertRowIndexToModel(r), P_CHIAVE));
    }

    private Principale_PoolLiquidita.Posizione PosizioneSelezionata() {
        String k = ChiaveSelezionata();
        if (k == null || Quadro == null) return null;
        for (Principale_PoolLiquidita.Posizione p : Quadro.Posizioni()) if (p.Chiave().equals(k)) return p;
        return null;
    }

    /** Le operazioni della posizione selezionata. */
    private void RiempiOperazioni() {
        MOperazioni.setRowCount(0);
        Principale_PoolLiquidita.Posizione p = PosizioneSelezionata();
        if (p == null) {
            TitoloOperazioni.setText("Seleziona una posizione per vederne le operazioni");
            return;
        }
        for (Principale_PoolLiquidita.Operazione o : p.Operazioni) {
            MOperazioni.addRow(new Object[]{o.Data, o.Tipo.Testo, o.Wallet, o.TestoDati(), o.TestoRicevuti(), Principale_PoolLiquidita.E(o.Valore),
                Principale_PoolLiquidita.E(o.Plusvalenza), o.SenzaPrezzo ? "Senza prezzo" : o.Note, o.Id});
        }
        TitoloOperazioni.setText("Operazioni della posizione " + p.Nome + ": " + MOperazioni.getRowCount());
    }

    private JTable TabellaVisibile() {
        return switch (Schede.getSelectedIndex()) {
            case 1 -> TTutte;
            case 2 -> TToken;
            case 3 -> TProblemi;
            default -> TOperazioni.getSelectedRow() >= 0 ? TOperazioni : TPosizioni;
        };
    }

    private static String Valore(JTable t, int ColonnaModello) {
        int r = t.getSelectedRow();
        if (r < 0) return null;
        return String.valueOf(t.getModel().getValueAt(t.convertRowIndexToModel(r), ColonnaModello));
    }

    private void MostraDettaglio(JTable t) {
        Principale_PoolLiquidita.Dettaglio D = null;
        if (Quadro != null && t == TPosizioni) {
            Principale_PoolLiquidita.Posizione p = PosizioneSelezionata();
            if (p != null) D = Principale_PoolLiquidita.DettaglioPosizione(p);
        } else if (Quadro != null && (t == TOperazioni || t == TTutte)) {
            String Id = Valore(t, t == TOperazioni ? 8 : 9);
            Principale_PoolLiquidita.Posizione Sel = t == TOperazioni ? PosizioneSelezionata() : null;
            for (Principale_PoolLiquidita.Operazione o : Quadro.Operazioni()) {
                if (o.Id.equals(Id) && (Sel == null || o.Posizione == Sel)) {
                    D = Principale_PoolLiquidita.DettaglioOperazione(o);
                    break;
                }
            }
        } else if (Quadro != null && t == TProblemi) {
            int r = TProblemi.getSelectedRow();
            if (r >= 0) {
                int m = TProblemi.convertRowIndexToModel(r);
                String Id = String.valueOf(MProblemi.getValueAt(m, 4)), Testo = String.valueOf(MProblemi.getValueAt(m, 3));
                for (Principale_PoolLiquidita.Problema x : Quadro.Problemi()) {
                    if (x.Id().equals(Id) && x.Testo().equals(Testo)) D = Principale_PoolLiquidita.DettaglioProblema(x);
                }
            }
        }
        Dettaglio.Mostra(D);
    }

    /** Scelta a mano sul token selezionato nella scheda dei token: SI, NO o {@code null} per tornare alle regole. */
    private void Scegli(String Scelta) {
        int r = TToken.getSelectedRow();
        if (r < 0) {
            Messaggi.InfoMessage("Token di pool", "Seleziona un token nella scheda <i>Token di pool</i>.", SwingUtilities.getWindowAncestor(this));
            return;
        }
        int m = TToken.convertRowIndexToModel(r);
        String Chiave = String.valueOf(MToken.getValueAt(m, 7));
        if (Scelta == null) DatabaseH2.Pers_TokenPool_Cancella(Chiave);
        else DatabaseH2.Pers_TokenPool_Scrivi(Chiave, Scelta, String.valueOf(MToken.getValueAt(m, 0)));
        Ricarica();
        Schede.setSelectedIndex(2);
    }

    /** Sceglie fra i token dei movimenti (non NFT, non FIAT) uno da segnare come token di pool. */
    private void SegnaAltro() {
        java.util.Map<String, String[]> Candidati = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (String[] v : Principale.MappaCryptoWallet.values()) {
            if (v == null || v.length <= 34) continue;
            for (int g = 0; g < 2; g++) {
                String s = Principale_PoolLiquidita.T(g == 0 ? v[8] : v[11]), tipo = Principale_PoolLiquidita.T(g == 0 ? v[9] : v[12]);
                if (s.isEmpty() || !tipo.equalsIgnoreCase("Crypto")) continue;
                String a = Principale_PoolLiquidita.T(g == 0 ? v[26] : v[28]), n = Principale_PoolLiquidita.T(g == 0 ? v[25] : v[27]);
                String k = TokenPool.Chiave(s, a, "");
                String[] x = Candidati.get(k);
                if (x == null || x[1].isEmpty()) Candidati.put(k, new String[]{s, n, a, Principale_PoolLiquidita.Rete(v)});
            }
        }
        List<String> Chiavi = new ArrayList<>();
        DefaultListModel<String> Lista = new DefaultListModel<>();
        JTextField Cerca = new JTextField(30);
        Runnable Filtra = () -> {
            Lista.clear();
            Chiavi.clear();
            String f = Cerca.getText().trim().toLowerCase(java.util.Locale.ROOT);
            for (java.util.Map.Entry<String, String[]> e : Candidati.entrySet()) {
                String[] x = e.getValue();
                String Testo = x[0] + (x[1].isEmpty() ? "" : " · " + x[1]) + (x[3].isEmpty() ? "" : " · " + x[3]);
                if (!f.isEmpty() && !Testo.toLowerCase(java.util.Locale.ROOT).contains(f)) continue;
                Lista.addElement(Testo);
                Chiavi.add(e.getKey());
            }
        };
        Filtra.run();
        Cerca.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                Filtra.run();
            }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                Filtra.run();
            }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                Filtra.run();
            }
        });
        JList<String> L = new JList<>(Lista);
        L.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JDialog d = new JDialog(SwingUtilities.getWindowAncestor(this), "Segna un altro token", java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        JPanel P = new JPanel(new BorderLayout(0, 8));
        P.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        JPanel N = new JPanel(new BorderLayout(0, 6));
        N.add(GUI_Dashboard.TestoACapo("Scegli il token che è di una pool o di un vault.\nLa sezione lo tratterà come token di pool, qualunque cosa dicano le regole."), BorderLayout.NORTH);
        JPanel C = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        C.add(new JLabel("Cerca:"));
        C.add(Cerca);
        N.add(C, BorderLayout.SOUTH);
        P.add(N, BorderLayout.NORTH);
        JScrollPane S = new JScrollPane(L);
        S.setPreferredSize(new Dimension(560, 360));
        P.add(S, BorderLayout.CENTER);
        JPanel B = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        JButton Ok = new JButton("È una pool");
        Icone.Imposta(Ok, "Conferma");
        JButton Chiudi = new JButton("Chiudi");
        Icone.Imposta(Chiudi, "Annulla");
        B.add(Ok);
        B.add(Chiudi);
        P.add(B, BorderLayout.SOUTH);
        Ok.addActionListener(e -> {
            int i = L.getSelectedIndex();
            if (i < 0) return;
            String k = Chiavi.get(i);
            DatabaseH2.Pers_TokenPool_Scrivi(k, TokenPool.SI, Candidati.get(k)[0]);
            d.dispose();
            Ricarica();
            Schede.setSelectedIndex(2);
        });
        Chiudi.addActionListener(e -> d.dispose());
        d.setContentPane(P);
        Icone.AdattaIconeAlTema(P);
        d.pack();
        d.setLocationRelativeTo(this);
        d.setVisible(true);
    }

    /**
     * Il pannello del dettaglio: segue la larghezza della finestra (va a capo), scorre in altezza solo se serve.
     */
    static final class PaginaDettaglio extends JPanel implements javax.swing.Scrollable {

        PaginaDettaglio() {
            super(new BorderLayout(0, 6));
            setBorder(BorderFactory.createEmptyBorder(4, 8, 6, 8));
            Mostra(null);
        }

        void Mostra(Principale_PoolLiquidita.Dettaglio d) {
            removeAll();
            if (d == null) {
                JLabel l = new JLabel("Seleziona una riga per vederne la spiegazione.");
                l.setFont(l.getFont().deriveFont(java.awt.Font.ITALIC));
                l.setForeground(javax.swing.UIManager.getColor("Label.disabledForeground"));
                add(l, BorderLayout.NORTH);
            } else {
                JLabel t = new JLabel(FunzioniDate.DataItaliana(d.Titolo()));
                t.setFont(t.getFont().deriveFont(java.awt.Font.BOLD, t.getFont().getSize2D() * 1.05f));
                add(t, BorderLayout.NORTH);
                JPanel Colonne = new JPanel(new java.awt.GridLayout(1, 2, 24, 0));
                Colonne.add(Colonna("", d.Sinistra()));
                JPanel Destra = new JPanel(new BorderLayout());
                java.awt.Color Bordo = javax.swing.UIManager.getColor("Component.borderColor");
                Destra.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 1, 0, 0, Bordo == null ? java.awt.Color.LIGHT_GRAY : Bordo),
                        BorderFactory.createEmptyBorder(0, 16, 0, 0)));
                Destra.add(Colonna(d.TitoloDestra(), d.Destra()), BorderLayout.CENTER);
                Colonne.add(Destra);
                add(Colonne, BorderLayout.CENTER);
            }
            revalidate();
            repaint();
        }

        /** Una colonna: titolo facoltativo, poi etichetta grigia, valore in grassetto e nota grigia sotto il valore. */
        private static JEditorPane Colonna(String Titolo, List<Principale_PoolLiquidita.RigaDettaglio> Righe) {
            java.awt.Color g = javax.swing.UIManager.getColor("Label.disabledForeground");
            String Grigio = g == null ? "#6b6b6b" : String.format("#%02x%02x%02x", g.getRed(), g.getGreen(), g.getBlue());
            StringBuilder sb = new StringBuilder("<html><body>");
            if (!Titolo.isBlank()) sb.append("<b>").append(Esc(Titolo)).append("</b>");
            sb.append("<table cellspacing='0' cellpadding='1' width='100%'>");
            for (Principale_PoolLiquidita.RigaDettaglio r : Righe) {
                if (r.Tipo() == Principale_PoolLiquidita.TipoDettaglio.SEZIONE) {
                    sb.append("<tr><td colspan='2' style='padding-top:6px'><b>").append(Esc(r.Valore())).append("</b></td></tr>");
                    continue;
                }
                sb.append("<tr><td width='170' valign='top'><font color='").append(Grigio).append("'>").append(Esc(r.Etichetta()))
                        .append("</font></td><td valign='top'><b>").append(Esc(r.Valore())).append("</b>");
                if (!r.Nota().isBlank()) sb.append("<br><font color='").append(Grigio).append("'>").append(Esc(r.Nota())).append("</font>");
                sb.append("</td></tr>");
            }
            JEditorPane p = new JEditorPane("text/html", sb.append("</table></body></html>").toString());
            p.setEditable(false);
            p.setOpaque(false);
            p.setFocusable(false);
            p.setBorder(BorderFactory.createEmptyBorder());
            p.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
            p.setFont(javax.swing.UIManager.getFont("Label.font"));
            return p;
        }

        private static String Esc(String s) {
            return Principale_FiltriMovimenti.EscapeHtml(s == null ? "" : FunzioniDate.DataItaliana(s)).replace("\n", "<br>");
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(java.awt.Rectangle r, int o, int d) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(java.awt.Rectangle r, int o, int d) {
            return 64;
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
}
