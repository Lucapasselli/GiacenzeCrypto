package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** {@link Principale_RiportiVista}: le sezioni degli anni e le righe delle minusvalenze della scheda Riporti, con archivi inventati. */
class Principale_RiportiVistaTest {

    private static final Principale_Riporti.Gruppo CRIPTO = Principale_Riporti.Gruppo.CRIPTO, FIN = Principale_Riporti.Gruppo.FINANZIARIO;

    private final List<Dichiarazioni.Dichiarazione> archivio = new ArrayList<>();
    private final List<Principale_Riporti.Minusvalenza> minus = new ArrayList<>();
    private final List<Principale_Riporti.Utilizzo> usi = new ArrayList<>();
    private final Map<String, BigDecimal> dichiarati = new HashMap<>();
    private final Map<Integer, Principale_RiportiVista.Prova> prove = new HashMap<>();
    private LocalDate oggi = LocalDate.of(2026, 5, 10);

    private static BigDecimal d(String s) {
        return new BigDecimal(s);
    }

    private static void uguale(String atteso, BigDecimal valore) {
        assertEquals(0, d(atteso).compareTo(valore), "atteso " + atteso + ", trovato " + valore);
    }

    private void rt(int anno, String cripto, String derivati) {
        Dichiarazioni.Dichiarazione x = new Dichiarazioni.Dichiarazione();
        x.Fam = Dichiarazioni.Famiglia.RT;
        x.Anno = String.valueOf(anno);
        x.Totali.put(Principale_Dichiarazioni.TOT_RT_PLUS, cripto);
        if (derivati != null) x.Totali.put(Principale_Dichiarazioni.TOT_RT_DER_RISULTATO, derivati);
        x.Creata = anno + 1 + "-05-01 10:00";
        archivio.add(x);
    }

    private void minus(Principale_Riporti.Gruppo g, int origine, String realizzata, String riportabile, boolean indicata) {
        minus.add(new Principale_Riporti.Minusvalenza(minus.size() + 1, g, origine, d(realizzata), d(riportabile), indicata,
                Principale_Riporti.PROVENIENZA_MANUALE, ""));
    }

    private Principale_MieDichiarazioni.Dati dati() {
        return new Principale_MieDichiarazioni.Dati(archivio, minus, usi, (k, a) -> dichiarati.get(k + "|" + a), List.of(), oggi);
    }

    private List<Principale_RiportiVista.Anno> anni() {
        return Principale_RiportiVista.Leggi(Principale_RiportiVista.Anni(dati(), prove.keySet()), dati(), prove);
    }

    private Principale_RiportiVista.Anno anno(int a) {
        return anni().stream().filter(x -> x.anno() == a).findFirst().get();
    }

    private Principale_RiportiVista.RigaMinus riga(int origine) {
        return Principale_RiportiVista.Minusvalenze(dati(), anni()).stream().filter(r -> r.minus().origine() == origine).findFirst().get();
    }

    /** Gli stessi numeri degli esempi della scheda: 2025 a 5.500 con due perdite cripto e una finanziaria. */
    private void esempio() {
        rt(2025, "5500", "500");
        rt(2024, "-3000", null);
        rt(2023, "-3200", null);
        minus(FIN, 2022, "900", "900", true);
        minus(CRIPTO, 2023, "3200", "1200", true);
        minus(CRIPTO, 2024, "3000", "1000", true);
    }

    @Test
    void gliAnniSonoQuelliConUnDatoESiVedonoDalPiuRecente() {
        assertEquals(List.of(2025), Principale_RiportiVista.Anni(dati(), List.of()), "l'ultimo anno concluso c'è sempre");
        rt(2022, "100", null);
        assertEquals(List.of(2025, 2024, 2023, 2022), Principale_RiportiVista.Anni(dati(), List.of()), "quelli in mezzo compresi");
        assertEquals(List.of(2026, 2025, 2024, 2023, 2022), Principale_RiportiVista.Anni(dati(), List.of(2026, 1999)), "un anno chiesto, se la scheda lo prevede");
    }

