/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.giacenzecrypto.giacenze_crypto;

import java.awt.Window;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 *
 * @author luca.passelli
 */
public class Principale_Opzioni_Pulizie {

    // =================================================================================================
    // COMPATTAZIONE DEI DATABASE H2
    // =================================================================================================
    /**
     * Compatta i file di {@code prezzi.mv.db} e {@code database.mv.db} su richiesta dell'utente.
     *
     * <p>La compattazione <b>non cancella nessuna riga</b>: recupera solo lo spazio delle pagine
     * sostituite, che {@code AUTO_COMPACT_FILL_RATE=0} non riusa mai. Le due connessioni vengono chiuse
     * e riaperte, quindi il lavoro sta su un thread separato dietro una finestra di attesa modale.
     * L'attesa modale impedisce solo nuove azioni dall'interfaccia: non ferma i thread dei prezzi ne'
     * un'importazione gia' in corso, che pero' hanno una finestra modale propria.
     *
     * <p>Quanto spazio si libera lo dice prima la pagina <i>Pulizie</i>: qui non si chiede conferma.
     *
     * @param win finestra a cui agganciare i dialoghi
     * @return i byte liberati, -1 se non è riuscita (e il dialogo l'ha già detto)
     */
    public static long CompattaDatabase(Window win) {

        DatabaseH2.StatoCompattazione PrezziPrima = DatabaseH2.LeggiStatoCompattazione(DatabaseH2.connectionPrezzi);
        DatabaseH2.StatoCompattazione PrincipalePrima = DatabaseH2.LeggiStatoCompattazione(DatabaseH2.connection);
        //AtomicBoolean e non un boolean[]: il valore è scritto dal thread di lavoro e letto dall'EDT
        //quando la finestra modale si chiude, quindi serve la garanzia di visibilità tra i due
        AtomicBoolean Esito = new AtomicBoolean(false);

        Download dow = new Download();
        dow.NascondiInterrompi();
        dow.MostraProgressAttesa("Compattazione", "Compattazione dei database in corso");
        dow.SetLabel("Compattazione in corso, attendere...");
        dow.setLocationRelativeTo(win);

        dow.EseguiBloccante(() -> {
            try {
                //Le due chiamate sono in sequenza e non condizionate l'una all'altra: se la prima
                //fallisce la seconda è comunque indipendente, i lock di H2 sono per file
                boolean OKPrezzi = DatabaseH2.CompattaPrezzi(true);
                boolean OKPrincipale = DatabaseH2.CompattaPrincipale(true);
                Esito.set(OKPrezzi && OKPrincipale);
            } catch (Exception ex) {
                LoggerGC.ScriviErrore(ex);
            }
        }); //bloccante finché il lavoro finisce: la finestra si chiude sempre

        if (!Esito.get()) {
            Messaggi.WarningMessage("Compattazione non riuscita",
                    "La compattazione non è stata completata. Nessun dato è stato modificato, ma i database potrebbero essere rimasti chiusi: conviene riavviare l'applicazione. Il dettaglio dell'errore è nel log.",
                    win);
            return -1;
        }

        DatabaseH2.StatoCompattazione PrezziDopo = DatabaseH2.LeggiStatoCompattazione(DatabaseH2.connectionPrezzi);
        DatabaseH2.StatoCompattazione PrincipaleDopo = DatabaseH2.LeggiStatoCompattazione(DatabaseH2.connection);

        return Math.max(0, (PrezziPrima.DimensioneFile + PrincipalePrima.DimensioneFile) - (PrezziDopo.DimensioneFile + PrincipaleDopo.DimensioneFile));
    }

