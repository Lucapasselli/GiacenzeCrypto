package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Il report in HTML (18/12/2026), con dati inventati. Difendono:
 * <ul>
 *   <li><b>la pagina è sicura</b>: il nome di un token come {@code </script><img onerror=...>} non può chiudere un tag né eseguire
 *       niente, né nei dati né nel testo; il file non fa nessuna richiesta di rete;</li>
 *   <li>i dati arrivano allo script senza perdite (il JSON si rilegge uguale) e le tabelle piccole si leggono anche senza script;</li>
 *   <li>ogni sezione dice quello che ha ricevuto, con i valori fatti a mano;</li>
 *   <li>nome, codice fiscale e profilo non entrano mai nel file;</li>
 *   <li>una sezione che non riesce non impedisce il report;</li>
 *   <li>il report si archivia insieme agli altri file senza cambiare l'impronta della dichiarazione.</li>
 * </ul>
 */
class Principale_ReportHtmlTest {

    /** Un token con un nome fatto per rompere la pagina. */
    private static final String VELENO = "</script><img src=x onerror=alert(1)> &\"'";

    @TempDir
    File radice;

    @BeforeEach
    void preparaRadice() {
        Dichiarazioni.RadiceDiProva = radice;
    }

    @AfterEach
    void ripristinaRadice() {
        Dichiarazioni.RadiceDiProva = null;
    }

    private static Principale_ReportHtml.Report reportConVeleno() {
        Principale_ReportHtml.Report r = new Principale_ReportHtml.Report();
        r.titolo = "Report " + VELENO;
        r.intestazione.add(new String[]{"Voce " + VELENO, "Valore " + VELENO});
        Principale_ReportHtml.Sezione s = new Principale_ReportHtml.Sezione("sez", "Sezione " + VELENO);
        s.testo("Testo " + VELENO).coppia("Chiave " + VELENO, "Valore " + VELENO);
        Principale_ReportHtml.Tabella t = new Principale_ReportHtml.Tabella("tab", "Tabella " + VELENO);
        t.colonna(Principale_ReportHtml.Colonna.Filtro("Token " + VELENO)).colonna(Principale_ReportHtml.Colonna.Somma("Importo"));
        t.note.add("Nota " + VELENO);
        t.colonneDettaglio.add("Lotto " + VELENO);
        t.rigaConDettaglio(new String[]{VELENO, "1.234,56"}, List.<String[]>of(new String[]{VELENO}));
        t.riga("Altro", "-10,00");
        s.tabella(t);
        r.sezioni.add(s);
        return r;
    }

    private static String datiJson(String html) {
        Matcher m = Pattern.compile("<script type=\"application/json\" id=\"dati\">(.*?)</script>", Pattern.DOTALL).matcher(html);
        assertTrue(m.find(), "manca il blocco dei dati");
        return m.group(1);
    }

    // ------------------------------------------------------------------------------------------ sicurezza

    @Test
    void ilNomeDiUnTokenNonPuoChiudereUnTagNeEseguireNiente() {
        String html = Principale_ReportHtml.Genera(reportConVeleno());
        //Due soli script: i dati e il codice della pagina. Un terzo vorrebbe dire che il testo ne ha aperto uno
        assertEquals(2, count(html, "</script>"), "i tag script devono essere solo due");
        assertEquals(2, count(html, "<script"), "i tag script devono essere solo due");
        assertFalse(html.contains("<img"), "il testo del token non deve diventare un elemento");
        assertFalse(html.contains("onerror=alert(1)>"), "il testo non deve restare grezzo");
        String json = datiJson(html);
        assertFalse(json.contains("<"), "nei dati nessun < grezzo");
        assertFalse(json.contains(">"), "nei dati nessun > grezzo");
        assertFalse(json.contains("&"), "nei dati nessun & grezzo");
        assertFalse(json.contains(" "), "nei dati nessun separatore di riga Unicode grezzo");
    }

