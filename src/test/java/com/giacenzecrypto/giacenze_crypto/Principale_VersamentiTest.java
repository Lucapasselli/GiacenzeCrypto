package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link Principale_Versamenti}: le regole del modello F24 per le imposte sulle cripto-attività, con importi inventati. Ogni soglia
 * e ogni codice è quello verificato sulle fonti in {@code Normativa/} (Risoluzioni 36/E del 2023 e 10/E del 2024, istruzioni
 * Redditi PF 2026).
 */
class Principale_VersamentiTest {

    private static final LocalDate PRIMA_DELLE_SCADENZE = LocalDate.of(2026, 6, 1);
    private static final LocalDate DOPO_LE_SCADENZE = LocalDate.of(2026, 12, 17);

    private static BigDecimal b(String s) {
        return new BigDecimal(s);
    }

    /** Confronto per valore: 100 e 100.00 sono lo stesso importo. */
    private static void uguali(String atteso, BigDecimal trovato) {
        assertNotNull(trovato);
        assertEquals(0, new BigDecimal(atteso).compareTo(trovato), "atteso " + atteso + " ma è " + trovato);
    }

    private static Principale_Versamenti.Dati dati(int anno, String rw8, String rt90, String plus) {
        return new Principale_Versamenti.Dati(anno, rw8 == null ? null : b(rw8), rt90 == null ? null : b(rt90),
                plus == null ? null : b(plus), "definitiva del 2026-05-01", "bozza del 2026-05-01");
    }

    private static Principale_Versamenti.Versamento pagato(String codice, int annoRiferimento, String importo) {
        return new Principale_Versamenti.Versamento(1, codice, annoRiferimento, LocalDate.of(2026, 5, 20), b(importo), "", 0);
    }

    private static Principale_Versamenti.Riga riga(List<Principale_Versamenti.Riga> righe, Principale_Versamenti.Voce v) {
        return righe.stream().filter(r -> r.voce() == v).findFirst().orElseThrow();
    }

    @Test
    void scadenzaChePiombaDiSabatoOdiDomenicaSlittaAlLunedi() {
        assertEquals(LocalDate.of(2025, 12, 1), Principale_Versamenti.Scadenza(2025, 11, 30), "30/11/2025 è una domenica");
        assertEquals(LocalDate.of(2024, 7, 1), Principale_Versamenti.Scadenza(2024, 6, 30), "30/06/2024 è una domenica");
        assertEquals(LocalDate.of(2026, 6, 30), Principale_Versamenti.Scadenza(2026, 6, 30), "30/06/2026 è un martedì");
        assertEquals(LocalDate.of(2026, 11, 30), Principale_Versamenti.Scadenza(2026, 11, 30), "30/11/2026 è un lunedì");
    }

    @Test
    void leScadenzeSonoQuelleDellAnnoDopoLaDichiarazione() {
        assertEquals(LocalDate.of(2026, 6, 30), Principale_Versamenti.Voce.SALDO_RW.scadenza(2025));
        assertEquals(LocalDate.of(2026, 6, 30), Principale_Versamenti.Voce.PRIMO_ACCONTO.scadenza(2025));
        assertEquals(LocalDate.of(2026, 11, 30), Principale_Versamenti.Voce.SECONDO_ACCONTO.scadenza(2025));
    }

    @Test
    void codiciEAnniDiRiferimento() {
        assertEquals("1715", Principale_Versamenti.Voce.SALDO_RT.codice);
        assertEquals("1727", Principale_Versamenti.Voce.SALDO_RW.codice);
        assertEquals("1728", Principale_Versamenti.Voce.PRIMO_ACCONTO.codice);
        assertEquals("1729", Principale_Versamenti.Voce.SECONDO_ACCONTO.codice);
        assertEquals(2025, Principale_Versamenti.Voce.SALDO_RT.annoRiferimento(2025));
        assertEquals(2025, Principale_Versamenti.Voce.SALDO_RW.annoRiferimento(2025));
        assertEquals(2026, Principale_Versamenti.Voce.PRIMO_ACCONTO.annoRiferimento(2025), "l'acconto è dell'anno dopo");
        assertEquals(2026, Principale_Versamenti.Voce.SECONDO_ACCONTO.annoRiferimento(2025));
    }

    @Test
    void campoRateazioneComeLaSchedaUfficiale() {
        assertEquals("0101", Principale_Versamenti.Voce.SALDO_RW.rateazione);
        assertEquals("0101", Principale_Versamenti.Voce.PRIMO_ACCONTO.rateazione);
        assertEquals("", Principale_Versamenti.Voce.SECONDO_ACCONTO.rateazione, "il 1729 non si compila");
        assertEquals("", Principale_Versamenti.Voce.SALDO_RT.rateazione, "nessuna fonte lo dice per il 1715");
    }

