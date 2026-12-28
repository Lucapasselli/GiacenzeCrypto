package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.UIManager;

/**
 * Mattoncini per costruire a codice le maschere a schede (per ora {@link GUI_ModificaMovimento} e
 * {@link GUI_CommissioniManuali}): un campo con la sua etichetta sopra, una scheda con titolo, una riga di colonne.
 *
 * <p>I colori vengono sempre dal tema ({@link UIManager}), mai fissati: il tema Scuro e il Blu devono restare leggibili.
 * Nessuno di questi metodi tiene stato.
 */
final class MascheraUI {

    private MascheraUI() {
    }

    /** Il colore del bordo delle schede, quello dei componenti del tema. */
    static Color ColoreBordo() {
        Color c = UIManager.getColor("Component.borderColor");
        return c != null ? c : Color.GRAY;
    }

    /** Il fondo di una scheda: quello dei campi di testo, che il tema distingue dal fondo della finestra. */
    static Color ColoreScheda() {
        Color c = UIManager.getColor("TextField.background");
        return c != null ? c : Color.WHITE;
    }

    /** Il colore del testo secondario (etichette piccole). */
    static Color ColoreSecondario() {
        Color c = UIManager.getColor("Label.disabledForeground");
        return c != null ? c : Color.DARK_GRAY;
    }

    /**
     * La grandezza del testo nei dialoghi di {@link AppDialog}: i dettagli sono HTML a 12px, e in Swing un px di un testo HTML vale 1,3
     * punti, quindi si leggono come un carattere da 16. Un'etichetta normale è da 12 o 13.
     */
    static final float CORPO_DIALOGO = 16f;

    /**
     * Porta i testi di una finestra di dialogo costruita a codice alla grandezza di quelli di {@link AppDialog}: tutto cresce della stessa
     * quantità, così titoli e note restano in proporzione, e i pulsanti prendono il loro carattere. Va chiamato a finestra costruita e
     * prima di {@code pack()}. Se il carattere del programma è già più grande ({@code --fontSize}) non cambia niente.
     */
    static void CaratteriDaDialogo(java.awt.Component radice) {
        Font etichetta = UIManager.getFont("Label.font");
        float inPiu = CORPO_DIALOGO - (etichetta == null ? 12f : etichetta.getSize2D());
        if (inPiu > 0) Ingrandisci(radice, inPiu);
    }

    private static void Ingrandisci(java.awt.Component c, float inPiu) {
        //senza un carattere suo prende quello del contenitore, che è già cresciuto
        if (c.isFontSet() && c.getFont() != null) {
            Font f = c.getFont();
            c.setFont(c instanceof javax.swing.JButton ? f.deriveFont(Font.BOLD, Math.max(13f, f.getSize2D())) : f.deriveFont(f.getSize2D() + inPiu));
        }
        //il selettore di data passa il suo carattere al campo e al calendario: scendendo ancora crescerebbero due volte
        if (c instanceof javax.swing.JComboBox<?> || c instanceof com.toedter.calendar.JDateChooser) return;
        if (c instanceof java.awt.Container k) for (java.awt.Component figlio : k.getComponents()) Ingrandisci(figlio, inPiu);
    }

    /** Un'etichetta piccola, per le intestazioni dei campi. */
    static JLabel EtichettaPiccola(String testo) {
        JLabel l = new JLabel(testo);
        l.setFont(l.getFont().deriveFont(Font.PLAIN, Math.max(10f, l.getFont().getSize2D() - 1.5f)));
        l.setForeground(ColoreSecondario());
        return l;
    }

    /** Un campo: etichetta piccola sopra, componente sotto, allineati a sinistra e della stessa larghezza. */
    static JPanel Campo(String etichetta, JComponent componente) {
        JPanel p = new JPanel(new BorderLayout(0, 3));
        p.setOpaque(false);
        p.add(EtichettaPiccola(etichetta), BorderLayout.NORTH);
        p.add(componente, BorderLayout.CENTER);
        return p;
    }

