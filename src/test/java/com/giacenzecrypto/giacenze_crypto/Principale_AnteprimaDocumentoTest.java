package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.*;

import com.giacenzecrypto.giacenze_crypto.Principale_AnteprimaDocumento.Anteprima;
import com.giacenzecrypto.giacenze_crypto.Principale_AnteprimaDocumento.Tipo;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Le prime righe di un documento conservato ({@link Principale_AnteprimaDocumento}). Contenuti inventati. */
class Principale_AnteprimaDocumentoTest {

    @TempDir
    Path cartella;

    private Anteprima leggi(byte[] contenuto, Tipo tipo) throws Exception {
        File f = cartella.resolve("prova.gz").toFile();
        try (GZIPOutputStream o = new GZIPOutputStream(new FileOutputStream(f))) {
            o.write(contenuto);
        }
        return Principale_AnteprimaDocumento.Leggi(f, tipo);
    }

    private Anteprima csv(String testo) throws Exception {
        return leggi(testo.getBytes(StandardCharsets.UTF_8), Tipo.TABELLA);
    }

    private static DocumentiFonte.Documento documento(String tipo, String nome) {
        DocumentiFonte.Documento d = new DocumentiFonte.Documento();
        d.Tipo = tipo;
        d.NomeOriginale = nome;
        return d;
    }

    @Test
    void tipo_dallExtensioneQuandoIlTipoNonBasta() {
        assertEquals(Tipo.RICHIESTE, Principale_AnteprimaDocumento.TipoDi(documento("NDJSON", "OKX_1.ndjson")));
        assertEquals(Tipo.TABELLA, Principale_AnteprimaDocumento.TipoDi(documento("CSV", "a.txt")));
        assertEquals(Tipo.TESTO, Principale_AnteprimaDocumento.TipoDi(documento("NOTA", "nota.txt")));
        assertEquals(Tipo.TABELLA, Principale_AnteprimaDocumento.TipoDi(documento("GIUSTIFICATIVO", "Estratto.CSV")));
        assertEquals(Tipo.NESSUNA, Principale_AnteprimaDocumento.TipoDi(documento("GIUSTIFICATIVO", "estratto.pdf")));
        assertEquals(Tipo.NESSUNA, Principale_AnteprimaDocumento.TipoDi(documento("QUIETANZA", "f24.pdf")));
        assertEquals(Tipo.NESSUNA, Principale_AnteprimaDocumento.Leggi(null, Tipo.NESSUNA).tipo());
        assertEquals(Tipo.ILLEGGIBILE, Principale_AnteprimaDocumento.Leggi(null, Tipo.TABELLA).tipo());
        assertEquals(Tipo.ILLEGGIBILE, Principale_AnteprimaDocumento.Leggi(cartella.resolve("manca.gz").toFile(), Tipo.TABELLA).tipo());
    }

    @Test
    void csv_restaComeNelFile() throws Exception {
        Anteprima a = csv("\uFEFFData,Moneta,Importo\n2025-01-02 10:00:00,BTC,\"1,234.50\"\n\n2025-01-03,ETH,2.5E-9\n");
        assertArrayEquals(new String[] {"Data", "Moneta", "Importo"}, a.colonne());
        assertEquals(2, a.righe().size());
        assertArrayEquals(new String[] {"2025-01-02 10:00:00", "BTC", "1,234.50"}, a.righe().get(0));
        assertEquals("2.5E-9", a.righe().get(1)[2]);
        assertFalse(a.continua());
        assertEquals(0, a.prima());
    }

    @Test
    void csv_righeDiIntestazioneSeparatoreECampiSuPiuRighe() throws Exception {
        Anteprima a = csv("Conto di prova\nPeriodo: 2025, tutto\nData;Moneta;Nota\n01/02/2025;BTC;\"prima\nseconda\"\n02/02/2025;ETH;\n03/02/2025;ETH\n");
        assertArrayEquals(new String[] {"Data", "Moneta", "Nota"}, a.colonne());
        assertEquals(2, a.prima());
        assertEquals("prima seconda", a.righe().get(0)[2]);
        assertEquals("", a.righe().get(2)[2], "una riga corta si completa");
    }

