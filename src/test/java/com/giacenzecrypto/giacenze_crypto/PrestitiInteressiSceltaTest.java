package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Registro dei prestiti con le scelte del 05/12/2026 ({@code Analisi_Prestiti_Scelta_Interessi_Sezione.md}): interessi prima del
 * capitale (dichiarati a mano o maturati alla chiusura su AAVE), prestiti scelti dall'utente con la riserva del capitale (regola
 * "a"), incoerenze. Solo il registro ({@link Prestiti#Costruisci}), senza motore. Dati inventati.
 */
class PrestitiInteressiSceltaTest {

    private final List<String[]> righe = new ArrayList<>();
    private int n;

    @BeforeEach
    void azzera() {
        righe.clear();
        n = 0;
    }

    private String[] riga(String data, String categoria, String campo18, String monetaU, String qtaU, String monetaE, String qtaE,
            String valore, String... dati) {
        n++;
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = data.replaceAll("[^0-9]", "") + "00_Prova_" + n + "_1_" + categoria;
        v[1] = data;
        v[3] = "Prova";
        v[4] = "Principale";
        v[8] = monetaU;
        v[10] = qtaU;
        v[11] = monetaE;
        v[13] = qtaE;
        v[15] = valore;
        v[18] = campo18;
        Map<String, String> d = new LinkedHashMap<>();
        for (int i = 0; i + 1 < dati.length; i += 2) d.put(dati[i], dati[i + 1]);
        if (!d.isEmpty()) Derivati.ImpostaDati(v, d);
        righe.add(v);
        return v;
    }

    private String[] prestito(String data, String moneta, String qta, String valore, String... dati) {
        return riga(data, "DC", GUI_ClassificazioneMovimento.CAMPO18_PRESTITO, "", "", moneta, qta, valore, dati);
    }

    private String[] restituzione(String data, String moneta, String qta, String valore, String... dati) {
        return riga(data, "PC", GUI_ClassificazioneMovimento.CAMPO18_RESTITUZIONE_PRESTITO, moneta, "-" + qta, "", "", valore, dati);
    }

    private Prestiti.Registro registro() {
        righe.sort((a, b) -> String.CASE_INSENSITIVE_ORDER.compare(a[0], b[0]));
        return Prestiti.Costruisci(righe, v -> "Wallet 01");
    }

    private static void corrispettivo(String atteso, Prestiti.Registro r, String[] v) {
        BigDecimal c = r.Chiusure.get(v[0]).Corrispettivo(new BigDecimal(v[15]));
        assertEquals(0, new BigDecimal(atteso).compareTo(c), "corrispettivo " + c);
    }

    private static void residuo(String atteso, Prestiti.Registro r, String[] prestito) {
        BigDecimal x = r.Residui.get(prestito[0]);
        assertEquals(0, new BigDecimal(atteso).compareTo(x), "residuo " + x);
    }

    // ------------------------------------------------------------------ interessi prima, a mano

    @Test
    void rimborsoParzialeConInteressiDichiaratiLiPagaPrima() {
        String[] p = prestito("2024-01-10 10:00", "USDC", "1000", "900");
        String[] r1 = restituzione("2024-03-10 10:00", "USDC", "400", "380", Prestiti.CHIAVE_INTERESSI_MATURATI, "30");
        Prestiti.Registro r = registro();
        //30 di interessi al mercato (380 × 30 / 400 = 28,50), 370 di capitale al valore del prestito (333)
        corrispettivo("361.50", r, r1);
        residuo("630", r, p);
        Prestiti.Esito e = r.Chiusure.get(r1[0]);
        assertTrue(e.InteressiPrima);
        assertEquals(0, e.InteressiNuovi.compareTo(new BigDecimal("30")));
    }

    @Test
    void interessiOltreIlPagatoRestanoApertiEPassanoAllaProssima() {
        String[] p = prestito("2024-01-10 10:00", "USDC", "1000", "900");
        String[] r1 = restituzione("2024-02-10 10:00", "USDC", "20", "19", Prestiti.CHIAVE_INTERESSI_MATURATI, "30");
        String[] r2 = restituzione("2024-03-10 10:00", "USDC", "100", "95", Prestiti.CHIAVE_INTERESSI_MATURATI, "10");
        Prestiti.Registro r = registro();
        corrispettivo("19", r, r1);
        assertEquals(0, r.Chiusure.get(r1[0]).InteressiRimasti.compareTo(new BigDecimal("10")));
        assertFalse(Prestiti.SenzaPrestito(r).contains(r1[0]), "pagare solo interessi non è un errore");
        //i 10 rimasti si pagano per primi (95 × 10 / 100 = 9,50), poi 90 di capitale (81)
        corrispettivo("90.50", r, r2);
        assertEquals(0, r.Chiusure.get(r2[0]).Interessi.compareTo(new BigDecimal("10")));
        residuo("910", r, p);
        assertTrue(r.InteressiAperti.isEmpty());
    }

    @Test
    void interessiAZeroDannoIlRisultatoDiSempre() {
        prestito("2024-01-10 10:00", "USDC", "1000", "900");
        String[] conDato = restituzione("2024-03-10 10:00", "USDC", "1050", "1000", Prestiti.CHIAVE_INTERESSI_MATURATI, "0");
        Prestiti.Registro r = registro();
        //900 del prestito più 50 oltre il capitale al mercato: 1.000 × 50 / 1.050
        corrispettivo("947.62", r, conDato);
    }

    // ------------------------------------------------------------------ prestiti scelti

    @Test
    void laSceltaChiudeIlPrestitoIndicatoInveceDelPiuVecchio() {
        String[] a = prestito("2024-01-10 10:00", "USDC", "500", "450");
        String[] b = prestito("2024-02-10 10:00", "USDC", "300", "285");
        String[] r1 = restituzione("2024-03-10 10:00", "USDC", "300", "290",
                Prestiti.CHIAVE_INTERESSI_MATURATI, "0", Prestiti.CHIAVE_CHIUDE_PRESTITI, b[0] + ":300");
        Prestiti.Registro r = registro();
        corrispettivo("285", r, r1);
        residuo("500", r, a);
        residuo("0", r, b);
        assertTrue(r.Chiusure.get(r1[0]).Scelta);
    }

    @Test
    void laSceltaPerLignaggioSegueIlPrestitoAncheSeCambiaId() {
        String[] a = prestito("2024-01-10 10:00", "USDC", "500", "450");
        a[MovimentiStorico.CAMPO_LIGNAGGIO] = "lign-a";
        String[] r1 = restituzione("2024-03-10 10:00", "USDC", "200", "190",
                Prestiti.CHIAVE_INTERESSI_MATURATI, "0", Prestiti.CHIAVE_CHIUDE_PRESTITI, "lign-a:200");
        Prestiti.Registro r = registro();
        corrispettivo("180", r, r1);
        residuo("300", r, a);
    }

    @Test
    void ilCapitaleSceltoSiRiservaPrimaDelFifoDelleAltre() {
        String[] a = prestito("2024-01-10 10:00", "USDC", "500", "450");
        String[] b = prestito("2024-02-10 10:00", "USDC", "300", "270");
        //marzo senza scelta, aprile sceglie A: il FIFO di marzo non può prendere A
        String[] marzo = restituzione("2024-03-10 10:00", "USDC", "300", "300");
        String[] aprile = restituzione("2024-04-10 10:00", "USDC", "500", "500",
                Prestiti.CHIAVE_INTERESSI_MATURATI, "0", Prestiti.CHIAVE_CHIUDE_PRESTITI, a[0] + ":500");
        Prestiti.Registro r = registro();
        corrispettivo("270", r, marzo);
        corrispettivo("450", r, aprile);
        residuo("0", r, a);
        residuo("0", r, b);
        assertTrue(r.Incoerenze.isEmpty(), r.Incoerenze.toString());
    }

    @Test
    void scelteNonValideVannoFraLeIncoerenze() {
        String[] a = prestito("2024-01-10 10:00", "USDC", "100", "90");
        String[] oltre = restituzione("2024-02-10 10:00", "USDC", "150", "150",
                Prestiti.CHIAVE_INTERESSI_MATURATI, "0", Prestiti.CHIAVE_CHIUDE_PRESTITI, a[0] + ":150");
        String[] manca = restituzione("2024-02-11 10:00", "USDC", "10", "10",
                Prestiti.CHIAVE_INTERESSI_MATURATI, "0", Prestiti.CHIAVE_CHIUDE_PRESTITI, "nessuno:10");
        String[] dopo = restituzione("2024-02-12 10:00", "USDC", "10", "10",
                Prestiti.CHIAVE_INTERESSI_MATURATI, "0", Prestiti.CHIAVE_CHIUDE_PRESTITI, "20240301100000_Prova_9_1_DC:10");
        String[] futuro = prestito("2024-03-01 10:00", "USDC", "10", "9");
        futuro[0] = "20240301100000_Prova_9_1_DC";
        Prestiti.Registro r = registro();
        //100 al valore del prestito (90) più 50 non chiusi al mercato (150 × 50 / 150)
        corrispettivo("140", r, oltre);
        List<String> testi = r.Incoerenze.stream().map(x -> x.Id() + " " + x.Testo()).toList();
        assertTrue(testi.stream().anyMatch(t -> t.startsWith(oltre[0]) && t.contains("oltre il residuo")), testi.toString());
        assertTrue(testi.stream().anyMatch(t -> t.startsWith(manca[0]) && t.contains("non c'è più")), testi.toString());
        assertTrue(testi.stream().anyMatch(t -> t.startsWith(dopo[0]) && t.contains("viene dopo")), testi.toString());
        assertTrue(r.Incoerenze.stream().noneMatch(Prestiti.Incoerenza::Avviso));
    }

    // ------------------------------------------------------------------ AAVE: interessi prima nella pila del token di debito

    private static final String DEBITO = "variableDebtArbUSDCn";

    /** L'esempio del manuale: 1.000 e 500 USDC presi, 5 di interessi nel conio di febbraio, repay di 300 con 290 bruciati. */
    private String[] esempioAave(String... datiRepay) {
        prestito("2024-01-10 10:00", "USDC", "1000", "900", Prestiti.CHIAVE_PRESTITO_DEBITO, DEBITO);
        prestito("2024-02-10 10:00", "USDC", "500", "460", Prestiti.CHIAVE_PRESTITO_DEBITO, DEBITO);
        riga("2024-02-10 10:01", "DC", "DCZ - MINT TOKEN DI DEBITO", "", "", DEBITO, "505", "0", Prestiti.CHIAVE_DEBITO_INTERESSE, "5");
        String[] dati = new String[4 + datiRepay.length];
        dati[0] = Prestiti.CHIAVE_CHIUDE_DEBITO;
        dati[1] = DEBITO;
        dati[2] = Prestiti.CHIAVE_CHIUDE_QTA;
        dati[3] = "290";
        System.arraycopy(datiRepay, 0, dati, 4, datiRepay.length);
        return restituzione("2024-03-10 10:00", "USDC", "300", "285", dati);
    }

    @Test
    void aaveSenzaMarcatoreRestaInOrdineDiPila() {
        String[] rep = esempioAave();
        Prestiti.Registro r = registro();
        //290 del prestito di gennaio (261) più 10 al mercato (285 × 10 / 300 = 9,50)
        corrispettivo("270.50", r, rep);
        assertEquals(0, r.InteressiAperti.get("Wallet 01|" + DEBITO).compareTo(new BigDecimal("5")));
    }

    @Test
    void aaveConMarcatorePagaPrimaGliInteressi() {
        String[] rep = esempioAave(Prestiti.CHIAVE_IMPUTAZIONE, Prestiti.IMPUTAZIONE_INTERESSI);
        Prestiti.Registro r = registro();
        //15 di interessi (10 maturati ora, pagato meno bruciato, e 5 del conio) al mercato: 14,25; 285 di capitale di gennaio: 256,50
        corrispettivo("270.75", r, rep);
        assertTrue(r.InteressiAperti.isEmpty());
        assertEquals(0, r.Aperto.get("Wallet 01|" + DEBITO).compareTo(new BigDecimal("1215")), "la pila resta il saldo del token");
    }

    @Test
    void aaveInteresseAllaChiusuraDallEvento() {
        //repay con aToken: l'uscita non dice gli interessi, li dice l'evento (10)
        prestito("2024-01-10 10:00", "USDC", "1000", "900", Prestiti.CHIAVE_PRESTITO_DEBITO, DEBITO);
        String[] rep = riga("2024-03-10 10:00", "PC", GUI_ClassificazioneMovimento.CAMPO18_RESTITUZIONE_PRESTITO, "aArbUSDCn", "-300", "", "", "285",
                Prestiti.CHIAVE_CHIUDE_DEBITO, DEBITO, Prestiti.CHIAVE_CHIUDE_QTA, "290", Prestiti.CHIAVE_IMPUTAZIONE, Prestiti.IMPUTAZIONE_INTERESSI,
                Prestiti.CHIAVE_INTERESSE_CHIUSURA, "10");
        Prestiti.Registro r = registro();
        //base 300 = 290 + 10: 10 al mercato (9,50) e 290 di capitale (261)
        corrispettivo("270.50", r, rep);
        assertEquals(0, r.Chiusure.get(rep[0]).Base.compareTo(new BigDecimal("300")));
    }

    // ------------------------------------------------------------------ dettaglio della sezione Prestiti

    private static String testo(List<Principale_Prestiti.RigaDettaglio> D) {
        StringBuilder sb = new StringBuilder();
        for (Principale_Prestiti.RigaDettaglio x : D)
            sb.append(x.Etichetta()).append(x.Etichetta().isEmpty() ? "" : ": ").append(x.Valore()).append(x.Nota().isEmpty() ? "" : " | " + x.Nota()).append('\n');
        return sb.toString();
    }

    private Principale_Prestiti.Quadro quadro() {
        righe.sort((x, y) -> String.CASE_INSENSITIVE_ORDER.compare(x[0], y[0]));
        Map<String, String[]> perId = new LinkedHashMap<>();
        for (String[] v : righe) perId.put(v[0], v);
        return Principale_Prestiti.Calcola(righe, v -> "Wallet 01", perId);
    }

    @Test
    void ilDettaglioInDueColonneSpiegaPrestitoEChiusura() {
        String[] a = prestito("2025-01-10 12:00", "USDC", "1000", "900");
        String[] b = prestito("2025-02-10 12:00", "USDC", "500", "460");
        String[] rest = restituzione("2025-03-10 12:00", "USDC", "400", "380", Prestiti.CHIAVE_INTERESSI_MATURATI, "30",
                Prestiti.CHIAVE_CHIUDE_PRESTITI, b[0] + ":370");
        Principale_Prestiti.Quadro q = quadro();

        Principale_Prestiti.RigaPrestito pb = q.Prestiti().stream().filter(p -> p.Id().equals(b[0])).findFirst().orElseThrow();
        Principale_Prestiti.Dettaglio dp = Principale_Prestiti.DettaglioPrestito(q, pb);
        assertEquals("Prestito del 2025-02-10 12:00", dp.Titolo());
        String sx = testo(dp.Sinistra()), dx = testo(dp.Destra());
        assertTrue(sx.contains("Fondi ricevuti: 500 USDC per 460.00 €"), sx);
        assertTrue(dx.contains("Capitale aperto: 130 USDC"), dx);
        assertTrue(dx.contains("Già restituiti: 370 USDC"), dx);
        assertTrue(dx.contains("Chiusure: Restituzione del 2025-03-10 12:00: 370 USDC per 340.40 €"), dx);
        Principale_Prestiti.RigaPrestito pa = q.Prestiti().stream().filter(p -> p.Id().equals(a[0])).findFirst().orElseThrow();
        assertTrue(testo(Principale_Prestiti.DettaglioPrestito(q, pa).Destra()).contains("Chiusure: nessuna"));

        Principale_Prestiti.Dettaglio dc = Principale_Prestiti.DettaglioChiusura(q, q.Chiusure().get(0), rest);
        String cs = testo(dc.Sinistra()), cd = testo(dc.Destra());
        assertEquals("Come si arriva al corrispettivo", dc.TitoloDestra());
        assertTrue(cs.contains("Esce: 400 USDC, valore di mercato 380.00 €"), cs);
        assertTrue(cs.contains("Debito estinto: 400 USDC"), cs);
        assertTrue(cs.contains("Note: prestiti scelti, interessi prima"), cs);
        assertTrue(cd.contains("1. Interessi: 30 USDC = 28.50 € | pagati per primi"), cd);
        assertTrue(cd.contains("2. Capitale: 370 USDC = 340.40 € | prestito scelto del"), cd);
        assertTrue(cd.contains("Corrispettivo: 368.90 € | invece dei 380.00 € di mercato"), cd);
        assertFalse(cd.contains("Oltre il capitale"), cd);
    }

    @Test
    void ilDettaglioDiUnProblemaMetteInTestaProblemaEGravita() {
        String[] a = prestito("2024-01-10 10:00", "USDC", "100", "90");
        String[] oltre = restituzione("2024-02-10 10:00", "USDC", "150", "150",
                Prestiti.CHIAVE_INTERESSI_MATURATI, "0", Prestiti.CHIAVE_CHIUDE_PRESTITI, a[0] + ":150");
        String[] senza = restituzione("2024-03-10 10:00", "BTC", "0.01", "500");
        Principale_Prestiti.Quadro q = quadro();

        Principale_Prestiti.RigaProblema po = q.Problemi().stream().filter(x -> x.Id().equals(oltre[0])).findFirst().orElseThrow();
        Principale_Prestiti.Dettaglio d = Principale_Prestiti.DettaglioProblema(q, po, oltre);
        String sx = testo(d.Sinistra()), dx = testo(d.Destra());
        assertTrue(sx.startsWith("Problema: Capitale scelto 150"), sx);
        //Le due frasi del testo del registro vanno su due righe, e il problema non si ripete
        assertTrue(sx.contains("oltre il residuo del prestito.\nLa parte non chiusa vale il mercato."), sx);
        assertEquals(1, sx.split("Capitale scelto 150", -1).length - 1, sx);
        assertTrue(sx.contains("Gravità: da correggere"), sx);
        assertTrue(sx.contains("Correzione: con Correggi la chiusura"), sx);
        //100 al valore del prestito (90) e 50 oltre il capitale al mercato (50)
        assertTrue(dx.contains("1. Capitale: 100 USDC = 90.00 €"), dx);
        assertTrue(dx.contains("2. Oltre il capitale: 50 USDC = 50.00 €"), dx);
        assertTrue(dx.contains("Corrispettivo: 140.00 €"), dx);

        Principale_Prestiti.RigaProblema ps = q.Problemi().stream().filter(x -> x.Id().equals(senza[0])).findFirst().orElseThrow();
        String ts = testo(Principale_Prestiti.DettaglioProblema(q, ps, senza).Destra());
        assertTrue(ts.contains("Corrispettivo: 500.00 € | nessun prestito aperto in BTC"), ts);
    }
}
