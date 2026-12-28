package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.Principale_ResocontoImport.Cosa;
import com.giacenzecrypto.giacenze_crypto.Principale_ResocontoImport.Dati;
import com.giacenzecrypto.giacenze_crypto.Principale_ResocontoImport.Numero;
import com.giacenzecrypto.giacenze_crypto.Principale_ResocontoImport.Riga;
import com.giacenzecrypto.giacenze_crypto.Principale_ResocontoImport.Uscita;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.Window;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

/**
 * Il resoconto di fine importazione, uno solo per i file e per le API (26/12/2026). I testi e i conteggi sono in {@link Principale_ResocontoImport}.
 *
 * <p>Le domande che prima comparivano una dopo l'altra alla chiusura (scambi delle pool, derivati in anni dichiarati, rientri del margine) sono righe di <i>Da fare</i>
 * con il loro pulsante. <b>Chiudere senza rispondere vale la risposta che non cambia niente</b>: gli scambi delle pool si ripropongono, i derivati restano da
 * classificare, il margine si abbina dal menu.</p>
 */
final class GUI_ResocontoImport extends JDialog {
    private static final long serialVersionUID = 1L;

    /** Righe di un elenco aperto: oltre, il resto è nel log. */
    static final int RIGHE_MASSIME = 300;
    /** Oltre questa misura l'invio passa dal canale compresso dei log: il server tronca il corpo diretto. */
    private static final int SOGLIA_COMPRESSIONE_BYTE = 150 * 1024;

    private Uscita uscita = Uscita.CHIUDI;

    /** Mostra il resoconto e aspetta che venga chiuso. Si può chiamare da qualunque thread. */
    static Uscita Mostra(Component da, Dati dati) {
        if (!SwingUtilities.isEventDispatchThread()) {
            Uscita[] u = {Uscita.CHIUDI};
            try {
                SwingUtilities.invokeAndWait(() -> u[0] = Mostra(da, dati));
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            } catch (java.lang.reflect.InvocationTargetException ex) {
                LoggerGC.ScriviErrore(ex);
            }
            return u[0];
        }
        GUI_ResocontoImport g = new GUI_ResocontoImport(da instanceof Window w ? w : da == null ? null : SwingUtilities.getWindowAncestor(da), dati);
        g.setVisible(true);
        return g.uscita;
    }

    GUI_ResocontoImport(Window owner, Dati dati) {
        super(owner, "Resoconto", ModalityType.APPLICATION_MODAL);
        Pannello p = new Pannello(dati, u -> {
            uscita = u;
            dispose();
        });
        ImportUI.Prepara(this, p, p.piccolo ? 760 : ImportUI.LARGA, p.piccolo ? 0 : ImportUI.ALTA, owner, () -> p.Esci(Uscita.CHIUDI));
        getRootPane().setDefaultButton(p.chiudi);
        SwingUtilities.invokeLater(p.chiudi::requestFocusInWindow);
    }

    /** Il contenuto senza la finestra: i test lo costruiscono senza schermo. */
    static final class Pannello extends JPanel {
        private static final long serialVersionUID = 1L;
        final Dati dati;
        /** Senza niente da fare né da mostrare basta una frase. */
        final boolean piccolo;
        final JButton chiudi, salva, vedi;
        private final Consumer<Uscita> fine;
        private final JPanel liste = SchedaUI.Bordo(0, 0);
        private final Set<Cosa> aperte = EnumSet.noneOf(Cosa.class);
        private boolean inviate = false;

