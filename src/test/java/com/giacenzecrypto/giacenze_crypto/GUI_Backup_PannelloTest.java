package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.*;

import com.giacenzecrypto.giacenze_crypto.Backup_Restore.Gruppo;
import com.giacenzecrypto.giacenze_crypto.Backup_Restore.Manifest;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseEvent;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.Callable;
import javax.swing.AbstractButton;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** La pagina <i>Backup e ripristino</i> ({@link GUI_Backup_Pannello}) e le sue due domande. Dati inventati. */
class GUI_Backup_PannelloTest {

    @TempDir
    static Path tempDir;
    private TreeMap<String, String[]> mappa;
    private GUI_Backup_Pannello p;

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
    void pagina() throws Exception {
        mappa = new TreeMap<>(Principale.MappaCryptoWallet);
        Principale.MappaCryptoWallet.clear();
        MovimentiStorico.AzzeraBuffer();
        for (String c : List.of(VarStatiche.getCartella_ArchivioBackup(), VarStatiche.getCartella_Backup())) {
            Files.createDirectories(Path.of(c));
            for (File f : new File(c).listFiles()) f.delete();
        }
        Principale_PulizieVistaTest.archivio();
        Importazioni.Scrivi_Movimenti_Crypto(Principale.MappaCryptoWallet, false);
        sullEdt(() -> {
            p = new GUI_Backup_Pannello(new GUI_Backup_Pannello.Azioni() {
                @Override
                public void Salva() {
                }

                @Override
                public boolean DopoRipristino(Backup_Restore.EsitoRipristino esito) {
                    return true;
                }

                @Override
                public boolean TornaA(CopieMovimenti.Copia copia) {
                    return true;
                }

                @Override
                public void Annulla() {
                }

                @Override
                public void Apri(Principale_Menu.Voce pagina) {
                }

                @Override
                public void Menu(JTable tabella, MouseEvent e) {
                }
            });
            p.setSize(1500, 900);
            return null;
        });
    }

    @AfterEach
    void rimette() {
        Principale.MappaCryptoWallet.clear();
        Principale.MappaCryptoWallet.putAll(mappa);
        MovimentiDaSalvare.Fotografa(mappa.values());
        Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
    }

    private static <T> T sullEdt(Callable<T> c) throws Exception {
        Object[] r = new Object[2];
        SwingUtilities.invokeAndWait(() -> {
            try {
                r[0] = c.call();
            } catch (Throwable t) {
                r[1] = t;
            }
        });
        if (r[1] != null) throw new AssertionError(((Throwable) r[1]).getMessage(), (Throwable) r[1]);
        @SuppressWarnings("unchecked")
        T t = (T) r[0];
        return t;
    }

    private static <T> List<T> trova(Container c, Class<T> tipo) {
        List<T> l = new ArrayList<>();
        for (Component x : c.getComponents()) {
            if (!x.isVisible()) continue;
            if (tipo.isInstance(x)) l.add(tipo.cast(x));
            if (x instanceof Container k) l.addAll(trova(k, tipo));
        }
        return l;
    }

    private static String testi(Container c) {
        StringBuilder s = new StringBuilder();
        for (Component x : trova(c, Component.class)) s.append(x instanceof JLabel l ? l.getText() : x instanceof AbstractButton b ? b.getText() : x instanceof JTextComponent t ? t.getText() : "").append('\n');
        return s.toString();
    }

    private void aggiorna() throws Exception {
        sullEdt(() -> {
            p.Aggiorna();
            return null;
        });
        for (int i = 0; i < 200 && !sullEdt(p::Fermo_); i++) Thread.sleep(20);
        assertTrue(sullEdt(p::Fermo_));
    }

    private static AbstractButton bottone(Container c, String testo) {
        return trova(c, AbstractButton.class).stream().filter(b -> testo.equals(b.getText())).findFirst().orElseThrow(() -> new AssertionError("manca " + testo + "\n" + testi(c)));
    }

