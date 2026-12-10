package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link PosizioniLiquidita}: riconoscimento degli NFT di posizione, quantità dell'NFT sempre 1 finché la posizione è aperta (decisione
 * D-P5-bis dell'08/12/2026) e quote della posizione per il LIFO di aggiunte, ritiri parziali e chiusure (decisione del 09/12/2026).
 * Dati inventati.
 */
class PosizioniLiquiditaTest {

    private static final String WALLET = "0xwalletprova (ARB)";
    private static final String NFT = "#123 (ARB:0xpositionmanagerprova)";
    private static final String NOME_NFT = "Uniswap V3 Positions NFT-V1";

    /** Riga di uno scambio: {@code qta} negativa in uscita. */
    private static String[] riga(String id, String hash, String monetaU, String nomeU, String tipoU, String qtaU,
            String monetaE, String nomeE, String tipoE, String qtaE, String valore) {
        String[] v = new String[Importazioni.ColonneTabella];
        v[0] = id;
        v[1] = id.substring(0, 4) + "-" + id.substring(4, 6) + "-" + id.substring(6, 8) + " 10:00";
        v[2] = "1 di 1";
        v[3] = WALLET;
        v[4] = "Wallet";
        v[5] = "SCAMBIO CRYPTO";
        v[8] = monetaU; v[9] = tipoU; v[10] = qtaU; v[25] = nomeU;
        v[11] = monetaE; v[12] = tipoE; v[13] = qtaE; v[27] = nomeE;
        v[15] = valore;
        v[24] = hash;
        Importazioni.RiempiVuotiArray(v);
        return v;
    }

    private static String[] versa(String id, String hash, String moneta, String qta, String qtaNft, String valore) {
        return riga(id, hash, moneta, moneta, "Crypto", qta, NFT, NOME_NFT, "NFT", qtaNft, valore);
    }

    private static String[] ritira(String id, String hash, String moneta, String qta, String qtaNft, String valore) {
        return riga(id, hash, NFT, NOME_NFT, "NFT", qtaNft, moneta, moneta, "Crypto", qta, valore);
    }

    private static void dati(String[] v, String... kv) {
        Map<String, String> d = Derivati.Dati(v);
        for (int i = 0; i < kv.length; i += 2) d.put(kv[i], kv[i + 1]);
        Derivati.ImpostaDati(v, d);
    }

    private static BigDecimal n(String s) {
        return new BigDecimal(s);
    }

    @Test
    void ilRestoDellUltimaGambaNonScendeSottoZero() {
        //Tre gambe da 1 e una da 0 si dividono 2: 2/3 arrotondato per eccesso a 18 decimali, tre volte, supera 2 di 10^-18
        List<String[]> entrate = new ArrayList<>();
        String[] qta = {"1", "1", "1", "0"};
        for (int i = 0; i < qta.length; i++) {
            entrate.add(versa("2026010" + (i + 1) + "100000_" + WALLET + "_001_001_SC", "0xh" + i, "TOKA", "-1", qta[i], "10.00"));
        }
        PosizioniLiquidita.Distribuisci(entrate, false, n("2"));
        BigDecimal somma = BigDecimal.ZERO;
        for (String[] v : entrate) {
            assertTrue(n(v[13]).signum() >= 0, "quantità in entrata negativa: " + v[13]);
            somma = somma.add(n(v[13]));
        }
        assertEquals(0, somma.compareTo(n("2")), "la somma resta esatta");
    }

    @Test
    void riconosceOrcaDalSimboloEGliEvmDalNomeDelPositionManager() {
        assertTrue(PosizioniLiquidita.IsNFTPosizione("OWP (MintInventato)", "OWP Mint...ato", "NFT"));
        assertTrue(PosizioniLiquidita.IsNFTPosizione("OWP (MintInventato)", "Orca Whirlpool Position", "NFT"));
        assertTrue(PosizioniLiquidita.IsNFTPosizione("#5 (ARB:0xabc)", "Uniswap V3 Positions NFT-V1", "NFT"));
        assertFalse(PosizioniLiquidita.IsNFTPosizione("#5 (ARB:0xabc)", "Uniswap V3 Positions NFT-V1", "Crypto"));
        assertFalse(PosizioniLiquidita.IsNFTPosizione("#1 (ARB:0xdef)", "ARB AIRDROP", "NFT"));
        assertFalse(PosizioniLiquidita.IsNFTPosizione("OWPX", "Altro", "NFT"));
    }

