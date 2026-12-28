package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.Principale_FallimentiVista.Procedura;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.Window;
import java.math.BigDecimal;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

/** La finestra <i>Correggi i dati</i> della pagina <i>Fallimenti piattaforme</i> (27/12/2026): il credito ammesso in dollari e il recupero atteso di una procedura, che prima si scrivevano solo creandola. */
final class GUI_DatiProcedura extends JDialog {

    private static final long serialVersionUID = 1L;

    private boolean cambiati;

    /** @return {@code true} se i dati sono cambiati: diventano definitivi con il Salva dei movimenti */
    static boolean Mostra(Window owner, Procedura p) {
        GUI_DatiProcedura d = new GUI_DatiProcedura(owner, p);
        d.setVisible(true);
        return d.cambiati;
    }

    private GUI_DatiProcedura(Window owner, Procedura procedura) {
        super(owner, "Correggi i dati", ModalityType.APPLICATION_MODAL);
        Pannello p = new Pannello(procedura, () -> ImportUI.Riadatta(this));
        JButton annulla = ImportUI.Pulsante("Annulla", "Annulla", false, 38, this::dispose);
        p.cambia.addActionListener(e -> {
            cambiati = p.Cambia();
            if (cambiati) dispose();
        });
        p.add(ImportUI.Pronto(ImportUI.Piede(null, annulla, p.cambia)), BorderLayout.SOUTH);
        getRootPane().setDefaultButton(p.cambia);
        ImportUI.PreparaSuMisura(this, p, 620, owner);
        SwingUtilities.invokeLater(p.dollari::requestFocusInWindow);
    }

    /** La finestra senza la finestra. */
    static final class Pannello extends JPanel {
        private static final long serialVersionUID = 1L;
        final JTextField dollari = new JTextField(), atteso = new JTextField();
        final JButton cambia = ImportUI.Pulsante("Cambia i dati", "Conferma", true, 38, () -> { });
        final JTextArea avviso = OpzioniUI.Spento("");
        private final transient Procedura p;
        private final transient Runnable cambiato;

        Pannello(Procedura p, Runnable cambiato) {
            super(new BorderLayout(0, 14));
            this.p = p;
            this.cambiato = cambiato;
            setBorder(BorderFactory.createEmptyBorder(16, 20, 14, 20));
            dollari.setText(FormatoNumeri.PerCampo(p.piano().CreditoUSD));
            atteso.setText(Principale_FallimentiVista.PerCampo(p.piano().RecuperoAtteso));
            for (JTextField f : List.of(dollari, atteso)) {
                f.setPreferredSize(new Dimension(150, 34));
                ImportUI.AlCambiare(f, this::Controlla);
            }
            JPanel due = new JPanel(new GridLayout(1, 0, 12, 0));
            due.setOpaque(false);
            due.add(MascheraUI.Campo("Credito in dollari", dollari));
            due.add(MascheraUI.Campo("Recupero atteso in tutto (%)", atteso));
            avviso.setForeground(Principale_GiacenzeaData_Maschera.Arancio());
            add(ImportUI.Pronto(ImportUI.InColonna(12, SchedaUI.Testuale(SchedaUI.Grande("I dati di " + p.Nome(), 5f)), due, avviso, SchedaUI.Riquadro(MascheraUI.Colonna(9,
                    EffettoSpostamento.Fatto("Il credito in dollari", "Cambia quanto vale il credito nel W/RW e in Giacenze a data.\nLe plusvalenze e i rimborsi già registrati restano uguali."),
                    EffettoSpostamento.Fatto("Il recupero atteso", "Divide il costo fra i rimborsi, e vale per quelli che registrerai da adesso.")), 12))), BorderLayout.CENTER);
            Controlla();
        }

        String Manca() {
            if (!dollari.getText().isBlank() && Principale_FallimentiVista.Importo(dollari.getText()) == null) return "Non capisco il credito. Si scrive per esempio 33058,85.";
            BigDecimal a = Principale_FallimentiVista.LeggiPercentuale(atteso.getText());
            return a == null || a.signum() <= 0 ? "Il recupero atteso è una percentuale, per esempio 60." : "";
        }

        private void Controlla() {
            String no = Manca();
            avviso.setText(no);
            avviso.setVisible(!no.isEmpty());
            cambia.setEnabled(no.isEmpty());
            cambiato.run();
        }

        /** @return {@code false} se non è cambiato niente */
        boolean Cambia() {
            if (!Manca().isEmpty() || NumeroDubbio.Chiarisci(dollari, true, this) == NumeroDubbio.Esito.ANNULLATO) return false;
            BigDecimal d = Principale_FallimentiVista.Importo(dollari.getText()), a = Principale_FallimentiVista.LeggiPercentuale(atteso.getText());
            FallimentiPiattaforme.Procedura x = p.piano();
            x.CreditoUSD = d == null || d.signum() == 0 ? null : d;
            x.RecuperoAtteso = a;
            return FallimentiPiattaforme.ScriviProcedura(x);
        }
    }
}
