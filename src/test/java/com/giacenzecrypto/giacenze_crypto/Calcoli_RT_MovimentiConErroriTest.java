package com.giacenzecrypto.giacenze_crypto;

import static com.giacenzecrypto.giacenze_crypto.Principale.MappaCryptoWallet;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * I movimenti con errori che il calcolo T/RT raccoglie per la scheda <i>Plusvalenze</i>: sono gli stessi che accendono la colonna degli
 * errori della riga dell'anno, ognuno nel suo anno. Dati inventati.
 */
class Calcoli_RT_MovimentiConErroriTest {

    @TempDir
    static Path cartella;

    @BeforeAll
    static void apre() {
        VarStatiche.setWorkingDirectory(cartella.toString() + "/");
        assertTrue(DatabaseH2.CreaoCollegaDatabase());
        Funzioni.ReteDisabilitataPerTest = true;
    }

    @AfterAll
    static void chiude() throws Exception {
        Funzioni.ReteDisabilitataPerTest = false;
        MappaCryptoWallet.clear();
        DatabaseH2.connection.close();
        DatabaseH2.connectionPersonale.close();
        DatabaseH2.connectionPrezzi.close();
    }

    @BeforeEach
    void archivio() {
        MappaCryptoWallet.clear();
        Principale.Mappa_EMoney.clear();
        DatabaseH2.Pers_Opzioni_Scrivi("PlusXWallet", "NO");
        DatabaseH2.Pers_Opzioni_Scrivi("RT_EscludiAnnoCorrente", "NO");
    }

    private static String[] movimento(String giorno, String categoria, String uscita, String qtaU, String entrata, String qtaE, String valore) {
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = giorno.replace("-", "") + "100000_Prova_001_001_" + categoria;
        v[1] = giorno + " 10:00";
        v[3] = "Prova";
        v[4] = "Principale";
        v[5] = "MOVIMENTO";
        v[8] = uscita;
        v[9] = uscita.isEmpty() ? "" : uscita.equals("EUR") ? "FIAT" : "Crypto";
        v[10] = qtaU;
        v[11] = entrata;
        v[12] = entrata.isEmpty() ? "" : entrata.equals("EUR") ? "FIAT" : "Crypto";
        v[13] = qtaE;
        v[15] = valore;
        v[22] = "A";
        v[29] = String.valueOf(FunzioniDate.ConvertiDatainLongMinuto(v[1]));
        v[32] = valore.equals("0.00") ? "NO" : "SI";
        MappaCryptoWallet.put(v[0], v);
        return v;
    }

    private static Calcoli_RT.AnalisiPlus calcola() throws Exception {
        Calcoli_PlusvalenzeNew.InvalidaStatoIncrementale();
        Calcoli_PlusvalenzeNew.AggiornaPlusvalenze();
        Download[] finestra = new Download[1];
        SwingUtilities.invokeAndWait(() -> finestra[0] = new Download());
        try {
            Calcoli_RT.AnalisiPlus a = Calcoli_RT.CalcoliPlusvalenzeXAnno(finestra[0]);
            assertNotNull(a);
            return a;
        } finally {
            SwingUtilities.invokeAndWait(() -> finestra[0].dispose());
            //chiudere la finestra ferma le importazioni in corso, con un evento che arriva dopo: i test seguenti non devono trovarle ferme
            SwingUtilities.invokeAndWait(() -> Principale.InterrompiCiclo = false);
        }
    }

    @Test
    void ogniMovimentoConErroreStaNelSuoAnno() throws Exception {
        movimento("2023-02-01", "AC", "EUR", "-1000", "BTC", "0.05", "1000.00");
        String[] deposito = movimento("2024-03-01", "DC", "", "", "ETH", "1", "3000.00");
        String[] classificato = movimento("2024-04-01", "DC", "", "", "ETH", "1", "3000.00");
        classificato[18] = "DAC - Acquisto Crypto";
        movimento("2024-05-01", "DC", "", "", "TRUFFA **", "100", "0.00");
        String[] automatico = movimento("2024-06-01", "PC", "BTC", "-0.01", "", "", "500.00");
        automatico[22] = "AU";
        String[] vendita = movimento("2025-01-10", "VC", "BTC", "-0.01", "EUR", "900", "0.00");
        Calcoli_RT.AnalisiPlus a = calcola();
        assertEquals(Map.of("2024", List.of(deposito[0])), a.NonClassificatiXAnno, "non i classificati, gli SCAM e gli automatici");
        assertEquals(Map.of("2025", List.of(vendita[0])), a.SenzaPrezzoXAnno);
        //la colonna degli errori della riga dell'anno e gli elenchi dicono la stessa cosa, anni prima compresi
        assertTrue(a.Get_TabellaPlusXAnno().get("2024")[6].toPlainString().contains("1") && a.Get_TabellaPlusXAnno().get("2025")[6].toPlainString().contains("1"));
        for (String anno : a.Get_TabellaPlusXAnno().keySet()) {
            String codice = a.Get_TabellaPlusXAnno().get(anno)[6].toPlainString();
            Principale_RT_Vista.DaSistemare s = Principale_RT_Vista.Conta(anno, codice, a.NonClassificatiXAnno, a.SenzaPrezzoXAnno, List.of());
            assertEquals(codice.contains("1"), s.nonClassificati() + s.nonClassificatiPrima() > 0, anno);
            assertEquals(codice.contains("2"), s.senzaPrezzo() + s.senzaPrezzoPrima() > 0, anno);
        }
    }

