package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * I testi della finestra di classificazione: ogni voce di ogni lista della combo ha la sua descrizione (altrimenti la tessera
 * resterebbe vuota), i testi rispettano le regole dell'utente (niente punto e virgola, una frase per riga) e titolo e sottotitolo
 * stanno nella tessera.
 */
class ClassificazioneVociTest {

    private static List<String[]> Liste() {
        List<String[]> l = new ArrayList<>();
        l.add(GUI_ClassificazioneMovimento.CB_DC_SINGOLO);
        l.add(GUI_ClassificazioneMovimento.CB_DC_MULTIPLO);
        l.add(GUI_ClassificazioneMovimento.CB_PC_SINGOLO);
        l.add(GUI_ClassificazioneMovimento.CB_PC_MULTIPLO);
        l.add(GUI_ClassificazioneMovimento.CB_DF_SINGOLO);
        l.add(GUI_ClassificazioneMovimento.CB_PF_SINGOLO);
        l.add(GUI_ClassificazioneMovimento.CB_PF_MULTIPLO);
        l.add(GUI_ClassificazioneMovimento.CB_FIAT_MULTIPLO);
        return l;
    }

    @Test
    void ogniVoceDiOgniListaHaLaSuaDescrizione() {
        int controllate = 0;
        for (String[] lista : Liste()) {
            for (String cb : lista) {
                for (String cat : new String[] {"DC", "PC", "DF", "PF", ""}) {
                    ClassificazioneVoci.Voce v = ClassificazioneVoci.Di(cb, cat);
                    assertNotNull(v, "voce senza descrizione: " + cb);
                    assertFalse(v.titolo().isBlank(), cb);
                    assertFalse(v.sottotitolo().isBlank(), cb);
                    assertFalse(v.cosa().isBlank(), cb);
                    assertFalse(v.effetto().isBlank(), cb);
                    controllate++;
                }
            }
        }
        assertTrue(controllate > 100, "voci controllate: " + controllate);
    }

    @Test
    void lePiuLungheListeStannoSuDueRigheDiTessere() {
        int massimo = 0;
        for (String[] lista : Liste()) massimo = Math.max(massimo, lista.length);
        assertTrue(massimo <= 2 * ClassificazioneMaschera.COLONNE_TESSERE,
                "una lista di " + massimo + " voci non sta su due righe di " + ClassificazioneMaschera.COLONNE_TESSERE + " tessere");
    }

    @Test
    void iTestiSeguonoLeRegoleDelProgramma() {
        for (String[] lista : Liste()) {
            for (String cb : lista) {
                ClassificazioneVoci.Voce v = ClassificazioneVoci.Di(cb, "DC");
                for (String testo : new String[] {v.titolo(), v.sottotitolo(), v.cosa(), v.effetto(), v.scelta()}) {
                    assertFalse(testo.contains(";"), "punto e virgola in: " + testo);
                    for (String riga : testo.split("\n")) {
                        assertFalse(riga.contains(". "), "più frasi su una riga (ogni frase va a capo): " + riga);
                    }
                }
                assertFalse(v.titolo().endsWith("..."), cb);
                // la tessera è larga circa 190 pixel: titolo e sottotitolo devono starci
                assertTrue(v.titolo().length() <= 20, "titolo troppo lungo per la tessera: " + v.titolo());
                assertTrue(v.sottotitolo().length() <= 26, "sottotitolo troppo lungo per la tessera: " + v.sottotitolo());
            }
        }
    }

    @Test
    void leIconeEsistonoFraLeRisorse() {
        for (String[] lista : Liste()) {
            for (String cb : lista) {
                String icona = ClassificazioneVoci.Di(cb, "DC").icona();
                assertNotNull(ClassificazioneVoci.class.getResource("/Images/24_" + icona + ".png"), "icona mancante: " + icona);
            }
        }
    }

