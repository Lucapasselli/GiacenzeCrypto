package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import java.io.File;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * {@link Principale_RighiStampa}: i righi che i PDF dei quadri e il riepilogo compilano con le risposte, con archivi inventati e senza
 * database. Un valore {@code null} vuol dire casella vuota: zero, oppure un dato che il programma non sa.
 */
class Principale_RighiStampaTest {

    @TempDir
    Path dir;

    private static final LocalDate OGGI = LocalDate.of(2026, 12, 21);
    private final List<Dichiarazioni.Dichiarazione> archivio = new ArrayList<>();
    private final List<Principale_Riporti.Minusvalenza> minus = new ArrayList<>();
    private final Map<String, BigDecimal> dichiarati = new HashMap<>();
    private final List<Principale_Versamenti.Versamento> versamenti = new ArrayList<>();

    private static BigDecimal d(String s) {
        return new BigDecimal(s);
    }

    private Dichiarazioni.Dichiarazione rt(int anno, String netto) {
        Dichiarazioni.Dichiarazione x = new Dichiarazioni.Dichiarazione();
        x.Fam = Dichiarazioni.Famiglia.RT;
        x.Anno = String.valueOf(anno);
        x.Totali.put(Principale_Dichiarazioni.TOT_RT_PLUS, netto);
        x.Creata = anno + 1 + "-05-01 10:00";
        archivio.add(x);
        return x;
    }

    private void rw(int anno, String ic) {
        Dichiarazioni.Dichiarazione x = new Dichiarazioni.Dichiarazione();
        x.Fam = Dichiarazioni.Famiglia.RW;
        x.Anno = String.valueOf(anno);
        x.Totali.put(Principale_Dichiarazioni.TOT_RW_IC, ic);
        x.Creata = anno + 1 + "-05-01 10:00";
        archivio.add(x);
    }

    private void dichiara(String chiave, int anno, String valore) {
        dichiarati.put(chiave + "|" + anno, d(valore));
    }

    private Principale_MieDichiarazioni.Dati dati() {
        return new Principale_MieDichiarazioni.Dati(archivio, minus, List.of(), (k, a) -> dichiarati.get(k + "|" + a), versamenti, OGGI);
    }

    private static void uguale(String atteso, BigDecimal valore, String cosa) {
        assertEquals(0, d(atteso).compareTo(valore), cosa + ": " + valore);
    }

    /** 2024 in perdita di 5.000 (3.000 riportabili, indicata), 2025 con 9.000 di plusvalenza. */
    private void dueAnni() {
        rt(2024, "-5000");
        rt(2025, "9000");
        minus.add(new Principale_Riporti.Minusvalenza(7, Principale_Riporti.Gruppo.CRIPTO, 2024, d("5000"), d("3000"), true,
                Principale_Riporti.PROVENIENZA_DICHIARAZIONE, ""));
        dichiara(VersamentiF24.CHIAVE_RT45, 2024, "0");
    }

    @Test
    void laCatenaSiCompilaConLeRisposteDate() {
        dueAnni();
        Principale_RighiStampa.Rt r = Principale_RighiStampa.CalcolaRT(2025, dati());
        assertTrue(r.catena());
        uguale("3000", r.rt43(), "RT43");
        uguale("6000", r.rt88(), "RT88");
        //6.000 per il 26%
        uguale("1560", r.rt89(), "RT89");
        uguale("1560", r.rt90(), "RT90");
        assertNull(r.rt45(), "nessun credito: casella vuota");
        assertNull(r.rt112c3());
    }

    @Test
    void senzaLeRisposteLaCatenaNonSiCompila() {
        rt(2025, "9000");
        //il programma non ha il 2024: il credito dell'anno prima è una domanda ancora senza risposta
        Principale_RighiStampa.Rt r = Principale_RighiStampa.CalcolaRT(2025, dati());
        assertFalse(r.catena());
        assertFalse(r.Presente());
        assertTrue(r.note().get(0).contains("non sono compilati"), r.note().toString());
    }

    @Test
    void laBozzaPrendeIlPostoDellaDichiarazioneArchiviata() {
        rt(2025, "1000").Definitiva = true;
        dichiara(VersamentiF24.CHIAVE_RT45, 2025, "400");
        Dichiarazioni.Dichiarazione bozza = new Dichiarazioni.Dichiarazione();
        bozza.Fam = Dichiarazioni.Famiglia.RT;
        bozza.Anno = "2025";
        bozza.Totali.put(Principale_Dichiarazioni.TOT_RT_PLUS, "9000");
        bozza.Creata = "2026-05-01 10:00";
        //non è ancora nell'archivio, e accanto c'è quella presentata: i righi sono i suoi
        Principale_RighiStampa.Rt r = Principale_RighiStampa.CalcolaRT(2025, Principale_MieDichiarazioni.ConBozza(dati(), bozza));
        assertTrue(r.catena());
        uguale("2340", r.rt89(), "RT89");
        uguale("400", r.rt45(), "RT45");
        uguale("1940", r.rt90(), "RT90");
        uguale("400", r.rt112c1(), "RT112 colonna 1");
    }

