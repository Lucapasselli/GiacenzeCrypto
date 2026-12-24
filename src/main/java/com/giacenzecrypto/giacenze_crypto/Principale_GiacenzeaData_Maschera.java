package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.table.TableModel;

/**
 * La disposizione della scheda <i>Giacenze a data</i> (proposta A scelta dall'utente il 16/12/2026): testata con gli strumenti, barra dei
 * filtri, riquadri di riepilogo, elenco dei token con le sue azioni e dettaglio dei movimenti sotto.
 *
 * <p>Non ha logica propria: ricostruisce la disposizione dei componenti che il {@code .form} di {@code Principale} già crea (stessi
 * oggetti, stessi gestori, stesse tabelle con filtri per colonna e somme nell'intestazione), quindi nessuna funzione cambia.
 * {@link Componenti} li elenca tutti: un componente della scheda che non c'è qui non compare nella maschera, e
 * {@code Principale_GiacenzeaData_MascheraTest} lo segnala.</p>
 *
 * <p>I riquadri <i>Totale cripto</i> e <i>Totale derivati</i> mostrano i campi di testo di sempre, che il calcolo continua a scrivere
 * ({@code setText}): la maschera li ascolta e li rende in formato italiano. <i>Costo di carico</i>, <i>Plus/minus latente</i> e
 * <i>Da controllare</i> si ricavano dalle righe dell'elenco con {@link #Somme}: le stesse che mostrano le intestazioni.</p>
 */
final class Principale_GiacenzeaData_Maschera {

    /** Colonne del modello dell'elenco dei token (le stesse della riga costruita in {@code Principale.GiacenzeaData_Bottone_CalcolaActionPerformed}). */
    static final int COL_NOME = 0, COL_TIPO = 3, COL_VALORE = 5, COL_COSTO = 6, COL_PLUS = 9, COL_ERRORI = 10;

    /** I componenti della scheda, assegnati da {@code Principale} (tutti quelli creati dal {@code .form}, tranne i separatori). */
    static final class Componenti {

        JPanel pannello;
        JLabel gruppoLabel, walletLabel, wallet2Label, walletEsameLabel, walletaLabel, walletbLabel, dataLabel, aggiornareLabel;
        JComboBox<String> gruppoCombo, walletCombo, wallet2Combo;
        JButton azzeraFiltri, calcola, giacenzeExplorer, costiNetti, contrattiAperti, guida;
        com.toedter.calendar.JDateChooser dataChooser;
        JLabel totaliLabel, derivatiLabel;
        JTextField totaliField, derivatiField;
        JCheckBox mostraQtaZero, nascondiScam, microsaldi;
        JScrollPane scrollToken;
        JButton movimentiDefi, confermaPrezzoZero, cambiaNome, scam, modificaValore, dividiNft;
        JLabel dettaglioLabel;
        JCheckBox filtraQtaNegative;
        JButton colonne, rettificaQta;
        JTabbedPane tabbedDettaglio;
    }

    /** Le somme dei riquadri, ricavate dalle righe dell'elenco (le righe del conto derivati non entrano, come nel totale cripto). */
    record Somme(BigDecimal costo, BigDecimal plus, int righe, int senzaPrezzo, String primoSenzaPrezzo, BigDecimal valoreCripto,
            BigDecimal valoreFiat, int righeFiat) {
    }

    private final JLabel valoreCosto = new JLabel("-"), valorePlus = new JLabel("-"), valoreControllo = new JLabel("-");
    private final JLabel notaTotale = MascheraUI.EtichettaPiccola(" "), notaControllo = MascheraUI.EtichettaPiccola(" ");

    /** Le pillole che mostrano le caselle della scheda (le caselle restano i componenti veri, fuori dalla vista): mostra zero, nascondi SCAM, microsaldi, qta negative. */
    final List<JToggleButton> pillole = new ArrayList<>();

    private Principale_GiacenzeaData_Maschera() {
    }

    // --- somme -----------------------------------------------------------------------------

