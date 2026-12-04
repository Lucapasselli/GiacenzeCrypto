package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/**
 * I prezzi personalizzati salvati per nome (righe senza indirizzo o senza rete, quelle scritte a mano) seguono il nome nuovo di un NFT:
 * migrazione dell'archivio ({@link IdentitaNFT#NormalizzaArchivio}) e divisione per numero ({@link Principale_ConversioneNFT}). Quelli
 * per indirizzo e rete non dipendono dal nome. Dati inventati, nessuna rete.
 */
class PrezziPersonaliNFTTest {

    private static final String A = "0xaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";
    private static final String DATA = "2024-03-01 10:00";

    @TempDir
    static Path tempDir;

    @BeforeAll
    static void apreDatabaseTemporaneo() {
        VarStatiche.setWorkingDirectory(tempDir.toString() + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
    }

    @AfterAll
    static void chiudeDatabase() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @AfterEach
    void pulisce() {
        IdentitaNFT.ImpostaContrattiPerContrattoPerTest(Set.of());
        MovimentiStorico.ScartaBuffer();
    }

    private static long istante() {
        return FunzioniDate.ConvertiDatainLongMinuto(DATA);
    }

    private static String[] entrata(String id, String nome, String rete) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = id;
        v[1] = DATA;
        v[3] = "0x1111111111111111111111111111111111111111 (ARB)";
        v[11] = nome;
        v[12] = "NFT";
        v[13] = "1";
        v[28] = A;
        v[34] = rete;
        return v;
    }

    /** Il prezzo per nome del movimento, come lo cerca il programma (prima il personalizzato per nome). */
    private static String prezzo(String nome) {
        Prezzi.InfoPrezzo ip = Prezzi.CambioXXXEUR(nome, "1", istante(), "", "", "", false);
        return ip == null || ip.prezzoUnitario == null ? null : ip.prezzoUnitario.stripTrailingZeros().toPlainString();
    }

    @Test
    void migrazione_ilPrezzoDellaRigaManualeSegueIlNomeNuovo() {
        String vecchio = "(" + A + ")";
        assertTrue(DatabaseH2.InserisciPrezzoPresonalizzato(istante(), "Personalizzato", vecchio, "12.5", "", "", "TUTTI", 0));
        assertEquals("12.5", prezzo(vecchio));
        List<String[]> righe = new ArrayList<>();
        righe.add(entrata("20240301100000_BC.ARB.w.0x01_1_1_DC", vecchio, "ARB"));
        String[] manuale = entrata("20240301100000_Manuale_1_1_DC", vecchio, "");
        righe.add(manuale);
        IdentitaNFT.Esito e = IdentitaNFT.NormalizzaArchivio(righe, Map.of());
        assertEquals("(ARB:" + A + ")", manuale[11]);
        assertEquals(Map.of(vecchio, "(ARB:" + A + ")"), e.prezziPerNome(), "solo la riga manuale ha il prezzo per nome");
        assertEquals(1, DatabaseH2.PrezziPersonalizzati_RinominaSimboli(e.prezziPerNome()));
        assertEquals("12.5", prezzo(manuale[11]));
        assertNull(prezzo(vecchio));
    }

    @Test
    void conversione_ilPrezzoVaAlNumeroDellaRigaManuale() {
        String perContratto = "(ARB:" + A + ")";
        assertTrue(DatabaseH2.InserisciPrezzoPresonalizzato(istante(), "Personalizzato", perContratto, "7", "", "", "TUTTI", 0));
        Map<String, String[]> mappa = new java.util.TreeMap<>();
        String[] manuale = entrata("20240301100000_Manuale2_1_1_DC", perContratto, "");
        mappa.put(manuale[0], manuale);
        List<Principale_ConversioneNFT.Gamba> g = Principale_ConversioneNFT.Gambe(mappa.values(), "ARB", A);
        assertTrue(Principale_ConversioneNFT.AssegnaAMano(g.get(0), "3"));
        assertFalse(Principale_ConversioneNFT.Applica(mappa, g, "ARB", A).isEmpty());
        assertEquals("#3 (ARB:" + A + ")", manuale[11]);
        assertEquals("7", prezzo(manuale[11]));
    }

    @Test
    void spazi_unPrezzoSalvatoConLoSpazioSiRitrovaSenza() {
        String conSpazio = " (" + "0xbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb" + ")";
        assertTrue(DatabaseH2.InserisciPrezzoPresonalizzato(istante(), "Personalizzato", conSpazio, "3", "", "", "TUTTI", 0));
        assertNull(prezzo(conSpazio.trim()));
        assertEquals(1, DatabaseH2.PrezziPersonalizzati_RinominaSimboli(Map.of(conSpazio.toUpperCase(), conSpazio.trim())));
        assertEquals("3", prezzo(conSpazio.trim()));
    }

    @Test
    void rinomina_nonSovrascriveUnPrezzoGiaPresente() {
        String vecchio = "VECCHIO NFT";
        String nuovo = "NUOVO NFT";
        assertTrue(DatabaseH2.InserisciPrezzoPresonalizzato(istante(), "Personalizzato", vecchio, "1", "", "", "TUTTI", 0));
        assertTrue(DatabaseH2.InserisciPrezzoPresonalizzato(istante(), "Personalizzato", nuovo, "2", "", "", "TUTTI", 0));
        assertEquals(0, DatabaseH2.PrezziPersonalizzati_RinominaSimboli(Map.of(vecchio, nuovo)));
        assertEquals("2", prezzo(nuovo));
        assertEquals("1", prezzo(vecchio), "il vecchio resta dov'è");
        assertEquals(0, new BigDecimal("2").compareTo(new BigDecimal(prezzo(nuovo))));
    }
}