    @Test
    void accontoSottoLaSogliaDi52EuroNonSiVersa() {
        assertEquals(0, Principale_Versamenti.QuotaAcconto(Principale_Versamenti.Voce.PRIMO_ACCONTO, b("51")).signum());
        assertEquals(0, Principale_Versamenti.QuotaAcconto(Principale_Versamenti.Voce.SECONDO_ACCONTO, b("51")).signum());
    }

    @Test
    void accontoSotto25752EuroInUnaSolaRataSulSecondoCodice() {
        assertEquals(0, Principale_Versamenti.QuotaAcconto(Principale_Versamenti.Voce.PRIMO_ACCONTO, b("52")).signum());
        uguali("52", Principale_Versamenti.QuotaAcconto(Principale_Versamenti.Voce.SECONDO_ACCONTO, b("52")));
        assertEquals(0, Principale_Versamenti.QuotaAcconto(Principale_Versamenti.Voce.PRIMO_ACCONTO, b("257")).signum());
        uguali("257", Principale_Versamenti.QuotaAcconto(Principale_Versamenti.Voce.SECONDO_ACCONTO, b("257")));
    }

    @Test
    void accontoDa25752InPoiQuarantaESessanta() {
        //258 * 0,40 = 103,20 e il resto 154,80: la somma è sempre la base
        uguali("103.20", Principale_Versamenti.QuotaAcconto(Principale_Versamenti.Voce.PRIMO_ACCONTO, b("258")));
        uguali("154.80", Principale_Versamenti.QuotaAcconto(Principale_Versamenti.Voce.SECONDO_ACCONTO, b("258")));
        BigDecimal somma = Principale_Versamenti.QuotaAcconto(Principale_Versamenti.Voce.PRIMO_ACCONTO, b("1001"))
                .add(Principale_Versamenti.QuotaAcconto(Principale_Versamenti.Voce.SECONDO_ACCONTO, b("1001")));
        uguali("1001", somma);
    }

    @Test
    void bolloDaVersareConIlSaldoEGliAcconti() {
        var righe = Principale_Versamenti.Calcola(dati(2025, "500", null, null), List.of(), PRIMA_DELLE_SCADENZE);
        var saldo = riga(righe, Principale_Versamenti.Voce.SALDO_RW);
        uguali("500", saldo.dovuto());
        uguali("500", saldo.residuo());
        assertEquals(Principale_Versamenti.Stato.DA_VERSARE, saldo.stato());
        assertEquals(2025, saldo.annoRiferimento());
        var primo = riga(righe, Principale_Versamenti.Voce.PRIMO_ACCONTO);
        uguali("200.00", primo.dovuto());
        assertEquals(2026, primo.annoRiferimento());
        uguali("300.00", riga(righe, Principale_Versamenti.Voce.SECONDO_ACCONTO).dovuto());
    }

    @Test
    void gliAccontiVersatiNellAnnoSiTolgonoDalSaldo() {
        //RW8 col. 5 = col. 1 - col. 4: gli acconti dell'anno 2025 sono quelli con anno di riferimento 2025
        var pagamenti = List.of(pagato("1728", 2025, "120"), pagato("1729", 2025, "180"));
        var righe = Principale_Versamenti.Calcola(dati(2025, "500", null, null), pagamenti, PRIMA_DELLE_SCADENZE);
        uguali("200", riga(righe, Principale_Versamenti.Voce.SALDO_RW).dovuto());
        //gli stessi versamenti non contano per gli acconti del 2026, che hanno un altro anno di riferimento
        assertEquals(0, riga(righe, Principale_Versamenti.Voce.PRIMO_ACCONTO).versato().signum());
    }

    @Test
    void bolloCheNonSuperaDodiciEuroNonSiVersa() {
        var righe = Principale_Versamenti.Calcola(dati(2025, "12", null, null), List.of(), PRIMA_DELLE_SCADENZE);
        var saldo = riga(righe, Principale_Versamenti.Voce.SALDO_RW);
        assertEquals(Principale_Versamenti.Stato.NON_DOVUTO, saldo.stato());
        assertEquals(0, saldo.dovuto().signum());
        var tredici = Principale_Versamenti.Calcola(dati(2025, "13", null, null), List.of(), PRIMA_DELLE_SCADENZE);
        uguali("13", riga(tredici, Principale_Versamenti.Voce.SALDO_RW).dovuto());
    }

