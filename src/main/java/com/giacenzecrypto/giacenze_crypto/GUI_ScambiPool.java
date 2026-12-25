package com.giacenzecrypto.giacenze_crypto;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyEvent;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;

/**
 * La finestra degli scambi delle pool interne ({@link PoolInterne}), una sola per i due punti che la aprono: la chiusura del resoconto di
 * un'importazione e il pulsante <i>Scambi delle pool</i> di Verifica Saldi Negativi. In alto l'elenco con le spunte, sotto come nasce lo
 * scambio scelto, in basso le scelte con la loro conseguenza. I testi e le regole sono in {@link Principale_ScambiPool}.
 *
 * <p><b>Niente si scrive senza il pulsante che registra</b> (decisione dell'utente del 12/12/2026: sono movimenti ricavati dal programma).
 * Invio, Esc e la X valgono <i>Più tardi</i>, o <i>Chiudi</i> dalla scheda. Dopo l'importazione le spunte partono accese, dalla scheda
 * spente: lì ci sono anche gli scambi già rifiutati o cancellati. Costruita a codice, senza {@code .form}.</p>
 */
final class GUI_ScambiPool extends JDialog {
    private static final long serialVersionUID = 1L;

    enum Scelta { REGISTRA, PIU_TARDI, NON_REGISTRARE }

    private static final int LARGHEZZA = 1040;
    private Scelta scelta = Scelta.PIU_TARDI;

    /**
     * La domanda di fine importazione, sugli scambi in attesa. Senza scambi non mostra niente.
     *
     * @param owner la finestra del resoconto
     */
    static void ChiediDopoImportazione(Window owner) {
        List<PoolInterne.Scambio> inAttesa = PoolInterne.InAttesa();
        if (inAttesa.isEmpty()) return;
        GUI_ScambiPool g = new GUI_ScambiPool(owner, inAttesa, List.of(), false);
        g.setVisible(true);
        switch (g.scelta) {
            case REGISTRA -> PoolInterne.ScriviInAttesa(g.pannello.Spuntati());
            case NON_REGISTRARE -> PoolInterne.LasciaInAttesa();
            default -> PoolInterne.ScartaInAttesa();
        }
    }

    /**
     * La finestra aperta da Verifica Saldi Negativi: tutti gli scambi che mancano, anche quelli rifiutati, e i ritiri che non si ricostruiscono.
     *
     * @param token il token sotto zero da cui si arriva, per dire come proseguire quando non c'è niente da mostrare
     * @return {@code true} se ha scritto degli scambi: chi chiama fa ricalcolare
     */
    static boolean ApriDallaScheda(Window owner, String token) {
        PoolInterne.Ripiego r = PoolInterne.CalcolaRipiego();
        LoggerGC.logInfo("[PoolInterne] ripiego guidato aperto: " + r.proposte.size() + " scambi proponibili, "
                + r.daSistemare.size() + " ritiri da sistemare a mano");
        if (r.proposte.isEmpty() && r.daSistemare.isEmpty()) {
            Messaggi.InfoMessage("Scambi delle pool interne", Principale_ScambiPool.TestoNiente(token), owner);
            return false;
        }
        GUI_ScambiPool g = new GUI_ScambiPool(owner, r.proposte, r.daSistemare, true);
        g.setVisible(true);
        if (g.scelta != Scelta.REGISTRA) return false;
        //Anche con zero righe nuove (già in archivio) le gambe dei ritiri sono state marcate: si ricalcola lo stesso
        PoolInterne.ScriviRipiego(g.pannello.Spuntati());
        return true;
    }

    private final Pannello pannello;

