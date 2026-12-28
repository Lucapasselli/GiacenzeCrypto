package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale_ResocontoImportTest.*;
import static org.junit.jupiter.api.Assertions.*;

import com.giacenzecrypto.giacenze_crypto.Importazioni_Gestione.VoceImport;
import com.giacenzecrypto.giacenze_crypto.Principale_CaricaFile.Contenitore;
import com.giacenzecrypto.giacenze_crypto.Principale_CaricaFile.Controllo;
import com.giacenzecrypto.giacenze_crypto.Principale_CaricaFile.FileScelto;
import com.giacenzecrypto.giacenze_crypto.Principale_CaricaFile.Stato;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * La finestra <i>Carica un file</i> ({@link Principale_CaricaFile}, {@link GUI_CaricaFile}): da dove arriva un file, che cosa cambierebbe importandolo, con che nome entrano
 * i movimenti. Le configurazioni sono quelle distribuite, i file sono inventati.
 */
class Principale_CaricaFileTest {

    @TempDir
    static Path tempDir;
    private static Map<String, List<VoceImport>> estrazioni;
    private static List<VoceImport> voci;

    private static final String BINANCE = """
            User_ID,UTC_Time,Account,Operation,Coin,Change,Remark
            10000001,2025-03-03 08:15:01,Spot,Deposit,USDC,310,
            10000001,2025-03-03 09:20:11,Spot,Binance Convert,USDC,-105,
            10000001,2025-03-03 09:20:11,Spot,Binance Convert,BTC,0.00122,
            10000001,2025-03-08 09:17:20,Earn,Simple Earn Flexible Interest,USDC,0.25,
            10000001,2025-03-18 11:10:09,Spot,Nuovo Prodotto Demo,USDC,4.2,
            """;
    private static final String KUCOIN = "UID,Account Type,Time(UTC),Coin,Amount,Fee,Hash,Deposit Address,Transfer Network,Status,Remarks\n"
            + "1,mainAccount,2025-01-13 10:00:00,ETH,0.01,0,0xabc,0xaddr,ETH,SUCCESS,Deposit\n";
    private static final String COINTRACKING = "\"Tipo\",\"Compra\",\"Cur.\",\"Vendi\",\"Cur.\",\"Fee\",\"Cur.\",\"Exchange\",\"Gruppo\",\"Commento\",\"Data\"\n"
            + "\"Deposito\",\"1.5\",\"ETH\",\"\",\"\",\"\",\"\",\"x\",\"\",\"\",\"10.02.2021 10:11:12\"\n";

