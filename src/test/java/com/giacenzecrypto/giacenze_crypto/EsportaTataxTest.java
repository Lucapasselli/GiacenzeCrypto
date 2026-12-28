package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.giacenzecrypto.giacenze_crypto.EsportaTatax.Conto;
import com.giacenzecrypto.giacenze_crypto.EsportaTatax.Esito;
import com.giacenzecrypto.giacenze_crypto.EsportaTatax.Fuori;
import com.giacenzecrypto.giacenze_crypto.EsportaTatax.Genere;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** I due file per Tatax ({@link EsportaTatax}). Il confronto riga per riga con i file scritti dal codice di prima è in {@code nocommit/Prototipi/Programma/ConfrontaExport}. Dati inventati. */
class EsportaTataxTest {

    @TempDir
    Path cartella;

    /** @param uscita moneta e quantità con il segno, vuote se non esce niente */
    private static String[] mov(String id, String minuto, String parte, String tipo, String[] uscita, String[] entrata, String euro) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = id;
        v[1] = minuto;
        v[3] = "Exchange Demo";
        v[4] = parte;
        v[5] = tipo;
        v[8] = uscita[0];
        v[10] = uscita[1];
        v[11] = entrata[0];
        v[13] = entrata[1];
        v[15] = euro;
        v[32] = "0.00".equals(euro) ? "NO" : "SI";
        return v;
    }

    private static final String[] NIENTE = {"", ""};

    private static String[] deposito(String moneta) {
        return mov("20250704101530_Demo_1_1_DC", "2025-07-04 10:15", "Principale", "DEPOSITO CRYPTO", NIENTE, new String[] {moneta, "2"}, "0.00");
    }

    @Test
    void unoScambioFaDueRigheInUtcEConIPrezziSoloSeChiesti() {
        String[] v = mov("20250704101530_Demo_1_1_SC", "2025-07-04 10:15", "Principale", "SCAMBIO CRYPTO", new String[] {"BTC", "-0.1"}, new String[] {"ETH (0x1)", "2"}, "9500.00");
        assertEquals(List.of("\"BTC\",\"\",\"2025-07-04 08:15:30\",\"DEBIT\",\"-0.1\",\"\",\"\",\"\",\"\",\"\",\"\"", "\"ETH\",\"\",\"2025-07-04 08:15:30\",\"CREDIT\",\"2\",\"\",\"\",\"\",\"\",\"\",\"\""),
                EsportaTatax.Costruisci(List.<String[]>of(v), false).righe());
        assertTrue(EsportaTatax.Costruisci(List.<String[]>of(v), true).righe().stream().allMatch(r -> r.endsWith(",\"9500.00\",\"EUR\"")));
        assertEquals("2025-01-04 09:15:30", EsportaTatax.Quando(mov("20250104101530_Demo_1_1_DC", "2025-01-04 10:15", "", "", NIENTE, NIENTE, "0.00")), "d'inverno un'ora sola");
    }

    @Test
    void unaRettificaVecchiaConISecondi99NonFermaNiente() {
        String[] v = deposito("BTC");
        for (String secondi : new String[] {"99", "60"}) {
            v[0] = "202507041015" + secondi + "_Demo_1_1_DC";
            Esito e = EsportaTatax.Costruisci(List.of(v, deposito("ETH")), false);
            assertEquals(2, e.righe().size(), "B67");
            assertTrue(e.righe().get(0).contains("\"2025-07-04 08:15:00\""));
        }
    }

    @Test
    void loScamSiRiconosceDalNomeIntero() {
        for (String n : List.of("PREMIO **", "PREMIO (0x9999...9999) **")) {
            assertEquals(Fuori.SCAM, EsportaTatax.Escluso(deposito(n)), "B69: " + n);
            String[] esce = mov("20250704101530_Demo_1_1_PC", "2025-07-04 10:15", "Principale", "PRELIEVO CRYPTO", new String[] {n, "-2"}, NIENTE, "0.00");
            assertEquals(Fuori.SCAM, EsportaTatax.Escluso(esce));
        }
        String[] pagato = mov("20250704101530_Demo_1_1_SC", "2025-07-04 10:15", "Principale", "SCAMBIO CRYPTO", new String[] {"ETH", "-0.1"}, new String[] {"PREMIO **", "2"}, "100.00");
        assertEquals(2, EsportaTatax.Costruisci(List.<String[]>of(pagato), false).righe().size(), "l'ETH speso è uscito davvero");
    }

    @Test
    void contrattiETrasferimentiInterniRestanoFuoriConIlLoroMotivo() {
        String[] interno = mov("20250704101530_Demo_1_1_TI", "2025-07-04 10:15", "Principale", "TRASFERIMENTO INTERNO", new String[] {"BTC", "-1"}, NIENTE, "0.00");
        String[] altro = mov("20250704101530_Demo_1_1_XX", "2025-07-04 10:15", "Principale", "BOH", new String[] {"BTC", "-1"}, NIENTE, "0.00");
        Esito e = EsportaTatax.Costruisci(List.of(interno, altro, deposito("DERIV.BTC-USDT.LONG"), deposito("BTC")), false);
        assertEquals(Map.of(Fuori.INTERNI, 1, Fuori.ALTRO, 1, Fuori.CONTRATTI, 1), e.fuori());
        assertEquals(new Conto(1, 1, 0), e.dentro().get(Genere.DEPOSITI));
        assertEquals(1, e.Movimenti());
    }

    @Test
    void ogniGenereHaIlSuoTipo() {
        Object[][] casi = {{"RW", "CASHBACK", "\"CASHBACK\"", Genere.PREMI}, {"RW", "STAKING REWARDS", "\"STAKING\"", Genere.PREMI}, {"RW", "AIRDROP", "\"AIRDROP\"", Genere.PREMI}, {"RW", "ALTRO PREMIO", "\"EARN\"", Genere.PREMI},
            {"DC", "DEPOSITO", "\"DEPOSIT\"", Genere.DEPOSITI}};
        for (Object[] c : casi) {
            Esito e = EsportaTatax.Costruisci(List.<String[]>of(mov("20250704101530_Demo_1_1_" + c[0], "2025-07-04 10:15", "Principale", (String) c[1], NIENTE, new String[] {"CRO", "5"}, "1.00")), false);
            assertTrue(e.righe().get(0).contains((String) c[2]), c[1] + ": " + e.righe());
            assertEquals(1, e.dentro().get((Genere) c[3]).movimenti());
        }
        String[] daClassificato = deposito("CRO");
        daClassificato[18] = "DAI - EARN";
        assertEquals(1, EsportaTatax.Costruisci(List.<String[]>of(daClassificato), false).dentro().get(Genere.PREMI).movimenti());
        for (String c : List.of("PC", "CM", "RW")) {
            String[] v = mov("20250704101530_Demo_1_1_" + c, "2025-07-04 10:15", "Principale", MovimentiCrypto.CAMPO5_COMMISSIONI, new String[] {"CRO", "-5"}, NIENTE, "1.00");
            assertTrue(EsportaTatax.Costruisci(List.<String[]>of(v), false).righe().get(0).contains("\"EXCHANGE_FEE\""), c);
            v[34] = "ETH";
            assertTrue(EsportaTatax.Costruisci(List.<String[]>of(v), false).righe().get(0).contains("\"BLOCKCHAIN_FEE\""), c);
        }
        String[] storno = mov("20250704101530_Demo_1_1_RW", "2025-07-04 10:15", "Principale", "CASHBACK", new String[] {"CRO", "-5"}, NIENTE, "1.00");
        assertTrue(EsportaTatax.Costruisci(List.<String[]>of(storno), false).righe().get(0).contains("\"WITHDRAWAL\""));
    }

    @Test
    void laDefiVaNelSuoFile() {
        String[] v = deposito("BTC");
        v[4] = "Piattaforma/DeFi";
        Esito e = EsportaTatax.Costruisci(List.of(v, deposito("ETH")), false);
        assertEquals(new Conto(2, 1, 1), e.dentro().get(Genere.DEPOSITI));
        assertEquals(1, e.defi().size());
    }

    @Test
    void unNomeConLeVirgoletteNonRompeLaRiga() {
        assertTrue(EsportaTatax.Costruisci(List.<String[]>of(deposito("TOKEN \"ORO\", 24K")), false).righe().get(0).startsWith("\"TOKEN \"\"ORO\"\", 24K\",\"\","), "B69");
    }

    @Test
    void esportareNonCambiaIlMovimentoENonCercaPrezzi() {
        String[] v = deposito("BTC");
        v[32] = "";
        String[] prima = v.clone();
        assertFalse(EsportaTatax.Prezzato(v));
        Esito e = EsportaTatax.Costruisci(List.<String[]>of(v), true);
        assertTrue(e.righe().get(0).endsWith(",\"\",\"\""));
        assertEquals(0, e.prezzate());
        assertArrayEquals(prima, v);
    }

    @Test
    void iNomiDeiFileNonRaddoppianoLEstensione() {
        for (String n : List.of("altro", "altro.csv", "altro.CSV")) {
            assertEquals(List.of("altro.csv", "altro_DEFI.csv"), Arrays.stream(EsportaTatax.File(new File(cartella.toFile(), n))).map(File::getName).toList(), "B68");
        }
        assertEquals("tatax.csv", EsportaTatax.File(new File(cartella.toFile(), ".csv"))[0].getName());
    }

    @Test
    void iFileSiSostituisconoSoloQuandoSonoScrittiPerIntero() throws IOException {
        File[] f = EsportaTatax.File(cartella.resolve("prova").toFile());
        EsportaTatax.Scrivi(EsportaTatax.Costruisci(List.<String[]>of(deposito("BTC")), false), f);
        assertEquals(2, Files.readAllLines(f[0].toPath()).size());
        assertEquals(EsportaTatax.INTESTAZIONE + "\n", Files.readString(f[1].toPath()));
        Files.writeString(f[0].toPath(), "di prima");
        //la cartella del secondo file non c'è: il primo non si tocca e non resta niente a metà
        File[] rotti = {f[0], new File(cartella.resolve("manca").toFile(), "prova_DEFI.csv")};
        assertThrows(IOException.class, () -> EsportaTatax.Scrivi(EsportaTatax.Costruisci(List.<String[]>of(deposito("BTC")), false), rotti));
        assertEquals("di prima", Files.readString(f[0].toPath()));
        try (var l = Files.list(cartella)) {
            assertEquals(2, l.count());
        }
    }
}
