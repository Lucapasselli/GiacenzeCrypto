package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.*;

import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Azione;
import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Contorno;
import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Fatto;
import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Gruppo;
import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Wallet;
import com.giacenzecrypto.giacenze_crypto.ScarichiWallet.Lettura;
import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
 * La scheda <i>Situazione Import Crypto</i> ({@link GUI_SituazioneImport_Pannello}, {@link Principale_SituazioneImport}): lo stato di un wallet
 * visto da un anno, che cosa resta dentro, da dove arrivano i movimenti e che cosa si apre. Movimenti inventati.
 */
class GUI_SituazioneImport_PannelloTest {

    @TempDir
    static Path tempDir;

    private static final Principale_GiacenzeaData_Microsaldi.Soglie SOGLIE = new Principale_GiacenzeaData_Microsaldi.Soglie(new BigDecimal("0.10"), null);
    private static final String A1 = "0x1111111111111111111111111111111111111111", A2 = "0x2222222222222222222222222222222222222222";
    private static final LocalDate OGGI = LocalDate.of(2026, 12, 25);
    private static final Contorno NIENTE = new Contorno(Map.of(), Set.of(), OGGI);

    private final TreeMap<String, String[]> movimenti = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private final List<DocumentiFonte.Documento> registro = new ArrayList<>();
    private int progressivo;
    private GUI_SituazioneImport_Pannello p;
    private final List<String> aperti = new ArrayList<>();

    @BeforeAll
    static void apre() {
        VarStatiche.setWorkingDirectory(tempDir + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
        VarCondivise.CompilaMappaChain();
        VarCondivise.CompilaMappaRetiSupportate();
    }

    @AfterAll
    static void chiude() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @AfterEach
    void rilascia() throws Exception {
        try (var s = DatabaseH2.connectionPersonale.createStatement()) {
            s.executeUpdate("DELETE FROM SITUAZIONE_IMPORT");
        }
        if (p == null) return;
        Tabelle.Tabelle_Rilascia(p.Elenco());
        Tabelle.Tabelle_Rilascia(p.Documenti());
    }

    /** Un movimento con una gamba sola: la quantità negativa esce. */
    private String[] mov(String quando, String wallet, String moneta, String qta, String euro) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = quando.replaceAll("[-: ]", "") + "00_" + wallet.replaceAll("\\W", "") + "_1_" + (++progressivo) + (qta.startsWith("-") ? "_PC" : "_DC");
        v[1] = quando;
        v[3] = wallet;
        int g = qta.startsWith("-") ? 8 : 11;
        v[g] = moneta;
        v[g + 1] = "Crypto";
        v[g + 2] = qta;
        v[15] = euro;
        v[22] = "A";
        movimenti.put(v[0], v);
        return v;
    }

    private void documento(int id, String nome, String tipo, String origine, String importato, String[]... righe) {
        DocumentiFonte.Documento d = new DocumentiFonte.Documento();
        d.Id = id;
        d.NomeOriginale = nome;
        d.Tipo = tipo;
        d.Origine = origine;
        d.DataImport = LocalDate.parse(importato).atTime(12, 0).atZone(ZoneId.of("Europe/Rome")).toInstant().toEpochMilli();
        registro.add(d);
        for (String[] v : righe) v[41] = String.valueOf(id);
    }

    private List<Wallet> calcola() {
        return Principale_SituazioneImport.Calcola(movimenti.values(), registro, w -> w.startsWith("0x") ? "Wallet 02" : w, g -> "MetaMask", SOGLIE);
    }

    private Wallet uno(String chiave) {
        return calcola().stream().filter(w -> w.chiave.equals(chiave)).findFirst().orElseThrow();
    }

    private static Contorno letto(Wallet w, String giorno, String ultimo) {
        long quando = LocalDate.parse(giorno).atTime(10, 0).atZone(ZoneId.of("Europe/Rome")).toInstant().toEpochMilli();
        return new Contorno(Map.of(w.chiave, new Lettura(quando, ultimo)), Set.of(), OGGI);
    }

    private static String stato(Wallet w, int anno, Contorno c) {
        return Principale_SituazioneImport.Stato(w, anno, c).testo();
    }

    private static List<String> titoli(Wallet w, int anno, Contorno c) {
        return Principale_SituazioneImport.Fatti(w, anno, c).stream().map(Fatto::titolo).toList();
    }

    // ------------------------------------------------------------------------------------------------ stato

