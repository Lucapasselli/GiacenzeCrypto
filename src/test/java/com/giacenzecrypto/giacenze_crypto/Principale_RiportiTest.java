package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * I riporti delle minusvalenze ({@link Principale_Riporti}), con valori fatti a mano. Difendono:
 * <ul>
 *   <li><b>due gruppi che non si compensano</b>: le minusvalenze cripto dal 2023 si usano solo contro le plusvalenze cripto dal 2023,
 *       quelle dei redditi finanziari (derivati e cripto fino al 2022) solo contro i redditi finanziari;</li>
 *   <li>la soglia dei 2.000 euro del 2023 e 2024 sulle cripto (2.500 euro: si riportano 500, come nella Circolare 30/E) e sulle loro
 *       plusvalenze, e la sua assenza dal 2025 e nel gruppo finanziario;</li>
 *   <li>i quattro anni di riporto: l'anno 2022 si usa fino al 2026, quello del 2025 fino al 2029;</li>
 *   <li>che senza l'indicazione in dichiarazione non si riporta niente;</li>
 *   <li>l'uso proposto dal più vecchio, senza superare la plusvalenza, senza contare l'uso già registrato nello stesso anno;</li>
 *   <li>la catena dei righi RT57, RT43, RT88, RT89, RT45, RT90 in euro interi, e dove non si calcola;</li>
 *   <li>le perdite lette dalle dichiarazioni archiviate: definitiva uguale a indicata, gruppo giusto, anni già registrati saltati.</li>
 * </ul>
 */
class Principale_RiportiTest {

    private static final Principale_Riporti.Gruppo CR = Principale_Riporti.Gruppo.CRIPTO;
    private static final Principale_Riporti.Gruppo FIN = Principale_Riporti.Gruppo.FINANZIARIO;

    private static BigDecimal d(String s) {
        return new BigDecimal(s);
    }

    private static Principale_Riporti.Minusvalenza minus(int id, Principale_Riporti.Gruppo g, int origine, String riportabile, boolean indicata) {
        return new Principale_Riporti.Minusvalenza(id, g, origine, d(riportabile).max(d("0")), d(riportabile), indicata, "prova", "");
    }

    private static Principale_Riporti.Utilizzo uso(int minusId, int anno, String importo) {
        return new Principale_Riporti.Utilizzo(0, minusId, anno, d(importo), "");
    }

    // ------------------------------------------------------------------------------------------ regole

    @Test
    void laSogliaDelDuemilaSullaPerditaCriptoDelDuemilaventitreEVentiquattro() {
        //Circolare 30/E: 2.500 euro di minusvalenza, si riportano 500
        assertEquals(0, d("500").compareTo(Principale_Riporti.Riportabile(CR, 2023, d("-2500"))));
        assertEquals(0, d("0.01").compareTo(Principale_Riporti.Riportabile(CR, 2024, d("-2000.01"))));
        assertEquals(0, d("0").compareTo(Principale_Riporti.Riportabile(CR, 2023, d("-2000"))));
        assertEquals(0, d("0").compareTo(Principale_Riporti.Riportabile(CR, 2024, d("-1500"))));
    }

    @Test
    void senzaSogliaDalDuemilaventicinqueENelGruppoFinanziario() {
        assertEquals(0, d("300").compareTo(Principale_Riporti.Riportabile(CR, 2025, d("-300"))));
        assertEquals(0, d("2500").compareTo(Principale_Riporti.Riportabile(CR, 2026, d("-2500"))));
        //I derivati e le cripto fino al 2022 non hanno la soglia, nemmeno nel 2023 e 2024
        assertEquals(0, d("812.50").compareTo(Principale_Riporti.Riportabile(FIN, 2022, d("-812.50"))));
        assertEquals(0, d("2500").compareTo(Principale_Riporti.Riportabile(FIN, 2023, d("-2500"))));
        assertEquals(0, d("300").compareTo(Principale_Riporti.Riportabile(FIN, 2024, d("-300"))));
    }

    @Test
    void unGuadagnoONessunDatoNonSiRiporta() {
        assertEquals(0, BigDecimal.ZERO.compareTo(Principale_Riporti.Riportabile(CR, 2025, d("100"))));
        assertEquals(0, BigDecimal.ZERO.compareTo(Principale_Riporti.Riportabile(CR, 2025, BigDecimal.ZERO)));
        assertEquals(0, BigDecimal.ZERO.compareTo(Principale_Riporti.Riportabile(FIN, 2025, null)));
    }

