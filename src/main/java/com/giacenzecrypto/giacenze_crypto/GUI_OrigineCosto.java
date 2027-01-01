package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.SchedaUI.*;

import com.giacenzecrypto.giacenze_crypto.OrigineCosto.Origine;
import com.giacenzecrypto.giacenze_crypto.OrigineCosto.Passaggio;
import com.giacenzecrypto.giacenze_crypto.OrigineCosto.Risultato;
import com.giacenzecrypto.giacenze_crypto.OrigineCosto.Tipo;
import com.giacenzecrypto.giacenze_crypto.OrigineCosto.Voce;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Window;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;

/**
 * Da dove viene il costo di una vendita o di uno scambio (31/12/2026): dove nasce, e gli scambi attraversati. Sola consultazione, i conti sono in {@link OrigineCosto}.
 * Sorella di {@link GUI_OrigineCommissioni}, da cui prende i pezzi. A codice, senza {@code .form}.
 */
final class GUI_OrigineCosto extends JDialog {

    private static final long serialVersionUID = 1L;

    /** Il pulsante che la apre. «Da dove viene il costo» nella scheda è già il titolo di un riquadro. */
    static final String PULSANTE = "Origine del costo", SUGGERIMENTO = "Dice in quali acquisti, premi o scambi è nato il costo, anche molti passaggi prima";

    static void Apri(String id, Window owner) {
        String[] v = Principale.MappaCryptoWallet.get(id);
        if (OrigineCosto.Serve(v)) new GUI_OrigineCosto(v, owner).setVisible(true);
    }

    private GUI_OrigineCosto(String[] v, Window owner) {
        super(owner, "Da dove viene il costo", ModalityType.APPLICATION_MODAL);
        Pannello p = ImportUI.Pronto(new Pannello(v, id -> Apri(id, this), this::dispose));
        p.Pronto();
        ImportUI.Prepara(this, p, 1000, 560, owner, this::dispose);
        SwingUtilities.invokeLater(p.tabella::requestFocusInWindow);
    }

    /** Il contenuto, senza la finestra: i test lo costruiscono senza schermo. */
    static final class Pannello extends JPanel {
        private static final long serialVersionUID = 1L;

        final JTable tabella = new JTable();
        final Risultato r;
        final JToggleButton[] viste;
        final JButton segui, tutte;
        /** Le righe dell'elenco, nell'ordine del modello. Vuote mentre si guardano i passaggi. */
        private List<Voce> voci = List.of();
        private boolean unaPerUna;

        /** @param apri apre l'origine del costo di uno scambio */
        Pannello(String[] v, Consumer<String> apri, Runnable chiudi) {
            super(new BorderLayout(0, 12));
            setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));
            r = OrigineCosto.Di(v);
            JLabel sotto = Testuale(MascheraUI.EtichettaPiccola(Principale_TransazioniVista.Titolo(v) + ", " + Principale_DettaglioVista.NomeWallet(v[3]) + ", " + FunzioniDate.DataItaliana(FunzioniDate.DataOraAlSecondo(v))));
            sotto.setMinimumSize(new Dimension(20, sotto.getPreferredSize().height));
            add(ImportUI.Testata("Da dove viene il costo", sotto, ImportUI.DiTestata("Guida", "Libro", "Apre il manuale", () -> DocumentiAiuto.Apri(DocumentiAiuto.CALCOLO_PLUSVALENZE_OPZIONI, "origine-costo"))), BorderLayout.NORTH);

            List<String[]> numeri = new ArrayList<>(List.<String[]>of(new String[] {"Costo", SezioniUI.ConSimbolo(r.costo().setScale(2, RoundingMode.HALF_UP))}));
            BigDecimal totale = r.Totale();
            for (Tipo t : Tipo.values()) {
                if (r.origini().stream().noneMatch(o -> o.tipo() == t)) continue;
                BigDecimal euro = r.Totale(t);
                numeri.add(new String[] {t.nome, SezioniUI.ConSimbolo(euro.setScale(2, RoundingMode.HALF_UP)) + (totale.signum() == 0 ? "" : " (" + Percento(Parte(euro)) + ")")});
            }
            viste = new JToggleButton[] {new JToggleButton("Dove nasce (" + Principale_TransazioniVista.Numero(r.origini().size()) + ")", true),
                new JToggleButton(OrigineCosto.NomePassaggi(r) + " (" + Principale_TransazioniVista.Numero(r.passaggi().size()) + ")")};
            viste[1].setEnabled(!r.passaggi().isEmpty());
            tutte = SezioniUI.Leggero(" ", "Cerca", "Le origini più piccole si riuniscono per tipo e anno", this::Tutte);
            JPanel scelte = Bordo(10, 0);
            scelte.add(Selettore(viste, i -> Mostra()), BorderLayout.WEST);
            scelte.add(tutte, BorderLayout.EAST);
            JPanel elenco = Bordo(0, 8), centro = Bordo(0, 12);
            elenco.add(scelte, BorderLayout.NORTH);
            elenco.add(GUI_OrigineCommissioni.Pannello.Scorri(tabella), BorderLayout.CENTER);
            centro.add(GUI_OrigineCommissioni.Pannello.Numeri(numeri.toArray(new String[0][]), null), BorderLayout.NORTH);
            centro.add(elenco, BorderLayout.CENTER);
            add(centro, BorderLayout.CENTER);

