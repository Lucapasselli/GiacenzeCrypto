package com.giacenzecrypto.giacenze_crypto;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link PosizioniLiquidita#Classifica}: transazioni Uniswap V3 classificate con gli eventi delle ricevute (decisioni D-P4, D-P5,
 * D-P9 del 06/12/2026), annullamento compreso. Ricevute costruite a mano sulle forme viste nei dati veri, indirizzi inventati.
 */
class PosizioniLiquiditaEventiTest {

    private static final String MANAGER = "0x1111111111111111111111111111111111111111";
    private static final String POOL = "0x2222222222222222222222222222222222222222";
    private static final String WALLET = "0x3333333333333333333333333333333333333333 (ARB)";
    private static final String NFT = "#77 (ARB:" + MANAGER + ")";

    private AaveInteressi.Fonte fontePrima;
    private Supplier<Set<String>> anniPrima;
    private final Map<String, JsonObject> Ricevute = new HashMap<>();

    @BeforeEach
    void fonteFinta() {
        fontePrima = PosizioniLiquidita.Fonte;
        anniPrima = AaveAutomatico.AnniConDefinitiva;
        AaveAutomatico.AnniConDefinitiva = () -> Set.of();
        PosizioniLiquidita.Fonte = new AaveInteressi.Fonte() {
            @Override
            public JsonObject Ricevuta(String rete, String hash) {
                return Ricevute.get(hash);
            }

            @Override
            public int Decimali(String rete, String indirizzo) {
                return 18;
            }
        };
    }

    @AfterEach
    void rimetti() {
        PosizioniLiquidita.Fonte = fontePrima;
        AaveAutomatico.AnniConDefinitiva = anniPrima;
    }

    // ---------------------------------------------------------------- costruzione

    private static String hex(BigInteger b) {
        return String.format("%64s", b.toString(16)).replace(' ', '0');
    }

    private static JsonObject log(String topic, long tokenId, BigInteger... dati) {
        JsonObject l = new JsonObject();
        l.addProperty("address", MANAGER);
        JsonArray t = new JsonArray();
        t.add(topic);
        t.add("0x" + hex(BigInteger.valueOf(tokenId)));
        l.add("topics", t);
        StringBuilder d = new StringBuilder("0x");
        for (BigInteger b : dati) d.append(hex(b));
        l.addProperty("data", d.toString());
        return l;
    }

    private void ricevuta(String hash, JsonObject... logs) {
        JsonObject r = new JsonObject();
        JsonArray a = new JsonArray();
        for (JsonObject l : logs) a.add(l);
        r.add("logs", a);
        Ricevute.put(hash, r);
    }

    private static BigInteger b(String s) {
        return new BigInteger(s);
    }

    private static String[] riga(String id, String hash, String metodo, String monetaU, String tipoU, String qtaU, String nomeU,
            String monetaE, String tipoE, String qtaE, String nomeE, String valore) {
        String[] v = new String[Importazioni.ColonneTabella];
        v[0] = id;
        v[1] = id.substring(0, 4) + "-" + id.substring(4, 6) + "-" + id.substring(6, 8) + " " + id.substring(8, 10) + ":" + id.substring(10, 12);
        v[2] = "1 di 1";
        v[3] = WALLET;
        v[4] = "Wallet";
        v[5] = monetaU.isEmpty() ? "DEPOSITO CRYPTO" : monetaE.isEmpty() ? "PRELIEVO CRYPTO" : "ACQUISTO NFT";
        v[7] = metodo;
        v[8] = monetaU; v[9] = tipoU; v[10] = qtaU; v[25] = nomeU;
        v[11] = monetaE; v[12] = tipoE; v[13] = qtaE; v[27] = nomeE;
        v[15] = valore;
        v[24] = hash;
        v[30] = POOL;
        v[34] = "ARB";
        Importazioni.RiempiVuotiArray(v);
        return v;
    }

    private static String[] deposito(String id, String hash, String metodo, String moneta, String qta, String valore) {
        return riga(id, hash, metodo, "", "", "", "", moneta, "Crypto", qta, moneta, valore);
    }