    @Test
    void laPlusvalenzaCriptoDelDuemilaventitreEVentiquattroContaSoloOltreIDuemila() {
        assertEquals(0, d("500").compareTo(Principale_Riporti.Base(CR, 2023, d("2500"))));
        assertEquals(0, d("0").compareTo(Principale_Riporti.Base(CR, 2024, d("1900"))));
        assertEquals(0, d("2400.40").compareTo(Principale_Riporti.Base(CR, 2025, d("2400.40"))));
        assertEquals(0, BigDecimal.ZERO.compareTo(Principale_Riporti.Base(CR, 2025, d("-50"))));
        assertEquals(0, BigDecimal.ZERO.compareTo(Principale_Riporti.Base(CR, 2025, null)));
        //Nel gruppo finanziario la soglia non c'è mai
        assertEquals(0, d("300").compareTo(Principale_Riporti.Base(FIN, 2024, d("300"))));
        assertEquals(0, d("300").compareTo(Principale_Riporti.Base(FIN, 2022, d("300"))));
    }

    @Test
    void quattroAnniDopoQuelloDiOrigineEIlGruppoDelleCripto() {
        assertEquals(2026, Principale_Riporti.UltimoAnno(2022));
        assertEquals(2029, Principale_Riporti.UltimoAnno(2025));
        assertEquals(FIN, Principale_Riporti.GruppoDelRisultatoCripto(2022), "fino al 2022 le cripto stavano nei redditi finanziari");
        assertEquals(CR, Principale_Riporti.GruppoDelRisultatoCripto(2023));
    }

    @Test
    void ilRisultatoFinanziarioFinoAl2022IncludeLeCripto() {
        //2022: cripto -812,50 e derivati +100 si sommano nello stesso gruppo
        assertEquals(0, d("-712.50").compareTo(Principale_Riporti.NettoFinanziario(2022, d("-812.50"), d("100"), null)));
        //2024: le cripto sono un altro gruppo e non entrano
        assertEquals(0, d("100").compareTo(Principale_Riporti.NettoFinanziario(2024, d("-812.50"), d("100"), null)));
        assertEquals(0, d("150").compareTo(Principale_Riporti.NettoFinanziario(2024, null, d("100"), d("50"))));
        assertNull(Principale_Riporti.NettoFinanziario(2024, d("-812.50"), null, null), "senza derivati né altri redditi non si conosce niente");
        assertEquals(0, d("-812.50").compareTo(Principale_Riporti.NettoFinanziario(2022, d("-812.50"), null, null)));
    }

    // ------------------------------------------------------------------------------------------ stato

    @Test
    void lostatoDipendeDaIndicazioneAnniEUso() {
        List<Principale_Riporti.Utilizzo> nessuno = List.of();
        assertEquals(Principale_Riporti.Stato.NON_INDICATA, Principale_Riporti.StatoNell(2025, minus(1, FIN, 2022, "812.50", false), nessuno));
        assertEquals(Principale_Riporti.Stato.NIENTE_DA_RIPORTARE, Principale_Riporti.StatoNell(2025, minus(1, CR, 2023, "0", true), nessuno));
        assertEquals(Principale_Riporti.Stato.NON_ANCORA, Principale_Riporti.StatoNell(2022, minus(1, FIN, 2022, "10", true), nessuno));
        assertEquals(Principale_Riporti.Stato.DISPONIBILE, Principale_Riporti.StatoNell(2026, minus(1, FIN, 2022, "10", true), nessuno));
        assertEquals(Principale_Riporti.Stato.SCADUTA, Principale_Riporti.StatoNell(2027, minus(1, FIN, 2022, "10", true), nessuno));
        //Esaurita in un altro anno: non c'è più niente. Esaurita nello stesso anno scelto: non conta, si ripropone da capo
        assertEquals(Principale_Riporti.Stato.ESAURITA, Principale_Riporti.StatoNell(2026, minus(1, FIN, 2022, "10", true), List.of(uso(1, 2024, "10"))));
        assertEquals(Principale_Riporti.Stato.DISPONIBILE, Principale_Riporti.StatoNell(2026, minus(1, FIN, 2022, "10", true), List.of(uso(1, 2026, "10"))));
    }

    // ------------------------------------------------------------------------------------------ proposta