    @Test
    void ilRisultatoStampatoEQuelloDaCuiPartonoIRighi() {
        for (int anno = 2023; anno <= 2025; anno++) {
            archivio.clear();
            Dichiarazioni.Dichiarazione x = rt(anno, "9000.40");
            x.Totali.put(Principale_Dichiarazioni.TOT_RT_CORRISPETTIVI, "12000.40");
            x.Totali.put(Principale_Dichiarazioni.TOT_RT_COSTI, "3000.30");
            if (anno > 2023) dichiara(VersamentiF24.CHIAVE_RT45, anno, "0");
            Principale_RighiStampa.Rt r = Principale_RighiStampa.CalcolaRT(anno, dati());
            BigDecimal stampato = Principale_Riporti.RisultatoStampato(anno, Principale_Riporti.NettoArrotondato(d("12000.40"), d("3000.30")));
            //senza minusvalenze RT88 è il risultato stampato in RT57 (RT33 nel 2023), con la soglia dei 2.000 euro nel 2023 e nel 2024
            assertEquals(0, stampato.compareTo(r.rt88()), anno + ": RT57 " + stampato + " RT88 " + r.rt88());
        }
    }

    @Test
    void ilBolloDel2023HaSoloLeColonne1E5() {
        rw(2023, "300");
        Principale_RighiStampa.Rw8 w = Principale_RighiStampa.CalcolaRw8(2023, dati());
        uguale("300", w.Colonna(1), "colonna 1");
        uguale("300", w.Colonna(5), "colonna 5");
        for (int c : new int[]{2, 3, 4, 6}) assertNull(w.Colonna(c), "colonna " + c);
        assertTrue(w.completo());
    }

    @Test
    void leColonne4_6DelBolloSoloConGliAccontiVersati() {
        rw(2023, "60");
        rw(2024, "300");
        //nessuna risposta scritta: il 2023, primo anno del bollo, non può lasciare un credito e la colonna 2 vale zero
        Principale_RighiStampa.Rw8 w = Principale_RighiStampa.CalcolaRw8(2024, dati());
        assertNull(w.Colonna(2));
        assertTrue(w.Nota(2) && w.Nota(3), "zero, non sconosciuta");
        assertFalse(w.completo(), "manca l'acconto del 2024");
        dichiara(VersamentiF24.CHIAVE_RW8_COL2, 2024, "40");
        dichiara(VersamentiF24.CHIAVE_RW8_COL3, 2024, "0");
        w = Principale_RighiStampa.CalcolaRw8(2024, dati());
        uguale("40", w.Colonna(2), "colonna 2");
        //l'acconto unico del 2024 (60 euro, codice 1729) non è scritto: le colonne 4-6 non si sanno
        assertNull(w.Colonna(4));
        assertNull(w.Colonna(5));
        assertFalse(w.completo());
        versamenti.add(new Principale_Versamenti.Versamento(1, "1729", 2024, LocalDate.of(2024, 11, 29), d("60"), "", 0));
        w = Principale_RighiStampa.CalcolaRw8(2024, dati());
        uguale("60", w.Colonna(4), "colonna 4");
        //300 - 40 + 0 - 60
        uguale("200", w.Colonna(5), "colonna 5");
        assertNull(w.Colonna(6));
        assertTrue(w.completo());
    }

    /** Il caso più comune: nessun credito dagli anni prima, nessuna domanda e quindi nessuna risposta scritta. */
    @Test
    void senzaUnCreditoDellAnnoPrimaIlBolloSiCompilaSenzaRisposte() {
        rw(2023, "60");
        rw(2024, "300");
        rw(2025, "320");
        versamenti.add(new Principale_Versamenti.Versamento(1, "1729", 2024, LocalDate.of(2024, 11, 29), d("60"), "", 0));
        versamenti.add(new Principale_Versamenti.Versamento(2, "1728", 2025, LocalDate.of(2025, 6, 30), d("120"), "", 0));
        versamenti.add(new Principale_Versamenti.Versamento(3, "1729", 2025, LocalDate.of(2025, 12, 1), d("180"), "", 0));
        assertTrue(dichiarati.isEmpty());
        Principale_RighiStampa.Rw8 w = Principale_RighiStampa.CalcolaRw8(2025, dati());
        assertTrue(w.completo(), w.note().toString());
        assertNull(w.Colonna(2));
        uguale("300", w.Colonna(4), "colonna 4");
        uguale("20", w.Colonna(5), "colonna 5");
        uguale("20", Principale_RighiStampa.CalcolaRx(2025, dati(), null, w).rx27()[1], "RX27 colonna 1");
    }

    @Test
    void seDellAnnoPrimaMancanoGliAccontiIlBolloDiceCheCosaManca() {
        rw(2023, "60");
        rw(2024, "300");
        rw(2025, "320");
        Principale_RighiStampa.Rw8 w = Principale_RighiStampa.CalcolaRw8(2025, dati());
        assertFalse(w.completo());
        assertFalse(w.Nota(2));
        assertTrue(w.note().get(0).contains("acconti versati per il 2024"), w.note().toString());
    }

