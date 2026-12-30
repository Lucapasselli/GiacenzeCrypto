package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.*;

import com.giacenzecrypto.giacenze_crypto.Principale_NormativaVista.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Gli atti, la ricerca, il confronto e le citazioni della pagina Normative, sull'archivio {@code Normativa/} del progetto: sono documenti pubblici, in git. Si legge e basta. */
class Principale_NormativaVistaTest {

    private static String cartella;
    private static List<Atto> atti;

    @BeforeAll
    static void legge() {
        cartella = VarStatiche.getCartellaComune();
        VarStatiche.setWorkingDirectory(Path.of("").toAbsolutePath() + "/");
        atti = Principale_NormativaVista.Atti(Principale_Normativa.LeggiCatalogo());
    }

    @AfterAll
    static void rimette() {
        VarStatiche.setWorkingDirectory(cartella);
    }

    private static Atto atto(String nome) {
        return atti.stream().filter(a -> a.nome().equals(nome)).findFirst().orElseThrow(() -> new AssertionError(nome + " non c'è fra " + atti.stream().map(Atto::nome).toList()));
    }

    private static Testo testo(Atto a, String versione, boolean parte) {
        return a.testi().stream().filter(t -> t.versione().equals(versione) && t.soloParte() == parte).findFirst().orElseThrow();
    }

    /** Dal file, senza database: di un estratto e di un XML non serve la cache. */
    private static List<Pezzo> pezzi(Testo t) throws Exception {
        Path f = Path.of("Normativa", t.d().percorso());
        return Principale_Normativa.Leggi(t.d().percorso(), Files.readAllBytes(f), f.toFile());
    }

    // ------------------------------------------------------------------------------------------------ atti

    @Test
    void ogniFileStaInUnAttoSolo() {
        List<DocumentoNormativa> catalogo = Principale_Normativa.LeggiCatalogo();
        List<String> file = atti.stream().flatMap(a -> a.testi().stream()).map(t -> t.d().percorso()).toList();
        assertEquals(catalogo.size(), file.size());
        assertEquals(catalogo.stream().map(DocumentoNormativa::percorso).collect(java.util.stream.Collectors.toSet()), new HashSet<>(file));
        assertTrue(atti.size() < catalogo.size() / 2, atti.size() + " atti da " + catalogo.size() + " file");
        Set<String> nomi = new HashSet<>();
        for (Atto a : atti) {
            assertTrue(nomi.add(a.nome()), "due atti si chiamano " + a.nome());
            assertFalse(a.nome().isBlank() || a.tema().isBlank() || a.quando().isBlank() || a.citazione().isBlank(), a.toString());
            assertFalse(a.tema().contains("attivita'") || a.tema().startsWith("art"), a.tema());
            assertFalse(a.testi().stream().map(t -> t.versione() + t.soloParte()).distinct().count() < a.testi().size(), a.nome() + " ha due versioni con lo stesso nome");
        }
    }

    @Test
    void inOrdineDiDataConLeIstruzioniNelLoroAnno() {
        for (int i = 1; i < atti.size(); i++) assertTrue(atti.get(i - 1).Anno() >= atti.get(i).Anno(), atti.get(i - 1).nome() + " " + atti.get(i).nome());
        assertEquals(2026, atto("730 2026").Anno());
        assertEquals("2026", atto("730 2026").quando());
    }

    @Test
    void ilTuirELeSueVersioni() {
        Atto a = atto("TUIR");
        assertEquals("Testo unico delle imposte sui redditi, D.P.R. 917/1986", a.tema());
        assertEquals("22/12/1986", a.quando());
        assertEquals("D.P.R. 22 dicembre 1986, n. 917", a.citazione());
        //si apre la sola parte sulle cripto-attività di oggi, si cerca nel testo intero
        assertTrue(a.Primo().soloParte() && a.Primo().attuale(), a.Primo().toString());
        assertEquals(1, a.Cercabili().size());
        assertTrue(a.Cercabili().get(0).attuale() && !a.Cercabili().get(0).soloParte());
        assertEquals(List.of("Al 01/01/2026", "Al 01/01/2025", "Al 31/12/2024", "Al 01/03/2023", "Al 01/01/2023", "Al 31/12/2022"), a.Prima(a.Primo()).stream().map(Testo::versione).toList());
        assertEquals("prima della legge di bilancio 2025", testo(a, "Al 31/12/2024", true).nota());
        assertEquals(3, a.testi().stream().filter(Testo::nelTempo).count());
    }

