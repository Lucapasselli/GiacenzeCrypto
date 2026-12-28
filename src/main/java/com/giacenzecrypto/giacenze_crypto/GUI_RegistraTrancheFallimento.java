package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.Principale_Fallimenti.RigaAnteprima;
import com.giacenzecrypto.giacenze_crypto.Principale_Fallimenti.Ricevuta;
import com.giacenzecrypto.giacenze_crypto.Principale_Fallimenti.Tranche;
import com.giacenzecrypto.giacenze_crypto.Principale_FallimentiVista.Procedura;
import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Fatto;
import com.giacenzecrypto.giacenze_crypto.SezioniUI.Colore;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Window;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.RowFilter;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.table.DefaultTableModel;

/**
 * La finestra <i>Registra un rimborso</i> della pagina <i>Fallimenti piattaforme</i> (rifatta il 27/12/2026): che cosa è arrivato, quanto ha pagato la procedura e quando. A destra che cosa succede,
 * rifatto a ogni lettera con {@link Principale_Fallimenti#PreparaTranche}, che è la stessa funzione che poi scrive i movimenti.
 */
final class GUI_RegistraTrancheFallimento extends JDialog {

    private static final long serialVersionUID = 1L;

    private boolean registrato;

    /** @return {@code true} se il rimborso è registrato (i movimenti sono cambiati) */
    static boolean Mostra(Window owner, Procedura p, List<String> presentati) {
        GUI_RegistraTrancheFallimento d = new GUI_RegistraTrancheFallimento(owner, p, presentati);
        d.setVisible(true);
        return d.registrato;
    }

    private GUI_RegistraTrancheFallimento(Window owner, Procedura procedura, List<String> presentati) {
        super(owner, "Registra un rimborso", ModalityType.APPLICATION_MODAL);
        Pannello p = new Pannello(procedura, presentati, () -> ImportUI.Riadatta(this));
        JButton annulla = ImportUI.Pulsante("Annulla", "Annulla", false, 38, this::dispose);
        p.registra.addActionListener(e -> {
            registrato = p.Registra();
            if (registrato) dispose();
        });
        p.add(ImportUI.Pronto(ImportUI.Piede(p.avviso, annulla, p.registra)), BorderLayout.SOUTH);
        ImportUI.PreparaSuMisura(this, p, 1160, owner);
        SwingUtilities.invokeLater(p.deposito.getRowCount() > 0 ? p.deposito::requestFocusInWindow : p.euro::requestFocusInWindow);
    }

    /** La finestra senza la finestra. */
    static final class Pannello extends JPanel {
        private static final long serialVersionUID = 1L;
        private static final int VALORE = 4;

        final TabellaConSpunte deposito = new TabellaConSpunte("RimborsoDepositi", new String[] {"", "Arrivato il", "Dove", "Quantità", "Valore"},
                new SchedaUI.Colonne[] {null, SchedaUI.Colonne.TESTO, SchedaUI.Colonne.TESTO, SchedaUI.Colonne.TESTO, SchedaUI.Colonne.EURO}, VALORE);
        final JTextField euro = new JTextField(), percentuale = new JTextField(), dollari = new JTextField(), atteso = new JTextField(), quando = new JTextField(), cerca = new JTextField(16);
        final JCheckBox natura = PulizieUI.Casella("È la stessa moneta restituita: il costo passa alla moneta, senza plusvalenza", false);
        final JButton registra = ImportUI.Pulsante("Registra il rimborso", "Salva", true, 38, () -> { });
        final JTextArea avviso = OpzioniUI.Spento("");
        private final JPanel dentroSuccede = SchedaUI.Bordo(0, 0), dentroMovimenti = SchedaUI.Bordo(0, 0);
        private final JPanel schedaMovimenti = MascheraUI.Scheda("Sui movimenti", dentroMovimenti, null);
        private final transient Procedura p;
        private final transient List<String[]> depositi;
        private final transient List<String> presentati;
        private final transient Runnable cambiato;
        /** Il costo è già stato usato tutto: percentuale, dollari e recupero atteso non servono. */
        private final boolean finito;
        private boolean scrivo, dollariScritti, quandoScritto;
        private final Timer aspetta = new Timer(250, e -> {
            if (isShowing()) Mostra();
        });
        private final JLabel attimo = MascheraUI.EtichettaPiccola("Un attimo prima del deposito.");
        private transient Tranche tranche;

