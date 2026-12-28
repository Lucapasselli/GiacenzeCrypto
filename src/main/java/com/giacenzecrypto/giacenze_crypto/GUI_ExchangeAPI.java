package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.Principale_ExchangeApi.Collegato;
import com.giacenzecrypto.giacenze_crypto.Principale_ExchangeApi.Exchange;
import com.giacenzecrypto.giacenze_crypto.Principale_ResocontoImport.Dati;
import com.giacenzecrypto.giacenze_crypto.Principale_ResocontoImport.Uscita;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

/**
 * La finestra <i>Exchange API</i>: un exchange per volta, con il suo scaricamento, la sua chiave e le sue particolarità (26/12/2026, prima tre schede con una tabella).
 * Dati e testi in {@link Principale_ExchangeApi}, la prova delle chiavi in {@link VerificaChiaviApi}.
 *
 * <p>Una chiave si salva solo se l'exchange la accetta, o se l'utente lo chiede quando l'exchange non risponde. Con permessi in più si salva lo stesso, e la scheda lo dice.
 * Le credenziali stanno coperte finché non si preme <i>Mostra</i>, e non vanno mai nel log.</p>
 */
final class GUI_ExchangeAPI extends JDialog {
    private static final long serialVersionUID = 1L;

    /** Quello che la finestra chiede al resto del programma, sostituibile nei test. */
    interface Azioni {
        void Scarica(List<Collegato> quali);

        void CaricaFile(String exchange);

        void Chiudi();

        VerificaChiaviApi.Esito Prova(String exchange, String chiave, String segreto, String passphrase);

        /** @return {@code true} per togliere la chiave */
        boolean ConfermaTogli(String exchange);

        /** @return {@code true} per registrare gli interessi calcolati anche negli anni fino al 2025 */
        boolean ConfermaAnniPassati();
    }

    final Pannello pannello;

    GUI_ExchangeAPI(Window owner) {
        super(owner, "Exchange API", ModalityType.APPLICATION_MODAL);
        pannello = new Pannello(new Azioni() {
            @Override
            public void Scarica(List<Collegato> quali) {
                ScaricaDavvero(quali);
            }

            @Override
            public void CaricaFile(String exchange) {
                dispose();
                GUI_CaricaFile f = new GUI_CaricaFile(owner);
                f.ProponiFornitore(exchange);
                f.setVisible(true);
            }

            @Override
            public void Chiudi() {
                dispose();
            }

            @Override
            public VerificaChiaviApi.Esito Prova(String exchange, String chiave, String segreto, String passphrase) {
                return VerificaChiaviApi.Prova(exchange, chiave, segreto, passphrase);
            }

            @Override
            public boolean ConfermaTogli(String exchange) {
                return GUI_ExchangeAPI.this.ConfermaTogli(exchange);
            }

            @Override
            public boolean ConfermaAnniPassati() {
                return Messaggi.Personalizzati_SINO_InteressiEarnAnniPassati(GUI_ExchangeAPI.this);
            }
        }, r -> {
            Thread t = new Thread(r, "ExchangeApi-prova");
            t.setDaemon(true);
            t.start();
        }, SwingUtilities::invokeLater);
        ImportUI.Prepara(this, pannello, ImportUI.LARGA, ImportUI.ALTA, owner, this::dispose);
        SwingUtilities.invokeLater(pannello.chiudi::requestFocusInWindow);
    }

    /** Apre la finestra con questo exchange già scelto, collegato o da collegare. */
    void ProponiExchange(String exchange) {
        pannello.Proponi(exchange);
    }

