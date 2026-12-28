package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.PulizieUI.*;
import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import com.giacenzecrypto.giacenze_crypto.Principale_ProfiliVista.Misura;
import com.giacenzecrypto.giacenze_crypto.Principale_RT_Vista.StatoAnno;
import com.giacenzecrypto.giacenze_crypto.ProfiliUtente.DatiContribuente;
import com.giacenzecrypto.giacenze_crypto.ProfiliUtente.Profilo;
import com.giacenzecrypto.giacenze_crypto.SezioniUI.Colore;
import java.awt.BorderLayout;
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
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.stream.Collectors;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JToggleButton;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

/**
 * La pagina <i>Profili</i> di Opzioni, scritta a mano (27/12/2026): i contribuenti di {@link ProfiliUtente}, con quanto c'è in ognuno, l'ultimo backup e i dati che mancano per l'F24. Testi e
 * misure sono in {@link Principale_ProfiliVista}, le finestre {@link GUI_NuovoProfilo} e {@link GUI_DatiProfilo}.
 *
 * <p>Il nome di un profilo può essere quello di una persona: non va mai nel log, solo l'id.</p>
 */
final class GUI_Profili_Pannello extends JPanel {

    private static final long serialVersionUID = 1L;

    /** Quello che la pagina chiede alla finestra principale. */
    interface Azioni {
        /** Chiude il programma e lo riapre con questo profilo. */
        void ApriProfilo(String id);

        /** Un nome è cambiato, o i profili sono diventati più di uno: si rifà il titolo della finestra. */
        void NomiCambiati();

        void Apri(Principale_Menu.Voce pagina);
    }

    enum Carta { APERTO, TUTTI, SENZA_BACKUP, SENZA_DATI }

    private static final int P_NOME = 0, P_CHI = 1, P_MOVIMENTI = 2, P_USO = 3, P_BACKUP = 4, P_SPAZIO = 5, P_STATO = 6, P_ID = 7;

    private final transient Azioni azioni;
    private final transient Striscia striscia = new Striscia(Colore.ROSSO);
    private final CarteAnni carte = new CarteAnni(this, 170);
    private final JPanel destra = new JPanel(new Pila(10));
    private JScrollPane colonnaDestra;
    private final JButton nuovo = DiTesta("Nuovo profilo", "Nuovo", "Un altro contribuente, vuoto o da una copia", this::Nuovo);
    private final DefaultTableModel modello = Modello(new Class<?>[] {Object.class, Object.class, Integer.class, Object.class, Object.class, Long.class, Object.class, Object.class},
            "Profilo", "Contribuente", "Movimenti", "Ultima apertura", "Ultimo backup", "Spazio", "", "Id");
    private final JTable tabella = new JTable(modello);
    //Un sorter solo per tutta la vita della tabella
    private final transient TableRowSorter<DefaultTableModel> ordine = new TableRowSorter<>(modello);
    private final JScrollPane scorri = new JScrollPane(tabella);
    private final OpzioniUI.Scheda schedaScelto = new OpzioniUI.Scheda(null), schedaChi = new OpzioniUI.Scheda("Il contribuente"), schedaNote = new OpzioniUI.Scheda("Note"),
            schedaDove = new OpzioniUI.Scheda("Dove si vedono");

    private transient List<Profilo> profili = List.of();
    private transient Map<String, Misura> misure = Map.of();
    private boolean leggibile = true, riempimento;
    private Carta carta = Carta.TUTTI;
    private String scelto = "";
    private transient SwingWorker<Map<String, Misura>, Void> lavoro;