    @Test
    void ilCreditoSiRiportaAncheInUnAnnoInPerdita() {
        rt(2024, "9000");
        rt(2025, "-500");
        minus.add(new Principale_Riporti.Minusvalenza(7, Principale_Riporti.Gruppo.CRIPTO, 2025, d("500"), d("500"), true,
                Principale_Riporti.PROVENIENZA_DICHIARAZIONE, ""));
        dichiara(VersamentiF24.CHIAVE_RT45, 2024, "0");
        dichiara(VersamentiF24.CHIAVE_RT90, 2024, "1820");
        dichiara(VersamentiF24.CHIAVE_RT45, 2025, "400");
        Principale_MieDichiarazioni.Dati d = dati();
        Principale_RighiStampa.Rt r = Principale_RighiStampa.CalcolaRT(2025, d);
        assertTrue(r.catena(), r.note().toString());
        uguale("400", r.rt112c1(), "RT112 colonna 1");
        uguale("400", r.rt112c3(), "RT112 colonna 3");
        assertNull(r.rt90());
        assertNull(r.rt45());
        assertTrue(r.note().stream().anyMatch(n -> n.contains("RT112 colonna 3")), r.note().toString());
        uguale("400", Principale_RighiStampa.CalcolaRx(2025, d, r, null).rx21()[2], "RX21 colonna 2");
        List<String> righi = Principale_RiepilogoCompilazione.RigheRT(2025, d, r).stream().map(x -> x[0]).toList();
        assertTrue(righi.contains("RT112 col. 3") && !righi.contains("RT90"), righi.toString());
    }

    @Test
    void ilCreditoDeiRedditiFinanziariSiRiportaAncheSenzaDerivati() {
        dueAnni();
        dichiara(VersamentiF24.CHIAVE_RT111_COL1, 2025, "150");
        dichiara(VersamentiF24.CHIAVE_RT111_COL2, 2025, "50");
        Principale_MieDichiarazioni.Dati d = dati();
        Principale_RighiStampa.Rt r = Principale_RighiStampa.CalcolaRT(2025, d);
        uguale("150", r.rt111c1(), "RT111 colonna 1");
        uguale("50", r.rt111c2(), "RT111 colonna 2");
        uguale("100", r.rt111c3(), "RT111 colonna 3");
        assertNull(r.rt74());
        uguale("100", Principale_RighiStampa.CalcolaRx(2025, d, r, null).rx20()[2], "RX20 colonna 2");
    }

    @Test
    void nel2024LaParteGiaUsataInF24StaInRt112Colonna2() {
        rt(2024, "9000");
        dichiara(VersamentiF24.CHIAVE_RT45, 2024, "2500");
        assertFalse(Principale_RighiStampa.CalcolaRT(2024, dati()).catena(), "manca la risposta sulla colonna 2");
        dichiara(VersamentiF24.CHIAVE_RT112_COL2, 2024, "500");
        Principale_RighiStampa.Rt r = Principale_RighiStampa.CalcolaRT(2024, dati());
        //7.000 oltre la soglia per il 26% = 1.820, credito 2.500 di cui 500 già usati
        uguale("1820", r.rt45(), "RT45");
        assertNull(r.rt90());
        uguale("2500", r.rt112c1(), "RT112 colonna 1");
        uguale("500", r.rt112c2(), "RT112 colonna 2");
        uguale("180", r.rt112c3(), "RT112 colonna 3 = 2.500 - 500 - 1.820");
        //il modulo del 2025 non ha la colonna: un valore scritto per sbaglio non conta
        assertEquals(d("400"), Principale_Riporti.EccedenzaDisponibile(2025, d("400"), d("100")));
    }

    @Test
    void ilQuadroRxPrendeIRighiEIlRimborsoScritto() {
        dueAnni();
        rw(2025, "320");
        dichiara(VersamentiF24.CHIAVE_RW8_COL2, 2025, "0");
        Principale_MieDichiarazioni.Dati d = dati();
        Principale_RighiStampa.Rt r = Principale_RighiStampa.CalcolaRT(2025, d);
        Principale_RighiStampa.Rx x = Principale_RighiStampa.CalcolaRx(2025, d, r, null);
        uguale("1560", x.rx21()[1], "RX21 colonna 1");
        assertNull(x.rx21()[2]);
        assertNull(x.rx21()[3], "la colonna 3 non si compila da sola");
        assertNull(x.rx27()[1], "RX27 nel PDF del RW");
    }

    @Test
    void nel2023Rx21ERx27NonHannoLeColonne2E5() {
        rt(2023, "9000");
        rw(2023, "300");
        dichiara(VersamentiF24.CHIAVE_RX21_COL4, 2023, "0");
        Principale_MieDichiarazioni.Dati d = dati();
        Principale_RighiStampa.Rt r = Principale_RighiStampa.CalcolaRT(2023, d);
        Principale_RighiStampa.Rw8 w = Principale_RighiStampa.CalcolaRw8(2023, d);
        Principale_RighiStampa.Rx x = Principale_RighiStampa.CalcolaRx(2023, d, r, w);
        //2023: solo la parte oltre i 2.000 euro, 7.000 per il 26%
        uguale("1820", x.rx21()[1], "RX21 colonna 1");
        uguale("300", x.rx27()[1], "RX27 colonna 1");
        assertNull(x.rx21()[2]);
        assertNull(x.rx21()[5]);
        assertNull(x.rx27()[5]);
    }

    private static String testo(File f) throws Exception {
        PdfReader r = new PdfReader(Files.readAllBytes(f.toPath()));
        StringBuilder sb = new StringBuilder();
        PdfTextExtractor ex = new PdfTextExtractor(r);
        for (int p = 1; p <= r.getNumberOfPages(); p++) sb.append(ex.getTextFromPage(p)).append('\n');
        r.close();
        return sb.toString();
    }

