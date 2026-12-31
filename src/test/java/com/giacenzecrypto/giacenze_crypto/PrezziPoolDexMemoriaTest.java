package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Con la data di oggi un token che pochi giorni fa non aveva una pool utile non si ricerca ({@link PrezziPoolDex#MEMORIA_SENZA_POOL_MS}). Mai per
 * un valore fiscale, nemmeno il 1° gennaio, quando la mezzanotte di oggi è lo stesso istante del valore al 31/12. Niente va in rete: elenco di
 * CoinGecko recente, DefiLlama già chiesto, blockchain finta. Dati inventati.
 */
class PrezziPoolDexMemoriaTest {

    @TempDir
    static Path tempDir;

    private static final String RETE = "BSC";
    private static int prossimo = 0;

    private final AtomicInteger letture = new AtomicInteger();
    private boolean guasto;
    private PrezziPoolDex.Fonte vera;
    private boolean disabilitata, attiva;
    private long controllo;

    @BeforeAll
    static void apre() {
        System.setProperty("prezzi.servizio.abilitato", "false");
        VarStatiche.setWorkingDirectory(tempDir.toString() + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
        VarCondivise.CompilaMappaChain();
        DatabaseH2.Opzioni_Scrivi("Data_Lista_Coingecko", String.valueOf(System.currentTimeMillis()));
        DatabaseH2.Opzioni_Scrivi("Reti_Lista_Coingecko", String.join(",", new TreeSet<>(Principale.Mappa_ChainExplorer.keySet())));
    }

    @AfterAll
    static void chiude() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
        System.clearProperty("prezzi.servizio.abilitato");
    }

    @BeforeEach
    void prepara() {
        vera = PrezziPoolDex.Rete;
        disabilitata = Funzioni.ReteDisabilitataPerTest;
        attiva = Funzioni.ConnInternetAttiva;
        controllo = Funzioni.TimesTampUltimoControlloInternet;
        DatabaseH2.Pers_Opzioni_Scrivi(PrezziPoolDex.OPZIONE, "SI");
        PrezziPoolDex.ConfigurazionePerTest(Map.of(RETE, new PrezziPoolDex.ConfigRete(
                List.of(new PrezziPoolDex.Quotazione("USD", "0x" + "55".repeat(20))),
                List.of(new PrezziPoolDex.Dex("DexDue", PrezziPoolDex.Tipo.V2, "0x" + "f2".repeat(20), List.of())))));
        PrezziPoolDex.Rete = new PrezziPoolDex.Fonte() {
            @Override
            public String Chiama(String rete, String contratto, String dati, String blocco) throws Exception {
                letture.incrementAndGet();
                if (guasto) throw new java.io.IOException("nodo spento");
                return null;    //il contratto non risponde come un token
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
    }

    @AfterEach
    void rimette() {
        PrezziPoolDex.Rete = vera;
        PrezziPoolDex.ConfigurazionePerTest(null);
        DatabaseH2.Pers_Opzioni_Scrivi(PrezziPoolDex.OPZIONE, "NO");
        Funzioni.ReteDisabilitataPerTest = disabilitata;
        Funzioni.ConnInternetAttiva = attiva;
        Funzioni.TimesTampUltimoControlloInternet = controllo;
    }

    /** Un token nuovo a ogni prova: le richieste già fatte si ricordano per tutta la sessione. */
    private static String token() {
        return "0x" + String.format("%040x", 0xABC000 + ++prossimo);
    }

    private static long mezzanotte(String giorno) {
        return FunzioniDate.ConvertiDatainLongMinuto(giorno + " 00:00");
    }

    private static Prezzi.InfoPrezzo cerca(String token, long istante) {
        Prezzi.managerRichieste.addRange("DLI_" + token.toUpperCase() + "_" + RETE, istante, istante);
        Moneta m = new Moneta();
        m.Moneta = "TOKPROVA";
        m.MonetaAddress = token;
        m.Rete = RETE;
        m.Tipo = "Crypto";
        m.Qta = "1";
        return Prezzi.DammiPrezzoInfoTransazione(m, null, istante, RETE, "");
    }

    /** Come fanno Giacenze a data, Costi netti e T/RT dell'anno in corso con la data di oggi. */
    private static Prezzi.InfoPrezzo cercaOggi(String token, long marcatore) {
        PrezziIstantanei.Istantanea vuota = new PrezziIstantanei.Istantanea(marcatore, Map.of(), Map.of());
        return PrezziIstantanei.Con(vuota, marcatore, () -> cerca(token, marcatore));
    }

    private static boolean ko(String token, long istante) {
        return Prezzi.PrezzoIrrecuperabileDaDB_Leggi("", istante, RETE, token);
    }

    private static Long ricordato(String token) {
        return PrezziPoolDex.CercatoSenzaPool(token, RETE, System.currentTimeMillis());
    }

    @Test
    void ilGiornoDopoNonSiCercaDiNuovo() {
        String t = token();
        assertNull(cercaOggi(t, mezzanotte("2026-03-10")));
        assertEquals(1, letture.get(), "il primo giorno si cerca");
        assertTrue(ko(t, mezzanotte("2026-03-10")));

        assertNull(cercaOggi(t, mezzanotte("2026-03-11")));
        assertEquals(1, letture.get(), "il giorno dopo no");
        assertFalse(ko(t, mezzanotte("2026-03-11")), "e non finisce fra gli irrecuperabili: nessuno l'ha cercato");
    }

    @Test
    void il1GennaioIlValoreAl31DicembreSiCercaLoStesso() {
        String t = token();
        cercaOggi(t, mezzanotte("2025-12-31"));
        assertEquals(1, letture.get());
        long capodanno = mezzanotte("2026-01-01");
        cercaOggi(t, capodanno);
        assertEquals(1, letture.get(), "la data di oggi usa la memoria");

        assertNull(cerca(t, capodanno));
        assertEquals(2, letture.get(), "lo stesso istante, chiesto per la fine del 2025, si cerca davvero");
        assertTrue(ko(t, capodanno));
    }

    @Test
    void unaDataPassataNonUsaENonScriveLaMemoria() {
        String t = token();
        cerca(t, mezzanotte("2025-06-01"));
        assertEquals(1, letture.get());
        assertNull(ricordato(t), "un token senza pool nel 2025 oggi può averne una");
        cercaOggi(t, mezzanotte("2026-03-10"));
        cerca(t, mezzanotte("2025-07-01"));
        assertEquals(3, letture.get());
    }

    @Test
    void dopoSetteGiorniSiCercaDiNuovo() throws Exception {
        String t = token();
        long giorno = 24 * 60 * 60 * 1000L, adesso = System.currentTimeMillis();
        PrezziPoolDex.Ricorda(t, RETE, adesso);
        assertNotNull(PrezziPoolDex.CercatoSenzaPool(t.toUpperCase().replace("0X", "0x"), "bsc", adesso + 6 * giorno), "maiuscole indifferenti");
        assertNull(PrezziPoolDex.CercatoSenzaPool(t, RETE, adesso + 7 * giorno), "scaduta");
        assertNull(PrezziPoolDex.CercatoSenzaPool(t, RETE, adesso - giorno), "orologio tornato indietro");

        try (PreparedStatement ps = DatabaseH2.connectionPrezzi.prepareStatement("UPDATE PoolDexSenzaPool SET cercato = ? WHERE address = ?")) {
            ps.setLong(1, adesso - 8 * giorno);
            ps.setString(2, t);
            assertEquals(1, ps.executeUpdate());
        }
        cercaOggi(t, mezzanotte("2026-03-10"));
        assertEquals(1, letture.get());
        assertNotNull(ricordato(t), "e da qui altri sette giorni");
    }

    @Test
    void unaLetturaFallitaNonSiRicorda() {
        String t = token();
        guasto = true;
        cercaOggi(t, mezzanotte("2026-03-10"));
        assertNull(ricordato(t));
        guasto = false;
        cercaOggi(t, mezzanotte("2026-03-11"));
        assertEquals(2, letture.get());
    }

    @Test
    void siRicordaSoloUnaRispostaCompleta() {
        PrezziPoolDex.Pool piccola = pool("1.20", "liquidità sotto la soglia"), nata = pool(null, "la pool non esisteva ancora all'istante"),
                senzaQuotazione = pool(null, "manca il prezzo di WBNB all'istante");
        assertTrue(PrezziPoolDex.SenzaPoolUtile(analisi(List.of(piccola), "", false)), "sotto la soglia");
        assertFalse(PrezziPoolDex.SenzaPoolUtile(analisi(List.of(piccola, nata), "", false)), "una pool appena nata domani può valere");
        assertFalse(PrezziPoolDex.SenzaPoolUtile(analisi(List.of(senzaQuotazione), "", false)), "mancava un prezzo, non la pool");
        assertFalse(PrezziPoolDex.SenzaPoolUtile(analisi(List.of(piccola), "", true)), "lettura fallita");
        assertFalse(PrezziPoolDex.SenzaPoolUtile(analisi(List.of(), "I nodi pubblici della rete non danno lo stato passato delle pool.", false)));
    }

    @Test
    void siDimenticaSeLUtenteRiprovaOSeArrivanoDexNuovi() throws Exception {
        String a = token(), b = token();
        PrezziPoolDex.Ricorda(a, RETE, System.currentTimeMillis());
        PrezziPoolDex.Ricorda(b, RETE, System.currentTimeMillis());
        try (Statement s = DatabaseH2.connectionPrezzi.createStatement()) {
            s.executeUpdate("INSERT INTO PrezziKO (timestamp, symbol, rete, address) VALUES (1700000000000, '', '" + RETE + "', '" + a + "')");
        }
        List<Principale_PulizieVista.Mancante> quali = Principale_PulizieVista.PrezziMancanti().stream().filter(m -> a.equals(m.indirizzo())).toList();
        assertEquals(1, Principale_PulizieVista.Riprova(quali));
        assertNull(ricordato(a), "Riprovare i prezzi non trovati");
        assertNotNull(ricordato(b));
        PrezziPoolDex.Ricarica();
        assertNull(ricordato(b), "elenco dei DEX aggiornato");
    }

    @Test
    void laMascheraDeiPrezziCercaSempre() {
        String t = token();
        long oggi = mezzanotte("2026-03-10");
        PrezziPoolDex.Ricorda(t, RETE, System.currentTimeMillis());
        assertEquals(PrezziPoolDex.EsitoScarico.NESSUN_PREZZO, PrezziPoolDex.ScaricaIstante(oggi, t, RETE, true));
        assertEquals(1, letture.get());
    }

    private static PrezziPoolDex.Pool pool(String liquidita, String nota) {
        return new PrezziPoolDex.Pool("DexDue", "V2", "0x" + "77".repeat(20), "USD", BigDecimal.ONE, liquidita == null ? null : BigDecimal.ONE,
                liquidita == null ? null : new BigDecimal(liquidita), nota);
    }

    private static PrezziPoolDex.Analisi analisi(List<PrezziPoolDex.Pool> pool, String nota, boolean errore) {
        return new PrezziPoolDex.Analisi(RETE, "0x" + "4e".repeat(20), 1000L, 1000L, pool, null, nota, errore);
    }
}
