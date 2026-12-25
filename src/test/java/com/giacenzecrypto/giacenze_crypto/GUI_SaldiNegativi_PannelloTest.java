package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.*;

import com.giacenzecrypto.giacenze_crypto.Principale_SaldiNegativi.Azione;
import com.giacenzecrypto.giacenze_crypto.Principale_SaldiNegativi.Indizio;
import com.giacenzecrypto.giacenze_crypto.Principale_SaldiNegativi.Serie;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.TreeMap;
import javax.swing.AbstractButton;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.text.JTextComponent;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * La scheda <i>Verifica Saldi Negativi</i> ({@link GUI_SaldiNegativi_Pannello}, {@link Principale_SaldiNegativi}): gli stessi token del conteggio
 * degli Errori, quanto manca, quello che dicono i movimenti, e quello che resta nascosto ma contato. Movimenti inventati.
 */
class GUI_SaldiNegativi_PannelloTest {

    @TempDir
    static Path tempDir;

    private static final Principale_GiacenzeaData_Microsaldi.Soglie SOGLIE = new Principale_GiacenzeaData_Microsaldi.Soglie(new BigDecimal("0.10"), null);

    private final TreeMap<String, String[]> movimenti = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private int progressivo;
    private GUI_SaldiNegativi_Pannello p;
    private final List<String> modificati = new ArrayList<>();

    @BeforeAll
    static void apre() {
        VarStatiche.setWorkingDirectory(tempDir + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
    }

    @AfterAll
    static void chiude() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @AfterEach
    void rilascia() {
        if (p == null) return;
        Tabelle.Tabelle_Rilascia(p.Elenco());
        Tabelle.Tabelle_Rilascia(p.Movimenti());
    }

    /** Un movimento con una gamba sola: la quantità negativa esce. */
    private String mov(String quando, String exchange, String sotto, String cat, String moneta, String qta, String euro) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = quando.replaceAll("[-: ]", "") + "_" + exchange.replaceAll("\\W", "") + "_1_" + (++progressivo) + "_" + cat;
        v[1] = quando.substring(0, 16);
        v[3] = exchange;
        v[4] = sotto;
        v[5] = cat.equals("TI") ? "TRASFERIMENTO INTERNO" : qta.startsWith("-") ? "VENDITA CRYPTO" : "ACQUISTO CRYPTO";
        int g = qta.startsWith("-") ? 8 : 11;
        v[g] = moneta;
        v[g + 1] = "Crypto";
        v[g + 2] = qta;
        v[15] = euro;
        movimenti.put(v[0], v);
        return v[0];
    }

    private List<Serie> calcola() {
        Collection<String[]> m = movimenti.values();
        return Principale_SaldiNegativi.Calcola(m, Funzioni.ControllaSaldiNegativi(m), e -> "Gruppo di " + e);
    }

    private Serie una() {
        List<Serie> l = calcola();
        assertEquals(1, l.size());
        return l.get(0);
    }

    private static List<String> titoli(Serie s) {
        return Principale_SaldiNegativi.Indizi(s).stream().map(Indizio::titolo).toList();
    }

    // ------------------------------------------------------------------------------------------------ calcolo

    @Test
    void ilMomentoInCuiVaSottoZero_quantoMancaEQuantoVale() {
        mov("2025-01-10 10:00:00", "Coinbase", "Principale", "AC", "SOL", "25", "500");
        String sotto = mov("2025-02-10 10:00:00", "Coinbase", "Principale", "VC", "SOL", "-31", "4340");
        mov("2025-03-10 10:00:00", "Coinbase", "Principale", "VC", "SOL", "-1", "100");
        Serie s = una();
        assertEquals(sotto, s.Sotto().id());
        assertEquals("25", s.Prima().toPlainString());
        assertEquals("7", s.Mancante().toPlainString(), "il punto più basso, non il primo");
        assertEquals("980.00", s.Valore().toPlainString(), "7 al prezzo del movimento che porta sotto zero, 140 l'uno");
        assertTrue(s.AncoraSotto());
        assertEquals(2, s.Uscite());
        assertEquals("S", Principale_SaldiNegativi.Riga(s, 2)[9], "la rettifica avvisa se ci sono saldi negativi prima");
        assertEquals("", Principale_SaldiNegativi.Riga(s, 1)[9]);
        assertEquals(Azione.CORREGGI, Principale_SaldiNegativi.DaDoveCominciare(s));
        assertEquals(List.of("Nessun altro wallet ne aveva"), titoli(s));
    }

    @Test
    void gliStessiTokenDelConteggioDegliErrori_ancheConMaiuscoleDiverse() {
        mov("2025-01-10 10:00:00", "Binance", "Earn", "TI", "USDC", "100", "95");
        mov("2025-02-10 10:00:00", "binance", "earn", "TI", "USDC", "-101", "96");
        mov("2025-02-11 10:00:00", "Kraken", "Principale", "VC", "ETH", "-1", "2000");
        mov("2025-02-12 10:00:00", "Kraken", "Principale", "AC", "BTC", "1", "90000");
        List<Serie> l = calcola();
        assertEquals(Funzioni.ControllaSaldiNegativi(movimenti.values()).size(), l.size());
        assertEquals(List.of("ETH", "USDC"), l.stream().map(s -> s.moneta).toList(), "prima quello che vale di più");
        assertEquals(2, l.get(1).passi.size(), "il conto è lo stesso anche scritto in minuscolo");
    }

