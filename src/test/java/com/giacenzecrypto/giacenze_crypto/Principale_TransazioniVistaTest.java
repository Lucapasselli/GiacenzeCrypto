package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.*;

import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Fatto;
import com.giacenzecrypto.giacenze_crypto.Principale_TransazioniVista.*;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseEvent;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import javax.swing.AbstractButton;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import javax.swing.text.JTextComponent;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * La scheda <i>Transazioni Crypto</i> ({@link Principale_TransazioniVista}, {@link Principale_Transazioni_Maschera}): che cosa racconta di un
 * movimento, i riquadri, la selezione che si ritrova, la scheda che si sposta, il disegno che non tocca i valori. Movimenti inventati, motore vero.
 */
class Principale_TransazioniVistaTest {

    @TempDir
    static Path tempDir;

    private static final String META = "0x1111111111111111111111111111111111111111 (ETH)";

    private TreeMap<String, String[]> mappaOriginale;
    private String temaOriginale;
    private Principale_Transazioni_Maschera m;
    private Principale_Transazioni_Maschera.Componenti c;
    private final List<String> chiesto = new ArrayList<>();
    private int n;

    @BeforeAll
    static void apre() {
        VarStatiche.setWorkingDirectory(tempDir + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
        VarCondivise.CompilaMappaChain();
        VarCondivise.CompilaMappaRetiSupportate();
        DatabaseH2.Pers_Opzioni_Scrivi("PlusXWallet", "NO");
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
        temaOriginale = Principale.tema;
        Principale.tema = "Chiaro";
        Principale.MappaCryptoWallet = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        Principale.Mappa_EMoney.clear();
        DatabaseH2.Pers_Opzioni_Scrivi("PL_CosiderareMovimentiNC", "SI");
        for (String o : new String[] {Principale_Transazioni_Maschera.OPZIONE_POSIZIONE, Principale_Transazioni_Maschera.OPZIONE_NASCOSTA, Principale_CommissioniInRiga.OPZIONE}) DatabaseH2.Pers_Opzioni_CancellaOpzione(o);
        Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
        n = 0;
    }

    @AfterEach
    void rimette() {
        Principale.MappaCryptoWallet = mappaOriginale;
        Principale.tema = temaOriginale;
        Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
        if (c != null) Tabelle.Tabelle_Rilascia(c.elenco);
    }

    // ------------------------------------------------------------------------------------------------ dati

    private String[] riga(String data, String wallet, String categoria, String descrizione, String mu, String qu, String me, String qe, String valore) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = data.replaceAll("[^0-9]", "") + "00_" + wallet.replaceAll("\\W", "") + "_" + String.format("%02d", ++n) + "_1_" + categoria;
        v[1] = data;
        v[3] = wallet;
        v[4] = "Principale";
        v[5] = descrizione;
        v[8] = mu;
        v[9] = mu.isEmpty() ? "" : mu.equals("EUR") ? "FIAT" : "Crypto";
        v[10] = qu;
        v[11] = me;
        v[12] = me.isEmpty() ? "" : me.equals("EUR") ? "FIAT" : "Crypto";
        v[13] = qe;
        v[15] = valore;
        v[19] = "0.00";
        v[22] = "A";
        v[32] = "SI";
        Principale.MappaCryptoWallet.put(v[0], v);
        return v;
    }

    private String[] compra(String data, String moneta, String qta, String euro) {
        return riga(data, "Binance", "AC", "ACQUISTO CRYPTO", "EUR", "-" + euro, moneta, qta, euro);
    }

    private static List<String> righe(Conto k) {
        return k.righe().stream().map(r -> r.nome() + " " + r.valore()).toList();
    }

    private static String fatti(List<Fatto> l) {
        return l.stream().map(f -> f.titolo() + " / " + f.testo()).collect(Collectors.joining(" | "));
    }

    // ------------------------------------------------------------------------------------------------ che cosa racconta

    @Test
    void ilContoDiUnaVenditaEQuelloDelMotoreConISuoiLotti() {
        String[] primo = compra("2024-01-10 10:00", "BTC", "0.1", "3000"), secondo = compra("2024-05-10 10:00", "BTC", "0.02", "1100");
        String[] vendita = riga("2024-09-10 10:00", "Binance", "VC", "VENDITA CRYPTO", "BTC", "-0.05", "EUR", "2700", "2700");
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        Conto k = Principale_TransazioniVista.Conto(vendita);
        assertEquals("Come nasce la plusvalenza", k.titolo());
        assertEquals(List.of("Corrispettivo 2.700,00 €", "Costo dei lotti usati -2.000,00 €", "Plusvalenza 700,00 €"), righe(k));
        assertTrue(k.lotti());
        List<Lotto> l = Principale_TransazioniVista.Lotti(vendita);
        assertEquals(List.of(secondo[0], primo[0]), l.stream().map(Lotto::id).toList(), "dal più recente");
        assertEquals("0,02", l.get(0).quantita());
        assertEquals("È un acquisto / Il costo di carico è quello che hai speso, 3.000,00 €.", fatti(Principale_TransazioniVista.Conto(primo).fatti()));
    }

    @Test
    void unoScambioCheNonRealizzaDiceDoveVaIlCosto() {
        compra("2024-01-10 10:00", "BTC", "0.1", "3000");
        String[] scambio = riga("2024-09-10 10:00", "Binance", "SC", "SCAMBIO CRYPTO", "BTC", "-0.1", "ETH", "2", "5000");
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        Conto k = Principale_TransazioniVista.Conto(scambio);
        assertEquals("Perché non c'è plusvalenza", k.titolo());
        assertEquals("È uno scambio che non realizza / Il costo di carico, 3.000,00 €, passa da BTC a ETH.", fatti(k.fatti()));
        assertEquals("nessuna", Principale_TransazioniVista.Dati(scambio).get(1).valore());
        assertEquals("Prezzo di 1 ETH", Principale_TransazioniVista.Dati(scambio).get(2).nome());
        assertEquals("2.500,00 €", Principale_TransazioniVista.Dati(scambio).get(2).valore());
    }

    @Test
    void unaVenditaOltreLaGiacenzaDiceQuantoManca() {
        compra("2024-01-10 10:00", "SOL", "10", "500");
        String[] vendita = riga("2024-09-10 10:00", "Binance", "VC", "VENDITA CRYPTO", "SOL", "-12", "EUR", "1200", "1200");
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        assertEquals(Principale_TransazioniVista.MANCA_COSTO, Principale_TransazioniVista.DaSistemare(vendita));
        assertTrue(fatti(Principale_TransazioniVista.Conto(vendita).fatti()).contains("Per 2 SOL il LiFo non trova da dove arriva.\nQuella parte conta a costo zero."), fatti(Principale_TransazioniVista.Conto(vendita).fatti()));
    }

