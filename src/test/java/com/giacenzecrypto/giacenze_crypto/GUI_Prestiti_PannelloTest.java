package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.*;

import com.giacenzecrypto.giacenze_crypto.Principale_PrestitiVista.*;
import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Fatto;
import java.awt.Component;
import java.awt.Container;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import javax.swing.AbstractButton;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * La scheda <i>Prestiti</i> ({@link GUI_Prestiti_Pannello}, {@link Principale_PrestitiVista}): la storia di un prestito, i passi del corrispettivo, i
 * lotti del LiFo, che cosa manca a una chiusura, le garanzie, e i filtri della scheda. Movimenti inventati, con il motore vero.
 */
class GUI_Prestiti_PannelloTest {

    @TempDir
    static Path tempDir;

    private static final String DEBITO = "variableDebtArbUSDCn", DEBITO_BTC = "variableDebtArbWBTC", ARB = "0x1111111111111111111111111111111111111111 (ARB)";

    private TreeMap<String, String[]> mappaOriginale;
    private java.util.function.Function<Map<String, Moneta>, PrezziOggi> fonteOriginale;
    private GUI_Prestiti_Pannello p;
    private final List<String> chiesto = new ArrayList<>();
    private int n;

    @BeforeAll
    static void apre() {
        VarStatiche.setWorkingDirectory(tempDir + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
        VarCondivise.CompilaMappaChain();
        VarCondivise.CompilaMappaRetiSupportate();
        DatabaseH2.Pers_GruppoWallet_Scrivi("Binance", "Wallet 01");
        DatabaseH2.Pers_GruppoWallet_Scrivi("Nexo", "Wallet 02");
        DatabaseH2.Pers_GruppoWallet_Scrivi(ARB, "Wallet 03");
        DatabaseH2.Pers_GruppoAlias_Scrivi("Wallet 02", "Conto Nexo", false);
        DatabaseH2.Pers_GruppoAlias_Scrivi("Wallet 03", "MetaMask", false);
    }

    @AfterAll
    static void chiude() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @BeforeEach
    void vuota() {
        mappaOriginale = Principale.MappaCryptoWallet;
        Principale.MappaCryptoWallet = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        fonteOriginale = GUI_Prestiti_Pannello.FontePrezzi;
        GUI_Prestiti_Pannello.FontePrezzi = m -> new PrezziOggi(m.keySet().stream().filter(k -> k.startsWith("USDC|")).collect(Collectors.toMap(k -> k, k -> new BigDecimal("0.80"))), "14:30");
        Principale.Mappa_EMoney.clear();
        PerGruppo(false);
        Deduce(DeduzioneCommissioni.MAI, "NO");
        n = 0;
    }

    @AfterEach
    void rimette() {
        Principale.MappaCryptoWallet = mappaOriginale;
        GUI_Prestiti_Pannello.FontePrezzi = fonteOriginale;
        Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
        Prestiti.Invalida();
        if (p != null) for (JTable t : p.TutteLeTabelle()) Tabelle.Tabelle_Rilascia(t);
    }

    // ------------------------------------------------------------------------------------------------ dati

    private static void PerGruppo(boolean si) {
        DatabaseH2.Pers_Opzioni_Scrivi("PL_CosiderareMovimentiNC", "SI");
        DatabaseH2.Pers_Opzioni_Scrivi("PlusXWallet", si ? "SI" : "NO");
        Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
    }

    private String[] riga(String data, String wallet, String categoria, String campo18, String mu, String qu, String me, String qe, String valore, String... dati) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = data.replaceAll("[^0-9]", "") + "00_" + wallet.replaceAll("\\W", "") + "_" + String.format("%02d", ++n) + "_1_" + categoria;
        v[1] = data;
        v[3] = wallet;
        v[4] = "Principale";
        v[8] = mu;
        v[9] = mu.isEmpty() ? "" : mu.equals("EUR") ? "FIAT" : "Crypto";
        v[10] = qu;
        v[11] = me;
        v[12] = me.isEmpty() ? "" : me.equals("EUR") ? "FIAT" : "Crypto";
        v[13] = qe;
        v[15] = valore;
        v[18] = campo18;
        v[22] = "A";
        Map<String, String> d = new TreeMap<>();
        for (int i = 0; i + 1 < dati.length; i += 2) d.put(dati[i], dati[i + 1]);
        if (!d.isEmpty()) Derivati.ImpostaDati(v, d);
        Principale.MappaCryptoWallet.put(v[0], v);
        return v;
    }

    private String[] prestito(String data, String wallet, String moneta, String qta, String valore, String... dati) {
        return riga(data, wallet, "DC", GUI_ClassificazioneMovimento.CAMPO18_PRESTITO, "", "", moneta, qta, valore, dati);
    }

    private String[] restituzione(String data, String wallet, String moneta, String qta, String valore, String... dati) {
        return riga(data, wallet, moneta.equals("EUR") ? "PF" : "PC", GUI_ClassificazioneMovimento.CAMPO18_RESTITUZIONE_PRESTITO, moneta, "-" + qta, "", "", valore, dati);
    }

    private String[] liquidazione(String data, String wallet, String moneta, String qta, String valore) {
        return riga(data, wallet, "PC", GUI_ClassificazioneMovimento.CAMPO18_LIQUIDAZIONE_PRESTITO, moneta, "-" + qta, "", "", valore);
    }

