package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale_GruppiWalletRW.*;
import static org.junit.jupiter.api.Assertions.*;

import com.giacenzecrypto.giacenze_crypto.Principale_GruppiVista.*;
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

/** I gruppi, le proposte, gli spostamenti e la divisione dei periodi della pagina <i>Gruppi wallet</i> ({@link Principale_GruppiVista}). Wallet e movimenti inventati. */
class Principale_GruppiVistaTest {

    static final String META = "0x1111111111111111111111111111111111111111", ETH = META + " (ETH)", BASE = META + " (BASE)", ALTRO = "0x2222222222222222222222222222222222222222 (ARB)";
    static final LocalDate OGGI = LocalDate.of(2026, 12, 20);

    @TempDir
    static Path tempDir;
    private TreeMap<String, String[]> mappa;
    private int n;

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

    @BeforeEach
    void vuota() {
        mappa = new TreeMap<>(Principale.MappaCryptoWallet);
        Principale.MappaCryptoWallet.clear();
        for (String w : new ArrayList<>(DatabaseH2.Pers_GruppoWallet_LeggiTuttiIWallet())) DatabaseH2.Pers_GruppoWallet_Cancella(w);
        for (String g : List.of("Wallet 01", "Wallet 02", "Wallet 03")) {
            DatabaseH2.Pers_GruppoAlias_Scrivi(g, g, false);
            salvaPeriodi(g, List.of());
        }
        DatabaseH2.Pers_Opzioni_Scrivi("PlusXWallet", "NO");
        DatabaseH2.Pers_Opzioni_Scrivi("RW_Rilevanza", "D");
        n = 0;
    }

    @AfterEach
    void rimette() {
        Principale.MappaCryptoWallet.clear();
        Principale.MappaCryptoWallet.putAll(mappa);
        Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
    }

    private String[] mov(String data, String wallet, String cat, String mu, String qu, String me, String qe, String euro) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = data.replaceAll("\\D", "") + "00_" + wallet.replaceAll("\\W", "") + "_1_" + ++n + "_" + cat;
        v[1] = data;
        v[2] = "1 di 1";
        v[3] = wallet;
        v[4] = "Principale";
        v[5] = switch (cat) { case "AC" -> "ACQUISTO CRYPTO"; case "VC" -> "VENDITA CRYPTO"; default -> "STAKING REWARD"; };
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

    private void compra(String data, String wallet, String moneta, String q, String euro) {
        mov(data, wallet, "AC", "EUR", "-" + euro, moneta, q, euro);
    }

    private static List<Gruppo> gruppi() {
        return Principale_GruppiVista.Leggi(Principale.MappaCryptoWallet.values());
    }

    private static Gruppo g(String id) {
        return gruppi().stream().filter(x -> x.id().equals(id)).findFirst().orElseThrow();
    }

    static String[] periodo(String tipo, int prog, String dal, String al, String bollo) {
        String[] r = new String[COLONNE_PERIODO];
        Arrays.fill(r, "");
        r[COL_TIPO] = tipo;
        r[COL_PROGRESSIVO] = String.valueOf(prog);
        r[COL_DATA_INIZIO] = dal;
        r[COL_DATA_FINE] = al;
        r[COL_BOLLO] = bollo;
        return r;
    }

    private static List<String> righe(List<String[]> l, String tipo) {
        return finestreEffettive(l, tipo).stream().map(f -> Principale_GruppiVista.Quando(f) + (tipo.equals(TIPO_CRYPTO) ? " " + f.riga[COL_BOLLO] : " " + f.riga[COL_STATO_ESTERO])).toList();
    }

    @Test
    void iGruppiSiLeggonoDaiMovimentiConQuelloDaClassificarePerPrimo() {
        compra("2024-03-05 10:07", "Coinbase", "ETH", "0.3", "1020");
        compra("2024-02-01 09:00", ETH, "ETH", "1", "2000");
        compra("2025-02-01 09:00", ETH, "ETH", "1", "2000");
        DatabaseH2.Pers_GruppoWallet_Scrivi(ETH, "Wallet 01");
        Principale_GruppiWalletRW.Rinomina("Wallet 01", "MetaMask");
        List<Gruppo> l = gruppi();
        assertEquals(List.of("Da classificare", "MetaMask"), l.stream().map(Gruppo::nome).toList());
        Wallet w = l.get(1).wallet().get(0);
        assertEquals(List.of("0x1111...1111", "ETH", "0x1111...1111 su ETH", "2024-02-01", "2025-02-01"), List.of(w.Corto(), w.Rete(), w.Nome(), w.primo(), w.ultimo()));
        assertEquals("Coinbase", l.get(0).wallet().get(0).Corto());
        assertEquals("", l.get(0).wallet().get(0).Rete());
        assertFalse(l.get(1).noto());
    }

