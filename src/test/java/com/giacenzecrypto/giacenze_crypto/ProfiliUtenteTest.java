package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Registro dei profili, scelta all'avvio e semina delle preferenze copiate ({@link ProfiliUtente}). */
class ProfiliUtenteTest {

    @TempDir
    Path comune;

    private final String cartellaPrima = VarStatiche.getCartellaComune();

    @AfterEach
    void chiudi() throws Exception {
        VarStatiche.setWorkingDirectory(cartellaPrima);
        ProfiliUtente.ImpostaAperto(ProfiliUtente.Risolvi(comune.toString() + "/", ProfiliUtente.ID_PREDEFINITO).profilo(), null);
        if (DatabaseH2.connection != null) DatabaseH2.connection.close();
        if (DatabaseH2.connectionPersonale != null) DatabaseH2.connectionPersonale.close();
        if (DatabaseH2.connectionPrezzi != null) DatabaseH2.connectionPrezzi.close();
    }

    private String c() {
        return comune.toString() + "/";
    }

    @Test
    void senzaRegistroCeSoloIlPredefinitoENonSiScriveNiente() {
        ProfiliUtente.Registro r = ProfiliUtente.Leggi(c());
        assertEquals(1, r.Elenco().size());
        assertTrue(r.Elenco().get(0).predefinito());
        assertEquals(c(), ProfiliUtente.CartellaDi(c(), r.Elenco().get(0)), "il predefinito è la cartella comune");
        //Chi non usa i profili non si ritrova un file nuovo
        ProfiliUtente.SegnaAperto(c(), ProfiliUtente.ID_PREDEFINITO);
        assertFalse(Files.exists(comune.resolve(ProfiliUtente.FILE_REGISTRO)));
        ProfiliUtente.Scelta s = ProfiliUtente.Risolvi(c(), null);
        assertTrue(s.profilo().predefinito());
        assertNull(s.errore());
        assertNull(s.avviso());
    }

    @Test
    void creaFaLaCartellaEIlRegistroConDentroAncheIlPredefinito() throws Exception {
        ProfiliUtente.Profilo p = ProfiliUtente.Crea(c(), "  Mario   Rossi  ");
        assertEquals("Mario Rossi", p.nome());
        assertTrue(p.id().matches("p-\\d{8}-[0-9a-f]{4}"), p.id());
        assertTrue(ProfiliUtente.CartellaValida(p.cartella()));
        assertTrue(Files.isDirectory(comune.resolve(p.cartella())));
        ProfiliUtente.Registro r = ProfiliUtente.Leggi(c());
        assertEquals(2, r.Elenco().size());
        assertNotNull(r.Trova(ProfiliUtente.ID_PREDEFINITO));
        assertEquals("Mario Rossi", r.Trova(p.id()).nome());
        assertEquals(ProfiliUtente.ID_PREDEFINITO, r.ultimo, "creare non vuol dire aprire");
        //Il nome non si ripete, nemmeno con maiuscole diverse, e non può essere vuoto
        assertThrows(java.io.IOException.class, () -> ProfiliUtente.Crea(c(), "mario rossi"));
        assertThrows(java.io.IOException.class, () -> ProfiliUtente.Crea(c(), "   "));
        assertThrows(java.io.IOException.class, () -> ProfiliUtente.Crea(c(), "x".repeat(ProfiliUtente.NOME_MAX + 1)));
    }

    @Test
    void unaCreazioneNonFinitaSiDisfaETogliePureLaCartella() throws Exception {
        ProfiliUtente.Profilo p = ProfiliUtente.Crea(c(), "Copia");
        Path cartella = comune.resolve(p.cartella());
        Files.writeString(cartella.resolve(ProfiliUtente.FILE_RIPRISTINO), "zip", StandardCharsets.UTF_8);
        ProfiliUtente.AnnullaCreazione(c(), p);
        assertNull(ProfiliUtente.Leggi(c()).Trova(p.id()), "il profilo non resta in elenco");
        assertFalse(Files.exists(cartella), "la cartella vuota se ne va");
        //Lo stesso nome si può riusare subito
        assertNotNull(ProfiliUtente.Crea(c(), "Copia"));
    }

    @Test
    void unaCreazioneNonFinitaNonCancellaFileCheNonHaScritto() throws Exception {
        ProfiliUtente.Profilo p = ProfiliUtente.Crea(c(), "Altro");
        Path cartella = comune.resolve(p.cartella());
        Files.writeString(cartella.resolve("database.mv.db"), "x", StandardCharsets.UTF_8);
        ProfiliUtente.AnnullaCreazione(c(), p);
        assertTrue(Files.exists(cartella.resolve("database.mv.db")));
    }

