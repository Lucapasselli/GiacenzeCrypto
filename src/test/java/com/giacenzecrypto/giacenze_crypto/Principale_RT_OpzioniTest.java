package com.giacenzecrypto.giacenze_crypto;

import com.giacenzecrypto.giacenze_crypto.Dichiarazioni.Dichiarazione;
import com.giacenzecrypto.giacenze_crypto.Dichiarazioni.Famiglia;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static com.giacenzecrypto.giacenze_crypto.Principale.MappaCryptoWallet;
import static com.giacenzecrypto.giacenze_crypto.Principale_RT_Opzioni.*;
import static org.junit.jupiter.api.Assertions.*;

/** Le opzioni dette nelle stampe e nell'archivio del T/RT ({@link Principale_RT_Opzioni}), su movimenti inventati. */
class Principale_RT_OpzioniTest {

    @TempDir
    static Path tempDir;
    private static int progressivo;

    @BeforeAll
    static void apre() {
        VarStatiche.setWorkingDirectory(tempDir + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
        VarCondivise.CompilaMappaChain();
    }

    @AfterAll
    static void chiude() throws Exception {
        MappaCryptoWallet.clear();
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @BeforeEach
    void prepara() {
        MappaCryptoWallet.clear();
        Principale.Mappa_EMoney.clear();
        scegli(true, false, false, false, false);
    }

    private static void scegli(boolean scambi2022, boolean scambiSempre, boolean rewardZero, boolean nonClassificatiFuori, boolean commissioni) {
        DatabaseH2.Pers_Opzioni_Scrivi("Plusvalenze_Pre2023ScambiRilevanti", scambi2022 ? "SI" : "NO");
        DatabaseH2.Pers_Opzioni_Scrivi("Plusvalenze_ScambiSempreRilevanti", scambiSempre ? "SI" : "NO");
        DatabaseH2.Pers_Opzioni_Scrivi("Plusvalenze_Pre2023EarnCostoZero", rewardZero ? "SI" : "NO");
        DatabaseH2.Pers_Opzioni_Scrivi("PL_CosiderareMovimentiNC", nonClassificatiFuori ? "NO" : "SI");
        DatabaseH2.Pers_Opzioni_Scrivi("Plusvalenze_NoPlusvalenzeCommissioni", commissioni ? "SI" : "NO");
    }

    private static void riga(String giorno, String cat, String tipo, String esce, String entra, String euro) {
        String[] m = new String[Importazioni.ColonneTabella];
        Arrays.fill(m, "");
        m[0] = giorno.replace("-", "") + "100000_" + ++progressivo + "_1_1_" + cat;
        m[1] = giorno + " 10:00";
        m[3] = "Uno";
        m[5] = tipo;
        m[8] = esce;
        m[9] = esce.isEmpty() ? "" : esce.equals("EUR") ? "FIAT" : "Crypto";
        m[10] = esce.isEmpty() ? "" : "-1";
        m[11] = entra;
        m[12] = entra.isEmpty() ? "" : entra.equals("EUR") ? "FIAT" : "Crypto";
        m[13] = entra.isEmpty() ? "" : "1";
        m[15] = euro;
        m[22] = "A";
        m[32] = "SI";
        MappaCryptoWallet.put(m[0], m);
    }

    /** L'errore trovato il 28/12/2026: la stampa del 2022 diceva «non rilevanti» con il calcolo che li realizzava. */
    @Test
    void gliScambiFinoAl2022() {
        riga("2021-05-01", "SC", "SCAMBIO CRYPTO", "BTC", "ETH", "100.00");
        assertTrue(FraseScambi(2022).startsWith("Tutti gli scambi tra cripto-attività fino al 31/12/2022 sono considerati fiscalmente rilevanti"));
        String dopo = FraseScambi(2024);
        assertTrue(dopo.startsWith("Gli scambi") && dopo.contains("non sono considerati") && dopo.contains("i costi di carico che arrivano da quegli anni"), dopo);
        assertEquals(Map.of(SCAMBI_2022, RILEVANTI), Archivio(2024));
        assertTrue(Archivio(2020).isEmpty(), "nel 2020 non ce n'erano");
        scegli(false, false, false, false, false);
        assertTrue(FraseScambi(2022).contains("non sono considerati fiscalmente rilevanti") && !FraseScambi(2024).contains("quegli anni"));
        assertEquals(Map.of(SCAMBI_2022, NON_RILEVANTI), Archivio(2022));
        scegli(false, true, false, false, false);
        assertTrue(FraseScambi(2022).startsWith("Tutti gli scambi tra cripto-attività sono") && FraseScambi(2024).startsWith("Tutti gli scambi tra cripto-attività sono"));
        //uno scambio con un E-Money token è rilevante comunque: non lo decide questa scelta
        MappaCryptoWallet.clear();
        Principale.Mappa_EMoney.put("USDC", "2020-01-01");
        riga("2021-05-01", "SC", "SCAMBIO CRYPTO", "BTC", "USDC", "100.00");
        assertTrue(Archivio(2022).isEmpty());
    }

    @Test
    void leAltreTreSoloDoveContano() {
        riga("2022-02-01", "RW", "STAKING REWARD", "", "ETH", "10.00");
        riga("2023-03-01", "DC", "DEPOSITO CRYPTO", "", "SOL", "50.00");
        riga("2024-04-01", "CM", "COMMISSIONI", "BTC", "", "3.00");
        riga("2025-04-01", "CM", "COMMISSIONI", "EUR", "", "3.00");
        assertTrue(Frasi(2024).isEmpty(), "le scelte di norma non aggiungono niente");
        scegli(true, false, true, true, true);
        assertEquals(List.of(REWARD_2022), List.copyOf(Archivio(2022).keySet()));
        assertEquals(List.of(REWARD_2022, NON_CLASSIFICATI), List.copyOf(Archivio(2023).keySet()));
        assertEquals(Map.of(REWARD_2022, COSTO_ZERO, NON_CLASSIFICATI, ESCLUSI, COMMISSIONI, SENZA_PLUSVALENZA), Archivio(2024));
        assertFalse(Archivio(2025).containsKey(COMMISSIONI), "in euro non c'è una cripto che esce");
        assertTrue(Archivio(2021).isEmpty() && Frasi(2021).isEmpty());
        assertEquals(3, Frasi(2024).size());
        assertTrue(Frasi(2022).get(0).contains("prevale") && Frasi(2023).get(1).contains("valgono dal 2023"));
        for (String f : Frasi(2024)) assertFalse(f.contains(";"), f);
    }

    private static Dichiarazione dichiarazione(String anno, String scambi, Map<String, String> altre, String plus) {
        Dichiarazione d = new Dichiarazione();
        d.Fam = Famiglia.RT;
        d.Anno = anno;
        d.Totali.put(Principale_Dichiarazioni.TOT_RT_PLUS, plus);
        d.Opzioni.put(SCAMBI, scambi);
        d.Opzioni.putAll(altre);
        return d;
    }

    /** Una dichiarazione presentata con una versione di prima non ha le voci nuove e ha quella sbagliata: con gli stessi numeri non è cambiata. */
    @Test
    void lePresentateNonRisultanoCambiate() {
        Map<String, String> nuove = Map.of(SCAMBI_2022, RILEVANTI, REWARD_2022, COSTO_ZERO, NON_CLASSIFICATI, ESCLUSI, COMMISSIONI, SENZA_PLUSVALENZA);
        assertTrue(Dichiarazioni.Confronta(dichiarazione("2022", NON_RILEVANTI, Map.of(), "100"), dichiarazione("2022", RILEVANTI, nuove, "100")).isEmpty());
        assertTrue(Dichiarazioni.Confronta(dichiarazione("2024", NON_RILEVANTI, Map.of(), "100"), dichiarazione("2024", NON_RILEVANTI, nuove, "100")).isEmpty());
        //dal 2023 la voce era giusta: se cambia la scelta si dice
        assertEquals(1, Dichiarazioni.Confronta(dichiarazione("2024", NON_RILEVANTI, Map.of(), "100"), dichiarazione("2024", RILEVANTI, Map.of(), "100")).size());
        //con i numeri diversi le scelte aiutano a capire perché
        List<String[]> diverse = Dichiarazioni.Confronta(dichiarazione("2022", NON_RILEVANTI, Map.of(), "100"), dichiarazione("2022", RILEVANTI, nuove, "90"));
        assertEquals(5, diverse.size());
        assertTrue(diverse.stream().noneMatch(x -> x[0].endsWith(SCAMBI)), "la voce scritta male non spiega niente");
        //l'impronta dei dati è quella che scriveva la versione di prima
        Map<String, String> prima = new LinkedHashMap<>(Map.of(SCAMBI, NON_RILEVANTI)), adesso = new LinkedHashMap<>(Map.of(SCAMBI, RILEVANTI));
        adesso.putAll(nuove);
        Principale_DichiarazioneAnno.OpzioniDellImpronta(Famiglia.RT, prima);
        Principale_DichiarazioneAnno.OpzioniDellImpronta(Famiglia.RT, adesso);
        assertEquals(new java.util.TreeMap<>(prima), new java.util.TreeMap<>(adesso));
    }

    @Test
    void laPaginaDelleOpzioniLeRilegge() {
        Dichiarazione d = dichiarazione("2022", RILEVANTI, Map.of(SCAMBI_2022, RILEVANTI, COMMISSIONI, SENZA_PLUSVALENZA), "1");
        assertEquals("accesa", Principale_OpzioniVista.Archiviata(Principale_OpzioniVista.SCAMBI_2022, d));
        assertEquals("accesa", Principale_OpzioniVista.Archiviata(Principale_OpzioniVista.COMMISSIONI, d));
        assertEquals(Principale_OpzioniVista.NON_SCRITTA, Principale_OpzioniVista.Archiviata(Principale_OpzioniVista.SCAMBI, d), "fino al 2022 quella voce non la dice");
        assertEquals("spenta", Principale_OpzioniVista.Archiviata(Principale_OpzioniVista.SCAMBI, dichiarazione("2024", NON_RILEVANTI, Map.of(), "1")));
    }
}
