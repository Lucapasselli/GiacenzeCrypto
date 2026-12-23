package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link Principale_RiportiGuida}: le domande dell'archiviazione del T/RT sui riporti, cosa scrivono le risposte e quando non si
 * richiedono più. Numeri inventati, calcolati a mano nei commenti.
 */
class Principale_RiportiGuidaTest {

    @TempDir
    static Path tempDir;

    private static final Principale_Riporti.Gruppo CR = Principale_Riporti.Gruppo.CRIPTO;
    private static final Principale_Riporti.Gruppo FIN = Principale_Riporti.Gruppo.FINANZIARIO;

    @BeforeAll
    static void apreDatabaseTemporaneo() {
        VarStatiche.setWorkingDirectory(tempDir.toString() + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase(), "Impossibile creare il database H2 temporaneo per i test");
    }

    @AfterAll
    static void chiudeDatabase() throws Exception {
        Principale.MappaCryptoWallet.clear();
        DatabaseH2.Mappa_Wallet_Gruppo.clear();
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @BeforeEach
    void setUp() throws Exception {
        try (Statement st = DatabaseH2.connectionPersonale.createStatement()) {
            st.execute("DELETE FROM RIPORTI_UTILIZZI");
            st.execute("DELETE FROM RIPORTI_MINUSVALENZE");
            st.execute("DELETE FROM VERSAMENTI_DICHIARATO");
        }
    }

    private static BigDecimal d(String s) {
        return new BigDecimal(s);
    }

    private static Dichiarazioni.Dichiarazione rt(String anno, String netto, boolean definitiva, String creata) {
        Dichiarazioni.Dichiarazione dich = new Dichiarazioni.Dichiarazione();
        dich.Fam = Dichiarazioni.Famiglia.RT;
        dich.Anno = anno;
        dich.Totali.put(Principale_Dichiarazioni.TOT_RT_PLUS, netto);
        dich.Definitiva = definitiva;
        dich.Creata = creata;
        return dich;
    }

    private static Principale_Riporti.Minusvalenza minus(Principale_Riporti.Gruppo g, int origine, String perdita, String riportabile,
            boolean indicata, String provenienza) {
        return new Principale_Riporti.Minusvalenza(0, g, origine, d(perdita), d(riportabile), indicata, provenienza, "");
    }

    private static Principale_Riporti.Minusvalenza daArchivio(Principale_Riporti.Gruppo g, int origine, String perdita, String riportabile,
            boolean indicata) {
        return minus(g, origine, perdita, riportabile, indicata, Principale_Riporti.PROVENIENZA_DICHIARAZIONE);
    }

    /** Le domande con tutti i dati dell'utente vuoti, tranne quelli passati. */
    private static Principale_RiportiGuida.Esito esamina(int anno, Dichiarazioni.Dichiarazione bozza, List<Dichiarazioni.Dichiarazione> archivio,
            List<Principale_Riporti.Minusvalenza> minus, List<Principale_Riporti.Utilizzo> utilizzi, BigDecimal rt45, BigDecimal rt45Prima,
            BigDecimal rimborsoPrima) {
        return Principale_RiportiGuida.Esamina(anno, bozza, archivio, minus, utilizzi, rt45, rt45Prima, rimborsoPrima);
    }

    private static Principale_RiportiGuida.Esito esamina(int anno, Dichiarazioni.Dichiarazione bozza) {
        return esamina(anno, bozza, List.of(), List.of(), List.of(), null, null, null);
    }

    // ------------------------------------------------------------------------------------------ la perdita dell'anno

    @Test
    void unaPerditaDellAnnoSiChiedeSeSaraIndicata() {
        //2025: nessuna soglia, perdita 1000 interamente riportabile
        Principale_RiportiGuida.Esito e = esamina(2025, rt("2025", "-1000", false, "2026-06-01 10:00:00"));
        assertEquals(1, e.domande().size());
        Principale_RiportiGuida.Domanda dom = e.domande().get(0);
        assertEquals(Principale_RiportiGuida.Tipo.PERDITA, dom.tipo());
        assertEquals(2025, dom.minus().origine());
        assertEquals(CR, dom.minus().gruppo());
        assertEquals(0, d("1000").compareTo(dom.minus().riportabile()));
        assertTrue(dom.testo().contains("1.000,00") && dom.testo().contains("2029"), dom.testo());
        assertFalse(dom.minus().indicata(), "una bozza non è una dichiarazione presentata");
    }

    @Test
    void nel2023LaPerditaRiportabileELEccedenzaSopraLaSoglia() {
        //Circolare 30/E: 2500 di perdita, 2000 di soglia, 500 riportabili
        Principale_RiportiGuida.Domanda dom = esamina(2023, rt("2023", "-2500", false, "2024-06-01 10:00:00")).domande().get(0);
        assertEquals(0, d("500").compareTo(dom.minus().riportabile()));
        assertTrue(dom.testo().contains("500,00"), dom.testo());
    }

    @Test
    void unaPerditaGiaRegistrataONonDaRiportareNonSiChiede() {
        assertTrue(esamina(2025, rt("2025", "-1000", false, "x"), List.of(), List.of(daArchivio(CR, 2025, "1000", "1000", false)),
                List.of(), null, null, null).Vuoto(), "la risposta c'è già: quella registrata");
        assertTrue(esamina(2025, rt("2025", "300", false, "x")).Vuoto(), "un guadagno non ha niente da riportare");
        //2023: una perdita di 1500 sta sotto i 2000 della soglia, niente da riportare
        assertTrue(esamina(2023, rt("2023", "-1500", false, "x")).Vuoto());
    }

    // ------------------------------------------------------------------------------------------ minusvalenze ancora da confermare

    @Test
    void unaMinusvalenzaDaConfermareSiChiedeSoloQuandoCiSonoPlusvalenzeSuCuiUsarla() {
        List<Principale_Riporti.Minusvalenza> minus = List.of(daArchivio(CR, 2023, "3000", "1000", false));
        Principale_RiportiGuida.Esito e = esamina(2025, rt("2025", "1500", false, "x"), List.of(), minus, List.of(), null, null, null);
        assertEquals(1, e.domande().size());
        assertEquals(Principale_RiportiGuida.Tipo.CONFERMA, e.domande().get(0).tipo());
        assertTrue(e.domande().get(0).testo().contains("1.500,00") && e.domande().get(0).testo().contains("1.000,00"), e.domande().get(0).testo());
        //con un anno in perdita non c'è niente su cui usarla
        assertTrue(esamina(2025, rt("2025", "-100", false, "x"), List.of(), List.of(daArchivio(CR, 2023, "3000", "1000", false)),
                List.of(), null, null, null).domande().stream().noneMatch(x -> x.tipo() == Principale_RiportiGuida.Tipo.CONFERMA));
    }

    @Test
    void unaMinusvalenzaNonSiChiedeSeLaRispostaEGiaStataDataOSeNonSiPuoUsare() {
        Dichiarazioni.Dichiarazione b = rt("2025", "1500", false, "x");
        //già indicata, oppure risposta già data dall'utente
        assertTrue(esamina(2025, b, List.of(), List.of(daArchivio(CR, 2023, "3000", "1000", true)), List.of(), null, null, null).Vuoto());
        assertTrue(esamina(2025, b, List.of(), List.of(minus(CR, 2023, "3000", "1000", false, Principale_Riporti.PROVENIENZA_RISPOSTA)),
                List.of(), null, null, null).Vuoto());
        //scaduta: il 2020 vale fino al 2024, il 2025 non la usa più (gruppo finanziario, ma anche cripto sarebbe uguale)
        assertTrue(esamina(2025, b, List.of(), List.of(daArchivio(FIN, 2020, "3000", "3000", false)), List.of(), null, null, null).Vuoto());
        //già usata per intero negli anni prima
        Principale_Riporti.Minusvalenza usata = new Principale_Riporti.Minusvalenza(7, CR, 2023, d("3000"), d("1000"), false,
                Principale_Riporti.PROVENIENZA_DICHIARAZIONE, "");
        assertTrue(esamina(2025, b, List.of(), List.of(usata), List.of(new Principale_Riporti.Utilizzo(1, 7, 2024, d("1000"), "")), null, null, null).Vuoto());
        //dello stesso anno o dopo: non è un anno prima
        assertTrue(esamina(2023, rt("2023", "5000", false, "x"), List.of(), List.of(daArchivio(CR, 2023, "3000", "1000", false)), List.of(),
                null, null, null).Vuoto());
    }

    // ------------------------------------------------------------------------------------------ eccedenza dell'anno prima

    private static List<Dichiarazioni.Dichiarazione> archivio2025() {
        //2025: risultato 1000, RT89 260. Con RT45 scritto 400 si usano 260 e restano 140 di eccedenza
        return List.of(rt("2025", "1000", true, "2026-06-01 10:00:00"));
    }

    @Test
    void leccedenzaDellAnnoPrimaSiChiedeQuandoLRt45NonESuccesso() {
        Principale_RiportiGuida.Esito e = esamina(2026, rt("2026", "0", false, "x"), archivio2025(), List.of(), List.of(), null, d("400"), null);
        assertEquals(1, e.domande().size());
        Principale_RiportiGuida.Domanda dom = e.domande().get(0);
        assertEquals(Principale_RiportiGuida.Tipo.RIMBORSO, dom.tipo());
        assertEquals(0, d("140").compareTo(dom.credito()));
        assertNull(dom.rimborsoNoto());
        assertTrue(dom.testo().contains("140,00") && dom.testo().contains("RT112 col. 3") && dom.testo().contains("RX21"), dom.testo());
        assertTrue(dom.testo().contains("modello F24"), "dice che la compensazione non si toglie");
    }

    @Test
    void leccedenzaNonSiChiedeSeNonCeOSeLRt45ELoStesso() {
        Dichiarazioni.Dichiarazione b = rt("2026", "0", false, "x");
        //RT45 già scritto: la risposta è quella
        assertTrue(esamina(2026, b, archivio2025(), List.of(), List.of(), d("100"), d("400"), null).Vuoto());
        //eccedenza zero: con RT45 100 si usa tutto l'RT89, niente resta
        assertTrue(esamina(2026, b, archivio2025(), List.of(), List.of(), null, d("100"), null).Vuoto());
        //l'anno prima non è archiviato
        assertTrue(esamina(2026, b, List.of(), List.of(), List.of(), null, d("400"), null).Vuoto());
        //il 2023 è il primo anno
        assertTrue(esamina(2023, rt("2023", "0", false, "x"), List.of(), List.of(), List.of(), null, null, null).Vuoto());
    }

    @Test
    void ilRimborsoGiaDettoSiPropone() {
        Principale_RiportiGuida.Domanda dom = esamina(2026, rt("2026", "0", false, "x"), archivio2025(), List.of(), List.of(), null, d("400"), d("40"))
                .domande().get(0);
        assertEquals(0, d("40").compareTo(dom.rimborsoNoto()));
    }

    @Test
    void ilRimborsoNonPuoEssereNegativoSuperioreAlCreditoOSottoIlMinimo() {
        BigDecimal credito = d("140");
        assertNotNull(Principale_RiportiGuida.ControllaRimborso(Principale_RiportiGuida.Tipo.RIMBORSO, credito, d("-1")));
        assertNotNull(Principale_RiportiGuida.ControllaRimborso(Principale_RiportiGuida.Tipo.RIMBORSO, credito, d("141")));
        assertTrue(Principale_RiportiGuida.ControllaRimborso(Principale_RiportiGuida.Tipo.RIMBORSO, credito, d("5")).contains("RX21 colonna 4 non può essere inferiore a 12"));
        assertTrue(Principale_RiportiGuida.ControllaRimborso(Principale_RiportiGuida.Tipo.RIMBORSO_BOLLO, credito, d("5")).contains("RX27"), "il bollo ha un altro rigo");
        assertNull(Principale_RiportiGuida.ControllaRimborso(Principale_RiportiGuida.Tipo.RIMBORSO, credito, d("0")));
        assertNull(Principale_RiportiGuida.ControllaRimborso(Principale_RiportiGuida.Tipo.RIMBORSO, credito, d("12")));
        assertNull(Principale_RiportiGuida.ControllaRimborso(Principale_RiportiGuida.Tipo.RIMBORSO, credito, d("140")));
        assertNull(Principale_RiportiGuida.ControllaRimborso(Principale_RiportiGuida.Tipo.RIMBORSO, credito, null));
    }

    @Test
    void lRt45EIlCreditoMenoIlRimborso() {
        assertEquals(0, d("100").compareTo(Principale_RiportiGuida.Rt45Da(d("140"), d("40"))));
        assertEquals(0, d("140").compareTo(Principale_RiportiGuida.Rt45Da(d("140"), null)));
        assertEquals(0, d("0").compareTo(Principale_RiportiGuida.Rt45Da(d("140"), d("140"))));
        assertEquals(0, d("100").compareTo(Principale_RiportiGuida.Rt45Da(d("140.40"), d("40"))), "in euro interi");
    }

    @Test
    void laPropostaDellRt45TogliIlRimborsoMaNonLaCompensazione() {
        //eccedenza 140, di cui 40 chiesti a rimborso: nell'RT112 colonna 1 dell'anno dopo restano 100
        Principale_Riporti.PropostaRt45 p = Principale_Riporti.ProponiRt45(2026, archivio2025(), List.of(), List.of(), d("400"), d("40"));
        assertEquals(0, d("100").compareTo(p.importo()));
        assertTrue(p.nota().contains("40") && p.nota().contains("colonna 4"), p.nota());
        //senza la risposta resta tutta l'eccedenza e la nota dice che non si sa
        Principale_Riporti.PropostaRt45 senza = Principale_Riporti.ProponiRt45(2026, archivio2025(), List.of(), List.of(), d("400"), null);
        assertEquals(0, d("140").compareTo(senza.importo()));
        assertTrue(senza.nota().contains("non sa"), senza.nota());
        //un rimborso che supera il credito non lo porta sotto zero
        assertEquals(0, d("0").compareTo(Principale_Riporti.ProponiRt45(2026, archivio2025(), List.of(), List.of(), d("400"), d("500")).importo()));
    }

    // ------------------------------------------------------------------------------------------ credito del bollo (W/RW)

    private static Principale_Versamenti.Dati datiRw(int anno, String rw8) {
        return new Principale_Versamenti.Dati(anno, d(rw8), null, null, "definitiva del 2025-06-10", "non archiviata");
    }

    private static Principale_Versamenti.Versamento pagato(String codice, int annoRif, String importo) {
        return new Principale_Versamenti.Versamento(0, codice, annoRif, java.time.LocalDate.of(annoRif, 11, 20), d(importo), "", 0);
    }

    @Test
    void ilCreditoDelBolloDellAnnoPrimaSiChiedeQuandoLaColonna2NonCe() {
        //2024: colonna 1 200 meno acconti 260 = credito 60
        var acconti = List.of(pagato("1728", 2024, "100"), pagato("1729", 2024, "160"));
        Principale_RiportiGuida.Domanda dom = Principale_RiportiGuida.DomandaRimborsoBollo(2025, acconti, datiRw(2024, "200"), null, null);
        assertNotNull(dom);
        assertEquals(Principale_RiportiGuida.Tipo.RIMBORSO_BOLLO, dom.tipo());
        assertEquals(0, d("60").compareTo(dom.credito()));
        assertEquals("RX27", dom.tipo().rigoRimborso);
        assertEquals("RW8 colonna 2", dom.tipo().rigoRiporto);
        assertTrue(dom.testo().contains("60,00") && dom.testo().contains("RX27 colonna 4") && dom.testo().contains("modello F24"), dom.testo());
        assertTrue(dom.tipo().Rimborso());
        assertFalse(Principale_RiportiGuida.Tipo.PERDITA.Rimborso());
    }

    @Test
    void ilCreditoDelBolloNonSiChiedeSeNonCeOSeLaColonna2ESegnata() {
        var acconti = List.of(pagato("1728", 2024, "100"), pagato("1729", 2024, "160"));
        //colonna 2 già scritta
        assertNull(Principale_RiportiGuida.DomandaRimborsoBollo(2025, acconti, datiRw(2024, "200"), d("60"), null));
        //nessun credito: 200 meno 150 = debito
        assertNull(Principale_RiportiGuida.DomandaRimborsoBollo(2025, List.of(pagato("1728", 2024, "150")), datiRw(2024, "200"), null, null));
        //W/RW dell'anno prima non archiviato
        assertNull(Principale_RiportiGuida.DomandaRimborsoBollo(2025, acconti, new Principale_Versamenti.Dati(2024, null, null, null, null, null), null, null));
        //il primo anno del bollo non ha un anno prima
        assertNull(Principale_RiportiGuida.DomandaRimborsoBollo(Principale_Versamenti.ANNO_MINIMO, acconti, datiRw(2023, "200"), null, null));
    }

    @Test
    void ilRimborsoDelBolloScriveRx27Colonna4DellAnnoPrimaERw8Colonna2() {
        var acconti = List.of(pagato("1728", 2024, "100"), pagato("1729", 2024, "160"));
        Principale_RiportiGuida.Domanda dom = Principale_RiportiGuida.DomandaRimborsoBollo(2025, acconti, datiRw(2024, "200"), null, null);
        //un rimborso sotto il minimo non scrive niente
        assertFalse(Principale_RiportiGuida.Applica(List.of(new Principale_RiportiGuida.Risposta(dom, null, d("5")))));
        assertNull(VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RX27_COL4, 2024));
        assertNull(VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RW8_COL2, 2025));
        //40 di rimborso: colonna 2 = 20, RX27 colonna 4 del 2024 = 40
        assertTrue(Principale_RiportiGuida.Applica(List.of(new Principale_RiportiGuida.Risposta(dom, null, d("40")))));
        assertEquals(0, d("40").compareTo(VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RX27_COL4, 2024)));
        assertEquals(0, d("20").compareTo(VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RW8_COL2, 2025)));
        assertNull(VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RX21_COL4, 2024), "il rimborso del T/RT è un'altra chiave");
        //e ora la domanda non si fa più
        assertNull(Principale_RiportiGuida.DomandaRimborsoBollo(2025, acconti, datiRw(2024, "200"),
                VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RW8_COL2, 2025), d("40")));
    }

    @Test
    void ilRimborsoZeroDelBolloEUnaRispostaECopiaTuttoIlCredito() {
        var acconti = List.of(pagato("1728", 2024, "100"), pagato("1729", 2024, "160"));
        Principale_RiportiGuida.Domanda dom = Principale_RiportiGuida.DomandaRimborsoBollo(2025, acconti, datiRw(2024, "200"), null, null);
        assertTrue(Principale_RiportiGuida.Applica(List.of(new Principale_RiportiGuida.Risposta(dom, null, d("0")))));
        assertNotNull(VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RX27_COL4, 2024));
        assertEquals(0, d("60").compareTo(VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RW8_COL2, 2025)));
    }

    @Test
    void laPerditaDiUnAnnoPrimaDel2023SiChiedeFuoriDalleSezioni() {
        Principale_MieDichiarazioni.Dati dati = new Principale_MieDichiarazioni.Dati(List.of(), List.of(), List.of(), (k, a) -> null, List.of(),
                java.time.LocalDate.of(2026, 12, 23));
        assertEquals(List.of(Principale_RiportiGuida.Tipo.PERDITA),
                tipi(Principale_RiportiGuida.DomandeAnnoVecchio(dati, rt("2022", "-1000", false, "2023-05-01 10:00:00"))));
        assertTrue(Principale_RiportiGuida.DomandeAnnoVecchio(dati, rt("2022", "1000", false, "2023-05-01 10:00:00")).isEmpty());
    }

    private static List<Principale_RiportiGuida.Tipo> tipi(List<Principale_RiportiGuida.Domanda> domande) {
        return domande.stream().map(Principale_RiportiGuida.Domanda::tipo).toList();
    }

    // ------------------------------------------------------------------------------------------ la bozza è quella dell'anno

    @Test
    void laBozzaPrendeIlPostoDiQuelloCheCeGiaInArchivioPerLoStessoAnno() {
        Dichiarazioni.Dichiarazione vecchia = rt("2025", "5000", true, "2026-01-01 10:00:00");
        Dichiarazioni.Dichiarazione altroAnno = rt("2024", "10", true, "2025-01-01 10:00:00");
        Dichiarazioni.Dichiarazione rw = rt("2025", "1", true, "2026-01-01 10:00:00");
        rw.Fam = Dichiarazioni.Famiglia.RW;
        Dichiarazioni.Dichiarazione bozza = rt("2025", "-1000", false, "2026-06-01 10:00:00");
        List<Dichiarazioni.Dichiarazione> out = Principale_RiportiGuida.ConBozza(List.of(vecchia, altroAnno, rw), bozza);
        assertEquals(3, out.size());
        assertSame(bozza, out.get(0));
        assertFalse(out.contains(vecchia));
        assertTrue(out.contains(altroAnno) && out.contains(rw));
        //e la perdita della bozza si chiede anche se in archivio c'è una definitiva in guadagno
        assertEquals(1, esamina(2025, bozza, List.of(vecchia), List.of(), List.of(), null, null, null).domande().size());
    }

    @Test
    void unaDichiarazioneCheNonEUnRtNonHaDomande() {
        Dichiarazioni.Dichiarazione rw = rt("2025", "-1000", false, "x");
        rw.Fam = Dichiarazioni.Famiglia.RW;
        assertTrue(esamina(2025, rw).Vuoto());
        assertTrue(esamina(2024, rt("2025", "-1000", false, "x")).Vuoto(), "l'anno chiesto non è quello della bozza");
        assertTrue(esamina(2025, null).Vuoto());
    }

    // ------------------------------------------------------------------------------------------ cosa scrivono le risposte

    private static Principale_Riporti.Minusvalenza letta(int origine, Principale_Riporti.Gruppo g) {
        return RiportiFiscali.LeggiMinusvalenze().stream().filter(m -> m.origine() == origine && m.gruppo() == g).findFirst().orElse(null);
    }

    @Test
    void laRispostaSiSullaPerditaLaRegistraIndicata() {
        Principale_RiportiGuida.Domanda dom = esamina(2025, rt("2025", "-1000", false, "x")).domande().get(0);
        assertTrue(Principale_RiportiGuida.Applica(List.of(new Principale_RiportiGuida.Risposta(dom, Boolean.TRUE, null))));
        Principale_Riporti.Minusvalenza m = letta(2025, CR);
        assertNotNull(m);
        assertTrue(m.indicata());
        assertEquals(0, d("1000").compareTo(m.riportabile()));
        assertEquals(Principale_Riporti.PROVENIENZA_DICHIARAZIONE, m.provenienza());
        //e adesso la guida non la richiede più
        assertTrue(esamina(2025, rt("2025", "-1000", false, "x"), List.of(), RiportiFiscali.LeggiMinusvalenze(), List.of(), null, null, null).Vuoto());
    }

    @Test
    void laRispostaNoLaRegistraNonIndicataEnonLaRichiedePiu() {
        Principale_RiportiGuida.Domanda dom = esamina(2025, rt("2025", "-1000", false, "x")).domande().get(0);
        assertTrue(Principale_RiportiGuida.Applica(List.of(new Principale_RiportiGuida.Risposta(dom, Boolean.FALSE, null))));
        Principale_Riporti.Minusvalenza m = letta(2025, CR);
        assertFalse(m.indicata());
        assertEquals(Principale_Riporti.PROVENIENZA_RISPOSTA, m.provenienza());
        //un anno dopo con plusvalenze non la chiede come minusvalenza da confermare: l'utente ha detto di no
        assertTrue(esamina(2026, rt("2026", "800", false, "x"), List.of(), RiportiFiscali.LeggiMinusvalenze(), List.of(), null, null, null).Vuoto());
    }

    @Test
    void rimandareNonScriveNiente() {
        Principale_RiportiGuida.Domanda dom = esamina(2025, rt("2025", "-1000", false, "x")).domande().get(0);
        assertTrue(Principale_RiportiGuida.Applica(List.of(new Principale_RiportiGuida.Risposta(dom, null, null))));
        assertTrue(RiportiFiscali.LeggiMinusvalenze().isEmpty());
        assertEquals(1, esamina(2025, rt("2025", "-1000", false, "x")).domande().size(), "la domanda si ripropone");
    }

    @Test
    void confermareUnaMinusvalenzaLaCambiaSenzaPerdereGliUtilizzi() {
        int id = RiportiFiscali.ScriviMinusvalenza(daArchivio(CR, 2023, "3000", "1000", false));
        Principale_Riporti.Minusvalenza registrata = RiportiFiscali.LeggiMinusvalenze().get(0);
        assertEquals(id, registrata.id());
        Principale_RiportiGuida.Domanda dom = esamina(2025, rt("2025", "1500", false, "x"), List.of(), List.of(registrata), List.of(), null, null, null)
                .domande().get(0);
        assertTrue(Principale_RiportiGuida.Applica(List.of(new Principale_RiportiGuida.Risposta(dom, Boolean.TRUE, null))));
        assertEquals(1, RiportiFiscali.LeggiMinusvalenze().size(), "stessa riga, non una nuova");
        assertTrue(letta(2023, CR).indicata());
        assertEquals(id, letta(2023, CR).id());
    }

    @Test
    void ilRimborsoScriveRx21Colonna4DellAnnoPrimaELRt45DellAnno() {
        Principale_RiportiGuida.Domanda dom = esamina(2026, rt("2026", "0", false, "x"), archivio2025(), List.of(), List.of(), null, d("400"), null)
                .domande().get(0);
        assertTrue(Principale_RiportiGuida.Applica(List.of(new Principale_RiportiGuida.Risposta(dom, null, d("40")))));
        assertEquals(0, d("40").compareTo(VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RX21_COL4, 2025)));
        assertEquals(0, d("100").compareTo(VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RT45, 2026)));
        assertNull(VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RX21_COL4, 2026), "è dell'anno prima, non di questo");
    }

    @Test
    void ilRimborsoZeroEUnaRispostaESiConservaDistintoDallAssenza() {
        Principale_RiportiGuida.Domanda dom = esamina(2026, rt("2026", "0", false, "x"), archivio2025(), List.of(), List.of(), null, d("400"), null)
                .domande().get(0);
        assertTrue(Principale_RiportiGuida.Applica(List.of(new Principale_RiportiGuida.Risposta(dom, null, d("0")))));
        assertNotNull(VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RX21_COL4, 2025), "zero è una risposta");
        assertEquals(0, d("140").compareTo(VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RT45, 2026)));
    }

    @Test
    void unRimborsoNonValidoNonScriveNiente() {
        Principale_RiportiGuida.Domanda dom = esamina(2026, rt("2026", "0", false, "x"), archivio2025(), List.of(), List.of(), null, d("400"), null)
                .domande().get(0);
        assertFalse(Principale_RiportiGuida.Applica(List.of(new Principale_RiportiGuida.Risposta(dom, null, d("5")))));
        assertNull(VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RX21_COL4, 2025));
        assertNull(VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RT45, 2026));
        //senza risposta (campo vuoto) neanche
        assertTrue(Principale_RiportiGuida.Applica(List.of(new Principale_RiportiGuida.Risposta(dom, null, null))));
        assertNull(VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RT45, 2026));
    }

    @Test
    void dopoLaRispostaLaGuidaNonRichiedeLEccedenza() {
        Principale_RiportiGuida.Domanda dom = esamina(2026, rt("2026", "0", false, "x"), archivio2025(), List.of(), List.of(), null, d("400"), null)
                .domande().get(0);
        Principale_RiportiGuida.Applica(List.of(new Principale_RiportiGuida.Risposta(dom, null, d("40"))));
        assertTrue(esamina(2026, rt("2026", "0", false, "x"), archivio2025(), List.of(), List.of(), VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RT45, 2026),
                d("400"), VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RX21_COL4, 2025)).Vuoto());
    }

    // ------------------------------------------------------------------------------------------ l'uso dell'anno

    @Test
    void lUsoPropostoSiChiedeSoloSeNonCeGiaEQuandoLeMinusvalenzeSonoIndicate() {
        //2025: plusvalenza 1500, minusvalenza 2023 indicata con 1000 riportabili: si usano 1000
        Principale_Riporti.Minusvalenza m = new Principale_Riporti.Minusvalenza(5, CR, 2023, d("3000"), d("1000"), true, "x", "");
        Dichiarazioni.Dichiarazione b = rt("2025", "1500", false, "x");
        List<Principale_Riporti.Utilizzo> uso = Principale_RiportiGuida.UsoProposto(2025, b, List.of(), List.of(m), List.of());
        assertEquals(1, uso.size());
        assertEquals(5, uso.get(0).minusId());
        assertEquals(2025, uso.get(0).anno());
        assertEquals(0, d("1000").compareTo(Principale_RiportiGuida.Totale(uso)));
        //già registrato per quell'anno: non si ripropone
        assertTrue(Principale_RiportiGuida.UsoProposto(2025, b, List.of(), List.of(m), List.of(new Principale_Riporti.Utilizzo(1, 5, 2025, d("300"), ""))).isEmpty());
        //non indicata: non si usa
        Principale_Riporti.Minusvalenza no = new Principale_Riporti.Minusvalenza(5, CR, 2023, d("3000"), d("1000"), false, "x", "");
        assertTrue(Principale_RiportiGuida.UsoProposto(2025, b, List.of(), List.of(no), List.of()).isEmpty());
        //anno in perdita
        assertTrue(Principale_RiportiGuida.UsoProposto(2025, rt("2025", "-5", false, "x"), List.of(), List.of(m), List.of()).isEmpty());
    }

    @Test
    void lUsoTieneContoDelleRisposteDateInPrima() {
        //la minusvalenza del 2023 è da confermare: finché non si risponde sì non si usa
        int id = RiportiFiscali.ScriviMinusvalenza(daArchivio(CR, 2023, "3000", "1000", false));
        Dichiarazioni.Dichiarazione b = rt("2025", "1500", false, "x");
        assertTrue(Principale_RiportiGuida.UsoProposto(2025, b, List.of(), RiportiFiscali.LeggiMinusvalenze(), List.of()).isEmpty());
        Principale_RiportiGuida.Domanda dom = esamina(2025, b, List.of(), RiportiFiscali.LeggiMinusvalenze(), List.of(), null, null, null).domande().get(0);
        Principale_RiportiGuida.Applica(List.of(new Principale_RiportiGuida.Risposta(dom, Boolean.TRUE, null)));
        List<Principale_Riporti.Utilizzo> uso = Principale_RiportiGuida.UsoProposto(2025, b, List.of(), RiportiFiscali.LeggiMinusvalenze(), List.of());
        assertEquals(1, uso.size());
        assertEquals(id, uso.get(0).minusId());
        assertEquals(0, d("1000").compareTo(Principale_RiportiGuida.Totale(uso)));
    }

    @Test
    void ilGruppoCriptoEQuelloFinanziarioNonSiCompensano() {
        //una perdita cripto del 2022 sta nel gruppo finanziario: contro una plusvalenza cripto del 2025 non si propone
        Principale_Riporti.Minusvalenza m2022 = new Principale_Riporti.Minusvalenza(9, FIN, 2022, d("812.50"), d("812.50"), true, "x", "");
        assertTrue(Principale_RiportiGuida.UsoProposto(2025, rt("2025", "2400.40", false, "x"), List.of(), List.of(m2022), List.of()).isEmpty());
        //e non si chiede nemmeno di confermarla se non è indicata: non è una minusvalenza usabile contro quelle plusvalenze
        Principale_Riporti.Minusvalenza no2022 = daArchivio(FIN, 2022, "812.50", "812.50", false);
        assertTrue(esamina(2025, rt("2025", "2400.40", false, "x"), List.of(), List.of(no2022), List.of(), null, null, null).domande().stream()
                .noneMatch(x -> x.tipo() == Principale_RiportiGuida.Tipo.CONFERMA));
    }

    @Test
    void lElencoDelleDomandeNonCambiaLaBozza() {
        Dichiarazioni.Dichiarazione b = rt("2025", "-1000", false, "x");
        String prima = b.Totali.toString() + b.Errori + b.Definitiva;
        esamina(2025, b);
        Principale_RiportiGuida.UsoProposto(2025, b, new ArrayList<>(), List.of(), List.of());
        assertEquals(prima, b.Totali.toString() + b.Errori + b.Definitiva, "la guida non scrive mai nella bozza");
    }

    /** Le domande «importo» della scheda Le mie dichiarazioni: il valore si scrive così com'è, zero compreso, in unità di euro. */
    @Test
    void leRisposteImportoSiScrivonoNeiValoriDichiarati() {
        for (Principale_RiportiGuida.Tipo t : Principale_RiportiGuida.Tipo.values()) {
            if (!t.Importo()) continue;
            assertNotNull(t.rigo, t.name());
            Principale_RiportiGuida.Domanda q = new Principale_RiportiGuida.Domanda(t, 2025, null, null, null, "t", "testo");
            assertTrue(Principale_RiportiGuida.Applica(List.of(new Principale_RiportiGuida.Risposta(q, null, d("12.60")))), t.name());
            assertEquals(0, d("13").compareTo(VersamentiF24.LeggiDichiarato(t.chiave, 2025)), t.name() + ": in unità di euro");
            assertTrue(Principale_RiportiGuida.Applica(List.of(new Principale_RiportiGuida.Risposta(q, null, d("0")))));
            assertEquals(0, BigDecimal.ZERO.compareTo(VersamentiF24.LeggiDichiarato(t.chiave, 2025)), t.name() + ": zero è una risposta");
            //nessuna risposta: resta quello di prima
            assertTrue(Principale_RiportiGuida.Applica(List.of(new Principale_RiportiGuida.Risposta(q, null, null))));
            assertEquals(0, BigDecimal.ZERO.compareTo(VersamentiF24.LeggiDichiarato(t.chiave, 2025)));
            assertFalse(Principale_RiportiGuida.Applica(List.of(new Principale_RiportiGuida.Risposta(q, null, d("-1")))), t.name() + ": un negativo no");
        }
        assertEquals(VersamentiF24.CHIAVE_RT90, Principale_RiportiGuida.Tipo.IMPOSTA_RT90.chiave);
        assertFalse(Principale_RiportiGuida.Tipo.RIMBORSO.Importo());
        assertFalse(Principale_RiportiGuida.Tipo.PERDITA.Importo());
    }

    // ------------------------------------------------------------------------------------------ correggere una risposta

    private static Principale_RiportiGuida.Domanda perdita(Principale_Riporti.Minusvalenza m) {
        return new Principale_RiportiGuida.Domanda(Principale_RiportiGuida.Tipo.PERDITA, m.origine(), m, null, null, "t", "testo");
    }

    private static Principale_RiportiGuida.Domanda importo(Principale_RiportiGuida.Tipo t, int anno, BigDecimal credito) {
        return new Principale_RiportiGuida.Domanda(t, anno, null, credito, null, "t", "testo");
    }

    private static Principale_RiportiGuida.Risposta scritto(Principale_RiportiGuida.Domanda q, String valore) {
        return new Principale_RiportiGuida.Risposta(q, null, valore == null ? null : d(valore));
    }

    @Test
    void correggereUnaPerditaPassaDaNoASiEAlContrarioESiPuoTogliere() {
        int id = RiportiFiscali.ScriviMinusvalenza(minus(CR, 2024, "5000", "3000", false, Principale_Riporti.PROVENIENZA_RISPOSTA));
        assertEquals(Boolean.FALSE, Principale_RiportiGuida.RispostaNota(letta(2024, CR)));
        assertTrue(Principale_RiportiGuida.Correggi(List.of(new Principale_RiportiGuida.Risposta(perdita(letta(2024, CR)), Boolean.TRUE, null))));
        assertTrue(letta(2024, CR).indicata());
        assertEquals(Principale_Riporti.PROVENIENZA_DICHIARAZIONE, letta(2024, CR).provenienza(), "un sì torna com'è nella dichiarazione");
        assertTrue(Principale_RiportiGuida.Correggi(List.of(new Principale_RiportiGuida.Risposta(perdita(letta(2024, CR)), Boolean.FALSE, null))));
        assertEquals(Boolean.FALSE, Principale_RiportiGuida.RispostaNota(letta(2024, CR)));
        assertTrue(Principale_RiportiGuida.Correggi(List.of(new Principale_RiportiGuida.Risposta(perdita(letta(2024, CR)), null, null))));
        assertNull(Principale_RiportiGuida.RispostaNota(letta(2024, CR)), "tolta: la domanda si rifà");
        assertEquals(id, letta(2024, CR).id(), "stessa riga, gli utilizzi restano");
        assertEquals(1, RiportiFiscali.LeggiMinusvalenze().size());
    }

    @Test
    void correggereUnImportoLoRiscriveEUnCampoVuotoLoToglie() {
        Principale_RiportiGuida.Domanda q = importo(Principale_RiportiGuida.Tipo.IMPOSTA_RT90, 2025, null);
        assertTrue(Principale_RiportiGuida.Correggi(List.of(scritto(q, "1690"))));
        assertTrue(Principale_RiportiGuida.Correggi(List.of(scritto(q, "1600"))));
        assertEquals(0, d("1600").compareTo(VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RT90, 2025)));
        assertTrue(Principale_RiportiGuida.Correggi(List.of(scritto(q, null))));
        assertNull(VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RT90, 2025));
    }

    @Test
    void togliereUnRimborsoToglieAncheIlCreditoRiportatoELaParteGiaUsata() {
        Principale_RiportiGuida.Domanda q = new Principale_RiportiGuida.Domanda(Principale_RiportiGuida.Tipo.RIMBORSO_BOLLO, 2025, null, d("60"), d("40"), "t", "testo");
        assertTrue(Principale_RiportiGuida.Correggi(List.of(scritto(q, "20"))));
        assertEquals(0, d("40").compareTo(VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RW8_COL2, 2025)));
        assertTrue(VersamentiF24.ScriviDichiarato(VersamentiF24.CHIAVE_RW8_COL3, 2025, d("10")));
        assertTrue(Principale_RiportiGuida.Correggi(List.of(scritto(q, null))));
        assertNull(VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RX27_COL4, 2024));
        assertNull(VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RW8_COL2, 2025));
        assertNull(VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RW8_COL3, 2025), "senza credito non c'è una parte già usata");
    }

    @Test
    void laRispostaSugliAccontiSiScriveESiToglie() {
        Principale_RiportiGuida.Domanda q = new Principale_RiportiGuida.Domanda(Principale_RiportiGuida.Tipo.ACCONTI_BOLLO, 2025, null, BigDecimal.ZERO, null, "t", "testo");
        assertTrue(Principale_RiportiGuida.Applica(List.of(new Principale_RiportiGuida.Risposta(q, null, null))));
        assertNull(VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RW8_ACCONTI, 2025), "rimandata: non si scrive");
        assertTrue(Principale_RiportiGuida.Applica(List.of(new Principale_RiportiGuida.Risposta(q, Boolean.TRUE, null))));
        assertNotNull(VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RW8_ACCONTI, 2025));
        assertTrue(Principale_RiportiGuida.Correggi(List.of(new Principale_RiportiGuida.Risposta(q, Boolean.TRUE, null))));
        assertNotNull(VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RW8_ACCONTI, 2025));
        assertTrue(Principale_RiportiGuida.Correggi(List.of(new Principale_RiportiGuida.Risposta(q, null, null))));
        assertNull(VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RW8_ACCONTI, 2025), "tolta: la domanda si rifà");
    }

    @Test
    void laParteGiaUsataNonSuperaIlCredito() {
        Principale_RiportiGuida.Domanda credito = importo(Principale_RiportiGuida.Tipo.CREDITO_RT45, 2024, null);
        Principale_RiportiGuida.Domanda usato = importo(Principale_RiportiGuida.Tipo.COMPENSATO_RT112, 2024, d("400"));
        assertNull(Principale_RiportiGuida.ControllaInsieme(List.of(scritto(usato, "400"))));
        assertNotNull(Principale_RiportiGuida.ControllaInsieme(List.of(scritto(usato, "401"))), "da sola vale il credito della domanda");
        //corretti insieme vale il credito appena scritto
        assertNotNull(Principale_RiportiGuida.ControllaInsieme(List.of(scritto(credito, "100"), scritto(usato, "150"))));
        assertNull(Principale_RiportiGuida.ControllaInsieme(List.of(scritto(credito, "500"), scritto(usato, "450"))));
        assertNull(Principale_RiportiGuida.ControllaInsieme(List.of(scritto(credito, null), scritto(usato, null))));
        //lo stesso per un credito ricavato dal rimborso: 400 meno 300 chiesti a rimborso
        Principale_RiportiGuida.Domanda rimborso = new Principale_RiportiGuida.Domanda(Principale_RiportiGuida.Tipo.RIMBORSO, 2024, null, d("400"), null, "t", "testo");
        assertNotNull(Principale_RiportiGuida.ControllaInsieme(List.of(scritto(rimborso, "300"), scritto(usato, "150"))));
    }
}
