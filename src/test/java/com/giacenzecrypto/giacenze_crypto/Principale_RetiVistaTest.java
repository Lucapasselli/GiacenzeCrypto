package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.giacenzecrypto.giacenze_crypto.Principale_RetiVista.Rete;
import com.giacenzecrypto.giacenze_crypto.Principale_RetiVista.Scelta;
import com.giacenzecrypto.giacenze_crypto.Principale_RetiVista.StatoChiave;
import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Fatto;
import com.giacenzecrypto.giacenze_crypto.VerificaChiaviReti.Esito;
import com.giacenzecrypto.giacenze_crypto.VerificaChiaviReti.Servizio;
import com.giacenzecrypto.giacenze_crypto.VerificaChiaviReti.Stato;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Chi legge ogni rete e che cosa cambia con una chiave ({@link Principale_RetiVista}), e la scelta dell'utente (B70, B71, B72). Dati inventati. */
class Principale_RetiVistaTest {

    static final String W = "0x1111111111111111111111111111111111111111 (";
    @TempDir
    static Path tempDir;

    @BeforeAll
    static void apre() {
        VarStatiche.setWorkingDirectory(tempDir + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
        VarCondivise.CompilaMappaChain();
        VarCondivise.CompilaMappaRetiSupportate();
    }

    @AfterAll
    static void chiude() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @BeforeEach
    void vuota() {
        for (Servizio s : Servizio.values()) DatabaseH2.Opzioni_Scrivi(s.opzione, "");
        DatabaseH2.ProviderDefi_CancellaTutti();
        DatabaseH2.Opzioni_Scrivi(Importazioni.OPZIONE_PROVIDER_SCELTI, "");
    }

    static String[] mov(String wallet) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[3] = wallet;
        return v;
    }

    private static List<Rete> leggi() {
        return Principale_RetiVista.Leggi(List.of(mov(W + "ETH)"), mov(W + "ETH)"), mov(W + "SOL)"), mov(W + "CRO)"), mov("Exchange (Demo)"), mov("Kraken")), List.of("0x2222;ARB", W.substring(0, 42) + ";ETH"));
    }

    private static Rete rete(String id) {
        return leggi().stream().filter(r -> r.id().equals(id)).findFirst().orElseThrow();
    }

    private static List<String> titoli(Servizio s) {
        return Principale_RetiVista.CheCosaCambia(s, leggi()).stream().map(Fatto::titolo).toList();
    }

    @Test
    void leRetiDellUtenteVengonoDaiMovimentiEDaiPortafogli() {
        List<Rete> l = leggi();
        assertEquals(Principale.Mappa_ChainExplorer.size(), l.size());
        assertEquals(List.of("ETH", "CRO", "SOL", "ARB"), l.stream().filter(Rete::Tua).map(Rete::id).toList(), "prima quelle con più movimenti");
        assertEquals(1, rete("ETH").wallet().size(), "lo stesso indirizzo nei movimenti e nei portafogli è uno");
        assertEquals(2, rete("ETH").movimenti());
        assertFalse(rete("POL").Tua());
    }

    @Test
    void unaChiaveAggiuntaCambiaDaSolaIlServizio() {
        assertEquals(Principale_RetiVista.NODI, rete("ETH").provider());
        assertTrue(titoli(Servizio.ETHERSCAN).contains("12 reti passano a Etherscan"), titoli(Servizio.ETHERSCAN).toString());
        assertTrue(titoli(Servizio.ETHERSCAN).contains("2 reti si possono leggere"));
        DatabaseH2.Opzioni_Scrivi(Servizio.ETHERSCAN.opzione, "inventata");
        assertEquals("ETHERSCAN", rete("ETH").provider(), "B70");
        assertFalse(rete("ETH").scelta());
        assertEquals(List.of("12 reti tornano ai nodi pubblici", "2 reti non si leggono più", "2 sono tue"), titoli(Servizio.ETHERSCAN));
        assertEquals(StatoChiave.NON_PROVATA, rete("ETH").stato());
        VerificaChiaviReti.Ricorda(Servizio.ETHERSCAN, "inventata", new Esito(Stato.VALIDA, ""));
        assertEquals(StatoChiave.VALIDA, rete("ETH").stato());
        assertFalse(rete("ETH").Ferma());
    }

