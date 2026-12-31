package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.*;

import com.giacenzecrypto.giacenze_crypto.Principale_AnnoInBreve.Categoria;
import com.giacenzecrypto.giacenze_crypto.Principale_AnnoInBreve.Guadagno;
import com.giacenzecrypto.giacenze_crypto.Principale_AnnoInBreve.Pagina;
import com.giacenzecrypto.giacenze_crypto.Principale_AnnoInBreve.Riga;
import com.giacenzecrypto.giacenze_crypto.Principale_AnnoInBreve.Sezione;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import java.awt.Component;
import java.awt.Container;
import java.io.File;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import javax.swing.AbstractButton;
import javax.swing.JLabel;
import javax.swing.text.JTextComponent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** «L'anno in breve» ({@link Principale_AnnoInBreve}, {@link GUI_AnnoInBreve}): archivi, movimenti e importi inventati, risultati fatti a mano. */
class Principale_AnnoInBreveTest {

    @TempDir
    Path dir;

    private static final LocalDate OGGI = LocalDate.of(2026, 12, 21);
    private final List<Dichiarazioni.Dichiarazione> archivio = new ArrayList<>();
    private final List<Principale_Riporti.Minusvalenza> minus = new ArrayList<>();
    private final Map<String, BigDecimal> dichiarati = new HashMap<>();
    private final List<String[]> movimenti = new ArrayList<>();
    private final Map<String, String[]> alias = new HashMap<>(Map.of("Wallet 05", new String[] {"Wallet 05", "Banco <b>Prova</b>"}));

    private static BigDecimal d(String s) {
        return new BigDecimal(s);
    }

    private static void uguale(String atteso, BigDecimal valore, String cosa) {
        assertEquals(0, d(atteso).compareTo(valore), cosa + ": " + valore);
    }

    private Dichiarazioni.Dichiarazione rt(int anno, String corrispettivi, String costi, String netto) {
        Dichiarazioni.Dichiarazione x = new Dichiarazioni.Dichiarazione();
        x.Fam = Dichiarazioni.Famiglia.RT;
        x.Anno = String.valueOf(anno);
        x.Totali.put(Principale_Dichiarazioni.TOT_RT_CORRISPETTIVI, corrispettivi);
        x.Totali.put(Principale_Dichiarazioni.TOT_RT_COSTI, costi);
        x.Totali.put(Principale_Dichiarazioni.TOT_RT_PLUS, netto);
        x.Creata = anno + 1 + "-05-01 10:00";
        archivio.add(x);
        return x;
    }

    private Dichiarazioni.Dichiarazione rw(int anno, String inizio, String fine, String bollo) {
        Dichiarazioni.Dichiarazione x = new Dichiarazioni.Dichiarazione();
        x.Fam = Dichiarazioni.Famiglia.RW;
        x.Anno = String.valueOf(anno);
        x.Totali.put(Principale_Dichiarazioni.TOT_RW_INIZIALE, inizio);
        x.Totali.put(Principale_Dichiarazioni.TOT_RW_FINALE, fine);
        x.Totali.put(Principale_Dichiarazioni.TOT_RW_IC, bollo);
        x.Opzioni.put(Principale_Dichiarazioni.OPZIONE_METODO_RW, Dichiarazioni.METODO_RW_SOLO_VALORI_INIZIO_FINE);
        x.Creata = anno + 1 + "-05-01 10:00";
        archivio.add(x);
        return x;
    }

