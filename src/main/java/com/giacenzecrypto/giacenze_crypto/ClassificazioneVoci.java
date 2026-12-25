package com.giacenzecrypto.giacenze_crypto;

import java.util.HashMap;
import java.util.Map;

/**
 * I testi della finestra di classificazione ({@link GUI_ClassificazioneMovimento}): per ogni voce della sua combo il titolo e il
 * sottotitolo della tessera, l'icona e le tre righe della scheda informativa.
 *
 * <p>Le chiavi sono le stringhe {@code CB_*} della finestra, mai gli indici: il gestore di OK, la tabella dei candidati e il gestore
 * della combo ragionano sul testo esatto della voce, e la combo resta la fonte di verità della scelta. Una voce nuova nella combo
 * va descritta qui ({@code ClassificazioneVociTest} lo controlla su tutte le liste).
 *
 * <p>I testi dicono cosa fa la scelta e che effetto ha sul calcolo, mai come trattare un caso. Ogni frase sta su una riga
 * propria (a capo), niente punto e virgola. Le fonti sono il manuale {@code classificazioni-movimenti.md} e i rami di
 * {@code Bottone_OKActionPerformed}.
 */
final class ClassificazioneVoci {

    private ClassificazioneVoci() {
    }

    /**
     * Cosa mostrano una tessera e la scheda informativa. {@code scelta} è vuoto se la voce non chiede altro.
     * @param icona nome dell'icona in {@code /Images/24_<nome>.png}
     */
    record Voce(String titolo, String sottotitolo, String icona, String cosa, String effetto, String scelta) {
    }

    private static final Map<String, Voce> VOCI = new HashMap<>();

    private static void Aggiungi(String cb, String titolo, String sottotitolo, String icona, String cosa, String effetto, String scelta) {
        VOCI.put(cb, new Voce(titolo, sottotitolo, icona, cosa, effetto, scelta));
    }

    /**
     * Chiave di una voce che nella combo ha lo stesso testo per un deposito e per un prelievo (lo scambio differito): con la sola voce
     * la seconda descrizione sostituirebbe la prima, e un deposito si leggerebbe descritto come un prelievo.
     */
    private static String PerCategoria(String cb, String categoria) {
        return categoria + "|" + cb;
    }

    private static final String CHIUSURA_PRESTITI = "Alla conferma si apre la finestra di chiusura dei prestiti.";
    private static final String CONTRATTO_ANALOGO = "Se trova movimenti analoghi sullo stesso contratto, chiede se classificarli allo stesso modo.";

    /** Lo scambio creato dal programma segue le stesse regole di ogni altro scambio: il costo passa solo se non è rilevante. */
    private static final String EFFETTO_DIFFERITO = "Se lo scambio non è fiscalmente rilevante, il costo di carico passa dalla moneta uscita a quella entrata.\n"
            + "Se è rilevante, si calcola la plusvalenza o la minusvalenza e la moneta entrata prende un nuovo costo di carico.\n"
            + "Scambio e trasferimento prendono la data del deposito.";

