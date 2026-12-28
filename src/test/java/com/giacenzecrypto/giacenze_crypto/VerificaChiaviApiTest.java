package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale_ResocontoImportTest.*;
import static org.junit.jupiter.api.Assertions.*;

import com.giacenzecrypto.giacenze_crypto.Principale_ExchangeApi.Collegato;
import com.giacenzecrypto.giacenze_crypto.VerificaChiaviApi.Esito;
import com.giacenzecrypto.giacenze_crypto.VerificaChiaviApi.Risposta;
import com.giacenzecrypto.giacenze_crypto.VerificaChiaviApi.Stato;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** La prova delle chiavi API ({@link VerificaChiaviApi}, B29) e la finestra che le raccoglie ({@link GUI_ExchangeAPI}). Chiavi e risposte inventate, niente rete. */
class VerificaChiaviApiTest {

    @TempDir
    static Path tempDir;
    private static final String K = "ChiaveInventata00a4f2", S = "SegretoInventato", P = "frase";
    private final List<String> chiamati = new ArrayList<>();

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

    @BeforeEach
    void pulisce() {
        Principale.MappaCryptoWallet.clear();
        for (Principale_ExchangeApi.Exchange e : Principale_ExchangeApi.EXCHANGE) {
            DatabaseH2.Pers_ExchangeApi_Cancella(e.nome());
            VerificaChiaviApi.Dimentica(e.nome());
        }
        DatabaseH2.Pers_Opzioni_Scrivi(CcxtInterop.OPZIONE_HOSTNAME_OKX, "");
    }

    private Esito binance(int codice, String corpo) {
        return VerificaChiaviApi.Prova("Binance", K, S, "", (url, h) -> {
            chiamati.add(url);
            if (url.endsWith("/api/v3/time")) return new Risposta(200, "{\"serverTime\":1735689600000}");
            assertEquals(K, h.get("X-MBX-APIKEY"));
            assertTrue(url.contains("timestamp=1735689600000") && url.contains("&signature="), url);
            assertFalse(url.contains(S) || url.contains(K), "le credenziali non vanno nell'indirizzo");
            return new Risposta(codice, corpo);
        });
    }

    @Test
    void binance_distingueLaLetturaDalResto() {
        assertTrue(binance(200, "{\"ipRestrict\":true,\"createTime\":1,\"enableReading\":true,\"enableWithdrawals\":false,\"enableSpotAndMarginTrading\":false}").SolaLettura());
        Esito e = binance(200, "{\"enableReading\":true,\"enableWithdrawals\":false,\"enableSpotAndMarginTrading\":true}");
        assertTrue(e.operazioni() && !e.prelievi() && !e.SolaLettura());
        assertTrue(binance(200, "{\"enableReading\":true,\"enableWithdrawals\":true}").prelievi());
        assertTrue(binance(200, "{\"enableReading\":true,\"permessoNuovoDemo\":true}").operazioni(), "un permesso che il programma non conosce non è sola lettura");
    }

    @Test
    void unRifiutoNonEUnaReteCheManca() {
        assertEquals(Stato.RIFIUTATA, binance(401, "{\"code\":-2015,\"msg\":\"Invalid API-key\"}").stato());
        assertEquals("L'API secret non è quello di questa chiave.", binance(400, "{\"code\":-1022,\"msg\":\"x\"}").messaggio());
        assertEquals(Stato.NON_PROVATA, binance(503, "").stato());
        assertEquals(Stato.NON_PROVATA, binance(200, "<html>").stato());
        for (String x : List.of("Binance", "OKX")) {
            assertEquals(Stato.NON_PROVATA, VerificaChiaviApi.Prova(x, K, S, P, (u, h) -> {
                throw new IOException("niente rete");
            }).stato(), x);
        }
    }

