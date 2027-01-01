package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.UIManager;

/**
 * Il dettaglio di una riga della scheda <i>Carte</i>: tutto quello che l'elenco sa della riga, una voce per riga (la carta Crypto.com
 * dal suo CSV, la Nexo Card dai CSV di Nexo, i movimenti del registro con le note di ether.fi e MiniPay, spread compreso).
 * Dialogo a codice, senza {@code .form}, di sola lettura: intestazione con importo grande, pillole (carta, tipo, categoria), scheda *Note* e scheda
 * *Nel registro* (scelta dell'utente del 17/12/2026, forma «A»). <i>Copia</i> mette negli appunti il {@link #Testo} completo.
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
        s.append(nome).append(": ").append(valore == null ? "" : FunzioniDate.DataItaliana(valore)).append('\n');
    }

    private GUI_CarteDettaglio(Window owner, Principale_Carte.Voce v, String categoria, java.util.List<String[]> extra, Runnable apriMovimento) {
        super(owner, "Dettaglio della spesa con carta", ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        //Larga quanto la finestra: le note vanno a capo e gli identificativi si accorciano, invece di portare l'importo fuori a destra
        JPanel vista = new SchedaUI.Colonna(), pagina = new JPanel(new SchedaUI.Pila(0));
        pagina.setOpaque(false);
        vista.setBorder(BorderFactory.createEmptyBorder(14, 16, 12, 16));
        vista.add(pagina, BorderLayout.NORTH);
        Aggiungi(pagina, Intestazione(v), 8);
        Aggiungi(pagina, Pillole(v, categoria), 12);
        String[] note = Note(v);
        if (note.length > 0) Aggiungi(pagina, MascheraUI.Scheda("Note", ElencoNote(note), null), 10);
        java.util.List<String[]> cripto = Gruppo(extra, true);
        java.util.List<String[]> movimento = Gruppo(extra, false);
        if (!cripto.isEmpty() || !movimento.isEmpty()) {
            JComponent[] colonne = {Griglia(cripto), Griglia(movimento)};
            Aggiungi(pagina, MascheraUI.Scheda("Nel registro", MascheraUI.Riga(24, colonne, new double[]{1, 1}), null), 10);
        }
        JLabel fonte = MascheraUI.EtichettaPiccola(Fonte(v));
        Aggiungi(pagina, fonte, 0);

        JButton copia = new JButton("Copia");
        Icone.Imposta(copia, "Copia");
        copia.setToolTipText("Copia negli appunti tutto il dettaglio, una voce per riga.");
        String testoCompleto = Testo(v, categoria, extra);
        copia.addActionListener(e -> java.awt.Toolkit.getDefaultToolkit().getSystemClipboard()
                .setContents(new java.awt.datatransfer.StringSelection(testoCompleto), null));
        JButton chiudi = new JButton("Chiudi");
        Icone.Imposta(chiudi, "Annulla");
        chiudi.addActionListener(e -> dispose());
        JPanel pulsanti = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        pulsanti.add(copia);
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
        JScrollPane scorrimento = new JScrollPane(vista);
        scorrimento.setBorder(null);
        scorrimento.getVerticalScrollBar().setUnitIncrement(16);
        getContentPane().add(scorrimento, BorderLayout.CENTER);
        getContentPane().add(pulsanti, BorderLayout.SOUTH);
        getRootPane().registerKeyboardAction(e -> dispose(), javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0),
                javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
        Icone.AdattaIconeAlTema(getContentPane());
        //Larghezza dai contenuti (da 720 a 1100, di più con i caratteri grandi), altezza quella che serve (al massimo 80% dello schermo): le note
        //vanno a capo, quindi la loro altezza si conosce solo dopo aver fissato la larghezza, e serve un secondo giro
        pack();
        Dimension schermo = java.awt.Toolkit.getDefaultToolkit().getScreenSize();
        int larghezza = (int) Math.min(schermo.width * 0.9, Math.min(1100 * Math.max(1, UIManager.getFont("Label.font").getSize2D() / 12), Math.max(720, getWidth())));
        int massimo = (int) (schermo.height * 0.8);
        for (int giro = 0; giro < 2; giro++) {
            setSize(larghezza, massimo);
            validate();
            for (java.awt.Component c : pagina.getComponents()) c.invalidate();
            pagina.revalidate();
            validate();
        }
        setSize(larghezza, Math.min(massimo, vista.getPreferredSize().height + pulsanti.getPreferredSize().height + getInsets().top + getInsets().bottom + 8));
        setLocationRelativeTo(owner);
    }

    // ------------------------------------------------------------------ pezzi della maschera

    /** Descrizione e data a sinistra, importo grande a destra (rosso per le uscite, verde per le entrate). */
    private static JPanel Intestazione(Principale_Carte.Voce v) {
        JPanel sinistra = new JPanel();
        sinistra.setOpaque(false);
        sinistra.setLayout(new BoxLayout(sinistra, BoxLayout.Y_AXIS));
        JTextArea descrizione = GUI_Dashboard.TestoACapo(v.descrizione() == null ? "" : v.descrizione());
        descrizione.setFont(Ingrandito(descrizione.getFont(), 1.35f, true));
        descrizione.setAlignmentX(0f);
        sinistra.add(descrizione);
        sinistra.add(Box.createVerticalStrut(3));
        JLabel data = new JLabel(v.data() == null ? "" : FunzioniDate.DataItaliana(v.data()));
        data.setForeground(MascheraUI.ColoreSecondario());
        data.setAlignmentX(0f);
        sinistra.add(data);

        JLabel importo = new JLabel(Principale_Dashboard.EuroConSegno(v.importo()));
        importo.setFont(Ingrandito(importo.getFont(), 1.9f, true));
        importo.setForeground(v.importo().signum() < 0 ? Colore("Actions.Red", new Color(0xC62828)) : Colore("Actions.Green", new Color(0x2E7D32)));
        JPanel testa = new JPanel(new BorderLayout(12, 0));
        testa.setOpaque(false);
        testa.add(sinistra, BorderLayout.CENTER);
        testa.add(importo, BorderLayout.EAST);
        return testa;
    }

    /** Carta, tipo e categoria (questa evidenziata col colore del tema). */
    private static JPanel Pillole(Principale_Carte.Voce v, String categoria) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        p.setOpaque(false);
        p.add(Pillola(v.carta(), false));
        p.add(Pillola(v.tipo().Etichetta(), false));
        if (categoria != null && !categoria.isBlank()) p.add(Pillola(categoria, true));
        return p;
    }

    private static JLabel Pillola(String testo, boolean evidenziata) {
        Color accento = UIManager.getColor("Component.accentColor");
        Color colore = evidenziata && accento != null ? accento : null;
        JLabel l = new JLabel(testo == null ? "" : testo);
        l.setFont(l.getFont().deriveFont(Font.PLAIN, l.getFont().getSize2D() * 0.9f));
        l.setForeground(colore != null ? colore : MascheraUI.ColoreSecondario());
        l.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(colore != null ? colore : MascheraUI.ColoreBordo(), 1, true),
                BorderFactory.createEmptyBorder(2, 9, 2, 9)));
        return l;
    }

    /** Le note del dettaglio, una per riga con un puntino, a capo se lunghe. */
    private static JPanel ElencoNote(String[] note) {
        JPanel p = new JPanel(new SchedaUI.Pila(3));
        p.setOpaque(false);
        for (String n : note) {
            JPanel riga = new JPanel(new BorderLayout(6, 0));
            riga.setOpaque(false);
            JLabel punto = new JLabel("\u2022");
            punto.setVerticalAlignment(JLabel.TOP);
            riga.add(punto, BorderLayout.WEST);
            riga.add(GUI_Dashboard.TestoACapo(FunzioniDate.DataItaliana(n)), BorderLayout.CENTER);
            p.add(riga);
        }
        return p;
    }

    /** Coppie etichetta e valore su due colonne allineate. */
    private static JPanel Griglia(java.util.List<String[]> coppie) {
        JPanel p = new JPanel(new GridBagLayout());
        p.setOpaque(false);
        int y = 0;
        for (String[] e : coppie) {
            GridBagConstraints g = new GridBagConstraints();
            g.gridy = y++;
            g.anchor = GridBagConstraints.NORTHWEST;
            g.insets = new Insets(2, 0, 2, 16);
            JLabel nome = new JLabel(e[0]);
            nome.setForeground(MascheraUI.ColoreSecondario());
            p.add(nome, g);
            g.gridx = 1;
            g.weightx = 1;
            g.fill = GridBagConstraints.HORIZONTAL;
            g.insets = new Insets(2, 0, 2, 0);
            //Una riga sola: un identificativo lungo andato a capo in mezzo alla parola non si legge
            JLabel valore = new JLabel(FunzioniDate.DataItaliana(e[1]));
            valore.setToolTipText(FunzioniDate.DataItaliana(e[1]));
            valore.setMinimumSize(new Dimension(40, valore.getPreferredSize().height));
            p.add(valore, g);
        }
        return p;
    }

    /** I dati del movimento nel registro: da una parte la cripto e i prezzi, dall'altra il movimento. */
    static java.util.List<String[]> Gruppo(java.util.List<String[]> extra, boolean cripto) {
        java.util.List<String[]> r = new java.util.ArrayList<>();
        for (String[] e : extra) {
            boolean èCripto = e[0].startsWith("Cripto") || e[0].startsWith("Prezzo") || e[0].startsWith("Valore") || e[0].startsWith("Commissioni");
            if (èCripto == cripto) r.add(e);
        }
        return r;
    }

    /** @return le parti del dettaglio, una per nota (vuoto se non ce n'è) */
    static String[] Note(Principale_Carte.Voce v) {
        String d = v.dettaglio() == null ? "" : v.dettaglio().trim();
        if (d.isEmpty()) return new String[0];
        String[] parti = d.split(" \\| ");
        for (int i = 0; i < parti.length; i++) parti[i] = parti[i].trim();
        return parti;
    }

    static String Fonte(Principale_Carte.Voce v) {
        return v.carta() != null && v.carta().equals(Principale_Carte.CARTA_CRYPTOCOM)
                ? "Fonte: file CSV della carta Crypto.com (l'orario è in UTC, come nel file)"
                : v.carta() != null && v.carta().equals(Principale_Carte.CARTA_NEXO) ? "Fonte: CSV di Nexo conservati fra i documenti di origine"
                : "Fonte: movimento del registro";
    }

    private static void Aggiungi(JPanel pagina, JComponent c, int dopo) {
        pagina.add(c);
        pagina.add(Box.createVerticalStrut(dopo));
    }

    private static Font Ingrandito(Font f, float scala, boolean grassetto) {
        return f.deriveFont(grassetto ? Font.BOLD : Font.PLAIN, f.getSize2D() * scala);
    }

    private static Color Colore(String chiave, Color ripiego) {
        Color c = UIManager.getColor(chiave);
        return c != null ? c : ripiego;
    }
}