    @Test
    void nonClassificatoDicePerOgniCategoriaCosaContaSenzaClassificazione() {
        assertTrue(ClassificazioneVoci.Di(GUI_ClassificazioneMovimento.CB_NESSUNASELEZIONE, "DC").effetto().contains("costo di carico zero"));
        assertTrue(ClassificazioneVoci.Di(GUI_ClassificazioneMovimento.CB_NESSUNASELEZIONE, "PC").effetto().contains("cashout"));
        assertTrue(ClassificazioneVoci.Di(GUI_ClassificazioneMovimento.CB_NESSUNASELEZIONE, "PF").effetto().contains("in euro"));
        assertTrue(ClassificazioneVoci.IsNessuna(GUI_ClassificazioneMovimento.CB_NESSUNASELEZIONE));
        assertFalse(ClassificazioneVoci.IsNessuna(GUI_ClassificazioneMovimento.CB_PC_CASHOUTCOMMISSIONE));
    }

    /** Le voci hanno lo stesso testo nella combo dei depositi e dei prelievi: la descrizione deve essere quella del verso giusto. */
    @Test
    void unaVoceUgualeNeiDueVersiHaDueDescrizioni() throws Exception {
        java.util.Map<String, java.util.Set<String>> versi = new java.util.TreeMap<>();
        for (java.lang.reflect.Field f : GUI_ClassificazioneMovimento.class.getDeclaredFields()) {
            if (f.getType() != String.class || !f.getName().matches("CB_(DC|PC|DF|PF)_.*")) continue;
            f.setAccessible(true);
            versi.computeIfAbsent((String) f.get(null), k -> new java.util.TreeSet<>()).add(f.getName().substring(3, 5));
        }
        int doppie = 0;
        for (var e : versi.entrySet()) {
            java.util.Set<String> testi = new java.util.HashSet<>();
            for (String cat : e.getValue()) testi.add(ClassificazioneVoci.Di(e.getKey(), cat).cosa());
            assertEquals(e.getValue().size(), testi.size(), "stessa descrizione nei versi " + e.getValue() + " per: " + e.getKey());
            if (e.getValue().size() > 1) doppie++;
        }
        assertEquals(1, doppie, "voci con lo stesso testo nei due versi");
        ClassificazioneVoci.Voce deposito = ClassificazioneVoci.Di(GUI_ClassificazioneMovimento.CB_DC_SCAMBIODIFF, "DC");
        ClassificazioneVoci.Voce prelievo = ClassificazioneVoci.Di(GUI_ClassificazioneMovimento.CB_PC_SCAMBIODIFF, "PC");
        assertTrue(deposito.cosa().startsWith("Collega il deposito a un prelievo") && deposito.scelta().startsWith("Il prelievo"), deposito.toString());
        assertTrue(prelievo.cosa().startsWith("Collega il prelievo a un deposito") && prelievo.scelta().startsWith("Il deposito"), prelievo.toString());
    }

    /** Il costo di carico passa solo se lo scambio non è rilevante: la descrizione deve dire entrambi i casi, nei due versi. */
    @Test
    void loScambioDifferitoDiceIDueCasi() {
        for (String cb : new String[] {GUI_ClassificazioneMovimento.CB_DC_SCAMBIODIFF, GUI_ClassificazioneMovimento.CB_PC_SCAMBIODIFF}) {
            for (String cat : new String[] {"DC", "PC"}) {
                String effetto = ClassificazioneVoci.Di(cb, cat).effetto();
                assertTrue(effetto.startsWith("Se lo scambio non è fiscalmente rilevante, il costo di carico passa"), effetto);
                assertTrue(effetto.contains("\nSe è rilevante, si calcola la plusvalenza"), effetto);
            }
        }
    }

    @Test
    void ilTitoloDelleTessereSegueLaCategoriaEIlNumero() {
        assertEquals("Che cos'è questo deposito?", ClassificazioneVoci.TitoloTessere("DC", 1));
        assertEquals("Che cos'è questo prelievo?", ClassificazioneVoci.TitoloTessere("pc", 1));
        assertEquals("Come classificare i 3 movimenti?", ClassificazioneVoci.TitoloTessere("DC", 3));
    }
}