    @Test
    void ilTestoNelCodiceHtmlEScrittoComeEntita() {
        String html = Principale_ReportHtml.Genera(reportConVeleno());
        assertTrue(html.contains("&lt;/script&gt;&lt;img src=x onerror=alert(1)&gt;"), "il testo del titolo deve essere in entità");
        assertTrue(html.contains("&quot;") && html.contains("&#39;"), "virgolette e apice devono essere in entità");
    }

    @Test
    void ilFileNonFaRichiesteDiReteEHaUnaPoliticaCheLeVieta() {
        String html = Principale_ReportHtml.Genera(reportConVeleno());
        for (String vietato : List.of("http://", "https://", "fetch(", "XMLHttpRequest", "WebSocket", "sendBeacon", "import(", "eval(",
                "new Function", "innerHTML", "outerHTML", "document.write", "<link ", "<iframe", "<form ", "src=\"")) {
            assertFalse(html.contains(vietato), "il report non deve contenere: " + vietato);
        }
        assertTrue(html.contains("Content-Security-Policy"));
        assertTrue(html.contains("default-src 'none'"));
        assertFalse(html.contains("connect-src"), "nessuna eccezione per le connessioni");
    }

    @Test
    void ilJsonSiRilegigeUgualeAnchePerTestiMalevoli() {
        String json = datiJson(Principale_ReportHtml.Genera(reportConVeleno()));
        JSONArray a = new JSONArray(json);
        assertEquals(1, a.length());
        JSONObject t = a.getJSONObject(0);
        assertEquals(VELENO, t.getJSONArray("righe").getJSONArray(0).getString(0));
        assertEquals("1.234,56", t.getJSONArray("righe").getJSONArray(0).getString(1));
        assertEquals(VELENO, t.getJSONObject("dettagli").getJSONArray("0").getJSONArray(0).getString(0));
        assertTrue(t.getJSONArray("colonne").getJSONObject(0).getBoolean("f"));
        assertTrue(t.getJSONArray("colonne").getJSONObject(1).getBoolean("s"));
    }

    // ------------------------------------------------------------------------------------------ lettura senza script

    @Test
    void leTabellePiccoleHannoLaCopiaPerChiNonHaGliScriptEQuelleGrandiLoDicono() {
        Principale_ReportHtml.Report r = new Principale_ReportHtml.Report();
        r.titolo = "T";
        Principale_ReportHtml.Sezione s = new Principale_ReportHtml.Sezione("s", "S");
        Principale_ReportHtml.Tabella piccola = new Principale_ReportHtml.Tabella("p", "Piccola");
        piccola.colonna(Principale_ReportHtml.Colonna.Testo("A")).riga("uno").riga("due");
        Principale_ReportHtml.Tabella grande = new Principale_ReportHtml.Tabella("g", "Grande");
        grande.colonna(Principale_ReportHtml.Colonna.Testo("A"));
        for (int i = 0; i < Principale_ReportHtml.RIGHE_SENZA_SCRIPT + 1; i++) {
            grande.riga("r" + i);
        }
        s.tabella(piccola).tabella(grande);
        r.sezioni.add(s);
        String html = Principale_ReportHtml.Genera(r);
        assertTrue(html.contains("<noscript><div class=\"scorri\"><table><thead><tr><th>A</th></tr></thead><tbody><tr><td>uno</td></tr><tr><td>due</td></tr>"));
        assertTrue(html.contains("<noscript><p class=\"avviso\">Questa tabella ha " + (Principale_ReportHtml.RIGHE_SENZA_SCRIPT + 1)
                + " righe e si legge solo con gli script attivi."));
        assertFalse(html.contains("<td>r3</td>"), "la tabella grande non ha la copia statica");
    }

    @Test
    void laPaginaHaLoStileELoScriptEIlNavigatore() {
        String html = Principale_ReportHtml.Genera(reportConVeleno());
        assertTrue(html.contains("name=\"viewport\""));
        assertTrue(html.contains("prefers-color-scheme:dark"));
        assertTrue(html.contains("@media print"));
        assertTrue(html.contains("<nav aria-label=\"Sezioni\"><a href=\"#sez\">"));
        assertTrue(html.contains("textContent"), "lo script scrive i dati con textContent");
    }

