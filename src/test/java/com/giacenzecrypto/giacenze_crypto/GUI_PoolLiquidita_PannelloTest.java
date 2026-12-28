package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.*;

import com.giacenzecrypto.giacenze_crypto.Principale_PoolLiquidita.Genere;
import com.giacenzecrypto.giacenze_crypto.Principale_PoolLiquidita.Posizione;
import com.giacenzecrypto.giacenze_crypto.Principale_PoolVista.*;
import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Fatto;
import java.awt.Component;
import java.awt.Container;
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
 * La scheda <i>Pool di liquidità</i> ({@link GUI_PoolLiquidita_Pannello}, {@link Principale_PoolVista}): il conto di una posizione, il confronto col tenere, i
 * rientri nella stessa pool, che cosa non torna, l'effetto di segnare un token, e i filtri della scheda. Movimenti inventati.
 */
class GUI_PoolLiquidita_PannelloTest {

    @TempDir
    static Path tempDir;

    private static final String IND = "0x1111111111111111111111111111111111111111", ARB = IND + " (ARB)", CRO = IND + " (CRO)", NPM = "0x2222222222222222222222222222222222222222";
    private static final String NFT = "#123 (ARB:" + NPM + ")", LP = "TEST-LP", LP_ADDR = "0x3333333333333333333333333333333333333333", VAULT = "vDEMO", VAULT_ADDR = "0x4444444444444444444444444444444444444444";
    /** Il prezzo di oggi di ogni moneta, per le aperte. */
    private static final Map<String, String> OGGI = Map.of("ETH", "3000", "USDC", "1", "CRO", "0.10", LP, "20");

    private TreeMap<String, String[]> mappaOriginale;
    private Principale_PoolLiquidita.Prezzatore fonteOriginale;
    private java.util.function.Function<List<Moneta>, PrezziIstantanei.Istantanea> adessoOriginale;
    private GUI_PoolLiquidita_Pannello p;
    private final List<String> chiesto = new ArrayList<>();
    private int n;

    @BeforeAll
    static void apre() throws Exception {
        VarStatiche.setWorkingDirectory(tempDir + "/");
        Files.createDirectories(tempDir.resolve("config/varie"));
        Files.copy(Path.of("config/varie/TokenPool.json"), tempDir.resolve("config/varie/TokenPool.json"));
        TokenPool.Ricarica();
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
        VarCondivise.CompilaMappaChain();
        VarCondivise.CompilaMappaRetiSupportate();
        DatabaseH2.Pers_GruppoWallet_Scrivi(ARB, "Wallet 03");
        DatabaseH2.Pers_GruppoWallet_Scrivi(CRO, "Wallet 03");
        DatabaseH2.Pers_GruppoAlias_Scrivi("Wallet 03", "MetaMask", false);
    }

