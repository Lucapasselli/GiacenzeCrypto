package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale_GiustificativiVista.*;
import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import com.giacenzecrypto.giacenze_crypto.Principale_Giustificativi.Riga;
import com.giacenzecrypto.giacenze_crypto.Principale_RT_Vista.StatoAnno;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.io.File;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JToggleButton;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

/**
 * Scheda «Giustificativi acquisti» di Dichiarazioni (16/12/2026, disposizione del 24/12/2026), scritta a mano: gli acquisti da giustificare
 * (la regola del Capitale investito della Dashboard), con i documenti che li dimostrano. Gli anni sono in alto, a sinistra gli acquisti e a
 * destra quelli scelti, uno o molti insieme, con i loro documenti e quello che si può fare. La terza vista, <i>Conti ed estratti</i>, è
 * {@link GUI_CoperturaRapporti}. La logica è in {@link Principale_Giustificativi}, i testi in {@link Principale_GiustificativiVista}.
 *
 * <p>Regole da non rompere:</p>
 * <ul>
 * <li>I collegamenti restano in memoria fino a Salva come ogni modifica ai movimenti: il pannello avvisa chi lo ospita con
 * {@code DopoModifica}, che rende salvabile la mappa. Il <i>Salva</i> della scheda preme quello di Transazioni Crypto
 * ({@link #AggiungiSalvataggio}), non ne ha uno suo.</li>
 * <li>Gli acquisti scelti si ritrovano per ID dopo ogni rilettura, mai per indice di riga.</li>
 * <li>Importi, date e pastiglie sono solo disegno, il modello tiene i valori.</li>
 * <li>Si rilegge ogni volta che diventa visibile, perché i movimenti si caricano dopo il costruttore.</li>
 * </ul>
 */
