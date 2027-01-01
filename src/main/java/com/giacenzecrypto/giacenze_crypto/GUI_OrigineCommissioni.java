package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import com.giacenzecrypto.giacenze_crypto.OrigineCommissioni.Esito;
import com.giacenzecrypto.giacenze_crypto.OrigineCommissioni.Percorso;
import com.giacenzecrypto.giacenze_crypto.OrigineCommissioni.Tappa;
import com.giacenzecrypto.giacenze_crypto.OrigineCommissioni.Voce;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

/**
 * Da dove vengono le commissioni dedotte in una vendita, e dove è finita una commissione (28/12/2026). Una finestra sola: di una vendita elenca le commissioni,
 * di una commissione le tappe. Sola consultazione, i conti sono in {@link OrigineCommissioni}. A codice, senza {@code .form}.
 */
final class GUI_OrigineCommissioni extends JDialog {

    private static final long serialVersionUID = 1L;

    /** Le due viste. Una commissione pagata in cripto è anche una vendita di quella cripto, quindi può averle tutte e due: chi apre dice quale. */
    enum Vista {
        ORIGINE("Da dove vengono le commissioni", "Elenca le commissioni una per una, con quanto si è tolto dalla plusvalenza"),
        PERCORSO("Dove si deduce", "Dice in quali vendite si è dedotta questa commissione, e quanto ne resta");

        final String pulsante, suggerimento;

        Vista(String pulsante, String suggerimento) {
            this.pulsante = pulsante;
            this.suggerimento = suggerimento;
        }

        boolean Serve(String[] v) {
            if (v == null || v.length <= 33) return false;
            return this == ORIGINE ? DeduzioneCommissioni.Dedotte(v).signum() != 0 : CommissioniCollegate.isCommissione(v) && DeduzioneCommissioni.Attiva();
        }
    }

    static void Apri(Vista vista, String id, Window owner) {
        String[] v = Principale.MappaCryptoWallet.get(id);
        if (v != null) new GUI_OrigineCommissioni(vista, v, owner).setVisible(true);
    }

    private GUI_OrigineCommissioni(Vista vista, String[] v, Window owner) {
        super(owner, "Commissioni dedotte", ModalityType.APPLICATION_MODAL);
        Pannello p = ImportUI.Pronto(new Pannello(vista, v, id -> Apri(Vista.PERCORSO, id, this), this::dispose));
        //righe e intestazione alte quanto i caratteri dei dialoghi, più grandi di quelli con cui la tabella è nata
        PreparaElenco(p.tabella, AltezzaRiga(p.tabella) + 6);
        p.tabella.getTableHeader().setFont(p.tabella.getFont());
        ImportUI.Prepara(this, p, 1000, 560, owner, this::dispose);
        SwingUtilities.invokeLater(p.tabella::requestFocusInWindow);
    }

    /** Il contenuto, senza la finestra: i test lo costruiscono senza schermo. */
    static final class Pannello extends JPanel {
        private static final long serialVersionUID = 1L;
        private static final int TESTA = 30;

        private static final String CONTA_IL_COSTO = "Hai scelto che le commissioni non generano plusvalenza: si deduce quello che ti è costata la moneta usata per pagarle.";

        final JTable tabella = new JTable();
        private final boolean alCosto = DeduzioneCommissioni.Attiva() && DeduzioneCommissioni.AlCosto();
        JButton segui;

