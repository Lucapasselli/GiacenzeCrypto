package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.ImportazioneGenerica.ConfigurazioneImport;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Le pool del Liquid Swap di Binance nel CSV ({@code config/import/Binance CSV.json} dalla 1.022): "Liquid Swap Add/Sell" è il
 * versamento, "Liquidity Farming Remove" il ritiro. Fino alla 1.021 erano causali sconosciute e le righe si scartavano. Le pool sono
 * interne a Binance, senza token di ricevuta: le monete vanno sul sotto-wallet "Liquid Swap" come trasferimenti interni e tornano su
 * "Principale" al ritiro (walletSpecularePerCausale). Qui, senza i passaggi di fine importazione, la differenza fra versato e
 * ritirato resta sul sotto-wallet: lo scambio della pool che la chiude è in {@link PoolInterneTest}. Righe inventate, nessun dato
 * reale.
 *
 * <p>Layout: {@code User_ID,UTC_Time,Account,Operation,Coin,Change,Remark}, colonne 7 e 8 vuote (le usano le regole) e
 * [9] = controvalore sintetico (evita la ricerca dei prezzi in rete).</p>
 */
class ImportazioneGenericaBinanceLiquidSwapTest {

    private static final String SOTTOWALLET = "Liquid Swap";
    private static final String VERSAMENTO = "Liquid Swap Add/Sell";
    private static final String RITIRO = "Liquidity Farming Remove";

    @TempDir
    static Path tempDir;

    @BeforeAll
    static void apreDatabaseTemporaneo() {
        VarStatiche.setWorkingDirectory(tempDir.toString() + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase(), "Impossibile creare il database H2 temporaneo per i test");
    }

