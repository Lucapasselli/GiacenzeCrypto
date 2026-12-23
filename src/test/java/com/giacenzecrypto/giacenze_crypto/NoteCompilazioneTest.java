package com.giacenzecrypto.giacenze_crypto;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Note di compilazione dei quadri, spostate da {@code Principale}/{@code Stampe} a
 * {@code config/varie/NoteCompilazione.json} per poterle correggere senza una nuova versione.
 * <p>
 * Il guadagno ha un costo: prima erano stringhe Java e il compilatore garantiva almeno che ci fossero.
 * Ora una chiave sbagliata o un segnaposto scritto male si vedrebbero soltanto stampando il report, a
 * dichiarazione in mano. Questi test rimettono quella garanzia dove si e' persa.
 * <p>
 * Nota: il guardiano dei glifi di {@link FontApplicazioneTest} non copriva queste stringhe nemmeno
 * prima — quel test salta di proposito i blocchi di testo, proprio perche' sono le note fiscali, che
 * finiscono nel PDF e non nell'interfaccia. Spostarle nel JSON non ha quindi tolto nulla.
 */
class NoteCompilazioneTest {

    private static final Path FILE = Path.of("config/varie/NoteCompilazione.json");

    /** Le chiavi dichiarate come costanti pubbliche in {@link NoteCompilazione}. */
    private static final String[] CHIAVI = {
        NoteCompilazione.W, NoteCompilazione.W8, NoteCompilazione.RW, NoteCompilazione.RW8,
        NoteCompilazione.FIAT, NoteCompilazione.FIAT_LOOKUP_FALLITI,
        NoteCompilazione.FIAT_CONTI_CORRENTI, NoteCompilazione.FIAT_IVAFE_LIQUIDITA,
        NoteCompilazione.T, NoteCompilazione.RT, NoteCompilazione.DERIVATI, NoteCompilazione.DSU,
        NoteCompilazione.DERIVATI_II_A, NoteCompilazione.DERIVATI_RT, NoteCompilazione.DERIVATI_T
    };

    private static Map<String, String> note() throws Exception {
        Map<String, String> m = NoteCompilazione.Interpreta(Files.readString(FILE), NoteCompilazione.NOME);
        assertNotNull(m, "NoteCompilazione.json non interpretabile");
        return m;
    }

    @Test
    void ogniChiaveUsataDalCodiceEsisteNelFile() throws Exception {
        Map<String, String> note = note();
        for (String chiave : CHIAVI) {
            assertTrue(note.containsKey(chiave) && !note.get(chiave).isBlank(),
                    "manca la nota '" + chiave + "' in " + FILE);
        }
    }

    /**
     * Vincola <b>il file committato in questo repository</b>, non quello che un'installazione riceve:
     * il JSON si aggiorna da GitHub indipendentemente dalla versione del programma, quindi una copia
     * piu' recente che porta gia' la nota di una release futura e' legittima e a runtime non da'
     * nessun fastidio ({@link NoteCompilazione#Testo} legge per chiave, le altre le ignora). Qui serve
     * solo a intercettare una chiave scritta male in una modifica a mano di questo file.
     * <p>Il suffisso dell'anno va tolto prima del confronto: {@code W8.2024} e' la stessa nota di
     * {@code W8}, e le varianti datate sono proprio cio' che si aggiunge senza toccare il codice.
     */
    @Test
    void ilFileNonHaNoteDiPiuDiQuanteNeUsiIlCodice() throws Exception {
        List<String> dichiarate = List.of(CHIAVI);
        List<String> orfane = new ArrayList<>();
        for (String k : note().keySet()) {
            if (!dichiarate.contains(k.replaceAll("\\.\\d{4}$", ""))) orfane.add(k);
        }
        //Una nota che nessuno stampa non e' un errore fatale, ma e' quasi sempre una chiave scritta
        //male: senza questo controllo resterebbe nel file a non fare niente.
        assertTrue(orfane.isEmpty(), "note nel file che il codice non usa (chiave sbagliata?): " + orfane);
    }

