package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale.MappaCryptoWallet;
import static com.giacenzecrypto.giacenze_crypto.Principale_OpzioniVista.*;
import static org.junit.jupiter.api.Assertions.*;

import com.giacenzecrypto.giacenze_crypto.Dichiarazioni.Famiglia;
import com.giacenzecrypto.giacenze_crypto.Principale_OpzioniVista.Voce;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Le pagine di <i>Opzioni</i> che cambiano i calcoli ({@link Principale_OpzioniVista}): il valore viene sempre dal database, ogni voce delle plusvalenze arriva
 * davvero al motore, la prova prima di scegliere non lascia tracce ({@link Calcoli_PlusvalenzeNew#Prova}) e i quattro modi del W/RW rimettono le mappe del quadro
 * ({@link Principale_ConfrontoRw}). Movimenti inventati, database temporaneo.
 */
class Principale_OpzioniVistaTest {

    @TempDir
    static Path tempDir;
    private static int progressivo;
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
    void prepara() throws Exception {
        prima = new TreeMap<>(MappaCryptoWallet);
        MappaCryptoWallet.clear();
        Principale.Mappa_EMoney.clear();
        Principale.Mappa_EMoney_CaseSensitive.clear();
        DatabaseH2.Mappa_Wallet_Gruppo.clear();
        try (Statement st = DatabaseH2.connectionPersonale.createStatement()) {
            st.execute("DELETE FROM OPZIONI");
        }
        DatabaseH2.Pers_Opzioni_InvalidaCache();
        //quello che scrive il primo avvio
        DatabaseH2.Pers_Opzioni_Scrivi(SCAMBI_2022, "SI");
        DatabaseH2.Pers_GruppoWallet_Scrivi("Uno", "Wallet 01");
        DatabaseH2.Pers_GruppoWallet_Scrivi("Due", "Wallet 02");
        Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
        progressivo = 0;
    }

    @AfterEach
    void rimette() {
        MappaCryptoWallet.clear();
        MappaCryptoWallet.putAll(prima);
        Principale.Mappa_EMoney.clear();
        Principale.Mappa_EMoney_CaseSensitive.clear();
        Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
    }

    // ------------------------------------------------------------------------------------------------ movimenti inventati

    private static String[] riga(String data, String tipo, String wallet, String descrizione, String esce, String qtaE, String entra, String qtaI, String euro) {
        String[] m = new String[Importazioni.ColonneTabella];
        Arrays.fill(m, "");
        m[0] = data.replaceAll("[-: ]", "") + "00_" + wallet + "_1_" + String.format("%03d", ++progressivo) + "_" + tipo;
        m[1] = data;
        m[3] = wallet;
        m[4] = "Principale";
        m[5] = descrizione;
        m[8] = esce;
        m[9] = esce.isEmpty() ? "" : esce.equals("EUR") ? "FIAT" : "Crypto";
        m[10] = qtaE;
        m[11] = entra;
        m[12] = entra.isEmpty() ? "" : entra.equals("EUR") ? "FIAT" : "Crypto";
        m[13] = qtaI;
        m[15] = euro;
        m[22] = "A";
        m[29] = "" + FunzioniDate.ConvertiDatainLongMinuto(data);
        m[32] = "SI";
        MappaCryptoWallet.put(m[0], m);
        return m;
    }

    /** Due monete cedute insieme per una terza, venduta in parte: è quello che cambia con il costo unico ({@link ScambiMultipli}). */
    private static void scambioMultiplo() {
        riga("2024-02-01 09:00", "AC", "Uno", "ACQUISTO CRYPTO", "EUR", "-100", "PRIMA", "1", "100");
        riga("2024-02-01 09:00", "AC", "Uno", "ACQUISTO CRYPTO", "EUR", "-10", "SECONDA", "1", "10");
        for (String[] v : List.of(riga("2024-02-02 09:00", "SC", "Uno", "SCAMBIO CRYPTO", "PRIMA", "-1", "TERZA", "5", "60"), riga("2024-02-02 09:00", "SC", "Uno", "SCAMBIO CRYPTO", "SECONDA", "-1", "TERZA", "5", "60"))) {
            MappaCryptoWallet.remove(v[0]);
            v[0] = "20240202090000_Uno_" + (v[8].equals("PRIMA") ? "001" : "002") + "_001_SC";
            MappaCryptoWallet.put(v[0], v);
        }
        riga("2024-02-03 09:00", "VC", "Uno", "VENDITA CRYPTO", "TERZA", "-5", "EUR", "80", "80");
    }

    /** Le due commissioni che distinguono le scelte: quella di uno scambio senza plusvalenza, e quella di un acquisto del 2022 venduto dopo. */
    private static void scambioSenzaPlusvalenzaConCommissione() {
        riga("2024-02-01 08:00", "AC", "Uno", "ACQUISTO CRYPTO", "EUR", "-50", "QUARTA", "1", "50");
        String[] s = riga("2024-02-02 08:00", "SC", "Uno", "SCAMBIO CRYPTO", "QUARTA", "-1", "QUINTA", "1", "60"), c = riga("2024-02-02 08:00", "CM", "Uno", "COMMISSIONI", "EUR", "-3", "", "", "3");
        s[CommissioniCollegate.CAMPO] = c[CommissioniCollegate.CAMPO] = "senza";
        riga("2024-02-03 08:00", "VC", "Uno", "VENDITA CRYPTO", "QUINTA", "-1", "EUR", "70", "70");
        String[] a = riga("2022-02-01 08:00", "AC", "Uno", "ACQUISTO CRYPTO", "EUR", "-40", "SESTA", "1", "40"), f = riga("2022-02-01 08:00", "CM", "Uno", "COMMISSIONI", "EUR", "-2", "", "", "2");
        a[CommissioniCollegate.CAMPO] = f[CommissioniCollegate.CAMPO] = "acquisto";
        riga("2024-02-04 08:00", "VC", "Uno", "VENDITA CRYPTO", "SESTA", "-1", "EUR", "60", "60");
    }

    /**
     * Un archivio in cui ogni voce delle plusvalenze cambia almeno un anno. Ogni premio ha una moneta sua e resta in giacenza: un premio a costo zero venduto nello
     * stesso anno darebbe la stessa plusvalenza, spostata sulla vendita.
     */
    private static void archivio() {
        riga("2022-02-01 10:00", "AC", "Uno", "ACQUISTO CRYPTO", "EUR", "-1000", "ETH", "1", "1000");
        riga("2022-05-01 10:00", "SC", "Uno", "SCAMBIO CRYPTO", "ETH", "-0.5", "BTC", "0.02", "800")[CommissioniCollegate.CAMPO] = "scambio";
        riga("2022-05-01 10:00", "CM", "Uno", "COMMISSIONI", "BTC", "-0.0001", "", "", "4")[CommissioniCollegate.CAMPO] = "scambio";
        riga("2022-06-01 10:00", "RW", "Uno", "STAKING REWARD", "", "", "ETH", "0.1", "150");
        riga("2023-02-01 10:00", "AC", "Uno", "ACQUISTO CRYPTO", "EUR", "-400", "BTC", "0.02", "400");
        riga("2023-03-01 10:00", "AC", "Due", "ACQUISTO CRYPTO", "EUR", "-600", "BTC", "0.02", "600");
        riga("2024-02-01 10:00", "RW", "Uno", "CASHBACK", "", "", "CRO", "100", "12.50");
        riga("2024-03-01 10:00", "RW", "Uno", "AIRDROP", "", "", "AAA", "50", "7");
        riga("2024-04-01 10:00", "RW", "Uno", "EARN", "", "", "BBB", "50", "8");
        riga("2024-04-02 10:00", "RW", "Uno", "INTERESSI", "", "", "CCC", "50", "9");
        riga("2024-04-03 10:00", "RW", "Uno", "REWARD", "", "", "DDD", "50", "10");
        riga("2024-05-01 10:00", "SC", "Uno", "SCAMBIO CRYPTO", "CRO", "-40", "ETH", "0.01", "30");
        riga("2024-06-01 10:00", "CM", "Uno", "COMMISSIONI", "ETH", "-0.01", "", "", "28");
        riga("2024-07-01 10:00", "PC", "Uno", "PRELIEVO CRYPTO", "CRO", "-20", "", "", "6");
        riga("2024-08-01 10:00", "VC", "Uno", "VENDITA CRYPTO", "BTC", "-0.01", "EUR", "500", "500");
        riga("2024-09-01 10:00", "SC", "Uno", "SCAMBIO CRYPTO", "ETH", "-0.1", "USDC", "250", "230");
    }

    private static Map<String, String> righe() {
        Map<String, String> m = new TreeMap<>();
        MappaCryptoWallet.forEach((k, v) -> m.put(k, String.join("|", v)));
        return m;
    }

    private static TreeMap<String, BigDecimal> anni() {
        return PerAnno(MappaCryptoWallet.values());
    }

    // ------------------------------------------------------------------------------------------------ voci e valori

    @Test
    void leVociSonoComplete() {
        Set<String> id = new HashSet<>(), nomi = new HashSet<>();
        for (Pagina p : Pagina.values()) {
            for (Voce v : Voci(p)) {
                assertTrue(id.add(v.id()), v.id());
                assertTrue(nomi.add(v.nome()), v.nome());
                assertEquals(v.norma(), v.Scelta(v.norma()).valore(), v.nome() + ": la scelta di norma è fra quelle possibili");
                //la deduzione delle commissioni è l'eccezione: un archivio che c'era già resta com'era (laDeduzioneInUnArchivioCheCeraGia)
                assertEquals(v.id().equals(DeduzioneCommissioni.OPZIONE) ? DeduzioneCommissioni.MAI : v.norma(), Valore(v.id()), v.nome() + ": senza una scelta vale quella di norma");
                assertFalse(v.Cambiata(), v.nome());
                List<String> testi = new ArrayList<>(List.of(v.nome(), v.sotto(), v.spiega()));
                v.scelte().forEach(s -> testi.addAll(List.of(s.nome(), s.sotto(), s.spiega())));
                for (String t : testi) assertFalse(t.contains(";"), t);
                assertTrue(!v.spiega().isEmpty() || v.scelte().stream().noneMatch(s -> s.spiega().isEmpty()), v.nome() + " senza spiegazione");
            }
        }
    }

    /** Le scelte che una fonte contraddice sono queste e basta (decisione dell'utente: il riquadro solo quando è certo), e nessuna è di norma. */
    @Test
    void leScelteContrarieAUnaFonte() {
        Set<String> contrarie = new java.util.TreeSet<>();
        for (Pagina p : Pagina.values())
            for (Voce v : Voci(p))
                for (Scelta s : v.scelte()) {
                    Fonte f = Fonte(v, s.valore());
                    if (f == null) continue;
                    assertFalse(f.testo().contains(";"), f.testo());
                    assertTrue(f.testo().endsWith("."), f.testo());
                    if (!f.contraria()) continue;
                    contrarie.add(v.id() + "=" + s.valore());
                    assertTrue(f.testo().contains("a pagina ") || f.testo().contains("alle pagine "), "senza una pagina da leggere non è certo: " + f.testo());
                    assertFalse(s.valore().equals(v.norma()), v.nome() + ": la scelta di norma non è mai contraria");
                }
        assertEquals(new java.util.TreeSet<>(Set.of(DeduzioneCommissioni.OPZIONE + "=" + DeduzioneCommissioni.SEMPRE, SCAMBI + "=" + SI, SCAMBI_2022 + "=" + NO, Principale_RT_Soglia.OPZIONE + "=" + NO, "PDD_Staking=" + ZERO)), contrarie);
        //di un interruttore l'altra scelta si legge prima di farla
        assertTrue(Fonte(Voce(SCAMBI_2022), SI).testo().startsWith("Spenta non è conforme alla Circolare 30/E."));
        assertTrue(Fonte(Voce("PDD_Staking"), SUBITO).testo().startsWith("A costo zero non è conforme alla Circolare 30/E."));
        assertFalse(Fonte(Voce(DeduzioneCommissioni.OPZIONE), DeduzioneCommissioni.SCAMBI).contraria(), "la circolare non ne parla");
        assertTrue(NON_CONFORME.length() < 35, "il titolo del riquadro sta su una riga");
    }

    /** Un archivio nato prima della scelta resta su «Mai», e la pagina non dice che l'ha cambiata l'utente. Chi sceglie «Mai» invece l'ha cambiata. */
    @Test
    void laDeduzioneInUnArchivioCheCeraGia() {
        Voce v = Voce(DeduzioneCommissioni.OPZIONE);
        assertEquals(DeduzioneCommissioni.FINO_2022, v.norma());
        assertTrue(v.DaPrima());
        assertFalse(v.Cambiata());
        assertEquals("Scelta, mai cambiata", Stato(v, Valore(v.id())));
        long cambiate = Cambiate(Voci(Pagina.CALCOLO));
        DatabaseH2.Pers_Opzioni_Scrivi(v.id(), DeduzioneCommissioni.MAI);
        assertTrue(v.Cambiata());
        assertEquals("Scelta, cambiata da te", Stato(v, Valore(v.id())));
        assertEquals(cambiate + 1, Cambiate(Voci(Pagina.CALCOLO)));
        DatabaseH2.Pers_Opzioni_Scrivi(v.id(), DeduzioneCommissioni.FINO_2022);
        assertFalse(v.Cambiata() || v.DaPrima());
        assertEquals("Scelta, come di norma", Stato(v, Valore(v.id())));
        assertFalse(Voce(SCAMBI).DaPrima());
    }

    @Test
    void iValoriVengonoDalDatabase() {
        DatabaseH2.Pers_Opzioni_Scrivi("PL_CosiderareMovimentiNC", "NO");
        assertEquals(SI, Valore(NON_CLASSIFICATI), "l'opzione salvata dice il contrario della voce");
        //B24: due no vuol dire «non contano», non la prima scelta dell'elenco
        DatabaseH2.Pers_Opzioni_Scrivi("RW_ChiudiRWsuTrasferimento", "NO");
        DatabaseH2.Pers_Opzioni_Scrivi("RW_InizioSuWOriginale", "NO");
        assertEquals(NON_CONTA, Valore(TRASFERIMENTI));
        assertEquals(ORIGINE, Trasferimenti("NO", "SI"));
        assertEquals(CHIUDE, Trasferimenti("SI", "SI"), "il motore guarda prima questa");
        //B25: l'anno del cashback
        assertEquals(2010, AnnoCashback());
        DatabaseH2.Pers_Opzioni_Scrivi("CashBackComeFIAT", "SI");
        DatabaseH2.Pers_Opzioni_Scrivi("CashBackComeFIATAnno", "2024");
        assertEquals(EURO, Valore(CASHBACK));
        assertEquals(2024, AnnoCashback());
        DatabaseH2.Pers_Opzioni_Scrivi("CashBackComeFIAT", "NO");
        DatabaseH2.Pers_Opzioni_Scrivi(CASHBACK, "NO");
        assertEquals(ZERO, Valore(CASHBACK));
        assertEquals("A costo zero, cambiata da te", Stato(Voce(CASHBACK), ZERO));
        assertEquals("Spenta, come di norma", Stato(Voce(SCAMBI), NO));
    }

    @Test
    void leVociCheDipendonoDaUnAltra() {
        Voce derivati = Voce(Principale_RT_Soglia.OPZIONE_CONTO_DERIVATI), costi = Voce(LIFO_COMPLESSIVO), deposito = Voce(Calcoli_RW_Fiat.OPZIONE_SPEZZA_SU_APPORTI);
        assertTrue(Attiva(derivati) && Attiva(costi));
        DatabaseH2.Pers_Opzioni_Scrivi(Principale_RT_Soglia.OPZIONE, "NO");
        DatabaseH2.Pers_Opzioni_Scrivi(MODO_RW, "A");
        assertFalse(Attiva(derivati));
        assertFalse(Attiva(costi));
        assertFalse(Attiva(Voce(TRASFERIMENTI)));
        assertTrue(Attiva(Voce(FIAT)), "la liquidità c'è con tutti i modi");
        assertFalse(Visibile(deposito));
        DatabaseH2.Pers_Opzioni_Scrivi(FIAT, "SI");
        assertTrue(Visibile(deposito) && Attiva(deposito));
        DatabaseH2.Pers_Opzioni_Scrivi(Calcoli_RW_Fiat.OPZIONE_LIQUIDITA_SOLO_MONITORAGGIO, "SI");
        assertFalse(Attiva(deposito));
    }

    @Test
    void ricercaEFiltro() {
        List<Voce> c = Voci(Pagina.CALCOLO), r = Voci(Pagina.RW);
        assertEquals(List.of(Calcoli_PlusvalenzeNew.OPZIONE_INCREMENTALE), Filtra(c, false, "Ricalcolo  INCREMENTALE").stream().map(Voce::id).toList());
        assertTrue(Filtra(r, false, "fiscalmente rilevante").stream().anyMatch(v -> v.id().equals(MODO_RW)), "anche nelle scelte");
        assertTrue(Filtra(c, false, "zzz").isEmpty());
        assertTrue(Filtra(c, true, "").isEmpty());
        DatabaseH2.Pers_Opzioni_Scrivi(PER_GRUPPO, "SI");
        assertEquals(List.of(PER_GRUPPO), Filtra(c, true, "").stream().map(Voce::id).toList());
        assertEquals(1, Cambiate(c));
        //una scelta cambiata ma nascosta non si conta: non si vedrebbe quale
        DatabaseH2.Pers_Opzioni_Scrivi(Calcoli_RW_Fiat.OPZIONE_SPEZZA_SU_APPORTI, "SI");
        assertEquals(0, Cambiate(r));
    }

    // ------------------------------------------------------------------------------------------------ la prova

    /** Se una voce che dice di cambiare le plusvalenze non fosse letta dal motore, o mancasse in {@code Epoca()}, la prova direbbe sempre che non cambia niente. */
    @Test
    void ogniVoceDellePlusvalenzeArrivaAlMotore() {
        //senza scriverla varrebbe «Mai», che è anche una delle scelte da provare
        DatabaseH2.Pers_Opzioni_Scrivi(DeduzioneCommissioni.OPZIONE, DeduzioneCommissioni.DI_NORMA);
        long base = Calcoli_PlusvalenzeNew.EpocaCorrente();
        for (Pagina p : Pagina.values()) {
            for (Voce v : Voci(p)) {
                if (!v.effetto().SiProva()) continue;
                for (Scelta s : v.scelte()) {
                    if (s.valore().equals(v.norma())) continue;
                    assertNotEquals(base, DatabaseH2.ConOpzioni(Database(v.id(), s.valore()), Calcoli_PlusvalenzeNew::EpocaCorrente), v.nome() + ", " + s.nome());
                    assertEquals(s.valore(), DatabaseH2.ConOpzioni(Database(v.id(), s.valore()), () -> Valore(v.id())), v.nome());
                }
            }
        }
        assertEquals(base, Calcoli_PlusvalenzeNew.EpocaCorrente());
    }

    @Test
    void laProvaDiceQuelloCheSuccederebbeENonLasciaTracce() {
        archivio();
        scambioMultiplo();
        scambioSenzaPlusvalenzaConCommissione();
        DatabaseH2.Pers_Opzioni_Scrivi(DeduzioneCommissioni.OPZIONE, DeduzioneCommissioni.DI_NORMA);
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        Map<String, String> inizio = righe();
        TreeMap<String, BigDecimal> adesso = anni();
        long passate = Calcoli_PlusvalenzeNew.Passate();
        for (Pagina p : new Pagina[] {Pagina.CALCOLO, Pagina.PREMI}) {
            for (Voce v : Voci(p)) {
                if (!v.effetto().SiProva()) continue;
                for (Scelta s : v.scelte()) {
                    if (s.valore().equals(v.norma())) continue;
                    String che = v.nome() + ", " + s.nome();
                    TreeMap<String, BigDecimal> prova = Calcoli_PlusvalenzeNew.Prova(Database(v.id(), s.valore()), null, Principale_OpzioniVistaTest::anni);
                    assertEquals(inizio, righe(), che + ": i movimenti sono tornati com'erano");
                    assertEquals(v.norma(), Valore(v.id()), che + ": l'opzione non è stata scritta");
                    assertEquals(passate, Calcoli_PlusvalenzeNew.Passate(), che);
                    //la voce delle posizioni non ha movimenti in questo archivio
                    //e quella sui trasferimenti conta solo se le commissioni si deducono (laSceltaSuiTrasferimenti)
                    if (v.id().equals(DeduzioneCommissioni.OPZIONE_TRASFERIMENTI)) assertEquals(adesso, prova, che + ": da sola non cambia niente");
                    else if (!v.id().equals(PosizioniLiquidita.OPZIONE_COME_CRIPTO)) assertNotEquals(adesso, prova, che + ": non cambia niente");
                    Database(v.id(), s.valore()).forEach(DatabaseH2::Pers_Opzioni_Scrivi);
                    Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
                    assertEquals(prova, anni(), che + ": la prova diceva il vero");
                    Database(v.id(), v.norma()).forEach(DatabaseH2::Pers_Opzioni_Scrivi);
                    Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
                    assertEquals(inizio, righe(), che);
                    passate = Calcoli_PlusvalenzeNew.Passate();
                }
            }
        }
    }

    /** Conta solo se le commissioni si deducono, e la prova la fa con la deduzione scelta in quel momento. */
    @Test
    void laSceltaSuiTrasferimenti() {
        String t = DeduzioneCommissioni.OPZIONE_TRASFERIMENTI;
        riga("2022-02-01 10:00", "AC", "Uno", "ACQUISTO CRYPTO", "EUR", "-1000", "ETH", "1", "1000");
        String[] p = riga("2022-03-01 10:00", "PC", "Uno", "TRASFERIMENTO TRA WALLET", "ETH", "-1", "", "", "1200"), c = riga("2022-03-01 10:00", "CM", "Uno", "COMMISSIONI", "EUR", "-8", "", "", "8"),
                d = riga("2022-03-01 10:05", "DC", "Due", "TRASFERIMENTO TRA WALLET", "", "", "ETH", "1", "1200");
        p[18] = "PTW - Trasferimento tra Wallet di proprietà (no plusvalenza)";
        d[18] = "DTW - Trasferimento tra Wallet di proprietà (no plusvalenza)";
        p[20] = d[0];
        d[20] = p[0];
        p[CommissioniCollegate.CAMPO] = c[CommissioniCollegate.CAMPO] = "t";
        riga("2022-05-01 10:00", "VC", "Due", "VENDITA CRYPTO", "ETH", "-1", "EUR", "1500", "1500");
        assertFalse(Attiva(Voce(t)));
        assertEquals("Nei tuoi movimenti nessuna commissione è collegata a un acquisto, una vendita o uno scambio.\n1 è di un trasferimento: la scelta è qui sotto.",
                CommissioniDedotte(DeduzioneCommissioni.Calcola(MappaCryptoWallet.values(), DeduzioneCommissioni.SEMPRE)));
        DatabaseH2.Pers_Opzioni_Scrivi(DeduzioneCommissioni.OPZIONE, DeduzioneCommissioni.SEMPRE);
        assertTrue(Attiva(Voce(t)));
        assertEquals("Nei tuoi movimenti ce n'è 1, che vale 8,00 €.", CommissioniDeiTrasferimenti(DeduzioneCommissioni.SEMPRE).replace('\u00a0', ' '));
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        assertEquals(0, new BigDecimal("500").compareTo(anni().get("2022")));
        assertEquals(0, new BigDecimal("492").compareTo(Calcoli_PlusvalenzeNew.Prova(Database(t, SI), null, Principale_OpzioniVistaTest::anni).get("2022")));
        assertEquals(NO, Valore(t));
        DatabaseH2.Pers_Opzioni_Scrivi(t, "SI");
        assertEquals("Nei tuoi movimenti se ne deduce 1.", CommissioniDedotte(DeduzioneCommissioni.Calcola(MappaCryptoWallet.values(), DeduzioneCommissioni.SEMPRE)));
        //l'archivio lo dice con la stessa voce della deduzione
        Dichiarazioni.Dichiarazione a = new Dichiarazioni.Dichiarazione();
        a.Fam = Dichiarazioni.Famiglia.RT;
        a.Anno = "2022";
        assertEquals(NON_SCRITTA, Archiviata(t, a));
        a.Opzioni.put(DeduzioneCommissioni.NOME_OPZIONE, "sempre" + DeduzioneCommissioni.COMPRESI_TRASFERIMENTI);
        assertEquals("accesa", Archiviata(t, a));
        assertEquals("sempre", Archiviata(DeduzioneCommissioni.OPZIONE, a));
        a.Opzioni.put(DeduzioneCommissioni.NOME_OPZIONE, "sempre");
        assertEquals("spenta", Archiviata(t, a));
    }

    @Test
    void laProvaDiUnTokenEMoney() {
        archivio();
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        Map<String, String> inizio = righe();
        TreeMap<String, BigDecimal> prova = Calcoli_PlusvalenzeNew.Prova(Map.of(), Map.of("USDC", "2023-01-01"), Principale_OpzioniVistaTest::anni);
        assertTrue(Principale.Mappa_EMoney.isEmpty());
        assertEquals(inizio, righe());
        assertEquals(List.of("2024"), AnniCambiati(List.of(anni(), prova)));
        assertEquals("Non cambiano 2022 e 2023.", AnniUguali(List.of(anni(), prova)));
        Principale.Mappa_EMoney.put("USDC", "2023-01-01");
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        assertEquals(prova, anni());
    }

    @Test
    void unErroreDuranteLaProvaRimetteTutto() {
        archivio();
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        Map<String, String> inizio = righe();
        assertThrows(IllegalStateException.class, () -> Calcoli_PlusvalenzeNew.Prova(Map.of(SCAMBI, "SI"), Map.of("USDC", "2023-01-01"), () -> {
            throw new IllegalStateException("prova");
        }));
        assertEquals(inizio, righe());
        assertTrue(Principale.Mappa_EMoney.isEmpty());
        assertEquals(NO, Valore(SCAMBI));
    }

    @Test
    void leOpzioniInProvaValgonoSoloNelloStessoThread() throws Exception {
        String[] altrove = new String[1];
        DatabaseH2.ConOpzioni(Map.of(MODO_RW, "A"), () -> {
            assertEquals("A", Valore(MODO_RW));
            assertEquals("B", DatabaseH2.ConOpzioni(Map.of(MODO_RW, "B"), () -> Valore(MODO_RW)), "una prova dentro l'altra");
            assertEquals("A", Valore(MODO_RW));
            Thread t = new Thread(() -> altrove[0] = Valore(MODO_RW));
            t.start();
            try {
                t.join();
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
            return null;
        });
        assertEquals("C", altrove[0]);
        assertEquals("C", Valore(MODO_RW));
    }

    // ------------------------------------------------------------------------------------------------ i quattro modi del W/RW

    @Test
    void iQuattroModiDelWRW() throws Exception {
        riga("2024-02-01 10:00", "AC", "Uno", "ACQUISTO CRYPTO", "EUR", "-1000", "BTC", "0.02", "1000");
        riga("2025-04-01 10:00", "SC", "Uno", "SCAMBIO CRYPTO", "BTC", "-0.01", "ETH", "0.3", "700");
        riga("2025-07-01 10:00", "SC", "Uno", "SCAMBIO CRYPTO", "ETH", "-0.2", "USDC", "600", "550");
        riga("2025-10-01 10:00", "VC", "Uno", "VENDITA CRYPTO", "ETH", "-0.05", "EUR", "160", "160");
        Principale.Mappa_EMoney.put("USDC", "2023-01-01");
        for (Object[] p : new Object[][] {{"BTC", 60000, 75000}, {"ETH", 2200, 3000}, {"USDC", 0.95, 0.85}})
            for (int i = 0; i < 2; i++) DatabaseH2.InserisciPrezzoPresonalizzato(FunzioniDate.ConvertiDatainLongSecondo((2025 + i) + "-01-01 00:00:00"), "Personalizzato", (String) p[0], p[i + 1].toString(), "", "", "TUTTI", 0);
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        List<String[]> finta = List.<String[]>of(new String[] {"quello che la scheda sta mostrando"});
        Principale.Mappa_RW_ListeXGruppoWallet.clear();
        Principale.Mappa_RW_ListeXGruppoWallet.put("Wallet 09", finta);
        try {
            List<Principale_ConfrontoRw.Modo> m = Principale_ConfrontoRw.Calcola("2025", null);
            assertEquals(List.of("A", "B", "C", "D"), m.stream().map(Principale_ConfrontoRw.Modo::lettera).toList());
            assertEquals(0, new BigDecimal("1200").compareTo(m.get(0).iniziale()), "0,02 BTC al 1° gennaio");
            //0,01 BTC, 0,05 ETH e 600 USDC al 31 dicembre
            assertEquals(0, new BigDecimal("1410").compareTo(m.get(0).finale()), m.get(0).finale().toPlainString());
            assertEquals(4, m.stream().map(x -> x.iniziale() + "/" + x.finale() + "/" + x.bollo()).distinct().count(), m.toString());
            assertTrue(m.stream().allMatch(x -> x.errori() == 0 && x.righi() == 1 && x.bollo().signum() > 0), m.toString());
            assertEquals("C", Valore(MODO_RW), "la scelta non cambia");
            assertEquals(Map.of("Wallet 09", finta), new HashMap<>(Principale.Mappa_RW_ListeXGruppoWallet), "il quadro a video resta quello");
        } finally {
            Principale.Mappa_RW_ListeXGruppoWallet.clear();
        }
    }

    // ------------------------------------------------------------------------------------------------ premi, testi, archivio

    @Test
    void iPremiDellArchivio() {
        archivio();
        riga("2025-01-01 10:00", "RW", "Uno", "CASHBACK", "CRO", "-10", "", "", "1.50");
        String[] a = riga("2025-02-01 10:00", "DC", "Uno", "CASHBACK", "", "", "CRO", "10", "2");
        a[18] = "DAI - Cashback";
        Map<String, Premi> p = Premi(MappaCryptoWallet.values());
        assertEquals(2, p.get(CASHBACK).quanti(), "quello restituito non è un premio ricevuto");
        assertEquals(0, new BigDecimal("14.50").compareTo(p.get(CASHBACK).valore()));
        assertEquals("2025-02-01 10:00", p.get(CASHBACK).ultimo()[1]);
        assertEquals("2 movimenti, 14,50 € in tutto", TestoPremi(p.get(CASHBACK), ""));
        assertEquals("Nessuno nei tuoi movimenti, altro", TestoPremi(null, "altro"));
        assertEquals(1, p.get("PDD_Interessi").quanti());
    }

    @Test
    void iTestiDopoUnaScelta() {
        TreeMap<String, BigDecimal> a = new TreeMap<>(java.util.Comparator.reverseOrder());
        for (int i = 2018; i <= 2026; i++) a.put("" + i, BigDecimal.TEN);
        TreeMap<String, BigDecimal> b = new TreeMap<>(a);
        assertEquals("Con i tuoi movimenti non cambia nessun anno.", Differenza(a, b));
        assertEquals("Non cambia nessun anno.", AnniUguali(List.of(a, b)));
        b.put("2026", new BigDecimal("1234.5"));
        assertEquals("Plusvalenza 2026: prima 10,00 €, adesso 1.234,50 €.", Differenza(a, b));
        assertEquals("Dal 2018 al 2025 non cambia niente.", AnniUguali(List.of(a, b)));
        b.put("2025", BigDecimal.ONE);
        assertTrue(Differenza(a, b).endsWith(" Cambia anche il 2025."));
        b.put("2020", BigDecimal.ONE);
        assertTrue(Differenza(a, b).endsWith(" Cambiano anche altri 2 anni."));
        assertTrue(Successo(Voce(SCAMBI), a, b, true).contains("quando premi"), "con il ricalcolo a richiesta i numeri sono ancora quelli di prima");
        assertEquals("I numeri non cambiano.", Successo(Voce(MANUALE), a, b, false));
    }

    private static Dichiarazioni.Dichiarazione presentata(Famiglia f, String anno, String versione, String... opzioni) {
        Dichiarazioni.Dichiarazione d = new Dichiarazioni.Dichiarazione();
        d.Fam = f;
        d.Anno = anno;
        d.Versione = versione;
        d.Definitiva = true;
        for (int i = 0; i < opzioni.length; i += 2) d.Opzioni.put(opzioni[i], opzioni[i + 1]);
        return d;
    }

    @Test
    void leDichiarazioniPresentate() {
        String reward = "Reward fiscalmente rilevanti", fiat = Dichiarazioni.OPZIONE_CASHBACK_FIAT, sposta = Dichiarazioni.OPZIONE_TRASFERIMENTI;
        List<Dichiarazioni.Dichiarazione> l = new ArrayList<>(List.of(presentata(Famiglia.RT, "2024", "1.0.68", "LiFo", "per gruppo wallet", reward, "Cashback, Earn", fiat, "No"),
                presentata(Famiglia.RW, "2024", "1.0.68", "LiFo", "per gruppo wallet", reward, "Cashback, Earn", fiat, "No", sposta, Dichiarazioni.TRASFERIMENTI_CHIUDONO, "Metodo", Dichiarazioni.METODO_RW_SOLO_VALORI_INIZIO_FINE),
                presentata(Famiglia.RW, "2023", "1.0.67", reward, "nessuna", fiat, "dal 2010", sposta, Dichiarazioni.TRASFERIMENTI_CHIUDONO, "Metodo", "Media ponderata, periodo chiuso da ogni scambio")));
        Dichiarazioni.Dichiarazione bozza = presentata(Famiglia.RT, "2025", "1.0.68", "LiFo", "sulla totalità dei wallet");
        bozza.Definitiva = false;
        l.add(bozza);
        assertEquals(List.of("2024, T/RT: accesa"), Presentate(PER_GRUPPO, l), "nel W/RW la stessa parola è un'altra opzione, le bozze non contano");
        assertEquals(List.of("2024, W/RW: spenta", "2023, W/RW: " + NON_SCRITTA), Presentate(LIFO_COMPLESSIVO, l));
        assertEquals(List.of("2024, T/RT e W/RW: conta subito", "2023, W/RW: come euro da sempre*"), Presentate(CASHBACK, l));
        assertEquals(List.of("2024, T/RT e W/RW: a costo zero", "2023, W/RW: a costo zero"), Presentate("PDD_Staking", l));
        assertEquals(List.of("2024, W/RW: modo A", "2023, W/RW: modo D"), Presentate(MODO_RW, l));
        assertEquals(List.of("2024, W/RW: chiudono il rigo", "2023, W/RW: chiudono il rigo*"), Presentate(TRASFERIMENTI, l), "l'asterisco solo per le versioni che potevano sbagliare");
        assertEquals(List.of("2024, T/RT: " + NON_SCRITTA), Presentate(COMMISSIONI, l));
        assertTrue(Presentate(MANUALE, l).isEmpty());
    }
}