    /**
     * Un campo con un elenco a tendina, largo quanto serve alla voce <b>scelta</b> e non alla più lunga dell'elenco. Un archivio con molti
     * token e wallet ha sempre una voce lunghissima (un indirizzo, il nome di un NFT), che allargherebbe la maschera anche con BTC. L'elenco
     * aperto resta largo quanto le sue voci: lo fa FlatLaf.
     * @param minimo  la larghezza sotto cui il campo non scende, nemmeno quando la finestra è stretta
     * @param massimo la larghezza oltre cui non cresce, anche se la voce scelta è più lunga
     */
    static JPanel CampoElenco(String etichetta, JComboBox<?> elenco, int minimo, int massimo) {
        JPanel p = new JPanel(new BorderLayout(0, 3)) {
            private static final long serialVersionUID = 1L;

            @Override
            public Dimension getPreferredSize() {
                return new Dimension(LarghezzaVoceScelta(elenco, minimo, massimo), super.getPreferredSize().height);
            }

            @Override
            public Dimension getMinimumSize() {
                return new Dimension(minimo, super.getMinimumSize().height);
            }
        };
        p.setOpaque(false);
        p.add(EtichettaPiccola(etichetta), BorderLayout.NORTH);
        p.add(elenco, BorderLayout.CENTER);
        //Cambiare la voce scelta non rifà da solo la disposizione: per Swing la larghezza dipende dall'elenco intero
        elenco.addItemListener(e -> p.revalidate());
        return p;
    }

    /** Il testo della voce scelta più la freccia (quadrata, alta quanto il campo) e i margini, fra i due limiti. */
    private static int LarghezzaVoceScelta(JComboBox<?> elenco, int minimo, int massimo) {
        Object voce = elenco.getSelectedItem();
        int testo = voce == null ? 0 : elenco.getFontMetrics(elenco.getFont()).stringWidth(voce.toString());
        return Math.max(minimo, Math.min(testo + elenco.getPreferredSize().height + 22, massimo));
    }

    /**
     * Una scheda con titolo in maiuscoletto, un'azione facoltativa a destra del titolo e il contenuto sotto.
     * @param azione componente da mettere a destra del titolo, può essere {@code null}
     */
    static JPanel Scheda(String titolo, JComponent contenuto, JComponent azione) {
        JPanel s = new JPanel(new BorderLayout(0, 8));
        s.setBackground(ColoreScheda());
        s.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ColoreBordo()),
                BorderFactory.createEmptyBorder(10, 12, 12, 12)));
        JLabel t = new JLabel(titolo.toUpperCase());
        t.setFont(t.getFont().deriveFont(Font.BOLD, Math.max(10f, t.getFont().getSize2D() - 1.5f)));
        t.setForeground(ColoreSecondario());
        JPanel testa = new JPanel(new BorderLayout());
        testa.setOpaque(false);
        testa.add(t, BorderLayout.WEST);
        if (azione != null) testa.add(azione, BorderLayout.EAST);
        s.add(testa, BorderLayout.NORTH);
        s.add(contenuto, BorderLayout.CENTER);
        return s;
    }

    /**
     * Una riga di colonne. Un peso a zero dà alla colonna la sua larghezza preferita, un peso positivo la fa crescere in
     * proporzione.
     * @param distanza spazio fra le colonne in pixel
     */
    static JPanel Riga(int distanza, JComponent[] colonne, double[] pesi) {
        JPanel p = new JPanel(new GridBagLayout());
        p.setOpaque(false);
        for (int i = 0; i < colonne.length; i++) {
            GridBagConstraints g = new GridBagConstraints();
            g.gridx = i;
            g.gridy = 0;
            g.weightx = pesi[i];
            g.fill = GridBagConstraints.HORIZONTAL;
            g.anchor = GridBagConstraints.SOUTHWEST;
            g.insets = new Insets(0, i == 0 ? 0 : distanza, 0, 0);
            p.add(colonne[i], g);
        }
        return p;
    }

    /** Una colonna verticale di componenti, ognuno a tutta larghezza, separati da {@code distanza} pixel. */
    static JPanel Colonna(int distanza, JComponent... componenti) {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        for (int i = 0; i < componenti.length; i++) {
            if (i > 0) p.add(javax.swing.Box.createVerticalStrut(distanza));
            componenti[i].setAlignmentX(0f);
            //Il BoxLayout stira in larghezza solo se il componente accetta una larghezza massima illimitata
            Dimension m = componenti[i].getMaximumSize();
            componenti[i].setMaximumSize(new Dimension(Integer.MAX_VALUE, m.height));
            p.add(componenti[i]);
        }
        return p;
    }

    /** Fissa la larghezza di un componente, lasciando l'altezza al tema. Vale anche come minima: in una riga stretta cedono le altre colonne. */
    static <T extends JComponent> T Larghezza(T c, int larghezza) {
        c.setPreferredSize(new Dimension(larghezza, c.getPreferredSize().height));
        c.setMinimumSize(new Dimension(larghezza, c.getMinimumSize().height));
        return c;
    }
}
