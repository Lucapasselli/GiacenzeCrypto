package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.OrigineCommissioni.Esito;
import com.giacenzecrypto.giacenze_crypto.OrigineCommissioni.Percorso;
import com.giacenzecrypto.giacenze_crypto.OrigineCommissioni.Voce;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static com.giacenzecrypto.giacenze_crypto.Principale.MappaCryptoWallet;
import static org.junit.jupiter.api.Assertions.*;

/** Da dove vengono e dove vanno le commissioni dedotte ({@link OrigineCommissioni}), su movimenti inventati. */
class OrigineCommissioniTest {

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
        MappaCryptoWallet.clear();
        Principale.Mappa_EMoney.clear();
        DatabaseH2.Mappa_Wallet_Gruppo.clear();
        for (String o : List.of(DeduzioneCommissioni.OPZIONE_TRASFERIMENTI, "PlusXWallet", "Plusvalenze_NoPlusvalenzeCommissioni", "Plusvalenze_ScambiSempreRilevanti", "Plusvalenze_Pre2023ScambiRilevanti")) DatabaseH2.Pers_Opzioni_Scrivi(o, "NO");
        Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
        progressivo = 0;
    }

    @AfterEach
    void pulisce() {
        MappaCryptoWallet.clear();
        DatabaseH2.Pers_Opzioni_Scrivi(DeduzioneCommissioni.OPZIONE, DeduzioneCommissioni.MAI);
        DatabaseH2.Pers_Opzioni_Scrivi(DeduzioneCommissioni.OPZIONE_TRASFERIMENTI, "NO");
        DatabaseH2.Pers_Opzioni_Scrivi("PlusXWallet", "NO");
        Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
    }

    private static void calcola(String scelta) {
        DatabaseH2.Pers_Opzioni_Scrivi(DeduzioneCommissioni.OPZIONE, scelta);
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
    }

    private static String[] riga(String giorno, String cat, String esce, String qtaE, String entra, String qtaI, String euro, String chiave) {
        String[] m = new String[Importazioni.ColonneTabella];
        Arrays.fill(m, "");
        m[0] = giorno.replace("-", "") + "100000_" + String.format("%05d", ++progressivo) + "_1_1_" + cat;
        m[1] = giorno + " 10:00";
        m[3] = "Uno";
        m[5] = switch (cat) {
            case "CM" -> "COMMISSIONI";
            case "AC" -> "ACQUISTO CRYPTO";
            case "VC" -> "VENDITA CRYPTO";
            case "SC" -> "SCAMBIO CRYPTO";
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
        m[CommissioniCollegate.CAMPO] = chiave;
        MappaCryptoWallet.put(m[0], m);
        return m;
    }

    private static void uguale(String atteso, BigDecimal b) {
        assertEquals(0, new BigDecimal(atteso).compareTo(b.setScale(6, RoundingMode.HALF_UP)), "atteso " + atteso + ", trovato " + b);
    }

    /** L'esempio del manuale: compri A con 10 euro di commissione, la scambi con 4 B pagandone 15, vendi 1 B e poi le altre 3. */
    private static String[][] esempio(String annoVendite) {
        return new String[][] {
            riga("2021-01-10", "AC", "EUR", "-1000", "AAA", "1", "1000.00", "a"), riga("2021-01-10", "CM", "EUR", "-10", "", "", "10.00", "a"),
            riga("2021-02-10", "SC", "AAA", "-1", "BBB", "4", "1200.00", "s"), riga("2021-02-10", "CM", "EUR", "-15", "", "", "15.00", "s"),
            riga(annoVendite + "-03-10", "VC", "BBB", "-1", "EUR", "500", "500.00", ""), riga(annoVendite + "-04-10", "VC", "BBB", "-3", "EUR", "1500", "1500.00", "")};
    }

    @Test
    void daDoveVengono() {
        String[][] r = esempio("2022");
        calcola(DeduzioneCommissioni.SEMPRE);
        for (int i = 4; i < 6; i++) {
            List<Voce> l = OrigineCommissioni.Di(List.<String[]>of(r[i]));
            assertEquals(List.of(r[3][0], r[1][0]), l.stream().map(x -> x.commissione()[0]).toList(), "dalla più grande");
            uguale(i == 4 ? "3.75" : "11.25", l.get(0).tolta());
            uguale(i == 4 ? "2.5" : "7.5", l.get(1).tolta());
            assertEquals(0, DeduzioneCommissioni.Dedotte(r[i]).compareTo(OrigineCommissioni.Totale(l)));
            assertEquals("Scambio di AAA con BBB", OrigineCommissioni.Operazione(l.get(0).operazioni()));
            assertEquals("Acquisto di AAA", OrigineCommissioni.Operazione(l.get(1).operazioni()));
        }
        uguale("25", OrigineCommissioni.Totale(OrigineCommissioni.DellAnno("2022")));
        assertTrue(OrigineCommissioni.DellAnno("2021").isEmpty(), "nel 2021 non si è venduto niente");
        assertEquals(List.of("Scambio di AAA con BBB", "15.00"), List.of(OrigineCommissioni.RigaExcel(OrigineCommissioni.DellAnno("2022").get(0))[1], OrigineCommissioni.RigaExcel(OrigineCommissioni.DellAnno("2022").get(0))[5].toString()));
    }

    @Test
    void doveVanno() {
        String[][] r = esempio("2022");
        MappaCryptoWallet.remove(r[5][0]);
        calcola(DeduzioneCommissioni.SEMPRE);
        Percorso p = OrigineCommissioni.DoveVa(r[1][0]);
        uguale("2.5", p.Totale(Esito.DEDOTTA));
        uguale("7.5", p.Totale(Esito.ANCORA));
        assertEquals(List.of("Vendita crypto, 1 BBB con 500,00 €", "Restano 3 BBB, dallo scambio con AAA"), p.tappe().stream().map(OrigineCommissioni::Testo).toList());
        //regalate: la moneta esce senza plusvalenza e la commissione se ne va con lei
        String[] dono = riga("2022-05-10", "PC", "BBB", "-3", "", "", "1500.00", "");
        dono[18] = "PWN - Donazione";
        calcola(DeduzioneCommissioni.SEMPRE);
        p = OrigineCommissioni.DoveVa(r[1][0]);
        uguale("7.5", p.Totale(Esito.PERSA));
        assertEquals("Esce senza plusvalenza", OrigineCommissioni.Perche(p.tappe().get(1)));
    }

    @Test
    void venduteDopoIl2022() {
        String[][] r = esempio("2024");
        calcola(DeduzioneCommissioni.FINO_2022);
        Percorso p = OrigineCommissioni.DoveVa(r[1][0]);
        uguale("10", p.Totale(Esito.PERSA));
        assertEquals("Esce dopo il 2022", OrigineCommissioni.Perche(p.tappe().get(0)));
        MappaCryptoWallet.remove(r[4][0]);
        MappaCryptoWallet.remove(r[5][0]);
        calcola(DeduzioneCommissioni.FINO_2022);
        assertEquals("Vendendo dal 2023 non si deduce", OrigineCommissioni.Perche(OrigineCommissioni.DoveVa(r[1][0]).tappe().get(0)));
        calcola(DeduzioneCommissioni.PAGATE_FINO_2022);
        uguale("10", OrigineCommissioni.DoveVa(r[1][0]).Totale(Esito.ANCORA));
    }

    @Test
    void quelleCheNonSiDeducono() {
        riga("2022-01-10", "AC", "EUR", "-1000", "AAA", "1", "1000.00", "");
        String[] sola = riga("2022-02-10", "CM", "AAA", "-0.01", "", "", "10.00", "");
        riga("2022-03-10", "PC", "AAA", "-0.1", "", "", "100.00", "p");
        String[] prelievo = riga("2022-03-10", "CM", "AAA", "-0.01", "", "", "10.00", "p"), dopo = riga("2024-03-10", "CM", "AAA", "-0.01", "", "", "10.00", "");
        calcola(DeduzioneCommissioni.FINO_2022);
        assertNull(OrigineCommissioni.DoveVa(sola[0]));
        assertTrue(OrigineCommissioni.PercheNo(sola).startsWith("Non è collegata"));
        assertTrue(OrigineCommissioni.PercheNo(prelievo).contains("prelievo"));
        assertTrue(OrigineCommissioni.PercheNo(dopo).contains("dopo il 2022"));
        calcola(DeduzioneCommissioni.MAI);
        assertTrue(OrigineCommissioni.PercheNo(sola).contains("«Mai»"));
    }

    /** Un trasferimento classificato: il prelievo da un wallet e il deposito sull'altro. */
    private static String[][] sposta(String giorno, String moneta, String qta, String chiave) {
        String[] p = riga(giorno, "PC", moneta, "-" + qta, "", "", "1.00", chiave), d = riga(giorno, "DC", "", "", moneta, qta, "1.00", "");
        d[3] = "Due";
        p[18] = "PTW - Trasferimento";
        d[18] = "DTW - Trasferimento";
        p[20] = d[0];
        d[20] = p[0];
        return new String[][] {p, d};
    }

    /** Compri 10, ne sposti 4 pagando 8, ne vendi 1 e ne doni 1: due dei quattro sono ancora lì con la loro parte. */
    @Test
    void quelleDeiTrasferimenti() {
        String[] acquisto = riga("2022-01-10", "AC", "EUR", "-1000", "AAA", "10", "1000.00", "a");
        riga("2022-01-10", "CM", "EUR", "-20", "", "", "20.00", "a");
        String[][] t = sposta("2022-02-10", "AAA", "4", "t");
        String[] fee = riga("2022-02-10", "CM", "EUR", "-8", "", "", "8.00", "t"), vendita = riga("2022-03-10", "VC", "AAA", "-1", "EUR", "150", "150.00", ""), dono = riga("2022-04-10", "PC", "AAA", "-1", "", "", "150.00", "");
        dono[18] = "PWN - Donazione";
        calcola(DeduzioneCommissioni.SEMPRE);
        assertNull(OrigineCommissioni.DoveVa(fee[0]));
        assertTrue(OrigineCommissioni.PercheNo(fee).startsWith("È la commissione di un trasferimento"));
        DatabaseH2.Pers_Opzioni_Scrivi(DeduzioneCommissioni.OPZIONE_TRASFERIMENTI, "SI");
        calcola(DeduzioneCommissioni.SEMPRE);
        List<Voce> l = OrigineCommissioni.Di(List.<String[]>of(vendita));
        assertEquals(2, l.size());
        uguale("2", l.get(0).tolta());
        uguale("2", l.get(1).tolta());
        assertTrue(l.stream().anyMatch(x -> OrigineCommissioni.Operazione(x.operazioni()).equals("Trasferimento di AAA")));
        Percorso p = OrigineCommissioni.DoveVa(fee[0]);
        assertEquals(java.util.Set.of(t[0][0]), p.operazioni());
        uguale("2", p.Totale(Esito.DEDOTTA));
        uguale("2", p.Totale(Esito.PERSA));
        uguale("4", p.Totale(Esito.ANCORA));
        OrigineCommissioni.Tappa resta = p.tappe().stream().filter(x -> x.esito() == Esito.ANCORA).findFirst().orElseThrow();
        assertEquals(acquisto[0], resta.movimento()[0]);
        uguale("2", resta.quantita());
    }

    /** Un trasferimento di monete che non risultano comprate: la commissione non ha un lotto a cui legarsi, e si dice. */
    @Test
    void trasferimentoSenzaAcquisti() {
        DatabaseH2.Pers_Opzioni_Scrivi(DeduzioneCommissioni.OPZIONE_TRASFERIMENTI, "SI");
        sposta("2022-02-10", "AAA", "4", "t");
        String[] fee = riga("2022-02-10", "CM", "EUR", "-8", "", "", "8.00", "t");
        calcola(DeduzioneCommissioni.SEMPRE);
        Percorso p = OrigineCommissioni.DoveVa(fee[0]);
        uguale("8", p.Totale(Esito.PERSA));
        assertEquals("Mancano gli acquisti", OrigineCommissioni.Perche(p.tappe().get(0)));
    }

    /** Il foglio dell'Excel del quadro T/RT c'è solo negli anni che hanno dedotto qualcosa. */
    @Test
    void ilFoglioExcel() throws Exception {
        esempio("2022");
        calcola(DeduzioneCommissioni.SEMPRE);
        for (String anno : List.of("2021", "2022")) {
            java.io.File f = tempDir.resolve("rt" + anno + ".xlsx").toFile();
            Principale_Dichiarazioni.RT_CreaExcel(f, anno, new String[] {"Anno"}, new Object[] {anno}, new String[] {"Moneta"}, List.of(), List.of(), Principale_RT_Tipologie.Calcola(anno), List.of(), new String[0], null, null);
            String tutto = "";
            try (java.util.zip.ZipFile z = new java.util.zip.ZipFile(f)) {
                for (var e : java.util.Collections.list(z.entries())) if (e.getName().endsWith(".xml")) tutto += new String(z.getInputStream(e).readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            }
            assertEquals(anno.equals("2022"), tutto.contains("Commissioni dedotte 2022"), anno);
            if (anno.equals("2022")) assertTrue(tutto.contains("Commissioni: 2. Dedotte") && tutto.contains("anno: 25,00 "), "il totale");
        }
    }

    /** Mille movimenti a caso: ogni elenco dà il totale che il motore ha tolto, e le tappe di ogni commissione danno quello che è stato pagato. */
    @Test
    void iContiTornanoSempre() {
        iContiTornano(false);
    }

    /** Lo stesso con i trasferimenti, con i wallet insieme e con i gruppi separati. */
    @Test
    void iContiTornanoAncheConITrasferimenti() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Uno", "Wallet 01");
        DatabaseH2.Pers_GruppoWallet_Scrivi("Due", "Wallet 02");
        for (String separati : List.of("NO", "SI")) {
            MappaCryptoWallet.clear();
            progressivo = 0;
            DatabaseH2.Pers_Opzioni_Scrivi("PlusXWallet", separati);
            DatabaseH2.Pers_Opzioni_Scrivi(DeduzioneCommissioni.OPZIONE_TRASFERIMENTI, "SI");
            iContiTornano(true);
        }
    }

    /** Quando si deduce il costo le commissioni si legano a quello che resta dei lotti, e il costo di una può comprenderne un'altra. */
    @Test
    void iContiTornanoAncheAlCosto() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Uno", "Wallet 01");
        DatabaseH2.Pers_GruppoWallet_Scrivi("Due", "Wallet 02");
        DatabaseH2.Pers_Opzioni_Scrivi("Plusvalenze_NoPlusvalenzeCommissioni", "SI");
        for (String separati : List.of("NO", "SI")) {
            MappaCryptoWallet.clear();
            progressivo = 0;
            DatabaseH2.Pers_Opzioni_Scrivi("PlusXWallet", separati);
            DatabaseH2.Pers_Opzioni_Scrivi(DeduzioneCommissioni.OPZIONE_TRASFERIMENTI, "SI");
            iContiTornano(true);
        }
        assertTrue(MappaCryptoWallet.values().stream().filter(CommissioniCollegate::isCommissione).map(v -> OrigineCommissioni.DoveVa(v[0])).filter(java.util.Objects::nonNull)
                .anyMatch(p -> p.Totale(Esito.PASSATA).signum() > 0), "nessuna commissione nel costo di un'altra: la prova non prova niente");
    }

    private static void iContiTornano(boolean trasferimenti) {
        //al costo serve che la commissione costi qualcosa
        String pagata = DeduzioneCommissioni.AlCosto() ? "-0.05" : "-0.000001";
        Random caso = new Random(20261228);
        String[] monete = {"AAA", "BBB", "CCC", "DDD"};
        Map<String, Double> saldo = new HashMap<>();
        for (int i = 0; i < 1000; i++) {
            String giorno = java.time.LocalDate.of(2021, 1, 1).plusDays(i * 2L).toString(), a = monete[caso.nextInt(4)], b = monete[caso.nextInt(4)], k = "g" + i;
            double ha = saldo.getOrDefault(a, 0d), q = Math.round((ha < 1 ? 0 : ha * caso.nextDouble()) * 1e6) / 1e6;
            String euro = String.format(java.util.Locale.ROOT, "%.2f", 10 + caso.nextDouble() * 900);
            int che = q == 0 ? 0 : a.equals(b) ? 1 + caso.nextInt(2) : caso.nextInt(12);
            if (trasferimenti && che > 0 && caso.nextInt(3) == 0) {
                sposta(giorno, a, new BigDecimal(q).setScale(6, RoundingMode.HALF_UP).toPlainString(), k);
            } else if (che == 0) {
                riga(giorno, "AC", "EUR", "-" + euro, a, "10", euro, k);
                saldo.merge(a, 10d, Double::sum);
            } else if (che <= 2) {
                String[] v = riga(giorno, che == 1 ? "VC" : "PC", a, "-" + q, che == 1 ? "EUR" : "", che == 1 ? euro : "", euro, k);
                if (che == 2) v[18] = "PWN - Donazione";
                saldo.merge(a, -q, Double::sum);
            } else {
                riga(giorno, "SC", a, "-" + q, b, "3", euro, k);
                saldo.merge(a, -q, Double::sum);
                saldo.merge(b, 3d, Double::sum);
            }
            //acquisti, vendite e scambi su tutti e due i wallet, o dopo un trasferimento quello di arrivo non si muoverebbe più
            if (trasferimenti && caso.nextBoolean() && !MappaCryptoWallet.lastEntry().getValue()[18].contains("TW")) MappaCryptoWallet.lastEntry().getValue()[3] = "Due";
            riga(giorno, "CM", caso.nextInt(3) == 0 ? a : "EUR", pagata, "", "", String.format(java.util.Locale.ROOT, "%.2f", caso.nextDouble() * 9), k);
        }
        for (String s : List.of(DeduzioneCommissioni.FINO_2022, DeduzioneCommissioni.PAGATE_FINO_2022, DeduzioneCommissioni.SEMPRE, DeduzioneCommissioni.SCAMBI)) {
            calcola(s);
            int vendite = 0, commissioni = 0;
            BigDecimal tutte = BigDecimal.ZERO;
            for (String[] v : MappaCryptoWallet.values()) {
                BigDecimal d = DeduzioneCommissioni.Dedotte(v);
                if (d.signum() != 0) {
                    vendite++;
                    tutte = tutte.add(d);
                    List<Voce> l = OrigineCommissioni.Di(List.<String[]>of(v));
                    assertTrue(l.stream().map(Voce::tolta).reduce(BigDecimal.ZERO, BigDecimal::add).subtract(d).abs().doubleValue() < 0.0051, s + " " + v[0]);
                    for (Voce x : l) assertTrue(x.tolta().subtract(x.pagata()).doubleValue() < 1e-9, "mai più di quanto è stata pagata");
                }
                Percorso p = CommissioniCollegate.isCommissione(v) ? OrigineCommissioni.DoveVa(v[0]) : null;
                if (p == null) continue;
                commissioni++;
                BigDecimal somma = p.Totale(Esito.DEDOTTA).add(p.Totale(Esito.ANCORA)).add(p.Totale(Esito.PERSA)).add(p.Totale(Esito.PASSATA));
                assertTrue(somma.subtract(p.pagata()).abs().doubleValue() < 1e-6, s + " " + v[0] + ": " + somma + " invece di " + p.pagata());
            }
            assertTrue(vendite > (trasferimenti ? 30 : 50) && commissioni > 200, s + ": " + vendite + " vendite, " + commissioni + " commissioni");
            List<Voce> l = OrigineCommissioni.Di(MappaCryptoWallet.values());
            for (Voce x : l) assertTrue(x.tolta().subtract(x.pagata()).doubleValue() < 1e-6, s + ": tutte insieme, " + x.tolta() + " su " + x.pagata());
            BigDecimal esatte = l.stream().map(Voce::tolta).reduce(BigDecimal.ZERO, BigDecimal::add);
            assertTrue(tutte.subtract(esatte).abs().doubleValue() < 0.005 * vendite, s + ": tutte insieme");
            assertEquals(0, tutte.setScale(6, RoundingMode.HALF_UP).compareTo(esatte.add((BigDecimal) OrigineCommissioni.RigaArrotondamento(l, tutte)[6]).setScale(6, RoundingMode.HALF_UP)), "con l'arrotondamento il foglio torna");
        }
    }

    /** I BNB comprati con 2 euro di commissione pagano quella di uno scambio: i 2 euro sono nel suo costo, e non si ripetono nell'elenco della vendita. */
    @Test
    void laCommissioneDentroIlCostoDiUnAltra() {
        DatabaseH2.Pers_Opzioni_Scrivi("Plusvalenze_NoPlusvalenzeCommissioni", "SI");
        riga("2023-01-10", "AC", "EUR", "-1000", "ETH", "1", "1000.00", "");
        riga("2023-01-11", "AC", "EUR", "-30", "BNB", "0.1", "30.00", "b");
        String[] prima = riga("2023-01-11", "CM", "EUR", "-2", "", "", "2.00", "b");
        riga("2024-01-10", "SC", "ETH", "-1", "BTC", "0.05", "1500.00", "k");
        String[] fee = riga("2024-01-10", "CM", "BNB", "-0.1", "", "", "60.00", "k"), vendita = riga("2025-01-10", "VC", "BTC", "-0.01", "EUR", "400", "400.00", "");
        calcola(DeduzioneCommissioni.SEMPRE);
        List<Voce> l = OrigineCommissioni.Di(List.<String[]>of(vendita));
        assertEquals(1, l.size());
        uguale("32", l.get(0).pagata());
        uguale("6.4", l.get(0).tolta());
        Percorso p = OrigineCommissioni.DoveVa(prima[0]);
        uguale("2", p.Totale(Esito.PASSATA));
        assertEquals(fee[0], p.tappe().get(0).movimento()[0]);
        assertEquals("Nel costo di questa", OrigineCommissioni.Perche(p.tappe().get(0)));
        p = OrigineCommissioni.DoveVa(fee[0]);
        uguale("6.4", p.Totale(Esito.DEDOTTA));
        uguale("25.6", p.Totale(Esito.ANCORA));
        assertEquals("Costo in euro", OrigineCommissioni.Colonne()[5]);
        DatabaseH2.Pers_Opzioni_Scrivi("Plusvalenze_NoPlusvalenzeCommissioni", "NO");
        assertEquals("Pagata in euro", OrigineCommissioni.Colonne()[5]);
    }
}
