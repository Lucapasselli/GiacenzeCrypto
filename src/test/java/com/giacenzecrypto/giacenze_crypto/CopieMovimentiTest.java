package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Le copie dei soli movimenti ({@link CopieMovimenti}). Dati inventati. */
class CopieMovimentiTest {

    @TempDir
    Path cartella;

    @Test
    void siRiconosconoDalNomeESiLeggonoAncheLeRigheCorte() throws Exception {
        VarStatiche.setWorkingDirectory(cartella + "/");
        Path backup = Files.createDirectories(Path.of(VarStatiche.getCartella_Backup()));
        Files.writeString(backup.resolve("movimenti.crypto.backup.20260914083005"), "20260109100400_Binance_1_1_AC;2026-01-09 10:04;1 di 1;Binance\n\n20250101100000_Kraken_1_1_AC;2025-01-01 10:00;1 di 1; Kraken \n");
        Files.writeString(backup.resolve("movimenti.crypto.backup.20261115201100"), "x;2026-01-09 10:04;;\n");
        Files.writeString(backup.resolve("appunti.txt"), "niente");
        Files.writeString(backup.resolve("movimenti.crypto.backup.vecchio"), "niente");
        Files.writeString(cartella.resolve("movimenti.crypto.backup"), "x;2026-01-09 10:04;;\n");
        List<CopieMovimenti.Copia> l = CopieMovimenti.Elenco();
        assertEquals(3, l.size());
        assertEquals(1, l.stream().filter(CopieMovimenti.Copia::ultimoSalva).count());
        CopieMovimenti.Copia c = l.stream().filter(x -> x.quando().equals("2026-09-14 08:30")).findFirst().orElseThrow();
        assertEquals("Prima di una versione nuova", c.Nome());

        List<String[]> righe = CopieMovimenti.Leggi(c.file());
        assertEquals(2, righe.size(), "una riga vuota non è un movimento");
        assertEquals(Importazioni.ColonneTabella, righe.get(0).length);
        CopieMovimenti.Riassunto r = CopieMovimenti.Riassumi(righe);
        assertEquals(Map.of("Binance", 1, "Kraken", 1), r.perWallet());
        assertEquals("2025-01-01 10:00", r.primo());
        assertEquals("2026-01-09 10:04", r.ultimo());
        assertEquals(Map.of("(senza wallet)", 1), CopieMovimenti.Riassumi(CopieMovimenti.Leggi(l.get(0).file())).perWallet());
        assertTrue(CopieMovimenti.Elimina(c));
        assertEquals(2, CopieMovimenti.Elenco().size());
    }
}