    private static File backup(boolean automatico, String nota) {
        Backup_Restore.OpzioniBackup o = new Backup_Restore.OpzioniBackup();
        o.Automatico = automatico;
        o.Nota = nota;
        return Backup_Restore.Esegui(o, null);
    }

    @Test
    void senzaBackupLoDiceEConUnBackupLoControlla() throws Exception {
        aggiorna();
        assertTrue(testi(p).contains("Nessun backup"), testi(p));
        backup(false, "Prima della prova");
        Principale_PulizieVistaTest.mov("2025-07-01 10:00", "Nuovo", "AC", "EUR", "-10", "ETH", "0.01", "10");
        aggiorna();
        String t = testi(p);
        assertTrue(t.contains("«Prima della prova»") && t.contains("Il file si legge fino in fondo") && t.contains("Fatto da te"), t);
        assertTrue(t.contains("da allora 1 movimento in più"), t);
        assertTrue(bottone(p, "Ripristina questo backup").isEnabled());
        JTable w = p.Tabelle_().get(2);
        assertEquals("Nuovo", w.getValueAt(0, 0), "prima il wallet cambiato di più");
        assertEquals(1, w.getValueAt(0, 3));
    }

    @Test
    void unBackupRovinatoNonSiPuoRipristinare() throws Exception {
        File zip = backup(false, "");
        byte[] b = Files.readAllBytes(zip.toPath());
        Files.write(zip.toPath(), Arrays.copyOf(b, b.length / 2));
        aggiorna();
        assertTrue(testi(p).contains("Il file non si legge tutto"), testi(p));
        assertFalse(bottone(p, "Ripristina questo backup").isEnabled());
    }

    @Test
    void iRiquadriSeparanoQuelliDelProgrammaEPiuDiUnoSiPossonoSoloEliminare() throws Exception {
        backup(false, "");
        backup(true, "Prima di una pulizia");
        backup(true, "");
        aggiorna();
        sullEdt(() -> {
            p.Riquadri_().get(2).doClick(0);
            return null;
        });
        JTable t = p.Tabelle_().get(0);
        assertEquals(2, t.getRowCount());
        assertEquals("Il programma", t.getValueAt(0, 1));
        sullEdt(() -> {
            t.selectAll();
            return null;
        });
        assertTrue(testi(p).contains("2 backup scelti"), testi(p));
        assertNotNull(bottone(p, "Elimina 2 backup"));
        assertFalse(testi(p).contains("Ripristina questo backup"));
    }

    @Test
    void leCopieSiContanoUnaPerUna() throws Exception {
        Files.write(Path.of(VarStatiche.getCartella_Backup(), "movimenti.crypto.backup.20260914083005"), List.of("20250101100000_Kraken_1_1_AC;2025-01-01 10:00;1 di 1;Kraken"));
        Importazioni.Scrivi_Movimenti_Crypto(Principale.MappaCryptoWallet, false);
        sullEdt(() -> {
            p.Vai(GUI_Backup_Pannello.Vista.COPIE);
            return null;
        });
        aggiorna();
        JTable t = p.Tabelle_().get(1);
        assertEquals(2, t.getRowCount());
        assertEquals("Prima dell'ultimo Salva", t.getValueAt(0, 1));
        assertEquals(1, t.getValueAt(1, 2));
        assertEquals(Principale.MappaCryptoWallet.size() - 1, t.getValueAt(1, 3));
        assertTrue(testi(p).contains("Torna a questi movimenti") && testi(p).contains("Niente è definitivo fino al Salva"), testi(p));
    }

