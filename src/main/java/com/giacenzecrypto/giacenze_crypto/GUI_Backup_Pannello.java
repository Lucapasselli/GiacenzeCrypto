package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.PulizieUI.*;
import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import com.giacenzecrypto.giacenze_crypto.Backup_Restore.Controllo;
import com.giacenzecrypto.giacenze_crypto.Backup_Restore.EsitoRipristino;
import com.giacenzecrypto.giacenze_crypto.Backup_Restore.Manifest;
import com.giacenzecrypto.giacenze_crypto.CopieMovimenti.Copia;
import com.giacenzecrypto.giacenze_crypto.CopieMovimenti.Riassunto;
import com.giacenzecrypto.giacenze_crypto.Principale_BackupVista.DaWallet;
import com.giacenzecrypto.giacenze_crypto.Principale_BackupVista.Risultato;
import com.giacenzecrypto.giacenze_crypto.Principale_GruppiVista.Wallet;
import com.giacenzecrypto.giacenze_crypto.Principale_RT_Vista.StatoAnno;
import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Fatto;
import com.giacenzecrypto.giacenze_crypto.SezioniUI.Colore;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.GridBagLayout;
import java.awt.Window;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JToggleButton;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

/**
 * La pagina <i>Backup e ripristino</i> di Opzioni, scritta a mano (27/12/2026): i backup dell'archivio e le copie dei soli movimenti, che cosa è cambiato da allora, e a destra quello scelto. Testi e
 * confronti sono in {@link Principale_BackupVista}, le operazioni in {@link Principale_Backup}.
 *
 * <p>Regole da non rompere:</p>
 * <ul>
 * <li>Un ripristino comincia sempre dal backup di com'è adesso: se non riesce non si tocca niente (B45). <i>Torna a com'era prima</i> è un altro ripristino, con il suo.</li>
 * <li>Un backup copia i file, non la memoria: se c'è qualcosa da salvare lo si chiede prima (B46).</li>
 * <li>La lettura completa di un file ({@link Backup_Restore#Controlla}) e il conteggio delle copie stanno fuori dall'EDT, e valgono finché il file non cambia.</li>
 * </ul>
 */
final class GUI_Backup_Pannello extends JPanel implements Principale_Menu.ConOpzioni {

    private static final long serialVersionUID = 1L;

    /** Quello che la pagina chiede alla finestra principale. */
    interface Azioni {
        void Salva();

        /** Rimette il programma in linea con i dati appena ripristinati e rifà i calcoli. @return {@code false} se non ci è riuscito, e l'ha già detto */
        boolean DopoRipristino(EsitoRipristino esito);

        /** Mette in memoria i movimenti di una copia, da salvare. @return {@code false} se non ci è riuscito, e l'ha già detto */
        boolean TornaA(Copia copia);

        void Annulla();

        void Apri(Principale_Menu.Voce pagina);

        /** Il menu del tasto destro delle tabelle. */
        void Menu(JTable tabella, MouseEvent e);
    }

    enum Vista { TUTTI, TUOI, PROGRAMMA, COPIE }

    private static final int B_QUANDO = 0, B_CHI = 1, B_MOVIMENTI = 2, B_DA_ALLORA = 3, B_PREZZI = 4, B_PESA = 5, B_STATO = 6, B_NOTA = 7, B_FILE = 8;
    private static final int C_QUANDO = 0, C_PERCHE = 1, C_MOVIMENTI = 2, C_DA_ALLORA = 3, C_PESA = 4, C_FILE = 5;
    private static final int W_NOME = 0, W_ALLORA = 1, W_ADESSO = 2, W_DIFFERENZA = 3, W_CHIAVE = 4;
    private static final String BACKUP = "backup", COPIE = "copie", VUOTO = "vuoto";

    private final transient Azioni azioni;
    private final JButton rimetti = SezioniUI.Bottone("Torna a com'era prima", "Annulla", "Ripristina il backup che il programma ha fatto un attimo prima"), annulla = SezioniUI.Bottone("Annulla", "Annulla",
            "Tornano i movimenti salvati"), salva = SezioniUI.Bottone("Salva", "Salva", "Rende definitivi questi movimenti");
    private final JPanel strisce = Bordo(0, 0);
    private final CarteAnni carte = new CarteAnni(this, 150);
    private final CardLayout carteElenco = new CardLayout();
    private final JPanel elenco = new JPanel(carteElenco), centro = Bordo(0, 12), destra = new JPanel(new Pila(10));
    private final JLabel titoloVuoto = Grande(" ", 2f);
    private final JTextArea testoVuoto = GUI_Dashboard.TestoACapo("");
    private JScrollPane colonnaDestra;

    private final DefaultTableModel modelloBackup = Modello(new Class<?>[] {Object.class, Object.class, Integer.class, Integer.class, Object.class, Long.class, Object.class, Object.class, Object.class},
            "Fatto il", "Da chi", "Movimenti", "Da allora", "Prezzi", "Dimensione", "", "Nota", "File");
    private final DefaultTableModel modelloCopie = Modello(new Class<?>[] {Object.class, Object.class, Integer.class, Integer.class, Long.class, Object.class}, "Fatta il", "Quando", "Movimenti", "Da allora", "Dimensione", "File");
    private final DefaultTableModel modelloWallet = Modello(new Class<?>[] {Object.class, Integer.class, Integer.class, Integer.class, Object.class}, "Wallet", "Allora", "Adesso", "Da allora", "Chiave");
    private final JTable tabellaBackup = new JTable(modelloBackup), tabellaCopie = new JTable(modelloCopie), tabellaWallet = new JTable(modelloWallet);
    //Un sorter solo per tutta la vita di ogni tabella
    private final transient Map<JTable, TableRowSorter<DefaultTableModel>> ordini = new HashMap<>();
    private final Map<JTable, JScrollPane> scorri = new HashMap<>();

