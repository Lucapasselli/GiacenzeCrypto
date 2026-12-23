package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Rectangle;
import java.awt.Window;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.Scrollable;
import javax.swing.SwingUtilities;

/**
 * La base delle schede di Dichiarazioni a sezioni che si aprono e si chiudono (22/12/2026): il titolo con <i>Aggiorna</i>, <i>Apri tutto</i>,
 * <i>Chiudi tutto</i> e <i>Guida</i>, l'elenco che scorre e il ricordo di quali sezioni l'utente ha aperto. Le sezioni sono nuove a ogni
 * lettura ({@link #Ricarica}), e la scheda si rilegge ogni volta che diventa visibile, perché le dichiarazioni si archiviano altrove.
 */
abstract class PannelloASezioni extends JPanel {

    private static final long serialVersionUID = 1L;

    private final JPanel Elenco = new JPanel();
    /**
     * Le sezioni aperte o chiuse dall'utente, per chiave: restano come sono quando la scheda si rilegge. Una sezione che l'utente non ha mai
     * toccato prende il suo stato di partenza.
     */
    private final Map<String, Boolean> Aperte = new HashMap<>();
    /** Le sezioni dell'ultima lettura, per chiave. */
    private final Map<String, SezioneEspandibile> PerChiave = new HashMap<>();
    /** La sezione da portare a vista alla prossima lettura, {@code null} se nessuna. */
    private String DaMostrare;
    /** La data della valutazione: oggi, salvo nelle prove. */
    private Supplier<LocalDate> Oggi = LocalDate::now;