public class GUI_Giustificativi_Pannello extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final String OPZIONE_CARTELLA_FILE = "Giustificativi_CartellaFile";
    private static final String OPZIONE_CARTELLA_FASCICOLO = "Giustificativi_CartellaFascicolo";
    /** Oltre questa dimensione si chiede conferma: i documenti stanno in ogni backup. */
    static final long DIMENSIONE_AVVISO = 20L * 1024 * 1024;

    private static final int DATA = 0, WALLET = 1, TIPO = 2, IMPORTO = 3, STATO = 4, DOCUMENTI = 5, ID = 6;
    private static final int ALTEZZA_INTESTAZIONE = 46;
    /** Le tre viste: gli acquisti dell'anno, quelli di tutti gli anni, i conti con i loro estratti. */
    static final int VISTA_ANNO = 0, VISTA_TUTTI = 1, VISTA_CONTI = 2;
    private static final String VUOTO = "vuoto", DATI = "dati", ACQUISTI = "acquisti", CONTI = "conti";

    private final Runnable DopoModifica;
    private final LocalDate oggi = LocalDate.now();
    private AbstractButton salva;
    /** Gli acquisti toccati da questa scheda e non ancora salvati. */
    private final Set<String> daSalvare = new LinkedHashSet<>();

    private final CarteAnni carte = new CarteAnni(this);
    private final JButton fascicolo = SezioniUI.Bottone("Fascicolo dell'anno", "Condividi", "Scrive in una cartella l'elenco degli acquisti dell'anno e i documenti collegati");
    private final JPanel conto = Bordo(0, 0);
    private final JPanel riquadroConto = Riquadro(conto, 8);
    private final JButton salvaQui = SezioniUI.Bottone("Salva", "Salva", "Scrive nell'archivio tutti i movimenti modificati, come Salva di Transazioni Crypto");
    private final Striscia nonSalvati = new Striscia(SezioniUI.Colore.BLU, salvaQui);

    private final JToggleButton[] viste = {new JToggleButton("Acquisti dell'anno", true), new JToggleButton("Tutti gli anni"), new JToggleButton("Conti ed estratti")};
    private final JToggleButton soloDaGiustificare = new JToggleButton("Solo da giustificare");
    private JPanel strumenti, barra;
    private JScrollPane colonnaScelta;
    private final CardLayout carteCentro = new CardLayout(), carteSinistra = new CardLayout(), carteDestra = new CardLayout();
    private final JPanel centro = new JPanel(carteCentro), sinistra = new JPanel(carteSinistra), destra = new JPanel(carteDestra);

    private final DefaultTableModel modello = new DefaultTableModel(new String[] {"Data", "Wallet", "Tipo", "Importo", "Stato", "Documento", "ID"}, 0) {
        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }

        @Override
        public Class<?> getColumnClass(int c) {
            return c == IMPORTO ? BigDecimal.class : Object.class;
        }
    };
    private final JTable tabella = new JTable(modello);
    //Un sorter solo per tutta la vita della tabella: il filtro per colonna di Tabelle si aggancia al primo che trova
    private final TableRowSorter<DefaultTableModel> ordine = new TableRowSorter<>(modello);
    private final JScrollPane scorri = new JScrollPane(tabella);
    private Tabelle_PopupSelezioneMultipla popup;
    private final GUI_CoperturaRapporti conti;

    private final Pastiglia pastiglia = new Pastiglia();
    private final JLabel titolo = Testuale(Grande(" ", 9f)), sotto = Testuale(new JLabel(" "));
    private final JTextArea sottoScelti = GUI_Dashboard.TestoACapo("");
    private final JTextArea aiuto = GUI_Dashboard.TestoACapo("Seleziona un acquisto per vedere i suoi documenti e collegarne uno.\n"
            + "Con Ctrl o Maiusc ne selezioni più di uno: un estratto conto annuale copre tutti i bonifici dell'anno.\n"
            + "Il bonifico della banca corrisponde al deposito sull'exchange, quindi il documento si collega al deposito.");
    private final Striscia problema = new Striscia(SezioniUI.Colore.ARANCIO);
    private final JButton allega = SezioniUI.Bottone("Allega un file", "Upload", null), collega = SezioniUI.Bottone("Collega un documento già archiviato", "Catena", null),
            nota = SezioniUI.Bottone("Non richiede giustificativo", "Modifica", null);
    private final JPanel dentroScelta = Bordo(0, 0), dentroCollegati = Bordo(0, 0), dentroProposti = Bordo(0, 0), dentroElenco = Bordo(0, 0);
    private final JPanel schedaCollegati = MascheraUI.Scheda("Documenti collegati", dentroCollegati, null);
    private final JPanel schedaProposti = MascheraUI.Scheda("Estratti che comprendono i giorni scelti", dentroProposti, null);
    private final JPanel schedaElenco = MascheraUI.Scheda("Acquisti scelti", dentroElenco, null);

    private List<Riga> tutte = new ArrayList<>();
    /** Le righe del modello, nello stesso ordine. */
    private List<Riga> righe = new ArrayList<>();
    private List<DocumentiFonte.Documento> documenti = List.of();
    private Map<Integer, Integer> usi = Map.of();
    private String anno;
    private int vista = VISTA_ANNO;
    /** Gli ID degli acquisti scelti: dopo una rilettura si riprende da lì. */
    private final Set<String> scelti = new LinkedHashSet<>();
    private boolean riempimento;

    /** @param DopoModifica cosa fare dopo un collegamento o uno scollegamento: rendere salvabili i movimenti */
    public GUI_Giustificativi_Pannello(Runnable DopoModifica) {
        this.DopoModifica = DopoModifica;
        conti = new GUI_CoperturaRapporti(this, this::Ricarica, oggi);
        PreparaTabella();
        setLayout(new BorderLayout(0, 10));
        setBorder(BorderFactory.createEmptyBorder(14, 18, 12, 18));
        JPanel alto = Bordo(0, 2);
        alto.add(Testata(), BorderLayout.NORTH);
        alto.add(Sopra(), BorderLayout.CENTER);
        add(alto, BorderLayout.NORTH);
        add(Centro(), BorderLayout.CENTER);
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) Ricarica();
        });
        //Il pannello nasce dopo initComponents: le icone nere vanno adattate al tema qui (Icone è idempotente)
        Icone.AdattaIconeAlTema(this);
        MostraScelti();
    }

    /**
     * Mette nella scheda una copia di <i>Salva</i> di Transazioni Crypto, che si vede dopo un collegamento e preme l'originale. Quando
     * l'originale si spegne i movimenti sono stati salvati o ricaricati dal file (<i>Annulla</i>), da qui o da un'altra scheda.
     */
    void AggiungiSalvataggio(AbstractButton originale) {
        salva = originale;
        salvaQui.addActionListener(e -> originale.doClick());
        originale.addPropertyChangeListener("enabled", e -> {
            if (originale.isEnabled()) return;
            daSalvare.clear();
            MostraNonSalvati();
            //dopo: con Annulla la mappa dei movimenti è appena cambiata, e questa scheda mostrerebbe ancora i collegamenti annullati
            SwingUtilities.invokeLater(() -> {
                if (isShowing()) Ricarica();
            });
        });
    }

    // ------------------------------------------------------------------------------------------------ costruzione

    private JPanel Testata() {
        JPanel titoli = Bordo(0, 2);
        titoli.add(Grande("Giustificativi acquisti", 6f), BorderLayout.NORTH);
        titoli.add(MascheraUI.EtichettaPiccola("I depositi in euro e gli acquisti con carta o contanti, con il documento che li dimostra. Non cambia nessun quadro."), BorderLayout.CENTER);
        JButton aggiorna = SezioniUI.Bottone("Aggiorna", "Aggiorna", null), guida = SezioniUI.Bottone("Guida", "Libro", null);
        aggiorna.addActionListener(e -> Ricarica());
        guida.addActionListener(e -> DocumentiAiuto.Apri(DocumentiAiuto.GIUSTIFICATIVI, "giustificativi-acquisti"));
        JPanel t = Bordo(12, 0);
        t.add(titoli, BorderLayout.CENTER);
        t.add(Fila(6, Piatto(aggiorna, "Aggiorna", "Rilegge gli acquisti dai movimenti"), Piatto(guida, "Guida", "Apre il manuale dei giustificativi di spesa")), BorderLayout.EAST);
        return t;
    }

    /** Le carte degli anni, il conto dell'anno scelto e l'avviso dei collegamenti da salvare: spenti non occupano spazio. */
    private JPanel Sopra() {
        fascicolo.addActionListener(e -> Fascicolo());
        JPanel s = new JPanel(new GridBagLayout());
        s.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(10, 0, 0, 0);
        for (JComponent x : new JComponent[] {carte, riquadroConto, nonSalvati}) s.add(x, g);
        return s;
    }

    private JPanel Centro() {
        JPanel vuoto = new JPanel(new GridBagLayout());
        vuoto.setOpaque(false);
        JTextArea spiega = GUI_Dashboard.TestoACapo("Qui compaiono i depositi in euro e gli acquisti con carta o contanti, gli stessi del Capitale investito della Dashboard.\n"
                + "Nell'archivio non ce ne sono.");
        spiega.setForeground(MascheraUI.ColoreSecondario());
        JPanel testi = MascheraUI.Colonna(6, Grande("Nessun acquisto da giustificare", 2f), spiega);
        testi.setPreferredSize(new Dimension(520, 100));
        vuoto.add(testi);
        //un testo che va a capo, prima di avere una larghezza, chiede un'altezza enorme: senza questo la pagina scorrerebbe
        vuoto.setMinimumSize(new Dimension(200, 100));

        JButton nonCoperti = SezioniUI.Bottone("Seleziona i non coperti", "SelezionaTutto", null);
        Piatto(nonCoperti, "Seleziona i non coperti", "Seleziona tutti gli acquisti mostrati che non hanno né un giustificativo né una nota");
        nonCoperti.addActionListener(e -> SelezionaNonCoperti());
        Principale_GiacenzeaData_Maschera.StilePillola(soloDaGiustificare);
        soloDaGiustificare.setPreferredSize(new Dimension(soloDaGiustificare.getPreferredSize().width, 30));
        soloDaGiustificare.setToolTipText("Mostra solo gli acquisti senza documento e quelli con la data fuori dal periodo del documento");
        soloDaGiustificare.addActionListener(e -> Filtra());
        strumenti = Fila(6, nonCoperti, soloDaGiustificare);
        barra = new DueEstremi(Selettore(viste, this::Vista), strumenti);

        sinistra.setOpaque(false);
        sinistra.add(scorri, ACQUISTI);
        sinistra.add(conti.Vista(), CONTI);
        JPanel elenco = Bordo(0, 6);
        elenco.add(barra, BorderLayout.NORTH);
        elenco.add(sinistra, BorderLayout.CENTER);

        aiuto.setForeground(MascheraUI.ColoreSecondario());
        allega.addActionListener(e -> AllegaFile());
        Secondario(collega, "Collega un documento già archiviato", "Catena", "Collega un giustificativo o una nota che hai già");
        collega.addActionListener(e -> CollegaArchiviato());
        Secondario(nota, "Non richiede giustificativo", "Modifica", "Scrive una nota al posto del giustificativo, per esempio la provenienza dei fondi");
        nota.addActionListener(e -> ScriviNota());
        destra.setOpaque(false);
        colonnaScelta = ColonnaDestra(this, Riquadro(dentroScelta, 12), schedaCollegati, schedaProposti, schedaElenco);
        destra.add(colonnaScelta, ACQUISTI);
        destra.add(ColonnaDestra(this, conti.Schede()), CONTI);

        JPanel pieno = Bordo(14, 0);
        pieno.add(elenco, BorderLayout.CENTER);
        pieno.add(destra, BorderLayout.EAST);
        centro.setOpaque(false);
        centro.add(vuoto, VUOTO);
        centro.add(pieno, DATI);
        return centro;
    }

    private void PreparaTabella() {
        tabella.setRowSorter(ordine);
        tabella.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        tabella.putClientProperty("ColonneSenzaSomma", Set.of(DATA, WALLET, TIPO, STATO, DOCUMENTI, ID));
        tabella.putClientProperty(SOMMA_A_CAPO_SOTTO, 700);
        Tabelle.Tabelle_InizializzaHeader(tabella);
        Tabelle.ColoraTabellaSemplice(tabella);
        PreparaElenco(tabella, ALTEZZA_INTESTAZIONE);
        Colonna(tabella, DATA, "Data", 80, 92, new Cella(Colonne.TESTO));
        Colonna(tabella, WALLET, "Wallet", 62, 100, new Cella(Colonne.TESTO));
        Colonna(tabella, TIPO, "Tipo", 54, 118, new Cella(Colonne.TESTO));
        Colonna(tabella, IMPORTO, "Importo", 94, 104, new Cella(Colonne.EURO));
        Colonna(tabella, STATO, "Stato", 108, 124, new ColonnaPastiglie() {
            @Override
            StatoAnno Stato(JTable t, int r) {
                return Pastiglia(righe.get(r).stato());
            }

            @Override
            String Suggerimento(JTable t, int r) {
                return Pastiglia(righe.get(r).stato()).inPiu();
            }
        });
        Colonna(tabella, DOCUMENTI, "Documento", 50, 330, new Cella(Colonne.TESTO));
        Nascondi(tabella, ID);
        SegueLarghezza(tabella, scorri, ALTEZZA_INTESTAZIONE);
        Tabelle.TooltipHeaderColonne(tabella, "Giorno del movimento", "Exchange o wallet su cui è arrivato il deposito o l'acquisto",
                "Deposito FIAT o acquisto diretto con carta o contanti", "Valore in euro del movimento",
                "Coperto da un giustificativo, con la data fuori dal periodo del documento, non richiesto (nota) o non coperto",
                "Giustificativi e note collegati al movimento", null);
        tabella.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || riempimento) return;
            RicordaScelti();
            MostraScelti();
        });
        tabella.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseReleased(java.awt.event.MouseEvent evt) {
                Principale.ApriMenuMovimenti(tabella, evt, ID, Funzioni.ProfiloMenuMovimenti.COMPLETO, GUI_Giustificativi_Pannello.this::Ricarica);
            }
        });
    }

    // ------------------------------------------------------------------------------------------------ riempimento

    /** Rilegge gli acquisti e i documenti, tenendo l'anno, la vista e gli acquisti scelti se ci sono ancora. */
    public final void Ricarica() {
        tutte = Principale_Giustificativi.Righe();
        documenti = DocumentiFonte.Elenco();
        usi = Principale_Giustificativi.Usi(tutte);
        List<String> anni = Anni(tutte, documenti, oggi);
        boolean pieno = !anni.isEmpty() || documenti.stream().anyMatch(DocumentiFonte.Documento::EGiustificativo);
        //un estratto senza conto non dà un anno: la scheda resta usabile su quello in corso, con la vista dei conti
        if (pieno && anni.isEmpty()) anni = List.of(String.valueOf(oggi.getYear()));
        anno = Principale_RT_Vista.AnnoDaMostrare(anni, anno, oggi.getYear());
        carte.Riempi(anni.reversed(), this::Carta, this::ScegliAnno);
        carte.setVisible(pieno);
        riquadroConto.setVisible(pieno);
        carteCentro.show(centro, pieno ? DATI : VUOTO);
        Riempi();
    }

    /** La carta di un anno: quanto è stato versato, quanti acquisti sono a posto e quanti no. */
    private CartaAnno Carta(String a) {
        Principale_Giustificativi.Totali t = Principale_Giustificativi.Somma(DellAnno(tutte, a));
        StatoAnno s = PastigliaAnno(t);
        int fatti = t.movimenti() - t.daGiustificare();
        JProgressBar quanto = new JProgressBar(0, Math.max(1, t.movimenti()));
        quanto.setValue(fatti);
        quanto.setPreferredSize(new Dimension(40, 5));
        if (t.movimenti() > 0 && fatti == t.movimenti()) quanto.setForeground(Misto(MascheraUI.ColoreScheda(), SezioniUI.Colore.VERDE.Da(), 0.30));
        JPanel giu = Bordo(0, 4);
        giu.add(MascheraUI.EtichettaPiccola(t.movimenti() == 0 ? " " : Quanti(fatti, "giustificato", "giustificati") + " su " + t.movimenti()), BorderLayout.NORTH);
        giu.add(quanto, BorderLayout.CENTER);
        return new CartaAnno(a, s.testo(), s.colore(), SezioniUI.ConSimbolo(t.euro()), null, giu);
    }

    /** Un anno scelto dalle carte. Da «Tutti gli anni» si torna ai suoi acquisti, dai conti si resta sui conti. */
    void ScegliAnno(String a) {
        anno = a;
        scelti.clear();
        if (vista == VISTA_TUTTI) {
            vista = VISTA_ANNO;
            viste[VISTA_ANNO].setSelected(true);
        }
        Riempi();
    }

    private void Vista(int quale) {
        if (vista == quale) return;
        vista = quale;
        Riempi();
    }

    /** Riempie la vista scelta. Gli acquisti si rileggono anche quando si guardano i conti: tornando indietro sono già giusti. */
    private void Riempi() {
        boolean diTutti = vista == VISTA_TUTTI;
        carte.Accendi(diTutti ? null : anno);
        if (anno != null) {
            JToggleButton b = viste[VISTA_ANNO];
            b.setText("Acquisti del " + anno);
            b.setPreferredSize(null);
            b.setPreferredSize(new Dimension(b.getPreferredSize().width, 30));
        }
        int posto = tabella.getSelectedRow();
        List<Riga> nuove = anno == null ? List.of() : diTutti ? tutte : DellAnno(tutte, anno);
        AggiornaConto(Principale_Giustificativi.Somma(nuove));
        riempimento = true;
        try {
            GUI_CoperturaRapporti.Riempi(ordine, modello, () -> {
                righe = nuove;
                for (Riga r : righe) {
                    modello.addRow(new Object[] {r.giorno(), r.wallet(), r.tipo(), r.importo(), r.stato().testo, r.nomiDocumenti(), r.id()});
                }
            });
        } finally {
            riempimento = false;
        }
        ApplicaFiltri(posto);
        if (anno != null) conti.Riempi(Integer.parseInt(anno), documenti, usi);
        strumenti.setVisible(vista != VISTA_CONTI);
        carteSinistra.show(sinistra, vista == VISTA_CONTI ? CONTI : ACQUISTI);
        carteDestra.show(destra, vista == VISTA_CONTI ? CONTI : ACQUISTI);
        AdattaScorrimento(tabella, scorri, ALTEZZA_INTESTAZIONE);
        MostraNonSalvati();
        revalidate();
        repaint();
    }

    private void AggiornaConto(Principale_Giustificativi.Totali t) {
        boolean diTutti = vista == VISTA_TUTTI;
        fascicolo.setText(diTutti || anno == null ? "Fascicolo dell'anno" : "Fascicolo del " + anno);
        fascicolo.setEnabled(t.movimenti() > 0);
        conto.removeAll();
        JPanel numeri = SezioniUI.Fila(FlowLayout.LEFT, 22, Grande(diTutti ? "Tutti gli anni" : anno == null ? " " : anno, 3f),
                Valore(diTutti ? "Versati in tutto" : "Versati nell'anno", SezioniUI.ConSimbolo(t.euro()), null),
                Valore("Con un documento", SezioniUI.ConSimbolo(t.euroCoperti()), t.coperti() == 0 ? null : SezioniUI.Colore.VERDE.Da()),
                Valore("Con una nota", SezioniUI.ConSimbolo(t.euroNonRichiesti()), null),
                Valore("Da giustificare", SezioniUI.ConSimbolo(t.euroDaGiustificare()), t.daGiustificare() == 0 ? null : SezioniUI.Colore.ARANCIO.Da()));
        numeri.setBorder(BorderFactory.createEmptyBorder(0, -12, 0, 0));
        conto.add(new DueEstremi(numeri, fascicolo), BorderLayout.CENTER);
    }

    private void Filtra() {
        ApplicaFiltri(tabella.getSelectedRow());
    }

    /**
     * Applica i filtri per colonna e <i>Solo da giustificare</i>, poi rimette la scelta. Il filtro è di riga: le righe nascoste restano nel
     * modello.
     *
     * @param posto la riga a video scelta prima: se gli acquisti scelti sono spariti dal filtro perché appena giustificati si passa a quello
     *              che ha preso il loro posto
     */
    private void ApplicaFiltri(int posto) {
        riempimento = true;
        try {
            Map<Integer, javax.swing.RowFilter<DefaultTableModel, Integer>> filtri = Tabelle.tableFilters.computeIfAbsent(tabella, k -> new HashMap<>());
            if (soloDaGiustificare.isSelected()) {
                filtri.put(-1, new javax.swing.RowFilter<>() {
                    @Override
                    public boolean include(Entry<? extends DefaultTableModel, ? extends Integer> riga) {
                        return righe.get(riga.getIdentifier()).stato().DaGiustificare();
                    }
                });
            } else filtri.remove(-1);
            if (popup == null && Finestra() != null) popup = new Tabelle_PopupSelezioneMultipla(Finestra());
            GUI_CoperturaRapporti.Filtra(tabella, null, popup);
            tabella.clearSelection();
            int primo = -1, daFare = -1;
            for (int i = 0; i < tabella.getRowCount(); i++) {
                Riga r = righe.get(tabella.convertRowIndexToModel(i));
                if (daFare < 0 && r.stato().DaGiustificare()) daFare = i;
                if (!scelti.contains(r.id())) continue;
                tabella.addRowSelectionInterval(i, i);
                if (primo < 0) primo = i;
            }
            if (primo < 0) {
                primo = !scelti.isEmpty() && posto >= 0 && soloDaGiustificare.isSelected() ? Math.min(posto, tabella.getRowCount() - 1) : daFare;
                if (primo >= 0) tabella.setRowSelectionInterval(primo, primo);
            }
            if (primo >= 0) tabella.scrollRectToVisible(tabella.getCellRect(primo, 0, true));
        } finally {
            riempimento = false;
        }
        RicordaScelti();
        MostraScelti();
    }

    private void RicordaScelti() {
        scelti.clear();
        for (Riga r : Scelti()) scelti.add(r.id());
    }

    /** Gli acquisti scelti, nell'ordine della tabella. */
    private List<Riga> Scelti() {
        List<Riga> l = new ArrayList<>();
        for (int v : tabella.getSelectedRows()) l.add(righe.get(tabella.convertRowIndexToModel(v)));
        return l;
    }

    private void SelezionaNonCoperti() {
        riempimento = true;
        try {
            tabella.clearSelection();
            for (int i = 0; i < tabella.getRowCount(); i++) {
                if (righe.get(tabella.convertRowIndexToModel(i)).stato() == Principale_Giustificativi.Stato.NON_COPERTO) tabella.addRowSelectionInterval(i, i);
            }
        } finally {
            riempimento = false;
        }
        RicordaScelti();
        MostraScelti();
    }

    // ------------------------------------------------------------------------------------------------ scheda di destra

    /** Uno o più acquisti: come stanno, i documenti che hanno e quelli che possono avere. */
    private void MostraScelti() {
        List<Riga> s = Scelti();
        List<JComponent> l = new ArrayList<>();
        if (s.isEmpty()) {
            Titolo("Nessun acquisto selezionato", 3f);
            l.addAll(List.of(titolo, aiuto));
        } else {
            boolean uno = s.size() == 1;
            Principale_Giustificativi.Totali t = Principale_Giustificativi.Somma(s);
            Riga r = s.get(0);
            StatoAnno stato = uno ? Pastiglia(r.stato()) : new StatoAnno(s.size() + " acquisti scelti", SezioniUI.Colore.BLU, "");
            pastiglia.Di(stato.testo(), stato.colore().Da());
            Titolo(SezioniUI.ConSimbolo(t.euro()), 9f);
            l.addAll(List.of(SezioniUI.Fila(FlowLayout.LEFT, 0, pastiglia), titolo));
            if (uno) {
                String dove = r.tipo() + " su " + r.wallet() + ", " + Giorno(r.giorno());
                sotto.setText(dove);
                sotto.setToolTipText(Suggerimento(dove));
                l.add(sotto);
            } else {
                sottoScelti.setText(TestoScelti(s));
                l.add(sottoScelti);
            }
            problema.Mostra(uno && t.fuoriPeriodo() > 0 ? "La data è fuori dal periodo del documento" : "", uno && t.fuoriPeriodo() > 0 ? TestoFuoriPeriodo(r) : "");
            if (problema.isVisible()) l.add(problema);
            String testo = (t.nonCoperti() == s.size() ? "Allega un file" : "Allega un altro file") + (uno ? "" : " a tutti e " + s.size());
            String aCosaServe = "Conserva un file (estratto conto, ricevuta) e lo collega agli acquisti scelti";
            if (t.daGiustificare() > 0) Primario(allega, testo, "Upload", aCosaServe);
            else Secondario(allega, testo, "Upload", aCosaServe);
            l.addAll(List.of(allega, collega));
            //una nota non cambia lo stato di chi ha già un documento
            nota.setText(uno ? "Non richiede giustificativo" : "Non richiedono giustificativo");
            if (t.nonCoperti() > 0) l.add(nota);
        }
        Metti(dentroScelta, l);
        MostraCollegati(s);
        MostraProposti(s);
        MostraElenco(s);
        revalidate();
        repaint();
        //i testi che cambiano portano lo scorrimento dove sono: di un acquisto si guarda per primo che cos'è
        if (colonnaScelta != null) SwingUtilities.invokeLater(() -> colonnaScelta.getVerticalScrollBar().setValue(0));
    }

    private void Titolo(String testo, float inPiu) {
        titolo.setText(testo);
        titolo.setFont(UIManager.getFont("Label.font").deriveFont(java.awt.Font.BOLD, UIManager.getFont("Label.font").getSize2D() + inPiu));
    }

    private static void Metti(JPanel dove, List<? extends JComponent> che) {
        dove.removeAll();
        dove.add(MascheraUI.Colonna(8, che.toArray(JComponent[]::new)), BorderLayout.CENTER);
        Icone.AdattaIconeAlTema(dove);
    }

    private void MostraCollegati(List<Riga> s) {
        List<JComponent> l = new ArrayList<>();
        for (DocumentiFonte.Documento d : DocumentiDelle(s)) {
            long qui = s.stream().filter(r -> r.giustificativi().stream().anyMatch(x -> x.Id == d.Id) || r.note().stream().anyMatch(x -> x.Id == d.Id)).count();
            String usato = TestoUsi(usi.getOrDefault(d.Id, 0)) + (s.size() > 1 ? ", " + qui + " fra quelli scelti" : "");
            JButton apri = SezioniUI.Leggero("Apri", "Documento", "Apre il documento con l'applicazione del sistema", () -> Principale_DocumentiFonte.ApriDocumento(d.Id, Finestra()));
            JButton modifica = SezioniUI.Leggero("Modifica", "Modifica", "Cambia descrizione, periodo e conto del documento", () -> ModificaDati(d));
            JButton scollega = SezioniUI.Leggero("Scollega", "Cestino", "Toglie il documento dagli acquisti scelti, il documento e i movimenti restano", () -> Scollega(d));
            l.add(d.ENota() ? VoceDocumento(d, usato, apri, scollega) : VoceDocumento(d, usato, apri, modifica, scollega));
        }
        schedaCollegati.setVisible(!l.isEmpty());
        Metti(dentroCollegati, l);
    }

    /** Gli estratti già archiviati che comprendono i giorni scelti: solo un elenco, collega l'utente. */
    private void MostraProposti(List<Riga> s) {
        List<DocumentiFonte.Documento> p = s.stream().anyMatch(r -> r.stato().DaGiustificare()) ? Principale_Giustificativi.CheComprendono(s, documenti) : List.of();
        List<JComponent> l = new ArrayList<>();
        for (DocumentiFonte.Documento d : p.subList(0, Math.min(MASSIMO_PROPOSTI, p.size()))) {
            l.add(VoceDocumento(d, TestoUsi(usi.getOrDefault(d.Id, 0)),
                    SezioniUI.Leggero("Collega", "Catena", "Collega questo estratto agli acquisti scelti", () -> Collega(d)),
                    SezioniUI.Leggero("Apri", "Documento", "Apre il documento con l'applicazione del sistema", () -> Principale_DocumentiFonte.ApriDocumento(d.Id, Finestra()))));
        }
        if (p.size() > MASSIMO_PROPOSTI) l.add(MascheraUI.EtichettaPiccola("E altri " + (p.size() - MASSIMO_PROPOSTI) + ", da Collega un documento già archiviato"));
        schedaProposti.setVisible(!l.isEmpty());
        Metti(dentroProposti, l);
    }

    private void MostraElenco(List<Riga> s) {
        List<JComponent> l = new ArrayList<>();
        if (s.size() > 1) {
            for (Riga r : s.subList(0, Math.min(MASSIMO_VOCI, s.size()))) {
                JPanel z = Bordo(8, 0);
                z.add(Detto(Grande(" ", 0f), r.wallet()), BorderLayout.CENTER);
                z.add(new JLabel(SezioniUI.ConSimbolo(r.importo())), BorderLayout.EAST);
                z.add(MascheraUI.EtichettaPiccola(r.tipo() + ", " + Giorno(r.giorno())), BorderLayout.SOUTH);
                l.add(z);
            }
            if (s.size() > MASSIMO_VOCI) l.add(MascheraUI.EtichettaPiccola("E altri " + (s.size() - MASSIMO_VOCI)));
        }
        schedaElenco.setVisible(!l.isEmpty());
        Metti(dentroElenco, l);
    }

    /** Un testo che viene dai dati, mai interpretato come HTML. */
    private static JLabel Detto(JLabel l, String testo) {
        Testuale(l).setText(testo);
        l.setToolTipText(Suggerimento(testo));
        return l;
    }

    /** Un documento nella colonna di destra: che cos'è, di quale conto e che giorni copre, quanti acquisti lo usano e che cosa si può farne. */
    static JPanel VoceDocumento(DocumentiFonte.Documento d, String usato, JButton... azioni) {
        JTextArea nome = GUI_Dashboard.TestoACapo(Principale_Giustificativi.Etichetta(d));
        nome.setFont(nome.getFont().deriveFont(java.awt.Font.BOLD));
        nome.setToolTipText(d.ENota() ? null : Suggerimento("File " + d.NomeOriginale));
        JPanel f = SezioniUI.Fila(FlowLayout.LEFT, 2, azioni);
        f.setBorder(BorderFactory.createEmptyBorder(2, -8, 0, 0));
        return MascheraUI.Colonna(2, nome, Detto(MascheraUI.EtichettaPiccola(" "), ContoEPeriodo(d)), Detto(MascheraUI.EtichettaPiccola(" "), usato), f);
    }

    private void MostraNonSalvati() {
        int n = daSalvare.size();
        salvaQui.setVisible(salva != null);
        nonSalvati.Mostra(n == 0 ? "" : "Collegamenti da salvare: " + Quanti(n, "acquisto", "acquisti"),
                "Salva scrive nell'archivio tutti i movimenti modificati.\nPer tornare indietro c'è Annulla in Transazioni Crypto.");
    }

    // ------------------------------------------------------------------------------------------------ azioni

    private Window Finestra() {
        return SwingUtilities.getWindowAncestor(this);
    }

    /** Dopo un collegamento o uno scollegamento: il risultato si vede nella scheda, il resto lo dice l'avviso dei collegamenti da salvare. */
    private void Modificato(List<Riga> cambiati) {
        for (Riga r : cambiati) daSalvare.add(r.id());
        DopoModifica.run();
        Ricarica();
    }

    private void Collega(DocumentiFonte.Documento d) {
        List<Riga> s = Scelti();
        if (s.isEmpty()) return;
        if (Principale_Giustificativi.Allega(s, d.Id) == 0) {
            Messaggi.InfoMessage("Giustificativi di spesa", "Gli acquisti scelti avevano già questo documento.", Finestra());
            return;
        }
        Modificato(s);
    }

    private void Scollega(DocumentiFonte.Documento d) {
        List<Riga> s = Scelti();
        if (Principale_Giustificativi.Scollega(s, d.Id) > 0) Modificato(s);
    }

    private void AllegaFile() {
        List<Riga> s = Scelti();
        if (s.isEmpty()) return;
        JFileChooser fc = new JFileChooser(DatabaseH2.Pers_Opzioni_Leggi(OPZIONE_CARTELLA_FILE, ""));
        fc.setDialogTitle("Scegli il giustificativo da collegare");
        if (fc.showOpenDialog(Finestra()) != JFileChooser.APPROVE_OPTION) return;
        File file = fc.getSelectedFile();
        DatabaseH2.Pers_Opzioni_Scrivi(OPZIONE_CARTELLA_FILE, file.getParent() == null ? "" : file.getParent());
        if (!file.isFile() || !ConfermaFileGrande(Finestra(), file)) return;
        String[] periodo = Principale_Giustificativi.PeriodoProposto(s);
        String[] dati = ChiediDati(Finestra(), "Giustificativo di spesa", file.getName(), nomeSenzaEstensione(file.getName()), periodo[0], periodo[1], "", s.size(), true);
        if (dati == null) return;
        DocumentiFonte.Registrazione reg = DocumentiFonte.RegistraGiustificativo(file, dati[0], dati[1], dati[2], dati[3]);
        if (reg.Id <= 0) {
            Messaggi.WarningMessage("Giustificativi di spesa", "Il file non si è potuto conservare.",
                    "Controlla che il file si possa leggere e riprova.<br>Se è lo stesso file di un'importazione, è già conservato come documento di origine e non si usa anche come giustificativo.", Finestra());
            return;
        }
        int n = Principale_Giustificativi.Allega(s, reg.Id);
        if (n > 0) Modificato(s);
        else Ricarica();
        //questo a video non si vedrebbe
        if (!reg.Nuovo) {
            Messaggi.InfoMessage("Giustificativi di spesa", n == 0 ? "Gli acquisti scelti avevano già questo file."
                    : "Il file era già archiviato, e non se ne conserva una seconda copia.<br>L'acquisto usa quello.", Finestra());
        }
    }

    /** @return {@code false} se il file è grande e l'utente rinuncia: i documenti stanno in ogni backup, quindi si chiede conferma */
    static boolean ConfermaFileGrande(Window Proprietario, File file) {
        if (file.length() <= DIMENSIONE_AVVISO) return true;
        AppDialog.DialogResult r = AppDialog.builder(Proprietario).windowTitle("File grande").bodyTitle("Il file è grande").showTitleInBody(true)
                .theme().type(AppDialog.DialogType.WARNING).message("")
                .details("Il file pesa " + file.length() / (1024 * 1024) + " MB e resterà in ogni backup così com'è.<br>"
                        + "Se contiene più del necessario, meglio collegarne una copia con le sole pagine utili.")
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("prosegui", "Prosegui").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        return r != null && r.isAction("prosegui");
    }

    private void CollegaArchiviato() {
        List<Riga> s = Scelti();
        if (s.isEmpty()) return;
        List<DocumentiFonte.Documento> disponibili = Principale_Giustificativi.DocumentiDisponibili();
        if (disponibili.isEmpty()) {
            Messaggi.InfoMessage("Giustificativi di spesa", "Non c'è ancora nessun giustificativo o nota archiviati.<br>Usa <i>Allega un file</i> o <i>Non richiede giustificativo</i>.",
                    Finestra());
            return;
        }
        DocumentiFonte.Documento d = ScegliDocumento("Collega un documento", "Documento da collegare a " + Quanti(s.size(), "acquisto", "acquisti"), disponibili);
        if (d != null) Collega(d);
    }

    private void ScriviNota() {
        List<Riga> s = Scelti();
        if (s.isEmpty()) return;
        AppDialog.DialogResult r = AppDialog.builder(Finestra()).windowTitle("Non richiede giustificativo").bodyTitle("Perché non serve un giustificativo?")
                .showTitleInBody(true).theme().type(AppDialog.DialogType.INFO).message("")
                .details("La nota si collega a " + Quanti(s.size(), "acquisto", "acquisti") + " al posto del giustificativo.<br>"
                        + "Una stessa nota scritta due volte è un solo documento, e si ritrova nell'elenco dei documenti da collegare.")
                .inputField("Motivo, per esempio: arrivato dalla vendita su un altro exchange").inputColumns(40)
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("salva", "Collega la nota").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (r == null || !r.isAction("salva")) return;
        DocumentiFonte.Registrazione reg = DocumentiFonte.RegistraNota(r.getInputValue());
        if (reg.Id <= 0) {
            Messaggi.InfoMessage("Giustificativi di spesa", "La nota non si è registrata.<br>Scrivi il motivo: una nota vuota non si registra.", Finestra());
            return;
        }
        if (Principale_Giustificativi.Allega(s, reg.Id) > 0) Modificato(s);
    }

    /** Descrizione, periodo e conto stanno nel registro dei documenti: si scrivono subito, e lo stato degli acquisti può cambiare. */
    private void ModificaDati(DocumentiFonte.Documento d) {
        String[] dati = ChiediDati(Finestra(), "Periodo e descrizione", d.NomeOriginale, d.Descrizione, d.PeriodoDal, d.PeriodoAl, d.Rapporto, 0, false);
        if (dati == null) return;
        DocumentiFonte.ModificaDatiGiustificativo(d.Id, dati[0], dati[1], dati[2], dati[3]);
        Ricarica();
    }

    /** Il fascicolo dell'anno a video. Da «Tutti gli anni» si chiede quale. */
    private void Fascicolo() {
        String anno = this.anno;
        if (vista == VISTA_TUTTI) {
            AppDialog.DialogResult r = AppDialog.builder(Finestra()).windowTitle("Fascicolo dell'anno").bodyTitle("Di quale anno?").showTitleInBody(true)
                    .theme().type(AppDialog.DialogType.INFO).message("")
                    .comboField("Anno", Principale_Giustificativi.Anni(tutte).toArray(new String[0]))
                    .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                    .action(AppDialog.DialogAction.builder("prosegui", "Prosegui").role(AppDialog.ActionRole.PRIMARY).build())
                    .showDialog();
            if (r == null || !r.isAction("prosegui") || Funzioni.noData(r.getInputValue())) return;
            anno = r.getInputValue();
        }
        JFileChooser fc = new JFileChooser(DatabaseH2.Pers_Opzioni_Leggi(OPZIONE_CARTELLA_FASCICOLO, ""));
        fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        fc.setDialogTitle("Cartella in cui scrivere il fascicolo del " + anno);
        if (fc.showSaveDialog(Finestra()) != JFileChooser.APPROVE_OPTION) return;
        DatabaseH2.Pers_Opzioni_Scrivi(OPZIONE_CARTELLA_FASCICOLO, fc.getSelectedFile().getAbsolutePath());
        File cartella = new File(fc.getSelectedFile(), "Giustificativi acquisti " + anno);
        try {
            int scritti = Principale_Giustificativi.EsportaFascicolo(anno, tutte, cartella);
            int scoperti = 0;
            for (Principale_Giustificativi.Riga r : tutte) {
                if (r.giorno().startsWith(anno) && r.stato() == Principale_Giustificativi.Stato.NON_COPERTO) scoperti++;
            }
            Messaggi.SuccessMessage("Fascicolo scritto", "Documenti scritti: " + scritti + ".",
                    "Cartella: " + cartella.getAbsolutePath() + (scoperti == 0 ? "" : "<br>Acquisti del " + anno + " ancora senza giustificativo né nota: " + scoperti + "."),
                    Finestra());
        } catch (java.io.IOException e) {
            LoggerGC.ScriviErrore(e);
            Messaggi.WarningMessage("Fascicolo non scritto", "La scrittura si è interrotta.", e.getMessage(), Finestra());
        }
    }

    // ------------------------------------------------------------------------------------------------ dialoghi

    /** I documenti collegati alle righe, senza ripetizioni: prima i giustificativi. */
    private static List<DocumentiFonte.Documento> DocumentiDelle(List<Riga> Righe) {
        Map<Integer, DocumentiFonte.Documento> m = new LinkedHashMap<>();
        for (Riga r : Righe) for (DocumentiFonte.Documento d : r.giustificativi()) m.putIfAbsent(d.Id, d);
        for (Riga r : Righe) for (DocumentiFonte.Documento d : r.note()) m.putIfAbsent(d.Id, d);
        return new ArrayList<>(m.values());
    }

    private static String Voce(DocumentiFonte.Documento d) {
        String periodo = d.PeriodoDal.isEmpty() && d.PeriodoAl.isEmpty() ? ""
                : " (" + (d.PeriodoDal.isEmpty() ? "?" : FunzioniDate.DataItaliana(d.PeriodoDal)) + " / "
                        + (d.PeriodoAl.isEmpty() ? "?" : FunzioniDate.DataItaliana(d.PeriodoAl)) + ")";
        return d.Id + " - " + (d.ENota() ? "Nota: " : "") + Principale_Giustificativi.Etichetta(d) + periodo;
    }

    private DocumentiFonte.Documento ScegliDocumento(String Titolo, String Domanda, List<DocumentiFonte.Documento> Elenco) {
        String[] voci = new String[Elenco.size()];
        for (int i = 0; i < voci.length; i++) voci[i] = Voce(Elenco.get(i));
        AppDialog.DialogResult r = AppDialog.builder(Finestra()).windowTitle(Titolo).bodyTitle(Domanda).showTitleInBody(true)
                .theme().type(AppDialog.DialogType.INFO).message("")
                .comboField("Documento", voci)
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("prosegui", "Prosegui").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
        if (r == null || !r.isAction("prosegui") || Funzioni.noData(r.getInputValue())) return null;
        for (int i = 0; i < voci.length; i++) {
            if (voci[i].equals(r.getInputValue())) return Elenco.get(i);
        }
        return null;
    }

    /**
     * Chiede descrizione, periodo e conto di un documento, e li ripete finché le date non sono valide. Lo usa anche la vista
     * <i>Conti ed estratti</i>. A video le date sono {@code gg/mm/aaaa}, in entrata e in uscita {@code yyyy-MM-dd}.
     *
     * @param Rapporto il rapporto bancario a cui appartiene il documento, vuoto se non lo si indica
     * @param Righe quanti acquisti riceveranno il documento, {@code 0} se non si sta collegando
     * @param Nuovo {@code true} se il file sta per essere conservato: si dice che finisce nei backup com'è
     * @return {@code {descrizione, dal, al, rapporto}}, {@code null} se l'utente annulla
     */
    static String[] ChiediDati(Window Proprietario, String Titolo, String NomeFile, String Descrizione, String Dal, String Al,
            String Rapporto, int Righe, boolean Nuovo) {
        String dal = FunzioniDate.DataItaliana(Dal), al = FunzioniDate.DataItaliana(Al), desc = Descrizione, rapporto = Rapporto == null ? "" : Rapporto, errore = "";
        while (true) {
            Collection<String> usati = Principale_CoperturaRapporti.Rapporti(DocumentiFonte.Elenco()).values();
            String dettagli = "File: <i>" + Principale_FiltriMovimenti.EscapeHtml(NomeFile) + "</i>"
                    + (Righe > 0 ? "<br>Sarà collegato a " + Righe + (Righe == 1 ? " acquisto." : " acquisti.") : "")
                    + "<br><br>Il periodo è quello che il documento copre, come è scritto sul documento: serve a controllare che la data"
                    + " dell'acquisto ci rientri e, con il conto, a vedere quali giorni dell'anno hanno un estratto."
                    + "<br>Si può lasciare vuoto, e allora il controllo non si fa."
                    + "<br>Le date si scrivono nella forma gg/mm/aaaa."
                    + "<br>Il conto è quello a cui appartiene l'estratto, per esempio Conto corrente Banca X. Si può lasciare vuoto."
                    + (usati.isEmpty() ? "" : "<br>Conti già indicati: " + Principale_FiltriMovimenti.EscapeHtml(String.join(", ", usati)) + ".")
                    + (Nuovo ? "<br><br>Il file resta nei backup così com'è: un estratto conto contiene anche le altre operazioni del conto." : "")
                    + (errore.isEmpty() ? "" : "<br><br><font color='#c0392b'>" + errore + "</font>");
            AppDialog.DialogResult r = AppDialog.builder(Proprietario).windowTitle(Titolo).bodyTitle("Descrizione, periodo e conto del documento")
                    .showTitleInBody(true).theme().type(AppDialog.DialogType.INFO).message("").details(dettagli)
                    .inputField("Descrizione, per esempio: Estratto conto 2024", desc)
                    .extraInputField("Primo giorno coperto", dal)
                    .extraInputField("Ultimo giorno coperto", al)
                    .extraInputField("Conto", rapporto)
                    .inputColumns(30)
                    .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                    .action(AppDialog.DialogAction.builder("salva", "Conferma").role(AppDialog.ActionRole.PRIMARY).build())
                    .showDialog();
            if (r == null || !r.isAction("salva")) return null;
            desc = r.getInputValue() == null ? "" : r.getInputValue().trim();
            dal = r.getExtraInputValue(0).trim();
            al = r.getExtraInputValue(1).trim();
            rapporto = DocumentiFonte.NormalizzaRapporto(r.getExtraInputValue(2));
            String dalIso = FunzioniDate.GiornoDigitato(dal), alIso = FunzioniDate.GiornoDigitato(al);
            if (!dal.isEmpty() && dalIso.isEmpty()) {
                errore = "Il primo giorno non è una data valida.";
            } else if (!al.isEmpty() && alIso.isEmpty()) {
                errore = "L'ultimo giorno non è una data valida.";
            } else if (!dal.isEmpty() && !al.isEmpty() && dalIso.compareTo(alIso) > 0) {
                errore = "Il primo giorno viene dopo l'ultimo.";
            } else {
                return new String[]{desc, dalIso, alIso, rapporto};
            }
        }
    }

    static String nomeSenzaEstensione(String Nome) {
        int p = Nome.lastIndexOf('.');
        return p > 0 ? Nome.substring(0, p) : Nome;
    }

    // ------------------------------------------------------------------------------------------------ prova

    /** Per i test e le prove: quante righe mostra la tabella adesso, dopo i filtri. */
    int RigheMostrate() {
        return tabella.getRowCount();
    }

    /** Per i test: lo sfondo con cui è disegnata una cella (indici di vista). */
    java.awt.Color SfondoCella(int riga, int colonna) {
        return tabella.prepareRenderer(tabella.getCellRenderer(riga, colonna), riga, colonna).getBackground();
    }

    /** Per i test e le prove: la vista scelta come se si premesse il suo pulsante. */
    void ScegliVista(int quale) {
        viste[quale].doClick(0);
    }

    /** Per i test e le prove: accende o spegne <i>Solo da giustificare</i>. */
    void SoloDaGiustificare(boolean si) {
        if (soloDaGiustificare.isSelected() != si) soloDaGiustificare.doClick(0);
    }

    /** Per i test e le prove: le carte degli anni, dalla più recente. */
    List<JToggleButton> CarteDegliAnni() {
        return carte.Carte();
    }

    /** Per i test e le prove: l'anno a video. */
    String Anno() {
        return anno;
    }

    /** Per i test e le prove: la tabella degli acquisti. */
    JTable Tabella() {
        return tabella;
    }

    /** Per i test e le prove: la vista dei conti. */
    GUI_CoperturaRapporti Conti() {
        return conti;
    }

    /** Per i test e le prove: il testo dell'avviso dei collegamenti da salvare, vuoto se non si vede. */
    String AvvisoDaSalvare() {
        return nonSalvati.isVisible() ? nonSalvati.Testo() : "";
    }
}
