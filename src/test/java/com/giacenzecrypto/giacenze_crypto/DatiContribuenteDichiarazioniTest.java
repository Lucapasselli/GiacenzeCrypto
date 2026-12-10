package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * L'anagrafica del profilo aperto ({@link ProfiliUtente.DatiContribuente}) nelle dichiarazioni: riga dei documenti, copertina e piede
 * dei PDF, manifest. Dati inventati.
 */
class DatiContribuenteDichiarazioniTest {

    @TempDir
    Path dir;

    private ProfiliUtente.Profilo prima;

    @BeforeEach
    void salva() {
        prima = ProfiliUtente.Aperto();
    }

    @AfterEach
    void ripristina() {
        ProfiliUtente.ImpostaAperto(prima, null);
    }

    private static void conDati(String nome, String cognome, String cf, String note) {
        ProfiliUtente.ImpostaAperto(ProfiliUtente.Aperto().conDati(new ProfiliUtente.DatiContribuente(nome, cognome, cf, note)), null);
    }

    private static String testo(File f) throws Exception {
        PdfReader r = new PdfReader(Files.readAllBytes(f.toPath()));
        StringBuilder sb = new StringBuilder();
        PdfTextExtractor ex = new PdfTextExtractor(r);
        for (int p = 1; p <= r.getNumberOfPages(); p++) {
            sb.append(ex.getTextFromPage(p)).append('\n');
        }
        r.close();
        return sb.toString();
    }

    private File pdf(String nome) throws Exception {
        File f = dir.resolve(nome).toFile();
        Stampe s = new Stampe(f.getPath());
        s.AttivaVesteGrafica("QUADRO RW", "2025");
        s.ApriDocumento();
        s.AggiungiCopertina("Quadro RW", "Cripto-attività", "2025", "01/01/2026 10:00");
        s.NuovaPagina();
        s.ContestoPagina("Quadro RW - anno 2025 - Foglio 1", false);
        s.AggiungiTesto("pagina di prova", 0, 10);
        assertTrue(s.ScriviPDF(false));
        return f;
    }

    @Test
    void laRigaDeiDocumentiHaSoloLeParti() {
        assertEquals("", ProfiliUtente.DatiContribuente.VUOTI.riga());
        assertEquals("", new ProfiliUtente.DatiContribuente("", "", "", "solo note").riga());
        assertEquals("Contribuente: Bianchi Anna - Codice fiscale: ABC123",
                new ProfiliUtente.DatiContribuente("Anna", "Bianchi", "ABC123", "n").riga());
        assertEquals("Codice fiscale: ABC123", new ProfiliUtente.DatiContribuente("", "", "ABC123", "").riga());
        assertEquals("Contribuente: Bianchi", new ProfiliUtente.DatiContribuente("", "Bianchi", "", "").riga());
    }

    @Test
    void copertinaEPiedeDelPdfRiportanoIDati() throws Exception {
        conDati("Anna", "Bianchi", "BNCNNA80A41H501X", "nota riservata");
        String t = testo(pdf("con.pdf"));
        assertTrue(t.contains("Bianchi Anna"), t);
        assertTrue(t.contains("BNCNNA80A41H501X"), t);
        //Copertina (etichetta) e piede (riga completa): il codice fiscale compare in entrambi
        assertTrue(t.contains("Contribuente: Bianchi Anna - Codice fiscale: BNCNNA80A41H501X"), t);
        assertFalse(t.contains("nota riservata"), "le note non vanno mai nelle dichiarazioni");
    }

    @Test
    void senzaDatiIlPdfNonCambia() throws Exception {
        conDati("", "", "", "");
        String t = testo(pdf("senza.pdf"));
        assertFalse(t.contains("Contribuente"), t);
        assertFalse(t.contains("Codice fiscale"), t);
    }

    @Test
    void ilManifestRicordaIDatiEnonCambiaLImpronta() throws Exception {
        Dichiarazioni.Dichiarazione b = new Dichiarazioni.Dichiarazione();
        b.Fam = Dichiarazioni.Famiglia.RW;
        b.Anno = "2025";
        b.Totali.put("Totale", "1");
        conDati("Anna", "Bianchi", "BNCNNA80A41H501X", "");
        org.json.JSONObject j = Dichiarazioni.ManifestAJson(b);
        assertFalse(j.has("contribuente"), "la bozza non ha ancora la fotografia: la scrive Registra");
        b.Contribuente = "Bianchi Anna";
        b.CodiceFiscale = "BNCNNA80A41H501X";
        Dichiarazioni.Dichiarazione letta = Dichiarazioni.JsonAManifest(Dichiarazioni.ManifestAJson(b));
        assertEquals("Bianchi Anna", letta.Contribuente);
        assertEquals("BNCNNA80A41H501X", letta.CodiceFiscale);
        Dichiarazioni.Dichiarazione senza = new Dichiarazioni.Dichiarazione();
        senza.Fam = b.Fam;
        senza.Anno = b.Anno;
        senza.Totali.putAll(b.Totali);
        assertEquals(senza.Impronta(), b.Impronta(), "l'anagrafica non entra nell'impronta");
        assertFalse(Dichiarazioni.ManifestAJson(senza).has("codiceFiscale"));
    }
}