    @Test
    void laMinusvalenzaCriptoDelDuemilaventidueNonSiUsaControLePlusvalenzeCriptoDelDuemilaventicinque() {
        //Esempio con cifre inventate: perdita cripto 2022 di 812,50 (gruppo finanziario), plusvalenza cripto 2025 di 2.400,40: nel gruppo cripto non si usa niente
        List<Principale_Riporti.Minusvalenza> m = List.of(minus(1, FIN, 2022, "812.50", true));
        Principale_Riporti.Proposta cripto = Principale_Riporti.Proponi(CR, 2025, d("2400.40"), m, List.of());
        assertTrue(cripto.righe().isEmpty());
        assertEquals(0, BigDecimal.ZERO.compareTo(cripto.totale()));
        assertEquals(0, d("2400.40").compareTo(cripto.restante()), "tutta la plusvalenza resta da tassare");
    }

    @Test
    void laMinusvalenzaCriptoDelDuemilaventidueSiUsaControIDerivati() {
        //Nel 2025 i derivati chiudono con +300: la perdita cripto 2022 (gruppo finanziario) ne usa 300 e ne restano 512,50
        List<Principale_Riporti.Minusvalenza> m = List.of(minus(1, FIN, 2022, "812.50", true));
        Principale_Riporti.Proposta fin = Principale_Riporti.Proponi(FIN, 2025, d("300"), m, List.of());
        assertEquals(1, fin.righe().size());
        assertEquals(0, d("300").compareTo(fin.totale()));
        assertEquals(0, d("812.50").compareTo(fin.righe().get(0).disponibile()));
        assertEquals(0, BigDecimal.ZERO.compareTo(fin.restante()));
    }

    @Test
    void ognunoSiUsaNelSuoGruppoEIDueGruppiNonSiMescolano() {
        List<Principale_Riporti.Minusvalenza> m = List.of(minus(1, CR, 2024, "700", true), minus(2, FIN, 2024, "900", true));
        Principale_Riporti.Proposta cripto = Principale_Riporti.Proponi(CR, 2025, d("5000"), m, List.of());
        Principale_Riporti.Proposta fin = Principale_Riporti.Proponi(FIN, 2025, d("5000"), m, List.of());
        assertEquals(1, cripto.righe().size());
        assertEquals(0, d("700").compareTo(cripto.totale()));
        assertEquals(1, fin.righe().size());
        assertEquals(0, d("900").compareTo(fin.totale()));
    }

    @Test
    void siUsaIlPiuVecchioPerPrimoESiFermaAllaPlusvalenza() {
        List<Principale_Riporti.Minusvalenza> m = List.of(minus(3, CR, 2024, "1000", true), minus(1, CR, 2023, "540", true), minus(2, CR, 2023, "500", true));
        //Due minusvalenze dello stesso anno (id diversi) si usano in ordine di id
        Principale_Riporti.Proposta p = Principale_Riporti.Proponi(CR, 2025, d("1200"), m, List.of());
        assertEquals(3, p.righe().size());
        assertEquals(1, p.righe().get(0).minus().id());
        assertEquals(0, d("540").compareTo(p.righe().get(0).daUsare()));
        assertEquals(0, d("500").compareTo(p.righe().get(1).daUsare()));
        assertEquals(2024, p.righe().get(2).minus().origine());
        assertEquals(0, d("160").compareTo(p.righe().get(2).daUsare()), "del 2024 se ne usano solo 160: 540 + 500 + 160 = 1.200");
        assertEquals(0, d("1200").compareTo(p.totale()));
        assertEquals(0, BigDecimal.ZERO.compareTo(p.restante()));
    }

    @Test
    void conUnUsoGiaRegistratoInUnAltroAnnoResiduoPiuBasso() {
        //La minusvalenza del 2023 (500) ne ha già usati 200 nel 2024: nel 2025 ne restano 300
        Principale_Riporti.Proposta p = Principale_Riporti.Proponi(CR, 2025, d("1000"), List.of(minus(2, CR, 2023, "500", true)), List.of(uso(2, 2024, "200")));
        assertEquals(0, d("300").compareTo(p.righe().get(0).disponibile()));
        assertEquals(0, d("300").compareTo(p.righe().get(0).daUsare()));
    }

    @Test
    void ancheLUsoRegistratoNelloStessoAnnoSiRipropone() {
        Principale_Riporti.Proposta p = Principale_Riporti.Proponi(CR, 2025, d("1000"), List.of(minus(2, CR, 2023, "500", true)), List.of(uso(2, 2025, "500")));
        assertEquals(0, d("500").compareTo(p.righe().get(0).disponibile()), "l'uso dello stesso anno non toglie niente: si propone da capo");
        assertEquals(0, d("500").compareTo(p.totale()));
    }

