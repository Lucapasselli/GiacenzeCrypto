package com.giacenzecrypto.giacenze_crypto;

import java.awt.Cursor;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.Supplier;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;

/**
 * La casella informativa accanto a un campo che cita un rigo della dichiarazione o un codice tributo (20/12/2026): un'icona
 * <i>Info</i> che mostra la spiegazione al passaggio del mouse e la apre in una finestra con un clic, perché un tooltip sparisce
 * dopo pochi secondi. I testi sono in {@link SpiegazioniRighi}. È un'etichetta e non un pulsante: non fa niente sui dati.
 */
public final class InfoRigo {

    private InfoRigo() {
    }

    /** @return l'icona con titolo e testo fissi */
    public static JLabel Icona(String titolo, String testo) {
        return Icona(() -> titolo, () -> testo);
    }

    /**
     * @param titolo il titolo della finestra, letto al momento del clic
     * @param testo  la spiegazione, una frase per riga, letta al momento: segue l'anno scelto nella scheda
     * @return un'etichetta con l'icona Info, il tooltip e il clic che apre la spiegazione
     */
    public static JLabel Icona(Supplier<String> titolo, Supplier<String> testo) {
        JLabel l = new JLabel() {
            private static final long serialVersionUID = 1L;

            @Override
            public String getToolTipText(MouseEvent e) {
                return SpiegazioniRighi.Html(testo.get() + "\nClic per aprire la spiegazione in una finestra.");
            }
        };
        //l'SVG segue il tema da solo (filtro dei colori di FlatSVGIcon) ed è più piccolo dei 24 pixel dei pulsanti
        l.setIcon(new com.formdev.flatlaf.extras.FlatSVGIcon("Images/Info.svg", 16, 16));
        //senza un testo iniziale il ToolTipManager non registra l'etichetta e getToolTipText non viene chiamato
        l.setToolTipText("");
        l.getAccessibleContext().setAccessibleName("Spiegazione");
        l.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        l.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                Mostra(l, titolo.get(), testo.get());
            }
        });
        return l;
    }

    /** Apre la spiegazione in una finestra informativa con il solo pulsante «Chiudi». */
    public static void Mostra(java.awt.Component origine, String titolo, String testo) {
        AppDialog.builder(origine == null ? null : SwingUtilities.getWindowAncestor(origine))
                .windowTitle("Spiegazione")
                .bodyTitle(titolo)
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.INFO)
                .message("")
                .details(SpiegazioniRighi.HtmlSenzaTag(testo))
                .action(AppDialog.DialogAction.builder("chiudi", "Chiudi").role(AppDialog.ActionRole.PRIMARY).build())
                .showDialog();
    }

    /** Mette a un campo la stessa spiegazione come tooltip, una frase per riga. */
    public static void Suggerimento(JComponent c, String testo) {
        c.setToolTipText(SpiegazioniRighi.Html(testo));
    }
}
