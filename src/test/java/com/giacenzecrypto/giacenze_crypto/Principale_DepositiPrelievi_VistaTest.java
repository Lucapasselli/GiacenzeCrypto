package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * I testi, i conteggi e le controparti probabili della scheda <i>Classificazione Depositi/Prelievi</i>
 * ({@link Principale_DepositiPrelievi_Vista}). Dati inventati.
 */
class Principale_DepositiPrelievi_VistaTest {

    private static final BigDecimal ESCURSIONE = new BigDecimal("30");

    /** @param quando {@code aaaa-MM-gg HH:mm}; la quantità ha il segno del verso */
    private static String[] movimento(String quando, String wallet, String categoria, String moneta, String qta, String euro) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = quando.replaceAll("[^0-9]", "") + "00_" + wallet + "_1_1_" + categoria;
        v[1] = quando;
        v[3] = wallet;
        v[4] = "Principale";
        boolean prelievo = categoria.startsWith("P");
        v[prelievo ? 8 : 11] = moneta;
        v[prelievo ? 10 : 13] = qta;
        v[15] = euro;
        return v;
    }

    private static Map<String, List<String>> cerca(String[]... movimenti) {
        return Principale_DepositiPrelievi_Vista.Controparti(List.of(movimenti), List.of(movimenti), ESCURSIONE, () -> false);
    }

    @Test
    void testi_inItaliano() {
        assertEquals("12/03/2025 14:02:31", Principale_DepositiPrelievi_Vista.DataItaliana("2025-03-12 14:02:31"));
        assertEquals("senza data", Principale_DepositiPrelievi_Vista.DataItaliana("senza data"));
        assertEquals("", Principale_DepositiPrelievi_Vista.DataItaliana(null));
        assertEquals("Binance", Principale_DepositiPrelievi_Vista.WalletCorto("Binance"));
        String indirizzo = "0x" + "1".repeat(36) + "abcd";
        assertEquals("0x1111…abcd (ETH)", Principale_DepositiPrelievi_Vista.WalletCorto(indirizzo + " (ETH)"));
        assertEquals("-0,25 BTC", Principale_DepositiPrelievi_Vista.Quantita(movimento("2025-03-12 14:02", "Binance", "PC", "BTC", "-0.2500", "1")));
        assertEquals("0,000000015 BTC", Principale_DepositiPrelievi_Vista.Quantita(movimento("2025-03-12 14:02", "Binance", "DC", "BTC", "1.5E-8", "1")));
    }

    @Test
    void tipo_vieneDallaCategoria_ancheDopoLaClassificazione() {
        String prelievo = movimento("2025-03-12 14:02", "Binance", "PC", "BTC", "-1", "1")[0];
        assertEquals("Prelievo", Principale_DepositiPrelievi_Vista.Tipo(prelievo, "TRASFERIMENTO TRA WALLET"));
        assertEquals("Prelievo NFT", Principale_DepositiPrelievi_Vista.Tipo(prelievo, "PRELIEVO NFT"));
        assertEquals("Deposito FIAT", Principale_DepositiPrelievi_Vista.Tipo(movimento("2025-03-12 14:02", "Kraken", "DF", "EUR", "10", "10")[0], "DEPOSITO FIAT"));
    }

    @Test
    void classificazione_senzaCodiceESenzaParentesi() {
        assertEquals("Trasferimento tra wallet di proprietà",
                Principale_DepositiPrelievi_Vista.Classificazione("PTW - TRASFERIMENTO TRA WALLET DI PROPRIETÀ (non genera plusvalenza)"));
        assertEquals("", Principale_DepositiPrelievi_Vista.Classificazione(null));
        assertEquals("(solo parentesi)", Principale_DepositiPrelievi_Vista.Classificazione("(solo parentesi)"), "mai un testo vuoto per un movimento classificato");
    }

    @Test
    void valore_zeroNonPrezzatoSiDice() {
        assertEquals("1.428,00 €", Principale_DepositiPrelievi_Vista.Valore("1428", ""));
        assertEquals("senza prezzo", Principale_DepositiPrelievi_Vista.Valore("0.00", "NO"));
        assertEquals("senza prezzo", Principale_DepositiPrelievi_Vista.Valore("", null));
        assertEquals("0,00 €", Principale_DepositiPrelievi_Vista.Valore("0.00", "SI"), "uno zero confermato è un prezzo");
    }

    @Test
    void distanzaEScarto() {
        String[] a = movimento("2025-03-12 14:02", "Binance", "PC", "BTC", "-1", "200");
        assertEquals("7 minuti dopo", Principale_DepositiPrelievi_Vista.Distanza(a, movimento("2025-03-12 14:09", "Ledger", "DC", "BTC", "1", "199")));
        assertEquals("2 ore e 1 minuto prima", Principale_DepositiPrelievi_Vista.Distanza(a, movimento("2025-03-12 12:01", "Ledger", "DC", "BTC", "1", "199")));
        assertEquals("1 giorno dopo", Principale_DepositiPrelievi_Vista.Distanza(a, movimento("2025-03-13 15:00", "Ledger", "DC", "BTC", "1", "199")));
        assertEquals("nello stesso minuto", Principale_DepositiPrelievi_Vista.Distanza(a, a));
        assertEquals("scarto di valore 0,50%", Principale_DepositiPrelievi_Vista.Scarto(a, movimento("2025-03-12 14:09", "Ledger", "DC", "BTC", "1", "199")));
        assertEquals("stesso valore", Principale_DepositiPrelievi_Vista.Scarto(a, a));
        assertEquals("", Principale_DepositiPrelievi_Vista.Scarto(a, movimento("2025-03-12 14:09", "Ledger", "DC", "BTC", "1", "0")), "senza prezzo non c'è uno scarto");
    }

    @Test
    void conteggi_senzaFiatESenzaQuantitaZero() {
        Principale_DepositiPrelievi_Vista.Conteggi c = new Principale_DepositiPrelievi_Vista.Conteggi();
        assertEquals("Nessun deposito o prelievo", c.testoFatti());
        assertEquals("", c.testoResto());
        String[] fatto = movimento("2025-03-12 14:02", "Binance", "PC", "BTC", "-1", "100");
        fatto[18] = "PCO - CASHOUT O SIMILARE";
        c.Aggiungi(fatto);
        assertEquals("Niente da classificare", c.testoResto());
        c.Aggiungi(movimento("2025-03-12 14:02", "Binance", "DC", "BTC", "1", "1200.5"));
        c.Aggiungi(movimento("2025-03-12 14:02", "Kraken", "DF", "EUR", "10", "10"));
        c.Aggiungi(movimento("2025-03-12 14:02", "Binance", "DC", "TRUFFA", "0", "0"));
        c.Aggiungi(movimento("2025-03-12 14:02", "Binance", "DC", "TRUFFA", "", "0"));
        assertEquals("Classificati 1 di 2", c.testoFatti());
        assertEquals("1 da classificare, per 1.200,50 €", c.testoResto());
    }

    @Test
    void totaliDiPiuRighe() {
        var t = Principale_DepositiPrelievi_Vista.Totali(List.of(movimento("2025-03-12 14:02", "Binance", "PC", "BTC", "-1", "100"),
                movimento("2025-03-12 14:02", "Kraken", "DC", "ETH", "1", "50.5"), movimento("2025-03-12 14:02", "Kraken", "PC", "ETH", "-1", "")));
        assertEquals(2, t.prelievi());
        assertEquals(1, t.depositi());
        assertEquals(3, t.quanti());
        assertEquals(0, new BigDecimal("150.5").compareTo(t.valore()));
    }

    @Test
    void collegati_senzaIlMovimentoStessoESenzaQuelliCheNonCiSonoPiu() {
        String[] a = movimento("2025-03-12 14:02", "Binance", "PC", "BTC", "-1", "100"), b = movimento("2025-03-12 14:09", "Ledger", "DC", "BTC", "1", "100");
        Map<String, String[]> mappa = new LinkedHashMap<>();
        mappa.put(a[0], a);
        mappa.put(b[0], b);
        a[20] = a[0] + "," + b[0] + ", " + b[0] + ",ID_SPARITO,";
        List<String[]> l = Principale_DepositiPrelievi_Vista.Collegati(a, mappa);
        assertEquals(1, l.size());
        assertEquals(b[0], l.get(0)[0]);
        b[20] = null;
        assertTrue(Principale_DepositiPrelievi_Vista.Collegati(b, mappa).isEmpty());
    }

    @Test
    void controparti_reciproche_soloConWalletDiversoStessaMonetaE24Ore() {
        String[] uscita = movimento("2025-03-12 14:02", "Binance", "PC", "BTC", "-0.25", "19855");
        String[] entrata = movimento("2025-03-12 14:09", "Ledger", "DC", "BTC", "0.2499", "19847");
        Map<String, List<String>> m = cerca(uscita, entrata, movimento("2025-03-12 14:10", "Binance", "DC", "BTC", "0.2499", "19847"),
                movimento("2025-03-12 14:10", "Ledger", "DC", "ETH", "0.2499", "19847"),
                movimento("2025-03-13 14:02", "Kraken", "DC", "BTC", "0.2499", "19847"));
        assertEquals(List.of(entrata[0]), m.get(uscita[0]), "stesso wallet, altra moneta e 24 ore esatte restano fuori: " + m);
        assertEquals(List.of(uscita[0]), m.get(entrata[0]));
    }

    @Test
    void controparti_ilRicevutoNonSuperaLUscitoENonScendeOltreLEscursione() {
        String[] uscita = movimento("2025-03-12 14:02", "Binance", "PC", "BTC", "-1", "100");
        assertTrue(cerca(uscita, movimento("2025-03-12 14:09", "Ledger", "DC", "BTC", "1.01", "101")).isEmpty(), "ricevuto l'1% in più");
        assertTrue(cerca(uscita, movimento("2025-03-12 14:09", "Ledger", "DC", "BTC", "0.69", "69")).isEmpty(), "ricevuto il 31% in meno");
        assertFalse(cerca(uscita, movimento("2025-03-12 14:09", "Ledger", "DC", "BTC", "0.99", "99")).isEmpty());
    }

    @Test
    void controparti_quelloGiaClassificatoNonSiPropone() {
        String[] uscita = movimento("2025-03-12 14:02", "Binance", "PC", "BTC", "-1", "100");
        String[] entrata = movimento("2025-03-12 14:09", "Ledger", "DC", "BTC", "1", "100");
        entrata[18] = "DAI - REWARD";
        assertNull(cerca(uscita, entrata).get(uscita[0]));
        entrata[18] = "";
        entrata[22] = "AU";
        assertNull(cerca(uscita, entrata).get(uscita[0]), "una riga creata da una classificazione");
    }

    @Test
    void controparti_fiatConFiat_eUnaRigaIlleggibileNonFermaLaRicerca() {
        String[] uscita = movimento("2025-03-12 14:02", "Kraken", "PF", "EUR", "-500", "500");
        String[] entrata = movimento("2025-03-12 15:02", "Bitpanda", "DF", "EUR", "500", "500");
        Map<String, List<String>> m = cerca(uscita, entrata, movimento("2025-03-12 15:02", "Ledger", "DC", "EUR", "500", "500"),
                movimento("2025-03-12 15:02", "Ledger", "DF", "EUR", "", ""), movimento("2025-03-12 15:02", "Ledger", "DF", "EUR", "abc", ""));
        assertEquals(List.of(entrata[0]), m.get(uscita[0]), "una cripto col nome EUR non è la controparte di un FIAT: " + m);
        assertEquals(2, m.size());
    }

    @Test
    void controparti_calcoloSuperato() {
        String[] uscita = movimento("2025-03-12 14:02", "Binance", "PC", "BTC", "-1", "100");
        assertNull(Principale_DepositiPrelievi_Vista.Controparti(List.<String[]>of(uscita), List.<String[]>of(uscita), ESCURSIONE, () -> true));
    }
}