    @Test
    void quandoUnaLeggeNonSiApplicaAdessoLoDice() {
        assertEquals("Si applica dal 01/01/2027", atto("D.Lgs. 117/2026").stato());
        Atto a = atto("D.Lgs. 241/1997");
        assertEquals("Abrogato", a.stato());
        assertEquals("Il Capo III è stato abrogato dal D.Lgs. 24 marzo 2025, n. 33.", Principale_NormativaVista.DaSapere(a, a.Primo(), false).get(0)[1]);
        assertEquals("", atto("TUIR").stato());
    }

    @Test
    void glAltriNomi() {
        assertEquals("Legge di bilancio 2023", atto("L. 197/2022").tema());
        assertEquals("Trattamento fiscale delle cripto-attività. Articolo 1, commi da 126 a 147, della legge 29 dicembre 2022, n. 197 (legge di bilancio 2023)", atto("Circolare 30/E").tema());
        assertEquals("Risposta a interpello n. 135 del 14 maggio 2025", atto("Interpello 135").citazione());
        assertEquals(List.of("Fascicolo 1", "Fascicolo 2", "Fascicolo 3"), atto("Redditi Persone fisiche 2026").testi().stream().map(Testo::versione).toList());
        assertEquals(Set.of("Allegato 1", "Allegato 2", "Testo"), atto("Provvedimento 07/08/2023").testi().stream().map(Testo::versione).collect(java.util.stream.Collectors.toSet()));
        assertEquals(Famiglia.EUROPA, atto("Regolamento UE 2023/1114").famiglia());
    }

    @Test
    void ogniArgomentoHaIsuoiAtti() {
        for (Argomento g : Argomento.values()) assertTrue(atti.stream().anyMatch(g::Passa), g.nome);
        assertTrue(Argomento.BOLLO.Passa(atto("D.P.R. 642/1972")));
        assertTrue(Argomento.VERSAMENTI.Passa(atto("D.Lgs. 33/2025")), "nel catalogo non ha argomenti");
        //il quadro W del 730 c'è dal 2024, il T dal 2025
        assertFalse(Argomento.RW.Passa(atto("730 2023")));
        assertTrue(Argomento.RW.Passa(atto("730 2024")));
        assertFalse(Argomento.PLUSVALENZE.Passa(atto("730 2024")));
        assertTrue(Argomento.PLUSVALENZE.Passa(atto("730 2025")));
    }

    // ------------------------------------------------------------------------------------------------ pezzi

    @Test
    void gliArticoliDiUnEstratto() throws Exception {
        List<Pezzo> p = pezzi(atto("TUIR").Primo());
        assertEquals(List.of("9", "67", "68", "110"), p.stream().map(Pezzo::articolo).toList());
        assertEquals("Art. 67 - Redditi diversi", p.get(1).nome());
        assertTrue(p.get(1).paragrafi().stream().anyMatch(s -> s.startsWith("c-sexies) le plusvalenze e gli altri proventi")), p.get(1).Testo());
        assertFalse(p.get(1).Testo().contains("**"));
    }

    /** L'articolo 1 di una legge di bilancio ha novecento commi: intero, il foglio non si aprirebbe. */
    @Test
    void unArticoloLunghissimoSiDivideInGruppiDiCommi() throws Exception {
        List<Pezzo> p = pezzi(testo(atto("L. 197/2022"), "Testo attuale", false)).stream().filter(x -> x.articolo().equals("1")).toList();
        assertTrue(p.size() > 10, p.size() + "");
        assertTrue(p.stream().allMatch(x -> x.nome().matches("Art\\. 1, commi da \\d+(-[a-z]+)* a \\d+(-[a-z]+)*")), p.stream().map(Pezzo::nome).toList().toString());
        assertTrue(p.stream().allMatch(x -> x.Testo().length() < 100_000));
        assertEquals(1, p.stream().filter(x -> x.paragrafi().stream().anyMatch(s -> s.startsWith("126. Al testo unico delle imposte sui redditi"))).count());
    }

