package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.PulizieUI.*;
import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import com.giacenzecrypto.giacenze_crypto.Principale_RT_Vista.StatoAnno;
import com.giacenzecrypto.giacenze_crypto.Principale_RetiVista.Chiave;
import com.giacenzecrypto.giacenze_crypto.Principale_RetiVista.Rete;
import com.giacenzecrypto.giacenze_crypto.Principale_RetiVista.Scelta;
import com.giacenzecrypto.giacenze_crypto.Principale_RetiVista.StatoChiave;
import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Fatto;
import com.giacenzecrypto.giacenze_crypto.SezioniUI.Colore;
import com.giacenzecrypto.giacenze_crypto.VerificaChiaviReti.Esito;
import com.giacenzecrypto.giacenze_crypto.VerificaChiaviReti.Servizio;
import com.giacenzecrypto.giacenze_crypto.VerificaChiaviReti.Stato;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.HierarchyEvent;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.ListSelectionModel;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

/**
 * La pagina <i>Reti e chiavi</i> di Opzioni, scritta a mano (27/12/2026): prima erano <i>ApiKey</i> e <i>Provider DeFi</i>. Da dove il programma legge i movimenti di ogni blockchain, se la
 * chiave c'è e va, e che cosa cambia aggiungendola o togliendola. Testi e regole sono in {@link Principale_RetiVista}, la prova di una chiave in {@link VerificaChiaviReti}.
 *
 * <p>Regole da non rompere:</p>
 * <ul>
 * <li>La pagina si rilegge ogni volta che compare e dopo ogni cambiamento: chi legge una rete dipende dalle chiavi (B70).</li>
 * <li>Una scelta vale subito, e si rimette dalla striscia. Non c'è un <i>Salva</i> che scriva quello che si vede (B70, B71).</li>
 * <li>Una chiave rifiutata non prende il posto di quella che c'è. Una che non si è potuta provare si salva lo stesso (B73).</li>
 * <li>Una chiave non finisce mai in una tabella, in un testo o nel log.</li>
 * </ul>
 */
final class GUI_Reti_Pannello extends JPanel implements Principale_Menu.ConOpzioni {

    private static final long serialVersionUID = 1L;

    enum Carta { TUE, FERME, TUTTE, CHIAVI }

    private static final int R_NOME = 0, R_WALLET = 1, R_MOVIMENTI = 2, R_SERVIZIO = 3, R_CHIAVE = 4, R_SCELTA = 5, R_ID = 6;
    private static final int K_NOME = 0, K_SERVE = 1, K_COSTO = 2, K_STATO = 3, K_QUANDO = 4, K_ID = 5;

    /** Verifica dei servizi, che è una finestra della finestra principale. */
    private final transient Runnable verificaServizi;
    /** Come si prova una chiave: nei test non esce in rete. */
    private transient BiFunction<Servizio, String, Esito> prova;

    private final JButton rimetti = SezioniUI.Bottone("Rimetti com'era", "Ripristina", null);
    private final JButton provaTutte = DiTesta("Prova tutte le chiavi", "Chiave", "Chiede a ogni servizio se la chiave salvata va ancora", this::ProvaTutte);
    private final transient Striscia striscia = new Striscia(Colore.BLU, rimetti);
    private final CarteAnni carte = new CarteAnni(this, 170);
    private final CardLayout carteCentro = new CardLayout();
    private final JPanel centro = new JPanel(carteCentro), destra = new JPanel(new Pila(10));
    private JScrollPane colonnaDestra;