    private static String[] prelievo(String id, String hash, String metodo, String moneta, String qta, String valore) {
        return riga(id, hash, metodo, moneta, "Crypto", qta, moneta, "", "", "", "", valore);
    }

    private TreeMap<String, String[]> archivio(String[]... righe) {
        TreeMap<String, String[]> m = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (String[] v : righe) m.put(v[0], v);
        return m;
    }

    /** Apertura come la scrive l'importazione: due SC token → frazioni dell'NFT. */
    private String[][] apertura() {
        String[] a1 = riga("20260101100000_W_001_001_SC", "0xh1", "mint", "WETH", "Crypto", "-0.1", "WETH", NFT, "NFT", "0.5",
                "Uniswap V3 Positions NFT-V1", "250.00");
        String[] a2 = riga("20260101100000_W_002_001_SC", "0xh1", "mint", "USDC", "Crypto", "-250", "USDC", NFT, "NFT", "0.5",
                "Uniswap V3 Positions NFT-V1", "250.00");
        ricevuta("0xh1", log(PosizioniLiquidita.TOPIC_INCREASE, 77, b("1000"), b("100000000000000000"), b("250000000")));
        return new String[][]{a1, a2};
    }

    private PosizioniLiquidita.Esito passa(TreeMap<String, String[]> m) {
        var cand = PosizioniLiquidita.Candidate(new ArrayList<>(m.keySet()), m);
        var ric = PosizioniLiquidita.LeggiRicevute(cand, null);
        var es = PosizioniLiquidita.Classifica(cand, ric, m, new Principale_DepositiPrelievi.Esito());
        PosizioniLiquidita.RicalcolaQuantita(m.values());
        return es;
    }

    private static List<String[]> conCampo5(Map<String, String[]> m, String campo5) {
        List<String[]> r = new ArrayList<>();
        for (String[] v : m.values()) if (campo5.equals(v[5])) r.add(v);
        return r;
    }

    // ---------------------------------------------------------------- casi

    @Test
    void raccoltaDiCommissioni_diventaReward() {
        String[][] a = apertura();
        //collect anche via multicall (pool con ETH): decide l'evento, non il metodo
        String[] c1 = deposito("20260201100000_W_001_001_DC", "0xh2", "multicall", "WETH", "0.001", "2.50");
        String[] c2 = deposito("20260201100000_W_002_001_DC", "0xh2", "multicall", "USDC", "3", "2.80");
        ricevuta("0xh2", log(PosizioniLiquidita.TOPIC_COLLECT, 77, b("0"), b("1000000000000000"), b("3000000")));
        TreeMap<String, String[]> m = archivio(a[0], a[1], c1, c2);

        PosizioniLiquidita.Esito es = passa(m);

        assertEquals(2, es.Transazioni, "apertura (liquidità iniziale) e raccolta");
        assertEquals("1000", Derivati.Dati(a[0]).get(PosizioniLiquidita.CHIAVE_DELTA_L));
        List<String[]> rew = conCampo5(m, PosizioniLiquidita.CAMPO5_REWARD);
        assertEquals(2, rew.size());
        for (String[] r : rew) assertEquals(PosizioniLiquidita.CAMPO18_REWARD, r[18]);
        assertTrue(Funzioni.OpzioneReward(PosizioniLiquidita.CAMPO5_REWARD).equals("PDD_Reward"));
    }