    @Test
    void quelloCheMancaSiSpiegaConIlSuoEffetto() {
        String[] deposito = riga("2024-02-10 10:00", META, "DC", "DEPOSITO CRYPTO", "", "", "ETH", "0.2", "500"), prelievo = riga("2024-03-10 10:00", META, "PC", "PRELIEVO CRYPTO", "ETH", "-0.1", "", "", "300");
        String[] premio = riga("2024-04-10 10:00", META, "RW", "AIRDROP", "", "", "NUOVO", "1000", "0.00");
        premio[32] = "NO";
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        assertEquals("Finché non lo classifichi", Principale_TransazioniVista.Conto(deposito).titolo());
        assertTrue(fatti(Principale_TransazioniVista.Conto(deposito).fatti()).startsWith("Vale come un deposito a costo zero"));
        assertTrue(fatti(Principale_TransazioniVista.Conto(prelievo).fatti()).startsWith("Vale come una cessione"));
        assertEquals("Corrispettivo 300,00 €", righe(Principale_TransazioniVista.Conto(prelievo)).get(0));
        assertEquals(Principale_TransazioniVista.SENZA_PREZZO, Principale_TransazioniVista.DaSistemare(premio));
        assertEquals("manca", Principale_TransazioniVista.Dati(premio).get(0).valore());
        DatabaseH2.Pers_Opzioni_Scrivi("PL_CosiderareMovimentiNC", "NO");
        assertTrue(fatti(Principale_TransazioniVista.Conto(deposito).fatti()).startsWith("Resta fuori dai calcoli"));
        for (String x : new String[] {Principale_TransazioniVista.CLASSIFICARE, Principale_TransazioniVista.SENZA_PREZZO, Principale_TransazioniVista.MANCA_COSTO})
            assertTrue(Principale_TransazioniVista.ColonnaDelProblema(x) > 0);
        assertEquals(-1, Principale_TransazioniVista.ColonnaDelProblema(""));
    }

    @Test
    void ogniMovimentoStaInUnSoloRiquadroEITotaliSonoQuelliDelProgramma() {
        compra("2024-01-10 10:00", "BTC", "0.1", "3000");
        riga("2024-02-10 10:00", "Binance", "RW", "STAKING REWARD", "", "", "DOT", "3", "15");
        riga("2024-02-11 10:00", META, "DC", "DEPOSITO CRYPTO", "", "", "ETH", "0.2", "500");
        riga("2024-03-10 10:00", "Binance", "VC", "VENDITA CRYPTO", "BTC", "-0.05", "EUR", "2000", "2000");
        riga("2024-03-11 10:00", "Binance", "CM", "COMMISSIONI", "DOT", "-1", "", "", "5");
        String[] derivato = riga("2024-04-10 10:00", "OKX", "DC", Derivati.CAMPO5_ACCREDITO, "", "", "USDT", "10", "9");
        derivato[18] = Derivati.CAMPO18_ACCREDITO;
        derivato[Derivati.CAMPO] = Derivati.PNL;
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        Map<Famiglia, Conteggio> k = Principale_TransazioniVista.Conta(Principale.MappaCryptoWallet.values());
        assertEquals(6, k.get(Famiglia.TUTTI).quanti());
        assertEquals(6, k.entrySet().stream().filter(e -> e.getKey() != Famiglia.TUTTI && e.getKey() != Famiglia.SISTEMARE).mapToInt(e -> e.getValue().quanti()).sum());
        assertEquals(1, k.get(Famiglia.SISTEMARE).quanti());
        assertEquals("1 da classificare", k.get(Famiglia.SISTEMARE).Sotto(Famiglia.SISTEMARE));
        assertEquals(1, k.get(Famiglia.DERIVATI).quanti(), "il deposito dei derivati non sta fra i depositi");
        assertEquals("redditi 9,00 €", k.get(Famiglia.DERIVATI).Sotto(Famiglia.DERIVATI));
        assertEquals(0, Principale_PlusvalenzeAliquote.Totali(Principale.MappaCryptoWallet.values()).plusvalenza.compareTo(k.get(Famiglia.TUTTI).plusvalenza()));
        assertTrue(fatti(Principale_TransazioniVista.Conto(derivato).fatti()).startsWith("È un movimento sui derivati"));
    }

    @Test
    void siScriveInItaliano() {
        String[] v = riga("2024-03-10 10:00", META, "SC", "SCAMBIO CRYPTO", "LINK", "-1234.5", "ETH", "0.000000123", "0.05");
        assertEquals("-1.234,5 LINK", Principale_TransazioniVista.Gamba(v, true, true));
        assertEquals("1.234,5 LINK", Principale_TransazioniVista.Gamba(v, true, false));
        assertEquals("Scambio crypto, 1.234,5 LINK con 0,000000123 ETH", Principale_TransazioniVista.Titolo(v));
        assertEquals("0,00001235 €", Principale_TransazioniVista.Unitario(new BigDecimal("0.0000123456"), BigDecimal.ONE));
        assertEquals("-", Principale_TransazioniVista.Unitario(BigDecimal.ZERO, BigDecimal.ONE));
        assertEquals("riga una\nriga due", Principale_TransazioniVista.SenzaHtml("riga una<br>riga <b>due</b>"));
        List<Somma> s = Principale_TransazioniVista.PerMoneta(List.of(v, v));
        assertEquals("ETH", s.get(0).moneta());
        assertEquals(0, new BigDecimal("2469").compareTo(s.get(1).esce()));
    }

    // ------------------------------------------------------------------------------------------------ la scheda

    private void scheda() throws Exception {
        c = new Principale_Transazioni_Maschera.Componenti();
        for (Field f : Principale_Transazioni_Maschera.Componenti.class.getDeclaredFields()) f.set(c, f.getType().getDeclaredConstructor().newInstance());
        c.elenco = new JTable();
        c.elenco.setName("TabellaMovimentiCrypto");
        c.elenco.setModel(new DefaultTableModel(new Object[0][0], nomi()));
        c.elenco.setRowSorter(new TableRowSorter<>((DefaultTableModel) c.elenco.getModel()));
        Tabelle.Tabelle_InizializzaHeader(c.elenco);
        Tabelle.ColoraRigheTabellaCrypto(c.elenco);
        c.scrollElenco.setViewportView(c.elenco);
        c.campi.setModel(new DefaultTableModel(new Object[0][0], new String[] {"Filtra", "Nome", "Valore"}));
        for (Field f : Principale_Transazioni_Maschera.Componenti.class.getDeclaredFields()) if (f.get(c) instanceof javax.swing.JButton b) b.addActionListener(e -> chiesto.add(f.getName()));
        c.salva.setEnabled(false);
        m = Principale_Transazioni_Maschera.Ricostruisci(c, new Principale_Transazioni_Maschera.Azioni() {
            @Override public void Classifica(List<String> id) { chiesto.add("classifica " + id.size()); }
            @Override public void ScriviPrezzo(String id) { chiesto.add("prezzo " + id); }
            @Override public void SaldiNegativi() { chiesto.add("saldi"); }
            @Override public void LiFo(String id) { chiesto.add("lifo " + id); }
            @Override public void Menu(MouseEvent e) { chiesto.add("menu " + c.elenco.rowAtPoint(e.getPoint()) + " " + e.getButton()); }
            @Override public void RiempiCampi() { chiesto.add("campi"); }
            @Override public void MostraMovimento(String id) { chiesto.add("mostra " + id); }
            @Override public void FiltraWallet(String voce) { chiesto.add("wallet " + voce); }
            @Override public void FiltraMoneta(String moneta) { chiesto.add("moneta " + moneta); }
            @Override public List<String> VociWallet() { return List.of("Tutti", "Gruppo : Wallet 05 ( MetaMask )", META); }
            @Override public List<String> VociMoneta() { return List.of("Tutti", "BTC"); }
            @Override public void MostraDaSalvare(Set<String> id) { chiesto.add("da salvare " + id.size()); }
            @Override public void Aliquote() { chiesto.add("aliquote"); }
            @Override public void FiltriCambiati() { chiesto.add("filtri"); }
            @Override public void NascondiScam(boolean si) { chiesto.add("scam " + si); }
            @Override public void CommissioniInRiga(boolean si) { chiesto.add("commissioni " + si); }
            @Override public Map<String, String> Operazioni() { return OperazioniCalcolate.Calcola(Principale.MappaCryptoWallet); }
        });
        LayoutColonneMovimenti.applica(c.elenco, LayoutColonneMovimenti.predefinito().ConCommissioni(Principale_CommissioniInRiga.Attiva()));
        m.ColonneCambiate();
        carica();
    }