    /** Le commissioni dedotte stanno nei costi del quadro. Senza prezzo si segnalano, tranne quando si deduce il costo: allora il prezzo non serve ({@link DeduzioneCommissioni}). */
    @Test
    void leCommissioniDedotteSonoNeiCosti() throws Exception {
        String[] acquisto = movimento("2021-02-01", "AC", "EUR", "-1000", "BTC", "0.05", "1000.00"), bnb = movimento("2021-02-02", "AC", "EUR", "-20", "BNB", "0.1", "20.00");
        String[] feeAcquisto = movimento("2021-02-03", "CM", "EUR", "-10", "", "", "10.00"), vendita = movimento("2022-02-01", "VC", "BTC", "-0.05", "EUR", "1500", "1500.00");
        String[] fee = movimento("2022-02-02", "CM", "EUR", "-15", "", "", "15.00"), senzaPrezzo = movimento("2022-02-03", "CM", "BNB", "-0.1", "", "", "0.00");
        feeAcquisto[5] = fee[5] = senzaPrezzo[5] = "COMMISSIONI";
        acquisto[CommissioniCollegate.CAMPO] = feeAcquisto[CommissioniCollegate.CAMPO] = "a";
        vendita[CommissioniCollegate.CAMPO] = fee[CommissioniCollegate.CAMPO] = senzaPrezzo[CommissioniCollegate.CAMPO] = "v";
        DatabaseH2.Pers_Opzioni_Scrivi("Plusvalenze_NoPlusvalenzeCommissioni", "SI");
        try {
            Calcoli_RT.AnalisiPlus a = calcola();
            assertEquals(List.of("1000", "1500", "500"), quadro(a, "2022"));
            assertTrue(a.SenzaPrezzoXAnno.isEmpty(), "se non si deducono, il suo prezzo non serve");
            DatabaseH2.Pers_Opzioni_Scrivi(DeduzioneCommissioni.OPZIONE, DeduzioneCommissioni.FINO_2022);
            a = calcola();
            assertEquals(List.of("1045", "1500", "455"), quadro(a, "2022"), "10 e 15 euro, e i 20 pagati per i BNB");
            assertTrue(a.SenzaPrezzoXAnno.isEmpty(), "si deduce il costo");
            fee[32] = "NO";
            fee[15] = "0.00";
            assertEquals(Map.of("2022", List.of(fee[0])), calcola().SenzaPrezzoXAnno, "una valuta non ha un costo di carico: il suo valore serve");
            fee[32] = "SI";
            fee[15] = "15.00";
            DatabaseH2.Pers_Opzioni_Scrivi("Plusvalenze_NoPlusvalenzeCommissioni", "NO");
            a = calcola();
            assertEquals(Map.of("2022", List.of(senzaPrezzo[0])), a.SenzaPrezzoXAnno);
        } finally {
            DatabaseH2.Pers_Opzioni_Scrivi("Plusvalenze_NoPlusvalenzeCommissioni", "NO");
            DatabaseH2.Pers_Opzioni_Scrivi(DeduzioneCommissioni.OPZIONE, DeduzioneCommissioni.MAI);
        }
    }

    /** Costi, corrispettivi e plusvalenza della riga di un anno. */
    private static List<String> quadro(Calcoli_RT.AnalisiPlus a, String anno) {
        java.math.BigDecimal[] r = a.Get_TabellaPlusXAnno().get(anno);
        return java.util.stream.Stream.of(r[1], r[2], r[3]).map(x -> x.stripTrailingZeros().toPlainString()).toList();
    }
}
