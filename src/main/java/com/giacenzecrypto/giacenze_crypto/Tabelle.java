/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.giacenzecrypto.giacenze_crypto;

import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Image;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.RowFilter;
import javax.swing.RowSorter;
import javax.swing.SortOrder;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.TransferHandler;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumnModel;
import javax.swing.table.TableModel;
import javax.swing.table.TableRowSorter;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;

/**
 *
 * @author luca.passelli
 */
public class Tabelle {

    /**
     * Cella di tabella che passa al font con ripiego sui font di sistema quando il testo ha caratteri che il font
     * dell'interfaccia non disegna ({@link FontApplicazione#PerTesto}). Si aggancia a {@code setValue}, che
     * {@link DefaultTableCellRenderer} chiama dopo aver impostato il font della tabella: un {@code deriveFont} fatto dopo
     * dal renderer (il grassetto) conserva il ripiego. Resta un {@link DefaultTableCellRenderer}, per chi lo converte.
     *
     * <p>Nello stesso punto le date si disegnano in formato italiano, anche in mezzo a un testo ({@link FunzioniDate#DataItaliana}). Il
     * model resta ISO: ordinamento, filtri e chi rilegge le celle lavorano su quello.
     *
     * <p>Anche un NFT si scrive qui con il nome della sua collezione ({@link NomiNFT}): su due righe se la riga della tabella è alta
     * abbastanza ({@link #AdattaRigheNft}), altrimenti su una sola, accorciando il nome e mai il numero.
     */
    public static class CellaConRipiegoFont extends DefaultTableCellRenderer {
        private transient NomiNFT.Nft nft;
        /** La quantità scritta davanti all'NFT nella stessa cella, con il suo spazio. */
        private String quantita = "";
        private boolean scelta;
        /** Questa colonna ha solo nomi di monete ({@link #RigheNft}). */
        private boolean soloMonete;
        private int perDueRighe;
        private JLabel sopra, sotto;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
            scelta = isSelected;
            soloMonete = table != null && table.getClientProperty(PROP_COLONNA_NFT) instanceof Integer m && column >= 0 && table.convertColumnIndexToModel(column) == m;
            Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            if (nft != null) perDueRighe = SchedaUI.CellaQuantita.AltezzaTesti(table);
            return c;
        }

        /** Di un NFT la cella mostra un nome accorciato: se nessuno ha messo un altro suggerimento, per intero sta qui. */
        @Override
        public String getToolTipText(java.awt.event.MouseEvent e) {
            String t = super.getToolTipText(e);
            return t == null && nft != null ? SchedaUI.Suggerimento(quantita + nft.Intero()) : t;
        }

        @Override
        protected void setValue(Object value) {
            NomiNFT.Cella c = !(value instanceof String s) ? null : soloMonete ? NomiNFT.InMoneta(s) : NomiNFT.InCella(s);
            nft = c == null ? null : c.nft();
            quantita = c == null ? "" : c.quantita();
            //Il nome della collezione lo sceglie chi ha creato il contratto: mai interpretarlo come HTML
            putClientProperty("html.disable", nft == null ? null : Boolean.TRUE);
            super.setValue(value instanceof String s ? TestoCella(c, s) : value);
            java.awt.Font f = getFont();
            java.awt.Font r = FontApplicazione.PerTesto(f, getText());
            if (r != f) setFont(r);
        }

        /**
         * Le emoji (e i pittogrammi) che Noto Sans non ha le disegna Noto Emoji, incluso nel jar: il ripiego di sistema su
         * Linux le dichiara disegnabili ma non le disegna (Noto Color Emoji è a colori, Java non lo legge). Un solo font per
         * etichetta non basta con un testo come {@code $Gold🍆}, quindi la cella con emoji si disegna a tratti, ciascuno col
         * suo font ({@link FontApplicazione#PerTestoConEmoji}). Sta qui e non in {@code setValue} perché le sottoclassi
         * cambiano il testo dopo: conta quello che c'è al momento di disegnare. Le altre celle non cambiano di un pixel.
         */
        @Override
        protected void paintComponent(java.awt.Graphics g) {
            String testo = getText();
            //Chi sta sopra questo renderer può avere messo qualcosa davanti («NFT») o cambiato tutto il testo
            if (nft != null && getIcon() == null && testo != null && testo.endsWith(nft.InRiga())) {
                DisegnaNft(g, testo.substring(0, testo.length() - nft.InRiga().length()));
                return;
            }
            java.text.AttributedString tratti = getIcon() == null && testo != null && !testo.startsWith("<html")
                    ? FontApplicazione.PerTestoConEmoji(getFont(), testo) : null;
            if (tratti == null) {
                super.paintComponent(g);
                return;
            }
            java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
            try {
                if (isOpaque()) {
                    g2.setColor(getBackground());
                    g2.fillRect(0, 0, getWidth(), getHeight());
                }
                java.awt.Insets in = getInsets();
                int spazio = getWidth() - in.left - in.right;
                float larghezza = FontApplicazione.Larghezza(tratti);
                //Troppo lungo: si accorcia come fa Swing, coi puntini
                for (int n = testo.length(); larghezza > spazio && n > 1; ) {
                    n = testo.offsetByCodePoints(n, -1);
                    String t = testo.substring(0, n) + "...";
                    tratti = FontApplicazione.PerTestoConEmoji(getFont(), t);
                    if (tratti == null) {
                        tratti = new java.text.AttributedString(t);
                        tratti.addAttribute(java.awt.font.TextAttribute.FONT, getFont());
                    }
                    larghezza = FontApplicazione.Larghezza(tratti);
                }
                int allineamento = getHorizontalAlignment();
                float x = in.left;
                if (allineamento == RIGHT || allineamento == TRAILING) x = in.left + spazio - larghezza;
                else if (allineamento == CENTER) x = in.left + (spazio - larghezza) / 2;
                java.awt.FontMetrics fm = getFontMetrics(getFont());
                float y = in.top + (getHeight() - in.top - in.bottom - fm.getHeight()) / 2f + fm.getAscent();
                g2.setColor(getForeground());
                FontApplicazione.Disegna(g2, tratti, x, y);
            } finally {
                g2.dispose();
            }
        }

        private void DisegnaNft(java.awt.Graphics g, String davanti) {
            if (isOpaque()) {
                g.setColor(getBackground());
                g.fillRect(0, 0, getWidth(), getHeight());
            }
            if (sopra == null) {
                sopra = SchedaUI.Testuale(new JLabel());
                sotto = SchedaUI.Testuale(new JLabel());
            }
            java.awt.Insets in = getInsets();
            int spazio = getWidth() - in.left - in.right;
            boolean due = getHeight() >= perDueRighe;
            java.awt.Font piccolo = SchedaUI.CellaQuantita.Piccolo(getFont());
            //La quantità sta davanti al nome: nella seconda riga, quando manca il posto, quello che viene prima del numero si toglie
            String quante = davanti.endsWith(quantita) ? quantita : "";
            Scrivi(sopra, due ? quante + nft.Sopra() : nft.CheCiSta(davanti, getFontMetrics(getFont()), spazio), getFont(), getForeground());
            int alta = sopra.getPreferredSize().height;
            if (!due) {
                Disegna(g, sopra, in.left, (getHeight() - alta) / 2, spazio, alta);
                return;
            }
            Scrivi(sotto, nft.Sotto(davanti.substring(0, davanti.length() - quante.length()), getFontMetrics(piccolo), spazio), piccolo, scelta ? getForeground() : Secondario());
            int bassa = sotto.getPreferredSize().height, y = (getHeight() - alta - SchedaUI.CellaQuantita.FRA - bassa) / 2;
            Disegna(g, sopra, in.left, y, spazio, alta);
            Disegna(g, sotto, in.left, y + alta + SchedaUI.CellaQuantita.FRA, spazio, bassa);
        }

        private void Scrivi(JLabel l, String testo, java.awt.Font f, Color colore) {
            l.setText(testo);
            l.setFont(FontApplicazione.PerTesto(f, testo));
            l.setForeground(colore);
            l.setHorizontalAlignment(getHorizontalAlignment());
        }

        private static void Disegna(java.awt.Graphics g, JLabel l, int x, int y, int larga, int alta) {
            if (larga <= 0) return;
            java.awt.Graphics h = g.create(x, y, larga, alta);
            l.setSize(larga, alta);
            l.paint(h);
            h.dispose();
        }

        /** Il grigio dei testi secondari, o il colore della cella se su questo sfondo non si leggerebbe. */
        private Color Secondario() {
            Color c = MascheraUI.ColoreSecondario();
            return Math.abs(Chiarezza(c) - Chiarezza(getBackground())) < 70 ? getForeground() : c;
        }

