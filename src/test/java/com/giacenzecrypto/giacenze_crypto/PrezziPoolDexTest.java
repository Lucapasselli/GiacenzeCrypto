package com.giacenzecrypto.giacenze_crypto;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link PrezziPoolDex} su una blockchain finta: prezzo e liquidità delle pool V2 e V3, scelta della pool per liquidità, soglia dei
 * 10.000 euro, lettura con e senza Multicall3, errori di rete, e la configurazione distribuita in {@code config/varie/PoolDex.json}.
 * Indirizzi e numeri inventati.
 */
class PrezziPoolDexTest {

    private static final String RETE = "TST";
    private static final String FACTORY_V2 = "0x" + "f2".repeat(20);
    private static final String FACTORY_V3 = "0x" + "f3".repeat(20);
    private static final String FACTORY_SOLIDLY = "0x" + "f5".repeat(20);
    /** Moneta di quotazione con 6 decimali (una stablecoin) e una con 18 (la moneta della rete). */
    private static final String USD = "0x" + "55".repeat(20);
    private static final String WNAT = "0x" + "11".repeat(20);
    /** Il token: maggiore di WNAT, minore di USD, quindi token1 contro WNAT e token0 contro USD. */
    private static final String TOKEN = "0x" + "33".repeat(20);
    private static final String POOL_V2_USD = "0x" + "a1".repeat(20);
    private static final String POOL_V3_WNAT = "0x" + "a2".repeat(20);
    private static final String POOL_V2_WNAT = "0x" + "a3".repeat(20);
    private static final String POOL_SOLIDLY_USD = "0x" + "a4".repeat(20);
    /** 2024-06-01 12:00 UTC */
    private static final long ISTANTE = 1717243200000L;
    private static final long BLOCCO = 1000;

    private PrezziPoolDex.Fonte fonteOriginale;
    private PrezziPoolDex.Prezzatore prezziOriginali;
    private Finta finta;

    /** Blockchain finta: risposte per (contratto, dati), Multicall3 facoltativo. */
    private static final class Finta implements PrezziPoolDex.Fonte {
        final Map<String, String> risposte = new HashMap<>();
        boolean multicall = true;
        boolean storico = true;
        boolean errore = false;
        final AtomicInteger chiamate = new AtomicInteger();
        final List<String> blocchiChiesti = new ArrayList<>();

        void Risposta(String contratto, String dati, String esadecimale) {
            risposte.put(contratto.toLowerCase(Locale.ROOT) + "|" + dati, esadecimale);
        }

        @Override
        public String Chiama(String rete, String contratto, String dati, String blocco) throws Exception {
            chiamate.incrementAndGet();
            if (errore) throw new IOException("nodo non raggiungibile");
            String d = dati.startsWith("0x") ? dati.substring(2) : dati;
            if (contratto.equalsIgnoreCase(PrezziPoolDex.MULTICALL3)) {
                if (!multicall) return null;
                return Aggregate3(d, blocco);
            }
            blocchiChiesti.add(blocco);
            String r = risposte.get(contratto.toLowerCase(Locale.ROOT) + "|" + d);
            return r == null ? null : "0x" + r;
        }

        /** Esegue le chiamate di {@code aggregate3} una per una e ne codifica la risposta, come Multicall3. */
        private String Aggregate3(String d, String blocco) {
            String h = d.substring(8);
            int base = W(h, 0) * 2;
            int n = W(h, base);
            int inizio = base + 64;
            List<String> uscite = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                int el = inizio + W(h, inizio + i * 64) * 2;
                String destinatario = "0x" + h.substring(el + 24, el + 64);
                int dati = el + W(h, el + 128) * 2;
                int lung = W(h, dati);
                String chiamata = h.substring(dati + 64, dati + 64 + lung * 2);
                blocchiChiesti.add(blocco);
                String r = risposte.get(destinatario.toLowerCase(Locale.ROOT) + "|" + chiamata);
                uscite.add(r == null ? "" : r);
            }
            StringBuilder corpo = new StringBuilder();
            List<String> elementi = new ArrayList<>();
            for (String r : uscite) {
                String riempito = r + "0".repeat((64 - r.length() % 64) % 64);
                elementi.add(P(1) + P(64) + P(r.length() / 2) + riempito);
            }
            StringBuilder sb = new StringBuilder("0x").append(P(32)).append(P(n));
            int offset = n * 32;
            for (String e : elementi) {
                sb.append(P(offset));
                offset += e.length() / 2;
            }
            elementi.forEach(corpo::append);
            return sb.append(corpo).toString();
        }