    @Test
    void ritiroCompletoConCommissioni_scambioDellNftEReward_conUnaUnitaMinimaInMeno() {
        String[][] a = apertura();
        //Raccolti 0,1003 WETH e 251,000001 USDC, di cui capitale 0,1 e 250; di USDC arriva un'unità minima in meno (come nei dati veri)
        String[] d1 = deposito("20260301100000_W_001_001_DC", "0xh3", "multicall", "WETH", "0.1003", "300.90");
        String[] d2 = deposito("20260301100000_W_002_001_DC", "0xh3", "multicall", "USDC", "251", "232.00");
        ricevuta("0xh3",
                log(PosizioniLiquidita.TOPIC_DECREASE, 77, b("1000"), b("100000000000000000"), b("250000000")),
                log(PosizioniLiquidita.TOPIC_COLLECT, 77, b("0"), b("100300000000000000"), b("251000001")));
        TreeMap<String, String[]> m = archivio(a[0], a[1], d1, d2);

        passa(m);

        List<String[]> rit = conCampo5(m, PosizioniLiquidita.CAMPO5_RITIRO);
        assertEquals(2, rit.size());
        BigDecimal nft = BigDecimal.ZERO;
        Map<String, String> capitale = new HashMap<>();
        for (String[] r : rit) {
            nft = nft.add(new BigDecimal(r[10]));
            capitale.put(r[11], r[13]);
        }
        assertEquals(0, nft.compareTo(BigDecimal.ONE.negate()), "ritiro di tutta la liquidità: esce 1 NFT");
        assertEquals(0, new BigDecimal(capitale.get("WETH")).compareTo(new BigDecimal("0.1")));
        assertEquals(0, new BigDecimal(capitale.get("USDC")).compareTo(new BigDecimal("250")));
        Map<String, String> fee = new HashMap<>();
        for (String[] r : conCampo5(m, PosizioniLiquidita.CAMPO5_REWARD)) fee.put(r[11], r[13]);
        assertEquals(0, new BigDecimal(fee.get("WETH")).compareTo(new BigDecimal("0.0003")));
        assertEquals(0, new BigDecimal(fee.get("USDC")).compareTo(new BigDecimal("1")));
    }

    @Test
    void riusoDelloStessoNftDopoIlRitiroDiTutto_riapreLaPosizione() {
        String[][] a = apertura();
        //Ritiro di tutta la liquidità, senza commissioni
        String[] d1 = deposito("20260301100000_W_001_001_DC", "0xh3", "multicall", "WETH", "0.1", "300.00");
        String[] d2 = deposito("20260301100000_W_002_001_DC", "0xh3", "multicall", "USDC", "250", "231.00");
        ricevuta("0xh3",
                log(PosizioniLiquidita.TOPIC_DECREASE, 77, b("1000"), b("100000000000000000"), b("250000000")),
                log(PosizioniLiquidita.TOPIC_COLLECT, 77, b("0"), b("100000000000000000"), b("250000000")));
        //Un mese dopo si rimette liquidità nello stesso NFT (stessa pool, stesso intervallo)
        String[] p1 = prelievo("20260401100000_W_001_001_PC", "0xh4", "increaseLiquidity", "WETH", "-0.04", "100.00");
        String[] p2 = prelievo("20260401100000_W_002_001_PC", "0xh4", "increaseLiquidity", "USDC", "-100", "92.00");
        ricevuta("0xh4", log(PosizioniLiquidita.TOPIC_INCREASE, 77, b("400"), b("40000000000000000"), b("100000000")));
        TreeMap<String, String[]> m = archivio(a[0], a[1], d1, d2, p1, p2);

        passa(m);

        BigDecimal ritirato = BigDecimal.ZERO, versato = BigDecimal.ZERO;
        for (String[] v : conCampo5(m, PosizioniLiquidita.CAMPO5_RITIRO)) ritirato = ritirato.add(new BigDecimal(v[10]));
        List<String[]> ver = conCampo5(m, PosizioniLiquidita.CAMPO5_VERSAMENTO);
        for (String[] v : ver) versato = versato.add(new BigDecimal(v[13]));
        assertEquals(0, ritirato.compareTo(BigDecimal.ONE.negate()), "il ritiro di tutto fa uscire l'NFT");
        assertEquals(2, ver.size(), "l'aggiunta sull'NFT svuotato si classifica");
        assertEquals(0, versato.compareTo(BigDecimal.ONE), "riapertura: l'NFT rientra intero, non a quantità zero");
    }

