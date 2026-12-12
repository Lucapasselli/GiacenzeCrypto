package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

/**
 * Fissa il provider predefinito di ogni chain e l'endpoint Blockscout associato.
 * <p>Sono le due funzioni pure della catena provider: {@code DeFi_ProviderEffettivo} legge invece la
 * tabella PROVIDERDEFI e quindi qui non è verificabile senza database. Il caso che interessa di più è
 * GNOSIS, spostato su Blockscout perché dal 01/09/2026 esce dal piano gratuito di Etherscan V2.
 * <p>Fino al 15/09/2026 BSC era l'eccezione: il suo default dipendeva dalla ApiKey Moralis salvata, e
 * viveva in un file a parte con un database H2 temporaneo ({@code DeFi_ProviderDefaultBscTest}).
 * Verificato quel giorno che l'account Moralis dell'utente risponde 401 "Free usage is paused" anche
 * con una chiave già compilata e ben formata: il default di BSC è quindi tornato incondizionato
 * (NodeReal, come BASE/AVAX su Blockscout) e il file a parte non serve più.
 */
public class ProviderDefiDefaultTest {

    @Test
    public void gnosisUsaBlockscoutConIlSuoEndpointPubblico() {
        assertEquals("BLOCKSCOUT", Importazioni.DeFi_ProviderDefault("GNOSIS"));
        assertEquals("BLOCKSCOUT", Importazioni.DeFi_ProviderDefault("gnosis"));
    }

    @Test
    public void leChainNonGratuiteSuEtherscanNonRestanoSuEtherscan() {
        //BSC, BASE, AVAX e OP sono tutte fuori dal piano gratuito di Etherscan V2. Tre delle quattro
        //hanno un explorer Etherscan-compatibile pubblico e usabile senza chiave.
        assertEquals("BLOCKSCOUT", Importazioni.DeFi_ProviderDefault("OP"));
        assertEquals("https://optimism.blockscout.com/api", Importazioni.DeFi_ProviderBlockscoutUrl("OP"));
        //BASE è uscita da Moralis il 14/09/2026 e da Blockscout il 10/10/2026 (la PRO API risponde 402 anche con
        //la chiave gratuita, l'istanza è dietro la verifica Cloudflare): si legge dai nodi pubblici. L'URL
        //Blockscout resta per chi la sceglie a mano con un piano a pagamento.
        assertEquals(NodoPubblicoDefi.PROVIDER, Importazioni.DeFi_ProviderDefault("BASE"));
        assertTrue(NodoPubblicoDefi.ReteSupportata("BASE"));
        assertEquals("https://base.blockscout.com/api", Importazioni.DeFi_ProviderBlockscoutUrl("BASE"));
        //AVAX non ha un'istanza Blockscout (la chain 43114 non è nel registro chains.blockscout.com):
        //l'endpoint Etherscan-compatibile è Routescan. Il nome del provider resta "BLOCKSCOUT" perché
        //nel programma vuol dire "explorer Etherscan-compatibile diverso da Etherscan".
        assertEquals("BLOCKSCOUT", Importazioni.DeFi_ProviderDefault("AVAX"));
        assertEquals("https://api.routescan.io/v2/network/mainnet/evm/43114/etherscan/api",
                Importazioni.DeFi_ProviderBlockscoutUrl("AVAX"));
        //BSC non ha un explorer Etherscan-compatibile gratuito: NodeReal è il default incondizionato
        //dal 15/09/2026 (prima dipendeva dalla ApiKey Moralis salvata, vedi la nota di classe)
        assertEquals(NodeRealDefi.PROVIDER, Importazioni.DeFi_ProviderDefault("BSC"));
        assertEquals(NodeRealDefi.PROVIDER, Importazioni.DeFi_ProviderDefault("bsc"));
    }