    @BeforeAll
    static void apre() throws Exception {
        VarStatiche.setWorkingDirectory(tempDir + "/");
        for (String c : new String[] {"import", "importmappe"}) {
            Path a = tempDir.resolve("config/" + c);
            Files.createDirectories(a);
            try (Stream<Path> f = Files.list(Path.of("config/" + c))) {
                for (Path x : f.toList()) Files.copy(x, a.resolve(x.getFileName()));
            }
        }
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
        VarCondivise.CompilaMappaChain();
        VarCondivise.CompilaMappaRetiSupportate();
        estrazioni = Importazioni_Gestione.RaccogliEstrazioni();
        voci = estrazioni.values().stream().flatMap(List::stream).toList();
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

    private static File scrivi(String nome, String testo) throws Exception {
        Path f = tempDir.resolve(nome);
        Files.writeString(f, testo, StandardCharsets.UTF_8);
        return f.toFile();
    }

    private static VoceImport voce(String chiave) {
        return voci.stream().filter(v -> v.isJson() ? v.fileJson.getName().equals(chiave + ".json") : chiave.equals(v.idNativo)).findFirst().orElseThrow();
    }

    private static List<String> riconosciuto(File f) {
        return Principale_CaricaFile.Riconosci(f, voci).stream().map(v -> v.isJson() ? v.fileJson.getName() : v.idNativo).toList();
    }

    // ------------------------------------------------------------------------------------------------ testi

    @Test
    void ogniTipoDiFileDistribuitoHaIlSuoTesto() {
        List<String> senza = new ArrayList<>();
        for (VoceImport v : voci) {
            Principale_CaricaFile.Testi t = Principale_CaricaFile.DiVoce(v);
            if (t.sotto().isBlank() || t.sotto().startsWith("Il file di configurazione") || t.nome().contains("ALFA") || t.nome().contains(",") || t.sotto().contains(";")) senza.add(v.fornitore + " " + v.estrazione);
        }
        assertEquals(List.of(), senza, "un formato nuovo va descritto in Principale_CaricaFile.TESTI");
        for (List<VoceImport> l : estrazioni.values()) {
            assertEquals(l.size(), l.stream().map(v -> Principale_CaricaFile.DiVoce(v).nome()).distinct().count(), "due file della stessa piattaforma con lo stesso nome: " + l.get(0).fornitore);
        }
    }

    // ------------------------------------------------------------------------------------------------ riconoscimento

    @Test
    void riconosceIlFileDalContenuto() throws Exception {
        assertEquals(List.of("Binance CSV.json"), riconosciuto(scrivi("rinominato.csv", BINANCE)));
        assertEquals(List.of(Importazioni_Gestione.NAT_CDC_APP), riconosciuto(scrivi("crypto_transactions_record_1.csv",
                "Timestamp (UTC),Transaction Description,Currency,Amount,To Currency,To Amount,Native Currency,Native Amount,Native Amount (in USD),Transaction Kind\n"
                + "2025-01-02 10:00:00,Card Cashback,CRO,10,,,EUR,1,1,referral_card_cashback\n")));
        assertEquals(List.of(Importazioni_Gestione.NAT_BINANCE_DUAL_INVESTMENT), riconosciuto(scrivi("dual.csv",
                "\uFEFFProduct,Order Type,Product Id,Subscription Date,Type,Subscription Amount,Target Price,Settlement Date,Fixing Price,APY,Settlement Amount,Status\n")));
        assertEquals(List.of(Importazioni_Gestione.NAT_MINIPAY_CARTA), riconosciuto(scrivi("m.csv", "Date,Type,Status,Description,Merchant,Amount\n")));
        assertEquals(List.of(), riconosciuto(scrivi("spesa.csv", "prodotto;prezzo\npane;2\n")));
        assertEquals(List.of(), riconosciuto(scrivi("vuoto.csv", "")));
        assertEquals(List.of(), riconosciuto(scrivi("foto.pdf", "non è un pdf")));
    }

    @Test
    void dueFormatiUgualiRestanoUnaScelta_finoAlNomeDelFile() throws Exception {
        assertEquals(List.of("KuCoin Deposits.json", "KuCoin Withdrawals.json"), riconosciuto(scrivi("export.csv", KUCOIN)).stream().sorted().toList());
        assertEquals(List.of("KuCoin Deposits.json"), riconosciuto(scrivi("Deposit List.csv", KUCOIN)));
    }

    // ------------------------------------------------------------------------------------------------ controllo

    @Test
    void ilControlloContaComeLImportazione_eNonScriveNiente() throws Exception {
        File f = scrivi("binance.csv", BINANCE);
        VoceImport v = voce("Binance CSV");
        Controllo c = Principale_CaricaFile.Controlla(f, v, null, null, null, List.of());
        assertNull(c.errore());
        assertEquals(0, Principale.MappaCryptoWallet.size(), "il controllo non scrive");
        assertEquals(5, c.righe());
        assertEquals(3, c.nuovi().size());
        assertEquals(1, c.scarti().size());
        assertEquals(List.of("«Nuovo Prodotto Demo»"), Principale_CaricaFile.Motivi(c.scarti(), 3));
        assertEquals("2025-03-03", c.dal());
        assertEquals("2025-03-08", c.al());
        assertEquals("UTC", c.fuso());
        assertEquals(Map.of("Scambi", 1L, "Premi e interessi", 1L, "Depositi di cripto", 1L), Principale_CaricaFile.PerTipo(c.nuovi()));
        assertEquals(1, Principale_CaricaFile.DaClassificare(c.nuovi()));

        //gli stessi numeri dell'importazione vera, senza rete perché i prezzi non servono a contare
        assertTrue(Prezzi.SenzaValorizzare(() -> Funzioni.SenzaRete(() -> ImportazioneGenerica.importa(f.getAbsolutePath(), v.fileJson.getAbsolutePath(), false, null, "", c.fuso()))));
        assertEquals(c.nuovi().size(), Importazioni.TransazioniAggiunte);
        assertEquals(c.scarti().size(), Importazioni.TrasazioniSconosciute);

        Controllo dopo = Principale_CaricaFile.Controlla(f, v, null, null, null, List.of());
        assertEquals(0, dopo.nuovi().size());
        assertEquals(3, dopo.giaPresenti());
        assertEquals(0, dopo.TornanoDaClassificare());
        Principale.MappaCryptoWallet.values().stream().filter(x -> x[0].endsWith("_DC")).forEach(x -> x[18] = "DAI - Earn");
        assertEquals(1, Principale_CaricaFile.Controlla(f, v, null, null, null, List.of()).TornanoDaClassificare());
    }

    @Test
    void ilSecondoFileNonContaQuelloChePortaIlPrimo() throws Exception {
        VoceImport v = voce("Binance CSV");
        Controllo primo = Principale_CaricaFile.Controlla(scrivi("uno.csv", BINANCE), v, null, null, null, List.of());
        Controllo secondo = Principale_CaricaFile.Controlla(scrivi("due.csv", BINANCE + "10000001,2025-04-08 09:17:20,Earn,Simple Earn Flexible Interest,USDC,0.2,\n"), v, null, null, null, primo.nuovi());
        assertEquals(1, secondo.nuovi().size());
        assertEquals(3, secondo.giaPresenti());
    }

    @Test
    void gliImportatoriInterniSiLeggonoSenzaScrivere() throws Exception {
        File f = scrivi("crypto_transactions_record_2.csv", "Timestamp (UTC),Transaction Description,Currency,Amount,To Currency,To Amount,Native Currency,Native Amount,Native Amount (in USD),Transaction Kind\n"
                + "2025-01-02 10:00:00,Card Cashback,CRO,10,,,EUR,1,1,referral_card_cashback\n2025-01-03 10:00:00,Card Cashback,CRO,11,,,EUR,1,1,referral_card_cashback\n");
        Controllo c = Principale_CaricaFile.Controlla(f, voce(Importazioni_Gestione.NAT_CDC_APP), null, null, null, List.of());
        assertNull(c.errore());
        assertEquals(2, c.nuovi().size());
        assertEquals(0, Principale.MappaCryptoWallet.size());
        assertEquals(0, Importazioni.TransazioniAggiunte, "i contatori restano puliti per l'importazione");
        assertFalse(Principale.TabellaCryptodaAggiornare);
    }

    // ------------------------------------------------------------------------------------------------ di chi sono i movimenti (B28)

    @Test
    void ilNomeDelWalletEQuelloScelto() {
        assertEquals("0xDemo (ETH)", Principale_CaricaFile.NomeWallet(Contenitore.BLOCKCHAIN, "Ethereum (ETH)", " 0xDemo "));
        assertEquals("Mio Exchange", Principale_CaricaFile.NomeWallet(Contenitore.EXCHANGE, "Mio  Exchange", ""));
        assertEquals("Mio Exchange", Principale_CaricaFile.NomeWallet(Contenitore.EXCHANGE, "Mio;Exchange", ""), "il punto e virgola romperebbe la riga dell'archivio");
        assertNull(Principale_CaricaFile.NomeWallet(Contenitore.BLOCKCHAIN, "Ethereum (ETH)", ""));
        assertNull(Principale_CaricaFile.NomeWallet(Contenitore.WALLET, "----------", ""));
        assertNull(Principale_CaricaFile.NomeWallet(Contenitore.EXCHANGE, Principale_CaricaFile.NOME_PERSONALIZZATO, ""));
    }

    @Test
    void coinTracking_iMovimentiPrendonoIlNomeDelWallet() throws Exception {
        VoceImport v = voce("Cointraking");
        assertTrue(Principale_CaricaFile.ChiedeWallet(v));
        assertFalse(Principale_CaricaFile.ChiedeWallet(voce("Binance CSV")));
        FileScelto f = new FileScelto(scrivi("ct.csv", COINTRACKING));
        f.voce = v;
        f.inLettura = false;
        assertEquals(Stato.WALLET, f.Stato());
        assertFalse(f.Pronto());
        f.contenitore = Contenitore.BLOCKCHAIN;
        f.scelta = "Ethereum (ETH)";
        f.testo = "0xDemo";
        f.Controlla(List.of());
        assertEquals(Stato.PRONTO, f.Stato());
        assertEquals("0xDemo (ETH)", f.controllo.nuovi().get(0)[3]);
        EsecuzioneImport.Da d = f.DaImportare();
        assertEquals("0xDemo (ETH)", d.wallet());
        assertTrue(d.blockchain());
    }

    @Test
    void avvisaSeGliStessiMovimentiCiSonoGiaColNomeSbagliatoDiPrima() throws Exception {
        VoceImport v = voce("Cointraking");
        File file = scrivi("ct2.csv", COINTRACKING);
        //la versione di prima li avrebbe messi sotto il nome della rete
        for (String[] x : Principale_CaricaFile.Controlla(file, v, "Ethereum (ETH)", null, null, List.of()).nuovi()) Principale.MappaCryptoWallet.put(x[0], x);
        FileScelto f = new FileScelto(file);
        f.voce = v;
        f.inLettura = false;
        f.contenitore = Contenitore.BLOCKCHAIN;
        f.scelta = "Ethereum (ETH)";
        f.testo = "0xDemo";
        f.Controlla(List.of());
        assertEquals(1, f.controllo.nuovi().size(), "con il nome giusto risultano nuovi");
        assertEquals(1, f.controllo.conNomeDiPrima());
        assertTrue(Principale_CaricaFile.Avvisi(f, false).stream().anyMatch(a -> a.problema() && a.testo().contains("«Ethereum (ETH)»") && a.testo().contains("0xDemo (ETH)")));
        assertEquals(Principale_CaricaFile.NOME_PERSONALIZZATO, Principale_CaricaFile.NomeSbagliatoDiPrima(v, Contenitore.EXCHANGE, "Mio Exchange"));
        assertNull(Principale_CaricaFile.NomeSbagliatoDiPrima(v, Contenitore.EXCHANGE, "Kraken"), "un exchange dell'elenco era già scritto bene");
        assertNull(Principale_CaricaFile.NomeSbagliatoDiPrima(voce("Binance CSV"), Contenitore.BLOCKCHAIN, "Ethereum (ETH)"));
    }

    // ------------------------------------------------------------------------------------------------ la finestra

    private final List<List<FileScelto>> importati = new ArrayList<>();
    private List<File> daScegliere = List.of();

    private GUI_CaricaFile.Pannello pannello() {
        return new GUI_CaricaFile.Pannello(estrazioni, new GUI_CaricaFile.Azioni() {
            @Override
            public List<File> ScegliFile() {
                return daScegliere;
            }

            @Override
            public boolean Importa(List<FileScelto> file, boolean sovrascrivi) {
                importati.add(file);
                return true;
            }

            @Override
            public void Chiudi() {
            }

            @Override
            public boolean Community() {
                return false;
            }

            @Override
            public void Prova(VoceImport v) {
            }

            @Override
            public void Guida(String pagina, String fornitore) {
            }
        }, Runnable::run, Runnable::run);
    }

    @Test
    void siTrascinaUnFileESiImporta() throws Exception {
        GUI_CaricaFile.Pannello p = pannello();
        assertTrue(p.avanti.getText().startsWith("Scegli i file di "));
        p.Aggiungi(List.of(scrivi("b.csv", BINANCE), scrivi("export.csv", KUCOIN)), null);
        assertEquals(2, p.file.size());
        assertEquals(Stato.PRONTO, p.file.get(0).Stato());
        assertEquals(Stato.SCEGLI, p.file.get(1).Stato());
        assertFalse(p.avanti.isEnabled(), "un file aspetta una scelta");
        String t = testo(p);
        assertTrue(t.contains("3 nuovi") && t.contains("Da scegliere") && t.contains("Per export.csv scegli che cosa contiene, o toglilo dall'elenco."), t);
        p.file.remove(1);
        p.File();
        assertTrue(p.avanti.isEnabled());
        assertEquals("Importa 3 movimenti", p.avanti.getText());
        p.sovrascrivi.doClick(0);
        assertEquals("Importa e sovrascrivi", p.avanti.getText());
        p.Avanti();
        assertEquals(1, importati.size());
        assertTrue(p.file.isEmpty(), "finita l'importazione si riparte dalle piattaforme");
        assertFalse(p.sovrascrivi.isSelected(), "la scelta non resta per i file dopo");
    }

    @Test
    void ilTipoSceltoPrimaNonSiCambia_maSeSembraAltroSiDice() throws Exception {
        GUI_CaricaFile.Pannello p = pannello();
        p.Proponi("Crypto.com App");
        assertEquals("Crypto.com - Transazioni dell'app", p.Scelta());
        p.Proponi("Exchange che non c'è");
        assertEquals("Crypto.com - Transazioni dell'app", p.Scelta());
        p.Proponi("kucoin");
        assertTrue(p.Scelta().startsWith("KuCoin - "));
        daScegliere = List.of(scrivi("b2.csv", BINANCE));
        p.Avanti();
        assertEquals("KuCoin", p.file.get(0).voce.fornitore);
        assertTrue(testo(p).contains("Sembra un altro file") && testo(p).contains("Binance, file delle transazioni"));
    }

    @Test
    void trascinandoSiAccettanoAncheGliIndirizzi() throws Exception {
        File f = scrivi("con spazio.csv", BINANCE);
        java.awt.datatransfer.DataFlavor uri = new java.awt.datatransfer.DataFlavor("text/uri-list;class=java.lang.String");
        java.awt.datatransfer.Transferable t = new java.awt.datatransfer.Transferable() {
            @Override
            public java.awt.datatransfer.DataFlavor[] getTransferDataFlavors() {
                return new java.awt.datatransfer.DataFlavor[] {uri};
            }

            @Override
            public boolean isDataFlavorSupported(java.awt.datatransfer.DataFlavor x) {
                return x.equals(uri);
            }

            @Override
            public Object getTransferData(java.awt.datatransfer.DataFlavor x) {
                return "# commento\r\n" + f.toURI() + "\r\n";
            }
        };
        assertEquals(List.of(f), GUI_CaricaFile.Pannello.Leggi(t));
    }
}