    @Test
    void siProponeLExchangeConosciutoOIlGruppoConLoStessoIndirizzo() {
        for (String w : List.of("Coinbase", ETH, BASE, ALTRO)) compra("2024-03-05 10:07", w, "ETH", "0.3", "1020");
        DatabaseH2.Pers_GruppoWallet_Scrivi(ETH, "Wallet 01");
        List<Gruppo> l = gruppi();
        Map<String, Destinazione> m = new TreeMap<>();
        for (Wallet w : l.get(0).wallet()) {
            Destinazione d = Principale_GruppiVista.Proposta(w, l);
            if (d != null) m.put(w.nome(), d);
        }
        assertEquals("Wallet 102", m.get("Coinbase").id());
        assertEquals("Coinbase", m.get("Coinbase").nome());
        assertEquals("Wallet 01", m.get(BASE).id());
        assertEquals(2, m.size(), "di un indirizzo nuovo il programma non sa niente");
        //non si propone di metterlo dov'è già, e l'ultimo è un gruppo nuovo
        List<Destinazione> d = Principale_GruppiVista.Destinazioni(l, "Wallet 01");
        assertTrue(d.stream().noneMatch(x -> "Wallet 01".equals(x.id())));
        assertNull(d.get(d.size() - 1).id());
        assertEquals("Wallet 02", Principale_GruppiVista.PrimoLibero(l));
    }

    @Test
    void unNomeNonSiRipeteENonHaSegniCheIlFileNonRegge() {
        Principale_GruppiWalletRW.Rinomina("Wallet 02", "Phantom");
        assertEquals("C'è già un gruppo che si chiama Phantom.", Principale_GruppiVista.NonVa(" phantom ", "Wallet 03").replace("phantom", "Phantom"));
        assertEquals("", Principale_GruppiVista.NonVa("Phantom", "Wallet 02"));
        assertEquals("Scrivi un nome.", Principale_GruppiVista.NonVa(" ; ", "Wallet 03"));
        assertEquals("Trezor di casa", Principale_GruppiVista.PulisciNome(" Trezor (di casa); "));
    }

    @Test
    void unoSpostamentoSiAnnullaConIlSuoNome() {
        compra("2024-03-05 10:07", ALTRO, "ETH", "0.3", "1020");
        gruppi();
        Foto f = Principale_GruppiVista.Sposta(List.of(ALTRO), "Wallet 03", "Trezor");
        assertEquals("Trezor", g("Wallet 03").nome());
        assertTrue(f.HaSpostato());
        f.Rimetti();
        assertEquals("Wallet 99", DatabaseH2.Pers_GruppoWallet_Leggi(ALTRO, true));
        assertEquals("Wallet 03", DatabaseH2.Pers_GruppoAlias_Leggi("Wallet 03")[1]);
    }

    @Test
    void dividereIlBolloDiUnGruppoSenzaPeriodi() {
        compra("2024-03-05 10:07", ETH, "ETH", "0.3", "1020");
        DatabaseH2.Pers_GruppoWallet_Scrivi(ETH, "Wallet 01");
        Gruppo g = g("Wallet 01");
        List<String[]> l = Principale_GruppiVista.Dividi(g, Cambio.BOLLO, LocalDate.of(2026, 7, 1), null, r -> r[COL_BOLLO] = BOLLO_SI);
        assertEquals(List.of("Fino al 30/06/2026 NO", "Dal 01/07/2026 SI"), righe(l, TIPO_CRYPTO));
        assertEquals("", Principale_GruppiVista.NonSiPuo(l));
        assertEquals(List.of("2026: 2 righi invece di uno, bollo: cambia nell'anno."), Principale_GruppiVista.CheCosaCambia(g, g.Con(l), 2024, 2026));
        assertEquals(List.of("2026: 2 righi invece di uno, bollo: cambia nell'anno.", "2027: bollo: già pagato."), Principale_GruppiVista.CheCosaCambia(g, g.Con(l), 2024, 2027));
        assertTrue(g.periodi().isEmpty(), "il gruppo di partenza non si tocca");
        //un secondo cambio dentro il secondo periodo
        List<String[]> tre = Principale_GruppiVista.Dividi(g.Con(l), Cambio.BOLLO, LocalDate.of(2026, 10, 1), null, r -> r[COL_BOLLO] = BOLLO_NO);
        assertEquals(List.of("Fino al 30/06/2026 NO", "Dal 01/07/2026 al 30/09/2026 SI", "Dal 01/10/2026 NO"), righe(tre, TIPO_CRYPTO));
        //lo stesso giorno cambia il periodo che comincia lì, senza dividerlo
        List<String[]> stesso = Principale_GruppiVista.Dividi(g.Con(l), Cambio.BOLLO, LocalDate.of(2026, 7, 1), null, r -> r[COL_BOLLO] = BOLLO_NO);
        assertEquals(List.of("Fino al 30/06/2026 NO", "Dal 01/07/2026 NO"), righe(stesso, TIPO_CRYPTO));
    }

