package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.*;

import com.giacenzecrypto.giacenze_crypto.Principale_PulizieVista.Effetto;
import com.giacenzecrypto.giacenze_crypto.Principale_PulizieVista.Periodo;
import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Fatto;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Che cosa cambierebbe togliendo dei movimenti ({@link Principale_PulizieVista}), e la prova che non lascia tracce. Movimenti inventati. */
class Principale_PulizieVistaTest {

    @TempDir
    static Path tempDir;
    private TreeMap<String, String[]> mappa;
    private static int n;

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

    static String[] mov(String data, String wallet, String cat, String mu, String qu, String me, String qe, String euro) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = data.replaceAll("\\D", "") + "00_" + wallet.replaceAll("\\W", "") + "_1_" + ++n + "_" + cat;
        v[1] = data;
        v[2] = "1 di 1";
        v[3] = wallet;
        v[4] = "Principale";
        v[5] = switch (cat) { case "AC" -> "ACQUISTO CRYPTO"; case "VC" -> "VENDITA CRYPTO"; case "PC" -> "PRELIEVO CRYPTO"; case "DC" -> "DEPOSITO CRYPTO"; default -> "STAKING REWARD"; };
        v[6] = mu + " -> " + me;
        v[8] = mu;
        v[9] = mu.isEmpty() ? "" : mu.equals("EUR") ? "FIAT" : "Crypto";
        v[10] = qu;
        v[11] = me;
        v[12] = me.isEmpty() ? "" : me.equals("EUR") ? "FIAT" : "Crypto";
        v[13] = qe;
        v[15] = euro;
        v[22] = "A";
        v[29] = String.valueOf(FunzioniDate.ConvertiDatainLongMinuto(data));
        v[32] = "SI";
        Principale.MappaCryptoWallet.put(v[0], v);
        return v;
    }

    /** Kraken compra nel 2023 e nel 2024, manda su Ledger, e vende nel 2025. OKX sta per conto suo. */
    static void archivio() {
        n = 0;
        mov("2023-02-01 10:00", "Kraken", "AC", "EUR", "-1000", "BTC", "1", "1000");
        mov("2024-02-01 10:00", "Kraken", "AC", "EUR", "-3000", "BTC", "1", "3000");
        String[] p = mov("2024-05-01 10:00", "Kraken", "PC", "BTC", "-0.5", "", "", "1500"), d = mov("2024-05-01 10:20", "Ledger", "DC", "", "", "BTC", "0.49", "1470");
        mov("2025-03-01 10:07", "Kraken", "VC", "BTC", "-1.2", "EUR", "6000", "6000");
        mov("2025-04-01 10:00", "OKX", "AC", "EUR", "-100", "ETH", "0.1", "100");
        GUI_ClassificazioneMovimento.CreaMovimentiTrasferimentosuWalletProprio(p[0], d[0]);
    }

    @BeforeEach
    void vuota() {
        mappa = new TreeMap<>(Principale.MappaCryptoWallet);
        Principale.MappaCryptoWallet.clear();
        MovimentiStorico.AzzeraBuffer();
        archivio();
    }

    @AfterEach
    void rimette() {
        MovimentiStorico.AzzeraBuffer();
        Principale.MappaCryptoWallet.clear();
        Principale.MappaCryptoWallet.putAll(mappa);
        Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
    }

    private static List<String> tutto() {
        List<String> l = new ArrayList<>();
        Principale.MappaCryptoWallet.forEach((k, v) -> l.add(k + "=" + String.join("|", v)));
        return l;
    }

    private static List<String> diKraken(Periodo p) {
        return Principale_PulizieVista.DaTogliere(Principale.MappaCryptoWallet.values(), List.of("Kraken"), p);
    }

    @Test
    void ilPeriodoComprendeGliEstremi() {
        Periodo p = Periodo.Anno(2025);
        assertTrue(p.Contiene("2025-01-01 00:00") && p.Contiene("2025-12-31 23:59"));
        assertFalse(p.Contiene("2024-12-31 23:59") || p.Contiene("2026-01-01"));
        assertEquals("2025", p.Testo());
        assertEquals("Nel 2025", p.Colonna());
        assertEquals("tutto", Periodo.TUTTO.Testo());
        Periodo da = new Periodo(LocalDate.of(2025, 3, 2), null);
        assertTrue(da.Contiene("2030-01-01") && !da.Contiene("2025-03-01"));
        assertEquals("dal 02/03/2025", da.Testo());
        assertEquals("fino al 02/03/2025", new Periodo(null, LocalDate.of(2025, 3, 2)).Testo());
        assertTrue(new Periodo(LocalDate.of(2025, 3, 2), LocalDate.of(2025, 3, 1)).Vuoto());
    }

    @Test
    void iWalletSonoInOrdineDiMovimentiNelPeriodo() {
        List<Principale_PulizieVista.Riga> l = Principale_PulizieVista.Wallet(Principale.MappaCryptoWallet.values(), Periodo.TUTTO);
        assertEquals("Kraken", l.get(0).wallet().nome());
        assertEquals("2023-02-01 10:00", l.get(0).wallet().primo());
        l = Principale_PulizieVista.Wallet(Principale.MappaCryptoWallet.values(), new Periodo(LocalDate.of(2025, 4, 1), LocalDate.of(2025, 4, 30)));
        assertEquals("OKX", l.get(0).wallet().nome());
        assertEquals(3, l.size(), "quelli senza movimenti nel periodo restano, con zero");
        assertEquals(0, l.get(1).nel());
    }

    @Test
    void laProvaDiceQuelloCheSuccedeDavveroENonLasciaTracce() {
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        List<String> prima = tutto();
        Map<String, String[]> righe = new TreeMap<>(Principale.MappaCryptoWallet);
        //una modifica vera non ancora salvata: la prova non deve scartarla
        String[] okx = Principale.MappaCryptoWallet.values().stream().filter(v -> v[3].equals("OKX")).findFirst().orElseThrow();
        MovimentiStorico.AccodaModifica("lignaggio", okx[0], "un-altro-id", "riga", "Prova");
        long passate = Calcoli_PlusvalenzeNew.Passate();

        List<String> ids = diKraken(Periodo.TUTTO);
        Effetto e = Principale_PulizieVista.Prova(ids);
        assertEquals(prima, tutto());
        righe.forEach((k, v) -> assertSame(v, Principale.MappaCryptoWallet.get(k), "le righe sono le stesse, non delle copie"));
        assertEquals(passate, Calcoli_PlusvalenzeNew.Passate(), "chi tiene da parte dei numeri non deve buttarli");
        assertEquals(Map.of(okx[0], "un-altro-id"), MovimentiStorico.IdCambiati());

        assertEquals(1, e.sciolti(), "il deposito su Ledger");
        assertEquals(List.of("Ledger"), e.dove());
        assertEquals(2023, e.primo());
        assertTrue(e.prima().get("2025").signum() != 0);
        assertEquals(0, e.dopo().getOrDefault("2025", BigDecimal.ZERO).signum());

        int quanti = Principale.MappaCryptoWallet.size();
        Funzioni.RimuoviMovimenti(ids);
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        assertEquals(e.tolti(), quanti - Principale.MappaCryptoWallet.size());
        assertEquals(e.dopo(), Principale_OpzioniVista.PerAnno(Principale.MappaCryptoWallet.values()));
    }

    @Test
    void ifattiParlanoSoloDegliAnniToccati() {
        Effetto e = Principale_PulizieVista.Prova(diKraken(Periodo.Anno(2025)));
        assertEquals(2025, e.primo());
        List<Fatto> f = Principale_PulizieVista.Fatti(e, List.of("2023", "2024", "2025"));
        assertEquals(List.of("Hai già presentato il 2025"), f.stream().map(Fatto::titolo).toList());
        e = Principale_PulizieVista.Prova(diKraken(Periodo.TUTTO));
        List<String> titoli = Principale_PulizieVista.Fatti(e, List.of("2022", "2024")).stream().map(Fatto::titolo).toList();
        assertTrue(titoli.contains("1 movimento torna da classificare"), titoli.toString());
        assertTrue(titoli.contains("Hai già presentato il 2024"), titoli.toString());
        String[] okx = Principale.MappaCryptoWallet.values().stream().filter(v -> v[3].equals("OKX")).findFirst().orElseThrow();
        assertEquals("Le plusvalenze non cambiano", Principale_PulizieVista.Fatti(Principale_PulizieVista.Prova(List.of(okx[0])), List.of()).get(0).titolo());
    }

    /** Il prelievo classificato ha creato una commissione: togliendo solo il prelievo sparisce anche lei. */
    @Test
    void iMovimentiCreatiDalProgrammaSiContanoAParte() {
        List<String[]> creati = Principale.MappaCryptoWallet.values().stream().filter(v -> v[22].equals("AU")).toList();
        assertFalse(creati.isEmpty());
        String[] deposito = Principale.MappaCryptoWallet.values().stream().filter(v -> v[3].equals("Ledger")).findFirst().orElseThrow();
        Effetto e = Principale_PulizieVista.Prova(List.of(deposito[0]));
        assertEquals(1 + creati.size(), e.tolti());
        assertEquals(creati.size(), e.inPiu());
        assertTrue(Principale_PulizieVista.Fatti(e, List.of()).stream().anyMatch(f -> f.titolo().contains("creat")));
    }

    @Test
    void iPrezziNonTrovatiSiRiprovanoMonetaPerMoneta() throws Exception {
        try (java.sql.Statement s = DatabaseH2.connectionPrezzi.createStatement()) {
            s.executeUpdate("DELETE FROM PrezziKO");
            s.executeUpdate("INSERT INTO PrezziKO (timestamp, symbol, rete, address) VALUES (1700000000000, 'PROVA', '', ''), (1700003600000, 'PROVA', '', ''), (1700000000000, '', 'ETH', '0xinventato')");
        }
        List<Principale_PulizieVista.Mancante> l = Principale_PulizieVista.PrezziMancanti();
        assertEquals(2, l.size());
        assertEquals("PROVA", l.get(0).moneta());
        assertEquals(2, l.get(0).volte());
        assertEquals("0xinventato", l.get(1).moneta(), "senza simbolo si dice l'indirizzo");
        assertEquals(2, Principale_PulizieVista.Riprova(List.of(l.get(0))));
        assertEquals(1, Principale_PulizieVista.PrezziMancanti().size());
        assertEquals(1, Principale_PulizieVista.Riprova(l));
    }

    @Test
    void leCommissioniDaCollegareSiContanoSenzaCollegarle() {
        String[] a = mov("2025-06-01 10:00", "OKX", "AC", "EUR", "-10", "ETH", "0.01", "10");
        String[] f = mov("2025-06-01 10:00", "OKX", "CM", "BNB", "-0.001", "", "", "1");
        f[5] = "COMMISSIONI";
        Principale_PulizieVista.DaSistemare d = Principale_PulizieVista.DaSistemare();
        assertEquals(List.of(f[0]), d.collegabili().stream().map(v -> v[0]).toList());
        assertEquals("", CommissioniCollegate.Chiave(f));
        assertEquals("", CommissioniCollegate.Chiave(a));
        assertEquals(1, Principale_CommissioniCollegate.AbbinaArchivio().Collegate);
        assertEquals(CommissioniCollegate.Chiave(a), CommissioniCollegate.Chiave(f));
        assertTrue(Principale_PulizieVista.DaSistemare().collegabili().isEmpty());
    }
}
