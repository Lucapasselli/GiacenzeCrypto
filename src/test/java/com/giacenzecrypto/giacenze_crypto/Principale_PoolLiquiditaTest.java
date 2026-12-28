package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/**
 * La sezione «Pool di liquidità» di Analisi Crypto ({@link Principale_PoolLiquidita}, {@link TokenPool}) su righe inventate:
 * riconoscimento dei token, posizioni NFT, LP e pool interne, valori, confronto col tenere e problemi. Informativa: nessun motore.
 */
class Principale_PoolLiquiditaTest {

    private static final String W = "0x1111111111111111111111111111111111111111";
    private static final String NFT = "#123 (ARB:0x2222222222222222222222222222222222222222)";
    private static final String NOME_NFT = "Uniswap V3 Positions NFT-V1";
    private static final String LP = "TEST-LP (0x3333333333333333333333333333333333333333)";
    private static final String LP_ADDR = "0x3333333333333333333333333333333333333333";
    private static final String POOL = "0x4444444444444444444444444444444444444444";

    private static TokenPool.Regole Regole() throws Exception {
        return TokenPool.Interpreta(Files.readString(Path.of("config/varie/TokenPool.json")), "TokenPool");
    }

    private static TokenPool.Riconoscitore R() throws Exception {
        return new TokenPool.Riconoscitore(Map.of(), Regole());
    }

    /** Una riga DeFi su ARB: ID con l'hash, data dall'ID. */
    private static String[] Riga(String ist, String hash, String n, String cat) {
        String[] v = new String[48];
        Arrays.fill(v, "");
        v[0] = ist + "_BC.ARB." + W + "." + hash + "_" + n + "_1_" + cat;
        v[1] = ist.substring(0, 4) + "-" + ist.substring(4, 6) + "-" + ist.substring(6, 8) + " " + ist.substring(8, 10) + ":" + ist.substring(10, 12);
        v[3] = "Wallet ARB";
        v[4] = W;
        v[24] = hash;
        v[32] = "SI";
        v[34] = "ARB";
        return v;
    }

    private static String[] Scambio(String ist, String hash, String n, String mu, String tu, String qu, String au, String nu,
            String me, String te, String qe, String ae, String ne, String valore) {
        String[] v = Riga(ist, hash, n, "SC");
        v[5] = "SCAMBIO CRYPTO";
        v[8] = mu; v[9] = tu; v[10] = qu; v[26] = au; v[25] = nu;
        v[11] = me; v[12] = te; v[13] = qe; v[28] = ae; v[27] = ne;
        v[15] = valore;
        v[30] = POOL;
        return v;
    }

    private static String[] Gas(String ist, String hash, String valore) {
        String[] v = Riga(ist, hash, "9", "CM");
        v[5] = "COMMISSIONI";
        v[8] = "ETH"; v[9] = "Crypto"; v[10] = "-0.001";
        v[15] = valore;
        return v;
    }

    private static Principale_PoolLiquidita.Quadro Calcola(List<String[]> righe) throws Exception {
        return Principale_PoolLiquidita.Calcola(righe, v -> "Wallet 01", R());
    }

    // ------------------------------------------------------------------------------------------------------ riconoscimento

    @Test
    void leRegoleRiconosconoLPEVaultMaNonINomiSimiliNeGliAToken() throws Exception {
        TokenPool.Regole r = Regole();
        assertTrue(TokenPool.Riconosci("TEST-LP", "Meerkat LPs", "Crypto", "0xabc", "CRO", Map.of(), r).pool());
        assertTrue(TokenPool.Riconosci("mooTestA-B", "Moo Test A-B", "Crypto", "0xabc", "BASE", Map.of(), r).pool());
        assertTrue(TokenPool.Riconosci("vAMM-A/B", "", "Crypto", "", "BASE", Map.of(), r).pool(), "simbolo vAMM- anche senza nome");
        assertTrue(TokenPool.Riconosci(LP, "", "Crypto", "", "", Map.of(), r).pool(), "-LP con l'indirizzo fra parentesi");
        assertFalse(TokenPool.Riconosci("MAKERS", "Moon Makers OG", "Crypto", "0xabc", "CRO", Map.of(), r).pool(), "Moon non è Moo + spazio");
        assertFalse(TokenPool.Riconosci("aArbUSDC", "Aave Arbitrum USDC LP", "Crypto", "0xabc", "ARB", Map.of(), r).pool(), "gli aToken sono esclusi");
        assertFalse(TokenPool.Riconosci("TEST-LP", "Meerkat LPs", "NFT", "0xabc", "CRO", Map.of(), r).pool(), "solo Crypto");
    }

