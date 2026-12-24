package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * La dichiarazione di un anno ({@link Principale_DichiarazioneAnno}): una cartella sola finché è in preparazione, i PDF che seguono le
 * risposte, il blocco di quella presentata, i passi. Numeri inventati.
 */
class Principale_DichiarazioneAnnoTest {

    private static final Dichiarazioni.Famiglia RT = Dichiarazioni.Famiglia.RT, RW = Dichiarazioni.Famiglia.RW;

    @TempDir
    static Path cartella;
    @TempDir
    File radice;

    @BeforeAll
    static void apreDatabase() {
        VarStatiche.setWorkingDirectory(cartella + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase(), "Impossibile creare il database H2 temporaneo per i test");
    }

    @AfterAll
    static void chiudeDatabase() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @BeforeEach
    void prepara() throws Exception {
        Dichiarazioni.RadiceDiProva = radice;
        Principale.MappaCryptoWallet.clear();
        DatabaseH2.Mappa_Wallet_Gruppo.clear();
        try (Statement st = DatabaseH2.connectionPersonale.createStatement()) {
            for (String t : List.of("RIPORTI_UTILIZZI", "RIPORTI_MINUSVALENZE", "VERSAMENTI_DICHIARATO", "VERSAMENTI_F24", "GRUPPO_PERIODO_RW", "PrezziNew")) st.execute("DELETE FROM " + t);
        }
    }

    @AfterEach
    void ripristina() {
        Dichiarazioni.RadiceDiProva = null;
        Principale.MappaCryptoWallet.clear();
        DatabaseH2.Mappa_Wallet_Gruppo.clear();
    }

    // ------------------------------------------------------------------------------------------------ dati di prova
    private static Principale_DichiarazioneAnno.Quadro rt(int anno, String plus) {
        Dichiarazioni.Dichiarazione d = new Dichiarazioni.Dichiarazione();
        d.Fam = RT;
        d.Anno = String.valueOf(anno);
        d.Totali.put(Principale_Dichiarazioni.TOT_RT_PLUS, plus);
        d.Totali.put(Principale_Dichiarazioni.TOT_RT_CORRISPETTIVI, "20000");
        d.Totali.put(Principale_Dichiarazioni.TOT_RT_COSTI, new BigDecimal("20000").subtract(new BigDecimal(plus)).toPlainString());
        d.Fotografia = new FotografiaQuadri.Rt(anno, "20000", d.Totali.get(Principale_Dichiarazioni.TOT_RT_COSTI), false, "",
                Principale_RT_Derivati.Esito.DaiTotali(d.Anno, BigDecimal.ZERO, BigDecimal.ZERO, false), "", "", List.of("Opzione di prova")).Json();
        d.ImprontaDati = "1:abc";
        return quadro(d);
    }

    private static Principale_DichiarazioneAnno.Quadro rw(int anno, String ic) {
        Dichiarazioni.Dichiarazione d = new Dichiarazioni.Dichiarazione();
        d.Fam = RW;
        d.Anno = String.valueOf(anno);
        d.Totali.put(Principale_Dichiarazioni.TOT_RW_IC, ic);
        d.Fotografia = new FotografiaQuadri.Rw(anno, List.of(new FotografiaQuadri.RigoRw("Wallet 01 ( Prova )", "CRYPTO", "1000", "2000", "365", false, ic, false, "", "", false, null)),
                false, "", List.of("Opzione di prova"), "").Json();
        d.ImprontaDati = "1:def";
        return quadro(d);
    }

    private static Principale_DichiarazioneAnno.Quadro quadro(Dichiarazioni.Dichiarazione d) {
        return new Principale_DichiarazioneAnno.Quadro(d, c -> Files.writeString(new File(c, Principale_DichiarazioneAnno.NomeExcel(d.Fam, d.Anno)).toPath(), "excel"));
    }

    private static List<Dichiarazioni.Dichiarazione> preparaQuadri(Principale_DichiarazioneAnno.Quadro... q) {
        return Principale_DichiarazioneAnno.Prepara(List.of(q), new Dichiarazioni.DocumentiDiOrigine(), 0, null);
    }

    private static Principale_DichiarazioneAnno.Aggiornamento aggiorna() {
        return Principale_DichiarazioneAnno.AggiornaPdf(Principale_MieDichiarazioni.Leggi(LocalDate.of(2026, 12, 23)));
    }

    private static String testo(Dichiarazioni.Dichiarazione d, String nome) throws IOException {
        PdfReader r = new PdfReader(Files.readAllBytes(new File(d.Cartella, nome).toPath()));
        StringBuilder sb = new StringBuilder();
        PdfTextExtractor ex = new PdfTextExtractor(r);
        for (int p = 1; p <= r.getNumberOfPages(); p++) sb.append(ex.getTextFromPage(p)).append('\n');
        r.close();
        return sb.toString().replaceAll("\\s+", " ");
    }

    private static boolean integra(Dichiarazioni.Dichiarazione d) {
        return Dichiarazioni.VerificaIntegrita(d).values().stream().allMatch(s -> s == Dichiarazioni.StatoFile.INTEGRO);
    }