    @Test
    void ultimoProfiloAprireRinominareTogliere() throws Exception {
        ProfiliUtente.Profilo p = ProfiliUtente.Crea(c(), "Anna");
        ProfiliUtente.SegnaAperto(c(), p.id());
        ProfiliUtente.Registro r = ProfiliUtente.Leggi(c());
        assertEquals(p.id(), r.ultimo);
        assertTrue(r.Trova(p.id()).ultimoUso() > 0);
        assertEquals(p.id(), ProfiliUtente.Risolvi(c(), null).profilo().id(), "senza argomento si apre l'ultimo");

        ProfiliUtente.Rinomina(c(), p.id(), "Anna Bianchi");
        assertEquals("Anna Bianchi", ProfiliUtente.Leggi(c()).Trova(p.id()).nome());
        ProfiliUtente.Rinomina(c(), ProfiliUtente.ID_PREDEFINITO, "Luca");
        assertEquals("Luca", ProfiliUtente.Leggi(c()).Trova(ProfiliUtente.ID_PREDEFINITO).nome());

        //Il predefinito e il profilo aperto non si tolgono
        assertThrows(java.io.IOException.class, () -> ProfiliUtente.RimuoviDallElenco(c(), ProfiliUtente.ID_PREDEFINITO, p.id()));
        assertThrows(java.io.IOException.class, () -> ProfiliUtente.RimuoviDallElenco(c(), p.id(), p.id()));
        ProfiliUtente.RimuoviDallElenco(c(), p.id(), ProfiliUtente.ID_PREDEFINITO);
        r = ProfiliUtente.Leggi(c());
        assertNull(r.Trova(p.id()));
        assertEquals(ProfiliUtente.ID_PREDEFINITO, r.ultimo, "tolto l'ultimo, si torna al predefinito");
        assertTrue(Files.isDirectory(comune.resolve(p.cartella())), "la cartella di un profilo tolto resta sul disco");
    }

    @Test
    void anagraficaDelContribuenteSiSalvaEsiRilegge() throws Exception {
        ProfiliUtente.Profilo p = ProfiliUtente.Crea(c(), "Anna");
        assertEquals(ProfiliUtente.DatiContribuente.VUOTI, ProfiliUtente.Leggi(c()).Trova(p.id()).dati());
        ProfiliUtente.DatiContribuente d = ProfiliUtente.DatiValidi("  Anna  Maria ", "Bianchi", " rssmra 80a01 h501u ", "Prima riga\r\nSeconda");
        assertEquals("Anna Maria", d.nome());
        assertEquals("RSSMRA80A01H501U", d.codiceFiscale());
        assertEquals("Prima riga\nSeconda", d.note());
        assertEquals("Bianchi Anna Maria", d.intestatario());
        ProfiliUtente.ModificaDati(c(), p.id(), "Anna B.", d);
        ProfiliUtente.Profilo letto = ProfiliUtente.Leggi(c()).Trova(p.id());
        assertEquals("Anna B.", letto.nome());
        assertEquals(d, letto.dati());
        //Rinominare, aprire e risalvare il registro non perdono l'anagrafica
        ProfiliUtente.Rinomina(c(), p.id(), "Anna");
        ProfiliUtente.SegnaAperto(c(), p.id());
        assertEquals(d, ProfiliUtente.Leggi(c()).Trova(p.id()).dati());
        //Un registro senza dati resta senza le chiavi dell'anagrafica
        String json = Files.readString(comune.resolve(ProfiliUtente.FILE_REGISTRO));
        assertTrue(json.contains("codiceFiscale"));
        ProfiliUtente.ModificaDati(c(), p.id(), "Anna", ProfiliUtente.DatiContribuente.VUOTI);
        assertFalse(Files.readString(comune.resolve(ProfiliUtente.FILE_REGISTRO)).contains("codiceFiscale"));
        assertThrows(java.io.IOException.class, () -> ProfiliUtente.DatiValidi("", "", "ABC-123", ""));
        assertThrows(java.io.IOException.class, () -> ProfiliUtente.DatiValidi("", "", "A".repeat(ProfiliUtente.CODICE_FISCALE_MAX + 1), ""));
        assertThrows(java.io.IOException.class, () -> ProfiliUtente.DatiValidi("x".repeat(ProfiliUtente.INTESTATARIO_MAX + 1), "", "", ""));
        assertThrows(java.io.IOException.class, () -> ProfiliUtente.ModificaDati(c(), p.id(), "  ", ProfiliUtente.DatiContribuente.VUOTI));
    }

    @Test
    void ilProfiloNascePiuConLAnagraficaGiaScritta() throws Exception {
        ProfiliUtente.DatiContribuente d = ProfiliUtente.DatiValidi("Anna", "Bianchi", "bnc nna", "n");
        ProfiliUtente.Profilo p = ProfiliUtente.Crea(c(), "Anna", d);
        assertEquals(d, p.dati());
        assertEquals(d, ProfiliUtente.Leggi(c()).Trova(p.id()).dati());
        //Senza dati resta come prima
        assertEquals(ProfiliUtente.DatiContribuente.VUOTI, ProfiliUtente.Crea(c(), "Luca").dati());
    }