    /** Le due gambe di una messa a garanzia, o di uno sblocco. */
    private void garanzia(String data, String wallet, String moneta, String qta, boolean blocca) {
        String[] u = riga(data, wallet, "PC", blocca ? "PTW - Trasferimento a Collaterale" : "PTW - Trasferimento Interno", moneta, "-" + qta, "", "", "100");
        String[] i = riga(data, wallet, "DC", blocca ? "DTW - Trasferimento Interno" : "DTW - Trasferimento da Collaterale", "", "", moneta, qta, "100");
        (blocca ? i : u)[4] = GUI_ClassificazioneMovimento.WALLET_COLLATERALE;
        u[20] = i[0];
        i[20] = u[0];
    }

    private static Vista vista() {
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        return Principale_PrestitiVista.Calcola();
    }

    private static Prestito di(Vista v, String[] riga) {
        return v.Prestito(riga[0]);
    }

    private static Chiusura con(Vista v, String[] riga) {
        return v.chiusure().stream().filter(c -> c.riga.Id().equals(riga[0])).findFirst().orElseThrow();
    }

    private static String stato(Prestito x) {
        return Principale_PrestitiVista.Stato(x).testo();
    }

    private static String stato(Chiusura x) {
        return Principale_PrestitiVista.Stato(x).testo();
    }

    private static List<String> titoli(List<Fatto> l) {
        return l.stream().map(Fatto::titolo).toList();
    }

    private static String testi(List<Fatto> l) {
        return l.stream().map(f -> f.titolo() + ": " + f.testo()).collect(Collectors.joining("\n"));
    }

    private static List<String> parti(Vista v, Chiusura c) {
        return Principale_PrestitiVista.Parti(v, c).stream().map(x -> x.cosa() + " | " + (x.quantita() == null ? "" : Principale_PrestitiVista.Qta(x.quantita(), x.moneta())) + " | " + Principale_PrestitiVista.Euro(x.euro())).toList();
    }

    /** La somma dei passi è il corrispettivo, per ogni chiusura che ne ha uno. */
    private static void quadra(Vista v) {
        for (Chiusura c : v.chiusure()) {
            if (c.riga.Corrispettivo() == null) continue;
            BigDecimal somma = Principale_PrestitiVista.Parti(v, c).stream().map(Parte::euro).reduce(BigDecimal.ZERO, BigDecimal::add);
            assertTrue(somma.subtract(c.riga.Corrispettivo()).abs().compareTo(new BigDecimal("0.0051")) < 0, c.riga.Data() + ": " + somma + " contro " + c.riga.Corrispettivo());
        }
    }

    // ------------------------------------------------------------------------------------------------ prestiti e chiusure

    @Test
    void storiaFilaEPassiConIPrestitiScelti() {
        String[] a = prestito("2025-01-10 12:00", "Binance", "USDC", "1000", "900"), b = prestito("2025-02-10 12:00", "Binance", "USDC", "500", "460");
        String[] r = restituzione("2025-03-10 12:00", "Binance", "USDC", "400", "380", Prestiti.CHIAVE_INTERESSI_MATURATI, "30", Prestiti.CHIAVE_CHIUDE_PRESTITI, b[0] + ":370");
        Vista v = vista();
        assertEquals(List.of(b[0], a[0]), v.Prestiti(true).stream().map(x -> x.riga.Id()).toList(), "prima il più recente");
        Prestito pa = di(v, a), pb = di(v, b);
        assertEquals("Aperto per intero", stato(pa));
        assertEquals("Restituito al 74%", stato(pb));
        assertEquals("119.60", pb.ValoreAperto().toPlainString(), "130 dei 500 presi per 460 euro");
        assertEquals(List.of("Fondi ricevuti 500", "Restituzione 130"), pb.storia.stream().map(x -> x.cosa() + " " + x.resta().stripTrailingZeros().toPlainString()).toList());
        assertEquals("340.40", pb.storia.get(1).valore().setScale(2).toPlainString());
        assertEquals("È il primo della fila", Principale_PrestitiVista.Quando(v, pa).get(0).titolo());
        assertTrue(testi(Principale_PrestitiVista.Quando(v, pb)).contains("Prima c'è un altro prestito: Le restituzioni in USDC partono dal più vecchio, quello del 10/01/2025."));

        Chiusura c = con(v, r);
        assertEquals("Una parte", stato(c));
        assertEquals(List.of("Interessi, al mercato | 30 USDC | 28,50 €", "Prestito del 10/02/2025 | 370 USDC | 340,40 €"), parti(v, c));
        assertEquals("368.90", c.riga.Corrispettivo().toPlainString());
        assertEquals(List.of("Li hai scelti tu"), titoli(Principale_PrestitiVista.QualiPrestiti(c)));
        assertTrue(c.correggibile);
        assertTrue(Principale_PrestitiVista.CheCosaManca(c).isEmpty() && Principale_PrestitiVista.CheEffettoHa(c).isEmpty());
        quadra(v);
    }

