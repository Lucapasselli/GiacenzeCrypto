package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Ogni tabella dei tre database è salvata dal backup oppure esclusa di proposito, con un motivo
 * ({@link Backup_Restore#TABELLE_FUORI_DAL_BACKUP}).
 *
 * <p>Una tabella nuova che non sta in nessuno dei due elenchi fa fallire questo test: è così che erano rimaste fuori dal
 * backup, e quindi anche dalla copia di un profilo, le categorie delle spese con carta, i saldi ISEE scritti a mano, gli
 * indirizzi dei wallet Bitcoin con più indirizzi e gli scarti delle importazioni.
 */
class BackupTabelleCensiteTest {

    @TempDir
    static Path cartella;

    @BeforeAll
    static void apre() {
        VarStatiche.setWorkingDirectory(cartella.toString() + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
    }

    @AfterAll
    static void chiude() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @Test
    void ogniTabellaESalvataOEsclusaConUnMotivo() throws Exception {
        Set<String> salvate = Backup_Restore.TabelleSalvate();
        List<String> scoperte = new ArrayList<>();
        //Il censimento deve vedere davvero le tabelle, altrimenti il test passerebbe a vuoto
        assertTrue(Censisci("principale", DatabaseH2.connection, salvate, scoperte) >= 5);
        assertTrue(Censisci("personale", DatabaseH2.connectionPersonale, salvate, scoperte) >= 15);
        assertTrue(Censisci("prezzi", DatabaseH2.connectionPrezzi, salvate, scoperte) >= 5);
        assertTrue(scoperte.isEmpty(), "tabelle né salvate dal backup né escluse in Backup_Restore.TABELLE_FUORI_DAL_BACKUP: "
                + scoperte);
    }

    @Test
    void unaTabellaEsclusaNonESalvata() {
        for (String esclusa : Backup_Restore.TABELLE_FUORI_DAL_BACKUP.keySet()) {
            assertTrue(!Backup_Restore.TabelleSalvate().contains(esclusa), "tabella sia salvata sia esclusa: " + esclusa);
        }
    }

    @Test
    void leTabelleDeiDatiDellUtenteAggiunteIl2026_12_06SonoNelBackup() {
        Set<String> salvate = Backup_Restore.TabelleSalvate();
        for (String t : new String[]{"personale/CARTE_CATEGORIE", "personale/ISEE_VALORI_ANNO", "personale/WALLET_BTC_INDIRIZZI",
            "personale/SCARTI_IMPORT", "personale/SCARTI_ANALISI"}) {
            assertTrue(salvate.contains(t), t);
        }
    }

    /** @return quante tabelle ha il database */
    private static int Censisci(String Db, Connection c, Set<String> Salvate, List<String> Scoperte) throws Exception {
        int n = 0;
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT TABLE_NAME FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_SCHEMA = 'PUBLIC'")) {
            while (rs.next()) {
                n++;
                String chiave = Db + "/" + rs.getString(1).toUpperCase(Locale.ROOT);
                if (!Salvate.contains(chiave) && !Backup_Restore.TABELLE_FUORI_DAL_BACKUP.containsKey(chiave)) {
                    Scoperte.add(chiave);
                }
            }
        }
        return n;
    }
}
