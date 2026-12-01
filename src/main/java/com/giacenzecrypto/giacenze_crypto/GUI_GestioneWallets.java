/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/GUIForms/JFrame.java to edit this template
 */
package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale.MappaCryptoWallet;
import static com.giacenzecrypto.giacenze_crypto.Principale.Mappa_Wallet;
import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.icons.FlatSearchIcon;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JTable;
import javax.swing.RowFilter;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;
import javax.swing.table.TableModel;
import javax.swing.table.TableRowSorter;

/**
 * La finestra <i>Gestione Portafogli</i>: l'elenco dei wallet DeFi con una barra di azioni in alto. Le azioni sulla riga
 * selezionata (Scarica, Rimuovi, Altro) si accendono solo quando valgono, e le voci di <i>Altro</i> che non valgono per
 * il wallet scelto dicono perché. Si aggiunge un wallet da {@link GUI_AggiungiWallet}.
 * <p>Le regole senza Swing stanno in {@link GestioneWallets}. Le colonne 1 (indirizzo), 2 (rete) e 4 (blocco) del
 * modello le leggono le azioni e {@code Importazioni_Gestione} passa a {@link #AggiornaWallets} lo stesso formato
 * {@code wallet;blocco;rete}: la tabella le mostra in un altro ordine solo nella vista.
 *
 * @author luca.passelli
 */
public class GUI_GestioneWallets extends javax.swing.JDialog {

    private static final long serialVersionUID = 1L;

    public boolean TabellaDaAggiornare=false;

    /** Codice rete (come sta nei dati: {@code ARB}, {@code BTC}, …) → nome del file del logo */
    private Map<String, String> LoghiPerRete = Map.of();

    /** Numero di indirizzi di ogni wallet BTC multi-indirizzo, riletto a ogni {@link #PopolaTabella}. */
    private Map<String, Integer> IndirizziPerWalletBtc = Map.of();

    private TableRowSorter<TableModel> Ordinatore;

    /** {@link #PopolaTabella} sta riempiendo il modello: le righe aggiunte non sono scelte dell'utente da salvare. */
    private boolean Popolando;

    public GUI_GestioneWallets() {
        ImageIcon icon = new ImageIcon(VarStatiche.getPathRisorse()+"logo.png");
        this.setIconImage(icon.getImage());
        initComponents();
        Tabelle.Tabelle_ApplicaHeaderBoldCentrato(TabellaWallets);
        PreparaTabella();
        PreparaBarra();
        Icone.AdattaIconeAlTema(getContentPane());
        //Dopo l'adattamento al tema: l'icona del pulsante principale prende il colore del suo testo (bianca sul blu del tema Blu)
        Color testoPrincipale = UIManager.getColor("Button.default.foreground");
        if (testoPrincipale != null && Bottone_AggiungiWallet.getIcon() != null) {
            Bottone_AggiungiWallet.setIcon(IconaColorata(Bottone_AggiungiWallet.getIcon(), testoPrincipale));
        }
        //Niente Esc per chiudere: lo stesso tasto chiude il menu di Altro e la finestra si chiudeva insieme al menu
        setSize(1180, 620);
        setMinimumSize(new Dimension(820, 420));
        AggiornaStatoAzioni();
    }

