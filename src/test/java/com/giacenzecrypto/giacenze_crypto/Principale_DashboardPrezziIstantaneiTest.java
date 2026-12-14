package com.giacenzecrypto.giacenze_crypto;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collection;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Il valore dell'anno in corso nella Dashboard ({@link Principale_Dashboard#CalcolaValore}) con i prezzi di adesso
 * ({@link PrezziIstantanei}): giacenze fino a oggi e non a ieri, prezzo di adesso sulla fine e storico (qui nessuno) sul resto, prezzo personalizzato che
 * vince, ripiego senza rete, e un anno chiuso che non cambia. Fonti, orologio e rete iniettati: nessun accesso al mondo.
 */
class Principale_DashboardPrezziIstantaneiTest {

    @TempDir
    static Path tempDir;

    private static final LocalDate OGGI = LocalDate.of(2026, 12, 12);
    private static int progressivo = 0;
    private boolean binanceRotto;

    @BeforeAll
    static void apre() {
        VarStatiche.setWorkingDirectory(tempDir.toString() + "/");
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
    void prepara() throws Exception {
        Principale.MappaCryptoWallet.clear();
        Principale.Mappa_RW_ListeXGruppoWallet.clear();
        DatabaseH2.Mappa_Wallet_Gruppo.clear();
        try (Statement st = DatabaseH2.connectionPersonale.createStatement()) {
            st.execute("DELETE FROM WALLETGRUPPO");
        }
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        progressivo = 0;
        binanceRotto = false;
        PrezziIstantanei.Invalida();
        PrezziIstantanei.orologio = () -> FunzioniDate.ConvertiDatainLongMinuto("2026-12-12 15:30");
        PrezziIstantanei.inElencoCoinGecko = t -> false;
        PrezziIstantanei.fonti = new PrezziIstantanei.Fonti() {
            @Override
            public Map<String, BigDecimal> Binance() throws IOException {
                if (binanceRotto) throw new IOException("giu'");
                return Map.of("EURUSDT", new BigDecimal("1.25"), "BTCEUR", new BigDecimal("40000"));
            }

            @Override
            public Map<String, PrezziIstantanei.Quota> DefiLlama(Collection<String> chiavi) {
                return Map.of();
            }
        };
    }

    @AfterEach
    void ripristina() throws Exception {
        PrezziIstantanei.Invalida();
        PrezziIstantanei.fonti = new PrezziIstantanei.FontiRete();
        PrezziIstantanei.orologio = System::currentTimeMillis;
        PrezziIstantanei.inElencoCoinGecko = t -> PrezziDefiLlama.InElencoCoinGecko(t[0], t[1]);
        Principale.MappaCryptoWallet.clear();
        DatabaseH2.connectionPrezzi.createStatement().executeUpdate("DELETE FROM PrezziNew");
        DatabaseH2.connectionPersonale.createStatement().executeUpdate("DELETE FROM PrezziNew");
    }

    /** Un acquisto di 2 BTC con euro, alla data data: il portafoglio ha 2 BTC. */
    private static void acquisto(String data, String qtaBtc, String valore) {
        String id = data.replace("-", "").replace(":", "").replace(" ", "") + "_TEST_" + String.format("%03d", ++progressivo) + "_001_AC";
        String[] m = new String[Importazioni.ColonneTabella];
        Arrays.fill(m, "");
        m[0] = id;
        m[1] = data;
        m[3] = "Kraken";
        m[11] = "BTC";
        m[12] = "Crypto";
        m[13] = qtaBtc;
        m[15] = valore;
        Principale.MappaCryptoWallet.put(id, m);
    }

    @Test
    void l_annoInCorsoSiValutaAdessoAPrezziDiAdesso() {
        acquisto("2026-03-01 10:00", "2", "50000");
        //Un secondo acquisto di oggi: con i prezzi di ieri non si vedrebbe
        acquisto("2026-12-12 09:00", "1", "30000");
        Principale_Dashboard.ValoreAnno v = Principale_Dashboard.CalcolaValore(2026, OGGI);
        assertEquals("2026-12-12", v.fineAl(), "con i prezzi di adesso la finestra arriva a oggi");
        assertTrue(v.ConPrezziDiAdesso());
        assertEquals(0, new BigDecimal("120000").compareTo(v.fine()), "3 BTC a 40.000 euro");
        assertEquals(0, v.daCache());
        assertEquals(0, v.senzaPrezzo());
        assertNotNull(v.composizione());
        assertEquals(0, v.composizione().Totale().compareTo(v.fine()), "la torta somma al riquadro");
    }

    @Test
    void ilPrezzoPersonalizzatoDiOggiVinceSuLloSpot() throws Exception {
        acquisto("2026-03-01 10:00", "2", "50000");
        long marcatore = FunzioniDate.ConvertiDatainLongMinuto("2026-12-12 00:00");
        assertTrue(DatabaseH2.InserisciPrezzoPresonalizzato(marcatore, "Personalizzato (TUTTI)", "BTC", "10", "", "", "TUTTI", marcatore));
        Principale_Dashboard.ValoreAnno v = Principale_Dashboard.CalcolaValore(2026, OGGI);
        assertTrue(v.ConPrezziDiAdesso());
        assertEquals(0, new BigDecimal("20").compareTo(v.fine()), "2 BTC al prezzo messo a mano, non a quello di Binance");
    }

    @Test
    void senzaIPrezziDiAdessoTuttoResta_comeEra() {
        acquisto("2026-03-01 10:00", "2", "50000");
        binanceRotto = true;
        Principale_Dashboard.ValoreAnno v = Principale_Dashboard.CalcolaValore(2026, OGGI);
        assertEquals("2026-12-11", v.fineAl(), "senza prezzi di adesso la finestra resta fino a ieri");
        assertFalse(v.ConPrezziDiAdesso());
        assertEquals(0L, v.prezziIstante());
        assertEquals(1, v.senzaPrezzo(), "il BTC non ha un prezzo nel programma e la scheda lo dice");
    }

    @Test
    void unAnnoChiusoNonUsaMaiLoSpot() {
        acquisto("2025-03-01 10:00", "2", "50000");
        Principale_Dashboard.ValoreAnno v = Principale_Dashboard.CalcolaValore(2025, OGGI);
        assertEquals("2025-12-31", v.fineAl());
        assertFalse(v.ConPrezziDiAdesso());
        assertEquals(0, PrezziIstantanei.Corrente() == null ? 0 : 1, "per un anno chiuso non si scarica niente");
    }

    @Test
    void conIlFlagSpentoLoSpotNonSiUsaNemmenoPerLAnnoInCorso() {
        acquisto("2026-03-01 10:00", "2", "50000");
        Principale_Dashboard.ValoreAnno v = Principale_Dashboard.CalcolaValore(2026, OGGI, false);
        assertFalse(v.ConPrezziDiAdesso());
        assertEquals("2026-12-11", v.fineAl());
    }
}
