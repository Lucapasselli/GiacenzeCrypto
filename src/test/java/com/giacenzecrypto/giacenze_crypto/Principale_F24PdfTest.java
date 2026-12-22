package com.giacenzecrypto.giacenze_crypto;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import java.io.File;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link Principale_F24Pdf} e {@link Principale_Versamenti#PreparaModelli}: il modello F24 compilato sopra il modulo ufficiale
 * ({@code Immagini/F24_Ordinario.pdf}), con dati e importi inventati.
 */
class Principale_F24PdfTest {

    @TempDir
    Path tempDir;

    private static final File MODULO = new File("Immagini/" + Principale_F24Pdf.FILE_MODULO);
    private static final Principale_F24Pdf.Contribuente CONTRIBUENTE =
            new Principale_F24Pdf.Contribuente("RSSMRA80A01H501U", "Rossi", "Mario");

    private static Principale_Versamenti.RigoF24 rigo(String codice, String rateazione, int anno, String importo) {
        return new Principale_Versamenti.RigoF24(codice, rateazione, anno, new BigDecimal(importo), "descrizione");
    }

    private static Principale_Versamenti.RigoF24 saldoRw() {
        return rigo("1727", "0101", 2025, "500.00");
    }

    private String testo(File pdf, int pagina) throws Exception {
        PdfReader lettore = new PdfReader(Files.readAllBytes(pdf.toPath()));
        try {
            return new PdfTextExtractor(lettore).getTextFromPage(pagina).replaceAll("\\s+", "");
        } finally {
            lettore.close();
        }
    }

    @Test
    void ilModuloUfficialeEPresenteEQuelloAtteso() throws Exception {
        assertTrue(MODULO.isFile(), "Immagini/F24_Ordinario.pdf deve stare nel repository");
        String impronta = java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(MODULO.toPath())));
        assertEquals(Principale_F24Pdf.SHA256_MODULO, impronta);
    }

    @Test
    void compilaLeTreCopieConCodiceAnnoRateazioneEImporto() throws Exception {
        File dest = tempDir.resolve("f24.pdf").toFile();
        Principale_F24Pdf.Scrivi(MODULO, dest, CONTRIBUENTE, List.of(rigo("1715", "", 2025, "123.00"), saldoRw(), rigo("1728", "0101", 2026, "200.00")));
        PdfReader lettore = new PdfReader(Files.readAllBytes(dest.toPath()));
        assertEquals(3, lettore.getNumberOfPages(), "le tre copie del modulo");
        lettore.close();
        for (int p = 1; p <= 3; p++) {
            String t = testo(dest, p);
            for (String atteso : new String[]{"RSSMRA80A01H501U", "Rossi", "Mario", "1715", "1727", "1728", "2025", "2026", "0101", "123", "500", "200", "823"}) {
                assertTrue(t.contains(atteso), "pagina " + p + " senza " + atteso + ": " + t);
            }
        }
    }

    @Test
    void ilRavvedimentoHaSanzioneEInteressiConIlLoroCodice() throws Exception {
        File dest = tempDir.resolve("rav.pdf").toFile();
        Principale_F24Pdf.Scrivi(MODULO, dest, CONTRIBUENTE, List.of(rigo("1715", "", 2025, "5000.00"), saldoRw(),
                rigo("8945", "", 2025, "45.84"), rigo("1945", "", 2025, "2.41")));
        for (int p = 1; p <= 3; p++) {
            String t = testo(dest, p);
            for (String atteso : new String[]{"8945", "1945", "45", "84", "2", "41", "5548"}) {
                assertTrue(t.contains(atteso), "pagina " + p + " senza " + atteso + ": " + t);
            }
        }
    }

    @Test
    void ilModelloPortaAncheDatiAnagraficiEDomicilioDelProfilo() throws Exception {
        File dest = tempDir.resolve("anagrafica.pdf").toFile();
        Principale_F24Pdf.Contribuente c = new Principale_F24Pdf.Contribuente("RSSMRA80A01H501U", "Rossi", "Mario", LocalDate.of(1980, 1, 1),
                "M", "Milano", "MI", "Roma", "RM", "Via Verdi 10");
        Principale_F24Pdf.Scrivi(MODULO, dest, c, List.of(saldoRw()));
        String t = testo(dest, 1);
        for (String atteso : new String[]{"01011980", "Milano", "MI", "Roma", "RM", "ViaVerdi10"}) {
            assertTrue(t.contains(atteso), "senza " + atteso + ": " + t);
        }
    }

    @Test
    void ilContribuenteDelProfiloPortaTuttiIDati() {
        var dati = new ProfiliUtente.DatiContribuente("Mario", "Rossi", "rssmra80a01h501u", "una nota",
                new ProfiliUtente.DatiAnagrafici("1980-01-01", "M", "Milano", "MI", "Roma", "RM", "Via Verdi 10"));
        var c = Principale_F24Pdf.Contribuente.da(dati);
        assertEquals("RSSMRA80A01H501U", c.codiceFiscale());
        assertEquals(LocalDate.of(1980, 1, 1), c.nascita());
        assertEquals("Via Verdi 10", c.indirizzo());
        assertEquals("Roma", c.comuneDomicilio());
    }

    @Test
    void ilModelloNonPortaScritteInPiuDelModulo() throws Exception {
        File dest = tempDir.resolve("f24.pdf").toFile();
        Principale_F24Pdf.Scrivi(MODULO, dest, CONTRIBUENTE, List.of(saldoRw()));
        String t = testo(dest, 1).toUpperCase();
        for (String vietata : new String[]{"BOZZA", "PROPOSTA", "NONUTILIZZARE", "NONPAGABILE", "VERIFICA", "GIACENZECRYPTO", "RAVVEDIMENTO"}) {
            assertFalse(t.contains(vietata), "il modulo non deve portare scritte aggiunte: " + vietata);
        }
    }

    @Test
    void nelMetadatiNonCiSonoDatiDelContribuente() throws Exception {
        File dest = tempDir.resolve("f24.pdf").toFile();
        Principale_F24Pdf.Contribuente c = new Principale_F24Pdf.Contribuente("RSSMRA80A01H501U", "Rossi", "Mario", LocalDate.of(1980, 1, 1),
                "M", "Milano", "MI", "Roma", "RM", "Via Verdi 10");
        Principale_F24Pdf.Scrivi(MODULO, dest, c, List.of(saldoRw()));
        PdfReader lettore = new PdfReader(Files.readAllBytes(dest.toPath()));
        try {
            String info = lettore.getInfo().toString().toUpperCase();
            for (String dato : new String[]{"RSSMRA", "ROSSI", "MILANO", "VERDI"}) assertFalse(info.contains(dato), info);
        } finally {
            lettore.close();
        }
    }

    @Test
    void ilContribuenteVuotoLasciaIlModuloInBianco() throws Exception {
        File dest = tempDir.resolve("f24.pdf").toFile();
        Principale_F24Pdf.Scrivi(MODULO, dest, new Principale_F24Pdf.Contribuente(null, null, null), List.of(saldoRw()));
        assertTrue(testo(dest, 1).contains("1727"), "i righi ci sono anche senza i dati del contribuente");
    }

    @Test
    void ilCodiceFiscaleSiScriveInMaiuscolo() {
        assertEquals("RSSMRA80A01H501U", new Principale_F24Pdf.Contribuente(" rssmra80a01h501u ", "", "").codiceFiscale());
    }

    @Test
    void importoConMigliaiaELaVirgolaItaliana() {
        assertEquals("1.234,50", Principale_F24Pdf.Euro(new BigDecimal("1234.5")));
        assertEquals("0,00", Principale_F24Pdf.Euro(BigDecimal.ZERO));
    }

    @Test
    void unTributoSottoIlMinimoDelRigoNonEntra() {
        File dest = tempDir.resolve("f24.pdf").toFile();
        assertThrows(IllegalArgumentException.class, () -> Principale_F24Pdf.Scrivi(MODULO, dest, CONTRIBUENTE, List.of(rigo("1727", "0101", 2025, "1.02"))));
        assertFalse(dest.exists(), "nessun file scritto");
    }

    @Test
    void sanzioneEInteressiSottoIlMinimoSiScrivonoSeCheLoChiede() throws Exception {
        File dest = tempDir.resolve("f24.pdf").toFile();
        Principale_F24Pdf.Scrivi(MODULO, dest, CONTRIBUENTE, List.of(saldoRw(), rigo("8945", "", 2025, "0.83"), rigo("1945", "", 2025, "0.04")));
        assertTrue(testo(dest, 1).contains("8945"));
    }

    @Test
    void unImportoNulloONegativoNonEntraMai() {
        File dest = tempDir.resolve("f24.pdf").toFile();
        assertThrows(IllegalArgumentException.class, () -> Principale_F24Pdf.Scrivi(MODULO, dest, CONTRIBUENTE, List.of(saldoRw(), rigo("8945", "", 2025, "0.00"))));
        assertThrows(IllegalArgumentException.class, () -> Principale_F24Pdf.Scrivi(MODULO, dest, CONTRIBUENTE, List.of(rigo("1727", "0101", 2025, "-5.00"))));
    }

    @Test
    void nessunRigoOTroppiRighi() {
        File dest = tempDir.resolve("f24.pdf").toFile();
        assertThrows(IllegalArgumentException.class, () -> Principale_F24Pdf.Scrivi(MODULO, dest, CONTRIBUENTE, List.of()));
        List<Principale_Versamenti.RigoF24> sette = new ArrayList<>();
        for (int i = 0; i < 7; i++) sette.add(saldoRw());
        assertThrows(IllegalArgumentException.class, () -> Principale_F24Pdf.Scrivi(MODULO, dest, CONTRIBUENTE, sette));
    }

    @Test
    void unNomeTroppoLungoPerLoSpazioDelModuloEUnErrore() {
        File dest = tempDir.resolve("f24.pdf").toFile();
        Principale_F24Pdf.Contribuente lungo = new Principale_F24Pdf.Contribuente("RSSMRA80A01H501U", "R".repeat(80), "Mario");
        assertThrows(IllegalArgumentException.class, () -> Principale_F24Pdf.Scrivi(MODULO, dest, lungo, List.of(saldoRw())));
    }

    @Test
    void unModuloDiversoDaQuelloUfficialeNonSiUsa() throws Exception {
        File altro = tempDir.resolve("altro.pdf").toFile();
        Files.copy(new File("Immagini/QuadroRT_2025.pdf").toPath(), altro.toPath());
        File dest = tempDir.resolve("f24.pdf").toFile();
        verifica(() -> Principale_F24Pdf.Scrivi(altro, dest, CONTRIBUENTE, List.of(saldoRw())), "non è il modulo ufficiale");
    }

    @Test
    void moduloAssenteDiceDoveDeveStare() {
        File dest = tempDir.resolve("f24.pdf").toFile();
        verifica(() -> Principale_F24Pdf.Scrivi(tempDir.resolve("manca.pdf").toFile(), dest, CONTRIBUENTE, List.of(saldoRw())), "Immagini");
    }

    private interface Azione {
        void esegui() throws Exception;
    }

    /** Un {@code assertThrows} per le {@code IOException} che controlla anche il messaggio. */
    private static void verifica(Azione a, String contiene) {
        java.io.IOException e = assertThrows(java.io.IOException.class, () -> {
            try {
                a.esegui();
            } catch (java.io.IOException io) {
                throw io;
            } catch (Exception altra) {
                throw new AssertionError(altra);
            }
        });
        assertTrue(e.getMessage().contains(contiene), e.getMessage());
    }

    // ---- la scelta dei righi che vanno nel modello

    private static Principale_Versamenti.Dati dati(String rw8, String rt90) {
        return new Principale_Versamenti.Dati(2025, rw8 == null ? null : new BigDecimal(rw8), rt90 == null ? null : new BigDecimal(rt90),
                null, "definitiva", "non archiviata");
    }

    private static List<Principale_Versamenti.Riga> righe(Principale_Versamenti.Dati d, LocalDate oggi) {
        return Principale_Versamenti.Calcola(d, List.of(), oggi);
    }

    private static void uguali(String atteso, BigDecimal trovato) {
        assertEquals(0, new BigDecimal(atteso).compareTo(trovato), "atteso " + atteso + " ma è " + trovato);
    }

    @Test
    void neiTerminiIlModelloPortaISoliTributiUnoPerScadenza() {
        LocalDate giorno = LocalDate.of(2026, 6, 1);
        var prep = Principale_Versamenti.PreparaModelli(righe(dati("500", "123"), giorno), giorno, false);
        //30/06/2026: 1715, 1727 e 1728. 30/11/2026: 1729
        assertEquals(2, prep.modelli().size());
        assertFalse(prep.modelli().get(0).ravvedimento());
        assertEquals(LocalDate.of(2026, 6, 30), prep.modelli().get(0).scadenza());
        assertEquals(3, prep.modelli().get(0).righiF24().size());
        assertEquals(1, prep.modelli().get(1).righiF24().size());
        assertTrue(prep.escluse().isEmpty());
        uguali("823", prep.modelli().get(0).totale());
    }

    @Test
    void entroTrentaGiorniDopoLaScadenzaSiVersaConLaMaggiorazioneDelloZeroVirgolaQuaranta() {
        LocalDate giorno = LocalDate.of(2026, 7, 10);   // dopo il 30 giugno, entro il 30 luglio
        var prep = Principale_Versamenti.PreparaModelli(righe(dati("500", "5000"), giorno), giorno, false);
        //Saldo e primo acconto con la proroga: 30/06, tutti i tributi maggiorati nello stesso rigo, nessuna sanzione. Il 1729 di novembre no
        assertEquals(2, prep.modelli().size());
        var proroga = prep.modelli().get(0);
        assertTrue(proroga.maggiorazione());
        assertFalse(proroga.ravvedimento());
        assertEquals(List.of("1715", "1727", "1728"), proroga.righiF24().stream().map(Principale_Versamenti.RigoF24::codice).toList());
        uguali("5020.00", proroga.righiF24().get(0).importo());   // 5000 x 1,004
        uguali("502.00", proroga.righiF24().get(1).importo());    // 500 x 1,004
        uguali("200.80", proroga.righiF24().get(2).importo());    // 200 x 1,004
        uguali("5722.80", proroga.totale());
        assertEquals(0, proroga.calcoli().size(), "non c'è ravvedimento");
        assertEquals(LocalDate.of(2026, 7, 30), proroga.righe().get(0).scadenzaLunga());
        //Il 1729 non ha la proroga: resta nei termini, senza maggiorazione
        var novembre = prep.modelli().get(1);
        assertFalse(novembre.maggiorazione());
        uguali("300.00", novembre.righiF24().get(0).importo());
    }

    @Test
    void senzaNessunVersamentoIlRavvedimentoParteDallaScadenzaOrdinariaSenzaMaggiorazione() {
        LocalDate giorno = LocalDate.of(2026, 8, 10);   // 41 giorni dopo il 30 giugno, 11 dopo il 30 luglio
        var prep = Principale_Versamenti.PreparaModelli(righe(dati("500", "5000"), giorno), giorno, false);
        //Non si è versato niente: vale la data naturale di scadenza (Circolare 27/E del 2013). Anno 2025: 1715 da 5000 e 1727 da 500.
        //Sanzione 5000 / 72 = 69,44 e 500 / 72 = 6,94, interessi all'1,6% per 41 giorni 8,99 e 0,90.
        //Il 1728 (anno 2026, 200) ha interessi di 0,36 euro: sotto il minimo, non entra. Il 1729 è nei termini
        assertEquals(2, prep.modelli().size());
        var rav = prep.modelli().get(0);
        assertTrue(rav.ravvedimento());
        assertFalse(rav.maggiorazione());
        assertEquals(LocalDate.of(2026, 6, 30), rav.scadenza(), "il ritardo si conta dalla scadenza ordinaria");
        assertEquals(List.of("1715", "1727", "8945", "1945"), rav.righiF24().stream().map(Principale_Versamenti.RigoF24::codice).toList());
        uguali("5000.00", rav.righiF24().get(0).importo());
        uguali("500.00", rav.righiF24().get(1).importo());
        uguali("76.38", rav.sanzione());
        uguali("9.89", rav.interessi());
        uguali("5586.27", rav.totale());
        assertEquals(2025, rav.righiF24().get(2).annoRiferimento(), "sanzione e interessi hanno l'anno d'imposta del tributo");
        assertEquals("", rav.righiF24().get(2).rateazione());
        assertEquals(1, prep.escluse().size());
        assertEquals("1728", prep.escluse().get(0).riga().voce().codice);
        assertTrue(prep.escluse().get(0).motivo().contains("1,03"), prep.escluse().get(0).motivo());
        assertFalse(prep.modelli().get(1).ravvedimento());
    }

    /** L'esempio della Circolare 27/E del 2013, con i suoi importi: 400 euro dovuti, 100,40 versati nel termine lungo, restano 301,20. */
    @Test
    void chiVersaUnaParteNelTermineLungoContaIlRitardoDaLiSullaSommaMaggiorata() {
        LocalDate giorno = LocalDate.of(2026, 8, 10);
        var versato = new Principale_Versamenti.Versamento(1, "1715", 2025, LocalDate.of(2026, 7, 20), new BigDecimal("100.40"), "", 0, new BigDecimal("0.40"));
        var prep = Principale_Versamenti.PreparaModelli(Principale_Versamenti.Calcola(dati(null, "400"), List.of(versato), giorno), giorno, true);
        var rav = prep.modelli().get(0);
        assertTrue(rav.ravvedimento() && rav.maggiorazione());
        assertEquals(LocalDate.of(2026, 7, 30), rav.scadenza());
        uguali("301.20", rav.righiF24().get(0).importo());
        uguali("2.76", rav.sanzione());    // 301,20 x 11 / 1200
        uguali("0.15", rav.interessi());   // 301,20 x 1,6 x 11 / 36500
    }

    @Test
    void chiVersaUnaParteEntroLaScadenzaOrdinariaContaIlRitardoDaLiSenzaMaggiorazione() {
        LocalDate giorno = LocalDate.of(2026, 8, 10);
        var versato = new Principale_Versamenti.Versamento(1, "1715", 2025, LocalDate.of(2026, 6, 30), new BigDecimal("100"), "", 0);
        var prep = Principale_Versamenti.PreparaModelli(Principale_Versamenti.Calcola(dati(null, "400"), List.of(versato), giorno), giorno, true);
        var rav = prep.modelli().get(0);
        assertFalse(rav.maggiorazione());
        assertEquals(LocalDate.of(2026, 6, 30), rav.scadenza());
        uguali("300.00", rav.righiF24().get(0).importo());
        uguali("4.17", rav.sanzione());    // 300 / 72
    }

    @Test
    void seIlPdfNonRiesceIlFileCheCEraRestaComEra() throws Exception {
        File dest = tempDir.resolve("esistente.pdf").toFile();
        java.nio.file.Files.writeString(dest.toPath(), "il modello di prima");
        var troppoLungo = new Principale_F24Pdf.Contribuente("", "Prova", "Prova", null, "", "", "", "", "", "Via di una strada dal nome lunghissimo ".repeat(6));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Principale_F24Pdf.Scrivi(MODULO, dest, troppoLungo,
                List.of(new Principale_Versamenti.RigoF24("1715", "", 2025, new BigDecimal("100"), ""))));
        assertTrue(e.getMessage().contains("L'indirizzo"), e.getMessage());
        assertFalse(e.getMessage().contains("lunghissimo"), "il messaggio non porta il dato dell'utente");
        assertEquals("il modello di prima", java.nio.file.Files.readString(dest.toPath()));
        try (var s = java.nio.file.Files.list(tempDir)) {
            assertTrue(s.noneMatch(p -> p.getFileName().toString().endsWith(".tmp")), "nessun file provvisorio rimasto");
        }
    }

    @Test
    void conLaCasellaDelSottoMinimoEntraAncheIlRigoPiccolo() {
        LocalDate giorno = LocalDate.of(2026, 8, 10);
        var prep = Principale_Versamenti.PreparaModelli(righe(dati("500", "5000"), giorno), giorno, true);
        //tre modelli: anno 2025, anno 2026 (il 1728) e novembre
        assertEquals(3, prep.modelli().size());
        var rav2026 = prep.modelli().get(1);
        assertTrue(rav2026.ravvedimento());
        assertEquals(List.of("1728", "8945", "1945"), rav2026.righiF24().stream().map(Principale_Versamenti.RigoF24::codice).toList());
        uguali("200.00", rav2026.righiF24().get(0).importo());
        uguali("2.78", rav2026.sanzione());   // 200 / 72
        uguali("0.36", rav2026.interessi());  // 200 x 1,6 x 41 / 36500
        assertTrue(prep.escluse().isEmpty());
    }

    @Test
    void ilSecondoAccontoDiNovembreNonHaProrogaEIlRavvedimentoPartDallaScadenza() {
        LocalDate giorno = LocalDate.of(2026, 12, 17);   // 17 giorni dopo il 30 novembre
        var prep = Principale_Versamenti.PreparaModelli(righe(dati("500", null), giorno), giorno, true);
        var rav = prep.modelli().stream().filter(m -> m.righe().get(0).voce() == Principale_Versamenti.Voce.SECONDO_ACCONTO).findFirst().orElseThrow();
        assertTrue(rav.ravvedimento());
        assertFalse(rav.maggiorazione());
        assertEquals(LocalDate.of(2026, 11, 30), rav.scadenza());
        uguali("300.00", rav.righiF24().get(0).importo());   // nessuna maggiorazione
        uguali("3.75", rav.sanzione());                       // 300 / 80
        uguali("0.22", rav.interessi());                      // 300 x 1,6 x 17 / 36500
        uguali("303.97", rav.totale());
    }

    @Test
    void sanzioneESoloInteressiSottoMinimoEscludonoTuttoIlModello() {
        LocalDate giorno = LocalDate.of(2026, 8, 10);
        //un solo tributo di 123 euro: sanzione 1,71, interessi 0,22
        var prep = Principale_Versamenti.PreparaModelli(righe(dati(null, "123"), giorno), giorno, false);
        assertTrue(prep.modelli().isEmpty());
        assertTrue(prep.escluse().stream().anyMatch(e -> e.riga().voce().codice.equals("1715") && e.motivo().contains("Gli interessi")), prep.escluse().toString());
    }

    @Test
    void unTributoInRitardoSenzaTassoLegaleNonSiPreparaEDiceIlMotivo() {
        //il tasso legale è noto fino al 2027: un versamento del 2028 non si calcola
        LocalDate giorno = LocalDate.of(2028, 2, 1);
        var prep = Principale_Versamenti.PreparaModelli(righe(dati("500", "5000"), giorno), giorno, true);
        assertTrue(prep.modelli().isEmpty());
        assertTrue(prep.escluse().stream().anyMatch(e -> e.motivo().contains("2028")), prep.escluse().toString());
    }

    @Test
    void ilModelloInRitardoSiScriveSulModulo() throws Exception {
        LocalDate giorno = LocalDate.of(2026, 8, 10);
        var prep = Principale_Versamenti.PreparaModelli(righe(dati("500", "5000"), giorno), giorno, false);
        var rav = prep.modelli().get(0);
        File dest = tempDir.resolve("rav.pdf").toFile();
        Principale_F24Pdf.Scrivi(MODULO, dest, CONTRIBUENTE, rav.righiF24());
        String t = testo(dest, 1);
        assertTrue(t.contains("1715") && t.contains("1727") && t.contains("8945") && t.contains("1945"), t);
        assertTrue(t.contains("5586"), t);
    }

    @Test
    void ilModelloConLaMaggiorazioneSiScriveSulModulo() throws Exception {
        LocalDate giorno = LocalDate.of(2026, 7, 10);
        var prep = Principale_Versamenti.PreparaModelli(righe(dati("500", "5000"), giorno), giorno, false);
        File dest = tempDir.resolve("proroga.pdf").toFile();
        Principale_F24Pdf.Scrivi(MODULO, dest, CONTRIBUENTE, prep.modelli().get(0).righiF24());
        String t = testo(dest, 1);
        assertTrue(t.contains("5020") && t.contains("502") && t.contains("5722"), t);
        assertFalse(t.contains("8945"), "nessuna sanzione nella proroga");
    }

    @Test
    void ilMotivoDiUnDaDefinireIncludeLaNota() {
        LocalDate giorno = LocalDate.of(2026, 6, 1);
        var prep = Principale_Versamenti.PreparaModelli(righe(dati(null, null), giorno), giorno, false);
        assertTrue(prep.modelli().isEmpty());
        assertTrue(prep.escluse().stream().anyMatch(e -> e.motivo().contains("W/RW")), prep.escluse().toString());
    }

    @Test
    void gliAccontiVersatiSiArrotondanoAllUnitaPerIlSaldo() {
        //103,20 + 154,79 = 257,99 che in dichiarazione è 258: il saldo di RW8 colonna 5 non ha centesimi
        var pagamenti = List.of(
                new Principale_Versamenti.Versamento(1, "1728", 2025, LocalDate.of(2025, 6, 30), new BigDecimal("103.20"), "", 0),
                new Principale_Versamenti.Versamento(2, "1729", 2025, LocalDate.of(2025, 11, 30), new BigDecimal("154.79"), "", 0));
        var righe = Principale_Versamenti.Calcola(dati("500", null), pagamenti, LocalDate.of(2026, 6, 1));
        var saldo = righe.stream().filter(r -> r.voce() == Principale_Versamenti.Voce.SALDO_RW).findFirst().orElseThrow();
        uguali("242", saldo.dovuto());
    }
}