    @Test
    void unaVarianteDatataValeDalSuoAnnoInAvantiEQuellaNudaPerGliAnniPrima() throws Exception {
        java.util.Set<String> chiavi = note().keySet();
        assertTrue(chiavi.contains("T") && chiavi.contains("T.2024") && chiavi.contains("T.2025"),
                "il file deve avere la chiave nuda e le varianti 2024 e 2025 del quadro T");
        //Il 2023, l'anno in cui il 730 non aveva ancora il quadro T, ha una variante sua (le cripto nei righi RT31-RT39): la chiave
        //nuda resta per gli anni prima, quando il quadro RT non aveva una sezione per le cripto-attivita'.
        assertEquals("T.2023", NoteCompilazione.ChiaveApplicabile(chiavi, "T", "2023"));
        assertEquals("T.2024", NoteCompilazione.ChiaveApplicabile(chiavi, "T", "2024"));
        assertEquals("T.2025", NoteCompilazione.ChiaveApplicabile(chiavi, "T", "2025"));
        //Il 2026 non ha una variante propria : deve prendere l'ultima disponibile, non ricadere sulla
        //chiave nuda, che e' il testo *vecchio*. E' il caso che il vecchio "if (Anno<2025) ... else"
        //copriva con l'else, e perderlo vorrebbe dire stampare le istruzioni di due anni prima.
        assertEquals("T.2025", NoteCompilazione.ChiaveApplicabile(chiavi, "T", "2026"));
        //Sotto il 2023 non si cercano varianti : il programma avverte gia' che il report puo' sbagliare.
        assertEquals("T", NoteCompilazione.ChiaveApplicabile(chiavi, "T", "2022"));
        //Il quadro RW non e' cambiato fra il 2023 e il 2025 : nessuna variante, e la nota resta una sola.
        assertEquals("RW", NoteCompilazione.ChiaveApplicabile(chiavi, "RW", "2025"));
        //Il rigo RW8 invece si : per i redditi 2023 aveva la sola colonna 1, le 2/3/4 arrivano dopo.
        assertEquals("RW8", NoteCompilazione.ChiaveApplicabile(chiavi, "RW8", "2023"));
        assertEquals("RW8.2024", NoteCompilazione.ChiaveApplicabile(chiavi, "RW8", "2025"));
        //E il quadro W del 730 : nel 2023 la colonna 14 aveva altri codici, il quadro T non esisteva.
        assertEquals("W", NoteCompilazione.ChiaveApplicabile(chiavi, "W", "2023"));
        assertEquals("W.2024", NoteCompilazione.ChiaveApplicabile(chiavi, "W", "2025"));
        //Il rigo W8 del 730 e' cambiato due volte: nel 2023 aveva la sola colonna 7, dal 2024 le
        //colonne 2/3/4, dal 2025 col rinvio al rigo 301 del 730-3.
        assertEquals("W8", NoteCompilazione.ChiaveApplicabile(chiavi, "W8", "2023"));
        assertEquals("W8.2024", NoteCompilazione.ChiaveApplicabile(chiavi, "W8", "2024"));
        assertEquals("W8.2025", NoteCompilazione.ChiaveApplicabile(chiavi, "W8", "2026"));
    }

    @Test
    void unAnnoNonNumericoPrendeLaChiaveNudaInveceDiUnaVarianteACaso() throws Exception {
        assertEquals("T", NoteCompilazione.ChiaveApplicabile(note().keySet(), "T", "boh"));
    }

    @Test
    void ogniNotaApreIlMarkupHtml() throws Exception {
        //Solo l'apertura: T_2025 e RT_2025 non chiudono &lt;/font&gt;&lt;/html&gt; e non lo facevano
        //nemmeno quando erano blocchi di testo Java. HTMLWorker li accetta lo stesso, e questa
        //migrazione vale proprio perche' non cambia una virgola del testo stampato. Ora pero' sono
        //due tag in un file di configurazione: si possono chiudere quando si vuole, senza una release.
        note().forEach((chiave, testo) -> assertTrue(testo.contains("<html>"), chiave + " : manca <html>"));
    }

    @Test
    void nessunaNotaHaTestoDopoLaChiusuraDellHtml() throws Exception {
        //Le note sono array di righe e il tag di chiusura sta in fondo a una riga, non su una riga sua:
        //aggiungendo un paragrafo in coda e' facilissimo scriverlo *dopo* &lt;/html&gt;, dove non si stampa.
        note().forEach((chiave, testo) -> {
            int fine = testo.lastIndexOf("</html>");
            if (fine < 0) return;
            assertTrue(testo.substring(fine + "</html>".length()).isBlank(),
                    chiave + " : c'e' del testo dopo </html>, non verrebbe stampato");
        });
    }