    /** Le date si vedono in formato italiano ovunque: intestazione, testi, copia senza script, dati dello script e dettaglio. */
    @Test
    void leDateSiVedonoInFormatoItalianoELoScriptLeOrdinaComeDate() {
        Principale_ReportHtml.Report r = new Principale_ReportHtml.Report();
        r.titolo = "T";
        r.intestazione.add(new String[]{"Dichiarazione archiviata il", "2025-06-30 10:20:30"});
        Principale_ReportHtml.Sezione s = new Principale_ReportHtml.Sezione("s", "S");
        s.testo("Dal 2024-01-02 in poi").coppia("Stato", "Definitiva dal 2025-07-01");
        Principale_ReportHtml.Tabella t = new Principale_ReportHtml.Tabella("t", "Tab");
        t.colonna(Principale_ReportHtml.Colonna.Testo("Giorno")).colonna(Principale_ReportHtml.Colonna.Testo("ID"));
        t.colonneDettaglio.add("Lotto del");
        t.note.add("Nota del 2024-05-06");
        t.rigaConDettaglio(new String[]{"2024-03-04 10:00", "20240304100000_X"}, List.<String[]>of(new String[]{"2023-12-31"}));
        s.tabella(t);
        r.sezioni.add(s);
        String html = Principale_ReportHtml.Genera(r);
        assertFalse(Pattern.compile("20\\d\\d-\\d\\d-\\d\\d").matcher(html.substring(0, html.indexOf("\"use strict\""))).find(), "nessuna data nel vecchio formato");
        for (String atteso : List.of("<dd>30/06/2025 10:20:30</dd>", "Dal 02/01/2024 in poi", "Definitiva dal 01/07/2025", "Nota del 06/05/2024",
                "<td>04/03/2024 10:00</td><td>20240304100000_X</td>")) {
            assertTrue(html.contains(atteso), atteso);
        }
        JSONObject dati = new JSONArray(datiJson(html)).getJSONObject(0);
        assertEquals("04/03/2024 10:00", dati.getJSONArray("righe").getJSONArray(0).getString(0));
        assertEquals("31/12/2023", dati.getJSONObject("dettagli").getJSONArray("0").getJSONArray(0).getString(0));
        assertTrue(html.contains("x=chiave(x);y=chiave(y)"), "l'ordinamento legge la data dall'anno, non dal giorno");
    }

    // ------------------------------------------------------------------------------------------ sezioni

    private static String cella(Principale_ReportHtml.Tabella t, int riga, int colonna) {
        return t.righe.get(riga)[colonna];
    }

    @Test
    void laQuadraturaMostraLeCessioniEIlorLotti() {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = "A1";
        v[1] = "2025-03-10 10:00";
        v[3] = "Exchange A";
        v[5] = "SCAMBIO CRYPTO";
        v[8] = "BTC";
        v[9] = "Crypto";
        v[10] = "-2";
        v[11] = "EUR";
        v[12] = "FIAT";
        v[15] = "100";
        v[16] = "50";
        v[19] = "50";
        v[33] = "S";
        ArrayDeque<String[]> lotti = new ArrayDeque<>(List.<String[]>of(new String[]{"BTC", "1", "30", "L1"}, new String[]{"BTC", "1", "20", "L2"}));
        Principale_QuadraturaCessioni.Esito e = Principale_QuadraturaCessioni.Calcola(List.<String[]>of(v), id -> lotti);
        Principale_ReportHtml.Sezione s = Principale_ReportHtml_Dati.SezioneQuadratura(2025, e);
        assertEquals(1, s.tabelle.size());
        Principale_ReportHtml.Tabella t = s.tabelle.get(0);
        assertEquals("BTC", cella(t, 0, 3));
        assertEquals("2", cella(t, 0, 4));
        assertEquals("2", cella(t, 0, 5));
        assertEquals("100,00", cella(t, 0, 7));
        assertEquals("50,00", cella(t, 0, 8));
        assertEquals("50,00", cella(t, 0, 9));
        assertEquals("Quadra", cella(t, 0, 11));
        assertEquals(2, t.dettagli.get(0).size(), "i due lotti sono il dettaglio della cessione");
        assertEquals("L2", t.dettagli.get(0).get(1)[3]);
        assertEquals("20,00", t.dettagli.get(0).get(1)[2]);
        assertTrue(s.testi.get(0).startsWith("Cessioni controllate: 1. Quadrano: 1."), s.testi.get(0));
    }

