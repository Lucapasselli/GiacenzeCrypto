package com.giacenzecrypto.giacenze_crypto;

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
 * {@link Principale_GirocontiAutomatici}: i trasferimenti fra wallet propri si classificano da soli solo se c'è una
 * prova (regole A, B, C); ogni altro caso, anche molto somigliante, resta da classificare. Dati inventati.
 */
class Principale_GirocontiAutomaticiTest {

    private static final String W1 = "0x1111111111111111111111111111111111111111";
    private static final String W2 = "0x2222222222222222222222222222222222222222";
    private static final String ALTRO = "0x3333333333333333333333333333333333333333";
    private static final String HASH = "0x" + "ab".repeat(32);
    private static final String HASH2 = "0x" + "cd".repeat(32);

    private static final Set<String> NESSUN_ANNO = Set.of();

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

    private static String[] riga() {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[2] = "1 di 1";
        v[9] = "Crypto";
        v[12] = "Crypto";
        v[19] = "0.00";
        v[22] = "A";
        v[32] = "SI";
        v[33] = "N";
        return v;
    }

    /** Un prelievo on-chain da {@code wallet} verso {@code verso}. */
    private static String[] prelievoChain(String istante, String wallet, String verso, String hash, String qta) {
        String[] v = riga();
        v[0] = istante + "_BC.ETH." + wallet + "." + hash + "_1_1_PC";
        v[1] = "2026-03-10 10:00";
        v[3] = wallet + " (ETH)";
        v[4] = "Wallet";
        v[5] = "PRELIEVO CRYPTO";
        v[8] = "USDC";
        v[10] = "-" + qta;
        v[15] = qta;
        v[23] = "100";
        v[24] = hash;
        v[30] = verso;
        v[34] = "ETH";
        MappaCryptoWallet.put(v[0], v);
        return v;
    }

    private static String[] depositoChain(String istante, String wallet, String da, String hash, String qta) {
        String[] v = riga();
        v[0] = istante + "_BC.ETH." + wallet + "." + hash + "_1_1_DC";
        v[1] = "2026-03-10 10:00";
        v[3] = wallet + " (ETH)";
        v[4] = "Wallet";
        v[5] = "DEPOSITO CRYPTO";
        v[11] = "USDC";
        v[13] = qta;
        v[15] = qta;
        v[23] = "100";
        v[24] = hash;
        v[30] = da;
        v[34] = "ETH";
        MappaCryptoWallet.put(v[0], v);
        return v;
    }

    private static String[] depositoExchange(String istante, String nome, String nota, String qta) {
        String[] v = riga();
        v[0] = istante + "_" + nome + "_1_1_DC";
        v[1] = "2026-03-10 10:00";
        v[3] = nome;
        v[4] = "Principale";
        v[5] = "DEPOSITO CRYPTO";
        v[11] = "USDC";
        v[13] = qta;
        v[15] = qta;
        v[21] = nota;
        MappaCryptoWallet.put(v[0], v);
        return v;
    }

    private static String[] prelievoExchange(String istante, String nome, String qta) {
        String[] v = riga();
        v[0] = istante + "_" + nome + "_1_1_PC";
        v[1] = "2026-03-10 10:00";
        v[3] = nome;
        v[4] = "Principale";
        v[5] = "PRELIEVO CRYPTO";
        v[8] = "USDC";
        v[10] = "-" + qta;
        v[15] = qta;
        MappaCryptoWallet.put(v[0], v);
        return v;
    }

    private static Set<String> nuovi(String[]... righe) {
        java.util.LinkedHashSet<String> s = new java.util.LinkedHashSet<>();
        for (String[] r : righe) s.add(r[0]);
        return s;
    }

    private static boolean classificata(String[] v) {
        return v[18].startsWith("PTW") || v[18].startsWith("DTW");
    }

    @Test
    void regolaA_stessoHashEIndirizziIncrociati() {
        String[] p = prelievoChain("20260310100000", W1, W2, HASH, "100");
        String[] d = depositoChain("20260310100000", W2, W1, HASH, "100");
        assertEquals(1, Principale_GirocontiAutomatici.Classifica(MappaCryptoWallet, nuovi(d), NESSUN_ANNO));
        assertTrue(classificata(MappaCryptoWallet.get(p[0])));
        assertTrue(classificata(MappaCryptoWallet.get(d[0])));
        assertEquals(1, Principale_GirocontiAutomatici.Abbinati.size());
        assertTrue(Principale_GirocontiAutomatici.Abbinati.get(0).contains("regola A"));
        assertEquals(1, Principale_ResocontoImportTest.DaiContatori(Principale_ResocontoImport.Cosa.TRASFERIMENTI).quanti());
    }

