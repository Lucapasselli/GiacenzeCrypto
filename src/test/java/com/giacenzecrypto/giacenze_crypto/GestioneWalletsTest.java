package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Le regole senza Swing della finestra <i>Gestione Portafogli</i> ({@link GestioneWallets}): il controllo dell'indirizzo
 * mentre si scrive, quali azioni valgono per la riga, il testo delle colonne. Indirizzi e chiavi sono i vettori
 * pubblici delle specifiche (EIP-55, BIP-173, BIP-32), mai dati di un utente.
 */
public class GestioneWalletsTest {

    private static final String ETH = "0x52908400098527886E0F7030069857D2E4169EE7";
    private static final String BTC = "bc1qw508d6qejxtdg4y5r3zarvary0c5xw7kv8f3t4";
    private static final String XPUB = "xpub661MyMwAqRbcFtXgS5sYJABqqG9YLmC4Q1Rdap9gSE8NqtwybGhePY2gZ29ESFjqJoCu1Rupje8YtGqsefD265TMg7usUDFdp6W1EGMcet8";

    @Test
    public void CodiceReteDallEtichetta() {
        assertEquals("ARB", GestioneWallets.CodiceRete("Arbitrum (ARB)"));
        assertEquals("OP", GestioneWallets.CodiceRete("ether.fi Cash (OP)"));
        assertEquals("CELO", GestioneWallets.CodiceRete("MiniPay (CELO)"));
        assertEquals("BTC", GestioneWallets.CodiceRete(" BTC "));
        assertEquals("", GestioneWallets.CodiceRete(null));
    }

    @Test
    public void SenzaReteOSenzaTestoNonSiAggiunge() {
        GestioneWallets.Esito e = GestioneWallets.Verifica(ETH, "", false, Map.of(), Map.of());
        assertFalse(e.valido());
        assertEquals("Scegli una rete", e.messaggio());
        e = GestioneWallets.Verifica("  ", "ETH", false, Map.of(), Map.of());
        assertFalse(e.valido());
        assertEquals("", e.messaggio(), "un campo vuoto non è un errore da segnalare");
    }

    @Test
    public void IndirizzoEvmValidoONonValido() {
        assertTrue(GestioneWallets.Verifica(ETH, "ETH", false, Map.of(), Map.of()).valido());
        assertTrue(GestioneWallets.Verifica(" " + ETH + " ", "ARB", false, Map.of(), Map.of()).valido(), "gli spazi intorno non contano");
        GestioneWallets.Esito e = GestioneWallets.Verifica("0x1234", "ETH", false, Map.of(), Map.of());
        assertFalse(e.valido());
        assertEquals("Indirizzo non valido per questa rete", e.messaggio());
    }

    @Test
    public void UnDoppioneNonSiAggiunge() {
        Map<String, String> presenti = Map.of(ETH + "_ETH", ETH + ";ETH");
        GestioneWallets.Esito e = GestioneWallets.Verifica(ETH, "ETH", false, presenti, Map.of());
        assertFalse(e.valido());
        assertEquals("Wallet già presente nell'elenco", e.messaggio());
        //lo stesso indirizzo su un'altra rete è un altro wallet
        assertTrue(GestioneWallets.Verifica(ETH, "BSC", false, presenti, Map.of()).valido());
    }

    @Test
    public void EtherFiGiaInElencoVieneSoloRiconosciuto() {
        Map<String, String> presenti = Map.of(ETH + "_OP", ETH + ";OP");
        GestioneWallets.Esito e = GestioneWallets.Verifica(ETH, "OP", true, presenti, Map.of());
        assertTrue(e.valido(), "un wallet OP già in elenco scelto come ether.fi Cash non è un doppione");
        assertTrue(e.giaPresente());
        GestioneWallets.Esito normale = GestioneWallets.Verifica(ETH, "OP", false, presenti, Map.of());
        assertFalse(normale.valido(), "scelto come Optimism resta un doppione");
    }

    @Test
    public void BitcoinRiconosceIndirizzoChiaveENome() {
        GestioneWallets.Esito indirizzo = GestioneWallets.Verifica(BTC, "BTC", false, Map.of(), Map.of());
        assertTrue(indirizzo.valido());
        assertEquals(GestioneWallets.TipoBtc.INDIRIZZO, indirizzo.tipoBtc());

        GestioneWallets.Esito chiave = GestioneWallets.Verifica(XPUB, "BTC", false, Map.of(), Map.of());
        assertTrue(chiave.valido());
        assertEquals(GestioneWallets.TipoBtc.CHIAVE_ESTESA, chiave.tipoBtc());

        GestioneWallets.Esito nome = GestioneWallets.Verifica("Risparmi BTC", "BTC", false, Map.of(), Map.of());
        assertTrue(nome.valido());
        assertEquals(GestioneWallets.TipoBtc.NOME, nome.tipoBtc());
    }

    @Test
    public void BitcoinRifiutaINomiNonValidiEGliIndirizziGiaUsati() {
        GestioneWallets.Esito parentesi = GestioneWallets.Verifica("Risparmi (vecchi)", "BTC", false, Map.of(), Map.of());
        assertFalse(parentesi.valido());
        assertTrue(parentesi.messaggio().contains("parentesi"));

        GestioneWallets.Esito gia = GestioneWallets.Verifica(BTC, "BTC", false, Map.of(), Map.of(BTC, "Risparmi BTC"));
        assertFalse(gia.valido());
        assertEquals("L'indirizzo fa già parte del wallet \"Risparmi BTC\"", gia.messaggio());

        GestioneWallets.Esito doppio = GestioneWallets.Verifica("Risparmi BTC", "BTC", false,
                Map.of("Risparmi BTC_BTC", "Risparmi BTC;BTC"), Map.of());
        assertFalse(doppio.valido());
    }

