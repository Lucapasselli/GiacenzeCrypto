package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;

/**
 * Finestra di chiusura di un prestito (05/12/2026, {@code Analisi_Prestiti_Scelta_Interessi_Sezione.md}, decisioni D-P2 e D-P4):
 * per una restituzione o una liquidazione classificata a mano chiede quali prestiti chiudere, gli interessi maturati e non
 * pagati e, quando esce un'altra moneta o è una liquidazione, il debito estinto totale. Propone quello che farebbero le regole
 * (interessi rimasti aperti, capitale dal prestito più vecchio) e mostra l'anteprima del corrispettivo.
 * <p>
 * Il calcolo è quello del registro ({@link Prestiti#Simula}): il pagamento va prima agli interessi, poi al capitale. Se l'utente
 * lascia il capitale proposto, la riga segue le regole anche se cambiano i prestiti precedenti, e si scrivono solo gli interessi.
 * Se lo cambia, si scrivono anche i prestiti scelti ({@link Prestiti#CHIAVE_CHIUDE_PRESTITI}, per lignaggio). Costruita a codice.
 */
public class GUI_ChiusuraPrestito extends JDialog {

    /** Come si è chiusa la finestra. */
    enum Esito {
        /** scelte scritte sulla riga */
        CONFERMATO,
        /** la riga torna alle regole senza interessi né scelte (e senza debito estinto) */
        SENZA,
        /** nessuna modifica */
        ANNULLATO
    }

    /** Esito e richiesta di usare le proposte per le righe successive senza chiedere. */
    record Risposta(Esito Esito, boolean ProposteAlleRestanti) {
    }

    private static final MathContext MC = MathContext.DECIMAL128;
    private static final int C_CHIUDI = 0, C_DATA = 1, C_PIATTAFORMA = 2, C_QTA = 3, C_VALORE = 4, C_DISP = 5, C_CAPITALE = 6;

    private final String ID;
    private final String[] v;
    private final Prestiti.Situazione Sit;
    private final boolean StessaMoneta;
    /** Restituzione pagata in euro: nessun corrispettivo, il prestito si chiude solo con il debito estinto. */
    private final boolean InValuta;
    private final JComboBox<String> Moneta = new JComboBox<>();
    private final JTextField Debito = new JTextField(14);
    private final JTextField Interessi = new JTextField(14);
    private final DefaultTableModel Modello;
    private final JTable Tabella;
    private final JLabel Anteprima = new JLabel();
    private final JCheckBox Restanti = new JCheckBox();
    /** ID dei prestiti mostrati, riga per riga della tabella. */
    private final List<Prestiti.PrestitoProposto> Righe = new ArrayList<>();
    private boolean InAggiornamento;
    private Risposta Risultato = new Risposta(Esito.ANNULLATO, false);

    /**
     * Mostra la finestra per la riga, se è una restituzione o una liquidazione classificata a mano.
     *
     * @param Restanti quante righe seguono nella stessa classificazione (0 = nessuna): con più righe compare la casella per usare
     *                 le proposte senza chiedere
     */
    static Risposta Chiedi(String ID, Window Owner, int Restanti) {
        String[] v = Principale.MappaCryptoWallet.get(ID);
        if (!DaChiedere(v)) return new Risposta(Esito.ANNULLATO, false);
        GUI_ChiusuraPrestito g = new GUI_ChiusuraPrestito(ID, v, Owner, Restanti);
        g.setVisible(true);
        return g.Risultato;
    }

    /** Vero per una restituzione o liquidazione da chiedere: non le chiusure di AAVE classificate da sole (token di debito). */
    static boolean DaChiedere(String[] v) {
        return Prestiti.IsChiusura(v) && !Derivati.Dati(v).containsKey(Prestiti.CHIAVE_CHIUDE_DEBITO);
    }

