package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;

/**
 * La finestra con cui si corregge un importo della dichiarazione dalle schede <i>Versamenti</i> e <i>Riporti</i> (22/12/2026): uno o due
 * campi con la spiegazione del rigo scritta sotto. Un campo vuoto cancella il valore scritto, zero è un valore.
 */
final class GUI_ImportiRigo extends JDialog {

    private static final long serialVersionUID = 1L;

    /**
     * Un importo da chiedere.
     *
     * @param nome        che cosa è, in parole semplici
     * @param rigo        il rigo del modulo, vuoto se non c'è
     * @param spiegazione il testo sotto il campo, una frase per riga
     * @param valore      quello scritto adesso, {@code null} se non c'è
     * @param risultato   {@code true} per un risultato dell'anno: può essere negativo e tiene i centesimi, gli altri sono in euro interi
     */
    record Campo(String nome, String rigo, String spiegazione, BigDecimal valore, boolean risultato) {
    }

    private final List<Campo> campi;
    private final List<JTextField> testi = new ArrayList<>();
    private final List<javax.swing.JTextArea> descrizioni = new ArrayList<>();
    private static final int LARGHEZZA = 680;
    private final Function<BigDecimal[], String> controllo;
    private BigDecimal[] esito;

    private GUI_ImportiRigo(Window owner, String titolo, String introduzione, List<Campo> campi, String azione, Function<BigDecimal[], String> controllo) {
        super(owner, titolo, ModalityType.APPLICATION_MODAL);
        this.campi = campi;
        this.controllo = controllo;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        JPanel p = new JPanel(new GridBagLayout());
        p.setBorder(BorderFactory.createEmptyBorder(12, 14, 6, 14));
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0;
        g.gridy = 0;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.anchor = GridBagConstraints.WEST;
        p.add(Testo(introduzione), g);
        for (Campo c : campi) {
            JTextField t = new JTextField(12);
            t.setText(FormatoNumeri.PerCampo(c.valore()));
            t.selectAll();
            t.getAccessibleContext().setAccessibleName(c.nome());
            testi.add(t);
            JPanel riga = SezioniUI.Fila(FlowLayout.LEFT, 8, SezioniUI.Grassetto(c.nome(), 0));
            riga.setBorder(BorderFactory.createEmptyBorder(0, -8, 0, 0));
            if (!c.rigo().isEmpty()) riga.add(MascheraUI.EtichettaPiccola(c.rigo()));
            riga.add(t);
            riga.add(new JLabel("€"));
            g.gridy++;
            g.insets = new Insets(14, 0, 2, 0);
            p.add(riga, g);
            g.gridy++;
            g.insets = new Insets(0, 0, 2, 0);
            p.add(Testo(c.spiegazione()), g);
        }
        JButton Annulla = SezioniUI.Bottone("Annulla", "Annulla", "Chiude senza scrivere niente");
        JButton Salva = SezioniUI.Bottone(azione, "Salva", "Scrive gli importi");
        JPanel azioni = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 6));
        azioni.add(Annulla);
        azioni.add(Salva);
        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(p, BorderLayout.CENTER);
        getContentPane().add(azioni, BorderLayout.SOUTH);
        Annulla.addActionListener(e -> dispose());
        Salva.addActionListener(e -> Conferma());
        getRootPane().setDefaultButton(Salva);
        Icone.AdattaIconeAlTema(this);
        MascheraUI.CaratteriDaDialogo(getContentPane());
        //l'altezza di un testo che va a capo si misura con il carattere giusto e la larghezza data, altrimenti la finestra nasce troppo bassa
        for (javax.swing.JTextArea x : descrizioni) {
            x.setSize(new Dimension(LARGHEZZA, Short.MAX_VALUE));
            x.setPreferredSize(new Dimension(LARGHEZZA, x.getPreferredSize().height));
        }
        pack();
        setLocationRelativeTo(owner);
    }

    /** Un testo che va a capo: l'altezza si misura prima di aprire la finestra. */
    private javax.swing.JTextArea Testo(String testo) {
        javax.swing.JTextArea t = GUI_Dashboard.TestoACapo(testo);
        descrizioni.add(t);
        return t;
    }

    private void Conferma() {
        for (int i = 0; i < campi.size(); i++) if (NumeroDubbio.Chiarisci(testi.get(i), true, this) == NumeroDubbio.Esito.ANNULLATO) return;
        BigDecimal[] valori = new BigDecimal[campi.size()];
        for (int i = 0; i < valori.length; i++) {
            Campo c = campi.get(i);
            String scritto = testi.get(i).getText();
            if (scritto.isBlank()) continue;
            BigDecimal v = c.risultato() ? FormatoNumeri.Leggi(scritto) : FormatoNumeri.LeggiNonNegativo(scritto);
            if (v == null) {
                Messaggi.WarningMessage(getTitle(), "L'importo non è valido: " + c.nome() + ".",
                        c.risultato() ? "Scrivi un importo, per esempio 1234,56, negativo se è una perdita, oppure lascia il campo vuoto."
                                : "Scrivi un importo uguale o maggiore di zero, per esempio 1234, oppure lascia il campo vuoto per cancellarlo.", this);
                return;
            }
            //un risultato rimasto com'era vale quello di partenza, con tutti i suoi decimali
            if (c.risultato() && c.valore() != null && scritto.trim().equals(FormatoNumeri.PerCampo(c.valore()))) v = c.valore();
            valori[i] = c.risultato() ? v : v.setScale(0, RoundingMode.HALF_UP);
        }
        String errore = controllo == null ? null : controllo.apply(valori);
        if (errore != null) {
            Messaggi.WarningMessage(getTitle(), "Gli importi non vanno d'accordo.", errore, this);
            return;
        }
        esito = valori;
        dispose();
    }

    /**
     * Chiede gli importi.
     *
     * @param controllo riceve i valori ({@code null} per un campo vuoto) e dice che cosa non va, {@code null} se vanno bene o non serve
     * @return un valore per campo, {@code null} dove il campo è vuoto; {@code null} se l'utente ha annullato
     */
    static BigDecimal[] Chiedi(Window owner, String titolo, String introduzione, List<Campo> campi, String azione, Function<BigDecimal[], String> controllo) {
        GUI_ImportiRigo d = new GUI_ImportiRigo(owner, titolo, introduzione, campi, azione, controllo);
        d.setVisible(true);
        return d.esito;
    }
}