    @Test
    void unProfiloChiestoCheNonEsisteFermaIlProgramma() throws Exception {
        ProfiliUtente.Scelta s = ProfiliUtente.Risolvi(c(), "p-20260101-dead");
        assertNull(s.profilo());
        assertNotNull(s.errore());
        //Anche quando esiste nel registro ma la cartella è sparita
        ProfiliUtente.Profilo p = ProfiliUtente.Crea(c(), "Sparito");
        Files.delete(comune.resolve(p.cartella()));
        s = ProfiliUtente.Risolvi(c(), p.id());
        assertNull(s.profilo());
        assertNotNull(s.errore());
        //Senza argomento, se manca la cartella dell'ultimo si apre il predefinito con un avviso
        ProfiliUtente.PreparaRiaperturaAMano(c(), p.id());
        s = ProfiliUtente.Risolvi(c(), null);
        assertTrue(s.profilo().predefinito());
        assertNotNull(s.avviso());
    }

    @Test
    void unRegistroIlleggibileNonSiRiscriveMai() throws Exception {
        Path f = comune.resolve(ProfiliUtente.FILE_REGISTRO);
        Files.writeString(f, "{ questo non è json", StandardCharsets.UTF_8);
        ProfiliUtente.Registro r = ProfiliUtente.Leggi(c());
        assertFalse(r.leggibile);
        assertEquals(1, r.Elenco().size());
        assertFalse(ProfiliUtente.Scrivi(c(), r));
        assertThrows(java.io.IOException.class, () -> ProfiliUtente.Crea(c(), "Nuovo"));
        ProfiliUtente.SegnaAperto(c(), ProfiliUtente.ID_PREDEFINITO);
        assertEquals("{ questo non è json", Files.readString(f, StandardCharsets.UTF_8), "il file illeggibile resta com'era");
        ProfiliUtente.Scelta s = ProfiliUtente.Risolvi(c(), null);
        assertTrue(s.profilo().predefinito());
        assertNotNull(s.avviso());
    }

    @Test
    void unaCartellaFuoriDaProfiliRendeIlRegistroIlleggibile() throws Exception {
        //Un registro scritto a mano con una cartella che esce dalla cartella comune non si segue
        Files.writeString(comune.resolve(ProfiliUtente.FILE_REGISTRO),
                "{\"profili\":[{\"id\":\"x\",\"nome\":\"X\",\"cartella\":\"Profili/../../\"}]}", StandardCharsets.UTF_8);
        assertFalse(ProfiliUtente.Leggi(c()).leggibile);
        assertFalse(ProfiliUtente.CartellaValida("Profili/HOME/"));
        assertFalse(ProfiliUtente.CartellaValida("Profili/a b/"));
        assertTrue(ProfiliUtente.CartellaValida("Profili/p-20261206-abcd/"));
    }

    @Test
    void ilNuovoIdNonCollideConUnaCartellaGiaPresente() throws Exception {
        ProfiliUtente.Registro r = ProfiliUtente.Leggi(c());
        String id = ProfiliUtente.NuovoId(c(), r, LocalDate.of(2026, 12, 6));
        assertTrue(id.startsWith("p-20261206-"));
    }

    @Test
    void ilTitoloMostraIlProfiloSoloConPiuProfili() throws Exception {
        ProfiliUtente.Registro r = ProfiliUtente.Leggi(c());
        ProfiliUtente.Profilo pred = r.Trova(ProfiliUtente.ID_PREDEFINITO);
        assertEquals("Giacenze", ProfiliUtente.TitoloFinestra("Giacenze", r, pred));
        ProfiliUtente.Profilo p = ProfiliUtente.Crea(c(), "Anna");
        r = ProfiliUtente.Leggi(c());
        assertEquals("Giacenze - Anna", ProfiliUtente.TitoloFinestra("Giacenze", r, p));
    }

    @Test
    void argomentoProfilo() {
        assertEquals("abc", ProfiliUtente.DaArgomenti(new String[]{"--workdir", "/x/", "--profilo", "abc"}));
        assertNull(ProfiliUtente.DaArgomenti(new String[]{"--workdir", "/x/", "--profilo"}));
        assertNull(ProfiliUtente.DaArgomenti(new String[0]));
    }

