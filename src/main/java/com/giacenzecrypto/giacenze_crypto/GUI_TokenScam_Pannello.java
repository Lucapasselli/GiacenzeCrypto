package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.PulizieUI.*;
import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import com.giacenzecrypto.giacenze_crypto.Principale_PulizieVista.Effetto;
import com.giacenzecrypto.giacenze_crypto.Principale_RT_Vista.StatoAnno;
import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Fatto;
import com.giacenzecrypto.giacenze_crypto.Principale_TokenScamVista.Elenco;
import com.giacenzecrypto.giacenze_crypto.Principale_TokenScamVista.Gamba;
import com.giacenzecrypto.giacenze_crypto.Principale_TokenScamVista.Token;
import com.giacenzecrypto.giacenze_crypto.SezioniUI.Colore;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.HierarchyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

/**
 * La pagina <i>Token scam</i> di Analisi, scritta a mano (27/12/2026): i token segnati e quelli che forse lo sono, con il motivo e con quello che cambia prima di togliere il segno o i movimenti.
 * Quattro riquadri in alto fanno da filtro. Testi e regole sono in {@link Principale_TokenScamVista}, il segno in {@link Principale_TokenScam}.
 *
 * <p>Regole da non rompere:</p>
 * <ul>
 * <li>Il segno vale subito e si rimette dalla striscia. I movimenti si tolgono solo in memoria, fino al Salva.</li>
 * <li>Uno scambio con una moneta vera non si elimina mai senza la sua casella: tornerebbe in giacenza la moneta spesa (B54).</li>
 * <li>I nomi dei token vengono dalla blockchain: sempre testo semplice ({@link SchedaUI#Testuale}), mai HTML e mai un collegamento.</li>
 * </ul>
 */
final class GUI_TokenScam_Pannello extends JPanel {

    private static final long serialVersionUID = 1L;

    /**
     * @param segnalati  il motivo di quelli segnalati, per chiave del token
     * @param conosciuti di quanti token c'è una risposta, segnalati o no
     */
    record Risposta(Map<String, String> segnalati, int conosciuti) {
    }

    /** Quello che la pagina chiede alla finestra principale. */
    interface Azioni {
        /** I nomi o i movimenti sono cambiati: si rifanno i calcoli e le tabelle. */
        void MovimentiCambiati();

        void Salva();

        void Annulla();

        void Apri(Principale_Menu.Voce pagina);

        /** Chiede a GoPlusLabs se questi token sono segnalati, con la finestra di attesa. */
        Risposta Controlla(List<Token> token);
    }

    enum Carta { SEGNATI, RICEVUTI, GUARDARE, FORSE }

    private static final int T_NOME = 0, T_RETE = 1, T_DOVE = 2, T_MOVIMENTI = 3, T_ULTIMO = 4, T_VEDE = 5, T_CHIAVE = 6;
    static final int M_ID = 7;

    private final transient Azioni azioni;
    private final JButton annulla = SezioniUI.Bottone("Annulla", "Annulla", "Toglie tutte le modifiche non salvate ai movimenti"), salva = SezioniUI.Bottone("Salva", "Salva", "Rende definitivo quello che hai tolto"),
            rimetti = SezioniUI.Bottone("Rimetti com'era", "Ripristina", null);
    private final transient Striscia striscia = new Striscia(Colore.BLU, rimetti, annulla, salva);
    private final CarteAnni carte = new CarteAnni(this, 170);
    private final JPanel reti = Bordo(0, 0), destra = new JPanel(new Pila(10));
    private final JTextField cerca = new JTextField(20);
    private final JLabel titoloMovimenti = Testuale(Grande(" ", 1f)), quanti = MascheraUI.EtichettaPiccola(" ");
    private final JButton tutti = SezioniUI.Leggero("Scegli tutti", "Scegli", null, this::ScegliTutti);
    private JScrollPane colonnaDestra;

    private final DefaultTableModel modello = Modello(new Class<?>[] {Object.class, Object.class, Object.class, Integer.class, Object.class, Object.class, Object.class},
            "Token", "Rete", "Dove", "Movimenti", "Ultimo", "Che cosa si vede", "Chiave");
    private final DefaultTableModel modelloMovimenti = Modello(new Class<?>[] {Object.class, Object.class, Object.class, Object.class, Object.class, Object.class, Object.class, Object.class},
            "Data", "Wallet", "Che cosa", "Quantità", "In cambio di", "Valore", "Ne hai", "ID");
    private final JTable tabella = new JTable(modello), tabellaMovimenti = new JTable(modelloMovimenti);
    //Un sorter solo per tutta la vita di ogni tabella
    private final transient TableRowSorter<DefaultTableModel> ordine = new TableRowSorter<>(modello), ordineMovimenti = new TableRowSorter<>(modelloMovimenti);
    private final JScrollPane scorri = new JScrollPane(tabella), scorriMovimenti = new JScrollPane(tabellaMovimenti);
    private final JPanel dentroScelto = Bordo(0, 0), dentroEffetto = Bordo(0, 0), dentroVede = Bordo(0, 0), dentroRete = Bordo(0, 0);
    private final JPanel schedaScelto = Riquadro(dentroScelto, 12), schedaVede = MascheraUI.Scheda("Che cosa si vede", dentroVede, null),
            schedaEffetto = MascheraUI.Scheda("Che cosa cambia", dentroEffetto, null), schedaRete = MascheraUI.Scheda("Controlla in rete", dentroRete, null);
    private final JCheckBox ancheScambi = Casella("Elimina anche gli scambi", false), ancheCommissioni = Casella("", false);

