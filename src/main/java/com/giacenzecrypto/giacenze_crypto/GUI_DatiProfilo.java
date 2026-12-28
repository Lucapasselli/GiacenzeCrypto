package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.ProfiliUtente.DatiAnagrafici;
import com.giacenzecrypto.giacenze_crypto.ProfiliUtente.DatiContribuente;
import com.giacenzecrypto.giacenze_crypto.ProfiliUtente.Profilo;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.KeyboardFocusManager;
import java.awt.Window;
import java.io.IOException;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

/**
 * La finestra <i>I dati del profilo</i> (27/12/2026): il nome del profilo e i dati del contribuente. Prima si chiudeva e poi controllava, e un campo sbagliato faceva perdere tutto quello che si
 * era scritto (B74): qui l'errore si legge mentre si scrive, e finché c'è non si può salvare.
 */
final class GUI_DatiProfilo extends JDialog {

    private static final long serialVersionUID = 1L;

    private boolean cambiati;

    /** @return {@code true} se i dati sono stati scritti */
    static boolean Mostra(Window owner, Profilo profilo) {
        GUI_DatiProfilo d = new GUI_DatiProfilo(owner, profilo);
        d.setVisible(true);
        return d.cambiati;
    }

    private GUI_DatiProfilo(Window owner, Profilo profilo) {
        super(owner, "I dati del profilo", ModalityType.APPLICATION_MODAL);
        Pannello p = new Pannello(VarStatiche.getCartellaComune(), profilo, () -> ImportUI.Riadatta(this));
        JButton annulla = ImportUI.Pulsante("Annulla", "Annulla", false, 38, this::dispose);
        p.salva.addActionListener(e -> {
            String no = p.Salva();
            cambiati = no.isEmpty();
            if (cambiati) dispose();
            else Messaggi.WarningMessage("I dati del profilo", "I dati non sono stati salvati", no, this);
        });
        p.add(ImportUI.Pronto(ImportUI.Piede(null, annulla, p.salva)), BorderLayout.SOUTH);
        getRootPane().setDefaultButton(p.salva);
        ImportUI.PreparaSuMisura(this, p, 760, owner);
        SwingUtilities.invokeLater(p.nomeProfilo::requestFocusInWindow);
    }

    /** La finestra senza la finestra. */
    static final class Pannello extends JPanel {
        private static final long serialVersionUID = 1L;

        private final String comune;
        private final transient Profilo profilo;
        private final transient Runnable cambiato;
        final JTextField nomeProfilo = new JTextField(), nome = new JTextField(), cognome = new JTextField(), codiceFiscale = new JTextField(), dataNascita = new JTextField(), comuneNascita = new JTextField(),
                provinciaNascita = new JTextField(), comuneDomicilio = new JTextField(), provinciaDomicilio = new JTextField(), indirizzo = new JTextField();
        final JComboBox<String> sesso = new JComboBox<>(new String[] {"", "M", "F"});
        final JTextArea note = new JTextArea(2, 30), avviso = GUI_NuovoProfilo.Pannello.Errore();
        final JButton salva = ImportUI.Pulsante("Salva i dati", "Salva", true, 38, () -> { });