    @Test
    void iModuliRxCiSonoENonSonoCifrati() throws Exception {
        for (int anno = 2023; anno <= 2025; anno++) {
            File f = new File("Immagini/" + Principale_RighiStampa.ModuloRx(anno));
            assertTrue(f.isFile(), f.getPath());
            PdfReader r = new PdfReader(Files.readAllBytes(f.toPath()));
            assertFalse(r.isEncrypted(), f.getName());
            assertEquals(1, r.getNumberOfPages(), f.getName());
            assertTrue(PdfTextExtractor.class != null && new PdfTextExtractor(r).getTextFromPage(1).contains("QUADRO RX"), f.getName());
            r.close();
        }
        assertNull(Principale_RighiStampa.ModuloRx(2026));
    }

    @Test
    void iRighiFinisconoSuiModuliDiOgniAnno() throws Exception {
        for (int anno = 2023; anno <= 2025; anno++) {
            Principale_RighiStampa.Rt rt = new Principale_RighiStampa.Rt(anno, d("1043"), d("1088"), d("1089"), d("1045"), d("1090"), d("1121"),
                    anno == 2024 ? d("1122") : null, d("1123"),
                    d("1071"), d("1072"), d("1073"), d("1015"), d("1074"), d("1111"), d("1112"), d("1113"), List.of(), true, true);
            File f = dir.resolve("RT_" + anno + ".pdf").toFile();
            Stampe s = new Stampe(f.getPath());
            s.ImpostaRighiRT(rt);
            s.ApriDocumento();
            String a = String.valueOf(anno);
            if (anno == 2023) {
                s.AggiungiRT2023("Immagini/QuadroRT_2023.pdf", "12345", "2345", "", a, null);
            } else {
                if (anno == 2024) s.AggiungiRT("Immagini/QuadroRT_2024.jpg", "12345", "2345", "", a, null);
                else s.AggiungiRT2025("Immagini/QuadroRT_2025.pdf", "12345", "2345", "", a, null);
                s.NuovaPagina();
                s.AggiungiRT2025p2("Immagini/QuadroRT_" + (anno == 2024 ? "2024" : "2025") + "_2.pdf", "12345", "2345", "", a, null);
            }
            BigDecimal[] x21 = {null, d("2101"), d("2102"), d("2103"), d("2104"), d("2105")};
            s.NuovaPagina();
            s.AggiungiRX("Immagini/" + Principale_RighiStampa.ModuloRx(anno),
                    new Principale_RighiStampa.Rx(anno, new BigDecimal[6], x21, new BigDecimal[6], List.of()), List.of("nota"));
            s.ScriviPDF(false);
            String t = testo(f);
            for (String v : new String[]{"1.043", "1.088", "1.089", "1.045", "1.090", "2.101", "2.104"}) assertTrue(t.contains(v), anno + " " + v);
            if (anno > 2023) {
                for (String v : new String[]{"1.121", "1.123", "1.074", "1.111", "1.015", "2.102", "2.105"}) assertTrue(t.contains(v), anno + " " + v);
                //la colonna 2 di RT112 c'è solo nel modulo dell'anno 2024
                assertEquals(anno == 2024, t.contains("1.122"), anno + " RT112 colonna 2");
            } else {
                //il modulo del 2023 non ha il credito che resta, né le colonne 2 e 5 di RX21
                for (String v : new String[]{"1.121", "1.123", "2.102", "2.105"}) assertFalse(t.contains(v), anno + " " + v);
            }
        }
    }

    @Test
    void seIlModuloRxMancaLaPaginaLoDiceEPortaIValori() throws Exception {
        BigDecimal[] x21 = {null, d("2101"), null, null, null, null};
        File f = dir.resolve("senza_modulo.pdf").toFile();
        Stampe s = new Stampe(f.getPath());
        s.ApriDocumento();
        s.AggiungiRX(dir.resolve("QuadroRX_2025.pdf").toString(), new Principale_RighiStampa.Rx(2025, new BigDecimal[6], x21, new BigDecimal[6], List.of()), List.of());
        s.ScriviPDF(false);
        String t = testo(f);
        assertTrue(t.contains("QuadroRX_2025.pdf") && t.contains("RX21") && t.contains("2.101"), t);
        assertFalse(t.contains(dir.toString()), "il percorso della cartella non va nel PDF");
    }

    @Test
    void ilRiepilogoHaIRighiDiTuttiIQuadri() throws Exception {
        dueAnni();
        rw(2024, "300");
        rw(2025, "320");
        dichiara(VersamentiF24.CHIAVE_RW8_COL2, 2024, "0");
        dichiara(VersamentiF24.CHIAVE_RW8_COL2, 2025, "0");
        File f = dir.resolve("riepilogo.pdf").toFile();
        Principale_RiepilogoCompilazione.ScriviPdf(2025, dati(), f);
        String t = testo(f);
        for (String v : new String[]{"RT43", "RT88", "RT90", "RW8 col. 1", "RX21", "1.560", "3.000", "320"}) assertTrue(t.contains(v), v + "\n" + t);
    }

