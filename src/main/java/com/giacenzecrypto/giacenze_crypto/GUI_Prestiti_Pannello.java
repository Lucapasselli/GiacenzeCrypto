package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;

/**
 * Scheda «Prestiti» di Analisi Crypto (05/12/2026, decisione D-P6), scritta a mano: prestiti aperti e chiusi con le chiusure che
 * li consumano, tutte le restituzioni e liquidazioni, i problemi. Sotto le tabelle il dettaglio spiega la riga selezionata. La
 * logica e i testi del dettaglio sono in {@link Principale_Prestiti}. Si rilegge ogni volta che diventa visibile. Le correzioni
 * passano dalla finestra della classificazione ({@link GUI_ChiusuraPrestito}).
 */
public class GUI_Prestiti_Pannello extends JPanel {

    private final Runnable AggiornaTutto;
    private final JComboBox<String> Gruppo = new JComboBox<>();
    private final JComboBox<String> Stato = new JComboBox<>(new String[]{"Aperti", "Chiusi", "Tutti"});
    private final JLabel Riepilogo = new JLabel(" ");
    private final JTabbedPane Schede = new JTabbedPane();
    private final DefaultTableModel MPrestiti, MQuote, MChiusure, MProblemi;
    private final JTable TPrestiti, TQuote, TChiusure, TProblemi;
    private final JLabel TitoloQuote = new JLabel(" ");
    /** La spiegazione della riga selezionata, sotto le tabelle: titolo e due colonne (dati a sinistra, calcolo a destra). */
    private final PaginaDettaglio Dettaglio = new PaginaDettaglio();
    private Principale_Prestiti.Quadro Quadro;
    private boolean InRiempimento;
    private boolean DivisoreImpostato;

    private static final String TUTTI = "Tutti i gruppi";
    private static final String GRUPPO = "Gruppo wallet del prestito: lo chiudono solo restituzioni e liquidazioni dello stesso gruppo";

