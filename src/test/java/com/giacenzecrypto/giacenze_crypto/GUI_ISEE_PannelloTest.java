package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.*;

import com.giacenzecrypto.giacenze_crypto.Calcoli_ISEE.Rapporto;
import com.giacenzecrypto.giacenze_crypto.Principale_ISEEVista.Azione;
import com.giacenzecrypto.giacenze_crypto.Principale_ISEEVista.Manca;
import java.awt.Component;
import java.awt.Container;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;
import javax.swing.AbstractButton;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.text.JTextComponent;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * La scheda <i>ISEE</i> ({@link GUI_ISEE_Pannello}, {@link Principale_ISEEVista}): che cosa manca a un rapporto e con che cosa si sistema, i
 * wallet in autocustodia, il prezzo al 31/12, e che la scheda non calcoli mai da sola. Dati inventati, database temporaneo.
 */
class GUI_ISEE_PannelloTest {

    @TempDir
    static Path tempDir;
    @TempDir
    Path radice;

    /** Come se solo Binance fosse un exchange noto. */
    private static final Predicate<String> SOLO_BINANCE = "Binance"::equals;

    private final List<String[]> movimenti = new ArrayList<>();
    private final Map<String, List<String[]>> foto = new HashMap<>();
    private final Map<String, List<String[]>> periodi = new HashMap<>();
    private final Map<String, Calcoli_ISEE.DatiUtente> scritti = new HashMap<>();
    private int progressivo;
    private GUI_ISEE_Pannello p;
    private Map<String, String[]> prima;

    @BeforeAll
    static void apre() {
        VarStatiche.setWorkingDirectory(tempDir + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
        VarCondivise.CompilaMappaChain();
    }

    @AfterAll
    static void chiude() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @BeforeEach
    void archivioVuoto() {
        Dichiarazioni.RadiceDiProva = radice.toFile();
        prima = new TreeMap<>(Principale.MappaCryptoWallet);
        //le DSU da scegliere partono dal primo movimento: senza, quella del 2024 sparirebbe con il passare degli anni
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = "20240101000000_Test_0_1_DC";
        v[1] = "2024-01-01 00:00";
        v[3] = "Ledger";
        Principale.MappaCryptoWallet.clear();
        Principale.MappaCryptoWallet.put(v[0], v);
    }

    @AfterEach
    void pulisce() {
        Dichiarazioni.RadiceDiProva = null;
        Principale.MappaCryptoWallet.clear();
        Principale.MappaCryptoWallet.putAll(prima);
        if (p != null) Tabelle.Tabelle_Rilascia(p.Elenco());
    }

    // ------------------------------------------------------------------------------------------------ rapporti inventati

    /** Un deposito e la sua giacenza al 31/12: {@code valore null} è un prezzo che manca. */
    private void moneta(String gruppo, String moneta, String qta, String valore) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = "20240301100000_Test_" + (++progressivo) + "_1_DC";
        v[1] = "2024-03-01 10:00";
        v[3] = gruppo;
        v[11] = moneta;
        v[12] = "Crypto";
        v[13] = qta;
        movimenti.add(v);
        String[] r = new String[17];
        Arrays.fill(r, "");
        r[7] = moneta;
        r[8] = qta;
        r[10] = valore;
        foto.computeIfAbsent(gruppo, k -> new ArrayList<>()).add(r);
    }

    private void periodoFiat(String gruppo, String identificativo) {
        String[] r = new String[Principale_GruppiWalletRW.COLONNE_PERIODO];
        Arrays.fill(r, "");
        r[Principale_GruppiWalletRW.COL_TIPO] = Principale_GruppiWalletRW.TIPO_FIAT;
        r[Principale_GruppiWalletRW.COL_PROGRESSIVO] = "1";
        r[Principale_GruppiWalletRW.COL_STATO_ESTERO] = "040";
        r[Principale_GruppiWalletRW.COL_IDENT_FISCALE] = identificativo;
        periodi.computeIfAbsent(gruppo, k -> new ArrayList<>()).add(r);
    }

