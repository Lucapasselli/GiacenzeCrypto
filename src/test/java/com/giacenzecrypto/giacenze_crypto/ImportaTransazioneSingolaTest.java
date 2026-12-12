package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * {@link ImportaTransazioneSingola}: i controlli senza rete. Il rifiuto della transazione più recente dell'ultima
 * importata è quello che tiene intatta la ripresa dell'aggiornamento dei wallet. Dati inventati.
 */
class ImportaTransazioneSingolaTest {

    private static final String WALLET = "0x1111111111111111111111111111111111111111";
    private static final String HASH_A = "0x" + "ab".repeat(32);
    private static final String HASH_B = "0x" + "cd".repeat(32);

    @BeforeAll
    static void reti() {
        VarCondivise.CompilaMappaChain();
    }

    private static String[] riga(String wallet, String blocco, String hash) {
        String[] v = new String[Importazioni.ColonneTabella];
        java.util.Arrays.fill(v, "");
        v[0] = "20250101120000_ETH_1_1_DC";
        v[3] = wallet;
        v[23] = blocco;
        v[24] = hash;
        return v;
    }

    @Test
    void hashNormalizzatoPerRete() {
        assertEquals(HASH_A, ImportaTransazioneSingola.NormalizzaHash("ETH", "  " + HASH_A.toUpperCase().replace("0X", "0x") + " "));
        assertEquals(HASH_A, ImportaTransazioneSingola.NormalizzaHash("BSC", "ab".repeat(32)), "lo 0x si aggiunge");
        assertNull(ImportaTransazioneSingola.NormalizzaHash("ETH", "0x1234"));
        assertNull(ImportaTransazioneSingola.NormalizzaHash("ETH", WALLET), "un indirizzo non è un hash");
        assertEquals("ab".repeat(32), ImportaTransazioneSingola.NormalizzaHash("BTC", "AB".repeat(32)));
        assertEquals("AB".repeat(32), ImportaTransazioneSingola.NormalizzaHash("XRP", "ab".repeat(32)));
        assertEquals("ab".repeat(32), ImportaTransazioneSingola.NormalizzaHash("TRX", "0x" + "ab".repeat(32)));
        String algo = "A".repeat(26) + "234567".repeat(4) + "BB";
        assertEquals(algo, ImportaTransazioneSingola.NormalizzaHash("ALGO", algo.toLowerCase()));
        String sol = "5".repeat(40) + "abcdefghijkmnopqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ".substring(0, 48);
        assertEquals(sol, ImportaTransazioneSingola.NormalizzaHash("SOL", sol));
        assertNull(ImportaTransazioneSingola.NormalizzaHash("SOL", sol.replace('a', '0')), "lo zero non è base58");
    }

    @Test
    void reteGestita() {
        assertTrue(ImportaTransazioneSingola.ReteGestita("ETH"));
        assertTrue(ImportaTransazioneSingola.ReteGestita("sol"));
        assertTrue(ImportaTransazioneSingola.ReteGestita("TRX"));
        assertFalse(ImportaTransazioneSingola.ReteGestita("CELO"), "MiniPay riparte dall'archivio, non dal blocco passato");
        assertFalse(ImportaTransazioneSingola.ReteGestita("DOGE"));
        assertFalse(ImportaTransazioneSingola.ReteGestita(null));
    }

    @Test
    void ultimoBloccoSoloDelWallet() {
        List<String[]> archivio = List.of(riga(WALLET + " (ETH)", "100", HASH_A), riga(WALLET + " (ETH)", "250", HASH_B),
                riga(WALLET + " (BSC)", "9000", HASH_B), riga(WALLET + " (ETH)", "", ""), riga("Altro (ETH)", "5000", ""));
        assertEquals(250, ImportaTransazioneSingola.UltimoBloccoImportato(archivio, WALLET, "ETH"));
        assertEquals(250, ImportaTransazioneSingola.UltimoBloccoImportato(archivio, WALLET.toUpperCase().replace("0X", "0x"), "eth"));
        assertEquals(-1, ImportaTransazioneSingola.UltimoBloccoImportato(archivio, WALLET, "ARB"));
    }