    /** @param AggiornaTutto ricalcolo e ricarica della finestra principale, dopo una correzione */
    public GUI_Prestiti_Pannello(Runnable AggiornaTutto) {
        this.AggiornaTutto = AggiornaTutto;
        setLayout(new BorderLayout(0, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        javax.swing.JTextArea Testo = GUI_Dashboard.TestoACapo("I prestiti in cripto ricavati dai movimenti: i fondi ricevuti (Prestito – ricezione "
                + "fondi o il giro di AAVE versione 3), le restituzioni e le liquidazioni che li chiudono."
                + "\nUna chiusura vale quanto valevano i fondi del prestito per il capitale che chiude, e il valore di mercato per interessi e per "
                + "la parte oltre il capitale."
                + "\nIl costo di carico lo decide il LiFo: scarica i lotti più recenti della moneta, non per forza quelli del prestito che la riga chiude."
                + "\nLa plusvalenza è la differenza fra corrispettivo e costo di carico."
                + "\nSelezionando una riga, sotto le tabelle compare la sua spiegazione."
                + "\nLe correzioni si fanno con Correggi la chiusura, sulle righe classificate a mano.");
        JPanel Filtri = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        Filtri.add(new JLabel("Gruppo wallet:"));
        Filtri.add(Gruppo);
        Filtri.add(new JLabel("Prestiti:"));
        Filtri.add(Stato);
        JButton Aggiorna = new JButton("Aggiorna");
        Icone.Imposta(Aggiorna, "Aggiorna");
        Aggiorna.setToolTipText("Rilegge prestiti e chiusure dai movimenti");
        Filtri.add(Aggiorna);
        JButton Correggi = new JButton("Correggi la chiusura");
        Icone.Imposta(Correggi, "Modifica");
        Correggi.setToolTipText("Riapre la finestra di chiusura della restituzione o liquidazione selezionata");
        Filtri.add(Correggi);
        JButton Guida = new JButton("Guida");
        Icone.Imposta(Guida, "Libro");
        Guida.setToolTipText("Apre il manuale dei prestiti alla sezione Prestiti");
        Filtri.add(Guida);
        JPanel Nord = new JPanel(new BorderLayout(0, 6));
        Nord.add(Testo, BorderLayout.NORTH);
        Nord.add(Filtri, BorderLayout.CENTER);
        Nord.add(Riepilogo, BorderLayout.SOUTH);
        add(Nord, BorderLayout.NORTH);

        MPrestiti = Modello("Data", "Gruppo wallet", "Piattaforma", "Moneta", "Fondi ricevuti", "Valore al prestito €", "Capitale aperto", "Chiusure",
                "Origine", "ID");
        TPrestiti = Tabella(MPrestiti, 9);
        Tabelle.TooltipHeaderColonne(TPrestiti, "Data e ora in cui sono arrivati i fondi del prestito", GRUPPO,
                "Exchange o wallet che ha ricevuto i fondi", "Moneta ricevuta in prestito", "Quantità ricevuta in prestito",
                "Valore di mercato dei fondi quando sono arrivati: è quanto vale il capitale quando si restituisce",
                "Capitale non ancora restituito né liquidato, nella moneta del prestito",
                "Quante restituzioni, liquidazioni o rinnovi consumano il prestito",
                "Come è nato il prestito: a mano, dal giro automatico di AAVE o da un rinnovo", null);
        MQuote = Modello("Data", "Tipo", "Esce", "Capitale chiuso", "Valore al prestito €", "Corrispettivo della chiusura €", "ID");
        TQuote = Tabella(MQuote, 6);
        Tabelle.TooltipHeaderColonne(TQuote, "Data e ora della chiusura", "Restituzione, liquidazione o rinnovo",
                "Quantità e moneta uscite con il movimento", "Capitale di questo prestito chiuso dal movimento",
                "Valore di quel capitale quando sono arrivati i fondi",
                "Corrispettivo di tutto il movimento, compresi altri prestiti e interessi", null);
        MChiusure = Modello("Data", "Gruppo wallet", "Tipo", "Esce", "Moneta del prestito", "Debito estinto", "Capitale chiuso",
                "Interessi e oltre il capitale", "Valore al prestito €", "Corrispettivo €", "Costo di carico €", "Plusvalenza €", "Valore di mercato €",
                "Note", "ID");
        TChiusure = Tabella(MChiusure, 14);
        Tabelle.TooltipHeaderColonne(TChiusure, "Data e ora del movimento", GRUPPO, "Restituzione, liquidazione o rinnovo",
                "Quantità e moneta uscite con il movimento", "Moneta dei prestiti che il movimento chiude",
                "Capitale più interessi estinti, nella moneta del prestito", "Capitale dei prestiti chiuso, nella moneta del prestito",
                "Interessi e quantità oltre il capitale dei prestiti aperti: valgono il valore di mercato",
                "Valore del capitale chiuso quando sono arrivati i fondi",
                "Corrispettivo usato dal calcolo delle plusvalenze: valore al prestito più la parte al mercato",
                "Costo dei lotti che il LiFo ha scaricato con il movimento, non per forza quelli del prestito chiuso",
                "Corrispettivo meno costo di carico: nasce dalla differenza fra il valore del prestito e il costo dei lotti scaricati",
                "Valore di mercato del movimento", "Prestiti scelti, interessi prima, interessi rimasti aperti, avvisi", null);
        MProblemi = Modello("Data", "Gruppo wallet", "Tipo", "Gravità", "Problema", "ID");
        TProblemi = Tabella(MProblemi, 5);
        Tabelle.TooltipHeaderColonne(TProblemi, "Data e ora del movimento", GRUPPO, "Restituzione o liquidazione",
                "Da correggere: la riga non è calcolata come indicato o non trova il prestito. Avviso: calcolata come scelta, da controllare",
                "Cosa non torna", null);
        //Larghezze di partenza (colonne di vista, l'ID è tolto): le intestazioni lunghe restano intere, le note si stringono
        int[] Larghezze = {125, 90, 90, 110, 80, 105, 110, 150, 130, 115, 125, 105, 120, 110};
        for (int i = 0; i < Larghezze.length; i++) TChiusure.getColumnModel().getColumn(i).setPreferredWidth(Larghezze[i]);
        TProblemi.getColumnModel().getColumn(4).setPreferredWidth(600);

        JPanel PannelloQuote = new JPanel(new BorderLayout(0, 4));
        PannelloQuote.add(TitoloQuote, BorderLayout.NORTH);
        PannelloQuote.add(new JScrollPane(TQuote), BorderLayout.CENTER);
        JScrollPane SP = new JScrollPane(TPrestiti);
        SP.setPreferredSize(new Dimension(100, 180));
        JSplitPane Divisione = new JSplitPane(JSplitPane.VERTICAL_SPLIT, SP, PannelloQuote);
        Divisione.setResizeWeight(0.6);
        Schede.addTab("Prestiti", Divisione);
        Schede.addTab("Restituzioni e liquidazioni", new JScrollPane(TChiusure));
        Schede.addTab("Problemi", new JScrollPane(TProblemi));

        //Il dettaglio: due colonne che vanno a capo alla larghezza del pannello, lo scorrimento solo se non bastano
        JScrollPane SD = new JScrollPane(Dettaglio);
        SD.getVerticalScrollBar().setUnitIncrement(16);
        SD.setBorder(BorderFactory.createTitledBorder("Dettaglio della riga selezionata"));
        SD.setPreferredSize(new Dimension(100, 330));
        JSplitPane DivisioneDettaglio = new JSplitPane(JSplitPane.VERTICAL_SPLIT, Schede, SD);
        DivisioneDettaglio.setResizeWeight(0.5);
        add(DivisioneDettaglio, BorderLayout.CENTER);

        Aggiorna.addActionListener(e -> Ricarica());
        Gruppo.addActionListener(e -> {
            if (!InRiempimento) Riempi();
        });
        Stato.addActionListener(e -> {
            if (!InRiempimento) Riempi();
        });
        TPrestiti.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !InRiempimento) {
                RiempiQuote();
                MostraDettaglio(TPrestiti);
            }
        });
        TQuote.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !InRiempimento && TQuote.getSelectedRow() >= 0) MostraDettaglio(TQuote);
        });
        TChiusure.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !InRiempimento) MostraDettaglio(TChiusure);
        });
        TProblemi.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !InRiempimento) MostraDettaglio(TProblemi);
        });
        Schede.addChangeListener(e -> MostraDettaglio(TabellaVisibile()));
        Correggi.addActionListener(e -> Correggi());
        Guida.addActionListener(e -> DocumentiAiuto.Apri(DocumentiAiuto.PRESTITI, "sezione-prestiti"));
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) {
                Ricarica();
                //Alla prima apertura il dettaglio prende più spazio delle tabelle: con i lotti del LiFo la riga Plusvalenza deve vedersi senza scorrere
                if (!DivisoreImpostato) {
                    DivisoreImpostato = true;
                    SwingUtilities.invokeLater(() -> DivisioneDettaglio.setDividerLocation(0.4));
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

    /** Tabella di sola lettura con l'ID nascosto nella colonna indicata del modello e il menu dei movimenti. */
    private JTable Tabella(DefaultTableModel M, int ColonnaId) {
        JTable t = new JTable(M);
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        t.setAutoCreateRowSorter(true);
        Tabelle.Tabelle_InizializzaHeader(t);
        Tabelle.ColoraTabellaSemplice(t);
        t.removeColumn(t.getColumnModel().getColumn(ColonnaId));
        t.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseReleased(java.awt.event.MouseEvent evt) {
                Principale.ApriMenuMovimenti(t, evt, ColonnaId, Funzioni.ProfiloMenuMovimenti.COMPLETO, GUI_Prestiti_Pannello.this::Ricarica);
            }
        });
        return t;
    }

    /** Ricalcola il quadro dalle righe di adesso e riempie le tabelle. */
    public final void Ricarica() {
        Quadro = Principale_Prestiti.Calcola();
        InRiempimento = true;
        Object Scelto = Gruppo.getSelectedItem();
        Gruppo.removeAllItems();
        Gruppo.addItem(TUTTI);
        Set<String> G = new LinkedHashSet<>();
        for (Principale_Prestiti.RigaPrestito p : Quadro.Prestiti()) G.add(p.Gruppo());
        for (Principale_Prestiti.RigaChiusura c : Quadro.Chiusure()) G.add(c.Gruppo());
        new java.util.TreeSet<>(G).forEach(Gruppo::addItem);
        Gruppo.setSelectedItem(Scelto != null && G.contains(Scelto.toString()) ? Scelto : TUTTI);
        InRiempimento = false;
        Riempi();
    }

    /** Mostra la scheda dei problemi (la voce degli Errori porta qui). */
    public void MostraProblemi() {
        Ricarica();
        Schede.setSelectedIndex(2);
    }

    private boolean DelGruppo(String g) {
        Object s = Gruppo.getSelectedItem();
        return s == null || TUTTI.equals(s) || s.toString().equals(g);
    }

    private void Riempi() {
        if (Quadro == null) return;
        InRiempimento = true;
        String St = String.valueOf(Stato.getSelectedItem());
        MPrestiti.setRowCount(0);
        for (Principale_Prestiti.RigaPrestito p : Quadro.Prestiti()) {
            if (!DelGruppo(p.Gruppo()) || ("Aperti".equals(St) && !p.Aperto()) || ("Chiusi".equals(St) && p.Aperto())) continue;
            MPrestiti.addRow(new Object[]{p.Data(), p.Gruppo(), p.Piattaforma(), p.Moneta(), Q(p.Qta()), E(p.Valore()), Q(p.Residuo()),
                p.Chiusure(), p.Origine(), p.Id()});
        }
        MChiusure.setRowCount(0);
        for (Principale_Prestiti.RigaChiusura c : Quadro.Chiusure()) {
            if (!DelGruppo(c.Gruppo())) continue;
            MChiusure.addRow(new Object[]{c.Data(), c.Gruppo(), c.Tipo(), c.Esce(), c.Moneta(), Q(c.Debito()), Q(c.Capitale()), Q(c.AlMercato()),
                E(c.ValorePrestiti()), E(c.Corrispettivo()), c.CostoCarico() == null ? "" : E(c.CostoCarico()),
                c.Plusvalenza() == null ? "" : E(c.Plusvalenza()), E(c.Mercato()), c.Note(), c.Id()});
        }
        MProblemi.setRowCount(0);
        int Errori = 0;
        for (Principale_Prestiti.RigaProblema x : Quadro.Problemi()) {
            if (!DelGruppo(x.Gruppo())) continue;
            if (!x.Avviso()) Errori++;
            MProblemi.addRow(new Object[]{x.Data(), x.Gruppo(), x.Tipo(), x.Avviso() ? "Avviso" : "Da correggere", x.Testo(), x.Id()});
        }
        Schede.setTitleAt(2, "Problemi (" + MProblemi.getRowCount() + ")");
        StringBuilder sb = new StringBuilder("<html>Capitale aperto: ");
        boolean Primo = true;
        for (Map.Entry<String, BigDecimal> x : Quadro.CapitaleAperto().entrySet()) {
            if (!DelGruppo(x.getKey().substring(0, x.getKey().indexOf(" · ")))) continue;
            sb.append(Primo ? "" : ", ").append("<b>").append(Q(x.getValue())).append(' ')
                    .append(Principale_FiltriMovimenti.EscapeHtml(x.getKey().substring(x.getKey().indexOf(" · ") + 3))).append("</b>");
            Primo = false;
        }
        if (Primo) sb.append("nessuno");
        if (!Quadro.InteressiAperti().isEmpty()) {
            sb.append(" · Interessi aperti: ");
            Primo = true;
            for (Map.Entry<String, BigDecimal> x : Quadro.InteressiAperti().entrySet()) {
                sb.append(Primo ? "" : ", ").append(Q(x.getValue())).append(' ').append(Principale_FiltriMovimenti.EscapeHtml(x.getKey()));
                Primo = false;
            }
        }
        if (Errori > 0) sb.append(" · <font color='#c0392b'>").append(Errori).append(Errori == 1 ? " problema" : " problemi").append(" da correggere</font>");
        Riepilogo.setText(sb.append("</html>").toString());
        InRiempimento = false;
        RiempiQuote();
        MostraDettaglio(TabellaVisibile());
    }

    /** Le chiusure che consumano il prestito selezionato. */
    private void RiempiQuote() {
        MQuote.setRowCount(0);
        int r = TPrestiti.getSelectedRow();
        if (r < 0 || Quadro == null) {
            TitoloQuote.setText("Seleziona un prestito per vedere le chiusure che lo consumano");
            return;
        }
        String Id = String.valueOf(MPrestiti.getValueAt(TPrestiti.convertRowIndexToModel(r), 9));
        for (Principale_Prestiti.RigaChiusura c : Quadro.Chiusure()) {
            for (Prestiti.Quota q : c.Quote()) {
                if (!q.IdPrestito().equals(Id)) continue;
                MQuote.addRow(new Object[]{c.Data(), c.Tipo(), c.Esce(), Q(q.Qta()), E(q.Valore()), E(c.Corrispettivo()), c.Id()});
            }
        }
        TitoloQuote.setText("Chiusure del prestito del " + FunzioniDate.DataItaliana(String.valueOf(MPrestiti.getValueAt(TPrestiti.convertRowIndexToModel(r), 0))) + ": " + MQuote.getRowCount());
    }

    /** La tabella principale della scheda visibile. */
    private JTable TabellaVisibile() {
        return Schede.getSelectedIndex() == 1 ? TChiusure : Schede.getSelectedIndex() == 2 ? TProblemi : TPrestiti;
    }

    /** L'ID della riga selezionata nella tabella, {@code null} senza selezione (l'ID è l'ultima colonna del modello). */
    private static String IdDi(JTable t) {
        int r = t.getSelectedRow();
        if (r < 0) return null;
        DefaultTableModel M = (DefaultTableModel) t.getModel();
        return String.valueOf(M.getValueAt(t.convertRowIndexToModel(r), M.getColumnCount() - 1));
    }

    /** Scrive nel dettaglio la spiegazione della riga selezionata nella tabella. */
    private void MostraDettaglio(JTable t) {
        String Id = Quadro == null ? null : IdDi(t);
        Principale_Prestiti.Dettaglio D = null;
        if (Id != null && t == TPrestiti) {
            for (Principale_Prestiti.RigaPrestito p : Quadro.Prestiti()) if (p.Id().equals(Id)) D = Principale_Prestiti.DettaglioPrestito(Quadro, p);
        } else if (Id != null && (t == TChiusure || t == TQuote)) {
            for (Principale_Prestiti.RigaChiusura c : Quadro.Chiusure())
                if (c.Id().equals(Id)) D = Principale_Prestiti.DettaglioChiusura(Quadro, c, Principale.MappaCryptoWallet.get(Id));
        } else if (Id != null && t == TProblemi) {
            int r = TProblemi.convertRowIndexToModel(TProblemi.getSelectedRow());
            String Testo = String.valueOf(MProblemi.getValueAt(r, 4));
            for (Principale_Prestiti.RigaProblema x : Quadro.Problemi())
                if (x.Id().equals(Id) && x.Testo().equals(Testo)) D = Principale_Prestiti.DettaglioProblema(Quadro, x, Principale.MappaCryptoWallet.get(Id));
        }
        Dettaglio.Mostra(D);
    }

    /**
     * Il pannello del dettaglio: segue la larghezza della finestra (va a capo), scorre in altezza solo se serve. Lo usa anche la
     * sezione delle pool di liquidità ({@link GUI_PoolLiquidita_Pannello}).
     */
    static final class PaginaDettaglio extends JPanel implements javax.swing.Scrollable {

        PaginaDettaglio() {
            super(new BorderLayout(0, 6));
            setBorder(BorderFactory.createEmptyBorder(4, 8, 6, 8));
            Mostra(null);
        }

        void Mostra(Principale_Prestiti.Dettaglio d) {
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
        private static JEditorPane Colonna(String Titolo, List<Principale_Prestiti.RigaDettaglio> Righe) {
            java.awt.Color g = javax.swing.UIManager.getColor("Label.disabledForeground");
            String Grigio = g == null ? "#6b6b6b" : String.format("#%02x%02x%02x", g.getRed(), g.getGreen(), g.getBlue());
            StringBuilder sb = new StringBuilder("<html><body>");
            if (!Titolo.isBlank()) sb.append("<b>").append(Esc(Titolo)).append("</b>");
            sb.append("<table cellspacing='0' cellpadding='1' width='100%'>");
            for (Principale_Prestiti.RigaDettaglio r : Righe) {
                if (r.Tipo() == Principale_Prestiti.TipoDettaglio.SEZIONE) {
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

    /** L'ID della riga selezionata nella scheda visibile (chiusure, problemi, o chiusure del prestito). */
    private String IdSelezionato() {
        return IdDi(Schede.getSelectedIndex() == 1 ? TChiusure : Schede.getSelectedIndex() == 2 ? TProblemi : TQuote);
    }

    private void Correggi() {
        String Id = IdSelezionato();
        String[] v = Id == null ? null : Principale.MappaCryptoWallet.get(Id);
        if (v == null) {
            Messaggi.InfoMessage("Correggi la chiusura", "Seleziona una restituzione o una liquidazione.<br>"
                    + "Si trovano nella scheda <i>Restituzioni e liquidazioni</i>, in <i>Problemi</i> o fra le chiusure di un prestito.",
                    SwingUtilities.getWindowAncestor(this));
            return;
        }
        if (!GUI_ChiusuraPrestito.DaChiedere(v)) {
            Messaggi.InfoMessage("Correggi la chiusura", "Questa chiusura è classificata dal giro automatico di AAVE.<br>"
                    + "Si corregge annullando la classificazione della transazione e classificandola a mano.", SwingUtilities.getWindowAncestor(this));
            return;
        }
        if (GUI_ClassificazioneMovimento.ChiediChiusure(List.of(Id), SwingUtilities.getWindowAncestor(this))) {
            AggiornaTutto.run();
            Principale.TabellaCryptodaAggiornare = false;
            Ricarica();
        }
    }

    private static String Q(BigDecimal b) {
        return b == null ? "" : b.stripTrailingZeros().toPlainString();
    }

    private static String E(BigDecimal b) {
        return b == null ? "" : b.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
