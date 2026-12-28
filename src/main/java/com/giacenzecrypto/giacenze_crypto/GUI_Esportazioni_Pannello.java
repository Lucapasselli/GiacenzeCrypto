package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.PulizieUI.*;
import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import com.giacenzecrypto.giacenze_crypto.EsportaTatax.Conto;
import com.giacenzecrypto.giacenze_crypto.EsportaTatax.Esito;
import com.giacenzecrypto.giacenze_crypto.EsportaTatax.Genere;
import com.giacenzecrypto.giacenze_crypto.Principale_EsportazioniVista.Dove;
import com.giacenzecrypto.giacenze_crypto.Principale_EsportazioniVista.Filtro;
import com.giacenzecrypto.giacenze_crypto.Principale_EsportazioniVista.Modifica;
import com.giacenzecrypto.giacenze_crypto.SezioniUI.Colore;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.HierarchyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.ListSelectionModel;
import javax.swing.RowFilter;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

/**
 * La pagina <i>Esportazioni</i> di Opzioni, scritta a mano (27/12/2026): prima erano <i>Export</i> e una parte di <i>Varie</i>. I due file per Tatax, con quello che ci sarà dentro e quello che
 * resta fuori prima di crearli ({@link EsportaTatax}), e le modifiche fatte a mano da conservare e rimettere. Testi e regole sono in {@link Principale_EsportazioniVista}.
 *
 * <p>Regole da non rompere:</p>
 * <ul>
 * <li>I numeri dell'anteprima vengono dalla stessa funzione che scrive i file, mai da un conto a parte.</li>
 * <li>Un file che c'è già si sostituisce solo dopo averlo chiesto, tutti e due con una domanda sola (B68).</li>
 * <li>Esportare non cambia i movimenti e non cerca prezzi.</li>
 * </ul>
 */
final class GUI_Esportazioni_Pannello extends JPanel implements Principale_Menu.ConOpzioni {

    private static final long serialVersionUID = 1L;

    /** Quello che la pagina chiede alla finestra principale. */
    interface Azioni {
        /** Scrive il file delle modifiche fatte a mano, dopo aver chiesto dove. */
        void EsportaModifiche();

        /** @return {@code true} se qualche movimento è cambiato */
        boolean RimettiModifiche();

        /** Il menu del tasto destro sui movimenti. @param dopo da chiamare se una voce ha cambiato qualcosa */
        void Menu(JTable tabella, MouseEvent e, int colonnaId, Runnable dopo);
    }

    enum Vista { TATAX, MODIFICHE }

    private static final int M_ID = 6, M_QUANDO = 7;
    private static final String OPZIONE_CARTELLA = "Esportazioni_Cartella";

    private final transient Azioni azioni;
    private final JButton apri = SezioniUI.Bottone("Apri la cartella", "ApriLink", null);
    private final transient Striscia striscia = new Striscia(Colore.VERDE, apri);
    private final CarteAnni carte = new CarteAnni(this, 230);
    private final CardLayout carteCentro = new CardLayout();
    private final JPanel centro = new JPanel(carteCentro), destra = new JPanel(new Pila(10));
    private JScrollPane colonnaDestra;

    private final JComboBox<Dove> wallet = new JComboBox<>();
    private final JPanel anni = Bordo(0, 0), filtri = Bordo(0, 0);
    private final Interruttore prezzi = new Interruttore("Scrivi anche i prezzi", false);
    private final DefaultTableModel modelloVoci = Modello(new Class<?>[] {Object.class, Integer.class, Integer.class, Integer.class}, "Che cosa", "Movimenti", "Righe nel file", "Righe nel file DeFi");
    private final DefaultTableModel modelloModifiche = Modello(new Class<?>[] {Object.class, Object.class, Object.class, Object.class, Object.class, Object.class, Object.class, Object.class},
            "Data", "Wallet", "Moneta", "Cambiato", "Prima", "Adesso", "ID", "Quando");
    private final JTable tabellaVoci = new JTable(modelloVoci), tabellaModifiche = new JTable(modelloModifiche);
    //Un sorter solo per tutta la vita di ogni tabella
    private final transient TableRowSorter<DefaultTableModel> ordineVoci = new TableRowSorter<>(modelloVoci), ordineModifiche = new TableRowSorter<>(modelloModifiche);
    private final JScrollPane scorriVoci = new JScrollPane(tabellaVoci), scorriModifiche = new JScrollPane(tabellaModifiche);
    private final JTextField cerca = new JTextField(20);
    private final JLabel sottoTabella = MascheraUI.EtichettaPiccola(" ");