    @Test
    void laSceltaAManoVinceSulleRegoleEVaPerIndirizzo() throws Exception {
        TokenPool.Regole r = Regole();
        Map<String, String> s = Map.of(TokenPool.Chiave(LP, "", ""), TokenPool.NO, TokenPool.Chiave("MAKERS", "0xABC", "CRO"), TokenPool.SI);
        assertEquals("addr:" + LP_ADDR, TokenPool.Chiave(LP, "", ""), "l'indirizzo fra parentesi nel simbolo");
        assertEquals(TokenPool.Chiave("X", LP_ADDR, "ARB"), TokenPool.Chiave(LP, "", ""), "la rete non entra nella chiave");
        TokenPool.Esito e = TokenPool.Riconosci("TEST-LP", "Meerkat LPs", "Crypto", LP_ADDR, "CRO", s, r);
        assertFalse(e.pool());
        assertTrue(e.aMano());
        assertTrue(TokenPool.Riconosci("MAKERS", "Moon Makers OG", "Crypto", "0xabc", "BSC", s, r).pool());
    }

    // ------------------------------------------------------------------------------------------------------ posizione NFT

    /** Apertura con 1 ETH (2.000 €) e 2.000 USDC, chiusura con 0,8 ETH (2.000 €) e 2.200 USDC, commissioni 0,06 ETH, gas 5 €. */
    private static List<String[]> PosizioneNFT() {
        List<String[]> l = new ArrayList<>();
        l.add(Scambio("20250101100000", "0xa1", "1", "ETH", "Crypto", "-1", "ETH", "Ether", NFT, "NFT", "0.5", "0x2222222222222222222222222222222222222222", NOME_NFT, "2000.00"));
        l.add(Scambio("20250101100000", "0xa1", "2", "USDC", "Crypto", "-2000", "0x5555555555555555555555555555555555555555", "USD Coin", NFT, "NFT", "0.5", "0x2222222222222222222222222222222222222222", NOME_NFT, "2000.00"));
        l.add(Gas("20250101100000", "0xa1", "3.00"));
        String[] c1 = Scambio("20250601120000", "0xb2", "1", NFT, "NFT", "-0.5", "0x2222222222222222222222222222222222222222", NOME_NFT, "ETH", "Crypto", "0.8", "ETH", "Ether", "2000.00");
        String[] c2 = Scambio("20250601120000", "0xb2", "2", NFT, "NFT", "-0.5", "0x2222222222222222222222222222222222222222", NOME_NFT, "USDC", "Crypto", "2200", "0x5555555555555555555555555555555555555555", "USD Coin", "2200.00");
        c1[19] = "10.00";
        c2[19] = "-4.00";
        c1[5] = c2[5] = PosizioniLiquidita.CAMPO5_RITIRO;
        l.add(c1);
        l.add(c2);
        String[] f = Riga("20250601120000", "0xb2", "3", "DC");
        f[5] = PosizioniLiquidita.CAMPO5_REWARD;
        f[11] = "ETH"; f[12] = "Crypto"; f[13] = "0.06"; f[28] = "ETH";
        f[15] = "150.00";
        f[18] = PosizioniLiquidita.CAMPO18_REWARD;
        f[20] = c1[0];
        l.add(f);
        l.add(Gas("20250601120000", "0xb2", "2.00"));
        return l;
    }