    private final OpzioniUI.Scheda schedaScelto = new OpzioniUI.Scheda(null), schedaContiene = new OpzioniUI.Scheda("Che cosa contiene"), schedaControllo = new OpzioniUI.Scheda("Controllo"),
            schedaSuccede = new OpzioniUI.Scheda("Che cosa succede");

    private transient List<Manifest> backup = List.of();
    private transient List<Copia> copie = List.of();
    private transient Riassunto adesso = new Riassunto(0, Map.of(), "", "");
    private transient Map<String, Dichiarazioni.Dichiarazione> presentate = Map.of();
    private Vista vista = Vista.TUTTI;
    private transient Set<String> backupScelti = Set.of(), copieScelte = Set.of();
    private boolean riempimento;

    /** I file già letti, buoni finché non cambiano: chiave con nome, dimensione e data. */
    private final transient Map<String, Controllo> letti = new HashMap<>();
    private final transient Map<String, Riassunto> contate = new HashMap<>();
    private final transient Set<String> inLettura = new java.util.HashSet<>();
    /** Il backup di com'era prima dell'ultimo ripristino, con i gruppi che ha cambiato: per tornarci. */
    private transient File prima;
    private transient Set<Backup_Restore.Gruppo> gruppiPrima = Set.of();
    /** Vero se l'ultimo ripristino ha tolto la deduzione delle commissioni scelta dal programma: tornando a com'era prima torna anche lei. */
    private boolean deduzioneTolta;
    /** La striscia parla di movimenti tornati da una copia e non ancora salvati. */
    private boolean daCopia;

