package com.giacenzecrypto.giacenze_crypto;

import java.io.File;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

/**
 * Quali anni del quadro T/RT si possono stampare e archiviare: non quello in corso, e non quelli di cui il programma non ha il
 * modulo. Senza il secondo controllo, dal 1° gennaio 2027 il 2026 finirebbe sul modulo del 2025, tutto nella sezione al 26%.
 */
class Principale_DichiarazioniBloccoRtTest {

    private static final int ULTIMO = Principale_Dichiarazioni.ULTIMO_ANNO_MODULI_RT;

    @Test
    void unAnnoChiusoConIlModuloSiStampa() {
        for (int anno = 2016; anno <= ULTIMO; anno++) {
            assertNull(Principale_Dichiarazioni.RT_BloccoStampa(anno, ULTIMO + 2), "anno " + anno);
        }
    }

    @Test
    void lAnnoInCorsoNonSiStampa() {
        Principale_Dichiarazioni.BloccoStampa b = Principale_Dichiarazioni.RT_BloccoStampa(2025, 2025);
        assertNotNull(b);
        assertEquals("Anno in corso", b.titolo());
        assertTrue(b.testo().contains("2025"));
    }

    @Test
    void finoAlTrentunoDicembreIl2026DiceAnnoInCorsoPoiModuloNonDisponibile() {
        assertEquals("Anno in corso", Principale_Dichiarazioni.RT_BloccoStampa(2026, 2026).titolo());
        Principale_Dichiarazioni.BloccoStampa b = Principale_Dichiarazioni.RT_BloccoStampa(2026, 2027);
        assertNotNull(b, "il 2026 non ha ancora il suo modulo");
        assertEquals("Modulo non disponibile", b.titolo());
        assertTrue(b.testo().contains("2026"));
        assertFalse(b.testo().contains(";"), "niente punto e virgola nei testi");
    }

    /** Alzare la costante senza aggiungere i moduli rimetterebbe il problema. */
    @Test
    void iModuliDellUltimoAnnoEsistono() {
        for (String nome : new String[]{"QuadroT_" + ULTIMO + ".pdf", "QuadroT_" + ULTIMO + "_1.pdf", "QuadroRT_" + ULTIMO + ".pdf",
            "QuadroRT_" + ULTIMO + "_2.pdf", "QuadroRX_" + ULTIMO + ".pdf"}) {
            assertTrue(new File("Immagini", nome).isFile(), nome);
        }
    }
}
