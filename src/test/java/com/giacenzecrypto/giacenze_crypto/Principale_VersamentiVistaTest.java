package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** {@link Principale_VersamentiVista}: le sezioni e le scadenze della scheda Versamenti, con archivi inventati e senza database. */
class Principale_VersamentiVistaTest {

    private final List<Dichiarazioni.Dichiarazione> archivio = new ArrayList<>();
    private final Map<String, BigDecimal> dichiarati = new HashMap<>();
    private final List<Principale_Versamenti.Versamento> versamenti = new ArrayList<>();
    private LocalDate oggi = LocalDate.of(2026, 5, 10);

    private static BigDecimal d(String s) {
        return new BigDecimal(s);
    }

    private static void uguale(String atteso, BigDecimal valore) {
        assertEquals(0, d(atteso).compareTo(valore), "atteso " + atteso + ", trovato " + valore);
    }

    private void archivia(Dichiarazioni.Famiglia fam, int anno, String totale, String valore) {
        Dichiarazioni.Dichiarazione x = new Dichiarazioni.Dichiarazione();
        x.Fam = fam;
        x.Anno = String.valueOf(anno);
        x.Totali.put(totale, valore);
        x.Creata = anno + 1 + "-05-01 10:00";
        archivio.add(x);
    }

    private void dichiara(String chiave, int anno, String valore) {
        dichiarati.put(chiave + "|" + anno, d(valore));
    }

    private void paga(String codice, int anno, LocalDate data, String importo) {
        versamenti.add(new Principale_Versamenti.Versamento(versamenti.size() + 1, codice, anno, data, d(importo), "", 0));
    }

    private Principale_MieDichiarazioni.Dati dati() {
        return new Principale_MieDichiarazioni.Dati(archivio, List.of(), List.of(), (k, a) -> dichiarati.get(k + "|" + a), versamenti, oggi);
    }

    private Principale_VersamentiVista.Anno anno(int a) {
        return Principale_VersamentiVista.Leggi(dati()).stream().filter(x -> x.anno() == a).findFirst().get();
    }

    private Principale_Versamenti.Riga riga(int a, Principale_Versamenti.Voce v) {
        return anno(a).righe().stream().filter(r -> r.voce() == v).findFirst().get();
    }

    /** RT90 858, bollo 300 con due acconti da 120 e 180: 1.458 in tutto. */
    private void annoCompleto() {
        archivia(Dichiarazioni.Famiglia.RT, 2025, Principale_Dichiarazioni.TOT_RT_PLUS, "3300");
        archivia(Dichiarazioni.Famiglia.RW, 2025, Principale_Dichiarazioni.TOT_RW_IC, "300");
        dichiara(VersamentiF24.CHIAVE_RT90, 2025, "858");
    }

    @Test
    void gliAnniVannoDalPiuRecenteEUnAnnoSenzaNienteLoDice() {
        List<Principale_VersamentiVista.Anno> anni = Principale_VersamentiVista.Leggi(dati());
        assertEquals(List.of(2025, 2024, 2023), anni.stream().map(Principale_VersamentiVista.Anno::anno).toList());
        assertTrue(anni.stream().allMatch(a -> a.stato() == Principale_VersamentiVista.Stato.MANCA_DICHIARAZIONE));
        assertTrue(Principale_VersamentiVista.Scadenze(anni, oggi).isEmpty());
        assertNull(anni.get(2).proposta(), "il 2023 non ha un anno prima per il bollo");
    }

