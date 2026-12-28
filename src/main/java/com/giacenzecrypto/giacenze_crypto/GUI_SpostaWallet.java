package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.Principale_GruppiVista.Destinazione;
import com.giacenzecrypto.giacenze_crypto.Principale_GruppiVista.Gruppo;
import com.giacenzecrypto.giacenze_crypto.Principale_GruppiVista.Wallet;
import java.awt.BorderLayout;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

/** La domanda «dove va questo wallet?» della pagina <i>Gruppi wallet</i>: un gruppo proposto, uno che c'è già o uno nuovo, con che cosa cambierebbe. Non scrive niente. */
final class GUI_SpostaWallet extends JDialog {

    private static final long serialVersionUID = 1L;

    /** @param nomeNuovo il nome da dare al gruppo, {@code null} se ne ha già uno */
    record Dove(String gruppo, String nomeNuovo) {
    }

    private transient Dove risposta;

    /** @return {@code null} se l'utente ha rinunciato */
    static Dove Chiedi(Window owner, List<Wallet> wallet, Gruppo adesso, List<Gruppo> gruppi, List<String> presentati, List<String> presentatiRt) {
        GUI_SpostaWallet d = new GUI_SpostaWallet(owner, wallet, adesso, gruppi, presentati, presentatiRt);
        d.setVisible(true);
        return d.risposta;
    }

    private GUI_SpostaWallet(Window owner, List<Wallet> wallet, Gruppo adesso, List<Gruppo> gruppi, List<String> presentati, List<String> presentatiRt) {
        super(owner, "Sposta in un altro gruppo", ModalityType.APPLICATION_MODAL);
        Pannello p = new Pannello(wallet, adesso, gruppi, presentati, presentatiRt, () -> ImportUI.Riadatta(this));
        JButton annulla = ImportUI.Pulsante("Annulla", "Annulla", false, 38, this::dispose);
        p.sposta.addActionListener(e -> {
            risposta = p.Risposta();
            if (risposta != null) dispose();
        });
        p.add(ImportUI.Pronto(ImportUI.Piede(null, annulla, p.sposta)), BorderLayout.SOUTH);
        getRootPane().setDefaultButton(p.sposta);
        ImportUI.PreparaSuMisura(this, p, 640, owner);
        SwingUtilities.invokeLater(p.scelta.Primo()::requestFocusInWindow);
    }

    /** La domanda senza la finestra. */
    static final class Pannello extends JPanel {
        private static final long serialVersionUID = 1L;
        private static final int PROPOSTA = 0, ESISTENTE = 1, NUOVO = 2;

        private final transient List<Gruppo> gruppi;
        private final transient List<String> wallet, presentati, presentatiRt;
        private final transient List<Destinazione> elenco = new ArrayList<>();
        private final transient Destinazione proposta;
        private final List<Integer> righe = new ArrayList<>();
        private final transient Runnable cambiato;
        final SceltaARighe scelta;
        final JComboBox<String> quale = new JComboBox<>();
        final JTextField nome = new JTextField();
        final JButton sposta = ImportUI.Pulsante("Sposta", "FrecceContrapposte", true, 38, () -> { });
        private final JPanel campoQuale = MascheraUI.Campo("Quale gruppo", quale), campoNome = MascheraUI.Campo("Come si chiama", nome);
        private final JTextArea avviso = GUI_Dashboard.TestoACapo("");
        private final EffettoSpostamento effetto;
        private final JPanel schedaEffetto;
        private boolean pronto;

