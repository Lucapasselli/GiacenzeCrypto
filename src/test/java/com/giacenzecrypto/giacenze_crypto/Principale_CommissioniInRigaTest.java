package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.*;

import com.giacenzecrypto.giacenze_crypto.Principale_CommissioniInRiga.Parte;
import com.giacenzecrypto.giacenze_crypto.Principale_CommissioniInRiga.Quadro;
import com.giacenzecrypto.giacenze_crypto.Principale_FiltriMovimenti.FiltriMovimenti;
import com.giacenzecrypto.giacenze_crypto.Principale_FiltriMovimenti.MovimentoFiltrabile;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Le commissioni nella riga del loro movimento ({@link Principale_CommissioniInRiga}), la scelta sui token SCAM e la colonna che va e viene. Movimenti inventati. */
class Principale_CommissioniInRigaTest {

    @TempDir
    static Path tempDir;

    private static final String META = "0x1111111111111111111111111111111111111111 (ETH)";
    private TreeMap<String, String[]> mappaOriginale;
    private int n;

    @BeforeAll
    static void apre() {
        VarStatiche.setWorkingDirectory(tempDir + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
    }

    @AfterAll
    static void chiude() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @BeforeEach
    void vuota() {
        mappaOriginale = Principale.MappaCryptoWallet;
        Principale.MappaCryptoWallet = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (String o : List.of(Principale_CommissioniInRiga.OPZIONE, Principale_FiltriMovimenti.OPZIONE_SCAM)) DatabaseH2.Pers_Opzioni_CancellaOpzione(o);
        n = 0;
    }

    @AfterEach
    void rimette() {
        Principale.MappaCryptoWallet = mappaOriginale;
    }

    private String[] riga(String data, String categoria, String mu, String qu, String me, String qe, String valore, String plus) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = data.replaceAll("[^0-9]", "") + "00_Prova_" + String.format("%02d", ++n) + "_1_" + categoria;
        v[1] = data;
        v[3] = "Prova";
        v[5] = categoria.equals("CM") ? "COMMISSIONI" : "MOVIMENTO";
        v[8] = mu;
        v[9] = mu.isEmpty() ? "" : mu.equals("EUR") ? "FIAT" : "Crypto";
        v[10] = qu;
        v[11] = me;
        v[12] = me.isEmpty() ? "" : me.equals("EUR") ? "FIAT" : "Crypto";
        v[13] = qe;
        v[15] = valore;
        v[19] = plus;
        v[22] = "A";
        v[32] = "SI";
        v[33] = plus.equals("0.00") ? "N" : "S";
        Principale.MappaCryptoWallet.put(v[0], v);
        return v;
    }

    private String[] fee(String moneta, String quanta, String euro, String plus) {
        return riga("2026-02-10 10:00", "CM", moneta, "-" + quanta, "", "", euro, plus);
    }

    private static Quadro quadro() {
        return Principale_CommissioniInRiga.Calcola(Principale.MappaCryptoWallet.values());
    }

    private static void uguale(String atteso, BigDecimal b) {
        assertEquals(0, new BigDecimal(atteso).compareTo(b), "atteso " + atteso + ", trovato " + b);
    }

    private static BigDecimal plusvalenza(Collection<String[]> l) {
        return Principale_PlusvalenzeAliquote.Totali(l).plusvalenza;
    }

    @Test
    void diNormaLeScelteSonoSpenteESiRicordano() {
        assertFalse(Principale_CommissioniInRiga.Attiva());
        assertFalse(Principale_FiltriMovimenti.ScamNascosti());
        Principale_CommissioniInRiga.Imposta(true);
        assertTrue(Principale_CommissioniInRiga.Attiva());
        Principale_CommissioniInRiga.Imposta(false);
        assertFalse(Principale_CommissioniInRiga.Attiva());
    }