    @Test
    void senzaCessioniLaQuadraturaLoDice() {
        Principale_ReportHtml.Sezione s = Principale_ReportHtml_Dati.SezioneQuadratura(2025, new Principale_QuadraturaCessioni.Esito());
        assertTrue(s.tabelle.isEmpty());
        assertEquals("Nel 2025 non ci sono cessioni di cripto-attività da controllare.", s.testi.get(0));
    }

    @Test
    void laCoperturaMostraGiorniELacune() {
        Principale_CoperturaRapporti.Intervallo atteso = new Principale_CoperturaRapporti.Intervallo(LocalDate.of(2024, 1, 1), LocalDate.of(2024, 12, 31));
        Principale_CoperturaRapporti.Intervallo coperto = new Principale_CoperturaRapporti.Intervallo(LocalDate.of(2024, 1, 1), LocalDate.of(2024, 6, 30));
        Principale_CoperturaRapporti.Intervallo lacuna = new Principale_CoperturaRapporti.Intervallo(LocalDate.of(2024, 7, 1), LocalDate.of(2024, 12, 31));
        Principale_CoperturaRapporti.Riga riga = new Principale_CoperturaRapporti.Riga("Conto A", 2024, atteso, 1, 0, List.of(coperto), List.of(lacuna),
                Principale_CoperturaRapporti.Stato.CON_LACUNE);
        Principale_ReportHtml.Sezione s = Principale_ReportHtml_Dati.SezioneCopertura(2024, List.of(riga));
        Principale_ReportHtml.Tabella t = s.tabelle.get(0);
        assertEquals("Conto A", cella(t, 0, 0));
        assertEquals("01/01/2024 - 31/12/2024", cella(t, 0, 1));
        assertEquals("366", cella(t, 0, 2));
        assertEquals("182", cella(t, 0, 3));
        assertEquals("184", cella(t, 0, 4));
        assertEquals("Con lacune", cella(t, 0, 7));
        assertEquals("01/07/2024 - 31/12/2024", cella(t, 0, 8));
        assertTrue(Principale_ReportHtml_Dati.SezioneCopertura(2024, List.of()).tabelle.isEmpty());
    }

    @Test
    void iGiustificativiSommanoSoloLAnnoDelReport() {
        Principale_Giustificativi.Riga a = new Principale_Giustificativi.Riga(new String[0], "ID1", "2025-02-01", "Banca", "Acquisto",
                new BigDecimal("1000.50"), List.of(), List.of(), Principale_Giustificativi.Stato.NON_COPERTO);
        Principale_Giustificativi.Riga b = new Principale_Giustificativi.Riga(new String[0], "ID2", "2024-02-01", "Banca", "Acquisto",
                new BigDecimal("999"), List.of(), List.of(), Principale_Giustificativi.Stato.NON_COPERTO);
        Principale_ReportHtml.Sezione s = Principale_ReportHtml_Dati.SezioneGiustificativi(2025, List.of(a, b));
        Principale_ReportHtml.Tabella t = s.tabelle.get(0);
        assertEquals(1, t.righe.size());
        assertEquals("1.000,50", cella(t, 0, 3));
        assertEquals("Non coperto", cella(t, 0, 4));
        assertTrue(s.coppie.stream().anyMatch(c -> c[0].equals("Non coperti") && c[1].equals("1 per 1.000,50 euro")), Arrays.deepToString(s.coppie.toArray()));
        assertEquals("Nel 2026 non ci sono acquisti da giustificare.", Principale_ReportHtml_Dati.SezioneGiustificativi(2026, List.of(a, b)).testi.get(0));
    }

