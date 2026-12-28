package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.giacenzecrypto.giacenze_crypto.Principale_Menu.Schede;
import com.giacenzecrypto.giacenze_crypto.Principale_Menu.Sezione;
import com.giacenzecrypto.giacenze_crypto.Principale_Menu.Voce;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Il menu laterale ({@link Principale_Menu}, {@link GUI_Menu}): ogni scheda della finestra ha la sua voce, perché le linguette non si vedono più, i
 * numeri sommano agli errori e <i>Vai a</i> trova pagine e opzioni.
 */
class Principale_MenuTest {

    private static final Map<Schede, String> CAMPI = new EnumMap<>(Map.of(Schede.FINESTRA, "CDC", Schede.ANALISI, "AnalisiCrypto", Schede.CRYPTOCOM, "CryptoCom_TabbedPane",
            Schede.DICHIARAZIONI, "Dichiarazioni_TabbedPane", Schede.OPZIONI, "Opzioni_TabbedPane"));

    private static String Sorgente(String nome) throws IOException {
        return Files.readString(Path.of("src/main/java/com/giacenzecrypto/giacenze_crypto", nome), StandardCharsets.UTF_8);
    }

    /** Una scheda aggiunta senza la sua voce non si aprirebbe in nessun modo, e nessuno se ne accorgerebbe dal codice. */
    @Test
    void ogniSchedaDellaFinestraHaLaSuaVoce() throws IOException {
        String s = Sorgente("Principale.java");
        for (Schede gruppo : Schede.values()) {
            Set<String> nelProgramma = new TreeSet<>(), nelMenu = new TreeSet<>();
            Matcher m = Pattern.compile("(?m)^\\s*" + CAMPI.get(gruppo) + "\\.(?:addTab|insertTab)\\(\"([^\"]+)\"").matcher(s);
            while (m.find()) nelProgramma.add(m.group(1));
            for (Voce v : Voce.values()) if (v.schede == gruppo) nelMenu.add(v.linguetta);
            if (gruppo == Schede.FINESTRA) for (Schede dentro : Schede.values()) if (dentro.contenitore != null) nelMenu.add(dentro.contenitore);
            assertEquals(nelProgramma, nelMenu, "schede di " + CAMPI.get(gruppo));
        }
    }

    @Test
    void ognuneDelleVociHaNomeDescrizioneEIcona() {
        Set<String> nomi = new TreeSet<>();
        for (Voce v : Voce.values()) {
            assertTrue(nomi.add(v.nome), "nome ripetuto: " + v.nome);
            assertFalse(v.descrizione.isBlank(), v.nome);
            assertFalse(v.descrizione.endsWith(".") || v.descrizione.contains(";"), v.descrizione);
        }
        for (Sezione s : Sezione.values()) assertNotNull(Principale_MenuTest.class.getResource("/Images/" + s.icona + ".svg"), s.icona);
        for (String i : List.of("Calendario", "MenuLaterale", "Persona", "ChevronSinistra", "ChevronDestra", "ChevronGiu", "FrecciaSotto", "Cerca", "Alert", "Salva", "Annulla"))
            assertNotNull(Principale_MenuTest.class.getResource("/Images/" + i + ".svg"), i);
    }

    @Test
    void iGruppiDiUnaSezioneNonSiSpezzano() {
        for (Sezione s : Sezione.values()) {
            List<Voce> inFila = new ArrayList<>();
            s.Gruppi().values().forEach(inFila::addAll);
            assertEquals(s.Voci(), inFila, "le voci di " + s + " sono già in ordine di gruppo");
        }
        assertTrue(Sezione.TRANSAZIONI.UnaPagina());
        assertFalse(Sezione.CARTE.UnaPagina());
    }

