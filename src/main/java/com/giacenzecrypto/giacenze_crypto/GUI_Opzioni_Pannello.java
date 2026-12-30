package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.OpzioniUI.*;
import static com.giacenzecrypto.giacenze_crypto.Principale_OpzioniVista.*;
import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import com.giacenzecrypto.giacenze_crypto.Dichiarazioni.Dichiarazione;
import com.giacenzecrypto.giacenze_crypto.Principale_ConfrontoRw.Modo;
import com.giacenzecrypto.giacenze_crypto.Principale_OpzioniVista.Voce;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.time.Year;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Supplier;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * Le pagine <i>Opzioni di calcolo</i>, <i>Rewards</i> e <i>Calcolo W/RW</i>, scritte a mano (26/12/2026): a sinistra le opzioni, a destra quella scelta con che cosa
 * cambia sui movimenti dell'archivio e con quale scelta erano state preparate le dichiarazioni presentate. I testi e i valori sono in {@link Principale_OpzioniVista}.
 *
 * <p>Regole da non rompere:</p>
 * <ul>
 * <li>La pagina mostra sempre il valore del database ({@link Principale_OpzioniVista#Valore}) e si rilegge dopo ogni scelta: non tiene uno stato suo.</li>
 * <li>Una scelta si applica con {@link Azioni#Scegli}, che scrive e ricalcola come facevano le caselle del {@code .form}.</li>
 * <li>La prova prima di scegliere ({@link Calcoli_PlusvalenzeNew#Prova}) gira sull'EDT e rimette tutto com'era: mai in un altro thread, dove i numeri della prova
 * si potrebbero vedere o salvare.</li>
 * </ul>
 */
public final class GUI_Opzioni_Pannello extends JPanel implements Principale_Menu.ConOpzioni {

    private static final long serialVersionUID = 1L;

    /** Quello che la pagina chiede alla finestra. */
    interface Azioni {
        /** Salva la scelta e rifà i calcoli che servono. */
        void Scegli(String id, String valore);

        void AnnoCashback(int anno);

        /** Salva una soglia in euro, se è valida. */
        void Soglia(String opzione, String testo);

        void Apri(Principale_Menu.Voce pagina);

        void Guida();

        /** Gli anni del W/RW, dal più vecchio. */
        List<String> AnniRw();

        /** I quattro modi del W/RW per un anno, {@code null} se interrotto o non riuscito. */
        List<Modo> ConfrontaModi(String anno);
    }

    /** L'ultima scelta fatta in questa pagina, che si può rimettere com'era. */
    private record Fatta(Voce voce, String prima, boolean daPrima, boolean delProgramma, String dopo, int annoPrima, TreeMap<String, BigDecimal> totaliPrima, TreeMap<String, BigDecimal> totaliDopo) { }

    private final Pagina pagina;
    private final transient Azioni azioni;
    private final transient Prove prove = new Prove();
    private transient Collection<Dichiarazione> archivio = List.of();
    private transient Map<String, Premi> premi = Map.of();

    private final JToggleButton tutte = new JToggleButton("Tutte", true), cambiate = new JToggleButton("Cambiate da te");
    private final JTextField cerca = new JTextField(17);
    private final Striscia striscia;
    private final JButton rimetti = SezioniUI.Bottone("Rimetti com'era", "Annulla", "Torna alla scelta di prima");
    private final JPanel righe = new JPanel(new Pila(2));
    private final JScrollPane scorri;
    private final Scheda scelta = new Scheda(null), effetto = new Scheda("Con i tuoi movimenti"), dove = new Scheda("Dove si vede"), presentate = new Scheda("Dichiarazioni presentate");
    private final JScrollPane colonnaDestra;
    private final JComboBox<String> annoConfronto = new JComboBox<>();

    private String scelto, valoreScelto;
    private transient Fatta fatta;
    private transient List<Modo> modi;
    private String annoDeiModi = "";
    private long passataDeiModi = -1, cambiDeiModi = -1;
    private boolean riempimento;

    GUI_Opzioni_Pannello(Pagina pagina, Azioni azioni) {
        this.pagina = pagina;
        this.azioni = azioni;
        striscia = new Striscia(SezioniUI.Colore.BLU, rimetti);
        scelto = Voci(pagina).get(0).id();
        setLayout(new BorderLayout(0, 10));
        setBorder(BorderFactory.createEmptyBorder(14, 18, 12, 18));
        add(Alto(), BorderLayout.NORTH);
        righe.setOpaque(false);
        JPanel colonna = new Colonna();
        colonna.add(righe, BorderLayout.NORTH);
        scorri = new JScrollPane(colonna, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scorri.setBorder(BorderFactory.createEmptyBorder());
        scorri.setOpaque(false);
        scorri.getViewport().setOpaque(false);
        scorri.getVerticalScrollBar().setUnitIncrement(24);
        colonnaDestra = ColonnaDestra(this, scelta.scheda, effetto.scheda, dove.scheda, presentate.scheda);
        JPanel centro = Bordo(14, 0);
        centro.add(scorri, BorderLayout.CENTER);
        centro.add(colonnaDestra, BorderLayout.EAST);
        add(centro, BorderLayout.CENTER);
        setMinimumSize(new Dimension(760, 420));
        annoConfronto.addActionListener(e -> {
            if (!riempimento) MostraScelta(false);
        });
        addComponentListener(new java.awt.event.ComponentAdapter() {
            private int prima;

            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                larga = GUI_Opzioni_Pannello.this.getWidth();
                int adesso = Stretta() ? larga >= 1000 ? 1 : 0 : 2;
                if (adesso != prima) MostraRighe(null);
                prima = adesso;
            }
        });
    }

    /** Quanto è larga la pagina, zero finché non è a video. */
    private int larga;

    private boolean Stretta() {
        return larga > 0 && larga < 1330;
    }

    // ------------------------------------------------------------------------------------------------ costruzione

    private JPanel Alto() {
        JPanel titoli = Bordo(0, 2);
        titoli.add(Grande(pagina.titolo, 6f), BorderLayout.NORTH);
        titoli.add(MascheraUI.EtichettaPiccola(pagina.sotto), BorderLayout.CENTER);
        JButton guida = SezioniUI.Bottone("Guida", "Libro", null);
        guida.addActionListener(e -> azioni.Guida());
        JPanel testata = Bordo(12, 0);
        testata.add(titoli, BorderLayout.CENTER);
        testata.add(Fila(8, Piatto(guida, "Guida", "Apre il manuale con gli esempi")), BorderLayout.EAST);

        rimetti.addActionListener(e -> Rimetti());
        JPanel alto = new JPanel(new Pila(10));
        alto.setOpaque(false);
        alto.add(testata);
        alto.add(striscia);
        if (pagina == Pagina.PREMI) return alto;
        cerca.putClientProperty("JTextField.placeholderText", "Cerca un'opzione");
        cerca.putClientProperty("JTextField.showClearButton", true);
        cerca.setName("opzioni.cerca");
        cerca.setPreferredSize(new Dimension(cerca.getPreferredSize().width + 20, 30));
        cerca.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                MostraRighe(null);
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                MostraRighe(null);
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
            }
        });
        alto.add(new DueEstremi(Selettore(new JToggleButton[] {tutte, cambiate}, i -> MostraRighe(null)), Fila(0, cerca)));
        return alto;
    }

    // ------------------------------------------------------------------------------------------------ dati

    /** Rilegge tutto: opzioni, premi e dichiarazioni. Da chiamare quando la pagina si apre. */
    void Aggiorna() {
        archivio = Archivio();
        //mentre la pagina era chiusa può essere cambiato un prezzo: il confronto dei quattro modi si rifà
        modi = null;
        if (pagina == Pagina.PREMI) premi = Premi(Principale.MappaCryptoWallet.values());
        if (pagina == Pagina.RW) {
            riempimento = true;
            List<String> anni = azioni.AnniRw().reversed();
            if (annoConfronto.getItemCount() != anni.size()) {
                annoConfronto.removeAllItems();
                anni.forEach(annoConfronto::addItem);
            }
            riempimento = false;
        }
        //la striscia dice i numeri di dopo la scelta: se nel frattempo è cambiata di nuovo, o da un'altra parte, non è più vera
        if (fatta != null && !Valore(fatta.voce.id()).equals(fatta.dopo)) fatta = null;
        Tutto(null);
    }

    /** @param fuoco l'id della voce il cui comando riprende il fuoco, {@code null} per nessuna */
    private void Tutto(String fuoco) {
        tutte.setText("Tutte (" + Voci(pagina).stream().filter(Principale_OpzioniVista::Visibile).count() + ")");
        cambiate.setText("Cambiate da te (" + Cambiate(Voci(pagina)) + ")");
        for (JToggleButton b : new JToggleButton[] {tutte, cambiate}) {
            b.setPreferredSize(null);
            b.setPreferredSize(new Dimension(b.getPreferredSize().width, 30));
        }
        MostraStriscia();
        MostraRighe(fuoco);
        MostraScelta(false);
    }

    private void MostraStriscia() {
        boolean senza = pagina == Pagina.RW && fatta == null && Valore(MODO_RW).equals("A");
        rimetti.setVisible(!senza);
        if (senza) striscia.Mostra("Con il modo A trasferimenti, costi e giacenze non entrano nel calcolo", "Le scelte restano come le hai lasciate, e tornano a contare con B, C o D.");
        else if (fatta == null) striscia.Mostra("", "");
        else striscia.Mostra(CheCosaHaiFatto(fatta), Successo(fatta.voce, fatta.totaliPrima, fatta.totaliDopo, Valore(MANUALE).equals(SI)));
    }

    private static String CheCosaHaiFatto(Fatta f) {
        if (f.voce.comando() == Comando.INTERRUTTORE) return "Hai " + (f.dopo.equals(SI) ? "acceso" : "spento") + " «" + f.voce.nome() + "»";
        return "Hai scelto «" + f.voce.Scelta(f.dopo).nome() + "»" + (f.voce.comando() == Comando.PREMIO || f.voce.id().equals(DeduzioneCommissioni.OPZIONE) ? " per " + f.voce.nome() : "");
    }

    // ------------------------------------------------------------------------------------------------ elenco

    private void MostraRighe(String fuoco) {
        int dove = scorri.getVerticalScrollBar().getValue();
        List<Voce> voci = Filtra(Voci(pagina), cambiate.isSelected(), cerca.getText());
        righe.removeAll();
        Map<String, List<Voce>> sezioni = new LinkedHashMap<>();
        for (Voce v : voci) sezioni.computeIfAbsent(v.sezione(), k -> new ArrayList<>()).add(v);
        sezioni.forEach((titolo, l) -> {
            righe.add(Intestazione(titolo, NotaSezione(titolo)));
            righe.add(Blocco(l));
        });
        if (voci.isEmpty()) righe.add(Riquadro(Spento(!cerca.getText().isBlank() ? "Nessuna opzione con queste parole." : "Qui è tutto come di norma, non hai cambiato niente."), 14));
        if (pagina == Pagina.PREMI) {
            righe.add(Intestazione("Che cosa dice la legge", ""));
            righe.add(Riquadro(GUI_Dashboard.TestoACapo("«I proventi derivanti dalla detenzione di cripto-attività percepiti nel periodo di imposta sono assoggettati a tassazione senza alcuna deduzione.»\n"
                    + "Il programma applica questa regola ai tipi impostati su «Conta subito»."), 12));
        }
        Icone.AdattaIconeAlTema(righe);
        righe.revalidate();
        righe.repaint();
        SwingUtilities.invokeLater(() -> scorri.getVerticalScrollBar().setValue(dove));
        if (fuoco != null) for (AbstractButton b : Comandi(fuoco)) if (b.isSelected() || b instanceof Interruttore) SwingUtilities.invokeLater(b::requestFocusInWindow);
    }

    private static JPanel Intestazione(String titolo, String accanto) {
        JLabel nota = MascheraUI.EtichettaPiccola(accanto);
        JPanel t = SezioniUI.Fila(FlowLayout.LEFT, 10, Grande(titolo, 1f), nota);
        t.setBorder(BorderFactory.createEmptyBorder(8, -8, 3, 0));
        return t;
    }

    private JPanel Blocco(List<Voce> voci) {
        JPanel b = new JPanel(new Pila(0));
        b.setBackground(MascheraUI.ColoreScheda());
        List<JPanel> r = new ArrayList<>();
        for (Voce v : voci) {
            if (v.comando() != Comando.UNA_FRA_TANTE) r.add(new Riga(v, null));
            else for (Scelta s : v.scelte()) r.add(new Riga(v, s));
        }
        for (int i = 0; i < r.size(); i++) {
            ((Riga) r.get(i)).Bordi(i == r.size() - 1);
            b.add(r.get(i));
        }
        //la Pila non lascia spazio al bordo: lo mette un pannello attorno
        JPanel contorno = Bordo(0, 0);
        contorno.setBorder(BorderFactory.createLineBorder(MascheraUI.ColoreBordo()));
        contorno.add(b, BorderLayout.CENTER);
        return contorno;
    }

    /** Una riga dell'elenco: il comando, il nome con la spiegazione breve, e a destra se è cambiata e su che cosa agisce. */
    private final class Riga extends JPanel {
        private static final long serialVersionUID = 1L;
        private final transient Voce voce;
        private final String valore;
        private final boolean attiva;

        /** @param s la scelta di questa riga, {@code null} se la voce ha una riga sola */
        Riga(Voce v, Scelta s) {
            super(new BorderLayout(10, 0));
            voce = v;
            attiva = Attiva(v);
            String adesso = Valore(v.id());
            valore = s == null ? "" : s.valore();
            JComponent comando = v.comando() == Comando.PREMIO ? null : Comando(s, adesso);
            if (comando != null) add(AlCentro(comando, SwingConstants.LEFT), BorderLayout.WEST);
            JLabel nome = Testuale(Grande(s == null ? v.nome() : s.nome(), 0f));
            if (!attiva) nome.setForeground(MascheraUI.ColoreSecondario());
            JPanel testi = Bordo(0, 0);
            testi.add(nome, BorderLayout.NORTH);
            String sotto = v.comando() == Comando.PREMIO ? TestoPremi(premi.get(v.id()), v.sotto()) : s == null ? v.sotto() : s.sotto();
            testi.add(Testuale(MascheraUI.EtichettaPiccola(sotto)), BorderLayout.CENTER);
            add(testi, BorderLayout.CENTER);
            //sulla riga e non sulle etichette: con un suggerimento suo un'etichetta si terrebbe anche i clic
            setToolTipText(Suggerimento(sotto));

            List<JComponent> destra = new ArrayList<>();
            boolean cambiata = v.Cambiata() && (s == null || s.valore().equals(adesso));
            //i pulsanti di un premio dicono già la scelta: su una finestra stretta la pastiglia toglierebbe il posto al testo
            if (cambiata && (v.comando() != Comando.PREMIO || larga >= 1000 || larga == 0)) destra.add(SezioniUI.Pillola("Cambiata da te", SezioniUI.Colore.BLU));
            if (v.soglia() != null && adesso.equals(SI)) destra.add(Soglia(v));
            if (v.comando() == Comando.PREMIO) destra.add(Premio(adesso));
            String effetto = s != null && s.valore().equals(v.norma()) ? "Di norma" : v.effetto().nome;
            if (!effetto.isEmpty() && !Stretta() && v.comando() != Comando.PREMIO) destra.add(Incolonnato(MascheraUI.EtichettaPiccola(effetto), 128));
            if (!destra.isEmpty()) add(AlCentro(Fila(10, destra.toArray(JComponent[]::new)), SwingConstants.RIGHT), BorderLayout.EAST);

            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    Seleziona(voce.id(), valore);
                }
            });
        }

        private boolean Scelta() {
            return voce.id().equals(scelto) && valore.equals(valoreScelto == null ? "" : valoreScelto);
        }

        void Bordi(boolean ultima) {
            boolean si = Scelta();
            setBackground(si ? Misto(MascheraUI.ColoreScheda(), Accento(), 0.84) : MascheraUI.ColoreScheda());
            setBorder(BorderFactory.createCompoundBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, ultima ? 0 : 1, 0, Misto(MascheraUI.ColoreScheda(), MascheraUI.ColoreBordo(), 0.35)),
                    BorderFactory.createMatteBorder(0, 3, 0, 0, si ? Interruttore.Blu() : MascheraUI.ColoreScheda())),
                    BorderFactory.createEmptyBorder(5, 11 + (Rientrata(voce) ? 30 : 0), 6, 14)));
        }

        private JComponent Comando(Scelta s, String adesso) {
            AbstractButton b = s == null ? new Interruttore(voce.nome(), adesso.equals(SI)) : new JRadioButton("", s.valore().equals(adesso));
            if (s != null) {
                b.setOpaque(false);
                b.setPreferredSize(new Dimension(38, 22));
                b.getAccessibleContext().setAccessibleName(s.nome());
            }
            b.setName("opzione." + voce.id() + (s == null ? "" : "." + s.valore()));
            b.setEnabled(attiva);
            b.addActionListener(e -> {
                String nuovo = s == null ? b.isSelected() ? SI : NO : s.valore();
                valoreScelto = s == null ? null : s.valore();
                scelto = voce.id();
                Applica(voce, nuovo);
            });
            b.addFocusListener(new FocusAdapter() {
                @Override
                public void focusGained(FocusEvent e) {
                    Seleziona(voce.id(), valore);
                }
            });
            return b;
        }

        private JComponent Premio(String adesso) {
            JToggleButton[] b = voce.scelte().stream().map(s -> new JToggleButton(s.nome(), s.valore().equals(adesso))).toArray(JToggleButton[]::new);
            for (int i = 0; i < b.length; i++) b[i].setName("opzione." + voce.id() + "." + voce.scelte().get(i).valore());
            JPanel p = Selettore(b, i -> {
                scelto = voce.id();
                valoreScelto = null;
                Applica(voce, voce.scelte().get(i).valore());
            });
            //la riga del cashback ha un pulsante in più: gli altri partono dallo stesso punto
            return Incolonnato(p, 292);
        }

        private JComponent Soglia(Voce v) {
            JTextField t = new JTextField(PerCampo(DatabaseH2.Pers_Opzioni_Leggi(v.soglia())), 6);
            t.setName("soglia." + v.id());
            t.setHorizontalAlignment(SwingConstants.RIGHT);
            t.setEnabled(attiva);
            t.setToolTipText("La soglia in euro, si conferma con Invio");
            Runnable salva = () -> {
                String scritto = t.getText(), salvata = PerCampo(DatabaseH2.Pers_Opzioni_Leggi(v.soglia()));
                if (scritto.equals(salvata)) return;
                //prima di salvare: l'avviso di una soglia sbagliata toglie il fuoco al campo, che si salverebbe di nuovo e ne aprirebbe un altro
                t.setText(salvata);
                azioni.Soglia(v.soglia(), scritto);
                modi = null;
                t.setText(PerCampo(DatabaseH2.Pers_Opzioni_Leggi(v.soglia())));
            };
            t.addActionListener(e -> salva.run());
            t.addFocusListener(new FocusAdapter() {
                @Override
                public void focusLost(FocusEvent e) {
                    salva.run();
                }
            });
            return Fila(6, t, MascheraUI.EtichettaPiccola("euro"));
        }
    }

    private static String PerCampo(String salvata) {
        BigDecimal b = Calcoli_RW_Fiat.leggiSoglia(salvata == null ? "" : salvata);
        return b == null ? "" : FormatoNumeri.PerCampo(b);
    }

    private static JPanel AlCentro(JComponent c, int lato) {
        JPanel p = new JPanel(new GridBagLayout());
        p.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.anchor = lato == SwingConstants.LEFT ? GridBagConstraints.WEST : GridBagConstraints.EAST;
        g.insets = new Insets(0, 0, 0, 0);
        p.add(c, g);
        return p;
    }

    private void Seleziona(String id, String valore) {
        String v = valore == null || valore.isEmpty() ? null : valore;
        if (id.equals(scelto) && java.util.Objects.equals(v, valoreScelto)) return;
        scelto = id;
        valoreScelto = v;
        AggiornaSelezione(righe);
        MostraScelta(false);
        SwingUtilities.invokeLater(() -> colonnaDestra.getVerticalScrollBar().setValue(0));
    }

    private static void AggiornaSelezione(Component c) {
        if (c instanceof Riga r) r.Bordi(r.getParent().getComponent(r.getParent().getComponentCount() - 1) == r);
        else if (c instanceof java.awt.Container k) for (Component x : k.getComponents()) AggiornaSelezione(x);
    }

    private List<AbstractButton> Comandi(String id) {
        List<AbstractButton> l = new ArrayList<>();
        Comandi(righe, id, l);
        return l;
    }

    private static void Comandi(Component c, String id, List<AbstractButton> l) {
        if (c instanceof AbstractButton b && b.getName() != null && (b.getName().equals("opzione." + id) || b.getName().startsWith("opzione." + id + "."))) l.add(b);
        else if (c instanceof java.awt.Container k) for (Component x : k.getComponents()) Comandi(x, id, l);
    }

    // ------------------------------------------------------------------------------------------------ una scelta

    private void Applica(Voce v, String nuovo) {
        String prima = Valore(v.id());
        boolean daPrima = v.DaPrima(), delProgramma = v.id().equals(DeduzioneCommissioni.OPZIONE) && DeduzioneCommissioni.DelProgramma();
        if (nuovo.equals(prima)) {
            Tutto(v.id());
            return;
        }
        boolean numeri = v.effetto().SiProva();
        int anno = AnnoCashback();
        TreeMap<String, BigDecimal> totali = numeri ? PerAnno(Principale.MappaCryptoWallet.values()) : new TreeMap<>();
        ConAttesa(() -> azioni.Scegli(v.id(), nuovo));
        if (delProgramma) DeduzioneCommissioni.DelProgramma(false);
        modi = null;
        fatta = new Fatta(v, prima, daPrima, delProgramma, nuovo, anno, totali, numeri ? PerAnno(Principale.MappaCryptoWallet.values()) : new TreeMap<>());
        if (pagina == Pagina.PREMI) premi = Premi(Principale.MappaCryptoWallet.values());
        Tutto(v.id());
    }

    private void Rimetti() {
        if (fatta == null) return;
        Fatta f = fatta;
        ConAttesa(() -> azioni.Scegli(f.voce.id(), f.prima));
        //com'era vuol dire anche senza una scelta scritta
        if (f.daPrima) DatabaseH2.Pers_Opzioni_CancellaOpzione(f.voce.id());
        if (f.delProgramma) DeduzioneCommissioni.DelProgramma(true);
        fatta = null;
        modi = null;
        scelto = f.voce.id();
        valoreScelto = f.voce.comando() == Comando.UNA_FRA_TANTE ? f.prima : null;
        Tutto(scelto);
    }

    private void ConAttesa(Runnable lavoro) {
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            lavoro.run();
        } finally {
            setCursor(null);
        }
    }

    // ------------------------------------------------------------------------------------------------ la scheda di destra

    /** @param calcola {@code true} se l'utente ha chiesto la prova, anche se ci vuole qualche secondo */
    private void MostraScelta(boolean calcola) {
        Voce v = Voce(scelto);
        //una voce sparita (la liquidità spenta) lascia il posto alla prima
        if (!Visibile(v)) v = Voci(pagina).get(0);
        String adesso = Valore(v.id());
        boolean tante = v.comando() == Comando.UNA_FRA_TANTE;
        String guardata = !tante ? adesso : valoreScelto == null ? adesso : valoreScelto;
        if (tante && valoreScelto == null) valoreScelto = adesso;
        scelto = v.id();
        AggiornaSelezione(righe);

        List<JComponent> l = new ArrayList<>();
        Pastiglia p = new Pastiglia();
        boolean questa = guardata.equals(adesso);
        p.Di(questa ? Stato(v, adesso) : "Non è quella scelta", (questa && v.Cambiata() ? SezioniUI.Colore.BLU : SezioniUI.Colore.GRIGIO).Da());
        l.add(SezioniUI.Fila(FlowLayout.LEFT, 0, p));
        l.add(Titolone(tante ? v.Scelta(guardata).nome() : v.nome(), 5f));
        Fonte fonte = Fonte(v, guardata);
        if (fonte != null && fonte.contraria()) l.add(Avviso(SezioniUI.Colore.ARANCIO, NON_CONFORME, fonte.testo()));
        Premi staking = v.id().equals("PDD_Staking") || v.id().equals(Principale_RT_Soglia.OPZIONE) ? StakingFinoAl2022(Principale.MappaCryptoWallet.values()) : null;
        boolean altroQuadro = staking != null && staking.quanti() > 0;
        if (altroQuadro && v.comando() == Comando.PREMIO) l.add(Avviso(SezioniUI.Colore.ARANCIO, "Fino al 2022 la regola è diversa", "Per quegli anni la Circolare 30/E, alle pagine 37 e 38, mette lo staking fra i redditi di capitale, nel quadro RL.\n"
                + "Il programma non compila quel quadro e lo conta nel T/RT.\nRiguarda " + Movimenti(staking.quanti()) + ", " + SezioniUI.ConSimbolo(staking.valore()) + " in tutto."));
        l.add(GUI_Dashboard.TestoACapo(tante ? v.Scelta(guardata).spiega() : v.spiega()));
        if (v.esempio() != null) {
            l.add(Grande("Esempio", 0f));
            l.add(GUI_Dashboard.TestoACapo(v.esempio().testo()));
            l.add(Tabellina(v.esempio().righe(), -1));
        }
        if (fonte != null && !fonte.contraria()) l.add(SezioniUI.Nota(fonte.testo()));
        if (altroQuadro && v.comando() != Comando.PREMIO) l.add(SezioniUI.Nota("Nel T/RT ci sono anche i tuoi premi di staking fino al 2022: con la verifica accesa, sotto la soglia valgono zero come il resto.\nLa Circolare 30/E, alle pagine 37 e 38, li mette invece fra i redditi di capitale, nel quadro RL."));
        if (v.comando() == Comando.PREMIO) UltimoPremio(l, v, adesso);
        if (v.id().equals(CASHBACK)) l.add(AnnoDelCashback(adesso));
        if (v.id().equals(DeduzioneCommissioni.OPZIONE) && !guardata.equals(DeduzioneCommissioni.MAI)) l.add(SezioniUI.Nota(CommissioniDedotte(DeduzioneCommissioni.Calcola(Principale.MappaCryptoWallet.values(), guardata))));
        if (v.DaPrima() && questa) l.add(SezioniUI.Nota("Un'installazione nuova parte da «" + v.Scelta(v.norma()).nome() + "».\nIl tuo archivio c'era già prima di questa scelta: resta com'era, e i numeri non cambiano da soli."));
        if (v.id().equals(DeduzioneCommissioni.OPZIONE_TRASFERIMENTI) && Attiva(v)) l.add(SezioniUI.Nota(CommissioniDeiTrasferimenti(DeduzioneCommissioni.Scelta())));
        if (v.id().equals(ScambiMultipli.OPZIONE)) l.add(SezioniUI.Nota(ScambiMultipli.Quanti()));
        if (v.id().equals(MODO_RW)) {
            l.add(Grande("Lo stesso anno nei quattro modi", 0f));
            l.add(new AnnoDiviso(Principale_ConfrontoRw.MODI.indexOf(guardata)));
            l.add(SezioniUI.Nota("Nell'esempio USDC è un E-Money token."));
        }
        List<JComponent> numeri = v.effetto().SiProva() && Attiva(v) ? Numeri(v, adesso, calcola) : v.id().equals(MODO_RW) ? Modi(guardata) : List.of(), quando = Dove(v);
        JComponent azione = Azione(v, adesso, guardata);
        if (azione != null) {
            if (numeri.isEmpty() || v.id().equals(MODO_RW)) l.add(azione);
            else (numeri = new ArrayList<>(numeri)).add(azione);
        }
        scelta.Mostra(9, l);
        effetto.Mostra(9, numeri);
        dove.Mostra(9, quando);
        presentate.Mostra(8, Presentate(Principale_OpzioniVista.Presentate(v.id(), archivio), () -> azioni.Apri(Principale_Menu.Voce.ARCHIVIO)));
        revalidate();
        repaint();
    }

    private JComponent Azione(Voce v, String adesso, String guardata) {
        if (fatta != null && fatta.voce.id().equals(v.id()) && guardata.equals(adesso)) return Pulsante("Rimetti com'era", "Annulla", false, this::Rimetti);
        if (!Attiva(v)) return Spento(v.id().equals(Principale_RT_Soglia.OPZIONE_CONTO_DERIVATI) ? "Conta solo con la verifica della soglia accesa." : v.id().equals(DeduzioneCommissioni.OPZIONE_TRASFERIMENTI) ? "Conta solo se scegli di dedurre le commissioni." : v.soglia() != null ? "Conta solo se sulla liquidità c'è l'IVAFE." : "Con il modo A questa scelta non serve.");
        String nuovo, testo;
        if (v.comando() == Comando.INTERRUTTORE) {
            nuovo = adesso.equals(SI) ? NO : SI;
            testo = adesso.equals(SI) ? "Spegni" : "Accendi";
        } else if (v.comando() == Comando.PREMIO) {
            nuovo = adesso.equals(SUBITO) ? ZERO : SUBITO;
            testo = adesso.equals(SUBITO) ? "Metti a costo zero" : "Fai contare subito";
        } else if (!guardata.equals(adesso)) {
            nuovo = guardata;
            testo = "Scegli questo";
        } else if (v.Cambiata()) {
            nuovo = v.norma();
            testo = "Torna alla scelta di norma";
        } else return null;
        Voce voce = v;
        String a = nuovo;
        JButton b = Pulsante(testo, "Conferma", v.comando() != Comando.UNA_FRA_TANTE || !guardata.equals(adesso), () -> {
            if (voce.comando() == Comando.UNA_FRA_TANTE) valoreScelto = a;
            Applica(voce, a);
        });
        b.setName("opzioni.azione");
        return b;
    }

    /** Come cambia la plusvalenza degli anni con le altre scelte, o con quella di prima se è appena cambiata. */
    private List<JComponent> Numeri(Voce v, String adesso, boolean calcola) {
        if (fatta != null && fatta.voce.id().equals(v.id()) && Valore(MANUALE).equals(NO)) return Confronto(List.of("Prima", "Adesso"), List.of(fatta.totaliPrima, fatta.totaliDopo));
        if (Principale.MappaCryptoWallet.isEmpty()) return List.of(Spento("Non ci sono ancora movimenti."));
        if (Valore(MANUALE).equals(SI) && Calcoli_PlusvalenzeNew.PassataNecessaria())
            return List.of(Spento("Le plusvalenze sono da ricalcolare.\nDopo «Ricalcola Plusvalenze», in Transazioni, qui vedi come cambiano gli anni."));
        //fra tante scelte si prova solo quella che si sta guardando: tutte insieme gli importi non starebbero nella colonna
        boolean tante = v.comando() == Comando.UNA_FRA_TANTE;
        if (tante && adesso.equals(valoreScelto)) return List.of(Spento("Con un clic su un'altra scelta vedi come cambierebbe la plusvalenza di ogni anno."));
        List<String> altre = tante ? List.of(valoreScelto) : v.comando() == Comando.INTERRUTTORE ? List.of(adesso.equals(SI) ? NO : SI) : v.scelte().stream().map(Scelta::valore).filter(x -> !x.equals(adesso)).toList();
        List<Supplier<TreeMap<String, BigDecimal>>> prova = new ArrayList<>();
        for (String x : altre) prova.add(() -> Calcoli_PlusvalenzeNew.Prova(Database(v.id(), x), null, () -> PerAnno(Principale.MappaCryptoWallet.values())));
        List<TreeMap<String, BigDecimal>> r;
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            r = prove.Fai(calcola, altre.stream().map(x -> v.id() + "=" + x + (x.equals(EURO) ? AnnoCashback() : "")).toList(), prova);
        } finally {
            setCursor(null);
        }
        if (r == null) return Prove.Chiedi(altre.size(), () -> MostraScelta(true));
        List<String> titoli = new ArrayList<>(List.of("Adesso"));
        for (String x : altre) titoli.add(NomeBreve(v, x));
        return Confronto(titoli, r);
    }

    private List<JComponent> Dove(Voce v) {
        if (v.id().equals(MODO_RW)) return List.of();
        return switch (v.effetto()) {
            case QUADRO_RT -> List.of(GUI_Dashboard.TestoACapo("Nel quadro T/RT degli anni fino al 2022, al prossimo calcolo.\nLe plusvalenze dei movimenti non cambiano."),
                    Pulsante("Apri Plusvalenze (T/RT)", "Documento", false, () -> azioni.Apri(Principale_Menu.Voce.PLUSVALENZE)));
            case RW -> List.of(GUI_Dashboard.TestoACapo("Nei valori e nel bollo del W/RW, al prossimo calcolo dell'anno."),
                    Pulsante("Apri Valori e bollo (W/RW)", "Documento", false, () -> azioni.Apri(Principale_Menu.Voce.VALORI_E_BOLLO)));
            case PREZZI -> List.of(GUI_Dashboard.TestoACapo("Nei prezzi scaricati da adesso in poi.\nQuelli già scritti nei movimenti restano come sono."));
            default -> List.of();
        };
    }

    private void UltimoPremio(List<JComponent> l, Voce v, String adesso) {
        Premi p = premi.get(v.id());
        if (p == null || p.ultimo() == null || Numero(p.ultimo()[15]).signum() <= 0) return;
        String[] u = p.ultimo();
        String e = SezioniUI.ConSimbolo(Numero(u[15])), zero = SezioniUI.ConSimbolo(BigDecimal.ZERO);
        l.add(Grande("L'ultimo che hai ricevuto", 0f));
        l.add(GUI_Dashboard.TestoACapo(Principale_RW_Vista.Quantita(u[13]) + " " + u[11] + " su " + Dichiarazioni.AccorciaIndirizzi(u[3]) + ", il " + FunzioniDate.DataItaliana(u[1].substring(0, 10)) + "."));
        List<String[]> righe = new ArrayList<>(List.of(new String[] {"", "Plusvalenza", "Costo di carico"}, new String[] {"Conta subito", e, e}, new String[] {"A costo zero", zero, zero}));
        if (v.id().equals(CASHBACK)) righe.add(new String[] {"Come euro", zero, e});
        l.add(Tabellina(righe, List.of(SUBITO, ZERO, EURO).indexOf(adesso) + 1));
    }

    private JComponent AnnoDelCashback(String adesso) {
        JComboBox<String> anno = new JComboBox<>();
        int scelto = AnnoCashback();
        for (int a = Math.min(2010, scelto); a <= Math.max(Year.now().getValue(), scelto); a++) anno.addItem("" + a);
        anno.setSelectedItem("" + scelto);
        anno.setName("opzioni.annoCashback");
        anno.setEnabled(adesso.equals(EURO));
        anno.addActionListener(e -> {
            int nuovo = Integer.parseInt((String) anno.getSelectedItem());
            if (nuovo == AnnoCashback()) return;
            fatta = null;
            ConAttesa(() -> azioni.AnnoCashback(nuovo));
            Tutto(null);
        });
        JPanel riga = SezioniUI.Fila(FlowLayout.LEFT, 8, new JLabel("«Come euro» a partire dal"), anno);
        riga.setBorder(BorderFactory.createEmptyBorder(0, -8, 0, 0));
        if (!adesso.equals(EURO) || scelto <= 2010) return riga;
        return MascheraUI.Colonna(4, riga, SezioniUI.Nota("Prima del " + scelto + " vale la scelta che c'era: " + (SI.equalsIgnoreCase(DatabaseH2.Pers_Opzioni_Leggi(CASHBACK, SI)) ? "conta subito." : "a costo zero.")));
    }

    // ------------------------------------------------------------------------------------------------ i quattro modi del W/RW

    private List<JComponent> Modi(String guardata) {
        List<JComponent> l = new ArrayList<>();
        String anno = (String) annoConfronto.getSelectedItem();
        boolean pronti = modi != null && annoDeiModi.equals(anno) && passataDeiModi == Calcoli_PlusvalenzeNew.Passate() && cambiDeiModi == DatabaseH2.CambiGruppi();
        if (pronti) {
            List<String[]> righe = new ArrayList<>(List.<String[]>of(new String[] {"Modo", "Val. iniziale", "Val. finale", "Bollo"}));
            for (Modo m : modi) righe.add(new String[] {m.lettera(), SezioniUI.ConSimbolo(m.iniziale()), SezioniUI.ConSimbolo(m.finale()), SezioniUI.ConSimbolo(m.bollo())});
            l.add(Tabellina(righe, Principale_ConfrontoRw.MODI.indexOf(Valore(MODO_RW)) + 1));
            int errori = modi.stream().mapToInt(Modo::errori).max().orElse(0);
            l.add(SezioniUI.Nota("Somma dei righi cripto del " + anno + ", con le altre scelte di questa pagina." + (errori == 0 ? "" : "\nCi sono righi con movimenti da correggere: i valori non sono completi.")));
        } else l.add(GUI_Dashboard.TestoACapo("Il programma può calcolare un anno nei quattro modi e mostrare valori e bollo uno accanto all'altro.\nLa tua scelta non cambia."));
        JButton b = Pulsante(pronti ? "Ricalcola" : "Confronta i quattro modi", "Calcolatrice", false, () -> {
            List<Modo> m = azioni.ConfrontaModi(anno);
            if (m != null) {
                modi = m;
                annoDeiModi = anno;
                passataDeiModi = Calcoli_PlusvalenzeNew.Passate();
                cambiDeiModi = DatabaseH2.CambiGruppi();
            }
            MostraScelta(false);
        });
        b.setName("opzioni.confronta");
        //con i caratteri grandi il pulsante sta sotto l'anno
        if (b.getFont().getSize() > 14) {
            l.add(annoConfronto);
            l.add(b);
            return l;
        }
        JPanel riga = Bordo(8, 0);
        riga.add(annoConfronto, BorderLayout.WEST);
        riga.add(b, BorderLayout.CENTER);
        l.add(riga);
        return l;
    }

    /** Lo stesso anno d'esempio diviso in righi nei quattro modi: BTC cambiati in ETH, poi in un E-Money token, poi in euro. */
    static final class AnnoDiviso extends JComponent {
        private static final long serialVersionUID = 1L;
        private static final int RIGA = 30, CIMA = 34;
        private static final int[] GIORNI = {130, 220, 290};
        static final int[][] TAGLI = {{0, 365}, {0, 290}, {0, 220, 290}, {0, 130, 220, 290}};
        private static final String[][] NOMI = {{"BTC", "in ETH"}, {"ETH", "in USDC"}, {"USDC", "in euro"}};
        private final int scelto;

        AnnoDiviso(int scelto) {
            this.scelto = scelto;
            setPreferredSize(new Dimension(200, CIMA + 4 * RIGA));
            setMinimumSize(new Dimension(160, CIMA + 4 * RIGA));
            setFont(MascheraUI.EtichettaPiccola("").getFont());
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setFont(getFont());
            FontMetrics m = g.getFontMetrics();
            int sx = 22, w = getWidth() - sx - 2;
            g.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[] {3f, 3f}, 0f));
            for (int i = 0; i < GIORNI.length; i++) {
                int x = sx + w * GIORNI[i] / 365;
                g.setColor(MascheraUI.ColoreBordo());
                g.drawLine(x, CIMA - 4, x, CIMA + 4 * RIGA - 6);
                g.setColor(MascheraUI.ColoreSecondario());
                for (int k = 0; k < 2; k++) g.drawString(NOMI[i][k], x - m.stringWidth(NOMI[i][k]) / 2, 11 + k * 13);
            }
            Color blu = Interruttore.Blu(), testo = Testo();
            for (int r = 0; r < TAGLI.length; r++) {
                int y = CIMA + r * RIGA;
                g.setFont(getFont().deriveFont(r == scelto ? Font.BOLD : Font.PLAIN));
                g.setColor(r == scelto ? testo : MascheraUI.ColoreSecondario());
                g.drawString(Principale_ConfrontoRw.MODI.get(r), 4, y + 15);
                for (int k = 0; k + 1 < TAGLI[r].length; k++) {
                    int x1 = sx + w * TAGLI[r][k] / 365 + (k > 0 ? 2 : 0), x2 = sx + w * TAGLI[r][k + 1] / 365 - (k + 2 < TAGLI[r].length ? 1 : 0);
                    g.setColor(r == scelto ? blu : Misto(MascheraUI.ColoreScheda(), blu, 0.68));
                    g.fillRoundRect(x1, y, x2 - x1, 21, 6, 6);
                    g.setColor(r == scelto ? Color.WHITE : testo);
                    String t = "rigo " + (k + 1);
                    if (m.stringWidth(t) + 6 < x2 - x1) g.drawString(t, x1 + (x2 - x1 - m.stringWidth(t)) / 2, y + 15);
                }
            }
            g.dispose();
        }
    }

    // ------------------------------------------------------------------------------------------------ Vai a

    @Override
    public List<Principale_Menu.Opzione> Opzioni(Principale_Menu.Voce pagina) {
        List<Principale_Menu.Opzione> l = new ArrayList<>();
        for (Voce v : Voci(this.pagina)) {
            if (!Visibile(v)) continue;
            String parole = v.sotto() + " " + v.parole();
            if (v.comando() != Comando.UNA_FRA_TANTE) l.add(new Principale_Menu.Opzione(pagina, v.comando() == Comando.PREMIO ? v.nome() + ", quando genera plusvalenza" : v.nome(), parole, (Runnable) () -> Mostra(v.id(), null)));
            //«Mai» e «Sempre» da soli non direbbero di che cosa
            else for (Scelta s : v.scelte()) l.add(new Principale_Menu.Opzione(pagina, v.id().equals(DeduzioneCommissioni.OPZIONE) ? v.nome() + ": " + s.nome().toLowerCase() : s.nome(), v.nome() + " " + s.sotto() + " " + parole, (Runnable) () -> Mostra(v.id(), s.valore())));
        }
        return l;
    }

    /** Porta a video una voce, togliendo i filtri che la nasconderebbero. */
    void Mostra(String id, String valore) {
        tutte.setSelected(true);
        if (!cerca.getText().isEmpty()) cerca.setText("");
        scelto = id;
        valoreScelto = valore;
        Tutto(null);
        //la pagina è a video solo dopo gli eventi già in coda (SchedeAdattabili)
        SwingUtilities.invokeLater(() -> SwingUtilities.invokeLater(() -> {
            for (AbstractButton b : Comandi(id)) {
                if (valore != null && !b.getName().endsWith("." + valore)) continue;
                JComponent r = (JComponent) SwingUtilities.getAncestorOfClass(Riga.class, b);
                if (r != null) r.scrollRectToVisible(new java.awt.Rectangle(0, 0, r.getWidth(), r.getHeight()));
                b.requestFocusInWindow();
                break;
            }
        }));
    }
}
