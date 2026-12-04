package com.giacenzecrypto.giacenze_crypto;

import java.awt.Window;
import java.util.ArrayList;
import java.util.List;

/**
 * Correzione della voce degli errori «Restituzioni e liquidazioni senza prestito» ({@link Prestiti#SenzaPrestito}): elenca le
 * righe e, per le liquidazioni senza debito estinto, propone di indicarlo subito con la stessa richiesta della classificazione
 * ({@link GUI_ClassificazioneMovimento#ChiediDebitoEstinto}). Le restituzioni senza prestito aperto si possono solo vedere.
 */
final class Principale_PrestitiSenzaAbbinamento {

    private Principale_PrestitiSenzaAbbinamento() {
    }

    /** Quante righe al massimo si elencano nel messaggio. */
    private static final int MAX_ELENCO = 30;

    /**
     * @return vero se almeno una liquidazione ha ora il debito estinto (i calcoli vanno rifatti)
     */
    static boolean Gestisci(Window Owner) {
        //Registro costruito sulle righe di adesso, come il contatore del pulsante Errori: quello del motore è dell'ultimo
        //ricalcolo e non vede una classificazione fatta dopo
        List<String> ID = Prestiti.SenzaPrestito(new ArrayList<>(Principale.MappaCryptoWallet.values()));
        if (ID.isEmpty()) return false;
        List<String> Liquidazioni = new ArrayList<>();
        StringBuilder Elenco = new StringBuilder();
        int n = 0;
        for (String id : ID) {
            String[] v = Principale.MappaCryptoWallet.get(id);
            if (v == null) continue;
            boolean Liq = Prestiti.IsLiquidazione(v);
            if (Liq) Liquidazioni.add(id);
            if (n++ < MAX_ELENCO) {
                Elenco.append("<br>").append(v[1]).append(" - ").append(Liq ? "liquidazione " : "restituzione ")
                        .append(v[10]).append(" ").append(v[8]).append(" (").append(v[3]).append(")")
                        .append(Liq ? ": debito estinto non indicato" : ": nessun prestito aperto in " + v[8]);
            }
        }
        if (n > MAX_ELENCO) Elenco.append("<br>... e altre ").append(n - MAX_ELENCO);
        String Testo = "Il corrispettivo di questi movimenti è il valore di mercato e non il valore dei fondi ricevuti con il prestito."
                + "<br>" + Elenco;
        if (Liquidazioni.isEmpty()) {
            Messaggi.InfoMessage("Restituzioni e liquidazioni senza prestito", Testo
                    + "<br><br>Una restituzione chiude i prestiti aperti della stessa moneta e dello stesso gruppo wallet.", Owner);
            return false;
        }
        AppDialog.DialogResult r = AppDialog.builder(Owner)
                .windowTitle("Restituzioni e liquidazioni senza prestito")
                .bodyTitle("Restituzioni e liquidazioni senza prestito")
                .showTitleInBody(true)
                .theme()
                .type(AppDialog.DialogType.INFO)
                .message(Testo + "<br><br>Indicare ora il debito estinto delle liquidazioni?")
                .action(AppDialog.DialogAction.builder("cancel", "Chiudi")
                        .role(AppDialog.ActionRole.SECONDARY)
                        .build())
                .action(AppDialog.DialogAction.builder("confirm", "Indica il debito")
                        .role(AppDialog.ActionRole.PRIMARY)
                        .build())
                .showDialog();
        if (r == null || !"confirm".equals(r.getActionId())) return false;
        boolean Modificato = false;
        //In ordine di mappa: la proposta di ogni liquidazione tiene conto dei debiti già indicati per le precedenti
        for (String id : Liquidazioni) {
            if (GUI_ClassificazioneMovimento.ChiediDebitoEstinto(id, Owner)) Modificato = true;
        }
        if (Modificato) {
            Messaggi.InfoMessage("Restituzioni e liquidazioni senza prestito",
                    "Debito estinto indicato.<br><br>Premi <b>Salva</b> nella sezione 'Transazioni Crypto' per rendere permanenti le modifiche.", Owner);
        }
        return Modificato;
    }
}