    private Calcoli_ISEE.Risultato calcola() {
        return Calcoli_ISEE.calcola(2024, movimenti, v -> v[3], foto, g -> periodi.getOrDefault(g, List.of()), Calcoli_ISEE.SENZA_LIQUIDITA, scritti::get, g -> g);
    }

    private static Rapporto di(Calcoli_ISEE.Risultato ris, String gruppo) {
        return ris.rapporti.stream().filter(r -> r.gruppo.equals(gruppo)).findFirst().orElseThrow();
    }

    private static List<String> titoli(Rapporto r) {
        return Principale_ISEEVista.DaFare(r, SOLO_BINANCE).stream().map(Manca::titolo).toList();
    }

    // ------------------------------------------------------------------------------------------------ che cosa manca

    @Test
    void unWalletSenzaIntermediarioEAPosto_unExchangeNotoNo() {
        moneta("Ledger", "BTC", "1", "90000");
        moneta("Binance", "BTC", "1", "90000");
        Calcoli_ISEE.Risultato ris = calcola();
        Rapporto ledger = di(ris, "Ledger"), binance = di(ris, "Binance");
        assertEquals(List.of(), titoli(ledger));
        assertEquals("A posto", Principale_ISEEVista.Stato(ledger, SOLO_BINANCE).testo());
        assertEquals("Ledger", Principale_ISEEVista.Identificativo(ledger, SOLO_BINANCE), "nell'elenco c'è il nome, come nel prospetto");
        assertEquals(2, ledger.note.size(), "gli avvisi del prospetto non cambiano: il loro numero è nelle dichiarazioni già presentate");
        assertEquals(List.of("Manca il codice dell'operatore", "Manca l'identificativo del rapporto"), titoli(binance));
        assertEquals("Da completare", Principale_ISEEVista.Stato(binance, SOLO_BINANCE).testo());
        assertEquals("", Principale_ISEEVista.Identificativo(binance, SOLO_BINANCE));
        assertTrue(Principale_ISEEVista.DaFare(binance, SOLO_BINANCE).stream().allMatch(m -> m.azione() == Azione.DATI));
    }

    @Test
    void unGruppoConUnPeriodoFiatHaUnIntermediario_quindiIdentificativoECodiceSiChiedono() {
        moneta("Exchange piccolo", "BTC", "1", "90000");
        periodoFiat("Exchange piccolo", "");
        assertEquals(List.of("Manca il codice dell'operatore", "Manca l'identificativo del rapporto"), titoli(di(calcola(), "Exchange piccolo")));
        periodi.clear();
        periodoFiat("Exchange piccolo", "123456");
        assertEquals(List.of("Manca l'identificativo del rapporto"), titoli(di(calcola(), "Exchange piccolo")));
        periodi.clear();
        periodoFiat("Exchange piccolo", "1234567890123456");
        assertEquals("Codice dell'operatore troppo lungo", titoli(di(calcola(), "Exchange piccolo")).get(0));
    }

    @Test
    void iDatiScrittiCompletanoIlRapporto() {
        moneta("Binance", "BTC", "1", "90000");
        Calcoli_ISEE.DatiUtente d = new Calcoli_ISEE.DatiUtente();
        d.identificativo = "BN-1";
        d.operatore = "E99";
        scritti.put(di(calcola(), "Binance").chiave, d);
        Rapporto r = di(calcola(), "Binance");
        assertEquals(List.of(), titoli(r));
        assertEquals("BN-1", Principale_ISEEVista.Identificativo(r, SOLO_BINANCE), "nell'elenco senza il nome del gruppo davanti");
        assertTrue(Principale_ISEEVista.DaSapere(r, SOLO_BINANCE, d).contains("Scritti a mano: identificativo BN-1, operatore E99."));
    }