            segui = ImportUI.Pulsante("Segui lo scambio", "FrecceContrapposte", false, 38, () -> apri.accept(Scelta().movimento()[0]));
            tabella.getSelectionModel().addListSelectionListener(e -> segui.setEnabled(Scelta() != null && Scelta().tipo() == Tipo.SCAMBIO && OrigineCosto.Serve(Scelta().movimento())));
            boolean scambi = r.origini().stream().anyMatch(o -> o.tipo() == Tipo.SCAMBIO);
            segui.setVisible(scambi);
            List<String> nota = new ArrayList<>();
            if (scambi) nota.add("Uno scambio che ha generato plusvalenza fa ripartire il costo dal suo valore.\n«Segui lo scambio» mostra da dove veniva il costo di quello selezionato.");
            if (r.origini().stream().anyMatch(o -> o.tipo() == Tipo.MANCA)) nota.add("Per una parte della quantità manca l'acquisto, e il suo costo è zero.");
            if (DeduzioneCommissioni.Dedotte(v).signum() != 0) nota.add("Le commissioni dedotte non sono comprese, hanno la loro finestra.");
            add(ImportUI.Piede(nota.isEmpty() ? null : SezioniUI.Nota(String.join("\n", nota)), segui, ImportUI.Pulsante("Chiudi", "Annulla", false, 38, chiudi)), BorderLayout.SOUTH);
            Mostra();
        }

        /** Righe, intestazione e selettore alti quanto i caratteri dei dialoghi, più grandi di quelli con cui sono nati. */
        void Pronto() {
            ImportUI.MisuraVoci(32, viste);
            tabella.getTableHeader().setFont(tabella.getFont());
            Mostra();
        }

        private Origine Scelta() {
            int riga = tabella.getSelectedRow();
            return riga < 0 || voci.isEmpty() ? null : voci.get(tabella.convertRowIndexToModel(riga)).una();
        }

        private void Tutte() {
            unaPerUna = !unaPerUna;
            Mostra();
        }

        private void Mostra() {
            boolean origini = viste[0].isSelected();
            tutte.setVisible(origini && OrigineCosto.Riunite(r));
            ImportUI.Testo(tutte, unaPerUna ? "Riunisci le più piccole" : "Mostra tutte una per una");
            voci = origini ? OrigineCosto.Elenco(r, unaPerUna) : List.of();
            List<Object[]> righe = new ArrayList<>();
            if (origini) {
                for (Voce x : voci) righe.add(new Object[] {x.data(), x.testo(), x.wallet(), x.quantita(), Tondo(x.iniziale()), Tondo(x.euro()), Parte(x.euro()), x.una() == null ? "" : x.una().movimento()[0]});
                GUI_OrigineCommissioni.Pannello.Riempi(tabella, new String[] {"Data", "Dove nasce", "Wallet", "Quantità usata", "Costo iniziale", "Nel costo", "Parte", "ID"}, righe, new int[] {150, 220, 105, 150, 115, 110, 80}, 4, 5, 6);
            } else {
                for (Passaggio x : r.passaggi()) {
                    String[] v = x.movimento();
                    righe.add(new Object[] {v[1], OrigineCommissioni.Operazione(v), Principale_DettaglioVista.NomeWallet(v[3]), OrigineCosto.Qta(x.ceduta(), v[8]), OrigineCosto.Qta(x.ricevuta(), v[11]), Tondo(x.euro()), Parte(x.euro()), v[0]});
                }
                GUI_OrigineCommissioni.Pannello.Riempi(tabella, new String[] {"Data", "Movimento", "Wallet", "Quantità ceduta", "Quantità ricevuta", "Costo che porta", "Parte", "ID"}, righe, new int[] {150, 215, 100, 140, 145, 135, 80}, 5, 6);
            }
            Cella aDestra = new Cella(Colonne.QUANTITA) {
                @Override
                String Testo(JTable t, Object valore, int riga) {
                    return String.valueOf(valore);
                }
            };
            for (int c = 3; c < (origini ? 4 : 5); c++) ColonnaDi(tabella, c).setCellRenderer(aDestra);
            ColonnaDi(tabella, 0).setMinWidth(tabella.getFontMetrics(tabella.getFont()).stringWidth("00/00/0000 00:00") + 18);
            ColonnaDi(tabella, 6).setCellRenderer(new Cella(Colonne.EURO) {
                @Override
                String Testo(JTable t, Object valore, int riga) {
                    return r.Totale().signum() == 0 ? "" : Percento((BigDecimal) valore);
                }
            });
            PreparaElenco(tabella, 30);
            tabella.setRowHeight(AltezzaRiga(tabella) + 4);
            segui.setEnabled(false);
        }

        private static BigDecimal Tondo(BigDecimal b) {
            return GUI_OrigineCommissioni.Pannello.Tondo(b);
        }

        /** @return la parte del costo, in percento */
        private BigDecimal Parte(BigDecimal euro) {
            BigDecimal t = r.Totale();
            return t.signum() == 0 ? BigDecimal.ZERO : euro.multiply(new BigDecimal(100)).divide(t, 6, RoundingMode.HALF_UP);
        }

        static String Percento(BigDecimal p) {
            BigDecimal uno = p.setScale(1, RoundingMode.HALF_UP);
            return uno.signum() == 0 && p.signum() != 0 ? "meno di 0,1%" : uno.toPlainString().replace('.', ',') + "%";
        }
    }
}
