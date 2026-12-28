package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.giacenzecrypto.giacenze_crypto.Principale_TokenScamVista.Elenco;
import com.giacenzecrypto.giacenze_crypto.Principale_TokenScamVista.Token;
import com.giacenzecrypto.giacenze_crypto.Principale_TokenScamVista.Vede;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;
import java.util.TreeMap;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** I token segnati e quelli sospetti ({@link Principale_TokenScamVista}) e il segno ({@link Principale_TokenScam}). Dati inventati. */
class Principale_TokenScamVistaTest {

    static final String W = "0x1111111111111111111111111111111111111111 (", ETH = W + "ETH)", ARB = W + "ARB)", BSC = W + "BSC)";
    @TempDir
    static Path tempDir;
    private TreeMap<String, String[]> mappa;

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

    /** Senza indirizzo il segno sta solo nei movimenti: dire «vale subito» farebbe perdere il lavoro a chi chiude senza salvare. */
    @Test
    void daQuandoValeIlSegno() {
        Principale_TokenScamVista.Token con = new Principale_TokenScamVista.Token("a", "MOONDOG", "MOONDOG", indirizzo(2), "ETH", false, false, 1, List.of(), null, ""),
                senza = new Principale_TokenScamVista.Token("b", "BONUSX", "BONUSX", "", "", false, false, 1, List.of(), null, "");
        assertEquals("Vale subito, senza il Salva, e anche per i movimenti che importerai.", Principale_TokenScamVista.Quando(List.of(con), true));
        assertEquals("Vale subito, senza il Salva.", Principale_TokenScamVista.Quando(List.of(con), false));
        assertEquals("Senza un indirizzo il segno resta solo se salvi i movimenti, e quelli che importerai non lo avranno.", Principale_TokenScamVista.Quando(List.of(senza), true));
        assertEquals("Senza un indirizzo il cambio resta solo se salvi i movimenti.", Principale_TokenScamVista.Quando(List.of(senza), false));
        assertEquals("Vale subito, senza il Salva. Per i token senza un indirizzo resta solo se salvi i movimenti.", Principale_TokenScamVista.Quando(List.of(con, senza), false));
    }

    static String indirizzo(int n) {
        return "0x" + String.format("%040x", 0xabcde00L + n);
    }

    /** Un movimento di un token con il suo indirizzo. @param q negativa se esce */
    static String[] mov(String data, String wallet, String cat, String nome, String q, String indirizzo, String euro) {
        boolean esce = q.startsWith("-");
        String[] v = Principale_PulizieVistaTest.mov(data, wallet, cat, esce ? nome : "", esce ? q : "", esce ? "" : nome, esce ? "" : q, euro);
        v[esce ? 26 : 28] = indirizzo;
        v[34] = wallet.endsWith(")") ? wallet.substring(wallet.indexOf('(') + 1, wallet.length() - 1) : "";
        v[32] = new BigDecimal(euro).signum() == 0 ? "NO" : "SI";
        return v;
    }

    /** Uno segnato, uno comprato con 0,05 ETH, cinque pezzi di un NFT, uno senza indirizzo, e tre non segnati. */
    static void archivio() {
        Principale_PulizieVistaTest.archivio();
        mov("2026-01-05 10:00", BSC, "DC", "WINCOIN **", "777", indirizzo(1), "0.00");
        String[] s = Principale_PulizieVistaTest.mov("2026-07-03 21:16", ETH, "SC", "ETH", "-0.05", "MOONDOG **", "2000000", "105.40");
        s[28] = indirizzo(2);
        s[34] = "ETH";
        mov("2026-07-09 14:02", ETH, "DC", "MOONDOG **", "150000", indirizzo(2), "0.00");
        for (int i = 11; i <= 15; i++) mov("2026-09-" + i + " 07:20", ARB, "DC", IdentitaNFT.Nome("", "" + i, "ARB", indirizzo(3), true), "1", indirizzo(3), "0.00")[12] = "NFT";
        mov("2025-04-08 10:00", "OKX", "DC", "BONUSX **", "60", "", "0.00");
        mov("2026-11-21 02:14", ETH, "DC", "https://premio.example", "9000", indirizzo(4), "0.00");
        mov("2026-12-02 05:51", ARB, "DC", "USD\u0422", "1500", indirizzo(5), "0.00");
        mov("2026-12-03 05:51", ARB, "DC", "VERO", "3", indirizzo(6), "12.00");
        mov("2026-12-06 16:30", BSC, "DC", "KITTENAI", "31000", indirizzo(7), "0.00");
    }