    // ------------------------------------------------------------------------------------------------ una cartella sola
    @Test
    void prepararlaDiNuovoSostituisceQuellaDiPrimaConNotaEAllegati() throws IOException {
        List<Dichiarazioni.Dichiarazione> prime = preparaQuadri(rt(2025, "1000"), rw(2025, "2"));
        assertEquals(2, prime.size());
        Dichiarazioni.ImpostaNota(prime.get(0), "nota di prova");
        File allegato = new File(radice.getParentFile(), "ricevuta.txt");
        Files.writeString(allegato.toPath(), "ricevuta");
        Dichiarazioni.AggiungiAllegato(prime.get(0), allegato);
        preparaQuadri(rt(2025, "3000"), rw(2025, "5"));

        List<Dichiarazioni.Dichiarazione> elenco = Dichiarazioni.Elenco();
        assertEquals(2, elenco.size(), "una cartella per quadro");
        Dichiarazioni.Dichiarazione nuova = Principale_Versamenti.Scegli(elenco, RT, 2025);
        assertEquals("3000", nuova.Totali.get(Principale_Dichiarazioni.TOT_RT_PLUS));
        assertEquals("nota di prova", nuova.Nota);
        assertEquals(1, nuova.Allegati.size());
        assertTrue(new File(nuova.Cartella, nuova.Allegati.keySet().iterator().next()).isFile());
        assertTrue(integra(nuova));
        assertTrue(Principale_DichiarazioneAnno.InPreparazione(nuova));
    }

    @Test
    void lePresentateELeArchiviateDiPrimaNonSiSostituiscono() throws IOException {
        //una bozza archiviata da una versione che non salvava la fotografia
        Principale_DichiarazioneAnno.Quadro vecchia = rt(2025, "500");
        preparaQuadri(vecchia);
        Dichiarazioni.Dichiarazione senzaFoto = Dichiarazioni.Elenco().get(0);
        Dichiarazioni.SostituisciFile(senzaFoto, Dichiarazioni.NuovaCartellaTemporanea(), List.of(), () -> senzaFoto.Fotografia = "");
        assertFalse(Principale_DichiarazioneAnno.InPreparazione(Dichiarazioni.Elenco().get(0)));
        Dichiarazioni.Dichiarazione presentata = preparaQuadri(rt(2025, "1000")).get(0);
        Dichiarazioni.ImpostaDefinitiva(presentata, true);
        preparaQuadri(rt(2025, "3000"));
        assertEquals(3, Dichiarazioni.Elenco().size());
        assertEquals("1000", Principale_Versamenti.Scegli(Dichiarazioni.Elenco(), RT, 2025).Totali.get(Principale_Dichiarazioni.TOT_RT_PLUS));
        //la nuova versione presentata: quella di prima resta nell'archivio e non torna in preparazione
        Dichiarazioni.Dichiarazione nuova = Principale_DichiarazioneAnno.InPreparazione(Dichiarazioni.Elenco(), RT, "2025").get(0);
        Dichiarazioni.ImpostaDefinitiva(nuova, true);
        assertEquals(List.of(), Principale_DichiarazioneAnno.InPreparazione(Dichiarazioni.Elenco(), RT, "2025"));
        preparaQuadri(rt(2025, "4000"));
        assertEquals(4, Dichiarazioni.Elenco().size(), "le tre di prima ci sono tutte");
    }

    /** Un allegato con lo stesso nome in due cartelle, come dopo il ripristino di un backup. */
    private Dichiarazioni.Dichiarazione conAllegato(Dichiarazioni.Dichiarazione d, String contenuto, String nota) throws IOException {
        File allegato = new File(radice.getParentFile(), "ricevuta.txt");
        Files.writeString(allegato.toPath(), contenuto);
        Dichiarazioni.AggiungiAllegato(d, allegato);
        Dichiarazioni.ImpostaNota(d, nota);
        return d;
    }

    /** Riporta nell'archivio una copia della cartella, con un altro nome. */
    private void ripristina(Dichiarazioni.Dichiarazione d, File copia) throws IOException {
        File dest = new File(radice, d.Id() + "_ripristinata");
        assertTrue(dest.mkdirs());
        for (File f : copia.listFiles()) Files.copy(f.toPath(), new File(dest, f.getName()).toPath());
    }

    private File copia(Dichiarazioni.Dichiarazione d) throws IOException {
        File c = Files.createTempDirectory(cartella, "copia").toFile();
        for (File f : d.Cartella.listFiles()) Files.copy(f.toPath(), new File(c, f.getName()).toPath());
        return c;
    }

    @Test
    void dueInPreparazioneConLoStessoAllegatoSiRiuniscono() throws IOException {
        Dichiarazioni.Dichiarazione prima = conAllegato(preparaQuadri(rt(2025, "1000")).get(0), "ricevuta", "nota uno");
        File backup = copia(prima);
        Dichiarazioni.Dichiarazione seconda = preparaQuadri(rt(2025, "2000")).get(0);
        ripristina(prima, backup);
        assertEquals(2, Dichiarazioni.Elenco().size());
        //lo stesso file e la stessa nota nelle due: una volta sola
        Dichiarazioni.Dichiarazione terza = preparaQuadri(rt(2025, "3000")).get(0);
        assertEquals(1, Dichiarazioni.Elenco().size(), "la preparazione non si blocca e ne resta una");
        assertFalse(seconda.Cartella.exists());
        assertEquals(Set.of("Allegato - ricevuta.txt"), terza.Allegati.keySet());
        assertEquals("nota uno", terza.Nota);

        //un file diverso con lo stesso nome, e un'altra nota: restano tutti e due
        for (String nome : List.copyOf(terza.Allegati.keySet())) Dichiarazioni.RimuoviAllegato(terza, nome);
        conAllegato(terza, "un'altra ricevuta", "nota due");
        ripristina(prima, backup);
        Dichiarazioni.Dichiarazione quarta = preparaQuadri(rt(2025, "4000")).get(0);
        assertEquals(1, Dichiarazioni.Elenco().size());
        assertEquals(Set.of("Allegato - ricevuta.txt", "Allegato - ricevuta (2).txt"), quarta.Allegati.keySet());
        assertEquals(Set.of("ricevuta", "un'altra ricevuta"), Set.of(Files.readString(new File(quarta.Cartella, "Allegato - ricevuta.txt").toPath()),
                Files.readString(new File(quarta.Cartella, "Allegato - ricevuta (2).txt").toPath())));
        assertEquals(Set.of("nota uno", "nota due"), Set.of(quarta.Nota.split("\n")));
        assertTrue(integra(quarta));
    }

