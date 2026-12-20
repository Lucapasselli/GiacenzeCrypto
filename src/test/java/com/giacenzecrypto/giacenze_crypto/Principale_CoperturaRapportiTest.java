package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Copertura per rapporto (18/12/2026). Difendono:
 * <ul>
 *   <li>il calcolo dei giorni coperti e delle lacune, con valori fatti a mano (anno intero, estratti che si toccano, che si
 *       sovrappongono, che escono dall'anno, anno bisestile e anno in corso);</li>
 *   <li>cosa <b>non</b> conta: una nota, un documento di importazione, un estratto senza rapporto o con il periodo a metà;</li>
 *   <li>due scritture dello stesso rapporto («Conto A», «  conto  a ») che sono un rapporto solo;</li>
 *   <li>il registro: il rapporto si scrive e si legge, un dato vuoto non cancella quello che c'è dove deve (ricarica dello stesso
 *       file) e lo cancella dove deve (la modifica dell'utente).</li>
 * </ul>
 */
class Principale_CoperturaRapportiTest {

    @TempDir
    static Path tempDir;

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
    void puliscePartenza() {
        DocumentiFonte.ScartaBuffer();
        for (DocumentiFonte.Documento d : DocumentiFonte.Elenco()) {
            DocumentiFonte.Annulla(d.Id);
        }
    }

    private static int prossimoId = 1;

    /** Un estratto fatto a mano, senza passare dal registro. */
    private static DocumentiFonte.Documento estratto(String rapporto, String dal, String al) {
        DocumentiFonte.Documento d = new DocumentiFonte.Documento();
        d.Id = prossimoId++;
        d.Tipo = DocumentiFonte.TIPO_GIUSTIFICATIVO;
        d.Rapporto = rapporto;
        d.PeriodoDal = dal;
        d.PeriodoAl = al;
        return d;
    }

    private static LocalDate g(String s) {
        return LocalDate.parse(s);
    }

    private static Principale_CoperturaRapporti.Riga unica(int anno, LocalDate oggi, DocumentiFonte.Documento... docs) {
        List<Principale_CoperturaRapporti.Riga> r = Principale_CoperturaRapporti.Calcola(anno, List.of(docs), oggi);
        assertEquals(1, r.size());
        return r.get(0);
    }

    private static File file(String nome, String contenuto) throws Exception {
        File f = new File(tempDir.toFile(), nome);
        Files.writeString(f.toPath(), contenuto, StandardCharsets.UTF_8);
        return f;
    }

    // ------------------------------------------------------------------
    // CALCOLO
    // ------------------------------------------------------------------

    @Test
    void unaLacunaDiUnMeseInMezzoAllAnno() {
        //Gennaio-giugno in due estratti che si toccano (31 marzo, poi 1 aprile), luglio senza, agosto-dicembre
        Principale_CoperturaRapporti.Riga r = unica(2025, g("2026-01-10"),
                estratto("Conto A", "2025-01-01", "2025-03-31"),
                estratto("Conto A", "2025-04-01", "2025-06-30"),
                estratto("Conto A", "2025-08-01", "2025-12-31"));
        assertEquals("Conto A", r.nome());
        assertEquals(365, r.giorniAttesi());
        assertEquals(334, r.giorniCoperti(), "365 giorni meno i 31 di luglio");
        assertEquals(31, r.giorniScoperti());
        assertEquals(List.of(new Principale_CoperturaRapporti.Intervallo(g("2025-07-01"), g("2025-07-31"))), r.lacune());
        assertEquals(2, r.coperti().size(), "i due estratti che si toccano diventano un tratto solo");
        assertEquals(3, r.estrattiNellAnno());
        assertEquals(Principale_CoperturaRapporti.Stato.CON_LACUNE, r.stato());
        assertEquals("2025-07-01 / 2025-07-31", r.testoLacune());
    }

    @Test
    void unEstrattoCheEsceDallAnnoSiTagliaESiSovrappone() {
        //Il primo parte dal 2024 e finisce il 15 febbraio, il secondo copre da febbraio a dicembre: insieme l'anno intero
        Principale_CoperturaRapporti.Riga r = unica(2025, g("2026-01-10"),
                estratto("Conto A", "2024-10-01", "2025-02-15"),
                estratto("Conto A", "2025-02-10", "2026-03-01"));
        assertEquals(Principale_CoperturaRapporti.Stato.COPERTO, r.stato());
        assertEquals(365, r.giorniCoperti());
        assertEquals(0, r.giorniScoperti());
        assertTrue(r.lacune().isEmpty());
        assertEquals("", r.testoLacune());
    }

    @Test
    void unEstrattoDiUnAltroAnnoNonCopreQuestoAnno() {
        Principale_CoperturaRapporti.Riga r = unica(2025, g("2026-01-10"),
                estratto("Conto A", "2023-01-01", "2023-12-31"));
        assertEquals(Principale_CoperturaRapporti.Stato.NESSUN_ESTRATTO, r.stato());
        assertEquals(0, r.estrattiNellAnno());
        assertEquals(365, r.giorniScoperti(), "un conto chiuso prima dell'anno ha tutti i giorni scoperti: la vista non sa quando si chiude");
    }

    @Test
    void annoBisestile() {
        Principale_CoperturaRapporti.Riga r = unica(2024, g("2026-01-10"), estratto("Conto A", "2024-01-01", "2024-12-31"));
        assertEquals(366, r.giorniAttesi());
        assertEquals(366, r.giorniCoperti());
        assertEquals(Principale_CoperturaRapporti.Stato.COPERTO, r.stato());
    }

    @Test
    void annoInCorsoSiContaFinoAOggi() {
        //1 gennaio - 10 marzo 2025 sono 31 + 28 + 10 = 69 giorni, l'estratto arriva a fine febbraio (59 giorni)
        Principale_CoperturaRapporti.Riga r = unica(2025, g("2025-03-10"), estratto("Conto A", "2025-01-01", "2025-02-28"));
        assertEquals(g("2025-03-10"), r.atteso().al());
        assertEquals(69, r.giorniAttesi());
        assertEquals(59, r.giorniCoperti());
        assertEquals(10, r.giorniScoperti());
        assertEquals("2025-03-01 / 2025-03-10", r.testoLacune());
        //Un estratto che arriva oltre oggi non fa uscire i giorni dal periodo atteso
        Principale_CoperturaRapporti.Riga intero = unica(2025, g("2025-03-10"), estratto("Conto A", "2025-01-01", "2025-12-31"));
        assertEquals(69, intero.giorniCoperti());
        assertEquals(Principale_CoperturaRapporti.Stato.COPERTO, intero.stato());
    }

    @Test
    void unaLacunaDiUnSoloGiornoSiScriveConUnaData() {
        Principale_CoperturaRapporti.Riga r = unica(2025, g("2026-01-10"),
                estratto("Conto A", "2025-01-01", "2025-07-03"),
                estratto("Conto A", "2025-07-05", "2025-10-31"));
        assertEquals(List.of(new Principale_CoperturaRapporti.Intervallo(g("2025-07-04"), g("2025-07-04")),
                new Principale_CoperturaRapporti.Intervallo(g("2025-11-01"), g("2025-12-31"))), r.lacune());
        assertEquals("2025-07-04, 2025-11-01 / 2025-12-31", r.testoLacune());
    }

    @Test
    void ancheLaLacunaInTestaEquellaInCodaSiVedono() {
        Principale_CoperturaRapporti.Riga r = unica(2025, g("2026-01-10"), estratto("Conto A", "2025-03-01", "2025-03-31"));
        assertEquals("2025-01-01 / 2025-02-28, 2025-04-01 / 2025-12-31", r.testoLacune());
        assertEquals(31, r.giorniCoperti());
    }

    @Test
    void unAnnoFuturoONonValutabileNonDaNessunaRiga() {
        List<DocumentiFonte.Documento> docs = List.of(estratto("Conto A", "2025-01-01", "2025-12-31"));
        assertTrue(Principale_CoperturaRapporti.Calcola(2027, docs, g("2026-06-01")).isEmpty());
        assertTrue(Principale_CoperturaRapporti.Calcola(2008, docs, g("2026-06-01")).isEmpty());
        assertNull(Principale_CoperturaRapporti.Atteso(2027, g("2026-06-01")));
        assertNotNull(Principale_CoperturaRapporti.Atteso(2026, g("2026-06-01")));
    }

    // ------------------------------------------------------------------
    // COSA NON CONTA
    // ------------------------------------------------------------------

    @Test
    void unEstrattoSenzaPeriodoOCoPeriodoAMetaNonCopreNiente() {
        Principale_CoperturaRapporti.Riga solo = unica(2025, g("2026-01-10"), estratto("Conto A", "", ""));
        assertEquals(Principale_CoperturaRapporti.Stato.SENZA_PERIODO, solo.stato());
        assertEquals(1, solo.senzaPeriodo());
        assertEquals(365, solo.giorniScoperti());

        Principale_CoperturaRapporti.Riga mezzo = unica(2025, g("2026-01-10"), estratto("Conto A", "2025-01-01", ""),
                estratto("Conto A", "", "2025-12-31"));
        assertEquals(2, mezzo.senzaPeriodo());
        assertEquals(0, mezzo.giorniCoperti(), "un periodo a metà non copre niente");

        Principale_CoperturaRapporti.Riga invertito = unica(2025, g("2026-01-10"), estratto("Conto A", "2025-12-31", "2025-01-01"));
        assertEquals(1, invertito.senzaPeriodo());
        Principale_CoperturaRapporti.Riga nonData = unica(2025, g("2026-01-10"), estratto("Conto A", "ieri", "oggi"));
        assertEquals(1, nonData.senzaPeriodo());
    }

    @Test
    void conUnEstrattoSenzaPeriodoLeLacuneRestanoMaSiDiceChePotrebberoEssereCoperte() {
        Principale_CoperturaRapporti.Riga r = unica(2025, g("2026-01-10"),
                estratto("Conto A", "2025-01-01", "2025-06-30"), estratto("Conto A", "", ""));
        assertEquals(Principale_CoperturaRapporti.Stato.CON_LACUNE, r.stato());
        assertEquals(1, r.senzaPeriodo());
        assertEquals("2025-07-01 / 2025-12-31", r.testoLacune());
    }

    @Test
    void noteImportazioniEEstrattiSenzaRapportoNonContano() {
        DocumentiFonte.Documento nota = estratto("Conto A", "2025-01-01", "2025-12-31");
        nota.Tipo = DocumentiFonte.TIPO_NOTA;
        DocumentiFonte.Documento importazione = estratto("Conto A", "2025-01-01", "2025-12-31");
        importazione.Tipo = "CSV";
        DocumentiFonte.Documento senzaRapporto = estratto("", "2025-01-01", "2025-12-31");
        DocumentiFonte.Documento soloSpazi = estratto("   ", "2025-01-01", "2025-12-31");
        assertTrue(Principale_CoperturaRapporti.Calcola(2025, List.of(nota, importazione, senzaRapporto, soloSpazi), g("2026-01-10")).isEmpty());
        assertFalse(Principale_CoperturaRapporti.Partecipa(senzaRapporto));
        assertFalse(Principale_CoperturaRapporti.Partecipa(null));
    }

    // ------------------------------------------------------------------
    // RAPPORTI
    // ------------------------------------------------------------------

    @Test
    void dueScrittureDelloStessoRapportoSonoUnRapportoSolo() {
        DocumentiFonte.Documento primo = estratto("Conto A", "2025-01-01", "2025-03-31");
        DocumentiFonte.Documento secondo = estratto("  conto   a ", "2025-04-01", "2025-12-31");
        List<Principale_CoperturaRapporti.Riga> r = Principale_CoperturaRapporti.Calcola(2025, List.of(secondo, primo), g("2026-01-10"));
        assertEquals(1, r.size());
        assertEquals("Conto A", r.get(0).nome(), "il nome è la scrittura del documento più vecchio");
        assertEquals(Principale_CoperturaRapporti.Stato.COPERTO, r.get(0).stato());
        assertEquals(Principale_CoperturaRapporti.Chiave("Conto A"), Principale_CoperturaRapporti.Chiave("CONTO   a"));
    }

    @Test
    void piuRapportiInOrdineAlfabeticoEConEstrattiSeparati() {
        List<Principale_CoperturaRapporti.Riga> r = Principale_CoperturaRapporti.Calcola(2025, List.of(
                estratto("Carta B", "2025-01-01", "2025-12-31"),
                estratto("Conto A", "2025-01-01", "2025-06-30")), g("2026-01-10"));
        assertEquals(List.of("Carta B", "Conto A"), r.stream().map(Principale_CoperturaRapporti.Riga::nome).toList());
        assertEquals(Principale_CoperturaRapporti.Stato.COPERTO, r.get(0).stato());
        assertEquals(Principale_CoperturaRapporti.Stato.CON_LACUNE, r.get(1).stato());
    }

    @Test
    void ilRapportoSiNormalizza() {
        assertEquals("Conto A", DocumentiFonte.NormalizzaRapporto("  Conto \t A\n"));
        assertEquals("", DocumentiFonte.NormalizzaRapporto(null));
        assertEquals("", DocumentiFonte.NormalizzaRapporto("   "));
        assertEquals(DocumentiFonte.RAPPORTO_MAX, DocumentiFonte.NormalizzaRapporto("x".repeat(300)).length());
    }

    @Test
    void gliAnniProposti() {
        List<DocumentiFonte.Documento> docs = List.of(estratto("Conto A", "2023-06-01", "2025-02-15"),
                estratto("", "2019-01-01", "2019-12-31"), estratto("Conto A", "", ""));
        List<Integer> anni = Principale_CoperturaRapporti.Anni(docs, g("2026-06-01"), List.of(2021, 2030, 1999));
        assertEquals(List.of(2026, 2025, 2024, 2023, 2021), anni,
                "l'anno in corso, quelli toccati da un estratto con rapporto e quelli in più, mai un anno futuro o troppo vecchio");
    }

    // ------------------------------------------------------------------
    // REGISTRO
    // ------------------------------------------------------------------

    @Test
    void ilRapportoSiScriveESiLegge() throws Exception {
        DocumentiFonte.Registrazione r = DocumentiFonte.RegistraGiustificativo(file("e1.pdf", "uno"), "Estratto 2024",
                "2024-01-01", "2024-12-31", "  Conto   Banca X ");
        assertTrue(r.Id > 0);
        DocumentiFonte.Documento d = DocumentiFonte.Leggi(r.Id);
        assertEquals("Conto Banca X", d.Rapporto);
        assertEquals("2024-01-01", d.PeriodoDal);
        assertEquals("Estratto 2024", d.Descrizione);
        assertEquals("Conto Banca X", DocumentiFonte.Elenco().stream().filter(x -> x.Id == r.Id).findFirst().orElseThrow().Rapporto);
    }

    @Test
    void ricaricareLoStessoFileSenzaRapportoNonLoPerde() throws Exception {
        DocumentiFonte.Registrazione r = DocumentiFonte.RegistraGiustificativo(file("e2.pdf", "due"), "Estratto", "2024-01-01", "2024-12-31", "Conto A");
        DocumentiFonte.Registrazione ancora = DocumentiFonte.RegistraGiustificativo(file("e2.pdf", "due"), "", "", "", "");
        assertEquals(r.Id, ancora.Id);
        assertFalse(ancora.Nuovo);
        DocumentiFonte.Documento d = DocumentiFonte.Leggi(r.Id);
        assertEquals("Conto A", d.Rapporto, "un rapporto vuoto non cancella quello che c'è");
        assertEquals("2024-12-31", d.PeriodoAl);
        //Con la quattro argomenti di prima nulla cambia
        DocumentiFonte.Registrazione vecchia = DocumentiFonte.RegistraGiustificativo(file("e2.pdf", "due"), "", "", "");
        assertEquals(r.Id, vecchia.Id);
        assertEquals("Conto A", DocumentiFonte.Leggi(r.Id).Rapporto);
    }

    @Test
    void laModificaDellUtenteScriveEsattamenteQuelloCheRiceve() throws Exception {
        DocumentiFonte.Registrazione r = DocumentiFonte.RegistraGiustificativo(file("e3.pdf", "tre"), "Estratto", "2024-01-01", "2024-12-31", "Conto A");
        //La modifica a quattro argomenti non tocca il rapporto
        assertTrue(DocumentiFonte.ModificaDatiGiustificativo(r.Id, "Nuovo nome", "2024-02-01", "2024-11-30"));
        DocumentiFonte.Documento d = DocumentiFonte.Leggi(r.Id);
        assertEquals("Conto A", d.Rapporto);
        assertEquals("Nuovo nome", d.Descrizione);
        //Quella a cinque argomenti lo cambia, anche a vuoto
        assertTrue(DocumentiFonte.ModificaDatiGiustificativo(r.Id, "Nuovo nome", "2024-02-01", "2024-11-30", " Conto B "));
        assertEquals("Conto B", DocumentiFonte.Leggi(r.Id).Rapporto);
        assertTrue(DocumentiFonte.ModificaDatiGiustificativo(r.Id, "Nuovo nome", "2024-02-01", "2024-11-30", ""));
        assertEquals("", DocumentiFonte.Leggi(r.Id).Rapporto);
        //Il solo rapporto lascia in pace il resto
        assertTrue(DocumentiFonte.ImpostaRapporto(r.Id, "Conto C"));
        d = DocumentiFonte.Leggi(r.Id);
        assertEquals("Conto C", d.Rapporto);
        assertEquals("2024-02-01", d.PeriodoDal);
        assertEquals("Nuovo nome", d.Descrizione);
        assertFalse(DocumentiFonte.ImpostaRapporto(99999, "x"));
    }

    @Test
    void daiDocumentiDelRegistroAlleLacune() throws Exception {
        DocumentiFonte.RegistraGiustificativo(file("a1.pdf", "a1"), "Primo semestre", "2025-01-01", "2025-06-30", "Conto A");
        DocumentiFonte.RegistraGiustificativo(file("a2.pdf", "a2"), "Secondo semestre", "2025-07-01", "2025-11-30", "conto a");
        DocumentiFonte.RegistraGiustificativo(file("b1.pdf", "b1"), "Senza rapporto", "2025-01-01", "2025-12-31", "");
        DocumentiFonte.RegistraNota("Una nota qualsiasi");
        List<Principale_CoperturaRapporti.Riga> r = Principale_CoperturaRapporti.Calcola(2025, DocumentiFonte.Elenco(), g("2026-01-10"));
        assertEquals(1, r.size());
        assertEquals("2025-12-01 / 2025-12-31", r.get(0).testoLacune());
        assertEquals(31, r.get(0).giorniScoperti());
        Map<String, String> rapporti = Principale_CoperturaRapporti.Rapporti(DocumentiFonte.Elenco());
        assertEquals(List.of("Conto A"), new ArrayList<>(rapporti.values()));
        assertEquals(3, Principale_CoperturaRapporti.Estratti(DocumentiFonte.Elenco()).size(),
                "gli estratti da assegnare sono tutti i giustificativi, anche quelli senza rapporto, mai le note");
    }

    @Test
    void ilTestoDelleNoteNonConsigliaNienteENonUsaIlPuntoEVirgola() {
        String note = GUI_CoperturaRapporti.TestoNote();
        assertFalse(note.contains(";"));
        assertTrue(note.contains("non una verifica del patrimonio"));
    }
}