    @Test
    void laSeminaPortaQuelloCheSiSceglieMaMaiCartelleStatiDellArchivioOChiaviExchange() throws Exception {
        //Profilo di origine: il predefinito, nella cartella comune
        VarStatiche.setWorkingDirectory(c());
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
        Principale.Mappa_EMoney.clear();
        Principale.Mappa_EMoney_CaseSensitive.clear();
        String layoutLungo = "{\"colonne\":[" + "1,".repeat(200) + "2]}";
        DatabaseH2.Opzioni_Scrivi("Tema", "Scuro");
        DatabaseH2.Opzioni_Scrivi("Finestra_Larghezza", "1600");
        DatabaseH2.Opzioni_Scrivi("ApiKey_Etherscan", "chiave-di-prova");
        DatabaseH2.Pers_Opzioni_Scrivi(LayoutColonneMovimenti.OPZIONE, layoutLungo);
        DatabaseH2.Pers_Opzioni_Scrivi(LayoutColonneMovimenti.OPZIONE_MIGRAZIONE_PNL_DERIVATI, "SI");
        DatabaseH2.Pers_Opzioni_Scrivi("Backup_CartellaEsterna", "/media/chiavetta/");
        DatabaseH2.Pers_Opzioni_Scrivi("PlusXWallet", "SI");
        DatabaseH2.Pers_Opzioni_Scrivi("RW_Rilevanza", "C");
        DatabaseH2.Pers_Opzioni_Scrivi("OKX_RipresaBills", "123456");
        DatabaseH2.Pers_Emoney_Scrivi("EURC", "2024-06-30", "NO");
        DatabaseH2.Pers_Emoney_Scrivi("usdc", "2024-06-30", "SI");

        ProfiliUtente.Semina soloAspetto = ProfiliUtente.Raccogli(true, false, false, false);
        assertEquals("Scuro", soloAspetto.principale().get("Tema"));
        assertFalse(soloAspetto.principale().containsKey("ApiKey_Etherscan"));
        assertFalse(soloAspetto.personale().containsKey("PlusXWallet"), "le impostazioni solo se scelte");
        assertTrue(soloAspetto.emoney().isEmpty(), "gli EMoney token solo se scelti");
        ProfiliUtente.Semina tutto = ProfiliUtente.Raccogli(true, true, true, true);
        assertEquals("chiave-di-prova", tutto.principale().get("ApiKey_Etherscan"));
        assertEquals("SI", tutto.personale().get("PlusXWallet"));
        assertEquals("C", tutto.personale().get("RW_Rilevanza"));
        assertEquals(2, tutto.emoney().size());
        assertFalse(tutto.personale().containsKey("Backup_CartellaEsterna"), "le cartelle dell'utente non si copiano");
        assertEquals(DeduzioneCommissioni.MAI, tutto.personale().get(DeduzioneCommissioni.OPZIONE), "chi non ha mai scelto è su «Mai», e la copia deve dirlo");
        assertFalse(soloAspetto.personale().containsKey(DeduzioneCommissioni.OPZIONE));
        assertFalse(tutto.personale().containsKey("OKX_RipresaBills"), "gli stati dell'archivio non si copiano mai");
        assertTrue(ProfiliUtente.Raccogli(false, false, false, false).vuota());

        ProfiliUtente.Profilo p = ProfiliUtente.Crea(c(), "Nuovo");
        String cartella = ProfiliUtente.CartellaDi(c(), p);
        ProfiliUtente.ScriviSemina(cartella, tutto);
        assertTrue(Files.exists(Path.of(cartella, ProfiliUtente.FILE_SEMINA)));

        //Prima apertura del profilo nuovo: database vuoti, si applica la semina
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
        Principale.Mappa_EMoney.clear();
        Principale.Mappa_EMoney_CaseSensitive.clear();
        VarStatiche.setWorkingDirectory(c());
        VarStatiche.setCartellaProfilo(cartella);
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
        assertTrue(Files.exists(Path.of(cartella, "personale.mv.db")), "i database del profilo nascono nella sua cartella");
        assertTrue(Files.exists(comune.resolve("prezzi.mv.db")));
        assertFalse(Files.exists(Path.of(cartella, "prezzi.mv.db")), "prezzi.mv.db è uno solo, nella cartella comune");
        assertNull(DatabaseH2.Opzioni_Leggi("Tema"));
        assertNull(DatabaseH2.Pers_Emoney_Leggi("EURC"));

        //come all'avvio: prima si chiede se l'archivio è nuovo, poi si copiano le preferenze, poi si scrive la scelta di norma se manca
        assertTrue(DeduzioneCommissioni.ArchivioNuovo());
        assertTrue(ProfiliUtente.ApplicaSemina(cartella) >= 9);
        DeduzioneCommissioni.ScegliPerUnArchivioNuovo();
        assertEquals(DeduzioneCommissioni.MAI, DeduzioneCommissioni.Scelta(), "vale quella copiata");
        assertFalse(Files.exists(Path.of(cartella, ProfiliUtente.FILE_SEMINA)), "la semina si cancella dopo l'uso (contiene chiavi)");
        assertEquals("Scuro", DatabaseH2.Opzioni_Leggi("Tema"));
        assertEquals("1600", DatabaseH2.Opzioni_Leggi("Finestra_Larghezza"));
        assertEquals("chiave-di-prova", DatabaseH2.Opzioni_Leggi("ApiKey_Etherscan"));
        assertEquals(layoutLungo, DatabaseH2.Pers_Opzioni_Leggi(LayoutColonneMovimenti.OPZIONE), "il layout lungo non si taglia");
        assertEquals("SI", DatabaseH2.Pers_Opzioni_Leggi(LayoutColonneMovimenti.OPZIONE_MIGRAZIONE_PNL_DERIVATI));
        assertEquals("SI", DatabaseH2.Pers_Opzioni_Leggi("PlusXWallet"));
        assertEquals("C", DatabaseH2.Pers_Opzioni_Leggi("RW_Rilevanza"));
        assertNull(DatabaseH2.Pers_Opzioni_Leggi("Backup_CartellaEsterna"));
        assertNull(DatabaseH2.Pers_Opzioni_Leggi("OKX_RipresaBills"));
        assertEquals("2024-06-30", DatabaseH2.Pers_Emoney_Leggi("EURC"));
        DatabaseH2.Pers_Emoney_PopolaMappaEmoney();
        assertEquals("SI", Principale.Mappa_EMoney_CaseSensitive.get("usdc"), "la marcatura case sensitive viaggia col token");
        //Senza file non fa niente
        assertEquals(0, ProfiliUtente.ApplicaSemina(cartella));
        Principale.Mappa_EMoney.clear();
        Principale.Mappa_EMoney_CaseSensitive.clear();
    }

