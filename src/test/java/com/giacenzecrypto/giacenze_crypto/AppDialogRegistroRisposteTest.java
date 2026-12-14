package com.giacenzecrypto.giacenze_crypto;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Il log delle risposte ai dialoghi ({@link AppDialog}): il testo fra virgolette dei titoli (nomi di profili, wallet, file) non
 * finisce mai nel log.
 */
class AppDialogRegistroRisposteTest {

    @Test
    void ilTestoFraVirgoletteSiNasconde() {
        assertEquals("Aprire il profilo \"...\"?", AppDialog.SenzaVirgolette("Aprire il profilo \"Mario Rossi\"?"));
        assertEquals("Il wallet «...» è vuoto", AppDialog.SenzaVirgolette("Il wallet «Personale» è vuoto"));
        assertEquals("Profilo “...” creato", AppDialog.SenzaVirgolette("Profilo “Famiglia” creato"));
        assertEquals("Due righe in grassetto", AppDialog.SenzaVirgolette("<html><b>Due righe</b><br>in grassetto</html>"));
        assertEquals("", AppDialog.SenzaVirgolette(null));
    }
}