    @AfterAll
    static void chiude() throws Exception {
        TokenPool.Ricarica();
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @BeforeEach
    void vuota() {
        mappaOriginale = Principale.MappaCryptoWallet;
        Principale.MappaCryptoWallet = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        fonteOriginale = GUI_PoolLiquidita_Pannello.FontePrezzi;
        adessoOriginale = GUI_PoolLiquidita_Pannello.FonteAdesso;
        GUI_PoolLiquidita_Pannello.FontePrezzi = (m, i) -> OGGI.containsKey(m.Moneta) ? new BigDecimal(OGGI.get(m.Moneta)).multiply(new BigDecimal(m.Qta)) : null;
        GUI_PoolLiquidita_Pannello.FonteAdesso = m -> null;
        n = 0;
    }

    @AfterEach
    void rimette() {
        Principale.MappaCryptoWallet = mappaOriginale;
        GUI_PoolLiquidita_Pannello.FontePrezzi = fonteOriginale;
        GUI_PoolLiquidita_Pannello.FonteAdesso = adessoOriginale;
        for (String k : List.of(LP_ADDR, VAULT_ADDR)) DatabaseH2.Pers_TokenPool_Cancella("addr:" + k);
        if (p != null) for (JTable t : p.TutteLeTabelle()) Tabelle.Tabelle_Rilascia(t);
    }

    // ------------------------------------------------------------------------------------------------ dati

    private static String[] token(String m) {
        return switch (m) {
            case NFT -> new String[] {"NFT", NPM, "Uniswap V3 Positions NFT-V1"};
            case LP -> new String[] {"Crypto", LP_ADDR, "Test LPs"};
            case VAULT -> new String[] {"Crypto", VAULT_ADDR, "Demo quota"};
            default -> new String[] {"Crypto", m, m};
        };
    }

    private String[] riga(String data, String wallet, String hash, String cat, String mu, String qu, String me, String qe, String valore) {
        String rete = wallet.substring(wallet.indexOf('(') + 1, wallet.length() - 1);
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = data.replaceAll("[^0-9]", "") + "00_BC." + rete + "." + IND + "." + hash + "_" + String.format("%02d", ++n) + "_1_" + cat;
        v[1] = data;
        v[3] = wallet;
        v[4] = "Wallet";
        v[5] = cat.equals("CM") ? "COMMISSIONI" : cat.equals("SC") ? "SCAMBIO CRYPTO" : cat.equals("PC") ? "PRELIEVO CRYPTO" : "DEPOSITO CRYPTO";
        v[8] = mu;
        v[10] = qu.isEmpty() ? "" : "-" + qu;
        v[11] = me;
        v[13] = qe;
        v[15] = valore;
        v[24] = hash;
        v[32] = "SI";
        v[34] = rete;
        for (int[] g : new int[][] {{8, 9, 26, 25}, {11, 12, 28, 27}}) if (!v[g[0]].isEmpty()) for (int i = 0; i < 3; i++) v[g[i + 1]] = token(v[g[0]])[i];
        Principale.MappaCryptoWallet.put(v[0], v);
        return v;
    }

    /** NFT chiusa: +345 di risultato, -155 contro il tenere, 6 di plusvalenza. */
    private void nft() {
        riga("2025-01-01 10:00", ARB, "0xa1", "SC", "ETH", "1", NFT, "0.5", "2000.00");
        riga("2025-01-01 10:00", ARB, "0xa1", "SC", "USDC", "2000", NFT, "0.5", "2000.00");
        riga("2025-01-01 10:00", ARB, "0xa1", "CM", "ETH", "0.001", "", "", "3.00");
        String[] c = riga("2025-06-01 12:00", ARB, "0xb2", "SC", NFT, "0.5", "ETH", "0.8", "2000.00");
        c[19] = "6.00";
        riga("2025-06-01 12:00", ARB, "0xb2", "SC", NFT, "0.5", "USDC", "2200", "2200.00");
        String[] f = riga("2025-06-01 12:00", ARB, "0xb2", "DC", "", "", "ETH", "0.06", "150.00");
        f[5] = PosizioniLiquidita.CAMPO5_REWARD;
        f[18] = PosizioniLiquidita.CAMPO18_REWARD;
        riga("2025-06-01 12:00", ARB, "0xb2", "CM", "ETH", "0.001", "", "", "2.00");
    }

    /** Lo stesso token LP: due volte chiuso, la terza aperto. */
    private void lp() {
        riga("2022-02-01 10:00", CRO, "0xc1", "SC", "CRO", "1000", LP, "10", "500.00");
        riga("2022-05-01 10:00", CRO, "0xc2", "SC", LP, "10", "CRO", "1100", "330.00");
        riga("2023-01-10 10:00", CRO, "0xc3", "SC", "CRO", "1000", LP, "10", "70.00");
        riga("2023-02-10 10:00", CRO, "0xc4", "SC", LP, "10", "CRO", "990", "79.20");
        riga("2026-03-01 10:00", CRO, "0xc5", "SC", "CRO", "900", LP, "5", "81.00");
    }

    private void vault() {
        riga("2025-03-04 11:20", ARB, "0xd1", "SC", "USDC", "100", VAULT, "90", "95.00");
        riga("2025-09-01 10:00", ARB, "0xd2", "SC", VAULT, "90", "USDC", "104", "99.00");
    }

    private static Vista vista() {
        Vista v = Principale_PoolVista.Calcola();
        for (Posizione x : v.quadro().Posizioni()) Principale_PoolLiquidita.Valuta(x, GUI_PoolLiquidita_Pannello.FontePrezzi, System.currentTimeMillis());
        return v;
    }

    private static String testo(List<Fatto> l) {
        return l.stream().map(f -> f.titolo() + "\n" + f.testo()).collect(Collectors.joining("\n"));
    }

    // ------------------------------------------------------------------------------------------------ la vista

    @Test
    void ilContoSiLeggeComeUnaSomma() {
        nft();
        lp();
        Vista v = vista();
        for (Posizione x : v.quadro().Posizioni()) {
            List<Voce> c = Principale_PoolVista.Conto(x);
            BigDecimal somma = c.subList(0, c.size() - 1).stream().map(Voce::importo).reduce(BigDecimal.ZERO, BigDecimal::add);
            assertEquals(0, somma.compareTo(c.get(c.size() - 1).importo()), x.Nome);
            assertEquals("Risultato", c.get(c.size() - 1).nome());
        }
        Posizione u = v.Posizioni(false).get(0);
        assertEquals("ETH/USDC", u.Nome);
        assertEquals(List.of("Hai versato", "Hai ritirato", "Commissioni incassate", "Costi di rete", "Risultato"), Principale_PoolVista.Conto(u).stream().map(Voce::nome).toList());
        assertEquals("+8,6%", Principale_PoolVista.Percento(u));
        assertEquals("5 mesi", Principale_PoolVista.Durata(u, LocalDate.of(2026, 1, 1)));
        assertEquals("Uniswap V3", Principale_PoolVista.Famiglia(u));
        assertEquals("MetaMask, ARB", v.Dove(u));
        assertEquals("Chiusa in guadagno", Principale_PoolVista.Stato(v, u).testo());
        Posizione a = v.Posizioni(true).get(0);
        assertEquals(List.of("Hai versato", "Vale oggi", "Risultato"), Principale_PoolVista.Conto(a).stream().map(Voce::nome).toList());
        assertEquals(0, new BigDecimal("19").compareTo(a.Risultato()), "5 a 20, meno 81");
        assertEquals("CRO", Principale_PoolVista.NomeBreve(a));
    }

    @Test
    void ilConfrontoDiceInUnaFraseSeLaPoolHaResoDiPiu() {
        nft();
        lp();
        Vista v = vista();
        Posizione u = v.Posizioni(false).get(0);
        Confronto c = Principale_PoolVista.Confronto(u);
        assertEquals("La pool ha reso 155,00 € in meno.", c.Esito());
        assertEquals(0, new BigDecimal("4500").compareTo(c.ferme()));
        assertEquals(0, c.pool().subtract(c.ferme()).compareTo(c.differenza()));
        assertEquals("Ai prezzi del 01/06/2025, commissioni e costi di rete compresi.", Principale_PoolVista.QuandoConfronto(u));
        assertEquals("La pool ha reso 10,00 € in più.", Principale_PoolVista.Confronto(v.Posizioni(true).get(0)).Esito(), "5 a 20, contro 900 CRO a 0,10");
        //senza un prezzo dice di che cosa
        Posizione a = v.Posizioni(true).get(0);
        Principale_PoolLiquidita.Valuta(a, (m, i) -> null, System.currentTimeMillis());
        assertNull(Principale_PoolVista.Confronto(a));
        assertEquals("Per il confronto serve il prezzo di oggi di TEST-LP, CRO.", Principale_PoolVista.SenzaConfronto(v, a));
        assertEquals("Senza prezzo di oggi", Principale_PoolVista.Stato(v, a).testo());
    }

    @Test
    void leAltreVolteNellaStessaPool() {
        nft();
        lp();
        Vista v = vista();
        List<Posizione> l = v.StessaPool(v.Posizioni(true).get(0));
        assertEquals(List.of("2022-02-01 10:00", "2023-01-10 10:00", "2026-03-01 10:00"), l.stream().map(x -> x.Apertura).toList());
        assertEquals(0, new BigDecimal("-141.8").compareTo(Principale_PoolVista.Somma(l, Posizione::Risultato)), "-170 + 9,2 + 19");
        assertTrue(v.StessaPool(v.Posizioni(false).get(0)).isEmpty(), "un NFT è uno per posizione");
        assertEquals(List.of("2025", "2023", "2022"), v.Anni());
    }

    @Test
    void laPlusvalenzaStaAParteEDicePerche() {
        nft();
        lp();
        Vista v = vista();
        assertEquals("{2025=6.00}", Principale_PoolVista.Plusvalenze(v.Posizioni(false).get(0)).toString());
        assertTrue(Principale_PoolVista.SpiegaPlusvalenza(v, v.Posizioni(false).get(0)).contains("i due numeri non si sommano"));
        assertTrue(Principale_PoolVista.SpiegaPlusvalenza(v, v.Posizioni(true).get(0)).endsWith("passa dalle monete versate al token della pool."));
        //una riga che il motore ha contato come cessione: il costo non è passato, e non lo si dice
        Principale.MappaCryptoWallet.values().stream().filter(r -> r[24].equals("0xc5")).findFirst().orElseThrow()[33] = "S";
        v = vista();
        assertEquals("Nessuna plusvalenza dai movimenti di questa posizione.", Principale_PoolVista.SpiegaPlusvalenza(v, v.Posizioni(true).get(0)));
    }

    @Test
    void ogniProblemaDiceLEffettoEHaIlSuoPulsante() {
        nft();
        lp();
        String[] senza = riga("2026-04-01 10:00", CRO, "0xc6", "SC", "CRO", "100", LP, "1", "0.00");
        senza[32] = "NO";
        String[] esce = riga("2026-05-01 10:00", CRO, "0xc7", "PC", LP, "6", "", "", "130.00");
        String[] f = riga("2026-06-01 10:00", ARB, "0xe1", "DC", "", "", "ETH", "0.01", "30.00");
        f[5] = PosizioniLiquidita.CAMPO5_REWARD;
        Vista v = vista();
        assertEquals(List.of(Genere.COMMISSIONI_SENZA_POSIZIONE, Genere.USCITA_DA_CLASSIFICARE, Genere.SENZA_PREZZO), v.controlli().stream().map(c -> c.problema().Genere()).toList(), "dal più recente");
        assertEquals(List.of(Azione.GUARDA, Azione.CLASSIFICA, Azione.SCRIVI_PREZZO), v.controlli().stream().map(Controllo::azione).toList());
        Posizione x = v.Posizioni(false).get(0);
        assertEquals("Da classificare", Principale_PoolVista.Stato(v, x).testo());
        assertEquals("Il confronto si può fare quando il prelievo del 01/05/2026 è classificato.", Principale_PoolVista.SenzaConfronto(v, x));
        assertNull(x.Risultato());
        assertTrue(Principale_PoolVista.NotaConto(x).contains("non ha un prezzo"));
        assertEquals(2, Principale_PoolVista.Di(v, x).size());
        assertTrue(testo(v.controlli().get(2).fatti()).contains("Può cambiare anche le plusvalenze"));
        for (Controllo c : v.controlli()) assertFalse((c.che() + c.effetto() + testo(c.fatti())).contains(";"));
        esce[18] = "PCO - CASHOUT O SIMILARE";
        v = vista();
        assertEquals("Manca un prezzo", Principale_PoolVista.Stato(v, v.Posizioni(false).get(0)).testo());
        assertTrue(Principale_PoolVista.SenzaConfronto(v, v.Posizioni(false).get(0)).startsWith("Il token della pool è entrato o uscito da solo"));
    }

    /** L'effetto si vede prima di scegliere, senza scrivere niente. */
    @Test
    void segnareUnTokenDicePrimaChePosizioneCompare() {
        lp();
        vault();
        Vista v = vista();
        AltroToken a = Principale_PoolVista.AltriToken(Principale.MappaCryptoWallet.values(), v.quadro()).stream().filter(t -> t.simbolo().equals(VAULT)).findFirst().orElseThrow();
        assertEquals(2, a.movimenti());
        Prova si = Principale_PoolVista.Prova(v.quadro(), a.chiave(), TokenPool.SI);
        assertEquals(1, si.compaiono().size());
        assertTrue(si.spariscono().isEmpty());
        assertTrue(testo(Principale_PoolVista.Fatti(si)).contains("dal 04/03/2025 al 01/09/2025, versato 95,00 €, risultato +4,00 €."), testo(Principale_PoolVista.Fatti(si)));
        Prova no = Principale_PoolVista.Prova(v.quadro(), "addr:" + LP_ADDR, TokenPool.NO);
        assertEquals(3, no.spariscono().size());
        assertTrue(testo(Principale_PoolVista.Fatti(no)).startsWith("Spariscono 3 posizioni"));
        assertTrue(testo(Principale_PoolVista.Fatti(Principale_PoolVista.Prova(v.quadro(), "simbolo:NIENTE", TokenPool.SI))).startsWith("Le posizioni restano le stesse"));
        assertTrue(DatabaseH2.Pers_TokenPool_LeggiTutte().isEmpty(), "niente è stato scritto");
        assertTrue(Principale_PoolVista.AltriToken(Principale.MappaCryptoWallet.values(), v.quadro()).stream().noneMatch(t -> t.simbolo().equals(LP)), "quelli riconosciuti stanno nell'altro elenco");
    }

    @Test
    void iMovimentiSiTrovanoConIlTokenSeEScrittoInUnModoSolo() {
        nft();
        lp();
        Vista v = vista();
        assertEquals(NFT, Principale_PoolVista.TokenDeiMovimenti(v.Posizioni(false).get(0)));
        assertEquals(LP, Principale_PoolVista.TokenDeiMovimenti(v.Posizioni(true).get(0)));
        String[] mano = riga("2026-04-01 10:00", CRO, "0xc6", "SC", "CRO", "100", LP, "1", "9.00");
        mano[11] = LP + " (" + LP_ADDR + ")";
        assertNull(Principale_PoolVista.TokenDeiMovimenti(vista().Posizioni(true).get(0)));
    }

    // ------------------------------------------------------------------------------------------------ la scheda

    private void apri() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            p = new GUI_PoolLiquidita_Pannello(new GUI_PoolLiquidita_Pannello.Azioni() {
                @Override
                public void ApriMovimenti(String wallet, String sottoWallet, String moneta, LocalDate dal, LocalDate al) {
                    chiesto.add("movimenti " + wallet + " " + sottoWallet + " " + moneta + " " + dal + " " + al);
                }

                @Override
                public void Dettaglio(String id) {
                    chiesto.add("dettaglio " + id);
                }

                @Override
                public void Classifica(String id) {
                    chiesto.add("classifica " + id);
                }

                @Override
                public void ScriviPrezzo(String id) {
                    chiesto.add("prezzo " + id);
                }

                @Override
                public void Portafogli() {
                    chiesto.add("portafogli");
                }
            });
            p.setSize(1440, 900);
            p.Ricarica();
        });
        prezzi();
    }

    /** Aspetta che la valutazione sia finita e scritta. */
    private void prezzi() throws Exception {
        if (p.LaValutazione() != null) p.LaValutazione().get();
        for (int i = 0; i < 40 && p.LaVista().quadro().Posizioni().stream().anyMatch(x -> !x.Valutata); i++) Thread.sleep(25);
        for (int i = 0; i < 3; i++) SwingUtilities.invokeAndWait(() -> { });
        Thread.sleep(60);
        SwingUtilities.invokeAndWait(() -> { });
    }

    private static List<Component> tutti(Container c) {
        List<Component> l = new ArrayList<>();
        for (Component k : c.getComponents()) {
            if (!k.isVisible()) continue;
            l.add(k);
            if (k instanceof Container x) l.addAll(tutti(x));
        }
        return l;
    }

    private String testi() {
        return tutti(p).stream().map(k -> k instanceof JLabel l ? l.getText() : k instanceof JTextComponent t ? t.getText() : k instanceof AbstractButton b ? b.getText() : "").filter(s -> s != null && !s.isBlank()).collect(Collectors.joining("\n"));
    }

    private void premi(String testo) throws Exception {
        AbstractButton b = tutti(p).stream().filter(k -> k instanceof AbstractButton x && testo.equals(x.getText())).map(k -> (AbstractButton) k).findFirst().orElseThrow(() -> new AssertionError(testo + " fra\n" + testi()));
        SwingUtilities.invokeAndWait(() -> b.doClick(0));
    }

    private void carta(int i) throws Exception {
        SwingUtilities.invokeAndWait(() -> p.Carte().get(i).doClick(0));
    }

    private List<Object> colonna(int c) {
        List<Object> l = new ArrayList<>();
        for (int i = 0; i < p.Elenco().getRowCount(); i++) l.add(p.Elenco().getModel().getValueAt(p.Elenco().convertRowIndexToModel(i), c));
        return l;
    }

    @Test
    void siApreSulleAperte_eLeCarteFiltrano() throws Exception {
        nft();
        lp();
        apri();
        assertEquals(List.of("CRO (TEST-LP)"), colonna(0));
        assertTrue(testi().contains("valgono 100,00 €"), testi());
        assertTrue(testi().contains("+23,5% in"), testi());
        carta(1);
        assertEquals(List.of("ETH/USDC", "CRO (TEST-LP)", "CRO (TEST-LP)"), colonna(0));
        assertTrue(testi().contains("La storia di ETH/USDC") && testi().contains("La pool ha reso 155,00 € in meno."), testi());
        premi("2022 (1)");
        assertEquals(List.of("2022-02-01 10:00"), colonna(2));
        assertTrue(testi().contains("Le altre volte in questa pool") || testi().contains("LE ALTRE VOLTE"), testi());
        premi("Tutte (3)");
        SwingUtilities.invokeAndWait(() -> p.Ricerca().setText("uniswap"));
        assertEquals(List.of("ETH/USDC"), colonna(0));
        SwingUtilities.invokeAndWait(() -> p.Ricerca().setText("niente di niente"));
        assertTrue(testi().contains("Niente con questi filtri"), testi());
        SwingUtilities.invokeAndWait(() -> {
            p.Ricerca().setText("");
            p.MenuTipo().setSelectedIndex(2);
        });
        assertEquals(2, p.Elenco().getRowCount(), "solo i token LP");
        SwingUtilities.invokeAndWait(() -> {
            p.MenuTipo().setSelectedIndex(0);
            p.MenuDove().setSelectedIndex(1);
        });
        assertEquals("MetaMask, ARB", p.MenuDove().getSelectedItem().toString());
        assertEquals(List.of("ETH/USDC"), colonna(0));
    }

    @Test
    void laRigaScelta_siRitrovaConLaChiaveDopoUnaRilettura() throws Exception {
        nft();
        lp();
        apri();
        carta(1);
        SwingUtilities.invokeAndWait(() -> p.Elenco().setRowSelectionInterval(2, 2));
        assertTrue(testi().contains("-170,00 €"), testi());
        vault();
        DatabaseH2.Pers_TokenPool_Scrivi("addr:" + VAULT_ADDR, TokenPool.SI, VAULT);
        SwingUtilities.invokeAndWait(p::Ricarica);
        prezzi();
        assertEquals(4, p.Elenco().getRowCount());
        assertEquals("2022-02-01 10:00", colonna(2).get(p.Elenco().getSelectedRow()));
        premi("Vedi i movimenti");
        assertEquals("movimenti " + CRO + " null " + LP + " 2022-02-01 2022-05-01", chiesto.get(0));
    }

    @Test
    void laStoriaDiTutteQuelleInElenco() throws Exception {
        lp();
        nft();
        apri();
        carta(1);
        JTable storia = p.TutteLeTabelle().get(1);
        assertEquals(3, storia.getRowCount(), "apertura, chiusura e commissioni della NFT");
        premi("Tutte in elenco");
        assertEquals(7, storia.getRowCount());
        assertTrue(String.valueOf(storia.getModel().getValueAt(0, 0)).startsWith("2025-06-01"), "dalla più recente");
        premi("2022 (1)");
        assertEquals(2, storia.getRowCount(), "segue i filtri dell'elenco");
    }

    @Test
    void ciCheNonHaUnPrezzo_nonEntraNelTotale_eIlPulsanteLoChiede() throws Exception {
        nft();
        lp();
        String[] v = Principale.MappaCryptoWallet.values().stream().filter(r -> r[24].equals("0xc3")).findFirst().orElseThrow();
        v[15] = "0.00";
        v[32] = "NO";
        apri();
        carta(1);
        assertTrue(testi().contains("risultato +175,00 €, 1 senza risultato"), testi());
        SwingUtilities.invokeAndWait(() -> p.Elenco().setRowSelectionInterval(1, 1));
        assertNull(colonna(7).get(1));
        assertTrue(testi().contains("Manca un prezzo") && testi().contains("risultato non calcolabile"), testi());
        premi("Scrivi il prezzo che manca");
        assertEquals(List.of("prezzo " + v[0]), chiesto);
        carta(2);
        assertEquals(1, p.Elenco().getRowCount());
        premi("Vai alla posizione");
        assertEquals("2023-01-10 10:00", colonna(2).get(p.Elenco().getSelectedRow()));
    }

    @Test
    void siSegnaUnTokenDallaScheda() throws Exception {
        lp();
        vault();
        apri();
        carta(3);
        assertEquals(List.of(LP), colonna(0));
        assertTrue(testi().contains("Spariscono 3 posizioni"), testi());
        premi("Segna un altro token");
        JTable altri = p.TutteLeTabelle().get(5);
        SwingUtilities.invokeAndWait(() -> p.Ricerca().setText("demo quota"));
        assertEquals(1, altri.getRowCount());
        SwingUtilities.invokeAndWait(() -> altri.setRowSelectionInterval(0, 0));
        assertTrue(testi().contains("Compare una posizione") && testi().contains("Non riconosciuto"), testi());
        assertTrue(DatabaseH2.Pers_TokenPool_LeggiTutte().isEmpty());
        premi("È di una pool");
        prezzi();
        assertEquals(Map.of("addr:" + VAULT_ADDR, TokenPool.SI), new HashMap<>(DatabaseH2.Pers_TokenPool_LeggiTutte()));
        assertEquals(1, p.Elenco().getRowCount(), "con la ricerca resta solo lui, adesso fra i riconosciuti");
        assertTrue(testi().contains("Sparisce una posizione"), testi());
        premi("Decide il programma");
        assertTrue(DatabaseH2.Pers_TokenPool_LeggiTutte().isEmpty());
        prezzi();
    }

    @Test
    void senzaPosizioniDiceDaDoveArrivano() throws Exception {
        riga("2025-03-04 11:20", ARB, "0xd1", "SC", "USDC", "100", "ETH", "0.05", "95.00");
        apri();
        assertTrue(testi().contains("Nei tuoi movimenti non ci sono posizioni"), testi());
        premi("Gestione portafogli");
        assertEquals(List.of("portafogli"), chiesto);
        premi("Segna un token");
        assertTrue(testi().contains("Gli altri token dei tuoi movimenti"), testi());
    }
}