    @Test
    void leNoteSiUnisconoSenzaRipetersi() {
        assertEquals("a", Principale_DichiarazioneAnno.UnisciNote("", "a"));
        assertEquals("a", Principale_DichiarazioneAnno.UnisciNote("a", ""));
        assertEquals("a", Principale_DichiarazioneAnno.UnisciNote("a", "a"));
        assertEquals("a\nb", Principale_DichiarazioneAnno.UnisciNote("a", "b"));
        assertEquals("a\nb", Principale_DichiarazioneAnno.UnisciNote("a\nb", "b"));
        assertEquals("ab\nb", Principale_DichiarazioneAnno.UnisciNote("ab", "b"), "un pezzo di un'altra parola non conta");
    }

    @Test
    void laNuovaVersioneEUnaSolaEPiuRecenteDellaPresentata() throws IOException {
        Dichiarazioni.Dichiarazione vecchia = preparaQuadri(rt(2025, "1000")).get(0);
        File backup = copia(vecchia);
        Dichiarazioni.Dichiarazione presentata = preparaQuadri(rt(2025, "2000")).get(0);
        Creata(presentata, "2026-05-10 10:00:00");
        Dichiarazioni.ImpostaDefinitiva(presentata, true);
        ripristina(vecchia, backup);
        for (Dichiarazioni.Dichiarazione d : Dichiarazioni.Elenco()) if (!d.Definitiva) Creata(d, "2026-05-01 10:00:00");
        assertEquals(List.of(), situazione(2025).nuove(), "quella tornata con il backup è di prima");
        //due versioni dopo la presentata: vale l'ultima
        for (Dichiarazioni.Dichiarazione d : Dichiarazioni.Elenco()) if (!d.Definitiva) Creata(d, "2026-05-20 10:00:00");
        Dichiarazioni.Dichiarazione ultima = new Dichiarazioni.Dichiarazione();
        ultima.Fam = RT;
        ultima.Anno = "2025";
        ultima.Creata = "2026-05-30 10:00:00";
        ultima.Fotografia = vecchia.Fotografia;
        Dichiarazioni.Registra(Dichiarazioni.NuovaCartellaTemporanea(), ultima, List.of());
        assertEquals(List.of(ultima.Id()), situazione(2025).nuove().stream().map(Dichiarazioni.Dichiarazione::Id).toList());
    }

    private static void Creata(Dichiarazioni.Dichiarazione d, String quando) throws IOException {
        d.Creata = quando;
        Dichiarazioni.ImpostaNota(d, d.Nota);
    }

    @Test
    void unaCartellaCheNonSiPuoCancellareRestaIntera() {
        Dichiarazioni.Dichiarazione d = preparaQuadri(rt(2025, "1000")).get(0);
        //su Windows è un file aperto in un altro programma: qui la rinomina si impedisce con l'archivio in sola lettura
        assumeTrue(radice.setWritable(false) && !Files.isWritable(radice.toPath()));
        try {
            assertFalse(Dichiarazioni.Elimina(d));
        } finally {
            radice.setWritable(true);
        }
        assertEquals(1, Dichiarazioni.Elenco().size());
        assertTrue(integra(Dichiarazioni.Elenco().get(0)));
        assertTrue(Dichiarazioni.Elimina(d));
        assertEquals(0, radice.listFiles().length);
    }

    @Test
    void unErroreNelSecondoQuadroNonCambiaNiente() {
        preparaQuadri(rt(2025, "1000"), rw(2025, "2"));
        Principale_DichiarazioneAnno.Quadro rotto = new Principale_DichiarazioneAnno.Quadro(rw(2025, "5").bozza(), c -> {
            throw new IOException("prova");
        });
        List<Dichiarazioni.Dichiarazione> fatte = new ArrayList<>();
        assertThrows(IOException.class, () -> Principale_DichiarazioneAnno.Scrivi(List.of(rt(2025, "3000"), rotto), new Dichiarazioni.DocumentiDiOrigine(), 0, fatte));
        assertTrue(fatte.isEmpty());
        List<Dichiarazioni.Dichiarazione> elenco = Dichiarazioni.Elenco();
        assertEquals(2, elenco.size());
        assertEquals("1000", Principale_Versamenti.Scegli(elenco, RT, 2025).Totali.get(Principale_Dichiarazioni.TOT_RT_PLUS));
        assertEquals("2", Principale_Versamenti.Scegli(elenco, RW, 2025).Totali.get(Principale_Dichiarazioni.TOT_RW_IC));
        assertEquals(0, radice.listFiles((c, n) -> n.startsWith(".in_corso")).length);
    }