    @Test
    void iSegnapostoDegliAnniVengonoRisolti() {
        String t = NoteCompilazione.Testo(NoteCompilazione.RW8, "2025");
        assertFalse(t.contains("{anno}"), "{anno} non risolto");
        assertFalse(t.contains("{annoPrec}"), "{annoPrec} non risolto");
        assertTrue(t.contains("2025"), "l'anno d'imposta non compare nella nota");
        assertTrue(t.contains("2024"), "l'anno precedente non compare nella nota");
    }

    @Test
    void unAnnoNonNumericoLasciaISegnapostoVisibiliInveceDiInventareUnaData() {
        //Meglio un segnaposto a video che un anno sbagliato su una dichiarazione.
        assertTrue(NoteCompilazione.SostituisciAnni("redditi {annoPrec}", "boh").contains("{annoPrec}"));
    }

    @Test
    void nessunSegnapostoRestaIrrisoltoNelleNoteSenzaValoriCalcolati() throws Exception {
        Map<String, String> note = note();
        Pattern p = Pattern.compile("\\{(\\w+)\\}");
        //Le varianti datate vanno controllate come le altre : sono testo che finisce in stampa.
        for (String chiave : note.keySet()) {
            //Le tre note FIAT condizionali, l'avviso sui derivati e le note della DSU ricevono un valore
            //calcolato dal chiamante : quelle sono verificate a parte, qui restano fuori.
            String nuda = chiave.replaceAll("\\.\\d{4}$", "");
            if (nuda.equals(NoteCompilazione.FIAT_LOOKUP_FALLITI)
                    || nuda.equals(NoteCompilazione.FIAT_CONTI_CORRENTI)
                    || nuda.equals(NoteCompilazione.FIAT_IVAFE_LIQUIDITA)
                    || nuda.equals(NoteCompilazione.DERIVATI)
                    || nuda.equals(NoteCompilazione.DERIVATI_II_A)
                    || nuda.equals(NoteCompilazione.DERIVATI_RT)
                    || nuda.equals(NoteCompilazione.DERIVATI_T)
                    || nuda.equals(NoteCompilazione.DSU)) {
                continue;
            }
            String t = NoteCompilazione.SostituisciAnni(note.get(chiave), "2025");
            Matcher m = p.matcher(t);
            assertFalse(m.find(), chiave + " : segnaposto sconosciuto '" + (m.hitEnd() ? "" : m.group()) + "'");
        }
    }

    @Test
    void laNotaDellaDSURiceveLAnnoDiPresentazione() throws Exception {
        String t = NoteCompilazione.Testo(NoteCompilazione.DSU, "2024", Map.of("annoDSU", "2026"));
        assertTrue(t.contains("31/12/2024") && t.contains("presentata nel 2026"), t);
        assertFalse(t.contains("{"), "segnaposto non risolto");
    }

    @Test
    void leNoteConValoriCalcolatiLiRicevonoDalChiamante() throws Exception {
        String t = NoteCompilazione.Testo(NoteCompilazione.FIAT_CONTI_CORRENTI, "2025",
                Map.of("totale", "1.234"));
        assertTrue(t.contains("1.234"), "il totale IVAFE non e' stato sostituito");
        assertFalse(t.contains("{totale}"));

        String r = NoteCompilazione.Testo(NoteCompilazione.FIAT_LOOKUP_FALLITI, "2025",
                Map.of("righi", "Wallet 01, Wallet 02"));
        assertTrue(r.contains("Wallet 01, Wallet 02"));
        assertFalse(r.contains("{righi}"));
        String d = NoteCompilazione.Testo(NoteCompilazione.DERIVATI, "2025", Map.of("numero", "7", "precedenti", "3"));
        assertTrue(d.contains("<b>7</b>") && d.contains("<b>3</b>"), "i conteggi dei movimenti su derivati non sono stati sostituiti");
        assertFalse(d.contains("{numero}") || d.contains("{precedenti}"));
    }

