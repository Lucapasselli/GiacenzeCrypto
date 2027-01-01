package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Raccordo documentale (17/12/2026, {@link Principale_RaccordoDocumentale}). Difendono:
 * <ul>
 *   <li>il file si legge con la <b>stessa configurazione dell'importazione</b> e le sue righe si riconoscono in archivio con la
 *       <b>stessa chiave della deduplica</b>: il nome dell'exchange è parte della chiave, un nome diverso non riconosce niente;</li>
 *   <li>il documento è un <b>supporto</b> della <b>sola riga</b> riconosciuta (mai l'origine, mai il gruppo {@code [20]}), e
 *       ripetere il raccordo non cambia niente;</li>
 *   <li>il riconoscimento è <b>uno a uno</b>: una chiave che due movimenti dell'archivio condividono, o due righe del file che
 *       portano allo stesso movimento, non collegano niente;</li>
 *   <li>uno scambio con più monete si divide secondo il valore, come quando è stato importato: la lettura usa i prezzi già salvati
 *       (B81), senza scriverne;</li>
 *   <li>senza nessun movimento riconosciuto il file non si archivia, e se l'archivio cambia fra analisi e collegamento si collega
 *       solo la riga che c'è ancora;</li>
 *   <li>la deduplica dell'importazione continua a trattare come presente una chiave condivisa da più movimenti.</li>
 * </ul>
 */
class Principale_RaccordoDocumentaleTest {

    @TempDir
    static Path tempDir;

    @BeforeAll
    static void apreDatabaseTemporaneo() {
        VarStatiche.setWorkingDirectory(tempDir.toString() + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase(), "Impossibile creare il database H2 temporaneo per i test");
        Funzioni.ReteDisabilitataPerTest = true;
        System.setProperty("prezzi.servizio.abilitato", "false");
    }

    @AfterAll
    static void chiudeDatabase() throws Exception {
        Funzioni.ReteDisabilitataPerTest = false;
        System.clearProperty("prezzi.servizio.abilitato");
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @BeforeEach
    void puliscePartenza() {
        DocumentiFonte.ScartaBuffer();
        for (DocumentiFonte.Documento d : DocumentiFonte.Elenco()) {
            DocumentiFonte.Annulla(d.Id);
        }
        Principale.MappaCryptoWallet.clear();
    }

    private static final String CSV = """
            "User_ID","UTC_Time","Account","Operation","Coin","Change","Remark"
            "1","2025-03-10 14:22:01","Spot","Transaction Buy","BTC","0.01",""
            "1","2025-03-10 14:22:01","Spot","Transaction Spend","USDT","-620.50",""
            "1","2025-03-10 14:22:01","Spot","Transaction Fee","BTC","-0.00001",""
            "1","2025-03-12 09:05:44","Spot","Deposit","ETH","0.5",""
            """;

    private static final String CFG = """
            {
            "nomeExchange": "Binance", "nomeWallet": "Principale",
            "separatore": ",", "formatoData": "yyyy-MM-dd HH:mm:ss", "fuso": "UTC",
            "colonne": { "data": 1, "causale": 3, "moneta": 4, "quantita": 5 },
            "consolidaRigheStessaData": true, "tolleranzaSecondiConsolidamento": 1,
            "mappaCausali": {
              "Transaction Buy": "SCAMBIO CRYPTO-CRYPTO", "Transaction Spend": "SCAMBIO CRYPTO-CRYPTO",
              "Transaction Fee": "COMMISSIONI", "Deposit": "TRASFERIMENTO-CRYPTO"
            },
            "causaliChiuse": ["TRASFERIMENTO-CRYPTO", "COMMISSIONI"]
            }
            """;

    private static File scrivi(String nome, String testo) throws Exception {
        Path f = tempDir.resolve(nome);
        Files.writeString(f, testo, StandardCharsets.UTF_8);
        return f.toFile();
    }

    /** Mette in archivio i movimenti che l'importazione scriverebbe per il file, come se fossero arrivati da un'altra strada. */
    private static List<String[]> inArchivio(File cfg, File csv, String exchange) {
        ProvaConfigurazioneImport.Lettura l = ProvaConfigurazioneImport.LeggiMovimenti(cfg, csv, exchange, "", true);
        assertNull(l.errore(), l.errore());
        for (String[] v : l.movimenti()) Principale.MappaCryptoWallet.put(v[0], v);
        return l.movimenti();
    }

    @Test
    void riconosceIMovimentiELiCollegaComeSupporto() throws Exception {
        File cfg = scrivi("cfg.json", CFG), csv = scrivi("estratto.csv", CSV);
        List<String[]> archivio = inArchivio(cfg, csv, "");
        assertEquals(3, archivio.size());

        var analisi = Principale_RaccordoDocumentale.Analizza(cfg, csv, "", "");
        assertNull(analisi.errore());
        assertEquals(4, analisi.righeLette());
        assertEquals(3, analisi.ricostruiti());
        assertEquals(3, analisi.daCollegare().size());
        assertEquals(3, analisi.nuovi());
        assertEquals(0, analisi.giaCollegati());
        assertEquals(0, analisi.ambigui());
        assertEquals(0, analisi.senzaCorrispondenza());
        //Analizzare non scrive niente: nessun documento, nessun campo [41]
        assertTrue(DocumentiFonte.Elenco().isEmpty());
        for (String[] v : archivio) assertEquals("", v[41]);

        var esito = Principale_RaccordoDocumentale.Collega(analisi, cfg);
        assertTrue(esito.idDocumento() > 0);
        assertTrue(esito.nuovoDocumento());
        assertEquals(3, esito.collegati());
        for (String[] v : archivio) {
            assertEquals(List.of(esito.idDocumento()), DocumentiFonte.Supporti(v[41]));
            assertEquals(0, DocumentiFonte.IdDaCampo41(v[41]), "il documento è un supporto, non l'origine");
        }
        assertEquals(1, DocumentiFonte.Elenco().size());
    }

    private static void prezzo(String moneta, String quando, String euro) throws Exception {
        try (PreparedStatement p = DatabaseH2.connectionPrezzi.prepareStatement(
                "INSERT INTO PrezziNew (timestamp, exchange, symbol, prezzo, rete, address) VALUES (?, 'binance', ?, ?, '', '')")) {
            p.setLong(1, Instant.parse(quando).toEpochMilli());
            p.setString(2, moneta);
            p.setBigDecimal(3, new BigDecimal(euro));
            p.executeUpdate();
        }
    }

    private static List<Long> righeDeiPrezzi() throws Exception {
        List<Long> l = new ArrayList<>();
        for (String t : new String[] {"PrezziNew", "PrezziKO"}) {
            try (Statement s = DatabaseH2.connectionPrezzi.createStatement(); ResultSet r = s.executeQuery("SELECT COUNT(*) FROM " + t)) {
                r.next();
                l.add(r.getLong(1));
            }
        }
        return l;
    }

    /** L'archivio nasce dall'importazione vera, che divide secondo il valore: letto senza prezzi, il file dava quantità diverse e non si raccordava. */
    @Test
    void unoScambioConPiuMoneteSiRiconosce() throws Exception {
        for (String g : new String[] {"2025-04-07T08:15:00Z", "2025-04-08T08:15:00Z"}) {
            prezzo("BTC", g, "72000");
            prezzo("ETH", g, "1400");
            prezzo("USDT", g, "0.91");
        }
        File cfg = scrivi("cfg.json", CFG), csv = scrivi("multipli.csv", """
                "User_ID","UTC_Time","Account","Operation","Coin","Change","Remark"
                "1","2025-04-07 08:15:00","Spot","Transaction Spend","BTC","-0.0001",""
                "1","2025-04-07 08:15:00","Spot","Transaction Spend","ETH","-0.01",""
                "1","2025-04-07 08:15:00","Spot","Transaction Buy","USDT","23.2",""
                "1","2025-04-08 08:15:00","Spot","Transaction Spend","USDT","-20",""
                "1","2025-04-08 08:15:00","Spot","Transaction Buy","BTC","0.0001",""
                "1","2025-04-08 08:15:00","Spot","Transaction Buy","ETH","0.0073",""
                """);
        assertTrue(ImportazioneGenerica.importa(csv.getAbsolutePath(), cfg.getAbsolutePath(), false, null, "", "UTC"));
        List<String[]> archivio = new ArrayList<>(Principale.MappaCryptoWallet.values());
        assertEquals(4, archivio.size());
        assertTrue(archivio.stream().noneMatch(v -> v[13].startsWith("11.6") || v[10].startsWith("-10")), "diviso per valore, non a metà");
        assertEquals(0, Importazioni.F_riconosciMovimenti(ProvaConfigurazioneImport.LeggiMovimenti(cfg, csv, "", "UTC", false).movimenti(), archivio)
                .collegamenti().size(), "senza prezzi non si riconoscerebbe");

        List<Long> prezzi = righeDeiPrezzi();
        var analisi = Principale_RaccordoDocumentale.Analizza(cfg, csv, "", "UTC");
        assertNull(analisi.errore());
        assertEquals(4, analisi.daCollegare().size());
        assertEquals(0, analisi.senzaCorrispondenza());
        assertEquals(0, analisi.ambigui());
        assertEquals(prezzi, righeDeiPrezzi());

        assertEquals(4, Principale_RaccordoDocumentale.Collega(analisi, cfg).collegati());
    }

    @Test
    void ripetereIlRaccordoNonCambiaNiente() throws Exception {
        File cfg = scrivi("cfg.json", CFG), csv = scrivi("estratto.csv", CSV);
        List<String[]> archivio = inArchivio(cfg, csv, "");
        var primo = Principale_RaccordoDocumentale.Collega(Principale_RaccordoDocumentale.Analizza(cfg, csv, "", ""), cfg);

        var analisi = Principale_RaccordoDocumentale.Analizza(cfg, csv, "", "");
        assertEquals(3, analisi.daCollegare().size());
        assertEquals(0, analisi.nuovi());
        assertEquals(3, analisi.giaCollegati());
        var secondo = Principale_RaccordoDocumentale.Collega(analisi, cfg);
        assertEquals(primo.idDocumento(), secondo.idDocumento());
        assertFalse(secondo.nuovoDocumento());
        assertEquals(0, secondo.collegati());
        for (String[] v : archivio) assertEquals(1, DocumentiFonte.Supporti(v[41]).size());
        assertEquals(1, DocumentiFonte.Elenco().size());
    }

    @Test
    void unMovimentoNatoDaQuelFileRisultaGiaCollegato() throws Exception {
        File cfg = scrivi("cfg.json", CFG), csv = scrivi("estratto.csv", CSV);
        List<String[]> archivio = inArchivio(cfg, csv, "");
        int id = DocumentiFonte.Registra(csv, DocumentiFonte.TIPO_CSV, "cfg.json").Id;
        for (String[] v : archivio) v[41] = DocumentiFonte.ConOrigine(v[41], String.valueOf(id));

        var analisi = Principale_RaccordoDocumentale.Analizza(cfg, csv, "", "");
        assertEquals(3, analisi.giaCollegati());
        assertEquals(0, analisi.nuovi());
        assertEquals(0, Principale_RaccordoDocumentale.Collega(analisi, cfg).collegati());
        for (String[] v : archivio) {
            assertEquals(id, DocumentiFonte.IdDaCampo41(v[41]));
            assertTrue(DocumentiFonte.Supporti(v[41]).isEmpty());
        }
    }

    @Test
    void ilNomeDellExchangeFaParteDellaChiave() throws Exception {
        File cfg = scrivi("cfg.json", CFG), csv = scrivi("estratto.csv", CSV);
        inArchivio(cfg, csv, "Binance");
        var altro = Principale_RaccordoDocumentale.Analizza(cfg, csv, "Altro Exchange", "");
        assertEquals(0, altro.daCollegare().size());
        assertEquals(3, altro.senzaCorrispondenza());
        var stesso = Principale_RaccordoDocumentale.Analizza(cfg, csv, "Binance", "");
        assertEquals(3, stesso.daCollegare().size());
    }

    @Test
    void ilFusoCambiaLIstanteQuindiLaChiave() throws Exception {
        File cfg = scrivi("cfg.json", CFG.replace("\"fuso\": \"UTC\"", "\"fuso\": \"\"")), csv = scrivi("estratto.csv", CSV);
        ProvaConfigurazioneImport.Lettura l = ProvaConfigurazioneImport.LeggiMovimenti(cfg, csv, "", "UTC", true);
        assertNull(l.errore(), l.errore());
        for (String[] v : l.movimenti()) Principale.MappaCryptoWallet.put(v[0], v);
        assertEquals(3, Principale_RaccordoDocumentale.Analizza(cfg, csv, "", "UTC").daCollegare().size());
        assertEquals(0, Principale_RaccordoDocumentale.Analizza(cfg, csv, "", "UTC+2").daCollegare().size());
    }

    @Test
    void senzaNessunMovimentoRiconosciutoIlFileNonSiArchivia() throws Exception {
        File cfg = scrivi("cfg.json", CFG), csv = scrivi("estratto.csv", CSV);
        var analisi = Principale_RaccordoDocumentale.Analizza(cfg, csv, "", "");
        assertEquals(0, analisi.daCollegare().size());
        assertEquals(3, analisi.senzaCorrispondenza());
        var esito = Principale_RaccordoDocumentale.Collega(analisi, cfg);
        assertEquals(0, esito.idDocumento());
        assertEquals(0, esito.collegati());
        assertTrue(DocumentiFonte.Elenco().isEmpty());
    }

    @Test
    void siCollegaSoloLaRigaRiconosciutaMaiIlSuoGruppo() throws Exception {
        File cfg = scrivi("cfg.json", CFG), csv = scrivi("estratto.csv", CSV);
        List<String[]> archivio = inArchivio(cfg, csv, "");
        String[] scambio = archivio.stream().filter(v -> v[0].endsWith("_SC")).findFirst().orElseThrow();
        String[] altro = archivio.stream().filter(v -> v[0].endsWith("_DC")).findFirst().orElseThrow();
        //Una riga del gruppo di una classificazione che il file non riporta: non è una riga del file e non riceve il documento
        String[] generata = scambio.clone();
        generata[0] = "20250310142201_Generata_Principale_1_AU";
        generata[8] = "XRP";
        generata[11] = "XRP";
        generata[22] = "AU";
        Principale.MappaCryptoWallet.put(generata[0], generata);
        scambio[20] = generata[0];

        var analisi = Principale_RaccordoDocumentale.Analizza(cfg, csv, "", "");
        assertEquals(3, analisi.daCollegare().size());
        Principale_RaccordoDocumentale.Collega(analisi, cfg);
        assertFalse(DocumentiFonte.Supporti(scambio[41]).isEmpty());
        assertFalse(DocumentiFonte.Supporti(altro[41]).isEmpty());
        assertTrue(DocumentiFonte.Supporti(generata[41]).isEmpty(), "il documento si collega alla riga, non al gruppo [20]");
    }

    @Test
    void lArchivioCambiaFraAnalisiECollegamentoSiCollegaSoloLaRigaPresente() throws Exception {
        File cfg = scrivi("cfg.json", CFG), csv = scrivi("estratto.csv", CSV);
        List<String[]> archivio = inArchivio(cfg, csv, "");
        var analisi = Principale_RaccordoDocumentale.Analizza(cfg, csv, "", "");
        String[] tolta = archivio.get(0);
        Principale.MappaCryptoWallet.remove(tolta[0]);
        var esito = Principale_RaccordoDocumentale.Collega(analisi, cfg);
        assertEquals(2, esito.collegati());
        assertEquals("", tolta[41]);
    }

    @Test
    void unaChiaveCondivisaDaDueMovimentiDell_archivioNonCollegaNiente() {
        String[] a = riga("20250310142201_Binance_Principale_1_DC", "Binance", "ETH", "0.5");
        String[] b = riga("20250310142201_Binance_Principale_2_DC", "Binance", "ETH", "0.5");
        String[] dalFile = riga("20250310142201_Binance_Principale_1_DC", "Binance", "ETH", "0.5");

        var esito = Importazioni.F_riconosciMovimenti(List.<String[]>of(dalFile), List.<String[]>of(a, b));
        assertTrue(esito.collegamenti().isEmpty());
        assertEquals(1, esito.righeAmbigue().size());
    }

    @Test
    void dueRigheDelFileChePortanoAlloStessoMovimentoNonCollegaNiente() {
        String[] archivio = riga("20250310142201_Binance_Principale_1_DC", "Binance", "ETH", "0.5");
        String[] r1 = riga("20250310142201_Binance_Principale_1_DC", "Binance", "ETH", "0.5");
        String[] r2 = riga("20250310142201_Binance_Principale_2_DC", "Binance", "ETH", "0.5");
        String[] altra = riga("20250311100000_Binance_Principale_1_DC", "Binance", "ETH", "1");
        String[] altraInArchivio = riga("20250311100000_Binance_Principale_9_DC", "Binance", "ETH", "1");

        var esito = Importazioni.F_riconosciMovimenti(List.<String[]>of(r1, r2, altra), List.<String[]>of(archivio, altraInArchivio));
        assertEquals(1, esito.collegamenti().size());
        assertSame(altra, esito.collegamenti().get(altraInArchivio));
        assertEquals(2, esito.righeAmbigue().size());
        assertTrue(esito.righeAmbigue().containsAll(List.<String[]>of(r1, r2)));
    }

    @Test
    void laDeduplicaTrattaComePresenteUnaChiaveCondivisa() {
        //Prima dell'indice condiviso la chiave era un insieme: due movimenti uguali nello stesso secondo erano un solo "presente"
        String[] a = riga("20250310142201_Binance_Principale_1_DC", "Binance", "ETH", "0.5");
        String[] b = riga("20250310142201_Binance_Principale_2_DC", "Binance", "ETH", "0.5");
        Principale.MappaCryptoWallet.put(a[0], a);
        Principale.MappaCryptoWallet.put(b[0], b);
        String[] nuovo = riga("20250310142201_Binance_Principale_3_DC", "Binance", "ETH", "0.5");
        String[] diverso = riga("20250310142201_Binance_Principale_4_DC", "Binance", "ETH", "0.6");
        List<String[]> rimaste = Importazioni.F_ritornaSoloElementiNuovi(new ArrayList<>(List.<String[]>of(nuovo, diverso)));
        assertEquals(1, rimaste.size());
        assertSame(diverso, rimaste.get(0));
    }

    @Test
    void unErroreDiLetturaLoDice() throws Exception {
        File cfg = scrivi("cfg.json", CFG);
        var senzaFile = Principale_RaccordoDocumentale.Analizza(cfg, new File(tempDir.toFile(), "non-esiste.csv"), "", "");
        assertNotNull(senzaFile.errore());
        assertTrue(senzaFile.testo().contains("non-esiste.csv"));
        File senzaNome = scrivi("cfg2.json", CFG.replace("\"nomeExchange\": \"Binance\",", ""));
        var manca = Principale_RaccordoDocumentale.Analizza(senzaNome, scrivi("estratto.csv", CSV), "", "");
        assertNotNull(manca.errore());
        assertTrue(manca.errore().contains("nome dell'exchange"), manca.errore());
        assertEquals("Binance", Principale_RaccordoDocumentale.ExchangeFissato(cfg));
        assertEquals("", Principale_RaccordoDocumentale.ExchangeFissato(senzaNome));
    }

    /** Un deposito di cripto minimo, quanto basta alla chiave logica ({@code [0]}, {@code [3]}, {@code [11]}, {@code [13]}). */
    private static String[] riga(String id, String exchange, String moneta, String quantita) {
        String[] v = new String[Importazioni.ColonneTabella];
        java.util.Arrays.fill(v, "");
        v[0] = id;
        v[3] = exchange;
        v[11] = moneta;
        v[13] = quantita;
        v[10] = "0";
        return v;
    }
}