    // ------------------------------------------------------------------------------------------------ i PDF seguono le risposte
    @Test
    void iPdfSiRiscrivonoQuandoCambiaUnaRisposta() throws IOException {
        Dichiarazioni.Dichiarazione d = preparaQuadri(rt(2025, "9000")).get(0);
        assertTrue(testo(d, "Quadro_RT_2025.pdf").contains("INCOMPLETA"), "manca il credito dell'anno prima");
        assertTrue(aggiorna().aggiornate().isEmpty(), "senza risposte nuove non si riscrive niente");

        VersamentiF24.ScriviDichiarato(VersamentiF24.CHIAVE_RT45, 2025, new BigDecimal("437"));
        Principale_DichiarazioneAnno.Aggiornamento a = aggiorna();
        assertEquals(1, a.aggiornate().size());
        assertTrue(a.nonRiuscite().isEmpty());
        assertEquals(List.of(), a.mancano().get(d.Id()));
        Dichiarazioni.Dichiarazione dopo = Dichiarazioni.Elenco().get(0);
        assertEquals(d.Id(), dopo.Id(), "la cartella è la stessa");
        assertFalse(dopo.Aggiornata.isEmpty());
        assertTrue(integra(dopo), "il manifest ha gli SHA dei PDF nuovi");
        assertEquals(d.Impronta(), dopo.Impronta(), "i valori calcolati non cambiano");
        String rt = testo(dopo, "Quadro_RT_2025.pdf");
        assertFalse(rt.contains("INCOMPLETA"), rt);
        //9.000 al 26% sono 2.340, meno 437 di credito restano 1.903
        assertTrue(rt.contains("1903") || rt.contains("1.903"), rt);
        assertTrue(testo(dopo, "Quadro_T_2025.pdf").contains("437"));
        assertTrue(aggiorna().aggiornate().isEmpty(), "la seconda volta sono già a posto");
        assertEquals(0, radice.listFiles((c, n) -> n.startsWith(".in_corso")).length);
    }

    @Test
    void iPdfDellaPresentataNonCambiano() throws IOException {
        Dichiarazioni.Dichiarazione d = preparaQuadri(rt(2025, "9000")).get(0);
        Dichiarazioni.ImpostaDefinitiva(d, true);
        Map<String, String> prima = Map.copyOf(Dichiarazioni.Elenco().get(0).File);
        VersamentiF24.ScriviDichiarato(VersamentiF24.CHIAVE_RT45, 2025, new BigDecimal("437"));
        assertTrue(aggiorna().aggiornate().isEmpty());
        assertEquals(prima, Dichiarazioni.Elenco().get(0).File);
        //accanto c'è una nuova versione: i suoi righi si calcolano con i suoi valori, non con quelli della presentata
        Dichiarazioni.Dichiarazione nuova = preparaQuadri(rt(2025, "5000")).get(0);
        //5.000 al 26% sono 1.300, meno 437 restano 863
        assertTrue(testo(nuova, "Quadro_RT_2025.pdf").contains("863"));
        assertTrue(aggiorna().aggiornate().isEmpty());
        //tolto il segno la dichiarazione torna in preparazione e i suoi PDF seguono le risposte
        Dichiarazioni.ImpostaDefinitiva(Principale_Versamenti.Scegli(Dichiarazioni.Elenco(), RT, 2025), false);
        assertEquals(1, aggiorna().aggiornate().size());
    }

    @Test
    void unFileCheNonSiPuoSostituireLasciaTuttoComEra() throws IOException {
        Dichiarazioni.Dichiarazione d = preparaQuadri(rt(2025, "9000")).get(0);
        Map<String, String> prima = Map.copyOf(d.File);
        File t = Dichiarazioni.NuovaCartellaTemporanea();
        Files.writeString(new File(t, "Quadro_T_2025.pdf").toPath(), "nuovo");
        assertThrows(IOException.class, () -> Dichiarazioni.SostituisciFile(d, t, Principale_DichiarazioneAnno.NomiPdf(RT, "2025"), () -> d.Nota = "no"));
        assertFalse(t.exists());
        //un errore dopo lo scambio dei file: tornano quelli di prima
        File t2 = Dichiarazioni.NuovaCartellaTemporanea();
        for (String n : Principale_DichiarazioneAnno.NomiPdf(RT, "2025")) Files.writeString(new File(t2, n).toPath(), "nuovo");
        assertThrows(IOException.class, () -> Dichiarazioni.SostituisciFile(d, t2, Principale_DichiarazioneAnno.NomiPdf(RT, "2025"), () -> {
            throw new IllegalStateException("prova");
        }));
        assertEquals(prima, d.File);
        assertTrue(integra(Dichiarazioni.Elenco().get(0)));
    }

    /** Tutto a posto per il 2025, con un credito che resta: cambiando il rimborso cambia solo il quadro RX. */
    private static List<Dichiarazioni.Dichiarazione> conCredito() {
        List<Dichiarazioni.Dichiarazione> d = preparaQuadri(rt(2025, "1000"), rw(2025, "0"));
        VersamentiF24.ScriviDichiarato(VersamentiF24.CHIAVE_RT45, 2025, new BigDecimal("500"));
        VersamentiF24.ScriviDichiarato(VersamentiF24.CHIAVE_RW8_COL2, 2025, BigDecimal.ZERO);
        VersamentiF24.ScriviDichiarato(VersamentiF24.CHIAVE_RW8_ACCONTI, 2025, BigDecimal.ONE);
        assertTrue(aggiorna().nonRiuscite().isEmpty());
        return d;
    }