        private static int Chiarezza(Color c) {
            return (c.getRed() * 299 + c.getGreen() * 587 + c.getBlue() * 114) / 1000;
        }
    }

    // ------------------------------------------------------------------------------------------------ le righe con un NFT

    private static final String PROP_COLONNA_NFT = "ColonnaNft", PROP_ORDINE_NFT = "OrdineNft", PROP_ALTEZZE_IN_CODA = "AltezzeNftInCoda";

    /** Il testo di una cella come si legge, anche fra le voci del filtro. @param nft quello scritto nella cella, {@code null} se non c'è */
    static String TestoCella(NomiNFT.Cella nft, String testo) {
        return nft != null ? nft.InRiga() : FunzioniDate.DataItaliana(testo);
    }

    /** Dice in quale colonna del <b>model</b> sta la moneta, perché {@link #AdattaRigheNft} dia due righe di testo a quelle con un NFT. */
    static void RigheNft(JTable table, int modelCol) {
        table.putClientProperty(PROP_COLONNA_NFT, modelCol);
    }

    /**
     * Da chiamare dopo aver riempito la tabella. Da lì in poi le altezze seguono da sole filtri e ordinamento, e la colonna si ordina con il nome che si legge.
     * Vale anche quando la tabella ha cambiato {@link RowSorter}.
     */
    static void AdattaRigheNft(JTable table) {
        if (!(table.getClientProperty(PROP_COLONNA_NFT) instanceof Integer m)) return;
        if (table.getRowSorter() instanceof TableRowSorter<?> s && table.getClientProperty(PROP_ORDINE_NFT) != s) {
            table.putClientProperty(PROP_ORDINE_NFT, s);
            s.setComparator(m, NomiNFT.ORDINE);
            s.addRowSorterListener(e -> {
                if (e.getType() == javax.swing.event.RowSorterEvent.Type.SORTED && table.getRowSorter() == s) AltezzeNftInCoda(table, m);
            });
        }
        AltezzeNft(table, m);
    }

    /**
     * La tabella riceve l'evento dopo di noi: le sue righe si guardano quando ha finito. Con un filtro o un ordine attivo l'evento arriva per ogni riga aggiunta, e la
     * passata guarda tutte le righe: se ne tiene in coda una sola, o riempire la tabella costa il quadrato delle righe.
     */
    private static void AltezzeNftInCoda(JTable table, int modelCol) {
        if (table.getClientProperty(PROP_ALTEZZE_IN_CODA) != null) return;
        table.putClientProperty(PROP_ALTEZZE_IN_CODA, Boolean.TRUE);
        SwingUtilities.invokeLater(() -> {
            table.putClientProperty(PROP_ALTEZZE_IN_CODA, null);
            AltezzeNft(table, modelCol);
        });
    }

    private static void AltezzeNft(JTable table, int modelCol) {
        int bassa = table.getRowHeight(), alta = Math.max(bassa, SchedaUI.CellaQuantita.Altezza(table));
        for (int r = 0; r < table.getRowCount(); r++) {
            int h = table.getModel().getValueAt(table.convertRowIndexToModel(r), modelCol) instanceof String s && NomiNFT.Di(s) != null ? alta : bassa;
            if (table.getRowHeight(r) != h) table.setRowHeight(r, h);
        }
    }

    /** Da chiamare prima di svuotare la tabella: con altezze diverse Swing le sposta tutte a ogni riga aggiunta. */
    static void TogliRigheNft(JTable table) {
        if (table.getClientProperty(PROP_COLONNA_NFT) != null) table.setRowHeight(table.getRowHeight());
    }

    //static Color verdeScuro=new Color (23, 114, 69);
    //static Color verdeScuro=new Color (43, 130, 81);
    static Color verdeScuro=new Color (145, 255, 143);
    static Color verde=new Color (145, 255, 143);
    static Color rosso=new Color(255, 80, 80);
    static Color rossoChiaro=new Color(255, 130, 130);
    //Rosso del pulsante "Elimina" dei dialog (AppDialog: UiTheme.error, #D33A2C, identico in tema
    //chiaro e scuro). Usato come sfondo del bottone "Elimina Movimento", con testo bianco: sul
    //rosso pieno il testo scuro non è leggibile.
    static Color rossoElimina=new Color(211, 58, 44);
    //Colore di selezione delle righe: lo stesso blu dei pulsanti primari dei dialog (AppDialog:
    //accent #3478F6 nel tema chiaro, #4A90E2 nello scuro). Due sfumature vicine per riga pari/dispari,
    //così la selezione multipla non risulta piatta ma alternata come le righe normali. Testo bianco.
    static Color selezione        = new Color(52, 120, 246);   // #3478F6  chiaro, riga pari (accent dei dialog)
    static Color selezioneAlt     = new Color(78, 138, 247);   // #4E8AF7  chiaro, riga dispari
    static Color selezioneScura   = new Color(74, 144, 226);   // #4A90E2  scuro, riga pari (accent dei dialog)
    static Color selezioneScuraAlt= new Color(92, 156, 232);   // #5C9CE8  scuro, riga dispari
    //Evidenziatore "filtri attivi" sulla tabella movimenti: ambra scuro, leggibile con testo bianco
    //sia in tema chiaro sia in tema scuro (riempie lo sfondo di label/pulsante, non e' un foreground).
    static Color ambra=new Color(198, 128, 0);
    static Color bianco=new Color(255, 255, 255);
    static Color grigioChiaro=new Color(245, 245, 245);
    //Righe pari/dispari del tema scuro. Erano 70,70,70 e grigioScuro (64,64,64): 6 livelli
    //di differenza, cioè nessun motivo visibile, e su uno sfondo tabella #202020 stonavano.
    static Color grigio=new Color(0x2A2A2A);
    static Color grigioScuro=new Color(0x202020);
    static String Rosso="red";
    static String Verde="green";
    static Color gialloChiaro = new Color(255, 250, 180);
  //  static final Color bluRigaSelezionata = new Color(30, 60, 120);
  //  static final Color bluCellaSelezionata = new Color(70, 120, 200);

    //Questo serve per la funzione get SommeColonne e per fare in modo che il risultato dato sia l'ultimo eseguito
    private static final Map<JTable, AtomicInteger> versioniSomma = new ConcurrentHashMap<>();
    
    public static final Map<JTable, Map<Integer, RowFilter<DefaultTableModel, Integer>>> tableFilters = new HashMap<>();

    /**
     * Chi vuole sapere quando i filtri per colonna di una tabella cambiano <b>da dentro {@code Tabelle}</b>
     * (il popup dell'header, {@link #Tabelle_ImpostaFiltroColonna}, {@link #Tabelle_RimuoviFiltroColonna})
     * registra qui un {@link Runnable}. Serve alla scheda "Filtri" dei movimenti e al contatore sopra la
     * tabella, che altrimenti non saprebbero nulla di un filtro scelto dal popup.
     */
    public static final Map<JTable, Runnable> tableFiltersListener = new HashMap<>();
    public static Map<JTable, Map<Integer, String>> SommaColonne = new HashMap<>();
    private static final Set<JTable> tabelleConFiltroColonne = new HashSet<>();

    /**
     * Dimentica una tabella che non serve più (quella di un dialogo chiuso): filtri, somme, contatore delle somme e listener
     * stanno in mappe statiche con riferimenti forti, e senza questo ogni dialogo aperto e chiuso resterebbe in memoria con
     * tutte le sue righe. Da chiamare sull'EDT alla chiusura della finestra.
     */
    public static void Tabelle_Rilascia(JTable table) {
        tableFilters.remove(table);
        tableFiltersListener.remove(table);
        SommaColonne.remove(table);
        versioniSomma.remove(table);
        tabelleConFiltroColonne.remove(table);
    }


    
    
    /** Proprieta' client di una tabella di candidati: insieme degli ID (colonna 0 del modello) il cui valore (colonna 7) va evidenziato in verde. */
    public static final String PROP_VALORI_VICINI = "ValoriVicini";

    /** Proprieta' client di una tabella di candidati: insieme degli ID (colonna 0 del modello) dei candidati piu' probabili, di cui si colora tutta la riga. */
    public static final String PROP_CANDIDATI_PROBABILI = "CandidatiProbabili";

    private static boolean CandidatoProbabile(JTable table, int modelRow) {
        Object p = table.getClientProperty(PROP_CANDIDATI_PROBABILI);
        if (!(p instanceof Set<?> ids)) return false;
        Object id = table.getModel().getValueAt(modelRow, 0);
        return id != null && ids.contains(id.toString());
    }

    private static boolean ValoreVicino(JTable table, int modelRow) {
        Object p = table.getClientProperty(PROP_VALORI_VICINI);
        if (!(p instanceof Set<?> ids)) return false;
        Object id = table.getModel().getValueAt(modelRow, 0);
        return id != null && ids.contains(id.toString());
    }

    /**
     * Applica alla tabella dei movimenti crypto un renderer che alterna lo sfondo delle righe (in base al
     * tema chiaro/scuro), colora in verde/rosso i depositi/prelievi e i valori positivi/negativi in colonna 11,
     * e mostra un'icona di allerta (con tooltip implicito) sulle righe con deposito/prelievo non classificato,
     * LIFO mancante o transazione senza prezzo — escludendo sempre le monete marcate come scam.
     * @param table la tabella dei movimenti crypto a cui applicare il renderer
     * @return la stessa tabella passata, con il renderer applicato
     */
    public static JTable ColoraRigheTabellaCrypto(final JTable table) {
      //  bg=grigioChiaro;
     //   Data="";

     //System.out.println("test");

     

        DefaultTableCellRenderer renderer = new CellaConRipiegoFont()  {
            @Override
            
            public Component getTableCellRendererComponent(JTable table,
                    Object value, boolean isSelected, boolean hasFocus, int row, int col) {
                
             
        Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, col);
        int modelRow=row;
        if (table.getRowSorter()!=null){
            modelRow = table.getRowSorter().convertRowIndexToModel(row);
        }
        Color bg;
        Color fore;
        //rosso/verdeScuro sono gia' impostati per tema all'avvio (Giacenze_Crypto.main): nel tema
        //chiaro sono le varianti sature e scure (#C62828 / #1B5E20) leggibili su bianco.
        if (Principale.tema.equalsIgnoreCase("Scuro")){
            bg= (row % 2 == 0  ? grigio : grigioScuro);
            fore=Color.lightGray;
        }
            else
        {
            bg= (row % 2 == 0  ? grigioChiaro : bianco);
            fore=Color.BLACK;
        }

        //Candidato più probabile di un abbinamento (data e valore insieme): tutta la riga in giallo. Si sostituisce
        //lo sfondo di base, così i colori di direzione e quello dei valori vicini restano dove sono.
        if (CandidatoProbabile(table, modelRow)) {
            bg = Principale.tema.equalsIgnoreCase("Scuro") ? new Color(94, 80, 24) : new Color(255, 242, 190);
        }

        //Colorazione moneta/qta per direzione. La stessa renderer serve due tabelle con colonne diverse:
        // - "TabellaMovimentiCrypto" (movimenti): colonne di modello 8/10 = moneta/qta uscente -> rosso,
        //   11/13 = moneta/qta entrante -> verde. Una riga di scambio le ha entrambe.
        // - "DepositiPrelievi": una sola gamba per riga; la direzione la da la descrizione del tipo in
        //   colonna di modello 3 ("PRELIEVO ..." / "DEPOSITO ..."), e si colorano tipo+moneta+qta (3/4/5).
        //   Regressione 2026-08-28: passando i gate da indice di vista a indice di modello, il verde/rosso
        //   dei depositi/prelievi in questa tabella era sparito (indice 5 la' e' la Qta, non il tipo).
        String nomeTab = table.getName();
        boolean tabMovimenti = "TabellaMovimentiCrypto".equals(nomeTab);
        boolean tabDepPrel   = "DepositiPrelievi".equals(nomeTab);
        int mCol = table.convertColumnIndexToModel(col);
        int dirDP = 0; // -1 uscita, +1 entrata, 0 non determinata
        if (tabDepPrel) {
            Object tv = table.getModel().getValueAt(modelRow, 3);
            String tipoDP = tv == null ? "" : tv.toString().trim().toUpperCase();
            if (tipoDP.startsWith("PRELIEVO")) dirDP = -1;
            else if (tipoDP.startsWith("DEPOSITO")) dirDP = 1;
        }

            if (isSelected) {

                    setBackground(Tabelle.SfondoSelezione(row));
                }

                else if (tabMovimenti && (mCol == 8 || mCol == 10) && value != null && !value.toString().isBlank()) {
                    c.setBackground(bg);
                    setForeground(rosso);
                }
                else if (tabMovimenti && (mCol == 11 || mCol == 13) && value != null && !value.toString().isBlank()) {
                    c.setBackground(bg);
                    setForeground(verdeScuro);
                }
                else if (tabDepPrel && dirDP != 0 && (mCol == 3 || mCol == 4 || mCol == 5)) {
                    c.setBackground(bg);
                    setForeground(dirDP < 0 ? rosso : verdeScuro);
                }
                else if (mCol == 7 && ValoreVicino(table, modelRow)) {
                    //Candidato di una classificazione con valore entro la tolleranza da quello del movimento da abbinare
                    c.setBackground(Principale.tema.equalsIgnoreCase("Scuro") ? new Color(38, 87, 48) : new Color(198, 239, 206));
                    setForeground(Principale.tema.equalsIgnoreCase("Scuro") ? new Color(200, 255, 200) : new Color(0, 97, 0));
                }

                else if (!tabMovimenti && table.convertColumnIndexToModel(col)==5 &&
                        (value.toString().toLowerCase().equals("deposito crypto")||value.toString().toLowerCase().equals("deposito nft"))) {
                    setBackground(bg);
                    setForeground(verdeScuro);
                }
                else if (!tabMovimenti && table.convertColumnIndexToModel(col)==5 &&
                        (value.toString().toLowerCase().equals("prelievo crypto")||value.toString().toLowerCase().equals("prelievo nft"))) {
                    setBackground(bg);
                    setForeground(rosso);
                }
                else if (tabMovimenti && (mCol == 44 || mCol == 45) && value != null && !value.toString().isBlank()) {
                    //PnL Derivati e PnL Crypto e Derivati: verde se positivo, rosso se negativo, zero col colore normale
                    c.setBackground(bg);
                    setForeground(ColoreSegno(value, fore));
                }
                else if (value!=null && table.convertColumnIndexToModel(col)==19 && value.toString().trim().contains("-")) {
                  //  bg = (row % 2 == 0 ? grigioChiaro : bianco);
                    c.setBackground(bg);
                    setForeground(rosso);
                } 
                else if (value!=null && table.convertColumnIndexToModel(col)==19 && !value.toString().trim().equalsIgnoreCase("0.00")) {
                  //  bg = (row % 2 == 0 ? grigioChiaro : bianco);
                    c.setBackground(bg);
                    setForeground(verdeScuro);
                }
                else {
                  //  bg = (row % 2 == 0 ? grigioChiaro : bianco);
                    setForeground(fore);
                  c.setBackground(bg);
                  

                }
            
            
            

                //NFT di una posizione di liquidità a quantità zero che muove il costo: «quota 50%» o «solo costo +30,00 EUR» al posto
                //dello 0 (solo resa, il dato resta -0 o 0; PosizioniLiquidita.TestoQuantita)
                if (tabMovimenti && (mCol == 10 || mCol == 13)) {
                    Object IdQ = table.getModel().getValueAt(modelRow, 0);
                    String TestoQ = IdQ == null ? null : PosizioniLiquidita.TestoQuantita(Principale.MappaCryptoWallet.get(IdQ.toString()), mCol == 10);
                    if (TestoQ != null) setText(TestoQ);
                }

                // Inserisci icona in colonna 2 se contiene "negativa"
                if (table.getName()!=null&&table.convertColumnIndexToModel(col)==5 &&table.getName().equals("TabellaMovimentiCrypto")&&
                        (value.toString().toLowerCase().equals("deposito crypto")
                        ||value.toString().toLowerCase().equals("prelievo crypto")
                        ||value.toString().toLowerCase().equals("deposito nft")
                        ||value.toString().toLowerCase().equals("prelievo nft"))) {
                    
                    //adesso verifico che il movimento non coinvolga tokenscam altrimenti non voglio che venga evidenziato il problema
                    boolean SCAMUscita=Funzioni.isSCAM(table.getModel().getValueAt(modelRow, 8).toString());
                    boolean SCAMEntrata=Funzioni.isSCAM(table.getModel().getValueAt(modelRow, 11).toString());
                    if(!SCAMUscita&&!SCAMEntrata){
                        JLabel label = new JLabel();
                        label.setOpaque(true);
                        label.setBackground(c.getBackground());
                        label.setForeground(c.getForeground());
                        label.setText(value.toString());
                        Icon icon = Icone.getAlert(18);
                        label.setIcon(icon);
                        label.setIconTextGap(6); // spazio tra icona e testo
                        return label;
                    }
                }
                else if ((table.convertColumnIndexToModel(col) == 19 && !table.getModel().getValueAt(modelRow, 38).toString().isBlank())//Manca parte del LiFo
                        ||                     
                    (table.getModel().getColumnCount()>32 && table.convertColumnIndexToModel(col)==15&& table.getModel().getValueAt(modelRow, 32).toString().toUpperCase().contains("NO"))//Transazione senza prezzo
                        ) 
                {
                    boolean SCAMUscita=Funzioni.isSCAM(table.getModel().getValueAt(modelRow, 8).toString());
                    boolean SCAMEntrata=Funzioni.isSCAM(table.getModel().getValueAt(modelRow, 11).toString());
                    if(!SCAMUscita&&!SCAMEntrata){
                        JLabel label = new JLabel();
                        label.setOpaque(true);
                        label.setBackground(c.getBackground());
                        label.setForeground(c.getForeground());
                        label.setText(value.toString());
                        Icon icon = Icone.getAlert(18);
                        label.setIcon(icon);
                        label.setIconTextGap(6); // spazio tra icona e testo
                   
                    // Tooltip personalizzata in base alla colonna
             /*       if (col == 11) {
                        label.setToolTipText("Manca parte del calcolo LIFO – verifica che ci siano tutti gli acquisti");
                    } else if (col == 9) {
                        label.setToolTipText("Transazione senza prezzo");
                    }*/
                    
                    return label;
                    }
                }
                //Restituzione o liquidazione di un prestito al valore del prestito (Prestiti): la plusvalenza non e' valore meno costo,
                //l'asterisco lo segnala e il tooltip della tabella (JTableConTooltipIcone) dice il corrispettivo
                if (tabMovimenti && table.convertColumnIndexToModel(col) == 19 && c instanceof JLabel l
                        && Prestiti.CorrispettivoDiverso(Principale.MappaCryptoWallet.get(String.valueOf(table.getModel().getValueAt(modelRow, 0))))) {
                    l.setText(l.getText() + " *");
                }

                return c;
            }
        };

        
        
        // Configura il renderer per i tipi più comuni
    table.setDefaultRenderer(Object.class, renderer);
    table.setDefaultRenderer(Double.class, renderer);
        return table;
    }

    
    
    
    
        /**
         * Applica alla tabella 0 (riepilogo) di "Giacenze a data" un renderer che alterna lo sfondo delle righe
         * (in base al tema) e colora in rosso la colonna 10 (errori) e la colonna 4 quando contiene un valore negativo.
         * Le colonne 7 e 8 (valore e costo unitario) si scrivono senza notazione scientifica, la 9 (differenza
         * valore - costo) è verde se positiva e rossa se negativa.
         * @param table la tabella a cui applicare il renderer
         * @return la stessa tabella passata, con il renderer applicato
         */
        public static JTable ColoraRigheTabella0GiacenzeaData(final JTable table) {

        DefaultTableCellRenderer renderer = new CellaConRipiegoFont() {
            @Override
            
            public Component getTableCellRendererComponent(JTable table,
                    Object value, boolean isSelected, boolean hasFocus, int row, int col) {
                
             
        Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, col);


                    Color bg; 
        Color fore;
        if (Principale.tema.equalsIgnoreCase("Scuro")){
            bg= (row % 2 == 0  ? grigio : grigioScuro);
            fore=Color.lightGray;
        }
            else 
        {
            bg= (row % 2 == 0  ? grigioChiaro : bianco);
            fore=Color.BLACK;
        }
 
            if (isSelected) {

                    c.setBackground(Tabelle.SfondoSelezione(row));

                }
                else if (table.getModel()!=null&&table.getModel().getColumnCount()>3 && table.getModel()!=null &&Funzioni.isNegativo(table.getModel().getValueAt(table.getRowSorter().convertRowIndexToModel(row), 4).toString())) {
                    c.setBackground(bg);
                    c.setForeground(rosso);
                }
                else if (table.convertColumnIndexToModel(col)==10) {
                    c.setBackground(bg);
                    c.setForeground(rosso);
                }
                else {
                    setForeground(fore);
                  c.setBackground(bg);
                  

                }
                //Colonne derivate : valore unitario (7), costo unitario (8), differenza valore - costo (9)
                int colModello = table.convertColumnIndexToModel(col);
                if ((colModello == 7 || colModello == 8) && value instanceof Double) {
                    setText(Principale_GiacenzeaData.FormattaUnitario((Double) value));
                } else if (colModello == 9 && value instanceof Double) {
                    //BigDecimal e non Double.toString, che sopra i dieci milioni scrive in notazione scientifica
                    setText(java.math.BigDecimal.valueOf((Double) value).toPlainString());
                    if (!isSelected && !((Double) value).equals(0.0)) {
                        c.setForeground(((Double) value) > 0 ? verdeScuro : rosso);
                    }
                } else if (colModello == 12 && !isSelected) {
                    //Qta letta dalla blockchain : verde se coincide con la Qta dell'archivio (4), rossa se no
                    Boolean Uguale = GiacenzeBlockchain.Coincide(
                            table.getModel().getValueAt(table.convertRowIndexToModel(row), 4), value);
                    if (Uguale != null) c.setForeground(Uguale ? verdeScuro : rosso);
                }
                setToolTipText(null);
                //Microsaldo : giallo sulla Quantita', salvo che le API ne confermino la giacenza (colonna 12)
                if (colModello == 4 && !isSelected
                        && table.getClientProperty(PROP_MICROSALDI) instanceof Principale_GiacenzeaData_Microsaldi.Soglie soglie) {
                    int riga = table.convertRowIndexToModel(row);
                    javax.swing.table.TableModel m = table.getModel();
                    Object valoreEuro = m.getValueAt(riga, 5);
                    //Prezzo noto solo se c'e' il valore unitario (colonna 7): senza prezzo il valore in euro e' zero e non e' un valore
                    boolean prezzoNoto = m.getValueAt(riga, 7) instanceof Double && valoreEuro instanceof Double;
                    if (!Principale_GiacenzeaData_Microsaldi.TipoEscluso(String.valueOf(m.getValueAt(riga, 3)))
                            && !Boolean.TRUE.equals(GiacenzeBlockchain.Coincide(m.getValueAt(riga, 4), m.getValueAt(riga, 12)))
                            && soglie.IsMicro(String.valueOf(m.getValueAt(riga, 4)),
                                    prezzoNoto ? java.math.BigDecimal.valueOf((Double) valoreEuro) : null)) {
                        EvidenziaMicrosaldo(c, soglie);
                    }
                }
                return c;
            }
        };
        // Configura il renderer per i tipi più comuni
        //Numeri in formato italiano (solo testo: il model non cambia), dopo i colori e i confronti del renderer
        TableCellRenderer italiano = FormatoNumeri.Avvolgi(renderer, FormatoNumeri.TOKEN);
        table.setDefaultRenderer(Object.class, italiano);
        table.setDefaultRenderer(Double.class, italiano);
        return table;
    }

    
        /**
         * Applica alla tabella 1 (dettaglio) di "Giacenze a data" un renderer che alterna lo sfondo delle righe
         * e colora in verde/rosso la colonna 5 in base al segno del valore, evidenziando in rosso la colonna 7
         * (giacenza negativa) con tooltip che riepiloga le rimanenze per wallet/gruppo/totale.
         * @param table la tabella a cui applicare il renderer
         * @return la stessa tabella passata, con il renderer applicato
         */
        /**
         * Proprieta' della tabella ({@code putClientProperty}, valore {@code Boolean.TRUE}) che limita il colore
         * verde/rosso di {@link #ColoraRigheTabella1GiacenzeaData} alle colonne Quantita' e Differenza valore - costo,
         * lasciando le altre nel colore normale. Senza la proprieta' si colora tutta la riga col segno della Quantita'.
         */
        public static final String PROP_COLORA_SOLO_QTA_E_DIFFERENZA = "ColoraSoloQtaEDifferenza";

        /**
         * Proprieta' client della tabella dettaglio di "Giacenze a data": {@code Map<String, String>} ID del movimento →
         * Qta Residua a fine del suo secondo, il termine di confronto della colonna 18 (Qta Blockchain), verde se
         * coincide e rossa se no ({@link GiacenzeBlockchain#Coincide}).
         */
        public static final String PROP_CONFRONTO_BLOCKCHAIN = "ConfrontoBlockchain";

        /**
         * Proprieta' della tabella dettaglio di "Giacenze a data": da dove viene la colonna 18, {@code "OKX"} per le
         * giacenze dell'exchange ({@link GiacenzeExchange}), assente per la blockchain. Cambia solo il suggerimento.
         */
        public static final String PROP_FONTE_CONFRONTO = "FonteConfronto";

        /**
         * Proprieta' delle due tabelle di "Giacenze a data" (principale e dettaglio): le
         * {@link Principale_GiacenzeaData_Microsaldi.Soglie} con cui evidenziare in giallo i microsaldi,
         * assente se l'evidenziazione e' spenta (o, sul dettaglio, se il token e' FIAT o NFT).
         */
        public static final String PROP_MICROSALDI = "MicrosaldiSoglie";

        static final Color gialloMicrosaldo = new Color(255, 225, 70);
        static final Color gialloMicrosaldoScuro = new Color(150, 120, 0);

        /**
         * Evidenzia un microsaldo: sfondo giallo e un tooltip che dice perche' (le soglie in uso) e cosa controllare.
         * Non va chiamata per un saldo che le API di exchange o blockchain confermano.
         */
        static void EvidenziaMicrosaldo(Component c, Principale_GiacenzeaData_Microsaldi.Soglie soglie) {
            boolean scuro = Principale.tema.equalsIgnoreCase("Scuro");
            c.setBackground(scuro ? gialloMicrosaldoScuro : gialloMicrosaldo);
            c.setForeground(scuro ? Color.WHITE : Color.BLACK);
            if (c instanceof JComponent jc) {
                jc.setToolTipText("<html>Microsaldo (" + soglie.Descrizione() + ").<br>"
                        + "Controlla che esista davvero sull'exchange o sul wallet.</html>");
            }
        }

        /**
         * @param valore il testo di un importo, o {@code null}
         * @param normale il colore da usare se l'importo manca, non e' un numero o e' zero
         * @return verde scuro se positivo, rosso se negativo, altrimenti {@code normale}
         */
        static Color ColoreSegno(Object valore, Color normale) {
            if (valore == null || valore.toString().isBlank()) {
                return normale;
            }
            try {
                int segno = new java.math.BigDecimal(valore.toString().trim()).signum();
                return segno > 0 ? verdeScuro : segno < 0 ? rosso : normale;
            } catch (NumberFormatException ex) {
                return normale;
            }
        }

        public static JTable ColoraRigheTabella1GiacenzeaData(final JTable table) {

        DefaultTableCellRenderer renderer = new CellaConRipiegoFont() {
            @Override
            
            public Component getTableCellRendererComponent(JTable table,
                    Object value, boolean isSelected, boolean hasFocus, int row, int colVista) {
                
             
        Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, colVista);
        setToolTipText(null);

        //Gli indici qui sotto (7 = Qta Residua, 5 = Quantita') sono del MODEL: con le colonne nascoste o riordinate
        //dall'utente l'indice di vista non coincide piu'
        int col = table.convertColumnIndexToModel(colVista);
        int modelRow=row;
        if (table.getRowSorter()!=null){
            modelRow = table.getRowSorter().convertRowIndexToModel(row);
        }
        String GiacWallet=null;
        
        String GiacGruppo=null;
        
        String GiacTotale=null;
        

        Color bg;
        Color bg2;
        Color fore;
        Color fore2;
        
        if (Principale.tema.equalsIgnoreCase("Scuro")){
            bg= (row % 2 == 0  ? grigio : grigioScuro);
            bg2= (row % 2 == 0  ? rossoChiaro : rosso);
            fore=Color.lightGray;
            fore2=Color.lightGray;
        }
            else 
        {
            bg= (row % 2 == 0  ? grigioChiaro : bianco);
            bg2= (row % 2 == 0  ? rosso : rossoChiaro);
            fore=Color.BLACK;
            fore2=Color.BLACK;
        }
 
          /*  if(col==10){if (table.getModel().getValueAt(modelRow, 10)!=null)GiacWallet=table.getModel().getValueAt(modelRow, 10).toString();
            System.out.println(table.getModel().getValueAt(modelRow, 10));}
            if(col==11){if (table.getModel().getValueAt(modelRow, 11)!=null)GiacGruppo=table.getModel().getValueAt(modelRow, 11).toString();}
            if(col==12){if (table.getModel().getValueAt(modelRow, 12)!=null)GiacTotale=table.getModel().getValueAt(modelRow, 12).toString();}*/
            if (isSelected&&col!=7) {

                    c.setBackground(Tabelle.SfondoSelezione(row));
                    //c.revalidate();
                }
            else if (isSelected&&col==7&& value.toString().toLowerCase().contains("-")) {

                    c.setBackground(Tabelle.SfondoSelezione(row));
                    c.setForeground(rosso);
                }
            else if (isSelected&&col==7) {

                    c.setBackground(Tabelle.SfondoSelezione(row));
                }
            else if (col==7 && !value.toString().toLowerCase().contains("-")) {
                JLabel label = new JLabel();
                    label.setOpaque(true);
                    label.setBackground(bg);
                    label.setForeground(fore2);
                    label.setText(value.toString());
                    //Microsaldo : giallo, salvo che l'API (colonna 18, Qta Blockchain/OKX) confermi la giacenza di questa riga
                    if (table.getClientProperty(PROP_MICROSALDI) instanceof Principale_GiacenzeaData_Microsaldi.Soglie soglie) {
                        boolean Confermato = false;
                        if (table.getClientProperty(PROP_CONFRONTO_BLOCKCHAIN) instanceof java.util.Map<?, ?> Confronto) {
                            Confermato = Boolean.TRUE.equals(GiacenzeBlockchain.Coincide(
                                    Confronto.get(String.valueOf(table.getModel().getValueAt(modelRow, 8))),
                                    table.getModel().getValueAt(modelRow, 18)));
                        }
                        //Il valore c'e' solo se il prezzo e' gia' arrivato (colonna 15, completata in background)
                        java.math.BigDecimal valoreResiduo = Principale_GiacenzeaData_Microsaldi.Numero(
                                String.valueOf(table.getModel().getValueAt(modelRow, 15)));
                        if (!Confermato && soglie.IsMicro(value.toString(), valoreResiduo)) {
                            EvidenziaMicrosaldo(label, soglie);
                        }
                    }
                    if (table.getModel().getValueAt(modelRow, 10)!=null)GiacWallet=table.getModel().getValueAt(modelRow, 10).toString();
                    if (table.getModel().getValueAt(modelRow, 11)!=null)GiacGruppo=table.getModel().getValueAt(modelRow, 11).toString();
                    if (table.getModel().getValueAt(modelRow, 12)!=null)GiacTotale=table.getModel().getValueAt(modelRow, 12).toString();
                    //System.out.println(GiacTotale);
                    if (GiacTotale!=null){
                        String text="<html>"
                                + "Rimanenze Wallet = "+GiacWallet+"<br>"
                                + "Rimanenze Gruppo = "+GiacGruppo+"<br>"
                                + "Rimanenze Totali = "+GiacTotale                               
                                + "</html>";
                        //Il tooltip del microsaldo (soglie in uso) non va perso: le rimanenze si aggiungono sotto
                        String tooltipMicrosaldo = label.getToolTipText();
                        if (tooltipMicrosaldo != null) {
                            text = tooltipMicrosaldo.replace("</html>", "<br><br>") + text.substring("<html>".length());
                        }
                        label.setToolTipText(text);
                    }
                    return label;
                 //   setForeground(fore2);
                //  c.setBackground(bg);
                }
            else if (col==7 && value.toString().toLowerCase().contains("-")) {
                JLabel label = new JLabel();
                    label.setOpaque(true);
                    label.setBackground(bg2);
                    label.setForeground(Color.WHITE);
                    label.setText(value.toString());
                    if (table.getModel().getValueAt(modelRow, 10)!=null)GiacWallet=table.getModel().getValueAt(modelRow, 10).toString();
                    if (table.getModel().getValueAt(modelRow, 11)!=null)GiacGruppo=table.getModel().getValueAt(modelRow, 11).toString();
                    if (table.getModel().getValueAt(modelRow, 12)!=null)GiacTotale=table.getModel().getValueAt(modelRow, 12).toString();
                    if (GiacTotale!=null){
                        String text="<html>"
                                + "Rimanenze Wallet = "+GiacWallet+"<br>"
                                + "Rimanenze Gruppo = "+GiacGruppo+"<br>"
                                + "Rimanenze Totali = "+GiacTotale                               
                                + "</html>";
                        label.setToolTipText(text);
                    }
                    return label;
                 //   setForeground(Color.black);
                //  c.setBackground(bg2);
                }
            else if (Boolean.TRUE.equals(table.getClientProperty(PROP_COLORA_SOLO_QTA_E_DIFFERENZA))) {
                    //Tabella dettaglio di "Giacenze a data": solo Quantita' (5) e Differenza valore - costo (17)
                    //hanno un colore (verde se positivi, rosso se negativi), come i due PnL dei derivati ripetuti in coda; il resto resta del colore normale
                    c.setBackground(bg);
                    c.setForeground(ColoreSegno(col == 5 || col == 17 || col == Principale_GiacenzeaData.DETTAGLIO_INIZIO_MOVIMENTI + 44
                            || col == Principale_GiacenzeaData.DETTAGLIO_INIZIO_MOVIMENTI + 45 ? value : null, fore));
                    //Quantita' dell'NFT di una posizione di liquidità a zero che muove il costo: la stessa resa della tabella movimenti
                    if (col == 5) {
                        String[] MovQ = Principale.MappaCryptoWallet.get(String.valueOf(table.getModel().getValueAt(modelRow, 8)));
                        boolean UscitaQ = PosizioniLiquidita.TestoQuantita(MovQ, true) != null;
                        String TestoQ = PosizioniLiquidita.TestoQuantita(MovQ, UscitaQ);
                        if (TestoQ != null) {
                            setText(TestoQ);
                            setToolTipText(PosizioniLiquidita.SpiegazioneQuantita(MovQ, UscitaQ));
                        }
                    }
                    //Qta Blockchain: confronto con la Qta Residua a fine secondo (le righe di una transazione sono piu' d'una)
                    if (col == 18 && table.getClientProperty(PROP_CONFRONTO_BLOCKCHAIN) instanceof java.util.Map<?, ?> Confronto) {
                        Object Archivio = Confronto.get(String.valueOf(table.getModel().getValueAt(modelRow, 8)));
                        Boolean Coincide = GiacenzeBlockchain.Coincide(Archivio, value);
                        if (Coincide != null) c.setForeground(Coincide ? verdeScuro : rosso);
                        if (Archivio != null) setToolTipText(table.getClientProperty(PROP_FONTE_CONFRONTO) instanceof String Fonte
                                ? "Qta Residua a fine secondo nell'archivio: " + Archivio + " (giacenza di " + Fonte + " alla stessa ora)"
                                : "Qta Residua a fine blocco nell'archivio: " + Archivio);
                    }
                }
            else if (table.getModel().getColumnCount()>4 && !table.getModel().getValueAt(modelRow, 5).toString().contains("-")) {
                    setBackground(bg);
                    setForeground(verdeScuro);
                } 
                else if (table.getModel().getColumnCount()>4 && table.getModel().getValueAt(modelRow, 5).toString().contains("-")) {
                    c.setBackground(bg);
                    c.setForeground(rosso);
                }
                else {
                    setForeground(fore);
                  c.setBackground(bg);
                  

                }
                return c;
            }
        };
        //Numeri in formato italiano (solo testo: il model non cambia), dopo i colori e i confronti del renderer
        TableCellRenderer italiano = FormatoNumeri.Avvolgi(renderer, FormatoNumeri.DETTAGLIO);
        table.setDefaultRenderer(Object.class, italiano);
        table.setDefaultRenderer(Double.class, italiano);
        return table;
    }
    
   
        
  /* public static void Funzioni_PosizionaTabellasuRiga(JTable tabella,int riga,boolean misposto){
       tabella.setRowSelectionInterval(riga, riga);
       //Se misposto è true oltre che ad evidenziare la riga indicata mi sposto anche in quella riga
       if (misposto){
            tabella.scrollRectToVisible(new Rectangle(tabella.getCellRect(riga, 0, true))); 
       }
   }   */ 
   /**
 * Posiziona la selezione della JTable sulla riga indicata e, opzionalmente,
 * effettua lo scroll della tabella per rendere visibile la riga selezionata.
 *
 * <p>La funzione esegue due operazioni:
 * <ul>
 *     <li>Se la riga è valida (compresa tra 0 e rowCount-1), imposta la selezione della JTable su quella riga.</li>
 *     <li>Se {@code misposto} è true, effettua lo scroll automatico per portare la riga selezionata in vista.
 *         L’operazione di scroll viene eseguita sulla Event Dispatch Thread tramite {@code SwingUtilities.invokeLater}.</li>
 * </ul>
 *
 * @param tabella  la JTable su cui effettuare la selezione e lo scroll.  
 *                 Non deve essere {@code null}.
 * @param riga     indice della riga da selezionare e/o rendere visibile.  
 *                 Deve essere compreso tra 0 e {@code tabella.getRowCount() - 1}.
 * @param misposto se true, la tabella effettuerà lo scroll fino alla riga indicata;  
 *                 se false, la riga verrà solo selezionata senza alcun movimento della viewport.
 */
   public static void Funzioni_PosizionaTabellasuRiga(JTable tabella, int riga, boolean misposto) {
    if (riga >= 0 && riga < tabella.getRowCount()) {
        tabella.setRowSelectionInterval(riga, riga);
    }
    if (misposto) {
        SwingUtilities.invokeLater(() -> {
            Rectangle rect = tabella.getCellRect(riga, 0, true);
            tabella.scrollRectToVisible(rect);
        });
    }
}
   
   /**
    * Ripristina la selezione su una riga e la posizione di scroll verticale di una tabella (es. dopo un
    * ricaricamento del modello che ne avrebbe altrimenti perso lo stato visivo).
    * @param tabella la tabella su cui ripristinare selezione e scroll
    * @param riga indice della riga da riselezionare
    * @param scrollValue valore della barra di scroll verticale da ripristinare
    */
   public static void Funzioni_RipristinaSelezioneEPosizione(JTable tabella, int riga,int scrollValue) {
   JScrollPane scrollPane = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, tabella);
  if (riga >= 0 && riga < tabella.getRowCount()) {
            tabella.setRowSelectionInterval(riga, riga);
        }

    SwingUtilities.invokeLater(() -> {

        if (scrollPane != null) {
            scrollPane.getVerticalScrollBar().setValue(scrollValue);
        }
        
    });
}
   
        
   /**
    * Applica alla tabella un renderer che alterna lo sfondo delle righe (in base al tema) e mostra il testo in
    * grigio, usato per rappresentare visivamente dati non rilevanti/secondari.
    * @param table la tabella a cui applicare il renderer
    * @return la stessa tabella passata, con il renderer applicato
    */
   public static JTable ColoraTabelladiGrigio(final JTable table) {
      //  bg=grigioChiaro;
     //   Data="";

     //System.out.println("test");

     

        table.setDefaultRenderer(Object.class, new CellaConRipiegoFont() {
            @Override
            
            public Component getTableCellRendererComponent(JTable table,
                    Object value, boolean isSelected, boolean hasFocus, int row, int col) {
                
             
        Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, col);


                    Color bg; 
        if (Principale.tema.equalsIgnoreCase("Scuro")){
            bg= (row % 2 == 0  ? grigio : grigioScuro);
        }
            else 
        {
            bg= (row % 2 == 0  ? grigioChiaro : bianco);
        }
 
            if (isSelected) {

                    c.setBackground(Tabelle.SfondoSelezione(row));
                    c.revalidate();
                }
                 
                else {
                  //  bg = (row % 2 == 0 ? grigioChiaro : bianco);
                    setForeground(Color.gray);
                  c.setBackground(bg);
                  
                  

                }

              // riga=row;
                return this;
            }
        });
        return table;
    }  
    