    @Test
    void conUnaPerditaONessunDatoNonSiUsaNiente() {
        List<Principale_Riporti.Minusvalenza> m = List.of(minus(1, CR, 2023, "812.50", true));
        Principale_Riporti.Proposta inPerdita = Principale_Riporti.Proponi(CR, 2025, d("-100"), m, List.of());
        assertEquals(0, BigDecimal.ZERO.compareTo(inPerdita.totale()));
        assertEquals(0, BigDecimal.ZERO.compareTo(inPerdita.base()));
        assertEquals(0, BigDecimal.ZERO.compareTo(Principale_Riporti.Proponi(CR, 2025, null, m, List.of()).totale()));
    }

    @Test
    void nonSiUsanoLeScaduteLeNonIndicateNeQuelleDiUnAnnoNonAncoraPassato() {
        List<Principale_Riporti.Minusvalenza> m = List.of(minus(1, CR, 2020, "100", true), minus(2, CR, 2023, "100", false), minus(3, CR, 2025, "100", true));
        //Nel 2025: la 2020 è scaduta (ultimo anno 2024), la 2023 non è indicata, la 2025 è dello stesso anno
        assertTrue(Principale_Riporti.Proponi(CR, 2025, d("1000"), m, List.of()).righe().isEmpty());
        //Nel 2026 la 2025 si può usare
        Principale_Riporti.Proposta p = Principale_Riporti.Proponi(CR, 2026, d("1000"), m, List.of());
        assertEquals(1, p.righe().size());
        assertEquals(2025, p.righe().get(0).minus().origine());
    }

    @Test
    void conLaSogliaDelDuemilaLaPlusvalenzaCriptoDelDuemilaventiquattroBaseContaSoloOltre() {
        //Plusvalenza 2024 di 2.300: la base è 300, quindi di una minusvalenza da 540 se ne usano 300
        Principale_Riporti.Proposta p = Principale_Riporti.Proponi(CR, 2024, d("2300"), List.of(minus(1, CR, 2023, "540", true)), List.of());
        assertEquals(0, d("300").compareTo(p.base()));
        assertEquals(0, d("300").compareTo(p.totale()));
        //Con 1.250,30 (sotto soglia) niente base, niente uso
        assertEquals(0, BigDecimal.ZERO.compareTo(Principale_Riporti.Proponi(CR, 2024, d("1250.30"), List.of(minus(1, CR, 2023, "540", true)), List.of()).totale()));
    }

    // ------------------------------------------------------------------------------------------ righi

    @Test
    void laCatenaDeiRighiDelDuemilaventicinque() {
        //RT57 5.000, RT43 1.000, RT45 100: RT88 4.000, RT89 1.040, RT90 940
        Principale_Riporti.Righi r = Principale_Riporti.CalcolaRighi(2025, d("5000"), d("1000"), d("100"));
        assertEquals(0, d("5000").compareTo(r.rt57()));
        assertEquals(0, d("1000").compareTo(r.rt43()));
        assertEquals(0, d("4000").compareTo(r.rt88()));
        assertEquals(0, d("1040").compareTo(r.rt89()));
        assertEquals(0, d("100").compareTo(r.rt45()));
        assertEquals(0, d("940").compareTo(r.rt90()));
        assertEquals(0, BigDecimal.ZERO.compareTo(r.creditoRt112()));
    }

    @Test
    void senzaRiportiCriptoLRT90RestaIntero() {
        //Plusvalenza cripto 2025 di 2.400,40 e nessun riporto nel gruppo cripto: RT57 2.400, RT89 26% = 624
        Principale_Riporti.Righi r = Principale_Riporti.CalcolaRighi(2025, d("2400.40"), null, null);
        assertEquals(0, d("2400").compareTo(r.rt57()));
        assertEquals(0, d("2400").compareTo(r.rt88()));
        assertEquals(0, d("624").compareTo(r.rt89()));
        assertEquals(0, d("624").compareTo(r.rt90()));
    }

