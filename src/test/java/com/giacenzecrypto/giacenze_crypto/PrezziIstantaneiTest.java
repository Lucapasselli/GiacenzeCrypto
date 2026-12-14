package com.giacenzecrypto.giacenze_crypto;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * I prezzi di adesso senza rete e senza database: lettura delle risposte, conversione in euro, durata di dieci minuti, fallimenti, token con
 * address e regole di accettazione. Le fonti e l'orologio sono iniettati. Che lo spot si inserisca nella strada dei prezzi nel posto giusto
 * (dopo i personalizzati, prima della cache) lo prova {@link PrezziIstantaneiGradiniTest}.
 */
class PrezziIstantaneiTest {

    private static final String TOKEN = "0x1111111111111111111111111111111111111111";
    private static final String ALTRO = "0x2222222222222222222222222222222222222222";

    private static final class FontiFinte implements PrezziIstantanei.Fonti {
        int chiamateBinance;
        final List<List<String>> chiamateDefiLlama = new ArrayList<>();
        Map<String, BigDecimal> coppie = new HashMap<>();
        Map<String, PrezziIstantanei.Quota> quote = new HashMap<>();
        boolean binanceRotto;

        @Override
        public Map<String, BigDecimal> Binance() throws IOException {
            chiamateBinance++;
            if (binanceRotto) throw new IOException("giu'");
            return coppie;
        }

        @Override
        public Map<String, PrezziIstantanei.Quota> DefiLlama(Collection<String> chiavi) {
            chiamateDefiLlama.add(new ArrayList<>(chiavi));
            Map<String, PrezziIstantanei.Quota> r = new HashMap<>();
            for (String k : chiavi) if (quote.containsKey(k)) r.put(k, quote.get(k));
            return r;
        }
    }

    private final FontiFinte fonti = new FontiFinte();
    private final AtomicLong ora = new AtomicLong(1_800_000_000_000L);

    @BeforeAll
    static void mappe() {
        VarCondivise.CompilaMappaChain();
        VarCondivise.CompilaMappaRetiSupportate();
    }

    @BeforeEach
    void prepara() {
        PrezziIstantanei.Invalida();
        PrezziIstantanei.fonti = fonti;
        PrezziIstantanei.orologio = ora::get;
        PrezziIstantanei.inElencoCoinGecko = t -> false;
        fonti.coppie.put("EURUSDT", new BigDecimal("1.25"));
        fonti.coppie.put("BTCEUR", new BigDecimal("40000"));
        fonti.coppie.put("BTCUSDT", new BigDecimal("50000"));
        fonti.coppie.put("SOLUSDT", new BigDecimal("100"));
    }