    @Test
    void aggiuntaERitiroParziale_quantitaDallaLiquidita() {
        String[][] a = apertura();
        //Aggiunta: L 1000 -> 1500
        String[] p1 = prelievo("20260201100000_W_001_001_PC", "0xh4", "increaseLiquidity", "WETH", "-0.05", "125.00");
        String[] p2 = prelievo("20260201100000_W_002_001_PC", "0xh4", "increaseLiquidity", "USDC", "-125", "125.00");
        ricevuta("0xh4", log(PosizioniLiquidita.TOPIC_INCREASE, 77, b("500"), b("50000000000000000"), b("125000000")));
        //Ritiro di metà: L 1500 -> 750, senza commissioni
        String[] d1 = deposito("20260301100000_W_001_001_DC", "0xh5", "multicall", "WETH", "0.075", "200.00");
        String[] d2 = deposito("20260301100000_W_002_001_DC", "0xh5", "multicall", "USDC", "187.5", "170.00");
        ricevuta("0xh5",
                log(PosizioniLiquidita.TOPIC_DECREASE, 77, b("750"), b("75000000000000000"), b("187500000")),
                log(PosizioniLiquidita.TOPIC_COLLECT, 77, b("0"), b("75000000000000000"), b("187500000")));
        TreeMap<String, String[]> m = archivio(a[0], a[1], p1, p2, d1, d2);

        passa(m);

        //NFT sempre 1 (D-P5-bis). Quote della posizione: l'aggiunta porta 1 x 500/1000 = 0,5, il ritiro toglie 1,5 x 750/1500 = 0,75
        BigDecimal aggiunte = BigDecimal.ZERO;
        for (String[] v : conCampo5(m, PosizioniLiquidita.CAMPO5_VERSAMENTO)) {
            assertEquals("0", v[13]);
            aggiunte = aggiunte.add(new BigDecimal(Derivati.Dati(v).get(PosizioniLiquidita.CHIAVE_QUOTE)));
        }
        assertEquals(0, aggiunte.compareTo(new BigDecimal("0.5")), "quote dell'aggiunta dalla liquidità");
        assertEquals("eventi", Derivati.Dati(conCampo5(m, PosizioniLiquidita.CAMPO5_VERSAMENTO).get(0)).get(PosizioniLiquidita.CHIAVE_QUOTE_DA));
        List<String[]> rit = conCampo5(m, PosizioniLiquidita.CAMPO5_RITIRO);
        assertEquals(2, rit.size());
        for (String[] v : rit) assertEquals("-0", v[10]);
        //Le 0,75 quote divise per valore (200 e 170). La classificazione scrive la riga degli USDC prima (OrdinaGambe)
        String[] eth = rit.stream().filter(v -> "WETH".equals(v[11])).findFirst().orElseThrow();
        String[] usdc = rit.stream().filter(v -> "USDC".equals(v[11])).findFirst().orElseThrow();
        assertTrue(String.CASE_INSENSITIVE_ORDER.compare(usdc[0], eth[0]) < 0, "in uscita la stablecoin viene prima");
        BigDecimal r1 = new BigDecimal(Derivati.Dati(eth).get(PosizioniLiquidita.CHIAVE_QUOTE));
        BigDecimal r2 = new BigDecimal(Derivati.Dati(usdc).get(PosizioniLiquidita.CHIAVE_QUOTE));
        assertEquals(0, r1.add(r2).compareTo(new BigDecimal("0.75")), "escono metà delle quote");
        assertEquals(0, r1.setScale(12, java.math.RoundingMode.HALF_UP).compareTo(new BigDecimal("0.405405405405")), "0,75 x 200/370");
        assertTrue(conCampo5(m, PosizioniLiquidita.CAMPO5_REWARD).isEmpty());
    }

