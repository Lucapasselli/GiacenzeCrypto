package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSeparator;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

/**
 * La finestra «L'anno in breve» (31/12/2026), aperta da «Da dove viene» in Le mie dichiarazioni: le stesse cose della prima parte del riepilogo per la compilazione. I
 * testi e i numeri sono in {@link Principale_AnnoInBreve}, qui si disegnano soltanto. A codice, senza {@code .form}.
 */
final class GUI_AnnoInBreve extends JDialog {

    private static final long serialVersionUID = 1L;

    /** @param riepilogo prepara il PDF del riepilogo per la compilazione */
    static void Apri(Principale_AnnoInBreve.Pagina pagina, Runnable riepilogo, Window owner) {
        new GUI_AnnoInBreve(pagina, riepilogo, owner).setVisible(true);
    }

    private GUI_AnnoInBreve(Principale_AnnoInBreve.Pagina pagina, Runnable riepilogo, Window owner) {
        super(owner, Principale_AnnoInBreve.TITOLO, ModalityType.APPLICATION_MODAL);
        Pannello p = ImportUI.Pronto(new Pannello(pagina, () -> {
            dispose();
            riepilogo.run();
        }, this::dispose));
        ImportUI.Prepara(this, p, 980, 760, owner, this::dispose);
        SwingUtilities.invokeLater(p.chiudi::requestFocusInWindow);
    }

    /** Il contenuto, senza la finestra: i test lo costruiscono senza schermo. */
    static final class Pannello extends JPanel {

        private static final long serialVersionUID = 1L;
        final JButton chiudi;

        Pannello(Principale_AnnoInBreve.Pagina pagina, Runnable riepilogo, Runnable fine) {
            super(new BorderLayout(0, 12));
            setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));
            add(ImportUI.Testata(Principale_AnnoInBreve.TITOLO + ", " + pagina.anno(), Testuale(MascheraUI.EtichettaPiccola(pagina.sotto())),
                    ImportUI.DiTestata("Guida", "Libro", "Apre il manuale", () -> DocumentiAiuto.Apri(DocumentiAiuto.MIE_DICHIARAZIONI, "anno-in-breve"))), BorderLayout.NORTH);
            List<JComponent> pezzi = new ArrayList<>();
            pezzi.add(SezioniUI.Affiancati(3, 10, pagina.numeri().stream().map(Pannello::Numero).toArray(JComponent[]::new)));
            for (Principale_AnnoInBreve.Sezione s : pagina.sezioni()) pezzi.add(MascheraUI.Scheda(s.titolo(), Corpo(s), null));
            JPanel pila = ImportUI.Pila(10, pezzi.toArray(JComponent[]::new));
            pila.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 8));
            add(ImportUI.Scorri(pila), BorderLayout.CENTER);
            chiudi = ImportUI.Pulsante("Chiudi", "Annulla", false, 38, fine);
            add(ImportUI.Piede(SezioniUI.Nota("Le stesse cose sono all'inizio del riepilogo per la compilazione, il PDF con i righi da scrivere nel modulo."),
                    ImportUI.Pulsante("Riepilogo per la compilazione", "Documento", false, 38, riepilogo), chiudi), BorderLayout.SOUTH);
        }

        private static JPanel Numero(Principale_AnnoInBreve.Numero n) {
            JPanel p = Bordo(0, 2);
            p.add(Testuale(Grande(n.valore(), 7f)), BorderLayout.NORTH);
            p.add(SezioniUI.Nota(n.sotto()), BorderLayout.CENTER);
            return MascheraUI.Scheda(n.nome(), p, null);
        }

        /** La tabella della sezione, una riga per voce con la spiegazione sotto il nome, e il testo. */
        private static JPanel Corpo(Principale_AnnoInBreve.Sezione s) {
            JPanel griglia = new JPanel(new GridBagLayout());
            griglia.setOpaque(false);
            GridBagConstraints g = new GridBagConstraints();
            g.gridy = 0;
            int colonne = s.colonne().length;
            //con gli importi l'intestazione serve a leggerli, un elenco o un vocabolario si leggono da soli
            if (s.importi()) {
                for (int c = 0; c < colonne; c++) {
                    JLabel t = MascheraUI.EtichettaPiccola(c == 0 ? "" : s.colonne()[c]);
                    griglia.add(t, Cella(g, c, s.importi(), 0));
                }
                g.gridy++;
            }
            for (int r = 0; r < s.righe().size(); r++) {
                Principale_AnnoInBreve.Riga x = s.righe().get(r);
                boolean totale = s.conTotale() && r == s.righe().size() - 1;
                if (r > 0 || s.importi()) {
                    GridBagConstraints l = new GridBagConstraints();
                    l.gridy = g.gridy++;
                    l.gridwidth = Math.max(1, colonne);
                    l.fill = GridBagConstraints.HORIZONTAL;
                    griglia.add(new JSeparator(), l);
                }
                JPanel nome = Bordo(0, 1);
                nome.add(Testuale(SezioniUI.Grassetto(x.nome(), 0)), BorderLayout.NORTH);
                if (!x.sotto().isEmpty()) nome.add(SezioniUI.Nota(x.sotto()), BorderLayout.CENTER);
                griglia.add(nome, Cella(g, 0, s.importi() || colonne == 1, 4));
                for (int c = 0; c < x.valori().length; c++) {
                    JComponent v = !s.importi() ? GUI_Dashboard.TestoACapo(x.valori()[c]) : totale ? SezioniUI.Grassetto(x.valori()[c], 0) : new JLabel(x.valori()[c]);
                    griglia.add(v, Cella(g, c + 1, s.importi(), 4));
                }
                g.gridy++;
            }
            if (!s.testo().isEmpty()) {
                JTextArea t = GUI_Dashboard.TestoACapo(s.testo());
                GridBagConstraints k = new GridBagConstraints();
                k.gridy = g.gridy;
                k.gridwidth = Math.max(1, colonne);
                k.weightx = 1;
                k.fill = GridBagConstraints.HORIZONTAL;
                k.insets = new Insets(colonne > 0 ? 8 : 0, 0, 0, 0);
                griglia.add(t, k);
            }
            griglia.setMinimumSize(new Dimension(200, 10));
            return griglia;
        }

        /** @param largaLaPrima lo spazio che avanza va alla prima colonna (importi a destra), altrimenti alla seconda */
        private static GridBagConstraints Cella(GridBagConstraints g, int c, boolean largaLaPrima, int alto) {
            GridBagConstraints k = (GridBagConstraints) g.clone();
            k.gridx = c;
            boolean larga = largaLaPrima == (c == 0);
            k.weightx = larga ? 1 : 0;
            k.fill = larga ? GridBagConstraints.HORIZONTAL : GridBagConstraints.NONE;
            k.anchor = largaLaPrima && c > 0 ? GridBagConstraints.NORTHEAST : GridBagConstraints.NORTHWEST;
            k.insets = new Insets(alto, c == 0 ? 0 : 18, alto, 0);
            return k;
        }
    }
}