    @Test
    void unaSceltaCheNonValePiu() {
        String[] a = prestito("2024-01-10 10:00", "Binance", "USDC", "100", "90");
        String[] r = restituzione("2024-02-10 10:00", "Binance", "USDC", "150", "150", Prestiti.CHIAVE_INTERESSI_MATURATI, "0", Prestiti.CHIAVE_CHIUDE_PRESTITI, a[0] + ":150");
        Vista v = vista();
        Chiusura c = con(v, r);
        assertEquals("Scelta non valida", stato(c));
        assertEquals(List.of("Prestito del 10/01/2024 | 100 USDC | 90,00 €", "Oltre il capitale, al mercato | 50 USDC | 50,00 €"), parti(v, c));
        String manca = testi(Principale_PrestitiVista.CheCosaManca(c));
        assertTrue(manca.startsWith("Una scelta non vale più: Capitale scelto 150 sul prestito del 10/01/2024 10:00"), manca);
        assertTrue(manca.contains("oltre il residuo del prestito.\nLa parte non chiusa vale il mercato."), "una frase per riga: " + manca);
        assertTrue(testi(Principale_PrestitiVista.CheEffettoHa(c)).contains("Il corrispettivo è 140,00 €."));
        quadra(v);
    }

    @Test
    void chiusureCheNonTrovanoIlPrestito() {
        prestito("2024-01-10 10:00", "Binance", "USDC", "100", "90");
        String[] btc = restituzione("2024-03-10 10:00", "Binance", "BTC", "0.01", "500"), liq = liquidazione("2024-04-10 10:00", "Binance", "ETH", "0.2", "496");
        String[] euro = restituzione("2024-05-10 10:00", "Binance", "EUR", "50", "50");
        Vista v = vista();
        assertEquals(3, v.Problemi().size());
        Chiusura c = con(v, btc);
        assertEquals("Senza prestito", stato(c));
        assertEquals(List.of("Tutto al mercato | 0,01 BTC | 500,00 €"), parti(v, c));
        assertTrue(testi(Principale_PrestitiVista.CheCosaManca(c)).startsWith("Un prestito in BTC aperto prima"));
        String effetto = testi(Principale_PrestitiVista.CheEffettoHa(c));
        assertTrue(effetto.contains("Vale il valore di mercato: Il corrispettivo è 500,00 €."), effetto);
        assertTrue(effetto.contains("Quel giorno era aperto un prestito, e resta com'era: 100 USDC del 10/01/2024, Binance"), effetto);
        assertTrue(Principale_PrestitiVista.Differenza(v, c, List.of()).isEmpty() && Principale_PrestitiVista.QualiPrestiti(c).isEmpty(), "per una chiusura da correggere conta che cosa manca");
        assertEquals("Manca il debito", stato(con(v, liq)));
        assertEquals(List.of("Quanto debito ha estinto"), titoli(Principale_PrestitiVista.CheCosaManca(con(v, liq))));
        assertTrue(con(v, liq).correggibile);
        assertEquals("Manca il debito", stato(con(v, euro)));
        assertEquals("Non chiude niente", Principale_PrestitiVista.CheEffettoHa(con(v, euro)).get(0).titolo());
        assertEquals(List.of("Nessun prestito | 50,00 € | "), parti(v, con(v, euro)));
        quadra(v);
    }

    /** Due prestiti a prezzi diversi: la restituzione chiude il vecchio (1.000 l'uno), il LiFo scarica il nuovo (1.050). */
    @Test
    void iLottiDelLifoEDaDoveVieneLaDifferenza() {
        prestito("2024-01-01 10:00", "Binance", "SMOL", "5", "5000");
        String[] b = prestito("2024-01-02 10:00", "Binance", "SMOL", "2.5", "2625"), r1 = restituzione("2024-02-01 10:00", "Binance", "SMOL", "1", "1100");
        Vista v = vista();
        Chiusura c = con(v, r1);
        assertEquals(0, new BigDecimal("-50").compareTo(c.riga.Plusvalenza()));
        List<Lotto> l = Principale_PrestitiVista.Lotti(c, Principale.MappaCryptoWallet);
        assertEquals(List.of("Prestito del 02/01/2024 1 1050"), l.stream().map(x -> x.daDove() + " " + x.quantita().stripTrailingZeros().toPlainString() + " " + x.costo().stripTrailingZeros().toPlainString()).toList());
        assertEquals(b[0], l.get(0).id());
        String perche = testi(Principale_PrestitiVista.Differenza(v, c, l));
        assertTrue(perche.startsWith("Il LiFo scarica i lotti più recenti") && perche.contains("Qui: Prestito del 02/01/2024."), perche);
        assertEquals(List.of("Dal più vecchio"), titoli(Principale_PrestitiVista.QualiPrestiti(c)));

        //con un prestito solo escono i suoi fondi, e la differenza non c'è
        Principale.MappaCryptoWallet.remove(b[0]);
        Vista v2 = vista();
        Chiusura c2 = con(v2, r1);
        assertEquals("Escono proprio i fondi del prestito: Costo e corrispettivo sono uguali.", testi(Principale_PrestitiVista.Differenza(v2, c2, Principale_PrestitiVista.Lotti(c2, Principale.MappaCryptoWallet))));
    }