    @Test
    void csv_siFermaAlleRigheCheMostra() throws Exception {
        StringBuilder s = new StringBuilder("a,b\n");
        for (int i = 0; i < Principale_AnteprimaDocumento.RIGHE; i++) s.append(i).append(",x\n");
        Anteprima tutte = csv(s.toString()), prime = csv(s + "999,x\n");
        assertEquals(Principale_AnteprimaDocumento.RIGHE, tutte.righe().size());
        assertFalse(tutte.continua());
        assertEquals(Principale_AnteprimaDocumento.RIGHE, prime.righe().size());
        assertTrue(prime.continua());
        assertTrue(csv("a,b\n1," + "x".repeat(5000)).righe().get(0)[1].length() <= Principale_AnteprimaDocumento.LUNGHEZZA_CELLA + 3);
    }

    @Test
    void codifiche() throws Exception {
        String testo = "Data;Causale\n01/02/2025;Attività così\n";
        for (Charset c : new Charset[] {StandardCharsets.UTF_8, Charset.forName("windows-1252"), StandardCharsets.UTF_16}) {
            assertEquals("Attività così", leggi(testo.getBytes(c), Tipo.TABELLA).righe().get(0)[1], c.name());
        }
        //un carattere di due byte a cavallo del pezzo su cui si riconosce la codifica
        String lungo = "Data;Causale\n01/02/2025;" + "à".repeat(40000) + "\n";
        assertTrue(leggi(lungo.getBytes(StandardCharsets.UTF_8), Tipo.TABELLA).righe().get(0)[1].startsWith("ààà"));
    }

    @Test
    void scarico_unaRigaPerRichiesta() throws Exception {
        String s = "{\"ts\":1766480400000,\"script\":\"OKX_Bills.js\",\"argomenti\":\"trading\",\"risposta\":{\"trading\":[1,2,3],\"funding\":[{\"a\":[9,9,9,9]}]}}\n"
                + "{\"ts\":1766480401000,\"script\":\"explorer\",\"argomenti\":\"https://api.esempio.it/v2?chainid=1&apikey=***\",\"risposta\":{\"status\":\"1\",\"result\":[1,2]}}\n"
                + "{\"ts\":1766480402000,\"script\":\"Tron\",\"argomenti\":\"conto\",\"risposta\":{\"saldo\":5}}\n"
                + "{\"ts\":1766480403000,\"script\":\"Tron\",\"argo";
        Anteprima a = leggi(s.getBytes(StandardCharsets.UTF_8), Tipo.RICHIESTE);
        assertEquals(4, a.righe().size());
        assertArrayEquals(new String[] {"10:00:00", "OKX_Bills.js", "trading", "4"}, a.righe().get(0));
        assertArrayEquals(new String[] {"10:00:01", "api.esempio.it", "https://api.esempio.it/v2?chainid=1&apikey=***", "2"}, a.righe().get(1));
        assertEquals("", a.righe().get(2)[3], "senza un elenco non si dice quante righe");
        assertEquals("Tron", a.righe().get(3)[1], "di una riga interrotta si mostra quello che c'è");
    }

    @Test
    void testo_eFileVuoti() throws Exception {
        assertEquals("riga uno\nriga due", leggi("riga uno\nriga due\n".getBytes(StandardCharsets.UTF_8), Tipo.TESTO).testo());
        assertEquals(Tipo.TESTO, csv("\n\n").tipo());
        assertTrue(leggi(new byte[0], Tipo.RICHIESTE).righe().isEmpty());
        assertEquals("", leggi(new byte[0], Tipo.TESTO).testo());
    }
}
