package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.ImportazioneGenerica.ConfigurazioneImport;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * "MiCA Winddown Fee Debit" nel CSV delle transazioni di Binance ({@code config/import/Binance CSV.json} dalla 1.024): è un
 * addebito di commissione sul conto Spot durante la chiusura del servizio ai clienti UE. Fino alla 1.023 era una causale
 * sconosciuta e la riga si scartava. Righe inventate, nessun dato reale.
 *
 * <p>Layout come {@link ImportazioneGenericaBinanceLiquidSwapTest}: colonne 7 e 8 vuote, [9] = controvalore sintetico.</p>
 */
class ImportazioneGenericaBinanceMicaWinddownTest {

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

    /** Il secondo nome è quello dell'esportazione in Excel del 31/12/2026, per la stessa riga ({@code Binance CSV.json} dalla 1.025). */
    @ParameterizedTest
    @ValueSource(strings = {"MiCA Winddown Fee Debit", "Pay - MiCA Winddown Fee Debit"})
    void laCommissioneDiChiusuraNonESconosciutaERiduceLaGiacenza(String causale) throws Exception {
        Path f = Files.createTempFile(tempDir, "binance", ".csv");
        List<String> testo = List.of("User_ID,UTC_Time,Account,Operation,Coin,Change,Remark,Appoggio1,Appoggio2,Valore",
                riga("2026-11-20 09:00:00", "Deposit", "USDC", "10"),
                riga("2026-12-03 07:00:00", causale, "USDC", "-2.5"));
        Files.write(f, testo, StandardCharsets.UTF_8);
        ConfigurazioneImport c = ConfigurazioneImport.carica("config/import/Binance CSV.json");
        c.colonnaValoreEuro = 9;
        Importazioni.AzzeraContatori();
        Importazioni.AzzeraSconosciuti();
        List<String[]> lette = ImportazioneGenerica.leggiCSV(f.toString(), c);
        lette = ImportazioneGenerica.scartaAnnullamenti(lette, c);
        lette = ImportazioneGenerica.consolidaCausaliPerGiorno(lette, c);
        List<String[]> movs = new ArrayList<>();
        for (List<String[]> g : ImportazioneGenerica.raggruppaRighe(lette, c)) {
            movs.addAll(ImportazioneGenerica.consolidaGruppo(g, c, new ArrayList<>()));
        }
        assertEquals(0, Importazioni.TrasazioniSconosciute, () -> "righe scartate: " + Importazioni.Sconosciuti());
        assertEquals(2, Importazioni.ScriviListaSuMappaCrypto(movs, false, 0)[0]);

        String[] fee = Principale.MappaCryptoWallet.values().stream()
                .filter(m -> causale.equals(m[7])).findFirst().orElseThrow();
        assertEquals("CM", fee[0].substring(fee[0].lastIndexOf('_') + 1), "è una commissione: " + fee[0]);
        assertEquals("USDC", fee[8]);
        assertEquals(0, new BigDecimal("-2.5").compareTo(new BigDecimal(fee[10])), "quantità in uscita: " + fee[10]);
    }
}