    @Test
    void accontiVersatiOltreIlDovutoDannoUnCreditoNonCompensato() {
        var pagamenti = List.of(pagato("1728", 2025, "700"));
        var saldo = riga(Principale_Versamenti.Calcola(dati(2025, "500", null, null), pagamenti, PRIMA_DELLE_SCADENZE),
                Principale_Versamenti.Voce.SALDO_RW);
        assertEquals(Principale_Versamenti.Stato.NON_DOVUTO, saldo.stato());
        assertTrue(saldo.nota().contains("Credito di 200"), saldo.nota());
    }

    @Test
    void saldoVersatoPerIntero() {
        var pagamenti = List.of(pagato("1727", 2025, "500"));
        var saldo = riga(Principale_Versamenti.Calcola(dati(2025, "500", null, null), pagamenti, DOPO_LE_SCADENZE),
                Principale_Versamenti.Voce.SALDO_RW);
        assertEquals(Principale_Versamenti.Stato.VERSATO, saldo.stato());
        assertEquals(0, saldo.residuo().signum());
    }

    @Test
    void versatoInPiuDelDovuto() {
        var pagamenti = List.of(pagato("1727", 2025, "520"));
        var saldo = riga(Principale_Versamenti.Calcola(dati(2025, "500", null, null), pagamenti, DOPO_LE_SCADENZE),
                Principale_Versamenti.Voce.SALDO_RW);
        assertEquals(Principale_Versamenti.Stato.IN_CREDITO, saldo.stato());
        uguali("-20", saldo.residuo());
    }

    @Test
    void residuoOltreLaScadenzaNonCalcolaIlRavvedimento() {
        var saldo = riga(Principale_Versamenti.Calcola(dati(2025, "500", null, null), List.of(), DOPO_LE_SCADENZE),
                Principale_Versamenti.Voce.SALDO_RW);
        assertEquals(Principale_Versamenti.Stato.SCADUTO, saldo.stato());
        assertTrue(saldo.nota().contains("Prepara l'F24"), saldo.nota());
    }

    @Test
    void residuoSottoIlMinimoDelRigoF24ResteDaDefinire() {
        var pagamenti = List.of(pagato("1727", 2025, "499.50"));
        var saldo = riga(Principale_Versamenti.Calcola(dati(2025, "500", null, null), pagamenti, PRIMA_DELLE_SCADENZE),
                Principale_Versamenti.Voce.SALDO_RW);
        assertEquals(Principale_Versamenti.Stato.DA_DEFINIRE, saldo.stato());
    }

    @Test
    void senzaWRWArchiviatoIlBolloELeAcconti() {
        var righe = Principale_Versamenti.Calcola(dati(2025, null, null, null), List.of(), PRIMA_DELLE_SCADENZE);
        for (var v : List.of(Principale_Versamenti.Voce.SALDO_RW, Principale_Versamenti.Voce.PRIMO_ACCONTO,
                Principale_Versamenti.Voce.SECONDO_ACCONTO)) {
            assertEquals(Principale_Versamenti.Stato.DA_DEFINIRE, riga(righe, v).stato(), v.name());
            assertNull(riga(righe, v).dovuto());
        }
    }

    @Test
    void imposteSostitutivaSenzaRT90ChiedeIlValoreEMostraLaStimaSoloPerIl2025() {
        var r2025 = riga(Principale_Versamenti.Calcola(dati(2025, "500", null, "1000.00"), List.of(), PRIMA_DELLE_SCADENZE),
                Principale_Versamenti.Voce.SALDO_RT);
        assertEquals(Principale_Versamenti.Stato.DA_DEFINIRE, r2025.stato());
        assertTrue(r2025.nota().contains("RT90"), r2025.nota());
        assertTrue(r2025.nota().contains("260 euro"), "26% di 1000: " + r2025.nota());
        assertTrue(r2025.nota().contains("RT43"), "dice cosa la stima non comprende: " + r2025.nota());
        var r2024 = riga(Principale_Versamenti.Calcola(dati(2024, "500", null, "1000.00"), List.of(), PRIMA_DELLE_SCADENZE),
                Principale_Versamenti.Voce.SALDO_RT);
        assertFalse(r2024.nota().contains("Stima"), "nel 2024 c'era la soglia dei 2.000 euro: " + r2024.nota());
    }

    @Test
    void stimaSenzaPlusvalenzaNegativa() {
        assertEquals(0, Principale_Versamenti.StimaRT(2025, b("-300")).signum());
        assertNull(Principale_Versamenti.StimaRT(2025, null));
        assertNull(Principale_Versamenti.StimaRT(2026, b("1000")));
    }

    @Test
    void imposteSostitutivaDaRT90ScrittoDallUtente() {
        var righe = Principale_Versamenti.Calcola(dati(2025, "500", "300", "1000"), List.of(pagato("1715", 2025, "100")),
                PRIMA_DELLE_SCADENZE);
        var rt = riga(righe, Principale_Versamenti.Voce.SALDO_RT);
        uguali("300", rt.dovuto());
        uguali("100", rt.versato());
        uguali("200", rt.residuo());
        assertEquals(Principale_Versamenti.Stato.DA_VERSARE, rt.stato());
    }

