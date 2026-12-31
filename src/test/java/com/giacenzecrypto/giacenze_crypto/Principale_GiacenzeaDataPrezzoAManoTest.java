package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * In <i>Giacenze a data</i> un prezzo a mano si scrive solo per un giorno passato. Con la data di oggi si salvava alla mezzanotte di oggi e
 * il giorno dopo non si ritrovava più: un NFT, che non ha altre fonti, tornava a zero. Dati inventati.
 */
class Principale_GiacenzeaDataPrezzoAManoTest {

    private static final String CONTRATTO = "0x1111111111111111111111111111111111111111", RETE = "BSC";

    @TempDir
    static Path tempDir;

    @BeforeAll
    static void apreDatabaseTemporaneo() {
        VarStatiche.setWorkingDirectory(tempDir.toString() + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
        VarCondivise.CompilaMappaChain();
        VarCondivise.CompilaMappaRetiSupportate();
    }

    @AfterAll
    static void chiudeDatabase() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    private static long istante(String giornoOra) {
        return FunzioniDate.ConvertiDatainLongMinuto(giornoOra);
    }

    @Test
    void siScriveSoloPerUnGiornoFinito() {
        long adesso = istante("2026-03-10 18:30");
        assertFalse(Principale_GiacenzeaData.PrezzoAManoConsentito("2026-03-10", adesso), "oggi");
        assertFalse(Principale_GiacenzeaData.PrezzoAManoConsentito("2026-03-11", adesso), "una data futura");
        assertTrue(Principale_GiacenzeaData.PrezzoAManoConsentito("2026-03-09", adesso), "ieri");
        assertTrue(Principale_GiacenzeaData.PrezzoAManoConsentito("2025-12-31", adesso), "una fine d'anno passata");
        assertFalse(Principale_GiacenzeaData.PrezzoAManoConsentito("2026-03-10", istante("2026-03-10 23:59")), "un minuto prima");
        assertTrue(Principale_GiacenzeaData.PrezzoAManoConsentito("2026-03-10", istante("2026-03-11 00:00")), "dalla mezzanotte sì");
    }

    @Test
    void unPrezzoScrittoPerIeriSiRitrovaNeiGiorniDopo() {
        long mezzanotteDopo = istante("2026-03-10 00:00");
        assertTrue(DatabaseH2.InserisciPrezzoPresonalizzato(mezzanotteDopo, "Personalizzato", "#1 (" + RETE + ":" + CONTRATTO + ")", "50", RETE,
                CONTRATTO, "TUTTI", 0));

        Prezzi.InfoPrezzo p = Prezzi.DammiPrezzoDaDatabasePersonale("", mezzanotteDopo, "TUTTI", RETE, CONTRATTO, 60, BigDecimal.ONE);
        assertNotNull(p, "con la data del 9/3, in qualunque giorno lo si guardi");
        assertEquals(0, p.prezzoUnitario.compareTo(new BigDecimal("50")));
        assertNull(Prezzi.DammiPrezzoDaDatabasePersonale("", istante("2026-03-11 00:00"), "TUTTI", RETE, CONTRATTO, 60, BigDecimal.ONE),
                "un prezzo a mano vale per la sua mezzanotte: per questo quello scritto con la data di oggi il giorno dopo mancava");
    }

    /** I due pulsanti che scrivono un prezzo chiedono il permesso prima di fare qualunque cosa. */
    @Test
    void iDuePulsantiSiFermanoConLaDataDiOggi() throws Exception {
        String s = Files.readString(Path.of("src/main/java/com/giacenzecrypto/giacenze_crypto/Principale.java"), StandardCharsets.UTF_8);
        for (String inizio : new String[] {"private void GiacenzeaData_Funzione_ModificaValore() {",
            "private void GiacenzeaData_Bottone_ConfermaPrezzoZeroActionPerformed("}) {
            int da = s.indexOf(inizio), scrive = s.indexOf("DatabaseH2.InserisciPrezzoPresonalizzato(", da);
            int permesso = s.indexOf("Principale_GiacenzeaData.PrezzoAManoConsentito(", da);
            assertTrue(da > 0 && permesso > da && permesso < scrive, inizio);
        }
    }
}