    /** La scelta sulla deduzione delle commissioni: un archivio nuovo parte da «Fino al 2022», uno che c'era già resta su «Mai» anche se il database è stato rifatto. */
    @Test
    void laDeduzioneDelleCommissioniInUnArchivioNuovo() throws Exception {
        VarStatiche.setWorkingDirectory(c());
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
        assertEquals(DeduzioneCommissioni.MAI, DeduzioneCommissioni.Scelta(), "quando manca vale sempre «Mai»");
        Path movimenti = Path.of(VarStatiche.getFile_CryptoWallet());
        Files.writeString(movimenti, "un movimento");
        assertFalse(DeduzioneCommissioni.ArchivioNuovo(), "database rifatto, ma i movimenti ci sono ancora");
        Files.writeString(movimenti, "");
        assertTrue(DeduzioneCommissioni.ArchivioNuovo());
        Files.delete(movimenti);
        assertTrue(DeduzioneCommissioni.ArchivioNuovo());
        DeduzioneCommissioni.ScegliPerUnArchivioNuovo();
        assertEquals(DeduzioneCommissioni.FINO_2022, DeduzioneCommissioni.Scelta());
        //dal secondo avvio l'opzione che il primo scrive sempre c'è, anche se non si è importato niente
        DatabaseH2.Pers_Opzioni_CancellaOpzione(DeduzioneCommissioni.OPZIONE);
        DatabaseH2.Pers_Opzioni_Scrivi(Principale_OpzioniVista.SCAMBI_2022, "SI");
        assertFalse(DeduzioneCommissioni.ArchivioNuovo());
    }