    @Test
    void cambiareSocietaTieneQuellaDiPrimaESenzaDatiCominciaDaQuelGiorno() {
        compra("2024-03-05 10:07", ETH, "ETH", "0.3", "1020");
        DatabaseH2.Pers_GruppoWallet_Scrivi(ETH, "Wallet 01");
        Gruppo g = g("Wallet 01");
        List<String[]> l = Principale_GruppiVista.Dividi(g, Cambio.SOCIETA, LocalDate.of(2025, 6, 20), null, r -> r[COL_STATO_ESTERO] = "092");
        assertEquals(List.of("Dal 20/06/2025 092"), righe(l, TIPO_FIAT));
        assertTrue(finestreEffettive(l, TIPO_CRYPTO).isEmpty(), "le cripto non c'entrano");
        String[] irlanda = periodo(TIPO_FIAT, 1, "", "", "");
        irlanda[COL_STATO_ESTERO] = "040";
        irlanda[COL_CHIAVE_DEFAULT] = "prova-irlanda";
        irlanda[COL_ORIGINE] = ORIGINE_SISTEMA;
        l = Principale_GruppiVista.Dividi(g.Con(java.util.Collections.singletonList(irlanda)), Cambio.SOCIETA, LocalDate.of(2025, 6, 20), null, r -> r[COL_STATO_ESTERO] = "092");
        assertEquals(List.of("Fino al 19/06/2025 040", "Dal 20/06/2025 092"), righe(l, TIPO_FIAT));
        assertEquals("prova-irlanda", l.get(0)[COL_CHIAVE_DEFAULT], "resta quello del programma, cambiato");
        assertEquals(ORIGINE_UTENTE, l.get(0)[COL_ORIGINE]);
        assertEquals("", l.get(1)[COL_CHIAVE_DEFAULT], "il nuovo è dell'utente");
        Gruppo dopo = g.Con(l);
        assertEquals("Irlanda", dopo.StatoEstero(LocalDate.of(2025, 6, 19)));
        assertEquals("Lussemburgo", dopo.StatoEstero(LocalDate.of(2025, 6, 20)));
    }

    @Test
    void unContoChiusoFinisceESeRiapreRicomincia() {
        compra("2024-03-05 10:07", ETH, "ETH", "0.3", "1020");
        DatabaseH2.Pers_GruppoWallet_Scrivi(ETH, "Wallet 01");
        Gruppo g = g("Wallet 01");
        assertEquals(List.of("Fino al 09/03/2026 NO"), righe(Principale_GruppiVista.Dividi(g, Cambio.CHIUSO, LocalDate.of(2026, 3, 10), null, r -> { }), TIPO_CRYPTO));
        List<String[]> l = Principale_GruppiVista.Dividi(g, Cambio.CHIUSO, LocalDate.of(2026, 3, 10), LocalDate.of(2026, 9, 1), r -> { });
        assertEquals(List.of("Fino al 09/03/2026 NO", "Dal 01/09/2026 NO"), righe(l, TIPO_CRYPTO));
        assertEquals(List.of("Cripto: nessun periodo dal 10/03/2026 al 31/08/2026."), Principale_GruppiVista.Avvisi(l));
        assertEquals("", Principale_GruppiVista.NonSiPuo(l));
    }

    @Test
    void cheCosaNonSiPuoSalvareSiDiceConLeDate() {
        List<String[]> l = new ArrayList<>(List.of(periodo(TIPO_CRYPTO, 1, "2025-01-01", "2025-06-30", "NO"), periodo(TIPO_CRYPTO, 2, "2025-06-01", "", "NO")));
        assertEquals("Due periodi cripto hanno gli stessi giorni: dal 01/01/2025 al 30/06/2025, e dal 01/06/2025.", Principale_GruppiVista.NonSiPuo(l));
        assertEquals("Il periodo finisce il 01/01/2025, prima di cominciare il 01/02/2025.", Principale_GruppiVista.NonSiPuo(java.util.Collections.singletonList(periodo(TIPO_FIAT, 1, "2025-02-01", "2025-01-01", ""))));
        assertTrue(Principale_GruppiVista.NonSiPuo(List.of(periodo(TIPO_CRYPTO, 1, "", "", "NO"), periodo(TIPO_CRYPTO, 2, "", "", "NO"))).contains("senza date"));
        //è la stessa regola di chi salva: se qui va bene, si salva
        l.set(1, periodo(TIPO_CRYPTO, 2, "2025-07-01", "", "NO"));
        assertEquals("", Principale_GruppiVista.NonSiPuo(l));
        assertTrue(salvaPeriodi("Wallet 03", l).isEmpty());
    }