    @Test
    void controlliPrimaDellaRete() {
        List<String[]> archivio = new ArrayList<>();
        archivio.add(riga(WALLET + " (ETH)", "250", HASH_A));

        ImportaTransazioneSingola.Controllo ok = ImportaTransazioneSingola.Controlla(WALLET, "ETH", HASH_B, archivio);
        assertNull(ok.errore());
        assertEquals(HASH_B, ok.hash());
        assertEquals(250, ok.ultimoBlocco());

        assertNotNull(ImportaTransazioneSingola.Controlla(WALLET, "ETH", HASH_A.toUpperCase().replace("0X", "0x"), archivio).errore(),
                "già presente, maiuscole e minuscole indifferenti");
        assertNotNull(ImportaTransazioneSingola.Controlla(WALLET, "ARB", HASH_B, archivio).errore(), "wallet mai importato su ARB");
        assertNotNull(ImportaTransazioneSingola.Controlla(WALLET, "ETH", "pippo", archivio).errore());
        assertNotNull(ImportaTransazioneSingola.Controlla(WALLET, "CELO", HASH_B, archivio).errore());
        assertNotNull(ImportaTransazioneSingola.Controlla("", "ETH", HASH_B, archivio).errore());
        //Rete chiusa: l'avviso che lo dice, non un errore di ricerca del blocco
        archivio.add(riga(WALLET + " (BLAST)", "300", HASH_A));
        assertEquals(Importazioni.Testo_ReteChiusa("BLAST", "2026-10-26"),
                ImportaTransazioneSingola.Controlla(WALLET, "BLAST", HASH_B, archivio).errore());
    }

    @Test
    void transazionePiuRecenteRifiutata() {
        assertNull(ImportaTransazioneSingola.ControllaBlocco(100, 250));
        assertNull(ImportaTransazioneSingola.ControllaBlocco(250, 250), "lo stesso blocco: l'aggiornamento riparte dal successivo");
        assertNotNull(ImportaTransazioneSingola.ControllaBlocco(251, 250));
    }

    @Test
    void finestraEFiltro() {
        assertEquals(98, ImportaTransazioneSingola.BloccoDiPartenza(100), "Cronos tiene solo i blocchi oltre quello passato");
        assertEquals(0, ImportaTransazioneSingola.BloccoDiPartenza(1));

        Map<String, TransazioneDefi> scaricate = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        TransazioneDefi a = new TransazioneDefi();
        a.HashTransazione = HASH_A.toUpperCase().replace("0X", "0x");
        TransazioneDefi b = new TransazioneDefi();
        b.HashTransazione = HASH_B;
        scaricate.put(WALLET + "." + HASH_A, a);
        scaricate.put(WALLET + "." + HASH_B, b);
        Map<String, TransazioneDefi> sola = ImportaTransazioneSingola.Filtra(scaricate, HASH_A);
        assertEquals(1, sola.size());
        assertTrue(sola.containsValue(a));
        assertTrue(ImportaTransazioneSingola.Filtra(null, HASH_A).isEmpty());
        //Algorand: l'operazione porta l'id del primo membro del gruppo, l'utente può incollarne un altro
        assertEquals(1, ImportaTransazioneSingola.Filtra(scaricate, List.of("ALTRO", HASH_B)).size());
    }

    @Test
    void doppioniCercatiFraTuttiGliHash() {
        List<String[]> archivio = List.<String[]>of(riga(WALLET + " (ETH)", "250", HASH_A));
        assertEquals(HASH_A.toUpperCase(), ImportaTransazioneSingola.GiaPresente(archivio, WALLET, "ETH", List.of(HASH_B, HASH_A.toUpperCase())), "maiuscole e minuscole indifferenti");
        assertNull(ImportaTransazioneSingola.GiaPresente(archivio, WALLET, "ETH", List.of(HASH_B)));
        assertNull(ImportaTransazioneSingola.GiaPresente(archivio, WALLET, "BSC", List.of(HASH_A)), "un altro wallet");
    }

    @Test
    void tettoDiBlocco() {
        assertEquals(1000, Importazioni.DeFi_LimitaBlocco(1000), "senza tetto non cambia nulla");
        Importazioni.DeFi_BloccoFinale = 400;
        try {
            assertEquals(400, Importazioni.DeFi_LimitaBlocco(1000));
            assertEquals(300, Importazioni.DeFi_LimitaBlocco(300));
        } finally {
            Importazioni.DeFi_BloccoFinale = 0;
        }
    }
}
