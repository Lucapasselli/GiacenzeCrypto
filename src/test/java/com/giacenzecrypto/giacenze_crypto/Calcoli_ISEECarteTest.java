package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Le carte prepagate in euro senza IBAN nel Quadro FC2 ({@link Calcoli_ISEE#aggiungiCarte}): un rapporto 99 a parte con
 * il saldo al 31/12 ricostruito dalle righe o scritto a mano. Dati inventati.
 */
class Calcoli_ISEECarteTest {

    private static final String CHIAVE = Calcoli_ISEE.chiaveCarta(Calcoli_ISEE.ID_CARTA_CRYPTOCOM);

    private static Calcoli_ISEE.Carta carta(String gruppo, Object... giornoImporto) {
        Map<LocalDate, BigDecimal> v = new TreeMap<>();
        for (int i = 0; i < giornoImporto.length; i += 2) {
            v.merge(LocalDate.parse((String) giornoImporto[i]), new BigDecimal((String) giornoImporto[i + 1]), BigDecimal::add);
        }
        return new Calcoli_ISEE.Carta(Calcoli_ISEE.ID_CARTA_CRYPTOCOM, Calcoli_ISEE.NOME_CARTA_CRYPTOCOM, gruppo, v, 0);
    }

    private static Calcoli_ISEE.Risultato vuoto(int anno) {
        return Calcoli_ISEE.calcola(anno, List.of(), v -> v[3], Map.of(), g -> List.of(),
                Calcoli_ISEE.SENZA_LIQUIDITA, null, g -> g);
    }

    private static Calcoli_ISEE.Risultato conCarta(int anno, Calcoli_ISEE.Carta c, Map<String, Calcoli_ISEE.DatiUtente> dati,
            Map<String, BigDecimal> manuali) {
        Calcoli_ISEE.Risultato ris = vuoto(anno);
        Calcoli_ISEE.aggiungiCarte(ris, List.of(c), dati::get, manuali);
        return ris;
    }

    private static void assertNumero(String atteso, BigDecimal reale) {
        assertNotNull(reale, "valore assente");
        assertEquals(0, new BigDecimal(atteso).compareTo(reale), "atteso " + atteso + " ma è " + reale.toPlainString());
    }

    private static boolean haNota(Calcoli_ISEE.Rapporto r, String pezzo) {
        return r.note.stream().anyMatch(n -> n.contains(pezzo));
    }

    @Test
    void saldoRicostruitoRapporto99SenzaGruppoEMediaInEuro() {
        // aperta nel 2024: ricarica 200, spesa 50, poi pagamento prima della ricarica nello stesso giorno
        Calcoli_ISEE.Carta c = carta("Wallet 05",
                "2024-03-01", "200", "2024-03-10", "-50", "2024-07-01", "-180", "2024-07-01", "100");
        Calcoli_ISEE.Risultato ris = conCarta(2024, c, Map.of(), Map.of());

        assertEquals(1, ris.rapporti.size());
        Calcoli_ISEE.Rapporto r = ris.rapporti.get(0);
        assertTrue(r.diCarta());
        assertEquals(CHIAVE, r.chiave);
        assertEquals(Calcoli_ISEE.TIPO_ALTRI_STRUMENTI, r.tipo);
        assertEquals(Calcoli_ISEE.OPERATORE_END, r.operatore);
        assertEquals(Calcoli_ISEE.NOME_CARTA_CRYPTOCOM, r.identificativo);
        assertEquals(Calcoli_ISEE.NOME_CARTA_CRYPTOCOM, Calcoli_ISEE.nome(r));
        assertNumero("70", r.valore);
        assertNumero("70", r.valoreCalcolato);
        assertNull(r.valoreManuale);
        assertEquals(LocalDate.of(2024, 3, 1), r.dataInizio);
        assertNull(r.dataFine);
        assertTrue(haNota(r, "operatore END"));
        assertTrue(haNota(r, "numero della carta"));
        // il -30 dentro la giornata del 1/7 non è un saldo di fine giornata
        assertFalse(haNota(r, "sotto zero"));
        assertNull(r.giacenzaMedia, "la media si calcola solo a richiesta, come per gli altri 99");

        Calcoli_ISEE.calcolaMediaGiornaliera(ris, (m, q, g) -> {
            throw new AssertionError("la carta è in euro: nessun prezzo");
        });
        // 1-9/3: 9 giorni a 200, 10/3-30/6: 113 giorni a 150, 1/7-31/12: 184 giorni a 70
        BigDecimal atteso = new BigDecimal(9 * 200 + 113 * 150 + 184 * 70).divide(new BigDecimal("365"), 8, java.math.RoundingMode.HALF_UP);
        assertNumero(atteso.toPlainString(), r.giacenzaMedia);
        assertFalse(r.mediaIncompleta);
        assertTrue(Calcoli_ISEE.giorniConGiacenza(ris).isEmpty());
    }

    @Test
    void ilSaldoScrittoAManoPrevaleELaDifferenzaFaUnaNota() {
        Calcoli_ISEE.Carta c = carta("", "2023-05-01", "500", "2024-02-01", "-100");
        Calcoli_ISEE.Risultato ris = conCarta(2024, c, Map.of(), Map.of(CHIAVE, new BigDecimal("60.00")));

        Calcoli_ISEE.Rapporto r = ris.rapporti.get(0);
        assertNumero("60", r.valore);
        assertNumero("400", r.valoreCalcolato);
        assertTrue(haNota(r, "scritto a mano: 60.00 EUR"));
        assertNull(r.dataInizio, "aperta prima dell'anno");

        // uguale a quello ricostruito: nessuna nota
        r = conCarta(2024, c, Map.of(), Map.of(CHIAVE, new BigDecimal("400"))).rapporti.get(0);
        assertFalse(haNota(r, "scritto a mano"));
    }

    @Test
    void saldoDiFineGiornataNegativo_movimentiMancanti() {
        Calcoli_ISEE.Carta c = carta("", "2024-01-10", "100", "2024-02-01", "-150", "2024-03-01", "80");
        Calcoli_ISEE.Rapporto r = conCarta(2024, c, Map.of(), Map.of()).rapporti.get(0);
        assertNumero("30", r.valore);
        assertTrue(haNota(r, "sotto zero a fine giornata il 01/02/2024"));

        Calcoli_ISEE.Carta negativa = carta("", "2024-01-10", "100", "2024-12-01", "-130");
        Calcoli_ISEE.Risultato ris = conCarta(2024, negativa, Map.of(), Map.of());
        r = ris.rapporti.get(0);
        assertNumero("0", r.valore);
        assertTrue(haNota(r, "negativo al 31/12"));
    }

    @Test
    void quandoLaCartaNonCompare() {
        Calcoli_ISEE.Carta c = carta("", "2022-01-10", "100", "2022-06-01", "-100");
        // vuota da prima dell'anno
        assertTrue(conCarta(2024, c, Map.of(), Map.of()).rapporti.isEmpty());
        // non c'era ancora
        assertTrue(conCarta(2021, c, Map.of(), Map.of()).rapporti.isEmpty());
        // nell'anno dei movimenti c'è, col saldo a zero e la nota
        Calcoli_ISEE.Rapporto r = conCarta(2022, c, Map.of(), Map.of()).rapporti.get(0);
        assertNumero("0", r.valore);
        assertTrue(haNota(r, "saldo a zero dal 01/06/2022"));
        // chiusa l'anno prima, con un saldo residuo nei dati: resta, e lo dice
        Calcoli_ISEE.Carta residua = carta("", "2022-01-10", "100");
        Calcoli_ISEE.DatiUtente d = new Calcoli_ISEE.DatiUtente();
        d.chiusura = LocalDate.of(2023, 3, 1);
        assertTrue(conCarta(2024, c, Map.of(CHIAVE, d), Map.of()).rapporti.isEmpty());
        r = conCarta(2023, residua, Map.of(CHIAVE, d), Map.of()).rapporti.get(0);
        assertEquals(LocalDate.of(2023, 3, 1), r.dataFine);
        assertTrue(haNota(r, "carta chiusa il 01/03/2023"));
    }

    @Test
    void datiDellUtenteEOrdineDopoIlGruppo() {
        List<String[]> movimenti = new ArrayList<>();
        String[] m = new String[Importazioni.ColonneTabella];
        java.util.Arrays.fill(m, "");
        m[0] = "202402011000_TEST_001_001_DC";
        m[1] = "2024-02-01 10:00";
        m[3] = "Wallet 05";
        m[11] = "BTC";
        m[12] = "Crypto";
        m[13] = "0.5";
        movimenti.add(m);
        Map<String, List<String[]>> foto = new HashMap<>();
        String[] f = new String[17];
        java.util.Arrays.fill(f, "");
        f[7] = "BTC";
        f[8] = "0.5";
        f[10] = "20000";
        foto.put("Wallet 05", new ArrayList<>(List.<String[]>of(f)));
        String[] m2 = m.clone();
        m2[0] = "202402011000_TEST_002_001_DC";
        m2[3] = "Wallet 09";
        movimenti.add(m2);
        Calcoli_ISEE.Risultato ris = Calcoli_ISEE.calcola(2024, movimenti, v -> v[3], foto, g -> List.of(),
                Calcoli_ISEE.SENZA_LIQUIDITA, null, g -> g);
        Calcoli_ISEE.DatiUtente d = new Calcoli_ISEE.DatiUtente();
        d.identificativo = "1234";
        d.operatore = "ezz999";
        Calcoli_ISEE.aggiungiCarte(ris, List.of(carta("Wallet 05", "2024-03-01", "40")), Map.of(CHIAVE, d)::get, null);

        assertEquals(3, ris.rapporti.size());
        assertEquals("Wallet 05", ris.rapporti.get(0).gruppo);
        assertTrue(ris.rapporti.get(1).diCarta(), "la carta viene dopo i rapporti del suo gruppo");
        assertEquals("Wallet 09", ris.rapporti.get(2).gruppo);
        Calcoli_ISEE.Rapporto r = ris.rapporti.get(1);
        assertEquals("EZZ999", r.operatore);
        assertEquals(Calcoli_ISEE.NOME_CARTA_CRYPTOCOM + " - 1234", r.identificativo);
        assertFalse(haNota(r, "operatore END"));
        assertFalse(haNota(r, "numero della carta"));
    }

    @Test
    void importoScrittoDallUtente() {
        assertNull(GUI_ModificaRapportoISEE.LeggiImporto("  "));
        assertNumero("1234.56", GUI_ModificaRapportoISEE.LeggiImporto("1.234,56"));
        assertNumero("1234.56", GUI_ModificaRapportoISEE.LeggiImporto("1234.56"));
        assertNumero("12.5", GUI_ModificaRapportoISEE.LeggiImporto("12,5"));
        assertThrows(NumberFormatException.class, () -> GUI_ModificaRapportoISEE.LeggiImporto("dodici"));
    }
}
