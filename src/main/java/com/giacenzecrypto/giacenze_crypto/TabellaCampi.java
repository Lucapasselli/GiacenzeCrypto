package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.function.IntPredicate;
import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;

/**
 * Una tabella di campi e valori: i testi lunghi vanno a capo e le righe sono alte quanto serve. Tutto quello che mostra è <b>testo semplice</b>, anche se comincia con
 * {@code <html>}: i nomi dei token li sceglie chi li ha creati, e uno con un'immagine dentro farebbe collegare il programma a un sito (bug B42).
 */
final class TabellaCampi {

    private TabellaCampi() {
    }

    /** @param grassetto le righe da mettere in evidenza, dopo la prima colonna. {@code null} per nessuna */
    static JTable Crea(DefaultTableModel m, IntPredicate grassetto) {
        JTable t = new JTable(m);
        t.setShowGrid(false);
        t.setIntercellSpacing(new Dimension(0, 0));
        t.setCellSelectionEnabled(true);
        t.setBackground(MascheraUI.ColoreScheda());
        t.getTableHeader().setReorderingAllowed(false);
        MascheraUI.CaratteriDaDialogo(t);
        MascheraUI.CaratteriDaDialogo(t.getTableHeader());
        TableCellRenderer titolo = t.getTableHeader().getDefaultRenderer();
        t.getTableHeader().setDefaultRenderer((x, v, s, f, r, c) -> {
            Component k = titolo.getTableCellRendererComponent(x, v, s, f, r, c);
            if (k instanceof javax.swing.JLabel l) {
                l.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
                l.setBorder(BorderFactory.createCompoundBorder(l.getBorder(), BorderFactory.createEmptyBorder(0, 4, 0, 0)));
            }
            return k;
        });
        t.setDefaultRenderer(Object.class, new Cella(grassetto));
        t.setRowHeight(SchedaUI.AltezzaRiga(t));
        t.addComponentListener(new ComponentAdapter() {
            private int prima;

            @Override
            public void componentResized(ComponentEvent e) {
                if (t.getWidth() == prima) return;
                prima = t.getWidth();
                Altezze(t);
            }
        });
        return t;
    }

    /** Da richiamare dopo aver cambiato le righe. */
    static void Altezze(JTable t) {
        t.setRowHeight(SchedaUI.AltezzaRiga(t));
        Tabelle.updateRowHeights(t);
        t.revalidate();
    }

    /** La tabella con il suo bordo, alta quanto le righe e senza scorrere. */
    static JPanel InRiquadro(JTable t) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(MascheraUI.ColoreScheda());
        p.setBorder(BorderFactory.createLineBorder(MascheraUI.ColoreBordo()));
        p.add(t.getTableHeader(), BorderLayout.NORTH);
        p.add(t, BorderLayout.CENTER);
        return p;
    }

    private static final class Cella extends JTextArea implements TableCellRenderer {
        private static final long serialVersionUID = 1L;
        private final transient IntPredicate grassetto;

        Cella(IntPredicate grassetto) {
            this.grassetto = grassetto;
            setLineWrap(true);
            setWrapStyleWord(true);
            setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
        }

        @Override
        public Component getTableCellRendererComponent(JTable t, Object valore, boolean scelta, boolean fuoco, int riga, int colonna) {
            setText(valore == null ? "" : valore.toString());
            boolean forte = colonna > 0 && grassetto != null && grassetto.test(riga);
            setFont(FontApplicazione.PerTesto(t.getFont().deriveFont(forte ? Font.BOLD : Font.PLAIN), getText()));
            setBackground(scelta ? t.getSelectionBackground() : SchedaUI.SfondoRiga(riga));
            setForeground(scelta ? t.getSelectionForeground() : UIManager.getColor("Label.foreground"));
            setToolTipText(null);
            setSize(Math.max(20, t.getColumnModel().getColumn(colonna).getWidth()), 10);
            return this;
        }
    }
}