    private static Principale_DichiarazioneAnno.Situazione situazione(int anno) {
        Principale_MieDichiarazioni.Dati d = Principale_MieDichiarazioni.Leggi(LocalDate.of(2026, 12, 23));
        return Principale_DichiarazioneAnno.Situa(anno, d, Principale_DichiarazioneAnno.AggiornaPdf(d), f -> f == RT ? "1:abc" : "1:def");
    }

    private static List<String> avvisi(int anno) {
        Principale_DichiarazioneAnno.Situazione s = situazione(anno);
        List<Dichiarazioni.Dichiarazione> quali = new ArrayList<>();
        for (Dichiarazioni.Dichiarazione d : new Dichiarazioni.Dichiarazione[]{s.rt(), s.rw()}) if (d != null) quali.add(d);
        return Principale_DichiarazioneAnno.AvvisiPresentata(s, s.nuove().isEmpty() ? quali : s.nuove());
    }

    @Test
    void unPdfNonRiscrittoSiDiceAncheSeCambiaSoloIlQuadroRX() throws IOException {
        Dichiarazioni.Dichiarazione rt = conCredito().get(0);
        assertEquals(List.of(), situazione(2025).pdfVecchi());
        assertEquals(List.of(), avvisi(2025));
        VersamentiF24.ScriviDichiarato(VersamentiF24.CHIAVE_RX21_COL4, 2025, new BigDecimal("100"));
        //su Windows è un PDF aperto in un altro programma: qui i file non si spostano perché la cartella è in sola lettura
        assumeTrue(rt.Cartella.setWritable(false) && !Files.isWritable(rt.Cartella.toPath()));
        try {
            assertEquals(Set.of(rt.Id()), aggiorna().nonRiuscite().keySet());
            Principale_MieDichiarazioni.Dati d = Principale_MieDichiarazioni.Leggi(LocalDate.of(2026, 12, 23));
            assertEquals(List.of(), Principale_RighiStampa.PdfNonAggiornati(2025, d), "da solo non guarda il quadro RX");
            assertEquals(List.of(RT), situazione(2025).pdfVecchi());
            Principale_DichiarazioneAnno.Voce v = percorso(2025, null).Voce(Principale_DichiarazioneAnno.Passo.DOCUMENTI);
            assertEquals(Principale_DichiarazioneAnno.StatoPasso.DA_GUARDARE, v.stato());
            assertTrue(v.testo().contains("I PDF del T/RT non hanno le risposte di adesso: non si sono potuti riscrivere"), v.testo());
            assertFalse(v.testo().contains("I PDF hanno le risposte di adesso"), v.testo());
            //prima di segnarla come presentata lo si sa, perché dopo i PDF non cambiano più
            assertEquals(1, avvisi(2025).size());
            assertTrue(avvisi(2025).get(0).startsWith("I PDF del T/RT non hanno le risposte di adesso"), avvisi(2025).toString());
        } finally {
            rt.Cartella.setWritable(true);
        }
        assertEquals(List.of(), avvisi(2025), "chiuso l'altro programma i PDF si riscrivono e non c'è niente da dire");
        assertEquals(Principale_DichiarazioneAnno.StatoPasso.FATTO, percorso(2025, null).Voce(Principale_DichiarazioneAnno.Passo.DOCUMENTI).stato());
    }

    @Test
    void unPdfNonRiscrittoSiDiceAnchePerLaNuovaVersione() throws IOException {
        for (Dichiarazioni.Dichiarazione d : conCredito()) Dichiarazioni.ImpostaDefinitiva(d, true);
        Dichiarazioni.Dichiarazione nuova = preparaQuadri(rt(2025, "1200")).get(0);
        assertEquals(List.of(), avvisi(2025));
        VersamentiF24.ScriviDichiarato(VersamentiF24.CHIAVE_RX21_COL4, 2025, new BigDecimal("100"));
        assumeTrue(nuova.Cartella.setWritable(false) && !Files.isWritable(nuova.Cartella.toPath()));
        try {
            Principale_DichiarazioneAnno.Voce v = percorso(2025, null).Voce(Principale_DichiarazioneAnno.Passo.PRESENTATA);
            assertEquals(Principale_DichiarazioneAnno.StatoPasso.DA_GUARDARE, v.stato());
            assertTrue(v.testo().contains("I PDF della nuova versione non hanno le risposte di adesso"), v.testo());
            assertTrue(avvisi(2025).get(0).startsWith("I PDF della nuova versione"), avvisi(2025).toString());
        } finally {
            nuova.Cartella.setWritable(true);
        }
        assertEquals(List.of(), avvisi(2025));
    }

