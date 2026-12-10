package com.giacenzecrypto.giacenze_crypto;

import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Credit Line di Nexo ({@link NexoCreditLine}, 10/12/2026): un solo debito in dollari (USDX e xUSD), saldato dal più vecchio. I fondi
 * di un prestito diventano <i>PRESTITO - RICEZIONE FONDI</i>, gli euro che saldano la parte del prestito una restituzione pagata in
 * euro con il debito estinto. Dati inventati.
 */
class NexoCreditLineTest {

    @TempDir
    static Path tempDir;

    private static final String INTESTAZIONE = "Transaction,Type,Input Currency,Input Amount,Output Currency,Output Amount,USD Equivalent,Fee,Fee Currency,Details,Date / Time (UTC)";
    private TreeMap<String, String[]> mappaOriginale;
    private final List<String> csv = new ArrayList<>();
    private int n;

    @BeforeAll
    static void apreDatabaseTemporaneo() {
        VarStatiche.setWorkingDirectory(tempDir.toString() + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase(), "Impossibile creare il database H2 temporaneo per i test");
    }

    @AfterAll
    static void chiudeDatabase() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @BeforeEach
    void mappaVuota() {
        mappaOriginale = Principale.MappaCryptoWallet;
        Principale.MappaCryptoWallet = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        Principale.Mappa_EMoney.clear();
        DatabaseH2.Pers_Opzioni_Scrivi("PL_CosiderareMovimentiNC", "SI");
        DatabaseH2.Pers_Opzioni_Scrivi("PlusXWallet", "NO");
        Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
        Prestiti.Invalida();
        csv.clear();
        csv.add(INTESTAZIONE);
        n = 0;
    }

    @AfterEach
    void rimettiLaMappa() {
        Principale.MappaCryptoWallet = mappaOriginale;
        Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
        Prestiti.Invalida();
    }

    // ------------------------------------------------------------------ righe del CSV

    private void csv(String id, String tipo, String mi, String qi, String mo, String qo, String dettagli, String data) {
        csv.add(id + "," + tipo + "," + mi + "," + qi + "," + mo + "," + qo + ",$0.00,-,-," + dettagli + "," + data);
    }

    private void spesaCarta(String id, String valuta, String dollari, String data) {
        csv(id + "a", "Nexo Card Purchase", valuta, "-" + dollari, "EUR", "1.00", "approved / NEGOZIO INVENTATO", data);
        csv(id, "Credit Card Withdrawal Credit", valuta, "-" + dollari, valuta, dollari, "approved / Nexo Card Loan Withdrawal", data);
        csv(id + "b", "Exchange Credit", valuta, "-" + dollari, "EURX", "1.00", "approved / Nexo Card Loan Withdrawal", data);
    }

    private void prestitoDalFido(String id, String dollari, String usdc, String data) {
        csv(id + "L", "Loan Withdrawal", "xUSD", "-" + dollari, "xUSD", dollari, "approved / USDC Loan Withdrawal", data);
        csv(id, "Exchange Credit", "xUSD", "-" + dollari, "USDC", usdc, "approved / Exchange xUSD to USDC", data);
    }

    /** Saldo del debito: Manual Sell Order degli euro due secondi prima, poi Exchange Liquidation e Manual Repayment. */
    private void rimborso(String idEuro, String valuta, String euro, String dollari, String data, String dataEuro) {
        csv(idEuro, "Manual Sell Order", "EURX", "-" + euro, "EURX", "0.00000000", "approved / Crypto Repayment", dataEuro);
        csv(idEuro + "R", "Manual Repayment", valuta, dollari, valuta, "0.00000000", "approved / Crypto Repayment", data);
        csv(idEuro + "X", "Exchange Liquidation", "EURX", euro, valuta, dollari, "approved / Crypto repayment / Exchange EURX to " + valuta, data);
    }

    private NexoCreditLine.Piano piano() throws Exception {
        return NexoCreditLine.Calcola(NexoCreditLine.LeggiCsv(new StringReader(String.join("\n", csv))));
    }

    /** Il giro di base: spesa vecchia in USDX, prestito, spesa nuova, due rimborsi. */
    private void giro() {
        spesaCarta("C1", "USDX", "100", "2026-03-10 9:00:00");
        rimborso("E1", "USDX", "27", "30", "2026-03-15 9:00:02", "2026-03-15 9:00:00");
        prestitoDalFido("F1", "200", "201", "2026-03-28 12:00:00");
        spesaCarta("C2", "xUSD", "50", "2026-03-29 10:00:00");
        rimborso("E2", "xUSD", "135", "150", "2026-04-10 8:00:02", "2026-04-10 8:00:00");
        rimborso("E3", "xUSD", "180", "170", "2026-04-20 8:00:02", "2026-04-20 8:00:00");
    }