    private static String[] nomi() {
        String[] s = new String[LayoutColonneMovimenti.COLONNA_MASSIMA + 1];
        for (int i = 0; i < s.length; i++) s[i] = "Colonna " + i;
        return s;
    }

    private void carica() {
        m.InizioCaricamento(true);
        DefaultTableModel modello = (DefaultTableModel) c.elenco.getModel();
        modello.setRowCount(0);
        List<String[]> l = new ArrayList<>(Principale.MappaCryptoWallet.values());
        boolean accesa = Principale_CommissioniInRiga.Attiva();
        Principale_CommissioniInRiga.Quadro q = Principale_CommissioniInRiga.Calcola(l);
        for (String[] v : l.reversed()) {
            Object[] z = Arrays.copyOf(Funzioni.Converti_String_Object(v), LayoutColonneMovimenti.COLONNA_MASSIMA + 1);
            z[47] = Principale_TransazioniVista.DaSistemare(v);
            z[48] = "";
            if (accesa) Principale_CommissioniInRiga.Completa(z, v, q);
            modello.addRow(z);
        }
        m.RighePronte(q, accesa, (int) l.stream().filter(Principale_FiltriMovimenti::SoloScam).count());
        List<String[]> viste = filtra("");
        if (accesa) l = viste;
        m.Aggiorna(l, l, l.size() + " movimenti", List.of());
        m.FineCaricamento(Map.of(META, "MetaMask, ETH"));
    }

    /** Riapplica i filtri come fa la tabella vera. @return i movimenti delle righe che restano */
    @SuppressWarnings("unchecked")
    private List<String[]> filtra(String ricerca) {
        Tabelle.Tabelle_applyCombinedFilter(c.elenco, (TableRowSorter<DefaultTableModel>) c.elenco.getRowSorter(), ricerca);
        List<String[]> l = new ArrayList<>();
        for (int r = 0; r < c.elenco.getRowCount(); r++) l.add(Principale.MappaCryptoWallet.get(String.valueOf(c.elenco.getModel().getValueAt(c.elenco.convertRowIndexToModel(r), 0))));
        return l;
    }

    private static String testo(Container x) {
        StringBuilder s = new StringBuilder();
        for (Component k : x.getComponents()) {
            if (k instanceof JLabel l && l.getText() != null) s.append(l.getText()).append('\n');
            if (k instanceof AbstractButton b && b.getText() != null) s.append(b.getText()).append('\n');
            if (k instanceof JTextComponent t) s.append(t.getText()).append('\n');
            if (k instanceof Container altro) s.append(testo(altro));
        }
        return s.toString();
    }

    private static AbstractButton bottone(Container x, String inizio) {
        for (Component k : x.getComponents()) {
            if (k instanceof AbstractButton b && b.getText() != null && b.getText().startsWith(inizio)) return b;
            if (k instanceof Container altro) {
                AbstractButton b = bottone(altro, inizio);
                if (b != null) return b;
            }
        }
        return null;
    }

    private Component disegno(int riga, int modello) {
        int k = c.elenco.convertColumnIndexToView(modello);
        return c.elenco.prepareRenderer(c.elenco.getCellRenderer(riga, k), riga, k);
    }

    /** Il testo di una cella. Una quantità con la moneta sotto è «numero|moneta». */
    private String cella(int riga, int modello) {
        return disegno(riga, modello) instanceof SchedaUI.CellaQuantita q ? q.numero.getText() + "|" + q.moneta.getText() : ((JLabel) disegno(riga, modello)).getText();
    }

    private void suEdt(org.junit.jupiter.api.function.ThrowingSupplier<Void> f) throws Exception {
        Throwable[] errore = {null};
        SwingUtilities.invokeAndWait(() -> {
            try {
                f.get();
            } catch (Throwable t) {
                errore[0] = t;
            }
        });
        if (errore[0] instanceof Error e) throw e;
        if (errore[0] instanceof Exception e) throw e;
    }

    /** Un acquisto di BNB, uno scambio e una vendita con la loro commissione, e una commissione di nessuno. */
    private String[][] conCommissioni() {
        String[] bnb = compra("2026-01-05 10:00", "BNB", "1", "400"), btc = compra("2026-01-06 10:00", "BTC", "0.1", "7000");
        String[] scambio = riga("2026-02-10 10:00", "Binance", "SC", "SCAMBIO CRYPTO", "BTC", "-0.02", "ETH", "0.6", "1500"), feeScambio = riga("2026-02-10 10:00", "Binance", "CM", "COMMISSIONI", "BNB", "-0.003", "", "", "1.50");
        String[] vendita = riga("2026-03-10 10:00", "Binance", "VC", "VENDITA CRYPTO", "BTC", "-0.05", "EUR", "4000", "4000"), feeVendita = riga("2026-03-10 10:00", "Binance", "CM", "COMMISSIONI", "BNB", "-0.008", "", "", "4");
        String[] sola = riga("2026-03-11 10:00", "Binance", "CM", "COMMISSIONI", "BNB", "-0.001", "", "", "0.50");
        CommissioniCollegate.Collega(scambio, feeScambio);
        CommissioniCollegate.Collega(vendita, feeVendita);
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        return new String[][] {scambio, feeScambio, vendita, feeVendita, sola, bnb, btc};
    }