    /** Un testo unico è l'allegato di un decreto, e Normattiva dà ogni articolo in un paragrafo solo. */
    @Test
    void gliArticoliDiUnTestoUnico() throws Exception {
        List<Pezzo> p = pezzi(testo(atto("D.Lgs. 117/2026"), "Testo attuale", false));
        Pezzo a = p.stream().filter(x -> x.nome().equals("Art. 76 - Redditi diversi")).findFirst().orElseThrow();
        assertEquals("allegato 76", a.articolo(), "il decreto ha un suo articolo 1");
        assertTrue(a.paragrafi().stream().anyMatch(s -> s.startsWith("i) le plusvalenze e gli altri proventi realizzati mediante rimborso")), a.Testo());
        assertTrue(p.stream().map(Pezzo::nome).toList().contains("Art. 377 - Decorrenza"), p.stream().map(Pezzo::nome).toList().toString());
        assertTrue(p.stream().filter(x -> x.articolo().startsWith("allegato ")).count() > 370);
    }

    @Test
    void lAllegatoNonStaNellUltimoArticolo() {
        List<Pezzo> p = Principale_NormativaVista.DaHtml("<div class=\"intestazione-atto\"><p>LEGGE</p></div><div class=\"articolo\"><h3 class=\"titolo-articolo\">Art. 1. (Prova)</h3><div class=\"comma\">"
                + "<span class=\"numero-comma\">1.</span><p>Il primo &amp; solo.</p></div></div><p>Data a Roma</p>");
        assertEquals(List.of("Inizio", "Art. 1 - Prova", "Chiusura"), p.stream().map(Pezzo::nome).toList());
        assertEquals("1. Il primo & solo.", p.get(1).Testo());
    }

    @Test
    void leRigheDiUnPdfDiventanoParagrafi() {
        Pezzo p = Principale_NormativaVista.Pagina(9, "9\nNel caso di più cessioni di cripto-\nattività il contribuente compila un rigo per ogni ces-\nsione, come dice l’ articolo 67 (cfr.\nla circolare).\nn nella colonna 1 il totale.\n");
        assertEquals("Pagina 9", p.nome());
        assertEquals(List.of("Nel caso di più cessioni di cripto-attività il contribuente compila un rigo per ogni cessione, come dice l’articolo 67 (cfr. la circolare).", "• nella colonna 1 il totale."), p.paragrafi());
    }

    @Test
    void daEPerLaCache() throws Exception {
        List<Pezzo> p = pezzi(atto("TUIR").Primo());
        assertEquals(p, Principale_NormativaVista.DaCache(Principale_NormativaVista.PerCache(p)));
        assertEquals(List.of(), Principale_NormativaVista.DaCache(""));
    }

    // ------------------------------------------------------------------------------------------------ ricerca

    /** Normattiva scrive «attivita'», i PDF l'apostrofo tipografico e un a capo in mezzo: sono la stessa parola (B62). */
    @Test
    void accentiApostrofiEACapoNonContano() {
        Ricerca r = Principale_NormativaVista.Cerca("cripto-attività");
        for (String s : List.of("le cripto-attivita' e", "le cripto-attività e", "le Cripto‑attivita\u0300 e", "le CRIPTO-ATTIVITÀ e")) assertEquals(1, Principale_NormativaVista.Passaggi(s, r).size(), s);
        assertEquals(r.termini(), Principale_NormativaVista.Cerca("cripto-attivita'").termini());
        assertEquals(1, Principale_NormativaVista.Passaggi("dell’imposta\ndi  bollo", Principale_NormativaVista.Cerca("dell'imposta di bollo")).size());
        //l'apostrofo dell'articolo invece resta
        assertEquals(0, Principale_NormativaVista.Passaggi("nella imposta", Principale_NormativaVista.Cerca("dell'imposta")).size());
        String s = "Sulle «cripto-attivita'» dell’anno";
        int[] p = Principale_NormativaVista.Passaggi(s, r).get(0);
        assertEquals("cripto-attivita", s.substring(p[0], p[1]));
    }