    /** La stessa icona con ogni pixel non trasparente nel colore dato (le icone del programma sono monocromatiche). */
    private static Icon IconaColorata(Icon icona, Color colore) {
        BufferedImage img = new BufferedImage(icona.getIconWidth(), icona.getIconHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        icona.paintIcon(null, g, 0, 0);
        g.setComposite(AlphaComposite.SrcIn);
        g.setColor(colore);
        g.fillRect(0, 0, img.getWidth(), img.getHeight());
        g.dispose();
        return new ImageIcon(img);
    }

    /** Il pulsante principale, il campo di ricerca e il riepilogo. */
    private void PreparaBarra() {
        //Lo stesso aspetto del pulsante predefinito del tema (blu nel tema Blu), senza esserlo: Invio resta alla tabella
        Bottone_AggiungiWallet.putClientProperty(FlatClientProperties.STYLE,
                "background:$Button.default.background;foreground:$Button.default.foreground;"
                + "borderColor:$Button.default.borderColor;font:bold");
        TextField_Cerca.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Cerca indirizzo, rete o gruppo");
        TextField_Cerca.putClientProperty(FlatClientProperties.TEXT_FIELD_LEADING_ICON, new FlatSearchIcon());
        TextField_Cerca.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, true);
        TextField_Cerca.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                ApplicaRicerca();
            }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                ApplicaRicerca();
            }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                ApplicaRicerca();
            }
        });
    }

    /**
     * Ordine delle colonne nella vista, renderer, selezione per righe, menu col tasto destro.
     * <p>La vista mostra Escludi, Rete, Indirizzo, Gruppo, Ultimo movimento, Ultimo blocco, Note: il modello resta nell'ordine
     * di sempre ({@link GestioneWallets#COL_GRUPPO}...), e chi legge i valori passa da {@code getModel()}.
     */
    private void PreparaTabella() {
        TabellaWallets.setSelectionMode(javax.swing.ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        TabellaWallets.setRowSelectionAllowed(true);
        TabellaWallets.setColumnSelectionAllowed(false);
        Ordinatore = new TableRowSorter<>(TabellaWallets.getModel());
        TabellaWallets.setRowSorter(Ordinatore);
        //Escludi prima, poi rete, indirizzo e gruppo
        TabellaWallets.moveColumn(TabellaWallets.convertColumnIndexToView(GestioneWallets.COL_ESCLUSO), 0);
        TabellaWallets.moveColumn(TabellaWallets.convertColumnIndexToView(GestioneWallets.COL_RETE), 1);
        TabellaWallets.moveColumn(TabellaWallets.convertColumnIndexToView(GestioneWallets.COL_WALLET), 2);
        TabellaWallets.getTableHeader().setToolTipText("Escludi: il wallet non si scarica con Scarica nuovi movimenti da tutti,"
                + " solo selezionandolo e premendo Scarica");

        //I loghi da Reti.json, prima dell'elenco della finestra di import: OP e CELO prendono il logo della rete, non
        //quello di ether.fi o di MiniPay (MappaLoghiRete tiene la prima voce di ogni codice)
        LoghiPerRete = LoghiImport.MappaLoghiRete(Reti.EtichetteComboWallet(), Reti.EtichetteImport());
        //il renderer viaggia con la colonna: se l'utente riordina le colonne resta sulla rete
        Colonna(GestioneWallets.COL_RETE).setCellRenderer(new LoghiImport.RenderTabellaConLogo(v -> v == null
                ? null
                : LoghiPerRete.get(v.toString().trim().toUpperCase())) {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getTableCellRendererComponent(JTable tabella, Object valore, boolean selezionato,
                    boolean conFuoco, int riga, int colonna) {
                super.getTableCellRendererComponent(tabella, valore, selezionato, conFuoco, riga, colonna);
                Reti.Rete r = valore == null ? null : Reti.Get(valore.toString());
                setText(r == null ? String.valueOf(valore) : r.nome());
                setToolTipText(valore == null ? null : valore.toString());
                Rifinisci(this, tabella, riga, selezionato);
                return this;
            }
        });
        Colonna(GestioneWallets.COL_GRUPPO).setCellRenderer(new RenderTesto(GestioneWallets.COL_GRUPPO));
        Colonna(GestioneWallets.COL_WALLET).setCellRenderer(new RenderTesto(GestioneWallets.COL_WALLET));
        Colonna(GestioneWallets.COL_DATA).setCellRenderer(new RenderTesto(GestioneWallets.COL_DATA));
        Colonna(GestioneWallets.COL_BLOCCO).setCellRenderer(new RenderTesto(GestioneWallets.COL_BLOCCO));
        Colonna(GestioneWallets.COL_NOTE).setCellRenderer(new RenderNota());
        Colonna(GestioneWallets.COL_ESCLUSO).setCellRenderer(new RenderEscluso());
        TableColumn escludi = Colonna(GestioneWallets.COL_ESCLUSO);
        escludi.setPreferredWidth(70);
        escludi.setMaxWidth(90);

        //La casella Escludi si salva subito, come la scelta di un'opzione
        TabellaWallets.getModel().addTableModelListener(e -> {
            if (Popolando || e.getType() != javax.swing.event.TableModelEvent.UPDATE
                    || e.getColumn() != GestioneWallets.COL_ESCLUSO || e.getFirstRow() < 0) return;
            for (int r = e.getFirstRow(); r <= e.getLastRow() && r < TabellaWallets.getModel().getRowCount(); r++) {
                boolean escluso = Boolean.TRUE.equals(TabellaWallets.getModel().getValueAt(r, GestioneWallets.COL_ESCLUSO));
                DatabaseH2.Pers_Wallets_ScriviEscluso(Valore(r, GestioneWallets.COL_WALLET) + "_" + Valore(r, GestioneWallets.COL_RETE), escluso);
            }
            AggiornaRiepilogo();
            TabellaWallets.repaint();
        });
        //Un riordino cambia dove cadono i separatori dei gruppi
        Ordinatore.addRowSorterListener(e -> TabellaWallets.repaint());

        TabellaWallets.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) AggiornaStatoAzioni();
        });
        TabellaWallets.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                MenuSeRichiesto(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                MenuSeRichiesto(e);
            }
        });
    }

    private TableColumn Colonna(int indiceModello) {
        return TabellaWallets.getColumnModel().getColumn(TabellaWallets.convertColumnIndexToView(indiceModello));
    }

    /** Copia l'aspetto (sfondo delle righe alternate, selezione) dal renderer predefinito della tabella. */
    private static void CopiaAspetto(JComponent destinazione, JTable tabella, Object valore, boolean selezionato,
            boolean conFuoco, int riga, int colonna) {
        TableCellRenderer predefinito = tabella.getDefaultRenderer(Object.class);
        if (predefinito == null) return;
        Component base = predefinito.getTableCellRendererComponent(tabella, valore, selezionato, conFuoco, riga, colonna);
        destinazione.setOpaque(true);
        destinazione.setBackground(base.getBackground());
        destinazione.setForeground(base.getForeground());
        destinazione.setFont(base.getFont());
        if (base instanceof JComponent jc) destinazione.setBorder(jc.getBorder());
    }

    private static boolean TemaScuro() {
        return Principale.tema != null && Principale.tema.equalsIgnoreCase("Scuro");
    }

    /** Il gruppo della riga della vista. */
    private String GruppoVista(JTable tabella, int rigaVista) {
        Object g = tabella.getModel().getValueAt(tabella.convertRowIndexToModel(rigaVista), GestioneWallets.COL_GRUPPO);
        return g == null ? "" : g.toString();
    }

    /**
     * Le righe stanno a gruppi: nell'ordine di caricamento (per gruppo) o ordinate per la colonna Gruppo. Ordinate per
     * un'altra colonna i gruppi si mescolano, e separatori e nome una volta sola non avrebbero senso.
     */
    private boolean Raggruppato() {
        List<? extends javax.swing.RowSorter.SortKey> chiavi = Ordinatore.getSortKeys();
        return chiavi.isEmpty() || chiavi.get(0).getColumn() == GestioneWallets.COL_GRUPPO;
    }

    /** La riga della vista apre un gruppo diverso da quello della riga sopra. */
    private boolean InizioGruppo(JTable tabella, int rigaVista) {
        return rigaVista > 0 && Raggruppato() && !GruppoVista(tabella, rigaVista).equals(GruppoVista(tabella, rigaVista - 1));
    }

    /** La riga della vista ripete il gruppo della riga sopra (il nome si scrive solo sulla prima). */
    private boolean StessoGruppoDiSopra(JTable tabella, int rigaVista) {
        return rigaVista > 0 && Raggruppato() && GruppoVista(tabella, rigaVista).equals(GruppoVista(tabella, rigaVista - 1));
    }

    private boolean EsclusoVista(JTable tabella, int rigaVista) {
        return Boolean.TRUE.equals(tabella.getModel().getValueAt(tabella.convertRowIndexToModel(rigaVista), GestioneWallets.COL_ESCLUSO));
    }

    /** Linea sopra la prima riga di ogni gruppo, testo attenuato per i wallet esclusi da Scarica da tutti. */
    private void Rifinisci(JComponent cella, JTable tabella, int rigaVista, boolean selezionato) {
        if (InizioGruppo(tabella, rigaVista)) {
            Color accento = UIManager.getColor("Component.accentColor");
            if (accento == null) accento = new Color(0x2667BC);
            Color linea = new Color(accento.getRed(), accento.getGreen(), accento.getBlue(), 150);
            cella.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(2, 0, 0, 0, linea), cella.getBorder()));
        }
        if (!selezionato && EsclusoVista(tabella, rigaVista)) {
            Color spento = UIManager.getColor("Label.disabledForeground");
            if (spento != null) cella.setForeground(spento);
        }
    }

    /** Gruppo (una volta per gruppo), indirizzo accorciato (intero nel tooltip), data e blocco leggibili, "mai importato" al posto di zero. */
    private final class RenderTesto extends DefaultTableCellRenderer {

        private static final long serialVersionUID = 1L;
        private final int colonnaModello;

        RenderTesto(int colonnaModello) {
            this.colonnaModello = colonnaModello;
        }

        @Override
        public Component getTableCellRendererComponent(JTable tabella, Object valore, boolean selezionato,
                boolean conFuoco, int riga, int colonna) {
            super.getTableCellRendererComponent(tabella, valore, selezionato, conFuoco, riga, colonna);
            CopiaAspetto(this, tabella, valore, selezionato, conFuoco, riga, colonna);
            String v = valore == null ? "" : valore.toString();
            setToolTipText(null);
            setHorizontalAlignment(LEFT);
            int rigaModello = tabella.convertRowIndexToModel(riga);
            switch (colonnaModello) {
                case GestioneWallets.COL_GRUPPO -> {
                    boolean ripetuto = StessoGruppoDiSopra(tabella, riga);
                    setText(ripetuto ? "" : v);
                    setToolTipText(v);
                    if (!ripetuto) setFont(getFont().deriveFont(Font.BOLD));
                }
                case GestioneWallets.COL_WALLET -> {
                    String rete = String.valueOf(tabella.getModel().getValueAt(rigaModello, GestioneWallets.COL_RETE));
                    setText(GestioneWallets.Abbrevia(v, GestioneWallets.isWalletBtcMultiIndirizzo(v, rete)));
                    setToolTipText(v);
                }
                case GestioneWallets.COL_DATA -> {
                    if (GestioneWallets.MaiImportato(v)) {
                        setText("mai importato");
                        if (!selezionato) setForeground(TemaScuro() ? new Color(0xF0B060) : new Color(0x9A4A00));
                    } else {
                        setText(GestioneWallets.DataLeggibile(v));
                    }
                }
                case GestioneWallets.COL_BLOCCO -> {
                    setText(GestioneWallets.BloccoLeggibile(v));
                    setHorizontalAlignment(RIGHT);
                }
                default -> setText(v);
            }
            Rifinisci(this, tabella, riga, selezionato);
            return this;
        }
    }

    /** La nota della riga dentro una pastiglia arrotondata. */
    private final class RenderNota extends DefaultTableCellRenderer {

        private static final long serialVersionUID = 1L;
        private Color pastiglia;

        @Override
        public Component getTableCellRendererComponent(JTable tabella, Object valore, boolean selezionato,
                boolean conFuoco, int riga, int colonna) {
            super.getTableCellRendererComponent(tabella, valore, selezionato, conFuoco, riga, colonna);
            CopiaAspetto(this, tabella, valore, selezionato, conFuoco, riga, colonna);
            String v = valore == null ? "" : valore.toString();
            setText(v.isEmpty() ? "" : "  " + v + "  ");
            setFont(getFont().deriveFont(getFont().getSize2D() - 1f));
            boolean scuro = TemaScuro();
            //Sulla riga selezionata la pastiglia è un velo chiaro sul colore della selezione e il testo resta quello della selezione
            pastiglia = v.isEmpty() ? null : selezionato ? new Color(255, 255, 255, 70)
                    : scuro ? new Color(0x2E3F57) : new Color(0xE3ECF8);
            if (!selezionato && pastiglia != null) setForeground(scuro ? new Color(0xC9D8EE) : new Color(0x1B4F94));
            Rifinisci(this, tabella, riga, selezionato);
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            //lo sfondo della riga, poi la pastiglia dietro il testo
            g.setColor(getBackground());
            g.fillRect(0, 0, getWidth(), getHeight());
            if (pastiglia != null) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int larghezza = Math.min(getWidth() - 8, getFontMetrics(getFont()).stringWidth(getText()) + 4);
                int altezza = getFontMetrics(getFont()).getHeight() + 4;
                int x = getInsets().left;
                int y = (getHeight() - altezza) / 2 + (getInsets().top - getInsets().bottom) / 2;
                g2.setColor(pastiglia);
                g2.fillRoundRect(x, y, larghezza, altezza, altezza, altezza);
                g2.dispose();
            }
            boolean opaco = isOpaque();
            setOpaque(false);
            super.paintComponent(g);
            setOpaque(opaco);
        }
    }

    /** La casella Escludi, centrata, con lo sfondo delle righe alternate e il separatore dei gruppi. */
    private final class RenderEscluso extends JCheckBox implements TableCellRenderer {

        private static final long serialVersionUID = 1L;

        RenderEscluso() {
            setHorizontalAlignment(CENTER);
            setBorderPainted(true);
        }

        @Override
        public Component getTableCellRendererComponent(JTable tabella, Object valore, boolean selezionato,
                boolean conFuoco, int riga, int colonna) {
            CopiaAspetto(this, tabella, "", selezionato, conFuoco, riga, colonna);
            setSelected(Boolean.TRUE.equals(valore));
            setToolTipText(Boolean.TRUE.equals(valore) ? "Escluso da Scarica nuovi movimenti da tutti"
                    : "Spuntare per non scaricarlo con Scarica nuovi movimenti da tutti");
            Rifinisci(this, tabella, riga, selezionato);
            return this;
        }
    }

    /** Filtra le righe sul testo cercato: indirizzo, codice e nome della rete, gruppo e nota. */
    private void ApplicaRicerca() {
        String t = TextField_Cerca.getText().trim().toLowerCase(Locale.ROOT);
        if (t.isEmpty()) {
            Ordinatore.setRowFilter(null);
        } else {
            Ordinatore.setRowFilter(new RowFilter<TableModel, Integer>() {
                @Override
                public boolean include(Entry<? extends TableModel, ? extends Integer> e) {
                    String rete = String.valueOf(e.getValue(GestioneWallets.COL_RETE));
                    Reti.Rete r = Reti.Get(rete);
                    String testo = e.getValue(GestioneWallets.COL_WALLET) + " " + rete + " " + (r == null ? "" : r.nome())
                            + " " + e.getValue(GestioneWallets.COL_GRUPPO) + " " + e.getValue(GestioneWallets.COL_NOTE);
                    return testo.toLowerCase(Locale.ROOT).contains(t);
                }
            });
        }
        AggiornaStatoAzioni();
    }

    /** Le righe selezionate, come indici del modello. */
    private int[] RigheSelezionate() {
        int[] viste = TabellaWallets.getSelectedRows();
        int[] modello = new int[viste.length];
        for (int i = 0; i < viste.length; i++) modello[i] = TabellaWallets.convertRowIndexToModel(viste[i]);
        return modello;
    }

    private String Valore(int rigaModello, int colonna) {
        Object v = TabellaWallets.getModel().getValueAt(rigaModello, colonna);
        return v == null ? "" : v.toString();
    }

    /** Accende i pulsanti della riga selezionata e scrive quante righe sono scelte. */
    private void AggiornaStatoAzioni() {
        int n = TabellaWallets.getSelectedRowCount();
        Label_Selezione.setText(n == 0 ? "Nessuna riga selezionata" : n == 1 ? "Riga selezionata:" : n + " righe selezionate:");
        Bottone_AggiornaSelezionati.setEnabled(n > 0);
        Bottone_RimuoviWallet.setEnabled(n == 1);
        Bottone_Altro.setEnabled(n > 0);
    }

    /**
     * Il menu di <i>Altro</i> e del tasto destro, costruito per la selezione di adesso: le voci che non valgono per il
     * wallet scelto restano spente e dicono perché.
     */
    private JPopupMenu MenuAzioni() {
        JPopupMenu menu = new JPopupMenu();
        int[] righe = RigheSelezionate();
        String wallet = righe.length == 1 ? Valore(righe[0], GestioneWallets.COL_WALLET) : "";
        String rete = righe.length == 1 ? Valore(righe[0], GestioneWallets.COL_RETE) : "";
        GestioneWallets.Azione unaSola = GestioneWallets.Azione.No("Seleziona un solo wallet");

        GestioneWallets.Azione btc = righe.length == 1 ? GestioneWallets.IndirizziBtc(wallet, rete) : unaSola;
        menu.add(Voce("Indirizzi del wallet BTC...", "/Images/24_Wallet.png", btc, this::IndirizziBTC));
        GestioneWallets.Azione token = righe.length == 1
                ? GestioneWallets.CercaToken(GestioneWallets.LettoDaiNodiPubblici(rete)) : unaSola;
        menu.add(Voce("Cerca token mai spostati...", "/Images/24_DeFi.png", token, this::CercaToken));
        menu.addSeparator();
        GestioneWallets.Azione copia = righe.length == 1 ? GestioneWallets.Azione.SI : unaSola;
        menu.add(Voce("Copia indirizzo", "/Images/24_Copia.png", copia, () -> {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(wallet), null);
        }));
        String url = righe.length == 1 ? Funzioni_WalletDeFi.UrlSituazioneWallet(wallet, rete) : null;
        GestioneWallets.Azione explorer = righe.length == 1 ? GestioneWallets.Explorer(wallet, rete, url) : unaSola;
        menu.add(Voce("Apri nell'explorer", "/Images/24_Dettagli.png", explorer, () -> Funzioni.ApriWeb(url)));
        Icone.AdattaIconeAlTema(menu);
        return menu;
    }

    private JMenuItem Voce(String testo, String icona, GestioneWallets.Azione azione, Runnable esegui) {
        JMenuItem voce;
        if (azione.attiva()) {
            voce = new JMenuItem(testo);
        } else {
            String grigio = TemaScuro() ? "#9AA8BA" : "#5C6E86";
            voce = new JMenuItem("<html>" + testo + "<br><span style=\"font-size:90%;color:" + grigio + "\">"
                    + azione.motivo() + "</span></html>");
            voce.setEnabled(false);
        }
        voce.setIcon(new ImageIcon(getClass().getResource(icona)));
        voce.addActionListener(e -> esegui.run());
        return voce;
    }

    /** Tasto destro: seleziona la riga sotto il mouse se non lo è già, poi apre il menu. */
    private void MenuSeRichiesto(MouseEvent e) {
        if (!e.isPopupTrigger()) return;
        int riga = TabellaWallets.rowAtPoint(e.getPoint());
        if (riga < 0) return;
        if (!TabellaWallets.isRowSelected(riga)) TabellaWallets.setRowSelectionInterval(riga, riga);
        MenuAzioni().show(TabellaWallets, e.getX(), e.getY());
    }

    /**
     * Inserisce un conto ether.fi Cash scelto dall'elenco: prima verifica, fuori dal thread grafico, che l'indirizzo sia
     * davvero un Safe ether.fi. Se non lo è non si inserisce nulla. Se i nodi non rispondono si inserisce su Optimism e
     * il riconoscimento si rifà al primo scaricamento. Un wallet OP già in elenco viene solo riconosciuto.
     * @param scarica a verifica finita, e solo se il wallet è stato inserito o riconosciuto, scarica i suoi movimenti
     */
    private void InserisciEtherFi(String Wallet, boolean giaPresente, boolean scarica) {
        Bottone_AggiungiWallet.setEnabled(false);
        setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.WAIT_CURSOR));
        Thread verifica = new Thread(() -> {
            Trans_EtherFi.Strada strada = Trans_EtherFi.Strada(Wallet);
            SwingUtilities.invokeLater(() -> {
                setCursor(java.awt.Cursor.getDefaultCursor());
                Bottone_AggiungiWallet.setEnabled(true);
                if (strada == Trans_EtherFi.Strada.GENERICA) {
                    Messaggi.WarningMessage("Non è un conto ether.fi Cash", "L'indirizzo " + Wallet
                            + " non risulta un conto ether.fi Cash su Optimism.<br>Controllare di aver copiato l'indirizzo"
                            + " del conto ether.fi, quello su cui si ricevono le ricariche.", this);
                    return;
                }
                if (!giaPresente) {
                    DatabaseH2.Pers_Wallets_Scrivi(Wallet, Trans_EtherFi.RETE);
                    System.out.println("Scrivo il Wallet nel Database : " + Wallet + "_" + Trans_EtherFi.RETE + " (ether.fi Cash)");
                }
                PopolaTabella();
                if (strada == Trans_EtherFi.Strada.NON_VERIFICABILE) {
                    Messaggi.WarningMessage("ether.fi Cash", "Non è stato possibile verificare ora che l'indirizzo sia un conto"
                            + " ether.fi Cash (nodi di Optimism non raggiungibili).<br>Il wallet è stato inserito su Optimism"
                            + " e verrà riconosciuto al primo scaricamento (\"Scarica\").", this);
                } else {
                    Messaggi.InfoMessage("ether.fi Cash", Trans_EtherFi.TestoRiconosciuto(Wallet)
                            .replace("\n\n", "<br><br>").replace("\n", " "), this);
                }
                if (scarica) ScaricaWallet(Wallet, Trans_EtherFi.RETE);
            });
        }, "Riconoscimento ether.fi");
        verifica.setDaemon(true);
        verifica.start();
    }

    /** Scarica i movimenti di un solo wallet, dall'ultimo blocco importato (zero per uno appena aggiunto). */
    private void ScaricaWallet(String Wallet, String Rete) {
        String blocco = "0";
        String ultimo = Mappa_Wallet.get(Wallet + " (" + Rete + ")");
        if (ultimo == null) ultimo = Mappa_Wallet.get(Wallet.toLowerCase() + " (" + Rete + ")");
        if (ultimo != null && ultimo.split(";").length > 1) blocco = ultimo.split(";")[1];
        AggiornaWallets(List.of(Wallet + ";" + blocco + ";" + Rete));
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        Pannello_Barra = new javax.swing.JPanel();
        Pannello_Azioni = new javax.swing.JPanel();
        Bottone_AggiungiWallet = new javax.swing.JButton();
        Bottone_Aggiorna = new javax.swing.JButton();
        Separatore_Azioni = new javax.swing.JSeparator();
        Label_Selezione = new javax.swing.JLabel();
        Bottone_AggiornaSelezionati = new javax.swing.JButton();
        Bottone_RimuoviWallet = new javax.swing.JButton();
        Bottone_Altro = new javax.swing.JButton();
        TextField_Cerca = new javax.swing.JTextField();
        Pannello_Tabella = new javax.swing.JPanel();
        ScrollPaneTabellaWallets = new javax.swing.JScrollPane();
        TabellaWallets = new javax.swing.JTable();
        Pannello_Stato = new javax.swing.JPanel();
        Label_Riepilogo = new javax.swing.JLabel();
        Bottone_Chiudi = new javax.swing.JButton();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setTitle("Gestione Portafogli");
        setModalityType(java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        addWindowFocusListener(new java.awt.event.WindowFocusListener() {
            public void windowGainedFocus(java.awt.event.WindowEvent evt) {
                formWindowGainedFocus(evt);
            }
            public void windowLostFocus(java.awt.event.WindowEvent evt) {
            }
        });
        addWindowListener(new java.awt.event.WindowAdapter() {
            public void windowClosed(java.awt.event.WindowEvent evt) {
                formWindowClosed(evt);
            }
            public void windowOpened(java.awt.event.WindowEvent evt) {
                formWindowOpened(evt);
            }
        });

        Pannello_Barra.setBorder(javax.swing.BorderFactory.createEmptyBorder(10, 10, 8, 10));
        Pannello_Barra.setLayout(new java.awt.BorderLayout());

        Pannello_Azioni.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 6, 0));

        Bottone_AggiungiWallet.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/24_Nuovo.png"))); // NOI18N
        Bottone_AggiungiWallet.setText("Aggiungi wallet");
        Bottone_AggiungiWallet.setToolTipText("Aggiunge un wallet scegliendo la rete e indicando l'indirizzo");
        Bottone_AggiungiWallet.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_AggiungiWalletActionPerformed(evt);
            }
        });
        Pannello_Azioni.add(Bottone_AggiungiWallet);

        Bottone_Aggiorna.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/24_Aggiorna.png"))); // NOI18N
        Bottone_Aggiorna.setText("Scarica nuovi movimenti da tutti");
        Bottone_Aggiorna.setToolTipText("Scarica i movimenti nuovi di tutti i wallet dell'elenco, tranne quelli con Escludi");
        Bottone_Aggiorna.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_AggiornaActionPerformed(evt);
            }
        });
        Pannello_Azioni.add(Bottone_Aggiorna);

        Separatore_Azioni.setOrientation(javax.swing.SwingConstants.VERTICAL);
        Separatore_Azioni.setPreferredSize(new java.awt.Dimension(8, 28));
        Pannello_Azioni.add(Separatore_Azioni);

        Label_Selezione.setText("Nessuna riga selezionata");
        Pannello_Azioni.add(Label_Selezione);

        Bottone_AggiornaSelezionati.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/24_FrecciaSotto.png"))); // NOI18N
        Bottone_AggiornaSelezionati.setText("Scarica");
        Bottone_AggiornaSelezionati.setToolTipText("Scarica i movimenti nuovi dei wallet selezionati");
        Bottone_AggiornaSelezionati.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_AggiornaSelezionatiActionPerformed(evt);
            }
        });
        Pannello_Azioni.add(Bottone_AggiornaSelezionati);

        Bottone_RimuoviWallet.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/24_Cestino.png"))); // NOI18N
        Bottone_RimuoviWallet.setText("Rimuovi");
        Bottone_RimuoviWallet.setToolTipText("Toglie il wallet selezionato dall'elenco");
        Bottone_RimuoviWallet.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_RimuoviWalletActionPerformed(evt);
            }
        });
        Pannello_Azioni.add(Bottone_RimuoviWallet);

        Bottone_Altro.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/24_FrecciaSotto.png"))); // NOI18N
        Bottone_Altro.setText("Altro");
        Bottone_Altro.setToolTipText("Le azioni che valgono solo per alcuni wallet");
        Bottone_Altro.setHorizontalTextPosition(javax.swing.SwingConstants.LEFT);
        Bottone_Altro.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_AltroActionPerformed(evt);
            }
        });
        Pannello_Azioni.add(Bottone_Altro);

        Pannello_Barra.add(Pannello_Azioni, java.awt.BorderLayout.CENTER);

        TextField_Cerca.setColumns(18);
        Pannello_Barra.add(TextField_Cerca, java.awt.BorderLayout.EAST);

        getContentPane().add(Pannello_Barra, java.awt.BorderLayout.NORTH);

        Pannello_Tabella.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 10, 0, 10));
        Pannello_Tabella.setLayout(new java.awt.BorderLayout());

        ScrollPaneTabellaWallets.setPreferredSize(new java.awt.Dimension(1060, 440));

        TabellaWallets.setAutoCreateRowSorter(true);
        TabellaWallets.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Gruppo", "Indirizzo o nome", "Rete", "Ultimo movimento", "Ultimo blocco", "Note", "Escludi"
            }
        ) {
            Class[] types = new Class [] {
                java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Boolean.class
            };
            boolean[] canEdit = new boolean [] {
                false, false, false, false, false, false, true
            };

            public Class getColumnClass(int columnIndex) {
                return types [columnIndex];
            }

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        TabellaWallets.setRowHeight(30);
        ScrollPaneTabellaWallets.setViewportView(TabellaWallets);
        if (TabellaWallets.getColumnModel().getColumnCount() > 0) {
            TabellaWallets.getColumnModel().getColumn(0).setPreferredWidth(110);
            TabellaWallets.getColumnModel().getColumn(1).setPreferredWidth(260);
            TabellaWallets.getColumnModel().getColumn(2).setPreferredWidth(170);
            TabellaWallets.getColumnModel().getColumn(3).setPreferredWidth(150);
            TabellaWallets.getColumnModel().getColumn(4).setPreferredWidth(120);
            TabellaWallets.getColumnModel().getColumn(5).setPreferredWidth(140);
            TabellaWallets.getColumnModel().getColumn(6).setPreferredWidth(70);
        }

        Pannello_Tabella.add(ScrollPaneTabellaWallets, java.awt.BorderLayout.CENTER);

        getContentPane().add(Pannello_Tabella, java.awt.BorderLayout.CENTER);

        Pannello_Stato.setBorder(javax.swing.BorderFactory.createEmptyBorder(8, 10, 10, 10));
        Pannello_Stato.setLayout(new java.awt.BorderLayout());

        Label_Riepilogo.setText(" ");
        Pannello_Stato.add(Label_Riepilogo, java.awt.BorderLayout.CENTER);

        Bottone_Chiudi.setIcon(new javax.swing.ImageIcon(getClass().getResource("/Images/24_Annulla.png"))); // NOI18N
        Bottone_Chiudi.setText("Chiudi");
        Bottone_Chiudi.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                Bottone_ChiudiActionPerformed(evt);
            }
        });
        Pannello_Stato.add(Bottone_Chiudi, java.awt.BorderLayout.EAST);

        getContentPane().add(Pannello_Stato, java.awt.BorderLayout.SOUTH);

        pack();
    }// </editor-fold>//GEN-END:initComponents

    private void Bottone_AggiungiWalletActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_AggiungiWalletActionPerformed
        GUI_AggiungiWallet.Risultato scelta = GUI_AggiungiWallet.Mostra(this,
                DatabaseH2.Pers_Wallets_LeggiTabella(), DatabaseH2.Pers_WalletBtcIndirizzi_LeggiTutti());
        if (scelta != null) InserisciWallet(scelta);
    }//GEN-LAST:event_Bottone_AggiungiWalletActionPerformed

    /**
     * Inserisce il wallet scelto in {@link GUI_AggiungiWallet}. Rifà i controlli del dialogo con gli stessi messaggi di
     * prima (il dialogo li ha già fatti, ma i dati possono essere cambiati nel frattempo), ramo per ramo come
     * l'inserimento di sempre: nome di un wallet BTC multi-indirizzo, indirizzo già parte di uno di questi, indirizzo non
     * valido, conto ether.fi Cash (verificato sui nodi), doppione, inserimento normale.
     */
    private void InserisciWallet(GUI_AggiungiWallet.Risultato scelta) {
        Map<String, String> MappaWallets=DatabaseH2.Pers_Wallets_LeggiTabella();
        String Wallet=scelta.wallet().trim();
        String Rete=scelta.codiceRete();
        boolean scarica=scelta.scaricaSubito();
        if (Rete.isEmpty() || Reti.Get(Rete) == null){
            Messaggi.WarningMessage("Rete non valida", "Attenzione! <br>Devi selezionare una rete valida", this);
        }
        else if (Rete.equalsIgnoreCase(WalletBtcMultiIndirizzo.RETE) && !Funzioni_WalletDeFi.isValidAddress(Wallet,Rete)){
            //Su Bitcoin un testo che non e' un indirizzo ne' una chiave estesa e' il nome di un wallet
            //multi-indirizzo: gli indirizzi si inseriscono subito dopo
            String Motivo = Trans_Bitcoin.isNomeWalletValido(Wallet);
            if (Motivo != null) {
                Messaggi.WarningMessage("Wallet non Valido", "Attenzione! <br>" + Motivo, this);
            } else if (MappaWallets.get(Wallet+"_"+Rete)!=null){
                Messaggi.WarningMessage("Wallet già presente", "Attenzione! <br>Wallet già presente nella lista", this);
            } else {
                DatabaseH2.Pers_Wallets_Scrivi(Wallet, Rete);
                PopolaTabella();
                GUI_WalletBtcIndirizzi.Mostra(Wallet, this);
                PopolaTabella();
                SelezionaWallet(Wallet, Rete);
                if (scarica) ScaricaWallet(Wallet, Rete);
            }
        }
        else if (Rete.equalsIgnoreCase(WalletBtcMultiIndirizzo.RETE)
                && DatabaseH2.Pers_WalletBtcIndirizzi_LeggiTutti().get(Wallet) != null){
            Messaggi.WarningMessage("Wallet già presente", "Attenzione! <br>L'indirizzo fa già parte del wallet \""
                    + DatabaseH2.Pers_WalletBtcIndirizzi_LeggiTutti().get(Wallet) + "\"", this);
        }
        else if (!Funzioni_WalletDeFi.isValidAddress(Wallet,Rete)
                || (Rete.equalsIgnoreCase(Trans_Algorand.RETE) && !Trans_Algorand.isIndirizzoConto(Wallet))
                || (Rete.equalsIgnoreCase(Trans_XRPL.RETE) && !Trans_XRPL.isIndirizzoConto(Wallet))
                || (Rete.equalsIgnoreCase(Trans_Tron.RETE) && !Trans_Tron.isIndirizzo(Wallet))){
                //non è un indirizzo di wallet valido (su Algorand, XRP e Tron isValidAddress accetta anche un token)
            Messaggi.WarningMessage("Wallet non Valido", "Attenzione! <br>Il Wallet specificato non è valido", this);
        }
        else if (scelta.etherFi()) {
            //Conto ether.fi scelto dall'elenco: si verifica prima di inserirlo
            InserisciEtherFi(Wallet, MappaWallets.get(Wallet+"_"+Rete)!=null, scarica);
        }
        else{
            //1 - Controllare se non esiste già un wallet della stessa rete con lo stesso indirizzo
            if (MappaWallets.get(Wallet+"_"+Rete)!=null){
                Messaggi.WarningMessage("Wallet già presente", "Attenzione! <br>Wallet già presente nella lista", this);
            }
            //2 - Inserisco il wallet nella lista
            else{
                DatabaseH2.Pers_Wallets_Scrivi(Wallet, Rete);
                System.out.println("Scrivo il Wallet nel Database : "+Wallet+"_"+Rete);
                PopolaTabella();
                SelezionaWallet(Wallet, Rete);
                //Un conto ether.fi Cash si riconosce subito per dirlo all'utente, fuori dal thread grafico (i nodi possono
                //rispondere lenti); se non rispondono lo si rifà a "Aggiorna"
                if (Rete.equalsIgnoreCase(Trans_EtherFi.RETE)) {
                    final String WalletEtherFi = Wallet;
                    Thread riconoscimento = new Thread(() -> {
                        if (Trans_EtherFi.Strada(WalletEtherFi) == Trans_EtherFi.Strada.ETHERFI_NUOVO) {
                            SwingUtilities.invokeLater(() -> Messaggi.InfoMessage("ether.fi Cash",
                                    Trans_EtherFi.TestoRiconosciuto(WalletEtherFi).replace("\n\n", "<br><br>").replace("\n", " "), this));
                        }
                    }, "Riconoscimento ether.fi");
                    riconoscimento.setDaemon(true);
                    riconoscimento.start();
                }
                if (scarica) ScaricaWallet(Wallet, Rete);
            }
        }
    }

    /** Seleziona e mostra la riga del wallet appena aggiunto. */
    private void SelezionaWallet(String Wallet, String Rete) {
        TableModel m = TabellaWallets.getModel();
        for (int r = 0; r < m.getRowCount(); r++) {
            if (Wallet.equals(Valore(r, GestioneWallets.COL_WALLET)) && Rete.equalsIgnoreCase(Valore(r, GestioneWallets.COL_RETE))) {
                int vista = TabellaWallets.convertRowIndexToView(r);
                if (vista < 0) return;
                TabellaWallets.setRowSelectionInterval(vista, vista);
                TabellaWallets.scrollRectToVisible(TabellaWallets.getCellRect(vista, 0, true));
                return;
            }
        }
    }


    private void PopolaTabella(){

        DefaultTableModel ModelloTabellaWallets = (DefaultTableModel) TabellaWallets.getModel();
        Popolando = true;
        try {
        Tabelle.Funzioni_PulisciTabella(ModelloTabellaWallets);
        Tabelle.ColoraTabellaSemplice(TabellaWallets);
        //prima di fare il tutto dovrei scorrere tutti i miei wallet e vedere se trovo corrispondenze con quelli in tabella
        //se così è allora devo cercare la data dell'ultimo movimento e segnarlo nella tabella
        Mappa_Wallet.clear();
        for (String[] v : MappaCryptoWallet.values()) {
            if (Funzioni.isNumeric(v[23], false)){
                if (Mappa_Wallet.get(v[3])!=null && Mappa_Wallet.get(v[3]).split(";").length>1){
                        int bloccoMaggiore=Integer.parseInt(Mappa_Wallet.get(v[3]).split(";")[1]);
                        int bloccoUltimaTransazione=Integer.parseInt(v[23]);
                        if(bloccoUltimaTransazione>bloccoMaggiore){
                            Mappa_Wallet.put(v[3], v[1]+";"+v[23]);
                        }
                }else Mappa_Wallet.put(v[3], v[1]+";"+v[23]);
            }
        }
        //Indirizzi di ogni wallet BTC multi-indirizzo, per la nota della riga (registro locale, niente rete)
        Map<String, Integer> indirizzi = new HashMap<>();
        for (String nome : DatabaseH2.Pers_WalletBtcIndirizzi_LeggiTutti().values()) indirizzi.merge(nome, 1, Integer::sum);
        IndirizziPerWalletBtc = indirizzi;
        Map<String, String> miniPay = Trans_MiniPay.SafeRegistrate();
        //Il fornitore si legge dalle preferenze: una volta per rete, non per riga
        Map<String, Boolean> nodiPubblici = new HashMap<>();
        java.util.Set<String> esclusi = DatabaseH2.Pers_Wallets_LeggiEsclusi();
        //Le righe si aggiungono ordinate per gruppo (poi rete e indirizzo): la tabella le mostra a gruppi con un separatore
        List<GestioneWallets.RigaOrdinata> righe = new ArrayList<>();
        //Questa sotto è la mappa dei wallet nella tabella
        for (String riga:DatabaseH2.Pers_Wallets_LeggiTabella().values())
        {
                String splittata[] = riga.split(";");
                Object rigaTabella[]=new Object[7];
                String w=splittata[0]+" ("+splittata[1]+")";
                //Alcune reti (MiniPay su Celo) salvano movimenti e gruppo con l'indirizzo in minuscolo: la chiave scritta
                //come l'ha digitata l'utente non la trova e, con ritornaWallet1seNull, cadrebbe su Wallet 99
                String gruppoW=DatabaseH2.Pers_GruppoWallet_Leggi(w,false);
                //Solo l'indirizzo va in minuscolo: la rete resta com'è ("... (CELO)"), come la scrivono i movimenti e il gruppo.
                //Mettere in minuscolo tutta la chiave dava "... (celo)", che non esiste, e il wallet restava in Wallet 99
                String wMinuscolo=splittata[0].toLowerCase()+" ("+splittata[1]+")";
                //"Wallet 99" puo' essere stato scritto da una lettura precedente di questa stessa chiave: vale la minuscola
                if ((gruppoW==null || "Wallet 99".equals(gruppoW)) && !wMinuscolo.equals(w)) {
                    String gruppoMinuscolo=DatabaseH2.Pers_GruppoWallet_Leggi(wMinuscolo,false);
                    if (gruppoMinuscolo!=null) gruppoW=gruppoMinuscolo;
                }
                if (gruppoW==null) gruppoW=DatabaseH2.Pers_GruppoWallet_Leggi(w,true);
                rigaTabella[GestioneWallets.COL_GRUPPO]=DatabaseH2.Pers_GruppoAlias_Leggi(gruppoW)[1];
                rigaTabella[GestioneWallets.COL_WALLET]=splittata[0];
                rigaTabella[GestioneWallets.COL_RETE]=splittata[1];
                String ultimoW=Mappa_Wallet.get(w);
                if (ultimoW==null) ultimoW=Mappa_Wallet.get(wMinuscolo);
                if (ultimoW==null){
                    rigaTabella[GestioneWallets.COL_DATA]="0";
                    rigaTabella[GestioneWallets.COL_BLOCCO]="0";
                }
                else{
                    if (ultimoW.split(";").length>1)
                    {
                    rigaTabella[GestioneWallets.COL_DATA]=ultimoW.split(";")[0];
                    rigaTabella[GestioneWallets.COL_BLOCCO]=ultimoW.split(";")[1];
                    }
                }
                boolean multiBtc=GestioneWallets.isWalletBtcMultiIndirizzo(splittata[0], splittata[1]);
                boolean etherFi=splittata[1].equalsIgnoreCase(Trans_EtherFi.RETE) && Trans_EtherFi.isRegistrato(splittata[0]);
                boolean conMiniPay=splittata[1].equalsIgnoreCase(Trans_MiniPay.RETE) && miniPay.containsKey(splittata[0].toLowerCase());
                rigaTabella[GestioneWallets.COL_NOTE]=GestioneWallets.Nota(multiBtc,
                        IndirizziPerWalletBtc.getOrDefault(splittata[0], 0), etherFi, conMiniPay,
                        nodiPubblici.computeIfAbsent(splittata[1].toUpperCase(), GestioneWallets::LettoDaiNodiPubblici));
                rigaTabella[GestioneWallets.COL_ESCLUSO]=esclusi.contains(splittata[0]+"_"+splittata[1]);

                righe.add(new GestioneWallets.RigaOrdinata(gruppoW, rigaTabella));
            }
        righe.sort(null);
        for (GestioneWallets.RigaOrdinata r : righe) ModelloTabellaWallets.addRow(r.valori());
        } finally {
            Popolando = false;
        }
        AggiornaRiepilogo();
        AggiornaStatoAzioni();
    }

    /** Il testo sotto la tabella: quanti wallet, quanti mai importati, quanti esclusi da Scarica da tutti. */
    private void AggiornaRiepilogo() {
        TableModel m = TabellaWallets.getModel();
        int totale = m.getRowCount();
        int maiImportati = 0;
        int esclusi = 0;
        for (int r = 0; r < totale; r++) {
            if (GestioneWallets.MaiImportato(Valore(r, GestioneWallets.COL_DATA))) maiImportati++;
            if (Boolean.TRUE.equals(m.getValueAt(r, GestioneWallets.COL_ESCLUSO))) esclusi++;
        }
        Label_Riepilogo.setText(totale == 0 ? "Nessun wallet. Si aggiunge con Aggiungi wallet."
                : GestioneWallets.Riepilogo(totale, maiImportati, esclusi));
    }



    /**
     * Scarica in background i nuovi movimenti DeFi per i wallet indicati (o per tutti i wallet
     * gestiti da un explorer supportato, se {@code selezionati} è {@code null}), li aggiunge a
     * {@code MappaCryptoWallet} e, su conferma dell'utente, esegue la rettifica delle giacenze del
     * token nativo delle chain coinvolte (escluse BSC, Avalanche, Base, Cronos e Solana, gestite
     * altrove). Se l'utente interrompe l'operazione durante il recupero prezzi, scarta tutti i
     * movimenti raccolti nella sessione corrente. Al termine aggiorna anche le conversioni LP e le
     * giacenze Cronos e mostra un messaggio di riepilogo.
     * @param selezionati lista degli indirizzi wallet da aggiornare, o {@code null} per aggiornarli tutti
     */
    public void AggiornaWallets(List<String> selezionati) {
        Component c = com.giacenzecrypto.giacenze_crypto.GUI_GestioneWallets.this;
        Download progress = new Download();
        progress.setLocationRelativeTo(this);
        Map<String, String> MappaWallets=DatabaseH2.Pers_Wallets_LeggiTabella();
        //Token truffa marcati SCAM in questa importazione (TokenTruffa), per il messaggio finale
        List<TokenTruffa.Marcatura> TokenMarcati = new ArrayList<>();
//progress.RipristinaStdout();


        Thread thread;
        thread = new Thread() {
            /** Esegue il recupero e la scrittura dei movimenti DeFi descritti in {@link #AggiornaWallets}. */
            public void run() {
                int i = 0;
                List<String> Portafogli = new ArrayList<>();
                if (selezionati==null){
                //"Scarica da tutti" salta i wallet con Escludi: si scaricano solo selezionandoli
                java.util.Set<String> esclusi = DatabaseH2.Pers_Wallets_LeggiEsclusi();
                for (String riga : MappaWallets.values()) {
                    String splittata[] = riga.split(";");
                    if (esclusi.contains(splittata[0] + "_" + splittata[1])) continue;
                    String blocco = Mappa_Wallet.get(splittata[0] + " (" + splittata[1] + ")");
                    if (blocco != null) {
                        blocco = blocco.split(";")[1];
                    } else {
                        blocco = "0";
                    }
                    //boolean retecompatibile=false;
                    for(String rete : Principale.Mappa_ChainExplorer.keySet()){
                        if (rete.equalsIgnoreCase(splittata[1]))
                        {
                           if (selezionati==null)  {
                                Portafogli.add(splittata[0] + ";" + blocco+";"+splittata[1]);
                           }else{
                               for(String p:selezionati){
                                   if (p.equals(splittata[0])){
                                       Portafogli.add(splittata[0] + ";" + blocco+";"+splittata[1]);
                                   }
                               }
                           }
                        }
                    }
                }
                }else{
                    Portafogli=selezionati;
                    }

                //Documento di origine dello scaricamento: come per le API degli exchange non c'è nessun file
                //da copiare, quindi se ne crea uno NDJSON con le risposte degli explorer (le chiavi API
                //vengono oscurate). Un documento per scaricamento, non uno per chiamata: un solo wallet può
                //richiedere decine di pagine per ognuna delle tipologie di transazione
                //Azzerato prima di aprire la sessione: se lo scaricamento non arriva a valorizzarlo (nessuna
                //transazione trovata) la chiusura leggerebbe il conteggio di un'importazione precedente e
                //conserverebbe un documento a cui non punta nessun movimento
                Importazioni.TransazioniAggiunte = 0;
                final int IdDocumentoDefi = DocumentiFonte.ApriSessione("DeFi");
                Importazioni.DocumentoFonteCorrente = IdDocumentoDefi;

                //Questa strada non passa da Importazioni.ScriviListaSuMappaCrypto (scrive un movimento
                //alla volta, vedi sotto), quindi lo scope di AttesaConnessione va aperto qui e la resa va
                //controllata a mano insieme a "interrotto". Interruzione non serve: qui l'annullamento
                //passa gia' da progress.FineThread(), che AttesaConnessione legge dalla finestra.
                AttesaConnessione.Apri(progress);
                try {

                //Tutte le nuove operazioni trovat vengono messe nella mappaTransazioniDefi
                Map<String,String[]> Mappa_Wallet_Dati = new TreeMap<>();
                Map<String, TransazioneDefi> MappaTransazioniDefi = Importazioni.DeFi_RitornaTransazioni(Portafogli, c, progress);
               // System.out.println("DIM:"+MappaTransazioniDefi.size());
                boolean interrotto = false;
                if (MappaTransazioniDefi != null) {
                    //La classificazione fatta da RitornaRigheTabella() include una seconda fase di
                    //recupero prezzi: va quindi controllato anche qui il pulsante "Interrompi".
                    //Le righe vengono prima solo raccolte in un buffer e scritte nelle mappe
                    //principali (MappaCryptoWallet, Mappa_Wallet) solo se l'operazione arriva in
                    //fondo senza essere interrotta, così un'interruzione non lascia nessuna
                    //traccia parziale della sessione, esattamente come già avviene per la prima fase.
                    List<String[]> RigheDaScrivere = new ArrayList<>();
                    List<TokenTruffa.Riga> RighePerTruffe = new ArrayList<>();
                    int NumTrans = 0, TotTrans = MappaTransazioniDefi.size();
                    if (TotTrans > 0) System.out.println("Classificazione e prezzi di " + TotTrans + " transazioni...");
                    outer:
                    for (TransazioneDefi v : MappaTransazioniDefi.values()) {
                        if (progress.FineThread()) {
                            interrotto = true;
                            break;
                        }
                        NumTrans++;
                        progress.SetMessaggioAvanzamento("Classificazione e prezzi: transazione " + NumTrans + " di " + TotTrans);
                        for (String[] st : v.RitornaRigheTabella()) {
                            if (progress.FineThread()) {
                                interrotto = true;
                                break outer;
                            }
                            RigheDaScrivere.add(st);
                            RighePerTruffe.add(new TokenTruffa.Riga(st, v.FirmaVerificabile, v.FirmataDalWallet, v.StoriaCompleta));
                        }
                    }

                    if (interrotto || AttesaConnessione.Abortita()) {
                        //L'utente ha premuto "Interrompi" durante la seconda fase di recupero prezzi, oppure
                        //e' caduta la connessione e non e' tornata: scarto tutti i movimenti scaricati in
                        //questa sessione, come già avviene se l'interruzione avviene durante la prima fase
                        //(Importazioni.DeFi_RitornaTransazioni). Meglio niente che movimenti senza prezzo.
                        if (AttesaConnessione.Abortita()) {
                            Importazioni.PremettiSconosciuti(Importazioni.AVVISO_IMPORT_ABBANDONATO);
                            LoggerGC.ScriviErrore("Scaricamento DeFi abbandonato: connessione assente, "
                                    + RigheDaScrivere.size() + " movimenti NON scritti");
                        }
                        Importazioni.TransazioniAggiunte = 0;
                    } else {
                    //Token truffa certi marcati SCAM prima della scrittura: i nomi delle righe sono già aggiornati
                    TokenMarcati.addAll(TokenTruffa.MarcaAllImportazione(RighePerTruffe, MappaCryptoWallet.values()));
                    for (String[] st : RigheDaScrivere) {
                        Principale.Funzione_AggiornaMappaWallets(st);//questo aggiorna la tabella wallet
                        //deve essere aggiornata perchè serve per sistemare poi le giacenze dei cronos

                        //Questo serve a fare in modo che se per qualche motivo trovo qualche movimento con lo stesso id lo aggiorno affinchè diventi univoco
                        //prima di inserire il tutto enlla mappa
                        st[0]=MovimentiCrypto.getIDUnivoco(MappaCryptoWallet, st[0]);

                        //Timbro qui il documento di origine perché questa strada NON passa dal punto di
                        //strozzatura Importazioni.ScriviListaSuMappaCrypto, dove lo fanno tutte le altre
                        if (IdDocumentoDefi>0 && st.length>41 && DocumentiFonte.IdDaCampo41(st[41])<=0) st[41]=DocumentiFonte.ConOrigine(st[41], String.valueOf(IdDocumentoDefi));

                        Importazioni.InserisciMovimentosuMappaCryptoWallet(st[0], st);
                     //   MappaCryptoWallet.put(st[0], st);
                        i++;

                        //Questa parte serve per memorizzare in una mappa tutti i wallet che hanno avuto aggiornamenti con questa funzione
                        //in questo modo posso poi andare a cercare le giacenze di fine importazione per quanbto riguarda il token di riferimento
                        //ad es. eth per base, o bnb per la binance smart chain
                        //Salto la cronoschain perchè quella viene gestita a parte
                        String WalletRete=st[3];
                        String Wallet=st[3].split("\\(")[0].trim();
                        String ReteW=st[34];
                        //String ReteW=Funzioni.TrovaReteDaID(st[0]);
                        String Dati[]=new String[]{Wallet,ReteW};
                        //X Layer non ha un explorer da cui leggere il saldo di OKB (vedi Trans_XLayer); le reti con
                        //importatore proprio confrontano da sole i saldi alla prima importazione (Reti.IMPORT_NATIVI)
                        //Neanche i conti ether.fi Cash: il saldo non sta nel wallet ma nel collaterale (Trans_EtherFi.VerificaSaldi)
                        if (!ReteW.equals("CRO") && !ReteW.equals(Trans_XLayer.RETE) && !Reti.IMPORT_NATIVI.contains(ReteW)
                                && !(ReteW.equals(Trans_EtherFi.RETE) && Trans_EtherFi.isRegistrato(Wallet))
                                //Il TradingSafe e' un contratto che non muove la moneta della rete nei log: nessuna rettifica di ETH
                                && !(ReteW.equals(Trans_EtherFi.RETE_TRADING_SAFE) && Trans_EtherFi.isTradingSafeRegistrato(Wallet)))Mappa_Wallet_Dati.put(WalletRete,Dati);
                    }

                    //Ricariche e cashback della carta OKX, se fra i movimenti c'e' il suo wallet su X Layer
                    if (i > 0) OKX_CartaAbbina.Abbina();
                    //Ricariche dei conti ether.fi Cash, col prelievo d'origine (anche da un wallet appena aggiornato)
                    if (i > 0) Trans_EtherFi.Abbina();
                    //Ricariche e prelievi della carta MiniPay, fra il wallet e la Safe della carta (stessa transazione)
                    if (i > 0) Trans_MiniPay.Abbina();

                    //Adesso per ogni wallet coinvolto controllo le giacenze di fine importazione e sistemo in caso di discrepanze
                    //Salto la cronoschain perchè quella viene gestita a parte
                    String mess="Vuoi che venga controllata la giacenza del token di riferimento delle chain "
                         + "e in caso di differenze creato un movimento di rettifica?<br><br>"
                            + "Valida solo per reti gestite da etherscan (No BSC,AVA,BASE,CRO,SOL)";
                    //Nessuna rete da controllare (es. solo X Layer): la domanda non avrebbe effetto. Nemmeno nella
                    //ricerca di token indicati dall'utente, che non tocca la moneta della rete
                    AppDialog.DialogResult result = Mappa_Wallet_Dati.isEmpty() || NodoPubblicoDefi.RicercaTokenAttiva() ? null : AppDialog.builder(SwingUtilities.getWindowAncestor(c))
                    .windowTitle("Rettifiche movimenti")
                    .bodyTitle("Rettifiche movimenti")
                    .showTitleInBody(false)
                    .theme()
                    .type(AppDialog.DialogType.INFO)
                    .message("")
                    .details(mess)
                    .action(AppDialog.DialogAction.builder("cancel", "Annulla")
                            .role(AppDialog.ActionRole.SECONDARY)
                            .build())
                    .action(AppDialog.DialogAction.builder("si", "SI")
                            .role(AppDialog.ActionRole.PRIMARY)
                            .build())
                    .showDialog();

                 
              //  System.out.println(r);
                if(result != null && result.isAction("si")){
                    //System.out.println("Sistemo le giacenze");
                    for (String Dati[]:Mappa_Wallet_Dati.values()){
                        // System.out.println(Dati[0]);
                        Importazioni.DeFi_GiacenzeL1_Sistema(Dati[0], Dati[1], c, progress);
                    }}
                   // Importazioni.DeFi_GiacenzeL1_Rimanze(Portafogli,"pippo");
                 //   Prezzi.ScriviFileConversioneXXXEUR();
                    Importazioni.TransazioniAggiunte = i;
                    if (Importazioni.TransazioniAggiunte != 0) {
                        Principale.TabellaCryptodaAggiornare = true;
                    }

                }
                }

                } finally {
                    AttesaConnessione.Chiudi();
                }

                //Chiusura del documento di origine: uno scaricamento che non ha aggiunto nulla (nessuna
                //novità, o interruzione dell'utente) butta via il proprio NDJSON, altrimenti il registro si
                //riempirebbe di documenti a cui nessun movimento fa riferimento
                Importazioni.DocumentoFonteCorrente = 0;
                DocumentiFonte.ChiudiSessione(IdDocumentoDefi);
                DocumentiFonte.ChiudiRegistrazione(
                        new DocumentiFonte.Registrazione(IdDocumentoDefi, true), Importazioni.TransazioniAggiunte);

                progress.dispose();

            }
        };
        progress.SetThread(thread);
        thread.start();
        progress.setVisible(true);
        //progress parte in modalità esclusiva quindi le istruzioni qua sotto non vengono eseguite fino a che la finestra non viene chiusa
        Importazioni.ConvertiScambiLPinDepositiPrelievi();
        CorreggiGiacenzeCronos();
         Messaggi.SuccessMessage("Importazione Terminata",
                 "Importazione Terminata <br>Sono stati inseriti " + Importazioni.TransazioniAggiunte + " nuovi movimenti"
                 + TokenTruffa.Resoconto(TokenMarcati), this);
        PopolaTabella();
        c.setCursor(Cursor.getDefaultCursor());

    }
 
    private void CorreggiGiacenzeCronos() {
         Component c = this;
        Download progress = new Download();
        progress.setLocationRelativeTo(this);
                Thread thread;
        thread = new Thread() {
            /** Applica {@link Importazioni#GiacenzeCRO_Sistema} a tutti i wallet su rete Cronos. */
            public void run() {
                //Importazioni.GiacenzeCRO_Sistema("", c, progress, thread);
                        for (String v : Mappa_Wallet.keySet()) {
                            if (v.contains("(CRO)")){
                              //  System.out.println(v);
                                Importazioni.GiacenzeCRO_Sistema(v, c, progress);
                            }
            //Mappa_Wallet.put(v[3], v[1]);
        }
             //   Importazioni.GiacenzeCRO_Sistema("<indirizzo wallet>", c, progress);//da gestire il wallet
                progress.dispose();
                //in teoria dovrei trovarli e gestirli in automatico
                //in qualche variabile dovrei avere l'elenco dei wallet da cui estrarre solo quelli su rete CRO
            }
         };
        progress.SetThread(thread);
        thread.start();
        progress.setVisible(true);
    }

    private void formWindowOpened(java.awt.event.WindowEvent evt) {//GEN-FIRST:event_formWindowOpened
        LeggiFileWallets();
        PopolaTabella();
    }//GEN-LAST:event_formWindowOpened

    /**
     * Rimuove il wallet selezionato con un solo dialogo: la casella, presente solo se il wallet ha movimenti, cancella
     * anche quelli (stessa regola di prima, {@link Funzioni#CancellaMovimentazioniXWallet}, e diventa definitivo con Salva).
     */
    private void Bottone_RimuoviWalletActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_RimuoviWalletActionPerformed
        int[] righe = RigheSelezionate();
        if (righe.length != 1) {
            Messaggi.WarningMessage("Nessun Wallet selezionato",
                 "Attenzione! <br>Devi selezionare un Wallet per poterlo eliminare", this);
            return;
        }
        String walletAddress = Valore(righe[0], GestioneWallets.COL_WALLET);
        String walletRete    = Valore(righe[0], GestioneWallets.COL_RETE);
        // chiave primaria del DB (es. "0x1234..._ETH" oppure "xpub6..._BTC")
        String walletReteKey = walletAddress + "_" + walletRete;
        // formato usato nella colonna wallet dei movimenti (es. "0x1234... (ETH)")
        String walletStringa = walletAddress + " (" + walletRete + ")";
        int movimenti = GestioneWallets.ContaMovimenti(MappaCryptoWallet.values(), walletStringa);
        Reti.Rete r = Reti.Get(walletRete);

        AppDialog.Builder dialogo = AppDialog.builder(this)
                .windowTitle("Rimuovi wallet")
                .bodyTitle("Rimuovi wallet")
                .showTitleInBody(false)
                .theme()
                .type(AppDialog.DialogType.INFO)
                .message("")
                .details("Togliere dall'elenco il wallet <b>" + GestioneWallets.Abbrevia(walletAddress,
                        GestioneWallets.isWalletBtcMultiIndirizzo(walletAddress, walletRete)) + "</b> su "
                        + (r == null ? walletRete : r.nome()) + "?");
        if (movimenti > 0) {
            dialogo.checkBoxField(movimenti == 1 ? "Elimina anche il movimento importato da questo wallet"
                    : "Elimina anche i " + movimenti + " movimenti importati da questo wallet");
        }
        AppDialog.DialogResult result = dialogo
                .action(AppDialog.DialogAction.builder("cancel", "Annulla")
                        .role(AppDialog.ActionRole.SECONDARY)
                        .build())
                .action(AppDialog.DialogAction.builder("si", "Rimuovi")
                        .role(AppDialog.ActionRole.DANGER)
                        .build())
                .showDialog();

        if (result != null && result.isAction("si")) {
            DatabaseH2.Pers_Wallets_Cancella(walletReteKey);
            if (GestioneWallets.isWalletBtcMultiIndirizzo(walletAddress, walletRete)) {
                DatabaseH2.Pers_WalletBtcIndirizzi_Scrivi(walletAddress, java.util.Set.of());
            }
            PopolaTabella();
            if (movimenti > 0 && result.isChecked()) {
                int movEliminati = Funzioni.CancellaMovimentazioniXWallet(walletStringa, 0, 0);
                if (movEliminati > 0) {
                    Principale.TabellaCryptodaAggiornare = true;
                    Messaggi.SuccessMessage("Cancellazione transazioni Crypto terminata",
                            "Numero movimenti cancellati : " + movEliminati + "<br>Ricordarsi di Salvare per non perdere le modifiche fatte sui movimenti.", this);
                }
            }
        }
    }//GEN-LAST:event_Bottone_RimuoviWalletActionPerformed

    private void Bottone_AggiornaActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_AggiornaActionPerformed
        AggiornaWallets(null);
    }//GEN-LAST:event_Bottone_AggiornaActionPerformed

    private void formWindowClosed(java.awt.event.WindowEvent evt) {//GEN-FIRST:event_formWindowClosed
        // TODO add your handling code here:
    }//GEN-LAST:event_formWindowClosed

    private void formWindowGainedFocus(java.awt.event.WindowEvent evt) {//GEN-FIRST:event_formWindowGainedFocus
        // TODO add your handling code here:
    }//GEN-LAST:event_formWindowGainedFocus

    private void Bottone_AggiornaSelezionatiActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_AggiornaSelezionatiActionPerformed
        int[] righe = RigheSelezionate();
        if (righe.length == 0) return;
        List<String> selezionati = new ArrayList<>();
        for (int modelRow : righe) {
            String wallet = Valore(modelRow, GestioneWallets.COL_WALLET);
            String blocco = Valore(modelRow, GestioneWallets.COL_BLOCCO);
            String rete = Valore(modelRow, GestioneWallets.COL_RETE);
            selezionati.add(wallet+";"+blocco+";"+rete);
        }
        AggiornaWallets(selezionati);
    }//GEN-LAST:event_Bottone_AggiornaSelezionatiActionPerformed

    private void Bottone_AltroActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_AltroActionPerformed
        MenuAzioni().show(Bottone_Altro, 0, Bottone_Altro.getHeight());
    }//GEN-LAST:event_Bottone_AltroActionPerformed

    private void Bottone_ChiudiActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_Bottone_ChiudiActionPerformed
        dispose();
    }//GEN-LAST:event_Bottone_ChiudiActionPerformed

    /** <i>Indirizzi del wallet BTC</i>: il menu la offre solo per un wallet Bitcoin con un nome al posto dell'indirizzo. */
    private void IndirizziBTC() {
        int[] righe = RigheSelezionate();
        if (righe.length != 1) return;
        String Wallet = Valore(righe[0], GestioneWallets.COL_WALLET);
        String Rete = Valore(righe[0], GestioneWallets.COL_RETE);
        if (!GestioneWallets.IndirizziBtc(Wallet, Rete).attiva()) return;
        GUI_WalletBtcIndirizzi.Mostra(Wallet, this);
        PopolaTabella();
        SelezionaWallet(Wallet, Rete);
    }

    /** <i>Cerca token mai spostati</i>: il menu la offre solo per i wallet letti dai nodi pubblici. */
    private void CercaToken() {
        int[] righe = RigheSelezionate();
        if (righe.length != 1) return;
        String Wallet = Valore(righe[0], GestioneWallets.COL_WALLET);
        String Rete = Valore(righe[0], GestioneWallets.COL_RETE);
        String Blocco = Valore(righe[0], GestioneWallets.COL_BLOCCO);
        if (!GestioneWallets.LettoDaiNodiPubblici(Rete)) return;
        long UltimoBlocco = 0;
        try {
            UltimoBlocco = Long.parseLong(Blocco.trim());
        } catch (NumberFormatException ex) {
            //nessun movimento importato: la ricerca e' tutta scaricamento normale (NodoPubblicoDefi.CercaToken)
        }
        List<String> Token = GUI_CercaTokenWallet.Mostra(Wallet, Rete, this);
        if (Token.isEmpty()) return;
        NodoPubblicoDefi.ImpostaRicercaToken(new NodoPubblicoDefi.RicercaToken(Rete, Wallet, Token, UltimoBlocco));
        try {
            AggiornaWallets(List.of(Wallet + ";" + UltimoBlocco + ";" + Rete));
        } finally {
            NodoPubblicoDefi.ImpostaRicercaToken(null);
        }
    }

    /**
     * Migra i wallet dal vecchio file {@code Wallets.db} (formato {@code IndirizzoWallet;Rete} per
     * riga) al database, se il file esiste ancora. Passo di compatibilità con versioni precedenti
     * del programma, quando i wallet non erano ancora persistiti nel database.
     */
    public static void LeggiFileWallets() {

            //Il file wallet è così composto
            //IndirizzoWallet;Rete;
            //la mappa che andrò a generare invece sarà
            //key:IndirizzoWallet_Rete
            //Dati:IndirizzoWallet;Rete
            File file = new File("Wallets.db");
          /*  if (!file.exists()) {
                //Se il file non esiste adesso lo creo ma successivamente non lo farò più, i dati verranno infatti messi nel database
                file.createNewFile();
            }*/
            if (file.exists()) {
                //Se il file esiste recupero i dati e lo metto nel database
                //successivamente leggerò i dati dal database
                String riga;
                try (FileReader fire = new FileReader("Wallets.db"); BufferedReader bure = new BufferedReader(fire);) {
                    while ((riga = bure.readLine()) != null) {
                        String rigaSplittata[] = riga.split(";");
                        if (rigaSplittata.length == 2) {
                            DatabaseH2.Pers_Wallets_Scrivi(rigaSplittata[0], rigaSplittata[1]);
                        }
                    }     
                } catch (FileNotFoundException ex) {
                    Logger.getLogger(GUI_GestioneWallets.class.getName()).log(Level.SEVERE, null, ex);
                } catch (IOException ex) {
                    Logger.getLogger(GUI_GestioneWallets.class.getName()).log(Level.SEVERE, null, ex);
                }
                //A questo punto devo cancellare il file, ho salvato tutto nel database
                file.delete();

            }
            
            //Leggo i dati dal database
        //    MappaWallets=DatabaseH2.Pers_Wallets_LeggiTabella();
            

       
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton Bottone_Aggiorna;
    private javax.swing.JButton Bottone_AggiornaSelezionati;
    private javax.swing.JButton Bottone_AggiungiWallet;
    private javax.swing.JButton Bottone_Altro;
    private javax.swing.JButton Bottone_Chiudi;
    private javax.swing.JButton Bottone_RimuoviWallet;
    private javax.swing.JLabel Label_Riepilogo;
    private javax.swing.JLabel Label_Selezione;
    private javax.swing.JPanel Pannello_Azioni;
    private javax.swing.JPanel Pannello_Barra;
    private javax.swing.JPanel Pannello_Stato;
    private javax.swing.JPanel Pannello_Tabella;
    private javax.swing.JScrollPane ScrollPaneTabellaWallets;
    private javax.swing.JSeparator Separatore_Azioni;
    private javax.swing.JTable TabellaWallets;
    private javax.swing.JTextField TextField_Cerca;
    // End of variables declaration//GEN-END:variables
}