    private final DefaultTableModel modelloReti = Modello(new Class<?>[] {Object.class, Integer.class, Integer.class, Object.class, Object.class, Object.class, Object.class},
            "Rete", "Wallet", "Movimenti", "Letta da", "Chiave", "Scelta", "Id");
    private final DefaultTableModel modelloChiavi = Modello(new Class<?>[] {Object.class, Object.class, Object.class, Object.class, Object.class, Object.class},
            "Servizio", "A che cosa serve", "Costo", "Stato", "Provata", "Id");
    private final JTable tabellaReti = new JTable(modelloReti), tabellaChiavi = new JTable(modelloChiavi);
    //Un sorter solo per tutta la vita di ogni tabella
    private final transient TableRowSorter<DefaultTableModel> ordineReti = new TableRowSorter<>(modelloReti), ordineChiavi = new TableRowSorter<>(modelloChiavi);
    private final JScrollPane scorriReti = new JScrollPane(tabellaReti), scorriChiavi = new JScrollPane(tabellaChiavi);
    private final JLabel vuoto = MascheraUI.EtichettaPiccola(" ");

    private final OpzioniUI.Scheda schedaScelta = new OpzioniUI.Scheda(null), schedaLettura = new OpzioniUI.Scheda("Chi la legge"), schedaAggiungi = new OpzioniUI.Scheda("Se l'aggiungi"),
            schedaTogli = new OpzioniUI.Scheda("Se la togli"), schedaWallet = new OpzioniUI.Scheda("I tuoi wallet");
    private final JPasswordField campo = new JPasswordField();
    private final JTextField indirizzo = new JTextField();
    private final JButton salva = SezioniUI.Bottone("Salva e prova", "Conferma", null);

    private transient List<Rete> reti = List.of();
    private transient List<Chiave> chiavi = List.of();
    private Carta carta = Carta.TUE;
    private String reteScelta = "", chiaveScelta = Servizio.ETHERSCAN.name();
    private boolean riempimento, scrivoIndirizzo, primaVolta = true;
    /** Che cosa dire della chiave appena provata, vuoto se non c'è niente da dire. */
    private transient Esito ultima;
    /** Di quale chiave parla {@link #ultima}: mentre si prova l'utente può sceglierne un'altra. */
    private transient Servizio ultimaDi;
    private transient SwingWorker<Map<Servizio, Esito>, Void> lavoro;
    private transient Runnable indietro = () -> { };

    GUI_Reti_Pannello(Runnable verificaServizi) {
        this(verificaServizi, VerificaChiaviReti::Prova);
    }

    GUI_Reti_Pannello(Runnable verificaServizi, BiFunction<Servizio, String, Esito> prova) {
        this.verificaServizi = verificaServizi;
        this.prova = prova;
        PreparaTabelle();
        CampiSegreti.AggiungiOcchio(campo);
        campo.setPreferredSize(new Dimension(100, 32));
        campo.getAccessibleContext().setAccessibleName("Chiave");
        indirizzo.setPreferredSize(new Dimension(100, 32));
        indirizzo.getAccessibleContext().setAccessibleName("Indirizzo del tuo Blockscout");
        indirizzo.putClientProperty("JTextField.placeholderText", "https://blockscout.example.org/api");
        salva.addActionListener(e -> SalvaEProva());
        campo.addActionListener(e -> {
            if (salva.isEnabled()) SalvaEProva();
        });
        ImportUI.AlCambiare(campo, this::AccendiSalva);
        rimetti.addActionListener(e -> {
            Runnable r = indietro;
            striscia.setVisible(false);
            ultima = null;
            r.run();
            Rileggi();
        });
        setLayout(new BorderLayout(0, 10));
        setBorder(BorderFactory.createEmptyBorder(14, 18, 12, 18));
        JPanel alto = new JPanel(new Pila(10));
        alto.setOpaque(false);
        for (JComponent x : new JComponent[] {TestataPagina("Reti e chiavi", "Da dove il programma legge i movimenti dei tuoi wallet, e le chiavi che alcuni servizi chiedono.", provaTutte,
                DiTesta("Verifica i servizi", "Cerca", "Controlla che prezzi, reti ed exchange rispondano", this.verificaServizi),
                DiTesta("Guida", "Libro", "Apre il manuale di questa pagina", () -> DocumentiAiuto.Apri(DocumentiAiuto.RETI_E_CHIAVI, carta == Carta.CHIAVI ? "chiavi" : "reti"))), striscia, carte}) alto.add(x);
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
        centro.setOpaque(false);
        JPanel sx = Bordo(0, 6);
        sx.add(scorriReti, BorderLayout.CENTER);
        sx.add(vuoto, BorderLayout.SOUTH);
        centro.add(sx, "RETI");
        centro.add(scorriChiavi, "CHIAVI");
        destra.setOpaque(false);
        colonnaDestra = ColonnaDestra(this, destra);
        JPanel pieno = Bordo(14, 0);
        pieno.add(centro, BorderLayout.CENTER);
        pieno.add(colonnaDestra, BorderLayout.EAST);
        return pieno;
    }