    static {
        // ---------------------------------------------------------------- depositi
        Aggiungi(GUI_ClassificazioneMovimento.CB_DC_REWARDS, "Reward", "airdrop, cashback, earn", "Reward",
                "Registra il deposito come provento ricevuto.\nPuò essere una reward, una staking reward, un earn, un cashback o un airdrop.",
                "A seconda del tipo e delle opzioni in Opzioni - Opzioni Rewards il deposito genera o no una plusvalenza immediata.",
                "Alla conferma si sceglie il tipo di provento.");
        Aggiungi(GUI_ClassificazioneMovimento.CB_DC_COSTO0, "Costo zero", "deposito generico", "PrezzoZero",
                "Segna il deposito come ricevuto a costo di carico zero, come certi airdrop.\nNel campo Note si può scrivere il motivo.",
                "Nessuna plusvalenza al deposito.\nLe cripto entrano nel LiFo a costo di carico zero.",
                "");
        Aggiungi(GUI_ClassificazioneMovimento.CB_DC_TRASFERIMENTO, "Trasferimento", "da un tuo wallet", "FrecceContrapposte",
                "Collega il deposito a un prelievo fatto da un altro tuo wallet.\nI due movimenti diventano un unico trasferimento.",
                "Secondo le Opzioni di Calcolo il trasferimento è irrilevante oppure sposta il costo di carico da un wallet all'altro.\nUna differenza di quantità fra i due movimenti diventa una commissione.",
                "Il prelievo corrispondente, nella tabella qui sotto.");
        Aggiungi(GUI_ClassificazioneMovimento.CB_DC_ACQUISTO, "Acquisto", "o donazione ricevuta", "Prezzo",
                "Segna il deposito come cripto acquistate fuori dal programma, per esempio su un servizio esterno, oppure ricevute in donazione.",
                "Le cripto entrano nel LiFo al costo di carico indicato.\nNessuna plusvalenza al deposito.",
                "Alla conferma si sceglie acquisto o donazione e si indica l'importo in euro.");
        Aggiungi(PerCategoria(GUI_ClassificazioneMovimento.CB_DC_SCAMBIODIFF, "DC"), "Scambio differito", "due movimenti distanti", "TraslaOrario",
                "Collega il deposito a un prelievo di un'altra moneta, come uno scambio non simultaneo.\nUn caso tipico è un token che cambia contratto.",
                EFFETTO_DIFFERITO,
                "Il prelievo corrispondente, di una moneta diversa, nella tabella qui sotto.");
        Aggiungi(GUI_ClassificazioneMovimento.CB_DC_ARENDITA, "Da vault", "piattaforma a rendita", "Stack",
                "Segna il deposito come token tornato da un vault o da una piattaforma DeFi a rendita.",
                "Nessuna plusvalenza sul movimento.\nUna differenza rispetto a quanto versato viene calcolata come rendita del token.",
                CONTRATTO_ANALOGO);
        Aggiungi(GUI_ClassificazioneMovimento.CB_DC_PRESTITO, "Prestito ricevuto", "fondi in prestito", "FrecciaGiu",
                "Segna il deposito come fondi ricevuti con un prestito, per esempio stablecoin a fronte di un collaterale.",
                "Il valore del movimento diventa il costo di carico, come per un acquisto.\nNessuna plusvalenza al deposito.\nLo stesso valore è il corrispettivo con cui il prestito si chiude.",
                "Se il movimento non ha un valore in euro, chiede l'importo.");
        Aggiungi(GUI_ClassificazioneMovimento.CB_DC_COLLATERALE, "Sblocco collaterale", "chiusura del prestito", "Unlock",
                "Segna il deposito come sblocco del collaterale messo a garanzia di un prestito.",
                "Fiscalmente neutro, nessuna plusvalenza.\nIl movimento speculare viene creato sul sotto-wallet del collaterale bloccato.",
                "Non è accettato se esistono messe a collaterale precedenti della stessa moneta ancora da classificare.");
        Aggiungi(GUI_ClassificazioneMovimento.CB_DC_ANNULLOSPESA, "Annullo spesa", "rimborso della carta", "Annulla",
                "Segna il deposito come rimborso di un pagamento fatto con la carta.",
                "Il rimborso entra a un costo di carico pari al valore del pagamento, senza plusvalenza.\nIl pagamento resta un cashout.",
                "Il pagamento annullato, nella tabella qui sotto, è facoltativo.\nAlla conferma si propone il costo di carico.");
        Aggiungi(GUI_ClassificazioneMovimento.CB_DC_RITIROPOSIZIONE, "Ritiro posizione", "liquidità, Orca, Uniswap", "DeFi",
                "Segna i depositi della transazione come ritiro da una posizione di liquidità.",
                "I token ricevuti diventano uno scambio contro l'NFT della posizione.\nLe commissioni raccolte nella stessa transazione si separano e diventano una reward.",
                "Alla conferma si sceglie la posizione e la quota ritirata.");

        // ---------------------------------------------------------------- prelievi
        Aggiungi(GUI_ClassificazioneMovimento.CB_PC_CASHOUTCOMMISSIONE, "Cashout", "e commissioni", "Invia",
                "Segna il prelievo come uscita dal proprio patrimonio, per esempio una vendita o una commissione.",
                "Le cripto escono dal LiFo e si calcola la plusvalenza o la minusvalenza.\nCashout e commissioni hanno lo stesso trattamento.",
                "Alla conferma si sceglie fra cashout e commissioni.");
        Aggiungi(GUI_ClassificazioneMovimento.CB_PC_DONAZIONEFURTO, "Donazione, furto", "o burn", "Cestino",
                "Toglie le cripto dal LiFo perché donate, rubate o bruciate.",
                "Nessuna plusvalenza e nessuna minusvalenza.",
                "Alla conferma si sceglie fra furto, donazione e burn.");
        Aggiungi(GUI_ClassificazioneMovimento.CB_PC_TRASFERIMENTO, "Trasferimento", "verso un tuo wallet", "FrecceContrapposte",
                "Collega il prelievo a un deposito fatto su un altro tuo wallet.\nI due movimenti diventano un unico trasferimento.",
                "Secondo le Opzioni di Calcolo il trasferimento è irrilevante oppure sposta il costo di carico da un wallet all'altro.\nUna differenza di quantità fra i due movimenti diventa una commissione.",
                "Il deposito corrispondente, nella tabella qui sotto.");
        Aggiungi(GUI_ClassificazioneMovimento.CB_PC_SCAMBIODIFF, "Scambio differito", "due movimenti distanti", "TraslaOrario",
                "Collega il prelievo a un deposito di un'altra moneta, come uno scambio non simultaneo.\nUn caso tipico è un token che cambia contratto.",
                EFFETTO_DIFFERITO,
                "Il deposito corrispondente, di una moneta diversa, nella tabella qui sotto.");
        Aggiungi(GUI_ClassificazioneMovimento.CB_PC_DARENDITA, "A vault", "piattaforma a rendita", "Stack",
                "Segna il prelievo come token inviato a un vault o a una piattaforma DeFi a rendita.",
                "Nessuna plusvalenza sul movimento.",
                CONTRATTO_ANALOGO);
        Aggiungi(GUI_ClassificazioneMovimento.CB_PC_LIQUIDAZIONEPRESTITO, "Liquidazione", "forzata di un prestito", "Attenzione",
                "Segna il prelievo come liquidazione forzata del collaterale messo a garanzia di un prestito.",
                "Le cripto escono dal LiFo e si calcola la plusvalenza o la minusvalenza.\nCon il debito estinto il corrispettivo è il valore del prestito chiuso, senza è il valore di mercato.\nSe il collaterale era bloccato, le cripto tornano prima sul wallet con due movimenti di sblocco.",
                CHIUSURA_PRESTITI);
        Aggiungi(GUI_ClassificazioneMovimento.CB_PC_COLLATERALE, "Collaterale", "messa a garanzia", "Chiave",
                "Segna il prelievo come token bloccato a collaterale per un prestito.",
                "Fiscalmente neutro, nessuna plusvalenza.\nIl movimento speculare viene creato sul sotto-wallet del collaterale bloccato.",
                "");
        Aggiungi(GUI_ClassificazioneMovimento.CB_PC_SPESACARTA, "Spesa con carta", "pagata in cripto", "Wallet",
                "Segna il prelievo come pagamento con carta saldato in cripto.",
                "È un cashout: le cripto escono dal LiFo e si calcola la plusvalenza o la minusvalenza.\nIl calcolo usa il valore in euro della spesa.",
                "Alla conferma si indica il valore in euro della spesa, proposto quello calcolato.");
        Aggiungi(GUI_ClassificazioneMovimento.CB_PC_RESTITUZIONEPRESTITO, "Restituzione", "di un prestito", "FrecciaSu",
                "Segna il prelievo come cripto restituite alla piattaforma per chiudere un prestito, interessi compresi.",
                "Le cripto escono dal LiFo e si calcola la plusvalenza o la minusvalenza.\nIl corrispettivo è il valore dei fondi ricevuti con il prestito, non quello alla restituzione.",
                CHIUSURA_PRESTITI);
        Aggiungi(GUI_ClassificazioneMovimento.CB_PC_VERSAMENTOPOSIZIONE, "Versamento posizione", "liquidità, Orca, Uniswap", "DeFi",
                "Segna i prelievi della transazione come versamento in una posizione di liquidità già aperta.",
                "I token versati diventano uno scambio contro l'NFT della posizione.",
                "Alla conferma si sceglie la posizione.");

        // ---------------------------------------------------------------- movimenti in euro
        Aggiungi(GUI_ClassificazioneMovimento.CB_DF_TRASFERIMENTO, "Giroconto", "da un tuo wallet", "FrecceContrapposte",
                "Collega il versamento in euro a un prelievo fatto da un altro tuo wallet.",
                "Nessuna plusvalenza.\nUna differenza di importo, al massimo, è la commissione del bonifico in euro.",
                "Il prelievo corrispondente, nella tabella qui sotto.");
        Aggiungi(GUI_ClassificazioneMovimento.CB_PF_TRASFERIMENTO, "Giroconto", "verso un tuo wallet", "FrecceContrapposte",
                "Collega il prelievo in euro a un versamento fatto su un altro tuo wallet.",
                "Nessuna plusvalenza.\nUna differenza di importo, al massimo, è la commissione del bonifico in euro.",
                "Il versamento corrispondente, nella tabella qui sotto.");
        Aggiungi(GUI_ClassificazioneMovimento.CB_PF_RESTITUZIONEPRESTITO, "Restituzione", "prestito pagato in euro", "FrecciaSu",
                "Segna il prelievo in euro come restituzione di un prestito ricevuto in cripto.",
                "Chiude il debito indicato, nella moneta del prestito.\nNessuna plusvalenza sul movimento.",
                CHIUSURA_PRESTITI);
    }

