package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Il testo della colonna <i>Errore / Avvisi</i> del dettaglio W/RW: deve cominciare con {@code <html>} anche per i token SCAM,
 * altrimenti la tabella mostra {@code <br>} e {@code </html>} in chiaro.
 */
class Calcoli_RW_AvvisoScamTest {

    @BeforeEach
    @AfterEach
    void senzaMovimenti() {
        Principale.MappaCryptoWallet.clear();
    }

    private static String avviso(String monetaIniziale, String monetaFinale, String testo) {
        String[] r = new String[17];
        java.util.Arrays.fill(r, "");
        r[1] = r[6] = "Wallet 01";
        r[2] = monetaIniziale;
        r[7] = monetaFinale;
        r[3] = r[8] = "10";
        r[5] = r[10] = "0.00";
        r[15] = testo;
        Calcoli_RW.SistemaErroriInListe(Map.of("Wallet 01", List.<String[]>of(r)));
        return r[15];
    }

    @Test
    void iTokenScamHannoUnTestoHtmlIntero() {
        assertEquals("<html>Avviso (Token iniziale SCAM)<br>Avviso (Token finale SCAM)<br></html>", avviso("FINTO **", "FINTO **", ""));
        assertEquals("<html>Avviso (Token finale SCAM)<br></html>", avviso("BTC", "FINTO **", ""), "gli altri errori della riga non si mostrano");
        assertEquals("<html>Avviso (Token iniziale SCAM)<br></html>", avviso("FINTO **", "BTC", "Errore (Giacenza Negativa)"));
    }
}
