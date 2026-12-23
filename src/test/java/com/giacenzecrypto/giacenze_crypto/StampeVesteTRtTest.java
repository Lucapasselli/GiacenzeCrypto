package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * La veste grafica dei report sui moduli T e RT e la copertina con un titolo lungo ({@link Stampe}, 22/12/2026). Dati inventati. Le
 * posizioni sono state controllate a vista sui PDF generati.
 */
class StampeVesteTRtTest {

    @TempDir
    Path dir;

    private static final String ERRORI = """
            ATTENZIONE : Sono presenti movimenti non classificati.
            Affinchè il dato sia affidabile è necessario correggere.
            ATTENZIONE : nell'anno ci sono movimenti su derivati.
            ATTENZIONE : ultima riga di prova.
            """;

    private static String[] mov(String data, String ris) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = data.replace("-", "") + "100000_OKX_001_001_DC";
        v[1] = data + " 10:00";
        v[3] = "OKX";
        v[Derivati.CAMPO] = Derivati.PNL;
        v[Derivati.CAMPO_RISULTATO] = ris;
        return v;
    }

    private static List<String> pagine(File f) throws Exception {
        PdfReader r = new PdfReader(Files.readAllBytes(f.toPath()));
        List<String> out = new ArrayList<>();
        PdfTextExtractor ex = new PdfTextExtractor(r);
        for (int p = 1; p <= r.getNumberOfPages(); p++) out.add(ex.getTextFromPage(p));
        r.close();
        return out;
    }

    /** Un report di prova con la copertina, tutti i moduli dell'anno e una pagina di note più lunga di una pagina. */
    private File report(String anno, boolean quadroT) throws Exception {
        Principale_RT_Derivati.Esito d = Principale_RT_Derivati.Calcola(anno, List.of(mov(anno + "-03-01", "1385.00"), mov(anno + "-03-02", "-1412.00")));
        String quadro = quadroT ? "T" : "RT";
        String cartella = System.getProperty("stampe.cartella");
        File f = (cartella == null ? dir : Path.of(cartella)).resolve(quadro + "_" + anno + ".pdf").toFile();
        Stampe s = new Stampe(f.getPath());
        s.AttivaVesteGrafica("QUADRO " + quadro, anno);
        s.ApriDocumento();
        s.AggiungiCopertina("Quadro " + quadro, "Cripto-attività", anno, "01/01/2027 10:00");
        s.NuovaPagina();
        s.ContestoPagina("Modulo", true);
        String i = "Immagini/Quadro" + quadro + "_";
        if (quadroT) {
            if (!anno.equals("2022")) {
                s.AggiungiTSezioneII(i + (anno.equals("2024") ? "2024_1.pdf" : "2025_1.pdf"), d, "");
                s.NuovaPagina();
            }
            if (anno.equals("2025")) s.AggiungiT2025(i + "2025.pdf", "12345", "2345", ERRORI, anno);
            else s.AggiungiT(i + "2024.jpg", "12345", "2345", ERRORI, anno);
        } else if (anno.equals("2023")) {
            s.AggiungiRT2023(i + "2023.pdf", "12345", "2345", ERRORI, anno, d);
        } else if (anno.equals("2025")) {
            s.AggiungiRT2025(i + "2025.pdf", "12345", "2345", ERRORI, anno, d);
        } else {
            s.AggiungiRT(i + "2024.jpg", "12345", "2345", ERRORI, anno, d);
        }
        if (!quadroT && Integer.parseInt(anno) >= 2024) {
            s.NuovaPagina();
            s.AggiungiRT2025p2(i + anno + "_2.pdf", "12345", "2345", ERRORI, anno, d);
        }
        s.NuovaPaginaTesto("Note di compilazione - anno " + anno, "Note di compilazione", "Quadro " + quadro + " - anno d'imposta " + anno);
        StringBuilder note = new StringBuilder("<html><font size=\"2\" face=\"Courier New,Courier, mono\">");
        for (int n = 1; n <= 70; n++) note.append("Riga di nota numero ").append(n).append("<br>");
        s.AggiungiHtml(note.append("</font></html>").toString());
        s.NuovaPagina();
        s.ContestoPagina("Quadro RX", false);
        s.AggiungiRT2025p2("Immagini/QuadroRT_2025_2.pdf", "1000", "3000", "", "2025", null);
        assertTrue(s.ScriviPDF(false));
        return f;
    }

    @Test
    void iModuliConLaVesteHannoTestataValoriETutteLeSegnalazioni() throws Exception {
        for (boolean t : new boolean[]{false, true}) {
            for (String anno : new String[]{"2022", "2023", "2024", "2025"}) {
                if (t && anno.equals("2023")) continue;
                List<String> p = pagine(report(anno, t));
                String chi = (t ? "T " : "RT ") + anno;
                assertTrue(p.get(0).contains("Quadro " + (t ? "T" : "RT")) && p.get(0).contains("REPORT PER LA COMPILAZIONE"), chi + "\n" + p.get(0));
                //copertina, uno o due fogli del modulo, due pagine di note, un modulo: una pagina in più vuol dire che il modulo è scivolato
                boolean dueFogli = Integer.parseInt(anno) >= 2024;
                assertEquals(dueFogli ? 6 : 5, p.size(), chi);
                String modulo = p.get(t && dueFogli ? 2 : 1);
                assertTrue(modulo.contains("12.345") && modulo.contains("2.345"), chi + ": i valori non sono sul modulo\n" + modulo);
                //ColumnText scarta in silenzio le righe che non entrano nel riquadro
                assertTrue(modulo.contains("ATTENZIONE : ultima riga di prova."), chi + ": manca una segnalazione\n" + modulo);
                assertTrue(p.get(1).contains("GIACENZE CRYPTO") && p.get(1).contains("Pagina 2"), chi + ": manca la cornice\n" + p.get(1));
            }
        }
    }

    @Test
    void laPaginaRxHaLaTestataETutteLeSpiegazioni() throws Exception {
        java.math.BigDecimal[] x21 = {null, new java.math.BigDecimal("2101"), null, null, null, null}, vuoto = new java.math.BigDecimal[6];
        List<String> note = List.of("Quadro RX: colonna 1 e 2 dai righi del quadro, colonna 4 dal rimborso scritto nel programma, colonna 5 il credito meno il rimborso."
                + " La colonna 3 (eccedenza di versamento a saldo) il programma non la compila: un versamento in più del dovuto va riscontrato, perché la"
                + " maggiorazione dello 0,40%, la sanzione e gli interessi non sono eccedenze.", "Seconda spiegazione di prova con le colonne 1, 3 e 4.");
        for (int anno = 2023; anno <= 2025; anno++) {
            String cartella = System.getProperty("stampe.cartella");
            File f = (cartella == null ? dir : Path.of(cartella)).resolve("RX_" + anno + ".pdf").toFile();
            Stampe s = new Stampe(f.getPath());
            s.AttivaVesteGrafica("QUADRO RT", String.valueOf(anno));
            s.ApriDocumento();
            s.ContestoPagina("Quadro RX - anno " + anno, false);
            s.AggiungiRX("Immagini/" + Principale_RighiStampa.ModuloRx(anno), new Principale_RighiStampa.Rx(anno, vuoto, x21, vuoto, note), note);
            assertTrue(s.ScriviPDF(false));
            List<String> p = pagine(f);
            assertEquals(1, p.size(), anno + "");
            for (String t : new String[]{"GIACENZE CRYPTO", "2.101", "interessi non sono eccedenze", "Seconda spiegazione di prova con le colonne 1, 3 e 4."}) {
                assertTrue(p.get(0).replaceAll("\\s+", " ").contains(t), anno + " " + t + "\n" + p.get(0));
            }
        }
    }

    @Test
    void leNoteLunghePassanoAllaPaginaDopoConLaTestataEIModuliDopoTornanoAlLoroPosto() throws Exception {
        List<String> p = pagine(report("2023", false));
        //copertina, modulo, note su due pagine, modulo
        assertEquals(5, p.size());
        assertTrue(p.get(2).contains("Riga di nota numero 1") && p.get(3).contains("Riga di nota numero 70"));
        assertTrue(p.get(3).contains("Note di compilazione - anno 2023"), "la testata continua sulla seconda pagina di note");
        assertTrue(p.get(4).contains("2.000"));
        //i margini tornano quelli dei moduli, da cui dipendono le posizioni dei valori
        assertEquals(36f, Stampe.doc.leftMargin());
        assertEquals(36f, Stampe.doc.topMargin());
        assertEquals(36f, Stampe.doc.bottomMargin());
    }

    @Test
    void ilTitoloLungoDellaCopertinaStaNellaPagina() throws Exception {
        Stampe.CaricaFont();
        float utile = 595 - 140;
        List<String> righe = Stampe.SuRighe("Riepilogo per la compilazione", Stampe.bfBold, 40, utile);
        assertEquals(List.of("Riepilogo per la", "compilazione"), righe);
        for (String r : righe) assertTrue(Stampe.bfBold.getWidthPoint(r, 40) <= utile, r);
        assertEquals(1, Stampe.SuRighe("Quadro FC2", Stampe.bfBold, 40, utile).size(), "i titoli dei quadri restano su una riga");
        for (String s : new String[]{"Dichiarazione delle cripto-attività", "Modello 730 - cripto-attività", "Cripto-attività"}) {
            float corpo = Stampe.CorpoPerLarghezza(s, Stampe.bfRegular, 24, 12, utile);
            assertTrue(Stampe.bfRegular.getWidthPoint(s, corpo) <= utile && corpo >= 18, s + " " + corpo);
        }
        assertEquals(24f, Stampe.CorpoPerLarghezza("Cripto-attività", Stampe.bfRegular, 24, 12, utile));
        File f = dir.resolve("riepilogo.pdf").toFile();
        Stampe s = new Stampe(f.getPath());
        s.AttivaVesteProspetto("RIEPILOGO", "Anno 2025");
        s.ApriDocumento();
        s.AggiungiCopertina("Riepilogo per la compilazione", "Dichiarazione delle cripto-attività", "Anno d'imposta", "2025", "01/01/2027 10:00");
        assertTrue(s.ScriviPDF(false));
        String t = pagine(f).get(0);
        assertTrue(t.contains("Riepilogo per la compilazione - Dichiarazione delle cripto-attività"), t);
        assertFalse(t.contains("Report Riepilogo"), t);
    }
}