    @Test
    void unaReteSiFermaSoloSeEDellUtente() {
        assertTrue(rete("SOL").Ferma());
        assertEquals(StatoChiave.MANCA, rete("SOL").stato());
        assertTrue(rete("BSC").stato().Ferma());
        assertFalse(rete("BSC").Ferma(), "nessun wallet: non c'è niente da sistemare");
        DatabaseH2.Opzioni_Scrivi(Servizio.CRONOS.opzione, "inventata");
        VerificaChiaviReti.Ricorda(Servizio.CRONOS, "inventata", new Esito(Stato.RIFIUTATA, "no"));
        assertEquals(StatoChiave.RIFIUTATA, rete("CRO").stato());
        assertTrue(Principale_RetiVista.Perche(rete("CRO")).contains("ha rifiutato la chiave"));
    }

    @Test
    void ilVecchioSalvaNonEUnaScelta() {
        DatabaseH2.Opzioni_Scrivi(Servizio.ETHERSCAN.opzione, "inventata");
        DatabaseH2.ProviderDefi_Scrivi("ETH", "ETHERSCAN", "https://eth.blockscout.com/api");
        assertFalse(rete("ETH").scelta());
        assertEquals("", rete("ETH").indirizzo());
        //una scelta vera di prima, diversa da quella automatica, resta
        DatabaseH2.ProviderDefi_Scrivi("ARB", Principale_RetiVista.NODI, "");
        assertTrue(rete("ARB").scelta());
    }

    @Test
    void unaSceltaFattaDallaPaginaValeAncheSeEUgualeAQuellaAutomatica() {
        Importazioni.DeFi_ScegliProvider("ETH", Principale_RetiVista.NODI, "");
        DatabaseH2.Opzioni_Scrivi(Servizio.ETHERSCAN.opzione, "inventata");
        assertEquals(Principale_RetiVista.NODI, rete("ETH").provider());
        assertTrue(rete("ETH").scelta());
        //Etherscan su HyperEVM, per chi ha un piano a pagamento: prima si scartava senza dirlo
        Importazioni.DeFi_ScegliProvider("HYPEREVM", "ETHERSCAN", "");
        assertEquals("ETHERSCAN", Importazioni.DeFi_ProviderEffettivo("HYPEREVM"), "B72");
        Importazioni.DeFi_ScegliProvider("HYPEREVM", null, "");
        assertEquals(Principale_RetiVista.NODI, Importazioni.DeFi_ProviderEffettivo("HYPEREVM"));
        assertTrue(rete("ETH").scelta(), "le altre scelte restano");
        assertFalse(titoli(Servizio.ETHERSCAN).isEmpty());
        assertTrue(Principale_RetiVista.CheCosaCambia(Servizio.ETHERSCAN, leggi()).get(0).titolo().startsWith("11 reti"), "Ethereum non cambia: l'ha scelto l'utente");
    }

    @Test
    void lIndirizzoPredefinitoNonVinceSullaChiave() {
        Importazioni.DeFi_ScegliProvider("ETH", "BLOCKSCOUT", "https://eth.blockscout.com/api");
        assertEquals("https://eth.blockscout.com/api", Importazioni.DeFi_ProviderBlockscoutUrl("ETH"));
        DatabaseH2.Opzioni_Scrivi(Servizio.BLOCKSCOUT.opzione, "inventata");
        assertEquals("https://api.blockscout.com/v2/api?chain_id=1", Importazioni.DeFi_ProviderBlockscoutUrl("ETH"), "B71");
        //anche una riga scritta dal vecchio Salva
        DatabaseH2.ProviderDefi_Scrivi("OP", "BLOCKSCOUT", "https://optimism.blockscout.com/api");
        assertEquals("https://api.blockscout.com/v2/api?chain_id=10", Importazioni.DeFi_ProviderBlockscoutUrl("OP"));
        DatabaseH2.ProviderDefi_Scrivi("OP", "BLOCKSCOUT", "https://api.blockscout.com/v2/api?chain_id=10");
        DatabaseH2.Opzioni_Scrivi(Servizio.BLOCKSCOUT.opzione, "");
        assertEquals("https://optimism.blockscout.com/api", Importazioni.DeFi_ProviderBlockscoutUrl("OP"), "tolta la chiave si torna all'istanza pubblica");
        Importazioni.DeFi_ScegliProvider("ETH", "BLOCKSCOUT", " https://mio.example/api ");
        assertEquals("https://mio.example/api", Importazioni.DeFi_ProviderBlockscoutUrl("ETH"));
        assertEquals("https://mio.example/api", rete("ETH").indirizzo());
        Importazioni.DeFi_ScegliProvider("ETH", null, "");
        assertNull(Importazioni.DeFi_ProviderScelto("ETH"));
        assertTrue(DatabaseH2.ProviderDefi_LeggiTutti().get("ETH") == null);
    }

