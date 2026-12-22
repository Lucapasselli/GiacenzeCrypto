package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Le spiegazioni dei righi e dei codici tributo che le schede Versamenti e Riporti mostrano nei tooltip e nelle caselle Info. */
class SpiegazioniRighiTest {

    private static void ControllaTesto(String dove, String t) {
        assertNotNull(t, dove);
        assertFalse(t.isBlank(), dove);
        assertFalse(t.contains(";"), dove + ": niente punto e virgola nei testi per l'utente");
        for (String frase : t.split("\n")) {
            assertTrue(frase.endsWith("."), dove + ": ogni riga è una frase che finisce con il punto, trovato «" + frase + "»");
        }
    }

    @Test
    void ogniRigoHaUnaSpiegazionePerOgniAnno() {
        for (int anno = 2023; anno <= 2025; anno++) {
            for (SpiegazioniRighi.Voce v : SpiegazioniRighi.Voce.values()) {
                ControllaTesto(v + " " + anno, SpiegazioniRighi.Testo(v, anno));
                assertFalse(SpiegazioniRighi.Nome(v, anno).isBlank(), v + " " + anno);
            }
            ControllaTesto("catena cripto " + anno, SpiegazioniRighi.CatenaCripto(anno));
            ControllaTesto("catena finanziaria " + anno, SpiegazioniRighi.CatenaFinanziaria(anno));
        }
    }

    @Test
    void ogniCodiceDellaSchedaVersamentiHaUnaSpiegazione() {
        for (Principale_Versamenti.Voce v : Principale_Versamenti.Voce.values()) {
            ControllaTesto(v.codice, SpiegazioniRighi.Codice(v.codice));
            assertTrue(SpiegazioniRighi.Codice(v.codice).startsWith(v.codice + " "), v.codice);
        }
        ControllaTesto("sanzione", SpiegazioniRighi.Codice(Principale_Ravvedimento.CODICE_SANZIONE));
        ControllaTesto("interessi", SpiegazioniRighi.Codice(Principale_Ravvedimento.CODICE_INTERESSI));
        assertNull(SpiegazioniRighi.Codice("4001"));
        assertNull(SpiegazioniRighi.Codice(null));
    }

    @Test
    void iNomiSeguonoIlModuloDellAnno() {
        assertEquals("RT39", SpiegazioniRighi.Nome(SpiegazioniRighi.Voce.RT90, 2023));
        assertEquals("RT90", SpiegazioniRighi.Nome(SpiegazioniRighi.Voce.RT90, 2025));
        assertTrue(SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.RT45, 2023).startsWith("RT38 "));
        //il 730 del 2023 non aveva il quadro T
        assertFalse(SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.RT45, 2023).contains("T45"));
        assertTrue(SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.RT45, 2024).contains("T45"));
        //il rimborso chiesto nel 2023 passa all'RT45 del 2024, che ha il nome nuovo
        assertTrue(SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.RX21_COL4, 2023).contains("come RT45."));
        //i righi in cui si usano le minusvalenze dei due gruppi cambiano col modulo
        assertEquals("RT34", SpiegazioniRighi.Nome(SpiegazioniRighi.Voce.GRUPPO_CRIPTO, 2023));
        assertEquals("RT24", SpiegazioniRighi.Nome(SpiegazioniRighi.Voce.GRUPPO_FINANZIARIO, 2023));
        assertTrue(SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.GRUPPO_FINANZIARIO, 2025).startsWith("RT13 "));
        assertTrue(SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.RT71, 2025).contains("RT13"));
        //la soglia dei 2.000 euro solo dove c'era
        assertTrue(SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.RT57, 2024).contains("2.000"));
        assertFalse(SpiegazioniRighi.Testo(SpiegazioniRighi.Voce.RT57, 2025).contains("2.000"));
    }

    @Test
    void ilTooltipProtegge() {
        assertEquals("<html>a &lt;b&gt; &amp; c<br>d.</html>", SpiegazioniRighi.Html("a <b> & c\nd."));
        assertNull(SpiegazioniRighi.Html(""));
        assertEquals("Prima.", SpiegazioniRighi.PrimaFrase("Prima.\nSeconda."));
    }

    @Test
    void ilModelloF24DiceComeSiLeggonoIRighi() {
        String t = GUI_PreparaF24.ComeSiLeggono(List.of(
                new Principale_Versamenti.RigoF24("1727", "0101", 2025, new BigDecimal("240.00"), "Saldo"),
                new Principale_Versamenti.RigoF24("1728", "0101", 2026, new BigDecimal("120.00"), "Primo acconto"),
                new Principale_Versamenti.RigoF24("1727", "0101", 2025, new BigDecimal("1.00"), "Saldo")));
        assertTrue(t.contains("1727 è il saldo"), t);
        assertTrue(t.contains("1728 è il primo acconto"), t);
        assertEquals(t.indexOf("1727 è"), t.lastIndexOf("1727 è"), "un codice si spiega una volta sola");
        assertTrue(t.contains("Rateazione 0101"), t);
        assertTrue(t.contains("Anno: l'anno d'imposta"), t);
        assertFalse(GUI_PreparaF24.ComeSiLeggono(List.of(
                new Principale_Versamenti.RigoF24("1715", "", 2025, new BigDecimal("10.00"), "Saldo"))).contains("Rateazione"));
        assertEquals("", GUI_PreparaF24.ComeSiLeggono(List.of()));
    }
}
