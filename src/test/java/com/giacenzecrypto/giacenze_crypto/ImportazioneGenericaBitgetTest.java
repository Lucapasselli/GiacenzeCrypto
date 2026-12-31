package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.ImportazioneGenerica.ConfigurazioneImport;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Caratterizza le causali di {@code config/import/Bitget CSV.json} (export "spot transactions").
 * Righe sintetiche, nessun dato reale.
 *
 * <p>Punti fissati:</p>
 * <ul>
 *   <li>'LaunchX expense' + 'LaunchX income' nello stesso secondo sono un solo scambio (il BGB e' il
 *       prezzo del token), non un premio con il BGB che resta in giacenza;</li>
 *   <li>'Automatic deposit'/'Automatic withdrawal' (e 'Opening of trading bot position') sono il giro
 *       fondi con un bot, i cui scambi non sono ne' nell'export ne' nell'API: depositi e prelievi da
 *       classificare, uno per riga, anche quando USDT e BGB rientrano nello stesso secondo.</li>
 * </ul>
 */
class ImportazioneGenericaBitgetTest {

    @TempDir
    static Path tempDir;

    @BeforeAll
    static void apreDatabaseTemporaneo() {
        VarStatiche.setWorkingDirectory(tempDir.toString() + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase(),
                "Impossibile creare il database H2 temporaneo per i test");
        Funzioni.ReteDisabilitataPerTest = true;
        System.setProperty("prezzi.servizio.abilitato", "false");
    }