    @Test
    void inEuroEInUnAltraMoneta() {
        String[] a = prestito("2025-04-14 10:00", "Nexo", "USDT", "500", "460"), b = prestito("2025-05-01 10:00", "Binance", "USDC", "5000", "4600");
        riga("2025-01-01 10:00", "Binance", "AC", "", "EUR", "-3000", "BTC", "0.1", "3000");
        String[] euro = restituzione("2025-05-06 10:00", "Nexo", "EUR", "95", "95", Prestiti.CHIAVE_DEBITO_MONETA, "USDT", Prestiti.CHIAVE_DEBITO_QTA, "100");
        String[] btc = restituzione("2025-06-01 10:00", "Binance", "BTC", "0.1", "4725", Prestiti.CHIAVE_DEBITO_MONETA, "USDC", Prestiti.CHIAVE_DEBITO_QTA, "5250", Prestiti.CHIAVE_INTERESSI_MATURATI, "250");
        Vista v = vista();
        Chiusura c = con(v, euro);
        assertNull(c.riga.Corrispettivo());
        assertEquals("Restituzione in euro", di(v, a).storia.get(1).cosa());
        assertEquals(List.of("Prestito del 14/04/2025 | 100 USDT | "), parti(v, c));
        assertEquals(List.of("Nessuna plusvalenza"), titoli(Principale_PrestitiVista.Differenza(v, c, List.of())));
        c = con(v, btc);
        assertEquals("Chiude il prestito", stato(c));
        assertEquals(0, new BigDecimal("1825").compareTo(c.riga.Plusvalenza()), "l'esempio del manuale");
        assertEquals(List.of("Interessi, al mercato | 250 USDC | 225,00 €", "Prestito del 01/05/2025 | 5.000 USDC | 4.600,00 €"), parti(v, c));
        assertEquals(List.of("Escono BTC, si chiude un debito in USDC"), titoli(Principale_PrestitiVista.Differenza(v, c, Principale_PrestitiVista.Lotti(c, Principale.MappaCryptoWallet))));
        assertEquals("Acquisto del 01/01/2025", Principale_PrestitiVista.Lotti(c, Principale.MappaCryptoWallet).get(0).daDove());
        Prestito chiuso = di(v, b);
        assertEquals("Chiuso", stato(chiuso));
        assertEquals("Con una restituzione: Il 01/06/2025.\nInteressi pagati insieme: 225,00 €: Al valore di mercato di ogni giorno.", testi(Principale_PrestitiVista.ComeSiEChiuso(v, chiuso)));
        quadra(v);
    }

    /** Il debito di AAVE ha una fila sua: un prestito a mano nella stessa moneta non gli sta davanti. */
    @Test
    void aaveHaLaSuaFilaEIlRinnovoPassaIlValore() {
        prestito("2024-01-01 10:00", "Binance", "USDC", "50", "45");
        String[] a = prestito("2024-01-10 10:00", ARB, "USDC", "1000", "900", Prestiti.CHIAVE_PRESTITO_DEBITO, DEBITO), b = prestito("2024-02-10 10:00", ARB, "USDC", "500", "460", Prestiti.CHIAVE_PRESTITO_DEBITO, DEBITO);
        riga("2024-02-10 10:01", ARB, "DC", Prestiti.CAMPO18_CONIO, "", "", DEBITO, "505", "0", Prestiti.CHIAVE_DEBITO_INTERESSE, "5");
        Vista v = vista();
        assertTrue(di(v, a).prima.isEmpty());
        assertEquals(List.of(di(v, a)), di(v, b).prima);
        assertEquals("MetaMask, ARB", di(v, a).nome);
        assertTrue(testi(Principale_PrestitiVista.Quando(v, di(v, a))).contains("Interessi da pagare: 5 USDC"), testi(Principale_PrestitiVista.Quando(v, di(v, a))));

        String[] rep = restituzione("2024-03-10 10:00", ARB, "USDC", "300", "285", Prestiti.CHIAVE_CHIUDE_DEBITO, DEBITO, Prestiti.CHIAVE_CHIUDE_QTA, "290", Prestiti.CHIAVE_IMPUTAZIONE, Prestiti.IMPUTAZIONE_INTERESSI);
        String[] rin = riga("2024-04-10 10:00", ARB, "DC", Prestiti.CAMPO18_RINNOVO, "", "", DEBITO_BTC, "0.02", "0", Prestiti.CHIAVE_CHIUDE_DEBITO, DEBITO, Prestiti.CHIAVE_CHIUDE_QTA, "1215",
                Prestiti.CHIAVE_RINNOVO_VALORE, "1200", Prestiti.CHIAVE_RINNOVO_FONDI, "WBTC");
        v = vista();
        Chiusura c = con(v, rep);
        assertFalse(c.correggibile);
        assertEquals(List.of("Interessi già aperti, al mercato | 5 USDC | 4,75 €", "Altri interessi, al mercato | 10 USDC | 9,50 €", "Prestito del 10/01/2024 | 285 USDC | 256,50 €"), parti(v, c));
        assertEquals("Li ha riconosciuti il programma", Principale_PrestitiVista.QualiPrestiti(c).get(0).titolo());
        assertEquals("Rinnovato", stato(di(v, a)));
        assertTrue(testi(Principale_PrestitiVista.ComeSiEChiuso(v, di(v, a))).startsWith("Con una restituzione e un rinnovo: L'ultima volta il 10/04/2024."));
        Prestito nuovo = di(v, rin);
        assertEquals("Nasce da un rinnovo", nuovo.storia.get(0).cosa());
        assertEquals("WBTC", nuovo.riga.Moneta());
        assertEquals("1103.50", nuovo.riga.Valore().setScale(2).toPlainString(), "643,50 e 460 dei prestiti chiusi");
        assertEquals("Rinnovo", stato(con(v, rin)));
        quadra(v);
    }