/**
 * Applica alla tabella un renderer semplice che alterna lo sfondo delle righe in base al tema chiaro/scuro,
 * senza altre logiche di colorazione condizionale.
 * @param table la tabella a cui applicare il renderer
 * @return la stessa tabella passata, con il renderer applicato
 */
/**
 * Colore di sfondo della riga indicata nel motivo a righe alternate, secondo il tema attivo.
 * <p>È esposto perché i renderer scritti a mano fuori da questa classe — per esempio quello delle date
 * della tabella E-Money in {@code Principale} — devono usare esattamente lo stesso motivo delle altre
 * colonne, altrimenti la loro colonna stona.</p>
 * @param row indice di riga <em>di vista</em>
 * @return lo sfondo da usare per quella riga quando non è selezionata
 */
public static Color SfondoRigaAlternata(int row) {
    if (Principale.tema != null && Principale.tema.equalsIgnoreCase("Scuro")) return (row % 2 == 0 ? grigio : grigioScuro);
    return (row % 2 == 0 ? grigioChiaro : bianco);
}

/**
 * Colore di sfondo di una riga <em>selezionata</em>: il blu accent dei dialog, alternato
 * riga pari/dispari come {@link #SfondoRigaAlternata(int)}, così una selezione multipla non
 * risulta una banda piatta. Usato da tutti i renderer di questa classe al posto di
 * {@code Tabelle.SfondoSelezione(row)}; il foreground di selezione (nero nel tema chiaro,
 * chiaro nello scuro) è impostato via {@code UIManager} all'avvio.
 * @param row indice di riga <em>di vista</em>
 */