    @Test
    void siFerma_soloSeDentroCeraAncoraQualcosa() {
        mov("2025-01-10 10:00", "Coinbase", "ETH", "2", "5000");
        mov("2025-08-14 18:22", "Coinbase", "ETH", "-1.5", "4000");
        Wallet w = uno("Coinbase");
        assertEquals("Si ferma ad agosto", stato(w, 2025, NIENTE));
        assertEquals("0,5 ETH", Principale_SituazioneImport.Resti(w));
        assertEquals("Fermo da 16 mesi", stato(w, 2026, NIENTE));

        mov("2025-08-14 18:23", "Coinbase", "ETH", "-0.5", "1300");
        w = uno("Coinbase");
        assertEquals("Svuotato", stato(w, 2025, NIENTE));
        assertEquals(Gruppo.CHIUSO, Principale_SituazioneImport.GruppoDi(w, 2025, NIENTE));
        assertEquals(List.of("Dopo il 14/08/2025 è vuoto", "I documenti di origine non sono registrati"), titoli(w, 2025, NIENTE));
    }

    @Test
    void unArrotondamentoOUnTokenScamNonSonoQualcosa_unTokenSenzaValoreSi() {
        mov("2025-01-10 10:00", "Bybit", "ETH", "1.00000001", "2500");
        mov("2025-02-10 10:00", "Bybit", "ETH", "-1", "2500");
        mov("2025-02-10 11:00", "Bybit", "REGALO **", "5000", "0.00");
        Wallet w = uno("Bybit");
        assertTrue(w.Vuoto() && w.soloArrotondamenti);
        assertEquals("Restano solo arrotondamenti", Principale_SituazioneImport.Stato(w, 2025, NIENTE).inPiu());
        mov("2025-02-10 12:00", "Bybit", "XYZ", "40", "0.00");
        assertFalse(uno("Bybit").Vuoto(), "senza un prezzo non si sa quanto vale");
        assertNull(uno("Bybit").resti.get(0).valore());
    }

    @Test
    void unSaldoNegativoNonEQualcosaCheResta() {
        mov("2025-02-10 10:00", "Kraken", "ETH", "-1", "2500");
        assertTrue(uno("Kraken").Vuoto());
    }

    @Test
    void prosegueConLAnnoDelMovimentoDopo() {
        mov("2023-05-10 10:00", "Kraken", "ETH", "1", "1800");
        mov("2026-03-10 10:00", "Kraken", "ETH", "1", "2500");
        Wallet w = uno("Kraken");
        assertEquals("Prosegue nel 2026", stato(w, 2023, NIENTE));
        assertEquals("Prosegue nel 2026", stato(w, 2025, NIENTE), "nel 2025 non ha movimenti, ma dopo sì");
        assertEquals(List.of("Prosegue dopo il 2025", "I documenti di origine non sono registrati"), titoli(w, 2025, NIENTE));
        assertEquals("Fermo da 9 mesi", stato(w, 2026, NIENTE));
        assertEquals("Arriva a marzo", stato(w, 2026, new Contorno(Map.of(), Set.of(), LocalDate.of(2026, 4, 1))));
        assertTrue(Principale_SituazioneImport.Dell(2022, calcola()).isEmpty(), "un wallet nato dopo non ha niente da dire sull'anno");
    }

    @Test
    void lettoDopoLAnno_nonEDaControllare() {
        mov("2025-02-12 10:00", A1 + " (ETH)", "ETH", "1", "2500");
        Wallet w = uno(A1 + " (ETH)");
        assertEquals("Si ferma a febbraio", stato(w, 2025, letto(w, "2025-11-30", w.istante)), "dicembre non l'ha letto nessuno");
        Contorno c = letto(w, "2026-08-30", w.istante);
        assertEquals("Letto il 30/08/2026", stato(w, 2025, c));
        assertTrue(titoli(w, 2025, c).contains("Letto il 30/08/2026"));
        assertEquals("Fermo da 22 mesi", stato(w, 2026, c), "per l'anno in corso serve uno scarico recente");
        assertEquals("Letto il 20/12/2026", stato(w, 2026, letto(w, "2026-12-20", w.istante)));
        assertEquals("Si ferma a febbraio", stato(w, 2025, letto(w, "2026-08-30", "20260101000000")), "i movimenti letti quel giorno sono stati cancellati");
    }