    /** Un rimborso con aToken più piccolo degli interessi maturati: non brucia debito, quindi non si sa quanto ne estingue (esempio 4 del manuale). */
    @Test
    void ilRimborsoDiSoliInteressiSiSpiega() {
        String[] a = prestito("2024-01-10 10:00", ARB, "USDC", "1000", "900", Prestiti.CHIAVE_PRESTITO_DEBITO, DEBITO);
        riga("2024-01-09 10:00", ARB, "DC", "DCZ - Costo di carico zero", "", "", "aArbUSDCn", "98", "88");
        String[] r = restituzione("2024-06-10 10:00", ARB, "aArbUSDCn", "98", "88", Prestiti.CHIAVE_CHIUDE_DEBITO, DEBITO, Prestiti.CHIAVE_CHIUDE_QTA, "0", Prestiti.CHIAVE_IMPUTAZIONE, Prestiti.IMPUTAZIONE_INTERESSI);
        Vista v = vista();
        Chiusura c = con(v, r);
        assertEquals("Solo interessi", stato(c));
        assertTrue(v.Problemi().isEmpty());
        assertEquals(List.of("Interessi, al mercato | 98 aArbUSDCn | 88,00 €"), parti(v, c));
        assertEquals(List.of("Paga solo interessi"), titoli(Principale_PrestitiVista.Differenza(v, c, List.of())), "non chiude nessun prestito, anche se esce un'altra moneta");
        assertEquals("Aperto per intero", stato(di(v, a)));
        quadra(v);
    }

    @Test
    void conLePlusvalenzePerGruppoLeFileSonoSeparate() {
        prestito("2024-01-01 10:00", "Binance", "USDC", "50", "45");
        String[] b = prestito("2024-01-02 10:00", "Nexo", "USDC", "70", "63");
        assertEquals(1, di(vista(), b).prima.size());
        assertFalse(titoli(Principale_PrestitiVista.Quando(vista(), di(vista(), b))).contains("Solo dallo stesso gruppo wallet"));
        PerGruppo(true);
        Vista v = vista();
        assertEquals(0, di(v, b).prima.size());
        assertTrue(testi(Principale_PrestitiVista.Quando(v, di(v, b))).contains("Lo chiudono i movimenti di Conto Nexo"), testi(Principale_PrestitiVista.Quando(v, di(v, b))));
    }

    @Test
    void ilPercentoNonDiceMaiTuttoSeRestaQualcosa() {
        String[] a = prestito("2024-01-01 10:00", "Binance", "USDC", "10000", "9000");
        restituzione("2024-02-01 10:00", "Binance", "USDC", "9999", "9000");
        assertEquals("Restituito al 99%", stato(di(vista(), a)));
        String[] b = prestito("2024-01-01 11:00", "Nexo", "USDT", "10000", "9000");
        liquidazione("2024-02-01 11:00", "Nexo", "ETH", "0.001", "2")[47] = "debitoMoneta=USDT|debitoQta=1";
        assertEquals("Chiuso al 1%", stato(di(vista(), b)));
    }

    @Test
    void leQuantitaLungheSiAccorcianoSoloNelleColonne() {
        String[][] casi = {{"2.123456789012345678", "2,1235 X"}, {"4321.987654", "4.321,99 X"}, {"0.000000123456", "0,0000001235 X"}, {"-0.15", "-0,15 X"}, {"1000", "1.000 X"}, {"0", "0 X"}, {"1E+3", "1.000 X"}};
        for (String[] c : casi) assertEquals(c[1], Principale_PrestitiVista.QtaBreve(new BigDecimal(c[0]), "X"));
        assertEquals("2,123456789012345678 X", Principale_PrestitiVista.Qta(new BigDecimal("2.123456789012345678"), "X"));
        assertEquals("95,00 €", Principale_PrestitiVista.QtaBreve(new BigDecimal("95"), "EUR"));
    }

    // ------------------------------------------------------------------------------------------------ garanzie

    @Test
    void leGaranzie() {
        prestito("2024-01-10 10:00", "Binance", "USDC", "100", "90");
        garanzia("2024-01-10 09:00", "Binance", "BTC", "0.15", true);
        garanzia("2024-03-01 09:00", "Binance", "BTC", "0.05", false);
        garanzia("2024-01-10 09:00", "Nexo", "ETH", "1.2", true);
        riga("2024-04-01 09:00", "Nexo", "PC", "PTW - Trasferimento Interno", "ETH", "-0.2", "", "", "400")[4] = GUI_ClassificazioneMovimento.WALLET_COLLATERALE;
        Principale.MappaCryptoWallet.lastEntry().getValue()[5] = GUI_ClassificazioneMovimento.CAMPO5_SBLOCCO_PER_LIQUIDAZIONE;
        garanzia("2024-01-10 09:00", "Nexo", "BTC", "1", true);
        garanzia("2024-02-10 09:00", "Nexo", "BTC", "1", false);
        List<Garanzia> l = vista().garanzie();
        assertEquals(List.of("Binance BTC 0.10", "Nexo ETH 1.0", "Nexo BTC 0"), l.stream().map(g -> g.nome + " " + g.moneta + " " + g.Resta().toPlainString()).toList(), "prima quelle ancora bloccate");
        assertEquals(List.of("Un prestito aperto", "Nessun prestito aperto", "Tornata"), l.stream().map(g -> Principale_PrestitiVista.Stato(g).testo()).toList());
        assertEquals("0.2", l.get(1).liquidato.toPlainString());
        assertEquals(List.of("Messa a garanzia 1.2", "Presa dalla liquidazione 1.0"), l.get(1).passi.stream().map(x -> x.cosa() + " " + x.resta().toPlainString()).toList());
        assertEquals(List.of("100 USDC da restituire"), titoli(Principale_PrestitiVista.Fatti(l.get(0))));
        assertEquals(List.of("Non ci sono prestiti aperti", "Nessuno sblocco classificato"), titoli(Principale_PrestitiVista.Fatti(l.get(1))));
    }

