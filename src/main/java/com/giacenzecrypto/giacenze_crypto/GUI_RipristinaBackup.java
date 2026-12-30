package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.Backup_Restore.Gruppo;
import com.giacenzecrypto.giacenze_crypto.Backup_Restore.Manifest;
import com.giacenzecrypto.giacenze_crypto.Principale_BackupVista.Voce;
import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Fatto;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.Window;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

/** La finestra <i>Ripristina</i> della pagina <i>Backup e ripristino</i> (27/12/2026): che cosa rimettere, com'è adesso e com'è nel backup, e che cosa succede. Non ripristina niente. */
final class GUI_RipristinaBackup extends JDialog {

    private static final long serialVersionUID = 1L;

    /** @param salva salvare prima i movimenti, così stanno nel backup di com'è adesso */
    record Scelte(Set<Gruppo> gruppi, boolean salva) {
    }

    private transient Scelte risposta;

    /**
     * @param movimenti vedi {@link MovimentiDaSalvare#Rispetto}, {@code null} se non si sono potuti leggere
     * @return {@code null} se l'utente ha rinunciato
     */
    static Scelte Chiedi(Window owner, Manifest m, Backup_Restore.Controllo c, Backup_Compatibilita.Verdetto v, int[] movimenti, MovimentiDaSalvare.Differenze daSalvare) {
        GUI_RipristinaBackup d = new GUI_RipristinaBackup(owner, m, c, v, movimenti, daSalvare);
        d.setVisible(true);
        return d.risposta;
    }

    private GUI_RipristinaBackup(Window owner, Manifest m, Backup_Restore.Controllo c, Backup_Compatibilita.Verdetto v, int[] movimenti, MovimentiDaSalvare.Differenze daSalvare) {
        super(owner, "Ripristina", ModalityType.APPLICATION_MODAL);
        Pannello p = new Pannello(m, Principale_BackupVista.Voci(m, c), v, movimenti, daSalvare, () -> ImportUI.Riadatta(this));
        JButton annulla = ImportUI.Pulsante("Annulla", "Annulla", false, 38, this::dispose);
        p.ripristina.addActionListener(e -> {
            risposta = p.Risposta();
            dispose();
        });
        p.add(ImportUI.Pronto(ImportUI.Piede(null, annulla, p.ripristina)), BorderLayout.SOUTH);
        //Nessun pulsante predefinito: Invio non deve sostituire i dati, e nel tema Scuro Annulla sembrerebbe quello da premere
        ImportUI.PreparaSuMisura(this, p, 700, owner);
        javax.swing.SwingUtilities.invokeLater(annulla::requestFocusInWindow);
    }

    /** La domanda senza la finestra. */
    static final class Pannello extends JPanel {
        private static final long serialVersionUID = 1L;
        final Map<Gruppo, JCheckBox> caselle = new EnumMap<>(Gruppo.class);
        final JButton ripristina = ImportUI.Pulsante("Ripristina", "Ripristina", true, 38, () -> { });
        final JCheckBox salva = PulizieUI.Casella("", true);
        private final JPanel fatti = SchedaUI.Bordo(0, 0), nonSalvati;
        private final transient Manifest m;
        private final transient Backup_Compatibilita.Verdetto v;
        private final transient int[] movimenti;
        private final transient Runnable cambiato;
        private final boolean daSalvare;

        Pannello(Manifest m, List<Voce> voci, Backup_Compatibilita.Verdetto v, int[] movimenti, MovimentiDaSalvare.Differenze daSalvare, Runnable cambiato) {
            super(new BorderLayout(0, 14));
            this.m = m;
            this.v = v;
            this.movimenti = movimenti;
            this.cambiato = cambiato;
            this.daSalvare = !daSalvare.Nessuna();
            setBorder(BorderFactory.createEmptyBorder(16, 20, 14, 20));
            JPanel griglia = ImportUI.InColonna(4, Riga(MascheraUI.EtichettaPiccola("Che cosa rimettere"), MascheraUI.EtichettaPiccola("Adesso"), MascheraUI.EtichettaPiccola("Nel backup")));
            for (Voce x : voci) {
                JCheckBox c = PulizieUI.Casella(x.nome(), x.scelto());
                c.setEnabled(x.presente());
                c.addActionListener(e -> Mostra());
                caselle.put(x.gruppo(), c);
                JLabel ora = new JLabel(x.adesso()), nel = x.Diversa() ? SchedaUI.Grande(x.nel(), 0f) : new JLabel(x.nel());
                if (!x.presente()) for (JLabel l : List.of(ora, nel)) l.setForeground(MascheraUI.ColoreSecondario());
                griglia.add(Riga(c, ora, nel));
            }
            nonSalvati = GUI_FaiBackup.NonSalvati(daSalvare, "Ripristinando i movimenti non ci sarà più.", "Ripristinando i movimenti non ci saranno più.", salva);
            salva.setText(daSalvare.Quante() == 1 ? "Salvala prima, così resta nel backup di com'è adesso" : "Salvale prima, così restano nel backup di com'è adesso");
            JPanel dentro = ImportUI.InColonna(12, MascheraUI.Colonna(2, OpzioniUI.Titolone("Ripristina il backup del " + Principale_BackupVista.Data(m.Creato), 5f),
                    OpzioniUI.Spento(m.Nota.isEmpty() ? "Quello che scegli prende il posto dei dati di adesso." : "«" + m.Nota + "»\nQuello che scegli prende il posto dei dati di adesso.")), griglia, nonSalvati);
            add(ImportUI.InColonna(12, ImportUI.Pronto(dentro), SchedaUI.Riquadro(fatti, 12)), BorderLayout.CENTER);
            Mostra();
        }

        /** Il nome prende quello che i numeri lasciano. */
        private static JPanel Riga(JComponent nome, JLabel... numeri) {
            JPanel r = SchedaUI.Bordo(8, 0), n = new JPanel(new GridLayout(1, 0, 8, 0));
            n.setOpaque(false);
            for (JLabel l : numeri) {
                l.setHorizontalAlignment(SwingConstants.RIGHT);
                n.add(l);
            }
            n.setPreferredSize(new Dimension(300, 24));
            r.add(nome, BorderLayout.CENTER);
            r.add(n, BorderLayout.EAST);
            return r;
        }

        private Set<Gruppo> Scelti() {
            Set<Gruppo> s = EnumSet.noneOf(Gruppo.class);
            caselle.forEach((g, c) -> {
                if (c.isEnabled() && c.isSelected()) s.add(g);
            });
            return s;
        }

        private void Mostra() {
            Set<Gruppo> s = Scelti();
            ripristina.setEnabled(!s.isEmpty());
            nonSalvati.setVisible(daSalvare && s.contains(Gruppo.MOVIMENTI));
            List<JComponent> l = new ArrayList<>();
            if (s.isEmpty()) l.add(OpzioniUI.Spento("Scegli almeno una cosa da rimettere."));
            else for (Fatto f : Principale_BackupVista.PrimaDiRipristinare(m, s, movimenti, v)) l.add(EffettoSpostamento.Fatto(f.titolo(), f.testo()));
            for (JComponent c : l) ImportUI.Pronto(c);
            SchedaUI.Metti(fatti, 9, l);
            cambiato.run();
        }

        Scelte Risposta() {
            Set<Gruppo> s = Scelti();
            return new Scelte(s, s.contains(Gruppo.MOVIMENTI) && daSalvare && salva.isSelected());
        }
    }
}