    @Test
    void iVersamentiMostranoDovutoVersatoEResiduo() {
        //RW8 col. 1 = 100: saldo del bollo da versare
        Principale_Versamenti.Dati dati = new Principale_Versamenti.Dati(2025, new BigDecimal("100"), null, null, "questa dichiarazione", "non archiviata");
        Principale_Versamenti.Versamento fatto = new Principale_Versamenti.Versamento(1, "1727", 2025, LocalDate.of(2026, 6, 20), new BigDecimal("40"), "prima rata", 0);
        Principale_ReportHtml.Sezione s = Principale_ReportHtml_Dati.SezioneVersamenti(2025, dati, List.of(fatto), LocalDate.of(2026, 6, 25));
        Principale_ReportHtml.Tabella t = s.tabelle.get(0);
        assertTrue(t.righe.stream().anyMatch(r -> r[1].equals("1727")), "il saldo del bollo deve esserci");
        assertEquals(2, s.tabelle.size());
        Principale_ReportHtml.Tabella pagati = s.tabelle.get(1);
        assertEquals("40,00", cella(pagati, 0, 3));
        assertEquals("20/06/2026", cella(pagati, 0, 2));
        assertTrue(s.coppie.stream().anyMatch(c -> c[0].equals("Imposta sostitutiva (RT90)") && c[1].equals("non scritta")));
        assertTrue(s.coppie.stream().anyMatch(c -> c[0].startsWith("Bollo") && c[1].equals("100,00 euro")));
    }

    @Test
    void iDatiDellaDichiarazioneTengonoLRt74ScrittoDallUtente() {
        //RT74 = 842 scritto dall'utente, RW8 col. 2 = 10 e col. 3 = 5: la dichiarazione che si archivia cambia solo il suo totale
        Principale_Versamenti.Dati base = new Principale_Versamenti.Dati(2025, new BigDecimal("50"), null, new BigDecimal("300"),
                "W/RW archiviato", "T/RT archiviato", new BigDecimal("10"), new BigDecimal("5")).ConRt74(new BigDecimal("842"));
        Dichiarazioni.Dichiarazione rw = new Dichiarazioni.Dichiarazione();
        rw.Fam = Dichiarazioni.Famiglia.RW;
        rw.Anno = "2025";
        rw.Totali.put(Principale_Dichiarazioni.TOT_RW_IC, "100");
        Principale_Versamenti.Dati daRw = Principale_ReportHtml_Dati.DatiDellaDichiarazione(base, rw);
        assertEquals(0, new BigDecimal("100").compareTo(daRw.rw8Colonna1()), String.valueOf(daRw.rw8Colonna1()));
        assertEquals(0, new BigDecimal("842").compareTo(daRw.rt74()), "l'RT74 non deve perdersi archiviando il W/RW");
        assertEquals(0, new BigDecimal("10").compareTo(daRw.rw8Colonna2()));
        assertEquals(0, new BigDecimal("5").compareTo(daRw.rw8Colonna3()));
        Dichiarazioni.Dichiarazione rt = new Dichiarazioni.Dichiarazione();
        rt.Fam = Dichiarazioni.Famiglia.RT;
        rt.Anno = "2025";
        rt.Totali.put(Principale_Dichiarazioni.TOT_RT_PLUS, "400");
        Principale_Versamenti.Dati daRt = Principale_ReportHtml_Dati.DatiDellaDichiarazione(base, rt);
        assertEquals(0, new BigDecimal("400").compareTo(daRt.plusvalenzaRT()), String.valueOf(daRt.plusvalenzaRT()));
        assertEquals(0, new BigDecimal("842").compareTo(daRt.rt74()), "l'RT74 non deve perdersi archiviando il T/RT");
        assertEquals(0, new BigDecimal("50").compareTo(daRt.rw8Colonna1()));
    }