        Pannello(Dati dati, Consumer<Uscita> fine) {
            super(new BorderLayout());
            this.dati = dati;
            this.fine = fine;
            piccolo = dati.nuovi.isEmpty() && Principale_ResocontoImport.DaFare(dati).isEmpty() && Principale_ResocontoImport.Fatto(dati).isEmpty();
            boolean daSalvare = Principale.TabellaCryptodaAggiornare || Principale.TransazioniCrypto_DaSalvare;

            JPanel alto = ImportUI.Pila(12, Titolo());
            List<Numero> numeri = Principale_ResocontoImport.Numeri(dati);
            if (!numeri.isEmpty()) alto.add(Riquadri(numeri));
            String spiega = Principale_ResocontoImport.Spiegazione(dati);

            JComponent centro;
            if (piccolo) {
                centro = SchedaUI.Riquadro(GUI_Dashboard.TestoACapo(spiega.isEmpty() ? "Non c'è altro da fare." : spiega), 14);
            } else {
                if (!spiega.isEmpty()) alto.add(SchedaUI.Avviso(dati.errore || dati.interrotto ? SezioniUI.Colore.ROSSO : SezioniUI.Colore.BLU, Principale_ResocontoImport.Stato(dati).testo(), spiega));
                JPanel c = SchedaUI.Bordo(14, 0);
                c.add(ImportUI.Scorri(liste), BorderLayout.CENTER);
                List<JComponent> schede = Schede();
                if (!schede.isEmpty()) {
                    JScrollPane destra = ImportUI.Scorri(ImportUI.Pila(10, schede.toArray(JComponent[]::new)));
                    destra.setPreferredSize(new Dimension(380, 100));
                    c.add(destra, BorderLayout.EAST);
                }
                centro = c;
            }

            vedi = ImportUI.Pulsante("Vedi i movimenti nuovi", "Imbuto", false, 38, () -> Esci(Uscita.VEDI_NUOVI));
            vedi.setVisible(!dati.nuovi.isEmpty() && dati.Documenti().size() == 1);
            JButton altro = ImportUI.Pulsante("Carica un altro file", "Upload", false, 38, () -> Esci(Uscita.ALTRO_FILE));
            altro.setVisible(piccolo && dati.numeri == null && !dati.sostituisce);
            chiudi = ImportUI.Pulsante("Chiudi", daSalvare ? "Annulla" : "Conferma", !daSalvare, 38, () -> Esci(Uscita.CHIUDI));
            salva = ImportUI.Pulsante("Salva", "Salva", true, 38, () -> Esci(Uscita.SALVA));
            salva.setVisible(daSalvare);
            JTextArea nota = daSalvare ? OpzioniUI.Spento("Le modifiche non sono ancora salvate.\nChiudendo restano nella tabella, e le salvi quando vuoi.") : null;

            add(ImportUI.Finestra(alto, centro, ImportUI.Piede(nota, vedi, altro, chiudi, salva)), BorderLayout.CENTER);
            ImportUI.Pronto(this);
            Liste();
        }

        /** Le domande a cui non si è risposto prendono la risposta che non cambia niente. */
        void Esci(Uscita u) {
            Principale_Derivati.ScartaInAttesa();
            if (!PoolInterne.InAttesa().isEmpty()) PoolInterne.ScartaInAttesa();
            fine.accept(u);
        }

        private JPanel Titolo() {
            Principale_RT_Vista.StatoAnno s = Principale_ResocontoImport.Stato(dati);
            JLabel t = SchedaUI.Testuale(SchedaUI.Grande(Principale_ResocontoImport.Titolo(dati), 8f));
            JLabel sotto = SchedaUI.Testuale(MascheraUI.EtichettaPiccola(Principale_ResocontoImport.Sottotitolo(dati)));
            return ImportUI.Pila(5, ImportUI.Fila(0, SezioniUI.Pillola(s.testo(), s.colore())), t, sotto);
        }

