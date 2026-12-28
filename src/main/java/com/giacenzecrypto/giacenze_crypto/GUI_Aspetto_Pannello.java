package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.PulizieUI.*;
import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import com.giacenzecrypto.giacenze_crypto.Principale_AspettoVista.Grandezza;
import com.giacenzecrypto.giacenze_crypto.Principale_AspettoVista.Tema;
import com.giacenzecrypto.giacenze_crypto.SezioniUI.Colore;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.HierarchyEvent;
import java.awt.geom.RoundRectangle2D;
import java.io.File;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

/**
 * La pagina <i>Aspetto e programma</i> di Opzioni, scritta a mano (27/12/2026): prima erano <i>Temi</i> e una parte di <i>Varie</i>. Tema, grandezza dei caratteri, aggiornamenti, log e
 * documenti da leggere. Testi e regole sono in {@link Principale_AspettoVista}.
 *
 * <p>Il tema e i caratteri si scrivono subito e valgono dal prossimo avvio: cambiarli a finestra aperta lascerebbe icone, righe e sfondi a metà.</p>
 */
final class GUI_Aspetto_Pannello extends JPanel implements Principale_Menu.ConOpzioni {

    private static final long serialVersionUID = 1L;

    /** Quello che la pagina chiede alla finestra principale. */
    interface Azioni {
        /** Chiude e riapre il programma, chiedendo prima se salvare. */
        void Riavvia();

        void VerificaServizi();

        void InviaSegnalazione();
    }

    private final transient Azioni azioni;
    /** Il controllo degli aggiornamenti: nei test non esce in rete. */
    private final transient Supplier<Aggiornamenti.Risultato> controllo;
    private final String temaInUso;
    private final int corpoInUso;

    private final JButton riavvia = SezioniUI.Bottone("Riavvia adesso", "Aggiorna", null);
    private final transient Striscia striscia = new Striscia(Colore.BLU, riavvia);
    private final List<JRadioButton> temi = new ArrayList<>();
    private final List<JPanel> riquadriTemi = new ArrayList<>();
    private final JToggleButton[] caratteri = Principale_AspettoVista.CARATTERI.stream().map(g -> new JToggleButton(g.nome())).toArray(JToggleButton[]::new);
    private final JToggleButton[] canali = {new JToggleButton("Solo stabili"), new JToggleButton("Anche beta")};
    private final JTextArea esito = OpzioniUI.Spento(" "), notaCaratteri = OpzioniUI.Spento(" ");
    private final JButton controlla = SezioniUI.Bottone("Controlla adesso", "Aggiorna", null), vedi = SezioniUI.Bottone("Vedi l'aggiornamento", "FrecciaSotto", null);
    private final Interruttore allAvvio = new Interruttore("Controlla all'avvio", true), logReti = new Interruttore("Scrivi le risposte delle reti", false),
            logPrezzi = new Interruttore("Scrivi le risposte dei prezzi", false);
    private final JLabel peso = new JLabel(" ");
    private transient SwingWorker<Aggiornamenti.Risultato, Void> lavoro;

    /** @param corpoInUso la grandezza dei caratteri con cui il programma è partito */
    GUI_Aspetto_Pannello(String temaInUso, int corpoInUso, Azioni azioni) {
        this(temaInUso, corpoInUso, azioni, () -> Aggiornamenti.Controlla(Aggiornamenti.CanaleScelto(), false));
    }

