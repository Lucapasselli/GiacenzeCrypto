package com.giacenzecrypto.giacenze_crypto;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import java.io.File;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/**
 * La soglia dei 2.000 euro nel PDF del quadro RT (19/12/2026): per il 2023 e il 2024 il risultato delle cripto stampato nei righi RT33 e
 * RT94 (2023) e RT105 colonna 5 (2024) è solo la parte oltre la soglia, con la regola della scheda Riporti. Numeri inventati e scelti perché
 * le cifre non compaiano per caso nel testo del modulo.
 */
class StampeSogliaRtTest {

    @TempDir
    Path dir;

    private static BigDecimal d(String s) {
        return new BigDecimal(s);
    }

    private static String testo(File f) throws Exception {
        PdfReader r = new PdfReader(Files.readAllBytes(f.toPath()));
        StringBuilder sb = new StringBuilder();
        PdfTextExtractor ex = new PdfTextExtractor(r);
        for (int p = 1; p <= r.getNumberOfPages(); p++) sb.append(ex.getTextFromPage(p)).append('\n');
        r.close();
        return sb.toString();
    }

    private String rt2023(String vendite, String costo) throws Exception {
        File f = dir.resolve("RT_2023_" + vendite + "_" + costo + ".pdf").toFile();
        Stampe s = new Stampe(f.getPath());
        s.ApriDocumento();
        s.AggiungiRT2023("Immagini/QuadroRT_2023.pdf", vendite, costo, "", "2023", null);
        s.ScriviPDF(false);
        return testo(f);
    }

    private String rt2024p2(String vendite, String costo, String anno) throws Exception {
        File f = dir.resolve("RT_" + anno + "_p2_" + vendite + "_" + costo + ".pdf").toFile();
        Stampe s = new Stampe(f.getPath());
        s.ApriDocumento();
        s.AggiungiRT2025p2("Immagini/" + (anno.equals("2024") ? "QuadroRT_2024_2.pdf" : "QuadroRT_2025_2.pdf"), vendite, costo, "", anno, null);
        s.ScriviPDF(false);
        return testo(f);
    }

    @Test
    void laRegolaDelRisultatoStampatoEQuellaDellaScheda() {
        //2024: 2.500 di plusvalenza, 500 oltre la soglia. 1.500 di plusvalenza, sotto soglia, niente
        assertEquals(0, d("500").compareTo(Principale_Riporti.RisultatoStampato(2024, d("2500"))));
        assertEquals(0, d("0").compareTo(Principale_Riporti.RisultatoStampato(2024, d("1500"))));
        assertEquals(0, d("0").compareTo(Principale_Riporti.RisultatoStampato(2024, d("2000"))));
        assertEquals(0, d("1").compareTo(Principale_Riporti.RisultatoStampato(2023, d("2001"))));
        //perdite: 2.500 di perdita, 500 riportabili, come la scheda
        assertEquals(0, d("-500").compareTo(Principale_Riporti.RisultatoStampato(2024, d("-2500"))));
        assertEquals(0, d("0").compareTo(Principale_Riporti.RisultatoStampato(2023, d("-1500"))));
        assertEquals(0, Principale_Riporti.Riportabile(Principale_Riporti.Gruppo.CRIPTO, 2024, d("-2500")).compareTo(
                Principale_Riporti.RisultatoStampato(2024, d("-2500")).negate()), "una regola sola");
        //gli altri anni non cambiano
        assertEquals(0, d("2500").compareTo(Principale_Riporti.RisultatoStampato(2025, d("2500"))));
        assertEquals(0, d("-1500").compareTo(Principale_Riporti.RisultatoStampato(2025, d("-1500"))));
        assertEquals(0, d("1500").compareTo(Principale_Riporti.RisultatoStampato(2022, d("1500"))));
        assertNull(Principale_Riporti.RisultatoStampato(2024, null));
        assertTrue(Principale_Riporti.AnnoConSoglia(2023) && Principale_Riporti.AnnoConSoglia(2024));
        assertFalse(Principale_Riporti.AnnoConSoglia(2022) || Principale_Riporti.AnnoConSoglia(2025));
    }

    @Test
    void ilPdf2023StampaSoloLEccedenzaInRt33() throws Exception {
        //9.000 meno 4.223 = 4.777: oltre la soglia 2.777
        String t = rt2023("9000", "4223");
        assertTrue(t.contains("2.777"), t);
        assertFalse(t.contains("4.777"), "la differenza intera non si stampa");
        assertTrue(t.contains("9.000") && t.contains("4.223"), "corrispettivi e costi restano quelli veri");
        //sotto soglia: 5.000 meno 3.888 = 1.112, niente
        String sotto = rt2023("5000", "3888");
        assertFalse(sotto.contains("1.112"), sotto);
        assertTrue(sotto.contains("5.000") && sotto.contains("3.888"));
    }

    @Test
    void ilPdf2023StampaLaPerditaOltreLaSogliaInRt33ERt94() throws Exception {
        //1.000 meno 3.777 = perdita 2.777, riportabili 777
        String t = rt2023("1000", "3777");
        assertTrue(t.contains("777"), t);
        assertFalse(t.contains("2.777"), "la perdita intera non si stampa");
        //perdita sotto soglia: 1.000 meno 2.234 = 1.234, niente
        assertFalse(rt2023("1000", "2234").contains("1.234"));
    }

    @Test
    void ilPdf2024StampaInRt105SoloLaPerditaOltreLaSoglia() throws Exception {
        String t = rt2024p2("1000", "3777", "2024");
        assertTrue(t.contains("777"), t);
        assertFalse(t.contains("2.777"), "la perdita intera non si stampa");
        assertFalse(rt2024p2("1000", "2234", "2024").contains("1.234"), "sotto soglia il rigo resta vuoto");
        //una plusvalenza non scrive niente in RT105
        assertFalse(rt2024p2("9000", "4223", "2024").contains("4.777"));
    }

    @Test
    void ilPdf2025NonCambia() throws Exception {
        //nel 2025 la perdita si stampa per intero
        String t = rt2024p2("1000", "3777", "2025");
        assertTrue(t.contains("2.777"), t);
    }

    @Test
    void laNotaDiSogliaCeSoloNegliAnniConSoglia() {
        String n23 = Principale_Riporti.NotaSogliaPdf(2023);
        assertTrue(n23.contains("RT33") && n23.contains("RT94") && n23.contains("Circolare 30/E") && n23.contains("2.000"), n23);
        String n24 = Principale_Riporti.NotaSogliaPdf(2024);
        assertTrue(n24.contains("RT105") && n24.contains("RT57") && n24.contains("senza la soglia"), n24);
        assertEquals("", Principale_Riporti.NotaSogliaPdf(2022));
        assertEquals("", Principale_Riporti.NotaSogliaPdf(2025));
        assertFalse(n23.contains(";") || n24.contains(";"), "niente punto e virgola nei testi per l'utente");
    }
}