    @Test
    void lUsoPropostoEDaRegistrareEAbbassaLImposta() {
        esempio();
        Principale_RiportiVista.Anno a = anno(2025);
        assertEquals(Principale_RiportiVista.Stato.USO_DA_REGISTRARE, a.stato());
        assertTrue(a.daRegistrare());
        uguale("858", a.righi().rt90());
        uguale("0", a.catena().rt74());
        uguale("858", a.Imposta());
        uguale("702", Principale_RiportiVista.Risparmio(a));
        assertEquals("Le minusvalenze degli anni prima abbassano l'imposta di 702,00 €.", Principale_RiportiVista.Riassunto(a, minus));
        assertEquals(List.of(2, 3), a.Uso(CRIPTO, minus).stream().map(Principale_Riporti.Utilizzo::minusId).toList(), "dalla più vecchia");
        uguale("500", Principale_RiportiVista.Totale(a.Uso(FIN, minus)));
        //un anno in perdita dice quanto si porta avanti
        assertEquals(Principale_RiportiVista.Stato.A_POSTO, anno(2024).stato());
        assertEquals("Cripto in perdita: 1.000,00 € si riportano fino al 2028, cioè la parte oltre i 2.000 €.", Principale_RiportiVista.Riassunto(anno(2024), minus));
    }

    @Test
    void unUsoRegistratoUgualeEAPostoUnoDiversoEDaRivedere() {
        esempio();
        usi.addAll(anno(2025).Proposti());
        assertEquals(Principale_RiportiVista.Stato.A_POSTO, anno(2025).stato());
        uguale("858", anno(2025).righi().rt90());
        archivio.clear();
        rt(2025, "1500", "500");
        assertEquals(Principale_RiportiVista.Stato.USO_DA_RIVEDERE, anno(2025).stato(), "la dichiarazione è cambiata dopo");
    }

    @Test
    void senzaDichiarazioneUnUsoRegistratoNonSiChiedeDiRivederlo() {
        minus(CRIPTO, 2023, "3200", "1200", true);
        usi.add(new Principale_Riporti.Utilizzo(1, 1, 2024, d("300"), ""));
        Principale_RiportiVista.Anno a = anno(2024);
        assertEquals(Principale_RiportiVista.Stato.MANCA_DICHIARAZIONE, a.stato());
        assertFalse(a.daRegistrare());
        assertNull(a.Imposta());
    }

    @Test
    void unaPerditaCheIlRegistroNonHaVaAggiunta() {
        rt(2024, "-3000", null);
        assertEquals(Principale_RiportiVista.Stato.PERDITA_DA_AGGIUNGERE, anno(2024).stato());
        minus(CRIPTO, 2024, "3000", "1000", true);
        assertEquals(Principale_RiportiVista.Stato.A_POSTO, anno(2024).stato());
        archivio.clear();
        rt(2024, "-1500", null);
        minus.clear();
        assertEquals(Principale_RiportiVista.Stato.A_POSTO, anno(2024).stato(), "sotto la soglia non c'è niente da aggiungere");
        assertEquals("Cripto in perdita: sotto i 2.000 € non si riporta niente.", Principale_RiportiVista.Riassunto(anno(2024), minus));
    }

    @Test
    void unAnnoCheAspettaLaPerditaDiUnAnnoPrimaNonEAPosto() {
        rt(2024, "-3000", null);
        rt(2025, "5500", null);
        Principale_RiportiVista.Anno a = anno(2025);
        assertEquals(2024, a.perditaPrima());
        assertEquals("In attesa del 2024", a.TestoStato());
        assertTrue(Principale_RiportiVista.Riassunto(a, minus).endsWith("La perdita del 2024 è ancora da aggiungere fra le minusvalenze."));
        minus(CRIPTO, 2024, "3000", "1000", false);
        assertNull(anno(2025).perditaPrima(), "è nel registro, anche se non è indicata");
        assertEquals("A posto", anno(2025).TestoStato());
        //la perdita di un gruppo non serve all'altro
        minus.clear();
        archivio.clear();
        rt(2024, "-3000", null);
        rt(2025, "-100", "500");
        assertNull(anno(2025).perditaPrima());
    }

