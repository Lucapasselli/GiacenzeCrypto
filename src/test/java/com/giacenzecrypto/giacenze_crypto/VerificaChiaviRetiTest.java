package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.giacenzecrypto.giacenze_crypto.VerificaChiaviReti.Esito;
import com.giacenzecrypto.giacenze_crypto.VerificaChiaviReti.Risposta;
import com.giacenzecrypto.giacenze_crypto.VerificaChiaviReti.Servizio;
import com.giacenzecrypto.giacenze_crypto.VerificaChiaviReti.Stato;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** La prova delle chiavi dei servizi ({@link VerificaChiaviReti}, B73). I rifiuti sono le risposte vere a una chiave inventata, lette il 27/12/2026. */
class VerificaChiaviRetiTest {

    private static final String CHIAVE = "chiave-inventata-123";
    @TempDir
    static Path tempDir;

    @BeforeAll
    static void apre() {
        VarStatiche.setWorkingDirectory(tempDir + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
    }

    @AfterAll
    static void chiude() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    private static Esito risponde(Servizio s, int codice, String corpo) {
        Esito e = VerificaChiaviReti.Prova(s, CHIAVE, (url, h, c) -> new Risposta(codice, corpo));
        assertFalse(e.messaggio().contains(CHIAVE), "la chiave non va mai nei messaggi");
        return e;
    }

    @Test
    void leRisposteAUnaChiaveInventataSonoRifiuti() {
        Object[][] r = {{Servizio.HELIUS, 401, "Unauthorized"}, {Servizio.ETHERSCAN, 200, "{\"status\":\"0\",\"message\":\"NOTOK\",\"result\":\"Invalid API Key (#err2)\",\"agent_help\":{\"code\":\"API_KEY_INVALID\","
                + "\"message\":\"The API key provided is not valid. AI agents using MCP can connect without a key (rate limited, no PRO tools).\"}}"},
            {Servizio.COINGECKO, 401, "{\"status\":{\"error_code\":10002,\"error_message\":\"API Key Missing.\"}}"}, {Servizio.MORALIS, 401, "{\"message\":\"Token is invalid format\"}"},
            {Servizio.CRONOS, 401, "{\"message\":\"Unauthorized\"}"}, {Servizio.UNISAT, 403, "{\"code\":-2002,\"msg\":\"Invalid API key.\",\"data\":null}"}, {Servizio.BLOCKSCOUT, 401, "{\"error\":\"Unauthorized\"}"},
            {Servizio.NODEREAL, 401, "{\"jsonrpc\":\"2.0\",\"id\":null,\"error\":{\"code\":-32000,\"message\":\"Unauthorized\"}}"}};
        assertEquals(Servizio.values().length, r.length);
        for (Object[] x : r) {
            Esito e = risponde((Servizio) x[0], (Integer) x[1], (String) x[2]);
            assertEquals(Stato.RIFIUTATA, e.stato(), x[0] + "");
            assertTrue(e.messaggio().startsWith(((Servizio) x[0]).nome), e.messaggio());
        }
    }

    @Test
    void leRisposteBuone() {
        String numero = "{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":\"0x14f857d\"}";
        for (Servizio s : List.of(Servizio.ETHERSCAN, Servizio.CRONOS, Servizio.BLOCKSCOUT, Servizio.NODEREAL)) assertEquals(Stato.VALIDA, risponde(s, 200, numero).stato(), s.name());
        assertEquals(Stato.VALIDA, risponde(Servizio.HELIUS, 200, "{\"jsonrpc\":\"2.0\",\"result\":{\"context\":{\"slot\":1},\"value\":1},\"id\":1}").stato());
        assertEquals(Stato.VALIDA, risponde(Servizio.COINGECKO, 200, "{\"gecko_says\":\"(V3) To the Moon!\"}").stato());
        assertEquals(Stato.VALIDA, risponde(Servizio.UNISAT, 200, "{\"code\":0,\"msg\":\"ok\",\"data\":{}}").stato());
        assertEquals(Stato.VALIDA, risponde(Servizio.MORALIS, 200, "24000000").stato());
    }

    @Test
    void unServizioOccupatoONonRaggiungibileNonDiceNienteDellaChiave() {
        for (Servizio s : Servizio.values()) {
            assertEquals(Stato.NON_PROVATA, risponde(s, 429, "").stato());
            assertEquals(Stato.NON_PROVATA, risponde(s, 503, "<html>").stato());
            assertEquals(Stato.NON_PROVATA, risponde(s, 403, "<!DOCTYPE html>una verifica").stato(), "una pagina anti-bot non è un rifiuto");
            Esito e = VerificaChiaviReti.Prova(s, CHIAVE, (url, h, c) -> {
                throw new IOException("non arrivo a " + url);
            });
            assertEquals(Stato.NON_PROVATA, e.stato());
            assertFalse(e.messaggio().contains(CHIAVE));
        }
        assertEquals(Stato.NON_PROVATA, risponde(Servizio.ETHERSCAN, 200, "{\"status\":\"0\",\"message\":\"NOTOK\",\"result\":\"Max calls per sec rate limit reached (3/sec)\"}").stato());
        assertEquals(Stato.RIFIUTATA, risponde(Servizio.MORALIS, 401, "{\"message\":\"Your Moralis Free usage is paused\"}").stato());
        assertTrue(risponde(Servizio.MORALIS, 401, "{\"message\":\"Your Moralis Free usage is paused\"}").messaggio().contains("abbonamento"));
    }

    @Test
    void unaChiaveCopiataMaleNonEsceInRete() {
        List<String> chieste = new ArrayList<>();
        for (String k : List.of("", "due parole", "a\ncapo", "perché")) {
            assertEquals(Stato.RIFIUTATA, VerificaChiaviReti.Prova(Servizio.COINGECKO, k, (url, h, c) -> {
                chieste.add(url);
                return new Risposta(200, "{\"gecko_says\":1}");
            }).stato());
        }
        assertTrue(chieste.isEmpty());
    }

    @Test
    void lUltimaProvaValePerLaChiaveCheCAdesso() {
        Servizio s = Servizio.CRONOS;
        DatabaseH2.Opzioni_Scrivi(s.opzione, CHIAVE);
        assertEquals("", VerificaChiaviReti.Ultima(s).quando());
        VerificaChiaviReti.Ricorda(s, CHIAVE, new Esito(Stato.VALIDA, ""));
        assertEquals(Stato.VALIDA, VerificaChiaviReti.Ultima(s).stato());
        VerificaChiaviReti.Ricorda(s, CHIAVE, new Esito(Stato.NON_PROVATA, "manca la rete"));
        assertEquals(Stato.VALIDA, VerificaChiaviReti.Ultima(s).stato(), "senza risposta resta quella di prima");
        DatabaseH2.Opzioni_Scrivi(s.opzione, "un-altra");
        assertEquals(Stato.NON_PROVATA, VerificaChiaviReti.Ultima(s).stato());
        assertTrue(DatabaseH2.Opzioni_LeggiConPrefisso(ProfiliUtente.PREFISSO_CHIAVI).keySet().stream().allMatch(k -> Servizio.Di(k) != null), "la prova non si copia con le chiavi in un profilo nuovo");
        assertFalse(DatabaseH2.Opzioni_LeggiConPrefisso("ProvaChiave_").values().stream().anyMatch(v -> v.contains(CHIAVE)));
    }

    @Test
    void ogniChiaveHaIlPrefissoDaCopiareNeiProfili() {
        for (Servizio s : Servizio.values()) {
            assertTrue(s.opzione.startsWith(ProfiliUtente.PREFISSO_CHIAVI), s.name());
            assertTrue(s.sito.startsWith("https://"), s.name());
        }
    }
}
