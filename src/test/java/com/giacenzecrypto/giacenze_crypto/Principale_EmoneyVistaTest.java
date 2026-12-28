package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale_EmoneyVista.*;
import static org.junit.jupiter.api.Assertions.*;

import com.giacenzecrypto.giacenze_crypto.Principale_EmoneyVista.Token;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** La pagina <i>E-Money Token</i> ({@link Principale_EmoneyVista}): chi è riconosciuto, quanto conta, chi manca. Movimenti inventati. */
class Principale_EmoneyVistaTest {

    private static final Elenchi E = new Elenchi(new EmoneyToken.Elenco(List.of("USDC", "EURC"), "2023-01-01", java.util.Set.of("eurc")), List.of("USDT"), List.of("DAI"));
    private final List<String[]> movimenti = new ArrayList<>();
    private final Map<String, String> tabella = Principale.Mappa_EMoney, esatte = Principale.Mappa_EMoney_CaseSensitive;

    @BeforeEach
    @AfterEach
    void pulisce() {
        tabella.clear();
        esatte.clear();
    }

    private void riga(String data, String esce, String entra) {
        String[] m = new String[Importazioni.ColonneTabella];
        Arrays.fill(m, "");
        m[0] = data.replaceAll("[-: ]", "") + "00_Test_1_" + movimenti.size() + "_SC";
        m[1] = data;
        m[8] = esce;
        m[9] = esce.isEmpty() ? "" : esce.equals("EUR") ? "FIAT" : esce.startsWith("NFT") ? "NFT" : "Crypto";
        m[11] = entra;
        m[12] = entra.isEmpty() ? "" : entra.equals("EUR") ? "FIAT" : entra.startsWith("NFT") ? "NFT" : "Crypto";
        movimenti.add(m);
    }

    private List<Token> token() {
        return Token(movimenti, tabella, esatte, E);
    }

    @Test
    void siContanoMovimentiEScambiConUnaCripto() {
        tabella.put("USDC", "2024-07-01");
        riga("2024-01-01 10:00", "BTC", "USDC");
        riga("2024-08-01 10:00", "BTC", "usdc");
        riga("2024-08-02 10:00", "USDC", "EUR");
        riga("2024-08-03 10:00", "USDC", "NFT uno");
        riga("2024-08-04 10:00", "USDC", "");
        riga("2024-08-05 10:00", "USDC", "USDC");
        riga("2024-08-06 10:00", "ETH", "USDT");
        riga("2022-08-06 10:00", "ETH", "USDT");
        riga("2024-08-07 10:00", "USDT", "USDC");
        List<Token> l = token();
        assertEquals(List.of("USDC", "USDT"), l.stream().map(Token::nome).toList(), "prima quelli in tabella, poi quelli che mancano");
        Token c = l.get(0), t = l.get(1);
        assertEquals(7, c.movimenti(), "anche scritto con altre maiuscole, e una volta sola se è su tutti e due i lati");
        assertEquals(2, c.scambi(), "BTC dopo la data e USDT, che non è in tabella: non euro, NFT, prelievi o se stesso");
        assertTrue(c.InTabella() && !t.InTabella());
        assertEquals(3, t.movimenti());
        assertEquals(1, t.scambi(), "dalla decorrenza dell'elenco, e USDC è già E-Money");
        assertEquals("È nell'elenco dei token MiCA del programma, non in euro.", CheCosE(c, E));
    }

    @Test
    void leMaiuscoleEsatte() {
        tabella.put("DAI", "2023-01-01");
        assertEquals("DAI", Riconosciuto("dai", tabella, esatte));
        esatte.put("DAI", "SI");
        assertNull(Riconosciuto("dai", tabella, esatte));
        assertEquals("DAI", Riconosciuto("DAI", tabella, esatte));
        //la stessa risposta del motore
        assertNull(Funzioni.DataDecorrenzaEmoney("dai"));
        riga("2024-01-01 10:00", "BTC", "dai");
        assertEquals(List.of(false), token().stream().filter(t -> t.movimenti() > 0).map(Token::InTabella).toList(), "scritto così manca");
    }

    @Test
    void aggiungerePiuTokenNonCambiaQuelliCheCiSono() {
        tabella.put("usdc", "2024-07-01");
        assertEquals(Map.of("EURC", "2023-01-01"), DaAggiungere(0, E, tabella, esatte));
        assertEquals(List.of("EURC", "USDT", "DAI"), new ArrayList<>(DaAggiungere(2, E, tabella, esatte).keySet()));
    }

    @Test
    void iTesti() {
        assertEquals("da sempre", Da(DA_SEMPRE));
        assertEquals("dal 01/07/2024", Da("2024-07-01"));
        Map<String, String> a = new TreeMap<>(Map.of("USDC", "2024-07-01|NO")), b = new TreeMap<>(a);
        b.put("DAI", "2000-01-01|NO");
        assertEquals("Hai aggiunto DAI, E-Money da sempre", CheCosaHaiFatto(a, b));
        assertEquals("Hai tolto DAI dalla tabella", CheCosaHaiFatto(b, a));
        assertEquals("USDC adesso è E-Money dal 01/01/2025", CheCosaHaiFatto(a, Map.of("USDC", "2025-01-01|NO")));
        assertEquals("USDC adesso vale solo scritto così", CheCosaHaiFatto(a, Map.of("USDC", "2024-07-01|SI")));
    }

    @Test
    void comEraInUnaDichiarazione() {
        Dichiarazioni.Dichiarazione d = new Dichiarazioni.Dichiarazione();
        d.Fam = Dichiarazioni.Famiglia.RT;
        assertNull(Archiviato("USDC", d), "la dichiarazione non lo dice");
        d.Opzioni.put("Token E-Money", "EURC dal 2023-01-01, USDC dal 2024-07-01");
        assertEquals("E-Money dal 01/07/2024", Archiviato("USDC", d));
        assertEquals("non era in tabella", Archiviato("USDT", d));
        d.Opzioni.put("Token E-Money", "nessuno");
        assertEquals("non era in tabella", Archiviato("USDC", d));
    }
}
