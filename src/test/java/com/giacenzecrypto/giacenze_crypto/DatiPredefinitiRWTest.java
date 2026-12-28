package com.giacenzecrypto.giacenze_crypto;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link DatiPredefinitiRW} (parse del JSON dei predefiniti, copia nel jar) e il reconcile
 * {@link Principale_GruppiWalletRW#Pers_RW_SeminaERiconcilia()} : semina su DB vuoto, rispetto delle
 * righe {@code UTENTE}, hash stabile. DB H2 temporaneo come {@link DatabaseH2_RwConfigTest}.
 */
class DatiPredefinitiRWTest {

    @TempDir
    static Path tempDir;

    @BeforeAll
    static void apre() {
        VarStatiche.setWorkingDirectory(tempDir.toString() + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
    }

    @AfterAll
    static void chiude() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @Test
    void carica_dalJar_haI18ExchangeENoteBinance() {
        DatiPredefinitiRW p = DatiPredefinitiRW.Carica();
        assertNotNull(p, "RW_Predefiniti.json deve essere leggibile (copia nel jar)");
        assertEquals(18, p.exchange().size());
        assertNotNull(p.exchangePerId("BINANCE"), "lookup case-insensitive");
        assertEquals("Wallet 101", p.exchangePerId("binance").gruppo);
        // hash stabile fra due letture
        assertEquals(p.hash(), DatiPredefinitiRW.Carica().hash());
        assertFalse(p.hash().isBlank());
    }

    @Test
    void ogniExchangeNoto_haIdENomeEGruppoUnici_eLeGrafieTornanoAlSuoId() {
        //L'elenco degli exchange noti e' solo il JSON (non c'e' piu' una tabella nel codice da tenere allineata):
        //il gruppo wallet preconfigurato di un exchange e' quello scritto nel suo "gruppo", e ogni grafia del nome
        //sorgente ("okex", "nexo pro", ...) deve riportare all'exchange che la dichiara
        DatiPredefinitiRW p = DatiPredefinitiRW.Carica();
        assertNotNull(p);
        java.util.Set<String> id = new java.util.HashSet<>();
        java.util.Set<String> gruppi = new java.util.HashSet<>();
        for (DatiPredefinitiRW.ExchangePredef ex : p.exchange()) {
            assertTrue(id.add(ex.id.toLowerCase()), "id duplicato: " + ex.id);
            assertFalse(ex.gruppo.isBlank(), "exchange senza gruppo wallet: " + ex.id);
            assertTrue(gruppi.add(ex.gruppo), "due exchange nello stesso gruppo: " + ex.gruppo);
            assertEquals(ex.gruppo, Principale_GruppiWalletRW.gruppoPreconfigurato(ex.id), ex.id);
            assertTrue(Principale_GruppiWalletRW.gruppoEPredefinito(ex.gruppo), ex.gruppo);
            assertEquals(ex.id, Principale_GruppiWalletRW.exchangeIdDaSorgente(ex.nome), ex.nome);
            for (String ns : ex.nomiSorgente) {
                assertEquals(ex.id, Principale_GruppiWalletRW.exchangeIdDaSorgente(ns), ns);
            }
        }
    }

    @Test
    void bybitEU_eUnExchangeDistintoDaBybit() {
        //Bybit EU GmbH e' un intermediario diverso da Bybit globale: il confronto sul nome sorgente e'
        //esatto, quindi "Bybit EU" (nomeExchange delle config 'Bybit EU ...') non deve finire nel gruppo di Bybit
        assertEquals("bybit", Principale_GruppiWalletRW.exchangeIdDaSorgente("Bybit"));
        assertEquals("bybiteu", Principale_GruppiWalletRW.exchangeIdDaSorgente("Bybit EU"));
        assertEquals("Wallet 109", Principale_GruppiWalletRW.gruppoPreconfigurato("bybit"));
        assertEquals("Wallet 116", Principale_GruppiWalletRW.gruppoPreconfigurato("bybiteu"));
        //L'Austria (Bybit EU GmbH) sta solo sul gruppo di Bybit EU: su Bybit globale era un intermediario non suo
        java.util.Map<String, java.util.List<String>> chiavi = new java.util.HashMap<>();
        for (DatiPredefinitiRW.GruppoPeriodiPredef g : DatiPredefinitiRW.Carica().periodiDetenzioneGruppi()) {
            for (DatiPredefinitiRW.PeriodoDetPredef pd : g.periodi) {
                chiavi.computeIfAbsent(g.gruppo, k -> new java.util.ArrayList<>()).add(pd.chiave);
            }
        }
        assertNull(chiavi.get("Wallet 109"), "Bybit globale senza periodi predefiniti");
        assertEquals(java.util.List.of("bybiteu-mica"), chiavi.get("Wallet 116"));
    }

    @Test
    void nomiSorgente_vengonoLettiDalJson() {
        DatiPredefinitiRW p = DatiPredefinitiRW.Carica();
        assertNotNull(p);
        assertTrue(p.exchangePerId("nexo").nomiSorgente.contains("nexo pro"));
        assertTrue(p.exchangePerId("okx").nomiSorgente.contains("okex"));
        assertTrue(p.exchangePerId("cryptocom").nomiSorgente.containsAll(
                java.util.List.of("crypto.com app", "crypto.com exchange", "crypto com", "cdc")));
        DatiPredefinitiRW q = DatiPredefinitiRW.Interpreta(
                "{\"exchange\":[{\"id\":\"xx\",\"nome\":\"Xx\",\"gruppo\":\"Wallet 200\","
                + "\"nomiSorgente\":[\" Xx Pro \",\"\"]}]}", "prova");
        assertEquals(java.util.List.of("xx pro"), q.exchangePerId("xx").nomiSorgente);
    }

    @Test
    void interpreta_jsonNonValido_ritornaNull() {
        assertNull(DatiPredefinitiRW.Interpreta("non e' json", "prova"));
        assertNull(DatiPredefinitiRW.Interpreta("{\"versione\":\"x\"}", "prova"), "senza exchange = non valido");
    }

    @Test
    void reconcile_haSeminatoIGruppiComeSistema() {
        // Il reconcile è già girato in CreaoCollegaDatabase().
        assertEquals(Principale_GruppiWalletRW.ORIGINE_SISTEMA,
                DatabaseH2.Pers_GruppoAlias_Leggi("Wallet 101")[3]);
        // periodi di detenzione Binance predefiniti (bollo fino al 30/06/2026, poi NO)
        List<String[]> per = DatabaseH2.Pers_GruppoPeriodoRW_LeggiGruppo("Wallet 101");
        assertEquals(2, per.size());
        assertEquals(Principale_GruppiWalletRW.ORIGINE_SISTEMA, per.get(0)[13]);
        assertEquals("binance-crypto-bollo", per.get(0)[14]);
    }

    @Test
    void reconcile_iPeriodiFiscaliDellExchangeDiventanoRighiFiatDelSuoGruppo() {
        // Coinbase : due righi FIAT sul suo gruppo, con i dati fiscali delle due entità legali
        List<String[]> per = DatabaseH2.Pers_GruppoPeriodoRW_LeggiGruppo("Wallet 102");
        assertEquals(2, per.size());
        for (String[] r : per) {
            assertEquals("FIAT", r[2]);
        }
        // ordinati per progressivo : prima l'entità irlandese, poi quella lussemburghese
        assertEquals("2025-06-19", per.get(0)[5]);
        assertEquals("040", per.get(0)[15]);
        assertEquals("2025-06-20", per.get(1)[4]);
        assertEquals("092", per.get(1)[15]);
        assertEquals("LU36476644", per.get(1)[16]);
        assertEquals(Principale_GruppiWalletRW.MOD_SOLO_RESIDUO, per.get(1)[10]);
        assertNull(per.get(1)[19], "l'identificativo ISEE non si semina mai");
    }

    @Test
    void reconcile_nonToccaUnaRigaUtente() {
        // marco il periodo di Kraken come personalizzato, poi forzo un nuovo giro di reconcile.
        // Kraken e non Coinbase apposta : così questo test non tocca il gruppo su cui lavora
        // reconcile_iPeriodiFiscaliDellExchangeDiventanoRighiFiatDelSuoGruppo, qualunque sia
        // l'ordine con cui JUnit esegue i metodi.
        DatabaseH2.Pers_GruppoPeriodoRW_Scrivi("Wallet 103", "FIAT", 1, "2025-06-25", null,
                null, null, null, null, "SOLO_RESIDUO", "SOLO_RESIDUO", null,
                Principale_GruppiWalletRW.ORIGINE_UTENTE, "kraken-mica",
                "040", "P.IVA mia", "nota mia", "fonte mia", "E-mio-ISEE", "SI");
        DatabaseH2.Pers_Opzioni_Scrivi(Principale_GruppiWalletRW.OPZIONE_HASH_PREDEFINITI, "hash-vecchio");
        Principale_GruppiWalletRW.Pers_RW_SeminaERiconcilia();

        String[] r = DatabaseH2.Pers_GruppoPeriodoRW_LeggiGruppo("Wallet 103").get(0);
        assertEquals("P.IVA mia", r[16], "una riga UTENTE non deve essere sovrascritta dal reconcile");
        assertEquals("E-mio-ISEE", r[19]);
        // e l'hash è stato riscritto a quello corrente
        assertEquals(DatiPredefinitiRW.Carica().hash(),
                DatabaseH2.Pers_Opzioni_Leggi(Principale_GruppiWalletRW.OPZIONE_HASH_PREDEFINITI));
    }

    /** Quello che fa l'arrivo di un file diverso. */
    private static void fileNuovo() {
        DatabaseH2.Pers_Opzioni_Scrivi(Principale_GruppiWalletRW.OPZIONE_HASH_PREDEFINITI, "hash-vecchio");
        Principale_GruppiWalletRW.Pers_RW_SeminaERiconcilia();
    }

    @Test
    void ilNomeDatoDallUtenteAUnExchangeResta() {
        //B37: tornava quello dell'exchange al primo file diverso
        Principale_GruppiWalletRW.Rinomina("Wallet 106", "Bitpanda di casa");
        fileNuovo();
        assertEquals("Bitpanda di casa", DatabaseH2.Pers_GruppoAlias_Leggi("Wallet 106")[1]);
        assertEquals("Bitstamp", DatabaseH2.Pers_GruppoAlias_Leggi("Wallet 112")[1], "chi non è stato rinominato segue il file");
    }

    @Test
    void iPeriodiEliminatiDallUtenteNonTornanoDaSoli() {
        //B38: un gruppo svuotato sembrava mai seminato, e al primo file diverso i periodi tornavano
        String g = "Wallet 104";
        List<String[]> suoi = Principale_GruppiWalletRW.caricaPeriodi(g);
        assertEquals(1, suoi.size());
        assertTrue(Principale_GruppiWalletRW.salvaPeriodi(g, List.of()).isEmpty());
        fileNuovo();
        assertTrue(Principale_GruppiWalletRW.caricaPeriodi(g).isEmpty(), "tornato da solo");
        //rimessi dall'utente, tornano a seguire il file
        Principale_GruppiWalletRW.salvaPeriodi(g, Principale_GruppiWalletRW.ripristinaTuttiAlDefault(g));
        assertTrue(Principale_GruppiWalletRW.PredefinitiTolti().stream().noneMatch(t -> t.startsWith(g)));
        fileNuovo();
        assertEquals(1, Principale_GruppiWalletRW.caricaPeriodi(g).size());
    }

    @Test
    void uneliminatoSoloNonTornaEGliAltriRestano() {
        String g = "Wallet 101";
        List<String[]> suoi = Principale_GruppiWalletRW.caricaPeriodi(g);
        try {
            Principale_GruppiWalletRW.salvaPeriodi(g, java.util.Collections.singletonList(suoi.get(1)));
            fileNuovo();
            List<String[]> dopo = Principale_GruppiWalletRW.caricaPeriodi(g);
            assertEquals(1, dopo.size());
            assertEquals("binance-crypto-nobollo", dopo.get(0)[Principale_GruppiWalletRW.COL_CHIAVE_DEFAULT]);
        } finally {
            Principale_GruppiWalletRW.salvaPeriodi(g, Principale_GruppiWalletRW.ripristinaTuttiAlDefault(g));
        }
    }

    @Test
    void reconcile_toglieDaBybitGlobaleIlPeriodoAustriacoDiSistema() {
        // Installazione allineata al file precedente: il rigo FIAT di Bybit EU GmbH stava sul gruppo di
        // Bybit globale. Togliendolo dal JSON il reconcile lo cancella, perche' e' di SISTEMA.
        DatabaseH2.Pers_GruppoPeriodoRW_Scrivi("Wallet 109", "FIAT", 1, "2025-05-28", null,
                null, null, null, null, "SOLO_RESIDUO", "SOLO_RESIDUO", null,
                Principale_GruppiWalletRW.ORIGINE_SISTEMA, "bybit-mica",
                "008", "636180i", "Bybit EU GmbH", "FMA", null, null);
        DatabaseH2.Pers_Opzioni_Scrivi(Principale_GruppiWalletRW.OPZIONE_HASH_PREDEFINITI, "hash-vecchio");
        Principale_GruppiWalletRW.Pers_RW_SeminaERiconcilia();

        assertTrue(DatabaseH2.Pers_GruppoPeriodoRW_LeggiGruppo("Wallet 109").isEmpty());
        List<String[]> eu = DatabaseH2.Pers_GruppoPeriodoRW_LeggiGruppo("Wallet 116");
        assertEquals(1, eu.size());
        assertEquals("008", eu.get(0)[15]);
        assertEquals("bybiteu-mica", eu.get(0)[14]);
    }

    @Test
    void identificativiFiscaliPredefiniti_diventanoUnCodiceOperatoreValidoPerLaDsu() {
        //Il codice operatore dell'ISEE e' "E" + identificativo (solo lettere e cifre, al massimo 15): un
        //predefinito piu' lungo costringerebbe l'utente a correggerlo a mano in ogni DSU.
        DatiPredefinitiRW p = DatiPredefinitiRW.Carica();
        assertNotNull(p);
        int controllati = 0;
        for (DatiPredefinitiRW.GruppoPeriodiPredef g : p.periodiDetenzioneGruppi()) {
            for (DatiPredefinitiRW.PeriodoDetPredef pd : g.periodi) {
                if (pd.identificativoFiscale == null || pd.identificativoFiscale.isBlank()) {
                    continue;
                }
                String cod = pd.identificativoFiscale.toUpperCase().replaceAll("[^A-Z0-9]", "");
                assertFalse(cod.isEmpty(), pd.chiave);
                assertTrue(cod.length() <= Calcoli_ISEE.MAX_CODICE_ESTERO, pd.chiave + ": " + cod);
                controllati++;
            }
        }
        assertTrue(controllati >= 8, "controllati " + controllati);
    }

    @Test
    void noteEFontiDeiPredefiniti_stannoNellaColonnaDelDatabase() {
        //NOTEFISCALI e' VARCHAR(1000): una nota piu' lunga fa fallire la scrittura del rigo (solo un errore nel log).
        DatiPredefinitiRW p = DatiPredefinitiRW.Carica();
        assertNotNull(p);
        for (DatiPredefinitiRW.GruppoPeriodiPredef g : p.periodiDetenzioneGruppi()) {
            for (DatiPredefinitiRW.PeriodoDetPredef pd : g.periodi) {
                if (pd.note != null) assertTrue(pd.note.length() <= 1000, pd.chiave + ": nota di " + pd.note.length());
                if (pd.fonte != null) assertTrue(pd.fonte.length() <= 1000, pd.chiave + ": fonte di " + pd.fonte.length());
            }
        }
    }

    @Test
    void testoPerLaDsu_ogniPeriodoConNotaHaLeRigheESenzaFrasiDiLavoro() {
        //'noteDsu' finisce nel prospetto DSU: una riga per dato, la prima e' la denominazione, niente dubbi ne' punto e virgola.
        DatiPredefinitiRW p = DatiPredefinitiRW.Carica();
        assertNotNull(p);
        String[] vietate = {"forse", "da verificare", "da confermare", "da reperire", "non reperita", "a scelta dell'utente",
            "lasciata vuota", "~"};
        int controllati = 0;
        for (DatiPredefinitiRW.GruppoPeriodiPredef g : p.periodiDetenzioneGruppi()) {
            for (DatiPredefinitiRW.PeriodoDetPredef pd : g.periodi) {
                if (pd.note == null || pd.note.isBlank()) {
                    continue;
                }
                controllati++;
                assertTrue(pd.noteDsu.size() >= 2, pd.chiave + ": il testo per la DSU ha la denominazione e almeno un riferimento");
                for (String riga : pd.noteDsu) {
                    assertFalse(riga.contains(";"), pd.chiave + ": niente punto e virgola in \"" + riga + "\"");
                    for (String v : vietate) {
                        assertFalse(riga.toLowerCase().contains(v), pd.chiave + ": frase di lavoro \"" + v + "\" in \"" + riga + "\"");
                    }
                }
            }
        }
        assertTrue(controllati >= 8, "controllati " + controllati);
    }

    @Test
    void partiteIvaVerificateSuVies_sonoNeiPredefiniti() {
        //Partite IVA controllate su VIES il 14/12/2026 (la denominazione di VIES coincideva con l'entita'):
        //non vanno sostituite da un numero di registro senza un motivo.
        DatiPredefinitiRW p = DatiPredefinitiRW.Carica();
        assertNotNull(p);
        java.util.Map<String, String> attesi = java.util.Map.of(
                "coinbase-mica", "LU36476644", "bitpanda-mica", "ATU78580117",
                "kucoin-mica", "ATU81794426", "revolut-mica", "CY10430310Q",
                "bitstamp-mica", "LU27823117", "bybiteu-mica", "ATU81320713");
        java.util.Map<String, String> trovati = new java.util.HashMap<>();
        for (DatiPredefinitiRW.GruppoPeriodiPredef g : p.periodiDetenzioneGruppi()) {
            for (DatiPredefinitiRW.PeriodoDetPredef pd : g.periodi) {
                trovati.put(pd.chiave, pd.identificativoFiscale);
            }
        }
        for (java.util.Map.Entry<String, String> e : attesi.entrySet()) {
            assertEquals(e.getValue(), trovati.get(e.getKey()), e.getKey());
        }
    }
}