    /** Le note dei redditi da derivati (19/11/2026): righi del modello giusto per anno e segnaposto tutti risolti. */
    @Test
    void leNoteDeiDerivatiDannoIRighiDelModelloDellAnno() throws Exception {
        Map<String, String> v = Map.of("col1", "385", "col2", "412", "risultato", "minusvalenza di 27", "perdite", "nessuna", "movimenti", "10");
        Pattern p = Pattern.compile("\\{(\\w+)\\}");
        for (String anno : new String[]{"2022", "2023", "2024", "2025"}) {
            String rt = NoteCompilazione.Testo(NoteCompilazione.DERIVATI_RT, anno, v);
            String t = NoteCompilazione.Testo(NoteCompilazione.DERIVATI_T, anno, v);
            assertFalse(p.matcher(rt).find(), "RT " + anno + " : segnaposto non risolto");
            assertFalse(p.matcher(t).find(), "T " + anno + " : segnaposto non risolto");
            assertTrue(rt.contains("385") && rt.contains("412") && rt.contains("minusvalenza di 27"), rt);
            int a = Integer.parseInt(anno);
            assertEquals(a >= 2024, rt.contains("RT11"), "RT " + anno);
            assertEquals(a < 2024, rt.contains("RT21"), "RT " + anno);
            assertEquals(a < 2023, rt.contains("vanno riportati a mano"), "RT " + anno);
            assertEquals(a >= 2024, t.contains("T11"), "T " + anno);
            assertEquals(a < 2024, t.contains("non prevedeva il quadro T"), "T " + anno);
        }
        String avviso = NoteCompilazione.Testo(NoteCompilazione.DERIVATI_II_A, "2025", Map.of("numero", "7", "precedenti", "3"));
        assertTrue(avviso.contains("<b>7</b>") && avviso.contains("<b>3</b>"));
        assertFalse(avviso.contains("non e' riportato in questo report"), "l'avviso nuovo non deve dire che il risultato manca");
    }

    /** Il pezzo di nota di un rigo: dalla sua voce in grassetto a quella del rigo dopo. */
    private static String Voce(String nota, String rigo) {
        int i = nota.indexOf("<b>" + rigo + "</b>");
        assertTrue(i >= 0, "manca la voce " + rigo);
        Matcher m = Pattern.compile("<b>(R?T\\d+|SEZIONE|Versamento)").matcher(nota);
        return nota.substring(i, m.find(i + 3) ? m.start() : nota.length());
    }

    /**
     * Lo stesso file lo leggono le versioni che compilano i righi con le risposte e quelle gia' installate, che non lo fanno: una nota
     * non puo' dire ne' che il rigo non e' gestito ne' che il programma lo compila sempre (23/12/2026).
     */
    @Test
    void iRighiCompilatiConLeRisposteNonRisultanoNonGestiti() throws Exception {
        for (String anno : new String[]{"2024", "2025"}) {
            String rt = NoteCompilazione.Testo(NoteCompilazione.RT, anno), t = NoteCompilazione.Testo(NoteCompilazione.T, anno);
            for (String rigo : new String[]{"RT43", "RT45"}) {
                assertTrue(Voce(rt, rigo).contains("COMPILATO DAL PROGRAMMA SE HA I DATI"), anno + " " + rigo);
                assertFalse(Voce(rt, rigo).contains("NON GESTITO"), anno + " " + rigo);
                //Il quadro T li riceve dalla fase 1 del percorso guidato (23/12/2026), le versioni installate prima lasciano la casella vuota
                assertTrue(Voce(t, rigo.substring(1)).contains("COMPILATO DAL PROGRAMMA SE HA I DATI"), anno + " " + rigo.substring(1));
            }
            assertTrue(t.contains("T43, T45 e T112") && t.contains("Se è vuota"), "T " + anno);
            assertFalse(t.contains("NON LO STAMPA") || t.contains("non li stampa"), "T " + anno);
            //Il rigo W8 compare solo nelle versioni nuove: la nota vale con e senza
            String w8 = NoteCompilazione.Testo(NoteCompilazione.W8, anno);
            assertTrue(w8.contains("se qui sopra c’è il rigo W8") && w8.contains("Se non c’è"), "W8 " + anno);
            assertFalse(w8.contains("non stampa"), "W8 " + anno);
            assertTrue(rt.contains("RT43, RT45, RT88, RT89, RT90 e RT112") && rt.contains("Se è vuota"), "RT " + anno);
            //RT44 resta fuori dal programma, e chi lo compila deve rifare l'imposta
            assertTrue(rt.contains("RT44 sez. 1") && rt.contains("RT88, RT89 e RT90 calcolati dal programma vanno rifatti"), "RT " + anno);
        }
        String rt2025 = NoteCompilazione.Testo(NoteCompilazione.RT, "2025");
        for (String rigo : new String[]{"RT88", "RT89", "RT90", "RT112"}) {
            assertFalse(Voce(rt2025, rigo).contains("NON GESTITO"), rigo);
        }
        assertTrue(Voce(rt2025, "RT105").contains("COLONNA 5 LA COMPILA IL PROGRAMMA"));
        //Due punti in cui le istruzioni del Redditi PF 2026 sono meno complete di quelle del 730/2026 e della legge
        assertTrue(Voce(rt2025, "RT42 colonna 3").contains("indicano il 1° gennaio 2023"));
        assertTrue(Voce(rt2025, "RT43").contains("citano invece RT105"));
        for (String chiave : new String[]{NoteCompilazione.RW8, NoteCompilazione.W8}) {
            for (String anno : new String[]{"2023", "2024", "2025"}) {
                assertFalse(NoteCompilazione.Testo(chiave, anno).contains("non ha una sezione"), chiave + " " + anno);
            }
        }
    }