        Pannello(List<Wallet> wallet, Gruppo adesso, List<Gruppo> gruppi, List<String> presentati, List<String> presentatiRt, Runnable cambiato) {
            super(new BorderLayout(0, 14));
            this.gruppi = gruppi;
            this.wallet = wallet.stream().map(Wallet::nome).toList();
            this.presentati = presentati;
            this.presentatiRt = presentatiRt;
            this.cambiato = cambiato;
            setBorder(javax.swing.BorderFactory.createEmptyBorder(16, 20, 14, 20));
            Destinazione p = null;
            for (Wallet w : wallet) {
                Destinazione x = Principale_GruppiVista.Proposta(w, gruppi);
                //con più wallet si propone solo se vanno tutti nello stesso posto
                if (x == null || x.id().equals(adesso.id()) || p != null && !p.id().equals(x.id())) {
                    p = null;
                    break;
                }
                p = x;
            }
            proposta = p;
            boolean nuovo = false;
            for (Destinazione d : Principale_GruppiVista.Destinazioni(gruppi, adesso.id())) {
                if (d.id() == null) nuovo = true;
                else if (p == null || !d.id().equals(p.id())) elenco.add(d);
            }
            quale.addItem("Scegli un gruppo");
            for (Destinazione d : elenco) quale.addItem(d.nome() + ", " + Principale_GruppiVista.Minuscola(d.perche()));
            List<String[]> voci = new ArrayList<>();
            if (p != null) Voce(voci, PROPOSTA, p.nome(), p.perche());
            Voce(voci, ESISTENTE, "Un gruppo che c'è già", "Uno che usi, o quello di un exchange conosciuto");
            if (nuovo) Voce(voci, NUOVO, "Un gruppo nuovo", "Gli dai tu il nome, per esempio Trezor");
            scelta = new SceltaARighe(voci, 0, i -> Mostra());
            effetto = new EffettoSpostamento(cambiato, true);
            avviso.setForeground(Principale_GiacenzeaData_Maschera.Arancio());
            String titolo = wallet.size() == 1 ? "Dove va " + wallet.get(0).Nome() + "?" : "Dove vanno i " + wallet.size() + " wallet?";
            JPanel dentro = ImportUI.InColonna(12, MascheraUI.Colonna(2, OpzioniUI.Titolone(titolo, 5f), OpzioniUI.Spento("Adesso " + (wallet.size() == 1 ? "è" : "sono") + " in " + adesso.nome() + ".")), scelta, campoQuale, campoNome, avviso);
            ImportUI.Pronto(dentro);
            schedaEffetto = MascheraUI.Scheda("Che cosa cambia", effetto, null);
            add(ImportUI.InColonna(12, dentro, schedaEffetto), BorderLayout.CENTER);
            quale.addActionListener(e -> Mostra());
            ImportUI.AlCambiare(nome, this::Controlla);
            pronto = true;
            Mostra();
        }

        private void Voce(List<String[]> voci, int quale, String titolo, String sotto) {
            righe.add(quale);
            voci.add(new String[] {titolo, sotto});
        }

        private int Quale() {
            return righe.get(scelta.Scelta());
        }

        private void Mostra() {
            if (!pronto) return;
            campoQuale.setVisible(Quale() == ESISTENTE);
            campoNome.setVisible(Quale() == NUOVO);
            Controlla();
            schedaEffetto.setVisible(Gruppo() != null);
            effetto.Mostra(wallet, Gruppo(), presentati, presentatiRt);
        }

        private String Gruppo() {
            return switch (Quale()) {
                case PROPOSTA -> proposta.id();
                case ESISTENTE -> quale.getSelectedIndex() < 1 ? null : elenco.get(quale.getSelectedIndex() - 1).id();
                default -> Principale_GruppiVista.PrimoLibero(gruppi);
            };
        }

        private void Controlla() {
            String no = Quale() != NUOVO || nome.getText().isBlank() ? "" : Principale_GruppiVista.NonVa(nome.getText(), Gruppo());
            boolean cera = avviso.isVisible();
            avviso.setText(no);
            avviso.setVisible(!no.isEmpty());
            sposta.setEnabled(Gruppo() != null && no.isEmpty() && (Quale() != NUOVO || !nome.getText().isBlank()));
            if (cera != avviso.isVisible()) cambiato.run();
        }

        /** @return {@code null} se manca qualcosa */
        Dove Risposta() {
            return !sposta.isEnabled() ? null : new Dove(Gruppo(), Quale() == NUOVO ? Principale_GruppiVista.PulisciNome(nome.getText()) : null);
        }
    }
}