    GUI_Backup_Pannello(Azioni azioni) {
        this.azioni = azioni;
        PreparaTabelle();
        setLayout(new BorderLayout(0, 10));
        setBorder(BorderFactory.createEmptyBorder(14, 18, 12, 18));
        rimetti.addActionListener(e -> TornaPrima());
        annulla.addActionListener(e -> {
            azioni.Annulla();
            Striscia(null);
            Aggiorna();
        });
        salva.addActionListener(e -> {
            azioni.Salva();
            Striscia(null);
            Aggiorna();
        });
        JPanel alto = new JPanel(new Pila(10));
        alto.setOpaque(false);
        strisce.setVisible(false);
        for (JComponent x : new JComponent[] {Testata(), strisce, carte}) alto.add(x);
        add(alto, BorderLayout.NORTH);
        add(Centro(), BorderLayout.CENTER);
        ComponentAdapter misure = new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                if (e.getComponent() == GUI_Backup_Pannello.this) Larghezze();
                AltezzaElenco();
            }
        };
        addComponentListener(misure);
        centro.addComponentListener(misure);
        Icone.AdattaIconeAlTema(this);
    }

    // ------------------------------------------------------------------------------------------------ costruzione

    private JPanel Testata() {
        JLabel piccola = Testuale(MascheraUI.EtichettaPiccola("Le copie complete dell'archivio, e quelle che il programma fa da solo."));
        piccola.setMinimumSize(new Dimension(150, piccola.getPreferredSize().height));
        JPanel titoli = Bordo(0, 2);
        titoli.add(Grande("Backup e ripristino", 6f), BorderLayout.NORTH);
        titoli.add(piccola, BorderLayout.CENTER);
        JButton importa = SezioniUI.Bottone("Importa un backup", "FrecciaSotto", null), guida = SezioniUI.Bottone("Guida", "Libro", null), fai = SezioniUI.Bottone("Fai un backup", "Salva", null);
        importa.addActionListener(e -> Importa());
        guida.addActionListener(e -> DocumentiAiuto.Apri(DocumentiAiuto.PULIZIE_BACKUP, vista == Vista.COPIE ? "copie-dei-movimenti" : "backup"));
        Primario(fai, "Fai un backup", "Salva", null);
        fai.setPreferredSize(null);
        fai.setPreferredSize(new Dimension(fai.getPreferredSize().width + 8, 32));
        fai.addActionListener(e -> Fai());
        JPanel t = Bordo(12, 0);
        t.add(titoli, BorderLayout.CENTER);
        t.add(Fila(8, Piatto(importa, "Importa un backup", "Copia qui un backup fatto altrove"), Piatto(guida, "Guida", "Apre il manuale di questa pagina"), fai), BorderLayout.EAST);
        return t;
    }

    private JPanel Centro() {
        JPanel sotto = Bordo(0, 6), vuoto = new JPanel(new GridBagLayout());
        sotto.add(Grande("Che cosa è cambiato da allora", 1f), BorderLayout.NORTH);
        sotto.add(scorri.get(tabellaWallet), BorderLayout.CENTER);
        sotto.setMinimumSize(new Dimension(200, 130));
        vuoto.setOpaque(false);
        testoVuoto.setForeground(MascheraUI.ColoreSecondario());
        JPanel testi = MascheraUI.Colonna(8, titoloVuoto, testoVuoto);
        testi.setPreferredSize(new Dimension(520, 90));
        vuoto.add(testi);
        elenco.setOpaque(false);
        elenco.add(scorri.get(tabellaBackup), BACKUP);
        elenco.add(scorri.get(tabellaCopie), COPIE);
        elenco.add(vuoto, VUOTO);
        centro.add(elenco, BorderLayout.NORTH);
        centro.add(sotto, BorderLayout.CENTER);
        destra.setOpaque(false);
        colonnaDestra = ColonnaDestra(this, destra);
        JPanel pieno = Bordo(14, 0);
        pieno.add(centro, BorderLayout.CENTER);
        pieno.add(colonnaDestra, BorderLayout.EAST);
        return pieno;
    }

    private void Tabella(JTable t, DefaultTableModel m, String nome, int[] nascoste, String... aiuti) {
        TableRowSorter<DefaultTableModel> o = new TableRowSorter<>(m);
        JScrollPane s = new JScrollPane(t);
        ordini.put(t, o);
        scorri.put(t, s);
        Prepara(t, "Backup_" + nome, o, s, nascoste, aiuti);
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
        for (JTable t : List.of(tabellaBackup, tabellaCopie)) t.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        tabellaWallet.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        Tabella(tabellaBackup, modelloBackup, "Elenco", new int[] {B_FILE}, null, "Tu, o il programma prima di cambiare i tuoi dati", "Quanti ne contiene", "Quanti ne hai in più o in meno adesso",
                "Tutti quelli di mercato, o solo quelli che servono ai quadri", null, null, "Quella che hai scritto facendolo", null);
        Tabella(tabellaCopie, modelloCopie, "Copie", new int[] {C_FILE}, null, null, "Quanti ne contiene", "Quanti ne hai in più o in meno adesso", null, null);
        Tabella(tabellaWallet, modelloWallet, "Wallet", new int[] {W_CHIAVE}, "L'exchange, o l'indirizzo accorciato con la sua rete", null, null, null, null);
        ColonnaDi(tabellaBackup, B_DA_ALLORA).setCellRenderer(new Quanti(true));
        ColonnaDi(tabellaCopie, C_DA_ALLORA).setCellRenderer(new Quanti(true));
        ColonnaDi(tabellaWallet, W_DIFFERENZA).setCellRenderer(new Quanti(true));
        ColonnaDi(tabellaWallet, W_NOME).setCellRenderer(new Cella(Colonne.TESTO) {
            @Override
            String Suggerimento(JTable t, Object valore, int r, String testo) {
                return String.valueOf(t.getModel().getValueAt(r, W_CHIAVE));
            }
        });
        ColonnaDi(tabellaBackup, B_STATO).setCellRenderer(new ColonnaPastiglie() {
            @Override
            StatoAnno Stato(JTable t, int r) {
                String s = String.valueOf(t.getModel().getValueAt(r, B_STATO));
                return s.isEmpty() ? null : new StatoAnno(s, s.startsWith("Con") ? Colore.ARANCIO : Colore.BLU, "");
            }
        });
        Larghezze();
        tabellaBackup.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || riempimento) return;
            backupScelti = Scelte(tabellaBackup, B_FILE);
            Scelto();
        });
        tabellaCopie.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || riempimento) return;
            copieScelte = Scelte(tabellaCopie, C_FILE);
            Scelto();
        });
    }

    /** Su una finestra stretta spariscono prima le colonne che si leggono anche a destra. */
    private void Larghezze() {
        int w = getWidth();
        boolean stretta = w > 0 && w < 1240, minima = w > 0 && w < 1060;
        Colonna(tabellaBackup, B_QUANDO, "Fatto il", 118, 130, null);
        Colonna(tabellaBackup, B_CHI, "Da chi", 88, 96, null);
        Colonna(tabellaBackup, B_MOVIMENTI, "Movimenti", 78, 86, null);
        Colonna(tabellaBackup, B_DA_ALLORA, "Da allora", 74, 80, null);
        Colonna(tabellaBackup, B_PREZZI, "Prezzi", 80, 86, null);
        Colonna(tabellaBackup, B_PESA, "Dimensione", 84, 90, null);
        SoloSePiena(tabellaBackup, B_STATO, "", 146, 150);
        SoloSePiena(tabellaBackup, B_NOTA, "Nota", 90, 200);
        if (stretta) Nascondi(tabellaBackup, B_PREZZI, B_NOTA);
        if (minima) Nascondi(tabellaBackup, B_PESA);
        Colonna(tabellaCopie, C_QUANDO, "Fatta il", 118, 130, null);
        Colonna(tabellaCopie, C_PERCHE, "Quando", 170, 260, null);
        Colonna(tabellaCopie, C_MOVIMENTI, "Movimenti", 78, 100, null);
        Colonna(tabellaCopie, C_DA_ALLORA, "Da allora", 74, 100, null);
        Colonna(tabellaCopie, C_PESA, "Dimensione", 84, 100, null);
        Colonna(tabellaWallet, W_NOME, "Wallet", 150, 320, null);
        Colonna(tabellaWallet, W_ALLORA, vista == Vista.COPIE ? "Nella copia" : "Nel backup", 84, 100, null);
        Colonna(tabellaWallet, W_ADESSO, "Adesso", 78, 100, null);
        Colonna(tabellaWallet, W_DIFFERENZA, "Da allora", 78, 100, null);
        scorri.forEach((t, s) -> {
            AdattaScorrimento(t, s, INTESTAZIONE);
            //un titolo cambiato da solo non si ridisegna
            t.getTableHeader().repaint();
        });
    }

    // ------------------------------------------------------------------------------------------------ riempimento

    /** Rilegge le cartelle dei backup e delle copie. Da chiamare quando la pagina si apre. */
    void Aggiorna() {
        adesso = CopieMovimenti.Riassumi(Principale.MappaCryptoWallet.values());
        backup = Backup_Restore.Elenco();
        copie = CopieMovimenti.Elenco();
        try {
            presentate = Dichiarazioni.BackupDelleDefinitive();
        } catch (RuntimeException e) {
            LoggerGC.ScriviErrore(e);
            presentate = Map.of();
        }
        //salvando o annullando da un'altra pagina la striscia non dice più niente di vero
        if (daCopia && MovimentiDaSalvare.Confronta(Principale.MappaCryptoWallet.values()).Nessuna()) Striscia(null);
        if (prima != null && !prima.isFile()) Striscia(null);
        Riquadri();
        Vai(vista);
    }

    private static String Nome(Manifest m) {
        return m.Archivio.getName();
    }

    private static String Chiave(File f) {
        return f.getName() + "|" + f.length() + "|" + f.lastModified();
    }

    private void Riquadri() {
        Map<String, String[]> m = new LinkedHashMap<>();
        List<Manifest> tuoi = backup.stream().filter(x -> !x.Automatico).toList();
        Manifest u = backup.isEmpty() ? null : backup.get(0);
        m.put(Vista.TUTTI.name(), new String[] {"L'ultimo backup", u == null ? "Mai" : Principale_BackupVista.Quando(u.Creato, LocalDate.now()), u == null ? "non ne hai ancora fatti"
                : Principale_BackupVista.DaAllora(Principale_BackupVista.Movimenti(u, letti.get(Chiave(u.Archivio))), adesso.movimenti())});
        m.put(Vista.TUOI.name(), new String[] {"Fatti da te", String.valueOf(tuoi.size()), Pesano(tuoi)});
        m.put(Vista.PROGRAMMA.name(), new String[] {"Fatti dal programma", String.valueOf(backup.size() - tuoi.size()), "prima di cambiare i tuoi dati"});
        m.put(Vista.COPIE.name(), new String[] {"Copie dei movimenti", String.valueOf(copie.size()), "solo i movimenti, tenute sei mesi"});
        carte.Riempi(new ArrayList<>(m.keySet()), k -> new CartaAnno(m.get(k)[0], m.get(k)[1], Testuale(MascheraUI.EtichettaPiccola(m.get(k)[2]))), k -> Vai(Vista.valueOf(k)));
        carte.Accendi(vista.name());
        Icone.AdattaIconeAlTema(this);
    }

    private static String Pesano(Collection<Manifest> l) {
        return l.isEmpty() ? "nessuno" : Backup_Restore.DimensioneLeggibile(l.stream().mapToLong(m -> m.DimensioneCompressa).sum());
    }

    void Vai(Vista v) {
        vista = v;
        carte.Accendi(v.name());
        Riempi();
    }

    private List<Manifest> InVista() {
        return switch (vista) {
            case TUOI -> backup.stream().filter(m -> !m.Automatico).toList();
            case PROGRAMMA -> backup.stream().filter(m -> m.Automatico).toList();
            default -> backup;
        };
    }

    private void Riempi() {
        riempimento = true;
        try {
            if (vista == Vista.COPIE) RiempiCopie();
            else RiempiBackup();
        } finally {
            riempimento = false;
        }
        boolean niente = vista == Vista.COPIE ? copie.isEmpty() : InVista().isEmpty();
        if (niente) {
            titoloVuoto.setText(vista == Vista.COPIE ? "Nessuna copia dei movimenti" : backup.isEmpty() ? "Nessun backup" : vista == Vista.TUOI ? "Non ne hai fatto nessuno" : "Il programma non ne ha fatto nessuno");
            testoVuoto.setText(vista == Vista.COPIE ? "Il programma ne fa una a ogni Salva, e una quando una versione nuova sistema l'archivio."
                    : vista == Vista.PROGRAMMA ? "Ne fa uno da solo prima di un ripristino, di una pulizia o di un aggiornamento." : "Un backup è un file solo con tutto l'archivio.\nFanne uno prima di una modifica importante, e copialo anche fuori da questo computer.");
        }
        carteElenco.show(elenco, niente ? VUOTO : vista == Vista.COPIE ? COPIE : BACKUP);
        Larghezze();
        AltezzaElenco();
        Scelto();
        if (vista == Vista.COPIE) ContaCopie();
    }

    private void RiempiBackup() {
        GUI_CoperturaRapporti.Riempi(ordini.get(tabellaBackup), modelloBackup, () -> {
            for (Manifest m : InVista()) {
                int n = Principale_BackupVista.Movimenti(m, letti.get(Chiave(m.Archivio)));
                Dichiarazioni.Dichiarazione d = presentate.get(Nome(m));
                modelloBackup.addRow(new Object[] {m.Creato.length() > 16 ? m.Creato.substring(0, 16) : m.Creato, m.Automatico ? "Il programma" : m.Importato ? "Importato" : "Tu", n, adesso.movimenti() - n,
                    "completi".equals(m.LivelloPrezzi) ? "Tutti" : "assenti".equals(m.LivelloPrezzi) ? "Nessuno" : "Essenziali", m.DimensioneCompressa,
                    d != null ? "Dichiarazione " + d.Anno : m.ChiaviApi ? "Con le chiavi API" : "", m.Nota, Nome(m)});
            }
        });
        Riseleziona(tabellaBackup, B_FILE, backupScelti, true);
        backupScelti = Scelte(tabellaBackup, B_FILE);
    }

    private void RiempiCopie() {
        GUI_CoperturaRapporti.Riempi(ordini.get(tabellaCopie), modelloCopie, () -> {
            for (Copia c : copie) {
                Riassunto r = contate.get(c.Chiave());
                modelloCopie.addRow(new Object[] {c.quando(), c.Nome(), r == null ? null : r.movimenti(), r == null ? null : adesso.movimenti() - r.movimenti(), c.pesa(), c.file().getName()});
            }
        });
        Riseleziona(tabellaCopie, C_FILE, copieScelte, true);
        copieScelte = Scelte(tabellaCopie, C_FILE);
    }

    /** L'elenco prende quello che serve, fino a poco più di metà: sotto devono restare i wallet. */
    private void AltezzaElenco() {
        int alta = tabellaBackup.getRowHeight(), spazio = centro.getHeight() <= 0 ? 400 : centro.getHeight(), righe = vista == Vista.COPIE ? modelloCopie.getRowCount() : modelloBackup.getRowCount();
        int ciStanno = Math.max(4, (spazio * 56 / 100 - INTESTAZIONE) / alta);
        int alte = righe == 0 ? 180 * Math.max(12, getFont().getSize()) / 12 : INTESTAZIONE + Math.max(1, Math.min(ciStanno, righe)) * alta + 3;
        if (elenco.isPreferredSizeSet() && elenco.getPreferredSize().height == alte) return;
        elenco.setPreferredSize(new Dimension(100, alte));
        elenco.setMinimumSize(new Dimension(100, INTESTAZIONE + 3 * alta));
        SwingUtilities.invokeLater(this::revalidate);
    }

    private void RiempiWallet(Map<String, Integer> allora) {
        GUI_CoperturaRapporti.Riempi(ordini.get(tabellaWallet), modelloWallet, () -> {
            if (allora != null) for (DaWallet d : Principale_BackupVista.PerWallet(allora, adesso.perWallet())) {
                Wallet w = new Wallet(d.wallet(), 0, "", "");
                modelloWallet.addRow(new Object[] {PulizieUI.Nome(w), d.allora(), d.adesso(), d.Differenza(), d.wallet()});
            }
        });
        AdattaScorrimento(tabellaWallet, scorri.get(tabellaWallet), INTESTAZIONE);
    }

    // ------------------------------------------------------------------------------------------------ letture fuori dall'EDT

    private <T> void Leggi(String chiave, Map<String, T> dove, Supplier<T> lettura, Runnable poi) {
        if (dove.containsKey(chiave) || !inLettura.add(chiave)) return;
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() {
                return lettura.get();
            }

            @Override
            protected void done() {
                inLettura.remove(chiave);
                try {
                    T t = get();
                    if (t != null) dove.put(chiave, t);
                } catch (InterruptedException | ExecutionException e) {
                    LoggerGC.ScriviErrore(e);
                    return;
                }
                poi.run();
            }
        }.execute();
    }

    private void Controlla(Manifest m) {
        String k = Chiave(m.Archivio);
        Leggi(k, letti, () -> Backup_Restore.Controlla(m.Archivio), () -> {
            Controllo c = letti.get(k);
            //il numero vero può essere un altro: l'elenco e il riquadro lo dicono
            if (c != null && c.Integro() && c.Movimenti() >= 0 && c.Movimenti() != m.MovimentiTotali) {
                Riquadri();
                if (vista != Vista.COPIE) Riempi();
            } else if (vista != Vista.COPIE && backupScelti.equals(Set.of(Nome(m)))) {
                Scelto();
            }
        });
    }

    /** Una alla volta, dalla più recente: sono decine di file. */
    private void ContaCopie() {
        Copia c = copie.stream().filter(x -> !contate.containsKey(x.Chiave()) && !inLettura.contains(x.Chiave())).findFirst().orElse(null);
        if (c == null) return;
        Leggi(c.Chiave(), contate, () -> {
            try {
                return CopieMovimenti.Riassumi(CopieMovimenti.Leggi(c.file()));
            } catch (IOException e) {
                LoggerGC.ScriviErrore(e);
                return new Riassunto(0, Map.of(), "", "");
            }
        }, () -> {
            if (vista != Vista.COPIE) return;
            Riassunto r = contate.get(c.Chiave());
            for (int i = 0; i < modelloCopie.getRowCount(); i++) if (modelloCopie.getValueAt(i, C_FILE).equals(c.file().getName())) {
                modelloCopie.setValueAt(r.movimenti(), i, C_MOVIMENTI);
                modelloCopie.setValueAt(adesso.movimenti() - r.movimenti(), i, C_DA_ALLORA);
            }
            if (copieScelte.equals(Set.of(c.file().getName()))) Scelto();
            ContaCopie();
        });
    }

    // ------------------------------------------------------------------------------------------------ a destra

    private void Scelto() {
        List<JComponent> l = new ArrayList<>();
        if (vista == Vista.COPIE) DellaCopia(l);
        else DelBackup(l);
        destra.removeAll();
        for (JComponent x : l) destra.add(x);
        Icone.AdattaIconeAlTema(destra);
        colonnaDestra.revalidate();
        colonnaDestra.repaint();
        SwingUtilities.invokeLater(() -> colonnaDestra.getVerticalScrollBar().setValue(0));
    }

    private static JPanel Stato(String testo, Colore colore) {
        return Pillola(new StatoAnno(testo, colore, ""));
    }

    private static List<JComponent> Componenti(List<Fatto> fatti) {
        List<JComponent> l = new ArrayList<>();
        for (Fatto f : fatti) l.add(f.testo().isEmpty() ? OpzioniUI.Titolone(f.titolo(), 0f) : EffettoSpostamento.Fatto(f.titolo(), f.testo()));
        return l;
    }

    private List<Manifest> Scelti() {
        return InVista().stream().filter(m -> backupScelti.contains(Nome(m))).toList();
    }

    private void DelBackup(List<JComponent> l) {
        List<Manifest> scelti = Scelti();
        if (scelti.size() != 1) {
            RiempiWallet(null);
            if (scelti.isEmpty()) return;
            schedaScelto.Mostra(9, List.of(Titolo(scelti.size() + " backup scelti"), Piccola(Pesano(scelti)), Pericolo("Elimina " + scelti.size() + " backup", () -> Elimina(scelti))));
            l.add(schedaScelto.scheda);
            return;
        }
        Manifest m = scelti.get(0);
        Controllo c = letti.get(Chiave(m.Archivio));
        if (c == null) Controlla(m);
        Backup_Compatibilita.Verdetto v = Backup_Compatibilita.Verifica(m);
        Dichiarazioni.Dichiarazione d = presentate.get(Nome(m));
        RiempiWallet(m.MovimentiPerWallet);
        List<JComponent> k = new ArrayList<>();
        k.add(m.Automatico ? Stato("Fatto dal programma", Colore.GRIGIO) : m.Importato ? Stato("Importato", Colore.GRIGIO) : Stato("Fatto da te", Colore.BLU));
        k.add(Titolo(Principale_BackupVista.Data(m.Creato)));
        k.add(Piccola("Alle " + Principale_BackupVista.Ora(m.Creato) + ", con la versione " + m.Versione));
        if (!m.Nota.isEmpty()) k.add(OpzioniUI.Spento("«" + m.Nota + "»"));
        k.add(Griglia(Dato("Movimenti", Principale_BackupVista.Numero(Principale_BackupVista.Movimenti(m, c))), Dato("Fino al", m.UltimoMovimento.isEmpty() ? "-" : Principale_BackupVista.Data(m.UltimoMovimento)),
                Dato("Dimensione", Backup_Restore.DimensioneLeggibile(m.DimensioneCompressa)), Dato("File", Nome(m))));
        JButton ripristina = OpzioniUI.Pulsante("Ripristina questo backup", "Ripristina", true, () -> Ripristina(m));
        ripristina.setEnabled(v.Ripristinabile() && (c == null || c.Integro()));
        k.add(ripristina);
        k.add(Affianco(OpzioniUI.Pulsante("Copia altrove", "Upload", false, () -> Principale_Backup.EsportaBackup(m.Archivio, Finestra())), OpzioniUI.Pulsante("Elimina", "Cestino", false, () -> Elimina(List.of(m)))));
        k.add(SezioniUI.Fila(java.awt.FlowLayout.LEFT, 0, SezioniUI.Leggero(m.Nota.isEmpty() ? "Scrivi una nota" : "Cambia la nota", "Modifica", null, () -> Nota(m))));
        schedaScelto.Mostra(9, k);
        l.add(schedaScelto.scheda);
        List<JComponent> q = new ArrayList<>();
        for (String[] r : Principale_BackupVista.Contenuto(m, c)) {
            boolean no = r[1].isEmpty();
            JLabel nome = no ? MascheraUI.EtichettaPiccola(r[0]) : new JLabel(r[0]), quanto = no ? MascheraUI.EtichettaPiccola("No") : Grande(r[1], 0f);
            JPanel riga = Bordo(8, 0);
            riga.add(nome, BorderLayout.CENTER);
            riga.add(quanto, BorderLayout.EAST);
            q.add(riga);
        }
        schedaContiene.Mostra(7, q);
        l.add(schedaContiene.scheda);
        schedaControllo.Mostra(9, Componenti(Principale_BackupVista.Controllo(m, c, v, d)));
        l.add(schedaControllo.scheda);
    }

    private void DellaCopia(List<JComponent> l) {
        List<Copia> scelte = copie.stream().filter(c -> copieScelte.contains(c.file().getName())).toList();
        if (scelte.size() != 1) {
            RiempiWallet(null);
            if (scelte.isEmpty()) return;
            schedaScelto.Mostra(9, List.of(Titolo(scelte.size() + " copie scelte"), Piccola(Backup_Restore.DimensioneLeggibile(scelte.stream().mapToLong(Copia::pesa).sum())), Pericolo("Elimina " + scelte.size() + " copie", () -> EliminaCopie(scelte))));
            l.add(schedaScelto.scheda);
            return;
        }
        Copia c = scelte.get(0);
        Riassunto r = contate.get(c.Chiave());
        RiempiWallet(r == null ? null : r.perWallet());
        List<JComponent> k = new ArrayList<>(List.of(Stato("Solo i movimenti", Colore.GRIGIO), Titolo(c.Nome()), Piccola(FunzioniDate.DataItaliana(c.quando()))));
        k.add(Griglia(Dato("Movimenti", r == null ? "..." : Principale_BackupVista.Numero(r.movimenti())), Dato("Adesso", Principale_BackupVista.Numero(adesso.movimenti())),
                Dato("Fino al", r == null || r.ultimo().isEmpty() ? "-" : Principale_BackupVista.Data(r.ultimo())), Dato("Dimensione", Backup_Restore.DimensioneLeggibile(c.pesa()))));
        JButton torna = OpzioniUI.Pulsante("Torna a questi movimenti", "Ripristina", true, () -> TornaA(c));
        torna.setEnabled(r != null && r.movimenti() > 0);
        k.add(torna);
        k.add(OpzioniUI.Pulsante("Elimina", "Cestino", false, () -> EliminaCopie(List.of(c))));
        schedaScelto.Mostra(9, k);
        l.add(schedaScelto.scheda);
        schedaSuccede.Mostra(9, Componenti(List.of(new Fatto("Cambiano solo i movimenti", "Gruppi, opzioni, prezzi e documenti restano quelli di adesso."),
                new Fatto("Niente è definitivo fino al Salva", "Con Annulla tornano i movimenti salvati."))));
        l.add(schedaSuccede.scheda);
    }

    // ------------------------------------------------------------------------------------------------ azioni

    private Window Finestra() {
        return SwingUtilities.getWindowAncestor(this);
    }

    /** @param r {@code null} per toglierla */
    private void Striscia(Risultato r, JComponent... pulsanti) {
        strisce.removeAll();
        strisce.setVisible(r != null);
        if (r == null) {
            prima = null;
            daCopia = false;
        } else {
            SchedaUI.Striscia s = new SchedaUI.Striscia(r.colore(), pulsanti);
            s.Mostra(r.titolo(), r.testo());
            strisce.add(s, BorderLayout.CENTER);
            Icone.AdattaIconeAlTema(strisce);
        }
        revalidate();
        repaint();
    }

    private static MovimentiDaSalvare.Differenze DaSalvare() {
        return MovimentiDaSalvare.Confronta(Principale.MappaCryptoWallet.values());
    }

    /** @return {@code false} se non si sono potuti salvare: chi chiama si ferma */
    private boolean Salvati() {
        azioni.Salva();
        if (DaSalvare().Nessuna()) return true;
        Messaggi.WarningMessage("Backup", "I movimenti non si sono potuti salvare", "Non è cambiato niente.<br>Il dettaglio è nel log.", Finestra());
        return false;
    }

    private void Fai() {
        GUI_FaiBackup.Scelte s = GUI_FaiBackup.Chiedi(Finestra(), DaSalvare());
        if (s == null || s.salva() && !Salvati()) return;
        File f = Principale_Backup.EseguiBackup(s.opzioni(), Finestra());
        if (f == null) return;
        backupScelti = Set.of(f.getName());
        if (vista == Vista.PROGRAMMA || vista == Vista.COPIE) vista = Vista.TUTTI;
        Striscia(new Risultato(Colore.VERDE, "Backup fatto.", "Sta in questo computer: copialo anche altrove, con «Copia altrove»."));
        Aggiorna();
    }

    private void Importa() {
        File f = Principale_Backup.ImportaBackup(Finestra());
        if (f == null) return;
        backupScelti = Set.of(f.getName());
        vista = Vista.TUTTI;
        Striscia(new Risultato(Colore.VERDE, "Backup importato.", "È una copia: i tuoi dati non sono cambiati."));
        Aggiorna();
    }

    private void Elimina(List<Manifest> quali) {
        if (!Principale_Backup.EliminaBackup(quali.stream().map(m -> m.Archivio).toList(), Finestra())) return;
        Aggiorna();
    }

    private void Nota(Manifest m) {
        String nota = Dialoghi.showInputDialog(this, "Una riga per riconoscere il backup del " + Principale_BackupVista.Data(m.Creato) + ".", "Nota", javax.swing.JOptionPane.PLAIN_MESSAGE, m.Nota);
        if (nota == null || nota.trim().equals(m.Nota)) return;
        if (!Backup_Restore.ImpostaNota(m, nota)) Messaggi.WarningMessage("Backup", "La nota non si è potuta scrivere", "Può mancare lo spazio, o il permesso.", Finestra());
        Aggiorna();
    }

    private void Ripristina(Manifest m) {
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        int[] movimenti = null;
        try {
            movimenti = MovimentiDaSalvare.Rispetto(Principale.MappaCryptoWallet.values(), Backup_Restore.LeggiMovimenti(m.Archivio));
        } catch (IOException | RuntimeException e) {
            LoggerGC.ScriviErrore(e);
        } finally {
            setCursor(Cursor.getDefaultCursor());
        }
        GUI_RipristinaBackup.Scelte s = GUI_RipristinaBackup.Chiedi(Finestra(), m, letti.get(Chiave(m.Archivio)), Backup_Compatibilita.Verifica(m), movimenti, DaSalvare());
        if (s == null || s.salva() && !Salvati()) return;
        Ripristina(m, s.gruppi(), false);
    }

    private void TornaPrima() {
        Manifest m = prima == null ? null : Backup_Restore.LeggiManifest(prima);
        if (m == null) {
            Striscia(null);
            return;
        }
        if (!DaSalvare().Nessuna() && Dialoghi.showConfirmDialog(this, "Dopo il ripristino hai cambiato dei movimenti, e non li hai salvati.\nTornando a com'era prima si perdono.\n\nProcedere?", "Torna a com'era prima",
                javax.swing.JOptionPane.YES_NO_OPTION, javax.swing.JOptionPane.WARNING_MESSAGE) != javax.swing.JOptionPane.YES_OPTION) return;
        Ripristina(m, gruppiPrima, true);
    }

    /** @param indietro si torna a com'era prima di un ripristino */
    private void Ripristina(Manifest m, Set<Backup_Restore.Gruppo> gruppi, boolean indietro) {
        EsitoRipristino e = Principale_Backup.Ripristina(m, gruppi, Finestra());
        if (e != null) Ripristinato(e, m, gruppi, indietro);
        Aggiorna();
    }

    /** Rilegge i dati rimessi e dice com'è andata. */
    void Ripristinato(EsitoRipristino e, Manifest m, Set<Backup_Restore.Gruppo> gruppi, boolean indietro) {
        if (indietro && deduzioneTolta) DeduzioneCommissioni.AnnullaComeNelBackup();
        deduzioneTolta = e.DeduzioneTolta;
        boolean ricaricato = azioni.DopoRipristino(e);
        Risultato r = !e.Riuscito ? new Risultato(Colore.ROSSO, "Il ripristino si è fermato a metà.", String.join("\n", e.Avvisi) + "\nPuoi tornare a com'era prima.")
                : !ricaricato ? new Risultato(Colore.ROSSO, "I dati sono tornati, ma il programma non li ha riletti.", "Chiudilo e riaprilo.")
                : Principale_BackupVista.DopoIlRipristino(e, Principale_BackupVista.Data(m.Creato), Backup_Restore.ImprontaPlusvalenze());
        if (indietro && r.colore() == Colore.VERDE) r = new Risultato(Colore.VERDE, "È tutto com'era prima del ripristino.", "Se ci ripensi, puoi tornare di nuovo indietro.");
        Striscia(r, rimetti);
        prima = e.Sicurezza;
        gruppiPrima = gruppi.isEmpty() ? Set.of() : EnumSet.copyOf(gruppi);
    }

    private void TornaA(Copia c) {
        MovimentiDaSalvare.Differenze d = DaSalvare();
        Riassunto r = contate.get(c.Chiave());
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        Fatto f;
        try {
            f = Principale_BackupVista.Movimenti(MovimentiDaSalvare.Rispetto(Principale.MappaCryptoWallet.values(), CopieMovimenti.Leggi(c.file())), false);
        } catch (IOException e) {
            LoggerGC.ScriviErrore(e);
            Messaggi.WarningMessage("Copie dei movimenti", "La copia non si legge", "Il dettaglio è nel log.", Finestra());
            return;
        } finally {
            setCursor(Cursor.getDefaultCursor());
        }
        String testo = f.titolo() + ".\n" + f.testo() + (d.Nessuna() ? "" : "\n\nLe modifiche non salvate si perdono: " + d.Testo() + ".") + "\n\nFino al Salva puoi annullare.\nProcedere?";
        if (Dialoghi.showConfirmDialog(this, testo, "Torna ai movimenti del " + Principale_BackupVista.Data(c.quando()), javax.swing.JOptionPane.YES_NO_OPTION, javax.swing.JOptionPane.QUESTION_MESSAGE)
                != javax.swing.JOptionPane.YES_OPTION) return;
        if (!azioni.TornaA(c)) return;
        Striscia(new Risultato(Colore.BLU, "Questi sono i movimenti del " + Principale_BackupVista.Data(c.quando()) + (r == null ? "." : ", " + Principale_OpzioniVista.Movimenti(r.movimenti()) + "."),
                "Diventa definitivo con il Salva. Con Annulla tornano quelli di prima."), annulla, salva);
        daCopia = true;
        Aggiorna();
    }

    private void EliminaCopie(List<Copia> quali) {
        AppDialog.DialogResult r = AppDialog.builder(Finestra()).windowTitle("Copie dei movimenti").bodyTitle(quali.size() == 1 ? "Eliminare questa copia?" : "Eliminare " + quali.size() + " copie?").showTitleInBody(true).theme()
                .type(AppDialog.DialogType.WARNING).message("").details("I movimenti di adesso non cambiano.<br>" + (quali.size() == 1 ? "La copia non si può riavere." : "Le copie non si possono riavere."))
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("elimina", "Elimina").role(AppDialog.ActionRole.DANGER).build()).showDialog();
        if (r == null || !r.isAction("elimina")) return;
        int no = 0;
        for (Copia c : quali) if (!CopieMovimenti.Elimina(c)) no++;
        if (no > 0) Messaggi.WarningMessage("Copie dei movimenti", no == 1 ? "Una copia non si è potuta eliminare" : no + " copie non si sono potute eliminare", "Può essere aperta in un altro programma.", Finestra());
        Aggiorna();
    }

    // ------------------------------------------------------------------------------------------------ Vai a, prove

    @Override
    public List<Principale_Menu.Opzione> Opzioni(Principale_Menu.Voce pagina) {
        List<Principale_Menu.Opzione> l = new ArrayList<>();
        int i = 0;
        for (Map.Entry<String, String> v : Principale_BackupVista.VociVaiA().entrySet()) {
            Vista dove = i++ == 2 ? Vista.COPIE : Vista.TUTTI;
            l.add(new Principale_Menu.Opzione(pagina, v.getKey(), v.getValue(), (Runnable) () -> Vai(dove)));
        }
        return l;
    }

    /** Per i test e le prove: i riquadri in alto, da sinistra. */
    List<JToggleButton> Riquadri_() {
        return carte.Carte();
    }

    /** Per i test e le prove: backup, copie, wallet. */
    List<JTable> Tabelle_() {
        return List.of(tabellaBackup, tabellaCopie, tabellaWallet);
    }

    /** Per i test e le prove: le letture in corso sono finite. */
    boolean Fermo_() {
        return inLettura.isEmpty() && (vista != Vista.COPIE || copie.stream().allMatch(c -> contate.containsKey(c.Chiave())));
    }

    /** Per i test e le prove: vista e che cosa dice la striscia. */
    String Stato_() {
        return vista + "|" + (strisce.isVisible() && strisce.getComponentCount() > 0 && strisce.getComponent(0) instanceof SchedaUI.Striscia s ? s.Testo() : "");
    }
}