    @Test
    public void AzioniDellaRiga() {
        assertTrue(GestioneWallets.IndirizziBtc("Risparmi BTC", "BTC").attiva());
        GestioneWallets.Azione no = GestioneWallets.IndirizziBtc(BTC, "BTC");
        assertFalse(no.attiva());
        assertFalse(no.motivo().isEmpty(), "una voce spenta dice perché");
        assertFalse(GestioneWallets.IndirizziBtc(ETH, "ETH").attiva());

        assertTrue(GestioneWallets.CercaToken(true).attiva());
        assertFalse(GestioneWallets.CercaToken(false).attiva());

        assertTrue(GestioneWallets.Explorer(ETH, "ETH", "https://esempio.invalid/address/" + ETH).attiva());
        assertFalse(GestioneWallets.Explorer(ETH, "ETH", null).attiva());
        assertFalse(GestioneWallets.Explorer("Risparmi BTC", "BTC", "https://esempio.invalid/x").attiva(),
                "un wallet fatto di più indirizzi non ha una pagina sua");
    }

    @Test
    public void IlConteggioDeiMovimentiUsaLaRegolaDellaCancellazione() {
        String[] a = new String[48];
        a[3] = ETH.toLowerCase() + " (CELO)";
        String[] b = new String[48];
        b[3] = " " + ETH + " (CELO) ";
        String[] c = new String[48];
        c[3] = ETH + " (ETH)";
        //MiniPay scrive l'indirizzo in minuscolo: la cancellazione non distingue, il conteggio nemmeno
        assertEquals(2, GestioneWallets.ContaMovimenti(List.of(a, b, c), ETH + " (CELO)"));
        assertEquals(0, GestioneWallets.ContaMovimenti(List.of(), ETH + " (CELO)"));
    }

    @Test
    public void LeRigheSiOrdinanoPerNumeroDelGruppo() {
        java.util.List<GestioneWallets.RigaOrdinata> righe = new java.util.ArrayList<>(List.of(
                Riga("Wallet 10", "Exchange freddo", "ETH", ETH),
                Riga("Wallet 2", "Wallet 2", "BSC", ETH),
                Riga("Wallet 2", "Wallet 2", "ARB", ETH),
                Riga("Wallet 99", "Wallet da Classificare", "BTC", BTC),
                Riga("Wallet 1", "Personale", "SOL", "7xKp")));
        righe.sort(null);
        assertEquals(List.of("Personale|SOL", "Wallet 2|ARB", "Wallet 2|BSC", "Exchange freddo|ETH", "Wallet da Classificare|BTC"),
                righe.stream().map(r -> r.valori()[GestioneWallets.COL_GRUPPO] + "|" + r.valori()[GestioneWallets.COL_RETE]).toList(),
                "Wallet 10 dopo Wallet 2: conta il numero, non il testo, e nemmeno il nome dato al gruppo");
        assertEquals(3, GestioneWallets.NumeroGruppo("Wallet 03"));
        assertEquals(Integer.MAX_VALUE, GestioneWallets.NumeroGruppo("Senza numero"));
    }

    private static GestioneWallets.RigaOrdinata Riga(String gruppo, String alias, String rete, String wallet) {
        Object[] v = new Object[7];
        v[GestioneWallets.COL_GRUPPO] = alias;
        v[GestioneWallets.COL_RETE] = rete;
        v[GestioneWallets.COL_WALLET] = wallet;
        return new GestioneWallets.RigaOrdinata(gruppo, v);
    }

    @Test
    public void TestiDelleColonne() {
        assertEquals("0x5290...9EE7", GestioneWallets.Abbrevia(ETH, false));
        assertEquals("Risparmi di famiglia lunghi", GestioneWallets.Abbrevia("Risparmi di famiglia lunghi", true));
        assertEquals("corto", GestioneWallets.Abbrevia("corto", false));

        assertEquals("02/11/2026 14:31", GestioneWallets.DataLeggibile("2026-11-02 14:31"));
        assertEquals("", GestioneWallets.DataLeggibile("0"));
        assertTrue(GestioneWallets.MaiImportato("0"));
        assertFalse(GestioneWallets.MaiImportato("2026-11-02 14:31"));

        assertEquals("21.345.678", GestioneWallets.BloccoLeggibile("21345678"));
        assertEquals("", GestioneWallets.BloccoLeggibile("0"));
        assertEquals("abc", GestioneWallets.BloccoLeggibile("abc"));

        assertEquals("3 indirizzi", GestioneWallets.Nota(true, 3, false, false, false));
        assertEquals("1 indirizzo", GestioneWallets.Nota(true, 1, false, false, false));
        assertEquals("ether.fi Cash", GestioneWallets.Nota(false, 0, true, false, true));
        assertEquals("nodi pubblici", GestioneWallets.Nota(false, 0, false, false, true));
        assertEquals("", GestioneWallets.Nota(false, 0, false, false, false));

        assertEquals("8 wallet, 2 mai importati. Tasto destro su una riga: le stesse voci di Altro.",
                GestioneWallets.Riepilogo(8, 2, 0));
        assertEquals("8 wallet, 2 mai importati, 1 escluso da Scarica da tutti. Tasto destro su una riga: le stesse voci di Altro.",
                GestioneWallets.Riepilogo(8, 2, 1));
    }
}