    @Test
    void nonAspettoAltriMovimenti() {
        mov("2022-01-20 10:00", "Ledger", "BTC", "0.1", "4000");
        Wallet w = uno("Ledger");
        assertEquals("Si ferma a gennaio 2022", stato(w, 2025, NIENTE), "anche negli anni dopo resta da guardare");
        Contorno c = new Contorno(Map.of(), Set.of("Ledger"), OGGI);
        assertEquals("Chiuso", stato(w, 2025, c));
        assertEquals("Nessuno si ferma", Principale_SituazioneImport.StatoCarta(calcola(), 2025, c).testo());
        assertEquals("1 si ferma", Principale_SituazioneImport.StatoCarta(calcola(), 2025, NIENTE).testo());
    }

    // ------------------------------------------------------------------------------------------------ da dove arrivano

    @Test
    void daDoveArrivano_eDocumentiConLaParteDelWallet() {
        String[] a = mov("2023-01-10 10:00", "Binance", "ETH", "1", "1500"), b = mov("2024-05-10 10:00", "Binance", "ETH", "1", "2500"), c = mov("2024-06-10 10:00", "Kraken", "ETH", "1", "2500"),
                m = mov("2024-07-10 10:00", "Binance", "ETH", "1", "2500"), au = mov("2024-08-10 10:00", "Binance", "ETH", "1", "2500");
        documento(1, "Binance-2023.csv", "CSV", "Binance CSV.json", "2026-08-15", a);
        documento(2, "scarico", "NDJSON", "binance", "2026-08-16", b, c);
        documento(3, "dalla chain", "NDJSON", "DeFi", "2026-08-16", au);
        m[22] = "M";
        au[22] = "AU";
        Wallet w = uno("Binance");
        assertEquals("CSV e API", w.ArrivaDa(), "una riga a mano o generata dal programma, anche con il documento di un altro wallet, non è una strada");
        assertEquals(Map.of(Principale_SituazioneImport.Via.CSV, 1, Principale_SituazioneImport.Via.API, 1, Principale_SituazioneImport.Via.A_MANO, 1, Principale_SituazioneImport.Via.PROGRAMMA, 1), w.vie);
        Principale_SituazioneImport.Documento d = w.documenti.get(2);
        assertEquals("2024-05-10", d.dal);
        assertEquals("2024-05-10", d.al, "il movimento di Kraken dello stesso scarico non conta");
        assertEquals(1, d.movimenti);

        String[] x = mov("2024-07-10 10:00", A1 + " (ARB)", "ETH", "1", "2500"), y = mov("2024-07-10 10:00", "Ledger", "ETH", "1", "2500");
        x[23] = "12345";
        y[22] = "M";
        assertEquals("Blockchain", uno(A1 + " (ARB)").ArrivaDa(), "importato prima dei documenti, ma ha il numero del blocco");
        assertEquals("A mano", uno("Ledger").ArrivaDa());
    }

    @Test
    void conCheCosaSiAggiorna() {
        mov("2024-07-10 10:00", A1 + " (ARB)", "ETH", "1", "2500");
        mov("2024-07-10 10:00", "OKX", "ETH", "1", "2500");
        mov("2024-07-10 10:00", "Coinbase", "ETH", "1", "2500");
        mov("2024-07-10 10:00", "Ledger", "ETH", "1", "2500")[22] = "M";
        Set<String> chiavi = Set.of("OKX");
        assertEquals(Azione.CATENA, Principale_SituazioneImport.ComeSiAggiorna(uno(A1 + " (ARB)"), chiavi));
        assertEquals(Azione.API, Principale_SituazioneImport.ComeSiAggiorna(uno("OKX"), chiavi));
        assertEquals(Azione.CSV, Principale_SituazioneImport.ComeSiAggiorna(uno("Coinbase"), chiavi));
        assertEquals(Azione.A_MANO, Principale_SituazioneImport.ComeSiAggiorna(uno("Ledger"), chiavi));
    }

    @Test
    void dueIndirizziDelloStessoGruppoSiDistinguono() {
        mov("2024-07-10 10:00", A1 + " (ARB)", "ETH", "1", "2500");
        mov("2024-07-10 10:00", A1 + " (ETH)", "ETH", "1", "2500");
        mov("2024-07-10 10:00", A2 + " (ETH)", "ETH", "1", "2500");
        assertEquals(List.of("MetaMask, ARB", "MetaMask, ETH, 0x1111…1111", "MetaMask, ETH, 0x2222…2222"), calcola().stream().map(w -> w.nome).toList());
        assertEquals("", Principale_SituazioneImport.Rete("Crypto.com App (vecchio)"), "una parentesi qualunque non è una rete");
    }