    @Test
    void unaPosizioneNFTApertaEChiusaHaVersatoRitiratoCommissioniECostiDiRete() throws Exception {
        Principale_PoolLiquidita.Quadro q = Calcola(PosizioneNFT());
        assertEquals(1, q.Posizioni().size());
        Principale_PoolLiquidita.Posizione p = q.Posizioni().get(0);
        assertEquals(Principale_PoolLiquidita.Tipo.NFT, p.Tipo);
        assertFalse(p.Aperta);
        assertEquals("ETH/USDC", p.Nome);
        assertEquals(0, new BigDecimal("4000").compareTo(p.Versato));
        assertEquals(0, new BigDecimal("4200").compareTo(p.Ritirato));
        assertEquals(0, new BigDecimal("150").compareTo(p.Commissioni));
        assertEquals(0, new BigDecimal("5").compareTo(p.CostiRete));
        assertEquals(0, new BigDecimal("6").compareTo(p.Plusvalenze), "somma dei [19] scritti dal calcolo");
        assertEquals(0, new BigDecimal("345").compareTo(p.Risultato()), "4.200 + 150 - 4.000 - 5");
        //Le due gambe di ogni transazione sono una operazione, più le commissioni
        assertEquals(List.of(Principale_PoolLiquidita.TipoOperazione.APERTURA, Principale_PoolLiquidita.TipoOperazione.CHIUSURA,
                Principale_PoolLiquidita.TipoOperazione.COMMISSIONI), p.Operazioni.stream().map(o -> o.Tipo).toList());
        assertTrue(q.Problemi().isEmpty(), q.Problemi().toString());
    }

    @Test
    void ilConfrontoColTenereAllaChiusuraUsaIPrezziDelleRigheDiChiusura() throws Exception {
        Principale_PoolLiquidita.Posizione p = Calcola(PosizioneNFT()).Posizioni().get(0);
        AtomicInteger Chiamate = new AtomicInteger();
        Principale_PoolLiquidita.Valuta(p, (m, ist) -> {
            Chiamate.incrementAndGet();
            return null;
        }, System.currentTimeMillis());
        assertEquals(0, Chiamate.get(), "ETH e USDC hanno il prezzo nelle righe di chiusura");
        //ETH alla chiusura: 2.000 / 0,8 = 2.500 €
        assertEquals(0, new BigDecimal("4500").compareTo(p.ValoreTenuti), "1 ETH a 2.500 più 2.000 USDC");
        assertEquals(0, new BigDecimal("4200").compareTo(p.ValoreRitiratiFine));
        assertEquals(0, new BigDecimal("-300").compareTo(p.PoolControTenere()));
        assertEquals(0, new BigDecimal("-155").compareTo(p.RispettoAlTenere()), "0,06 ETH di commissioni a 2.500, meno 5 euro di costi di rete");
        assertEquals(0, new BigDecimal("4345").compareTo(p.ValoreConLaPool()), "4.200 + 150 - 5");
    }

    /** B30: una riga senza prezzo conterebbe zero, e il versamento mancante sembrerebbe un guadagno. */
    @Test
    void conUnaRigaSenzaPrezzoIlRisultatoNonSiDice_maIlConfrontoSi() throws Exception {
        List<String[]> l = PosizioneNFT();
        l.get(0)[15] = "0.00";
        l.get(0)[32] = "NO";
        Principale_PoolLiquidita.Quadro q = Calcola(l);
        Principale_PoolLiquidita.Posizione p = q.Posizioni().get(0);
        assertTrue(p.ValoriMancanti);
        assertNull(p.Risultato(), "prima diceva 2.345 invece di 345");
        Principale_PoolLiquidita.Valuta(p, (m, ist) -> null, System.currentTimeMillis());
        assertEquals(0, new BigDecimal("-155").compareTo(p.RispettoAlTenere()), "il confronto usa le quantità, e i prezzi della chiusura ci sono");
        assertEquals(List.of(Principale_PoolLiquidita.Genere.SENZA_PREZZO), q.Problemi().stream().map(Principale_PoolLiquidita.Problema::Genere).toList());
        assertEquals(l.get(0)[0], q.Problemi().get(0).Id());
        assertTrue(p == q.Problemi().get(0).Posizione());
        //un prezzo zero confermato dall'utente è un prezzo
        l.get(0)[32] = "SI";
        assertEquals(0, new BigDecimal("2345").compareTo(Calcola(l).Posizioni().get(0).Risultato()));
    }

