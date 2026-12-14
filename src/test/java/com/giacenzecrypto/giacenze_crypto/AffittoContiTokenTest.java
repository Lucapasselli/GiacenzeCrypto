package com.giacenzecrypto.giacenze_crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Il libro dell'affitto dei conti token Solana ({@link AffittoContiToken}): quanto affitto l'importazione ha lasciato fuori dalla gamba SOL
 * conto per conto, e il rimborso di lamport in eccesso ({@code withdrawExcessLamports}) che toglie dal deposito al massimo quello.
 * Il caso reale (13/12/2026): un conto Token-2022 aperto con 1.559.560 lamport che ne rende 769.035, e altri due conti che rendono
 * 733.965 e 769.035 ma il cui affitto era stato contato come uscita. Indirizzi e transazioni inventati.
 */
class AffittoContiTokenTest {

    private static final String WALLET = indirizzo(1);
    private static final String CONTO_A = indirizzo(2);
    private static final String CONTO_B = indirizzo(3);
    private static final String CONTO_C = indirizzo(4);
    private static final String MINT = indirizzo(5);
    private static final String ATA = "ATokenGPvbdGVxr1b2hvZbsiqW5xWH25efTNsLJA8knL";
    private static final String TOKEN2022 = "TokenzQdBNbLqP5VEhdkAS6EPFLC1PHnBqCXEpPxuEb";
    private static final String AGGREGATORE = indirizzo(6);

    @TempDir
    static Path tempDir;

    /** L'importazione cerca prezzi personalizzati: serve il database personale. */
    @BeforeAll
    static void apreDatabaseTemporaneo() {
        VarStatiche.setWorkingDirectory(tempDir.toString() + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase(), "Impossibile creare il database H2 temporaneo per i test");
    }