    @Test
    void eccedenzaDImpostaMaggioreDellImpostaDiventaCredito() {
        //RT89 = 260, RT45 = 400: si assorbono 260, RT90 = 0 e restano 140 di credito
        Principale_Riporti.Righi r = Principale_Riporti.CalcolaRighi(2025, d("1000"), null, d("400"));
        assertEquals(0, d("260").compareTo(r.rt89()));
        assertEquals(0, d("260").compareTo(r.rt45()));
        assertEquals(0, BigDecimal.ZERO.compareTo(r.rt90()));
        assertEquals(0, d("140").compareTo(r.creditoRt112()));
    }

    @Test
    void ilRiportoNonSuperaLaPlusvalenzaDelRigo() {
        Principale_Riporti.Righi r = Principale_Riporti.CalcolaRighi(2025, d("300"), d("500"), null);
        assertEquals(0, d("300").compareTo(r.rt43()), "RT43 non supera RT57");
        assertEquals(0, BigDecimal.ZERO.compareTo(r.rt88()));
        assertEquals(0, BigDecimal.ZERO.compareTo(r.rt90()));
    }

    @Test
    void laSogliaDelDuemilaSuRT57DelDuemilaventiquattroEUnaPerditaNonDaImposta() {
        //2024: plusvalenza 3.000, RT57 col. 2 = 1.000, RT89 = 260
        Principale_Riporti.Righi r = Principale_Riporti.CalcolaRighi(2024, d("3000"), null, null);
        assertEquals(0, d("1000").compareTo(r.rt57()));
        assertEquals(0, d("260").compareTo(r.rt90()));
        Principale_Riporti.Righi perdita = Principale_Riporti.CalcolaRighi(2025, d("-800"), null, null);
        assertEquals(0, BigDecimal.ZERO.compareTo(perdita.rt57()));
        assertEquals(0, BigDecimal.ZERO.compareTo(perdita.rt90()));
    }

    @Test
    void conUnMezzoEuroSiArrotondaPerEccesso() {
        assertEquals(0, d("1003").compareTo(Principale_Riporti.CalcolaRighi(2025, d("1002.5"), null, null).rt57()));
    }

    @Test
    void dalDuemilaventiseiEFinoAl2022NonSiCalcola() {
        Principale_Riporti.Righi dopo = Principale_Riporti.CalcolaRighi(2026, d("5000"), null, null);
        assertNull(dopo.rt90());
        assertTrue(dopo.nota().contains("due"), dopo.nota());
        Principale_Riporti.Righi prima = Principale_Riporti.CalcolaRighi(2022, d("5000"), null, null);
        assertNull(prima.rt90());
        assertTrue(prima.nota().contains("redditi finanziari"), prima.nota());
        assertNull(Principale_Riporti.CalcolaRighi(2025, null, null, null).rt90(), "senza il risultato non si calcola");
    }

    // ------------------------------------------------------------------------------------------ dalle dichiarazioni

    private static Dichiarazioni.Dichiarazione rt(String anno, String netto, String derivati, boolean definitiva, String creata) {
        Dichiarazioni.Dichiarazione d = new Dichiarazioni.Dichiarazione();
        d.Fam = Dichiarazioni.Famiglia.RT;
        d.Anno = anno;
        d.Totali.put(Principale_Dichiarazioni.TOT_RT_PLUS, netto);
        if (derivati != null) d.Totali.put(Principale_Dichiarazioni.TOT_RT_DER_RISULTATO, derivati);
        d.Definitiva = definitiva;
        d.Creata = creata;
        return d;
    }

    @Test
    void leDichiarazioniInPerditaDiventanoMinusvalenzeNelGruppoGiusto() {
        List<Dichiarazioni.Dichiarazione> elenco = new ArrayList<>();
        elenco.add(rt("2022", "-812.50", null, true, "2023-06-01 10:00:00"));
        elenco.add(rt("2023", "-2500", null, false, "2024-06-01 10:00:00"));
        elenco.add(rt("2024", "-1000", null, true, "2025-06-01 10:00:00"));
        elenco.add(rt("2025", "2400.40", null, true, "2026-06-01 10:00:00"));
        Dichiarazioni.Dichiarazione rw = rt("2021", "-9999", null, true, "2022-06-01 10:00:00");
        rw.Fam = Dichiarazioni.Famiglia.RW;
        elenco.add(rw);

        List<Principale_Riporti.Minusvalenza> nuove = Principale_Riporti.DaDichiarazioni(elenco, List.of());
        assertEquals(3, nuove.size(), "il 2025 è un guadagno e il W/RW non conta");
        assertEquals(2022, nuove.get(0).origine());
        assertEquals(FIN, nuove.get(0).gruppo(), "una perdita cripto del 2022 sta nei redditi finanziari");
        assertTrue(nuove.get(0).indicata(), "una dichiarazione definitiva è stata presentata");
        assertEquals(0, d("812.50").compareTo(nuove.get(0).riportabile()));
        assertEquals(2023, nuove.get(1).origine());
        assertEquals(CR, nuove.get(1).gruppo());
        assertFalse(nuove.get(1).indicata(), "una bozza resta da confermare");
        assertEquals(0, d("500").compareTo(nuove.get(1).riportabile()), "2.500 euro nel 2023: si riportano 500");
        assertEquals(2024, nuove.get(2).origine());
        assertEquals(CR, nuove.get(2).gruppo());
        assertEquals(0, BigDecimal.ZERO.compareTo(nuove.get(2).riportabile()), "1.000 euro nel 2024 sono sotto la soglia");
        assertEquals(Principale_Riporti.PROVENIENZA_DICHIARAZIONE, nuove.get(0).provenienza());
    }