    @Test
    void unEntrataPocoDopo_faPensareAllOrdineDelleDate() {
        mov("2025-07-11 13:58:00", "Kraken", "Principale", "VC", "XRP", "-600", "1431");
        mov("2025-07-11 14:02:00", "Kraken", "Principale", "DC", "XRP", "640", "1500");
        Serie s = una();
        assertFalse(s.AncoraSotto());
        assertEquals("Rientrato", Principale_SaldiNegativi.Stato(s).testo());
        assertEquals(Azione.MODIFICA, Principale_SaldiNegativi.DaDoveCominciare(s));
        Indizio x = Principale_SaldiNegativi.Indizi(s).get(0);
        assertEquals("Torna sopra zero dopo 4 minuti", x.titolo());
        assertTrue(x.testo().contains("Il 11/07/2025 14:02 entrano 640 XRP") && x.testo().contains("L'uscita è registrata prima dell'entrata."), x.testo());
    }

    @Test
    void unRientroDopoMesiNonParlaDiOrdine() {
        mov("2025-01-11 13:58:00", "Kraken", "Principale", "VC", "XRP", "-600", "1431");
        mov("2025-04-11 14:02:00", "Kraken", "Principale", "DC", "XRP", "600", "1500");
        Serie s = una();
        assertEquals(Azione.CORREGGI, Principale_SaldiNegativi.DaDoveCominciare(s));
        Indizio x = Principale_SaldiNegativi.Indizi(s).get(0);
        assertEquals("Torna a zero dopo 90 giorni", x.titolo());
        assertFalse(x.testo().contains("registrata prima"));
    }

    @Test
    void primaIContiDelloStessoWallet_eQuantoAvevanoInQuelMomento() {
        mov("2025-02-10 09:00:00", "Bybit", "Funding", "DC", "USDT", "800", "772");
        mov("2025-02-10 09:30:00", "Kraken", "Principale", "DC", "USDT", "5000", "4800");
        mov("2025-02-11 15:20:00", "Bybit", "Unified", "SC", "USDT", "-250", "241");
        mov("2025-03-11 15:20:00", "Bybit", "Funding", "PC", "USDT", "-700", "680");
        List<Indizio> l = Principale_SaldiNegativi.Indizi(una());
        assertEquals(1, l.size(), "un altro wallet qui non aggiunge niente");
        assertEquals("Un altro conto dello stesso wallet ne aveva", l.get(0).titolo());
        assertEquals("Bybit, Funding: 800 USDT", l.get(0).testo(), "quelli di quel momento, non quelli di oggi");
    }

    @Test
    void soloGirocontiConLaDifferenza() {
        mov("2025-02-04 09:00:00", "Binance", "Earn", "TI", "USDC", "1000", "970");
        mov("2025-08-04 09:30:00", "Binance", "Earn", "TI", "USDC", "-1018.42", "880");
        Indizio x = Principale_SaldiNegativi.Indizi(una()).get(0);
        assertEquals("In questo conto ci sono solo giroconti", x.titolo());
        assertTrue(x.testo().startsWith("Entrati 1.000 USDC, usciti 1.018,42."), x.testo());
    }

    @Test
    void unTokenSenzaValoreNonSiNascondeComeArrotondamento() {
        mov("2025-01-10 10:00:00", "Kraken", "Principale", "VC", "XYZ", "-5000", "0.00");
        Serie s = una();
        assertNull(s.Valore());
        assertFalse(s.Infinitesimo(SOGLIE), "senza un prezzo non si sa quanto vale");
        movimenti.clear();
        mov("2025-01-10 10:00:00", "Kraken", "Principale", "VC", "XYZ", "-0.0000000001", "0.00");
        assertTrue(una().Infinitesimo(SOGLIE));
        movimenti.clear();
        mov("2025-01-10 10:00:00", "Kraken", "Principale", "AC", "BTC", "1", "90000");
        mov("2025-01-11 10:00:00", "Kraken", "Principale", "VC", "BTC", "-1.0000001", "90000");
        assertTrue(una().Infinitesimo(SOGLIE), "vale un centesimo");
    }

    @Test
    void unaVecchiaRettificaCon99SecondiHaUnaDataLeggibile() {
        mov("2025-01-10 10:00:99", "Kraken", "Principale", "VC", "XYZ", "-5", "10");
        assertEquals("2025-01-10 10:00:00", una().Sotto().ora());
    }

    // ------------------------------------------------------------------------------------------------ scheda

