package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.giacenzecrypto.giacenze_crypto.Principale_ProfiliVista.Misura;
import com.giacenzecrypto.giacenze_crypto.ProfiliUtente.DatiAnagrafici;
import com.giacenzecrypto.giacenze_crypto.ProfiliUtente.DatiContribuente;
import com.giacenzecrypto.giacenze_crypto.ProfiliUtente.Profilo;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Le finestre dei profili ({@link GUI_NuovoProfilo}, {@link GUI_DatiProfilo}, B74) e le misure di {@link Principale_ProfiliVista}. Dati inventati. */
class GUI_ProfiliFinestreTest {

    @TempDir
    static Path tempDir;

    @BeforeAll
    static void apre() {
        VarStatiche.setWorkingDirectory(tempDir + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
    }

    @AfterAll
    static void chiude() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    private static void sullEdt(Runnable r) throws Exception {
        SwingUtilities.invokeAndWait(r);
    }

    private static Path comune(String nome) throws Exception {
        return Files.createDirectories(tempDir.resolve(nome));
    }

    @Test
    void unCampoSbagliatoNonFaPerdereGliAltri() throws Exception {
        String c = comune("dati") + "/";
        Profilo mario = ProfiliUtente.Crea(c, "Mario", new DatiContribuente("Mario", "Esempio", "", "Una nota"));
        sullEdt(() -> {
            GUI_DatiProfilo.Pannello p = new GUI_DatiProfilo.Pannello(c, mario, () -> { });
            assertTrue(p.salva.isEnabled());
            p.codiceFiscale.setText("smpmra80a01h501x");
            p.dataNascita.setText("01/01/1980");
            p.comuneNascita.setText("Roma");
            p.provinciaNascita.setText("Roma");
            assertFalse(p.salva.isEnabled(), "B74");
            assertTrue(p.avviso.isVisible() && p.avviso.getText().contains("due lettere"), p.avviso.getText());
            p.provinciaNascita.setText("rm");
            assertTrue(p.salva.isEnabled() && !p.avviso.isVisible());
            assertEquals("", p.Salva());
        });
        DatiContribuente d = ProfiliUtente.Leggi(c).Trova(mario.id()).dati();
        assertEquals("SMPMRA80A01H501X", d.codiceFiscale());
        assertEquals("1980-01-01", d.anagrafica().dataNascita());
        assertEquals("RM", d.anagrafica().provinciaNascita());
        assertEquals("Una nota", d.note());
    }

    @Test
    void ilNomeDiUnAltroProfiloNonSiPuoPrendere() throws Exception {
        String c = comune("nomi") + "/";
        ProfiliUtente.Crea(c, "Mario", DatiContribuente.VUOTI);
        Profilo anna = ProfiliUtente.Crea(c, "Anna", DatiContribuente.VUOTI);
        sullEdt(() -> {
            GUI_DatiProfilo.Pannello p = new GUI_DatiProfilo.Pannello(c, anna, () -> { });
            p.nomeProfilo.setText("mario");
            assertFalse(p.salva.isEnabled());
            p.nomeProfilo.setText("Anna");
            assertTrue(p.salva.isEnabled(), "il suo nome va bene");
            p.nomeProfilo.setText("");
            assertFalse(p.salva.isEnabled());
        });
    }

    @Test
    void ilNuovoProfiloDiceLErroreETieneQuelloCheSiEScritto() throws Exception {
        String c = comune("nuovo") + "/";
        ProfiliUtente.Crea(c, "Mario", DatiContribuente.VUOTI);
        sullEdt(() -> {
            GUI_NuovoProfilo.Pannello p = new GUI_NuovoProfilo.Pannello(c, () -> { });
            assertFalse(p.crea.isEnabled());
            assertFalse(p.avvisoNome.isVisible(), "un campo ancora vuoto non è un errore");
            p.nome.setText("Lucia");
            p.nomeProfilo.setText("MARIO");
            assertTrue(p.avvisoNome.isVisible() && !p.crea.isEnabled(), "B74");
            assertNull(p.Crea(null), "e non si crea nemmeno insistendo");
            p.codiceFiscale.setText("un codice!");
            assertTrue(p.avvisoDati.isVisible());
            p.codiceFiscale.setText("");
            p.nomeProfilo.setText("Lucia");
            assertTrue(p.crea.isEnabled());
            assertEquals("Lucia", p.nome.getText());
            Profilo n = p.Crea(null);
            assertNotNull(n);
            assertTrue(new File(ProfiliUtente.CartellaDi(c, n)).isDirectory());
        });
        assertEquals(3, ProfiliUtente.Leggi(c).Elenco().size());
    }

    @Test
    void daUnBackupServeIlFile() throws Exception {
        String c = comune("backup") + "/";
        Path finto = tempDir.resolve("finto.zip");
        Files.writeString(finto, "non è un backup");
        sullEdt(() -> {
            GUI_NuovoProfilo.Pannello p = new GUI_NuovoProfilo.Pannello(c, () -> { });
            p.nomeProfilo.setText("Da un backup");
            scegli(p, GUI_NuovoProfilo.BACKUP);
            assertFalse(p.crea.isEnabled());
            p.Backup(finto.toFile(), null);
            assertFalse(p.crea.isEnabled(), "un file che non è un backup non si prende");
            scegli(p, GUI_NuovoProfilo.VUOTO);
            assertTrue(p.crea.isEnabled());
        });
    }

    private static void scegli(GUI_NuovoProfilo.Pannello p, int quale) {
        Principale_EsportazioniVistaTest.trova(p.daCosa, javax.swing.JRadioButton.class).get(quale).setSelected(true);
    }

    @Test
    void siMisuraSoloQuelloCheEDelProfilo() throws Exception {
        Path c = comune("misure");
        Files.writeString(c.resolve("movimenti.crypto.db"), "a;b\nc;d\n\n");
        Files.writeString(c.resolve("prezzi.mv.db"), "x".repeat(9000));
        Files.createDirectories(c.resolve("Normativa"));
        Files.writeString(c.resolve("Normativa/legge.pdf"), "x".repeat(9000));
        Files.createDirectories(c.resolve("DocumentiFonte/2025"));
        Files.writeString(c.resolve("DocumentiFonte/2025/uno.gz"), "x".repeat(100));
        assertEquals(new Misura(2, "", 109), Principale_ProfiliVista.Misura(c.toFile(), -1), "i prezzi e le normative sono in comune");
        Files.createDirectories(c.resolve("ArchivioBackup"));
        for (String n : List.of("backup_20260301_101500.zip", "backup_auto_20261214_101500.zip", "backup_20261214_101500.json")) Files.writeString(c.resolve("ArchivioBackup").resolve(n), "x");
        Misura m = Principale_ProfiliVista.Misura(c.toFile(), 7);
        assertEquals("2026-12-14", m.backup());
        assertEquals(7, m.movimenti());
        assertEquals(new Misura(0, "", 0), Principale_ProfiliVista.Misura(c.resolve("manca").toFile(), -1));
    }

    @Test
    void cheCosaMancaPerLF24() {
        assertEquals(List.of("codice fiscale", "nome e cognome", "data di nascita", "sesso", "luogo di nascita", "domicilio"), Principale_ProfiliVista.MancaPerF24(DatiContribuente.VUOTI));
        DatiAnagrafici a = new DatiAnagrafici("1980-01-01", "F", "Roma", "RM", "Roma", "RM", "Via di Prova 1");
        assertTrue(Principale_ProfiliVista.MancaPerF24(new DatiContribuente("Anna", "Esempio", "SMPNNA80A41H501X", "", a)).isEmpty());
        assertEquals(List.of("cognome"), Principale_ProfiliVista.MancaPerF24(new DatiContribuente("Anna", "", "SMPNNA80A41H501X", "", a)));
        assertEquals("01/01/1980, Roma (RM)", Principale_ProfiliVista.Nascita(a));
        assertEquals("Via di Prova 1, Roma (RM)", Principale_ProfiliVista.Domicilio(a));
        assertEquals("a, b e c", Principale_ProfiliVista.Elenco(List.of("a", "b", "c")));
    }
}