    /** B31: il valore del token entrava nel versato o nel ritirato, le monete no, e il confronto sbagliava di tutto l'importo. */
    @Test
    void seIlTokenEntraOEsceDaSoloIlConfrontoColTenereNonSiFa() throws Exception {
        List<String[]> l = new ArrayList<>();
        l.add(Scambio("20230101100000", "0xf1", "1", "CRO", "Crypto", "-100", "CRO", "Cronos", LP, "Crypto", "10", LP_ADDR, "Test LPs", "100.00"));
        String[] u = Riga("20230301100000", "0xf2", "1", "PC");
        u[8] = LP; u[9] = "Crypto"; u[10] = "-10"; u[26] = LP_ADDR; u[25] = "Test LPs"; u[15] = "120.00";
        l.add(u);
        Principale_PoolLiquidita.Quadro q = Calcola(l);
        Principale_PoolLiquidita.Posizione p = q.Posizioni().get(0);
        Principale_PoolLiquidita.Valuta(p, (m, ist) -> new BigDecimal(m.Qta), System.currentTimeMillis());
        assertEquals(0, new BigDecimal("20").compareTo(p.Risultato()));
        assertTrue(p.SenzaContropartita);
        assertNull(p.RispettoAlTenere(), "prima diceva -100");
        assertNull(p.ValoreConLaPool());
        assertEquals(Principale_PoolLiquidita.Genere.USCITA_DA_CLASSIFICARE, q.Problemi().get(0).Genere());
        //un premio nel token della pool non è un versamento: il confronto resta
        l.remove(1);
        String[] r = Riga("20230201100000", "0xf3", "1", "RW");
        r[5] = "STAKING REWARD"; r[11] = LP; r[12] = "Crypto"; r[13] = "1"; r[28] = LP_ADDR; r[27] = "Test LPs"; r[15] = "11.00";
        l.add(r);
        l.add(Scambio("20230401100000", "0xf4", "1", LP, "Crypto", "-11", LP_ADDR, "Test LPs", "CRO", "Crypto", "125", "CRO", "Cronos", "125.00"));
        p = Calcola(l).Posizioni().get(0);
        Principale_PoolLiquidita.Valuta(p, (m, ist) -> null, System.currentTimeMillis());
        assertFalse(p.SenzaContropartita);
        assertEquals(0, new BigDecimal("25").compareTo(p.RispettoAlTenere()));
    }

    /** B32: con un solo ritiro la differenza fra i due guadagni e il confronto sono lo stesso numero (l'esempio dato all'utente il 26/12/2026). */
    @Test
    void ilConfrontoColTenereToglieICostiDiRete_comeIlRisultato() throws Exception {
        List<String[]> l = new ArrayList<>();
        l.add(Scambio("20250101100000", "0xa1", "1", "ETH", "Crypto", "-1", "ETH", "Ether", NFT, "NFT", "0.5", "0x2222222222222222222222222222222222222222", NOME_NFT, "2000.00"));
        l.add(Scambio("20250101100000", "0xa1", "2", "USDC", "Crypto", "-2000", "0x55", "USD Coin", NFT, "NFT", "0.5", "0x2222222222222222222222222222222222222222", NOME_NFT, "2000.00"));
        l.add(Gas("20250101100000", "0xa1", "25.00"));
        l.add(Scambio("20250601120000", "0xb2", "1", NFT, "NFT", "-0.5", "0x2222222222222222222222222222222222222222", NOME_NFT, "ETH", "Crypto", "0.9", "ETH", "Ether", "2250.00"));
        l.add(Scambio("20250601120000", "0xb2", "2", NFT, "NFT", "-0.5", "0x2222222222222222222222222222222222222222", NOME_NFT, "USDC", "Crypto", "2230", "0x55", "USD Coin", "2230.00"));
        String[] f = Riga("20250601120000", "0xb2", "3", "DC");
        f[5] = PosizioniLiquidita.CAMPO5_REWARD; f[11] = "USDC"; f[12] = "Crypto"; f[13] = "40"; f[28] = "0x55"; f[15] = "40.00"; f[18] = PosizioniLiquidita.CAMPO18_REWARD;
        l.add(f);
        l.add(Gas("20250601120000", "0xb2", "15.00"));
        Principale_PoolLiquidita.Posizione p = Calcola(l).Posizioni().get(0);
        Principale_PoolLiquidita.Valuta(p, (m, ist) -> null, System.currentTimeMillis());
        assertEquals(0, new BigDecimal("480").compareTo(p.Risultato()));
        BigDecimal tenendo = p.ValoreTenuti.subtract(p.Versato);
        assertEquals(0, new BigDecimal("500").compareTo(tenendo));
        assertEquals(0, new BigDecimal("-20").compareTo(p.RispettoAlTenere()), "prima diceva +20");
        assertEquals(0, p.Risultato().subtract(tenendo).compareTo(p.RispettoAlTenere()));
    }