    /**
     * Applica senza finestra la proposta delle regole (interessi proposti, nessuna scelta di prestiti, debito estinto già scritto
     * o proposto). @return vero se ha scritto qualcosa
     */
    static boolean ApplicaProposta(String ID) {
        String[] v = Principale.MappaCryptoWallet.get(ID);
        if (!DaChiedere(v)) return false;
        Prestiti.Situazione s = Prestiti.SituazionePrima(ID);
        String[] Deb = DebitoIniziale(ID, v, s);
        boolean Stessa = Deb == null;
        String Mon = Stessa ? v[8].trim() : Deb[0];
        BigDecimal D = Stessa ? Num(v[10]).abs() : Num(Deb[1]);
        if (Mon.isEmpty() || D.signum() <= 0 || !MonetaDebitoValida(v, Mon)) return false;
        Prestiti.Proposta p = Prestiti.Proponi(s, Mon, D);
        MovimentiStorico.AccodaPrimaDiModificare(v, MovimentiStorico.OP_IN_PLACE);
        Prestiti.ImpostaChiusura(v, Stessa ? null : Mon, Stessa ? null : D.stripTrailingZeros().toPlainString(), p.Interessi(), null);
        return true;
    }

    /**
     * Il debito estinto iniziale: {@code null} se la restituzione è nella moneta dei suoi prestiti aperti (stessa moneta, il debito è
     * la quantità uscita), altrimenti {moneta, quantità} già scritti o proposti ({@link Prestiti#PropostaDebito}), anche vuoti.
     */
    private static String[] DebitoIniziale(String ID, String[] v, Prestiti.Situazione s) {
        boolean Restituzione = Prestiti.IsRestituzione(v);
        Map<String, String> d = Derivati.Dati(v);
        String Scritta = d.getOrDefault(Prestiti.CHIAVE_DEBITO_MONETA, "").trim();
        //Pagata in euro: gli euro non sono mai la moneta del prestito, moneta e debito estinto si chiedono sempre
        if (Prestiti.IsRestituzioneInValuta(v)) {
            if (!Scritta.isEmpty() && MonetaDebitoValida(v, Scritta)) return new String[]{Scritta, d.getOrDefault(Prestiti.CHIAVE_DEBITO_QTA, "")};
            String[] P = Prestiti.PropostaDebitoInValuta(ID);
            return new String[]{P[0], P[1]};
        }
        if (Restituzione && (Scritta.isEmpty() || Scritta.equalsIgnoreCase(v[8].trim()))) {
            boolean Aperti = s.Prestiti().stream().anyMatch(p -> p.Moneta().equalsIgnoreCase(v[8].trim()));
            if (Aperti || s.Prestiti().isEmpty()) return null;
        }
        if (!Scritta.isEmpty()) return new String[]{Scritta, d.getOrDefault(Prestiti.CHIAVE_DEBITO_QTA, "")};
        String[] P = Prestiti.PropostaDebito(ID);
        return new String[]{P[0], P[1]};
    }

    /** Per una restituzione in euro la moneta del debito non può essere quella che esce: un prestito si riceve sempre in cripto. */
    static boolean MonetaDebitoValida(String[] v, String Moneta) {
        return !Prestiti.IsRestituzioneInValuta(v) || Moneta != null && !Moneta.trim().equalsIgnoreCase(v[8] == null ? "" : v[8].trim());
    }

