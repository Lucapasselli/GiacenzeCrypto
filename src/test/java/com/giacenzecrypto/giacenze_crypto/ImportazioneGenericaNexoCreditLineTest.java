package com.giacenzecrypto.giacenze_crypto;

import java.io.File;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Credit Line e Nexo Card in modalità credito nelle due config Nexo ({@code config/import/Nexo CSV (11 colonne).json} e
 * {@code (9 colonne).json}). Il fido è un debito in dollari (USDX, poi xUSD) che l'app non tiene: le righe che lo muovono
 * non diventano movimenti, gli euro escono quando il debito si salda ({@code Manual Sell Order}), il cashback in NEXO di
 * ogni spesa è un CASHBACK, i fondi di un prestito arrivano come deposito della sola moneta ricevuta. Una forma diversa
 * (carta in modalità debito, liquidazione della garanzia in cripto) deve tornare fuori come causale sconosciuta.
 * Dati inventati.
 */
class ImportazioneGenericaNexoCreditLineTest {

    @TempDir
    static Path tempDir;

    @BeforeAll
    static void apreDatabaseTemporaneo() {
        VarStatiche.setWorkingDirectory(tempDir.toString() + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
        Funzioni.ReteDisabilitataPerTest = true;
        System.setProperty("prezzi.servizio.abilitato", "false");
    }

    @AfterAll
    static void chiudeDatabase() throws Exception {
        Funzioni.ReteDisabilitataPerTest = false;
        System.clearProperty("prezzi.servizio.abilitato");
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    /** Righe a 11 colonne: Transaction, Type, Input Currency, Input Amount, Output Currency, Output Amount, USD Equivalent, Fee, Fee Currency, Details, Date. */
    private static final List<String[]> RIGHE = List.of(
            //Spesa con la carta in credito: prelievo dal fido, due cambi, acquisto, cashback
            r("T01", "Credit Card Withdrawal Credit", "USDX", "-10.40", "USDX", "10.40", "approved / Nexo Card Loan Withdrawal", "2025-03-01 10:00:00"),
            r("T02", "Exchange Credit", "USDX", "-10.40", "EURX", "10.00", "approved / Nexo Card Loan Withdrawal", "2025-03-01 10:00:00"),
            r("T03", "Exchange Credit", "EURX", "-10.00", "EUR", "10.00", "approved / Nexo Card Loan Withdrawal", "2025-03-01 10:00:00"),
            r("T04", "Nexo Card Purchase", "USDX", "-10.40", "EUR", "10.00", "approved / NEGOZIO DI PROVA | Roma", "2025-03-01 10:00:00"),
            r("T05", "Cashback", "NEXO", "0.05000000", "NEXO", "0.05000000", "approved / NEGOZIO DI PROVA | Roma", "2025-03-01 10:00:01"),
            r("T06", "Nexo Card Transaction Fee", "xUSD", "-0.20", "xUSD", "0.19", "approved / 2% Weekday FX Fee", "2025-03-01 10:00:00"),
            r("T07", "Nexo Card Refund", "EUR", "4.00", "EUR", "4.00", "approved / NEGOZIO DI PROVA | Roma", "2025-03-02 10:00:00"),
            r("T08", "Nexo Card Cashback Reversal", "USD", "-0.03", "EUR", "0.02", "approved", "2025-03-02 10:00:00"),
            //Spesa rifiutata e prelievo rifiutato: non sono avvenuti
            r("T09", "Nexo Card Purchase", "xUSD", "-50.00", "EUR", "48.00", "rejected / NEGOZIO DI PROVA | Roma", "2025-03-03 10:00:00"),
            r("T10", "Withdrawal", "BTC", "-0.01", "BTC", "0.01", "rejected / BTC withdrawal", "2025-03-03 11:00:00"),
            //Il debito si salda con gli euro: tre righe, solo la prima muove gli euro
            r("T11", "Manual Sell Order", "EURX", "-100.00", "EURX", "0.00000000", "approved / Crypto Repayment", "2025-03-05 10:00:00"),
            r("T12", "Exchange Liquidation", "EURX", "100.00", "USDX", "104.00", "approved / Crypto repayment / Exchange EURX to USDX", "2025-03-05 10:00:02"),
            r("T13", "Manual Repayment", "USDX", "104.00", "USDX", "0.00000000", "approved / Crypto Repayment", "2025-03-05 10:00:02"),
            r("T14", "Interest Additional", "xUSD", "-1.50", "-", "0.00000000", "approved / Interest", "2025-03-06 10:00:00"),
            r("T15", "Assimilation", "USDX", "0.01", "-", "0.00000000", "approved / Assimilation", "2025-03-06 10:00:00"),
            //Garanzia: giroconti interni e uno scambio vero
            r("T16", "Transfer Out", "BTC", "-0.02", "BTC", "0.02", "approved / Transfer from Savings Wallet to Credit Line Wallet", "2025-03-07 10:00:00"),
            r("T17", "Transfer In", "BTC", "0.01", "BTC", "0.01", "approved / Transfer from Credit Line Wallet to Savings Wallet", "2025-03-08 10:00:00"),
            r("T18", "Exchange Collateral", "BTC", "-0.005", "USDC", "400.00", "approved / Collateral Exchange Bitcoin to USD Coin", "2025-03-09 10:00:00"),
            //Prestito in USDC: arriva la sola moneta ricevuta
            r("T19", "Loan Withdrawal", "xUSD", "-500.00", "xUSD", "500.00", "approved / USDC Loan Withdrawal", "2025-03-10 10:00:00"),
            r("T20", "Exchange Credit", "xUSD", "-500.00", "USDC", "500.10", "approved / Exchange xUSD to USDC", "2025-03-10 10:00:00"),
            //Forme diverse, da non far sparire: carta che spende EURX, garanzia liquidata in cripto
            r("T21", "Nexo Card Purchase", "EURX", "-20.00", "EUR", "20.00", "approved / NEGOZIO DI PROVA | Roma", "2025-03-11 10:00:00"),
            r("T22", "Exchange Liquidation", "BTC", "0.001", "USDX", "90.00", "approved / Exchange BTC to USDX", "2025-03-12 10:00:00"));

    private static String[] r(String id, String tipo, String monIn, String qtaIn, String monOut, String qtaOut, String dettagli, String data) {
        return new String[]{id, tipo, monIn, qtaIn, monOut, qtaOut, "$1", "-", "-", dettagli, data};
    }

    private static File csv(boolean undiciColonne) throws Exception {
        StringBuilder sb = new StringBuilder(undiciColonne
                ? "Transaction,Type,Input Currency,Input Amount,Output Currency,Output Amount,USD Equivalent,Fee,Fee Currency,Details,Date / Time (UTC)\n"
                : "Transaction,Type,Input Currency,Input Amount,Output Currency,Output Amount,USD Equivalent,Details,Date / Time (UTC)\n");
        for (String[] x : RIGHE) {
            for (int i = 0; i < x.length; i++) {
                if (!undiciColonne && (i == 7 || i == 8)) continue;
                if (i > 0) sb.append(',');
                sb.append(x[i]);
            }
            sb.append('\n');
        }
        Path f = tempDir.resolve(undiciColonne ? "nexo11.csv" : "nexo9.csv");
        Files.writeString(f, sb.toString(), StandardCharsets.UTF_8);
        return f.toFile();
    }

    private static ProvaConfigurazioneImport.Esito prova(boolean undiciColonne) throws Exception {
        File cfg = new File("config/import/Nexo CSV (" + (undiciColonne ? 11 : 9) + " colonne).json");
        ProvaConfigurazioneImport.Esito e = ProvaConfigurazioneImport.Esegui(cfg, csv(undiciColonne));
        assertNull(e.errore, e.errore);
        assertTrue(e.chiaviSconosciute.isEmpty(), "chiavi sconosciute: " + e.chiaviSconosciute);
        assertTrue(e.tipiSconosciuti.isEmpty(), "tipi sconosciuti: " + e.tipiSconosciuti);
        return e;
    }

    private static void verifica(ProvaConfigurazioneImport.Esito e) {
        List<String> categorie = e.movimenti.stream().map(m -> m.categoria()).sorted().toList();
        assertEquals(List.of("DC", "PF", "RW", "SC"), categorie,
                "movimenti: " + e.movimenti.stream().map(m -> m.v()[0] + " " + m.v()[7]).toList());
        for (ProvaConfigurazioneImport.Movimento m : e.movimenti) {
            String[] v = m.v();
            switch (m.categoria()) {
                case "RW" -> {
                    assertEquals("NEXO", v[11]);
                    assertEquals(0, new BigDecimal("0.05").compareTo(new BigDecimal(v[13])));
                }
                case "PF" -> {
                    assertEquals("EUR", v[8]);
                    assertEquals(0, new BigDecimal("-100").compareTo(new BigDecimal(v[10])), "gli euro escono una volta sola");
                }
                case "SC" -> {
                    assertEquals("BTC", v[8]);
                    assertEquals("USDC", v[11]);
                }
                case "DC" -> {
                    assertTrue(v[8] == null || v[8].isBlank(), "nessuna gamba in xUSD: " + v[8]);
                    assertEquals("USDC", v[11]);
                    assertEquals(0, new BigDecimal("500.10").compareTo(new BigDecimal(v[13])));
                }
                default -> fail(m.categoria());
            }
        }
        assertEquals(2, e.scarti.size(), "scarti: " + e.scarti);
        assertTrue(e.scarti.stream().anyMatch(s -> s.contains("CAUSALE SCONOSCIUTA: Nexo Card Purchase") && s.contains("EURX")), e.scarti.toString());
        assertTrue(e.scarti.stream().anyMatch(s -> s.contains("CAUSALE SCONOSCIUTA: Exchange Liquidation") && s.contains("BTC")), e.scarti.toString());
    }

    @Test
    void undiciColonne() throws Exception {
        verifica(prova(true));
    }

    @Test
    void noveColonne() throws Exception {
        verifica(prova(false));
    }
}