    private void PreparaTabelle() {
        for (JTable t : new JTable[] {tabellaReti, tabellaChiavi}) t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        Prepara(tabellaReti, "Reti_Reti", ordineReti, scorriReti, new int[] {R_ID}, null, "I tuoi indirizzi su questa rete", null, "Il servizio che dà i movimenti",
                "Se il servizio vuole una chiave, e se va", "Automatica: la cambia il programma quando aggiungi o togli una chiave", null);
        Prepara(tabellaChiavi, "Reti_Chiavi", ordineChiavi, scorriChiavi, new int[] {K_ID}, (String) null, null, null, null, "L'ultima volta che il servizio ha risposto", null);
        ColonnaDi(tabellaReti, R_CHIAVE).setCellRenderer(new ColonnaPastiglie() {
            @Override
            StatoAnno Stato(JTable t, int r) {
                Rete x = PerId(String.valueOf(t.getModel().getValueAt(r, R_ID)));
                //di una rete che non si usa una chiave che manca non è un problema
                return x == null ? new StatoAnno("", Colore.GRIGIO, "") : new StatoAnno(x.stato().nome, x.stato().Ferma() && !x.Tua() ? Colore.GRIGIO : x.stato().colore, "");
            }
        });
        ColonnaDi(tabellaChiavi, K_STATO).setCellRenderer(new ColonnaPastiglie() {
            @Override
            StatoAnno Stato(JTable t, int r) {
                Chiave c = DiServizio(String.valueOf(t.getModel().getValueAt(r, K_ID)));
                return c == null ? new StatoAnno("", Colore.GRIGIO, "") : new StatoAnno(c.Nome(), c.Colore(), "");
            }
        });
        tabellaReti.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || riempimento || tabellaReti.getSelectedRow() < 0) return;
            reteScelta = PulizieUI.Scelte(tabellaReti, R_ID).iterator().next();
            scrivoIndirizzo = false;
            Destra();
        });
        tabellaChiavi.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || riempimento || tabellaChiavi.getSelectedRow() < 0) return;
            chiaveScelta = PulizieUI.Scelte(tabellaChiavi, K_ID).iterator().next();
            if (lavoro == null) ultima = null;
            CampoComeSalvato();
            Destra();
        });
    }

    private void Larghezze() {
        Colonna(tabellaReti, R_NOME, "Rete", 130, 220, null);
        Colonna(tabellaReti, R_WALLET, "Wallet", 56, 70, null);
        Colonna(tabellaReti, R_MOVIMENTI, "Movimenti", 78, 90, null);
        Colonna(tabellaReti, R_SERVIZIO, "Letta da", 110, 170, null);
        Colonna(tabellaReti, R_CHIAVE, "Chiave", 110, 130, null);
        Colonna(tabellaReti, R_SCELTA, "Scelta", 80, 100, null);
        Colonna(tabellaChiavi, K_NOME, "Servizio", 106, 140, null);
        Colonna(tabellaChiavi, K_SERVE, "A che cosa serve", 180, 360, null);
        Colonna(tabellaChiavi, K_COSTO, "Costo", 84, 100, null);
        Colonna(tabellaChiavi, K_STATO, "Stato", 96, 110, null);
        Colonna(tabellaChiavi, K_QUANDO, "Provata", 110, 150, null);
        if (getWidth() > 0 && getWidth() < 1000) Nascondi(tabellaChiavi, K_COSTO);
        AdattaScorrimento(tabellaReti, scorriReti, INTESTAZIONE);
        AdattaScorrimento(tabellaChiavi, scorriChiavi, INTESTAZIONE);
    }

    // ------------------------------------------------------------------------------------------------ riempimento

    /** Rilegge tutto. Da chiamare quando la pagina si apre. */
    void Aggiorna() {
        striscia.setVisible(false);
        ultima = null;
        scrivoIndirizzo = false;
        Rileggi();
        CampoComeSalvato();
    }

    private void Rileggi() {
        reti = Principale_RetiVista.Leggi();
        chiavi = Principale_RetiVista.Chiavi();
        //chi non ha wallet DeFi trova tutte le reti al posto di un elenco vuoto
        if (primaVolta && reti.stream().noneMatch(Rete::Tua)) carta = Carta.TUTTE;
        primaVolta = false;
        Riquadri();
        Riempi();
    }

    private Rete PerId(String id) {
        return reti.stream().filter(r -> r.id().equals(id)).findFirst().orElse(null);
    }

    private Chiave DiServizio(String nome) {
        return chiavi.stream().filter(c -> c.servizio().name().equals(nome)).findFirst().orElse(null);
    }

    private void Riquadri() {
        Map<String, String[]> m = new LinkedHashMap<>();
        long tue = reti.stream().filter(Rete::Tua).count(), ferme = reti.stream().filter(Rete::Ferma).count();
        int wallet = reti.stream().mapToInt(r -> r.wallet().size()).sum();
        m.put(Carta.TUE.name(), new String[] {"Le tue reti", String.valueOf(tue), Principale_RetiVista.Wallet(wallet)});
        m.put(Carta.FERME.name(), new String[] {"Da sistemare", String.valueOf(ferme), ferme == 0 ? "si leggono tutte" : "la chiave manca o non va"});
        m.put(Carta.TUTTE.name(), new String[] {"Tutte le reti", String.valueOf(reti.size()), "quelle che il programma sa leggere"});
        m.put(Carta.CHIAVI.name(), new String[] {"Chiavi", chiavi.stream().filter(Chiave::presente).count() + " di " + chiavi.size(), Principale_RetiVista.Riassunto(chiavi)});
        carte.Riempi(new ArrayList<>(m.keySet()), k -> new CartaAnno(m.get(k)[0], m.get(k)[1], Testuale(MascheraUI.EtichettaPiccola(m.get(k)[2]))), k -> Vai(Carta.valueOf(k)));
        carte.Accendi(carta.name());
        Icone.AdattaIconeAlTema(this);
    }

    void Vai(Carta c) {
        carta = c;
        if (lavoro == null) ultima = null;
        carte.Accendi(c.name());
        Riempi();
        CampoComeSalvato();
    }

    private void Riempi() {
        riempimento = true;
        try {
            List<Object[]> r = new ArrayList<>(), k = new ArrayList<>();
            for (Rete x : reti) {
                if (carta == Carta.TUE && !x.Tua() || carta == Carta.FERME && !x.Ferma()) continue;
                r.add(new Object[] {x.nome(), x.wallet().size(), x.movimenti(), x.Servizio(), x.stato().nome, x.scelta() ? "Tua" : "Automatica", x.id()});
            }
            for (Chiave c : chiavi) {
                k.add(new Object[] {c.servizio().nome, c.servizio().serve, c.servizio().pagamento ? "A pagamento" : "Gratuita", c.Nome(), !c.presente() ? "" : c.quando().isEmpty() ? "mai"
                        : FunzioniDate.DataItaliana(c.quando()), c.servizio().name()});
            }
            Metti(tabellaReti, r);
            Metti(tabellaChiavi, k);
            Riseleziona(tabellaReti, R_ID, List.of(reteScelta), true);
            Riseleziona(tabellaChiavi, K_ID, List.of(chiaveScelta), true);
            reteScelta = tabellaReti.getSelectedRow() < 0 ? "" : PulizieUI.Scelte(tabellaReti, R_ID).iterator().next();
        } finally {
            riempimento = false;
        }
        vuoto.setText(carta == Carta.FERME && tabellaReti.getRowCount() == 0 ? "Tutte le reti dei tuoi wallet si leggono." : carta == Carta.TUE && tabellaReti.getRowCount() == 0
                ? "Non hai ancora wallet su una blockchain: si aggiungono da Gestione portafogli." : " ");
        carteCentro.show(centro, carta == Carta.CHIAVI ? "CHIAVI" : "RETI");
        Larghezze();
        Destra();
    }

    // ------------------------------------------------------------------------------------------------ a destra

    private void Destra() {
        List<OpzioniUI.Scheda> tutte = List.of(schedaScelta, schedaLettura, schedaWallet, schedaAggiungi, schedaTogli);
        if (carta == Carta.CHIAVI) DestraChiave();
        else DestraRete();
        destra.removeAll();
        for (OpzioniUI.Scheda s : tutte) if (s.scheda.isVisible()) destra.add(s.scheda);
        Icone.AdattaIconeAlTema(destra);
        destra.revalidate();
        destra.repaint();
        colonnaDestra.revalidate();
    }

    private void DestraRete() {
        schedaAggiungi.Mostra(0, List.of());
        schedaTogli.Mostra(0, List.of());
        Rete r = PerId(reteScelta);
        if (r == null) {
            schedaScelta.Mostra(8, List.of(OpzioniUI.Titolone("Nessuna rete scelta", 4f), OpzioniUI.Spento("Le reti che il programma sa leggere sono nel riquadro Tutte le reti.")));
            schedaLettura.Mostra(0, List.of());
            schedaWallet.Mostra(0, List.of());
            return;
        }
        List<JComponent> l = new ArrayList<>();
        l.add(SezioniUI.Fila(FlowLayout.LEFT, 0, SezioniUI.Pillola(!r.Tua() ? "Non la usi" : r.Ferma() ? "Da sistemare" : "Funziona", !r.Tua() ? Colore.GRIGIO : r.Ferma() ? Colore.ROSSO : Colore.VERDE)));
        l.add(OpzioniUI.Titolone(r.nome(), 6f));
        l.add(Griglia(Dato("Letta da", r.Servizio()), Dato("Movimenti", Principale_SituazioneImport.Numero(r.movimenti()))));
        l.add(GUI_Dashboard.TestoACapo(Principale_RetiVista.Perche(r)));
        if (r.chiave() != null && r.stato() != StatoChiave.VALIDA) {
            boolean manca = r.stato() == StatoChiave.MANCA, mai = r.stato() == StatoChiave.NON_PROVATA;
            l.add(OpzioniUI.Pulsante((manca ? "Aggiungi la chiave " : mai ? "Prova la chiave " : "Cambia la chiave ") + r.chiave().nome, "Chiave", r.Ferma(), () -> VaiAllaChiave(r.chiave())));
        }
        schedaScelta.Mostra(9, l);
        schedaLettura.Mostra(10, Scelte(r));
        List<JComponent> w = new ArrayList<>();
        for (String x : r.wallet()) {
            JLabel n = Testuale(new JLabel(" "));
            n.setText(new Principale_GruppiVista.Wallet(x + " (" + r.id() + ")", 0, "", "").Corto());
            n.setToolTipText(SchedaUI.Suggerimento(x));
            if (w.size() < 8) w.add(n);
        }
        if (r.wallet().size() > 8) w.add(OpzioniUI.Spento("E altri " + (r.wallet().size() - 8) + "."));
        schedaWallet.Mostra(5, w);
    }

    private List<JComponent> Scelte(Rete r) {
        List<Scelta> tutte = Principale_RetiVista.Scelte(r);
        if (tutte.size() < 2) return List.of(OpzioniUI.Spento("Questa rete ha un servizio solo."));
        List<JComponent> l = new ArrayList<>();
        ButtonGroup g = new ButtonGroup();
        for (Scelta s : tutte) {
            boolean accesa = scrivoIndirizzo ? s.indirizzo() : s.accesa();
            JRadioButton b = new JRadioButton("", accesa);
            g.add(b);
            JComponent dentro = null;
            if (s.indirizzo() && accesa) {
                if (!indirizzo.isFocusOwner()) indirizzo.setText(r.indirizzo());
                JButton usa = OpzioniUI.Pulsante("Usa questo indirizzo", "Conferma", false, () -> UsaIndirizzo(r));
                dentro = MascheraUI.Colonna(5, indirizzo, usa);
            }
            b.addActionListener(e -> {
                if (s.indirizzo()) {
                    if (s.accesa()) return;
                    scrivoIndirizzo = true;
                    indirizzo.setText(r.indirizzo());
                    Destra();
                    indirizzo.requestFocusInWindow();
                } else if (!s.accesa() || scrivoIndirizzo) {
                    Scegli(r, s.provider(), "");
                }
            });
            l.add(Scelta(b, s.nome(), s.spiega(), dentro));
        }
        return l;
    }

    private void UsaIndirizzo(Rete r) {
        String no = Principale_RetiVista.IndirizzoNonVa(indirizzo.getText());
        if (!no.isEmpty()) {
            Messaggi.WarningMessage("Un tuo Blockscout", "L'indirizzo non va", no, javax.swing.SwingUtilities.getWindowAncestor(this));
            return;
        }
        Scegli(r, "BLOCKSCOUT", indirizzo.getText().trim());
    }

    private void Scegli(Rete r, String provider, String url) {
        scrivoIndirizzo = false;
        if (java.util.Objects.equals(provider, r.scelta() ? r.provider() : null) && url.equals(r.indirizzo())) {
            Destra();
            return;
        }
        Importazioni.DeFi_ScegliProvider(r.id(), provider, url);
        Rileggi();
        Rete n = PerId(r.id());
        indietro = () -> Importazioni.DeFi_ScegliProvider(r.id(), r.scelta() ? r.provider() : null, r.indirizzo());
        striscia.Mostra(n.nome() + " si legge " + (n.provider().equals(Principale_RetiVista.NODI) ? "dai nodi pubblici" : "da " + n.Servizio()),
                "Vale dalla prossima importazione. I movimenti già importati non cambiano.");
    }

    private void VaiAllaChiave(Servizio s) {
        chiaveScelta = s.name();
        Vai(Carta.CHIAVI);
        campo.requestFocusInWindow();
    }

    // ------------------------------------------------------------------------------------------------ una chiave

    private Servizio Servizio() {
        return VerificaChiaviReti.Servizio.valueOf(chiaveScelta);
    }

    private String Scritta() {
        return new String(campo.getPassword()).trim();
    }

    private void CampoComeSalvato() {
        campo.setText(Servizio().Chiave());
        AccendiSalva();
    }

    private void AccendiSalva() {
        String c = Scritta();
        boolean uguale = c.equals(Servizio().Chiave());
        salva.setText(uguale && !c.isEmpty() ? "Prova la chiave" : "Salva e prova");
        salva.setEnabled(!c.isEmpty() && lavoro == null);
    }

    private void DestraChiave() {
        schedaLettura.Mostra(0, List.of());
        schedaWallet.Mostra(0, List.of());
        Chiave c = DiServizio(chiaveScelta);
        if (c == null) return;
        Servizio s = c.servizio();
        List<JComponent> l = new ArrayList<>();
        l.add(SezioniUI.Fila(FlowLayout.LEFT, 0, SezioniUI.Pillola(c.Nome(), c.Colore())));
        l.add(OpzioniUI.Titolone(s.nome, 6f));
        l.add(OpzioniUI.Spento(s.serve + "." + (s.pagamento ? "\nVuole un abbonamento a pagamento: senza, le richieste falliscono." : "")));
        String detto = lavoro != null ? "Sto provando la chiave" : ultima != null && ultimaDi == s ? ultima.messaggio() : c.presente() && c.stato() == Stato.RIFIUTATA ? s.nome + " ha rifiutato la chiave.\nCopiala di nuovo dal sito." : "";
        if (!detto.isEmpty()) {
            JComponent a = GUI_Dashboard.TestoACapo(detto);
            Color k = lavoro != null ? null : ultima != null && ultima.stato() == Stato.NON_PROVATA ? Principale_GiacenzeaData_Maschera.Arancio() : Principale_GiacenzeaData_Maschera.Rosso();
            if (k != null) a.setForeground(k);
            l.add(a);
        }
        l.add(MascheraUI.Campo("Chiave", campo));
        Primario(salva, salva.getText(), "Conferma", null);
        AccendiSalva();
        l.add(salva);
        JButton sito = OpzioniUI.Pulsante("Ottieni la chiave", "ApriLink", false, () -> Funzioni.ApriWeb(s.sito));
        l.add(c.presente() ? Affianco(sito, OpzioniUI.Pulsante("Togli", "Cestino", false, this::Togli)) : sito);
        l.add(OpzioniUI.Spento("Si apre il sito di " + s.nome + ". Per averla serve un account.\nSe manca la rete la chiave si salva lo stesso."));
        schedaScelta.Mostra(9, l);
        List<JComponent> f = new ArrayList<>();
        for (Fatto x : Principale_RetiVista.CheCosaCambia(s, reti)) f.add(EffettoSpostamento.Fatto(x.titolo(), x.testo()));
        schedaAggiungi.Mostra(9, c.presente() ? List.of() : f);
        schedaTogli.Mostra(9, c.presente() ? f : List.of());
    }

    private void SalvaEProva() {
        Servizio s = Servizio();
        String nuova = Scritta(), prima = s.Chiave();
        if (nuova.isEmpty() || lavoro != null) return;
        Lavora(Map.of(s, nuova), fatte -> {
            Esito e = fatte.get(s);
            boolean cambia = !nuova.equals(prima);
            ultima = e.stato() == Stato.VALIDA ? null : e;
            ultimaDi = s;
            if (e.stato() == Stato.RIFIUTATA && cambia) {
                //quella di prima resta al suo posto, e quella scritta resta nel campo per correggerla
                ultima = new Esito(e.stato(), e.messaggio() + "\n" + (prima.isEmpty() ? "Non è stata salvata." : "Resta quella di prima."));
                Destra();
                return;
            }
            if (cambia) DatabaseH2.Opzioni_Scrivi(s.opzione, nuova);
            VerificaChiaviReti.Ricorda(s, nuova, e);
            Rileggi();
            if (cambia) {
                indietro = () -> {
                    DatabaseH2.Opzioni_Scrivi(s.opzione, prima);
                    CampoComeSalvato();
                };
                striscia.Mostra("Chiave " + s.nome + (e.stato() == Stato.VALIDA ? " salvata, e va" : " salvata, ma non provata"), "Vale dalla prossima importazione.");
            } else if (e.stato() == Stato.VALIDA) {
                indietro = () -> { };
                striscia.setVisible(false);
            }
        });
    }

    private void Togli() {
        Servizio s = Servizio();
        String prima = s.Chiave();
        DatabaseH2.Opzioni_Scrivi(s.opzione, "");
        ultima = null;
        Rileggi();
        CampoComeSalvato();
        indietro = () -> {
            DatabaseH2.Opzioni_Scrivi(s.opzione, prima);
            CampoComeSalvato();
        };
        striscia.Mostra("Chiave " + s.nome + " tolta", "Vale dalla prossima importazione. I movimenti già importati non cambiano.");
    }

    private void ProvaTutte() {
        Map<Servizio, String> m = new LinkedHashMap<>();
        for (Servizio s : VerificaChiaviReti.ConChiave()) m.put(s, s.Chiave());
        if (carta != Carta.CHIAVI) Vai(Carta.CHIAVI);
        if (m.isEmpty() || lavoro != null) return;
        Lavora(m, fatte -> {
            fatte.forEach((s, e) -> VerificaChiaviReti.Ricorda(s, m.get(s), e));
            Esito mio = fatte.get(Servizio());
            ultima = mio == null || mio.stato() == Stato.VALIDA ? null : mio;
            ultimaDi = Servizio();
            Rileggi();
        });
    }

    /** Prova fuori dall'EDT: un servizio lento può farsi aspettare parecchi secondi. */
    private void Lavora(Map<Servizio, String> quali, java.util.function.Consumer<Map<Servizio, Esito>> poi) {
        lavoro = new SwingWorker<>() {
            @Override
            protected Map<Servizio, Esito> doInBackground() {
                Map<Servizio, Esito> m = new LinkedHashMap<>();
                quali.forEach((s, k) -> m.put(s, prova.apply(s, k)));
                return m;
            }

            @Override
            protected void done() {
                lavoro = null;
                provaTutte.setEnabled(true);
                campo.setEnabled(true);
                try {
                    poi.accept(get());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (java.util.concurrent.ExecutionException e) {
                    //mai l'eccezione com'è: l'indirizzo della richiesta contiene la chiave
                    LoggerGC.logInfo("Prova delle chiavi non riuscita: " + e.getCause().getClass().getSimpleName());
                    ultima = new Esito(Stato.NON_PROVATA, "La prova non è riuscita: riprova fra poco.");
                    ultimaDi = Servizio();
                }
                AccendiSalva();
                Destra();
            }
        };
        provaTutte.setEnabled(false);
        campo.setEnabled(false);
        Destra();
        lavoro.execute();
    }

    // ------------------------------------------------------------------------------------------------ Vai a, prove

    @Override
    public List<Principale_Menu.Opzione> Opzioni(Principale_Menu.Voce pagina) {
        List<Principale_Menu.Opzione> l = new ArrayList<>();
        for (Servizio s : VerificaChiaviReti.Servizio.values()) {
            l.add(new Principale_Menu.Opzione(pagina, "Chiave " + s.nome, "apikey api key " + s.serve, (Runnable) () -> VaiAllaChiave(s)));
        }
        for (String id : Principale.Mappa_ChainExplorer.keySet()) {
            l.add(new Principale_Menu.Opzione(pagina, "Chi legge " + Principale_RetiVista.NomeRete(id), "provider blockchain rete " + id, (Runnable) () -> {
                reteScelta = id;
                Rete r = PerId(id);
                Vai(r != null && r.Tua() ? Carta.TUE : Carta.TUTTE);
            }));
        }
        return l;
    }

    /** Per i test e le prove: i riquadri in alto, da sinistra. */
    List<JToggleButton> Riquadri_() {
        return carte.Carte();
    }

    /** Per i test e le prove: le reti e le chiavi. */
    List<JTable> Tabelle_() {
        return List.of(tabellaReti, tabellaChiavi);
    }

    /** Per le prove: come si prova una chiave, senza uscire in rete. */
    void Prova_(BiFunction<Servizio, String, Esito> come) {
        prova = come;
    }

    JPasswordField Campo_() {
        return campo;
    }

    JButton Salva_() {
        return salva;
    }

    Striscia Striscia_() {
        return striscia;
    }

    JPanel Destra_() {
        return destra;
    }
}
