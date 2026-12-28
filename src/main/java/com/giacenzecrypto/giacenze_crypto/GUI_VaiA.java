package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.Principale_Menu.Risultato;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * <i>Vai a</i> (Ctrl+K, 25/12/2026): si scrive una parola e si apre la pagina o l'opzione che ne parla. Che cosa trovare e in che ordine lo dice
 * {@link Principale_Menu#Cerca}.
 */
final class GUI_VaiA extends JPanel {

    private static final long serialVersionUID = 1L;
    private static final int LARGA = 620, RIGHE = 8, ALTA = 46;

    private final transient List<Principale_Menu.Opzione> opzioni;
    private final transient Consumer<Risultato> apri;
    private final JTextField cerca = new JTextField();
    private final DefaultListModel<Risultato> trovati = new DefaultListModel<>();
    private final JList<Risultato> elenco = new JList<>(trovati) {
        private static final long serialVersionUID = 1L;

        /** Il testo di un'opzione può essere lungo due righe: si accorcia, non allarga l'elenco. */
        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }
    };
    private final JLabel niente = MascheraUI.EtichettaPiccola("Nessuna pagina e nessuna opzione con queste parole.");
    private final JScrollPane scorri = new JScrollPane(elenco, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
    private transient FinestraLeggera finestra;

    private GUI_VaiA(List<Principale_Menu.Opzione> opzioni, Consumer<Risultato> apri) {
        super(new BorderLayout(0, 8));
        this.opzioni = opzioni;
        this.apri = apri;
        setOpaque(false);
        cerca.setName("vaia.cerca");
        cerca.setFont(cerca.getFont().deriveFont(cerca.getFont().getSize2D() + 3f));
        cerca.putClientProperty("JTextField.placeholderText", "Scrivi il nome di una pagina o di un'opzione, per esempio bollo");
        cerca.putClientProperty("JTextField.leadingIcon", Icone.Svg("Cerca", 20, MascheraUI.ColoreSecondario()));
        cerca.setPreferredSize(new Dimension(LARGA, 42));
        add(cerca, BorderLayout.NORTH);
        elenco.setName("vaia.elenco");
        elenco.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        elenco.setFixedCellHeight(Math.max(ALTA, 2 * elenco.getFontMetrics(elenco.getFont()).getHeight() + 12));
        elenco.setCellRenderer(new Cella());
        elenco.setFocusable(false);
        elenco.setBackground(MascheraUI.ColoreScheda());
        scorri.setBorder(BorderFactory.createEmptyBorder());
        add(scorri, BorderLayout.CENTER);
        niente.setVisible(false);
        add(niente, BorderLayout.SOUTH);
        cerca.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                Aggiorna();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                Aggiorna();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
            }
        });
        cerca.addActionListener(e -> Scelto());
        cerca.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                int passo = switch (e.getKeyCode()) {
                    case KeyEvent.VK_DOWN -> 1;
                    case KeyEvent.VK_UP -> -1;
                    case KeyEvent.VK_PAGE_DOWN -> RIGHE - 1;
                    case KeyEvent.VK_PAGE_UP -> 1 - RIGHE;
                    default -> 0;
                };
                if (passo == 0 || trovati.isEmpty()) return;
                int i = Math.max(0, Math.min(trovati.size() - 1, elenco.getSelectedIndex() + passo));
                elenco.setSelectedIndex(i);
                elenco.ensureIndexIsVisible(i);
                e.consume();
            }
        });
        elenco.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseReleased(MouseEvent e) {
                int i = elenco.locationToIndex(e.getPoint());
                if (i < 0 || !elenco.getCellBounds(i, i).contains(e.getPoint())) return;
                elenco.setSelectedIndex(i);
                Scelto();
            }
        });
        elenco.setVisibleRowCount(RIGHE);
        Aggiorna();
    }

    static void Mostra(Window di, List<Principale_Menu.Opzione> opzioni, Consumer<Risultato> apri) {
        if (FinestraLeggera.AppenaChiusa()) return;
        GUI_VaiA v = new GUI_VaiA(opzioni, apri);
        v.finestra = new FinestraLeggera(di, "Vai a", v);
        v.finestra.pack();
        Rectangle r = di.getBounds();
        v.finestra.Apri(new Point(r.x + (r.width - v.finestra.getWidth()) / 2, r.y + Math.min(130, r.height / 8)));
        v.cerca.requestFocusInWindow();
    }

    private void Aggiorna() {
        trovati.clear();
        trovati.addAll(Principale_Menu.Cerca(cerca.getText(), opzioni));
        niente.setVisible(trovati.isEmpty());
        if (!trovati.isEmpty()) elenco.setSelectedIndex(0);
        elenco.ensureIndexIsVisible(0);
    }

    private void Scelto() {
        Risultato r = elenco.getSelectedValue();
        if (r == null) return;
        finestra.dispose();
        apri.accept(r);
    }

    /** Nome sopra e dove si trova sotto. */
    private static final class Cella extends JPanel implements ListCellRenderer<Risultato> {

        private static final long serialVersionUID = 1L;
        private final JLabel nome = SchedaUI.Testuale(SchedaUI.Grande(" ", 0f)), dove = SchedaUI.Testuale(MascheraUI.EtichettaPiccola(" ")), invio = MascheraUI.EtichettaPiccola("Invio per aprire");

        Cella() {
            super(new BorderLayout(10, 1));
            setBorder(BorderFactory.createEmptyBorder(4, 12, 4, 12));
            JPanel p = new JPanel(new java.awt.GridLayout(2, 1, 0, 1));
            p.setOpaque(false);
            p.add(nome);
            p.add(dove);
            add(p, BorderLayout.CENTER);
            add(invio, BorderLayout.EAST);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends Risultato> l, Risultato r, int indice, boolean scelta, boolean fuoco) {
            nome.setText(r.titolo());
            dove.setText(r.sotto());
            invio.setVisible(scelta);
            setOpaque(true);
            setBackground(scelta ? SchedaUI.Misto(MascheraUI.ColoreScheda(), GUI_Menu.Blu(), com.formdev.flatlaf.FlatLaf.isLafDark() ? 0.68 : 0.88) : MascheraUI.ColoreScheda());
            setToolTipText(((JComponent) nome).getPreferredSize().width > l.getWidth() - 40 ? SchedaUI.Suggerimento(r.titolo()) : null);
            return this;
        }
    }
}