        Pannello(String comune, Profilo profilo, Runnable cambiato) {
            super(new BorderLayout(0, 14));
            this.comune = comune;
            this.profilo = profilo;
            this.cambiato = cambiato;
            setBorder(BorderFactory.createEmptyBorder(16, 20, 14, 20));
            DatiContribuente d = profilo.dati();
            DatiAnagrafici a = d.anagrafica();
            nomeProfilo.setText(profilo.nome());
            nome.setText(d.nome());
            cognome.setText(d.cognome());
            codiceFiscale.setText(d.codiceFiscale());
            dataNascita.setText(a.nascita() == null ? "" : FunzioniDate.DataItaliana(a.nascita().toString()));
            dataNascita.putClientProperty("JTextField.placeholderText", "gg/mm/aaaa");
            sesso.setSelectedItem(a.sesso());
            comuneNascita.setText(a.comuneNascita());
            provinciaNascita.setText(a.provinciaNascita());
            comuneDomicilio.setText(a.comuneDomicilio());
            provinciaDomicilio.setText(a.provinciaDomicilio());
            indirizzo.setText(a.indirizzo());
            note.setText(d.note());
            note.setLineWrap(true);
            note.setWrapStyleWord(true);
            //Tab sposta il fuoco invece di inserire una tabulazione
            note.setFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, null);
            note.setFocusTraversalKeys(KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, null);
            for (JTextField f : Campi()) {
                f.setPreferredSize(new Dimension(120, 34));
                ImportUI.AlCambiare(f, this::Controlla);
            }
            sesso.setPreferredSize(new Dimension(120, 34));
            ImportUI.AlCambiare(note, this::Controlla);
            JScrollPane scorriNote = new JScrollPane(note);
            JPanel persona = MascheraUI.Scheda("Il contribuente", ImportUI.InColonna(9, OpzioniUI.Spento("Nome, cognome e codice fiscale si leggono nelle dichiarazioni che prepari da adesso."),
                    GUI_NuovoProfilo.Pannello.Due(MascheraUI.Campo("Nome", nome), MascheraUI.Campo("Cognome", cognome), MascheraUI.Campo("Codice fiscale", codiceFiscale))), null);
            JPanel f24 = MascheraUI.Scheda("Per il modello F24", ImportUI.InColonna(9, OpzioniUI.Spento("Questi servono solo a compilare il modello F24, e non compaiono altrove."),
                    GUI_NuovoProfilo.Pannello.Due(MascheraUI.Campo("Data di nascita", dataNascita), MascheraUI.Campo("Sesso", sesso)),
                    ConProvincia(MascheraUI.Campo("Comune di nascita", comuneNascita), MascheraUI.Campo("Provincia", provinciaNascita)),
                    ConProvincia(MascheraUI.Campo("Comune del domicilio fiscale", comuneDomicilio), MascheraUI.Campo("Provincia", provinciaDomicilio)), MascheraUI.Campo("Via e numero civico", indirizzo),
                    OpzioniUI.Spento("La provincia si scrive con due lettere, EE per l'estero.")), null);
            JPanel tutto = ImportUI.InColonna(11, MascheraUI.Campo("Nome del profilo", nomeProfilo), persona, f24, MascheraUI.Campo("Note, si vedono solo in questa pagina", scorriNote), avviso);
            add(ImportUI.Pronto(tutto), BorderLayout.CENTER);
            Controlla();
        }

        private List<JTextField> Campi() {
            return List.of(nomeProfilo, nome, cognome, codiceFiscale, dataNascita, comuneNascita, provinciaNascita, comuneDomicilio, provinciaDomicilio, indirizzo);
        }

        private static JPanel ConProvincia(JPanel comune, JPanel provincia) {
            JPanel p = new JPanel(new BorderLayout(12, 0));
            p.setOpaque(false);
            provincia.setPreferredSize(new Dimension(120, provincia.getPreferredSize().height));
            p.add(comune, BorderLayout.CENTER);
            p.add(provincia, BorderLayout.EAST);
            return p;
        }

        private DatiContribuente Dati() throws IOException {
            return ProfiliUtente.DatiValidi(nome.getText(), cognome.getText(), codiceFiscale.getText(), note.getText(), new DatiAnagrafici(dataNascita.getText(), String.valueOf(sesso.getSelectedItem()),
                    comuneNascita.getText(), provinciaNascita.getText(), comuneDomicilio.getText(), provinciaDomicilio.getText(), indirizzo.getText()));
        }

        /** Il primo errore, vuoto se si può salvare. */
        String NonVa() {
            String n = ProfiliUtente.NomeValido(nomeProfilo.getText());
            if (n == null) return nomeProfilo.getText().isBlank() ? "Il profilo ha bisogno di un nome." : "Il nome del profilo è più lungo di " + ProfiliUtente.NOME_MAX + " caratteri.";
            if (ProfiliUtente.NomeGiaUsato(ProfiliUtente.Leggi(comune), n, profilo.id())) return "C'è già un profilo con questo nome.";
            try {
                Dati();
                return "";
            } catch (IOException e) {
                return e.getMessage();
            }
        }

        private void Controlla() {
            String no = NonVa();
            avviso.setText(no);
            avviso.setVisible(!no.isEmpty());
            salva.setEnabled(no.isEmpty());
            cambiato.run();
        }

        /** @return che cosa non è riuscito, vuoto se i dati sono scritti */
        String Salva() {
            try {
                ProfiliUtente.ModificaDati(comune, profilo.id(), nomeProfilo.getText(), Dati());
            } catch (IOException e) {
                return e.getMessage();
            }
            if (profilo.id().equals(ProfiliUtente.Aperto().id())) {
                Profilo p = ProfiliUtente.Leggi(comune).Trova(profilo.id());
                if (p != null) ProfiliUtente.ImpostaAperto(p, null);
            }
            return "";
        }
    }
}