    @Test
    void ilPrezzoCheMancaVienePrimaDeiDati_eUnaGiacenzaNegativaNonSiSistemaDaQui() {
        moneta("Binance", "XYZ", "50", null);
        moneta("Binance", "SOL", "-6", null);
        Rapporto r = di(calcola(), "Binance");
        List<Manca> da = Principale_ISEEVista.DaFare(r, SOLO_BINANCE);
        assertEquals("XYZ non ha un prezzo al 31/12", da.get(0).titolo(), "SOL negativo conta zero, il prezzo non serve");
        assertEquals(Azione.PREZZO, da.get(0).azione());
        assertEquals("Manca un movimento", da.get(1).titolo());
        assertEquals(Azione.NESSUNA, da.get(1).azione());
        assertTrue(da.get(1).testo().startsWith("Giacenza negativa di -6 SOL al 31/12"), da.get(1).testo());
        assertEquals("Incompleto", Principale_ISEEVista.Stato(r, SOLO_BINANCE).testo());
        List<Object[]> monete = Principale_ISEEVista.Monete(r);
        assertEquals(List.of(Principale_ISEEVista.SENZA_PREZZO, Principale_ISEEVista.MANCA_MOVIMENTO), monete.stream().map(m -> m[3]).toList());
        assertNull(monete.get(0)[2], "un prezzo che manca non è zero");
    }

    @Test
    void laCartaChiedeISuoiDatiAncheSenzaPeriodo() {
        Calcoli_ISEE.Risultato ris = calcola();
        Map<LocalDate, BigDecimal> v = new TreeMap<>(Map.of(LocalDate.parse("2024-02-01"), new BigDecimal("50"), LocalDate.parse("2024-03-01"), new BigDecimal("-80")));
        Calcoli_ISEE.aggiungiCarte(ris, List.of(new Calcoli_ISEE.Carta("PROVA", "Carta di prova", "Wallet 05", v, 0)), k -> null, Map.of());
        assertEquals(List.of("Saldo della carta da controllare", "Manca il codice dell'operatore", "Manca l'identificativo del rapporto"), titoli(ris.rapporti.get(0)));
    }

    @Test
    void iTotaliTengonoSeparatiIContiDagliAltri() {
        moneta("Ledger", "BTC", "1", "90000.40");
        moneta("Binance", "XYZ", "5", null);
        Principale_ISEEVista.Totali t = Principale_ISEEVista.Totali(calcola(), SOLO_BINANCE);
        assertFalse(t.conti());
        assertEquals("90000", t.altri().toPlainString());
        assertTrue(t.incompleto());
        assertEquals(1, t.aPosto());
        assertEquals(2, t.rapporti());
    }

    // ------------------------------------------------------------------------------------------------ prezzo al 31/12

    @Test
    void laMonetaSenzaPrezzoSiRitrovaConLaSuaChiave_eQuelleConUnPrezzoNonSiToccano() {
        moneta("Ledger", "BTC", "1", "90000");
        moneta("Ledger", "XYZ", "50", null);
        moneta("Binance", "XYZ", "7", null);
        Calcoli_ISEE.Risultato ris = calcola();
        List<Calcoli_ISEE.PrezzoMancante> m = Principale_ISEE_Media.SenzaPrezzoAFineAnno(ris, di(ris, "Ledger"));
        assertEquals(1, m.size(), "solo quella del rapporto");
        assertEquals("XYZ", m.get(0).moneta.Moneta);
        assertEquals("50", m.get(0).qta.toPlainString());
        assertEquals(LocalDate.of(2024, 12, 31), m.get(0).giorno);
        assertEquals(Calcoli_ISEE.istanteFineAnno(2024), Calcoli_ISEE.istanteFineGiornata(m.get(0).giorno), "è l'istante a cui il quadro W/RW prezza il 31/12");
    }

    // ------------------------------------------------------------------------------------------------ prospetti

    private static Dichiarazioni.Dichiarazione dsu(String anno, String creata, boolean presentata) {
        Dichiarazioni.Dichiarazione d = new Dichiarazioni.Dichiarazione();
        d.Fam = Dichiarazioni.Famiglia.ISEE;
        d.Anno = anno;
        d.Creata = creata;
        d.Definitiva = presentata;
        return d;
    }

