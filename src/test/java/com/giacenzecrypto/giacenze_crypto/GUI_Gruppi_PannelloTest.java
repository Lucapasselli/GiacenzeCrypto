package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale_GruppiVistaTest.*;
import static com.giacenzecrypto.giacenze_crypto.Principale_GruppiWalletRW.*;
import static org.junit.jupiter.api.Assertions.*;

import com.giacenzecrypto.giacenze_crypto.Principale_GruppiVista.*;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseEvent;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeMap;
import javax.swing.AbstractButton;
import javax.swing.JComboBox;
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

/** La pagina <i>Gruppi wallet</i> ({@link GUI_Gruppi_Pannello}) e le sue domande: riquadri, proposte, bollo, tasto destro, periodi e ritorno indietro. Wallet inventati. */
class GUI_Gruppi_PannelloTest {

    @TempDir
    static Path tempDir;
    private TreeMap<String, String[]> mappa;
    private final List<String> chiesto = new ArrayList<>();
    private GUI_Gruppi_Pannello p;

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

    @BeforeEach
    void pagina() throws Exception {
        mappa = new TreeMap<>(Principale.MappaCryptoWallet);
        Principale.MappaCryptoWallet.clear();
        for (String w : new ArrayList<>(DatabaseH2.Pers_GruppoWallet_LeggiTuttiIWallet())) DatabaseH2.Pers_GruppoWallet_Cancella(w);
        DatabaseH2.Pers_Opzioni_Scrivi("PlusXWallet", "NO");
        DatabaseH2.Pers_Opzioni_Scrivi("RW_Rilevanza", "D");
        DatabaseH2.Pers_GruppoAlias_Scrivi("Wallet 01", "MetaMask", false);
        DatabaseH2.Pers_GruppoAlias_Scrivi("Wallet 02", "Wallet 02", false);
        salvaPeriodi("Wallet 01", List.of());
        salvaPeriodi("Wallet 101", ripristinaTuttiAlDefault("Wallet 101"));
        int n = 0;
        for (String[] x : new String[][] {{"Binance", "Wallet 101"}, {ETH, "Wallet 01"}, {BASE, "Wallet 99"}, {"Coinbase", "Wallet 99"}, {ALTRO, "Wallet 99"}}) {
            String[] v = new String[Importazioni.ColonneTabella];
            Arrays.fill(v, "");
            v[0] = "20240305100700_" + n + "_1_" + ++n + "_RW";
            v[1] = "2024-03-05 10:07";
            v[3] = x[0];
            v[11] = "ETH";
            v[12] = "Crypto";
            v[13] = "1";
            v[15] = "100";
            v[32] = "SI";
            Principale.MappaCryptoWallet.put(v[0], v);
            DatabaseH2.Pers_GruppoWallet_Scrivi(x[0], x[1]);
        }
        chiesto.clear();
        sullEdt(() -> {
            p = new GUI_Gruppi_Pannello(new GUI_Gruppi_Pannello.Azioni() {
                @Override
                public void WalletSpostati() {
                    chiesto.add("spostati");
                }

                @Override
                public void RighiCambiati() {
                    chiesto.add("righi");
                }

                @Override
                public void NomeCambiato() {
                    chiesto.add("nome");
                }

                @Override
                public void VediMovimenti(Gruppo g) {
                    chiesto.add("movimenti " + g.id());
                }

                @Override
                public void Menu(JTable tabella, MouseEvent e) {
                    if (SwingUtilities.isRightMouseButton(e)) chiesto.add("menu");
                }
            });
            p.setSize(1500, 900);
            p.Aggiorna();
        });
    }

    @AfterEach
    void rimette() {
        Principale.MappaCryptoWallet.clear();
        Principale.MappaCryptoWallet.putAll(mappa);
        Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
    }