    @Test
    void primaDellaScadenzaLeRigheSonoDaVersare() {
        annoCompleto();
        Principale_VersamentiVista.Anno a = anno(2025);
        assertEquals(Principale_VersamentiVista.Stato.DA_VERSARE, a.stato());
        uguale("1458", a.Dovuto());
        uguale("0", a.Versato());
        uguale("1458", a.Resta());
        assertEquals("Da versare: imposta sulle plusvalenze, saldo del bollo, primo acconto del bollo, secondo acconto del bollo.",
                Principale_VersamentiVista.Riassunto(a));
        List<Principale_VersamentiVista.Scadenza> s = Principale_VersamentiVista.Scadenze(List.of(a), oggi);
        assertEquals(2, s.size(), "una voce per giorno");
        assertEquals(LocalDate.of(2026, 6, 30), s.get(0).entro());
        assertEquals(51, s.get(0).giorni());
        assertEquals("Imposta sulle plusvalenze 2025, saldo del bollo 2025, primo acconto del bollo 2026", s.get(0).cosa());
        uguale("1278", s.get(0).importo());
        assertEquals("Oppure entro il 30/07/2026, con lo 0,40% in più.", s.get(0).nota());
        assertEquals("Secondo acconto del bollo 2026", s.get(1).cosa(), "l'ultima è quella di novembre");
        uguale("180", s.get(1).importo());
    }

    @Test
    void neiTrentaGiorniDopoLaScadenzaMostraLaSommaMaggiorata() {
        annoCompleto();
        oggi = LocalDate.of(2026, 7, 10);
        paga("1715", 2025, LocalDate.of(2026, 6, 30), "858");
        paga("1727", 2025, LocalDate.of(2026, 6, 30), "300");
        Principale_VersamentiVista.Anno a = anno(2025);
        uguale("1158", a.Versato());
        uguale("300", a.Resta());
        assertEquals("Versati: imposta sulle plusvalenze, saldo del bollo. Da versare: primo acconto del bollo, secondo acconto del bollo.",
                Principale_VersamentiVista.Riassunto(a));
        Principale_VersamentiVista.Scadenza s = Principale_VersamentiVista.Scadenze(List.of(a), oggi).get(0);
        assertEquals(LocalDate.of(2026, 7, 30), s.entro());
        assertEquals(20, s.giorni());
        uguale("120.48", s.importo());
        assertEquals("120,00 € più 0,48 € di maggiorazione, perché il 30/06/2026 è passato.", s.nota());
    }

    @Test
    void iRighiScadutiDiUnAnnoStannoInUnaVoceSolaEPrima() {
        annoCompleto();
        oggi = LocalDate.of(2026, 9, 1);
        paga("1715", 2025, LocalDate.of(2026, 6, 30), "858");
        Principale_VersamentiVista.Anno a = anno(2025);
        assertEquals(Principale_VersamentiVista.Stato.SCADUTO, a.stato());
        List<Principale_VersamentiVista.Scadenza> s = Principale_VersamentiVista.Scadenze(List.of(a), oggi);
        assertEquals(2, s.size(), "saldo e primo acconto insieme, poi l'acconto di novembre");
        assertTrue(s.get(0).Passata());
        assertEquals("Saldo del bollo 2025, primo acconto del bollo 2026", s.get(0).cosa());
        uguale("420", s.get(0).importo());
        assertEquals(-63, s.get(0).giorni(), "i giorni si contano dal 30 giugno");
        assertEquals(LocalDate.of(2026, 11, 30), s.get(1).entro());
    }

    @Test
    void tuttoVersatoENienteDaVersareSonoDiversi() {
        annoCompleto();
        paga("1715", 2025, LocalDate.of(2026, 5, 2), "858");
        paga("1727", 2025, LocalDate.of(2026, 5, 2), "300");
        paga("1728", 2026, LocalDate.of(2026, 5, 2), "120");
        paga("1729", 2026, LocalDate.of(2026, 5, 2), "180");
        assertEquals(Principale_VersamentiVista.Stato.TUTTO_VERSATO, anno(2025).stato());
        assertEquals(4, anno(2025).versamenti().size());
        archivia(Dichiarazioni.Famiglia.RW, 2024, Principale_Dichiarazioni.TOT_RW_IC, "5");
        dichiara(VersamentiF24.CHIAVE_RT90, 2024, "0");
        assertEquals(Principale_VersamentiVista.Stato.NIENTE, anno(2024).stato());
        assertEquals("Per questo anno non risulta niente da versare.", Principale_VersamentiVista.Riassunto(anno(2024)));
    }