    /** Chi reinstalla e rimette un backup di prima ritrova le scelte di quell'archivio: «Fino al 2022» dell'installazione nuova non deve restare e cambiare gli anni già dichiarati. */
    @Test
    void unBackupDiPrimaToglieLaSceltaDellInstallazioneNuova() throws Exception {
        VarStatiche.setWorkingDirectory(c());
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
        new java.io.File(VarStatiche.getCartella_ArchivioBackup()).mkdirs();
        new java.io.File(VarStatiche.getCartella_DocumentiFonte()).mkdirs();
        Principale.MappaCryptoWallet.clear();
        String[] v = new String[Importazioni.ColonneTabella];
        java.util.Arrays.fill(v, "");
        v[0] = "20210115103000_Binance_1_1_AC";
        v[1] = "2021-01-15 10:30";
        v[3] = "Binance";
        Principale.MappaCryptoWallet.put(v[0], v);
        Importazioni.Scrivi_Movimenti_Crypto(Principale.MappaCryptoWallet, false);
        DatabaseH2.Pers_Opzioni_Scrivi("PlusXWallet", "SI");
        java.io.File zip = Backup_Restore.Esegui(new Backup_Restore.OpzioniBackup(), null);
        assertNotNull(zip);
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
        Principale.MappaCryptoWallet.clear();

        Path nuova = Files.createDirectory(comune.resolve("nuova"));
        VarStatiche.setWorkingDirectory(nuova + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
        new java.io.File(VarStatiche.getCartella_ArchivioBackup()).mkdirs();
        new java.io.File(VarStatiche.getCartella_DocumentiFonte()).mkdirs();
        assertTrue(DeduzioneCommissioni.ArchivioNuovo());
        DeduzioneCommissioni.ScegliPerUnArchivioNuovo();
        assertEquals(DeduzioneCommissioni.FINO_2022, DeduzioneCommissioni.Scelta());
        Backup_Restore.EsitoRipristino e = Backup_Restore.Ripristina(zip, Backup_Restore.LeggiManifest(zip).GruppiPresenti(), null);
        assertTrue(e.Riuscito, e.Avvisi::toString);
        assertEquals("SI", DatabaseH2.Pers_Opzioni_Leggi("PlusXWallet"));
        assertTrue(DeduzioneCommissioni.MaiScelta());
        assertEquals(DeduzioneCommissioni.MAI, DeduzioneCommissioni.Scelta());
        Principale.MappaCryptoWallet.clear();
    }

    /** Lo stesso lasciando fuori le opzioni di calcolo: «Fino al 2022» l'aveva scritta il programma e se ne va, una scelta dell'utente resta. */
    @Test
    void unBackupDiPrimaSenzaLeOpzioniToglieSoloLaSceltaDelProgramma() throws Exception {
        VarStatiche.setWorkingDirectory(c());
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
        new java.io.File(VarStatiche.getCartella_ArchivioBackup()).mkdirs();
        new java.io.File(VarStatiche.getCartella_DocumentiFonte()).mkdirs();
        Principale.MappaCryptoWallet.clear();
        String[] v = new String[Importazioni.ColonneTabella];
        java.util.Arrays.fill(v, "");
        v[0] = "20210115103000_Binance_1_1_AC";
        v[1] = "2021-01-15 10:30";
        v[3] = "Binance";
        Principale.MappaCryptoWallet.put(v[0], v);
        Importazioni.Scrivi_Movimenti_Crypto(Principale.MappaCryptoWallet, false);
        java.io.File mai = Backup_Restore.Esegui(new Backup_Restore.OpzioniBackup(), null);
        DatabaseH2.Pers_Opzioni_Scrivi(DeduzioneCommissioni.OPZIONE, DeduzioneCommissioni.MAI);
        java.io.File maiScritto = Backup_Restore.Esegui(new Backup_Restore.OpzioniBackup(), null);
        DatabaseH2.Pers_Opzioni_Scrivi(DeduzioneCommissioni.OPZIONE, DeduzioneCommissioni.FINO_2022);
        java.io.File dedotte = Backup_Restore.Esegui(new Backup_Restore.OpzioniBackup(), null);
        java.util.Set<Backup_Restore.Gruppo> senza = java.util.EnumSet.of(Backup_Restore.Gruppo.MOVIMENTI, Backup_Restore.Gruppo.GRUPPI_WALLET);

        for (java.io.File zip : java.util.List.of(mai, maiScritto)) {
            nuova();
            Backup_Restore.EsitoRipristino e = Backup_Restore.Ripristina(zip, senza, null);
            assertTrue(e.Riuscito && e.DeduzioneTolta, e.Avvisi::toString);
            assertEquals(DeduzioneCommissioni.MAI, DeduzioneCommissioni.Scelta());
            assertEquals(zip == mai, DeduzioneCommissioni.MaiScelta(), "resta com'era là: mai scelta, o scelta «Mai»");
            assertFalse(DeduzioneCommissioni.DelProgramma());
        }
        nuova();
        assertFalse(Backup_Restore.Ripristina(dedotte, senza, null).DeduzioneTolta, "quel backup le deduceva già");
        assertEquals(DeduzioneCommissioni.FINO_2022, DeduzioneCommissioni.Scelta());
        nuova();
        assertFalse(Backup_Restore.Ripristina(mai, java.util.EnumSet.of(Backup_Restore.Gruppo.GRUPPI_WALLET), null).DeduzioneTolta, "i movimenti sono ancora quelli di adesso");
        assertEquals(DeduzioneCommissioni.FINO_2022, DeduzioneCommissioni.Scelta());
        //l'utente l'ha confermata scegliendola, o ne ha presa un'altra
        for (String sua : java.util.List.of(DeduzioneCommissioni.FINO_2022, DeduzioneCommissioni.SEMPRE)) {
            nuova();
            DatabaseH2.Pers_Opzioni_Scrivi(DeduzioneCommissioni.OPZIONE, sua);
            DeduzioneCommissioni.DelProgramma(false);
            assertFalse(Backup_Restore.Ripristina(mai, senza, null).DeduzioneTolta);
            assertEquals(sua, DeduzioneCommissioni.Scelta());
        }
        Principale.MappaCryptoWallet.clear();
    }

    /** Come al primo avvio in un archivio nuovo. */
    private static void nuova() {
        DatabaseH2.Pers_Opzioni_CancellaOpzione(DeduzioneCommissioni.OPZIONE);
        DeduzioneCommissioni.DelProgramma(false);
        DeduzioneCommissioni.ScegliPerUnArchivioNuovo();
        assertTrue(DeduzioneCommissioni.DelProgramma());
    }

    /**
     * Copia del profilo aperto: un backup del profilo spostato nella cartella del nuovo, ripristinato alla prima apertura
     * prima della semina. Il backup si cancella, i dati (movimenti, opzioni, EMoney Token) sono nel nuovo profilo.
     */
    @Test
    void laCopiaDelProfiloRipristinaIlBackupAllaPrimaApertura() throws Exception {
        VarStatiche.setWorkingDirectory(c());
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
        new java.io.File(VarStatiche.getCartella_ArchivioBackup()).mkdirs();
        new java.io.File(VarStatiche.getCartella_DocumentiFonte()).mkdirs();
        Principale.MappaCryptoWallet.clear();
        Principale.Mappa_EMoney.clear();
        Principale.Mappa_EMoney_CaseSensitive.clear();
        String[] v = new String[Importazioni.ColonneTabella];
        java.util.Arrays.fill(v, "");
        v[0] = "20240115103000_Binance_1_1_AC";
        v[1] = "2024-01-15 10:30";
        v[3] = "Binance";
        Principale.MappaCryptoWallet.put(v[0], v);
        Importazioni.Scrivi_Movimenti_Crypto(Principale.MappaCryptoWallet, false);
        DatabaseH2.Pers_Opzioni_Scrivi("PlusXWallet", "SI");
        DatabaseH2.Pers_Opzioni_Scrivi("OKX_RipresaBills", "123456");
        DatabaseH2.Pers_Emoney_Scrivi("EURC", "2024-06-30", "NO");
        DatabaseH2.Opzioni_Scrivi("Tema", "Scuro");
        java.io.File zip = Backup_Restore.Esegui(new Backup_Restore.OpzioniBackup(), null);
        assertNotNull(zip);

        ProfiliUtente.Profilo p = ProfiliUtente.Crea(c(), "Copia");
        String cartella = ProfiliUtente.CartellaDi(c(), p);
        ProfiliUtente.PreparaRipristino(cartella, zip, true);
        ProfiliUtente.ScriviSemina(cartella, ProfiliUtente.Raccogli(true, false, false, false));
        assertFalse(zip.exists(), "il backup della copia si sposta, non resta fra quelli del profilo aperto");
        assertTrue(ProfiliUtente.HaRipristinoIniziale(cartella));

        //Prima apertura del nuovo profilo
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
        Principale.MappaCryptoWallet.clear();
        VarStatiche.setWorkingDirectory(c());
        VarStatiche.setCartellaProfilo(cartella);
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
        assertNull(ProfiliUtente.ApplicaRipristinoIniziale(cartella));
        assertFalse(DeduzioneCommissioni.ArchivioNuovo(), "è la copia di un archivio che c'era già");
        ProfiliUtente.ApplicaSemina(cartella);
        assertTrue(DeduzioneCommissioni.MaiScelta(), "resta com'era nell'originale");
        assertFalse(ProfiliUtente.HaRipristinoIniziale(cartella), "ripristinato, il backup si cancella");
        assertTrue(Files.readString(Path.of(VarStatiche.getFile_CryptoWallet())).contains("20240115103000_Binance_1_1_AC"));
        assertEquals("SI", DatabaseH2.Pers_Opzioni_Leggi("PlusXWallet"));
        assertEquals("123456", DatabaseH2.Pers_Opzioni_Leggi("OKX_RipresaBills"), "una copia dello stesso archivio porta anche i suoi stati");
        assertEquals("2024-06-30", DatabaseH2.Pers_Emoney_Leggi("EURC"));
        assertEquals("Scuro", DatabaseH2.Opzioni_Leggi("Tema"), "il tema, che i backup non hanno, arriva dalla semina");
        Principale.MappaCryptoWallet.clear();
        Principale.Mappa_EMoney.clear();
        Principale.Mappa_EMoney_CaseSensitive.clear();
    }

    @Test
    void unBackupInizialeIlleggibileSiMetteDaParteENonSiRiprova() throws Exception {
        ProfiliUtente.Profilo p = ProfiliUtente.Crea(c(), "Rotto");
        String cartella = ProfiliUtente.CartellaDi(c(), p);
        Files.writeString(Path.of(cartella, ProfiliUtente.FILE_RIPRISTINO), "non è uno zip");
        String avviso = ProfiliUtente.ApplicaRipristinoIniziale(cartella);
        assertNotNull(avviso);
        assertFalse(ProfiliUtente.HaRipristinoIniziale(cartella));
        assertTrue(Files.exists(Path.of(cartella, ProfiliUtente.FILE_RIPRISTINO_NON_RIUSCITO)));
        assertNull(ProfiliUtente.ApplicaRipristinoIniziale(cartella), "al prossimo avvio non si riprova");
    }

    /** Ogni impostazione dell'elenco chiuso è davvero letta o scritta da qualche parte (un nome sbagliato non si copierebbe mai). */
    @Test
    void leImpostazioniDaCopiareSonoOpzioniVere() throws Exception {
        StringBuilder sorgenti = new StringBuilder();
        try (var file = Files.list(Path.of("src/main/java/com/giacenzecrypto/giacenze_crypto"))) {
            for (Path f : (Iterable<Path>) file::iterator) {
                if (!f.getFileName().toString().equals("ProfiliUtente.java")) {
                    sorgenti.append(new String(Files.readAllBytes(f), StandardCharsets.UTF_8));
                }
            }
        }
        for (String k : ProfiliUtente.PERSONALE_IMPOSTAZIONI) {
            assertTrue(sorgenti.indexOf("\"" + k + "\"") >= 0, "opzione sconosciuta nell'elenco delle impostazioni: " + k);
        }
        assertEquals(ProfiliUtente.PERSONALE_IMPOSTAZIONI.size(), new java.util.HashSet<>(ProfiliUtente.PERSONALE_IMPOSTAZIONI).size(),
                "nessuna impostazione ripetuta");
    }

    // ---- dati anagrafici per il modello F24 (nascita, sesso, domicilio), 17/12/2026

    private static ProfiliUtente.DatiAnagrafici anag(String data, String sesso, String comuneN, String provN, String comuneD, String provD, String via) {
        return new ProfiliUtente.DatiAnagrafici(data, sesso, comuneN, provN, comuneD, provD, via);
    }

    @Test
    void idatiAnagraficiSiSalvanoSiRileggonoESiRipulisconoNelRegistro() throws Exception {
        ProfiliUtente.Profilo p = ProfiliUtente.Crea(c(), "Anna");
        ProfiliUtente.DatiContribuente d = ProfiliUtente.DatiValidi("Anna", "Bianchi", "bncnna80d45f205q", "una nota",
                anag("25/04/1980", "f", "  Milano ", "mi", "Roma", "rm", "Via   Verdi   10"));
        assertEquals("1980-04-25", d.anagrafica().dataNascita(), "si conserva aaaa-mm-gg");
        assertEquals(java.time.LocalDate.of(1980, 4, 25), d.anagrafica().nascita());
        assertEquals("F", d.anagrafica().sesso());
        assertEquals("Milano", d.anagrafica().comuneNascita());
        assertEquals("MI", d.anagrafica().provinciaNascita());
        assertEquals("RM", d.anagrafica().provinciaDomicilio());
        assertEquals("Via Verdi 10", d.anagrafica().indirizzo());
        ProfiliUtente.ModificaDati(c(), p.id(), "Anna", d);
        assertEquals(d, ProfiliUtente.Leggi(c()).Trova(p.id()).dati());
        //Aprire e risalvare il registro non perdono i dati
        ProfiliUtente.SegnaAperto(c(), p.id());
        assertEquals(d, ProfiliUtente.Leggi(c()).Trova(p.id()).dati());
        assertTrue(Files.readString(comune.resolve(ProfiliUtente.FILE_REGISTRO)).contains("dataNascita"));
        //Senza dati anagrafici le chiavi non ci sono: un registro senza dati resta identico a prima
        ProfiliUtente.ModificaDati(c(), p.id(), "Anna", new ProfiliUtente.DatiContribuente("Anna", "Bianchi", "ABC", ""));
        String json = Files.readString(comune.resolve(ProfiliUtente.FILE_REGISTRO));
        for (String chiave : new String[]{"dataNascita", "comuneNascita", "provinciaNascita", "comuneDomicilio", "provinciaDomicilio", "indirizzoDomicilio"}) {
            assertFalse(json.contains(chiave), chiave);
        }
        assertEquals(ProfiliUtente.DatiAnagrafici.VUOTI, ProfiliUtente.Leggi(c()).Trova(p.id()).dati().anagrafica());
    }

    @Test
    void laDataDiNascitaAccettaAncheLaFormaIso() throws Exception {
        assertEquals("1980-04-25", ProfiliUtente.DatiValidi("", "", "", "", anag("1980-04-25", "", "", "", "", "", "")).anagrafica().dataNascita());
        assertEquals("", ProfiliUtente.DatiValidi("", "", "", "", anag("", "", "", "", "", "", "")).anagrafica().dataNascita());
    }

    @Test
    void idatiAnagraficiNonValidiSiRifiutanoConUnMessaggio() {
        for (String data : new String[]{"31/02/1980", "1980-13-01", "25-04-1980", "domani", "01/01/1899", "01/01/2999"}) {
            assertThrows(java.io.IOException.class, () -> ProfiliUtente.DatiValidi("", "", "", "", anag(data, "", "", "", "", "", "")), data);
        }
        assertThrows(java.io.IOException.class, () -> ProfiliUtente.DatiValidi("", "", "", "", anag("", "X", "", "", "", "", "")));
        for (String prov : new String[]{"MIL", "M1", "M", "12"}) {
            assertThrows(java.io.IOException.class, () -> ProfiliUtente.DatiValidi("", "", "", "", anag("", "", "", prov, "", "", "")), prov);
            assertThrows(java.io.IOException.class, () -> ProfiliUtente.DatiValidi("", "", "", "", anag("", "", "", "", "", prov, "")), prov);
        }
        assertThrows(java.io.IOException.class, () -> ProfiliUtente.DatiValidi("", "", "", "",
                anag("", "", "x".repeat(ProfiliUtente.COMUNE_MAX + 1), "", "", "", "")));
        assertThrows(java.io.IOException.class, () -> ProfiliUtente.DatiValidi("", "", "", "",
                anag("", "", "", "", "", "", "x".repeat(ProfiliUtente.INDIRIZZO_MAX + 1))));
        //L'estero si indica con EE
        org.junit.jupiter.api.Assertions.assertDoesNotThrow(() -> ProfiliUtente.DatiValidi("", "", "", "", anag("", "", "Parigi", "ee", "", "", "")));
    }

    @Test
    void ilCostruttoreAQuattroArgomentiResta() {
        ProfiliUtente.DatiContribuente d = new ProfiliUtente.DatiContribuente("Anna", "Bianchi", "ABC", "n");
        assertEquals(ProfiliUtente.DatiAnagrafici.VUOTI, d.anagrafica());
        assertTrue(ProfiliUtente.DatiAnagrafici.VUOTI.vuoti());
    }

    @Test
    void idatiAnagraficiNonEntranoMaiNellaRigaDelleDichiarazioni() throws Exception {
        ProfiliUtente.DatiContribuente d = ProfiliUtente.DatiValidi("Anna", "Bianchi", "BNCNNA80D45F205Q", "",
                anag("25/04/1980", "F", "Milano", "MI", "Roma", "RM", "Via Verdi 10"));
        String riga = d.riga();
        assertEquals("Contribuente: Bianchi Anna - Codice fiscale: BNCNNA80D45F205Q", riga);
        for (String dato : new String[]{"Milano", "Roma", "Verdi", "1980"}) assertFalse(riga.contains(dato), riga);
    }
}