    @Test
    void perLImpostaSostitutivaNonVaIlLimiteDiDodiciEuro() {
        //le istruzioni danno i 12 euro solo per Irpef, addizionali e bollo: per RT90 vale solo il minimo di 1,03 euro del rigo F24
        var cinque = riga(Principale_Versamenti.Calcola(dati(2025, "500", "5", null), List.of(), PRIMA_DELLE_SCADENZE),
                Principale_Versamenti.Voce.SALDO_RT);
        uguali("5", cinque.dovuto());
        assertEquals(Principale_Versamenti.Stato.DA_VERSARE, cinque.stato());
        var zero = riga(Principale_Versamenti.Calcola(dati(2025, "500", "0", null), List.of(), PRIMA_DELLE_SCADENZE),
                Principale_Versamenti.Voce.SALDO_RT);
        assertEquals(Principale_Versamenti.Stato.NON_DOVUTO, zero.stato());
    }

    @Test
    void accontoNonDovutoSottoLaSogliaDichiaraIlMotivo() {
        var righe = Principale_Versamenti.Calcola(dati(2025, "51", null, null), List.of(), PRIMA_DELLE_SCADENZE);
        assertEquals(Principale_Versamenti.Stato.NON_DOVUTO, riga(righe, Principale_Versamenti.Voce.PRIMO_ACCONTO).stato());
        assertEquals(Principale_Versamenti.Stato.NON_DOVUTO, riga(righe, Principale_Versamenti.Voce.SECONDO_ACCONTO).stato());
        assertTrue(riga(righe, Principale_Versamenti.Voce.SECONDO_ACCONTO).nota().contains("52 euro"));
    }

    @Test
    void accontoInUnaRataSolaDichiaraDoveVa() {
        var righe = Principale_Versamenti.Calcola(dati(2025, "100", null, null), List.of(), PRIMA_DELLE_SCADENZE);
        var primo = riga(righe, Principale_Versamenti.Voce.PRIMO_ACCONTO);
        assertEquals(Principale_Versamenti.Stato.NON_DOVUTO, primo.stato());
        assertTrue(primo.nota().contains("1729"), primo.nota());
        uguali("100.00", riga(righe, Principale_Versamenti.Voce.SECONDO_ACCONTO).dovuto());
    }

    @Test
    void pagamentiDiUnAltroCodiceOAnnoNonContano() {
        var pagamenti = List.of(pagato("1727", 2024, "500"), pagato("4043", 2025, "500"));
        var saldo = riga(Principale_Versamenti.Calcola(dati(2025, "500", null, null), pagamenti, PRIMA_DELLE_SCADENZE),
                Principale_Versamenti.Voce.SALDO_RW);
        assertEquals(0, saldo.versato().signum());
        uguali("500", saldo.residuo());
    }

    @Test
    void anniSupportati() {
        assertFalse(Principale_Versamenti.AnnoSupportato(2022));
        assertTrue(Principale_Versamenti.AnnoSupportato(2023));
        assertTrue(Principale_Versamenti.AnnoSupportato(2025));
        assertFalse(Principale_Versamenti.AnnoSupportato(2026));
    }

    private static Dichiarazioni.Dichiarazione archiviata(Dichiarazioni.Famiglia fam, String anno, String creata, boolean definitiva,
            String voce, String valore) {
        Dichiarazioni.Dichiarazione d = new Dichiarazioni.Dichiarazione();
        d.Fam = fam;
        d.Anno = anno;
        d.Creata = creata;
        d.Definitiva = definitiva;
        d.Totali.put(voce, valore);
        return d;
    }

    @Test
    void daLArchivioPrendeLaDefinitivaAnchePiuVecchiaAltrimentiLaPiuRecente() {
        List<Dichiarazioni.Dichiarazione> elenco = new ArrayList<>();
        elenco.add(archiviata(Dichiarazioni.Famiglia.RW, "2025", "2026-05-10 10:00:00", false, Principale_Dichiarazioni.TOT_RW_IC, "999"));
        elenco.add(archiviata(Dichiarazioni.Famiglia.RW, "2025", "2026-05-01 10:00:00", true, Principale_Dichiarazioni.TOT_RW_IC, "500"));
        elenco.add(archiviata(Dichiarazioni.Famiglia.RW, "2024", "2026-05-01 10:00:00", true, Principale_Dichiarazioni.TOT_RW_IC, "111"));
        elenco.add(archiviata(Dichiarazioni.Famiglia.RT, "2025", "2026-04-01 10:00:00", false, Principale_Dichiarazioni.TOT_RT_PLUS, "10"));
        elenco.add(archiviata(Dichiarazioni.Famiglia.RT, "2025", "2026-04-20 10:00:00", false, Principale_Dichiarazioni.TOT_RT_PLUS, "20"));
        var d = Principale_Versamenti.LeggiDati(2025, null, elenco);
        uguali("500", d.rw8Colonna1());
        uguali("20", d.plusvalenzaRT());
        assertTrue(d.fonteRW().startsWith("definitiva"));
        assertTrue(d.fonteRT().startsWith("bozza"));
    }