    private transient Elenco elenco = new Elenco(List.of(), List.of());
    private transient Map<String, Token> perChiave = Map.of();
    private transient List<String> presentati = List.of();
    private Carta carta = Carta.SEGNATI;
    private String rete;
    private transient List<String> retiMostrate;
    private transient Set<String> scelti = Set.of();
    private boolean riempimento, eliminato, primaVolta = true;
    /** Che cosa fa «Rimetti com'era» nella striscia. */
    private transient Runnable indietro = () -> { };

    /** Le prove già fatte, buone finché un ricalcolo non cambia i movimenti. */
    private final transient Map<String, Effetto> prove = new HashMap<>();
    private long passata = -1;
    /** Muovendosi con le frecce non si prova ogni riga. Con la pagina nascosta non si prova niente: la prova tocca per un attimo i movimenti veri. */
    private final Timer aspetta = new Timer(180, e -> {
        if (isShowing()) MostraEffetto(false);
    });

    GUI_TokenScam_Pannello(Azioni azioni) {
        this.azioni = azioni;
        aspetta.setRepeats(false);
        PreparaTabelle();
        setLayout(new BorderLayout(0, 10));
        setBorder(BorderFactory.createEmptyBorder(14, 18, 12, 18));
        annulla.addActionListener(e -> {
            azioni.Annulla();
            ChiudiStriscia();
            Rileggi();
        });
        salva.addActionListener(e -> {
            azioni.Salva();
            ChiudiStriscia();
            Rileggi();
        });
        rimetti.addActionListener(e -> {
            Runnable r = indietro;
            ChiudiStriscia();
            r.run();
            Cambiato();
        });
        ancheScambi.addActionListener(e -> Destra());
        ImportUI.AlCambiare(cerca, this::Filtra);
        JPanel alto = new JPanel(new Pila(10));
        alto.setOpaque(false);
        for (JComponent x : new JComponent[] {Testata(), striscia, carte}) alto.add(x);
        add(alto, BorderLayout.NORTH);
        add(Centro(), BorderLayout.CENTER);
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                Larghezze();
                AltezzaElenco();
            }
        });
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) Aggiorna();
        });
        Icone.AdattaIconeAlTema(this);
    }

    // ------------------------------------------------------------------------------------------------ costruzione

    private JPanel Testata() {
        JLabel piccola = Testuale(MascheraUI.EtichettaPiccola("I token segnati come SCAM. Il programma non ne cerca il prezzo e non li conta fra i movimenti da classificare."));
        piccola.setMinimumSize(new Dimension(150, piccola.getPreferredSize().height));
        JPanel titoli = Bordo(0, 2);
        titoli.add(Grande("Token scam", 6f), BorderLayout.NORTH);
        titoli.add(piccola, BorderLayout.CENTER);
        JButton depositi = SezioniUI.Bottone("Vai a Depositi e prelievi", "FrecceContrapposte", null), guida = SezioniUI.Bottone("Guida", "Libro", null);
        depositi.addActionListener(e -> azioni.Apri(Principale_Menu.Voce.DEPOSITI_PRELIEVI));
        guida.addActionListener(e -> DocumentiAiuto.Apri(DocumentiAiuto.TOKEN_SCAM, carta == Carta.FORSE ? "forse-scam" : "token-segnati"));
        JPanel t = Bordo(12, 0);
        t.add(titoli, BorderLayout.CENTER);
        t.add(Fila(8, Piatto(depositi, "Vai a Depositi e prelievi", "Apre la classificazione dei depositi e dei prelievi"), Piatto(guida, "Guida", "Apre il manuale di questa pagina")), BorderLayout.EAST);
        return t;
    }

    private JPanel Centro() {
        cerca.putClientProperty("JTextField.placeholderText", "Cerca un token, un indirizzo o un wallet");
        cerca.putClientProperty("JTextField.showClearButton", true);
        cerca.setPreferredSize(new Dimension(270, 30));
        cerca.getAccessibleContext().setAccessibleName("Cerca un token, un indirizzo o un wallet");
        JPanel su = Bordo(0, 8), sotto = Bordo(0, 6), sinistra = Bordo(0, 12);
        su.add(new DueEstremi(reti, SezioniUI.Fila(FlowLayout.RIGHT, 0, cerca)), BorderLayout.NORTH);
        su.add(scorri, BorderLayout.CENTER);
        su.add(new DueEstremi(SezioniUI.Fila(FlowLayout.LEFT, 0, quanti), tutti), BorderLayout.SOUTH);
        sotto.add(titoloMovimenti, BorderLayout.NORTH);
        sotto.add(scorriMovimenti, BorderLayout.CENTER);
        sinistra.add(su, BorderLayout.NORTH);
        sinistra.add(sotto, BorderLayout.CENTER);
        destra.setOpaque(false);
        colonnaDestra = ColonnaDestra(this, destra);
        JPanel pieno = Bordo(14, 0);
        pieno.add(sinistra, BorderLayout.CENTER);
        pieno.add(colonnaDestra, BorderLayout.EAST);
        return pieno;
    }

    private void PreparaTabelle() {
        tabella.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        tabellaMovimenti.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        Prepara(tabella, "TokenScam_Token", ordine, scorri, new int[] {T_CHIAVE}, null, null, "I wallet in cui è arrivato", "Quanti movimenti ha in tutto", null,
                "Quello che si ricava dal nome e dai movimenti", null);
        ColonnaDi(tabella, T_NOME).setCellRenderer(new Cella(Colonne.TESTO) {
            @Override
            String Suggerimento(JTable t, Object valore, int r, String testo) {
                Token k = perChiave.get(String.valueOf(t.getModel().getValueAt(r, T_CHIAVE)));
                return k == null || !k.ConIndirizzo() ? testo : testo + ", " + k.indirizzo();
            }
        });
        ColonnaDi(tabella, T_VEDE).setCellRenderer(new ColonnaPastiglie() {
            @Override
            StatoAnno Stato(JTable t, int r) {
                Token k = perChiave.get(String.valueOf(t.getModel().getValueAt(r, T_CHIAVE)));
                return k == null ? new StatoAnno("", Colore.GRIGIO, "") : new StatoAnno(k.Stato(), k.vede().colore, "");
            }
        });
        Prepara(tabellaMovimenti, "TokenScam_Movimenti", ordineMovimenti, scorriMovimenti, new int[] {M_ID}, null, null, null, null, "L'altra moneta di uno scambio", null, "Quante ne restano dopo il movimento", null);
        for (int c : new int[] {3, 4, 6}) ColonnaDi(tabellaMovimenti, c).setCellRenderer(new Cella(Colonne.QUANTITA));
        ColonnaDi(tabellaMovimenti, 5).setCellRenderer(new Cella(Colonne.EURO));
        for (int c : new int[] {3, 5, 6}) ordineMovimenti.setComparator(c, java.util.Comparator.comparing(x -> new BigDecimal(String.valueOf(x))));
        tabella.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || riempimento) return;
            scelti = Scelte(tabella, T_CHIAVE);
            RiempiMovimenti();
            Destra();
        });
        MouseAdapter menu = new MouseAdapter() {
            @Override
            public void mouseReleased(MouseEvent e) {
                Principale.ApriMenuMovimenti(tabellaMovimenti, e, M_ID, Funzioni.ProfiloMenuMovimenti.COMPLETO, GUI_TokenScam_Pannello.this::Aggiorna);
            }
        };
        tabellaMovimenti.addMouseListener(menu);
    }

    private void Larghezze() {
        boolean stretta = getWidth() > 0 && getWidth() < 1090;
        Colonna(tabella, T_NOME, "Token", 130, 250, null);
        Colonna(tabella, T_RETE, "Rete", 50, 70, null);
        Colonna(tabella, T_DOVE, "Dove", 110, 170, null);
        Colonna(tabella, T_MOVIMENTI, "Movimenti", 78, 90, null);
        Colonna(tabella, T_ULTIMO, "Ultimo", 84, 100, null);
        Colonna(tabella, T_VEDE, "Che cosa si vede", 126, 150, null);
        if (stretta) Nascondi(tabella, T_RETE);
        String[] titoli = {"Data", "Wallet", "Che cosa", "Quantità", "In cambio di", "Valore", "Ne hai"};
        int[] minime = {118, 100, 74, 80, 96, 74, 80}, larghe = {130, 150, 90, 110, 130, 90, 120};
        for (int i = 0; i < titoli.length; i++) Colonna(tabellaMovimenti, i, titoli[i], minime[i], larghe[i], null);
        if (getWidth() > 0 && getWidth() < 1000) Nascondi(tabellaMovimenti, 1);
        AdattaScorrimento(tabella, scorri, INTESTAZIONE);
        AdattaScorrimento(tabellaMovimenti, scorriMovimenti, INTESTAZIONE);
    }

    /** L'elenco si prende lo spazio che gli serve, lasciandone un po' ai movimenti. */
    private void AltezzaElenco() {
        int alto = getHeight() < 1 ? 700 : getHeight(), righe = Math.max(4, Math.min(tabella.getRowCount(), Math.max(4, (alto - 420) / Math.max(1, tabella.getRowHeight()))));
        Dimension d = new Dimension(100, INTESTAZIONE + righe * tabella.getRowHeight() + 3);
        if (d.equals(scorri.getPreferredSize())) return;
        scorri.setPreferredSize(d);
        scorri.revalidate();
    }

    // ------------------------------------------------------------------------------------------------ riempimento

    /** Rilegge tutto. Da chiamare quando la pagina si apre, e a pagina aperta dopo ogni ricalcolo. */
    void Aggiorna() {
        java.util.Collection<Dichiarazioni.Dichiarazione> archivio = OpzioniUI.Archivio();
        Set<String> anni = new TreeSet<>(Principale_GruppiVista.Presentati(archivio, Dichiarazioni.Famiglia.RW));
        anni.addAll(Principale_GruppiVista.Presentati(archivio, Dichiarazioni.Famiglia.RT));
        presentati = new ArrayList<>(anni);
        SalvatoAltrove();
        Rileggi();
    }

    /** Salvando o annullando da un'altra parte la striscia non dice più niente di vero. */
    void SalvatoAltrove() {
        if (eliminato && MovimentiDaSalvare.Confronta(Principale.MappaCryptoWallet.values()).Nessuna()) ChiudiStriscia();
    }

    private void Rileggi() {
        elenco = Principale_TokenScamVista.Leggi();
        Map<String, Token> m = new HashMap<>();
        for (Token t : elenco.segnati()) m.put(t.chiave(), t);
        for (Token t : elenco.forse()) m.put(t.chiave(), t);
        perChiave = m;
        Riquadri();
        Riempi();
    }

    private List<Token> DellaCarta() {
        return switch (carta) {
            case SEGNATI -> elenco.segnati();
            case RICEVUTI -> elenco.SoloRicevuti();
            case GUARDARE -> elenco.DaGuardare();
            case FORSE -> elenco.forse();
        };
    }

    private void Riquadri() {
        Map<String, String[]> m = new LinkedHashMap<>();
        List<Token> s = elenco.segnati(), r = elenco.SoloRicevuti();
        m.put(Carta.SEGNATI.name(), new String[] {"Segnati", Numero(s.size()), Movimenti(s)});
        m.put(Carta.RICEVUTI.name(), new String[] {"Solo ricevuti", Numero(r.size()), Movimenti(r) + ", mai pagati"});
        m.put(Carta.GUARDARE.name(), new String[] {"Comprati o con un valore", Numero(s.size() - r.size()), s.size() == r.size() ? "nessuno" : "da guardare prima di toglierli"});
        m.put(Carta.FORSE.name(), new String[] {"Forse SCAM", Numero(elenco.forse().size()), "non segnati e senza prezzo"});
        carte.Riempi(new ArrayList<>(m.keySet()), k -> new CartaAnno(m.get(k)[0], m.get(k)[1], Testuale(MascheraUI.EtichettaPiccola(m.get(k)[2]))), k -> Vai(Carta.valueOf(k)));
        carte.Accendi(carta.name());
        Icone.AdattaIconeAlTema(this);
    }

    void Vai(Carta c) {
        carta = c;
        primaVolta = true;
        carte.Accendi(c.name());
        Riempi();
    }

    private static String Numero(int n) {
        return Principale_PulizieVista.Numero(n);
    }

    private static String Movimenti(List<Token> l) {
        return Principale_OpzioniVista.Movimenti(l.stream().mapToInt(t -> t.movimenti().size()).sum());
    }

    private void Reti(List<Token> l) {
        List<String> nuove = new ArrayList<>(new TreeSet<>(l.stream().map(Token::rete).filter(x -> !x.isEmpty()).toList()));
        if (rete != null && !nuove.contains(rete)) rete = null;
        if (!nuove.equals(retiMostrate)) {
            retiMostrate = nuove;
            reti.removeAll();
            if (nuove.size() > 1 && nuove.size() <= 5) {
                JToggleButton[] v = new JToggleButton[nuove.size() + 1];
                v[0] = new JToggleButton("Tutte le reti");
                for (int i = 0; i < nuove.size(); i++) v[i + 1] = new JToggleButton(nuove.get(i));
                reti.add(Selettore(v, i -> ScegliRete(i == 0 ? null : nuove.get(i - 1))), BorderLayout.CENTER);
                v[rete == null ? 0 : nuove.indexOf(rete) + 1].setSelected(true);
            } else if (nuove.size() > 5) {
                javax.swing.JComboBox<String> c = new javax.swing.JComboBox<>();
                c.addItem("Tutte le reti");
                nuove.forEach(c::addItem);
                c.setSelectedItem(rete == null ? "Tutte le reti" : rete);
                c.addActionListener(e -> ScegliRete(c.getSelectedIndex() <= 0 ? null : nuove.get(c.getSelectedIndex() - 1)));
                reti.add(c, BorderLayout.WEST);
            }
            reti.revalidate();
            reti.repaint();
        }
    }

    private void ScegliRete(String quale) {
        rete = quale;
        Filtra();
    }

    private void Filtra() {
        Riempi();
    }

    private boolean Passa(Token t) {
        if (rete != null && !rete.equals(t.rete())) return false;
        String c = cerca.getText().trim().toLowerCase(Locale.ROOT);
        return c.isEmpty() || t.nome().toLowerCase(Locale.ROOT).contains(c) || t.indirizzo().toLowerCase(Locale.ROOT).contains(c)
                || t.movimenti().stream().anyMatch(v -> CopieMovimenti.Wallet(v).toLowerCase(Locale.ROOT).contains(c));
    }

    private void Riempi() {
        List<Token> l = DellaCarta();
        Reti(l);
        List<Token> righe = l.stream().filter(this::Passa).toList();
        riempimento = true;
        try {
            GUI_CoperturaRapporti.Riempi(ordine, modello, () -> {
                for (Token t : righe) modello.addRow(new Object[] {t.nome(), t.rete(), t.Dove(), t.movimenti().size(), t.Ultimo().substring(0, 10), t.Stato(), t.chiave()});
            });
            //dopo aver tolto qualcosa non se ne sceglie un altro: accanto c'è il pulsante che elimina
            Riseleziona(tabella, T_CHIAVE, scelti, primaVolta && !eliminato);
        } finally {
            riempimento = false;
        }
        primaVolta = false;
        scelti = Scelte(tabella, T_CHIAVE);
        quanti.setText(righe.size() == l.size() ? "Con Ctrl o Maiusc ne scegli più di uno." : Principale_TokenScamVista.Quanti(righe.size()) + " su " + Numero(l.size()));
        tutti.setVisible(righe.size() > 1);
        AltezzaElenco();
        Larghezze();
        RiempiMovimenti();
        Destra();
    }

    private void ScegliTutti() {
        tabella.selectAll();
        tabella.requestFocusInWindow();
    }

    private List<Token> Scelti() {
        return scelti.stream().map(perChiave::get).filter(java.util.Objects::nonNull).toList();
    }

    private void RiempiMovimenti() {
        List<Token> l = Scelti();
        titoloMovimenti.setText(l.isEmpty() ? " " : l.size() == 1 ? "I movimenti di " + l.get(0).nome() : "I movimenti dei " + l.size() + " token scelti");
        GUI_CoperturaRapporti.Riempi(ordineMovimenti, modelloMovimenti, () -> {
            for (Token t : l) {
                BigDecimal resta = BigDecimal.ZERO;
                for (Gamba g : t.gambe()) {
                    BigDecimal q = g.Quantita();
                    resta = resta.add(q);
                    int a = g.Altra();
                    modelloMovimenti.addRow(new Object[] {g.v()[1], Nome(new Principale_GruppiVista.Wallet(CopieMovimenti.Wallet(g.v()), 0, "", "")), a != 0 ? "Scambio" : q.signum() < 0 ? "Uscito" : "Ricevuto", q.toPlainString(),
                        a == 0 ? "" : FormatoNumeri.Formatta(g.v()[a + 2], FormatoNumeri.Tipo.QUANTITA) + " " + g.v()[a], Funzioni.noData(g.v()[15]) ? "0" : g.v()[15], resta.toPlainString(), g.v()[0]});
                }
            }
        });
    }

    // ------------------------------------------------------------------------------------------------ a destra

    private void Destra() {
        aspetta.stop();
        List<Token> l = Scelti();
        List<JComponent> x = new ArrayList<>(List.of(schedaScelto));
        if (l.isEmpty()) {
            boolean niente = DellaCarta().isEmpty();
            Metti(dentroScelto, 8, List.of(Titolo(niente ? "Non ce n'è nessuno" : "Scegli un token"), OpzioniUI.Spento(!niente ? "Qui vedi perché sembra SCAM e che cosa cambia, prima di fare qualcosa." : switch (carta) {
                case FORSE -> "Qui compaiono i token arrivati senza prezzo, che non hai ancora classificato.";
                case GUARDARE -> "Qui compaiono i token segnati che hai comprato, o con un valore scritto.";
                default -> "Un token si segna da qui, da Forse SCAM, o da Depositi e prelievi.";
            })));
        } else if (carta == Carta.FORSE) Sospetti(l, x);
        else Segnati(l, x);
        if (carta == Carta.FORSE && !elenco.forse().isEmpty()) {
            List<Token> f = elenco.forse().stream().filter(Token::ConIndirizzo).toList();
            Metti(dentroRete, 9, List.of(GUI_Dashboard.TestoACapo("Chiede a GoPlusLabs se questi token sono segnalati.\nManda solo l'indirizzo del token e la rete, mai il tuo wallet."),
                    OpzioniUI.Pulsante(f.size() == 1 ? "Controlla" : "Controlla tutti e " + Numero(f.size()), "Cerca", false, () -> Controlla(f))));
            x.add(schedaRete);
        }
        destra.removeAll();
        for (JComponent c : x) destra.add(c);
        Icone.AdattaIconeAlTema(destra);
        colonnaDestra.revalidate();
        colonnaDestra.repaint();
        SwingUtilities.invokeLater(() -> colonnaDestra.getVerticalScrollBar().setValue(0));
    }

    private static JPanel Pillole(Token t) {
        JPanel a = Pillola(new StatoAnno(t.Stato(), t.vede().colore, ""));
        return t.segnato() ? Fila(4, Pillola(new StatoAnno("SCAM", Colore.ROSSO, "")), a) : a;
    }

    private JComponent Indirizzo(Token t) {
        JLabel dove = Piccola(t.ConIndirizzo() ? Principale_TokenScamVista.Corto(t.indirizzo()) + " su " + t.rete() : "Senza indirizzo, su " + t.Dove());
        if (t.ConIndirizzo()) dove.setToolTipText(t.indirizzo());
        String pagina = t.Pagina();
        if (pagina == null) return dove;
        return new DueEstremi(SezioniUI.Fila(FlowLayout.LEFT, 0, dove), SezioniUI.Leggero("Vedi in rete", "ApriLink", "Apre la pagina del token nell'explorer", () -> Funzioni.ApriWeb(pagina)));
    }

    private static String Data(String istante) {
        return FunzioniDate.DataItaliana(istante.substring(0, 10));
    }

    private static List<JComponent> Componenti(List<Fatto> fatti) {
        List<JComponent> l = new ArrayList<>();
        for (Fatto f : fatti) l.add(f.testo().isEmpty() ? OpzioniUI.Titolone(f.titolo(), 0f) : EffettoSpostamento.Fatto(f.titolo(), f.testo()));
        return l;
    }

    /** I movimenti che toglierebbe il pulsante, con le caselle come sono adesso. */
    private List<String> DaTogliere(List<Token> l) {
        Set<String> s = new LinkedHashSet<>();
        for (Token t : l) s.addAll(ancheScambi.isSelected() ? t.movimenti().stream().map(v -> v[0]).toList() : t.SenzaScambi());
        return new ArrayList<>(s);
    }

    private void Segnati(List<Token> l, List<JComponent> x) {
        List<JComponent> k = new ArrayList<>();
        int scambi = l.stream().mapToInt(t -> t.Scambi().size()).sum();
        if (scambi == 0) ancheScambi.setSelected(false);
        List<String> ids = DaTogliere(l);
        if (l.size() == 1) {
            Token t = l.get(0);
            k.addAll(List.of(Pillole(t), Titolo(t.nome()), Indirizzo(t), Griglia(Dato("Movimenti", Numero(t.movimenti().size())), Dato("Ne hai", t.nft() && t.pezzi() > 1 ? t.pezzi() + " pezzi"
                    : FormatoNumeri.Formatta(t.Quantita().stripTrailingZeros().toPlainString(), FormatoNumeri.Tipo.QUANTITA)), Dato("Il primo", Data(t.Primo())), Dato("L'ultimo", Data(t.Ultimo())))));
        } else {
            k.addAll(List.of(Titolo(l.size() + " token scelti"), Griglia(Dato("Movimenti", Numero(l.stream().mapToInt(t -> t.movimenti().size()).sum())), Dato("Pagati da te", scambi == 0 ? "nessuno"
                    : Numero((int) l.stream().filter(t -> !t.Scambi().isEmpty()).count())))));
        }
        JButton non = OpzioniUI.Pulsante(l.size() == 1 ? "Non è SCAM" : "Non sono SCAM", "Unlock", l.size() == 1, () -> TogliSegno(l));
        if (l.size() == 1) k.add(non);
        if (!ids.isEmpty()) k.add(l.size() > 1 ? Pericolo("Elimina " + Principale_OpzioniVista.Movimenti(ids.size()), () -> Elimina(l))
                : OpzioniUI.Pulsante("Elimina " + (ids.size() < l.get(0).movimenti().size() ? "solo " : "") + (ids.size() == 1 ? "un movimento" : Numero(ids.size()) + " movimenti"), "Cestino", false, () -> Elimina(l)));
        if (l.size() > 1) k.add(non);
        if (scambi > 0) {
            ancheScambi.setText(scambi == 1 ? "Elimina anche lo scambio" : "Elimina anche i " + scambi + " scambi");
            k.add(ancheScambi);
        }
        int fee = CommissioniCollegate.CommissioniOrfane(ids).size();
        ancheCommissioni.setText(fee == 1 ? "Elimina anche la commissione collegata" : "Elimina anche le " + fee + " commissioni collegate");
        ancheCommissioni.setToolTipText("Il costo di rete l'hai pagato davvero: togliendolo torna nella giacenza");
        if (fee == 0) ancheCommissioni.setSelected(false);
        else k.add(ancheCommissioni);
        Metti(dentroScelto, 9, k);
        if (l.size() == 1) {
            Metti(dentroVede, 9, Componenti(Principale_TokenScamVista.CheCosaSiVede(l.get(0))));
            x.add(schedaVede);
        }
        x.add(schedaEffetto);
        MostraEffetto(true);
    }

    private void Sospetti(List<Token> l, List<JComponent> x) {
        List<JComponent> k = new ArrayList<>();
        if (l.size() == 1) {
            Token t = l.get(0);
            k.addAll(List.of(Pillole(t), Titolo(t.nome()), Indirizzo(t), Griglia(Dato("Movimenti", Numero(t.movimenti().size())), Dato("Ricevuto il", Data(t.Primo())))));
        } else {
            k.addAll(List.of(Titolo(l.size() + " token scelti"), Piccola(Movimenti(l))));
        }
        k.add(OpzioniUI.Pulsante(l.size() == 1 ? "Segna come SCAM" : "Segnali come SCAM", "Alert", true, () -> Segna(l)));
        k.add(OpzioniUI.Pulsante(l.size() == 1 ? "È un token vero" : "Sono token veri", "Conferma", false, () -> SonoVeri(l)));
        Metti(dentroScelto, 9, k);
        if (l.size() == 1) {
            Metti(dentroVede, 9, Componenti(Principale_TokenScamVista.CheCosaSiVede(l.get(0))));
            x.add(schedaVede);
        }
    }

    private String ChiaveProva(List<Token> l) {
        return ancheScambi.isSelected() + "|" + String.join("|", l.stream().map(Token::chiave).toList());
    }

    /** @param aspetta se la prova non è ancora stata fatta parte fra un attimo, non subito */
    private void MostraEffetto(boolean aspetta) {
        List<Token> l = Scelti();
        if (l.isEmpty() || carta == Carta.FORSE) return;
        if (passata != Calcoli_PlusvalenzeNew.Passate()) prove.clear();
        passata = Calcoli_PlusvalenzeNew.Passate();
        List<JComponent> k = new ArrayList<>(Componenti(List.of(Principale_TokenScamVista.SeNonFosseScam(l))));
        List<String> ids = DaTogliere(l);
        Effetto e = ids.isEmpty() ? null : prove.get(ChiaveProva(l));
        if (e == null && !ids.isEmpty()) {
            if (Principale_PulizieVista.Durata() > Principale_PulizieVista.DA_SOLA) {
                k.add(OpzioniUI.Spento("Per sapere come cambiano le plusvalenze eliminando i movimenti ci vuole qualche secondo."));
                k.add(OpzioniUI.Pulsante("Calcola che cosa cambia", "Calcolatrice", false, this::Prova));
            } else if (aspetta) {
                k.add(OpzioniUI.Spento("Un attimo, faccio la prova."));
                this.aspetta.restart();
            } else {
                Prova();
                return;
            }
        }
        if (e != null) {
            List<String> anni = Principale_OpzioniVista.AnniCambiati(List.of(e.prima(), e.dopo()));
            k.add(OpzioniUI.Titolone(ids.size() == 1 ? "Se elimini il movimento" : "Se elimini i " + Numero(ids.size()) + " movimenti", 0f));
            if (!anni.isEmpty()) {
                List<String[]> r = new ArrayList<>();
                r.add(new String[] {"", "Adesso", "Dopo"});
                for (String a : anni) r.add(new String[] {"Plusvalenza " + a, SezioniUI.ConSimbolo(e.prima().get(a)), SezioniUI.ConSimbolo(e.dopo().getOrDefault(a, BigDecimal.ZERO))});
                k.add(OpzioniUI.Tabellina(r, -1));
            }
            for (Fatto f : Principale_PulizieVista.Fatti(e, anni.isEmpty() ? List.of() : presentati)) k.addAll(Componenti(List.of(f)));
        }
        k.addAll(Componenti(Principale_TokenScamVista.SeElimini(l, ancheScambi.isSelected())));
        Metti(dentroEffetto, 9, k);
        colonnaDestra.revalidate();
        colonnaDestra.repaint();
    }

    private void Prova() {
        List<Token> l = Scelti();
        if (l.isEmpty()) return;
        String chiave = ChiaveProva(l);
        Cursor prima = getCursor();
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            Effetto e = Principale_PulizieVista.Prova(DaTogliere(l));
            //la prova può aver rifatto dei calcoli rimasti indietro
            if (passata != Calcoli_PlusvalenzeNew.Passate()) prove.clear();
            passata = Calcoli_PlusvalenzeNew.Passate();
            prove.put(chiave, e);
        } catch (RuntimeException ex) {
            LoggerGC.ScriviErrore(ex);
            Metti(dentroEffetto, 9, List.of(OpzioniUI.Spento("La prova non è riuscita. Il dettaglio è nel log.")));
            return;
        } finally {
            setCursor(prima);
        }
        MostraEffetto(false);
    }

    // ------------------------------------------------------------------------------------------------ azioni

    private Window Finestra() {
        return SwingUtilities.getWindowAncestor(this);
    }

    /** @param torna che cosa fa «Rimetti com'era», {@code null} se si torna indietro con Annulla dei movimenti */
    private void Dillo(String titolo, String testo, Runnable torna) {
        eliminato = torna == null;
        indietro = torna == null ? () -> { } : torna;
        rimetti.setVisible(torna != null);
        annulla.setVisible(torna == null);
        salva.setVisible(torna == null);
        striscia.Mostra(titolo, testo);
    }

    private void ChiudiStriscia() {
        eliminato = false;
        indietro = () -> { };
        striscia.Mostra("", "");
    }

    /** I nomi nei movimenti cambiano solo ricaricando la tabella. */
    private void Cambiato() {
        azioni.MovimentiCambiati();
        Rileggi();
    }

    private static String Nomi(List<Token> l) {
        return l.size() == 1 ? l.get(0).nome() : l.size() + " token";
    }

    private void TogliSegno(List<Token> l) {
        Principale_TokenScam.Togli(l);
        Dillo(l.size() == 1 ? l.get(0).nome() + " non è più segnato come SCAM." : l.size() + " token non sono più segnati come SCAM.", Principale_TokenScamVista.Quando(l, false), () -> Principale_TokenScam.Segna(l));
        Cambiato();
    }

    private void Segna(List<Token> l) {
        Principale_TokenScam.Segna(l);
        Dillo(l.size() == 1 ? l.get(0).nome() + " è segnato come SCAM." : l.size() + " token sono segnati come SCAM.", Principale_TokenScamVista.Quando(l, true), () -> {
            Principale_TokenScam.Togli(l);
            l.stream().filter(Token::ConIndirizzo).forEach(Principale_TokenScam::NonPiuVero);
        });
        Cambiato();
    }

    private void SonoVeri(List<Token> l) {
        l.forEach(Principale_TokenScam::Vero);
        Dillo(l.size() == 1 ? l.get(0).nome() + " è un token vero." : l.size() + " token sono veri.", "Non " + (l.size() == 1 ? "compare" : "compaiono") + " più fra quelli sospetti. Il movimento resta da classificare.",
                () -> l.forEach(Principale_TokenScam::NonPiuVero));
        Cambiato();
    }

    private void Elimina(List<Token> l) {
        List<String> ids = DaTogliere(l);
        if (ids.isEmpty()) return;
        Set<String> commissioni = ancheCommissioni.isSelected() ? CommissioniCollegate.CommissioniOrfane(ids) : Set.of();
        int n = ids.size() + commissioni.size(), scambi = ancheScambi.isSelected() ? l.stream().mapToInt(t -> t.Scambi().size()).sum() : 0;
        String di = Principale_OpzioniVista.Movimenti(n) + " di " + Nomi(l);
        AppDialog.DialogResult r = AppDialog.builder(Finestra()).windowTitle("Token scam").bodyTitle("Eliminare " + di + "?").showTitleInBody(true).theme().type(AppDialog.DialogType.WARNING).message("")
                .details((scambi == 0 ? "" : (scambi == 1 ? "Uno è uno scambio con una moneta vera" : scambi + " sono scambi con una moneta vera") + ": cambia anche la giacenza di quella.<br><br>") + "Fino al Salva puoi annullare.")
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("elimina", "Elimina").role(AppDialog.ActionRole.DANGER).build()).showDialog();
        if (r == null || !r.isAction("elimina")) return;
        boolean altro = !MovimentiDaSalvare.Confronta(Principale.MappaCryptoWallet.values()).Nessuna();
        TreeMap<String, BigDecimal> era = Principale_OpzioniVista.PerAnno(Principale.MappaCryptoWallet.values());
        ids.addAll(commissioni);
        Funzioni.RimuoviMovimenti(ids);
        azioni.MovimentiCambiati();
        boolean manuale = "SI".equalsIgnoreCase(DatabaseH2.Pers_Opzioni_Leggi("PlusManuali"));
        String numeri = manuale ? "Le plusvalenze cambiano quando premi «Ricalcola Plusvalenze» in Transazioni." : Principale_OpzioniVista.Differenza(era, Principale_OpzioniVista.PerAnno(Principale.MappaCryptoWallet.values()));
        ancheScambi.setSelected(false);
        ancheCommissioni.setSelected(false);
        scelti = Set.of();
        Dillo((n == 1 ? "Eliminato " : "Eliminati ") + di + ".", numeri + (altro ? "\nAnnulla toglie anche le altre modifiche non salvate." : "\nFino al Salva puoi annullare."), null);
        Rileggi();
    }

    private void Controlla(List<Token> l) {
        Risposta risposta = azioni.Controlla(l);
        Map<String, String> segnalati = risposta.segnalati();
        if (risposta.conosciuti() == 0) {
            Messaggi.WarningMessage("Token scam", l.size() == 1 ? "Non so dire niente di questo token" : "Non so dire niente di questi token",
                    "GoPlusLabs non " + (l.size() == 1 ? "lo conosce" : "li conosce") + ", o non ha risposto.<br>Non è cambiato niente.", Finestra());
            return;
        }
        String resto = risposta.conosciuti() < l.size() ? "Ne conosce " + risposta.conosciuti() + " su " + l.size() + ". Degli altri non si sa.\n" : "";
        List<Token> si = l.stream().filter(t -> segnalati.containsKey(t.chiave())).toList();
        if (si.isEmpty()) {
            Dillo("GoPlusLabs non segnala nessuno di questi token.", resto + "Restano fra quelli sospetti, finché non dici tu che cosa sono.", () -> { });
            rimetti.setVisible(false);
            return;
        }
        //si scelgono, e a segnarli è l'utente
        scelti = new LinkedHashSet<>(si.stream().map(Token::chiave).toList());
        rete = null;
        retiMostrate = null;
        cerca.setText("");
        Riempi();
        if (si.size() == 1) Dillo("GoPlusLabs ne segnala uno, " + si.get(0).nome() + ".", resto + "L'ho scelto nell'elenco. Se sei d'accordo premi «Segna come SCAM».", () -> { });
        else Dillo("GoPlusLabs ne segnala " + si.size() + " su " + l.size() + ".", resto + "Li ho scelti nell'elenco. Se sei d'accordo premi «Segnali come SCAM».", () -> { });
        rimetti.setVisible(false);
    }

    // ------------------------------------------------------------------------------------------------ prove e test

    void Scegli(String... inizi) {
        riempimento = true;
        tabella.clearSelection();
        for (int i = 0; i < tabella.getRowCount(); i++) for (String s : inizi) if (String.valueOf(tabella.getValueAt(i, T_NOME)).startsWith(s)) tabella.addRowSelectionInterval(i, i);
        riempimento = false;
        scelti = Scelte(tabella, T_CHIAVE);
        RiempiMovimenti();
        Destra();
    }

    JTable Tabella() {
        return tabella;
    }

    JTable TabellaMovimenti() {
        return tabellaMovimenti;
    }

    String Avviso() {
        return striscia.isVisible() ? striscia.Testo() : "";
    }
}
