package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSeparator;
import javax.swing.JTextArea;

/**
 * I pezzi delle schede a sezioni di Dichiarazioni (<i>Le mie dichiarazioni</i>, <i>Versamenti</i>, <i>Riporti</i>, 22/12/2026): pillola di
 * stato, numeri dell'intestazione, griglia del corpo, elenco puntato delle descrizioni, pulsanti leggeri di riga. Una copia sola, così le
 * tre schede restano uguali. Come {@link MascheraUI} i colori vengono dal tema e nessun metodo tiene stato.
 */
final class SezioniUI {

    private SezioniUI() {
    }

    /** I colori degli stati, più chiari sul tema scuro e più scuri su quelli chiari. */
    enum Colore {
        VERDE(0x6FCF7F, 0x1E7B34),
        ARANCIO(0xF2B35B, 0xA05A00),
        BLU(0x7FB0FF, 0x1F5FBF),
        ROSSO(0xFF8A80, 0xB3261E),
        GRIGIO(-1, -1);

        private final int suScuro, suChiaro;

        Colore(int suScuro, int suChiaro) {
            this.suScuro = suScuro;
            this.suChiaro = suChiaro;
        }

        /** @return il colore per il tema di adesso */
        Color Da() {
            if (suScuro < 0) return MascheraUI.ColoreSecondario();
            return new Color(com.formdev.flatlaf.FlatLaf.isLafDark() ? suScuro : suChiaro);
        }
    }

    /** L'importo in formato italiano, con il punto delle migliaia e due decimali, senza il simbolo. */
    static String Euro(BigDecimal b) {
        String t = FormatoNumeri.Formatta(b.setScale(2, RoundingMode.HALF_UP).toPlainString(), FormatoNumeri.Tipo.EURO);
        return t == null ? "" : t;
    }

    /** @return l'importo con il simbolo dell'euro, vuoto per {@code null} */
    static String ConSimbolo(BigDecimal b) {
        return b == null ? "" : Euro(b) + " €";
    }

    // ------------------------------------------------------------------------------------------------ pulsanti
    private static final String TESTO_INTERO = "SezioniUI.testo";

    static JButton Bottone(String testo, String icona, String suggerimento) {
        JButton b = new JButton(testo);
        Icone.Imposta(b, icona);
        b.setToolTipText(suggerimento);
        return b;
    }

    /**
     * Un pulsante di riga, senza fondo e con l'icona piccola.
     *
     * @param icona il nome di un SVG di {@code Images/}: segue il tema da solo
     * @param testo vuoto per la sola icona: il suggerimento fa anche da nome per chi usa un lettore di schermo
     */
    static JButton Leggero(String testo, String icona, String suggerimento, Runnable azione) {
        JButton b = new JButton(testo);
        b.setIcon(new com.formdev.flatlaf.extras.FlatSVGIcon("Images/" + icona + ".svg", 16, 16));
        b.putClientProperty("JButton.buttonType", "toolBarButton");
        b.setMargin(new Insets(1, 6, 1, 6));
        b.setToolTipText(suggerimento);
        b.getAccessibleContext().setAccessibleName(testo.isEmpty() ? suggerimento : testo);
        //per tornare al testo quando la riga ha di nuovo spazio
        b.putClientProperty(TESTO_INTERO, testo);
        b.addActionListener(e -> azione.run());
        return b;
    }