    @Test
    void senzaDichiarazioniArchiviateIDatiMancano() {
        var d = Principale_Versamenti.LeggiDati(2025, null, List.of());
        assertNull(d.rw8Colonna1());
        assertNull(d.plusvalenzaRT());
        assertEquals("non archiviata", d.fonteRW());
    }

    @Test
    void totaleIllegibileComeSeNonCiFosse() {
        List<Dichiarazioni.Dichiarazione> elenco = List.of(
                archiviata(Dichiarazioni.Famiglia.RW, "2025", "2026-05-01 10:00:00", true, Principale_Dichiarazioni.TOT_RW_IC, "n.d."));
        assertNull(Principale_Versamenti.LeggiDati(2025, null, elenco).rw8Colonna1());
    }

    // ---- proroga di trenta giorni con la maggiorazione dello 0,40%

    @Test
    void laScadenzaLungaESuiTrentaGiorniDopoSpostataAlLunedi() {
        assertEquals(LocalDate.of(2026, 7, 30), Principale_Versamenti.Voce.SALDO_RW.scadenzaLunga(2025));   // 30/06 + 30
        assertEquals(LocalDate.of(2024, 7, 31), Principale_Versamenti.Voce.SALDO_RW.scadenzaLunga(2023));   // 01/07/2024 + 30
        assertEquals(LocalDate.of(2028, 7, 31), Principale_Versamenti.Voce.SALDO_RW.scadenzaLunga(2027));   // 30/07/2028 è una domenica
    }

    @Test
    void soloIlSaldoEIlPrimoAccontoHannoLaProroga() {
        assertTrue(Principale_Versamenti.Voce.SALDO_RT.proroga);
        assertTrue(Principale_Versamenti.Voce.SALDO_RW.proroga);
        assertTrue(Principale_Versamenti.Voce.PRIMO_ACCONTO.proroga);
        assertFalse(Principale_Versamenti.Voce.SECONDO_ACCONTO.proroga, "il secondo acconto è di novembre");
        assertNull(Principale_Versamenti.Voce.SECONDO_ACCONTO.scadenzaLunga(2025));
    }

    @Test
    void laMaggiorazioneSiCalcolaAlCentesimo() {
        uguali("502.00", Principale_Versamenti.Maggiorata(b("500")));
        uguali("123.49", Principale_Versamenti.Maggiorata(b("123")));   // 123,492
        uguali("200.80", Principale_Versamenti.Maggiorata(b("200")));
        uguali("1.00", Principale_Versamenti.Maggiorata(b("1")));       // 1,004
    }

    @Test
    void fraLaScadenzaEIlTrentesimoGiornoIlRigoEInProroga() {
        var righe = Principale_Versamenti.Calcola(dati(2025, "500", "123", null), List.of(), LocalDate.of(2026, 7, 10));
        assertEquals(Principale_Versamenti.Stato.IN_PROROGA, riga(righe, Principale_Versamenti.Voce.SALDO_RT).stato());
        assertEquals(Principale_Versamenti.Stato.IN_PROROGA, riga(righe, Principale_Versamenti.Voce.SALDO_RW).stato());
        assertEquals(Principale_Versamenti.Stato.IN_PROROGA, riga(righe, Principale_Versamenti.Voce.PRIMO_ACCONTO).stato());
        assertTrue(riga(righe, Principale_Versamenti.Voce.SALDO_RT).nota().contains("30/07/2026"), riga(righe, Principale_Versamenti.Voce.SALDO_RT).nota());
        //Il secondo acconto non ha la proroga ed è ancora nei termini
        assertEquals(Principale_Versamenti.Stato.DA_VERSARE, riga(righe, Principale_Versamenti.Voce.SECONDO_ACCONTO).stato());
    }

