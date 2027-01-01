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
        String[] g = Movimento("20260305093000", "SPESA CON CARTA", "aXlrUSDG", "-5.5", "5.02", "PC");
        OKX_SpeseCarta.Estratto e = OKX_SpeseCarta.Leggi(Estratto("Mar 5" + Id("260304", "77700001111") + "PANETTERIA ROSSI-5.00 EUR"), 0);
        OKX_SpeseCarta.Piano p = OKX_SpeseCarta.Pianifica(List.of(e), Archivio(g), WALLET);
        assertEquals(1, p.abbinamenti.size());
        OKX_SpeseCarta.Abbinamento a = p.abbinamenti.get(0);
        assertEquals(1, a.movimenti.size());
        assertEquals(new BigDecimal("5.00"), a.parti.get(0).reale());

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
        String[] usdg = Movimento("20260317070500", "SPESA CON CARTA", "USDG", "-0.2", "0.18", "PC");
        String[] ax = Movimento("20260317073100", "SPESA CON CARTA", "aXlrUSDG", "-27.3", "24.86", "PC");
        OKX_SpeseCarta.Estratto e = OKX_SpeseCarta.Leggi(Estratto("Mar 17" + Id("260316", "77700002222") + "LIBRERIA BIANCHI-25.00 EUR"), 0);
        OKX_SpeseCarta.Piano p = OKX_SpeseCarta.Pianifica(List.of(e), Archivio(usdg, ax), WALLET);
        assertEquals(1, p.abbinamenti.size());
        OKX_SpeseCarta.Abbinamento a = p.abbinamenti.get(0);
        assertEquals(2, a.movimenti.size());
        assertEquals(new BigDecimal("25.00"), a.parti.get(0).reale().add(a.parti.get(1).reale()));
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
        String[] usdg = Movimento("20260317070500", "SPESA CON CARTA", "USDG", "-0.021", "0.02", "PC");
        String[] ax = Movimento("20260317073100", "SPESA CON CARTA", "aXlrUSDG", "-88.1", "80.18", "PC");
        OKX_SpeseCarta.Estratto e = OKX_SpeseCarta.Leggi(Estratto("Mar 17" + Id("260316", "77700002222") + "LIBRERIA BIANCHI-80.00 EUR"), 0);
        OKX_SpeseCarta.Piano p = OKX_SpeseCarta.Pianifica(List.of(e), Archivio(usdg, ax), WALLET);
        assertEquals(1, p.abbinamenti.size());
        assertEquals(2, p.abbinamenti.get(0).movimenti.size());
    }

    /** Le spese importate prima della marcatura hanno CASHOUT O SIMILARE nel campo 5: contano lo stesso. */
    @Test
    void leSpeseConIlVecchioCampo5Contano() {
        String[] g = Movimento("20260305093000", "CASHOUT O SIMILARE", "aXlrUSDG", "-5.5", "5.02", "PC");
        OKX_SpeseCarta.Estratto e = OKX_SpeseCarta.Leggi(Estratto("Mar 5" + Id("260304", "77700001111") + "PANETTERIA ROSSI-5.00 EUR"), 0);
        assertEquals(1, OKX_SpeseCarta.Pianifica(List.of(e), Archivio(g), WALLET).abbinamenti.size());
    }

    /** Un residuo sotto il centesimo non rende ambigua la spesa: si aggrega alla spesa abbinata piu' vicina. */
    @Test
    void laPolvereSiAggregaAllaSpesaVicina() {
        String[] usdg = Movimento("20260305071500", "SPESA CON CARTA", "USDG", "-5.5", "5.01", "PC");
        String[] polvere = Movimento("20260305073500", "SPESA CON CARTA", "aXlrUSDG", "-0.0004", "0.00", "PC");
        OKX_SpeseCarta.Estratto e = OKX_SpeseCarta.Leggi(Estratto("Mar 5" + Id("260304", "77700001111") + "PANETTERIA ROSSI-5.00 EUR"), 0);
        OKX_SpeseCarta.Piano p = OKX_SpeseCarta.Pianifica(List.of(e), Archivio(usdg, polvere), WALLET);
        assertEquals(1, p.abbinamenti.size());
        OKX_SpeseCarta.Abbinamento a = p.abbinamenti.get(0);
        assertEquals(2, a.movimenti.size());
        assertEquals(new BigDecimal("5.00"), a.parti.get(0).reale());
        assertEquals(new BigDecimal("0.00"), a.parti.get(1).reale());
    }

    /** Due spese di pari importo: nessun valore dipende dalla scelta, si va in ordine come per la carta MiniPay e le note lo dicono. */
    @Test
    void dueSpeseDiPariImportoSiAbbinanoInOrdine() {
        String[] g1 = Movimento("20260305093000", "SPESA CON CARTA", "aXlrUSDG", "-5.5", "5.00", "PC");
        String[] g2 = Movimento("20260305180000", "SPESA CON CARTA", "aXlrUSDG", "-5.5", "5.00", "PC");
        OKX_SpeseCarta.Piano p = Piano(Archivio(g1, g2),
                "Mar 5" + Id("260304", "77700009999") + "PANETTERIA VERDI-5.00 EUR",
                "Mar 5" + Id("260304", "77700001111") + "PANETTERIA ROSSI-5.00 EUR");
        assertEquals(2, p.speseAbbinate());
        assertEquals(List.of(), p.nonAbbinati);
        OKX_SpeseCarta.Applica(p, new int[]{0});
        assertTrue(g1[21].startsWith("Carta OKX: PANETTERIA ROSSI"), g1[21]);
        assertTrue(g2[21].startsWith("Carta OKX: PANETTERIA VERDI"), g2[21]);
        assertTrue(g1[21].endsWith("spesa scelta in ordine fra altre di pari importo") && g2[21].endsWith("spesa scelta in ordine fra altre di pari importo"), g1[21]);
    }

    /** Due spese diverse che starebbero ugualmente bene con l'una o l'altra gamba, a ore di distanza: nessuna scelta. */
    @Test
    void dueSpeseCheSiContendonoLeGambeNonSiAbbinano() {
        String[] g1 = Movimento("20260305093000", "SPESA CON CARTA", "aXlrUSDG", "-5.5", "5.01", "PC");
        String[] g2 = Movimento("20260305180000", "SPESA CON CARTA", "aXlrUSDG", "-5.5", "5.01", "PC");
        OKX_SpeseCarta.Piano p = Piano(Archivio(g1, g2),
                "Mar 5" + Id("260304", "77700001111") + "PANETTERIA ROSSI-5.00 EUR",
                "Mar 5" + Id("260304", "77700009999") + "PANETTERIA VERDI-5.02 EUR");
        assertTrue(p.abbinamenti.isEmpty());
        assertEquals(2, p.nonAbbinati.stream().filter(s -> s.startsWith("Spesa ")).count());
    }

    private static OKX_SpeseCarta.Piano Piano(Map<String, String[]> archivio, String... righe) {
        return OKX_SpeseCarta.Pianifica(List.of(OKX_SpeseCarta.Leggi(Estratto(righe), 0)), archivio, WALLET);
    }

    private static BigDecimal Somma(java.util.Collection<String[]> movimenti, int campo) {
        return movimenti.stream().map(v -> new BigDecimal(v[campo])).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Tre spese in un regolamento solo: il movimento che ne paga piu' di una diventa un movimento per spesa, allo stesso istante. */
    @Test
    void piuSpeseRegolateInsiemeDividonoIlMovimento() {
        String[] usdg = Movimento("20260312110500", "SPESA CON CARTA", "USDG", "-2", "1.82", "PC");
        String[] ax = Movimento("20260312112000", "SPESA CON CARTA", "aXlrUSDG", "-42", "38.22", "PC");
        ax[21] = "nota mia";
        ax[16] = "37";
        ax[17] = "0";
        ax[19] = "1.22";
        ax[23] = "123456";
        ax[24] = "0xfff";
        ax[41] = "7";
        Map<String, String[]> archivio = Archivio(usdg, ax);
        String[] righe = {
            "Mar 12" + Id("260311", "77700003333") + "FIORISTA NERI-10.00 EUR",
            "Mar 12" + Id("260311", "77700001111") + "PANETTERIA ROSSI-5.00 EUR",
            "Mar 12" + Id("260311", "77700002222") + "LIBRERIA BIANCHI-25.00 EUR"};
        OKX_SpeseCarta.Piano p = Piano(archivio, righe);
        assertEquals(1, p.abbinamenti.size());
        assertEquals(3, p.speseAbbinate());
        assertEquals(1, p.movimentiDaDividere());
        assertEquals(List.of(), p.nonAbbinati);
        assertEquals(new BigDecimal("40.04"), p.totaleSalvato());
        assertEquals(new BigDecimal("40.00"), p.totaleReale());
        assertTrue(OKX_SpeseCarta.RiepilogoHtml(p, 15).contains("<b>1 movimento paga</b>"));

        assertEquals(2, OKX_SpeseCarta.Applica(p, new int[]{0}));
        assertEquals(4, archivio.size());
        assertTrue(archivio.values().contains(usdg));
        assertTrue(usdg[21].startsWith("Carta OKX 1/2: PANETTERIA ROSSI"), usdg[21]);
        List<String[]> pezzi = archivio.values().stream().filter(v -> v != usdg).toList();
        assertEquals(List.of("PANETTERIA ROSSI", "LIBRERIA BIANCHI", "FIORISTA NERI"), pezzi.stream().map(v -> Principale_CarteCategorie.EsercenteDaNote(v[21].substring(v[21].indexOf("Carta OKX")))).toList(), "in ordine di autorizzazione, e gli ID lo seguono");
        assertEquals(List.of("-3.5", "-27.5", "-11"), pezzi.stream().map(v -> v[10]).toList());
        assertEquals(ax[0], pezzi.get(0)[0], "il primo pezzo tiene l'ID");
        assertEquals(new BigDecimal("40.00"), Somma(archivio.values(), 15));
        assertEquals(0, new BigDecimal("-44").compareTo(Somma(archivio.values(), 10)));
        for (String[] v : pezzi) {
            assertEquals(List.of(ax[1], "aXlrUSDG", "123456", "0xfff", "7"), List.of(v[1], v[8], v[23], v[24], v[41]), "stesso istante, blocco, hash e documento");
            assertEquals(List.of("", "", ""), List.of(v[16], v[17], v[19]), "i campi del motore si ricalcolano");
            assertTrue(!v[42].isBlank() && v[42].equals(pezzi.get(0)[42]), "un lignaggio solo");
            assertTrue(v[21].startsWith("nota mia<br>Carta OKX") && v[21].contains("era di 42 aXlrUSDG per 3 spese regolate insieme") && !v[21].contains(";"), v[21]);
        }

        OKX_SpeseCarta.Piano ancora = Piano(archivio, righe);
        assertTrue(ancora.abbinamenti.isEmpty() && ancora.nonAbbinati.isEmpty());
        assertEquals(3, ancora.pagamentiGiaAbbinati);
    }

    /** Due regolamenti a poco piu' di mezz'ora, una spesa per uno: restano due, senza dividere niente. */
    @Test
    void dueRegolamentiViciniRestanoDue() {
        String[] a1 = Movimento("20260312091000", "SPESA CON CARTA", "USDG", "-2.7", "2.50", "PC");
        String[] a2 = Movimento("20260312094000", "SPESA CON CARTA", "aXlrUSDG", "-19", "17.55", "PC");
        String[] b = Movimento("20260312102500", "SPESA CON CARTA", "aXlrUSDG", "-33.6", "31.08", "PC");
        OKX_SpeseCarta.Piano p = Piano(Archivio(a1, a2, b),
                "Mar 12" + Id("260311", "77700001111") + "PANETTERIA ROSSI-20.00 EUR",
                "Mar 12" + Id("260311", "77700002222") + "LIBRERIA BIANCHI-31.00 EUR");
        assertEquals(2, p.abbinamenti.size());
        assertEquals(0, p.movimentiDaDividere());
        assertEquals(List.of(a1, a2), p.abbinamenti.get(0).movimenti);
        assertEquals(List.<String[]>of(b), p.abbinamenti.get(1).movimenti);
    }

    /** Le due somme sono vicine solo per caso: il cambio di un regolamento e' uno, e gli scarti opposti dicono che e' unico. */
    @Test
    void scartiDiversiFraGambeVicineDiconoCheIlRegolamentoEUnico() {
        String[] a = Movimento("20260312110500", "SPESA CON CARTA", "aXlrUSDG", "-10", "10.00", "PC");
        String[] b = Movimento("20260312112000", "SPESA CON CARTA", "aXlrUSDG", "-50", "50.00", "PC");
        String[] righe = {"Mar 12" + Id("260311", "77700001111") + "PANETTERIA ROSSI-10.08 EUR", "Mar 12" + Id("260311", "77700002222") + "LIBRERIA BIANCHI-49.92 EUR"};
        OKX_SpeseCarta.Piano p = Piano(Archivio(a, b), righe);
        assertEquals(1, p.abbinamenti.size());
        assertEquals(List.of("10", "0.08", "49.92"), p.abbinamenti.get(0).parti.stream().map(x -> x.quantita().stripTrailingZeros().toPlainString()).toList());
        //A ore di distanza i cambi possono essere diversi
        String[] tardi = Movimento("20260312192000", "SPESA CON CARTA", "aXlrUSDG", "-50", "50.00", "PC");
        assertEquals(2, Piano(Archivio(a, tardi), righe).abbinamenti.size());
    }

    /** Un confine fra due spese a pochi millesimi da quello fra due gambe non lascia pezzi da niente. */
    @Test
    void nientePezziDiPochiMillesimi() {
        String[] a = Movimento("20260312110500", "SPESA CON CARTA", "USDG", "-10.003", "9.10", "PC");
        String[] b = Movimento("20260312112000", "SPESA CON CARTA", "aXlrUSDG", "-19.997", "18.20", "PC");
        String[] c = Movimento("20260312112300", "SPESA CON CARTA", "aXlrUSDG", "-0.004", "0.00", "PC");
        OKX_SpeseCarta.Abbinamento x = new OKX_SpeseCarta.Abbinamento(OKX_SpeseCarta.Leggi(Estratto(
                "Mar 12" + Id("260311", "77700001111") + "PANETTERIA ROSSI-9.09 EUR",
                "Mar 12" + Id("260311", "77700002222") + "LIBRERIA BIANCHI-18.18 EUR"), 0).righe());
        x.movimenti.addAll(List.of(a, b, c));
        OKX_SpeseCarta.Ripartisci(x);
        assertEquals(List.of(a, b, c), x.parti.stream().map(OKX_SpeseCarta.Parte::gamba).toList());
        assertEquals(List.of("9.09", "18.18", "0.00"), x.parti.stream().map(y -> y.reale().toPlainString()).toList());
        assertEquals(List.of(), x.DaDividere());
    }

    private static final String[] ALFA_BETA_GAMMA = {
        "Mar 12" + Id("260311", "77700001111") + "ALFA-50.00 EUR", "Mar 12" + Id("260311", "77700002222") + "BETA-20.00 EUR", "Mar 12" + Id("260311", "77700003333") + "GAMMA-29.80 EUR"};

    private static String Abbinate(OKX_SpeseCarta.Piano p) {
        return String.join(" | ", p.abbinamenti.stream().map(a -> String.join("+", a.pagamenti.stream().map(OKX_SpeseCarta.Riga::descrizione).toList()) + "=" + String.join("+", a.movimenti.stream().map(v -> v[15]).toList())).toList());
    }

    /** BETA e GAMMA insieme fanno quasi ALFA: se la giornata non torna tutta, non possono prendere il suo posto. */
    @Test
    void unaGiornataIncompletaNonSiSpiegaConSommeVicinePerCaso() {
        String[] a = Movimento("20260312110000", "SPESA CON CARTA", "aXlrUSDG", "-55", "50.05", "PC");
        String[] b = Movimento("20260313003300", "SPESA CON CARTA", "aXlrUSDG", "-22", "20.02", "PC");
        String[] c = Movimento("20260313004400", "SPESA CON CARTA", "aXlrUSDG", "-32.78", "29.83", "PC");
        assertEquals("ALFA=50.05 | BETA=20.02 | GAMMA=29.83", Abbinate(Piano(Archivio(a, b, c), ALFA_BETA_GAMMA)), "due regolate dopo la mezzanotte");
        OKX_SpeseCarta.Piano p = Piano(Archivio(a), ALFA_BETA_GAMMA);
        assertEquals("ALFA=50.05", Abbinate(p), "catena non ancora scaricata");
        assertEquals(List.of(true, true), p.nonAbbinati.stream().map(s -> s.startsWith("Spesa 12/03/2026 BETA") || s.startsWith("Spesa 12/03/2026 GAMMA")).toList());
    }

    /** Una spesa di pochi centesimi sta nella tolleranza di una grande: se la somma torna meglio senza, non e' li' dentro. */
    @Test
    void unaSpesaPiccolaNonSiPerdeDentroUnaGrande() {
        String[] righe = {ALFA_BETA_GAMMA[0], "Mar 12" + Id("260311", "77700004444") + "PARCHEGGIO-0.30 EUR"};
        String[] sola = Movimento("20260312110000", "SPESA CON CARTA", "aXlrUSDG", "-55", "50.05", "PC");
        String[] dopo = Movimento("20260313003300", "SPESA CON CARTA", "USDG", "-0.33", "0.30", "PC");
        assertEquals("ALFA=50.05", Abbinate(Piano(Archivio(sola), righe)));
        assertEquals("ALFA=50.05 | PARCHEGGIO=0.30", Abbinate(Piano(Archivio(sola, dopo), righe)));
        //regolate davvero insieme: la somma torna con tutte e due
        String[] insieme = Movimento("20260312110000", "SPESA CON CARTA", "aXlrUSDG", "-55.33", "50.35", "PC");
        assertEquals("ALFA+PARCHEGGIO=50.35", Abbinate(Piano(Archivio(insieme), righe)));
    }

    /** Una spesa regolata il giorno dopo lascia la giornata incompleta: tolta quella, le altre due tornano insieme. */
    @Test
    void toltaLaSpesaDelGiornoDopoLeAltreTornanoInsieme() {
        String[] bc = Movimento("20260312110000", "SPESA CON CARTA", "aXlrUSDG", "-49.6", "45.14", "PC");
        String[] a = Movimento("20260313003300", "SPESA CON CARTA", "aXlrUSDG", "-55", "50.05", "PC");
        OKX_SpeseCarta.Piano p = Piano(Archivio(bc, a), ALFA_BETA_GAMMA[0], ALFA_BETA_GAMMA[1], "Mar 12" + Id("260311", "77700003333") + "GAMMA-25.10 EUR");
        assertEquals("BETA+GAMMA=45.14 | ALFA=50.05", Abbinate(p));
        assertEquals(List.of(), p.nonAbbinati);
    }

    /** ALFA sulle prime due gambe, o BETA e GAMMA: le somme tornano tutte e due. Si abbina solo la spesa su cui non c'e' dubbio. */
    @Test
    void conPiuDivisioniPlausibiliSiAbbinaSoloQuelloSuCuiConcordano() {
        String[] a = Movimento("20260312110000", "SPESA CON CARTA", "aXlrUSDG", "-55", "50.05", "PC");
        String[] b = Movimento("20260312113000", "SPESA CON CARTA", "aXlrUSDG", "-54.95", "50.00", "PC");
        String[] c = Movimento("20260312190000", "SPESA CON CARTA", "aXlrUSDG", "-99", "90.12", "PC");
        OKX_SpeseCarta.Piano p = Piano(Archivio(a, b, c), ALFA_BETA_GAMMA[0], ALFA_BETA_GAMMA[1], "Mar 12" + Id("260311", "77700003333") + "GAMMA-29.98 EUR", "Mar 12" + Id("260311", "77700005555") + "DELTA-90.00 EUR");
        assertEquals("DELTA=90.12", Abbinate(p).replaceAll(".* \\| ", ""), "DELTA e' certa");
        assertEquals("ALFA+BETA+GAMMA=50.05+50.00", Abbinate(p).replaceAll(" \\| DELTA.*", ""), "le altre tornano insieme, chiunque paghi che cosa");
        //a ore di distanza non possono essere un regolamento solo, e non si sceglie
        String[] tardi = Movimento("20260312150000", "SPESA CON CARTA", "aXlrUSDG", "-54.95", "50.00", "PC");
        p = Piano(Archivio(a, tardi, c), ALFA_BETA_GAMMA[0], ALFA_BETA_GAMMA[1], "Mar 12" + Id("260311", "77700003333") + "GAMMA-29.98 EUR", "Mar 12" + Id("260311", "77700005555") + "DELTA-90.00 EUR");
        assertEquals("DELTA=90.12", Abbinate(p));
        assertEquals(3, p.nonAbbinati.stream().filter(x -> x.endsWith("in piu' modi che tornano ugualmente, non scelgo")).count(), p.nonAbbinati.toString());
    }

    /** Giornata incompleta, e la sola uscita torna con ALFA o con BETA e GAMMA: cercando una spesa alla volta non ci si accorgerebbe del dubbio. */
    @Test
    void unaSpesaSolaNonSiSceglieSeAltreInsiemeTornanoUguale() {
        String[] a = Movimento("20260312110000", "SPESA CON CARTA", "aXlrUSDG", "-55", "50.05", "PC");
        OKX_SpeseCarta.Piano p = Piano(Archivio(a), ALFA_BETA_GAMMA[0], ALFA_BETA_GAMMA[1], "Mar 12" + Id("260311", "77700003333") + "GAMMA-29.99 EUR", "Mar 12" + Id("260311", "77700005555") + "DELTA-70.00 EUR");
        assertEquals("", Abbinate(p));
        //anche se intanto un'altra spesa trova la sua uscita, e la ricerca fa un secondo giro
        String[] sua = Movimento("20260312190000", "SPESA CON CARTA", "aXlrUSDG", "-38.5", "35.04", "PC");
        assertEquals("EPSILON=35.04", Abbinate(Piano(Archivio(a, sua), ALFA_BETA_GAMMA[0], ALFA_BETA_GAMMA[1], Spesa(12, "77700003333", "GAMMA", "29.99"), Spesa(12, "77700005555", "DELTA", "70.00"), Spesa(12, "77700006666", "EPSILON", "35.00"))));
        assertTrue(p.nonAbbinati.get(0).startsWith("Spesa 12/03/2026 ALFA") && p.nonAbbinati.get(0).endsWith("danno quasi la stessa somma, non scelgo"), p.nonAbbinati.get(0));
    }

    /** Il giorno dell'estratto e' quello del regolamento: un'uscita del giorno dopo deve tornare molto meglio di una dello stesso giorno. */
    @Test
    void unUscitaDiUnAltroGiornoDeveTornareMoltoMeglio() {
        assertEquals("ALFA=50.40", Abbinate(Piano(Archivio(Movimento("20260312110000", "SPESA CON CARTA", "aXlrUSDG", "-55.4", "50.40", "PC")), ALFA_BETA_GAMMA[0])));
        assertEquals("", Abbinate(Piano(Archivio(Movimento("20260313003300", "SPESA CON CARTA", "aXlrUSDG", "-55.4", "50.40", "PC")), ALFA_BETA_GAMMA[0])));
        assertEquals("ALFA=50.08", Abbinate(Piano(Archivio(Movimento("20260313003300", "SPESA CON CARTA", "aXlrUSDG", "-55", "50.08", "PC")), ALFA_BETA_GAMMA[0])));
    }

    private static String Spesa(int giorno, String progressivo, String nome, String importo) {
        return "Mar " + giorno + Id("2603" + String.format("%02d", giorno - 1), progressivo) + nome + "-" + importo + " EUR";
    }

    /** Rileggendo, le spese gia' abbinate restano nel ragionamento: senza, il dubbio della prima volta sparirebbe e BETA e DELTA finirebbero insieme. */
    @Test
    void rileggereNonDecideCioCheLaPrimaVoltaEraInDubbio() {
        Map<String, String[]> archivio = Archivio(Movimento("20260312110500", "SPESA CON CARTA", "USDG", "-0.8", "0.74", "PC"), Movimento("20260312111700", "SPESA CON CARTA", "aXlrUSDG", "-105.5", "97.05", "PC"),
                Movimento("20260312150500", "SPESA CON CARTA", "USDG", "-1.95", "1.80", "PC"), Movimento("20260312151700", "SPESA CON CARTA", "aXlrUSDG", "-90.7", "83.45", "PC"));
        String[] righe = {Spesa(12, "77700001111", "ALFA", "97.00"), Spesa(12, "77700002222", "BETA", "0.67"), Spesa(12, "77700003333", "GAMMA", "84.00"), Spesa(12, "77700004444", "DELTA", "1.15")};
        OKX_SpeseCarta.Piano p = Piano(archivio, righe);
        List<String> dubbie = p.nonAbbinati.stream().filter(x -> x.startsWith("Spesa ")).toList();
        assertEquals(2, dubbie.size(), p.nonAbbinati.toString());
        assertTrue(dubbie.get(0).contains("BETA") && dubbie.get(1).contains("DELTA"), dubbie.toString());
        OKX_SpeseCarta.Applica(p, new int[]{0});
        for (int volta = 2; volta <= 3; volta++) {
            OKX_SpeseCarta.Piano ancora = Piano(archivio, righe);
            assertEquals("", Abbinate(ancora), "lettura " + volta);
            assertEquals(dubbie, ancora.nonAbbinati.stream().filter(x -> x.startsWith("Spesa ")).toList());
            OKX_SpeseCarta.Applica(ancora, new int[]{0});
        }
    }

    /** Con la catena scaricata a meta' entra quello che c'e', e alla lettura dopo solo il resto: i pezzi di un movimento gia' diviso tornano uno. */
    @Test
    void rileggereDopoAverScaricatoIlRestoAggiungeSoloQuelloCheMancava() {
        String[] ab = Movimento("20260312110500", "SPESA CON CARTA", "aXlrUSDG", "-76", "70.07", "PC"), cd = Movimento("20260314110500", "SPESA CON CARTA", "aXlrUSDG", "-43.5", "40.04", "PC");
        ab[24] = "0xaaa";
        Map<String, String[]> archivio = Archivio(ab);
        String[] righe = {ALFA_BETA_GAMMA[0], ALFA_BETA_GAMMA[1], Spesa(14, "77700006666", "EPSILON", "15.00"), Spesa(14, "77700007777", "ZETA", "25.00")};
        OKX_SpeseCarta.Applica(Piano(archivio, righe), new int[]{0});
        assertEquals(2, archivio.size(), "ALFA e BETA divise");
        archivio.put(cd[0], cd);
        OKX_SpeseCarta.Piano p = Piano(archivio, righe);
        assertEquals("EPSILON+ZETA=40.04", Abbinate(p));
        assertEquals(2, p.pagamentiGiaAbbinati);
        assertEquals(List.of(), p.nonAbbinati);
        OKX_SpeseCarta.Applica(p, new int[]{0});
        assertEquals(new BigDecimal("110.00"), Somma(archivio.values(), 15));
        assertEquals(0, new BigDecimal("-119.5").compareTo(Somma(archivio.values(), 10)));
    }

    /** Una spesa nuova che tornerebbe solo insieme a una gia' abbinata non prende la sua uscita, e si dice perche'. */
    @Test
    void unUscitaGiaAbbinataNonSiDaAUnAltraSpesa() {
        String[] a = Movimento("20260312110500", "SPESA CON CARTA", "aXlrUSDG", "-76", "70.07", "PC");
        Map<String, String[]> archivio = Archivio(a);
        OKX_SpeseCarta.Applica(Piano(archivio, Spesa(12, "77700001111", "ALFA", "70.00")), new int[]{0});
        //l'estratto corretto dice che erano due spese: quella gia' abbinata, di 50, e un'altra
        OKX_SpeseCarta.Piano p = Piano(archivio, Spesa(12, "77700001111", "ALFA", "50.00"), Spesa(12, "77700002222", "BETA", "20.00"));
        assertEquals("", Abbinate(p));
        assertTrue(p.nonAbbinati.get(0).contains("BETA") && p.nonAbbinati.get(0).endsWith("risultano gia' abbinati ad altre spese"), p.nonAbbinati.toString());
        //e nemmeno se l'uscita torna proprio con quella nuova
        p = Piano(archivio, Spesa(12, "77700001111", "ALFA", "30.00"), Spesa(12, "77700002222", "BETA", "70.00"));
        assertEquals("", Abbinate(p));
        assertTrue(p.nonAbbinati.get(0).contains("BETA") && p.nonAbbinati.get(0).endsWith("risultano gia' abbinati ad altre spese"), p.nonAbbinati.toString());
    }

    /** Una spesa gia' abbinata non passa a un'uscita scaricata dopo, nemmeno se torna meglio: sarebbe contata due volte. */
    @Test
    void unaSpesaGiaAbbinataNonSiAbbinaDiNuovo() {
        Map<String, String[]> archivio = Archivio(Movimento("20260312110500", "SPESA CON CARTA", "aXlrUSDG", "-54.8", "50.40", "PC"));
        String riga = Spesa(12, "77700001111", "ALFA", "50.00");
        OKX_SpeseCarta.Applica(Piano(archivio, riga), new int[]{0});
        String[] dopo = Movimento("20260312190500", "SPESA CON CARTA", "aXlrUSDG", "-54.4", "50.01", "PC");
        archivio.put(dopo[0], dopo);
        OKX_SpeseCarta.Piano p = Piano(archivio, riga);
        assertEquals("", Abbinate(p));
        assertEquals(1, p.nonAbbinati.size());
        assertTrue(p.nonAbbinati.get(0).startsWith("Movimento 2026-03-12 19:05"), p.nonAbbinati.toString());
    }

    /** Due spese di oggi si contendono le loro uscite: quella di ieri, che ha la sua un po' meno vicina, non prende una delle loro. */
    @Test
    void leUsciteDiUnaGiornataIncertaNonVannoAUnAltroGiorno() {
        Map<String, String[]> archivio = Archivio(Movimento("20260312110500", "SPESA CON CARTA", "aXlrUSDG", "-54.4", "50.10", "PC"),
                Movimento("20260313090500", "SPESA CON CARTA", "aXlrUSDG", "-54.3", "50.07", "PC"), Movimento("20260313190500", "SPESA CON CARTA", "aXlrUSDG", "-54.5", "50.15", "PC"));
        OKX_SpeseCarta.Piano p = Piano(archivio, Spesa(12, "77700001111", "ALFA", "50.00"), Spesa(12, "77700002222", "BETA", "7.00"), Spesa(13, "77700003333", "GAMMA", "50.02"), Spesa(13, "77700004444", "DELTA", "50.06"));
        assertEquals("ALFA=50.10", Abbinate(p));
        assertEquals(2, p.nonAbbinati.stream().filter(x -> x.startsWith("Movimento 2026-03-13") && x.endsWith("puo' pagare piu' spese di quel giorno, non scelgo")).count(), p.nonAbbinati.toString());
    }

    /** Con piu' di quattordici spese in un giorno la giornata intera non si cerca: si abbinano quelle la cui uscita torna in un modo solo. */
    @Test
    void conMolteSpeseInUnGiornoSiAbbinaQuelloCheTornaInUnModoSolo() {
        List<String> righe = new java.util.ArrayList<>();
        Map<String, String[]> archivio = new TreeMap<>();
        for (int i = 0; i < 16; i++) {
            //potenze di due: nessun insieme ha la somma di un altro
            BigDecimal b = new BigDecimal(1 << i).movePointLeft(1).setScale(2);
            righe.add(Spesa(12, "777000" + String.format("%05d", i), "NEGOZIO" + (char) ('A' + i), b.toPlainString()));
            String[] v = Movimento("202603120" + (i < 8 ? 7 : 8) + String.format("%02d", i % 8 * 7) + "00", "SPESA CON CARTA", "aXlrUSDG", "-" + b.multiply(new BigDecimal("1.1")).toPlainString(), b.toPlainString(), "PC");
            archivio.put(v[0], v);
        }
        OKX_SpeseCarta.Piano p = Piano(archivio, righe.toArray(String[]::new));
        assertTrue(p.abbinamenti.size() >= 5, Abbinate(p));
        for (OKX_SpeseCarta.Abbinamento a : p.abbinamenti) assertEquals(a.pagamenti.get(0).addebito(), new BigDecimal(a.movimenti.get(0)[15]), "ognuna sulla sua uscita");
        //Due spese in piu' che insieme ne fanno una di prima: su quella c'e' un dubbio, e il motivo e' vero
        righe.add(Spesa(12, "77700099991", "META1", "0.50"));
        righe.add(Spesa(12, "77700099992", "META2", "0.30"));
        p = Piano(archivio, righe.toArray(String[]::new));
        assertTrue(!Abbinate(p).contains("NEGOZIOD="), Abbinate(p));
        assertTrue(p.nonAbbinati.stream().anyMatch(x -> x.contains("NEGOZIOD") && x.endsWith("insieme danno quasi la stessa somma, non scelgo")), p.nonAbbinati.toString());
    }

    /** Un residuo di un centesimo dopo una spesa non la mette in dubbio, e non la unisce a quella prima. */
    @Test
    void unResiduoDiUnCentesimoNonUnisceDueSpese() {
        String[] a = Movimento("20260312110000", "SPESA CON CARTA", "USDG", "-9.9", "9.01", "PC");
        String[] b = Movimento("20260312112000", "SPESA CON CARTA", "USDG", "-4.4", "4.00", "PC");
        String[] residuo = Movimento("20260312113000", "SPESA CON CARTA", "aXlrUSDG", "-0.011", "0.01", "PC");
        OKX_SpeseCarta.Piano p = Piano(Archivio(a, b, residuo), "Mar 12" + Id("260311", "77700001111") + "ALFA-9.00 EUR", "Mar 12" + Id("260311", "77700002222") + "BETA-4.00 EUR");
        assertEquals("ALFA=9.01 | BETA=4.00+0.01", Abbinate(p));
        assertEquals(0, p.movimentiDaDividere());
    }

    /** Una spesa minuscola accanto a una grande non si vede nella somma: non si puo' dire se e' uscita con lei, e non si abbinano. */
    @Test
    void unaSpesaTroppoPiccolaPerVedersiNellaSommaLasciaIlDubbio() {
        String[] a = Movimento("20260312110000", "SPESA CON CARTA", "aXlrUSDG", "-110", "100.15", "PC");
        OKX_SpeseCarta.Piano p = Piano(Archivio(a), "Mar 12" + Id("260311", "77700001111") + "ALFA-100.00 EUR", "Mar 12" + Id("260311", "77700004444") + "PARCHEGGIO-0.20 EUR");
        assertEquals("", Abbinate(p));
        assertEquals(2, p.nonAbbinati.stream().filter(x -> x.startsWith("Spesa ")).count());
    }

    /** Un movimento gia' collegato ad altri non si divide: valore e note di tutte le sue spese. */
    @Test
    void unMovimentoCollegatoNonSiDivide() {
        String[] ax = Movimento("20260312112000", "SPESA CON CARTA", "aXlrUSDG", "-33", "30.05", "PC");
        ax[20] = "un altro movimento";
        Map<String, String[]> archivio = Archivio(ax);
        String[] righe = {"Mar 12" + Id("260311", "77700001111") + "PANETTERIA ROSSI-5.00 EUR", "Mar 12" + Id("260311", "77700002222") + "LIBRERIA BIANCHI-25.00 EUR"};
        OKX_SpeseCarta.Piano p = Piano(archivio, righe);
        assertEquals(0, p.movimentiDaDividere());
        assertEquals(1, OKX_SpeseCarta.Applica(p, new int[]{0}));
        assertEquals(1, archivio.size());
        assertEquals("30.00", ax[15]);
        assertEquals("-33", ax[10]);
        assertTrue(ax[21].contains("PANETTERIA ROSSI") && ax[21].contains("LIBRERIA BIANCHI") && ax[21].contains("spread +0,05 EUR (+0,17%), 2 spese in un movimento"), ax[21]);
        assertEquals(2, Piano(archivio, righe).pagamentiGiaAbbinati);
    }

    /** L'USDG libero esce per primo: uno uscito dopo l'aXlrUSDG non entra nella spesa, anche se la somma starebbe nella tolleranza. */
    @Test
    void lUsdgUscitoDopoNonEDellaSpesa() {
        String[] a = Movimento("20260312071500", "SPESA CON CARTA", "aXlrUSDG", "-55", "50.05", "PC");
        String[] dopo = Movimento("20260312090000", "SPESA CON CARTA", "USDG", "-0.35", "0.31", "PC");
        String riga = "Mar 12" + Id("260311", "77700001111") + "PANETTERIA ROSSI-50.00 EUR";
        OKX_SpeseCarta.Piano p = Piano(Archivio(a, dopo), riga);
        assertEquals(List.<String[]>of(a), p.abbinamenti.get(0).movimenti);
        assertEquals(1, p.nonAbbinati.size());
        //Un secondo aXlrUSDG invece e' il resto dello stesso regolamento
        dopo[8] = "aXlrUSDG";
        a[10] = "-54.65";
        a[15] = "49.74";
        p = Piano(Archivio(a, dopo), riga);
        assertEquals(List.of(a, dopo), p.abbinamenti.get(0).movimenti);
        assertEquals(List.of(), p.nonAbbinati);
    }

    /** Un'uscita che l'estratto non spiega non impedisce di abbinare le altre, e si dice. */
    @Test
    void unUscitaSenzaSpesaRestaFuori() {
        String[] a = Movimento("20260312071500", "SPESA CON CARTA", "USDG", "-5.5", "5.01", "PC");
        String[] b = Movimento("20260312103000", "SPESA CON CARTA", "USDG", "-0.35", "0.31", "PC");
        OKX_SpeseCarta.Piano p = Piano(Archivio(a, b), "Mar 12" + Id("260311", "77700001111") + "PANETTERIA ROSSI-5.00 EUR", "Mar 12" + Id("260311", "77700002222") + "LIBRERIA BIANCHI-25.00 EUR");
        assertEquals(1, p.speseAbbinate());
        assertEquals(List.<String[]>of(a), p.abbinamenti.get(0).movimenti);
        assertEquals(2, p.nonAbbinati.size());
        assertTrue(p.nonAbbinati.get(0).startsWith("Spesa 12/03/2026 LIBRERIA BIANCHI") && p.nonAbbinati.get(1).startsWith("Movimento 2026-03-12 10:30"), p.nonAbbinati.toString());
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
        String[] g = Movimento("20260305093000", "SPESA CON CARTA", "aXlrUSDG", "-5.5", "5.00", "PC");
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