    private GUI_ChiusuraPrestito(String ID, String[] v, Window Owner, int NumRestanti) {
        super(Owner, Prestiti.IsLiquidazione(v) ? "Liquidazione del prestito" : "Restituzione del prestito", ModalityType.APPLICATION_MODAL);
        this.ID = ID;
        this.v = v;
        this.Sit = Prestiti.SituazionePrima(ID);
        String[] Deb = DebitoIniziale(ID, v, Sit);
        this.StessaMoneta = Deb == null;
        boolean Liq = Prestiti.IsLiquidazione(v);
        this.InValuta = Prestiti.IsRestituzioneInValuta(v);

        //Testo in alto
        String Anno = v[1] != null && v[1].length() >= 4 ? v[1].substring(0, 4) : "";
        boolean Dichiarato = Principale_Derivati.AnniConDefinitiva.get().contains(Anno);
        String Corpo = InValuta
                ? "Escono euro: la restituzione non ha corrispettivo e non dà plusvalenza.<br>"
                + "Indica la moneta del prestito e il <b>debito estinto</b> nella sua moneta: è quanto la restituzione chiude.<br>"
                + "Il pagamento va prima agli <b>interessi</b> maturati e non pagati, poi al <b>capitale</b> dei prestiti, dal più vecchio.<br>"
                + (NexoCreditLine.EXCHANGE.equalsIgnoreCase(v[3] == null ? "" : v[3].trim())
                ? "La proposta è la parte del saldo che tocca ai prestiti, con le spese della carta nello stesso debito e il debito più vecchio saldato per primo."
                : "La quantità proposta sono gli euro pagati convertiti al prezzo della moneta del prestito, al massimo il residuo aperto.<br>"
                + "Se la piattaforma usa lo stesso pagamento anche per altri debiti (per esempio una carta), il debito estinto del prestito può essere minore.")
                + (Dichiarato ? "<br><br><font color='#c0392b'>Il movimento è nel " + Anno + ", un anno con una dichiarazione definitiva.<br>Il corrispettivo"
                        + " delle restituzioni successive in cripto può cambiare rispetto a quello dichiarato.</font>" : "")
                : "Il pagamento va prima agli <b>interessi</b> maturati e non pagati, al valore di mercato, poi al <b>capitale</b> dei prestiti, che vale "
                + "quanto valevano i fondi ricevuti.<br>"
                + "La proposta è quella delle regole: gli interessi rimasti aperti, il capitale dal prestito più vecchio.<br>"
                + "La parte oltre il capitale dei prestiti aperti vale il valore di mercato anche senza scriverla negli interessi.<br>"
                + "Lasciando la proposta, la riga segue le regole anche se cambiano i prestiti precedenti."
                + (Dichiarato ? "<br><br><font color='#c0392b'>Il movimento è nel " + Anno + ", un anno con una dichiarazione definitiva.<br>Il corrispettivo può"
                        + " cambiare rispetto a quello dichiarato.</font>" : "");
        JLabel Testo = new JLabel("<html><body style='width:760px'><b>" + (Liq ? "Liquidazione" : "Restituzione") + " del " + Esc(FunzioniDate.DataItaliana(v[1])) + "</b>: escono "
                + Esc(Num(v[10]).abs().stripTrailingZeros().toPlainString()) + " " + Esc(v[8]) + ", valore di mercato " + Esc(v[15]) + " €.<br><br>"
                + Corpo + "</body></html>");
        Testo.setBorder(BorderFactory.createEmptyBorder(10, 10, 6, 10));

        //Campi
        Set<String> Monete = new LinkedHashSet<>();
        for (Prestiti.PrestitoProposto p : Sit.Prestiti()) if (MonetaDebitoValida(v, p.Moneta())) Monete.add(p.Moneta());
        String MonetaIniziale = StessaMoneta ? v[8].trim() : Deb[0];
        if (!MonetaIniziale.isEmpty()) Monete.add(MonetaIniziale);
        for (String m : Monete) Moneta.addItem(m);
        Moneta.setEditable(!StessaMoneta);
        Moneta.setEnabled(!StessaMoneta);
        Moneta.setSelectedItem(MonetaIniziale);
        Debito.setText(StessaMoneta ? Num(v[10]).abs().stripTrailingZeros().toPlainString() : Deb[1]);
        Debito.setEnabled(!StessaMoneta);
        Map<String, String> d = Derivati.Dati(v);
        JPanel Campi = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(3, 10, 3, 6);
        g.anchor = GridBagConstraints.WEST;
        g.gridx = 0;
        g.gridy = 0;
        Campi.add(new JLabel("Moneta del prestito:"), g);
        g.gridx = 1;
        Campi.add(Moneta, g);
        g.gridx = 2;
        Campi.add(new JLabel(StessaMoneta ? "" : "(quella dei prestiti, non quella che esce)"), g);
        g.gridx = 0;
        g.gridy = 1;
        Campi.add(new JLabel("Debito estinto totale:"), g);
        g.gridx = 1;
        Campi.add(Debito, g);
        g.gridx = 2;
        Campi.add(new JLabel(StessaMoneta ? "(la quantità che esce)" : "(capitale più interessi, nella moneta del prestito)"), g);
        g.gridx = 0;
        g.gridy = 2;
        Campi.add(new JLabel("Interessi maturati e non pagati:"), g);
        g.gridx = 1;
        Campi.add(Interessi, g);
        g.gridx = 2;
        Campi.add(new JLabel("(si possono mettere a zero)"), g);

        //Tabella dei prestiti aperti
        Modello = new DefaultTableModel(new Object[]{"Chiudi", "Data", "Piattaforma", "Fondi ricevuti", "Valore al prestito €", "Capitale disponibile",
            "Capitale da chiudere"}, 0) {
            @Override
            public Class<?> getColumnClass(int c) {
                return c == C_CHIUDI ? Boolean.class : String.class;
            }

            @Override
            public boolean isCellEditable(int r, int c) {
                return c == C_CHIUDI || c == C_CAPITALE;
            }
        };
        Tabella = new JTable(Modello);
        Tabella.setRowHeight(Math.max(Tabella.getRowHeight(), 22));
        Tabelle.Tabelle_ApplicaHeaderBoldCentrato(Tabella);
        Tabelle.TooltipHeaderColonne(Tabella, "Spunta i prestiti che la restituzione chiude", "Data e ora in cui sono arrivati i fondi del prestito",
                "Exchange o wallet che ha ricevuto i fondi", "Quantità ricevuta in prestito",
                "Valore di mercato dei fondi quando sono arrivati: è quanto vale il capitale chiuso",
                "Capitale ancora aperto prima del movimento, tolto quello che altre restituzioni hanno già scelto",
                "Capitale di questo prestito che la restituzione chiude: vuoto con la spunta vuol dire tutto il disponibile");
        JScrollPane Scroll = new JScrollPane(Tabella);
        Scroll.setPreferredSize(new Dimension(800, 170));
        Scroll.setBorder(BorderFactory.createTitledBorder("Prestiti aperti prima del movimento, nello stesso gruppo wallet"));

        Anteprima.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));

        //Pulsanti
        JButton Conferma = new JButton("Conferma");
        Icone.Imposta(Conferma, "Salva");
        Conferma.setToolTipText("Scrive interessi, debito estinto e prestiti scelti sulla riga");
        JButton Senza = new JButton(Liq || InValuta ? "Senza debito" : "Senza scelta");
        Icone.Imposta(Senza, "Auto");
        Senza.setToolTipText(Liq ? "La liquidazione vale il valore di mercato" : InValuta ? "La restituzione non chiude nessun prestito"
                : "La restituzione segue le regole, senza interessi dichiarati");
        JPanel Pulsanti = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        if (NumRestanti > 0) {
            Restanti.setText("Usa le proposte per le altre " + NumRestanti + " righe senza chiedere");
            Pulsanti.add(Restanti);
        }
        Pulsanti.add(Senza);
        Pulsanti.add(Conferma);
        getRootPane().setDefaultButton(Conferma);
        Conferma.addActionListener(e -> Conferma());
        Senza.addActionListener(e -> {
            Risultato = new Risposta(Esito.SENZA, Restanti.isSelected());
            MovimentiStorico.AccodaPrimaDiModificare(v, MovimentiStorico.OP_IN_PLACE);
            Prestiti.ImpostaChiusura(v, null, null, null, null);
            dispose();
        });

        JPanel Centro = new JPanel(new BorderLayout());
        Centro.add(Campi, BorderLayout.NORTH);
        Centro.add(Scroll, BorderLayout.CENTER);
        Centro.add(Anteprima, BorderLayout.SOUTH);
        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(Testo, BorderLayout.NORTH);
        getContentPane().add(Centro, BorderLayout.CENTER);
        getContentPane().add(Pulsanti, BorderLayout.SOUTH);

        //Valori iniziali: scelte già scritte (riclassificazione) o proposta
        RiempiTabella();
        if (d.containsKey(Prestiti.CHIAVE_INTERESSI_MATURATI)) {
            Interessi.setText(d.get(Prestiti.CHIAVE_INTERESSI_MATURATI));
            List<Prestiti.Scelta> Gia = Prestiti.Scelte(d);
            if (Gia.isEmpty()) ApplicaCapitale(Prestiti.Capitale(Sit, MonetaScelta(), CapitaleDaChiudere()));
            else ApplicaScelte(Gia);
        } else {
            Proponi();
        }
        AggiornaAnteprima();

        DocumentListener Cambio = new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                Cambiato(e);
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                Cambiato(e);
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                Cambiato(e);
            }

            private void Cambiato(DocumentEvent e) {
                if (InAggiornamento) return;
                SwingUtilities.invokeLater(() -> {
                    if (e.getDocument() == Debito.getDocument()) Proponi();
                    else ApplicaCapitale(Prestiti.Capitale(Sit, MonetaScelta(), CapitaleDaChiudere()));
                    AggiornaAnteprima();
                });
            }
        };
        Debito.getDocument().addDocumentListener(Cambio);
        Interessi.getDocument().addDocumentListener(Cambio);
        Moneta.addActionListener(e -> {
            if (InAggiornamento) return;
            RiempiTabella();
            Proponi();
            AggiornaAnteprima();
        });
        Modello.addTableModelListener(e -> {
            if (!InAggiornamento) SwingUtilities.invokeLater(this::AggiornaAnteprima);
        });

        //Finestra costruita a codice: le icone nere vanno adattate al tema qui
        Icone.AdattaIconeAlTema(getContentPane());
        pack();
        setLocationRelativeTo(Owner);
    }

    private static String Esc(String s) {
        return Principale_FiltriMovimenti.EscapeHtml(s == null ? "" : s);
    }

    private static BigDecimal Num(String s) {
        if (s == null || s.isBlank()) return BigDecimal.ZERO;
        try {
            return new BigDecimal(s.trim().replace(',', '.'));
        } catch (NumberFormatException ex) {
            return BigDecimal.ZERO;
        }
    }

    /** Vero se il testo è un numero non negativo (vuoto = zero). */
    private static boolean NumeroValido(String s) {
        if (s == null || s.isBlank()) return true;
        try {
            return new BigDecimal(s.trim().replace(',', '.')).signum() >= 0;
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    private String MonetaScelta() {
        Object o = Moneta.isEditable() ? Moneta.getEditor().getItem() : Moneta.getSelectedItem();
        return o == null ? "" : o.toString().trim();
    }

    private BigDecimal DebitoTotale() {
        return Num(Debito.getText()).abs();
    }

    /** Il capitale che resta dopo gli interessi pagati per primi. */
    private BigDecimal CapitaleDaChiudere() {
        BigDecimal D = DebitoTotale();
        return D.subtract(Num(Interessi.getText()).abs().min(D)).max(BigDecimal.ZERO);
    }

    private void RiempiTabella() {
        InAggiornamento = true;
        Modello.setRowCount(0);
        Righe.clear();
        for (Prestiti.PrestitoProposto p : Sit.Prestiti()) {
            if (!p.Moneta().equalsIgnoreCase(MonetaScelta())) continue;
            Righe.add(p);
            Modello.addRow(new Object[]{false, p.Data(), p.Piattaforma(), p.Qta().stripTrailingZeros().toPlainString(),
                p.Valore().setScale(2, RoundingMode.HALF_UP).toPlainString(), p.Disponibile().stripTrailingZeros().toPlainString(), ""});
        }
        InAggiornamento = false;
    }

    private void Proponi() {
        Prestiti.Proposta p = Prestiti.Proponi(Sit, MonetaScelta(), DebitoTotale());
        InAggiornamento = true;
        Interessi.setText(p.Interessi().signum() == 0 ? "0" : p.Interessi().stripTrailingZeros().toPlainString());
        InAggiornamento = false;
        ApplicaCapitale(p.Capitale());
    }

    private void ApplicaCapitale(Map<String, BigDecimal> C) {
        InAggiornamento = true;
        for (int i = 0; i < Righe.size(); i++) {
            BigDecimal q = C.get(Righe.get(i).Id());
            Modello.setValueAt(q != null && q.signum() > 0, i, C_CHIUDI);
            Modello.setValueAt(q == null ? "" : q.stripTrailingZeros().toPlainString(), i, C_CAPITALE);
        }
        InAggiornamento = false;
    }

    private void ApplicaScelte(List<Prestiti.Scelta> S) {
        Map<String, BigDecimal> C = new LinkedHashMap<>();
        for (Prestiti.Scelta x : S) {
            for (Prestiti.PrestitoProposto p : Righe) {
                if (p.Rif().equalsIgnoreCase(x.Rif()) || p.Id().equalsIgnoreCase(x.Rif())) C.merge(p.Id(), x.Qta(), BigDecimal::add);
            }
        }
        ApplicaCapitale(C);
    }

    /** Il capitale scelto nella tabella (ID → quantità), solo righe spuntate con quantità positiva. */
    private Map<String, BigDecimal> CapitaleScelto() {
        Map<String, BigDecimal> C = new LinkedHashMap<>();
        for (int i = 0; i < Righe.size(); i++) {
            if (!Boolean.TRUE.equals(Modello.getValueAt(i, C_CHIUDI))) continue;
            Object o = Modello.getValueAt(i, C_CAPITALE);
            String t = o == null ? "" : o.toString();
            BigDecimal q = t.isBlank() ? Righe.get(i).Disponibile() : Num(t).abs();
            if (q.signum() > 0) C.put(Righe.get(i).Id(), q);
        }
        return C;
    }

    private Map<String, String> DatiDellaFinestra(boolean ConScelte) {
        Map<String, String> d = Derivati.Dati(v);
        d.remove(Prestiti.CHIAVE_DEBITO_MONETA);
        d.remove(Prestiti.CHIAVE_DEBITO_QTA);
        d.remove(Prestiti.CHIAVE_CHIUDE_PRESTITI);
        if (!StessaMoneta) {
            d.put(Prestiti.CHIAVE_DEBITO_MONETA, MonetaScelta());
            d.put(Prestiti.CHIAVE_DEBITO_QTA, DebitoTotale().stripTrailingZeros().toPlainString());
        }
        d.put(Prestiti.CHIAVE_INTERESSI_MATURATI, Num(Interessi.getText()).abs().stripTrailingZeros().toPlainString());
        if (ConScelte) {
            List<Prestiti.Scelta> S = new ArrayList<>();
            for (Map.Entry<String, BigDecimal> x : CapitaleScelto().entrySet()) S.add(new Prestiti.Scelta(x.getKey(), x.getValue()));
            if (!S.isEmpty()) d.put(Prestiti.CHIAVE_CHIUDE_PRESTITI, Prestiti.TestoScelte(S));
        }
        return d;
    }

    /** Vero se il capitale della tabella è diverso dalla proposta delle regole per debito e interessi attuali. */
    private boolean SceltaDiversa() {
        Map<String, BigDecimal> Regole = Prestiti.Capitale(Sit, MonetaScelta(), CapitaleDaChiudere());
        Map<String, BigDecimal> Scelto = CapitaleScelto();
        if (Regole.size() != Scelto.size()) return true;
        for (Map.Entry<String, BigDecimal> x : Regole.entrySet()) {
            BigDecimal s = Scelto.get(x.getKey());
            if (s == null || s.compareTo(x.getValue()) != 0) return true;
        }
        return false;
    }

    private void AggiornaAnteprima() {
        if (!NumeroValido(Debito.getText()) || !NumeroValido(Interessi.getText()) || MonetaScelta().isEmpty() || DebitoTotale().signum() <= 0) {
            Anteprima.setText("<html><i>Indica la moneta del prestito, il debito estinto e gli interessi per vedere " + (InValuta ? "cosa chiude" : "il corrispettivo")
                    + ".</i></html>");
            return;
        }
        if (!MonetaDebitoValida(v, MonetaScelta())) {
            Anteprima.setText("<html><i>La moneta del prestito non può essere " + Esc(v[8]) + ", quella che esce.</i></html>");
            return;
        }
        Prestiti.Esito e = Prestiti.Simula(ID, DatiDellaFinestra(SceltaDiversa()));
        if (e == null) return;
        BigDecimal M = Num(v[15]);
        BigDecimal Int = e.Interessi.add(e.InteressiNuovi);
        BigDecimal Oltre = e.Eccedenza().subtract(Int).max(BigDecimal.ZERO);
        String m = Esc(MonetaScelta());
        StringBuilder sb = new StringBuilder("<html>");
        sb.append("Interessi pagati: <b>").append(Q(Int)).append(' ').append(m).append("</b>").append(InValuta ? "." : ", al valore di mercato.");
        sb.append("<br>Capitale chiuso: <b>").append(Q(e.Chiusa)).append(' ').append(m).append("</b>");
        if (InValuta) sb.append('.');
        else sb.append(", che al prestito valevano ").append(E(e.ValorePrestiti)).append(" €.");
        if (Oltre.signum() > 0) sb.append("<br>Oltre il capitale: <b>").append(Q(Oltre)).append(' ').append(m).append("</b>").append(InValuta ? "." : ", al valore di mercato.");
        if (e.InteressiRimasti.signum() > 0) sb.append("<br>Interessi che restano aperti: ").append(Q(e.InteressiRimasti)).append(' ').append(m).append('.');
        if (InValuta) sb.append("<br>Escono euro: nessun corrispettivo e nessuna plusvalenza.");
        else sb.append("<br>Corrispettivo: <b>").append(E(e.Corrispettivo(M))).append(" €</b> (valore di mercato del movimento ").append(E(M)).append(" €).");
        if (SceltaDiversa()) sb.append("<br>Capitale diverso dalla proposta: si chiuderanno i prestiti scelti.");
        sb.append("</html>");
        Anteprima.setText(sb.toString());
    }

    private static String Q(BigDecimal b) {
        return b.stripTrailingZeros().toPlainString();
    }

    private static String E(BigDecimal b) {
        return b.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private void Conferma() {
        if (MonetaScelta().isEmpty() || !NumeroValido(Debito.getText()) || DebitoTotale().signum() <= 0) {
            Messaggi.WarningMessage("Debito estinto", "Indica la moneta del prestito e il debito estinto totale, per esempio 500 USDC.", this);
            return;
        }
        if (!MonetaDebitoValida(v, MonetaScelta())) {
            Messaggi.WarningMessage("Debito estinto", "La moneta del prestito non può essere " + Esc(v[8]) + ", quella che esce.<br>"
                    + "Indica la moneta ricevuta in prestito, per esempio USDC.", this);
            return;
        }
        if (!NumeroValido(Interessi.getText())) {
            Messaggi.WarningMessage("Interessi", "Gli interessi maturati devono essere un numero, anche zero.", this);
            return;
        }
        Map<String, BigDecimal> C = CapitaleScelto();
        BigDecimal Somma = BigDecimal.ZERO;
        for (int i = 0; i < Righe.size(); i++) {
            BigDecimal q = C.get(Righe.get(i).Id());
            if (q == null) continue;
            if (q.compareTo(Righe.get(i).Disponibile()) > 0) {
                Messaggi.WarningMessage("Capitale da chiudere", "Il capitale del prestito del " + Esc(Righe.get(i).Data()) + " supera il disponibile.<br>"
                        + "Il disponibile è " + Q(Righe.get(i).Disponibile()) + ".", this);
                return;
            }
            Somma = Somma.add(q);
        }
        if (Somma.compareTo(CapitaleDaChiudere()) > 0) {
            Messaggi.WarningMessage("Capitale da chiudere", "Il capitale scelto (" + Q(Somma) + ") supera il debito estinto meno gli interessi.<br>"
                    + "Il massimo è " + Q(CapitaleDaChiudere()) + ".", this);
            return;
        }
        List<Prestiti.Scelta> S = null;
        if (SceltaDiversa()) {
            S = new ArrayList<>();
            for (Map.Entry<String, BigDecimal> x : C.entrySet()) {
                String[] p = Principale.MappaCryptoWallet.get(x.getKey());
                String Rif = p == null ? x.getKey() : MovimentiStorico.AssicuraLignaggio(p);
                S.add(new Prestiti.Scelta(Rif == null || Rif.isBlank() ? x.getKey() : Rif, x.getValue()));
            }
        }
        MovimentiStorico.AccodaPrimaDiModificare(v, MovimentiStorico.OP_IN_PLACE);
        Prestiti.ImpostaChiusura(v, StessaMoneta ? null : MonetaScelta(), StessaMoneta ? null : DebitoTotale().stripTrailingZeros().toPlainString(),
                Num(Interessi.getText()).abs(), S);
        Risultato = new Risposta(Esito.CONFERMATO, Restanti.isSelected());
        dispose();
    }
}
