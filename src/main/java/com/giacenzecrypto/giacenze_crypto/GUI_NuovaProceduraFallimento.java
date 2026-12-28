package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.Principale_Fallimenti.Posizione;
import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Fatto;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.Window;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;

/**
 * La finestra <i>Nuova procedura</i> della pagina <i>Fallimenti piattaforme</i> (rifatta il 27/12/2026): quale piattaforma e quando, che cosa c'era quel giorno, il credito ammesso. A destra che cosa
 * succede, prima di crearla. Le giacenze si leggono da sole quando piattaforma e data ci sono, fuori dal thread della grafica perché i prezzi possono venire dalla rete.
 */
final class GUI_NuovaProceduraFallimento extends JDialog {

    private static final long serialVersionUID = 1L;

    /**
     * Quello che c'era sulla piattaforma il giorno della domanda.
     *
     * @param dopo   quanti movimenti ha la piattaforma da quel giorno in poi
     * @param cambio euro per un dollaro, {@code null} se non si sa
     */
    record Lettura(String piattaforma, String data, List<Posizione> posizioni, int dopo, BigDecimal cambio) {
        static Lettura Di(String piattaforma, String data) {
            List<Posizione> l = Principale_Fallimenti.PosizioniAllaData(piattaforma, data);
            Principale_Fallimenti.Valorizza(l, data);
            return new Lettura(piattaforma, data, l, Principale_Fallimenti.MovimentiSuccessivi(piattaforma, data).size(), FallimentiPiattaforme.Numero(Prezzi.CambioUSDEUR("1", data)));
        }
    }

    private String creata;

    /** @return l'id della procedura creata, {@code null} se l'utente ha rinunciato */
    static String Mostra(Window owner, List<String> presentati) {
        GUI_NuovaProceduraFallimento d = new GUI_NuovaProceduraFallimento(owner, presentati);
        d.setVisible(true);
        return d.creata;
    }

    private GUI_NuovaProceduraFallimento(Window owner, List<String> presentati) {
        super(owner, "Nuova procedura", ModalityType.APPLICATION_MODAL);
        Pannello p = new Pannello(presentati, () -> ImportUI.Riadatta(this));
        JButton annulla = ImportUI.Pulsante("Annulla", "Annulla", false, 38, this::dispose);
        p.crea.addActionListener(e -> {
            creata = p.Crea();
            if (creata != null) dispose();
        });
        p.add(ImportUI.Pronto(ImportUI.Piede(p.avviso, annulla, p.crea)), BorderLayout.SOUTH);
        ImportUI.PreparaSuMisura(this, p, 1180, owner);
        SwingUtilities.invokeLater(p.piattaforma::requestFocusInWindow);
    }

    /** La finestra senza la finestra. */
    static final class Pannello extends JPanel {
        private static final long serialVersionUID = 1L;
        private static final String SCEGLI = "Scegli una piattaforma";
        private static final int DOVE = 1, MONETA = 2, QUANTITA = 3, VALORE = 4, DIVENTA = 5;

        final JComboBox<String> piattaforma = new JComboBox<>();
        final JTextField data = new JTextField(), nome = new JTextField(), dollari = new JTextField(), atteso = new JTextField("100");
        final TabellaConSpunte tabella = new TabellaConSpunte("NuovaProcedura", new String[] {"", "Dove", "Moneta", "Quantità", "Valore quel giorno", "Diventa"},
                new SchedaUI.Colonne[] {null, SchedaUI.Colonne.TESTO, SchedaUI.Colonne.TESTO, SchedaUI.Colonne.QUANTITA, SchedaUI.Colonne.EURO, SchedaUI.Colonne.TESTO}, VALORE);
        final JButton crea = ImportUI.Pulsante("Crea la procedura", "Salva", true, 38, () -> { });
        final JTextArea avviso = OpzioniUI.Spento("");
        private final JLabel stato = SchedaUI.Testuale(MascheraUI.EtichettaPiccola(" "));
        private final JPanel dentroSuccede = SchedaUI.Bordo(0, 0), dentroGuarda = SchedaUI.Bordo(0, 0), sotto = SchedaUI.Bordo(0, 0);
        private final JPanel schedaSuccede = MascheraUI.Scheda("Che cosa succede", dentroSuccede, null), schedaGuarda = MascheraUI.Scheda("Da guardare", dentroGuarda, null);
        private final transient List<String> presentati;
        private final transient Runnable cambiato;
        private transient Lettura lettura;
        private transient SwingWorker<Lettura, Void> lavoro;
        /** Il costo che si porta dietro il credito, {@code null} se non è calcolato. */
        private transient BigDecimal costo;
        private boolean aMano, scrivo;
        private String notaProposta = "";
        /** A finestra chiusa non parte più niente: la lettura va in rete e la prova tocca per un attimo i movimenti veri. */
        private final Timer leggi = new Timer(450, e -> {
            if (isShowing()) Leggi();
        }), prova = new Timer(250, e -> {
            if (isShowing()) Costo();
        });