    /** Costo di carico, plus/minus latente e token senza prezzo delle righe di un modello dell'elenco. Valori assenti o non numerici valgono zero. */
    static Somme Somme(TableModel m) {
        BigDecimal costo = BigDecimal.ZERO, plus = BigDecimal.ZERO, valoreCripto = BigDecimal.ZERO, valoreFiat = BigDecimal.ZERO;
        int righe = 0, senzaPrezzo = 0, righeFiat = 0;
        String primo = "";
        for (int r = 0; r < m.getRowCount(); r++) {
            String nome = String.valueOf(m.getValueAt(r, COL_NOME));
            if (ContoDerivati.IsChiaveConto(nome)) {
                continue;
            }
            righe++;
            //Il totale del riquadro comprende anche le righe FIAT (come il campo del calcolo): qui si separano per mostrare i due valori
            if ("FIAT".equalsIgnoreCase(String.valueOf(m.getValueAt(r, COL_TIPO)))) {
                valoreFiat = valoreFiat.add(Numero(m.getValueAt(r, COL_VALORE)));
                righeFiat++;
            } else {
                valoreCripto = valoreCripto.add(Numero(m.getValueAt(r, COL_VALORE)));
            }
            costo = costo.add(Numero(m.getValueAt(r, COL_COSTO)));
            plus = plus.add(Numero(m.getValueAt(r, COL_PLUS)));
            Object errore = m.getColumnCount() > COL_ERRORI ? m.getValueAt(r, COL_ERRORI) : null;
            if (errore != null && !errore.toString().isBlank()) {
                if (senzaPrezzo == 0) {
                    primo = nome;
                }
                senzaPrezzo++;
            }
        }
        return new Somme(costo, plus, righe, senzaPrezzo, primo, valoreCripto, valoreFiat, righeFiat);
    }

