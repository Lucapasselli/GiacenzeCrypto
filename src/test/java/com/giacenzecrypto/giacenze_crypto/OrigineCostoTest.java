package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale.MappaCryptoWallet;
import static org.junit.jupiter.api.Assertions.*;

import com.giacenzecrypto.giacenze_crypto.OrigineCosto.Origine;
import com.giacenzecrypto.giacenze_crypto.OrigineCosto.Passaggio;
import com.giacenzecrypto.giacenze_crypto.OrigineCosto.Risultato;
import com.giacenzecrypto.giacenze_crypto.OrigineCosto.Tipo;
import com.giacenzecrypto.giacenze_crypto.OrigineCosto.Voce;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import javax.swing.JLabel;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Da dove viene il costo di una vendita ({@link OrigineCosto}, {@link GUI_OrigineCosto}), su movimenti inventati. L'ultimo test usa il dataset vero, e si salta se manca. */
class OrigineCostoTest {

    @TempDir
    static Path tempDir;
    private static int progressivo;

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
    void prepara() {
        pulisce();
        progressivo = 0;
        Principale.Mappa_EMoney.put("USDC", "2024-06-30");
        for (String o : List.of("PlusXWallet", ScambiMultipli.OPZIONE, "Plusvalenze_Pre2023ScambiRilevanti")) DatabaseH2.Pers_Opzioni_Scrivi(o, "NO");
        DatabaseH2.Pers_GruppoWallet_Scrivi("Uno", "Wallet 01");
        DatabaseH2.Pers_GruppoWallet_Scrivi("Due", "Wallet 02");
    }

    @AfterEach
    void pulisce() {
        MappaCryptoWallet.clear();
        Principale.Mappa_EMoney.clear();
        DatabaseH2.Mappa_Wallet_Gruppo.clear();
        for (String o : List.of("PlusXWallet", ScambiMultipli.OPZIONE)) DatabaseH2.Pers_Opzioni_Scrivi(o, "NO");
        DatabaseH2.Pers_Opzioni_Scrivi(DeduzioneCommissioni.OPZIONE, DeduzioneCommissioni.MAI);
        Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
    }

    private static String[] riga(String giorno, String cat, String esce, String qtaE, String entra, String qtaI, String euro) {
        return riga(giorno.replace("-", "") + "100000_" + String.format("%05d", ++progressivo) + "_1_1_" + cat, giorno, cat, esce, qtaE, entra, qtaI, euro);
    }

    private static String[] riga(String id, String giorno, String cat, String esce, String qtaE, String entra, String qtaI, String euro) {
        String[] m = new String[Importazioni.ColonneTabella];
        Arrays.fill(m, "");
        m[0] = id;
        m[1] = giorno + " 10:00";
        m[3] = "Uno";
        m[5] = switch (cat) {
            case "AC" -> "ACQUISTO CRYPTO";
            case "VC" -> "VENDITA CRYPTO";
            case "SC" -> "SCAMBIO CRYPTO";
            case "RW" -> "STAKING REWARD";
            case "DC" -> "DEPOSITO CRYPTO";
            default -> "PRELIEVO CRYPTO";
        };
        m[8] = esce;
        m[9] = esce.isEmpty() ? "" : esce.equals("EUR") ? "FIAT" : "Crypto";
        m[10] = qtaE;
        m[11] = entra;
        m[12] = entra.isEmpty() ? "" : entra.equals("EUR") ? "FIAT" : "Crypto";
        m[13] = qtaI;
        m[15] = euro;
        m[22] = "A";
        m[32] = "SI";
        MappaCryptoWallet.put(m[0], m);
        return m;
    }

    /** L'esempio del manuale: metà dei DOT arrivati dai SOL, che venivano in parte da ETH e in parte da USDC. */
    private static String[] esempio() {
        riga("2024-01-10", "AC", "EUR", "-4500", "ETH", "2", "4500.00");
        riga("2024-03-05", "AC", "EUR", "-3000", "ETH", "1", "3000.00");
        riga("2024-06-20", "RW", "", "", "ETH", "0.1", "300.00");
        riga("2024-09-15", "SC", "ETH", "-1.5", "SOL", "30", "4800.00");
        riga("2025-02-01", "AC", "EUR", "-950", "USDC", "1000", "950.00");
        riga("2025-02-12", "SC", "USDC", "-1000", "SOL", "10", "960.00");
        riga("2025-05-20", "SC", "SOL", "-20", "DOT", "500", "3000.00");
        String[] v = riga("2026-09-10", "VC", "DOT", "-250", "EUR", "1500", "1500.00");
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        return v;
    }