    @Test
    void laPerditaDeiDerivatiStaNelGruppoFinanziarioEUnGuadagnoCriptoNonLaCancella() {
        //2024: cripto +100, derivati -300: perdita finanziaria di 300, niente perdita cripto
        List<Dichiarazioni.Dichiarazione> elenco = List.of(rt("2024", "100", "-300", true, "2025-06-01 10:00:00"));
        List<Principale_Riporti.Minusvalenza> nuove = Principale_Riporti.DaDichiarazioni(elenco, List.of());
        assertEquals(1, nuove.size());
        assertEquals(FIN, nuove.get(0).gruppo());
        assertEquals(0, d("300").compareTo(nuove.get(0).riportabile()), "i derivati non hanno la soglia dei 2.000 euro");
    }

    @Test
    void nel2022LePerditeCriptoEDeiDerivatiSiSommanoNelloStessoGruppo() {
        //2022: cripto -812,50 e derivati +100: il gruppo finanziario chiude a -712,50
        List<Dichiarazioni.Dichiarazione> elenco = List.of(rt("2022", "-812.50", "100", true, "2023-06-01 10:00:00"));
        List<Principale_Riporti.Minusvalenza> nuove = Principale_Riporti.DaDichiarazioni(elenco, List.of());
        assertEquals(1, nuove.size());
        assertEquals(0, d("712.50").compareTo(nuove.get(0).realizzata()));
        assertEquals(0, d("712.50").compareTo(nuove.get(0).riportabile()));
    }

    @Test
    void unAnnoGiaRegistratoNelloStessoGruppoNonSiRipropone() {
        List<Dichiarazioni.Dichiarazione> elenco = List.of(rt("2022", "-812.50", null, true, "2023-06-01 10:00:00"));
        assertTrue(Principale_Riporti.DaDichiarazioni(elenco, List.of(minus(5, FIN, 2022, "100", true))).isEmpty());
        //Lo stesso anno ma nell'altro gruppo non lo ferma: sono due minusvalenze diverse
        List<Dichiarazioni.Dichiarazione> due = List.of(rt("2024", "-3000", "-300", true, "2025-06-01 10:00:00"));
        assertEquals(1, Principale_Riporti.DaDichiarazioni(due, List.of(minus(5, FIN, 2024, "300", true))).size());
    }

    @Test
    void laDefinitivaVinceSuUnaBozzaPiuRecente() {
        List<Dichiarazioni.Dichiarazione> elenco = List.of(rt("2022", "-812.50", null, true, "2023-06-01 10:00:00"), rt("2022", "-10", null, false, "2024-01-01 10:00:00"));
        assertEquals(0, d("-812.50").compareTo(Principale_Riporti.NettoArchiviato(elenco, 2022)));
        assertNull(Principale_Riporti.NettoArchiviato(elenco, 2021));
        assertNull(Principale_Riporti.DerivatiArchiviati(elenco, 2022));
    }

    // ------------------------------------------------------------------------------------------ nomi dei righi e arrotondamento