    @Test
    void unDepositoDaClassificareSullaPoolDiUnaPosizioneApertaEUnProblema() throws Exception {
        List<String[]> l = new ArrayList<>(PosizioneNFT().subList(0, 3));
        String[] d = Riga("20250301100000", "0xc3", "1", "DC");
        d[5] = "DEPOSITO CRYPTO";
        d[11] = "ETH"; d[12] = "Crypto"; d[13] = "0.01";
        d[30] = POOL;
        l.add(d);
        Principale_PoolLiquidita.Quadro q = Calcola(l);
        assertTrue(q.Posizioni().get(0).Aperta);
        assertEquals(1, q.Problemi().size());
        assertFalse(q.Problemi().get(0).Avviso());
        assertEquals(d[0], q.Problemi().get(0).Id());
    }

    @Test
    void commissioniDellaPoolSenzaPosizioneSonoUnAvvisoNonSiAttribuisconoACaso() throws Exception {
        String[] f = Riga("20250601120000", "0xd4", "1", "DC");
        f[5] = PosizioniLiquidita.CAMPO5_REWARD;
        f[11] = "ETH"; f[12] = "Crypto"; f[13] = "0.06";
        f[15] = "150.00";
        Principale_PoolLiquidita.Quadro q = Calcola(List.<String[]>of(f));
        assertTrue(q.Posizioni().isEmpty());
        assertEquals(1, q.Problemi().size());
        assertTrue(q.Problemi().get(0).Avviso());
    }

    // ------------------------------------------------------------------------------------------------------ token LP

    @Test
    void unTokenLPCheVaInFarmETornaResteUnaPosizioneSola() throws Exception {
        List<String[]> l = new ArrayList<>();
        l.add(Scambio("20220101100000", "0xe1", "1", "CRO", "Crypto", "-100", "CRO", "Cronos", LP, "Crypto", "5", LP_ADDR, "Test LPs", "50.00"));
        l.add(Scambio("20220101100000", "0xe1", "2", "USDC", "Crypto", "-50", "0x55", "USD Coin", LP, "Crypto", "5", LP_ADDR, "Test LPs", "50.00"));
        //In farm: trasferimento fra wallet propri, la quantità della posizione non cambia
        String[] pt = Riga("20220102100000", "0xe2", "1", "PC");
        pt[8] = LP; pt[9] = "Crypto"; pt[10] = "-10"; pt[26] = LP_ADDR; pt[25] = "Test LPs";
        pt[18] = "PTW - Trasferimento a Vault/Piattaforma a Rendita";
        l.add(pt);
        String[] dt = Riga("20220201100000", "0xe3", "1", "DC");
        dt[11] = LP; dt[12] = "Crypto"; dt[13] = "10"; dt[28] = LP_ADDR; dt[27] = "Test LPs";
        dt[18] = "DTW - Trasferimento da Vault/Piattaforma a Rendita";
        l.add(dt);
        //Uscita in due righe a mano, senza nome esteso né rete: l'indirizzo è nel simbolo
        String[] u1 = Scambio("20220301100000", "", "1", LP, "Crypto", "-5", LP_ADDR, "", "CRO", "Crypto", "90", "CRO", "", "40.00");
        String[] u2 = Scambio("20220301100000", "", "2", LP, "Crypto", "-5", LP_ADDR, "", "USDC", "Crypto", "45", "0x55", "", "45.00");
        u1[34] = u2[34] = "";
        u1[19] = "-10.00";
        u2[19] = "-5.00";
        l.add(u1);
        l.add(u2);
        Principale_PoolLiquidita.Quadro q = Calcola(l);
        assertEquals(1, q.Posizioni().size(), q.Posizioni().stream().map(x -> x.Nome).toList().toString());
        Principale_PoolLiquidita.Posizione p = q.Posizioni().get(0);
        assertEquals(Principale_PoolLiquidita.Tipo.LP, p.Tipo);
        assertFalse(p.Aperta);
        assertEquals("CRO/USDC (TEST-LP)", p.Nome);
        assertEquals(0, new BigDecimal("100").compareTo(p.Versato));
        assertEquals(0, new BigDecimal("85").compareTo(p.Ritirato));
        assertEquals(0, new BigDecimal("-15").compareTo(p.Plusvalenze));
        assertEquals(0, new BigDecimal("-15").compareTo(p.Risultato()));
        assertEquals(1, q.Token().size(), "una voce sola per il token, anche dalle righe senza nome");
        assertEquals("Test LPs", q.Token().get(0).NomeEsteso());
    }

