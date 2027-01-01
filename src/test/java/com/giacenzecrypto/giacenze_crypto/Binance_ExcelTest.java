package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.*;

import com.giacenzecrypto.giacenze_crypto.Importazioni_Gestione.VoceImport;
import com.giacenzecrypto.giacenze_crypto.Principale_CaricaFile.FileScelto;
import com.giacenzecrypto.giacenze_crypto.Principale_CaricaFile.Stato;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import java.util.zip.GZIPOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Le transazioni di Binance scaricate in Excel ({@link Binance_Excel}): devono dare gli stessi movimenti del CSV. La forma del foglio è quella di un file vero del 31/12/2026
 * (titolo, dati del titolare, colonne unite a due a due, testo nelle celle), i dati sono inventati.
 */
class Binance_ExcelTest {

    @TempDir
    static Path cartella;
    private static List<VoceImport> voci;

    private static final String TESTA = "User ID,Time,Account,Operation,Coin,Change,Remark";
    /** Ora italiana d'estate, scritta a UTC+1: lo scostamento è fisso. */
    private static final String[][] DATI = {
        {"10000001", "2025-07-03 08:15:01", "Spot", "Deposit", "USDC", "310", ""},
        {"10000001", "2025-07-03 09:20:11", "Spot", "Binance Convert", "USDC", "-105", ""},
        {"10000001", "2025-07-03 09:20:11", "Spot", "Binance Convert", "BTC", "0.00122", ""},
        {"10000001", "2025-07-08 09:17:20", "Spot", "Simple Earn Flexible Interest", "USDC", "0.00000025", "Binance Earn"},
        {"10000001", "2025-07-09 23:30:00", "Spot", "Withdraw", "USDC", "-20", "Withdraw fee is included, \"demo\""},
    };

    @BeforeAll
    static void apre() throws Exception {
        VarStatiche.setWorkingDirectory(cartella + "/");
        for (String c : new String[] {"import", "importmappe"}) {
            Path a = cartella.resolve("config/" + c);
            Files.createDirectories(a);
            try (Stream<Path> f = Files.list(Path.of("config/" + c))) {
                for (Path x : f.toList()) Files.copy(x, a.resolve(x.getFileName()));
            }
        }
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
        VarCondivise.CompilaMappaChain();
        VarCondivise.CompilaMappaRetiSupportate();
        voci = Importazioni_Gestione.RaccogliEstrazioni().values().stream().flatMap(List::stream).toList();
    }

    @AfterAll
    static void chiude() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @BeforeEach
    void pulisce() {
        Principale.MappaCryptoWallet.clear();
        Importazioni.AzzeraContatori();
    }

    // ------------------------------------------------------------------------------------------------ un foglio come quello di Binance

    private static String testo(String colonna, int riga, String v) {
        String t = v.replace("&", "&amp;").replace("<", "&lt;");
        return "<c r=\"" + colonna + riga + "\" s=\"1\"" + (v.isEmpty() ? "></c>" : " t=\"inlineStr\"><is><t>" + t + "</t></is></c>");
    }

    /** Le righe sopra la tabella, con i dati di chi ha scaricato il file. */
    private static String sopra(String periodo) {
        return "<row r=\"2\">" + testo("L", 2, "www.binance.com") + "</row><row r=\"3\">" + testo("C", 3, "Transaction History") + "</row>"
                + "<row r=\"5\">" + testo("C", 5, "Name") + testo("D", 5, "TIZIO INVENTATO") + testo("F", 5, "Email") + testo("G", 5, "tizio@example.com") + testo("I", 5, "Address") + testo("J", 5, "VIA DI PROVA, 1 (XX)") + "</row>"
                + "<row r=\"6\">" + testo("C", 6, "User ID") + testo("D", 6, "10000001") + testo("F", 6, periodo) + testo("G", 6, "2025-07-01 to 2025-07-31") + "</row><row r=\"8\"><c r=\"C8\" s=\"1\"></c></row>";
    }

    private static final String[] COLONNE = {"C", "D", "F", "G", "I", "J", "L"};

    private static String tabella(String testa, String[][] dati) {
        StringBuilder s = new StringBuilder();
        int n = 10;
        String[][] tutte = Stream.concat(Stream.<String[]>of(testa.split(",")), Stream.of(dati)).toArray(String[][]::new);
        for (String[] r : tutte) {
            s.append("<row r=\"").append(n).append("\">").append(testo("B", n, ""));
            for (int i = 0; i < r.length; i++) s.append(testo(COLONNE[i], n, r[i]));
            s.append("</row>");
            n++;
        }
        return s.toString();
    }