    @Test
    void seIlManifestNonSiScriveNienteRisultaRiscritto() throws IOException {
        Dichiarazioni.Dichiarazione rt = conCredito().get(0);
        Dichiarazioni.Dichiarazione prima = Dichiarazioni.Leggi(rt.Cartella);
        VersamentiF24.ScriviDichiarato(VersamentiF24.CHIAVE_RX21_COL4, 2025, new BigDecimal("100"));
        //una cartella al posto del file temporaneo del manifest: i PDF si spostano e il manifest no
        File ostacolo = new File(rt.Cartella, Dichiarazioni.NOME_MANIFEST + ".tmp");
        assertTrue(ostacolo.mkdir());
        Principale_MieDichiarazioni.Dati d = Principale_MieDichiarazioni.Leggi(LocalDate.of(2026, 12, 23));
        Principale_DichiarazioneAnno.Aggiornamento a = Principale_DichiarazioneAnno.AggiornaPdf(d);
        assertEquals(Set.of(rt.Id()), a.nonRiuscite().keySet());
        Dichiarazioni.Dichiarazione inMemoria = Principale_Versamenti.Scegli(d.elenco(), RT, 2025);
        assertEquals(prima.ImprontaRighi, inMemoria.ImprontaRighi);
        assertEquals(prima.Aggiornata, inMemoria.Aggiornata);
        assertEquals(prima.File, inMemoria.File);
        assertTrue(integra(inMemoria), "i PDF di prima sono tornati al loro posto");
        assertEquals(List.of(RT), Principale_DichiarazioneAnno.Situa(2025, d, a, f -> f == RT ? "1:abc" : "1:def").pdfVecchi());
        assertTrue(ostacolo.delete());
        assertEquals(1, aggiorna().aggiornate().size(), "la volta dopo riesce");
    }

    @Test
    void ilManifestDiPrimaSiLeggeENonGuadagnaChiavi() {
        Dichiarazioni.Dichiarazione d = new Dichiarazioni.Dichiarazione();
        d.Fam = RT;
        d.Anno = "2025";
        String json = Dichiarazioni.ManifestAJson(d).toString();
        for (String chiave : List.of("fotografia", "improntaDati", "aggiornata")) assertFalse(json.contains(chiave), json);
        String impronta = d.Impronta();
        d.Fotografia = rt(2025, "1000").bozza().Fotografia;
        d.ImprontaDati = "1:abc";
        d.Aggiornata = "2026-12-23 10:00:00";
        assertEquals(impronta, d.Impronta(), "fuori dal confronto fra dichiarazioni");
        Dichiarazioni.Dichiarazione letta = Dichiarazioni.JsonAManifest(Dichiarazioni.ManifestAJson(d));
        assertEquals(FotografiaQuadri.Rt.Da(d.Fotografia).Json(), FotografiaQuadri.Rt.Da(letta.Fotografia).Json());
        assertEquals(d.ImprontaDati, letta.ImprontaDati);
        assertEquals(d.Aggiornata, letta.Aggiornata);
    }

