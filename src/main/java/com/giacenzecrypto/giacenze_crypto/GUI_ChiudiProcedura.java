package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.Principale_FallimentiVista.Procedura;
import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Fatto;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Window;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

/** La finestra <i>Chiudi la procedura</i> della pagina <i>Fallimenti piattaforme</i> (27/12/2026): quando, che cosa esce senza valore e con quanto costo. */
final class GUI_ChiudiProcedura extends JDialog {

    private static final long serialVersionUID = 1L;

    private boolean chiusa;

    /** @return {@code true} se la procedura è chiusa (i movimenti sono cambiati) */
    static boolean Mostra(Window owner, Procedura p, List<String> presentati) {
        GUI_ChiudiProcedura d = new GUI_ChiudiProcedura(owner, p, presentati);
        d.setVisible(true);
        return d.chiusa;
    }

    private GUI_ChiudiProcedura(Window owner, Procedura procedura, List<String> presentati) {
        super(owner, "Chiudi la procedura", ModalityType.APPLICATION_MODAL);
        Pannello p = new Pannello(procedura, presentati, () -> ImportUI.Riadatta(this));
        JButton annulla = ImportUI.Pulsante("Annulla", "Annulla", false, 38, this::dispose);
        p.chiudi.addActionListener(e -> {
            chiusa = p.Chiudi();
            if (chiusa) dispose();
        });
        p.add(ImportUI.Pronto(ImportUI.Piede(null, annulla, p.chiudi)), BorderLayout.SOUTH);
        ImportUI.PreparaSuMisura(this, p, 640, owner);
        SwingUtilities.invokeLater(p.quando::requestFocusInWindow);
    }

    /** La finestra senza la finestra. */
    static final class Pannello extends JPanel {
        private static final long serialVersionUID = 1L;
        final JTextField quando = new JTextField();
        final JButton chiudi = ImportUI.Pulsante("Chiudi la procedura", "Chiave", true, 38, () -> { });
        final JTextArea avviso = OpzioniUI.Spento("");
        private final JPanel dentro = SchedaUI.Bordo(0, 0), scheda = SchedaUI.Riquadro(dentro, 12);
        private final transient Procedura p;
        private final transient List<String> presentati;
        private final transient Runnable cambiato;

        Pannello(Procedura p, List<String> presentati, Runnable cambiato) {
            super(new BorderLayout(0, 14));
            this.p = p;
            this.presentati = presentati;
            this.cambiato = cambiato;
            setBorder(BorderFactory.createEmptyBorder(16, 20, 14, 20));
            long ultimo = Principale_Fallimenti.IstanteUltimoMovimento(p.Id());
            quando.setText(Principale_Fallimenti.IstanteItaliano(ultimo > 0 ? ultimo + 60_000 : System.currentTimeMillis()));
            quando.setPreferredSize(new Dimension(190, 34));
            quando.setToolTipText("gg/mm/aaaa hh:mm, dopo l'ultimo movimento della procedura");
            avviso.setForeground(Principale_GiacenzeaData_Maschera.Arancio());
            add(ImportUI.InColonna(12, ImportUI.Pronto(ImportUI.InColonna(12, SchedaUI.Testuale(SchedaUI.Grande("Chiudere la procedura di " + p.Nome() + "?", 5f)),
                    OpzioniUI.Spento("Si chiude quando non ti aspetti altri rimborsi."), ImportUI.Fila(8, new javax.swing.JLabel("Dal"), quando), avviso)), scheda), BorderLayout.CENTER);
            ImportUI.AlCambiare(quando, this::Mostra);
            Mostra();
        }

        private void Mostra() {
            Principale_Fallimenti.Chiusura c = Principale_Fallimenti.PreparaChiusura(p.piano(), quando.getText().trim());
            avviso.setText(c.Errore == null ? "" : c.Errore);
            avviso.setVisible(c.Errore != null);
            chiudi.setEnabled(c.Errore == null);
            List<JComponent> l = new ArrayList<>();
            if (c.Errore == null) {
                List<String> monete = new ArrayList<>();
                for (FallimentiPiattaforme.TokenCredito t : p.crediti()) {
                    BigDecimal q = t.QtaAl(Long.MAX_VALUE);
                    if (q.signum() > 0) monete.add(Principale_FallimentiVista.Quantita(q) + " " + t.MonetaOriginale);
                }
                l.add(EffettoSpostamento.Fatto("Escono senza valore " + Principale_PulizieVista.Congiungi(monete) + " di credito", "Dal giorno della chiusura non compaiono più nel W/RW e in Giacenze a data."));
                BigDecimal costo = p.CostoCheResta();
                if (costo.signum() > 0) l.add(EffettoSpostamento.Fatto("Il loro costo, " + SezioniUI.ConSimbolo(costo) + ", si perde", "Non diventa una minusvalenza."));
                l.add(EffettoSpostamento.Fatto("Se arriva un altro rimborso", "Si registra lo stesso, e la chiusura si sposta dopo."));
                int anno = Integer.parseInt(FunzioniDate.ConvertiDatadaLongAlSecondo(Principale_Fallimenti.IstanteDigitato(quando.getText().trim())).substring(0, 4));
                for (Fatto f : Principale_FallimentiVista.Presentati(presentati, anno)) l.add(EffettoSpostamento.Fatto(f.titolo(), f.testo()));
            }
            l.forEach(ImportUI::Pronto);
            SchedaUI.Metti(dentro, 9, l);
            scheda.setVisible(!l.isEmpty());
            cambiato.run();
        }

        /** @return {@code false} se non si è chiusa: il motivo è scritto nella finestra */
        boolean Chiudi() {
            String no = Principale_Fallimenti.ChiudiProcedura(p.piano(), quando.getText().trim());
            if (no == null) return true;
            avviso.setText(no);
            avviso.setVisible(true);
            cambiato.run();
            return false;
        }
    }
}