    @Test
    void ilSilenzioSiDiceSoloDoveIMovimentiSonoTanti() {
        for (int m = 1; m <= 12; m++) for (int g = 1; g <= 6; g++) mov(String.format("2023-%02d-%02d 10:00", m, g), "Coinbase", "ETH", "1", "1500");
        mov("2024-06-20 10:00", "Coinbase", "ETH", "1", "2500");
        mov("2023-01-10 10:00", "Ledger", "ETH", "1", "1500");
        mov("2025-01-10 10:00", "Ledger", "ETH", "1", "2500");
        assertTrue(titoli(uno("Coinbase"), 2024, NIENTE).contains("C'è un periodo di 6 mesi senza movimenti"), "" + titoli(uno("Coinbase"), 2024, NIENTE));
        assertNull(uno("Ledger").silenzio);
    }

    @Test
    void lUltimoMovimentoDaUnFile() {
        documento(1, "coinbase.csv", "CSV", "Coinbase CSV.json", "2026-08-20", mov("2025-08-14 18:22", "Coinbase", "ETH", "1", "2500"));
        Fatto f = Principale_SituazioneImport.Fatti(uno("Coinbase"), 2025, NIENTE).get(0);
        assertEquals("L'ultimo movimento viene da un file", f.titolo());
        assertEquals("coinbase.csv, importato il 20/08/2026.", f.testo());
    }

    // ------------------------------------------------------------------------------------------------ scheda