        Pannello(Procedura p, List<String> presentati, Runnable cambiato) {
            super(new BorderLayout(0, 14));
            this.p = p;
            this.presentati = presentati;
            this.cambiato = cambiato;
            aspetta.setRepeats(false);
            finito = Principale_Fallimenti.CreditoEsaurito(p.piano());
            long ultimo = Principale_Fallimenti.IstanteUltimaTranche(p.Id());
            //un rimborso viene dopo quelli già registrati, e il deposito dopo il rimborso
            depositi = Principale_Fallimenti.DepositiCandidati(p.piano()).stream().filter(v -> FunzioniDate.ConvertiDataIDinLong(v[0].split("_")[0]) > ultimo + 60_000).toList();
            setBorder(BorderFactory.createEmptyBorder(16, 20, 14, 20));
            for (String[] v : depositi) {
                BigDecimal valore = Principale_FallimentiVista.Numero(v[15]).abs().setScale(2, RoundingMode.HALF_UP);
                deposito.modello.addRow(new Object[] {false, v[1], PulizieUI.Nome(new Principale_GruppiVista.Wallet(CopieMovimenti.Wallet(v), 0, "", "")),
                    Principale_FallimentiVista.Quantita(Principale_FallimentiVista.Numero(v[13])) + " " + v[11], valore.signum() == 0 ? null : valore});
            }
            deposito.ordine.setSortable(3, false);
            for (JTextField f : List.of(euro, percentuale, dollari, atteso, quando)) f.setPreferredSize(new Dimension(130, 34));
            quando.setPreferredSize(new Dimension(200, 34));
            quando.putClientProperty("JTextField.placeholderText", "gg/mm/aaaa hh:mm");
            cerca.putClientProperty("JTextField.placeholderText", "Cerca");
            cerca.putClientProperty("JTextField.showClearButton", true);
            atteso.setText(Principale_FallimentiVista.PerCampo(p.piano().RecuperoAtteso));
            atteso.setToolTipText("Quanto pensi di ricevere in tutto. Divide il costo fra i rimborsi, e vale da questo in poi");
            euro.setToolTipText("Un bonifico, PayPal o delle azioni valutate in euro: il conto su cui sono arrivati non è nel programma");
            natura.setVisible(false);

            JPanel quanto = new JPanel(new GridLayout(1, 0, 12, 0));
            quanto.setOpaque(false);
            quanto.add(MascheraUI.Campo("Percentuale del credito", percentuale));
            quanto.add(MascheraUI.Campo("Oppure dollari", dollari));
            quanto.add(MascheraUI.Campo("Recupero atteso in tutto (%)", atteso));
            dollari.setEnabled(p.piano().CreditoUSD != null && p.piano().CreditoUSD.signum() > 0);
            if (!dollari.isEnabled()) dollari.setToolTipText("Serve il credito ammesso in dollari: si scrive da «Correggi i dati»");
            JComponent sopra = depositi.isEmpty() ? OpzioniUI.Spento("Dopo la domanda, e dopo l'ultimo rimborso, non c'è nessun deposito da classificare su un'altra piattaforma.")
                    : new SchedaUI.DueEstremi(SezioniUI.Fila(FlowLayout.LEFT, 0, MascheraUI.EtichettaPiccola("I depositi non ancora classificati, dopo l'ultimo rimborso.")), SezioniUI.Fila(FlowLayout.RIGHT, 0, cerca));
            JPanel sinistra = ImportUI.InColonna(10, SchedaUI.Grande("1. Che cosa è arrivato", 2f), sopra, deposito.scorri, ImportUI.Fila(8, new JLabel("Euro arrivati fuori dal programma"), euro), natura,
                    SchedaUI.Grande("2. Quanto ha pagato la procedura", 2f), quanto, SchedaUI.Grande(finito ? "2. Quando" : "3. Quando", 2f),
                    ImportUI.Fila(8, quando, attimo));
            deposito.scorri.setVisible(!depositi.isEmpty());
            if (finito) {
                quanto.setVisible(false);
                sinistra.getComponent(5).setVisible(false);
            }
            JPanel destra = new JPanel(new SchedaUI.Pila(10)) {
                private static final long serialVersionUID = 1L;

                @Override
                public Dimension getPreferredSize() {
                    return new Dimension(400, super.getPreferredSize().height);
                }
            };
            destra.setOpaque(false);
            destra.add(MascheraUI.Scheda("Che cosa succede", dentroSuccede, null));
            destra.add(schedaMovimenti);
            JPanel due = SchedaUI.Bordo(16, 0), adestra = SchedaUI.Bordo(0, 0);
            adestra.add(destra, BorderLayout.NORTH);
            due.add(sinistra, BorderLayout.CENTER);
            due.add(adestra, BorderLayout.EAST);
            add(ImportUI.Pronto(ImportUI.InColonna(12, SchedaUI.Testuale(SchedaUI.Grande("Un rimborso di " + p.Nome(), 5f)), due)), BorderLayout.CENTER);
            deposito.Misura(Math.max(2, Math.min(7, depositi.size())), new int[] {0, 140, 110, 120, 90}, new int[] {0, 150, 150, 150, 120});
            avviso.setForeground(Principale_GiacenzeaData_Maschera.Arancio());

            ImportUI.AlCambiare(cerca, this::Filtra);
            ImportUI.AlCambiare(percentuale, () -> Ricava(false));
            ImportUI.AlCambiare(dollari, () -> Ricava(true));
            ImportUI.AlCambiare(atteso, aspetta::restart);
            ImportUI.AlCambiare(euro, aspetta::restart);
            ImportUI.AlCambiare(quando, () -> {
                if (!scrivo) quandoScritto = !quando.getText().isBlank();
                aspetta.restart();
            });
            natura.addActionListener(e -> Mostra());
            deposito.modello.addTableModelListener(e -> {
                Quando();
                Mostra();
            });
            Mostra();
        }

