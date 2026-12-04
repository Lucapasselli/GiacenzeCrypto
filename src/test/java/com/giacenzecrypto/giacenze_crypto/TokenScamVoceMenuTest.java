package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale.MappaCryptoWallet;
import java.util.Arrays;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Quando si accende la voce "Identifica il token come SCAM" del menu dei movimenti
 * ({@link Funzioni#isTokenMarcabileScam}): serve almeno un deposito o prelievo cripto non classificato,
 * come per il pulsante di Depositi e Prelievi. Dati inventati.
 */
public class TokenScamVoceMenuTest {

    @BeforeEach
    @AfterEach
    void pulisci() {
        MappaCryptoWallet.clear();
    }

    private static String Movimento(String id, String uscita, String entrata, String campo18) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = id;
        v[8] = uscita;
        v[11] = entrata;
        v[18] = campo18;
        MappaCryptoWallet.put(id, v);
        return id;
    }

    @Test
    public void depositoNonClassificatoAccendeLaVoce() {
        String id = Movimento("20240105120000_Wallet_1_1_DC", "", "FINTO", "");
        assertTrue(Funzioni.isTokenMarcabileScam(List.of(id)));
    }

    @Test
    public void prelievoNonClassificatoAccendeLaVoce() {
        String id = Movimento("20240105120000_Wallet_1_1_PC", "FINTO", "", "");
        assertTrue(Funzioni.isTokenMarcabileScam(List.of(id)));
    }

    @Test
    public void depositoGiaClassificatoNonAccendeLaVoce() {
        String id = Movimento("20240105120000_Wallet_1_1_DC", "", "FINTO", "DAI - Airdrop");
        assertFalse(Funzioni.isTokenMarcabileScam(List.of(id)));
    }

    @Test
    public void scambiEFiatNonAccendonoLaVoce() {
        String scambio = Movimento("20240105120000_Wallet_1_1_SC", "AAA", "BBB", "");
        String fiat = Movimento("20240105120100_Wallet_1_1_DF", "", "EUR", "");
        assertFalse(Funzioni.isTokenMarcabileScam(List.of(scambio, fiat)));
    }

    @Test
    public void bastaUnDepositoInUnaSelezioneMista() {
        String scambio = Movimento("20240105120000_Wallet_1_1_SC", "AAA", "BBB", "");
        String deposito = Movimento("20240105120100_Wallet_1_1_DC", "", "FINTO", "");
        assertTrue(Funzioni.isTokenMarcabileScam(List.of(scambio, deposito)));
    }

    @Test
    public void movimentoInesistenteONulloNonAccendeLaVoce() {
        assertFalse(Funzioni.isTokenMarcabileScam(null));
        assertFalse(Funzioni.isTokenMarcabileScam(List.of("20240105120000_Wallet_1_1_DC")));
    }

    @Test
    public void laVoceModificaIMovimentiENonCompareNeiProfiliDiConsultazione() {
        assertTrue(Funzioni.POPUP_VOCI_MODIFICA.contains(Funzioni.POPUP_VOCE_TOKEN_SCAM));
        assertFalse(Funzioni.ProfiloMenuMovimenti.CONSULTAZIONE.Mostra(Funzioni.POPUP_VOCE_TOKEN_SCAM));
        assertFalse(Funzioni.ProfiloMenuMovimenti.DETTAGLIO_MOVIMENTO.Mostra(Funzioni.POPUP_VOCE_TOKEN_SCAM));
        assertTrue(Funzioni.ProfiloMenuMovimenti.COMPLETO.Mostra(Funzioni.POPUP_VOCE_TOKEN_SCAM));
    }
}