    @Test
    void leAliquoteMostranoLeSommeELeSommeDelleRighe() {
        Principale.Mappa_EMoney.clear();
        Principale.Mappa_EMoney_CaseSensitive.clear();
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = "20250310100000_TEST_001_001_SC";
        v[1] = "2025-03-10 10:00";
        v[3] = "Exchange A";
        v[5] = "SCAMBIO CRYPTO";
        v[8] = "BTC";
        v[9] = "Crypto";
        v[10] = "-1";
        v[11] = "EUR";
        v[12] = "FIAT";
        v[13] = "100";
        v[15] = "100";
        v[16] = "60";
        v[19] = "40";
        v[33] = "S";
        Dichiarazioni.Dichiarazione d = new Dichiarazioni.Dichiarazione();
        d.Fam = Dichiarazioni.Famiglia.RT;
        d.Anno = "2025";
        d.Totali.put(Principale_Dichiarazioni.TOT_RT_PLUS, "40,00");
        Principale_ReportHtml.Sezione s = Principale_ReportHtml_Dati.SezioneAliquote(2025, d, List.<String[]>of(v), null);
        Principale_ReportHtml.Tabella per = s.tabelle.get(0);
        assertEquals("26%", cella(per, 0, 0));
        assertEquals("1", cella(per, 0, 1));
        assertEquals("100,00", cella(per, 0, 2));
        assertEquals("60,00", cella(per, 0, 3));
        assertEquals("40,00", cella(per, 0, 4));
        assertEquals("40,00", cella(per, 0, 5), "guadagni");
        assertEquals("0,00", cella(per, 0, 6), "perdite");
        assertEquals("10,40", cella(per, 0, 7), "26% di 40");
        assertEquals("Totale", cella(per, 2, 0));
        assertEquals("40,00", cella(per, 2, 4));
        Principale_ReportHtml.Tabella mov = s.tabelle.get(1);
        assertEquals(1, mov.righe.size());
        assertEquals("26%", cella(mov, 0, 10));
        assertTrue(s.coppie.stream().anyMatch(c -> c[0].equals("Plusvalenze del quadro RT") && c[1].equals("40,00")));
        assertTrue(s.coppie.stream().anyMatch(c -> c[0].equals("Plusvalenza dei movimenti") && c[1].equals("40,00")));
    }

    @Test
    void leNoteDelleAliquoteParlanoDiUnAnnoSoloEDicononSeLePlusvalenzeDifferiscono() {
        Principale.Mappa_EMoney.clear();
        Principale.Mappa_EMoney_CaseSensitive.clear();
        Principale_PlusvalenzeAliquote.Risultato vuoto = Principale_PlusvalenzeAliquote.Calcola(List.<String[]>of(), null);
        List<String> note = Principale_ReportHtml_Dati.NoteAliquote(2025, vuoto);
        assertTrue(note.stream().anyMatch(n -> n.contains("solo per il 2025")), note.toString());
        assertTrue(note.stream().noneMatch(n -> n.contains("tutti gli anni insieme")), "il dialogo parla di tutti gli anni, il report di uno");
        assertTrue(note.stream().noneMatch(n -> n.startsWith("L'imposta mostrata")));

        Dichiarazioni.Dichiarazione d = new Dichiarazioni.Dichiarazione();
        d.Fam = Dichiarazioni.Famiglia.RT;
        d.Anno = "2025";
        d.Totali.put(Principale_Dichiarazioni.TOT_RT_PLUS, "100");
        Principale_ReportHtml.Sezione diversa = Principale_ReportHtml_Dati.SezioneAliquote(2025, d, List.<String[]>of(), null);
        assertTrue(diversa.testi.stream().anyMatch(x -> x.startsWith("Le due plusvalenze sono calcolate in modo indipendente")), diversa.testi.toString());
        d.Totali.put(Principale_Dichiarazioni.TOT_RT_PLUS, "0");
        Principale_ReportHtml.Sezione uguale = Principale_ReportHtml_Dati.SezioneAliquote(2025, d, List.<String[]>of(), null);
        assertTrue(uguale.testi.stream().noneMatch(x -> x.startsWith("Le due plusvalenze")), "se coincidono non si dice niente");
    }

    @Test
    void laStampaMostraTutteLeRigheENonSoloLaPrimaPagina() {
        String html = Principale_ReportHtml.Genera(reportConVeleno());
        assertTrue(html.contains("addEventListener(\"beforeprint\""), "prima della stampa si ridisegna");
        assertTrue(html.contains("addEventListener(\"afterprint\""), "dopo la stampa si torna alle pagine");
        assertTrue(html.contains("inStampa"), "in stampa non c'è paginazione");
    }