    private boolean ConfermaTogli(String exchange) {
        AppDialog.DialogResult r = AppDialog.builder(this).windowTitle("Togli la chiave").bodyTitle("Togliere la chiave di " + exchange + "?").showTitleInBody(true).theme().type(AppDialog.DialogType.WARNING)
                .message("I movimenti già scaricati restano. Per scaricarne altri la chiave va rimessa.")
                .details("La chiave resta attiva sul sito di " + exchange + ": se non ti serve più, eliminala anche lì.")
                .action(AppDialog.DialogAction.builder("cancel", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder("togli", "Togli la chiave").role(AppDialog.ActionRole.DANGER).build()).showDialog();
        return r != null && r.isAction("togli");
    }

    // ------------------------------------------------------------------------------------------------ scaricamento

    /** Un exchange dopo l'altro, con un resoconto solo. Chi non arriva in fondo ha già detto perché, e non ferma gli altri. */
    private void ScaricaDavvero(List<Collegato> quali) {
        Dati dati = new Dati(Principale_ResocontoImport.Fotografa(), true);
        List<String> letti = new ArrayList<>();
        boolean okx = false;
        for (Collegato c : quali) {
            Importazioni.Esito e = CcxtInterop.fetchMovimentiConBar(c.nome(), c.chiave(), c.segreto(), Principale_ExchangeApi.Partenza(c), "", c.passphrase(), this);
            if (e != null) {
                dati.Aggiungi(e);
                letti.add(c.nome());
            }
            if (Principale.InterrompiCiclo) break;
            okx |= c.nome().trim().equalsIgnoreCase("OKX");
        }
        Uscita uscita = Uscita.CHIUDI;
        if (!letti.isEmpty()) {
            dati.origine = String.join(", ", letti) + ", scaricamento dalle API";
            dati.nomeFile = "";
            dati.file = 1;
            uscita = GUI_ResocontoImport.Mostra(this, dati.Chiudi());
        }
        Principale_RecuperoScarti.Controlla(this, true);
        if (okx) AggiornaWalletCartaOKX();
        if (uscita == Uscita.CHIUDI) {
            pannello.Rileggi();
            return;
        }
        dispose();
        Principale.DopoImportazione(uscita, dati);
    }

    /**
     * Dopo uno scaricamento OKX aggiorna anche il wallet della carta su X Layer ({@link Trans_XLayer#AggiornaWalletCarta}),
     * se è stato individuato: così pagamenti, interessi e cashback arrivano insieme ai bill dell'exchange. Dopo il
     * recupero degli scarti, perche' il wallet puo' essere stato appena trovato proprio da un bill 325 recuperato.
     * Un messaggio solo se ha aggiunto movimenti o ha qualcosa da segnalare.
     */
    private void AggiornaWalletCartaOKX() {
        String w = DatabaseH2.Pers_Opzioni_Leggi(OKX_WalletCarta.OPZIONE_WALLET);
        if (w == null || w.isBlank() || DatabaseH2.Pers_Wallets_LeggiTabella().get(w.trim() + "_" + Trans_XLayer.RETE) == null) return;
        final Trans_XLayer.EsitoCarta[] esito = {null};
        Download progress = new Download();
        progress.setIndeterminate(true);
        progress.SetLabel("Aggiornamento del wallet della carta OKX su X Layer...");
        progress.setLocationRelativeTo(this);
        javax.swing.SwingWorker<Void, Void> worker = new javax.swing.SwingWorker<>() {
            /** Scansione, prezzi e scrittura dei movimenti del wallet della carta */
            @Override
            protected Void doInBackground() {
                try {
                    esito[0] = Trans_XLayer.AggiornaWalletCarta(() -> progress.FineThread, progress::SetMessaggioAvanzamento);
                } catch (Exception | Error ex) { //anche un Error (memoria, classe mancante): senza, il SwingWorker lo terrebbe per se'
                    ex.printStackTrace();
                    LoggerGC.ScriviErrore(ex);
                }
                return null;
            }

            /** Chiude la finestra di avanzamento */
            @Override
            protected void done() {
                progress.ChiudiFineLavoro();
            }
        };
        worker.execute();
        progress.setVisible(true);
        Trans_XLayer.EsitoCarta e = esito[0];
        if (e == null || (e.aggiunti() == 0 && e.avvisi().isEmpty() && e.completo())) return;
        StringBuilder testo = new StringBuilder();
        if (!e.completo()) testo.append("Aggiornamento non completato, nessun movimento importato: si riprova al prossimo scaricamento.");
        else testo.append("Movimenti aggiunti: ").append(e.aggiunti()).append(e.aggiunti() > 0 ? ".<br><br>Ricordati di salvare." : ".");
        for (String a : e.avvisi()) testo.append("<br>").append(a);
        Messaggi.InfoMessage("Wallet della carta OKX", testo.toString(), this);
    }

    // ================================================================================================ il contenuto

    static final class Pannello extends JPanel {
        private static final long serialVersionUID = 1L;
        private final Azioni azioni;
        private final Executor lavoro, video;
        private List<Collegato> collegati = List.of();
        String scelto;
        /** Si stanno scrivendo le credenziali: di un exchange nuovo, o al posto di quelle che ha. */
        boolean scrive = false;
        private boolean mostraChiave = false, inProva = false;
        private String[] problema;
        private boolean salvaLoStesso = false;

        private final JPanel elenco = SchedaUI.Bordo(0, 0), scheda = SchedaUI.Bordo(0, 0);
        private final JButton tutti;
        final JButton chiudi, avanti;
        final JPasswordField chiave = new JPasswordField(), segreto = new JPasswordField(), passphrase = new JPasswordField();

        Pannello(Azioni azioni, Executor lavoro, Executor video) {
            super(new BorderLayout());
            this.azioni = azioni;
            this.lavoro = lavoro;
            this.video = video;
            CampiSegreti.AggiungiOcchio(chiave, segreto, passphrase);
            tutti = ImportUI.DiTestata("Scarica da tutti", "Aggiorna", "Scarica i nuovi movimenti di ogni exchange collegato", () -> azioni.Scarica(collegati));
            JButton guida = ImportUI.DiTestata("Guida", "Libro", "Che cosa sapere sullo scaricamento dell'exchange scelto",
                    () -> DocumentiAiuto.Apri(DocumentiAiuto.PARTICOLARITA_EXCHANGE, scelto == null ? null : DocumentiAiuto.AncoraFornitore(scelto)));
            chiudi = ImportUI.Pulsante("Chiudi", "Annulla", false, 38, this::Indietro);
            avanti = ImportUI.Pulsante("Prova e collega", "Conferma", true, 38, () -> Collega(false));
            JPanel centro = SchedaUI.Bordo(14, 0);
            centro.add(ImportUI.Colonna(elenco, 300), BorderLayout.WEST);
            centro.add(ImportUI.Scorri(scheda), BorderLayout.CENTER);
            add(ImportUI.Finestra(ImportUI.Testata("Exchange API", MascheraUI.EtichettaPiccola("Scarica i movimenti direttamente dall'exchange, senza file. Usa solo chiavi in sola lettura."), tutti, guida),
                    centro, ImportUI.Piede(null, chiudi, avanti)), BorderLayout.CENTER);
            ImportUI.Pronto(this);
            for (JPasswordField f : new JPasswordField[] {chiave, segreto, passphrase}) {
                f.setFont(f.getFont().deriveFont(Math.max(f.getFont().getSize2D(), MascheraUI.CORPO_DIALOGO)));
                f.addActionListener(e -> Collega(false));
            }
            Rileggi();
        }

        /** Rilegge archivio e chiavi, tenendo l'exchange scelto. */
        void Rileggi() {
            collegati = Principale_ExchangeApi.Collegati();
            if (scelto == null) Scegli(collegati.isEmpty() ? Principale_ExchangeApi.EXCHANGE.get(0).nome() : collegati.get(0).nome());
            else Scegli(scelto);
        }

        void Proponi(String exchange) {
            if (exchange != null && (Collegato(exchange) != null || Principale_ExchangeApi.Di(exchange) != null)) Scegli(exchange);
        }

        private Collegato Collegato(String nome) {
            return collegati.stream().filter(c -> c.nome().equalsIgnoreCase(nome)).findFirst().orElse(null);
        }

        private void Scegli(String nome) {
            Collegato c = Collegato(nome);
            Exchange e = Principale_ExchangeApi.Di(nome);
            scelto = c != null ? c.nome() : e != null ? e.nome() : nome;
            scrive = c == null;
            Svuota();
            Mostra();
        }

        private void Svuota() {
            mostraChiave = false;
            problema = null;
            salvaLoStesso = false;
            for (JPasswordField f : new JPasswordField[] {chiave, segreto, passphrase}) f.setText("");
        }

        /** Dal modulo della chiave di un exchange già collegato si torna alla sua scheda, altrimenti la finestra si chiude. */
        void Indietro() {
            if (scrive && Collegato(scelto) != null) Scegli(scelto);
            else azioni.Chiudi();
        }

        void Mostra() {
            tutti.setVisible(collegati.size() > 1);
            avanti.setVisible(scrive);
            avanti.setEnabled(!inProva);
            Collegato c = Collegato(scelto);
            ImportUI.Testo(chiudi, scrive && c != null ? "Annulla" : "Chiudi");
            ImportUI.Testo(avanti, inProva ? "Prova in corso" : c == null ? "Prova e collega" : "Prova e cambia");

            List<JComponent> l = new ArrayList<>();
            if (!collegati.isEmpty()) {
                l.add(Titoletto("Collegati"));
                for (Collegato x : collegati) l.add(Voce(x.nome(), x.letto() == null ? Principale_CaricaFile.Quanti(x.movimenti(), "movimento", "movimenti") : "Letto il " + Principale_ExchangeApi.Quando(x.letto()).substring(0, 10), false));
            }
            List<Exchange> altri = Principale_ExchangeApi.EXCHANGE.stream().filter(e -> Collegato(e.nome()) == null).toList();
            if (!altri.isEmpty()) {
                l.add(Titoletto("Da collegare"));
                for (Exchange x : altri) l.add(Voce(x.nome(), null, true));
            }
            Runnable fuoco = ImportUI.RicordaFuoco(this, () -> scrive ? chiave : chiudi);
            elenco.removeAll();
            elenco.add(ImportUI.Pronto(ImportUI.Pila(0, l.toArray(JComponent[]::new))), BorderLayout.NORTH);
            elenco.revalidate();
            elenco.repaint();

            scheda.removeAll();
            scheda.add(scrive ? Modulo(c) : ImportUI.Pronto(Scheda(c)), BorderLayout.NORTH);
            scheda.revalidate();
            scheda.repaint();
            fuoco.run();
        }

        private static JLabel Titoletto(String t) {
            JLabel l = MascheraUI.EtichettaPiccola(t);
            l.setBorder(BorderFactory.createEmptyBorder(8, 12, 4, 10));
            return l;
        }

        private JComponent Voce(String nome, String sotto, boolean nuovo) {
            JPanel r = SchedaUI.Bordo(10, 0);
            r.add(new JLabel(ImportUI.Logo(nome, 26)), BorderLayout.WEST);
            r.add(ImportUI.DueRighe(nome, sotto), BorderLayout.CENTER);
            if (nuovo) r.add(new JLabel(Icone.Colorata("Nuovo", MascheraUI.ColoreSecondario())), BorderLayout.EAST);
            return ImportUI.Riga(r, nome.equalsIgnoreCase(scelto), false, nuovo ? 8 : 6, () -> {
                if (!inProva && !nome.equalsIgnoreCase(scelto)) Scegli(nome);
            }, nome);
        }

        // -------------------------------------------------------------------------------------------- la scheda di un exchange collegato

        private JPanel Scheda(Collegato c) {
            List<JComponent> l = new ArrayList<>();
            l.add(ImportUI.Intestazione(c.nome(), (c.gruppo().isBlank() ? "" : "Gruppo wallet " + c.gruppo() + ", ") + Principale_CaricaFile.Quanti(c.movimenti(), "movimento", "movimenti"),
                    ImportUI.Pulsante("Scarica i nuovi movimenti", "Aggiorna", true, 38, () -> azioni.Scarica(List.of(c)))));
            JPanel due = new JPanel(new GridLayout(1, 2, 12, 0));
            due.setOpaque(false);
            due.add(MascheraUI.Scheda("Lo scaricamento", MascheraUI.Colonna(8, Dato("Ultima lettura completa", Principale_ExchangeApi.Quando(c.letto())),
                    Dato("Il tuo ultimo movimento", c.ultimo().isEmpty() ? "Nessuno" : Principale_ExchangeApi.Istante(c.ultimo())), Dato("Il prossimo riparte da", Principale_ExchangeApi.RiparteDa(c))), null));
            due.add(Chiave(c));
            l.add(due);
            if (c.nome().equalsIgnoreCase("OKX")) {
                l.add(Interessi());
                l.add(Carta());
            }
            Exchange e = Principale_ExchangeApi.Di(c.nome());
            if (e != null && !e.nonDa().isEmpty()) {
                List<JComponent> x = new ArrayList<>(List.of(GUI_Dashboard.TestoACapo(e.nonDa())));
                if (e.serveIlFile() != null) x.add(ImportUI.Fila(0, ImportUI.Pulsante(e.serveIlFile(), "Upload", false, 32, () -> azioni.CaricaFile(c.nome()))));
                l.add(MascheraUI.Scheda("Che cosa " + c.nome() + " non dà da qui", MascheraUI.Colonna(8, x.toArray(JComponent[]::new)), null));
            }
            if (c.nome().equalsIgnoreCase("Binance")) l.add(Monete());
            return ImportUI.Pila(12, l.toArray(JComponent[]::new));
        }

        private static JComponent Dato(String nome, String valore) {
            JPanel x = SchedaUI.Bordo(0, 1);
            x.add(MascheraUI.EtichettaPiccola(nome), BorderLayout.NORTH);
            x.add(SchedaUI.Testuale(new JLabel(valore)), BorderLayout.CENTER);
            return x;
        }

        private JComponent Chiave(Collegato c) {
            VerificaChiaviApi.Provata p = c.provata();
            List<JComponent> l = new ArrayList<>();
            l.add(ImportUI.Fila(0, p == null ? SezioniUI.Pillola("Non ancora provata", SezioniUI.Colore.GRIGIO) : p.SolaLettura() ? SezioniUI.Pillola("Sola lettura", SezioniUI.Colore.VERDE)
                    : SezioniUI.Pillola(p.prelievi() ? "Può prelevare" : "Può fare operazioni", SezioniUI.Colore.ARANCIO)));
            JPanel r = SchedaUI.Bordo(8, 0);
            r.add(SchedaUI.Grande(Principale_ExchangeApi.Coperta(c.chiave()), 0f), BorderLayout.CENTER);
            r.add(SezioniUI.Leggero(mostraChiave ? "Nascondi" : "Mostra", mostraChiave ? "OcchioBarrato" : "Occhio", mostraChiave ? "Copre le credenziali" : "Mostra le credenziali salvate", () -> {
                mostraChiave = !mostraChiave;
                Mostra();
            }), BorderLayout.EAST);
            l.add(r);
            if (mostraChiave) {
                JTextArea t = new JTextArea("API key: " + c.chiave() + "\nAPI secret: " + c.segreto() + (c.passphrase().isEmpty() ? "" : "\nPassphrase: " + c.passphrase()));
                t.setEditable(false);
                t.setLineWrap(true);
                t.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
                l.add(ImportUI.Contorno(t));
            }
            if (problema != null) l.add(Problema());
            else l.add(GUI_Dashboard.TestoACapo(inProva ? "Prova in corso." : Principale_ExchangeApi.CheCosaPuo(c)));
            JPanel b = new JPanel(new GridLayout(1, 3, 8, 0));
            b.setOpaque(false);
            JButton prova = OpzioniUI.Pulsante("Prova", "Conferma", false, () -> ProvaSalvata(c));
            prova.setEnabled(!inProva);
            b.add(prova);
            b.add(OpzioniUI.Pulsante("Cambia", "Modifica", false, () -> {
                scrive = true;
                Svuota();
                Mostra();
                chiave.requestFocusInWindow();
            }));
            b.add(OpzioniUI.Pulsante("Togli", "Cestino", false, () -> {
                if (!azioni.ConfermaTogli(c.nome())) return;
                DatabaseH2.Pers_ExchangeApi_Cancella(c.nome());
                VerificaChiaviApi.Dimentica(c.nome());
                scelto = null;
                Rileggi();
            }));
            l.add(b);
            return MascheraUI.Scheda("La chiave", MascheraUI.Colonna(9, l.toArray(JComponent[]::new)), null);
        }

        private JTextArea Problema() {
            JTextArea t = GUI_Dashboard.TestoACapo(problema[0] + "\n" + problema[1]);
            t.setForeground((problema.length > 2 ? SezioniUI.Colore.ARANCIO : SezioniUI.Colore.ROSSO).Da());
            return t;
        }

        private JComponent Monete() {
            JPanel f = SezioniUI.FilaACapo(6);
            for (String m : DatabaseH2.Pers_ExchangeTokens_LeggiTokensExchange("Binance")) {
                JButton b = ImportUI.Pulsante(m, "Cestino", false, 30, () -> {
                    DatabaseH2.Pers_ExchangeTokens_Cancella("Binance", m);
                    Mostra();
                });
                b.setToolTipText("Togli " + m);
                f.add(b);
            }
            JTextField n = new JTextField(9);
            n.putClientProperty("JTextField.placeholderText", "Per esempio BTC");
            Runnable aggiungi = () -> {
                String m = n.getText().trim().toUpperCase(java.util.Locale.ROOT);
                if (m.isEmpty()) return;
                DatabaseH2.Pers_ExchangeTokens_Scrivi("Binance", m);
                Mostra();
            };
            n.addActionListener(e -> aggiungi.run());
            f.add(n);
            f.add(ImportUI.Pulsante("Aggiungi", "Nuovo", false, 30, aggiungi));
            return MascheraUI.Scheda("Monete di cui cercare sempre gli scambi", MascheraUI.Colonna(8, GUI_Dashboard.TestoACapo("Binance dà gli scambi solo una coppia per volta, e il programma prova le più probabili.\n"
                    + "Se ne manca uno, aggiungi qui tutte e due le sue monete: per BTC/USDC servono BTC e USDC."), f), null);
        }

        private JComponent Interessi() {
            boolean si = "SI".equalsIgnoreCase(DatabaseH2.Pers_Opzioni_Leggi(OKX_InteressiEarn.OPZIONE_RICOSTRUZIONE)), passati = "SI".equalsIgnoreCase(DatabaseH2.Pers_Opzioni_Leggi(OKX_InteressiEarn.OPZIONE_ANCHE_ANNI_PASSATI));
            List<JComponent> l = List.of(
                    Scelta("Calcola gli interessi Earn che OKX non dà più", "I giorni che mancano si ricavano da saldo, sottoscrizioni e riscatti. Il totale è esatto, la divisione per giorno è una stima", si, true, 0, false,
                            v -> DatabaseH2.Pers_Opzioni_Scrivi(OKX_InteressiEarn.OPZIONE_RICOSTRUZIONE, v ? "SI" : "NO")),
                    Scelta("Anche negli anni fino al 2025", passati ? "Gli interessi calcolati si registrano anche in quegli anni, e i loro numeri cambiano" : "Spento: gli interessi calcolati si registrano dal 2026 in poi", passati, si, 30, true, v -> {
                        if (v && !azioni.ConfermaAnniPassati()) return;
                        DatabaseH2.Pers_Opzioni_Scrivi(OKX_InteressiEarn.OPZIONE_ANCHE_ANNI_PASSATI, v ? "SI" : "NO");
                    }));
            return ImportUI.Pila(0, ImportUI.TitoloGruppo("Interessi Earn", "vale dal prossimo scaricamento"), ImportUI.Elenco(l));
        }

        private JComponent Scelta(String nome, String sotto, boolean accesa, boolean attiva, int rientro, boolean ultima, Consumer<Boolean> cambia) {
            Interruttore i = new Interruttore(nome, accesa);
            i.setEnabled(attiva);
            i.addActionListener(e -> {
                cambia.accept(i.isSelected());
                Mostra();
            });
            JPanel r = SchedaUI.Bordo(10, 0), t = SchedaUI.Bordo(0, 0);
            r.setBorder(BorderFactory.createEmptyBorder(0, rientro, 0, 0));
            r.add(ImportUI.AlCentro(i), BorderLayout.WEST);
            JLabel n = SchedaUI.Grande(nome, 0f);
            if (!attiva) n.setForeground(MascheraUI.ColoreSecondario());
            t.add(n, BorderLayout.NORTH);
            JTextArea s = OpzioniUI.Spento(sotto);
            s.setFont(MascheraUI.EtichettaPiccola("").getFont());
            t.add(s, BorderLayout.CENTER);
            r.add(t, BorderLayout.CENTER);
            return ImportUI.Riga(r, false, ultima, 6, null, null);
        }

        private JComponent Carta() {
            String w = DatabaseH2.Pers_Opzioni_Leggi(OKX_WalletCarta.OPZIONE_WALLET);
            boolean no = Funzioni.noData(w);
            JTextArea t = GUI_Dashboard.TestoACapo(no ? "Il programma trova da solo il wallet della carta, alla prima ricarica che scarica."
                    : "Il wallet della carta su X Layer è " + w.trim() + ".\nLo ha trovato il programma, e si aggiorna insieme a OKX.");
            return MascheraUI.Scheda("La carta OKX", MascheraUI.Colonna(6, t, OpzioniUI.Spento("Il valore esatto delle spese arriva con l'estratto conto in PDF, da Carica un file.")), null);
        }

        // -------------------------------------------------------------------------------------------- il modulo della chiave

        private JComponent Modulo(Collegato c) {
            Exchange e = Principale_ExchangeApi.Di(scelto);
            List<JComponent> l = new ArrayList<>();
            l.add(ImportUI.Pronto(ImportUI.Intestazione(scelto, c == null ? "Non ancora collegato" : "La chiave nuova prende il posto di quella di adesso", null)));
            if (e != null) {
                l.add(ImportUI.Pronto(MascheraUI.Scheda("1. Crea la chiave sul sito di " + e.nome(), MascheraUI.Colonna(8, GUI_Dashboard.TestoACapo(e.comeSiCrea() + "\nNon dare permessi di trading né di prelievo: al programma basta leggere."),
                        ImportUI.Fila(8, ImportUI.Pulsante("Apri " + e.nome(), "ApriLink", false, 32, () -> Funzioni.ApriWeb(e.pagina())),
                                ImportUI.Pulsante("Che cosa sapere", "Libro", false, 32, () -> DocumentiAiuto.Apri(DocumentiAiuto.PARTICOLARITA_EXCHANGE, DocumentiAiuto.AncoraFornitore(e.nome()))))), null)));
            }
            JPanel due = new JPanel(new GridLayout(1, e != null && e.passphrase() == null ? 1 : 2, 14, 0));
            due.setOpaque(false);
            due.add(Campo("API secret", segreto));
            if (e == null || e.passphrase() != null) {
                passphrase.putClientProperty("JTextField.placeholderText", e == null ? "Se l'exchange la chiede" : e.passphrase());
                due.add(Campo("Passphrase", passphrase));
            }
            JTextArea nota = ImportUI.Pronto(GUI_Dashboard.TestoACapo("Il programma la prova subito, e la salva sul tuo computer solo se " + scelto + " la accetta."));
            JPanel campi = MascheraUI.Scheda("2. Copiala qui", MascheraUI.Colonna(10, Campo("API key", chiave), due, nota), null);
            //i campi restano gli stessi da una volta all'altra: i loro caratteri sono già cresciuti, il titolo della scheda no
            MascheraUI.CaratteriDaDialogo(campi.getComponent(0));
            l.add(campi);
            if (problema != null) {
                JButton salva = ImportUI.Pulsante("Salva senza provarla", "Salva", false, 32, () -> Collega(true));
                SchedaUI.Striscia s = salvaLoStesso ? new SchedaUI.Striscia(SezioniUI.Colore.ARANCIO, salva) : new SchedaUI.Striscia(SezioniUI.Colore.ROSSO);
                s.Mostra(problema[0], problema[1]);
                l.add(ImportUI.Pronto(s));
            }
            int daFile = c == null && scelto.equalsIgnoreCase("Bitget") ? Bitget_API.MovimentiNonDaAPI() : 0;
            if (daFile > 0) {
                l.add(ImportUI.Pronto(SchedaUI.Avviso(SezioniUI.Colore.ARANCIO, "Hai già " + Principale_CaricaFile.Quanti(daFile, "movimento", "movimenti") + " di Bitget che non " + (daFile == 1 ? "viene" : "vengono") + " dalle API",
                        "File e API non si riconoscono fra loro, perché il file scrive gli orari spostati: scaricando adesso entrerebbero due volte.\nPrima di scaricare elimina quelli del file, da Gestione documentale.")));
            }
            return ImportUI.Pila(12, l.toArray(JComponent[]::new));
        }

        private static JComponent Campo(String nome, JPasswordField f) {
            JPanel p = SchedaUI.Bordo(0, 4);
            p.add(ImportUI.Pronto(ImportUI.Fila(0, SchedaUI.Grande(nome, 0f))), BorderLayout.NORTH);
            f.setPreferredSize(new Dimension(100, 34));
            p.add(f, BorderLayout.CENTER);
            return p;
        }

        private static String Testo(JPasswordField f) {
            return new String(f.getPassword()).trim();
        }

        /** @param senzaProvarla solo dopo che l'exchange non ha risposto e l'utente lo chiede */
        void Collega(boolean senzaProvarla) {
            if (inProva) return;
            String k = Testo(chiave), s = Testo(segreto), p = Testo(passphrase), nome = scelto;
            Exchange e = Principale_ExchangeApi.Di(nome);
            if (k.isEmpty() || s.isEmpty() || p.isEmpty() && e != null && e.passphraseObbligatoria()) {
                Problema("Manca qualcosa", k.isEmpty() ? "Scrivi la API key." : s.isEmpty() ? "Scrivi l'API secret." : nome + " chiede anche la passphrase scelta creando la chiave.", false);
                return;
            }
            if (senzaProvarla) {
                Salva(nome, k, s, p, null);
                return;
            }
            Prova(nome, k, s, p, r -> {
                switch (r.stato()) {
                    case VALIDA -> Salva(nome, k, s, p, r);
                    case RIFIUTATA -> Problema("La chiave non va bene", r.messaggio(), false);
                    default -> Problema("La chiave non è stata provata", r.messaggio(), true);
                }
            });
        }

        private void ProvaSalvata(Collegato c) {
            Prova(c.nome(), c.chiave(), c.segreto(), c.passphrase(), r -> {
                VerificaChiaviApi.Ricorda(c.nome(), c.chiave(), r);
                Rileggi();
                if (r.stato() == VerificaChiaviApi.Stato.VALIDA) return;
                problema = r.stato() == VerificaChiaviApi.Stato.RIFIUTATA ? new String[] {"La chiave non funziona più.", r.messaggio()} : new String[] {"La chiave non è stata provata.", r.messaggio(), ""};
                Mostra();
            });
        }

        private void Prova(String nome, String k, String s, String p, Consumer<VerificaChiaviApi.Esito> poi) {
            inProva = true;
            problema = null;
            Mostra();
            lavoro.execute(() -> {
                VerificaChiaviApi.Esito r;
                try {
                    r = azioni.Prova(nome, k, s, p);
                } catch (RuntimeException ex) {
                    LoggerGC.ScriviErrore(ex);
                    r = new VerificaChiaviApi.Esito(VerificaChiaviApi.Stato.NON_PROVATA, false, false, "La prova non è riuscita. Riprova fra poco.");
                }
                VerificaChiaviApi.Esito esito = r;
                video.execute(() -> {
                    inProva = false;
                    poi.accept(esito);
                });
            });
        }

        private void Problema(String titolo, String testo, boolean lascia) {
            problema = new String[] {titolo, testo};
            salvaLoStesso = lascia;
            Mostra();
        }

        private void Salva(String nome, String k, String s, String p, VerificaChiaviApi.Esito r) {
            DatabaseH2.Pers_ExchangeApi_Scrivi(nome, k, s, p);
            //nel log la chiave è mascherata: il log può essere allegato a una segnalazione
            System.out.println("Scrivo le Api Exchange nel Database : " + nome + " " + Funzioni.MascheraCredenziale(k));
            if (r != null) VerificaChiaviApi.Ricorda(nome, k, r);
            scelto = nome;
            scrive = false;
            Rileggi();
        }
    }
}