    @Test
    void unaPosizioneApertaSiValutaConIlPrezzoDiOggiEReentrareDopoLaChiusuraEUnaPosizioneNuova() throws Exception {
        List<String[]> l = new ArrayList<>();
        l.add(Scambio("20230101100000", "0xf1", "1", "CRO", "Crypto", "-100", "CRO", "Cronos", LP, "Crypto", "10", LP_ADDR, "Test LPs", "100.00"));
        l.add(Scambio("20230201100000", "0xf2", "1", LP, "Crypto", "-10", LP_ADDR, "Test LPs", "CRO", "Crypto", "110", "CRO", "Cronos", "110.00"));
        l.add(Scambio("20230301100000", "0xf3", "1", "CRO", "Crypto", "-50", "CRO", "Cronos", LP, "Crypto", "4", LP_ADDR, "Test LPs", "60.00"));
        Principale_PoolLiquidita.Quadro q = Calcola(l);
        assertEquals(2, q.Posizioni().size());
        Principale_PoolLiquidita.Posizione Aperta = q.Posizioni().get(0);
        assertTrue(Aperta.Aperta);
        assertEquals(2, Aperta.Episodio);
        assertNull(Aperta.Risultato(), "senza valore attuale il risultato non c'è");
        Map<String, BigDecimal> Prezzi = new HashMap<>(Map.of("TEST-LP", new BigDecimal("20"), "CRO", new BigDecimal("1.5")));
        Principale_PoolLiquidita.Valuta(Aperta, (m, ist) -> Prezzi.get(TokenPool.SimboloBase(m.Moneta)).multiply(new BigDecimal(m.Qta)), 0L);
        assertEquals(0, new BigDecimal("80").compareTo(Aperta.ValoreAttuale), "4 LP a 20");
        assertEquals(0, new BigDecimal("20").compareTo(Aperta.Risultato()), "80 - 60");
        assertEquals(0, new BigDecimal("75").compareTo(Aperta.ValoreTenuti), "50 CRO a 1,5");
        assertEquals(0, new BigDecimal("5").compareTo(Aperta.PoolControTenere()), "80 - 75");
        //Senza prezzo: n.d., mai zero
        Principale_PoolLiquidita.Valuta(Aperta, (m, ist) -> null, 0L);
        assertNull(Aperta.ValoreAttuale);
        assertNull(Aperta.PoolControTenere());
        assertFalse(Aperta.NotaValutazione.isEmpty());
    }

    // ------------------------------------------------------------------------------------------------------ pool interna

    private static String[] Ti(String ist, String n, boolean entrata, String moneta, String qta, String valore) {
        String[] v = new String[48];
        Arrays.fill(v, "");
        v[0] = ist + "_Binance_" + n + "_1_TI";
        v[1] = ist.substring(0, 4) + "-" + ist.substring(4, 6) + "-" + ist.substring(6, 8) + " " + ist.substring(8, 10) + ":" + ist.substring(10, 12);
        v[3] = "Binance";
        v[4] = "Liquid Swap";
        v[5] = "TRASFERIMENTO INTERNO";
        if (entrata) { v[11] = moneta; v[12] = "Crypto"; v[13] = qta; } else { v[8] = moneta; v[9] = "Crypto"; v[10] = "-" + qta; }
        v[15] = valore;
        v[32] = "SI";
        return v;
    }