    @Test
    void siVedeLUltimoProspetto_eSiDiceSeQuelloPresentatoEUnAltro() {
        assertTrue(Principale_ISEEVista.TestoProspetto(Principale_ISEEVista.Prospetti(List.of(), 2024), 2024).startsWith("Per la DSU 2026 non è ancora preparato."));
        Dichiarazioni.Dichiarazione vecchia = dsu("2024", "2026-01-10 09:00:00", true), nuova = dsu("2024", "2026-02-10 09:00:00", false), altra = dsu("2023", "2026-03-10 09:00:00", true);
        Principale_ISEEVista.Prospetti x = Principale_ISEEVista.Prospetti(List.of(nuova, altra, vecchia), 2024);
        assertSame(nuova, x.ultimo());
        assertSame(vecchia, x.presentato());
        String t = Principale_ISEEVista.TestoProspetto(x, 2024);
        assertEquals("DSU 2026, preparato il 10/02/2026 alle 09:00.\nQuello presentato è del 10/01/2026 alle 09:00.", t);
        assertEquals("DSU 2026, preparato il 10/01/2026 alle 09:00 e presentato.", Principale_ISEEVista.TestoProspetto(Principale_ISEEVista.Prospetti(List.of(vecchia), 2024), 2024));
    }

    // ------------------------------------------------------------------------------------------------ la scheda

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

    private static List<String> colonna(JTable t, int c) {
        List<String> l = new ArrayList<>();
        for (int r = 0; r < t.getRowCount(); r++) l.add(String.valueOf(t.getModel().getValueAt(t.convertRowIndexToModel(r), c)));
        return l;
    }

    @Test
    void laSchedaNonCalcolaDaSola_eMostraIlRapportoACuiMancaQualcosa() {
        p = new GUI_ISEE_Pannello(a -> { });
        p.ScegliAnno(2024);
        assertNull(p.UltimoCalcolo());
        assertTrue(testi(p).contains("La DSU 2026 non è ancora calcolata"));

        moneta("Ledger", "BTC", "1", "90000.40123456");
        moneta("MetaMask", "XYZ", "50", null);
        p.Mostra(calcola(), LocalDateTime.now());
        assertEquals(List.of("Ledger", "MetaMask"), colonna(p.Elenco(), 0));
        assertEquals(List.of("A posto", "Incompleto"), colonna(p.Elenco(), 8));
        assertEquals(1, p.Elenco().getSelectedRow(), "si parte da quello a cui manca qualcosa");
        String t = testi(p);
        assertTrue(t.contains("Rapporti a posto 1 di 2"), t);
        assertTrue(t.contains("XYZ non ha un prezzo al 31/12") && t.contains("Scrivi il prezzo al 31/12"), t);
        assertTrue(t.contains("Altri strumenti (99), incompleto") && !t.contains("Conti correnti (01), saldo"), "senza conti correnti i loro totali non si vedono");
        assertFalse(t.contains("Dati senza rapporto") || t.contains("Prezzi mancanti"), "gli avvisi si vedono solo quando servono");

        p.SoloDaCompletare(true);
        assertEquals(List.of("MetaMask"), colonna(p.Elenco(), 0));
        p.SoloDaCompletare(false);
        p.ScegliRapporto(di(p.UltimoCalcolo(), "Ledger").chiave);
        assertEquals(List.of("BTC"), colonna(p.TabellaMonete(), 0));
        JTable m = p.TabellaMonete();
        assertEquals("90.000,40 €", ((JLabel) m.prepareRenderer(m.getCellRenderer(0, 2), 0, 2)).getText(), "i valori veri hanno molti decimali");
        assertTrue(testi(p).contains("Modifica i dati del rapporto") && !testi(p).contains("Completa i dati del rapporto"));

        p.ScegliAnno(2025);
        assertTrue(testi(p).contains("La DSU 2027 non è ancora calcolata"), "ogni DSU ha il suo calcolo");
        p.ScegliAnno(2024);
        assertEquals("Ledger", p.Elenco().getValueAt(p.Elenco().getSelectedRow(), 0), "il rapporto scelto si ritrova");
    }
}
