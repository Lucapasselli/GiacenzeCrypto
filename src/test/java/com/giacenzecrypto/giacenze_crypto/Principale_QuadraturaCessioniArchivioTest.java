package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Quadratura per cessione sul dataset reale locale (18/12/2026), nello stile del golden master.
 * <p>
 * Dopo un ricalcolo completo, <b>nessuna</b> cessione dell'archivio deve risultare «non quadra»: quantità, costo e guadagno scritti sulla riga
 * devono coincidere con i lotti che il motore ha tolto dalla pila (vedi {@link Principale_QuadraturaCessioni}). Se un cambio al motore rompe
 * questa coerenza, il test lo dice con gli ID delle prime cessioni e con cosa non coincide. Le cessioni «non verificabili» (lotto mancante)
 * sono un fatto del dataset e non fanno fallire il test.
 * <p>
 * Il dataset ({@code test/Dichiarazione 2025/}) contiene dati personali e non è nel repository: senza, la classe si salta. Lavora su una copia
 * temporanea del database personale e non scrive niente.
 */
class Principale_QuadraturaCessioniArchivioTest {

    private static final Path DATASET = Path.of("test", "Dichiarazione 2025");
    private static final Path FILE_MOVIMENTI = DATASET.resolve("movimenti.crypto.db");
    private static final Path FILE_PERSONALE = DATASET.resolve("personale.mv.db");

    @TempDir
    static Path tempDir;

    private static boolean databaseAperto = false;

    @BeforeAll
    static void preparaAmbiente() throws IOException {
        Assumptions.assumeTrue(Files.isRegularFile(FILE_MOVIMENTI) && Files.isRegularFile(FILE_PERSONALE),
                "Dataset reale non presente in \"" + DATASET + "\": quadratura per cessione saltata");
        Files.copy(FILE_PERSONALE, tempDir.resolve("personale.mv.db"), StandardCopyOption.REPLACE_EXISTING);
        VarStatiche.setWorkingDirectory(tempDir.toString() + "/");
        databaseAperto = DatabaseH2.CreaoCollegaDatabase();
        Assumptions.assumeTrue(databaseAperto, "Impossibile aprire la copia del database personale (app in esecuzione durante la copia?)");
        DatabaseH2.Pers_Emoney_PopolaMappaEmoney();
        Principale.MappaCryptoWallet.clear();
        for (String riga : Files.readAllLines(FILE_MOVIMENTI, StandardCharsets.UTF_8)) {
            if (riga.isBlank()) continue;
            String[] splittata = riga.split(";", -1);
            if (splittata.length < Importazioni.ColonneTabella) {
                splittata = java.util.Arrays.copyOf(splittata, Importazioni.ColonneTabella);
            }
            Importazioni.RiempiVuotiArray(splittata);
            Principale.MappaCryptoWallet.put(splittata[0], splittata);
        }
        assertFalse(Principale.MappaCryptoWallet.isEmpty(), "Nessun movimento caricato dal dataset reale");
    }

    @AfterAll
    static void ripulisce() throws Exception {
        if (databaseAperto) {
            DatabaseH2.connection.close();
            DatabaseH2.connectionPersonale.close();
            DatabaseH2.connectionPrezzi.close();
        }
        Principale.MappaCryptoWallet.clear();
        Principale.Mappa_EMoney.clear();
    }

    @Test
    void ogniCessioneDelDatasetQuadraConISuoiLotti() {
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        TreeSet<String> anni = new TreeSet<>();
        for (String[] v : Principale.MappaCryptoWallet.values()) {
            if (v[1] != null && v[1].length() >= 4) anni.add(v[1].substring(0, 4));
        }
        int controllate = 0, quadrano = 0;
        List<String> problemi = new ArrayList<>();
        for (String anno : anni) {
            Principale_QuadraturaCessioni.Esito e = Principale_QuadraturaCessioni.CalcolaAnno(anno);
            controllate += e.totale();
            quadrano += e.quadrano;
            for (Principale_QuadraturaCessioni.Riga r : e.righe) {
                if (r.stato == Principale_QuadraturaCessioni.Stato.NON_QUADRA && problemi.size() < 20) {
                    problemi.add(anno + " " + r.id + ": " + r.dettaglio);
                }
            }
            System.out.println("[Quadratura cessioni] " + anno + ": " + e.totale() + " cessioni, " + e.quadrano + " quadrano, "
                    + e.nonQuadrano + " non quadrano, " + e.nonVerificabili + " non verificabili");
        }
        assertTrue(controllate > 0, "il dataset non ha nessuna cessione: la prova non controlla niente");
        assertTrue(quadrano > 0, "nessuna cessione risulta verificabile: i lotti usciti non sono stati registrati?");
        assertTrue(problemi.isEmpty(), () -> "Cessioni che non quadrano con i loro lotti:\n" + String.join("\n", problemi));
    }
}
