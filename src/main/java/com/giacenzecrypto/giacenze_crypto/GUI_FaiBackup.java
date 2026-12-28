package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

/** La finestra <i>Fai un backup</i> della pagina <i>Backup e ripristino</i> (27/12/2026): una nota, che cosa metterci in più e, se ci sono movimenti non salvati, se salvarli prima. Non fa il backup. */
final class GUI_FaiBackup extends JDialog {

    private static final long serialVersionUID = 1L;

    /** @param salva salvare prima i movimenti: il backup copia il file, quindi senza salvarli non ci sarebbero (B46) */
    record Scelte(Backup_Restore.OpzioniBackup opzioni, boolean salva) {
    }

    private transient Scelte risposta;

    /** @return {@code null} se l'utente ha rinunciato */
    static Scelte Chiedi(Window owner, MovimentiDaSalvare.Differenze daSalvare) {
        GUI_FaiBackup d = new GUI_FaiBackup(owner, daSalvare);
        d.setVisible(true);
        return d.risposta;
    }

    private GUI_FaiBackup(Window owner, MovimentiDaSalvare.Differenze daSalvare) {
        super(owner, "Fai un backup", ModalityType.APPLICATION_MODAL);
        Pannello p = new Pannello(daSalvare);
        JButton annulla = ImportUI.Pulsante("Annulla", "Annulla", false, 38, this::dispose), fai = ImportUI.Pulsante("Fai il backup", "Salva", true, 38, () -> {
            risposta = p.Risposta();
            dispose();
        });
        p.add(ImportUI.Pronto(ImportUI.Piede(null, annulla, fai)), BorderLayout.SOUTH);
        getRootPane().setDefaultButton(fai);
        ImportUI.PreparaSuMisura(this, p, 640, owner);
        SwingUtilities.invokeLater(p.nota::requestFocusInWindow);
    }

    /** Un avviso con il bordo arancio a sinistra e una casella. */
    static JPanel NonSalvati(MovimentiDaSalvare.Differenze d, String unaSola, String tante, JCheckBox casella) {
        JPanel s = SchedaUI.Riquadro(MascheraUI.Colonna(6, OpzioniUI.Titolone(d.Quante() == 1 ? "C'è una modifica non salvata" : "Ci sono " + Principale_SituazioneImport.Numero(d.Quante()) + " modifiche non salvate", 0f),
                OpzioniUI.Spento(d.Testo() + ".\n" + (d.Quante() == 1 ? unaSola : tante)), casella), 10);
        s.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 4, 0, 0, Principale_GiacenzeaData_Maschera.Arancio()), s.getBorder()));
        return s;
    }

    /** La domanda senza la finestra. */
    static final class Pannello extends JPanel {
        private static final long serialVersionUID = 1L;
        final JTextField nota = new JTextField();
        final JCheckBox salva = PulizieUI.Casella("", true), prezzi = PulizieUI.Casella("", false), chiavi = PulizieUI.Casella("", false), token = PulizieUI.Casella("", true);
        private final boolean daSalvare;

        Pannello(MovimentiDaSalvare.Differenze d) {
            super(new BorderLayout(0, 14));
            setBorder(BorderFactory.createEmptyBorder(16, 20, 14, 20));
            daSalvare = !d.Nessuna();
            salva.setText(d.Quante() == 1 ? "Salvala, poi fai il backup" : "Salvale, poi fai il backup");
            nota.putClientProperty("JTextField.placeholderText", "Per esempio: prima di importare un file");
            JPanel dentro = ImportUI.InColonna(12, MascheraUI.Colonna(3, OpzioniUI.Titolone("Fai un backup", 5f),
                    OpzioniUI.Spento("Dentro ci sono sempre movimenti, documenti, dichiarazioni, gruppi, opzioni, prezzi a mano e i dati Crypto.com.")));
            if (daSalvare) dentro.add(NonSalvati(d, "Il backup copia quello che è salvato, quindi senza salvarla non ci sarebbe.",
                    "Il backup copia quello che è salvato, quindi senza salvarle non ci sarebbero.", salva));
            dentro.add(MascheraUI.Campo("Una nota per riconoscerlo (se vuoi)", nota));
            dentro.add(ImportUI.InColonna(6, Opzione(prezzi, "Tutti i prezzi di mercato", "Senza, solo quelli che servono ai quadri. Con, il file è molto più grande.", null),
                    Opzione(chiavi, Backup_Restore.Gruppo.CHIAVI_API.Etichetta(), "Sono scritte in chiaro: chi ha il file può usarle.", SezioniUI.Colore.ARANCIO),
                    Opzione(token, "I token già controllati", "Così non si richiedono uno per uno.", null)));
            add(ImportUI.Pronto(dentro), BorderLayout.CENTER);
        }

        /** Si accende anche con un clic sul testo. */
        private static JComponent Opzione(JCheckBox c, String nome, String sotto, SezioniUI.Colore colore) {
            JPanel r = SchedaUI.Bordo(8, 0), testi = SchedaUI.Bordo(0, 1);
            JLabel s = MascheraUI.EtichettaPiccola(sotto);
            if (colore != null) s.setForeground(colore.Da());
            testi.add(SchedaUI.Grande(nome, 0f), BorderLayout.NORTH);
            testi.add(s, BorderLayout.CENTER);
            c.getAccessibleContext().setAccessibleName(nome);
            r.add(c, BorderLayout.WEST);
            r.add(testi, BorderLayout.CENTER);
            testi.addMouseListener(new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    if (SwingUtilities.isLeftMouseButton(e)) c.doClick(0);
                }
            });
            return SchedaUI.Riquadro(r, 8);
        }

        Scelte Risposta() {
            Backup_Restore.OpzioniBackup o = new Backup_Restore.OpzioniBackup();
            o.PrezziCompleti = prezzi.isSelected();
            o.ChiaviApi = chiavi.isSelected();
            o.CacheToken = token.isSelected();
            o.Nota = nota.getText().trim();
            return new Scelte(o, daSalvare && salva.isSelected());
        }
    }
}