    private static void uguale(String atteso, BigDecimal b, String messaggio) {
        assertEquals(0, new BigDecimal(atteso).compareTo(b), messaggio + " (valore " + b + ")");
    }

    // ------------------------------------------------------------------ calcolo

    @Test
    void ilDebitoPiuVecchioSiSaldaPrima() throws Exception {
        giro();
        NexoCreditLine.Piano p = piano();

        assertEquals(1, p.Prestiti().size());
        NexoCreditLine.Prestito f = p.Prestiti().get(0);
        assertEquals("F1", f.IdFondi);
        assertEquals("USDC", f.Moneta);
        uguale("200", f.Debito, "il debito del prestito in dollari, contato una volta sola");

        List<NexoCreditLine.Rimborso> r = p.Rimborsi();
        assertEquals(List.of("E1", "E2", "E3"), r.stream().map(x -> x.IdUscita).toList(), "ogni rimborso trova il suo Manual Sell Order");
        assertTrue(r.get(0).Chiusi.isEmpty(), "il primo rimborso paga solo la spesa vecchia");
        //E2: 70 di spesa vecchia, poi 80 del prestito = 80 × 201 / 200 USDC
        uguale("80.4", r.get(1).Chiusi.get(f), "debito estinto in USDC");
        //E3: i 120 rimasti del prestito, poi 50 della spesa nuova
        uguale("120.6", r.get(2).Chiusi.get(f), "chiude il prestito");
        uguale("0", p.DebitoIniziale(), "nessun debito prima del file");
        uguale("0", p.DebitoFinale(), "100 + 200 + 50 - 30 - 150 - 170");
    }

    @Test
    void ilDebitoPrimaDelFileStaInTestaAllaFila() throws Exception {
        //Un rimborso senza debito visibile: c'era un debito di almeno 40 dollari prima del file, e si salda per primo
        rimborso("E0", "USDX", "36", "40", "2026-01-05 9:00:02", "2026-01-05 9:00:00");
        prestitoDalFido("F1", "200", "200", "2026-03-28 12:00:00");
        rimborso("E1", "xUSD", "90", "100", "2026-04-10 8:00:02", "2026-04-10 8:00:00");
        NexoCreditLine.Piano p = piano();

        uguale("40", p.DebitoIniziale(), "il minimo che non fa scendere il saldo sotto zero");
        uguale("100", p.Rimborsi().get(1).Chiusi.get(p.Prestiti().get(0)), "il debito di prima è già saldato da E0");
        uguale("100", p.DebitoFinale(), "restano 100 del prestito");
    }

    @Test
    void righeRifiutateERipetuteNonContano() throws Exception {
        giro();
        csv("C9", "Credit Card Withdrawal Credit", "xUSD", "-500", "xUSD", "500", "rejected / Nexo Card Loan Withdrawal", "2026-03-29 9:00:00");
        //Lo stesso file importato due volte: righe con gli stessi id
        List<String> doppio = new ArrayList<>(csv);
        doppio.addAll(csv.subList(1, csv.size()));
        NexoCreditLine.Piano p = NexoCreditLine.Calcola(NexoCreditLine.LeggiCsv(new StringReader(String.join("\n", doppio))));

        assertEquals(1, p.Prestiti().size());
        assertEquals(3, p.Rimborsi().size());
        uguale("80.4", p.Rimborsi().get(1).Chiusi.get(p.Prestiti().get(0)), "come senza le righe in più");
    }

    @Test
    void leggeAncheIlFormatoA9Colonne() throws Exception {
        String testo = "Transaction,Type,Input Currency,Input Amount,Output Currency,Output Amount,USD Equivalent,Details,Date / Time (UTC)\n"
                + "F1,Exchange Credit,xUSD,-200,USDC,200,$200.00,approved / Exchange xUSD to USDC,2026-03-28 12:00:00\n"
                + "E1,Manual Sell Order,EURX,-90,EURX,0,$0.00,approved / Crypto Repayment,2026-04-10 08:00:00\n"
                + "E1R,Manual Repayment,xUSD,100,xUSD,0,$0.00,approved / Crypto Repayment,2026-04-10 08:00:02\n"
                + "E1X,Exchange Liquidation,EURX,90,xUSD,100,$0.00,\"approved / Crypto repayment, Exchange EURX to xUSD\",2026-04-10 08:00:02\n";
        NexoCreditLine.Piano p = NexoCreditLine.Calcola(NexoCreditLine.LeggiCsv(new StringReader(testo)));

        assertEquals("E1", p.Rimborsi().get(0).IdUscita);
        uguale("100", p.Rimborsi().get(0).Chiusi.get(p.Prestiti().get(0)), "virgola dentro le virgolette compresa");
    }

    // ------------------------------------------------------------------ scrittura sui movimenti

