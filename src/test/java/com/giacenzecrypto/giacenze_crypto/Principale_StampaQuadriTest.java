package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import java.io.File;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * La fotografia dei quadri va e torna dal testo JSON senza perdere niente, e dai due lati escono gli stessi PDF ({@link FotografiaQuadri},
 * {@link Principale_StampaQuadri}, 23/12/2026). Dati inventati.
 */
class Principale_StampaQuadriTest {

    @TempDir
    Path dir;

    private static final Principale_StampaQuadri.Righi SENZA_RIGHI = new Principale_StampaQuadri.Righi(null, null, null, List.of(), "");

    private static FotografiaQuadri.RigoRw cripto(int n, String iniziale, String finale, String giorni, boolean bollo, String periodo) {
        return new FotografiaQuadri.RigoRw("Wallet 0" + n + " ( Portafoglio " + n + " )", "CRYPTO", iniziale, finale, giorni, n == 2, "12.60", bollo, "", periodo, false, null);
    }

    private static FotografiaQuadri.RigoRw fiat(String nome, String stato, String codice, boolean dovuta, String ivafe) {
        return new FotografiaQuadri.RigoRw(nome, "FIAT", "0.40", "2500.70", "100", false, "0.00", false, stato, "", false,
                codice == null ? null : new FotografiaQuadri.Fiat(codice, dovuta, ivafe));
    }

    /** Sei righi cripto da stampare e uno a zero, tre di liquidità e uno codice 9. */
    private static FotografiaQuadri.Rw rw(int anno) {
        List<FotografiaQuadri.RigoRw> r = new ArrayList<>();
        for (int n = 1; n <= 5; n++) r.add(cripto(n, "10" + n + "1.49", "20" + n + "1.50", "366", false, ""));
        r.add(cripto(6, "0", "0", "365", false, ""));
        r.add(cripto(7, "1071.20", "2071.20", "120.4", true, "dal 01/01 al 30/06"));
        r.add(fiat("Wallet 02 ( Portafoglio 2 )", "067", "1", true, "34.20"));
        r.add(fiat("Wallet 03 ( Portafoglio 3 )", "", "14", false, "0"));
        r.add(fiat("Wallet 04 ( Portafoglio 4 )", "067", null, false, null));
        r.add(new FotografiaQuadri.RigoRw("Wallet 05 ( Portafoglio 5 )", Principale.NATURA_DERIVATI, "7777", "8888", "365", false, "17.77", false, "067", "", true, null));
        return new FotografiaQuadri.Rw(anno, r, true, "<html>Avviso di prova sui derivati</html>", List.of("<html>Prima opzione di prova</html>", "<html>Seconda opzione di prova</html>"),
                "<html>Righi codice nove di prova</html>");
    }