        /** @param apri apre il percorso di una commissione */
        Pannello(Vista vista, String[] v, Consumer<String> apri, Runnable chiudi) {
            super(new BorderLayout(0, 12));
            setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));
            boolean vendita = vista == Vista.ORIGINE;
            JLabel sotto = Testuale(MascheraUI.EtichettaPiccola(Principale_TransazioniVista.Titolo(v) + ", " + Principale_DettaglioVista.NomeWallet(v[3]) + ", " + FunzioniDate.DataItaliana(FunzioniDate.DataOraAlSecondo(v))));
            sotto.setMinimumSize(new Dimension(20, sotto.getPreferredSize().height));
            add(ImportUI.Testata(vendita ? "Da dove vengono le commissioni dedotte" : "Dove si deduce la commissione", sotto,
                    ImportUI.DiTestata("Guida", "Libro", "Apre il manuale", () -> DocumentiAiuto.Apri(DocumentiAiuto.CALCOLO_PLUSVALENZE_OPZIONI, "origine-commissioni"))), BorderLayout.NORTH);
            JButton fine = ImportUI.Pulsante("Chiudi", "Annulla", false, 38, chiudi);
            JPanel centro = Bordo(0, 12);
            if (vendita) {
                Vendita(v, centro);
                segui = ImportUI.Pulsante("Segui la commissione", "FrecceContrapposte", false, 38, () -> Segui(apri));
                segui.setEnabled(false);
                tabella.getSelectionModel().addListSelectionListener(e -> segui.setEnabled(tabella.getSelectedRow() >= 0));
                add(ImportUI.Piede(SezioniUI.Nota("«Segui la commissione» mostra dove è andato il resto di quella selezionata." + (alCosto ? "\n" + CONTA_IL_COSTO : "")), segui, fine), BorderLayout.SOUTH);
            } else {
                Commissione(v, centro);
                add(ImportUI.Piede(alCosto ? SezioniUI.Nota(CONTA_IL_COSTO) : null, fine), BorderLayout.SOUTH);
            }
            add(centro, BorderLayout.CENTER);
        }

        private void Segui(Consumer<String> apri) {
            int r = tabella.getSelectedRow();
            if (r >= 0) apri.accept(String.valueOf(tabella.getModel().getValueAt(tabella.convertRowIndexToModel(r), tabella.getModel().getColumnCount() - 1)));
        }

        // -------------------------------------------------------------------------------------------- una vendita

        private void Vendita(String[] v, JPanel centro) {
            List<Voce> voci = OrigineCommissioni.Di(List.<String[]>of(v));
            BigDecimal totale = DeduzioneCommissioni.Dedotte(v), sue = OrigineCommissioni.Totale(voci.stream().filter(x -> x.operazioni().contains(v[0])).toList());
            centro.add(Numeri(new String[][] {{"Tolte dalla plusvalenza", Euro(totale)}, {"Pagate per questa operazione", Euro(sue)}, {"Arrivate con la moneta", Euro(totale.subtract(sue))},
                {voci.size() == 1 ? "Commissione" : "Commissioni", Principale_TransazioniVista.Numero(voci.size())}}, null), BorderLayout.NORTH);
            List<Object[]> righe = new ArrayList<>();
            for (Voce x : voci) {
                String[] c = x.commissione();
                righe.add(new Object[] {c[1], OrigineCommissioni.Operazione(x.operazioni()), Principale_DettaglioVista.NomeWallet(c[3]), Principale_TransazioniVista.Gamba(c, true, false), Tondo(x.pagata()), Tondo(x.tolta()), c[0]});
            }
            Tabella(centro, new String[] {"Pagata il", "Pagata per", "Wallet", "Commissione", alCosto ? "Costo" : "Pagata", "Tolta qui", "ID"}, righe, new int[] {165, 260, 140, 140, 90, 90}, 4, 5);
        }

        // -------------------------------------------------------------------------------------------- una commissione

        private void Commissione(String[] v, JPanel centro) {
            Percorso p = OrigineCommissioni.DoveVa(v[0]);
            if (p == null) {
                centro.add(MascheraUI.Scheda("Non si deduce", GUI_Dashboard.TestoACapo(OrigineCommissioni.PercheNo(v)), null), BorderLayout.NORTH);
                return;
            }
            Color[] colori = {null, Esito.DEDOTTA.colore.Da(), Esito.ANCORA.colore.Da(), null, null};
            List<String[]> numeri = new ArrayList<>(List.of(new String[] {(alCosto ? "Costo, per " : "Pagata per ") + Minuscola(OrigineCommissioni.Operazione(p.operazioni())), Euro(p.pagata())},
                    new String[] {"Già dedotta", Euro(p.Totale(Esito.DEDOTTA))}, new String[] {"Ancora con la moneta", Euro(p.Totale(Esito.ANCORA))}, new String[] {"Non si deduce più", Euro(p.Totale(Esito.PERSA))}));
            BigDecimal passata = p.Totale(Esito.PASSATA);
            if (passata.signum() != 0) numeri.add(new String[] {"Nel costo di altre commissioni", Euro(passata)});
            centro.add(Numeri(numeri.toArray(new String[0][]), colori), BorderLayout.NORTH);
            List<Object[]> righe = new ArrayList<>();
            for (Tappa t : p.tappe()) {
                String perche = OrigineCommissioni.Perche(t);
                righe.add(new Object[] {t.movimento()[1], OrigineCommissioni.Testo(t), Principale_DettaglioVista.NomeWallet(t.movimento()[3]), perche.isEmpty() ? t.esito().nome : perche, Tondo(t.euro()), t.movimento()[0]});
            }
            Tabella(centro, new String[] {"Data", "Movimento", "Wallet", "Esito", "Importo", "ID"}, righe, new int[] {165, 350, 130, 190, 90}, 4);
            ColonnaDi(tabella, 3).setCellRenderer(new ColonnaPastiglie() {
                @Override
                Principale_RT_Vista.StatoAnno Stato(JTable t, int riga) {
                    return new Principale_RT_Vista.StatoAnno(String.valueOf(t.getModel().getValueAt(riga, 3)), p.tappe().get(riga).esito().colore, "");
                }
            });
        }

        // -------------------------------------------------------------------------------------------- pezzi comuni

        private static String Minuscola(String s) {
            return s.isEmpty() ? s : s.substring(0, 1).toLowerCase() + s.substring(1);
        }

        private static String Euro(BigDecimal b) {
            return SezioniUI.ConSimbolo(b.setScale(2, RoundingMode.HALF_UP));
        }

        /** Sotto il centesimo resta la prima cifra che conta: una riga a zero non direbbe che la commissione c'è. */
        static BigDecimal Tondo(BigDecimal b) {
            BigDecimal t = b.setScale(2, RoundingMode.HALF_UP);
            return t.signum() != 0 || b.signum() == 0 ? t : b.round(new java.math.MathContext(1, RoundingMode.HALF_UP));
        }

        static JPanel Numeri(String[][] numeri, Color[] colori) {
            JComponent[] c = new JComponent[numeri.length];
            for (int i = 0; i < c.length; i++) {
                c[i] = Valore(numeri[i][0], numeri[i][1], colori == null ? null : colori[i]);
                c[i].setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 26));
            }
            return SezioniUI.FilaACapo(0, c);
        }

        private void Tabella(JPanel centro, String[] titoli, List<Object[]> righe, int[] larghezze, int... importi) {
            Riempi(tabella, titoli, righe, larghezze, importi);
            centro.add(Scorri(tabella), BorderLayout.CENTER);
        }

        /** Un elenco di sola lettura, con l'ID del movimento nell'ultima colonna, che non si vede. Si può richiamare sulla stessa tabella ({@link GUI_OrigineCosto}). */
        static void Riempi(JTable tabella, String[] titoli, List<Object[]> righe, int[] larghezze, int... importi) {
            DefaultTableModel m = new DefaultTableModel(titoli, 0) {
                private static final long serialVersionUID = 1L;

                @Override
                public boolean isCellEditable(int r, int c) {
                    return false;
                }

                @Override
                public Class<?> getColumnClass(int c) {
                    for (int i : importi) if (i == c) return BigDecimal.class;
                    return Object.class;
                }
            };
            righe.forEach(m::addRow);
            tabella.setModel(m);
            tabella.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            Tabelle.PreparaDate(tabella);
            for (int c = 0; c < larghezze.length; c++) {
                boolean importo = false;
                for (int i : importi) importo |= i == c;
                Colonna(tabella, c, titoli[c], importo ? 84 : 90, larghezze[c], importo ? new Importo() : new Cella(Colonne.TESTO));
            }
            Nascondi(tabella, titoli.length - 1);
            PreparaElenco(tabella, TESTA);
            tabella.setRowSorter(new TableRowSorter<>(m));
        }

        /** La tabella con le barre di scorrimento e il menu dei movimenti, in sola consultazione. Una riga senza ID non è un movimento solo, e il menu non si apre. */
        static JScrollPane Scorri(JTable tabella) {
            tabella.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseReleased(MouseEvent e) {
                    int id = tabella.getModel().getColumnCount() - 1, riga = tabella.rowAtPoint(e.getPoint());
                    if (riga < 0 || !String.valueOf(tabella.getModel().getValueAt(tabella.convertRowIndexToModel(riga), id)).isEmpty())
                        Principale.ApriMenuMovimenti(tabella, e, id, Funzioni.ProfiloMenuMovimenti.CONSULTAZIONE, null);
                }
            });
            JScrollPane s = new JScrollPane(tabella);
            SegueLarghezza(tabella, s, TESTA);
            return s;
        }

        /** Un importo con il simbolo dell'euro, e «meno di 0,01 €» quando arrotondato sparirebbe. */
        private static final class Importo extends Cella {
            Importo() {
                super(Colonne.EURO);
            }

            @Override
            String Testo(JTable t, Object valore, int riga) {
                BigDecimal b = (BigDecimal) valore;
                return b.signum() != 0 && b.abs().compareTo(new BigDecimal("0.005")) < 0 ? "meno di 0,01 €" : super.Testo(t, valore, riga);
            }
        }
    }
}