    private String[] movimento(String data, String categoria, String idCsv, String monetaU, String qtaU, String monetaE, String qtaE, String valore) {
        n++;
        String id = data.replaceAll("[^0-9]", "") + "00_Nexo_" + n + "_1_" + categoria;
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = id;
        v[1] = data;
        v[3] = NexoCreditLine.EXCHANGE;
        v[4] = "Principale";
        v[5] = categoria.equals("PF") ? "PRELIEVO FIAT" : "DEPOSITO CRYPTO";
        v[8] = monetaU;
        v[9] = monetaU.isEmpty() ? "" : monetaU.equals("EUR") ? "FIAT" : "Crypto";
        v[10] = qtaU;
        v[11] = monetaE;
        v[12] = monetaE.isEmpty() ? "" : monetaE.equals("EUR") ? "FIAT" : "Crypto";
        v[13] = qtaE;
        v[15] = valore;
        v[22] = "A";
        v[24] = idCsv;
        Principale.MappaCryptoWallet.put(id, v);
        return v;
    }

    @Test
    void classificaFondiERestituzioniEIlRegistroChiudeIlPrestito() throws Exception {
        giro();
        String[] fondi = movimento("2026-03-28 13:00", "DC", "F1", "", "", "USDC", "201", "190.004");
        String[] e1 = movimento("2026-03-15 10:00", "PF", "E1", "EUR", "-27", "", "", "27");
        String[] e2 = movimento("2026-04-10 09:00", "PF", "E2", "EUR", "-135", "", "", "135");
        String[] e3 = movimento("2026-04-20 09:00", "PF", "E3", "EUR", "-180", "", "", "180");

        NexoCreditLine.Esito esito = NexoCreditLine.Applica(piano(), Principale.MappaCryptoWallet, Set.of());

        assertEquals(new NexoCreditLine.Esito(1, 2, 0), esito);
        assertEquals(GUI_ClassificazioneMovimento.CAMPO18_PRESTITO, fondi[18]);
        assertEquals("PRESTITO", fondi[5]);
        assertEquals("190.00", fondi[15], "il valore dei fondi, al centesimo come la classificazione a mano");
        assertEquals("", e1[18], "il primo rimborso paga solo la carta: resta un prelievo");
        assertTrue(Prestiti.IsRestituzioneInValuta(e2));
        assertArrayEquals(new String[]{"USDC", "80.4"}, Prestiti.DebitoRestituzione(e2));
        assertArrayEquals(new String[]{"USDC", "120.6"}, Prestiti.DebitoRestituzione(e3));

        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();

        uguale("80.4", Prestiti.Abbinamento(e2[0]).Chiusa, "registro");
        uguale("120.6", Prestiti.Abbinamento(e3[0]).Chiusa, "registro");
        assertTrue(Prestiti.SenzaPrestito().isEmpty());
        assertEquals("0.00", e2[19]);
        //120,6 dei 201 USDC arrivati a 190 € valevano 114 €: il resto dei 180 € paga la spesa della carta
        uguale("66", Principale_Dashboard.Flusso(e3).cashout(), "cashout solo la parte che non paga il prestito");
        uguale("27", Principale_Dashboard.Flusso(e1).cashout(), "il rimborso della sola carta è tutto cashout");
    }

    @Test
    void nonToccaRigheGiaClassificateNeAnniConDefinitiva() throws Exception {
        giro();
        String[] fondi = movimento("2026-03-28 13:00", "DC", "F1", "", "", "USDC", "201", "190");
        fondi[18] = "DCZ - Deposito a costo zero (no plusvalenza)";
        String[] e2 = movimento("2026-04-10 09:00", "PF", "E2", "EUR", "-135", "", "", "135");
        String[] e3 = movimento("2026-04-20 09:00", "PF", "E3", "EUR", "-180", "", "", "180");

        NexoCreditLine.Esito esito = NexoCreditLine.Applica(piano(), Principale.MappaCryptoWallet, Set.of("2026"));

        assertEquals(new NexoCreditLine.Esito(0, 0, 0), esito, "il 2026 ha una dichiarazione definitiva");
        assertEquals("DCZ - Deposito a costo zero (no plusvalenza)", fondi[18]);
        assertEquals("", e2[18]);
        assertEquals("", e3[18]);
    }

