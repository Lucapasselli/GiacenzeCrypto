package com.giacenzecrypto.giacenze_crypto;

import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.util.List;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.SortOrder;
import javax.swing.RowSorter;
import javax.swing.TransferHandler;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Le date delle tabelle si vedono, si cercano e si copiano in formato italiano, ma nel model restano ISO: è quello che le tiene in
 * ordine e che il programma rilegge.
 */
class DateItalianeTabelleTest {

    @BeforeAll
    static void registra() {
        FontApplicazione.Registra();
    }

    private static JTable Tabella() {
        JTable t = new JTable(new DefaultTableModel(new Object[][]{
            {"2026-02-01 08:00:00", "acquisto"},
            {"2025-12-31 23:59:59", "vendita"},
            {"2026-01-15", "deposito"}}, new String[]{"Data", "Tipo"}));
        Tabelle.Tabelle_ApplicaHeaderBoldCentrato(t);
        return t;
    }

    private static String Mostrato(JTable t, int riga, int colonna) {
        return ((JLabel) t.prepareRenderer(t.getCellRenderer(riga, colonna), riga, colonna)).getText();
    }

    @Test
    void siGiranoLeDateNonQuelloCheCiSomiglia() {
        assertEquals("23/12/2026", FunzioniDate.DataItaliana("2026-12-23"));
        assertEquals("23/12/2026 14:02", FunzioniDate.DataItaliana("2026-12-23 14:02"));
        assertEquals("23/12/2026 14:02:31", FunzioniDate.DataItaliana("2026-12-23 14:02:31"));
        assertEquals("dal 20/02/2026 al 19/05/2026", FunzioniDate.DataItaliana("dal 2026-02-20 al 2026-05-19"));
        assertEquals("dal 20/02/2026, aperta", FunzioniDate.DataItaliana("dal 2026-02-20, aperta"));
        assertEquals("07/11/2026 / 27/11/2026", FunzioniDate.DataItaliana("2026-11-07 / 2026-11-27"));
        //In mezzo a un testo, semplice o HTML
        assertEquals("23/12/2026 14:02:31 (versione 1.0)", FunzioniDate.DataItaliana("2026-12-23 14:02:31 (versione 1.0)"));
        assertEquals("Rimborso del 23/12/2026.", FunzioniDate.DataItaliana("Rimborso del 2026-12-23."));
        assertEquals("Vale (01/03/2025), non $1 né \\2", FunzioniDate.DataItaliana("Vale (2025-03-01), non $1 né \\2"));
        assertEquals("<html><b>04/03/2025 10:XX:XX</b><br>dal 05/03/2025</html>",
                FunzioniDate.DataItaliana("<html><b>2025-03-04 10:XX:XX</b><br>dal 2025-03-05</html>"));
        assertEquals("Il 23/12/2026. Il file si chiama estratto.csv", FunzioniDate.DataItaliana("Il 2026-12-23. Il file si chiama estratto.csv"));
        assertEquals("Il file \"2026-01-31\" è del 01/02/2026", FunzioniDate.DataItaliana("Il file \"2026-01-31\" è del 2026-02-01"));
        for (String com : List.of("", "Principale", "23/12/2026", "urn:nir:stato:legge:2022-12-29;197", "2023-01-01_post_bilancio2023",
                "2026-13-01", "1234-5678-90", "2025_RT_2026-12-23", "Wallet 01|CRYPTO|2025-01-01/2025-12-31", "2026-12-23T10:00:00Z",
                "Estratto 2026-01-31.csv", "Estratto 2026-01-31 (1).pdf", "Estratto 2026-01-31 conto.xlsx", "https://a.it/x?dal=2026-01-31",
                "la nota «pagato il 2026-01-31»", "-12.5", "a-b-c-d-e-f-g-h", "2026-12-2")) {
            assertSame(com, FunzioniDate.DataItaliana(com));
        }
        assertNull(FunzioniDate.DataItaliana(null));
    }

    /** Un testo lungo dopo la data, senza punteggiatura o pieno di punti: prima dava StackOverflowError, e la funzione gira a ogni cella. */
    @Test
    void unTestoLungoDopoLaDataNonFaFallireIlDisegno() {
        for (String coda : List.of(" a".repeat(100_000), " a.b".repeat(50_000), " (1)".repeat(50_000))) {
            assertEquals("23/12/2026" + coda, FunzioniDate.DataItaliana("2026-12-23" + coda));
            String file = "2026-12-23" + coda + ".csv";
            assertSame(file, FunzioniDate.DataItaliana(file));
        }
    }

