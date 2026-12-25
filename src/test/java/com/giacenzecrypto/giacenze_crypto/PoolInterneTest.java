package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.ImportazioneGenerica.ConfigurazioneImport;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Lo scambio fatto dalle pool interne di un exchange ({@link PoolInterne}), sul Liquid Swap di Binance: il file passa
 * dall'importazione vera ({@code config/import/Binance CSV.json}, chiave {@code sottoWalletPool}), poi
 * {@link PoolInterne#Chiudi} registra uno scambio per ogni ritiro. Righe inventate, nessun dato reale.
 *
 * <p>Layout: {@code User_ID,UTC_Time,Account,Operation,Coin,Change,Remark}, colonne 7 e 8 vuote (le usano le regole) e
 * [9] = controvalore sintetico (evita la ricerca dei prezzi in rete).</p>
 */
class PoolInterneTest {

    private static final String SOTTOWALLET = "Liquid Swap";
    private static final String VERSAMENTO = "Liquid Swap Add/Sell";
    private static final String RITIRO = "Liquidity Farming Remove";

    @TempDir
    static Path tempDir;

    private static ConfigurazioneImport cfg;
    private static Supplier<Set<String>> anniOriginali;

    @BeforeAll
    static void apreDatabaseTemporaneo() throws Exception {
        VarStatiche.setWorkingDirectory(tempDir.toString() + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase(), "Impossibile creare il database H2 temporaneo per i test");
        cfg = ConfigurazioneImport.carica("config/import/Binance CSV.json");
        cfg.colonnaValoreEuro = 9;
        anniOriginali = PoolInterne.AnniConDefinitiva;
    }

    @AfterAll
    static void chiudeDatabase() throws Exception {
        Principale.MappaCryptoWallet.clear();
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @BeforeEach
    void svuota() {
        Principale.MappaCryptoWallet.clear();
        PoolInterne.AnniConDefinitiva = Set::of;
        PoolInterne.LasciaInAttesa();
    }

    @AfterEach
    void ripristina() {
        PoolInterne.LasciaInAttesa();
        PoolInterne.AnniConDefinitiva = anniOriginali;
    }

    private static String riga(String time, String operation, String coin, String change) {
        return "1," + time + ",Spot," + operation + "," + coin + "," + change + ",,,,1.00";
    }

    /** Lettura del file, consolidamento e scrittura in archivio come l'import vero, senza i passaggi di fine importazione. */
    private static void importa(List<String> righe) throws Exception {
        Path f = Files.createTempFile(tempDir, "binance", ".csv");
        List<String> testo = new ArrayList<>();
        testo.add("User_ID,UTC_Time,Account,Operation,Coin,Change,Remark,Appoggio1,Appoggio2,Valore");
        testo.addAll(righe);
        Files.write(f, testo, StandardCharsets.UTF_8);
        Importazioni.AzzeraContatori();
        Importazioni.AzzeraSconosciuti();
        List<String[]> lette = ImportazioneGenerica.leggiCSV(f.toString(), cfg);
        lette = ImportazioneGenerica.scartaAnnullamenti(lette, cfg);
        lette = ImportazioneGenerica.consolidaCausaliPerGiorno(lette, cfg);
        List<String[]> movs = new ArrayList<>();
        for (List<String[]> g : ImportazioneGenerica.raggruppaRighe(lette, cfg)) {
            movs.addAll(ImportazioneGenerica.consolidaGruppo(g, cfg, new ArrayList<>()));
        }
        assertEquals(0, Importazioni.TrasazioniSconosciute, () -> "righe scartate: " + Importazioni.Sconosciuti());
        Importazioni.ScriviListaSuMappaCrypto(movs, false, 0);
    }

    private static int chiudi() {
        return PoolInterne.Chiudi(cfg.nomeExchange, cfg.sottoWalletPool, cfg.walletSpecularePerCausale);
    }

    /** Il calcolo di fine importazione e poi la conferma dell'utente nel resoconto («Registrali»): gli scambi scritti. */
    private static int conferma() {
        chiudi();
        return PoolInterne.ScriviInAttesa();
    }

    private static List<String[]> scambi() {
        return Principale.MappaCryptoWallet.values().stream()
                .filter(m -> Derivati.Dati(m).containsKey(PoolInterne.CHIAVE_RITIRO)).toList();
    }

    private static String[] scambio(String pool) {
        for (String[] m : scambi()) if (Derivati.Dati(m).get(PoolInterne.CHIAVE_RITIRO).startsWith(pool + "@")) return m;
        return null;
    }

    /** Saldo per "wallet moneta" dalle quantità in uscita ([10]) e in entrata ([13]). */
    private static Map<String, BigDecimal> saldi() {
        Map<String, BigDecimal> s = new TreeMap<>();
        for (String[] m : Principale.MappaCryptoWallet.values()) {
            if (!m[8].isBlank() && !m[10].isBlank()) s.merge(m[4] + " " + m[8], new BigDecimal(m[10]), BigDecimal::add);
            if (!m[11].isBlank() && !m[13].isBlank()) s.merge(m[4] + " " + m[11], new BigDecimal(m[13]), BigDecimal::add);
        }
        return s;
    }

    private static void assertSaldo(Map<String, BigDecimal> s, String chiave, String atteso) {
        assertEquals(0, new BigDecimal(atteso).compareTo(s.getOrDefault(chiave, BigDecimal.ZERO)), () -> chiave + " in " + s);
    }

    private static void assertQta(String attesa, String qta) {
        assertEquals(0, new BigDecimal(attesa).compareTo(new BigDecimal(qta)), () -> attesa + " contro " + qta);
    }

    /** Gli ID delle gambe del sotto-wallet di un'operazione (stesso secondo e stessa causale). */
    private static List<String[]> gambe(String istanteID, String causale) {
        return Principale.MappaCryptoWallet.values().stream()
                .filter(m -> m[0].startsWith(istanteID) && SOTTOWALLET.equals(m[4]) && causale.equals(m[7])).toList();
    }

    /** Due pool, DOT/BUSD e DOT/USDT, con una moneta in comune: il sotto-wallet da solo mostra solo il netto. */
    private static final List<String> DUE_POOL = List.of(
            riga("2022-03-01 09:00:00", "Deposit", "DOT", "20"),
            riga("2022-03-01 09:00:00", "Deposit", "BUSD", "200"),
            riga("2022-03-01 09:00:00", "Deposit", "USDT", "100"),
            riga("2022-03-01 10:00:00", VERSAMENTO, "BUSD", "-100"),
            riga("2022-03-01 10:00:00", VERSAMENTO, "DOT", "-10"),
            riga("2022-03-01 11:00:00", VERSAMENTO, "USDT", "-50"),
            riga("2022-03-01 11:00:00", VERSAMENTO, "DOT", "-5"),
            riga("2022-03-02 10:00:00", RITIRO, "BUSD", "99"),
            riga("2022-03-02 10:00:00", RITIRO, "DOT", "10.1"),
            riga("2022-03-02 10:00:30", RITIRO, "USDT", "50.5"),
            riga("2022-03-02 10:00:30", RITIRO, "DOT", "4.95"));

    @Test
    void unoScambioPerPoolPortaIlSottoWalletAZero() throws Exception {
        importa(DUE_POOL);
        Map<String, BigDecimal> prima = saldi();
        assertSaldo(prima, SOTTOWALLET + " DOT", "-0.05");
        assertSaldo(prima, SOTTOWALLET + " BUSD", "1");
        assertSaldo(prima, SOTTOWALLET + " USDT", "-0.5");

        //Il calcolo non scrive niente: gli scambi aspettano la conferma dell'utente
        assertEquals(2, chiudi());
        assertEquals(2, PoolInterne.ScambiImportazione);
        assertTrue(scambi().isEmpty(), "nessuno scambio senza conferma");
        assertEquals(prima, saldi());
        assertEquals(2, PoolInterne.InAttesa().size());
        assertEquals(null, Principale_ScambiPool.Avviso(Principale_ScambiPool.Leggi(PoolInterne.InAttesa())));
        assertEquals(2, PoolInterne.ScriviInAttesa());
        assertTrue(PoolInterne.InAttesa().isEmpty());
        assertEquals(0, PoolInterne.NonRicostruitiImportazione);
        //DOT/BUSD: la pool ha dato 0,1 DOT per 1 BUSD; DOT/USDT: 0,5 USDT per 0,05 DOT
        String[] s1 = scambio("BUSD/DOT");
        assertNotNull(s1, () -> "scambi: " + scambi().stream().map(m -> m[0]).toList());
        assertEquals("BUSD", s1[8]);
        assertQta("-1", s1[10]);
        assertEquals("DOT", s1[11]);
        assertQta("0.1", s1[13]);
        String[] s2 = scambio("DOT/USDT");
        assertNotNull(s2);
        assertEquals("DOT", s2[8]);
        assertQta("-0.05", s2[10]);
        assertEquals("USDT", s2[11]);
        assertQta("0.5", s2[13]);
        for (String[] s : List.of(s1, s2)) {
            assertEquals("Binance", s[3], "lo scambio resta sull'exchange, quindi nel gruppo wallet: " + s[0]);
            assertEquals(SOTTOWALLET, s[4], s[0]);
            assertFalse(s[0].endsWith("_TI"), "uno scambio, non un trasferimento interno: " + s[0]);
            assertEquals("", s[18], s[0]);
            assertEquals("A", s[22], s[0]);
            assertEquals("SI", s[32], "valore dalla gamba del ritiro, senza cercare prezzi: " + s[0]);
        }
        //Valore: la moneta ricevuta al prezzo della sua gamba del ritiro (10,1 DOT valgono 1,00 euro)
        assertEquals("0.01", s1[15]);
        //Nello stesso secondo del ritiro, e prima delle sue gambe
        assertTrue(s1[0].startsWith("20220302100000_"), s1[0]);
        assertTrue(s2[0].startsWith("20220302100030_"), s2[0]);
        String primaDelRitiro = Principale.MappaCryptoWallet.ceilingKey("20220302100000");
        assertEquals(s1[0], primaDelRitiro, "lo scambio precede le gambe del ritiro");

        Map<String, BigDecimal> dopo = saldi();
        assertSaldo(dopo, SOTTOWALLET + " DOT", "0");
        assertSaldo(dopo, SOTTOWALLET + " BUSD", "0");
        assertSaldo(dopo, SOTTOWALLET + " USDT", "0");
        //Principale non cambia: deposito, meno il versato, più il ritirato
        assertSaldo(dopo, "Principale DOT", "20.05");
        assertSaldo(dopo, "Principale BUSD", "199");
        assertSaldo(dopo, "Principale USDT", "100.5");
        List<String> negative = Funzioni.ControllaSaldiNegativi();
        assertTrue(negative.stream().noneMatch(n -> n.contains(SOTTOWALLET)), negative::toString);
        //Le gambe dei ritiri sono marcate
        for (String[] g : gambe("20220302", RITIRO)) {
            assertEquals(PoolInterne.SCAMBIO_CREATO, Derivati.Dati(g).get(PoolInterne.CHIAVE_SCAMBIO), g[0]);
        }
    }

    @Test
    void ogniRitiroSiDecideUnaVolta() throws Exception {
        importa(DUE_POOL);
        assertEquals(2, conferma());
        //Una seconda importazione non aggiunge niente
        assertEquals(0, conferma());
        assertEquals(2, scambi().size());
        //Uno scambio cancellato a mano non torna
        Principale.MappaCryptoWallet.remove(scambio("BUSD/DOT")[0]);
        assertEquals(0, conferma());
        assertEquals(1, scambi().size());
        //Reimportare il file non duplica nulla
        importa(DUE_POOL);
        assertEquals(0, conferma());
        assertEquals(1, scambi().size());
    }

    @Test
    void unRitiroParzialeChiudeLaSuaQuota() throws Exception {
        importa(List.of(
                riga("2023-05-01 09:00:00", "Deposit", "ADA", "100"),
                riga("2023-05-01 09:00:00", "Deposit", "BUSD", "100"),
                riga("2023-05-01 10:00:00", VERSAMENTO, "ADA", "-100"),
                riga("2023-05-01 10:00:00", VERSAMENTO, "BUSD", "-100"),
                //Metà della quota: √(62,5 × 40) = 50 su √(100 × 100) = 100
                riga("2023-05-10 10:00:00", RITIRO, "ADA", "62.5"),
                riga("2023-05-10 10:00:00", RITIRO, "BUSD", "40"),
                //Il resto, quando la pool è tornata al prezzo del versamento
                riga("2023-05-20 10:00:00", RITIRO, "ADA", "50"),
                riga("2023-05-20 10:00:00", RITIRO, "BUSD", "50")));
        assertEquals(1, conferma());
        //Il ritiro parziale chiude metà del versato (50 + 50): la pool ha dato 12,5 ADA per 10 BUSD
        String[] s = scambio("ADA/BUSD");
        assertNotNull(s);
        assertTrue(s[0].startsWith("20230510100000_"), s[0]);
        assertEquals("BUSD", s[8]);
        assertQta("-10", s[10]);
        assertEquals("ADA", s[11]);
        assertQta("12.5", s[13]);
        //Il secondo ritiro torna esatto con l'altra metà: nessuno scambio, e il sotto-wallet non è mai sotto zero
        Map<String, BigDecimal> dopo = saldi();
        assertSaldo(dopo, SOTTOWALLET + " ADA", "0");
        assertSaldo(dopo, SOTTOWALLET + " BUSD", "0");
        assertTrue(Funzioni.ControllaSaldiNegativi().stream().noneMatch(n -> n.contains(SOTTOWALLET)));
    }

    @Test
    void unVersamentoConUnaMonetaSolaNonSiRicostruisce() throws Exception {
        importa(List.of(
                riga("2023-06-01 09:00:00", "Deposit", "USDT", "100"),
                //Binance scambia da sé metà degli USDT in BTC: il file mostra solo gli USDT
                riga("2023-06-01 10:00:00", VERSAMENTO, "USDT", "-100"),
                riga("2023-06-09 10:00:00", RITIRO, "BTC", "0.002"),
                riga("2023-06-09 10:00:00", RITIRO, "USDT", "49")));
        assertEquals(0, conferma());
        assertEquals(1, PoolInterne.NonRicostruitiImportazione, "il ritiro lascia il sotto-wallet negativo in BTC");
        assertTrue(scambi().isEmpty());
        assertTrue(Funzioni.ControllaSaldiNegativi().contains("Binance;" + SOTTOWALLET + ";BTC"));
        //Non si marca: alla prossima importazione si riprova
        for (String[] g : gambe("20230609", RITIRO)) assertFalse(Derivati.Dati(g).containsKey(PoolInterne.CHIAVE_SCAMBIO), g[0]);
    }

    @Test
    void conUnVersamentoNonAncoraImportatoSiRiprovaDopo() throws Exception {
        //Prima il file più recente: il secondo versamento e il ritiro di tutta la pool, senza il primo versamento
        importa(List.of(
                riga("2023-08-01 09:00:00", "Deposit", "ADA", "100"),
                riga("2023-08-01 09:00:00", "Deposit", "BUSD", "100"),
                riga("2023-08-05 10:00:00", VERSAMENTO, "ADA", "-50"),
                riga("2023-08-05 10:00:00", VERSAMENTO, "BUSD", "-50"),
                riga("2023-08-20 10:00:00", RITIRO, "ADA", "125"),
                riga("2023-08-20 10:00:00", RITIRO, "BUSD", "80")));
        assertEquals(0, conferma(), "il ritiro porta via il doppio della liquidità nota");
        assertEquals(1, PoolInterne.NonRicostruitiImportazione);
        for (String[] g : gambe("20230820", RITIRO)) assertFalse(Derivati.Dati(g).containsKey(PoolInterne.CHIAVE_SCAMBIO), g[0]);
        //Poi il file più vecchio con il primo versamento: ora la pool torna
        importa(List.of(
                riga("2023-07-25 09:00:00", "Deposit", "ADA", "50"),
                riga("2023-07-25 09:00:00", "Deposit", "BUSD", "50"),
                riga("2023-07-25 10:00:00", VERSAMENTO, "ADA", "-50"),
                riga("2023-07-25 10:00:00", VERSAMENTO, "BUSD", "-50")));
        assertEquals(1, conferma());
        String[] s = scambio("ADA/BUSD");
        assertNotNull(s);
        assertEquals("BUSD", s[8]);
        assertQta("-20", s[10]);
        assertEquals("ADA", s[11]);
        assertQta("25", s[13]);
        Map<String, BigDecimal> dopo = saldi();
        assertSaldo(dopo, SOTTOWALLET + " ADA", "0");
        assertSaldo(dopo, SOTTOWALLET + " BUSD", "0");
    }

    @Test
    void unaDifferenzaConLoStessoSegnoNonEUnoScambio() throws Exception {
        importa(List.of(
                riga("2023-07-01 09:00:00", "Deposit", "ADA", "10"),
                riga("2023-07-01 09:00:00", "Deposit", "BUSD", "10"),
                riga("2023-07-01 10:00:00", VERSAMENTO, "ADA", "-10"),
                riga("2023-07-01 10:00:00", VERSAMENTO, "BUSD", "-10"),
                //Più di entrambe le monete: commissioni della pool, non uno scambio
                riga("2023-07-30 10:00:00", RITIRO, "ADA", "10.1"),
                riga("2023-07-30 10:00:00", RITIRO, "BUSD", "10.1")));
        assertEquals(0, conferma());
        assertEquals(1, PoolInterne.NonRicostruitiImportazione);
        assertTrue(scambi().isEmpty());
    }

    @Test
    void inUnAnnoConUnaDefinitivaLoScambioAspettaLaScelta() throws Exception {
        PoolInterne.AnniConDefinitiva = () -> Set.of("2022");
        importa(DUE_POOL);
        assertEquals(2, chiudi());
        assertTrue(scambi().isEmpty());
        assertEquals(2, PoolInterne.InAttesa().size());
        String[] avviso = Principale_ScambiPool.Avviso(Principale_ScambiPool.Leggi(PoolInterne.InAttesa()));
        assertEquals("Gli scambi sono in un anno con la dichiarazione presentata: 2022", avviso[0], "la domanda avvisa degli anni dichiarati");
        //Una seconda passata prima della scelta non li duplica
        assertEquals(0, chiudi());
        assertEquals(2, PoolInterne.InAttesa().size());
        //Registrandoli adesso nascono come gli altri
        assertEquals(2, PoolInterne.ScriviInAttesa());
        assertEquals(2, scambi().size());
        assertTrue(PoolInterne.InAttesa().isEmpty());
        assertEquals(0, chiudi());
    }

    @Test
    void piuTardiNonScriveNeMarcaETornaAllaProssima() throws Exception {
        importa(DUE_POOL);
        assertEquals(2, chiudi());
        PoolInterne.ScartaInAttesa();
        assertTrue(scambi().isEmpty());
        for (String[] g : gambe("20220302", RITIRO)) assertFalse(Derivati.Dati(g).containsKey(PoolInterne.CHIAVE_SCAMBIO), g[0]);
        //Alla prossima importazione la domanda torna
        assertEquals(2, chiudi());
        assertEquals(2, PoolInterne.InAttesa().size());
    }

    @Test
    void lasciatiInUnAnnoDichiaratoNonSiRipropongono() throws Exception {
        PoolInterne.AnniConDefinitiva = () -> Set.of("2022");
        importa(DUE_POOL);
        chiudi();
        PoolInterne.LasciaInAttesa();
        for (String[] g : gambe("20220302", RITIRO)) {
            assertEquals(PoolInterne.SCAMBIO_LASCIATO, Derivati.Dati(g).get(PoolInterne.CHIAVE_SCAMBIO), g[0]);
        }
        PoolInterne.AnniConDefinitiva = Set::of;
        assertEquals(0, chiudi());
        assertTrue(PoolInterne.InAttesa().isEmpty());
        assertTrue(scambi().isEmpty());
    }

    /** I sotto-wallet della configurazione di Binance, come li legge il ripiego dalle configurazioni di importazione. */
    private static PoolInterne.Ripiego ripiego() {
        java.util.Set<String> causali = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        causali.addAll(List.of(VERSAMENTO, RITIRO));
        return PoolInterne.CalcolaRipiego(List.of(new Principale_PoolLiquidita.SottoWalletPool(cfg.nomeExchange, SOTTOWALLET, causali)));
    }

    @Test
    void ilRipiegoRiproponeILasciatiESoloConLaConfermaScrive() throws Exception {
        importa(DUE_POOL);
        chiudi();
        PoolInterne.LasciaInAttesa();
        assertEquals(0, chiudi(), "l'importazione non li ripropone");
        //Il ripiego sì, anche senza configurazione (li trova dai marcatori), e calcolarlo non scrive né marca niente
        PoolInterne.Ripiego r = PoolInterne.CalcolaRipiego(List.of());
        assertEquals(2, r.proposte.size());
        assertTrue(r.daSistemare.isEmpty());
        assertTrue(scambi().isEmpty());
        for (String[] g : gambe("20220302", RITIRO)) {
            assertEquals(PoolInterne.SCAMBIO_LASCIATO, Derivati.Dati(g).get(PoolInterne.CHIAVE_SCAMBIO), g[0]);
        }
        //Confermati, si scrivono e le gambe passano a "si"
        assertEquals(2, PoolInterne.ScriviRipiego(r.proposte));
        assertEquals(2, scambi().size());
        for (String[] g : gambe("20220302", RITIRO)) {
            assertEquals(PoolInterne.SCAMBIO_CREATO, Derivati.Dati(g).get(PoolInterne.CHIAVE_SCAMBIO), g[0]);
        }
        assertTrue(ripiego().proposte.isEmpty());
        Map<String, BigDecimal> dopo = saldi();
        assertSaldo(dopo, SOTTOWALLET + " DOT", "0");
        assertSaldo(dopo, SOTTOWALLET + " USDT", "0");
    }

    @Test
    void unoScambioCancellatoTornaSoloNelRipiego() throws Exception {
        importa(DUE_POOL);
        assertEquals(2, conferma());
        Principale.MappaCryptoWallet.remove(scambio("BUSD/DOT")[0]);
        assertEquals(0, chiudi());
        PoolInterne.Ripiego r = ripiego();
        assertEquals(1, r.proposte.size());
        assertTrue(r.proposte.get(0).chiave.startsWith("BUSD/DOT@"), r.proposte.get(0).chiave);
    }

    @Test
    void ilRipiegoNonInventaNienteSuiRitiriNonRicostruiti() throws Exception {
        importa(List.of(
                riga("2023-06-01 09:00:00", "Deposit", "USDT", "100"),
                riga("2023-06-01 10:00:00", VERSAMENTO, "USDT", "-100"),
                riga("2023-06-09 10:00:00", RITIRO, "BTC", "0.002"),
                riga("2023-06-09 10:00:00", RITIRO, "USDT", "49")));
        PoolInterne.Ripiego r = ripiego();
        assertTrue(r.proposte.isEmpty(), "nessuna proposta per un ritiro che non si ricostruisce");
        assertEquals(1, r.daSistemare.size());
        PoolInterne.DaSistemare d = r.daSistemare.get(0);
        assertEquals("BTC/USDT", d.monete);
        assertEquals(PoolInterne.MOTIVO_INCERTA, d.motivo);
        assertEquals(SOTTOWALLET, d.sottoWallet);
        assertTrue(d.idGamba.startsWith("20230609100000_"), d.idGamba);
    }

    /** Il sotto-wallet della pool si riconosce dalle configurazioni, per l'avviso della scheda delle giacenze negative. */
    @Test
    void ilSottoWalletDellaPoolSiRiconosceDalleConfigurazioni() {
        assertEquals(1, Principale_PoolLiquidita.SottoWalletDa("{\"nomeExchange\":\"Binance\",\"sottoWalletPool\":[\"Liquid Swap\"],"
                + "\"walletSpecularePerCausale\":{\"" + VERSAMENTO + "\":\"Liquid Swap\"}}").size());
        assertFalse(PoolInterne.IsSottoWalletPool("Binance", null));
    }

    /**
     * Il motore: con lo scambio la moneta ricevuta dalla pool ha il suo costo di carico, senza la parte del LIFO mancante. Un
     * prelievo di tutti i 20,05 DOT di Principale trova nella pila del gruppo i 20 depositati più i 0,1 ricevuti dalla pool DOT/BUSD
     * meno i 0,05 dati alla pool DOT/USDT.
     */
    @Test
    void conLoScambioIlLifoDellaMonetaRicevutaNonManca() throws Exception {
        List<String> file = new ArrayList<>(DUE_POOL);
        file.add(riga("2022-03-05 10:00:00", "Withdraw", "DOT", "-20.05"));
        importa(file);
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        assertTrue(lifoMancante().contains("DOT"), "senza lo scambio al prelievo mancano 0,05 DOT nella pila: " + lifoMancante());

        assertEquals(2, conferma());
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        assertFalse(lifoMancante().contains("DOT"), lifoMancante()::toString);
    }

    /** Le monete in uscita dei movimenti a cui manca una parte del LIFO (lettera A in [38]). */
    private static List<String> lifoMancante() {
        return Principale.MappaCryptoWallet.values().stream()
                .filter(v -> v[38] != null && v[38].contains("A")).map(v -> v[8]).toList();
    }

    /** A video le quantità sono in formato italiano e con tutte le cifre, nella riga dello scambio restano col punto. */
    @Test
    void leDescrizioniDegliScambiSonoInFormatoItaliano() throws Exception {
        importa(List.of(
                riga("2022-03-01 10:00:00", VERSAMENTO, "BUSD", "-100000"),
                riga("2022-03-01 10:00:00", VERSAMENTO, "DOT", "-10"),
                riga("2022-03-02 10:00:00", RITIRO, "BUSD", "98765.43210987"),
                riga("2022-03-02 10:00:00", RITIRO, "DOT", "10.125")));
        PoolInterne.Scambio s = ripiego().proposte.get(0);
        assertEquals("1.234,56789013 BUSD", PoolInterne.Da(s));
        assertEquals("0,125 DOT", PoolInterne.Riceve(s));
        assertEquals("02/03/2022 10:00:00, pool BUSD/DOT: dà 1.234,56789013 BUSD, riceve 0,125 DOT", FunzioniDate.DataItaliana(PoolInterne.Descrizione(s)));
        assertQta("-1234.56789013", s.riga[10]);
        assertQta("0.125", s.riga[13]);
    }

    /**
     * Quello che la finestra dice di ogni scambio è quello che fa il motore: lo stesso scambio fino al 2022, con gli scambi rilevanti, realizza
     * la plusvalenza e dà un costo nuovo, senza passa il costo della moneta data.
     */
    @Test
    void ilCostoPassaSoloSeLoScambioNonERilevante() throws Exception {
        for (String opzione : List.of("SI", "NO")) {
            Principale.MappaCryptoWallet.clear();
            DatabaseH2.Pers_Opzioni_Scrivi("Plusvalenze_Pre2023ScambiRilevanti", opzione);
            importa(DUE_POOL);
            chiudi();
            Principale_ScambiPool.Riga detto = Principale_ScambiPool.Leggi(PoolInterne.InAttesa()).stream().filter(x -> x.pool().equals("BUSD / DOT")).findFirst().orElseThrow();
            assertEquals(opzione.equals("SI"), detto.rilevante(), "opzione " + opzione);
            assertEquals(opzione.equals("SI") ? "Si calcola la plusvalenza o la minusvalenza.\nDOT prende un nuovo costo di carico."
                    : "Nessuna plusvalenza.\nIl costo di carico passa da BUSD a DOT.", Principale_ScambiPool.Effetto(detto));
            PoolInterne.ScriviInAttesa();
            Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
            String[] s = scambio("BUSD/DOT");
            assertEquals(opzione.equals("SI") ? "S" : "N", s[33], "opzione " + opzione);
            assertEquals(0, new BigDecimal(s[17]).compareTo(new BigDecimal(opzione.equals("SI") ? s[15] : s[16])), "opzione " + opzione + ": " + s[15] + " " + s[16] + " " + s[17]);
        }
        DatabaseH2.Pers_Opzioni_Scrivi("Plusvalenze_Pre2023ScambiRilevanti", "NO");
    }

    // ------------------------------------------------------------------ la finestra degli scambi

    /** Con le spunte se ne può registrare uno solo: l'altro non si marca e torna da solo alla prossima importazione. */
    @Test
    void siScrivonoSoloGliScambiScelti() throws Exception {
        importa(DUE_POOL);
        chiudi();
        List<PoolInterne.Scambio> attesa = PoolInterne.InAttesa();
        PoolInterne.Scambio scelto = attesa.stream().filter(x -> PoolInterne.Pool(x).equals("DOT/USDT")).findFirst().orElseThrow();
        assertEquals(1, PoolInterne.ScriviInAttesa(List.of(scelto)));
        assertTrue(PoolInterne.InAttesa().isEmpty());
        assertEquals(1, scambi().size());
        assertNotNull(scambio("DOT/USDT"));
        assertEquals(1, chiudi(), "torna solo quello rimandato");
        assertEquals("BUSD/DOT", PoolInterne.Pool(PoolInterne.InAttesa().get(0)));
        //senza nessuna spunta non si scrive e non si marca niente
        assertEquals(0, PoolInterne.ScriviInAttesa(List.of()));
        assertEquals(1, scambi().size());
        assertEquals(1, chiudi());
        assertEquals(1, PoolInterne.ScriviInAttesa());
        Map<String, BigDecimal> dopo = saldi();
        for (String m : List.of("DOT", "USDT", "BUSD")) assertSaldo(dopo, SOTTOWALLET + " " + m, "0");
    }

    /** I numeri del riquadro «Come nasce lo scambio»: versati meno ritirati è lo scambio, anche con un ritiro parziale. */
    @Test
    void ilContoDiUnoScambioTorna() throws Exception {
        importa(List.of(
                riga("2022-03-01 10:00:00", VERSAMENTO, "BUSD", "-400"),
                riga("2022-03-01 10:00:00", VERSAMENTO, "DOT", "-10"),
                riga("2022-03-02 10:00:00", RITIRO, "BUSD", "192.4"),
                riga("2022-03-02 10:00:00", RITIRO, "DOT", "5.2"),
                riga("2022-03-05 10:00:00", RITIRO, "BUSD", "212.8"),
                riga("2022-03-05 10:00:00", RITIRO, "DOT", "4.7")));
        chiudi();
        List<Principale_ScambiPool.Riga> righe = Principale_ScambiPool.Leggi(PoolInterne.InAttesa());
        assertEquals(List.of("02/03/2022 10:00:00", "05/03/2022 10:00:00"), righe.stream().map(Principale_ScambiPool.Riga::ritiro).toList());
        Map<String, BigDecimal> versati = new TreeMap<>();
        for (Principale_ScambiPool.Riga x : righe) {
            versati.merge(x.ceduta(), x.versatiCeduta(), BigDecimal::add);
            versati.merge(x.ricevuta(), x.versatiRicevuta(), BigDecimal::add);
        }
        assertQta("400", versati.get("BUSD").toPlainString());
        assertQta("10", versati.get("DOT").toPlainString());
        assertEquals("BUSD", righe.get(0).ceduta());
        assertQta("192.4", righe.get(0).scambio().ritirataData.toPlainString());
        assertQta("5.2", righe.get(0).scambio().ritirataRicevuta.toPlainString());
    }

    @Test
    void sottoIlPulsanteCeQuelloCheRestaSottoZero() throws Exception {
        importa(DUE_POOL);
        chiudi();
        List<Principale_ScambiPool.Riga> righe = Principale_ScambiPool.Leggi(PoolInterne.InAttesa());
        var saldi = Principale_ScambiPool.Saldi(righe);
        Principale_ScambiPool.Riga busd = righe.stream().filter(x -> x.pool().equals("BUSD / DOT")).findFirst().orElseThrow();
        Principale_ScambiPool.Riga usdt = righe.stream().filter(x -> x.pool().equals("DOT / USDT")).findFirst().orElseThrow();
        assertEquals(Set.of("DOT", "USDT"), Principale_ScambiPool.SottoZero(righe, List.of(), saldi));
        assertEquals(Set.of("USDT"), Principale_ScambiPool.SottoZero(righe, List.of(busd), saldi));
        assertEquals(Set.of("DOT"), Principale_ScambiPool.SottoZero(righe, List.of(usdt), saldi));
        assertEquals(Set.of(), Principale_ScambiPool.SottoZero(righe, righe, saldi));
        assertEquals("Diventano movimenti del conto Liquid Swap.\nNella pool nessuna moneta resta sotto zero.", Principale_ScambiPool.SottoRegistra(righe, 2, false, Set.of()));
        assertEquals("Diventa un movimento del conto Liquid Swap.\nQuello senza spunta resta per la prossima volta.", Principale_ScambiPool.SottoRegistra(righe, 1, false, Set.of("DOT")));
        assertEquals("Diventa un movimento del conto Liquid Swap.\nNella pool resta sotto zero DOT.", Principale_ScambiPool.SottoRegistra(righe, 1, true, Set.of("DOT")));
    }

    /** La finestra è una per i due punti: dopo l'importazione le spunte partono accese, dalla scheda spente. */
    @Test
    void laFinestraConLeSpunte() throws Exception {
        PoolInterne.AnniConDefinitiva = () -> Set.of("2022");
        importa(DUE_POOL);
        chiudi();
        List<GUI_ScambiPool.Scelta> scelte = new ArrayList<>();
        GUI_ScambiPool.Pannello p = new GUI_ScambiPool.Pannello(Principale_ScambiPool.Leggi(PoolInterne.InAttesa()), List.of(), false, scelte::add);
        assertEquals(2, p.Spuntati().size());
        assertEquals("Registra 2 scambi", p.registra.getText());
        p.elenco.setValueAt(false, 0, 0);
        assertEquals("Registra uno scambio", p.registra.getText());
        assertTrue(p.sottoRegistra.getText().contains("Quello senza spunta resta per la prossima volta"));
        assertEquals("Spunta tutti", p.tutti.getText());
        p.elenco.setValueAt(false, 1, 0);
        assertFalse(p.registra.isEnabled());
        p.tutti.doClick();
        assertEquals(2, p.Spuntati().size());
        assertEquals("Togli tutte le spunte", p.tutti.getText());
        for (javax.swing.JButton b : List.of(p.registra, p.piuTardi, p.nonRegistrare)) b.doClick();
        assertEquals(List.of(GUI_ScambiPool.Scelta.REGISTRA, GUI_ScambiPool.Scelta.PIU_TARDI, GUI_ScambiPool.Scelta.NON_REGISTRARE), scelte);
        //la riga scelta cambia il riquadro sotto
        p.elenco.setRowSelectionInterval(1, 1);
        assertEquals(Principale_ScambiPool.Effetto(p.righe.get(1)), p.effetto.getText());

        GUI_ScambiPool.Pannello scheda = new GUI_ScambiPool.Pannello(Principale_ScambiPool.Leggi(ripiego().proposte), List.of(), true, scelte::add);
        assertTrue(scheda.Spuntati().isEmpty());
        assertFalse(scheda.registra.isEnabled());
        assertEquals("Chiudi", scheda.piuTardi.getText());
        assertTrue(scambi().isEmpty(), "la finestra da sola non scrive niente");
    }

    /** Solo ritiri da sistemare a mano: niente elenco, niente pulsante che registra. E su uno schermo basso ci sta comunque. */
    @Test
    void laFinestraSenzaScambiEQuellaConTanti() throws Exception {
        importa(List.of(
                riga("2025-07-01 10:00:00", VERSAMENTO, "BNB", "-1"),
                riga("2025-09-01 10:00:00", RITIRO, "BNB", "0.52"),
                riga("2025-09-01 10:00:00", RITIRO, "BTC", "0.0035")));
        PoolInterne.Ripiego r = ripiego();
        assertTrue(r.proposte.isEmpty());
        assertEquals(1, r.daSistemare.size());
        GUI_ScambiPool.Pannello p = new GUI_ScambiPool.Pannello(List.of(), r.daSistemare, true, x -> { });
        assertEquals(null, p.registra.getParent());
        assertEquals(1, p.manuali.getRowCount());
        assertTrue(p.Misura(1326, 728).height <= 728);

        Principale.MappaCryptoWallet.clear();
        List<String> tante = new ArrayList<>();
        for (int i = 1; i <= 12; i++) {
            String m = String.format("%02d", i);
            tante.add(riga("2025-" + m + "-01 10:00:00", VERSAMENTO, "DOT", "-10"));
            tante.add(riga("2025-" + m + "-01 10:00:00", VERSAMENTO, "USDT", "-50"));
            tante.add(riga("2025-" + m + "-05 10:00:00", RITIRO, "DOT", "9.9"));
            tante.add(riga("2025-" + m + "-05 10:00:00", RITIRO, "USDT", "50.505051"));
        }
        importa(tante);
        chiudi();
        GUI_ScambiPool.Pannello q = new GUI_ScambiPool.Pannello(Principale_ScambiPool.Leggi(PoolInterne.InAttesa()), r.daSistemare, true, x -> { });
        assertEquals(12, q.righe.size());
        java.awt.Dimension largo = q.Misura(1880, 1160), basso = q.Misura(1326, 728);
        assertEquals(1040, basso.width);
        assertTrue(basso.height <= 728 && largo.height > basso.height, largo + " " + basso);
    }

    /** La spiegazione sotto il pulsante cambia con le spunte e la finestra no: nello spazio tenuto deve starci ogni volta per intero. */
    @Test
    void laSpiegazioneSottoIlPulsanteNonSiTaglia() throws Exception {
        importa(DUE_POOL);
        chiudi();
        List<Principale_ScambiPool.Riga> due = Principale_ScambiPool.Leggi(PoolInterne.InAttesa());
        for (List<Principale_ScambiPool.Riga> righe : List.of(due.subList(0, 1), due)) {
            for (boolean scheda : new boolean[] {false, true}) {
                GUI_ScambiPool.Pannello p = new GUI_ScambiPool.Pannello(righe, List.of(), scheda, x -> { });
                //molte larghezze: con il carattere dei test una sola potrebbe non mandare a capo proprio la frase più lunga
                for (int larga = 700; larga <= 1040; larga += 10) {
                    p.setSize(p.Misura(larga, 2000));
                    for (int spunte = 0; spunte < (1 << righe.size()); spunte++) {
                        for (int i = 0; i < righe.size(); i++) p.elenco.setValueAt((spunte & (1 << i)) != 0, i, 0);
                        GUI_ScambiPool.Pannello.Disponi(p);
                        java.awt.geom.Rectangle2D fine = p.sottoRegistra.modelToView2D(p.sottoRegistra.getText().length());
                        assertTrue(fine.getMaxY() <= p.sottoRegistra.getHeight() + 1, larga + ": " + p.sottoRegistra.getText() + " alto " + fine.getMaxY() + " in " + p.sottoRegistra.getHeight());
                    }
                }
            }
        }
        assertEquals("Diventano movimenti del conto Liquid Swap.\nNella pool resta sotto zero A, B, C e altre 2.",
                Principale_ScambiPool.SottoRegistra(due, 2, true, new java.util.TreeSet<>(Set.of("A", "B", "C", "D", "E"))));
    }

    @Test
    void iTestiDellaFinestraSeguonoLeRegole() throws Exception {
        importa(DUE_POOL);
        chiudi();
        List<Principale_ScambiPool.Riga> righe = Principale_ScambiPool.Leggi(PoolInterne.InAttesa()), una = righe.subList(0, 1);
        List<String> testi = new ArrayList<>(List.of(Principale_ScambiPool.SOTTO_NON_REGISTRARE, Principale_ScambiPool.SOTTO_CHIUDI, Principale_ScambiPool.NotaAMano(1), Principale_ScambiPool.NotaAMano(2),
                Principale_ScambiPool.TestoNiente("BNB"), Principale_ScambiPool.SottoPiuTardi(righe), Principale_ScambiPool.Effetto(righe.get(0))));
        for (int n : new int[] {0, 1, 2}) for (boolean scheda : new boolean[] {true, false}) testi.add(Principale_ScambiPool.Spiegazione(n, scheda, 1));
        for (int n : new int[] {0, 1}) testi.add(Principale_ScambiPool.SottoRegistra(una, n, true, Set.of("DOT")));
        for (String t : testi) {
            assertFalse(t.contains(";"), t);
            for (String riga : t.split("\n")) assertFalse(riga.contains(". "), "più frasi su una riga: " + riga);
        }
        assertTrue(Principale_ScambiPool.TestoNiente("BNB").contains("BNB va sotto zero per un altro motivo"));
        assertEquals("Non si registra niente.\nLa domanda torna alla prossima importazione di Binance.", Principale_ScambiPool.SottoPiuTardi(righe));
        assertEquals("Registralo", Principale_ScambiPool.PulsanteRegistra(1, 1));
    }

    @Test
    void laConfigurazioneDiBinanceDichiaraIlSottoWalletDellaPool() {
        assertEquals(List.of(SOTTOWALLET), cfg.sottoWalletPool);
        assertEquals(SOTTOWALLET, cfg.walletSpecularePerCausale.get(VERSAMENTO));
        assertEquals(SOTTOWALLET, cfg.walletSpecularePerCausale.get(RITIRO));
    }
}