    private static BigDecimal Numero(Object o) {
        if (o instanceof Number n) {
            return BigDecimal.valueOf(n.doubleValue());
        }
        try {
            return o == null || o.toString().isBlank() ? BigDecimal.ZERO : new BigDecimal(o.toString().trim());
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }

    /** Un importo in formato italiano, per esempio {@code 27.251,61 €}; {@code -} se il testo non è un numero. */
    static String Euro(String testo) {
        try {
            return Euro(new BigDecimal(testo.trim()));
        } catch (RuntimeException e) {
            return "-";
        }
    }

    static String Euro(BigDecimal v) {
        return new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.ITALY)).format(v) + " €";
    }

    /** Aggiorna i riquadri che dipendono dalle righe dell'elenco. Sul thread grafico. */
    void AggiornaRiepilogo(TableModel m) {
        Somme s = Somme(m);
        valoreCosto.setText(s.righe() == 0 ? "-" : Euro(s.costo()));
        valorePlus.setText(s.righe() == 0 ? "-" : (s.plus().signum() > 0 ? "+" : "") + Euro(s.plus()));
        valorePlus.setForeground(s.righe() == 0 || s.plus().signum() == 0 ? UIManager.getColor("Label.foreground")
                : s.plus().signum() > 0 ? Verde() : Rosso());
        notaTotale.setText(NotaTotale(s));
        valoreControllo.setText(s.righe() == 0 ? "-" : s.senzaPrezzo() == 0 ? "Nessuno" : s.senzaPrezzo() + " token");
        valoreControllo.setForeground(s.senzaPrezzo() > 0 ? Arancio() : UIManager.getColor("Label.foreground"));
        notaControllo.setText(s.senzaPrezzo() == 0 ? (s.righe() == 0 ? " " : "tutti hanno un prezzo")
                : s.primoSenzaPrezzo() + (s.senzaPrezzo() > 1 ? " e altri senza prezzo" : " senza prezzo"));
    }

    /** La nota sotto il totale: con righe FIAT i due valori che lo compongono, altrimenti quante righe ci sono. */
    static String NotaTotale(Somme s) {
        if (s.righe() == 0) {
            return " ";
        }
        if (s.righeFiat() == 0) {
            return s.righe() + " token in elenco";
        }
        return "Cripto " + Euro(s.valoreCripto()) + " · FIAT " + Euro(s.valoreFiat());
    }

    // --- colori e mattoni -------------------------------------------------------------------

    private static boolean Scuro() {
        return com.formdev.flatlaf.FlatLaf.isLafDark();
    }

    static Color Verde() {
        return Scuro() ? new Color(0x66BB6A) : new Color(0x2E7D32);
    }

    static Color Rosso() {
        return Scuro() ? new Color(0xEF5350) : new Color(0xC62828);
    }

    static Color Arancio() {
        return Scuro() ? new Color(0xE8A93C) : new Color(0xB05A00);
    }

    private static Color Accento() {
        Color c = UIManager.getColor("Component.focusColor");
        return c != null ? c : MascheraUI.ColoreBordo();
    }

    private static JLabel Grande(String testo, float extra) {
        JLabel l = new JLabel(testo);
        l.setFont(l.getFont().deriveFont(Font.BOLD, l.getFont().getSize2D() + extra));
        return l;
    }

    /** Il testo piccolo e attenuato delle intestazioni, che parte dal font del tema (la maschera si può ricostruire senza rimpicciolire). */
    private static void Piccolo(JLabel l, String testo) {
        Font base = UIManager.getFont("Label.font");
        if (base == null) {
            base = l.getFont();
        }
        l.setText(testo);
        l.setFont(base.deriveFont(Font.PLAIN, Math.max(10f, base.getSize2D() - 1.5f)));
        l.setForeground(MascheraUI.ColoreSecondario());
        l.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
    }

    /** Un'etichetta piccola sopra un campo di larghezza data. */
    private static JPanel Campo(JLabel etichetta, String testo, JComponent campo, int larghezza) {
        Piccolo(etichetta, testo);
        campo.setPreferredSize(new Dimension(larghezza, Math.max(campo.getPreferredSize().height, 28)));
        campo.setMinimumSize(new Dimension(120, campo.getPreferredSize().height));
        JPanel p = new JPanel(new BorderLayout(0, 3));
        p.setOpaque(false);
        p.add(etichetta, BorderLayout.NORTH);
        p.add(campo, BorderLayout.CENTER);
        return p;
    }

    private static JPanel Scheda(JComponent contenuto, int margine) {
        JPanel s = new JPanel(new BorderLayout());
        s.setBackground(MascheraUI.ColoreScheda());
        s.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(MascheraUI.ColoreBordo()),
                BorderFactory.createEmptyBorder(margine, margine + 2, margine, margine + 2)));
        s.add(contenuto, BorderLayout.CENTER);
        return s;
    }

    /** Un riquadro di riepilogo: titolo piccolo, valore grande, nota piccola; con una barra colorata a sinistra se serve. */
    private static JPanel Riquadro(JLabel intestazione, String titolo, JLabel valore, JLabel nota, Color barra) {
        valore.setFont(valore.getFont().deriveFont(Font.BOLD, UIManager.getFont("Label.font").getSize2D() + 5f));
        JLabel t = intestazione == null ? new JLabel() : intestazione;
        Piccolo(t, titolo);
        JPanel in = new JPanel(new BorderLayout(0, 0));
        in.setOpaque(false);
        in.add(t, BorderLayout.NORTH);
        in.add(valore, BorderLayout.CENTER);
        in.add(nota, BorderLayout.SOUTH);
        JPanel p = Scheda(in, 6);
        if (barra != null) {
            p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 4, 0, 0, barra),
                    BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 1, 1, MascheraUI.ColoreBordo()),
                            BorderFactory.createEmptyBorder(6, 12, 6, 12))));
        }
        return p;
    }

    /**
     * Una pillola cliccabile al posto di una casella. La casella resta il componente vero (con i suoi gestori): un clic sulla pillola
     * la preme ({@code doClick(0)}, quindi parte tutto quello che partiva), e ogni cambio della casella fatto dal programma
     * ({@code setSelected} che ripristina le opzioni, per esempio) si riflette sulla pillola.
     */
    static JToggleButton Pillola(JCheckBox origine) {
        JToggleButton b = new JToggleButton(origine.getText(), origine.isSelected());
        StilePillola(b);
        b.setEnabled(origine.isEnabled());
        b.setToolTipText(origine.getToolTipText());
        b.addActionListener(e -> {
            origine.doClick(0);
            b.setSelected(origine.isSelected());
        });
        origine.addItemListener(e -> b.setSelected(origine.isSelected()));
        origine.addPropertyChangeListener("enabled", e -> b.setEnabled(origine.isEnabled()));
        origine.addPropertyChangeListener("text", e -> b.setText(origine.getText()));
        return b;
    }

    /** L'aspetto di una pillola, anche per un pulsante che non ha una casella dietro. */
    static void StilePillola(JToggleButton b) {
        b.putClientProperty("JButton.buttonType", "roundRect");
        Color accento = Accento();
        Color fondo = MascheraUI.ColoreScheda();
        Color tinta = new Color((int) (fondo.getRed() * 0.78 + accento.getRed() * 0.22), (int) (fondo.getGreen() * 0.78 + accento.getGreen() * 0.22),
                (int) (fondo.getBlue() * 0.78 + accento.getBlue() * 0.22));
        b.putClientProperty("FlatLaf.style", "selectedBackground: " + Esadecimale(tinta) + "; selectedForeground: "
                + Esadecimale(UIManager.getColor("Label.foreground") == null ? Color.BLACK : UIManager.getColor("Label.foreground"))
                + "; selectedBorderColor: " + Esadecimale(accento) + ";");
    }

    private static String Esadecimale(Color c) {
        return String.format("#%02X%02X%02X", c.getRed(), c.getGreen(), c.getBlue());
    }

    /** Un riquadro il cui valore segue un campo di testo del calcolo: ogni {@code setText} del campo ridisegna il valore in formato italiano. */
    private static JPanel RiquadroDiCampo(JLabel intestazione, String titolo, JTextField campo, JLabel nota, Color barra) {
        JLabel valore = new JLabel("-");
        Runnable ridisegna = () -> valore.setText(campo.getText().isBlank() ? "-" : Euro(campo.getText()));
        campo.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                SwingUtilities.invokeLater(ridisegna);
            }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                SwingUtilities.invokeLater(ridisegna);
            }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                SwingUtilities.invokeLater(ridisegna);
            }
        });
        //la nota sui prezzi mancanti, scritta come suggerimento del campo, si vede anche sul valore
        campo.addPropertyChangeListener("ToolTipText", e -> valore.setToolTipText(campo.getToolTipText()));
        ridisegna.run();
        return Riquadro(intestazione, titolo, valore, nota, barra);
    }

    private static JPanel Colonna(int distanza, JComponent... c) {
        return MascheraUI.Colonna(distanza, c);
    }

    private static JPanel Riga(int allineamento, int distanza, Component... c) {
        JPanel p = new JPanel(new FlowLayout(allineamento, distanza, 0));
        p.setOpaque(false);
        for (Component x : c) {
            p.add(x);
        }
        return p;
    }

    /** Pulsante piatto da barra degli strumenti: niente bordo finché non ci si passa sopra. */
    private static void DaBarra(JButton b) {
        b.putClientProperty("JButton.buttonType", "toolBarButton");
    }

    /**
     * Una riga di componenti che va a capo quando manca la larghezza (le azioni sul token sono sei e lunghe). Calcola l'altezza dalla
     * larghezza che ha già il contenitore, quindi nel contenitore va messo in una zona che prende tutta la larghezza.
     */
    static final class FlussoACapo extends FlowLayout {

        private static final long serialVersionUID = 1L;

        FlussoACapo(int allineamento, int orizzontale, int verticale) {
            super(allineamento, orizzontale, verticale);
        }

        @Override
        public Dimension preferredLayoutSize(Container t) {
            return Misura(t, true);
        }

        @Override
        public Dimension minimumLayoutSize(Container t) {
            Dimension d = Misura(t, false);
            d.width -= getHgap() + 1;
            return d;
        }

        private Dimension Misura(Container t, boolean preferita) {
            synchronized (t.getTreeLock()) {
                int larghezza = t.getSize().width == 0 ? Integer.MAX_VALUE : t.getSize().width;
                Insets in = t.getInsets();
                int massimo = larghezza - (in.left + in.right + getHgap() * 2);
                Dimension d = new Dimension(0, 0);
                int rigaL = 0, rigaH = 0;
                for (Component c : t.getComponents()) {
                    if (!c.isVisible()) {
                        continue;
                    }
                    Dimension s = preferita ? c.getPreferredSize() : c.getMinimumSize();
                    if (rigaL > 0 && rigaL + getHgap() + s.width > massimo) {
                        Chiudi(d, rigaL, rigaH);
                        rigaL = 0;
                        rigaH = 0;
                    }
                    rigaL += (rigaL > 0 ? getHgap() : 0) + s.width;
                    rigaH = Math.max(rigaH, s.height);
                }
                Chiudi(d, rigaL, rigaH);
                d.width += in.left + in.right + getHgap() * 2;
                d.height += in.top + in.bottom + getVgap() * 2;
                return d;
            }
        }

        private void Chiudi(Dimension d, int larghezzaRiga, int altezzaRiga) {
            d.width = Math.max(d.width, larghezzaRiga);
            if (d.height > 0) {
                d.height += getVgap();
            }
            d.height += altezzaRiga;
        }
    }

    // --- la disposizione -------------------------------------------------------------------

    /**
     * Ricostruisce la scheda con i componenti dati e ne restituisce l'oggetto che aggiorna i riquadri dell'elenco.
     * Va chiamato una volta, dopo {@code initComponents()} e prima che la scheda si veda.
     */
    static Principale_GiacenzeaData_Maschera Ricostruisci(Componenti c) {
        Principale_GiacenzeaData_Maschera m = new Principale_GiacenzeaData_Maschera();
        JPanel p = c.pannello;
        //Il .form dava a molti pulsanti una larghezza fissa (testi troncati in una riga che va a capo): qui la decide il testo
        for (JButton b : new JButton[] {c.azzeraFiltri, c.calcola, c.giacenzeExplorer, c.costiNetti, c.contrattiAperti, c.guida,
            c.movimentiDefi, c.confermaPrezzoZero, c.cambiaNome, c.scam, c.modificaValore, c.dividiNft, c.colonne, c.rettificaQta}) {
            b.setPreferredSize(null);
            b.setMinimumSize(null);
            b.setMaximumSize(null);
        }
        p.removeAll();
        p.setLayout(new BorderLayout(0, 12));
        p.setBorder(BorderFactory.createEmptyBorder(14, 18, 12, 18));

        // testata: titolo e, di fianco, l'avviso "premere Calcola" (sulla stessa riga: comparendo non sposta la scheda), strumenti a destra
        c.aggiornareLabel.setFont(c.aggiornareLabel.getFont().deriveFont(Font.BOLD));
        c.aggiornareLabel.setBorder(BorderFactory.createEmptyBorder(0, 24, 0, 12));
        JPanel titoli = new JPanel(new BorderLayout());
        titoli.setOpaque(false);
        titoli.add(Grande("Giacenze a data", 6f), BorderLayout.WEST);
        titoli.add(c.aggiornareLabel, BorderLayout.CENTER);
        for (JButton b : new JButton[] {c.costiNetti, c.contrattiAperti, c.giacenzeExplorer, c.guida}) {
            DaBarra(b);
        }
        c.giacenzeExplorer.setText("Vedi situazione Wallet ad oggi");
        JPanel strumenti = Riga(FlowLayout.RIGHT, 4, c.costiNetti, c.contrattiAperti, c.giacenzeExplorer, c.guida);
        JPanel testata = new JPanel(new BorderLayout());
        testata.setOpaque(false);
        testata.add(titoli, BorderLayout.CENTER);
        testata.add(strumenti, BorderLayout.EAST);

        // barra dei filtri: wallet a sinistra, data e Calcola a destra
        JPanel filtri = new JPanel(new GridBagLayout());
        filtri.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.gridy = 0;
        g.anchor = GridBagConstraints.SOUTHWEST;
        g.insets = new Insets(0, 0, 0, 12);
        filtri.add(Campo(c.gruppoLabel, "Gruppo wallet", c.gruppoCombo, 250), g);
        filtri.add(Campo(c.walletLabel, "Wallet", c.walletCombo, 250), g);
        filtri.add(Campo(c.wallet2Label, "Sottowallet", c.wallet2Combo, 220), g);
        filtri.add(c.azzeraFiltri, g);
        g.weightx = 1;
        filtri.add(javax.swing.Box.createHorizontalGlue(), g);
        g.weightx = 0;
        c.dataLabel.setFont(UIManager.getFont("Label.font"));
        filtri.add(Campo(c.dataLabel, "Data", c.dataChooser, 170), g);
        g.insets = new Insets(0, 0, 0, 0);
        filtri.add(c.calcola, g);
        Piccolo(c.walletEsameLabel, "Wallet in esame:");
        JLabel freccia = new JLabel("›");
        //il separatore compare solo quando il calcolo ha scritto i due nomi
        java.beans.PropertyChangeListener ascolta = e -> freccia.setVisible(!c.walletaLabel.getText().isBlank() && !c.walletbLabel.getText().isBlank());
        c.walletaLabel.addPropertyChangeListener("text", ascolta);
        c.walletbLabel.addPropertyChangeListener("text", ascolta);
        freccia.setVisible(!c.walletaLabel.getText().isBlank() && !c.walletbLabel.getText().isBlank());
        JPanel esame = Riga(FlowLayout.LEFT, 6, c.walletEsameLabel, c.walletaLabel, freccia, c.walletbLabel);
        JPanel filtriScheda = new JPanel(new BorderLayout(0, 8));
        filtriScheda.setOpaque(false);
        filtriScheda.add(filtri, BorderLayout.CENTER);
        filtriScheda.add(esame, BorderLayout.SOUTH);

        // riquadri di riepilogo
        JPanel riepilogo = new JPanel(new GridLayout(1, 5, 12, 0));
        riepilogo.setOpaque(false);
        riepilogo.add(RiquadroDiCampo(c.totaliLabel, "TOTALE IN EURO", c.totaliField, m.notaTotale, Accento()));
        riepilogo.add(Riquadro(null, "COSTO DI CARICO", m.valoreCosto, MascheraUI.EtichettaPiccola("lotti LIFO delle giacenze"), null));
        riepilogo.add(Riquadro(null, "PLUS/MINUS LATENTE", m.valorePlus, MascheraUI.EtichettaPiccola("valore meno costo"), null));
        riepilogo.add(RiquadroDiCampo(c.derivatiLabel, "TOTALE DERIVATI IN EURO", c.derivatiField, MascheraUI.EtichettaPiccola("conto derivati"), null));
        riepilogo.add(Riquadro(null, "DA CONTROLLARE", m.valoreControllo, m.notaControllo, Arancio()));

        JPanel alto = new JPanel(new BorderLayout(0, 12));
        alto.setOpaque(false);
        alto.add(testata, BorderLayout.NORTH);
        JPanel sotto = new JPanel(new BorderLayout(0, 12));
        sotto.setOpaque(false);
        sotto.add(Scheda(filtriScheda, 12), BorderLayout.NORTH);
        sotto.add(riepilogo, BorderLayout.CENTER);
        alto.add(sotto, BorderLayout.CENTER);
        p.add(alto, BorderLayout.NORTH);

        // elenco dei token: titolo e interruttori, tabella, azioni sul token scelto
        JToggleButton pillolaZero = Pillola(c.mostraQtaZero), pillolaScam = Pillola(c.nascondiScam), pillolaMicro = Pillola(c.microsaldi),
                pillolaNegative = Pillola(c.filtraQtaNegative);
        m.pillole.addAll(List.of(pillolaZero, pillolaScam, pillolaMicro, pillolaNegative));
        JPanel interruttori = Riga(FlowLayout.RIGHT, 8, pillolaZero, pillolaScam, pillolaMicro);
        JPanel titoloToken = new JPanel(new BorderLayout());
        titoloToken.setOpaque(false);
        titoloToken.add(Grande("Token", 1f), BorderLayout.WEST);
        titoloToken.add(interruttori, BorderLayout.EAST);
        JLabel azioniEtichetta = new JLabel();
        Piccolo(azioniEtichetta, "Azioni sul token selezionato:");
        JPanel azioni = new JPanel(new FlussoACapo(FlowLayout.LEFT, 8, 4));
        azioni.setOpaque(false);
        azioni.add(azioniEtichetta);
        for (JButton b : new JButton[] {c.movimentiDefi, c.confermaPrezzoZero, c.cambiaNome, c.scam, c.modificaValore, c.dividiNft}) {
            azioni.add(b);
        }
        JPanel token = new JPanel(new BorderLayout(0, 8));
        token.setOpaque(false);
        token.add(titoloToken, BorderLayout.NORTH);
        token.add(c.scrollToken, BorderLayout.CENTER);
        token.add(azioni, BorderLayout.SOUTH);

        // dettaglio dei movimenti del token scelto
        c.dettaglioLabel.setText("Dettaglio movimenti del token selezionato");
        c.dettaglioLabel.setFont(c.dettaglioLabel.getFont().deriveFont(Font.BOLD, UIManager.getFont("Label.font").getSize2D() + 1f));
        //I controlli della tabella del dettaglio stanno nella riga delle schede (a destra di Tabella e Grafico), attaccati alla tabella
        JPanel codaDettaglio = Riga(FlowLayout.RIGHT, 8, pillolaNegative, c.colonne, c.rettificaQta);
        c.tabbedDettaglio.putClientProperty("JTabbedPane.trailingComponent", codaDettaglio);
        JPanel dettaglio = new JPanel(new BorderLayout(0, 6));
        dettaglio.setOpaque(false);
        dettaglio.add(c.dettaglioLabel, BorderLayout.NORTH);
        dettaglio.add(c.tabbedDettaglio, BorderLayout.CENTER);

        //Altezze minime: la pagina scorre solo sotto il proprio minimo (SchedeAdattabili), senza queste l'elenco dei token in una finestra bassa
        //si ridurrebbe alla sola intestazione invece di far comparire la barra di scorrimento
        token.setMinimumSize(new Dimension(0, 260));
        dettaglio.setMinimumSize(new Dimension(0, 200));
        JSplitPane diviso = new JSplitPane(JSplitPane.VERTICAL_SPLIT, token, dettaglio);
        diviso.setBorder(null);
        diviso.setOpaque(false);
        //Quanto sta nell'elenco dei token lo decide la sua altezza preferita (intestazione e sette righe): il resto va al dettaglio, che serve
        //di più. La scheda sta dentro una scroll, quindi una divisione "a metà" dipenderebbe dall'altezza che ha al primo disegno.
        c.scrollToken.setPreferredSize(new Dimension(c.scrollToken.getPreferredSize().width, 220));
        diviso.setResizeWeight(0.3);
        diviso.setContinuousLayout(true);
        //Il divisore parte in pixel all'altezza preferita dell'elenco (non in proporzione: dipende da quando si misura). Poi lo sposta l'utente.
        diviso.addComponentListener(new java.awt.event.ComponentAdapter() {
            private boolean fatto = false;

            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                if (!fatto && diviso.getHeight() > 300) {
                    fatto = true;
                    diviso.setDividerLocation(token.getPreferredSize().height);
                }
            }
        });
        p.add(diviso, BorderLayout.CENTER);
        p.revalidate();
        return m;
    }
}
