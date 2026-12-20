package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

/**
 * Test di {@link OKX_SpeseCarta}: lettura del testo dell'estratto conto della carta OKX (colonne attaccate come le estrae
 * OpenPDF) e abbinamento delle spese alle gambe del wallet della carta su X Layer. Esercenti, identificativi, importi e wallet
 * sono inventati.
 */
public class OKX_SpeseCartaTest {

    private static final String WALLET = "0xabc0000000000000000000000000000000000001";
    private static final String NOME = WALLET + " (XLAYER)";

    /** Identificativo inventato: autorizzazione il giorno indicato alle 10:20:30 di Pechino, poi un progressivo. */
    private static String Id(String yyMMdd, String progressivo) {
        return "1" + yyMMdd + "102030" + progressivo;
    }

    private static String Estratto(String... righe) {
        StringBuilder s = new StringBuilder("OKX Card Statement\n Generated 2026-04-02 10:00 UTC+1\n STATEMENT PERIOD\n"
                + " March 1, 2026 - March 31, 2026\n TRANSACTIONS\n DATE TRANSACTION IDDESCRIPTIONAMOUNT\n");
        for (String r : righe) s.append(' ').append(r).append('\n');
        s.append(" PERIOD SUMMARY\n Total spend-30.00 EUR\n Total refund+0.00 EUR\n Rewards earned+0.50 EUR\n Page 1 of 1\n");
        return s.toString();
    }

    private static String[] Movimento(String istante, String campo5, String token, String qta, String valore, String categoria) {
        String[] v = new String[Importazioni.ColonneTabella];
        java.util.Arrays.fill(v, "");
        v[0] = istante + "_" + NOME + "_001_001_" + categoria;
        v[1] = istante.substring(0, 4) + "-" + istante.substring(4, 6) + "-" + istante.substring(6, 8) + " "
                + istante.substring(8, 10) + ":" + istante.substring(10, 12);
        v[3] = NOME;
        v[5] = campo5;
        v[7] = "PC".equals(categoria) ? Trans_XLayer.CAUSALE_CARTA : "Deposito";
        v[8] = token;
        v[10] = qta;
        v[15] = valore;
        return v;
    }

    private static Map<String, String[]> Archivio(String[]... movimenti) {
        Map<String, String[]> m = new TreeMap<>();
        for (String[] v : movimenti) m.put(v[0], v);
        return m;
    }

    @Test
    void leggeLeRigheConGiornoEIdentificativoAttaccati() {
        OKX_SpeseCarta.Estratto e = OKX_SpeseCarta.Leggi(Estratto(
                "Mar 5" + Id("260304", "77700001111") + "PANETTERIA ROSSI-5.00 EUR",
                "Mar 17" + Id("260316", "77700002222") + "LIBRERIA BIANCHI-25.00 EUR"), 0);
        assertEquals(LocalDate.of(2026, 3, 1), e.dal());
        assertEquals(LocalDate.of(2026, 3, 31), e.al());
        assertEquals(2, e.righe().size());
        OKX_SpeseCarta.Riga r = e.righe().get(0);
        assertEquals(LocalDate.of(2026, 3, 5), r.giorno());
        assertEquals(Id("260304", "77700001111"), r.id());
        assertEquals("PANETTERIA ROSSI", r.descrizione());
        assertEquals(0, new BigDecimal("-5.00").compareTo(r.importo()));
        assertEquals(LocalDate.of(2026, 3, 17), e.righe().get(1).giorno());
        assertEquals("LIBRERIA BIANCHI", e.righe().get(1).descrizione());
        assertEquals(0, new BigDecimal("0.50").compareTo(e.premi()));
        assertEquals(0, new BigDecimal("30.00").compareTo(e.speseLette()));
        assertTrue(e.nonLette().isEmpty());
    }