    // ------------------------------------------------------------------------------------------ riservatezza e guasti

    private static Dichiarazioni.Dichiarazione dichiarazioneConDatiPersonali() {
        Dichiarazioni.Dichiarazione d = new Dichiarazioni.Dichiarazione();
        d.Fam = Dichiarazioni.Famiglia.RW;
        d.Anno = "2025";
        d.Totali.put("Totale", "100,00");
        d.Opzioni.put("Metodo", "A");
        d.Contribuente = "Rossi Mario";
        d.CodiceFiscale = "RSSMRA80A01H501U";
        d.ProfiloNome = "Profilo di Mario Rossi";
        d.Nota = "nota privata del contribuente";
        return d;
    }

    @Test
    void ilReportNonContieneIDatiDelContribuente() {
        Dichiarazioni.Dichiarazione d = dichiarazioneConDatiPersonali();
        String html = Principale_ReportHtml.Genera(Principale_ReportHtml_Dati.Costruisci(d, null, LocalDateTime.of(2026, 12, 18, 10, 0)));
        for (String privato : List.of("Rossi", "Mario", "RSSMRA80A01H501U", "Profilo di", "nota privata")) {
            assertFalse(html.contains(privato), "il report non deve contenere: " + privato);
        }
        assertTrue(html.contains("Report W/RW 2025"), "il titolo dice quadro e anno");
        assertTrue(html.contains("Dati al</dt><dd>18/12/2026 10:00"));
    }

    @Test
    void ilReportDiUnWRWNonHaLeSezioniDelleCessioni() {
        Principale_ReportHtml.Report r = Principale_ReportHtml_Dati.Costruisci(dichiarazioneConDatiPersonali(), null, LocalDateTime.of(2026, 12, 18, 10, 0));
        List<String> id = new ArrayList<>();
        r.sezioni.forEach(s -> id.add(s.id));
        assertEquals(List.of("riepilogo", "giustificativi", "copertura", "versamenti"), id);
    }

    @Test
    void ilReportDiUnTRTHaTutteLeSezioni() {
        Dichiarazioni.Dichiarazione d = dichiarazioneConDatiPersonali();
        d.Fam = Dichiarazioni.Famiglia.RT;
        Principale_ReportHtml.Report r = Principale_ReportHtml_Dati.Costruisci(d, new Principale_QuadraturaCessioni.Esito(), LocalDateTime.of(2026, 12, 18, 10, 0));
        List<String> id = new ArrayList<>();
        r.sezioni.forEach(s -> id.add(s.id));
        assertEquals(List.of("riepilogo", "aliquote", "quadratura", "giustificativi", "copertura", "versamenti"), id);
    }

    @Test
    void unaSezioneCheNonRiesceDiceSoloNonDisponibileEIlReportEsiste() {
        Principale_ReportHtml.Sezione s = Principale_ReportHtml_Dati.Protetta("x", "Sezione guasta", () -> {
            throw new IllegalStateException("database chiuso");
        });
        assertEquals("Sezione guasta", s.titolo);
        assertEquals("Questa sezione non è disponibile: non è stato possibile raccogliere i dati.", s.nonDisponibile);
        assertFalse(s.nonDisponibile.contains("database"), "il motivo tecnico non va nel report");
        Principale_ReportHtml.Report r = new Principale_ReportHtml.Report();
        r.titolo = "T";
        r.sezioni.add(s);
        String html = Principale_ReportHtml.Genera(r);
        assertTrue(html.contains("Questa sezione non è disponibile"));
    }

    // ------------------------------------------------------------------------------------------ archivio

    private static Dichiarazioni.Dichiarazione bozza() {
        Dichiarazioni.Dichiarazione d = new Dichiarazioni.Dichiarazione();
        d.Fam = Dichiarazioni.Famiglia.RT;
        d.Anno = "2025";
        d.Totali.put("Totale", "100");
        return d;
    }