    /** Il margine di un derivato della 1.0.66 sta sullo stesso sotto-wallet, ma non è la garanzia di un prestito. */
    @Test
    void ilMargineDeiDerivatiNonEUnaGaranzia() {
        garanzia("2024-01-10 09:00", "OKX", "USDT", "50", true);
        assertEquals(1, vista().garanzie().size());
        String[] rientro = riga("2024-02-10 09:00", "OKX", "DC", Principale_RientroMargine.DETTAGLIO_SBLOCCO, "", "", "USDT", "50", "45");
        rientro[7] = OKXDerivati.CAUSALE_RIENTRO + "|SWAP";
        for (String[] v : Principale.MappaCryptoWallet.values()) {
            if (!v[4].equals(GUI_ClassificazioneMovimento.WALLET_COLLATERALE)) continue;
            v[5] = Principale_RientroMargine.DESCRIZIONE_BLOCCO;
            v[20] = v[20] + "," + rientro[0];
        }
        assertTrue(vista().garanzie().isEmpty());
    }

    // ------------------------------------------------------------------------------------------------ commissioni dedotte

    private static void Deduce(String scelta, String trasferimenti) {
        DatabaseH2.Pers_Opzioni_Scrivi(DeduzioneCommissioni.OPZIONE, scelta);
        DatabaseH2.Pers_Opzioni_Scrivi(DeduzioneCommissioni.OPZIONE_TRASFERIMENTI, trasferimenti);
        Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
    }

    private void commissione(String data, String euro, String chiave) {
        String[] c = riga(data, "Binance", "CM", "", "EUR", "-" + euro, "", "", euro);
        c[5] = "COMMISSIONI";
        c[CommissioniCollegate.CAMPO] = chiave;
    }

    /** Un prestito venduto, la moneta ricomprata pagando una commissione e poi restituita: corrispettivo meno costo deve dare la plusvalenza, nell'elenco e a destra. */
    @Test
    void conLeCommissioniDedotteIlCostoTornaConLaPlusvalenza() throws Exception {
        prestito("2024-01-01 10:00", "Binance", "ETH", "1", "2000");
        riga("2024-01-02 10:00", "Binance", "VC", "", "ETH", "-1", "EUR", "2000", "2000");
        riga("2024-02-01 10:00", "Binance", "AC", "", "EUR", "-1000", "ETH", "1", "1000")[CommissioniCollegate.CAMPO] = "k";
        commissione("2024-02-01 10:00", "10", "k");
        String[] r = restituzione("2024-03-01 10:00", "Binance", "ETH", "1", "1100");
        Vista v = vista();
        Chiusura c = con(v, r);
        assertEquals(0, new BigDecimal("1000").compareTo(c.riga.CostoFiscale()));
        assertEquals(List.of("Il LiFo scarica i lotti più recenti"), titoli(Principale_PrestitiVista.Differenza(v, c, Principale_PrestitiVista.Lotti(c, Principale.MappaCryptoWallet))));
        Deduce(DeduzioneCommissioni.SEMPRE, "NO");
        v = vista();
        c = con(v, r);
        assertEquals(0, new BigDecimal("990").compareTo(c.riga.Plusvalenza()));
        assertEquals(0, c.riga.Plusvalenza().compareTo(c.riga.Corrispettivo().subtract(c.riga.CostoFiscale())));
        List<Lotto> l = Principale_PrestitiVista.Lotti(c, Principale.MappaCryptoWallet);
        assertEquals(0, c.riga.CostoCarico().compareTo(l.stream().map(Lotto::costo).reduce(BigDecimal.ZERO, BigDecimal::add)), "i lotti restano senza commissioni");
        String perche = testi(Principale_PrestitiVista.Differenza(v, c, l));
        assertTrue(perche.contains("Il LiFo scarica i lotti più recenti") && perche.contains("Ci sono commissioni dedotte: ") && perche.contains("10,00 €"), perche);
        apri();
        carta(2);
        scegli(r[0]);
        assertEquals("1.010,00 €", cella(p.Elenco().getSelectedRow(), 6));
        assertEquals("990,00 €", cella(p.Elenco().getSelectedRow(), 7).replace("+", ""));
        assertTrue(testo().contains("Commissioni dedotte\n10,00 €") && testo().contains("Costo di carico\n1.000,00 €"), testo());
    }