    /** La voce di «Non classificato», che cambia con la categoria del movimento. */
    private static Voce Nessuna(String categoria) {
        String cat = categoria == null ? "" : categoria.toUpperCase();
        String effetto;
        if (cat.equals("DC")) effetto = "I movimenti creati dalla classificazione vengono eliminati.\nUn deposito non classificato conta a costo di carico zero.";
        else if (cat.equals("PC")) effetto = "I movimenti creati dalla classificazione vengono eliminati.\nUn prelievo non classificato conta come un cashout.";
        else if (cat.equals("DF") || cat.equals("PF")) effetto = "I movimenti creati dalla classificazione vengono eliminati.\nUn movimento in euro non classificato resta un versamento o un prelievo.";
        else effetto = "I movimenti creati dalla classificazione vengono eliminati.\nUn deposito non classificato conta a costo di carico zero, un prelievo come un cashout.";
        return new Voce("Non classificato", "come all'importazione", "Ripristina",
                "Toglie la classificazione data al movimento.\nTorna com'era al momento dell'importazione.", effetto, "");
    }

    /**
     * La descrizione di una voce della combo.
     * @param cb la voce, una stringa {@code CB_*} della finestra
     * @param categoria categoria del movimento ({@code DC}, {@code PC}, {@code DF}, {@code PF}), vuota con una selezione mista
     * @return la voce, o {@code null} se la combo ne ha una che qui manca
     */
    static Voce Di(String cb, String categoria) {
        if (GUI_ClassificazioneMovimento.CB_NESSUNASELEZIONE.equals(cb)) return Nessuna(categoria);
        Voce v = VOCI.get(PerCategoria(cb, categoria == null ? "" : categoria.toUpperCase()));
        return v != null ? v : VOCI.get(cb);
    }

    /** Vero se la voce è quella che toglie la classificazione. */
    static boolean IsNessuna(String cb) {
        return GUI_ClassificazioneMovimento.CB_NESSUNASELEZIONE.equals(cb);
    }

    /** Il titolo della scheda delle tessere, secondo la categoria e il numero di movimenti. */
    static String TitoloTessere(String categoria, int quanti) {
        if (quanti > 1) return "Come classificare i " + quanti + " movimenti?";
        String cat = categoria == null ? "" : categoria.toUpperCase();
        return switch (cat) {
            case "DC" -> "Che cos'è questo deposito?";
            case "PC" -> "Che cos'è questo prelievo?";
            case "DF" -> "Che cos'è questo versamento in euro?";
            case "PF" -> "Che cos'è questo prelievo in euro?";
            default -> "Che cos'è questo movimento?";
        };
    }
}