    @Test
    void aperturaEChiusuraPerIntero_nessunaRigaCambia() {
        //Nella forma che scrive l'importazione: quantità dell'NFT divise per valore, a 20 decimali (numeri inventati)
        List<String[]> m = new ArrayList<>(List.of(
                versa("20260210100000_W_001_001_SC", "0xa", "USDC", "-120", "0.46218487394957983193", "110.00"),
                versa("20260210100000_W_002_001_SC", "0xa", "SOL", "-0.75", "0.53781512605042016807", "128.00"),
                ritira("20260217100000_W_001_001_SC", "0xb", "USDC", "125", "-0.47368421052631578947", "117.00"),
                ritira("20260217100000_W_002_001_SC", "0xb", "SOL", "0.70", "-0.52631578947368421053", "130.00")));
        List<String> prima = new ArrayList<>();
        for (String[] v : m) prima.add(String.join(";", v));

        assertEquals(0, PosizioniLiquidita.RicalcolaQuantita(m));
        for (int i = 0; i < m.size(); i++) assertEquals(prima.get(i), String.join(";", m.get(i)));
    }

    private static String quota(String[] v) {
        return Derivati.Dati(v).get(PosizioniLiquidita.CHIAVE_QUOTE);
    }

    @Test
    void esempioDecisione_aperturaAggiuntaRitiroDellaMetaEChiusura() {
        //Apertura L=100: due gambe, 1 NFT
        String[] a1 = versa("20260101100000_W_001_001_SC", "0x1", "PENDLE", "-10", "0.6", "37.20");
        String[] a2 = versa("20260101100000_W_002_001_SC", "0x1", "USDT0", "-24.8", "0.4", "24.80");
        dati(a1, PosizioniLiquidita.CHIAVE_DELTA_L, "100", PosizioniLiquidita.CHIAVE_L_PRIMA, "0");
        //Aggiunta: L 100 -> 150; l'importazione scrive 1 come segnaposto
        String[] b = versa("20260201100000_W_001_001_SC", "0x2", "USDT0", "-30", "1", "30.00");
        dati(b, PosizioniLiquidita.CHIAVE_DELTA_L, "50", PosizioniLiquidita.CHIAVE_L_PRIMA, "100");
        //Ritiro della metà: L 150 -> 75, due gambe da 30 e 20 euro
        String[] c1 = ritira("20260301100000_W_001_001_SC", "0x3", "PENDLE", "5", "-1", "30.00");
        String[] c2 = ritira("20260301100000_W_002_001_SC", "0x3", "USDT0", "20", "-1", "20.00");
        dati(c1, PosizioniLiquidita.CHIAVE_DELTA_L, "75", PosizioniLiquidita.CHIAVE_L_PRIMA, "150");
        //Chiusura senza ingresso (come una chiusura Orca importata): esce il residuo
        String[] d = ritira("20260401100000_W_001_001_SC", "0x4", "USDT0", "45", "-1", "45.00");
        List<String[]> m = new ArrayList<>(List.of(d, c2, b, a2, c1, a1));   //ordine qualunque: conta l'ID

        PosizioniLiquidita.RicalcolaQuantita(m);

        assertEquals(0, n(a1[13]).add(n(a2[13])).compareTo(BigDecimal.ONE), "apertura: 1 NFT");
        assertNull(quota(a1), "l'apertura ha le quote uguali alla quantità: non si scrivono");
        assertEquals("0", b[13], "aggiunta: la quantità non cambia");
        assertEquals("0.5", quota(b), "aggiunta: 1 quota x ΔL/L = 50/100");
        assertEquals("-0", c1[10], "ritiro parziale: l'NFT resta intero");
        assertEquals("-0", c2[10]);
        //Metà delle 1,5 quote (ΔL/L = 75/150), divise per valore 30 e 20: 0,45 e 0,30
        assertEquals("0.45", quota(c1));
        assertEquals("0.3", quota(c2));
        assertEquals(0, n(d[10]).compareTo(BigDecimal.ONE.negate()), "chiusura: esce l'NFT intero");
        assertEquals("0.75", quota(d), "chiusura: escono le quote che restano");
    }

    @Test
    void ritiroParzialeAManoSenzaAggiunte_laChiusuraPortaLeQuoteCheRestano() {
        String[] a = versa("20260101100000_W_001_001_SC", "0x1", "USDC", "-62", "1", "62.00");
        String[] c = ritira("20260301100000_W_001_001_SC", "0x3", "USDC", "50", "-1", "50.00");
        dati(c, PosizioniLiquidita.CHIAVE_QUOTA, "50");
        String[] d = ritira("20260401100000_W_001_001_SC", "0x4", "USDC", "31", "-1", "31.00");
        List<String[]> m = new ArrayList<>(List.of(a, c, d));

        PosizioniLiquidita.RicalcolaQuantita(m);

        assertEquals("-0", c[10]);
        assertEquals("0.5", quota(c));
        assertEquals(0, n(d[10]).compareTo(BigDecimal.ONE.negate()));
        assertEquals("0.5", quota(d), "esce 1 NFT con la mezza quota che resta");
    }