    @Test
    void laFinestraAManoProponeLaParteDelPrestitoDaiCsvConservati() {
        giro();
        DocumentiFonte.Registrazione d = DocumentiFonte.RegistraContenuto(String.join("\n", csv), "nexo-inventato.csv", DocumentiFonte.TIPO_CSV,
                "Nexo CSV (11 colonne).json");
        assertTrue(d.Id > 0, "documento conservato");
        String[] e1 = movimento("2026-03-15 10:00", "PF", "E1", "EUR", "-27", "", "", "27");
        String[] e2 = movimento("2026-04-10 09:00", "PF", "E2", "EUR", "-135", "", "", "135");
        for (String[] v : List.of(e1, e2)) {
            v[5] = GUI_ClassificazioneMovimento.CAMPO5_RESTITUZIONE_PRESTITO;
            v[18] = GUI_ClassificazioneMovimento.CAMPO18_RESTITUZIONE_PRESTITO;
        }

        assertArrayEquals(new String[]{"USDC", "80.4"}, Prestiti.PropostaDebitoInValuta(e2[0]), "la regola, non gli euro convertiti");
        assertArrayEquals(new String[]{"", ""}, Prestiti.PropostaDebitoInValuta(e1[0]), "paga solo la carta: nessun debito del prestito");
    }

    @Test
    void unFileArrivatoDopoRiscriveLeRestituzioniAutomatiche() throws Exception {
        giro();
        String[] fondi = movimento("2026-03-28 13:00", "DC", "F1", "", "", "USDC", "201", "190");
        String[] e2 = movimento("2026-04-10 09:00", "PF", "E2", "EUR", "-135", "", "", "135");
        String[] e3 = movimento("2026-04-20 09:00", "PF", "E3", "EUR", "-180", "", "", "180");
        NexoCreditLine.Applica(piano(), Principale.MappaCryptoWallet, Set.of());
        assertArrayEquals(new String[]{"USDC", "80.4"}, Prestiti.DebitoRestituzione(e2));

        //Arriva un file con un periodo precedente: 170 dollari di spese della carta più vecchie (gennaio), ancora da saldare
        spesaCarta("V1", "USDX", "170", "2026-01-15 9:00:00");
        NexoCreditLine.Esito esito = NexoCreditLine.Applica(piano(), Principale.MappaCryptoWallet, Set.of());

        //E1 (30) e E2 (150) pagano i 170 della carta di gennaio e 10 della spesa di marzo, E3 (170) i 90 rimasti di quella e 80 del prestito
        assertEquals(new NexoCreditLine.Esito(0, 1, 1), esito);
        assertEquals("", e2[18], "E2 non tocca più il prestito: torna un prelievo");
        assertEquals("PRELIEVO FIAT", e2[5]);
        assertNull(Prestiti.DebitoRestituzione(e2));
        assertFalse(Derivati.Dati(e2).containsKey(Prestiti.CHIAVE_AUTOMATICA_NEXO));
        assertArrayEquals(new String[]{"USDC", "80.4"}, Prestiti.DebitoRestituzione(e3), "80 × 201 / 200, riscritta da 120,6");
        assertEquals(GUI_ClassificazioneMovimento.CAMPO18_PRESTITO, fondi[18], "i fondi restano un prestito");
    }

    @Test
    void unaRestituzioneCorrettaAManoNonSiRiscrive() throws Exception {
        giro();
        movimento("2026-03-28 13:00", "DC", "F1", "", "", "USDC", "201", "190");
        String[] e2 = movimento("2026-04-10 09:00", "PF", "E2", "EUR", "-135", "", "", "135");
        NexoCreditLine.Applica(piano(), Principale.MappaCryptoWallet, Set.of());
        //La finestra di chiusura scrive la scelta dell'utente
        Prestiti.ImpostaChiusura(e2, "USDC", "100", BigDecimal.ZERO, null);

        assertEquals(new NexoCreditLine.Esito(0, 0, 0), NexoCreditLine.Applica(piano(), Principale.MappaCryptoWallet, Set.of()));
        assertArrayEquals(new String[]{"USDC", "100"}, Prestiti.DebitoRestituzione(e2), "resta la scelta dell'utente");
    }

    @Test
    void senzaIlPrestitoClassificatoNonScriveRestituzioni() throws Exception {
        giro();
        String[] fondi = movimento("2026-03-28 13:00", "DC", "F1", "", "", "USDC", "201", "190");
        fondi[5] = "ACQUISTO CRYPTO";
        fondi[18] = "DAC - Acquisto Crypto";
        String[] e2 = movimento("2026-04-10 09:00", "PF", "E2", "EUR", "-135", "", "", "135");

        assertEquals(new NexoCreditLine.Esito(0, 0, 0), NexoCreditLine.Applica(piano(), Principale.MappaCryptoWallet, Set.of()));
        assertEquals("", e2[18], "i fondi sono un acquisto: la restituzione non avrebbe un prestito da chiudere");
    }

    @Test
    void unAltroExchangeConGliStessiIdNonSiTocca() throws Exception {
        giro();
        String[] altro = movimento("2026-04-10 09:00", "PF", "E2", "EUR", "-135", "", "", "135");
        altro[3] = "Altro";

        assertEquals(new NexoCreditLine.Esito(0, 0, 0), NexoCreditLine.Applica(piano(), Principale.MappaCryptoWallet, Set.of()));
        assertEquals("", altro[18]);
    }
}