    /** Ogni contatore in una pagina sola: dieci potenze diverse, così una somma giusta per caso non passa. */
    @Test
    void iNumeriSommanoAgliErrori() {
        Principale_Errori.Contatori c = new Principale_Errori.Contatori(1, 10, 100, 1000, 10000, 100000, false, 1000000);
        assertEquals(c.totale(), Arrays.stream(Sezione.values()).mapToInt(s -> s.Errori(c)).sum());
        assertEquals(1, Voce.DEPOSITI_PRELIEVI.Errori(c));
        assertEquals(1000, Voce.SALDI_NEGATIVI.Errori(c));
        assertEquals(1000000, Voce.PRESTITI.Errori(c));
        assertEquals(110110, Voce.TRANSAZIONI.Errori(c));
        assertEquals(0, Voce.TRANSAZIONI.Errori(null));
    }

    private static List<String> Titoli(String testo, List<Principale_Menu.Opzione> opzioni) {
        return Principale_Menu.Cerca(testo, opzioni).stream().map(Principale_Menu.Risultato::titolo).toList();
    }

    @Test
    void vaiATrovaPagineEOpzioni() {
        List<Principale_Menu.Opzione> o = List.of(new Principale_Menu.Opzione(Voce.OPZIONI_CALCOLO, "Fino al 31-12-2022 verifica la soglia dei 51.645,69 euro", null),
                new Principale_Menu.Opzione(Voce.OPZIONI_RW, "Per i Wallet che pagano già il bollo mostra solo giacenza ad inizio fine anno", null));
        assertEquals(Voce.values().length, Titoli("  ", o).size(), "senza testo tutte le pagine");
        List<String> bollo = Titoli("bollo", o);
        assertEquals("Valori e bollo (W/RW)", bollo.get(0));
        assertTrue(bollo.contains("Versamenti") && bollo.contains("Gruppi wallet"), bollo.toString());
        assertEquals("Per i Wallet che pagano già il bollo mostra solo giacenza ad inizio fine anno", bollo.get(bollo.size() - 1), "le opzioni dopo le pagine");
        assertEquals("Prestiti", Titoli("PRÈSTITI", o).get(0), "senza badare a maiuscole e accenti");
        assertEquals(List.of("Pool di liquidità"), Titoli("liquidita uniswap", o), "tutte le parole, anche fuori dal nome");
        assertEquals("Depositi e prelievi", Titoli("classificazione depositi", o).get(0), "anche con il nome di prima");
        assertEquals("Versamenti", Titoli("1727", o).get(0));
        assertTrue(Titoli("zzz", o).isEmpty());
        assertTrue(Titoli("ollo", o).isEmpty(), "si cerca dall'inizio delle parole");
    }

    @Test
    void iTestiDelleOpzioniPerdonoLHtml() {
        assertEquals("Plusvalenze : Abilita Calcolo Plusvalenze per Gruppo Wallet", Principale_Menu.TestoOpzione("<html><b>Plusvalenze : </b>Abilita Calcolo<br>\n Plusvalenze per Gruppo Wallet </html>"));
        assertEquals("", Principale_Menu.TestoOpzione(null));
    }

    @Test
    void quantoCeDaSalvare() {
        assertEquals("Modifiche da salvare", Principale_Menu.TestoDaSalvare(null));
        assertEquals("Modifiche da salvare", Principale_Menu.TestoDaSalvare(new MovimentiDaSalvare.Differenze(Set.of(), Set.of(), 0)));
        assertEquals("1 movimento da salvare", Principale_Menu.TestoDaSalvare(new MovimentiDaSalvare.Differenze(Set.of("a"), Set.of(), 0)));
        assertEquals("1.203 movimenti da salvare", Principale_Menu.TestoDaSalvare(new MovimentiDaSalvare.Differenze(Set.of("a"), Set.of("b", "c"), 1200)));
    }

    /** Il nome di un profilo non va mai nel log, nemmeno come testo di un pulsante premuto. */
    @Test
    void iPulsantiDeiProfiliNonFinisconoNelLog() throws IOException {
        assertTrue(Pattern.compile("azioni\\.Profili\\(r\\)\\);\\s*LoggerGC\\.NonRegistrare\\(r\\);").matcher(Sorgente("GUI_Menu.java")).find());
        String p = Sorgente("Principale.java");
        int i = p.indexOf("private void Cornice_Profili("), j = p.indexOf("Gestisci i profili", i);
        assertTrue(i > 0 && p.substring(i, j).contains("LoggerGC.NonRegistrare(v)"));
    }
}
