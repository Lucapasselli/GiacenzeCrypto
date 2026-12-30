package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Le quotazioni delle pool DEX ({@link PrezziPoolDex#EXCHANGE}) nella cache dei prezzi non sono mai in gara con le altre fonti in
 * {@link Prezzi#DammiPrezzoDaDatabase}: si leggono solo quando nessun'altra fonte ha un prezzo, e solo con l'opzione attiva. Senza
 * questa regola una quotazione scaricata dalla maschera all'istante esatto avrebbe battuto per vicinanza una quotazione DefiLlama di
 * venti minuti prima, cambiando valori già usati nelle dichiarazioni. Dati inventati.
 */
class PrezziPoolDexCacheTest {

    @TempDir
    static Path tempDir;

    /** 2024-06-01 12:00 UTC */
    private static final long ISTANTE = 1717243200000L;
    private static final String RETE = "BSC";
    private static final String TOKEN = "0x" + "3c".repeat(20);

    @BeforeAll
    static void apreDatabaseTemporaneo() {
        System.setProperty("prezzi.servizio.abilitato", "false");
        VarStatiche.setWorkingDirectory(tempDir.toString() + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase(), "Impossibile creare il database H2 temporaneo per i test");
    }

    @AfterAll
    static void chiudeDatabase() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
        System.clearProperty("prezzi.servizio.abilitato");
    }

    @BeforeEach
    @AfterEach
    void pulisce() throws Exception {
        try (PreparedStatement ps = DatabaseH2.connectionPrezzi.prepareStatement("DELETE FROM PrezziNew WHERE address = ?")) {
            ps.setString(1, TOKEN);
            ps.executeUpdate();
        }
        DatabaseH2.Pers_Opzioni_Scrivi(PrezziPoolDex.OPZIONE, "NO");
    }

    private static void scrivi(long ts, String exchange, String prezzo) throws Exception {
        String sql = "MERGE INTO PrezziNew (timestamp, exchange, symbol, prezzo, rete, address) "
                + "KEY (timestamp, exchange, symbol, rete, address) VALUES (?, ?, '', ?, ?, ?)";
        try (PreparedStatement ps = DatabaseH2.connectionPrezzi.prepareStatement(sql)) {
            ps.setLong(1, ts);
            ps.setString(2, exchange);
            ps.setBigDecimal(3, new BigDecimal(prezzo));
            ps.setString(4, RETE);
            ps.setString(5, TOKEN);
            ps.executeUpdate();
        }
    }

    private static Prezzi.InfoPrezzo leggi(String preferito) {
        return Prezzi.DammiPrezzoDaDatabase("", ISTANTE, preferito, RETE, TOKEN, 60, BigDecimal.ONE);
    }

    @Test
    void opzioneSpenta_ilPrezzoDellaPoolNonEntraNeiCalcoli() throws Exception {
        scrivi(ISTANTE, PrezziPoolDex.EXCHANGE, "0.5");
        assertNull(leggi(""));
    }

    @Test
    void opzioneAttiva_ilPrezzoDellaPoolValeSoloSenzaAltreFonti() throws Exception {
        DatabaseH2.Pers_Opzioni_Scrivi(PrezziPoolDex.OPZIONE, "SI");
        scrivi(ISTANTE, PrezziPoolDex.EXCHANGE, "0.5");
        Prezzi.InfoPrezzo ip = leggi("");
        assertNotNull(ip);
        assertEquals(PrezziPoolDex.EXCHANGE, ip.Fonte);
        assertEquals(0, new BigDecimal("0.5").compareTo(ip.prezzoUnitario));
    }

    @Test
    void opzioneAttiva_DefiLlamaVinceAncheSePiuLontano() throws Exception {
        DatabaseH2.Pers_Opzioni_Scrivi(PrezziPoolDex.OPZIONE, "SI");
        scrivi(ISTANTE, PrezziPoolDex.EXCHANGE, "0.5");
        scrivi(ISTANTE - 20 * 60 * 1000L, PrezziDefiLlama.EXCHANGE, "0.4");
        Prezzi.InfoPrezzo ip = leggi("");
        assertEquals(PrezziDefiLlama.EXCHANGE, ip.Fonte);
    }

    @Test
    void opzioneSpenta_leAltreFontiComePrima() throws Exception {
        scrivi(ISTANTE, PrezziPoolDex.EXCHANGE, "0.5");
        scrivi(ISTANTE - 20 * 60 * 1000L, PrezziDefiLlama.EXCHANGE, "0.4");
        assertEquals(PrezziDefiLlama.EXCHANGE, leggi("").Fonte);
    }

    @Test
    void nelManifestSoloConOpzioneAttivaEQuotazioniNellAnno() throws Exception {
        scrivi(ISTANTE, PrezziPoolDex.EXCHANGE, "0.5");
        assertFalse(PrezziPoolDex.InfluisceSullAnno("2024"), "opzione spenta");
        DatabaseH2.Pers_Opzioni_Scrivi(PrezziPoolDex.OPZIONE, "SI");
        assertTrue(PrezziPoolDex.InfluisceSullAnno("2024"));
        //un anno senza quotazioni delle pool: la definitiva archiviata non risulta diversa
        assertFalse(PrezziPoolDex.InfluisceSullAnno("2023"));
        assertFalse(PrezziPoolDex.InfluisceSullAnno("2025"));
    }

    @Test
    void laPoolComeFontePreferitaSiTrovaAncheConOpzioneSpenta() throws Exception {
        //il [40] di un movimento a cui l'utente ha applicato il prezzo della pool dalla maschera
        scrivi(ISTANTE, PrezziPoolDex.EXCHANGE, "0.5");
        scrivi(ISTANTE - 20 * 60 * 1000L, PrezziDefiLlama.EXCHANGE, "0.4");
        assertEquals(PrezziPoolDex.EXCHANGE, leggi(PrezziPoolDex.EXCHANGE).Fonte);
        //un'altra fonte preferita non trova la pool
        assertEquals(PrezziDefiLlama.EXCHANGE, leggi(PrezziDefiLlama.EXCHANGE).Fonte);
    }

    /**
     * Il giro intero di {@link Prezzi#DammiPrezzoInfoTransazione} con l'opzione accesa: un token senza altre fonti si cerca nelle pool, un NFT
     * no, e finisce fra gli irrecuperabili come con l'opzione spenta. La connessione risulta presente ma niente va in rete: elenco di
     * CoinGecko recente, DefiLlama già chiesto, blockchain finta.
     */
    @Test
    void opzioneAttiva_unNftNonSiCercaNellePool() {
        String nft = "0x" + "4d".repeat(20), token = "0x" + "4e".repeat(20);
        PrezziPoolDex.Fonte vera = PrezziPoolDex.Rete;
        boolean disabilitata = Funzioni.ReteDisabilitataPerTest, attiva = Funzioni.ConnInternetAttiva;
        long controllo = Funzioni.TimesTampUltimoControlloInternet;
        List<String> chiesti = new ArrayList<>();
        try {
            VarCondivise.CompilaMappaChain();
            DatabaseH2.Pers_Opzioni_Scrivi(PrezziPoolDex.OPZIONE, "SI");
            DatabaseH2.Opzioni_Scrivi("Data_Lista_Coingecko", String.valueOf(System.currentTimeMillis()));
            DatabaseH2.Opzioni_Scrivi("Reti_Lista_Coingecko", String.join(",", new TreeSet<>(Principale.Mappa_ChainExplorer.keySet())));
            for (String a : List.of(nft, token)) Prezzi.managerRichieste.addRange("DLI_" + a.toUpperCase() + "_" + RETE, ISTANTE, ISTANTE);
            PrezziPoolDex.ConfigurazionePerTest(Map.of(RETE, new PrezziPoolDex.ConfigRete(
                    List.of(new PrezziPoolDex.Quotazione("USD", "0x" + "55".repeat(20))),
                    List.of(new PrezziPoolDex.Dex("DexDue", PrezziPoolDex.Tipo.V2, "0x" + "f2".repeat(20), List.of())))));
            PrezziPoolDex.Rete = new PrezziPoolDex.Fonte() {
                @Override
                public String Chiama(String rete, String contratto, String dati, String blocco) {
                    chiesti.add(contratto);
                    return null;
                }

                @Override
                public long BloccoPrima(String rete, long secondo) {
                    return 1000;
                }

                @Override
                public boolean ConStorico(String rete) {
                    return true;
                }
            };
            Funzioni.ReteDisabilitataPerTest = false;
            Funzioni.ConnInternetAttiva = true;
            Funzioni.TimesTampUltimoControlloInternet = System.currentTimeMillis();

            assertNull(Prezzi.DammiPrezzoInfoTransazione(moneta("#7 (" + RETE + ":" + nft + ")", nft, "NFT"), null, ISTANTE, RETE, ""));
            assertEquals(List.of(), chiesti, "un NFT non ha una pool");
            assertTrue(Prezzi.PrezzoIrrecuperabileDaDB_Leggi("", ISTANTE, RETE, nft), "non si richiede a ogni calcolo");

            assertNull(Prezzi.DammiPrezzoInfoTransazione(moneta("TOKPROVA", token, "Crypto"), null, ISTANTE, RETE, ""));
            assertEquals(List.of(token), chiesti, "un token senza altre fonti si cerca");
        } finally {
            PrezziPoolDex.Rete = vera;
            PrezziPoolDex.ConfigurazionePerTest(null);
            Funzioni.ReteDisabilitataPerTest = disabilitata;
            Funzioni.ConnInternetAttiva = attiva;
            Funzioni.TimesTampUltimoControlloInternet = controllo;
        }
    }

    private static Moneta moneta(String nome, String address, String tipo) {
        Moneta m = new Moneta();
        m.Moneta = nome;
        m.MonetaAddress = address;
        m.Rete = RETE;
        m.Tipo = tipo;
        m.Qta = "1";
        return m;
    }
}