    @Test
    void dopoIlTrentesimoGiornoIlRigoEScadutoEDiceDaDoveParteIlRavvedimento() {
        var righe = Principale_Versamenti.Calcola(dati(2025, "500", "123", null), List.of(), LocalDate.of(2026, 7, 31));
        var rt = riga(righe, Principale_Versamenti.Voce.SALDO_RT);
        assertEquals(Principale_Versamenti.Stato.SCADUTO, rt.stato());
        assertTrue(rt.nota().contains("dal 30/06/2026") && rt.nota().contains("non è stato versato niente"), rt.nota());
        assertFalse(rt.termineLungo());
        //con una parte versata nel termine lungo il ritardo parte da lì
        var parte = new Principale_Versamenti.Versamento(1, "1715", 2025, LocalDate.of(2026, 7, 20), b("50.20"), "", 0, b("0.20"));
        rt = riga(Principale_Versamenti.Calcola(dati(2025, "500", "123", null), List.of(parte), LocalDate.of(2026, 7, 31)), Principale_Versamenti.Voce.SALDO_RT);
        assertTrue(rt.termineLungo());
        assertEquals(LocalDate.of(2026, 7, 30), rt.decorrenza());
        assertTrue(rt.nota().contains("dal 30/07/2026"), rt.nota());
        uguali("73", rt.residuo());
        assertEquals(Principale_Versamenti.Stato.DA_VERSARE, riga(righe, Principale_Versamenti.Voce.SECONDO_ACCONTO).stato());
    }

    @Test
    void laMaggiorazioneNonEImpostaVersata() {
        //primo acconto da 200 versato a luglio con lo 0,40%: 200,80 di cui 0,80
        var p = new Principale_Versamenti.Versamento(1, "1728", 2025, LocalDate.of(2025, 7, 20), b("200.80"), "", 0, b("0.80"));
        uguali("200", p.tributo());
        uguali("200", Principale_Versamenti.AccontiBollo(List.of(p), 2025));
        //lo stesso importo senza dirlo resta tutto acconto: 200,80 che in dichiarazione è 201
        var senza = new Principale_Versamenti.Versamento(1, "1728", 2025, LocalDate.of(2025, 7, 20), b("200.80"), "", 0);
        uguali("200.80", senza.tributo());
    }

    @Test
    void unRigoPagatoConLaMaggiorazioneRisultaVersatoENonInCredito() {
        var p = new Principale_Versamenti.Versamento(1, "1715", 2025, LocalDate.of(2026, 7, 20), b("1004"), "", 0, b("4"));
        var rt = riga(Principale_Versamenti.Calcola(dati(2025, "500", "1000", null), List.of(p), LocalDate.of(2026, 8, 1)), Principale_Versamenti.Voce.SALDO_RT);
        assertEquals(Principale_Versamenti.Stato.VERSATO, rt.stato());
        uguali("0", rt.residuo());
        uguali("1000", rt.versato());
    }

    @Test
    void laMaggiorazionePropostaDipendeDalCodiceEDallaData() {
        LocalDate luglio = LocalDate.of(2026, 7, 20);
        uguali("4.00", Principale_Versamenti.MaggiorazioneProposta("1715", 2025, luglio, b("1004"), List.of()));
        uguali("0.40", Principale_Versamenti.MaggiorazioneProposta("1728", 2026, luglio, b("100.40"), List.of()));
        uguali("0", Principale_Versamenti.MaggiorazioneProposta("1715", 2025, LocalDate.of(2026, 6, 30), b("1004"), List.of()));
        uguali("0", Principale_Versamenti.MaggiorazioneProposta("1729", 2026, LocalDate.of(2026, 12, 5), b("1004"), List.of()));
        //dopo il termine lungo: niente se non si era versato niente, sì se il primo versamento era nel termine lungo
        LocalDate agosto = LocalDate.of(2026, 8, 10);
        uguali("0", Principale_Versamenti.MaggiorazioneProposta("1715", 2025, agosto, b("301.20"), List.of()));
        var primo = new Principale_Versamenti.Versamento(1, "1715", 2025, luglio, b("100.40"), "", 0, b("0.40"));
        uguali("1.20", Principale_Versamenti.MaggiorazioneProposta("1715", 2025, agosto, b("301.20"), List.of(primo)));
        uguali("0", Principale_Versamenti.MaggiorazioneProposta("1715", 2025, luglio, null, List.of()));
    }

    @Test
    void ilTrentesimoGiornoEAncoraInProroga() {
        var righe = Principale_Versamenti.Calcola(dati(2025, "500", "123", null), List.of(), LocalDate.of(2026, 7, 30));
        assertEquals(Principale_Versamenti.Stato.IN_PROROGA, riga(righe, Principale_Versamenti.Voce.SALDO_RW).stato());
    }

    // =================================================================================================
    // RW8 colonne 2, 3 e 6 (istruzioni Redditi PF 2026, fascicolo 2): colonna 1 - colonna 2 + colonna 3 - colonna 4
    // =================================================================================================
    private static Principale_Versamenti.Dati conColonne(Principale_Versamenti.Dati d, String col2, String col3) {
        return d.ConColonneRw8(col2 == null ? null : b(col2), col3 == null ? null : b(col3));
    }