    @Test
    void leCommissioniStannoNellaRigaDelLoroMovimento() throws Exception {
        String[][] k = conCommissioni();
        suEdt(() -> {
            scheda();
            assertEquals(7, c.elenco.getRowCount(), "di norma ogni commissione ha la sua riga");
            assertEquals(-1, c.elenco.convertColumnIndexToView(LayoutColonneMovimenti.COLONNA_COMMISSIONI));
            assertFalse(m.SceltaCommissioni().isSelected());
            assertEquals("Commissioni nella riga (2)", m.SceltaCommissioni().getText(), "quante ne toglierebbe");
            String prima = m.CartaDi(Famiglia.TUTTI).getToolTipText();
            Principale_CommissioniInRiga.Imposta(true);
            Tabelle.Tabelle_Rilascia(c.elenco);
            scheda();
            for (int i = 0; i < c.elenco.getColumnCount(); i++) c.elenco.getColumnModel().getColumn(i).setWidth(200);
            assertTrue(m.SceltaCommissioni().isSelected());
            assertEquals(5, c.elenco.getRowCount(), "restano i movimenti e la commissione di nessuno");
            assertEquals(prima, m.CartaDi(Famiglia.TUTTI).getToolTipText(), "la plusvalenza totale è la stessa");
            assertTrue(m.CartaDi(Famiglia.TUTTI).getAccessibleContext().getAccessibleName().contains(", 5, "), "i riquadri contano le righe");
            //la vendita: 4000 meno 3500 di costo, la commissione 4 meno 3,20
            assertTrue(m.Mostra(k[2][0]));
            int riga = c.elenco.getSelectedRow();
            assertEquals("4,00 €|0,008 BNB", cella(riga, 48));
            assertEquals("500,80 €|comm. 0,80 €", cella(riga, 19));
            assertEquals(0, new BigDecimal("500").compareTo(new BigDecimal(k[2][19])), "il movimento non cambia");
            String t = testo(m.Schede());
            assertTrue(t.contains("Plusvalenza del movimento\n500,00 €") && t.contains("Plusvalenza della commissione\n0,80 €") && t.contains("In tutto\n500,80 €"), t);
            assertTrue(t.contains("Plusvalenza totale") && t.contains("0,008 BNB, 4,00 €") && !t.contains("Stessa operazione"), t);
            assertEquals("", cella(4, 48), "chi non ne ha resta vuoto");
            //l'Excel ha le stesse righe e la colonna in più, o la plusvalenza non si spiegherebbe
            java.io.File f = tempDir.resolve("commissioni.xlsx").toFile();
            Funzioni.Export_ScriviExcelDaTabella(c.elenco, f);
            try (java.util.zip.ZipFile zip = new java.util.zip.ZipFile(f)) {
                String foglio = new String(zip.getInputStream(zip.getEntry("xl/worksheets/sheet1.xml")).readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                String testi = new String(zip.getInputStream(zip.getEntry("xl/sharedStrings.xml")).readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                assertTrue(foglio.contains("r=\"AJ6\"") && !foglio.contains("r=\"A7\"") && testi.contains("Colonna 48"), "cinque righe e 36 colonne");
            }
            return null;
        });
    }

    @Test
    void unaCommissioneNellaRigaSiApreESiModifica() throws Exception {
        String[][] k = conCommissioni();
        Principale_CommissioniInRiga.Imposta(true);
        suEdt(() -> {
            scheda();
            //la si trova anche se non ha più una riga: si apre la sua scheda sulla riga del movimento
            assertTrue(m.Mostra(k[3][0]));
            assertEquals(k[3][0], m.CommissioneAperta());
            assertEquals(List.of(k[3][0]), m.IdScelti(), "Modifica, Elimina e il menu guardano lei");
            assertEquals(k[2][0], c.elenco.getModel().getValueAt(c.elenco.convertRowIndexToModel(c.elenco.getSelectedRow()), 0));
            String t = testo(m.Schede());
            assertTrue(t.contains("0,008 BNB") && t.contains("Vendita crypto, 0,05 BTC con 4.000,00 €") && !t.contains("In tutto"), t);
            //dopo una modifica la tabella si ricarica e la scheda resta la sua
            carica();
            assertEquals(k[3][0], m.CommissioneAperta());
            assertTrue(m.Mostra(k[2][0]), "tornare al movimento");
            assertNull(m.CommissioneAperta());
            assertEquals(List.of(k[2][0]), m.IdScelti());
            m.Mostra(k[3][0]);
            m.Mostra(k[0][0]);
            assertNull(m.CommissioneAperta(), "un'altra riga ha la sua scheda");
            //spenta la scelta, la commissione che si stava guardando ritrova la sua riga
            m.Mostra(k[3][0]);
            Principale_CommissioniInRiga.Imposta(false);
            carica();
            assertNull(m.CommissioneAperta());
            assertEquals(List.of(k[3][0]), m.IdScelti());
            return null;
        });
    }

    @Test
    void seIlMovimentoNonSiVedeLaCommissioneTornaUnaRiga() throws Exception {
        String[][] k = conCommissioni();
        Principale_CommissioniInRiga.Imposta(true);
        suEdt(() -> {
            scheda();
            Tabelle.Tabelle_ImpostaFiltroColonna(c.elenco, 5, List.of("COMMISSIONI"), "");
            assertEquals(3, c.elenco.getRowCount(), "chi filtra le commissioni le vede");
            Tabelle.Tabelle_ImpostaFiltroColonna(c.elenco, 5, List.of("VENDITA CRYPTO"), "");
            assertEquals(1, c.elenco.getRowCount());
            Tabelle.Tabelle_ImpostaFiltroColonna(c.elenco, 5, List.of(), "");
            assertEquals(4, filtra("bnb").size(), "l'acquisto di BNB e le tre commissioni, i cui movimenti non hanno BNB");
            assertEquals(5, filtra("").size());
            //il riquadro sceglie fra le righe: la commissione della vendita non torna fra gli scambi
            m.Scegli(Famiglia.SCAMBI);
            assertEquals(2, c.elenco.getRowCount(), "lo scambio e la commissione di nessuno");
            assertEquals(5, Tabelle.RigheSenzaFiltro(c.elenco, Principale_Transazioni_Maschera.FILTRO_FAMIGLIA, "").size());
            m.Scegli(Famiglia.TUTTI);
            assertEquals(5, c.elenco.getRowCount());
            return null;
        });
    }

    @Test
    void iDueComandiAccantoAiFiltri() throws Exception {
        compra("2024-01-10 10:00", "BTC", "0.1", "3000");
        String[] x = riga("2024-02-10 10:00", META, "DC", "DEPOSITO CRYPTO", "", "", "premio **", "100", "0.00");
        x[32] = "NO";
        suEdt(() -> {
            scheda();
            assertEquals("Nascondi SCAM (1)", m.SceltaScam().getText());
            assertEquals("Commissioni nella riga", m.SceltaCommissioni().getText(), "senza commissioni non c'è un numero");
            chiesto.clear();
            m.SceltaScam().doClick(0);
            m.SceltaCommissioni().doClick(0);
            assertEquals(List.of("scam true", "commissioni true"), chiesto);
            m.ImpostaFiltri(Principale_FiltriMovimenti.Nessuno(0, 0));
            assertFalse(m.SceltaScam().isSelected(), "il comando segue i filtri");
            m.ImpostaFiltri(Principale_FiltriMovimenti.Nessuno(0, 0).ConScam(true));
            assertTrue(m.SceltaScam().isSelected());
            //su una pagina stretta i tre pulsanti della tabella restano con l'icona, e il nome lo dice chi legge lo schermo
            c.pannello.setSize(1400, 900);
            m.RighePronte(Principale_CommissioniInRiga.Quadro.VUOTO, false, 1);
            assertEquals("", m.PulsanteAllarga().getText());
            assertEquals("Allarga la tabella", m.PulsanteAllarga().getAccessibleContext().getAccessibleName());
            c.pannello.setSize(2400, 900);
            m.RighePronte(Principale_CommissioniInRiga.Quadro.VUOTO, false, 1);
            assertEquals("Allarga la tabella", m.PulsanteAllarga().getText());
            return null;
        });
    }

    @Test
    void laSceltaAspettaCheLaSchedaTorniAVideo() throws Exception {
        for (int i = 1; i <= 6; i++) riga("2024-02-0" + i + " 10:00", "Kraken", "RW", "STAKING REWARD", "", "", "DOT", "" + i, "10");
        suEdt(() -> {
            scheda();
            c.elenco.setRowSelectionInterval(3, 3);
            Object id = c.elenco.getModel().getValueAt(3, 0);
            //due ricaricamenti con un'altra scheda davanti: la tabella resta vuota
            for (int i = 0; i < 2; i++) {
                m.InizioCaricamento(false);
                ((DefaultTableModel) c.elenco.getModel()).setRowCount(0);
                m.CaricamentoFinito();
            }
            assertEquals(-1, c.elenco.getSelectedRow());
            carica();
            assertEquals(id, c.elenco.getModel().getValueAt(c.elenco.getSelectedRow(), 0));
            //tornati a video, chi toglie la scelta non se la ritrova
            c.elenco.clearSelection();
            carica();
            assertEquals(-1, c.elenco.getSelectedRow());
            return null;
        });
    }

    @Test
    void unCaricamentoInterrottoNonFermaLaScheda() throws Exception {
        riga("2024-02-10 10:00", "Kraken", "RW", "STAKING REWARD", "", "", "DOT", "1", "10");
        suEdt(() -> {
            scheda();
            m.InizioCaricamento(true);
            c.elenco.setRowSelectionInterval(0, 0);
            assertFalse(testo(m.Schede()).contains("1 DOT"), "durante il caricamento la scheda aspetta");
            m.CaricamentoFinito();
            assertTrue(testo(m.Schede()).contains("1 DOT"), testo(m.Schede()));
            return null;
        });
    }

    @Test
    void ilDisegnoNonToccaIValoriELaMonetaStaSottoLaQuantita() throws Exception {
        riga("2024-02-10 10:00", META, "SC", "SCAMBIO CRYPTO", "BTC", "-0.05", "<html>ETH", "1.5", "2700");
        suEdt(() -> {
            scheda();
            for (int i = 0; i < c.elenco.getColumnCount(); i++) c.elenco.getColumnModel().getColumn(i).setWidth(200);
            assertEquals("-0,05|BTC", cella(0, 10));
            assertEquals("1,5|<html>ETH", cella(0, 13));
            assertEquals(Boolean.TRUE, ((SchedaUI.CellaQuantita) disegno(0, 13)).moneta.getClientProperty("html.disable"), "il nome di un token non è mai HTML");
            assertEquals("-0,05 BTC", ((SchedaUI.CellaQuantita) disegno(0, 10)).getToolTipText());
            assertEquals(SchedaUI.CellaQuantita.Altezza(c.elenco), c.elenco.getRowHeight());
            assertEquals("2.700,00 €", cella(0, 15));
            assertEquals("MetaMask, ETH", cella(0, 3));
            assertEquals("Scambio crypto", cella(0, 5));
            assertEquals("-0.05", c.elenco.getModel().getValueAt(0, 10));
            assertEquals("SCAMBIO CRYPTO", c.elenco.getModel().getValueAt(0, 5));
            assertEquals("Esce", c.elenco.getColumnModel().getColumn(c.elenco.convertColumnIndexToView(10)).getHeaderValue());
            //il tasto destro sull'intestazione della quantità propone le monete, finché la moneta non ha la sua colonna
            assertEquals(8, Tabelle.ColonnaDaFiltrare(c.elenco, 10));
            assertEquals(Set.of("BTC"), Tabelle.ValoriUnivociColonna(c.elenco, 8).keySet());
            LayoutColonneMovimenti.applica(c.elenco, new LayoutColonneMovimenti(List.of(1, 5, 8, 10, 13), Map.of()));
            m.ColonneCambiate();
            assertEquals("-0,05", cella(0, 10));
            assertEquals("1,5|<html>ETH", cella(0, 13), "la moneta che entra non ha la sua colonna");
            assertEquals(SchedaUI.CellaQuantita.Altezza(c.elenco), c.elenco.getRowHeight());
            assertEquals(10, Tabelle.ColonnaDaFiltrare(c.elenco, 10));
            LayoutColonneMovimenti.applica(c.elenco, new LayoutColonneMovimenti(List.of(1, 5, 8, 10, 11, 13), Map.of()));
            m.ColonneCambiate();
            assertEquals("1,5", cella(0, 13));
            assertEquals(SchedaUI.AltezzaRiga(c.elenco), c.elenco.getRowHeight(), "con le due monete nelle loro colonne le righe sono basse");
            LayoutColonneMovimenti.applica(c.elenco, null);
            m.ColonneCambiate();
            assertEquals(SchedaUI.CellaQuantita.Altezza(c.elenco), c.elenco.getRowHeight());
            return null;
        });
    }

    /** Le righe più alte delle altre, che sono quelle con l'intestazione. */
    private List<Integer> intestazioni() {
        List<Integer> l = new ArrayList<>();
        for (int r = 0; r < c.elenco.getRowCount(); r++) if (c.elenco.getRowHeight(r) > c.elenco.getRowHeight()) l.add(r);
        return l;
    }

    @Test
    void unoScambioConPiuMoneteHaLaSuaIntestazione() throws Exception {
        riga("2024-02-09 10:00", "Kraken", "RW", "STAKING REWARD", "", "", "DOT", "1", "500");
        String[] a = riga("2024-02-10 10:00", META, "SC", "SCAMBIO CRYPTO", "UNI", "-100", "LP", "1", "2200"), b = riga("2024-02-10 10:00", META, "SC", "SCAMBIO CRYPTO", "<b>AAVE", "-10", "LP", "1", "90");
        riga("2024-02-11 10:00", "Kraken", "RW", "STAKING REWARD", "", "", "DOT", "2", "600");
        //la numerazione che dà l'importazione
        for (String[] v : List.of(a, b)) {
            Principale.MappaCryptoWallet.remove(v[0]);
            v[0] = "20240210100000_wallet_00" + (v == a ? 1 : 2) + "_001_SC";
            Principale.MappaCryptoWallet.put(v[0], v);
        }
        suEdt(() -> {
            scheda();
            for (int i = 0; i < c.elenco.getColumnCount(); i++) c.elenco.getColumnModel().getColumn(i).setWidth(200);
            assertEquals(4, c.elenco.getRowCount(), "non è una riga in più");
            assertEquals(List.of(1), intestazioni());
            SchedaUI.CellaConIntestazione testa = (SchedaUI.CellaConIntestazione) disegno(1, 1);
            assertEquals("100 UNI + 10 <b>AAVE per 2 LP", testa.testo.getText());
            assertEquals(Boolean.TRUE, testa.testo.getClientProperty("html.disable"));
            assertEquals(c.elenco.getRowHeight(1) - c.elenco.getRowHeight(), testa.Alta());
            assertEquals("2.290,00 €", ((SchedaUI.CellaConIntestazione) disegno(1, 15)).testo.getText().replace('\u00a0', ' '));
            SchedaUI.CellaQuantita tipo = (SchedaUI.CellaQuantita) ((SchedaUI.CellaConIntestazione) disegno(1, 5)).Dentro();
            assertEquals("Scambio crypto|parte 1 di 2", tipo.numero.getText() + "|" + tipo.moneta.getText());
            assertEquals("Scambio crypto|parte 2 di 2", cella(2, 5));
            assertEquals("1|di 2 LP", cella(2, 13));
            assertEquals("-100|UNI", cella(2, 10), "tutti su questa riga");
            assertEquals("Staking reward", cella(0, 5));
            //il testo comincia nella prima colonna e continua nelle altre, fino a quelle con un totale
            assertEquals("100 UNI + 10 <b>AAVE per 2 LP", ((SchedaUI.CellaConIntestazione) disegno(1, 3)).testo.getText());
            assertEquals("", ((SchedaUI.CellaConIntestazione) disegno(1, 47)).testo.getText());
            return null;
        });
        //con un altro ordine le righe si separano, e l'intestazione direbbe quello che lì sotto non c'è
        suEdt(() -> {
            c.elenco.getRowSorter().setSortKeys(List.of(new javax.swing.RowSorter.SortKey(15, javax.swing.SortOrder.DESCENDING)));
            return null;
        });
        suEdt(() -> {
            assertEquals(List.of(), intestazioni());
            assertEquals("Scambio crypto|parte 1 di 2", cella(0, 5), "resta scritto che è una parte");
            assertEquals("Scambio crypto|parte 2 di 2", cella(3, 5));
            c.elenco.getRowSorter().setSortKeys(List.of(new javax.swing.RowSorter.SortKey(1, javax.swing.SortOrder.ASCENDING)));
            return null;
        });
        suEdt(() -> {
            assertEquals(1, intestazioni().size());
            assertEquals(1, intestazioni().get(0));
            Tabelle.Tabelle_ImpostaFiltroRiga(c.elenco, -9, new javax.swing.RowFilter<DefaultTableModel, Integer>() {
                @Override
                public boolean include(Entry<? extends DefaultTableModel, ? extends Integer> e) {
                    return !b[0].equals(e.getValue(0));
                }
            }, "");
            return null;
        });
        suEdt(() -> {
            assertEquals(3, c.elenco.getRowCount());
            assertEquals(List.of(), intestazioni(), "una delle due righe non si vede");
            Tabelle.Tabelle_RimuoviFiltroRiga(c.elenco, -9, "");
            return null;
        });
        suEdt(() -> {
            assertEquals(1, intestazioni().size());
            //con le righe basse non c'è posto per una seconda riga di testo
            LayoutColonneMovimenti.applica(c.elenco, new LayoutColonneMovimenti(List.of(1, 5, 8, 10, 11, 13), Map.of()));
            m.ColonneCambiate();
            assertEquals(List.of(1), intestazioni());
            assertEquals("Scambio crypto, parte 2 di 2", ((JLabel) disegno(2, 5)).getText());
            //le altezze si tolgono prima di svuotare la tabella: con altezze diverse Swing le sposta tutte a ogni riga aggiunta, e un archivio grande non si carica più
            m.InizioCaricamento(true);
            assertEquals(List.of(), intestazioni());
            m.CaricamentoFinito();
            Principale.MappaCryptoWallet.remove(b[0]);
            carica();
            assertEquals(List.of(), intestazioni(), "rimasta sola è un movimento come gli altri");
            return null;
        });
    }

    @Test
    void laQuantitaInDuePezziDiceGliStessiNumeri() throws Exception {
        String[] v = riga("2024-02-10 10:00", META, "SC", "SCAMBIO CRYPTO", "PEPE", "-18432911.557", "ETH", "0.384210993817264411", "2700");
        assertEquals("-18.432.911,557", Principale_TransazioniVista.InDuePezzi(v, true).numero());
        assertEquals("0,384210993817264411", Principale_TransazioniVista.InDuePezzi(v, false).numero());
        String[] e = riga("2024-02-11 10:00", META, "VC", "VENDITA CRYPTO", "ETH", "-0.01", "EUR", "1250.5", "1250.5");
        assertEquals("1.250,50|EUR", Principale_TransazioniVista.InDuePezzi(e, false).numero() + "|" + Principale_TransazioniVista.InDuePezzi(e, false).moneta());
        String[] d = riga("2024-02-12 10:00", META, "DC", "DEPOSITO CRYPTO", "", "", "ETH", "1", "2000");
        assertNull(Principale_TransazioniVista.InDuePezzi(d, true));
        suEdt(() -> {
            scheda();
            for (int i = 0; i < c.elenco.getColumnCount(); i++) c.elenco.getColumnModel().getColumn(i).setWidth(110);
            assertEquals("", cella(0, 10), "un deposito non esce");
            assertEquals("0,384211|ETH", cella(2, 13), "il numero si accorcia, la moneta no");
            assertEquals("0,384210993817264411 ETH", ((SchedaUI.CellaQuantita) disegno(2, 13)).getToolTipText());
            var esce = c.elenco.getColumnModel().getColumn(c.elenco.convertColumnIndexToView(10));
            esce.setMinWidth(10);
            esce.setWidth(c.elenco.getFontMetrics(c.elenco.getFont()).stringWidth("-18.432.912") + 19);
            assertEquals("-18.432.912|PEPE", cella(2, 10), "sopra i mille i decimali si perdono per ultimi, ma prima dei puntini");
            //un nome più lungo della colonna resta dentro la cella
            SchedaUI.CellaQuantita q = new SchedaUI.CellaQuantita();
            q.Di("1", "UNISWAP V3 POSITIONS NFT #123456 (ARB)", c.elenco.getFont(), java.awt.Color.RED, java.awt.Color.BLACK);
            q.setSize(110, c.elenco.getRowHeight());
            q.doLayout();
            assertTrue(q.moneta.getX() >= 0 && q.moneta.getX() + q.moneta.getWidth() <= 110, q.moneta.getBounds().toString());
            assertTrue(q.numero.getY() >= 0 && q.moneta.getY() + 2 >= q.numero.getY() + q.numero.getHeight() && q.moneta.getY() + q.moneta.getHeight() <= q.getHeight(), q.numero.getBounds() + " " + q.moneta.getBounds());
            return null;
        });
    }

    @Test
    void iRiquadriFiltranoLeRigheELaSelezioneSiRitrovaPerId() throws Exception {
        String[] a = compra("2024-01-10 10:00", "BTC", "0.1", "3000"), b = riga("2024-02-10 10:00", "Binance", "RW", "STAKING REWARD", "", "", "DOT", "3", "15");
        String[] d = riga("2024-02-11 10:00", META, "DC", "DEPOSITO CRYPTO", "", "", "ETH", "0.2", "500");
        suEdt(() -> {
            scheda();
            assertEquals(3, c.elenco.getRowCount());
            assertTrue(m.Mostra(b[0]));
            assertTrue(testo(m.Schede()).contains("Staking reward"), testo(m.Schede()));
            Principale.MappaCryptoWallet.remove(d[0]);
            carica();
            assertEquals(b[0], c.elenco.getModel().getValueAt(c.elenco.convertRowIndexToModel(c.elenco.getSelectedRow()), 0), "la riga sopra se n'è andata");
            //una data cambiata cambia l'ID: resta scelto lo stesso movimento
            Principale.MappaCryptoWallet.remove(b[0]);
            String[] nuovo = b.clone();
            nuovo[0] = b[0].replace("20240210", "20240310");
            Principale.MappaCryptoWallet.put(nuovo[0], nuovo);
            MovimentiStorico.AccodaModifica("lignaggio", nuovo[0], b[0], "riga", MovimentiStorico.OP_IN_PLACE);
            carica();
            MovimentiStorico.AzzeraBuffer();
            assertEquals(nuovo[0], c.elenco.getModel().getValueAt(c.elenco.convertRowIndexToModel(c.elenco.getSelectedRow()), 0));
            m.CartaDi(Famiglia.ACQUISTI).doClick(0);
            assertEquals(1, c.elenco.getRowCount());
            assertEquals(Famiglia.ACQUISTI, m.FamigliaScelta());
            assertEquals(2, Tabelle.RigheSenzaFiltro(c.elenco, Principale_Transazioni_Maschera.FILTRO_FAMIGLIA, "").size(), "gli altri riquadri contano ancora tutto");
            assertEquals(1, Tabelle.RigheSenzaFiltro(c.elenco, Principale_Transazioni_Maschera.FILTRO_FAMIGLIA, "reward").size(), "con la ricerca");
            assertFalse(m.Mostra(nuovo[0]), "nascosto dal riquadro");
            Tabelle.Tabella_RimuoviFiltri(c.elenco);
            m.Aggiorna(List.of(a, nuovo), List.of(a, nuovo), "", List.of());
            assertTrue(m.CartaDi(Famiglia.TUTTI).isSelected(), "Azzera riaccende Tutti");
            return null;
        });
    }

    /** Che cos'è la moneta, come la guarda il calcolo quel giorno: un deposito di un NFT si chiama «Deposito crypto» come gli altri. */
    @Test
    void ilTipoDellaMoneta() throws Exception {
        String[] nft = compra("2024-03-10 10:00", "#77 (ETH:0x2222222222222222222222222222222222222222)", "1", "120"), usdc = compra("2024-08-10 10:00", "USDC", "100", "92"), prima = compra("2024-05-10 10:00", "USDC", "100", "92"),
                derivato = compra("2024-03-11 10:00", "DERIV.BTC-USDT-SWAP.LONG", "1", "0");
        nft[12] = "NFT";
        derivato[12] = Derivati.TIPOLOGIA;
        Principale.Mappa_EMoney.put("USDC", "2024-07-01");
        try {
            assertEquals("NFT", Principale_TransazioniVista.TipoMoneta(nft, false));
            assertEquals("Valuta", Principale_TransazioniVista.TipoMoneta(nft, true));
            assertEquals("E-Money token", Principale_TransazioniVista.TipoMoneta(usdc, false));
            assertEquals("Cripto", Principale_TransazioniVista.TipoMoneta(prima, false), "prima della sua data non lo è");
            assertEquals("Derivato", Principale_TransazioniVista.TipoMoneta(derivato, false));
            nft[8] = nft[9] = nft[10] = "";
            assertEquals("", Principale_TransazioniVista.TipoMoneta(nft, true), "la gamba non c'è");
            suEdt(() -> {
                scheda();
                assertTrue(m.Mostra(nft[0]));
                assertTrue(testo(m.Schede()).contains("NFT"), testo(m.Schede()));
                assertTrue(m.Mostra(usdc[0]));
                assertTrue(testo(m.Schede()).contains("E-Money token") && testo(m.Schede()).contains("Valuta"), testo(m.Schede()));
                return null;
            });
        } finally {
            Principale.Mappa_EMoney.clear();
        }
    }

    /** In tabella un NFT lo dice davanti al nome, nella cella della quantità e nella colonna della moneta. */
    @Test
    void unNftSiRiconosceInTabella() throws Exception {
        assertEquals("NFT #77 (ETH:0x2222…2222)", Principale_TransazioniVista.NomeInTabella("#77 (ETH:0x2222…2222)", true));
        assertEquals("ETH", Principale_TransazioniVista.NomeInTabella("ETH", false));
        assertEquals("Orca NFT 5", Principale_TransazioniVista.NomeInTabella("Orca NFT 5", true), "se il nome lo dice già non si ripete");
        String[] nft = compra("2024-03-10 10:00", "#77 (ETH:0x2222222222222222222222222222222222222222)", "1", "120");
        nft[12] = "NFT";
        suEdt(() -> {
            scheda();
            int riga = -1;
            for (int i = 0; i < c.elenco.getRowCount(); i++) if (nft[0].equals(String.valueOf(c.elenco.getModel().getValueAt(c.elenco.convertRowIndexToModel(i), 0)))) riga = i;
            int k = c.elenco.convertColumnIndexToView(13);
            Component x = c.elenco.prepareRenderer(c.elenco.getCellRenderer(riga, k), riga, k);
            String testo = x instanceof JLabel l ? l.getText() : testo((Container) x);
            assertTrue(testo.contains("NFT #77"), testo);
            return null;
        });
    }

    /** Nei riquadri del dettaglio LiFo la moneta ha una riga sua, e una quantità lunga si accorcia: quella esatta è nel suggerimento. */
    @Test
    void iRiquadriDelLiFo() {
        String[] v = compra("2024-03-10 10:00", "ETH", "0.051234567890123456", "150");
        assertArrayEquals(new String[] {"0,05123", "ETH", "Cripto", "0,051234567890123456 ETH, Cripto"}, GUI_LiFoTransazione.RiquadroMoneta(v, false));
        assertArrayEquals(new String[] {"-150,00", "EUR", "Valuta", "-150,00 EUR, Valuta"}, GUI_LiFoTransazione.RiquadroMoneta(v, true));
        String nft = "#77 (ETH:0x2222222222222222222222222222222222222222)";
        String[] n = compra("2024-03-11 10:00", nft, "1", "120");
        n[12] = "NFT";
        n[8] = n[9] = n[10] = "";
        assertArrayEquals(new String[] {"1", GUI_LiFoTransazione.MonetaCorta(nft), "NFT", "1 " + nft + ", NFT"}, GUI_LiFoTransazione.RiquadroMoneta(n, false));
        assertNull(GUI_LiFoTransazione.RiquadroMoneta(n, true));
    }

    @Test
    void laSchedaSiSpostaSiNascondeESiRicorda() throws Exception {
        compra("2024-01-10 10:00", "BTC", "0.1", "3000");
        suEdt(() -> {
            scheda();
            assertEquals(Principale_Transazioni_Maschera.Posizione.BASSO, m.Dove(), "di norma è in basso, con la tabella larga quanto la finestra");
            assertEquals(javax.swing.JSplitPane.VERTICAL_SPLIT, m.Divisore().getOrientation());
            m.PulsantePosizione().doClick(0);
            assertEquals(Principale_Transazioni_Maschera.Posizione.DESTRA, m.Dove());
            Tabelle.Tabelle_Rilascia(c.elenco);
            scheda();
            assertEquals(Principale_Transazioni_Maschera.Posizione.DESTRA, m.Dove(), "chi l'ha messa a destra la ritrova lì");
            m.PulsantePosizione().doClick(0);
            assertEquals(Principale_Transazioni_Maschera.Posizione.BASSO, m.Dove());
            assertEquals(javax.swing.JSplitPane.VERTICAL_SPLIT, m.Divisore().getOrientation());
            assertEquals("Scheda a destra", m.PulsantePosizione().getText());
            m.PulsanteAllarga().doClick(0);
            assertTrue(m.Nascosta() && !m.PulsantePosizione().isVisible());
            assertEquals("Mostra la scheda", m.PulsanteAllarga().getText());
            assertNull(m.Divisore().getParent());
            Tabelle.Tabelle_Rilascia(c.elenco);
            scheda();
            assertTrue(m.Nascosta() && m.Dove() == Principale_Transazioni_Maschera.Posizione.BASSO, "la prossima volta si riapre così");
            m.PulsanteAllarga().doClick(0);
            assertSame(m.Divisore(), SwingUtilities.getAncestorOfClass(javax.swing.JSplitPane.class, m.Schede()));
            return null;
        });
    }

    @Test
    void iPulsantiPremonoQuelliDiPrimaEIlPrimoDipendeDalMovimento() throws Exception {
        String[] a = compra("2024-01-10 10:00", "BTC", "0.1", "3000"), d = riga("2024-02-11 10:00", META, "DC", "DEPOSITO CRYPTO", "", "", "ETH", "0.2", "500");
        String[] p = riga("2024-04-10 10:00", META, "RW", "AIRDROP", "", "", "NUOVO", "1000", "0.00");
        p[32] = "NO";
        suEdt(() -> {
            scheda();
            for (String[] x : new String[][] {{"Carica un file", "importa"}, {"Gestione portafogli", "portafogli"}, {"Exchange API", "exchangeApi"}, {"Nuovo movimento", "nuovo"}, {"Altri filtri", "filtri"}, {"Colonne", "colonne"}}) {
                chiesto.clear();
                bottone(c.pannello, x[0]).doClick(0);
                assertEquals(List.of(x[1]), chiesto);
            }
            for (Component k : new Component[] {c.importa, c.salva, c.modifica, c.filtri}) assertNull(k.getParent(), "i pulsanti di prima non si vedono");
            m.Mostra(a[0]);
            chiesto.clear();
            bottone(m.Schede(), "Modifica").doClick(0);
            bottone(m.Schede(), "Altre azioni").doClick(0);
            assertEquals(List.of("modifica", "menu " + c.elenco.getSelectedRow() + " " + MouseEvent.BUTTON3), chiesto);
            assertNull(bottone(m.Schede(), "Classifica"));
            m.Mostra(d[0]);
            chiesto.clear();
            bottone(m.Schede(), "Classifica").doClick(0);
            assertEquals(List.of("classifica 1"), chiesto);
            m.Mostra(p[0]);
            chiesto.clear();
            bottone(m.Schede(), "Scrivi il prezzo").doClick(0);
            assertEquals(List.of("prezzo " + p[0]), chiesto);
            c.elenco.setRowSelectionInterval(0, 2);
            String t = testo(m.Schede());
            assertTrue(t.contains("3 movimenti scelti") && t.contains("Elimina i 3 movimenti") && !t.contains("Riepilogo"), t);
            assertFalse(c.modifica.isEnabled(), "più righe non si modificano insieme");
            return null;
        });
    }

    @Test
    void lAvvisoDaSalvareEIFiltriAttiviSiVedonoSoloQuandoCiSono() throws Exception {
        String[] a = compra("2024-01-10 10:00", "BTC", "0.1", "3000");
        suEdt(() -> {
            scheda();
            assertFalse(m.StrisciaDaSalvare().isVisible());
            assertFalse(m.Gettoni().isVisible());
            List<String> tolti = new ArrayList<>();
            m.Aggiorna(List.<String[]>of(a), List.<String[]>of(a), "", List.of(new Principale_FiltriMovimenti.RigaFiltro("", "Wallet", META, () -> tolti.add("wallet")), new Principale_FiltriMovimenti.RigaFiltro("", "Gruppo di wallet", "Wallet 05", () -> { })));
            String t = testo(m.Gettoni());
            assertTrue(m.Gettoni().isVisible() && t.contains("Wallet: MetaMask, ETH") && t.contains("Gruppo di wallet: MetaMask"), t);
            chiesto.clear();
            bottone(m.Gettoni(), "Azzera tutti").doClick(0);
            assertEquals(List.of("azzera"), chiesto);
            assertEquals("Gruppo MetaMask", m.NomeVoce("Gruppo : Wallet 05 ( MetaMask )"));
            JToggleButton tutti = m.CartaDi(Famiglia.TUTTI);
            assertTrue(tutti.getToolTipText().startsWith("Tutti, plusvalenza"), tutti.getToolTipText());
            return null;
        });
    }

    // ------------------------------------------------------------------------------------------------ colonne

    @Test
    void ilLayoutSalvatoPrimaValeSoloSeSceltoDallUtente() {
        LayoutColonneMovimenti prima = new LayoutColonneMovimenti(LayoutColonneMovimenti.ORDINE_PRECEDENTE, Map.of(1, 140));
        assertNull(LayoutColonneMovimenti.MovimentiSalvato(null, null, false));
        assertNull(LayoutColonneMovimenti.MovimentiSalvato(null, prima.toJson(), true), "il predefinito di prima diventa quello di adesso");
        List<Integer> senza44 = new ArrayList<>(LayoutColonneMovimenti.ORDINE_PRECEDENTE);
        senza44.remove(Integer.valueOf(44));
        assertNull(LayoutColonneMovimenti.MovimentiSalvato(null, new LayoutColonneMovimenti(senza44, Map.of()).toJson(), false), "di quando la 44 non c'era");
        assertEquals(List.of(1, 3, 4, 5, 6, 10, 13, 15, 17, 19, 47), LayoutColonneMovimenti.MovimentiSalvato(null, new LayoutColonneMovimenti(senza44, Map.of()).toJson(), true).ordine(), "la 44 l'aveva tolta l'utente");
        LayoutColonneMovimenti scelto = LayoutColonneMovimenti.MovimentiSalvato(null, new LayoutColonneMovimenti(List.of(1, 5, 8, 10, 11, 13, 21, 19), Map.of(21, 300)).toJson(), true);
        assertEquals(List.of(1, 5, 10, 13, 21, 19, 47), scelto.ordine());
        assertTrue(scelto.larghezze().isEmpty());
        LayoutColonneMovimenti nuovo = new LayoutColonneMovimenti(List.of(1, 5, 8, 10, 13), Map.of(1, 150));
        assertEquals(nuovo.ordine(), LayoutColonneMovimenti.MovimentiSalvato(nuovo.toJson(), prima.toJson(), true).ordine());
        for (int k : LayoutColonneMovimenti.ORDINE_DEFAULT) assertNotNull(LayoutColonneMovimenti.TITOLI_MOVIMENTI.get(k), "colonna " + k);
    }
}
