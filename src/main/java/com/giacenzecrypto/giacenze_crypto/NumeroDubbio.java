package com.giacenzecrypto.giacenze_crypto;

import java.awt.Component;
import java.awt.Window;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

/**
 * La domanda sui numeri scritti a mano che si possono leggere in due modi ({@link FormatoNumeri#Dubbio}).
 *
 * <p>Il punto e la virgola separano i decimali, quindi {@code 1.234} è uno virgola duecentotrentaquattro. Ma è anche il modo in cui il programma mostra
 * milleduecentotrentaquattro, e chi lo ricopia da lì intende quello. Un valore non si dà per scontato: alla conferma si chiede, e il campo prende il numero scritto in
 * un modo solo ({@code 1,234} oppure {@code 1234}), così la domanda non si ripete.</p>
 */
final class NumeroDubbio {

    /** La risposta: i decimali, il numero intero, o nessuna delle due. */
    enum Scelta {
        DECIMALI, INTERO, NESSUNA
    }

    /**
     * Che cosa è successo al campo. {@code CAMBIATO} vuol dire che il numero non è quello che la finestra aveva letto fino a lì: chi mostra un'anteprima si ferma e la
     * fa rivedere.
     */
    enum Esito {
        COME_LETTO, CAMBIATO, ANNULLATO
    }

    /** Chi risponde: la finestra, nelle prove una funzione. */
    interface Domanda {
        Scelta Chiedi(String scritto, String decimali, String intero, Component sopra);
    }

    static Domanda domanda = NumeroDubbio::Finestra;

    private NumeroDubbio() {
    }

    /**
     * @param centesimi {@code true} se il campo è un importo in euro, che si tiene ai centesimi
     * @return il testo com'era se non c'è nessun dubbio, altrimenti il numero scelto, {@code null} se l'utente rinuncia
     */
    static String Chiarisci(String testo, boolean centesimi, Component sopra) {
        if (!FormatoNumeri.Dubbio(testo)) return testo;
        String decimali = FormatoNumeri.ConDecimali(testo, centesimi), intero = FormatoNumeri.SenzaPunto(testo);
        return switch (domanda.Chiedi(testo.trim(), decimali, intero, sopra)) {
            case DECIMALI -> decimali;
            case INTERO -> intero;
            case NESSUNA -> null;
        };
    }

    /** Come {@link #Chiarisci(String, boolean, Component)}, sul testo di un campo, che resta com'è se l'utente rinuncia. */
    static Esito Chiarisci(JTextComponent campo, boolean centesimi, Component sopra) {
        String scritto = campo.getText();
        if (!FormatoNumeri.Dubbio(scritto)) return Esito.COME_LETTO;
        String scelto = Chiarisci(scritto, centesimi, sopra);
        if (scelto == null) {
            campo.requestFocusInWindow();
            return Esito.ANNULLATO;
        }
        campo.setText(scelto);
        return scelto.equals(FormatoNumeri.SenzaPunto(scritto)) ? Esito.CAMBIATO : Esito.COME_LETTO;
    }

    static String Titolo(String scritto) {
        return "Hai scritto «" + scritto + "»";
    }

    private static Scelta Finestra(String scritto, String decimali, String intero, Component sopra) {
        Window w = sopra instanceof Window x ? x : sopra == null ? null : SwingUtilities.getWindowAncestor(sopra);
        String esatto = FormatoNumeri.ConDecimali(scritto, false);
        boolean arrotondato = FormatoNumeri.LeggiPrezzo(esatto.replace("-", "")).compareTo(FormatoNumeri.LeggiPrezzo(decimali.replace("-", ""))) != 0;
        //fra virgolette il numero non va nel log, come quello dei pulsanti
        AppDialog.DialogResult r = AppDialog.builder(w).windowTitle("Quale numero?").bodyTitle(Titolo(scritto)).showTitleInBody(true).theme()
                .type(AppDialog.DialogType.INFO).message("Quale numero intendi?")
                .details((arrotondato ? decimali + " è " + esatto + " arrotondato ai centesimi.\n" : "") + "Il punto e la virgola separano i decimali.\nI numeri da mille in su si scrivono senza punto, per esempio "
                        + intero.replace("-", "") + ".")
                .action(AppDialog.DialogAction.builder("annulla", "Annulla").role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder(AppDialog.ID_NUMERO + "intero", intero).role(AppDialog.ActionRole.SECONDARY).build())
                .action(AppDialog.DialogAction.builder(AppDialog.ID_NUMERO + "decimali", decimali).role(AppDialog.ActionRole.PRIMARY).build()).showDialog();
        if (r == null) return Scelta.NESSUNA;
        return r.isAction(AppDialog.ID_NUMERO + "decimali") ? Scelta.DECIMALI : r.isAction(AppDialog.ID_NUMERO + "intero") ? Scelta.INTERO : Scelta.NESSUNA;
    }
}