public static Color SfondoSelezione(int row) {
    boolean scuro = Principale.tema != null && Principale.tema.equalsIgnoreCase("Scuro");
    if (scuro) return (row % 2 == 0 ? selezioneScura : selezioneScuraAlt);
    return (row % 2 == 0 ? selezione : selezioneAlt);
}

public static JTable ColoraTabellaSemplice(final JTable table) {
    // Definizione dei colori
  //  final Color grigioChiaro = new Color(240, 240, 240); // Colore grigio chiaro
  //  final Color bianco = Color.WHITE;                   // Colore bianco

    // Renderer generico per alternare i colori delle righe

    DefaultTableCellRenderer renderer = new CellaConRipiegoFont() {
        @Override
        public Component getTableCellRendererComponent(JTable table,
                                                       Object value,
                                                       boolean isSelected,
                                                       boolean hasFocus,
                                                       int row,
                                                       int col) {
            // Ottieni il componente standard per la cella
            Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, col);
                    Color bg;
       // Color fore;
        if (Principale.tema != null && Principale.tema.equalsIgnoreCase("Scuro")){
            bg= (row % 2 == 0  ? grigio : grigioScuro);
            //fore=Color.lightGray;
        }
            else 
        {
            bg= (row % 2 == 0  ? grigioChiaro : bianco);
         //   fore=table.getForeground();
            //fore=Color.BLACK;
        }

            // Imposta il colore di sfondo alternato
          /*  if (isSelected) {
                c.setBackground(Tabelle.SfondoSelezione(row));
               // c.setForeground(table.getSelectionForeground());
            } else {
                c.setBackground(bg);
            }*/
           // if (table.getCellSelectionEnabled()) {
              /*  if (table.isRowSelected(row)) {
                    // tutta la riga selezionata
                    c.setBackground(Tabelle.SfondoSelezione(row));
                }else {
                    c.setBackground(bg);
                }*/
                if (table.isCellSelected(row, col)) {
                    // la cella selezionata deve prevalere
                    c.setBackground(Tabelle.SfondoSelezione(row));
                }else if (table.isRowSelected(row)) {
                    // tutta la riga selezionata
                    c.setBackground(Tabelle.SfondoSelezione(row).brighter());
                }else {
                    c.setBackground(bg);
                }
         /*   } else {
                // selezione classica per righe
                if (isSelected) {
                    c.setBackground(Tabelle.SfondoSelezione(row));
                } else {
                    c.setBackground(bg);
                }
            }*/

            return c;
        }
    };

    //Le colonne booleane hanno bisogno di un renderer proprio: quello predefinito di JTable disegna
    //la spunta ma ignora lo sfondo alternato, e la colonna resterebbe l'unica fuori dal motivo a righe
    TableCellRenderer rendererBooleano = new TableCellRenderer() {
        private final JCheckBox spunta = new JCheckBox();
        @Override
        public Component getTableCellRendererComponent(JTable table,
                                                       Object value,
                                                       boolean isSelected,
                                                       boolean hasFocus,
                                                       int row,
                                                       int col) {
            spunta.setHorizontalAlignment(SwingConstants.CENTER);
            spunta.setOpaque(true);
            spunta.setSelected(value instanceof Boolean && (Boolean) value);
            spunta.setForeground(table.getForeground());
            Color bg;
            if (Principale.tema != null && Principale.tema.equalsIgnoreCase("Scuro")) bg = (row % 2 == 0 ? grigio : grigioScuro);
            else bg = (row % 2 == 0 ? grigioChiaro : bianco);
            if (table.isCellSelected(row, col)) spunta.setBackground(Tabelle.SfondoSelezione(row));
            else if (table.isRowSelected(row)) spunta.setBackground(Tabelle.SfondoSelezione(row).brighter());
            else spunta.setBackground(bg);
            return spunta;
        }
    };

    // Configura il renderer per i tipi più comuni
    table.setDefaultRenderer(Object.class, renderer);
    table.setDefaultRenderer(Double.class, renderer);
    table.setDefaultRenderer(Integer.class, renderer);
    table.setDefaultRenderer(Boolean.class, rendererBooleano);
    

    // Restituisci la tabella
    return table;
}

    /**
     * Installa un {@link TransferHandler} sulla tabella che, alla copia (Ctrl+C), serializza la selezione
     * corrente in testo delimitato da tabulazioni/a-capo, ripulendo eventuali celle con markup HTML tramite
     * {@link #stripHtml}.
     * @param table la tabella su cui installare il gestore di copia
     */
    public static void CopiaPulitadaTAG(final JTable table) {
        table.setTransferHandler(new TransferHandler() {

            /** Serializza la selezione corrente della tabella in testo delimitato da tabulazioni/a-capo, ripulendo l'eventuale HTML. */
            @Override
            protected Transferable createTransferable(JComponent c) {
                JTable table = (JTable) c;

                int[] rows = table.getSelectedRows();
                int[] cols = table.getSelectedColumns();

                if (rows.length == 0 || cols.length == 0) {
                    return null;
                }

                StringBuilder sb = new StringBuilder();

                for (int r = 0; r < rows.length; r++) {
                    for (int cIdx = 0; cIdx < cols.length; cIdx++) {

                        Object value = table.getValueAt(rows[r], cols[cIdx]);
                        String text = value == null ? "" : value.toString();

                        if (text.contains("<html")) {
                            text = stripHtml(text);
                        }

                        sb.append(FunzioniDate.DataItaliana(text));

                        if (cIdx < cols.length - 1) {
                            sb.append('\t'); // separatore colonne
                        }
                    }
                    if (r < rows.length - 1) {
                        sb.append('\n'); // separatore righe
                    }
                }

                return new StringSelection(sb.toString());
            }

            /** @return {@link TransferHandler#COPY}, unica azione di trasferimento supportata */
            @Override
            public int getSourceActions(JComponent c) {
                return COPY;
            }
        });

    }
    
    /**
     * Completa una tabella che usa ancora il disegno e la copia di Swing, così le date si vedono e si copiano in formato italiano
     * come nelle altre. Un renderer o un gestore di copia messi apposta non si toccano. La chiamano {@link #Tabelle_InizializzaHeader}
     * e {@link #Tabelle_ApplicaHeaderBoldCentrato}, quindi a mano serve solo per una tabella che non usa nessuna delle due.
     * @param table la tabella
     */
    static void PreparaDate(JTable table) {
        if (table.getDefaultRenderer(Object.class) instanceof javax.swing.plaf.UIResource) {
            table.setDefaultRenderer(Object.class, new CellaConRipiegoFont());
        }
        if (table.getTransferHandler() instanceof javax.swing.plaf.UIResource) {
            table.setTransferHandler(new CopiaDateItaliane());
            //Come fa Swing col suo gestore: senza, la tabella intercetterebbe i file trascinati sulla finestra
            if (table.getDropTarget() instanceof javax.swing.plaf.UIResource) table.setDropTarget(null);
        }
    }

    /**
     * La copia di Swing (testo con tabulazioni e tabella HTML) con le date come si vedono. La fa Swing stesso, su una tabella
     * provvisoria con le sole celle selezionate: i formati negli appunti restano identici a prima.
     */
    private static final class CopiaDateItaliane extends TransferHandler {
        private static final long serialVersionUID = 1L;

        @Override
        public int getSourceActions(JComponent c) {
            return COPY;
        }

        @Override
        protected Transferable createTransferable(JComponent c) {
            JTable t = (JTable) c;
            if (!t.getRowSelectionAllowed() && !t.getColumnSelectionAllowed()) return null;
            int[] righe = t.getRowSelectionAllowed() ? t.getSelectedRows() : java.util.stream.IntStream.range(0, t.getRowCount()).toArray();
            int[] colonne = t.getColumnSelectionAllowed() ? t.getSelectedColumns()
                    : java.util.stream.IntStream.range(0, t.getColumnCount()).toArray();
            if (righe.length == 0 || colonne.length == 0) return null;
            Object[][] celle = new Object[righe.length][colonne.length];
            for (int r = 0; r < righe.length; r++) {
                for (int k = 0; k < colonne.length; k++) {
                    Object v = t.getValueAt(righe[r], colonne[k]);
                    celle[r][k] = v instanceof String s ? FunzioniDate.DataItaliana(s) : v;
                }
            }
            JTable provvisoria = new JTable(new DefaultTableModel(celle, new Object[colonne.length]));
            provvisoria.selectAll();
            java.awt.datatransfer.Clipboard appunti = new java.awt.datatransfer.Clipboard("copia");
            provvisoria.getTransferHandler().exportToClipboard(provvisoria, appunti, COPY);
            return appunti.getContents(null);
        }
    }

    private static String stripHtml(String html) {
    if (html == null) return "";

    html = html.replaceAll("(?i)<br\\s*/?>", "\n");
    html = html.replaceAll("<[^>]*>", "");
    return html.trim();
}

/**
 * Applica alla tabella del dettaglio LIFO di una transazione un renderer che alterna lo sfondo delle righe (in
 * base al tema), colorando in rosso chiaro le righe della tabella "Uscita" e in verde chiaro quelle della
 * tabella "Entrata" quando la colonna booleana 7 è {@code true}, e mostrando un'icona di allerta sulla colonna
 * 2 quando il testo contiene "negativa" (nome della tabella riconosciuto tramite {@link JTable#getName()}).
 * @param table la tabella a cui applicare il renderer (deve chiamarsi {@code "Uscita"} o {@code "Entrata"} per la colorazione condizionale)
 * @return la stessa tabella passata, con il renderer applicato
 */
public static JTable ColoraTabellaLiFoTransazione(final JTable table) {
    // Definizione dei colori
  //  final Color grigioChiaro = new Color(240, 240, 240); // Colore grigio chiaro
  //  final Color bianco = Color.WHITE;                   // Colore bianco

    // Renderer generico per alternare i colori delle righe
    DefaultTableCellRenderer renderer = new CellaConRipiegoFont() {
        @Override
        public Component getTableCellRendererComponent(JTable table,
                                                       Object value,
                                                       boolean isSelected,
                                                       boolean hasFocus,
                                                       int row,
                                                       int col) {
            // Ottieni il componente standard per la cella
            Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, col);
                    Color bg;
                    Color bgUscita;
                    Color fore=table.getSelectionForeground();
                    Color RossopiuLeggero = Color.decode("#ffe5e5");
                    Color RossoLeggero = Color.decode("#ffcccc");
                    Color verde1 = Color.decode("#e6f4ea");
                    Color bgEntrata;
                    bgUscita= (row % 2 == 0  ? RossoLeggero : RossopiuLeggero);
                    bgEntrata= (row % 2 == 0  ? verde1 : verde1);
       // Riconversione riga se usa RowSorter
    int modelRow = table.getRowSorter().convertRowIndexToModel(row);
        if (Principale.tema.equalsIgnoreCase("Scuro")){
            bg= (row % 2 == 0  ? grigio : grigioScuro);
            //fore=Color.lightGray;
        }
            else 
        {
            bg= (row % 2 == 0  ? grigioChiaro : bianco);
         //   fore=table.getForeground();
            fore=Color.BLACK;
        }
            // Imposta il colore di sfondo alternato
            if (isSelected) {
                c.setBackground(Tabelle.SfondoSelezione(row));
               // c.setForeground(table.getSelectionForeground());
            }
          /*  else if (table.getName().equalsIgnoreCase("Uscita") && table.getModel().getValueAt(modelRow, 2).toString().contains("negativa")) {
                c.setBackground(Color.RED);
                c.setForeground(Color.BLACK);
            }*/else if (table.getName().equalsIgnoreCase("Uscita") && (boolean)table.getModel().getValueAt(modelRow, 7)) {
                c.setBackground(bgUscita);
                c.setForeground(Color.BLACK);
            }

            else if (table.getName().equalsIgnoreCase("Entrata") && (boolean)table.getModel().getValueAt(modelRow, 7)) {
                c.setBackground(bgEntrata);
                c.setForeground(Color.BLACK);
            }
            else {
                c.setBackground(bg);
                c.setForeground(fore);
            }
            
                // Inserisci icona in colonna 2 se contiene "negativa"
    if (col == 2 && table.getModel().getValueAt(modelRow, col).toString().toLowerCase().contains("negativa")) {
        JLabel label = new JLabel();
        label.setOpaque(true);
        //label.setBackground(c.getBackground());
        label.setBackground(Tabelle.rosso);
        label.setForeground(c.getForeground());
        label.setText(value.toString());

        // Icona di alert (puoi cambiarla)
        // Usa l'icona di default di Java (warning) e la ridimensiona
        Icon icon = Icone.getAlert(18); // percorso relativo alle risorse
        label.setIcon(icon);
          //      Icon alertIcon = resizeIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/24_Alert.png")),14,14);
             //   label.setIcon(alertIcon);
                label.setIconTextGap(6); // spazio tra icona e testo
                return label;
            }


            return c;
        }
    };

    // Configura il renderer per i tipi più comuni
    //Numeri in formato italiano (solo testo: il model non cambia), dopo i colori del renderer
    TableCellRenderer italiano = FormatoNumeri.Avvolgi(renderer, FormatoNumeri.LOTTI);
    table.setDefaultRenderer(Object.class, italiano);
    table.setDefaultRenderer(Double.class, italiano);
    

    // Restituisci la tabella
    return table;
}