    GUI_Aspetto_Pannello(String temaInUso, int corpoInUso, Azioni azioni, Supplier<Aggiornamenti.Risultato> controllo) {
        this.temaInUso = temaInUso;
        this.corpoInUso = corpoInUso;
        this.azioni = azioni;
        this.controllo = controllo;
        riavvia.addActionListener(e -> azioni.Riavvia());
        controlla.addActionListener(e -> Controlla());
        vedi.addActionListener(e -> GUI_Aggiornamento.Mostra(Finestra()));
        allAvvio.addActionListener(e -> Aggiornamenti.ScriviControllaAllAvvio(allAvvio.isSelected()));
        logReti.addActionListener(e -> {
            VarCondivise.LogJsonDefi = logReti.isSelected();
            DatabaseH2.Pers_Opzioni_Scrivi("LogJsonDefi", VarCondivise.LogJsonDefi ? "SI" : "NO");
        });
        logPrezzi.addActionListener(e -> {
            VarCondivise.LogJsonPrezzi = logPrezzi.isSelected();
            DatabaseH2.Pers_Opzioni_Scrivi("LogJsonPrezzi", VarCondivise.LogJsonPrezzi ? "SI" : "NO");
        });
        setLayout(new BorderLayout(0, 10));
        setBorder(BorderFactory.createEmptyBorder(14, 18, 12, 18));
        JPanel alto = new JPanel(new Pila(10));
        alto.setOpaque(false);
        alto.add(TestataPagina("Aspetto e programma", "Come si vede il programma, gli aggiornamenti e che cosa fare se qualcosa non va.",
                DiTesta("Guida", "Libro", "Apre il manuale di questa pagina", () -> DocumentiAiuto.Apri(DocumentiAiuto.ASPETTO_PROGRAMMA))));
        alto.add(striscia);
        add(alto, BorderLayout.NORTH);
        add(Centro(), BorderLayout.CENTER);
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) Aggiorna();
        });
        Icone.AdattaIconeAlTema(this);
    }

    private Window Finestra() {
        return SwingUtilities.getWindowAncestor(this);
    }

    // ------------------------------------------------------------------------------------------------ costruzione

    private JPanel Centro() {
        JPanel sinistra = new JPanel(new Pila(10)), tre = new JPanel(new GridLayout(1, 0, 10, 0)), destra = new JPanel(new Pila(10));
        for (JPanel p : new JPanel[] {sinistra, tre, destra}) p.setOpaque(false);
        ButtonGroup g = new ButtonGroup();
        for (Tema t : Principale_AspettoVista.TEMI) {
            JRadioButton b = new JRadioButton();
            b.addActionListener(e -> ScegliTema(t));
            g.add(b);
            temi.add(b);
            JPanel dentro = Bordo(0, 8), q = Riquadro(dentro, 9);
            Disegno d = new Disegno(t);
            d.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mousePressed(java.awt.event.MouseEvent e) {
                    b.doClick(0);
                }
            });
            dentro.add(d, BorderLayout.CENTER);
            dentro.add(Scelta(b, t.nome(), t.spiega(), null), BorderLayout.SOUTH);
            riquadriTemi.add(q);
            tre.add(q);
        }
        JPanel conTitolo = Bordo(0, 6);
        conTitolo.add(Grande("Tema", 1f), BorderLayout.NORTH);
        conTitolo.add(tre, BorderLayout.CENTER);
        sinistra.add(conTitolo);
        sinistra.add(new DueRiquadri(MascheraUI.Scheda("Grandezza dei caratteri", Caratteri(), null), MascheraUI.Scheda("Aggiornamenti", Aggiornamenti_(), null)));
        destra.add(MascheraUI.Scheda("Se qualcosa non va", InPila(9, OpzioniUI.Pulsante("Verifica i servizi", "Cerca", false, azioni::VerificaServizi),
                OpzioniUI.Spento("Prova prezzi, reti, exchange e aggiornamenti, e dice che cosa non risponde."), OpzioniUI.Pulsante("Invia una segnalazione", "Invia", false, azioni::InviaSegnalazione),
                OpzioniUI.Spento("Rileggi il log senza dati personali e lo mandi all'autore.")), null));
        destra.add(MascheraUI.Scheda("Log per l'assistenza", InPila(10, new DueEstremi(SezioniUI.Fila(FlowLayout.LEFT, 0, new JLabel("Spazio occupato")), SezioniUI.Fila(FlowLayout.RIGHT, 0, peso)),
                ConInterruttore(logReti, "Risposte delle reti", "Quando importi un wallet DeFi"), ConInterruttore(logPrezzi, "Risposte dei prezzi", "Quando cerca un prezzo"),
                OpzioniUI.Spento("Accendile solo se te lo chiede l'autore: il log cresce in fretta.")), null));
        destra.add(MascheraUI.Scheda("Da leggere", Affianco(OpzioniUI.Pulsante("Avvertenze", "Attenzione", false, () -> DocumentiAiuto.Apri(DocumentiAiuto.AVVERTENZE_PROBLEMI_NOTI)),
                OpzioniUI.Pulsante("Disclaimer", "Info", false, () -> DocumentiAiuto.Apri(DocumentiAiuto.DISCLAIMER))), null));
        JPanel pieno = Bordo(14, 0);
        pieno.add(ImportUI.Scorri(sinistra), BorderLayout.CENTER);
        JScrollPane s = ColonnaDestra(this, destra);
        pieno.add(s, BorderLayout.EAST);
        return pieno;
    }

    /** Affiancati e alti uguali finché ci stanno, poi uno sotto l'altro, ognuno alto quanto serve. */
    private static final class DueRiquadri extends JPanel {
        private static final long serialVersionUID = 1L;
        private static final int MINIMA = 690;

        DueRiquadri(JComponent a, JComponent b) {
            super(new GridLayout(1, 0, 10, 0));
            setOpaque(false);
            add(a);
            add(b);
        }

        @Override
        public void setBounds(int x, int y, int w, int h) {
            super.setBounds(x, y, w, h);
            boolean larga = w >= MINIMA * Math.max(12, getFont().getSize()) / 12;
            if (w > 0 && larga != getLayout() instanceof GridLayout) {
                setLayout(larga ? new GridLayout(1, 0, 10, 0) : new Pila(10));
                //l'altezza è cambiata: la pagina si rifà una volta, fuori da questa disposizione
                SwingUtilities.invokeLater(this::revalidate);
            }
        }
    }

    private static JPanel InPila(int distanza, JComponent... c) {
        JPanel p = new JPanel(new Pila(distanza));
        p.setOpaque(false);
        for (JComponent x : c) p.add(x);
        return p;
    }

    private static JPanel ConInterruttore(Interruttore i, String nome, String spiega) {
        JPanel p = Bordo(10, 0), sx = Bordo(0, 0);
        sx.add(i, BorderLayout.NORTH);
        p.add(sx, BorderLayout.WEST);
        p.add(InPila(1, OpzioniUI.Titolone(nome, 0f), OpzioniUI.Spento(spiega)), BorderLayout.CENTER);
        return p;
    }

    private JPanel Caratteri() {
        JPanel prova = new JPanel(new GridLayout(1, 0, 10, 0));
        prova.setOpaque(false);
        for (Grandezza g : Principale_AspettoVista.CARATTERI) {
            JLabel n = new JLabel("1.234,56 €");
            n.setFont(n.getFont().deriveFont((float) g.corpo()));
            n.setVerticalAlignment(JLabel.BOTTOM);
            prova.add(InPila(2, n, MascheraUI.EtichettaPiccola(g.nome())));
        }
        return InPila(9, SezioniUI.Fila(FlowLayout.LEFT, 0, Selettore(caratteri, i -> {
            DatabaseH2.Opzioni_Scrivi(Principale_AspettoVista.OPZIONE_CARATTERI, String.valueOf(Principale_AspettoVista.CARATTERI.get(i).corpo()));
            DaRiavviare();
        })), prova, notaCaratteri);
    }

    private JPanel Aggiornamenti_() {
        JButton novita = SezioniUI.Bottone("Novità", "Info", "Che cosa è cambiato nelle ultime versioni");
        novita.addActionListener(e -> GUI_NovitaVersione.Mostra(Finestra()));
        JPanel pulsanti = SezioniUI.FilaACapo(6, vedi, controlla, novita);
        JPanel versione = InPila(2, OpzioniUI.Titolone("Versione " + VarStatiche.Versione, 2f), esito);
        //nell'edizione dello Store non c'è niente da scegliere
        if (!Aggiornamenti.Abilitati()) {
            controlla.setVisible(false);
            return InPila(10, versione, pulsanti);
        }
        return InPila(10, versione, pulsanti, MascheraUI.Campo("Quali versioni ti propone", SezioniUI.Fila(FlowLayout.LEFT, 0, Selettore(canali, i -> {
            Aggiornamenti.ScriviCanale(i == 1 ? Aggiornamenti.Canale.BETA : Aggiornamenti.Canale.STABILE);
            Controlla();
        }))), OpzioniUI.Spento("Le beta escono prima, per provare le novità, e possono avere errori.\nTornando alle sole stabili resti su questa finché non ne esce una più recente."),
                ConInterruttore(allAvvio, "Controlla all'avvio", "Il programma avvisa e basta: scarica solo quando lo dici tu."));
    }

    // ------------------------------------------------------------------------------------------------ riempimento

    /** Rilegge tutto. Da chiamare quando la pagina si apre. */
    void Aggiorna() {
        for (int i = 0; i < caratteri.length; i++) {
            caratteri[i].setSelected(Principale_AspettoVista.CARATTERI.get(i).corpo() == Principale_AspettoVista.CaratteriScelti());
            caratteri[i].setEnabled(!Giacenze_Crypto.CaratteriDaComando);
        }
        notaCaratteri.setText(Giacenze_Crypto.CaratteriDaComando ? "Il programma è partito con --fontSize, che vale più di questa scelta." : "Con Molto grandi, su uno schermo piccolo, qualche colonna delle tabelle si accorcia.");
        canali[Aggiornamenti.CanaleScelto() == Aggiornamenti.Canale.BETA ? 1 : 0].setSelected(true);
        allAvvio.setSelected(Aggiornamenti.ControllaAllAvvio());
        logReti.setSelected(VarCondivise.LogJsonDefi);
        logPrezzi.setSelected(VarCondivise.LogJsonPrezzi);
        peso.setText(Backup_Restore.DimensioneLeggibile(Principale_AspettoVista.PesoLog(new File(VarStatiche.getCartellaProfilo()))));
        Esito();
        DaRiavviare();
    }

    private void ScegliTema(Tema t) {
        DatabaseH2.Opzioni_Scrivi(Principale_AspettoVista.OPZIONE_TEMA, t.nome());
        DaRiavviare();
    }

    /** La striscia dice che manca solo il riavvio, e sparisce tornando alla scelta di adesso. */
    private void DaRiavviare() {
        String scelto = Principale_AspettoVista.TemaScelto();
        for (int i = 0; i < temi.size(); i++) {
            boolean si = Principale_AspettoVista.TEMI.get(i).nome().equals(scelto);
            temi.get(i).setSelected(si);
            riquadriTemi.get(i).setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(si ? Accento() : MascheraUI.ColoreBordo(), si ? 2 : 1), BorderFactory.createEmptyBorder(si ? 8 : 9, si ? 8 : 9, si ? 8 : 9, si ? 8 : 9)));
        }
        boolean tema = !scelto.equalsIgnoreCase(temaInUso), corpo = !Giacenze_Crypto.CaratteriDaComando && Principale_AspettoVista.CaratteriScelti() != corpoInUso;
        riavvia.setVisible(RiavvioProgramma.Disponibile());
        striscia.Mostra(!tema && !corpo ? "" : (tema && corpo ? "Il tema e i caratteri cambiano" : tema ? "Il tema cambia" : "I caratteri cambiano") + " al prossimo avvio",
                RiavvioProgramma.Disponibile() ? "Se ci sono movimenti non salvati, prima di chiudere il programma lo chiede." : "Chiudi il programma e riaprilo.");
    }

    private void Esito() {
        Aggiornamenti.Risultato r = Aggiornamenti.UltimoRisultato();
        esito.setText(lavoro != null ? "Sto controllando" : Principale_AspettoVista.Aggiornamento(r, Aggiornamenti.UltimoControllo(), LocalDate.now()));
        vedi.setVisible(lavoro == null && r != null && r.Stato() == Aggiornamenti.Stato.DISPONIBILE);
        controlla.setEnabled(lavoro == null);
        revalidate();
    }

    private void Controlla() {
        if (lavoro != null) return;
        lavoro = new SwingWorker<>() {
            @Override
            protected Aggiornamenti.Risultato doInBackground() {
                return controllo.get();
            }

            @Override
            protected void done() {
                lavoro = null;
                try {
                    get();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (java.util.concurrent.ExecutionException e) {
                    LoggerGC.ScriviErrore(e.getCause());
                }
                Esito();
            }
        };
        Esito();
        lavoro.execute();
    }

    // ------------------------------------------------------------------------------------------------ il disegno di un tema

    /** Una finestra in piccolo con i colori del tema. */
    private static final class Disegno extends JComponent {
        private static final long serialVersionUID = 1L;
        private final Color fondo, menu, carta, testo, scelta, riga;

        Disegno(Tema t) {
            int[] c = t.colori();
            fondo = new Color(c[0]);
            menu = new Color(c[1]);
            carta = new Color(c[2]);
            testo = new Color(c[3]);
            scelta = new Color(c[4]);
            riga = new Color(c[5]);
            setPreferredSize(new Dimension(180, 120));
            setMinimumSize(new Dimension(120, 100));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight(), m = w / 4, c = Math.max(10, (w - m - 40) / 3);
            java.awt.Shape tutto = g.getClip();
            g.clip(new RoundRectangle2D.Double(0, 0, w, h, 10, 10));
            g.setColor(fondo);
            g.fillRect(0, 0, w, h);
            g.setColor(menu);
            g.fillRect(0, 0, m, h);
            for (int i = 0; i < 5; i++) {
                g.setColor(i == 1 ? scelta : Misto(menu, testo, 0.35));
                g.fillRoundRect(10, 14 + i * 17, Math.max(6, m - 24 - i % 2 * 8), 5, 5, 5);
            }
            for (int i = 0; i < 3; i++) {
                g.setColor(carta);
                g.fillRoundRect(m + 10 + i * (c + 10), 12, c, 28, 6, 6);
                g.setColor(i == 0 ? scelta : testo);
                g.fillRoundRect(m + 16 + i * (c + 10), 24, c / 2, 6, 4, 4);
            }
            g.setColor(carta);
            g.fillRoundRect(m + 10, 50, w - m - 20, h - 62, 6, 6);
            for (int i = 0; i < 4 && 66 + i * 14 < h; i++) {
                if (i % 2 == 1) {
                    g.setColor(riga);
                    g.fillRect(m + 10, 52 + i * 14, w - m - 20, 14);
                }
                g.setColor(testo);
                g.fillRoundRect(m + 18, 57 + i * 14, 34 + i % 3 * 12, 4, 4, 4);
                g.fillRoundRect(w - 54, 57 + i * 14, 30, 4, 4, 4);
            }
            g.setClip(tutto);
            g.setColor(MascheraUI.ColoreBordo());
            g.drawRoundRect(0, 0, w - 1, h - 1, 10, 10);
            g.dispose();
        }
    }

    // ------------------------------------------------------------------------------------------------ Vai a, prove

    @Override
    public List<Principale_Menu.Opzione> Opzioni(Principale_Menu.Voce pagina) {
        List<Principale_Menu.Opzione> l = new ArrayList<>();
        String[][] v = {{"Tema scuro, chiaro o blu", "usa tema colori sfondo notte"}, {"Grandezza dei caratteri", "font ingrandire testo piccolo grande dimensione"}, {"Controlla gli aggiornamenti", "nuova versione beta stabile canale scarica novità"},
            {"Verifica i servizi", "disponibilità diagnosi rete internet non funziona"}, {"Invia una segnalazione", "invia log all'autore errore problema assistenza"},
            {"Scrivi nel log le risposte dei servizi", "json defi prezzi debug"}, {"Avvertenze e problemi noti", "disclaimer documentazione"}};
        for (String[] x : v) l.add(new Principale_Menu.Opzione(pagina, x[0], x[1], (Runnable) () -> { }));
        return l;
    }

    /** Per i test e le prove. */
    List<JRadioButton> Temi_() {
        return temi;
    }

    JToggleButton[] Caratteri_() {
        return caratteri;
    }

    JToggleButton[] Canali_() {
        return canali;
    }

    List<Interruttore> Interruttori_() {
        return List.of(allAvvio, logReti, logPrezzi);
    }

    Striscia Striscia_() {
        return striscia;
    }

    JTextArea Esito_() {
        return esito;
    }

    JButton Controlla_() {
        return controlla;
    }
}
