package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Il tab ISEE sui predefiniti veri di {@code RW_Predefiniti.json}: per ogni exchange noto un movimento nel suo
 * wallet, poi il calcolo e il prospetto DSU (Sez. II), e il codice operatore che esce deve essere quello fissato
 * qui sotto. Il codice atteso e' scritto a mano, non ricavato dal JSON con la stessa regola del programma: se
 * qualcuno cambia un identificativo o la regola, il test lo dice. Dati inventati (una quantita' di BTC).
 */
class Calcoli_ISEEPredefinitiExchangeTest {

    @TempDir
    static Path tempDir;

    private static int progressivo = 0;

    /** Prezzo finto: 100 euro per unita'. */
    private static final Calcoli_RW_Giacenze.PrezzoGiacenza PREZZO = (m, istante) ->
            new BigDecimal(m.Qta).multiply(new BigDecimal("100")).stripTrailingZeros().toPlainString();

    /** Codice operatore atteso per exchange, per un movimento del 2026 (quando tutti i periodi sono aperti). */
    private static final Map<String, String> ATTESI_2026 = new HashMap<>();

    static {
        ATTESI_2026.put("coinbase", "ELU36476644");
        ATTESI_2026.put("kraken", "E711781");
        ATTESI_2026.put("cryptocom", "EC88392");
        ATTESI_2026.put("okx", "EC88193");
        ATTESI_2026.put("bitpanda", "EATU78580117");
        ATTESI_2026.put("kucoin", "EATU81794426");
        ATTESI_2026.put("revolut", "ECY10430310Q");
        ATTESI_2026.put("bitstamp", "ELU27823117");
        ATTESI_2026.put("bybiteu", "EATU81320713");
        // senza entita' UE o senza codice trovato: END finche' l'utente non scrive il suo
        for (String id : new String[] {"binance", "bitget", "bybit", "nexo", "gemini", "bitfinex", "gateio",
            "etherfi", "minipay"}) {
            ATTESI_2026.put(id, Calcoli_ISEE.OPERATORE_END);
        }
    }

    @BeforeAll
    static void apre() {
        VarStatiche.setWorkingDirectory(tempDir.toString() + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase(), "Impossibile creare il database H2 temporaneo per i test");
        Principale_GruppiWalletRW.Pers_RW_SeminaERiconcilia();
    }

    @AfterAll
    static void chiude() throws Exception {
        Principale.MappaCryptoWallet.clear();
        DatabaseH2.Mappa_Wallet_Gruppo.clear();
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @BeforeEach
    void setUp() throws Exception {
        Principale.MappaCryptoWallet.clear();
        DatabaseH2.Mappa_Wallet_Gruppo.clear();
        try (Statement st = DatabaseH2.connectionPersonale.createStatement()) {
            st.execute("DELETE FROM WALLETGRUPPO");
        }
        Principale_GruppiWalletRW.raggruppaWalletExchangeNoti(
                List.of("Binance", "Coinbase", "Kraken", "Crypto.com", "OKX", "Bitpanda", "Bitget", "KuCoin",
                        "Bybit", "Revolut", "Nexo", "Bitstamp", "Gemini", "Bitfinex", "Gate.io", "Bybit EU"));
        progressivo = 0;
    }

    private static void deposito(String data, String wallet) {
        String id = data.replace("-", "").replace(":", "").replace(" ", "") + "_TEST_"
                + String.format("%03d", ++progressivo) + "_001_DC";
        String[] m = new String[Importazioni.ColonneTabella];
        Arrays.fill(m, "");
        m[0] = id;
        m[1] = data;
        m[3] = wallet;
        m[11] = "BTC";
        m[12] = "Crypto";
        m[13] = "1";
        m[15] = "100";
        Principale.MappaCryptoWallet.put(id, m);
    }

    /** I rapporti 99 del gruppo, con la riga corrispondente del prospetto DSU. */
    private static List<String[]> righeProspettoDelGruppo(Calcoli_ISEE.Risultato ris, String gruppo) {
        List<String[]> prospetto = Principale_ISEE_Prospetto.RigheSezioneII(ris);
        List<Calcoli_ISEE.Rapporto> r99 = new ArrayList<>();
        for (Calcoli_ISEE.Rapporto r : ris.rapporti) {
            if (!r.contoCorrente()) {
                r99.add(r);
            }
        }
        assertEquals(r99.size(), prospetto.size());
        List<String[]> out = new ArrayList<>();
        for (int i = 0; i < r99.size(); i++) {
            if (r99.get(i).gruppo.equals(gruppo)) {
                out.add(prospetto.get(i));
            }
        }
        return out;
    }

    @Test
    void ogniExchangeNoto_haNelProspettoIlCodiceOperatoreStabilito() {
        DatiPredefinitiRW p = DatiPredefinitiRW.Carica();
        assertNotNull(p);
        assertEquals(p.exchange().size(), ATTESI_2026.size(), "un exchange nuovo va aggiunto agli attesi");
        for (DatiPredefinitiRW.ExchangePredef ex : p.exchange()) {
            if (DatabaseH2.Pers_GruppoWallet_Leggi(ex.nome, false) == null) {
                // ether.fi e MiniPay nascono dai loro importatori di wallet, non dal nome di un exchange
                Principale_GruppiWalletRW.raggruppaWalletExchangeNoti(List.of(ex.nome));
                if (DatabaseH2.Pers_GruppoWallet_Leggi(ex.nome, false) == null) {
                    DatabaseH2.Pers_GruppoWallet_Scrivi(ex.nome, ex.gruppo);
                }
            }
            assertEquals(ex.gruppo, DatabaseH2.Pers_GruppoWallet_Leggi(ex.nome, false), ex.id + ": gruppo del wallet");
            deposito("2026-03-10 10:00", ex.nome);
        }
        Calcoli_ISEE.Risultato ris = Calcoli_ISEE.calcola(2026, PREZZO, (valuta, importo, data) -> importo, null);

        for (DatiPredefinitiRW.ExchangePredef ex : p.exchange()) {
            String atteso = ATTESI_2026.get(ex.id.toLowerCase());
            assertNotNull(atteso, "exchange senza codice atteso: " + ex.id);
            List<String[]> righe = righeProspettoDelGruppo(ris, ex.gruppo);
            assertEquals(1, righe.size(), ex.id + ": un solo rapporto 99 nel 2026");
            assertEquals(atteso, righe.get(0)[3], ex.id + ": codice operatore nel prospetto");
            assertTrue(righe.get(0)[3].matches("END|E[A-Z0-9]{1,15}"), ex.id + ": formato del codice");
        }
    }

    @Test
    void coinbase2025_haDueRapportiPerIDueOperatori() {
        // Coinbase Europe (Irlanda) fino al 19/06/2025, Coinbase Lussemburgo dal 20/06/2025: due rapporti 99
        // nello stesso gruppo, ciascuno con il suo codice.
        deposito("2025-03-10 10:00", "Coinbase");
        deposito("2025-09-10 10:00", "Coinbase");
        Calcoli_ISEE.Risultato ris = Calcoli_ISEE.calcola(2025, PREZZO, (valuta, importo, data) -> importo, null);
        List<String[]> righe = righeProspettoDelGruppo(ris, "Wallet 102");
        List<String> codici = new ArrayList<>();
        for (String[] r : righe) {
            codici.add(r[3]);
        }
        assertEquals(List.of("E675475", "ELU36476644"), codici);
    }

    @Test
    void ilCodiceScrittoDallUtenteVinceSuQuelloDelPredefinito() {
        deposito("2026-03-10 10:00", "OKX");
        deposito("2026-03-10 10:00", "Binance");
        Map<String, Calcoli_ISEE.DatiUtente> utente = new HashMap<>();
        Calcoli_ISEE.DatiUtente okx = new Calcoli_ISEE.DatiUtente();
        okx.operatore = "EMT12345678";
        Calcoli_ISEE.DatiUtente binance = new Calcoli_ISEE.DatiUtente();
        binance.operatore = "EFR987654321";
        utente.put("OKX", okx);
        utente.put("BINANCE", binance);
        Calcoli_ISEE.Risultato ris = Calcoli_ISEE.calcola(2026, PREZZO, (valuta, importo, data) -> importo,
                chiave -> {
                    if (chiave.startsWith("Wallet 105|")) return utente.get("OKX");
                    if (chiave.startsWith("Wallet 101|")) return utente.get("BINANCE");
                    return null;
                });
        for (Calcoli_ISEE.Rapporto r : ris.rapporti) {
            if (r.gruppo.equals("Wallet 105")) {
                assertEquals("EMT12345678", r.operatore, "vince quello dell'utente");
                assertEquals("EC88193", r.operatorePeriodo, "quello del periodo resta com'e'");
            }
            if (r.gruppo.equals("Wallet 101")) {
                assertEquals("EFR987654321", r.operatore, "anche al posto di END");
                assertEquals(Calcoli_ISEE.OPERATORE_END, r.operatorePeriodo);
            }
        }
        assertEquals("EMT12345678", righeProspettoDelGruppo(ris, "Wallet 105").get(0)[3]);
    }
}
