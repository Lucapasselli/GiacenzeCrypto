package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.List;
import java.util.TreeMap;
import java.util.stream.IntStream;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.RowSorter;
import javax.swing.SortOrder;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Il nome della collezione davanti a numero e contratto di un NFT ({@link NomiNFT}): solo a video, mai nelle righe. Nomi e contratti inventati.
 */
class NomiNFTTest {
    private static final String GIOCO = "0x52a1c07be94d6f3380ab19e2d47c5f6608b3e71d", ALTRO = "0xc1290f73ae58d4b60717fe3925a8bb04d6631ec2";
    private static final String SOLANA = "Nft7Demo1111111111111111111111111111111111";

    private TreeMap<String, String[]> prima;

    @BeforeAll
    static void registra() {
        FontApplicazione.Registra();
    }

    @BeforeEach
    void archivioVuoto() {
        prima = Principale.MappaCryptoWallet;
        Principale.MappaCryptoWallet = new TreeMap<>();
        NomiNFT.Dimentica();
    }

    @AfterEach
    void rimetti() {
        Principale.MappaCryptoWallet = prima;
        NomiNFT.Dimentica();
    }

    /** Il testo che la tabella scrive in una cella. */
    private static String mostrato(String testo) {
        return Tabelle.TestoCella(NomiNFT.InCella(testo), testo);
    }

    private static String evm(String numero, String contratto) {
        return (numero.isEmpty() ? "" : "#" + numero + " ") + "(ARB:" + contratto + ")";
    }