    @Test
    void okx_cercaIlDominioDellaChiaveELoRicorda() {
        Esito e = VerificaChiaviApi.Prova("OKX", K, S, P, (url, h) -> {
            chiamati.add(url);
            assertEquals(P, h.get("OK-ACCESS-PASSPHRASE"));
            if (url.startsWith("https://my.okx.com")) throw new IOException("non risponde");
            if (url.startsWith("https://eea.okx.com")) return new Risposta(401, "{\"code\":\"50119\",\"msg\":\"x\"}");
            return new Risposta(200, "{\"code\":\"0\",\"data\":[{\"perm\":\"read_only\"}]}");
        });
        assertTrue(e.SolaLettura());
        assertEquals(3, chiamati.size());
        assertEquals("www.okx.com", DatabaseH2.Pers_Opzioni_Leggi(CcxtInterop.OPZIONE_HOSTNAME_OKX));
        chiamati.clear();
        Esito due = VerificaChiaviApi.Prova("OKX", K, S, P, (url, h) -> {
            chiamati.add(url);
            return new Risposta(200, "{\"code\":\"0\",\"data\":[{\"perm\":\"read_only,withdraw,trade\"}]}");
        });
        assertTrue(due.prelievi() && due.operazioni());
        assertEquals(List.of("https://www.okx.com/api/v5/account/config"), chiamati, "il dominio noto si prova per primo");
    }

    @Test
    void okx_laPassphraseSbagliataSiDice() {
        Esito e = VerificaChiaviApi.Prova("OKX", K, S, P, (url, h) -> new Risposta(401, "{\"code\":\"50105\",\"msg\":\"x\"}"));
        assertEquals(Stato.RIFIUTATA, e.stato());
        assertTrue(e.messaggio().startsWith("La passphrase è sbagliata"));
        assertEquals(Stato.RIFIUTATA, VerificaChiaviApi.Prova("OKX", K, S, P, (url, h) -> new Risposta(401, "{\"code\":\"50119\"}")).stato(), "nessun dominio la conosce");
    }

    @Test
    void bitget_serveIlPermessoTax() {
        assertEquals(Stato.RIFIUTATA, VerificaChiaviApi.DaPermessiBitget(new Bitget_API.Account(0, List.of("stor"))).stato());
        assertTrue(VerificaChiaviApi.DaPermessiBitget(new Bitget_API.Account(0, List.of("taxr", "stor"))).SolaLettura());
        assertTrue(VerificaChiaviApi.DaPermessiBitget(new Bitget_API.Account(0, List.of("taxr", "stow"))).operazioni());
    }

    // ------------------------------------------------------------------------------------------------ la finestra

    private Esito risposta;
    private final List<String> scaricati = new ArrayList<>();

    private GUI_ExchangeAPI.Pannello pannello() {
        return new GUI_ExchangeAPI.Pannello(new GUI_ExchangeAPI.Azioni() {
            @Override
            public void Scarica(List<Collegato> quali) {
                quali.forEach(c -> scaricati.add(c.nome()));
            }

            @Override
            public void CaricaFile(String exchange) {
            }

            @Override
            public void Chiudi() {
                scaricati.add("chiusa");
            }

            @Override
            public Esito Prova(String exchange, String chiave, String segreto, String passphrase) {
                return risposta;
            }

            @Override
            public boolean ConfermaTogli(String exchange) {
                return true;
            }

            @Override
            public boolean ConfermaAnniPassati() {
                return true;
            }
        }, Runnable::run, Runnable::run);
    }

