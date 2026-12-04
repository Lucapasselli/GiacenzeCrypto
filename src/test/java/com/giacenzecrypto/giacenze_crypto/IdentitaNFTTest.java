package com.giacenzecrypto.giacenze_crypto;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Nome degli NFT EVM ({@link IdentitaNFT}): rete + contratto + id, forma per contratto per i contratti con righe senza id,
 * etichetta della rinomina davanti, segno SCAM in fondo. Dati inventati.
 */
class IdentitaNFTTest {

    private static final String A = "0xaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";
    private static final String B = "0xbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb";
    private static final String C = "0xcccccccccccccccccccccccccccccccccccccccc";
    private static final String MINT_SOL = "So11111111111111111111111111111111111111112";

    private int progressivo = 0;

    @AfterEach
    void pulisce() {
        IdentitaNFT.ImpostaContrattiPerContrattoPerTest(Set.of());
    }

    /** Un'entrata NFT. {@code rete} vuota = riga senza rete (scritta a mano). */
    private String[] entrata(String nome, String address, String rete) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = "20240101120000_Wallet" + (++progressivo) + "_1_1_DC";
        v[11] = nome;
        v[12] = "NFT";
        v[13] = "1";
        v[28] = address;
        v[34] = rete;
        return v;
    }

    // ------------------------------------------------------------------
    // Costruzione e lettura
    // ------------------------------------------------------------------

    @Test
    void nome_forme() {
        assertEquals("#1234 (ARB:" + A + ")", IdentitaNFT.Nome("", "1234", "arb", A.toUpperCase().replace("0X", "0x"), false));
        assertEquals("(ARB:" + A + ")", IdentitaNFT.Nome(null, null, "ARB", A, false));
        assertEquals("Spada 5 #12 (BASE:" + A + ") **", IdentitaNFT.Nome("Spada 5", "12", "BASE", A, true));
        assertThrows(IllegalArgumentException.class, () -> IdentitaNFT.Nome("", "1", "", A, false));
        assertThrows(IllegalArgumentException.class, () -> IdentitaNFT.Nome("", "1", "ARB", MINT_SOL, false));
    }

    @Test
    void leggi_ritornaLeParti_ancheConEtichettaCheFinisceConUnNumero() {
        IdentitaNFT.Identita i = IdentitaNFT.Leggi("Spada 5 #12 (BASE:" + A + ") **");
        assertNotNull(i);
        assertEquals("Spada 5", i.etichetta());
        assertEquals("12", i.tokenId());
        assertEquals("BASE", i.rete());
        assertEquals(A, i.address());
        assertTrue(i.scam());
        IdentitaNFT.Identita c = IdentitaNFT.Leggi("(ARB:" + A + ")");
        assertNull(c.tokenId());
        assertEquals("", c.etichetta());
        assertNull(IdentitaNFT.Leggi("123 (" + A + ")"), "forma storica, non attuale");
        assertNull(IdentitaNFT.Leggi("OWP (" + MINT_SOL + ")"));
    }

    @Test
    void tokenId_decimaleEsadecimale() {
        assertEquals("255", IdentitaNFT.TokenIdNormalizzato("0xff"));
        assertEquals("7", IdentitaNFT.TokenIdNormalizzato("007"));
        assertNull(IdentitaNFT.TokenIdNormalizzato(""));
        assertNull(IdentitaNFT.TokenIdNormalizzato("abc"));
    }

    @Test
    void etichetta_ancheDaRinomineVecchieColNomeIntero() {
        assertEquals("", IdentitaNFT.Etichetta("1089 (" + A + ") **"));
        assertEquals("", IdentitaNFT.Etichetta("#5 (ARB:" + A + ")"));
        assertEquals("Spada", IdentitaNFT.Etichetta("Spada #5 (ARB:" + A + ") **"));
        assertEquals("Le mie spade", IdentitaNFT.Etichetta("Le mie spade"));
        assertEquals("Spada (rara)", IdentitaNFT.Etichetta("Spada (rara)"), "una parentesi dell'utente resta");
        assertEquals("Spada (rara)", IdentitaNFT.Etichetta("Spada (rara) #5 (ARB:" + A + ") **"));
    }

    @Test
    void nomeRinominato_NFTconservaIdEIndirizzo_altroTokenSostituito() {
        assertEquals("Spada #5 (ARB:" + A + ")", IdentitaNFT.NomeRinominato("#5 (ARB:" + A + ")", "Spada"));
        assertEquals("#7 (ARB:" + A + ") **", IdentitaNFT.NomeRinominato("#7 (ARB:" + A + ")", "#5 (ARB:" + A + ") **"),
                "la marcatura SCAM scritta dalla riga del #5 non cambia l'id del #7");
        assertEquals("PEPE **", IdentitaNFT.NomeRinominato("PEPE", "PEPE **"));
    }

    @Test
    void nomeDaImport_perIdOPerContratto() {
        assertEquals("#3 (ARB:" + A + ")", IdentitaNFT.NomeDaImport("ARB", A, "3"));
        assertNull(IdentitaNFT.NomeDaImport("SOL", MINT_SOL, "3"), "fuori da EVM resta la forma storica");
        IdentitaNFT.ImpostaContrattiPerContrattoPerTest(Set.of("ARB|" + A));
        assertEquals("(ARB:" + A + ")", IdentitaNFT.NomeDaImport("ARB", A, "3"));
    }

    @Test
    void chiaveToken_soloGliNFTconIdSiSeparano() {
        assertEquals(A + "#3", TransazioneDefi.ChiaveToken(A, "NFT", "3"));
        assertEquals(A, TransazioneDefi.ChiaveToken(A, "NFT", null));
        assertEquals(A, TransazioneDefi.ChiaveToken(A, "Crypto", "3"));
    }

    // ------------------------------------------------------------------
    // Normalizzazione dell'archivio
    // ------------------------------------------------------------------

    @Test
    void archivio_formeStoricheConId_diventanoPerId() {
        String[] etherscan = entrata("123 (" + A + ")", A, "ARB");
        String[] moralis = entrata("SPADA-9 (" + A + ")", A, "ARB");
        IdentitaNFT.Esito e = IdentitaNFT.NormalizzaArchivio(List.of(etherscan, moralis), Map.of());
        assertEquals("#123 (ARB:" + A + ")", etherscan[11]);
        assertEquals("#9 (ARB:" + A + ")", moralis[11]);
        assertEquals(2, e.rinominati());
        assertFalse(IdentitaNFT.PerContratto("ARB", A));
    }

    /** Il caso segnalato: righe importate senza id e righe scritte a mano senza rete, stesso contratto. Una pila sola. */
    @Test
    void archivio_contrattoConRigheSenzaId_vaPerContratto_ancheLeRigheSenzaRete() {
        String[] automatica = entrata("(" + A + ")", A, "ARB");
        String[] manuale = entrata("(" + A + ")", A, "");
        String[] dopo28Luglio = entrata("5 (" + A + ")", A, "ARB");
        IdentitaNFT.Esito e = IdentitaNFT.NormalizzaArchivio(List.of(automatica, manuale, dopo28Luglio), Map.of());
        String perContratto = "(ARB:" + A + ")";
        assertEquals(perContratto, automatica[11]);
        assertEquals(perContratto, manuale[11], "la rete si ricava dalle altre righe dello stesso indirizzo");
        assertEquals(perContratto, dopo28Luglio[11], "le righe con l'id tornano nella pila del contratto");
        assertEquals(0, e.nonRisolti());
        assertTrue(IdentitaNFT.PerContratto("ARB", A));
    }

    @Test
    void archivio_ERC1155ConSimbolo_vaPerContratto() {
        String[] r = entrata("GEMMA (" + A + ")", A, "ARB");
        IdentitaNFT.NormalizzaArchivio(List.<String[]>of(r), Map.of());
        assertEquals("(ARB:" + A + ")", r[11]);
    }

    @Test
    void archivio_nomeSostituitoDaRinominaVecchia_vaPerContrattoEConservaLoScam() {
        String[] r1 = entrata("1089 (" + A + ") **", A, "BASE");
        String[] r2 = entrata("1089 (" + A + ") **", A, "BASE");
        Map<String, String> rinomine = new HashMap<>();
        rinomine.put(A + "_BASE", "1089 (" + A + ") **");
        IdentitaNFT.NormalizzaArchivio(List.of(r1, r2), rinomine);
        assertEquals("(BASE:" + A + ") **", r1[11]);
        assertEquals("(BASE:" + A + ") **", r2[11]);
        assertNull(IdentitaNFT.IdConservato(r1, 11), "l'id di un nome sostituito da una rinomina non è quello della riga");
    }

    // ------------------------------------------------------------------
    // Id conservato nel campo dei dati informativi
    // ------------------------------------------------------------------

    @Test
    void archivio_formaPerContratto_conservaGliIdCheINomiPortavano() {
        String[] vecchia = entrata("(" + A + ")", A, "ARB");
        String[] conId = entrata("5 (" + A + ")", A, "ARB");
        IdentitaNFT.NormalizzaArchivio(List.of(vecchia, conId), Map.of());
        assertEquals("(ARB:" + A + ")", conId[11]);
        assertEquals("5", IdentitaNFT.IdConservato(conId, 11));
        assertNull(IdentitaNFT.IdConservato(vecchia, 11));
        assertEquals("nftEntrata=5", conId[Derivati.CAMPO_DATI]);
    }

    @Test
    void id_nonSovrascriveQuelloDellImportazione_eNonToccaGliAltriDati() {
        String[] r = entrata("(ARB:" + A + ")", A, "ARB");
        r[Derivati.CAMPO_DATI] = "altro=1";
        IdentitaNFT.ScriviId(r, 11, "9", true);
        IdentitaNFT.ScriviId(r, 11, "5", false);
        assertEquals("9", IdentitaNFT.IdConservato(r, 11));
        assertEquals("1", Derivati.Dati(r).get("altro"));
        assertEquals("", Derivati.Tipo(r), "la riga non diventa un derivato");
    }

    @Test
    void idDaImport_scambioFraDueNFT_dueChiavi() {
        String[] r = entrata("#8 (ARB:" + A + ")", A, "ARB");
        r[8] = "#7 (ARB:" + A + ")";
        r[9] = "NFT";
        IdentitaNFT.ScriviIdDaImport(r, "#7 (ARB:" + A + ")", "7");
        IdentitaNFT.ScriviIdDaImport(r, "#8 (ARB:" + A + ")", "8");
        assertEquals("7", IdentitaNFT.IdConservato(r, 8));
        assertEquals("8", IdentitaNFT.IdConservato(r, 11));
    }

    @Test
    void archivio_rigaSenzaReteDiUnContrattoPerId_restaComeE() {
        String[] auto = entrata("7 (" + A + ")", A, "ARB");
        String[] manuale = entrata("(" + A + ")", A, "");
        IdentitaNFT.Esito e = IdentitaNFT.NormalizzaArchivio(List.of(auto, manuale), Map.of());
        assertEquals("#7 (ARB:" + A + ")", auto[11]);
        assertEquals("(" + A + ")", manuale[11]);
        assertEquals(1, e.nonRisolti());
    }

    @Test
    void archivio_indirizzoSuDueReti_rigaSenzaRete_restaComeE() {
        String[] arb = entrata("1 (" + B + ")", B, "ARB");
        String[] op = entrata("1 (" + B + ")", B, "OP");
        String[] manuale = entrata("1 (" + B + ")", B, "");
        IdentitaNFT.Esito e = IdentitaNFT.NormalizzaArchivio(List.of(arb, op, manuale), Map.of());
        assertEquals("#1 (ARB:" + B + ")", arb[11]);
        assertEquals("#1 (OP:" + B + ")", op[11], "stesso contratto e stesso id su due reti: due NFT diversi");
        assertEquals("1 (" + B + ")", manuale[11]);
        assertEquals(1, e.nonRisolti());
    }

    @Test
    void archivio_etichettaConservata_eSecondaPassataSenzaCambi() {
        String[] r = entrata("Spada #5 (ARB:" + C + ")", C, "ARB");
        List<String[]> righe = new ArrayList<>();
        righe.add(r);
        assertEquals(0, IdentitaNFT.NormalizzaArchivio(righe, Map.of()).rinominati());
        assertEquals("Spada #5 (ARB:" + C + ")", r[11]);
        String[] vecchia = entrata("123 (" + C + ")", C, "ARB");
        righe.add(vecchia);
        IdentitaNFT.NormalizzaArchivio(righe, Map.of());
        assertEquals(0, IdentitaNFT.NormalizzaArchivio(righe, Map.of()).rinominati(), "ripetibile");
    }

    @Test
    void archivio_rigaSenzaReteColNomeNuovo_prendeLaReteDalNome() {
        String[] manuale = entrata("#1 (ARB:" + C + ")", C, "");
        IdentitaNFT.Esito e = IdentitaNFT.NormalizzaArchivio(List.<String[]>of(manuale), Map.of());
        assertEquals(0, e.nonRisolti(), "il nome dice già rete e indirizzo");
        assertEquals("#1 (ARB:" + C + ")", manuale[11]);
        assertEquals(Set.of("ARB"), IdentitaNFT.RetiDellIndirizzo(List.<String[]>of(manuale), C));
    }

    @Test
    void archivio_nonEVMeTokenNormali_nonSiToccano() {
        String[] sol = entrata("OWP (" + MINT_SOL + ")", MINT_SOL, "SOL");
        String[] token = entrata("USDC", A, "ARB");
        token[12] = "Crypto";
        IdentitaNFT.NormalizzaArchivio(List.of(sol, token), Map.of());
        assertEquals("OWP (" + MINT_SOL + ")", sol[11]);
        assertEquals("USDC", token[11]);
    }
}