    @Test
    void unaCommissioneVaNelSuoMovimentoEITotaliRestanoQuelli() {
        String[] vende = riga("2026-02-10 10:00", "VC", "BTC", "-0.05", "EUR", "4000", "4000", "500.00"), a = fee("BNB", "0.008", "4", "0.80"), b = fee("BNB", "0.002", "1", "-0.10");
        String[] sola = fee("BNB", "0.001", "0.5", "0.05");
        CommissioniCollegate.Collega(vende, a, b);
        Quadro q = quadro();
        assertEquals(List.of(vende[0]), q.MovimentiDi(a[0]));
        assertEquals(List.of(), q.MovimentiDi(sola[0]), "senza movimento resta una riga");
        assertEquals(2, q.Di(vende[0]).size());
        uguale("5", q.Euro(vende[0]));
        uguale("0.7", q.Plusvalenza(vende[0]));
        assertEquals("0,01 BNB", Principale_CommissioniInRiga.InBreve(q.Di(vende[0])), "stessa moneta, si sommano");
        assertEquals("0,008 BNB, 4,00 €", Principale_CommissioniInRiga.Titolo(q.Di(vende[0]).get(0)));
        assertEquals("Minusvalenza -0,10 €", Principale_CommissioniInRiga.Nota(q.Di(vende[0]).get(1)));
        List<String[]> righe = List.of(vende, sola);
        assertEquals(2, q.Quante(righe));
        uguale(plusvalenza(Principale.MappaCryptoWallet.values()).toPlainString(), plusvalenza(q.Con(righe)));
        assertSame(a, q.Con(righe).get(2), "una commissione intera è lei, non una copia");
        assertEquals(4, q.Con(righe).size());
    }

    @Test
    void suPiuRigheSiDivideInBaseAlValoreELePartiFannoUno() {
        String[] x = riga("2026-02-10 10:00", "SC", "UNI", "-1", "LP", "1", "100", "0.00"), y = riga("2026-02-10 10:00", "SC", "AAVE", "-1", "LP", "1", "100", "0.00"), z = riga("2026-02-10 10:00", "SC", "LINK", "-1", "LP", "1", "100", "0.00");
        String[] gas = fee("ETH", "0.003", "10", "1.00");
        CommissioniCollegate.Collega(List.of(x, y, z), List.<String[]>of(gas));
        Quadro q = quadro();
        assertEquals(3, q.MovimentiDi(gas[0]).size());
        uguale("10", q.Euro(x[0]).add(q.Euro(y[0])).add(q.Euro(z[0])));
        assertSame(gas, q.Con(List.of(x, y, z)).get(3), "con tutti i suoi movimenti è una sola, intera");
        assertEquals(1, q.Quante(List.of(x, y, z)));
        List<String[]> una = q.Con(List.<String[]>of(x));
        assertNotSame(gas, una.get(1));
        assertEquals(0, new BigDecimal("0.33").compareTo(new BigDecimal(una.get(1)[19]).setScale(2, java.math.RoundingMode.HALF_UP)), "solo la sua parte");
        assertTrue(Principale_CommissioniInRiga.Nota(q.Di(x[0]).get(0)).startsWith("La parte di questa riga, in tutto 0,003 ETH\n"));
        y[15] = "300";
        z[15] = "0";
        q = quadro();
        uguale("2.5", q.Euro(x[0]));
        uguale("7.5", q.Euro(y[0]));
        assertEquals(List.of(), q.Di(z[0]), "chi non vale niente non ne ha");
        assertEquals(List.of(x[0], y[0]), q.MovimentiDi(gas[0]));
        uguale("10", q.Euro(x[0]).add(q.Euro(y[0])));
        //le stesse parti della deduzione
        for (DeduzioneCommissioni.Parte p : DeduzioneCommissioni.Calcola(Principale.MappaCryptoWallet.values(), DeduzioneCommissioni.SEMPRE).parti())
            for (Parte k : q.Di(p.operazione())) assertEquals(0, p.parte().compareTo(k.quanta()), p.operazione());
    }

