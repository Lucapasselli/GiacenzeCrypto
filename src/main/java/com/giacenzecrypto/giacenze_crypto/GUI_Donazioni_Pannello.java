package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.PulizieUI.*;
import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.HierarchyEvent;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;

/** La pagina <i>Donazioni</i> di Opzioni, scritta a mano (27/12/2026). Il disegno di ogni riquadro porta lo stesso indirizzo del pulsante ({@code GUI_Donazioni_PannelloTest}). */
final class GUI_Donazioni_Pannello extends JPanel {

    private static final long serialVersionUID = 1L;

    /** @param immagine il QR fra le immagini del programma. @param valore l'indirizzo da copiare, o la pagina da aprire */
    record Modo(String nome, String spiega, String immagine, String valore) {
        boolean Pagina() {
            return valore.startsWith("https://");
        }
    }

    static final List<Modo> MODI = List.of(
            new Modo("Ethereum e compatibili", "Anche Binance Smart Chain, Base, Arbitrum e Cronos.", "qrcode_ethereum", "0x71455FFf799e529b770c3C8A8F2F6691dc4FAadb"),
            new Modo("Solana", "Solo sulla rete Solana.", "qrcode_solana", "D8sSnGNSZTkEMGba4yRLR4oZ8zTjdR9JdC9DGF3SkqLd"),
            new Modo("PayPal", "Con la carta o con il conto PayPal.", "qrcode_paypal", "https://paypal.me/GiacenzeCrypto?country.x=IT&locale.x=it_IT"));

    private final List<JButton> pulsanti = new ArrayList<>();

    GUI_Donazioni_Pannello() {
        super(new BorderLayout(0, 12));
        setBorder(BorderFactory.createEmptyBorder(14, 18, 12, 18));
        add(TestataPagina("Donazioni", "Il programma è libero e gratuito. Se ti è utile, puoi aiutare a mantenerlo."), BorderLayout.NORTH);
        List<JPanel> riquadri = new ArrayList<>();
        for (Modo m : MODI) riquadri.add(Riquadro(Dentro(m), 14));
        JPanel tutto = new JPanel(new Pila(12)) {
            private static final long serialVersionUID = 1L;

            @Override
            public Dimension getPreferredSize() {
                return new Dimension(1080, super.getPreferredSize().height);
            }
        };
        tutto.setOpaque(false);
        tutto.add(SezioniUI.Affiancati(3, 12, riquadri.toArray(JPanel[]::new)));
        tutto.add(OpzioniUI.Spento("Una donazione non sblocca niente: tutte le funzioni sono già di tutti."));
        JPanel stretto = Bordo(0, 0), alto = Bordo(0, 0);
        stretto.add(tutto, BorderLayout.WEST);
        alto.add(stretto, BorderLayout.NORTH);
        add(ImportUI.Scorri(alto), BorderLayout.CENTER);
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) for (int i = 0; i < pulsanti.size(); i++) Testo(pulsanti.get(i), MODI.get(i), false);
        });
        Icone.AdattaIconeAlTema(this);
    }

    private JPanel Dentro(Modo m) {
        JLabel qr = new JLabel(new ImageIcon(GUI_Donazioni_Pannello.class.getResource("/Images/" + m.immagine() + ".png")));
        qr.getAccessibleContext().setAccessibleName("Codice QR di " + m.nome());
        JButton b = OpzioniUI.Pulsante(" ", m.Pagina() ? "ApriLink" : "Copia", false, () -> Usa(m));
        Testo(b, m, false);
        pulsanti.add(b);
        JPanel p = new JPanel(new Pila(9));
        p.setOpaque(false);
        p.add(OpzioniUI.Titolone(m.nome(), 4f));
        p.add(OpzioniUI.Spento(m.spiega()));
        p.add(qr);
        p.add(b);
        return p;
    }

    private static void Testo(JButton b, Modo m, boolean copiato) {
        b.setText(m.Pagina() ? "Apri " + m.nome() : copiato ? "Copiato" : "Copia l'indirizzo");
    }

    private void Usa(Modo m) {
        if (m.Pagina()) {
            Funzioni.ApriWeb(m.valore());
            return;
        }
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(m.valore()), null);
        JButton b = pulsanti.get(MODI.indexOf(m));
        Testo(b, m, true);
        Timer t = new Timer(2500, e -> Testo(b, m, false));
        t.setRepeats(false);
        t.start();
    }

    /** Per i test e le prove. */
    List<JButton> Pulsanti_() {
        return pulsanti;
    }
}