    private static FotografiaQuadri.Rt rt(int anno) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = anno + "0301100000_OKX_001_001_DC";
        v[1] = anno + "-03-01 10:00";
        v[3] = "OKX";
        v[Derivati.CAMPO] = Derivati.PNL;
        v[Derivati.CAMPO_RISULTATO] = "-1412.30";
        return new FotografiaQuadri.Rt(anno, "12345", "2345", true, "", Principale_RT_Derivati.Calcola(String.valueOf(anno), List.<String[]>of(v)),
                "<html>Nota derivati del T</html>", "<html>Nota derivati del RT</html>", List.of("<html>Opzione «di prova» con à è → e 'apici'</html>"));
    }

    /** Il testo delle pagine su una riga sola, senza la copertina che porta data e ora. */
    private static List<String> pagine(File f) throws Exception {
        PdfReader r = new PdfReader(Files.readAllBytes(f.toPath()));
        List<String> out = new ArrayList<>();
        PdfTextExtractor ex = new PdfTextExtractor(r);
        for (int p = 2; p <= r.getNumberOfPages(); p++) out.add(ex.getTextFromPage(p).replaceAll("\\s+", " "));
        r.close();
        return out;
    }

    private List<String> stampa(FotografiaQuadri.Rw f, Principale_StampaQuadri.Righi righi, boolean w) throws Exception {
        File pdf = dir.resolve("rw.pdf").toFile();
        Principale_StampaQuadri.ScriviRW(pdf.getPath(), f, righi, w);
        return pagine(pdf);
    }

    private List<String> stampa(FotografiaQuadri.Rt f, Principale_StampaQuadri.Righi righi, boolean t) throws Exception {
        File pdf = dir.resolve("rt.pdf").toFile();
        Principale_StampaQuadri.ScriviRT(pdf.getPath(), f, righi, t);
        return pagine(pdf);
    }

    @Test
    void laFotografiaVaETornaSenzaPerdereNiente() {
        assertEquals(rw(2025), FotografiaQuadri.Rw.Da(rw(2025).Json()));
        FotografiaQuadri.Rt prima = rt(2025), dopo = FotografiaQuadri.Rt.Da(prima.Json());
        assertEquals(prima.Json(), dopo.Json());
        assertTrue(dopo.derivati().presente(), "le voci non ci sono, ma l'anno ha comunque derivati");
        assertEquals(prima.derivati().risultato(), dopo.derivati().risultato());
        assertEquals(prima.derivati().colonna2(), dopo.derivati().colonna2());
    }

    @Test
    void dallaFotografiaRilettaEsconoGliStessiPdf() throws Exception {
        for (int anno = 2022; anno <= 2025; anno++) {
            for (boolean primo : new boolean[]{true, false}) {
                if (anno >= 2023) assertEquals(stampa(rw(anno), SENZA_RIGHI, primo), stampa(FotografiaQuadri.Rw.Da(rw(anno).Json()), SENZA_RIGHI, primo), "W/RW " + anno);
                assertEquals(stampa(rt(anno), SENZA_RIGHI, primo), stampa(FotografiaQuadri.Rt.Da(rt(anno).Json()), SENZA_RIGHI, primo), "T/RT " + anno);
            }
        }
    }

    @Test
    void unTestoCheNonEUnaFotografiaDiQuelQuadroNonSiStampa() {
        for (String s : new String[]{"", "non è json", "{}", rt(2025).Json(), rw(2025).Json().replace("\"formato\": 1", "\"formato\": 99"), "{\"formato\":1,\"quadro\":\"RW\"}"}) {
            assertThrows(IllegalArgumentException.class, () -> FotografiaQuadri.Rw.Da(s), s);
        }
        assertThrows(IllegalArgumentException.class, () -> FotografiaQuadri.Rt.Da(rw(2025).Json()));
        assertThrows(IllegalArgumentException.class, () -> FotografiaQuadri.Rt.Da("{\"formato\":1,\"quadro\":\"RT\",\"anno\":2025}"));
    }

    @Test
    void iRighiCriptoELaLiquiditaStannoInFogliDiversiConLaNumerazioneCheProsegue() throws Exception {
        for (boolean w : new boolean[]{true, false}) {
            String quadro = w ? "W" : "RW";
            List<String> p = stampa(rw(2025), SENZA_RIGHI, w);
            assertTrue(p.get(0).contains("Avviso di prova"), p.get(0));
            //sei righi cripto: cinque sul primo foglio, uno sul secondo. Il rigo a zero e il codice 9 non ci sono
            assertTrue(p.get(1).contains("QUADRO " + quadro + " - cripto-attività - anno 2025 - Foglio 1") && p.get(1).contains("Portafoglio 5"), p.get(1));
            assertTrue(p.get(1).contains(w ? "Ci sono degli errori da correggere" : "Errori da correggere!"), p.get(1));
            assertTrue(p.get(2).contains("Foglio 2") && p.get(2).contains("Portafoglio 7") && p.get(2).contains("dal 01/01 al 30/06"), p.get(2));
            String tutto = String.join("\n", p);
            assertFalse(tutto.contains("Portafoglio 6") || tutto.contains("7.777") || tutto.contains("7777"), tutto);
            //366 giorni diventano 365, e con il bollo pagato i giorni non sono un valore del rigo
            assertTrue(p.get(1).contains("365") && !p.get(1).contains("366"), p.get(1));
            assertEquals(!w, p.get(2).contains("(120)*"), p.get(2));
            List<String> liquidita = p.stream().filter(x -> x.contains("Quadro " + quadro + " - liquidità (FIAT) - anno 2025 - Foglio 3")).toList();
            assertEquals(1, liquidita.size(), tutto);
            assertTrue(liquidita.get(0).contains(w ? "conto corrente estero (IVAFE 34.20 EUR" : "conto corrente estero"), liquidita.get(0));
            if (w) assertTrue(liquidita.get(0).contains("W7") && liquidita.get(0).contains("W9"), liquidita.get(0));
            //le opzioni nell'ordine della fotografia, poi la liquidità, in fondo il codice 9
            int prima = tutto.indexOf("Prima opzione di prova"), seconda = tutto.indexOf("Seconda opzione di prova"), codice9 = tutto.indexOf("Righi codice nove di prova");
            assertTrue(prima > 0 && prima < seconda && seconda < tutto.indexOf("Foglio 3") && tutto.indexOf("Foglio 3") < codice9, prima + " " + seconda + " " + codice9);
        }
    }

    @Test
    void leCoseCheMancanoFannoUscireLaScritta() throws Exception {
        Principale_StampaQuadri.Righi manca = SENZA_RIGHI.ConErrori(true);
        assertEquals(List.of(Principale_Dichiarazioni.MANCA_ERRORI), manca.manca());
        assertEquals(List.of(), SENZA_RIGHI.ConErrori(false).manca());
        for (boolean primo : new boolean[]{true, false}) {
            for (String p : stampa(rt(2025), manca, primo)) assertTrue(p.contains("INCOMPLETA"), p);
            for (String p : stampa(rw(2025), manca, primo)) assertTrue(p.contains("INCOMPLETA"), p);
            for (String p : stampa(rt(2025), SENZA_RIGHI, primo)) assertFalse(p.contains("INCOMPLETA"), p);
        }
    }

    @Test
    void iRighiDiUnAltroAnnoNonSiStampano() throws Exception {
        BigDecimal[] c = new BigDecimal[7];
        c[1] = new BigDecimal("987654");
        for (int i = 2; i <= 6; i++) c[i] = new BigDecimal("98765" + i);
        Principale_StampaQuadri.Righi r = new Principale_StampaQuadri.Righi(null, new Principale_RighiStampa.Rw8(2024, c, List.of("nota di un altro anno"), 6), null, List.of(), "");
        for (boolean w : new boolean[]{true, false}) {
            String t = String.join("\n", stampa(rw(2025), r, w));
            assertFalse(t.contains("987.65") || t.contains("98765") || t.contains("nota di un altro anno"), t);
        }
    }
}