        private void Filtra() {
            String c = cerca.getText().trim().toLowerCase(Locale.ROOT);
            //quelli con la spunta restano sempre in vista
            deposito.ordine.setRowFilter(c.isEmpty() ? null : new RowFilter<DefaultTableModel, Integer>() {
                @Override
                public boolean include(Entry<? extends DefaultTableModel, ? extends Integer> e) {
                    if (Boolean.TRUE.equals(e.getValue(0))) return true;
                    return (FunzioniDate.DataItaliana(String.valueOf(e.getValue(1))) + " " + e.getValue(2) + " " + e.getValue(3)).toLowerCase(Locale.ROOT).contains(c);
                }
            });
        }

        /** Percentuale e dollari dicono la stessa cosa: scrivendo una si riempie l'altra. */
        private void Ricava(boolean daiDollari) {
            if (scrivo) return;
            dollariScritti = daiDollari;
            BigDecimal credito = p.piano().CreditoUSD;
            if (credito != null && credito.signum() > 0) {
                scrivo = true;
                try {
                    if (daiDollari) {
                        BigDecimal d = Principale_FallimentiVista.Importo(dollari.getText());
                        percentuale.setText(d == null ? "" : Principale_FallimentiVista.PerCampo(d.multiply(Principale_FallimentiVista.CENTO).divide(credito, 4, RoundingMode.HALF_UP)));
                    } else {
                        BigDecimal x = Principale_FallimentiVista.LeggiPercentuale(percentuale.getText());
                        dollari.setText(x == null ? "" : FormatoNumeri.PerCampo(credito.multiply(x).divide(Principale_FallimentiVista.CENTO, 2, RoundingMode.HALF_UP)));
                    }
                } finally {
                    scrivo = false;
                }
            }
            aspetta.restart();
        }