    @AfterAll
    static void chiudeDatabase() throws Exception {
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    private static BigDecimal d(String s) {
        return new BigDecimal(s);
    }

    // ------------------------------------------------------------------------------------------------------ il libro

    @Test
    void l_aperturaLasciaFuoriL_affittoELaChiusuraLoRende() {
        Map<String, BigDecimal> libro = new LinkedHashMap<>();
        AffittoContiToken.Esito apre = AffittoContiToken.Applica(Map.of(CONTO_A, d("0.00155956")), Set.of(), libro);
        assertEquals(0, d("0.00155956").compareTo(apre.escluso()));
        assertEquals(0, d("0.00155956").compareTo(apre.segnati().get(CONTO_A)));
        assertEquals(0, d("0.00155956").compareTo(libro.get(CONTO_A)));
        AffittoContiToken.Esito chiude = AffittoContiToken.Applica(Map.of(CONTO_A, d("-0.00155956")), Set.of(), libro);
        assertEquals(0, d("-0.00155956").compareTo(chiude.escluso()));
        assertTrue(libro.isEmpty());
    }

    @Test
    void l_eccessoToglieDalDepositoAlMassimoQuelloCheCEraNelLibro() {
        Map<String, BigDecimal> libro = new LinkedHashMap<>(Map.of(CONTO_A, d("0.00155956")));
        //Il conto A rende 0,000769035: si toglie solo quello, il resto dell'affitto resta nel libro
        AffittoContiToken.Esito e = AffittoContiToken.Applica(Map.of(CONTO_A, d("-0.000769035")), Set.of(CONTO_A), libro);
        assertEquals(0, d("-0.000769035").compareTo(e.escluso()));
        assertEquals(0, d("0.000790525").compareTo(libro.get(CONTO_A)), "quello che il conto ancora trattiene");
        //Rende più di quello che c'era: il di più resta deposito
        AffittoContiToken.Esito troppo = AffittoContiToken.Applica(Map.of(CONTO_A, d("-0.002")), Set.of(CONTO_A), libro);
        assertEquals(0, d("-0.000790525").compareTo(troppo.escluso()));
        assertTrue(libro.isEmpty());
    }

    @Test
    void unContoNonNelLibroSiComportaCom_eraPrima() {
        //Chiusura di un conto aperto prima del libro: tutto il rimborso fuori dal deposito, come ha sempre fatto l'importazione
        Map<String, BigDecimal> libro = new LinkedHashMap<>();
        AffittoContiToken.Esito chiude = AffittoContiToken.Applica(Map.of(CONTO_B, d("-0.00203928")), Set.of(), libro);
        assertEquals(0, d("-0.00203928").compareTo(chiude.escluso()));
        assertTrue(chiude.segnati().isEmpty());
        //L'eccesso di un conto che il libro non ha resta un deposito: non si sa se l'affitto era stato lasciato fuori
        AffittoContiToken.Esito eccesso = AffittoContiToken.Applica(Map.of(CONTO_B, d("-0.000733965")), Set.of(CONTO_B), libro);
        assertEquals(0, eccesso.escluso().signum());
        assertTrue(eccesso.segnati().isEmpty());
        //Una variazione positiva di un conto riconosciuto solo dall'eccesso non e' un'apertura
        assertEquals(0, AffittoContiToken.Applica(Map.of(CONTO_B, d("0.001")), Set.of(CONTO_B), libro).escluso().signum());
    }

    @Test
    void ilTestoDelCampoSiScriveESiLegge() {
        Map<String, BigDecimal> m = new LinkedHashMap<>();
        m.put(CONTO_A, d("0.00155956"));
        m.put(CONTO_B, d("-0.000769035"));
        String testo = AffittoContiToken.Scrivi(m);
        assertEquals(CONTO_A + ":0.00155956," + CONTO_B + ":-0.000769035", testo);
        Map<String, BigDecimal> letto = AffittoContiToken.Leggi(testo + ",guasto,x:non-un-numero");
        assertEquals(2, letto.size(), "gli elementi non validi si saltano");
        assertEquals(0, d("-0.000769035").compareTo(letto.get(CONTO_B)));
        assertTrue(AffittoContiToken.Leggi(null).isEmpty());
    }

    @Test
    void ilLibroSiRicostruisceDaiCampiDatiDelWalletESommaAperturaERimborsi() {
        List<String[]> archivio = new ArrayList<>();
        archivio.add(riga(WALLET, CONTO_A + ":0.00155956"));
        archivio.add(riga(WALLET, CONTO_A + ":-0.000769035," + CONTO_B + ":0.002"));
        archivio.add(riga(WALLET, CONTO_B + ":-0.002"));
        archivio.add(riga(indirizzo(9), CONTO_C + ":5"));
        archivio.add(riga(WALLET, ""));
        Map<String, BigDecimal> libro = AffittoContiToken.Libro(archivio, WALLET);
        assertEquals(0, d("0.000790525").compareTo(libro.get(CONTO_A)));
        assertFalse(libro.containsKey(CONTO_B), "un conto a zero non è nel libro");
        assertFalse(libro.containsKey(CONTO_C), "un altro wallet");
        assertTrue(AffittoContiToken.Libro(archivio, null).isEmpty());
    }

    @Test
    void segnaScriveNellaPrimaRigaEIlLibroLaLegge() {
        List<String[]> righe = new ArrayList<>(List.of(riga(WALLET, ""), riga(WALLET, "")));
        assertTrue(AffittoContiToken.Segna(righe, Map.of(CONTO_A, d("0.001"))));
        assertFalse(Derivati.Dati(righe.get(0)).get(AffittoContiToken.CHIAVE).isBlank());
        assertTrue(Derivati.Dati(righe.get(1)).isEmpty(), "una riga sola");
        assertEquals(0, d("0.001").compareTo(AffittoContiToken.Libro(righe, WALLET).get(CONTO_A)));
        assertFalse(AffittoContiToken.Segna(righe, Map.of()));
        assertFalse(AffittoContiToken.Segna(new ArrayList<>(), Map.of(CONTO_A, d("1"))));
    }

    // ------------------------------------------------------------------------------------------------------ dall'importazione

    @Test
    void ilCasoRealeDelTokenDueMilaVentidue() throws Exception {
        Principale.MappaCryptoWallet.clear();
        //Apertura: l'aggregatore crea il conto Token-2022 con l'ATA, il wallet paga 1.559.560 lamport e 5.000 di commissione
        JSONObject apre = tx(WALLET, 5000, conto(WALLET, -1_564_560L), conto(CONTO_A, 1_559_560L))
                .put("instructions", new JSONArray().put(istr(AGGREGATORE, "", WALLET)
                        .put("innerInstructions", new JSONArray().put(istr(ATA, base58(new byte[]{1}), WALLET, CONTO_A, WALLET, MINT)))))
                .put("signature", "FirmaApreProva").put("timestamp", 1731189000L).put("slot", 100).put("description", "");
        //Eccesso: tre conti rendono lamport, uno solo era nel libro
        JSONObject eccesso = tx(WALLET, 5001, conto(WALLET, 2_267_034L), conto(CONTO_A, -769_035L), conto(CONTO_B, -733_965L),
                conto(CONTO_C, -769_035L))
                .put("instructions", new JSONArray()
                        .put(istr(TOKEN2022, base58(new byte[]{38}), CONTO_A, WALLET, WALLET))
                        .put(istr(TOKEN2022, base58(new byte[]{38}), CONTO_B, WALLET, WALLET))
                        .put(istr(TOKEN2022, base58(new byte[]{38}), CONTO_C, WALLET, WALLET)))
                .put("signature", "FirmaEccessoProva").put("timestamp", 1765660000L).put("slot", 200).put("description", "");
        Map<String, TransazioneDefi> t = importa(apre, eccesso);
        TransazioneDefi ta = t.get(WALLET + ".FirmaApreProva");
        TransazioneDefi te = t.get(WALLET + ".FirmaEccessoProva");
        assertNotNull(ta);
        assertNotNull(te);
        assertEquals(0, solNelloScambio(ta).signum(), "l'affitto non e' una gamba SOL");
        //Con la gamba SOL a zero resta la sola commissione: senza un tipo era «Transazione non contemplata» e la commissione non si scriveva
        assertNotNull(ta.TipoTransazione);
        java.util.List<String[]> righeApre = ta.RitornaRigheTabella();
        assertEquals(1, righeApre.size(), "la riga della commissione di rete");
        assertTrue(righeApre.get(0)[0].endsWith("_CM"));
        assertEquals(0, d("0.00155956").compareTo(ta.AffittoEscluso.get(CONTO_A)));
        assertEquals(0, d("-0.000769035").compareTo(te.AffittoEscluso.get(CONTO_A)));
        assertFalse(te.AffittoEscluso.containsKey(CONTO_B), "il libro non ha questi conti");
        assertEquals(0, d("0.001503000").compareTo(solNelloScambio(te)),
                "restano deposito solo i 733.965 e 769.035 lamport dei due conti il cui affitto era stato contato come uscita");
    }

    @Test
    void senzaIlLibroL_eccessoRestaUnDepositoCompleto() throws Exception {
        Principale.MappaCryptoWallet.clear();
        JSONObject eccesso = tx(WALLET, 5001, conto(WALLET, 2_267_034L), conto(CONTO_A, -769_035L), conto(CONTO_B, -733_965L),
                conto(CONTO_C, -769_035L))
                .put("instructions", new JSONArray()
                        .put(istr(TOKEN2022, base58(new byte[]{38}), CONTO_A, WALLET, WALLET))
                        .put(istr(TOKEN2022, base58(new byte[]{38}), CONTO_B, WALLET, WALLET)))
                .put("signature", "FirmaEccessoProva").put("timestamp", 1765660000L).put("slot", 200).put("description", "");
        TransazioneDefi te = importa(eccesso).get(WALLET + ".FirmaEccessoProva");
        assertTrue(te.AffittoEscluso.isEmpty());
        assertEquals(0, d("0.002272035").compareTo(solNelloScambio(te)), "come prima: i lamport rientrati sono un deposito");
    }

    @Test
    void ilRitiroDeiLamportPerUnAltroDestinatarioNonSiTocca() {
        JSONObject tx = tx(WALLET, 5001, conto(WALLET, -5001L), conto(CONTO_A, -769_035L), conto(ALTRO(), 769_035L))
                .put("instructions", new JSONArray().put(istr(TOKEN2022, base58(new byte[]{38}), CONTO_A, ALTRO(), WALLET)));
        Set<String> soloSeNelLibro = new HashSet<>();
        assertTrue(Trans_Solana.VariazioniContiTokenPropri(tx, WALLET, soloSeNelLibro).isEmpty(), "la destinazione non è il wallet");
        assertTrue(Trans_Solana.ContiEccessoLamport(tx, WALLET).isEmpty());
    }

    private static String ALTRO() {
        return indirizzo(7);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, TransazioneDefi> importa(JSONObject... transazioni) throws Exception {
        JSONArray a = new JSONArray();
        for (JSONObject t : transazioni) a.put(t);
        java.lang.reflect.Method m = Trans_Solana.class.getDeclaredMethod("parseTransactions", JSONArray.class, String.class);
        m.setAccessible(true);
        return (Map<String, TransazioneDefi>) m.invoke(null, a, WALLET);
    }

    @SuppressWarnings("unchecked")
    private static BigDecimal solNelloScambio(TransazioneDefi t) throws Exception {
        java.lang.reflect.Field f = TransazioneDefi.class.getDeclaredField("MappaToken");
        f.setAccessible(true);
        BigDecimal somma = BigDecimal.ZERO;
        for (TransazioneDefi.ValoriToken v : ((Map<String, TransazioneDefi.ValoriToken>) f.get(t)).values()) {
            if ("SOL".equals(v.Moneta)) somma = somma.add(new BigDecimal(v.Qta));
        }
        return somma;
    }

    // ------------------------------------------------------------------------------------------------------ costruzione

    private static JSONObject tx(String feePayer, long fee, JSONObject... conti) {
        JSONArray ad = new JSONArray();
        for (JSONObject c : conti) ad.put(c);
        return new JSONObject().put("feePayer", feePayer).put("fee", fee).put("accountData", ad);
    }

    private static JSONObject conto(String account, long lamport) {
        return new JSONObject().put("account", account).put("nativeBalanceChange", lamport).put("tokenBalanceChanges", new JSONArray());
    }

    private static JSONObject istr(String programma, String dati, String... account) {
        return new JSONObject().put("programId", programma).put("data", dati)
                .put("accounts", new JSONArray(Arrays.asList(account))).put("innerInstructions", new JSONArray());
    }

    private static String[] riga(String wallet, String affitti) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[3] = wallet + " (SOL)";
        if (!affitti.isEmpty()) {
            Map<String, String> m = new LinkedHashMap<>();
            m.put(AffittoContiToken.CHIAVE, affitti);
            Derivati.ImpostaDati(v, m);
        }
        return v;
    }

    private static String indirizzo(int seme) {
        byte[] b = new byte[32];
        Arrays.fill(b, (byte) seme);
        b[0] = (byte) (0x80 | seme);
        return base58(b);
    }

    private static String base58(byte[] b) {
        String alfabeto = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz";
        StringBuilder s = new StringBuilder();
        BigInteger v = new BigInteger(1, b);
        BigInteger base = BigInteger.valueOf(58);
        while (v.signum() > 0) {
            BigInteger[] qr = v.divideAndRemainder(base);
            s.append(alfabeto.charAt(qr[1].intValue()));
            v = qr[0];
        }
        for (int i = 0; i < b.length && b[i] == 0; i++) s.append('1');
        return s.reverse().toString();
    }
}