    /** Escono i fondi del prestito, ma prima erano stati spostati pagando una commissione: la differenza è quella, non gli interessi. */
    @Test
    void laDifferenzaDovutaAlleCommissioniNonSiChiamaInteressi() {
        prestito("2024-01-01 10:00", "Binance", "ETH", "1", "2000");
        String[] u = riga("2024-02-01 10:00", "Binance", "PC", "PTW - Trasferimento", "ETH", "-1", "", "", "2000"), i = riga("2024-02-01 10:05", "Nexo", "DC", "DTW - Trasferimento", "", "", "ETH", "1", "2000");
        u[20] = i[0];
        i[20] = u[0];
        u[CommissioniCollegate.CAMPO] = "t";
        commissione("2024-02-01 10:00", "8", "t");
        String[] r = restituzione("2024-03-01 10:00", "Nexo", "ETH", "1", "1100");
        Deduce(DeduzioneCommissioni.SEMPRE, "SI");
        Vista v = vista();
        Chiusura c = con(v, r);
        assertEquals(0, new BigDecimal("-8").compareTo(c.riga.Plusvalenza()));
        List<Fatto> f = Principale_PrestitiVista.Differenza(v, c, Principale_PrestitiVista.Lotti(c, Principale.MappaCryptoWallet));
        assertEquals(List.of("Escono proprio i fondi del prestito", "Ci sono commissioni dedotte"), titoli(f));
        assertEquals("Costo e corrispettivo sono uguali.", f.get(0).testo());
        assertTrue(f.get(1).testo().contains("8,00 €"), f.get(1).testo());
    }

    // ------------------------------------------------------------------------------------------------ la scheda

    private GUI_Prestiti_Pannello apri() throws Exception {
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        SwingUtilities.invokeAndWait(() -> {
            p = new GUI_Prestiti_Pannello(new GUI_Prestiti_Pannello.Azioni() {
                @Override
                public void Dettaglio(String id) {
                    chiesto.add("dettaglio " + id);
                }

                @Override
                public void ApriMovimenti(String wallet, String sottoWallet, String moneta, LocalDate dal, LocalDate al) {
                    chiesto.add("movimenti " + wallet + " " + sottoWallet + " " + moneta + " " + dal + " " + (al.equals(LocalDate.now()) ? "oggi" : al));
                }

                @Override
                public void Classificazione() {
                    chiesto.add("classificazione");
                }

                @Override
                public void MovimentiCambiati() {
                    chiesto.add("cambiati");
                }
            });
            p.setSize(1440, 900);
            p.Ricarica();
        });
        for (int i = 0; i < 100 && p.IPrezzi() == null && !p.LaVista().Prestiti(true).isEmpty(); i++) Thread.sleep(30);
        SwingUtilities.invokeAndWait(() -> { });
        return p;
    }

    private static List<Component> tutti(Container c, List<Component> l) {
        for (Component x : c.getComponents()) {
            if (!x.isVisible()) continue;
            l.add(x);
            if (x instanceof Container k) tutti(k, l);
        }
        return l;
    }

    private String testo() {
        return tutti(p, new ArrayList<>()).stream().map(c -> c instanceof JLabel l ? l.getText() : c instanceof JTextComponent t ? t.getText() : c instanceof AbstractButton b ? b.getText() : "").collect(Collectors.joining("\n"));
    }

    private void premi(String testo) throws Exception {
        AbstractButton b = (AbstractButton) tutti(p, new ArrayList<>()).stream().filter(c -> c instanceof AbstractButton x && testo.equals(x.getText()) && x.isEnabled()).reduce((x, y) -> y).orElseThrow(() -> new AssertionError("manca " + testo + "\n" + testo()));
        SwingUtilities.invokeAndWait(() -> b.doClick(0));
    }

    private void carta(int i) throws Exception {
        SwingUtilities.invokeAndWait(() -> p.Carte().get(i).doClick(0));
    }

