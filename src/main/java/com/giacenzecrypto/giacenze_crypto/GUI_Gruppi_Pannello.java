package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale_GruppiWalletRW.*;
import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import com.giacenzecrypto.giacenze_crypto.Principale_GruppiVista.Bollo;
import com.giacenzecrypto.giacenze_crypto.Principale_GruppiVista.Destinazione;
import com.giacenzecrypto.giacenze_crypto.Principale_GruppiVista.Foto;
import com.giacenzecrypto.giacenze_crypto.Principale_GruppiVista.Gruppo;
import com.giacenzecrypto.giacenze_crypto.Principale_GruppiVista.Wallet;
import com.giacenzecrypto.giacenze_crypto.Principale_RT_Vista.StatoAnno;
import com.giacenzecrypto.giacenze_crypto.SezioniUI.Colore;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Window;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

/**
 * La pagina <i>Gruppi wallet</i> di Opzioni, scritta a mano (27/12/2026): in alto quattro riquadri che filtrano, sotto i gruppi con i loro wallet, a destra il gruppo
 * scelto con i periodi, il bollo e la società. I wallet da classificare hanno una vista loro, con il gruppo proposto. I testi e le regole sono in
 * {@link Principale_GruppiVista}.
 *
 * <p>Regole da non rompere:</p>
 * <ul>
 * <li>Ogni modifica si scrive subito, passa da {@link Principale_GruppiVista} e dà la {@link Foto} di prima: è quella che <i>Rimetti com'era</i> rimette.</li>
 * <li>Gruppo e wallet scelti si ritrovano con il loro nome, mai per indice di riga.</li>
 * <li>Le tabelle si leggono e basta: niente si cambia con un clic su una cella (B36, il tasto destro cambiava il bollo).</li>
 * </ul>
 */
final class GUI_Gruppi_Pannello extends JPanel {

    private static final long serialVersionUID = 1L;

    /** Quello che la pagina chiede alla finestra principale. */
    interface Azioni {
        /** Uno o più wallet hanno cambiato gruppo: si rifanno i calcoli. */
        void WalletSpostati();

        /** Sono cambiati il bollo, i periodi o i dati della società: cambia il W/RW, le plusvalenze no. */
        void RighiCambiati();

        /** Un gruppo ha un altro nome. */
        void NomeCambiato();

        /** Transazioni con i soli movimenti di questo gruppo. */
        void VediMovimenti(Gruppo g);

        /** Il menu del tasto destro delle tabelle. */
        void Menu(JTable tabella, MouseEvent e);
    }

    enum Vista { TUTTI, DA_CLASSIFICARE, CON_PERIODI, BOLLO_PAGATO }

    private static final int NOME = 0, NUMERO = 1, WALLET = 2, MOVIMENTI = 3, RIGHI = 4, BOLLO = 5, STATO = 6, SISTEMARE = 7, CERCA = 8, ID = 9;
    private static final int W_NOME = 0, W_RETE = 1, W_MOVIMENTI = 2, W_PRIMO = 3, W_ULTIMO = 4, W_CHIAVE = 5;
    private static final int D_NOME = 0, D_RETE = 1, D_MOVIMENTI = 2, D_ULTIMO = 3, D_GRUPPO = 4, D_PERCHE = 5, D_CHIAVE = 6;
    private static final int ALTEZZA_INTESTAZIONE = 30;
    private static final String GRUPPI = "gruppi", CLASSIFICA = "classifica", VUOTO = "vuoto";

    private final transient Azioni azioni;
    private final JButton rimetti = SezioniUI.Bottone("Rimetti com'era", "Annulla", "Torna a com'era prima di questa modifica");
    private final transient Striscia striscia = new Striscia(Colore.BLU, rimetti);
    private final CarteAnni carte = new CarteAnni(this, 150);
    private final JTextField cerca = new JTextField(17);
    private final CardLayout carteCentro = new CardLayout();
    private final JPanel centro = new JPanel(carteCentro), sinistra = Bordo(0, 12), destra = new JPanel(new Pila(10));
    private final JLabel titoloWallet = Testuale(Grande(" ", 1f)), titoloVuoto = Grande(" ", 2f), nota = Testuale(MascheraUI.EtichettaPiccola(" "));
    private final JTextArea testoVuoto = GUI_Dashboard.TestoACapo("");
    private final JButton sposta = SezioniUI.Bottone("Sposta in un altro gruppo", "FrecceContrapposte", "Vale per i wallet selezionati"), accetta = SezioniUI.Bottone("Accetta le proposte", "Conferma", null);
    private JScrollPane colonnaDestra;

    private final DefaultTableModel modello = Modello(Set.of(WALLET, MOVIMENTI, RIGHI), "Gruppo", "N.", "Wallet", "Movimenti", "Righi", "Bollo", "Stato estero", "", "Cerca", "Id");
    private final DefaultTableModel modelloWallet = Modello(Set.of(W_MOVIMENTI), "Wallet", "Rete", "Movimenti", "Primo", "Ultimo", "Chiave");
    private final DefaultTableModel modelloDaDire = Modello(Set.of(D_MOVIMENTI), "Wallet", "Rete", "Movimenti", "Ultimo", "Gruppo proposto", "Perché", "Chiave");
    private final JTable elenco = new JTable(modello), tabellaWallet = new JTable(modelloWallet), daDire = new JTable(modelloDaDire);
    //Un sorter solo per tutta la vita di ogni tabella: il filtro per colonna di Tabelle si aggancia al primo che trova
    private final transient TableRowSorter<DefaultTableModel> ordine = new TableRowSorter<>(modello), ordineWallet = new TableRowSorter<>(modelloWallet), ordineDaDire = new TableRowSorter<>(modelloDaDire);
    private final JScrollPane scorri = new JScrollPane(elenco), scorriWallet = new JScrollPane(tabellaWallet), scorriDaDire = new JScrollPane(daDire);
    private transient Tabelle_PopupSelezioneMultipla popup;

    private final JPanel dentroScelto = Bordo(0, 0), dentroPeriodi = Bordo(0, 0), dentroBollo = Bordo(0, 0), dentroSocieta = Bordo(0, 0);
    private final JPanel schedaScelto = Riquadro(dentroScelto, 12), schedaPeriodi = MascheraUI.Scheda("I periodi", dentroPeriodi, null), schedaBollo = MascheraUI.Scheda("Imposta di bollo", dentroBollo, null),
            schedaSocieta = MascheraUI.Scheda("La società", dentroSocieta, null);
    private final EffettoSpostamento effetto = new EffettoSpostamento(null, false);
    private final JPanel schedaEffetto = MascheraUI.Scheda("Che cosa cambia", effetto, null);