    @Test
    void rw8ConLeColonne2E3() {
        //300 - 50 + 20 - (80 + 120) = 70
        var pagamenti = List.of(pagato("1728", 2025, "80"), pagato("1729", 2025, "120"));
        var d = conColonne(dati(2025, "300", null, null), "50", "20");
        var saldo = riga(Principale_Versamenti.Calcola(d, pagamenti, LocalDate.of(2026, 5, 1)), Principale_Versamenti.Voce.SALDO_RW);
        uguali("70", saldo.dovuto());
        assertTrue(saldo.nota().contains("col. 2 50") && saldo.nota().contains("col. 3 20"), saldo.nota());
        uguali("0", Principale_Versamenti.CreditoRw8(d, pagamenti));
    }

    @Test
    void senzaLeColonne2E3SiComportaComePrimaEloDice() {
        var saldo = riga(Principale_Versamenti.Calcola(dati(2025, "300", null, null), List.of(), LocalDate.of(2026, 5, 1)),
                Principale_Versamenti.Voce.SALDO_RW);
        uguali("300", saldo.dovuto());
        assertTrue(saldo.nota().contains("colonne 2 e 3 non sono scritte e contano zero"), saldo.nota());
    }

    @Test
    void rw8NegativoEUnCreditoInColonna6() {
        //100 - 150 + 0 - 0 = -50: credito di 50, niente da versare
        var d = conColonne(dati(2025, "100", null, null), "150", null);
        var saldo = riga(Principale_Versamenti.Calcola(d, List.of(), LocalDate.of(2026, 5, 1)), Principale_Versamenti.Voce.SALDO_RW);
        uguali("0", saldo.dovuto());
        assertTrue(saldo.nota().contains("Credito di 50 euro in colonna 6"), saldo.nota());
        uguali("50", Principale_Versamenti.CreditoRw8(d, List.of()));
    }

    @Test
    void ilCreditoDiUnAnnoEPropostoComeColonna2DellAnnoDopo() {
        //2024: colonna 1 = 200, acconti versati nel 2024 = 260 (100 + 160): 200 - 260 = -60, credito di 60
        var pagamenti = List.of(pagato("1728", 2024, "100"), pagato("1729", 2024, "160"));
        var prima = dati(2024, "200", null, null);
        var p = Principale_Versamenti.ProponiColonna2(prima, pagamenti);
        uguali("60", p.importo());
        assertFalse(p.daConfermare(), "il W/RW dell'anno prima e' definitivo");
        assertTrue(p.nota().contains("RX27 colonna 4"), p.nota());
        //e con la colonna 2 scritta nel 2025 il saldo scende di 60
        var d = conColonne(dati(2025, "300", null, null), p.importo().toPlainString(), null);
        uguali("240", riga(Principale_Versamenti.Calcola(d, List.of(), LocalDate.of(2026, 5, 1)), Principale_Versamenti.Voce.SALDO_RW).dovuto());
    }

    @Test
    void laColonna2DellAnnoDopoTieneContoDelleSueColonne2E3() {
        //2024: 200 - 30 + 10 - 160 = 20 di debito, nessun credito da riportare
        var pagamenti = List.of(pagato("1729", 2024, "160"));
        var prima = conColonne(dati(2024, "200", null, null), "30", "10");
        uguali("0", Principale_Versamenti.ProponiColonna2(prima, pagamenti).importo());
        //con 100 di colonna 2 invece: 200 - 100 + 10 - 160 = -50, credito di 50
        uguali("50", Principale_Versamenti.ProponiColonna2(conColonne(dati(2024, "200", null, null), "100", "10"), pagamenti).importo());
    }

    @Test
    void ilRimborsoSiTogliedalCreditoRiportatoComeColonna2() {
        //credito 2024 di 60, di cui 40 chiesti a rimborso in RX27 colonna 4: nel 2025 si riportano 20
        var pagamenti = List.of(pagato("1728", 2024, "100"), pagato("1729", 2024, "160"));
        var prima = dati(2024, "200", null, null);
        var p = Principale_Versamenti.ProponiColonna2(prima, pagamenti, b("40"));
        uguali("20", p.importo());
        assertTrue(p.nota().contains("40") && p.nota().contains("RX27 colonna 4") && p.nota().contains("colonna 3"), p.nota());
        //senza la risposta resta tutto il credito, e la nota dice che non si sa
        var senza = Principale_Versamenti.ProponiColonna2(prima, pagamenti, null);
        uguali("60", senza.importo());
        assertTrue(senza.nota().contains("non sa"), senza.nota());
        //un rimborso uguale o maggiore del credito non lo porta sotto zero
        uguali("0", Principale_Versamenti.ProponiColonna2(prima, pagamenti, b("60")).importo());
        uguali("0", Principale_Versamenti.ProponiColonna2(prima, pagamenti, b("100")).importo());
    }