    @BeforeEach
    void prepara() {
        mappa = new TreeMap<>(Principale.MappaCryptoWallet);
        Principale.MappaCryptoWallet.clear();
        MovimentiStorico.AzzeraBuffer();
        for (String k : DatabaseH2.RinominaToken_LeggiTabella().keySet()) DatabaseH2.RinominaToken_Cancella(k);
        archivio();
    }

    @AfterEach
    void rimette() {
        MovimentiStorico.AzzeraBuffer();
        Principale.MappaCryptoWallet.clear();
        Principale.MappaCryptoWallet.putAll(mappa);
        Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
    }

    private static Token token(List<Token> l, String inizio) {
        return l.stream().filter(t -> t.nome().startsWith(inizio)).findFirst().orElseThrow();
    }

    @Test
    void iTokenSegnatiVengonoDaiMovimentiAncheSenzaIndirizzoESenzaRigaInTabella() {
        assertTrue(DatabaseH2.RinominaToken_LeggiTabella().isEmpty());
        Elenco e = Principale_TokenScamVista.Leggi();
        assertEquals(4, e.segnati().size(), "B56: la tabella è vuota e i segni ci sono lo stesso");
        assertFalse(token(e.segnati(), "BONUSX").ConIndirizzo());
        assertEquals("OKX", token(e.segnati(), "BONUSX").Dove());
        assertEquals(3, e.SoloRicevuti().size());
        assertEquals(List.of("MOONDOG"), e.DaGuardare().stream().map(Token::nome).toList());
        assertEquals("NFT 0x0000...de03, 5 pezzi", e.segnati().get(0).nome(), "dal più recente");
    }

    @Test
    void unContrattoDiNftSiVedeESiTogliePerIntero() {
        Token t = token(Principale_TokenScamVista.Leggi().segnati(), "NFT");
        assertEquals(5, t.movimenti().size(), "B55");
        assertEquals(5, t.SenzaScambi().size());
        assertEquals(5, t.pezzi());
    }

    @Test
    void loScambioPagatoResta() {
        Token t = token(Principale_TokenScamVista.Leggi().segnati(), "MOONDOG");
        assertEquals(Vede.COMPRATO, t.vede());
        assertEquals(1, t.Scambi().size(), "B54");
        assertEquals(1, t.SenzaScambi().size());
        assertTrue(t.SenzaScambi().get(0).endsWith("_DC"));
        assertTrue(Principale_TokenScamVista.CheCosaSiVede(t).get(0).titolo().contains("105,40"));
        var fuori = Principale_TokenScamVista.SeElimini(List.of(t), false).get(0);
        assertEquals("Lo scambio resta fuori", fuori.titolo());
        assertTrue(fuori.testo().contains("0,05 ETH che hai speso"), fuori.testo());
        assertEquals("Elimini anche uno scambio", Principale_TokenScamVista.SeElimini(List.of(t), true).get(0).titolo());
    }

    @Test
    void iSospettiNonSonoSegnatiNonHannoPrezzoESiSaPerche() {
        Elenco e = Principale_TokenScamVista.Leggi();
        assertEquals(3, e.forse().size(), "quello con un valore non è un sospetto");
        assertEquals("Imita USDT", token(e.forse(), "USD").Stato());
        assertEquals(Vede.LINK, token(e.forse(), "https").vede());
        assertEquals("Senza prezzo", token(e.forse(), "KITTENAI").Stato());
        //già detto che è vero: non torna fra i sospetti, e si può disfare
        Token k = token(e.forse(), "KITTENAI");
        Principale_TokenScam.Vero(k);
        assertEquals(2, Principale_TokenScamVista.Leggi().forse().size());
        Principale_TokenScam.NonPiuVero(k);
        assertEquals(3, Principale_TokenScamVista.Leggi().forse().size());
    }