    @Test
    void unaPerditaDaAggiungereNonNascondeLUsoDellAltroGruppo() {
        rt(2025, "-400", "500");
        minus(FIN, 2023, "300", "300", true);
        Principale_RiportiVista.Anno a = anno(2025);
        assertEquals(Principale_RiportiVista.Stato.PERDITA_DA_AGGIUNGERE, a.stato());
        assertTrue(a.daRegistrare(), "la minusvalenza dei redditi finanziari si può registrare lo stesso");
    }

    @Test
    void gliAnniDopoAspettanoIlPrimoConLUsoDaRegistrare() {
        rt(2024, "2600", null);
        rt(2025, "900", null);
        minus(CRIPTO, 2023, "3000", "1000", true);
        assertNull(anno(2024).attesa());
        assertEquals(2024, anno(2025).attesa());
        assertTrue(Principale_RiportiVista.Riassunto(anno(2025), minus).endsWith("Prima va registrato l'uso del 2024."));
        //la stessa minusvalenza è proposta in tutti e due gli anni: nella sua riga si conta una volta sola, nel primo
        Principale_RiportiVista.RigaMinus r = riga(2023);
        assertEquals(2024, r.annoUso());
        uguale("600", r.proposto());
        uguale("400", r.resta());
        usi.addAll(anno(2024).Proposti());
        assertNull(anno(2025).attesa());
        r = riga(2023);
        uguale("600", r.usato());
        uguale("400", r.proposto());
        uguale("0", r.resta());
        assertEquals("Si usa nel 2025", r.testo());
    }

    @Test
    void gliStatiDelleMinusvalenze() {
        esempio();
        assertEquals("Ultimo anno: 2026", riga(2022).testo());
        uguale("400", riga(2022).resta());
        assertEquals(Principale_RiportiVista.StatoMinus.SI_USA, riga(2023).stato());
        List<Principale_RiportiVista.RigaMinus> righe = Principale_RiportiVista.Minusvalenze(dati(), anni());
        assertEquals(List.of(2024, 2023, 2022), righe.stream().map(r -> r.minus().origine()).toList());
        uguale("0", Principale_RiportiVista.Resta(righe, CRIPTO));
        uguale("400", Principale_RiportiVista.Resta(righe, FIN));
        assertEquals("3 minusvalenze. Quella del 2022 si può usare solo fino al 2026.", Principale_RiportiVista.Riassunto(righe));
        usi.addAll(anno(2025).Proposti());
        assertEquals("Usata tutta", riga(2023).testo());
        //una scaduta e una non indicata non contano in quello che resta
        minus(FIN, 2020, "700", "700", true);
        minus(FIN, 2021, "800", "800", false);
        assertEquals("Scaduta nel 2024", riga(2020).testo());
        assertEquals("Non indicata", riga(2021).testo());
        righe = Principale_RiportiVista.Minusvalenze(dati(), anni());
        uguale("400", Principale_RiportiVista.Resta(righe, FIN));
        assertTrue(Principale_RiportiVista.Riassunto(righe).endsWith("Una non è segnata come indicata nella dichiarazione e non si usa."));
    }

    @Test
    void unaProvaCambiaSoloIlSuoAnnoELoDice() {
        esempio();
        prove.put(2025, new Principale_RiportiVista.Prova(d("2000"), null));
        Principale_RiportiVista.Anno a = anno(2025);
        assertTrue(a.prova());
        uguale("0", a.righi().rt90());
        uguale("5500", a.criptoArchiviato());
        assertNull(a.nettoFin());
        assertTrue(Principale_RiportiVista.Riassunto(a, minus).startsWith("Prova con un risultato scritto a mano. "));
        assertFalse(anno(2024).prova());
    }

    @Test
    void finoAl2022LeCriptoStannoNeiRedditiFinanziari() {
        rt(2022, "-900", "200");
        minus(FIN, 2022, "700", "700", true);
        Principale_RiportiVista.Anno a = anno(2022);
        assertNull(a.netto());
        uguale("-700", a.nettoFin());
        assertNull(a.Imposta(), "l'imposta di quegli anni non si calcola");
        assertEquals("Redditi finanziari in perdita: 700,00 € si riportano fino al 2026.", Principale_RiportiVista.Riassunto(a, minus));
    }
}