    @Test
    void iNomiDeiRighiCambianoConLAnnoDelModulo() {
        //Il 2023 sta nella sezione II-B del Redditi PF 2024 (RT33-RT39), dal 2024 nella sezione V (RT57-RT90)
        Principale_Riporti.NomiRighi n23 = Principale_Riporti.Nomi(2023);
        assertEquals("RT33 col. 2", n23.rt57());
        assertEquals("RT34", n23.rt43());
        assertEquals("RT36", n23.rt88());
        assertEquals("RT37", n23.rt89());
        assertEquals("RT38", n23.rt45());
        assertEquals("RT39", n23.rt90());
        for (int anno : new int[]{2024, 2025}) {
            Principale_Riporti.NomiRighi n = Principale_Riporti.Nomi(anno);
            assertEquals("RT57 col. 2", n.rt57());
            assertEquals("RT43", n.rt43());
            assertEquals("RT88", n.rt88());
            assertEquals("RT89", n.rt89());
            assertEquals("RT45", n.rt45());
            assertEquals("RT90", n.rt90());
        }
        assertEquals("RT34", CR.rigo(2023));
        assertEquals("RT43", CR.rigo(2024));
        assertEquals("RT24", FIN.rigo(2023));
        assertEquals("RT13", FIN.rigo(2025));
    }

    @Test
    void ilRisultatoSiArrotondaComeLoStampaIlQuadro() {
        //Corrispettivi 5.000,50 e costi 3.000,40: il quadro stampa 5.001 meno 3.000 = 2.001, mentre il netto 2.000,10 si arrotonderebbe a 2.000
        assertEquals(0, d("2001").compareTo(Principale_Riporti.NettoArrotondato(d("5000.50"), d("3000.40"))));
        assertNull(Principale_Riporti.NettoArrotondato(null, d("1")));
        assertNull(Principale_Riporti.NettoArrotondato(d("1"), null));
        Dichiarazioni.Dichiarazione dich = rt("2025", "2000.10", null, true, "2026-06-01 10:00:00");
        dich.Totali.put(Principale_Dichiarazioni.TOT_RT_CORRISPETTIVI, "5000.50");
        dich.Totali.put(Principale_Dichiarazioni.TOT_RT_COSTI, "3000.40");
        BigDecimal[] cc = Principale_Riporti.CorrispettiviECostiArchiviati(List.of(dich), 2025);
        assertEquals(0, d("5000.50").compareTo(cc[0]));
        assertEquals(0, d("3000.40").compareTo(cc[1]));
        assertNull(Principale_Riporti.CorrispettiviECostiArchiviati(List.of(rt("2025", "1", null, true, "x")), 2025), "senza corrispettivi e costi non c'è");
    }

    @Test
    void laPerditaCriptoFinoAl2022ConLaSogliaNonVerificataRestaDaConfermare() {
        Dichiarazioni.Dichiarazione non = rt("2022", "-812.50", null, true, "2023-06-01 10:00:00");
        non.Errori = "Soglia 51.645,69 euro non verificabile, mancano i prezzi di 6 token";
        List<Principale_Riporti.Minusvalenza> m = Principale_Riporti.DaDichiarazioni(List.of(non), List.of());
        assertEquals(1, m.size());
        assertFalse(m.get(0).indicata(), "una dichiarazione definitiva con la soglia non verificata non basta: resta da confermare");
        assertEquals(Principale_Riporti.NOTA_SOGLIA, m.get(0).nota());
        //Senza l'avviso sulla soglia la definitiva vale come indicata, ma la nota sulla soglia c'è lo stesso
        Dichiarazioni.Dichiarazione ok = rt("2022", "-812.50", null, true, "2023-06-01 10:00:00");
        List<Principale_Riporti.Minusvalenza> m2 = Principale_Riporti.DaDichiarazioni(List.of(ok), List.of());
        assertTrue(m2.get(0).indicata());
        assertEquals(Principale_Riporti.NOTA_SOGLIA, m2.get(0).nota());
        //Dal 2023 la soglia dei 51.645,69 euro non c'è e la nota nemmeno
        List<Principale_Riporti.Minusvalenza> m3 = Principale_Riporti.DaDichiarazioni(List.of(rt("2023", "-3000", null, true, "2024-06-01 10:00:00")), List.of());
        assertEquals("", m3.get(0).nota());
    }

