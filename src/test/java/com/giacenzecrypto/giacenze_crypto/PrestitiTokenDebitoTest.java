package com.giacenzecrypto.giacenze_crypto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Registro dei prestiti per token di debito ({@link Prestiti}, AAVE v3): la pila del token di debito contiene prestiti e interessi
 * capitalizzati, si consuma con la quantità bruciata, la base è il pagato solo se esce la moneta dei fondi. Ripieghi fra prestiti
 * classificati a mano e chiusure automatiche, rinnovo (swapDebt) con residui. Dati inventati.
 */
class PrestitiTokenDebitoTest {

    private static final String DEBITO = "variableDebtTestUSDC";
    private static final String DEBITO_BTC = "variableDebtTestBTC";
    private final List<String[]> righe = new ArrayList<>();
    private int n;

    private String[] riga(String data, String categoria, String campo18, String monetaU, String qtaU, String monetaE, String qtaE,
            String valore, String hash, String dati) {
        n++;
        String[] v = new String[Importazioni.ColonneTabella];
        Arrays.fill(v, "");
        v[0] = data.replaceAll("[^0-9]", "") + "00_Wallet_" + String.format("%03d", n) + "_1_" + categoria;
        v[1] = data;
        v[3] = "0xprova (ARB)";
        v[8] = monetaU;
        v[10] = qtaU;
        v[11] = monetaE;
        v[13] = qtaE;
        v[15] = valore;
        v[18] = campo18;
        v[24] = hash;
        v[Derivati.CAMPO_DATI] = dati;
        righe.add(v);
        return v;
    }

    private String[] prestito(String data, String qta, String valore, String hash) {
        return riga(data, "DC", GUI_ClassificazioneMovimento.CAMPO18_PRESTITO, "", "", "USDC", qta, valore, hash,
                Prestiti.CHIAVE_PRESTITO_DEBITO + "=" + DEBITO);
    }

    private String[] conio(String data, String qta, String interesse, String hash) {
        return riga(data, "DC", "DCZ - MINT TOKEN DI DEBITO", "", "", DEBITO, qta, "0.00", hash,
                interesse == null ? "" : Prestiti.CHIAVE_DEBITO_INTERESSE + "=" + interesse);
    }

    private String[] restituzione(String data, String moneta, String qta, String bruciato, String valore) {
        return riga(data, "PC", GUI_ClassificazioneMovimento.CAMPO18_RESTITUZIONE_PRESTITO, moneta, "-" + qta, "", "", valore, "0xr" + n,
                Prestiti.CHIAVE_CHIUDE_DEBITO + "=" + DEBITO + "|" + Prestiti.CHIAVE_CHIUDE_QTA + "=" + bruciato);
    }

    private Prestiti.Registro registro() {
        return Prestiti.Costruisci(righe, v -> "Wallet 01");
    }

    private static void uguale(String atteso, BigDecimal valore) {
        assertEquals(0, new BigDecimal(atteso).compareTo(valore), "atteso " + atteso + ", trovato " + valore);
    }

    @Test
    void ilBruciatoConsumaPrestitiEInteressiInOrdineELaBaseEIlPagatoSoloInMonetaDeiFondi() {
        prestito("2025-01-01 10:00", "1000", "900", "0xa");
        conio("2025-01-01 10:00", "1000", null, "0xa");
        prestito("2025-02-01 10:00", "500", "460", "0xb");
        conio("2025-02-01 10:00", "505", "5", "0xb");
        //Paga 300 USDC, ne brucia 290: 10 di interessi maturati da saldare ora
        String[] r1 = restituzione("2025-03-01 10:00", "USDC", "300", "290", "270");
        //Paga con aToken: base = bruciato
        String[] r2 = restituzione("2025-04-01 10:00", "aTestUSDC", "700", "720", "650");

        Prestiti.Registro r = registro();
        Prestiti.Esito e1 = r.Chiusure.get(r1[0]);
        uguale("300", e1.Base);
        uguale("290", e1.Chiusa);
        uguale("261", e1.ValorePrestiti);
        uguale("270.00", e1.Corrispettivo(new BigDecimal("270")));
        assertEquals("USDC", e1.Moneta);

        Prestiti.Esito e2 = r.Chiusure.get(r2[0]);
        uguale("720", e2.Base);
        uguale("715", e2.Chiusa);
        uguale("5", e2.Interessi);
        //639 (resto del primo prestito) + 4.60 (5 del secondo) + 650 x 5/720
        uguale("648.11", e2.Corrispettivo(new BigDecimal("650")));
        assertTrue(Prestiti.SenzaPrestito(r).isEmpty());
        //La pila aperta è il saldo del token di debito: 1000 + 505 - 290 - 720
        uguale("495", r.Aperto.get("Wallet 01|" + DEBITO));
    }