    /** Una riga che conta per le plusvalenze. */
    private void movimento(String data, String tipo, String corrispettivo, String costo, String guadagno) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = data.replaceAll("\\D", "") + "_Prova_1_1_SC";
        v[1] = data;
        v[3] = "Prova";
        v[5] = tipo;
        v[15] = corrispettivo;
        v[16] = costo;
        v[19] = guadagno;
        v[33] = "S";
        movimenti.add(v);
    }

    private Principale_MieDichiarazioni.Dati dati() {
        return new Principale_MieDichiarazioni.Dati(archivio, minus, List.of(), (k, a) -> dichiarati.get(k + "|" + a), List.of(), OGGI);
    }

    private static String[] giacenza(String moneta, String inizio, String fine) {
        String[] r = new String[17];
        Arrays.fill(r, "");
        r[2] = moneta;
        r[5] = inizio;
        r[7] = moneta;
        r[8] = "1";
        r[10] = fine;
        return r;
    }

    /** Wallet 05: 1.000 e 700. Wallet 07: 200 e 0,40. Due gruppi sotto l'euro. Totale 1.200,30 e 700,90. */
    private static Principale_Dashboard.ValoreAnno valore() {
        Map<String, List<String[]>> righe = new TreeMap<>();
        righe.put("Wallet 05", List.of(giacenza("BTC", "900", "650"), giacenza("ETH", "100", "50")));
        righe.put("Wallet 07", List.<String[]>of(giacenza("SOL", "200", "0.40")));
        righe.put("Wallet 08", List.<String[]>of(giacenza("SOL", "0.10", "0.20")));
        righe.put("Wallet 09", List.<String[]>of(giacenza("SOL", "0.20", "0.30")));
        righe.put("Wallet 10", List.<String[]>of(giacenza("SOL", "0.0000", "0.0000")));
        return Principale_Dashboard.ValoreDaRighe(righe, true, "2025-12-31");
    }

    private Pagina pagina(int anno, Principale_Dashboard.ValoreAnno v) {
        return Principale_AnnoInBreve.Componi(anno, dati(), Principale_RiepilogoCompilazione.Modello.REDDITI_PF, movimenti, v, alias);
    }

    private static Sezione sezione(Pagina p, String inizio) {
        return p.sezioni().stream().filter(s -> s.titolo().startsWith(inizio)).findFirst().orElse(null);
    }

    private static String riga(Sezione s, String nome) {
        for (Riga r : s.righe()) if (r.nome().equals(nome)) return String.join("|", r.valori());
        return null;
    }

    private static String tutto(Pagina p) {
        StringBuilder b = new StringBuilder(p.sotto());
        p.numeri().forEach(n -> b.append('\n').append(n.nome()).append('\n').append(n.valore()).append('\n').append(n.sotto()));
        for (Sezione s : p.sezioni()) {
            b.append('\n').append(s.titolo()).append('\n').append(String.join("\n", s.colonne())).append('\n').append(s.testo());
            for (Riga r : s.righe()) b.append('\n').append(r.nome()).append('\n').append(r.sotto()).append('\n').append(String.join("\n", r.valori()));
        }
        return b.toString();
    }

    /** 2025: scambio 3.000 - 2.000, vendita 500 - 600, reward 80, commissione 10 - 4, spesa 50 - 40. Totale 3.640 - 2.644 = 996. */
    private Dichiarazioni.Dichiarazione anno2025() {
        movimento("2025-02-01 10:00", "SCAMBIO CRYPTO", "3000", "2000", "1000");
        movimento("2025-03-03 04:17", "VENDITA CRYPTO", "500", "600", "-100");
        movimento("2025-04-01 10:00", "STAKING REWARD", "50", "0", "50");
        movimento("2025-05-01 10:00", "CASHBACK", "30", "0", "30");
        movimento("2025-06-01 10:00", "COMMISSIONI", "10", "4", "6");
        movimento("2025-07-01 10:00", "SPESA CON CARTA", "50", "40", "10");
        //un altro anno e una riga che non conta
        movimento("2024-07-01 10:00", "VENDITA CRYPTO", "9000", "1", "8999");
        movimento("2025-08-01 10:00", "SCAMBIO CRYPTO", "700", "700", "0");
        movimenti.get(movimenti.size() - 1)[33] = "N";
        Dichiarazioni.Dichiarazione x = rt(2025, "3640", "2644", "996");
        x.Opzioni.put(Principale_RT_Opzioni.SCAMBI, Principale_RT_Opzioni.NON_RILEVANTI);
        return x;
    }

    @Test
    void ilGuadagnoSiDividePerCategoriaESommaAlQuadro() {
        anno2025();
        Guadagno g = Principale_AnnoInBreve.DaDove(2025, archivio, movimenti);
        assertFalse(g.soloGuadagno());
        assertEquals(List.of(Categoria.VENDITE, Categoria.SPESE, Categoria.REWARD, Categoria.COMMISSIONI), List.copyOf(g.voci().keySet()));
        uguale("900", g.voci().get(Categoria.VENDITE)[2], "1.000 - 100");
        uguale("2600", g.voci().get(Categoria.VENDITE)[1], "2.000 + 600");
        uguale("80", g.voci().get(Categoria.REWARD)[2], "50 + 30");

        Sezione s = sezione(pagina(2025, valore()), "Da dove viene il guadagno");
        assertEquals("3.500,00|2.600,00|900,00", riga(s, "Vendite e scambi"));
        assertEquals("3.640,00|2.644,00|996,00", riga(s, "Totale"));
        assertTrue(s.conTotale() && s.testo().contains("BTC con ETH"), s.testo());
    }

    @Test
    void conIMovimentiCambiatiDopoSiMostranoIValoriDellaDichiarazione() {
        Dichiarazioni.Dichiarazione x = anno2025();
        x.Righi.add(Map.of("Tipologia", "SCAMBIO CRYPTO", "Plusvalenza", "1000"));
        x.Righi.add(Map.of("Tipologia", "VENDITA CRYPTO", "Plusvalenza", "-100"));
        x.Righi.add(Map.of("Tipologia", "CASHBACK", "Plusvalenza", "96"));
        movimento("2025-09-01 10:00", "VENDITA CRYPTO", "400", "100", "300");
        Sezione s = sezione(pagina(2025, valore()), "Da dove viene il guadagno");
        assertEquals(2, s.colonne().length, "corrispettivi e costi per categoria non si sanno più");
        assertEquals("900,00", riga(s, "Vendite e scambi"));
        assertEquals("996,00", riga(s, "Totale"), "il totale archiviato, non i 1.296 di adesso");
        assertTrue(s.testo().contains("cambiati dopo il calcolo"), s.testo());
    }

    @Test
    void ogniTipologiaHaLaSuaCategoria() {
        for (String t : List.of("REWARD", "EARN", "RIMBORSO CASHBACK", "ALTRE-REWARD", "REDDITO DA CAPITALE", "AIRDROP")) assertEquals(Categoria.REWARD, Categoria.Di(t), t);
        for (String t : List.of("COMMISSIONI", "COMMISSIONE")) assertEquals(Categoria.COMMISSIONI, Categoria.Di(t), t);
        for (String t : List.of("SPESA CON CARTA", "CASHOUT O SIMILARE", "CASH OUT")) assertEquals(Categoria.SPESE, Categoria.Di(t), t);
        for (String t : List.of("SCAMBIO CRYPTO", "VENDITA NFT", "ACQUISTO NFT", "SCAMBIO CRYPTO DIFFERITO")) assertEquals(Categoria.VENDITE, Categoria.Di(t), t);
        for (String t : new String[] {"PRELIEVO CRYPTO", "", null}) assertEquals(Categoria.ALTRO, Categoria.Di(t), String.valueOf(t));
    }

    @Test
    void ilPatrimonioPerWalletSommaAiTotaliEIPiccoliStannoInsieme() {
        anno2025();
        rw(2025, "1200.30", "700.90", "3");
        Pagina p = pagina(2025, valore());
        Sezione s = sezione(p, "Dove sono");
        assertEquals("1.000,00|700,00|-300,00", riga(s, "Banco <b>Prova</b>"), "il nome dato dall'utente, com'è");
        assertEquals("200,00|0,40|-199,60", riga(s, "Wallet 07"), "sotto l'euro solo a fine anno: resta una riga sua");
        assertEquals("0,30|0,50|0,20", riga(s, "Altri 2, meno di 1 euro ciascuno"));
        assertEquals("1.200,30|700,90|-499,40", riga(s, "Totale"));
        assertNull(riga(s, "Wallet 10"), "un wallet vuoto non è una riga");
        assertFalse(s.testo().contains("W/RW"), "coincide con il quadro: niente da spiegare");
        assertEquals("700,90 €", p.numeri().get(1).valore());
    }

    @Test
    void leDifferenzeColQuadroRwSonoSpiegate() {
        anno2025();
        Dichiarazioni.Dichiarazione x = rw(2025, "1250.30", "700.90", "3");
        assertTrue(sezione(pagina(2025, valore()), "Dove sono").testo().contains("wallet aperti durante l'anno"), "50 euro in più all'inizio e la stessa fine");
        x.Opzioni.put(Principale_Dichiarazioni.OPZIONE_METODO_RW, "Media ponderata");
        assertTrue(sezione(pagina(2025, valore()), "Dove sono").testo().contains("metodo di calcolo scelto"));
        x.Opzioni.put(Principale_Dichiarazioni.OPZIONE_METODO_RW, Dichiarazioni.METODO_RW_SOLO_VALORI_INIZIO_FINE);
        x.Totali.put(Principale_Dichiarazioni.TOT_RW_FINALE, "900");
        assertTrue(sezione(pagina(2025, valore()), "Dove sono").testo().contains("900,00 alla fine"));
    }

    /** Un movimento di euro o di cripto che entra o esce: la categoria è l'ultima parte dell'ID. */
    private void euro(String data, String categoria, String tipo, String classificazione, String valore) {
        movimento(data, tipo, valore, "0", "0");
        String[] v = movimenti.get(movimenti.size() - 1);
        v[0] = data.replaceAll("\\D", "") + "_Prova_1_1_" + categoria;
        v[18] = classificazione;
        v[33] = "N";
    }

    @Test
    void laLiquiditaInvestitaEIlCashoutConLaDifferenza() {
        anno2025();
        String titolo = "Quanti euro hai messo";
        assertEquals("Nell'anno non sono entrati né usciti euro.", sezione(pagina(2025, valore()), titolo).testo());
        euro("2025-01-03 04:17", "DF", "DEPOSITO FIAT", "", "1500");
        euro("2025-01-04 04:17", "DC", "ACQUISTO CRYPTO", "DAC - Acquisto Crypto", "250.50");
        euro("2025-01-05 04:17", "PF", "PRELIEVO FIAT", "", "400");
        euro("2025-01-06 04:53", "PC", "SPESA CON CARTA", "PCO - Cashout, acquisti con crypto etc.. (plusvalenza)", "100.25");
        //un altro anno e un trasferimento fra wallet: non contano
        euro("2024-01-03 04:17", "DF", "DEPOSITO FIAT", "", "9000");
        euro("2025-01-07 04:17", "DC", "TRASFERIMENTO TRA WALLET", "DTW - Trasferimento tra Wallet", "7000");
        Sezione s = sezione(pagina(2025, valore()), titolo);
        assertEquals("1.750,50", riga(s, "Nuova liquidità investita"), "1.500 + 250,50");
        assertEquals("500,25", riga(s, "Cashout e spese"), "400 + 100,25");
        assertEquals("1.250,25", riga(s, "Differenza"));
        assertTrue(s.righe().get(2).sotto().startsWith("Hai messo più") && s.conTotale() && !s.testo().contains("senza classificazione"), s.testo());

        euro("2025-02-05 04:17", "PF", "PRELIEVO FIAT", "", "2000");
        s = sezione(pagina(2025, valore()), titolo);
        assertEquals("-749,75", riga(s, "Differenza"), "1.750,50 - 2.500,25");
        assertTrue(s.righe().get(2).sotto().startsWith("Hai tolto più"));
        //gli stessi numeri della Dashboard, non classificati compresi
        euro("2025-02-06 04:17", "PC", "PRELIEVO CRYPTO", "", "33");
        movimenti.get(movimenti.size() - 1)[8] = "ZZZ";
        movimenti.get(movimenti.size() - 1)[10] = "-3";
        Principale_Dashboard.Capitale c = Principale_Dashboard.Calcola(movimenti, Map.of()).anno(2025).capitale();
        uguale("-749.75", c.nettoAnno(), "Dashboard");
        assertTrue(sezione(pagina(2025, valore()), titolo).testo().contains("Resta fuori un movimento senza classificazione, per 33,00 euro"));
    }

    @Test
    void ilPercheCEQuandoGuadagnoEValoreVannoInDirezioniOpposte() {
        anno2025();
        assertNotNull(sezione(pagina(2025, valore()), "Perché c'è un guadagno se il valore è sceso"));
        archivio.clear();
        movimenti.clear();
        movimento("2025-03-03 04:17", "VENDITA CRYPTO", "500", "1500", "-1000");
        rt(2025, "500", "1500", "-1000");
        assertNull(sezione(pagina(2025, valore()), "Perché"), "perdita e valore sceso vanno insieme");
        Map<String, List<String[]>> su = Map.of("Wallet 05", List.<String[]>of(giacenza("BTC", "100", "400")));
        assertNotNull(sezione(pagina(2025, Principale_Dashboard.ValoreDaRighe(su, true, "2025-12-31")), "Perché c'è una perdita se il valore è salito"));
    }

    @Test
    void dalGuadagnoAllImpostaConLaSogliaLePerditeEIlCredito() {
        //2025: 9.000 di guadagno, 3.000 di perdita del 2024, 60 di credito. (9.000 - 3.000) x 26% = 1.560, meno 60 = 1.500
        rt(2024, "1000", "6000", "-5000");
        movimento("2025-03-03 04:17", "VENDITA CRYPTO", "10000", "1000", "9000");
        rt(2025, "10000", "1000", "9000");
        minus.add(new Principale_Riporti.Minusvalenza(7, Principale_Riporti.Gruppo.CRIPTO, 2024, d("5000"), d("3000"), true, Principale_Riporti.PROVENIENZA_DICHIARAZIONE, ""));
        dichiarati.put(VersamentiF24.CHIAVE_RT45 + "|2024", d("60"));
        dichiarati.put(VersamentiF24.CHIAVE_RT112_COL2 + "|2024", d("0"));
        dichiarati.put(VersamentiF24.CHIAVE_RT45 + "|2025", d("60"));
        Sezione s = sezione(pagina(2025, valore()), "Dal guadagno all'imposta");
        assertEquals("9.000,00", riga(s, "Guadagno dell'anno"));
        assertNull(riga(s, "Primi 2.000 euro"), "dal 2025 la soglia non c'è");
        assertEquals("-3.000,00", riga(s, "Perdite degli anni prima"));
        assertEquals("6.000,00", riga(s, "Parte su cui si paga"));
        assertEquals("1.560,00", riga(s, "Imposta del 26%"));
        assertEquals("-60,00", riga(s, "Credito dell'anno prima"));
        assertEquals("1.500,00", riga(s, "Imposta da versare"));

        //2024: 5.000 di guadagno, 2.000 senza imposta, 3.000 x 26% = 780
        archivio.clear();
        minus.clear();
        dichiarati.clear();
        rt(2024, "7000", "2000", "5000");
        s = sezione(pagina(2024, valore()), "Dal guadagno all'imposta");
        assertEquals("-2.000,00", riga(s, "Primi 2.000 euro"));
        assertEquals("780,00", riga(s, "Imposta da versare"));
        assertTrue(s.testo().contains("dati che mancano"), "il credito del 2023 è ancora una domanda");

        //sotto la soglia: 1.500 di guadagno, tutti senza imposta
        archivio.clear();
        rt(2024, "3500", "2000", "1500");
        s = sezione(pagina(2024, valore()), "Dal guadagno all'imposta");
        assertEquals("-1.500,00", riga(s, "Primi 2.000 euro"));
        assertEquals("0,00", riga(s, "Imposta da versare"));
        assertTrue(pagina(2024, valore()).numeri().get(2).sotto().contains("Sul guadagno non c'è imposta."));
    }

    @Test
    void unAnnoSenzaNienteInMezzoNonHaIPassaggi() {
        anno2025();
        assertNull(sezione(pagina(2025, valore()), "Dal guadagno all'imposta"));
    }

    @Test
    void laPerditaDiceQuantoSiPortaAvanti() {
        rt(2025, "500", "1500", "-1000");
        Pagina p = pagina(2025, valore());
        assertEquals("Perdita dell'anno", p.numeri().get(0).nome());
        assertEquals("1.000,00 €", p.numeri().get(0).valore(), "senza il meno, il nome dice già che è una perdita");
        assertNotNull(sezione(p, "Da dove viene la perdita"));
        assertTrue(sezione(p, "Che cosa succede alla perdita").testo().contains("fino al 2029"), "quattro anni dopo il 2025");
        archivio.clear();
        rt(2024, "500", "5500", "-5000");
        assertTrue(sezione(pagina(2024, valore()), "Che cosa succede alla perdita").testo().contains("3.000,00 euro"), "5.000 - 2.000");
        archivio.clear();
        rt(2024, "500", "2000", "-1500");
        assertTrue(sezione(pagina(2024, valore()), "Che cosa succede alla perdita").testo().contains("quindi qui niente"));
    }

    @Test
    void leImposteSommanoGuadagnoEBollo() {
        anno2025();
        rw(2025, "1200.30", "700.90", "3");
        Principale_AnnoInBreve.Numero n = pagina(2025, valore()).numeri().get(2);
        //996 x 26% = 258,96, sul modulo 259
        assertEquals("262,00 €", n.valore());
        assertTrue(n.sotto().startsWith("259,00 € sul guadagno e 3,00 € di bollo."), n.sotto());
        assertTrue(n.sotto().contains("Possono cambiare"), "il 2024 non c'è: i crediti sono domande aperte");
    }

    /** L'imposta sui derivati si calcola solo per il 2024 e il 2025: in un altro anno il totale non la comprende, e lo dice. */
    @Test
    void leImposteDiconoSeMancaQuellaSuiDerivati() {
        rt(2023, "7000", "2000", "5000").Totali.put(Principale_Dichiarazioni.TOT_RT_DER_RISULTATO, "1000");
        rw(2023, "1200.30", "700.90", "3");
        Principale_AnnoInBreve.Numero n = pagina(2023, valore()).numeri().get(2);
        assertEquals("783,00 €", n.valore(), "(5.000 - 2.000) x 26% + 3");
        assertTrue(n.sotto().startsWith("780,00 € sul guadagno e 3,00 € di bollo. Manca quella sui derivati, che per il 2023 il programma non calcola."), n.sotto());

        archivio.clear();
        rt(2023, "7000", "2000", "5000").Totali.put(Principale_Dichiarazioni.TOT_RT_DER_RISULTATO, "-1000");
        assertFalse(pagina(2023, valore()).numeri().get(2).sotto().contains("derivati"), "su una perdita non c'è imposta");

        archivio.clear();
        rt(2023, "0", "0", "0").Totali.put(Principale_Dichiarazioni.TOT_RT_DER_RISULTATO, "1000");
        rw(2023, "0", "0", "0");
        n = pagina(2023, valore()).numeri().get(2);
        assertTrue(n.sotto().startsWith("Manca quella sui derivati"), "non «niente da versare»: " + n.sotto());

        archivio.clear();
        rt(2024, "7000", "2000", "5000").Totali.put(Principale_Dichiarazioni.TOT_RT_DER_RISULTATO, "1000");
        rw(2024, "1200.30", "700.90", "3");
        n = pagina(2024, valore()).numeri().get(2);
        assertEquals("1.043,00 €", n.valore(), "780 + 260 + 3");
        assertTrue(n.sotto().contains("260,00 € sui derivati") && !n.sotto().contains("Manca"), n.sotto());
    }

    @Test
    void unImpostaCopertaDalCreditoNonEUnGuadagnoSenzaImposta() {
        anno2025();
        rw(2025, "0", "0", "0");
        dichiarati.put(VersamentiF24.CHIAVE_RT45 + "|2025", d("300"));
        Principale_AnnoInBreve.Numero n = pagina(2025, valore()).numeri().get(2);
        assertEquals("0,00 €", n.valore(), "259 di imposta, 300 di credito");
        assertTrue(n.sotto().startsWith("Non risulta niente da versare. L'imposta sul guadagno è coperta dal credito dell'anno prima."), n.sotto());
        assertFalse(n.sotto().contains("non c'è imposta"), n.sotto());
    }

    @Test
    void cheCosaMancaElencaDomandeQuadriEdErrori() {
        anno2025().Errori = "3 movimenti senza prezzo";
        Sezione s = sezione(pagina(2025, valore()), "Che cosa manca");
        List<String> nomi = s.righe().stream().map(Riga::nome).toList();
        assertTrue(nomi.contains("Il W/RW del 2025") && nomi.contains("Credito d'imposta sulle plusvalenze dal 2024") && nomi.contains("Errori nel T/RT"), nomi.toString());
        assertTrue(s.testo().contains("Rispondi"));
    }

    @Test
    void senzaIlTrtLaPaginaCELoStesso() {
        rw(2025, "1200.30", "700.90", "3");
        Pagina p = pagina(2025, null);
        assertEquals("n.d.", p.numeri().get(0).valore());
        assertEquals("n.d.", p.numeri().get(1).valore());
        assertNull(sezione(p, "Da dove viene"));
        assertTrue(sezione(p, "Dove sono").testo().contains("non si è potuto calcolare"));
    }

    @Test
    void leMoneteSenzaPrezzoSiDicono() {
        anno2025();
        Map<String, List<String[]>> righe = Map.of("Wallet 05", List.of(giacenza("BTC", "100", "50"), giacenza("ZZZ", "1", null)));
        String t = sezione(pagina(2025, Principale_Dashboard.ValoreDaRighe(righe, true, "2025-12-31")), "Dove sono").testo();
        assertTrue(t.contains("Di una moneta manca il prezzo") && t.contains("è ZZZ."), t);
        righe = Map.of("Wallet 05", List.of(giacenza("BTC", "100", "50"), giacenza("ZZZ", null, "1")));
        t = sezione(pagina(2025, Principale_Dashboard.ValoreDaRighe(righe, true, "2025-12-31")), "Dove sono").testo();
        assertTrue(t.contains("Manca a inizio anno"), t);
    }

    @Test
    void iTestiSonoSenzaPuntoEVirgolaESenzaPuntini() {
        anno2025();
        rw(2025, "1250.30", "900", "3");
        String t = tutto(pagina(2025, valore()));
        archivio.clear();
        rt(2024, "500", "5500", "-5000").Totali.put(Principale_Dichiarazioni.TOT_RT_DER_RISULTATO, "-40");
        t += tutto(pagina(2024, valore()));
        assertFalse(t.contains(";") || t.contains("..."), t);
        assertTrue(t.contains("I contratti derivati") && t.contains("-40,00"), t);
    }

    @Test
    void nelRiepilogoVienePrimaDeiRighi() throws Exception {
        anno2025();
        rw(2025, "1250.30", "700.90", "3");
        Pagina p = pagina(2025, valore());
        for (Principale_RiepilogoCompilazione.Modello m : Principale_RiepilogoCompilazione.Modello.values()) {
            File f = dir.resolve("riepilogo_" + m + ".pdf").toFile();
            Principale_RiepilogoCompilazione.ScriviPdf(2025, dati(), f, m, p);
            PdfReader r = new PdfReader(Files.readAllBytes(f.toPath()));
            StringBuilder b = new StringBuilder();
            for (int i = 1; i <= r.getNumberOfPages(); i++) b.append(new PdfTextExtractor(r).getTextFromPage(i)).append('\n');
            r.close();
            String t = b.toString();
            int breve = t.indexOf("Da dove viene il guadagno"), righi = t.indexOf(m == Principale_RiepilogoCompilazione.Modello.M730 ? "T41 col. 3" : "RT41 col. 3");
            assertTrue(breve > 0 && breve < righi, m + ": " + breve + " " + righi);
            assertTrue(t.contains("996,00") && t.contains("Banco <b>Prova</b>"), t);
            assertFalse(t.contains("Manca una risposta"), "quello che manca è già nella prima parte");
        }
    }

    @Test
    void laFinestraMostraGliStessiTesti() {
        anno2025();
        rw(2025, "1250.30", "700.90", "3");
        Pagina p = pagina(2025, valore());
        List<String> premuti = new ArrayList<>();
        GUI_AnnoInBreve.Pannello x = new GUI_AnnoInBreve.Pannello(p, () -> premuti.add("pdf"), () -> premuti.add("chiudi"));
        StringBuilder b = new StringBuilder();
        List<AbstractButton> pulsanti = new ArrayList<>();
        raccogli(x, b, pulsanti);
        for (Sezione s : p.sezioni()) {
            assertTrue(b.toString().contains(s.titolo().toUpperCase()), s.titolo());
            if (!s.testo().isEmpty()) assertTrue(b.toString().contains(s.testo()), s.testo());
            for (Riga r : s.righe()) assertTrue(b.toString().contains(r.nome()), r.nome());
        }
        //quelli senza testo sono le frecce della barra di scorrimento
        for (AbstractButton k : pulsanti) if (k.getText() != null && !k.getText().isEmpty()) assertNotNull(k.getIcon(), k.getText());
        pulsanti.stream().filter(k -> "Riepilogo per la compilazione".equals(k.getText())).forEach(AbstractButton::doClick);
        x.chiudi.doClick();
        assertEquals(List.of("pdf", "chiudi"), premuti);
    }

    private static void raccogli(Container c, StringBuilder b, List<AbstractButton> pulsanti) {
        for (Component k : c.getComponents()) {
            if (k instanceof JLabel l) {
                b.append(l.getText()).append('\n');
                if (l.getText() != null && l.getText().contains("<b>")) assertEquals(Boolean.TRUE, l.getClientProperty("html.disable"), "un nome dell'utente è testo semplice");
            }
            if (k instanceof JTextComponent t) b.append(t.getText()).append('\n');
            if (k instanceof AbstractButton p) pulsanti.add(p);
            if (k instanceof Container x) raccogli(x, b, pulsanti);
        }
    }
}
