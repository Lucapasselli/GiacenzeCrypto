package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.*;

import com.giacenzecrypto.giacenze_crypto.ContoCryptoCom.Quale;
import com.giacenzecrypto.giacenze_crypto.Principale_PulizieVista.Periodo;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Togliere e rimettere le righe della carta e del Fiat Wallet Crypto.com ({@link PuliziaCryptoCom}). Righe inventate. */
class PuliziaCryptoComTest {

    @TempDir
    Path cartella;
    private Path carta;
    private ContoCryptoCom conto;

    private static String riga(String quando, String che, String euro) {
        return quando + "," + che + ",EUR," + euro + ",,,EUR," + euro + ",0.00,,";
    }

    @BeforeEach
    void file() throws IOException {
        VarStatiche.setWorkingDirectory(cartella + "/");
        carta = Path.of(VarStatiche.getFile_CDCCardWallet());
        Files.write(carta, List.of(riga("2024-02-10 09:15:00", "Forno", "-12.00"), riga("2025-03-01 10:07:00", "Bar", "-3.50"), riga("2025-03-01 10:07:00", "Bar", "-3.50"),
                "riga che non si legge", riga("2025-12-31 23:59:59", "EUR -> EUR", "50.00"), riga("2026-01-01 00:00:01", "Bar", "-4.00")));
        conto = new ContoCryptoCom(Quale.CARTA);
        conto.Rileggi();
        conto.saldoIniziale = "100";
        conto.dataSaldoIniziale = "2024-02-10";
    }

    @Test
    void unPeriodoSiToglieConGliEstremiCompresiESiRimette() throws IOException {
        List<String> prima = Files.readAllLines(carta);
        assertEquals(5, conto.Righe().size());
        assertNull(PuliziaCryptoCom.Tolte(Quale.CARTA));

        assertEquals(3, PuliziaCryptoCom.Togli(conto, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31)));
        conto.Rileggi();
        assertEquals(List.of("2024-02-10", "2026-01-01"), conto.Righe().stream().map(ContoCryptoCom.Riga::Giorno).toList());
        assertTrue(Files.readAllLines(carta).contains("riga che non si legge"), "quello che non si capisce non si tocca");
        assertEquals(3, PuliziaCryptoCom.Tolte(Quale.CARTA).righe());

        assertEquals(3, PuliziaCryptoCom.Rimetti(conto));
        assertEquals(5, conto.Righe().size(), "anche le due uguali");
        assertEquals(prima.stream().sorted().toList(), Files.readAllLines(carta).stream().sorted().toList());
        assertNull(PuliziaCryptoCom.Tolte(Quale.CARTA));
        assertEquals(0, new BigDecimal("100").compareTo(conto.SaldoIniziale()));
    }

    @Test
    void laGiacenzaInizialeTornaConLaPrimaRiga() throws IOException {
        PuliziaCryptoCom.Togli(conto, LocalDate.of(2024, 1, 1), LocalDate.of(2024, 12, 31));
        conto.Rileggi();
        assertTrue(conto.ControllaSaldoIniziale());
        assertEquals(0, conto.SaldoIniziale().signum());
        assertEquals("2025-03-01", conto.dataSaldoIniziale);
        PuliziaCryptoCom.Rimetti(conto);
        assertEquals(0, new BigDecimal("100").compareTo(conto.SaldoIniziale()));
        assertEquals("2024-02-10", conto.dataSaldoIniziale);
        assertFalse(conto.ControllaSaldoIniziale(), "la prima riga è di nuovo quella");
    }

    @Test
    void unaGiacenzaScrittaDopoNonSiTocca() throws IOException {
        PuliziaCryptoCom.Togli(conto, LocalDate.of(2024, 1, 1), LocalDate.of(2024, 12, 31));
        conto.Rileggi();
        conto.ControllaSaldoIniziale();
        conto.ScriviSaldoIniziale(new BigDecimal("7"));
        PuliziaCryptoCom.Rimetti(conto);
        assertEquals("7", conto.saldoIniziale);
    }

    @Test
    void leRigheRicaricateNelFrattempoNonSiRaddoppiano() throws IOException {
        PuliziaCryptoCom.Togli(conto, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31));
        Path csv = cartella.resolve("csv.csv");
        Files.write(csv, List.of(riga("2025-12-31 23:59:59", "EUR -> EUR", "50.00"), riga("2026-02-02 08:00:00", "Nuova", "-1.00")));
        conto.Rileggi();
        conto.Carica(List.of(csv.toString()));
        assertEquals(2, PuliziaCryptoCom.Tolte(Quale.CARTA).righe());
        assertEquals(2, PuliziaCryptoCom.Rimetti(conto));
        assertEquals(6, conto.Righe().size());
    }

    /** B49: con il file non scrivibile il programma diceva «eliminati correttamente», e un errore a metà lo lasciava troncato. */
    @Test
    void seNonSiPuoScrivereLoDiceEIlFileRestaIntero() throws IOException {
        byte[] prima = Files.readAllBytes(carta);
        //una cartella al posto del file provvisorio: la scrittura non può riuscire
        Files.createDirectories(carta.resolveSibling(carta.getFileName() + ".nuovo").resolve("x"));
        assertThrows(IOException.class, () -> PuliziaCryptoCom.Togli(conto, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31)));
        assertArrayEquals(prima, Files.readAllBytes(carta));
    }

    @Test
    void ifattiDiconoQuantoSparisceELaGiacenzaCheTornaAZero() {
        List<String> anno = Principale_PulizieVista.Fatti(conto, Periodo.Anno(2025)).stream().map(f -> f.titolo()).toList();
        assertEquals("Spariscono 7,00 € di uscite e 50,00 € di entrate", anno.get(0));
        assertEquals("Cambia il saldo della carta", anno.get(1));
        assertFalse(anno.contains("La giacenza iniziale torna a zero"));
        assertTrue(Principale_PulizieVista.Fatti(conto, Periodo.Anno(2024)).stream().anyMatch(f -> f.titolo().equals("La giacenza iniziale torna a zero") && f.testo().contains("100,00 €")));
        assertEquals("Il conto resta vuoto", Principale_PulizieVista.Fatti(conto, Periodo.TUTTO).get(1).titolo());
        assertTrue(Principale_PulizieVista.Fatti(conto, Periodo.Anno(2020)).isEmpty());
    }
}