    private void apri() {
        p = new GUI_SaldiNegativi_Pannello(new GUI_SaldiNegativi_Pannello.Azioni() {
            @Override
            public void ModificaMovimento(String id, Component da) {
                modificati.add(id);
            }

            @Override
            public void MovimentiCambiati() {
            }

            @Override
            public void Menu(JTable tabella, MouseEvent evento, int colonnaID) {
            }
        });
    }

    private static String testi(Container dove) {
        StringBuilder sb = new StringBuilder();
        for (Component c : dove.getComponents()) {
            if (!c.isVisible()) continue;
            if (c instanceof JLabel l) sb.append(l.getText()).append('\n');
            else if (c instanceof JTextComponent t) sb.append(t.getText()).append('\n');
            else if (c instanceof AbstractButton b) sb.append(b.getText()).append('\n');
            if (c instanceof Container k) sb.append(testi(k));
        }
        return sb.toString();
    }

    private static AbstractButton pulsante(Container dove, String testo) {
        for (Component c : dove.getComponents()) {
            if (c instanceof AbstractButton b && testo.equals(b.getText()) && b.isVisible()) return b;
            if (c instanceof Container k && c.isVisible()) {
                AbstractButton b = pulsante(k, testo);
                if (b != null) return b;
            }
        }
        return null;
    }

    private static List<String> colonna(JTable t, int c) {
        List<String> l = new ArrayList<>();
        for (int r = 0; r < t.getRowCount(); r++) l.add(String.valueOf(t.getModel().getValueAt(t.convertRowIndexToModel(r), c)));
        return l;
    }

    @Test
    void arrotondamentiEScamSonoNascostiMaContati() {
        mov("2025-01-10 10:00:00", "Kraken", "Principale", "VC", "ETH", "-1", "2000");
        mov("2025-01-10 11:00:00", "Kraken", "Principale", "VC", "XYZ", "-0.0000000001", "0.00");
        mov("2025-01-10 12:00:00", "Kraken", "Principale", "VC", "REGALO **", "-5000", "0.00");
        apri();
        assertTrue(testi(p).contains("Lettura dei movimenti"), "prima del calcolo non si dice che va tutto bene");
        p.Mostra(calcola());
        assertEquals(List.of("ETH"), colonna(p.Elenco(), 0));
        assertTrue(testi(p).contains("Infinitesimi (1)") && testi(p).contains("SCAM (1)") && testi(p).contains("Tutti (1)"));
        p.Nascosti(true, true);
        assertEquals(3, p.Elenco().getRowCount());
        p.Nascosti(false, false);
        p.ScegliStato(GUI_SaldiNegativi_Pannello.RIENTRATI);
        assertTrue(testi(p).contains("Nessun token è rientrato"));
        p.ScegliStato(GUI_SaldiNegativi_Pannello.TUTTI);

        movimenti.values().removeIf(v -> v[8].equals("ETH"));
        p.Mostra(calcola());
        assertTrue(testi(p).contains("Niente da controllare") && testi(p).contains("1 arrotondamento e 1 token SCAM"), testi(p));
        p.Mostra(List.of());
        assertTrue(testi(p).contains("Nessun saldo negativo"));
    }

    @Test
    void ilTokenEIlMovimentoSceltiSiRitrovanoDopoUnAggiornamento() {
        mov("2025-01-10 10:00:00", "Kraken", "Principale", "VC", "ETH", "-1", "2000");
        mov("2025-01-10 10:00:00", "Coinbase", "Principale", "AC", "SOL", "3", "300");
        String sotto = mov("2025-01-11 10:00:00", "Coinbase", "Principale", "VC", "SOL", "-5", "500");
        String dopo = mov("2025-01-12 10:00:00", "Coinbase", "Principale", "VC", "SOL", "-1", "100");
        apri();
        p.Mostra(calcola());
        assertEquals("ETH", colonna(p.Elenco(), 0).get(0));
        p.ScegliToken("Coinbase;Principale;SOL");
        assertEquals(1, p.Movimenti().getSelectedRow(), "si parte dal movimento che porta sotto zero");
        pulsante(p, "Modifica il movimento").doClick();
        assertEquals(List.of(sotto), modificati);
        p.Movimenti().setRowSelectionInterval(2, 2);
        mov("2025-01-10 09:00:00", "Coinbase", "Principale", "AC", "SOL", "1", "100");
        mov("2025-01-09 09:00:00", "Binance", "Principale", "VC", "BNB", "-9", "5000");
        p.Mostra(calcola());
        assertEquals("SOL", p.Elenco().getValueAt(p.Elenco().getSelectedRow(), 0), "non quello che ora sta alla stessa riga");
        pulsante(p, "Modifica il movimento").doClick();
        assertEquals(dopo, modificati.get(1));
        p.SoloSottoZero(true);
        assertEquals(2, p.Movimenti().getRowCount());

        movimenti.values().removeIf(v -> v[8].equals("SOL"));
        p.Mostra(calcola());
        assertEquals(0, p.Elenco().getSelectedRow(), "sistemato quello, si passa al primo");
        assertEquals("BNB", p.Elenco().getValueAt(0, 0));
    }
}