        Pannello(List<String> presentati, Runnable cambiato) {
            super(new BorderLayout(0, 14));
            this.presentati = presentati;
            this.cambiato = cambiato;
            leggi.setRepeats(false);
            prova.setRepeats(false);
            setBorder(BorderFactory.createEmptyBorder(16, 20, 14, 20));
            piattaforma.addItem(SCEGLI);
            Principale_Fallimenti.Exchange().forEach(piattaforma::addItem);
            piattaforma.setPrototypeDisplayValue("Una piattaforma con un nome");
            for (JTextField f : List.of(data, nome, dollari, atteso)) f.setPreferredSize(new Dimension(100, 34));
            data.putClientProperty("JTextField.placeholderText", "gg/mm/aaaa");
            nome.setToolTipText("La prima parte del nome dei crediti, per esempio CELSIUS.CREDITO.BTC");
            dollari.setToolTipText("Quello ammesso dalla procedura. Si propone dai valori qui sopra, finché non lo scrivi tu");
            atteso.setToolTipText("Quanto pensi di ricevere in tutto. Divide il costo fra i rimborsi che arriveranno, e si può cambiare a ogni rimborso");

            JPanel uno = Tre(MascheraUI.Campo("Piattaforma", piattaforma), MascheraUI.Campo("Domanda di fallimento", data), MascheraUI.Campo("Nome corto", nome));
            JPanel tre = Tre(MascheraUI.Campo("Credito in dollari", dollari), MascheraUI.Campo("Recupero atteso in tutto (%)", atteso), SchedaUI.Bordo(0, 0));
            sotto.add(ImportUI.InColonna(10, SchedaUI.Grande("2. Che cosa c'era", 2f), MascheraUI.EtichettaPiccola("Il valore si può correggere con quello ammesso dalla procedura."), tabella.scorri,
                    SchedaUI.Grande("3. Il credito", 2f), tre), BorderLayout.CENTER);
            JPanel sinistra = ImportUI.InColonna(10, SchedaUI.Grande("1. Quale piattaforma, e quando", 2f), uno, stato, sotto);
            JPanel destra = new JPanel(new SchedaUI.Pila(10)) {
                private static final long serialVersionUID = 1L;

                @Override
                public Dimension getPreferredSize() {
                    return new Dimension(370, super.getPreferredSize().height);
                }
            };
            destra.setOpaque(false);
            destra.add(schedaSuccede);
            destra.add(schedaGuarda);
            JPanel due = SchedaUI.Bordo(16, 0), adestra = SchedaUI.Bordo(0, 0);
            adestra.add(destra, BorderLayout.NORTH);
            due.add(sinistra, BorderLayout.CENTER);
            due.add(adestra, BorderLayout.EAST);
            add(ImportUI.Pronto(ImportUI.InColonna(12, SchedaUI.Grande("Una piattaforma fallita", 5f), due)), BorderLayout.CENTER);
            avviso.setForeground(Principale_GiacenzeaData_Maschera.Arancio());

            piattaforma.addActionListener(e -> {
                nome.setText(Quale() == null ? "" : Principale_Fallimenti.NomeBreveProposto(Quale()));
                String nota = Principale_FallimentiVista.DomandaNota(Quale());
                if (data.getText().isBlank() || data.getText().equals(notaProposta)) data.setText(nota);
                notaProposta = nota;
                Azzera();
            });
            ImportUI.AlCambiare(data, this::Azzera);
            ImportUI.AlCambiare(nome, this::Nomi);
            ImportUI.AlCambiare(atteso, this::Mostra);
            ImportUI.AlCambiare(dollari, () -> {
                if (!scrivo) aMano = !dollari.getText().isBlank();
                Mostra();
            });
            tabella.modello.addTableModelListener(e -> {
                if (scrivo || e.getColumn() != TabellaConSpunte.SPUNTA && e.getColumn() != VALORE) return;
                Nomi();
                Dollari();
                costo = null;
                prova.restart();
            });
            Mostra();
        }