    private static String due(BigDecimal b) {
        return b.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static List<String> voci(Risultato r, boolean tutte) {
        return OrigineCosto.Elenco(r, tutte).stream().map(x -> x.data() + "|" + x.testo() + "|" + x.quantita() + "|" + due(x.iniziale()) + "|" + due(x.euro())).toList();
    }

    @Test
    void lEsempioDelManualeRigaPerRiga() {
        String[] v = esempio();
        Risultato r = OrigineCosto.Di(v);
        assertEquals("1180.00", due(r.costo()));
        assertEquals("320.00", due(new BigDecimal(v[19])));
        assertEquals(List.of("2024-03-05 10:00|Acquisto di ETH|0,1667 ETH|3000.00|500.00", "2025-02-12 10:00|Scambio di USDC con SOL|5 SOL|960.00|480.00",
                "2024-01-10 10:00|Acquisto di ETH|0,06667 ETH|4500.00|150.00", "2024-06-20 10:00|Staking reward, ETH|0,01667 ETH|300.00|50.00"), voci(r, false));
        assertEquals(List.of("650.00", "480.00", "50.00", "0.00", "0.00"), Arrays.stream(Tipo.values()).map(t -> due(r.Totale(t))).toList());
        //gli scambi attraversati: quello con USDC non c'è, il costo nasce lì
        assertEquals(List.of("SOL|10 SOL|250 DOT|1180.00", "ETH|0,25 ETH|5 SOL|700.00"),
                r.passaggi().stream().map(p -> p.movimento()[8] + "|" + OrigineCosto.Qta(p.ceduta(), p.movimento()[8]) + "|" + OrigineCosto.Qta(p.ricevuta(), p.movimento()[11]) + "|" + due(p.euro())).toList());
        assertEquals("Scambi attraversati", OrigineCosto.NomePassaggi(r));
        //seguendo lo scambio si arriva al suo acquisto
        Risultato s = OrigineCosto.Di(r.origini().get(1).movimento());
        assertEquals(List.of("2025-02-01 10:00|Acquisto di USDC|1.000 USDC|950.00|950.00"), voci(s, false));
        assertTrue(s.passaggi().isEmpty());
    }

    /** Anche uno scambio senza plusvalenza ha usato dei lotti: il loro costo è quello della moneta ricevuta. */
    @Test
    void ancheUnoScambioSenzaPlusvalenza() {
        esempio();
        String[] v = MappaCryptoWallet.values().stream().filter(x -> x[8].equals("ETH")).findFirst().orElseThrow();
        assertEquals("N", v[33]);
        assertTrue(OrigineCosto.Serve(v));
        Risultato r = OrigineCosto.Di(v);
        assertEquals("4200.00", due(r.costo()));
        assertEquals("4200.00", due(r.Totale()));
        assertFalse(OrigineCosto.Serve(MappaCryptoWallet.firstEntry().getValue()), "un acquisto con euro non usa lotti");
        assertFalse(OrigineCosto.Serve(null));
    }

    @Test
    void depositiPremiEAcquistiCheMancano() {
        riga("2024-01-10", "DC", "", "", "AAA", "2", "100.00")[18] = "DAI - Airdrop,Cashback,Rewards etc..";
        String[] prestito = riga("2024-01-11", "DC", "", "", "AAA", "2", "300.00");
        prestito[18] = "DAC - Prestito";
        prestito[5] = "PRESTITO";
        String[] v = riga("2024-05-10", "VC", "AAA", "-5", "EUR", "900", "900.00"), senza = riga("2024-06-10", "VC", "BBB", "-3", "EUR", "90", "90.00");
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        Risultato r = OrigineCosto.Di(v);
        assertEquals(List.of(Tipo.DEPOSITO, Tipo.PREMIO, Tipo.MANCA), r.origini().stream().map(Origine::tipo).toList());
        assertEquals(List.of("2024-01-11 10:00|Prestito, AAA|2 AAA|300.00|300.00", "2024-01-10 10:00|Deposito crypto, AAA|2 AAA|100.00|100.00", "2024-05-10 10:00|Manca l'acquisto di AAA|1 AAA|0.00|0.00"), voci(r, false));
        Risultato n = OrigineCosto.Di(senza);
        assertEquals("0.00", due(n.costo()));
        assertEquals(List.of("2024-06-10 10:00|Manca l'acquisto di BBB|3 BBB|0.00|0.00"), voci(n, false));
    }

    /** Con i gruppi separati il costo passa dal deposito del trasferimento. Sul prelievo il motore fa solo una simulazione. */
    @Test
    void unTrasferimentoFraGruppiEUnPassaggio() {
        DatabaseH2.Pers_Opzioni_Scrivi("PlusXWallet", "SI");
        riga("2024-01-10", "AC", "EUR", "-1000", "AAA", "10", "1000.00");
        String[] p = riga("2024-02-10", "PC", "AAA", "-4", "", "", "500.00"), d = riga("2024-02-10", "DC", "", "", "AAA", "4", "500.00");
        p[18] = "PTW - Trasferimento tra Wallet di proprietà (no plusvalenza)";
        d[18] = "DTW - Trasferimento tra Wallet di proprietà (no plusvalenza)";
        p[20] = d[0];
        d[20] = p[0];
        d[3] = "Due";
        String[] v = riga("2024-05-10", "VC", "AAA", "-1", "EUR", "200", "200.00");
        v[3] = "Due";
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        Risultato r = OrigineCosto.Di(v);
        assertEquals("100.00", due(r.costo()));
        assertEquals(List.of("2024-01-10 10:00|Acquisto di AAA|1 AAA|1000.00|100.00"), voci(r, false));
        assertEquals(1, r.passaggi().size());
        assertEquals("Passaggi", OrigineCosto.NomePassaggi(r));
        assertEquals("", OrigineCosto.Qta(r.passaggi().get(0).ceduta(), ""));
        assertFalse(OrigineCosto.Serve(p));
        assertTrue(OrigineCosto.Serve(d));
        assertEquals("400.00", due(OrigineCosto.Di(d).costo()), "il deposito ha solo il costo che entra");
        //ne sposta più di quanti ne ha: la simulazione sul prelievo lascia un lotto che manca, ma il costo resta quello del deposito
        p[10] = "-12";
        d[13] = "12";
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        assertFalse(OrigineCommissioni.Lifo(p[0]).Get_CryptoStackUscito().isEmpty());
        assertFalse(OrigineCosto.Serve(p));
        assertEquals(List.of("2024-01-10 10:00|Acquisto di AAA|10 AAA|1000.00|1000.00", "2024-02-10 10:00|Manca l'acquisto di AAA|2 AAA|0.00|0.00"), voci(OrigineCosto.Di(d), false));
    }

    /** USDC e AAA danno insieme LP: la riga di USDC realizza e quella di AAA no, ma i lotti di LP hanno un costo in comune. */
    @Test
    void scambioConPiuMoneteDoveSoloUnaRigaRealizza() {
        DatabaseH2.Pers_Opzioni_Scrivi(ScambiMultipli.OPZIONE, "SI");
        riga("2024-07-01", "AC", "EUR", "-90", "USDC", "100", "90.00");
        riga("2024-07-02", "AC", "EUR", "-40", "AAA", "10", "40.00");
        String[] a = riga("20240801100000_Demo_1_1_SC", "2024-08-01", "SC", "USDC", "-100", "LP", "1", "95.00"), b = riga("20240801100000_Demo_2_1_SC", "2024-08-01", "SC", "AAA", "-10", "LP", "1", "95.00");
        String[] v = riga("2024-09-01", "VC", "LP", "-1", "EUR", "120", "120.00");
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        assertEquals(List.of("S", "N", "67.50", "67.50"), List.of(a[33], b[33], a[17], b[17]), "il lotto di LP è metà di 95 + 40");
        Risultato r = OrigineCosto.Di(v);
        assertEquals("67.50", due(r.costo()));
        assertEquals(List.of("2024-08-01 10:00|Scambio di USDC con LP|0,5 LP|95.00|47.50", "2024-07-02 10:00|Acquisto di AAA|5 AAA|40.00|20.00"), voci(r, false));
        assertEquals(List.of(b[0]), r.passaggi().stream().map(p -> p.movimento()[0]).toList());
    }

    @Test
    void lePiccoleSiRiuniscono() {
        riga("2023-01-10", "AC", "EUR", "-1000", "AAA", "100", "1000.00");
        for (int i = 0; i < 11; i++) riga("2024-03-" + (10 + i), "RW", "", "", "AAA", "0.01", "0.10");
        String[] v = riga("2026-01-10", "VC", "AAA", "-100.11", "EUR", "900", "900.00");
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        Risultato r = OrigineCosto.Di(v);
        assertEquals(12, r.origini().size());
        assertFalse(OrigineCosto.Riunite(r));
        assertEquals(12, voci(r, false).size(), "fino a dodici si elencano tutte");

        riga("2025-03-10", "RW", "", "", "AAA", "0.01", "0.10");
        v[10] = "-100.12";
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        Risultato x = OrigineCosto.Di(v);
        assertTrue(OrigineCosto.Riunite(x));
        assertEquals(List.of("2023-01-10 10:00|Acquisto di AAA|100 AAA|1000.00|1000.00", "2024|Premi, 11 movimenti|0,11 AAA|1.10|1.10", "2025-03-10 10:00|Staking reward, AAA|0,01 AAA|0.10|0.10"), voci(x, false),
                "una piccola da sola del suo anno resta un movimento");
        assertEquals(13, voci(x, true).size());
        assertEquals(1, OrigineCosto.Elenco(x, false).stream().filter(y -> y.una() == null).count());
    }

    /** Mille movimenti a caso: la somma delle origini è il costo di ogni riga, con i wallet insieme e separati, con e senza il costo unico degli scambi con più monete. */
    @Test
    void iContiTornanoSempre() {
        for (String separati : List.of("NO", "SI")) for (String unico : List.of("NO", "SI")) {
            MappaCryptoWallet.clear();
            progressivo = 0;
            DatabaseH2.Pers_Opzioni_Scrivi("PlusXWallet", separati);
            DatabaseH2.Pers_Opzioni_Scrivi(ScambiMultipli.OPZIONE, unico);
            aCaso();
            Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
            Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
            int[] n = controlla(separati + " " + unico, 1);
            assertTrue(n[0] > 300 && n[1] > 20, "la prova non prova abbastanza: " + Arrays.toString(n));
            if (separati.equals("SI")) assertTrue(n[2] > 20, "nessun trasferimento attraversato");
        }
    }

    /** @param ogni uno su quanti se ne controllano @return quanti movimenti usano lotti, quanti hanno più di dieci passaggi, quanti passano da un trasferimento */
    private static int[] controlla(String quando, int ogni) {
        int[] n = new int[3];
        int i = 0;
        for (String[] v : MappaCryptoWallet.values()) {
            if (!OrigineCosto.Serve(v) || i++ % ogni != 0) continue;
            Risultato r = OrigineCosto.Di(v);
            n[0]++;
            if (r.passaggi().size() > 10) n[1]++;
            if (r.passaggi().stream().map(Passaggio::movimento).anyMatch(x -> x[8].isBlank())) n[2]++;
            //il motore arrotonda al centesimo il costo di ogni passaggio, e l'ultima riga di uno scambio con più monete prende quello che resta
            double scarto = r.Totale().subtract(r.costo()).abs().doubleValue();
            assertTrue(scarto < 0.0101 * (1 + r.passaggi().size()), quando + " " + v[0] + ": " + r.Totale() + " invece di " + r.costo());
            assertTrue(scarto < 0.2, quando + " " + v[0] + ": " + scarto);
            for (boolean tutte : new boolean[] {true, false})
                assertEquals(r.Totale().doubleValue(), OrigineCosto.Elenco(r, tutte).stream().map(Voce::euro).reduce(BigDecimal.ZERO, BigDecimal::add).doubleValue(), 1e-6);
        }
        return n;
    }

    private static void aCaso() {
        Random caso = new Random(20261231);
        String[] monete = {"AAA", "BBB", "CCC", "DDD", "USDC"};
        Map<String, Double> saldo = new HashMap<>();
        for (int i = 0; i < 1000; i++) {
            String giorno = java.time.LocalDate.of(2023, 1, 1).plusDays(i).toString(), w = caso.nextBoolean() ? "Uno" : "Due", a = monete[caso.nextInt(5)], b = monete[caso.nextInt(5)], c = monete[caso.nextInt(5)];
            double ha = saldo.getOrDefault(w + a, 0d), q = Math.floor(ha * (0.2 + 0.8 * caso.nextDouble()) * 1e6) / 1e6;
            String euro = String.format(Locale.ROOT, "%.2f", 10 + caso.nextDouble() * 900), qta = "-" + new BigDecimal(q).setScale(6, RoundingMode.HALF_UP).toPlainString();
            int che = ha < 0.5 ? caso.nextInt(2) : 2 + caso.nextInt(10);
            if (che == 0) riga(giorno, "AC", "EUR", "-" + euro, a, "10", euro)[3] = w;
            else if (che == 1) riga(giorno, "RW", "", "", a, "10", euro)[3] = w;
            else if (che == 2) riga(giorno, "VC", a, qta, "EUR", euro, euro)[3] = w;
            else if (che <= 4) {
                String[] p = riga(giorno, "PC", a, qta, "", "", euro), d = riga(giorno, "DC", "", "", a, qta.substring(1), euro);
                p[18] = "PTW - Trasferimento tra Wallet di proprietà (no plusvalenza)";
                d[18] = "DTW - Trasferimento tra Wallet di proprietà (no plusvalenza)";
                p[20] = d[0];
                d[20] = p[0];
                p[3] = w;
                d[3] = w.equals("Uno") ? "Due" : "Uno";
                saldo.merge(d[3] + a, q, Double::sum);
            } else if (che <= 6 && !a.equals(b) && !a.equals(c) && !b.equals(c) && saldo.getOrDefault(w + b, 0d) > 1) {
                //due monete insieme per una, a volte una delle due è un E-Money Token e realizza solo lei
                String id = giorno.replace("-", "") + "100000_M" + i + "_";
                riga(id + "1_1_SC", giorno, "SC", a, qta, c, "2", euro)[3] = w;
                riga(id + "2_1_SC", giorno, "SC", b, "-1", c, "3", euro)[3] = w;
                saldo.merge(w + b, -1d, Double::sum);
                saldo.merge(w + c, 5d, Double::sum);
            } else if (!a.equals(b)) {
                riga(giorno, "SC", a, qta, b, "3", euro)[3] = w;
                saldo.merge(w + b, 3d, Double::sum);
            } else continue;
            if (che <= 1) saldo.merge(w + a, 10d, Double::sum);
            else saldo.merge(w + a, -q, Double::sum);
        }
    }

    // ------------------------------------------------------------------------------------------------ la finestra

    private static String testo(java.awt.Container c) {
        return Principale_ResocontoImportTest.testo(c);
    }

    private static List<String> colonna(GUI_OrigineCosto.Pannello p, int quale) {
        List<String> l = new ArrayList<>();
        for (int i = 0; i < p.tabella.getRowCount(); i++) l.add(((JLabel) p.tabella.prepareRenderer(p.tabella.getCellRenderer(i, quale), i, quale)).getText());
        return l;
    }

    @Test
    void laFinestra() {
        String[] v = esempio();
        List<String> aperte = new ArrayList<>();
        GUI_OrigineCosto.Pannello p = new GUI_OrigineCosto.Pannello(v, aperte::add, () -> { });
        p.Pronto();
        String t = testo(p);
        for (String x : List.of("Da dove viene il costo", "1.180,00 €", "650,00 € (55,1%)", "480,00 € (40,7%)", "50,00 € (4,2%)", "Dove nasce (4)", "Scambi attraversati (2)", "fa ripartire il costo dal suo valore")) assertTrue(t.contains(x), x + " in " + t);
        assertEquals(List.of("500,00 €", "480,00 €", "150,00 €", "50,00 €"), colonna(p, 5));
        assertEquals(List.of("42,4%", "40,7%", "12,7%", "4,2%"), colonna(p, 6));
        assertFalse(p.tutte.isVisible());
        assertFalse(p.segui.isEnabled());
        p.tabella.setRowSelectionInterval(0, 0);
        assertFalse(p.segui.isEnabled(), "un acquisto non viene da un altro lotto");
        p.tabella.setRowSelectionInterval(1, 1);
        assertTrue(p.segui.isEnabled());
        p.segui.doClick(0);
        assertEquals(List.of(OrigineCosto.Di(v).origini().get(1).movimento()[0]), aperte);

        p.viste[1].doClick(0);
        assertEquals(List.of("Scambio di SOL con DOT", "Scambio di ETH con SOL"), colonna(p, 1));
        assertEquals(List.of("100,0%", "59,3%"), colonna(p, 6));
        p.tabella.setRowSelectionInterval(1, 1);
        assertFalse(p.segui.isEnabled(), "la selezione qui è un passaggio, non un'origine");
        p.viste[0].doClick(0);
        assertEquals(4, p.tabella.getRowCount());

        //ordinando per data la riga scelta resta quella giusta
        p.tabella.getRowSorter().toggleSortOrder(0);
        assertEquals("Acquisto di ETH", colonna(p, 1).get(0));
        p.tabella.setRowSelectionInterval(3, 3);
        assertTrue(p.segui.isEnabled());
    }

    @Test
    void laFinestraConTanteOriginiESenzaCosto() {
        riga("2023-01-10", "AC", "EUR", "-1000", "AAA", "100", "1000.00");
        for (int i = 0; i < 20; i++) riga("2024-03-" + (10 + i), "RW", "", "", "AAA", "0.01", "0.10");
        String[] v = riga("2026-01-10", "VC", "AAA", "-100.2", "EUR", "900", "900.00"), senza = riga("2026-02-10", "VC", "BBB", "-3", "EUR", "90", "90.00");
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        GUI_OrigineCosto.Pannello p = new GUI_OrigineCosto.Pannello(v, x -> { }, () -> { });
        assertTrue(p.tutte.isVisible());
        assertEquals(List.of("Acquisto di AAA", "Premi, 20 movimenti"), colonna(p, 1));
        assertEquals("", p.tabella.getModel().getValueAt(1, 7), "più movimenti insieme non hanno un ID, e il menu non si apre");
        assertFalse(p.segui.isVisible(), "nessuno scambio da seguire");
        assertFalse(p.viste[1].isEnabled());
        p.tutte.doClick(0);
        assertEquals(21, p.tabella.getRowCount());
        assertEquals("Riunisci le più piccole", p.tutte.getText());
        p.tutte.doClick(0);
        assertEquals(2, p.tabella.getRowCount());

        String t = testo(new GUI_OrigineCosto.Pannello(senza, x -> { }, () -> { }));
        assertTrue(t.contains("manca l'acquisto, e il suo costo è zero") && t.contains("0,00 €") && !t.contains("%"), t);
    }

    @Test
    void leCommissioniDedotteSiDicono() {
        riga("2024-01-10", "AC", "EUR", "-1000", "AAA", "1", "1000.00")[CommissioniCollegate.CAMPO] = "a";
        String[] c = riga("2024-01-10", "CM", "EUR", "-10", "", "", "10.00");
        c[5] = "COMMISSIONI";
        c[CommissioniCollegate.CAMPO] = "a";
        String[] v = riga("2024-05-10", "VC", "AAA", "-1", "EUR", "1500", "1500.00");
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        assertFalse(testo(new GUI_OrigineCosto.Pannello(v, x -> { }, () -> { })).contains("commissioni dedotte"));
        DatabaseH2.Pers_Opzioni_Scrivi(DeduzioneCommissioni.OPZIONE, DeduzioneCommissioni.SEMPRE);
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        String t = testo(new GUI_OrigineCosto.Pannello(v, x -> { }, () -> { }));
        assertTrue(t.contains("Le commissioni dedotte non sono comprese") && t.contains("1.000,00 €"), t);
    }

    // ------------------------------------------------------------------------------------------------ dati veri

    /** Sul dataset locale, che non è nel repository: nessun costo resta senza origine. */
    @Test
    void iContiTornanoSulDatasetVero() throws Exception {
        Path dati = Path.of("test", "Dichiarazione 2025", "movimenti.crypto.db");
        Assumptions.assumeTrue(Files.isRegularFile(dati), "dataset vero non presente");
        for (String r : Files.readAllLines(dati, StandardCharsets.UTF_8)) {
            if (r.isBlank()) continue;
            String[] v = r.split(";", -1);
            v = Arrays.copyOf(v, Math.max(v.length, Importazioni.ColonneTabella));
            Importazioni.RiempiVuotiArray(v);
            MappaCryptoWallet.put(v[0], v);
        }
        for (String unico : List.of("NO", "SI")) {
            DatabaseH2.Pers_Opzioni_Scrivi(ScambiMultipli.OPZIONE, unico);
            Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
            Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
            assertTrue(controlla("costo unico " + unico, 23)[0] > 100);
        }
    }
}