    // =================================================================================================
    // RT45 dell'anno dopo: l'eccedenza non usata dall'anno prima (RT112 colonna 3 = colonna 1 - RT45)
    // =================================================================================================
    @Test
    void leccedenzaNonUsataDiUnAnnoEPropostaComeRt45DelloDopo() {
        //2025: risultato 1000, RT88 1000, RT89 260. RT45 scritto 400: se ne usano 260, RT90 0, restano 140 di credito
        List<Dichiarazioni.Dichiarazione> elenco = List.of(rt("2025", "1000", null, true, "2026-06-01 10:00:00"));
        Principale_Riporti.PropostaRt45 p = Principale_Riporti.ProponiRt45(2026, elenco, List.of(), List.of(), d("400"));
        assertTrue(p.nota().contains("nel modulo del 2026 il rigo RT112 non ha la colonna"), p.nota());
        assertEquals(0, d("140").compareTo(p.importo()), String.valueOf(p.importo()));
        assertFalse(p.daConfermare());
        assertTrue(p.nota().contains("RX21") && p.nota().contains("modello F24"), p.nota());
    }

    @Test
    void seLeccedenzaEMinoreDellImpostaNonRestaCredito() {
        List<Dichiarazioni.Dichiarazione> elenco = List.of(rt("2025", "1000", null, true, "2026-06-01 10:00:00"));
        assertEquals(0, d("0").compareTo(Principale_Riporti.ProponiRt45(2026, elenco, List.of(), List.of(), d("100")).importo()));
        assertEquals(0, d("0").compareTo(Principale_Riporti.ProponiRt45(2026, elenco, List.of(), List.of(), null).importo()));
    }

    @Test
    void senzaIlTRtDellAnnoPrimaOConUnaBozzaOConAnniFuoriRegola() {
        assertNull(Principale_Riporti.ProponiRt45(2026, List.of(), List.of(), List.of(), d("400")).importo());
        assertTrue(Principale_Riporti.ProponiRt45(2026, List.of(), List.of(), List.of(), null).nota().contains("Manca il T/RT archiviato del 2025"));
        List<Dichiarazioni.Dichiarazione> bozza = List.of(rt("2025", "1000", null, false, "2026-06-01 10:00:00"));
        assertTrue(Principale_Riporti.ProponiRt45(2026, bozza, List.of(), List.of(), d("400")).daConfermare());
        assertNull(Principale_Riporti.ProponiRt45(2023, bozza, List.of(), List.of(), null).importo(), "il 2023 e' il primo anno");
        assertTrue(Principale_Riporti.ProponiRt45(2027, bozza, List.of(), List.of(), null).nota().contains("due"));
    }

    @Test
    void lusoRegistratoDellAnnoPrimaCambiaLeccedenza() {
        //2025: risultato 1000 ma 600 di minusvalenza 2022 e' di un altro gruppo; una cripto 2024 di 500 usata nel 2025 abbassa RT88 a 500,
        //RT89 130: con RT45 400 se ne usano 130 e ne restano 270
        List<Principale_Riporti.Minusvalenza> minus = List.of(minus(7, CR, 2024, "500", true));
        List<Principale_Riporti.Utilizzo> usi = List.of(new Principale_Riporti.Utilizzo(1, 7, 2025, d("500"), ""));
        List<Dichiarazioni.Dichiarazione> elenco = List.of(rt("2025", "1000", null, true, "2026-06-01 10:00:00"));
        assertEquals(0, d("270").compareTo(Principale_Riporti.ProponiRt45(2026, elenco, minus, usi, d("400")).importo()));
    }

    @Test
    void laProvenienzaCambiaSoloSeCambiaUnImportoOSiToglieLIndicazione() {
        Principale_Riporti.Minusvalenza letta = new Principale_Riporti.Minusvalenza(1, CR, 2025, d("500"), d("500"), false,
                Principale_Riporti.PROVENIENZA_DICHIARAZIONE, "");
        assertEquals(Principale_Riporti.PROVENIENZA_DICHIARAZIONE, Principale_Riporti.ProvenienzaDopoModifica(letta, d("500.00"), d("500"), true));
        assertEquals(Principale_Riporti.PROVENIENZA_DICHIARAZIONE, Principale_Riporti.ProvenienzaDopoModifica(letta, d("500"), d("500"), false),
                "ha cambiato solo la nota: la conferma si chiede ancora");
        assertEquals(Principale_Riporti.PROVENIENZA_MANUALE, Principale_Riporti.ProvenienzaDopoModifica(letta, d("600"), d("500"), true));
        Principale_Riporti.Minusvalenza indicata = new Principale_Riporti.Minusvalenza(1, CR, 2025, d("500"), d("500"), true,
                Principale_Riporti.PROVENIENZA_DICHIARAZIONE, "");
        assertEquals(Principale_Riporti.PROVENIENZA_RISPOSTA, Principale_Riporti.ProvenienzaDopoModifica(indicata, d("500"), d("500"), false));
    }
}