    // ------------------------------------------------------------------------------------------------ impronta dei dati
    private static String[] movimento(String data, String qta) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = data.replaceAll("\\D", "") + "00_Prova_001_001_AC";
        v[1] = data;
        v[3] = "Prova";
        v[11] = "BTC";
        v[13] = qta;
        return v;
    }

    @Test
    void lImprontaCambiaSoloConQuelloCheEntraNelCalcolo() throws Exception {
        DatabaseH2.Mappa_Wallet_Gruppo.put("Prova", "Wallet 01");
        List<String[]> mov = new ArrayList<>(List.of(movimento("2025-03-01 10:00", "1"), movimento("2026-03-01 10:00", "2")));
        Map<String, String> opzioni = Map.of("LiFo", "per gruppo wallet");
        String prima = Principale_DichiarazioneAnno.ImprontaDati(2025, mov, opzioni);
        assertEquals(prima, Principale_DichiarazioneAnno.ImprontaDati(2025, mov, opzioni));
        assertTrue(prima.startsWith("1:"));
        //una nota, un documento, un movimento dell'anno dopo: niente da ricalcolare
        mov.get(0)[21] = "nota";
        mov.get(0)[41] = "12";
        mov.get(1)[13] = "3";
        mov.add(movimento("2026-04-01 10:00", "9"));
        DatabaseH2.Mappa_Wallet_Gruppo.put("Altro", "Wallet 02");
        assertEquals(prima, Principale_DichiarazioneAnno.ImprontaDati(2025, mov, opzioni));
        assertNotEquals(Principale_DichiarazioneAnno.ImprontaDati(2026, mov, opzioni), prima);
        //la quantità, un'opzione, il gruppo del wallet, un prezzo a mano
        assertNotEquals(prima, Principale_DichiarazioneAnno.ImprontaDati(2025, mov, Map.of("LiFo", "sulla totalità dei wallet")));
        mov.get(0)[13] = "1.5";
        String conQta = Principale_DichiarazioneAnno.ImprontaDati(2025, mov, opzioni);
        assertNotEquals(prima, conQta);
        DatabaseH2.Mappa_Wallet_Gruppo.put("Prova", "Wallet 03");
        String conGruppo = Principale_DichiarazioneAnno.ImprontaDati(2025, mov, opzioni);
        assertNotEquals(conQta, conGruppo);
        try (Statement st = DatabaseH2.connectionPersonale.createStatement()) {
            st.execute("INSERT INTO GRUPPO_PERIODO_RW (Gruppo_Tipo_Prog, Gruppo, TipoRigo, Progressivo) VALUES ('x', 'Wallet 03', 'CRYPTO', 1)");
        }
        assertNotEquals(conGruppo, Principale_DichiarazioneAnno.ImprontaDati(2025, mov, opzioni));
    }

    /** Un prezzo delle pool DEX arrivato in cache dopo il calcolo non è una modifica dell'utente, accendere o spegnere l'opzione sì. */
    @Test
    void ilPrimoPrezzoDellePoolNonFaRisultareDaAggiornare() {
        List<String[]> mov = List.<String[]>of(movimento("2025-03-01 10:00", "1"));
        try {
            for (Dichiarazioni.Famiglia fam : List.of(Dichiarazioni.Famiglia.RT, Dichiarazioni.Famiglia.RW)) {
                String[] impronte = new String[3];
                for (int i = 0; i < 3; i++) {
                    DatabaseH2.Pers_Opzioni_Scrivi(PrezziPoolDex.OPZIONE, i == 2 ? "NO" : "SI");
                    Map<String, String> o = new java.util.LinkedHashMap<>(Map.of("LiFo", "per gruppo wallet"));
                    //come il manifest: la voce c'è solo quando la cache ha un prezzo dell'anno
                    if (i == 1) o.put(Principale.NOME_OPZIONE_POOL_DEX, "Sì");
                    Principale_DichiarazioneAnno.OpzioniDellImpronta(fam, o);
                    impronte[i] = Principale_DichiarazioneAnno.ImprontaDati(2025, mov, o);
                }
                assertEquals(impronte[0], impronte[1], fam + ": prima e dopo il primo prezzo delle pool");
                assertNotEquals(impronte[0], impronte[2], fam + ": opzione spenta dopo il calcolo");
            }
        } finally {
            DatabaseH2.Pers_Opzioni_Scrivi(PrezziPoolDex.OPZIONE, "NO");
        }
    }

    @Test
    void senzaUnImprontaConfrontabileNonSiDiceNiente() {
        Dichiarazioni.Dichiarazione d = new Dichiarazioni.Dichiarazione();
        assertFalse(Principale_DichiarazioneAnno.DatiCambiati(d, "1:abc"), "archiviata da una versione che non la scriveva");
        d.ImprontaDati = "9:abc";
        assertFalse(Principale_DichiarazioneAnno.DatiCambiati(d, "1:abc"), "scritta da una versione più nuova");
        d.ImprontaDati = "1:abc";
        assertFalse(Principale_DichiarazioneAnno.DatiCambiati(d, "1:abc"));
        assertTrue(Principale_DichiarazioneAnno.DatiCambiati(d, "1:abd"));
    }

    // ------------------------------------------------------------------------------------------------ i passi
    private static Principale_DichiarazioneAnno.Percorso percorso(int anno, String improntaDati) {
        Principale_MieDichiarazioni.Dati d = Principale_MieDichiarazioni.Leggi(LocalDate.of(2026, 12, 23));
        Principale_DichiarazioneAnno.Aggiornamento a = Principale_DichiarazioneAnno.AggiornaPdf(d);
        Principale_MieDichiarazioni.Riquadro r = Principale_MieDichiarazioni.ConAnniDaPreparare(d, List.of(anno)).stream().filter(x -> x.anno() == anno).findFirst().orElseThrow();
        return Principale_DichiarazioneAnno.Calcola(r, Principale_DichiarazioneAnno.Situa(anno, d, a, f -> improntaDati == null ? f == RT ? "1:abc" : "1:def" : improntaDati));
    }

    @Test
    void iPassiVannoDallaPreparazioneAllaPresentazione() throws IOException {
        Principale_DichiarazioneAnno.Percorso p = percorso(2025, null);
        assertEquals(Principale_DichiarazioneAnno.Azione.PREPARA, p.azione());
        assertEquals(Principale_DichiarazioneAnno.StatoPasso.DA_FARE, p.Voce(Principale_DichiarazioneAnno.Passo.MODELLO).stato());
        assertEquals(Principale_DichiarazioneAnno.StatoPasso.ATTESA, p.Voce(Principale_DichiarazioneAnno.Passo.DATI).stato());

        assertTrue(Principale_DichiarazioneAnno.ScriviModello(2025, Principale_RiepilogoCompilazione.Modello.M730));
        assertEquals(Principale_RiepilogoCompilazione.Modello.M730, Principale_DichiarazioneAnno.Modello(2025));
        preparaQuadri(rt(2025, "9000"), rw(2025, "0"));
        p = percorso(2025, null);
        assertEquals(Principale_DichiarazioneAnno.StatoPasso.FATTO, p.Voce(Principale_DichiarazioneAnno.Passo.MODELLO).stato());
        assertEquals(Principale_DichiarazioneAnno.StatoPasso.FATTO, p.Voce(Principale_DichiarazioneAnno.Passo.QUADRI).stato());
        assertEquals(Principale_DichiarazioneAnno.StatoPasso.DA_FARE, p.Voce(Principale_DichiarazioneAnno.Passo.DATI).stato());
        assertTrue(p.Voce(Principale_DichiarazioneAnno.Passo.DOCUMENTI).testo().contains("INCOMPLETA"));
        assertEquals(Principale_DichiarazioneAnno.Azione.RISPONDI, p.azione());

        for (String k : List.of(VersamentiF24.CHIAVE_RT45, VersamentiF24.CHIAVE_RW8_COL2)) VersamentiF24.ScriviDichiarato(k, 2025, BigDecimal.ZERO);
        VersamentiF24.ScriviDichiarato(VersamentiF24.CHIAVE_RW8_ACCONTI, 2025, BigDecimal.ONE);
        VersamentiF24.ScriviDichiarato(VersamentiF24.CHIAVE_RT90, 2025, new BigDecimal("2340"));
        p = percorso(2025, null);
        assertEquals(Principale_DichiarazioneAnno.StatoPasso.FATTO, p.Voce(Principale_DichiarazioneAnno.Passo.DATI).stato(), p.toString());
        assertEquals(Principale_DichiarazioneAnno.StatoPasso.FATTO, p.Voce(Principale_DichiarazioneAnno.Passo.DOCUMENTI).stato(), p.toString());
        assertEquals(Principale_DichiarazioneAnno.Azione.APRI, p.azione());

        //un movimento cambiato dopo il calcolo
        p = percorso(2025, "1:zzz");
        assertEquals(Principale_DichiarazioneAnno.Azione.AGGIORNA, p.azione());
        assertEquals(Principale_DichiarazioneAnno.StatoPasso.DA_RIFARE, p.Voce(Principale_DichiarazioneAnno.Passo.QUADRI).stato());

        for (Dichiarazioni.Dichiarazione d : Dichiarazioni.Elenco()) Dichiarazioni.ImpostaDefinitiva(d, true);
        p = percorso(2025, "1:zzz");
        assertTrue(p.presentata());
        assertEquals(Principale_DichiarazioneAnno.Azione.NESSUNA, p.azione(), "una presentata non si aggiorna da sola");
        assertFalse(p.Voce(Principale_DichiarazioneAnno.Passo.PRESENTATA).testo().contains("nuova versione"));
        preparaQuadri(rt(2025, "8000"), rw(2025, "0"));
        assertTrue(percorso(2025, null).Voce(Principale_DichiarazioneAnno.Passo.PRESENTATA).testo().contains("nuova versione"));
        assertEquals(Principale_DichiarazioneAnno.StatoPasso.FATTO, percorso(2025, null).Voce(Principale_DichiarazioneAnno.Passo.PRESENTATA).stato());
        //anche la nuova versione dice quando i movimenti sono cambiati dopo il suo calcolo
        Principale_DichiarazioneAnno.Voce vecchia = percorso(2025, "1:zzz").Voce(Principale_DichiarazioneAnno.Passo.PRESENTATA);
        assertEquals(Principale_DichiarazioneAnno.StatoPasso.DA_GUARDARE, vecchia.stato());
        assertTrue(vecchia.testo().contains("sono cambiati dei movimenti"), vecchia.testo());
        for (Principale_DichiarazioneAnno.Voce v : percorso(2025, null).voci()) assertFalse(v.testo().contains(";"), v.testo());
    }

    @Test
    void conUnQuadroSoloSiPreparaLAltro() {
        preparaQuadri(rw(2025, "0"));
        for (String k : List.of(VersamentiF24.CHIAVE_RW8_COL2)) VersamentiF24.ScriviDichiarato(k, 2025, BigDecimal.ZERO);
        VersamentiF24.ScriviDichiarato(VersamentiF24.CHIAVE_RW8_ACCONTI, 2025, BigDecimal.ONE);
        Principale_DichiarazioneAnno.Percorso p = percorso(2025, null);
        assertEquals(Principale_DichiarazioneAnno.Azione.PREPARA, p.azione());
        assertTrue(p.Voce(Principale_DichiarazioneAnno.Passo.QUADRI).testo().contains("Manca il T/RT."), p.toString());
        assertEquals(Principale_DichiarazioneAnno.StatoPasso.ATTESA, p.Voce(Principale_DichiarazioneAnno.Passo.DATI).stato(), "il resto si chiede con il T/RT");
    }

    @Test
    void gliAnniVannoDalPrimoMovimentoAllAnnoScorso() {
        List<String[]> mov = List.of(movimento("2021-03-01 10:00", "1"), movimento("2024-03-01 10:00", "2"), movimento("2026-03-01 10:00", "2"));
        assertEquals(List.of(2021, 2022, 2023, 2024, 2025), Principale_DichiarazioneAnno.Anni(mov, List.of(), 2026), "anche quelli in mezzo senza movimenti, non quello in corso");
        assertEquals(List.of(), Principale_DichiarazioneAnno.Anni(List.of(), List.of(), 2026));
        assertEquals(List.of(2019), Principale_DichiarazioneAnno.Anni(List.of(), List.of(rt(2019, "1").bozza()), 2026));
    }

    @Test
    void laSceltaDeiDocumentiSiRipropone() {
        Dichiarazioni.Dichiarazione d = rt(2025, "1").bozza();
        assertEquals(-1, Principale_DichiarazioneAnno.SceltaDocumentiDiPrima(List.of(), "2025"));
        d.DocumentiInclusi = Dichiarazioni.INCLUSI_TUTTI;
        d.GiustificativiInclusi = true;
        assertEquals(7, Principale_DichiarazioneAnno.SceltaDocumentiDiPrima(List.of(d), "2025"));
        d.DocumentiInclusi = Dichiarazioni.INCLUSI_NESSUNO;
        d.GiustificativiInclusi = false;
        assertEquals(0, Principale_DichiarazioneAnno.SceltaDocumentiDiPrima(List.of(d), "2025"));
        assertEquals(Set.of(), Set.copyOf(Principale_DichiarazioneAnno.InPreparazione(List.of(d), RW, "2025")));
    }
}
