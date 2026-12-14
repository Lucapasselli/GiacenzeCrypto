package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * I token a saldo variabile ({@link RebasingAutomatico}, decisioni dell'utente del 13 e 14/12/2026): l'interesse si registra al primo
 * movimento successivo, come ricompensa, dalla differenza fra il saldo sulla blockchain a fine del blocco prima e quello dell'archivio.
 * Un saldo più basso diventa un prelievo da classificare con una nota. Saldi letti da una fonte finta, righe inventate.
 */
class RebasingAutomaticoTest {

    private static final String STETH = "0xae7ab96520DE3A18E5e111B5EaAb095312D7fE84";
    private static final String ALTRO = "0x1111111111111111111111111111111111111111";
    private static final String WALLET = "0x2222222222222222222222222222222222222222";

    @TempDir
    static Path tempDir;

    @BeforeAll
    static void apreDatabaseTemporaneo() {
        VarStatiche.setWorkingDirectory(tempDir.toString() + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase(), "Impossibile creare il database H2 temporaneo per i test");
    }

    @AfterAll
    static void chiudeDatabase() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    private java.util.function.Supplier<List<TokenRebasing.Token>> fonteToken;
    private java.util.function.Supplier<Set<String>> anni;

    @BeforeEach
    void prepara() {
        fonteToken = TokenRebasing.Fonte;
        anni = RebasingAutomatico.AnniConDefinitiva;
        TokenRebasing.Fonte = () -> List.of(new TokenRebasing.Token("ETH", STETH.toLowerCase(), "stETH"));
        RebasingAutomatico.AnniConDefinitiva = () -> Set.of();
    }

    @AfterEach
    void ripristina() {
        TokenRebasing.Fonte = fonteToken;
        RebasingAutomatico.AnniConDefinitiva = anni;
    }

    /** 10 stETH ricevuti al blocco 100 (10/01/2025), 4 ceduti al blocco 200 (10/04/2025). */
    private static Map<String, String[]> archivio() {
        Map<String, String[]> m = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        String[] ricevuti = riga("20250110100000_BC.ETH." + WALLET + ".0xaaa_001_001_DC", "2025-01-10 10:00", "", "", "stETH", "10", "100");
        String[] ceduti = riga("20250410100000_BC.ETH." + WALLET + ".0xbbb_001_001_PC", "2025-04-10 10:00", "stETH", "-4", "", "", "200");
        m.put(ricevuti[0], ricevuti);
        m.put(ceduti[0], ceduti);
        return m;
    }

    private static Map<Long, BigDecimal> saldi;

    private static final RebasingAutomatico.Fonte FONTE = (rete, wallet, token, blocco) -> saldi == null ? null : saldi.get(blocco);

    // ------------------------------------------------------------------------------------------------------ l'interesse

    @Test
    void ilSaldoPiuAltoDellArchivioDiventaUnaRicompensaPrimaDelMovimento() {
        Map<String, String[]> m = archivio();
        saldi = Map.of(199L, new BigDecimal("10.07"));
        List<String> nuovi = new ArrayList<>();
        RebasingAutomatico.Esito e = RebasingAutomatico.Classifica(List.of("20250410100000_BC.ETH." + WALLET + ".0xbbb_001_001_PC"), m, nuovi, FONTE);
        assertEquals(1, e.Rewards);
        assertEquals(0, e.Cali);
        assertEquals(1, nuovi.size());
        String[] r = m.get(nuovi.get(0));
        assertNotNull(r);
        assertTrue(r[0].endsWith("_RW"), r[0]);
        assertEquals("STAKING REWARD", r[5]);
        assertEquals("Wallet", r[4]);
        assertEquals("stETH", r[11]);
        assertEquals(0, new BigDecimal("0.07").compareTo(new BigDecimal(r[13])));
        assertEquals(STETH.toLowerCase(), r[28].toLowerCase());
        assertEquals("200", r[23], "lo stesso blocco del movimento");
        assertTrue(r[21].startsWith("Interesse maturato dal token"), "la nota dice cos'è: " + r[21]);
        assertTrue(r[0].compareToIgnoreCase("20250410100000_BC.ETH." + WALLET + ".0xbbb_001_001_PC") < 0, "prima del movimento: " + r[0]);
    }

    @Test
    void unSaldoUgualeOSottoLaSogliaNonScriveNiente() {
        Map<String, String[]> m = archivio();
        saldi = Map.of(199L, new BigDecimal("10.0000000000001"));
        List<String> nuovi = new ArrayList<>();
        RebasingAutomatico.Esito e = RebasingAutomatico.Classifica(List.of("20250410100000_BC.ETH." + WALLET + ".0xbbb_001_001_PC"), m, nuovi, FONTE);
        assertEquals(0, e.Rewards + e.Cali, "gli arrotondamenti di stETH (1-2 wei) non sono interessi");
        assertTrue(nuovi.isEmpty());
        assertEquals(2, m.size());
    }

    @Test
    void unSaldoNonLettoNonScriveNienteEDiceloNelResoconto() {
        Map<String, String[]> m = archivio();
        saldi = null;
        List<String> nuovi = new ArrayList<>();
        RebasingAutomatico.Esito e = RebasingAutomatico.Classifica(List.of("20250410100000_BC.ETH." + WALLET + ".0xbbb_001_001_PC"), m, nuovi, FONTE);
        assertTrue(nuovi.isEmpty());
        assertEquals(1, e.Avvisi.size());
        assertTrue(e.Avvisi.get(0).contains("199"), e.Avvisi.get(0));
    }

    // ------------------------------------------------------------------------------------------------------ il calo

    @Test
    void unSaldoPiuBassoDiventaUnPrelievoDaClassificareConUnaNota() {
        Map<String, String[]> m = archivio();
        saldi = Map.of(199L, new BigDecimal("9.98"));
        List<String> nuovi = new ArrayList<>();
        RebasingAutomatico.Esito e = RebasingAutomatico.Classifica(List.of("20250410100000_BC.ETH." + WALLET + ".0xbbb_001_001_PC"), m, nuovi, FONTE);
        assertEquals(1, e.Cali);
        assertEquals(0, e.Rewards);
        String[] r = m.get(nuovi.get(0));
        assertTrue(r[0].endsWith("_PC"), r[0]);
        assertEquals("stETH", r[8]);
        assertEquals(0, new BigDecimal("-0.02").compareTo(new BigDecimal(r[10])));
        assertTrue(r[21].contains("più basso") && r[21].contains("Da classificare"), "la nota dice perché: " + r[21]);
        assertTrue(r[18].isBlank(), "da classificare: nessun sottotipo");
    }

    // ------------------------------------------------------------------------------------------------------ cosa non si scrive

    @Test
    void unaDifferenzaNonPlausibileComeInteresseNonSiScrive() {
        Map<String, String[]> m = archivio();
        saldi = Map.of(199L, new BigDecimal("14")); //4 stETH in tre mesi sono il 40%: un trasferimento mancante, non un interesse
        List<String> nuovi = new ArrayList<>();
        RebasingAutomatico.Esito e = RebasingAutomatico.Classifica(List.of("20250410100000_BC.ETH." + WALLET + ".0xbbb_001_001_PC"), m, nuovi, FONTE);
        assertTrue(nuovi.isEmpty());
        assertEquals(1, e.Avvisi.size());
        assertTrue(e.Avvisi.get(0).contains("non plausibile"), e.Avvisi.get(0));
        assertFalse(RebasingAutomatico.Plausibile(new BigDecimal("1"), BigDecimal.ZERO, 3600), "con saldo zero non e' un interesse");
        assertTrue(RebasingAutomatico.Plausibile(new BigDecimal("0.07"), new BigDecimal("10"), 90L * 24 * 3600));
    }

    @Test
    void ilPrimoMovimentoDelTokenNonSiConfronta() {
        Map<String, String[]> m = archivio();
        saldi = Map.of(99L, new BigDecimal("3"), 199L, new BigDecimal("10")); //qualcosa gia' c'era prima: non e' compito di questa classe
        List<String> nuovi = new ArrayList<>();
        RebasingAutomatico.Esito e = RebasingAutomatico.Classifica(List.of("20250110100000_BC.ETH." + WALLET + ".0xaaa_001_001_DC"), m, nuovi, FONTE);
        assertEquals(0, e.Rewards + e.Cali);
        assertTrue(e.Avvisi.isEmpty());
    }

    @Test
    void soloIMovimentiAppenaImportatiEDelleSoleReteInElenco() {
        Map<String, String[]> m = archivio();
        saldi = Map.of(199L, new BigDecimal("10.07"));
        List<String> nuovi = new ArrayList<>();
        //Nessun movimento fra quelli appena importati: nessuna riga
        assertEquals(0, RebasingAutomatico.Classifica(List.of(), m, nuovi, FONTE).Rewards);
        //Token fuori elenco
        String[] altro = riga("20250410100000_BC.ETH." + WALLET + ".0xccc_001_001_DC", "2025-04-10 10:00", "", "", "XYZ", "5", "200");
        altro[28] = ALTRO;
        m.put(altro[0], altro);
        assertEquals(0, RebasingAutomatico.Classifica(List.of(altro[0]), m, nuovi, FONTE).Rewards);
        //Un altro sottowallet non e' l'indirizzo
        Map<String, String[]> m2 = archivio();
        for (String[] v : m2.values()) v[4] = "Piattaforma/DeFi";
        assertEquals(0, RebasingAutomatico.Classifica(List.of("20250410100000_BC.ETH." + WALLET + ".0xbbb_001_001_PC"), m2, nuovi, FONTE).Rewards);
    }

    @Test
    void negliAnniConUnaDichiarazioneDefinitivaNonSiScrive() {
        RebasingAutomatico.AnniConDefinitiva = () -> Set.of("2025");
        Map<String, String[]> m = archivio();
        saldi = Map.of(199L, new BigDecimal("10.07"));
        List<String> nuovi = new ArrayList<>();
        RebasingAutomatico.Esito e = RebasingAutomatico.Classifica(List.of("20250410100000_BC.ETH." + WALLET + ".0xbbb_001_001_PC"), m, nuovi, FONTE);
        assertTrue(nuovi.isEmpty());
        assertEquals(1, e.InAnniDichiarati);
    }

    @Test
    void conPiuMovimentiL_interesseGiaScrittoEntraNelSaldoDelConfrontoSuccessivo() {
        Map<String, String[]> m = archivio();
        String[] terzo = riga("20250710100000_BC.ETH." + WALLET + ".0xddd_001_001_PC", "2025-07-10 10:00", "stETH", "-1", "", "", "300");
        m.put(terzo[0], terzo);
        //Blocco 199: 10,07 (interesse 0,07). Blocco 299: archivio 10 - 4 + 0,07 = 6,07, chain 6,12: interesse 0,05
        saldi = Map.of(199L, new BigDecimal("10.07"), 299L, new BigDecimal("6.12"));
        List<String> nuovi = new ArrayList<>();
        RebasingAutomatico.Esito e = RebasingAutomatico.Classifica(List.of(m.keySet().toArray(new String[0])), m, nuovi, FONTE);
        assertEquals(2, e.Rewards, "un interesse per ogni movimento successivo, senza contare due volte il primo");
        BigDecimal somma = BigDecimal.ZERO;
        for (String id : nuovi) somma = somma.add(new BigDecimal(m.get(id)[13]));
        assertEquals(0, new BigDecimal("0.12").compareTo(somma));
    }

    @Test
    void ilFileDiConfigurazioneSiLeggeEIndirizziSiCercanoSenzaMaiuscole() {
        TokenRebasing.Fonte = fonteToken;
        List<TokenRebasing.Token> l = TokenRebasing.Interpreta("{\"token\":[{\"rete\":\"eth\",\"indirizzo\":\"" + STETH + "\",\"simbolo\":\"stETH\"},"
                + "{\"rete\":\"ETH\",\"indirizzo\":\"non-un-indirizzo\"}]}", "TokenRebasing");
        assertEquals(1, l.size(), "gli elementi non validi si saltano");
        assertEquals("ETH", l.get(0).rete());
        TokenRebasing.Fonte = () -> l;
        assertNotNull(TokenRebasing.Cerca("ETH", STETH.toUpperCase().replace("0X", "0x")));
        assertNull(TokenRebasing.Cerca("BASE", STETH));
        assertNull(TokenRebasing.Interpreta("non e' json", "x"));
    }

    // ------------------------------------------------------------------------------------------------------ costruzione

    /** Una riga del wallet su ETH: {@code monetaU}/{@code qtaU} in uscita o {@code monetaE}/{@code qtaE} in entrata, sempre lo stETH. */
    private static String[] riga(String id, String data, String monetaU, String qtaU, String monetaE, String qtaE, String blocco) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = id;
        v[1] = data;
        v[3] = WALLET + " (ETH)";
        v[4] = "Wallet";
        v[8] = monetaU;
        v[9] = monetaU.isEmpty() ? "" : "Crypto";
        v[10] = qtaU;
        v[11] = monetaE;
        v[12] = monetaE.isEmpty() ? "" : "Crypto";
        v[13] = qtaE;
        v[23] = blocco;
        v[24] = "0xhash" + blocco;
        v[26] = monetaU.isEmpty() ? "" : STETH;
        v[28] = monetaE.isEmpty() ? "" : STETH;
        v[34] = "ETH";
        return v;
    }
}