    @Test
    void annullareUnRitiroRimetteAPostoLeRigheSuccessive() {
        String[] a = versa("20260101100000_W_001_001_SC", "0x1", "USDC", "-62", "1", "62.00");
        String[] b = versa("20260201100000_W_001_001_SC", "0x2", "USDC", "-30", "1", "30.00");
        String[] c = ritira("20260301100000_W_001_001_SC", "0x3", "USDC", "31", "-1", "31.00");
        dati(c, PosizioniLiquidita.CHIAVE_QUOTA, "50");
        String[] d = ritira("20260401100000_W_001_001_SC", "0x4", "USDC", "31", "-1", "31.00");
        List<String[]> m = new ArrayList<>(List.of(a, b, c, d));
        PosizioniLiquidita.RicalcolaQuantita(m);
        //Aggiunta senza eventi né valore prima: stima dal valore versato, 30/62 di quota
        BigDecimal U = n("1.483870967741935483");
        assertEquals(0, n(quota(b)).compareTo(n("0.483870967741935483")));
        assertEquals(0, n(quota(c)).compareTo(n("0.741935483870967741")), "metà delle quote, per difetto");
        assertEquals(0, n(quota(c)).add(n(quota(d))).compareTo(U), "ritiro e chiusura svuotano esattamente");

        //Il ritiro parziale diventa del 100%: chiude, e la riga dopo è l'uscita di una posizione già vuota
        dati(c, PosizioniLiquidita.CHIAVE_QUOTA, "100");
        PosizioniLiquidita.RicalcolaQuantita(m);
        assertEquals(0, n(c[10]).compareTo(BigDecimal.ONE.negate()));
        assertEquals(0, n(quota(c)).compareTo(U));
        assertEquals("-0", d[10]);
        assertNull(quota(d), "la quota scritta prima si toglie");

        //Il ritiro sparisce (annullato o cancellato): la chiusura riprende tutto
        m.remove(c);
        PosizioniLiquidita.RicalcolaQuantita(m);
        assertEquals(0, n(d[10]).compareTo(BigDecimal.ONE.negate()));
        assertEquals(0, n(quota(d)).compareTo(U));
    }

    @Test
    void riaperturaDelloStessoNftDopoIlRitiroDiTutto_rientraIntero() {
        String[] a = versa("20260101100000_W_001_001_SC", "0x1", "USDC", "-62", "1", "62.00");
        String[] c = ritira("20260301100000_W_001_001_SC", "0x3", "USDC", "70", "-1", "70.00");
        dati(c, PosizioniLiquidita.CHIAVE_QUOTA, "100");
        //Versamento classificato su due gambe, ognuna scritta con 1
        String[] r1 = versa("20260401100000_W_001_001_SC", "0x4", "USDC", "-20", "1", "20.00");
        String[] r2 = versa("20260401100000_W_002_001_SC", "0x4", "WETH", "-0.01", "1", "20.00");
        List<String[]> m = new ArrayList<>(List.of(a, c, r1, r2));

        PosizioniLiquidita.RicalcolaQuantita(m);

        assertEquals(0, n(r1[13]).add(n(r2[13])).compareTo(BigDecimal.ONE), "riapertura: 1 NFT in tutto, non 2");
    }

    @Test
    void ricalcoloRipetuto_nonCambiaPiuNulla() {
        String[] a = versa("20260101100000_W_001_001_SC", "0x1", "USDC", "-62", "1", "62.00");
        String[] b = versa("20260201100000_W_001_001_SC", "0x2", "USDC", "-30", "1", "30.00");
        String[] c1 = ritira("20260301100000_W_001_001_SC", "0x3", "USDC", "31", "-1", "31.00");
        String[] c2 = ritira("20260301100000_W_002_001_SC", "0x3", "WETH", "0.01", "-1", "17.00");
        dati(c1, PosizioniLiquidita.CHIAVE_QUOTA, "40");
        String[] d = ritira("20260401100000_W_001_001_SC", "0x4", "USDC", "31", "-1", "31.00");
        List<String[]> m = new ArrayList<>(List.of(a, b, c1, c2, d));
        assertTrue(PosizioniLiquidita.RicalcolaQuantita(m) > 0);
        assertEquals(0, PosizioniLiquidita.RicalcolaQuantita(m), "le righe già a posto non si riscrivono (impronte stabili)");
    }

