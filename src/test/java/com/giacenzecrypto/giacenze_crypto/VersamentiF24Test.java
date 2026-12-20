package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Statement;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/** {@link VersamentiF24}: il registro dei versamenti e degli importi dichiarati nel database personale. */
class VersamentiF24Test {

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
        DatabaseH2.Mappa_Wallet_Gruppo.clear();
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @BeforeEach
    void setUp() throws Exception {
        try (Statement st = DatabaseH2.connectionPersonale.createStatement()) {
            st.execute("DELETE FROM VERSAMENTI_F24");
            st.execute("DELETE FROM VERSAMENTI_DICHIARATO");
        }
    }

    @Test
    void scrittoELettoComeSiDeve() {
        int id = VersamentiF24.Aggiungi("1727", 2025, LocalDate.of(2026, 6, 30), new BigDecimal("500.25"), "pagato dalla banca", 7);
        assertTrue(id > 0);
        var letti = VersamentiF24.Leggi();
        assertEquals(1, letti.size());
        var v = letti.get(0);
        assertEquals(id, v.id());
        assertEquals("1727", v.codice());
        assertEquals(2025, v.annoRiferimento());
        assertEquals(LocalDate.of(2026, 6, 30), v.data());
        assertEquals(new BigDecimal("500.25"), v.importo());
        assertEquals("pagato dalla banca", v.nota());
        assertEquals(7, v.documento());
    }

    @Test
    void ordinatiPerData() {
        VersamentiF24.Aggiungi("1729", 2026, LocalDate.of(2026, 11, 30), BigDecimal.TEN, "", 0);
        VersamentiF24.Aggiungi("1727", 2025, LocalDate.of(2026, 6, 30), BigDecimal.ONE, "", 0);
        var letti = VersamentiF24.Leggi();
        assertEquals("1727", letti.get(0).codice());
        assertEquals("1729", letti.get(1).codice());
    }

    @Test
    void modificaEElimina() {
        int id = VersamentiF24.Aggiungi("1728", 2026, LocalDate.of(2026, 6, 30), new BigDecimal("100"), "", 0);
        assertTrue(VersamentiF24.Modifica(id, "1729", 2026, LocalDate.of(2026, 11, 30), new BigDecimal("160"), "rata unica", 3));
        var v = VersamentiF24.Leggi().get(0);
        assertEquals("1729", v.codice());
        assertEquals(new BigDecimal("160"), v.importo());
        assertEquals(3, v.documento());
        assertTrue(VersamentiF24.Elimina(id));
        assertTrue(VersamentiF24.Leggi().isEmpty());
        assertFalse(VersamentiF24.Elimina(id), "un id che non c'è più non risulta eliminato");
        assertFalse(VersamentiF24.Modifica(id, "1727", 2025, LocalDate.of(2026, 6, 30), BigDecimal.ONE, "", 0));
    }

    @Test
    void notaTroppoLungaSiTroncaSenzaFallire() {
        int id = VersamentiF24.Aggiungi("1727", 2025, LocalDate.of(2026, 6, 30), BigDecimal.ONE, "x".repeat(900), 0);
        assertTrue(id > 0);
        assertEquals(400, VersamentiF24.Leggi().get(0).nota().length());
    }

    @Test
    void importoDichiaratoPerAnnoESostituzione() {
        assertNull(VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RT90, 2025));
        assertTrue(VersamentiF24.ScriviDichiarato(VersamentiF24.CHIAVE_RT90, 2025, new BigDecimal("300")));
        assertTrue(VersamentiF24.ScriviDichiarato(VersamentiF24.CHIAVE_RT90, 2025, new BigDecimal("310")));
        assertTrue(VersamentiF24.ScriviDichiarato(VersamentiF24.CHIAVE_RT90, 2024, new BigDecimal("50")));
        assertEquals(new BigDecimal("310"), VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RT90, 2025));
        assertEquals(new BigDecimal("50"), VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RT90, 2024));
        assertTrue(VersamentiF24.ScriviDichiarato(VersamentiF24.CHIAVE_RT90, 2025, null));
        assertNull(VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RT90, 2025), "null cancella");
        assertEquals(new BigDecimal("50"), VersamentiF24.LeggiDichiarato(VersamentiF24.CHIAVE_RT90, 2024));
    }

    @Test
    void laQuietanzaEUnDocumentoDelRegistroCollegatoAlVersamento() throws Exception {
        java.io.File f = tempDir.resolve("quietanza.pdf").toFile();
        java.nio.file.Files.writeString(f.toPath(), "quietanza di prova " + System.nanoTime());
        DocumentiFonte.Registrazione reg = DocumentiFonte.Registra(f, VersamentiF24.TIPO_QUIETANZA, "Versamenti F24");
        assertTrue(reg.Id > 0, "la quietanza si conserva");
        assertEquals(VersamentiF24.TIPO_QUIETANZA, DocumentiFonte.Leggi(reg.Id).Tipo);
        int id = VersamentiF24.Aggiungi("1727", 2025, LocalDate.of(2026, 6, 30), BigDecimal.TEN, "", reg.Id);
        assertEquals(reg.Id, VersamentiF24.Leggi().stream().filter(v -> v.id() == id).findFirst().orElseThrow().documento());
    }
}
