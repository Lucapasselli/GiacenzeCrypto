package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

/** I pezzi in comune fra le pagine <i>Pulizie</i> e <i>Backup e ripristino</i> ({@link GUI_Pulizie_Pannello}, {@link GUI_Backup_Pannello}). */
final class PulizieUI {

    static final int INTESTAZIONE = 30;

    private PulizieUI() {
    }

    // ------------------------------------------------------------------------------------------------ tabelle

    /** Si legge e basta. Le colonne con un {@link Integer} o un {@link Long} vanno a destra e si ordinano come numeri. */
    static DefaultTableModel Modello(Class<?>[] tipi, String... colonne) {
        return new DefaultTableModel(colonne, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }

            @Override
            public Class<?> getColumnClass(int c) {
                return tipi[c];
            }
        };
    }

    /** Un numero intero: zero è un trattino, {@code null} non dice niente. */
    static final class Quanti extends Cella {
        private final boolean segno;

        /** @param segno con il più davanti a quelli positivi */
        Quanti(boolean segno) {
            super(Colonne.QUANTITA);
            this.segno = segno;
        }

        @Override
        String Testo(JTable t, Object valore, int r) {
            if (!(valore instanceof Integer n)) return "";
            return n == 0 ? "-" : (segno && n > 0 ? "+" : "") + Principale_SituazioneImport.Numero(n);
        }
    }

    /** Quanto pesa un file. */
    static final class Pesi extends Cella {
        Pesi() {
            super(Colonne.QUANTITA);
        }

        @Override
        String Testo(JTable t, Object valore, int r) {
            return valore instanceof Long n ? Backup_Restore.DimensioneLeggibile(n) : "";
        }
    }

    static void Prepara(JTable t, String nome, TableRowSorter<DefaultTableModel> ordine, JScrollPane s, int[] nascoste, String... aiuti) {
        t.setName(nome);
        t.setRowSorter(ordine);
        Set<Integer> tutte = new LinkedHashSet<>();
        for (int i = 0; i < t.getModel().getColumnCount(); i++) tutte.add(i);
        t.putClientProperty("ColonneSenzaSomma", tutte);
        Tabelle.Tabelle_InizializzaHeader(t);
        Tabelle.ColoraTabellaSemplice(t);
        PreparaElenco(t, INTESTAZIONE);
        for (int i : tutte) {
            Class<?> c = t.getModel().getColumnClass(i);
            ColonnaDi(t, i).setCellRenderer(c == Integer.class ? new Quanti(false) : c == Long.class ? new Pesi() : new Cella(Colonne.TESTO));
        }
        SegueLarghezza(t, s, INTESTAZIONE);
        Tabelle.TooltipHeaderColonne(t, aiuti);
        Nascondi(t, nascoste);
    }

    /** Le righe scelte prima, se si vedono ancora. Altrimenti la prima, o nessuna se quella riga serve a eliminare qualcosa. */
    static void Riseleziona(JTable t, int colonna, Collection<String> chiavi, boolean laPrima) {
        t.clearSelection();
        int prima = -1;
        for (int i = 0; i < t.getRowCount(); i++) {
            if (!chiavi.contains(String.valueOf(t.getModel().getValueAt(t.convertRowIndexToModel(i), colonna)))) continue;
            t.addRowSelectionInterval(i, i);
            if (prima < 0) prima = i;
        }
        if (prima < 0 && laPrima && t.getRowCount() > 0) t.setRowSelectionInterval(0, 0);
        if (t.getRowCount() > 0) t.scrollRectToVisible(t.getCellRect(Math.max(0, prima), 0, true));
    }

    /** Le chiavi delle righe scelte, nell'ordine in cui si vedono. */
    static Set<String> Scelte(JTable t, int colonna) {
        Set<String> s = new LinkedHashSet<>();
        for (int r : t.getSelectedRows()) s.add(String.valueOf(t.getModel().getValueAt(t.convertRowIndexToModel(r), colonna)));
        return s;
    }

    /** {@code Kraken}, {@code 0x1111...1111 (ETH)}. */
    static String Nome(Principale_GruppiVista.Wallet w) {
        return w.Corto() + (w.Rete().isEmpty() ? "" : " (" + w.Rete() + ")");
    }

    // ------------------------------------------------------------------------------------------------ pezzi

    /** Il pulsante che toglie qualcosa: rosso, a tutta larghezza. */
    static JButton Pericolo(String testo, Runnable azione) {
        JButton b = OpzioniUI.Pulsante(testo, "Cestino", true, azione);
        Color rosso = com.formdev.flatlaf.FlatLaf.isLafDark() ? new Color(0xB4423C) : new Color(0xC43A33);
        b.putClientProperty("FlatLaf.style", "background: " + Esa(rosso) + "; foreground: #FFFFFF; borderColor: " + Esa(rosso) + "; hoverBackground: " + Esa(Misto(rosso, Color.WHITE, 0.88))
                + "; hoverBorderColor: " + Esa(rosso) + "; disabledBackground: " + Esa(Misto(MascheraUI.ColoreScheda(), rosso, 0.80)));
        return b;
    }

    static JComponent Dato(String nome, String valore) {
        JPanel x = Bordo(0, 1);
        x.add(MascheraUI.EtichettaPiccola(nome), BorderLayout.NORTH);
        JLabel v = Testuale(new JLabel(" "));
        v.setText(valore);
        v.setToolTipText(SchedaUI.Suggerimento(valore));
        v.setMinimumSize(new Dimension(40, v.getPreferredSize().height));
        x.add(v, BorderLayout.CENTER);
        return x;
    }

    static JPanel Griglia(JComponent... cc) {
        JPanel g = new JPanel(new GridLayout(0, 2, 14, 8));
        g.setOpaque(false);
        for (JComponent x : cc) g.add(x);
        return g;
    }

    /** Uno accanto all'altro, larghi uguali. Se con i caratteri scelti il testo di uno non ci sta, uno sotto l'altro. */
    static JPanel Affianco(JComponent... cc) {
        return AColonne(cc.length, cc);
    }

    /** Come {@link #Affianco}, su più righe. */
    static JPanel AColonne(int colonne, JComponent... cc) {
        JPanel g = new JPanel(new GridLayout(0, colonne, 8, 8)) {
            private static final long serialVersionUID = 1L;

            @Override
            public void setBounds(int x, int y, int w, int h) {
                super.setBounds(x, y, w, h);
                if (w <= 0) return;
                int serve = 0;
                for (java.awt.Component c : getComponents()) if (c instanceof javax.swing.AbstractButton b) serve = Math.max(serve, LargoTesto(b));
                boolean stretti = colonne > 1 && serve > (w - 8 * (colonne - 1)) / colonne, inColonna = ((GridLayout) getLayout()).getColumns() == 1;
                if (colonne < 2 || stretti == inColonna) return;
                setLayout(stretti ? new GridLayout(0, 1, 0, 6) : new GridLayout(0, colonne, 8, 8));
                //l'altezza è cambiata: la colonna si rifà una volta, fuori da questa disposizione
                javax.swing.SwingUtilities.invokeLater(this::revalidate);
            }
        };
        g.setOpaque(false);
        for (JComponent x : cc) g.add(x);
        return g;
    }

    /** Titolo e riga piccola a sinistra, pulsanti piatti a destra: la testa di una pagina. */
    static JPanel TestataPagina(String titolo, String sotto, JButton... pulsanti) {
        JLabel piccola = Testuale(MascheraUI.EtichettaPiccola(sotto));
        piccola.setMinimumSize(new Dimension(150, piccola.getPreferredSize().height));
        JPanel titoli = Bordo(0, 2), t = Bordo(12, 0);
        titoli.add(Grande(titolo, 6f), BorderLayout.NORTH);
        titoli.add(piccola, BorderLayout.CENTER);
        t.add(titoli, BorderLayout.CENTER);
        t.add(Fila(8, pulsanti), BorderLayout.EAST);
        return t;
    }

    /** Un pulsante della testa di una pagina, senza bordo. */
    static JButton DiTesta(String testo, String icona, String suggerimento, Runnable azione) {
        JButton b = SezioniUI.Bottone(testo, icona, null);
        b.addActionListener(e -> azione.run());
        return Piatto(b, testo, suggerimento);
    }

    /** Una scelta con il suo cerchietto, il nome in grassetto e la spiegazione sotto: si preme dovunque. */
    static JPanel Scelta(javax.swing.JRadioButton cerchio, String nome, String spiega, JComponent dentro) {
        cerchio.setOpaque(false);
        cerchio.setText(null);
        cerchio.setMargin(new java.awt.Insets(0, 0, 0, 0));
        cerchio.getAccessibleContext().setAccessibleName(nome);
        cerchio.getAccessibleContext().setAccessibleDescription(spiega);
        JPanel p = Bordo(8, 0), i = Bordo(0, 0);
        i.add(cerchio, BorderLayout.NORTH);
        p.add(i, BorderLayout.WEST);
        JComponent testo = GUI_Dashboard.TestoACapo(nome), sotto = OpzioniUI.Spento(spiega);
        testo.setFont(Grande("", 0f).getFont());
        JPanel testi = new JPanel(new Pila(dentro == null ? 1 : 4));
        testi.setOpaque(false);
        testi.add(testo);
        if (!spiega.isBlank()) testi.add(sotto);
        if (dentro != null) testi.add(dentro);
        p.add(testi, BorderLayout.CENTER);
        java.awt.event.MouseAdapter clic = new java.awt.event.MouseAdapter() {
            @Override
            public void mousePressed(java.awt.event.MouseEvent e) {
                if (cerchio.isEnabled() && javax.swing.SwingUtilities.isLeftMouseButton(e)) cerchio.doClick(0);
            }
        };
        for (JComponent x : new JComponent[] {p, testo, sotto}) x.addMouseListener(clic);
        return p;
    }

    static JLabel Piccola(String testo) {
        JLabel l = Testuale(MascheraUI.EtichettaPiccola(" "));
        l.setText(testo);
        l.setToolTipText(SchedaUI.Suggerimento(testo));
        return l;
    }

    static JCheckBox Casella(String testo, boolean si) {
        JCheckBox c = new JCheckBox(testo, si);
        c.setOpaque(false);
        return c;
    }

    /** Lunga in proporzione. */
    static final class Barra extends JComponent {
        private static final long serialVersionUID = 1L;
        private final double quota;
        private final Color colore;

        Barra(double quota, Color colore) {
            this.quota = quota;
            this.colore = colore;
            setPreferredSize(new Dimension(100, 12));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(Misto(MascheraUI.ColoreScheda(), MascheraUI.ColoreBordo(), 0.5));
            g.fillRoundRect(0, 1, getWidth(), 10, 6, 6);
            g.setColor(colore);
            g.fillRoundRect(0, 1, Math.max(5, (int) (getWidth() * quota)), 10, 6, 6);
            g.dispose();
        }
    }
}
