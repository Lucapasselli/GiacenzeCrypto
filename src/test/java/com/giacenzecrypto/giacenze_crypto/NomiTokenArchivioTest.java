package com.giacenzecrypto.giacenze_crypto;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Un contratto che ha già un nome in archivio lo tiene anche nelle righe nuove ({@link NomiTokenArchivio}), così un wallet che
 * passa dall'explorer ai nodi pubblici non divide la pila LIFO per una maiuscola. Dati inventati, nessuna rete.
 */
class NomiTokenArchivioTest {

    private static final String A = "0xaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";
    private static final String B = "0xbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb";
    private static final String C = "0xcccccccccccccccccccccccccccccccccccccccc";

    private TreeMap<String, String[]> salvata;

    @BeforeEach
    void salva() {
        salvata = new TreeMap<>(Principale.MappaCryptoWallet);
        Principale.MappaCryptoWallet.clear();
        NomiTokenArchivio.Dimentica();
    }

    @AfterEach
    void ripristina() {
        Principale.MappaCryptoWallet.clear();
        Principale.MappaCryptoWallet.putAll(salvata);
        NomiTokenArchivio.Dimentica();
    }

    /** Una riga con una gamba in uscita e una in entrata; la rete sta nel campo 34. */
    private static String[] riga(String id, String rete, String nomeU, String tipoU, String addrU, String nomeE, String tipoE, String addrE) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = id;
        v[8] = nomeU;
        v[9] = tipoU;
        v[26] = addrU;
        v[11] = nomeE;
        v[12] = tipoE;
        v[28] = addrE;
        v[34] = rete;
        return v;
    }

    @Test
    void unNomeSoloPerContrattoERete() {
        List<String[]> righe = List.of(
                riga("1", "INK", "USDC.E", "Crypto", A, "ETH", "Crypto", ""),
                riga("2", "INK", "ETH", "Crypto", "", "USDC.E", "Crypto", A.toUpperCase().replace("0X", "0x")),
                riga("3", "BASE", "USDC", "Crypto", A, "", "", ""),
                riga("4", "INK", "abe", "Crypto", B, "ABE", "Crypto", B),
                riga("5", "INK", "#7 (INK:" + C + ")", "NFT", C, "", "", ""),
                riga("6", "INK", "TRUFFA **", "Crypto", "0xdddddddddddddddddddddddddddddddddddddddd", "", "", ""));
        Map<String, String> i = NomiTokenArchivio.Indice(righe, Set.of());
        assertEquals("USDC.E", i.get(NomiTokenArchivio.Chiave(A, "INK")), "indirizzo senza distinzione di maiuscole");
        assertEquals("USDC", i.get(NomiTokenArchivio.Chiave(A, "base")), "un'altra rete e' un altro token");
        assertNotEquals("abe", i.get(NomiTokenArchivio.Chiave(B, "INK")));
        assertNotEquals("ABE", i.get(NomiTokenArchivio.Chiave(B, "INK")), "con due nomi non se ne sceglie uno");
        assertNull(i.get(NomiTokenArchivio.Chiave(C, "INK")), "gli NFT hanno il nome di IdentitaNFT");
        assertNull(i.get(NomiTokenArchivio.Chiave("0xdddddddddddddddddddddddddddddddddddddddd", "INK")), "un nome SCAM non si propaga");
        //un contratto rinominato dall'utente resta fuori: la rinomina si applica gia' al caricamento
        Map<String, String> senza = NomiTokenArchivio.Indice(righe, Set.of(NomiTokenArchivio.Chiave(A, "INK")));
        assertNull(senza.get(NomiTokenArchivio.Chiave(A, "INK")));
    }

    @Test
    void laRigaNuovaPrendeIlNomeDellArchivio() {
        Principale.MappaCryptoWallet.put("1", riga("1", "INK", "USDC.E", "Crypto", A, "ETH", "Crypto", ""));
        Principale.MappaCryptoWallet.put("2", riga("2", "INK", "abe", "Crypto", B, "ABE", "Crypto", B));
        TransazioneDefi t = new TransazioneDefi();
        t.Rete = "INK";
        assertEquals("USDC.E", token(t, "USDC.e", A, "Crypto").RitornaIDToken(), "il nome letto dal contratto cede a quello in archivio");
        assertEquals("ABE", token(t, "ABE", B, "Crypto").RitornaIDToken(), "contratto con due nomi: resta il nome dell'importazione");
        assertEquals("NUOVO", token(t, "NUOVO", C, "Crypto").RitornaIDToken(), "contratto mai visto: resta il nome dell'importazione");
        t.Rete = "BASE";
        assertEquals("USDC.e", token(t, "USDC.e", A, "Crypto").RitornaIDToken(), "stesso indirizzo su un'altra rete");
        //l'indice si rifa' quando cambiano i movimenti (Funzioni_AggiornaTutto), non a ogni riga scritta dall'importazione
        Principale.MappaCryptoWallet.put("3", riga("3", "BASE", "USDbC", "Crypto", A, "", "", ""));
        assertEquals("USDC.e", token(t, "USDC.e", A, "Crypto").RitornaIDToken());
        long versione = Principale.VersioneMovimenti;
        try {
            Principale.VersioneMovimenti++;
            assertEquals("USDbC", token(t, "USDC.e", A, "Crypto").RitornaIDToken());
        } finally {
            Principale.VersioneMovimenti = versione;
        }
    }

    /** Fuori dalle reti EVM l'indirizzo della riga puo' essere l'emittente di piu' monete (XRPL): nessuna sostituzione. */
    @Test
    void soloIndirizziEvm() {
        String emittente = "rEmittenteInventato1234567890abcd";
        Principale.MappaCryptoWallet.put("1", riga("1", "XRP", "USD", "Crypto", emittente, "XRP", "Crypto", ""));
        TransazioneDefi t = new TransazioneDefi();
        t.Rete = "XRP";
        assertEquals("EUR", token(t, "EUR", emittente, "Crypto").RitornaIDToken());
        assertTrue(NomiTokenArchivio.Indice(Principale.MappaCryptoWallet.values(), Set.of()).isEmpty());
    }

    private static TransazioneDefi.ValoriToken token(TransazioneDefi t, String simbolo, String indirizzo, String tipo) {
        TransazioneDefi.ValoriToken v = t.new ValoriToken();
        v.Moneta = simbolo;
        v.MonetaName = simbolo;
        v.MonetaAddress = indirizzo;
        v.Tipo = tipo;
        v.Qta = "1";
        return v;
    }
}