    @Test
    void vaAlleOperazioniPrimaCheAgliAltriEAllaPartenzaDiUnTrasferimento() {
        String[] scambio = riga("2026-02-10 10:00", "SC", "UNI", "-1", "ETH", "1", "100", "0.00"), premio = riga("2026-02-10 10:00", "RW", "", "", "ARB", "1", "5", "5.00"), gas = fee("ETH", "0.003", "10", "1.00");
        CommissioniCollegate.Collega(List.of(scambio, premio), List.<String[]>of(gas));
        String[] solo = riga("2026-02-11 10:00", "RW", "", "", "ARB", "1", "5", "5.00"), suo = fee("ETH", "0.001", "3", "0.10");
        CommissioniCollegate.Collega(solo, suo);
        //la commissione che la classificazione ricava da un trasferimento non ha la chiave
        String[] esce = riga("2026-02-12 10:00", "PC", "ETH", "-0.5", "", "", "1000", "0.00"), entra = riga("2026-02-12 10:05", "DC", "", "", "ETH", "0.49", "980", "0.00"), persa = fee("ETH", "0.01", "20", "2.00");
        esce[18] = "PTW - Trasferimento tra Wallet";
        entra[18] = "DTW - Trasferimento tra Wallet";
        persa[22] = "AU";
        persa[20] = esce[0] + "," + entra[0];
        Quadro q = quadro();
        assertEquals(List.of(scambio[0]), q.MovimentiDi(gas[0]));
        assertEquals(List.of(solo[0]), q.MovimentiDi(suo[0]), "il gas di un premio sta con il premio");
        assertEquals(List.of(esce[0]), q.MovimentiDi(persa[0]));
        assertEquals("Quello che è partito e non è arrivato\nPlusvalenza 2,00 €", Principale_CommissioniInRiga.Nota(q.Di(esce[0]).get(0)));
    }

    @Test
    void unaCommissioneDaSistemareRestaUnaRiga() {
        String[] vende = riga("2026-02-10 10:00", "VC", "BTC", "-0.05", "EUR", "4000", "4000", "500.00"), senzaPrezzo = fee("NUOVO", "8", "0.00", "0.00"), senzaCosto = fee("BNB", "0.002", "1", "1.00"), buona = fee("BNB", "0.001", "0.5", "0.05");
        CommissioniCollegate.Collega(vende, senzaPrezzo, senzaCosto, buona);
        senzaPrezzo[32] = "NO";
        senzaCosto[38] = "A";
        Quadro q = quadro();
        assertEquals(List.of(), q.MovimentiDi(senzaPrezzo[0]));
        assertEquals(List.of(), q.MovimentiDi(senzaCosto[0]));
        assertEquals(List.of(vende[0]), q.MovimentiDi(buona[0]));
    }