    @Test
    void laRigaDeiRedditiFinanziariUsaRt74ConIlCodice1100() {
        var d = dati(2025, "100", "0", null).ConRt74(b("400"));
        var righe = Principale_Versamenti.Calcola(d, List.of(), LocalDate.of(2026, 5, 1));
        var fin = riga(righe, Principale_Versamenti.Voce.SALDO_FIN);
        assertEquals("1100", fin.voce().codice);
        assertEquals("0101", fin.voce().rateazione);
        assertEquals(2025, fin.annoRiferimento());
        assertEquals(LocalDate.of(2026, 6, 30), fin.scadenza());
        assertNotNull(fin.scadenzaLunga(), "come il saldo dell'RT: 30 giorni con la maggiorazione dello 0,40%");
        uguali("400", fin.dovuto());
        assertEquals(Principale_Versamenti.Stato.DA_VERSARE, fin.stato());
        //versato per intero
        var versato = riga(Principale_Versamenti.Calcola(d, List.of(pagato("1100", 2025, "400")), LocalDate.of(2026, 5, 1)), Principale_Versamenti.Voce.SALDO_FIN);
        assertEquals(Principale_Versamenti.Stato.VERSATO, versato.stato());
        //sotto il minimo del rigo F24 non si versa
        uguali("0", riga(Principale_Versamenti.Calcola(dati(2025, "100", "0", null).ConRt74(b("0.50")), List.of(), LocalDate.of(2026, 5, 1)),
                Principale_Versamenti.Voce.SALDO_FIN).dovuto());
    }

    @Test
    void senzaRt74LaRigaNonDaFastidio() {
        var righe = Principale_Versamenti.Calcola(dati(2025, "100", "0", null), List.of(), LocalDate.of(2026, 5, 1));
        var fin = riga(righe, Principale_Versamenti.Voce.SALDO_FIN);
        assertEquals(Principale_Versamenti.Stato.NON_DOVUTO, fin.stato());
        assertTrue(fin.nota().startsWith(Principale_Versamenti.NOTA_RT74_ASSENTE), fin.nota());
        //e non compare fra le righe escluse dal modello F24
        var prep = Principale_Versamenti.PreparaModelli(righe, LocalDate.of(2026, 5, 1), false);
        assertTrue(prep.escluse().stream().noneMatch(e -> e.riga().voce() == Principale_Versamenti.Voce.SALDO_FIN));
    }

    @Test
    void ilRigoDeiRedditiFinanziariEntraNelModelloF24() {
        var d = dati(2025, "100", "0", null).ConRt74(b("400"));
        var righe = Principale_Versamenti.Calcola(d, List.of(), LocalDate.of(2026, 6, 1));
        var prep = Principale_Versamenti.PreparaModelli(righe, LocalDate.of(2026, 6, 1), false);
        var modello = prep.modelli().get(0);
        var r1100 = modello.righiF24().stream().filter(x -> x.codice().equals("1100")).findFirst().orElseThrow();
        assertEquals("0101", r1100.rateazione());
        assertEquals(2025, r1100.annoRiferimento());
        uguali("400", r1100.importo());
    }

    @Test
    void senzaIlWRwDellAnnoPrimaNonSiProponeNiente() {
        var p = Principale_Versamenti.ProponiColonna2(dati(2024, null, null, null), List.of());
        assertNull(p.importo());
        assertTrue(p.nota().contains("Manca il W/RW archiviato del 2024"), p.nota());
    }

    @Test
    void unaBozzaDellAnnoPrimaDaConfermare() {
        var bozza = new Principale_Versamenti.Dati(2024, b("100"), null, null, "bozza del 2026-01-10", "non archiviata");
        var p = Principale_Versamenti.ProponiColonna2(bozza, List.of(pagato("1728", 2024, "150")));
        uguali("50", p.importo());
        assertTrue(p.daConfermare());
        assertTrue(p.nota().contains("non è una dichiarazione definitiva"), p.nota());
    }

    @Test
    void ilBolloSottoLaSogliaDi12EuroNonSiVersaMaLaColonna5ResteCalcolata() {
        var saldo = riga(Principale_Versamenti.Calcola(dati(2025, "10", null, null), List.of(), LocalDate.of(2026, 5, 1)),
                Principale_Versamenti.Voce.SALDO_RW);
        uguali("0", saldo.dovuto());
        assertTrue(saldo.nota().contains("Non si versa se non supera 12 euro"), saldo.nota());
    }
}