    @Test
    public void ethereumSenzaApiKeyEtherscanVaSuiNodiPubbliciConLaChiaveRestaSuEtherscan() {
        //Il default resta ETHERSCAN (funzione pura): cambia solo la scelta per chi non ha nessuna preferenza e nessuna chiave
        assertEquals(NodoPubblicoDefi.PROVIDER, Importazioni.DeFi_ProviderSenzaPreferenza("ETH", true));
        assertEquals("ETHERSCAN", Importazioni.DeFi_ProviderSenzaPreferenza("ETH", false));
        //una chain senza nodi pubblici non cambia mai, con o senza chiave
        assertEquals("ETHERSCAN", Importazioni.DeFi_ProviderSenzaPreferenza("WORLD", true));
        //Arbitrum ha i nodi dall'11/12/2026 (da Nitro): come Ethereum, nodi solo senza chiave
        assertEquals(NodoPubblicoDefi.PROVIDER, Importazioni.DeFi_ProviderSenzaPreferenza("ARB", true));
        assertEquals("ETHERSCAN", Importazioni.DeFi_ProviderSenzaPreferenza("ARB", false));
        //e quelle che non hanno Etherscan come default restano quelle del default
        assertEquals(NodoPubblicoDefi.PROVIDER, Importazioni.DeFi_ProviderSenzaPreferenza("BASE", false));
        assertEquals("BLOCKSCOUT", Importazioni.DeFi_ProviderSenzaPreferenza("OP", true));
        //OP ha i nodi dall'11/12/2026 (da Bedrock): senza ApiKey Blockscout, che ne legge un wallet ogni 20 minuti, i nodi
        assertEquals(NodoPubblicoDefi.PROVIDER, Importazioni.DeFi_ProviderSenzaPreferenza("OP", true, true));
        assertEquals("BLOCKSCOUT", Importazioni.DeFi_ProviderSenzaPreferenza("OP", false, false));
    }

    /** Il valore mandato dal wallet a se stesso non e' un movimento: si sommerebbe all'uscita interna della stessa transazione. */
    @Test
    public void ilValoreMandatoASeStessoNonEUnMovimento() {
        String w = "0x00000000000000000000000000000000000000aa";
        assertTrue(Importazioni.DeFi_ValoreASeStesso(w, w.toUpperCase().replace("0X", "0x"), w));
        assertFalse(Importazioni.DeFi_ValoreASeStesso(w, "0x00000000000000000000000000000000000000bb", w));
        assertFalse(Importazioni.DeFi_ValoreASeStesso("0x00000000000000000000000000000000000000bb", w, w));
        assertFalse(Importazioni.DeFi_ValoreASeStesso(w, null, w), "creazione di contratto: to vuoto");
    }

    /**
     * OP dai nodi parte da Bedrock: un wallet gia' importato fino a prima si legge una volta dal Blockscout senza chiave, lento
     * ma con tutta la storia (decisione dell'utente dell'11/12/2026). Arbitrum no: Etherscan senza chiave non risponde.
     */
    @Test
    public void unWalletOpFermoPrimaDiBedrockSiLeggeUnaVoltaDallExplorer() {
        java.util.function.Predicate<String> senzaChiavi = k -> true;
        String nodi = NodoPubblicoDefi.PROVIDER;
        assertEquals("BLOCKSCOUT", Importazioni.DeFi_ExplorerPrimaDeiNodi("OP", nodi, "100000000", senzaChiavi));
        assertEquals("BLOCKSCOUT", Importazioni.DeFi_ExplorerPrimaDeiNodi("op", nodi, "105235062", senzaChiavi));
        assertNull(Importazioni.DeFi_ExplorerPrimaDeiNodi("OP", nodi, "105235063", senzaChiavi), "gia' a Bedrock: i nodi");
        assertNull(Importazioni.DeFi_ExplorerPrimaDeiNodi("OP", nodi, "0", senzaChiavi), "mai importato: i nodi, col saldo iniziale");
        assertNull(Importazioni.DeFi_ExplorerPrimaDeiNodi("OP", "BLOCKSCOUT", "100000000", senzaChiavi));
        //Con la ApiKey Blockscout la scelta automatica e' Blockscout: chi ha scelto i nodi li tiene
        assertNull(Importazioni.DeFi_ExplorerPrimaDeiNodi("OP", nodi, "100000000", k -> !k.equals("ApiKey_Blockscout")));
        assertNull(Importazioni.DeFi_ExplorerPrimaDeiNodi("ARB", nodi, "1000000", senzaChiavi), "Etherscan senza chiave non risponde");
        assertNull(Importazioni.DeFi_ExplorerPrimaDeiNodi("BASE", nodi, "5", senzaChiavi));
    }