/**
 * Applica alla tabella un renderer che alterna lo sfondo delle righe (in base al tema) e colora il testo di
 * verde o rosso per le colonne indicate negli array {@code ColVerde}/{@code ColRosso}.
 * @param table la tabella a cui applicare il renderer
 * @param ColVerde indici delle colonne da colorare di verde
 * @param ColRosso indici delle colonne da colorare di rosso
 * @return la stessa tabella passata, con il renderer applicato
 */
public static JTable ColoraTabellaSempliceVerdeRosso(final JTable table,int[] ColVerde,int[] ColRosso) {
    // Definizione dei colori
  //  final Color grigioChiaro = new Color(240, 240, 240); // Colore grigio chiaro
  //  final Color bianco = Color.WHITE;                   // Colore bianco

    // Renderer generico per alternare i colori delle righe
    DefaultTableCellRenderer renderer = new CellaConRipiegoFont() {
        @Override
        public Component getTableCellRendererComponent(JTable table,
                                                       Object value,
                                                       boolean isSelected,
                                                       boolean hasFocus,
                                                       int row,
                                                       int col) {
            // Ottieni il componente standard per la cella
            Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, col);
                    Color bg; 
        Color fore;
        if (Principale.tema.equalsIgnoreCase("Scuro")){
            bg= (row % 2 == 0  ? grigio : grigioScuro);
            fore=Color.lightGray;
        }
            else 
        {
            bg= (row % 2 == 0  ? grigioChiaro : bianco);
            fore=Color.BLACK;
        }

            // Imposta il colore di sfondo alternato
            if (isSelected) {
                c.setBackground(Tabelle.SfondoSelezione(row));
            } else if (contiene(ColRosso, col) &&
                value != null) {

                    c.setBackground(bg);
                    c.setForeground(Tabelle.rosso);
                }else if (contiene(ColVerde, col) &&
                value != null) {

                    c.setBackground(bg);
                    c.setForeground(Tabelle.verdeScuro);
                }else{
                c.setBackground(bg);
                c.setForeground(fore);
            }

            return c;
        }
    };

    // Configura il renderer per i tipi più comuni
    table.setDefaultRenderer(Object.class, renderer);
    table.setDefaultRenderer(Double.class, renderer);
    

    // Restituisci la tabella
    return table;
}

/**
 * @param array array in cui cercare, può essere {@code null}
 * @param target valore da cercare
 * @return {@code true} se {@code target} è presente in {@code array}, {@code false} se non trovato o se {@code array} è {@code null}
 */
public static boolean contiene(int[] array, int target) {
    if (array==null)return false;
    for (int n : array) {
        if (n == target) return true;
    }
    return false;
}

/**
 * Applica alla tabella di dettaglio del quadro RT un renderer che alterna lo sfondo delle righe (in base al
 * tema) e colora in rosso il testo della colonna 10 e della colonna 7 quando contiene un valore negativo.
 * @param table la tabella a cui applicare il renderer
 * @return la stessa tabella passata, con il renderer applicato
 */
public static JTable ColoraTabellaRTDettaglio(final JTable table) {
    // Definizione dei colori
  //  final Color grigioChiaro = new Color(240, 240, 240); // Colore grigio chiaro
  //  final Color bianco = Color.WHITE;                   // Colore bianco

    // Renderer generico per alternare i colori delle righe
    DefaultTableCellRenderer renderer = new CellaConRipiegoFont() {
        @Override
        public Component getTableCellRendererComponent(JTable table,
                                                       Object value,
                                                       boolean isSelected,
                                                       boolean hasFocus,
                                                       int row,
                                                       int col) {
            // Ottieni il componente standard per la cella
            Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, col);
                    Color bg; 
        Color fore;
        if (Principale.tema.equalsIgnoreCase("Scuro")){
            bg= (row % 2 == 0  ? grigio : grigioScuro);
            fore=Color.lightGray;
        }
            else 
        {
            bg= (row % 2 == 0  ? grigioChiaro : bianco);
            fore=table.getForeground();
          //  fore=Color.BLACK;
        }

            // Imposta il colore di sfondo alternato
            if (isSelected) {
                c.setBackground(Tabelle.SfondoSelezione(row));
               // c.setForeground(table.getSelectionForeground());
            } 
            else if (col==7 && value.toString().toLowerCase().contains("-")) {
                    setForeground(rosso);
                }
            else if (col==10)setForeground(rosso);
            else{
                setForeground(fore);
                c.setBackground(bg);
            }
            return c;
        }
    };

    // Configura il renderer per i tipi più comuni
    table.setDefaultRenderer(Object.class, renderer);
    table.setDefaultRenderer(Double.class, renderer);
    

    // Restituisci la tabella
    return table;
}    
    
/**
 * Applica alla tabella principale del quadro RT un renderer che alterna lo sfondo delle righe (in base al
 * tema) e colora in rosso il testo della colonna 3 quando contiene un valore negativo.
 * @param table la tabella a cui applicare il renderer
 * @return la stessa tabella passata, con il renderer applicato
 */
public static JTable ColoraTabellaRTPrincipale(final JTable table) {
    // Definizione dei colori
  //  final Color grigioChiaro = new Color(240, 240, 240); // Colore grigio chiaro
  //  final Color bianco = Color.WHITE;                   // Colore bianco

    // Renderer generico per alternare i colori delle righe
    DefaultTableCellRenderer renderer = new CellaConRipiegoFont() {
        @Override
        public Component getTableCellRendererComponent(JTable table,
                                                       Object value,
                                                       boolean isSelected,
                                                       boolean hasFocus,
                                                       int row,
                                                       int col) {
            // Ottieni il componente standard per la cella
            Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, col);
                    Color bg; 
        Color fore;
        if (Principale.tema.equalsIgnoreCase("Scuro")){
            bg= (row % 2 == 0  ? grigio : grigioScuro);
            fore=Color.lightGray;
        }
            else 
        {
            bg= (row % 2 == 0  ? grigioChiaro : bianco);
            fore=table.getForeground();
            //fore=Color.BLACK;
        }

            // Anno sotto la soglia dei 51.645,69 euro: i valori sono quelli calcolati ma nel quadro RT la plusvalenza
            // (colonna 3) non viene riportata: solo quella cella e' in giallo (testo scuro, leggibile in entrambi i temi).
            // Si legge dalla colonna Errori del model.
            boolean sogliaAzzerata = col == 3 && Principale_RT_Soglia.RigaAzzerata(
                    table.getModel().getValueAt(table.convertRowIndexToModel(row), 6));
            // Imposta il colore di sfondo alternato
            if (isSelected) {
                c.setBackground(Tabelle.SfondoSelezione(row));
            } 
            else if (sogliaAzzerata) {
                setForeground(Color.BLACK);
                c.setBackground(new Color(255, 240, 150));
            }
            else if (col==3 && value.toString().toLowerCase().contains("-")) {
                    setForeground(rosso);
                }
            else if (col==3)setForeground(verdeScuro);
            else if (col==6)setForeground(rosso);
            else{
                setForeground(fore);
                c.setBackground(bg);
            }
            return c;
        }
    };

    // Configura il renderer per i tipi più comuni
    table.setDefaultRenderer(Object.class, renderer);
    table.setDefaultRenderer(Double.class, renderer);


    // Restituisci la tabella
    return table;
}

/**
 * Renderer per la tabella pivot "Dettagli x Tipologia" del quadro RT: alterna lo sfondo delle righe in
 * base al tema, allinea a destra e colora in verde/rosso le celle numeriche (colonne &gt;= {@code primaColonnaNumerica})
 * secondo il segno del {@link BigDecimal} — usando {@code signum()} e non un test testuale sul "-", per non
 * sbagliare colore sui valori in notazione scientifica (bug M7). La riga dei totali (colonna 0 uguale a
 * {@code etichettaTotale}) è resa in grassetto. Celle {@code null} sono gestite senza NPE.
 *
 * @param table la tabella a cui applicare il renderer
 * @param primaColonnaNumerica indice della prima colonna che contiene valori numerici da colorare
 * @param etichettaTotale testo della colonna 0 che identifica la riga dei totali (in grassetto)
 * @return la stessa tabella passata, con il renderer applicato
 */
public static JTable ColoraTabellaPlusvalenzeMensili(final JTable table, int primaColonnaNumerica, String etichettaTotale) {
    DefaultTableCellRenderer renderer = new CellaConRipiegoFont() {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int col) {
            Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, col);
            Color bg;
            Color fore;
            if (Principale.tema.equalsIgnoreCase("Scuro")) {
                bg = (row % 2 == 0 ? grigio : grigioScuro);
                fore = Color.lightGray;
            } else {
                bg = (row % 2 == 0 ? grigioChiaro : bianco);
                fore = table.getForeground();
            }

            boolean numerica = col >= primaColonnaNumerica;
            setHorizontalAlignment(numerica ? SwingConstants.RIGHT : SwingConstants.LEFT);

            boolean rigaTotale = false;
            Object c0 = table.getValueAt(row, 0);
            if (c0 != null && etichettaTotale != null && etichettaTotale.equals(c0.toString())) {
                rigaTotale = true;
            }
            setFont(rigaTotale ? table.getFont().deriveFont(java.awt.Font.BOLD) : table.getFont());

            if (isSelected) {
                c.setBackground(Tabelle.SfondoSelezione(row));
                setForeground(table.getSelectionForeground());
                return c;
            }
            c.setBackground(bg);

            int segno = 0;
            if (value instanceof BigDecimal) {
                segno = ((BigDecimal) value).signum();
            } else if (numerica && value != null && Funzioni_isNumericLocale(value.toString())) {
                segno = new BigDecimal(value.toString().trim()).signum();
            }
            if (numerica && segno < 0) {
                setForeground(rosso);
            } else if (numerica && segno > 0) {
                setForeground(verdeScuro);
            } else {
                setForeground(fore);
            }
            return c;
        }
    };
    table.setDefaultRenderer(Object.class, renderer);
    table.setDefaultRenderer(Double.class, renderer);
    table.setDefaultRenderer(BigDecimal.class, renderer);
    return table;
}

/**
 * Fa ordinare per valore numerico le colonne indicate, anche se il model le dichiara {@code Object} (quindi di
 * default ordinate come testo, "10" prima di "9"): i valori sono {@code BigDecimal}, oppure stringhe come le
 * quantita'. I valori non numerici o vuoti vanno in coda all'ordinamento crescente. Va chiamato dopo che la tabella ha
 * il suo {@code TableRowSorter}; senza, non fa nulla.
 */
public static void Tabelle_OrdinamentoNumerico(JTable table, int... colonneModel) {
    if (!(table.getRowSorter() instanceof TableRowSorter)) return;
    TableRowSorter<?> sorter = (TableRowSorter<?>) table.getRowSorter();
    java.util.Comparator<Object> numerico = (a, b) -> {
        BigDecimal x = ComeNumero(a);
        BigDecimal y = ComeNumero(b);
        if (x == null || y == null) {
            return x == y ? 0 : (x == null ? 1 : -1);
        }
        return x.compareTo(y);
    };
    for (int c : colonneModel) {
        sorter.setComparator(c, numerico);
    }
}

private static BigDecimal ComeNumero(Object o) {
    if (o instanceof BigDecimal) return (BigDecimal) o;
    if (o instanceof Number) return new BigDecimal(o.toString());
    if (o == null || !Funzioni_isNumericLocale(o.toString())) return null;
    return new BigDecimal(o.toString().trim());
}

/** @return {@code true} se {@code s} è un numero interpretabile da {@link BigDecimal}. */
private static boolean Funzioni_isNumericLocale(String s) {
    if (s == null || s.isBlank()) return false;
    try {
        new BigDecimal(s.trim());
        return true;
    } catch (NumberFormatException ex) {
        return false;
    }
}



/**
 * @param table tabella da cui leggere la selezione
 * @return l'indice (nel model, non nella vista) della riga attualmente selezionata, oppure {@code -1} se nessuna riga è selezionata
 */
public static int Funzioni_getRigaSelezionata(JTable table) {
    int viewRow = table.getSelectedRow();
    if (viewRow == -1) {
        return -1; // Nessuna riga selezionata
    }
    return table.convertRowIndexToModel(viewRow);
}

/**
 * @param table tabella da cui leggere la selezione
 * @return gli indici (nel model, non nella vista) delle righe attualmente selezionate
 */