    // ------------------------------------------------------------------------------------------------ etichette
    /** Un'etichetta con il fondo arrotondato nel colore dello stato, appena accennato. */
    static JLabel Pillola(String testo, Colore stato) {
        Color colore = stato.Da();
        JLabel l = new JLabel(testo) {
            private static final long serialVersionUID = 1L;

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(colore.getRed(), colore.getGreen(), colore.getBlue(), 40));
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, getHeight(), getHeight());
                g2.setColor(new Color(colore.getRed(), colore.getGreen(), colore.getBlue(), 110));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, getHeight(), getHeight());
                g2.dispose();
                super.paintComponent(g);
            }
        };
        l.setForeground(colore);
        l.setFont(l.getFont().deriveFont(Font.BOLD, Math.max(10f, l.getFont().getSize2D() - 1f)));
        l.setBorder(BorderFactory.createEmptyBorder(2, 10, 2, 10));
        return l;
    }

    static JLabel Grassetto(String testo, float inPiu) {
        JLabel l = new JLabel(testo);
        l.setFont(l.getFont().deriveFont(Font.BOLD, l.getFont().getSize2D() + inPiu));
        return l;
    }

    /** Il titolo di un gruppo di righe nel corpo di una sezione, in maiuscoletto come le schede della maschera dei movimenti. */
    static JLabel Sottotitolo(String testo) {
        JLabel l = new JLabel(testo.toUpperCase());
        l.setFont(l.getFont().deriveFont(Font.BOLD, Math.max(10f, l.getFont().getSize2D() - 1.5f)));
        l.setForeground(MascheraUI.ColoreSecondario());
        return l;
    }

    /** Un testo secondario che va a capo, per le note sotto una riga. */
    static JTextArea Nota(String testo) {
        JTextArea t = GUI_Dashboard.TestoACapo(testo);
        t.setFont(t.getFont().deriveFont(Math.max(10f, t.getFont().getSize2D() - 1f)));
        t.setForeground(MascheraUI.ColoreSecondario());
        return t;
    }

    /** Un numero dell'intestazione: il nome piccolo sopra, l'importo sotto. */
    static JPanel Numero(String nome, BigDecimal importo, Colore colore) {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        JLabel n = MascheraUI.EtichettaPiccola(nome);
        n.setAlignmentX(Component.RIGHT_ALIGNMENT);
        JLabel v = Grassetto(ConSimbolo(importo), 0);
        if (colore != null) v.setForeground(colore.Da());
        v.setAlignmentX(Component.RIGHT_ALIGNMENT);
        p.add(n);
        p.add(v);
        return p;
    }

    /** Il titolo di una sezione senza stato, con una riga piccola sotto. */
    static JPanel Titolo(String titolo, String sotto) {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.add(Grassetto(titolo, 1f));
        if (sotto != null && !sotto.isBlank()) p.add(MascheraUI.EtichettaPiccola(sotto));
        return p;
    }

    /**
     * L'intestazione della sezione di un anno: l'anno grande, accanto la pillola e quello che serve, sotto una riga di riassunto.
     */
    static JPanel Testa(String titolo, String riassunto, Component... accanto) {
        JPanel p = new JPanel(new BorderLayout(0, 2));
        p.setOpaque(false);
        JPanel riga = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        riga.setOpaque(false);
        //il FlowLayout mette la sua distanza anche davanti al primo: il titolo si allinea con il riassunto sotto
        riga.setBorder(BorderFactory.createEmptyBorder(0, -10, 0, 0));
        riga.add(Grassetto(titolo, 3f));
        for (Component c : accanto) riga.add(c);
        p.add(riga, BorderLayout.NORTH);
        JLabel sotto = MascheraUI.EtichettaPiccola(riassunto);
        p.add(sotto, BorderLayout.CENTER);
        return p;
    }

    static JPanel Fila(int allineamento, int distanza, Component... componenti) {
        JPanel p = new JPanel(new FlowLayout(allineamento, distanza, 0));
        p.setOpaque(false);
        for (Component c : componenti) p.add(c);
        return p;
    }

    /**
     * Una fila allineata a sinistra che cresce in altezza quando i componenti vanno a capo. Con {@link #Fila} vanno a capo lo stesso, ma
     * l'altezza resta quella di una riga e i pulsanti della seconda non si vedono, senza modo di raggiungerli.
     */
    static JPanel FilaACapo(int distanza, Component... componenti) {
        JPanel p = new JPanel(new Principale_GiacenzeaData_Maschera.FlussoACapo(FlowLayout.LEFT, distanza, 0)) {
            private static final long serialVersionUID = 1L;

            @Override
            public void setBounds(int x, int y, int larghezza, int altezza) {
                boolean cambiata = larghezza != getWidth();
                super.setBounds(x, y, larghezza, altezza);
                //L'altezza che serve si sa solo adesso, con la larghezza nuova. Dopo, e non subito: durante la disposizione Swing la ignorerebbe
                if (cambiata && getPreferredSize().height != altezza) javax.swing.SwingUtilities.invokeLater(this::revalidate);
            }
        };
        p.setOpaque(false);
        for (Component c : componenti) p.add(c);
        return p;
    }

    // ------------------------------------------------------------------------------------------------ corpo
    /**
     * La griglia del corpo di una sezione: righe a tutta larghezza e righe a colonne, sempre allineate a sinistra. Quando le colonne non ci
     * stanno i pulsanti leggeri di riga mostrano solo l'icona e lo spazio fra le colonne si stringe: senza, su una finestra stretta l'ultima
     * colonna finirebbe tagliata.
     */
    static final class Corpo extends JPanel {

        private static final long serialVersionUID = 1L;
        private final GridBagConstraints g = new GridBagConstraints();
        private final int colonne;
        /** Quanto serve a ogni colonna con i pulsanti per intero. */
        private final int[] larghezze;
        private boolean stretto;

        Corpo(int colonne) {
            super(new GridBagLayout());
            this.colonne = colonne;
            this.larghezze = new int[colonne];
            setOpaque(false);
            g.gridy = -1;
        }

        /** Un componente a tutta larghezza, con lo spazio sopra e sotto. */
        void Intera(Component c, int sopra, int rientro, int sotto) {
            g.gridy++;
            g.gridx = 0;
            g.gridwidth = colonne;
            g.weightx = 1;
            g.fill = GridBagConstraints.HORIZONTAL;
            g.anchor = GridBagConstraints.WEST;
            g.insets = new Insets(sopra, rientro, sotto, 0);
            add(c, g);
        }

        /** Una riga a colonne: l'ultima cella prende lo spazio che avanza, quelle in {@code destra} si allineano a destra. */
        void Riga(int alto, Set<Integer> destra, Component... celle) {
            g.gridy++;
            g.gridwidth = 1;
            g.fill = GridBagConstraints.NONE;
            for (int i = 0; i < celle.length; i++) {
                g.gridx = i;
                g.weightx = i == colonne - 1 ? 1 : 0;
                g.anchor = destra.contains(i) ? GridBagConstraints.EAST : GridBagConstraints.WEST;
                g.insets = Margini(alto, i, false);
                if (celle[i] == null) continue;
                larghezze[i] = Math.max(larghezze[i], celle[i].getMinimumSize().width + g.insets.left + g.insets.right);
                add(celle[i], g);
            }
        }

        private static Insets Margini(int alto, int colonna, boolean stretto) {
            return new Insets(alto, colonna == 0 ? 12 : stretto ? 3 : 8, alto, stretto ? 6 : 10);
        }

        @Override
        public void setBounds(int x, int y, int w, int h) {
            super.setBounds(x, y, w, h);
            if (w <= 0 || colonne == 1) return;
            boolean nonCiSta = w < java.util.Arrays.stream(larghezze).sum();
            if (nonCiSta == stretto) return;
            stretto = nonCiSta;
            GridBagLayout griglia = (GridBagLayout) getLayout();
            for (Component c : getComponents()) {
                GridBagConstraints k = griglia.getConstraints(c);
                if (k.gridwidth != 1) continue;
                k.insets = Margini(k.insets.top, k.gridx, stretto);
                griglia.setConstraints(c, k);
                SoloIcone(c, stretto);
            }
            //la disposizione in corso usa ancora le misure di prima: la pagina si rifà una volta, dopo
            javax.swing.SwingUtilities.invokeLater(this::revalidate);
        }

        private static void SoloIcone(Component c, boolean solo) {
            if (c instanceof JButton b && b.getClientProperty(TESTO_INTERO) instanceof String testo) b.setText(solo ? "" : testo);
            else if (c instanceof java.awt.Container k) for (Component figlio : k.getComponents()) SoloIcone(figlio, solo);
        }

        void Filo() {
            g.gridy++;
            g.gridx = 0;
            g.gridwidth = colonne;
            g.weightx = 1;
            g.fill = GridBagConstraints.HORIZONTAL;
            g.insets = new Insets(2, 12, 2, 12);
            add(new JSeparator(), g);
        }

        /** Un punto dell'elenco: il segno (un pallino o il numero del passo) e il testo, che va a capo sotto il testo e non sotto il segno. */
        void Punto(String segno, String testo) {
            JPanel riga = new JPanel(new BorderLayout(8, 0));
            riga.setOpaque(false);
            JLabel s = new JLabel(segno);
            s.setVerticalAlignment(JLabel.TOP);
            s.setPreferredSize(new Dimension(18, s.getPreferredSize().height));
            s.setHorizontalAlignment(JLabel.RIGHT);
            riga.add(s, BorderLayout.WEST);
            riga.add(GUI_Dashboard.TestoACapo(testo), BorderLayout.CENTER);
            Intera(riga, 2, 6, 2);
        }

        /** Una riga dell'elenco degli stati: la pillola com'è nelle intestazioni e che cosa vuol dire. */
        void Stato(String nome, Colore colore, String testo) {
            JPanel riga = new JPanel(new BorderLayout(10, 0));
            riga.setOpaque(false);
            JPanel pillola = Fila(FlowLayout.LEFT, 0, Pillola(nome, colore));
            pillola.setPreferredSize(new Dimension(210, pillola.getPreferredSize().height));
            riga.add(pillola, BorderLayout.WEST);
            riga.add(GUI_Dashboard.TestoACapo(testo), BorderLayout.CENTER);
            Intera(riga, 3, 6, 3);
        }
    }

    /**
     * Riquadri affiancati finché ci stanno, uno sotto l'altro su una finestra stretta. Il numero di colonne si decide quando cambia la
     * larghezza.
     *
     * @param massimo quante colonne al massimo
     */
    static JPanel Affiancati(int massimo, int distanza, JComponent... riquadri) {
        int larghezza = 0;
        for (JComponent r : riquadri) larghezza = Math.max(larghezza, r.getPreferredSize().width);
        int minima = larghezza;
        int voluti = Math.max(1, Math.min(massimo, riquadri.length));
        JPanel p = new JPanel(new GridLayout(0, voluti, distanza, distanza)) {
            private static final long serialVersionUID = 1L;

            @Override
            public void setBounds(int x, int y, int w, int h) {
                super.setBounds(x, y, w, h);
                int colonne = Math.max(1, Math.min(voluti, (w + distanza) / Math.max(1, minima + distanza)));
                GridLayout griglia = (GridLayout) getLayout();
                if (w > 0 && griglia.getColumns() != colonne) {
                    griglia.setColumns(colonne);
                    //l'altezza dipende dalle colonne: la pagina si rifà una volta, fuori da questa disposizione
                    javax.swing.SwingUtilities.invokeLater(this::revalidate);
                }
            }

            @Override
            public Dimension getMinimumSize() {
                return new Dimension(120, super.getPreferredSize().height);
            }
        };
        p.setOpaque(false);
        for (JComponent r : riquadri) p.add(r);
        return p;
    }

    /** Un riquadro con fondo e bordo delle schede, fuori da una sezione. */
    static JPanel Riquadro() {
        JPanel p = new JPanel(new BorderLayout(14, 0));
        p.setBackground(MascheraUI.ColoreScheda());
        p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(MascheraUI.ColoreBordo()),
                BorderFactory.createEmptyBorder(10, 14, 10, 12)));
        return p;
    }
}
