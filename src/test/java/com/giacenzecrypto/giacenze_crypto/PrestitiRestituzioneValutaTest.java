package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.TreeMap;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Restituzione di un prestito in cripto pagata in euro ({@link Prestiti#IsRestituzioneInValuta}, 10/12/2026): un prelievo FIAT con
 * campo 18 {@code PCO - Restituzione prestito} e il debito estinto nella moneta del prestito chiude il prestito senza plusvalenza.
 * Senza debito, o con gli euro come moneta del debito, non chiude niente. Dati inventati.
 */
class PrestitiRestituzioneValutaTest {

    @TempDir
    static Path tempDir;

    private static final String WALLET = "Piattaforma";
    private TreeMap<String, String[]> mappaOriginale;
    private Prestiti.PrezzoUnitario prezzatoreOriginale;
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
        prezzatoreOriginale = Prestiti.Prezzatore;
        Principale.MappaCryptoWallet = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        Principale.Mappa_EMoney.clear();
        DatabaseH2.Pers_Opzioni_Scrivi("PL_CosiderareMovimentiNC", "SI");
        DatabaseH2.Pers_Opzioni_Scrivi("PlusXWallet", "NO");
        Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
        Prestiti.Invalida();
        n = 0;
    }

    @AfterEach
    void rimettiLaMappa() {
        Principale.MappaCryptoWallet = mappaOriginale;
        Prestiti.Prezzatore = prezzatoreOriginale;
        Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
        Prestiti.Invalida();
    }

    private String[] riga(String data, String categoria, String campo18,
            String monetaU, String qtaU, String monetaE, String qtaE, String valore) {
        n++;
        String id = data.replaceAll("[^0-9]", "") + "00_" + WALLET + "_" + n + "_1_" + categoria;
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = id;
        v[1] = data;
        v[3] = WALLET;
        v[4] = "Principale";
        v[8] = monetaU;
        v[9] = monetaU.isEmpty() ? "" : monetaU.equals("EUR") ? "FIAT" : "Crypto";
        v[10] = qtaU;
        v[11] = monetaE;
        v[12] = monetaE.isEmpty() ? "" : monetaE.equals("EUR") ? "FIAT" : "Crypto";
        v[13] = qtaE;
        v[15] = valore;
        v[18] = campo18;
        v[22] = "A";
        Principale.MappaCryptoWallet.put(id, v);
        return v;
    }

    private String[] prestito(String data, String moneta, String qta, String valore) {
        return riga(data, "DC", GUI_ClassificazioneMovimento.CAMPO18_PRESTITO, "", "", moneta, qta, valore);
    }

    /** Prelievo di euro classificato come restituzione, con il debito estinto indicato (moneta vuota = nessun debito). */
    private String[] restituzioneInEuro(String data, String euro, String monetaDebito, String debito) {
        String[] v = riga(data, "PF", GUI_ClassificazioneMovimento.CAMPO18_RESTITUZIONE_PRESTITO, "EUR", "-" + euro, "", "", euro);
        v[5] = GUI_ClassificazioneMovimento.CAMPO5_RESTITUZIONE_PRESTITO;
        if (!monetaDebito.isEmpty()) Prestiti.ImpostaChiusura(v, monetaDebito, debito, null, null);
        return v;
    }

    private String[] restituzioneInCripto(String data, String moneta, String qta, String valore) {
        return riga(data, "PC", GUI_ClassificazioneMovimento.CAMPO18_RESTITUZIONE_PRESTITO, moneta, "-" + qta, "", "", valore);
    }

    private static void uguale(String atteso, BigDecimal b, String messaggio) {
        assertEquals(0, new BigDecimal(atteso).compareTo(b), messaggio + " (valore " + b + ")");
    }

    @Test
    void chiudeIlPrestitoSenzaPlusvalenza() {
        prestito("2026-04-14 10:00", "USDC", "500", "460");
        String[] rest = restituzioneInEuro("2026-05-10 10:00", "420", "USDC", "500");
        String[] vend = riga("2026-05-12 10:00", "VC", "", "USDC", "-500", "EUR", "480", "480");

        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();

        assertTrue(Prestiti.IsRestituzioneInValuta(rest));
        assertEquals("0.00", rest[19], "escono euro: nessuna plusvalenza");
        assertEquals("N", rest[33]);
        assertEquals(rest[15], Prestiti.CorrispettivoFiscale(rest), "nessun corrispettivo diverso dal valore della riga");
        assertFalse(Prestiti.CorrispettivoDiverso(rest));
        Prestiti.Esito e = Prestiti.Abbinamento(rest[0]);
        assertTrue(e.InValuta);
        assertTrue(e.ConDebito);
        uguale("500", e.Chiusa, "il debito estinto chiude tutto il prestito");
        assertTrue(Prestiti.SenzaPrestito().isEmpty());
        uguale("20", new BigDecimal(vend[19]), "gli USDC del prestito restano nel LiFo al valore di arrivo: 480 - 460");

        List<String> s = Prestiti.Spiegazione(rest[0]);
        assertTrue(s.stream().anyMatch(r -> r.contains("Debito estinto: 500 USDC (pagati 420 EUR)")), s.toString());
        assertTrue(s.stream().anyMatch(r -> r.contains("nessun corrispettivo e nessuna plusvalenza")), s.toString());
        assertTrue(s.stream().noneMatch(r -> r.contains("Corrispettivo fiscale") || r.contains("valore di mercato")), s.toString());
    }

    @Test
    void chiusuraParzialeLasciaIlRestoAllaRestituzioneInCripto() {
        prestito("2026-04-14 10:00", "USDC", "500", "460");
        String[] rest = restituzioneInEuro("2026-05-06 10:00", "95", "USDC", "100");
        String[] cripto = restituzioneInCripto("2026-05-20 10:00", "USDC", "400", "380");

        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();

        uguale("100", Prestiti.Abbinamento(rest[0]).Chiusa, "la restituzione in euro chiude 100 USDC");
        uguale("400", Prestiti.Abbinamento(cripto[0]).Chiusa, "quella in USDC chiude il resto");
        //400 USDC su 500 di un prestito che valeva 460
        uguale("368", new BigDecimal(Prestiti.CorrispettivoFiscale(cripto)), "corrispettivo al valore del prestito");
        uguale("0", new BigDecimal(cripto[19]), "scarica gli USDC del prestito, costo 368");
    }

    @Test
    void ilDebitoCambiatoSiRicalcolaInModoIncrementale() {
        prestito("2026-04-14 10:00", "USDC", "500", "460");
        String[] rest = restituzioneInEuro("2026-05-06 10:00", "95", "USDC", "100");
        String[] cripto = restituzioneInCripto("2026-05-20 10:00", "USDC", "400", "380");
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        uguale("368", new BigDecimal(Prestiti.CorrispettivoFiscale(cripto)), "prima");

        Prestiti.ImpostaChiusura(rest, "USDC", "500", null, null);
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();

        uguale("0", Prestiti.Abbinamento(cripto[0]).Chiusa, "il prestito è già chiuso dagli euro");
        uguale("380", new BigDecimal(Prestiti.CorrispettivoFiscale(cripto)), "la restituzione in USDC torna al valore di mercato");
        assertTrue(Prestiti.SenzaPrestito().contains(cripto[0]));
    }

    @Test
    void senzaDebitoONelDebitoInEuroNonChiudeNiente() {
        prestito("2026-04-14 10:00", "USDC", "500", "460");
        String[] senza = restituzioneInEuro("2026-05-06 10:00", "95", "", "");
        String[] inEuro = restituzioneInEuro("2026-05-07 10:00", "50", "EUR", "50");

        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();

        for (String[] v : List.of(senza, inEuro)) {
            Prestiti.Esito e = Prestiti.Abbinamento(v[0]);
            assertTrue(e.SenzaDebito, "nessun debito valido: gli euro non sono la moneta di un prestito");
            uguale("0", e.Chiusa, "non chiude niente");
            assertEquals("0.00", v[19]);
            assertTrue(Prestiti.SenzaPrestito().contains(v[0]));
            assertTrue(Prestiti.Spiegazione(v[0]).get(0).startsWith("Debito estinto non indicato"));
        }
        String[] dopo = riga("2026-06-30 10:00", "PC", "", "USDC", "-1", "", "", "1");
        uguale("500", Prestiti.ApertiPrima(dopo[0]).get("USDC"), "il prestito resta tutto aperto");
        assertFalse(GUI_ChiusuraPrestito.MonetaDebitoValida(inEuro, "EUR"));
        assertTrue(GUI_ChiusuraPrestito.MonetaDebitoValida(inEuro, "USDC"));
    }

    @Test
    void propostaGliEuroConvertitiAlMassimoIlResiduo() {
        prestito("2026-04-14 10:00", "USDC", "500", "460");
        String[] piccola = restituzioneInEuro("2026-05-06 10:00", "95", "", "");
        Prestiti.Prezzatore = (moneta, istante) -> "USDC".equals(moneta) ? new BigDecimal("0.95") : null;

        assertArrayEquals(new String[]{"USDC", "100"}, Prestiti.PropostaDebitoInValuta(piccola[0]), "95 € / 0,95");

        String[] grande = restituzioneInEuro("2026-05-07 10:00", "600", "", "");
        assertArrayEquals(new String[]{"USDC", "500"}, Prestiti.PropostaDebitoInValuta(grande[0]), "al massimo il residuo");

        Prestiti.Prezzatore = (moneta, istante) -> null;
        assertArrayEquals(new String[]{"USDC", ""}, Prestiti.PropostaDebitoInValuta(grande[0]), "senza prezzo resta la sola moneta");
        assertFalse(GUI_ChiusuraPrestito.ApplicaProposta(grande[0]), "senza quantità la proposta non scrive niente");
        assertNull(Prestiti.DebitoRestituzione(grande), "la riga resta senza debito");

        Prestiti.Prezzatore = (moneta, istante) -> new BigDecimal("0.95");
        assertTrue(GUI_ChiusuraPrestito.ApplicaProposta(piccola[0]));
        assertArrayEquals(new String[]{"USDC", "100"}, Prestiti.DebitoRestituzione(piccola), "la proposta scritta sulla riga");
    }

    @Test
    void conPiuMoneteApertePropostaVuota() {
        prestito("2026-04-14 10:00", "USDC", "500", "460");
        prestito("2026-04-15 10:00", "USDT", "200", "190");
        String[] rest = restituzioneInEuro("2026-05-06 10:00", "95", "", "");
        Prestiti.Prezzatore = (moneta, istante) -> BigDecimal.ONE;

        assertArrayEquals(new String[]{"", ""}, Prestiti.PropostaDebitoInValuta(rest[0]));
    }

    @Test
    void nellaDashboardECashoutSoloLaParteCheNonPagaIlPrestito() {
        prestito("2026-04-14 10:00", "USDC", "500", "460");
        //300 € pagano 100 USDC del prestito (valevano 460 × 100 / 500 = 92 €) e il resto, per esempio le spese di una carta
        String[] rest = restituzioneInEuro("2026-05-06 10:00", "300", "USDC", "100");
        String[] senza = restituzioneInEuro("2026-05-07 10:00", "50", "", "");
        String[] prelievo = riga("2026-05-08 10:00", "PF", "", "EUR", "-80", "", "", "80");
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();

        uguale("208", Principale_Dashboard.Flusso(rest).cashout(), "300 meno 92 del prestito chiuso");
        uguale("50", Principale_Dashboard.Flusso(senza).cashout(), "senza debito non chiude niente: tutto cashout");
        uguale("80", Principale_Dashboard.Flusso(prelievo).cashout(), "un prelievo di euro qualunque resta un cashout");
    }
}