    /** Le istruzioni del 730 (parte I, imposte sostitutive dei quadri M, T e W): il debito si paga con l'F24, il sostituto non lo trattiene. */
    @Test
    void leNoteDel730DiconoCheLeImposteSiPaganoConLF24() throws Exception {
        for (String anno : new String[]{"2024", "2025"}) {
            for (String chiave : new String[]{NoteCompilazione.T, NoteCompilazione.W8}) {
                String t = NoteCompilazione.Testo(chiave, anno).replaceAll("\\s+", " ");
                assertTrue(t.contains("il CAF o il professionista trasmette il modello F24"), chiave + " " + anno);
                assertFalse(t.contains("viene normalmente trattenuta"), chiave + " " + anno);
            }
        }
        //Nel 730/2026 le cessioni del 2025 stanno nelle colonne 3 e 4 di T41, dove le stampa Stampe.AggiungiT2025
        assertTrue(Voce(NoteCompilazione.Testo(NoteCompilazione.T, "2025"), "T41").contains("Col.3"));
        assertTrue(Voce(NoteCompilazione.Testo(NoteCompilazione.T, "2024"), "T41").contains("Col.1"));
    }

    @Test
    void unaChiaveInesistenteProduceUnAvvisoVisibileNonUnaNotaVuota() {
        //Una nota che sparisce in silenzio da un documento fiscale e' peggio di una che dichiara di
        //mancare : il testo di ripiego deve finire nel report e farsi leggere.
        String t = NoteCompilazione.Testo("CHIAVE_CHE_NON_ESISTE", "2025");
        assertFalse(t.isBlank());
        assertTrue(t.contains("ATTENZIONE"), "il ripiego non avvisa l'utente");
        assertTrue(t.contains("CHIAVE_CHE_NON_ESISTE"), "il ripiego non dice quale nota manca");
    }

    @Test
    void ilFileDichiaraSegnapostoEAvvertenzaPerChiLoModifica() throws Exception {
        JSONObject j = new JSONObject(Files.readString(FILE));
        assertTrue(j.has("descrizione") && j.has("segnaposto") && j.has("avvertenza"),
                "il file va corretto a mano da chi non ha il codice sotto mano: "
                + "descrizione, segnaposto e avvertenza devono restare");
    }

    @Test
    void laCopiaDiDefaultEDistribuitaNelJar() {
        //config/varie finisce in /Varie/ del jar tramite il <resource> del pom : se il
        //file non c'e', InstallaDefaultSeMancanti non ha nulla da installare al primo avvio.
        assertNotNull(NoteCompilazione.class.getResourceAsStream("/Varie/"
                + NoteCompilazione.NOME + ".json"),
                "NoteCompilazione.json non e' fra le risorse del programma");
    }
}
