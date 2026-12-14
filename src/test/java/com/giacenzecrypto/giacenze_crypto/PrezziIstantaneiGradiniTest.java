package com.giacenzecrypto.giacenze_crypto;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Dove si inserisce il prezzo di adesso nella strada dei prezzi ({@link Prezzi#CambioXXXEUR}, {@link Prezzi#CambioAddressEUR},
 * {@link Prezzi#DammiPrezzoInfoTransazione}): <b>dopo</b> i prezzi personalizzati e il vecchio archivio, <b>prima</b> della cache, solo
 * dentro l'ambito aperto da {@link PrezziIstantanei#Con}, solo all'istante marcatore e mai su un exchange scelto dall'utente. Fuori
 * dall'ambito la strada resta quella di sempre (la garantiscono anche {@code PrezziOrdinePrioritaTest} e i golden master).
 * Un NFT non prende mai lo spot. Senza rete e senza servizio remoto: la cache è scritta a mano su un database temporaneo.
 */
class PrezziIstantaneiGradiniTest {

    @TempDir
    static Path tempDir;

    /** Il «marcatore» dei test: un istante qualunque, gli stessi di cache e personalizzati (i test non guardano il calendario). */
    private static final long ISTANTE = 1717243200000L;
    private static final String TOKEN = "0x3333333333333333333333333333333333333333";

    @BeforeAll
    static void apre() {
        System.setProperty("prezzi.servizio.abilitato", "false");
        VarStatiche.setWorkingDirectory(tempDir.toString() + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
        VarCondivise.CompilaMappaChain();
        VarCondivise.CompilaMappaRetiSupportate();
    }

    @AfterAll
    static void chiude() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
        System.clearProperty("prezzi.servizio.abilitato");
    }

    private PrezziIstantanei.Istantanea istantanea;

    @BeforeEach
    void prepara() {
        PrezziIstantanei.Invalida();
        PrezziIstantanei.orologio = () -> 1_800_000_000_000L;
        PrezziIstantanei.inElencoCoinGecko = t -> false;
        PrezziIstantanei.fonti = new PrezziIstantanei.Fonti() {
            @Override
            public Map<String, BigDecimal> Binance() {
                return Map.of("EURUSDT", new BigDecimal("1.25"), "GRADEUR", new BigDecimal("7"), "GRADUUR", new BigDecimal("9"),
                        "GRADCUSDT", new BigDecimal("5"), "GRADPEUR", new BigDecimal("8"));
            }

            @Override
            public Map<String, PrezziIstantanei.Quota> DefiLlama(Collection<String> chiavi) throws IOException {
                return Map.of("ethereum:" + TOKEN, new PrezziIstantanei.Quota(new BigDecimal("2.5"), 0.99, 1_800_000_000_000L - 1000));
            }
        };
        istantanea = PrezziIstantanei.Ottieni(List.of(token("GRAD", TOKEN, "ETH")));
        assertNotNull(istantanea);
    }

    @AfterEach
    void ripristina() throws Exception {
        PrezziIstantanei.Invalida();
        PrezziIstantanei.fonti = new PrezziIstantanei.FontiRete();
        PrezziIstantanei.orologio = System::currentTimeMillis;
        PrezziIstantanei.inElencoCoinGecko = t -> PrezziDefiLlama.InElencoCoinGecko(t[0], t[1]);
        DatabaseH2.connectionPrezzi.createStatement().executeUpdate("DELETE FROM PrezziNew");
        DatabaseH2.connectionPersonale.createStatement().executeUpdate("DELETE FROM PrezziNew");
    }

    private static Moneta token(String simbolo, String address, String rete) {
        Moneta m = new Moneta();
        m.Moneta = simbolo;
        m.MonetaAddress = address;
        m.Rete = rete;
        m.Tipo = "Crypto";
        m.Qta = "1";
        return m;
    }

    private static void cache(String simbolo, String exchange, String prezzo) throws Exception {
        String sql = "MERGE INTO PrezziNew (timestamp, exchange, symbol, prezzo, rete, address) "
                + "KEY (timestamp, exchange, symbol, rete, address) VALUES (?, ?, ?, ?, '', '')";
        try (PreparedStatement ps = DatabaseH2.connectionPrezzi.prepareStatement(sql)) {
            ps.setLong(1, ISTANTE);
            ps.setString(2, exchange);
            ps.setString(3, simbolo);
            ps.setBigDecimal(4, new BigDecimal(prezzo));
            ps.executeUpdate();
        }
    }

    private static void personalizzato(String simbolo, String prezzo) throws Exception {
        String sql = "MERGE INTO PrezziNew (timestamp, exchange, symbol, prezzo, rete, address, gruppo) "
                + "KEY (timestamp, exchange, symbol, rete, address, gruppo) VALUES (?, ?, ?, ?, '', '', 'TUTTI')";
        try (PreparedStatement ps = DatabaseH2.connectionPersonale.prepareStatement(sql)) {
            ps.setLong(1, ISTANTE);
            ps.setString(2, "Personalizzato");
            ps.setString(3, simbolo);
            ps.setBigDecimal(4, new BigDecimal(prezzo));
            ps.executeUpdate();
        }
    }

    private Prezzi.InfoPrezzo chiedi(String simbolo, String fonte) {
        return PrezziIstantanei.Con(istantanea, ISTANTE, () -> Prezzi.CambioXXXEUR(simbolo, "1", ISTANTE, "", "", fonte, true));
    }

    @Test
    void loSpotVinceSullaCache() throws Exception {
        cache("GRAD", "binance", "333");
        Prezzi.InfoPrezzo ip = chiedi("GRAD", "");
        assertNotNull(ip);
        assertEquals(0, new BigDecimal("7").compareTo(ip.prezzoUnitario), "7, la coppia in euro di adesso, non 333 della cache");
        assertTrue(PrezziIstantanei.EIstantaneo(ip.Fonte), ip.Fonte);
    }

    @Test
    void ilPrezzoPersonalizzatoVinceSullOSpot() throws Exception {
        personalizzato("GRAD", "111");
        Prezzi.InfoPrezzo ip = chiedi("GRAD", "");
        assertNotNull(ip);
        assertEquals(0, new BigDecimal("111").compareTo(ip.prezzoUnitario));
        assertFalse(PrezziIstantanei.EIstantaneo(ip.Fonte), ip.Fonte);
    }

    @Test
    void fuoriDallAmbitoLaStradaEQuellaDiSempre() throws Exception {
        cache("GRAD", "binance", "333");
        Prezzi.InfoPrezzo ip = Prezzi.CambioXXXEUR("GRAD", "1", ISTANTE, "", "", "", true);
        assertNotNull(ip);
        assertEquals(0, new BigDecimal("333").compareTo(ip.prezzoUnitario));
        assertFalse(PrezziIstantanei.EIstantaneo(ip.Fonte));
    }

    @Test
    void unAltroIstanteEUnExchangeScelto_restanoStorici() throws Exception {
        cache("GRAD", "binance", "333");
        Prezzi.InfoPrezzo altroIstante = PrezziIstantanei.Con(istantanea, ISTANTE + 24 * 3600_000L,
                () -> Prezzi.CambioXXXEUR("GRAD", "1", ISTANTE, "", "", "", true));
        assertNotNull(altroIstante);
        assertFalse(PrezziIstantanei.EIstantaneo(altroIstante.Fonte), "il marcatore non e' l'istante chiesto: storico");
        Prezzi.InfoPrezzo scelto = chiedi("GRAD", "binance");
        assertNotNull(scelto);
        assertEquals(0, new BigDecimal("333").compareTo(scelto.prezzoUnitario), "l'utente ha scelto l'exchange: niente spot");
    }

    @Test
    void unTokenSenzaSpotRipiegaSullaCache() throws Exception {
        cache("SENZASPOT", "binance", "42");
        Prezzi.InfoPrezzo ip = chiedi("SENZASPOT", "");
        assertNotNull(ip);
        assertEquals(0, new BigDecimal("42").compareTo(ip.prezzoUnitario));
        assertFalse(PrezziIstantanei.EIstantaneo(ip.Fonte));
    }

    @Test
    void unTokenConAddressPrendeLoSpotDiDefiLlama() {
        Prezzi.InfoPrezzo ip = PrezziIstantanei.Con(istantanea, ISTANTE, () -> Prezzi.CambioAddressEUR("2", ISTANTE, TOKEN, "ETH", "GRAD", ""));
        assertNotNull(ip);
        //2,5 dollari con 1,25 USDT per euro sono 2 euro, per 2 unita'
        assertEquals(0, new BigDecimal("2").compareTo(ip.prezzoUnitario));
        assertEquals(0, new BigDecimal("4").compareTo(ip.prezzoQta));
        assertTrue(PrezziIstantanei.EIstantaneo(ip.Fonte), ip.Fonte);
    }

    @Test
    void unTokenConAddressSenzaPrezzoDiDefiLlamaNonPrendeLoSpotDelSimbolo() {
        //Un omonimo di una moneta quotata (qui GRAD, che Binance quota) con address valido, non in elenco CoinGecko e senza prezzo su DefiLlama:
        //non e' la moneta vera, e dello spot di Binance per simbolo non deve prendere niente, ne' dentro ne' fuori da "senza rete"
        String altro = "0x4444444444444444444444444444444444444444";
        Prezzi.InfoPrezzo dentro = PrezziIstantanei.Con(istantanea, ISTANTE,
                () -> Funzioni.SenzaRete(() -> Prezzi.CambioAddressEUR("1", ISTANTE, altro, "ETH", "GRAD", "")));
        assertTrue(dentro == null || !PrezziIstantanei.EIstantaneo(dentro.Fonte), "senza rete");
        Prezzi.InfoPrezzo fuori = PrezziIstantanei.Con(istantanea, ISTANTE, () -> Prezzi.CambioAddressEUR("1", ISTANTE, altro, "ETH", "GRAD", ""));
        assertTrue(fuori == null || !PrezziIstantanei.EIstantaneo(fuori.Fonte), "con la rete spenta dalla guardia dei test");
        Prezzi.InfoPrezzo viaSimbolo = PrezziIstantanei.Con(istantanea, ISTANTE,
                () -> Prezzi.CambioXXXEUR("GRAD", "1", ISTANTE, altro, "ETH", "", true));
        assertTrue(viaSimbolo == null || !PrezziIstantanei.EIstantaneo(viaSimbolo.Fonte), "un address valido va sempre per address, anche da CambioXXXEUR");
    }

    @Test
    void unNftNonPrendeMaiLoSpotNemmenoSeHaIlNomeDiUnaMonetaQuotata() throws Exception {
        cache("GRAD", "binance", "333");
        Moneta nft = token("GRAD", "", "");
        nft.Tipo = "NFT";
        Prezzi.InfoPrezzo ip = PrezziIstantanei.Con(istantanea, ISTANTE, () -> Prezzi.DammiPrezzoInfoTransazione(nft, null, ISTANTE, "", ""));
        assertTrue(ip == null || !PrezziIstantanei.EIstantaneo(ip.Fonte), "un NFT lo valuta solo ValorePosizioniLiquidita");
    }

    @Test
    void ilValoreDelleMoneteDiUnaPoolSiTieneInteroOSiRipiegaPerIntero() throws Exception {
        //GRAD ha lo spot, SENZASPOT no: il prezzatore di adesso risponde a una e non all'altra, ed e' ValutaAdesso a ripiegare per intero
        Principale_PoolLiquidita.Prezzatore adesso = Principale_PoolLiquidita.PrezziDiAdesso(istantanea, ISTANTE);
        Moneta grad = token("GRAD", "", "");
        grad.Qta = "3";
        BigDecimal v = adesso.Valore(grad, ISTANTE);
        assertNotNull(v);
        assertEquals(0, new BigDecimal("21").compareTo(v), "3 per 7 euro");
        Moneta senza = token("SENZASPOT", "", "");
        cache("SENZASPOT", "binance", "42");
        assertNull(adesso.Valore(senza, ISTANTE), "un prezzo di cache non e' un prezzo di adesso: la posizione ripiega per intero");
        assertNull(adesso.Valore(grad, ISTANTE - 1), "un istante passato non e' adesso");
        Moneta eur = token("EUR", "", "");
        eur.Tipo = "FIAT";
        eur.Qta = "5";
        assertEquals(0, new BigDecimal("5").compareTo(adesso.Valore(eur, ISTANTE)), "l'euro vale se stesso e non chiede niente allo spot");
        personalizzato("SENZASPOT", "50");
        BigDecimal pers = adesso.Valore(senza, ISTANTE);
        assertNotNull(pers, "un prezzo personalizzato vale anche senza spot");
        assertEquals(0, new BigDecimal("50").compareTo(pers));
    }
}
