package com.giacenzecrypto.giacenze_crypto;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Più NFT dello stesso contratto nella stessa transazione ({@link TransazioneDefi#InserisciMonete} con tokenId): restano token
 * distinti, con il nome di {@link IdentitaNFT}. Prima si sommavano per indirizzo. Dati inventati, nessuna rete.
 */
class TransazioneDefiNFTTest {

    private static final String A = "0xaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";
    private static final String CONTROPARTE = "0x9999999999999999999999999999999999999999";

    @TempDir
    static Path tempDir;

    @BeforeAll
    static void apreDatabaseTemporaneo() {
        VarStatiche.setWorkingDirectory(tempDir.toString() + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
    }

    @AfterAll
    static void chiudeDatabase() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    private static TransazioneDefi transazione() {
        TransazioneDefi t = new TransazioneDefi();
        t.DataOra = "2024-03-01 10:00:00";
        t.Rete = "ARB";
        return t;
    }

    @Test
    void dueIdDelloStessoContrattoRicevuti_dueToken() {
        TransazioneDefi t = transazione();
        t.InserisciMonete("5", "Gioco", A, CONTROPARTE, "1", "NFT", "5");
        t.InserisciMonete("6", "Gioco", A, CONTROPARTE, "2", "NFT", "6");
        t.InserisciMonete("6", "Gioco", A, CONTROPARTE, "1", "NFT", "6");
        assertEquals("Deposito", t.IdentificaTipoTransazione());
        assertEquals(2, t.RitornaNumeroTokenentrata());
        Set<String> nomi = new HashSet<>();
        for (TransazioneDefi.ValoriToken v : t.RitornaMappaTokenEntrata().values()) {
            nomi.add(v.RitornaIDToken() + "=" + v.Qta);
        }
        assertEquals(Set.of("#5 (ARB:" + A + ")=1", "#6 (ARB:" + A + ")=3"), nomi, "lo stesso id si somma, id diversi no");
    }

    @Test
    void unIdCedutoInCambioDiUnAltro_scambioSenzaQuantitaZero() {
        TransazioneDefi t = transazione();
        t.InserisciMonete("7", "Gioco", A, CONTROPARTE, "-1", "NFT", "7");
        t.InserisciMonete("8", "Gioco", A, CONTROPARTE, "1", "NFT", "8");
        assertEquals("Scambio", t.IdentificaTipoTransazione());
        assertEquals(1, t.RitornaNumeroTokenUscita());
        assertEquals(1, t.RitornaNumeroTokenentrata());
        assertEquals("#7 (ARB:" + A + ")", t.RitornaMappaTokenUscita().values().iterator().next().RitornaIDToken());
        assertEquals("#8 (ARB:" + A + ")", t.RitornaMappaTokenEntrata().values().iterator().next().RitornaIDToken());
    }

    /** Contratto per contratto: le righe hanno lo stesso nome, ma ognuna conserva il suo id nel campo dei dati informativi. */
    @Test
    void righeGenerate_contrattoPerContratto_idConservato() {
        IdentitaNFT.ImpostaContrattiPerContrattoPerTest(Set.of("ARB|" + A));
        try {
            TransazioneDefi t = transazione();
            t.Wallet = "0x1111111111111111111111111111111111111111";
            t.HashTransazione = "0xabc";
            t.TipoTransazione = "mint";
            t.InserisciMonete("5", "Gioco", A, CONTROPARTE, "1", "NFT", "5");
            t.InserisciMonete("6", "Gioco", A, CONTROPARTE, "2", "NFT", "6");
            Set<String> trovati = new HashSet<>();
            for (String[] r : t.RitornaRigheTabella()) {
                if (!"NFT".equals(r[12])) continue;
                assertEquals("(ARB:" + A + ")", r[11]);
                trovati.add(IdentitaNFT.IdConservato(r, 11) + "=" + r[13]);
            }
            assertEquals(Set.of("5=1", "6=2"), trovati);
        } finally {
            IdentitaNFT.ImpostaContrattiPerContrattoPerTest(Set.of());
        }
    }

    /** ether.fi scrive gli NFT da sé: stesso nome di IdentitaNFT e stesso id conservato dell'importazione generica. */
    @Test
    void etherFi_depositoNFT_nomeConIdEIdConservato() {
        Trans_EtherFi.Token t = new Trans_EtherFi.Token(A, "GIOCO", 0);
        Trans_EtherFi.Movimento m = new Trans_EtherFi.Movimento(null, "Deposito NFT", null, null, t, java.math.BigInteger.ONE,
                CONTROPARTE, true, true, "42");
        Trans_EtherFi.Transazione tr = new Trans_EtherFi.Transazione("0xabc", 1L, 1709280000L, List.of(m));
        List<String[]> righe = Trans_EtherFi.Righe("0x1111111111111111111111111111111111111111", tr, "0");
        assertEquals(1, righe.size());
        assertEquals("#42 (OP:" + A + ") **", righe.get(0)[11]);
        assertEquals("42", IdentitaNFT.IdConservato(righe.get(0), 11));
    }

    @Test
    void tokenNormaliStessoIndirizzo_siSommanoAncora() {
        TransazioneDefi t = transazione();
        t.InserisciMonete("TKN", "Token", A, CONTROPARTE, "1", "Crypto", null);
        t.InserisciMonete("TKN", "Token", A, CONTROPARTE, "2", "Crypto", null);
        assertEquals("Deposito", t.IdentificaTipoTransazione());
        assertEquals(1, t.RitornaNumeroTokenentrata());
        assertEquals("3", t.RitornaMappaTokenEntrata().values().iterator().next().Qta);
    }

    @Test
    void exportModificheManuali_migrazioneDelNomeNFTnonEUnaModifica() {
        String[] iniziale = new String[Importazioni.ColonneTabella];
        java.util.Arrays.fill(iniziale, "");
        iniziale[11] = "5 (" + A + ")";
        String[] finale = iniziale.clone();
        finale[11] = "#5 (ARB:" + A + ")";
        assertFalse(Principale_Opzioni_ModificheManuali.CampiCambiati(iniziale, finale).contains(11));
        finale[11] = "#5 (ARB:0xbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb)";
        assertTrue(Principale_Opzioni_ModificheManuali.CampiCambiati(iniziale, finale).contains(11), "indirizzo diverso: modifica");
    }
}