    @Test
    void laCellaMostraLaDataItalianaEIlModelloRestaIso() {
        JTable t = Tabella();
        assertEquals("01/02/2026 08:00:00", Mostrato(t, 0, 0));
        assertEquals("15/01/2026", Mostrato(t, 2, 0));
        assertEquals("acquisto", Mostrato(t, 0, 1));
        assertEquals("2026-02-01 08:00:00", t.getModel().getValueAt(0, 0));
    }

    @Test
    void lOrdineRestaCronologico() {
        JTable t = Tabella();
        t.setAutoCreateRowSorter(true);
        t.getRowSorter().setSortKeys(List.of(new RowSorter.SortKey(0, SortOrder.ASCENDING)));
        assertEquals("31/12/2025 23:59:59", Mostrato(t, 0, 0));
        assertEquals("15/01/2026", Mostrato(t, 1, 0));
        assertEquals("01/02/2026 08:00:00", Mostrato(t, 2, 0));
    }

    @Test
    void unRendererMessoAppostaNonSiTocca() {
        JTable t = new JTable(1, 1);
        DefaultTableCellRenderer mio = new DefaultTableCellRenderer();
        t.setDefaultRenderer(Object.class, mio);
        Tabelle.Tabelle_ApplicaHeaderBoldCentrato(t);
        assertSame(mio, t.getDefaultRenderer(Object.class));
    }

    @Test
    void laRicercaTrovaTutteEDueLeForme() {
        JTable t = Tabella();
        TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>((DefaultTableModel) t.getModel());
        t.setRowSorter(sorter);
        for (String cercato : List.of("01/02/2026", "01/02/2026 08", "2026-02-01", "ACQUISTO")) {
            Tabelle.Tabelle_applyCombinedFilter(t, sorter, cercato);
            assertEquals(1, t.getRowCount(), cercato);
            assertEquals("acquisto", t.getValueAt(0, 1), cercato);
        }
        Tabelle.Tabelle_applyCombinedFilter(t, sorter, "/2026");
        assertEquals(2, t.getRowCount());
        Tabelle.Tabelle_applyCombinedFilter(t, sorter, "03/02/2026");
        assertEquals(0, t.getRowCount());
    }

    @Test
    void ilFiltroPerColonnaMostraLaDataItalianaSalvoEtichettaPropria() {
        JTable t = Tabella();
        assertEquals("15/01/2026", Tabelle.EtichettaFiltroColonna(t, 0).apply("2026-01-15"));
        assertEquals("vendita", Tabelle.EtichettaFiltroColonna(t, 1).apply("vendita"));
        Tabelle.Tabelle_ImpostaEtichettaFiltro(t, 1, v -> "alias " + v);
        assertEquals("alias vendita", Tabelle.EtichettaFiltroColonna(t, 1).apply("vendita"));
        assertEquals("15/01/2026", Tabelle.EtichettaFiltroColonna(t, 0).apply("2026-01-15"));
        assertEquals("15/01/2026, (vuoto)", Principale_FiltriMovimenti.ElencaValori(List.of("2026-01-15", "")));
    }

    @Test
    void siCopiaLaDataComeSiVede() throws Exception {
        JTable t = Tabella();
        t.setRowSelectionInterval(0, 1);
        Clipboard appunti = new Clipboard("prova");
        t.getTransferHandler().exportToClipboard(t, appunti, TransferHandler.COPY);
        assertEquals("01/02/2026 08:00:00\tacquisto\n31/12/2025 23:59:59\tvendita", appunti.getData(DataFlavor.stringFlavor));
        String html = (String) appunti.getData(new DataFlavor("text/html;class=java.lang.String"));
        assertTrue(html.contains("<td>01/02/2026 08:00:00</td>"), html);

        Tabelle.CopiaPulitadaTAG(t);
        t.setCellSelectionEnabled(true);
        t.changeSelection(2, 0, false, false);
        t.getTransferHandler().exportToClipboard(t, appunti, TransferHandler.COPY);
        assertEquals("15/01/2026", appunti.getData(DataFlavor.stringFlavor));
    }
}