    /**
     * Un Blockscout che senza chiave risponde con la verifica Cloudflare (GNOSIS dall'11/12/2026, ROBINHOOD) non si puo' usare:
     * senza ApiKey Blockscout, se la rete ha i nodi pubblici, si leggono quelli. Un Blockscout lento ma usabile (INK) resta,
     * e senza nodi configurati non cambia niente. Su una rete finta, per non dipendere da cosa c'e' oggi in Reti.json.
     */
    @Test
    public void unBlockscoutBloccatoSenzaChiaveLasciaIlPostoAiNodi() {
        String nodo = "\"nodoPubblicoV2\":{\"nodiStato\":[\"https://n.example\"],\"nodiLog\":[],\"nodiTracce\":[],\"tokenNoti\":[],"
                + "\"tokenAvvolti\":[]}";
        String voce = "{\"id\":\"%s\",\"nome\":\"%s\",\"defi\":true,\"urlTransazione\":\"https://x.example/tx/{hash}\"%s}";
        String file = "{\"reti\":[" + String.format(voce, "GNOSIS", "Gnosis", "," + nodo) + "," + String.format(voce, "INK", "Ink", "," + nodo)
                + "," + String.format(voce, "ROBINHOOD", "Robinhood", "") + "]}";
        try {
            Reti.ImpostaPerTest(Reti.Interpreta(file, "prova"));
            assertEquals(NodoPubblicoDefi.PROVIDER, Importazioni.DeFi_ProviderSenzaPreferenza("GNOSIS", true, true));
            assertEquals("BLOCKSCOUT", Importazioni.DeFi_ProviderSenzaPreferenza("GNOSIS", true, false));
            //INK senza chiave risponde, ma un wallet ogni 20 minuti: l'utente ha scelto i nodi (11/12/2026)
            assertEquals(NodoPubblicoDefi.PROVIDER, Importazioni.DeFi_ProviderSenzaPreferenza("INK", true, true));
            assertEquals("BLOCKSCOUT", Importazioni.DeFi_ProviderSenzaPreferenza("INK", true, false));
            assertEquals("BLOCKSCOUT", Importazioni.DeFi_ProviderSenzaPreferenza("ROBINHOOD", true, true), "senza nodi resta l'explorer");
            assertEquals("BLOCKSCOUT", Importazioni.DeFi_ProviderSenzaPreferenza("OP", true, true), "OP senza nodi resta l'explorer");
            assertTrue(java.util.Arrays.asList(Importazioni.DeFi_ProviderDisponibili("INK")).contains(NodoPubblicoDefi.PROVIDER));
            assertFalse(java.util.Arrays.asList(Importazioni.DeFi_ProviderDisponibili("ROBINHOOD")).contains(NodoPubblicoDefi.PROVIDER));
            //HyperEVM: Etherscan c'e' ma a pagamento, nessun Blockscout gratuito: nodi anche con la chiave gratuita
            Reti.ImpostaPerTest(Reti.Interpreta(file.replace("\"INK\",\"nome\":\"Ink\"", "\"HYPEREVM\",\"nome\":\"HyperEVM\""), "prova"));
            assertEquals(NodoPubblicoDefi.PROVIDER, Importazioni.DeFi_ProviderSenzaPreferenza("HYPEREVM", true, true));
            assertEquals(NodoPubblicoDefi.PROVIDER, Importazioni.DeFi_ProviderSenzaPreferenza("HYPEREVM", false, false));
            assertTrue(Importazioni.DeFi_PreferenzaNonScelta("HYPEREVM", "ETHERSCAN", "", k -> false),
                    "la riga ETHERSCAN scritta dal vecchio Salva non e' una scelta");
            //Cronos: l'explorer vuole la ApiKey Cronos.org, senza si leggono i nodi (se la rete li ha)
            Reti.ImpostaPerTest(Reti.Interpreta(file.replace("\"INK\",\"nome\":\"Ink\"", "\"CRO\",\"nome\":\"Cronos\""), "prova"));
            assertEquals(NodoPubblicoDefi.PROVIDER, Importazioni.DeFi_ProviderSenzaPreferenza("CRO", k -> k.equals("ApiKey_Cronos")));
            assertEquals("BLOCKSCOUT", Importazioni.DeFi_ProviderSenzaPreferenza("CRO", k -> !k.equals("ApiKey_Cronos")));
        } finally {
            Reti.ImpostaPerTest(null);
        }
    }