    @Test
    void leCriptoAttivitaSiTrovanoNelleLeggi() throws Exception {
        Ricerca r = Principale_NormativaVista.Cerca("cripto-attività");
        for (String n : List.of("TUIR", "L. 197/2022", "D.L. 167/1990")) {
            int q = 0;
            for (Pezzo p : pezzi(atto(n).Cercabili().get(0))) {
                int u = Principale_NormativaVista.Quanti(Principale_NormativaVista.Piatto(p.Testo()), r);
                assertEquals(u, Principale_NormativaVista.Passaggi(p.Testo(), r).size(), "i passaggi contati sono quelli che si vedono");
                q += u;
            }
            assertTrue(q > 0, n);
        }
    }

    @Test
    void senzaLaFraseSiCercanoLeParole() {
        Ricerca r = Principale_NormativaVista.Cerca("minusvalenze da riportare");
        assertFalse(r.PerParole());
        String t = "Le minusvalenze eccedenti si possono riportare. Le altre minusvalenze no.";
        assertEquals(0, Principale_NormativaVista.Passaggi(t, r).size());
        Ricerca p = r.Parole();
        assertTrue(p.PerParole());
        assertEquals(List.of("minusvalenze", "riportare"), p.termini());
        assertEquals(2, Principale_NormativaVista.Passaggi(t, p).size());
        assertEquals(1, Principale_NormativaVista.Altri(t, p).size());
        assertEquals(0, Principale_NormativaVista.Quanti(Principale_NormativaVista.Piatto("solo minusvalenze"), p), "devono esserci tutte");
        //con una parola sola non c'è altro da provare
        assertFalse(Principale_NormativaVista.Cerca("bollo").Parole().PerParole());
    }

    @Test
    void unAttoSiTrovaDalSuoNome() {
        for (String[] x : new String[][] {{"circolare 30/E", "Circolare 30/E"}, {"circolare 30", "Circolare 30/E"}, {"tuir", "TUIR"}, {"legge di bilancio 2025", "L. 207/2024"}, {"197/2022", "L. 197/2022"},
            {"interpello 135", "Interpello 135"}, {"730 2025", "730 2025"}, {"RW", "D.L. 167/1990"}}) {
            Ricerca r = Principale_NormativaVista.Cerca(x[0]);
            assertTrue(Principale_NormativaVista.PerNome(atto(x[1]), r), x[0]);
            assertTrue(atti.stream().filter(a -> Principale_NormativaVista.PerNome(a, r)).count() <= 2, x[0] + " " + atti.stream().filter(a -> Principale_NormativaVista.PerNome(a, r)).map(Atto::nome).toList());
        }
        assertEquals(0, atti.stream().filter(a -> Principale_NormativaVista.PerNome(a, Principale_NormativaVista.Cerca("stablecoin"))).count());
        assertFalse(Principale_NormativaVista.Cerca("RW").NelTesto(), "due lettere si troverebbero dappertutto");
    }

    // ------------------------------------------------------------------------------------------------ com'era e com'è

    /** La soglia dei 2.000 euro tolta dalla legge di bilancio 2025: è il solo punto cambiato dell'articolo 68, e i segni di Normattiva non contano. */
    @Test
    void comEraLArticolo68() throws Exception {
        Atto a = atto("TUIR");
        Confronto c = Principale_NormativaVista.Confronta(pezzi(testo(a, "Al 31/12/2024", true)), pezzi(a.Primo()), "68");
        assertEquals(1, c.cambi().size());
        assertEquals("per un importo superiore a 2.000 euro,", String.join(" ", c.cambi().get(0).Era(5).stream().filter(p -> p.che() < 0).map(Parola::testo).toList()));
        assertTrue(c.cambi().get(0).E(5).stream().allMatch(p -> p.che() == 0));
        assertTrue(c.Riassunto().startsWith("Cambia un punto su "), c.Riassunto());
        List<Parola> v = c.cambi().get(0).Era(5);
        assertEquals("9-bis.", v.get(0).testo());
        assertEquals("[...]", v.get(3).testo());
        assertTrue(v.size() < 25, v.size() + "");
        //anche dal lato dove non c'è niente di segnato si vede il punto
        assertEquals(v.stream().filter(p -> p.che() == 0).toList(), c.cambi().get(0).E(5));
        assertEquals("Non cambia niente", Principale_NormativaVista.Confronta(pezzi(testo(a, "Al 01/01/2026", true)), pezzi(a.Primo()), "68").Riassunto());
    }

