package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Conversione di un contratto NFT da per contratto a per id ({@link Principale_ConversioneNFT}). Dati inventati, nessuna rete: i
 * trasferimenti dell'explorer sono scritti a mano.
 */
class Principale_ConversioneNFTTest {

    private static final String A = "0xaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";
    private static final String W = "0x1111111111111111111111111111111111111111";
    private static final String PER_CONTRATTO = "(ARB:" + A + ")";

    private final Map<String, String[]> mappa = new TreeMap<>();

    @AfterEach
    void pulisce() {
        IdentitaNFT.ImpostaContrattiPerContrattoPerTest(Set.of());
        MovimentiStorico.ScartaBuffer();
    }

    private String[] riga(String id, String data, String hash) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = id;
        v[1] = data;
        v[3] = W + " (ARB)";
        v[5] = "DEPOSITO NFT";
        v[24] = hash;
        v[34] = "ARB";
        mappa.put(id, v);
        return v;
    }

    /** Entrata NFT del contratto, per contratto. */
    private String[] entrata(String id, String data, String hash, String qta) {
        String[] v = riga(id, data, hash);
        v[11] = PER_CONTRATTO;
        v[12] = "NFT";
        v[13] = qta;
        v[28] = A;
        v[15] = "0.00";
        return v;
    }

    @Test
    void gambe_soloQuelleDelContratto_conIdConservato() {
        String[] r1 = entrata("20240101100000_BC.ARB.w.0x01_1_1_DC", "2024-01-01 10:00", "0x01", "1");
        IdentitaNFT.ScriviId(r1, 11, "5", true);
        entrata("20240102100000_BC.ARB.w.0x02_1_1_DC", "2024-01-02 10:00", "0x02", "2");
        String[] altro = entrata("20240103100000_BC.ARB.w.0x03_1_1_DC", "2024-01-03 10:00", "0x03", "1");
        altro[11] = "#9 (ARB:" + A + ")";
        List<Principale_ConversioneNFT.Gamba> g = Principale_ConversioneNFT.Gambe(mappa.values(), "ARB", A);
        assertEquals(2, g.size(), "la riga già per id non fa parte della conversione");
        assertEquals("5", g.get(0).idToken);
        assertEquals(Principale_ConversioneNFT.FONTE_SALVATO, g.get(0).fonte);
        assertNull(g.get(1).idToken);
        assertTrue(Principale_ConversioneNFT.ServeExplorer(g));
        assertEquals(Map.of(W, 0L), Principale_ConversioneNFT.WalletDaRiscaricare(g));
    }

    @Test
    void explorer_unIdAssegna_piuIdDividono_quantitaDiverseNo() {
        entrata("20240101100000_BC.ARB.w.0x01_1_1_DC", "2024-01-01 10:00", "0x01", "1");
        entrata("20240102100000_BC.ARB.w.0x02_1_1_DC", "2024-01-02 10:00", "0x02", "3");
        entrata("20240103100000_BC.ARB.w.0x03_1_1_DC", "2024-01-03 10:00", "0x03", "2");
        List<Principale_ConversioneNFT.Gamba> g = Principale_ConversioneNFT.Gambe(mappa.values(), "ARB", A);
        List<String[]> trasferimenti = List.of(
                new String[]{"0x01", "7", "1"},
                new String[]{"0x02", "8", "1"}, new String[]{"0x02", "9", "2"},
                new String[]{"0x03", "10", "1"});
        Principale_ConversioneNFT.AbbinaExplorer(g, W, trasferimenti);
        assertEquals("7", g.get(0).idToken);
        assertEquals(2, g.get(1).parti.size());
        assertTrue(g.get(1).SiDivide());
        assertFalse(g.get(2).Risolta());
        assertTrue(g.get(2).problema.contains("1 pezzi"), g.get(2).problema);
        assertFalse(Principale_ConversioneNFT.Pronta(g));
        assertTrue(Principale_ConversioneNFT.AssegnaAMano(g.get(2), "10"));
        assertFalse(Principale_ConversioneNFT.AssegnaAMano(g.get(0), "abc"), "un testo non numerico non cambia nulla");
        assertTrue(Principale_ConversioneNFT.Pronta(g));
    }

    /** Uno scambio ETH contro 3 NFT di due tipi: la riga si divide, ETH e valore in proporzione, somme invariate. */
    @Test
    void applica_divideLaRigaInProporzione_eRinomina() {
        String id = "20240102100000_BC.ARB.w.0x02_1_1_SC";
        String[] r = entrata(id, "2024-01-02 10:00", "0x02", "3");
        r[5] = "ACQUISTO NFT";
        r[8] = "ETH";
        r[9] = "Crypto";
        r[10] = "-0.3";
        r[15] = "100.00";
        r[11] = "Spada " + PER_CONTRATTO;
        String[] manuale = entrata("20240105100000_Manuale_1_1_DC", "2024-01-05 10:00", "", "1");
        List<Principale_ConversioneNFT.Gamba> g = Principale_ConversioneNFT.Gambe(mappa.values(), "ARB", A);
        Principale_ConversioneNFT.AbbinaExplorer(g, W, List.of(new String[]{"0x02", "8", "1"}, new String[]{"0x02", "9", "2"}));
        Principale_ConversioneNFT.AssegnaAMano(g.get(1), "4");

        List<String> toccati = Principale_ConversioneNFT.Applica(mappa, g, "ARB", A);
        assertEquals(3, toccati.size());
        String[] prima = mappa.get(id);
        String[] seconda = mappa.get(toccati.get(1));
        assertEquals("Spada #8 (ARB:" + A + ")", prima[11]);
        assertEquals("1", prima[13]);
        assertEquals("Spada #9 (ARB:" + A + ")", seconda[11]);
        assertEquals("2", seconda[13]);
        assertEquals(0, new BigDecimal(prima[10]).add(new BigDecimal(seconda[10])).compareTo(new BigDecimal("-0.3")), "ETH invariato");
        assertEquals(0, new BigDecimal(seconda[10]).compareTo(new BigDecimal("-0.2")));
        assertEquals("66.67", seconda[15]);
        assertEquals("33.33", prima[15], "il resto va sulla prima parte");
        assertNotEquals(id, seconda[0]);
        assertEquals(id.substring(0, id.indexOf("_1_1_")), seconda[0].substring(0, seconda[0].indexOf("_1_")), "stessa data e stessa origine");
        assertEquals(prima[42], seconda[42], "stesso lignaggio");
        assertFalse(prima[42].isBlank());
        assertEquals("9", IdentitaNFT.IdConservato(seconda, 11));
        assertEquals("#4 (ARB:" + A + ")", manuale[11]);

        //Dopo la conversione il contratto torna per id: la normalizzazione non rimette insieme le righe
        IdentitaNFT.NormalizzaArchivio(mappa.values(), Map.of());
        assertFalse(IdentitaNFT.PerContratto("ARB", A));
        assertEquals("Spada #9 (ARB:" + A + ")", seconda[11]);
    }

    @Test
    void applica_rigaCollegataDaDividere_nonCambiaNulla() {
        String id = "20240102100000_BC.ARB.w.0x02_1_1_DC";
        String[] r = entrata(id, "2024-01-02 10:00", "0x02", "2");
        r[20] = "20240102100000_altro_1_1_PC";
        List<Principale_ConversioneNFT.Gamba> g = Principale_ConversioneNFT.Gambe(mappa.values(), "ARB", A);
        Principale_ConversioneNFT.AbbinaExplorer(g, W, List.of(new String[]{"0x02", "8", "1"}, new String[]{"0x02", "9", "1"}));
        assertTrue(Principale_ConversioneNFT.Applica(mappa, g, "ARB", A).isEmpty());
        assertEquals(PER_CONTRATTO, r[11]);
        assertEquals(1, mappa.size());
        assertTrue(g.get(0).problema.contains("collegata"), g.get(0).problema);
    }

    /** Un numero conservato preso da un nome vecchio (riga che sommava più id) si corregge con l'explorer, che prevale. */
    @Test
    void explorer_prevaleSulNumeroConservato_eLoLasciaSeNonHaLaTransazione() {
        String[] sommata = entrata("20240101100000_BC.ARB.w.0x01_1_1_DC", "2024-01-01 10:00", "0x01", "3");
        IdentitaNFT.ScriviId(sommata, 11, "10", true);
        String[] sola = entrata("20240102100000_BC.ARB.w.0x02_1_1_DC", "2024-01-02 10:00", "0x02", "1");
        IdentitaNFT.ScriviId(sola, 11, "20", true);
        List<Principale_ConversioneNFT.Gamba> g = Principale_ConversioneNFT.Gambe(mappa.values(), "ARB", A);
        assertTrue(Principale_ConversioneNFT.Pronta(g));
        assertTrue(Principale_ConversioneNFT.ServeExplorer(g), "i numeri conservati si possono verificare");
        Principale_ConversioneNFT.AbbinaExplorer(g, W, List.of(
                new String[]{"0x01", "10", "1"}, new String[]{"0x01", "11", "1"}, new String[]{"0x01", "12", "1"}));
        assertNull(g.get(0).idToken);
        assertEquals(3, g.get(0).parti.size(), "la riga si divide nei tre id veri");
        assertEquals("20", g.get(1).idToken, "senza la transazione nell'explorer resta il numero conservato");
        assertTrue(g.get(1).problema.isEmpty());
        assertFalse(Principale_ConversioneNFT.ServeExplorer(g), "già verificate");
    }

    @Test
    void righeSenzaRete_escluseSeLIndirizzoEsuDueReti() {
        entrata("20240101100000_BC.ARB.w.0x01_1_1_DC", "2024-01-01 10:00", "0x01", "1");
        String[] op = entrata("20240101110000_BC.OP.w.0x02_1_1_DC", "2024-01-01 11:00", "0x02", "1");
        op[11] = "(OP:" + A + ")";
        op[34] = "OP";
        String[] manuale = entrata("20240105100000_Manuale_1_1_DC", "2024-01-05 10:00", "", "1");
        manuale[11] = "(" + A + ")";
        manuale[34] = "";
        List<Principale_ConversioneNFT.Gamba> g = Principale_ConversioneNFT.Gambe(mappa.values(), "ARB", A);
        assertEquals(1, g.size(), "la riga manuale potrebbe essere di OP: resta fuori");
    }

    @Test
    void anniDichiarati_soloQuelliToccati() {
        entrata("20230101100000_BC.ARB.w.0x01_1_1_DC", "2023-01-01 10:00", "0x01", "1");
        entrata("20250101100000_BC.ARB.w.0x02_1_1_DC", "2025-01-01 10:00", "0x02", "1");
        List<Principale_ConversioneNFT.Gamba> g = Principale_ConversioneNFT.Gambe(mappa.values(), "ARB", A);
        assertEquals(Set.of("2023"), Principale_ConversioneNFT.AnniDichiaratiToccati(g, Set.of("2023", "2024")));
    }

    @Test
    void contrattoDelMovimento_soloNFTperContratto() {
        String[] r = entrata("20240101100000_BC.ARB.w.0x01_1_1_DC", "2024-01-01 10:00", "0x01", "1");
        assertArrayEquals(new String[]{"ARB", A}, Principale_ConversioneNFT.ContrattoDelMovimento(r));
        r[11] = "#5 (ARB:" + A + ")";
        assertNull(Principale_ConversioneNFT.ContrattoDelMovimento(r));
        assertArrayEquals(new String[]{"ARB", A}, Principale_ConversioneNFT.ContrattoDelNome("Spada " + PER_CONTRATTO + " **"));
    }
}