    @Test
    void laRigaDelModelloHaINumeriCheSiLeggono() {
        String[] vende = riga("2026-02-10 10:00", "VC", "BTC", "-0.05", "EUR", "4000", "4000", "99.00"), a = fee("BNB", "0.008", "4", "1.00"), premio = riga("2026-02-11 10:00", "RW", "", "", "ARB", "1", "5", "5.00");
        CommissioniCollegate.Collega(vende, a);
        Object[] z = Arrays.copyOf(Funzioni.Converti_String_Object(vende), LayoutColonneMovimenti.COLONNA_MASSIMA + 1);
        Principale_CommissioniInRiga.Completa(z, vende, quadro());
        assertEquals("100", z[19].toString(), "mai 1E+2, che la tabella non legge");
        assertEquals("4", z[48]);
        assertEquals("100.00", z[45]);
        assertEquals("99.00", vende[19], "il movimento non cambia");
        Object[] p = Arrays.copyOf(Funzioni.Converti_String_Object(premio), LayoutColonneMovimenti.COLONNA_MASSIMA + 1), prima = p.clone();
        Principale_CommissioniInRiga.Completa(p, premio, quadro());
        assertArrayEquals(prima, p);
        //la commissione di un derivato è un suo onere: conta nel reddito e non nella plusvalenza
        String[] chiude = riga("2026-02-13 10:00", "DC", "", "", "USDT", "50", "45", "0.00"), onere = fee("USDT", "2", "1.80", "0.00");
        chiude[18] = Derivati.CAMPO18_ACCREDITO;
        chiude[Derivati.CAMPO] = Derivati.PNL;
        chiude[Derivati.CAMPO_RISULTATO] = "45.00";
        onere[Derivati.CAMPO] = Derivati.COMMISSIONE;
        onere[Derivati.CAMPO_RISULTATO] = "-1.80";
        CommissioniCollegate.Collega(chiude, onere);
        Quadro q = quadro();
        if (q.Di(chiude[0]).isEmpty()) fail("la commissione del derivato non è nella sua riga");
        z = Arrays.copyOf(Funzioni.Converti_String_Object(chiude), LayoutColonneMovimenti.COLONNA_MASSIMA + 1);
        Principale_CommissioniInRiga.Completa(z, chiude, q);
        assertEquals("43.20", z[44]);
        assertEquals("43.20", z[45]);
        assertEquals("0", new BigDecimal(z[19].toString()).stripTrailingZeros().toPlainString());
        List<String> conto = Principale_TransazioniVista.Conto(chiude, q.Di(chiude[0])).righe().stream().map(r -> r.nome() + " " + r.valore()).toList();
        assertEquals(List.of("Reddito da derivati del movimento 45,00 €", "Reddito da derivati della commissione -1,80 €", "In tutto, derivati 43,20 €"), conto);
        assertEquals("Reddito da derivati totale 43,20 €", Principale_TransazioniVista.Dati(chiude, q.Di(chiude[0])).stream().map(d -> d.nome() + " " + d.valore()).toList().get(1));
    }

    @Test
    void ilContoDiUnoScambioCheNonRealizza() {
        String[] scambio = riga("2026-02-10 10:00", "SC", "UNI", "-1", "ETH", "1", "100", "0.00"), a = fee("BNB", "0.008", "4", "-0.30"), euro = fee("EUR", "0.65", "0.65", "0.00");
        CommissioniCollegate.Collega(scambio, a, euro);
        Quadro q = quadro();
        Principale_TransazioniVista.Conto k = Principale_TransazioniVista.Conto(scambio, q.Di(scambio[0]));
        assertEquals("Come nasce la minusvalenza", k.titolo());
        assertEquals(List.of("Plusvalenza del movimento nessuna", "Minusvalenza delle commissioni -0,30 €", "In tutto -0,30 €"), k.righe().stream().map(r -> r.nome() + " " + r.valore()).toList());
        assertEquals("È uno scambio che non realizza", k.fatti().get(0).titolo());
        assertEquals("2 commissioni", Principale_CommissioniInRiga.InBreve(q.Di(scambio[0])), "monete diverse non si sommano");
        assertEquals("0,65 €", Principale_CommissioniInRiga.Titolo(q.Di(scambio[0]).get(1)));
        assertEquals("EUR", Principale_CommissioniInRiga.InBreve(q.Di(scambio[0]).subList(1, 2)));
        //senza una plusvalenza loro il conto resta quello di prima
        assertEquals(Principale_TransazioniVista.Conto(scambio).righe(), Principale_TransazioniVista.Conto(scambio, q.Di(scambio[0]).subList(1, 2)).righe());
    }

    @Test
    void quantiMovimentiInQuanteRighe() {
        assertEquals("67 movimenti", Principale_TransazioniVista.Quanti(67, 0, 0));
        assertEquals("67 movimenti su 690 in archivio", Principale_TransazioniVista.Quanti(67, 0, 690));
        assertEquals("62 movimenti in 47 righe", Principale_TransazioniVista.Quanti(47, 15, 0));
        assertEquals("2 movimenti in 1 riga, su 690 in archivio", Principale_TransazioniVista.Quanti(1, 1, 690));
        assertEquals("1 movimento", Principale_TransazioniVista.Quanti(1, 0, 0));
    }

    // ------------------------------------------------------------------------------------------------ token SCAM