    @Test
    void ilReportSiArchiviaConGliAltriFileSenzaCambiareLImpronta() throws IOException {
        File senza = Dichiarazioni.NuovaCartellaTemporanea();
        Files.writeString(senza.toPath().resolve("a.pdf"), "pdf");
        Dichiarazioni.Dichiarazione d1 = Dichiarazioni.Registra(senza, bozza(), List.of("a.pdf"));

        File con = Dichiarazioni.NuovaCartellaTemporanea();
        Files.writeString(con.toPath().resolve("a.pdf"), "pdf");
        Files.writeString(con.toPath().resolve("Report_RT_2025.html"), "<html></html>");
        List<String> daRegistrare = Principale_Dichiarazioni.FileDaRegistrare(con, List.of("a.pdf"), List.of("Report_RT_2025.html"));
        Dichiarazioni.Dichiarazione d2 = Dichiarazioni.Registra(con, bozza(), daRegistrare);

        assertEquals(List.of("a.pdf", "Report_RT_2025.html"), new ArrayList<>(d2.File.keySet()));
        assertEquals(d1.Impronta(), d2.Impronta(), "il report è un file informativo: la dichiarazione resta la stessa");
        assertTrue(Dichiarazioni.UltimaUguale(bozza()) != null);
        Dichiarazioni.Dichiarazione letta = Dichiarazioni.Elenco().stream().filter(x -> x.Id().equals(d2.Id())).findFirst().orElseThrow();
        assertEquals(d2.File, letta.File, "il manifest riporta il report con il suo SHA-256");
        assertTrue(Dichiarazioni.VerificaIntegrita(letta).values().stream().allMatch(s -> s == Dichiarazioni.StatoFile.INTEGRO));
    }

    @Test
    void ilReportFacoltativoMancanteOVuotoNonBloccaLArchiviazione() throws IOException {
        File cartella = Dichiarazioni.NuovaCartellaTemporanea();
        Files.writeString(cartella.toPath().resolve("a.pdf"), "pdf");
        assertEquals(List.of("a.pdf"), Principale_Dichiarazioni.FileDaRegistrare(cartella, List.of("a.pdf"), List.of("Report_RT_2025.html")));
        Files.writeString(cartella.toPath().resolve("Report_RT_2025.html"), "");
        assertEquals(List.of("a.pdf"), Principale_Dichiarazioni.FileDaRegistrare(cartella, List.of("a.pdf"), List.of("Report_RT_2025.html")));
        Dichiarazioni.Dichiarazione d = Dichiarazioni.Registra(cartella, bozza(), Principale_Dichiarazioni.FileDaRegistrare(cartella, List.of("a.pdf"),
                List.of("Report_RT_2025.html")));
        assertEquals(List.of("a.pdf"), new ArrayList<>(d.File.keySet()));
    }

    @Test
    void ilReportSiScriveInUnaCartellaEIlSuoNomeDipendeDaQuadroEAnno() throws IOException {
        Dichiarazioni.Dichiarazione d = dichiarazioneConDatiPersonali();
        assertEquals("Report_RW_2025.html", Principale_ReportHtml_Dati.NomeFile(d));
        assertTrue(Principale_ReportHtml_Dati.Previsto(d));
        d.Fam = Dichiarazioni.Famiglia.ISEE;
        assertFalse(Principale_ReportHtml_Dati.Previsto(d), "la DSU non ha un report");
        d.Fam = Dichiarazioni.Famiglia.RW;
        assertTrue(Principale_ReportHtml_Dati.ScriviSenzaBloccare(radice, d, null));
        File f = new File(radice, "Report_RW_2025.html");
        assertTrue(f.isFile() && f.length() > 1000);
        String html = Files.readString(f.toPath(), StandardCharsets.UTF_8);
        assertTrue(html.startsWith("<!DOCTYPE html>"));
    }

    private static int count(String testo, String cosa) {
        int n = 0, i = 0;
        while ((i = testo.indexOf(cosa, i)) >= 0) {
            n++;
            i += cosa.length();
        }
        return n;
    }
}
