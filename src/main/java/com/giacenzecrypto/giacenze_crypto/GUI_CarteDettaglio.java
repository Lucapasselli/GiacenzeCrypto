package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

/**
 * Il dettaglio di una riga della scheda <i>Carte</i>: tutto quello che l'elenco sa della riga, una voce per riga (la carta Crypto.com
 * dal suo CSV, la Nexo Card dai CSV di Nexo, i movimenti del registro con le note di ether.fi e MiniPay, spread compreso).
 * Dialogo a codice, senza {@code .form}, di sola lettura.
 * Si apre per ogni riga della scheda, anche per i movimenti del registro: lì aggiunge i dati del movimento e un pulsante per aprirne il dettaglio completo.
 */
final class GUI_CarteDettaglio extends JDialog {

    static void Mostra(Window owner, Principale_Carte.Voce v, String categoria) {
        Mostra(owner, v, categoria, java.util.List.of(), null);
    }

    /**
     * @param extra i dati del movimento nel registro ({@link Principale_Carte#DettagliMovimento}), vuoto per le righe dei CSV
     * @param apriMovimento apre il dettaglio completo del movimento (con le azioni di modifica), {@code null} se la riga non è un movimento
     */
    static void Mostra(Window owner, Principale_Carte.Voce v, String categoria, java.util.List<String[]> extra, Runnable apriMovimento) {
        new GUI_CarteDettaglio(owner, v, categoria, extra, apriMovimento).setVisible(true);
    }

    static String Testo(Principale_Carte.Voce v, String categoria) {
        return Testo(v, categoria, java.util.List.of());
    }

    /** @return il testo del dettaglio, una voce per riga: separato dal dialogo perché si possa provare senza finestre */
    static String Testo(Principale_Carte.Voce v, String categoria, java.util.List<String[]> extra) {
        StringBuilder s = new StringBuilder();
        Riga(s, "Carta", v.carta());
        Riga(s, "Data e ora", v.data());
        Riga(s, "Tipo", v.tipo().Etichetta());
        Riga(s, "Descrizione", v.descrizione());
        Riga(s, "Importo (euro, con il segno visto dalla carta)", Funzioni.formattaBigDecimal(v.importo(), true));
        if (categoria != null && !categoria.isBlank()) Riga(s, "Categoria", categoria);
        String dettaglio = v.dettaglio() == null ? "" : v.dettaglio();
        if (!dettaglio.isBlank()) {
            String[] parti = dettaglio.split(" \\| ");
            if (parti.length == 1) {
                Riga(s, "Dettaglio", dettaglio);
            } else {
                Riga(s, "Dettaglio", "");
                for (String p : parti) s.append("    ").append(p.trim()).append('\n');
            }
        }
        for (String[] e : extra) Riga(s, e[0], e[1]);
        Riga(s, "Fonte", v.carta() != null && v.carta().equals(Principale_Carte.CARTA_CRYPTOCOM)
                ? "file CSV della carta Crypto.com (l'orario è in UTC, come nel file)"
                : v.carta() != null && v.carta().equals(Principale_Carte.CARTA_NEXO) ? "CSV di Nexo conservati fra i documenti di origine"
                : "movimento del registro");
        return s.toString();
    }

    private static void Riga(StringBuilder s, String nome, String valore) {
        s.append(nome).append(": ").append(valore == null ? "" : valore).append('\n');
    }

    private GUI_CarteDettaglio(Window owner, Principale_Carte.Voce v, String categoria, java.util.List<String[]> extra, Runnable apriMovimento) {
        super(owner, "Dettaglio della spesa con carta", ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        JTextArea testo = new JTextArea(Testo(v, categoria, extra));
        testo.setEditable(false);
        testo.setLineWrap(true);
        testo.setWrapStyleWord(true);
        testo.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        testo.setCaretPosition(0);
        JButton chiudi = new JButton("Chiudi");
        Icone.Imposta(chiudi, "Annulla");
        chiudi.addActionListener(e -> dispose());
        JPanel pulsanti = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        if (apriMovimento != null) {
            JButton apri = new JButton("Apri il movimento");
            Icone.Imposta(apri, "Dettagli");
            apri.setToolTipText("<html>Apre il dettaglio completo del movimento nel registro,<br>con le azioni per modificarlo.</html>");
            apri.addActionListener(e -> {
                dispose();
                apriMovimento.run();
            });
            pulsanti.add(apri);
        }
        pulsanti.add(chiudi);
        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(new JScrollPane(testo), BorderLayout.CENTER);
        getContentPane().add(pulsanti, BorderLayout.SOUTH);
        getRootPane().registerKeyboardAction(e -> dispose(), javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0),
                javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
        setPreferredSize(new Dimension(680, 440));
        pack();
        setLocationRelativeTo(owner);
    }
}