    @Test
    void faiUnBackupProponeDiSalvareSoloSeServe() throws Exception {
        MovimentiDaSalvare.Differenze niente = MovimentiDaSalvare.Confronta(Principale.MappaCryptoWallet.values());
        assertTrue(niente.Nessuna());
        GUI_FaiBackup.Pannello a = sullEdt(() -> new GUI_FaiBackup.Pannello(niente));
        assertFalse(testi(a).contains("non salvat"), testi(a));
        assertFalse(a.Risposta().salva());
        assertFalse(a.Risposta().opzioni().ChiaviApi);
        assertTrue(a.Risposta().opzioni().CacheToken);
        Principale_PulizieVistaTest.mov("2025-07-01 10:00", "OKX", "AC", "EUR", "-10", "ETH", "0.01", "10");
        GUI_FaiBackup.Pannello b = sullEdt(() -> new GUI_FaiBackup.Pannello(MovimentiDaSalvare.Confronta(Principale.MappaCryptoWallet.values())));
        assertTrue(testi(b).contains("C'è una modifica non salvata"), testi(b));
        assertTrue(b.Risposta().salva());
        b.nota.setText(" nota ");
        assertEquals("nota", b.Risposta().opzioni().Nota);
    }

    /** Installazione nuova, movimenti di un backup di prima senza le opzioni: lo dice prima e dopo, e tornando indietro torna anche la scelta. */
    @Test
    void laDeduzioneDelProgrammaSeNeVaELoDiceETornaIndietro() throws Exception {
        try {
            DatabaseH2.Pers_Opzioni_CancellaOpzione(DeduzioneCommissioni.OPZIONE);
            Manifest m = Backup_Restore.LeggiManifest(backup(false, ""));
            DeduzioneCommissioni.ScegliPerUnArchivioNuovo();
            Manifest prima = Backup_Restore.LeggiManifest(backup(true, "prima"));
            GUI_RipristinaBackup.Pannello a = sullEdt(() -> new GUI_RipristinaBackup.Pannello(m, Principale_BackupVista.Voci(m, null), Backup_Compatibilita.Verifica(m), null, MovimentiDaSalvare.Confronta(Principale.MappaCryptoWallet.values()), () -> { }));
            String frase = "La deduzione delle commissioni torna su «Mai»";
            assertFalse(testi(a).contains(frase), "con le opzioni torna da sola quella del backup");
            sullEdt(() -> {
                a.caselle.get(Gruppo.OPZIONI_CALCOLO).doClick(0);
                return null;
            });
            assertTrue(testi(a).contains(frase), testi(a));
            Set<Gruppo> gruppi = a.Risposta().gruppi();
            assertFalse(gruppi.contains(Gruppo.OPZIONI_CALCOLO));

            Backup_Restore.EsitoRipristino e = Backup_Restore.Ripristina(m.Archivio, gruppi, null);
            sullEdt(() -> {
                p.Ripristinato(e, m, gruppi, false);
                return null;
            });
            assertTrue(DeduzioneCommissioni.MaiScelta());
            assertTrue(testi(p).contains("La deduzione delle commissioni è tornata su «Mai»"), testi(p));
            Backup_Restore.EsitoRipristino indietro = Backup_Restore.Ripristina(prima.Archivio, gruppi, null);
            sullEdt(() -> {
                p.Ripristinato(indietro, prima, gruppi, true);
                return null;
            });
            assertEquals(DeduzioneCommissioni.FINO_2022, DeduzioneCommissioni.Scelta());
            assertTrue(DeduzioneCommissioni.DelProgramma(), "di nuovo com'era, anche per il prossimo ripristino");
            assertTrue(testi(p).contains("È tutto com'era prima del ripristino."), testi(p));
        } finally {
            DatabaseH2.Pers_Opzioni_CancellaOpzione(DeduzioneCommissioni.OPZIONE);
            DeduzioneCommissioni.DelProgramma(false);
        }
    }