        private static JPanel Tre(JComponent... c) {
            JPanel g = new JPanel(new GridLayout(1, 0, 12, 0));
            g.setOpaque(false);
            for (JComponent x : c) g.add(x);
            return g;
        }

        private String Quale() {
            return piattaforma.getSelectedIndex() < 1 ? null : (String) piattaforma.getSelectedItem();
        }

        /** Piattaforma o data sono cambiate: le giacenze lette non valgono più. */
        private void Azzera() {
            lettura = null;
            costo = null;
            if (lavoro != null) lavoro.cancel(false);
            leggi.restart();
            Mostra();
        }

        private void Leggi() {
            String giorno = FunzioniDate.GiornoDigitato(data.getText()), quale = Quale();
            if (quale == null || giorno.isEmpty()) {
                Mostra();
                return;
            }
            stato.setText("Leggo che cosa c'era e cerco i prezzi di quel giorno.");
            lavoro = new SwingWorker<>() {
                @Override
                protected Lettura doInBackground() {
                    return Lettura.Di(quale, giorno);
                }

                @Override
                protected void done() {
                    if (isCancelled()) return;
                    try {
                        Carica(get());
                    } catch (Exception e) {
                        LoggerGC.ScriviErrore(e);
                        stato.setText("Non ho potuto leggere le giacenze. Il dettaglio è nel log.");
                    }
                }
            };
            lavoro.execute();
        }

        /** Mostra le giacenze lette. Quello che sembra in custodia resta fuori dal credito, finché non lo sceglie l'utente. */
        void Carica(Lettura l) {
            leggi.stop();
            lettura = l;
            costo = null;
            aMano = false;
            scrivo = true;
            try {
                Tabelle.Funzioni_PulisciTabella(tabella.modello);
                for (Posizione p : l.posizioni) tabella.modello.addRow(new Object[] {!Principale_FallimentiVista.Custodia(p.SottoWallet), p.SottoWallet, p.Moneta, p.Qta.toPlainString(), p.ValoreEUR, ""});
            } finally {
                scrivo = false;
            }
            tabella.Misura(Math.max(2, Math.min(7, l.posizioni.size())), new int[] {0, 74, 66, 84, 146, 230}, new int[] {0, 90, 80, 100, 160, 280});
            Nomi();
            Dollari();
            prova.restart();
            Mostra();
        }

        /** Il nome di ogni credito, rifatto a ogni lettera del nome corto (B61). */
        private void Nomi() {
            if (lettura != null) {
                List<Posizione> dentro = Incluse();
                Map<String, String> nomi = Principale_Fallimenti.NomiToken(Principale_Fallimenti.NormalizzaNomeBreve(nome.getText()), dentro);
                scrivo = true;
                try {
                    for (int i = 0; i < lettura.posizioni.size(); i++) {
                        Posizione p = lettura.posizioni.get(i);
                        tabella.modello.setValueAt(tabella.Spuntata(i) ? nomi.get(p.ChiaveMoneta()) : "resta dov'è", i, DIVENTA);
                    }
                } finally {
                    scrivo = false;
                }
            }
            Mostra();
        }