    private void scegli(String id) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JTable t = p.Elenco();
            for (int i = 0; i < t.getRowCount(); i++) if (id.equals(t.getModel().getValueAt(t.convertRowIndexToModel(i), t.getModel().getColumnCount() - 1))) t.setRowSelectionInterval(i, i);
        });
    }

    /** Il testo di una cella come si vede. */
    private String cella(int riga, int modello) {
        JTable t = p.Elenco();
        int c = t.convertColumnIndexToView(modello);
        return ((JLabel) t.prepareRenderer(t.getCellRenderer(riga, c), riga, c)).getText();
    }

    @Test
    void laSchedaSegueCarteFiltriEScelte() throws Exception {
        String[] a = prestito("2024-01-10 12:00", "Binance", "USDC", "1000", "900"), b = prestito("2025-02-10 12:00", "Nexo", "USDT", "500", "460");
        String[] r1 = restituzione("2024-03-10 12:00", "Binance", "USDC", "400", "380"), r2 = restituzione("2025-03-10 12:00", "Nexo", "USDT", "500", "480"), r3 = restituzione("2025-04-10 12:00", "Binance", "BTC", "0.01", "500");
        garanzia("2024-01-10 09:00", "Binance", "BTC", "0.15", true);
        apri();
        assertEquals(List.of("Prestiti aperti, 1", "Prestiti chiusi, 1", "Restituzioni e liquidazioni, 3", "Da correggere, 1", "Collaterale bloccato, 1"), p.Carte().stream().map(x -> x.getAccessibleContext().getAccessibleName()).toList());
        assertEquals(1, p.Elenco().getRowCount());
        assertEquals("10/01/2024", cella(0, 0));
        assertEquals("600 USDC", cella(0, 4));
        assertEquals("480,00 €", cella(0, 6), "600 al prezzo di adesso, 0,80");
        assertTrue(testo().contains("Chiudendolo tutto, il corrispettivo è 540,00 € più gli interessi.") && testo().contains("Prezzi di adesso, alle 14:30."), testo());
        premi("Vedi i movimenti");
        premi("Dettaglio del movimento");
        assertEquals(List.of("movimenti Binance null null 2024-01-10 oggi", "dettaglio " + a[0]), chiesto);

        //dalla storia si passa al conto della restituzione
        JTable storia = p.TutteLeTabelle().get(3);
        assertEquals(2, storia.getRowCount());
        SwingUtilities.invokeAndWait(() -> storia.setRowSelectionInterval(1, 1));
        premi("Vedi il calcolo");
        assertEquals(3, p.Elenco().getRowCount());
        assertEquals(r1[0], p.Elenco().getModel().getValueAt(p.Elenco().convertRowIndexToModel(p.Elenco().getSelectedRow()), 9));
        assertTrue(testo().contains("Escono proprio i fondi del prestito"), testo());

        premi("2025 (2)");
        assertEquals(2, p.Elenco().getRowCount());
        assertTrue(testo().contains("Plusvalenza 2025: "), testo());
        SwingUtilities.invokeAndWait(() -> p.MenuDove().setSelectedIndex(2));
        assertEquals("Nexo", p.MenuDove().getSelectedItem().toString());
        assertEquals(1, p.Elenco().getRowCount());
        assertEquals(r2[0], p.Elenco().getModel().getValueAt(0, 9));
        carta(0);
        assertTrue(testo().contains("Nessun prestito aperto su questo wallet"), testo());
        carta(1);
        assertEquals("Chiuso", p.Elenco().getModel().getValueAt(0, 9));
        SwingUtilities.invokeAndWait(p::MostraProblemi);
        assertEquals(1, p.Elenco().getRowCount(), "il filtro del wallet si toglie, o l'errore non si vedrebbe");
        assertEquals(r3[0], p.Elenco().getModel().getValueAt(0, 9));
        assertTrue(testo().contains("Che effetto ha adesso".toUpperCase()) || testo().contains("Che effetto ha adesso"), testo());

        chiesto.clear();
        carta(4);
        premi("Vedi i movimenti");
        premi("Classifica un movimento");
        assertEquals(List.of("movimenti Binance Collaterale Bloccato BTC 2024-01-10 2024-01-10", "classificazione"), chiesto);
        assertNotNull(b);
    }

    @Test
    void laSceltaResiDopoUnaRilettura() throws Exception {
        String[] a = prestito("2024-01-10 12:00", "Binance", "USDC", "1000", "900");
        prestito("2025-02-10 12:00", "Binance", "USDC", "500", "460");
        apri();
        scegli(a[0]);
        assertTrue(testo().contains("È il primo della fila"));
        prestito("2023-01-10 12:00", "Binance", "USDC", "10", "9");
        SwingUtilities.invokeAndWait(p::Ricarica);
        assertEquals(3, p.Elenco().getRowCount());
        assertTrue(testo().contains("Prima c'è un altro prestito"), "resta scelto quello di gennaio 2024: " + testo());
    }

    @Test
    void siApreSulPrimoRiquadroCheHaQualcosa() throws Exception {
        prestito("2024-01-10 12:00", "Binance", "USDC", "100", "90");
        restituzione("2024-02-10 12:00", "Binance", "USDC", "100", "95");
        apri();
        assertTrue(p.Carte().get(1).isSelected());
        assertTrue(testo().contains("Con una restituzione"), testo());
    }

    @Test
    void senzaPrestitiSpiegaComeFare() throws Exception {
        riga("2025-01-01 10:00", "Binance", "AC", "", "EUR", "-3000", "BTC", "0.1", "3000");
        apri();
        assertTrue(testo().contains("Nei tuoi movimenti non ci sono prestiti"), testo());
        assertFalse(testo().contains("Prestiti aperti"), "senza dati i riquadri non si vedono");
        premi("Vai alla classificazione");
        assertEquals(List.of("classificazione"), chiesto);
    }

    @Test
    void gliAnniVecchiStannoInUnPulsanteSolo() throws Exception {
        prestito("2019-01-10 12:00", "Binance", "USDC", "100000", "90000");
        for (int anno = 2019; anno <= 2026; anno++) restituzione(anno + "-06-10 12:00", "Binance", "USDC", "10", "9");
        apri();
        carta(2);
        premi("Prima del 2023 (4)");
        assertEquals(4, p.Elenco().getRowCount());
        assertEquals("10/06/2022", cella(0, 0), "prima la più recente");
        premi("2026 (1)");
        assertEquals(1, p.Elenco().getRowCount());
    }

    /** Un prezzo che non si trova non è zero. */
    @Test
    void senzaPrezzoSiLeggeNd() throws Exception {
        prestito("2024-01-10 12:00", "Binance", "ZZDEMO", "1000", "900");
        apri();
        assertEquals("n.d.", cella(0, 6));
        assertTrue(testo().contains("Non c'è un prezzo di adesso per ZZDEMO."), testo());
    }
}
