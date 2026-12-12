package com.giacenzecrypto.giacenze_crypto;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link Importazioni#DeFi_TestoErroreExplorer}: che cosa legge l'utente quando l'explorer rifiuta uno
 * scaricamento. Il caso che lo ha fatto nascere (2026-10-09): Base via Blockscout senza ApiKey risponde 403 con
 * una pagina di verifica Cloudflare, e il messaggio di prima mostrava quella pagina e invitava a riprovare.
 */
class ImportazioniErroreExplorerTest {

    private static final String PAGINA_CLOUDFLARE =
            "<!DOCTYPE html><html lang=\"en-US\"><head><title>Just a moment...</title></head><body></body></html>";

    @Test
    void senzaChiaveUnaPaginaDiVerificaChiedeLaChiaveBlockscout() {
        String t = Importazioni.DeFi_TestoErroreExplorer(403, PAGINA_CLOUDFLARE, PAGINA_CLOUDFLARE,
                "https://base.blockscout.com/api", false);
        assertTrue(t.contains("base.blockscout.com"), t);
        assertTrue(t.contains("ApiKey Blockscout"), t);
        assertFalse(t.contains("<html"), "la pagina HTML non va mostrata");
        assertFalse(t.contains("Riprovare in un secondo momento"), "riprovare non serve: senza chiave non funzionera' mai");
    }

    @Test
    void laProApiSenzaChiaveChiedeLaChiave() {
        String corpo = "{\"error\":\"Proceed with API key or make a X402 payment to continue\"}";
        String t = Importazioni.DeFi_TestoErroreExplorer(401, corpo, corpo, "https://api.blockscout.com/v2/api?chain_id=8453", false);
        assertTrue(t.contains("ApiKey Blockscout"), t);
    }

    @Test
    void conLaChiaveUnRifiutoResta_unErroreDaRiprovare() {
        String t = Importazioni.DeFi_TestoErroreExplorer(403, PAGINA_CLOUDFLARE, PAGINA_CLOUDFLARE,
                "https://api.blockscout.com/v2/api?chain_id=8453", true);
        assertFalse(t.contains("ApiKey Blockscout"), t);
        assertFalse(t.contains("<html"), "anche qui la pagina HTML non va mostrata");
        assertTrue(t.contains("pagina web"), t);
    }

    @Test
    void unaReteAPagamentoNonInvitaARiprovareNeAMettereLaChiaveGratuita() {
        //Risposta reale della PRO API su Base con una ApiKey gratuita valida (2026-10-10)
        String corpo = "{\"error\":\"Featured chain 8453 requires one of the following plans: Builder, Business, Pro\",\"source\":\"internal\"}";
        String dettaglio = "Featured chain 8453 requires one of the following plans: Builder, Business, Pro";
        String t = Importazioni.DeFi_TestoErroreExplorer(402, corpo, dettaglio, "https://api.blockscout.com/v2/api?chain_id=8453", true);
        assertTrue(t.contains("api.blockscout.com"), t);
        assertTrue(t.contains("piano a pagamento"), t);
        assertTrue(t.contains(dettaglio), t);
        assertFalse(t.contains("Riprovare in un secondo momento"), t);
        assertFalse(t.contains("Inserire una ApiKey"), t);
    }

    @Test
    void unErroreQualunqueMantieneIlTestoDiPrima() {
        String t = Importazioni.DeFi_TestoErroreExplorer(500, "{}", "Errore interno: ", "https://eth.blockscout.com/api", false);
        assertEquals("Errore HTTP 500 durante l'importazione dei dati\nErrore interno: "
                + "\nRiprovare in un secondo momento, le API dell'Explorer non rispondono correttamente.", t);
    }

    /** Un 504 di nginx e' il server in errore, non una verifica anti-bot (Etherscan l'11/12/2026). */
    @Test
    void unaPaginaDiErroreDelServerNonEUnaVerificaAntiBot() {
        String pagina = "<html><head><title>504 Gateway Time-out</title></head><body><center><h1>504 Gateway Time-out</h1></center></body></html>";
        String t = Importazioni.DeFi_TestoErroreExplorer(504, pagina, pagina, "https://api.etherscan.io/v2/api?chainid=80094", true);
        assertFalse(t.contains("anti-bot"), t);
        assertFalse(t.contains("<html"), t);
        assertTrue(t.contains("non ha risposto in tempo") && t.contains("Riprovare in un secondo momento"), t);
    }
}