public static int[] Funzioni_getRigheSelezionate(JTable table) {
    int[] viewRows = table.getSelectedRows();
    int[] modelRows = new int[viewRows.length];

    for (int i = 0; i < viewRows.length; i++) {
        modelRows[i] = table.convertRowIndexToModel(viewRows[i]);
    }

    return modelRows;
}
       
           /**
            * Applica alla tabella un renderer che alterna lo sfondo delle righe (in base al tema) e colora in
            * rosso il testo di una riga se una delle colonne 2, 4 o 15 contiene la parola "error".
            * @param table la tabella a cui applicare il renderer
            * @return la stessa tabella passata, con il renderer applicato
            */
           public static JTable ColoraTabellaEvidenzaRigheErrore(final JTable table) {
      //  bg=grigioChiaro;
     //   Data="";

     //System.out.println("test");

     

        table.setDefaultRenderer(Object.class, new CellaConRipiegoFont() {
            @Override
            
            public Component getTableCellRendererComponent(JTable table,
                    Object value, boolean isSelected, boolean hasFocus, int row, int col) {
                
             
        Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, col);


                    Color bg; 
        Color fore;
        if (Principale.tema.equalsIgnoreCase("Scuro")){
            bg= (row % 2 == 0  ? grigio : grigioScuro);
            fore=Color.lightGray;
        }
            else 
        {
            bg= (row % 2 == 0  ? grigioChiaro : bianco);
            fore=Color.BLACK;
        }
 
            if (isSelected) {

                    c.setBackground(Tabelle.SfondoSelezione(row));
                    c.revalidate();
                }else if (table.getModel().getColumnCount()>1 && table.getModel().getValueAt(row, 2).toString().toLowerCase().contains("error")) {
                    setForeground(rosso);
                  c.setBackground(bg);
                }else if (table.getModel().getColumnCount()>3 && table.getModel().getValueAt(row, 4).toString().toLowerCase().contains("error")) {
                    setForeground(rosso);
                  c.setBackground(bg);
                }else if (table.getModel().getColumnCount()>11 && table.getModel().getValueAt(row, 15).toString().toLowerCase().contains("error")) {          
                    setForeground(rosso);
                  c.setBackground(bg);                
                }
                 
                else {
                  //  bg = (row % 2 == 0 ? grigioChiaro : bianco);
                  setForeground(fore);
                  c.setBackground(bg);
                  
                  

                }

              // riga=row;
                return this;
            }
        });
        return table;
    }     
       
       
       
       
       
       
       
       
    /**
     * Riporta tutte le righe della tabella all'altezza uniforme, eliminando le altezze per riga
     * impostate da {@link #updateRowHeights}. Da chiamare dopo aver svuotato il modello e prima di
     * riempirlo con {@code addRow}: con un {@code RowSorter} installato, finch&eacute; restano altezze per
     * riga JTable le ricopia tutte a ogni riga aggiunta, e il riempimento diventa quadratico
     * (3.000 righe quasi un secondo, 6.000 righe quattro secondi).
     * @param table la tabella appena svuotata
     */
    public static void AzzeraAltezzeRighe(JTable table) {
        table.setRowHeight(table.getRowHeight());
    }

       /**
        * Adatta l'altezza di ogni riga della tabella al contenuto renderizzato più alto tra tutte le sue colonne
        * (utile per celle multi-riga o con font/icone di dimensione variabile).
        * @param table la tabella di cui ricalcolare le altezze delle righe
        */
       public static void updateRowHeights(JTable table)
{
    for (int row = 0; row < table.getRowCount(); row++)
    {
        int rowHeight = table.getRowHeight();

        for (int column = 0; column < table.getColumnCount(); column++)
        {
            Component comp = table.prepareRenderer(table.getCellRenderer(row, column), row, column);
            rowHeight = Math.max(rowHeight, comp.getPreferredSize().height);
        }

        table.setRowHeight(row, rowHeight);
    }
}
       
       
    
 
    
    /**
     * Calcola in background (thread separato) la somma dei valori numerici di ogni colonna attualmente
     * visibile nella tabella (rispettando l'eventuale filtro/ordinamento) e la memorizza in {@link #SommaColonne}
     * per essere mostrata nell'header. Usa un contatore di versione per tabella così che, se viene richiesto un
     * nuovo calcolo prima che il precedente termini, solo il risultato del calcolo più recente venga applicato.
     * @param table la tabella di cui calcolare le somme delle colonne
     */
    public static void Tabelle_getSommeColonne(JTable table) {
    SwingUtilities.invokeLater(() -> {
        int rowCount = table.getRowCount();
        TableModel model = table.getModel();
        int colCount = model.getColumnCount();
        TableRowSorter<?> sorter = (table.getRowSorter() instanceof TableRowSorter)
            ? (TableRowSorter<?>) table.getRowSorter()
            : null;

        int[] visibleRows = new int[rowCount];
        for (int i = 0; i < rowCount; i++) {
            visibleRows[i] = (sorter != null) ? sorter.convertRowIndexToModel(i) : i;
        }

        // ✅ Prendi o crea il contatore versione per la tabella
        AtomicInteger versione = versioniSomma.computeIfAbsent(table, t -> new AtomicInteger());
        int versioneCorrente = versione.incrementAndGet();

        new Thread(() -> {
            Map<Integer, String> valori = CalcolaSomme(model, colCount, visibleRows,
                    table.getClientProperty("ColonneSenzaSomma"), table.getClientProperty("QtaPerToken"),
                    () -> versione.get() != versioneCorrente);
            //Se nel frattempo è partito un ricalcolo più recente per questa tabella, questo lavoro è già superato
            if (valori == null) {
                return;
            }

            // ✅ Solo il thread più recente per quella tabella aggiorna
            SwingUtilities.invokeLater(() -> {
                AtomicInteger attuale = versioniSomma.get(table);
                if (attuale != null && attuale.get() == versioneCorrente) {
                        SommaColonne.put(table, valori);
                    AdattaAltezzaIntestazione(table);
                    table.getTableHeader().repaint();
                }
            });
        }).start();
    });
}

    /**
     * Fa stare nell'intestazione la riga "Somma" sotto il titolo, che il renderer aggiunge solo quando il calcolo asincrono
     * finisce: l'altezza decisa prima di quel momento non la conteneva e la riga risultava tagliata. La fa <b>solo crescere</b>,
     * fino a quanto serve alla colonna con somma più alta: le altezze già tarate a mano restano, e una tabella con i titoli su
     * più righe non va ritarata una per una. Vale anche per l'altezza automatica: Swing la ricava dalla <b>sola prima
     * colonna</b> (ottimizzazione di {@code BasicTableHeaderUI}), quindi una somma su un'altra colonna non la alzerebbe mai.
     * Costo: un passaggio del renderer sulle sole colonne con una somma, la stessa cosa che si paga a ogni ridisegno.
     * Da chiamare sull'EDT dopo aver scritto la somma in {@link #SommaColonne}.
     */
    static void AdattaAltezzaIntestazione(JTable table) {
        JTableHeader header = table.getTableHeader();
        Map<Integer, String> valori = SommaColonne.get(table);
        if (header == null || valori == null) {
            return;
        }
        TableCellRenderer renderer = header.getDefaultRenderer();
        int serve = 0;
        for (int v = 0; v < table.getColumnCount(); v++) {
            javax.swing.table.TableColumn colonna = table.getColumnModel().getColumn(v);
            //le colonne nascoste (larghezza massima zero) non si vedono: la loro somma non deve alzare l'intestazione
            if (colonna.getMaxWidth() == 0) {
                continue;
            }
            String somma = valori.get(colonna.getModelIndex());
            if (somma == null || somma.isBlank()) {
                continue;
            }
            Component c = renderer.getTableCellRendererComponent(table, colonna.getHeaderValue(), false, false, -1, v);
            serve = Math.max(serve, c.getPreferredSize().height);
        }
        if (serve == 0) {
            return;
        }
        //Il confronto è con l'altezza che l'intestazione ha davvero a video: con altezza automatica la preferita, ricalcolata
        //adesso, contiene già la somma mentre il layout è ancora quello di prima. Mai disposta (altezza 0): vale la preferita
        Dimension attuale = header.getPreferredSize();
        int disegnata = header.getHeight() > 0 ? header.getHeight() : attuale.height;
        if (serve > disegnata) {
            header.setPreferredSize(new Dimension(attuale.width, serve));
            header.revalidate();
        }
    }

    /**
     * Somma le colonne di una tabella, sulle sole righe indicate (le visibili, nell'indice del modello). Gira sul
     * thread di {@link #Tabelle_getSommeColonne}; separato da quello perché non tocca nessun componente Swing.
     * <ul>
     * <li>{@code senzaSomma}: insieme degli indici di colonna (proprietà "ColonneSenzaSomma") che non hanno una somma
     * sensata (prezzi, costi unitari, saldi progressivi): non hanno voce nel risultato;</li>
     * <li>{@code qtaPerToken}: mappa colonna quantità -> colonna della moneta (proprietà "QtaPerToken"). Una quantità
     * si somma solo se tutte le righe con quantità diversa da zero sono dello stesso token, altrimenti la somma è
     * vuota: BTC più EUR più USDC non è una quantità.</li>
     * </ul>
     * Il risultato non è arrotondato a due decimali: la somma di quantità piccole (0,1099 BTC) comparirebbe come 0,11,
     * o come vuota se sotto 0,005. Gli importi in euro hanno già due decimali e restano a due.
     *
     * @param superato vero quando è partito un ricalcolo più recente: il controllo è per colonna (le celle sono milioni,
     * le colonne poche decine), e in quel caso non si scrive nulla
     * @return colonna del modello -> testo della somma (vuoto se zero), oppure {@code null} se il calcolo è superato
     */
    static Map<Integer, String> CalcolaSomme(TableModel model, int colCount, int[] righe, Object senzaSomma,
            Object qtaPerToken, java.util.function.BooleanSupplier superato) {
        Map<Integer, String> valori = new HashMap<>();
        java.text.DecimalFormatSymbols simboli = new java.text.DecimalFormatSymbols(java.util.Locale.ITALY);
        simboli.setGroupingSeparator('.');
        simboli.setDecimalSeparator(',');
        //almeno due decimali (importi), fino a otto (quantità)
        java.text.DecimalFormat formato = new java.text.DecimalFormat("#,##0.00######", simboli);
        for (int col = 0; col < colCount; col++) {
            if (senzaSomma instanceof java.util.Set && ((java.util.Set<?>) senzaSomma).contains(col)) {
                continue;
            }
            if (superato.getAsBoolean()) {
                return null;
            }
            int colToken = -1;
            if (qtaPerToken instanceof Map<?, ?> m && m.get(col) instanceof Integer i) {
                colToken = i;
            }
            String token = null;
            boolean misto = false;
            BigDecimal somma = BigDecimal.ZERO;

            for (int modelRow : righe) {
                try {
                    //NumeroONull scarta le celle non numeriche senza costruire l'eccezione:
                    //la maggior parte delle colonne è testuale (date, ID, simboli, indirizzi)
                    BigDecimal val = Funzioni.NumeroONull(model.getValueAt(modelRow, col));
                    if (val == null) {
                        continue;
                    }
                    //le righe senza gamba (quantità vuota o zero) non dicono di che token sia la somma
                    if (colToken >= 0 && val.signum() != 0) {
                        Object cella = model.getValueAt(modelRow, colToken);
                        String moneta = cella == null ? "" : cella.toString();
                        if (token == null) {
                            token = moneta;
                        } else if (!token.equals(moneta)) {
                            misto = true;
                            break;
                        }
                    }
                    somma = somma.add(val);
                } catch (IndexOutOfBoundsException ignored) {
                }
            }

            BigDecimal arrotondata = somma.setScale(8, RoundingMode.HALF_UP);
            valori.put(col, misto || arrotondata.signum() == 0 ? "" : formato.format(arrotondata));
        }
        return valori;
    }
  



public static Map<String, String[]> Tabelle_getValoriUnivociColonnaConVisibilita(
        JTable table, int viewColIndex) {
    return ValoriUnivociColonna(table, table.convertColumnIndexToModel(viewColIndex));
}

    /**
     * Client property {@code Map<Integer, Integer>}: l'intestazione di una colonna del model che ne filtra un'altra, finché l'altra non è in
     * vista. Con la quantità e la moneta disegnate insieme il tasto destro propone le monete, non le quantità.
     */
    public static final String PROP_FILTRO_SU_ALTRA_COLONNA = "FiltroSuAltraColonna";

    /** La colonna del model che si filtra dall'intestazione di {@code modelCol}. */
    static int ColonnaDaFiltrare(JTable table, int modelCol) {
        if (!(table.getClientProperty(PROP_FILTRO_SU_ALTRA_COLONNA) instanceof Map<?, ?> m) || !(m.get(modelCol) instanceof Integer altra)) return modelCol;
        return table.convertColumnIndexToView(altra) < 0 ? altra : modelCol;
    }

/** Come {@link #Tabelle_getValoriUnivociColonnaConVisibilita}, con la colonna del <b>model</b>: vale anche per una che non è in vista. */
static Map<String, String[]> ValoriUnivociColonna(JTable table, int modelColIndex) {

    Map<String, String[]> valori = new TreeMap<>();

    DefaultTableModel model = (DefaultTableModel) table.getModel();
    int rowCount = model.getRowCount();

    Map<Integer, RowFilter<DefaultTableModel, Integer>> filters = tableFilters.getOrDefault(table, Map.of());

    boolean hasFilterOnCurrentColumn = filters.containsKey(modelColIndex);

    RowSorter<? extends TableModel> sorter = table.getRowSorter();
    if (sorter == null) {
        // Se non c’è sorter considera tutte le righe visibili
        // (valori visibili = tutte le righe)
        for (int row = 0; row < rowCount; row++) {
            Object valObj = model.getValueAt(row, modelColIndex);
            String val = valObj != null ? valObj.toString() : "";
            valori.put(val, new String[]{val, "1"});
        }
        return valori;
    }

    // Ottengo l’insieme di righe visibili col filtro completo (filtro su tutta la tabella)
    Set<Integer> visibleRows = new HashSet<>();
    int visibleRowCount = sorter.getViewRowCount();
    for (int i = 0; i < visibleRowCount; i++) {
        visibleRows.add(sorter.convertRowIndexToModel(i));
    }

    if (!hasFilterOnCurrentColumn) {
        // Se non c’è filtro sulla colonna, mostro solo i valori delle righe visibili
        for (Integer modelRow : visibleRows) {
            Object valObj = model.getValueAt(modelRow, modelColIndex);
            String val = valObj != null ? valObj.toString() : "";
            valori.put(val, new String[]{val, "1"});
        }
        return valori;
    }

    // Se c’è filtro sulla colonna:

    // 1) Ricavo filtro senza quello sulla colonna
    List<RowFilter<DefaultTableModel, Integer>> filtersExcludingCurrent = filters.entrySet().stream()
            .filter(e -> e.getKey() != modelColIndex)
            .map(Map.Entry::getValue)
            .toList();

    RowFilter<DefaultTableModel, Integer> combinedFilterExcludingCurrent = null;
    if (!filtersExcludingCurrent.isEmpty()) {
        combinedFilterExcludingCurrent = RowFilter.andFilter(filtersExcludingCurrent);
    }

    TableRowSorter<DefaultTableModel> tempSorter = new TableRowSorter<>(model);
    tempSorter.setRowFilter(combinedFilterExcludingCurrent);

    // Ottengo righe visibili senza il filtro sulla colonna
    Set<Integer> rowsVisibleWithoutCurrentFilter = new HashSet<>();
    int tempVisibleCount = tempSorter.getViewRowCount();
    for (int i = 0; i < tempVisibleCount; i++) {
        rowsVisibleWithoutCurrentFilter.add(tempSorter.convertRowIndexToModel(i));
    }

    // Ora scorro tutte le righe del modello
    for (int row = 0; row < rowCount; row++) {
        Object valObj = model.getValueAt(row, modelColIndex);
        String val = valObj != null ? valObj.toString() : "";

        boolean isVisibleNow = visibleRows.contains(row);
        boolean isVisibleWithoutFilter = rowsVisibleWithoutCurrentFilter.contains(row);

        if (isVisibleNow) {
            // Righe visibili col filtro completo, checkbox spuntato
            valori.put(val, new String[]{val, "1"});
        } else if (isVisibleWithoutFilter) {
            // Righe non visibili col filtro completo ma visibili senza filtro sulla colonna
            // checkbox NON spuntato, valore mostrato perché influenzabile
            valori.put(val, valori.getOrDefault(val, new String[]{val, "0"}));
        }
        // Se non è visibile ne con ne senza filtro sulla colonna, non lo aggiungo (non influenzabile)
    }

    return valori;
}








public static TableCellRenderer Tabelle_creaNuovoHeaderRenderer(
        JTable table,
        Map<Integer, RowFilter<DefaultTableModel, Integer>> activeFilters,
        Icon filterIcon) {

    TableCellRenderer defaultRenderer = table.getTableHeader().getDefaultRenderer();

    return (tbl, value, isSelected, hasFocus, row, col) -> {
        JLabel label = (JLabel) defaultRenderer.getTableCellRendererComponent(tbl, value, isSelected, hasFocus, row, col);
        int modelCol = tbl.convertColumnIndexToModel(col);

        // ICONE
        Icon sortIcon = null;
        if (tbl.getRowSorter() != null) {
            List<? extends RowSorter.SortKey> sortKeys = tbl.getRowSorter().getSortKeys();
            if (!sortKeys.isEmpty()) {
                RowSorter.SortKey primarySortKey = sortKeys.get(0);
                if (primarySortKey.getColumn() == modelCol) {
                    sortIcon = UIManager.getIcon(primarySortKey.getSortOrder() == SortOrder.ASCENDING
                            ? "Table.ascendingSortIcon"
                            : "Table.descendingSortIcon");
                }
            }
        }

        if (activeFilters != null && (activeFilters.containsKey(modelCol) || activeFilters.containsKey(ColonnaDaFiltrare(tbl, modelCol)))) {
            label.setIcon(new MultiSelectPopUp_CombinedIcon(sortIcon, filterIcon));
        } else {
            label.setIcon(sortIcon);
        }

        // Recupera la somma dalla mappa globale
        Map<Integer, String> colSums = SommaColonne.get(table);
        String somma = (colSums != null) ? colSums.get(modelCol) : null;

        // Testo header: quello della colonna se impostato (di norma e' il nome del model; la colonna di confronto
        // di "Giacenze a data" lo cambia fra Blockchain e il nome dell'exchange), altrimenti il nome del model
        Object intestazione = table.getColumnModel().getColumn(col).getHeaderValue();
        String titolo = intestazione instanceof String t && !t.isBlank() ? t : table.getColumnName(col);

        if (somma != null&&!somma.isBlank()) {
            if (!titolo.toLowerCase().startsWith("<html>")) {
                titolo = "<html>" + titolo + "<br><small style='color:gray'>Somma: " + somma + "</small></html>";
            } else {
                        
                int fine = titolo.toLowerCase().lastIndexOf("</html>");
                if (fine > 0) {
                    titolo = titolo.substring(0, fine) + "<br><small style='color:gray'>Somma: " + somma + "</small>" + titolo.substring(fine);
                } else {
                    titolo += "<br><small style='color:gray'>Somma: " + somma + "</small>";
                }
            }
        }

        label.setText(titolo);
        label.setHorizontalAlignment(JLabel.CENTER);
        //label.setFont(label.getFont().deriveFont(java.awt.Font.BOLD));
        label.setFont(label.getFont().deriveFont(java.awt.Font.PLAIN));
        //label.setToolTipText("Tasto destro x filtrare " + Jsoup.parse(tbl.getColumnName(col)).text());
        label.setToolTipText("Tasto destro x filtrare \n\n" + htmlToTextWithLineBreaks(label.getText().replace("Somma:", "<br>Somma:")));
        //La descrizione della colonna (TooltipHeaderColonne) va nel suggerimento del renderer: quello dell'intestazione lo coprirebbe
        if (tbl.getClientProperty(PROP_TOOLTIP_COLONNE) instanceof String[] Descrizioni) {
            int mc = tbl.convertColumnIndexToModel(col);
            if (mc >= 0 && mc < Descrizioni.length && Descrizioni[mc] != null) label.setToolTipText("<html>"
                    + Principale_FiltriMovimenti.EscapeHtml(Descrizioni[mc]) + "<br><br>Tasto destro per filtrare</html>");
        }

        return label;
    };
}