    private static String foglio(String righe) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><dimension ref=\"A1\"/><sheetData>\n" + righe
                + "</sheetData><mergeCells count=\"1\"><mergeCell ref=\"D10:E10\"/></mergeCells></worksheet>";
    }

    /** Uno zip con le voci date, nome e contenuto alternati. */
    private static byte[] zip(String... voci) throws Exception {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        try (ZipOutputStream z = new ZipOutputStream(b)) {
            z.putNextEntry(new ZipEntry("xl/workbook.xml"));
            z.write("<workbook/>".getBytes(StandardCharsets.UTF_8));
            for (int i = 0; i < voci.length; i += 2) {
                z.putNextEntry(new ZipEntry(voci[i]));
                z.write(voci[i + 1].getBytes(StandardCharsets.UTF_8));
            }
        }
        return b.toByteArray();
    }

    private static byte[] excel(String... righeDeiFogli) throws Exception {
        String[] v = new String[righeDeiFogli.length * 2];
        for (int i = 0; i < righeDeiFogli.length; i++) {
            v[i * 2] = "xl/worksheets/sheet" + (i + 1) + ".xml";
            v[i * 2 + 1] = foglio(righeDeiFogli[i]);
        }
        return zip(v);
    }

    private static byte[] excel() throws Exception {
        return excel(sopra("Period(UTC+1)") + tabella(TESTA, DATI));
    }

    private static File scrivi(String nome, byte[] contenuto) throws Exception {
        return Files.write(cartella.resolve(nome), contenuto).toFile();
    }

    private static Binance_Excel.Foglio leggi(byte[] b) throws Exception {
        return Binance_Excel.Leggi(new ByteArrayInputStream(b));
    }

    private static final List<String> RIGHE = List.of(TESTA,
            "10000001,2025-07-03 08:15:01,Spot,Deposit,USDC,310,",
            "10000001,2025-07-03 09:20:11,Spot,Binance Convert,USDC,-105,",
            "10000001,2025-07-03 09:20:11,Spot,Binance Convert,BTC,0.00122,",
            "10000001,2025-07-08 09:17:20,Spot,Simple Earn Flexible Interest,USDC,0.00000025,Binance Earn",
            "10000001,2025-07-09 23:30:00,Spot,Withdraw,USDC,-20,\"Withdraw fee is included, demo\"");

    // ------------------------------------------------------------------------------------------------ la lettura

    /** Le righe scartate si possono segnalare all'autore: nome, email e indirizzo non devono arrivarci. */
    @Test
    void diventaLeRigheDelCsvSenzaIDatiDelTitolare() throws Exception {
        Binance_Excel.Foglio f = leggi(excel());
        assertEquals(RIGHE, f.righe());
        assertEquals("UTC+01:00", f.fuso());
        String tutto = String.join("\n", f.righe());
        for (String x : new String[] {"TIZIO", "example.com", "VIA DI PROVA", "Period"}) assertFalse(tutto.contains(x), x);
    }

    @Test
    void ilFusoDellIntestazioneVinceEUnoCheMancaRestaVuoto() throws Exception {
        assertEquals("UTC+02:00", leggi(excel(sopra("Period(UTC+1)") + tabella(TESTA.replace("Time", "Time(UTC+2)"), DATI))).fuso());
        assertEquals("UTC", leggi(excel(tabella("User_ID,UTC_Time,Account,Operation,Coin,Change,Remark", DATI).replace("UTC_Time", "Time(UTC)"))).fuso());
        Binance_Excel.Foglio senza = leggi(excel(sopra("Period") + tabella("User_ID,UTC_Time,Account,Operation,Coin,Change,Remark", DATI)));
        assertNull(senza.fuso());
        assertEquals(RIGHE, senza.righe(), "i nomi di colonna dei file più vecchi");
    }

    /** LibreOffice ed Excel, salvando, spostano i testi in un elenco comune: restano testi, quindi il file si legge ancora. */
    @Test
    void unFileRisalvatoSenzaCambiarloSiLegge() throws Exception {
        String f = foglio("<row r=\"1\"><c r=\"A1\" t=\"s\"><v>1</v></c><c r=\"B1\" t=\"s\"><v>0</v></c><c r=\"C1\" t=\"s\"><v>2</v></c><c r=\"D1\" t=\"s\"><v>3</v></c><c r=\"E1\" t=\"s\"><v>4</v></c>"
                + "<c r=\"F1\" t=\"s\"><v>5</v></c><c r=\"G1\" t=\"s\"><v>6</v></c></row><row r=\"2\"><c r=\"A2\" t=\"s\"><v>7</v></c><c r=\"B2\" t=\"s\"><v>8</v></c><c r=\"E2\" t=\"str\"><v>BTC</v></c></row>");
        String t = "<sst><si><t>User ID</t></si><si><t>Time</t></si><si><t>Account</t></si><si><t>Operation</t></si><si><t>Coin</t></si><si><t>Change</t></si><si><t>Remark</t></si>"
                + "<si><t>2025-07-03 08:15:01</t></si><si><r><t>1000</t></r><r><t>0001</t></r></si></sst>";
        List<String> attese = List.of(TESTA, "10000001,2025-07-03 08:15:01,,,BTC,,");
        assertEquals(attese, leggi(zip("xl/worksheets/sheet1.xml", f, "xl/sharedStrings.xml", t)).righe(), "le colonne si trovano per nome, i testi possono venire dopo");
        assertEquals(attese, leggi(zip("xl/sharedStrings.xml", t, "xl/worksheets/sheet1.xml", f)).righe());
    }

    @Test
    void piuFogliSiUniscono() throws Exception {
        String uno = sopra("Period(UTC+1)") + tabella(TESTA, new String[][] {DATI[0]}), due = sopra("Period(UTC+1)") + tabella(TESTA, new String[][] {DATI[3]});
        assertEquals(List.of(TESTA, RIGHE.get(1), RIGHE.get(4)), leggi(excel(uno, due)).righe());
        assertEquals(List.of(TESTA, RIGHE.get(1)), leggi(excel(uno, "")).righe(), "un foglio vuoto non conta");
    }

    /** Nel dubbio «serve il CSV», mai una parte delle righe. */
    @Test
    void quelloCheNonSiLeggePerInteroNonSiLegge() throws Exception {
        String buono = sopra("Period(UTC+1)") + tabella(TESTA, DATI);
        assertNull(leggi(excel(buono.replace("t=\"inlineStr\"><is><t>-105</t></is></c>", "><v>-105</v></c>"))), "un numero di Excel: il file è stato modificato");
        assertNull(leggi(excel(buono, "<row r=\"1\">" + testo("A", 1, "seguito senza intestazione") + "</row>")), "un secondo foglio che non si capisce");
        assertNull(leggi(excel(buono, sopra("Period(UTC+2)") + tabella(TESTA, DATI))), "due fusi");
        assertNull(leggi(excel(sopra("Period(UTC+1)") + tabella(TESTA.replace("Change", "Amount"), DATI))), "manca una colonna");
        assertNull(leggi(excel("")), "nessuna riga");
        assertNull(leggi(zip("xl/worksheets/sheet1.xml", foglio(buono).substring(0, 900))), "foglio troncato");
        assertNull(leggi(zip("xl/worksheets/sheet1.xml", foglio(buono).replace("<worksheet", "<!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/hostname\">]><worksheet").replace("<t>310</t>", "<t>&e;</t>"))), "niente entità esterne");
        byte[] meta = excel();
        assertNull(leggi(java.util.Arrays.copyOf(meta, meta.length / 3)), "zip troncato");
        assertNull(Binance_Excel.Leggi(cartella.resolve("non c'è.xlsx").toFile()));
    }

    @Test
    void unFileDiTestoRestaDaLeggereDallInizio() throws Exception {
        ByteArrayInputStream in = new ByteArrayInputStream((TESTA + "\n").getBytes(StandardCharsets.UTF_8));
        assertNull(Binance_Excel.Leggi(in));
        assertEquals(TESTA + "\n", new String(in.readAllBytes(), StandardCharsets.UTF_8));
    }

    // ------------------------------------------------------------------------------------------------ l'importazione

    private static VoceImport voce(String nome) {
        return voci.stream().filter(v -> v.isJson() ? v.fileJson.getName().equals(nome + ".json") : v.isNativo(nome)).findFirst().orElseThrow();
    }

    private static List<String> chiavi(ProvaConfigurazioneImport.Lettura l) {
        assertNull(l.errore());
        assertEquals(List.of(), l.righeScartate());
        return l.movimenti().stream().map(v -> Importazioni.F_buildKeyMovimento(v) + "|" + v[1] + "|" + v[5] + "|" + v[7] + "|" + v[21]).toList();
    }

    /** Il fuso è quello scritto nel file, anche se il nome non lo dice o l'utente ne ha scelto un altro. */
    @Test
    void gliStessiMovimentiDelCsv() throws Exception {
        File json = voce("Binance CSV").fileJson, csv = scrivi("stesse righe.csv", ("\uFEFF" + String.join("\r\n", RIGHE) + "\r\n").getBytes(StandardCharsets.UTF_8));
        List<String> attesi = chiavi(ProvaConfigurazioneImport.LeggiMovimenti(json, csv, null, "UTC+1", false));
        assertEquals(4, attesi.size());
        assertTrue(attesi.get(0).contains("2025-07-03 09:15"), "le 8:15 a UTC+1 sono le 9:15 in Italia: " + attesi.get(0));
        for (String fuso : new String[] {"UTC", "UTC+8", null}) {
            ProvaConfigurazioneImport.Lettura l = ProvaConfigurazioneImport.LeggiMovimenti(json, scrivi("senza fuso.xlsx", excel()), null, fuso, false);
            assertEquals(attesi, chiavi(l), "fuso " + fuso);
            assertEquals("UTC+01:00", l.fuso());
            assertEquals(5, l.righeLette());
        }
    }

    private static FileScelto scelto(File f, VoceImport v) {
        FileScelto s = new FileScelto(f);
        s.possibili = Principale_CaricaFile.Riconosci(f, voci);
        s.voce = v != null ? v : s.possibili.size() == 1 ? s.possibili.get(0) : null;
        s.detto = v != null;
        s.Controlla(List.of());
        s.inLettura = false;
        return s;
    }

    @Test
    void caricaUnFileLoRiconosceELoControlla() throws Exception {
        for (String nome : new String[] {"Binance-Transaction-History-demo(UTC+1).xlsx", "rinominato.csv"}) {
            FileScelto s = scelto(scrivi(nome, excel()), null);
            assertEquals("Binance CSV.json", s.voce.fileJson.getName(), nome);
            assertNull(s.foglio);
            assertEquals(Stato.PRONTO, s.Stato());
            assertTrue(s.Pronto());
            assertEquals(4, s.controllo.nuovi().size());
            assertEquals("UTC+01:00", s.controllo.fuso());
        }
        assertEquals(Stato.FOGLIO, scelto(scrivi("altro.xlsx", excel("<row r=\"1\">" + testo("A", 1, "Altro") + "</row>")), null).Stato());
    }

    /** Gli importatori interni aprono il file per conto loro: leggerebbero i byte dello zip come righe. */
    @Test
    void conUnImportatoreInternoNonSiImporta() throws Exception {
        for (String tipo : new String[] {Importazioni_Gestione.NAT_BINANCE_REPORT, Importazioni_Gestione.NAT_BINANCE_DUAL_INVESTMENT}) {
            FileScelto s = scelto(scrivi("interno.xlsx", excel()), voce(tipo));
            assertEquals(Stato.ILLEGGIBILE, s.Stato(), tipo);
            assertFalse(s.Pronto());
            assertEquals("Il file è un Excel, questo tipo si legge solo in CSV", s.Fatti());
        }
        assertEquals(0, Importazioni.TrasazioniSconosciute);
    }

    /** Nella Gestione documentale si vede come il CSV, senza le righe del titolare. */
    @Test
    void lAnteprimaDelDocumentoEQuellaDelCsv() throws Exception {
        File gz = cartella.resolve("1_binance.xlsx.gz").toFile();
        try (GZIPOutputStream o = new GZIPOutputStream(new FileOutputStream(gz))) {
            o.write(excel());
        }
        Principale_AnteprimaDocumento.Anteprima a = Principale_AnteprimaDocumento.Leggi(gz, Principale_AnteprimaDocumento.Tipo.TABELLA);
        assertArrayEquals(TESTA.split(","), a.colonne());
        assertEquals(5, a.righe().size());
        assertEquals("Withdraw fee is included, demo", a.righe().get(4)[6]);
        assertEquals(0, a.prima());
    }
}