        /** Un minuto prima del primo deposito scelto, finché la data non la scrive l'utente. */
        private void Quando() {
            if (quandoScritto) return;
            long primo = deposito.Spuntate().stream().mapToLong(i -> FunzioniDate.ConvertiDataIDinLong(depositi.get(i)[0].split("_")[0])).min().orElse(0);
            scrivo = true;
            quando.setText(primo == 0 ? "" : Principale_Fallimenti.IstanteItaliano(primo - 60_000));
            scrivo = false;
        }

        private List<Ricevuta> Ricevute() {
            List<Ricevuta> l = new ArrayList<>();
            for (int i : deposito.Spuntate()) {
                String[] v = depositi.get(i);
                Ricevuta r = new Ricevuta();
                r.Moneta = v[11];
                r.Tipo = v[12];
                r.Qta = Principale_FallimentiVista.Numero(v[13]).abs();
                r.ValoreEUR = deposito.Euro(i);
                r.IDDeposito = v[0];
                r.InNatura = natura.isVisible() && natura.isSelected();
                l.add(r);
            }
            BigDecimal e = Principale_FallimentiVista.Importo(euro.getText());
            if (e != null && e.signum() > 0) {
                Ricevuta r = new Ricevuta();
                r.Moneta = "EUR";
                r.Tipo = "FIAT";
                r.Qta = r.ValoreEUR = e;
                l.add(r);
            }
            return l;
        }

        private BigDecimal Percentuale() {
            return finito ? null : Principale_FallimentiVista.LeggiPercentuale(percentuale.getText());
        }

        private BigDecimal Atteso() {
            return finito ? null : Principale_FallimentiVista.LeggiPercentuale(atteso.getText());
        }

        /** Perché non si può ancora registrare, vuoto se si può. */
        String Manca() {
            if (!euro.getText().isBlank() && Principale_FallimentiVista.Importo(euro.getText()) == null) return "Non capisco gli euro arrivati fuori. Si scrive per esempio 1250,50.";
            List<Ricevuta> l = Ricevute();
            if (l.isEmpty()) return "Scegli che cosa è arrivato, o scrivi gli euro.";
            for (Ricevuta r : l) if (r.ValoreEUR == null) return "Scrivi quanto valeva " + r.Moneta + ", nella colonna Valore.";
            if (!finito) {
                if (!dollari.getText().isBlank() && Principale_FallimentiVista.Importo(dollari.getText()) == null) return "Non capisco i dollari. Si scrive per esempio 1250,50.";
                BigDecimal x = Percentuale(), a = Atteso();
                if (x == null || x.signum() <= 0) return dollari.isEnabled() ? "Scrivi quanto ha pagato la procedura, in percentuale o in dollari." : "Scrivi quale percentuale del credito ha pagato la procedura.";
                if (a == null || a.signum() <= 0) return "Il recupero atteso è una percentuale, per esempio 60.";
            }
            if (quando.getText().isBlank()) return "Scrivi quando è arrivato.";
            return "";
        }