    @Test
    void senzaLImpostaScrittaMancaUnDato() {
        archivia(Dichiarazioni.Famiglia.RT, 2025, Principale_Dichiarazioni.TOT_RT_PLUS, "3300");
        archivia(Dichiarazioni.Famiglia.RW, 2025, Principale_Dichiarazioni.TOT_RW_IC, "5");
        assertEquals(Principale_VersamentiVista.Stato.MANCA_UN_DATO, anno(2025).stato());
        assertEquals("Da definire: imposta sulle plusvalenze.", Principale_VersamentiVista.Riassunto(anno(2025)));
    }

    @Test
    void unVersamentoConLAnnoSbagliatoSiVedeFraQuelliSenzaRiga() {
        annoCompleto();
        paga("1715", 2025, LocalDate.of(2026, 6, 30), "858");
        paga("1727", 2052, LocalDate.of(2026, 6, 30), "300");
        List<Principale_Versamenti.Versamento> altri = Principale_VersamentiVista.SenzaRiga(Principale_VersamentiVista.Leggi(dati()), versamenti);
        assertEquals(1, altri.size());
        assertEquals(2052, altri.get(0).annoRiferimento());
    }

    @Test
    void unVersamentoInPiuNonRiduceLeAltreRighe() {
        annoCompleto();
        paga("1715", 2025, LocalDate.of(2026, 5, 2), "958");
        uguale("600", anno(2025).Resta());
        assertTrue(Principale_VersamentiVista.Riassunto(anno(2025)).startsWith("Versati in più: imposta sulle plusvalenze."));
    }

    @Test
    void sottoLaSogliaDelleDueRateLAccontoEUnico() {
        archivia(Dichiarazioni.Famiglia.RW, 2024, Principale_Dichiarazioni.TOT_RW_IC, "210");
        dichiara(VersamentiF24.CHIAVE_RT90, 2024, "0");
        oggi = LocalDate.of(2025, 7, 10);
        Principale_VersamentiVista.Anno a = anno(2024);
        assertEquals("Da versare: saldo del bollo, acconto unico del bollo.", Principale_VersamentiVista.Riassunto(a));
        uguale("420", a.Resta());
    }

    @Test
    void hoPagatoProponeGiornoEImportoCheTornanoConLaMaggiorazione() {
        annoCompleto();
        Principale_Versamenti.Riga r = riga(2025, Principale_Versamenti.Voce.PRIMO_ACCONTO);
        assertEquals(oggi, Principale_VersamentiVista.DataProposta(r, oggi));
        uguale("120", Principale_VersamentiVista.ImportoProposto(r, oggi));
        LocalDate inProroga = LocalDate.of(2026, 7, 10);
        uguale("120.48", Principale_VersamentiVista.ImportoProposto(r, inProroga));
        uguale("0.48", Principale_Versamenti.MaggiorazioneProposta("1728", 2026, inProroga, d("120.48"), List.of()));
        //la rata di novembre non ha il termine più lungo
        uguale("180", Principale_VersamentiVista.ImportoProposto(riga(2025, Principale_Versamenti.Voce.SECONDO_ACCONTO), LocalDate.of(2026, 12, 5)));

        oggi = LocalDate.of(2026, 9, 1);
        Principale_Versamenti.Riga scaduta = riga(2025, Principale_Versamenti.Voce.PRIMO_ACCONTO);
        assertEquals(LocalDate.of(2026, 6, 30), Principale_VersamentiVista.DataProposta(scaduta, oggi), "di solito è un versamento fatto a suo tempo");
        uguale("120", Principale_VersamentiVista.ImportoProposto(scaduta, oggi));

        //una parte versata a luglio: il ritardo del resto parte dal termine lungo, sulla somma maggiorata
        paga("1728", 2026, LocalDate.of(2026, 7, 15), "50");
        Principale_Versamenti.Riga resto = riga(2025, Principale_Versamenti.Voce.PRIMO_ACCONTO);
        assertEquals(oggi, Principale_VersamentiVista.DataProposta(resto, oggi));
        uguale("70.28", Principale_VersamentiVista.ImportoProposto(resto, oggi));
    }
}
