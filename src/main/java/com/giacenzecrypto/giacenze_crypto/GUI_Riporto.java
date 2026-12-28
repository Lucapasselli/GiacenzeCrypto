package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Year;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;

/**
 * Dialogo con cui si scrive o si corregge una minusvalenza da riportare ({@link RiportiFiscali}), costruito a codice. L'importo
 * riportabile si propone da solo dalle regole ({@link Principale_Riporti#Riportabile}) e resta correggibile: è il valore indicato nella
 * dichiarazione dell'anno, che il programma non può conoscere.
 */
public class GUI_Riporto extends JDialog {

    private static final long serialVersionUID = 1L;

    /** Quello che l'utente ha scritto. */
    public record Risultato(Principale_Riporti.Gruppo gruppo, int origine, BigDecimal realizzata, BigDecimal riportabile, boolean indicata, String nota) {
    }

    private final JComboBox<Principale_Riporti.Gruppo> Gruppo = new JComboBox<>(Principale_Riporti.Gruppo.values());
    private final JTextField Origine = new JTextField(6);
    private final JTextField Realizzata = new JTextField(10);
    private final JTextField Riportabile = new JTextField(10);
    private final JCheckBox Indicata = new JCheckBox("È indicata nella dichiarazione di quell'anno");
    private final JTextField Nota = new JTextField(34);
    private Risultato esito;

    /**
     * @param iniziale la minusvalenza da correggere, {@code null} per scriverne una nuova
     */
    public GUI_Riporto(Window owner, Principale_Riporti.Minusvalenza iniziale) {
        super(owner, iniziale == null ? "Nuova minusvalenza da riportare" : "Modifica la minusvalenza", ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel campi = new JPanel(new GridBagLayout());
        campi.setBorder(BorderFactory.createEmptyBorder(12, 12, 6, 12));
        int riga = 0;
        Gruppo.setRenderer((lista, v, i, sel, fuoco) -> {
            JLabel l = new JLabel(v == null ? "" : v.testo);
            l.setFont(lista.getFont());
            l.setOpaque(true);
            l.setBorder(BorderFactory.createEmptyBorder(1, 4, 1, 4));
            l.setBackground(sel ? lista.getSelectionBackground() : lista.getBackground());
            l.setForeground(sel ? lista.getSelectionForeground() : lista.getForeground());
            return l;
        });
        Aggiungi(campi, riga++, "Gruppo", Gruppo, "Le minusvalenze cripto dal 2023 si usano solo contro le plusvalenze cripto dal 2023. Quelle dei redditi finanziari, derivati e cripto fino al 2022, solo contro i redditi finanziari");
        Aggiungi(campi, riga++, "Anno di origine", Origine, "L'anno d'imposta in cui la perdita è stata realizzata");
        Aggiungi(campi, riga++, "Perdita netta dell'anno, in euro", Realizzata, "Minusvalenze meno plusvalenze delle cripto-attività di quell'anno, come numero positivo");
        JButton Proponi = new JButton("Proponi");
        Icone.Imposta(Proponi, "Calcolatrice");
        Proponi.setToolTipText("Calcola l'importo riportabile dalla perdita e dall'anno: per il 2023 e il 2024 solo la parte oltre 2.000 euro, per gli altri anni tutta");
        JPanel riportabile = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        riportabile.add(Riportabile);
        riportabile.add(Proponi);
        Aggiungi(campi, riga++, "Importo riportabile, in euro", riportabile, "Quello che si porta in avanti, come lo indichi nella dichiarazione dell'anno");
        Aggiungi(campi, riga++, "", Indicata, "Senza l'indicazione nella dichiarazione dell'anno di origine la minusvalenza non si riporta");
        Aggiungi(campi, riga, "Nota", Nota, "Facoltativa: per esempio dove l'hai indicata");

        JButton Conferma = new JButton("Salva");
        Icone.Imposta(Conferma, "Salva");
        JButton Annulla = new JButton("Annulla");
        Icone.Imposta(Annulla, "Annulla");
        JPanel azioni = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 6));
        azioni.add(Annulla);
        azioni.add(Conferma);
        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(campi, BorderLayout.CENTER);
        getContentPane().add(azioni, BorderLayout.SOUTH);