    private final OpzioniUI.Scheda schedaPrima = new OpzioniUI.Scheda(null), schedaFuori = new OpzioniUI.Scheda("Restano fuori"), schedaRimettere = new OpzioniUI.Scheda("Prima di rimetterle"),
            schedaNelFile = new OpzioniUI.Scheda("Che cosa c'è nel file");
    private final JButton crea = OpzioniUI.Pulsante("Scegli dove e crea i file", "Salva", true, this::Crea);

    private transient Esito esito = EsportaTatax.Costruisci(List.of(), false);
    private transient List<Modifica> modifiche = List.of();
    private boolean lette;
    private Vista vista = Vista.TATAX;
    private String anno;
    private Filtro filtro = Filtro.TUTTE;
    private boolean riempimento;
    private transient SwingWorker<?, ?> lavoro, lettura;
    private transient File cartella;

    GUI_Esportazioni_Pannello(Azioni azioni) {
        this.azioni = azioni;
        PreparaTabelle();
        wallet.setPreferredSize(new Dimension(230, 32));
        wallet.getAccessibleContext().setAccessibleName("Wallet da esportare");
        wallet.addActionListener(e -> {
            if (!riempimento) Conta();
        });
        prezzi.addActionListener(e -> Conta());
        apri.addActionListener(e -> {
            if (cartella != null) Principale_Dichiarazioni.ApriFile(cartella, SwingUtilities.getWindowAncestor(this));
        });
        ImportUI.AlCambiare(cerca, this::Filtra);
        setLayout(new BorderLayout(0, 10));
        setBorder(BorderFactory.createEmptyBorder(14, 18, 12, 18));
        JPanel alto = new JPanel(new Pila(10));
        alto.setOpaque(false);
        for (JComponent x : new JComponent[] {TestataPagina("Esportazioni", "I file che il programma scrive per usarli altrove, o per rimetterli dopo una reimportazione.",
                DiTesta("Guida", "Libro", "Apre il manuale di questa pagina", () -> DocumentiAiuto.Apri(DocumentiAiuto.ESPORTAZIONI, vista == Vista.TATAX ? "tatax" : "modifiche-a-mano"))), striscia, carte}) alto.add(x);
        add(alto, BorderLayout.NORTH);
        add(Centro(), BorderLayout.CENTER);
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                Larghezze();
            }
        });
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) Aggiorna();
        });
        Icone.AdattaIconeAlTema(this);
    }

    // ------------------------------------------------------------------------------------------------ costruzione

    private JPanel Centro() {
        JPanel conPrezzi = Bordo(10, 0), interruttore = Bordo(0, 0), scelte = new JPanel(new Pila(10)), tatax = Bordo(0, 10), voci = Bordo(0, 6), mano = Bordo(0, 8);
        interruttore.add(prezzi, BorderLayout.NORTH);
        conPrezzi.add(interruttore, BorderLayout.WEST);
        conPrezzi.add(EffettoSpostamento.Fatto("Scrivi anche i prezzi", "Il valore in euro di ogni movimento che ce l'ha già. Non ne cerca di nuovi."), BorderLayout.CENTER);
        scelte.setOpaque(false);
        scelte.add(SezioniUI.FilaACapo(14, MascheraUI.Campo("Wallet", wallet), MascheraUI.Campo("Anni", anni)));
        scelte.add(conPrezzi);
        voci.add(Grande("Che cosa ci sarà", 1f), BorderLayout.NORTH);
        voci.add(scorriVoci, BorderLayout.CENTER);
        tatax.add(Riquadro(scelte, 12), BorderLayout.NORTH);
        tatax.add(voci, BorderLayout.CENTER);
        cerca.putClientProperty("JTextField.placeholderText", "Cerca una moneta o un wallet");
        cerca.putClientProperty("JTextField.showClearButton", true);
        cerca.setPreferredSize(new Dimension(240, 30));
        cerca.getAccessibleContext().setAccessibleName("Cerca una moneta o un wallet");
        mano.add(new DueEstremi(filtri, SezioniUI.Fila(FlowLayout.RIGHT, 0, cerca)), BorderLayout.NORTH);
        mano.add(scorriModifiche, BorderLayout.CENTER);
        mano.add(sottoTabella, BorderLayout.SOUTH);
        centro.setOpaque(false);
        //i filtri vanno a capo o si accorciano: non sono loro a decidere quanto è larga la pagina
        centro.setMinimumSize(new Dimension(300, 200));
        centro.add(tatax, Vista.TATAX.name());
        centro.add(mano, Vista.MODIFICHE.name());
        destra.setOpaque(false);
        colonnaDestra = ColonnaDestra(this, destra);
        JPanel pieno = Bordo(14, 0);
        pieno.add(centro, BorderLayout.CENTER);
        pieno.add(colonnaDestra, BorderLayout.EAST);
        return pieno;
    }

    private void PreparaTabelle() {
        tabellaVoci.setRowSelectionAllowed(false);
        tabellaModifiche.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        Prepara(tabellaVoci, "Esportazioni_Voci", ordineVoci, scorriVoci, new int[0], null, null, "Uno scambio fa due righe, una per moneta", "I movimenti delle piattaforme DeFi");
        Prepara(tabellaModifiche, "Esportazioni_Modifiche", ordineModifiche, scorriModifiche, new int[] {M_ID, M_QUANDO}, "La data del movimento", null, null, null, null, null, null, null);
        tabellaModifiche.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseReleased(MouseEvent e) {
                int r = tabellaModifiche.rowAtPoint(e.getPoint());
                //di un movimento che non c'è più resta solo la modifica
                if (r >= 0 && !modifiche.get(tabellaModifiche.convertRowIndexToModel(r)).id().isEmpty()) azioni.Menu(tabellaModifiche, e, M_ID, GUI_Esportazioni_Pannello.this::Aggiorna);
            }
        });
    }

    private void Larghezze() {
        Colonna(tabellaVoci, 0, "Che cosa", 170, 320, null);
        Colonna(tabellaVoci, 1, "Movimenti", 84, 120, null);
        Colonna(tabellaVoci, 2, "Righe nel file", 96, 140, null);
        Colonna(tabellaVoci, 3, "Righe nel file DeFi", 124, 160, null);
        String[] t = {"Data", "Wallet", "Moneta", "Cambiato", "Prima", "Adesso"};
        int[] minime = {118, 100, 60, 90, 90, 90}, larghe = {130, 160, 90, 130, 170, 180};
        for (int i = 0; i < t.length; i++) Colonna(tabellaModifiche, i, t[i], minime[i], larghe[i], null);
        AdattaScorrimento(tabellaVoci, scorriVoci, INTESTAZIONE);
        AdattaScorrimento(tabellaModifiche, scorriModifiche, INTESTAZIONE);
    }

    // ------------------------------------------------------------------------------------------------ riempimento

    /** Rilegge tutto. Da chiamare quando la pagina si apre. */
    void Aggiorna() {
        striscia.setVisible(false);
        Object era = wallet.getSelectedItem();
        riempimento = true;
        try {
            DefaultComboBoxModel<Dove> m = new DefaultComboBoxModel<>(Principale_EsportazioniVista.Tendina(Principale.MappaCryptoWallet.values()).toArray(Dove[]::new));
            wallet.setModel(m);
            if (era != null && m.getIndexOf(era) >= 0) wallet.setSelectedItem(era);
            List<String> a = Principale_EsportazioniVista.Anni(Principale.MappaCryptoWallet.values());
            if (anno != null && !a.contains(anno)) anno = null;
            Anni(a);
        } finally {
            riempimento = false;
        }
        Conta();
        LeggiModifiche();
    }

    /** Pochi anni sono pulsanti, tanti una tendina. */
    private void Anni(List<String> a) {
        anni.removeAll();
        if (a.size() > 7) {
            JComboBox<String> c = new JComboBox<>(new DefaultComboBoxModel<>(a.toArray(String[]::new)));
            c.insertItemAt("Tutti", 0);
            c.setSelectedItem(anno == null ? "Tutti" : anno);
            c.setPreferredSize(new Dimension(110, 32));
            c.addActionListener(e -> {
                anno = c.getSelectedIndex() <= 0 ? null : (String) c.getSelectedItem();
                Conta();
            });
            anni.add(c, BorderLayout.WEST);
        } else {
            JToggleButton[] b = new JToggleButton[a.size() + 1];
            for (int i = 0; i < b.length; i++) b[i] = new JToggleButton(i == 0 ? "Tutti" : a.get(i - 1), i == 0 ? anno == null : a.get(i - 1).equals(anno));
            anni.add(Selettore(b, i -> {
                anno = i == 0 ? null : a.get(i - 1);
                Conta();
            }), BorderLayout.WEST);
        }
        anni.revalidate();
    }

    private Dove Dove() {
        return wallet.getSelectedItem() instanceof Dove d ? d : Dove.TUTTI;
    }

    private void Conta() {
        esito = EsportaTatax.Costruisci(Principale_EsportazioniVista.Scelti(Principale.MappaCryptoWallet.values(), Dove(), anno), prezzi.isSelected());
        List<Object[]> l = new ArrayList<>();
        for (Genere g : Genere.values()) {
            Conto c = esito.dentro().get(g);
            l.add(new Object[] {g.nome, c.movimenti(), c.righe(), c.righeDefi()});
        }
        Metti(tabellaVoci, l);
        Larghezze();
        Riquadri();
        Destra();
    }

    /** Lo storico può avere migliaia di passaggi: si legge fuori dall'EDT, sui movimenti di adesso. */
    private void LeggiModifiche() {
        if (lettura != null) lettura.cancel(false);
        List<String[]> movimenti = new ArrayList<>(Principale.MappaCryptoWallet.values());
        Map<String, List<String[]>> versioni = MovimentiStorico.TutteLeVersioni();
        SwingWorker<List<Modifica>, Void> w = new SwingWorker<>() {
            @Override
            protected List<Modifica> doInBackground() {
                return Principale_EsportazioniVista.Modifiche(movimenti, versioni);
            }

            @Override
            protected void done() {
                if (isCancelled()) return;
                try {
                    modifiche = get();
                    lette = true;
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    LoggerGC.ScriviErrore(e.getCause());
                }
                RiempiModifiche();
                Riquadri();
                Destra();
            }
        };
        lettura = w;
        w.execute();
    }

    private void RiempiModifiche() {
        List<Object[]> l = new ArrayList<>();
        for (Modifica m : modifiche) l.add(new Object[] {m.giorno(), new Principale_GruppiVista.Wallet(m.wallet(), 0, "", "").Nome(), m.moneta(), m.che(), m.prima(), m.dopo(), m.id(), m.quando()});
        Metti(tabellaModifiche, l);
        List<Filtro> f = new ArrayList<>();
        for (Filtro x : Filtro.values()) if (x == Filtro.TUTTE || modifiche.stream().anyMatch(x::Passa)) f.add(x);
        if (!f.contains(filtro)) filtro = Filtro.TUTTE;
        JToggleButton[] b = f.stream().map(x -> new JToggleButton(x.nome + " (" + Principale_SituazioneImport.Numero((int) modifiche.stream().filter(x::Passa).count()) + ")", x == filtro)).toArray(JToggleButton[]::new);
        filtri.removeAll();
        filtri.add(Selettore(b, i -> {
            filtro = f.get(i);
            Filtra();
        }), BorderLayout.WEST);
        filtri.revalidate();
        Filtra();
        Larghezze();
    }

    private void Filtra() {
        String t = cerca.getText().trim().toLowerCase(java.util.Locale.ITALY);
        ordineModifiche.setRowFilter(new RowFilter<>() {
            @Override
            public boolean include(Entry<? extends DefaultTableModel, ? extends Integer> e) {
                Modifica m = modifiche.get(e.getIdentifier());
                return filtro.Passa(m) && (t.isEmpty() || (m.wallet() + " " + m.moneta() + " " + m.prima() + " " + m.dopo()).toLowerCase(java.util.Locale.ITALY).contains(t));
            }
        });
        int n = tabellaModifiche.getRowCount();
        sottoTabella.setText(!lette ? "Leggo le modifiche" : modifiche.isEmpty() ? "Non hai modificato nessun movimento." : n == modifiche.size() ? "Dalla più recente. Con il tasto destro apri il movimento."
                : Principale_SituazioneImport.Numero(n) + " di " + Principale_SituazioneImport.Numero(modifiche.size()));
    }

    private void Riquadri() {
        int righe = esito.righe().size() + esito.defi().size();
        long n = Principale_EsportazioniVista.Movimenti(modifiche);
        Map<String, String[]> m = new LinkedHashMap<>();
        m.put(Vista.TATAX.name(), new String[] {"Per Tatax", righe == 1 ? "1 riga" : Principale_SituazioneImport.Numero(righe) + " righe", "nel formato di prima del 2026"});
        m.put(Vista.MODIFICHE.name(), new String[] {"Modifiche fatte a mano", !lette ? "..." : n == 1 ? "1 movimento" : Principale_SituazioneImport.Numero((int) n) + " movimenti", "da conservare e rimettere"});
        carte.Riempi(new ArrayList<>(m.keySet()), k -> new CartaAnno(m.get(k)[0], m.get(k)[1], Testuale(MascheraUI.EtichettaPiccola(m.get(k)[2]))), k -> Vai(Vista.valueOf(k)));
        carte.Accendi(vista.name());
        Icone.AdattaIconeAlTema(this);
    }

    void Vai(Vista v) {
        vista = v;
        carte.Accendi(v.name());
        carteCentro.show(centro, v.name());
        Destra();
    }

    // ------------------------------------------------------------------------------------------------ a destra

    private void Destra() {
        List<JComponent> l = new ArrayList<>();
        if (vista == Vista.TATAX) {
            int righe = esito.righe().size(), defi = esito.defi().size();
            boolean niente = righe + defi == 0;
            l.add(SezioniUI.Fila(FlowLayout.LEFT, 0, SezioniUI.Pillola(niente ? "Niente da esportare" : "Pronto", niente ? Colore.GRIGIO : Colore.VERDE)));
            l.add(OpzioniUI.Titolone("Due file CSV", 6f));
            l.add(OpzioniUI.Spento("Uno per gli exchange e i wallet, uno per la DeFi."));
            l.add(OpzioniUI.Tabellina(List.of(new String[] {"", "Righe"}, new String[] {"Exchange e wallet", Principale_SituazioneImport.Numero(righe)}, new String[] {"DeFi", Principale_SituazioneImport.Numero(defi)}), -1));
            if (prezzi.isSelected() && esito.Movimenti() > esito.prezzate()) l.add(OpzioniUI.Spento(Principale_SituazioneImport.Numero(esito.Movimenti() - esito.prezzate()) + " movimenti non hanno un prezzo: lì la casella resta vuota."));
            crea.setEnabled(!niente && lavoro == null);
            l.add(crea);
            l.add(OpzioniUI.Spento("Se un file con quel nome c'è già, il programma lo chiede prima di sostituirlo."));
            schedaPrima.Mostra(9, l);
            List<JComponent> f = new ArrayList<>();
            esito.fuori().forEach((k, n) -> f.add(EffettoSpostamento.Fatto(k.nome + ": " + Principale_SituazioneImport.Numero(n), k.perche)));
            schedaFuori.Mostra(9, f);
            schedaRimettere.Mostra(0, List.of());
            schedaNelFile.Mostra(0, List.of());
        } else {
            long n = Principale_EsportazioniVista.Movimenti(modifiche);
            l.add(SezioniUI.Fila(FlowLayout.LEFT, 0, SezioniUI.Pillola(!lette ? "Le sto leggendo" : n == 0 ? "Nessuna" : "In archivio", n == 0 ? Colore.GRIGIO : Colore.BLU)));
            l.add(OpzioniUI.Titolone(n == 1 ? "1 movimento cambiato da te" : Principale_SituazioneImport.Numero((int) n) + " movimenti cambiati da te", 6f));
            l.add(GUI_Dashboard.TestoACapo("Se un giorno reimporti tutto da capo, quello che hai fatto a mano si perde.\nCon il file lo rimetti in un colpo solo."));
            JButton scrivi = OpzioniUI.Pulsante("Scrivi il file delle modifiche", "Salva", true, azioni::EsportaModifiche);
            scrivi.setEnabled(lette && !Principale.MappaCryptoWallet.isEmpty());
            l.add(scrivi);
            l.add(OpzioniUI.Pulsante("Rimetti le modifiche da un file", "Ripristina", false, () -> {
                if (azioni.RimettiModifiche()) Aggiorna();
            }));
            schedaPrima.Mostra(9, l);
            schedaFuori.Mostra(0, List.of());
            schedaRimettere.Mostra(9, List.of(EffettoSpostamento.Fatto("Vedi quante si ritrovano", "Il programma le confronta con l'archivio e mostra quelle che non tornano."),
                    EffettoSpostamento.Fatto("Niente si scrive fino al Salva", "Fino ad allora puoi annullare.")));
            schedaNelFile.Mostra(9, List.of(EffettoSpostamento.Fatto("Anche classificazioni e inserimenti", "Oltre a questo elenco, i movimenti che hai classificato e quelli inseriti a mano."),
                    EffettoSpostamento.Fatto("Non le eliminazioni", "I movimenti che hai eliminato non sono registrati.")));
        }
        destra.removeAll();
        for (OpzioniUI.Scheda s : List.of(schedaPrima, schedaFuori, schedaNelFile, schedaRimettere)) if (s.scheda.isVisible()) destra.add(s.scheda);
        Icone.AdattaIconeAlTema(destra);
        destra.revalidate();
        destra.repaint();
        colonnaDestra.revalidate();
    }

    // ------------------------------------------------------------------------------------------------ i file

    private void Crea() {
        Window f = SwingUtilities.getWindowAncestor(this);
        JFileChooser fc = new JFileChooser(DatabaseH2.Pers_Opzioni_Leggi(OPZIONE_CARTELLA, ""));
        fc.setDialogTitle("Dove creare i file per Tatax");
        fc.setFileFilter(new FileNameExtensionFilter("CSV (*.csv)", "csv"));
        fc.setSelectedFile(new File(fc.getCurrentDirectory(), Principale_EsportazioniVista.NomeFile(Dove(), anno)));
        if (fc.showSaveDialog(f) != JFileChooser.APPROVE_OPTION || fc.getSelectedFile() == null) return;
        File[] dove = EsportaTatax.File(fc.getSelectedFile());
        List<String> esistono = new ArrayList<>();
        for (File x : dove) if (x.exists()) esistono.add(x.getName());
        if (!esistono.isEmpty()) {
            AppDialog.DialogResult r = AppDialog.builder(f).windowTitle("Esportazione per Tatax").bodyTitle(esistono.size() == 1 ? "Sostituire il file che c'è già?" : "Sostituire i file che ci sono già?")
                    .showTitleInBody(true).theme().type(AppDialog.DialogType.WARNING).message(String.join("\n", esistono)).details("Quello che c'è dentro adesso va perso.")
                    .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                    .action(AppDialog.DialogAction.builder("sostituisci", "Sostituisci").role(AppDialog.ActionRole.DANGER).build()).showDialog();
            if (r == null || !r.isAction("sostituisci")) return;
        }
        Scrivi(dove);
    }

    /** Scrive i file fuori dall'EDT, con quello che si vede adesso. */
    void Scrivi(File[] dove) {
        Esito e = esito;
        SwingWorker<Void, Void> w = new SwingWorker<>() {
            @Override
            protected Void doInBackground() throws IOException {
                EsportaTatax.Scrivi(e, dove);
                return null;
            }

            @Override
            protected void done() {
                lavoro = null;
                try {
                    get();
                    cartella = dove[0].getAbsoluteFile().getParentFile();
                    DatabaseH2.Pers_Opzioni_Scrivi(OPZIONE_CARTELLA, cartella.getAbsolutePath());
                    striscia.Mostra("File creati", dove[0].getName() + ", " + Principale_SituazioneImport.Numero(e.righe().size()) + " righe\n" + dove[1].getName() + ", " + Principale_SituazioneImport.Numero(e.defi().size()) + " righe");
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException ex) {
                    LoggerGC.ScriviErrore(ex.getCause());
                    Messaggi.WarningMessage("Esportazione per Tatax", "I file non sono stati creati", "Controlla che nella cartella si possa scrivere e che i file non siano aperti in un altro programma.",
                            SwingUtilities.getWindowAncestor(GUI_Esportazioni_Pannello.this));
                }
                Destra();
            }
        };
        lavoro = w;
        crea.setEnabled(false);
        w.execute();
    }

    // ------------------------------------------------------------------------------------------------ Vai a, prove

    @Override
    public List<Principale_Menu.Opzione> Opzioni(Principale_Menu.Voce pagina) {
        return List.of(new Principale_Menu.Opzione(pagina, "File per Tatax", "genera esporta csv prezzi", (Runnable) () -> Vai(Vista.TATAX)),
                new Principale_Menu.Opzione(pagina, "Esporta le modifiche fatte a mano", "modifiche manuali dei movimenti csv", (Runnable) () -> Vai(Vista.MODIFICHE)),
                new Principale_Menu.Opzione(pagina, "Rimetti le modifiche da un file", "ripristina le modifiche manuali da csv reimportazione", (Runnable) () -> Vai(Vista.MODIFICHE)));
    }

    /** Per i test e le prove: i riquadri in alto, da sinistra. */
    List<JToggleButton> Riquadri_() {
        return carte.Carte();
    }

    /** Per i test e le prove: le voci dell'esportazione e le modifiche. */
    List<JTable> Tabelle_() {
        return List.of(tabellaVoci, tabellaModifiche);
    }

    Interruttore Prezzi_() {
        return prezzi;
    }

    JComboBox<Dove> Wallet_() {
        return wallet;
    }

    JPanel Destra_() {
        return destra;
    }

    Striscia Striscia_() {
        return striscia;
    }

    boolean Lette_() {
        return lette;
    }
}