    @Test
    void unRimborsoDiSoliInteressiNonEFraQuelliSenzaPrestito() {
        prestito("2025-01-01 10:00", "1000", "900", "0xa");
        conio("2025-01-01 10:00", "1000", null, "0xa");
        //Interessi maggiori del pagato: niente burn, il conio è tutto interesse
        String[] r1 = restituzione("2025-03-01 10:00", "aTestUSDC", "90", "0", "85");
        conio("2025-03-01 10:00", "20", "20", r1[24]);

        Prestiti.Registro r = registro();
        Prestiti.Esito e = r.Chiusure.get(r1[0]);
        assertFalse(e.Abbinata());
        assertFalse(e.SenzaAbbinamento());
        assertTrue(Prestiti.SenzaPrestito(r).isEmpty());
        uguale("1020", r.Aperto.get("Wallet 01|" + DEBITO));
    }

    @Test
    void unBurnSenzaNessunaVoceEFraQuelliSenzaPrestito() {
        String[] r1 = restituzione("2025-03-01 10:00", "USDC", "100", "100", "90");
        Prestiti.Registro r = registro();
        assertTrue(r.Chiusure.get(r1[0]).SenzaAbbinamento());
        assertEquals(List.of(r1[0]), Prestiti.SenzaPrestito(r));
    }

    @Test
    void prestitoClassificatoAManoERestituzioneAutomatica() {
        riga("2025-01-01 10:00", "DC", GUI_ClassificazioneMovimento.CAMPO18_PRESTITO, "", "", "USDC", "1000", "900", "0xa", "");
        String[] r1 = restituzione("2025-03-01 10:00", "USDC", "505", "500", "470");

        Prestiti.Esito e = registro().Chiusure.get(r1[0]);
        uguale("505", e.Base);
        uguale("500", e.Chiusa);
        //450 del prestito + 470 x 5/505 di interessi
        uguale("454.65", e.Corrispettivo(new BigDecimal("470")));
    }

    @Test
    void ilPrestitoAManoCollegaIlTokenDiDebitoConiatoNellaStessaTransazione() {
        //Prestito automatico, poi un borrow classificato a mano sullo stesso token di debito, poi interessi e chiusure automatiche
        prestito("2025-01-01 10:00", "1000", "900", "0xa");
        conio("2025-01-01 10:00", "1000", null, "0xa");
        riga("2025-02-01 10:00", "DC", GUI_ClassificazioneMovimento.CAMPO18_PRESTITO, "", "", "USDC", "500", "460", "0xb", "");
        conio("2025-02-01 10:00", "500", null, "0xb");
        conio("2025-02-15 10:00", "10", "10", "0xi");
        //Con aToken: base = bruciato. 1000 del primo (900) + 200 del secondo (184)
        String[] r1 = restituzione("2025-03-01 10:00", "aTestUSDC", "1190", "1200", "1100");
        //Il resto: 300 del secondo (276) e 10 di interessi al mercato (290 x 10/310)
        String[] l1 = riga("2025-04-01 10:00", "PC", GUI_ClassificazioneMovimento.CAMPO18_LIQUIDAZIONE_PRESTITO, "aTestETH", "-0.1", "", "",
                "290", "0xl", Prestiti.CHIAVE_CHIUDE_DEBITO + "=" + DEBITO + "|" + Prestiti.CHIAVE_CHIUDE_QTA + "=310");

        Prestiti.Registro r = registro();
        uguale("1084.00", r.Chiusure.get(r1[0]).Corrispettivo(new BigDecimal("1100")));
        Prestiti.Esito e = r.Chiusure.get(l1[0]);
        uguale("300", e.Chiusa);
        uguale("10", e.Interessi);
        uguale("285.35", e.Corrispettivo(new BigDecimal("290")));
        assertTrue(Prestiti.SenzaPrestito(r).isEmpty());
        uguale("0", r.Aperto.get("Wallet 01|USDC"));
        assertNull(r.Aperto.get("Wallet 01|" + DEBITO));
    }

    @Test
    void prestitoAManoPrimaEPoiPrestitoAutomaticoSulloStessoToken() {
        //L'ordine dell'esempio H del manuale: a mano a gennaio, automatico a febbraio
        riga("2025-01-10 10:00", "DC", GUI_ClassificazioneMovimento.CAMPO18_PRESTITO, "", "", "USDC", "1000", "900", "0xa", "");
        conio("2025-01-10 10:00", "1000", null, "0xa");
        prestito("2025-02-10 10:00", "500", "460", "0xb");
        conio("2025-02-10 10:00", "500", null, "0xb");
        String[] r1 = restituzione("2025-03-10 10:00", "aTestUSDC", "1190", "1200", "1100");

        Prestiti.Registro r = registro();
        uguale("1084.00", r.Chiusure.get(r1[0]).Corrispettivo(new BigDecimal("1100")));
        uguale("300", r.Aperto.get("Wallet 01|USDC"));
        assertNull(r.Aperto.get("Wallet 01|" + DEBITO));
    }