    /**
     * @param manuale             la pagina di {@link DocumentiAiuto} aperta da <i>Guida</i>
     * @param suggerimentoAggiorna che cosa rilegge <i>Aggiorna</i>
     */
    PannelloASezioni(String titolo, String manuale, String suggerimentoAggiorna) {
        setLayout(new BorderLayout(0, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        JButton Aggiorna = SezioniUI.Bottone("Aggiorna", "Aggiorna", suggerimentoAggiorna);
        JButton ApriTutto = SezioniUI.Bottone("Apri tutto", "FrecciaGiu", "Apre tutte le sezioni");
        JButton ChiudiTutto = SezioniUI.Bottone("Chiudi tutto", "FrecciaSu", "Chiude tutte le sezioni, restano a vista solo i dati principali");
        JButton Guida = SezioniUI.Bottone("Guida", "Libro", "Apre il manuale di questa scheda");
        JPanel Nord = new JPanel(new BorderLayout(8, 0));
        Nord.add(SezioniUI.Grassetto(titolo, 4f), BorderLayout.WEST);
        Nord.add(SezioniUI.Fila(FlowLayout.RIGHT, 8, Aggiorna, ApriTutto, ChiudiTutto, Guida), BorderLayout.EAST);
        add(Nord, BorderLayout.NORTH);

        Elenco.setLayout(new BoxLayout(Elenco, BoxLayout.Y_AXIS));
        JPanel Contenitore = new LargoComeLaFinestra();
        Contenitore.add(Elenco, BorderLayout.NORTH);
        JScrollPane Scorri = new JScrollPane(Contenitore);
        Scorri.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        Scorri.setBorder(null);
        Scorri.getVerticalScrollBar().setUnitIncrement(16);
        add(Scorri, BorderLayout.CENTER);

        Aggiorna.addActionListener(e -> {
            PrimaDiAggiornare();
            Ricarica();
        });
        ApriTutto.addActionListener(e -> ApriOChiudiTutto(true));
        ChiudiTutto.addActionListener(e -> ApriOChiudiTutto(false));
        Guida.addActionListener(e -> DocumentiAiuto.Apri(manuale));
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) {
                PrimaDiMostrare();
                Ricarica();
            }
        });
        Icone.AdattaIconeAlTema(this);
    }

    /** Aggiunge le sezioni con {@link #Aggiungi}, leggendo i dati di adesso. */
    protected abstract void Costruisci();

    /** Che cosa dimenticare quando l'utente preme <i>Aggiorna</i>, prima della rilettura. */
    protected void PrimaDiAggiornare() {
    }

    /** Che cosa dimenticare quando la scheda torna visibile, prima della rilettura. */
    protected void PrimaDiMostrare() {
    }

    /** Rilegge tutto e ricostruisce le sezioni. */
    public final void Ricarica() {
        Elenco.removeAll();
        PerChiave.clear();
        Costruisci();
        //le sezioni sono nuove a ogni lettura: le icone vanno adattate al tema ogni volta
        Icone.AdattaIconeAlTema(Elenco);
        Elenco.revalidate();
        Elenco.repaint();
        if (DaMostrare != null && isShowing()) {
            SezioneEspandibile s = PerChiave.get(DaMostrare);
            DaMostrare = null;
            //dopo la disposizione: prima le sezioni non hanno ancora una posizione
            if (s != null) SwingUtilities.invokeLater(() -> MostraDallAlto(s));
        }
    }

    /** Porta a vista la sezione partendo dall'intestazione: di una più alta della finestra si vede l'inizio, non il mezzo. */
    private static void MostraDallAlto(SezioneEspandibile s) {
        java.awt.Container vista = SwingUtilities.getAncestorOfClass(javax.swing.JViewport.class, s);
        int alta = vista == null ? s.getHeight() : Math.min(s.getHeight(), vista.getHeight());
        s.scrollRectToVisible(new Rectangle(0, 0, s.getWidth(), Math.max(1, alta)));
    }

    /** Un componente nell'elenco, con lo spazio sopra se non è il primo. */
    protected final void Aggiungi(JComponent c) {
        if (Elenco.getComponentCount() > 0) Elenco.add(Box.createVerticalStrut(8));
        c.setAlignmentX(LEFT_ALIGNMENT);
        Elenco.add(c);
    }

    /** Una sezione che ricorda se l'utente l'ha aperta o chiusa. */
    protected final SezioneEspandibile Sezione(String chiave, JComponent sinistra, JComponent destra, JComponent corpo, boolean apertaDiPartenza) {
        SezioneEspandibile s = new SezioneEspandibile(sinistra, destra, corpo, Aperte.getOrDefault(chiave, apertaDiPartenza), a -> Aperte.put(chiave, a));
        PerChiave.put(chiave, s);
        return s;
    }

    /**
     * Lascia aperta una sezione su cui si sta lavorando: senza, una sezione aperta perché aveva qualcosa da fare si chiuderebbe da sola
     * appena la cosa è fatta.
     */
    protected final void TieniComE(String chiave) {
        SezioneEspandibile s = PerChiave.get(chiave);
        if (s != null) Aperte.putIfAbsent(chiave, s.Aperta());
    }

    /** Apre una sezione e la porta a vista, subito o quando la scheda diventa visibile. */
    protected final void Mostra(String chiave) {
        Aperte.put(chiave, true);
        DaMostrare = chiave;
        if (isShowing()) Ricarica();
    }

    private void ApriOChiudiTutto(boolean aperte) {
        for (SezioneEspandibile s : Sezioni()) s.ImpostaAperta(aperte);
    }

    /** @return le sezioni mostrate adesso, dall'alto: serve alle prove */
    final List<SezioneEspandibile> Sezioni() {
        List<SezioneEspandibile> out = new ArrayList<>();
        for (Component c : Elenco.getComponents()) if (c instanceof SezioneEspandibile s) out.add(s);
        return out;
    }

    /** @return la sezione con quella chiave, {@code null} se non c'è: serve alle prove */
    final SezioneEspandibile SezioneDi(String chiave) {
        return PerChiave.get(chiave);
    }

    protected final Window Proprietario() {
        return SwingUtilities.getWindowAncestor(this);
    }

    /** @return il giorno della valutazione */
    protected final LocalDate Oggi() {
        return Oggi.get();
    }

    /** Fissa la data della valutazione al posto di quella di oggi: serve ai test e alle prove. */
    final void ImpostaOggi(LocalDate data) {
        Oggi = () -> data;
    }

    /**
     * Il contenitore dentro lo scorrimento: largo quanto la finestra, così i testi lunghi vanno a capo invece di allargare la pagina e
     * far comparire la barra orizzontale.
     */
    private static final class LargoComeLaFinestra extends JPanel implements Scrollable {

        private static final long serialVersionUID = 1L;

        LargoComeLaFinestra() {
            super(new BorderLayout());
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle r, int orientamento, int direzione) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle r, int orientamento, int direzione) {
            return Math.max(16, r.height - 32);
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }
}
