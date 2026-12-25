package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Che cosa cambia salvando: i movimenti nuovi, modificati ed eliminati, senza quello che riscrive il motore. */
class MovimentiDaSalvareTest {

    private final List<String[]> archivio = new ArrayList<>();

    private static String[] movimento(String id, String valore) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = id;
        v[1] = "2025-01-10 10:00";
        v[15] = valore;
        return v;
    }

    @BeforeEach
    void archivio() {
        MovimentiStorico.AzzeraBuffer();
        for (int i = 1; i <= 4; i++) archivio.add(movimento("2025011010000" + i + "_Binance_1_1_DC", "10.00"));
        MovimentiDaSalvare.Fotografa(archivio);
    }

    @AfterEach
    void pulisci() {
        MovimentiStorico.AzzeraBuffer();
        MovimentiDaSalvare.Fotografa(List.of());
    }

    private MovimentiDaSalvare.Differenze differenze() {
        return MovimentiDaSalvare.Confronta(archivio);
    }

    @Test
    void subitoDopoIlSalvataggioNonCambiaNiente() {
        assertTrue(differenze().Nessuna());
        assertEquals("", differenze().Testo());
    }

    @Test
    void contaNuoviModificatiEdEliminati() {
        archivio.add(movimento("20250111100000_Binance_1_1_DC", "5.00"));
        archivio.add(movimento("20250111100001_Binance_1_1_DC", "5.00"));
        archivio.get(0)[15] = "11.00";
        archivio.remove(3);
        MovimentiDaSalvare.Differenze d = differenze();
        assertEquals(Set.of("20250111100000_Binance_1_1_DC", "20250111100001_Binance_1_1_DC"), d.nuovi());
        assertEquals(Set.of(archivio.get(0)[0]), d.modificati());
        assertEquals(1, d.eliminati());
        assertEquals("2 movimenti nuovi, 1 modificato e 1 eliminato", d.Testo());
        assertEquals(3, d.DaVedere().size());
    }

    @Test
    void unRicalcoloNonEUnaModifica() {
        for (int c : MovimentiDaSalvare.CALCOLATI) archivio.get(1)[c] = "123.45";
        assertTrue(differenze().Nessuna(), differenze().Testo());
    }

    @Test
    void ilCostoDiUnaDonazioneLoScriveLUtente() {
        archivio.get(1)[18] = "DDO - Donazione";
        MovimentiDaSalvare.Fotografa(archivio);
        archivio.get(1)[17] = "99.00";
        assertEquals(1, differenze().modificati().size());
    }

    @Test
    void unaDataCambiataELoStessoMovimentoAncheDopoDueModifiche() {
        String prima = archivio.get(2)[0], seconda = "20250220100000_Binance_1_1_DC", terza = "20250320100000_Binance_1_1_DC";
        MovimentiStorico.AccodaModifica("lignaggio", seconda, prima, "riga", MovimentiStorico.OP_IN_PLACE);
        MovimentiStorico.AccodaModifica("lignaggio", terza, seconda, "riga", MovimentiStorico.OP_IN_PLACE);
        archivio.set(2, movimento(terza, "10.00"));
        MovimentiDaSalvare.Differenze d = differenze();
        assertEquals(Set.of(terza), d.modificati());
        assertTrue(d.nuovi().isEmpty() && d.eliminati() == 0, d.Testo());
    }

    @Test
    void laTildeDeiTrasferimentiNonConta_maDistingueDueMovimentiVeri() {
        archivio.get(0)[20] = "20250110100009_Kraken_1_1_PC,20250110100008_Kraken_1_1_PC";
        MovimentiDaSalvare.Fotografa(archivio);
        archivio.set(1, movimento("20250110100002_~Binance_1_1_DC", "10.00"));
        archivio.get(0)[20] = "20250110100009_Kraken_1_1_PC,20250110100008_~Kraken_1_1_PC";
        assertTrue(differenze().Nessuna(), differenze().Testo());
        //una tilde in un altro punto dell'ID non è quella dell'ordine
        archivio.add(movimento("20250115100000_Binance_1_1_RW", "1.00"));
        archivio.add(movimento("20250115100000_Binance~_1_1_RW", "2.00"));
        MovimentiDaSalvare.Fotografa(archivio);
        assertTrue(differenze().Nessuna(), differenze().Testo());
    }
}
