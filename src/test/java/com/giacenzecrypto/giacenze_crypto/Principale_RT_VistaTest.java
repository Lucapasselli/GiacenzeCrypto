package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale_RT_Vista.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/** Testi e conteggi della scheda <i>Plusvalenze (T/RT)</i> ({@link Principale_RT_Vista}). Dati inventati. */
class Principale_RT_VistaTest {

    private static Object[] token(String errori) {
        Object[] r = new Object[13];
        r[T_ERRORI] = "<html>" + errori + "</html>";
        return r;
    }

    @Test
    void gliErroriDegliAnniPrimaContanoAncheDopo() {
        TreeMap<String, List<String>> nc = new TreeMap<>(Map.of("2024", List.of("a"), "2025", List.of("b", "c"))), sp = new TreeMap<>(Map.of("2025", List.of("d")));
        List<Object[]> t = List.of(token(""), token("Token senza prezzo"), token("Giacenza Negativa<br>Token senza prezzo"));
        assertEquals(new DaSistemare(1, 0, 0, 0, 2, 1), Conta("2024", "1", nc, sp, t));
        assertEquals(new DaSistemare(2, 1, 1, 0, 0, 0), Conta("2025", "12", nc, sp, List.of()));
        assertEquals(new DaSistemare(0, 3, 0, 1, 0, 0), Conta("2026", "21", nc, sp, List.of()));
        assertEquals(DaSistemare.NIENTE, Conta("2026", "0", nc, sp, List.of()), "un anno senza movimenti non ha errori");
        assertEquals(DaSistemare.NIENTE, Conta("2023", "0", nc, sp, List.<Object[]>of(token(""))));
    }

    @Test
    void ogniErroreHaLaSuaRigaConLEffetto() {
        DaSistemare s = new DaSistemare(1, 0, 2, 0, 1, 0);
        assertEquals("4 cose da sistemare nel 2025", s.Titolo("2025"));
        assertEquals(List.of("1 movimento non classificato, costi e plusvalenze possono cambiare",
                "2 movimenti senza prezzo, per i costi e i corrispettivi vale zero",
                "1 token senza prezzo al 31/12, nel valore e nella plusvalenza latente vale zero"), s.Righe(false));
        assertEquals("1 cosa da sistemare nel 2024", new DaSistemare(0, 1, 0, 0, 0, 0).Titolo("2024"));
        assertEquals(List.of("1 movimento non classificato degli anni prima, costi e plusvalenze possono cambiare"), new DaSistemare(0, 1, 0, 0, 0, 0).Righe(false));
        assertEquals("3 movimenti non classificati (1 degli anni prima), costi e plusvalenze possono cambiare", new DaSistemare(2, 1, 0, 0, 0, 0).Righe(true).get(0));
        assertEquals("1 token senza prezzo adesso, nel valore e nella plusvalenza latente vale zero", new DaSistemare(0, 0, 0, 0, 1, 0).Righe(true).get(0));
    }

    @Test
    void loStatoDellAnnoNonNascondeLeCoseDaSistemare() {
        DaSistemare due = new DaSistemare(1, 0, 0, 0, 1, 0);
        assertEquals("A posto", Stato(false, null, DaSistemare.NIENTE).testo());
        assertEquals("2 da sistemare", Stato(false, null, due).testo());
        assertEquals(new StatoAnno("In corso", SezioniUI.Colore.BLU, "2 da sistemare"), Stato(true, null, due));
        assertEquals(new StatoAnno("Sotto soglia", SezioniUI.Colore.GRIGIO, "2 da sistemare"), Stato(false, Principale_RT_Soglia.Stato.NON_SUPERATA, due));
        assertEquals("Soglia incerta", Stato(false, Principale_RT_Soglia.Stato.NON_VERIFICABILE, DaSistemare.NIENTE).testo());
        assertEquals("A posto", Stato(false, Principale_RT_Soglia.Stato.SUPERATA, DaSistemare.NIENTE).testo());
    }

    @Test
    void dopoUnCalcoloRestaLAnnoDiPrimaAltrimentiLUltimoChiuso() {
        List<String> anni = List.of("2023", "2024", "2025", "2026");
        assertEquals("2023", AnnoDaMostrare(anni, "2023", 2026));
        assertEquals("2025", AnnoDaMostrare(anni, null, 2026));
        assertEquals("2025", AnnoDaMostrare(anni, "2019", 2026));
        assertEquals("2026", AnnoDaMostrare(List.of("2026"), null, 2026));
        assertNull(AnnoDaMostrare(List.of(), "2025", 2026));
    }

    @Test
    void iMovimentiDellaMonetaDalPiuRecenteFinoAllAnno() {
        Map<String, String[]> m = new TreeMap<>();
        for (String[] x : new String[][] {{"1", "BTC", "", "Uno"}, {"2", "", "BTC", "Due"}, {"3", "ETH", "", "Uno"}, {"4", "BTC", "", "Uno"}}) {
            String[] v = new String[Importazioni.ColonneTabella];
            Arrays.fill(v, "");
            v[0] = x[0];
            v[8] = x[1];
            v[11] = x[2];
            v[3] = x[3];
            m.put(x[0], v);
        }
        TreeMap<String, List<String>> ids = new TreeMap<>(Map.of("2024", List.of("1", "2", "sparito"), "2025", List.of("3", "4"), "2026", List.of("1")));
        assertEquals(List.of("4", "2", "1"), DellaMoneta(ids, "2025", "BTC", "Globale", m::get, null));
        assertEquals(List.of("4", "1"), DellaMoneta(ids, "2025", "BTC", "Uno", m::get, v -> v[3]), "con il LiFo per gruppo solo i movimenti del gruppo");
    }

    @Test
    void ilPrezzoDiUnTokenPiccoloNonDiventaZero() {
        assertEquals("74.600,00 €", Prezzo(PrezzoUnitario(new BigDecimal("11190"), new BigDecimal("0.15"))));
        assertEquals("0,00001234 €", Prezzo(new BigDecimal("0.0000123400")));
        assertEquals("-", Prezzo(PrezzoUnitario(BigDecimal.ZERO, BigDecimal.TEN)));
        assertEquals("-", Prezzo(PrezzoUnitario(BigDecimal.TEN, BigDecimal.ZERO)));
    }

    @Test
    void laNotaDellaSogliaSiDivideInTitoloERighe() {
        String[] t = TestoSoglia("Soglia 51.645,69 euro non superata\n(massimo 10.824,00 euro il 12/05/2022)\nMinusvalenza non riportata in RT");
        assertEquals("Soglia 51.645,69 euro non superata", t[0]);
        assertEquals("Massimo 10.824,00 euro il 12/05/2022\nMinusvalenza non riportata in RT", t[1]);
        assertEquals("Mancano i prezzi di 1 token", TestoSoglia("Soglia non verificabile\nmancano i prezzi di 1 token\n(pulsante Prezzi del 1° gennaio)")[1]);
        assertEquals("", TestoSoglia("Una riga sola")[1]);
    }
}
