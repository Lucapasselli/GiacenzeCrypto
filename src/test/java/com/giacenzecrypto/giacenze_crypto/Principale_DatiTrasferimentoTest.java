package com.giacenzecrypto.giacenze_crypto;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static com.giacenzecrypto.giacenze_crypto.Principale.MappaCryptoWallet;
import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link Principale_DatiTrasferimento}: l'hash dei depositi e dei prelievi di OKX e Binance, preso dallo storico dei
 * trasferimenti, finisce nella nota dei movimenti non classificati e solo lì. Dati inventati.
 */
class Principale_DatiTrasferimentoTest {

    private static final String HASH = "0x" + "ab".repeat(32);
    private static final String HASH2 = "0x" + "cd".repeat(32);
    //2026-03-10 10:00:00 ora italiana (UTC+1) = 09:00:00 UTC
    private static final long ISTANTE = java.time.LocalDateTime.of(2026, 3, 10, 9, 0, 0)
            .toInstant(java.time.ZoneOffset.UTC).toEpochMilli();

    @BeforeEach
    void prepara() {
        MappaCryptoWallet.clear();
        MovimentiStorico.AzzeraBuffer();
        Principale_GirocontiAutomatici.Abbinati.clear();
        Principale_GirocontiAutomatici.Parametri = () -> new ParametriAbbinamento.Parametri(
                3600, BigDecimal.valueOf(2), BigDecimal.valueOf(10000), List.of());
    }

    @AfterEach
    void ripristina() {
        MappaCryptoWallet.clear();
        Principale_GirocontiAutomatici.Parametri = ParametriAbbinamento::Carica;
    }