    @Test
    void ilNomeDatoAManoTornaTogliendoIlSegno() {
        DatabaseH2.RinominaToken_Scrivi(indirizzo(7) + "_BSC", "KITTENAI", "Gattino");
        assertEquals("Gattino **", Principale_TokenScam.Segna("Gattino", indirizzo(7), "BSC"));
        assertEquals("Gattino", Principale_TokenScam.Togli("Gattino **", indirizzo(7), "BSC"), "B58");
        assertEquals("KITTENAI", DatabaseH2.RinominaToken_Leggi(indirizzo(7) + "_BSC")[0]);
    }

    @Test
    void unIndirizzoConAltreMaiuscoleELoStessoToken() {
        String a = "0xABCDEFabcdef00000000000000000000000000AA";
        Principale_TokenScam.Segna("PIPPO", a, "ETH");
        Principale_TokenScam.Togli("PIPPO **", a.toLowerCase(), "ETH");
        assertEquals(1, DatabaseH2.RinominaToken_LeggiTabella().size());
        assertEquals("PIPPO", DatabaseH2.RinominaToken_Leggi(a + "_ETH")[1]);
    }

    @Test
    void senzaIndirizzoIlSegnoCambiaIMovimentiESiRimette() {
        Token t = token(Principale_TokenScamVista.Leggi().segnati(), "BONUSX");
        String[] v = t.movimenti().get(0);
        Principale_TokenScam.Togli(List.of(t));
        assertEquals("BONUSX", v[11]);
        assertEquals("", v[32], "il programma torna a cercare il prezzo");
        Principale_TokenScam.Segna(List.of(t));
        assertEquals("BONUSX **", v[11]);
    }

    @Test
    void iSegniRimastiSoloNeiMovimentiTornanoInTabella() {
        String[] mezzo = mov("2026-02-01 10:00", ETH, "DC", "META **", "1", indirizzo(9), "0.00");
        mov("2026-02-02 10:00", ETH, "DC", "META", "1", indirizzo(9), "0.00");
        assertEquals(3, Principale_TokenScam.RimettiInTabella(Principale.MappaCryptoWallet.values()));
        var nomi = DatabaseH2.RinominaToken_LeggiTabella();
        assertEquals("WINCOIN **", nomi.get(indirizzo(1) + "_BSC"));
        assertEquals("WINCOIN", DatabaseH2.RinominaToken_Leggi(indirizzo(1) + "_BSC")[0]);
        assertNull(nomi.get(indirizzo(9) + "_ETH"), "una riga senza segno cambierebbe nome");
        assertEquals("META **", mezzo[11]);
        assertEquals(0, Principale_TokenScam.RimettiInTabella(Principale.MappaCryptoWallet.values()));
        //la rinomina, applicata al caricamento, lascia ogni riga com'è
        for (String[] v : Principale.MappaCryptoWallet.values()) {
            String n = Funzioni.noData(v[28]) ? null : nomi.get(v[28] + "_" + v[34]);
            if (n != null) assertEquals(v[11], IdentitaNFT.NomeRinominato(v[11], n));
        }
        assertTrue(token(Principale_TokenScamVista.Leggi().segnati(), "META").movimenti().size() == 2, "basta una riga segnata");
    }

    @Test
    void iNomiDaSpamSiRiconosconoComePrima() {
        assertTrue(Principale_TokenScamVista.NomeDaSpam("Claim your REWARD"));
        assertTrue(Principale_TokenScamVista.NomeDaSpam("premio-demo.xyz"));
        assertFalse(Principale_TokenScamVista.NomeDaSpam("CLAIMDROP"));
        assertFalse(Principale_TokenScamVista.NomeDaSpam(null));
    }
}