    @Test
    void unaPoolInternaVaDalVersamentoAlRitiroDiTuttaLaLiquiditaConLoScambioDellaPool() throws Exception {
        List<String[]> l = new ArrayList<>();
        l.add(Ti("20220901100000", "1", true, "ATOM", "10", "100.00"));
        l.add(Ti("20220901100000", "2", true, "BUSD", "100", "100.00"));
        String[] s = new String[48];
        Arrays.fill(s, "");
        s[0] = "20220906120000_Binance_000_1_SC";
        s[1] = "2022-09-06 12:00";
        s[3] = "Binance";
        s[4] = "Liquid Swap";
        s[5] = "SCAMBIO CRYPTO";
        s[8] = "ATOM"; s[9] = "Crypto"; s[10] = "-1";
        s[11] = "BUSD"; s[12] = "Crypto"; s[13] = "11";
        s[15] = "11.00";
        s[19] = "1.50";
        Derivati.ImpostaDati(s, Map.of(PoolInterne.CHIAVE_RITIRO, PoolInterne.ChiaveRitiro("ATOM/BUSD", "20220906120000")));
        l.add(s);
        String[] r1 = Ti("20220906120000", "1", false, "ATOM", "9", "99.00");
        String[] r2 = Ti("20220906120000", "2", false, "BUSD", "111", "111.00");
        Derivati.ImpostaDati(r1, Map.of(PoolInterne.CHIAVE_SCAMBIO, "si"));
        Derivati.ImpostaDati(r2, Map.of(PoolInterne.CHIAVE_SCAMBIO, "si"));
        l.add(r1);
        l.add(r2);
        Principale_PoolLiquidita.Quadro q = Calcola(l);
        assertEquals(1, q.Posizioni().size());
        Principale_PoolLiquidita.Posizione p = q.Posizioni().get(0);
        assertEquals(Principale_PoolLiquidita.Tipo.INTERNA, p.Tipo);
        assertEquals("ATOM/BUSD", p.Nome);
        assertFalse(p.Aperta, "√(9·111) ≈ 31,6 = tutta la liquidità di √(10·100)");
        assertEquals(0, new BigDecimal("200").compareTo(p.Versato));
        assertEquals(0, new BigDecimal("210").compareTo(p.Ritirato));
        assertEquals(0, new BigDecimal("1.5").compareTo(p.Plusvalenze), "dallo scambio scritto al ritiro");
        assertEquals(3, p.Operazioni.size());
    }

    @Test
    void unaPoolInternaConSoliVersamentiSiVedeAncheSenzaScambiDellaPool() throws Exception {
        List<String[]> l = new ArrayList<>();
        String[] a = Ti("20220901100000", "1", true, "ATOM", "10", "100.00");
        String[] b = Ti("20220901100000", "2", true, "BUSD", "100", "100.00");
        a[7] = b[7] = "Liquid Swap Add/Sell";
        l.add(a);
        l.add(b);
        //Un trasferimento sul sotto-wallet con un'altra causale non è della pool
        String[] x = Ti("20220902100000", "1", true, "BNB", "1", "250.00");
        String[] y = Ti("20220902100000", "2", true, "USDT", "250", "250.00");
        x[7] = y[7] = "Altro";
        l.add(x);
        l.add(y);
        List<Principale_PoolLiquidita.SottoWalletPool> sw = Principale_PoolLiquidita.SottoWalletDa("""
                {"nomeExchange": "Binance", "sottoWalletPool": ["Liquid Swap"],
                 "walletSpecularePerCausale": {"Liquid Swap Add/Sell": "Liquid Swap", "Liquidity Farming Remove": "Liquid Swap", "Earn": "Earn"}}""");
        assertEquals(1, sw.size());
        assertEquals(2, sw.get(0).Causali().size());
        assertTrue(Principale_PoolLiquidita.Calcola(l, v -> "Wallet 01", R()).Posizioni().isEmpty(), "senza configurazione né scambi non si sa che è una pool");
        Principale_PoolLiquidita.Quadro q = Principale_PoolLiquidita.Calcola(l, v -> "Wallet 01", R(), sw);
        assertEquals(1, q.Posizioni().size());
        Principale_PoolLiquidita.Posizione p = q.Posizioni().get(0);
        assertTrue(p.Aperta);
        assertEquals("ATOM/BUSD", p.Nome);
        assertEquals(0, new BigDecimal("200").compareTo(p.Versato));
        //Valore attuale: le monete versate e non ritirate
        Principale_PoolLiquidita.Valuta(p, (m, ist) -> new BigDecimal(m.Qta).multiply(m.Moneta.equals("ATOM") ? new BigDecimal("12") : BigDecimal.ONE), 0L);
        assertEquals(0, new BigDecimal("220").compareTo(p.ValoreAttuale), "10 ATOM a 12 più 100 BUSD");
        assertEquals(0, new BigDecimal("20").compareTo(p.Risultato()));
    }

    @Test
    void ilSimboloPerdeSoloLIndirizzoFraParentesi() {
        assertEquals("MEERKAT-LP", TokenPool.SimboloBase("MEERKAT-LP (0x6666666666666666666666666666666666666666)"));
        assertEquals("GM (ETH-ETH)", TokenPool.SimboloBase("GM (ETH-ETH)"), "il nome di un mercato GMX resta intero");
    }
}
