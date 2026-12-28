package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Statement;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit test delle primitive di saldo di {@link Calcoli_RW_Fiat} (fase F1 della parte FIAT del
 * quadro W/RW). Movimenti costruiti a mano in {@code Principale.MappaCryptoWallet}, associazione
 * wallet→gruppo in {@code WALLETGRUPPO} : nessun accesso a rete o cache prezzi.
 *
 * <p>Ciò che i test fissano :
 * <ul>
 *   <li>la direzione della gamba FIAT dipende dalla <b>posizione</b> (uscita {@code v[8..10]} /
 *       entrata {@code v[11..13]}) e non dal segno memorizzato nella quantità ;</li>
 *   <li>il saldo è per <b>valuta</b> ; i trasferimenti interni ({@code TI}) non incidono ;</li>
 *   <li>un giroconto fra gruppi diversi è assorbito dalla somma per gruppo, senza logica dedicata ;</li>
 *   <li>{@code inclusivo} distingue il saldo a fine giornata dal "residuo" di inizio giornata ;</li>
 *   <li>{@link Calcoli_RW_Fiat#gambeFiatGiorno} elenca le gambe di una giornata in ordine di ID.</li>
 * </ul>
 */
class Calcoli_RW_FiatTest {

    @TempDir
    static Path tempDir;

    private static int progressivo = 0;

    @BeforeAll
    static void apreDatabaseTemporaneo() {
        VarStatiche.setWorkingDirectory(tempDir.toString() + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase(),
                "Impossibile creare il database H2 temporaneo per i test");
    }

    @AfterAll
    static void chiudeDatabase() throws Exception {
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
            st.execute("DELETE FROM GRUPPO_PERIODO_RW");
        }
        // Regime della liquidità : riparto sempre dal default (IVAFE ordinaria liquidata), così i
        // test misurano il comportamento reale del programma e non una configurazione di comodo.
        DatabaseH2.Pers_Opzioni_Scrivi(Calcoli_RW_Fiat.OPZIONE_LIQUIDITA_SOLO_MONITORAGGIO,
                Calcoli_RW_Fiat.LIQUIDITA_SOLO_MONITORAGGIO_DEFAULT);
        DatabaseH2.Pers_Opzioni_Scrivi(Calcoli_RW_Fiat.OPZIONE_VALORE_FINALE_MAX_MEDIA,
                Calcoli_RW_Fiat.VALORE_FINALE_MAX_MEDIA_DEFAULT);
        opzioniTaglio(Calcoli_RW_Fiat.SPEZZA_DEFAULT, Calcoli_RW_Fiat.SOGLIA_TAGLIO_DEFAULT,
                Calcoli_RW_Fiat.SPEZZA_DEFAULT, Calcoli_RW_Fiat.SOGLIA_TAGLIO_DEFAULT);
        progressivo = 0;
        // Il Fiat Wallet Crypto.com e' un file nella working directory : va azzerato fra un test e
        // l'altro, altrimenti le gambe di un test le vede anche il successivo.
        java.nio.file.Files.deleteIfExists(java.nio.file.Path.of(VarStatiche.getFile_CDCFiatWallet()));
        // Stesso motivo per il file dei dati del tab : ci sta il saldo di apertura del Fiat Wallet.
        java.nio.file.Files.deleteIfExists(java.nio.file.Path.of(VarStatiche.getFile_CDCDatiDB()));
        VarCondivise.CDC_FiatWallet_MappaTipiMovimenti.clear();
    }

    /**
     * Scrive il CSV del Fiat Wallet Crypto.com nella working directory dei test.
     * Formato reale del file : {@code data,descrizione,valuta,importo,valutaTo,importoTo,valutaNat,
     * importoNat,usd,tipo} e una virgola finale.
     */
    private static void fiatWallet(String... righe) throws Exception {
        StringBuilder sb = new StringBuilder();
        for (String r : righe) {
            sb.append(r).append("\n");
        }
        java.nio.file.Files.writeString(
                java.nio.file.Path.of(VarStatiche.getFile_CDCFiatWallet()), sb.toString());
    }

    /** Una riga del Fiat Wallet in euro. */
    private static String rigaFW(String istante, String descrizione, String importo, String tipo) {
        return istante + "," + descrizione + ",EUR," + importo + ",EUR," + importo
                + ",EUR," + importo + ",0," + tipo + ",";
    }

    /** riga GUI di GRUPPO_PERIODO_RW, tipo FIAT, senza dati fiscali. */
    private static String[] periodoFiat(String prog, String di, String df,
            String valIni, String valFin, String modIni, String modFin) {
        return periodoFiat(prog, di, df, valIni, valFin, modIni, modFin, "");
    }

    /** riga GUI completa di GRUPPO_PERIODO_RW, tipo FIAT, con lo Stato estero del periodo. */
    private static String[] periodoFiat(String prog, String di, String df,
            String valIni, String valFin, String modIni, String modFin, String statoEstero) {
        String[] r = new String[Principale_GruppiWalletRW.COLONNE_PERIODO];
        java.util.Arrays.fill(r, "");
        r[Principale_GruppiWalletRW.COL_TIPO] = "FIAT";
        r[Principale_GruppiWalletRW.COL_PROGRESSIVO] = prog;
        r[Principale_GruppiWalletRW.COL_DATA_INIZIO] = di;
        r[Principale_GruppiWalletRW.COL_DATA_FINE] = df;
        r[Principale_GruppiWalletRW.COL_VAL_INIZIALE] = valIni;
        r[Principale_GruppiWalletRW.COL_VAL_FINALE] = valFin;
        r[Principale_GruppiWalletRW.COL_MOD_INIZIALE] = modIni;
        r[Principale_GruppiWalletRW.COL_MOD_FINALE] = modFin;
        r[Principale_GruppiWalletRW.COL_STATO_ESTERO] = statoEstero;
        return r;
    }

    private static String iv(List<String[]> intervalli, int riga, int col) {
        return intervalli.get(riga)[col];
    }

    // ------------------------------------------------------------------
    // costruzione movimenti
    // ------------------------------------------------------------------

    /**
     * Crea un movimento e lo registra in {@code MappaCryptoWallet}.
     *
     * @param data   "yyyy-MM-dd HH:mm" (determina anche l'ordine di elaborazione)
     * @param cat    ultimo segmento dell'ID = categoria fiscale (DF, PF, SF, AC, VC, TI...)
     * @param wallet valore di {@code v[3]} (mappato a un gruppo via WALLETGRUPPO)
     */
    private static String[] mov(String data, String cat, String wallet,
            String monU, String tipoU, String qtaU,
            String monE, String tipoE, String qtaE) {
        String prefisso = data.replace("-", "").replace(":", "").replace(" ", "");
        String id = prefisso + "_TEST_" + String.format("%03d", ++progressivo) + "_001_" + cat;
        String[] m = new String[Importazioni.ColonneTabella];
        Arrays.fill(m, "");
        m[0] = id;
        m[1] = data;
        m[3] = wallet;
        m[8] = monU;  m[9] = tipoU;  m[10] = qtaU;
        m[11] = monE; m[12] = tipoE; m[13] = qtaE;
        m[15] = "0";
        Principale.MappaCryptoWallet.put(id, m);
        return m;
    }

    private static String saldo(Map<String, BigDecimal> saldi, String valuta) {
        BigDecimal b = saldi.get(valuta);
        return b == null ? null : b.stripTrailingZeros().toPlainString();
    }

    // ------------------------------------------------------------------
    // saldo per valuta
    // ------------------------------------------------------------------

    @Test
    void depositoEPrelievoEuro_saldoNetto() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        mov("2024-02-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "1000");
        mov("2024-05-01 10:00", "PF", "Kraken", "EUR", "FIAT", "300", "", "", "");

        Map<String, BigDecimal> s = Calcoli_RW_Fiat.saldiFiatPerValuta("Wallet 01", "2024-12-31", true);
        assertEquals("700", saldo(s, "EUR"));
    }

    @Test
    void direzioneDaPosizioneNonDalSegnoDellaQuantita() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        // stesso prelievo di 300 EUR, una volta con quantità "300" e una con "-300"
        mov("2024-02-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "1000");
        mov("2024-03-01 10:00", "PF", "Kraken", "EUR", "FIAT", "300", "", "", "");
        Map<String, BigDecimal> conPositivo = Calcoli_RW_Fiat.saldiFiatPerValuta("Wallet 01", "2024-12-31", true);

        Principale.MappaCryptoWallet.clear();
        DatabaseH2.Mappa_Wallet_Gruppo.clear();
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        mov("2024-02-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "1000");
        mov("2024-03-01 10:00", "PF", "Kraken", "EUR", "FIAT", "-300", "", "", "");
        Map<String, BigDecimal> conNegativo = Calcoli_RW_Fiat.saldiFiatPerValuta("Wallet 01", "2024-12-31", true);

        assertEquals("700", saldo(conPositivo, "EUR"));
        assertEquals("700", saldo(conNegativo, "EUR"));
    }

    @Test
    void gambeFiatDiAcquistoEVendita() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Binance", "Wallet 02");
        // spendo 1000 EUR per comprare 0,02 BTC, poi vendo 0,02 BTC per 1500 EUR
        mov("2024-01-10 09:00", "AC", "Binance", "EUR", "FIAT", "1000", "BTC", "Crypto", "0.02");
        mov("2024-09-10 09:00", "VC", "Binance", "BTC", "Crypto", "0.02", "EUR", "FIAT", "1500");

        Map<String, BigDecimal> s = Calcoli_RW_Fiat.saldiFiatPerValuta("Wallet 02", "2024-12-31", true);
        assertEquals("500", saldo(s, "EUR"));
    }

    @Test
    void multivaluta_saldiSeparatiPerValuta() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Bitstamp", "Wallet 03");
        mov("2024-02-01 10:00", "DF", "Bitstamp", "", "", "", "EUR", "FIAT", "1000");
        mov("2024-02-02 10:00", "DF", "Bitstamp", "", "", "", "USD", "FIAT", "500");
        mov("2024-06-01 10:00", "SF", "Bitstamp", "EUR", "FIAT", "200", "USD", "FIAT", "210");

        Map<String, BigDecimal> s = Calcoli_RW_Fiat.saldiFiatPerValuta("Wallet 03", "2024-12-31", true);
        assertEquals("800", saldo(s, "EUR"));
        assertEquals("710", saldo(s, "USD"));
    }

    @Test
    void inclusivoDistingueFineGiornoDaResiduoInizioGiorno() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        mov("2024-03-10 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "1000");
        mov("2024-03-15 10:00", "PF", "Kraken", "EUR", "FIAT", "400", "", "", "");

        Map<String, BigDecimal> residuo = Calcoli_RW_Fiat.saldiFiatPerValuta("Wallet 01", "2024-03-15", false);
        Map<String, BigDecimal> fineGiorno = Calcoli_RW_Fiat.saldiFiatPerValuta("Wallet 01", "2024-03-15", true);

        assertEquals("1000", saldo(residuo, "EUR"));   // il prelievo del 15 non è ancora contato
        assertEquals("600", saldo(fineGiorno, "EUR")); // contato
    }

    @Test
    void trasferimentoInternoNonIncideSulSaldo() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        mov("2024-02-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "1000");
        // un TI con una gamba FIAT non deve spostare il saldo del gruppo
        mov("2024-03-01 10:00", "TI", "Kraken", "EUR", "FIAT", "1000", "", "", "");

        Map<String, BigDecimal> s = Calcoli_RW_Fiat.saldiFiatPerValuta("Wallet 01", "2024-12-31", true);
        assertEquals("1000", saldo(s, "EUR"));
    }

    @Test
    void girocontoTraGruppiDiversiAssorbitoDallaSommaPerGruppo() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        DatabaseH2.Pers_GruppoWallet_Scrivi("Bitpanda", "Wallet 05");
        mov("2024-02-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "1000");
        // giroconto: esce da Kraken, entra su Bitpanda (due movimenti, gruppi diversi)
        mov("2024-06-01 10:00", "PF", "Kraken", "EUR", "FIAT", "500", "", "", "");
        mov("2024-06-01 10:05", "DF", "Bitpanda", "", "", "", "EUR", "FIAT", "500");

        assertEquals("500", saldo(Calcoli_RW_Fiat.saldiFiatPerValuta("Wallet 01", "2024-12-31", true), "EUR"));
        assertEquals("500", saldo(Calcoli_RW_Fiat.saldiFiatPerValuta("Wallet 05", "2024-12-31", true), "EUR"));
    }

    @Test
    void valuteConSaldoZeroNonCompaiono() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        mov("2024-02-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "100");
        mov("2024-03-01 10:00", "PF", "Kraken", "EUR", "FIAT", "100", "", "", "");

        Map<String, BigDecimal> s = Calcoli_RW_Fiat.saldiFiatPerValuta("Wallet 01", "2024-12-31", true);
        assertTrue(s.isEmpty(), "una valuta con saldo netto zero non deve comparire: " + s);
    }

    @Test
    void gruppoSenzaMovimentiFiat_saldoVuoto() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Binance", "Wallet 02");
        mov("2024-01-10 09:00", "SC", "Binance", "ETH", "Crypto", "1", "BTC", "Crypto", "0.05");

        assertTrue(Calcoli_RW_Fiat.saldiFiatPerValuta("Wallet 02", "2024-12-31", true).isEmpty());
        assertFalse(Calcoli_RW_Fiat.haMovimentiFiat("Wallet 02"));
    }

    // ------------------------------------------------------------------
    // gambe FIAT della giornata
    // ------------------------------------------------------------------

    @Test
    void gambeFiatGiorno_ordinatePerIdConUnaVocePerGamba() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Bitstamp", "Wallet 03");
        mov("2024-07-01 08:00", "DF", "Bitstamp", "", "", "", "EUR", "FIAT", "1000");
        mov("2024-07-01 12:00", "SF", "Bitstamp", "EUR", "FIAT", "200", "USD", "FIAT", "210");
        mov("2024-07-01 18:00", "PF", "Bitstamp", "EUR", "FIAT", "100", "", "", "");
        mov("2024-07-02 09:00", "DF", "Bitstamp", "", "", "", "EUR", "FIAT", "50"); // altro giorno

        List<String[]> gambe = Calcoli_RW_Fiat.gambeFiatGiorno("Wallet 03", "2024-07-01");

        assertEquals(4, gambe.size(), "DF(1) + SF(2) + PF(1)");
        assertEquals("EUR", gambe.get(0)[1]);
        assertEquals("1000", new BigDecimal(gambe.get(0)[2]).toPlainString());   // apporto DF
        assertEquals("-200", new BigDecimal(gambe.get(1)[2]).toPlainString());   // uscita EUR dello swap
        assertEquals("USD", gambe.get(2)[1]);
        assertEquals("210", new BigDecimal(gambe.get(2)[2]).toPlainString());    // apporto USD dello swap
        assertEquals("-100", new BigDecimal(gambe.get(3)[2]).toPlainString());   // uscita PF
    }

    @Test
    void gambeFiatGiorno_trasferimentoInternoEscluso() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        mov("2024-07-01 08:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "1000");
        mov("2024-07-01 09:00", "TI", "Kraken", "EUR", "FIAT", "1000", "", "", "");

        List<String[]> gambe = Calcoli_RW_Fiat.gambeFiatGiorno("Wallet 01", "2024-07-01");
        assertEquals(1, gambe.size());
        assertEquals("1000", new BigDecimal(gambe.get(0)[2]).toPlainString());
    }

    @Test
    void haMovimentiFiat_veroSeEsisteUnaGambaFiat() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        mov("2024-02-01 10:00", "AC", "Kraken", "EUR", "FIAT", "100", "BTC", "Crypto", "0.002");
        assertTrue(Calcoli_RW_Fiat.haMovimentiFiat("Wallet 01"));
    }

    // ------------------------------------------------------------------
    // intervalliFiat
    // ------------------------------------------------------------------

    @Test
    void intervalliFiat_nessunTaglio_unSoloTrattoSullAnno() {
        List<String[]> iv = Calcoli_RW_Fiat.intervalliFiat("Wallet 01", "2024");
        assertEquals(1, iv.size());
        assertEquals("2024-01-01", iv(iv, 0, Calcoli_RW_Fiat.IV_DATA_INIZIO));
        assertEquals("2024-12-31", iv(iv, 0, Calcoli_RW_Fiat.IV_DATA_FINE));
        assertEquals("", iv(iv, 0, Calcoli_RW_Fiat.IV_STATO));
        assertEquals("", iv(iv, 0, Calcoli_RW_Fiat.IV_MOD_INIZIALE));
    }

    @Test
    void intervalliFiat_unicoPeriodoSenzaDate_statoFissoTuttoLAnno() {
        Principale_GruppiWalletRW.salvaPeriodi("Wallet 01", Arrays.<String[]>asList(
                periodoFiat("1", "", "", "", "", "", "", "092")));
        List<String[]> iv = Calcoli_RW_Fiat.intervalliFiat("Wallet 01", "2024");
        assertEquals(1, iv.size());
        assertEquals("092", iv(iv, 0, Calcoli_RW_Fiat.IV_STATO));
    }

    @Test
    void intervalliFiat_cambioStatoEstero_spezzaInDueConLoStatoGiusto() {
        // la coppia che nasce da un cambio di Stato estero : una riga chiusa il giorno prima e una
        // aperta da lì in avanti. La prima non ha data di inizio -> parte dal primo movimento.
        Principale_GruppiWalletRW.salvaPeriodi("Wallet 01", Arrays.<String[]>asList(
                periodoFiat("1", "", "2024-05-31", "", "", "", "", "040"),
                periodoFiat("2", "2024-06-01", "", "", "", "", "", "092")));

        List<String[]> iv = Calcoli_RW_Fiat.intervalliFiat("Wallet 01", "2024");
        assertEquals(2, iv.size());
        assertEquals("2024-01-01", iv(iv, 0, Calcoli_RW_Fiat.IV_DATA_INIZIO));
        assertEquals("2024-05-31", iv(iv, 0, Calcoli_RW_Fiat.IV_DATA_FINE));
        assertEquals("040", iv(iv, 0, Calcoli_RW_Fiat.IV_STATO));
        assertEquals("2024-06-01", iv(iv, 1, Calcoli_RW_Fiat.IV_DATA_INIZIO));
        assertEquals("2024-12-31", iv(iv, 1, Calcoli_RW_Fiat.IV_DATA_FINE));
        assertEquals("092", iv(iv, 1, Calcoli_RW_Fiat.IV_STATO));
        // i due periodi non hanno modalità impostate
        assertEquals("", iv(iv, 0, Calcoli_RW_Fiat.IV_MOD_FINALE));
        assertEquals("", iv(iv, 1, Calcoli_RW_Fiat.IV_MOD_INIZIALE));
    }

    @Test
    void intervalliFiat_secondoPeriodoSenzaDate_partOndaFineDelPrecedentePiuUno() {
        // riga 2 senza NESSUNA data : l'inizio si deduce dalla fine della riga 1 (+1 giorno)
        Principale_GruppiWalletRW.salvaPeriodi("Wallet 01", Arrays.<String[]>asList(
                periodoFiat("1", "", "2024-05-31", "", "", "", "", "040"),
                periodoFiat("2", "", "", "", "", "", "", "092")));

        List<String[]> iv = Calcoli_RW_Fiat.intervalliFiat("Wallet 01", "2024");
        assertEquals(2, iv.size());
        assertEquals("2024-05-31", iv(iv, 0, Calcoli_RW_Fiat.IV_DATA_FINE));
        assertEquals("040", iv(iv, 0, Calcoli_RW_Fiat.IV_STATO));
        assertEquals("2024-06-01", iv(iv, 1, Calcoli_RW_Fiat.IV_DATA_INIZIO));
        assertEquals("092", iv(iv, 1, Calcoli_RW_Fiat.IV_STATO));
    }

    @Test
    void intervalliFiat_periodoFiatManuale_portaModalitaEValoriSoloAiSuoiBordi() {
        Principale_GruppiWalletRW.salvaPeriodi("Wallet 06", Arrays.<String[]>asList(
                periodoFiat("1", "2024-01-01", "2024-06-30", "1500.00", "0.00",
                        Principale_GruppiWalletRW.MOD_INIZIALE_PRIMO_APPORTO,
                        Principale_GruppiWalletRW.MOD_FINALE_ULTIMA_USCITA)));

        List<String[]> iv = Calcoli_RW_Fiat.intervalliFiat("Wallet 06", "2024");
        assertEquals(2, iv.size());
        // tratto 1 : inizio == DataInizio del periodo, fine == DataFine del periodo -> confini utente
        assertEquals("2024-06-30", iv(iv, 0, Calcoli_RW_Fiat.IV_DATA_FINE));
        assertEquals(Principale_GruppiWalletRW.MOD_INIZIALE_PRIMO_APPORTO, iv(iv, 0, Calcoli_RW_Fiat.IV_MOD_INIZIALE));
        assertEquals("1500.00", iv(iv, 0, Calcoli_RW_Fiat.IV_VAL_INIZIALE_MAN));
        assertEquals(Principale_GruppiWalletRW.MOD_FINALE_ULTIMA_USCITA, iv(iv, 0, Calcoli_RW_Fiat.IV_MOD_FINALE));
        assertEquals("0.00", iv(iv, 0, Calcoli_RW_Fiat.IV_VAL_FINALE_MAN));
        // tratto 2 : resto dell'anno, nessun confine utente -> giacenza pura
        assertEquals("2024-07-01", iv(iv, 1, Calcoli_RW_Fiat.IV_DATA_INIZIO));
        assertEquals("", iv(iv, 1, Calcoli_RW_Fiat.IV_MOD_INIZIALE));
        assertEquals("", iv(iv, 1, Calcoli_RW_Fiat.IV_MOD_FINALE));
    }

    @Test
    void intervalliFiat_trattiScopertiFraDuePeriodi_senzaStatoESenzaModalita() {
        // buco volontario fra i due periodi (conto chiuso e riaperto) : il tratto in mezzo esiste
        // lo stesso — l'anno va comunque coperto — ma non ha né Stato né modalità.
        Principale_GruppiWalletRW.salvaPeriodi("Wallet 06", Arrays.<String[]>asList(
                periodoFiat("1", "2024-03-01", "2024-05-31", "", "",
                        Principale_GruppiWalletRW.MOD_INIZIALE_SOMMA_APPORTI,
                        Principale_GruppiWalletRW.MOD_FINALE_SOMMA_USCITE, "040"),
                periodoFiat("2", "2024-09-01", "", "", "", "", "", "092")));

        List<String[]> iv = Calcoli_RW_Fiat.intervalliFiat("Wallet 06", "2024");
        // tagli : 2024-03-01, 2024-06-01 (fine del primo + 1), 2024-09-01
        assertEquals(4, iv.size());
        assertEquals("", iv(iv, 0, Calcoli_RW_Fiat.IV_STATO), "prima del primo periodo : nessuno Stato");
        assertEquals("2024-03-01", iv(iv, 1, Calcoli_RW_Fiat.IV_DATA_INIZIO));
        assertEquals("040", iv(iv, 1, Calcoli_RW_Fiat.IV_STATO));
        assertEquals(Principale_GruppiWalletRW.MOD_INIZIALE_SOMMA_APPORTI, iv(iv, 1, Calcoli_RW_Fiat.IV_MOD_INIZIALE));
        assertEquals(Principale_GruppiWalletRW.MOD_FINALE_SOMMA_USCITE, iv(iv, 1, Calcoli_RW_Fiat.IV_MOD_FINALE));
        assertEquals("2024-06-01", iv(iv, 2, Calcoli_RW_Fiat.IV_DATA_INIZIO));
        assertEquals("", iv(iv, 2, Calcoli_RW_Fiat.IV_STATO), "tratto scoperto");
        assertEquals("", iv(iv, 2, Calcoli_RW_Fiat.IV_MOD_INIZIALE));
        assertEquals("2024-09-01", iv(iv, 3, Calcoli_RW_Fiat.IV_DATA_INIZIO));
        assertEquals("092", iv(iv, 3, Calcoli_RW_Fiat.IV_STATO));
    }

    @Test
    void intervalliFiat_periodoDateVuote_copreAnnoEPortaModalitaAgliEstremi() {
        Principale_GruppiWalletRW.salvaPeriodi("Wallet 06", Arrays.<String[]>asList(
                periodoFiat("1", "", "", "100.00", "",
                        Principale_GruppiWalletRW.MOD_INIZIALE_SOMMA_APPORTI,
                        Principale_GruppiWalletRW.MOD_FINALE_ULTIMA_USCITA)));

        List<String[]> iv = Calcoli_RW_Fiat.intervalliFiat("Wallet 06", "2024");
        assertEquals(1, iv.size());
        assertEquals(Principale_GruppiWalletRW.MOD_INIZIALE_SOMMA_APPORTI, iv(iv, 0, Calcoli_RW_Fiat.IV_MOD_INIZIALE));
        assertEquals("100.00", iv(iv, 0, Calcoli_RW_Fiat.IV_VAL_INIZIALE_MAN));
        assertEquals(Principale_GruppiWalletRW.MOD_FINALE_ULTIMA_USCITA, iv(iv, 0, Calcoli_RW_Fiat.IV_MOD_FINALE));
    }

    @Test
    void intervalliFiat_annoSuccessivoAlCambioStato_prendeLoStatoELeModalitaDelPeriodoInCorso() {
        // La coppia da cambio di Stato estero, guardata l'anno DOPO : nessun taglio cade nell'anno, un
        // solo tratto. Il periodo chiuso (inizio indefinito, primo nell'ordinamento) non deve portare
        // né il proprio Stato né la propria modalità iniziale a un anno in cui era già finito.
        Principale_GruppiWalletRW.salvaPeriodi("Wallet 06", Arrays.<String[]>asList(
                periodoFiat("1", "", "2024-05-31", "1500.00", "",
                        Principale_GruppiWalletRW.MOD_INIZIALE_SOMMA_APPORTI, "", "040"),
                periodoFiat("2", "2024-06-01", "", "", "", "", "", "092")));

        List<String[]> iv = Calcoli_RW_Fiat.intervalliFiat("Wallet 06", "2025");
        assertEquals(1, iv.size());
        assertEquals("092", iv(iv, 0, Calcoli_RW_Fiat.IV_STATO));
        assertEquals("", iv(iv, 0, Calcoli_RW_Fiat.IV_MOD_INIZIALE),
                "la modalità del periodo già chiuso non deve arrivare all'anno successivo");
        assertEquals("", iv(iv, 0, Calcoli_RW_Fiat.IV_VAL_INIZIALE_MAN),
                "il valore manuale del periodo già chiuso non deve arrivare all'anno successivo");
    }

    @Test
    void intervalliFiat_periodoFuoriDallAnno_ignorato() {
        Principale_GruppiWalletRW.salvaPeriodi("Wallet 06", Arrays.<String[]>asList(
                periodoFiat("1", "2023-01-01", "2023-12-31", "", "", "", "")));
        List<String[]> iv = Calcoli_RW_Fiat.intervalliFiat("Wallet 06", "2024");
        assertEquals(1, iv.size());
        assertEquals("2024-01-01", iv(iv, 0, Calcoli_RW_Fiat.IV_DATA_INIZIO));
        assertEquals("2024-12-31", iv(iv, 0, Calcoli_RW_Fiat.IV_DATA_FINE));
    }

    @Test
    void intervalliFiat_annoNonValido_listaVuota() {
        assertTrue(Calcoli_RW_Fiat.intervalliFiat("Wallet 01", "abcd").isEmpty());
        assertTrue(Calcoli_RW_Fiat.intervalliFiat("", "2024").isEmpty());
    }

    // ------------------------------------------------------------------
    // generaRighiFiat (F3)
    // ------------------------------------------------------------------

    /** Cambio di test: solo EUR (1:1), ogni altra valuta non convertibile. */
    private static final Calcoli_RW_Fiat.ControvaloreEUR SOLO_EUR =
            (valuta, importo, dataIso) -> "EUR".equalsIgnoreCase(valuta) ? importo : null;

    private static List<String[]> righiFiat(String gruppo) {
        List<String[]> l = Principale.Mappa_RW_ListeXGruppoWallet_Fiat.get(gruppo);
        return l == null ? java.util.Collections.emptyList() : l;
    }

    @Test
    void generaRighiFiat_saldoInteroAnno_unRigoConGiacenzaPuraAiDueEstremi() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        mov("2023-06-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "1000"); // residuo da anno prima
        mov("2024-09-01 10:00", "PF", "Kraken", "EUR", "FIAT", "400", "", "", "");

        Calcoli_RW_Fiat.generaRighiFiat("2024", SOLO_EUR);

        List<String[]> r = righiFiat("Wallet 01");
        assertEquals(1, r.size());
        assertEquals("1000", new BigDecimal(r.get(0)[5]).toPlainString());   // valore iniziale = residuo
        assertEquals("600", new BigDecimal(r.get(0)[10]).toPlainString());   // valore finale = 1000 - 400
        assertEquals("2024-01-01 00:00", r.get(0)[4]);
        assertEquals("2024-12-31 23:59", r.get(0)[9]);
        assertEquals("366", r.get(0)[11]);                                   // 2024 bisestile
        assertEquals(Calcoli_RW_Fiat.CAUSALE_PERIODO, r.get(0)[12]);
        // Col regime di default l'unico avviso e' quello dell'IVAFE liquidata : nessun errore.
        assertTrue(r.get(0)[15].contains("IVAFE"), r.get(0)[15]);
        assertFalse(r.get(0)[15].toLowerCase().contains("errore"), r.get(0)[15]);
        assertEquals("", r.get(0)[Calcoli_RW_Fiat.FIAT_COL_STATO_ESTERO]);
    }

    @Test
    void generaRighiFiat_aperturaInfraAnno_primoTrattoParteDalPrimoMovimento() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Binance", "Wallet 02");
        mov("2024-03-15 09:00", "DF", "Binance", "", "", "", "EUR", "FIAT", "1000");

        Calcoli_RW_Fiat.generaRighiFiat("2024", SOLO_EUR);

        List<String[]> r = righiFiat("Wallet 02");
        assertEquals(1, r.size());
        assertEquals("2024-03-15 00:00", r.get(0)[4]);
        assertEquals("1000", new BigDecimal(r.get(0)[5]).toPlainString());   // saldo a fine del primo giorno
        assertEquals("1000", new BigDecimal(r.get(0)[10]).toPlainString());
    }

    @Test
    void generaRighiFiat_cambioStatoEstero_dueRighiConStatoDiverso() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        Principale_GruppiWalletRW.salvaPeriodi("Wallet 01", Arrays.<String[]>asList(
                periodoFiat("1", "", "2024-05-31", "", "", "", "", "040"),
                periodoFiat("2", "2024-06-01", "", "", "", "", "", "092")));
        mov("2023-01-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "2000");

        Calcoli_RW_Fiat.generaRighiFiat("2024", SOLO_EUR);

        List<String[]> r = righiFiat("Wallet 01");
        assertEquals(2, r.size());
        assertEquals("2024-05-31 23:59", r.get(0)[9]);
        assertEquals("040", r.get(0)[Calcoli_RW_Fiat.FIAT_COL_STATO_ESTERO]);
        assertEquals("2024-06-01 00:00", r.get(1)[4]);
        assertEquals("092", r.get(1)[Calcoli_RW_Fiat.FIAT_COL_STATO_ESTERO]);
        assertEquals("2000", new BigDecimal(r.get(1)[10]).toPlainString());
    }

    @Test
    void generaRighiFiat_periodoInItalia_nessunRigo() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        Principale_GruppiWalletRW.salvaPeriodi("Wallet 01", Arrays.<String[]>asList(
                periodoFiat("1", "", "", "", "", "", "", StatiEsteri.CODICE_ITALIA)));
        mov("2023-01-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "3000");

        Calcoli_RW_Fiat.generaRighiFiat("2024", SOLO_EUR);

        assertTrue(righiFiat("Wallet 01").isEmpty(), "un conto in Italia non produce righi RW valuta");
    }

    @Test
    void generaRighiFiat_daEsteroAItalia_soloIlTrattoEstero() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        Principale_GruppiWalletRW.salvaPeriodi("Wallet 01", Arrays.<String[]>asList(
                periodoFiat("1", "", "2024-05-31", "", "", "", "", "040"),
                periodoFiat("2", "2024-06-01", "", "", "", "", "", StatiEsteri.CODICE_ITALIA)));
        mov("2023-01-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "2000");

        Calcoli_RW_Fiat.generaRighiFiat("2024", SOLO_EUR);

        List<String[]> r = righiFiat("Wallet 01");
        assertEquals(1, r.size(), "il tratto in Italia non produce rigo");
        assertEquals("040", r.get(0)[Calcoli_RW_Fiat.FIAT_COL_STATO_ESTERO]);
        assertEquals("2024-05-31 23:59", r.get(0)[9]);
    }

    @Test
    void generaRighiFiat_periodoManualeConValori_usaIValoriManuali() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 06");
        Principale_GruppiWalletRW.salvaPeriodi("Wallet 06", Arrays.<String[]>asList(
                periodoFiat("1", "2024-01-01", "2024-06-30", "1500.00", "0.00", "", "")));
        mov("2023-01-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "100");
        mov("2024-02-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "800");

        Calcoli_RW_Fiat.generaRighiFiat("2024", SOLO_EUR);

        List<String[]> r = righiFiat("Wallet 06");
        assertEquals(2, r.size());
        assertEquals("1500.00", r.get(0)[5]);                                // valore manuale iniziale
        assertEquals("0.00", r.get(0)[10]);                                  // valore manuale finale
        assertEquals("900", new BigDecimal(r.get(1)[5]).toPlainString());    // 2° tratto: giacenza pura 100+800
        assertEquals("900", new BigDecimal(r.get(1)[10]).toPlainString());
    }

    @Test
    void generaRighiFiat_modalitaPrimoApporto_residuoPiuIlPrimoApportoDelGiorno() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 06");
        Principale_GruppiWalletRW.salvaPeriodi("Wallet 06", Arrays.<String[]>asList(
                periodoFiat("1", "2024-04-01", "2024-12-31", "", "",
                        Principale_GruppiWalletRW.MOD_INIZIALE_PRIMO_APPORTO, "")));
        mov("2023-01-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "100"); // residuo
        mov("2024-04-01 08:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "50");
        mov("2024-04-01 09:00", "PF", "Kraken", "EUR", "FIAT", "20", "", "", "");
        mov("2024-04-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "30");

        Calcoli_RW_Fiat.generaRighiFiat("2024", SOLO_EUR);

        List<String[]> r = righiFiat("Wallet 06");
        assertEquals(2, r.size());
        // tratto 2: inizio 2024-04-01 = confine utente, modalità PRIMO_APPORTO -> residuo(100) + primo apporto(50)
        assertEquals("2024-04-01 00:00", r.get(1)[4]);
        assertEquals("150", new BigDecimal(r.get(1)[5]).toPlainString());
        // valore finale = giacenza pura al 31/12 = 100 + 50 - 20 + 30
        assertEquals("160", new BigDecimal(r.get(1)[10]).toPlainString());
    }

    @Test
    void generaRighiFiat_saldoNegativo_rigoConValoriAZeroEAvviso() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 07");
        mov("2024-02-01 10:00", "PF", "Kraken", "EUR", "FIAT", "500", "", "", ""); // nessun deposito prima

        Calcoli_RW_Fiat.generaRighiFiat("2024", SOLO_EUR);

        List<String[]> r = righiFiat("Wallet 07");
        assertEquals(1, r.size());
        assertEquals("0", new BigDecimal(r.get(0)[5]).toPlainString());
        assertEquals("0", new BigDecimal(r.get(0)[10]).toPlainString());
        assertTrue(r.get(0)[15].toLowerCase().contains("negativo"), r.get(0)[15]);
        assertFalse(r.get(0)[15].toLowerCase().contains("error"), "l'avviso non deve propagare ERRORI");
    }

    @Test
    void generaRighiFiat_saldoZeroAiDueEstremi_nessunRigo() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 08");
        // primo movimento nel 2023 -> nessuno spostamento dell'apertura, residuo al 1/1/2024 = 0
        mov("2023-01-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "100");
        mov("2023-06-01 10:00", "PF", "Kraken", "EUR", "FIAT", "100", "", "", "");
        // deposito e prelievo totale dentro il 2024 : > 0 nel mezzo ma 0 ai due estremi
        mov("2024-02-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "300");
        mov("2024-11-01 10:00", "PF", "Kraken", "EUR", "FIAT", "300", "", "", "");

        Calcoli_RW_Fiat.generaRighiFiat("2024", SOLO_EUR);
        assertTrue(righiFiat("Wallet 08").isEmpty());
    }

    @Test
    void generaRighiFiat_multivaluta_valoreEUREconvertitoENonConvertibileSegnalato() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Bitstamp", "Wallet 03");
        mov("2023-01-01 10:00", "DF", "Bitstamp", "", "", "", "EUR", "FIAT", "1000");
        mov("2023-01-02 10:00", "DF", "Bitstamp", "", "", "", "USD", "FIAT", "500");

        // cambio che converte USD a 0,90 EUR
        Calcoli_RW_Fiat.ControvaloreEUR eurEUsd = (valuta, importo, dataIso) ->
                "EUR".equalsIgnoreCase(valuta) ? importo
                : "USD".equalsIgnoreCase(valuta) ? importo.multiply(new BigDecimal("0.90")) : null;
        Calcoli_RW_Fiat.generaRighiFiat("2024", eurEUsd);
        assertEquals("1450.00", new BigDecimal(righiFiat("Wallet 03").get(0)[10]).toPlainString()); // 1000 + 500*0.9

        // con SOLO_EUR l'USD non è convertibile -> avviso, contributo zero
        Calcoli_RW_Fiat.generaRighiFiat("2024", SOLO_EUR);
        List<String[]> r = righiFiat("Wallet 03");
        assertEquals("1000", new BigDecimal(r.get(0)[10]).toPlainString());
        assertTrue(r.get(0)[15].toUpperCase().contains("USD"), r.get(0)[15]);
    }

    // ------------------------------------------------------------------
    // conto corrente estero (EContoCorrente = SI) : codice bene 1, IVAFE fissa
    // ------------------------------------------------------------------

    /** riga GUI FIAT con lo Stato estero e il flag "e' conto corrente" = SI. */
    private static String[] periodoFiatCC(String prog, String di, String df, String statoEstero) {
        String[] r = periodoFiat(prog, di, df, "", "", "", "", statoEstero);
        r[Principale_GruppiWalletRW.COL_E_CONTO_CORRENTE] = Principale_GruppiWalletRW.CONTO_CORRENTE_SI;
        return r;
    }

    @Test
    void generaRighiFiat_contoCorrente_annoInteroSopraSoglia_ivafeFissa3420() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        Principale_GruppiWalletRW.salvaPeriodi("Wallet 01", Arrays.<String[]>asList(
                periodoFiatCC("1", "", "", "092")));
        mov("2023-01-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "10000");

        Calcoli_RW_Fiat.generaRighiFiat("2025", SOLO_EUR);

        List<String[]> r = righiFiat("Wallet 01");
        assertEquals(1, r.size());
        assertEquals(Calcoli_RW_Fiat.FIAT_COLONNE, r.get(0).length);
        assertEquals(Calcoli_RW_Fiat.CODICE_BENE_CONTO_CORRENTE, r.get(0)[Calcoli_RW_Fiat.FIAT_COL_CODICE_BENE]);
        assertEquals("NO", r.get(0)[Calcoli_RW_Fiat.FIAT_COL_SOLO_MONITORAGGIO]);
        assertEquals("10000.00", r.get(0)[Calcoli_RW_Fiat.FIAT_COL_VALORE_MEDIO]);
        assertEquals("34.20", r.get(0)[Calcoli_RW_Fiat.FIAT_COL_IVAFE], "anno intero: 34,20 x 365/365");
        // il saldo finale reale resta in [10], indipendente dal valore medio
        assertEquals("10000", new BigDecimal(r.get(0)[10]).toPlainString());
    }

    @Test
    void generaRighiFiat_contoCorrente_annoBisestile_ivafeAncora3420() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        Principale_GruppiWalletRW.salvaPeriodi("Wallet 01", Arrays.<String[]>asList(
                periodoFiatCC("1", "", "", "092")));
        mov("2023-01-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "10000");

        Calcoli_RW_Fiat.generaRighiFiat("2024", SOLO_EUR); // 366 giorni

        List<String[]> r = righiFiat("Wallet 01");
        assertEquals("34.20", r.get(0)[Calcoli_RW_Fiat.FIAT_COL_IVAFE], "366/366 = 1, non 366/365");
        // la media invece divide per 365 anche nel bisestile (provv. 28/05/2015) : 366 x 10000 / 365
        assertEquals("10027.40", r.get(0)[Calcoli_RW_Fiat.FIAT_COL_VALORE_MEDIO]);
    }

    @Test
    void generaRighiFiat_contoCorrente_sottoSoglia5000_ivafeNonDovutaMaRigoPresente() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        Principale_GruppiWalletRW.salvaPeriodi("Wallet 01", Arrays.<String[]>asList(
                periodoFiatCC("1", "", "", "092")));
        mov("2023-01-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "3000");

        Calcoli_RW_Fiat.generaRighiFiat("2025", SOLO_EUR);

        List<String[]> r = righiFiat("Wallet 01");
        assertEquals(1, r.size(), "il rigo esce comunque per il monitoraggio");
        assertEquals("0.00", r.get(0)[Calcoli_RW_Fiat.FIAT_COL_IVAFE]);
        assertEquals("SI", r.get(0)[Calcoli_RW_Fiat.FIAT_COL_SOLO_MONITORAGGIO]);
        assertEquals(Calcoli_RW_Fiat.CODICE_BENE_CONTO_CORRENTE, r.get(0)[Calcoli_RW_Fiat.FIAT_COL_CODICE_BENE]);
        assertTrue(r.get(0)[15].toLowerCase().contains("soglia"), r.get(0)[15]);
    }

    @Test
    void generaRighiFiat_contoCorrente_infraAnno_mediaSempreSu365Giorni() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        // conto corrente da 01/07 in poi ; prima del 01/07 non è conto corrente (nessun periodo lo copre)
        Principale_GruppiWalletRW.salvaPeriodi("Wallet 01", Arrays.<String[]>asList(
                periodoFiat("1", "", "2025-06-30", "", "", "", "", "092"),
                periodoFiatCC("2", "2025-07-01", "", "092")));
        mov("2023-01-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "9000");

        Calcoli_RW_Fiat.generaRighiFiat("2025", SOLO_EUR);

        List<String[]> r = righiFiat("Wallet 01");
        // due tratti : solo il secondo è conto corrente
        assertEquals(2, r.size());
        String[] cc = r.get(1);
        assertEquals(Calcoli_RW_Fiat.CODICE_BENE_CONTO_CORRENTE, cc[Calcoli_RW_Fiat.FIAT_COL_CODICE_BENE]);
        // giacenza media annua (provv. 28/05/2015 punto 3.1) : 9000 x 184 giorni / 365, non / 184.
        // Sotto i 5.000 : IVAFE non dovuta anche se il saldo e' sempre stato 9.000.
        assertEquals("184", cc[11]);
        assertEquals("4536.99", cc[Calcoli_RW_Fiat.FIAT_COL_VALORE_MEDIO]);
        assertEquals("SI", cc[Calcoli_RW_Fiat.FIAT_COL_SOLO_MONITORAGGIO]);
        assertEquals("0.00", cc[Calcoli_RW_Fiat.FIAT_COL_IVAFE]);
        // il primo tratto (non conto corrente) resta codice bene 14, ma col regime di default
        // liquida l'IVAFE ordinaria : la scelta sulla liquidità non tocca i righi conto corrente.
        assertEquals("14", r.get(0)[Calcoli_RW_Fiat.FIAT_COL_CODICE_BENE]);
        assertEquals("NO", r.get(0)[Calcoli_RW_Fiat.FIAT_COL_SOLO_MONITORAGGIO]);
    }

    @Test
    void generaRighiFiat_contoCorrente_valoreMedioDistintoDalSaldoFinale() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        Principale_GruppiWalletRW.salvaPeriodi("Wallet 01", Arrays.<String[]>asList(
                periodoFiatCC("1", "", "", "092")));
        // 10.000 tutto l'anno, poi +10.000 il 31/12 : saldo finale 20.000, media ~10.000
        mov("2023-01-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "10000");
        mov("2025-12-31 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "10000");

        Calcoli_RW_Fiat.generaRighiFiat("2025", SOLO_EUR);

        String[] cc = righiFiat("Wallet 01").get(0);
        assertEquals("20000", new BigDecimal(cc[10]).toPlainString(), "[10] = saldo finale reale");
        BigDecimal media = new BigDecimal(cc[Calcoli_RW_Fiat.FIAT_COL_VALORE_MEDIO]);
        assertTrue(media.compareTo(new BigDecimal("10000")) >= 0 && media.compareTo(new BigDecimal("10100")) < 0,
                "valore medio ~10.000, non il saldo finale : " + media);
        assertEquals("20000.00", cc[Calcoli_RW_Fiat.FIAT_COL_VALORE_MASSIMO]);
    }

    @Test
    void generaRighiFiat_contoCorrente_apertoESvuotatoNellAnno_rigoComunquePresente() {
        // Stesso schema di generaRighiFiat_saldoZeroAiDueEstremi_nessunRigo, ma il periodo è
        // "e' conto corrente" = SI : per un vero conto corrente la misura è la giacenza MEDIA
        // sull'anno di vita, non i due estremi, quindi lo skip di punto 14 NON deve applicarsi.
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 09");
        Principale_GruppiWalletRW.salvaPeriodi("Wallet 09", Arrays.<String[]>asList(
                periodoFiatCC("1", "", "", "092")));
        // saldo netto zero portato nel 2025 (primo movimento nel 2023 : nessuno spostamento apertura)
        mov("2023-01-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "100");
        mov("2023-06-01 10:00", "PF", "Kraken", "EUR", "FIAT", "100", "", "", "");
        // conto alimentato e svuotato dentro il 2025 : 0 ai due estremi, 40.000 nel mezzo
        mov("2025-03-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "40000");
        mov("2025-11-01 10:00", "PF", "Kraken", "EUR", "FIAT", "40000", "", "", "");

        Calcoli_RW_Fiat.generaRighiFiat("2025", SOLO_EUR);

        List<String[]> r = righiFiat("Wallet 09");
        assertEquals(1, r.size(), "il conto corrente deve produrre il rigo anche con estremi a zero");
        assertEquals(Calcoli_RW_Fiat.CODICE_BENE_CONTO_CORRENTE, r.get(0)[Calcoli_RW_Fiat.FIAT_COL_CODICE_BENE]);
        assertEquals("0", new BigDecimal(r.get(0)[10]).toPlainString(), "[10] = saldo finale reale = 0");
        BigDecimal media = new BigDecimal(r.get(0)[Calcoli_RW_Fiat.FIAT_COL_VALORE_MEDIO]);
        assertTrue(media.compareTo(new BigDecimal("5000")) > 0 && media.compareTo(new BigDecimal("40000")) < 0,
                "valore medio sulla vita del conto, > 5.000 e < 40.000 : " + media);
        assertEquals("NO", r.get(0)[Calcoli_RW_Fiat.FIAT_COL_SOLO_MONITORAGGIO], "media > 5.000 : IVAFE dovuta");
        assertEquals("34.20", r.get(0)[Calcoli_RW_Fiat.FIAT_COL_IVAFE], "anno intero di detenzione");
        assertEquals("40000.00", r.get(0)[Calcoli_RW_Fiat.FIAT_COL_VALORE_MASSIMO]);
    }

    @Test
    void generaRighiFiat_opzioneDisattiva_mappaVuotaDaAggiornaRWFR() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        DatabaseH2.Pers_Opzioni_Scrivi("RW_Rilevanza", "D");
        mov("2024-02-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "1000");
        DatabaseH2.Pers_Opzioni_Scrivi("RW_FiatInRW", "NO");
        try {
            Calcoli_RW.AggiornaRWFR("2024");
            assertTrue(Principale.Mappa_RW_ListeXGruppoWallet_Fiat.isEmpty());

            DatabaseH2.Pers_Opzioni_Scrivi("RW_FiatInRW", "SI");
            Calcoli_RW.AggiornaRWFR("2024");
            assertFalse(Principale.Mappa_RW_ListeXGruppoWallet_Fiat.isEmpty(), "con l'opzione attiva il rigo FIAT c'è");
        } finally {
            DatabaseH2.Pers_Opzioni_Scrivi("RW_FiatInRW", "SI");
        }
    }

    // ------------------------------------------------------------------
    // IVAFE sulla liquidità in valuta (codice bene 14) e opzione utente
    // ------------------------------------------------------------------

    private static void regimeLiquidita(boolean soloMonitoraggio) {
        DatabaseH2.Pers_Opzioni_Scrivi(Calcoli_RW_Fiat.OPZIONE_LIQUIDITA_SOLO_MONITORAGGIO,
                soloMonitoraggio ? "SI" : "NO");
    }

    @Test
    void liquidita_regimeDiDefault_liquidaIvafeOrdinariaSulValoreFinale() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        mov("2023-01-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "10000");

        Calcoli_RW_Fiat.generaRighiFiat("2025", SOLO_EUR);

        String[] r = righiFiat("Wallet 01").get(0);
        assertEquals("14", r[Calcoli_RW_Fiat.FIAT_COL_CODICE_BENE]);
        // 10.000 x 0,20 % x 365/365 = 20,00
        assertEquals("20.00", r[Calcoli_RW_Fiat.FIAT_COL_IVAFE]);
        assertEquals("NO", r[Calcoli_RW_Fiat.FIAT_COL_SOLO_MONITORAGGIO]);
    }

    @Test
    void liquidita_opzioneSoloMonitoraggio_nessunaIvafeECasella16Barrata() {
        regimeLiquidita(true);
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        mov("2023-01-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "10000");

        Calcoli_RW_Fiat.generaRighiFiat("2025", SOLO_EUR);

        String[] r = righiFiat("Wallet 01").get(0);
        assertEquals("14", r[Calcoli_RW_Fiat.FIAT_COL_CODICE_BENE]);
        assertEquals("0.00", r[Calcoli_RW_Fiat.FIAT_COL_IVAFE]);
        assertEquals("SI", r[Calcoli_RW_Fiat.FIAT_COL_SOLO_MONITORAGGIO]);
        assertEquals("", r[15], "in solo monitoraggio non deve comparire l'avviso sull'IVAFE");
    }

    /** L'imposta è rapportata ai giorni del tratto, e il denominatore è la lunghezza reale dell'anno. */
    @Test
    void liquidita_ivafeProrataSuiGiorniDelTratto_annoBisestile() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Binance", "Wallet 02");
        mov("2024-07-01 10:00", "DF", "Binance", "", "", "", "EUR", "FIAT", "10000");

        Calcoli_RW_Fiat.generaRighiFiat("2024", SOLO_EUR);

        String[] r = righiFiat("Wallet 02").get(0);
        int gg = Integer.parseInt(r[11]);
        assertEquals(184, gg);                                    // 01/07 - 31/12
        BigDecimal atteso = new BigDecimal("10000").multiply(new BigDecimal("0.002"))
                .multiply(BigDecimal.valueOf(gg))
                .divide(BigDecimal.valueOf(366), 2, java.math.RoundingMode.HALF_UP);  // 2024 bisestile
        assertEquals(atteso.toPlainString(), r[Calcoli_RW_Fiat.FIAT_COL_IVAFE]);
    }

    /**
     * L'opzione non tocca i conti correnti : lì l'imposta è quella in misura fissa, e non è in
     * discussione. Anche col solo monitoraggio scelto per la liquidità, il conto corrente paga.
     */
    @Test
    void liquidita_soloMonitoraggio_nonTogliieIvafeAlContoCorrente() {
        regimeLiquidita(true);
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        Principale_GruppiWalletRW.salvaPeriodi("Wallet 01", Arrays.<String[]>asList(
                periodoFiatCC("1", "", "", "092")));
        mov("2023-01-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "9000");

        Calcoli_RW_Fiat.generaRighiFiat("2025", SOLO_EUR);

        String[] r = righiFiat("Wallet 01").get(0);
        assertEquals(Calcoli_RW_Fiat.CODICE_BENE_CONTO_CORRENTE, r[Calcoli_RW_Fiat.FIAT_COL_CODICE_BENE]);
        assertEquals("34.20", r[Calcoli_RW_Fiat.FIAT_COL_IVAFE]);
        assertEquals("NO", r[Calcoli_RW_Fiat.FIAT_COL_SOLO_MONITORAGGIO]);
    }

    /**
     * Un tratto conto corrente non deve mai portare l'avviso della liquidità : l'imposta la scrive
     * applicaContoCorrente(), e un avviso smentito subito dopo resterebbe in coda alla colonna 15.
     */
    @Test
    void contoCorrente_nessunAvvisoDiLiquiditaAncheColRegimeDiDefault() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        Principale_GruppiWalletRW.salvaPeriodi("Wallet 01", Arrays.<String[]>asList(
                periodoFiatCC("1", "", "", "092")));
        mov("2023-01-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "9000");

        Calcoli_RW_Fiat.generaRighiFiat("2025", SOLO_EUR);

        String[] r = righiFiat("Wallet 01").get(0);
        assertFalse(r[15].contains("liquidità"), r[15]);
        assertTrue(r[15].contains("conto corrente"), r[15]);
    }

    /** Saldo finale nullo : nessuna base imponibile, quindi nessuna imposta e casella 16 barrata. */
    @Test
    void liquidita_saldoFinaleNullo_nessunaIvafe() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        mov("2023-01-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "5000");
        mov("2025-06-30 10:00", "PF", "Kraken", "EUR", "FIAT", "5000", "", "", "");

        Calcoli_RW_Fiat.generaRighiFiat("2025", SOLO_EUR);

        String[] r = righiFiat("Wallet 01").get(0);
        assertEquals("0", new BigDecimal(r[10]).toPlainString());
        assertEquals("0.00", r[Calcoli_RW_Fiat.FIAT_COL_IVAFE]);
        assertEquals("SI", r[Calcoli_RW_Fiat.FIAT_COL_SOLO_MONITORAGGIO]);
    }


    // ------------------------------------------------------------------
    // Aliquota maggiorata (Stati a fiscalità privilegiata, art. 19 c. 20-bis)
    // ------------------------------------------------------------------

    /** Hong Kong (103) è nell'elenco del D.M. 4 maggio 1999 : dal 2024 l'aliquota è doppia. */
    @Test
    void liquidita_statoPrivilegiato_aliquotaRaddoppiataDal2024() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        Principale_GruppiWalletRW.salvaPeriodi("Wallet 01", Arrays.<String[]>asList(
                periodoFiat("1", "", "", "", "", "", "", "103")));
        mov("2023-01-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "10000");

        Calcoli_RW_Fiat.generaRighiFiat("2025", SOLO_EUR);

        String[] r = righiFiat("Wallet 01").get(0);
        assertEquals("103", r[Calcoli_RW_Fiat.FIAT_COL_STATO_ESTERO]);
        assertEquals("40.00", r[Calcoli_RW_Fiat.FIAT_COL_IVAFE]);   // 10.000 x 0,40 %
        assertTrue(r[15].contains("0,40 %"), r[15]);
        assertTrue(r[15].contains("colonna 21"), r[15]);
    }

    /** Prima del 2024 la maggiorazione non esiste : stesso Stato, aliquota ordinaria. */
    @Test
    void liquidita_statoPrivilegiato_primaDel2024AliquotaOrdinaria() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        Principale_GruppiWalletRW.salvaPeriodi("Wallet 01", Arrays.<String[]>asList(
                periodoFiat("1", "", "", "", "", "", "", "103")));
        mov("2022-01-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "10000");

        Calcoli_RW_Fiat.generaRighiFiat("2023", SOLO_EUR);

        String[] r = righiFiat("Wallet 01").get(0);
        assertEquals("20.00", r[Calcoli_RW_Fiat.FIAT_COL_IVAFE]);   // 10.000 x 0,20 %
        assertFalse(r[15].contains("colonna 21"), r[15]);
    }

    /** Uno Stato fuori elenco resta all'aliquota ordinaria anche dopo il 2024. */
    @Test
    void liquidita_statoNonPrivilegiato_aliquotaOrdinaria() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        Principale_GruppiWalletRW.salvaPeriodi("Wallet 01", Arrays.<String[]>asList(
                periodoFiat("1", "", "", "", "", "", "", "092")));   // LUSSEMBURGO
        mov("2023-01-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "10000");

        Calcoli_RW_Fiat.generaRighiFiat("2025", SOLO_EUR);

        assertEquals("20.00", righiFiat("Wallet 01").get(0)[Calcoli_RW_Fiat.FIAT_COL_IVAFE]);
    }

    /**
     * Uno Stato non indicato non fa scattare la maggiorazione : il rigo porta già l'avviso sullo
     * Stato mancante, e presumere la fiscalità privilegiata sarebbe peggio che non presumere nulla.
     */
    @Test
    void liquidita_statoEsteroMancante_aliquotaOrdinaria() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        mov("2023-01-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "10000");

        Calcoli_RW_Fiat.generaRighiFiat("2025", SOLO_EUR);

        String[] r = righiFiat("Wallet 01").get(0);
        assertEquals("", r[Calcoli_RW_Fiat.FIAT_COL_STATO_ESTERO]);
        assertEquals("20.00", r[Calcoli_RW_Fiat.FIAT_COL_IVAFE]);
    }

    /** Il comma 20-bis parla dei soli "prodotti finanziari" : il conto corrente resta a 34,20 fissi. */
    @Test
    void contoCorrente_inStatoPrivilegiato_restaAllaMisuraFissa() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        Principale_GruppiWalletRW.salvaPeriodi("Wallet 01", Arrays.<String[]>asList(
                periodoFiatCC("1", "", "", "103")));
        mov("2023-01-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "9000");

        Calcoli_RW_Fiat.generaRighiFiat("2025", SOLO_EUR);

        String[] r = righiFiat("Wallet 01").get(0);
        assertEquals(Calcoli_RW_Fiat.CODICE_BENE_CONTO_CORRENTE, r[Calcoli_RW_Fiat.FIAT_COL_CODICE_BENE]);
        assertEquals("34.20", r[Calcoli_RW_Fiat.FIAT_COL_IVAFE]);
    }

    @Test
    void aliquotaIvafe_sceltaPerAnnoEStato() {
        assertEquals(Calcoli_RW_Fiat.ALIQUOTA_IVAFE_PRIVILEGIATA, Calcoli_RW_Fiat.aliquotaIvafe(2024, "103"));
        assertEquals(Calcoli_RW_Fiat.ALIQUOTA_IVAFE_ORDINARIA,    Calcoli_RW_Fiat.aliquotaIvafe(2023, "103"));
        assertEquals(Calcoli_RW_Fiat.ALIQUOTA_IVAFE_ORDINARIA,    Calcoli_RW_Fiat.aliquotaIvafe(2025, "092"));
        assertEquals(Calcoli_RW_Fiat.ALIQUOTA_IVAFE_ORDINARIA,    Calcoli_RW_Fiat.aliquotaIvafe(2025, ""));
    }


    // ------------------------------------------------------------------
    // Crypto.com App : la parte FIAT viene dal Fiat Wallet, non dai movimenti crypto
    // ------------------------------------------------------------------

    @Test
    void fiatWalletCDC_ilSaldoVieneDalFiatWalletENonDaiMovimentiCrypto() throws Exception {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Crypto.com App", "Wallet 10");
        // Movimento crypto con gamba FIAT : per Crypto.com App NON deve essere contato.
        mov("2024-02-01 10:00", "DF", "Crypto.com App", "", "", "", "EUR", "FIAT", "9999");
        fiatWallet(rigaFW("2024-03-01 09:00:00", "EUR Deposit (via SEPA)", "1000.0", "viban_deposit"),
                rigaFW("2024-04-01 09:00:00", "Buy CRO", "400.0", "viban_purchase"));

        Map<String, BigDecimal> s = Calcoli_RW_Fiat.saldiFiatPerValuta("Wallet 10", "2024-12-31", true);
        assertEquals("600", saldo(s, "EUR"), "1000 in ingresso - 400 in uscita, i 9999 del movimento crypto non contano");
    }

    /** Scrive in {@code crypto.com.dati.db} il saldo di apertura del Fiat Wallet e la sua data. */
    private static void saldoApertura(String saldo, String data) throws Exception {
        java.nio.file.Files.writeString(java.nio.file.Path.of(VarStatiche.getFile_CDCDatiDB()),
                "CDC_FiatWallet_SaldoIniziale=" + saldo + "\n"
              + "CDC_FiatWallet_DataSaldoIniziale=" + data + "\n");
    }

    @Test
    void fiatWalletCDC_ilSaldoDiAperturaEntraNelSaldoFiat() throws Exception {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Crypto.com App", "Wallet 10");
        // Il CSV comincia dal primo movimento scaricato : i 500 euro gia' sul conto a quella data
        // stanno solo nel campo del tab, e senza di loro la giacenza RW e' piu' bassa di 500.
        saldoApertura("500", "2024-03-01");
        fiatWallet(rigaFW("2024-03-01 09:00:00", "EUR Deposit (via SEPA)", "1000.0", "viban_deposit"),
                rigaFW("2024-04-01 09:00:00", "Buy CRO", "400.0", "viban_purchase"));

        assertEquals("1100", saldo(Calcoli_RW_Fiat.saldiFiatPerValuta("Wallet 10", "2024-12-31", true), "EUR"),
                "500 di apertura + 1000 in ingresso - 400 in uscita");
    }

    @Test
    void fiatWalletCDC_saldoDiAperturaContaGiaDalPrimoGiorno() throws Exception {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Crypto.com App", "Wallet 10");
        saldoApertura("500", "2024-03-01");
        fiatWallet(rigaFW("2024-03-01 09:00:00", "EUR Deposit (via SEPA)", "1000.0", "viban_deposit"));
        // A fine del primo giorno ci sono apertura + deposito : la gamba sintetica porta l'orario
        // 000000, quindi si ordina prima del movimento dello stesso giorno.
        assertEquals("1500", saldo(Calcoli_RW_Fiat.saldiFiatPerValuta("Wallet 10", "2024-03-01", true), "EUR"));
    }

    @Test
    void fiatWalletCDC_saldoDiAperturaZeroOAssenteNonCambiaNulla() throws Exception {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Crypto.com App", "Wallet 10");
        saldoApertura("0", "2024-03-01");
        fiatWallet(rigaFW("2024-03-01 09:00:00", "EUR Deposit (via SEPA)", "1000.0", "viban_deposit"));
        assertEquals("1000", saldo(Calcoli_RW_Fiat.saldiFiatPerValuta("Wallet 10", "2024-12-31", true), "EUR"),
                "un saldo di apertura a zero non deve aggiungere una gamba");
    }

    @Test
    void fiatWalletCDC_gambaFiatDelMovimentoCryptoNonRaddoppiaIlSaldo() throws Exception {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Crypto.com App", "Wallet 10");
        // Stesso importo su entrambe le sorgenti : se non fosse escluso il movimento crypto,
        // il saldo verrebbe 2000 invece di 1000.
        mov("2024-03-01 09:00", "DF", "Crypto.com App", "", "", "", "EUR", "FIAT", "1000");
        fiatWallet(rigaFW("2024-03-01 09:00:00", "EUR Deposit (via SEPA)", "1000.0", "viban_deposit"));

        assertEquals("1000", saldo(Calcoli_RW_Fiat.saldiFiatPerValuta("Wallet 10", "2024-12-31", true), "EUR"));
    }

    @Test
    void fiatWalletCDC_esclusionePerNomeExchangeNonPerGruppo() throws Exception {
        // Crypto.com App raggruppato insieme a un altro exchange : le gambe FIAT dell'altro
        // exchange devono restare, altrimenti l'esclusione per gruppo le cancellerebbe.
        DatabaseH2.Pers_GruppoWallet_Scrivi("Crypto.com App", "Wallet 10");
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 10");
        mov("2024-02-01 10:00", "DF", "Crypto.com App", "", "", "", "EUR", "FIAT", "9999"); // scartato
        mov("2024-02-02 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "500");          // resta
        fiatWallet(rigaFW("2024-03-01 09:00:00", "EUR Deposit (via SEPA)", "1000.0", "viban_deposit"));

        assertEquals("1500", saldo(Calcoli_RW_Fiat.saldiFiatPerValuta("Wallet 10", "2024-12-31", true), "EUR"));
    }

    @Test
    void fiatWalletCDC_ilSegnoVieneDalTipoMovimentoNonDallImporto() throws Exception {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Crypto.com App", "Wallet 10");
        // Il file porta l'importo col segno meno : l'importatore lo rende positivo e il segno
        // arriva solo dal tipo movimento (viban_withdrawal = uscita).
        fiatWallet(rigaFW("2024-03-01 09:00:00", "EUR Deposit (via SEPA)", "1000.0", "viban_deposit"),
                rigaFW("2024-04-01 09:00:00", "Withdrawal", "-250.0", "viban_withdrawal"));

        assertEquals("750", saldo(Calcoli_RW_Fiat.saldiFiatPerValuta("Wallet 10", "2024-12-31", true), "EUR"));
    }

    @Test
    void fiatWalletCDC_tipoSconosciutoScartatoESegnalato() throws Exception {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Crypto.com App", "Wallet 10");
        fiatWallet(rigaFW("2024-03-01 09:00:00", "EUR Deposit (via SEPA)", "1000.0", "viban_deposit"),
                rigaFW("2024-04-01 09:00:00", "Boh", "700.0", "tipo_mai_visto"));

        assertEquals("1000", saldo(Calcoli_RW_Fiat.saldiFiatPerValuta("Wallet 10", "2024-12-31", true), "EUR"));

        Calcoli_RW_Fiat.generaRighiFiat("2024", SOLO_EUR);
        List<String[]> r = righiFiat("Wallet 10");
        assertEquals(1, r.size());
        assertTrue(r.get(0)[15].contains("tipo sconosciuto"), r.get(0)[15]);
    }

    @Test
    void fiatWalletCDC_movimentoNonInEuroScartatoESegnalato() throws Exception {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Crypto.com App", "Wallet 10");
        fiatWallet(rigaFW("2024-03-01 09:00:00", "EUR Deposit (via SEPA)", "1000.0", "viban_deposit"),
                "2024-04-01 09:00:00,GBP Deposit,GBP,300.0,GBP,300.0,GBP,300.0,0,viban_deposit,");

        assertEquals("1000", saldo(Calcoli_RW_Fiat.saldiFiatPerValuta("Wallet 10", "2024-12-31", true), "EUR"));

        Calcoli_RW_Fiat.generaRighiFiat("2024", SOLO_EUR);
        List<String[]> r = righiFiat("Wallet 10");
        assertEquals(1, r.size());
        assertTrue(r.get(0)[15].contains("non in euro"), r.get(0)[15]);
    }

    @Test
    void fiatWalletCDC_righeLockEUnlockIgnorate() throws Exception {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Crypto.com App", "Wallet 10");
        fiatWallet(rigaFW("2024-03-01 09:00:00", "EUR Deposit (via SEPA)", "1000.0", "viban_deposit"),
                rigaFW("2024-03-02 09:00:00", "Lock", "500.0", "trading.limit_order.fiat_wallet.purchase_lock"),
                rigaFW("2024-03-02 09:00:01", "Unlock", "500.0", "trading.limit_order.fiat_wallet.purchase_unlock"));

        assertEquals("1000", saldo(Calcoli_RW_Fiat.saldiFiatPerValuta("Wallet 10", "2024-12-31", true), "EUR"));
        Calcoli_RW_Fiat.generaRighiFiat("2024", SOLO_EUR);
        assertFalse(righiFiat("Wallet 10").get(0)[15].contains("sconosciuto"), "lock/unlock non sono errori");
    }

    @Test
    void fiatWalletCDC_gambeInOrdineCronologicoDentroLaGiornata() throws Exception {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Crypto.com App", "Wallet 10");
        // Le descrizioni sono in ordine alfabetico inverso rispetto all'ora : l'ordine delle gambe
        // deve venire dall'istante (l'id le porta), non dalla chiave del Fiat Wallet.
        fiatWallet(rigaFW("2024-03-01 08:00:00", "Zeta deposito", "100.0", "viban_deposit"),
                rigaFW("2024-03-01 09:00:00", "Alfa deposito", "200.0", "viban_deposit"));

        List<String[]> gambe = Calcoli_RW_Fiat.gambeFiatGiorno("Wallet 10", "2024-03-01");
        assertEquals(2, gambe.size());
        assertEquals("100", new BigDecimal(gambe.get(0)[2]).stripTrailingZeros().toPlainString());
        assertEquals("200", new BigDecimal(gambe.get(1)[2]).stripTrailingZeros().toPlainString());
    }

    @Test
    void fiatWalletCDC_assenteNessunaGambaENessunAvviso() throws Exception {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Crypto.com App", "Wallet 10");
        mov("2024-02-01 10:00", "AC", "Crypto.com App", "EUR", "FIAT", "100", "CRO", "CRYPTO", "1");

        assertTrue(Calcoli_RW_Fiat.saldiFiatPerValuta("Wallet 10", "2024-12-31", true).isEmpty());
        assertFalse(Calcoli_RW_Fiat.haMovimentiFiat("Wallet 10"));
    }

    @Test
    void fiatWalletCDC_rigoRWCoiValoriDelFiatWallet() throws Exception {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Crypto.com App", "Wallet 10");
        fiatWallet(rigaFW("2023-06-01 09:00:00", "EUR Deposit (via SEPA)", "1000.0", "viban_deposit"),
                rigaFW("2024-09-01 09:00:00", "Buy CRO", "400.0", "viban_purchase"));

        Calcoli_RW_Fiat.generaRighiFiat("2024", SOLO_EUR);

        List<String[]> r = righiFiat("Wallet 10");
        assertEquals(1, r.size());
        assertEquals("1000", new BigDecimal(r.get(0)[5]).stripTrailingZeros().toPlainString());  // residuo da fine 2023
        assertEquals("600", new BigDecimal(r.get(0)[10]).stripTrailingZeros().toPlainString());  // 1000 - 400
    }

    // ------------------------------------------------------------------
    // opzione : valore finale = max(giacenza media del tratto, saldo finale)
    // ------------------------------------------------------------------

    private static void opzioneMaxMedia(boolean attiva) {
        DatabaseH2.Pers_Opzioni_Scrivi(Calcoli_RW_Fiat.OPZIONE_VALORE_FINALE_MAX_MEDIA, attiva ? "SI" : "NO");
    }

    /** 10.000 EUR tutto l'anno fino al 30/11, 1.000 EUR dal 01/12 : media (334x10000 + 31x1000)/365. */
    private static void liquiditaCheScendeADicembre() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        mov("2023-01-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "10000");
        mov("2025-12-01 10:00", "PF", "Kraken", "EUR", "FIAT", "9000", "", "", "");
    }

    @Test
    void maxMedia_disattiva_valoreFinaleEIlSaldoEMediaVuota() {
        liquiditaCheScendeADicembre();

        Calcoli_RW_Fiat.generaRighiFiat("2025", SOLO_EUR);

        String[] r = righiFiat("Wallet 01").get(0);
        assertEquals("", r[Calcoli_RW_Fiat.FIAT_COL_VALORE_MEDIO]);
        assertEquals("1000", new BigDecimal(Calcoli_RW_Fiat.valoreFinaleDichiarato(r)).stripTrailingZeros().toPlainString());
        assertEquals("2.00", r[Calcoli_RW_Fiat.FIAT_COL_IVAFE]);
    }

    @Test
    void maxMedia_mediaMaggiore_dichiaraLaMediaEIvafeSullaMedia() {
        opzioneMaxMedia(true);
        liquiditaCheScendeADicembre();

        Calcoli_RW_Fiat.generaRighiFiat("2025", SOLO_EUR);

        String[] r = righiFiat("Wallet 01").get(0);
        assertEquals("9235.62", r[Calcoli_RW_Fiat.FIAT_COL_VALORE_MEDIO]);
        assertEquals("9235.62", Calcoli_RW_Fiat.valoreFinaleDichiarato(r));
        assertEquals("1000", new BigDecimal(r[10]).toPlainString(), "[10] resta il saldo reale");
        assertEquals("18.47", r[Calcoli_RW_Fiat.FIAT_COL_IVAFE], "0,20 % di 9235,62 x 365/365");
        assertEquals(Calcoli_RW_Fiat.CODICE_BENE_FIAT, r[Calcoli_RW_Fiat.FIAT_COL_CODICE_BENE]);
        assertTrue(r[15].contains("giacenza media"), r[15]);
    }

    @Test
    void maxMedia_mediaMinore_restaIlSaldoFinale() {
        opzioneMaxMedia(true);
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        mov("2023-01-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "1000");
        mov("2025-07-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "5000");

        Calcoli_RW_Fiat.generaRighiFiat("2025", SOLO_EUR);

        String[] r = righiFiat("Wallet 01").get(0);
        assertEquals("6000", new BigDecimal(Calcoli_RW_Fiat.valoreFinaleDichiarato(r)).toPlainString());
        assertEquals("12.00", r[Calcoli_RW_Fiat.FIAT_COL_IVAFE]);
        assertFalse(r[15].contains("giacenza media"), r[15]);
    }

    @Test
    void maxMedia_apertoESvuotatoNellAnno_ilRigoCompareConLaMedia() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        mov("2023-01-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "100");
        mov("2023-02-01 10:00", "PF", "Kraken", "EUR", "FIAT", "100", "", "", "");
        mov("2025-03-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "7300");
        mov("2025-03-31 10:00", "PF", "Kraken", "EUR", "FIAT", "7300", "", "", "");

        Calcoli_RW_Fiat.generaRighiFiat("2025", SOLO_EUR);
        assertTrue(righiFiat("Wallet 01").isEmpty(), "senza opzione : estremi nulli, nessun rigo");

        opzioneMaxMedia(true);
        Calcoli_RW_Fiat.generaRighiFiat("2025", SOLO_EUR);

        List<String[]> righi = righiFiat("Wallet 01");
        assertEquals(1, righi.size());
        String[] r = righi.get(0);
        assertEquals("600.00", Calcoli_RW_Fiat.valoreFinaleDichiarato(r), "7300 x 30 giorni / 365");
        assertEquals("1.20", r[Calcoli_RW_Fiat.FIAT_COL_IVAFE]);
    }

    @Test
    void maxMedia_aperturaInfraAnno_mediaDivisaPerIGiorniDelPeriodoNonDellAnno() {
        opzioneMaxMedia(true);
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        mov("2025-10-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "10000");
        mov("2025-12-01 10:00", "PF", "Kraken", "EUR", "FIAT", "9000", "", "", "");

        Calcoli_RW_Fiat.generaRighiFiat("2025", SOLO_EUR);

        String[] r = righiFiat("Wallet 01").get(0);
        assertEquals("92", r[11], "tratto 01/10 - 31/12");
        // (61 x 10000 + 31 x 1000) / 92 giorni di detenzione, non / 365 (media DSU, 1756,16) :
        // l'IVAFE rapporta gia' ai giorni, e dividere anche la media li conterebbe due volte
        assertEquals("6967.39", r[Calcoli_RW_Fiat.FIAT_COL_VALORE_MEDIO]);
        assertEquals("6967.39", Calcoli_RW_Fiat.valoreFinaleDichiarato(r));
        assertEquals("3.51", r[Calcoli_RW_Fiat.FIAT_COL_IVAFE], "6967,39 x 0,20 % x 92/365");
    }

    @Test
    void maxMedia_annoBisestile_saldoCostanteMediaUgualeAlSaldo() {
        opzioneMaxMedia(true);
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        mov("2023-01-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "1000");

        Calcoli_RW_Fiat.generaRighiFiat("2024", SOLO_EUR);

        String[] r = righiFiat("Wallet 01").get(0);
        // 366 x 1000 / 366 giorni di detenzione : nessun gonfiamento nel bisestile
        assertEquals("1000.00", r[Calcoli_RW_Fiat.FIAT_COL_VALORE_MEDIO]);
        assertEquals("2.00", r[Calcoli_RW_Fiat.FIAT_COL_IVAFE]);
        assertFalse(r[15].contains("giacenza media del periodo"), r[15]);
    }

    @Test
    void maxMedia_soloMonitoraggio_ivafeZeroMaValoreComunqueMassimo() {
        opzioneMaxMedia(true);
        DatabaseH2.Pers_Opzioni_Scrivi(Calcoli_RW_Fiat.OPZIONE_LIQUIDITA_SOLO_MONITORAGGIO, "SI");
        liquiditaCheScendeADicembre();

        Calcoli_RW_Fiat.generaRighiFiat("2025", SOLO_EUR);

        String[] r = righiFiat("Wallet 01").get(0);
        assertEquals("9235.62", Calcoli_RW_Fiat.valoreFinaleDichiarato(r));
        assertEquals("0.00", r[Calcoli_RW_Fiat.FIAT_COL_IVAFE]);
        assertEquals("SI", r[Calcoli_RW_Fiat.FIAT_COL_SOLO_MONITORAGGIO]);
    }

    @Test
    void maxMedia_valoreFinaleManuale_nonToccato() {
        opzioneMaxMedia(true);
        liquiditaCheScendeADicembre();
        Principale_GruppiWalletRW.salvaPeriodi("Wallet 01", Arrays.<String[]>asList(
                periodoFiat("1", "", "", "", "500", "", "")));

        Calcoli_RW_Fiat.generaRighiFiat("2025", SOLO_EUR);

        String[] r = righiFiat("Wallet 01").get(0);
        assertEquals("", r[Calcoli_RW_Fiat.FIAT_COL_VALORE_MEDIO]);
        assertEquals("500", new BigDecimal(Calcoli_RW_Fiat.valoreFinaleDichiarato(r)).toPlainString());
    }

    @Test
    void maxMedia_contoCorrente_nonToccato() {
        opzioneMaxMedia(true);
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        Principale_GruppiWalletRW.salvaPeriodi("Wallet 01", Arrays.<String[]>asList(
                periodoFiatCC("1", "", "", "092")));
        mov("2023-01-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "10000");
        mov("2025-12-01 10:00", "PF", "Kraken", "EUR", "FIAT", "9000", "", "", "");

        Calcoli_RW_Fiat.generaRighiFiat("2025", SOLO_EUR);

        String[] r = righiFiat("Wallet 01").get(0);
        assertEquals(Calcoli_RW_Fiat.CODICE_BENE_CONTO_CORRENTE, r[Calcoli_RW_Fiat.FIAT_COL_CODICE_BENE]);
        assertEquals("9235.62", r[Calcoli_RW_Fiat.FIAT_COL_VALORE_MEDIO], "media annua su 365 giorni");
        assertEquals("9235.62", Calcoli_RW_Fiat.valoreFinaleDichiarato(r));
        assertEquals("34.20", r[Calcoli_RW_Fiat.FIAT_COL_IVAFE]);
        assertFalse(r[15].contains("giacenza media del periodo"), r[15]);
    }

    // ------------------------------------------------------------------
    // taglio del rigo su apporti / prelievi di capitale (circ. 12/E/2016 par. 14.1)
    // ------------------------------------------------------------------

    private static void opzioniTaglio(String apporti, String sogliaApporti, String prelievi, String sogliaPrelievi) {
        DatabaseH2.Pers_Opzioni_Scrivi(Calcoli_RW_Fiat.OPZIONE_SPEZZA_SU_APPORTI, apporti);
        DatabaseH2.Pers_Opzioni_Scrivi(Calcoli_RW_Fiat.OPZIONE_SOGLIA_APPORTI, sogliaApporti);
        DatabaseH2.Pers_Opzioni_Scrivi(Calcoli_RW_Fiat.OPZIONE_SPEZZA_SU_PRELIEVI, prelievi);
        DatabaseH2.Pers_Opzioni_Scrivi(Calcoli_RW_Fiat.OPZIONE_SOGLIA_PRELIEVI, sogliaPrelievi);
    }

    private static String num(String s) {
        return new BigDecimal(s).stripTrailingZeros().toPlainString();
    }

    @Test
    void taglio_opzioneSpenta_unSoloRigoAncheConUnGrossoDeposito() {
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        mov("2024-01-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "1000");
        mov("2025-06-10 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "50000");

        Calcoli_RW_Fiat.generaRighiFiat("2025", SOLO_EUR);

        assertEquals(1, righiFiat("Wallet 01").size());
    }

    @Test
    void taglio_apportoSopraSoglia_chiudeIlGiornoPrimaERiapreConIlSaldoDopo() {
        opzioniTaglio("SI", "500", "NO", "500");
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        mov("2024-01-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "1000");
        // stesso giorno del taglio : il prelievo viene prima del deposito e sta nel pezzo vecchio
        mov("2025-06-10 09:00", "PF", "Kraken", "EUR", "FIAT", "100", "", "", "");
        mov("2025-06-10 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "2000");

        Calcoli_RW_Fiat.generaRighiFiat("2025", SOLO_EUR);

        List<String[]> r = righiFiat("Wallet 01");
        assertEquals(2, r.size());
        assertEquals("2025-01-01 00:00", r.get(0)[4]);
        assertEquals("2025-06-09 23:59", r.get(0)[9]);
        assertEquals("1000", num(r.get(0)[5]));
        assertEquals("900", num(r.get(0)[10]), "saldo immediatamente prima dell'apporto");
        assertEquals("160", r.get(0)[11]);
        assertEquals("0.79", r.get(0)[Calcoli_RW_Fiat.FIAT_COL_IVAFE], "900 x 0,20 % x 160/365");
        assertTrue(r.get(0)[15].contains("periodo chiuso il giorno prima di un apporto di capitale di 2000.00 EUR del 2025-06-10"), r.get(0)[15]);

        assertEquals("2025-06-10 00:00", r.get(1)[4]);
        assertEquals("2025-12-31 23:59", r.get(1)[9]);
        assertEquals("2900", num(r.get(1)[5]), "saldo immediatamente dopo l'apporto");
        assertEquals("2900", num(r.get(1)[10]));
        assertEquals("205", r.get(1)[11]);
        assertEquals("3.26", r.get(1)[Calcoli_RW_Fiat.FIAT_COL_IVAFE], "2900 x 0,20 % x 205/365");
        assertTrue(r.get(1)[15].contains("12/E/2016"), r.get(1)[15]);
        // ogni rigo ha il suo avviso IVAFE, non quello del rigo accanto
        assertFalse(r.get(1)[15].contains("0.79"), r.get(1)[15]);
    }

    @Test
    void taglio_conMaxMedia_unSaldoCostanteSpezzatoPagaQuantoIntero() {
        // Il caso segnalato dall'utente : con la media DSU (/365) i due pezzi pagavano circa la meta'.
        opzioneMaxMedia(true);
        opzioniTaglio("NO", "500", "SI", "500");
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        mov("2024-01-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "10000");
        // prelievo e rientro nello stesso giorno : il saldo di fine giornata resta 10.000
        mov("2025-06-30 09:00", "PF", "Kraken", "EUR", "FIAT", "600", "", "", "");
        mov("2025-06-30 18:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "600");

        Calcoli_RW_Fiat.generaRighiFiat("2025", SOLO_EUR);

        List<String[]> r = righiFiat("Wallet 01");
        assertEquals(2, r.size());
        assertEquals("180", r.get(0)[11]);
        assertEquals("185", r.get(1)[11]);
        BigDecimal totale = new BigDecimal(r.get(0)[Calcoli_RW_Fiat.FIAT_COL_IVAFE])
                .add(new BigDecimal(r.get(1)[Calcoli_RW_Fiat.FIAT_COL_IVAFE]));
        assertEquals("20.00", totale.toPlainString(), "10.000 x 0,20 % : come il rigo unico");
    }

    @Test
    void taglio_apportoUgualeAllaSoglia_nonSpezza() {
        opzioniTaglio("SI", "500", "NO", "500");
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        mov("2024-01-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "1000");
        mov("2025-06-10 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "500");

        Calcoli_RW_Fiat.generaRighiFiat("2025", SOLO_EUR);

        assertEquals(1, righiFiat("Wallet 01").size(), "la soglia va superata, non raggiunta");
    }

    @Test
    void leggiSoglia_formatiItalianiEPuntoDecimale() {
        assertEquals("1.500", Calcoli_RW_Fiat.leggiSoglia("1.500").toPlainString(), "il punto separa i decimali, la domanda la fa chi conferma");
        assertEquals("10000", Calcoli_RW_Fiat.leggiSoglia("10000").toPlainString());
        assertEquals("1500000", Calcoli_RW_Fiat.leggiSoglia("1.500.000").toPlainString());
        assertEquals("1500.50", Calcoli_RW_Fiat.leggiSoglia("1.500,50").toPlainString());
        assertEquals("500.5", Calcoli_RW_Fiat.leggiSoglia("500.5").toPlainString());
        assertEquals("500", Calcoli_RW_Fiat.leggiSoglia("").toPlainString(), "vuoto = default");
        assertNull(Calcoli_RW_Fiat.leggiSoglia("-1"));
        assertNull(Calcoli_RW_Fiat.leggiSoglia("abc"));
    }

    @Test
    void taglio_sogliaAllItaliana_virgolaDecimale() {
        opzioniTaglio("SI", "1.999,99", "NO", "500");
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        mov("2024-01-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "1000");
        mov("2025-06-10 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "2000");

        Calcoli_RW_Fiat.generaRighiFiat("2025", SOLO_EUR);

        assertEquals(2, righiFiat("Wallet 01").size());
    }

    @Test
    void taglio_venditaCryptoSopraSoglia_nonEUnApporto() {
        opzioniTaglio("SI", "500", "SI", "500");
        DatabaseH2.Pers_GruppoWallet_Scrivi("Binance", "Wallet 02");
        mov("2024-01-01 10:00", "DF", "Binance", "", "", "", "EUR", "FIAT", "1000");
        mov("2025-04-01 10:00", "VC", "Binance", "BTC", "Crypto", "0.1", "EUR", "FIAT", "5000");
        mov("2025-08-01 10:00", "AC", "Binance", "EUR", "FIAT", "3000", "BTC", "Crypto", "0.05");

        Calcoli_RW_Fiat.generaRighiFiat("2025", SOLO_EUR);

        assertEquals(1, righiFiat("Wallet 02").size(), "compravendite interne al rapporto : nessun taglio");
    }

    @Test
    void taglio_soloMonitoraggio_nessunTaglio() {
        opzioniTaglio("SI", "500", "SI", "500");
        DatabaseH2.Pers_Opzioni_Scrivi(Calcoli_RW_Fiat.OPZIONE_LIQUIDITA_SOLO_MONITORAGGIO, "SI");
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        mov("2024-01-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "1000");
        mov("2025-06-10 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "2000");

        Calcoli_RW_Fiat.generaRighiFiat("2025", SOLO_EUR);

        assertEquals(1, righiFiat("Wallet 01").size());
    }

    @Test
    void taglio_contoCorrente_nessunTaglio() {
        opzioniTaglio("SI", "500", "SI", "500");
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        Principale_GruppiWalletRW.salvaPeriodi("Wallet 01", Arrays.<String[]>asList(
                periodoFiatCC("1", "", "", "092")));
        mov("2024-01-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "10000");
        mov("2025-06-10 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "2000");

        Calcoli_RW_Fiat.generaRighiFiat("2025", SOLO_EUR);

        List<String[]> r = righiFiat("Wallet 01");
        assertEquals(1, r.size());
        assertEquals("34.20", r.get(0)[Calcoli_RW_Fiat.FIAT_COL_IVAFE]);
    }

    @Test
    void taglio_depositoNelGiornoDiApertura_nonSpezza() {
        opzioniTaglio("SI", "500", "NO", "500");
        DatabaseH2.Pers_GruppoWallet_Scrivi("Binance", "Wallet 02");
        mov("2025-03-15 09:00", "DF", "Binance", "", "", "", "EUR", "FIAT", "1000");

        Calcoli_RW_Fiat.generaRighiFiat("2025", SOLO_EUR);

        List<String[]> r = righiFiat("Wallet 02");
        assertEquals(1, r.size());
        assertEquals("2025-03-15 00:00", r.get(0)[4]);
    }

    @Test
    void taglio_prelievoSopraSoglia_soloConLaSuaOpzione() {
        opzioniTaglio("NO", "500", "SI", "500");
        DatabaseH2.Pers_GruppoWallet_Scrivi("Kraken", "Wallet 01");
        mov("2024-01-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "2000");
        mov("2025-03-01 10:00", "DF", "Kraken", "", "", "", "EUR", "FIAT", "700");   // apporti spenti : non taglia
        mov("2025-09-01 10:00", "PF", "Kraken", "EUR", "FIAT", "800", "", "", "");

        Calcoli_RW_Fiat.generaRighiFiat("2025", SOLO_EUR);

        List<String[]> r = righiFiat("Wallet 01");
        assertEquals(2, r.size());
        assertEquals("2025-08-31 23:59", r.get(0)[9]);
        assertEquals("2700", num(r.get(0)[10]), "saldo prima del prelievo");
        assertEquals("2025-09-01 00:00", r.get(1)[4]);
        assertEquals("1900", num(r.get(1)[5]), "saldo dopo il prelievo");
        assertTrue(r.get(0)[15].contains("prelievo di 800.00 EUR"), r.get(0)[15]);
        assertEquals(365, Integer.parseInt(r.get(0)[11]) + Integer.parseInt(r.get(1)[11]));
    }

    @Test
    void taglio_fiatWalletCDC_soloIlBonificoInIngressoSpezza() throws Exception {
        opzioniTaglio("SI", "500", "NO", "500");
        DatabaseH2.Pers_GruppoWallet_Scrivi("Crypto.com App", "Wallet 10");
        // gruppo aperto l'anno prima : nessuna apertura infra-anno
        mov("2024-06-01 10:00", "DC", "Crypto.com App", "", "", "", "CRO", "Crypto", "10");
        // saldo di apertura del Fiat Wallet dentro l'anno : non e' un apporto
        saldoApertura("5000", "2025-02-01");
        fiatWallet(rigaFW("2025-05-01 09:00:00", "EUR Deposit (via SEPA)", "1000.0", "viban_deposit"),
                rigaFW("2025-07-01 09:00:00", "CRO -> EUR", "3000.0", "crypto_viban"));

        Calcoli_RW_Fiat.generaRighiFiat("2025", SOLO_EUR);

        List<String[]> r = righiFiat("Wallet 10");
        assertEquals(2, r.size(), "taglia solo il viban_deposit, non la vendita ne' il saldo di apertura");
        assertEquals("2025-04-30 23:59", r.get(0)[9]);
        assertEquals("5000", num(r.get(0)[10]));
        assertEquals("2025-05-01 00:00", r.get(1)[4]);
        assertEquals("6000", num(r.get(1)[5]));
        assertEquals("9000", num(r.get(1)[10]));
    }

}