        private void Mostra() {
            aspetta.stop();
            //una moneta sola, la stessa che era bloccata: solo allora può essere una restituzione
            List<Integer> s = deposito.Spuntate();
            boolean puo = !finito && p.crediti().size() == 1 && s.size() == 1 && depositi.get(s.get(0))[11].equalsIgnoreCase(p.crediti().get(0).MonetaOriginale) && euro.getText().isBlank();
            natura.setVisible(puo);
            if (!puo) natura.setSelected(false);
            attimo.setVisible(!s.isEmpty() && !quandoScritto);
            String no = Manca();
            tranche = no.isEmpty() ? Principale_Fallimenti.PreparaTranche(p.piano(), quando.getText().trim(), Percentuale(), Atteso(), Ricevute()) : null;
            if (tranche != null && tranche.Errore != null) {
                no = tranche.Errore;
                tranche = null;
            }
            avviso.setText(no);
            registra.setEnabled(tranche != null);
            List<JComponent> k = tranche == null ? List.of(OpzioniUI.Spento("Qui vedi quanto credito usa il rimborso e la plusvalenza, prima di registrarlo.")) : Succede(), m = tranche == null ? List.of() : Movimenti();
            k.forEach(ImportUI::Pronto);
            m.forEach(ImportUI::Pronto);
            SchedaUI.Metti(dentroSuccede, 10, k);
            SchedaUI.Metti(dentroMovimenti, 9, m);
            schedaMovimenti.setVisible(!m.isEmpty());
            cambiato.run();
        }

        private String Anno() {
            return FunzioniDate.ConvertiDatadaLongAlSecondo(Principale_Fallimenti.IstanteDigitato(quando.getText().trim())).substring(0, 4);
        }

        private List<JComponent> Succede() {
            BigDecimal ricevuto = BigDecimal.ZERO, usato = BigDecimal.ZERO, passato = BigDecimal.ZERO, inEuro = BigDecimal.ZERO;
            for (RigaAnteprima a : tranche.Anteprima) {
                BigDecimal costo = a.Costo == null ? BigDecimal.ZERO : a.Costo;
                if (a.Realizza) {
                    ricevuto = ricevuto.add(a.Valore);
                    usato = usato.add(costo);
                } else if (a.Costo != null) passato = passato.add(costo);
                else inEuro = inEuro.add(a.Valore);
            }
            BigDecimal risultato = ricevuto.subtract(usato);
            List<String[]> v = new ArrayList<>();
            boolean realizza = ricevuto.signum() != 0 || usato.signum() != 0;
            if (realizza) {
                v.add(new String[] {inEuro.signum() > 0 ? "Ricevi per le cripto" : "Ricevi", SezioniUI.ConSimbolo(ricevuto)});
                v.add(new String[] {"Costo che usa", SezioniUI.ConSimbolo(usato.negate())});
            }
            if (passato.signum() != 0) v.add(new String[] {"Costo che passa alle monete", SezioniUI.ConSimbolo(passato)});
            List<JComponent> l = new ArrayList<>(List.of(GUI_FallimentiPiattaforme_Pannello.ContoDi(v, (risultato.signum() < 0 ? "Minusvalenza " : "Plusvalenza ") + Anno(), risultato)));
            if (inEuro.signum() > 0) l.add(EffettoSpostamento.Fatto(SezioniUI.ConSimbolo(inEuro) + " vanno al credito in euro", "Quella parte non è una plusvalenza su cripto, e resta fuori dai quadri."));
            if (finito || tranche.Frazione.signum() == 0 && !p.InEuro()) {
                l.add(EffettoSpostamento.Fatto("Il credito è già finito", "Il costo l'hanno usato i rimborsi di prima, quindi è tutto plusvalenza."));
                return l;
            }
            long istante = Principale_Fallimenti.IstanteDigitato(quando.getText().trim());
            if (p.chiusa() != null) istante = Math.min(istante, FunzioniDate.ConvertiDatainLongMinuto(p.chiusa()) - 1);
            BigDecimal prima = Principale_FallimentiVista.Percentuale(p.crediti(), istante), usa = tranche.Frazione.multiply(Principale_FallimentiVista.CENTO).min(prima), dopo = prima.subtract(usa);
            if (tranche.Frazione.signum() > 0) {
                if (p.crediti().size() == 1) {
                    BigDecimal q = tranche.Anteprima.stream().map(a -> a.QtaUscita).reduce(BigDecimal.ZERO, BigDecimal::add);
                    l.add(EffettoSpostamento.Fatto("Escono " + Principale_FallimentiVista.Quantita(q) + " " + p.crediti().get(0).MonetaOriginale + " di credito", "Il " + Principale_FallimentiVista.Per(usa) + " di quelli bloccati."));
                } else l.add(EffettoSpostamento.Fatto("Esce il " + Principale_FallimentiVista.Per(usa) + " del credito", "Di ogni moneta la stessa parte."));
                l.add(new GUI_FallimentiPiattaforme_Pannello.BarraCredito(new double[] {1 - prima.doubleValue() / 100, usa.doubleValue() / 100, dopo.doubleValue() / 100}, Colore.VERDE, Colore.ARANCIO, Colore.BLU));
                l.add(new SchedaUI.DueEstremi(SezioniUI.Fila(FlowLayout.LEFT, 0, MascheraUI.EtichettaPiccola("Prima restava il " + Principale_FallimentiVista.Per(prima))),
                        SezioniUI.Fila(FlowLayout.RIGHT, 0, MascheraUI.EtichettaPiccola("Dopo resta il " + Principale_FallimentiVista.Per(dopo)))));
            }
            return l;
        }