    @Test
    void senzaConioNellaTransazioneIlPrestitoAManoNonCollegaNiente() {
        riga("2025-01-01 10:00", "DC", GUI_ClassificazioneMovimento.CAMPO18_PRESTITO, "", "", "USDC", "1000", "900", "0xa", "");
        String[] l1 = riga("2025-04-01 10:00", "PC", GUI_ClassificazioneMovimento.CAMPO18_LIQUIDAZIONE_PRESTITO, "aTestETH", "-0.3", "", "",
                "800", "0xl", Prestiti.CHIAVE_CHIUDE_DEBITO + "=" + DEBITO + "|" + Prestiti.CHIAVE_CHIUDE_QTA + "=700");

        Prestiti.Registro r = registro();
        assertTrue(r.Chiusure.get(l1[0]).SenzaAbbinamento(), "nessun legame fra il token di debito e il prestito");
    }

    @Test
    void prestitoAutomaticoERestituzioneOLiquidazioneAMano() {
        prestito("2025-01-01 10:00", "1000", "900", "0xa");
        conio("2025-01-01 10:00", "1000", null, "0xa");
        String[] r1 = riga("2025-03-01 10:00", "PC", GUI_ClassificazioneMovimento.CAMPO18_RESTITUZIONE_PRESTITO, "USDC", "-400", "", "",
                "380", "0xr", "");
        String[] l1 = riga("2025-04-01 10:00", "PC", GUI_ClassificazioneMovimento.CAMPO18_LIQUIDAZIONE_PRESTITO, "ETH", "-0.3", "", "",
                "700", "0xl", Prestiti.CHIAVE_DEBITO_MONETA + "=USDC|" + Prestiti.CHIAVE_DEBITO_QTA + "=600");

        Prestiti.Registro r = registro();
        uguale("360.00", r.Chiusure.get(r1[0]).Corrispettivo(new BigDecimal("380")));
        uguale("540.00", r.Chiusure.get(l1[0]).Corrispettivo(new BigDecimal("700")));
        assertTrue(Prestiti.SenzaPrestito(r).isEmpty());
    }

    @Test
    void ilRinnovoPassaIlValoreAlDebitoNuovoConIResidui() {
        prestito("2025-01-01 10:00", "1000", "900", "0xa");
        conio("2025-01-01 10:00", "1000", null, "0xa");
        conio("2025-02-01 10:00", "10", "10", "0xi");
        //swapDebt: bruciati 1010 (1000 di prestito + 10 di interessi), mercato 1010 USDC = 930 euro
        String[] rin = riga("2025-03-01 10:00", "DC", Prestiti.CAMPO18_RINNOVO, "", "", DEBITO_BTC, "0.02", "0.00", "0xs",
                Prestiti.CHIAVE_CHIUDE_DEBITO + "=" + DEBITO + "|" + Prestiti.CHIAVE_CHIUDE_QTA + "=1010|"
                + Prestiti.CHIAVE_RINNOVO_VALORE + "=930|" + Prestiti.CHIAVE_RINNOVO_FONDI + "=BTC");
        //Residuo dello scambio: fondi in più del prestito nuovo
        riga("2025-03-01 10:00", "DC", GUI_ClassificazioneMovimento.CAMPO18_PRESTITO, "", "", "USDC", "0.80", "0.75", "0xs",
                Prestiti.CHIAVE_PRESTITO_DEBITO + "=" + DEBITO_BTC + "|" + Prestiti.CHIAVE_PRESTITO_QTA + "=0");
        String[] r1 = riga("2025-05-01 10:00", "PC", GUI_ClassificazioneMovimento.CAMPO18_RESTITUZIONE_PRESTITO, "BTC", "-0.0201", "", "",
                "1300", "0xr", Prestiti.CHIAVE_CHIUDE_DEBITO + "=" + DEBITO_BTC + "|" + Prestiti.CHIAVE_CHIUDE_QTA + "=0.02");

        Prestiti.Registro r = registro();
        //900 del prestito + 930 x 10/1010 di interessi = 909.208, più il residuo 0.75
        uguale("909.96", r.ValoriRinnovo.get(rin[0]).setScale(2, java.math.RoundingMode.HALF_UP));
        uguale("0", r.Aperto.get("Wallet 01|" + DEBITO));
        Prestiti.Esito e = r.Chiusure.get(r1[0]);
        uguale("0.0201", e.Base);
        uguale("0.02", e.Chiusa);
        //909.958 + 1300 x 0.0001/0.0201
        uguale("916.43", e.Corrispettivo(new BigDecimal("1300")));
        assertTrue(Prestiti.SenzaPrestito(r).isEmpty());
        assertTrue(r.Chiusure.get(r1[0]).Abbinata());
        assertFalse(r.Chiusure.containsKey(rin[0]), "il rinnovo non è una chiusura per il motore");
    }

    @Test
    void lImprontaContieneTutteLeChiaviDelRegistroELAnnullamentoLeToglie() {
        String[] v = conio("2025-01-01 10:00", "505", "5", "0xb");
        v[Derivati.CAMPO_DATI] = "nftEntrata=3|" + v[Derivati.CAMPO_DATI];
        assertEquals("debitoInteresse=5|", Prestiti.DatiImpronta(v));
        Prestiti.TogliDatiRegistro(v);
        assertEquals("", Prestiti.DatiImpronta(v));
        assertEquals("nftEntrata=3", v[Derivati.CAMPO_DATI]);
    }
}