    @Test
    void laNotaDelBolloDiceIlMotivoGiusto() {
        rw(2025, "320");
        dichiara(VersamentiF24.CHIAVE_RW8_COL2, 2025, "0");
        //senza il W/RW del 2024 non si sa quanti acconti del 2025 erano dovuti: non vuol dire che non sono stati versati
        Principale_RighiStampa.Rw8 w = Principale_RighiStampa.CalcolaRw8(2025, dati());
        assertTrue(w.note().stream().anyMatch(n -> n.contains("manca il W/RW del 2024")), w.note().toString());
        assertTrue(w.Nota(3) && !w.Nota(4));
        rw(2024, "300");
        dichiara(VersamentiF24.CHIAVE_RW8_COL2, 2024, "0");
        w = Principale_RighiStampa.CalcolaRw8(2025, dati());
        assertTrue(w.note().stream().anyMatch(n -> n.contains("non risultano tutti scritti come versati")), w.note().toString());
    }

    private static String[] derivato(String data, String ris) {
        String[] v = new String[Importazioni.ColonneTabella];
        java.util.Arrays.fill(v, "");
        v[0] = data.replace("-", "") + "100000_OKX_001_001_DC";
        v[1] = data + " 10:00";
        v[3] = "OKX";
        v[Derivati.CAMPO] = Derivati.PNL;
        v[Derivati.CAMPO_RISULTATO] = ris;
        return v;
    }

    @Test
    void ilRiepilogoMostraIRedditiDaDerivatiConIRighiDellAnno() {
        for (int anno : new int[]{2023, 2025}) {
            Principale_RT_Derivati.Esito e = Principale_RT_Derivati.Calcola(String.valueOf(anno),
                    List.of(derivato(anno + "-03-01", "1385.00"), derivato(anno + "-03-02", "-1412.00")));
            List<String[]> righe = Principale_RiepilogoCompilazione.RigheFinanziari(anno, e, null);
            List<String> righi = righe.stream().map(r -> r[0]).toList();
            if (anno == 2023) assertEquals(List.of("RT21", "RT22 col. 3", "RT93 col. 5"), righi);
            else assertEquals(List.of("RT11 col. 1", "RT11 col. 2", "RT102 col. 5"), righi);
            //1.412 - 1.385 = 27 di perdita
            assertEquals("27,00", righe.get(2)[2]);
        }
    }

    @Test
    void lePrimeRigheDelRtHannoLaColonnaDelModuloDellAnno() {
        for (int anno = 2023; anno <= 2025; anno++) {
            archivio.clear();
            Dichiarazioni.Dichiarazione x = rt(anno, "9000");
            x.Totali.put(Principale_Dichiarazioni.TOT_RT_CORRISPETTIVI, "12000");
            x.Totali.put(Principale_Dichiarazioni.TOT_RT_COSTI, "3000");
            List<String[]> righe = Principale_RiepilogoCompilazione.RigheRT(anno, dati(), null);
            String atteso = anno == 2023 ? "RT31|RT32 col. 2" : anno == 2024 ? "RT41 col. 1|RT41 col. 2" : "RT41 col. 3|RT41 col. 4";
            assertEquals(atteso, righe.get(0)[0] + "|" + righe.get(1)[0], String.valueOf(anno));
        }
    }

    @Test
    void ilRiepilogoPerIl730HaIRighiDeiQuadriTEW() throws Exception {
        for (int anno = 2023; anno <= 2025; anno++) {
            archivio.clear();
            dichiarati.clear();
            Dichiarazioni.Dichiarazione x = rt(anno, "9000");
            x.Totali.put(Principale_Dichiarazioni.TOT_RT_CORRISPETTIVI, "12000");
            x.Totali.put(Principale_Dichiarazioni.TOT_RT_COSTI, "3000");
            rw(anno, "320");
            if (anno > 2023) {
                dichiara(VersamentiF24.CHIAVE_RT45, anno, "0");
                dichiara(VersamentiF24.CHIAVE_RW8_COL2, anno, "0");
            }
            File f = dir.resolve("riepilogo730_" + anno + ".pdf").toFile();
            Principale_RiepilogoCompilazione.ScriviPdf(anno, dati(), f, Principale_RiepilogoCompilazione.Modello.M730);
            String t = testo(f);
            assertFalse(t.contains("RX21") || t.contains("RX27"), anno + ": il 730 non ha il quadro RX");
            assertTrue(t.contains("I2") && t.contains("730-3"), String.valueOf(anno));
            if (anno == 2023) {
                //il 730/2024 non ha il quadro T: si presenta il quadro RT del Redditi PF
                assertTrue(t.contains("RT31") && t.contains("RT39"), t);
                assertTrue(t.contains("W8 col. 7"), t);
            } else {
                assertTrue(t.contains(anno == 2024 ? "T41 col. 1" : "T41 col. 3"), anno + "\n" + t);
                assertTrue(t.contains("T43") && t.contains("T45") && t.contains("W8 col. 2"), anno + "\n" + t);
                assertFalse(t.contains("RT90"), anno + ": nel 730 l'imposta è nel 730-3");
            }
        }
    }