        private static int W(String h, int pos) {
            return new BigInteger(h.substring(pos, pos + 64), 16).intValueExact();
        }

        @Override
        public long BloccoPrima(String rete, long secondo) {
            return BLOCCO;
        }

        @Override
        public boolean ConStorico(String rete) {
            return storico;
        }
    }

    private static String P(long v) {
        return PrezziPoolDex.Parola(BigInteger.valueOf(v));
    }

    private static String P(BigInteger v) {
        return PrezziPoolDex.Parola(v);
    }

    private static String A(String indirizzo) {
        return PrezziPoolDex.Parola(indirizzo);
    }

    private static String Coppia(String a, String b) {
        String[] o = PrezziPoolDex.Ordina(a, b);
        return A(o[0]) + A(o[1]);
    }

    @BeforeEach
    void prepara() {
        fonteOriginale = PrezziPoolDex.Rete;
        prezziOriginali = PrezziPoolDex.PrezziQuotazione;
        finta = new Finta();
        PrezziPoolDex.Rete = finta;
        //1 euro la stablecoin, 2.000 euro la moneta della rete
        PrezziPoolDex.PrezziQuotazione = (q, rete, istante) -> q.address().equals(USD) ? BigDecimal.ONE : new BigDecimal("2000");
        PrezziPoolDex.ConfigurazionePerTest(Map.of(RETE, new PrezziPoolDex.ConfigRete(
                List.of(new PrezziPoolDex.Quotazione("WNAT", WNAT), new PrezziPoolDex.Quotazione("USD", USD)),
                List.of(new PrezziPoolDex.Dex("DexDue", PrezziPoolDex.Tipo.V2, FACTORY_V2, List.of()),
                        new PrezziPoolDex.Dex("DexTre", PrezziPoolDex.Tipo.V3, FACTORY_V3, List.of(500, 3000)),
                        new PrezziPoolDex.Dex("DexSolido", PrezziPoolDex.Tipo.SOLIDLY, FACTORY_SOLIDLY, List.of())))));
        finta.Risposta(TOKEN, PrezziPoolDex.SEL_DECIMALS, P(18));
        finta.Risposta(USD, PrezziPoolDex.SEL_DECIMALS, P(6));
        finta.Risposta(WNAT, PrezziPoolDex.SEL_DECIMALS, P(18));
    }

    @AfterEach
    void ripristina() {
        PrezziPoolDex.Rete = fonteOriginale;
        PrezziPoolDex.PrezziQuotazione = prezziOriginali;
        PrezziPoolDex.ConfigurazionePerTest(null);
    }

    /** Pool V2 token/USD: 1.000.000 token e 20.000 USD, quindi 0,02 euro e 40.000 euro di liquidità. */
    private void PoolV2Usd() {
        finta.Risposta(FACTORY_V2, PrezziPoolDex.SEL_GET_PAIR + Coppia(TOKEN, USD), A(POOL_V2_USD));
        //token0 = TOKEN (0x33.. < 0x55..)
        finta.Risposta(POOL_V2_USD, PrezziPoolDex.SEL_GET_RESERVES,
                P(new BigInteger("1000000").multiply(BigInteger.TEN.pow(18))) + P(new BigInteger("20000").multiply(BigInteger.TEN.pow(6))) + P(0));
    }

    /** Pool V3 WNAT/token: 1 WNAT = 100.000 token (0,02 euro), riserva virtuale di circa 3,16 WNAT, saldo 10 WNAT. */
    private void PoolV3Wnat() {
        finta.Risposta(FACTORY_V3, PrezziPoolDex.SEL_GET_POOL_V3 + Coppia(TOKEN, WNAT) + P(3000), A(POOL_V3_WNAT));
        //token0 = WNAT, token1 = TOKEN: P (token1 per token0) = 100.000, √P·2^96
        BigDecimal radice = new BigDecimal("100000").sqrt(new MathContext(60));
        BigInteger sqrtP = radice.multiply(new BigDecimal(BigInteger.ONE.shiftLeft(96))).toBigInteger();
        finta.Risposta(POOL_V3_WNAT, PrezziPoolDex.SEL_SLOT0, P(sqrtP) + P(0));
        finta.Risposta(POOL_V3_WNAT, PrezziPoolDex.SEL_LIQUIDITY, P(BigInteger.TEN.pow(21)));
        finta.Risposta(WNAT, PrezziPoolDex.SEL_BALANCE_OF + A(POOL_V3_WNAT), P(BigInteger.TEN.pow(19)));
    }

    /** Pool V2 token/WNAT quasi vuota con un prezzo inventato (5 euro): 0,001 WNAT contro 0,4 token. */
    private void PoolV2WnatTruffa() {
        finta.Risposta(FACTORY_V2, PrezziPoolDex.SEL_GET_PAIR + Coppia(TOKEN, WNAT), A(POOL_V2_WNAT));
        //token0 = WNAT (0x11..), token1 = TOKEN
        finta.Risposta(POOL_V2_WNAT, PrezziPoolDex.SEL_GET_RESERVES,
                P(BigInteger.TEN.pow(15)) + P(new BigInteger("4").multiply(BigInteger.TEN.pow(17))) + P(0));
    }

    private static PrezziPoolDex.Pool Pool(PrezziPoolDex.Analisi a, String indirizzo) {
        return a.pool().stream().filter(p -> p.indirizzo().equalsIgnoreCase(indirizzo)).findFirst().orElseThrow();
    }

    @Test
    void poolV2_prezzoELiquiditaDalLatoDellaQuotazione() {
        PoolV2Usd();
        PrezziPoolDex.Analisi a = PrezziPoolDex.Analizza(TOKEN, RETE, ISTANTE);
        assertFalse(a.erroreLettura());
        PrezziPoolDex.Pool p = Pool(a, POOL_V2_USD);
        assertEquals(0, new BigDecimal("0.02").compareTo(p.prezzoEuro()), p.toString());
        assertEquals(0, new BigDecimal("40000.00").compareTo(p.liquiditaEuro()), p.toString());
        assertSame(p, a.scelta());
        assertEquals(BLOCCO, a.blocco());
    }

    @Test
    void poolV3_prezzoConIlTokenComeToken1ELiquiditaVirtualeLimitataDalSaldo() {
        PoolV3Wnat();
        PrezziPoolDex.Analisi a = PrezziPoolDex.Analizza(TOKEN, RETE, ISTANTE);
        PrezziPoolDex.Pool p = Pool(a, POOL_V3_WNAT);
        assertEquals(0.02, p.prezzoEuro().doubleValue(), 1e-9, p.toString());
        //riserva virtuale x = L/√P = 1e21 / 316,2277... = 3,1623 WNAT, sotto il saldo di 10: liquidità 2 · 3,1623 · 2000
        assertEquals(12649.11, p.liquiditaEuro().doubleValue(), 0.01, p.toString());
        assertSame(p, a.scelta());
    }

    @Test
    void poolV3_ilSaldoDellaPoolLimitaLaRiservaVirtuale() {
        PoolV3Wnat();
        //solo 1 WNAT nella pool: la liquidità è 2 · 1 · 2000, sotto soglia
        finta.Risposta(WNAT, PrezziPoolDex.SEL_BALANCE_OF + A(POOL_V3_WNAT), P(BigInteger.TEN.pow(18)));
        PrezziPoolDex.Analisi a = PrezziPoolDex.Analizza(TOKEN, RETE, ISTANTE);
        assertEquals(0, new BigDecimal("4000.00").compareTo(Pool(a, POOL_V3_WNAT).liquiditaEuro()));
        assertNull(a.scelta());
    }

    @Test
    void vinceLaPoolConPiuLiquiditaELaPoolTruffaRestaSottoSoglia() {
        PoolV2Usd();
        PoolV3Wnat();
        PoolV2WnatTruffa();
        PrezziPoolDex.Analisi a = PrezziPoolDex.Analizza(TOKEN, RETE, ISTANTE);
        assertEquals(3, a.pool().size());
        PrezziPoolDex.Pool truffa = Pool(a, POOL_V2_WNAT);
        //0,001 WNAT per 0,4 token = 0,0025 WNAT, cioè 5 euro: prezzo assurdo, ma 4 euro di liquidità
        assertEquals(0, new BigDecimal("5").compareTo(truffa.prezzoEuro()), truffa.toString());
        assertFalse(truffa.SopraSoglia());
        assertEquals(POOL_V2_USD, a.scelta().indirizzo());
    }

    @Test
    void nessunaPoolSopraSoglia_nessunPrezzo() {
        PoolV2WnatTruffa();
        PrezziPoolDex.Analisi a = PrezziPoolDex.Analizza(TOKEN, RETE, ISTANTE);
        assertNull(a.scelta());
        assertFalse(a.erroreLettura());
        assertTrue(a.nota().contains("10000"), a.nota());
    }

    @Test
    void soloLePoolVolatiliDiSolidly() {
        finta.Risposta(FACTORY_SOLIDLY, PrezziPoolDex.SEL_GET_POOL_SOLIDLY + Coppia(TOKEN, USD) + P(0), A(POOL_SOLIDLY_USD));
        finta.Risposta(FACTORY_SOLIDLY, PrezziPoolDex.SEL_GET_POOL_SOLIDLY + Coppia(TOKEN, USD) + P(1), A("0x" + "a5".repeat(20)));
        finta.Risposta(POOL_SOLIDLY_USD, PrezziPoolDex.SEL_GET_RESERVES,
                P(new BigInteger("500000").multiply(BigInteger.TEN.pow(18))) + P(new BigInteger("15000").multiply(BigInteger.TEN.pow(6))) + P(0));
        PrezziPoolDex.Analisi a = PrezziPoolDex.Analizza(TOKEN, RETE, ISTANTE);
        assertEquals(1, a.pool().size(), "la pool stabile non va cercata");
        assertEquals("volatile", a.scelta().tipo());
        assertEquals(0, new BigDecimal("0.03").compareTo(a.scelta().prezzoEuro()));
    }

    @Test
    void senzaMulticall3_stessoRisultatoConChiamateSingole() {
        PoolV2Usd();
        PoolV3Wnat();
        PrezziPoolDex.Analisi conMulticall = PrezziPoolDex.Analizza(TOKEN, RETE, ISTANTE);
        PrezziPoolDex.Dimentica();
        finta.multicall = false;
        PrezziPoolDex.Analisi senza = PrezziPoolDex.Analizza(TOKEN, RETE, ISTANTE);
        assertEquals(conMulticall.pool(), senza.pool());
        assertEquals(conMulticall.scelta(), senza.scelta());
    }

    @Test
    void loStatoSiLeggeAlBloccoDellIstanteLaRicercaDellePoolAllUltimo() {
        PoolV2Usd();
        PrezziPoolDex.Analizza(TOKEN, RETE, ISTANTE);
        assertTrue(finta.blocchiChiesti.contains("latest"));
        assertTrue(finta.blocchiChiesti.contains("0x" + Long.toHexString(BLOCCO)));
    }

    @Test
    void poolNataDopoLIstante_segnalataSenzaPrezzo() {
        PoolV2Usd();
        finta.risposte.remove(POOL_V2_USD.toLowerCase(Locale.ROOT) + "|" + PrezziPoolDex.SEL_GET_RESERVES);
        PrezziPoolDex.Analisi a = PrezziPoolDex.Analizza(TOKEN, RETE, ISTANTE);
        assertNull(a.scelta());
        assertTrue(Pool(a, POOL_V2_USD).nota().contains("non esisteva"));
    }

    @Test
    void erroreDiRete_eErroreDiLetturaNonAssenzaDiPrezzo() {
        finta.errore = true;
        PrezziPoolDex.Analisi a = PrezziPoolDex.Analizza(TOKEN, RETE, ISTANTE);
        assertTrue(a.erroreLettura());
        assertNull(a.scelta());
    }

    @Test
    void reteSenzaStorico_nessunaChiamataPerUnIstantePassato() {
        finta.storico = false;
        PrezziPoolDex.Analisi a = PrezziPoolDex.Analizza(TOKEN, RETE, ISTANTE);
        assertEquals(0, finta.chiamate.get());
        assertFalse(a.erroreLettura());
        assertNull(a.scelta());
    }

    @Test
    void laMonetaDiQuotazioneNonSiPrezzaDallePool() {
        PrezziPoolDex.Analisi a = PrezziPoolDex.Analizza(USD, RETE, ISTANTE);
        assertEquals(0, finta.chiamate.get());
        assertTrue(a.pool().isEmpty());
    }

    @Test
    void reteSenzaDexEIndirizzoNonValido() {
        assertTrue(PrezziPoolDex.Analizza(TOKEN, "ALTRA", ISTANTE).pool().isEmpty());
        assertTrue(PrezziPoolDex.Analizza("0x1234", RETE, ISTANTE).pool().isEmpty());
        assertEquals(0, finta.chiamate.get());
    }

    @Test
    void manca_ilPrezzoDellaQuotazione_poolSenzaLiquidita() {
        PoolV2Usd();
        PrezziPoolDex.PrezziQuotazione = (q, rete, istante) -> null;
        PrezziPoolDex.Analisi a = PrezziPoolDex.Analizza(TOKEN, RETE, ISTANTE);
        assertNull(a.scelta());
        assertNull(Pool(a, POOL_V2_USD).liquiditaEuro());
    }

    @Test
    void opzioneSpenta_laFonteAutomaticaNonSiInterroga() {
        PoolV2Usd();
        //senza database l'opzione risulta spenta
        assertEquals(PrezziPoolDex.EsitoScarico.NON_ESEGUITO, PrezziPoolDex.ScaricaIstante(ISTANTE, TOKEN, RETE, false));
        assertEquals(0, finta.chiamate.get());
    }

    /** Un NFT non ha una pool: la ricerca non parte, nemmeno chiesta dalla maschera dei prezzi (30/12/2026). */
    @Test
    void perUnNftNonSiCerca() {
        PoolV2Usd();
        assertEquals(PrezziPoolDex.EsitoScarico.NON_ESEGUITO,
                PrezziPoolDex.SenzaPoolSe(true, () -> PrezziPoolDex.ScaricaIstante(ISTANTE, TOKEN, RETE, true)));
        assertEquals(0, finta.chiamate.get());
        //la sospensione vale solo per quel lavoro, e solo se è un NFT
        assertNotNull(PrezziPoolDex.SenzaPoolSe(false, () -> PrezziPoolDex.Analizza(TOKEN, RETE, ISTANTE)).scelta());
        assertTrue(finta.chiamate.get() > 0);
    }

    @Test
    void ilRegistroDicePercheNonCEUnPrezzo() {
        String altro = "0x" + "34".repeat(20);
        assertEquals("Il contratto non restituisce i decimali: non è un token leggibile.",
                PrezziPoolDex.SenzaPrezzo(PrezziPoolDex.Analizza(altro, RETE, ISTANTE)));
        finta.Risposta(altro, PrezziPoolDex.SEL_DECIMALS, P(18));
        assertEquals("nessuna pool trovata", PrezziPoolDex.SenzaPrezzo(PrezziPoolDex.Analizza(altro, RETE, ISTANTE)));
        PoolV2WnatTruffa();
        assertEquals("pool trovate: 1, nessuna utilizzabile (servono almeno 10.000 euro di liquidità in quel momento)",
                PrezziPoolDex.SenzaPrezzo(PrezziPoolDex.Analizza(TOKEN, RETE, ISTANTE)));
    }

    @Test
    void ilPrezzoDellaQuotazioneNonRientraNellaFonte() {
        PoolV2Usd();
        List<PrezziPoolDex.EsitoScarico> rientri = new ArrayList<>();
        //il prezzo della moneta di quotazione passa dal programma: se tornasse qui, non deve interrogare di nuovo le pool
        PrezziPoolDex.PrezziQuotazione = (q, rete, istante) -> {
            rientri.add(PrezziPoolDex.ScaricaIstante(istante, q.address(), rete, true));
            return BigDecimal.ONE;
        };
        PrezziPoolDex.Analizza(TOKEN, RETE, ISTANTE);
        assertFalse(rientri.isEmpty());
        assertTrue(rientri.stream().allMatch(e -> e == PrezziPoolDex.EsitoScarico.NON_ESEGUITO), rientri.toString());
    }

    @Test
    void decodificaAggregate3_ancheLeRispostePiuLunghe() {
        String parola = P(7), lunga = P(1) + P(2) + P(3);
        String risposta = "0x" + P(32) + P(3)
                + P(96) + P(96 + 128) + P(96 + 128 + 96)
                + P(1) + P(64) + P(32) + parola
                + P(0) + P(64) + P(0)
                + P(1) + P(64) + P(96) + lunga;
        List<String> v = PrezziPoolDex.DecodificaAggregate3(risposta);
        assertEquals(List.of(parola), v.subList(0, 1));
        assertNull(v.get(1));
        assertEquals(lunga, v.get(2));
    }

    @Test
    void descrizioneDelLivelloDiCommissione() {
        PrezziPoolDex.Dex v3 = new PrezziPoolDex.Dex("X", PrezziPoolDex.Tipo.V3, FACTORY_V3, List.of(3000));
        assertEquals("V3 0,3%", new PrezziPoolDex.Candidata(v3, 3000, null, null).Descrizione());
        assertEquals("V3 0,01%", new PrezziPoolDex.Candidata(v3, 100, null, null).Descrizione());
    }

    // ------------------------------------------------------------------------------------------ configurazione distribuita

    @Test
    void configurazioneDistribuita_ogniVoceLettaEOgniReteConosciuta() throws Exception {
        String testo = Files.readString(Path.of("config/varie/PoolDex.json"), StandardCharsets.UTF_8);
        Map<String, PrezziPoolDex.ConfigRete> c = PrezziPoolDex.Interpreta(testo, "PoolDex");
        assertNotNull(c);
        //nessuna voce scartata in silenzio: tipo sconosciuto, indirizzo sbagliato, livelli mancanti
        com.google.gson.JsonArray reti = com.google.gson.JsonParser.parseString(testo).getAsJsonObject().getAsJsonArray("reti");
        assertEquals(reti.size(), c.size());
        Reti.Dati noti = Reti.Interpreta(Files.readString(Path.of("config/varie/Reti.json"), StandardCharsets.UTF_8), "Reti");
        for (com.google.gson.JsonElement e : reti) {
            com.google.gson.JsonObject r = e.getAsJsonObject();
            String id = r.get("rete").getAsString();
            PrezziPoolDex.ConfigRete cr = c.get(id);
            assertEquals(r.getAsJsonArray("dex").size(), cr.dex().size(), id);
            assertEquals(r.getAsJsonArray("quotazione").size(), cr.quotazioni().size(), id);
            Reti.Rete rete = noti.perId().get(id);
            assertNotNull(rete, "rete sconosciuta in Reti.json: " + id);
            assertTrue(!rete.nodiStorico().isEmpty() || rete.nodoPubblico() != null, "rete senza nodi: " + id);
        }
    }

    @Test
    void configurazione_vociSconosciuteSaltate() {
        String testo = """
                {"reti": [{"rete": "x", "quotazione": [{"simbolo": "Q", "address": "0x%s"}],
                  "dex": [{"nome": "a", "tipo": "v4", "factory": "0x%s"}, {"nome": "b", "tipo": "v3", "factory": "0x%s"},
                          {"nome": "c", "tipo": "v2", "factory": "0x%s"}]}]}
                """.formatted("11".repeat(20), "22".repeat(20), "33".repeat(20), "44".repeat(20));
        Map<String, PrezziPoolDex.ConfigRete> c = PrezziPoolDex.Interpreta(testo, "prova");
        //v4 sconosciuto e v3 senza livelli di commissione si saltano, la rete resta con il v2
        assertEquals(1, c.get("X").dex().size());
        assertEquals(PrezziPoolDex.Tipo.V2, c.get("X").dex().get(0).tipo());
        assertNull(PrezziPoolDex.Interpreta("non json", "prova"));
    }
}
