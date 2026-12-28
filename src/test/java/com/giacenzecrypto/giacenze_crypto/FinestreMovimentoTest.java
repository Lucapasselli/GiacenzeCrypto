package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.*;

import com.giacenzecrypto.giacenze_crypto.Principale_DettaglioVista.Elenco;
import com.giacenzecrypto.giacenze_crypto.Principale_PrezzoVista.*;
import com.giacenzecrypto.giacenze_crypto.Principale_VersioniVista.Campo;
import com.giacenzecrypto.giacenze_crypto.Principale_VersioniVista.Passaggio;
import com.giacenzecrypto.giacenze_crypto.Principale_VersioniVista.Ritorno;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import javax.swing.AbstractButton;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import javax.swing.text.JTextComponent;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Le finestre che si aprono da un movimento: il prezzo ({@link Principale_PrezzoVista}, {@link GUI_ModificaPrezzo}), il dettaglio ({@link Principale_DettaglioVista},
 * {@link GUI_DettaglioTransazione}) e le versioni precedenti ({@link Principale_VersioniVista}, {@link GUI_StoricoMovimento}). Movimenti e prezzi inventati.
 */
class FinestreMovimentoTest {

    @TempDir
    static Path tempDir;
    private TreeMap<String, String[]> mappa;
    private Map<String, String> emoney;
    private String[] compra, scambio, vende;