    @Test
    void invioAUnWalletProprioDopoUnAggiunta_leQuoteSeguonoLNft() {
        String[] a = versa("20260101100000_W_001_001_SC", "0x1", "USDC", "-62", "1", "62.00");
        String[] b = versa("20260201100000_W_001_001_SC", "0x2", "USDC", "-30", "1", "30.00");
        String[] ptw = riga("20260301100000_W_001_001_PC", "0x3", NFT, NOME_NFT, "NFT", "-1", "", "", "", "", "0.00");
        ptw[18] = "PTW - Trasferimento verso wallet proprio";
        String[] dtw = riga("20260301100000_X_001_001_DC", "0x3", "", "", "", "", NFT, NOME_NFT, "NFT", "1", "0.00");
        dtw[18] = "DTW - Trasferimento da wallet proprio";
        dtw[3] = "0xaltrowallet (ARB)";
        String[] d = ritira("20260401100000_X_001_001_SC", "0x4", "USDC", "45", "-1", "45.00");
        d[3] = "0xaltrowallet (ARB)";
        List<String[]> m = new ArrayList<>(List.of(a, b, ptw, dtw, d));

        PosizioniLiquidita.RicalcolaQuantita(m);

        BigDecimal U = n("1.483870967741935483");
        assertEquals(0, n(ptw[10]).compareTo(BigDecimal.ONE.negate()));
        assertEquals(0, n(quota(ptw)).compareTo(U), "l'invio porta tutte le quote");
        assertEquals(0, n(dtw[13]).compareTo(BigDecimal.ONE), "arriva l'NFT intero");
        assertEquals(0, n(quota(dtw)).compareTo(U), "con le stesse quote");
        assertEquals(0, n(quota(d)).compareTo(U), "la chiusura nell'altro wallet le scarica tutte");
    }

    @Test
    void chiusuraSeparataDopoIlRitiroDiTutto_esceZero() {
        //Orca: ritiro di tutto in una transazione, closePosition in un'altra (con l'affitto tolto resta un prelievo dell'NFT da solo)
        String[] a = versa("20260101100000_W_001_001_SC", "0x1", "USDC", "-62", "1", "62.00");
        String[] c = ritira("20260301100000_W_001_001_SC", "0x3", "USDC", "70", "-1", "70.00");
        dati(c, PosizioniLiquidita.CHIAVE_QUOTA, "100");
        String[] burn = riga("20260302100000_W_001_001_PC", "0x5", NFT, NOME_NFT, "NFT", "-1", "", "", "", "", "0.00");
        List<String[]> m = new ArrayList<>(List.of(a, c, burn));

        PosizioniLiquidita.RicalcolaQuantita(m);

        assertEquals(0, n(c[10]).compareTo(BigDecimal.ONE.negate()));
        assertEquals("-0", burn[10], "la posizione è già vuota: non esce un altro NFT");
    }

    @Test
    void uscitaDiUnNftMaiEntrato_restaComE() {
        String[] d = ritira("20260401100000_W_001_001_SC", "0x4", "USDC", "31", "-1", "31.00");
        assertEquals(0, PosizioniLiquidita.RicalcolaQuantita(new ArrayList<>(List.<String[]>of(d))));
        assertEquals("-1", d[10]);
    }

    @Test
    void nftCheNonSonoPosizioniNonSiToccano() {
        String[] a = riga("20260101100000_W_001_001_SC", "0x1", "USDC", "USDC", "Crypto", "-5", "#1 (ARB:0xart)", "Arte", "NFT", "1", "5");
        String[] b = riga("20260201100000_W_001_001_SC", "0x2", "#1 (ARB:0xart)", "Arte", "NFT", "-1", "USDC", "USDC", "Crypto", "6", "6");
        dati(b, PosizioniLiquidita.CHIAVE_QUOTA, "50");
        assertEquals(0, PosizioniLiquidita.RicalcolaQuantita(new ArrayList<>(List.of(a, b))));
        assertEquals("-1", b[10]);
    }

    @Test
    void aggiunta_rapportoDaEventiPoiValorePrimaPoiStima() {
        java.util.Map<String, String> in = new java.util.HashMap<>();
        BigDecimal versato = n("200"), netto = n("500");
        assertEquals(0, PosizioniLiquidita.RapportoAggiunta(in, versato, netto).compareTo(n("0.4")), "stima: 200 / 500 versati netti");
        in.put(PosizioniLiquidita.CHIAVE_VALORE_PRIMA, "600");
        assertTrue(PosizioniLiquidita.RapportoAggiunta(in, versato, netto).subtract(n("0.333333333333")).abs().compareTo(n("0.000000000001")) < 0,
                "valore prima: 200 / 600");
        in.put(PosizioniLiquidita.CHIAVE_DELTA_L, "25");
        in.put(PosizioniLiquidita.CHIAVE_L_PRIMA, "100");
        assertEquals(0, PosizioniLiquidita.RapportoAggiunta(in, versato, netto).compareTo(n("0.25")), "eventi: ΔL/L prima di tutto");
        assertEquals(0, PosizioniLiquidita.RapportoAggiunta(new java.util.HashMap<>(), versato, BigDecimal.ZERO).compareTo(BigDecimal.ONE),
                "senza nessun dato l'aggiunta vale quanto la posizione presente");
    }
}