    @Test
    void regolaA_laDifferenzaDiventaCommissione() {
        String[] p = prelievoChain("20260310100000", W1, W2, HASH, "100");
        String[] d = depositoChain("20260310100000", W2, W1, HASH, "99.5");
        assertEquals(1, Principale_GirocontiAutomatici.Classifica(MappaCryptoWallet, nuovi(p), NESSUN_ANNO));
        assertEquals(3, MappaCryptoWallet.size(), "prelievo, deposito e la commissione");
        assertEquals(0, new BigDecimal("-99.5").compareTo(new BigDecimal(MappaCryptoWallet.get(p[0])[10])));
    }

    @Test
    void regolaA_indirizzoNonIncrociatoRestaDaClassificare() {
        String[] p = prelievoChain("20260310100000", W1, ALTRO, HASH, "100");
        String[] d = depositoChain("20260310100000", W2, W1, HASH, "100");
        assertEquals(0, Principale_GirocontiAutomatici.Classifica(MappaCryptoWallet, nuovi(d), NESSUN_ANNO));
        assertFalse(classificata(p));
        assertFalse(classificata(d));
    }

    @Test
    void regolaA_hashDiversoRestaDaClassificare() {
        String[] p = prelievoChain("20260310100000", W1, W2, HASH, "100");
        String[] d = depositoChain("20260310100000", W2, W1, HASH2, "100");
        assertEquals(0, Principale_GirocontiAutomatici.Classifica(MappaCryptoWallet, nuovi(d), NESSUN_ANNO));
        assertFalse(classificata(p));
    }

    @Test
    void depositoMaggioreDelPrelievoNonSiClassifica() {
        prelievoChain("20260310100000", W1, W2, HASH, "100");
        String[] d = depositoChain("20260310100000", W2, W1, HASH, "100.5");
        assertEquals(0, Principale_GirocontiAutomatici.Classifica(MappaCryptoWallet, nuovi(d), NESSUN_ANNO));
        assertFalse(classificata(d));
    }

    @Test
    void coppiaAmbiguaRestaDaClassificare() {
        //Due depositi con lo stesso hash e la stessa moneta: il prelievo non ha un partner unico
        String[] p = prelievoChain("20260310100000", W1, W2, HASH, "100");
        String[] d1 = depositoChain("20260310100000", W2, W1, HASH, "100");
        String[] d2 = depositoChain("20260310100001", W2, W1, HASH, "100");
        assertEquals(0, Principale_GirocontiAutomatici.Classifica(MappaCryptoWallet, nuovi(d1, d2), NESSUN_ANNO));
        assertFalse(classificata(p));
    }

    @Test
    void soloSeAlmenoUnaRigaENuova() {
        String[] p = prelievoChain("20260310100000", W1, W2, HASH, "100");
        String[] d = depositoChain("20260310100000", W2, W1, HASH, "100");
        assertEquals(0, Principale_GirocontiAutomatici.Classifica(MappaCryptoWallet, Set.of(), NESSUN_ANNO));
        assertFalse(classificata(p));
        assertFalse(classificata(d));
    }

    @Test
    void annoConDefinitivaRestaDaClassificare() {
        String[] p = prelievoChain("20260310100000", W1, W2, HASH, "100");
        String[] d = depositoChain("20260310100000", W2, W1, HASH, "100");
        assertEquals(0, Principale_GirocontiAutomatici.Classifica(MappaCryptoWallet, nuovi(d), Set.of("2026")));
        assertFalse(classificata(p));
    }

    @Test
    void regolaB_hashNellaNotaDellExchange() {
        String[] p = prelievoChain("20260310100000", W1, ALTRO, HASH, "100");
        String[] d = depositoExchange("20260310100100", "Exchange Uno", "Trans ID : " + HASH.toUpperCase().replace("0X", "0x"), "100");
        assertEquals(1, Principale_GirocontiAutomatici.Classifica(MappaCryptoWallet, nuovi(d), NESSUN_ANNO));
        assertTrue(classificata(MappaCryptoWallet.get(p[0])));
        assertTrue(classificata(MappaCryptoWallet.get(d[0])));
    }