    @Test
    void leScelteCheNonLeggerebberoNienteNonSiPropongono() {
        List<String> bera = Principale_RetiVista.Scelte(rete("BERA")).stream().map(Scelta::nome).toList();
        assertFalse(bera.contains("Sempre Blockscout"), "B72: non c'è un'istanza pubblica");
        assertTrue(bera.contains("Un tuo Blockscout"));
        assertEquals(1, Principale_RetiVista.Scelte(rete("SOL")).size(), "un servizio solo");
        assertTrue(Principale_RetiVista.Scelte(rete("CRO")).stream().noneMatch(Scelta::indirizzo));
        Scelta moralis = Principale_RetiVista.Scelte(rete("BSC")).stream().filter(s -> "MORALIS".equals(s.provider())).findFirst().orElseThrow();
        assertTrue(moralis.spiega().contains("abbonamento"));
        //scelto lo stesso, si vede subito che manca la chiave
        Importazioni.DeFi_ScegliProvider("BSC", "MORALIS", "");
        assertEquals(StatoChiave.MANCA, rete("BSC").stato());
        //una riga di prima senza indirizzo
        DatabaseH2.ProviderDefi_Scrivi("BERA", "BLOCKSCOUT", "");
        assertEquals(StatoChiave.SENZA_INDIRIZZO, rete("BERA").stato());
    }

    @Test
    void ogniReteHaUnaSceltaAccesaEUnNomeLeggibile() {
        for (Rete r : leggi()) {
            assertEquals(1, Principale_RetiVista.Scelte(r).stream().filter(Scelta::accesa).count(), r.id());
            assertFalse(r.Servizio().equals(r.Servizio().toUpperCase()) && r.Servizio().length() > 4, r.id() + ": " + r.Servizio());
            assertNotNull(Principale_RetiVista.Perche(r));
        }
        for (Servizio s : Servizio.values()) assertFalse(Principale_RetiVista.CheCosaCambia(s, leggi()).isEmpty(), s.name());
    }

    @Test
    void lIndirizzoDiUnBlockscout() {
        assertEquals("", Principale_RetiVista.IndirizzoNonVa("https://mio.example/api"));
        for (String no : List.of("", "mio.example/api", "ftp://mio.example/api", "https:// mio", "https://")) assertFalse(Principale_RetiVista.IndirizzoNonVa(no).isEmpty(), no);
    }

    @Test
    void ilRiassuntoDelleChiavi() {
        assertEquals("nessuna, per ora", Principale_RetiVista.Riassunto(Principale_RetiVista.Chiavi()));
        DatabaseH2.Opzioni_Scrivi(Servizio.HELIUS.opzione, "inventata");
        assertEquals("1 mai provata", Principale_RetiVista.Riassunto(Principale_RetiVista.Chiavi()));
        VerificaChiaviReti.Ricorda(Servizio.HELIUS, "inventata", new Esito(Stato.VALIDA, ""));
        assertEquals("tutte valide", Principale_RetiVista.Riassunto(Principale_RetiVista.Chiavi()));
        assertEquals("1 rete non si legge più, È una delle tue", titoli(Servizio.HELIUS).stream().collect(Collectors.joining(", ")));
    }
}
