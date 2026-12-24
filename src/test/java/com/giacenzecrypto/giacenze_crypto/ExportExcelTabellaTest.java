package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * {@link Funzioni#Export_ScriviExcelDaTabella}: una cella {@code null} del model non deve far fallire
 * l'export. Il caso reale sono i dettagli RW, il cui model ha 18 colonne ("Stato estero" in coda) mentre
 * le righe CRYPTO hanno 17 campi: {@code DefaultTableModel.addRow} completa la riga con {@code null}, e
 * fino al 2026-10-16 il {@code toString()} su quella cella interrompeva l'export lasciando un file da 0 byte.
 */
class ExportExcelTabellaTest {

    @TempDir
    Path cartella;

    private static String contenuto(ZipFile zip, String nome) throws Exception {
        ZipEntry voce = zip.getEntry(nome);
        assertNotNull(voce, "manca " + nome + " nel file xlsx");
        try (InputStream in = zip.getInputStream(voce)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void rigaPiuCortaDelModelVieneEsportataConLaCellaVuota() throws Exception {
        String[] colonne = new String[18];
        for (int i = 0; i < colonne.length; i++) colonne[i] = "Col" + i;
        DefaultTableModel model = new DefaultTableModel(colonne, 0);
        String[] rigaCrypto = new String[17];
        for (int i = 0; i < rigaCrypto.length; i++) rigaCrypto[i] = "v" + i;
        rigaCrypto[2] = "<html>Mon. <br>Inizio</html>";
        model.addRow(rigaCrypto);
        assertNull(model.getValueAt(0, 17), "premessa: addRow completa la riga corta con null");

        JTable tabella = new JTable(model);
        tabella.setName("RW_Tabella_Dettagli");
        File f = cartella.resolve("Tabella.xlsx").toFile();

        Funzioni.Export_ScriviExcelDaTabella(tabella, f);

        assertTrue(f.length() > 0, "il file non deve essere vuoto");
        try (ZipFile zip = new ZipFile(f)) {
            String foglio = contenuto(zip, "xl/worksheets/sheet1.xml");
            String testi = contenuto(zip, "xl/sharedStrings.xml");
            assertTrue(foglio.contains("r=\"Q2\""), "la riga dati deve arrivare almeno alla colonna 17");
            assertTrue(testi.contains("v16"), "l'ultimo campo valorizzato deve essere esportato");
            assertTrue(testi.contains("Mon. Inizio"), "l'HTML delle celle va ripulito");
            assertTrue(testi.contains("Col17"), "l'intestazione della colonna in piu' resta");
        }
    }

    private static String cella(String foglio, String nome) {
        Matcher m = Pattern.compile("<c r=\"" + nome + "\"([^>]*)><v>([^<]*)</v>").matcher(foglio);
        assertTrue(m.find(), "manca la cella " + nome);
        return m.group(2) + (m.group(1).contains("t=\"n\"") ? " numero" : " testo") + (m.group(1).contains(" s=") ? " con formato" : "");
    }

    /**
     * Una data nell'Excel è una data vera col formato italiano (in Excel si ordina e si filtra), non un testo: come testo italiano
     * andrebbe in ordine di giorno del mese. Una data che non esiste e una data in mezzo a una frase restano testo.
     */
    @Test
    void leDateSonoDateVereColFormatoItaliano() throws Exception {
        DefaultTableModel model = new DefaultTableModel(new String[]{"D", "O", "S", "I", "Testo", "Vecchia", "Errata", "Vuota"}, 0);
        model.addRow(new String[]{"2026-12-23", "2026-12-23 00:00", "2026-12-23 14:02:31", "05/01/2025", "Chiusa il 2025-04-01", "1899-05-01",
            "2025-12-31 23:59:99", ""});
        File f = cartella.resolve("Date.xlsx").toFile();
        Funzioni.Export_ScriviExcelDaTabella(new JTable(model), f);
        try (ZipFile zip = new ZipFile(f)) {
            String foglio = contenuto(zip, "xl/worksheets/sheet1.xml"), testi = contenuto(zip, "xl/sharedStrings.xml"), stili = contenuto(zip, "xl/styles.xml");
            //46379 è il numero di Excel del 23/12/2026, 14:02:31 sono 50551 secondi su 86400
            assertEquals("46379.00000 numero con formato", cella(foglio, "A2"));
            assertEquals("46379.000000000000 numero con formato", cella(foglio, "B2"));
            assertEquals("46379.585081018519 numero con formato", cella(foglio, "C2"));
            assertEquals("45662.00000 numero con formato", cella(foglio, "D2"));
            for (String formato : List.of("dd/mm/yyyy", "dd/mm/yyyy hh:mm", "dd/mm/yyyy hh:mm:ss")) {
                assertTrue(stili.contains("formatCode=\"" + formato + "\""), formato);
            }
            for (String c : List.of("E2", "F2", "G2", "H2")) assertTrue(cella(foglio, c).endsWith(" testo"), c);
            assertTrue(testi.contains("Chiusa il 01/04/2025"), testi);
            assertTrue(testi.contains("01/05/1899"), "prima del 1900 Excel non ha date");
            //Una colonna troppo stretta mostrerebbe ######## al posto della data: servono 10 e 19 caratteri
            assertTrue(larghezza(foglio, 1) >= 10 && larghezza(foglio, 3) >= 19, foglio.substring(0, 900));
        }
    }

    /** Chi scrive un Excel nuovo passa da {@link DataExcel}, altrimenti le sue date tornano testi nel formato dei dati. */
    @Test
    void ogniExcelScriveLeDateNelloStessoModo() throws Exception {
        try (java.util.stream.Stream<Path> file = java.nio.file.Files.list(Path.of("src/main/java/com/giacenzecrypto/giacenze_crypto"))) {
            for (Path p : (Iterable<Path>) file.filter(x -> x.toString().endsWith(".java"))::iterator) {
                String sorgente = new String(java.nio.file.Files.readAllBytes(p), StandardCharsets.UTF_8);
                if (sorgente.contains("new Workbook(")) assertTrue(sorgente.contains("DataExcel.Scrivi("), p.getFileName().toString());
            }
        }
    }

    private static double larghezza(String foglio, int colonna) {
        Matcher m = Pattern.compile("<col min=\"" + colonna + "\" max=\"" + colonna + "\" width=\"([^\"]+)\"").matcher(foglio);
        assertTrue(m.find(), "la colonna " + colonna + " non ha una larghezza");
        return Double.parseDouble(m.group(1));
    }
}