    // ------------------------------------------------------------------------------------------ quadri T e W, dal 2024
    @Test
    void iRighiFinisconoAncheSuiModuliTEW() throws Exception {
        String cartella = System.getProperty("stampe.cartella");
        for (int anno = 2024; anno <= 2025; anno++) {
            Principale_RighiStampa.Rt rt = new Principale_RighiStampa.Rt(anno, d("1043"), d("1088"), d("1089"), d("1045"), d("1090"), d("1121"),
                    anno == 2024 ? d("1122") : null, d("1123"),
                    d("1071"), d("1072"), d("1073"), d("1015"), d("1074"), d("1111"), d("1112"), d("1113"), List.of(), true, true);
            BigDecimal[] c = {null, d("4001"), d("4002"), d("4003"), d("4004"), d("4005"), d("4006")};
            Principale_RighiStampa.Rw8 rw = new Principale_RighiStampa.Rw8(anno, c, List.of("Rigo RW8: prova."), 6);
            File f = (cartella == null ? dir : Path.of(cartella)).resolve("TW_" + anno + ".pdf").toFile();
            Stampe s = new Stampe(f.getPath());
            s.AttivaVesteGrafica("QUADRO T", String.valueOf(anno));
            s.ImpostaMancanze(List.of("Una risposta: prova uno.", "Una risposta: prova due."));
            s.ImpostaRighiRT(rt);
            s.ApriDocumento();
            s.AggiungiCopertina("Quadro T", "Cripto-attività", String.valueOf(anno), "01/01/2027 10:00");
            s.NuovaPagina();
            s.ContestoPagina("Modulo", true);
            Principale_RT_Derivati.Esito nessuno = Principale_RT_Derivati.Calcola(String.valueOf(anno), List.of());
            s.AggiungiTSezioneII("Immagini/QuadroT_" + anno + "_1.pdf", nessuno, "");
            s.NuovaPagina();
            if (anno == 2024) s.AggiungiT("Immagini/QuadroT_2024.jpg", "12345", "2345", "", "2024");
            else s.AggiungiT2025("Immagini/QuadroT_2025.pdf", "12345", "2345", "", "2025");
            s.NuovaPaginaTesto("Rigo W8 - anno " + anno, "Rigo W8", "Quadro W");
            s.AggiungiRigoW8("Immagini/QuadroW8_2024.png", rw);
            s.AggiungiHtml(Principale_RighiStampa.NoteHtml(Principale_RighiStampa.NoteW8(rw)));
            assertTrue(s.ScriviPDF(false));
            PdfReader r = new PdfReader(Files.readAllBytes(f.toPath()));
            assertEquals(4, r.getNumberOfPages(), "ogni modulo nella sua pagina");
            PdfTextExtractor ex = new PdfTextExtractor(r);
            String copertina = ex.getTextFromPage(1), sezione2 = ex.getTextFromPage(2), t = ex.getTextFromPage(3), w = ex.getTextFromPage(4);
            r.close();
            assertTrue(copertina.contains("INCOMPLETA") && copertina.contains("prova uno") && copertina.contains("prova due"), copertina);
            assertTrue(sezione2.contains("1.015") && sezione2.contains("INCOMPLETA"), anno + " T15\n" + sezione2);
            for (String v : new String[]{"1.043", "1.045", "1.111", "1.112", "1.121", "INCOMPLETA"}) assertTrue(t.contains(v), anno + " " + v + "\n" + t);
            assertEquals(anno == 2024, t.contains("1.122"), anno + ": la colonna 2 di T112 c'è solo nel modulo del 2024");
            //i righi dell'imposta non esistono nel quadro T
            for (String v : new String[]{"1.088", "1.089", "1.090", "1.123", "1.074"}) assertFalse(t.contains(v), anno + " " + v);
            for (String v : new String[]{"4.002", "4.003", "4.004", "Rigo W8: prova."}) assertTrue(w.contains(v), anno + " " + v + "\n" + w);
            for (String v : new String[]{"4.001", "4.005", "4.006"}) assertFalse(w.contains(v), anno + " " + v + ": il W8 ha solo le colonne 2, 3 e 4");
        }
    }

    @Test
    void sullaCopertinaNonSiPerdeNessunaMancanzaInSilenzio() throws Exception {
        List<String> tante = new ArrayList<>();
        for (int i = 1; i <= 20; i++) tante.add("Mancanza di prova numero " + i + ", con un testo che da solo occupa più di una riga della copertina, come gli acconti del bollo.");
        File f = dir.resolve("tante.pdf").toFile();
        Stampe s = new Stampe(f.getPath());
        s.AttivaVesteGrafica("QUADRO T", "2025");
        s.ImpostaMancanze(tante);
        s.ApriDocumento();
        s.AggiungiCopertina("Quadro T", "Cripto-attività", "2025", "01/01/2027 10:00");
        assertTrue(s.ScriviPDF(false));
        String t = testo(f).replaceAll("\\s+", " ");
        assertTrue(t.contains("numero 1,") && t.contains("numero 4,") && !t.contains("numero 20,"), t);
        assertTrue(t.contains("- altri dati che mancano: ") && t.contains("questo PDF si aggiorna."), t);
    }

