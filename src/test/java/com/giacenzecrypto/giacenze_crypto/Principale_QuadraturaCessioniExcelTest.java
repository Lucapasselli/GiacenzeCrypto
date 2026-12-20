package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.List;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Il foglio «Lotti per cessione» nell'Excel di dettaglio del quadro RT (18/12/2026): c'è quando la quadratura ha cessioni, manca quando è
 * vuota o assente, porta i controlli e una riga per cessione, e gli altri fogli restano al loro posto.
 */
class Principale_QuadraturaCessioniExcelTest {

    @TempDir
    static Path tempDir;

    @BeforeAll
    static void apreDatabaseTemporaneo() {
        VarStatiche.setWorkingDirectory(tempDir.toString() + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase(), "Impossibile creare il database H2 temporaneo per i test");
    }

    @AfterAll
    static void chiudeDatabase() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    private static String[] vendita(String id, String qta, String costo, String plus) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = id;
        v[1] = "2025-03-10 10:00";
        v[3] = "Exchange A";
        v[5] = "SCAMBIO CRYPTO";
        v[8] = "BTC";
        v[9] = "Crypto";
        v[10] = "-" + qta;
        v[15] = "100";
        v[16] = costo;
        v[19] = plus;
        v[33] = "S";
        return v;
    }

    private static File scrivi(String nome, Principale_QuadraturaCessioni.Esito quadratura) throws Exception {
        File f = tempDir.resolve(nome).toFile();
        Principale_Dichiarazioni.RT_CreaExcel(f, "2025", new String[]{"Anno"}, new Object[]{"2025"}, new String[]{"Moneta"}, List.of(),
                List.of(), new Principale_RT_Tipologie.DatiTipologie(), List.of(), new String[0], null, quadratura);
        return f;
    }

    private static String leggi(ZipFile zip, String nome) throws Exception {
        assertNotNull(zip.getEntry(nome), "manca " + nome);
        try (InputStream in = zip.getInputStream(zip.getEntry(nome))) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void ilFoglioCeQuandoCiSonoCessioni() throws Exception {
        List<String[]> mov = List.of(vendita("X1", "2", "50", "50"), vendita("X2", "2", "50", "50"));
        Principale_QuadraturaCessioni.Esito e = Principale_QuadraturaCessioni.Calcola(mov, id -> id.equals("X1")
                ? new ArrayDeque<>(List.<String[]>of(new String[]{"BTC", "2", "50", "L1"}))
                : new ArrayDeque<>(List.<String[]>of(new String[]{"BTC", "1", "50", "L1"})));
        File f = scrivi("con.xlsx", e);
        try (ZipFile zip = new ZipFile(f)) {
            String libro = leggi(zip, "xl/workbook.xml");
            assertTrue(libro.contains("Lotti per cessione 2025"), libro);
            assertTrue(libro.contains("Riepilogo 2025"), "gli altri fogli restano");
            assertTrue(libro.contains("Movimenti rilevanti 2025"), "gli altri fogli restano");
            String testi = leggi(zip, "xl/sharedStrings.xml");
            assertTrue(testi.contains("Cessioni controllate: 2. Quadrano: 1. Non quadrano: 1. Non verificabili: 0."), testi);
            assertTrue(testi.contains("Non quadra"));
            assertTrue(testi.contains("Quadra"));
            assertTrue(testi.contains("X1") && testi.contains("X2"));
            assertTrue(testi.contains("Costo dei lotti"));
        }
    }

    @Test
    void senzaCessioniOSenzaQuadraturaNonSiScriveNiente() throws Exception {
        for (Principale_QuadraturaCessioni.Esito e : new Principale_QuadraturaCessioni.Esito[]{null,
            Principale_QuadraturaCessioni.Calcola(List.of(), id -> null)}) {
            File f = scrivi("senza" + (e == null ? "A" : "B") + ".xlsx", e);
            try (ZipFile zip = new ZipFile(f)) {
                assertFalse(leggi(zip, "xl/workbook.xml").contains("Lotti per cessione"));
            }
        }
        assertEquals(0, BigDecimal.ZERO.compareTo(Principale_QuadraturaCessioni.Calcola(List.of(), id -> null).plusvalenza));
    }
}