    @Test
    void annullamento_rimetteLeRigheDellImportazione() {
        String[][] a = apertura();
        String[] d1 = deposito("20260301100000_W_001_001_DC", "0xh3", "multicall", "WETH", "0.1003", "300.90");
        String[] d2 = deposito("20260301100000_W_002_001_DC", "0xh3", "multicall", "USDC", "251", "232.00");
        ricevuta("0xh3",
                log(PosizioniLiquidita.TOPIC_DECREASE, 77, b("1000"), b("100000000000000000"), b("250000000")),
                log(PosizioniLiquidita.TOPIC_COLLECT, 77, b("0"), b("100300000000000000"), b("251000000")));
        TreeMap<String, String[]> m = archivio(a[0], a[1], d1, d2);
        String d1Prima = String.join(";", d1), d2Prima = String.join(";", d2);
        passa(m);
        String[] nuova = conCampo5(m, PosizioniLiquidita.CAMPO5_RITIRO).get(0);
        assertNotNull(PosizioniLiquidita.Gruppo(nuova, m));
        String[] reward = conCampo5(m, PosizioniLiquidita.CAMPO5_REWARD).get(0);
        assertTrue(PosizioniLiquidita.RigaNuova(reward, m) || PosizioniLiquidita.RigaNuova(nuova, m));

        List<String> parti = new ArrayList<>(List.of(nuova[0]));
        parti.addAll(List.of(nuova[20].split(",")));
        assertNotNull(PosizioniLiquidita.Ripristina(parti.toArray(new String[0]), nuova[0], m));

        assertTrue(conCampo5(m, PosizioniLiquidita.CAMPO5_RITIRO).isEmpty());
        assertTrue(conCampo5(m, PosizioniLiquidita.CAMPO5_REWARD).isEmpty());
        assertEquals(d1Prima, String.join(";", m.get(d1[0])));
        assertEquals(d2Prima, String.join(";", m.get(d2[0])));
    }

    @Test
    void annullamentoDopoIlRiordinoDelleGambe_rimetteLeRigheDellImportazione() {
        //La classificazione scrive le righe già nell'ordine delle gambe (OrdinaGambe): in uscita gli USDC vanno prima dell'ETH,
        //quindi le righe del ritiro cambiano ID. L'annullamento deve trovare lo stesso il gruppo e rimettere le righe dell'importazione
        String[][] a = apertura();
        String[] d1 = deposito("20260301100000_W_001_001_DC", "0xh3", "multicall", "WETH", "0.1003", "300.90");
        String[] d2 = deposito("20260301100000_W_002_001_DC", "0xh3", "multicall", "USDC", "251", "232.00");
        ricevuta("0xh3",
                log(PosizioniLiquidita.TOPIC_DECREASE, 77, b("1000"), b("100000000000000000"), b("250000000")),
                log(PosizioniLiquidita.TOPIC_COLLECT, 77, b("0"), b("100300000000000000"), b("251000000")));
        TreeMap<String, String[]> m = archivio(a[0], a[1], d1, d2);
        String d1Prima = String.join(";", d1), d2Prima = String.join(";", d2);
        passa(m);

        List<String[]> ritiri = conCampo5(m, PosizioniLiquidita.CAMPO5_RITIRO);
        assertEquals("USDC", m.get(ritiri.stream().map(v -> v[0]).sorted(String.CASE_INSENSITIVE_ORDER).findFirst().get())[11],
                "in uscita la stablecoin viene prima");
        for (String[] r : ritiri) assertNotNull(PosizioniLiquidita.Gruppo(r, m), "ogni riga del ritiro trova ancora il suo gruppo");
        assertEquals(0, PosizioniLiquidita.OrdinaGambe(m, m.keySet()), "già nell'ordine delle gambe");

        String[] nuova = ritiri.get(ritiri.size() - 1);
        List<String> parti = new ArrayList<>(List.of(nuova[0]));
        parti.addAll(List.of(nuova[20].split(",")));
        assertNotNull(PosizioniLiquidita.Ripristina(parti.toArray(new String[0]), nuova[0], m));

        assertTrue(conCampo5(m, PosizioniLiquidita.CAMPO5_RITIRO).isEmpty());
        assertTrue(conCampo5(m, PosizioniLiquidita.CAMPO5_REWARD).isEmpty());
        assertEquals(d1Prima, String.join(";", m.get(d1[0])));
        assertEquals(d2Prima, String.join(";", m.get(d2[0])));
        assertEquals(4, m.size(), "le due righe dell'apertura e i due depositi, niente di più");
    }