    /**
     * Il Salva delle preferenze scriveva una riga per ogni rete col provider mostrato e l'URL predefinito: una riga cosi' non e'
     * una scelta e non deve battere la scelta automatica (chi non ha la chiave va ai nodi, chi la aggiunge torna
     * all'explorer). Conta una riga con un altro provider o con un URL Blockscout dell'utente.
     */
    @Test
    public void unaRigaSalvataUgualeAllaSceltaAutomaticaNonEUnaScelta() {
        String nodo = "\"nodoPubblicoV2\":{\"nodiStato\":[\"https://n.example\"],\"nodiLog\":[],\"nodiTracce\":[],\"tokenNoti\":[],"
                + "\"tokenAvvolti\":[]}";
        String voce = "{\"id\":\"%s\",\"nome\":\"%s\",\"defi\":true,\"urlTransazione\":\"https://x.example/tx/{hash}\"%s}";
        String file = "{\"reti\":[" + String.format(voce, "GNOSIS", "Gnosis", "," + nodo) + "," + String.format(voce, "BERA", "Bera", "," + nodo)
                + "," + String.format(voce, "BASE", "Base", "," + nodo.replace("V2", "")) + "]}";
        java.util.function.Predicate<String> senzaChiavi = k -> true, conChiavi = k -> false;
        try {
            Reti.ImpostaPerTest(Reti.Interpreta(file, "prova"));
            //righe scritte dal Salva senza cambiare nulla
            assertTrue(Importazioni.DeFi_PreferenzaNonScelta("BERA", "ETHERSCAN", "", senzaChiavi));
            assertTrue(Importazioni.DeFi_PreferenzaNonScelta("GNOSIS", "BLOCKSCOUT", "https://gnosis.blockscout.com/api", senzaChiavi));
            assertTrue(Importazioni.DeFi_PreferenzaNonScelta("GNOSIS", "BLOCKSCOUT", "https://api.blockscout.com/v2/api?chain_id=100", conChiavi));
            //nodi salvati senza chiave: e' la scelta automatica, aggiunta la chiave si torna all'explorer
            assertTrue(Importazioni.DeFi_PreferenzaNonScelta("BERA", NodoPubblicoDefi.PROVIDER, "", senzaChiavi));
            //scelte vere: restano
            assertFalse(Importazioni.DeFi_PreferenzaNonScelta("BERA", NodoPubblicoDefi.PROVIDER, "", conChiavi));
            assertFalse(Importazioni.DeFi_PreferenzaNonScelta("GNOSIS", "BLOCKSCOUT", "https://mio.example/api", senzaChiavi));
            assertFalse(Importazioni.DeFi_PreferenzaNonScelta("BASE", "BLOCKSCOUT", "https://base.blockscout.com/api", senzaChiavi));
            assertFalse(Importazioni.DeFi_PreferenzaNonScelta("BASE", "MORALIS", "", senzaChiavi));
            assertTrue(Importazioni.DeFi_PreferenzaNonScelta("BERA", "", "", senzaChiavi));
        } finally {
            Reti.ImpostaPerTest(null);
        }
    }

    @Test
    public void leChainNonEvmHannoIlLoroProvider() {
        assertEquals("HELIUS", Importazioni.DeFi_ProviderDefault("SOL"));
        assertEquals("BITCOIN", Importazioni.DeFi_ProviderDefault("BTC"));
    }