    /**
     * Compatta alla chiusura dell'applicazione i database che ne hanno bisogno davvero.
     *
     * <p>È il percorso automatico, e per questo non chiede niente e non mostra risultati: si limita a
     * una finestra di attesa, perché su un archivio grande la compattazione dura una decina di secondi
     * e senza segnalazione sembrerebbe che la chiusura si sia piantata.
     *
     * <p>La decisione sta in {@link DatabaseH2.StatoCompattazione#Conviene()}: un file già in ordine
     * costerebbe il tempo e non restituirebbe niente. La lettura dello stato costa poche decine di
     * millisecondi, quindi la chiusura di chi non ha niente da compattare resta immediata.
     *
     * @param win finestra a cui agganciare l'attesa
     * @return {@code true} se è stata eseguita una compattazione
     */
    public static boolean CompattaSeConviene(Window win) {

        boolean ServePrezzi = DatabaseH2.LeggiStatoCompattazione(DatabaseH2.connectionPrezzi).Conviene();
        boolean ServePrincipale = DatabaseH2.LeggiStatoCompattazione(DatabaseH2.connection).Conviene();

        if (!ServePrezzi && !ServePrincipale) {
            return false;
        }

        Download dow = new Download();
        dow.NascondiInterrompi();
        dow.MostraProgressAttesa("Chiusura", "Compattazione dei database in corso");
        dow.SetLabel("Compattazione dei database, attendere...");
        dow.setLocationRelativeTo(win);

        dow.EseguiBloccante(() -> {
            try {
                //Riapri=false: l'applicazione sta chiudendo, riaprire i file servirebbe solo a
                //richiuderli subito dopo
                if (ServePrezzi) {
                    DatabaseH2.CompattaPrezzi(false);
                }
                if (ServePrincipale) {
                    DatabaseH2.CompattaPrincipale(false);
                }
            } catch (Exception ex) {
                LoggerGC.ScriviErrore(ex);
            }
        }); //bloccante finché il lavoro finisce: la finestra si chiude sempre

        return true;
    }

    /**
     * Bonus Simple Earn di Binance importati due volte ({@link RicompenseEarnDoppie}): mostra quanti sono e il loro
     * valore, e su conferma toglie le righe del conto Earn. Non ricalcola nulla: se restituisce {@code true} il chiamante
     * aggiorna tutto una volta sola e lascia all'utente il Salva, come per ogni cancellazione.
     *
     * <p>È l'avviso all'avvio: non compare se non ci sono doppioni o se l'utente ha chiesto di non vederlo più. Nella pagina <i>Pulizie</i> ci sono sempre, con l'elenco.</p>
     *
     * @param owner finestra a cui appoggiare il dialogo
     * @return {@code true} se ha tolto dei movimenti
     */
    public static boolean RicompenseEarnDoppie_Avvisa(Window owner) {
        if ("SI".equals(DatabaseH2.Pers_Opzioni_Leggi(RicompenseEarnDoppie.OPZIONE_NON_MOSTRARE))) return false;
        List<String[]> Doppie = RicompenseEarnDoppie.Trova(Principale.MappaCryptoWallet);
        if (Doppie.isEmpty()) return false;
        String Valore = String.format(java.util.Locale.ITALY, "%,.2f", RicompenseEarnDoppie.Valore(Doppie));
        AppDialog.Builder Dialogo = AppDialog.builder(owner)
                .windowTitle("Ricompense Binance Earn")
                .bodyTitle("Ricompense Binance importate due volte")
                .theme()
                .type(AppDialog.DialogType.WARNING)
                .message("Trovati " + Doppie.size() + " bonus Simple Earn di Binance contati due volte, per circa "
                        + Valore + " euro di reddito in più.")
                .details("Dagli export del 2026 Binance scrive ogni bonus giornaliero di Simple Earn (Bonus Tiered APR) "
                        + "due volte: sul conto Earn (Rewards Income) e sul conto Spot (Interest o Rewards), con la stessa "
                        + "moneta e quantità. Fino alla configurazione di importazione Binance 1.017 entravano tutte e due "
                        + "come reddito.\n\n"
                        + "La pulizia toglie solo le righe del conto Earn che hanno la loro gemella sul conto Spot, che "
                        + "resta. Fino al Salva l'operazione si può annullare con il pulsante Annulla.\n\n"
                        + "Dopo la pulizia su Binance possono comparire giacenze negative: non sono un errore della pulizia. "
                        + "Le ricompense Real-Time APR di Simple Earn non sono in nessun export di Binance (si vedono "
                        + "nell'app, in Earn, Flexible, Rewards) e vanno aggiunte a parte. I doppioni ne coprivano una parte.")
                .primaryAction("rimuovi", "Rimuovi i doppioni")
                .secondaryAction("dopo", "Non ora")
                .checkBoxField("Non mostrare più questo avviso all'avvio");
        AppDialog.DialogResult Risultato = Dialogo.showDialog();
        if (Risultato.isChecked()) {
            DatabaseH2.Pers_Opzioni_Scrivi(RicompenseEarnDoppie.OPZIONE_NON_MOSTRARE, "SI");
        }
        if (!Risultato.isAction("rimuovi")) return false;
        return RicompenseEarnDoppie.Rimuovi(Doppie) > 0;
    }

}