    /** Il quadro T fino al 2023 è un ausilio sul modulo del 2024: i righi di un altro anno non ci vanno. */
    @Test
    void ilModuloTUsatoPerUnAnnoPrecedenteNonHaIRighi() throws Exception {
        Principale_RighiStampa.Rt rt = new Principale_RighiStampa.Rt(2023, d("1043"), d("1088"), d("1089"), d("1045"), d("1090"), null, null, null,
                null, null, null, null, null, null, null, null, List.of(), true, false);
        File f = dir.resolve("T_2023.pdf").toFile();
        Stampe s = new Stampe(f.getPath());
        s.ImpostaRighiRT(rt);
        s.ApriDocumento();
        s.AggiungiT("Immagini/QuadroT_2024.jpg", "12345", "2345", "", "2023");
        s.ScriviPDF(false);
        String t = testo(f);
        assertTrue(t.contains("12.345"));
        assertFalse(t.contains("1.043") || t.contains("1.045"), t);
        assertFalse(t.contains("INCOMPLETA"));
    }

    @Test
    void seMancaLaStrisciaDelW8IValoriEsconoComeTesto() throws Exception {
        File f = dir.resolve("senza_striscia.pdf").toFile();
        Stampe s = new Stampe(f.getPath());
        s.ApriDocumento();
        s.AggiungiRigoW8(dir.resolve("QuadroW8_2024.png").toString(),
                new Principale_RighiStampa.Rw8(2025, new BigDecimal[]{null, d("300"), d("4002"), null, null, null, null}, List.of(), 3));
        s.ScriviPDF(false);
        String t = testo(f);
        assertTrue(t.contains("QuadroW8_2024.png") && t.contains("colonna 2") && t.contains("4.002"), t);
        assertFalse(t.contains("colonna 3") || t.contains(dir.toString()), t);
    }

    @Test
    void leNoteDelQuadroTParlanoDeiRighiDelT() {
        dueAnni();
        String note = String.join(" ", Principale_RighiStampa.NoteT(Principale_RighiStampa.CalcolaRT(2025, dati())));
        assertTrue(note.startsWith("I righi T43, T45 e T112 sono compilati") && note.contains("730-3"), note);
        assertFalse(note.contains("RT"), note);
        dichiarati.clear();
        note = String.join(" ", Principale_RighiStampa.NoteT(Principale_RighiStampa.CalcolaRT(2025, dati())));
        assertTrue(note.contains("non sono compilati") && !note.contains("730-3") && !note.contains("RT"), note);
    }

    // ------------------------------------------------------------------------------------------ che cosa manca
    @Test
    void aUnQuadroConIRighiCompilatiNonMancaNiente() {
        dueAnni();
        assertEquals(List.of(), Principale_RighiStampa.MancaRT(2025, dati()));
        assertTrue(Principale_RighiStampa.CalcolaRT(2025, dati()).catena());
    }

    @Test
    void aUnQuadroConDomandeAperteManca() {
        rt(2025, "9000");
        List<String> m = Principale_RighiStampa.MancaRT(2025, dati());
        assertEquals(1, m.size(), m.toString());
        assertTrue(m.get(0).startsWith("Una risposta: ") && !m.get(0).contains(".."), m.get(0));
        //l'anno dopo dipende dall'anno prima, anche se di suo non ha domande
        archivio.clear();
        rt(2024, "9000");
        rt(2025, "9000");
        m = Principale_RighiStampa.MancaRT(2025, dati());
        assertTrue(m.stream().anyMatch(x -> x.contains("Le risposte del 2024")), m.toString());
        //gli anni che il programma non compila non sono incompleti per questo
        rt(2022, "9000");
        assertEquals(List.of(), Principale_RighiStampa.MancaRT(2022, dati()));
    }

    @Test
    void alBolloMancaQuelloCheServePerLeSueColonne() {
        rw(2025, "320");
        //nessun W/RW del 2024: la risposta sul credito, e quando c'è gli acconti dovuti
        assertTrue(mancaRw(2025).startsWith("Una risposta: "), mancaRw(2025));
        dichiara(VersamentiF24.CHIAVE_RW8_COL2, 2025, "0");
        assertEquals("Una risposta: Acconti del bollo versati per il 2025.", mancaRw(2025));
        //con il W/RW del 2024 gli acconti dovuti si sanno, ma non se sono stati versati
        rw(2024, "300");
        dichiara(VersamentiF24.CHIAVE_RW8_COL2, 2024, "0");
        assertEquals("Una risposta: Acconti del bollo versati per il 2025.", mancaRw(2025));
        //le colonne 2 e 3 si compilano lo stesso
        assertTrue(Principale_RighiStampa.CalcolaRw8(2025, dati()).Nota(3) && !Principale_RighiStampa.CalcolaRw8(2025, dati()).Nota(4));
        versamenti.add(new Principale_Versamenti.Versamento(1, "1728", 2025, LocalDate.of(2025, 6, 30), d("120"), "", 0));
        versamenti.add(new Principale_Versamenti.Versamento(2, "1729", 2025, LocalDate.of(2025, 12, 1), d("180"), "", 0));
        assertEquals("", mancaRw(2025));
        //senza la colonna 2 del 2025 il credito dipende dal 2024: prima dalle sue risposte, poi dai suoi acconti
        dichiarati.clear();
        assertTrue(mancaRw(2025).startsWith("Le risposte del 2024"), mancaRw(2025));
        dichiara(VersamentiF24.CHIAVE_RW8_COL2, 2024, "0");
        assertTrue(mancaRw(2025).startsWith("Le risposte del 2024"), "mancano i suoi acconti: " + mancaRw(2025));
        dichiara(VersamentiF24.CHIAVE_RW8_ACCONTI, 2024, "1");
        assertEquals("", mancaRw(2025), "senza acconti il 2024 non lascia un credito");
        //un anno in mezzo senza W/RW non ha domande: la via è la scheda Versamenti
        archivio.clear();
        rw(2023, "60");
        rt(2024, "9000");
        rw(2025, "320");
        dichiarati.clear();
        dichiara(VersamentiF24.CHIAVE_RW8_COL2, 2025, "0");
        assertEquals("Una risposta: Acconti del bollo versati per il 2025.", mancaRw(2025));
        archivio.clear();
        //il 2023 aveva solo le colonne 1 e 5
        rw(2023, "60");
        assertEquals("", mancaRw(2023));
    }