    @AfterEach
    void ripristina() {
        PrezziIstantanei.Invalida();
        PrezziIstantanei.fonti = new PrezziIstantanei.FontiRete();
        PrezziIstantanei.orologio = System::currentTimeMillis;
        PrezziIstantanei.inElencoCoinGecko = t -> PrezziDefiLlama.InElencoCoinGecko(t[0], t[1]);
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

    // ------------------------------------------------------------------------------------------------------ Binance

    @Test
    void leCoppieSospeseOSenzaScambiNonSonoPrezzi() {
        long adesso = 1_800_000_000_000L;
        String json = "["
                + "{\"symbol\":\"BTCEUR\",\"lastPrice\":\"40000.5\",\"closeTime\":" + (adesso - 1000) + ",\"count\":500},"
                + "{\"symbol\":\"NEOBTC\",\"lastPrice\":\"0.0012\",\"closeTime\":" + (adesso - 563L * 3600_000L) + ",\"count\":10},"
                + "{\"symbol\":\"RARAUSDT\",\"lastPrice\":\"2\",\"closeTime\":" + (adesso - 1000) + ",\"count\":0},"
                + "{\"symbol\":\"VECCHIAUSDT\",\"lastPrice\":\"3\",\"closeTime\":" + (adesso - 2 * 3600_000L) + ",\"count\":9},"
                + "{\"symbol\":\"ZEROUSDT\",\"lastPrice\":\"0\",\"closeTime\":" + (adesso - 1000) + ",\"count\":9}]";
        Map<String, BigDecimal> c = PrezziIstantanei.InterpretaBinance(json, adesso);
        assertEquals(Map.of("BTCEUR", new BigDecimal("40000.5")), c,
                "restano solo le coppie con scambi nell'ultima ora: sospese, ferme e a zero non sono prezzi di adesso");
    }

    @Test
    void laCoppiaInEuroVinceELaCoppiaInUsdtSiConvertePerIlCambio() {
        Map<String, BigDecimal> coppie = new HashMap<>();
        coppie.put("EURUSDT", new BigDecimal("1.25"));
        coppie.put("BTCEUR", new BigDecimal("40000"));
        coppie.put("BTCUSDT", new BigDecimal("99999"));
        coppie.put("SOLUSDT", new BigDecimal("100"));
        PrezziIstantanei.Mercato m = PrezziIstantanei.ConvertiBinance(coppie);
        assertEquals(0, new BigDecimal("40000").compareTo(m.simboli().get("BTC")), "la coppia in euro vince");
        assertEquals(0, new BigDecimal("80").compareTo(m.simboli().get("SOL")), "100 USDT con 1,25 USDT per euro sono 80 euro");
        assertEquals(0, new BigDecimal("0.8").compareTo(m.simboli().get("USDT")), "USDT vale l'inverso del cambio");
        assertNull(m.simboli().get("EUR"), "EURUSDT e' il cambio, non una moneta");
        assertEquals(0, new BigDecimal("0.8").compareTo(m.euroPerDollaro()));
    }

    @Test
    void senzaIlCambioRestanoSoloLeCoppieInEuro() {
        PrezziIstantanei.Mercato m = PrezziIstantanei.ConvertiBinance(Map.of("BTCEUR", new BigDecimal("40000"), "SOLUSDT", new BigDecimal("100")));
        assertNull(m.euroPerDollaro());
        assertEquals(Map.of("BTC", new BigDecimal("40000")), m.simboli(), "un prezzo in USDT senza il cambio non si converte a caso");
    }

    // ------------------------------------------------------------------------------------------------------ durata e fallimenti

    @Test
    void l_istantaneaSiRiusaPerDieciMinutiPoiSiScaricaDiNuovo() {
        PrezziIstantanei.Istantanea a = PrezziIstantanei.Ottieni(List.of());
        assertNotNull(a);
        assertEquals(1, fonti.chiamateBinance);
        ora.addAndGet(9 * 60_000L);
        PrezziIstantanei.Istantanea b = PrezziIstantanei.Ottieni(List.of());
        assertEquals(1, fonti.chiamateBinance, "entro dieci minuti non si scarica niente");
        assertEquals(a.istante, b.istante);
        assertNotNull(PrezziIstantanei.Corrente());
        ora.addAndGet(2 * 60_000L);
        assertNull(PrezziIstantanei.Corrente(), "dopo dieci minuti non e' piu' corrente");
        PrezziIstantanei.Istantanea c = PrezziIstantanei.Ottieni(List.of());
        assertEquals(2, fonti.chiamateBinance, "scaduta, si scarica di nuovo");
        assertTrue(c.istante > a.istante);
        assertTrue(PrezziIstantanei.Scaduta(a.istante));
        assertFalse(PrezziIstantanei.Scaduta(c.istante));
    }

    @Test
    void ilPrezzoDelleMoneteSenzaAddressVieneDalSimbolo() {
        PrezziIstantanei.Istantanea s = PrezziIstantanei.Ottieni(List.of());
        assertEquals(0, new BigDecimal("40000").compareTo(s.Simbolo("btc")));
        assertEquals(0, new BigDecimal("80").compareTo(s.Simbolo("SOL")));
        assertNull(s.Simbolo("NONESISTE"));
        assertNull(s.Simbolo(null));
    }

    @Test
    void unFallimentoSiRicordaPerUnMinutoPoiSiRiprova() {
        fonti.binanceRotto = true;
        assertNull(PrezziIstantanei.Ottieni(List.of()));
        assertNull(PrezziIstantanei.Ottieni(List.of()));
        assertEquals(1, fonti.chiamateBinance, "offline ogni apertura costerebbe i timeout: dopo un fallimento non si riprova subito");
        ora.addAndGet(61_000L);
        fonti.binanceRotto = false;
        assertNotNull(PrezziIstantanei.Ottieni(List.of()));
        assertEquals(2, fonti.chiamateBinance);
    }

    @Test
    void unaRispostaVuotaNonEUnIstantanea() {
        fonti.coppie.clear();
        assertNull(PrezziIstantanei.Ottieni(List.of()));
    }

    @Test
    void unaCopiaCongelataNonCambiaSeIlBancoCresce() {
        fonti.quote.put("ethereum:" + TOKEN, new PrezziIstantanei.Quota(new BigDecimal("2"), 0.99, ora.get() - 1000));
        PrezziIstantanei.Istantanea prima = PrezziIstantanei.Ottieni(List.of());
        assertNull(prima.Indirizzo(TOKEN, "ETH"));
        PrezziIstantanei.Istantanea dopo = PrezziIstantanei.Ottieni(List.of(token("TKN", TOKEN, "ETH")));
        assertNotNull(dopo.Indirizzo(TOKEN, "ETH"));
        assertNull(prima.Indirizzo(TOKEN, "ETH"), "l'istantanea di un calcolo gia' avviato non cambia sotto i suoi piedi");
    }

    // ------------------------------------------------------------------------------------------------------ token con address

    @Test
    void unTokenConAddressSiChiedeUnaSolaVoltaAncheSeNonRisponde() {
        fonti.quote.put("ethereum:" + TOKEN, new PrezziIstantanei.Quota(new BigDecimal("2"), 0.99, ora.get() - 1000));
        List<Moneta> monete = List.of(token("TKN", TOKEN, "ETH"), token("TKN", TOKEN, "ETH"), token("ALT", ALTRO, "ETH"));
        PrezziIstantanei.Istantanea s = PrezziIstantanei.Ottieni(monete);
        assertEquals(1, fonti.chiamateDefiLlama.size());
        assertEquals(List.of("ethereum:" + TOKEN, "ethereum:" + ALTRO), fonti.chiamateDefiLlama.get(0), "distinti, in minuscolo");
        //2 USD con 1,25 USDT per euro sono 1,6 euro
        assertEquals(0, new BigDecimal("1.6").compareTo(s.Indirizzo(TOKEN, "ETH")));
        assertNull(s.Indirizzo(ALTRO, "ETH"), "DefiLlama non lo conosce: ripiega sulla cache");
        PrezziIstantanei.Ottieni(monete);
        assertEquals(1, fonti.chiamateDefiLlama.size(), "anche il mancato si ricorda in memoria: nessun'altra chiamata entro i dieci minuti");
    }

    @Test
    void fiatNftContrattiDerivatiETokenSenzaAddressNonSiChiedonoADefiLlama() {
        Moneta fiat = token("EUR", "", "");
        fiat.Tipo = "FIAT";
        Moneta nft = token("#1 (ETH:" + TOKEN + ")", TOKEN, "ETH");
        nft.Tipo = "NFT";
        Moneta deriv = token("DERIV.X", TOKEN, "ETH");
        deriv.Tipo = Derivati.TIPOLOGIA;
        Moneta senza = token("BTC", "", "");
        Moneta reteIgnota = token("TKN", TOKEN, "RETEINESISTENTE");
        PrezziIstantanei.Ottieni(List.of(fiat, nft, deriv, senza, reteIgnota));
        assertTrue(fonti.chiamateDefiLlama.isEmpty(), "solo i token con address valido e rete nota si prezzano per address");
    }

    @Test
    void ladAccettazioneSegueLaRegolaDelleQuotazioniStoriche() {
        long ora0 = ora.get();
        Map<String, String[]> richiesti = new LinkedHashMap<>();
        richiesti.put("alta", new String[] {"0xa", "ETH", "ALTA"});
        richiesti.put("bassa", new String[] {"0xb", "ETH", "BASSA"});
        richiesti.put("bassaInElenco", new String[] {"0xc", "ETH", "BASSAELENCO"});
        richiesti.put("scam", new String[] {"0xd", "ETH", "FALSO **"});
        richiesti.put("vecchia", new String[] {"0xe", "ETH", "VECCHIA"});
        richiesti.put("zero", new String[] {"0xf", "ETH", "ZERO"});
        richiesti.put("assente", new String[] {"0x0", "ETH", "ASSENTE"});
        Map<String, PrezziIstantanei.Quota> r = new HashMap<>();
        r.put("alta", new PrezziIstantanei.Quota(new BigDecimal("1"), 0.99, ora0));
        r.put("bassa", new PrezziIstantanei.Quota(new BigDecimal("1"), 0.5, ora0));
        r.put("bassaInElenco", new PrezziIstantanei.Quota(new BigDecimal("1"), 0.5, ora0));
        r.put("scam", new PrezziIstantanei.Quota(new BigDecimal("1"), 0.99, ora0));
        r.put("vecchia", new PrezziIstantanei.Quota(new BigDecimal("1"), 0.99, ora0 - 7 * 3600_000L));
        r.put("zero", new PrezziIstantanei.Quota(BigDecimal.ZERO, 0.99, ora0));
        Map<String, BigDecimal> ok = PrezziIstantanei.AccettaDefiLlama(r, richiesti, BigDecimal.ONE, ora0, t -> t[0].equals("0xc"));
        assertEquals(java.util.Set.of(PrezziIstantanei.ChiaveIndirizzo("0xa", "ETH"), PrezziIstantanei.ChiaveIndirizzo("0xc", "ETH")), ok.keySet(),
                "ok: affidabile e nell'elenco CoinGecko. Non ok: poco affidabile fuori elenco, SCAM fuori elenco anche se affidabile, prezzo vecchio, a zero, assente");
    }

    @Test
    void unTokenConAliasSiPrezzaPerSimboloNonPerAddress() {
        String chiave = TOKEN + "_ETH";
        Principale.Mappa_AddressRete_Nome.put(chiave, "ETH");
        try {
            assertNull(PrezziIstantanei.TokenConIndirizzo(token("WETH", TOKEN, "ETH"), ora.get()));
        } finally {
            Principale.Mappa_AddressRete_Nome.remove(chiave);
        }
        assertNotNull(PrezziIstantanei.TokenConIndirizzo(token("TKN", TOKEN, "ETH"), ora.get()));
    }

    @Test
    void ilBloccoDelleChiaviStaNell_url() {
        List<String> chiavi = new ArrayList<>();
        for (int i = 0; i < 400; i++) chiavi.add("ethereum:0x" + String.format("%040d", i));
        List<List<String>> blocchi = PrezziIstantanei.Blocchi(chiavi);
        assertTrue(blocchi.size() > 1, "400 token non stanno in una sola chiamata");
        int totale = 0;
        for (List<String> b : blocchi) {
            totale += b.size();
            assertTrue(String.join(",", b).length() + 80 <= PrezziIstantanei.LUNGHEZZA_MAX_URL + 60);
        }
        assertEquals(400, totale);
    }

    @Test
    void leQuotazioniDiDefiLlamaSiLeggonoInMinuscolo() {
        String json = "{\"coins\":{\"Ethereum:" + TOKEN.toUpperCase().replace("0X", "0x") + "\":{\"decimals\":6,\"symbol\":\"X\",\"price\":1.5,\"timestamp\":1800000000,\"confidence\":0.99},"
                + "\"bsc:0xabc\":{\"price\":2,\"timestamp\":1800000000}}}";
        Map<String, PrezziIstantanei.Quota> q = PrezziIstantanei.InterpretaDefiLlama(json);
        assertEquals(2, q.size());
        PrezziIstantanei.Quota a = q.get(("ethereum:" + TOKEN).toLowerCase());
        assertNotNull(a);
        assertEquals(0.99, a.affidabilita());
        assertEquals(1_800_000_000_000L, a.timestamp(), "il timestamp di DefiLlama e' in secondi");
        assertNull(q.get("bsc:0xabc").affidabilita(), "senza confidence il token deve essere nell'elenco CoinGecko");
    }

    // ------------------------------------------------------------------------------------------------------ ambito

    @Test
    void perLaDataDiOggiIPrezziSiValutanoAllaMezzanotteDiOggi() {
        long m = PrezziIstantanei.MezzanotteDiOggi();
        assertEquals(FunzioniDate.ConvertiDatainLongMinuto(java.time.LocalDate.now() + " 00:00"), m);
        long adesso = System.currentTimeMillis();
        assertTrue(m <= adesso && adesso - m <= 25 * 3600_000L, "e' l'ultima mezzanotte, stabile per tutta la giornata");
        PrezziIstantanei.Istantanea s = PrezziIstantanei.Ottieni(List.of());
        assertNotNull(PrezziIstantanei.Con(s, m, () -> PrezziIstantanei.PrezzoSimbolo("BTC", "1", m, "")),
                "il prezzo di adesso scatta proprio a quell'istante, quello dei prezzi messi a mano");
    }

    @Test
    void ilControlloScattaSoloDentroLAmbitoEAlMarcatore() {
        PrezziIstantanei.Istantanea s = PrezziIstantanei.Ottieni(List.of());
        long marcatore = 1_799_990_000_000L;
        assertNull(PrezziIstantanei.PrezzoSimbolo("BTC", "2", marcatore, ""), "fuori dall'ambito niente");
        Prezzi.InfoPrezzo dentro = PrezziIstantanei.Con(s, marcatore, () -> PrezziIstantanei.PrezzoSimbolo("BTC", "2", marcatore, ""));
        assertNotNull(dentro);
        assertEquals(0, new BigDecimal("80000").compareTo(dentro.prezzoQta));
        assertEquals(0, new BigDecimal("2").compareTo(dentro.Qta));
        assertTrue(PrezziIstantanei.EIstantaneo(dentro.Fonte), dentro.Fonte);
        assertEquals(s.istante, dentro.timestamp, "la data e' quella dello scaricamento, non quella chiesta");
        assertNull(PrezziIstantanei.Con(s, marcatore, () -> PrezziIstantanei.PrezzoSimbolo("BTC", "2", marcatore - 60_000L, "")),
                "un altro istante (1 gennaio, apertura di un wallet) resta storico");
        assertNull(PrezziIstantanei.Con(s, marcatore, () -> PrezziIstantanei.PrezzoSimbolo("BTC", "2", marcatore, "binance")),
                "con un exchange preferito dall'utente niente spot");
        //In Giacenze a data e nei Costi netti il parametro e' il gruppo dei prezzi personalizzati (TUTTI), non un exchange: lo spot deve scattare
        assertNotNull(PrezziIstantanei.Con(s, marcatore, () -> PrezziIstantanei.PrezzoSimbolo("BTC", "2", marcatore, Funzioni.getGruppoWalletXPrezzi("Tutti"))),
                "il gruppo dei prezzi personalizzati non e' una scelta di exchange");
        assertTrue(PrezziIstantanei.ExchangeScelto("binance"));
        assertFalse(PrezziIstantanei.ExchangeScelto("tutti"));
        assertFalse(PrezziIstantanei.ExchangeScelto(""));
        assertFalse(PrezziIstantanei.ExchangeScelto(null));
        assertNull(PrezziIstantanei.Con(s, marcatore, () -> PrezziIstantanei.PrezzoSimbolo("NONESISTE", "2", marcatore, "")));
        assertNull(PrezziIstantanei.Con(s, marcatore, () -> PrezziIstantanei.PrezzoSimbolo("BTC", "", marcatore, "")));
        assertFalse(PrezziIstantanei.Attivo(), "l'ambito si chiude");
    }

    @Test
    void unaSospensioneToglieLAmbitoESiRipristina() {
        PrezziIstantanei.Istantanea s = PrezziIstantanei.Ottieni(List.of());
        long marcatore = 1_799_990_000_000L;
        PrezziIstantanei.Con(s, marcatore, () -> {
            assertTrue(PrezziIstantanei.Attivo());
            assertNull(PrezziIstantanei.Sospeso(() -> PrezziIstantanei.PrezzoSimbolo("BTC", "1", marcatore, "")));
            assertFalse(PrezziIstantanei.Sospeso(PrezziIstantanei::Attivo));
            assertNotNull(PrezziIstantanei.PrezzoSimbolo("BTC", "1", marcatore, ""));
            return null;
        });
        assertNull(PrezziIstantanei.Con(null, marcatore, () -> PrezziIstantanei.PrezzoSimbolo("BTC", "1", marcatore, "")),
                "senza istantanea il lavoro gira com'era");
    }

    @Test
    void unPrezzoDiAdesso_nonEUnPrezzoDiMercatoSalvato() {
        assertTrue(PrezziIstantanei.FonteDiMercato("binance"));
        assertTrue(PrezziIstantanei.FonteDiMercato("defillama"));
        assertTrue(PrezziIstantanei.FonteDiMercato("CoinMarketCap (BitDAO)"));
        assertTrue(PrezziIstantanei.FonteDiMercato("DB Interno (Old)"));
        assertFalse(PrezziIstantanei.FonteDiMercato("Personalizzato (TUTTI)"));
        assertFalse(PrezziIstantanei.FonteDiMercato("Personalizzato (Old)"));
        assertFalse(PrezziIstantanei.FonteDiMercato("EURO"));
        assertFalse(PrezziIstantanei.FonteDiMercato("bancaditalia"));
        assertFalse(PrezziIstantanei.FonteDiMercato("istantaneo (binance)"));
        assertFalse(PrezziIstantanei.FonteDiMercato(""));
        assertFalse(PrezziIstantanei.FonteDiMercato(null));
        assertTrue(PrezziIstantanei.FonteDiAdesso("istantaneo (defillama)"));
        assertTrue(PrezziIstantanei.FonteDiAdesso("Personalizzato (TUTTI)"));
        assertTrue(PrezziIstantanei.FonteDiAdesso("EURO"));
        assertTrue(PrezziIstantanei.FonteDiAdesso("bancaditalia"));
        assertTrue(PrezziIstantanei.FonteDiAdesso(""));
        assertFalse(PrezziIstantanei.FonteDiAdesso("binance"));
        assertFalse(PrezziIstantanei.FonteDiAdesso("defillama"));
        assertFalse(PrezziIstantanei.FonteDiAdesso(null));
    }

    @Test
    void laCoperturaDiUnaMonetaSegueLoStessoPercorsoDelPrezzo() {
        PrezziIstantanei.Istantanea s = PrezziIstantanei.Ottieni(List.of());
        long t = ora.get();
        assertTrue(s.CopreMoneta(token("BTC", "", ""), t));
        assertFalse(s.CopreMoneta(token("NONESISTE", "", ""), t));
        Moneta fiat = token("EUR", "", "");
        fiat.Tipo = "FIAT";
        assertFalse(s.CopreMoneta(fiat, t), "l'euro non ha bisogno di uno spot");
        Moneta nft = token("BTC", "", "");
        nft.Tipo = "NFT";
        assertFalse(s.CopreMoneta(nft, t), "un NFT non ha uno spot, qualunque sia il suo nome");
        assertFalse(s.CopreMoneta(token("TKN", TOKEN, "ETH"), t), "un token con address non e' coperto dal simbolo: ci vuole il suo address");
    }
}