    private GUI_ScambiPool(Window owner, List<PoolInterne.Scambio> scambi, List<PoolInterne.DaSistemare> aMano, boolean dallaScheda) {
        super(owner, "Scambi delle pool interne", ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setIconImage(new ImageIcon(VarStatiche.getPathRisorse() + "logo.png").getImage());
        pannello = new Pannello(Principale_ScambiPool.Leggi(scambi), aMano, dallaScheda, s -> {
            scelta = s;
            dispose();
        });
        setContentPane(pannello);
        getRootPane().setDefaultButton(pannello.piuTardi);
        getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        pack();
        Rectangle schermo = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int cornice = Math.max(getInsets().top + getInsets().bottom, 40);
        Dimension d = pannello.Misura(schermo.width - 40, schermo.height - cornice);
        setSize(d.width + getInsets().left + getInsets().right, d.height + getInsets().top + getInsets().bottom);
        setMinimumSize(new Dimension(Math.min(760, getWidth()), Math.min(480, getHeight())));
        setLocationRelativeTo(owner);
        pannello.piuTardi.requestFocusInWindow();
    }

    /** Il contenuto della finestra, senza la finestra: i test lo costruiscono senza schermo. */
    static final class Pannello extends JPanel {
        private static final long serialVersionUID = 1L;
        private static final int SPUNTA = 0, RITIRO = 1, POOL = 2, CEDUTI = 3, RICEVUTI = 4, VALORE = 5, EFFETTO = 6, DICHIARAZIONE = 7;
        private static final int MOTIVO = 2;
        /** Righe dell'elenco senza scorrere, e quante ne restano quando lo schermo è basso. */
        private static final int RIGHE_MASSIME = 6, RIGHE_MINIME = 3;

        final List<Principale_ScambiPool.Riga> righe;
        private final boolean dallaScheda;
        private final Map<String, Map<String, BigDecimal>> saldi;
        final JButton registra = new JButton(), piuTardi = new JButton(), nonRegistrare = new JButton(), tutti = new JButton();
        final JTextArea sottoRegistra = Testo("");
        final JTable elenco, manuali;
        private final JScrollPane scorriElenco = new JScrollPane(), scorriCentro;
        private final DefaultTableModel modello;
        private JScrollPane scorriManuali;
        //lo scambio scelto
        private final JLabel nome = Etichetta(1f, true), quando = Secondaria("");
        private final SchedaUI.Pastiglia rilevanza = new SchedaUI.Pastiglia(), presentata = new SchedaUI.Pastiglia();
        final JTextArea effetto = Testo("\n");
        private final JLabel[][] conto = new JLabel[4][3];
        /** Quanto cresce il testo rispetto a quello delle schede, come in {@link MascheraUI#CaratteriDaDialogo}. */
        private final float inPiu;

        Pannello(List<Principale_ScambiPool.Riga> righe, List<PoolInterne.DaSistemare> aMano, boolean dallaScheda, Consumer<Scelta> fatto) {
            super(new BorderLayout(0, 12));
            this.righe = righe;
            this.dallaScheda = dallaScheda;
            saldi = Principale_ScambiPool.Saldi(righe);
            inPiu = Math.max(0f, MascheraUI.CORPO_DIALOGO - UIManager.getFont("Label.font").getSize2D());
            setBorder(BorderFactory.createEmptyBorder(16, 18, 14, 18));

            modello = new DefaultTableModel(new Object[] {"", "Ritiro", "Pool", "Ceduti", "Ricevuti", "Valore", "Effetto", "Dichiarazione"}, 0) {
                private static final long serialVersionUID = 1L;

                @Override
                public Class<?> getColumnClass(int c) {
                    return c == SPUNTA ? Boolean.class : String.class;
                }

                @Override
                public boolean isCellEditable(int riga, int colonna) {
                    return colonna == SPUNTA;
                }
            };
            for (Principale_ScambiPool.Riga r : righe) {
                modello.addRow(new Object[] {!dallaScheda, r.ritiro().substring(0, 16), r.pool(), Quantita(r.ceduti()) + " " + r.ceduta(),
                    Quantita(r.ricevuti()) + " " + r.ricevuta(), r.valore().toPlainString(), Principale_ScambiPool.Rilevanza(r), r.presentato() ? "Presentata" : ""});
            }
            elenco = new JTable(modello);
            manuali = aMano.isEmpty() ? null : new JTable(new DefaultTableModel(new Object[] {"Ritiro", "Monete", "Perché non si ricostruisce", "ID di una gamba"}, 0) {
                private static final long serialVersionUID = 1L;

                @Override
                public boolean isCellEditable(int riga, int colonna) {
                    return false;
                }
            });

            SchedaUI.Colonna centro = new SchedaUI.Colonna() {
                private static final long serialVersionUID = 1L;

                //più spazio del necessario va all'elenco, meno fa comparire la barra
                @Override
                public boolean getScrollableTracksViewportHeight() {
                    return getParent() != null && getParent().getHeight() > getPreferredSize().height;
                }
            };
            JPanel sotto = SchedaUI.Bordo(0, 10);
            if (!righe.isEmpty()) {
                scorriElenco.setViewportView(elenco);
                centro.add(scorriElenco, BorderLayout.CENTER);
                sotto.add(MascheraUI.Scheda(righe.size() == 1 ? "Come nasce lo scambio" : "Come nasce lo scambio scelto", Dettaglio(), null),
                        manuali == null ? BorderLayout.CENTER : BorderLayout.NORTH);
            }
            if (manuali != null) {
                for (PoolInterne.DaSistemare d : aMano) {
                    ((DefaultTableModel) manuali.getModel()).addRow(new Object[] {Data(d.istanteID), d.monete.replace("/", " / "), d.motivo, d.idGamba});
                }
                scorriManuali = new JScrollPane(manuali);
                JPanel c = SchedaUI.Bordo(0, 8);
                c.add(Testo(Principale_ScambiPool.NotaAMano(aMano.size())), BorderLayout.NORTH);
                c.add(scorriManuali, BorderLayout.CENTER);
                sotto.add(MascheraUI.Scheda(aMano.size() == 1 ? "Un ritiro da sistemare a mano" : aMano.size() + " ritiri da sistemare a mano", c, null), BorderLayout.CENTER);
            }
            sotto.setBorder(BorderFactory.createEmptyBorder(righe.isEmpty() ? 0 : 10, 0, 0, 0));
            centro.add(sotto, righe.isEmpty() ? BorderLayout.CENTER : BorderLayout.SOUTH);
            scorriCentro = new JScrollPane(centro, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
            scorriCentro.setBorder(null);

            add(Testata(), BorderLayout.NORTH);
            add(scorriCentro, BorderLayout.CENTER);
            add(Scelte(fatto), BorderLayout.SOUTH);
            MascheraUI.CaratteriDaDialogo(this);
            PreparaElenco();
            if (manuali != null) PreparaManuali();
            Icone.AdattaIconeAlTema(this);

            modello.addTableModelListener(e -> AggiornaSpunte());
            elenco.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            elenco.getSelectionModel().addListSelectionListener(e -> MostraScelto());
            if (!righe.isEmpty()) elenco.setRowSelectionInterval(0, 0);
            AggiornaSpunte();
        }

        // ------------------------------------------------------------------------------------------------ costruzione

        private JComponent Testata() {
            JPanel titolo = SchedaUI.Bordo(12, 0);
            JLabel t = Etichetta(6f, true);
            t.setText(Principale_ScambiPool.Titolo(righe.size()));
            titolo.add(t, BorderLayout.WEST);
            if (righe.size() > 1) {
                tutti.addActionListener(e -> {
                    boolean accendi = Spuntati().size() < righe.size();
                    for (int i = 0; i < righe.size(); i++) modello.setValueAt(accendi, i, SPUNTA);
                });
                titolo.add(SchedaUI.Fila(0, tutti), BorderLayout.EAST);
            }
            JPanel testi = SchedaUI.Bordo(0, 3);
            testi.add(titolo, BorderLayout.NORTH);
            testi.add(Testo(Principale_ScambiPool.Spiegazione(righe.size(), dallaScheda, manuali == null ? 0 : manuali.getRowCount())), BorderLayout.CENTER);
            String[] avviso = Principale_ScambiPool.Avviso(righe);
            JPanel su = SchedaUI.Bordo(0, 10);
            su.add(testi, BorderLayout.CENTER);
            if (avviso != null) su.add(SchedaUI.Avviso(SezioniUI.Colore.ARANCIO, avviso[0], avviso[1]), BorderLayout.SOUTH);
            return su;
        }

        /** A sinistra che scambio è e che effetto ha, a destra il conto da cui nasce: versati, ritirati e la differenza. */
        private JPanel Dettaglio() {
            JPanel pillole = new JPanel();
            pillole.setOpaque(false);
            pillole.setLayout(new BoxLayout(pillole, BoxLayout.X_AXIS));
            pillole.add(rilevanza);
            pillole.add(Box.createHorizontalStrut(6));
            pillole.add(presentata);
            pillole.add(Box.createHorizontalGlue());
            JPanel sinistra = SchedaUI.Bordo(0, 8);
            sinistra.add(MascheraUI.Colonna(4, nome, quando, pillole), BorderLayout.NORTH);
            sinistra.add(effetto, BorderLayout.CENTER);

            JPanel griglia = new JPanel(new GridBagLayout());
            griglia.setOpaque(false);
            String[] nomi = {"", "Versati per questo ritiro", "Ritirati", "Scambiati dalla pool"};
            for (int r = 0; r < 4; r++) {
                for (int c = 0; c < 3; c++) {
                    JLabel l = r == 0 ? Secondaria("") : Etichetta(0f, r == 3);
                    l.setHorizontalAlignment(c == 0 ? SwingConstants.LEFT : SwingConstants.RIGHT);
                    if (c == 0) l.setText(nomi[r].isEmpty() ? " " : nomi[r]);
                    if (r == 3 && c > 0) l.setForeground((c == 1 ? SezioniUI.Colore.ROSSO : SezioniUI.Colore.VERDE).Da());
                    l.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(r == 3 ? 1 : 0, 0, 0, 0, MascheraUI.ColoreBordo()),
                            BorderFactory.createEmptyBorder(3, c == 0 ? 0 : 24, 3, 0)));
                    conto[r][c] = l;
                    GridBagConstraints g = new GridBagConstraints();
                    g.gridx = c;
                    g.gridy = r;
                    g.weightx = c == 0 ? 1 : 0;
                    g.fill = GridBagConstraints.BOTH;
                    griglia.add(l, g);
                }
            }
            JPanel destra = SchedaUI.Bordo(0, 0);
            destra.add(griglia, BorderLayout.NORTH);
            JPanel due = new JPanel(new GridLayout(1, 2, 28, 0));
            due.setOpaque(false);
            due.add(sinistra);
            due.add(destra);
            return due;
        }

        /** Le scelte, ognuna con quello che succede scritto sotto. */
        private JComponent Scelte(Consumer<Scelta> fatto) {
            JPanel p = new JPanel(new GridLayout(1, 0, 12, 0));
            p.setOpaque(false);
            if (!righe.isEmpty()) p.add(SceltaConIcona(registra, " ", "Conferma", sottoRegistra, () -> fatto.accept(Scelta.REGISTRA)));
            if (dallaScheda) {
                if (righe.isEmpty()) p.add(SchedaUI.Bordo(0, 0));
                p.add(SceltaConIcona(piuTardi, "Chiudi", "Annulla", Testo(righe.isEmpty() ? "" : Principale_ScambiPool.SOTTO_CHIUDI), () -> fatto.accept(Scelta.PIU_TARDI)));
            } else {
                p.add(SceltaConIcona(piuTardi, "Più tardi", "TraslaOrario", Testo(Principale_ScambiPool.SottoPiuTardi(righe)), () -> fatto.accept(Scelta.PIU_TARDI)));
                p.add(SceltaConIcona(nonRegistrare, "Non registrare", "Annulla", Testo(Principale_ScambiPool.SOTTO_NON_REGISTRARE), () -> fatto.accept(Scelta.NON_REGISTRARE)));
            }
            return p;
        }

        private static JPanel SceltaConIcona(JButton b, String testo, String icona, JTextArea sotto, Runnable azione) {
            SchedaUI.Secondario(b, testo, icona, null);
            b.setFont(UIManager.getFont("Button.font").deriveFont(Font.BOLD));
            b.setPreferredSize(new Dimension(10, 40));
            b.addActionListener(e -> azione.run());
            JPanel p = SchedaUI.Bordo(0, 5);
            p.add(b, BorderLayout.NORTH);
            p.add(sotto, BorderLayout.CENTER);
            return p;
        }

        private void PreparaElenco() {
            Font f = Carattere(0f, false);
            Tabelle.Tabelle_ApplicaHeaderBoldCentrato(elenco);
            elenco.setFont(f);
            SchedaUI.PreparaElenco(elenco, elenco.getFontMetrics(f).getHeight() + 8);
            elenco.setRowHeight(elenco.getFontMetrics(f).getHeight() + 10);
            SchedaUI.Cella testo = new SchedaUI.Cella(SchedaUI.Colonne.TESTO);
            //la quantità ha già la sua moneta accanto: è un testo, ma a destra
            SchedaUI.Cella quantita = new SchedaUI.Cella(SchedaUI.Colonne.QUANTITA) {
                @Override
                String Testo(JTable t, Object valore, int rigaModello) {
                    return String.valueOf(valore);
                }
            };
            TableCellRenderer[] disegni = {new Spunta(), testo, testo, quantita, quantita, new SchedaUI.Cella(SchedaUI.Colonne.EURO),
                Pastiglie(r -> r.rilevante() ? SezioniUI.Colore.BLU : SezioniUI.Colore.GRIGIO, EFFETTO), Pastiglie(r -> SezioniUI.Colore.ARANCIO, DICHIARAZIONE)};
            for (int c = 0; c < disegni.length; c++) {
                int w = c == SPUNTA ? 40 : LarghezzaContenuto(elenco, c, disegni[c]);
                SchedaUI.Colonna(elenco, c, elenco.getColumnName(c), Math.min(w, 260), w, disegni[c]);
            }
            SchedaUI.ColonnaDi(elenco, SPUNTA).setMaxWidth(40);
            if (righe.stream().noneMatch(Principale_ScambiPool.Riga::presentato)) SchedaUI.Nascondi(elenco, DICHIARAZIONE);
        }

        private TableCellRenderer Pastiglie(java.util.function.Function<Principale_ScambiPool.Riga, SezioniUI.Colore> colore, int colonna) {
            return new SchedaUI.ColonnaPastiglie() {
                @Override
                Principale_RT_Vista.StatoAnno Stato(JTable t, int rigaModello) {
                    return new Principale_RT_Vista.StatoAnno(String.valueOf(modello.getValueAt(rigaModello, colonna)), colore.apply(righe.get(rigaModello)), "");
                }

                //lo stesso fondo delle altre celle della riga scelta: nel tema Scuro quello delle pastiglie è un poco diverso
                @Override
                public Component getTableCellRendererComponent(JTable t, Object valore, boolean scelta, boolean fuoco, int riga, int colonna) {
                    Component c = super.getTableCellRendererComponent(t, valore, scelta, fuoco, riga, colonna);
                    if (scelta) c.setBackground(t.getSelectionBackground());
                    return c;
                }
            };
        }

        /** Il motivo va a capo e prende lo spazio che resta, le altre colonne stanno sempre per intero. */
        private void PreparaManuali() {
            Font f = Carattere(-1f, false);
            Tabelle.Tabelle_ApplicaHeaderBoldCentrato(manuali);
            manuali.setFont(f);
            SchedaUI.PreparaElenco(manuali, manuali.getFontMetrics(f).getHeight() + 8);
            SchedaUI.Cella testo = new SchedaUI.Cella(SchedaUI.Colonne.TESTO);
            for (int c = 0; c < 4; c++) {
                if (c == MOTIVO) continue;
                int w = LarghezzaContenuto(manuali, c, testo);
                SchedaUI.Colonna(manuali, c, manuali.getColumnName(c), Math.min(w, 330), w, testo);
            }
            SchedaUI.Colonna(manuali, MOTIVO, manuali.getColumnName(MOTIVO), 160, 420, new Tabelle.WrapCellRenderer() {
                private static final long serialVersionUID = 1L;

                @Override
                public Component getTableCellRendererComponent(JTable t, Object v, boolean scelta, boolean fuoco, int riga, int colonna) {
                    Component c = super.getTableCellRendererComponent(t, v, scelta, fuoco, riga, colonna);
                    c.setBackground(scelta ? t.getSelectionBackground() : SchedaUI.SfondoRiga(riga));
                    return c;
                }
            });
            manuali.addComponentListener(new ComponentAdapter() {
                @Override
                public void componentResized(ComponentEvent e) {
                    Tabelle.AdattaAltezzaRighe(manuali);
                }
            });
        }

        /** Quanto serve a intestazione e celle, con il carattere della tabella. */
        private static int LarghezzaContenuto(JTable t, int colonna, TableCellRenderer disegno) {
            int w = t.getTableHeader().getDefaultRenderer().getTableCellRendererComponent(t, t.getColumnName(colonna), false, false, -1, colonna).getPreferredSize().width + 16;
            for (int r = 0; r < t.getRowCount(); r++) {
                Component c = disegno.getTableCellRendererComponent(t, t.getValueAt(r, colonna), false, false, r, colonna);
                //la cella con la pastiglia non ha una sua disposizione: conta l'etichetta che contiene
                if (c instanceof SchedaUI.CellaPastiglia p) c = p.pastiglia;
                w = Math.max(w, c.getPreferredSize().width + 14);
            }
            return w;
        }

        /** La spunta con il fondo a righe alternate delle altre colonne. */
        private static final class Spunta extends JCheckBox implements TableCellRenderer {
            private static final long serialVersionUID = 1L;

            Spunta() {
                setHorizontalAlignment(SwingConstants.CENTER);
                setOpaque(true);
            }

            @Override
            public Component getTableCellRendererComponent(JTable t, Object valore, boolean scelta, boolean fuoco, int riga, int colonna) {
                setSelected(Boolean.TRUE.equals(valore));
                setBackground(scelta ? t.getSelectionBackground() : SchedaUI.SfondoRiga(riga));
                return this;
            }
        }

        // ------------------------------------------------------------------------------------------------ misure

        /**
         * La misura della finestra per lo spazio che c'è. I testi vanno a capo, quindi l'altezza si sa solo dopo aver dato la larghezza. Se è
         * troppa si accorcia prima l'elenco, che scorre da sé, poi scorre tutta la parte centrale: testata e pulsanti restano sempre in vista.
         */
        Dimension Misura(int larghezzaMassima, int altezzaMassima) {
            float ingrandimento = Math.max(1f, Carattere(0f, false).getSize2D() / MascheraUI.CORPO_DIALOGO);
            int w = Math.min(Math.round(LARGHEZZA * ingrandimento), larghezzaMassima), h = 0;
            for (int n = Math.min(RIGHE_MASSIME, Math.max(1, righe.size())); ; n--) {
                scorriElenco.setPreferredSize(new Dimension(100, elenco.getTableHeader().getPreferredSize().height + n * elenco.getRowHeight() + 3));
                for (int i = 0; i < 3; i++) {
                    h = getPreferredSize().height;
                    setSize(w, Math.max(h, 200));
                    Disponi(this);
                    if (manuali != null) {
                        Tabelle.AdattaAltezzaRighe(manuali);
                        int righeManuali = 0;
                        for (int r = 0; r < Math.min(3, manuali.getRowCount()); r++) righeManuali += manuali.getRowHeight(r);
                        scorriManuali.setPreferredSize(new Dimension(100, manuali.getTableHeader().getPreferredSize().height + righeManuali + 3));
                    }
                    Riserva();
                    Invalida(this);
                }
                h = getPreferredSize().height;
                if (h <= altezzaMassima || n <= RIGHE_MINIME) break;
            }
            return new Dimension(w, Math.min(h, altezzaMassima));
        }

        /** La spiegazione sotto il pulsante che registra cambia con le spunte: si tiene il posto della più lunga, o si taglierebbe. */
        private void Riserva() {
            if (righe.isEmpty() || sottoRegistra.getWidth() <= 0) return;
            String adesso = sottoRegistra.getText();
            int alto = 0;
            java.util.Set<String> tutte = new java.util.TreeSet<>();
            for (Principale_ScambiPool.Riga r : righe) tutte.addAll(List.of(r.ceduta(), r.ricevuta()));
            sottoRegistra.setPreferredSize(null);
            for (int n : new int[] {0, 1, righe.size() - 1, righe.size()}) {
                for (java.util.Set<String> negative : List.of(tutte, java.util.Set.<String>of())) {
                    sottoRegistra.setText(Principale_ScambiPool.SottoRegistra(righe, n, dallaScheda, negative));
                    alto = Math.max(alto, sottoRegistra.getPreferredSize().height);
                }
            }
            sottoRegistra.setText(adesso);
            sottoRegistra.setPreferredSize(new Dimension(10, alto));
        }

        static void Disponi(java.awt.Container c) {
            c.doLayout();
            for (Component x : c.getComponents()) if (x instanceof java.awt.Container k) Disponi(k);
        }

        private static void Invalida(java.awt.Container c) {
            for (Component x : c.getComponents()) if (x instanceof java.awt.Container k) Invalida(k);
            c.invalidate();
        }

        // ------------------------------------------------------------------------------------------------ comportamento

        /** Gli scambi con la spunta, da scrivere. */
        List<PoolInterne.Scambio> Spuntati() {
            return RigheSpuntate().stream().map(Principale_ScambiPool.Riga::scambio).toList();
        }

        private List<Principale_ScambiPool.Riga> RigheSpuntate() {
            List<Principale_ScambiPool.Riga> l = new ArrayList<>();
            for (int i = 0; i < righe.size(); i++) if (Boolean.TRUE.equals(modello.getValueAt(i, SPUNTA))) l.add(righe.get(i));
            return l;
        }

        private void AggiornaSpunte() {
            if (righe.isEmpty()) return;
            List<Principale_ScambiPool.Riga> spuntate = RigheSpuntate();
            registra.setText(Principale_ScambiPool.PulsanteRegistra(spuntate.size(), righe.size()));
            registra.setEnabled(!spuntate.isEmpty());
            sottoRegistra.setText(Principale_ScambiPool.SottoRegistra(righe, spuntate.size(), dallaScheda, Principale_ScambiPool.SottoZero(righe, spuntate, saldi)));
            boolean tutte = spuntate.size() == righe.size();
            tutti.setText(tutte ? "Togli tutte le spunte" : "Spunta tutti");
            Icone.Imposta(tutti, tutte ? "Deseleziona" : "SelezionaTutto");
        }

        private void MostraScelto() {
            int i = elenco.getSelectedRow();
            if (i < 0) return;
            Principale_ScambiPool.Riga r = righe.get(i);
            nome.setText(r.pool());
            quando.setText("ritiro del " + r.ritiro() + ", " + r.exchange() + ", " + r.conto());
            Pillola(rilevanza, Principale_ScambiPool.Rilevanza(r), r.rilevante() ? SezioniUI.Colore.BLU : SezioniUI.Colore.GRIGIO);
            Pillola(presentata, "Dichiarazione " + r.anno() + " presentata", SezioniUI.Colore.ARANCIO);
            presentata.setVisible(r.presentato());
            effetto.setText(Principale_ScambiPool.Effetto(r));
            String[][] v = {{r.ceduta(), r.ricevuta()}, {Quantita(r.versatiCeduta()), Quantita(r.versatiRicevuta())},
                {Quantita(r.scambio().ritirataData), Quantita(r.scambio().ritirataRicevuta)}, {"-" + Quantita(r.ceduti()), "+" + Quantita(r.ricevuti())}};
            for (int k = 0; k < 4; k++) for (int c = 0; c < 2; c++) conto[k][c + 1].setText(v[k][c]);
        }

        /** {@link SchedaUI.Pastiglia#Di} rimette il carattere delle schede: qui serve quello dei dialoghi. */
        private void Pillola(SchedaUI.Pastiglia p, String testo, SezioniUI.Colore colore) {
            p.Di(testo, colore.Da());
            p.setFont(p.getFont().deriveFont(p.getFont().getSize2D() + inPiu));
        }

        // ------------------------------------------------------------------------------------------------ pezzi

        private Font Carattere(float differenza, boolean grassetto) {
            Font f = UIManager.getFont("Label.font");
            return f.deriveFont(grassetto ? Font.BOLD : Font.PLAIN, f.getSize2D() + inPiu + differenza);
        }

        private static JLabel Etichetta(float inPiu, boolean grassetto) {
            JLabel l = SchedaUI.Testuale(new JLabel(" "));
            Font f = UIManager.getFont("Label.font");
            l.setFont(f.deriveFont(grassetto ? Font.BOLD : Font.PLAIN, f.getSize2D() + inPiu));
            return l;
        }

        private static JLabel Secondaria(String testo) {
            JLabel l = Etichetta(-0.5f, false);
            l.setText(testo.isEmpty() ? " " : testo);
            l.setForeground(MascheraUI.ColoreSecondario());
            return l;
        }

        private static JTextArea Testo(String testo) {
            JTextArea t = GUI_Dashboard.TestoACapo(testo);
            t.setFont(UIManager.getFont("Label.font"));
            return t;
        }

        private static String Quantita(BigDecimal b) {
            return Principale_RW_Vista.Quantita(b);
        }

        private static String Data(String istanteID) {
            try {
                return FunzioniDate.DataItaliana(FunzioniDate.ConvertiDatadaLongAlSecondo(FunzioniDate.ConvertiDataIDinLong(istanteID)));
            } catch (RuntimeException ex) {
                return istanteID;
            }
        }
    }
}