    @Test
    void ilBolloDelGruppoCambiaAncheIPeriodiESiAnnulla() {
        compra("2024-03-05 10:07", ETH, "ETH", "0.3", "1020");
        DatabaseH2.Pers_GruppoWallet_Scrivi(ETH, "Wallet 01");
        salvaPeriodi("Wallet 01", List.of(periodo(TIPO_CRYPTO, 1, "", "2026-06-30", "NO"), periodo(TIPO_CRYPTO, 2, "", "", "NO")));
        Foto f = Principale_GruppiVista.CambiaBollo(g("Wallet 01"), true);
        assertEquals(Bollo.PAGATO, g("Wallet 01").DiChiE(2026));
        assertTrue(g("Wallet 01").bollo());
        f.Rimetti();
        assertEquals(Bollo.TUO, g("Wallet 01").DiChiE(2026));
        assertFalse(g("Wallet 01").bollo());
    }

    @Test
    void laProvaDiUnoSpostamentoNonLasciaTracce() {
        //costi separati: con Coinbase nel gruppo di MetaMask la vendita scarica il lotto di Coinbase, più recente
        DatabaseH2.Pers_Opzioni_Scrivi("PlusXWallet", "SI");
        compra("2024-02-01 09:00", ETH, "ETH", "1", "2000");
        compra("2024-03-05 10:07", "Coinbase", "ETH", "1", "3000");
        String[] vendita = mov("2025-05-10 10:00", ETH, "VC", "ETH", "-1", "EUR", "3500", "3500");
        DatabaseH2.Pers_GruppoWallet_Scrivi(ETH, "Wallet 01");
        DatabaseH2.Pers_GruppoWallet_Scrivi("Coinbase", "Wallet 02");
        for (int a = 2024; a <= 2027; a++) DatabaseH2.InserisciPrezzoPresonalizzato(FunzioniDate.ConvertiDatainLongSecondo(a + "-01-01 00:00:00"), "Personalizzato", "ETH", "2500", "", "", "TUTTI", 0);
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        String prima = vendita[19], costo = vendita[16];
        Effetto e = Principale_GruppiVista.Prova(Map.of("Coinbase", "Wallet 01"), List.of("2025"));
        assertEquals(0, new BigDecimal("1500").compareTo(e.plusPrima().get("2025")), e.plusPrima().toString());
        assertEquals(0, new BigDecimal("500").compareTo(e.plusDopo().get("2025")), e.plusDopo().toString());
        AnnoRw a = e.rw().get(0);
        assertEquals(List.of(2, 1), List.of(a.prima().righi(), a.dopo().righi()));
        assertTrue(a.Diverso());
        assertEquals("Wallet 02", DatabaseH2.Pers_GruppoWallet_Leggi("Coinbase", true));
        assertEquals(List.of(prima, costo), List.of(vendita[19], vendita[16]));
        //con i costi insieme le plusvalenze non dipendono dai gruppi
        DatabaseH2.Pers_Opzioni_Scrivi("PlusXWallet", "NO");
        assertNull(Principale_GruppiVista.Prova(Map.of("Coinbase", "Wallet 01"), List.of()).plusPrima());
    }

    @Test
    void gliAnniDaProvareSonoQuelliPresentatiEPiuRecenti() {
        assertEquals(List.of("2023", "2024", "2025"), Principale_GruppiVista.AnniDaProvare(List.of("2021", "2022", "2023", "2024"), OGGI));
        assertEquals(List.of("2025"), Principale_GruppiVista.AnniDaProvare(List.of(), OGGI));
        assertEquals("il 2022, il 2023 e il 2024", Principale_GruppiVista.Elenco(List.of("2022", "2023", "2024")));
        assertEquals(2025, Principale_GruppiVista.Anno(LocalDate.of(2026, 5, 3)));
        assertEquals(2026, Principale_GruppiVista.Anno(OGGI));
    }

    @Test
    void iPaesiSiLeggonoComeSiScrivono() {
        assertEquals("Irlanda", Principale_GruppiVista.Paese("040"));
        assertEquals("Italia", Principale_GruppiVista.Paese("IT"));
        assertEquals("", Principale_GruppiVista.Paese(null));
    }
}