    private transient List<Gruppo> gruppi = List.of(), righe = List.of();
    private transient List<String> presentati = List.of(), presentatiRt = List.of();
    private transient LocalDate oggi = LocalDate.now();
    private Vista vista = Vista.TUTTI;
    private String scelto, walletScelto, destinazione;
    private boolean riempimento;
    private transient Foto prima;
    private String fatto = "", conseguenza = "";

    GUI_Gruppi_Pannello(Azioni azioni) {
        this.azioni = azioni;
        PreparaTabelle();
        setLayout(new BorderLayout(0, 10));
        setBorder(BorderFactory.createEmptyBorder(14, 18, 12, 18));
        rimetti.addActionListener(e -> Rimetti());
        JPanel alto = new JPanel(new Pila(10));
        alto.setOpaque(false);
        for (JComponent x : new JComponent[] {Testata(), striscia, carte}) alto.add(x);
        add(alto, BorderLayout.NORTH);
        add(Centro(), BorderLayout.CENTER);
        ComponentAdapter misure = new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                if (e.getComponent() == GUI_Gruppi_Pannello.this) Larghezze();
                AltezzaElenco();
            }
        };
        addComponentListener(misure);
        sinistra.addComponentListener(misure);
        Icone.AdattaIconeAlTema(this);
    }

    // ------------------------------------------------------------------------------------------------ costruzione

    private static DefaultTableModel Modello(Set<Integer> numeri, String... colonne) {
        return new DefaultTableModel(colonne, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }

            @Override
            public Class<?> getColumnClass(int c) {
                return numeri.contains(c) ? Integer.class : Object.class;
            }
        };
    }

    private JPanel Testata() {
        String testo = "Ogni gruppo è un rigo del quadro W/RW. Con i costi separati per gruppo ha anche il suo LiFo.";
        JLabel piccola = Testuale(MascheraUI.EtichettaPiccola(testo));
        piccola.setMinimumSize(new Dimension(150, piccola.getPreferredSize().height));
        piccola.setToolTipText(testo);
        JPanel titoli = Bordo(0, 2);
        titoli.add(Grande("Gruppi wallet", 6f), BorderLayout.NORTH);
        titoli.add(piccola, BorderLayout.CENTER);
        cerca.putClientProperty("JTextField.placeholderText", "Cerca un gruppo o un wallet");
        cerca.putClientProperty("JTextField.showClearButton", true);
        cerca.setPreferredSize(new Dimension(cerca.getPreferredSize().width + 20, 30));
        ImportUI.AlCambiare(cerca, () -> {
            if (!riempimento) Riempi();
        });
        JButton guida = SezioniUI.Bottone("Guida", "Libro", null);
        guida.addActionListener(e -> DocumentiAiuto.Apri(DocumentiAiuto.OPZIONI_CALCOLO_RW, vista == Vista.DA_CLASSIFICARE ? "gruppi-da-classificare" : "gruppi-wallet-preconfigurati-e-bollo"));
        JPanel t = Bordo(12, 0);
        t.add(titoli, BorderLayout.CENTER);
        t.add(Fila(8, cerca, Piatto(guida, "Guida", "Apre il manuale di questa pagina")), BorderLayout.EAST);
        return t;
    }

    private JPanel Centro() {
        sposta.setPreferredSize(new Dimension(sposta.getPreferredSize().width, 30));
        sposta.addActionListener(e -> Sposta(Scelti()));
        JPanel giu = Bordo(0, 6);
        giu.add(new DueEstremi(SezioniUI.Fila(FlowLayout.LEFT, 0, titoloWallet), sposta), BorderLayout.NORTH);
        giu.add(scorriWallet, BorderLayout.CENTER);
        giu.setMinimumSize(new Dimension(200, 130));
        sinistra.add(scorri, BorderLayout.NORTH);
        sinistra.add(giu, BorderLayout.CENTER);

        Primario(accetta, "Accetta le proposte", "Conferma", "Sposta ogni wallet nel gruppo proposto, dopo una conferma");
        accetta.addActionListener(e -> Accetta());
        JPanel classifica = Bordo(0, 8);
        classifica.add(new DueEstremi(SezioniUI.Fila(FlowLayout.LEFT, 0, Grande("Wallet da classificare", 1f)), accetta), BorderLayout.NORTH);
        classifica.add(scorriDaDire, BorderLayout.CENTER);
        classifica.add(nota, BorderLayout.SOUTH);

        JPanel vuoto = new JPanel(new GridBagLayout());
        vuoto.setOpaque(false);
        testoVuoto.setForeground(MascheraUI.ColoreSecondario());
        JPanel testi = MascheraUI.Colonna(8, titoloVuoto, testoVuoto);
        testi.setPreferredSize(new Dimension(520, 90));
        vuoto.add(testi);
        vuoto.setMinimumSize(new Dimension(200, 90));

        centro.setOpaque(false);
        centro.add(sinistra, GRUPPI);
        centro.add(classifica, CLASSIFICA);
        centro.add(vuoto, VUOTO);
        destra.setOpaque(false);
        colonnaDestra = ColonnaDestra(this, destra);
        JPanel pieno = Bordo(14, 0);
        pieno.add(centro, BorderLayout.CENTER);
        pieno.add(colonnaDestra, BorderLayout.EAST);
        return pieno;
    }

    // ------------------------------------------------------------------------------------------------ tabelle

    private static final class Numero extends Cella {
        Numero() {
            super(Colonne.QUANTITA);
        }

        @Override
        String Testo(JTable t, Object valore, int r) {
            return valore instanceof Integer n ? Principale_SituazioneImport.Numero(n) : "";
        }
    }

    /** Un indirizzo accorciato: intero sta nel suggerimento. */
    private static Cella Nomi(int chiave) {
        return new Cella(Colonne.TESTO) {
            @Override
            String Suggerimento(JTable t, Object valore, int r, String testo) {
                return String.valueOf(t.getModel().getValueAt(r, chiave));
            }
        };
    }

    private static ColonnaPastiglie Pastiglie(int colonna, java.util.function.Function<String, Colore> colore) {
        return new ColonnaPastiglie() {
            @Override
            StatoAnno Stato(JTable t, int r) {
                String s = String.valueOf(t.getModel().getValueAt(r, colonna));
                return s.isEmpty() ? null : new StatoAnno(s, colore.apply(s), "");
            }
        };
    }

    private void Prepara(JTable t, String nome, TableRowSorter<DefaultTableModel> sorter, JScrollPane s, int[] nascoste, int[] ricerca, String... aiuti) {
        t.setName(nome);
        t.setRowSorter(sorter);
        Set<Integer> tutte = new LinkedHashSet<>();
        for (int i = 0; i < t.getModel().getColumnCount(); i++) tutte.add(i);
        t.putClientProperty("ColonneSenzaSomma", tutte);
        t.putClientProperty(Tabelle.PROP_COLONNE_RICERCA, ricerca);
        Tabelle.Tabelle_InizializzaHeader(t);
        Tabelle.ColoraTabellaSemplice(t);
        PreparaElenco(t, ALTEZZA_INTESTAZIONE);
        for (int i : tutte) ColonnaDi(t, i).setCellRenderer(t.getModel().getColumnClass(i) == Integer.class ? new Numero() : new Cella(Colonne.TESTO));
        SegueLarghezza(t, s, ALTEZZA_INTESTAZIONE);
        Tabelle.TooltipHeaderColonne(t, aiuti);
        Nascondi(t, nascoste);
        t.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                //il menu parla della riga sotto il mouse
                int r = t.rowAtPoint(e.getPoint());
                if (SwingUtilities.isRightMouseButton(e) && r >= 0 && !t.isRowSelected(r)) t.setRowSelectionInterval(r, r);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                azioni.Menu(t, e);
            }
        });
    }

    private void PreparaTabelle() {
        elenco.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabellaWallet.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        daDire.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        Prepara(elenco, "Gruppi_Elenco", ordine, scorri, new int[] {CERCA, ID}, new int[] {CERCA}, "Il nome con cui il gruppo compare nel quadro stampato", "Il numero del gruppo, che non cambia", "Quanti wallet ci sono dentro", null,
                "Quanti righi cripto fa nel W/RW, se in quel periodo ha avuto qualcosa", "Chi paga l'imposta di bollo sulle cripto", "Quello della società che tiene la liquidità, oggi", null, null, null);
        ColonnaDi(elenco, BOLLO).setCellRenderer(new ColonnaPastiglie() {
            private final Cella testo = new Cella(Colonne.TESTO);

            @Override
            StatoAnno Stato(JTable t, int r) {
                String s = String.valueOf(t.getModel().getValueAt(r, BOLLO));
                return s.equals(Bollo.TUO.testo) ? null : new StatoAnno(s, s.equals(Bollo.PAGATO.testo) ? Colore.VERDE : Colore.BLU, "");
            }

            //il caso di tutti non ha bisogno di un colore
            @Override
            public java.awt.Component getTableCellRendererComponent(JTable t, Object v, boolean scelta, boolean fuoco, int riga, int colonna) {
                return Bollo.TUO.testo.equals(v) ? testo.getTableCellRendererComponent(t, v, scelta, fuoco, riga, colonna) : super.getTableCellRendererComponent(t, v, scelta, fuoco, riga, colonna);
            }
        });
        ColonnaDi(elenco, SISTEMARE).setCellRenderer(Pastiglie(SISTEMARE, s -> Colore.ARANCIO));
        Prepara(tabellaWallet, "Gruppi_Wallet", ordineWallet, scorriWallet, new int[] {W_CHIAVE}, new int[] {W_CHIAVE}, "L'exchange, o l'indirizzo accorciato", "La blockchain dell'indirizzo", null, "Il giorno del primo movimento", "Il giorno dell'ultimo movimento", null);
        ColonnaDi(tabellaWallet, W_NOME).setCellRenderer(Nomi(W_CHIAVE));
        Prepara(daDire, "Gruppi_DaClassificare", ordineDaDire, scorriDaDire, new int[] {D_CHIAVE}, new int[] {D_CHIAVE, D_GRUPPO}, "L'exchange, o l'indirizzo accorciato", "La blockchain dell'indirizzo", null, "Il giorno dell'ultimo movimento",
                "Dove lo metterebbe il programma", null, null);
        ColonnaDi(daDire, D_NOME).setCellRenderer(Nomi(D_CHIAVE));
        ColonnaDi(daDire, D_GRUPPO).setCellRenderer(Pastiglie(D_GRUPPO, s -> Colore.BLU));
        //il numero del gruppo in ordine di numero, non di testo
        ordine.setComparator(NUMERO, java.util.Comparator.comparing((Object o) -> Integer.parseInt(String.valueOf(o).replaceAll("\\D", "0"))));
        Larghezze();

        elenco.getSelectionModel().addListSelectionListener(e -> {
            String id = Chiave(elenco, ID);
            if (e.getValueIsAdjusting() || riempimento || id == null || id.equals(scelto)) return;
            scelto = id;
            RiempiWallet();
            MostraScelto();
        });
        tabellaWallet.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !riempimento) Pulsanti();
        });
        daDire.getSelectionModel().addListSelectionListener(e -> {
            String w = Chiave(daDire, D_CHIAVE);
            if (e.getValueIsAdjusting() || riempimento || w == null || w.equals(walletScelto)) return;
            walletScelto = w;
            destinazione = null;
            MostraScelto();
        });
    }

    /** Su una finestra stretta spariscono prima le colonne che si leggono anche a destra. */
    private void Larghezze() {
        int w = getWidth();
        boolean stretta = w > 0 && w < 1330, minima = w > 0 && w < 1060;
        Colonna(elenco, NOME, "Gruppo", 130, 220, null);
        Colonna(elenco, NUMERO, "N.", 42, 50, null);
        Colonna(elenco, WALLET, "Wallet", 56, 66, null);
        Colonna(elenco, MOVIMENTI, "Movimenti", 76, 88, null);
        Colonna(elenco, RIGHI, "Righi " + Principale_GruppiVista.Anno(oggi), 74, 82, null);
        Colonna(elenco, BOLLO, "Bollo", 134, 142, null);
        Colonna(elenco, STATO, "Stato estero", 96, 140, null);
        Colonna(elenco, SISTEMARE, "", 108, 114, null);
        if (stretta) Nascondi(elenco, NUMERO, STATO);
        if (minima) Nascondi(elenco, MOVIMENTI, SISTEMARE);
        AdattaScorrimento(elenco, scorri, ALTEZZA_INTESTAZIONE);
        Colonna(tabellaWallet, W_NOME, "Wallet", 130, 230, null);
        Colonna(tabellaWallet, W_RETE, "Rete", 70, 120, null);
        Colonna(tabellaWallet, W_MOVIMENTI, "Movimenti", 76, 88, null);
        Colonna(tabellaWallet, W_PRIMO, "Primo", 84, 96, null);
        Colonna(tabellaWallet, W_ULTIMO, "Ultimo", 84, 96, null);
        AdattaScorrimento(tabellaWallet, scorriWallet, ALTEZZA_INTESTAZIONE);
        Colonna(daDire, D_NOME, "Wallet", 120, 160, null);
        Colonna(daDire, D_RETE, "Rete", 60, 90, null);
        Colonna(daDire, D_MOVIMENTI, "Movimenti", 76, 88, null);
        Colonna(daDire, D_ULTIMO, "Ultimo", 84, 96, null);
        Colonna(daDire, D_GRUPPO, "Gruppo proposto", 124, 150, null);
        Colonna(daDire, D_PERCHE, "Perché", 180, 300, null);
        if (minima) Nascondi(daDire, D_PERCHE);
        AdattaScorrimento(daDire, scorriDaDire, ALTEZZA_INTESTAZIONE);
    }

    private static String Chiave(JTable t, int colonna) {
        int r = t.getSelectedRow();
        return r < 0 ? null : String.valueOf(t.getModel().getValueAt(t.convertRowIndexToModel(r), colonna));
    }

    // ------------------------------------------------------------------------------------------------ riempimento

    /** Rilegge gruppi, movimenti e dichiarazioni. Da chiamare quando la pagina si apre. */
    void Aggiorna() {
        oggi = LocalDate.now();
        java.util.Collection<Dichiarazioni.Dichiarazione> archivio = OpzioniUI.Archivio();
        presentati = Principale_GruppiVista.Presentati(archivio, Dichiarazioni.Famiglia.RW);
        presentatiRt = Principale_GruppiVista.Presentati(archivio, Dichiarazioni.Famiglia.RT);
        //mentre la pagina era chiusa può essere cambiato un'opzione del W/RW o un prezzo
        effetto.Dimentica();
        Rileggi();
    }

    private void Rileggi() {
        gruppi = Principale_GruppiVista.Leggi(Principale.MappaCryptoWallet.values());
        striscia.Mostra(prima == null ? "" : fatto, prima == null ? "" : conseguenza);
        Mostra();
    }

    private Gruppo DaClassificare() {
        return gruppi.stream().filter(Gruppo::DaClassificare).findFirst().orElse(null);
    }

    private List<Gruppo> Di(Vista v) {
        int anno = Principale_GruppiVista.Anno(oggi);
        return switch (v) {
            case TUTTI -> gruppi;
            case DA_CLASSIFICARE -> gruppi.stream().filter(Gruppo::DaClassificare).toList();
            case CON_PERIODI -> gruppi.stream().filter(g -> !g.periodi().isEmpty()).toList();
            case BOLLO_PAGATO -> gruppi.stream().filter(g -> g.DiChiE(anno) != Bollo.TUO).toList();
        };
    }

    private void Mostra() {
        Riquadri();
        Larghezze();
        Riempi();
        Icone.AdattaIconeAlTema(this);
        revalidate();
        repaint();
    }

    private void Riquadri() {
        int anno = Principale_GruppiVista.Anno(oggi);
        Map<String, String[]> m = new LinkedHashMap<>();
        List<Gruppo> veri = gruppi.stream().filter(g -> !g.DaClassificare()).toList();
        int fuori = DaClassificare() == null ? 0 : DaClassificare().wallet().size();
        m.put(Vista.TUTTI.name(), new String[] {"Tutti i gruppi", String.valueOf(veri.size()), Principale_GruppiVista.Quanti(veri.stream().mapToInt(g -> g.wallet().size()).sum())});
        m.put(Vista.DA_CLASSIFICARE.name(), new String[] {"Da classificare", String.valueOf(fuori), fuori == 0 ? "tutti hanno un gruppo" : fuori == 1 ? "wallet senza un gruppo" : "wallet in un rigo solo"});
        m.put(Vista.CON_PERIODI.name(), new String[] {"Con periodi", String.valueOf(Di(Vista.CON_PERIODI).size()), "cripto o liquidità"});
        m.put(Vista.BOLLO_PAGATO.name(), new String[] {"Bollo già pagato", String.valueOf(Di(Vista.BOLLO_PAGATO).size()), "nel " + anno + ", anche in parte"});
        carte.Riempi(new ArrayList<>(m.keySet()), k -> new CartaAnno(m.get(k)[0], m.get(k)[1], Testuale(MascheraUI.EtichettaPiccola(m.get(k)[2]))), k -> Vai(Vista.valueOf(k)));
        carte.Accendi(vista.name());
    }

    private void Vai(Vista v) {
        vista = v;
        carte.Accendi(v.name());
        Riempi();
    }

    private void Riempi() {
        int anno = Principale_GruppiVista.Anno(oggi);
        righe = Di(vista);
        Gruppo fuori = DaClassificare();
        riempimento = true;
        try {
            GUI_CoperturaRapporti.Riempi(ordine, modello, () -> {
                for (Gruppo g : righe) {
                    modello.addRow(new Object[] {g.nome(), g.id().replaceAll("\\D", ""), g.wallet().size(), g.Movimenti(), g.Tratti(anno).size(), g.DiChiE(anno).testo, g.StatoEstero(oggi), g.DaClassificare() ? "Da sistemare" : "",
                            g.nome() + " " + g.id() + " " + String.join(" ", g.wallet().stream().map(Wallet::nome).toList()), g.id()});
                }
            });
            GUI_CoperturaRapporti.Riempi(ordineDaDire, modelloDaDire, () -> {
                if (fuori == null) return;
                for (Wallet w : fuori.wallet()) {
                    Destinazione d = Principale_GruppiVista.Proposta(w, gruppi);
                    modelloDaDire.addRow(new Object[] {w.Corto(), w.Rete(), w.movimenti(), w.ultimo(), d == null ? "" : d.nome(), d == null ? "Lo decidi tu" : d.perche(), w.nome()});
                }
            });
            //Il popup dei filtri vuole una finestra: si crea quando la pagina è già in una
            if (popup == null && Finestra() != null) popup = new Tabelle_PopupSelezioneMultipla(Finestra());
            GUI_CoperturaRapporti.Filtra(elenco, cerca, popup);
            GUI_CoperturaRapporti.Filtra(daDire, cerca, popup);
            Riseleziona(elenco, ID, scelto);
            scelto = Chiave(elenco, ID);
            String era = walletScelto;
            Riseleziona(daDire, D_CHIAVE, walletScelto);
            walletScelto = Chiave(daDire, D_CHIAVE);
            if (walletScelto == null || !walletScelto.equals(era)) destinazione = null;
        } finally {
            riempimento = false;
        }
        int proposte = Proposte().size();
        accetta.setVisible(proposte > 0);
        accetta.setText(proposte == 1 ? "Accetta la proposta" : "Accetta le " + proposte + " proposte");
        accetta.setPreferredSize(null);
        accetta.setPreferredSize(new Dimension(accetta.getPreferredSize().width + 8, 32));
        nota.setText("Finché non hanno un gruppo stanno tutti insieme, in un rigo solo del W/RW.");
        boolean classifica = vista == Vista.DA_CLASSIFICARE, niente = classifica ? fuori == null : righe.isEmpty();
        if (niente) {
            titoloVuoto.setText(gruppi.isEmpty() ? "Nessun wallet" : classifica ? "Tutti i wallet hanno un gruppo" : vista == Vista.CON_PERIODI ? "Nessun gruppo ha dei periodi" : "Nessun bollo già pagato");
            testoVuoto.setText(gruppi.isEmpty() ? "I wallet compaiono qui con i loro primi movimenti." : classifica ? "Un wallet nuovo comparirà qui, con un gruppo proposto se il programma lo riconosce."
                    : vista == Vista.CON_PERIODI ? "Servono quando in un gruppo cambia qualcosa: chi paga il bollo, la società, o il conto che chiude." : "Nel " + anno + " il bollo di tutti i gruppi lo paghi tu.");
        }
        carteCentro.show(centro, niente ? VUOTO : classifica ? CLASSIFICA : GRUPPI);
        RiempiWallet();
        AltezzaElenco();
        MostraScelto();
    }

    /** La riga di prima se si vede ancora, altrimenti la prima. */
    private static void Riseleziona(JTable t, int colonna, String chiave) {
        t.clearSelection();
        if (t.getRowCount() == 0) return;
        int riga = 0;
        for (int i = 0; i < t.getRowCount(); i++) if (t.getModel().getValueAt(t.convertRowIndexToModel(i), colonna).equals(chiave)) riga = i;
        t.setRowSelectionInterval(riga, riga);
        t.scrollRectToVisible(t.getCellRect(riga, 0, true));
    }

    private void RiempiWallet() {
        Gruppo g = Scelto();
        riempimento = true;
        try {
            GUI_CoperturaRapporti.Riempi(ordineWallet, modelloWallet, () -> {
                if (g != null) for (Wallet w : g.wallet()) modelloWallet.addRow(new Object[] {w.Corto(), w.Rete(), w.movimenti(), w.primo(), w.ultimo(), w.nome()});
            });
            GUI_CoperturaRapporti.Filtra(tabellaWallet, null, popup);
            if (tabellaWallet.getRowCount() > 0) tabellaWallet.setRowSelectionInterval(0, 0);
        } finally {
            riempimento = false;
        }
        titoloWallet.setText(g == null ? " " : g.DaClassificare() ? "I wallet da classificare" : "I wallet di " + g.nome());
        AdattaScorrimento(tabellaWallet, scorriWallet, ALTEZZA_INTESTAZIONE);
        Pulsanti();
    }

    private void Pulsanti() {
        int n = tabellaWallet.getSelectedRowCount();
        sposta.setEnabled(n > 0);
        sposta.setText(n > 1 ? "Sposta i " + n + " selezionati" : "Sposta in un altro gruppo");
        sposta.setPreferredSize(null);
        sposta.setPreferredSize(new Dimension(sposta.getPreferredSize().width, 30));
    }

    /** I gruppi prendono quello che serve, fino a poco più di metà: sotto devono restare i wallet di quello scelto. */
    private void AltezzaElenco() {
        int alta = elenco.getRowHeight(), spazio = sinistra.getHeight() <= 0 ? 400 : sinistra.getHeight();
        int ciStanno = Math.max(4, (spazio * 58 / 100 - ALTEZZA_INTESTAZIONE) / alta);
        int alte = ALTEZZA_INTESTAZIONE + Math.max(1, Math.min(ciStanno, modello.getRowCount())) * alta + 3;
        if (scorri.isPreferredSizeSet() && scorri.getPreferredSize().height == alte) return;
        scorri.setPreferredSize(new Dimension(100, alte));
        scorri.setMinimumSize(new Dimension(100, ALTEZZA_INTESTAZIONE + 3 * alta));
        SwingUtilities.invokeLater(this::revalidate);
    }

    private Gruppo Scelto() {
        return righe.stream().filter(g -> g.id().equals(scelto)).findFirst().orElse(null);
    }

    private List<Wallet> Scelti() {
        Gruppo g = Scelto();
        List<Wallet> l = new ArrayList<>();
        for (int r : tabellaWallet.getSelectedRows()) {
            String n = String.valueOf(modelloWallet.getValueAt(tabellaWallet.convertRowIndexToModel(r), W_CHIAVE));
            if (g != null) g.wallet().stream().filter(w -> w.nome().equals(n)).forEach(l::add);
        }
        return l;
    }

    // ------------------------------------------------------------------------------------------------ a destra

    private static JComponent Dato(String nome, String valore) {
        JPanel x = Bordo(0, 1);
        x.add(MascheraUI.EtichettaPiccola(nome), BorderLayout.NORTH);
        JLabel v = Testuale(new JLabel(" "));
        v.setText(valore);
        v.setToolTipText(SchedaUI.Suggerimento(valore));
        v.setMinimumSize(new Dimension(40, v.getPreferredSize().height));
        x.add(v, BorderLayout.CENTER);
        return x;
    }

    private static JPanel Griglia(JComponent... cc) {
        JPanel g = new JPanel(new GridLayout(0, 2, 14, 8));
        g.setOpaque(false);
        for (JComponent x : cc) g.add(x);
        return g;
    }

    private static JLabel Piccola(String testo) {
        JLabel l = Testuale(MascheraUI.EtichettaPiccola(" "));
        l.setText(testo);
        l.setToolTipText(SchedaUI.Suggerimento(testo));
        return l;
    }

    private void MostraScelto() {
        List<JComponent> l = new ArrayList<>();
        if (vista == Vista.DA_CLASSIFICARE) {
            DaDire(l);
        } else {
            Gruppo g = Scelto();
            if (g != null) DelGruppo(g, l);
            else if (!righe.isEmpty()) {
                Metti(dentroScelto, 8, List.of(MascheraUI.EtichettaPiccola("Niente con questa ricerca.")));
                l.add(schedaScelto);
            }
        }
        destra.removeAll();
        for (JComponent x : l) destra.add(x);
        Icone.AdattaIconeAlTema(destra);
        colonnaDestra.revalidate();
        colonnaDestra.repaint();
        SwingUtilities.invokeLater(() -> colonnaDestra.getVerticalScrollBar().setValue(0));
    }

    private void DelGruppo(Gruppo g, List<JComponent> l) {
        int anno = Principale_GruppiVista.Anno(oggi);
        List<JComponent> k = new ArrayList<>();
        k.add(Pillola(g.DaClassificare() ? new StatoAnno("Da sistemare", Colore.ARANCIO, "") : g.noto() ? new StatoAnno("Exchange conosciuto", Colore.BLU, "") : new StatoAnno("Gruppo tuo", Colore.GRIGIO, "")));
        k.add(Titolo(g.nome()));
        k.add(Piccola(g.id() + ", " + Principale_GruppiVista.Quanti(g.wallet().size()) + ", " + (g.Movimenti() == 1 ? "1 movimento" : Principale_SituazioneImport.Numero(g.Movimenti()) + " movimenti")));
        String stato = g.StatoEstero(oggi);
        k.add(Griglia(Dato("Nel W/RW " + anno, Principale_GruppiVista.Righi(g.Tratti(anno).size())), Dato("Bollo nel " + anno, g.DiChiE(anno).testo), Dato("Stato estero", stato.isEmpty() ? "-" : stato),
                Dato("Costi LiFo", Principale_GruppiVista.CostiPerGruppo() ? "Separati per gruppo" : "Insieme agli altri")));
        JPanel due = new JPanel(new GridLayout(1, 0, 8, 0));
        due.setOpaque(false);
        if (g.DaClassificare()) due.add(OpzioniUI.Pulsante("Classificali", "Classifica", true, () -> Vai(Vista.DA_CLASSIFICARE)));
        else due.add(OpzioniUI.Pulsante("Rinomina", "Modifica", false, () -> Rinomina(g)));
        due.add(OpzioniUI.Pulsante("Movimenti", "Occhio", false, () -> azioni.VediMovimenti(g)));
        k.add(due);
        Metti(dentroScelto, 9, k);
        l.add(schedaScelto);
        //fra quelli da classificare ci sono wallet diversi: un periodo o un bollo in comune non vorrebbe dire niente, se non l'ha già scritto l'utente
        if (g.DaClassificare() && g.periodi().isEmpty() && !g.bollo()) return;
        Periodi(g);
        l.add(schedaPeriodi);
        SchedaBollo(g);
        l.add(schedaBollo);
        if (g.noto() || !g.Finestre(TIPO_FIAT).isEmpty()) {
            Societa(g);
            l.add(schedaSocieta);
        }
    }

    private void Periodi(Gruppo g) {
        List<JComponent> k = new ArrayList<>(List.of(new StrisciaPeriodi(g, null, oggi, r -> Modifica(g, r))));
        for (String tipo : List.of(TIPO_CRYPTO, TIPO_FIAT)) for (Finestra f : g.Finestre(tipo)) k.add(RigaPeriodo(g, f));
        if (g.periodi().isEmpty()) k.add(OpzioniUI.Spento("Un rigo solo per tutto l'anno.\nI periodi servono quando cambia qualcosa: chi paga il bollo, la società, o il conto che chiude."));
        for (String a : Principale_GruppiVista.Avvisi(g.periodi())) {
            JTextArea t = GUI_Dashboard.TestoACapo(a);
            t.setForeground(Principale_GiacenzeaData_Maschera.Arancio());
            k.add(t);
        }
        k.add(OpzioniUI.Pulsante("Da un certo giorno è cambiato qualcosa", "Separa", false, () -> Dividi(g)));
        if (Principale_GruppiVista.DiversiDalProgramma(g)) k.add(SezioniUI.Fila(FlowLayout.LEFT, 0, SezioniUI.Leggero("Rimetti i periodi del programma", "Ripristina", "Toglie i tuoi e rimette quelli che il programma propone per " + g.nome(), () -> DelProgramma(g))));
        Metti(dentroPeriodi, 9, k);
    }

    private JComponent RigaPeriodo(Gruppo g, Finestra f) {
        boolean cripto = TIPO_CRYPTO.equals(f.riga[COL_TIPO]);
        String stato = Principale_GruppiVista.Paese(f.riga[COL_STATO_ESTERO]), id = f.riga[COL_IDENT_FISCALE] == null ? "" : f.riga[COL_IDENT_FISCALE].trim();
        String che = cripto ? BOLLO_SI.equals(f.riga[COL_BOLLO]) ? "Cripto, bollo già pagato" : "Cripto, il bollo lo paghi tu" : "Liquidità, " + (stato.isEmpty() ? "senza Stato estero" : stato) + (id.isEmpty() ? "" : ", " + id);
        JPanel r = Bordo(8, 0), testi = Bordo(0, 1);
        testi.add(Testuale(Grande(Principale_GruppiVista.Quando(f), 0f)), BorderLayout.NORTH);
        testi.add(Piccola(che), BorderLayout.CENTER);
        r.add(testi, BorderLayout.CENTER);
        r.add(ImportUI.AlCentro(SezioniUI.Leggero("Modifica", "Modifica", null, () -> Modifica(g, f.riga))), BorderLayout.EAST);
        return r;
    }

    private void SchedaBollo(Gruppo g) {
        String s = statoBolloPeriodi(g.id());
        boolean misto = s.equals(BOLLO_STATO_MISTI), si = s.equals(BOLLO_STATO_NESSUNO) ? g.bollo() : s.equals(BOLLO_STATO_TUTTI_SI);
        List<JComponent> k = new ArrayList<>();
        if (misto) {
            k.add(OpzioniUI.Spento("Cambia da un periodo all'altro, quindi si sceglie nei periodi qui sopra."));
        } else {
            Interruttore i = new Interruttore("Il bollo è già pagato dall'intermediario", si);
            i.addActionListener(e -> CambiaBollo(g, i.isSelected()));
            k.add(SezioniUI.Fila(FlowLayout.LEFT, 0, i, javax.swing.Box.createHorizontalStrut(8), new JLabel("È già pagato dall'intermediario")));
            k.add(OpzioniUI.Spento(si ? "Il rigo di questo gruppo ha imposta zero." : "Se lo accendi, il rigo di questo gruppo ha imposta zero."));
        }
        Metti(dentroBollo, 7, k);
    }

    private void Societa(Gruppo g) {
        String[] p = g.Societa(oggi);
        List<JComponent> k = new ArrayList<>();
        if (p != null) k.add(Griglia(Dato("Stato estero", g.StatoEstero(oggi).isEmpty() ? "-" : g.StatoEstero(oggi)), Dato("Identificativo fiscale", p[COL_IDENT_FISCALE] == null || p[COL_IDENT_FISCALE].isBlank() ? "-" : p[COL_IDENT_FISCALE])));
        k.add(OpzioniUI.Spento("Serve per la liquidità in euro nel W/RW e per l'ISEE."));
        k.add(p == null ? OpzioniUI.Pulsante("Scrivi i dati", "Modifica", false, () -> Modifica(g, Principale_GruppiVista.Nuovo(g, TIPO_FIAT))) : OpzioniUI.Pulsante("Modifica i dati", "Modifica", false, () -> Modifica(g, p)));
        Metti(dentroSocieta, 8, k);
    }

    private void DaDire(List<JComponent> l) {
        Gruppo fuori = DaClassificare();
        Wallet w = fuori == null ? null : fuori.wallet().stream().filter(x -> x.nome().equals(walletScelto)).findFirst().orElse(null);
        if (w == null) {
            if (fuori != null) {
                Metti(dentroScelto, 8, List.of(MascheraUI.EtichettaPiccola("Niente con questa ricerca.")));
                l.add(schedaScelto);
            }
            return;
        }
        Destinazione proposta = Principale_GruppiVista.Proposta(w, gruppi);
        List<Destinazione> dove = new ArrayList<>();
        if (proposta != null) dove.add(proposta);
        for (Destinazione d : Principale_GruppiVista.Destinazioni(gruppi, fuori.id())) if (d.id() != null && (proposta == null || !d.id().equals(proposta.id()))) dove.add(d);
        if (destinazione == null || dove.stream().noneMatch(d -> d.id().equals(destinazione))) destinazione = proposta == null ? "" : proposta.id();
        JComboBox<String> quale = new JComboBox<>();
        if (proposta == null) quale.addItem("Scegli un gruppo");
        for (Destinazione d : dove) quale.addItem(d.nome() + (d == proposta ? " (proposto)" : ""));
        int salto = proposta == null ? 1 : 0;
        for (int i = 0; i < dove.size(); i++) if (dove.get(i).id().equals(destinazione)) quale.setSelectedIndex(i + salto);
        quale.setPreferredSize(new Dimension(10, 32));
        Destinazione scelta = dove.stream().filter(d -> d.id().equals(destinazione)).findFirst().orElse(null);
        JButton vai = OpzioniUI.Pulsante("Sposta nel gruppo", "FrecceContrapposte", true, () -> Esegui(List.of(w), destinazione, null));
        vai.setEnabled(scelta != null);
        quale.addActionListener(e -> {
            int i = quale.getSelectedIndex() - salto;
            destinazione = i < 0 ? "" : dove.get(i).id();
            SwingUtilities.invokeLater(this::MostraScelto);
        });
        List<JComponent> k = new ArrayList<>(List.of(Pillola(new StatoAnno("Da classificare", Colore.ARANCIO, "")), Titolo(w.Corto())));
        ((JComponent) k.get(1)).setToolTipText(SchedaUI.Suggerimento(w.nome()));
        k.add(Piccola((w.Rete().isEmpty() ? "" : w.Rete() + ", ") + (w.movimenti() == 1 ? "1 movimento, il " + FunzioniDate.DataItaliana(w.ultimo())
                : Principale_SituazioneImport.Numero(w.movimenti()) + " movimenti, dal " + FunzioniDate.DataItaliana(w.primo()) + " al " + FunzioniDate.DataItaliana(w.ultimo()))));
        k.add(MascheraUI.Campo("Mettilo nel gruppo", quale));
        k.add(vai);
        k.add(OpzioniUI.Pulsante("Un gruppo nuovo", "Nuovo", false, () -> Nuovo(w)));
        Metti(dentroScelto, 9, k);
        l.add(schedaScelto);
        if (scelta != null) {
            effetto.Mostra(List.of(w.nome()), scelta.id(), presentati, presentatiRt);
            l.add(schedaEffetto);
        }
    }

    // ------------------------------------------------------------------------------------------------ azioni

    private Map<String, Destinazione> Proposte() {
        Map<String, Destinazione> m = new LinkedHashMap<>();
        Gruppo fuori = DaClassificare();
        if (fuori != null) for (Wallet w : fuori.wallet()) {
            Destinazione d = Principale_GruppiVista.Proposta(w, gruppi);
            if (d != null) m.put(w.nome(), d);
        }
        return m;
    }

    private void Accetta() {
        Map<String, Destinazione> m = Proposte();
        if (m.isEmpty()) return;
        Map<String, Wallet> w = new LinkedHashMap<>();
        for (Wallet x : DaClassificare().wallet()) w.put(x.nome(), x);
        List<String> l = new ArrayList<>();
        m.forEach((n, d) -> l.add(w.get(n).Nome() + ": " + d.nome()));
        List<String> toccabili = Principale_GruppiVista.Toccabili(presentati, presentatiRt);
        String testo = "Ogni wallet va nel suo gruppo:\n" + String.join("\n", l.size() > 12 ? l.subList(0, 12) : l) + (l.size() > 12 ? "\ne altri " + (l.size() - 12) : "")
                + (toccabili.isEmpty() ? "" : "\n\nHai già presentato " + Principale_GruppiVista.Elenco(toccabili) + ": " + Principale_GruppiVista.PossonoCambiare() + ".") + "\n\nProcedere?";
        if (Dialoghi.showConfirmDialog(this, testo, "Accetta le proposte", javax.swing.JOptionPane.YES_NO_OPTION, javax.swing.JOptionPane.QUESTION_MESSAGE) != javax.swing.JOptionPane.YES_OPTION) return;
        TreeMap<String, BigDecimal> era = PerAnno();
        Foto f = new Foto(m.keySet(), List.of());
        m.forEach((n, d) -> DatabaseH2.Pers_GruppoWallet_Scrivi(n, d.id()));
        Spostati(f, m.size() == 1 ? w.get(m.keySet().iterator().next()).Nome() + " è passato in " + m.values().iterator().next().nome() + "." : m.size() + " wallet sono passati nei gruppi proposti.", era);
    }

    private void Sposta(List<Wallet> l) {
        Gruppo g = Scelto();
        if (g == null || l.isEmpty()) return;
        GUI_SpostaWallet.Dove d = GUI_SpostaWallet.Chiedi(Finestra(), l, g, gruppi, presentati, presentatiRt);
        if (d != null) Esegui(l, d.gruppo(), d.nomeNuovo());
    }

    /** Un gruppo nuovo per un wallet da classificare: basta il nome. */
    private void Nuovo(Wallet w) {
        String id = Principale_GruppiVista.PrimoLibero(gruppi);
        if (id == null) {
            Messaggi.InfoMessage("Gruppi finiti", "Tutti i gruppi hanno già un nome. Rinominane uno vuoto.", Finestra());
            return;
        }
        String nome = ChiediNome("Come si chiama il gruppo di " + w.Nome() + "?", "Un gruppo nuovo", "", id);
        if (nome != null) Esegui(List.of(w), id, nome);
    }

    /** @return {@code null} se l'utente ha rinunciato */
    private String ChiediNome(String domanda, String titolo, String adesso, String id) {
        String errore = "", testo = adesso;
        while (true) {
            testo = Dialoghi.showInputDialog(this, errore + domanda, titolo, javax.swing.JOptionPane.PLAIN_MESSAGE, testo);
            if (testo == null) return null;
            String no = Principale_GruppiVista.NonVa(testo, id);
            if (no.isEmpty()) return Principale_GruppiVista.PulisciNome(testo);
            errore = no + "\n\n";
        }
    }

    private static TreeMap<String, BigDecimal> PerAnno() {
        return Principale_GruppiVista.CostiPerGruppo() ? Principale_OpzioniVista.PerAnno(Principale.MappaCryptoWallet.values()) : new TreeMap<>();
    }

    /** Sposta i wallet, rifà i calcoli e lo dice nella striscia. */
    void Esegui(List<Wallet> l, String gruppo, String nomeNuovo) {
        TreeMap<String, BigDecimal> era = PerAnno();
        Foto f = Principale_GruppiVista.Sposta(l.stream().map(Wallet::nome).toList(), gruppo, nomeNuovo);
        String nome = gruppo.equals(GRUPPO_NON_CLASSIFICATI) ? "da classificare" : null;
        if (nome == null) {
            String[] a = DatabaseH2.Pers_GruppoAlias_Leggi(gruppo);
            nome = "in " + (a[1] == null || a[1].isBlank() ? gruppo : a[1].trim());
        } else {
            nome = "fra quelli " + nome;
        }
        if (vista != Vista.DA_CLASSIFICARE) scelto = gruppo;
        Spostati(f, l.size() == 1 ? l.get(0).Nome() + " è passato " + nome + "." : l.size() + " wallet sono passati " + nome + ".", era);
        if (nomeNuovo != null) azioni.NomeCambiato();
    }

    private void Spostati(Foto f, String testo, TreeMap<String, BigDecimal> era) {
        prima = f;
        fatto = testo;
        azioni.WalletSpostati();
        boolean manuale = "SI".equalsIgnoreCase(DatabaseH2.Pers_Opzioni_Leggi("PlusManuali"));
        conseguenza = (!Principale_GruppiVista.CostiPerGruppo() ? "" : manuale ? "Le plusvalenze cambiano quando premi «Ricalcola Plusvalenze» in Transazioni.\n" : Principale_OpzioniVista.Differenza(era, PerAnno()) + "\n") + "Il W/RW cambia al prossimo calcolo dell'anno.";
        Rileggi();
    }

    private void Rinomina(Gruppo g) {
        String nome = ChiediNome("Il nome si vede nel quadro stampato.", "Rinomina " + g.nome(), g.nome(), g.id());
        if (nome == null || nome.equals(g.nome())) return;
        prima = new Foto(List.of(), List.of(g.id()));
        Principale_GruppiWalletRW.Rinomina(g.id(), nome);
        fatto = g.nome() + " adesso si chiama " + nome + ".";
        conseguenza = "";
        azioni.NomeCambiato();
        Rileggi();
    }

    private void CambiaBollo(Gruppo g, boolean pagato) {
        Foto f = Principale_GruppiVista.CambiaBollo(g, pagato);
        Righi(g, f, pagato ? "Il bollo di " + g.nome() + " è già pagato." : "Il bollo di " + g.nome() + " lo paghi tu.");
    }

    private void Dividi(Gruppo g) {
        Salva(g, GUI_DividiPeriodo.Chiedi(Finestra(), g, presentati));
    }

    private void Modifica(Gruppo g, String[] periodo) {
        Salva(g, GUI_PeriodoGruppo.Chiedi(Finestra(), g, periodo, presentati));
    }

    private void DelProgramma(Gruppo g) {
        if (Dialoghi.showConfirmDialog(this, "Toglie i periodi di " + g.nome() + " che hai scritto o cambiato, e rimette quelli proposti dal programma.\n\nProcedere?", "Rimetti i periodi del programma", javax.swing.JOptionPane.YES_NO_OPTION,
                javax.swing.JOptionPane.QUESTION_MESSAGE) == javax.swing.JOptionPane.YES_OPTION) Salva(g, new ArrayList<>(Principale_GruppiVista.DelProgramma(g)));
    }

    /** @param periodi {@code null} se non c'è niente da salvare */
    void Salva(Gruppo g, List<String[]> periodi) {
        if (periodi == null) return;
        Foto f;
        try {
            f = Principale_GruppiVista.SalvaPeriodi(g, periodi);
        } catch (IllegalArgumentException e) {
            Messaggi.WarningMessage("Periodi non salvati", e.getMessage(), Finestra());
            return;
        }
        Righi(g, f, "I periodi di " + g.nome() + " sono cambiati.");
    }

    private void Righi(Gruppo era, Foto f, String testo) {
        prima = f;
        fatto = testo;
        azioni.RighiCambiati();
        Gruppo adesso = Principale_GruppiVista.Leggi(Principale.MappaCryptoWallet.values()).stream().filter(g -> g.id().equals(era.id())).findFirst().orElse(era);
        conseguenza = GUI_DividiPeriodo.Anni(era, adesso, presentati, oggi);
        Rileggi();
    }

    private void Rimetti() {
        Foto f = prima;
        if (f == null) return;
        prima = null;
        f.Rimetti();
        if (f.HaSpostato()) azioni.WalletSpostati();
        else azioni.RighiCambiati();
        azioni.NomeCambiato();
        Rileggi();
    }

    private Window Finestra() {
        return SwingUtilities.getWindowAncestor(this);
    }

    // ------------------------------------------------------------------------------------------------ prova

    /** Per i test e le prove: i riquadri in alto, da sinistra. */
    List<JToggleButton> Riquadri_() {
        return carte.Carte();
    }

    /** Per i test e le prove: gruppi, wallet del gruppo, wallet da classificare. */
    List<JTable> Tabelle_() {
        return List.of(elenco, tabellaWallet, daDire);
    }

    JTextField Ricerca() {
        return cerca;
    }

    List<Gruppo> Gruppi() {
        return gruppi;
    }

    /** Per i test e le prove: vista, gruppo scelto e che cosa dice la striscia. */
    String Stato() {
        return vista + "|" + scelto + "|" + (striscia.isVisible() ? striscia.Testo() : "");
    }
}