    @Test
    void chiNonHaVersatoGliAccontiHaIlRigoCompleto() {
        //senza il W/RW del 2024: la risposta basta, quanto era dovuto non serve
        rw(2025, "320");
        dichiara(VersamentiF24.CHIAVE_RW8_COL2, 2025, "40");
        dichiara(VersamentiF24.CHIAVE_RW8_COL3, 2025, "10");
        dichiara(VersamentiF24.CHIAVE_RW8_ACCONTI, 2025, "1");
        Principale_RighiStampa.Rw8 rw = Principale_RighiStampa.CalcolaRw8(2025, dati());
        assertTrue(rw.completo());
        assertNull(rw.Colonna(4), "zero: la casella resta vuota");
        //320 meno 40 più 10 meno zero
        assertEquals(0, d("290").compareTo(rw.Colonna(5)));
        assertTrue(String.join(" ", rw.note()).contains("non aver versato acconti"), rw.note().toString());
        assertEquals("", mancaRw(2025));
        //un acconto scritto dopo la risposta conta lo stesso, e il PDF di prima risulta vecchio
        String prima = Principale_RighiStampa.ImprontaRW(rw, List.of(), null);
        versamenti.add(new Principale_Versamenti.Versamento(1, "1729", 2025, LocalDate.of(2026, 9, 1), d("100"), "", 0));
        rw = Principale_RighiStampa.CalcolaRw8(2025, dati());
        assertEquals(0, d("100").compareTo(rw.Colonna(4)));
        assertEquals(0, d("190").compareTo(rw.Colonna(5)));
        assertTrue(String.join(" ", rw.note()).contains("dagli acconti scritti"), rw.note().toString());
        assertFalse(prima.equals(Principale_RighiStampa.ImprontaRW(rw, List.of(), null)));
    }

    private String mancaRw(int anno) {
        return String.join("|", Principale_RighiStampa.MancaRW(anno, dati(), Principale_RighiStampa.CalcolaRw8(anno, dati())));
    }

    // ------------------------------------------------------------------------------------------ PDF da rifare
    private String improntaRt(int anno) {
        return Principale_RighiStampa.ImprontaRT(Principale_RighiStampa.CalcolaRT(anno, dati()), Principale_RighiStampa.MancaRT(anno, dati()), null);
    }

    @Test
    void unaRispostaDataDopoLArchiviazioneRendeVecchiIPdf() {
        Dichiarazioni.Dichiarazione x = rt(2025, "9000");
        //archiviata da una versione che non scriveva l'impronta: non si sa, quindi non si dice niente
        assertEquals(List.of(), Principale_RighiStampa.PdfNonAggiornati(2025, dati()));
        x.ImprontaRighi = improntaRt(2025);
        String valori = x.Impronta();
        assertEquals(List.of(), Principale_RighiStampa.PdfNonAggiornati(2025, dati()));
        dichiara(VersamentiF24.CHIAVE_RT45, 2025, "400");
        assertEquals(List.of(Dichiarazioni.Famiglia.RT), Principale_RighiStampa.PdfNonAggiornati(2025, dati()));
        //una nuova versione accanto a quella presentata non la rende aggiornata: la scheda apre quella presentata
        x.Definitiva = true;
        Dichiarazioni.Dichiarazione nuova = rt(2025, "9000");
        nuova.ImprontaRighi = improntaRt(2025);
        assertEquals(List.of(Dichiarazioni.Famiglia.RT), Principale_RighiStampa.PdfNonAggiornati(2025, dati()));
        //i valori dichiarati non sono cambiati, i PDF sì
        assertEquals(valori, nuova.Impronta());
    }

    @Test
    void lImprontaDeiRighiNonContieneImportiEVaNelManifest() {
        Dichiarazioni.Dichiarazione x = rt(2025, "9000");
        dichiara(VersamentiF24.CHIAVE_RT45, 2025, "437");
        x.ImprontaRighi = improntaRt(2025);
        assertTrue(x.ImprontaRighi.matches("[0-9a-f]{64}-0"), x.ImprontaRighi);
        assertEquals(x.ImprontaRighi, Dichiarazioni.JsonAManifest(Dichiarazioni.ManifestAJson(x)).ImprontaRighi);
        assertEquals(Principale_RighiStampa.NESSUN_RIGO,
                Principale_RighiStampa.ImprontaRT(Principale_RighiStampa.CalcolaRT(2021, dati()), List.of(), null), "un anno senza righi e senza mancanze");
    }
}