    @Test
    void unCommaNuovoEUnoTolto() {
        List<Pezzo> era = List.of(new Pezzo("Art. 1", "1", List.of("1. Uno resta.", "2. Due cambia poco.", "3. Tre sparisce."))),
                e = List.of(new Pezzo("Art. 1", "1", List.of("1. Uno resta.", "2. Due ((cambia tanto)).", "2-bis. Questo è nuovo.", "((3. ABROGATO)) (12)")));
        Confronto c = Principale_NormativaVista.Confronta(era, e, "1");
        assertEquals(3, c.cambi().size());
        assertEquals("[2., Due, cambia, poco.]", c.cambi().get(0).Era(9).stream().map(Parola::testo).toList().toString());
        assertEquals("[2., Due, cambia, tanto.]", c.cambi().get(0).E(9).stream().map(Parola::testo).toList().toString());
        assertEquals("3. ABROGATO", String.join(" ", c.cambi().get(1).E(9).stream().map(Parola::testo).toList()));
        assertTrue(c.cambi().get(2).nuovo() && c.cambi().get(2).Era(9).isEmpty());
        assertTrue(Principale_NormativaVista.Confronta(List.of(), e, "1").manca());
    }

    // ------------------------------------------------------------------------------------------------ dove andare

    @Test
    void iQuadriNelleIstruzioni() throws Exception {
        Map<String, String> m = new LinkedHashMap<>();
        for (Testo t : List.of(atto("Redditi Persone fisiche 2026").testi().get(1), atto("730 2025").testi().get(0))) {
            List<Pezzo> p = pezzi(t);
            for (String q : List.of("RT", "RW", "T", "W")) {
                int[] d = Principale_NormativaVista.Quadro(p, q);
                if (d == null) continue;
                m.put(q, p.get(d[0]).nome());
                assertTrue(p.get(d[0]).Testo().substring(d[1]).matches("(?s)\\d+\\. ?QUADRO " + q + " .*"), p.get(d[0]).Testo().substring(d[1], d[1] + 40));
            }
        }
        assertEquals(Map.of("RT", "Pagina 31", "RW", "Pagina 48", "T", "Pagina 119", "W", "Pagina 110"), m);
    }

    /** La circolare del 1998 è una scansione della Gazzetta: si legge, si cerca e si cita dal testo della banca dati del Ministero, che le sta accanto nello stesso atto. */
    @Test
    void laScansioneConIlSuoTesto() throws Exception {
        Atto a = atto("Circolare 165/E");
        assertEquals("24/06/1998", a.quando());
        assertEquals(List.of("Testo", "Gazzetta Ufficiale"), a.Versioni(false).stream().map(Testo::versione).toList());
        Testo t = a.Primo(), scansione = testo(a, "Gazzetta Ufficiale", false);
        assertEquals(List.of(t), a.Cercabili(), "le parole della filigrana non si cercano");
        assertTrue(!t.d().ufficiale() && scansione.d().ufficiale());
        assertTrue(pezzi(scansione).isEmpty(), "la filigrana non è testo");
        List<Pezzo> p = pezzi(t);
        Pezzo costo = p.stream().filter(x -> x.nome().startsWith("2.3.2 ")).findFirst().orElseThrow(), custodia = p.stream().filter(x -> x.nome().startsWith("3.3.4 ")).findFirst().orElseThrow();
        assertTrue(costo.Testo().contains("le commissioni d'intermediazione") && custodia.Testo().contains("rapporto di custodia ed amministrazione dei titoli"));
        assertEquals("Circolare n. 165/E del 24 giugno 1998, paragrafo 2.3.2", Principale_NormativaVista.Citazione(a, t, costo, 0));
        assertEquals("Il testo viene dalla banca dati del Ministero", Principale_NormativaVista.DaSapere(a, t, false).get(0)[0]);
        Atto r = atto("Interpello 344");
        assertTrue(pezzi(r.Primo()).get(5).Testo().contains("costi inerenti all'operazione"), "la pagina citata nel manuale");
    }