    @AfterAll
    static void chiudeDatabase() throws Exception {
        Principale.MappaCryptoWallet.clear();
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @BeforeEach
    void svuota() {
        Principale.MappaCryptoWallet.clear();
    }

    private static String riga(String time, String operation, String coin, String change) {
        return "1," + time + ",Spot," + operation + "," + coin + "," + change + ",,,,1.00";
    }

    /** Due pool, DOT/BUSD e DOT/USDT, con versamenti nello stesso secondo, e il ritiro da entrambe, più un deposito normale. */
    private static final List<String> FILE = List.of(
            riga("2022-03-01 09:00:00", "Deposit", "DOT", "20"),
            riga("2022-03-01 10:00:00", VERSAMENTO, "BUSD", "-100"),
            riga("2022-03-01 10:00:00", VERSAMENTO, "DOT", "-10"),
            riga("2022-03-01 11:00:00", VERSAMENTO, "USDT", "-50"),
            riga("2022-03-01 11:00:00", VERSAMENTO, "DOT", "-5"),
            riga("2022-03-02 10:00:00", RITIRO, "BUSD", "99"),
            riga("2022-03-02 10:00:00", RITIRO, "DOT", "10.1"),
            riga("2022-03-02 10:00:30", RITIRO, "USDT", "50.5"),
            riga("2022-03-02 10:00:30", RITIRO, "DOT", "4.95"));

    /**
     * Lettura del file (regole di riga comprese), somma per giorno, consolidamento e scrittura in archivio, come l'import vero.
     * @param ritocco modifica alla configurazione caricata prima della lettura ({@code null} per nessuna)
     * @return i movimenti aggiunti all'archivio
     */
    private static int importa(Consumer<ConfigurazioneImport> ritocco) throws Exception {
        Path f = Files.createTempFile(tempDir, "binance", ".csv");
        List<String> testo = new ArrayList<>();
        testo.add("User_ID,UTC_Time,Account,Operation,Coin,Change,Remark,Appoggio1,Appoggio2,Valore");
        testo.addAll(FILE);
        Files.write(f, testo, StandardCharsets.UTF_8);
        ConfigurazioneImport c = ConfigurazioneImport.carica("config/import/Binance CSV.json");
        c.colonnaValoreEuro = 9;
        if (ritocco != null) ritocco.accept(c);
        Importazioni.AzzeraContatori();
        Importazioni.AzzeraSconosciuti();
        List<String[]> lette = ImportazioneGenerica.leggiCSV(f.toString(), c);
        lette = ImportazioneGenerica.scartaAnnullamenti(lette, c);
        lette = ImportazioneGenerica.consolidaCausaliPerGiorno(lette, c);
        List<String[]> movs = new ArrayList<>();
        for (List<String[]> g : ImportazioneGenerica.raggruppaRighe(lette, c)) {
            movs.addAll(ImportazioneGenerica.consolidaGruppo(g, c, new ArrayList<>()));
        }
        if (ritocco == null) {
            assertEquals(0, Importazioni.TrasazioniSconosciute, () -> "righe scartate: " + Importazioni.Sconosciuti());
        }
        return Importazioni.ScriviListaSuMappaCrypto(movs, false, 0)[0];
    }

    private static String categoria(String[] m) {
        return m[0].substring(m[0].lastIndexOf('_') + 1);
    }

    /** Saldo per "wallet moneta" dalle quantità in uscita ([10]) e in entrata ([13]). */
    private static Map<String, BigDecimal> saldi() {
        Map<String, BigDecimal> s = new TreeMap<>();
        for (String[] m : Principale.MappaCryptoWallet.values()) {
            if (!m[8].isBlank() && !m[10].isBlank()) s.merge(m[4] + " " + m[8], new BigDecimal(m[10]), BigDecimal::add);
            if (!m[11].isBlank() && !m[13].isBlank()) s.merge(m[4] + " " + m[11], new BigDecimal(m[13]), BigDecimal::add);
        }
        return s;
    }

    private static void assertSaldo(Map<String, BigDecimal> s, String chiave, String atteso) {
        assertEquals(0, new BigDecimal(atteso).compareTo(s.getOrDefault(chiave, BigDecimal.ZERO)), () -> chiave + " in " + s);
    }

    @Test
    void versamentoERitiroSonoTrasferimentiInterniColComparto() throws Exception {
        assertEquals(17, importa(null), "un deposito più due gambe per ciascuna delle 8 righe della pool");
        List<String[]> pool = Principale.MappaCryptoWallet.values().stream()
                .filter(m -> VERSAMENTO.equals(m[7]) || RITIRO.equals(m[7])).toList();
        assertEquals(16, pool.size());
        for (String[] m : pool) {
            assertEquals("TI", categoria(m), m[0]);
            assertEquals("", m[18], "un trasferimento interno non si classifica: " + m[0]);
            assertFalse(Derivati.isDerivato(m), m[0]);
            assertEquals("Binance", m[3], "il sotto-wallet resta sullo stesso exchange, quindi nello stesso gruppo: " + m[0]);
        }
        //Versamento: esce da Principale ed entra nel comparto; ritiro: il contrario
        for (String[] m : pool) {
            boolean uscita = !m[10].isBlank();
            boolean daPrincipale = "Principale".equals(m[4]);
            assertEquals(VERSAMENTO.equals(m[7]) == daPrincipale, uscita, m[0] + " " + m[4]);
            if (!daPrincipale) assertEquals(SOTTOWALLET, m[4]);
        }
        Map<String, BigDecimal> s = saldi();
        //Principale ha il saldo vero: deposito, meno il versato, più il ritirato
        assertSaldo(s, "Principale DOT", "20.05");
        assertSaldo(s, "Principale BUSD", "-1");
        assertSaldo(s, "Principale USDT", "0.5");
        //Sul comparto resta lo scambio implicito della pool: 1 BUSD dato, 0,05 DOT e 0,5 USDT ricevuti
        assertSaldo(s, SOTTOWALLET + " DOT", "-0.05");
        assertSaldo(s, SOTTOWALLET + " BUSD", "1");
        assertSaldo(s, SOTTOWALLET + " USDT", "-0.5");
        //Le giacenze negative si controllano per sotto-wallet: le due negative del comparto compaiono fra gli errori, la positiva no
        List<String> negative = Funzioni.ControllaSaldiNegativi();
        assertTrue(negative.contains("Binance;" + SOTTOWALLET + ";DOT"), negative::toString);
        assertTrue(negative.contains("Binance;" + SOTTOWALLET + ";USDT"), negative::toString);
        assertFalse(negative.contains("Binance;" + SOTTOWALLET + ";BUSD"), negative::toString);
    }

    @Test
    void reimportareIlFileDopoLaVecchiaConfigurazioneAggiungeSoloLeRigheDellaPool() throws Exception {
        //Prima importazione come fino alla 1.021: le due causali non c'erano e le righe si scartavano
        int prima = importa(c -> {
            c.mappaCausali.remove(VERSAMENTO);
            c.mappaCausali.remove(RITIRO);
            c.walletSpecularePerCausale.clear();
        });
        assertEquals(1, prima);
        assertEquals(8, Importazioni.TrasazioniSconosciute);
        //Stesso file con la configurazione nuova: il deposito c'è già, entrano solo le righe della pool con le loro gambe
        assertEquals(16, importa(null));
        assertEquals(17, Principale.MappaCryptoWallet.size());
        //Una terza volta non aggiunge niente
        assertEquals(0, importa(null));
        assertEquals(17, Principale.MappaCryptoWallet.size());
    }
}
