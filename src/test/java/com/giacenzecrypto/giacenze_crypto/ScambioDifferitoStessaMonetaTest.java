package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

/**
 * {@link GUI_ClassificazioneMovimento#StessaMonetaScambioDifferito}: la classificazione a mano rifiuta uno scambio differito fra
 * la stessa moneta (con il deposito prima del prelievo le monete cedute sarebbero quelle ricevute col deposito). Dati inventati.
 */
class ScambioDifferitoStessaMonetaTest {

    private static String[] Prelievo(String moneta, String address) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = "20240310120000_Wallet_1_1_PC";
        v[8] = moneta;
        v[10] = "-100";
        v[26] = address;
        return v;
    }

    private static String[] Deposito(String moneta, String address) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = "20240305120000_Wallet_1_1_DC";
        v[11] = moneta;
        v[13] = "100";
        v[28] = address;
        return v;
    }

    @Test
    void stessoNomeSenzaAddressERifiutato() {
        assertTrue(GUI_ClassificazioneMovimento.StessaMonetaScambioDifferito(Prelievo("TOKA", ""), Deposito("TOKA", "")));
    }

    @Test
    void stessoNomeEStessoAddressERifiutatoAncheConMaiuscoleDiverse() {
        assertTrue(GUI_ClassificazioneMovimento.StessaMonetaScambioDifferito(
                Prelievo("TOKA", "0xabcdef0000000000000000000000000000000001"),
                Deposito("TOKA", "0xABCDEF0000000000000000000000000000000001")));
    }

    @Test
    void addressSoloDaUnaParteERifiutato() {
        //La pila LIFO è per nome: con un address solo da una parte le due righe finiscono sulla stessa pila
        assertTrue(GUI_ClassificazioneMovimento.StessaMonetaScambioDifferito(
                Prelievo("TOKA", ""), Deposito("TOKA", "0xabcdef0000000000000000000000000000000001")));
    }

    @Test
    void stessoNomeConAddressDiversiERifiutato() {
        //Due contratti con lo stesso nome: la pila LIFO è la stessa, il giro sarebbe circolare comunque
        assertTrue(GUI_ClassificazioneMovimento.StessaMonetaScambioDifferito(
                Prelievo("TOKA", "0xabcdef0000000000000000000000000000000001"),
                Deposito("TOKA", "0xabcdef0000000000000000000000000000000002")));
    }

    @Test
    void moneteDiverseSonoAmmesse() {
        assertFalse(GUI_ClassificazioneMovimento.StessaMonetaScambioDifferito(Prelievo("TOKA", ""), Deposito("TOKB", "")));
        assertFalse(GUI_ClassificazioneMovimento.StessaMonetaScambioDifferito(Prelievo("ETH", ""), Deposito("EUR", "")));
    }

    @Test
    void nomeMancanteONullNonBlocca() {
        assertFalse(GUI_ClassificazioneMovimento.StessaMonetaScambioDifferito(Prelievo("", ""), Deposito("", "")));
        assertFalse(GUI_ClassificazioneMovimento.StessaMonetaScambioDifferito(null, Deposito("TOKA", "")));
    }
}
