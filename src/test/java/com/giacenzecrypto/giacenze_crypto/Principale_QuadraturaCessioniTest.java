package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Quadratura per cessione (18/12/2026), con valori fatti a mano. Difendono:
 * <ul>
 *   <li>i tre controlli (quantità, costo, guadagno), ognuno da solo: una cessione che sbaglia una cosa sola risulta «non quadra» per
 *       quel controllo e per nessun altro;</li>
 *   <li>cosa è «non verificabile» e non «non quadra»: un lotto mancante, nessun dato dei lotti, un valore che non è un numero;</li>
 *   <li>quali movimenti sono una cessione: solo plusvalenza calcolata e una cripto in uscita (mai una uscita FIAT né un movimento senza "S");</li>
 *   <li>che la quantità si legga anche in notazione scientifica, come la scrive {@code BigDecimal} per i valori piccoli (bug M7);</li>
 *   <li>la riga del foglio Excel e i conteggi.</li>
 * </ul>
 */
class Principale_QuadraturaCessioniTest {

    /** Una vendita di {@code qta} di {@code moneta} per {@code corr} euro, con costo {@code costo} e plusvalenza {@code plus}. */
    private static String[] vendita(String id, String moneta, String qta, String corr, String costo, String plus) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = id;
        v[1] = "2025-03-10 10:00";
        v[3] = "Exchange A";
        v[5] = "SCAMBIO CRYPTO";
        v[8] = moneta;
        v[9] = "Crypto";
        v[10] = "-" + qta;
        v[11] = "EUR";
        v[12] = "FIAT";
        v[15] = corr;
        v[16] = costo;
        v[19] = plus;
        v[33] = "S";
        return v;
    }

    /** I lotti usciti: ogni elemento è {moneta, quantità, costo, ID del lotto}. */
    private static ArrayDeque<String[]> lotti(String[]... l) {
        return new ArrayDeque<>(List.of(l));
    }

    private static String[] lotto(String moneta, String qta, String costo, String idLotto) {
        return new String[]{moneta, qta, costo, idLotto};
    }

    @Test
    void unaCessioneCoerenteQuadra() {
        //Venduti 2 BTC a 100 euro: due lotti da 1 BTC a 30 e 20 euro, costo 50, guadagno 50
        Principale_QuadraturaCessioni.Riga r = Principale_QuadraturaCessioni.Controlla(
                vendita("A1", "BTC", "2", "100", "50", "50"), lotti(lotto("BTC", "1", "30", "L1"), lotto("BTC", "1", "20", "L2")));
        assertEquals(Principale_QuadraturaCessioni.Stato.QUADRA, r.stato);
        assertFalse(r.qtaKo || r.costoKo || r.guadagnoKo);
        assertEquals(0, new BigDecimal("2").compareTo(r.qtaLotti));
        assertEquals(0, new BigDecimal("50").compareTo(r.costoLotti));
        assertEquals(2, r.lotti);
    }

    @Test
    void laQuantitaSbagliataFallisceSoloIlControlloDellaQuantita() {
        //Venduti 2 BTC ma i lotti usciti sono 1,5: costo e guadagno sono coerenti fra loro
        Principale_QuadraturaCessioni.Riga r = Principale_QuadraturaCessioni.Controlla(
                vendita("A2", "BTC", "2", "100", "50", "50"), lotti(lotto("BTC", "1.5", "50", "L1")));
        assertEquals(Principale_QuadraturaCessioni.Stato.NON_QUADRA, r.stato);
        assertTrue(r.qtaKo);
        assertFalse(r.costoKo);
        assertFalse(r.guadagnoKo);
        assertTrue(r.dettaglio.contains("quantità venduta è 2"), r.dettaglio);
    }

    @Test
    void ilCostoSbagliatoFallisceIlCostoEIlGuadagnoSeLaPlusvalenzaNonLoSegue() {
        //Costo registrato 60 ma i lotti costano 50: la plusvalenza (50) segue il costo dei lotti, non quello registrato
        Principale_QuadraturaCessioni.Riga r = Principale_QuadraturaCessioni.Controlla(
                vendita("A3", "BTC", "2", "100", "60", "50"), lotti(lotto("BTC", "2", "50", "L1")));
        assertEquals(Principale_QuadraturaCessioni.Stato.NON_QUADRA, r.stato);
        assertFalse(r.qtaKo);
        assertTrue(r.costoKo);
        assertTrue(r.guadagnoKo, "100 - 60 = 40, la plusvalenza registrata è 50");
    }

    @Test
    void ilGuadagnoSbagliatoFallisceSoloIlGuadagno() {
        //Costo e quantità coincidono con i lotti, ma la plusvalenza non è corrispettivo meno costo
        Principale_QuadraturaCessioni.Riga r = Principale_QuadraturaCessioni.Controlla(
                vendita("A4", "BTC", "2", "100", "50", "49"), lotti(lotto("BTC", "2", "50", "L1")));
        assertEquals(Principale_QuadraturaCessioni.Stato.NON_QUADRA, r.stato);
        assertFalse(r.qtaKo);
        assertFalse(r.costoKo);
        assertTrue(r.guadagnoKo);
    }

    @Test
    void unCentesimoDiArrotondamentoNonFaFallire() {
        //Ogni valore è arrotondato al centesimo: 33,33 - 20,01 = 13,32 contro 13,33 registrato
        Principale_QuadraturaCessioni.Riga r = Principale_QuadraturaCessioni.Controlla(
                vendita("A5", "BTC", "1", "33.33", "20.01", "13.33"), lotti(lotto("BTC", "1", "20.0066", "L1")));
        assertEquals(Principale_QuadraturaCessioni.Stato.QUADRA, r.stato, r.dettaglio);
        //Due centesimi sono già una differenza
        Principale_QuadraturaCessioni.Riga r2 = Principale_QuadraturaCessioni.Controlla(
                vendita("A5b", "BTC", "1", "33.33", "20.01", "13.35"), lotti(lotto("BTC", "1", "20.01", "L1")));
        assertEquals(Principale_QuadraturaCessioni.Stato.NON_QUADRA, r2.stato);
    }

    @Test
    void unLottoMancanteONessunDatoNonSonoUnErrore() {
        //Il motore, senza carico sufficiente, aggiunge un lotto senza ID e con costo zero
        Principale_QuadraturaCessioni.Riga mancante = Principale_QuadraturaCessioni.Controlla(
                vendita("B1", "BTC", "2", "100", "30", "70"), lotti(lotto("BTC", "1", "30", "L1"), lotto("BTC", "1", "0", "")));
        assertEquals(Principale_QuadraturaCessioni.Stato.NON_VERIFICABILE, mancante.stato);
        assertFalse(mancante.qtaKo || mancante.costoKo || mancante.guadagnoKo);
        assertTrue(mancante.dettaglio.contains("non ha un lotto"));

        assertEquals(Principale_QuadraturaCessioni.Stato.NON_VERIFICABILE,
                Principale_QuadraturaCessioni.Controlla(vendita("B2", "BTC", "2", "100", "50", "50"), null).stato);
        assertEquals(Principale_QuadraturaCessioni.Stato.NON_VERIFICABILE,
                Principale_QuadraturaCessioni.Controlla(vendita("B3", "BTC", "2", "100", "50", "50"), new ArrayDeque<>()).stato);
    }

    @Test
    void unaQuantitaZeroSenzaLottiQuadra() {
        //Un prelievo di quantità zero con "S" non toglie niente dalla pila: nessun lotto è la risposta giusta
        Principale_QuadraturaCessioni.Riga r = Principale_QuadraturaCessioni.Controlla(
                vendita("B4", "USDC", "0", "0", "0.00", "0.00"), new ArrayDeque<>());
        assertEquals(Principale_QuadraturaCessioni.Stato.QUADRA, r.stato, r.dettaglio);
        //Ma senza nessun dato dei lotti (null) resta non verificabile, e una quantità vera senza lotti anche
        assertEquals(Principale_QuadraturaCessioni.Stato.NON_VERIFICABILE,
                Principale_QuadraturaCessioni.Controlla(vendita("B5", "USDC", "0", "0", "0.00", "0.00"), null).stato);
        assertEquals(Principale_QuadraturaCessioni.Stato.NON_VERIFICABILE,
                Principale_QuadraturaCessioni.Controlla(vendita("B6", "USDC", "3", "3", "2.00", "1.00"), new ArrayDeque<>()).stato);
    }

    @Test
    void unValoreCheNonEUnNumeroNonEUnaCessioneChePuoQuadrare() {
        Principale_QuadraturaCessioni.Riga r = Principale_QuadraturaCessioni.Controlla(
                vendita("C1", "BTC", "2", "100", "50", "abc"), lotti(lotto("BTC", "2", "50", "L1")));
        assertEquals(Principale_QuadraturaCessioni.Stato.NON_VERIFICABILE, r.stato);
        assertTrue(r.dettaglio.contains("non è un numero"));
    }

    @Test
    void laQuantitaPiccolaInNotazioneScientificaSiLeggeComeUnNumero() {
        //BigDecimal.toString() scrive 0,0000000025 come 2.5E-9 (bug M7): non deve risultare illeggibile né uguale a 25
        Principale_QuadraturaCessioni.Riga r = Principale_QuadraturaCessioni.Controlla(
                vendita("D1", "SHIB", "2.5E-9", "0.01", "0.01", "0.00"), lotti(lotto("SHIB", "2.5E-9", "0.01", "L1")));
        assertEquals(Principale_QuadraturaCessioni.Stato.QUADRA, r.stato, r.dettaglio);
        assertEquals(0, new BigDecimal("2.5E-9").compareTo(r.qtaVenduta));
    }

    @Test
    void ilCostoVuotoVaDazeroEQuadraSeIlLottoNonHaCosto() {
        //Reward senza costo: v[16] vuoto vale zero, come nel resto del programma
        Principale_QuadraturaCessioni.Riga r = Principale_QuadraturaCessioni.Controlla(
                vendita("E1", "ABC", "10", "5", "", "5"), lotti(lotto("ABC", "10", "0", "L1")));
        assertEquals(Principale_QuadraturaCessioni.Stato.QUADRA, r.stato, r.dettaglio);
    }

    @Test
    void soloLeCessioniConPlusvalenzaCalcolataEUnaCriptoInUscitaSiControllano() {
        String[] ok = vendita("F1", "BTC", "1", "10", "5", "5");
        String[] senzaS = vendita("F2", "BTC", "1", "10", "5", "5");
        senzaS[33] = "N";
        String[] uscitaFiat = vendita("F3", "EUR", "10", "10", "", "0");
        uscitaFiat[9] = "FIAT";
        String[] senzaUscita = vendita("F4", "", "1", "10", "5", "5");
        String[] corto = new String[10];
        assertTrue(Principale_QuadraturaCessioni.Cessione(ok));
        assertFalse(Principale_QuadraturaCessioni.Cessione(senzaS));
        assertFalse(Principale_QuadraturaCessioni.Cessione(uscitaFiat));
        assertFalse(Principale_QuadraturaCessioni.Cessione(senzaUscita));
        assertFalse(Principale_QuadraturaCessioni.Cessione(corto));
        assertFalse(Principale_QuadraturaCessioni.Cessione(null));
    }

    @Test
    void iConteggiEIlTestoDeiControlli() {
        Map<String, ArrayDeque<String[]>> usciti = Map.of(
                "G1", lotti(lotto("BTC", "2", "50", "L1")),
                "G2", lotti(lotto("BTC", "1.5", "50", "L1")),
                "G3", lotti(lotto("BTC", "1", "50", "")));
        List<String[]> movimenti = List.of(
                vendita("G1", "BTC", "2", "100", "50", "50"),
                vendita("G2", "BTC", "2", "100", "50", "50"),
                vendita("G3", "BTC", "2", "100", "50", "50"),
                vendita("G4", "BTC", "2", "100", "50", "50"));
        Principale_QuadraturaCessioni.Esito e = Principale_QuadraturaCessioni.Calcola(movimenti, usciti::get);
        assertEquals(4, e.totale());
        assertEquals(1, e.quadrano);
        assertEquals(1, e.nonQuadrano);
        assertEquals(2, e.nonVerificabili, "G3 ha un lotto mancante, G4 nessun dato dei lotti");
        assertEquals(1, e.qtaKo);
        assertEquals(0, e.costoKo);
        assertEquals(0, e.guadagnoKo);
        assertEquals(0, new BigDecimal("200").compareTo(e.plusvalenza));
        List<String> testo = e.TestoControlli();
        assertTrue(testo.get(0).contains("Cessioni controllate: 4. Quadrano: 1. Non quadrano: 1. Non verificabili: 2."), testo.get(0));
        assertTrue(testo.stream().noneMatch(s -> s.contains(";")), "niente punto e virgola nei testi per l'utente");
        for (Principale_QuadraturaCessioni.Riga r : e.righe) {
            assertEquals(Principale_QuadraturaCessioni.COLONNE.length, r.RigaExcel().length, "ogni colonna ha il suo titolo");
        }
    }

    @Test
    void laRigaDelFoglioPortaIDatiNellOrdineDelleColonne() {
        Principale_QuadraturaCessioni.Riga r = Principale_QuadraturaCessioni.Controlla(
                vendita("H1", "BTC", "2", "100", "50", "50"), lotti(lotto("BTC", "2", "50", "L1")));
        Object[] x = r.RigaExcel();
        assertEquals("2025-03-10 10:00", x[0]);
        assertEquals("SCAMBIO CRYPTO", x[1]);
        assertEquals("Exchange A", x[3]);
        assertEquals("BTC", x[4]);
        assertEquals(1, x[7]);
        assertEquals("Quadra", x[12]);
        assertEquals("H1", x[14]);
    }

    @Test
    void unaListaVuotaNonHaCessioni() {
        Principale_QuadraturaCessioni.Esito e = Principale_QuadraturaCessioni.Calcola(List.of(), id -> null);
        assertTrue(e.vuoto());
        assertEquals(0, e.totale());
    }
}