    private static void sullEdt(Runnable r) throws Exception {
        Throwable[] errore = new Throwable[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                r.run();
            } catch (Throwable t) {
                errore[0] = t;
            }
        });
        if (errore[0] != null) throw new AssertionError(errore[0].getMessage(), errore[0]);
    }

    private static <T> List<T> trova(Container c, Class<T> tipo) {
        List<T> l = new ArrayList<>();
        for (Component x : c.getComponents()) {
            if (!x.isVisible()) continue;
            if (tipo.isInstance(x)) l.add(tipo.cast(x));
            if (x instanceof Container k) l.addAll(trova(k, tipo));
        }
        return l;
    }

    private static String testi(Container c) {
        StringBuilder s = new StringBuilder();
        for (Component x : trova(c, Component.class)) s.append(x instanceof JLabel l ? l.getText() : x instanceof AbstractButton b ? b.getText() : x instanceof JTextComponent t ? t.getText() : "").append('\n');
        return s.toString();
    }

    private static AbstractButton bottone(Container c, String testo) {
        return trova(c, AbstractButton.class).stream().filter(b -> testo.equals(b.getText())).findFirst().orElseThrow(() -> new AssertionError("manca " + testo + "\n" + testi(c)));
    }

    private static List<Object> colonna(JTable t, int c) {
        List<Object> l = new ArrayList<>();
        for (int r = 0; r < t.getRowCount(); r++) l.add(t.getModel().getValueAt(t.convertRowIndexToModel(r), c));
        return l;
    }

    private void scegli(String gruppo) {
        JTable t = p.Tabelle_().get(0);
        int r = colonna(t, 0).indexOf(gruppo);
        t.setRowSelectionInterval(r, r);
    }

    @Test
    void iRiquadriFiltranoELaRicercaTrovaUnWallet() throws Exception {
        sullEdt(() -> {
            JTable t = p.Tabelle_().get(0);
            assertEquals("Da classificare", colonna(t, 0).get(0));
            assertEquals(3, t.getRowCount());
            p.Riquadri_().get(2).doClick();
            assertEquals(List.of("Binance"), colonna(t, 0));
            p.Riquadri_().get(0).doClick();
            p.Ricerca().setText("0x1111111111111111111111111111111111111111 (eth");
            assertEquals(List.of("MetaMask"), colonna(t, 0));
            assertTrue(testi(p).contains("I wallet di MetaMask"));
            p.Ricerca().setText("");
            assertEquals(3, t.getRowCount());
        });
    }

    @Test
    void ilTastoDestroNonCambiaIlBollo() throws Exception {
        //B36: la tabella di prima cambiava il bollo a ogni clic sulla colonna, anche con il tasto destro
        sullEdt(() -> {
            JTable t = p.Tabelle_().get(0);
            t.setSize(900, 200);
            t.doLayout();
            java.awt.Rectangle c = t.getCellRect(colonna(t, 0).indexOf("MetaMask"), t.convertColumnIndexToView(5), true);
            for (int tasto : new int[] {MouseEvent.BUTTON1, MouseEvent.BUTTON3}) for (int tipo : new int[] {MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED, MouseEvent.MOUSE_CLICKED}) {
                t.dispatchEvent(new MouseEvent(t, tipo, 0, tasto == MouseEvent.BUTTON3 ? MouseEvent.BUTTON3_DOWN_MASK : MouseEvent.BUTTON1_DOWN_MASK, c.x + 5, c.y + 5, 1, false, tasto));
            }
            assertEquals("Wallet 01", p.Stato().split("\\|")[1]);
            assertEquals(BOLLO_NO, bolloDefaultGruppo("Wallet 01"));
            assertEquals(List.of("menu"), chiesto);
        });
    }

    @Test
    void ilBolloSiCambiaConLInterruttoreESiRimette() throws Exception {
        sullEdt(() -> {
            scegli("MetaMask");
            trova(p, Interruttore.class).get(0).doClick();
            assertEquals(BOLLO_SI, bolloDefaultGruppo("Wallet 01"));
            assertEquals(List.of("righi"), chiesto);
            assertTrue(p.Stato().contains("Il bollo di MetaMask è già pagato."), p.Stato());
            assertTrue(p.Stato().contains("bollo: già pagato"), p.Stato());
            assertEquals("Wallet 01", p.Stato().split("\\|")[1], "resta scelto lui");
            bottone(p, "Rimetti com'era").doClick();
            assertEquals(BOLLO_NO, bolloDefaultGruppo("Wallet 01"));
            assertTrue(p.Stato().endsWith("|"), p.Stato());
            //Binance cambia a metà anno: lì il bollo si sceglie nei periodi
            scegli("Binance");
            assertTrue(trova(p, Interruttore.class).isEmpty());
            assertTrue(testi(p).contains("Cambia da un periodo all'altro"));
        });
    }

    @Test
    void unWalletDaClassificareVaNelGruppoProposto() throws Exception {
        sullEdt(() -> {
            p.Riquadri_().get(1).doClick();
            JTable t = p.Tabelle_().get(2);
            assertEquals(3, t.getRowCount());
            assertTrue(testi(p).contains("Accetta le 2 proposte"), testi(p));
            int r = colonna(t, 6).indexOf(BASE);
            t.setRowSelectionInterval(r, r);
            assertEquals("MetaMask", colonna(t, 4).get(r));
            assertEquals("MetaMask (proposto)", trova(p, JComboBox.class).get(0).getSelectedItem());
            bottone(p, "Sposta nel gruppo").doClick();
            assertEquals("Wallet 01", DatabaseH2.Pers_GruppoWallet_Leggi(BASE, true));
            assertTrue(p.Stato().contains("0x1111...1111 su BASE è passato in MetaMask."), p.Stato());
            assertEquals(2, t.getRowCount());
            bottone(p, "Rimetti com'era").doClick();
            assertEquals("Wallet 99", DatabaseH2.Pers_GruppoWallet_Leggi(BASE, true));
            //di quello che non conosce non propone niente, e il pulsante aspetta una scelta
            r = colonna(t, 6).indexOf(ALTRO);
            t.setRowSelectionInterval(r, r);
            assertFalse(bottone(p, "Sposta nel gruppo").isEnabled());
        });
    }

    @Test
    void iPeriodiDelProgrammaSiRimettonoSoloSeSonoDiversi() throws Exception {
        sullEdt(() -> {
            scegli("Binance");
            assertFalse(testi(p).contains("Rimetti i periodi del programma"));
            assertTrue(testi(p).contains("Fino al 30/06/2026") && testi(p).contains("Dal 01/07/2026"), testi(p));
            Gruppo g = p.Gruppi().stream().filter(x -> x.id().equals("Wallet 101")).findFirst().orElseThrow();
            p.Salva(g, new ArrayList<>(g.periodi().subList(0, 1)));
            assertTrue(testi(p).contains("Rimetti i periodi del programma"));
            assertTrue(p.Stato().contains("I periodi di Binance sono cambiati."), p.Stato());
            bottone(p, "Rimetti com'era").doClick();
            assertEquals(2, caricaPeriodi("Wallet 101").size());
        });
    }

    // ------------------------------------------------------------------------------------------------ le domande

    private static Gruppo gruppo(String id) {
        return Principale_GruppiVista.Leggi(Principale.MappaCryptoWallet.values()).stream().filter(g -> g.id().equals(id)).findFirst().orElseThrow();
    }

    @Test
    void laDivisioneMostraIPeriodiPrimaDiSalvare() throws Exception {
        sullEdt(() -> {
            GUI_DividiPeriodo.Pannello d = new GUI_DividiPeriodo.Pannello(gruppo("Wallet 01"), List.of("2025"), OGGI, () -> { });
            assertFalse(d.dividi.isEnabled(), "manca il giorno");
            RwDialoghi.impostaData(d.dal, "2025-07-01");
            assertTrue(d.dividi.isEnabled());
            assertEquals(1, d.bollo.getSelectedIndex(), "di solito si passa da uno all'altro");
            assertTrue(testi(d).contains("Dal 01/07/2025 il bollo è già pagato, e quel rigo ha imposta zero."), testi(d));
            assertTrue(testi(d).contains("2025: 2 righi invece di uno") && testi(d).contains("Hai già presentato il 2025."), testi(d));
            assertEquals(2, d.Risposta().size());
            //la società vuole uno Stato
            d.scelta.Scegli(1);
            assertFalse(d.dividi.isEnabled());
            assertTrue(testi(d).contains("Scegli lo Stato estero."));
            d.stato.setSelectedItem(StatiEsteri.etichetta("040"));
            assertTrue(d.dividi.isEnabled(), testi(d));
            assertEquals("040", d.Risposta().get(0)[COL_STATO_ESTERO]);
            d.identificativo.setText("1234567890123456");
            assertFalse(d.dividi.isEnabled());
            //un conto che riapre prima di chiudere
            d.scelta.Scegli(2);
            assertTrue(d.dividi.isEnabled());
            d.haRiaperto.doClick();
            assertFalse(d.dividi.isEnabled(), "manca quando ha riaperto");
            RwDialoghi.impostaData(d.riapre, "2025-06-01");
            assertTrue(testi(d).contains("viene prima della chiusura"), testi(d));
            assertTrue(caricaPeriodi("Wallet 01").isEmpty(), "la domanda non scrive niente");
        });
    }

    @Test
    void unPeriodoApertoERichiusoRestaDelProgramma() throws Exception {
        sullEdt(() -> {
            Gruppo g = gruppo("Wallet 101");
            GUI_PeriodoGruppo.Pannello d = new GUI_PeriodoGruppo.Pannello(g, g.periodi().get(0), List.of(), OGGI, () -> { });
            assertFalse(d.Cambiato());
            assertFalse(testi(d).contains("Stato estero"), "un periodo cripto non ha i campi della società");
            assertFalse(d.rimetti.isVisible());
            d.bollo.setSelectedIndex(0);
            assertTrue(d.Cambiato());
            List<String[]> l = d.Risposta();
            assertEquals(ORIGINE_UTENTE, l.get(0)[COL_ORIGINE]);
            assertEquals("binance-crypto-bollo", l.get(0)[COL_CHIAVE_DEFAULT]);
            //cambiato dall'utente, si può rimettere
            Gruppo dopo = g.Con(l);
            GUI_PeriodoGruppo.Pannello e = new GUI_PeriodoGruppo.Pannello(dopo, l.get(0), List.of(), OGGI, () -> { });
            assertTrue(e.rimetti.isVisible());
            e.rimetti.doClick();
            assertEquals(1, e.bollo.getSelectedIndex());
            assertEquals(ORIGINE_SISTEMA, e.Risposta().get(0)[COL_ORIGINE]);
            //due periodi negli stessi giorni non si salvano
            RwDialoghi.impostaData(d.finisce, "2026-12-31");
            assertFalse(d.salva.isEnabled());
            assertTrue(testi(d).contains("hanno gli stessi giorni"), testi(d));
            assertNull(d.Risposta());
        });
    }

    @Test
    void iDatiDellaSocietaDiUnGruppoSenzaPeriodi() throws Exception {
        sullEdt(() -> {
            Gruppo g = gruppo("Wallet 01");
            GUI_PeriodoGruppo.Pannello d = new GUI_PeriodoGruppo.Pannello(g, Principale_GruppiVista.Nuovo(g, TIPO_FIAT), List.of(), OGGI, () -> { });
            assertTrue(d.nuovo);
            d.stato.setSelectedItem(StatiEsteri.etichetta("105"));
            d.identificativo.setText(" C88392 ");
            d.conto.doClick();
            List<String[]> l = d.Risposta();
            assertEquals(1, l.size());
            assertEquals(List.of("FIAT", "1", "105", "C88392", "SI"), List.of(l.get(0)[COL_TIPO], l.get(0)[COL_PROGRESSIVO], l.get(0)[COL_STATO_ESTERO], l.get(0)[COL_IDENT_FISCALE], l.get(0)[COL_E_CONTO_CORRENTE]));
            assertEquals("", Principale_GruppiVista.NonSiPuo(l));
        });
    }

    @Test
    void doveVaUnWallet() throws Exception {
        sullEdt(() -> {
            List<Gruppo> l = Principale_GruppiVista.Leggi(Principale.MappaCryptoWallet.values());
            Gruppo fuori = l.get(0);
            Wallet base = fuori.wallet().stream().filter(w -> w.nome().equals(BASE)).findFirst().orElseThrow(), altro = fuori.wallet().stream().filter(w -> w.nome().equals(ALTRO)).findFirst().orElseThrow();
            GUI_SpostaWallet.Pannello d = new GUI_SpostaWallet.Pannello(List.of(base), fuori, l, List.of(), List.of(), () -> { });
            assertEquals(new GUI_SpostaWallet.Dove("Wallet 01", null), d.Risposta());
            //insieme non hanno un posto solo: niente proposta, si sceglie
            d = new GUI_SpostaWallet.Pannello(List.of(base, altro), fuori, l, List.of(), List.of(), () -> { });
            assertTrue(testi(d).contains("Dove vanno i 2 wallet?") && !testi(d).contains("stesso indirizzo"), testi(d));
            d.scelta.Scegli(1);
            assertNull(d.Risposta(), "manca il nome");
            d.nome.setText("metamask");
            assertTrue(testi(d).contains("C'è già un gruppo che si chiama metamask."), testi(d));
            assertNull(d.Risposta());
            d.nome.setText("Trezor");
            assertEquals("Trezor", d.Risposta().nomeNuovo());
            assertFalse(DatabaseH2.Pers_GruppoWallet_Leggi(BASE, true).equals(d.Risposta().gruppo()), "la domanda non scrive niente");
        });
    }

    private static String effetto(List<String> anni) {
        EffettoSpostamento e = new EffettoSpostamento(null, false);
        e.Mostra(List.of(BASE), "Wallet 01", anni, List.of());
        return testi(e);
    }

    /**
     * «Che cosa cambia» tiene da parte i numeri già calcolati. Il bollo, i periodi e le opzioni del W/RW li cambiano senza rifare le plusvalenze: riaprendo la pagina si devono
     * vedere quelli di un calcolo nuovo.
     */
    @Test
    void cheCosaCambiaNonMostraNumeriDiPrima() throws Exception {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        //la scheda prova l'anno prima di quello in corso: lo scambio deve stare lì, qualunque sia il giorno in cui gira il test
        int anno = java.time.LocalDate.now().getYear() - 1;
        v[0] = anno + "0610100700_1_1_1_SC";
        v[1] = anno + "-06-10 10:07";
        v[3] = BASE;
        v[8] = "ETH";
        v[9] = "Crypto";
        v[10] = "-0.5";
        v[11] = "BTC";
        v[12] = "Crypto";
        v[13] = "0.01";
        v[15] = "900";
        v[32] = "SI";
        Principale.MappaCryptoWallet.put(v[0], v);
        for (int a = anno; a <= anno + 2; a++) {
            long i = FunzioniDate.ConvertiDatainLongSecondo(a + "-01-01 00:00:00");
            DatabaseH2.InserisciPrezzoPresonalizzato(i, "Personalizzato", "ETH", "2500", "", "", "TUTTI", 0);
            DatabaseH2.InserisciPrezzoPresonalizzato(i, "Personalizzato", "BTC", "80000", "", "", "TUTTI", 0);
        }
        //Binance nel 2026 ha due periodi, e al giorno del cambio servirebbe un prezzo: qui non serve
        salvaPeriodi("Wallet 101", List.of());
        //il gruppo proposto ha il bollo già pagato: spostandoci il wallet il suo bollo sparisce, e quant'era dipende dal modo di chiudere i righi
        DatabaseH2.Pers_GruppoAlias_Scrivi("Wallet 01", "MetaMask", true);
        sullEdt(() -> {
            p.Aggiorna();
            p.Riquadri_().get(1).doClick();
            JTable daDire = p.Tabelle_().get(2);
            int r = colonna(daDire, 6).indexOf(BASE);
            daDire.setRowSelectionInterval(r, r);
            String diD = effetto(List.of()), altro = null;
            assertTrue(testi(p).contains(diD.trim()), "la pagina mostra l'effetto della proposta\n" + diD + "\n---\n" + testi(p));
            for (String modo : List.of("A", "B", "C")) {
                DatabaseH2.Pers_Opzioni_Scrivi("RW_Rilevanza", modo);
                String x = effetto(List.of());
                if (!x.equals(diD)) {
                    altro = x;
                    break;
                }
            }
            assertTrue(altro != null, "serve un modo che dia numeri diversi\n" + diD);
            p.Aggiorna();
            assertTrue(testi(p).contains(altro.trim()), "dopo un'opzione cambiata\n" + altro + "\n---\n" + testi(p));

            long passata = Calcoli_PlusvalenzeNew.Passate(), prima = DatabaseH2.CambiGruppi();
            Principale_GruppiVista.Prova(java.util.Map.of(BASE, "Wallet 01"), List.of(String.valueOf(anno)));
            assertEquals(prima, DatabaseH2.CambiGruppi(), "una prova non scrive niente");
            Gruppo g = Principale_GruppiVista.Leggi(Principale.MappaCryptoWallet.values()).stream().filter(x -> x.id().equals("Wallet 01")).findFirst().orElseThrow();
            Principale_GruppiVista.CambiaBollo(g, false);
            assertEquals(passata, Calcoli_PlusvalenzeNew.Passate());
            assertTrue(DatabaseH2.CambiGruppi() > prima, "il bollo si vede");
            prima = DatabaseH2.CambiGruppi();
            Principale_GruppiVista.SalvaPeriodi(g, List.of());
            assertTrue(DatabaseH2.CambiGruppi() > prima, "anche i periodi");
        });
    }

    /** Ogni quadro ha i suoi anni: una plusvalenza diversa in un anno con il T/RT presentato si dice, anche se il W/RW di quell'anno non è nel confronto. */
    @Test
    void lAvvisoDegliAnniPresentatiGuardaAncheLePlusvalenze() throws Exception {
        java.util.TreeMap<String, java.math.BigDecimal> prima = new java.util.TreeMap<>(java.util.Map.of("2021", java.math.BigDecimal.TEN, "2024", java.math.BigDecimal.ONE));
        java.util.TreeMap<String, java.math.BigDecimal> dopo = new java.util.TreeMap<>(java.util.Map.of("2021", java.math.BigDecimal.ONE, "2024", java.math.BigDecimal.ONE));
        Principale_ConfrontoRw.Modo uno = new Principale_ConfrontoRw.Modo("C", 1, java.math.BigDecimal.ZERO, java.math.BigDecimal.ZERO, java.math.BigDecimal.ZERO, 0, "a");
        Principale_GruppiVista.Effetto e = new Principale_GruppiVista.Effetto(prima, dopo, List.of(new Principale_GruppiVista.AnnoRw("2025", uno, uno)));
        SwingUtilities.invokeAndWait(() -> {
            assertFalse(scritte(EffettoSpostamento.Numeri(e, List.of("2025"), List.of("2024"))).contains("Hai già presentato"), "in quegli anni non cambia niente");
            assertFalse(scritte(EffettoSpostamento.Numeri(e, List.of("2021"), List.of())).contains("Hai già presentato il 2021"), "è presentato solo il W/RW, e cambia la plusvalenza");
            assertTrue(scritte(EffettoSpostamento.Numeri(e, List.of("2025"), List.of("2021", "2024"))).contains("Hai già presentato il 2021"));
        });
    }

    private static String scritte(List<? extends java.awt.Component> l) {
        StringBuilder t = new StringBuilder();
        for (java.awt.Component c : l) {
            if (c instanceof JLabel x) t.append(x.getText()).append('\n');
            if (c instanceof javax.swing.text.JTextComponent x) t.append(x.getText()).append('\n');
            if (c instanceof java.awt.Container k) t.append(scritte(List.of(k.getComponents())));
        }
        return t.toString();
    }
}