        private List<JComponent> Movimenti() {
            List<JComponent> l = new ArrayList<>();
            List<Integer> s = deposito.Spuntate();
            if (!s.isEmpty()) {
                Set<String> dove = new LinkedHashSet<>();
                for (int i : s) dove.add(String.valueOf(deposito.modello.getValueAt(i, 2)));
                l.add(EffettoSpostamento.Fatto((s.size() == 1 ? "Il deposito su " : "I " + s.size() + " depositi su ") + Principale_PulizieVista.Congiungi(new ArrayList<>(dove)) + (s.size() == 1 ? " viene collegato" : " vengono collegati"),
                        s.size() == 1 ? "Non resta da classificare." : "Non restano da classificare."));
            }
            BigDecimal e = Principale_FallimentiVista.Importo(euro.getText());
            if (e != null && e.signum() > 0) l.add(EffettoSpostamento.Fatto("Gli euro escono con un prelievo", "Il programma non segue il conto su cui sono arrivati."));
            if (p.chiusa() != null) l.add(EffettoSpostamento.Fatto("La chiusura si sposta", "Era del " + FunzioniDate.DataItaliana(p.chiusa()) + ". Si toglie e si rifà subito dopo il rimborso, con quello che resta."));
            for (Fatto f : Principale_FallimentiVista.Presentati(presentati, Integer.parseInt(Anno()))) l.add(EffettoSpostamento.Fatto(f.titolo(), f.testo()));
            return l;
        }

        /** @return {@code false} se non si è registrato niente: il motivo è scritto nella finestra */
        boolean Registra() {
            if (!deposito.Ferma()) {
                avviso.setText(deposito.InDubbio() ? "" : "Non capisco il valore scritto nella tabella. Si scrive per esempio 1250,50.");
                return false;
            }
            //un numero diverso da quello letto fino a qui cambia il risultato: prima lo si rivede
            if (NumeroDubbio.Chiarisci(euro, true, this) != NumeroDubbio.Esito.COME_LETTO || !finito && NumeroDubbio.Chiarisci(dollari, true, this) != NumeroDubbio.Esito.COME_LETTO) return false;
            Mostra();
            if (tranche == null) return false;
            String no = Principale_Fallimenti.RegistraTranche(p.piano(), quando.getText().trim(), Percentuale(), finito || !dollariScritti ? null : Principale_FallimentiVista.Importo(dollari.getText()), Atteso(), Ricevute());
            if (no == null) return true;
            avviso.setText(no);
            return false;
        }
    }
}