/**
 * Converte un frammento HTML in testo semplice, trasformando i tag {@code <br>} in ritorni a capo e
 * scartando ogni altro markup.
 * @param html markup HTML da convertire
 * @return il testo semplice risultante, senza spazi iniziali/finali
 */
public static String htmlToTextWithLineBreaks(String html) {
    Document doc = Jsoup.parse(html);
    StringBuilder sb = new StringBuilder();
    for (Node node : doc.body().childNodes()) {
        processNode(node, sb);
    }
    return sb.toString().trim();
}

private static void processNode(Node node, StringBuilder sb) {
    if (node instanceof TextNode) {
        sb.append(((TextNode) node).text());
    } else if (node.nodeName().equals("br")) {
        sb.append("\n");
    } else {
        for (Node child : node.childNodes()) {
            processNode(child, sb);
        }
    }
}

 
 /**
  * Applica all'header della tabella il renderer completo (grassetto+centrato, icone di ordinamento e filtro),
  * inizializzando la mappa dei filtri attivi per questa tabella in {@link #tableFilters} se non già presente.
  * Da chiamare nel costruttore, dopo {@code initComponents()}, per le tabelle che useranno anche
  * {@link #Tabelle_FiltroColonne}.
  * @param table la tabella su cui inizializzare l'header
  */
 public static void Tabelle_InizializzaHeader(JTable table) {
    ImageIcon originalIco = new javax.swing.ImageIcon(Principale.class.getResource("/Images/24_Imbuto.png"));
    //Image image = Icone.svgImbuto.getImage();  // Ottiene l'immagine interna
   // ImageIcon originalIco = new ImageIcon(image);  // Converte in ImageIcon
   //  ImageIcon originalIco = Icone.Imbuto;
    //ImageIcon originalIco = new javax.swing.ImageIcon(getClass().getResource("/Images/24_Imbuto.png"));
    //Va adattata al tema PRIMA di rimpicciolirla: lo scaling produce un ImageIcon senza descrizione,
    //e la descrizione è l'unica cosa da cui Icone.Adatta capisce di quale file si tratta
    ImageIcon iconaTema = (ImageIcon) Icone.Adatta(originalIco);
    Image scaledImag = iconaTema.getImage().getScaledInstance(12, 12, Image.SCALE_SMOOTH);
    Icon filterIco = new ImageIcon(scaledImag);
    Map<Integer, RowFilter<DefaultTableModel, Integer>> activeFilters = tableFilters.computeIfAbsent(table, k -> new HashMap<>());
    table.getTableHeader().setDefaultRenderer(Tabelle.Tabelle_creaNuovoHeaderRenderer(table, activeFilters, filterIco));
    PreparaDate(table);
}

/**
 * Applica all'header della tabella un renderer leggero (solo centrato) senza le icone di ordinamento/filtro,
 * per le tabelle che non supportano il filtro colonne.
 * @param table la tabella su cui applicare il renderer
 */
public static void Tabelle_ApplicaHeaderBoldCentrato(JTable table) {
    PreparaDate(table);
    TableCellRenderer defaultRenderer = table.getTableHeader().getDefaultRenderer();
    table.getTableHeader().setDefaultRenderer((tbl, value, isSelected, hasFocus, row, col) -> {
        JLabel label = (JLabel) defaultRenderer.getTableCellRendererComponent(tbl, value, isSelected, hasFocus, row, col);
        label.setHorizontalAlignment(JLabel.CENTER);
        //label.setFont(label.getFont().deriveFont(java.awt.Font.BOLD));
        label.setFont(label.getFont().deriveFont(java.awt.Font.PLAIN));
        return label;
    });
}

     /**
      * Applica al sorter della tabella la combinazione (AND logico) dei filtri per colonna già attivi
      * (in {@link #tableFilters}) più, se non vuoto, un filtro globale che verifica se una qualsiasi colonna
      * della riga contiene il testo indicato (case-insensitive). Ricalcola infine le somme colonna.
      * @param table la tabella a cui applicare il filtro combinato
      * @param sorter il sorter della tabella su cui impostare il filtro
      * @param globalFilterText testo del filtro globale, oppure {@code null}/vuoto per non applicarne uno
      */
     public static void Tabelle_applyCombinedFilter(JTable table, TableRowSorter<DefaultTableModel> sorter, String globalFilterText) {
    List<RowFilter<DefaultTableModel, Integer>> combinedFilters = FiltriCombinati(table, globalFilterText, null);

    if (combinedFilters.isEmpty()) {
        sorter.setRowFilter(null);
    } else {
        sorter.setRowFilter(RowFilter.andFilter(combinedFilters));
    }
    //nel caso sia la tabella principale filtro le plusvalenze
    //if (table.equals(TransazioniCryptoTabella))TransazioniCrypto_CalcolaPlusvalenzeFiltrate();
    Tabelle.Tabelle_getSommeColonne(table);
   // System.out.println("Apply filter "+table);
}

    /**
     * I filtri attivi su una tabella: quelli per colonna, quelli di riga con una chiave negativa e la ricerca nel testo.
     * @param senza la chiave di un filtro da lasciare fuori, {@code null} per averli tutti
     */
    private static List<RowFilter<DefaultTableModel, Integer>> FiltriCombinati(JTable table, String globalFilterText, Integer senza) {
    Map<Integer, RowFilter<DefaultTableModel, Integer>> filters = tableFilters.getOrDefault(table, Map.of());

    List<RowFilter<DefaultTableModel, Integer>> combinedFilters = new ArrayList<>();
    for (Map.Entry<Integer, RowFilter<DefaultTableModel, Integer>> e : filters.entrySet()) if (!e.getKey().equals(senza)) combinedFilters.add(e.getValue());

    if (globalFilterText != null && !globalFilterText.isEmpty()) {
        //Una tabella con colonne di servizio nascoste (chiave, ID) dichiara in quali colonne del model si cerca
        final int[] colonneRicerca = table.getClientProperty(PROP_COLONNE_RICERCA) instanceof int[] cr ? cr : null;
        final String cercato = globalFilterText.toLowerCase();
        RowFilter<DefaultTableModel, Integer> globalFilter = new RowFilter<>() {
            /** @return {@code true} se una qualsiasi colonna della riga (o delle sole colonne di ricerca) contiene (case-insensitive) il testo del filtro globale */
            @Override
            public boolean include(RowFilter.Entry<? extends DefaultTableModel, ? extends Integer> entry) {
                int n = colonneRicerca == null ? entry.getValueCount() : colonneRicerca.length;
                for (int k = 0; k < n; k++) {
                    int i = colonneRicerca == null ? k : colonneRicerca[k];
                    Object value = entry.getValue(i);
                    if (value == null) continue;
                    String testo = value.toString();
                    if (testo.toLowerCase().contains(cercato) || NomiNFT.Contiene(testo, cercato)) return true;
                    //Una data si trova sia com'è nel model (2026-12-23) sia come si vede (23/12/2026)
                    String mostrato = FunzioniDate.DataItaliana(testo);
                    if (mostrato != testo && mostrato.contains(cercato)) return true;
                }
                return false;
            }
        };
        combinedFilters.add(globalFilter);
    }
    if (table.getClientProperty(PROP_RIGHE_NASCOSTE_DA) instanceof Map<?, ?> nascoste && !nascoste.isEmpty()) {
        List<RowFilter<DefaultTableModel, Integer>> altri = new ArrayList<>(combinedFilters);
        //Un filtro che sceglie fra le righe già composte (il riquadro) non decide se una riga sta dentro un'altra
        if (table.getClientProperty(PROP_FILTRO_DOPO) instanceof Integer dopo && !dopo.equals(senza)) altri.remove(filters.get(dopo));
        combinedFilters.add(new RowFilter<>() {
            @Override
            public boolean include(RowFilter.Entry<? extends DefaultTableModel, ? extends Integer> entry) {
                if (!(nascoste.get(entry.getIdentifier()) instanceof int[] righe)) return true;
                for (int r : righe) if (PassaTutti(altri, new VoceRiga(entry.getModel(), r))) return false;
                return true;
            }
        });
    }
    return combinedFilters;
}

    /**
     * Client property {@code Map<Integer, int[]>}: per una riga del model, le righe che ne mostrano già il contenuto. Finché una di loro passa gli altri filtri
     * la riga non si vede, altrimenti torna una riga come le altre (le commissioni di Transazioni Crypto, {@link Principale_CommissioniInRiga}).
     */
    static final String PROP_RIGHE_NASCOSTE_DA = "RigheNascosteDa";

    /** Client property {@code Integer}: la chiave in {@link #tableFilters} del filtro che sceglie fra le righe già composte. */
    static final String PROP_FILTRO_DOPO = "FiltroDopo";

    /** Una riga qualunque del model, per chiedere a un filtro se la mostrerebbe. */
    private static final class VoceRiga extends RowFilter.Entry<DefaultTableModel, Integer> {
        private final DefaultTableModel model;
        private final int riga;

        VoceRiga(DefaultTableModel model, int riga) {
            this.model = model;
            this.riga = riga;
        }

        @Override
        public DefaultTableModel getModel() {
            return model;
        }

        @Override
        public int getValueCount() {
            return model.getColumnCount();
        }

        @Override
        public Object getValue(int indice) {
            return model.getValueAt(riga, indice);
        }

        @Override
        public Integer getIdentifier() {
            return riga;
        }
    }

    private static boolean PassaTutti(List<RowFilter<DefaultTableModel, Integer>> filtri, VoceRiga voce) {
        for (RowFilter<DefaultTableModel, Integer> f : filtri) if (!f.include(voce)) return false;
        return true;
    }

    /**
     * Le righe del model che passano tutti i filtri tranne uno: serve a contare che cosa mostrerebbe quel filtro con un'altra scelta, senza
     * toccare la tabella.
     * @param senza la chiave del filtro da non considerare in {@link #tableFilters}
     */
    static List<Integer> RigheSenzaFiltro(JTable table, int senza, String testoRicerca) {
        DefaultTableModel model = (DefaultTableModel) table.getModel();
        List<RowFilter<DefaultTableModel, Integer>> filtri = FiltriCombinati(table, testoRicerca, senza);
        List<Integer> righe = new ArrayList<>();
        for (int r = 0; r < model.getRowCount(); r++) if (PassaTutti(filtri, new VoceRiga(model, r))) righe.add(r);
        return righe;
    }

    /**
     * Un filtro di riga che non è di una colonna (i riquadri di Transazioni Crypto): ha una chiave negativa, quindi nessuna intestazione si
     * accende. Non avvisa {@link #tableFiltersListener}: chi lo mette aggiorna da sé quello che serve.
     */
    static void Tabelle_ImpostaFiltroRiga(JTable table, int chiave, RowFilter<DefaultTableModel, Integer> filtro, String testoRicerca) {
        tableFilters.computeIfAbsent(table, k -> new HashMap<>()).put(chiave, filtro);
        RiapplicaSenzaAvviso(table, testoRicerca);
    }

    /** Toglie il filtro di riga con quella chiave, se c'è, e riapplica gli altri. */
    static void Tabelle_RimuoviFiltroRiga(JTable table, int chiave, String testoRicerca) {
        Map<Integer, RowFilter<DefaultTableModel, Integer>> filtri = tableFilters.get(table);
        if (filtri != null) filtri.remove(chiave);
        RiapplicaSenzaAvviso(table, testoRicerca);
    }

     
     




/**
 * Abilita il filtro colonne su una tabella: applica subito il filtro combinato corrente e, se non già fatto
 * in precedenza per questa tabella (tracciato in {@link #tabelleConFiltroColonne}), installa il click destro
 * sull'header per aprire il popup di selezione multipla dei valori di una colonna e filtrare di conseguenza.
 * Non riapplica il renderer dell'header (già impostato una volta da {@link #Tabelle_InizializzaHeader}).
 * @param table la tabella su cui abilitare il filtro colonne
 * @param filtro campo di testo del filtro globale (può essere {@code null})
 * @param popup popup di selezione multipla da usare per scegliere i valori da filtrare
 */