    @AfterAll
    static void chiudeDatabase() throws Exception {
        Funzioni.ReteDisabilitataPerTest = false;
        System.clearProperty("prezzi.servizio.abilitato");
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    /** Colonna controvalore sintetica in coda alla riga: niente ricerca prezzi in rete. */
    private static ConfigurazioneImport bitget() throws Exception {
        ConfigurazioneImport c = ConfigurazioneImport.carica("config/import/Bitget CSV.json");
        c.colonnaValoreEuro = 7;
        return c;
    }

    /** {@code order,Date,Coin,Type,Amount,Fee,Available} + [7]=controvalore sintetico */
    private static String[] riga(String order, String date, String coin, String type, String amount) {
        return new String[]{order, date, coin, type, amount, "0", "0", "5.00"};
    }

    /** Stessa sequenza dell'import vero: annullamenti, somma per giorno, raggruppamento, consolidamento. */
    private static List<String[]> importa(List<String[]> righe, ConfigurazioneImport c) {
        List<String[]> movs = new ArrayList<>();
        righe = ImportazioneGenerica.scartaAnnullamenti(righe, c);
        righe = ImportazioneGenerica.consolidaCausaliPerGiorno(righe, c);
        for (List<String[]> g : ImportazioneGenerica.raggruppaRighe(righe, c)) {
            movs.addAll(ImportazioneGenerica.consolidaGruppo(g, c, new ArrayList<>()));
        }
        return movs;
    }

    private static String categoria(String[] m) {
        return m[0].substring(m[0].lastIndexOf('_') + 1);
    }

    @Test
    void launchX_expensePiuIncome_unoScambio() throws Exception {
        List<String[]> righe = new ArrayList<>();
        righe.add(riga("2", "2025-01-12 03:00:00", "J", "LaunchX income", "10"));
        righe.add(riga("1", "2025-01-12 03:00:00", "BGB", "LaunchX expense", "-0.66"));

        Importazioni.AzzeraContatori();
        List<String[]> movs = importa(righe, bitget());
        assertEquals(0, Importazioni.TrasazioniSconosciute);
        assertEquals(1, movs.size(), "impegno e token ricevuto sono lo stesso scambio");
        String[] m = movs.get(0);
        assertEquals("SC", categoria(m));
        assertEquals("BGB", m[8]);
        assertEquals(0, new BigDecimal(m[10]).compareTo(new BigDecimal("-0.66")),
                "il BGB impegnato esce dalla giacenza");
        assertEquals("J", m[11]);
        assertEquals(0, new BigDecimal(m[13]).compareTo(new BigDecimal("10")));
    }

    @Test
    void automaticWithdrawal_prelievoDaClassificare() throws Exception {
        List<String[]> righe = new ArrayList<>();
        righe.add(riga("13", "2025-03-10 10:00:00", "USDT", "Automatic withdrawal", "-50"));

        Importazioni.AzzeraContatori();
        List<String[]> movs = importa(righe, bitget());
        assertEquals(0, Importazioni.TrasazioniSconosciute, "non scartate come causale sconosciuta");
        assertEquals(1, movs.size());
        String[] m = movs.get(0);
        assertEquals("PC", categoria(m));
        assertEquals("Principale", m[4]);
        assertEquals("USDT", m[8]);
        assertEquals(0, new BigDecimal(m[10]).compareTo(new BigDecimal("-50")));
    }

    @Test
    void automaticDeposit_usdtEBgbNelloStessoSecondo_dueDepositiDaClassificare() throws Exception {
        List<String[]> righe = new ArrayList<>();
        righe.add(riga("12", "2025-03-12 11:00:00", "BGB", "Automatic deposit", "4"));
        righe.add(riga("11", "2025-03-12 11:00:00", "USDT", "Automatic deposit", "40"));

        Importazioni.AzzeraContatori();
        List<String[]> movs = importa(righe, bitget());
        assertEquals(0, Importazioni.TrasazioniSconosciute);
        assertEquals(2, movs.size(), "un deposito per moneta, nessuno scambio fra USDT e BGB");
        for (String[] m : movs) {
            assertEquals("DC", categoria(m), m[0]);
            assertEquals("", m[8], "nessuna moneta ceduta: " + m[0]);
        }
    }

    @Test
    void openingOfTradingBotPosition_comeAutomaticWithdrawal() throws Exception {
        List<String[]> righe = new ArrayList<>();
        righe.add(riga("20", "2025-03-10 10:00:00", "USDT", "Opening of trading bot position", "-50"));

        List<String[]> movs = importa(righe, bitget());
        assertEquals(1, movs.size());
        assertEquals("PC", categoria(movs.get(0)),
                "l'API chiama 'Automatic withdrawal' le stesse righe: CSV e API devono dare la stessa forma");
    }

    /** Il nome nuovo di 'Deposit credited': un deposito in euro, non una causale sconosciuta. */
    @Test
    void fiatBalanceIncreaseFromDeposit_depositoFiatComeDepositCredited() throws Exception {
        for (String causale : new String[]{"Deposit credited", "Fiat balance increase from deposit"}) {
            List<String[]> righe = new ArrayList<>();
            righe.add(riga("50", "2026-02-10 09:15:00", "EUR", causale, "250"));

            Importazioni.AzzeraContatori();
            List<String[]> movs = importa(righe, bitget());
            assertEquals(0, Importazioni.TrasazioniSconosciute, causale);
            assertEquals(1, movs.size(), causale);
            String[] m = movs.get(0);
            assertEquals("DF", categoria(m), causale);
            assertEquals("EUR", m[11], causale);
            assertEquals("FIAT", m[12], causale);
            assertEquals(0, new BigDecimal(m[13]).compareTo(new BigDecimal("250")), causale);
        }
    }

    /** Riga con importo 0 e la fee (negativa, come nell'export) nella sua colonna. */
    private static String[] rigaFee(String order, String date, String coin, String type, String fee) {
        return new String[]{order, date, coin, type, "0", fee, "0", "5.00"};
    }

    @Test
    void transactionFeeDeduct_commissioneInBgb_nonPiuScartata() throws Exception {
        List<String[]> righe = new ArrayList<>();
        righe.add(rigaFee("30", "2025-03-11 07:40:33", "BGB", "Transaction fee deduct", "-0.25"));

        Importazioni.AzzeraContatori();
        List<String[]> movs = importa(righe, bitget());
        assertEquals(0, Importazioni.TrasazioniSconosciute, "non scartata come causale sconosciuta");
        assertEquals(1, movs.size(), "solo la commissione, nessun movimento a importo zero");
        String[] m = movs.get(0);
        assertEquals("CM", categoria(m));
        assertEquals("BGB", m[8]);
        assertEquals(0, new BigDecimal(m[10]).compareTo(new BigDecimal("-0.25")),
                "il BGB esce dalla giacenza della sola fee");
    }

    @Test
    void transactionFeeDeduct_nelloStessoSecondoDiUnoScambio_restaUnaCommissione() throws Exception {
        List<String[]> righe = new ArrayList<>();
        righe.add(riga("41", "2025-03-11 07:40:33", "ETH", "Buy", "0.5"));
        righe.add(riga("40", "2025-03-11 07:40:33", "USDT", "Sell", "-1000"));
        righe.add(rigaFee("42", "2025-03-11 07:40:33", "BGB", "Transaction fee deduct", "-0.25"));

        Importazioni.AzzeraContatori();
        List<String[]> movs = importa(righe, bitget());
        assertEquals(0, Importazioni.TrasazioniSconosciute);
        int commissioni = 0;
        BigDecimal bgb = BigDecimal.ZERO;
        for (String[] m : movs) {
            if ("CM".equals(categoria(m))) {
                commissioni++;
                assertEquals("BGB", m[8]);
                bgb = bgb.add(new BigDecimal(m[10]));
            }
        }
        assertEquals(1, commissioni);
        assertEquals(0, bgb.compareTo(new BigDecimal("-0.25")));
        assertEquals(1, movs.stream().filter(m -> "SC".equals(categoria(m))).count(),
                "lo scambio resta uno, la fee non lo altera");
    }
}
