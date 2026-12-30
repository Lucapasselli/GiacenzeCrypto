package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.*;

import com.giacenzecrypto.giacenze_crypto.Backup_Restore.EsitoRipristino;
import com.giacenzecrypto.giacenze_crypto.Backup_Restore.Gruppo;
import com.giacenzecrypto.giacenze_crypto.Backup_Restore.Manifest;
import com.giacenzecrypto.giacenze_crypto.Principale_BackupVista.Risultato;
import com.giacenzecrypto.giacenze_crypto.Principale_SituazioneImport.Fatto;
import com.giacenzecrypto.giacenze_crypto.SezioniUI.Colore;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Che cosa dice la pagina dei backup ({@link Principale_BackupVista}) di un archivio, prima e dopo un ripristino. */
class Principale_BackupVistaTest {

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

    @Test
    void quandoEQuantiInPiu() {
        LocalDate oggi = LocalDate.of(2026, 12, 27);
        assertEquals("oggi", Principale_BackupVista.Quando("2026-12-27 10:00:00", oggi));
        assertEquals("ieri", Principale_BackupVista.Quando("2026-12-26 23:59:00", oggi));
        assertEquals("8 giorni fa", Principale_BackupVista.Quando("2026-12-19", oggi));
        assertEquals("-", Principale_BackupVista.Quando("", oggi));
        assertEquals("da allora 1 movimento in più", Principale_BackupVista.DaAllora(4, 5));
        assertEquals("adesso 3 movimenti in meno", Principale_BackupVista.DaAllora(8, 5));
        assertEquals("gli stessi movimenti di adesso", Principale_BackupVista.DaAllora(5, 5));
    }

    @Test
    void perWalletPrimaQuelliCambiatiDiPiu() {
        List<Principale_BackupVista.DaWallet> l = Principale_BackupVista.PerWallet(Map.of("A", 10, "B", 5, "Tolto", 7), Map.of("A", 12, "B", 5, "Nuovo", 1));
        assertEquals(List.of("Tolto", "A", "Nuovo", "B"), l.stream().map(Principale_BackupVista.DaWallet::wallet).toList());
        assertEquals(List.of(-7, 2, 1, 0), l.stream().map(Principale_BackupVista.DaWallet::Differenza).toList());
    }

    @Test
    void cheCosaSuccedeAiMovimenti() {
        Fatto f = Principale_BackupVista.Movimenti(new int[] {39, 2, 1}, true);
        assertEquals("Spariscono 39 movimenti", f.titolo());
        assertEquals("Ci sono adesso e nel backup no.\nNe tornano 2 che adesso non ci sono.\n1 torna com'era allora.", f.testo());
        assertEquals("I movimenti sono gli stessi", Principale_BackupVista.Movimenti(new int[3], true).titolo());
        assertEquals("Non sparisce nessun movimento", Principale_BackupVista.Movimenti(new int[] {0, 0, 4}, false).titolo());
        assertEquals("C'è adesso e nella copia no.", Principale_BackupVista.Movimenti(new int[] {1, 0, 0}, false).testo());
    }

    @Test
    void ilControlloDiceIlNumeroVeroDeiMovimenti() {
        Manifest m = new Manifest();
        m.FormatoBackup = Backup_Restore.FORMATO_BACKUP;
        m.MovimentiTotali = 658;
        String nome = new java.io.File(VarStatiche.getFile_CryptoWallet()).getName();
        Backup_Restore.Controllo c = new Backup_Restore.Controllo("", Map.of(nome, 678));
        assertEquals(678, Principale_BackupVista.Movimenti(m, c));
        assertEquals(658, Principale_BackupVista.Movimenti(m, null));
        Backup_Compatibilita.Verdetto v = Backup_Compatibilita.Verifica(m);
        List<String> t = Principale_BackupVista.Controllo(m, c, v, null).stream().map(Fatto::titolo).toList();
        assertEquals(List.of("Il file si legge fino in fondo", "Dentro ci sono 678 movimenti, non 658", "Va bene per questa versione"), t);
        t = Principale_BackupVista.Controllo(m, new Backup_Restore.Controllo("Il file è rovinato o incompleto.", Map.of()), v, null).stream().map(Fatto::titolo).toList();
        assertEquals(List.of("Il file non si legge tutto"), t);
    }