    private static String[] riga(String id, boolean entra, String moneta, String tipo, String nome) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = id + "_Wallet_1_1_" + (entra ? "DC" : "PC");
        v[1] = "2026-03-02 10:00";
        v[3] = "Wallet";
        v[5] = entra ? "DEPOSITO CRYPTO" : "PRELIEVO CRYPTO";
        v[entra ? 11 : 8] = moneta;
        v[entra ? 12 : 9] = tipo;
        v[entra ? 13 : 10] = entra ? "1" : "-1";
        v[entra ? 27 : 25] = nome;
        v[34] = "ARB";
        Principale.MappaCryptoWallet.put(v[0], v);
        return v;
    }

    // ------------------------------------------------------------------------------------------------ il nome

    @Test
    void ilNomeVieneDavantiENienteSiPerde() {
        String m = evm("3", GIOCO);
        String[] v = riga("20260302100000", true, m, "NFT", "Pirati dell'Egeo"), copia = v.clone();
        NomiNFT.Nft n = NomiNFT.Di(m);
        assertEquals("Pirati dell'Egeo", n.Sopra());
        assertEquals("#3 · ARB:0x52a1…e71d", n.Sotto());
        assertEquals("Pirati dell'Egeo #3 (ARB:0x52a1…e71d)", n.InRiga());
        assertEquals("Pirati dell'Egeo #3", n.Breve());
        assertEquals("Pirati dell'Egeo " + m, n.Intero());
        assertEquals("Pirati dell'Egeo #3 (ARB:0x52a1…e71d)", GUI_LiFoTransazione.MonetaCorta(m));
        assertEquals("NFT", NomiNFT.Uno(m));
        assertArrayEquals(copia, v, "il nome della moneta è la chiave della pila LIFO: si cambia solo il disegno");
        //un altro pezzo della stessa collezione, mai visto nell'archivio
        assertEquals("Pirati dell'Egeo #17", NomiNFT.Breve(evm("17", GIOCO)));
    }

    @Test
    void unNumeroNonEUnNome() {
        String m = evm("417", ALTRO);
        riga("20260302100000", true, m, "NFT", "417");
        NomiNFT.Nft n = NomiNFT.Di(m);
        assertEquals("Senza nome", n.Sopra());
        assertEquals("#417 (ARB:0xc129…1ec2)", n.InRiga(), "come prima");
        assertEquals("NFT #417", n.Breve());
        FontMetrics f = new JLabel().getFontMetrics(new Font("Noto Sans", Font.PLAIN, 12));
        assertEquals("#417 (ARB:0xc129…1ec2)", n.CheCiSta("", f, 400));
        assertEquals("#417", n.CheCiSta("", f, 110), "senza posto esce il contratto, non la sua fine");
        assertEquals(m, n.Intero());
        for (String s : new String[] {null, "", "  ", "#417", "1.000", ALTRO}) assertEquals("", NomiNFT.Pulisci(s), "" + s);
        assertEquals("$100", NomiNFT.Pulisci("$100"));
    }

    @Test
    void lEtichettaDellUtenteRestaDavanti() {
        riga("20260302100000", true, evm("3", GIOCO), "NFT", "Pirati dell'Egeo");
        assertEquals("Spada · Pirati dell'Egeo", NomiNFT.Di("Spada " + evm("3", GIOCO)).nome());
        assertEquals("Pirati dell'Egeo", NomiNFT.Di("pirati " + evm("3", GIOCO)).nome(), "una dice già l'altra");
        assertEquals("I miei Pirati dell'Egeo", NomiNFT.Di("I miei Pirati dell'Egeo " + evm("3", GIOCO)).nome());
        assertEquals("Spada", NomiNFT.Di("Spada " + evm("5", ALTRO)).nome(), "senza il nome della collezione basta la sua");
    }

    @Test
    void loScamRestaSegnatoEUnContrattoSenzaNumeroSiLegge() {
        riga("20260302100000", true, evm("", GIOCO) + " **", "NFT", "Claim 2.000 ARB: sito-finto.example");
        NomiNFT.Nft n = NomiNFT.Di(evm("", GIOCO) + " **");
        assertEquals("ARB:0x52a1…e71d **", n.Sotto());
        assertEquals("Claim 2.000 ARB: sito-finto.example (ARB:0x52a1…e71d) **", n.InRiga());
        assertEquals("Claim 2.000 ARB: sito-finto.example **", n.Breve());
    }

    @Test
    void diDueNomiValeIlPiuRecenteEPrimaQuelloDelPezzo() {
        riga("20260302100000", true, evm("3", GIOCO), "NFT", "Nome vecchio");
        riga("20260402100000", false, evm("4", GIOCO), "NFT", "Nome nuovo");
        assertEquals("Nome vecchio", NomiNFT.Di(evm("3", GIOCO)).nome(), "questo pezzo si chiama così");
        assertEquals("Nome nuovo", NomiNFT.Di(evm("9", GIOCO)).nome());
    }

    @Test
    void fuoriDaEvmLoDiceIlTipoDellaRiga() {
        String m = "OWP (" + SOLANA + ")", lp = "ABC-LP (" + GIOCO + ")";
        riga("20260302100000", true, m, "NFT", "Posizione della laguna")[34] = "SOL";
        riga("20260302110000", true, lp, "Crypto", "ABC LP");
        NomiNFT.Nft n = NomiNFT.Di(m);
        assertEquals("OWP · Posizione della laguna", n.nome());
        assertTrue(n.Sotto().endsWith("Nft7…1111"), n.Sotto());
        assertEquals("OWP · Posizione della laguna", n.Breve());
        assertNull(NomiNFT.Di(lp), "un token LP non è un NFT");
        assertEquals("ABC-LP (0x52a1…e71d)", GUI_LiFoTransazione.MonetaCorta(lp));
        for (String s : new String[] {null, "", "ETH", "Un testo qualunque (con una parentesi)"}) assertNull(NomiNFT.Di(s));
    }

    @Test
    void ilSegnoDiScamSiLeggePrimaCheArriviAiMovimenti() {
        String m = "OWP (" + SOLANA + ")", nome = "OWP · Posizione della laguna", segnato = m + " **";
        String[] v = riga("20260302100000", true, m, "NFT", "Posizione della laguna");
        v[34] = "SOL";
        String prima = mostrato(m);
        assertTrue(prima.startsWith(nome) && !prima.endsWith("**"), prima);
        assertEquals(prima + " **", mostrato(segnato), "appena segnato");
        assertEquals("1 " + prima + " **", mostrato("1 " + segnato));
        assertTrue(NomiNFT.Di(segnato).scam() && !NomiNFT.Di(m).scam());
        v[11] = segnato;
        NomiNFT.Dimentica();
        assertEquals(prima + " **", mostrato(segnato));
        assertEquals(prima, mostrato(m), "appena tolto");
        assertEquals(nome, NomiNFT.Di(segnato).nome());
    }

    @Test
    void unNomeEstraneoNonPuoDiventareHtmlNeRovesciareIlTesto() {
        String m = evm("1", GIOCO);
        riga("20260302100000", true, m, "NFT", "<html><img src='http://sito-finto.example/a.png'>\u202eotnemagap\nPremio");
        String n = NomiNFT.Di(m).nome();
        assertFalse(n.contains("<"), n);
        assertFalse(n.contains("\u202e") || n.contains("\n"), n);
        assertFalse(javax.swing.plaf.basic.BasicHTML.isHTMLString(NomiNFT.InRiga(m)));
    }

    @Test
    void iNomiSeguonoIMovimenti() {
        String m = evm("3", GIOCO);
        assertEquals("", NomiNFT.Di(m).nome());
        riga("20260302100000", true, m, "NFT", "Pirati dell'Egeo");
        assertEquals("Pirati dell'Egeo", NomiNFT.Di(m).nome(), "una riga in più");
        Principale.MappaCryptoWallet.values().iterator().next()[27] = "Un altro nome";
        long v = Principale.VersioneMovimenti;
        try {
            Principale.VersioneMovimenti++;
            assertEquals("Un altro nome", NomiNFT.Di(m).nome(), "una modifica passa da Funzioni_AggiornaTutto");
        } finally {
            Principale.VersioneMovimenti = v;
        }
    }

    // ------------------------------------------------------------------------------------------------ il testo di una cella

    @Test
    void laQuantitaDavantiAUnNftNonDiventaIlSuoNome() {
        String m = evm("3", GIOCO);
        riga("20260302100000", true, m, "NFT", "Serie 12");
        //«1» e «12» sono dentro il nome: prese per un'etichetta sparivano
        for (String q : new String[] {"1", "12", "-1", "0,5", "1.234,56", "1E-8", "2.5E-9"}) {
            NomiNFT.Cella c = NomiNFT.InCella(q + " " + m);
            assertEquals(q + " ", c.quantita());
            assertEquals("Serie 12", c.nft().nome());
            assertEquals(q + " Serie 12 #3 (ARB:0x52a1…e71d)", mostrato(q + " " + m));
            assertEquals(q + " Serie 12 " + m, NomiNFT.Esteso(q + " " + m));
        }
        assertEquals("Serie 12 #3 (ARB:0x52a1…e71d)", mostrato(m), "la sola moneta");
        assertTrue(NomiNFT.Contiene("1 " + m, "1 serie") && !NomiNFT.Contiene("1 " + m, "orti"));
        assertEquals("1 Serie 12 #3 (ARB:0x52a1…e71d) **", mostrato("1 " + m + " **"));
        //fuori da EVM
        String solana = "OWP (" + SOLANA + ")";
        riga("20260302110000", true, solana, "NFT", "Posizione della laguna")[34] = "SOL";
        assertTrue(mostrato("1 " + solana).startsWith("1 OWP · Posizione della laguna ("), mostrato("1 " + solana));
        for (String t : new String[] {"", "1 ETH", "1 ABC-LP (" + GIOCO + ")"}) assertEquals(t, mostrato(t));
        assertNull(NomiNFT.InCella(null));
    }

    @Test
    void unNumeroSceltoDallUtenteRestaUnNome() {
        String m = "2021 " + evm("3", GIOCO);
        assertEquals("2021 ", NomiNFT.InCella(m).quantita(), "nessuno l'ha chiamato così");
        riga("20260302100000", true, m, "NFT", "Pirati dell'Egeo");
        NomiNFT.Cella c = NomiNFT.InCella(m);
        assertEquals("", c.quantita());
        assertEquals("2021 · Pirati dell'Egeo", c.nft().nome());
        assertEquals("2021 · Pirati dell'Egeo", NomiNFT.InCella("2021 " + evm("8", GIOCO)).nft().nome(), "vale per tutto il contratto");
        assertEquals("1 2021 · Pirati dell'Egeo #3 (ARB:0x52a1…e71d)", mostrato("1 " + m));
        assertEquals("2021 ", NomiNFT.InCella("2021 " + evm("3", ALTRO)).quantita(), "ma non per un altro");
    }

    @Test
    void unaNotaCheFinisceConUnNftRestaComE() {
        riga("20260302100000", true, evm("3", GIOCO), "NFT", "Pirati dell'Egeo");
        for (String nota : new String[] {"Ceduto per errore ", "Ceduto per errore 1 ", "1 pezzo, ", "1, 2 e "}) {
            String t = nota + evm("3", GIOCO);
            assertNull(NomiNFT.InCella(t), t);
            assertEquals(t, mostrato(t));
            assertEquals(t, NomiNFT.Esteso(t));
        }
    }

    // ------------------------------------------------------------------------------------------------ quando non c'è posto

    @Test
    void siAccorciaIlNomeMaiIlNumero() {
        String lungo = "Le cronache dei naviganti del mare interno", grande = "57896044618658097711785492504343953926634992332820282019728792003956564819967";
        riga("20260302100000", true, evm("7", GIOCO), "NFT", lungo);
        riga("20260302110000", true, evm(grande, ALTRO), "NFT", "Archivio delle mappe");
        FontMetrics m = new JLabel().getFontMetrics(new Font("Noto Sans", Font.PLAIN, 12));
        NomiNFT.Nft n = NomiNFT.Di(evm("7", GIOCO));
        assertEquals(lungo + " #7 (ARB:0x52a1…e71d)", n.CheCiSta("", m, 2000));
        for (int spazio = 400; spazio >= 60; spazio -= 7) {
            String t = n.CheCiSta("", m, spazio);
            assertTrue(t.contains("#7"), spazio + ": " + t);
            assertTrue(t.startsWith("L"), spazio + ": " + t);
            assertTrue(m.stringWidth(t) <= spazio, spazio + ": " + t);
        }
        String stretto = n.CheCiSta("NFT ", m, 150);
        assertTrue(stretto.startsWith("NFT Le cro") && stretto.endsWith("… #7"), stretto);
        assertEquals("#5789…9967 · ARB:0xc129…1ec2", NomiNFT.Di(evm(grande, ALTRO)).Sotto());
        assertTrue(NomiNFT.Intero(evm(grande, ALTRO)).contains(grande));
        assertEquals(40, n.NomeCorto().length());
        //la seconda riga perde prima la rete e poi l'inizio dell'indirizzo, mai il numero o il segno dello SCAM
        NomiNFT.Nft scam = NomiNFT.Di(evm("7", GIOCO) + " **");
        assertEquals("NFT #7 · ARB:0x52a1…e71d **", scam.Sotto("NFT ", m, 400));
        java.util.Set<String> gradi = new java.util.LinkedHashSet<>();
        for (int spazio = 400; spazio >= 40; spazio -= 2) gradi.add(scam.Sotto("NFT ", m, spazio));
        assertEquals(List.of("NFT #7 · ARB:0x52a1…e71d **", "NFT #7 · 0x52a1…e71d **", "#7 · 0x52a1…e71d **", "NFT #7 · …e71d **", "NFT #7 **", "#7 **"), List.copyOf(gradi));
        //una emoji non si divide a metà
        riga("20260302120000", true, evm("8", GIOCO), "NFT", "\uD83C\uDF81".repeat(30));
        String corto = NomiNFT.Di(evm("8", GIOCO)).NomeCorto();
        assertFalse(Character.isHighSurrogate(corto.charAt(corto.length() - 2)), corto);
    }

    // ------------------------------------------------------------------------------------------------ le tabelle

    private JTable tabella() {
        riga("20260302100000", true, evm("3", GIOCO), "NFT", "Pirati dell'Egeo");
        JTable t = new JTable(new DefaultTableModel(new Object[][] {{"ETH", "1"}, {evm("3", GIOCO), "12"}, {"BTC", "2"}, {evm("88", ALTRO), "1"}}, new String[] {"Nome", "Qta"}));
        t.setDefaultRenderer(Object.class, new Tabelle.CellaConRipiegoFont());
        t.setAutoCreateRowSorter(true);
        Tabelle.RigheNft(t, 0);
        Tabelle.AdattaRigheNft(t);
        return t;
    }

    private static List<Integer> altezze(JTable t) throws Exception {
        SwingUtilities.invokeAndWait(() -> { });
        return IntStream.range(0, t.getRowCount()).mapToObj(t::getRowHeight).toList();
    }

    @Test
    void leRigheConUnNftSonoAlteAncheDopoUnFiltroOUnAltroOrdine() throws Exception {
        JTable t = tabella();
        int bassa = t.getRowHeight(), alta = SchedaUI.CellaQuantita.Altezza(t);
        assertTrue(alta > bassa);
        assertEquals(List.of(bassa, alta, bassa, alta), altezze(t));
        TableRowSorter<?> s = (TableRowSorter<?>) t.getRowSorter();
        s.setRowFilter(javax.swing.RowFilter.regexFilter("BTC"));
        assertEquals(List.of(bassa), altezze(t));
        s.setRowFilter(null);
        assertEquals(List.of(bassa, alta, bassa, alta), altezze(t), "le righe che erano nascoste tornano alte");
        s.setSortKeys(List.of(new RowSorter.SortKey(0, SortOrder.ASCENDING)));
        List<Object> nomi = IntStream.range(0, 4).mapToObj(r -> t.getValueAt(r, 0)).toList();
        assertEquals(List.of(evm("88", ALTRO), "BTC", "ETH", evm("3", GIOCO)), nomi, "l'NFT sta alla P di Pirati, quello senza nome al suo numero");
        assertEquals(List.of(alta, bassa, bassa, alta), altezze(t));
        Tabelle.TogliRigheNft(t);
        assertEquals(List.of(bassa, bassa, bassa, bassa), altezze(t));
    }

    @Test
    void unaRigaNascostaMentreSiRiempieDiventaAltaQuandoTorna() throws Exception {
        JTable t = tabella();
        int bassa = t.getRowHeight(), alta = SchedaUI.CellaQuantita.Altezza(t);
        TableRowSorter<?> s = (TableRowSorter<?>) t.getRowSorter();
        s.setRowFilter(javax.swing.RowFilter.regexFilter("BTC"));
        altezze(t);
        DefaultTableModel m = (DefaultTableModel) t.getModel();
        SwingUtilities.invokeAndWait(() -> {
            Tabelle.TogliRigheNft(t);
            m.setRowCount(0);
            for (String x : new String[] {"ETH", evm("3", GIOCO), "BTC"}) m.addRow(new Object[] {x, "1"});
            Tabelle.AdattaRigheNft(t);
        });
        assertEquals(List.of(bassa), altezze(t));
        s.setRowFilter(javax.swing.RowFilter.regexFilter("ETH"));
        assertEquals(List.of(bassa), altezze(t));
        s.setRowFilter(null);
        assertEquals(List.of(bassa, alta, bassa), altezze(t));
    }

    @Test
    void unNomeAppenaSceltoSiLeggePrimaCheArriviAiMovimenti() throws Exception {
        JTable t = tabella();
        int alta = SchedaUI.CellaQuantita.Altezza(t), bassa = t.getRowHeight();
        TableRowSorter<?> s = (TableRowSorter<?>) t.getRowSorter();
        s.setSortKeys(List.of(new RowSorter.SortKey(0, SortOrder.ASCENDING)));
        //Giacenze a data scrive il nome nuovo nella sua cella, e solo dopo si aggiornano i movimenti
        SwingUtilities.invokeAndWait(() -> t.getModel().setValueAt("2021 " + evm("3", GIOCO), 1, 0));
        int r = t.convertRowIndexToView(1);
        assertEquals("2021 · Pirati dell'Egeo #3 (ARB:0x52a1…e71d)", ((JLabel) t.prepareRenderer(t.getCellRenderer(r, 0), r, 0)).getText());
        SwingUtilities.invokeAndWait(() -> {
            t.getModel().setValueAt("Spada " + evm("3", GIOCO), 1, 0);
            s.sort();
        });
        r = t.convertRowIndexToView(1);
        assertEquals("Spada · Pirati dell'Egeo #3 (ARB:0x52a1…e71d)", ((JLabel) t.prepareRenderer(t.getCellRenderer(r, 0), r, 0)).getText());
        assertEquals(alta, altezze(t).get(r));
        assertEquals(2, altezze(t).stream().filter(h -> h == bassa).count());
        assertEquals("2021 · Pirati dell'Egeo #3 (ARB:0x52a1…e71d)", Tabelle.EtichettaFiltroColonna(t, 0).apply("2021 " + evm("3", GIOCO)));
        //le altre colonne della stessa tabella possono avere una quantità davanti
        t.getModel().setValueAt("2021 " + evm("3", GIOCO), 1, 1);
        assertEquals("2021 Pirati dell'Egeo #3 (ARB:0x52a1…e71d)", ((JLabel) t.prepareRenderer(t.getCellRenderer(r, 1), r, 1)).getText());
    }

    @Test
    void unaRinominaScrittaNelleRigheSiConosceDopoDimentica() {
        String m = evm("3", GIOCO), nuovo = "Spada " + m;
        String[] v = riga("20260302100000", true, m, "NFT", "Pirati dell'Egeo");
        assertEquals(nuovo, mostrato(nuovo), "l'elenco dei nomi è di prima");
        v[11] = IdentitaNFT.NomeRinominato(v[11], "Spada");
        NomiNFT.Dimentica();
        assertEquals("Spada · Pirati dell'Egeo #3 (ARB:0x52a1…e71d)", mostrato(nuovo));
    }

    /** Il caricamento applica le rinomine alle righe: chi legge i nomi prima del ciclo li avrebbe vecchi fino alla prossima modifica. */
    @Test
    void ilCaricamentoDimenticaINomiDopoAverRinominato() throws Exception {
        String s = java.nio.file.Files.readString(java.nio.file.Path.of("src/main/java/com/giacenzecrypto/giacenze_crypto/Principale.java"));
        int rinomina = s.lastIndexOf("v[11] = IdentitaNFT.NomeRinominato("), dimentica = s.indexOf("NomiNFT.Dimentica();", rinomina), righe = s.indexOf("ModelloTabellaCrypto.addRow(", rinomina);
        assertTrue(rinomina > 0 && dimentica > rinomina && dimentica < righe, rinomina + " " + dimentica + " " + righe);
    }

    private static boolean scritto(BufferedImage b, int da, int a) {
        for (int y = da; y < a; y++) for (int x = 0; x < b.getWidth(); x++) if (b.getRGB(x, y) != b.getRGB(b.getWidth() - 1, 0)) return true;
        return false;
    }

    @Test
    void laCellaScriveDueRigheSoloSeCiStanno() {
        JTable t = tabella();
        JLabel l = (JLabel) t.prepareRenderer(t.getCellRenderer(1, 0), 1, 0);
        assertEquals("Pirati dell'Egeo #3 (ARB:0x52a1…e71d)", l.getText());
        assertEquals(Boolean.TRUE, l.getClientProperty("html.disable"));
        assertEquals("Pirati dell'Egeo " + evm("3", GIOCO), l.getToolTipText(new java.awt.event.MouseEvent(l, 0, 0, 0, 1, 1, 0, false)));
        int alta = SchedaUI.CellaQuantita.Altezza(t);
        for (int h : new int[] {alta, 16}) {
            BufferedImage b = new BufferedImage(260, h, BufferedImage.TYPE_INT_RGB);
            l.setSize(260, h);
            l.paint(b.getGraphics());
            assertTrue(scritto(b, 0, h / 2) && scritto(b, h / 2, h), "altezza " + h);
        }
        JLabel eth = (JLabel) t.prepareRenderer(t.getCellRenderer(0, 0), 0, 0);
        assertEquals("ETH", eth.getText());
        assertNull(eth.getClientProperty("html.disable"), "le altre celle restano com'erano");
        assertNull(eth.getToolTipText(new java.awt.event.MouseEvent(eth, 0, 0, 0, 1, 1, 0, false)));
    }

    @Test
    void laCellaConLaQuantitaLaMostraSempre() {
        riga("20260302100000", true, evm("3", GIOCO), "NFT", "Serie 12");
        String cella = ProvaConfigurazioneImport.Gamba("12", evm("3", GIOCO));
        JTable t = new JTable(new DefaultTableModel(new Object[][] {{cella}, {"12 ETH"}}, new String[] {"Esce"}));
        t.setDefaultRenderer(Object.class, new Tabelle.CellaConRipiegoFont());
        JLabel l = (JLabel) t.prepareRenderer(t.getCellRenderer(0, 0), 0, 0);
        assertEquals("12 Serie 12 #3 (ARB:0x52a1…e71d)", l.getText());
        assertEquals("12 Serie 12 " + evm("3", GIOCO), l.getToolTipText(new java.awt.event.MouseEvent(l, 0, 0, 0, 1, 1, 0, false)));
        //quello che si disegna, su una riga e su due
        FontMetrics m = l.getFontMetrics(l.getFont());
        NomiNFT.Nft n = NomiNFT.InCella(cella).nft();
        for (int spazio = 400; spazio >= 60; spazio -= 7) assertTrue(n.CheCiSta("12 ", m, spazio).startsWith("12 S"), spazio + ": " + n.CheCiSta("12 ", m, spazio));
        int alta = SchedaUI.CellaQuantita.Altezza(t);
        for (int larga : new int[] {260, 80}) assertArrayEquals(disegno(t, 0, larga, alta, "12 Serie 12"), disegno(t, 0, larga, alta, null), "larga " + larga);
        assertEquals("12 ETH", ((JLabel) t.prepareRenderer(t.getCellRenderer(1, 0), 1, 0)).getText());
    }

    /** La metà di sopra della cella, o di un'etichetta con quel testo nello stesso posto. */
    private static int[] disegno(JTable t, int riga, int larga, int alta, String testo) {
        JLabel l = (JLabel) t.prepareRenderer(t.getCellRenderer(riga, 0), riga, 0);
        BufferedImage b = new BufferedImage(larga, alta, BufferedImage.TYPE_INT_RGB);
        l.setSize(larga, alta);
        if (testo == null) {
            l.paint(b.getGraphics());
        } else {
            JLabel x = SchedaUI.Testuale(new JLabel(testo));
            x.setFont(l.getFont());
            x.setForeground(l.getForeground());
            java.awt.Insets in = l.getInsets();
            int h = x.getPreferredSize().height, sotto = alta - 7 - l.getFontMetrics(l.getFont()).getHeight();
            java.awt.Graphics g = b.getGraphics();
            g.setColor(l.getBackground());
            g.fillRect(0, 0, larga, alta);
            x.setSize(larga - in.left - in.right, h);
            g.translate(in.left, (alta - h - sotto) / 2);
            x.paint(g);
        }
        return b.getRGB(0, 0, larga, alta / 2 - 2, null, 0, larga);
    }

    @Test
    void riempireConUnOrdineAttivoNonRiguardaTutteLeRigheOgniVolta() throws Exception {
        riga("20260302100000", true, evm("3", GIOCO), "NFT", "Pirati dell'Egeo");
        int righe = 600;
        int[] letture = {0};
        DefaultTableModel m = new DefaultTableModel(new String[] {"Nome", "Qta"}, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public Object getValueAt(int r, int c) {
                letture[0]++;
                return super.getValueAt(r, c);
            }
        };
        JTable t = new JTable(m);
        t.setAutoCreateRowSorter(true);
        Tabelle.RigheNft(t, 0);
        Tabelle.AdattaRigheNft(t);
        t.getRowSorter().setSortKeys(List.of(new RowSorter.SortKey(1, SortOrder.ASCENDING)));
        altezze(t);
        letture[0] = 0;
        SwingUtilities.invokeAndWait(() -> {
            Tabelle.TogliRigheNft(t);
            for (int i = 0; i < righe; i++) m.addRow(new Object[] {i % 50 == 0 ? evm("3", GIOCO) : "ETH", "" + i});
            Tabelle.AdattaRigheNft(t);
        });
        List<Integer> h = altezze(t);
        assertEquals(righe / 50, h.stream().filter(x -> x == SchedaUI.CellaQuantita.Altezza(t)).count());
        assertTrue(letture[0] < righe * righe / 6, letture[0] + " letture per " + righe + " righe");
    }

    @Test
    void leVociDelFiltroSeguonoIlNome() {
        riga("20260302100000", true, evm("3", GIOCO), "NFT", "Pirati dell'Egeo");
        riga("20260302110000", true, evm("9", ALTRO), "NFT", "Archivio delle mappe");
        List<String[]> voci = new java.util.ArrayList<>();
        for (String s : new String[] {"USDC", evm("3", GIOCO), "12", "ETH", evm("9", ALTRO), "2"}) voci.add(new String[] {s, "0"});
        voci.sort(Tabelle_PopupSelezioneMultipla.ORDINE_VOCI);
        assertEquals(List.of(evm("9", ALTRO), "ETH", evm("3", GIOCO), "USDC", "2", "12"), voci.stream().map(x -> x[0]).toList());
    }

    @Test
    void siCercaESiFiltraAncheConIlNome() {
        JTable t = tabella();
        Tabelle.Tabelle_FiltroColonne(t, new JTextField("egeo"), null);
        try {
            assertEquals(1, t.getRowCount());
            assertEquals(evm("3", GIOCO), t.getValueAt(0, 0), "il valore della cella non cambia");
            assertEquals("Pirati dell'Egeo #3 (ARB:0x52a1…e71d)", Tabelle.EtichettaFiltroColonna(t, 0).apply(evm("3", GIOCO)));
            assertEquals("ETH", Tabelle.EtichettaFiltroColonna(t, 0).apply("ETH"));
            //ogni voce si legge come la sua cella, anche con una data nel nome, nella colonna delle monete e nelle altre
            riga("20260302110000", true, "2026-12-25 " + evm("5", ALTRO), "NFT", "Archivio delle mappe");
            t.setRowSorter(null);
            for (int c = 0; c < 2; c++) for (String x : new String[] {"Premio 2026-12-25", "2026-12-25 " + evm("5", ALTRO), "12 " + evm("3", GIOCO), "2026-12-25", "ETH"}) {
                t.getModel().setValueAt(x, 0, c);
                assertEquals(((JLabel) t.prepareRenderer(t.getCellRenderer(0, c), 0, c)).getText(), Tabelle.EtichettaFiltroColonna(t, c).apply(x), "colonna " + c);
            }
            assertEquals("Premio 25/12/2026", Tabelle.EtichettaFiltroColonna(t, 0).apply("Premio 2026-12-25"));
        } finally {
            Tabelle.Tabelle_Rilascia(t);
        }
    }

    // ------------------------------------------------------------------------------------------------ la scheda a destra

    private static String visibile(java.awt.Container c) {
        StringBuilder s = new StringBuilder();
        for (java.awt.Component x : c.getComponents()) {
            if (!x.isVisible()) continue;
            if (x instanceof JLabel l) s.append(l.getText().replace("\u200b", "")).append('|');
            else if (x instanceof java.awt.Container k) s.append(visibile(k));
        }
        return s.toString();
    }

    @Test
    void laSchedaADestraDiceCheEUnNft() {
        riga("20260302100000", true, evm("3", GIOCO), "NFT", "Orti Digitali");
        javax.swing.JPanel pastiglie = new javax.swing.JPanel();
        JLabel titolo = new JLabel("3 BTC");
        SchedaUI.TestaMoneta t = new SchedaUI.TestaMoneta(pastiglie, titolo);
        assertEquals("", visibile(pastiglie));
        assertEquals("3 BTC|", visibile(t.pannello), "una moneta qualunque resta com'era");
        NomiNFT.Nft n = NomiNFT.Di(evm("3", GIOCO));
        t.Mostra("12", n, true, null);
        assertEquals("NFT|", visibile(pastiglie));
        assertEquals("<html>12 Orti Digitali #3</html>|<html>Contratto ARB:" + GIOCO + "</html>|", visibile(t.pannello));
        t.Mostra("1", null, true, null);
        assertEquals("NFT|", visibile(pastiglie), "scritto a mano, senza un contratto");
        assertEquals("3 BTC|", visibile(t.pannello));
        t.Mostra("", null, false, null);
        assertEquals("", visibile(pastiglie));
        //un nome lungo va a capo nella larghezza che ha
        riga("20260302110000", true, evm("7", ALTRO), "NFT", "https://un-sito-finto-molto-lungo.example/ritira-subito-il-tuo-premio-prima-che-scada-stanotte");
        t.Mostra("1", NomiNFT.Di(evm("7", ALTRO)), true, null);
        SchedaUI.TitoloACapo nome = (SchedaUI.TitoloACapo) t.pannello.getComponent(2);
        nome.setSize(700, 10);
        int largo = nome.getPreferredSize().height;
        nome.setSize(180, 10);
        assertTrue(nome.getPreferredSize().height > 2 * largo, nome.getPreferredSize().height + " " + largo);
    }

    @Test
    void iMovimentiDelQuadroWrwDiconoIlNome() {
        riga("20260302100000", true, evm("3", GIOCO), "NFT", "Orti Digitali");
        assertEquals("-1 Orti Digitali #3", Principale_RW_Vista.Gamba("-1 " + evm("3", GIOCO) + " (NFT)"));
        assertEquals("-180 DOT", Principale_RW_Vista.Gamba("-180 DOT (Crypto)"));
    }

    // ------------------------------------------------------------------------------------------------ le finestre

    @Test
    void nelleFinestreIlPrezzoEDiUnNft() {
        String[] v = riga("20260302100000", true, evm("3", GIOCO), "NFT", "Pirati dell'Egeo");
        v[13] = "12";
        v[15] = "120.00";
        assertEquals("12 Pirati dell'Egeo #3 (ARB:0x52a1…e71d)", Principale_TransazioniVista.Gamba(v, false, true));
        assertEquals("12 Pirati dell'Egeo", Principale_TransazioniVista.Gamba(v, false, true, NomiNFT.Di(v[11]).Sopra()));
        assertTrue(Principale_TransazioniVista.Dati(v).stream().anyMatch(d -> d.nome().equals("Prezzo di 1 NFT") && d.valore().equals("10,00 €")), "" + Principale_TransazioniVista.Dati(v));
        assertEquals("12 Pirati dell'Egeo #3 (ARB:0x52a1…e71d)", Principale_DepositiPrelievi_Vista.Quantita(v));
        assertEquals("12 Pirati dell'Egeo " + evm("3", GIOCO) + ", NFT", GUI_LiFoTransazione.RiquadroMoneta(v, false)[3]);
    }
}