    @BeforeAll
    static void apre() throws Exception {
        VarStatiche.setWorkingDirectory(tempDir + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
        quota("2025-03-10 13:52:00", "binance", "ETH", "2000");
        quota("2025-03-10 13:53:00", "okx", "ETH", "2010");
        quota("2025-03-10 13:07:00", "bitstamp", "ETH", "1950");
        quota("2025-03-10 13:52:00", "coinbase", "USDC", "0.92");
        quota("2025-01-05 09:00:00", "binance", "ETH", "1498");
        quota("2025-03-11 10:00:00", "binance", "SOL", "128");
        //i cambi già letti oggi: altrimenti il programma li scaricherebbe
        DatabaseH2.Opzioni_Scrivi("Data_TassiCambio_USDEUR", String.valueOf(System.currentTimeMillis()));
        cambi = new TreeMap<>(Prezzi.MappaConversioneUSDEUR);
        for (java.time.LocalDate g = java.time.LocalDate.of(2025, 1, 1); !g.isAfter(java.time.LocalDate.now()); g = g.plusDays(1)) Prezzi.MappaConversioneUSDEUR.put(g.toString(), "0.92");
    }

    @AfterAll
    static void chiude() throws Exception {
        Prezzi.MappaConversioneUSDEUR.clear();
        Prezzi.MappaConversioneUSDEUR.putAll(cambi);
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    private static void quota(String quando, String fonte, String simbolo, String euro) throws Exception {
        try (PreparedStatement p = DatabaseH2.connectionPrezzi.prepareStatement("INSERT INTO PrezziNew (timestamp, exchange, symbol, prezzo, rete, address) VALUES (?, ?, ?, ?, '', '')")) {
            p.setLong(1, FunzioniDate.ConvertiDatainLongSecondo(quando));
            p.setString(2, fonte);
            p.setString(3, simbolo);
            p.setBigDecimal(4, new BigDecimal(euro));
            p.executeUpdate();
        }
    }

    private static Map<String, String> cambi;
    private static int n = 0;

    private static String[] riga(String data, String cat, String tipo, String esce, String qe, String entra, String qn, String euro) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = data.replaceAll("[-: ]", "") + "00_Kraken_1_" + ++n + "_" + cat;
        v[1] = data;
        v[3] = "Kraken";
        v[4] = "Principale";
        v[5] = tipo;
        v[8] = esce;
        v[9] = esce.isEmpty() ? "" : esce.equals("EUR") || esce.equals("USD") ? "FIAT" : "Crypto";
        v[10] = qe;
        v[11] = entra;
        v[12] = entra.isEmpty() ? "" : entra.equals("EUR") ? "FIAT" : "Crypto";
        v[13] = qn;
        v[15] = euro;
        v[22] = "A";
        v[32] = "SI";
        Principale.MappaCryptoWallet.put(v[0], v);
        return v;
    }

    @BeforeEach
    void archivio() {
        mappa = new TreeMap<>(Principale.MappaCryptoWallet);
        emoney = new TreeMap<>(Principale.Mappa_EMoney);
        Principale.MappaCryptoWallet.clear();
        MovimentiStorico.AzzeraBuffer();
        //USDC è un E-Money Token: lo scambio realizza, e il suo prezzo sposta la plusvalenza anche sulla vendita di dopo
        Principale.Mappa_EMoney.put("USDC", "2024-07-01");
        compra = riga("2025-01-05 09:00", "AC", "ACQUISTO CRYPTO", "EUR", "-1500", "ETH", "1", "1500.00");
        scambio = riga("2025-03-10 13:52", "SC", "SCAMBIO CRYPTO", "ETH", "-1", "USDC", "2180", "2005.60");
        scambio[40] = "USDC|" + Principale_PrezzoVista.Istante(scambio) + "|0.92|coinbase";
        vende = riga("2025-04-02 18:00", "VC", "VENDITA CRYPTO", "USDC", "-2180", "EUR", "2010", "2010.00");
        Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        Principale_PrezzoVista.durata = 0;
    }

    @AfterEach
    void rimette() {
        Principale.MappaCryptoWallet.clear();
        Principale.MappaCryptoWallet.putAll(mappa);
        Principale.Mappa_EMoney.clear();
        Principale.Mappa_EMoney.putAll(emoney);
        MovimentiStorico.AzzeraBuffer();
        Principale.TabellaCryptodaAggiornare = false;
        Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
    }

    private static Domanda domanda(String id) {
        return Principale_PrezzoVista.DiMovimento(id).Leggi();
    }

    private static Prezzo di(Domanda d, String fonte) {
        return d.prezzi.stream().filter(p -> p.fonte().equals(fonte)).findFirst().orElseThrow();
    }

    // ------------------------------------------------------------------------------------------------ prezzi trovati

    @Test
    void iPrezziPiuViciniVengonoPrimaEQuelliLontaniSiSegnalano() {
        Domanda d = domanda(scambio[0]);
        assertEquals(List.of("binance", "coinbase", "okx", "bitstamp"), d.prezzi.stream().map(Prezzo::fonte).toList());
        assertEquals(List.of("Stesso minuto", "Stesso minuto", "1 minuto dopo", "45 minuti prima"), d.prezzi.stream().map(Prezzo::Quando).toList());
        assertEquals(List.of(false, false, false, true), d.prezzi.stream().map(Prezzo::Lontano).toList());
        assertEquals(new BigDecimal("2010.00"), di(d, "okx").valore());
        assertTrue(d.InUso(di(d, "coinbase")));
        assertFalse(d.InUso(di(d, "binance")));
        assertEquals("2010.00", di(d, "okx").Scegli().valore());
        assertEquals("ETH|" + FunzioniDate.ConvertiDatainLongSecondo("2025-03-10 13:53:00") + "|2010|okx", di(d, "okx").Scegli().riferimento().replace("2010.0|", "2010|"));
    }

    /** B39: la quantità che esce è negativa, il valore no. */
    @Test
    void unAcquistoPagatoInDollariHaUnValorePositivo() {
        String[] v = riga("2025-03-11 10:00", "AC", "ACQUISTO CRYPTO", "USD", "-1000", "SOL", "7", "900.00");
        Domanda d = domanda(v[0]);
        Prezzo p = di(d, "bancaditalia");
        assertEquals(new BigDecimal("920.00"), p.valore());
        assertEquals("Cambio del giorno", p.Quando());
    }

    @Test
    void gliEuroDelMovimentoSonoIlPrimoPrezzo() {
        Domanda d = domanda(compra[0]);
        assertEquals(Grana.EURO, d.prezzi.get(0).grana());
        assertEquals(new BigDecimal("1500.00"), d.prezzi.get(0).valore());
        assertEquals("EUR|" + d.istante + "|1|", d.prezzi.get(0).Scegli().riferimento());
    }

    /** I secondi del movimento stanno nell'ID, e un deposito rinominato con la tilde non deve finire al 1970. */
    @Test
    void lIstanteSiLeggeAncheSeLIdNonComincaConLaData() {
        String[] v = scambio.clone();
        assertEquals("2025-03-10 13:52:00", FunzioniDate.ConvertiDatadaLongAlSecondo(Principale_PrezzoVista.Istante(v)));
        v[0] = "20250310135247_Kraken_1_1_DC";
        assertEquals("2025-03-10 13:52:47", FunzioniDate.ConvertiDatadaLongAlSecondo(Principale_PrezzoVista.Istante(v)));
        v[0] = "~" + v[0];
        assertEquals("2025-03-10 13:52:00", FunzioniDate.ConvertiDatadaLongAlSecondo(Principale_PrezzoVista.Istante(v)));
    }

    @Test
    void leMoneteRicevuteNonCambiano() {
        Moneta m = new Moneta();
        m.Moneta = "ETH";
        m.Qta = "0.5";
        m.Tipo = "Crypto";
        m.MonetaAddress = "0x1";
        Domanda d = Principale_PrezzoVista.DiMonete(Uso.MONETA, m, null, new Prezzi.InfoPrezzo(null, "", 0, new BigDecimal("1000"), null, "ETH"), FunzioniDate.ConvertiDatainLongSecondo("2025-03-10 13:52:00") + 123, null, "qui").Leggi();
        assertEquals("0x1", m.MonetaAddress);
        assertEquals(0, d.istante % 1000);
        assertEquals(new BigDecimal("1000.00"), di(d, "binance").valore());
    }

    // ------------------------------------------------------------------------------------------------ importo scritto

    /** B40: il punto e la virgola separano i decimali. */
    @Test
    void lImportoSiLeggeConIDecimali() {
        Domanda d = domanda(scambio[0]);
        Gamba eth = d.DaPrezzare().get(0);
        assertNull(d.Leggi(" ", null, false));
        assertEquals(new BigDecimal("1.71"), d.Leggi("1.710", null, false).valore());
        assertEquals(new BigDecimal("1234.57"), d.Leggi("1234,567", null, false).valore());
        assertEquals(new BigDecimal("1710.50"), d.Leggi("1.710,5 €", null, false).valore());
        assertEquals("1.710,00 € in tutto, cioè 1.710,00 € per 1 ETH.", d.Racconta(d.Leggi("1710", null, false)));
        assertEquals("Vale zero.", d.Racconta(d.Leggi("0", null, false)));
        assertFalse(d.Leggi("-5", null, false).Buono());
        assertFalse(d.Leggi("mille", eth, false).Buono());
        d.dollaro = new BigDecimal("0.9");
        assertEquals(new BigDecimal("1800.00"), d.Leggi("2000", eth, true).valore());
        d.dollaro = null;
        assertFalse(d.Leggi("2000", eth, true).Buono());
    }

    @Test
    void ilPrezzoDiUnaMonetaTieneTuttiIDecimali() {
        assertEquals(new BigDecimal("0.00001234"), FormatoNumeri.LeggiPrezzo("0,00001234"));
        assertEquals(new BigDecimal("0.0123"), FormatoNumeri.LeggiPrezzo("0.0123"));
        assertEquals(new BigDecimal("74630.05"), FormatoNumeri.LeggiPrezzo("74.630,05"));
        assertEquals(new BigDecimal("1.710"), FormatoNumeri.LeggiPrezzo("1.710"));
        assertEquals(new BigDecimal("0.500"), FormatoNumeri.LeggiPrezzo("0.500"));
        for (String no : new String[] {"", "-1", "1,2,3", "1.23.4", "abc", "1.710.5"}) assertNull(FormatoNumeri.LeggiPrezzo(no), no);
    }

    /** Per una moneta a una data torna il prezzo di una come è stato scritto: ricavarlo dal valore al centesimo lo cambierebbe. */
    @Test
    void aUnaDataTornaIlPrezzoDiUnaComEScritto() {
        Moneta m = new Moneta();
        m.Moneta = "ETH";
        m.Qta = "0.2146";
        m.Tipo = "Crypto";
        Domanda d = Principale_PrezzoVista.DiMonete(Uso.MONETA, m, null, new Prezzi.InfoPrezzo(null, "", 0, BigDecimal.ZERO, null, "ETH"), FunzioniDate.ConvertiDatainLongSecondo("2025-03-10 13:52:00"), null, "qui");
        Scelta s = d.Scegli(d.Leggi("1.999,123456", d.gambe.get(0), false));
        assertEquals("ETH|" + d.istante + "|1999.123456|Personalizzato", s.riferimento());
        assertEquals("429.01", s.valore());
        assertEquals(Principale_PrezzoVista.A_MANO, d.Scegli(d.Leggi("429", null, false)).riferimento());
        assertEquals(Principale_PrezzoVista.A_MANO, domanda(scambio[0]).Scegli(new Scritto(BigDecimal.TEN, d.gambe.get(0), BigDecimal.TEN, "")).riferimento(), "di un movimento resta scritto il valore");
    }

    // ------------------------------------------------------------------------------------------------ che cosa cambia

    @Test
    void laProvaDiceCheCosaCambiaENonLasciaTracce() {
        String[][] prima = Principale.MappaCryptoWallet.values().stream().map(String[]::clone).toArray(String[][]::new);
        Effetto e = Principale_PrezzoVista.Prova(scambio[0], Principale_PrezzoVista.Campi(new Scelta("2010.00", "ETH|1|2010|okx")));
        assertEquals(new BigDecimal("505.60"), e.prima());
        assertEquals(new BigDecimal("510.00"), e.dopo());
        assertEquals(1, e.altri().size());
        assertEquals(vende[0], e.altri().get(0).id());
        assertEquals(new BigDecimal("4.40"), e.altri().get(0).prima());
        assertEquals(0, e.altri().get(0).dopo().signum());
        assertTrue(e.Anni().isEmpty(), "quello che si sposta da un movimento all'altro non cambia il totale dell'anno");
        int i = 0;
        for (String[] v : Principale.MappaCryptoWallet.values()) assertArrayEquals(prima[i++], v);
        assertFalse(Calcoli_PlusvalenzeNew.PassataNecessaria());
    }

    @Test
    void anchePropriaUnaProvaCheFallisceRimetteTutto() {
        String[] prima = scambio.clone();
        assertThrows(IllegalStateException.class, () -> Calcoli_PlusvalenzeNew.ProvaMovimento(scambio[0], Map.of(15, "1.00"), () -> {
            throw new IllegalStateException("prova");
        }));
        assertArrayEquals(prima, scambio);
    }

    // ------------------------------------------------------------------------------------------------ versioni precedenti

    /** Una versione salvata, com'era prima: {@code campi} sono posizione e valore di allora. */
    private static void versione(String[] viva, long quando, String operazione, Object... campi) {
        String[] v = viva.clone();
        for (int i = 0; i < campi.length; i += 2) v[(int) campi[i]] = (String) campi[i + 1];
        MovimentiStorico.AccodaModifica(MovimentiStorico.AssicuraLignaggio(viva), viva[0], v[0], Importazioni.SerializzaRiga(v), operazione, quando);
    }

    private static List<Passaggio> passaggi(String[] v) {
        return Principale_VersioniVista.Leggi(MovimentiStorico.Versioni(MovimentiStorico.LignaggioDi(v[0])), v);
    }

    @Test
    void ogniPassaggioDiceSoloQuelloCheHaCambiato() {
        versione(scambio, 1000, MovimentiStorico.OP_IN_PLACE, 10, "-0.9", 15, "1990.00");
        versione(scambio, 2000, MovimentiStorico.OP_PREZZO, 15, "1990.00");
        versione(scambio, 3000, MovimentiStorico.OP_NOTE, 21, "vecchia<br>nota");
        List<Passaggio> l = passaggi(scambio);
        assertEquals(List.of("Note", "Prezzo", "Quantità"), l.stream().map(Passaggio::Titolo).toList(), "dal più recente");
        assertEquals(List.of(Campo.VALORE), l.get(1).Cambiati().stream().map(Principale_VersioniVista.Diverso::campo).toList());
        assertEquals("1.990,00 €", l.get(1).Cambiati().get(0).prima());
        assertEquals("2.005,60 €", l.get(1).Cambiati().get(0).dopo());
        assertEquals("vecchia\nnota", l.get(0).Cambiati().get(0).prima());
        assertEquals("Hai cambiato le note", l.get(0).Frase());
    }

    /** B43: le righe di un'unione hanno la stessa data e la stessa operazione. */
    @Test
    void unUnioneEUnPassaggioSoloConTutteLeSueRighe() {
        String unione = Principale_Movimenti_SeparaUnisci.OP_UNIONE;
        versione(vende, 5001, unione, 0, "20250402170000_Kraken_1_90_VC", 1, "2025-04-02 17:00", 10, "-1000");
        versione(vende, 5000, unione, 0, "20250402180000_Kraken_1_91_VC", 10, "-1180");
        versione(vende, 9000, MovimentiStorico.OP_PREZZO, 15, "2000.00");
        List<Passaggio> l = passaggi(vende);
        assertEquals(2, l.size());
        assertTrue(l.get(1).Unione());
        assertEquals("Unione di 2 movimenti", l.get(1).Titolo());
        assertEquals(List.of("-1000", "-1180"), l.get(1).prima().stream().map(v -> v[10]).toList(), "dalla più vecchia");
        assertEquals("2000.00", l.get(1).dopo()[15], "il dopo è la versione successiva, non un'altra riga dell'unione");
        assertFalse(Principale_VersioniVista.Torna(l.get(1), vende).Possibile());
    }

    /** B44: il valore resta lo stesso. */
    @Test
    void cambiareSoloLaFonteDelPrezzoSiVede() {
        versione(scambio, 1000, MovimentiStorico.OP_PREZZO, 40, "ETH|1741602000000|2005.6|binance");
        Passaggio p = passaggi(scambio).get(0);
        assertEquals(List.of(Campo.FONTE), p.Cambiati().stream().map(Principale_VersioniVista.Diverso::campo).toList());
        assertTrue(p.Cambiati().get(0).prima().startsWith("Binance, 1 ETH a 2.005,60 €"), p.Cambiati().get(0).prima());
        assertTrue(p.Cambiati().get(0).dopo().startsWith("Coinbase, 1 USDC a 0,92 €"), p.Cambiati().get(0).dopo());
    }

    @Test
    void rimettereRiportaSoloICampiDiQuelPassaggio() {
        versione(scambio, 1000, MovimentiStorico.OP_PREZZO, 15, "1990.00", 40, "ETH|1|1990|okx", 21, "");
        scambio[21] = "scritta dopo";
        Ritorno r = Principale_VersioniVista.Torna(passaggi(scambio).get(0), scambio);
        assertTrue(r.Possibile(), r.motivo());
        assertEquals("Rimetti il prezzo di prima", r.Pulsante());
        assertEquals(Map.of(15, "1990.00", 40, "ETH|1|1990|okx"), r.valori());
        Principale_VersioniVista.Rimetti(scambio, r);
        assertEquals("1990.00", scambio[15]);
        assertEquals("scritta dopo", scambio[21]);
        List<Passaggio> l = passaggi(scambio);
        assertEquals("Hai rimesso com'era prima", l.get(0).Frase());
        assertTrue(Principale_VersioniVista.Torna(l.get(0), scambio).Possibile(), "si torna indietro anche da questa");
        assertEquals("Il movimento è già com'era prima di questo passaggio.", Principale_VersioniVista.Torna(l.get(1), scambio).motivo());
    }

    @Test
    void nonSiRimetteQuelloCheToccaIdOAltriMovimenti() {
        versione(scambio, 1000, "ModificaMovimento", 0, "20250310090700_Kraken_1_77_SC", 1, "2025-03-10 09:07", 15, "1.00");
        assertTrue(Principale_VersioniVista.Torna(passaggi(scambio).get(0), scambio).motivo().contains("usa Modifica"));
        versione(vende, 1000, MovimentiStorico.OP_IN_PLACE, 10, "-2000");
        assertTrue(Principale_VersioniVista.Torna(passaggi(vende).get(0), vende).Possibile());
        vende[20] = scambio[0];
        assertTrue(Principale_VersioniVista.Torna(passaggi(vende).get(0), vende).motivo().contains("legata ad altri movimenti"));
        versione(compra, 1000, MovimentiStorico.OP_IN_PLACE, 11, "WETH", 13, "2");
        assertTrue(Principale_VersioniVista.Torna(passaggi(compra).get(0), compra).motivo().contains("anche la moneta"));
        assertEquals("Il movimento non c'è più.", Principale_VersioniVista.Torna(passaggi(compra).get(0), null).motivo());
    }

    /** Una classificazione non lascia versioni: non deve sembrare parte del prezzo cambiato prima, né impedire di rimetterlo. */
    @Test
    void laClassificazioneFattaDopoNonSiConfondeConIlPrezzo() {
        String[] v = riga("2025-05-01 10:00", "PC", "PRELIEVO CRYPTO", "ETH", "-0.1", "", "", "200.00");
        versione(v, 1000, MovimentiStorico.OP_PREZZO, 15, "190.00");
        v[5] = "TRASFERIMENTO TRA WALLET";
        v[18] = "PTW - Trasferimento tra Wallet di proprietà (no plusvalenza)";
        v[20] = scambio[0];
        Passaggio p = passaggi(v).get(0);
        assertEquals("Prezzo", p.Titolo());
        assertTrue(Principale_VersioniVista.Torna(p, v).Possibile());
        assertTrue(Principale_VersioniVista.Confronta(p.prima().get(0), v, true).stream().anyMatch(d -> d.campo() == Campo.CLASSIFICAZIONE), "in Tutto il movimento c'è");
    }

    // ------------------------------------------------------------------------------------------------ dettaglio

    @Test
    void precedenteESuccessivoSeguonoLaTabella() {
        DefaultTableModel m = new DefaultTableModel(new Object[][] {{vende[0]}, {compra[0]}, {"non c'è più"}, {scambio[0]}}, new Object[] {"ID"});
        JTable t = new JTable(m);
        t.setAutoCreateRowSorter(true);
        Elenco e = Elenco.DallaTabella(t, r -> (String) m.getValueAt(r, 0), compra[0]);
        assertEquals("2 di 3", e.Posto());
        assertEquals(scambio[0], e.Vai(1));
        assertNull(e.Vai(1));
        assertFalse(e.Ce(1));
        assertEquals(compra[0], e.Vai(-1));
        Principale.MappaCryptoWallet.remove(scambio[0]);
        assertFalse(e.Ce(1), "un movimento cancellato si salta");
        assertEquals("1 di 2", Elenco.DallaTabella(t, null, compra[0]).Posto(), "senza la colonna dell'ID si scorre l'archivio");
        e.VaiA("un altro");
        assertEquals("un altro", e.Adesso());
    }

    @Test
    void tuttiIDatiSonoTestoSemplice() {
        scambio[21] = "prima<br>seconda";
        scambio[11] = "<img src='http://sito.example/x.png'>";
        List<String[]> l = Principale_DettaglioVista.TuttiIDati(scambio, new String[] {null, "12.5"});
        assertTrue(l.stream().noneMatch(r -> r[1].toLowerCase().contains("<html")), "niente celle da interpretare");
        assertTrue(l.stream().anyMatch(r -> r[0].equals("Note") && r[1].equals("prima\nseconda")));
        assertTrue(l.stream().anyMatch(r -> r[0].equals("Entra") && r[1].contains("<img")));
        assertEquals(scambio[0], l.get(l.size() - 1)[1]);
    }

    // ------------------------------------------------------------------------------------------------ i pannelli

    private static void sullEdt(Runnable r) throws Exception {
        Throwable[] e = new Throwable[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                r.run();
            } catch (Throwable x) {
                e[0] = x;
            }
        });
        if (e[0] instanceof Error x) throw x;
        if (e[0] != null) throw new RuntimeException(e[0]);
    }

    private static String testi(Component c) {
        StringBuilder s = new StringBuilder();
        if (!c.isVisible()) return "";
        if (c instanceof JLabel l && l.getText() != null) s.append(l.getText()).append('\n');
        else if (c instanceof JTextComponent t) s.append(t.getText()).append('\n');
        else if (c instanceof AbstractButton b) s.append(b.getText()).append('\n');
        else if (c instanceof JTable t) for (int r = 0; r < t.getRowCount(); r++) for (int k = 0; k < t.getColumnCount(); k++) s.append(t.getValueAt(r, k)).append('\n');
        if (c instanceof Container k) for (Component x : k.getComponents()) s.append(testi(x));
        return s.toString();
    }

    private final List<Scelta> usate = new ArrayList<>();

    private GUI_ModificaPrezzo.Pannello prezzo(Domanda d, List<String> rt) {
        return new GUI_ModificaPrezzo.Pannello(d, rt, List.of(), new GUI_ModificaPrezzo.Azioni() {
            @Override
            public void CercaOvunque() {
            }

            @Override
            public void Pool() {
            }

            @Override
            public void Usa(Scelta s) {
                usate.add(s);
            }

            @Override
            public void Annulla() {
            }
        });
    }

    @Test
    void nellaFinestraDelPrezzoRigaEImportoSiEscludono() throws Exception {
        Domanda d = domanda(scambio[0]);
        sullEdt(() -> {
            GUI_ModificaPrezzo.Pannello p = prezzo(d, List.of("2025"));
            assertFalse(p.usa.isEnabled(), "senza una scelta non si conferma");
            p.tabella.setRowSelectionInterval(0, 0);
            p.MostraEffetto(false);
            assertTrue(p.usa.isEnabled());
            assertTrue(testi(p.Scelto()).contains("2.000,00 €"));
            assertTrue(testi(p.Effetto()).contains("505,60 €") && testi(p.Effetto()).contains("Il totale di ogni anno resta com'è."), testi(p.Effetto()));
            NumeroDubbio.Domanda finestra = NumeroDubbio.domanda;
            try {
                p.importo.setText("1.710");
                p.MostraEffetto(false);
                assertEquals(-1, p.tabella.getSelectedRow());
                assertTrue(testi(p.Scelto()).contains("1,71 €"));
                NumeroDubbio.domanda = (scritto, decimali, intero, sopra) -> NumeroDubbio.Scelta.NESSUNA;
                p.usa.doClick(0);
                assertEquals("1.710", p.importo.getText());
                NumeroDubbio.domanda = (scritto, decimali, intero, sopra) -> NumeroDubbio.Scelta.INTERO;
                p.usa.doClick(0);
                assertTrue(usate.isEmpty(), "il numero non è quello letto prima: si rivede che cosa cambia");
                NumeroDubbio.domanda = (scritto, decimali, intero, sopra) -> {
                    throw new AssertionError("la domanda non si ripete");
                };
                assertTrue(testi(p.Scelto()).contains("1.710,00 €"));
                p.usa.doClick(0);
            } finally {
                NumeroDubbio.domanda = finestra;
            }
            assertEquals(new Scelta("1710.00", Principale_PrezzoVista.A_MANO), usate.get(0));
            p.importo.setText("?");
            assertFalse(p.usa.isEnabled());
            int inUso = p.tabella.convertRowIndexToView(d.prezzi.indexOf(di(d, "coinbase")));
            p.tabella.setRowSelectionInterval(inUso, inUso);
            assertFalse(p.usa.isEnabled(), "quello già in uso non si riscrive");
        });
        assertEquals("2005.60", scambio[15], "la finestra da sola non scrive niente");
    }

    @Test
    void unAnnoPresentatoSiDice() throws Exception {
        String[] v = riga("2025-06-01 08:00", "RW", "AIRDROP", "", "", "PREMIO", "100", "0.00");
        v[32] = "NO";
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        //senza cercarlo: nessuna fonte lo conosce, e le prove non vanno in rete
        Domanda d = Principale_PrezzoVista.DiMovimento(v[0]);
        assertTrue(d.Manca());
        sullEdt(() -> {
            GUI_ModificaPrezzo.Pannello p = prezzo(d, List.of("2025"));
            assertTrue(testi(p).contains("Nessun prezzo trovato"));
            p.importo.setText("25");
            p.MostraEffetto(false);
            assertTrue(testi(p.Effetto()).contains("Hai già presentato il 2025"), testi(p.Effetto()));
            p.zero.doClick(0);
            p.usa.doClick(0);
        });
        assertEquals(new Scelta("0.00", Principale_PrezzoVista.A_MANO), usate.get(0));
    }

    /** B41: due dettagli aperti insieme lavorano ognuno sul suo movimento. */
    @Test
    void ogniDettaglioHaIlSuoMovimento() throws Exception {
        List<String> chiesti = new ArrayList<>();
        sullEdt(() -> {
            GUI_DettaglioTransazione.Pannello a = dettaglio(Elenco.Archivio(scambio[0]), false, chiesti), b = dettaglio(Elenco.Archivio(compra[0]), false, chiesti);
            b.successivo.doClick(0);
            a.modifica.doClick(0);
            a.prezzo.doClick(0);
            a.blockchain.doClick(0);
            assertEquals("2 di 3", b.Posto());
            assertEquals("Scambio crypto", a.Titolo());
            assertTrue(testi(a.Breve()).contains("Costo dei lotti usati"));
        });
        assertEquals(List.of("modifica " + scambio[0], "prezzo " + scambio[0], "blockchain " + scambio[0]), chiesti);
    }

    @Test
    void ilDettaglioInSolaLetturaNonModifica() throws Exception {
        MovimentiStorico.AccodaPrimaDiModificare(scambio, MovimentiStorico.OP_NOTE);
        sullEdt(() -> {
            String t = testi(dettaglio(Elenco.Archivio(scambio[0]), true, new ArrayList<>()));
            assertTrue(t.contains("si può solo guardare"));
            assertFalse(t.contains("Modifica il movimento"));
            assertTrue(t.contains("Versioni"));
            GUI_StoricoMovimento.Pannello p = new GUI_StoricoMovimento.Pannello(scambio[0], true, List.of(), List.of(), () -> { }, () -> { });
            assertNull(p.rimetti);
        });
    }

    private static GUI_DettaglioTransazione.Pannello dettaglio(Elenco e, boolean solaLettura, List<String> chiesti) {
        return new GUI_DettaglioTransazione.Pannello(e, solaLettura, new GUI_DettaglioTransazione.Azioni() {
            @Override
            public void Modifica(String id) {
                chiesti.add("modifica " + id);
            }

            @Override
            public void Prezzo(String id) {
                chiesti.add("prezzo " + id);
            }

            @Override
            public void Versioni(String id) {
                chiesti.add("versioni " + id);
            }

            @Override
            public void LiFo(String id) {
                chiesti.add("lifo " + id);
            }

            @Override
            public void Blockchain(String id) {
                chiesti.add("blockchain " + id);
            }

            @Override
            public void Menu(JTable t, MouseEvent evento, String id) {
                chiesti.add("menu " + id);
            }
        });
    }

    @Test
    void leVersioniSiRimettonoDallaFinestra() throws Exception {
        versione(scambio, 1000, MovimentiStorico.OP_PREZZO, 15, "2010.00", 40, "ETH|1|2010|okx");
        int[] cambiati = new int[1];
        sullEdt(() -> {
            GUI_StoricoMovimento.Pannello p = new GUI_StoricoMovimento.Pannello(scambio[0], false, List.of(), List.of(), () -> cambiati[0]++, () -> { });
            assertEquals(3, p.elenco.getModel().getSize(), "adesso, il prezzo e l'inizio");
            assertEquals("Rimetti il prezzo di prima", p.rimetti.getText());
            assertTrue(testi(p).contains("510,00 €"), "si vede che cosa cambia");
            p.rimetti.doClick(0);
            assertEquals(4, p.elenco.getModel().getSize());
        });
        assertEquals(1, cambiati[0]);
        assertEquals("2010.00", scambio[15]);
        assertTrue(Principale.TabellaCryptodaAggiornare, "le tabelle si rileggono");
    }
}