    @Test
    void leOpzioniDiverseContanoAncheQuelleCheIlBackupNonHa() {
        DatabaseH2.Pers_Opzioni_Scrivi("PlusXWallet", "SI");
        Manifest m = new Manifest();
        m.Impostazioni.put("PlusXWallet", "SI");
        assertEquals(0, Principale_BackupVista.OpzioniDiverse(m));
        m.Impostazioni.put("PlusXWallet", "NO");
        assertEquals(1, Principale_BackupVista.OpzioniDiverse(m));
        m.Impostazioni.clear();
        assertEquals(1, Principale_BackupVista.OpzioniDiverse(m), "il ripristino svuota la tabella, quindi torna quella di norma");
        assertEquals("SI", DatabaseH2.Pers_Opzioni_Leggi("PlusXWallet"));
        DatabaseH2.Pers_Opzioni_Scrivi("PlusXWallet", "NO");
    }

    @Test
    void leVociDelRipristinoNonAccendonoLeChiaviEDiconoCheCosaManca() {
        Manifest m = new Manifest();
        m.MovimentiTotali = 3;
        m.LivelloPrezzi = "assenti";
        m.ChiaviApi = true;
        Map<Gruppo, Principale_BackupVista.Voce> v = new java.util.EnumMap<>(Gruppo.class);
        for (Principale_BackupVista.Voce x : Principale_BackupVista.Voci(m, null)) v.put(x.gruppo(), x);
        assertEquals(Set.of(Gruppo.values()), v.keySet(), "un gruppo nuovo va detto qui");
        assertTrue(v.get(Gruppo.CHIAVI_API).presente());
        assertFalse(v.get(Gruppo.CHIAVI_API).scelto());
        assertFalse(v.get(Gruppo.PREZZI).presente());
        assertEquals("Non ci sono", v.get(Gruppo.PREZZI).nel());
        assertTrue(v.get(Gruppo.MOVIMENTI).Diversa());
    }

    @Test
    void primaDiRipristinareDiceSeIlConfrontoNonSiPotraFare() {
        Backup_Compatibilita.Verdetto v = new Backup_Compatibilita.Verdetto();
        Set<Gruppo> tutti = EnumSet.allOf(Gruppo.class);
        assertTrue(Principale_BackupVista.PrimaDiRipristinare(new Manifest(), tutti, new int[] {1, 0, 0}, v).stream().noneMatch(f -> f.titolo().contains("controllare")));
        Set<Gruppo> senza = EnumSet.complementOf(EnumSet.of(Gruppo.GRUPPI_WALLET));
        assertTrue(Principale_BackupVista.PrimaDiRipristinare(new Manifest(), senza, null, v).stream().anyMatch(f -> f.testo().contains("i gruppi wallet")));
    }

    @Test
    void dopoIlRipristino() {
        EsitoRipristino e = new EsitoRipristino();
        e.Riuscito = e.MovimentiRipristinati = e.PrezziNellArchivio = true;
        e.ImprontaAttesa = "abc";
        Risultato r = Principale_BackupVista.DopoIlRipristino(e, "02/12/2026", "abc");
        assertEquals(new Risultato(Colore.VERDE, "Ripristinato il backup del 02/12/2026.", "I calcoli coincidono con quelli di allora."), r);
        r = Principale_BackupVista.DopoIlRipristino(e, "02/12/2026", "xyz");
        assertEquals(Colore.ARANCIO, r.colore());
        assertTrue(r.testo().contains("non hai rimesso i prezzi di mercato"));
        e.VerificaMancanti.add(Gruppo.OPZIONI_CALCOLO);
        r = Principale_BackupVista.DopoIlRipristino(e, "02/12/2026", "xyz");
        assertEquals(Colore.VERDE, r.colore(), "un ripristino parziale non è un errore");
        assertTrue(r.testo().contains("le opzioni di calcolo"));
        e.VerificaMancanti.clear();
        e.ImprontaAttesa = "";
        assertEquals("", Principale_BackupVista.DopoIlRipristino(e, "02/12/2026", "xyz").testo(), "un backup con modifiche non salvate non ha niente da confrontare");
        e.Avvisi.add("Una parte non è tornata.");
        assertEquals(Colore.ROSSO, Principale_BackupVista.DopoIlRipristino(e, "02/12/2026", "xyz").colore());
    }
}