    @Test
    public void cronosRestaSuBlockscoutEIlRestoSuEtherscan() {
        //Cronos usa Blockscout perché Cronoscan non accetta un blocco di partenza
        assertEquals("BLOCKSCOUT", Importazioni.DeFi_ProviderDefault("CRO"));
        assertEquals("ETHERSCAN", Importazioni.DeFi_ProviderDefault("ETH"));
        assertEquals("ETHERSCAN", Importazioni.DeFi_ProviderDefault("ARB"));
        assertEquals("ETHERSCAN", Importazioni.DeFi_ProviderDefault("POL"));
        assertEquals("ETHERSCAN", Importazioni.DeFi_ProviderDefault("BERA"));
        assertEquals("ETHERSCAN", Importazioni.DeFi_ProviderDefault("MONAD"));
    }

    @Test
    public void laFinestraSenzaChiaveSiRiconosceDalResetLungo() {
        //Misurato il 13/09/2026: senza chiave la finestra è di almeno 44 minuti (2.647.368 ms
        //osservati), con la ApiKey Blockscout sulla PRO API è di circa un secondo. La soglia sta
        //comodamente fra i due.
        assertTrue(Importazioni.Explorer_FinestraSenzaChiaveEsaurita("2647368", false),
                "44 minuti senza chiave devono essere riconosciuti come finestra lunga");
        assertFalse(Importazioni.Explorer_FinestraSenzaChiaveEsaurita("973", false),
                "meno di un secondo (PRO API) non deve fermare l'importazione");
        //stessa finestra lunga, ma la chiave è già in uso per questa richiesta: non ha senso
        //suggerire di inserirla, e in pratica con la chiave la PRO API non dà mai un reset così lungo
        assertFalse(Importazioni.Explorer_FinestraSenzaChiaveEsaurita("2647368", true),
                "con una chiave già usata il messaggio \"inseriscila\" non avrebbe senso");
        //nessun header, o un valore non numerico: nessuna base per decidere, si ricade sul retry normale
        assertFalse(Importazioni.Explorer_FinestraSenzaChiaveEsaurita(null, false));
        assertFalse(Importazioni.Explorer_FinestraSenzaChiaveEsaurita("non un numero", false));
        assertFalse(Importazioni.Explorer_FinestraSenzaChiaveEsaurita("", false));
    }

    @Test
    public void ogniChainConDefaultNodoPubblicoHaINodiConfigurati() {
        //X Layer usa lo stesso nome di provider ma ha la sua classe (Trans_XLayer), scelta prima del provider
        VarCondivise.CompilaMappaChain();
        for (String Rete : Principale.Mappa_ChainExplorer.keySet()) {
            if (!NodoPubblicoDefi.PROVIDER.equals(Importazioni.DeFi_ProviderDefault(Rete))
                    || Rete.equalsIgnoreCase(Trans_XLayer.RETE)) continue;
            assertTrue(NodoPubblicoDefi.ReteSupportata(Rete), "nessun nodo pubblico configurato per " + Rete);
        }
    }

    @Test
    public void ogniChainConDefaultBlockscoutHaUnEndpointConfigurato() {
        //Senza URL l'importazione si ferma con un messaggio in log: un default BLOCKSCOUT senza
        //endpoint sarebbe una chain che non scarica più nulla.
        //L'elenco non è scritto a mano ma ricavato dalle chain configurate, così una chain futura
        //messa su Blockscout e dimenticata qui viene trovata da questo test invece che dall'utente
        VarCondivise.CompilaMappaChain();
        int Controllate = 0;
        for (String Rete : Principale.Mappa_ChainExplorer.keySet()) {
            if (!"BLOCKSCOUT".equals(Importazioni.DeFi_ProviderDefault(Rete))) continue;
            Controllate++;
            String Url = Importazioni.DeFi_ProviderBlockscoutUrl(Rete);
            assertNotNull(Url, "manca l'URL Blockscout per " + Rete);
            assertTrue(Url.startsWith("https://"), "URL Blockscout non valido per " + Rete + ": " + Url);
        }
        assertTrue(Controllate >= 5, "attese almeno CRO, GNOSIS, OP, AVAX, INK e ROBINHOOD con default Blockscout, trovate " + Controllate);
    }
}