    /** Come sopra, ma nel backup «Mai» era scritto: tornando indietro la scelta del programma torna lo stesso, e una dell'utente fatta nel frattempo resta. */
    @Test
    void laDeduzioneTornaIndietroAncheSeNelBackupMaiEraScritto() throws Exception {
        Set<Gruppo> gruppi = Set.of(Gruppo.MOVIMENTI);
        try {
            DatabaseH2.Pers_Opzioni_Scrivi(DeduzioneCommissioni.OPZIONE, DeduzioneCommissioni.MAI);
            Manifest m = Backup_Restore.LeggiManifest(backup(false, ""));
            DatabaseH2.Pers_Opzioni_CancellaOpzione(DeduzioneCommissioni.OPZIONE);
            DeduzioneCommissioni.ScegliPerUnArchivioNuovo();
            Manifest prima = Backup_Restore.LeggiManifest(backup(true, "prima"));
            for (String nelFrattempo : new String[] {null, DeduzioneCommissioni.SEMPRE}) {
                Backup_Restore.EsitoRipristino e = Backup_Restore.Ripristina(m.Archivio, gruppi, null);
                sullEdt(() -> {
                    p.Ripristinato(e, m, gruppi, false);
                    return null;
                });
                assertFalse(DeduzioneCommissioni.MaiScelta(), "com'era nel backup, dove era scritto");
                assertEquals(DeduzioneCommissioni.MAI, DeduzioneCommissioni.Scelta());
                if (nelFrattempo != null) DatabaseH2.Pers_Opzioni_Scrivi(DeduzioneCommissioni.OPZIONE, nelFrattempo);
                Backup_Restore.EsitoRipristino indietro = Backup_Restore.Ripristina(prima.Archivio, gruppi, null);
                sullEdt(() -> {
                    p.Ripristinato(indietro, prima, gruppi, true);
                    return null;
                });
                assertEquals(nelFrattempo == null ? DeduzioneCommissioni.FINO_2022 : nelFrattempo, DeduzioneCommissioni.Scelta());
                assertEquals(nelFrattempo == null, DeduzioneCommissioni.DelProgramma());
            }
        } finally {
            DatabaseH2.Pers_Opzioni_CancellaOpzione(DeduzioneCommissioni.OPZIONE);
            DeduzioneCommissioni.DelProgramma(false);
        }
    }

    @Test
    void ripristinaDiceCheCosaSparisceESegueLeCaselle() throws Exception {
        Manifest m = Backup_Restore.LeggiManifest(backup(false, ""));
        Principale_PulizieVistaTest.mov("2025-07-01 10:00", "OKX", "AC", "EUR", "-10", "ETH", "0.01", "10");
        int[] n = MovimentiDaSalvare.Rispetto(Principale.MappaCryptoWallet.values(), Backup_Restore.LeggiMovimenti(m.Archivio));
        assertArrayEquals(new int[] {1, 0, 0}, n);
        GUI_RipristinaBackup.Pannello a = sullEdt(() -> new GUI_RipristinaBackup.Pannello(m, Principale_BackupVista.Voci(m, null), Backup_Compatibilita.Verifica(m), n, MovimentiDaSalvare.Confronta(Principale.MappaCryptoWallet.values()), () -> { }));
        assertTrue(testi(a).contains("Sparisce 1 movimento") && testi(a).contains("C'è una modifica non salvata"), testi(a));
        assertTrue(a.Risposta().salva());
        assertFalse(a.Risposta().gruppi().contains(Gruppo.CHIAVI_API), "il backup non le ha");
        sullEdt(() -> {
            a.caselle.get(Gruppo.MOVIMENTI).doClick(0);
            return null;
        });
        assertFalse(testi(a).contains("Sparisce 1 movimento") || testi(a).contains("C'è una modifica non salvata"), testi(a));
        assertFalse(a.Risposta().salva());
        sullEdt(() -> {
            a.caselle.values().forEach(c -> c.setSelected(false));
            a.caselle.get(Gruppo.CDC).doClick(0);
            a.caselle.get(Gruppo.CDC).doClick(0);
            return null;
        });
        assertFalse(a.ripristina.isEnabled());
        assertEquals(Set.of(), a.Risposta().gruppi());
    }
}