    private static String[] riga(String id, String exchange, String qta, boolean deposito) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = id;
        v[1] = "2026-03-10 10:00";
        v[2] = "1 di 1";
        v[3] = exchange;
        v[4] = "Principale";
        v[5] = deposito ? "DEPOSITO CRYPTO" : "PRELIEVO CRYPTO";
        v[9] = "Crypto";
        v[12] = "Crypto";
        if (deposito) { v[11] = "USDC"; v[13] = qta; } else { v[8] = "USDC"; v[10] = "-" + qta; }
        v[15] = qta;
        v[19] = "0.00";
        v[22] = "A";
        v[24] = "123456";
        v[32] = "SI";
        v[33] = "N";
        MappaCryptoWallet.put(v[0], v);
        return v;
    }

    private static JsonObject okx(String json) {
        return JsonParser.parseString(json).getAsJsonObject();
    }

    @Test
    void okxDepositoRicevelHashNellaNotaENonInChiaveDellaDeduplica() {
        String[] v = riga("20260310100000_OKX1_1_1_DC", "OKX", "50", true);
        v[21] = "nota originale";
        var record = Principale_DatiTrasferimento.DaOKX(okx("{\"okx_depositi\":[{\"ccy\":\"USDC\",\"amt\":\"50\",\"ts\":\""
                + (ISTANTE + 60_000) + "\",\"txId\":\"" + HASH + "\",\"state\":\"2\"}],\"okx_prelievi\":[]}"));
        assertEquals(1, record.size());
        assertEquals(Set.of(v[0]), Principale_DatiTrasferimento.Arricchisci(MappaCryptoWallet, "OKX", record));
        assertTrue(v[21].startsWith("Trans ID : " + HASH), v[21]);
        assertTrue(v[21].contains("nota originale"));
        assertEquals("123456", v[24], "il billId in [24] non si tocca");
        //Rilanciato non cambia nulla
        assertTrue(Principale_DatiTrasferimento.Arricchisci(MappaCryptoWallet, "OKX", record).isEmpty());
    }

    @Test
    void okxPrelievoLaRigaPuoValereNettoPiuCommissione() {
        String[] v = riga("20260310100000_OKX1_1_1_PC", "OKX", "10.5", false);
        var record = Principale_DatiTrasferimento.DaOKX(okx("{\"okx_prelievi\":[{\"ccy\":\"USDC\",\"amt\":\"10\",\"fee\":\"0.5\","
                + "\"feeCcy\":\"USDC\",\"ts\":\"" + ISTANTE + "\",\"txId\":\"" + HASH + "\",\"state\":\"2\"}]}"));
        assertEquals(1, Principale_DatiTrasferimento.Arricchisci(MappaCryptoWallet, "OKX", record).size());
        assertTrue(v[21].contains(HASH));
    }

    @Test
    void quantitaOltreNettoPiuCommissioneNonSiAbbina() {
        String[] v = riga("20260310100000_OKX1_1_1_PC", "OKX", "11", false);
        var record = Principale_DatiTrasferimento.DaOKX(okx("{\"okx_prelievi\":[{\"ccy\":\"USDC\",\"amt\":\"10\",\"fee\":\"0.5\","
                + "\"feeCcy\":\"USDC\",\"ts\":\"" + ISTANTE + "\",\"txId\":\"" + HASH + "\",\"state\":\"2\"}]}"));
        assertTrue(Principale_DatiTrasferimento.Arricchisci(MappaCryptoWallet, "OKX", record).isEmpty());
        assertEquals("", v[21]);
    }

    @Test
    void duePrelieviUgualiNonSiAbbinano() {
        String[] a = riga("20260310100000_OKX1_1_1_PC", "OKX", "10", false);
        String[] b = riga("20260310100100_OKX1_1_1_PC", "OKX", "10", false);
        var record = Principale_DatiTrasferimento.DaOKX(okx("{\"okx_prelievi\":["
                + "{\"ccy\":\"USDC\",\"amt\":\"10\",\"fee\":\"0\",\"feeCcy\":\"USDC\",\"ts\":\"" + ISTANTE + "\",\"txId\":\"" + HASH + "\",\"state\":\"2\"},"
                + "{\"ccy\":\"USDC\",\"amt\":\"10\",\"fee\":\"0\",\"feeCcy\":\"USDC\",\"ts\":\"" + (ISTANTE + 60_000) + "\",\"txId\":\"" + HASH2 + "\",\"state\":\"2\"}]}"));
        assertTrue(Principale_DatiTrasferimento.Arricchisci(MappaCryptoWallet, "OKX", record).isEmpty());
        assertEquals("", a[21]);
        assertEquals("", b[21]);
    }

    @Test
    void recordNonCompletatiOSenzaHashSiIgnorano() {
        var record = Principale_DatiTrasferimento.DaOKX(okx("{\"okx_depositi\":["
                + "{\"ccy\":\"USDC\",\"amt\":\"5\",\"ts\":\"" + ISTANTE + "\",\"txId\":\"" + HASH + "\",\"state\":\"0\"},"
                + "{\"ccy\":\"USDC\",\"amt\":\"5\",\"ts\":\"" + ISTANTE + "\",\"txId\":\"abc\",\"state\":\"2\"}]}"));
        assertTrue(record.isEmpty());
    }

    @Test
    void righeGiaClassificateOConHashNonSonoCandidate() {
        String[] classificata = riga("20260310100000_OKX1_1_1_DC", "OKX", "50", true);
        classificata[18] = "DTW - Trasferimento tra Wallet di proprietà (no plusvalenza)";
        String[] conHash = riga("20260310100100_OKX1_1_1_DC", "OKX", "60", true);
        conHash[21] = "Trans ID : " + HASH2;
        String[] altroExchange = riga("20260310100200_Binance_1_1_DC", "Binance", "70", true);
        assertTrue(Principale_DatiTrasferimento.Candidati(MappaCryptoWallet, "OKX").isEmpty());
        assertEquals(1, Principale_DatiTrasferimento.Candidati(MappaCryptoWallet, "Binance").size());
    }

    @Test
    void binanceDepositoEPrelievo() {
        String[] d = riga("20260310100000_Binance_1_1_DC", "Binance", "20", true);
        String[] p = riga("20260310101000_Binance_1_1_PC", "Binance", "3", false);
        JsonObject dep = okx("{\"deposits\":[{\"coin\":\"USDC\",\"amount\":\"20\",\"status\":1,\"insertTime\":" + (ISTANTE + 30_000)
                + ",\"txId\":\"" + HASH + "\"}]}");
        JsonObject pre = okx("{\"withdrawals\":[{\"coin\":\"USDC\",\"amount\":\"2.9\",\"transactionFee\":\"0.1\",\"status\":6,\"insertTime\":"
                + (ISTANTE + 600_000) + ",\"txId\":\"" + HASH2 + "\"}]}");
        var record = Principale_DatiTrasferimento.DaBinance(dep.getAsJsonArray("deposits"), pre.getAsJsonArray("withdrawals"));
        assertEquals(2, record.size());
        assertEquals(2, Principale_DatiTrasferimento.Arricchisci(MappaCryptoWallet, "Binance", record).size());
        assertTrue(d[21].contains(HASH));
        assertTrue(p[21].contains(HASH2));
    }

    @Test
    void conLHashDellaNotaIlGirocontoSiClassificaDaSolo() {
        //Prelievo da OKX verso un wallet on-chain: dopo l'hash nella nota la coppia è provata (regola B)
        String[] p = riga("20260310100000_OKX1_1_1_PC", "OKX", "40", false);
        String[] d = riga("20260310100100_BC.ETH.0x4444444444444444444444444444444444444444." + HASH + "_1_1_DC", "x", "40", true);
        d[3] = "0x4444444444444444444444444444444444444444 (ETH)";
        d[4] = "Wallet";
        d[23] = "100";
        d[24] = HASH;
        d[34] = "ETH";
        var record = Principale_DatiTrasferimento.DaOKX(okx("{\"okx_prelievi\":[{\"ccy\":\"USDC\",\"amt\":\"40\",\"fee\":\"0\",\"feeCcy\":\"USDC\",\"ts\":\""
                + ISTANTE + "\",\"txId\":\"" + HASH + "\",\"state\":\"2\"}]}"));
        Set<String> scritti = Principale_DatiTrasferimento.Arricchisci(MappaCryptoWallet, "OKX", record);
        assertEquals(Set.of(p[0]), scritti);
        assertEquals(1, Principale_GirocontiAutomatici.Classifica(MappaCryptoWallet, scritti, Set.of()));
        assertTrue(MappaCryptoWallet.get(p[0])[18].startsWith("PTW"));
        assertTrue(MappaCryptoWallet.get(d[0])[18].startsWith("DTW"));
    }
}