    @Test
    void ritiroImportatoOra_suPosizioneApertaConUnaVersionePrecedente() {
        //L'apertura è già in archivio senza liquidità; all'importazione arrivano solo le righe del ritiro
        String[][] a = apertura();
        String[] d1 = deposito("20260301100000_W_001_001_DC", "0xh3", "multicall", "WETH", "0.1", "300.00");
        String[] d2 = deposito("20260301100000_W_002_001_DC", "0xh3", "multicall", "USDC", "250", "230.00");
        ricevuta("0xh3",
                log(PosizioniLiquidita.TOPIC_DECREASE, 77, b("1000"), b("100000000000000000"), b("250000000")),
                log(PosizioniLiquidita.TOPIC_COLLECT, 77, b("0"), b("100000000000000000"), b("250000000")));
        TreeMap<String, String[]> m = archivio(a[0], a[1], d1, d2);

        var cand = PosizioniLiquidita.Candidate(List.of(d1[0], d2[0]), m);
        PosizioniLiquidita.Classifica(cand, PosizioniLiquidita.LeggiRicevute(cand, null), m, new Principale_DepositiPrelievi.Esito());

        assertEquals("1000", Derivati.Dati(a[0]).get(PosizioniLiquidita.CHIAVE_DELTA_L), "l'apertura prende la liquidità");
        assertEquals(2, conCampo5(m, PosizioniLiquidita.CAMPO5_RITIRO).size());
    }

    @Test
    void transazioneSenzaEventiDellePosizioni_siSegnaENonSiRilegge() {
        String[][] a = apertura();
        //Un multicall qualunque (non di Uniswap) dello stesso wallet: la ricevuta non ha eventi della posizione
        String[] x = deposito("20260401100000_W_001_001_DC", "0xh7", "multicall", "ARB", "5", "4.00");
        x[30] = "0x4444444444444444444444444444444444444444";
        ricevuta("0xh7");
        TreeMap<String, String[]> m = archivio(a[0], a[1], x);
        PosizioniLiquidita.Esito es = passa(m);
        assertEquals(1, es.SenzaEventi);
        assertEquals("1", Derivati.Dati(x).get(PosizioniLiquidita.CHIAVE_SENZA_EVENTI));
        assertEquals("DEPOSITO CRYPTO", x[5]);

        var cand = PosizioniLiquidita.Candidate(new ArrayList<>(m.keySet()), m);
        assertTrue(cand.isEmpty(), "niente da rileggere");
    }

    @Test
    void senzaRicevuta_oAnnoDichiarato_oDepositoCheNonCorrisponde_restaTuttoComE() {
        String[][] a = apertura();
        String[] d1 = deposito("20260301100000_W_001_001_DC", "0xh9", "multicall", "WETH", "0.5", "1000.00");
        TreeMap<String, String[]> m = archivio(a[0], a[1], d1);
        //Nessuna ricevuta per 0xh9
        passa(m);
        assertEquals("DEPOSITO CRYPTO", m.get(d1[0])[5]);

        //Quantità che non è nessuno dei due token raccolti
        ricevuta("0xh9",
                log(PosizioniLiquidita.TOPIC_DECREASE, 77, b("1000"), b("100000000000000000"), b("250000000")),
                log(PosizioniLiquidita.TOPIC_COLLECT, 77, b("0"), b("100300000000000000"), b("251000000")));
        passa(m);
        assertEquals("DEPOSITO CRYPTO", m.get(d1[0])[5]);

        //Anno con una dichiarazione definitiva
        String[] d2 = deposito("20260301100000_W_001_001_DC", "0xh9", "multicall", "WETH", "0.1003", "300.90");
        m.put(d2[0], d2);
        AaveAutomatico.AnniConDefinitiva = () -> Set.of("2026");
        PosizioniLiquidita.Esito es = passa(m);
        assertEquals("DEPOSITO CRYPTO", m.get(d2[0])[5]);
        assertTrue(es.InAnniDichiarati > 0);
    }
}