    GUI_Profili_Pannello(Azioni azioni) {
        this.azioni = azioni;
        tabella.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        Prepara(tabella, "Profili", ordine, scorri, new int[] {P_ID}, null, null, null, null, "Quelli nella cartella del profilo", "Senza quello che è in comune fra i profili, come i prezzi", null, null);
        ColonnaDi(tabella, P_STATO).setCellRenderer(new ColonnaPastiglie() {
            @Override
            StatoAnno Stato(JTable t, int r) {
                String id = String.valueOf(t.getModel().getValueAt(r, P_ID));
                Misura m = misure.get(id);
                return id.equals(ProfiliUtente.Aperto().id()) ? new StatoAnno("Aperto", Colore.VERDE, "") : m != null && m.backup().isEmpty() ? new StatoAnno("Senza backup", Colore.ARANCIO, "") : new StatoAnno("", Colore.GRIGIO, "");
            }
        });
        tabella.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || riempimento || tabella.getSelectedRow() < 0) return;
            scelto = Scelte(tabella, P_ID).iterator().next();
            Destra();
        });
        tabella.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e) && !scelto.equals(ProfiliUtente.Aperto().id())) Apri();
            }
        });
        setLayout(new BorderLayout(0, 10));
        setBorder(BorderFactory.createEmptyBorder(14, 18, 12, 18));
        JPanel alto = new JPanel(new Pila(10));
        alto.setOpaque(false);
        for (JComponent x : new JComponent[] {TestataPagina("Profili", "Ogni profilo è un contribuente, con i suoi movimenti, le sue opzioni, i documenti e i backup. Se ne apre uno per volta.", nuovo,
                DiTesta("Guida", "Libro", "Apre il manuale di questa pagina", () -> DocumentiAiuto.Apri(DocumentiAiuto.PROFILI, "scheda-profili"))), striscia, carte}) alto.add(x);
        add(alto, BorderLayout.NORTH);
        destra.setOpaque(false);
        colonnaDestra = ColonnaDestra(this, destra);
        JPanel pieno = Bordo(14, 0);
        pieno.add(scorri, BorderLayout.CENTER);
        pieno.add(colonnaDestra, BorderLayout.EAST);
        add(pieno, BorderLayout.CENTER);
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

    private Window Finestra() {
        return SwingUtilities.getWindowAncestor(this);
    }

    private static String Comune() {
        return VarStatiche.getCartellaComune();
    }

    private void Larghezze() {
        Colonna(tabella, P_NOME, "Profilo", 120, 200, null);
        Colonna(tabella, P_CHI, "Contribuente", 110, 180, null);
        Colonna(tabella, P_MOVIMENTI, "Movimenti", 78, 90, null);
        Colonna(tabella, P_USO, "Ultima apertura", 106, 150, null);
        Colonna(tabella, P_BACKUP, "Ultimo backup", 96, 120, null);
        Colonna(tabella, P_SPAZIO, "Spazio", 66, 80, null);
        Colonna(tabella, P_STATO, "", 104, 120, null);
        AdattaScorrimento(tabella, scorri, INTESTAZIONE);
    }

    // ------------------------------------------------------------------------------------------------ riempimento

    /** Rilegge il registro, e poi le misure fuori dall'EDT. Da chiamare quando la pagina si apre. */
    void Aggiorna() {
        ProfiliUtente.Registro r = ProfiliUtente.Leggi(Comune());
        profili = r.Elenco();
        leggibile = r.leggibile;
        striscia.Mostra(leggibile ? "" : "L'elenco dei profili non si legge", leggibile ? "" : "Il file " + ProfiliUtente.FILE_REGISTRO + " è rovinato: si vede solo il profilo principale, e il file non viene toccato.");
        nuovo.setEnabled(leggibile);
        if (profili.stream().noneMatch(p -> p.id().equals(scelto))) scelto = ProfiliUtente.Aperto().id();
        Mostra();
        Misura();
    }

    private void Mostra() {
        Riquadri();
        Riempi();
    }

    private void Misura() {
        if (lavoro != null) lavoro.cancel(false);
        Map<String, File> dove = new LinkedHashMap<>();
        for (Profilo p : profili) dove.put(p.id(), new File(ProfiliUtente.CartellaDi(Comune(), p)));
        String aperto = ProfiliUtente.Aperto().id();
        int movimenti = Principale.MappaCryptoWallet.size();
        SwingWorker<Map<String, Misura>, Void> w = new SwingWorker<>() {
            @Override
            protected Map<String, Misura> doInBackground() {
                Map<String, Misura> m = new HashMap<>();
                dove.forEach((id, f) -> m.put(id, Principale_ProfiliVista.Misura(f, id.equals(aperto) ? movimenti : -1)));
                return m;
            }

            @Override
            protected void done() {
                if (isCancelled()) return;
                try {
                    misure = get();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    LoggerGC.ScriviErrore(e.getCause());
                }
                Mostra();
            }
        };
        lavoro = w;
        w.execute();
    }

    private boolean SenzaBackup(Profilo p) {
        Misura m = misure.get(p.id());
        return m != null && m.backup().isEmpty();
    }

    private static boolean SenzaDati(Profilo p) {
        return !Principale_ProfiliVista.MancaPerF24(p.dati()).isEmpty();
    }

    private boolean Passa(Profilo p) {
        return switch (carta) {
            case APERTO -> p.id().equals(ProfiliUtente.Aperto().id());
            case TUTTI -> true;
            case SENZA_BACKUP -> SenzaBackup(p);
            case SENZA_DATI -> SenzaDati(p);
        };
    }

    private void Riquadri() {
        Map<String, String[]> m = new LinkedHashMap<>();
        List<Profilo> no = profili.stream().filter(this::SenzaBackup).toList(), dati = profili.stream().filter(GUI_Profili_Pannello::SenzaDati).toList();
        long peso = misure.values().stream().mapToLong(Misura::byteTotali).sum();
        m.put(Carta.APERTO.name(), new String[] {"Aperto adesso", ProfiliUtente.Aperto().nome(), Movimenti(Principale.MappaCryptoWallet.size())});
        m.put(Carta.TUTTI.name(), new String[] {"Tutti i profili", String.valueOf(profili.size()), misure.isEmpty() ? " " : Backup_Restore.DimensioneLeggibile(peso) + " sul disco"});
        m.put(Carta.SENZA_BACKUP.name(), new String[] {"Senza backup", misure.isEmpty() ? "..." : String.valueOf(no.size()), misure.isEmpty() ? " " : no.isEmpty() ? "ne hanno tutti almeno uno" : Nomi(no)});
        m.put(Carta.SENZA_DATI.name(), new String[] {"Dati che mancano", String.valueOf(dati.size()), dati.isEmpty() ? "l'F24 si compila per tutti" : "per il modello F24"});
        carte.Riempi(new ArrayList<>(m.keySet()), k -> {
            CartaAnno c = new CartaAnno(m.get(k)[0], " ", Testuale(MascheraUI.EtichettaPiccola(" ")));
            //i nomi li ha scelti l'utente: testo semplice, e mai nel log
            LoggerGC.NonRegistrare(c);
            Testi(c, m.get(k)[1], m.get(k)[2]);
            return c;
        }, k -> {
            carta = Carta.valueOf(k);
            Riempi();
        });
        carte.Accendi(carta.name());
        Icone.AdattaIconeAlTema(this);
    }

    private static void Testi(CartaAnno c, String grande, String sotto) {
        BorderLayout l = (BorderLayout) c.getLayout();
        JLabel g = (JLabel) l.getLayoutComponent(BorderLayout.CENTER), s = (JLabel) l.getLayoutComponent(BorderLayout.SOUTH);
        Testuale(g).setText(grande);
        g.setMinimumSize(new Dimension(20, g.getPreferredSize().height));
        s.setText(sotto);
    }

    private static String Nomi(List<Profilo> l) {
        return l.size() > 2 ? l.get(0).nome() + " e altri " + (l.size() - 1) : l.stream().map(Profilo::nome).collect(Collectors.joining(" e "));
    }

    private static String Movimenti(int n) {
        return n == 1 ? "1 movimento" : Principale_SituazioneImport.Numero(n) + " movimenti";
    }

    private void Riempi() {
        riempimento = true;
        try {
            List<Object[]> l = new ArrayList<>();
            for (Profilo p : profili) {
                if (!Passa(p)) continue;
                Misura m = misure.get(p.id());
                l.add(new Object[] {p.nome(), Vuoto((p.dati().nome() + " " + p.dati().cognome()).trim()), m == null || m.movimenti() < 0 ? null : m.movimenti(), Uso(p.ultimoUso()),
                    m == null ? "" : m.backup().isEmpty() ? "mai" : FunzioniDate.DataItaliana(m.backup()), m == null ? null : m.byteTotali(), "", p.id()});
            }
            Metti(tabella, l);
            Riseleziona(tabella, P_ID, List.of(scelto), true);
            if (tabella.getSelectedRow() >= 0) scelto = Scelte(tabella, P_ID).iterator().next();
        } finally {
            riempimento = false;
        }
        Larghezze();
        Destra();
    }

    private static String Uso(long millis) {
        if (millis <= 0) return "mai";
        String t = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
        return t.startsWith(LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))) ? "oggi alle " + t.substring(11) : t;
    }

    private Profilo Scelto() {
        return tabella.getSelectedRow() < 0 ? null : profili.stream().filter(p -> p.id().equals(scelto)).findFirst().orElse(null);
    }

    // ------------------------------------------------------------------------------------------------ a destra

    private void Destra() {
        Profilo p = Scelto();
        List<JComponent> l = new ArrayList<>(), chi = new ArrayList<>();
        if (p == null) {
            l.add(OpzioniUI.Titolone("Nessun profilo", 4f));
            l.add(OpzioniUI.Spento(carta == Carta.SENZA_BACKUP ? "Ogni profilo ha almeno un backup." : "Qui non ce n'è nessuno."));
        } else {
            boolean aperto = p.id().equals(ProfiliUtente.Aperto().id());
            Misura m = misure.get(p.id());
            l.add(SezioniUI.Fila(FlowLayout.LEFT, 0, SezioniUI.Pillola(aperto ? "Aperto adesso" : "Chiuso", aperto ? Colore.VERDE : Colore.GRIGIO)));
            l.add(OpzioniUI.Titolone(p.nome(), 6f));
            l.add(Griglia(Dato("Movimenti", m == null || m.movimenti() < 0 ? "-" : Principale_SituazioneImport.Numero(m.movimenti())), Dato("Ultimo backup", m == null ? "-" : m.backup().isEmpty() ? "mai" : FunzioniDate.DataItaliana(m.backup())),
                    Dato("Creato il", p.creato() <= 0 ? "-" : FunzioniDate.DataItaliana(Instant.ofEpochMilli(p.creato()).atZone(ZoneId.systemDefault()).toLocalDate().toString())), Dato("Ultima apertura", Uso(p.ultimoUso()))));
            if (ProfiliUtente.HaRipristinoIniziale(ProfiliUtente.CartellaDi(Comune(), p))) l.add(OpzioniUI.Spento("I suoi dati entrano quando lo apri la prima volta."));
            if (!aperto) {
                l.add(OpzioniUI.Pulsante("Apri questo profilo", "Avvia", true, this::Apri));
                l.add(OpzioniUI.Spento(RiavvioProgramma.Disponibile() ? "Il programma si chiude e si riapre con questo.\nSe ci sono movimenti non salvati, prima lo chiede." : "Poi chiudi il programma e riaprilo."));
            }
            JButton dove = OpzioniUI.Pulsante("Apri la cartella", "ApriLink", false, () -> Principale_Dichiarazioni.ApriFile(new File(ProfiliUtente.CartellaDi(Comune(), p)), Finestra()));
            l.add(aperto ? Affianco(dove, OpzioniUI.Pulsante("Fai un backup", "Salva", false, () -> azioni.Apri(Principale_Menu.Voce.BACKUP)))
                    : p.predefinito() || !leggibile ? dove : Affianco(dove, OpzioniUI.Pulsante("Togli dall'elenco", "Cestino", false, this::Togli)));
            if (!aperto && !p.predefinito()) l.add(OpzioniUI.Spento("Togliendolo dall'elenco i dati restano sul disco."));
            DatiContribuente d = p.dati();
            List<String> manca = Principale_ProfiliVista.MancaPerF24(d);
            chi.add(SezioniUI.Fila(FlowLayout.LEFT, 0, SezioniUI.Pillola(manca.isEmpty() ? "Completi per l'F24" : "Manca qualcosa per l'F24", manca.isEmpty() ? Colore.VERDE : Colore.ARANCIO)));
            chi.add(Griglia(Dato("Nome", Vuoto((d.nome() + " " + d.cognome()).trim())), Dato("Codice fiscale", Vuoto(d.codiceFiscale())), Dato("Nascita", Vuoto(Principale_ProfiliVista.Nascita(d.anagrafica()))),
                    Dato("Domicilio", Vuoto(Principale_ProfiliVista.Domicilio(d.anagrafica())))));
            if (!manca.isEmpty()) chi.add(OpzioniUI.Spento("Per compilare il modello F24 " + (manca.size() == 1 ? "manca " : "mancano ") + Principale_ProfiliVista.Elenco(manca) + ".\nSenza, quelle caselle restano vuote."));
            JButton cambia = OpzioniUI.Pulsante(manca.isEmpty() ? "Cambia i dati" : "Completa i dati", "Modifica", false, this::Cambia);
            cambia.setEnabled(leggibile);
            chi.add(cambia);
        }
        schedaScelto.Mostra(9, l);
        schedaChi.Mostra(9, chi);
        schedaNote.Mostra(0, p == null || p.dati().note().isBlank() ? List.of() : List.of(GUI_Dashboard.TestoACapo(p.dati().note())));
        schedaDove.Mostra(0, p == null ? List.of() : List.of(OpzioniUI.Spento("Nome e codice fiscale nelle dichiarazioni.\nNascita e domicilio solo nel modello F24.\nMai nei backup e nel log.")));
        destra.removeAll();
        for (OpzioniUI.Scheda s : List.of(schedaScelto, schedaChi, schedaNote, schedaDove)) if (s.scheda.isVisible()) destra.add(s.scheda);
        Icone.AdattaIconeAlTema(destra);
        destra.revalidate();
        destra.repaint();
        colonnaDestra.revalidate();
    }

    private static String Vuoto(String s) {
        return s.isBlank() ? "-" : s;
    }

    // ------------------------------------------------------------------------------------------------ azioni

    private void Apri() {
        Profilo p = Scelto();
        if (p == null || p.id().equals(ProfiliUtente.Aperto().id())) return;
        AppDialog.DialogResult r = AppDialog.builder(Finestra()).windowTitle("Apri il profilo").bodyTitle("Aprire il profilo \"" + p.nome() + "\"?").showTitleInBody(true).theme().type(AppDialog.DialogType.INFO)
                .message("Il programma si chiude e si riapre con il profilo scelto.").details("Se ci sono movimenti non salvati, prima della chiusura verrà chiesto se salvarli.")
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("apri", "Apri il profilo").role(AppDialog.ActionRole.PRIMARY).build()).showDialog();
        if (r != null && r.isAction("apri")) azioni.ApriProfilo(p.id());
    }

    private void Nuovo() {
        Profilo p = GUI_NuovoProfilo.Mostra(Finestra());
        if (p == null) return;
        carta = Carta.TUTTI;
        scelto = p.id();
        Aggiorna();
        azioni.NomiCambiati();
        AppDialog.DialogResult r = AppDialog.builder(Finestra()).windowTitle("Nuovo profilo").bodyTitle("Profilo \"" + p.nome() + "\" creato").showTitleInBody(true).theme().type(AppDialog.DialogType.SUCCESS)
                .message("Aprirlo ora?").details("Il programma si chiude e si riapre con il nuovo profilo.\nSe ci sono movimenti non salvati, prima della chiusura verrà chiesto se salvarli.")
                .action(AppDialog.DialogAction.builder("dopo", "Più tardi").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("apri", "Apri il profilo").role(AppDialog.ActionRole.PRIMARY).build()).showDialog();
        if (r != null && r.isAction("apri")) azioni.ApriProfilo(p.id());
    }

    private void Cambia() {
        //i dati si rileggono: un'altra copia del programma potrebbe averli cambiati
        Profilo p = ProfiliUtente.Leggi(Comune()).Trova(scelto);
        if (p == null || !GUI_DatiProfilo.Mostra(Finestra(), p)) return;
        Aggiorna();
        azioni.NomiCambiati();
    }

    private void Togli() {
        Profilo p = Scelto();
        if (p == null) return;
        AppDialog.DialogResult r = AppDialog.builder(Finestra()).windowTitle("Togli dall'elenco").bodyTitle("Togliere il profilo \"" + p.nome() + "\" dall'elenco?").showTitleInBody(true).theme()
                .type(AppDialog.DialogType.WARNING).message("Il profilo non comparirà più nell'elenco.")
                .details("La sua cartella resta sul disco con tutti i dati, e si può cancellare a mano:\n" + ProfiliUtente.CartellaDi(Comune(), p))
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("togli", "Togli dall'elenco").role(AppDialog.ActionRole.DANGER).build()).showDialog();
        if (r == null || !r.isAction("togli")) return;
        try {
            ProfiliUtente.RimuoviDallElenco(Comune(), p.id(), ProfiliUtente.Aperto().id());
        } catch (IOException e) {
            Messaggi.WarningMessage("Togli dall'elenco", "Il profilo è ancora nell'elenco", e.getMessage(), Finestra());
        }
        Aggiorna();
        azioni.NomiCambiati();
    }

    // ------------------------------------------------------------------------------------------------ prove

    /** Per i test e le prove: i riquadri in alto, da sinistra. */
    List<JToggleButton> Riquadri_() {
        return carte.Carte();
    }

    JTable Tabella_() {
        return tabella;
    }

    JPanel Destra_() {
        return destra;
    }

    boolean Misurato_() {
        return !misure.isEmpty();
    }

    Striscia Striscia_() {
        return striscia;
    }
}