    private static String[] mov(String id, String quando) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = id;
        v[1] = quando;
        v[3] = "Binance";
        Principale.MappaCryptoWallet.put(id, v);
        return v;
    }

    @Test
    void laChiaveSiSalvaSoloSeLExchangeLaAccetta() {
        GUI_ExchangeAPI.Pannello p = pannello();
        p.Proponi("OKX");
        assertTrue(p.scrive);
        p.chiave.setText(K);
        p.segreto.setText(S);
        p.Collega(false);
        assertTrue(testo(p).contains("chiede anche la passphrase"));
        p.passphrase.setText(P);
        risposta = new Esito(Stato.RIFIUTATA, false, false, "La chiave demo non esiste.");
        p.Collega(false);
        assertTrue(testo(p).contains("La chiave demo non esiste.") && !testo(p).contains("Salva senza provarla"));
        assertTrue(DatabaseH2.Pers_ExchangeApi_LeggiTabella().isEmpty());
        assertEquals(K, new String(p.chiave.getPassword()), "quello che è stato scritto resta");
        risposta = new Esito(Stato.NON_PROVATA, false, false, "Non risponde.");
        p.Collega(false);
        assertTrue(DatabaseH2.Pers_ExchangeApi_LeggiTabella().isEmpty());
        pulsante(p, "Salva senza provarla").doClick(0);
        assertEquals(K, DatabaseH2.Pers_ExchangeApi_LeggiTabella().get("OKX")[2]);
        assertTrue(testo(p).contains("Non ancora provata"), "non si dice valida una chiave mai provata");
        risposta = new Esito(Stato.VALIDA, false, false, "");
        pulsante(p, "Prova").doClick(0);
        assertTrue(testo(p).contains("Sola lettura") && testo(p).contains("Non può comprare, vendere né prelevare."));
    }

    @Test
    void laChiaveSiCambiaESiCopre() {
        risposta = new Esito(Stato.VALIDA, true, false, "");
        DatabaseH2.Pers_ExchangeApi_Scrivi("Binance", K, S, "");
        GUI_ExchangeAPI.Pannello p = pannello();
        assertEquals("Binance", p.scelto);
        assertFalse(testo(p).contains(K) || testo(p).contains(S));
        assertTrue(testo(p).contains("a4f2"));
        pulsante(p, "Mostra").doClick(0);
        assertTrue(testo(p).contains(K) && testo(p).contains(S));
        pulsante(p, "Cambia").doClick(0);
        assertTrue(p.scrive && p.chiave.getPassword().length == 0);
        assertFalse(testo(p).contains(K));
        p.chiave.setText("AltraChiaveInventata9c1d");
        p.segreto.setText(S);
        p.Collega(false);
        assertEquals("AltraChiaveInventata9c1d", DatabaseH2.Pers_ExchangeApi_LeggiTabella().get("Binance")[2]);
        assertTrue(testo(p).contains("Può prelevare"), "si salva lo stesso, ma si dice");
        pulsante(p, "Cambia").doClick(0);
        p.Indietro();
        assertFalse(p.scrive);
        assertEquals(List.of(), scaricati, "Annulla torna alla scheda, non chiude");
        pulsante(p, "Togli").doClick(0);
        assertTrue(DatabaseH2.Pers_ExchangeApi_LeggiTabella().isEmpty());
        assertNull(VerificaChiaviApi.Ultima("Binance", "AltraChiaveInventata9c1d"));
    }

    @Test
    void binanceRiparteDallUltimoMovimentoCheNonVieneDaUnFile() {
        DatabaseH2.Pers_ExchangeApi_Scrivi("Binance", K, S, "");
        assertEquals("Dall'inizio", Principale_ExchangeApi.RiparteDa(Principale_ExchangeApi.Collegati().get(0)));
        assertEquals(Principale_ExchangeApi.INIZIO, Principale_ExchangeApi.Partenza(Principale_ExchangeApi.Collegati().get(0)));
        mov("20250110101112_Binance_001_001_RW", "2025-01-10 10:11");
        DocumentiFonte.Registrazione r = DocumentiFonte.RegistraContenuto("a,b", "prova.csv", DocumentiFonte.TIPO_CSV, "Binance CSV.json");
        mov("20250310101112_Binance_001_001_RW", "2025-03-10 10:11")[41] = String.valueOf(r.Id);
        Collegato c = Principale_ExchangeApi.Collegati().get(0);
        assertEquals("10/03/2025 10:11", Principale_ExchangeApi.Istante(c.ultimo()));
        assertEquals("10/01/2025 10:11", Principale_ExchangeApi.RiparteDa(c));
        assertEquals(FunzioniDate.ConvertiDatainLongSecondo("2025-01-10 10:11:12") + 1000, Principale_ExchangeApi.Partenza(c));
        assertEquals(2, c.movimenti());
    }
}