        /** Le posizioni con la spunta, con il valore scritto nella tabella. */
        private List<Posizione> Incluse() {
            List<Posizione> l = new ArrayList<>();
            if (lettura == null) return l;
            for (int i : tabella.Spuntate()) {
                Posizione p = lettura.posizioni.get(i);
                p.ValoreEUR = tabella.Euro(i);
                l.add(p);
            }
            return l;
        }

        private static BigDecimal Valore(List<Posizione> l, boolean soloFiat) {
            return l.stream().filter(p -> p.ValoreEUR != null && (!soloFiat || "FIAT".equalsIgnoreCase(p.Tipo))).map(p -> p.ValoreEUR).reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        private void Dollari() {
            if (aMano || lettura == null || lettura.cambio == null || lettura.cambio.signum() <= 0) return;
            scrivo = true;
            dollari.setText(FormatoNumeri.PerCampo(Valore(Incluse(), false).divide(lettura.cambio, 2, RoundingMode.HALF_UP)));
            scrivo = false;
        }

        FallimentiPiattaforme.Procedura Procedura() {
            FallimentiPiattaforme.Procedura p = new FallimentiPiattaforme.Procedura();
            p.Id = p.NomeBreve = Principale_Fallimenti.NormalizzaNomeBreve(nome.getText());
            p.Exchange = lettura.piattaforma;
            p.DataDomanda = lettura.data;
            p.CreditoUSD = Principale_FallimentiVista.Importo(dollari.getText());
            BigDecimal a = Principale_FallimentiVista.LeggiPercentuale(atteso.getText());
            if (a != null && a.signum() > 0) p.RecuperoAtteso = a;
            p.FiatEUR = Valore(Incluse(), true);
            return p;
        }

        /** Il motore con il blocco in prova: quanto costo passa al credito. */
        void Costo() {
            List<Posizione> l = Incluse();
            if (l.isEmpty() || l.stream().anyMatch(p -> p.ValoreEUR == null) || Principale_PulizieVista.Durata() > Principale_PulizieVista.DA_SOLA) return;
            try {
                List<String[]> righe = Principale_Fallimenti.RigheBlocco(Procedura(), l);
                costo = Calcoli_PlusvalenzeNew.ProvaAggiunta(righe, x -> righe.stream().filter(v -> FallimentiPiattaforme.Inizia(v[18], FallimentiPiattaforme.BLOCCO))
                        .map(v -> Principale_FallimentiVista.Numero(v[16])).reduce(BigDecimal.ZERO, BigDecimal::add));
            } catch (RuntimeException e) {
                LoggerGC.ScriviErrore(e);
            }
            Mostra();
        }

        /** Perché non si può ancora creare, vuoto se si può. */
        String Manca() {
            if (Quale() == null) return "Scegli la piattaforma.";
            if (data.getText().isBlank()) return "Scrivi la data della domanda di fallimento.";
            if (FunzioniDate.GiornoDigitato(data.getText()).isEmpty()) return "La data si scrive come gg/mm/aaaa.";
            if (lettura == null) return "";
            if (lettura.posizioni.isEmpty()) return "Quel giorno su " + lettura.piattaforma + " non c'era niente.";
            List<Posizione> l = Incluse();
            if (l.isEmpty()) return "Metti la spunta su quello che fa parte del credito.";
            for (Posizione p : l) if (p.ValoreEUR == null) return "Scrivi quanto valeva " + p.Moneta + ", non ho trovato il prezzo.";
            String id = Principale_Fallimenti.NormalizzaNomeBreve(nome.getText());
            if (id.isEmpty()) return "Scrivi un nome corto.";
            if (!Principale_Fallimenti.MovimentiProcedura(id).isEmpty()) return "C'è già una procedura " + id + ". Scegli un altro nome corto.";
            if (!dollari.getText().isBlank() && Principale_FallimentiVista.Importo(dollari.getText()) == null) return "Non capisco il credito in dollari. Si scrive per esempio 33058,85.";
            BigDecimal a = Principale_FallimentiVista.LeggiPercentuale(atteso.getText());
            return a == null || a.signum() <= 0 ? "Il recupero atteso è una percentuale, per esempio 60." : "";
        }

        private void Mostra() {
            String no = Manca();
            avviso.setText(no);
            crea.setEnabled(lettura != null && no.isEmpty());
            sotto.setVisible(lettura != null && !lettura.posizioni.isEmpty());
            if (lettura != null) stato.setText("C'era questo il " + FunzioniDate.DataItaliana(lettura.data) + ", contando i movimenti dei giorni prima.");
            else if (leggi.isRunning() || lavoro == null || lavoro.isDone()) stato.setText("Per Celsius, FTX e Voyager la data è già scritta.");
            List<Posizione> l = Incluse();
            List<JComponent> k = new ArrayList<>(), g = new ArrayList<>();
            if (l.isEmpty()) k.add(OpzioniUI.Spento("Quello che c'era quel giorno diventa un credito verso la procedura."));
            else {
                List<String[]> v = new ArrayList<>(List.of(new String[] {"Valore del credito", SezioniUI.ConSimbolo(Valore(l, false))}, new String[] {"Costo che si porta dietro", costo == null ? "..." : SezioniUI.ConSimbolo(costo)}));
                k.add(GUI_FallimentiPiattaforme_Pannello.ContoDi(v, "Plusvalenza", BigDecimal.ZERO));
                k.add(EffettoSpostamento.Fatto("Le monete diventano un credito", "Dal " + FunzioniDate.DataItaliana(lettura.data) + ", con lo stesso costo. Si realizza qualcosa solo con i rimborsi."));
                if (l.stream().anyMatch(p -> "FIAT".equalsIgnoreCase(p.Tipo))) k.add(EffettoSpostamento.Fatto("Anche gli euro diventano un credito", "Resta un credito in valuta, senza plusvalenze."));
                boolean fuori = false;
                for (Posizione p : lettura.posizioni) fuori |= Principale_FallimentiVista.Custodia(p.SottoWallet);
                if (fuori) g.add(EffettoSpostamento.Fatto("Una parte sembra in custodia", "Le monete in custodia tornano nella stessa quantità, quindi le ho lasciate fuori.\nSe invece fanno parte del credito, metti la spunta."));
                if (lettura.dopo > 0) g.add(EffettoSpostamento.Fatto(lettura.dopo == 1 ? "C'è un movimento dopo la domanda" : "Ci sono " + Principale_PulizieVista.Numero(lettura.dopo) + " movimenti dopo la domanda",
                        "Se tolgono monete che ora sono nel credito, la giacenza della piattaforma va sotto zero."));
                if (dollari.getText().isBlank()) g.add(EffettoSpostamento.Fatto("Manca il credito in dollari", "Senza, nel W/RW il credito vale quanto valeva alla domanda."));
                for (Fatto f : Principale_FallimentiVista.Presentati(presentati, Integer.parseInt(lettura.data.substring(0, 4)))) g.add(EffettoSpostamento.Fatto(f.titolo(), f.testo()));
            }
            for (JComponent c : k) ImportUI.Pronto(c);
            for (JComponent c : g) ImportUI.Pronto(c);
            SchedaUI.Metti(dentroSuccede, 10, k);
            SchedaUI.Metti(dentroGuarda, 9, g);
            schedaGuarda.setVisible(!g.isEmpty());
            cambiato.run();
        }

        /** @return l'id, {@code null} se non si è potuta creare: il motivo è scritto nella finestra */
        String Crea() {
            if (!tabella.Ferma()) {
                avviso.setText(tabella.InDubbio() ? "" : "Non capisco il valore scritto nella tabella. Si scrive per esempio 1250,50.");
                return null;
            }
            if (lettura == null || !Manca().isEmpty()) {
                Mostra();
                return null;
            }
            if (NumeroDubbio.Chiarisci(dollari, true, this) == NumeroDubbio.Esito.ANNULLATO) return null;
            FallimentiPiattaforme.Procedura p = Procedura();
            String no = Principale_Fallimenti.CreaProcedura(p, Incluse());
            if (no == null) return p.Id;
            avviso.setText(no);
            return null;
        }
    }
}