public static void Tabelle_FiltroColonne(JTable table, JTextField filtro, Tabelle_PopupSelezioneMultipla popup) {
    // Inizializza tableFilters se non esiste
    tableFilters.putIfAbsent(table, new HashMap<>());
    Map<Integer, RowFilter<DefaultTableModel, Integer>> activeFilters = tableFilters.get(table);

    JTableHeader header = table.getTableHeader();

    DefaultTableModel model = (DefaultTableModel) table.getModel();
    TableRowSorter<DefaultTableModel> sorter;

    if (table.getRowSorter() instanceof TableRowSorter) {
        sorter = (TableRowSorter<DefaultTableModel>) table.getRowSorter();
    } else {
        sorter = new TableRowSorter<>(model);
        table.setRowSorter(sorter);
    }

    String filtrot = (filtro != null) ? filtro.getText() : "";
    Tabelle.Tabelle_applyCombinedFilter(table, sorter, filtrot);

    // Evita di aggiungere il listener più volte
    if (!tabelleConFiltroColonne.contains(table)) {

        header.addMouseListener(new MouseAdapter() {
            /** @return un nome fisso, usato solo per riconoscere/loggare questo listener */
            @Override
            public String toString() {
                return "FiltroColonneMouseListener";
            }

            /** Apre, al click destro sull'header, il popup di selezione multipla dei valori della colonna cliccata. */
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getButton() == MouseEvent.BUTTON3) { // Tasto destro
                    header.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

                    int col = table.columnAtPoint(e.getPoint());
                    if (col >= 0) {
                        int modelCol = ColonnaDaFiltrare(table, table.convertColumnIndexToModel(col));
                        Map<String, String[]> mappa = ValoriUnivociColonna(table, modelCol);
                        List<String[]> valori = new ArrayList<>(mappa.values());
                        popup.updateOptions(valori, EtichettaFiltroColonna(table, modelCol));

                        popup.setApplyAction(() -> {
                            List<String> selected = popup.getSelectedOptions();
                            if (selected.isEmpty() || selected.size() == mappa.size()) {
                                activeFilters.remove(modelCol);
                            } else {
                                activeFilters.put(modelCol, new FiltroValori(modelCol, selected));
                            }

                            String filtrot = (filtro != null) ? filtro.getText() : "";
                            Tabelle.Tabelle_applyCombinedFilter(table, sorter, filtrot);
                            popup.AzzeraTestoRicerca();
                            header.repaint();
                            popup.hide();
                            NotificaFiltriColonna(table);
                        });

                        popup.setCancelAction(() -> {
                            popup.AzzeraTestoRicerca();
                            popup.hide();
                        });

                        Rectangle headerRect = header.getHeaderRect(col);
                        Point headerLoc = header.getLocationOnScreen();

                        int popupX = headerLoc.x + headerRect.x;
                        int popupY = headerLoc.y + headerRect.height;

                        Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
                        Dimension popupSize = popup.getPreferredSize();

                        if (popupX + popupSize.width > screenSize.width) {
                            popupX = Math.max(screenSize.width - popupSize.width, 0);
                        }

                        popup.showAt(popupX, popupY);
                    }

                    header.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                }
            }
        });

        // Segna che la tabella ha già il listener
        tabelleConFiltroColonne.add(table);
    }
}
   
     
     
    /** Client property {@code int[]}: le colonne del <b>model</b> in cui cerca il filtro di testo globale (default: tutte). */
    public static final String PROP_COLONNE_RICERCA = "ColonneRicerca";

    private static final String PROP_ETICHETTE_FILTRO = "EtichetteFiltroColonna";

    /**
     * Fa mostrare al popup del filtro di una colonna un testo diverso dal valore della cella (l'alias di un
     * gruppo wallet al posto di "Wallet 101"). Il filtro continua a lavorare sul valore, che e' quello nel model.
     *
     * @param table la tabella
     * @param modelCol indice di <b>model</b> della colonna
     * @param etichetta valore della cella → testo mostrato nel popup
     */
    @SuppressWarnings("unchecked")
    public static void Tabelle_ImpostaEtichettaFiltro(JTable table, int modelCol,
            java.util.function.Function<String, String> etichetta) {
        Object m = table.getClientProperty(PROP_ETICHETTE_FILTRO);
        if (m == null) {
            m = new HashMap<Integer, java.util.function.Function<String, String>>();
            table.putClientProperty(PROP_ETICHETTE_FILTRO, m);
        }
        ((Map<Integer, java.util.function.Function<String, String>>) m).put(modelCol, etichetta);
    }

    @SuppressWarnings("unchecked")
    static java.util.function.Function<String, String> EtichettaFiltroColonna(JTable table, int modelCol) {
        Object m = table.getClientProperty(PROP_ETICHETTE_FILTRO);
        java.util.function.Function<String, String> e = m == null ? null
                : ((Map<Integer, java.util.function.Function<String, String>>) m).get(modelCol);
        if (e != null) return e;
        boolean soloMonete = table.getClientProperty(PROP_COLONNA_NFT) instanceof Integer c && c == modelCol;
        return v -> TestoCella(soloMonete ? NomiNFT.InMoneta(v) : NomiNFT.InCella(v), v);
    }

    /**
     * Il filtro per colonna "il valore della cella è uno di questi": quello che il popup dell'header
     * costruisce con la selezione multipla, e che {@link #Tabelle_ImpostaFiltroColonna} costruisce da un
     * valore solo.
     *
     * <p>&Egrave; una classe e non un {@link RowFilter} anonimo perch&eacute; chi mostra i filtri attivi (la
     * scheda "Filtri" dei movimenti) deve poter leggere <b>quali</b> valori sono stati scelti: i filtri
     * vivono solo in {@link #tableFilters}, e un secondo posto dove ricordare i valori verrebbe
     * sovrascritto a ogni ricostruzione dei filtri.
     */
    public static final class FiltroValori extends RowFilter<DefaultTableModel, Integer> {
        private final int colonna;
        private final Set<String> valori;

        /**
         * @param colonna indice di <b>model</b> della colonna filtrata
         * @param valori i valori ammessi, confrontati con il testo della cella; l'ordine si conserva
         */
        public FiltroValori(int colonna, java.util.Collection<String> valori) {
            this.colonna = colonna;
            this.valori = new LinkedHashSet<>(valori);
        }

        /** @return l'indice di model della colonna filtrata */
        public int colonna() {
            return colonna;
        }

        /** @return i valori ammessi, nell'ordine in cui sono stati scelti */
        public List<String> valori() {
            return new ArrayList<>(valori);
        }

        /** @return {@code true} se il valore della colonna filtrata è tra quelli ammessi */
        @Override
        public boolean include(RowFilter.Entry<? extends DefaultTableModel, ? extends Integer> entry) {
            Object cellValue = entry.getValue(colonna);
            return valori.contains(cellValue != null ? cellValue.toString() : "");
        }
    }

    /**
     * Filtra una colonna su un insieme di valori, sostituendo l'eventuale filtro che la colonna aveva già
     * (non lo estende: chi vuole aggiungere valori passa l'unione). Riapplica il filtro combinato, ridisegna
     * l'header e avvisa chi si è registrato in {@link #tableFiltersListener}.
     *
     * @param table la tabella
     * @param modelCol indice di <b>model</b> della colonna
     * @param valori i valori ammessi; se vuoto il filtro della colonna viene tolto
     * @param testoRicerca testo del campo di ricerca libero, che resta in AND con i filtri di colonna
     */
    public static void Tabelle_ImpostaFiltroColonna(JTable table, int modelCol,
            java.util.Collection<String> valori, String testoRicerca) {
        Map<Integer, RowFilter<DefaultTableModel, Integer>> filtri =
                tableFilters.computeIfAbsent(table, k -> new HashMap<>());
        if (valori == null || valori.isEmpty()) {
            filtri.remove(modelCol);
        } else {
            filtri.put(modelCol, new FiltroValori(modelCol, valori));
        }
        RiapplicaFiltri(table, testoRicerca);
    }

    /**
     * Toglie il filtro di <b>una</b> colonna, lasciando gli altri e la ricerca libera.
     * @return {@code true} se la colonna aveva un filtro
     */
    public static boolean Tabelle_RimuoviFiltroColonna(JTable table, int modelCol, String testoRicerca) {
        Map<Integer, RowFilter<DefaultTableModel, Integer>> filtri = tableFilters.get(table);
        if (filtri == null || filtri.remove(modelCol) == null) return false;
        RiapplicaFiltri(table, testoRicerca);
        return true;
    }

    /** Riapplica il filtro combinato dopo che {@link #tableFilters} è cambiato, poi avvisa il listener. */
    private static void RiapplicaFiltri(JTable table, String testoRicerca) {
        RiapplicaSenzaAvviso(table, testoRicerca);
        NotificaFiltriColonna(table);
    }

    private static void RiapplicaSenzaAvviso(JTable table, String testoRicerca) {
        if (table.getRowSorter() instanceof TableRowSorter) {
            @SuppressWarnings("unchecked")
            TableRowSorter<DefaultTableModel> sorter = (TableRowSorter<DefaultTableModel>) table.getRowSorter();
            Tabelle_applyCombinedFilter(table, sorter, testoRicerca);
        }
        table.getTableHeader().repaint();
    }

    private static void NotificaFiltriColonna(JTable table) {
        Runnable r = tableFiltersListener.get(table);
        if (r != null) r.run();
    }

    /**
     * Rimuove tutti i filtri per colonna attivi su una tabella (svuotando la relativa mappa in
     * {@link #tableFilters}), azzera il {@link RowFilter} del sorter e forza il repaint dell'header per
     * togliere le eventuali icone/evidenziazioni residue.
     * @param table la tabella da cui rimuovere tutti i filtri
     */
    public static void Tabella_RimuoviFiltri(JTable table) {
        
    
    
    
    // Rimuovi tutti i filtri dalla mappa relativa a questa tabella
    Map<Integer, RowFilter<DefaultTableModel, Integer>> filters = tableFilters.get(table);
    if (filters != null) {
        filters.clear();
    }

    // Rimuovi colonne filtrate
    //if (filters.keySet()!=null){
    Set<Integer> filteredCols = filters.keySet();
    if (filteredCols != null) {
        filteredCols.clear();
    }

    // Rimuovi il filtro dal TableRowSorter della tabella
    RowSorter<?> rowSorter = table.getRowSorter();
    if (rowSorter instanceof TableRowSorter<?>) {
        ((TableRowSorter<?>) rowSorter).setRowFilter(null);
    }
    //table.setRowSorter(null);
    // Forza repaint dell'header per togliere icone o evidenziazioni
    table.getTableHeader().repaint();
    

//In teoria con queste 2 righe risolvo il tutto e non servono le righe sotto che ora commento
//tableFilters.putIfAbsent(table, new HashMap<>());
  //  Map<Integer, RowFilter<DefaultTableModel, Integer>> activeFilters = tableFilters.get(table);

  /*  table.setRowSorter(null);
    table.setRowSorter(new TableRowSorter<>(table.getModel()));*/
 //   tableFilters.put(table, activeFilters);
}

    /**
     * Svuota il modello di una tabella impostando direttamente il conteggio righe a zero (rapido).
     * @param modello il modello da svuotare
     */
    public static void Funzioni_PulisciTabella(DefaultTableModel modello) {
     /*   int z = modello.getRowCount();
        // System.out.println(modelProblemi.getRowCount());
        while (z != 0) {
            modello.removeRow(0);
            z = modello.getRowCount();
        }*/
        modello.setRowCount(0);
    }
    
            
     
    /**
     * Adatta l'altezza di <b>ogni</b> riga al contenuto : per ogni riga prende l'altezza preferita
     * massima fra le sue celle (interrogando i renderer effettivi) e la impone con
     * {@code setRowHeight(riga, h)}. Da richiamare dopo ogni ricostruzione del modello.
     *
     * <p>Va d'accordo con {@link WrapCellRenderer} : quel renderer manda a capo il testo lungo e
     * dichiara un'altezza preferita coerente con la larghezza <i>attuale</i> della colonna, quindi
     * l'altezza calcolata qui segue il testo mandato a capo.</p>
     *
     * @param table la tabella da sistemare (nessun effetto se {@code null} o senza righe)
     * @param altezzaMin altezza minima di riga in pixel (per non comprimere le righe corte)
     */
    public static void AdattaAltezzaRighe(JTable table, int altezzaMin) {
        if (table == null) {
            return;
        }
        int spazio = table.getIntercellSpacing() != null ? table.getIntercellSpacing().width : 0;
        for (int riga = 0; riga < table.getRowCount(); riga++) {
            int h = altezzaMin;
            for (int col = 0; col < table.getColumnCount(); col++) {
                TableCellRenderer r = table.getCellRenderer(riga, col);
                Component c = table.prepareRenderer(r, riga, col);
                // La larghezza a cui la cella viene davvero disegnata è quella della colonna meno lo
                // spazio fra celle : misurare qui a quella stessa larghezza dà l'altezza reale del
                // testo mandato a capo (vedi WrapCellRenderer).
                int larghezza = Math.max(10, table.getColumnModel().getColumn(col).getWidth() - spazio);
                c.setSize(larghezza, Short.MAX_VALUE);
                h = Math.max(h, c.getPreferredSize().height);
            }
            if (table.getRowHeight(riga) != h) {
                table.setRowHeight(riga, h);
            }
        }
    }

    /** {@link #AdattaAltezzaRighe(JTable, int)} con altezza minima pari a quella corrente della tabella. */
    public static void AdattaAltezzaRighe(JTable table) {
        AdattaAltezzaRighe(table, table == null ? 16 : table.getRowHeight());
    }

    /** Le descrizioni delle colonne di {@link #TooltipHeaderColonne}, lette anche dal renderer dell'intestazione con i filtri. */
    static final String PROP_TOOLTIP_COLONNE = "Tabelle.TooltipColonne";

    /**
     * Mostra un tooltip diverso su ciascuna intestazione di colonna : {@code tooltip[i]} è il testo
     * per la colonna <i>di modello</i> {@code i} ({@code null} o assente = nessun tooltip). Si
     * appoggia a un {@code MouseMotionListener} sull'header, quindi convive con qualunque renderer
     * dell'header già installato (es. {@link #Tabelle_ApplicaHeaderBoldCentrato}).
     */
    public static void TooltipHeaderColonne(JTable table, String... tooltip) {
        if (table == null || table.getTableHeader() == null || tooltip == null) {
            return;
        }
        table.putClientProperty(PROP_TOOLTIP_COLONNE, tooltip);
        final JTableHeader header = table.getTableHeader();
        header.addMouseMotionListener(new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                int vc = header.columnAtPoint(e.getPoint());
                if (vc < 0) {
                    header.setToolTipText(null);
                    return;
                }
                int mc = table.convertColumnIndexToModel(vc);
                header.setToolTipText(mc >= 0 && mc < tooltip.length ? tooltip[mc] : null);
            }
        });
    }

    /**
     * Renderer che manda a capo il testo lungo invece di troncarlo. Usa un {@link javax.swing.JTextArea}
     * con {@code lineWrap} attivo : va a capo alla larghezza <b>reale</b> della cella, non a una
     * larghezza stimata da un {@code <div style='width'>} HTML (che, se sbagliata anche di poco,
     * tagliava le righe — difetto osservato sulla colonna "Note"). Solo una piccola imbottitura
     * interna, così il testo non tocca il bordo della cella ; nessuna riga di separazione (il layout
     * resta quello standard delle altre tabelle). Da assegnare alle colonne di testo lungo prima di
     * {@link #AdattaAltezzaRighe(JTable, int)}.
     */
    public static class WrapCellRenderer extends javax.swing.JTextArea implements TableCellRenderer {

        private static final long serialVersionUID = 1L;

        private static final javax.swing.border.Border BORDO =
                javax.swing.BorderFactory.createEmptyBorder(2, 5, 2, 5);

        public WrapCellRenderer() {
            setLineWrap(true);
            setWrapStyleWord(true);
            setOpaque(true);
            setEditable(false);
            setFocusable(false);
            setBorder(BORDO);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                boolean hasFocus, int row, int column) {
            setFont(table.getFont());
            setText(value == null ? "" : FunzioniDate.DataItaliana(value.toString()));
            // Stesso motivo a righe alternate / colore di selezione delle altre colonne
            // (vedi Tabelle.ColoraTabellaSemplice), così la colonna non stona.
            if (table.isCellSelected(row, column)) {
                setBackground(SfondoSelezione(row));
            } else if (table.isRowSelected(row)) {
                setBackground(SfondoSelezione(row).brighter());
            } else {
                setBackground(SfondoRigaAlternata(row));
            }
            setForeground(isSelected ? table.getSelectionForeground() : table.getForeground());
            return this;
        }
    }

    public static class OptionEntry {
    public final String value;
    public boolean selected;

    public OptionEntry(String value) {
        this.value = value;
        this.selected = false;
    }
}
    

     


    
    public static class MultiSelectPopUp_CombinedIcon implements Icon {
    private final Icon sortIcon;
    private final Icon filterIcon;

    public MultiSelectPopUp_CombinedIcon(Icon sortIcon, Icon filterIcon) {
        // Se sortIcon è già un MultiSelectPopUp_CombinedIcon, estrai l'originale
        if (sortIcon instanceof MultiSelectPopUp_CombinedIcon) {
            MultiSelectPopUp_CombinedIcon ci = (MultiSelectPopUp_CombinedIcon) sortIcon;
            this.sortIcon = ci.sortIcon;
        } else {
            this.sortIcon = sortIcon;
        }
        this.filterIcon = filterIcon;
    }

    /** @return la somma delle larghezze delle due icone componenti (0 per quelle assenti) */
    @Override
    public int getIconWidth() {
        int w1 = sortIcon != null ? sortIcon.getIconWidth() : 0;
        int w2 = filterIcon != null ? filterIcon.getIconWidth() : 0;
        return w1 + w2;
    }

    /** @return la maggiore tra le altezze delle due icone componenti (0 per quelle assenti) */
    @Override
    public int getIconHeight() {
        int h1 = sortIcon != null ? sortIcon.getIconHeight() : 0;
        int h2 = filterIcon != null ? filterIcon.getIconHeight() : 0;
        return Math.max(h1, h2);
    }

    /** Disegna in sequenza l'icona di ordinamento e quella di filtro, affiancate orizzontalmente. */
    @Override
    public void paintIcon(Component c, Graphics g, int x, int y) {
        int xPos = x;
        if (sortIcon != null) {
            sortIcon.paintIcon(c, g, xPos, y);
            xPos += sortIcon.getIconWidth();
        }
        if (filterIcon != null) {
            filterIcon.paintIcon(c, g, xPos, y);
        }
    }
}


    
}