        if (iniziale != null) {
            Gruppo.setSelectedItem(iniziale.gruppo());
            Gruppo.setEnabled(false);
            Origine.setText(String.valueOf(iniziale.origine()));
            Origine.setEditable(false);
            Realizzata.setText(FormatoNumeri.PerCampo(iniziale.realizzata()));
            Riportabile.setText(FormatoNumeri.PerCampo(iniziale.riportabile()));
            Indicata.setSelected(iniziale.indicata());
            Nota.setText(iniziale.nota());
        } else {
            Origine.setText(String.valueOf(Year.now().getValue() - 1));
        }

        Proponi.addActionListener(e -> ProponiRiportabile());
        Annulla.addActionListener(e -> dispose());
        Conferma.addActionListener(e -> Conferma());
        getRootPane().setDefaultButton(Conferma);
        Icone.AdattaIconeAlTema(this);
        MascheraUI.CaratteriDaDialogo(getContentPane());
        pack();
        setLocationRelativeTo(owner);
    }

    private static void Aggiungi(JPanel p, int riga, String etichetta, java.awt.Component c, String suggerimento) {
        GridBagConstraints g = new GridBagConstraints();
        g.gridy = riga;
        g.insets = new Insets(3, 3, 3, 3);
        g.anchor = GridBagConstraints.WEST;
        g.gridx = 0;
        p.add(new JLabel(etichetta), g);
        g.gridx = 1;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        p.add(c, g);
        if (!suggerimento.isEmpty() && c instanceof javax.swing.JComponent jc) jc.setToolTipText(suggerimento);
    }

    /** @return l'importo scritto in formato italiano, ai centesimi, {@code null} se non è un numero maggiore o uguale a zero */
    static BigDecimal LeggiImportoOZero(String testo) {
        return FormatoNumeri.LeggiNonNegativo(testo);
    }

    private Integer LeggiOrigine() {
        try {
            int a = Integer.parseInt(Origine.getText().trim());
            return a >= Principale_Riporti.ANNO_MINIMO && a <= Year.now().getValue() ? a : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void ProponiRiportabile() {
        if (NumeroDubbio.Chiarisci(Realizzata, true, this) == NumeroDubbio.Esito.ANNULLATO) return;
        Integer origine = LeggiOrigine();
        BigDecimal perdita = LeggiImportoOZero(Realizzata.getText());
        if (origine == null || perdita == null) {
            Messaggi.WarningMessage("Minusvalenza", "Servono l'anno e la perdita.", "Scrivi l'anno di origine e la perdita netta dell'anno, poi riprova.", this);
            return;
        }
        Riportabile.setText(FormatoNumeri.PerCampo(Principale_Riporti.Riportabile((Principale_Riporti.Gruppo) Gruppo.getSelectedItem(), origine, perdita.negate())));
    }

    private void Conferma() {
        Integer origine = LeggiOrigine();
        if (origine == null) {
            Messaggi.WarningMessage("Minusvalenza", "L'anno di origine non è valido.",
                    "Scrivilo con quattro cifre, da " + Principale_Riporti.ANNO_MINIMO + " all'anno scorso o quello in corso.", this);
            return;
        }
        Principale_Riporti.Gruppo gruppo = (Principale_Riporti.Gruppo) Gruppo.getSelectedItem();
        if (gruppo == Principale_Riporti.Gruppo.CRIPTO && origine < Principale_Riporti.PRIMO_ANNO_CRIPTO) {
            Messaggi.WarningMessage("Minusvalenza", "Le cripto fino al 2022 sono nel gruppo dei redditi finanziari.",
                    "Per un anno prima del " + Principale_Riporti.PRIMO_ANNO_CRIPTO + " scegli il gruppo dei redditi finanziari.", this);
            return;
        }
        if (NumeroDubbio.Chiarisci(Realizzata, true, this) == NumeroDubbio.Esito.ANNULLATO || NumeroDubbio.Chiarisci(Riportabile, true, this) == NumeroDubbio.Esito.ANNULLATO) return;
        BigDecimal realizzata = LeggiImportoOZero(Realizzata.getText());
        if (realizzata == null || realizzata.signum() == 0) {
            Messaggi.WarningMessage("Minusvalenza", "La perdita non è valida.", "Scrivi la perdita netta dell'anno come numero maggiore di zero, per esempio 2500,00.", this);
            return;
        }
        BigDecimal riportabile = LeggiImportoOZero(Riportabile.getText());
        if (riportabile == null) {
            Messaggi.WarningMessage("Minusvalenza", "L'importo riportabile non è valido.", "Scrivi un importo uguale o maggiore di zero, oppure premi Proponi.", this);
            return;
        }
        if (riportabile.compareTo(realizzata) > 0) {
            Messaggi.WarningMessage("Minusvalenza", "L'importo riportabile supera la perdita.", "Non si può riportare più di quanto si è perso.", this);
            return;
        }
        esito = new Risultato(gruppo, origine, realizzata, riportabile, Indicata.isSelected(), Nota.getText().trim());
        dispose();
    }

    /** @return quello che l'utente ha confermato, {@code null} se ha annullato */
    public Risultato Mostra() {
        setVisible(true);
        return esito;
    }

    /**
     * Chiede una minusvalenza e la scrive nel registro: per una nuova chiede conferma se l'anno e il gruppo ci sono già. È la stessa
     * strada delle schede Riporti e Le mie dichiarazioni.
     *
     * @param scheda   il nome della scheda, per il titolo dei messaggi
     * @param iniziale la minusvalenza da correggere, {@code null} per una nuova
     * @return {@code true} se è stata scritta
     */
    static boolean ChiediEScrivi(Window owner, String scheda, Principale_Riporti.Minusvalenza iniziale) {
        Risultato r = new GUI_Riporto(owner, iniziale).Mostra();
        if (r == null) return false;
        Principale_Riporti.Minusvalenza m;
        if (iniziale != null) {
            m = new Principale_Riporti.Minusvalenza(iniziale.id(), iniziale.gruppo(), iniziale.origine(), r.realizzata(), r.riportabile(), r.indicata(),
                    Principale_Riporti.ProvenienzaDopoModifica(iniziale, r.realizzata(), r.riportabile(), r.indicata()), r.nota());
        } else {
            if (RiportiFiscali.LeggiMinusvalenze().stream().anyMatch(x -> x.origine() == r.origine() && x.gruppo() == r.gruppo())) {
                AppDialog.DialogResult s = AppDialog.builder(owner).windowTitle("Anno già registrato").bodyTitle("Per questo anno c'è già una minusvalenza")
                        .showTitleInBody(true).theme().type(AppDialog.DialogType.WARNING).message("")
                        .details("Salvando, la minusvalenza del " + r.origine() + " di questo gruppo viene sostituita e il suo uso registrato resta.")
                        .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                        .action(AppDialog.DialogAction.builder("sostituisci", "Sostituisci").role(AppDialog.ActionRole.PRIMARY).build())
                        .showDialog();
                if (s == null || !s.isAction("sostituisci")) return false;
            }
            m = new Principale_Riporti.Minusvalenza(0, r.gruppo(), r.origine(), r.realizzata(), r.riportabile(), r.indicata(),
                    Principale_Riporti.PROVENIENZA_MANUALE, r.nota());
        }
        if (RiportiFiscali.ScriviMinusvalenza(m) < 0) {
            Messaggi.WarningMessage(scheda, "La minusvalenza non si è potuta salvare.", "Riprova dopo aver controllato che il database sia aperto.", owner);
            return false;
        }
        return true;
    }
}
