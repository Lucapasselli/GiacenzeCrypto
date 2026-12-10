package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * La Nexo Card nella scheda <i>Carte</i> ({@link Principale_Carte#DaNexo}, 10/12/2026): spese, rimborsi, storni del cashback e
 * commissioni di cambio dai CSV di Nexo, senza movimenti. Dati inventati.
 */
class Principale_CarteNexoTest {

    private static final String INTESTAZIONE = "Transaction,Type,Input Currency,Input Amount,Output Currency,Output Amount,USD Equivalent,Fee,Fee Currency,Details,Date / Time (UTC)";

    private static List<NexoCreditLine.Riga> righe(String... csv) throws Exception {
        return NexoCreditLine.LeggiCsv(new StringReader(INTESTAZIONE + "\n" + String.join("\n", csv)));
    }

    private static void uguale(String atteso, BigDecimal b) {
        assertEquals(0, new BigDecimal(atteso).compareTo(b), "valore " + b);
    }

    @Test
    void speseRimborsiStorniECommissioni() throws Exception {
        List<NexoCreditLine.Riga> r = righe(
                "S1,Nexo Card Purchase,USDX,-11.60000000,EUR,10.00000000,$11.60,-,-,approved / NEGOZIO INVENTATO | Città | ITA,2025-01-10 9:00:00",
                "S1b,Credit Card Withdrawal Credit,USDX,-11.60000000,USDX,11.60000000,$11.60,-,-,approved / Nexo Card Loan Withdrawal,2025-01-10 9:00:00",
                "S2,Nexo Card Purchase,xUSD,-23.20000000,EUR,20.00000000,$23.20,-,-,approved / BAR DI PROVA | Città | ITA,2025-03-01 9:00:00",
                "S3,Nexo Card Purchase,xUSD,-500.00000000,EUR,430.00000000,$500.00,-,-,rejected / NEGOZIO RIFIUTATO | Città | ITA,2025-03-02 9:00:00",
                "R1,Nexo Card Refund,EUR,5.00000000,EUR,5.00000000,$5.80,-,-,approved / NEGOZIO INVENTATO | Città,2025-01-12 9:00:00",
                "X1,Nexo Card Cashback Reversal,USD,-0.29000000,EUR,0.25,$0.29,-,-,approved,2025-01-13 9:00:00",
                "X2,Nexo Card Cashback Reversal,USD,-0.00000000,EUR,0.00,$0.00,-,-,approved,2025-01-14 9:00:00",
                "F1,Nexo Card Transaction Fee,USDX,-1.16000000,USDX,1.12,$1.16,-,-,approved / 2% Weekday FX Fee,2025-01-11 9:00:00");

        Principale_Carte.Esito e = Principale_Carte.DaNexo(r, Set.of());

        assertEquals(0, e.righeSenzaEuro());
        assertEquals(List.of("2025-01-10 10:00:00", "2025-01-11 10:00:00", "2025-01-12 10:00:00", "2025-01-13 10:00:00", "2025-03-01 10:00:00"),
                e.voci().stream().map(Principale_Carte.Voce::data).toList(), "in ordine, ora italiana, senza rifiutate e storni a zero");
        Principale_Carte.Voce spesa = e.voci().get(0);
        assertEquals(Principale_Carte.CARTA_NEXO, spesa.carta());
        assertEquals(Principale_Carte.Tipo.SPESA, spesa.tipo());
        assertEquals("NEGOZIO INVENTATO", spesa.descrizione());
        assertEquals("Città | ITA", spesa.dettaglio());
        uguale("-10", spesa.importo());

        Principale_Carte.Voce commissione = e.voci().get(1);
        assertEquals(Principale_Carte.Tipo.COMMISSIONE, commissione.tipo());
        //1,16 dollari al cambio della spesa più vicina (10 € per 11,60 dollari)
        uguale("-1", commissione.importo());
        assertTrue(commissione.descrizione().contains("2% Weekday FX Fee"));

        assertEquals(Principale_Carte.Tipo.RIMBORSO, e.voci().get(2).tipo());
        uguale("5", e.voci().get(2).importo());
        assertEquals(Principale_Carte.Tipo.ALTRO, e.voci().get(3).tipo());
        assertEquals("Storno del cashback", e.voci().get(3).descrizione());
        uguale("-0.25", e.voci().get(3).importo());

        Principale_Carte.Totali t = Principale_Carte.Somma(e.voci());
        uguale("30", t.spese());
        uguale("5", t.rimborsi());
        uguale("1", t.commissioni());
        assertEquals(2, t.numeroSpese());
    }

    @Test
    void righeRipetuteOGiaNeiMovimentiNonSiContanoDueVolte() throws Exception {
        String spesa = "S1,Nexo Card Purchase,EURX,-10.00000000,EUR,10.00000000,$11.60,-,-,approved / NEGOZIO INVENTATO | Città,2025-01-10 9:00:00";
        String altra = "S2,Nexo Card Purchase,EURX,-4.00000000,EUR,4.00000000,$4.64,-,-,approved / BAR DI PROVA | Città,2025-01-11 9:00:00";
        List<NexoCreditLine.Riga> r = righe(spesa, altra, spesa);

        assertEquals(2, Principale_Carte.DaNexo(r, Set.of()).voci().size(), "lo stesso file conservato due volte");
        assertEquals(1, Principale_Carte.DaNexo(r, Set.of("S2")).voci().size(), "S2 è già un movimento SPESA CON CARTA");
    }

    @Test
    void senzaEuroSiContaInveceDiSparire() throws Exception {
        List<NexoCreditLine.Riga> r = righe(
                "S1,Nexo Card Purchase,BTC,-0.00010000,USD,10.00000000,$10.00,-,-,approved / NEGOZIO ESTERO | Town | USA,2025-01-10 9:00:00",
                "F1,Nexo Card Transaction Fee,USDX,-0.20000000,USDX,0.19,$0.20,-,-,approved / 2% Weekday FX Fee,2025-01-11 9:00:00");

        Principale_Carte.Esito e = Principale_Carte.DaNexo(r, Set.of());

        assertEquals(0, e.voci().size());
        assertEquals(2, e.righeSenzaEuro(), "spesa senza euro e commissione senza nessun cambio da usare");
    }

    @Test
    void gliIdNeiMovimentiSonoSoloQuelliDelleSpeseNexo() {
        String[] spesa = new String[Importazioni.ColonneTabella];
        Arrays.fill(spesa, "");
        spesa[0] = "20250110100000_Nexo_1_1_PC";
        spesa[3] = NexoCreditLine.EXCHANGE;
        spesa[5] = MovimentiCrypto.CAMPO5_SPESA_CON_CARTA;
        spesa[24] = "S1";
        String[] altro = spesa.clone();
        altro[0] = "20250110100000_Binance_1_1_PC";
        altro[3] = "Binance";
        altro[24] = "S9";
        String[] prelievo = spesa.clone();
        prelievo[5] = "PRELIEVO FIAT";
        prelievo[24] = "S8";

        assertEquals(Set.of("S1"), Principale_Carte.IdNexoNeiMovimenti(List.of(spesa, altro, prelievo)));
    }

    @Test
    void descrizioneDaiDettagli() {
        assertArrayEquals(new String[]{"NEGOZIO", "Città | ITA"}, Principale_Carte.DescrizioneNexo("approved / NEGOZIO | Città | ITA"));
        assertArrayEquals(new String[]{"", ""}, Principale_Carte.DescrizioneNexo("approved"));
        assertArrayEquals(new String[]{"2% Weekday FX Fee", ""}, Principale_Carte.DescrizioneNexo("approved / 2% Weekday FX Fee"));
    }
}