    @Test
    void iTokenScamSiContanoConGliAltriFiltri() {
        String[] a = riga("2026-02-10 10:00", "DC", "", "", "premio **", "100", "0.00", "0.00"), b = riga("2026-03-10 10:00", "DC", "", "", "premio **", "100", "0.00", "0.00"), scambio = riga("2026-02-10 10:00", "SC", "ETH", "-1", "premio **", "100", "50", "0.00"), buono = riga("2026-02-10 10:00", "DC", "", "", "ETH", "1", "50", "0.00");
        List<MovimentoFiltrabile> l = List.of(a, b, scambio, buono).stream().map(v -> new MovimentoFiltrabile(v, Long.parseLong(v[1].substring(0, 10).replace("-", "")), "", true, false)).toList();
        FiltriMovimenti tutti = Principale_FiltriMovimenti.Nessuno(0, 99999999L);
        assertEquals(2, Principale_FiltriMovimenti.QuantiScam(l, tutti), "lo scambio con una moneta vera resta");
        assertEquals(2, Principale_FiltriMovimenti.QuantiScam(l, tutti.ConScam(true)), "lo stesso numero da accesa: è quanti ne nasconde");
        assertEquals(1, Principale_FiltriMovimenti.QuantiScam(l, tutti.ConPeriodo(20260201L, 20260228L)));
        assertTrue(tutti.ConScam(true).NascondiTokenScam() && !tutti.ConScam(true).ConScam(false).NascondiTokenScam());
        assertEquals(tutti, tutti.ConScam(true).ConScam(false), "gli altri criteri restano");
        //«Mostrali» li conta tutti, quindi li deve far vedere tutti: basta uno SCAM fra quelli da vedere
        try {
            DatabaseH2.Pers_Opzioni_Scrivi(Principale_FiltriMovimenti.OPZIONE_SCAM, "SI");
            assertTrue(Principale_FiltriMovimenti.ScamNascostiPer(List.of(scambio, buono)));
            assertFalse(Principale_FiltriMovimenti.ScamNascostiPer(List.of(buono, a)));
            assertFalse(Principale_FiltriMovimenti.ScamNascostiPer(List.<String[]>of(a)));
            assertTrue(Principale_FiltriMovimenti.ScamNascosti(), "la scelta dell'utente non cambia");
        } finally {
            DatabaseH2.Pers_Opzioni_Scrivi(Principale_FiltriMovimenti.OPZIONE_SCAM, "NO");
        }
        assertFalse(Principale_FiltriMovimenti.ScamNascostiPer(List.<String[]>of(buono)));
    }

    // ------------------------------------------------------------------------------------------------ la colonna

    @Test
    void laColonnaVaEVieneConLaScelta() {
        LayoutColonneMovimenti p = LayoutColonneMovimenti.predefinito();
        assertEquals(List.of(1, 3, 5, 10, 13, 15, 48, 17, 19, 44, 47), p.ConCommissioni(true).ordine(), "accanto al valore");
        assertTrue(p.Predefinito() && p.ConCommissioni(true).Predefinito());
        assertEquals(p.ordine(), p.ConCommissioni(true).ConCommissioni(false).ordine());
        assertEquals(List.of(1, 5, 10, 13, 21, 48, 19, 47), new LayoutColonneMovimenti(List.of(1, 5, 10, 13, 21, 19, 47), Map.of()).ConCommissioni(true).ordine(), "senza il valore, davanti alla plusvalenza");
        assertEquals(List.of(1, 5, 10, 13, 48), new LayoutColonneMovimenti(List.of(1, 5, 10, 13), Map.of()).ConCommissioni(true).ordine());
        LayoutColonneMovimenti spostata = new LayoutColonneMovimenti(List.of(1, 48, 5, 10, 13, 15), Map.of(48, 150));
        assertEquals(spostata.ordine(), LayoutColonneMovimenti.fromJson(spostata.toJson()).ConCommissioni(true).ordine(), "resta dove l'ha messa l'utente");
        assertFalse(spostata.Predefinito());
        assertFalse(LayoutColonneMovimenti.colonneOffribili().contains(48), "si toglie con il suo comando, non dalle colonne");
    }
}
