package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JPanel;
import javax.swing.JRadioButton;

/** Una scelta fra poche righe, ognuna con un titolo e una spiegazione. Sono pulsanti a scelta veri: si cambiano anche con le frecce, e si legge il titolo. */
final class SceltaARighe extends JPanel {

    private static final long serialVersionUID = 1L;

    private final List<JRadioButton> pulsanti = new ArrayList<>();
    private final List<JPanel> righe = new ArrayList<>();

    /**
     * @param voci titolo e spiegazione di ogni riga
     * @param scelta quella accesa
     * @param cambia riceve il numero della riga scelta
     */
    SceltaARighe(List<String[]> voci, int scelta, IntConsumer cambia) {
        super(new SchedaUI.Pila(6));
        setOpaque(false);
        ButtonGroup g = new ButtonGroup();
        for (int i = 0; i < voci.size(); i++) {
            int n = i;
            JRadioButton b = new JRadioButton("", i == scelta);
            b.getAccessibleContext().setAccessibleName(voci.get(i)[0]);
            b.setOpaque(false);
            g.add(b);
            b.addItemListener(e -> {
                Colora();
                if (b.isSelected()) cambia.accept(n);
            });
            JPanel r = new JPanel(new BorderLayout(10, 0));
            r.add(ImportUI.AlCentro(b), BorderLayout.WEST);
            r.add(ImportUI.DueRighe(voci.get(i)[0], voci.get(i)[1]), BorderLayout.CENTER);
            r.addMouseListener(new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    b.setSelected(true);
                    b.requestFocusInWindow();
                }
            });
            pulsanti.add(b);
            righe.add(r);
            add(r);
        }
        Colora();
    }

    private void Colora() {
        for (int i = 0; i < righe.size(); i++) {
            boolean si = pulsanti.get(i).isSelected();
            Color fondo = MascheraUI.ColoreScheda();
            righe.get(i).setBackground(si ? SchedaUI.Misto(fondo, SchedaUI.Accento(), 0.84) : fondo);
            righe.get(i).setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(si ? Interruttore.Blu() : MascheraUI.ColoreBordo()), BorderFactory.createEmptyBorder(7, 9, 7, 9)));
        }
    }

    int Scelta() {
        for (int i = 0; i < pulsanti.size(); i++) if (pulsanti.get(i).isSelected()) return i;
        return -1;
    }

    void Scegli(int i) {
        pulsanti.get(i).setSelected(true);
    }

    Component Primo() {
        return pulsanti.get(Math.max(0, Scelta()));
    }
}