    @Test
    void regolaB_hashDiversoNellaNotaNonBasta() {
        String[] p = prelievoChain("20260310100000", W1, ALTRO, HASH, "100");
        String[] d = depositoExchange("20260310100100", "Exchange Uno", "Trans ID : " + HASH2, "100");
        assertEquals(0, Principale_GirocontiAutomatici.Classifica(MappaCryptoWallet, nuovi(d), NESSUN_ANNO));
        assertFalse(classificata(p));
    }

    @Test
    void regolaC_depositoSuBinanceConAmbeLeDestinazioni() {
        String[] p = prelievoChain("20260310100000", W1, ALTRO, HASH, "100");
        String[] d = depositoExchange("20260310100030", "Binance", "", "100");
        d[36] = W1;
        d[37] = ALTRO;
        assertEquals(1, Principale_GirocontiAutomatici.Classifica(MappaCryptoWallet, nuovi(d), NESSUN_ANNO));
        assertTrue(classificata(MappaCryptoWallet.get(p[0])));
    }

    @Test
    void regolaC_destinazioneDiversaNonBasta() {
        String[] p = prelievoChain("20260310100000", W1, ALTRO, HASH, "100");
        String[] d = depositoExchange("20260310100030", "Binance", "", "100");
        d[36] = W1;
        d[37] = W2;
        assertEquals(0, Principale_GirocontiAutomatici.Classifica(MappaCryptoWallet, nuovi(d), NESSUN_ANNO));
        assertFalse(classificata(p));
    }

    @Test
    void regolaC_prelievoDaBinanceVersoIlWalletNominato() {
        String[] p = prelievoExchange("20260310100000", "Binance", "50");
        p[36] = W2;
        String[] d = depositoChain("20260310100020", W2, ALTRO, HASH, "50");
        assertEquals(1, Principale_GirocontiAutomatici.Classifica(MappaCryptoWallet, nuovi(p), NESSUN_ANNO));
        assertTrue(classificata(MappaCryptoWallet.get(d[0])));
    }

    @Test
    void regolaC_walletNominatoDiversoNonSiClassifica() {
        String[] p = prelievoExchange("20260310100000", "Binance", "50");
        p[36] = W1;
        String[] d = depositoChain("20260310100020", W2, ALTRO, HASH, "50");
        assertEquals(0, Principale_GirocontiAutomatici.Classifica(MappaCryptoWallet, nuovi(p), NESSUN_ANNO));
        assertFalse(classificata(d));
    }

    @Test
    void senzaProvaSoloPerSomiglianzaNonSiClassifica() {
        //Stessa moneta, stessa quantità, pochi secondi: è il caso del pulsante manuale, non dell'importazione
        String[] p = prelievoExchange("20260310100000", "Exchange Uno", "100");
        String[] d = depositoExchange("20260310100010", "Exchange Due", "", "100");
        assertEquals(0, Principale_GirocontiAutomatici.Classifica(MappaCryptoWallet, nuovi(d), NESSUN_ANNO));
        assertFalse(classificata(p));
        assertFalse(classificata(d));
    }

    @Test
    void senzaTolleranzeValideNienteAbbinamento() {
        Principale_GirocontiAutomatici.Parametri = () -> null;
        String[] p = prelievoChain("20260310100000", W1, W2, HASH, "100");
        String[] d = depositoChain("20260310100000", W2, W1, HASH, "100");
        assertEquals(0, Principale_GirocontiAutomatici.Classifica(MappaCryptoWallet, nuovi(d), NESSUN_ANNO));
        assertFalse(classificata(p));
    }

    @Test
    void regolaB_stessoHashFraDueExchange() {
        String[] p = prelievoExchange("20260310100000", "Exchange Uno", "100");
        p[21] = "Trans ID : " + HASH;
        String[] d = depositoExchange("20260310100500", "Exchange Due", "Trans ID : " + HASH.substring(2).toUpperCase(), "100");
        assertEquals(1, Principale_GirocontiAutomatici.Classifica(MappaCryptoWallet, nuovi(d), NESSUN_ANNO));
        assertTrue(classificata(MappaCryptoWallet.get(p[0])));
        assertTrue(classificata(MappaCryptoWallet.get(d[0])));
    }

    @Test
    void regolaB_hashDiversoFraDueExchangeNonBasta() {
        String[] p = prelievoExchange("20260310100000", "Exchange Uno", "100");
        p[21] = "Trans ID : " + HASH;
        String[] d = depositoExchange("20260310100500", "Exchange Due", "Trans ID : " + HASH2, "100");
        assertEquals(0, Principale_GirocontiAutomatici.Classifica(MappaCryptoWallet, nuovi(d), NESSUN_ANNO));
        assertFalse(classificata(p));
    }
}