        private static JPanel Riquadri(List<Numero> numeri) {
            JPanel g = new JPanel(new GridLayout(1, 0, 10, 0));
            g.setOpaque(false);
            for (Numero n : numeri) {
                JLabel v = SchedaUI.Grande(Principale_CaricaFile.Numero(n.quanti()), 5f);
                v.setForeground(n.colore().Da());
                JPanel in = SchedaUI.Bordo(0, 0);
                in.add(MascheraUI.EtichettaPiccola(n.nome()), BorderLayout.NORTH);
                in.add(v, BorderLayout.CENTER);
                in.add(MascheraUI.EtichettaPiccola(n.sotto()), BorderLayout.SOUTH);
                JPanel s = SchedaUI.Riquadro(in, 6);
                s.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 4, 0, 0, n.colore().Da()),
                        BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 1, 1, MascheraUI.ColoreBordo()), BorderFactory.createEmptyBorder(6, 12, 6, 12))));
                g.add(s);
            }
            return g;
        }

        /** Le due liste, rifatte dopo ogni risposta. */
        void Liste() {
            List<JComponent> l = new ArrayList<>();
            Gruppo(l, "Da fare", Principale_ResocontoImport.DaFare(dati));
            Gruppo(l, "Fatto dal programma", Principale_ResocontoImport.Fatto(dati));
            if (l.isEmpty()) l.add(SchedaUI.Riquadro(GUI_Dashboard.TestoACapo("Non c'è altro da fare."), 12));
            Runnable fuoco = ImportUI.RicordaFuoco(liste, () -> chiudi);
            liste.removeAll();
            liste.add(ImportUI.Pronto(ImportUI.Pila(8, l.toArray(JComponent[]::new))), BorderLayout.NORTH);
            liste.revalidate();
            liste.repaint();
            fuoco.run();
        }

        private void Gruppo(List<JComponent> dove, String titolo, List<Riga> righe) {
            if (righe.isEmpty()) return;
            List<JComponent> l = new ArrayList<>();
            for (int i = 0; i < righe.size(); i++) l.add(ImportUI.Riga(Dentro(righe.get(i)), false, i == righe.size() - 1, 8, null, null));
            dove.add(ImportUI.TitoloGruppo(titolo, null));
            dove.add(ImportUI.Elenco(l));
        }

        private JComponent Dentro(Riga r) {
            JPanel p = SchedaUI.Bordo(12, 0), testi = SchedaUI.Bordo(0, 1);
            JPanel quanti = ImportUI.AlCentro(SezioniUI.Pillola(Principale_CaricaFile.Numero(r.quanti()), r.colore()));
            quanti.setPreferredSize(new Dimension(Math.max(46, quanti.getPreferredSize().width + 8), 20));
            p.add(quanti, BorderLayout.WEST);
            testi.add(SchedaUI.Testuale(SchedaUI.Grande(r.titolo(), 0f)), BorderLayout.NORTH);
            testi.add(OpzioniUI.Spento(r.testo()), BorderLayout.CENTER);
            p.add(testi, BorderLayout.CENTER);
            boolean aperta = aperte.contains(r.cosa());
            if (r.azione() != null) p.add(ImportUI.AlCentro(ImportUI.Pulsante(aperta ? "Nascondi" : r.azione(), aperta ? "FrecciaSu" : r.icona(), false, 32, () -> Premi(r))), BorderLayout.EAST);
            if (!aperta) return p;
            JPanel tutto = SchedaUI.Bordo(0, 8);
            tutto.add(p, BorderLayout.CENTER);
            tutto.add(Aperto(r), BorderLayout.SOUTH);
            return tutto;
        }

        private JComponent Aperto(Riga r) {
            List<String> righe = r.elenco().subList(0, Math.min(RIGHE_MASSIME, r.elenco().size()));
            JTextArea t = new JTextArea(String.join("\n", righe) + (righe.size() < r.elenco().size() ? "\n(e altre " + (r.elenco().size() - righe.size()) + ", l'elenco completo è nel log)" : ""));
            t.setEditable(false);
            t.setCaretPosition(0);
            t.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
            JScrollPane s = new JScrollPane(t);
            s.setPreferredSize(new Dimension(100, Math.min(170, 24 * Math.max(2, righe.size()) + 26)));
            if (inviate || r.cosa() != Cosa.SCONOSCIUTI && r.cosa() != Cosa.NON_ABBINATI) return s;
            JPanel p = SchedaUI.Bordo(0, 8);
            p.add(s, BorderLayout.CENTER);
            p.add(ImportUI.Fila(0, ImportUI.Pulsante("Invia all'autore", "Invia", false, 32, () -> Invia(String.join("\n", r.elenco())))), BorderLayout.SOUTH);
            return p;
        }

        private void Premi(Riga r) {
            Window w = SwingUtilities.getWindowAncestor(this);
            switch (r.cosa()) {
                case CLASSIFICARE -> {
                    Esci(Uscita.CLASSIFICA);
                    return;
                }
                case SENZA_PREZZO -> {
                    Esci(Uscita.SENZA_PREZZO);
                    return;
                }
                case POOL -> GUI_ScambiPool.ChiediDopoImportazione(w);
                case DERIVATI_DICHIARATI -> DerivatiInAnniDichiarati(w);
                case MARGINE -> {
                    boolean fatto = false;
                    for (String id : dati.margine) if (GUI_RientroMargine.Mostra(w, id)) fatto = true;
                    if (fatto) {
                        Principale.TabellaCryptodaAggiornare = true;
                        dati.margine = List.of();
                    }
                }
                case DERIVATI -> AvvisoDerivati(w);
                default -> {
                    if (!aperte.remove(r.cosa())) aperte.add(r.cosa());
                }
            }
            Liste();
        }

        private List<JComponent> Schede() {
            List<JComponent> l = new ArrayList<>();
            if (!dati.nuovi.isEmpty()) {
                String[] p = dati.Periodo();
                l.add(MascheraUI.Scheda("Che cosa è entrato", MascheraUI.Colonna(8, ImportUI.Conteggi("Tipo", "Nuovi", Principale_CaricaFile.PerTipo(dati.nuovi)),
                        MascheraUI.EtichettaPiccola(FunzioniDate.DataItaliana(p[0].equals(p[1]) ? "Il " + p[0] : "Dal " + p[0] + " al " + p[1]))), null));
            }
            int wallet = 0;
            Map<String, List<Principale_ResocontoImport.Quantita>> quantita = Principale_ResocontoImport.Quantita(dati);
            for (Map.Entry<String, List<Principale_ResocontoImport.Quantita>> e : quantita.entrySet()) {
                if (wallet++ == 3) break;
                List<String[]> righe = new ArrayList<>();
                righe.add(new String[] {"Moneta", "Prima", "Adesso"});
                for (Principale_ResocontoImport.Quantita q : e.getValue()) righe.add(new String[] {q.moneta(), Numero(q.prima()), Numero(q.adesso())});
                String nome = e.getKey().length() > 26 ? e.getKey().substring(0, 8) + "..." + e.getKey().substring(e.getKey().length() - 10) : e.getKey();
                boolean sotto = e.getValue().stream().anyMatch(q -> q.adesso().signum() < 0);
                l.add(MascheraUI.Scheda("Quanto hai adesso su " + nome, MascheraUI.Colonna(8, OpzioniUI.Tabellina(righe, -1),
                        GUI_Dashboard.TestoACapo((sotto ? "Una quantità è sotto zero: manca qualche movimento.\n" : "") + "Confrontalo con quello che vedi su " + nome + ": se non torna, manca qualche movimento.")), null));
            }
            return l;
        }

        private static String Numero(BigDecimal b) {
            return Principale_RW_Vista.Quantita(b);
        }

        // -------------------------------------------------------------------------------------------- domande e avvisi

        private void AvvisoDerivati(Window w) {
            AppDialog.builder(w).windowTitle("Avviso fiscale").bodyTitle("Movimenti su strumenti derivati").showTitleInBody(true).theme().type(AppDialog.DialogType.INFO)
                    .message("Alcuni dei movimenti importati riguardano strumenti derivati: il programma li classifica come tali e ne calcola il risultato a parte dalle plusvalenze delle cripto-attività.")
                    .details(dati.avvisoDerivati).action(AppDialog.DialogAction.builder("ok", "Ho capito").role(AppDialog.ActionRole.PRIMARY).build()).showDialog();
        }

        /** Movimenti con la data in un anno che ha una dichiarazione presentata: classificarli adesso, per esempio perché non è ancora stata inviata, o lasciarli per il menu. */
        private static void DerivatiInAnniDichiarati(Window w) {
            List<String[]> inAttesa = Principale_Derivati.InAttesa();
            if (inAttesa.isEmpty()) return;
            String anni = String.join(", ", Principale_Derivati.AnniInAttesa());
            int n = inAttesa.size();
            //Con P2 quelli sul conto derivati contano gia' come derivati anche da classificare (ContoDerivati.CalcolatoComeDerivato)
            long sulConto = !ContoDerivati.Attivo() ? 0
                    : inAttesa.stream().filter(v -> ContoDerivati.CalcolatoComeDerivato(v, Principale.MappaCryptoWallet)).count();
            String notaConto = sulConto == 0 ? ""
                    : "\n\n" + (sulConto == n ? (n == 1 ? "Questo movimento sta" : "Questi movimenti stanno")
                    : sulConto + " di questi movimenti stanno") + " sul conto derivati e contano già come derivati anche da classificare: "
                    + "il loro risultato va nella colonna Derivati e la classificazione non lo cambia.";
            AppDialog.DialogResult r = AppDialog.builder(w)
                    .windowTitle("Derivati in anni già dichiarati")
                    .bodyTitle("Movimenti su derivati in anni con una dichiarazione presentata")
                    .showTitleInBody(true)
                    .theme()
                    .type(AppDialog.DialogType.WARNING)
                    .message((n == 1 ? "1 movimento su derivati appena importato ha" : n + " movimenti su derivati appena importati hanno")
                            + " la data in anni con una dichiarazione presentata (" + anni + "). "
                            + (n == 1 ? "È rimasto" : "Sono rimasti") + " da classificare, per non cambiare i valori di quegli anni.")
                    .details("Da classificare sono trattati come cripto-attività: concorrono a plusvalenze e giacenze cripto, e il loro "
                            + "risultato non va nella colonna Derivati.\n\n"
                            + "Classificandoli adesso nascono come gli altri movimenti su derivati importati: il loro risultato esce dalle "
                            + "plusvalenze delle cripto-attività e cambiano le plusvalenze e le giacenze di quegli anni e dei successivi. "
                            + "Il confronto con la dichiarazione presentata segnalerà la differenza. Ha senso, per esempio, se la "
                            + "dichiarazione di quegli anni è segnata come presentata ma non è ancora stata inviata.\n\n"
                            + "Lasciandoli da classificare si possono classificare anche dopo, con la voce Classifica come derivato del "
                            + "menu dei movimenti." + notaConto)
                    .action(AppDialog.DialogAction.builder("classifica", "Classificali adesso")
                            .role(AppDialog.ActionRole.SECONDARY).build())
                    //Il pulsante principale e la chiusura con la X lasciano tutto com'e': un anno dichiarato non cambia senza una scelta
                    .action(AppDialog.DialogAction.builder("lascia", "Lasciali da classificare")
                            .role(AppDialog.ActionRole.PRIMARY).build())
                    .showDialog();
            if (r != null && r.isAction("classifica")) {
                if (Principale_Derivati.ClassificaInAttesa() > 0) Principale.TabellaCryptodaAggiornare = true;
            } else {
                Principale_Derivati.ScartaInAttesa();
            }
        }

        /** Le righe che il programma non ha saputo leggere, all'autore: su richiesta e dopo aver detto che cosa parte. */
        private void Invia(String corpo) {
            Window w = SwingUtilities.getWindowAncestor(this);
            String tipo = dati.tipoImport.isBlank() ? "(sconosciuto)" : dati.tipoImport;

            AppDialog.DialogResult r = AppDialog.builder(w)
                    .windowTitle("Invia segnalazione errori")
                    .bodyTitle("Inviare la segnalazione?")
                    .showTitleInBody(false)
                    .theme()
                    .type(AppDialog.DialogType.INFO)
                    .message("Verranno inviati all'autore: le righe dei movimenti sconosciuti mostrate qui sopra, "
                            + "il tipo di importazione (<b>" + Importazioni_Gestione.SenzaHtml(tipo) + "</b>), il nome del file, il numero di righe "
                            + "importate e scartate e la versione del programma, del sistema operativo e di Java. "
                            + "Nessun altro dato.")
                    .details("Il servizio conserva la segnalazione al massimo 30 giorni, solo per la diagnosi.")
                    .action(AppDialog.DialogAction.builder("cancel", "Annulla")
                            .role(AppDialog.ActionRole.SECONDARY).build())
                    .action(AppDialog.DialogAction.builder("send", "Invia")
                            .role(AppDialog.ActionRole.PRIMARY).build())
                    .showDialog();
            if (r == null || !r.isAction("send")) {
                return;
            }

            SegnalazioniClient.DescrittoreImport d = new SegnalazioniClient.DescrittoreImport(
                    dati.tipoImport, dati.nomeFile, dati.scritti + dati.scartati + dati.sconosciuti, dati.scritti, dati.scartati, dati.sconosciuti);

            Download dow = new Download();
            dow.NascondiInterrompi();
            dow.MostraProgressAttesa("Invio segnalazione", "Invio in corso...");
            dow.SetLabel("Invio in corso, attendere...");
            dow.setLocationRelativeTo(w);

            final boolean corpoGrande = corpo.getBytes(StandardCharsets.UTF_8).length > SOGLIA_COMPRESSIONE_BYTE;

            final SegnalazioniClient.Esito[] esito = new SegnalazioniClient.Esito[1];
            dow.EseguiBloccante(() -> {
                try {
                    esito[0] = corpoGrande
                            ? SegnalazioniClient.inviaLog(SegnalazioneBundle.gzip(corpo), "errore-import-grande", d)
                            : SegnalazioniClient.inviaErroreImport(corpo, d);
                } catch (RuntimeException ex) {
                    LoggerGC.ScriviErrore(ex);
                    esito[0] = new SegnalazioniClient.Esito(false, 0, "Errore imprevisto: " + ex.getMessage());
                }
            });

            SegnalazioniClient.Esito e = esito[0];
            if (e != null && e.ok()) {
                Messaggi.SuccessMessage("Inviata", e.messaggio(), w);
                inviate = true;
                Liste();
            } else {
                java.awt.datatransfer.Clipboard clipboard = java.awt.Toolkit.getDefaultToolkit().getSystemClipboard();
                clipboard.setContents(new java.awt.datatransfer.StringSelection(corpo), null);
                Messaggi.WarningMessage("Invio non riuscito",
                        (e != null ? e.messaggio() : "Nessuna risposta dal servizio.")
                        + " Gli errori sono stati copiati negli appunti: puoi incollarli in una mail all'autore.",
                        w);
            }
        }
    }
}
