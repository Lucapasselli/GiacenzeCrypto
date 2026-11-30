package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Rectangle;
import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JViewport;
import javax.swing.Scrollable;

/**
 * Le schede della finestra principale su una finestra piccola. Le pagine fatte con il .form hanno righe di pulsanti e colonne a
 * larghezza fissa: sotto quel minimo il layout le disegnava oltre il bordo e la parte tagliata non si raggiungeva in nessun modo.
 * {@link #Avvolgi} mette ogni pagina in uno scorrimento che non cambia niente finché la finestra è più grande del minimo della
 * pagina (la pagina si allarga e si restringe come prima) e mostra le barre solo sotto quel minimo.
 *
 * <p>La pagina segue la visibilità dello scorrimento: i {@code componentShown} delle pagine continuano a dire «la scheda è stata
 * scelta».</p>
 *
 * <p><b>Il componente di una scheda avvolta è lo scorrimento, non la pagina</b>: {@code setSelectedComponent(pagina)} lancerebbe
 * un'eccezione e {@code getSelectedComponent() == pagina} sarebbe sempre falso, senza errori. Per selezionare, confrontare e
 * cercare l'indice di una pagina si passa sempre da {@link #Seleziona}, {@link #Selezionata} e {@link #Indice}, che valgono per
 * le pagine avvolte e per quelle no.</p>
 */
final class SchedeAdattabili {

    private static final String CHIAVE = "SchedeAdattabili.pagina";

    private SchedeAdattabili() {
    }

    /**
     * Avvolge le pagine di {@code radice} (se è un JTabbedPane) e di ogni JTabbedPane annidato. Non avvolge le pagine che scorrono
     * già da sole o che contengono solo altre schede: una pagina che è uno scorrimento, un JTabbedPane o un JSplitPane, o un
     * contenitore con un solo figlio di quei tipi (la Dashboard, la scheda Analisi Crypto che è solo il suo elenco di schede).
     */
    static void Avvolgi(Component radice) {
        if (radice instanceof JTabbedPane schede) {
            for (int i = 0; i < schede.getTabCount(); i++) {
                Component pagina = schede.getComponentAt(i);
                Avvolgi(pagina);
                if (DaAvvolgere(pagina)) {
                    //Prima si mette lo scorrimento al posto della pagina (setComponentAt tiene titolo, icona, suggerimento e scheda
                    //selezionata), poi si sposta la pagina dentro: aggiungerla a un altro contenitore mentre è ancora nella scheda la
                    //toglierebbe dal JTabbedPane insieme alla sua scheda
                    Contenitore contenitore = new Contenitore();
                    JScrollPane scorrimento = Scorrimento(contenitore, pagina);
                    schede.setComponentAt(i, scorrimento);
                    contenitore.add(pagina, BorderLayout.CENTER);
                    //Il JTabbedPane mostra e nasconde ora lo scorrimento, non più la pagina: la pagina lo segue, così resta visibile
                    //quando la scheda è scelta e i suoi componentShown/componentHidden (molte pagine del .form si caricano lì)
                    //scattano come prima
                    pagina.setVisible(scorrimento.isVisible());
                    scorrimento.addComponentListener(new java.awt.event.ComponentAdapter() {
                        @Override
                        public void componentShown(java.awt.event.ComponentEvent e) {
                            pagina.setVisible(true);
                        }

                        @Override
                        public void componentHidden(java.awt.event.ComponentEvent e) {
                            pagina.setVisible(false);
                        }
                    });
                }
            }
        } else if (radice instanceof Container contenitore) {
            for (Component figlio : contenitore.getComponents()) Avvolgi(figlio);
        }
    }

    /** La pagina di una scheda: quella avvolta se il componente è uno scorrimento di questa classe, altrimenti il componente. */
    static Component Pagina(Component componente) {
        if (componente instanceof JScrollPane s && s.getClientProperty(CHIAVE) instanceof Component pagina) return pagina;
        return componente;
    }

    /** L'indice della scheda che mostra {@code pagina}, -1 se non c'è (come {@code indexOfComponent}). */
    static int Indice(JTabbedPane schede, Component pagina) {
        for (int i = 0; i < schede.getTabCount(); i++) {
            Component c = schede.getComponentAt(i);
            if (c == pagina || Pagina(c) == pagina) return i;
        }
        return -1;
    }

    /** Come {@code setSelectedComponent}, anche per una pagina avvolta. Una pagina che non c'è non cambia nulla. */
    static void Seleziona(JTabbedPane schede, Component pagina) {
        int i = Indice(schede, pagina);
        if (i >= 0) schede.setSelectedIndex(i);
    }

    /** Come {@code getSelectedComponent}, ma restituisce la pagina e non lo scorrimento che la avvolge. */
    static Component Selezionata(JTabbedPane schede) {
        return Pagina(schede.getSelectedComponent());
    }

    private static boolean DaAvvolgere(Component pagina) {
        if (Avvolgente(pagina)) return false;
        if (pagina instanceof Container c && c.getComponentCount() == 1 && Avvolgente(c.getComponent(0))) return false;
        return pagina instanceof Container;
    }

    private static boolean Avvolgente(Component c) {
        return c instanceof JScrollPane || c instanceof JTabbedPane || c instanceof JSplitPane;
    }

    private static JScrollPane Scorrimento(Contenitore contenitore, Component pagina) {
        JScrollPane s = new JScrollPane(contenitore);
        s.putClientProperty(CHIAVE, pagina);
        s.setBorder(BorderFactory.createEmptyBorder());
        s.setViewportBorder(null);
        s.setOpaque(false);
        s.getViewport().setOpaque(false);
        s.getVerticalScrollBar().setUnitIncrement(24);
        s.getHorizontalScrollBar().setUnitIncrement(24);
        return s;
    }

    /**
     * Segue la larghezza e l'altezza del riquadro finché sono almeno il minimo della pagina: fin lì la pagina riceve tutto lo spazio,
     * come senza scorrimento. Sotto il minimo resta al minimo e scorre.
     */
    private static final class Contenitore extends JPanel implements Scrollable {

        Contenitore() {
            super(new BorderLayout());
            setOpaque(false);
        }

        /** Dove non segue il riquadro, il riquadro le dà la misura preferita: deve essere il minimo, non la misura comoda. */
        @Override
        public Dimension getPreferredSize() {
            return getMinimumSize();
        }

        /** La misura comoda resta quella della pagina: è da qui che il JTabbedPane e la finestra calcolano la loro. */
        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return super.getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibile, int orientamento, int direzione) {
            return 24;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibile, int orientamento, int direzione) {
            return Math.max(24, (orientamento == javax.swing.SwingConstants.VERTICAL ? visibile.height : visibile.width) - 24);
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return getParent() instanceof JViewport v && v.getWidth() >= getMinimumSize().width;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return getParent() instanceof JViewport v && v.getHeight() >= getMinimumSize().height;
        }
    }
}