    @Test
    void laCitazione() throws Exception {
        Atto a = atto("TUIR");
        List<Pezzo> p = pezzi(a.Primo());
        int[] d = Principale_NormativaVista.Inizio(a, p);
        assertEquals("D.P.R. 22 dicembre 1986, n. 917, art. 67, comma 1, lettera c-sexies)", Principale_NormativaVista.Citazione(a, a.Primo(), p.get(d[0]), d[1]));
        Testo prima = testo(a, "Al 31/12/2024", true);
        String s = pezzi(prima).get(2).Testo();
        assertEquals("D.P.R. 22 dicembre 1986, n. 917, art. 68, comma 9-bis, testo al 31/12/2024", Principale_NormativaVista.Citazione(a, prima, pezzi(prima).get(2), s.indexOf("9-bis. Le plusvalenze") + 60));
        Atto c = atto("Circolare 30/E");
        assertEquals("Circolare n. 30/E del 27 ottobre 2023, pagina 7", Principale_NormativaVista.Citazione(c, c.Primo(), new Pezzo("Pagina 7", "", List.of("x")), 0));
        Atto i = atto("Redditi Persone fisiche 2026");
        assertEquals("Modello Redditi Persone fisiche 2026, istruzioni per la compilazione, fascicolo 2, pagina 31", Principale_NormativaVista.Citazione(i, i.testi().get(1), new Pezzo("Pagina 31", "", List.of()), 0));
        assertEquals("D.Lgs. 19 giugno 2026, n. 117, art. 76", Principale_NormativaVista.Citazione(atto("D.Lgs. 117/2026"), atto("D.Lgs. 117/2026").Primo(), new Pezzo("Art. 76", "allegato 76", List.of("x")), 0));
    }

    // ------------------------------------------------------------------------------------------------ novità

    @Test
    void leNovitaDopoUnAggiornamento() {
        Map<String, String> prima = new LinkedHashMap<>(Principale_NormativaVista.Impronte(atti));
        assertEquals(atti.size(), prima.size());
        assertEquals(prima, Principale_NormativaVista.LeggiViste(Principale_NormativaVista.Viste(prima)));
        assertTrue(Principale_NormativaVista.Novita(prima, prima).isEmpty());
        assertTrue(Principale_NormativaVista.Novita(Map.of(), prima).isEmpty(), "la prima volta sarebbero tutti nuovi");
        Map<String, String> vecchie = new LinkedHashMap<>(prima);
        vecchie.remove(atto("D.Lgs. 148/2026").chiave());
        vecchie.put(atto("TUIR").chiave(), "altra");
        Map<String, Novita> n = Principale_NormativaVista.Novita(vecchie, prima);
        assertEquals(Map.of(atto("D.Lgs. 148/2026").chiave(), Novita.NUOVO, atto("TUIR").chiave(), Novita.CAMBIATO), n);
        assertEquals("un atto nuovo, uno cambiato", Principale_NormativaVista.Quante(n.values()));
        assertEquals("3 atti nuovi", Principale_NormativaVista.Quante(List.of(Novita.NUOVO, Novita.NUOVO, Novita.NUOVO)));
        assertEquals("un atto cambiato", Principale_NormativaVista.Quante(List.of(Novita.CAMBIATO)));
        assertEquals("2 atti cambiati", Principale_NormativaVista.Quante(List.of(Novita.CAMBIATO, Novita.CAMBIATO)));
    }
}