    /** Un esercente che comincia con delle cifre non si confonde con l'identificativo: il giorno decide la divisione. */
    @Test
    void unEsercenteCheIniziaConCifreRestaEsercente() {
        OKX_SpeseCarta.Estratto e = OKX_SpeseCarta.Leggi(Estratto(
                "Mar 9" + Id("260308", "77700003333") + "7-NEGOZIO-30.00 EUR"), 0);
        assertEquals(1, e.righe().size());
        assertEquals("7-NEGOZIO", e.righe().get(0).descrizione());
        assertEquals(LocalDate.of(2026, 3, 9), e.righe().get(0).giorno());
    }

    @Test
    void ancheConLeColonneSeparateDaSpazi() {
        OKX_SpeseCarta.Estratto e = OKX_SpeseCarta.Leggi(Estratto(
                "Mar 9 " + Id("260308", "77700003333") + " NEGOZIO -30.00 EUR"), 0);
        assertEquals(1, e.righe().size());
        assertEquals("NEGOZIO", e.righe().get(0).descrizione());
    }

    @Test
    void unTestoCheNonEUnEstrattoVieneRifiutato() {
        assertThrows(IllegalArgumentException.class, () -> OKX_SpeseCarta.Leggi("date,type,amount", 0));
    }

    /** L'identificativo porta l'autorizzazione all'ora di Pechino: le 10:20:30 del 4 marzo sono le 03:20:30 in Italia. */
    @Test
    void lAutorizzazioneSiLeggeDallIdentificativo() {
        Long ms = OKX_SpeseCarta.AutorizzazioneDaId(Id("260304", "77700001111"));
        assertNotNull(ms);
        assertEquals(java.time.LocalDateTime.of(2026, 3, 4, 3, 20, 30),
                java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneId.of("Europe/Rome")).toLocalDateTime());
        assertNull(OKX_SpeseCarta.AutorizzazioneDaId("2" + Id("260304", "7770000111").substring(1)));
        assertNull(OKX_SpeseCarta.AutorizzazioneDaId("123"));
    }

    @Test
    void unaSpesaInUnaGambaSola() {
        String[] g = Movimento("20260305094400", "SPESA CON CARTA", "aXlrUSDG", "-5.5", "5.02", "PC");
        OKX_SpeseCarta.Estratto e = OKX_SpeseCarta.Leggi(Estratto("Mar 5" + Id("260304", "77700001111") + "PANETTERIA ROSSI-5.00 EUR"), 0);
        OKX_SpeseCarta.Piano p = OKX_SpeseCarta.Pianifica(List.of(e), Archivio(g), WALLET);
        assertEquals(1, p.abbinamenti.size());
        OKX_SpeseCarta.Abbinamento a = p.abbinamenti.get(0);
        assertEquals(1, a.movimenti.size());
        assertEquals(0, new BigDecimal("5.00").compareTo(a.reali.get(0)));

        assertEquals(1, OKX_SpeseCarta.Applica(p, new int[]{0}));
        assertEquals("5.00", g[15]);
        assertTrue(g[21].startsWith("Carta OKX: PANETTERIA ROSSI, spesa del 05/03/2026, autorizzata il 04/03/2026 03:20:30"), g[21]);
        assertTrue(g[21].contains("rif. " + Id("260304", "77700001111")));
        assertTrue(!g[21].contains(";"));
        assertEquals("PANETTERIA ROSSI", Principale_CarteCategorie.EsercenteDaNote(g[21]));

        //Rileggere lo stesso estratto non cambia niente
        OKX_SpeseCarta.Piano ancora = OKX_SpeseCarta.Pianifica(List.of(e), Archivio(g), WALLET);
        assertTrue(ancora.abbinamenti.isEmpty());
        assertEquals(1, ancora.pagamentiGiaAbbinati);
        assertEquals(1, ancora.movimentiGiaAbbinati);
    }

    /** Prima esce l'USDG libero, poi l'aXlrUSDG: la spesa si divide fra le due gambe in proporzione al valore salvato. */
    @Test
    void unaSpesaInDueGambe() {
        String[] usdg = Movimento("20260317062800", "SPESA CON CARTA", "USDG", "-0.2", "0.18", "PC");
        String[] ax = Movimento("20260317065400", "SPESA CON CARTA", "aXlrUSDG", "-27.3", "24.86", "PC");
        OKX_SpeseCarta.Estratto e = OKX_SpeseCarta.Leggi(Estratto("Mar 17" + Id("260316", "77700002222") + "LIBRERIA BIANCHI-25.00 EUR"), 0);
        OKX_SpeseCarta.Piano p = OKX_SpeseCarta.Pianifica(List.of(e), Archivio(usdg, ax), WALLET);
        assertEquals(1, p.abbinamenti.size());
        OKX_SpeseCarta.Abbinamento a = p.abbinamenti.get(0);
        assertEquals(2, a.movimenti.size());
        assertEquals(0, new BigDecimal("25.00").compareTo(a.reali.get(0).add(a.reali.get(1))));
        assertEquals(2, OKX_SpeseCarta.Applica(p, new int[]{0}));
        assertTrue(usdg[21].startsWith("Carta OKX 1/2: LIBRERIA BIANCHI"), usdg[21]);
        assertTrue(ax[21].startsWith("Carta OKX 2/2: LIBRERIA BIANCHI"), ax[21]);
        assertEquals("LIBRERIA BIANCHI", Principale_CarteCategorie.EsercenteDaNote(ax[21]));
    }

    /**
     * L'USDG libero esce per primo: con uno scarto fra valore salvato e addebito dell'ordine della gamba USDG, la sola gamba
     * aXlrUSDG sarebbe la piu' vicina, ma vince la coppia.
     */
    @Test
    void laCoppiaUsdgPoiATokenVinceSullaGambaSola() {
        String[] usdg = Movimento("20260317062800", "SPESA CON CARTA", "USDG", "-0.022", "0.02", "PC");
        String[] ax = Movimento("20260317065400", "SPESA CON CARTA", "aXlrUSDG", "-102.5", "93.58", "PC");
        OKX_SpeseCarta.Estratto e = OKX_SpeseCarta.Leggi(Estratto("Mar 17" + Id("260316", "77700002222") + "LIBRERIA BIANCHI-93.40 EUR"), 0);
        OKX_SpeseCarta.Piano p = OKX_SpeseCarta.Pianifica(List.of(e), Archivio(usdg, ax), WALLET);
        assertEquals(1, p.abbinamenti.size());
        assertEquals(2, p.abbinamenti.get(0).movimenti.size());
    }

    /** Le spese importate prima della marcatura hanno CASHOUT O SIMILARE nel campo 5: contano lo stesso. */
    @Test
    void leSpeseConIlVecchioCampo5Contano() {
        String[] g = Movimento("20260305094400", "CASHOUT O SIMILARE", "aXlrUSDG", "-5.5", "5.02", "PC");
        OKX_SpeseCarta.Estratto e = OKX_SpeseCarta.Leggi(Estratto("Mar 5" + Id("260304", "77700001111") + "PANETTERIA ROSSI-5.00 EUR"), 0);
        assertEquals(1, OKX_SpeseCarta.Pianifica(List.of(e), Archivio(g), WALLET).abbinamenti.size());
    }

    /** Un residuo sotto il centesimo non rende ambigua la spesa: si aggrega alla spesa abbinata piu' vicina. */
    @Test
    void laPolvereSiAggregaAllaSpesaVicina() {
        String[] usdg = Movimento("20260305081200", "SPESA CON CARTA", "USDG", "-5.5", "5.01", "PC");
        String[] polvere = Movimento("20260305083200", "SPESA CON CARTA", "aXlrUSDG", "-0.00035", "0.00", "PC");
        OKX_SpeseCarta.Estratto e = OKX_SpeseCarta.Leggi(Estratto("Mar 5" + Id("260304", "77700001111") + "PANETTERIA ROSSI-5.00 EUR"), 0);
        OKX_SpeseCarta.Piano p = OKX_SpeseCarta.Pianifica(List.of(e), Archivio(usdg, polvere), WALLET);
        assertEquals(1, p.abbinamenti.size());
        OKX_SpeseCarta.Abbinamento a = p.abbinamenti.get(0);
        assertEquals(2, a.movimenti.size());
        assertEquals(0, new BigDecimal("5.00").compareTo(a.reali.get(0)));
        assertEquals(0, BigDecimal.ZERO.compareTo(a.reali.get(1)));
    }

    /** Due spese uguali nello stesso giorno con due gambe uguali: nessuna scelta. */
    @Test
    void dueSpeseCheSiContendonoLeGambeNonSiAbbinano() {
        String[] g1 = Movimento("20260305094400", "SPESA CON CARTA", "aXlrUSDG", "-5.5", "5.00", "PC");
        String[] g2 = Movimento("20260305180000", "SPESA CON CARTA", "aXlrUSDG", "-5.5", "5.00", "PC");
        OKX_SpeseCarta.Estratto e = OKX_SpeseCarta.Leggi(Estratto(
                "Mar 5" + Id("260304", "77700001111") + "PANETTERIA ROSSI-5.00 EUR",
                "Mar 5" + Id("260304", "77700009999") + "PANETTERIA VERDI-5.00 EUR"), 0);
        OKX_SpeseCarta.Piano p = OKX_SpeseCarta.Pianifica(List.of(e), Archivio(g1, g2), WALLET);
        assertTrue(p.abbinamenti.isEmpty());
        assertEquals(2, p.nonAbbinati.stream().filter(s -> s.startsWith("Spesa ")).count());
    }

    /** Una gamba regolata prima dell'autorizzazione non puo' essere quella spesa. */
    @Test
    void unaGambaAnterioreAllAutorizzazioneNonSiAbbina() {
        String[] g = Movimento("20260304010000", "SPESA CON CARTA", "aXlrUSDG", "-5.5", "5.00", "PC");
        OKX_SpeseCarta.Estratto e = OKX_SpeseCarta.Leggi(Estratto("Mar 5" + Id("260304", "77700001111") + "PANETTERIA ROSSI-5.00 EUR"), 0);
        assertTrue(OKX_SpeseCarta.Pianifica(List.of(e), Archivio(g), WALLET).abbinamenti.isEmpty());
    }

    @Test
    void iRimborsiSiContanoENonSiAbbinano() {
        String[] g = Movimento("20260305094400", "SPESA CON CARTA", "aXlrUSDG", "-5.5", "5.00", "PC");
        OKX_SpeseCarta.Estratto e = OKX_SpeseCarta.Leggi(Estratto("Mar 5" + Id("260304", "77700001111") + "PANETTERIA ROSSI+5.00 EUR"), 0);
        OKX_SpeseCarta.Piano p = OKX_SpeseCarta.Pianifica(List.of(e), Archivio(g), WALLET);
        assertTrue(p.abbinamenti.isEmpty());
        assertEquals(1, p.rimborsi);
    }

    /** Il totale delle spese dell'estratto che non torna con le righe lette dice che qualcosa non e' stato letto. */
    @Test
    void unTotaleCheNonTornaVieneSegnalato() {
        OKX_SpeseCarta.Estratto e = OKX_SpeseCarta.Leggi(Estratto("Mar 5" + Id("260304", "77700001111") + "PANETTERIA ROSSI-5.00 EUR"), 0);
        OKX_SpeseCarta.Piano p = OKX_SpeseCarta.Pianifica(List.of(e), Archivio(), WALLET);
        assertEquals(1, p.avvisi.size());
    }

    @Test
    void ilCashbackDelPeriodoSiConfrontaConIPremi() {
        String[] c = Movimento("20260310100000", "CASHBACK", "USDG", "0.55", "0.50", "DC");
        OKX_SpeseCarta.Estratto e = OKX_SpeseCarta.Leggi(Estratto("Mar 5" + Id("260304", "77700001111") + "PANETTERIA ROSSI-5.00 EUR"), 0);
        OKX_SpeseCarta.Piano p = OKX_SpeseCarta.Pianifica(List.of(e), Archivio(c), WALLET);
        assertEquals(0, new BigDecimal("0.50").compareTo(p.cashbackCatena));
        assertEquals(0, new BigDecimal("0.50").compareTo(p.premiDichiarati));
    }
}
