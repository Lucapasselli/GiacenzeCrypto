package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.*;

import com.giacenzecrypto.giacenze_crypto.ScarichiWallet.Lettura;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.TreeMap;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Fino a quando un wallet è stato letto ({@link ScarichiWallet}): la registrazione vale solo con i movimenti salvati, e smette di valere se quei
 * movimenti vengono cancellati. Dati inventati.
 */
class ScarichiWalletTest {

    @TempDir
    static Path tempDir;

    private static final String META = "0x1111111111111111111111111111111111111111 (ARB)";
    private static final long GIORNO = 24L * 60 * 60 * 1000;

    private final TreeMap<String, String[]> movimenti = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

    @BeforeAll
    static void apre() {
        VarStatiche.setWorkingDirectory(tempDir + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
    }

    @AfterAll
    static void chiude() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @BeforeEach
    @AfterEach
    void pulisce() throws Exception {
        ScarichiWallet.ScartaBuffer();
        Principale.MappaCryptoWallet.clear();
        Principale.TransazioniCrypto_DaSalvare = false;
        Principale.TabellaCryptodaAggiornare = false;
        try (var s = DatabaseH2.connectionPersonale.createStatement()) {
            s.executeUpdate("DELETE FROM SITUAZIONE_IMPORT");
        }
    }

    private String[] mov(String id, String data, String wallet) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = id;
        v[1] = data;
        v[3] = wallet;
        movimenti.put(id, v);
        return v;
    }

    @Test
    void senzaNovitaSiScriveSubito() {
        Principale.MappaCryptoWallet.putAll(movimenti);
        ScarichiWallet.Registra(List.of("OKX"), 5 * GIORNO, 0);
        Lettura l = ScarichiWallet.Leggi().get("okx");
        assertNotNull(l, "uno scarico che non trova niente deve lasciare traccia");
        assertEquals(5 * GIORNO, l.quando());
    }

    @Test
    void conMovimentiDaSalvareSiAspettaIlSalva() {
        mov("20250814182200_Coinbase_1_1_AC", "2025-08-14 18:22", "Coinbase");
        ScarichiWallet.Registra(List.of("Coinbase"), 5 * GIORNO, 3);
        assertTrue(ScarichiWallet.Leggi().isEmpty(), "i movimenti letti non sono ancora nel file");
        ScarichiWallet.SalvaBuffer(movimenti);
        assertEquals("20250814182200", ScarichiWallet.Leggi().get("Coinbase").ultimo());
    }

    @Test
    void unSecondoScaricoVuotoNonSalvaIlPrimo() {
        ScarichiWallet.Registra(List.of("OKX"), 5 * GIORNO, 20);
        //i venti movimenti di prima aspettano ancora: annullandoli questa lettura non direbbe il vero
        Principale.TransazioniCrypto_DaSalvare = true;
        ScarichiWallet.Registra(List.of("OKX"), 6 * GIORNO, 0);
        assertTrue(ScarichiWallet.Leggi().isEmpty());
        ScarichiWallet.ScartaBuffer();
        ScarichiWallet.SalvaBuffer(movimenti);
        assertTrue(ScarichiWallet.Leggi().isEmpty(), "dopo Annulla non resta niente da scrivere");
    }

    @Test
    void ilSalvaDeiMovimentiRendeDefinitivaLaLettura() {
        mov("20251215233900_0x_1_1_DC", "2025-12-15 23:39", META);
        ScarichiWallet.Registra(List.of(META), 7 * GIORNO, 1);
        Importazioni.Scrivi_Movimenti_Crypto(movimenti, false);
        assertEquals(7 * GIORNO, ScarichiWallet.Leggi().get(META).quando());
    }

    @Test
    void cancellatiGliUltimiMovimentiLaLetturaNonValePiu() {
        Lettura l = new Lettura(5 * GIORNO, "20250814182200");
        assertTrue(l.Vale("20250814182200"));
        assertTrue(l.Vale("20250901000000"), "movimenti arrivati dopo da un file");
        assertFalse(l.Vale("20250701000000"), "gli ultimi letti non ci sono più");
    }

    @Test
    void ilSegnoELaLetturaStannoInsiemeSullaStessaRiga() {
        mov("20250814182200_Coinbase_1_1_AC", "2025-08-14 18:22", "Coinbase");
        ScarichiWallet.ImpostaNonAspettato("Coinbase", true);
        ScarichiWallet.Registra(List.of("coinbase"), 5 * GIORNO, 1);
        ScarichiWallet.SalvaBuffer(movimenti);
        assertTrue(ScarichiWallet.NonAspettati().contains("COINBASE"), "la lettura non toglie il segno");
        assertEquals(1, ScarichiWallet.Leggi().size());
        ScarichiWallet.ImpostaNonAspettato("coinbase", false);
        assertTrue(ScarichiWallet.NonAspettati().isEmpty());
        assertEquals("20250814182200", ScarichiWallet.Leggi().get("Coinbase").ultimo(), "e il segno non toglie la lettura");
    }

    @Test
    void lIstanteVieneDallIdAncheSpostato() {
        assertEquals("20250814182231", ScarichiWallet.Istante(mov("~20250814182231_X_1_1_DC", "2025-08-14 18:22", "X")), "deposito di un trasferimento riordinato");
        assertEquals("20250814182200", ScarichiWallet.Istante(mov("manuale_X_1_1_DC", "2025-08-14 18:22", "X")));
    }

    @Test
    void okxELettoSoloSeNonRestaFuoriNiente() {
        long adesso = 1000 * GIORNO, ieri = adesso - GIORNO, sessanta = adesso - 60 * GIORNO;
        assertTrue(CcxtInterop.LetturaCompletaOKX(true, 0, ieri, adesso, false, true));
        assertFalse(CcxtInterop.LetturaCompletaOKX(false, 0, ieri, adesso, false, true), "tetto di pagine");
        assertFalse(CcxtInterop.LetturaCompletaOKX(true, 2, ieri, adesso, false, true), "causali sconosciute");
        assertFalse(CcxtInterop.LetturaCompletaOKX(true, 0, sessanta, adesso, false, true), "partenza oltre lo storico, senza archivio");
        assertTrue(CcxtInterop.LetturaCompletaOKX(true, 0, sessanta, adesso, true, true));
        assertFalse(CcxtInterop.LetturaCompletaOKX(true, 0, sessanta, adesso, true, false), "trimestri ancora da ritirare");
    }
}