    private void apri() {
        p = new GUI_SituazioneImport_Pannello(new GUI_SituazioneImport_Pannello.Azioni() {
            @Override
            public void CaricaCsv(String exchange) {
                aperti.add("csv " + exchange);
            }

            @Override
            public void ExchangeApi(String exchange) {
                aperti.add("api " + exchange);
            }

            @Override
            public void Portafogli(String wallet) {
                aperti.add("portafogli " + wallet);
            }

            @Override
            public void NuovoMovimento(String wallet) {
                aperti.add("nuovo " + wallet);
            }

            @Override
            public void ApriMovimenti(String wallet, LocalDate dal, LocalDate al) {
                aperti.add(wallet + " " + dal + " " + al);
            }

            @Override
            public void GestioneDocumentale() {
                aperti.add("documentale");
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

    /** L'anno appena chiuso rispetto a oggi: la scheda usa la data vera. */
    private static final int CHIUSO = LocalDate.now().getYear() - 1;

    private void treWallet() {
        mov(CHIUSO + "-01-10 10:00", "Coinbase", "ETH", "1", "2500");
        mov(CHIUSO + "-08-14 18:22", "Coinbase", "ETH", "1", "2500");
        mov(CHIUSO + "-03-10 10:00", A1 + " (ARB)", "ETH", "1", "2500");
        mov((CHIUSO + 1) + "-01-01 10:00", A1 + " (ARB)", "ETH", "1", "2500");
        mov((CHIUSO - 2) + "-03-10 10:00", "MoonPay", "ETH", "1", "2500");
        mov((CHIUSO - 2) + "-03-11 10:00", "MoonPay", "ETH", "-1", "2500");
    }

    @Test
    void primaQuelliCheSiFermano_eIFiltriContano() {
        treWallet();
        apri();
        assertTrue(testi(p).contains("Lettura dei movimenti"), "prima del calcolo non si dice che l'archivio è vuoto");
        p.Mostra(calcola());
        assertEquals(List.of("Coinbase", A1 + " (ARB)", "MoonPay"), colonna(p.Elenco(), 7));
        assertTrue(testi(p).contains("Tutti (3)") && testi(p).contains("Si fermano (1)") && testi(p).contains("Aggiornati (1)") && testi(p).contains("Chiusi (1)"), testi(p));
        p.ScegliStato(GUI_SituazioneImport_Pannello.CHIUSI);
        assertEquals(List.of("MoonPay"), colonna(p.Elenco(), 7));
        p.ScegliStato(GUI_SituazioneImport_Pannello.TUTTI);
        p.Cerca("0x1111");
        assertEquals(List.of(A1 + " (ARB)"), colonna(p.Elenco(), 7), "si cerca anche nell'indirizzo per esteso");
        p.Cerca("");
        p.Mostra(List.of());
        assertTrue(testi(p).contains("Nessun movimento"));
    }

    @Test
    void ilWalletELAnnoSceltiSiRitrovanoDopoUnAggiornamento() {
        treWallet();
        apri();
        p.Mostra(calcola());
        assertEquals(4, p.Carte().size(), "dal primo anno a quello in corso");
        p.Carte().get(2).doClick(0);
        assertEquals(List.of("MoonPay"), colonna(p.Elenco(), 7), "gli altri sono nati dopo");
        p.Carte().get(1).doClick(0);
        p.ScegliWallet(A1 + " (ARB)");
        mov(CHIUSO + "-11-10 10:00", "Kraken", "ETH", "1", "2500");
        p.Mostra(calcola());
        assertEquals("MetaMask, ARB", p.Elenco().getValueAt(p.Elenco().getSelectedRow(), 0), "non quello che ora sta alla stessa riga");
        assertEquals(4, p.Elenco().getRowCount());
    }

    @Test
    void unClicSuUnMeseApreQuelMese() {
        treWallet();
        apri();
        p.Mostra(calcola());
        CalendarioImport c = p.Calendario();
        c.setSize(900, 300);
        clic(c, c.Centro(CHIUSO, 8));
        clic(c, c.Centro(CHIUSO, 9));
        clic(c, c.Centro(CHIUSO, 0));
        pulsante(p, "Vedi i movimenti").doClick();
        assertEquals(List.of("Coinbase " + CHIUSO + "-08-01 " + CHIUSO + "-08-31", "Coinbase " + CHIUSO + "-01-01 " + CHIUSO + "-12-31",
                "Coinbase " + CHIUSO + "-01-10 " + CHIUSO + "-08-14"), aperti, "un mese senza movimenti non apre niente");
        assertEquals("Agosto " + CHIUSO + ": 1 movimento, un clic lo apre", c.getToolTipText(evento(c, c.Centro(CHIUSO, 8))));
    }

    private static MouseEvent evento(Component c, Point q) {
        return new MouseEvent(c, MouseEvent.MOUSE_CLICKED, 0, 0, q.x, q.y, 1, false, MouseEvent.BUTTON1);
    }

    private static void clic(Component c, Point q) {
        for (var l : c.getMouseListeners()) l.mouseClicked(evento(c, q));
    }

    @Test
    void ilPulsanteApreLaFinestraDelWallet_eIlSegnoSiRicorda() {
        treWallet();
        apri();
        p.Mostra(calcola());
        pulsante(p, "Carica i suoi file").doClick();
        p.ScegliWallet(A1 + " (ARB)");
        pulsante(p, "Scarica dalla blockchain").doClick();
        assertEquals(List.of("csv Coinbase", "portafogli " + A1 + " (ARB)"), aperti);
        assertNull(pulsante(p, "Non aspetto altri movimenti"), "un wallet che prosegue non ha niente da segnare");
        p.ScegliWallet("Coinbase");
        pulsante(p, "Non aspetto altri movimenti").doClick();
        assertTrue(testi(p).contains("Si fermano (0)") && testi(p).contains("Chiusi (2)"), testi(p));
        assertEquals("Coinbase", colonna(p.Elenco(), 7).get(p.Elenco().getSelectedRow()), "resta scelto, anche se cambia posto");
        assertTrue(ScarichiWallet.NonAspettati().contains("Coinbase"));
        pulsante(p, "Non aspetto altri movimenti").doClick();
        assertTrue(testi(p).contains("Si fermano (1)"));
    }

    @Test
    void iDocumentiDelWalletScelto() {
        treWallet();
        documento(7, "coinbase.csv", "CSV", "Coinbase CSV.json", "2026-08-20", movimenti.values().stream().filter(v -> v[3].equals("Coinbase")).toArray(String[][]::new));
        apri();
        p.Mostra(calcola());
        p.MostraDocumenti(true);
        assertEquals(List.of("coinbase.csv"), colonna(p.Documenti(), 0));
        assertEquals(List.of("2"), colonna(p.Documenti(), 5));
        pulsante(p, "Gestione documentale").doClick();
        assertEquals(List.of("documentale"), aperti);
        p.ScegliWallet("MoonPay");
        assertNull(pulsante(p, "Gestione documentale"), "senza documenti si torna al calendario");
    }
}
